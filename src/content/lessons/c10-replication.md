---
summary: One Redis server is a single point of failure and is limited by one machine's memory. You will learn how primary/replica replication works and why replicas lag, how data can be partitioned across servers, how Redis Cluster assigns keys to hash slots and redirects clients, and how Sentinel detects failures and promotes a replica.
difficulty: advanced
minutes: 65
objectives:
  - Explain how a replica synchronises with its primary using the replication ID, offset and backlog, and when a full resync happens
  - Reason about replica lag, stale reads and acknowledged writes lost on failover, and use WAIT and min-replicas-to-write appropriately
  - Compare range, modulo and consistent-hash partitioning and explain why Redis Cluster uses fixed hash slots
  - Compute a key's hash slot, use hash tags, and handle MOVED and ASK redirects
  - Describe how Sentinel reaches a failover decision and how clients find the new primary
---

## Introduction

A single Redis server has two hard limits. It is a **single point of failure**: if the machine dies, every service that depends on it fails until someone restores it. And it is bounded by **one machine's memory and one CPU core** for command execution.

Redis addresses these with three layers that build on each other:

- **Replication** keeps copies of the data on other servers (**replicas**) so there is a hot standby and extra capacity for reads.
- **Sentinel** watches a primary and its replicas and, when the primary fails, promotes a replica automatically.
- **Partitioning**, and its built-in form **Redis Cluster**, splits the keyspace across several primaries so the dataset and write load can exceed one machine. Each primary has its own replicas, and the cluster handles failover itself.

This lesson builds them in that order, with the guarantees and failure modes of each. The recurring theme is that Redis replication is **asynchronous**: it favours speed and availability, and that has consequences you must design for.

## Before you start

- **Redis basics** — see [[c10-redis-foundations]].
- **Persistence** — a full resync transfers an RDB snapshot, and persistence settings interact with failover. See [[c10-persistence]].
- **Transactions and multi-key operations** — in a cluster these are limited to one hash slot. See [[c10-transactions-scripting]].
- **General replication and partitioning concepts** — synchronous versus asynchronous replication and shard keys, from the system-design track: [[d4-replication]], [[d4-sync-async-replication]], [[d4-partitioning]], [[d4-consistent-hashing]].

## The intuition

Think of a newsroom. One **editor** (the primary) approves every change to the article. Several **copy desks** (replicas) receive each approved change and keep their copies up to date, so readers can be served from any desk. The changes travel by courier, so a desk may be a few seconds behind: a reader there might see the previous version. That is replica lag.

When the newsroom grows too big for one editor, the paper is split into **sections**, each with its own editor and copy desks. A directory says which editor owns which section. That is partitioning, and Redis Cluster is the directory plus the sections.

Finally, a few **supervisors** (Sentinels) keep checking that the editor is answering. If enough of them agree the editor has gone silent, they appoint one of the copy desks as the new editor and tell everyone. The analogy stops working at one point: a supervisor can be wrong (the editor may only be cut off from them), which is why they vote, and why some changes can still be lost.

## Primary/Replica & Lag {#c10-replica-lag}

**Replication** in Redis means one server, the **primary** (older docs and commands say "master"), accepts writes, and one or more **replicas** receive a copy of every write and apply it to their own dataset. You make a server a replica with one command or config line:

```text title="On the replica"
REPLICAOF 10.0.0.5 6379
```

(`SLAVEOF` is the pre-5.0 name and still works.) Replicas are read-only by default (`replica-read-only yes`), so a client that writes to one by mistake gets an error instead of silently diverging.

### How a replica synchronises

Every primary has a **replication ID** (a random string identifying its history) and a **replication offset** that increases with every byte of the replication stream it produces. A replica remembers the ID and offset it has reached.

When a replica connects, it sends `PSYNC <replication-id> <offset>`. The primary then chooses:

