---
summary: This lesson covers how PostgreSQL keeps copies of a database in sync and how it keeps a busy database healthy over time. You will learn the write-ahead log, physical and logical replication, synchronous commit, replication slots and lag, then VACUUM, autovacuum, transaction ID wraparound, index and table rebuilds, and the catalogs and views used to monitor a production server — all for PostgreSQL 16.
difficulty: advanced
minutes: 110
objectives:
  - Explain how the write-ahead log makes commits durable and how standbys replay it to stay in sync
  - Compare asynchronous, synchronous and logical replication and choose a setting from RPO and latency requirements
  - Diagnose replication lag and replication-slot WAL retention from pg_stat_replication and pg_replication_slots
  - Explain why VACUUM exists, calculate when autovacuum triggers, and tune it for a large hot table
  - Describe transaction ID wraparound, what holds back freezing, and how to monitor it
  - Use catalogs, statistics views and pg_stat_statements in a repeatable slow-query and capacity workflow
---

## Introduction

A single PostgreSQL server is a single point of failure. If its disk dies, recent data is gone; if it crashes, the application is down until someone restores it; and if read traffic outgrows one machine, there is nowhere to send it. **Replication** solves this by keeping one or more additional servers — **standbys** or **replicas** — continuously up to date with the **primary**, so they can take over on failure or serve read-only queries.

A busy server also degrades over time if nobody looks after it. Every `UPDATE` and `DELETE` leaves old row versions behind ([[c7-mvcc]]); transaction IDs are a finite 32-bit counter that must be recycled safely; indexes bloat; statistics drift. PostgreSQL handles most of this automatically through **VACUUM** and **autovacuum**, but production engineers must understand those mechanisms well enough to notice when they fall behind.

The two halves of this lesson share one foundation: the **write-ahead log (WAL)**. Replication works by shipping WAL; vacuum's progress, and the things that block it, are visible in the same system views you use to watch replication. So the lesson starts with WAL, builds replication on it, then turns to the maintenance and monitoring every operator needs. Behaviour and defaults are for **PostgreSQL 16** unless a version is named.

## Before you start

- **Transactions and durability** — what commit promises: [[c7-transactions]] and [[c7-durability]].
- **MVCC** — row versions, `xmin`/`xmax`, snapshots and dead tuples: [[c7-mvcc]] and [[c7-tuple-versions]].
- **Locks** — table lock modes, especially `ACCESS EXCLUSIVE` and `SHARE UPDATE EXCLUSIVE`: [[c7-table-lock-modes]].
- **Indexes and query plans** — what an index is and how to read `EXPLAIN`: [[c7-indexes]] and [[c7-query-plans]].

The distributed-systems view of replication — leaders and followers, consistency models, quorum — is in [[d4-replication]]. This lesson is about how PostgreSQL specifically does it.

## The intuition

Think of a shop's ledger. Before the shopkeeper moves anything on the shelves, they write a line in the ledger: "moved 3 apples from crate A to crate B". If the shop floods overnight and the shelves are a mess, the ledger lets them rebuild the exact state by replaying each line in order. That ledger is the WAL. A second shop that receives a photocopy of every new ledger page and replays it stays identical to the first — that is physical replication. A second shop that only receives a summary ("sold 3 apples") and records it in its own way is logical replication.

The shelves themselves accumulate clutter: when a price label changes, the old label is not removed immediately because a customer who is mid-purchase might still be reading it. Someone has to walk the aisles and throw away labels nobody can see any more. That is vacuum. Where the analogy stops: PostgreSQL's "labels" are whole row versions on disk pages, and the cleaning also has a second, critical job — freezing old transaction IDs — that has no counterpart in a shop.

## Write-Ahead Log (WAL) {#c7-wal}

The **write-ahead log** is an append-only record of every change PostgreSQL makes to its data files. The rule that gives it its name is: **a change must be written to the WAL, and the WAL flushed to durable storage, before the data page it describes may be written to disk.** With that rule, the database can always recover after a crash by replaying the log from the last known-good point.

### Why the WAL exists

Data files are updated in 8 KB pages scattered across the disk. Writing every changed page to disk at each commit would mean many random writes per transaction. Instead, at commit PostgreSQL only needs to flush the WAL — a sequential append — and can write the changed data pages later, in the background, in bulk. If the server crashes before those pages reach disk, replaying the WAL recreates the changes. This makes commits both durable and fast, and it gives replication something to ship.

### Records, segments and LSNs

Each change produces a **WAL record**: "insert this tuple at page 812, offset 4 of relation 16384", "commit transaction 7310", and so on. Records are appended to **WAL segment files** in `pg_wal/`, 16 MB each by default. Every position in the log has a **Log Sequence Number (LSN)**, a 64-bit byte offset printed as two hex numbers like `0/3A2F1B8`. LSNs only grow, so comparing two LSNs tells you which change came first, and subtracting them tells you how many bytes of WAL lie between — the basis of every replication-lag measurement.

```sql
SELECT pg_current_wal_lsn();                     -- e.g. 0/3A2F1B8
SELECT pg_walfile_name(pg_current_wal_lsn());    -- the segment file holding it
SELECT pg_size_pretty(pg_wal_lsn_diff('0/5000000', '0/3000000'));  -- 32 MB
```

### Commit, checkpoints and full-page writes

At `COMMIT`, the backend writes a commit record and waits until WAL up to that record is flushed (`fsync`) to disk. Only then does the client see success; that is the moment durability is guaranteed. The `synchronous_commit` setting can relax this (covered with [[c7-synchronous-replication]]).

A **checkpoint** writes all dirty data pages to disk and records a point from which recovery can start. WAL older than the last checkpoint (and not needed by replicas or archiving) can be recycled. Checkpoints run every `checkpoint_timeout` (default 5 minutes) or earlier when WAL since the last checkpoint approaches `max_wal_size` (default 1 GB). Frequent checkpoints shorten crash recovery but cost more I/O; the server logs a warning if checkpoints are forced by WAL volume too often.

Because a crash could happen halfway through writing an 8 KB page (leaving a **torn page**), the first change to each page after a checkpoint writes the *entire page image* into the WAL. These **full-page writes** (`full_page_writes = on`, which you should leave on) are why WAL volume spikes right after each checkpoint.

### wal_level

`wal_level` controls how much information goes into the WAL:

| Value | Contains | Enables |
|---|---|---|
| `minimal` | Only what crash recovery needs | Crash recovery; some bulk loads skip WAL |
| `replica` (default) | Enough for physical standbys and archive recovery | Streaming replication, point-in-time recovery ([[c7-pitr]]) |
| `logical` | Additionally, information to decode row changes | Logical replication and change-data capture |

Changing `wal_level` requires a restart. `logical` adds some WAL volume, so set it when you need it.

### Archiving

Besides streaming to standbys, completed WAL segments can be copied elsewhere with `archive_command` or (PostgreSQL 15+) an `archive_library`. A base backup plus archived WAL lets you restore to any moment — the basis of backups covered in [[c7-backup-restore]] and [[c7-pitr]].

## Physical Streaming Replication {#c7-streaming-replication}

