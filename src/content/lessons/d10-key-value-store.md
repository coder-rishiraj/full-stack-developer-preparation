---
summary: Design a distributed key-value store that holds terabytes across dozens of machines, stays writable when machines fail, and lets each application choose how consistent its reads must be. The lesson covers requirements, estimates, API and architecture, then goes deep on partitioning and replication with consistent hashing, on quorums, versions and conflict resolution, and on the log-structured storage engine inside each node, with runnable simulations of all three.
difficulty: advanced
minutes: 120
objectives:
  - Gather requirements for a distributed key-value store and estimate its storage, throughput and node count from stated assumptions
  - Explain how consistent hashing with virtual nodes partitions keys and how preference lists place replicas, and compute how many keys move when a node joins
  - Choose quorum sizes (N, R, W) for a workload and explain what R + W > N does and does not guarantee
  - Detect concurrent writes with vector clocks and choose a conflict-resolution strategy (last-write-wins, siblings, CRDTs) with its trade-offs
  - Trace a write and a read through a log-structured storage engine (WAL, memtable, SSTables, Bloom filters, compaction) and explain its amplification costs
---

## Introduction

Many systems need to remember a value for a key and give it back fast: a shopping cart for a user id, a session for a token, a profile for a user, a feature flag for a name. When the data fits on one machine, a hash map in memory or a single database table does the job. When it is terabytes, when it must survive machines failing every day, and when it must answer hundreds of thousands of requests per second from several data centres, one machine is not enough. A **distributed key-value store** spreads the keys over many machines, keeps several copies of each, and still offers the simple interface: `put(key, value)` and `get(key)`.

An everyday picture: a library with millions of books spread over many branches. A rule decides which branch holds each title (partitioning), each title is kept at three branches so a closed branch does not make it unavailable (replication), and when two branches receive different corrections to the same book while they cannot talk to each other, someone must decide which correction wins (conflict resolution). Inside each branch, new books go into a returns trolley and are shelved in batches rather than one at a time (the storage engine). The analogy stops at speed: a key-value store does all of this in a few milliseconds per request.

This is the design that Amazon's 2007 Dynamo paper made famous and that Cassandra, Riak and ScyllaDB follow closely. It is also an interview favourite, because it brings together almost every distributed-systems idea from Track D: partitioning, replication, quorums, versioning, failure detection and storage engines. The lesson follows the fixed D10 structure, and its three deep dives are the three nested concepts.

## Before you start

- [[d4-consistent-hashing]] and [[d4-virtual-nodes]] introduce the hashing scheme used for placement.
- [[d4-replication]] and [[d4-quorums]] cover copying data and the quorum idea; this lesson applies both.
- [[d4-cap]] and [[d4-pacelc]] give the vocabulary for "available during partitions" versus "consistent".
- [[d4-logical-clocks]] and [[d4-conflict-resolution]] explain version vectors and merge strategies in general.
- [[d5-key-value]] describes key-value stores as a data model; [[d5-bloom-filter]] explains the filter used on the read path.
- [[d8-storage]] and [[d8-replication-overhead]] give the estimation habits used below.

## Requirements

### Functional requirements

1. `put(key, value)` stores a value up to about 1 MB; keys are strings up to a few hundred bytes.
2. `get(key)` returns the value, or every conflicting value if concurrent writes happened (with a context the client sends back on the next write).
3. `delete(key)` removes the key.
4. Per-request **tunable consistency**: a caller can ask for a fast read that may be slightly stale, or a quorum read that sees every acknowledged quorum write.
5. Optional time-to-live (TTL) per key.

Out of scope unless asked: range scans and secondary indexes (they push the design towards ordered partitioning), and multi-key transactions (they need a coordination protocol, see [[d4-distributed-transactions]]).

### Non-functional requirements

| Requirement | Target | Consequence for the design |
|---|---|---|
| Scale | Tens of terabytes, billions of keys, grows without downtime | Partition across many nodes; add nodes without moving most data |
| Latency | p99 under 10 ms for reads and writes in-region | No cross-region work on the request path; fast local storage engine |
| Availability | Writes accepted even when some replicas are down ("always writable") | Leaderless replication, sloppy quorums, conflict detection |
| Durability | No acknowledged write lost if one machine or one zone fails | Three replicas in different zones; write-ahead log on each |
| Consistency | Tunable per request; eventual by default | Quorum parameters N, R, W; anti-entropy repair |
| Operations | Machines fail daily; no manual intervention for single failures | Gossip membership, failure detection, automatic repair |

The availability row is the defining choice. A shopping cart that refuses to accept "add to cart" because one replica is unreachable loses money; a cart that occasionally shows an item the user removed is a smaller problem. That preference for availability over strict consistency during failures is what makes the design leaderless. A store that preferred consistency would instead put a consensus leader per partition, which is discussed under trade-offs.

## Scale estimates

Assumptions:

- 2 billion keys, average value 1 KB, average key 50 bytes.
- Peak 400,000 reads per second and 100,000 writes per second (a 4:1 read-to-write ratio).
- Replication factor N = 3, quorums R = 2 and W = 2.
- Each node has 4 TB of NVMe disk, and can serve about 40,000 local storage operations per second within the latency target.

**Raw data.** 2 × 10⁹ × (1 KB + 50 B) ≈ **2.1 TB**.

**Replicated.** × 3 = 6.3 TB.

**Storage engine overhead.** A log-structured engine keeps old versions and tombstones until compaction, plus indexes and Bloom filters. Budget 1.5× for this space amplification: about **9.5 TB**. Keep disks under about 60% full so compaction has room to write new files before deleting old ones: 9.5 / 0.6 ≈ 16 TB of disk, or **4 nodes by storage**.

**Throughput.** Every write goes to all 3 replicas (W = 2 only decides when to acknowledge): 100,000 × 3 = 300,000 replica writes per second. Every quorum read touches R = 2 replicas: 400,000 × 2 = 800,000 replica reads per second. Total about **1.1 million local operations per second**. At 40,000 per node, that needs about 28 nodes; with 30% headroom for failures and compaction, **about 40 nodes**.

**Network.** Reads return 1 KB each: 400,000 × 1 KB × 2 replicas ≈ 0.8 GB/s across the cluster; writes 100,000 × 1 KB × 3 = 0.3 GB/s. Spread over 40 nodes, about 30 MB/s each, comfortable for 10 Gbit/s interfaces.

**Conclusion.** Throughput sets the node count (about 40), not storage (4). That changes the hardware choice: smaller disks and more nodes, or relaxing reads to R = 1 for data that tolerates staleness, which cuts replica reads in half.

## API

```http
PUT /v1/kv/cart:42
X-Consistency: quorum
X-Context: eyJBIjozfQ==          # opaque version context from the last read, if any
Content-Type: application/octet-stream

<bytes>

201 Created
X-Context: eyJBIjo0fQ==
```

```http
GET /v1/kv/cart:42
X-Consistency: one | quorum | all

200 OK                       # one current version
X-Context: eyJBIjo0fQ==

300 Multiple Choices         # concurrent versions (siblings) the client must merge
X-Context: eyJBIjo0LCJCIjoxfQ==
Content-Type: multipart/mixed; ...
```

```http
DELETE /v1/kv/cart:42
X-Context: eyJBIjo0fQ==
204 No Content
```

The **context** is an opaque, encoded version (a vector clock, explained in the consistency section). Returning it on reads and requiring it on writes is how the store learns which versions the client had seen, so it can tell an update from a concurrent overwrite. Most client libraries hide it. Language SDKs usually speak a binary protocol rather than HTTP; the HTTP form is shown because it makes each field visible.

## Data model

Inside the store, a record is:

| Field | Size | Purpose |
|---|---|---|
| key | up to 256 B | Partition and lookup |
| value | up to 1 MB | Opaque bytes |
| version | tens of bytes | Vector clock, or a timestamp for last-write-wins |
| tombstone flag | 1 bit | Marks a delete until it is safe to forget |
| expiry | 8 B | Optional TTL |