- **Partial resynchronisation**: if the ID matches and the missing bytes are still in the primary's **replication backlog** (a circular buffer of recent stream, `repl-backlog-size`, 1 MB by default), the primary sends only the missing part. A short network blip costs almost nothing.
- **Full resynchronisation**: otherwise, the primary creates an RDB snapshot (forking, as in [[c10-rdb]]), streams it to the replica, and buffers new writes meanwhile; the replica discards its old data, loads the snapshot, then applies the buffered writes. Since Redis 7.0, `repl-diskless-sync yes` is the default, so the snapshot is streamed over the socket instead of being written to disk first.

After that, the primary streams every write command to the replica as it happens. A full resync of a large dataset is expensive (fork, network transfer, replica loading), so size the backlog to cover the longest disconnection you expect: at 5 MB/s of writes, a 60-second outage needs a backlog of at least 300 MB to avoid it.

When a replica is promoted, it keeps its offset and gets a new replication ID, remembering the old one, so other replicas of the old primary can partially resynchronise with it instead of starting over (Redis 4.0 and later).

### Asynchronous replication and lag

The primary replies to the client **before** replicas have received the write. This keeps write latency independent of replicas, but means:

1. **Replica lag**: a replica is behind the primary by whatever is in flight, usually under a millisecond on a local network, but seconds or more when a replica is overloaded, the network is congested, or a full resync is running. Reading from a replica can return **stale** data: a user who updates their profile and immediately reloads it from a replica may see the old version.
2. **Lost acknowledged writes**: if the primary fails after acknowledging a write but before it reached any replica, and a replica is promoted, that write is gone even though the client was told it succeeded.

You can measure lag with `INFO replication`: on the primary, each replica line shows its acknowledged `offset` and `lag` (seconds since its last acknowledgement); comparing a replica's offset with `master_repl_offset` gives the lag in bytes.

### Tools for stronger guarantees

`WAIT numreplicas timeout` blocks the client until at least `numreplicas` replicas have acknowledged all its previous writes, or the timeout passes, and returns how many did. It narrows the loss window for important writes, but it does **not** make Redis strongly consistent: the write is already applied on the primary even if `WAIT` times out, and a failover can still choose a replica that did not get it.

`min-replicas-to-write 1` with `min-replicas-max-lag 10` makes the primary **refuse writes** when fewer than one replica has acknowledged within 10 seconds. This limits how much a primary that has been cut off from its replicas can accept, which matters for split-brain (see Sentinel below).

### Patterns for reads

Route reads that must see the user's own latest write (**read-your-writes**) to the primary, and send reads that tolerate a little staleness (product listings, leaderboards) to replicas. Spring Data Redis with Lettuce can do this with `ReadFrom.REPLICA_PREFERRED` for a whole connection factory; the decision of which reads need the primary is still yours. Replicas do not expire keys on their own; they wait for the primary's `DEL`, but since Redis 3.2 a replica reports a logically expired key as missing when read.

## Partitioning Strategies {#c10-partitioning}

**Partitioning** (also called **sharding**) splits the keyspace across several Redis servers so that each holds only part of the data. It is the answer when the dataset does not fit in one machine's memory or the write rate exceeds one server. Replication alone does not help there: every replica holds the full dataset and every write still goes through one primary.

Every partitioning scheme answers one question: given a key, which server owns it?

**Range partitioning** assigns ranges of keys to servers: users 0–999,999 on server A, 1,000,000–1,999,999 on B. It is simple and supports range scans, but needs a table of ranges, and new users all land on the last server, creating a hot spot.

**Hash modulo** computes `hash(key) % N` for N servers. It spreads keys evenly with no table. Its flaw appears when N changes: going from 4 to 5 servers changes the result for about 80% of keys, so almost all data has to move (or, for a cache, almost every key misses at once).

**Consistent hashing** places servers and keys on a ring of hash values; each key belongs to the next server clockwise. Adding a server moves only the keys between it and its predecessor, roughly 1/N of the data (see [[d4-consistent-hashing]]). Many client libraries used this for caches before Redis Cluster existed.

**Fixed slots** (what Redis Cluster uses) put a fixed number of slots between keys and servers: key → slot by hashing, slot → server by a small table. The number of slots never changes, so rebalancing means moving whole slots between servers and updating the table, with no rehashing of keys.