**Physical streaming replication** keeps a standby server as an exact, block-for-block copy of the primary by continuously sending it the primary's WAL and replaying it. The standby has the same databases, tables, indexes and even the same physical layout on disk; it is not a separate database that receives SQL, but a second copy of the same one.

### The processes involved

On the primary, a **walsender** process runs for each connected standby and sends WAL as it is generated. On the standby, a **walreceiver** process receives it and writes it to the standby's own `pg_wal`, and the **startup process** replays it into the data files — the same code path crash recovery uses, simply never finishing.

```mermaid title="Physical streaming replication"
flowchart LR
  App["Application writes"] --> P["Primary"]
  P --> W["WAL in pg_wal"]
  W --> S1["walsender"]
  S1 -->|"WAL stream over TCP"| R1["walreceiver on standby"]
  R1 --> SW["standby pg_wal"]
  SW --> ST["startup process replays"]
  ST --> D["standby data files"]
  RO["Read-only queries"] --> D
```

### Setting one up

The outline, for PostgreSQL 12 and later (the old `recovery.conf` file was removed in 12):

1. On the primary, ensure `wal_level = replica` (the default) and `max_wal_senders` is high enough (default 10). Create a role with the `REPLICATION` attribute and allow it in `pg_hba.conf` for the `replication` pseudo-database.
2. On the new standby host, clone the primary with `pg_basebackup -h primary -U replicator -D /var/lib/postgresql/16/main -R -X stream -S standby1 -C`. `-R` writes `primary_conninfo` into `postgresql.auto.conf` and creates an empty `standby.signal` file; `-C -S standby1` creates a replication slot ([[c7-replication-slots]]).
3. Start the standby. The presence of `standby.signal` tells it to stay in recovery and stream from the primary.

With `hot_standby = on` (the default), the standby accepts **read-only** queries while it replays; such a server is called a **hot standby**. Any write fails with `ERROR: cannot execute INSERT in a read-only transaction`.

### Hot standby conflicts

Replay and queries on the standby can collide. Suppose a long report on the standby is reading old row versions, and the primary vacuums those versions away. When the standby replays that vacuum record, it would remove rows the report still needs. The standby must either delay replay or cancel the query. It waits up to `max_standby_streaming_delay` (default 30 seconds), then cancels the query with `ERROR: canceling statement due to conflict with recovery`. The trade-offs:

- Raise `max_standby_streaming_delay` (or set `-1` to wait forever): queries survive, but lag grows while replay waits.
- Turn on `hot_standby_feedback`: the standby tells the primary the oldest snapshot it needs, so the primary's vacuum does not remove those rows. Queries survive and lag stays low, but long standby queries now cause bloat **on the primary** — exactly as if they ran there.

Other conflicts come from `ACCESS EXCLUSIVE` locks replayed from the primary (for example a `DROP TABLE` or a vacuum truncating a table) and from dropped tablespaces or databases.

### Promotion and failover

**Promotion** turns a standby into a writable primary: `SELECT pg_promote();` (PostgreSQL 12+) or `pg_ctl promote`. The standby finishes replaying the WAL it has, switches to a new **timeline**, and starts accepting writes. The old primary, if it comes back, must not keep accepting writes or you get **split-brain** — two primaries with diverging data ([[d4-split-brain-fencing]]). It must be rebuilt as a standby, often with `pg_rewind` to avoid a full re-copy.

PostgreSQL itself does not detect primary failure or promote automatically. Tools such as **Patroni** (with etcd or Consul for consensus) or a managed service (Amazon RDS Multi-AZ, Google Cloud SQL, Azure) handle detection, promotion and redirecting clients, usually via a virtual IP, DNS change or connection pooler.

### What physical replication cannot do

Because it copies blocks, a physical standby must run the same major version and platform as the primary, replicates *everything* (you cannot pick tables), and is read-only. Those limits are what logical replication removes.

## Synchronous vs Asynchronous Replication {#c7-synchronous-replication}

**Asynchronous replication** — the default — means the primary confirms a commit to the client as soon as the WAL is flushed to the primary's own disk; standbys receive it a moment later. **Synchronous replication** means the primary waits until one or more chosen standbys confirm they have the WAL before it tells the client the commit succeeded. The choice trades write latency against how much data you could lose if the primary disappears.

### The risk window

With asynchronous replication there is always a window — usually milliseconds, sometimes seconds or more under load — where a transaction is committed on the primary but not yet on any standby. If the primary's disk is destroyed in that window and you promote a standby, those transactions are lost. The amount of data you can lose is your **Recovery Point Objective (RPO)**; asynchronous replication gives an RPO of "whatever the lag was".

### Turning it on

```ini
# postgresql.conf on the primary
synchronous_standby_names = 'FIRST 1 (standby_a, standby_b)'
synchronous_commit = on
```

Names match each standby's `application_name` in its `primary_conninfo`. `FIRST 1 (a, b)` waits for the first-listed connected standby (priority order); `ANY 2 (a, b, c)` waits for any two of three (**quorum commit**). An empty `synchronous_standby_names` means asynchronous.

### How far "confirmed" goes

`synchronous_commit` decides what the primary waits for. The values, from weakest to strongest:

| Value | Commit returns after | Survives |
|---|---|---|
| `off` | WAL written to OS buffer on primary; flush happens shortly after | Not a crash of the primary (a tiny window of recent commits may be lost; data stays consistent) |
| `local` | WAL flushed on primary only | Primary crash; not loss of the primary |
| `remote_write` | Standby has written WAL to its OS | Primary loss, unless the standby's OS also crashes |
| `on` (default) | Standby has flushed WAL to disk | Loss of the primary |
| `remote_apply` | Standby has replayed it, so queries there see it | Loss of primary, and gives read-your-writes on that standby |

When `synchronous_standby_names` is empty, `remote_write`, `on` and `remote_apply` all behave like `local`. The setting can be changed per transaction, which is powerful: keep the server synchronous but let low-value writes skip the wait.

```sql
BEGIN;
SET LOCAL synchronous_commit = local;   -- this click-tracking insert need not wait
INSERT INTO page_clicks ...;
COMMIT;
```

### The cost

Every synchronous commit pays at least one network round trip to a standby, plus its disk flush. In the same data centre that may be a millisecond; across regions, tens of milliseconds per commit. Worse, **if no synchronous standby is available, commits wait indefinitely** — the primary keeps running queries but every writing transaction hangs at `COMMIT`. This is why production setups list at least two candidates (`FIRST 1 (a, b)` or `ANY 1 (a, b)`), and why HA tools adjust `synchronous_standby_names` when standbys fail.

Note what synchronous replication does *not* give you: it does not make reads on a standby consistent with the primary unless you use `remote_apply`, and even then only for the standbys being waited on.

## Replication Slots & WAL Retention {#c7-replication-slots}

A **replication slot** is a named, persistent record on the primary of how far a particular consumer (a standby or a logical subscriber) has received the WAL. Its purpose is to stop the primary from recycling WAL segments that consumer still needs.

### The problem slots solve

Without a slot, the primary removes old WAL after each checkpoint once it is not needed for crash recovery. If a standby disconnects for an hour and the primary has recycled the WAL it missed, the standby can never catch up: it fails with `requested WAL segment … has already been removed` and must be rebuilt from a new base backup. Before slots (PostgreSQL 9.4), operators set `wal_keep_segments` — now `wal_keep_size` (PostgreSQL 13+) — to keep a fixed amount of extra WAL and hoped it was enough.