Cluster metadata is separate: the **ring** (which virtual nodes each physical node owns), node status, and schema such as replication factor per keyspace. It is small and every node keeps a full copy, spread by gossip.

## High-level design

```mermaid title="Leaderless key-value store: any node can coordinate"
flowchart LR
  C[Client library] --> N1[Node A as coordinator]
  N1 -->|replica 1| N1S[(A storage)]
  N1 -->|replica 2| N2[Node B]
  N1 -->|replica 3| N3[Node C]
  N2 --> N2S[(B storage)]
  N3 --> N3S[(C storage)]
  N1 -.gossip.- N2
  N2 -.gossip.- N3
  N3 -.gossip.- N4[Node D]
  N4 -.hints for down replicas.- N1
```

Notice that there is no leader and no separate metadata service on the request path. The client (or any node it reaches) hashes the key, finds the key's three replicas on the ring, and the **coordinator** sends the request to all three in parallel. Gossip keeps every node's view of the ring and of node health up to date. Node D, outside this key's replica set, can hold **hints** for a replica that is down.

A write, step by step:

1. The client library hashes `cart:42`, looks up the ring, and sends the write to a node in the key's preference list, say A.
2. A, as coordinator, creates the new version (increments its entry in the vector clock from the client's context).
3. A writes locally and sends the write to B and C in parallel.
4. Each replica appends to its write-ahead log, updates its memtable, and acknowledges.
5. When W = 2 acknowledgements arrive (A's own and the fastest of B or C), A replies success. The third replica's write continues in the background.

A read:

1. The coordinator sends the read to all three replicas (or to R of them, with the rest on standby).
2. When R = 2 reply, it compares their versions. If one dominates, it returns that; if they are concurrent, it returns all of them as siblings.
3. If a replica returned an older version, the coordinator writes the newest one back to it (**read repair**).

Components and why each exists:

| Component | Why it exists |
|---|---|
| Client library with ring cache | Sends requests straight to a replica, avoiding an extra hop |
| Coordinator logic (in every node) | Fans out to replicas and counts quorums; any node can do it, so there is no single point of failure |
| Gossip membership | Spreads ring changes and health without a central registry ([[d4-gossip]]) |
| Failure detector | Decides when a peer is probably down, so writes use stand-ins |
| Hinted handoff | Keeps writes flowing while a replica is down, then delivers them when it returns |
| Anti-entropy with Merkle trees | Finds and repairs differences between replicas that reads never touched |
| Storage engine (LSM) | Fast durable writes and reasonable reads on each node |

## Partitioning and replication {#d10-kv-partition-replication}

**Partitioning** decides which machine is responsible for each key; **replication** decides which other machines hold copies. Together they answer the first question every request asks: "where does this key live?" A good scheme spreads keys and load evenly, lets the cluster add or remove machines while moving as little data as possible, and puts copies where a single failure cannot take them all.

### Why not hash modulo the node count

The first idea is `node = hash(key) % numberOfNodes`. It spreads keys evenly, but when the cluster grows from 5 to 6 nodes, almost every key's result changes, so almost every key must move. On a 10 TB cluster, adding one node would copy most of the 10 TB across the network. That is why stores use **consistent hashing**.

### Consistent hashing with virtual nodes

Picture the output range of a hash function as a circle (a **ring**). Each node is placed at a point on the ring by hashing its name. A key is hashed to a point and belongs to the first node found walking clockwise from it. When a new node joins, it takes over only the keys between its position and its predecessor's; every other key stays where it was. On average, adding the k-th node moves about 1/k of the keys.

With one point per node, the arcs between points are uneven, so some nodes own far more keys than others. The fix is **virtual nodes** (vnodes): each physical node is placed at many points (say 100 or 256), so its total share is the sum of many small arcs, and the sums even out. Vnodes have two more benefits. A more powerful machine can take more vnodes, so capacity is proportional. And when a node fails, its many small arcs are inherited by many different nodes, so the recovery load spreads across the cluster instead of landing on one neighbour.

### Replicas: the preference list

To store N copies, walk clockwise from the key's position and take the first N **distinct physical nodes** (skipping further vnodes of a node already chosen). That ordered list is the key's **preference list**. The first is often called the key's home, but in a leaderless design any of them can coordinate. In production the walk also skips nodes in the same rack or availability zone as one already chosen, so the three copies are in three zones; a zone failure then costs at most one replica.

### Hands-on: a ring with and without virtual nodes

The program hashes 100,000 keys onto a ring of 5 nodes, counts how many keys each node owns, adds a sixth node, and counts how many keys move. It then compares with modulo placement and prints three keys' preference lists.

```js title="ring.js"
// Consistent hashing with virtual nodes, and replication to the next N distinct nodes.
function fnv1a(str) {                        // 32-bit FNV-1a, then a mixing step
  let h = 0x811c9dc5;
  for (let i = 0; i < str.length; i++) {
    h ^= str.charCodeAt(i);
    h = Math.imul(h, 0x01000193) >>> 0;
  }
  // Final mixing step (from MurmurHash3) so similar strings land far apart.
  h ^= h >>> 16; h = Math.imul(h, 0x85ebca6b);
  h ^= h >>> 13; h = Math.imul(h, 0xc2b2ae35);
  h ^= h >>> 16;
  return h >>> 0;
}

class Ring {
  constructor(nodes, vnodes) {
    this.vnodes = vnodes;
    this.points = [];                          // sorted [position, node]
    nodes.forEach((n) => this.add(n));
  }
  add(node) {
    for (let v = 0; v < this.vnodes; v++) this.points.push([fnv1a(`${node}#${v}`), node]);
    this.points.sort((a, b) => a[0] - b[0]);
  }
  // Walk clockwise from the key's position, collecting N distinct physical nodes.
  preferenceList(key, n) {
    const h = fnv1a(key);
    let i = this.points.findIndex((p) => p[0] >= h);
    if (i === -1) i = 0;
    const out = [];
    for (let step = 0; out.length < n && step < this.points.length; step++) {
      const node = this.points[(i + step) % this.points.length][1];
      if (!out.includes(node)) out.push(node);
    }
    return out;
  }
}

const keys = Array.from({ length: 100_000 }, (_, i) => `user:${i}`);

function experiment(vnodes) {
  const nodes = ['A', 'B', 'C', 'D', 'E'];
  const ring = new Ring(nodes, vnodes);
  const before = new Map(keys.map((k) => [k, ring.preferenceList(k, 1)[0]]));
  const load = {};
  for (const owner of before.values()) load[owner] = (load[owner] ?? 0) + 1;
  const counts = Object.values(load);
  const spread = (Math.max(...counts) / Math.min(...counts)).toFixed(2);

  ring.add('F');                               // add a sixth node
  let moved = 0, movedToF = 0;
  for (const k of keys) {
    const now = ring.preferenceList(k, 1)[0];
    if (now !== before.get(k)) { moved++; if (now === 'F') movedToF++; }
  }
  console.log(`vnodes=${String(vnodes).padStart(3)}  primary keys per node: ` +
    nodes.map((n) => `${n}=${load[n]}`).join(' ') + `  max/min=${spread}`);
  console.log(`            add F: ${moved} keys moved (${(100 * moved / keys.length).toFixed(1)}%),` +
    ` all of them to F: ${moved === movedToF}`);
}
experiment(1);
experiment(100);

// Modulo placement for comparison: node = hash % count
let movedMod = 0;
for (const k of keys) if (fnv1a(k) % 5 !== fnv1a(k) % 6) movedMod++;
console.log(`hash mod N, 5 -> 6 nodes: ${movedMod} keys moved (${(100 * movedMod / keys.length).toFixed(1)}%)`);

const ring = new Ring(['A', 'B', 'C', 'D', 'E'], 100);
for (const k of ['user:7', 'cart:99', 'session:abc'])
  console.log(`preference list for ${k.padEnd(11)} = ${ring.preferenceList(k, 3).join(', ')}`);
