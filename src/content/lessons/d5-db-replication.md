---
summary: Database replication keeps live copies of a database on other machines so it survives failures, serves more reads and sits closer to users. This lesson turns the theory into operating practice for real databases such as PostgreSQL, MySQL and their managed versions, covering how many read replicas you need and how to route reads to them, how to stop users seeing stale copies of their own changes, what happens minute by minute when the primary fails and how much data you can lose, and how replication across regions changes latency, bandwidth and recovery.
difficulty: intermediate
minutes: 105
objectives:
  - Explain how PostgreSQL and MySQL ship changes to replicas, and read replication lag in bytes and in seconds
  - Size a read-replica fleet from read rates and per-node capacity, and design lag-aware routing that keeps stale reads within a stated bound
  - Implement read-after-write consistency with primary pinning or log-position tokens, and compare their cost and coverage
  - Trace an automated failover step by step, calculate its recovery time and data-loss window, and choose detection timeouts and fencing
  - Design cross-region replication for disaster recovery or local reads, including bandwidth, lag under bursts and a region-failover runbook
---

## Introduction

A production database is usually the one component an application cannot run without. When it stops, every request that needs data stops; when its disk dies, data written since the last backup is gone; when it is busy, every page is slow. **Database replication** is the practice of keeping one or more live copies, called **replicas** (or **standbys**, or historically "slaves"), continuously updated from the main copy, the **primary**. It is how databases survive machine failures, how read-heavy applications scale beyond one server, and how data reaches users and disaster-recovery sites in other regions.

The general theory of replication, leaders and followers, synchronous and asynchronous copies, quorums and conflicts, is taught in [[d4-replication]]. This lesson is about **operating replication in real databases**: what PostgreSQL and MySQL actually send to their replicas, how you route an application's reads, how many replicas you need, how to stop the classic "I saved it and it disappeared" bug, what an automated failover does second by second, how many acknowledged writes it can lose, and what changes when the replica is in another region. Every one of these decisions shows up in system design interviews and, more importantly, in incident reviews.

## Before you start

- **Replication concepts** — leader/follower, synchronous versus asynchronous replication, replication lag and split brain. See [[d4-replication]], [[d4-leader-follower]] and [[d4-replication-lag]].
- **Session guarantees** — read-your-writes and monotonic reads. See [[d4-session-guarantees]].
- **The write-ahead log (WAL)** — a database records each change in an append-only log before applying it; replication ships this log. See [[c7-wal]]; PostgreSQL's replication settings are covered hands-on in [[c7-replication]].
- **Availability vocabulary** — redundancy, failover and the nines. See [[d4-availability]].

## The intuition: a head office and its branch copies

A company keeps its customer files at head office. Clerks there make every change. Each evening, and in practice every few seconds, a courier carries photocopies of the day's changes to branch offices, where staff file them into their own copies. Customers can ask any branch for information, so head office is not swamped with enquiries. That is a primary with **read replicas**.

Three problems follow immediately. A customer updates their address at head office, walks to a branch and asks to see their file: the courier has not arrived, so the branch shows the old address. That is the **read-after-write** problem. One branch's filing clerk is slow and falls an hour behind; customers there see stale data unless someone stops sending them there. That is **lag-aware routing**. And one day head office burns down. The company must pick a branch to become the new head office, tell everyone where to send changes, and accept that whatever the courier had not yet delivered is lost. That is **failover**, its **recovery time** and its **data-loss window**. If the burned-down office was in another country from the branches, the courier takes longer and the loss is bigger: **cross-region replication**.

The analogy breaks in one place that matters: head office cannot always tell whether a branch is slow or gone, and the branches cannot tell whether head office burned down or the phone lines are cut. Every failover decision is made on a timeout, which is why failover can go wrong even when nothing is broken.

## What replication is for, and what it is not

Replication serves four different goals, and each pushes the configuration in a different direction:

| Goal | What it needs | Typical configuration |
|---|---|---|
| **High availability** (survive a machine or zone failure) | A standby that is nearly current and can be promoted quickly | One synchronous or semi-synchronous standby in another availability zone, automated failover |
| **Read scaling** (serve more reads than one machine can) | Several replicas that can answer queries | Asynchronous read replicas behind a read endpoint or proxy |
| **Disaster recovery** (survive the loss of a whole region) | A copy far away | An asynchronous replica in another region, with a tested promotion runbook |
| **Isolation of heavy work** (reports, exports, backups) | A copy whose load cannot hurt the primary | A dedicated asynchronous replica, allowed to lag |

Two numbers describe how well a design meets the availability and recovery goals, and you should be able to state both for any design you propose:

- **Recovery point objective (RPO)**: how much recently committed data you may lose, measured in time ("up to 1 second of writes") or in transactions.
- **Recovery time objective (RTO)**: how long the service may be unavailable (for writes, usually) before it is back ("under 1 minute").

> [!WARNING] Replication is not a backup
> A replica copies every change, including `DROP TABLE orders` and a buggy migration that overwrites a column. Within milliseconds, the mistake exists on every replica. Protection against mistakes needs **point-in-time recovery**: periodic base backups plus archived write-ahead log, so you can restore to the second before the mistake. A **delayed replica** (PostgreSQL's `recovery_min_apply_delay`, MySQL's `SOURCE_DELAY`), which deliberately applies changes an hour late, is a useful extra safety net but not a substitute.

## How databases actually replicate

Every replicated database ships some form of **change log** from the primary to its replicas, which apply it in the same order. The differences are in what the log contains and how far the replica can diverge from the primary.

| Mechanism | What is shipped | Examples | Strengths | Limits |
|---|---|---|---|---|
| **Physical (log shipping)** | Low-level page changes from the write-ahead log | PostgreSQL streaming replication | Exact byte-for-byte copy; replicates everything including indexes; low overhead | Same major version and architecture; whole cluster only |
| **Logical / row-based** | Row changes: "insert this row", "update row 42 set price = 10" | MySQL binlog in `ROW` format (the default since 5.7.7); PostgreSQL logical replication | Selective tables; works across versions, so used for upgrades and migrations; feeds change data capture | Schema changes need care (PostgreSQL logical replication does not replicate DDL); more overhead |
| **Storage-level** | Disk blocks or log records to a shared, replicated storage layer | Amazon Aurora, Google AlloyDB, block-level mirroring | Replicas share storage, so they need not replay data into their own copy; fast replica creation and failover | Vendor-specific; tied to one cloud |
| **Consensus per range** | Log entries committed by a majority of replicas (Raft or Paxos) | CockroachDB, Spanner, YugabyteDB, MySQL Group Replication | No data loss on failover; automatic leader election | Every write waits for a majority round trip |

```mermaid title="PostgreSQL streaming replication"
flowchart LR
  APP["Application writes"] --> P[("Primary")]
  P -->|"1. append to WAL, flush to disk"| WAL["WAL files"]
  WAL -->|"2. walsender streams WAL"| S1[("Standby 1, same region, sync")]
  WAL -->|"2. walsender streams WAL"| S2[("Standby 2, async read replica")]
  S1 -->|"3. replay into own data files"| S1
  S2 -.->|"cascades WAL"| S3[("Standby 3, reporting")]
  R["Read-only queries"] --> S2
  R --> S3
```

What to notice: the standby receives the primary's write-ahead log and **replays** it into its own data files, exactly as crash recovery would. Each standby can serve read-only queries while it replays (a **hot standby**), and a standby can itself feed another standby (**cascading replication**), which takes load off the primary when there are many replicas.

### When does a commit wait for a replica?

PostgreSQL makes this a per-transaction setting, `synchronous_commit`, which only affects standbys listed in `synchronous_standby_names`:

| `synchronous_commit` | The commit returns once... | Survives |
|---|---|---|
| `off` | ...it is written to the primary's WAL buffer (flushed shortly after) | Nothing beyond the last few hundred milliseconds on a primary crash; never corrupts data |
| `local` | ...the primary has flushed the WAL to its own disk | Primary process crash; not primary machine loss |
| `remote_write` | ...the synchronous standby has received it and handed it to its operating system | Primary loss, unless the standby's operating system also crashes |
| `on` (the default) | ...the synchronous standby has flushed it to its disk | Loss of the primary machine |
| `remote_apply` | ...the synchronous standby has replayed it, so it is visible to queries there | Primary loss, *and* a read on that standby right after the commit sees the write |

