---
summary: Redis keeps data in memory, so a restart loses everything unless persistence is on. You will learn how RDB snapshots and the AOF log work, what each one costs and how much data each can lose, how to combine them, and how to back up and restore Redis safely.
difficulty: intermediate
minutes: 55
objectives:
  - Explain how BGSAVE uses fork and copy-on-write to write an RDB snapshot, and what it costs in memory
  - Compare the three appendfsync policies by data-loss window and write latency
  - Describe how AOF rewriting and the multi-part AOF of Redis 7 keep the log bounded
  - Choose a persistence configuration from a stated recovery point objective and workload
  - Design a backup and restore procedure, and explain why replication is not a backup
---

## Introduction

Redis stores its whole dataset in RAM. That is why reads and writes take microseconds, and it is also why a power cut, a crash or a simple restart would wipe every key, unless Redis also writes the data somewhere that survives. That somewhere is **persistence**: files on disk from which Redis rebuilds its memory when it starts.

Whether you need it depends on what Redis holds. A pure cache in front of a database can start empty; the cost of losing it is a burst of misses (see [[c10-cache-aside]]). But session stores, rate-limit counters, job queues, leaderboards and feature flags often live *only* in Redis, and losing them logs users out, resets limits or drops work.

Redis has two persistence mechanisms:

- **RDB** (Redis Database file) writes a compact, point-in-time **snapshot** of the whole dataset every so often.
- **AOF** (Append-Only File) appends every write command to a log as it happens, and replays the log on startup.

They can be used separately or together. This lesson explains how each works, what it costs, how much data each can lose, and how to back up and restore Redis.

## Before you start

- **Redis basics** — keys, data types and the single-threaded server. See [[c10-redis-foundations]] and [[c10-single-threaded-event-loop]].
- **Memory limits and eviction** — persistence interacts with `maxmemory`. See [[c10-memory-eviction]].
- **Processes and files** — knowing that a process can create a child with `fork()` and that writes to a file sit in the operating system's page cache until flushed to disk. This lesson explains both where they matter.

## The intuition

Think of a shop's stock records. One way to protect them is to **photograph the whole stockroom** every hour. Recovery is quick (look at the latest photo), the photo is small, but anything that happened since the last photo is lost. That is RDB.

The other way is to **write every sale and delivery in a ledger** as it happens. Nothing is lost except perhaps the line being written, but recovery means replaying the whole ledger, and the ledger grows forever unless you occasionally replace the old pages with a summary. That is AOF, and the summary step is AOF rewriting.

Most shops do both: a photo as a base plus the ledger since the photo. Redis's recommended configuration does the same.

## Key terms

The **recovery point objective (RPO)** is how much recent data you can afford to lose, expressed as time: "at most one second of writes". The **recovery time objective (RTO)** is how long recovery may take. Every persistence choice below is a trade between RPO, RTO and the cost on normal operation.

**fsync** is the system call that forces data the operating system is holding in memory onto the physical disk. A `write()` alone only reaches the operating system's buffer; if the machine loses power before the buffer is flushed, the data is gone. Redis's durability settings are mostly about how often to call fsync.

## RDB Snapshots {#c10-rdb}

An **RDB snapshot** is a single binary file (by default `dump.rdb` in the directory set by `dir`) containing every key and value at one moment. On startup, if AOF is off, Redis loads this file and is back to the state at the moment of the snapshot.

### Creating a snapshot

There are two commands. `SAVE` writes the snapshot on the main thread and blocks every client until it finishes, which on a large dataset can take many seconds; it is only for maintenance. `BGSAVE` does it in the background, and it is what the automatic rules use.

Automatic snapshots are controlled by `save` rules of the form "after *N* seconds, if at least *M* keys changed":

```text title="redis.conf (Redis 7 defaults)"
save 3600 1 300 100 60 10000
dir /var/lib/redis
dbfilename dump.rdb
```

This means: snapshot after an hour if at least 1 key changed, after 5 minutes if at least 100 changed, after 60 seconds if at least 10,000 changed. `save ""` turns automatic snapshots off.

### How BGSAVE works: fork and copy-on-write

`BGSAVE` calls `fork()`, which creates a child process that starts as an exact copy of the parent's memory. The child writes that memory to a temporary file, then **renames** it over `dump.rdb`. Because rename is atomic, the file on disk is always a complete snapshot, never a half-written one, which is what makes copying it safe at any time.

