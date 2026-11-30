---
summary: Running Redis in production is mostly about four things — keeping strangers out, knowing how much load and memory one instance can really take, understanding why memory use differs from data size, and finding the command that made everything slow. This lesson teaches each, then turns them into a checklist you can apply before go-live.
difficulty: intermediate
minutes: 50
objectives:
  - Configure network binding, protected mode, passwords and ACL users so a Redis instance only serves the clients it should
  - Interpret redis-benchmark results and turn measured numbers into a capacity estimate with headroom
  - Explain used_memory, used_memory_rss and the fragmentation ratio, and choose a fix for high or low values
  - Diagnose latency spikes with SLOWLOG, the latency monitor and redis-cli tools
  - Apply a production checklist covering memory limits, persistence, kernel settings and dangerous commands
---

## Introduction

Getting Redis running on a laptop takes one command. Getting it to run safely for months, under real traffic, beside other services, is a different job. The failures that hurt in production are rarely bugs in Redis itself. They are an instance reachable from the internet without a password, a server that ran out of memory during a background save, a dataset that turned out to need twice the RAM anyone planned for, or a single `KEYS *` that froze every client for two seconds.

This lesson covers the operational side of Redis in the order you meet those problems. First **security**: who can connect and what they may do. Then **capacity**: how to benchmark honestly and how to turn benchmark numbers into a sizing decision. Then **memory**: why the operating system reports a different number than Redis does, and what fragmentation means. Then **latency diagnosis**: the tools that tell you which command was slow and why. It ends with a **production checklist** that ties everything together.

Commands and configuration names here refer to Redis 7.x. Where a feature arrived in a specific version, the version is named. The `redis-cli` sessions are illustrative: exact numbers depend on your hardware and data and were not produced by running a server for this page.

## Before you start

- [[c10-redis-foundations]] — what Redis is and how commands reach it.
- [[c10-single-threaded-event-loop]] — commands execute one at a time on the main thread; this is why one slow command delays everyone.
- [[c10-memory-eviction]] — `maxmemory` and eviction policies, which this lesson builds on.
- [[c10-persistence]] — RDB snapshots and the AOF, because both fork the process and affect memory.

## The intuition

Think of a Redis instance as a very fast cashier with one till. Security decides who is allowed into the queue and which items they may buy. Benchmarks measure how many customers per second the cashier can serve when the queue never empties. Memory is the size of the shop floor, and fragmentation is the space wasted between shelves that are too oddly shaped to reuse. The slowlog is the record of which customers took a long time at the till — and because there is only one till, every slow customer delays everyone behind them.

The analogy stops working in one place: newer Redis versions can use extra threads for network reading and writing (`io-threads`), but command execution itself is still one at a time. So the "one till" part is exactly right for what matters here.

## Auth, Network Binding and ACLs {#c10-redis-security}

Redis security is the set of controls that decide which machines can open a connection to a Redis server, how a connecting client proves who it is, and which commands and keys that client may use afterwards. Redis was designed to sit inside a trusted network, behind application servers, and its defaults reflect that. Your job is to make sure the network around it is in fact trusted, and to add authentication and authorisation on top so that one compromised client cannot do everything.

### Layer 1: who can reach the port

The first control is the **`bind`** directive, which lists the network interfaces Redis listens on. The default `redis.conf` shipped with Redis 7 contains `bind 127.0.0.1 -::1`, meaning "listen only on the IPv4 and IPv6 loopback addresses". A server bound like that cannot be reached from another machine at all. When an application on a different host needs Redis, you add the private interface address — for example `bind 127.0.0.1 10.0.1.15` — and never a public one.

Binding is backed by **protected mode** (`protected-mode yes`, the default since Redis 3.2). If Redis is started without any `bind` setting *and* the default user has no password, protected mode makes it answer connections from non-loopback addresses with an error instead of serving them. It exists because many early Redis breaches were servers started with no config file on cloud machines with public IPs. Protected mode is a safety net, not a design: leave it on, but do not rely on it.

Outside Redis, use firewalls or cloud security groups so that port 6379 (and 16379, the cluster bus port, if you run [[c10-cluster]]) is reachable only from the application subnets. Defence here is layered on purpose: a mistake in `bind` should still be caught by the firewall.

### Layer 2: proving identity

