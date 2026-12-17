---
summary: Replication keeps copies of the same data on several machines so a system survives failures, serves more reads and sits closer to its users. This lesson teaches how copies are kept in step (leaders, followers and replication logs), what synchronous and asynchronous replication each risk, when multiple leaders or no leader at all make sense, how read and write quorums work and where they fall short, how to measure and live with replication lag, and how conflicting writes are detected and merged.
difficulty: intermediate
minutes: 100
objectives:
  - Explain how a leader ships a replication log to followers, how a new follower is bootstrapped and how failover works, including its dangers
  - Compare synchronous, semi-synchronous and asynchronous replication on commit latency and data loss, and calculate both for a given setup
  - Choose between single-leader, multi-leader and leaderless replication for a workload and justify the choice
  - Calculate what a quorum configuration (N, W, R) tolerates and explain the edge cases where W + R > N still returns stale data
  - Estimate replication lag and its recovery time, and pick a conflict-resolution strategy (avoidance, last writer wins, version vectors, CRDTs) for a given kind of data
---

## Introduction

A database on one machine has a simple life: every read sees every earlier write, because there is only one copy. It also has a fragile one. When that machine's disk fails, data written since the last backup is gone. When it reboots for a security patch, the application is down. When it is in Virginia, a user in Singapore waits a quarter of a second for every query. And when reads grow beyond what one machine can serve, there is nowhere to send them.

**Replication** is keeping a copy of the same data on several machines, called **replicas**, connected by a network. It is the most common answer to all four problems: durability, availability, read capacity and distance. Almost every production database you will use replicates: PostgreSQL and MySQL with primaries and standbys, MongoDB with replica sets, Cassandra and DynamoDB across nodes and zones, etcd and ZooKeeper with consensus groups.

The difficulty is entirely in **changes**. Copying data that never changes is trivial. Keeping several copies in step while writes arrive continuously, machines crash and the network delays or loses messages is the hard part, and every replication design is a different answer to three questions: *who is allowed to accept a write*, *when is a write considered done*, and *what happens when two copies disagree*. This lesson works through those answers, with simulations you can run to see the data loss, latency and staleness each one produces.

## Before you start

- **Consistency vocabulary** — linearizability, eventual consistency, read-your-writes and the CAP and PACELC trade-offs. See [[d4-cap]]; this lesson refers to those terms without re-teaching them.
- **Availability and redundancy** — why a second copy helps and how availability multiplies. See [[d4-availability]] and [[d4-system-design-foundations]].
- **The write-ahead log** — databases record every change in an append-only log before applying it. See [[c7-wal]]. PostgreSQL's own replication features are covered hands-on in [[c7-replication]].
- **Latency numbers** — in-region round trips around a millisecond, cross-region tens to hundreds of milliseconds. See [[d4-performance-fundamentals]].

## The intuition: a teacher, a whiteboard and note-takers

Picture a lecture. The teacher writes on a whiteboard, and several students copy every line into notebooks. The whiteboard is the **leader**: it is the only place new lines are written. The notebooks are **followers**: they receive the same lines in the same order, a little later. Some students write fast and are one line behind; one is daydreaming and is ten lines behind. If you want to know what has been taught, the board is always current; a notebook is current only up to its owner's last line. That gap is **replication lag**.

Now the teacher faints. The class wants to continue, so they pick a student's notebook to become the new board. If they pick the fast student, almost nothing is lost. If they pick the daydreamer, the last ten lines vanish, even though the teacher wrote them and the class saw them. That is **failover** and its central danger. And if the teacher recovers and walks back in still writing on the old board while the class follows the new one, you have two boards disagreeing: **split brain**.

Two variations complete the picture. In **multi-leader** replication there are two classrooms, each with its own board, and the teachers swap notes at the end of each hour; if both wrote "today's homework" differently, someone must decide which version stands. In **leaderless** replication there is no board at all: each new line is written into several notebooks at once, and to read, you check several notebooks and trust the newest line you find.

The analogy stops working in one important way: students can see that the teacher fainted. Machines cannot reliably tell a crashed leader from a slow network. Every failover decision is made on a timeout, a guess, which is why failover can go wrong even when the software is perfect.

## Why replicate, and what replication is not

Replication serves four separate goals, and a design should say which ones it needs, because they lead to different configurations:

| Goal | What it requires | Example configuration |
|---|---|---|
| **Durability**: survive a disk or machine loss without losing acknowledged writes | At least one other copy has each write *before* the client is told it succeeded | A synchronous standby in another availability zone |
| **Availability**: keep serving when a machine is down | Another machine can take over quickly, with fresh enough data | Automatic failover to a standby |
| **Read scaling**: serve more reads than one machine can | Many copies that can answer reads, tolerating some staleness | Several asynchronous read replicas |
| **Latency**: serve users near them | Copies in several regions | A replica per region, possibly accepting writes there too |

> [!WARNING] Replication is not a backup
> Replication copies *every* change, including mistakes. A `DELETE` without a `WHERE` clause, a bad migration or a bug that corrupts rows reaches every replica within seconds. Backups and point-in-time recovery ([[c7-pitr]], [[c7-backup-restore]]) are what let you go back to before the mistake. You need both.

## How a replication log works

Followers stay in step by applying the leader's changes in the same order. There are three common ways to describe those changes, and the choice has practical consequences.

**Statement-based replication** ships the SQL statements themselves: the follower re-runs `UPDATE accounts SET balance = balance - 10 WHERE id = 7`. Simple and compact, but any statement whose result is not deterministic breaks it: `NOW()`, `RANDOM()`, auto-increment values that depend on concurrent inserts, or triggers with side effects. Older MySQL versions used it by default; modern setups use row-based logging instead.

**Physical (write-ahead log) shipping** sends the leader's low-level log: "these bytes changed in this disk page". This is how PostgreSQL streaming replication works ([[c7-streaming-replication]]). It is exact and efficient, because the log already exists for crash recovery. The cost is tight coupling: the follower must run a compatible database version with the same on-disk format, which complicates upgrades.

**Logical (row-based) replication** sends a description of each changed row: "row 7 in `accounts`: `balance` changed from 100 to 90". MySQL's row-based binary log and PostgreSQL's logical replication ([[c7-logical-replication]]) work this way. It is independent of storage format, so followers can run a different version, and external systems can consume it. This is the basis of **change data capture** (CDC), which streams database changes into caches, search indexes and analytics ([[d4-outbox-cdc]]).

### Adding a new follower

You cannot start a follower by replaying the log from the beginning of time; logs are truncated. Instead:

1. Take a **consistent snapshot** of the leader's data, ideally without locking writes, and note the exact log position it corresponds to (PostgreSQL calls it a log sequence number, MySQL a binary log coordinate or global transaction ID).
2. Copy the snapshot to the new follower.
3. The follower connects to the leader and requests every log entry *after* that position.
4. Once it has applied the backlog, it is **caught up** and follows the live log like any other follower.

The same steps let a follower that was offline for a while catch up, as long as the leader still has the log entries it missed. If the leader has already discarded them, the follower must be rebuilt from a fresh snapshot.

## Leader/follower architecture {#d4-leader-follower}

**Leader/follower replication** (also called primary/replica, primary/standby, or historically master/slave) designates one replica as the **leader**. Every write goes to the leader, which applies it and appends it to its replication log. The other replicas, the **followers**, receive that log and apply the entries in the same order. Reads can go to the leader (always current) or to followers (possibly behind).

```mermaid title="Single-leader replication"
flowchart LR
  APP["Application servers"] -->|"writes"| L[("Leader")]
  APP -->|"reads needing fresh data"| L
  APP -->|"reads tolerating lag"| F1[("Follower 1")]
  APP -->|"reads tolerating lag"| F2[("Follower 2")]
  L -->|"replication log"| F1
  L -->|"replication log"| F2
```

