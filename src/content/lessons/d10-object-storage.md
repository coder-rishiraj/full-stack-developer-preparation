---
summary: Design an S3-like object store that keeps tens of petabytes of files safe for years, serves hundreds of thousands of requests per second, and never returns a half-written or stale object after a successful write. The lesson covers requirements, estimates, API, data model and architecture, then goes deep on separating the metadata plane from the data plane, on chunk placement, replication and erasure coding, and on consistency, checksums and repair, with runnable simulations including a working Reed-Solomon code.
difficulty: advanced
minutes: 120
objectives:
  - Gather requirements for an object store and estimate request rates, raw capacity, disk counts, metadata size and repair traffic from stated assumptions
  - Separate a strongly consistent, range-partitioned metadata plane from a data plane of storage nodes, and trace a PUT and a GET through both
  - Compare replication and erasure coding on overhead, durability, repair cost and latency, and place fragments across failure domains
  - Explain how a metadata commit point, conditional writes and garbage collection give read-after-write consistency without half-written objects
  - Design checksums, scrubbing and prioritised repair, and present the whole design in a 45-minute interview
---

## Introduction

Applications produce files: photos, videos, backups, log archives, machine-learning datasets, the static assets of websites. Putting them on a server's disk works until the disk fails, the server fills up, or a thousand servers need the same file. An **object store** solves this by offering one simple abstraction over thousands of disks: a flat namespace of **buckets**, each holding **objects** addressed by a **key** (a string such as `photos/2024/cat.jpg`), where each object is an immutable blob of bytes plus a little metadata. You `PUT` a whole object, `GET` it back (or a byte range of it), `DELETE` it and `LIST` keys by prefix. You cannot edit byte 500 in place; you write a new version of the whole object. Amazon S3 made this model the default for cloud storage, and Google Cloud Storage, Azure Blob Storage, Ceph's RADOS Gateway and MinIO offer compatible or similar services.

Why such a restricted interface? Because the restrictions are what make huge scale possible. Immutable objects never need locking during a write. A flat namespace has no directory tree to keep consistent. Whole-object writes mean an object can be split, encoded and spread over many machines once, at write time. The promise in return is extraordinary durability: S3 states a design target of 99.999999999% ("eleven nines") annual durability for its standard storage class, meaning that if you store ten million objects you would expect to lose one about every 10,000 years.

An everyday picture: a huge warehouse with a front desk. The **front desk** keeps a ledger: "parcel `cat.jpg` of customer `photos` is in boxes 17, 204 and 3,051". The **warehouse floor** holds the boxes on shelves in different buildings so one fire does not destroy a parcel. You never walk onto the floor; the desk looks up the ledger and fetches the boxes. That split between the ledger and the floor, the **metadata plane** and the **data plane**, is the first nested concept of this lesson. The analogy breaks in one useful place: a real warehouse keeps whole copies of a parcel, while an object store usually cuts it into pieces and stores mathematical "spare pieces" from which any lost piece can be recomputed. That trick, **erasure coding**, is the second nested concept. The third is how the desk and the floor stay consistent with each other when machines crash halfway through.

This lesson follows the fixed D10 structure.

## Before you start

- [[d5-block-file-object]] explains how object storage differs from block and file storage; [[d5-object-storage]] and [[d5-object-metadata]] introduce the object model from the user's side.
- [[d5-large-file-multipart]] and [[d5-presigned-upload]] cover multipart and presigned uploads, which this design supports.
- [[d4-replication]], [[d4-quorums]] and [[d4-raft]] explain replication and consensus, used by the metadata plane.
- [[d4-range-hash-partitioning]] explains why listing by prefix needs range partitioning.
- [[d5-storage-durability]] introduces durability and failure domains.
- [[d10-drive]] designs a file-sync product that stores its blocks in an object store like this one.

## Requirements

### Functional requirements

1. **Buckets**: create, delete and list buckets; bucket names are unique across the service.
2. **Objects**: `PUT` (create or overwrite), `GET` (whole or a byte range), `HEAD` (metadata only), `DELETE`, and `LIST` keys by prefix with a delimiter (to emulate folders) and pagination.
3. **Large objects** through **multipart upload**: upload parts in parallel, retry parts independently, then complete.
4. **Versioning** per bucket: keep older versions; a delete adds a **delete marker** instead of destroying data.
5. **Conditional requests**: write only if the object does not exist, or only if its current version matches, so clients can update safely.
6. **Integrity**: clients may send a checksum, and the service verifies it and stores it.
7. **Access control and presigned URLs**; lifecycle rules (expire or move to colder storage after N days).

### Non-functional requirements

| Requirement | Target | Why |
|---|---|---|
| Durability | Design target of 11 nines per object per year | Lost data cannot be fixed by retrying |
| Availability | 99.9-99.99% of requests succeed | Applications serve user content from it |
| Consistency | Strong read-after-write for PUT, DELETE and LIST | Clients should not see an old object after a successful write |
| Throughput | Hundreds of thousands of requests per second; aggregate tens of GB/s | Many clients and big files |
| Latency | First byte in tens of milliseconds for hot reads | Websites and apps read objects directly |
| Object size | From bytes to terabytes | Thumbnails and database backups share the service |
| Cost | Far below the cost of 3 full copies where possible | Storage is the dominant cost at petabyte scale |

Notice the ordering. Durability comes first and is non-negotiable; availability can dip during incidents without permanent harm; latency matters but is secondary to not losing data.

## Scale estimates

Assumptions:

- 50 billion objects stored, average size 1 MB, so **50 PB of logical data** (objects are skewed: most are small, a few are huge).
- 500 million PUTs per day, with reads 10 times as frequent; peaks are 3x the average.
- Disks are 20 TB hard drives, filled to at most 70% so there is room to rebuild after failures.
- Each object's metadata record is about 1 KB (key, size, checksums, version, content type, user metadata, fragment locations).
- Annual disk failure rate of 1%.

**Requests.** 500 × 10⁶ / 86,400 ≈ 5,800 PUTs per second on average, **17,000 at peak**. Reads: 58,000 per second on average, **175,000 at peak**. Every request, read or write, touches the metadata plane at least once.

**Ingest bandwidth.** 500 × 10⁶ × 1 MB = 500 TB per day ≈ **5.8 GB/s** average, 17 GB/s at peak. Reads at 10x requests (if reads average the same size) are about 58 GB/s on average. A large part of read traffic is usually absorbed by caches and CDNs in front ([[d5-cdn]]).

**Raw capacity.** With 3 full replicas: 50 PB × 3 = 150 PB. With erasure coding at 1.5x overhead (for example 6 data + 3 parity fragments): **75 PB**. The difference, 75 PB, is thousands of disks.

**Disks.** Usable per disk: 20 TB × 0.7 = 14 TB. Erasure coded: 75 PB / 14 TB ≈ **5,400 disks**. Replicated: about 10,700 disks. At, say, 24 disks per storage server, that is about 225 servers versus 450.

**Disk failures.** 1% of 5,400 is 54 disks per year, about **one failed disk a week**. Failure is routine, so repair must be automatic.

**Repair traffic.** A failed disk held up to 14 TB of fragments. With 6+3 erasure coding, rebuilding each lost fragment needs 6 surviving fragments, so rebuilding a disk reads about 6 × 14 = **84 TB** across the cluster (with replication it would read 14 TB). Spread over 24 hours that is about 1 GB/s of background traffic per failed disk. Repair cost is a real design input, not a footnote.

**Metadata.** 50 × 10⁹ objects × 1 KB = **50 TB** of metadata, 150 TB with three replicas. It has to sit on fast storage (SSD) and handle 190,000+ operations per second at peak, so it is a large distributed database in its own right.

These numbers show the two systems inside an object store: a metadata database with tens of billions of small records and very high request rates, and a data store with petabytes of large immutable blobs and bandwidth-bound traffic. Designing them as one system would force one to inherit the other's worst properties.

## API

```http
PUT /photos/2024/cat.jpg HTTP/1.1
Host: my-bucket.objects.example
Content-Length: 2481920
x-checksum-sha256: 3q2+7wC0...base64...
If-None-Match: *

200 OK
ETag: "9b2cf535f27731c974343645a3985328"
x-version-id: 3HL4kqtJlcpXroDTDmJ.rmSpXd3dIbrHY
```