```

```output
vnodes=  1  primary keys per node: A=24932 B=15272 C=47119 D=5202 E=7475  max/min=9.06
            add F: 1821 keys moved (1.8%), all of them to F: true
vnodes=100  primary keys per node: A=19938 B=19952 C=17016 D=17689 E=25405  max/min=1.49
            add F: 20064 keys moved (20.1%), all of them to F: true
hash mod N, 5 -> 6 nodes: 83487 keys moved (83.5%)
preference list for user:7      = B, C, A
preference list for cart:99     = D, A, E
preference list for session:abc = A, B, C
```

With **one point per node**, ownership is wildly uneven: C owns 47% of keys and D 5%, a ratio of 9 to 1. Adding F moved only 1.8% of keys, which sounds good but is the same problem: F landed on a tiny arc and took almost nothing, so the new machine is nearly idle. With **100 virtual nodes**, the most loaded node holds 1.5 times the least loaded, and adding F moved 20% of the keys, close to the ideal 1/6 ≈ 16.7% for a sixth node; every moved key went to F, none moved between old nodes. **Modulo placement** moved 83.5% of keys for the same change. The preference lists show three distinct nodes per key, in ring order.

The remaining imbalance at 100 vnodes (1.49) is why production systems use more vnodes per node, or assign ring positions deliberately rather than by hashing, to get within a few percent.

### Adding and removing nodes

When node F joins, it announces itself by gossip, takes its ring positions, and **streams** the data for its new ranges from the nodes that owned them, while those nodes keep serving. Only when streaming is complete does F start answering reads for those ranges; writes during streaming go to both old and new owners so nothing is missed. Removal is the reverse: a node that is decommissioned streams its ranges to their new owners first. A node that dies without warning is different: its ranges are temporarily under-replicated, and repair rebuilds the missing copies from the surviving replicas.

### Partitioning choices

| Scheme | Even spread | Data moved on resize | Range scans | Choose when |
|---|---|---|---|---|
| Hash mod N | Good | Almost all | No | Never for a store that grows |
| Consistent hashing with vnodes | Good with many vnodes | About 1/n per added node | No | Point lookups by key, leaderless stores |
| Fixed number of hash partitions (for example 1,024 partitions, assigned to nodes by a table) | Good | Whole partitions move; a table tracks owners | No | You want explicit control and a metadata service is acceptable |
| Range partitioning (split by key ranges, ranges split when large) | Depends on keys; hot ranges possible | Ranges split and move | Yes | Range queries matter (time series, ordered keys) |

Range partitioning ([[d4-range-hash-partitioning]]) is the choice of Bigtable-style and NewSQL stores, usually with a leader per range; hash partitioning is the Dynamo-style choice. Hot keys are a problem for both, covered in [[d4-hot-partitions]].

```quiz
Q: A cluster of 9 nodes uses consistent hashing with 256 virtual nodes per node. A tenth node is added with the same number of virtual nodes. Roughly what fraction of keys move, and where do they go?
- [ ] About 90%, spread among all nodes
- [ ] About 50%, half to the new node and half between old nodes
- [x] About 10%, all of them to the new node
- [ ] None until the operator runs a rebalance
> With consistent hashing, a new node takes over only the arcs just before its own points, so keys move only to the new node. Its fair share of 10 nodes is 1/10, and with many virtual nodes its actual share is close to that. Hash-mod-N placement is what would move about 90%. Keys between old nodes never move, because their positions and the old nodes' points did not change.
```

## Consistency, quorums and conflict resolution {#d10-kv-consistency}

With three copies of each key and no leader, two questions arise on every request: how many replicas must confirm a write before it counts, and how many must answer a read before the result can be trusted? And when copies disagree, which value is right? **Quorums** answer the first two with three numbers, N, W and R. **Versioning and conflict resolution** answer the third. This section explains both, shows them running, and is precise about what the guarantees are and are not.

### N, W and R

- **N** is the number of replicas per key (the preference list length), usually 3.
- **W** is how many replicas must acknowledge a write before the coordinator reports success.
- **R** is how many replicas must answer a read before the coordinator returns a result.

If **R + W > N**, every read quorum overlaps every write quorum in at least one replica. With N = 3, W = 2, R = 2: any two replicas that acknowledged a write and any two that answer a read share at least one node, so the read sees the write (as long as the same three replicas are involved). That overlap is the core of quorum consistency.

| N, W, R | Read sees latest quorum write? | Tolerates for writes | Tolerates for reads | Typical use |
|---|---|---|---|---|
| 3, 2, 2 | Yes (overlap) | 1 replica down | 1 replica down | Balanced default |
| 3, 3, 1 | Yes | 0 down | 2 down | Read-heavy, writes rare and can fail |
| 3, 1, 3 | Yes | 2 down | 0 down | Write-heavy, reads can wait |
| 3, 1, 1 | No, may be stale | 2 down | 2 down | Lowest latency; caches, metrics, data that tolerates staleness |

Latency follows the quorum size: a coordinator waits for the W-th or R-th fastest replica, so a larger quorum waits for a slower one. With replicas in three zones, W = 2 waits for the nearer of the two remote zones, which is why quorum writes stay fast even with cross-zone replicas.

### What R + W > N does not guarantee

Quorum overlap is a useful property, but it is not the same as **linearizability** ([[d4-linearizability-serializability]]), where every read returns the most recent completed write. Several things break the stronger guarantee:

1. **Sloppy quorums.** When a replica is down, a stand-in node accepts the write (below). The write quorum and a later read quorum may then not overlap, because the stand-in is not in the read quorum.
2. **Concurrent writes.** Two writes arriving at replicas in different orders leave the replicas disagreeing; which value a read sees depends on how conflicts are resolved.
3. **Partially failed writes.** If a write reached one replica but not W, the client is told it failed, yet the one replica keeps it, and later reads may or may not return it.
4. **A read concurrent with a write** may see the new value on one replica and the old on another; a following read may see the old value again unless read repair completed.

So say "quorum reads see the latest **acknowledged** quorum write, in the absence of sloppy quorums", and reach for a consensus-based design when the application truly needs linearizable reads (a lock, a uniqueness check).

### Versions and concurrent writes

To know which of two values is newer, each value carries a **version**. Two approaches:

- **Timestamps with last-write-wins (LWW).** Each write carries a wall-clock timestamp; the higher one wins. Simple and constant-size, but clocks on different machines disagree by milliseconds or more, so a write that happened later in real time can lose to an earlier one from a machine whose clock runs fast, and the losing write vanishes without anyone being told. Concurrent writes are not detected; one is silently discarded.
- **Vector clocks** (more precisely, version vectors). Each version carries a map of `{node: counter}`. A coordinator increments its own entry when it creates a version from a client's context. Version X **descends from** Y if every counter in X is at least Y's; then X replaces Y. If neither descends from the other, they are **concurrent**: both are kept as **siblings** and returned to the client, which merges them and writes back with a context covering both.

### Hands-on: quorums, hinted handoff, read repair and siblings

The simulation has four nodes A, B, C, D. Keys live on A, B, C (N = 3); D is a spare that can hold hints. It shows a normal quorum write, a write while C is down (with a hint stored on D), delivery of the hint when C returns, two concurrent writes producing siblings, the application merging them, and a weak configuration with R + W ≤ N missing a write.

```js title="quorum.js"
// Leaderless replication with N = 3 replicas, write quorum W and read quorum R.
// Versions are vector clocks: { coordinatorNode: counter }.
const compare = (a, b) => {                    // 'before', 'after', 'equal' or 'concurrent'
  let less = false, more = false;
  for (const k of new Set([...Object.keys(a), ...Object.keys(b)])) {
    const x = a[k] ?? 0, y = b[k] ?? 0;
    if (x < y) less = true;
    if (x > y) more = true;
  }
  return less && more ? 'concurrent' : less ? 'before' : more ? 'after' : 'equal';
};
const show = (vs) => vs.map((v) => `${v.value}${JSON.stringify(v.clock)}`).join(' | ') || '(none)';