Without any synchronous standby configured, `on` behaves like `local`, and replication is fully asynchronous. MySQL's equivalent is **semi-synchronous replication**: the source waits until at least one replica has received the transaction (`AFTER_SYNC`, the default "lossless" mode), and if no replica answers within `rpl_semi_sync_source_timeout` (10 seconds by default), it falls back to asynchronous replication rather than blocking writes. PostgreSQL makes the opposite choice: with one named synchronous standby that is down, commits wait. Listing several candidates (`synchronous_standby_names = 'ANY 1 (s1, s2)'`) avoids that single point of failure.

### Watching replication

You cannot operate replication without measuring **lag**, the distance between the primary and each replica. It can be measured in two units, and you need both.

```sql title="lag.sql (PostgreSQL 10 or later)"
-- On the primary: one row per connected standby.
SELECT application_name, state, sync_state,
       pg_wal_lsn_diff(pg_current_wal_lsn(), replay_lsn) AS replay_lag_bytes,
       write_lag, flush_lag, replay_lag                     -- intervals, measured in time
FROM pg_stat_replication;

-- On a standby: how old is the newest change it has applied?
SELECT now() - pg_last_xact_replay_timestamp() AS replay_delay;
```

**Bytes behind** (the difference between two **log sequence numbers**, or LSNs, which are positions in the write-ahead log) tells you how much work the replica has left. **Seconds behind** tells you how stale a read is, which is what users feel. They can disagree: after a burst of writes, a replica may be gigabytes behind but catching up fast; on an idle database, `pg_last_xact_replay_timestamp()` grows even though nothing is missing, because no new transaction has arrived. Many teams write a **heartbeat row** on the primary every second and read its timestamp on each replica, which gives a clean "seconds behind" on any database. In MySQL, `SHOW REPLICA STATUS` reports `Seconds_Behind_Source`, which has similar blind spots, and GTID sets tell you exactly which transactions a replica has applied.

## Read Replicas {#d5-read-replicas}

A **read replica** is a copy of the database that receives the primary's changes asynchronously and serves **read-only queries**, so read traffic is spread over several machines while the primary handles every write. It is the cheapest way to scale a read-heavy database: no data is split, every replica holds everything, and the application changes only where it sends its reads. The cost is that a replica is always a little behind, so every read sent to it may be stale.

### What a replica can and cannot do

A replica scales **reads, not writes**. Every replica must replay every write the primary makes, so adding replicas does nothing for a write-bound database (and each additional replica adds a little load on the primary to stream the log). A replica can serve any read query, including heavy reports, with its own indexes and cache. It cannot accept writes until it is promoted; any attempt fails (`ERROR: cannot execute INSERT in a read-only transaction`).

### How many replicas: the arithmetic

Assume a catalogue service that needs 40,000 read queries per second at peak, with 2,000 writes per second. Benchmarks on the chosen instance size show one node sustains about 12,000 of these indexed reads per second at the target latency while also replaying writes. (Measure this yourself; per-node capacity varies by an order of magnitude with query shape, data size relative to memory and hardware.)

1. Replicas needed at peak = 40,000 / 12,000 ≈ 3.3, so **4**.
2. Plan for a replica being down (failure, upgrade, rebuild): **N + 1 = 5**. With 5, losing one leaves 4 × 12,000 = 48,000 per second of capacity, above the 40,000 peak.
3. Keep headroom so a lag spike on one replica, which removes it from rotation, does not overload the rest: at 5 replicas the peak load per replica is 8,000, about 67% utilisation. That leaves room.
4. Check the primary: 2,000 writes per second, each streamed to 5 replicas. Streaming the log is cheap relative to executing queries, but **cascading** two or three of the replicas from another replica keeps the primary's outbound log traffic flat as the fleet grows.

If the answer comes out at 20 or 30 replicas, step back: a cache in front of the database ([[d5-caching]]) is usually cheaper for repeated reads of the same rows, and the read pattern may deserve a purpose-built store.

### Routing reads

Applications send reads to replicas in one of three ways:

- **Separate connection pools in the application**: one pool for the primary, one for replicas, chosen per query or per transaction. In Spring, an `AbstractRoutingDataSource` can pick the pool from whether the current transaction is marked read-only.
- **A read endpoint**: managed services expose a DNS name that spreads connections across replicas (Amazon Aurora's reader endpoint, for example). Simple, but it balances connections, not queries, and knows nothing about lag at the moment of each query.
- **A database proxy**: ProxySQL or MaxScale for MySQL, Pgpool-II or a custom proxy for PostgreSQL, splits reads from writes, tracks replica health and lag, and can apply rules per query.

```java title="RoutingDataSource.java (Spring Framework sketch)"
// Requires Spring JDBC; wire it as the DataSource, wrapped in a
// LazyConnectionDataSourceProxy so the connection is chosen after the transaction
// has started and its read-only flag is known.
import org.springframework.jdbc.datasource.lookup.AbstractRoutingDataSource;
import org.springframework.transaction.support.TransactionSynchronizationManager;

public class RoutingDataSource extends AbstractRoutingDataSource {
    @Override
    protected Object determineCurrentLookupKey() {
        // @Transactional(readOnly = true) methods go to the replica pool.
        return TransactionSynchronizationManager.isCurrentTransactionReadOnly()
                ? "replica" : "primary";
    }
}
```

The code shows the mechanism and its weakness: the decision is made from a method annotation, so every `readOnly = true` method now reads possibly stale data, including ones that run right after the same user's write. The next section is about that problem.

Whatever does the routing must know about **lag**. A replica that is far behind should stop receiving reads that need fresh data. The simulation below runs three replicas for one minute at 1,000 reads per second. Replica R3 falls 30 seconds behind between t = 20 s and t = 40 s, the kind of stall a long report causes when it blocks replay. The business rule says no read may be more than 1 second stale.

```js title="lag-aware-routing.js"
// Three read replicas serve 1,000 reads per second for 60 seconds.
// Replica R3 falls 30 s behind from t = 20 s to t = 40 s (a long report blocks replay).
// Business rule: a read must not be more than 1 s stale.
const lagAt = (r, t) => (r === 'R3' && t >= 20 && t < 40 ? 30 : r === 'R1' ? 0.05 : 0.1);
const REPLICAS = ['R1', 'R2', 'R3'];
const MAX_STALENESS = 1;     // seconds

function simulate(policy) {
  const load = { primary: 0, R1: 0, R2: 0, R3: 0 };
  let tooStale = 0, rr = 0;
  for (let t = 0; t < 60; t++) {
    // A real router refreshes its lag view every second or so from monitoring.
    const healthy = policy === 'lag-aware'
      ? REPLICAS.filter(r => lagAt(r, t) <= MAX_STALENESS) : REPLICAS;
    for (let i = 0; i < 1000; i++) {
      const target = healthy.length ? healthy[rr++ % healthy.length] : 'primary';
      load[target]++;
      if (target !== 'primary' && lagAt(target, t) > MAX_STALENESS) tooStale++;
    }
  }
  return { load, tooStale };
}
for (const policy of ['round-robin', 'lag-aware']) {
  const { load, tooStale } = simulate(policy);
  console.log(`${policy.padEnd(11)} | reads over 1 s stale: ${String(tooStale).padStart(5)} ` +
    `| R1 ${load.R1} R2 ${load.R2} R3 ${load.R3} primary ${load.primary}`);
}
```

```output
round-robin | reads over 1 s stale:  6667 | R1 20000 R2 20000 R3 20000 primary 0
lag-aware   | reads over 1 s stale:     0 | R1 23333 R2 23334 R3 13333 primary 0
```

Plain round robin sends a third of the reads during the stall, 6,667 of them, to a replica serving 30-second-old data. Lag-aware routing serves none, because R3 leaves the pool while it is behind and rejoins afterwards. Notice the cost in the load numbers: while R3 is out, R1 and R2 each take 1,500 reads per second instead of 1,000. That is why the capacity plan above keeps headroom. If every replica falls behind at once, a lag-aware router must choose between sending reads to the primary (risking overload) and serving stale data or errors; decide that policy before the incident, per endpoint.

### Replicas are not free

- **Replay can fall behind.** PostgreSQL replays WAL in a single process (the startup process), and MySQL applies with a configurable number of parallel workers. A write burst that the primary spread across 64 cores may replay more slowly on the replica. Lag during bulk loads and large migrations is normal; throttle them.
- **Long queries conflict with replay.** On a PostgreSQL hot standby, replay may need to remove row versions that a long-running query on the standby still needs. PostgreSQL then delays replay (up to `max_standby_streaming_delay`, 30 seconds by default) and afterwards cancels the query. `hot_standby_feedback = on` avoids the cancellations by telling the primary not to clean those rows up, at the price of bloat on the primary. The clean answer is a dedicated reporting replica that is allowed to lag, separate from the replicas serving users.
- **Connections multiply.** Each application instance with a pool per replica opens many connections; with 100 instances, 5 replicas and 10 connections each, that is 5,000 connections. Use a pooler such as PgBouncer ([[c7-connection-pooling]]).
- **Replicas need their own monitoring**: lag, replay rate, cancelled queries, disk, and whether replication is connected at all.

### Read replica or cache?

Both scale reads, and they are often combined. A **replica** is a complete database: it answers any query, including ones you have never seen, and its staleness is the replication lag, usually milliseconds to seconds. A **cache** ([[d5-caching]]) holds selected results in memory: far cheaper per read and faster, but only for repeated reads of the same keys, and its staleness depends on your invalidation strategy. Use replicas for read volume across varied queries and for isolating heavy reports; use a cache for the hot, repeated reads; use both when you have both.

```quiz
Q: A reporting job on a PostgreSQL hot standby keeps getting cancelled with "canceling statement due to conflict with recovery". Which change fixes it without risking stale data for user-facing reads?
- [ ] Turn off replication to that standby while the report runs
- [x] Run reports on a dedicated standby with a long max_standby_streaming_delay (or hot_standby_feedback), and keep user reads on other standbys
- [ ] Set synchronous_commit = remote_apply on the primary
- [ ] Run the report on the primary instead
> Replay sometimes needs to remove row versions that the long query still reads; PostgreSQL waits up to max_standby_streaming_delay, then cancels the query. Letting a dedicated reporting standby lag (or asking the primary to keep those rows with hot_standby_feedback) lets reports finish; user-facing standbys keep low lag. remote_apply affects commit latency, not query conflicts, and running reports on the primary moves heavy load onto the one node that cannot be scaled out.
```

## Read-After-Write Routing {#d5-read-after-write}

**Read-after-write routing** is any rule that makes sure a user who has just changed something sees that change on their next read, even though most reads go to replicas that lag. The guarantee it provides is called **read-your-writes consistency** (one of the session guarantees in [[d4-session-guarantees]]). Without it, replicas produce one of the most common bugs in web applications: a user saves a form, the page redirects, the redirect's read goes to a replica that has not applied the save yet, and the user sees their old data, assumes the save failed and does it again.

```mermaid title="The bug: a redirect reads a lagging replica"
sequenceDiagram
  participant U as User
  participant A as App
  participant P as Primary
  participant R as Replica (80 ms behind)
  U->>A: POST /profile (new name)
  A->>P: UPDATE users SET name = 'Ada'
  P-->>A: committed
  A-->>U: 303 redirect to /profile
  U->>A: GET /profile (30 ms later)
  A->>R: SELECT name FROM users
  R-->>A: old name
  A-->>U: page shows the old name
  P-->>R: change arrives (80 ms after commit)
```

What to notice: nothing failed. The write committed, replication worked, and the replica was only 80 milliseconds behind. The bug is purely in routing: a read that depends on a write was sent somewhere the write had not reached.

### The strategies

There are five standard strategies, often combined:

1. **Read your own data from the primary.** Reads of things the current user can edit (their profile, their orders, their settings) always go to the primary; reads of other people's data and public data go to replicas. Simple and fully correct for the user's own data. Cost: those reads load the primary, and you must classify every endpoint.
2. **Pin to the primary for a short window after a write.** After a user writes, set a marker (in the session, a cookie or a short-lived cache entry) that sends all of that user's reads to the primary for, say, 5 seconds. Easy to retrofit. Cost: it guesses the lag. If the replica is ever further behind than the window, the bug returns; a long window sends many reads to the primary.
3. **Carry a log-position token.** When a write commits, record the primary's log position (PostgreSQL LSN or MySQL GTID) and give it to the client or session. On the next read, use a replica only if it has applied at least that position; optionally wait a few milliseconds for it to catch up; otherwise fall back to the primary. Correct regardless of lag and sends only the reads that actually need it to the primary. Cost: more machinery, and the token must travel with the user.
4. **Wait on the replica.** A variant of the token: the replica blocks until it has applied the position. MySQL provides this directly with `WAIT_FOR_EXECUTED_GTID_SET(gtid_set, timeout)`. Good when the primary must be protected, at the cost of read latency during lag spikes.
5. **Make the write visible on the replica before returning.** PostgreSQL's `synchronous_commit = remote_apply` makes the commit wait until the synchronous standby has applied it, so a read *on that standby* immediately sees it. Cost: every commit pays a round trip plus replay time, and it helps only for that one standby.

A related guarantee is **monotonic reads**: a user should never see data go *backwards*, which happens when successive reads hit replicas with different lag. The fix is to pin each session to one replica (by hashing the session id), or to carry the highest log position seen so far and use only replicas at or beyond it.

### Comparing the strategies

The simulation below models 20,000 users who save their profile and then read it three times: on the redirect about 100 ms later, once 0.5–2.5 seconds later and once 3–10 seconds later. Replica lag is usually 20–200 ms, but 3% of the time it is 1–6 seconds, during write bursts. For each rule it counts reads that showed the user their old data and the share of these post-write reads sent to the primary.

```js title="read-after-write.js"
// 20,000 users each save their profile and read it back a moment later.
// Replica lag: usually 20-200 ms, but 3% of the time 1-6 s (a burst of writes).
// Which routing rule stops users seeing their old profile, and what does it cost?
function mulberry32(seed) {
  return () => {
    seed |= 0; seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
function sessions(seed) {
  const rand = mulberry32(seed), out = [];
  for (let i = 0; i < 20_000; i++) {
    const lag = rand() < 0.03 ? 1 + rand() * 5 : 0.02 + rand() * 0.18; // seconds
    // Reads after the save: redirect page at ~0.1 s, then a few more within 10 s.
    const reads = [0.1, 0.5 + rand() * 2, 3 + rand() * 7];
    out.push({ lag, reads });
  }
  return out;
}
const RULES = {
  'always replica': () => 'replica',
  'pin 1 s after write': (lag, dt) => (dt < 1 ? 'primary' : 'replica'),
  'pin 5 s after write': (lag, dt) => (dt < 5 ? 'primary' : 'replica'),
  // Session carries the write's log position; the replica serves the read only if it
  // has applied that position, after waiting at most 50 ms; otherwise go to primary.
  'log-position token': (lag, dt) =>
    dt >= lag ? 'replica' : dt + 0.05 >= lag ? 'replica, waited' : 'primary',
};
console.log('rule                 | stale own-data reads | reads sent to primary');
for (const [name, route] of Object.entries(RULES)) {
  let stale = 0, primary = 0, total = 0;
  for (const { lag, reads } of sessions(1)) for (const dt of reads) {
    total++;
    const target = route(lag, dt);
    if (target === 'primary') primary++;
    else if (target === 'replica' && dt < lag) stale++;  // replica has not applied it
  }
  console.log(`${name.padEnd(20)} | ${String(stale).padStart(20)} | ` +
    `${(100 * primary / total).toFixed(1).padStart(20)}%`);
}
```

```output
rule                 | stale own-data reads | reads sent to primary
always replica       |                11903 |                  0.0%
pin 1 s after write  |                  462 |                 41.7%
pin 5 s after write  |                    2 |                 76.2%
log-position token   |                    0 |                 10.8%
```

Read the table carefully, because each line teaches something:

- **Always replica** shows stale own data on about 20% of post-write reads, mostly on the redirect, where 100 ms is often shorter than the lag.
- **A 1-second pin** fixes the redirect but misses every lag spike longer than a second: 462 stale reads, and 42% of these reads go to the primary.
- **A 5-second pin** is nearly correct (2 stale reads, from lag spikes longer than 5 seconds) but sends 76% of post-write reads to the primary.
- **The log-position token** is exactly correct and sends only about 11% of post-write reads to the primary: the ones that arrive while the replica genuinely has not caught up.

Keep the denominator in mind: these percentages are of reads made shortly after the same user's write. Most reads in a real application are not, so the primary's total extra load is much smaller. But at scale, the difference between 76% and 11% of post-write reads can be the difference between a primary that copes with a traffic spike and one that does not.

### Implementing log-position tokens

In PostgreSQL, the write path reads the primary's current WAL position after committing, and the read path compares it with a replica's replayed position:

```sql title="token.sql (PostgreSQL)"
-- Write path, on the primary, after COMMIT: remember this in the user's session.
SELECT pg_current_wal_lsn();                      -- for example '3/7A0012F8'

-- Read path, on a candidate replica: has it replayed that position yet?
SELECT pg_last_wal_replay_lsn() >= '3/7A0012F8'::pg_lsn AS caught_up;
-- If false: poll for a few milliseconds, or send this read to the primary.
```

In MySQL with GTIDs enabled, the write path records `@@GLOBAL.gtid_executed` (or the session's own last GTID, available through `session_track_gtids`) and the read path runs `SELECT WAIT_FOR_EXECUTED_GTID_SET('<gtid set>', 0.05)` on the replica, which returns 0 once the replica has applied the set and 1 on timeout. ProxySQL can do this automatically by tracking GTIDs per connection. Several managed services and drivers offer the same idea under names like "causal consistency" (MongoDB's causally consistent sessions pass an operation time between operations for exactly this purpose).

The token can live in the server-side session, which is simplest, or travel in a cookie or header, which works across stateless servers. Store the **highest** position the user has seen, not only the last one, so monotonic reads come for free.

### The edges that strategies miss

- **Other devices.** A user edits on a laptop and checks on a phone. The phone has a different session and no token. If that matters (it usually does for messaging and payments), store the user's last write position server-side, keyed by user id, in a fast store.
- **Other users.** Read-your-writes is about *your* writes. When Alice posts a comment and Bob refreshes, Bob may not see it for a moment. That is normally acceptable; if it is not (a collaborator waiting for a status change), the read needs the primary or a stronger consistency model.
- **Caches in front of replicas.** If a cache was filled from a stale replica just before the write, it can serve the old value long after the replica catches up. Invalidate or version cache entries on write ([[d5-cache-invalidation]]).
- **Writes that go through other services.** If the write happens in service A and the read in service B, the token must be passed between them, or B must read from the primary.

```quiz
Q: An app pins each user to the primary for 2 seconds after any write. During a nightly batch import, replica lag reaches 40 seconds for 10 minutes. What do users see, and what fixes it at the root?
- [ ] Nothing changes, because pinning covers every read after a write
- [x] Reads more than 2 seconds after a write go to replicas that lack the write, so users see old data; log-position tokens (or lag-aware routing plus throttling the import) fix it
- [ ] All reads fail, because replicas reject queries while lagging
- [ ] The primary rejects the import, so there is no lag
> A pin window is a guess about lag. When lag exceeds the window, reads after the window go to replicas that have not applied the write. A log-position token checks what the replica has actually applied, so it stays correct at any lag; lag-aware routing removes far-behind replicas from the pool; and throttling the import keeps lag small in the first place. Replicas keep serving queries while they lag; they just serve older data.
```

## Failover, Promotion & Data Loss Windows {#d5-replica-failover}

**Failover** is replacing a failed primary with one of its replicas: detecting that the primary is gone, choosing a replica, **promoting** it so it accepts writes, making sure the old primary cannot accept writes any more, and pointing every client at the new one. The **data-loss window** is the set of transactions that the old primary had acknowledged to clients but that had not reached the promoted replica; they are gone. Failover is where replication's guarantees are tested, and where most of its surprises happen.

### RTO and RPO, broken into parts

The time writes are unavailable (the RTO) is a sum, and each term is a design choice:

**RTO ≈ detection time + decision and promotion time + client redirection time**

- **Detection**: how long before the system decides the primary is dead. Usually a timeout on heartbeats or on a leader lease: 10–30 seconds is common.
- **Promotion**: choose the best replica, let it finish replaying the log it has received, promote it (PostgreSQL `pg_promote()` or `pg_ctl promote`, which starts a new **timeline**), reconfigure the other replicas to follow it. Seconds.
- **Redirection**: clients must find the new primary: a DNS change (bounded by the record's TTL and by client DNS caching), a moved virtual IP, a proxy re-routing, or drivers trying a list of hosts. Then every connection pool must drop its dead connections and open new ones. Seconds to over a minute if done badly.

The data-loss window (the RPO) depends on **replication mode and lag**, not on how fast you fail over:

**Acknowledged writes lost ≈ write rate × replication lag of the promoted replica at the moment of failure** (for asynchronous replication; zero for a synchronous replica that is the one promoted).

Managed services publish typical figures, which are useful as ballparks (check current documentation, as they change): Amazon RDS Multi-AZ with a single synchronous standby typically fails over in about 60–120 seconds; RDS Multi-AZ DB clusters with two readable standbys and Aurora typically in under a minute, often around 30 seconds. All of these keep RPO at zero for a single failure because the standby or shared storage is synchronous.

### Anatomy of an automated failover

The most widely used open-source PostgreSQL failover manager, **Patroni**, shows the moving parts clearly. Each database node runs a Patroni agent. The agents share a **distributed configuration store** (etcd, Consul or ZooKeeper, which use consensus internally), where the current primary holds a **leader key** with a time to live (TTL), 30 seconds by default, renewed every loop (10 seconds by default).

```mermaid title="Automated failover with a leader lease"
sequenceDiagram
  participant P as Primary (node A)
  participant D as etcd (leader key, TTL 30 s)
  participant B as Replica B (sync)
  participant C as Replica C (async)
  participant X as Proxy / clients
  P->>D: renew leader key every 10 s
  Note over P: node A loses power
  Note over D: no renewal, key expires after TTL
  B->>D: leader key free? compare WAL positions with C
  B->>D: create leader key (atomic, only one node can win)
  B->>B: replay remaining WAL, promote (new timeline)
  C->>B: re-point replication to B
  X->>B: health checks find the new primary
  Note over P: if A returns, it sees B holds the key and must not act as primary
```

What to notice: the decision "who is primary" lives in a consensus store, not in any database node's opinion. A node is allowed to act as primary only while it holds the key; if it cannot renew it (because it crashed, or because it is cut off from the store), it demotes itself. That is how **split brain** (two primaries accepting writes) is prevented, and it is a form of **fencing** ([[d4-split-brain-fencing]]).

The steps, in order:

1. **Detection.** The leader key expires because the primary stopped renewing it.
2. **Candidate selection.** Remaining nodes compare how much WAL they have received. Patroni refuses to promote a replica lagging more than `maximum_lag_on_failover` (1 MB by default) and, in synchronous mode, only promotes a node that was a synchronous standby, which is what guarantees zero loss.
3. **Race for the key.** Candidates try to create the key with an atomic compare-and-set; exactly one wins.
4. **Promotion.** The winner finishes replaying, promotes and begins accepting writes on a new timeline.
5. **Reconfiguration.** Other replicas re-point to the new primary.
6. **Client redirection.** A proxy (HAProxy checking Patroni's REST API, for example) or a DNS update or multi-host driver strings send traffic to the new primary.
7. **The old primary returns.** It discovers someone else holds the key and must not resume as primary. If it had transactions that never reached the new primary, its history has diverged; `pg_rewind` rolls it back to the divergence point so it can rejoin as a replica. Those discarded transactions are the data-loss window, made concrete. Log them for investigation.

### How long should detection wait?

A short timeout shortens real outages but triggers **needless failovers** when the primary only paused: a slow disk flush, a long garbage-collection pause in a proxy, a virtual-machine migration, a brief network blip. Needless failovers are not harmless: each one is an outage of its own, and with asynchronous replication each one throws away the lag window of acknowledged writes. The simulation below generates a week of primary stalls (about 20 short hiccups of 1–4 seconds a day and 2 longer stalls of 6–25 seconds a day) and evaluates four timeouts, with 6 seconds to promote, 4 seconds for clients to reconnect, 2,000 writes per second and 200 ms of asynchronous lag.

```js title="detection-timeout.js"
// How long should the failover manager wait before declaring the primary dead?
// One simulated week of heartbeats, one per second. Most arrive within ~5 ms, but
// the primary sometimes stalls: a 1-4 s hiccup about 20 times a day (I/O, network
// blips) and a 6-25 s stall about twice a day (huge flush, VM migration, long GC).
function mulberry32(seed) {
  return () => {
    seed |= 0; seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const SECONDS = 7 * 86_400;
const rand = mulberry32(2026);
const stalls = [];                         // longest silence, in seconds, of each stall
for (let s = 0; s < SECONDS; s++) {
  const r = rand();
  if (r < 20 / 86_400) stalls.push(1 + rand() * 3);
  else if (r < 22 / 86_400) stalls.push(6 + rand() * 19);
}
const PROMOTE = 6;        // elect + promote a standby, seconds
const RECONNECT = 4;      // clients notice and reconnect through the proxy, seconds
const WRITES = 2_000;     // writes per second
const LAG = 0.2;          // asynchronous standby lag, seconds
console.log('timeout | needless failovers/week | outage on a real crash | ' +
  'acked writes lost per failover | lost to needless failovers/week');
for (const timeout of [2, 5, 10, 30]) {
  const falseAlarms = stalls.filter(d => d > timeout).length;
  const rto = timeout + PROMOTE + RECONNECT;
  const lostEach = WRITES * LAG;          // depends on lag, not on the timeout
  console.log(`${String(timeout).padStart(5)} s | ${String(falseAlarms).padStart(23)} | ` +
    `${String(rto).padStart(20)} s | ${String(lostEach).padStart(30)} | ` +
    `${String(falseAlarms * lostEach).padStart(31)}`);
}
console.log(`stalls simulated: ${stalls.length}`);
```

```output
timeout | needless failovers/week | outage on a real crash | acked writes lost per failover | lost to needless failovers/week
    2 s |                     130 |                   12 s |                            400 |                           52000
    5 s |                      13 |                   15 s |                            400 |                            5200
   10 s |                      12 |                   20 s |                            400 |                            4800
   30 s |                       0 |                   40 s |                            400 |                               0
stalls simulated: 183
```

A 2-second timeout fails over 130 times a week for nothing, losing about 52,000 acknowledged writes in total, to gain a few seconds on the rare real crash. At 5–10 seconds, the short hiccups no longer trigger it, but the longer stalls still do, a dozen times a week. At 30 seconds, nothing triggers falsely, and a real crash costs 40 seconds of write outage. Notice the fourth column: the loss per failover is 400 writes whatever the timeout, because it depends on lag, not on detection. The useful conclusions are that detection timeouts should sit above the longest pause your primary normally shows (measure it), that synchronous replication within the region makes the needless-failover cost an availability cost only, and that reducing redirection time is often a cheaper RTO improvement than reducing detection time.

### Choosing whom to promote

- **The most up-to-date replica**, by received log position, minimises loss.
- **Only a synchronous standby**, if you promised zero RPO. Promoting an asynchronous replica when the synchronous one was available silently breaks that promise.
- **Not a delayed or reporting replica**, which may be minutes or hours behind.
- **Prefer the same region and zone layout** the application expects, so latency does not jump after failover.
- **Never two.** Two replicas each promoting themselves is split brain; only a consensus-backed lock or a single human operator should decide.

### How clients find the new primary

| Method | How it works | Typical redirection time | Watch out for |
|---|---|---|---|
| DNS name updated on failover | Clients resolve a name that now points to the new primary | TTL plus client caching: from a few seconds to over a minute | JVMs and some resolvers cache DNS (Java caches successful lookups for 30 seconds by default without a security manager); pools keep old connections |
| Virtual IP moved | The address moves to the new primary's machine | Seconds | Usually limited to one network segment; not available in many clouds |
| Proxy (HAProxy, ProxySQL, PgBouncer with health checks, RDS Proxy) | Clients always connect to the proxy, which checks who is primary | Seconds | The proxy itself needs redundancy |
| Multi-host driver string | The driver tries each host and keeps the one that accepts writes: `host=a,b,c target_session_attrs=read-write` in libpq (PostgreSQL 10+), `targetServerType=primary` in the JDBC driver | Seconds, at connection time | Existing connections must be dropped on error; check every client library supports it |

Whatever the method, connection pools must **validate connections** and discard them on errors, and application writes must handle the failover window: fail fast, retry with backoff, and make retries safe with **idempotency keys**, because a write sent just before the crash is *in doubt* (it may or may not have committed) ([[d4-idempotency]]).

```quiz
Q: A PostgreSQL primary with two asynchronous replicas handles 3,000 writes per second. Replica lag at the moment of a crash is 150 ms on replica B and 900 ms on replica C. The failover manager promotes B. Roughly how many acknowledged writes are lost, and what would make it zero?
- [ ] 2,700; nothing can make it zero with replication
- [x] About 450; making B a synchronous standby (and promoting only synchronous standbys) makes it zero for a single-machine failure
- [ ] About 450; lowering the detection timeout makes it zero
- [ ] Zero, because B was the most up-to-date replica
> Loss ≈ write rate × lag of the promoted replica = 3,000 × 0.15 s = 450 writes acknowledged by the primary but never received by B. Promoting the most current replica minimises the loss but does not remove it. Detection time affects how long writes are unavailable, not how much is lost. A synchronous standby has every acknowledged commit, so promoting it loses nothing, at the cost of an in-region round trip per commit.
```

## Cross-Region Replication {#d5-multi-region-replication}

**Cross-region replication** keeps a copy of a database in a different geographic region, hundreds or thousands of kilometres away, connected over a wide-area network. It serves three purposes: **disaster recovery** if a whole region becomes unavailable, **local reads** for users far from the primary, and sometimes **local writes**. Distance changes the trade-offs sharply. Inside a region, round trips between availability zones take around a millisecond; between regions they take tens to hundreds of milliseconds (roughly 60–80 ms across the United States, 70–100 ms between the US east coast and Western Europe, and 150–250 ms between the US and Asia, depending on route). Waiting for that on every commit is usually unacceptable, so most cross-region replication is asynchronous, and its data-loss window is correspondingly larger.

### Three designs

```mermaid title="Three ways to replicate across regions"
flowchart TB
  subgraph DR ["1. Primary region + async DR / read replica"]
    P1[("Primary, us-east")] -.->|"async"| R1[("Replica, eu-west")]
  end
  subgraph WF ["2. Local reads, writes forwarded to one primary"]
    R2[("Replica, ap-south")] -->|"forwards writes"| P2[("Primary, us-east")]
    P2 -.->|"async"| R2
  end
  subgraph MA ["3. Writes in every region"]
    A[("Leader, us-east")] <-.->|"async + conflict resolution, or consensus"| B[("Leader, eu-west")]
  end
```

What to notice: in the first two designs there is still exactly one primary, so there are no write conflicts; distance only adds lag. The third design is the only one that offers fast local writes everywhere, and it either accepts conflicts or pays consensus latency on every write.

1. **One primary, asynchronous replica in another region.** The default for disaster recovery. Local reads in the second region are fast but lag by the cross-region delay plus replay time, usually under a second. Writes from that region travel to the primary. RPO for a region loss is the replication lag; RTO is the time to decide to fail over (often a human decision, because region-wide failures are rare and ambiguous) plus promotion and redirection. Managed examples: cross-region read replicas in RDS, Aurora Global Database (whose replication lag is typically under a second; AWS documents it), Cloud SQL cross-region replicas.
2. **Local reads with write forwarding.** The application in each region reads locally and sends writes to the primary region, either itself or through a database feature (Aurora Global Database's write forwarding). Users far away get fast reads and slower writes, and read-after-write needs the token techniques above, now with cross-region lag.
3. **Writes in every region.** Either **multi-leader** replication with conflict resolution (DynamoDB global tables, which reconcile concurrent writes with last-writer-wins; Cassandra with `LOCAL_QUORUM` in each data centre), or a **consensus-based** distributed database that places replicas in several regions and commits each write on a majority (Spanner, CockroachDB, YugabyteDB). The first gives local write latency and eventual consistency with possible lost updates; the second gives strong consistency with a cross-region round trip on writes. [[d4-replication]] covers conflict handling in depth.

### Bandwidth and lag under bursts

The cross-region link must carry the whole change stream. Its average is easy to estimate; its peaks are what create lag. Write-ahead log volume is often several times the logical data size, because it includes index changes and, in PostgreSQL, full page images after each checkpoint. Measure it (`pg_current_wal_lsn()` sampled over time, or binlog file growth).

The simulation below models a primary that normally generates 8 MB per second of WAL and runs a bulk import from 02:00 to 02:30 that generates 60 MB per second, over a link that gives replication 40 MB per second.

```js title="cross-region-backlog.js"
// A primary in one region streams its write-ahead log to a replica in another.
// Normal load generates 8 MB/s of log; a nightly bulk import from 02:00 to 02:30
// generates 60 MB/s. The cross-region link gives replication 40 MB/s.
// How far behind does the remote replica fall, and when has it caught up?
const LINK = 40;                                   // MB/s available to replication
const walRate = sec => (sec >= 2 * 3600 && sec < 2.5 * 3600 ? 60 : 8);
let backlog = 0, worst = { mb: 0, at: 0 }, caughtUp = null;
const samples = [];
for (let sec = 0; sec < 4 * 3600; sec++) {
  backlog = Math.max(0, backlog + walRate(sec) - LINK);
  if (backlog > worst.mb) worst = { mb: backlog, at: sec };
  if (sec > 2.5 * 3600 && backlog === 0 && caughtUp === null) caughtUp = sec;
  if (sec % 900 === 0) samples.push([sec, backlog]);
}
const clock = s => `${String(Math.floor(s / 3600)).padStart(2, '0')}:` +
  `${String(Math.floor(s / 60) % 60).padStart(2, '0')}`;
for (const [s, mb] of samples.filter(([s]) => s >= 7200 && s <= 3.25 * 3600))
  console.log(`${clock(s)} backlog ${String(mb).padStart(6)} MB`);
console.log(`worst backlog ${worst.mb} MB at ${clock(worst.at)}; ` +
  `caught up at ${clock(caughtUp)}`);
// Those megabytes are committed changes that exist only in the first region.
console.log(`a region loss at ${clock(worst.at)} loses ~${worst.mb} MB of committed changes`);
```

```output
02:00 backlog     20 MB
02:15 backlog  18020 MB
02:30 backlog  35968 MB
02:45 backlog   7168 MB
03:00 backlog      0 MB
03:15 backlog      0 MB
worst backlog 36000 MB at 02:29; caught up at 02:48
a region loss at 02:29 loses ~36000 MB of committed changes
```

During the import the backlog grows at 60 − 40 = 20 MB per second, reaching 36 GB after 30 minutes. Afterwards it drains at 40 − 8 = 32 MB per second, so it takes 36,000 / 32 ≈ 1,125 seconds, about 19 minutes, to catch up, at 02:48. In time terms, at 02:30 the remote replica has received 40 × 1,800 = 72 GB of the 108 GB the import produced, so it is applying changes from about 02:20: **ten minutes behind**. A region failure at 02:29 would lose 36 GB of committed changes, against the usual sub-second RPO. The lessons: the RPO you quote for cross-region replication must be the RPO **during peaks**, not the average; bulk jobs should be throttled to stay under link capacity; and lag alerts on the DR replica matter as much as on user-facing replicas.

A simple capacity check: if the primary's peak write rate is W MB per second and the link sustains L, then lag stays bounded only while W < L, and a burst of length T creates a backlog of (W − L) × T that drains at (L − normal rate). Compression of the replication stream (supported by MySQL's binlog transaction compression and by many network tunnels) can raise the effective L.

```quiz
Q: A primary normally writes 5 MB/s of log, but a 20-minute batch job raises it to 30 MB/s. The cross-region link carries 25 MB/s of replication. How large does the backlog get, and how long after the job does the DR replica catch up?
- [ ] 36 GB; about 30 minutes
- [x] 6 GB; about 5 minutes
- [ ] 6 GB; about 4 minutes
- [ ] No backlog, because the average rate is below 25 MB/s
> During the job the backlog grows at 30 − 25 = 5 MB/s for 1,200 s, so 6,000 MB. Afterwards the link has 25 − 5 = 20 MB/s of spare capacity, so it drains in 6,000 / 20 = 300 s. The 4-minute answer divides by the full 25 MB/s, forgetting that normal writes keep arriving while it drains. A daily average below the link rate says nothing about peaks, which is what sets the RPO at the worst moment.
```

### A region-failover runbook

Region failovers are rare, ambiguous and expensive to reverse, so they are usually initiated by people following a rehearsed runbook, with automation for each step:

1. **Decide.** Confirm the primary region is really unavailable (not only one service or the monitoring path). Agree on who decides and the threshold, such as "primary unreachable for 10 minutes and the cloud provider confirms a regional incident".
2. **Stop writes to the old primary.** Fence it: revoke its network access or credentials, so if it comes back it cannot accept writes that would later conflict.
3. **Record the replica's position.** Note the last applied log position or timestamp in the surviving region: that is the exact data-loss boundary, needed later for reconciliation.
4. **Promote the remote replica.** Managed services provide a "promote" or "failover global database" operation.
5. **Redirect traffic.** Switch DNS or global load balancing to the surviving region; scale up its application tier, which has been running small.
6. **Communicate the data-loss window** to the business: which time range of orders or payments may be missing.
7. **After recovery,** rebuild the old region as a replica of the new primary (never let it resume as primary), reconcile the lost window from logs, queues or payment providers, and decide whether and when to fail back.

Rehearse it. A disaster-recovery replica that has never been promoted in a drill is a hope, not a plan.

### Residency and cost

Replicating to another region copies personal data across borders. Data-residency rules (in the EU, for example, under the GDPR's restrictions on transfers) may require that some data stay in a region, which pushes designs towards partitioning users by home region ([[d5-sharding]]) rather than replicating everything everywhere. Cross-region data transfer is also billed by most cloud providers, so a write-heavy database can incur a meaningful monthly cost just for its replication stream.

```quiz
Q: A team wants users in Singapore to get fast reads from a PostgreSQL database whose primary is in Virginia, and wants writes from Singapore to stay correct. Which design is simplest and safe?
- [ ] Make the Singapore replica a synchronous standby so it is always current
- [x] An asynchronous read replica in Singapore for reads, writes sent to the Virginia primary, and log-position tokens or primary reads for read-after-write
- [ ] Promote the Singapore replica to a second primary and let both accept writes
- [ ] Use DNS-based routing so Singapore users connect only to the Singapore replica for everything
> A local asynchronous replica gives fast reads; writes go to the single primary, so there are no conflicts. Because cross-region lag is larger, reads that follow a user's own write need a token check or the primary. A synchronous standby across the Pacific would add over 200 ms to every commit worldwide. Two primaries need conflict resolution, which plain PostgreSQL replication does not provide. Sending writes to a read-only replica fails.
```

## Worked example: a topology for an online store

Requirements: an online store in one primary region, with 3,000 writes per second and 45,000 reads per second at peak; zero loss of acknowledged orders on a machine or zone failure; write outage under 1 minute on such a failure; regional disaster recovery with RPO under 5 seconds in normal operation; heavy finance reports that must not affect customers.

**Estimates.** WAL volume: assume about 2 KB of WAL per write (row plus index changes), so 3,000 × 2 KB = 6 MB per second at peak, about 520 GB per day at peak rate (less on average). Reads: from benchmarks, about 12,000 indexed reads per second per replica, so 45,000 / 12,000 ≈ 3.75 → 4 replicas, plus one for redundancy, 5. Cross-region link for the DR copy must sustain well over 6 MB per second; budget 3–5 times that for bursts.

**Topology.**

```mermaid title="Replication topology for the store"
flowchart TB
  subgraph R1 ["Primary region"]
    P[("Primary, zone A")] -->|"sync (ANY 1)"| S1[("Standby, zone B")]
    P -->|"sync candidate"| S2[("Standby, zone C")]
    P -.->|"async"| RR1[("Read replica 1")]
    P -.->|"async"| RR2[("Read replica 2")]
    RR1 -.->|"cascade"| RR3[("Read replicas 3-5")]
    P -.->|"async, may lag"| REP[("Reporting replica")]
  end
  subgraph R2 ["DR region"]
    DR[("DR replica")]
  end
  P -.->|"async, cross-region"| DR
  PX["Proxy + failover manager (Patroni + etcd)"] --> P
```

What to notice: two synchronous candidates in different zones (`ANY 1 (s1, s2)`) mean a single standby failure never blocks commits, and failover always has a zero-loss candidate. Read replicas cascade so the primary does not stream to every replica. Reporting has its own replica that may lag. The DR replica is asynchronous.

**Guarantees, stated with numbers.** Machine or zone failure: RPO 0 (a synchronous standby is promoted), RTO about 30–45 seconds (25–30 s detection with the default lease, a few seconds to promote, a few to redirect through the proxy). Region failure: RPO ≈ cross-region lag, normally under a second, as large as minutes during bulk jobs unless they are throttled; RTO in the tens of minutes, because the decision is human. Commit latency: local flush plus an in-region round trip, about 1–2 ms. Reads: customer pages from the read pool with lag-aware routing; "my orders" and checkout with tokens or the primary.

## Failure walkthroughs

### The synchronous standby dies

1. The primary has one named synchronous standby (`synchronous_standby_names = 's1'`); s1's disk fails.
2. Every commit now waits for an acknowledgement that will never come. Writes hang; connection pools fill; the application times out.
3. **Fix**: list several candidates (`ANY 1 (s1, s2)`), so any healthy one acknowledges. With MySQL semi-sync, the same failure causes a 10-second stall per timeout and then a silent switch to asynchronous replication, so alert on the semi-sync status, not only on lag.

### A replication slot fills the primary's disk

1. A logical replication slot feeds a change-data-capture connector. The connector crashes on a Friday evening and nobody notices.
2. PostgreSQL keeps all WAL the slot has not confirmed. WAL accumulates at 6 MB per second, about 500 GB a day.
3. On Sunday the primary's disk fills, and the primary stops accepting writes: a full outage caused by a reporting pipeline.
4. **Fix**: set `max_slot_wal_keep_size` (PostgreSQL 13+) so a stuck slot is invalidated instead of filling the disk; alert on slot lag in bytes; treat downstream consumers as part of the database's availability.

### Failover with stale DNS

1. The primary fails; the failover manager promotes a standby in 20 seconds and updates the DNS record, whose TTL is 60 seconds.
2. Application servers keep resolving the old address for up to 60 seconds, and Java services keep their own cache for 30 seconds more. Existing pooled connections point at the dead machine and fail one by one as they are used.
3. Write outage lasts close to two minutes instead of 25 seconds.
4. **Fix**: short TTLs on database names (5–10 seconds) and matching client DNS caching, connection validation in pools, or a proxy or multi-host driver strings so clients never depend on DNS for failover.

### The old primary comes back

1. A network partition isolates the primary for 40 seconds. The failover manager promotes a standby after 30.
2. With proper fencing, the old primary, unable to renew its leader key, has already demoted itself and refuses writes. When the partition heals, it sees the new leader and rejoins as a replica after `pg_rewind`.
3. Without fencing, application servers that could still reach it kept writing for 10 seconds. Now two histories exist. Some orders exist only on the old primary, with ids that may collide with orders on the new one.
4. **Fix**: fencing is not optional. Use a failover manager that holds leadership in a consensus store, and make the old primary unable to accept writes (demotion, revoked credentials, cut network) before promoting another.

## In real systems

- **PostgreSQL** offers physical streaming replication with hot standbys, per-transaction `synchronous_commit`, quorum-style synchronous standbys, replication slots, cascading and delayed standbys, and logical replication for selective copies and major-version upgrades. Failover is external: Patroni, repmgr, pg_auto_failover or a managed service.
- **MySQL** replicates through the binlog (row-based by default), uses GTIDs to identify transactions, offers lossless semi-synchronous replication with fallback to async, multi-threaded appliers, and Group Replication / InnoDB Cluster for consensus-based setups. Orchestrator and managed services handle failover; ProxySQL routes reads.
- **Amazon RDS** provides Multi-AZ (a synchronous standby, not readable), Multi-AZ DB clusters (two readable standbys) and asynchronous read replicas, including cross-region. **Aurora** separates compute from a storage layer that keeps six copies across three availability zones and writes to a quorum of them, so its replicas share storage and typically lag by well under a second; Aurora Global Database replicates storage across regions.
- **MongoDB** replica sets replicate an operation log (oplog) to secondaries and elect a new primary automatically (typically in about 10–12 seconds with default settings); read preferences route reads, and causally consistent sessions provide read-your-writes on secondaries.
- **Redis** replicates asynchronously; Sentinel or Redis Cluster performs failover, which can lose recent writes.
- **Spanner, CockroachDB and YugabyteDB** replicate each range with consensus, so failover is automatic and loses nothing, and multi-region placement is a configuration choice that trades write latency for survivability.

## Trade-offs and alternatives

| Choice | Write latency | Consistency of reads | Cost | Complexity | Failure behaviour | Choose this when... |
|---|---|---|---|---|---|---|
| Async read replicas only | Unchanged | Replica reads lag; primary reads current | Low per replica | Low | Failover loses the lag window | Read scaling for data that tolerates seconds of staleness and a small loss window |
| Sync standby in another zone (+ async replicas) | +1 in-region round trip (about 1 ms) | As above | One always-on standby | Moderate | Zero loss on machine or zone failure if the standby is promoted | The default for important transactional data |
| Storage-level replication (Aurora, AlloyDB) | Quorum write to storage, no replica replay on the write path | Replicas typically well under a second behind | Premium managed pricing | Low to operate | Fast failover, zero loss within the region | You want managed high availability and fast replicas and accept cloud lock-in |
| Async cross-region DR replica | Unchanged | Remote reads lag more | Cross-region transfer, idle capacity | Moderate (runbook, drills) | Region loss costs the cross-region lag | Required regional disaster recovery with RPO in seconds |
| Sync cross-region | +cross-region round trip (tens to hundreds of ms) | Strong | High | Moderate | Zero loss on region failure; writes stall if the remote is unreachable | Rare, critical, low-volume data such as ledgers or configuration |
| Consensus-based distributed SQL across regions | Majority round trip per write | Strong (serialisable) | High | Moderate to operate, low for applications | Automatic, lossless failover; minority side unavailable | Global applications needing strong consistency and automatic regional survival |
| Cache instead of more replicas | Unchanged | Depends on invalidation | Low per read | Moderate | Cache loss sends load to the database | Hot, repeated reads of the same keys |

## Common mistakes

**Treating replicas as backups.** Mistakes replicate in milliseconds. Keep point-in-time recovery and test restores.

**Sending every `readOnly` query to replicas.** Reads that follow the same user's write need the primary or a token check; otherwise users see their changes vanish.

**Using a fixed pin window and calling it consistent.** A window guesses lag. Any lag spike longer than the window brings the bug back. Use log-position tokens where correctness matters.

**No lag-aware routing.** A replica stuck an hour behind keeps serving user traffic. Remove replicas from the pool above a lag threshold and alert.

**A single synchronous standby.** Its failure blocks every commit in PostgreSQL, or silently downgrades to async in MySQL. List several candidates and alert on mode changes.

**Promoting an asynchronous replica while claiming zero RPO.** Zero loss holds only if failover promotes a node that acknowledged every commit.

**Failover without fencing.** A presumed-dead primary that is only cut off keeps accepting writes, and you get split brain.

**Detection timeouts below normal pauses.** Needless failovers are outages, and with async replication each one loses data.

**Long DNS TTLs and unvalidated connection pools.** Failover finishes in 20 seconds and the application keeps talking to the dead primary for two minutes.

**Ignoring replication slots and downstream consumers.** A stuck consumer can fill the primary's disk.

**Quoting the average cross-region lag as the RPO.** Bulk jobs and bursts make the real RPO minutes. Throttle them and measure peaks.

## Interview perspective

Replication questions arrive as follow-ups: "the database is a single point of failure, fix it", "reads are 20 times writes, scale it", "what happens when the primary dies?", "users in Asia are slow". Interviewers listen for numbers and for awareness of lag.

> [!INTERVIEW] What a strong answer sounds like
> "Primary with a synchronous standby in a second zone, so a machine failure loses nothing and costs about a millisecond per commit, plus four async read replicas for catalogue reads, sized from 45,000 reads per second at about 12,000 per replica plus one spare. Reads of a user's own data after a write carry the commit's LSN, and we only use a replica that has replayed it, otherwise the primary. Failover is Patroni with etcd, so only the lease holder can be primary; detection about 30 seconds, total write outage under a minute, and clients go through a proxy so DNS caching doesn't matter. For region loss there's an async replica in another region, RPO about a second normally; we throttle bulk jobs so it stays that way."

Questions you should expect, and what a strong answer covers:

- **"How do you scale reads?"** Replicas sized with arithmetic and N + 1, lag-aware routing, a cache for hot keys, and which reads must stay on the primary.
- **"How do you avoid stale reads after a write?"** Primary for own data, pin windows and their weakness, log-position tokens, monotonic reads, cross-device edge cases.
- **"Walk me through failover."** Detection, candidate choice, lease or lock, promotion, reconfiguration, redirection, fencing, rejoining the old primary; RTO broken into parts.
- **"How much data could you lose?"** Write rate × lag for async; zero for a promoted synchronous standby; in-doubt writes and idempotency keys.
- **"How would you do multi-region?"** DR replica versus local reads with forwarded writes versus multi-leader versus consensus; latency numbers; RPO during bursts; the runbook.
- **"Replica or cache?"** Varied queries and isolation versus hot repeated keys; staleness sources for each.

Follow-ups interviewers push on: "What if the synchronous standby is the one that dies?", "What does the user see during the 30 seconds of failover?", "How does the old primary know not to accept writes?", "What lag do you alert on?", and "How many replicas before you would shard instead?".

Mistakes that cost candidates: "add replicas" for a write-bound database; ignoring lag entirely; claiming zero data loss with asynchronous replication; designing failover without fencing; confusing replication (copies) with sharding (splitting, [[d5-sharding]]); and quoting a cross-region synchronous design without noticing it adds a cross-ocean round trip to every commit.

## Practice

### Easy: size a read fleet

A news site serves 90,000 database reads per second at peak and 500 writes per second. One replica handles 15,000 of these reads per second at target latency. How many read replicas do you need with one spare, and what is the peak utilisation per replica? Would adding replicas help if the site's problem were write latency instead?

> [!HINT] Hint
> Divide, round up, add the spare, then divide the load by the replica count.

> [!HINT] Solution
> 90,000 / 15,000 = 6 replicas at full utilisation, which leaves no headroom; with one spare, 7. Peak utilisation = 90,000 / 7 ≈ 12,860 per replica ≈ 86%, which is high; losing a replica leaves 6 at exactly 100%. A safer plan is 8 (75% each, 86% with one down). Adding replicas does nothing for write latency: every replica replays every write, and writes still go only to the primary. Write problems need query and index fixes, batching, a bigger primary, or sharding.

### Medium: calculate a failover's RTO and RPO

A MySQL primary with GTIDs serves 4,000 writes per second. It has a lossless semi-synchronous replica in another zone and an asynchronous replica in another region with 700 ms typical lag. Failover is automated: detection after 3 missed checks 5 seconds apart, 8 seconds to promote and reconfigure, then clients reconnect through DNS with a 30-second TTL. (1) What are the RTO and RPO for a primary machine failure? (2) What if the semi-sync replica had crashed an hour earlier and nobody noticed? (3) What two changes shorten the RTO most?

> [!HINT] Hint
> RTO is detection + promotion + redirection. For (2), remember what MySQL semi-sync does when no replica acknowledges.

> [!HINT] Solution
> (1) Detection ≈ 15 s, promotion ≈ 8 s, redirection up to 30 s (plus client caching), so RTO ≈ 53 seconds or more. RPO = 0 if the semi-sync replica is promoted, because lossless semi-sync means every acknowledged commit had reached it.
>
> (2) When the semi-sync replica crashed, the source waited 10 seconds (the default timeout) on the first commits and then fell back to asynchronous replication. For the following hour, the only other copy was the cross-region replica. A primary failure now means promoting it (or waiting for repair): RPO ≈ 4,000 × 0.7 s ≈ 2,800 acknowledged writes, plus a cross-region latency jump for the application. The lesson is to alert on semi-sync status and the number of semi-sync replicas, and to keep two semi-sync candidates.
>
> (3) Replace DNS with a proxy or multi-host connection strings (saves up to ~30 s), and tune detection to what the primary's normal pauses allow, for example 2 checks 4 seconds apart if measurements show pauses never exceed 5 seconds (saves ~7 s). Promotion time is usually already small.

### Hard: read-your-writes across regions and devices

A social app has its PostgreSQL primary in Frankfurt and asynchronous read replicas in Frankfurt, Virginia and Singapore. Cross-region lag is normally 150–400 ms, occasionally 10 seconds. Users post comments and edit profiles, often from a phone and then a laptop. Requirements: a user must always see their own changes on any device; nobody should ever see a comment thread go backwards in time; reads should stay local whenever possible; the Frankfurt primary should not take more than 10% of all reads. Design the routing.

> [!HINT] Hint
> Tokens solve the single-session case. Ask where a token lives so that a second device can find it, and what "never goes backwards" requires when a user's reads move between replicas.

> [!HINT] Solution
> **Write path**: after each commit, the API reads `pg_current_wal_lsn()` and stores it as the user's **last-write position** in a small, fast, replicated store keyed by user id (a Redis cluster per region with the value also returned to the client in a response header). Storing it server-side per user, not only in the session, is what makes it work on the second device.
>
> **Read path**: every request determines a **required position** = max(the user's last-write position, the highest position this client has already seen, sent back in a header). The local replica serves the read if `pg_last_wal_replay_lsn() >= required`. If not, the request waits up to 50–100 ms (polling the replica's replayed position, cheap), which covers normal lag in the same region and often cross-region. If still behind, it reads from the primary in Frankfurt.
>
> **Monotonic reads**: the response returns the replica's replayed position, and the client sends the maximum it has seen on the next request, so a later read can never be served by a replica older than one that served an earlier read. Within a region, pinning a session to one replica by hashing the user id also helps.
>
> **Primary load**: only reads that arrive before the local replica has caught up fall through, which, from the read-after-write simulation's shape, is a small fraction even of post-write reads, and post-write reads are a small fraction of all reads. During a 10-second cross-region lag spike, fall-through rises in that region; protect the primary with a per-region budget (for example, at most 10% of capacity), and beyond it serve the stale replica read with a "syncing" indicator rather than overload the primary.
>
> **What is not covered**: other users' changes (Bob may see Alice's comment a moment late, which is acceptable) and caches, which must be keyed or invalidated with the same positions.

## Quick revision {#quick-revision}

- Replication goals: high availability, read scaling, disaster recovery, isolating heavy work. State RPO (data you may lose) and RTO (time to recover) for every design. Replicas are not backups; keep point-in-time recovery.
- Mechanisms: physical WAL streaming (PostgreSQL), row-based binlog with GTIDs (MySQL), logical replication (selective, cross-version), storage-level (Aurora), consensus per range (Spanner, CockroachDB).
- PostgreSQL `synchronous_commit`: off, local, remote_write, on (standby flushed), remote_apply (standby replayed). List several sync candidates (`ANY 1 (...)`). MySQL semi-sync falls back to async after 10 s by default.
- Lag in bytes (LSN difference) and in seconds (replay timestamp or heartbeat row); monitor both.
- Read replicas scale reads, not writes. Size = peak reads / per-node capacity, plus a spare, with headroom. Lag-aware routing removes lagging replicas. Long queries conflict with replay: dedicated reporting replica.
- Read-after-write: own data from primary; pin window (guesses lag); log-position token (correct, minimal primary load); wait on replica (`WAIT_FOR_EXECUTED_GTID_SET`); `remote_apply`. Monotonic reads: carry the max position seen or stick to one replica. Store last-write position per user for cross-device.
- Failover RTO = detection + promotion + redirection. Async loss ≈ write rate × lag of promoted replica; zero if a synchronous standby is promoted.
- Leader lease in a consensus store (Patroni + etcd) prevents split brain; old primary rejoins with `pg_rewind`. Detection timeout above normal pauses; needless failovers lose data with async replication.
- Redirection: DNS (TTL and client caching), VIP, proxy, multi-host drivers (`target_session_attrs=read-write`). Validate pooled connections; idempotency keys for in-doubt writes.
- Cross-region: async DR replica, local reads with forwarded writes, or writes everywhere (multi-leader with conflicts, or consensus with latency). RPO must be measured at peak: backlog = (write rate − link) × burst, drain at (link − normal rate). Rehearse the region-failover runbook; mind data residency.

## Key takeaways {#key-takeaways}

- Replication buys availability, read capacity, recovery and distance, but every replica is a little behind, so every design must say which reads may be stale and how much data a failure may lose.
- Read replicas are the cheapest read scaling there is; size them with arithmetic and spare capacity, route away from lagging ones, and keep heavy reports on a separate replica.
- Read-your-writes is a routing problem; log-position tokens solve it exactly and cheaply, while fixed pin windows only guess.
- Failover time is detection plus promotion plus redirection; data loss is write rate times lag, and only a promoted synchronous standby makes it zero.
- Fencing through a leader lease is what keeps failover from creating two primaries.
- Cross-region replication is usually asynchronous; quote its RPO at peak load, throttle bulk work, and rehearse the runbook before you need it.