The simplest authentication is **`requirepass`**. It sets a password for the user called `default`, and clients must send `AUTH <password>` before other commands work. Since Redis 6.0, `requirepass` is a shortcut for configuring the default user of the ACL system described below.

```bash title="redis-cli"
127.0.0.1:6379> GET greeting
(error) NOAUTH Authentication required.
127.0.0.1:6379> AUTH 4f7e...long-random-secret
OK
127.0.0.1:6379> GET greeting
"hello"
```

Two facts make the password matter more than it might seem. First, Redis can test passwords very quickly, so a short password can be brute-forced by anyone who reaches the port; use a long random value (32 bytes or more from a secure generator) stored in a secrets manager, as described in [[c9-secrets]]. Second, without TLS the protocol is plain text, so anyone who can observe the network sees the password. Redis 6.0 added optional **TLS** (enabled with `tls-port`, `tls-cert-file`, `tls-key-file` and friends, and only if Redis was built with TLS support). Use TLS whenever traffic crosses a network you do not fully control, including between availability zones in a cloud.

### Layer 3: what an identity may do — ACLs

One shared password means every client has full power, including `FLUSHALL` (delete everything) and `CONFIG SET` (change the server). **Access Control Lists (ACLs)**, added in Redis 6.0, fix that by defining multiple **users**, each with its own passwords, allowed commands, allowed keys and allowed Pub/Sub channels.

```bash title="redis-cli"
127.0.0.1:6379> ACL SETUSER orders-api on >s3cr3t-long-random ~orders:* ~cart:* +@read +@write -@dangerous
OK
127.0.0.1:6379> ACL SETUSER reporting on >another-secret ~orders:* +@read
OK
127.0.0.1:6379> ACL LIST
1) "user default on sanitize-payload #... ~* &* +@all"
2) "user orders-api on sanitize-payload #... ~orders:* ~cart:* resetchannels -@all +@read +@write -@dangerous"
3) "user reporting on sanitize-payload #... ~orders:* resetchannels -@all +@read"
```

Each rule in `ACL SETUSER` is a small token:

| Rule | Meaning |
|---|---|
| `on` / `off` | Enable or disable the user |
| `>secret` | Add a password (stored as a SHA-256 hash, shown as `#...`) |
| `~pattern` | Allow keys matching a glob pattern; `%R~` and `%W~` (Redis 7.0+) restrict to read or write access |
| `&pattern` | Allow Pub/Sub channels matching a pattern |
| `+cmd` / `-cmd` | Allow or deny a single command |
| `+@category` / `-@category` | Allow or deny a command category such as `@read`, `@write`, `@admin`, `@dangerous` |
| `nopass`, `resetpass`, `reset` | No password required; clear passwords; wipe the user back to nothing |

A client then authenticates with both name and password: `AUTH orders-api s3cr3t-long-random`. If `orders-api` now tries `FLUSHALL` or `GET users:1`, Redis refuses with a `NOPERM` error, and the attempt is recorded in **`ACL LOG`**, which is the first place to look when a deployment suddenly gets permission errors.

The rules are evaluated left to right, which matters: `+@all -flushall` allows everything except `FLUSHALL`, while `-flushall +@all` re-allows it. Since Redis 7.0 new users start with no channel access (`resetchannels`) unless you add `&` rules, which surprises code that uses Pub/Sub after an upgrade.

In production, define users in an **ACL file** (`aclfile /etc/redis/users.acl`) rather than with ad hoc commands, so they are version-controlled and survive restarts, and load changes with `ACL LOAD`. Disable or restrict the `default` user once real users exist; otherwise anyone with the old shared password still has full rights. Give replicas and Sentinel their own users with only the commands they need.

> [!WARNING] Renaming commands is not access control
> Older guides suggest `rename-command FLUSHALL ""` to hide dangerous commands. It still works but applies to every client including administrators, breaks tooling, and is not supported for every command. ACL categories such as `-@dangerous` achieve the goal per user and are the modern approach.

### What security does not cover

Redis does not encrypt data at rest. RDB and AOF files on disk contain your keys in readable form, so protect the data directory with file permissions and disk encryption. Lua scripts and modules run inside the server with full power, so only load modules you trust. And the `DEBUG` and `MODULE` commands are disabled by default since Redis 7.0 (`enable-debug-command`, `enable-module-command`), which is a good default to keep.

## Benchmarks and Capacity Reality {#c10-benchmarks}