```http
GET    /{bucket}/{key}                        → object bytes; Range: bytes=0-1048575 for a part
HEAD   /{bucket}/{key}                        → size, ETag, checksums, version, metadata
DELETE /{bucket}/{key}                        → removes, or adds a delete marker if versioned
GET    /{bucket}?prefix=photos/2024/&delimiter=/&continuation-token=...  → keys, folders
POST   /{bucket}/{key}?uploads                → start multipart upload, returns uploadId
PUT    /{bucket}/{key}?partNumber=3&uploadId=...  → upload one part, returns its ETag
POST   /{bucket}/{key}?uploadId=...           → complete: list of part numbers and ETags
```

Three things to notice. Requests are plain HTTP with the bucket and key in the URL, so any HTTP client, proxy and CDN works with it. The **ETag** identifies the content version and enables conditional requests (`If-Match`, `If-None-Match`) for caching and safe updates. And multipart upload turns one fragile multi-gigabyte request into many small retryable ones: S3, for example, allows up to 10,000 parts of 5 MiB to 5 GiB each (the last may be smaller), and a single non-multipart PUT of up to 5 GB.

## Data model

| Table (metadata plane) | Key | Main fields |
|---|---|---|
| `buckets` | bucket name | owner, region, versioning on or off, policy, lifecycle rules, created_at |
| `objects` | (bucket, key, version id, sorted newest first) | size, ETag, checksums, content type, user metadata, state (committed or delete marker), list of chunk ids, created_at |
| `chunks` | chunk id | coding scheme (for example 6+3), fragment locations (node, disk, volume, offset, length), fragment checksums |
| `multipart_uploads` | (bucket, key, upload id) | parts: number, size, ETag, chunk ids; started_at |
| `gc_candidates` | chunk id | reason (overwritten, deleted, aborted upload), since |

| Data plane structure | What it holds |
|---|---|
| Storage node | Many disks; a local index from fragment id to (volume, offset, length) |
| Volume file | A large append-only file (gigabytes) packing many fragments, so small objects do not each cost a file system file |

The split is deliberate. Everything a request needs to *find* data is in the metadata plane; the data plane only knows "fragment X lives at offset Y in volume Z" and nothing about buckets or keys.

## High-level design

```mermaid title="Object store: front ends consult the metadata plane, then stream to and from storage nodes"
flowchart LR
  C[Clients] --> LB[Load balancer]
  LB --> FE[API front ends]
  FE --> IAM[Auth and policy]
  FE --> MD[("Metadata plane: partitioned, replicated")]
  FE --> PL[Placement service]
  FE --> SN1[(Storage nodes, zone A)]
  FE --> SN2[(Storage nodes, zone B)]
  FE --> SN3[(Storage nodes, zone C)]
  PL --> CM[("Cluster map: nodes, disks, health")]
  SCR[Scrubbers] --> SN1
  REP[Repair workers] --> SN2
  GC[Garbage collector] --> MD
```

What to notice: the front ends are stateless and do all the coordination. Bytes flow between front ends and storage nodes; the metadata plane never sees object bytes, only small records. Background services (scrubbers, repair workers and the garbage collector) keep the data plane healthy without being on the request path.

A PUT of a 24 MB object, step by step:

1. The front end authenticates the request (signature, bucket policy) and checks preconditions such as `If-None-Match: *` against the metadata plane.
2. It splits the incoming stream into chunks (say 8 MB each, so 3 chunks), computing a checksum of the whole object as bytes arrive.
3. For each chunk it asks the placement service for 9 storage nodes in different failure domains, erasure-codes the chunk into 6 data and 3 parity fragments, and writes each fragment with its own checksum to one node. It waits until enough fragments are durable (all 9, or at least a configured minimum with the rest repaired later).
4. When every chunk is stored and the client's checksum matches, it writes the object record (key, new version id, size, checksums, chunk ids) to the metadata plane in one atomic operation. This is the **commit point**.
5. It answers `200 OK` with the ETag and version id. Any GET that starts after this point sees the new object.

A GET reverses it: look up (bucket, key) in the metadata plane to get the newest committed version and its chunk list, then read the 6 data fragments of each needed chunk directly (no decoding needed when all data fragments are healthy), verify checksums and stream the bytes. If a data fragment is slow or missing, read parity fragments and decode instead.

### Why each component exists

| Component | Why it exists |
|---|---|
| API front ends | Stateless HTTP handling, auth, chunking, encoding and streaming; scale with request rate and bandwidth |
| Metadata plane | Finds objects, lists keys, holds versions; the single source of truth and the commit point |
| Placement service and cluster map | Decides where new fragments go, respecting failure domains, capacity and health |
| Storage nodes | Store fragments in large volume files with checksums; serve reads and writes |
| Scrubbers | Read stored data in the background to find silent corruption before it is needed |
| Repair workers | Rebuild lost fragments after disk or node failures |
| Garbage collector | Removes fragments no committed object references (overwrites, deletes, failed uploads) |

## Metadata Plane vs Data Plane {#d10-object-metadata-data}

An object store is two different storage systems with a contract between them. The **metadata plane** stores small records that describe objects: which bucket and key, which versions exist, how big they are, and where their bytes live. The **data plane** stores the bytes themselves, as fragments on disks spread across machines. This section explains why they are separated, how each is built, and how a request crosses from one to the other.

### Why separate them

The two kinds of data have opposite shapes:

| Property | Metadata | Data |
|---|---|---|
| Record size | About 1 KB | Kilobytes to terabytes |
| Count | Tens of billions of records | Same objects, but measured in petabytes |
| Operations | Point lookups, ordered range scans (LIST), atomic conditional updates | Large sequential writes once, reads, background verification |
| Needs | Strong consistency, low latency, transactions on one key | Bandwidth, cheap capacity, durability |
| Best hardware | SSDs, plenty of memory | Dense hard drives |
| Scaling driver | Request rate and object count | Bytes stored and bytes per second |

A single system tuned for both would either put petabytes on expensive SSDs or run a strongly consistent, transactional index on slow, dense disks. Splitting them lets each scale on its own axis: adding storage nodes adds capacity without touching the metadata database, and splitting metadata partitions adds request capacity without moving any object bytes.

The split also defines the **consistency contract**. Fragments in the data plane are immutable and written under fresh ids, so the data plane never needs to agree on "the current version" of anything. All of that lives in the metadata plane, which is the only place that has to be strongly consistent.

### Building the metadata plane

The metadata plane is a distributed, sorted key-value store. Its key is (bucket, object key, version), and its main requirements decide its structure:

**Range partitioning, not hashing.** `LIST ?prefix=photos/2024/` must return keys in sorted order, page by page. If keys were spread by hash, every LIST would query every partition and merge. With **range partitioning** ([[d4-range-hash-partitioning]]), keys sorted together live together: a partition owns a contiguous key range such as `[my-bucket/photos/2023/, my-bucket/photos/2025/)`, and a prefix listing usually reads one or two partitions. The cost is **hot ranges**: a workload that writes keys in sorted order (for example keys starting with a timestamp) sends every write to the last partition. The system answers by splitting partitions automatically when their load or size crosses a threshold, and moving the halves to different servers. This is why S3 documents its request-rate guidance per prefix (at least 3,500 writes and 5,500 reads per second per partitioned prefix) and scales a prefix up as traffic grows; spreading load across several prefixes helps when traffic arrives faster than splitting can follow.

**Replication with consensus.** Each partition is replicated across three or more machines in different zones, with a consensus protocol such as Raft ([[d4-raft]]) or Paxos so that a committed write survives the loss of a minority of replicas and every read sees the latest committed write. A partition's leader orders writes; reads go to the leader or use a lease so followers can serve them safely.

**Atomic per-key operations.** "Create only if absent", "replace only if the current ETag is X" and "add a version and make it current" must each be one atomic operation on a key. Within a single partition, consensus makes that cheap. Cross-key transactions are rarely needed, which keeps the metadata plane simple; multipart completion touches one object key and its upload record, which can be kept in the same partition.

**Bucket-level data** (policies, versioning flags, lifecycle rules) is small, read on every request and changed rarely, so it is cached aggressively on front ends. That cache is a classic consistency trade-off: in S3, for example, bucket configuration changes can take a short time to apply everywhere, while object operations are strongly consistent.

### Building the data plane