Copying gigabytes of memory would be slow, so the operating system does not copy at fork time. Parent and child share the same physical memory pages, marked read-only. When the parent (still serving clients) writes to a page, the kernel copies just that page first. This is **copy-on-write (COW)**. The child therefore sees a frozen view of the data at the instant of the fork, while the parent keeps running.

The cost depends on how much the dataset changes while the snapshot is being written:

- If few pages change, the extra memory is small.
- If the workload rewrites most of memory during the save, memory use can approach **double** the dataset. A server with 10 GB of data on a 16 GB machine can run out of memory, and Linux may refuse the fork or kill the process. Leave headroom and set `vm.overcommit_memory = 1`, as the Redis documentation recommends.
- `fork()` itself has to copy the page tables, which takes time proportional to memory size and blocks the main thread briefly, typically some milliseconds per gigabyte depending on hardware. `INFO stats` reports it as `latest_fork_usec`. Transparent huge pages make COW much more expensive and should be disabled.

### When a snapshot fails

If `BGSAVE` fails (disk full, permission error), Redis by default **stops accepting writes** (`stop-writes-on-bgsave-error yes`), so you notice that persistence is broken instead of silently losing data. Monitor `rdb_last_bgsave_status` and `rdb_changes_since_last_save` in `INFO persistence`, and `LASTSAVE` for the time of the last successful save.

### What RDB is good and bad at

RDB files are compact (optionally compressed with LZF, with a checksum) and load fast, because Redis reads values directly instead of replaying commands. They are ideal for backups and for seeding replicas. Their weakness is the RPO: everything written after the last completed snapshot is lost on a crash, which with the default rules can be minutes of writes.

## AOF Append-Only File {#c10-aof}

The **append-only file** is a log of every command that changed the dataset, written in the same protocol clients use (see [[c10-resp-protocol]]). On startup Redis replays the log and ends up in the state just before it stopped. Turn it on with `appendonly yes`.

### appendfsync: how often to flush

Every write command is appended to an in-memory buffer and written to the file before the event loop goes back to waiting for clients. The question is how often the file is fsynced to disk. `appendfsync` chooses:

| Policy | What happens | Data at risk on power loss | Write cost |
|---|---|---|---|
| `always` | fsync after each batch of writes, before replying | Essentially none | Highest; each write waits for the disk |
| `everysec` (default) | A background thread fsyncs once per second | About 1 second (up to 2 if the disk stalls) | Low |
| `no` | Never fsync; the OS flushes when it chooses (often ~30 s on Linux) | Tens of seconds | Lowest |

A detail matters here: if only the Redis *process* crashes and the machine stays up, data already written to the operating system's buffer is not lost even with `no`. The fsync policy protects against the *machine* failing (power loss, kernel panic).

`everysec` is the usual choice. `always` turns every write into a disk round trip; on a fast SSD it can be acceptable, but it reduces throughput a great deal.

### The log keeps growing: AOF rewrite

The log records every change, so a counter incremented a million times produces a million lines even though its final state is one number. **AOF rewrite** replaces the log with the shortest sequence of commands that recreates the current data. Like `BGSAVE`, it forks a child that writes from its frozen memory view.

Rewrites run automatically when the file has grown by `auto-aof-rewrite-percentage` (default 100, i.e. doubled) since the last rewrite and is at least `auto-aof-rewrite-min-size` (default 64 MB), or manually with `BGREWRITEAOF`.

With `aof-use-rdb-preamble yes` (the default in current versions), the rewritten base is written in RDB format, followed by commands appended since. This is the **hybrid** format: fast loading from the RDB part, fine-grained durability from the command tail.

### Multi-part AOF in Redis 7

Since Redis 7.0, the AOF is a directory (`appenddirname`, default `appendonlydir`) containing:

- a **base** file (RDB or AOF format) from the last rewrite,
- one or more **incremental** files with commands appended since,
- a **manifest** listing which files make up the current log.

During a rewrite, Redis opens a new incremental file for new writes while the child produces the new base; when the child finishes, the manifest is updated atomically to point at the new base and incremental file, and the old files are deleted. Before 7.0 there was a single file and the parent had to buffer writes during a rewrite and copy them over at the end, which cost memory and a pause.

### Truncated and corrupt logs