What to notice: writes have exactly one destination, so there is one order of writes and no write conflicts. Reads have a choice, and that choice is where freshness is traded for capacity.

### Why it is the default

A single leader makes the hard problems easy. Because one machine orders all writes, there are no concurrent conflicting writes to merge. Constraints such as uniqueness and foreign keys are checked in one place. Transactions work as on a single machine. Followers are interchangeable copies that can be added for read capacity. That is why PostgreSQL, MySQL, SQL Server, MongoDB replica sets, Redis and Kafka's partition replicas all use it.

Its limits are equally clear. **All writes pass through one machine**, so write throughput is capped by the leader; when that is not enough, you partition the data into shards, each with its own leader ([[d4-partitioning]]). **Users far from the leader pay a long round trip on every write.** And the leader is a special machine whose loss requires a **failover**.

### Failover, step by step

When the leader fails, a follower must be promoted. Whether done by a person or an automated tool (Patroni for PostgreSQL, Orchestrator for MySQL, built into MongoDB and Redis Sentinel), failover has the same steps:

1. **Detect the failure.** There is no reliable way to know a machine is dead, so systems use a **timeout**: if the leader has not answered heartbeats for, say, 10–30 seconds, it is presumed dead. Too short, and a slow garbage-collection pause or a busy network triggers needless failovers, which are risky in themselves. Too long, and writes are down for the whole timeout.
2. **Choose a new leader.** Usually the follower with the most recent data, to minimise lost writes. In consensus-based systems the replicas vote, and only a candidate whose log is at least as up to date as a majority's can win ([[d4-leader-election]], [[d4-raft]]).
3. **Reconfigure the system.** Clients, proxies and the other followers must start sending writes to the new leader and replicating from it. Service discovery or a virtual IP address usually does this.
4. **Fence the old leader.** If the old leader comes back, or was never really dead (only cut off), it must not keep accepting writes. Systems use **fencing tokens** (a number that increases with each new leader, which storage checks and rejects when it is old) or forcibly cut off the old node's access ([[d4-split-brain-fencing]]).

### What goes wrong in failover

- **Lost writes.** With asynchronous replication, the new leader may not have the last writes the old one acknowledged. Those writes are gone, even though clients were told "success". The hands-on simulation below measures this.
- **Reused identifiers.** If the old leader handed out auto-increment IDs 1001–1005 that never reached the new leader, the new leader hands out 1001–1005 again, for different rows. Any other system (a cache, a search index, a payment provider) that saw the old IDs now points at the wrong records. This exact pattern has caused real production incidents in which users saw other users' data.
- **Split brain.** Two nodes both act as leader and accept conflicting writes. Without fencing, data diverges in ways that are hard to repair.
- **Flapping.** A timeout set too low causes failovers during load spikes, each of which adds load (clients reconnect, caches go cold), which causes more timeouts.

Because of these risks, some teams prefer to fail over manually for databases, accepting a few minutes of write downtime in exchange for a human checking for lag and split brain first. Others automate failover but require synchronous replication so that the promoted node has every acknowledged write.

```quiz
Q: An automated failover promotes the follower that was 3 seconds behind the old leader. The old leader then reboots and rejoins as a follower. What is the correct handling of the 3 seconds of writes that only the old leader had?
- [ ] Replay them on the new leader, since they were acknowledged to clients
- [x] They are discarded (or set aside for manual review); replaying them blindly can conflict with writes the new leader has accepted since
- [ ] Keep the old leader's version of each row, since it was the original leader
- [ ] Nothing; asynchronous replication guarantees the new leader already has them
> After promotion, the new leader has accepted its own writes, possibly to the same rows and reusing the same generated IDs. Blindly replaying the old leader's unreplicated writes could overwrite newer data or create duplicates. Databases therefore discard them when the old leader rejoins (PostgreSQL's `pg_rewind` rewinds the old primary to the point of divergence), and careful operators save them for manual reconciliation. Asynchronous replication makes exactly this loss possible; it does not prevent it.
```

## Synchronous vs asynchronous replication {#d4-sync-async-replication}

When the leader receives a write, it must decide when to tell the client "done". That single decision sets the trade-off between **commit latency** and **data loss on failover**.

- **Asynchronous replication**: the leader commits locally, replies to the client, and ships the change to followers in the background. Fast, and a slow or dead follower never blocks writes. But writes acknowledged in the last moments before a leader crash may exist nowhere else.
- **Synchronous replication**: the leader waits until a follower confirms it has the write before replying. An acknowledged write is on at least two machines, so a crash of the leader loses nothing, *provided failover promotes a follower that confirmed*. The cost is a network round trip added to every commit, and if the synchronous follower is down or slow, writes block.
- **Semi-synchronous replication**: in practice, "all followers synchronous" is rare because any one slow follower would stall every write. Instead, the leader waits for *one* (or *any k*) of the followers, and the rest are asynchronous. This guarantees every acknowledged write is on at least two machines while tolerating a slow follower.

The amount of data a system may lose in a failure is its **recovery point objective (RPO)**, and the time it takes to recover is its **recovery time objective (RTO)** ([[d7-rto-rpo]]). Asynchronous replication gives an RPO roughly equal to the replication lag at the moment of the crash. Synchronous replication to the promoted node gives an RPO of zero.

### Real settings

**PostgreSQL** controls this per transaction with `synchronous_commit`, combined with `synchronous_standby_names` listing which standbys count. The values, from weakest to strongest: `off` (do not even wait for the local disk flush), `local` (local flush only), `remote_write` (standby has received the data and written it to its operating system), `on` (standby has flushed it to disk; the default when a synchronous standby is configured) and `remote_apply` (standby has applied it, so a read there sees it). Since PostgreSQL 10, `synchronous_standby_names = 'ANY 1 (s1, s2)'` waits for any one of the listed standbys, a quorum form of semi-synchronous replication. If every listed synchronous standby is unavailable, commits wait, so production setups list more than one.

**MySQL** offers a semi-synchronous replication plugin in which the source waits for at least one replica to acknowledge receipt. Its "lossless" wait point (the default since 5.7) waits *before* the commit becomes visible to other clients. Crucially, if no replica acknowledges within a timeout (10 seconds by default), MySQL **falls back to asynchronous replication** and continues. That keeps writes available but silently removes the durability guarantee until a replica returns, which you must monitor.

### Hands-on: what each mode costs and loses

The simulation below models a leader taking one write every 10 ms. Follower F1 is in another availability zone and has each write 25 ms after the leader; F2 is in another region and has it after 120 ms. At t = 1,000 ms the leader dies. For each mode it reports the commit latency, how many writes clients were told succeeded ("acked"), how many were committed on the leader but whose clients never got an answer ("in doubt"), and how many acknowledged writes are missing after promoting the most up-to-date follower, or after promoting F2 by mistake.

```js title="failover-modes.js"
// A leader takes one write every 10 ms and ships its log to two followers.
// F1 (another zone) applies a write 25 ms after the leader; F2 (another region) 120 ms.
// At t = 1000 ms the leader dies. What did clients hear, and what survives failover?
const DELAY = { F1: 25, F2: 120 };               // leader -> follower, one way
const CRASH = 1000;
const writes = [];
for (let t = 10; t <= CRASH; t += 10) writes.push(t);

function ackTime(t, mode) {
  const rtt = f => 2 * DELAY[f];                  // ship the entry, hear the ack back
  if (mode === 'async') return t + 1;             // local disk flush only
  // semi-sync: the first follower ack is enough
  if (mode === 'semi-sync') return t + Math.min(rtt('F1'), rtt('F2'));
  return t + Math.max(rtt('F1'), rtt('F2'));      // sync: wait for every follower
}
const hasWrite = (f, t) => t + DELAY[f] <= CRASH; // did the entry arrive before the crash?

for (const mode of ['async', 'semi-sync', 'sync-all']) {
  const acked = writes.filter(t => ackTime(t, mode) <= CRASH);
  const inDoubt = writes.length - acked.length;   // committed locally, client never told
  // failover promotes the follower with the most writes
  const best = ['F1', 'F2'].sort((a, b) =>
    writes.filter(t => hasWrite(b, t)).length - writes.filter(t => hasWrite(a, t)).length)[0];
  const lost = acked.filter(t => !hasWrite(best, t));
  const lostIfF2 = acked.filter(t => !hasWrite('F2', t));
  const latency = ackTime(0, mode);
  console.log(`${mode.padEnd(9)} commit ${String(latency).padStart(3)} ms | acked ` +
    `${String(acked.length).padStart(3)} | in doubt ${inDoubt} | promote ${best}: ` +
    `acked-but-lost ${lost.length} | promote F2 instead: lost ${lostIfF2.length}`);
}
```