Benchmarking Redis means measuring how many operations per second a server handles and how long each one takes under a defined load; capacity planning means turning those measurements into a decision about how many instances, how much memory and how much headroom you need. The word "reality" is in the title because Redis's famous numbers — hundreds of thousands of operations per second — are true only under conditions your application may not match.

### redis-benchmark

Redis ships with **`redis-benchmark`**, which opens many connections and fires commands at a server:

```bash title="terminal"
redis-benchmark -h 10.0.1.15 -a "$REDIS_PASSWORD" -t set,get -n 1000000 -c 50 -d 256 -q
redis-benchmark -h 10.0.1.15 -a "$REDIS_PASSWORD" -t set,get -n 1000000 -c 50 -d 256 -P 16 -q
```

The flags matter: `-n` total requests, `-c` concurrent connections, `-d` value size in bytes, `-t` which tests, `-q` quiet summary, and **`-P`** the number of requests pipelined per round trip. The second run usually reports several times the throughput of the first, on the same hardware. Nothing about Redis changed; the difference is how many network round trips each operation needs. Without pipelining, every command waits for a full round trip, so throughput per connection is roughly `1 / RTT`. With 16 commands per trip, the round trip is shared. This is the same effect [[c10-pipelining]] exploits in application code.

### Why your numbers will be lower

A benchmark from the same machine, with tiny values and simple `GET`/`SET`, measures the best case. Real systems differ in ways that each cut throughput:

- **Network round trips.** Inside one data centre a round trip is typically a few hundred microseconds; across zones it can be a millisecond or more. That, not Redis's CPU, often caps a non-pipelined client.
- **Command cost.** `GET` is O(1). `ZRANGE` over 1,000 members, `HGETALL` on a large hash, or a Lua script does far more work per call. Benchmark the commands you actually use, with realistic value sizes, using `redis-benchmark` with a custom command line (for example `redis-benchmark -n 100000 ZADD board __rand_int__ member:__rand_int__`).
- **Persistence and replication.** AOF with `appendfsync always`, frequent snapshots, and replicas all add work.
- **TLS** adds CPU for encryption on every connection.
- **Virtualisation and noisy neighbours.** `redis-cli --intrinsic-latency 100` run on the server measures how much latency the machine itself adds when doing nothing; on some virtual machines it is milliseconds.

Treat throughput and latency as linked. As load approaches the server's limit, queues form and **tail latency** (the 99th percentile, p99) rises sharply long before throughput stops increasing. The useful capacity of an instance is the load at which p99 still meets your target, not the peak a benchmark prints. A common rule is to plan for sustained load at no more than about half of the measured peak.

### Turning measurements into a plan

Capacity has two independent axes, and you size for whichever is tighter.

**Memory.** Measure, do not guess. Load a representative sample of keys and check `MEMORY USAGE <key>` on several of them, or compare `used_memory` before and after loading a known number of keys. Per-key overhead (the key object, dictionary entry and expiry entry) is tens of bytes before your data, so a million tiny keys use far more than "a million times the value size". Then add allocator fragmentation and headroom for forks, both explained in the next section.

**Throughput.** Take the measured operations per second at acceptable p99 for your command mix, keep a safety margin, and divide expected peak traffic by it.

```java title="Capacity.java"
public class Capacity {
    public static void main(String[] args) {
        long keys = 20_000_000L;
        long bytesPerKey = 180;              // measured with MEMORY USAGE on samples
        long dataBytes = keys * bytesPerKey;
        double fragmentation = 1.2;          // allocator overhead seen in production
        double forkHeadroom = 1.5;           // copy-on-write during BGSAVE / rewrite
        double gib = 1024.0 * 1024 * 1024;
        System.out.printf("dataset:        %.2f GiB%n", dataBytes / gib);
        System.out.printf("with frag:      %.2f GiB%n", dataBytes * fragmentation / gib);
        System.out.printf("plan RAM for:   %.2f GiB%n",
                dataBytes * fragmentation * forkHeadroom / gib);
        long opsPerSec = 120_000;
        long perShardBudget = 50_000;        // leave headroom below benchmark peak
        System.out.println("shards for ops: " + (opsPerSec + perShardBudget - 1) / perShardBudget);
    }
}
```

```output
dataset:        3.35 GiB
with frag:      4.02 GiB
plan RAM for:   6.03 GiB
shards for ops: 3
```