If the machine dies mid-write, the last command in the log may be incomplete. With `aof-load-truncated yes` (default), Redis discards the incomplete tail on startup, logs a warning and starts. Corruption in the middle of the file stops startup; `redis-check-aof --fix` can truncate the file at the first bad command, losing everything after it, so take a copy before running it.

### Order of loading

If AOF is enabled, Redis loads the AOF on startup and **ignores** `dump.rdb`, because the AOF is assumed to be more complete. This has a dangerous consequence, covered under common mistakes: enabling AOF in the config file of a server that only had RDB, then restarting, starts Redis with an empty AOF and an empty dataset.

## RDB vs AOF Trade-offs {#c10-rdb-vs-aof}

**RDB versus AOF** is a choice between how much data you can lose and how much you pay for it in normal operation, disk and restart time. It is easiest to see with numbers.

The program below models a server that accepts 100 writes per second and crashes at 187.995 seconds. RDB snapshots every 60 seconds; AOF is fsynced on each whole second.

```java title="LossDemo.java"
public class LossDemo {
    public static void main(String[] args) {
        // One write every 10 ms for 200 s; the process dies at t = 187.995 s.
        int writesPerSec = 100;
        double crashAt = 187.995;
        long total = (long) Math.floor(crashAt * writesPerSec) + 1;

        // RDB: snapshot every 60 s; the last completed one started at t = 180 s.
        double lastSnapshot = 180.0;
        long rdbSaved = (long) Math.floor(lastSnapshot * writesPerSec);

        // AOF everysec: data fsynced up to the last whole-second boundary, t = 187 s.
        double lastFsync = Math.floor(crashAt);
        long aofSaved = (long) Math.floor(lastFsync * writesPerSec);

        System.out.println("writes accepted : " + total);
        System.out.println("RDB only lost   : " + (total - rdbSaved));
        System.out.println("AOF everysec lost: " + (total - aofSaved));
        System.out.println("AOF always lost : 0");
    }
}
```

```output
writes accepted : 18800
RDB only lost   : 800
AOF everysec lost: 100
AOF always lost : 0
```

The model is deliberately simple: in reality the snapshot reflects the data at the moment of the fork, and the `everysec` thread can fall up to about two seconds behind under disk pressure. The shape is what matters. RDB loses everything since the last snapshot (here 8 seconds of writes, but up to the full interval), AOF `everysec` loses about a second, AOF `always` loses nothing that was acknowledged.

| | RDB | AOF |
|---|---|---|
| Data loss on crash | Since last snapshot (minutes) | ~1 s with `everysec`; none with `always` |
| Restart time | Fast: load binary data | Slower: replay commands (much faster with RDB preamble) |
| File size | Compact | Larger; grows until rewrite |
| Runtime cost | Periodic fork | Every write appended; periodic fork for rewrite |
| Backups | One self-contained file | Directory of files plus manifest (Redis 7) |
| Human-readable | No | Yes (command tail), so a mistaken `FLUSHALL` can be removed from the log before restart, if the log has not been rewritten |

### Choosing a configuration

- **Pure cache, database is the source of truth**: no persistence (`save ""`, `appendonly no`). Restarts start cold, which is fine if the database can absorb the misses.
- **Can lose a few minutes** (analytics counters, rebuildable leaderboards): RDB only.
- **Should lose at most about a second** (sessions, rate limits, queues): AOF `everysec` with RDB preamble, plus periodic RDB snapshots for backups. This is the configuration the Redis documentation recommends when you care about your data.
- **Must not lose acknowledged writes**: AOF `always` reduces the window, but a single server can still lose its disk, and replication is asynchronous ([[c10-replica-lag]]). Data that must never be lost belongs in a database built for it.

Persistence can also be placed differently in a replicated setup: some teams turn it off on the primary to avoid fork latency and enable it on a replica. That is only safe if the primary cannot restart automatically with an empty dataset, because replicas would then copy the empty dataset and erase themselves.

## Backup & Restore {#c10-backup}

A **backup** is a copy of the data kept somewhere separate from the running server, so you can recover from things persistence cannot handle: a lost disk or machine, a deleted data centre, a bad deploy that corrupts keys, or an accidental `FLUSHALL`. Persistence protects against restarts; backups protect against losing or damaging the persisted files themselves.

### Replication is not a backup

Replicas copy every write, including mistakes. A `FLUSHALL` on the primary empties every replica within milliseconds. Replication gives availability; backups give the ability to go back in time. You need both.