The data plane is simpler in logic and harder in volume. A **storage node** is a server with many disks. It does not understand buckets or keys; it stores **fragments** identified by opaque ids. Three design choices matter.

**Pack fragments into large volume files.** Storing each fragment as its own file system file would mean billions of files, and a file system's own metadata (inodes, directories) would need several disk seeks per read. Instead a node appends fragments to large **volume files** of a few gigabytes and keeps an in-memory index from fragment id to (volume, offset, length). A read is then one seek. Facebook described this approach for photos in its Haystack paper. Deleting a fragment marks it dead in the index; **compaction** later copies live fragments to a new volume and frees the old one.

**Small objects need special handling.** Erasure-coding a 4 KB object into 9 fragments across 9 machines would cost 9 network writes and nine tiny fragments for 4 KB of data. Common answers: store small objects replicated (3 copies) inside volumes, or pack many small objects into a large chunk first and erasure-code the chunk when it is sealed. Some systems replicate new data while it is hot and convert it to erasure coding later, which Facebook's f4 system did for older ("warm") photos.

**Placement is decided centrally, executed locally.** The **placement service** keeps a **cluster map**: every node, its disks, their free space, their health, and the failure domains they belong to (disk, server, rack, zone). It chooses targets for new fragments and records them in chunk metadata. Some systems compute placement from a deterministic function instead of storing every location, as Ceph's CRUSH algorithm does: given a placement-group id and the cluster map, any client can calculate which disks hold the data. Storing locations is simpler to reason about; computing them shrinks metadata but makes cluster changes move data.

### How a request crosses the planes

```mermaid title="GET path: one metadata lookup, then parallel fragment reads"
sequenceDiagram
  participant C as Client
  participant F as Front end
  participant M as Metadata partition
  participant S as "Storage nodes (6 of 9)"
  C->>F: "GET /photos/cat.jpg"
  F->>M: "lookup (bucket, key) newest committed version"
  M-->>F: "v7: 24 MB, chunks c1 c2 c3, fragment locations"
  F->>S: "read data fragments of c1, in parallel"
  S-->>F: "fragments plus checksums"
  F-->>C: "stream bytes of c1, then c2, then c3"
```

The thing to notice is that the metadata plane is touched once per request, and that lookup must be fast because it is on every read's critical path. Everything after it is bandwidth. A front end can start streaming the first chunk while it fetches the next, so the client sees bytes quickly even for huge objects, and range reads (`Range: bytes=...`) only touch the chunks that cover the range.

### Failure behaviour of each plane

| Failure | Effect | Why |
|---|---|---|
| One metadata replica down | None visible | Consensus continues with a majority |
| A metadata partition loses its majority | Objects in that key range unavailable until it recovers; others unaffected | Consistency is chosen over availability for that range |
| One storage node down | Reads decode from other fragments; writes go elsewhere | Erasure coding and placement tolerate it |
| A whole zone down | Reads continue if each chunk has enough fragments outside that zone | Placement across zones (next section) |
| Front end down | Load balancer routes around it | Front ends are stateless |

### Choosing a metadata store

| Option | LIST by prefix | Consistency | Scaling | Complexity | Choose this when... |
|---|---|---|---|---|---|
| Single relational database | Easy (index) | Strong | Limited to one machine's write rate | Low | Small stores, prototypes, on-premises appliances |
| Sharded relational database by bucket | Easy within a bucket | Strong per shard | Hot buckets overflow one shard | Medium | Many small buckets, few huge ones |
| Range-partitioned key-value store with consensus | Efficient, ordered | Strong per partition | Automatic splits | High | S3-scale, huge buckets |
| Hash-partitioned key-value store | Scatter-gather, slow | Often eventual | Very good for point lookups | Medium | Point lookups only, no listing |

## Chunk Placement, Replication & Erasure Coding {#d10-object-chunks-erasure}

Durability comes from storing redundant information in places that do not fail together. This section covers the two ways to add redundancy, **replication** (whole copies) and **erasure coding** (data fragments plus computed parity fragments), and the placement rules that decide whether the redundancy actually helps when a rack or a zone fails.

### Chunks and fragments

Large objects are first split into **chunks** of a fixed size (a few MB to tens of MB). Each chunk is protected independently, so a 1 TB object does not have to be encoded as one unit, and a disk failure affects only the chunks that had fragments on it. Small objects are packed together into chunks. A chunk is then either copied or encoded into **fragments**, and each fragment goes to a different disk.

### Replication

**Replication** stores N full copies, typically three. It is simple: writes go to three nodes, reads go to any one, and repair copies a surviving replica. It tolerates N - 1 simultaneous losses. The cost is the storage overhead of N times, which at 50 PB is the difference between 75 PB and 150 PB of raw disk.

### Erasure coding

**Erasure coding** splits a chunk into **k data fragments** and computes **m parity fragments** such that *any k of the k + m fragments* can rebuild the chunk. Written RS(k, m) for Reed-Solomon codes, the most common family. With RS(6, 3), a chunk is cut into 6 pieces, 3 parity pieces are computed, the 9 pieces go to 9 disks, and any 3 can be lost. The storage overhead is (k + m) / k = 1.5x, and it tolerates 3 losses, more than triple replication's 2, at half the space.

How can 3 extra pieces cover the loss of *any* 3 out of 9? The simplest case gives the intuition. With k = 2 data bytes `a` and `b`, store a third piece `p = a XOR b`. Lose `a`: compute `b XOR p`. Lose `b`: compute `a XOR p`. Lose `p`: compute it again. One parity piece covers any one loss. Reed-Solomon generalises this: each parity fragment is a different weighted combination of the data fragments, using arithmetic in a finite field (GF(256), where every byte value has an inverse) instead of plain XOR, with weights chosen so that any k of the combinations can be solved for the original k unknowns, like solving k linear equations.

The cost shows up elsewhere:

- **Encoding CPU** on every write (modest with modern libraries and vector instructions).
- **Reads touch k nodes** instead of one, so a read's latency is the slowest of k fragment reads. Systems hedge by reading k + 1 fragments and using the first k to arrive.
- **Repair is expensive**: rebuilding one lost fragment reads k others. That is the 84 TB per failed disk from the estimates, versus 14 TB with replication.
- **Small objects** waste space through padding and per-fragment overhead, hence packing.

Variants reduce the repair cost. **Local reconstruction codes** (LRC), used by Azure Storage, add extra "local" parity fragments that each cover a subset of data fragments, so a single lost fragment is rebuilt from that small group instead of all k, at a slightly higher overhead. Common parameters in real systems include RS(6, 3), which is HDFS's default erasure coding policy, and RS(10, 4), which Facebook's f4 warm storage used.

### Hands-on: a working Reed-Solomon code

The program implements Reed-Solomon with k = 4 and m = 2 over GF(256), encodes a short object, loses two shards and rebuilds it, then lets a checksum-based scrubber find and repair a silently corrupted shard.