With a slot, the primary keeps every segment from the slot's `restart_lsn` onwards, however long the consumer is away.

```sql
SELECT pg_create_physical_replication_slot('standby1');

SELECT slot_name, slot_type, active, restart_lsn, wal_status,
       pg_size_pretty(pg_wal_lsn_diff(pg_current_wal_lsn(), restart_lsn)) AS retained
FROM pg_replication_slots;
```

### The danger

The same guarantee is a hazard. A slot whose consumer is gone for good — a decommissioned standby, a broken change-data-capture connector — keeps WAL forever. `pg_wal` grows until the disk fills, and a primary that cannot write WAL stops accepting writes. An abandoned slot is one of the most common causes of PostgreSQL outages. Logical slots have a second effect: they also hold back the `catalog_xmin` horizon, preventing vacuum from cleaning system catalogs.

Defences:

- **Monitor** `pg_replication_slots`: alert on `active = false` for more than a few minutes and on retained WAL above a threshold.
- **Cap retention** with `max_slot_wal_keep_size` (PostgreSQL 13+; default `-1`, unlimited). When a slot exceeds it, the primary is allowed to remove WAL anyway and the slot's `wal_status` becomes `lost` — the consumer must be rebuilt, but the primary survives. A primary outage is almost always worse than rebuilding one replica.
- **Drop slots you no longer need** with `SELECT pg_drop_replication_slot('standby1');`.

`wal_status` reads `reserved` (within `max_wal_size`), `extended` (retained beyond it, still safe), `unreserved` (will be removed at the next checkpoint) or `lost`.

## Logical Replication & Publications {#c7-logical-replication}

**Logical replication** sends *row-level changes* — "insert this row into `orders`", "update row with key 42 in `customers`" — rather than disk blocks. The receiving server applies them through ordinary SQL-level operations into its own tables. Because it works at the level of rows and tables, it can replicate a subset of tables, between different major versions, into a server that also accepts its own writes.

### How it works

With `wal_level = logical`, the primary records enough information in WAL to reconstruct row changes. **Logical decoding** reads WAL through a logical replication slot and turns it into a stream of changes via an **output plugin** (`pgoutput` for built-in replication; `wal2json` or others for external consumers). Changes are sent only for transactions that commit, in commit order.

The built-in feature uses two objects:

```sql
-- On the source (publisher)
CREATE PUBLICATION shop_pub FOR TABLE orders, customers;

-- On the destination (subscriber); tables must already exist with compatible columns
CREATE SUBSCRIPTION shop_sub
    CONNECTION 'host=primary dbname=shop user=replicator'
    PUBLICATION shop_pub;
```

A **publication** names which tables' changes to send (and which operations: insert, update, delete, truncate). A **subscription** connects to a publication, creates a logical slot on the publisher, copies the existing table contents once (the initial sync), then applies the ongoing stream. Since PostgreSQL 15 publications can filter rows (`FOR TABLE orders WHERE (region = 'eu')`) and choose columns.

### Replica identity

To apply an `UPDATE` or `DELETE`, the subscriber must find the row. The publisher sends the old row's **replica identity**, which by default is the primary key. A table without a primary key can publish inserts, but updates and deletes fail with an error until you set `REPLICA IDENTITY USING INDEX` (a unique, non-null index) or `REPLICA IDENTITY FULL` (send the whole old row; slow on the subscriber for large tables, although PostgreSQL 16 can use a suitable index to find the row).

### What it does not replicate

In PostgreSQL 16, logical replication does not replicate **DDL** (schema changes must be applied on both sides, subscriber first when adding columns), **sequence values** (set them on the subscriber before cutting over), or large objects. Conflicts — for example an insert that violates a unique constraint on the subscriber — stop the apply worker, which retries and logs the error until someone resolves it.

### Uses

- **Major-version upgrades with near-zero downtime**: replicate from version 13 to a new version 16 server, let it catch up, then switch the application.
- **Selective replication**: send only some tables to a reporting database.
- **Consolidation**: several databases publish into one.
- **Change-data capture (CDC)**: tools such as Debezium read a logical slot and publish changes to Kafka ([[d4-outbox-cdc]]).

PostgreSQL 16 added logical decoding from a physical standby, parallel apply of large in-progress transactions, and an `origin = none` subscription option that helps avoid loops in bidirectional setups. Bidirectional (multi-master) replication remains something to approach with great care; conflict handling is mostly up to you.

| | Physical streaming | Logical |
|---|---|---|
| Unit | WAL blocks | Row changes per table |
| Scope | Whole cluster | Chosen tables (and rows/columns, PG15+) |
| Versions | Same major version | Can differ |
| Target writable | No (read-only standby) | Yes |
| DDL, sequences | Included | Not replicated |
| Typical use | HA failover, read replicas | Upgrades, selective sync, CDC |

## Read Replicas & Replication Lag {#c7-read-replicas-lag}

A **read replica** is a standby used to serve read-only queries, taking load off the primary. **Replication lag** is how far a replica is behind the primary — measured in bytes of WAL not yet received or replayed, or in time since the last replayed commit. Because the default is asynchronous, every read replica has some lag, and the application must be designed with that in mind.

### Measuring lag

On the primary, `pg_stat_replication` has one row per connected standby:

```sql
SELECT application_name, state, sync_state,
       pg_size_pretty(pg_wal_lsn_diff(pg_current_wal_lsn(), replay_lsn)) AS replay_gap,
       write_lag, flush_lag, replay_lag
FROM pg_stat_replication;
```

`sent_lsn`, `write_lsn`, `flush_lsn` and `replay_lsn` show how far WAL has travelled through each stage; `write_lag`, `flush_lag` and `replay_lag` (PostgreSQL 10+) are time intervals measured from recent commits. On the standby itself:

```sql
SELECT pg_last_wal_receive_lsn(), pg_last_wal_replay_lsn(),
       now() - pg_last_xact_replay_timestamp() AS time_since_last_replay;
```

Be careful with the last query: on an idle primary nothing commits, so "time since last replayed transaction" grows even though the replica is fully caught up. Byte-based gaps and `replay_lag` on the primary are more reliable; many teams also write a heartbeat row every few seconds and measure its age on the replica.

### Why lag grows

- **Write bursts** — a bulk load or big migration produces WAL faster than the network or the standby's disk can take it.
- **Replay is single-threaded** in PostgreSQL 16, so a standby can fall behind a primary with many concurrent writers.
- **Replay waiting on a query conflict** up to `max_standby_streaming_delay` (see [[c7-streaming-replication]]).
- **Under-sized replica** hardware or a slow network link.

### Read-your-writes

The classic bug: a user saves their profile (written to the primary), the next page loads from a replica that has not replayed the change yet, and the user sees their old name. Ways to handle it:

- Send reads that follow a user's own write to the primary for a short time, or for that session ("sticky to primary after write").
- Remember the LSN returned after the write (`pg_current_wal_lsn()`) and only use a replica whose `pg_last_wal_replay_lsn()` has passed it.
- Use `synchronous_commit = remote_apply` with the replica as a synchronous standby, accepting the write-latency cost.
- Route only lag-tolerant queries (catalog browsing, analytics, reports) to replicas.

The general theory of these guarantees is in [[d4-replication-lag]] and [[d4-session-guarantees]]. In a Spring application, routing is usually done with two data sources and a routing data source keyed on whether the transaction is read-only.

## VACUUM & Dead Tuple Reclamation {#c7-vacuum}

**VACUUM** is the maintenance command that reclaims space occupied by **dead tuples** — old row versions that no transaction can see any more — and records that space for reuse. It also maintains the visibility map, freezes old transaction IDs, and (with `ANALYZE`) refreshes planner statistics. It exists because of how PostgreSQL implements MVCC.

### Where dead tuples come from

In PostgreSQL, an `UPDATE` does not overwrite a row; it writes a new version and marks the old one with the updating transaction's ID in `xmax`. A `DELETE` only sets `xmax`. A rolled-back insert leaves a row whose `xmin` never committed. All of these old versions stay on their pages, because some running transaction with an older snapshot might still need to see them ([[c7-mvcc]]). Once every snapshot that could see a version is gone, it is **dead**: invisible to everyone, but still occupying space and still referenced by index entries.

The point before which all versions are invisible to everyone is the **xmin horizon**: the oldest transaction ID any running transaction, prepared transaction, replication slot or `hot_standby_feedback` standby still needs. Vacuum can only remove versions deleted before the horizon. That one fact explains most vacuum problems: **a single long-running transaction stops vacuum from cleaning anything newer than it, across the whole database** ([[c7-long-transactions]]).

### What plain VACUUM does

1. Scans the table's heap pages (skipping pages the visibility map says are all-visible and need no work).
2. Collects the IDs of dead tuples, removes their index entries from every index, then marks the heap slots free.
3. Updates the **free space map** so future inserts and updates can reuse the space.
4. Sets bits in the **visibility map** for pages where every tuple is visible to all, which lets later vacuums skip them and lets index-only scans avoid heap visits ([[c7-covering-indexes]]).
5. Freezes old tuples ([[c7-freeze-wraparound]]).
6. If the last pages of the table are completely empty, truncates them off the file (this needs a brief `ACCESS EXCLUSIVE` lock and is skipped if it cannot get one).

Plain `VACUUM` takes a `SHARE UPDATE EXCLUSIVE` lock, so normal reads and writes continue. It **does not shrink the file** in general: freed space is reused by the same table, not returned to the operating system. A table that was 100 GB and had 80% of rows deleted is still roughly 100 GB on disk after `VACUUM`, but new rows will fill the holes.

### VACUUM FULL

`VACUUM FULL` rewrites the table into a new compact file and rebuilds every index, returning space to the OS. It takes an **`ACCESS EXCLUSIVE`** lock for the whole rewrite — no reads or writes — and needs free disk space for the new copy. On a large production table, that is usually an outage; use `pg_repack` instead ([[c7-reindex-cluster]]).

### Useful forms

```sql
VACUUM (VERBOSE, ANALYZE) orders;        -- clean, refresh statistics, report what it did
VACUUM (FREEZE) audit_2023;              -- freeze everything, good for a table that will not change
SELECT * FROM pg_stat_progress_vacuum;   -- progress of running vacuums
```

PostgreSQL 16 added `BUFFER_USAGE_LIMIT` to control how much shared buffer memory a vacuum may use.

### HOT updates reduce the work

A **Heap-Only Tuple (HOT) update** happens when an update changes no indexed column and the new version fits on the same page. Then no new index entries are needed, and the old version can be pruned during normal page access without waiting for vacuum. Leaving free space on pages with a lower `fillfactor` (for example 90) on heavily updated tables increases the share of HOT updates. `pg_stat_user_tables.n_tup_hot_upd` shows how many updates were HOT.

Bloat itself — how to measure and remove it — is covered in [[c7-bloat]].

## Autovacuum Tuning {#c7-autovacuum}

**Autovacuum** is a background system that runs `VACUUM` and `ANALYZE` automatically on tables that need them. A launcher process wakes up every `autovacuum_naptime` (default 1 minute) per database, checks each table's activity counters, and starts worker processes (up to `autovacuum_max_workers`, default 3) for tables that cross a threshold. It is on by default and should stay on; turning it off is the classic way to wreck a PostgreSQL database slowly.

### When a table gets vacuumed

A table is vacuumed when its dead tuples exceed:

`autovacuum_vacuum_threshold + autovacuum_vacuum_scale_factor × reltuples`

with defaults 50 and 0.2 — that is, 50 rows plus 20% of the table. Since PostgreSQL 13 there is a second trigger for insert-only tables (so they get their visibility map set and tuples frozen): inserts since the last vacuum exceed `autovacuum_vacuum_insert_threshold` (1000) plus `autovacuum_vacuum_insert_scale_factor` (0.2) × `reltuples`. A table is analysed when rows changed since the last analyze exceed `autovacuum_analyze_threshold` (50) plus `autovacuum_analyze_scale_factor` (0.1) × `reltuples`. Separately, a table is always vacuumed when its oldest unfrozen transaction ID gets too old ([[c7-freeze-wraparound]]).

The scale factor is the trap for big tables. The calculation below shows why:

```js title="autovacuum-threshold.mjs"
// When does autovacuum vacuum a table? (dead tuples needed)
const threshold = (rows, base = 50, scale = 0.2) => Math.round(base + scale * rows);

for (const rows of [1_000, 1_000_000, 500_000_000]) {
  const dflt = threshold(rows);
  const tuned = threshold(rows, 1000, 0.01);   // per-table override
  console.log(`${rows.toLocaleString('en-US').padStart(11)} rows: default ` +
    `${dflt.toLocaleString('en-US')} dead, tuned ${tuned.toLocaleString('en-US')} dead`);
}
```

```output
      1,000 rows: default 250 dead, tuned 1,010 dead
  1,000,000 rows: default 200,050 dead, tuned 11,000 dead
500,000,000 rows: default 100,000,050 dead, tuned 5,001,000 dead
```

With defaults, a 500-million-row table waits for 100 million dead tuples before it is vacuumed — by then the table and its indexes are badly bloated and the vacuum itself takes hours. The fix is to lower the scale factor **for that table**, not globally:

```sql
ALTER TABLE events SET (autovacuum_vacuum_scale_factor = 0.01,
                        autovacuum_vacuum_threshold = 1000,
                        autovacuum_analyze_scale_factor = 0.02);
```

(For tiny tables, the tuned values in the simulation would make vacuum *less* frequent — another reason to apply them per table.)

### Making each vacuum fast enough

Autovacuum throttles itself so it does not swamp I/O. It accumulates "cost" for each page it touches (`vacuum_cost_page_hit` 1, `vacuum_cost_page_miss` 2 in PostgreSQL 14+, `vacuum_cost_page_dirty` 20) and sleeps for `autovacuum_vacuum_cost_delay` (default 2 ms since PostgreSQL 12) whenever it reaches the limit (`autovacuum_vacuum_cost_limit`, default `-1`, meaning it uses `vacuum_cost_limit` = 200). The limit is **shared** among all running workers, so adding workers without raising the limit makes each one slower, not the total faster. On modern SSDs, raising the limit (to 1000–2000, say) is a common and safe change.