```output
async     commit   1 ms | acked  99 | in doubt 1 | promote F1: acked-but-lost 2 | promote F2 instead: lost 11
semi-sync commit  50 ms | acked  95 | in doubt 5 | promote F1: acked-but-lost 0 | promote F2 instead: lost 7
sync-all  commit 240 ms | acked  76 | in doubt 24 | promote F1: acked-but-lost 0 | promote F2 instead: lost 0
```

Read it row by row.

- **Async** commits in 1 ms and loses 2 acknowledged writes even with the best possible promotion, and 11 if the cross-region follower is promoted. Those are writes whose users saw "saved".
- **Semi-sync** commits in 50 ms (one round trip to the nearer follower) and loses nothing, *if* F1 is promoted. Promote F2, which never acknowledged anything, and 7 acknowledged writes vanish. Semi-synchronous replication only protects you when failover is wired to promote a node that was in the synchronous set. PostgreSQL tools such as Patroni enforce exactly that rule.
- **Sync-all** never loses an acknowledged write whichever follower is promoted, but every commit waits 240 ms for the cross-region follower, and if F2 slows down or dies, every write in the system waits with it.
- **"In doubt" writes exist in every mode.** They are on the leader but the client got no answer, so the client cannot know whether they happened. The client's only safe move is to retry, which is why write APIs need idempotency keys ([[d4-idempotency]]).

### Worked estimate: commit latency and loss window

Assumptions: 5,000 writes per second; a standby in another zone of the same region with a 1 ms round trip; a standby in another region with a 70 ms round trip; typical asynchronous lag 200 ms; local disk flush 0.5 ms.

- **Async to both**: commit ≈ 0.5 ms. Writes at risk on a leader crash ≈ 5,000 per second × 0.2 s = **about 1,000 acknowledged writes**.
- **Synchronous to the same-region standby, async to the remote one**: commit ≈ 0.5 + 1 ≈ 1.5 ms. Loss on a single-machine failure: zero. Loss if the *whole region* is lost: about the remote lag, again roughly 1,000 writes.
- **Synchronous to the remote standby**: commit ≈ 70 ms or more. A connection that commits transactions one after another now manages at most about 1,000 / 70 ≈ 14 commits per second; total throughput needs many concurrent connections, and any lock held across a commit is held 70 ms longer.

The middle row is the common production answer: synchronous inside a region for machine failures, asynchronous across regions for disasters, with the cross-region RPO stated explicitly.

```quiz
Q: A PostgreSQL primary has one synchronous standby (synchronous_commit = on, synchronous_standby_names = 's1'). The standby's disk fails. What happens to writes, and what is the usual fix?
- [ ] Writes continue asynchronously, exactly as MySQL semi-sync does after its timeout
- [x] Commits wait indefinitely for s1; the fix is to list several standbys with ANY 1 or FIRST 1 so another can acknowledge
- [ ] The primary automatically promotes itself to a new cluster
- [ ] Writes are rejected with an error and the application must retry later
> With a single named synchronous standby, PostgreSQL will not report a commit as done until that standby confirms, so commits block until it returns or the setting is changed. This is the availability price of synchronous replication. Listing two or more candidates (for example `ANY 1 (s1, s2)`) lets any healthy one acknowledge. Falling back to asynchronous after a timeout is MySQL semi-sync's behaviour, not PostgreSQL's default.
```

## Single-leader vs multi-leader {#d4-single-multi-leader}

**Single-leader** replication routes every write through one node. **Multi-leader** (also called multi-master or active-active) replication lets several nodes accept writes, each replicating its changes to the others. A third family, **leaderless** replication, lets any replica accept writes and uses quorums; it gets its own section next. The choice comes down to where writes need to be accepted and how much conflict handling you can afford.

### When one leader is not enough

Multi-leader replication earns its complexity in three situations:

- **Several regions, each needing fast writes.** With one leader in the US, a European user's every write crosses the Atlantic. With a leader per region, writes are local, and regions replicate to each other asynchronously. A region can also keep accepting writes while cut off from the others, which is the AP choice from [[d4-cap]].
- **Clients that work offline.** A calendar app on a phone, a notes app on a laptop: each device is effectively a leader with its own local database, syncing when it reconnects. Every device is a replica, and the sync lag can be days.
- **Collaborative editing.** In a shared document, each user's editor applies changes locally and immediately, then exchanges them. Locking the document so only one person types would make it unusable.

### The price: write conflicts

With two leaders, two users can change the same record at the same time in different places, and both writes succeed locally. When they replicate, the system has a **write conflict** that a single leader would have prevented by ordering the writes. Conflicts are detected asynchronously, long after both users were told "saved", so there is no chance to ask either user to retry. How conflicts are resolved is the subject of [[d4-conflict-resolution]] below.

Multi-leader setups also lose features that depend on a single order: auto-increment keys (two leaders hand out the same number unless ranges are split), uniqueness checks (two leaders can each accept the same username), and triggers or constraints that look at other rows.

### Replication topologies

Leaders must forward each other's writes. The shape of that forwarding is the **topology**.

```mermaid title="Multi-leader topologies"
flowchart LR
  subgraph ring ["Circular"]
    R1["L1"] --> R2["L2"] --> R3["L3"] --> R1
  end
  subgraph star ["Star"]
    S0["Hub"] --> S1["L1"]
    S0 --> S2["L2"]
    S1 --> S0
    S2 --> S0
  end
  subgraph mesh ["All-to-all"]
    M1["L1"] <--> M2["L2"]
    M2 <--> M3["L3"]
    M1 <--> M3
  end
```