```js title="erasure.js"
// Reed-Solomon erasure coding with k = 4 data shards and m = 2 parity shards over GF(256),
// plus CRC32 checksums. We encode a small object, then (1) lose two whole shards and
// rebuild them, and (2) let a scrubber find a silently corrupted shard and repair it.

// GF(256) arithmetic with the polynomial x^8 + x^4 + x^3 + x^2 + 1 (0x11d).
const EXP = new Array(512), LOG = new Array(256);
for (let i = 0, x = 1; i < 255; i++) {
  EXP[i] = x; LOG[x] = i;
  x <<= 1; if (x & 0x100) x ^= 0x11d;
}
for (let i = 255; i < 512; i++) EXP[i] = EXP[i - 255];
const mul = (a, b) => (a && b ? EXP[LOG[a] + LOG[b]] : 0);
const inv = (a) => EXP[255 - LOG[a]];

const K = 4, M = 2;
// Encoding matrix: identity rows (data shards are stored as-is) on top of Cauchy rows.
// Any K rows of this matrix form an invertible matrix, which is what makes
// "any K of the K + M shards are enough" true.
const ROWS = [];
for (let i = 0; i < K; i++) ROWS.push([...Array(K)].map((_, j) => (i === j ? 1 : 0)));
for (let i = 0; i < M; i++) ROWS.push([...Array(K)].map((_, j) => inv((K + i) ^ j)));

function encode(bytes) {
  const size = Math.ceil(bytes.length / K);
  const data = [...Array(K)].map((_, s) =>
    [...Array(size)].map((_, i) => bytes[s * size + i] ?? 0));   // pad the last shard
  return ROWS.map((row) => [...Array(size)].map((_, i) =>
    row.reduce((acc, c, j) => acc ^ mul(c, data[j][i]), 0)));
}

function invert(mat) {                       // Gauss-Jordan elimination in GF(256)
  const n = mat.length;
  const a = mat.map((r, i) => [...r, ...[...Array(n)].map((_, j) => (i === j ? 1 : 0))]);
  for (let c = 0; c < n; c++) {
    const p = a.findIndex((r, i) => i >= c && r[c] !== 0);
    [a[c], a[p]] = [a[p], a[c]];
    const f = inv(a[c][c]);
    a[c] = a[c].map((v) => mul(v, f));
    for (let r = 0; r < n; r++) {
      if (r !== c && a[r][c]) {
        const g = a[r][c];
        a[r] = a[r].map((v, j) => v ^ mul(g, a[c][j]));
      }
    }
  }
  return a.map((r) => r.slice(n));
}

function decode(shards, length) {            // shards: array with null for missing ones
  const have = shards.map((s, i) => (s ? i : -1)).filter((i) => i >= 0).slice(0, K);
  if (have.length < K) throw new Error('not enough shards');
  const dec = invert(have.map((i) => ROWS[i]));
  const size = shards[have[0]].length;
  const data = dec.map((row) => [...Array(size)].map((_, b) =>
    row.reduce((acc, c, j) => acc ^ mul(c, shards[have[j]][b]), 0)));
  return data.flat().slice(0, length);
}

const CRC_T = [...Array(256)].map((_, n) => {
  let c = n;
  for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1;
  return c >>> 0;
});
const crc32 = (bytes) => {
  let c = 0xffffffff;
  for (const b of bytes) c = CRC_T[(c ^ b) & 0xff] ^ (c >>> 8);
  return ((c ^ 0xffffffff) >>> 0).toString(16).padStart(8, '0');
};

const text = 'invoice-2024-03.pdf: total 1,250.00 EUR, paid';
const original = [...text].map((ch) => ch.charCodeAt(0));
const shards = encode(original);
const sums = shards.map(crc32);
console.log(`object ${original.length} bytes -> ${K}+${M} shards of ${shards[0].length} bytes,`,
  `stored ${(shards.length * shards[0].length / original.length).toFixed(2)}x`);
shards.forEach((s, i) => console.log(`  shard ${i} (${i < K ? 'data' : 'parity'}) crc ${sums[i]}`));

// 1. Two nodes die: shards 1 and 4 are gone.
const lost = shards.map((s, i) => (i === 1 || i === 4 ? null : s));
const back = String.fromCharCode(...decode(lost, original.length));
console.log('lost shards 1 and 4, decoded:', JSON.stringify(back), back === text ? 'OK' : 'BAD');
try { decode(lost.map((s, i) => (i === 0 ? null : s)), original.length); }
catch (e) { console.log('lost shards 0, 1 and 4:', e.message); }

// 2. Bit rot: one byte of shard 2 flips on disk. Nothing errors; only the checksum knows.
const disk = shards.map((s) => [...s]);
disk[2][3] ^= 0x20;
const bad = disk.map((s, i) => (crc32(s) === sums[i] ? null : i)).filter((i) => i !== null);
console.log('scrubber: checksum mismatch on shard(s)', bad.join(', '));
const usable = disk.map((s, i) => (bad.includes(i) ? null : s));
const rebuilt = encode(decode(usable, original.length));
disk[2] = rebuilt[2];
console.log('repaired shard 2 crc', crc32(disk[2]), crc32(disk[2]) === sums[2] ? 'matches' : 'BAD');
```

```output
object 45 bytes -> 4+2 shards of 12 bytes, stored 1.60x
  shard 0 (data) crc 121e7ba8
  shard 1 (data) crc bc842f96
  shard 2 (data) crc 00e6f3ea
  shard 3 (data) crc f5084bc1
  shard 4 (parity) crc 0bdf0175
  shard 5 (parity) crc d1a9289f
lost shards 1 and 4, decoded: "invoice-2024-03.pdf: total 1,250.00 EUR, paid" OK
lost shards 0, 1 and 4: not enough shards
scrubber: checksum mismatch on shard(s) 2
repaired shard 2 crc 00e6f3ea matches
```

Walk through it. The `EXP` and `LOG` tables make multiplication in GF(256) a table lookup; addition in this field is XOR. The encoding matrix has an identity block, so shards 0 to 3 are the original bytes (a **systematic** code, which is why healthy reads need no decoding), and a Cauchy block that produces the two parity shards. Decoding picks any 4 surviving rows of the matrix, inverts that 4 × 4 matrix and multiplies it by the surviving shards to recover the data. Losing shards 1 and 4 works; losing three exceeds m = 2 and fails, exactly as the theory says. The overhead printed is 1.60x rather than the theoretical 1.5x because 45 bytes do not divide evenly into 4 shards, so the last shard is padded; at real chunk sizes padding is negligible. The second half shows why checksums are essential: a flipped bit raises no error on read, and without a stored CRC per shard the decoder would happily produce wrong bytes. Knowing *which* shard is bad turns corruption into an ordinary erasure that the code can repair. Try losing shards 2 and 5, or flipping a byte in a parity shard.

### Placement across failure domains

Redundancy only helps if fragments do not fail together. A **failure domain** is a set of components that can fail as one: a disk, a server (power supply, motherboard), a rack (top-of-rack switch, power distribution), a zone (a data center or building), a region. The placement rule is: **never put more fragments of one chunk in a single failure domain than the code can lose.** For RS(6, 3) across three zones, that means 3 fragments per zone, so losing a whole zone loses exactly 3 and the chunk survives. Inside each zone, the 3 fragments go to different racks.

Placement also balances **capacity** (fill disks evenly, avoid nearly full disks), **load** (do not send all new writes to the one empty disk added yesterday, which would make it a hotspot) and **correlated risk** (disks from the same batch, bought on the same day, tend to fail close together, so mix batches across a stripe).

### Hands-on: placement decides survival

The program stores 10,000 objects with 4 + 2 coding on 12 nodes in 4 racks, once with random placement and once with a rule of at most 2 fragments per rack, then fails a rack. It also computes durability for three schemes under a simple model.

```js title="placement.js"
// Where fragments live matters as much as how many there are. 12 storage nodes sit in
// 4 racks. Each object is stored as 6 fragments (4 data + 2 parity, any 4 rebuild it).
// We place 10,000 objects two ways and then lose a whole rack.
let seed = 7;
const rand = () => ((seed = (seed * 1103515245 + 12345) % 2147483648) / 2147483648);
const shuffle = (a) => {
  for (let i = a.length - 1; i > 0; i--) {
    const j = Math.floor(rand() * (i + 1));
    [a[i], a[j]] = [a[j], a[i]];
  }
  return a;
};
const nodes = [...Array(12)].map((_, i) => ({ id: i, rack: Math.floor(i / 3) }));
const K = 4, N = 6;

const randomPlacement = () => shuffle([...nodes]).slice(0, N);
function rackAwarePlacement() {          // at most N - K = 2 fragments in any one rack
  const perRack = {};
  return shuffle([...nodes]).filter((n) => {
    perRack[n.rack] = (perRack[n.rack] ?? 0) + 1;
    return perRack[n.rack] <= N - K;
  }).slice(0, N);
}

for (const [name, place] of [['random', randomPlacement], ['rack-aware', rackAwarePlacement]]) {
  const objects = [...Array(10000)].map(place);
  for (const deadRack of [0, 2]) {
    const lost = objects.filter((frags) =>
      frags.filter((n) => n.rack !== deadRack).length < K).length;
    console.log(`${name.padEnd(10)} rack ${deadRack} down: ${lost} of 10000 objects unreadable`);
  }
}

// Durability arithmetic for independent disk failures. p = chance a given disk fails
// before a lost fragment is rebuilt (1% annual failure rate, 24-hour repair window).
const p = 0.01 / 365;
const choose = (n, k) => { let r = 1; for (let i = 1; i <= k; i++) r = r * (n - k + i) / i; return r; };
const lossPerWindow = (n, tolerate) => {
  let s = 0;
  for (let f = tolerate + 1; f <= n; f++) s += choose(n, f) * p ** f * (1 - p) ** (n - f);
  return s;
};
console.log('scheme          overhead  survives  P(loss) per stripe per year');
for (const [name, n, k] of [['3x replication', 3, 1], ['RS(6,3)', 9, 6], ['RS(10,4)', 14, 10]]) {
  const perYear = lossPerWindow(n, n - k) * 365;
  console.log(`${name.padEnd(16)}${(n / k).toFixed(2).padStart(6)}x  ${String(n - k).padStart(8)}` +
    `  ${perYear.toExponential(1)}`);
}
```