Each worker also needs memory to remember dead tuple IDs: `autovacuum_work_mem` (default `-1`, which falls back to `maintenance_work_mem`, default 64 MB). If the list fills, vacuum must scan every index once per fill, which on a table with many indexes multiplies the work. In PostgreSQL 16, a dead tuple costs 6 bytes in that list, so 64 MB holds about 11 million; for large tables, raising it to a gigabyte is common.

### Signs autovacuum is falling behind

```sql
SELECT relname, n_live_tup, n_dead_tup,
       last_autovacuum, last_autoanalyze, autovacuum_count
FROM pg_stat_user_tables
ORDER BY n_dead_tup DESC
LIMIT 10;
```

Large `n_dead_tup` with an old `last_autovacuum` means the table is not getting vacuumed (thresholds too high, workers all busy on huge tables). Vacuums that run but leave `n_dead_tup` high usually mean the xmin horizon is held back — look for long transactions in `pg_stat_activity`, abandoned replication slots, forgotten prepared transactions (`pg_prepared_xacts`) or `hot_standby_feedback` from a standby running long queries. Set `log_autovacuum_min_duration` (default 10 minutes in PostgreSQL 15+) lower, for example `1s`, to see each slow run in the log.

Autovacuum also skips a table if it cannot get its lock immediately on some paths, and it cancels itself if another session requests a conflicting lock — except for anti-wraparound vacuums, which do not yield. A migration that waits behind an anti-wraparound vacuum is a common surprise.

## Transaction ID Freeze & Wraparound {#c7-freeze-wraparound}

**Transaction ID wraparound** is the problem that arises because PostgreSQL transaction IDs (xids) are 32-bit numbers that are reused in a circle. **Freezing** is the vacuum operation that prevents it, by marking old tuples as visible to everyone so their xids no longer need to be compared.

### Why a 32-bit counter is a problem

Every writing transaction gets an xid, and every tuple stores the xid that created it in `xmin`. Visibility depends on comparing xids: "was the transaction that created this row before or after my snapshot?" With 32 bits there are about 4.29 billion xids. PostgreSQL compares them with modular arithmetic: for any xid, the 2^31 (about 2.1 billion) xids before it count as "the past" and the 2^31 after it as "the future". That works as long as no live tuple's `xmin` is more than about 2 billion transactions old. If one were, it would suddenly appear to be in the *future*, and the row would become invisible — committed data would vanish from queries.

```js title="xid-circle.mjs"
// PostgreSQL-style comparison of 32-bit xids: is a "older" than b?
const precedes = (a, b) => ((a - b) | 0) < 0;   // signed 32-bit difference

const rowXmin = 1000;
for (const current of [1_000_000, 2_147_484_647, 2_147_484_649]) {
  console.log(`current xid ${current}: row created in the ` +
    (precedes(rowXmin, current) ? 'past (visible)' : 'future (invisible!)'));
}
```

```output
current xid 1000000: row created in the past (visible)
current xid 2147484647: row created in the past (visible)
current xid 2147484649: row created in the future (invisible!)
```

The row created by xid 1000 flips from "past" to "future" once the counter moves just over 2^31 transactions beyond it. (The real server also handles special xids 0–2 and the epoch, which this sketch omits.)

### Freezing

Vacuum avoids this by **freezing** tuples whose `xmin` is old enough: it sets a flag bit in the tuple header meaning "committed and visible to everyone, ignore the xid". Frozen tuples are never compared again, so their xid can be safely reused. Each table records `pg_class.relfrozenxid`, the oldest unfrozen xid it can contain, and each database records `pg_database.datfrozenxid`, the minimum over its tables. The **age** of these values — how many transactions ago they were — is what you monitor.

The settings that control freezing:

| Setting | Default | Meaning |
|---|---|---|
| `vacuum_freeze_min_age` | 50 million | Tuples older than this get frozen when vacuum visits their page |
| `vacuum_freeze_table_age` | 150 million | Above this table age, vacuum scans all pages not already all-frozen (an aggressive vacuum) |
| `autovacuum_freeze_max_age` | 200 million | Above this table age, autovacuum forces an anti-wraparound vacuum even if autovacuum is otherwise off for the table |
| `vacuum_failsafe_age` | 1.6 billion | PostgreSQL 14+: vacuum drops throttling and skips index cleanup to finish freezing as fast as possible |

The visibility map has an **all-frozen** bit per page (PostgreSQL 9.6+), so aggressive vacuums skip pages already frozen. That makes freezing a large, mostly static table cheap after the first time — another reason old partitions are easy to maintain ([[c7-partitioning]]).

### When things go wrong

If freezing cannot keep up, the server escalates. In PostgreSQL 16, when fewer than 40 million xids remain before wraparound, every transaction logs a `WARNING: database "shop" must be vacuumed within N transactions`. When fewer than 3 million remain, it refuses to assign new xids: `ERROR: database is not accepting commands that assign new transaction IDs to avoid wraparound data loss`. Reads still work, but no writes do until a vacuum completes the freeze. On a large database that can mean hours of downtime.

The same mechanism exists for **multixact IDs** (used when several transactions lock one row, [[c7-row-locks]]), with `autovacuum_multixact_freeze_max_age` (default 400 million) and `relminmxid`.

### Monitoring and causes

```sql
SELECT datname, age(datfrozenxid) AS xid_age FROM pg_database ORDER BY 2 DESC;

SELECT c.oid::regclass AS table_name, age(c.relfrozenxid) AS xid_age
FROM pg_class c
WHERE c.relkind IN ('r', 'm', 't')
ORDER BY 2 DESC LIMIT 10;
```

Alert well before trouble — for example at an age of 1 billion, five times the default trigger. What usually causes a dangerous age is not a lack of vacuum but something **holding back the xmin horizon** so freezing cannot advance: a transaction left open for days, an abandoned replication slot, a forgotten prepared transaction, or a very long query on a `hot_standby_feedback` standby. Find and remove the cause first; then vacuum the oldest tables.

## REINDEX, CLUSTER & pg_repack {#c7-reindex-cluster}

**REINDEX**, **CLUSTER** and the **pg_repack** extension are tools for physically rebuilding indexes or tables — to remove bloat, repair a corrupted index, or reorder rows — when routine vacuum is not enough. They differ mostly in what they lock.

### REINDEX

`REINDEX INDEX orders_customer_idx;` builds a fresh copy of an index from the table and replaces the old one. Reasons to use it: the index has bloated (B-tree pages are reused by vacuum but rarely merged, so an index can stay large after mass deletes), the index is corrupted, or an earlier `CREATE INDEX CONCURRENTLY` failed and left an invalid index. Plain `REINDEX` blocks writes to the table (and reads that would use that index) for the duration.

Since PostgreSQL 12, `REINDEX … CONCURRENTLY` builds the new index alongside the old one while allowing reads and writes, then swaps them. It takes longer, cannot run inside a transaction block, and if it fails it can leave an invalid index named with `_ccnew` that you must drop. You can reindex a whole table (`REINDEX TABLE CONCURRENTLY orders`) or database. The alternative still seen in older runbooks is `CREATE INDEX CONCURRENTLY` a duplicate, then drop the old one ([[c7-concurrent-index-build]]).