class Replica {
  constructor(name) { this.name = name; this.up = true; this.store = new Map(); this.hints = []; }
  // Keep only versions not dominated by the incoming one; drop it if it is already dominated.
  put(key, version) {
    const kept = (this.store.get(key) ?? []).filter((v) => compare(v.clock, version.clock) !== 'before');
    if (!kept.some((v) => ['after', 'equal'].includes(compare(v.clock, version.clock)))) kept.push(version);
    this.store.set(key, kept);
  }
  get(key) { return this.store.get(key) ?? []; }
}

class Cluster {
  constructor(n, w, r) {
    this.n = n; this.w = w; this.r = r;
    this.nodes = ['A', 'B', 'C', 'D'].map((x) => new Replica(x));
  }
  home(key) { return this.nodes.slice(0, this.n); }          // preference list: A, B, C
  write(key, value, context, coordinator) {
    const clock = { ...(context ?? {}) };
    clock[coordinator] = (clock[coordinator] ?? 0) + 1;
    const version = { value, clock };
    let acks = 0;
    const spare = this.nodes.slice(this.n);                   // D can stand in (sloppy quorum)
    for (const node of this.home(key)) {
      if (node.up) { node.put(key, version); acks++; }
      else {
        const stand = spare.find((s) => s.up);
        if (stand) { stand.hints.push({ for: node, key, version }); acks++; }
      }
    }
    return `write ${value} by ${coordinator}: ${acks >= this.w ? 'OK' : 'FAILED'} (${acks} acks, W=${this.w})`;
  }
  read(key) {
    const replies = this.home(key).filter((n) => n.up).slice(0, this.r);
    if (replies.length < this.r) return { ok: false, versions: [] };
    let merged = [];
    for (const n of replies) for (const v of n.get(key)) {
      if (merged.some((m) => ['after', 'equal'].includes(compare(m.clock, v.clock)))) continue;
      merged = merged.filter((m) => compare(m.clock, v.clock) !== 'before');
      merged.push(v);
    }
    // Read repair: push the merged result to any replica that answered with something older.
    for (const n of replies) for (const v of merged) n.put(key, v);
    return { ok: true, versions: merged };
  }
  handoff() {
    for (const spare of this.nodes) {
      spare.hints = spare.hints.filter((h) => {
        if (!h.for.up) return true;
        h.for.put(h.key, h.version);
        return false;
      });
    }
  }
  dump(key) { return this.nodes.map((n) => `${n.name}${n.up ? '' : '(down)'}: ${show(n.get(key))}`).join('\n  '); }
}

const c = new Cluster(3, 2, 2);
console.log('N=3 W=2 R=2');
console.log(c.write('cart', '[book]', null, 'A'));
let ctx = c.read('cart').versions[0].clock;

console.log('\nC goes down; a write lands on A, B and a hint on D');
c.nodes[2].up = false;
console.log(c.write('cart', '[book,pen]', ctx, 'A'));
console.log('  ' + c.dump('cart'));
console.log(`  D holds ${c.nodes[3].hints.length} hint for C`);

console.log('\nC recovers; hinted handoff delivers the missed write');
c.nodes[2].up = true;
c.handoff();
console.log('  ' + c.dump('cart'));

console.log('\nTwo clients both read version {A:2} and write without seeing each other');
ctx = c.read('cart').versions[0].clock;
console.log(c.write('cart', '[book,pen,mug]', ctx, 'A'));
console.log(c.write('cart', '[book]', ctx, 'B'));
const r = c.read('cart');
console.log(`  read returns ${r.versions.length} siblings: ${show(r.versions)}`);

// The application merges siblings (for a cart: union of items) and writes with the merged context.
const merged = { ...r.versions[0].clock };
for (const v of r.versions) for (const [k, x] of Object.entries(v.clock)) merged[k] = Math.max(merged[k] ?? 0, x);
console.log(c.write('cart', '[book,pen,mug]', merged, 'A'));
console.log(`  read after merge: ${show(c.read('cart').versions)}`);

console.log('\nWith R + W <= N, a read can miss the latest write');
const weak = new Cluster(3, 1, 1);
weak.nodes[1].up = false; weak.nodes[2].up = false; weak.nodes[3].up = false; // only A is up
console.log(weak.write('k', 'v2', null, 'A'));
weak.nodes[1].up = true; weak.nodes[2].up = true; weak.nodes[0].up = false;
// A fails before any repair copies v2 to B or C
console.log(`  read with R=1 from B: ${show(weak.read('k').versions)}`);
```

```output
N=3 W=2 R=2
write [book] by A: OK (3 acks, W=2)

C goes down; a write lands on A, B and a hint on D
write [book,pen] by A: OK (3 acks, W=2)
  A: [book,pen]{"A":2}
  B: [book,pen]{"A":2}
  C(down): [book]{"A":1}
  D: (none)
  D holds 1 hint for C

C recovers; hinted handoff delivers the missed write
  A: [book,pen]{"A":2}
  B: [book,pen]{"A":2}
  C: [book,pen]{"A":2}
  D: (none)

Two clients both read version {A:2} and write without seeing each other
write [book,pen,mug] by A: OK (3 acks, W=2)
write [book] by B: OK (3 acks, W=2)
  read returns 2 siblings: [book,pen,mug]{"A":3} | [book]{"A":2,"B":1}
write [book,pen,mug] by A: OK (3 acks, W=2)
  read after merge: [book,pen,mug]{"A":4,"B":1}

With R + W <= N, a read can miss the latest write
write v2 by A: OK (1 acks, W=1)
  read with R=1 from B: (none)
