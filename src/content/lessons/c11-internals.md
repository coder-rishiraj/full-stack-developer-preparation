---
summary: Kafka's speed and its failure behaviour both come from a few internal mechanisms. You will learn how a partition is stored as rolling segment files with sparse indexes, why Kafka leans on the operating system's page cache and zero-copy transfer, how the controller manages cluster metadata in ZooKeeper and KRaft modes, and how MirrorMaker 2 replicates data between clusters.
difficulty: advanced
minutes: 55
objectives:
  - Trace how a broker finds the record at a given offset using segment files and sparse indexes
  - Explain how segment rolling interacts with retention and compaction
  - Explain why Kafka relies on the page cache and when zero-copy transfer does not apply
  - Describe what the controller does and how KRaft replaces ZooKeeper
  - Design a cross-cluster replication setup with MirrorMaker 2 and explain offset translation
---

## Introduction

From the outside, a Kafka partition is an infinite ordered log: producers append, consumers read from any offset. On a broker's disk it cannot literally be one infinite file. Deleting old data from the front of a file is expensive, finding offset 9,000,000 by scanning would be slow, and a single file grows without bound. Somebody also has to decide which broker leads each partition, notice when a broker dies, and keep every broker's view of the cluster consistent.

This lesson opens the box. It covers four mechanisms that explain most of Kafka's behaviour in production:

- **Segments and indexes**: how a partition is laid out on disk, and how a fetch at an arbitrary offset is answered quickly.
- **The page cache and zero-copy**: why Kafka is fast with small heaps and ordinary disks.
- **The controller**: the component that owns cluster metadata and leader elections, in both ZooKeeper and KRaft modes.
- **MirrorMaker 2**: how data is copied between clusters for disaster recovery or geographic distribution.

Knowing these helps you size disks and memory, interpret broker metrics, reason about failover, and answer the "why is Kafka fast?" interview question with mechanisms rather than slogans. The lesson describes Apache Kafka 3.x and 4.x; where behaviour differs, the version is named.

## Before you start

- [[c11-topics]] and [[c11-log-anatomy]] — partitions, offsets and the log abstraction.
- [[c11-cluster-architecture]] — brokers, replication factor, in-sync replicas (ISR) and the high watermark.
- [[c11-retention]] and [[c11-compaction]] — the two cleanup policies, which act on segments.
- [[d4-raft]] — helpful background for KRaft; the essentials are explained here.

## The intuition

Picture a ledger kept as a series of notebooks rather than one endless scroll. Each notebook is labelled with the number of its first entry. When the current notebook is full, the clerk starts a new one; the old one is never written in again. Throwing away history means discarding whole old notebooks, which takes seconds. To find entry 9,000,000, you pick the notebook whose label is the largest number not above it, then use a table of contents at the front that lists the page of every few hundredth entry, and leaf forward from there.

That is a Kafka partition: notebooks are **segments**, labels are **base offsets**, and the table of contents is a **sparse index**. The analogy is faithful on one subtle point too: the table of contents does not list every entry, only some, so the final step is always a short forward scan.

## Segments, rolling and indexes {#c11-segments-rolling}

A **segment** is one file-backed slice of a partition's log, holding a contiguous range of offsets. A partition is a directory of segments, and only the newest one, the **active segment**, receives writes. **Rolling** is closing the active segment and starting a new one. **Indexes** are small files next to each segment that map offsets and timestamps to byte positions, so a broker can jump close to any record without scanning.

### What is on disk

Each partition has a directory named `<topic>-<partition>` under one of the broker's `log.dirs`. Inside, every segment is a group of files sharing a name: its **base offset** (the offset of its first record), zero-padded to 20 digits.

```bash title="ls /var/lib/kafka/data/orders-0"
00000000000000000000.index
00000000000000000000.log
00000000000000000000.timeindex
00000000000000368741.index
00000000000000368741.log
00000000000000368741.snapshot
00000000000000368741.timeindex
leader-epoch-checkpoint
partition.metadata
```