The program shows the arithmetic, not magic constants: 20 million keys at a measured 180 bytes is 3.35 GiB of data, but planning for 6 GiB of RAM is what keeps a background save from pushing the machine into swap. The ops calculation rounds up (`(a + b - 1) / b` is integer ceiling division) because two shards would be over budget. The factors 1.2 and 1.5 are assumptions to replace with your own observations; the fork factor in particular depends on how much of the dataset is written during a save.

When one instance is not enough on either axis, the options are read replicas for read-heavy load ([[c10-replication]]) or sharding the keyspace with [[c10-cluster]]. Hot keys can defeat sharding, because one key lives on one shard; see [[c10-hot-keys]].

## Memory and Fragmentation {#c10-memory-fragmentation}

Redis memory management is about the gap between the bytes your data needs, the bytes Redis has asked its allocator for, and the bytes the operating system has actually given the process. **Memory fragmentation** is the part of that gap caused by freed memory that the allocator cannot hand back or reuse efficiently. Because Redis keeps everything in RAM, understanding these numbers is the difference between a stable server and one killed by the operating system's out-of-memory killer.

### Reading INFO memory

```bash title="redis-cli"
127.0.0.1:6379> INFO memory
# Memory
used_memory:3602879701
used_memory_human:3.36G
used_memory_rss:4718592000
used_memory_rss_human:4.39G
used_memory_peak_human:4.10G
maxmemory_human:5.00G
maxmemory_policy:allkeys-lru
mem_fragmentation_ratio:1.31
mem_allocator:jemalloc-5.3.0
```

- **`used_memory`** is what Redis has allocated through its allocator: your data plus internal structures and buffers.
- **`used_memory_rss`** (Resident Set Size) is the physical memory the operating system says the process occupies.
- **`mem_fragmentation_ratio`** is roughly `used_memory_rss / used_memory`.
- **`used_memory_peak`** is the highest `used_memory` reached, which explains RSS that stays high after a large delete.

### Why RSS is larger than used memory

Redis allocates memory in many small pieces through **jemalloc**, the default allocator on Linux. jemalloc groups allocations into size classes inside larger pages. When you delete keys, those pieces are freed, but a page can only be returned to the operating system when *every* allocation on it is free. If one live 40-byte value sits on a page among freed neighbours, the whole page stays resident. Over time, especially with workloads that write values of varying sizes and delete many keys, RSS drifts above `used_memory`.

So read the ratio like this:

| `mem_fragmentation_ratio` | Likely meaning |
|---|---|
| About 1.0–1.5 | Normal |
| Well above 1.5 | Significant fragmentation, or RSS left high after a big delete (compare with `used_memory_peak`) |
| Below 1.0 | The OS has swapped part of Redis to disk; latency will be terrible |

On a very small dataset the ratio is meaningless because fixed process overhead dominates; ignore it until `used_memory` is at least hundreds of megabytes. `MEMORY DOCTOR` prints a plain-language assessment, and `MEMORY STATS` breaks usage down further.

### Fixing fragmentation

Redis 4.0 introduced **active defragmentation**. With `activedefrag yes` (available when Redis uses its bundled jemalloc), Redis moves live values into fresh allocations in the background so that sparse pages can be freed. It is controlled by thresholds such as `active-defrag-ignore-bytes` (do nothing below this much waste) and `active-defrag-threshold-lower` (start at this fragmentation percentage), and by `active-defrag-cycle-min`/`max` which cap how much CPU it uses. It costs CPU on the single main thread, so enable it where fragmentation is a real problem, not by reflex. The blunt alternative is restarting the instance (or failing over to a replica that loaded the data fresh), which rebuilds memory without fragmentation.

### Encodings: the other half of memory

Small collections are stored in compact encodings. A small hash, list, set or sorted set uses a **listpack** (Redis 7.0 replaced the older ziplist with listpack), and a small set of integers uses an **intset**. These store elements in one contiguous block instead of a hash table with pointers, often using several times less memory. The thresholds are configurable, such as `hash-max-listpack-entries 128` and `hash-max-listpack-value 64` (the defaults). `OBJECT ENCODING key` shows which encoding a key uses. This is why grouping many tiny values into hashes can shrink memory dramatically, and why one oversized field can convert a whole hash to the larger hashtable form. See [[c10-hashes]].

### Forks and copy-on-write