### Taking a backup

**RDB files are the natural backup format.** Because Redis writes a new snapshot to a temporary file and renames it, `dump.rdb` is always complete, and you can copy it while Redis runs. A typical job:

1. Run `BGSAVE` (or rely on the schedule) and wait until `LASTSAVE` changes or `rdb_bgsave_in_progress` returns to 0.
2. Copy `dump.rdb` with a timestamp in the name, e.g. `dump-2026-11-30T02.rdb`.
3. Upload it to storage in another location (object storage in another region) and encrypt it; RDB files contain every value, including session tokens.
4. Keep a rotation, for example hourly copies for 48 hours and daily copies for a month.

**AOF backups in Redis 7** need the whole `appendonlydir` directory, and a rewrite during the copy could delete files you are copying. The documented approach is to pause automatic rewrites (`CONFIG SET auto-aof-rewrite-percentage 0`), check `aof_rewrite_in_progress` is 0, copy the directory, then restore the setting.

Managed services (Amazon ElastiCache, Azure Cache for Redis, Redis Cloud) offer scheduled snapshots and export to object storage; the principles are the same.

### Restoring

1. Stop Redis (or start a fresh instance).
2. Put the backup file in `dir` with the name `dbfilename` expects.
3. Make sure `appendonly` matches the files you restore. If you restore only an RDB file into a server with `appendonly yes`, Redis will load the (empty or old) AOF instead. Start with `appendonly no`, let it load the RDB, then run `CONFIG SET appendonly yes`, which writes a fresh AOF from memory, and update the config file.
4. Start Redis and verify: `DBSIZE`, spot-check some keys, check `INFO persistence`.

### Test the restore

A backup you have never restored is a hope, not a backup. Schedule a job that restores the latest file into a scratch instance and checks the key count and a few known keys. Measure how long it takes: that is your real RTO.

### Monitoring persistence and backups

Useful signals in `INFO persistence` and `INFO stats`: `rdb_last_bgsave_status`, `aof_last_write_status`, `aof_last_bgrewrite_status`, `rdb_changes_since_last_save`, `latest_fork_usec` and AOF size growth. Alert on failed saves, on backups older than expected, and on disk space, since a rewrite needs room for the new file alongside the old one.

## How it works internally

```mermaid title="Persistence paths for a write"
flowchart LR
  W["Client write"] --> M["Apply in memory"]
  M --> B["AOF buffer"]
  B --> F["write() to AOF file"]
  F --> S{"appendfsync"}
  S -->|always| D1["fsync before reply"]
  S -->|everysec| D2["fsync by background thread"]
  S -->|no| D3["OS flushes later"]
  M -.-> R["BGSAVE: fork child"]
  R --> T["temp RDB file"]
  T --> N["rename to dump.rdb"]
```

On each event-loop iteration, Redis applies write commands to memory, appends them to the AOF buffer, and before returning to `epoll` writes the buffer to the file. With `always` it also fsyncs before sending replies, so an acknowledged write is on disk. With `everysec` a background I/O thread fsyncs; if a previous fsync is still running for more than two seconds, the main thread waits, which is where AOF latency spikes come from on slow disks.

Snapshots and rewrites both use a forked child, so the main thread's only direct cost is the fork itself plus COW page copies. Disk I/O from the child can still compete with AOF fsyncs; `no-appendfsync-on-rewrite yes` skips fsyncs while a child is saving, trading durability for latency during that window.

## Common mistakes

**Assuming Redis is persistent by default for your needs.** Default builds snapshot occasionally but leave AOF off, so minutes of writes can be lost. Decide RPO explicitly.

**Turning on AOF by editing the config and restarting.** Redis loads the new, empty AOF and ignores `dump.rdb`, starting with no data. Use `CONFIG SET appendonly yes` on the running server, wait for the rewrite to finish, then update the config file.

**No memory headroom for fork.** A write-heavy server near its memory limit can fail `BGSAVE` or be killed during it. Keep headroom and set `vm.overcommit_memory = 1`.

**Treating replicas as backups.** Mistakes replicate. Keep point-in-time copies off the machine.

**Never testing restores.** Restores fail for mundane reasons: wrong file name, mismatched `appendonly`, version incompatibility (a newer Redis can read older RDB files, but not the reverse).