Where the routing happens is a separate choice:

| Where | Example | Notes |
|---|---|---|
| Client-side | Library hashes keys and picks a server | No extra hop; every client must agree on the scheme |
| Proxy | Twemproxy, Envoy's Redis proxy | Clients see one endpoint; extra hop; proxy must be highly available |
| Server-assisted | Redis Cluster | Servers know the slot map and redirect wrong requests; needs a cluster-aware client |

Partitioning has costs whichever way you do it: operations that span keys on different servers (multi-key commands, transactions, scripts, set intersections) are not possible directly, and each partition needs its own replication and failover.

## Redis Cluster Basics {#c10-cluster}

**Redis Cluster** is Redis's built-in partitioning: several primaries each own part of the keyspace, each primary has replicas, and the nodes coordinate failover among themselves without Sentinel.

### Hash slots

The keyspace is divided into **16,384 hash slots**. A key's slot is `CRC16(key) mod 16384`, using the CRC16-CCITT (XMODEM) variant. Each primary owns a set of slots; with three primaries, a typical layout is 0–5460, 5461–10922 and 10923–16383.

**Hash tags** let you force related keys into the same slot: if the key contains `{`, followed later by `}` with at least one character between, only the text between them is hashed. The program below implements the slot calculation, including hash tags.

```java title="HashSlot.java"
import java.nio.charset.StandardCharsets;

public class HashSlot {
    // CRC16-CCITT (XMODEM): polynomial 0x1021, initial value 0, as Redis Cluster uses.
    static int crc16(byte[] bytes) {
        int crc = 0;
        for (byte b : bytes) {
            crc ^= (b & 0xFF) << 8;
            for (int i = 0; i < 8; i++) {
                crc = (crc & 0x8000) != 0 ? (crc << 1) ^ 0x1021 : crc << 1;
                crc &= 0xFFFF;
            }
        }
        return crc;
    }

    static int slot(String key) {
        // Hash tag: if the key has {...} with something inside, hash only that part.
        int open = key.indexOf('{');
        if (open >= 0) {
            int close = key.indexOf('}', open + 1);
            if (close > open + 1) key = key.substring(open + 1, close);
        }
        return crc16(key.getBytes(StandardCharsets.UTF_8)) % 16384;
    }

    public static void main(String[] args) {
        String[] keys = {"foo", "bar", "user:1000", "user:1001",
                         "{user:1000}:cart", "{user:1000}:orders", "x{}y"};
        for (String k : keys) System.out.printf("%-20s slot %5d%n", k, slot(k));
    }
}
```

```output
foo                  slot 12182
bar                  slot  5061
user:1000            slot  1649
user:1001            slot  5712
{user:1000}:cart     slot  1649
{user:1000}:orders   slot  1649
x{}y                 slot 16116
```

`foo` and `bar` match what `CLUSTER KEYSLOT` returns on a real server. `user:1000` and `user:1001` land in different slots, so on a three-primary cluster they would likely be on different nodes. Both `{user:1000}` keys hash only `user:1000`, so they share slot 1649 with the plain `user:1000` key and can be used together in a transaction or script. `x{}y` has empty braces, so the whole key is hashed.

Use hash tags per entity (one user, one order), not for broad groups: tagging every key `{app}` would put the whole dataset in one slot on one node.

### Redirects: MOVED and ASK

Clients may send a command to any node. If that node does not own the key's slot, it replies with a redirect instead of the result:

```text title="A redirect"
GET foo
(error) MOVED 12182 10.0.0.7:6379
```

**MOVED** means "this slot lives at that node permanently". A cluster-aware client (Lettuce, Jedis' `JedisCluster`, redis-py's `RedisCluster`) keeps a slot map, updates it on `MOVED`, and from then on sends commands for that slot directly to the right node, so redirects are rare in steady state.

**ASK** appears while a slot is being migrated from one node to another during resharding. It means "for this one request, try that node"; the client sends `ASKING` followed by the command to the target node, but does not update its slot map, because the migration is not finished.