What to notice: in the circular and star shapes, a write passes through intermediate nodes, so one failed node can stop replication for others until the topology is repaired. All-to-all is more resilient, but writes can travel different paths and arrive in different orders: an update to a row can overtake the insert that created it at some leader. Handling that requires tracking causal order (version vectors, from [[d4-cap]]'s causal consistency section). Each write is also tagged with the leaders it has passed through, so a node does not apply its own write again when it comes back around a loop.

### Comparison

| | Single-leader | Multi-leader | Leaderless |
|---|---|---|---|
| Who accepts writes | One leader | Each leader (per region or device) | Any replica; client or coordinator sends to several |
| Write latency for distant users | High (trip to the leader) | Low (local leader) | Low with local quorums |
| Write conflicts | None (one order) | Yes; must be resolved | Yes; must be resolved |
| Behaviour when cut off | Minority side cannot write | Each side keeps writing | Writes succeed if enough replicas reachable |
| Uniqueness, auto-increment, transactions | Easy | Hard or impossible across leaders | Hard or impossible |
| Typical systems | PostgreSQL, MySQL, MongoDB, Redis | Multi-region setups with conflict handling, CouchDB and offline-first apps, collaborative editors | Cassandra, Riak, ScyllaDB, the original Amazon Dynamo design |
| Choose this when... | The default: writes fit on one leader per shard and a write round trip to it is acceptable | Writes must be local in several regions or devices, and the data can be merged | Very high write availability and tunable consistency matter more than transactions |

> [!TIP] Avoid conflicts before you resolve them
> The cheapest conflict is one that cannot happen. Many "multi-leader" systems give each record a **home leader**: a user's data is written only in the region where the user lives. Writes for that user always go to one place, so they never conflict, yet different users' writes are spread across regions. Conflicts only appear when the home changes (the user travels, or a region fails over), and that is rare enough to handle carefully.

## Read/write quorums {#d4-quorums}

In **leaderless** replication there is no single node that orders writes. Instead, each write is sent to several replicas and each read asks several replicas. A **quorum** is the minimum number of replicas that must respond for the operation to count. The Amazon Dynamo paper (2007) popularised this design, and Cassandra, Riak and ScyllaDB follow it.

Three numbers describe a configuration:

- **N**: the number of replicas holding each piece of data (the replication factor).
- **W**: how many replicas must acknowledge a write before it counts as successful.
- **R**: how many replicas must answer a read; the client or coordinator returns the newest version among their answers.

### Why W + R > N helps

If every write reaches at least W replicas and every read asks at least R replicas, and W + R > N, then the two sets must share at least one replica: there are not enough replicas for them to miss each other. That shared replica has the latest successful write, so the read sees it (as long as versions can be compared, which is what timestamps or version numbers on each value are for).

```mermaid title="Quorum overlap with N = 3, W = 2, R = 2"
flowchart LR
  W["Write v2 (needs 2 acks)"] --> A["Replica A: v2"]
  W --> B["Replica B: v2"]
  W -.->|"not yet"| C["Replica C: v1"]
  RD["Read (asks 2)"] --> B
  RD --> C
  B -->|"v2"| RES["Newest wins: v2"]
  C -->|"v1"| RES
```

What to notice: the read happened to miss A, but it could not also miss B, because 2 + 2 > 3. Replica C is behind and returned v1, and the reader picked v2 because its version is newer.

The configuration also says how many failures each operation tolerates: writes can succeed with up to N − W replicas down, and reads with up to N − R down. With N = 3, W = 2, R = 2, either operation survives one replica down. With N = 5, W = 3, R = 3, they survive two.

### Hands-on: staleness and latency for six configurations

This simulation writes a new version to N = 3 replicas, waits for W acknowledgements, then *immediately* reads from R randomly chosen replicas: the worst case for staleness. Each round trip takes 2–5 ms, except that 5% of the time a replica is slow (100 ms extra, as in a garbage-collection pause or a busy disk). It runs 20,000 trials per configuration with a fixed seed.

```js title="quorum-sim.js"
// Leaderless store, N = 3 replicas. A client writes version 2 over version 1, waits
// for W acks, then at once reads R randomly chosen replicas and keeps the newest version.
function mulberry32(seed) {
  return function () {
    seed |= 0; seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const N = 3, TRIALS = 20000;
// a round trip is usually 2-5 ms; 5% of the time the replica is slow (GC pause, busy disk)
const delay = rand => 2 + rand() * 3 + (rand() < 0.05 ? 100 : 0);
const kth = (arr, k) => [...arr].sort((a, b) => a - b)[k - 1];

function trial(W, R, rand) {
  const arrive = Array.from({ length: N }, () => delay(rand));  // when each replica has v2
  const ackAt = kth(arrive, W);                                  // the W-th ack ends the write
  // pick R replicas to read from
  const chosen = [0, 1, 2].sort(() => rand() - 0.5).slice(0, R);
  const readRtt = chosen.map(() => delay(rand));
  // a replica returns v2 if the write reached it before the read request did
  const fresh = chosen.some((i, j) => arrive[i] <= ackAt + readRtt[j] / 2);
  return { ackAt, readMs: Math.max(...readRtt), stale: !fresh };
}

console.log(' W R  W+R>N  write avg  read avg  stale reads  ok with 1 node down');
for (const [W, R] of [[1, 1], [2, 1], [1, 2], [2, 2], [3, 1], [1, 3]]) {
  const rand = mulberry32(7);
  let w = 0, r = 0, stale = 0;
  for (let i = 0; i < TRIALS; i++) {
    const res = trial(W, R, rand);
    w += res.ackAt; r += res.readMs; stale += res.stale;
  }
  const down = W <= N - 1 && R <= N - 1 ? 'reads+writes'
    : W <= N - 1 ? 'writes only' : R <= N - 1 ? 'reads only' : 'neither';
  console.log(` ${W} ${R}  ${W + R > N ? 'yes' : 'no '}    ` +
    `${(w / TRIALS).toFixed(1).padStart(6)} ms ${(r / TRIALS).toFixed(1).padStart(6)} ms` +
    `  ${(100 * stale / TRIALS).toFixed(2).padStart(6)}%     ${down}`);
}
```

```output
 W R  W+R>N  write avg  read avg  stale reads  ok with 1 node down
 1 1  no        2.8 ms    8.7 ms   19.25%     reads+writes
 2 1  no        4.2 ms    8.7 ms    7.37%     reads+writes
 1 2  no        2.8 ms   13.7 ms    2.79%     reads+writes
 2 2  yes       4.3 ms   13.7 ms    0.00%     reads+writes
 3 1  yes      18.4 ms    8.7 ms    0.00%     reads only
 1 3  yes       2.8 ms   18.3 ms    0.00%     writes only
```

What the numbers show:

- **Every configuration with W + R > N returned zero stale reads**, and every one without it returned some. With `W = 1, R = 1`, about one read in five immediately after a write is stale.
- **Waiting for more replicas costs tail latency, not average speed.** `W = 3` averages 18.4 ms, four times `W = 2`, because a write must wait for the slowest of three, and with three replicas the chance that at least one is in a slow moment is about 14%. Reads with `R = 3` show the same effect.
- **`W = 2, R = 2` is the balanced choice**: no stale reads in this experiment, moderate latency, and both reads and writes survive one replica down. That is why Cassandra's `QUORUM` level with replication factor 3 is so common.
- **`W = N` or `R = N` gives up availability**: a single replica down blocks every write (or read).

> [!TIP] Try changing it
> Set `N = 5` (and change `[0, 1, 2]` to `[0, 1, 2, 3, 4]`), then compare `W = 3, R = 3` with `W = 2, R = 2`. Count how many failures each tolerates and how much staleness the second one lets through.

### Read repair, anti-entropy, sloppy quorums and hinted handoff

A replica that missed a write (it was down, or slow) must catch up somehow. Leaderless systems use two mechanisms:

- **Read repair**: when a read collects answers and sees that one replica returned an older version, the coordinator writes the newer version back to it. Data that is read often is repaired quickly; rarely read data may stay stale.
- **Anti-entropy**: a background process compares replicas and copies missing data. To avoid comparing every row, replicas build **Merkle trees** (trees of hashes, where each parent is the hash of its children); two replicas compare root hashes and descend only into branches that differ. Cassandra's `nodetool repair` works this way.

During a failure, a write may not be able to reach W of its N designated replicas. A **sloppy quorum** accepts acknowledgements from *other* reachable nodes instead, which hold the data temporarily, and **hinted handoff** has them forward it to the right replicas once those return. This increases write availability, but a sloppy quorum is not a real quorum: the W nodes that acknowledged may not overlap with the R designated nodes a later read contacts, so the overlap guarantee is gone until handoff completes. Riak enables sloppy quorums by default; Cassandra stores hints for down replicas but does not count them toward the consistency level (except its special `ANY` level).

### Where W + R > N is not enough

The simulation shows quorums working in the easy case: one writer, no failures during the write, comparable versions. Real systems hit these edge cases, which is why quorum reads and writes in Dynamo-style stores are **not linearizable** by default:

- **Concurrent writes** to the same key from two clients can reach different replicas in different orders. If the store resolves them by last writer wins on timestamps, one write is silently dropped, and with clock skew it may be the later one.
- **A write that fails** (fewer than W acknowledgements) is not rolled back on the replicas that did accept it. A later read may or may not see it.
- **A read concurrent with a write** may see the new value from one replica, and a subsequent read may then see the old value from two others: the reads are not monotonic.
- **A replica restored from an older copy** after a disk failure can reduce the number of replicas holding a write below W.
- **Sloppy quorums**, as above, break the overlap.

Stronger guarantees need more: making quorum reads linearizable requires the reader to write back what it read to a quorum before returning (the approach in the Attiya, Bar-Noy and Dolev algorithm, 1995), and compare-and-set needs consensus. Cassandra offers that through Paxos-based lightweight transactions, at several times the latency of a normal write.

```quiz
Q: A cluster has N = 5, W = 3, R = 3, with each node independently unavailable 1% of the time. Which statement is correct?
- [ ] Writes fail whenever any one node is down
- [x] Reads and writes both tolerate two nodes down, and W + R > N, but concurrent writes to one key can still lose a write under last-writer-wins
- [ ] Because W + R > N, the system is linearizable
- [ ] Reads tolerate four nodes down because R is less than N
> A write needs 3 of 5 acknowledgements, so it survives 5 − 3 = 2 nodes down; reads likewise. The probability of three or more nodes down at once with 1% each is tiny (about 10 × 0.01³ ≈ 0.001%). The overlap (3 + 3 > 5) means a read sees the latest *successful* write in the simple case, but quorums alone do not order concurrent writes or roll back partial ones, so they are not linearizable. Reads need 3 answers, so they tolerate only 2 nodes down, not 4.
```

## Replication lag and stale reads {#d4-replication-lag}

**Replication lag** is the delay between a write being committed on the leader and the same write being visible on a follower. With asynchronous replication it is never zero, and it is the source of every stale read. On a healthy system in one region, lag is usually well under a second; across regions it is at least the one-way network delay (tens of milliseconds) plus apply time; under heavy load, during a long-running query on the follower, or after a network outage, it can grow to minutes or hours.

### Why lag grows

- **Apply throughput below write throughput.** A follower applies changes at some rate. If the leader produces changes faster, for a few minutes during a batch job, the backlog grows. Some followers apply changes in a single thread while the leader wrote them with many concurrent connections, which makes this more likely; modern versions of MySQL and PostgreSQL apply in parallel to varying degrees.
- **Contention on the follower.** Heavy read queries compete for disk and CPU with the replay process. In PostgreSQL, a long query on a hot standby can also force replay to pause so that rows the query needs are not removed underneath it (controlled by `max_standby_streaming_delay` and `hot_standby_feedback`).
- **Network problems.** Packet loss or a saturated cross-region link slows shipping, and after a partition heals the follower has a backlog to drain.
- **Large transactions.** A single transaction updating millions of rows may only be applied on the follower after it commits on the leader, creating a burst of lag.

### Measuring lag

Measure it continuously and alert on it: PostgreSQL's `pg_stat_replication` view on the primary shows `write_lag`, `flush_lag` and `replay_lag` per standby (since version 10); MySQL reports `Seconds_Behind_Source` (older versions `Seconds_Behind_Master`), which is approximate. The most reliable method is a **heartbeat row**: the leader writes the current time into a table every second, and each follower reports *now minus the newest heartbeat it has applied*. That measures what users actually experience.

### Worked estimate: how long until a follower catches up?

Assumptions: the leader normally generates 20 MB of log per second; the follower can apply 25 MB per second. A nightly batch job raises log generation to 40 MB per second for 10 minutes.

1. **During the batch**: the backlog grows at 40 − 25 = 15 MB per second. After 600 seconds the backlog is 15 × 600 = **9,000 MB** (9 GB).
2. **Lag at the end of the batch**: the follower is 9,000 MB behind and applies 25 MB per second, but the leader is still producing 20 MB per second, so it gains on the leader at only 25 − 20 = 5 MB per second.
3. **Time to drain**: 9,000 / 5 = **1,800 seconds, 30 minutes** after the batch ends, during which lag shrinks from several minutes toward zero.
4. **The lesson**: headroom matters more than average speed. A follower with only 25% more apply capacity than normal traffic takes three times as long to recover as the spike lasted. Either give followers more headroom, throttle the batch job, or route reads that need freshness away from lagging followers.

The same arithmetic applies to any backlog: growth rate is input minus processing; drain rate is processing minus ongoing input.

### Living with lag

The user-facing anomalies (missing your own write, data going backwards, effects before causes) and their fixes (reads from the leader after a write, sticky routing, version tokens, causal tracking) are taught in [[d4-session-guarantees]] and [[d4-causal-consistency]], with a simulation. At the infrastructure level, add:

- **Lag-aware routing**: a load balancer or driver that stops sending reads to a follower whose lag exceeds a threshold (say 5 seconds), so one slow follower does not serve badly stale data.
- **Bounded staleness reads**: some systems let a read say "at most 10 seconds stale" and choose a replica that satisfies it.
- **Watch the leader's disk.** In PostgreSQL, a replication slot keeps write-ahead log on the primary until its consumer confirms it. A follower or CDC consumer that stops consuming makes log pile up until the primary's disk fills and the primary stops. Since PostgreSQL 13, `max_slot_wal_keep_size` caps this.

```quiz
Q: A follower applies 30 MB/s of log; normal traffic produces 27 MB/s. A data import raises log generation to 36 MB/s for 20 minutes. About how long after the import ends will the follower catch up?
- [ ] About 2 minutes
- [ ] About 20 minutes, the same as the import
- [x] About 40 minutes
- [ ] It never catches up
> During the import the backlog grows at 36 − 30 = 6 MB/s for 1,200 s, reaching 7,200 MB. Afterwards the follower gains on the leader at only 30 − 27 = 3 MB/s, so draining takes 7,200 / 3 = 2,400 s, about 40 minutes. "The same as the import" would only be true if the drain rate equalled the growth rate; here the follower has little headroom over normal traffic, so recovery takes twice as long as the spike. It does catch up, because apply capacity exceeds normal traffic.
```

## Conflict detection and resolution {#d4-conflict-resolution}

A **write conflict** happens when two replicas accept different writes to the same data without either having seen the other. It is unavoidable in multi-leader and leaderless replication, and in any system that lets clients write while offline. **Conflict resolution** is the rule, built into the database or written by you, that turns the two versions into one. There are four broad strategies, in rough order of how much they preserve.

### 1. Avoid conflicts

Route all writes for one record to one place (a home region per user, one leader per shard), as described in the single-versus-multi-leader section. This turns most of the problem into routing and is the first thing to try.

### 2. Last writer wins (LWW)

Attach a timestamp to every write and keep the one with the largest. Every replica applies the same rule, so they converge, and it needs no application code. Cassandra resolves conflicting cell values this way, and DynamoDB global tables have historically reconciled concurrent cross-region updates by last writer wins.

The cost is **silent data loss**: the losing write disappears, though its client was told it succeeded. Worse, "last" is judged by clocks, and server clocks drift by milliseconds or more even with time synchronisation ([[d4-distributed-time]]), so an earlier write from a fast clock can beat a later write from a slow one. LWW is safe for data that is replaced wholesale and where losing a concurrent update is harmless: a cached value, a "last seen" timestamp, an immutable record written once with a unique key.

### 3. Detect concurrency and merge

To merge instead of discard, the system must first know whether two versions are **concurrent** (neither saw the other, so both must be kept) or **ordered** (one was written after seeing the other, so the newer simply replaces the older). Timestamps cannot tell the difference. **Version vectors** can: each version carries one counter per replica, counting the writes that replica had seen. If every counter in A is at least the counter in B, then A has seen everything B has, and A replaces B. If each has a counter bigger than the other's, they are concurrent. Riak, for example, keeps concurrent versions as **siblings** and returns them all to the application, which merges them and writes back the result.

What the merge does is application-specific. For a shopping cart, the union of items. For a document, a three-way merge, as in version control. For a booking, possibly "keep the first and refund the second", a compensating action ([[d4-compensation]]).

### 4. Use data types that merge themselves

**Conflict-free replicated data types (CRDTs)** are data structures whose merge function is guaranteed to converge regardless of the order or number of times updates are merged: it is commutative, associative and idempotent. Examples:

- **Grow-only counter (G-counter)**: each replica counts only its own increments; merge takes the maximum per replica; the value is the sum. A **PN-counter** pairs two of them to allow decrements.
- **Observed-remove set (OR-set)**: adds and removes are tagged so that "add" and "remove" of the same element concurrently resolve predictably (an add that the remove did not see survives).
- **Last-writer-wins register**, **multi-value register**, and sequence CRDTs for collaborative text.

Redis Enterprise's active-active databases, Riak's data types, and collaborative-editing libraries such as Automerge and Yjs are built on CRDTs. Google Docs-style editors historically used a related technique, **operational transformation**, which transforms concurrent edits against each other through a central server.

### Hands-on: three ways to merge

```js title="conflict-resolution.js"
// Two leaders, US and EU, accept writes to the same data while out of contact.
// Three ways to merge their copies when they reconnect.

// 1. Last writer wins (LWW): keep the value with the larger wall-clock timestamp.
// The EU server's clock runs 40 ms fast, so its earlier edit looks later.
const us = { cart: ['book'], ts: 1000 };          // real time 1000, clock says 1000
const eu = { cart: ['pen'], ts: 990 + 40 };       // real time 990, clock says 1030
const lww = us.ts >= eu.ts ? us : eu;
console.log(`LWW keeps ${JSON.stringify(lww.cart)}; the other edit is silently dropped`);

// 2. Version vectors: one counter per leader. Compare to see if one write saw the other.
function compare(a, b) {
  const keys = new Set([...Object.keys(a), ...Object.keys(b)]);
  let aBigger = false, bBigger = false;
  for (const k of keys) {
    if ((a[k] || 0) > (b[k] || 0)) aBigger = true;
    if ((b[k] || 0) > (a[k] || 0)) bBigger = true;
  }
  if (aBigger && bBigger) return 'concurrent';
  return aBigger ? 'a newer' : bBigger ? 'b newer' : 'same';
}
const vUS = { US: 2, EU: 1 }, vEU = { US: 1, EU: 2 }, vLater = { US: 3, EU: 2 };
console.log(`{US:2,EU:1} vs {US:1,EU:2}: ${compare(vUS, vEU)} -> keep both, merge`);
const merged = [...new Set([...us.cart, ...eu.cart])].sort();
console.log(`  merged cart (union): ${JSON.stringify(merged)}`);
console.log(`{US:3,EU:2} vs {US:2,EU:1}: ${compare(vLater, vUS)} -> safe to overwrite`);

// 3. A grow-only counter CRDT: each leader counts its own increments; merge = max per slot.
const likesUS = { US: 0, EU: 0 }, likesEU = { US: 0, EU: 0 };
for (let i = 0; i < 7; i++) likesUS.US++;         // 7 likes arrive in the US
for (let i = 0; i < 5; i++) likesEU.EU++;         // 5 likes arrive in the EU
const naive = Math.max(7, 5);                     // "newest total wins" loses increments
const crdt = { US: Math.max(likesUS.US, likesEU.US), EU: Math.max(likesUS.EU, likesEU.EU) };
const total = Object.values(crdt).reduce((s, x) => s + x, 0);
console.log(`likes: overwrite-merge says ${naive}, G-counter says ${total} ` +
  `(${JSON.stringify(crdt)})`);
// merging again, or in the other order, changes nothing: the merge is idempotent
const again = { US: Math.max(crdt.US, likesUS.US), EU: Math.max(crdt.EU, likesUS.EU) };
console.log(`merge repeated: ${JSON.stringify(again)}`);
```

```output
LWW keeps ["pen"]; the other edit is silently dropped
{US:2,EU:1} vs {US:1,EU:2}: concurrent -> keep both, merge
  merged cart (union): ["book","pen"]
{US:3,EU:2} vs {US:2,EU:1}: a newer -> safe to overwrite
likes: overwrite-merge says 7, G-counter says 12 ({"US":7,"EU":5})
merge repeated: {"US":7,"EU":5}
```

What to take from it:

- **LWW kept the EU edit**, which happened 10 ms *earlier* in real time, because the EU clock was 40 ms fast. The US edit is gone without any error.
- **Version vectors told the two cases apart.** The first pair is concurrent, so both are kept and merged; the second pair is ordered, so overwriting is correct and no merge is needed.
- **The union merge has a known flaw**: if one side *removed* an item while the other added something, a plain union brings the removed item back. The Dynamo paper reported exactly this with shopping carts: deleted items could reappear. Fixing it needs remove markers (tombstones) or an OR-set.
- **The G-counter got 12**, the true number of likes, where "keep the bigger total" got 7. Repeating the merge changed nothing, which is what lets replicas exchange state any number of times, in any order, safely.

### Choosing a strategy

| Strategy | Data loss | Application effort | Metadata cost | Choose this when... |
|---|---|---|---|---|
| Avoidance (home leader) | None normally | Routing logic | None | Records have a natural owner (user, tenant, shard) |
| Last writer wins | Concurrent writes silently lost; clock skew picks the wrong one | None | A timestamp | Values are replaced wholesale and losing a concurrent update is harmless |
| Version vectors + application merge | None if the merge is right | High: a merge per data type | A vector per value | The data has a meaningful merge (carts, documents, sets) |
| CRDTs | None, by construction | Low to moderate: choose the right type | Can be large (per-replica counters, tombstones) | Counters, sets, collaborative text, offline-first apps |
| Compensation after the fact | Business-level (refunds, apologies) | Workflow and support processes | Audit log | Conflicts are rare and each one can be handled by a business process |

## Failure walkthroughs

### The leader crashes with asynchronous followers

Setup: a PostgreSQL primary in zone A with two asynchronous standbys in zones B and C, automated failover with a 15-second detection timeout. Write rate 2,000 per second; typical lag 100 ms on B, 400 ms on C.

1. **10:00:00.000** — The primary's machine loses power. In-flight transactions with no response are in doubt for their clients.
2. **10:00:00–10:00:15** — Writes fail or hang; clients retry with backoff. Reads from the standbys continue, serving data as of the crash.
3. **10:00:15** — The failover tool declares the primary dead. It compares the standbys' replay positions: B has applied more, so B is chosen.
4. **10:00:16** — B is promoted. Writes acknowledged in roughly the last 100 ms before the crash, about 2,000 × 0.1 ≈ 200 writes, are not on B and are lost. C is reconfigured to follow B; any writes C had that B lacked must be discarded on C (C rebuilds or rewinds).
5. **10:00:17** — The service endpoint now points at B; applications reconnect. Writes resume after about 17 seconds of write downtime (the RTO).
6. **Later** — The old primary returns. It must not rejoin as primary (fencing ensures it), and it holds about 200 unreplicated writes. It is rewound to the divergence point with `pg_rewind` and rejoins as a standby; the discarded transactions are logged for investigation.

What would change with a synchronous standby in zone B: step 4 loses nothing, at the cost of about 1 ms added to every commit, and the failover tool must promote B, not C.

### A network partition causes split brain

1. The primary in zone A is cut off from zones B and C, but is still reachable by some application servers in zone A.
2. The failover tool, running in B and C, sees no heartbeats and promotes B. Application servers in B and C now write to B.
3. Without fencing, application servers in A keep writing to the old primary, which still thinks it is primary. Two primaries accept writes to the same tables. Two orders for the same last item both succeed.
4. **With fencing**: before promoting B, the tool cuts the old primary off (revokes its access to shared storage or its network address, or the primary itself steps down when it cannot reach a majority of a consensus group that stores the leader lease). Writes in zone A fail fast instead of diverging. The partition costs availability in zone A, not correctness everywhere.
5. When the partition heals, the old primary rejoins as a follower. If split brain did happen, someone must reconcile the two divergent histories by hand.

This is the CP choice from [[d4-cap]], made concrete: the side that cannot prove it is the leader stops writing.

### A follower falls hours behind

1. A reporting follower runs a six-hour analytics query. To avoid cancelling it, replay is paused, and lag climbs to hours.
2. The load balancer still routes some user reads to it. Users see orders from this morning missing.
3. Meanwhile the primary keeps write-ahead log for that follower's replication slot, and its disk use climbs.
4. **Fixes**: lag-aware routing removes the follower from the user read pool above 5 seconds of lag; reporting runs on a separate, dedicated follower (or a data warehouse fed by CDC); `max_slot_wal_keep_size` caps retained log; an alert fires on lag and on slot size long before the disk fills.

## In real systems

- **PostgreSQL** ships physical write-ahead log to hot standbys that can serve reads, with per-transaction synchronous levels, quorum-style synchronous standbys and logical replication for selective or cross-version copies. Failover is done by external tools (Patroni, cloud providers' managed services). See [[c7-replication]] and [[c7-synchronous-replication]].
- **MySQL** replicates through its binary log (row-based by default in current versions), with optional semi-synchronous replication that falls back to asynchronous on timeout, and Group Replication for consensus-based setups.
- **MongoDB** replica sets elect a primary with a Raft-like protocol; elections typically complete within about 10–12 seconds with default settings. Write concern `"majority"` (the default since version 5.0) waits for a majority of members, so acknowledged writes survive failover; read preference chooses primary or secondaries.
- **Redis** replicates asynchronously. Its `WAIT` command blocks until a number of replicas acknowledge, but Redis's own documentation notes this does not make it strongly consistent: a failover can still lose acknowledged writes in some scenarios.
- **Cassandra and ScyllaDB** are leaderless with per-query consistency levels (`ONE`, `QUORUM`, `LOCAL_QUORUM`, `ALL`), last-writer-wins per cell, hinted handoff, read repair and Merkle-tree repair.
- **DynamoDB** replicates each item across three availability zones within a region and offers eventually or strongly consistent reads. Global tables replicate across regions with multi-leader writes, historically reconciling conflicts by last writer wins; AWS has since added a multi-region strongly consistent mode. Check current documentation for its limits.
- **Spanner, CockroachDB and etcd** replicate through consensus (Paxos or Raft) per shard or range: writes commit on a majority, leaders are elected automatically, and there is no asynchronous loss window.
- **Kafka** replicates each partition from a leader to followers; the in-sync replica set plus `acks=all` and `min.insync.replicas` is a semi-synchronous design ([[d5-event-streaming]]).

## Trade-offs and alternatives

| Design | Write latency | Consistency | Cost | Complexity | Failure behaviour | Choose this when... |
|---|---|---|---|---|---|---|
| Single leader, async followers | Lowest (local commit) | Leader reads current; follower reads lag | Low | Low | Failover loses the lag window of acknowledged writes | Read scaling for data where losing a few seconds of writes on a rare crash is acceptable |
| Single leader, semi-sync in-region | +1 round trip in-region (about 1 ms) | As above, no loss on single-machine failure | Moderate (one more always-on standby) | Moderate; failover must promote a synchronous standby | No acknowledged-write loss on machine failure; region loss still loses the async window | The default for important transactional data |
| Single leader, sync cross-region | +cross-region round trip (50–200 ms) | No loss even on region failure | High (cross-region traffic, latency) | Moderate | Writes block if the remote standby is unreachable, unless several are listed | Data where any loss is unacceptable and writes are relatively few: ledgers, critical configuration |
| Consensus per shard (Raft/Paxos) | Majority round trip | Linearizable per shard | High (at least 3 replicas, ideally across zones or regions) | High to build, moderate to buy | Minority side unavailable; automatic, safe failover | Metadata, locks, coordination, and globally consistent databases |
| Multi-leader | Local | Eventual with conflicts | Moderate to high | High: conflict handling, topology | Every leader keeps writing when cut off; conflicts later | Multi-region local writes, offline clients, collaboration, with mergeable data |
| Leaderless quorums | Tunable via W | Tunable; not linearizable by default | Moderate | Moderate; repair processes to run | Survives N − W (writes) or N − R (reads) failures without failover | Very high write volume and availability, simple key-value access, tolerance for eventual consistency |

## Common mistakes

**Treating replicas as backups.** A dropped table replicates in seconds. Keep point-in-time backups too, and test restores.

**Reading from followers for read-after-write flows.** A user saves and reloads, the reload hits a lagging follower, and the change "disappears". Route those reads to the leader or use version tokens.

**Assuming semi-sync always protects.** MySQL falls back to async on timeout; any system loses acknowledged writes if failover promotes a node outside the synchronous set. Monitor the mode and wire failover correctly.

**Automating failover without fencing.** A presumed-dead leader that is only cut off will keep accepting writes. Fence it before promoting another.

**Believing W + R > N makes a store strongly consistent.** It prevents stale reads in the simple case; concurrent writes, failed partial writes and sloppy quorums still break it.

**Using last writer wins for data that must not lose updates.** Counters, carts, balances and collaborative documents need merges or CRDTs, or a single leader.

**Not monitoring lag and replication slots.** An unnoticed stuck follower serves stale data for hours, and an unconsumed slot can fill the primary's disk.

**Making the only synchronous standby a single point of failure.** If commits wait for exactly one standby, that standby's outage stops all writes. List several.

## Interview perspective

Replication appears in nearly every system design interview, usually as a follow-up: "your database is a single point of failure, how do you fix it?", "how do you scale reads?", "what happens when the primary dies?" or "you need users in Europe and Asia to write fast".

> [!INTERVIEW] What a strong answer sounds like
> "I'll run the database as a primary with a synchronous standby in a second zone, so a machine failure loses no acknowledged orders and adds only about a millisecond per commit, plus asynchronous read replicas for the catalogue pages, which can be a second stale. Checkout and 'my orders' read from the primary. Failover is automated with fencing and always promotes the synchronous standby; expected write downtime is about 15 to 30 seconds. For disaster recovery there's an asynchronous replica in another region, so a full region loss could lose roughly the last second of writes, which I'd confirm is acceptable."

Questions you should expect, and what a strong answer covers:

- **"How does replication work?"** Leader, ordered replication log, followers applying it; physical versus logical logs; bootstrapping from a snapshot plus a log position.
- **"Sync or async?"** Commit latency versus data loss; semi-sync as the practical middle; RPO and RTO; a number for each.
- **"What happens on failover?"** Detection by timeout, choose the most current, reconfigure, fence; lost writes, reused IDs and split brain as the risks.
- **"When multi-leader?"** Multi-region local writes, offline clients, collaboration; then conflicts, and how you would avoid or resolve them.
- **"Explain quorums."** N, W, R; overlap when W + R > N; failure tolerance N − W and N − R; sloppy quorums; why it is still not linearizable.
- **"How would you resolve conflicting writes?"** Avoid via home leaders; LWW only for harmless overwrites; version vectors and merges; CRDTs for counters and sets.

Follow-ups interviewers push on: "How many writes could you lose, in numbers?", "How long until the replica catches up after a spike?", "What does a user see during failover?", "How do you stop the old primary from accepting writes?" and "What if the synchronous standby is the one that dies?".

Mistakes that cost candidates: saying "add replicas" without saying which reads may go to them; ignoring lag; claiming zero data loss with asynchronous replication; designing multi-region active-active writes without a word about conflicts; and confusing replication (copies of the same data) with partitioning (splitting data into different pieces, [[d4-partitioning]]).

## Practice

### Easy: quorum arithmetic

For each configuration, say how many replica failures writes and reads tolerate, and whether W + R > N: (a) N = 3, W = 1, R = 3; (b) N = 5, W = 3, R = 3; (c) N = 5, W = 4, R = 2; (d) N = 3, W = 2, R = 1.

> [!HINT] Hint
> Writes tolerate N − W failures; reads tolerate N − R.

> [!HINT] Solution
> (a) Writes tolerate 2, reads tolerate 0; 1 + 3 = 4 > 3, yes. Fast writes, but one dead replica blocks all reads. (b) Writes 2, reads 2; 6 > 5, yes. The balanced five-replica choice. (c) Writes 1, reads 3; 6 > 5, yes. Favours reads. (d) Writes 1, reads 2; 3 is not greater than 3, no. Reads can be stale: a read of one replica may hit the one the write skipped.

### Medium: size the loss window and the recovery

An order service runs a MySQL source with one semi-synchronous replica in the same region and one asynchronous replica in another region. It handles 1,500 orders per second at peak; cross-region lag is normally 300 ms. (1) How many acknowledged orders could be lost if the source's machine dies, and if the whole region is lost? (2) The in-region replica crashes during peak and stays down for 30 minutes. What changes, and what should alerting catch? (3) A marketing campaign doubles write volume for 15 minutes; the cross-region replica applies 4,000 orders per second worth of changes at most. How far behind does it fall, and how long does it take to recover after the campaign?

> [!HINT] Hint
> Semi-sync protects only while a replica is acknowledging. For (3), compute growth rate during the spike and drain rate after it, both in orders per second.

> [!HINT] Solution
> (1) Machine failure: zero acknowledged orders lost, provided failover promotes the semi-synchronous replica. Region loss: about 1,500 × 0.3 s ≈ 450 orders, the cross-region lag.
>
> (2) With no replica acknowledging, MySQL waits for its timeout (10 seconds by default) on the first commits, then falls back to asynchronous replication. Orders keep flowing, but for 30 minutes a source crash would lose the in-region lag window too. Alerting must catch the replica being down and the semi-sync status switching off (MySQL exposes semi-sync status variables), not only the replica's lag.
>
> (3) During the campaign, writes are 3,000 per second and the replica applies at most 4,000, so it keeps up: the backlog does not grow, and lag stays near the network delay. If the campaign had tripled volume to 4,500 per second, the backlog would grow at 500 per second for 900 s, reaching 450,000 orders; afterwards it would drain at 4,000 − 1,500 = 2,500 per second, taking 180 s, three minutes. The useful habit is checking whether the input rate exceeds the apply rate at all before computing.

### Hard: replicate a shopping cart across three regions

Design replication for a shopping cart used in the US, Europe and Asia. Requirements: adding or removing items must feel instant (under 50 ms) everywhere; a region cut off for an hour must keep accepting cart changes; no added item should ever be lost; checkout must never charge for an item the user removed. Choose a replication style, a data representation and a merge rule, explain what happens when the same user edits their cart from a phone in Asia and a laptop in Europe during a partition, and say what checkout must do differently from cart edits.

> [!HINT] Hint
> The latency and partition requirements rule out a single leader for cart edits. Think about what a union merge does with removals, and which CRDT fixes that. Checkout is a different operation with different requirements.

> [!HINT] Solution
> **Replication style**: multi-leader (or leaderless with local quorums), one writable copy per region, asynchronous replication between regions. Cart edits commit in-region in a few milliseconds, meeting the 50 ms target, and continue during a partition. A home region per user handles most edits without conflict, but the two-device scenario shows that concurrent edits in different regions must still be handled.
>
> **Representation and merge**: model the cart as an observed-remove set (OR-set) of line items, with quantities as per-item counters, or as an OR-set of (item, quantity) entries with a per-item last-writer-wins register for quantity. Each add creates a uniquely tagged entry; a remove deletes only the tags it has observed. Merging takes the union of adds minus the observed removes. This avoids the Dynamo-cart flaw where a plain union resurrects removed items, and never loses an add.
>
> **The two-device partition**: in Asia the phone adds headphones and removes a book; in Europe the laptop adds a lamp. When the partition heals, the merge produces {headphones, lamp}, with the book removed (the removal observed the book's tag) and both adds kept. If Europe had *re-added* the book concurrently with Asia's removal, the add-wins semantics of the OR-set keeps the book, because Asia's removal did not observe Europe's new tag. That is the right bias for a cart: an unwanted item is visible and can be removed before paying; a lost item is a lost sale.
>
> **Checkout is different**: it charges money and reserves stock, so it must not act on a stale or unmerged cart. Checkout reads the cart with the latest version from all regions it can reach (or from the user's home region after confirming it has merged recent changes), shows the user the exact items and total for confirmation, and then runs the payment and stock reservation against strongly consistent stores with an idempotency key. If the user's region is partitioned from the stock or payment service, checkout fails clearly ("try again shortly") rather than charging against an uncertain cart. The design is available where it can safely be (editing) and consistent where it must be (paying).

## Quick revision {#quick-revision}

- Replication = copies on several machines for durability, availability, read scaling and latency. It is not a backup: mistakes replicate too.
- Replication logs: statement-based (non-determinism breaks it), physical write-ahead log (exact, version-coupled), logical row-based (portable, feeds CDC). New follower = snapshot + log position + catch-up.
- Leader/follower: one leader orders all writes, no write conflicts; followers serve lag-tolerant reads. Failover = detect by timeout, choose the most current, reconfigure, fence the old leader. Risks: lost async writes, reused IDs, split brain, flapping.
- Async: commit ≈ local flush; loss on crash ≈ write rate × lag. Sync: + a round trip per commit; zero loss if the synchronous node is promoted; blocks if it is down. Semi-sync: wait for any 1 (or k). MySQL semi-sync falls back to async on timeout; PostgreSQL waits.
- In-doubt writes exist in every mode: clients must retry with idempotency keys.
- Multi-leader for multi-region local writes, offline clients, collaboration; costs: conflicts, no global uniqueness or auto-increment, topology issues. Avoid conflicts with a home leader per record.
- Quorums: N replicas, W write acks, R read answers. W + R > N gives overlap; writes tolerate N − W failures, reads N − R. N = 3, W = 2, R = 2 is the balanced default. Not linearizable: concurrent writes with LWW, partial failed writes, sloppy quorums, restored replicas.
- Read repair fixes data on read; anti-entropy with Merkle trees fixes the rest; hinted handoff delivers writes held for down replicas.
- Lag: backlog grows at input − apply rate; drains at apply − ongoing input. Measure with heartbeat rows or `replay_lag`; route reads away from lagging followers; cap retained log for replication slots.
- Conflicts: avoid, LWW (silent loss, clock skew), version vectors + merge (siblings), CRDTs (G-counter, PN-counter, OR-set), compensation.

## Key takeaways {#key-takeaways}

- Every replication design answers who accepts writes, when a write is done, and how disagreements are resolved; the answers set latency, data loss and availability.
- Single-leader replication is the default because it removes write conflicts; its costs are a write ceiling per leader and the risks of failover.
- Synchronous replication trades a round trip per commit for zero loss of acknowledged writes, but only if failover promotes a node that acknowledged.
- Multi-leader and leaderless designs buy local writes and partition tolerance at the price of conflicts, which must be avoided or merged deliberately.
- W + R > N makes stale reads unlikely, not impossible; linearizability needs consensus or extra protocol steps.
- Replication lag is normal; plan for it with arithmetic, monitoring and routing rather than hoping it stays small.
- Last writer wins is simple and loses data; version vectors and CRDTs keep it, at the cost of metadata and design effort.