```

Walk through it:

1. The first write reaches all three replicas with version `{A:1}`.
2. With C down, the second write still succeeds: A and B store it, and D accepts a **hint**, a copy tagged "for C". Counting the hint towards W is a **sloppy quorum**: the write is acknowledged by three nodes, but only two are real replicas. The store stays writable during the failure, at the cost of the overlap guarantee discussed earlier.
3. When C returns, D delivers the hint (**hinted handoff**), and all three replicas hold `[book,pen]{A:2}`.
4. Two clients read `{A:2}`. One adds a mug through coordinator A, producing `{A:3}`. The other removes the pen through coordinator B, producing `{A:2, B:1}`. Neither version's counters are all at least the other's, so they are **concurrent**, and the read returns both as siblings.
5. The application merges them. Here it takes the union of items, and writes `[book,pen,mug]` with a context covering both clocks; the new version `{A:4, B:1}` descends from both siblings, so they are replaced. Notice what the union did: the pen, which the second client removed, **came back**. That is the famous weakness of merging carts by union: removals can reappear. Correct merging needs to record removals too, which is what CRDTs do (below).
6. With W = 1, R = 1 (so R + W = 2, not more than N = 3), a write acknowledged only by A is invisible to a read from B. If A then fails before repair copies the value, the acknowledged write is unreadable, and lost entirely if A's disk is gone.

### Conflict-resolution strategies

| Strategy | How it works | Data loss? | Burden | Choose when |
|---|---|---|---|---|
| Last-write-wins by timestamp | Higher timestamp wins | Yes: concurrent writes and clock skew silently drop data | None for the app | Values are overwritten whole and occasional loss is acceptable (caches, sessions, latest location) |
| Siblings returned to the client | Store keeps concurrent versions; app merges on read | No, if the app merges correctly | App must write merge logic | Domain-specific merges (carts, documents) |
| CRDTs (conflict-free replicated data types) | Data types whose merge is built in and always converges: counters, sets with add and remove tags, maps | No, by construction | Choose the right type; metadata overhead | Counters, sets, flags, collaborative structures ([[d10-docs-ot-crdt]]) |
| Avoid conflicts: single writer per key | Route all writes for a key to one leader | No conflicts | Leader failover, less availability | Correctness needs one order (balances, uniqueness) |

Cassandra uses LWW per column with client or coordinator timestamps; the Dynamo paper describes siblings with vector clocks; Riak offered siblings and built-in CRDT types. Vector clocks grow with the number of coordinators that ever wrote a key; Dynamo bounded them by dropping the oldest entries past a size limit, accepting that a dropped entry could make a descendant look concurrent (a spurious sibling, not lost data).

### Repair: keeping replicas converged

Three mechanisms bring replicas back in line, each covering what the others miss:

- **Read repair** fixes keys that are read: the coordinator writes the newest version to replicas that returned older ones. Hot keys converge fast; cold keys may never be read.
- **Hinted handoff** delivers writes missed during short outages. Hints are kept for a bounded window (Cassandra's default is three hours); a node down longer than that needs full repair.
- **Anti-entropy** compares whole replicas in the background. Each node builds a **Merkle tree** per key range: leaves are hashes of key ranges, parents are hashes of children. Two replicas exchange root hashes; if equal, the range is identical; if not, they descend only into the differing children. Finding a handful of different keys among billions takes a few dozen hash exchanges instead of a full scan.

### Deletes and tombstones

A delete cannot remove the key immediately. If replica C missed the delete and later gossips or repairs with A, C's old value would look like data A lacks, and the deleted key would come back. So a delete writes a **tombstone**, a version saying "deleted", which wins over older values and is removed only after a **grace period** long enough for every replica to have received it (Cassandra's default `gc_grace_seconds` is ten days). A node offline longer than the grace period must be rebuilt rather than rejoin, or it can resurrect deleted data.

```quiz
Q: A user-session store uses N = 3, W = 1, R = 1 for speed. After a login, the next request sometimes finds no session, even though the write succeeded. Which change fixes this while keeping writes available when one replica is down?
- [ ] Increase N to 5 and keep W = 1, R = 1
- [x] Use W = 2, R = 2, so every read quorum overlaps every write quorum
- [ ] Use W = 3, R = 1, so every replica has the session before success
- [ ] Switch to last-write-wins timestamps
> With W = 1 and R = 1, the read can go to a replica the write has not reached yet; R + W = 2 is not greater than N = 3. W = 2, R = 2 gives overlap and still tolerates one replica down for both reads and writes. W = 3 also gives overlap but makes every write fail when any replica is down, giving up the availability requirement. More replicas with the same small quorums makes overlap less likely, not more. LWW decides between conflicting versions; it does not make a read find a write it never reached.
```

## WAL, memtable and SSTable concepts {#d10-kv-storage-engine}

Each node in the cluster needs a **storage engine**: the code that writes keys and values to local disk and reads them back. Most distributed key-value and wide-column stores (Bigtable, HBase, Cassandra, ScyllaDB, and RocksDB, which many others embed) use a **log-structured merge tree (LSM tree)**. Its idea: never update data in place. Turn every write into a sequential append, keep recent writes sorted in memory, and periodically write them out as immutable sorted files that are merged in the background. This section explains each piece and traces writes, reads, a crash and a compaction through a small working engine.

### Why not update in place

A B-tree, the structure behind most relational databases, finds a key's page on disk and rewrites that page. Each small write becomes a random read and write of a whole page, and on SSDs, random small writes also wear the device and trigger internal garbage collection. Under a write-heavy workload, those random writes become the bottleneck. An LSM tree replaces them with sequential writes, which disks and SSDs handle far faster, and pays for it later with background merging and with more places to look on reads.

### The pieces

1. **Write-ahead log (WAL)**, also called a commit log. Every write is first appended to a file on disk. If the machine crashes, the log is replayed on restart to rebuild what was in memory. The log is append-only, so writing to it is sequential.
2. **Memtable.** An in-memory sorted structure (often a skip list) holding the most recent writes. Reads check it first. Writes update it after the log append.
3. **SSTable** (sorted string table). When the memtable reaches a size limit (tens to hundreds of MB), it is written to disk as an immutable file with keys in sorted order, plus a small **index** (every few kilobytes, the key at the start of each block) and a **Bloom filter** over its keys. A new empty memtable takes its place, and the WAL segment covering the flushed data can be deleted.
4. **Bloom filter.** A compact bit array that answers "is this key in this file?" with either "definitely not" or "possibly yes". About 10 bits per key gives roughly a 1% false-positive rate. It lets a read skip most files without touching disk ([[d5-bloom-filter]]).
5. **Compaction.** Background merging of SSTables into fewer, larger ones, keeping only the newest version of each key and dropping tombstones that are old enough. Without it, the number of files (and so the cost of reads and the wasted space) grows forever.

### The read path

A read checks the memtable, then SSTables from newest to oldest, and stops at the first match, because newer files hold newer versions. For each SSTable, the Bloom filter is checked first; only if it says "possibly" does the engine binary-search the file's index and read one block (often from a block cache in memory). If the first match is a tombstone, the key is deleted.

```mermaid title="Write and read paths in an LSM storage engine"
flowchart TB
  W[Write] --> WAL["WAL: append to disk"]
  WAL --> MT["Memtable: sorted, in memory"]
  MT -->|full| FL["Flush to a new SSTable"]
  FL --> S0["SSTable newest"]
  S0 --> CP["Compaction merges files"]
  S1["SSTable older"] --> CP
  CP --> S2["Merged SSTable"]
  R[Read] --> MT
  R -->|"not in memtable"| BF{"Bloom filter: maybe here?"}
  BF -->|yes| S0
  BF -->|no| NEXT["Skip to next older file"]
```

Notice that the write path touches disk only with a sequential append, while the read path may consult several structures. That asymmetry is the LSM bargain.

### Hands-on: a miniature LSM engine

The engine below has a WAL (an array standing in for a file), a memtable that flushes after 3 entries, SSTables with 64-bit Bloom filters, tombstones, crash recovery and compaction.

```js title="lsm.js"
// A miniature LSM-tree storage engine: write-ahead log, memtable, immutable sorted
// tables (SSTables) with Bloom filters, tombstones, and compaction.
const TOMBSTONE = Symbol('deleted');

class Bloom {                                   // 64-bit filter with 3 hash functions
  constructor() { this.bits = 0n; }
  hashes(key) {
    let h1 = 2166136261, h2 = 5381;
    for (const ch of key) { h1 = Math.imul(h1 ^ ch.charCodeAt(0), 16777619) >>> 0; h2 = (h2 * 33 + ch.charCodeAt(0)) >>> 0; }
    return [0, 1, 2].map((i) => BigInt((h1 + i * h2) % 64));
  }
  add(key) { for (const b of this.hashes(key)) this.bits |= 1n << b; }
  mightContain(key) { return this.hashes(key).every((b) => (this.bits >> b) & 1n); }
}

class LSM {
  constructor(memtableLimit) {
    this.limit = memtableLimit;
    this.wal = [];                              // stands in for an append-only file on disk
    this.memtable = new Map();
    this.sstables = [];                         // newest first; each is sorted and immutable
    this.stats = { tablesRead: 0, bloomSkips: 0 };
  }
  put(key, value) {
    this.wal.push([key, value]);                // 1. durable append first
    this.memtable.set(key, value);              // 2. then the in-memory table
    if (this.memtable.size >= this.limit) this.flush();
  }
  delete(key) { this.put(key, TOMBSTONE); }     // a delete is a write of a marker
  flush() {
    const entries = [...this.memtable].sort(([a], [b]) => (a < b ? -1 : 1));
    const bloom = new Bloom();
    entries.forEach(([k]) => bloom.add(k));
    this.sstables.unshift({ entries, bloom });
    this.memtable = new Map();
    this.wal = [];                              // data is now in an SSTable; the log can go
  }
  get(key) {
    if (this.memtable.has(key)) return this.unwrap(this.memtable.get(key));
    for (const t of this.sstables) {            // newest to oldest: first match wins
      if (!t.bloom.mightContain(key)) { this.stats.bloomSkips++; continue; }
      this.stats.tablesRead++;
      const hit = t.entries.find(([k]) => k === key);   // a real engine binary-searches an index
      if (hit) return this.unwrap(hit[1]);
    }
    return undefined;
  }
  unwrap(v) { return v === TOMBSTONE ? undefined : v; }
  compact() {                                   // merge all tables; newest value wins
    const merged = new Map();
    for (const t of [...this.sstables].reverse()) for (const [k, v] of t.entries) merged.set(k, v);
    const entries = [...merged].filter(([, v]) => v !== TOMBSTONE)   // safe only in a full merge
      .sort(([a], [b]) => (a < b ? -1 : 1));
    const bloom = new Bloom();
    entries.forEach(([k]) => bloom.add(k));
    this.sstables = [{ entries, bloom }];
  }
  crashAndRecover() {
    this.memtable = new Map();                  // memory is lost in the crash...
    for (const [k, v] of this.wal) this.memtable.set(k, v);   // ...and rebuilt from the log
  }
  describe() {
    const fmt = (v) => (v === TOMBSTONE ? '<tomb>' : v);
    const mem = [...this.memtable].map(([k, v]) => `${k}=${fmt(v)}`).join(' ');
    console.log(`  memtable: {${mem}}  wal entries: ${this.wal.length}`);
    this.sstables.forEach((t, i) =>
      console.log(`  sstable ${i}: ${t.entries.map(([k, v]) => `${k}=${fmt(v)}`).join(' ')}`));
  }
}