| File | Contents |
|---|---|
| `.log` | The records themselves, as record batches in the on-the-wire format |
| `.index` | Offset index: relative offset to byte position in `.log` |
| `.timeindex` | Time index: timestamp to relative offset |
| `.snapshot` | Producer state (ids, sequence numbers) for idempotence and transactions |
| `.txnindex` | Aborted transactions in this segment, present when transactions are used |
| `leader-epoch-checkpoint` | Which leader epoch began at which offset, used to truncate correctly after failover |

The `.log` file stores **record batches** exactly as producers sent them (since message format v2, Kafka 0.11). A batch has a header with its base offset, record count, timestamps, producer id and compression codec, followed by the records, usually compressed together. The broker assigns offsets and validates the batch but normally does not decompress and recompress it, which matters for the zero-copy section.

### Rolling

The active segment rolls, and a new one with base offset equal to the next offset is created, when any of these happens:

- it reaches `segment.bytes` (topic setting; broker default `log.segment.bytes` = 1 GiB);
- it is older than `segment.ms` (default 7 days) and contains data;
- its offset or time index fills up (`segment.index.bytes`, default 10 MiB per index);
- an incoming batch's offsets would not fit in the index's 4-byte relative offset field.

Rolling matters because **retention and compaction work on closed segments only**. Time-based retention deletes a whole segment once its *newest* record is older than `retention.ms`; size-based retention deletes the oldest segments while the partition exceeds `retention.bytes`. The active segment is never deleted or compacted. So on a low-traffic topic with `retention.ms` of one day and the default 1 GiB segments, data can live far longer than a day: the segment holding it may not roll for a week. The fix is a smaller `segment.ms` on that topic. The opposite extreme, tiny segments, means many open files and memory-mapped indexes per partition, so the broker defaults are a balance.

### The sparse offset index

The offset index does not have an entry for every record. The broker adds one entry roughly every `log.index.interval.bytes` (default 4096) bytes of log data. Each entry is 8 bytes: a 4-byte offset **relative to the segment's base offset** and a 4-byte byte position in the `.log` file. Relative offsets keep entries small, which is also why a segment cannot span more than about two billion offsets.

Index files are **memory-mapped**, so lookups are binary searches over memory. Finding offset *N* takes three steps:

1. **Find the segment**: the one with the largest base offset less than or equal to *N*. Brokers keep segments in a sorted map keyed by base offset, so this is a floor lookup.
2. **Binary search the index** for the last entry whose relative offset is at most *N* minus the base offset.
3. **Scan the `.log` file forward** from that byte position, batch by batch, until reaching the batch that contains *N*. Because entries are about 4 KiB apart, the scan is short.

The program below models exactly this lookup with in-memory data:

```java title="SegmentLookup.java"
import java.util.Map;
import java.util.TreeMap;

public class SegmentLookup {
    // One sparse index entry: offset relative to the segment base, byte position in .log
    record IndexEntry(int relativeOffset, int position) {}

    public static void main(String[] args) {
        TreeMap<Long, IndexEntry[]> segments = new TreeMap<>();
        segments.put(0L, new IndexEntry[] {
            new IndexEntry(0, 0), new IndexEntry(41, 4110), new IndexEntry(83, 8240)});
        segments.put(120L, new IndexEntry[] {
            new IndexEntry(0, 0), new IndexEntry(38, 4102), new IndexEntry(77, 8199)});
        segments.put(250L, new IndexEntry[] {new IndexEntry(0, 0)});

        for (long base : segments.keySet()) {
            System.out.println(String.format("%020d.log", base));
        }

        long target = 200;
        // Step 1: the segment whose base offset is the largest one <= target
        Map.Entry<Long, IndexEntry[]> seg = segments.floorEntry(target);
        long base = seg.getKey();
        int rel = (int) (target - base);

        // Step 2: binary search the sparse index for the last entry <= rel
        IndexEntry[] idx = seg.getValue();
        int lo = 0, hi = idx.length - 1, best = 0;
        while (lo <= hi) {
            int mid = lo + (hi - lo) / 2;
            if (idx[mid].relativeOffset() <= rel) { best = mid; lo = mid + 1; }
            else hi = mid - 1;
        }
        IndexEntry e = idx[best];
        System.out.println("offset " + target + " -> segment " + base
            + ", start scanning at byte " + e.position()
            + " (offset " + (base + e.relativeOffset()) + ")");
    }
}
```