When Redis writes an RDB snapshot or rewrites the AOF, it calls `fork()`. The child shares the parent's memory pages through **copy-on-write**: a page is copied only when the parent modifies it while the child is still running. A write-heavy instance can therefore need much more memory during a save — in the worst case close to double. Two kernel settings matter on Linux. `vm.overcommit_memory = 1` lets the fork succeed even when the kernel's estimate says it might not have enough memory (Redis logs a warning at startup if this is not set). Transparent Huge Pages should be disabled, because copying a 2 MB huge page on every small write makes forks slow and memory-hungry; Redis also warns about this at startup. `INFO persistence` reports `latest_fork_usec`, how long the last fork took.

### maxmemory

Always set **`maxmemory`** below the machine's RAM, leaving room for fragmentation, forks, client output buffers and the operating system. The default `maxmemory-policy` is `noeviction`: when the limit is reached, writes fail with an OOM error, which is correct for a primary data store but wrong for a cache, where `allkeys-lru` or `allkeys-lfu` is usual. [[c10-memory-eviction]] covers the policies.

## SLOWLOG and Latency Diagnosis {#c10-slowlog}

The **slow log** is an in-memory list where Redis records commands whose execution took longer than a threshold. Latency diagnosis is the wider practice of finding out why clients saw slow responses, of which the slow log is one tool. Because commands run one at a time, one slow command makes every other client wait, so finding it is usually the fastest route to fixing a latency incident.

### Configuring and reading the slow log

Two settings control it. `slowlog-log-slower-than` is the threshold in **microseconds** (default `10000`, that is 10 ms; `0` logs everything, a negative value disables it). `slowlog-max-len` is how many entries to keep (default `128`; the oldest are dropped). Both can be changed at runtime with `CONFIG SET`.

```bash title="redis-cli"
127.0.0.1:6379> CONFIG SET slowlog-log-slower-than 5000
OK
127.0.0.1:6379> SLOWLOG GET 2
1) 1) (integer) 14
   2) (integer) 1764500000
   3) (integer) 1843211
   4) 1) "KEYS"
      2) "session:*"
   5) "10.0.2.31:51874"
   6) "admin-script"
2) 1) (integer) 13
   2) (integer) 1764499940
   3) (integer) 25230
   4) 1) "HGETALL"
      2) "catalog:all"
   5) "10.0.2.17:40312"
   6) ""
127.0.0.1:6379> SLOWLOG LEN
(integer) 15
127.0.0.1:6379> SLOWLOG RESET
OK
```

Each entry contains a unique id, the Unix timestamp, the **execution time in microseconds**, the command and its arguments (truncated if very long), the client address and the client name set with `CLIENT SETNAME`. Entry 14 shows a `KEYS session:*` that ran for 1.8 seconds — every other client was blocked for that time. Entry 13 is a 25 ms `HGETALL` on a huge hash, a sign of a big key.

The crucial limitation: the slow log measures **only the time spent executing the command**, not network transfer, not time queued behind other commands, and not time the client spent waiting. A client can see 200 ms latency while the slow log is empty, if the cause is the network, swapping, a fork, or a queue of many fast commands.

### Other latency tools

- **The latency monitor.** `CONFIG SET latency-monitor-threshold 100` (milliseconds; `0`, the default, disables it) makes Redis record events such as slow commands, forks and AOF fsyncs that exceed the threshold. `LATENCY LATEST` shows the latest spike per event type, `LATENCY HISTORY <event>` a time series, and `LATENCY DOCTOR` a human-readable analysis with suggestions.
- **Client-side measurement.** `redis-cli --latency` repeatedly sends `PING` and reports min, max and average round-trip time; `--latency-history` prints it in intervals. Comparing this with the slow log separates server execution time from everything else.
- **Intrinsic latency.** `redis-cli --intrinsic-latency 100`, run on the server host, measures stalls caused by the machine or hypervisor rather than Redis.
- **Finding big keys.** `redis-cli --bigkeys` and `--memkeys` scan the keyspace with `SCAN` (so they do not block) and report the largest keys per type.
- **Stats.** `INFO commandstats` shows calls and total microseconds per command, revealing a command that is cheap per call but called millions of times.

### Common causes and their fixes