const db = new LSM(3);
['apple:1', 'kiwi:1', 'fig:1', 'apple:2', 'plum:1', 'kiwi:2'].forEach((kv) => {
  const [k, v] = kv.split(':'); db.put(k, `v${v}`);
});
db.delete('fig');
db.put('pear', 'v1');
console.log('After 8 writes (memtable holds 3 before flushing):');
db.describe();
console.log(`get apple=${db.get('apple')} kiwi=${db.get('kiwi')} fig=${db.get('fig')} grape=${db.get('grape')}`);
console.log(`  tables read: ${db.stats.tablesRead}, skipped by Bloom filter: ${db.stats.bloomSkips}`);

console.log('Crash before the next flush, then recover from the WAL:');
db.crashAndRecover();
db.describe();

console.log('Flush the memtable, then compact all tables into one:');
db.flush();
db.compact();
db.describe();
console.log(`get fig=${db.get('fig')} apple=${db.get('apple')}`);
```

```output
After 8 writes (memtable holds 3 before flushing):
  memtable: {fig=<tomb> pear=v1}  wal entries: 2
  sstable 0: apple=v2 kiwi=v2 plum=v1
  sstable 1: apple=v1 fig=v1 kiwi=v1
get apple=v2 kiwi=v2 fig=undefined grape=undefined
  tables read: 2, skipped by Bloom filter: 2
Crash before the next flush, then recover from the WAL:
  memtable: {fig=<tomb> pear=v1}  wal entries: 2
  sstable 0: apple=v2 kiwi=v2 plum=v1
  sstable 1: apple=v1 fig=v1 kiwi=v1
Flush the memtable, then compact all tables into one:
  memtable: {}  wal entries: 0
  sstable 0: apple=v2 kiwi=v2 pear=v1 plum=v1