```output
00000000000000000000.log
00000000000000000120.log
00000000000000000250.log
offset 200 -> segment 120, start scanning at byte 8199 (offset 197)
```

Offset 200 lies in the segment starting at 120 (the floor of 200 among 0, 120, 250). Its relative offset is 80; the last index entry not above 80 is 77, at byte 8199, so the broker starts reading there and skips forward three offsets. Both searches are logarithmic, and the scan is bounded by the index interval, which is why a consumer can start at any offset in a multi-terabyte partition almost instantly.

### The time index

The `.timeindex` maps timestamps to relative offsets, with 12-byte entries (8-byte timestamp, 4-byte relative offset). It answers "which offset was current at 09:00?", which is what `offsetsForTimes()` in the consumer API and `kafka-consumer-groups --reset-offsets --to-datetime` use. It also gives time-based retention a cheap way to know a segment's newest timestamp.

### Recovery after a crash

If a broker shuts down uncleanly, it cannot trust the tail of its active segments. On restart it scans those segments, validating each batch's CRC, truncates any partial batch at the end, and rebuilds indexes as needed. Then, as a follower, it uses the leader epoch checkpoint to ask the leader where its log diverged and truncates to that point before catching up. Many partitions per broker make this recovery slower, which is one of the costs of very high partition counts ([[c11-partition-count]]).

## OS page cache and zero-copy {#c11-pagecache}

The **page cache** is memory the operating system uses to cache file contents. Reads of cached data are served from RAM, and writes go into the cache and are flushed to disk later by the kernel. **Zero-copy** transfer is sending file data to a network socket without copying it into the application's memory. Kafka is designed around both: it stores data in files, lets Linux cache them, and sends them to consumers with a single system call.

### Why Kafka uses the page cache instead of its own

Many databases keep a large in-process cache. Kafka deliberately does not. On the Java Virtual Machine (JVM), a cache of objects on the heap costs much more memory than the raw bytes (object headers, references) and makes garbage collection (GC) pauses longer as the heap grows. The page cache, by contrast, holds the bytes exactly as on disk, costs the JVM nothing, survives a broker process restart, and is managed by a kernel already good at it.

So brokers run with a modest heap, commonly around 4 to 8 GiB, and the rest of the machine's RAM is left to the page cache. A broker with 64 GiB of RAM might have 6 GiB of heap and roughly 50 GiB of cached log data. For a consumer that keeps up with producers, the data it fetches was written seconds ago and is still in the cache, so the fetch never touches the disk. This is the common case in a healthy cluster, and it is why lagging consumers ([[c11-consumer-lag]]) hurt more than their own throughput: reading old data pulls it from disk and pushes recent data out of the cache, slowing everyone.

### Writes and durability

Writes are appended to the active segment, which in practice means copying bytes into the page cache. Kafka does **not** call `fsync` on every write by default: `flush.messages` and `flush.ms` default to effectively never, leaving flushing to the kernel. Durability comes from **replication** instead: with `acks=all` and `min.insync.replicas=2`, an acknowledged record is in the memory of at least two brokers ([[c11-acks]], [[c11-isr]]). Losing it requires those brokers to fail before the kernel flushes, typically within seconds. Forcing per-write `fsync` is possible but costs a large amount of throughput, and most deployments do not.

Sequential appends also suit disks: both spinning disks and SSDs are much faster at sequential writes than random ones, and a partition is written strictly at its end.

### Zero-copy transfer

Consider sending part of a file to a socket in the naive way: the application calls `read()` to copy bytes from the page cache into a user-space buffer, then `write()` to copy them into a kernel socket buffer. The data crosses the kernel/user boundary twice and is copied at least twice by the CPU.

Linux's `sendfile()` system call lets the kernel move data from the page cache to the socket directly. Java exposes it as `FileChannel.transferTo()`, and Kafka uses it when serving fetch requests over plaintext connections. Because the `.log` file already holds batches in the format the consumer expects, the broker can send a byte range of the file without looking inside it.