### Failover and the cluster bus

Nodes talk to each other on a separate **cluster bus** port (the client port plus 10000 by default), exchanging heartbeats and slot maps by gossip. If a majority of primaries cannot reach a primary for longer than `cluster-node-timeout`, they mark it failed, and one of its replicas is elected to take over its slots. A cluster therefore needs at least **three primaries** to have a meaningful majority; the usual minimum production layout is three primaries with one replica each.

Because replication is asynchronous inside the cluster too, a failover can lose writes the old primary acknowledged. A primary on the minority side of a network partition keeps accepting writes until `cluster-node-timeout` passes, then stops; writes it took in that window are lost when the partition heals.

By default (`cluster-require-full-coverage yes`) the cluster refuses all queries if any slot is uncovered, for example when a primary and all its replicas are down. Setting it to `no` lets the rest of the keyspace keep serving.

### Restrictions

Multi-key commands, transactions and Lua scripts work only when all keys are in one slot; otherwise the reply is a `CROSSSLOT` error. Only database 0 exists (no `SELECT`). `KEYS` and `SCAN` see one node at a time, so a client has to scan every primary. Pub/Sub messages are broadcast to every node (Redis 7 adds sharded Pub/Sub with `SPUBLISH` to avoid that).

## Sentinel & Failover {#c10-sentinel}

**Redis Sentinel** is a separate process (`redis-sentinel`, default port 26379) that provides high availability for a non-clustered Redis: one primary with replicas. A group of Sentinels monitors the primary, agrees when it has failed, promotes a replica, reconfigures the other replicas, and tells clients where the new primary is. (Redis Cluster does the same job internally, so you use Sentinel *or* Cluster, not both.)

### Configuration

```text title="sentinel.conf"
sentinel monitor mymaster 10.0.0.5 6379 2
sentinel down-after-milliseconds mymaster 5000
sentinel failover-timeout mymaster 60000
sentinel parallel-syncs mymaster 1
```

Each Sentinel is told only the primary's address; it discovers replicas from the primary and other Sentinels through the primary's Pub/Sub channel. `mymaster` is the name clients use, `2` is the **quorum**, and `down-after-milliseconds` is how long the primary may be unresponsive before a Sentinel suspects it.

### How a failover decision is made

```mermaid title="Sentinel failover"
sequenceDiagram
  participant S1 as Sentinel 1
  participant S2 as Sentinel 2
  participant S3 as Sentinel 3
  participant P as Primary
  participant R as Replica
  S1->>P: PING (no reply for 5 s)
  Note over S1: SDOWN
  S1->>S2: is the primary down?
  S1->>S3: is the primary down?
  S2-->>S1: yes
  Note over S1: quorum reached, ODOWN
  S1->>S2: vote for me as leader
  S1->>S3: vote for me as leader
  S2-->>S1: vote
  S3-->>S1: vote
  S1->>R: REPLICAOF NO ONE
  Note over S1,R: other replicas repointed, clients told
```

1. A Sentinel that gets no valid reply for `down-after-milliseconds` marks the primary **subjectively down (SDOWN)**: down from its own point of view.
2. It asks the other Sentinels. When at least **quorum** of them agree, the primary is **objectively down (ODOWN)**.
3. To actually perform a failover, a Sentinel must be elected **leader** by a **majority of all Sentinels** (not just the quorum). This stops a minority on the wrong side of a network split from promoting a replica.
4. The leader picks a replica (lowest `replica-priority`, then most replication offset processed, then lowest run ID), sends it `REPLICAOF NO ONE`, and points the other replicas at it, `parallel-syncs` at a time.
5. When the old primary comes back, Sentinels reconfigure it as a replica of the new one.

Run at least **three Sentinels on separate machines** (or availability zones), so a majority survives the loss of any one. Two Sentinels cannot form a majority after one fails.

### How clients find the primary