```output
random     rack 0 down: 815 of 10000 objects unreadable
random     rack 2 down: 953 of 10000 objects unreadable
rack-aware rack 0 down: 0 of 10000 objects unreadable
rack-aware rack 2 down: 0 of 10000 objects unreadable
scheme          overhead  survives  P(loss) per stripe per year
3x replication    3.00x         2  7.5e-12
RS(6,3)           1.50x         3  2.6e-14
RS(10,4)          1.40x         4  1.1e-17
```

With random placement, about 9% of objects happen to have 3 of their 6 fragments in the failed rack (the exact chance is C(9,3) / C(12,6) = 84 / 924 ≈ 9.1%), and they become unreadable, even though the code could tolerate 2 losses. With rack-aware placement, none are affected. The same code, the same disks; only placement changed.

The durability table uses a deliberately simple model: disks fail independently, each with probability p during one repair window, and a stripe is lost if more fragments fail in one window than the code tolerates. Under that model erasure coding beats replication on both overhead and durability. Treat the absolute numbers with suspicion: real data loss is dominated by things this model ignores, such as correlated failures (a power event in a rack, a bad firmware update across a disk model), software bugs that write wrong data everywhere at once, operator errors and slow repair. That is why real systems add placement across zones, staged rollouts, checksums everywhere and fast repair, and why published durability figures are design targets under stated models, not guarantees.

### Comparing redundancy schemes

| Scheme | Storage overhead | Losses tolerated | Read cost | Repair reads per lost fragment | Write latency | Choose this when... |
|---|---|---|---|---|---|---|
| 3x replication | 3.0x | 2 | 1 node | 1 fragment-sized read | Lowest | Hot, small or latency-critical data; metadata |
| RS(6, 3) | 1.5x | 3 | 6 nodes (or 7 hedged) | 6 | Higher (encode, 9 writes) | General warm and large data |
| RS(10, 4) | 1.4x | 4 | 10 nodes | 10 | Higher | Cold or archival data where repair is rare and capacity cost dominates |
| LRC (for example 12 data, 2 local, 2 global) | About 1.33x | Any 3, and many 4-loss patterns | 12 nodes | Often 6 (local group) | Higher | Very large fleets where repair traffic dominates |
| Replicate hot, erasure-code later | Starts 3x, ends 1.4-1.5x | Varies over time | Varies | Varies | Low at first | Data that is hot when new and rarely read later, such as photos |

## Consistency, Checksums & Repair {#d10-object-consistency-repair}

An object store must never return a half-written object, should return the latest object after a successful write, and must notice and fix damage before it becomes loss. This section covers the **commit point** that gives atomic, read-after-write behaviour; **conditional writes** for safe concurrent updates; **garbage collection** of bytes nobody references; **end-to-end checksums** and **scrubbing**; and **prioritised repair** after failures.

### The metadata commit point

The write protocol from the high-level design has a specific order: write all fragments first, under fresh ids no reader knows about; then, in one atomic operation, write the metadata record that points at them. That metadata write is the **commit point**. Consider what a crash does at each moment:

- **Crash while writing fragments.** No metadata points at them. Readers still see the previous version (or 404). The fragments are **orphans** and will be collected.
- **Crash after fragments, before metadata.** Same result: orphans, no visible change. The client got no `200`, so it retries, which creates new fragments under new ids.
- **Crash after metadata, before replying.** The object is committed and visible. The client did not see the `200` and may retry; the retry writes the same content again as a new version, which is harmless for a whole-object PUT (and a conditional `If-None-Match: *` retry will get `412` and can check the existing object).

At no point can a reader see a mix of old and new bytes, because a reader always starts from a single metadata record whose fragments were all durable before it was written. This is the same idea as a database writing data pages before the commit record, or copy-on-write file systems swapping a root pointer.

**Read-after-write** follows from the metadata plane being linearizable ([[d4-linearizability-serializability]]): once the commit returns, every later lookup sees it. S3 provided only eventual consistency for overwrites and deletes for its first fourteen years and has given strong read-after-write consistency for PUTs, DELETEs and LISTs since December 2020, without a price or performance change. Before that, applications built extra consistency layers on top. The lesson: strong consistency at the metadata layer is achievable at very large scale, and users value it.

### Conditional writes

Two clients that both read version 1, modify it and write it back cause a **lost update**: the second write silently replaces the first. Object stores solve this the way HTTP does, with **preconditions**:

- `If-None-Match: *` → write only if no object exists at the key. Used for "create once" (for example a lock file or the first write of an idempotent upload).
- `If-Match: "<ETag>"` → write only if the current object's ETag is the one I read. Otherwise `412 Precondition Failed`, and the client re-reads and retries.

Because the check and the write are one atomic operation in the metadata partition that owns the key, this is a compare-and-set. It gives applications optimistic concurrency control without locks. (S3 added `If-None-Match` for writes in 2024 and `If-Match` later that year; before that, clients needed an external lock service.)

**Versioning** changes what overwrite and delete mean. With versioning on, each PUT adds a version and makes it current; DELETE adds a **delete marker** that hides the object; reading or restoring an older version stays possible. Old versions keep consuming storage until lifecycle rules expire them. Versioning is the main protection against application bugs and accidental deletes, which are a bigger real-world cause of data loss than disk failures.

### Garbage collection

Overwrites, deletes (without versioning or after version expiry), failed writes and abandoned multipart uploads all leave fragments that no committed metadata references. The **garbage collector** finds and frees them. Two approaches:

- **Reference tracking**: when metadata drops a reference (overwrite, delete), write the chunk id to a `gc_candidates` table in the same atomic operation. The collector processes that table.
- **Mark and sweep**: periodically list all chunk ids referenced by metadata (mark), compare with chunk ids present on storage nodes (sweep), and free the difference. This also catches orphans from crashed writes, which never had a reference to drop.

The critical rule is a **grace period**: never delete an unreferenced fragment younger than the longest possible write. A PUT that has written its fragments but not yet committed looks exactly like an orphan; deleting its fragments would make the commit point to data that no longer exists. Likewise, an in-progress GET may hold a chunk list from a version that was just overwritten, so freed fragments should not be reused immediately. Multipart uploads that are never completed are cleaned up by lifecycle rules after a configured number of days.

### Hands-on: the commit point and garbage collection

```js title="commit-point.js"
// The metadata record is the commit point of an object write. Data fragments are written
// first under a fresh id; the object exists only once metadata points at them. Crashes
// leave orphans (never wrong answers), and a garbage collector removes them later.
// Conditional writes (If-Match on the version) stop two writers from silently clobbering.
const chunks = new Map();          // chunkId -> { bytes, writtenAt }
const meta = new Map();            // "bucket/key" -> { version, chunkId, etag }
let clock = 0, nextChunk = 1, nextVersion = 1;

function put(path, body, { ifMatch, crashAfterData = false } = {}) {
  clock++;
  const chunkId = 'c' + nextChunk++;
  chunks.set(chunkId, { bytes: body, writtenAt: clock });   // step 1: data, durable
  if (crashAfterData) return `PUT ${path}: crashed after writing ${chunkId}`;
  const cur = meta.get(path);                                // step 2: atomic commit
  if (ifMatch !== undefined && cur?.version !== ifMatch) {
    return `PUT ${path}: 412 Precondition Failed (current v${cur?.version}, ` +
      `expected v${ifMatch}); ${chunkId} left for GC`;
  }
  const version = nextVersion++;
  meta.set(path, { version, chunkId, etag: body.length + '-' + version });
  return `PUT ${path}: 200 v${version} -> ${chunkId}`;
}
function get(path) {
  const m = meta.get(path);
  return m ? `GET ${path}: v${m.version} "${chunks.get(m.chunkId).bytes}"` : `GET ${path}: 404`;
}
function gc(graceTicks) {
  const live = new Set([...meta.values()].map((m) => m.chunkId));
  const removed = [];
  for (const [id, c] of chunks) {
    // Never delete young unreferenced chunks: their write may still be about to commit.
    if (!live.has(id) && clock - c.writtenAt >= graceTicks) { chunks.delete(id); removed.push(id); }
  }
  return `GC at t=${clock}: removed [${removed.join(', ')}], ${chunks.size} chunks remain`;
}

console.log(put('photos/cat.jpg', 'meow-v1'));
console.log(get('photos/cat.jpg'));                       // read-after-write
console.log(put('photos/cat.jpg', 'meow-v2', { crashAfterData: true }));
console.log(get('photos/cat.jpg'));                       // still the old, complete object
console.log(put('photos/cat.jpg', 'edit-by-ana', { ifMatch: 1 }));
console.log(put('photos/cat.jpg', 'edit-by-bo', { ifMatch: 1 }));   // stale version
console.log(get('photos/cat.jpg'));
console.log(put('photos/dog.jpg', 'woof'));
console.log(gc(3));
console.log(gc(1));
```