**Running a master without persistence with auto-restart.** It restarts empty and replicas synchronise to the empty dataset.

## Interview perspective

**"Does Redis lose data on restart?"** Describe both mechanisms, their loss windows, and the default `everysec`.

**"RDB or AOF?"** Answer from requirements: pure cache needs neither; tolerable minutes of loss suggests RDB; about a second suggests AOF `everysec` with RDB preamble plus RDB backups.

**"What happens during BGSAVE on a 20 GB instance?"** Fork with page-table copy pause, COW memory growth proportional to write rate, risk of out-of-memory, monitored by `latest_fork_usec`.

**Follow-up: "Can Redis be your primary database?"** Possible for some data with AOF, replication and tested backups, but acknowledged writes can still be lost on failover because replication is asynchronous; strong signals are naming that limit and keeping critical records in a transactional store.

## Practice

1. On a local Redis, set `appendonly yes` with `CONFIG SET`, write some keys, and inspect `appendonlydir`. Run `BGREWRITEAOF` and see how the files change.
2. Write a shell script that triggers `BGSAVE`, waits for it, and copies `dump.rdb` with a timestamp. Restore it into a second instance on another port and compare `DBSIZE`.
3. For a session store with 2 million sessions and a requirement of "at most 5 seconds of lost logins", write the configuration and justify each line.

```quiz
Q: Why can BGSAVE make a Redis process use much more memory than its dataset?
- [ ] The child loads the RDB file back into memory to verify it
- [x] Pages the parent modifies during the save are copied, because parent and child share pages copy-on-write
- [ ] Redis keeps two full copies of the dataset at all times when RDB is on
- [ ] The snapshot is built in memory before being written to disk
> After fork, parent and child share memory. Each page the parent writes is copied first, so a
> write-heavy workload during a long save can approach double the memory. Read-mostly workloads
> add little.
```

```quiz
Q: With `appendfsync everysec`, the Redis process crashes but the machine stays up. What is lost?
- [ ] Up to one second of writes
- [x] Usually nothing, because written data is already in the OS page cache
- [ ] Everything since the last AOF rewrite
- [ ] Everything since the last RDB snapshot
> fsync protects against losing the OS buffers, which only happens if the machine itself fails.
> A process crash leaves data that Redis already passed to write() in the page cache, and the
> kernel still flushes it. The one-second window applies to power loss or kernel crashes.
```

```quiz
Q: A team adds `appendonly yes` to redis.conf on a server that only used RDB and restarts it. What happens?
- [ ] Redis converts dump.rdb into an AOF on startup
- [ ] Redis loads dump.rdb, then starts appending
- [x] Redis loads the empty AOF and starts with no data
- [ ] Redis refuses to start until both files exist
> When AOF is enabled, Redis loads only the AOF. A fresh, empty AOF means an empty dataset. The
> safe path is `CONFIG SET appendonly yes` on the running server, which writes an AOF from memory.
```

## Quick revision {#quick-revision}

- RDB: point-in-time binary snapshot; `save` rules; `BGSAVE` forks; temp file then atomic rename.
- Fork + copy-on-write: memory grows with pages written during the save; brief fork pause; set `vm.overcommit_memory = 1`, disable transparent huge pages.
- `stop-writes-on-bgsave-error yes` blocks writes when snapshots fail.
- AOF: log of write commands; `appendfsync always | everysec (default) | no`.
- fsync matters for machine failure; process crash keeps OS-buffered writes.
- AOF rewrite compacts the log (`BGREWRITEAOF`, auto at 100% growth and 64 MB); RDB preamble = hybrid.
- Redis 7: multi-part AOF directory with base, incremental files and manifest.
- AOF enabled means AOF loaded, RDB ignored; enable AOF live with `CONFIG SET`.
- Pure cache: no persistence. About 1 s RPO: AOF everysec + RDB backups.
- Backups: copy RDB off-site, encrypt, rotate, test restores; replication is not backup.

## Key takeaways {#key-takeaways}

- Persistence lets an in-memory Redis survive restarts; decide whether you need it from what Redis holds.
- RDB is compact and fast to load but loses everything since the last snapshot.
- AOF with `everysec` loses about a second at most and is the common choice when data matters; combine it with the RDB preamble.
- Both snapshots and rewrites fork, so leave memory headroom and watch fork time.
- Backups are separate copies kept elsewhere and tested by restoring; replicas copy mistakes too.