| Symptom | Cause | Fix |
|---|---|---|
| `KEYS`, `SMEMBERS`, `HGETALL`, `LRANGE 0 -1` in slow log | O(N) command on a large keyspace or collection | Use `SCAN`/`HSCAN`/`SSCAN` or redesign the key; see [[c10-keyspace-scan]] |
| `DEL` of one key takes seconds | Freeing a huge collection | `UNLINK` frees memory in a background thread; also `lazyfree-lazy-*` options |
| Periodic spikes every few minutes | Fork for RDB or AOF rewrite on a large instance | Check `latest_fork_usec`, disable THP, save from a replica |
| Spikes with `appendfsync always` | Disk fsync latency | Use `everysec`, faster disks |
| Slow log empty, clients slow | Network, swapping (`mem_fragmentation_ratio` < 1), client pool exhaustion | Measure with `--latency`, check swap, check pool sizing ([[c10-connection-pooling-redis]]) |
| Many keys expiring at once | Mass expiry consuming the cycle | Add TTL jitter ([[c10-ttl-jitter]]) |

> [!TIP] Name your clients
> Call `CLIENT SETNAME` (most Java clients have a client-name setting) with the service name. The slow log and `CLIENT LIST` then tell you *which service* sent the slow command, instead of an IP address that belongs to a pod that no longer exists.

## Production Checklist {#c10-production-checklist}

A production checklist for Redis is the short list of settings and practices that should be verified before an instance carries real traffic. Each item exists because skipping it has caused real outages; the reason is given next to it so you can judge which apply to your deployment.

**Security**

- `bind` only to private interfaces; firewall the port to application subnets; keep `protected-mode yes`.
- Use ACL users per service with least privilege (`-@dangerous` for application users); disable or restrict `default`; manage users through an `aclfile`.
- Long random passwords from a secrets manager; TLS when traffic leaves a trusted network.
- Keep `DEBUG` and `MODULE` commands disabled unless needed.

**Memory**

- Set `maxmemory` with headroom (commonly 60–75% of RAM on a host that persists to disk, more if it never forks) and choose `maxmemory-policy` deliberately — `noeviction` for data you cannot lose, an `allkeys-*` policy for a cache.
- Set `vm.overcommit_memory = 1`, disable Transparent Huge Pages, and avoid swap or monitor it closely.
- Watch `mem_fragmentation_ratio`; enable `activedefrag` if it stays high.
- Cap client output buffers (`client-output-buffer-limit`) so a slow Pub/Sub subscriber or replica cannot consume unbounded memory.

**Persistence and availability**

- Choose RDB, AOF or both based on how much data you can lose ([[c10-rdb-vs-aof]]); test restoring from backups ([[c10-backup]]).
- Run replicas and automatic failover with [[c10-sentinel]] or [[c10-cluster]]; never let a primary with persistence disabled auto-restart while replicas follow it, because it restarts empty and replicas copy the empty dataset.

**Performance and diagnosis**

- Ban `KEYS` and other unbounded commands in application code; deny `@dangerous` to app users so the ban is enforced.
- Set TTLs on cache keys with jitter; find big and hot keys before they find you.
- Configure the slow log and latency monitor; name clients.
- Size connection pools and timeouts in clients; a too-short timeout plus retries can multiply load during an incident.

**Monitoring**

- Alert on memory near `maxmemory`, evictions (`evicted_keys`), rejected connections, replication lag and link status, `latest_fork_usec`, keyspace hit ratio for caches, and p99 latency measured from clients.

> [!IMPORTANT] Benchmark the real setup
> Repeat the benchmark after enabling TLS, persistence and replication, on the actual instance type. The checklist settings change performance, and the numbers you plan with should include them.

## Common mistakes

- **Exposing Redis "temporarily" without a password.** Automated scanners find open 6379 ports within minutes and abuse them, for example by writing files through `CONFIG SET dir`. Bind privately and authenticate from day one.
- **Setting `maxmemory` equal to RAM.** Forks, fragmentation and buffers need space beyond the dataset; the OOM killer ends the process instead.
- **Reading the slow log as total latency.** It only counts execution time; confirm with client-side measurements.
- **Using `DEL` on huge keys in a hot path.** Use `UNLINK`.
- **Trusting a laptop benchmark.** Network round trips and command mix dominate in production.

## Interview perspective

**"How do you secure a Redis instance?"** Strong answers go in layers: network (private bind, firewall, protected mode), authentication (strong password, TLS), authorisation (ACL users with key patterns and command categories), and operational hygiene (no dangerous commands for app users, protected data files). Mentioning that Redis 6 introduced ACLs and TLS shows current knowledge.