```output
PUT photos/cat.jpg: 200 v1 -> c1
GET photos/cat.jpg: v1 "meow-v1"
PUT photos/cat.jpg: crashed after writing c2
GET photos/cat.jpg: v1 "meow-v1"
PUT photos/cat.jpg: 200 v2 -> c3
PUT photos/cat.jpg: 412 Precondition Failed (current v2, expected v1); c4 left for GC
GET photos/cat.jpg: v2 "edit-by-ana"
PUT photos/dog.jpg: 200 v3 -> c5
GC at t=5: removed [c1, c2], 3 chunks remain
GC at t=5: removed [c4], 2 chunks remain
```

The crashed PUT wrote chunk `c2` but never committed, so readers still get the complete v1. Ana and Bo both read v1 and try to update it; Ana's conditional write wins, and Bo's fails with `412` instead of silently replacing Ana's edit. The first collection, with a grace period of 3 ticks, frees `c1` (replaced by Ana's write, and this bucket has no versioning) and the orphan `c2`, but leaves Bo's rejected chunk `c4` because it is only 1 tick old and could, as far as the collector knows, belong to a write still in progress. Only a later pass with a shorter age threshold frees it. Version numbers here are one counter for simplicity; a real store uses per-key version ids and ETags.

### Checksums end to end

Disks, memory, network cards and software all corrupt data occasionally, and much of that corruption is **silent**: the read succeeds and returns wrong bytes. At petabyte scale, "occasionally" means regularly. The defence is checksums at every boundary, verified at every hop:

1. The **client** computes a checksum (for example CRC32C or SHA-256; S3 supports several algorithms) and sends it with the PUT.
2. The **front end** computes it again while receiving and rejects the upload on mismatch, so corruption in transit never becomes stored data.
3. Each **fragment** is stored with its own checksum; storage nodes verify it on every read.
4. On GET, the front end verifies fragment checksums before decoding, and the client can verify the whole-object checksum.

The ETag is often but not always a content hash: for S3 multipart uploads it is not the MD5 of the object, so clients should use explicit checksum headers for integrity rather than assuming ETag semantics.

### Scrubbing

Checksums only detect corruption in data that is read, and some data is not read for years. **Scrubbers** read every fragment in the background on a schedule (for example every few weeks), verify checksums, and report mismatches to the repair system. The schedule is a trade-off: faster scrubbing finds damage sooner (shrinking the window in which a second failure could cause loss) but competes with user traffic for disk bandwidth. Scrubbers run at low priority and back off when nodes are busy.

### Repair

Repair turns "degraded" back into "healthy". Its steps:

1. **Detect.** Storage nodes heartbeat to the cluster manager. A node missing heartbeats is marked suspect, and after a **grace period** (often tens of minutes) marked dead. The delay avoids rebuilding terabytes because a server rebooted for a kernel update. Failed disks and scrubber findings are reported directly.
2. **Find affected chunks.** The metadata plane (or an index of fragment locations by node) lists chunks with fragments on the failed disk.
3. **Prioritise.** A chunk with one fragment missing out of RS(6, 3) has two more losses of margin; a chunk missing three has none. The repair queue orders chunks by remaining redundancy, so the most endangered data is rebuilt first. This single rule does more for real durability than any code parameter.
4. **Rebuild.** A repair worker reads k surviving fragments, decodes the missing ones, writes them to new nodes chosen by the placement rules, verifies checksums and updates the chunk's locations in metadata.
5. **Throttle.** Repair traffic (84 TB per failed disk here) is rate-limited so it does not starve user traffic, but raised automatically when a chunk's remaining redundancy gets low.

```mermaid title="Repair loop: detect, find, prioritise by remaining redundancy, rebuild, update"
flowchart LR
  H[Heartbeats and scrubbers] --> D{"Node dead after grace period, or fragment bad?"}
  D -- yes --> F[List affected chunks]
  F --> Q[["Repair queue ordered by fragments left"]]
  Q --> W[Repair workers]
  W --> R[Read k fragments and decode]
  R --> P[Write to new nodes per placement rules]
  P --> U[Update chunk locations in metadata]
```

What to notice: repair is a pipeline with a priority queue at its centre, and it ends with a metadata update. Until that update commits, readers keep using the surviving fragments, so repair needs no coordination with the request path.

### Consistency and repair choices

| Choice | Latency | Consistency | Cost | Complexity | Failure behaviour | Choose this when... |
|---|---|---|---|---|---|---|
| Ack PUT after all k + m fragments | Higher, waits for slowest | Full redundancy at commit | Same | Low | A slow node delays writes | Durability over latency |
| Ack after k + 1 fragments, repair the rest | Lower | Reduced redundancy briefly | Same | Medium | Small window of lower margin | Latency-sensitive writes, fast repair |
| Strongly consistent metadata | Small consensus cost | Read-after-write, consistent LIST | Moderate | High | Range unavailable without majority | Default for modern object stores |
| Eventually consistent metadata | Lowest | Stale reads and lists possible | Lower | Medium | Always writable | Rarely worth it today |
| Short dead-node grace period | Repairs start fast | n/a | Much more repair traffic | Low | Reboots cause rebuild storms | Small clusters with little data per node |
| Longer grace period plus priority repair | Repairs start later | n/a | Less wasted traffic | Medium | Brief windows of reduced margin | Large clusters with dense disks |

## Scaling and bottlenecks

- **Metadata hot spots.** Sequential keys (timestamps, incrementing ids) concentrate writes in one range partition. The store splits hot ranges automatically; designs that write very fast can spread keys with a short hash prefix, at the cost of prefix listing by time.
- **LIST cost.** Listing huge buckets page by page is a range scan; it must not lock or slow writes. Inventory jobs that list everything are better served by a periodic export of the key space than by billions of LIST calls.
- **Small objects.** Their cost is per object (metadata record, request handling), not per byte. Packing, replication instead of erasure coding, and caching of hot small objects keep them cheap.
- **Front-end bandwidth.** Front ends stream all bytes; they scale horizontally and are placed close to storage nodes to limit cross-zone traffic. Presigned URLs let clients talk to the service directly instead of through application servers.
- **Repair storms.** Losing a whole rack triggers repair of every chunk it touched at once. Throttles, priority queues and spreading each disk's fragments across many peers (so many nodes share the rebuild) keep it bounded.
- **Capacity growth.** New nodes start empty. A rebalancer moves fragments slowly so new disks fill without becoming write hotspots.
- **Tiers.** Lifecycle rules move cold data to denser, cheaper tiers (higher erasure-coding ratios, slower disks, or tape-like archival storage) where retrieval may take minutes or hours.

## Failure walkthroughs

### A storage node dies during a PUT

1. The front end is writing 9 fragments of a chunk; the write to one node times out.
2. It asks the placement service for a replacement node in a valid failure domain and writes that fragment there, or, if configured, commits with 8 of 9 fragments and enqueues a repair for the ninth.
3. The commit happens only after the required number of fragments are durable. If too many targets fail, the PUT fails with a `5xx`, the written fragments become orphans, and the client retries.

### A whole zone goes offline