### CLUSTER

`CLUSTER orders USING orders_created_at_idx;` rewrites the table with rows physically ordered by that index and rebuilds all indexes. Range scans on that index then touch fewer pages, and the rewrite also removes all bloat. But it takes an **`ACCESS EXCLUSIVE`** lock for the whole rewrite, needs disk space for a full copy, and the ordering is not maintained afterwards — new rows go wherever there is space. (PostgreSQL's `CLUSTER` is a one-time sort; it is unrelated to clustered indexes in other databases, and also unrelated to the word "cluster" meaning a PostgreSQL server instance.)

### pg_repack

`pg_repack` is a widely used extension (available on most managed services) that does what `VACUUM FULL` or `CLUSTER` does **without holding a long exclusive lock**. It creates a new copy of the table, installs a trigger to capture changes made during the copy, copies the data, replays the captured changes, builds indexes, and then swaps the files, taking an `ACCESS EXCLUSIVE` lock only briefly at the start and end. Requirements and costs: the table needs a primary key or a non-null unique index, the operation needs disk space for a full copy plus indexes, and it adds write load (trigger plus copy) while it runs. It can also rebuild only indexes.

| Tool | Removes table bloat | Removes index bloat | Lock during work | Notes |
|---|---|---|---|---|
| `VACUUM` | Makes space reusable | Removes dead entries | Allows reads and writes | Does not shrink files |
| `VACUUM FULL` | Yes, shrinks file | Yes | `ACCESS EXCLUSIVE` | Outage on big tables |
| `CLUSTER` | Yes, and orders rows | Yes | `ACCESS EXCLUSIVE` | Order not maintained |
| `REINDEX CONCURRENTLY` | No | Yes | Allows reads and writes | PG12+ |
| `pg_repack` | Yes | Yes | Brief exclusive at start and end | Extension, needs PK or unique not-null index |

## System Catalogs & Statistics Views {#c7-system-catalogs-stats}

**System catalogs** are tables in which PostgreSQL stores its own metadata — every table, column, index, function and role. **Statistics views** are views over counters the server keeps while it runs — how often tables are scanned, how many dead tuples they have, what every session is doing. Together they let you answer almost any question about a running server with SQL.

### Catalogs: what exists

Catalogs live in the `pg_catalog` schema. The ones you will use most:

| Catalog | Describes |
|---|---|
| `pg_class` | Every relation: tables, indexes, sequences, views (`relkind`), with `reltuples`, `relpages`, `relfrozenxid` |
| `pg_attribute` | Columns of each relation |
| `pg_index` | Index details: which table, which columns, unique, valid |
| `pg_namespace` | Schemas |
| `pg_constraint` | Constraints |
| `pg_database`, `pg_roles` | Databases and roles |
| `pg_settings` | Every configuration parameter, its value and where it came from |

The `information_schema` offers a SQL-standard, more portable view of the same metadata, but it omits PostgreSQL-specific details and is often slower. Casting to `regclass` turns OIDs into names: `SELECT 'orders'::regclass::oid;` and `SELECT 16384::regclass;`. psql's `\d`, `\di` and `\dt+` commands are queries over these catalogs (`psql -E` shows the SQL they run).

### Statistics views: what is happening

The cumulative statistics system (kept in shared memory since PostgreSQL 15) feeds views such as:

| View | Use it to see |
|---|---|
| `pg_stat_activity` | Each session: state, current query, `wait_event`, `xact_start`, `backend_xmin` |
| `pg_stat_user_tables` | Per table: sequential vs index scans, inserted/updated/deleted rows, `n_dead_tup`, last (auto)vacuum and analyze |
| `pg_stat_user_indexes` | Per index: `idx_scan` — an index with 0 scans over weeks is a candidate to drop |
| `pg_statio_user_tables` | Per table: blocks read from disk vs found in shared buffers |
| `pg_locks` | Locks held and awaited ([[c7-lock-monitoring]]) |
| `pg_stat_replication`, `pg_replication_slots` | Replication state and slots |
| `pg_stat_io` | PostgreSQL 16+: I/O by backend type and context |
| `pg_stat_progress_*` | Progress of vacuum, create index, cluster, base backup, copy, analyze |

Do not confuse these with `pg_stats` (and its underlying catalog `pg_statistic`), which holds the **planner statistics** — histograms, most common values, null fractions — that `ANALYZE` collects ([[c7-statistics-analyze]]). Activity statistics describe what the server has done; planner statistics describe what the data looks like.

### A few questions answered

```sql
-- Who is running, for how long, and waiting on what?
SELECT pid, usename, state, wait_event_type, wait_event,
       now() - xact_start AS xact_age, left(query, 60) AS query
FROM pg_stat_activity
WHERE state <> 'idle'
ORDER BY xact_start;

-- Which sessions hold back the xmin horizon (and so block vacuum)?
SELECT pid, state, age(backend_xmin) AS xmin_age, now() - xact_start AS xact_age
FROM pg_stat_activity
WHERE backend_xmin IS NOT NULL
ORDER BY age(backend_xmin) DESC;

-- Biggest tables, including indexes and TOAST
SELECT relname, pg_size_pretty(pg_total_relation_size(relid)) AS total
FROM pg_stat_user_tables
ORDER BY pg_total_relation_size(relid) DESC LIMIT 10;

-- Unused indexes (check replicas too before dropping: counters are per server)
SELECT indexrelid::regclass AS index, idx_scan
FROM pg_stat_user_indexes
WHERE idx_scan = 0;
```

Counters are cumulative since the last reset (`pg_stat_reset()`) or crash, and are **per server** — a replica keeps its own, so an index unused on the primary may be busy on a replica. To see rates, sample the counters twice and subtract.

## Monitoring, Capacity & Slow-Query Workflow {#c7-monitoring-capacity}

**Monitoring** a PostgreSQL server means continuously collecting a small set of health signals and alerting on the ones that predict outages. **Capacity planning** means watching those signals' trends so you add resources before you run out. A **slow-query workflow** is the repeatable process for finding which queries cost the most and fixing them.

### Signals worth alerting on

| Signal | Source | Why it matters |
|---|---|---|
| Disk free, `pg_wal` size | OS, `pg_ls_waldir()` | A full disk stops writes |
| Inactive slots, retained WAL | `pg_replication_slots` | Leads to a full disk ([[c7-replication-slots]]) |
| Replication lag | `pg_stat_replication` | Stale reads; data at risk on failover |
| Connections vs `max_connections` | `pg_stat_activity` | New connections refused ([[c7-max-connections]]) |
| Longest open transaction | `pg_stat_activity.xact_start` | Blocks vacuum, causes bloat |
| Oldest xid age | `age(datfrozenxid)` | Wraparound risk |
| Lock waits, deadlocks | `pg_locks`, `pg_stat_database.deadlocks` | Stalled requests |
| Checkpoint frequency | server log, `pg_stat_bgwriter` | Too-small `max_wal_size` |
| Cache hit ratio | `pg_stat_database` (`blks_hit`, `blks_read`) | A falling ratio means the working set outgrew memory |

Managed services expose many of these as metrics; on self-hosted servers, exporters such as `postgres_exporter` feed them into Prometheus and Grafana.

### Capacity

Track trends weekly: database and largest-table sizes, WAL generated per day (`pg_current_wal_lsn()` sampled over time), transactions per second, connection counts, and CPU and I/O utilisation. Size disks for growth plus headroom for `pg_repack` or index rebuilds (a full copy of the biggest table) and for WAL during replica outages. When one server's limits approach, the usual order of moves is: fix expensive queries, add a connection pooler ([[c7-connection-pooling]]), move reads to replicas, partition large tables ([[c7-partitioning]]), scale up the hardware, and only then consider sharding.

### The slow-query workflow

1. **Find what costs the most in total.** Enable `pg_stat_statements` (add it to `shared_preload_libraries`, restart, `CREATE EXTENSION pg_stat_statements`). It groups queries by shape, with constants replaced by `$1`, and records calls, total and mean time, rows and buffer usage ([[c7-pg-stat-statements]]).

   ```sql
   SELECT calls, round(total_exec_time) AS total_ms, round(mean_exec_time, 1) AS mean_ms,
          rows, left(query, 70) AS query
   FROM pg_stat_statements
   ORDER BY total_exec_time DESC
   LIMIT 10;
   ```

   Sorting by **total** time, not mean, finds the queries that burn the most server time — often a fast query called millions of times, not the slowest one.

2. **Catch individual slow executions.** Set `log_min_duration_statement` (for example `500ms`) to log every statement slower than that, and the `auto_explain` module (`auto_explain.log_min_duration`) to log their plans automatically.
3. **Explain with real numbers.** Run `EXPLAIN (ANALYZE, BUFFERS)` on a representative query with realistic parameters ([[c7-explain-buffers]]). Compare estimated and actual rows; large mismatches point to stale or missing statistics.
4. **Fix the cause**: add or adjust an index, rewrite the query to be sargable, refresh statistics or add extended statistics, reduce rows fetched, or fix an N+1 pattern in the application ([[c7-query-optimization]]).
5. **Verify** with `pg_stat_statements` after deploy (`pg_stat_statements_reset()` before, compare after) and keep the change only if total time dropped.

## How it works internally

Several background processes do the work described in this lesson. The **WAL writer** flushes WAL buffers periodically; the **checkpointer** performs checkpoints; the **background writer** trickles dirty pages to disk between checkpoints; the **archiver** copies finished segments when archiving is on. For replication, **walsender** processes run on the primary, and the **walreceiver** and **startup** processes on each standby. For maintenance, the **autovacuum launcher** schedules **autovacuum workers**. All of them appear in `pg_stat_activity` with a `backend_type` column, which is a quick way to see what a server is doing.

```mermaid title="One committed UPDATE, from WAL to standby to vacuum"
sequenceDiagram
  participant C as Client
  participant P as Primary backend
  participant W as WAL on disk
  participant S as Standby
  participant V as Autovacuum
  C->>P: UPDATE ... COMMIT
  P->>W: append records, flush
  W-->>S: walsender streams WAL
  S-->>P: flush position (sync waits here)
  P->>C: COMMIT ok
  Note over P: old row version now has xmax set
  V->>P: later: horizon passed, remove dead version, freeze old tuples
```

## In real systems

A typical production setup has one primary and two physical standbys in different availability zones, one listed in `synchronous_standby_names` with `ANY 1` so losing a single standby does not stall commits. Patroni or a managed service handles failover; applications connect through a pooler or DNS name that follows the primary. A separate asynchronous replica, sometimes with `hot_standby_feedback` off and a long `max_standby_streaming_delay`, serves analytics. Logical replication appears for version upgrades and for CDC into Kafka via Debezium, each with a slot that is monitored and capped with `max_slot_wal_keep_size`.

On the maintenance side, autovacuum is left on, with the cost limit raised for SSDs, `autovacuum_work_mem` raised, and per-table scale factors on the few biggest hot tables. Dashboards show lag, slot retention, dead tuples, xid age and the top statements from `pg_stat_statements`, and a runbook covers killing idle-in-transaction sessions (`idle_in_transaction_session_timeout` is often set to a few minutes) and using `pg_repack` on bloated tables.

## Trade-offs and alternatives

| Choice | Gain | Cost |
|---|---|---|
| Async replication | Lowest write latency | Possible data loss of recent commits on failover |
| Sync replication | No loss of committed data on single failure | Round trip per commit; commits stall if no sync standby |
| Read replicas | Read scale-out | Stale reads; conflicts or primary bloat with `hot_standby_feedback` |
| Logical replication | Selective, cross-version, writable target | No DDL or sequences; slot management; replica identity needed |
| Aggressive autovacuum | Less bloat, smaller indexes | More background I/O |
| `max_slot_wal_keep_size` | Primary protected from full disk | Lagging consumer may need rebuild |

Alternatives at the architecture level include managed storage-level replication (Amazon Aurora replicates storage, so its replicas do not replay WAL the same way), caching layers in front of the primary for read scaling, and sharding with Citus when one primary cannot take the write load.

## Common mistakes

> [!MISTAKE] Leaving a replication slot behind
> Decommissioning a standby or CDC connector without dropping its slot makes the primary keep WAL forever, until the disk fills and writes stop. Drop unused slots, alert on inactive ones, and set `max_slot_wal_keep_size`.

**Reading from a replica right after writing.** The user sees stale data. Route post-write reads to the primary or wait for the replica to pass the write's LSN.

**One synchronous standby and no fallback.** When it goes down, every commit hangs. List at least two candidates or let the HA tool manage the setting.

**Turning autovacuum off "for performance".** Bloat grows and, eventually, anti-wraparound vacuums run anyway at the worst moment. Tune it instead.

**Expecting `VACUUM` to shrink the file.** It makes space reusable; use `pg_repack` (not `VACUUM FULL` on a busy table) to return space.

**Long-running transactions.** An application that opens a transaction and waits on a network call holds back the xmin horizon for the whole database. Keep transactions short and set `idle_in_transaction_session_timeout`.

**Global scale-factor changes.** Lowering `autovacuum_vacuum_scale_factor` globally makes vacuum churn small tables; set it per large table.

> [!WARNING] Wraparound shutdown
> Treat a rising `age(datfrozenxid)` as an incident before the server's own warnings start. By the time writes are refused, recovery requires a full freeze of the oldest tables while the application is down.

## Interview perspective

**"How does PostgreSQL replication work?"** The primary writes every change to the WAL; walsender streams it to standbys whose startup process replays it, making block-identical read-only copies. Mention async by default, sync options, and that failover needs external tooling.

**"Sync versus async?"** Frame it in RPO and latency: async can lose the last moments of commits on failover; sync waits for a standby flush per commit and stalls if no sync standby is up. Mention per-transaction `synchronous_commit` and `ANY n` quorum.

**"A user updates their profile and sees the old name."** Read-after-write on an async replica; solutions are routing post-write reads to the primary, LSN-aware routing, or `remote_apply`.

**"Why does PostgreSQL need VACUUM?"** MVCC keeps old row versions; vacuum removes those no snapshot can see and freezes old xids to prevent wraparound. Strong answers mention the xmin horizon and what holds it back.

**"Disk on the primary is filling with WAL — what do you check?"** Inactive replication slots first, then failing `archive_command`, then `wal_keep_size` and checkpoint settings.

**Follow-ups:** physical versus logical replication; why autovacuum's default scale factor fails for huge tables; `VACUUM FULL` versus `pg_repack`; how to find the most expensive queries (`pg_stat_statements` by total time).

```quiz
Q: A primary's disk is filling up with WAL even though no standby is lagging. What is the most likely cause to check first?
- [ ] `full_page_writes` is on
- [x] An inactive replication slot whose consumer no longer exists
- [ ] `synchronous_commit` is set to `off`
- [ ] Autovacuum is running too often
> A slot keeps all WAL from its `restart_lsn` until the consumer reads it, so an abandoned slot retains WAL indefinitely. Full-page writes increase WAL volume but it is still recycled after checkpoints; `synchronous_commit` and autovacuum do not stop recycling.
```

```quiz
Q: With `synchronous_standby_names = 'FIRST 1 (s1)'` and `synchronous_commit = on`, standby `s1` crashes. What happens to new commits on the primary?
- [ ] They switch to asynchronous automatically
- [ ] They fail with an error
- [x] They wait at COMMIT until a synchronous standby is available again
- [ ] They succeed but are rolled back later
> PostgreSQL never silently downgrades durability: the commit is written locally but the client is not told it succeeded until a synchronous standby confirms. Listing more candidates (`FIRST 1 (s1, s2)` or `ANY 1 (...)`) or letting an HA tool edit the setting avoids the stall.
```

```quiz
Q: A 400-million-row table is updated heavily, but autovacuum rarely runs on it and it keeps bloating. What is the best first fix?
- [ ] Disable autovacuum and run VACUUM FULL nightly
- [x] Lower `autovacuum_vacuum_scale_factor` for that table, e.g. to 0.01
- [ ] Lower `autovacuum_vacuum_scale_factor` globally to 0
- [ ] Increase `autovacuum_naptime`
> With the default 0.2 scale factor the table needs about 80 million dead tuples before autovacuum starts. A per-table override triggers it at a few million. `VACUUM FULL` locks the table, a global change churns small tables, and a longer naptime makes things worse.
```

```quiz
Q: Why can a single transaction left open for days eventually threaten the whole database?
- [ ] It holds an ACCESS EXCLUSIVE lock on every table
- [x] It holds back the xmin horizon, so vacuum cannot remove dead tuples or advance freezing anywhere in the database
- [ ] It fills shared buffers
- [ ] It prevents WAL from being written
> Vacuum may only remove versions and freeze xids older than the oldest snapshot still in use. An old transaction pins that horizon for every table, so bloat grows everywhere and `age(datfrozenxid)` keeps rising toward wraparound. It need not hold any strong lock to do this.
```

## Practice

1. Draw the path of one committed `INSERT` from the client to a replayed row on a hot standby, naming each process and the LSN fields of `pg_stat_replication` it advances.
2. A payments service needs zero loss of committed payments on a single-server failure, while an analytics event writer in the same database cares only about throughput. Write the configuration (server and per-transaction) that serves both.
3. Using the autovacuum formula, compute when a 50-million-row table is vacuumed with defaults and with a scale factor of 0.02 and threshold 5000. Write the `ALTER TABLE` you would use.
4. Write a monitoring query set that alerts on: inactive slots retaining more than 10 GB, any transaction open longer than 15 minutes, and any database with xid age over 1 billion.
5. Plan a version 13 to version 16 upgrade using logical replication. List the steps, what does not replicate, and how you cut over.
6. Given `pg_stat_statements` output where the slowest query (mean 4 s, 10 calls a day) and a fast query (mean 3 ms, 20 million calls a day) both appear, decide which to optimise first and show the arithmetic.

## Quick revision {#quick-revision}

- WAL: change logged and flushed before data pages; commit = WAL flush. 16 MB segments, LSNs, checkpoints (`checkpoint_timeout` 5 min, `max_wal_size` 1 GB), full-page writes after each checkpoint.
- `wal_level`: `minimal` / `replica` (default) / `logical`.
- Streaming: walsender → walreceiver → startup replays. `pg_basebackup -R` writes `standby.signal` + `primary_conninfo` (PG12+). Hot standby is read-only.
- Standby conflicts: `max_standby_streaming_delay` (30 s) then cancel; `hot_standby_feedback` avoids cancels but bloats primary.
- Promotion: `pg_promote()`; failover tooling (Patroni, managed) is external; fence the old primary.
- Sync: `synchronous_standby_names` with `FIRST n` / `ANY n`; `synchronous_commit` off < local < remote_write < on < remote_apply; no sync standby → commits hang.
- Slots keep WAL from `restart_lsn`; abandoned slot fills disk; cap with `max_slot_wal_keep_size` (PG13+), watch `wal_status`.
- Logical: publication + subscription, `wal_level = logical`, replica identity (PK) for UPDATE/DELETE; no DDL or sequences; row filters PG15+.
- Lag: `pg_stat_replication` LSNs and `replay_lag`; `pg_last_xact_replay_timestamp()` misleads when idle; handle read-your-writes.
- VACUUM: removes dead tuples behind the xmin horizon, updates FSM and visibility map, freezes; does not shrink files. `VACUUM FULL` = `ACCESS EXCLUSIVE` rewrite.
- Autovacuum triggers at 50 + 0.2 × rows dead (insert trigger PG13+, analyze 50 + 0.1); shared cost limit 200, delay 2 ms; tune per big table.
- Wraparound: 32-bit xids, ~2^31 horizon; freeze at `autovacuum_freeze_max_age` 200 M; warnings at 40 M left, writes refused at 3 M left; failsafe 1.6 B (PG14+).
- REINDEX CONCURRENTLY (PG12+); CLUSTER locks and orders once; pg_repack rebuilds online with brief locks.
- Catalogs (`pg_class`, `pg_index`, `pg_settings`) vs activity stats (`pg_stat_activity`, `pg_stat_user_tables`) vs planner stats (`pg_stats`).
- Slow queries: `pg_stat_statements` by total time → `EXPLAIN (ANALYZE, BUFFERS)` → fix → verify.

## Key takeaways {#key-takeaways}

- The WAL is the foundation: it makes commits durable, enables crash recovery, and is what replication ships.
- Physical replication makes read-only, block-identical standbys; logical replication sends row changes for chosen tables and can cross versions.
- Synchronous commit trades per-commit latency (and the risk of stalls) for not losing committed data; asynchronous replicas always lag, so design for stale reads.
- Replication slots protect consumers but can fill the primary's disk; monitor them and cap retention.
- VACUUM exists because MVCC keeps old row versions; anything that holds back the xmin horizon — long transactions, slots, prepared transactions, standby feedback — stops cleanup and freezing everywhere.
- Tune autovacuum per large table, watch xid age long before PostgreSQL warns, and use the statistics views and `pg_stat_statements` as a routine, not only in emergencies.