Clients are configured with the Sentinel addresses and the name `mymaster`, not with the primary's address. They ask a Sentinel `SENTINEL get-master-addr-by-name mymaster`, connect there, and reconnect when Sentinels publish a `+switch-master` event or when the old primary starts returning `READONLY` errors. Spring Boot does this when you set `spring.data.redis.sentinel.master` and `spring.data.redis.sentinel.nodes`.

During a failover, writes fail for roughly `down-after-milliseconds` plus the election and promotion time, typically several seconds. Clients should retry with backoff rather than treating it as a permanent error.

### Split-brain and lost writes

Suppose a network partition isolates the old primary together with some clients, while the Sentinels and replicas are on the other side. The Sentinels promote a replica. The old primary does not know it has been replaced and keeps accepting writes from the clients on its side. When the partition heals, it becomes a replica and **discards** those writes. This is **split-brain**.

`min-replicas-to-write 1` and `min-replicas-max-lag 10` on the primary bound the damage: an isolated primary that hears from no replica for 10 seconds stops accepting writes, so at most about 10 seconds of writes are lost. Sentinel gives **availability with bounded loss**, not strong consistency; data that cannot tolerate any loss of acknowledged writes needs a system built on synchronous consensus.

## How it works internally

The replication stream is the same command protocol clients use, sent over a normal connection the replica opens to the primary. Replicas acknowledge their offset once per second with `REPLCONF ACK`, which is what `WAIT`, `lag` and `min-replicas-max-lag` read. The backlog is a fixed-size circular buffer, so it costs constant memory regardless of write rate; a larger write rate only shortens how long a disconnection it can cover.

In Redis Cluster, each node stores the full slot-to-node map and a configuration **epoch**; when two nodes claim the same slot, the higher epoch wins, which is how a promoted replica's ownership overrides the old primary's after a failover. Sentinel uses a similar epoch for its leader elections, so each failover attempt is uniquely numbered.

## Choosing a topology

| Need | Topology |
|---|---|
| Development, or a cache you can lose | Single instance |
| Read scaling and a manual standby | Primary + replicas |
| Automatic failover, dataset fits one machine | Primary + replicas + 3 Sentinels |
| Dataset or write rate beyond one machine | Redis Cluster, at least 3 primaries with replicas |

Cluster adds operational and application complexity (cluster-aware clients, hash tags, `CROSSSLOT` limits), so use Sentinel when one primary is enough. Managed services package one of these topologies for you; the guarantees above still apply.

## Common mistakes

**Reading your own write from a replica.** The replica may not have it yet. Route read-your-writes traffic to the primary.

**Believing `WAIT` makes writes durable.** It reports acknowledgements; it does not undo a write that timed out, and failover may still pick a replica without it.

**Too small a replication backlog.** Every brief disconnect becomes a full resync, which forks the primary and transfers the whole dataset. Size the backlog from write rate times expected outage.

**Two Sentinels, or Sentinels on the same host as Redis.** Losing one machine then loses the majority needed to fail over. Use three on independent hosts.

**Multi-key operations in a cluster without hash tags.** They fail with `CROSSSLOT`. Design key names with `{entity}` tags for data used together.

**Hard-coding the primary's address.** After failover it is a replica. Clients must discover the primary through Sentinel or the cluster slot map.

## Interview perspective

**"How does Redis replication work, and is it consistent?"** Explain PSYNC, backlog and full resync, then state clearly that it is asynchronous: replicas lag and failover can lose acknowledged writes. Mention `WAIT` and `min-replicas-to-write` as mitigations, not guarantees.

**"Why 16,384 slots instead of consistent hashing?"** Fixed slots make rebalancing a matter of moving whole slots and updating a small map, and keep the map small enough to gossip in every heartbeat. A good answer adds that 16,384 slots is far more than the recommended maximum of about 1,000 primaries, so slots stay fine-grained.

**"Sentinel or Cluster?"** Sentinel for failover when the data fits one primary; Cluster when it does not.

**Follow-up: "What is split-brain and how does Redis limit it?"** Majority election for failover, plus `min-replicas-to-write` to make an isolated primary stop accepting writes.