1. With 3 fragments per zone for RS(6, 3), every chunk still has 6 fragments in the other two zones: reads continue, decoding where data fragments were in the lost zone (more CPU, higher latency).
2. Metadata partitions replicated across three zones keep a majority and continue.
3. Writes either continue with fragments placed only in the two surviving zones (degraded placement, repaired when the zone returns) or are refused, depending on policy. Many systems continue and track "placement debt".
4. Repair does not start for the whole zone immediately; a zone outage is usually temporary, and rebuilding a third of all data would take days and saturate the network. If the zone is declared lost, repair runs in priority order.

### Silent corruption on a disk

1. A scrubber reads fragment f3 of chunk c88 and finds a checksum mismatch. The disk reports no error.
2. The scrubber reports it; repair treats f3 as missing, reads k healthy fragments, rebuilds f3 to a new location, and updates metadata.
3. If the same disk produces several mismatches, it is drained and replaced.
4. A user reading c88 in the meantime is safe: the front end verifies fragment checksums and decodes from other fragments if f3 is bad.

### A metadata partition loses its leader

1. The Raft group elects a new leader within seconds; in-flight writes to that key range may time out and be retried by clients.
2. Keys in other partitions are unaffected.
3. A PUT whose fragments were written but whose commit was in flight either committed (visible after the election) or did not (fragments become orphans). Clients retrying with `If-None-Match` or checking the ETag avoid surprises.

### A bug deletes objects

1. A client application deletes millions of objects by mistake.
2. With versioning enabled, the deletes only added delete markers; removing the markers restores the objects.
3. Without versioning, the metadata records are gone, but the GC grace period means fragments still exist for a while; recovery from fragments is possible only with special tooling. This is why versioning, delete protection and delayed GC matter more in practice than an extra parity fragment.

## Trade-offs and alternatives

| Decision | Options | Guidance |
|---|---|---|
| Redundancy | Replication, Reed-Solomon, LRC, hot-then-cold | Replicate metadata and hot small data; erasure-code bulk data; use LRC at very large scale |
| Metadata store | Relational, range-partitioned key-value with consensus, hash-partitioned | Range-partitioned with consensus for listing and strong consistency |
| Placement | Stored per chunk, or computed (CRUSH-like) | Stored is simpler to operate; computed saves metadata but moves data on topology changes |
| Small objects | Per-object fragments, packed volumes, replicated | Pack and replicate small objects; erasure-code sealed segments |
| Consistency | Strong, eventual | Strong for objects and LIST; bucket configuration can be cached |
| Write acknowledgement | All fragments, quorum plus repair | All fragments unless write latency is critical |
| Deletion | Immediate, versioned with lifecycle | Versioning plus lifecycle for anything valuable |

## In real systems

Amazon S3, Google Cloud Storage and Azure Blob Storage are the best-known managed object stores; all three offer strong consistency for object operations today. Azure's published design describes a stream layer that stores data in large append-only extents with replication, later erasure-coded with local reconstruction codes. Facebook's Haystack paper describes packing photos into large volume files with an in-memory index, and its f4 paper describes moving warm data to Reed-Solomon coding. Ceph stores objects in RADOS using the CRUSH placement function and supports both replication and erasure-coded pools. MinIO is an S3-compatible store that erasure-codes objects across sets of drives. HDFS added erasure coding in version 3 with policies such as RS-6-3. Each made the same split as this lesson: a consistent metadata layer and a durable, redundant data layer.

## Common mistakes

1. **One system for metadata and data.** Putting bytes in the metadata database (or metadata in flat files next to the bytes) loses either scale or consistency.
2. **Hash-partitioned metadata with LIST.** Prefix listings become scatter-gather across every partition.
3. **Counting copies, ignoring placement.** Three replicas in one rack are one rack failure away from loss.
4. **No checksums per fragment.** Erasure decoding of a corrupted fragment silently produces wrong data.
5. **Garbage collection without a grace period.** Deleting "orphans" that belong to in-flight writes creates committed objects that point at nothing.
6. **Repair in arrival order.** Chunks one failure away from loss wait behind chunks with plenty of margin.
7. **Instant repair on node loss.** Every reboot triggers terabytes of rebuild traffic.
8. **Quoting durability as a guarantee.** Durability figures are model-based design targets; correlated failures, bugs and operator errors dominate real losses.
9. **Erasure-coding tiny objects one by one.** Nine network writes and nine records for 4 KB.

## Interview perspective

### A 45-minute walkthrough

| Time | Phase | What to say and draw |
|---|---|---|
| 0-5 min | Clarify | Object sizes, read/write ratio, durability target, consistency (read-after-write?), versioning, listing, multi-region |
| 5-10 min | Requirements and estimates | 50 PB logical; 17k PUT/s and 175k GET/s peak; 75 PB raw with 1.5x EC vs 150 PB replicated; 5,400 disks; one disk failure a week; 84 TB repair reads; 50 TB metadata |
| 10-15 min | API and data model | PUT/GET/HEAD/DELETE/LIST, multipart, ETags and conditional headers; buckets, objects, chunks, uploads |
| 15-22 min | High-level design | Front ends, metadata plane, placement service, storage nodes, background services. Walk a PUT to its commit point and a GET |
| 22-35 min | Deep dives | Why the planes are separate and how metadata is range-partitioned with consensus; replication vs RS vs LRC with failure domains; commit point, conditional writes, GC, checksums, scrubbing, prioritised repair |
| 35-42 min | Failures and scale | Node, zone, corruption, metadata leader loss, accidental deletes; hot prefixes, small objects, repair storms |
| 42-45 min | Wrap up | Metrics: durability margin distribution, repair queue depth, scrub coverage, p99 latency, metadata partition load; evolution to tiers and multi-region replication |

### Questions and follow-ups

- **"How do you get eleven nines?"** Erasure coding across zones, placement that respects failure domains, checksums everywhere, scrubbing, fast prioritised repair, and versioning against human error; then show the arithmetic and its limits.
- **"Why not just use three replicas?"** Twice the disks for this workload; say when replication is still right (metadata, hot small objects).
- **"How is LIST strongly consistent?"** It reads the same linearizable, range-partitioned metadata as GET; a committed PUT is in the index before its `200`.
- **"What happens when two clients write the same key?"** Last committed wins by default; conditional writes with ETags give compare-and-set.
- **"How do you handle a 5 TB upload?"** Multipart with parallel, retryable parts, each chunked and encoded independently; completion commits the part list atomically.
- **"How do you delete data safely?"** Metadata first, GC later with a grace period; versioning and lifecycle rules.
- **"How would you add a second region?"** Asynchronous replication of committed objects per bucket rule, with versioning so conflicts resolve to the latest version; strong consistency stays within a region.

**Strong signals:** separating metadata and data with a clear commit point, doing the overhead and repair arithmetic, placing fragments by failure domain, and mentioning silent corruption. **Mistakes that cost candidates:** storing objects in a database, ignoring LIST, assuming replicas in random places are safe, and no plan for repair.

## Tests

```quiz
Q: Why is the metadata plane range-partitioned rather than hash-partitioned?
- [ ] Range partitioning spreads writes more evenly
- [x] LIST by prefix must return keys in order, which a range-partitioned store serves from one or a few partitions
- [ ] Hash partitioning cannot replicate data
- [ ] Range partitioning removes the need for consensus
> Keys that share a prefix sit next to each other in a range-partitioned store, so a prefix listing is a short range scan. With hashing, every LIST would query every partition and merge results. Range partitioning actually spreads sequential writes worse (hot ranges), which is why automatic splitting is needed; replication and consensus are independent of the partitioning scheme.
```

```quiz
Q: A chunk is stored with RS(6, 3) on 9 nodes spread 3 per zone across 3 zones. One zone is lost and one more node fails in another zone. What happens to reads of that chunk?
- [ ] Reads continue, because placement puts at most 3 fragments in any zone
- [x] The chunk is unreadable: only 5 fragments remain and 6 are needed
- [ ] Reads continue from the 5 remaining fragments
- [ ] Reads continue because parity fragments count double
> RS(6, 3) needs any 6 of 9 fragments. A zone loss removes 3, leaving 6; one more failure leaves 5, below the threshold, so the chunk is unreadable until the zone returns. Zone-aware placement protects against one zone failure, not a zone plus another node; parity fragments are not worth more than data fragments, and 5 fragments cannot rebuild a chunk that needs 6. This is why repair after a zone loss is prioritised by remaining margin.
```