get fig=undefined apple=v2
```

**Writes and flushes.** The first three writes (apple, kiwi, fig) filled the memtable, which flushed as `sstable 1`, sorted. The next three (apple v2, plum, kiwi v2) flushed as `sstable 0`, the newest. The delete of fig and the write of pear sit in the memtable, and the WAL holds exactly those two entries. Note that `apple` exists in two files with different versions; nothing was updated in place.

**Reads.** `apple` and `kiwi` are found in `sstable 0` (newest wins; `sstable 1` is never consulted for them), costing two table reads. `fig` is answered from the memtable: the tombstone says it is deleted, even though `sstable 1` still holds `fig=v1`. `grape` was rejected by both files' Bloom filters without searching either: two skips.

**Crash.** Losing the memtable would lose the delete of fig and the write of pear, and fig would come back from `sstable 1`. Replaying the two WAL entries rebuilds the memtable exactly. This is why the WAL append must reach disk before the write is acknowledged.

**Compaction.** After flushing, the engine merges all files. `apple` and `kiwi` keep only their newest versions, and `fig`'s tombstone and its old value both disappear. Dropping the tombstone was safe here because this was a **full** merge containing every older version of fig. In a partial compaction that leaves some older file out, dropping the tombstone would let the older `fig=v1` reappear, so engines keep tombstones until they are certain nothing older remains (and, in a replicated store, until the grace period has passed).

### Durability: when is a write safe?

Appending to the WAL puts data in the operating system's page cache, not necessarily on the disk platter or flash. Only `fsync` forces it to stable storage, and it costs roughly a millisecond or less on a good SSD. Engines offer a choice: fsync every write (safest, slowest), **group commit** (batch many writes' appends into one fsync every few milliseconds, waiting to acknowledge until it completes), or periodic fsync without waiting (fastest; a crash can lose the last few seconds on that node). In a replicated store, a periodic fsync is often acceptable because losing the last second on one node is covered by the other replicas; losing it on all three at once requires a correlated failure such as a power cut across zones.

### Amplification: the costs of LSM trees

Three ratios describe the trade-offs, and compaction strategies move between them:

- **Write amplification**: bytes written to disk per byte the user wrote. Each piece of data is written to the WAL, flushed once, then rewritten by every compaction that touches it. Values of 10 to 30 are common for leveled compaction.
- **Read amplification**: files or blocks examined per read. More files mean more Bloom filter checks and more chance of disk reads.
- **Space amplification**: disk used per byte of live data, due to old versions and tombstones awaiting compaction.

| Compaction strategy | How it works | Write amp | Read amp | Space amp | Choose when |
|---|---|---|---|---|---|
| Size-tiered | Merge several similar-sized files into one larger file | Lower | Higher (many overlapping files) | Higher (can temporarily need 2× space) | Write-heavy workloads, data written once |
| Leveled | Level 0 receives flushes; each deeper level is about 10× larger with non-overlapping files; files are merged into the next level | Higher | Low (about one file per level) | Low (about 10% extra) | Read-heavy or update-heavy workloads, limited disk |
| Time-window | Group files by write time; never merge across windows | Low | Low for recent-time queries | Low; whole windows expire at once | Time series with TTLs |

### LSM tree or B-tree?

| Property | LSM tree | B-tree |
|---|---|---|
| Write throughput | High: sequential appends, batched flushes | Lower: random page writes |
| Point read latency | Good with Bloom filters and caches; more variable | Predictable: one path from root to leaf |
| Range scans | Must merge several sorted files | Natural |
| Space efficiency | Good after compaction; compresses well | Pages are partly empty; fragmentation |
| Background work | Compaction competes for disk and CPU; can cause latency spikes | Little |
| Typical systems | Cassandra, RocksDB, HBase, ScyllaDB | PostgreSQL, MySQL InnoDB |

For a write-heavy distributed key-value store, the LSM tree is the usual choice; the operational price is tuning and monitoring compaction.

```quiz
Q: A node's write-ahead log is configured to fsync every 10 seconds without waiting, and a write is acknowledged as soon as it is in the memtable. The node loses power. Which writes can be lost on that node, and why is this often acceptable in a replicated key-value store?
- [ ] None, because the memtable is flushed to an SSTable on every write
- [x] Up to the last 10 seconds of writes on that node; acceptable because the same writes were sent to other replicas in other zones, and repair restores them
- [ ] All writes since the last compaction, because compaction is what makes data durable
- [ ] Only deletes, because tombstones are kept in memory
> Data reaches stable storage either through the WAL fsync or through a flushed SSTable. Without a recent fsync, the last seconds of WAL appends were only in the operating system's cache, and the memtable is lost on power failure, so up to 10 seconds can vanish on that node. Because the store wrote every key to three replicas in different zones, the lost writes still exist elsewhere and read repair, hints or anti-entropy restore them. A correlated power loss across all replicas would lose them, which is the risk being accepted. Compaction rewrites files; it is not what makes a write durable.
```

## Scaling and bottlenecks

| Bottleneck | Symptom | Mitigation |
|---|---|---|
| Hot key | One replica set far busier than others | Cache hot reads in clients or a cache tier; split a hot counter into sub-keys; for read-hot keys, read from any one replica (R = 1) |
| Compaction falling behind | Read latency grows, disk fills | Throttle compaction against foreground traffic, add nodes, choose the right strategy |
| Large values | Latency spikes, memory pressure | Cap value size; store large blobs in object storage and keep a pointer ([[d5-object-storage]]) |
| Tombstone build-up | Reads scan many tombstones (queue-like usage) | Do not use the store as a queue; TTLs with time-window compaction |
| Gossip and metadata at large node counts | Slow convergence | Seed nodes, bounded gossip fan-out; very large deployments split into separate clusters |
| Cross-region replication | Latency if on the request path | Replicate asynchronously between regions; use local quorums (`LOCAL_QUORUM` in Cassandra terms) |

**Multi-region.** Run a full replica set in each region and replicate between regions asynchronously. Clients use local quorums, so latency stays in-region. Concurrent writes to the same key in two regions become conflicts, handled by the same LWW, sibling or CRDT strategy, which is why the conflict-resolution choice matters more in multi-region deployments ([[d7-multi-region]]).

## Failure walkthroughs

### One node crashes

1. Peers stop receiving its gossip heartbeats; after a few seconds, their failure detectors mark it down.
2. Writes for keys it replicates still reach W = 2 of the remaining replicas; with sloppy quorums, a neighbour stores hints for it.
3. Reads reach R = 2 of the remaining replicas. Latency is mostly unchanged because the coordinator never waited for the slowest replica anyway.
4. If it returns within the hint window, hints are replayed and it is current. If not, an operator (or automation) runs repair, which uses Merkle trees to stream only the differences; or the node is replaced and its ranges are streamed from the other replicas.

### A whole availability zone goes down

With replicas placed in three zones, every key loses one replica. W = 2 and R = 2 still succeed with the two remaining zones. Capacity drops by a third, so the cluster must have been sized with that headroom (the 30% in the estimate). When the zone returns, its nodes catch up through hints and repair.

### A network partition separates one node from the rest

Clients on the node's side can still write to it if they reach it and W can be met with stand-ins; the rest of the cluster accepts writes for the same keys. When the partition heals, the replicas hold concurrent versions. Vector clocks detect them; siblings are returned; the application merges. With LWW, one side's writes are silently dropped: the cost of choosing availability during partitions without conflict detection.

### Disk fills during compaction

Compaction needs free space to write merged files before deleting inputs. A full disk stops compaction, reads slow as files pile up, and eventually writes fail. Prevention: keep disks under about 60-70% full, alert on growth rate, and add capacity before it is needed.

## Trade-offs and alternatives

| Decision | Option A | Option B | Latency | Consistency | Complexity | Failure behaviour | Choose A when... |
|---|---|---|---|---|---|---|---|
| Replication model | Leaderless with quorums (Dynamo style) | Leader per partition with consensus (Raft or Paxos) | A: waits for W fastest; B: leader round trip plus majority | A: eventual or quorum; B: linearizable per key | A: conflict handling in app; B: leader elections | A: writable with any W replicas; B: unavailable for a partition during leader election (seconds) | Availability for writes matters more than strict order |
| Conflict handling | LWW timestamps | Version vectors and siblings | Same | A loses concurrent writes; B keeps them | A trivial; B app merges | Partitions: A drops data silently | Values are overwritten whole and loss is tolerable |
| Partitioning | Consistent hashing | Range partitioning | Same for point reads | Same | A simpler; B needs split logic | Hot ranges hurt B; hot keys hurt both | Only point lookups are needed |
| Storage engine | LSM tree | B-tree | A writes faster, reads vary; B predictable | Same | A: compaction tuning | A: compaction spikes | Write-heavy workload |
| Quorum | R = 2, W = 2 | R = 1, W = 1 | B faster | A overlap; B stale reads possible | Same | A tolerates 1 failure with overlap; B tolerates 2 without | Reads must see recent writes |

Real systems mark the two ends of the first row. The Dynamo paper, Cassandra and Riak are leaderless. Amazon DynamoDB, despite the name, is not the Dynamo design: its 2022 paper describes a leader per partition elected with Multi-Paxos, with strongly consistent reads available on request. etcd and ZooKeeper use consensus and are built for small, critical data such as configuration and locks; TiKV and CockroachDB run Raft per range to give strong consistency at large scale. In an interview, choosing leader-based replication is a correct answer when the requirements ask for linearizable reads; say what you give up (write availability during elections, and cross-zone latency on every write).

## In real systems

- **Shopping carts and sessions** are the original Dynamo use case: always writable, with merges on conflict.
- **Cassandra** is used for large write-heavy datasets (messaging, time series, activity feeds) with per-query consistency levels such as `ONE`, `QUORUM` and `LOCAL_QUORUM`.
- **RocksDB** is an embedded LSM engine inside many larger systems, including several distributed databases and stream processors, which shows that the storage engine and the distribution layer are separable.
- **Redis Cluster** is a different point in the design space: in-memory, hash slots instead of a ring, asynchronous replication with a primary per slot, and no conflict resolution (a failover can lose recent writes).

Version-specific behaviour, defaults and features change across releases; the defaults named in this lesson are examples to check against the current documentation of the system you use.

## Common mistakes

1. **Using hash mod N.** Every resize moves almost all data. Use consistent hashing or fixed partitions with a map.
2. **Claiming R + W > N means strong consistency.** It gives overlap for acknowledged quorum writes; sloppy quorums, concurrent writes and partial failures break linearizability.
3. **Using LWW without saying what it loses.** Concurrent writes and clock skew drop data silently. Say when that is acceptable.
4. **Deleting by removing data.** Without tombstones, deleted data comes back from replicas that missed the delete.
5. **Ignoring compaction.** It sets read latency, disk headroom and write amplification. Size disks for it.
6. **Placing replicas without zone awareness.** Three replicas in one zone are lost together.
7. **Treating the store as a queue.** Writing and deleting many short-lived keys creates tombstone-heavy reads.
8. **Forgetting the client context.** Writes without the context from a read cannot be ordered and create needless siblings.

## Interview perspective

### A 45-minute walkthrough

| Time | Phase | What to say and draw |
|---|---|---|
| 0-5 min | Clarify | Value sizes, key counts, read/write ratio, latency targets, consistency needs ("is a stale read acceptable?"), single or multi-region, need for range scans |
| 5-10 min | Requirements and estimates | 2.1 TB raw, 6.3 TB replicated, about 10 TB with LSM overhead; 1.1M replica operations per second; about 40 nodes, throughput-bound |
| 10-14 min | API and data model | get, put with context, delete; tunable consistency; record with version and tombstone |
| 14-20 min | High-level design | Ring, preference lists, any-node coordinator, gossip; trace a write and a read |
| 20-35 min | Deep dives | Consistent hashing with vnodes and key movement; N, R, W and what overlap gives; vector clocks and siblings versus LWW; the LSM write and read paths |
| 35-42 min | Failures | Node down (sloppy quorum, hints), zone down, partition and conflicts, repair with Merkle trees, tombstones |
| 42-45 min | Wrap up | Trade-offs: leaderless versus consensus; what you would monitor (p99 latency, compaction backlog, hints pending, repair progress) |

### Questions and follow-ups

- **"How do you add a node without downtime?"** Consistent hashing, streaming of the new ranges while old owners serve, dual writes during the transition, then cut-over.
- **"How do you make reads strongly consistent?"** Quorum overlap for acknowledged writes; for true linearizability, a leader per partition with consensus, at the cost of availability during elections.
- **"Two clients write the same key at once. What happens?"** Vector clocks detect concurrency; siblings or LWW; mention the cart union and reappearing deletes.
- **"How do replicas converge?"** Read repair, hinted handoff, anti-entropy with Merkle trees, and why each is needed.
- **"Why an LSM tree?"** Sequential writes; then the read path with Bloom filters; then compaction and its amplification costs.
- **"What happens if a node is down for a week?"** Hints expire; full repair or rebuild; tombstone grace period and the risk of resurrecting deleted data.

**Strong signals:** computing node count from throughput rather than storage; precise language about what quorums guarantee; knowing why tombstones exist; naming the trade-off between leaderless and consensus replication. **Mistakes that cost candidates:** drawing a single "master" that knows where every key lives (a bottleneck and single point of failure) without justifying it; promising strong consistency and high write availability during partitions at the same time; skipping deletes entirely.

```quiz
Q: Estimate the number of nodes. A store holds 500 GB of raw data, replicated 3 times, and serves 300,000 reads per second (R = 2) and 50,000 writes per second (N = 3). Each node handles 30,000 local operations per second and has 2 TB of disk. Ignoring headroom, which resource determines the node count, and roughly how many nodes?
- [ ] Storage, about 1 node
- [ ] Storage, about 3 nodes
- [x] Throughput, about 25 nodes
- [ ] Throughput, about 12 nodes
> Storage: 500 GB × 3 = 1.5 TB, with 1.5× LSM overhead about 2.25 TB, so 2 nodes by disk (more with free-space headroom). Throughput: reads touch 2 replicas, 300,000 × 2 = 600,000; writes touch 3, 50,000 × 3 = 150,000; total 750,000 local operations per second. 750,000 / 30,000 = 25 nodes. About 12 is what you get by counting each client request once and forgetting replication. Throughput dominates by a factor of ten, which is common for key-value stores with small values.
```

## Practice

### Easy: choose N, R and W

Choose N, R and W for each: (a) a product catalogue read 1,000 times for every write, where a few seconds of staleness is fine; (b) a user-session store where a read right after login must find the session, and one replica can be down at any time; (c) a metrics store taking 1 million writes per second, read rarely by dashboards.

> [!HINT] Hint
> Start from what must overlap and how many failures each operation must tolerate.

**Solution.** (a) N = 3, W = 2, R = 1: reads are cheap and fast; staleness is acceptable, and read repair and anti-entropy converge replicas within seconds. (b) N = 3, W = 2, R = 2: overlap guarantees the read sees the login write, and both operations tolerate one replica down. (c) N = 3, W = 1, R = 1 (or R = 2 for dashboards that want fresher data): writes are as cheap and available as possible, and losing or delaying an occasional point is acceptable for metrics.

### Medium: what moves, and how long does it take?

A cluster of 20 nodes stores 40 TB of replicated data evenly with 256 vnodes per node. You add 5 nodes at once. Each node can stream 200 MB/s for rebalancing without hurting foreground traffic. (1) How much data moves? (2) How long does rebalancing take at best? (3) Why does adding nodes one at a time take longer overall but might still be preferred?

> [!HINT] Hint
> After the change, each of the 25 nodes should hold 1/25 of the data. The new nodes receive data; the old nodes send it.

**Solution.**

1. Each new node ends up with 40 TB / 25 = 1.6 TB; five new nodes receive 8 TB, which is 20% of the data, the share of 5 nodes out of 25.
2. The bottleneck is the receivers: 5 nodes × 200 MB/s = 1 GB/s, so 8 TB / 1 GB/s ≈ 8,000 s, a bit over 2 hours. (Senders are 20 nodes each sending 400 GB at 200 MB/s, 2,000 s, so they are not the limit.) Real rebalancing is often slower because of compaction of the received files.
3. One at a time: the first new node receives 40/21 ≈ 1.9 TB alone at 200 MB/s (about 2.6 hours), and so on; total time is longer, and some data moves twice (to node 21, then partly on to node 22). It is still preferred by some operators because each step is smaller, easier to watch, and easier to stop if something goes wrong, and because ring changes made one at a time avoid ambiguous ownership during concurrent joins.

### Hard: design a counter service on the store

Product pages show a "views" counter per item: 50 million items, 200,000 increments per second at peak, concentrated on a few thousand popular items, with reads 50,000 per second. Counts may be a few seconds behind but must never lose increments permanently. The cluster spans two regions, and either region must keep counting if the link between them fails. Design the data model, the write and read paths, and the conflict strategy.

> [!HINT] Hint
> LWW on a single counter value loses concurrent increments. Think about state that merges correctly, and about hot keys.

**Solution.**

1. **Data model: a grow-only counter CRDT.** Each item's value is a map `{writerId: count}`; the counter is the sum. Each writer (a region, or a node within a region) increments only its own entry. Merging two versions takes the maximum per entry, which is commutative, associative and idempotent, so replicas and regions converge without losing increments, whatever order updates arrive in.
2. **Hot keys.** A popular item receiving thousands of increments per second would make one replica set hot. Buffer in the application servers: each server accumulates increments per item in memory and flushes every second (one write per item per server per second). With 100 servers, a hot item receives at most 100 writes per second. To avoid losing buffered increments on a crash, write them first to a local append-only log or a durable queue, and flush from there.
3. **Write path.** Flush with W = 1 or W = 2 inside the region; since each writer owns its entry, there is no read-modify-write race across writers. Use the writer's own entry `count += delta` (read own entry, write back) under that writer's single-threaded flusher.
4. **Read path.** R = 1 for page views; a few seconds stale is fine. Cache counts for popular items for a second in the page tier.
5. **Two regions.** Each region writes only its own entries and replicates asynchronously. If the link fails, both regions keep counting; when it heals, the max-per-entry merge combines them with no conflicts.
6. **Numbers.** 200,000 increments per second become, after buffering, at most (servers × distinct items touched per second) writes; with 100 servers each touching 2,000 items per second, 200,000 writes per second in the worst case, but popular items are batched, so the real figure is much lower, typically tens of thousands. Storage: 50 million items × (a few entries × 16 bytes + overhead) is a few GB, small.

## Quick revision {#quick-revision}

- A distributed key-value store partitions keys over many nodes, keeps N copies, and offers get, put and delete with tunable consistency.
- Estimates: replicated size × LSM overhead / disk fill target for storage; (reads × R + writes × N) / per-node throughput for node count. Throughput usually decides.
- Consistent hashing: nodes and keys on a ring; a key belongs to the next node clockwise; adding a node moves about 1/n of keys, all to the new node. Hash mod N moves almost all keys.
- Virtual nodes even out ownership and spread recovery load. Preference list = next N distinct physical nodes, zone-aware.
- R + W > N makes read and write quorums overlap; not linearizability (sloppy quorums, concurrent writes, partial failures).
- Sloppy quorum plus hinted handoff keeps writes available when replicas are down; anti-entropy with Merkle trees repairs what reads miss.
- LWW is simple and loses concurrent writes; vector clocks detect concurrency and return siblings; CRDTs merge automatically.
- Deletes are tombstones kept for a grace period; a node offline longer must be rebuilt.
- LSM engine: WAL append, memtable, flush to immutable SSTables with index and Bloom filter, read newest to oldest, compaction merges and drops old versions.
- Amplification: write (rewrites by compaction), read (files checked), space (old versions). Size-tiered favours writes; leveled favours reads and space.
- Leaderless favours write availability; leader-per-partition with consensus gives linearizable keys at the cost of availability during elections.

## Key takeaways {#key-takeaways}

- Partitioning with consistent hashing and virtual nodes lets a store grow by moving only the data the new node needs, while spreading load and recovery work evenly.
- Quorums are a dial between latency, availability and freshness; R + W > N gives overlap, not a promise that every read sees the newest value.
- Choosing availability during failures means concurrent writes will happen, so the design must say how they are detected and merged: LWW loses data, siblings push work to the application, CRDTs make merges automatic for suitable types.
- Replicas converge through three complementary repairs: read repair, hinted handoff and Merkle-tree anti-entropy; deletes need tombstones to survive that process.
- The LSM storage engine turns random writes into sequential ones and pays with compaction and multi-file reads; Bloom filters keep reads fast.
- Size a key-value cluster from replica operations per second, not only from bytes stored.