## Practice

1. Start a primary and a replica locally, write keys, and watch `INFO replication` on both. Kill the replica for a few seconds and check the primary's log to see whether it was a partial or full resync. Shrink `repl-backlog-size` and repeat.
2. Using `HashSlot.java`, design key names for a shopping cart and its line items so that a Lua script can update both in a cluster.
3. Set up three Sentinels and stop the primary. Time how long writes fail, and see which replica is promoted.

```quiz
Q: A client writes to the primary, gets OK, and the primary crashes 1 ms later. A replica is promoted. Is the write guaranteed to exist?
- [ ] Yes, OK means every replica has it
- [x] No, replication is asynchronous, so the write may not have reached any replica
- [ ] Yes, Sentinel replays the primary's AOF on the new primary
- [ ] No, unless the client used MULTI/EXEC
> The primary replies before replicating. If it fails before the write is streamed, the promoted
> replica never saw it. WAIT narrows the window but does not change the model; MULTI/EXEC is
> about isolation, not replication.
```

```quiz
Q: Why does a multi-key MSET on `user:1:name` and `user:2:name` fail in Redis Cluster, and how do you allow `user:1:name` and `user:1:email` together?
- [ ] Cluster forbids MSET; use separate SETs for both
- [x] The keys hash to different slots; name related keys with a hash tag such as `{user:1}:name` and `{user:1}:email`
- [ ] The keys must be on the same database number
- [ ] Use ASKING before MSET to allow cross-slot writes
> Multi-key operations need every key in one slot. Hash tags hash only the text inside braces,
> so all of one user's keys share a slot. ASKING is only for slot migration and does not allow
> cross-slot commands.
```

```quiz
Q: Five Sentinels monitor a primary with quorum 2. A network split leaves 2 Sentinels on one side, 3 on the other. Which side can perform a failover?
- [ ] Both, since each side reaches the quorum of 2
- [x] Only the side with 3, because the leader needs votes from a majority of all 5 Sentinels
- [ ] Neither, failover needs all 5
- [ ] The side that detected the failure first
> The quorum only decides that the primary is objectively down. Authorising the failover needs a
> majority (3 of 5), so the minority side can agree the primary is down but cannot promote a
> replica.
```

## Quick revision {#quick-revision}

- `REPLICAOF host port`; replicas read-only by default; replication ID + offset.
- `PSYNC`: partial resync from the backlog (`repl-backlog-size`, 1 MB default) or full resync via RDB (diskless by default in Redis 7).
- Asynchronous: replica lag, stale reads, acknowledged writes lost on failover.
- `WAIT n timeout` counts acknowledgements; `min-replicas-to-write` / `min-replicas-max-lag` stop an isolated primary taking writes.
- Read-your-writes from the primary; tolerant reads from replicas.
- Partitioning: range (hot spots), modulo (mass movement on resize), consistent hashing (~1/N moves), fixed slots.
- Cluster: 16,384 slots, `CRC16(key) mod 16384`, hash tags `{...}`, `MOVED` (update map) vs `ASK` (one-off during migration), bus port +10000, at least 3 primaries, only DB 0, `CROSSSLOT`.
- Sentinel: SDOWN, quorum gives ODOWN, majority elects leader, promote replica, clients ask `get-master-addr-by-name`; 3+ Sentinels on separate hosts.
- Split-brain loses writes on the isolated old primary; bounded by `min-replicas-*`.

## Key takeaways {#key-takeaways}

- Replication gives read capacity and a hot standby, but it is asynchronous, so replicas lag and failovers can lose acknowledged writes.
- Partial resync via the backlog keeps reconnections cheap; an undersized backlog turns them into full resyncs.
- Partitioning is needed when data or writes outgrow one machine; Redis Cluster does it with 16,384 fixed slots and client redirects.
- In a cluster, keys used together must share a slot, which you arrange with hash tags.
- Sentinel automates failover for a single primary through quorum detection and majority election; run at least three.
- Redis HA favours availability; design for bounded data loss rather than assuming none.