```quiz
Q: Estimate raw capacity. A store holds 20 PB of logical data. How much raw disk does it need with 3x replication versus RS(10, 4), and how many 16 TB disks filled to 75% does RS(10, 4) need?
- [ ] 60 PB vs 28 PB; about 1,750 disks
- [x] 60 PB vs 28 PB; about 2,330 disks
- [ ] 60 PB vs 20 PB; about 1,670 disks
- [ ] 40 PB vs 28 PB; about 2,330 disks
> Replication: 20 × 3 = 60 PB. RS(10, 4) overhead is 14 / 10 = 1.4, so 28 PB. Usable per disk: 16 TB × 0.75 = 12 TB; 28,000 TB / 12 TB ≈ 2,333 disks. 1,750 forgets the 75% fill limit; 20 PB ignores parity entirely; 40 PB is two replicas, not three.
```

```quiz
Q: A garbage collector frees every fragment not referenced by committed metadata, immediately, with no age check. What can go wrong?
- [ ] Nothing; unreferenced fragments are always garbage
- [ ] Old versions of objects become visible again
- [x] It can delete fragments of a PUT that is still in progress, so the PUT commits metadata pointing at missing data
- [ ] The collector will run too slowly to keep up
> Between writing fragments and committing metadata, a PUT's fragments look exactly like orphans. Deleting them then lets the commit succeed and point at nothing, turning a correct write into data loss. A grace period longer than the longest write prevents this. Old versions do not reappear, and speed is not the issue.
```

```quiz
Q: Which approach most improves real-world durability for a fixed amount of parity?
- [ ] Repairing failed fragments in the order failures were detected
- [x] Repairing chunks in order of how few fragments they have left
- [ ] Starting repair the instant a node misses one heartbeat
- [ ] Reading all k + m fragments on every GET
> Data is lost only when a chunk runs out of margin, so rebuilding the most endangered chunks first shrinks the time any chunk spends one failure from loss. Arrival order lets critical chunks wait behind safe ones. Instant repair on one missed heartbeat wastes bandwidth on reboots, which slows real repairs. Reading every fragment on GET adds load without restoring redundancy.
```

## Practice

### Easy: write path order

A teammate proposes this PUT: (1) write the metadata record with the new chunk ids, (2) write the fragments, (3) reply 200. Explain what can go wrong and fix the order.

> [!HINT] Hint
> Ask what a reader sees if the server crashes between steps 1 and 2.

**Solution.** If the server crashes after step 1, the committed metadata points at fragments that were never written. Every GET of that key now fails (or, worse, returns whatever happens to be at those locations if ids were reused), and the previous version is gone. The fix is to write and verify all fragments first, then commit metadata atomically, then reply. A crash before the commit leaves only orphans, which garbage collection removes after a grace period, and readers keep seeing the previous version.

### Medium: compare repair traffic

A cluster has 6,000 disks of 18 TB, each 70% full, with an annual failure rate of 1.5%. Compare yearly repair read traffic for 3x replication and RS(10, 4), and say what that means per failure if repair must finish within 12 hours.

> [!HINT] Hint
> Data per disk times reads per rebuilt fragment, times failures per year.

**Solution.** Failures per year: 6,000 × 0.015 = 90 disks. Data per failed disk: 18 × 0.7 = 12.6 TB. Replication reads one copy per lost fragment: 12.6 TB per failure, 1,134 TB per year. RS(10, 4) reads 10 fragments per lost fragment: 126 TB per failure, 11,340 TB (about 11 PB) per year. Within 12 hours, one failure needs 12.6 TB / 43,200 s ≈ 0.29 GB/s of reads with replication and about 2.9 GB/s with RS(10, 4), spread across the many disks that hold the other fragments (plus 0.29 GB/s of writes either way). Erasure coding saves capacity but multiplies repair traffic by k; this is the motivation for local reconstruction codes and for spreading each disk's fragments over many peers so the rebuild load is shared.

### Hard: add cross-region replication

Customers want each bucket optionally copied to a second region, with the copy usable for reads and as a disaster-recovery target. Writes stay in the home region. Design the replication path, its consistency, how deletes and overwrites behave, and how you would report lag.

> [!HINT] Hint
> Start from the commit point: what event says "this version exists"? Then think about ordering when the same key is written twice quickly.

**Solution.**

1. **Change feed.** Every metadata commit (new version, delete marker) appends an entry to a per-partition change log, in commit order, as part of the same atomic operation (the outbox pattern, [[d4-outbox-cdc]]).
2. **Replicators.** Workers in the home region read each partition's log, copy the object bytes to the destination region's front ends (which encode and place them with the destination's own redundancy), and then commit the same version id in the destination's metadata. They record their position in the log only after the destination commit succeeds, so a crash causes a repeat copy, which is idempotent because the version id is the same.
3. **Ordering.** Two writes to one key in quick succession may be replicated out of order if workers run in parallel. Because each version carries its home-region version id and commit timestamp, the destination applies "newest version wins" per key: an older version arriving late is stored as a non-current version (or skipped) instead of overwriting the newer one.
4. **Deletes.** Delete markers replicate like versions. Permanently deleting a specific version may or may not replicate, by policy; many services do not replicate permanent deletes, as protection against malicious deletion.
5. **Consistency.** The destination is eventually consistent: reads there can be seconds to minutes behind. Read-after-write holds only in the home region. Applications that need it elsewhere read from home.
6. **Lag reporting.** For each bucket, track the oldest unreplicated commit time per partition; expose replication lag and bytes pending as metrics, and per object a replication status (pending, completed, failed) visible through HEAD.
7. **Failover.** If the home region is lost, the destination can be promoted for writes, accepting the loss of unreplicated changes (the recovery point is the replication lag, [[d7-rto-rpo]]).

## Quick revision {#quick-revision}

- An object store has a flat namespace of buckets and keys, immutable whole objects, and PUT, GET (with ranges), HEAD, DELETE, LIST by prefix, multipart upload and conditional requests.
- Estimates: 50 PB logical → 150 PB replicated or 75 PB with RS(6, 3); about 5,400 20 TB disks at 70%; one disk failure a week; 84 TB of repair reads per disk with 6+3; 50 TB of metadata; 175k reads per second at peak.
- Two planes: metadata (small, many, strongly consistent, range-partitioned, replicated with consensus, on SSD) and data (huge, immutable fragments in packed volume files on dense disks).
- Range partitioning makes prefix LIST efficient and creates hot ranges, handled by automatic splits.
- Write path: chunk, encode, write fragments with checksums, then commit metadata atomically; that commit is the linearization point.
- Replication: 3x overhead, tolerates 2 losses, cheap reads and repair. RS(k, m): (k + m) / k overhead, tolerates m losses, reads k nodes, repair reads k fragments. LRC reduces repair reads.
- Placement: never more fragments of a chunk in one failure domain than the code can lose; spread across racks and zones; balance capacity and load.
- Durability numbers come from models that assume independent failures; correlated failures, bugs and human error dominate real losses.
- Conditional writes (`If-None-Match: *`, `If-Match: ETag`) give atomic create and compare-and-set. Versioning turns deletes into delete markers.
- Garbage collection: reference tracking or mark-and-sweep, always with a grace period longer than any in-flight write.
- Checksums at every hop and per fragment; scrubbers read all data periodically to find silent corruption.
- Repair: detect with a grace period, list affected chunks, rebuild in order of remaining redundancy, throttle, update metadata.

## Key takeaways {#key-takeaways}

- An object store is two systems: a strongly consistent metadata database that finds things and a redundant data plane that holds bytes; keep them separate and connect them with an atomic commit.
- Writing data first and committing metadata last makes every write all-or-nothing and gives read-after-write consistency; crashes only leave orphans for a careful garbage collector.
- Erasure coding gives more fault tolerance than replication at half the space, paid for with read fan-out, encoding CPU and much higher repair traffic.
- Redundancy protects only if placement respects failure domains; the same code can lose 9% of objects or none depending on where fragments go.
- Silent corruption is normal at scale: checksum every fragment, verify at every hop and scrub everything regularly.
- Real durability comes from prioritised, throttled repair and from protection against human and software error, not only from more parity.