```mermaid title="Serving a fetch with sendfile"
flowchart LR
    D[(Disk)] -->|"only on cache miss"| PC[Page cache]
    PC -->|"sendfile, kernel only"| S[Socket buffer]
    S --> N[Network card]
    N --> C[Consumer]
    B["Broker JVM: chooses file and byte range"] -.-> PC
```

Zero-copy does **not** apply in several cases, and each is worth knowing:

- **TLS**. Encryption happens in user space in the JVM, so the broker must read the bytes into memory to encrypt them. Enabling TLS ([[c11-kafka-security]]) therefore costs noticeable CPU and removes this optimisation (kernel TLS offload is not used by Apache Kafka's Java broker).
- **Down-conversion**. A very old client that only understands an older message format forces the broker to convert batches in memory. Kafka 4.0 removed support for these old formats and protocol versions.
- **Recompression on write**. If a topic's `compression.type` differs from the producer's codec, the broker decompresses and recompresses incoming batches, costing CPU on the write path.

> [!NOTE] What this means for sizing
> Plan memory so the page cache can hold at least the data written in the last few minutes for every partition (write rate in MiB/s times the seconds of lag you expect consumers to have). Keep the heap small, and watch disk read rates: a sudden rise usually means some consumer has fallen behind and is reading cold data.

## Controller and metadata {#c11-controller}

The **controller** is the component that manages cluster **metadata**: which brokers are alive, which topics and partitions exist, which broker leads each partition, and which replicas are in sync. When a broker dies, the controller chooses new leaders for its partitions and tells the other brokers. Exactly one controller is active at a time. How it is chosen and where metadata is stored is the difference between the old **ZooKeeper mode** and the new **KRaft mode**.

### What the controller does

- **Broker membership**: register brokers and detect failures. In KRaft, brokers send heartbeats to the controller; a broker that misses them for `broker.session.timeout.ms` (default 9 seconds) is **fenced** and loses its leaderships.
- **Leader election**: when a partition's leader is fenced or shut down, pick a new leader from the ISR and increment the partition's **leader epoch**. Followers and clients use the epoch to reject stale leaders ([[c11-partition-leaders]]).
- **ISR changes**: leaders ask the controller to shrink or expand a partition's ISR; the controller records the change.
- **Topic and configuration changes**: creating and deleting topics, adding partitions, reassigning replicas, changing configs, ACLs and quotas.

Every broker keeps a local copy of the metadata so it can answer clients' metadata requests ("who leads `orders-3`?") without asking the controller.

### ZooKeeper mode (legacy)

Until Kafka 3.x, metadata lived in Apache ZooKeeper, a separate coordination service. One broker won an election by creating the ephemeral node `/controller` in ZooKeeper and became the controller. It watched ZooKeeper for broker deaths, made decisions, wrote results back to ZooKeeper, and pushed updates to every broker with RPCs.

That design had structural problems. Metadata lived in a second distributed system with its own deployment, security and monitoring. When a new controller took over, it had to load the full metadata from ZooKeeper before acting, which on clusters with hundreds of thousands of partitions took long enough to delay failover. And propagating changes to brokers by RPC could leave brokers briefly inconsistent.

### KRaft mode

**KRaft** (Kafka Raft) moves metadata into Kafka itself. A small set of nodes runs as **controllers** and forms a **quorum** using a Raft-based consensus protocol ([[d4-raft]]). Metadata is an ordered log, the internal `__cluster_metadata` topic with one partition. The quorum leader is the **active controller**; it appends each change (a broker registered, a leader changed, a topic created) as a record, and the change is committed once a majority of controllers has it.

Brokers do not receive pushed updates. They **fetch** the metadata log like followers, apply each record to their in-memory view, and periodically write snapshots. Standby controllers already have the whole log in memory, so failover to a new active controller takes about as long as a Raft election, not a full reload.

```mermaid title="KRaft: controllers replicate the metadata log, brokers fetch it"
flowchart TB
    subgraph Q["Controller quorum (Raft)"]
        A[Active controller]
        S1[Standby controller]
        S2[Standby controller]
    end
    A -->|replicate metadata log| S1
    A -->|replicate metadata log| S2
    B1[Broker 1] -->|fetch metadata, heartbeat| A
    B2[Broker 2] -->|fetch metadata, heartbeat| A
    B3[Broker 3] -->|fetch metadata, heartbeat| A
```

A node's role is set with `process.roles`: `broker`, `controller`, or `broker,controller` (combined mode, intended for development and small clusters). Production clusters usually run three or five dedicated controllers: Raft needs a majority, so three tolerate one failure and five tolerate two. Since Kafka 3.9 the quorum can be changed dynamically (configured with `controller.quorum.bootstrap.servers`); earlier versions used a static `controller.quorum.voters` list.

Timeline: KRaft was declared production-ready for new clusters in Kafka 3.3 (2022), ZooKeeper mode was deprecated in 3.5, migration tooling became generally available in 3.6, and **Kafka 4.0 (March 2025) removed ZooKeeper support entirely**. Clusters still on ZooKeeper must migrate on a 3.x release (3.9 is the last bridge release) before upgrading to 4.x. The topic is covered in more depth in [[c11-kraft-vs-zookeeper]].

> [!TIP] Reading the quorum's health
> `bin/kafka-metadata-quorum.sh --bootstrap-server localhost:9092 describe --status` shows the current leader, epoch and each voter's lag on the metadata log. A controller whose lag keeps growing is a quorum member you cannot count on during a failure.

## MirrorMaker and cross-cluster replication {#c11-mirrormaker}

**Cross-cluster replication** copies topics from one Kafka cluster to another. **MirrorMaker 2 (MM2)** is the tool that ships with Apache Kafka for this. It is used for disaster recovery (a standby cluster in another region), for aggregation (several regional clusters feeding a central analytics cluster), for migration between clusters, and for moving data closer to consumers in other regions.

It is different from the replication you already know. Within a cluster, followers copy a partition's log byte for byte, synchronously enough for `acks=all`, and offsets are identical on every replica ([[c11-replication-factor]]). Between clusters, MM2 is an ordinary consumer on the source and an ordinary producer on the target. Replication is **asynchronous**, and the target assigns its own offsets.

### How MirrorMaker 2 is built

MM2 runs on the Kafka Connect framework ([[c11-kafka-connect]]) as a set of connectors:

- **MirrorSourceConnector** consumes topics from the source cluster and produces them to the target, also copying topic configuration and ACLs and creating new matching topics.
- **MirrorCheckpointConnector** periodically emits **checkpoints** that map consumer group offsets on the source to the equivalent offsets on the target.
- **MirrorHeartbeatConnector** writes heartbeats so you can monitor that replication flows and measure latency.

You can run it with the dedicated driver `bin/connect-mirror-maker.sh` and a properties file, or deploy the connectors into an existing Connect cluster.

```properties title="mm2.properties (active-passive, us-east to us-west)"
clusters = us-east, us-west
us-east.bootstrap.servers = east-kafka:9092
us-west.bootstrap.servers = west-kafka:9092

us-east->us-west.enabled = true
us-east->us-west.topics = orders.*, payments.*
us-east->us-west.groups = .*

# Keep translated consumer offsets in the target cluster's __consumer_offsets
us-east->us-west.sync.group.offsets.enabled = true
replication.factor = 3
```

### Topic naming and loops

With the default **DefaultReplicationPolicy**, a topic `orders` from cluster `us-east` appears on the target as `us-east.orders`. The prefix records where data came from and is what makes **active-active** setups safe: if `us-west` also replicates to `us-east`, MM2 knows not to send `us-east.orders` back to `us-east`, so records do not loop forever. Consumers that want all orders subscribe to both `orders` and `us-east.orders`, for example with a pattern.

**IdentityReplicationPolicy** (Kafka 3.0+) keeps the original names, which is convenient for one-way migration or simple disaster recovery, but it cannot detect loops, so it must not be used for bidirectional replication.

### Offset translation and failover

Because the target assigns its own offsets, offset 5,000 in `orders` on the source is not offset 5,000 in `us-east.orders` on the target: topics on the source may have had records deleted before mirroring started, and transactions' control records are not copied. A consumer group failing over to the target cannot reuse its committed offsets directly.

The checkpoint connector solves this. It records, for each group and partition, the source offset and the corresponding target offset, in a topic such as `us-east.checkpoints.internal` on the target. With `sync.group.offsets.enabled=true` (Kafka 2.7+), MM2 also writes the translated offsets into the target's consumer group offsets periodically (for groups not active on the target). On failover, consumers start against the target and resume close to where they stopped. "Close" is the honest word: checkpoints are periodic and replication is asynchronous, so some records are reprocessed and, if the source died abruptly, the most recent unreplicated records are missing. The **recovery point objective (RPO)** is therefore above zero, typically seconds, and consumers must be idempotent ([[c11-idempotent-consumers]]).

### Limits and alternatives

MM2 does not preserve offsets, does not make cross-cluster writes atomic, and adds operational weight (a Connect cluster to run and monitor). Ordering is preserved per partition as long as partition counts match, since MM2 maps source partition *n* to target partition *n*. The original MirrorMaker 1 was deprecated and removed in Kafka 4.0. Commercial alternatives include Confluent Replicator and **Cluster Linking**, which replicates at the broker level and keeps offsets identical; managed services offer their own equivalents. Stretched clusters, one cluster spanning several data centres, avoid replication altogether but need low inter-site latency, as every `acks=all` write waits on a remote replica.

## In real systems

Operators use these internals daily. Disk sizing is retention times write rate times replication factor, plus headroom for the active segment and for segments waiting to be deleted. A broker's memory is mostly page cache, so dashboards pair consumer lag with disk read throughput. Topic settings like `segment.ms` are tuned for low-volume topics with short retention so data actually expires. Controller metrics such as `ActiveControllerCount` (exactly one across the cluster) and metadata log lag are alerting basics. Disaster recovery plans document which consumer groups fail over, which topics are mirrored, and how producers are pointed at the standby cluster.

## Trade-offs and alternatives

Kafka's storage design trades features for throughput. Append-only segments make writes and cleanup cheap, but in-place updates and per-record deletion do not exist; compaction is the closest approximation. Relying on the page cache keeps heaps small and reads fast, but makes performance depend on memory left free by other processes and on consumers keeping up. Skipping `fsync` gives high write throughput at the cost of depending on replication for durability. KRaft simplifies operations and speeds failover but requires a correctly sized controller quorum. Tiered storage (KIP-405, production-ready in Kafka 3.9) moves closed segments to object storage, extending retention without growing local disks, at the cost of slower reads of old data.

## Common mistakes

- **Expecting `retention.ms` to be exact.** Retention removes closed segments only; lower `segment.ms` for small topics with short retention.
- **Giving the broker a huge heap.** It steals memory from the page cache and lengthens GC pauses. Keep the heap modest.
- **Assuming zero-copy always applies.** TLS, down-conversion and broker-side recompression all bring data into the JVM.
- **Running an even number of KRaft controllers.** Four controllers tolerate one failure, the same as three, with more traffic. Use three or five.
- **Reusing committed offsets after a cross-cluster failover.** Offsets differ between clusters; use MM2 checkpoints and synced group offsets.
- **Using IdentityReplicationPolicy for active-active replication.** Without the cluster prefix MM2 cannot stop loops.

## Interview perspective

**"Why is Kafka fast?"** Sequential appends to segment files, batching and compression end to end, the page cache serving recent data from RAM, and zero-copy `sendfile` for fetches. A strong answer adds the conditions: consumers must keep up, and TLS removes zero-copy.

**"How does a broker find offset N?"** Floor lookup of the segment by base offset, binary search in the memory-mapped sparse index, short forward scan of the log. Follow-up: why sparse? It keeps indexes small enough to stay in memory.

**"What did KRaft change?"** Metadata moved from ZooKeeper into a Raft-replicated log inside Kafka, with a dedicated controller quorum; brokers fetch metadata instead of being pushed it; controller failover no longer requires reloading all metadata. Mention that Kafka 4.0 removed ZooKeeper.

**"Design multi-region disaster recovery."** Active-passive with MM2, translated consumer offsets, idempotent consumers, a documented RPO of seconds, and a runbook for switching producers.

> [!INTERVIEW] Precision about durability
> Saying "Kafka writes to disk so it never loses data" is a weak answer. The strong version: an acknowledged write with `acks=all` sits in the page cache of every in-sync replica; Kafka does not `fsync` per write by default, so durability rests on replication across brokers.

## Practice

1. A partition has segments with base offsets 0, 500000 and 1200000. Which segment holds offset 1199999? Which file names do the three `.log` files have?
2. A topic receives 10 records an hour with `retention.ms` = 1 hour and default segment settings. Roughly how long might a record stay on disk? Which setting would you change?
3. A broker has 128 GiB of RAM and runs with a 64 GiB heap. Explain two ways this hurts performance.
4. Your consumer group fails over from cluster A to B, mirrored by MM2 with default settings, and processes some events twice. Is this a bug? What would you check?

```quiz
Q: Why does a low-traffic topic with retention.ms of one hour sometimes keep data for days?
- [ ] Retention only runs once per day
- [x] Retention deletes only closed segments, and the active segment may not roll for up to segment.ms
- [ ] The page cache keeps a copy of deleted data
- [ ] Followers ignore retention settings
> Retention removes whole segments once their newest record is older than retention.ms, and never the active segment. With 1 GiB segments and few writes, rolling is driven by segment.ms (default 7 days). The retention check itself runs every few minutes, so the first option is wrong.
```

```quiz
Q: In which situation can a Kafka broker NOT use zero-copy sendfile to serve a fetch?
- [ ] The consumer is in a consumer group
- [ ] The topic has more than one partition
- [x] The listener uses TLS encryption
- [ ] The data was compressed by the producer
> TLS encryption happens in user space, so the bytes must be read into the JVM to be encrypted. Producer-side compression is fine: the broker sends compressed batches as they are and the consumer decompresses them.
```

```quiz
Q: In KRaft mode, how do brokers learn about metadata changes such as a new partition leader?
- [ ] The controller pushes each change to every broker over RPC
- [x] Brokers fetch the replicated metadata log from the controller quorum and apply its records
- [ ] Brokers poll ZooKeeper watches
- [ ] Clients tell brokers about leader changes
> KRaft stores metadata as the __cluster_metadata log; brokers act like followers fetching it. Pushing updates by RPC was the ZooKeeper-era design, and ZooKeeper is not used at all in KRaft.
```

## Quick revision {#quick-revision}

- Partition = directory of segments; files named by 20-digit base offset: `.log`, `.index`, `.timeindex`, `.snapshot`, optional `.txnindex`.
- Only the active segment is written; roll on `segment.bytes` (1 GiB), `segment.ms` (7 days) or full index.
- Retention and compaction act on closed segments only.
- Offset index: sparse (every ~4096 bytes), 8-byte entries (relative offset + position), memory-mapped. Lookup = floor segment, binary search index, scan forward.
- Time index: timestamp to offset, used by `offsetsForTimes` and reset-to-datetime.
- Small heap, big page cache; recent data is served from RAM; lagging consumers cause disk reads.
- No `fsync` per write by default; durability from `acks=all` replication.
- Zero-copy via `sendfile`/`transferTo`; not with TLS, down-conversion or broker recompression.
- Controller: membership, leader election, ISR, topic and config changes; one active.
- KRaft: Raft quorum of controllers, `__cluster_metadata` log, brokers fetch; 3 or 5 controllers; ZooKeeper removed in Kafka 4.0.
- MM2 on Connect: source, checkpoint, heartbeat connectors; asynchronous; offsets differ; checkpoints translate group offsets; default policy prefixes topic names to prevent loops.

## Key takeaways {#key-takeaways}

- A partition is a series of immutable segment files; this makes appends and cleanup cheap and explains why retention is approximate.
- Sparse, memory-mapped indexes let a broker find any offset with two logarithmic lookups and a short scan.
- Kafka's speed comes from sequential I/O, the operating system's page cache and zero-copy transfer, and each has conditions under which it stops helping.
- The controller owns metadata; KRaft keeps it in a Raft-replicated log inside Kafka and is the only mode in Kafka 4.x.
- Cross-cluster replication with MirrorMaker 2 is asynchronous and changes offsets, so failover needs checkpoint translation and idempotent consumers.