**"Redis memory keeps growing even though we delete keys. Why?"** Explain RSS versus `used_memory`, allocator pages that cannot be returned, and the fragmentation ratio; then active defragmentation or a restart, and checking `used_memory_peak`.

**"Clients report latency spikes. How do you investigate?"** Slow log first, then latency monitor, then `--latency` from a client host, then forks, swap and big keys. The follow-up is often "the slow log is empty" — the answer is that the problem is outside command execution.

```quiz
Q: The slow log shows nothing above 10 ms, but the application sees 300 ms Redis calls. Which explanation fits best?
- [ ] The slow log is broken and should be reset
- [x] The delay is outside command execution, such as network, swapping or queuing behind many commands
- [ ] Redis only logs write commands in the slow log
> The slow log records execution time only. Network latency, the server swapping to disk, a fork
> stall or a long queue of fast commands all add client-visible latency that never appears there.
> It logs reads and writes alike.
```

```quiz
Q: `mem_fragmentation_ratio` is 0.7 on a 20 GB instance. What does it most likely mean?
- [ ] Memory is extremely well packed
- [ ] Active defragmentation is running
- [x] Part of Redis's memory has been swapped out by the operating system
> RSS smaller than what Redis allocated means some allocated pages are not resident in RAM, which
> on a large instance indicates swapping. Expect severe latency; reduce memory use or add RAM.
```

```quiz
Q: Why does `ACL SETUSER app on >pw ~app:* +@all -flushall` deny FLUSHALL while `-flushall +@all` allows it?
- [ ] Command rules are sorted alphabetically
- [x] Rules apply left to right, so a later rule overrides an earlier one
- [ ] `+@all` never includes admin commands
> ACL rules are applied in order. In the second form `+@all` comes last and re-allows every
> command, including FLUSHALL. `@all` does include admin commands.
```

## Practice

1. Write an ACL file with three users: an application that may read and write `cart:*`, a reporting job that may only read `cart:*`, and an admin. Explain what each user cannot do.
2. Using the `Capacity` program, change the fork headroom to 1.1 for a read-mostly cache that never persists, and to 2.0 for a write-heavy store. Explain which choice is risky and why.
3. List three reasons a client could see slow responses with an empty slow log, and the command or metric that would confirm each.

## Quick revision {#quick-revision}

- Security layers: `bind` to private interfaces, firewall, `protected-mode yes`, password (`requirepass` = default user), TLS (Redis 6.0+), ACL users (Redis 6.0+).
- ACL rules: `on`, `>pass`, `~keys`, `%R~`/`%W~` (7.0), `&channels`, `+cmd`, `-@category`; evaluated left to right; `ACL LOG` shows denials; use `aclfile`.
- Benchmarks: `redis-benchmark -n -c -d -t -P -q`; pipelining shares round trips; plan around p99 at about half of peak.
- Capacity: measure bytes per key with `MEMORY USAGE`, multiply by fragmentation and fork headroom; shard for whichever of memory or ops is tighter.
- Memory: `used_memory` (allocated) vs `used_memory_rss` (resident); ratio > 1.5 fragmentation, < 1 swapping; `activedefrag yes`; listpack/intset encodings save memory.
- Forks use copy-on-write; set `vm.overcommit_memory=1`, disable THP, keep `maxmemory` well below RAM.
- Slow log: threshold in microseconds (default 10000), length 128, execution time only; `SLOWLOG GET/LEN/RESET`.
- Latency tools: `LATENCY DOCTOR`, `redis-cli --latency`, `--intrinsic-latency`, `--bigkeys`, `INFO commandstats`; `UNLINK` instead of `DEL` for big keys.

## Key takeaways {#key-takeaways}

- Redis assumes a trusted network; you make it true with binding and firewalls, then add passwords, TLS and per-service ACL users.
- Benchmark numbers depend on round trips, command mix and features enabled; size from measurements at acceptable tail latency, with headroom.
- The operating system's view of Redis memory (RSS) can exceed Redis's own count because of fragmentation, and forks can briefly need much more.
- One slow command blocks every client; the slow log finds it, but only measures execution time.
- A short checklist — memory limit, eviction policy, kernel settings, persistence, replicas, banned commands, monitoring — prevents most Redis outages.
