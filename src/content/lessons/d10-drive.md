---
summary: A file sync service such as Dropbox or Google Drive keeps a user's files identical across devices, uploads only what changed, never loses a version, and survives two devices editing the same file offline. This lesson designs one end to end, then goes deep on chunking, deduplication and resumable upload, on change sync and conflict resolution, and on splitting metadata from blob storage, ending with a 45-minute interview walkthrough.
difficulty: advanced
minutes: 120
objectives:
  - Estimate logical and physical storage, upload bandwidth and metadata load for a file sync service, stating every assumption
  - Explain fixed-size versus content-defined chunking, and design a resumable, deduplicating upload that never trusts a client's claim to own a block
  - Design change sync with a per-namespace journal, cursors and notifications, and resolve concurrent edits with conditional commits and conflicted copies
  - Separate a transactional metadata store from an immutable content-addressed blob store, and garbage-collect blocks safely
  - Walk through upload, sync, storage and region failures and present the design in a 45-minute interview
---

## Introduction

A **file sync and storage service** lets you put a file in a folder on your laptop and find the same file, a few seconds later, on your phone and your colleague's computer. Edit it on one device and the others update. Delete it by mistake and you can restore it. Share a folder and others see it as if it were theirs. Dropbox, Google Drive, OneDrive and iCloud Drive all solve this problem.

An analogy: think of a library that keeps one master catalogue and a warehouse. The **catalogue** records every book's title, shelf, edition and who may borrow it; it is small, carefully maintained, and every change is recorded in order. The **warehouse** holds the actual pages, in sealed numbered boxes that are never altered: a new edition gets new boxes, and boxes shared by two editions are stored once. Branch libraries (your devices) keep their own copies and ask the catalogue "what changed since entry 4,182?" to stay current. The analogy stops working at concurrency: a real library rarely has two people revising the same book at once, while a sync service must decide what happens when your laptop and phone both edit a file offline.

This problem shows up in interviews because it combines a large-object storage problem (petabytes to exabytes of immutable data) with a small-object consistency problem (a file tree that must stay correct under concurrent edits from many devices), and the key design move is to keep these two apart. This lesson follows the fixed structure of this module: requirements, estimates, API, data model, high-level design, three deep dives, scaling, failures, trade-offs and an interview walkthrough.

## Before you start

- **Object storage**: storing large immutable blobs by key, and its durability model. See [[d5-object-storage]], [[d5-block-file-object]] and [[d5-storage-durability]].
- **Presigned and multipart uploads**: letting clients upload directly to storage, in resumable parts. See [[d5-presigned-upload]] and [[d5-large-file-multipart]].
- **Transactions and relational modelling** for the file tree. See [[d5-relational]] and [[d5-data-modeling]].
- **Conflict resolution**: last-writer-wins, versions and merges. See [[d4-conflict-resolution]].
- **Long polling and notifications**: telling clients something changed. See [[d6-polling-long-polling]].
- **Sharding** by a key such as user or namespace. See [[d5-sharding]].
- **Estimation** of storage and bandwidth. See [[d8-storage]] and [[d8-bandwidth]].

## Requirements

### Functional requirements

1. **Upload and download** files of any size, from a few bytes up to tens of gigabytes, and organise them in folders.
2. **Automatic sync**: a desktop or mobile client keeps a local folder identical to the account's files, in both directions.
3. **Versions and trash**: earlier versions of a file and deleted files can be restored for some period (say 30 days or more).
4. **Sharing**: share a file or folder with other users (view or edit), or by link.
5. **Offline editing**: a device edits files while disconnected and syncs when it reconnects.

Out of scope unless asked: real-time co-editing of documents ([[d10-collaborative-docs]] covers that), full-text search across files, previews and thumbnails (mentioned as asynchronous jobs), admin and billing.

### Non-functional requirements

- **Durability above everything.** A file that was reported as uploaded must never be lost or corrupted. Object stores are typically designed for durability targets like eleven nines a year; the metadata must be just as safe, since losing the record of which blocks make a file is as bad as losing the blocks.
- **Correctness of the file tree.** Moves, renames and deletes must never leave a file in two places or nowhere, and concurrent edits must never silently discard someone's work.
- **Bandwidth efficiency.** Changing one paragraph of a 2 GB file should not re-upload 2 GB. Users on slow or metered connections notice.
- **Sync latency of seconds.** A change on one device should appear on others within a few seconds when both are online.
- **Resumable transfers.** A large upload interrupted at 90% should resume, not restart.
- **High availability for reads**, and acceptable brief unavailability for writes during failover; clients keep working offline and catch up.

## Scale estimates

Assume **500 million registered accounts** storing **10 GB each on average** (the quota may be larger, but averages of actual usage are much smaller than quotas), **100 million daily active accounts**, each uploading **20 MB** of new or changed data a day and making **100 metadata calls** a day (sync checks, listings, commits, shares).

```js title="drive-estimate.js"
// Back-of-the-envelope numbers for a file sync service. Every assumption is named.
const USERS = 500e6;               // registered accounts
const AVG_STORED_GB = 10;          // average bytes actually stored per account (not quota)
const DEDUP_SAVING = 0.3;          // share of logical bytes removed by block dedup
const STORAGE_OVERHEAD = 1.5;      // erasure coding (e.g. 6 data + 3 parity) instead of 3 copies
const DAU = 100e6;                 // accounts active per day
const UPLOAD_MB_PER_DAU = 20;      // new or changed bytes uploaded per active account per day
const META_OPS_PER_DAU = 100;      // list, sync, commit, share calls per active account per day
const FILES_PER_USER = 1000;       // file and folder rows per account
const ROW_BYTES = 500;             // path, ids, version, block list pointer, indexes
const PEAK_FACTOR = 3;
const SECONDS = 86400;

const u = (n, unit) => {
  for (const [v, s] of [[1e18, "E"], [1e15, "P"], [1e12, "T"], [1e9, "G"], [1e6, "M"], [1e3, "k"]]) {
    if (n >= v) return (n / v).toFixed(1) + " " + s + unit;
  }
  return n.toFixed(0) + " " + unit;
};
const logical = USERS * AVG_STORED_GB * 1e9;
const physical = logical * (1 - DEDUP_SAVING) * STORAGE_OVERHEAD;
console.log("logical data      ", u(logical, "B"));
console.log("physical stored   ", u(physical, "B"), " (after dedup, erasure coded)");
const ingress = DAU * UPLOAD_MB_PER_DAU * 1e6;
console.log("upload per day    ", u(ingress, "B"), " avg", u((ingress * 8) / SECONDS, "bit/s"),
  " peak", u((ingress * 8 * PEAK_FACTOR) / SECONDS, "bit/s"));
console.log("metadata ops/s     avg", u((DAU * META_OPS_PER_DAU) / SECONDS, ""),
  " peak", u((DAU * META_OPS_PER_DAU * PEAK_FACTOR) / SECONDS, ""));
console.log("metadata rows     ", u(USERS * FILES_PER_USER, ""), " size",
  u(USERS * FILES_PER_USER * ROW_BYTES, "B"));
```

```output
logical data       5.0 EB
physical stored    5.3 EB  (after dedup, erasure coded)
upload per day     2.0 PB  avg 185.2 Gbit/s  peak 555.6 Gbit/s
metadata ops/s     avg 115.7 k  peak 347.2 k
metadata rows      500.0 G  size 250.0 TB
```

What the numbers mean:

- **Storage is exabytes.** 500 million × 10 GB is 5 EB of logical data. Deduplication (assumed 30%) and erasure coding (1.5× instead of three full copies) roughly cancel, leaving about 5 EB of raw disk. At this size, the cost of each stored byte dominates the business, which is why deduplication, erasure coding and moving cold data to cheaper storage tiers matter ([[d5-data-lifecycle]]).
- **Upload bandwidth** is about 2 PB a day, 185 Gbit/s on average and over 500 Gbit/s at peak. This traffic must go straight from clients to the blob store, not through application servers.
- **Metadata calls** are about 116,000 per second on average and 350,000 at peak: a high but ordinary rate for a sharded database, provided each call touches one shard.
- **Metadata size** is about 500 billion file and folder rows, about 250 TB with indexes. Too large for one database, so the metadata store must be sharded too.

> [!NOTE] Correcting a common estimate
> A version of this problem you may meet says "500 million users × 100 GB = 50 PB". The product is 50 **exa**bytes (5 × 10^19 bytes), a thousand times more. Using average actual usage (here 10 GB) rather than the quota gives a more realistic 5 EB, which is still exabyte scale. Checking units in estimates is worth the five seconds it takes.

## API

The client talks to two different services: a metadata API for the file tree, and the blob store for bytes, via presigned URLs.

```http title="drive-api.http"
# 1. Prepare an upload: send the block hashes; learn which ones the server lacks.
POST /v1/uploads
{ "namespace_id": "ns_7", "blocks": ["9f2c...", "41aa...", "c07e..."] }
-> 200 { "upload_id": "up_55", "missing": [ { "hash": "c07e...", "put_url": "https://blobs.../c07e...?sig=..." } ] }

# 2. Client PUTs each missing block directly to the blob store with its presigned URL.

# 3. Commit the new version: succeeds only if the file is still at base_rev.
POST /v1/files/commit
{ "namespace_id": "ns_7", "path": "/plans/q3.xlsx", "base_rev": 41,
  "blocks": ["9f2c...", "41aa...", "c07e..."], "size": 10485760, "upload_id": "up_55" }
-> 200 { "file_id": "f_901", "rev": 42 }
-> 409 { "error": "conflict", "current_rev": 42 }

# Sync: list changes since a cursor; long-poll to wait for the next change.
GET /v1/changes?namespace_id=ns_7&cursor=4182      -> { "entries": [...], "cursor": 4190 }
GET /v1/changes/wait?cursor=4190&timeout=60       -> { "changes": true }

# Download: metadata gives block hashes; each block via a short-lived signed URL.
GET /v1/files/f_901?rev=42                         -> { "blocks": [...], "urls": [...] }

POST /v1/shares  { "path": "/plans", "grantee": "u_88", "role": "editor" }
```

Three design choices stand out. Uploads are a **two-phase** protocol (send bytes, then commit metadata), so a half-finished upload never becomes a visible half-file. The commit carries **`base_rev`**, the revision the client's edit was based on; the server accepts it only if the file has not changed since, which is how conflicts are detected. And the **change feed with a cursor** is how every device learns what to download, rather than listing whole folders.

## Data model

```sql title="metadata schema (relational, sharded by namespace_id)"
-- A namespace is a root: one user's account or one shared folder.
CREATE TABLE namespaces (namespace_id BIGINT PRIMARY KEY, owner_id BIGINT, kind TEXT);

-- The tree. Parent pointers make moves and renames a one-row update.
CREATE TABLE files (
  namespace_id BIGINT, file_id BIGINT, parent_id BIGINT, name TEXT,
  is_dir BOOLEAN, latest_rev BIGINT, deleted_at TIMESTAMP,
  PRIMARY KEY (namespace_id, file_id),
  UNIQUE (namespace_id, parent_id, name)          -- no two items with one name in a folder
);

-- Every version of every file: an ordered list of block hashes.
CREATE TABLE file_versions (
  namespace_id BIGINT, file_id BIGINT, rev BIGINT,
  size BIGINT, block_hashes BYTEA,                  -- 32-byte SHA-256 each, in order
  device_id TEXT, created_at TIMESTAMP,
  PRIMARY KEY (namespace_id, file_id, rev)
);

-- Ordered change journal per namespace: the source for sync cursors.
CREATE TABLE journal (
  namespace_id BIGINT, journal_id BIGINT, file_id BIGINT, rev BIGINT, op TEXT,
  PRIMARY KEY (namespace_id, journal_id)
);

-- Who can see which namespace (shared folders are mounted into members' trees).
CREATE TABLE memberships (namespace_id BIGINT, user_id BIGINT, role TEXT, mount_path TEXT,
  PRIMARY KEY (namespace_id, user_id));
```

The **blob store** is a separate system: a key-value store of immutable blocks, keyed by the block's SHA-256 hash, replicated or erasure coded across machines and data centres. A separate **block index** records which blocks exist (and, depending on the garbage-collection design, reference information).

Why each choice:

- **Namespace as the shard key.** Every operation (list a folder, commit a file, read the journal) is inside one namespace, so it touches one shard, and a transaction can update the tree, the version and the journal together. Shared folders are their own namespaces, so sharing does not require cross-shard transactions.
- **Parent pointers.** Moving a folder with 50,000 files changes one row (the folder's `parent_id`), not 50,000 paths. Paths are computed when needed.
- **A version is a block list.** Since blocks are immutable and named by content, a version is fully described by the ordered list of hashes, which is small (about 32 bytes per block).
- **A journal per namespace** gives every change a position, so a device can ask "what changed after position 4,182?" and get an exact, ordered answer.

## High-level design

```mermaid title="File sync: metadata, blocks and notifications"
flowchart LR
  D1[Desktop client] --> API[Metadata API]
  M[Mobile client] --> API
  API --> MDB[("Metadata DB, sharded by namespace")]
  API --> BI[("Block index")]
  D1 --> BS[("Blob store")]
  M --> BS
  API --> EV[["Change events"]]
  EV --> NS[Notification service]
  NS --> D2[Other devices]
  EV --> JOBS["Async jobs: previews, virus scan, search"]
  CDN[CDN for public links] --> BS
```

What to notice: bytes never pass through the metadata API. Clients upload and download blocks directly to and from the blob store using short-lived signed URLs the API hands out, and the API handles only small requests. The notification service does not carry file data either; it only tells other devices "your namespace changed", and they pull the details through the API.

The flow when a user saves a file on their laptop:

1. The desktop client notices the change (file system events), splits the file into blocks and hashes each block.
2. It asks the API which of those hashes the server is missing, and gets presigned upload URLs for them.
3. It uploads the missing blocks directly to the blob store, in parallel, retrying any that fail.
4. It commits the new version with `base_rev`. In one transaction the API checks the revision, inserts the version, updates the file row and appends a journal entry.
5. A change event goes to the notification service, which tells the user's other online devices (and members of a shared folder) that the namespace changed.
6. Each of those devices calls `GET /v1/changes` from its cursor, learns which files changed and their new block lists, downloads only the blocks it lacks, and assembles the file locally.

## Chunking, deduplication and multipart upload {#d10-drive-chunking-dedup}

**Chunking** splits a file into pieces (blocks or chunks) that are stored, transferred and named separately. **Deduplication** stores each distinct chunk once, however many files or versions contain it, by naming chunks after a hash of their content. **Multipart upload** sends a large file as independent parts that can be uploaded in parallel and retried individually. Together they make uploads resumable, edits cheap to sync and storage cheaper, and they are the core of a file sync service's efficiency.

### Why chunk at all

Uploading whole files fails in four ways at this scale. A 20 GB upload interrupted at 95% restarts from zero. One TCP stream cannot fill a fast connection over a long distance, while parallel parts can. Changing one byte re-uploads the whole file. And identical content (the same video in a thousand accounts, or nearly identical versions of one spreadsheet) is stored again and again.

With chunks, each of these is solved by the same mechanism. A chunk is uploaded and acknowledged on its own, so an interrupted upload resumes by sending only missing chunks. Chunks can go in parallel. A changed file shares most of its chunks with its previous version, so only new chunks are sent. And a chunk named by its content hash is stored once.

### Content addressing

Each chunk is named by a cryptographic hash of its bytes, usually **SHA-256**. Two chunks with the same bytes have the same name; two chunks with different bytes have, for all practical purposes, different names (finding a SHA-256 collision is computationally infeasible). This is **content addressing**, and it gives three properties for free: deduplication (store each name once), integrity checking (re-hash on download and compare), and immutability (a name always means the same bytes, so blocks can be cached anywhere and never invalidated).

### Fixed-size versus content-defined chunks

The simplest chunker cuts every 4 MB (or 8 KB in the demo below). Its weakness is insertion: add a few bytes near the start of a file and every later boundary shifts, so every later chunk has different bytes and a different hash. **Content-defined chunking** (CDC) instead places boundaries where the content itself matches a pattern: a rolling hash is computed over a small sliding window, and wherever its low bits are all zero, a chunk ends. Because the decision depends only on nearby bytes, an insertion changes the boundaries near it and nowhere else; after a short distance, the chunker falls back into the same boundaries as before. Minimum and maximum sizes stop chunks from becoming tiny or huge.

The simulation makes a 256 KiB file of random bytes, inserts 100 bytes at offset 1,000, and counts how many chunks of the edited file are new:

```js title="chunking.js"
// Fixed-size chunks vs content-defined chunks after inserting bytes near the start.
function rng(seed) { // mulberry32: deterministic pseudo-random bytes
  return () => {
    seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const rand = rng(7);
const original = Uint8Array.from({ length: 256 * 1024 }, () => Math.floor(rand() * 256));
const edited = new Uint8Array(original.length + 100);      // insert 100 bytes at offset 1000
edited.set(original.subarray(0, 1000), 0);
edited.set(Uint8Array.from({ length: 100 }, (_, i) => i), 1000);
edited.set(original.subarray(1000), 1100);

// Content fingerprint. Real systems use SHA-256; FNV-1a keeps this demo dependency-free.
function hash(bytes) {
  let h = 0x811c9dc5;
  for (const b of bytes) h = Math.imul(h ^ b, 0x01000193) >>> 0;
  return h.toString(16);
}
function fixedChunks(data, size) {
  const out = [];
  for (let i = 0; i < data.length; i += size) out.push(data.subarray(i, i + size));
  return out;
}
// Gear rolling hash: a boundary wherever the low 13 bits of the hash are zero (~8 KiB average).
const gear = Array.from({ length: 256 }, () => Math.floor(rand() * 2 ** 32) >>> 0);
function cdcChunks(data, mask = 0x1fff, min = 2048, max = 65536) {
  const out = []; let start = 0, h = 0;
  for (let i = 0; i < data.length; i++) {
    h = ((h << 1) + gear[data[i]]) >>> 0;
    const len = i - start + 1;
    if ((len >= min && (h & mask) === 0) || len >= max) {
      out.push(data.subarray(start, i + 1)); start = i + 1; h = 0;
    }
  }
  if (start < data.length) out.push(data.subarray(start));
  return out;
}
function compare(name, chunker) {
  const before = new Set(chunker(original).map(hash));
  const after = chunker(edited);
  const fresh = after.filter((c) => !before.has(hash(c)));
  const bytes = fresh.reduce((s, c) => s + c.length, 0);
  console.log(name.padEnd(22), "chunks", String(after.length).padStart(3),
    " new", String(fresh.length).padStart(3), " bytes to upload", String(bytes).padStart(6));
}
compare("fixed 8 KiB", (d) => fixedChunks(d, 8192));
compare("content-defined ~8 KiB", (d) => cdcChunks(d));
```

```output
fixed 8 KiB            chunks  33  new  33  bytes to upload 262244
content-defined ~8 KiB chunks  23  new   1  bytes to upload  29401
```

With fixed 8 KiB chunks, every one of the 33 chunks is new, because the insertion shifted every boundary after it: the client would upload the whole file again. With content-defined chunks, only one chunk (the one containing the insertion, about 29 KB) is new, and the other 22 already exist. The hash in the demo is a small non-cryptographic one to keep the code dependency-free; a real system uses SHA-256 so that different content can never share a name.

CDC matters most for files edited by insertion (documents, source archives, some databases and virtual machine images). Many media files are rewritten entirely on every save, or are already compressed so a small edit changes everything after it, and neither scheme helps them. Some services therefore use large fixed blocks (Dropbox has described 4 MB blocks) and accept the insertion weakness in exchange for simpler and fewer metadata entries; others use CDC. Either is defensible if you can explain the trade.

### Choosing a chunk size

| Smaller chunks (e.g. 64 KB) | Larger chunks (e.g. 4-8 MB) |
|---|---|
| Finer deduplication; small edits upload little | Coarser deduplication; a small edit uploads a whole chunk |
| Many more hashes per file: bigger block lists, more index entries, more requests | Short block lists, fewer index entries and requests |
| Per-request overhead dominates on fast links | Efficient transfers; good parallelism on big files |

A 10 GB file in 4 MB chunks has 2,500 chunks and an 80 KB block list; in 64 KB chunks it has 160,000 chunks and a 5 MB list. The block index across exabytes of data also scales with chunk count, so most services use chunks of a few megabytes and accept coarser dedup.

### The upload protocol, made resumable

1. **Hash locally.** The client chunks the file and computes each chunk's SHA-256.
2. **Ask what is missing.** It sends the list of hashes; the server answers with the ones it does not have (for this user, see below), with a presigned URL for each.
3. **Upload missing chunks in parallel**, directly to the blob store. The blob store verifies each chunk's hash on arrival, so a corrupted or forged chunk is rejected.
4. **Commit.** The client sends the full block list with `base_rev`. The server checks that every block exists, then records the version in one transaction.

If the connection drops at step 3, the client repeats step 2 later: chunks already uploaded are no longer "missing", so it continues where it stopped. Steps 2 and 4 are idempotent by construction (the same hashes give the same answer; a commit with the same upload ID is recognised), so retries are safe ([[d4-idempotency]]).

For browsers and simple clients that upload one large file without the sync engine, object stores provide **multipart upload**: start an upload, send numbered parts (in Amazon S3, parts are at least 5 MiB except the last, and an upload can have up to 10,000 parts, at the time of writing), then complete it with the list of parts. It gives the same resumability, without deduplication ([[d5-large-file-multipart]]).

### The dedup trap: never trust a claimed hash

A dangerous shortcut is to let any client say "I have the block with hash H" and, if the server already stores H, link it into the client's file without an upload. Then anyone who learns a hash (from a forum post, a leaked block list, or a malicious client) can add someone else's content to their own account without ever having had it, and download it. This class of attack was demonstrated against a major consumer sync service in 2011, which then changed its deduplication. Safe designs do one of:

- **Deduplicate within an account or namespace only**: skip the upload only if the user (or the shared folder) already references H. Cross-user dedup still happens physically in storage, but every user must upload the bytes once.
- **Require proof of possession**: the server asks for a hash of the block combined with a random challenge, which only someone holding the bytes can compute.

Cross-user dedup also leaks information: if uploading a file is instant, the uploader learns that someone else already has it, which can confirm that a specific document exists in the system. Per-user dedup avoids that too. And if files are **end-to-end encrypted** with per-user keys, identical plaintext gives different ciphertext, so cross-user dedup disappears entirely; this is a direct trade between privacy and storage cost.

```quiz
Q: A user appends one paragraph to the end of a 1 GB log file every hour. Another user inserts one sentence near the start of a 1 GB text document. With 4 MB fixed-size chunks, roughly how much does each upload?
- [ ] Both upload about 4 MB
- [x] The log user uploads about one chunk (the last, changed one); the document user re-uploads nearly the whole gigabyte
- [ ] Both re-upload the whole gigabyte
- [ ] The log user re-uploads everything, the document user about one chunk
> Appending changes only the final chunk (and may add one), because earlier boundaries do not move. Inserting near the start shifts every later byte, so every fixed boundary after the edit cuts different content and every later chunk gets a new hash. Content-defined chunking fixes the second case, because boundaries depend on local content and realign shortly after the insertion.
```

## Change sync and conflict resolution {#d10-drive-sync-conflicts}

**Change sync** is how every device learns what changed on the server and applies it, and how local changes get to the server. **Conflict resolution** is what happens when two devices change the same thing without seeing each other's change first, for example while one was offline. A sync service is only trustworthy if both are exact: no change is missed, none applied twice, and no user's edit silently disappears.

### The change journal and cursors

Each namespace keeps an ordered **journal**: every commit, rename, move or delete appends an entry with an increasing position. A device stores a **cursor**: the journal position up to which it has applied changes. Syncing is one call: "give me entries after my cursor", followed by applying them in order and saving the new cursor. Because entries are ordered and the cursor only moves forward after they are applied, a device that crashes in the middle repeats some entries on restart, which is safe if applying an entry is idempotent ("set file X to rev 42" can be applied twice).

How does a device know to call? Polling every few seconds from hundreds of millions of devices is wasteful. Instead, each online client holds a **long-poll** or WebSocket connection to the notification service and waits; when a namespace's journal advances, the service answers "changes available" for every device watching it, and those devices call the changes API. The notification carries no data, so if a notification is lost, nothing breaks: the device's next long-poll or periodic check finds the changes anyway. The journal is the truth; notifications are hints.

### What the client keeps

A sync client is itself a small database. A robust design (Dropbox has described a version of this in its sync engine) keeps three views of the tree:

- **Remote**: what the server last said, built from the journal.
- **Local**: what is on disk now, built from file system events and scans.
- **Synced**: the last state both agreed on.

Comparing each side with the synced base shows who changed what. Changed only remotely: download. Changed only locally: upload and commit. Changed on both sides since the base: a conflict. Without the synced base, a client cannot tell "the server deleted this file" from "I just created it", which is how naive sync tools resurrect deleted files or delete new ones.

The client also suppresses **echoes**: when it commits a change and later sees that commit in the journal, it recognises its own revision and does nothing.

### Detecting conflicts with conditional commits

Every commit says which revision it was based on. The server accepts it only if the file is still at that revision; this is **optimistic concurrency control**, a compare-and-set on `latest_rev`. If another device committed in between, the commit is rejected with the current revision, and the client must resolve the conflict.

The simulation runs two devices that both start from revision 1 of `plan.txt` and edit it offline:

```js title="sync-conflict.js"
// Change journal + conditional commits: how devices sync and how conflicts surface.
const files = new Map();     // path -> { rev, blocks }
const journal = [];          // ordered changes; position + 1 is the cursor value

function commit(device, path, baseRev, blocks) {
  const cur = files.get(path);
  const curRev = cur ? cur.rev : 0;
  if (curRev !== baseRev) {  // someone committed since this device last synced the file
    const copy = path.replace(/(\.\w+)$/, ` (${device}'s conflicted copy)$1`);
    files.set(copy, { rev: 1, blocks });
    journal.push({ path: copy, rev: 1 });
    console.log(`${device}: ${path} base rev ${baseRev} != ${curRev} -> saved as "${copy}"`);
    return;
  }
  files.set(path, { rev: curRev + 1, blocks });
  journal.push({ path, rev: curRev + 1 });
  console.log(`${device}: ${path} committed rev ${curRev + 1}`);
}
function pull(device, state) {
  const changes = journal.slice(state.cursor);
  for (const c of changes) state.known.set(c.path, c.rev);
  state.cursor = journal.length;
  console.log(`${device}: pulled ${changes.length} change(s), cursor ${state.cursor}`);
}

const laptop = { cursor: 0, known: new Map() }, phone = { cursor: 0, known: new Map() };
commit("laptop", "plan.txt", 0, ["b1"]);
pull("laptop", laptop); pull("phone", phone);
// Both go offline and edit the same file starting from rev 1.
commit("laptop", "plan.txt", laptop.known.get("plan.txt"), ["b1", "b2"]);
commit("phone", "plan.txt", phone.known.get("plan.txt"), ["b3"]);
commit("phone", "notes.txt", 0, ["b4"]);          // a different file: no conflict
pull("laptop", laptop); pull("phone", phone);
console.log("files:", [...files].map(([p, f]) => `${p}@${f.rev}`).join(", "));
```

```output
laptop: plan.txt committed rev 1
laptop: pulled 1 change(s), cursor 1
phone: pulled 1 change(s), cursor 1
laptop: plan.txt committed rev 2
phone: plan.txt base rev 1 != 2 -> saved as "plan (phone's conflicted copy).txt"
phone: notes.txt committed rev 1
laptop: pulled 3 change(s), cursor 4
phone: pulled 3 change(s), cursor 4
files: plan.txt@2, plan (phone's conflicted copy).txt@1, notes.txt@1
```

The laptop reconnects first and commits revision 2. The phone's commit still says "based on revision 1", which no longer matches, so instead of overwriting the laptop's work, the server stores the phone's version as a **conflicted copy** with a new name. The phone's edit to a different file, `notes.txt`, commits normally. Both devices then pull the same three journal entries and converge on the same set of files. Neither user's work was lost; the user decides how to merge the two copies.

### Resolution policies

| Policy | What happens | Good for | Risk |
|---|---|---|---|
| Last writer wins | Later commit overwrites | Settings, caches, data where loss is harmless | Silently discards an edit |
| Conflicted copy | Second version saved beside the first | General files of unknown format | Users must merge by hand; clutter |
| Keep both as versions | Both in history; one is "current" | Versioned stores with good history UI | Users may not notice the hidden version |
| Automatic merge | Merge content (text, structured formats, CRDTs) | Formats the service understands | Only possible for known formats |

A file sync service cannot understand arbitrary file formats, so the conflicted copy is the usual default: it is the only option that never loses data and never guesses. Real-time collaborative editors avoid file-level conflicts entirely by merging at the level of individual edits, which is a different system ([[d10-docs-ot-crdt]]).

### Tree conflicts

Conflicts are not only about file contents. The tree itself can conflict:

- **Edit versus delete.** One device edits a file, another deletes it. Losing the edit is worse than keeping a deleted file, so the usual rule is to keep the edited file (restore it).
- **Rename versus edit.** Since a rename changes only the file row and an edit adds a version, both can apply: the edited content under the new name. Parent pointers and file IDs (rather than paths) make this work.
- **Two creates with the same name** in one folder. The unique constraint on `(parent_id, name)` rejects the second; the client renames it, for example with a "(1)" suffix.
- **Moves that create cycles.** Device A moves folder X into Y while device B moves Y into X. Each alone is valid; together they make a loop. The server must check, inside the transaction, that the destination is not inside the moved folder, and reject one of them.
- **Case and character rules.** `Report.txt` and `report.txt` are different on Linux but the same on default macOS and Windows file systems; names with characters forbidden on Windows must be renamed when syncing there.

Doing all tree operations in one namespace inside a database transaction is what makes these checks possible. It is a strong reason for keeping metadata in a store with real transactions.

```quiz
Q: A user's laptop is offline for a week. During that time, on the web, the user deletes the folder "Drafts". On the laptop, the user edited "Drafts/chapter3.docx". The laptop reconnects. What should a good sync design do?
- [ ] Delete the folder on the laptop, because the server's change is newer
- [x] Keep chapter3.docx with the laptop's edits, restoring it (and its folder) on the server, because discarding an edit is worse than undoing a delete
- [ ] Refuse to sync until the user decides manually
- [ ] Upload the edit, then apply the delete, so the final state matches the server
> Comparing against the synced base shows a delete on one side and an edit on the other. A deleted file can always be deleted again, but a lost edit cannot be recovered, so sync engines keep the edited file and restore the path it needs. Blindly applying the "newer" change, or applying both in sequence, destroys a week's work. Blocking all sync for one conflict would stop every other file from syncing.
```

## Metadata DB vs blob storage {#d10-drive-metadata-blob}

A file sync service stores two kinds of data with opposite needs. **Metadata** is the file tree: names, folders, versions, sharing, and the list of blocks in each version. It is small, changes constantly, and must be exactly right under concurrent updates. **Blobs** are the file contents: huge, written once, never changed, and read in large pieces. Putting each kind in a store built for it, and linking them only by content hashes, is the central architectural decision of the design.

### Why separate them

| Property | Metadata | Blobs |
|---|---|---|
| Total size | Hundreds of terabytes | Exabytes |
| Item size | Hundreds of bytes per row | Kilobytes to megabytes per block |
| Writes | Small, frequent, must be transactional | Large, append-only, never modified |
| Consistency | Strong within a namespace (moves, conflicts, permissions) | Trivial: content addressing means a name never changes meaning |
| Access pattern | Point reads, range reads, small transactions | Whole-block reads and writes, by key |
| Best store | Sharded relational database (or a transactional key-value store) | Object store with erasure coding and tiering |
| Cost driver | Operations per second | Bytes stored and transferred |

Storing file contents in the database (as large binary columns) makes backups, replication and caching carry exabytes they do not need, and makes every database operation slower. Storing metadata as files in the object store gives up transactions, so moves, conflict checks and permission changes can leave the tree inconsistent. Each store does one job well.

### The metadata store

The metadata store is sharded by **namespace** (an account or a shared folder), so every normal operation runs in one shard, in one transaction: a commit updates `files`, inserts into `file_versions` and appends to `journal` together, or not at all. A very large namespace (an enterprise team folder with hundreds of millions of files) can outgrow one shard; such namespaces are split by subtree or moved to dedicated shards, a rare and planned operation.

Hot read paths are cached: folder listings and the latest revision of frequently used files sit in a cache invalidated by journal events. Permission checks run on every request, metadata and blob alike, because a cached permission that outlives a revoked share is a data leak.

### The blob store

The blob store holds immutable blocks keyed by hash. Since a block never changes, there is no update path, no cache invalidation, and no read-your-writes problem: once a block exists it can be served from any replica or cache. Durability comes from storing each block across machines and data centres, usually with **erasure coding**: a block's data is split into, for example, 6 data fragments plus 3 parity fragments on 9 different disks, and any 6 can rebuild it. That survives 3 simultaneous losses for 1.5× the raw size, compared with 3× for three full copies ([[d5-storage-durability]], [[d10-object-storage]]).

Cost is controlled by **tiering**: blocks not read for months move to cheaper, slower storage classes. Since most stored data is rarely read after the first weeks, tiering is one of the largest savings in the system.

Clients reach the blob store with **presigned URLs**: the metadata API checks permissions, then returns a URL signed for one block, one operation and a few minutes. The blob store verifies the signature, not the user, so it does not need to know about accounts. Downloads of public shared links can go through a CDN; private blocks should not be cached at shared edges unless the URLs are signed and short-lived ([[d5-cdn]]).

### Garbage collection

When versions expire from history and files are purged from trash, some blocks are no longer referenced by any version. They must be deleted eventually, or storage cost grows forever. Two approaches:

- **Reference counting**: keep a count per block, increment on commit, decrement on purge, delete at zero. Simple, but every commit touches many counters (possibly in other shards), and a single bug or lost update can drive a count to zero while the block is still used, which is permanent data loss.
- **Mark and sweep**: periodically compute the set of blocks referenced by any live version (mark), then delete stored blocks not in that set (sweep). It is slower and runs in batches, but it is self-correcting: a missed update is fixed on the next run.

Both have the same race: a client uploads a block and has not yet committed the version that references it. At that moment the block is unreferenced, and a collector that runs then deletes it. The simulation shows the race and the usual fix, a **grace period** during which recently uploaded blocks are never collected:

```js title="block-gc.js"
// Garbage-collecting blocks: why an upload must be protected until its commit lands.
const blobs = new Map();              // block hash -> time uploaded (the blob store)
const versions = [];                  // metadata: file versions and the blocks they use

const upload = (h, t) => { if (!blobs.has(h)) blobs.set(h, t); };
const commitVersion = (file, blocks) => versions.push({ file, blocks });

// Mark-and-sweep: anything referenced by a live version is kept. With GRACE > 0,
// unreferenced blocks younger than GRACE are also kept, covering uploads in flight.
function sweep(now, grace) {
  const live = new Set(versions.flatMap((v) => v.blocks));
  const removed = [];
  for (const [h, t] of blobs) {
    if (!live.has(h) && now - t >= grace) { blobs.delete(h); removed.push(h); }
  }
  return removed;
}
function scenario(grace) {
  blobs.clear(); versions.length = 0;
  upload("A", 0); upload("B", 0); commitVersion("report.pdf v1", ["A", "B"]);
  upload("C", 0); commitVersion("report.pdf v2", ["A", "C"]);
  versions.splice(0, 1);              // v1 expires from version history: B is garbage
  upload("D", 100);                   // a client uploads D, then is slow to commit
  const removed = sweep(110, grace);  // GC runs between the upload and the commit
  commitVersion("slides.key v1", ["D"]);
  const broken = versions.flatMap((v) => v.blocks).filter((h) => !blobs.has(h));
  console.log(`grace ${String(grace).padStart(4)}: removed [${removed}]`,
    broken.length ? `-> committed file points at missing block ${broken}` : "-> all good",
    `| sweep at t=4000 removes [${sweep(4000, grace)}]`);
}
scenario(0);
scenario(3600);
```

```output
grace    0: removed [B,D] -> committed file points at missing block D | sweep at t=4000 removes []
grace 3600: removed [] -> all good | sweep at t=4000 removes [B]
```

Without a grace period, the sweep deletes block B, which is genuinely garbage (its only version expired), and also block D, which a client uploaded ten seconds earlier and was about to commit; the committed file then points at a block that no longer exists. With a one-hour grace period, both survive the first sweep; a sweep an hour later removes only B, because D is now referenced. Production collectors add more safety: commits check that every block exists before succeeding, deletions are soft (moved to a holding area for days before physical deletion), and the collector can be paused instantly if it starts deleting more than expected.

> [!WARNING] Deleting blocks is the most dangerous code in the system
> Every other bug can be fixed by retrying or repairing metadata. A collector that deletes a live block destroys data permanently. Make it slow, conservative, observable and reversible.

```quiz
Q: An engineer proposes storing the file tree as JSON documents in the object store (one document per folder) to avoid running a database. What is the strongest objection?
- [ ] Object stores cannot store small files
- [x] Moves, renames and conflict checks need atomic updates across several items, which the object store does not provide, so concurrent operations can lose files or corrupt the tree
- [ ] JSON is too slow to parse
- [ ] The object store would run out of keys
> A move updates the source folder, the destination folder and possibly a journal at once; a conditional commit must compare and update atomically. Object stores offer per-object operations (some now offer conditional writes on one object) but not multi-item transactions, so two concurrent moves can each read old folder documents and overwrite each other's changes, losing a file or duplicating it. Object stores handle small objects and huge key counts fine; the problem is transactional consistency.
```

## Scaling and bottlenecks

| Stage | Design | What breaks next |
|---|---|---|
| 1. Start | Whole-file upload to one file server; one relational database of paths | Storage grows with every version; re-uploads waste bandwidth |
| 2. Blocks | Chunking and hashing; blob store; metadata DB with block lists; presigned URLs | Sync by listing folders is slow; polling load |
| 3. Sync engine | Journal and cursors; long-poll notifications; conditional commits | Metadata DB size and write rate exceed one machine |
| 4. Shard and tier | Metadata sharded by namespace; erasure coding and cold tiers; mark-and-sweep GC | Huge enterprise namespaces; global users far from the region |
| 5. Global | Regional blob storage and metadata replicas; CDN for public links | Cross-region consistency for shared folders |

Specific points:

- **Upload and download bandwidth** never touch the API servers; the blob store and CDN scale with traffic.
- **Metadata** scales by namespace sharding; the largest namespaces get dedicated shards. Listing a folder with a million items needs pagination ([[d6-pagination]]).
- **Notifications** need one long-lived connection per online device; they scale like the gateways in [[d10-chat]], and since notifications are hints, they can be dropped under load without losing correctness.
- **Initial sync** of a new device with hundreds of thousands of files is the heaviest client operation: paginate the snapshot, download blocks in priority order (recently used first), and throttle.
- **Asynchronous work** such as previews, virus scanning and search indexing reads change events from a log and never blocks commits.

## Failure handling

**Upload interrupted.** Uploaded blocks remain; the next attempt asks for missing hashes and continues. Nothing is visible until the commit, so readers never see half a file. Abandoned uploads leave unreferenced blocks, which the garbage collector removes after the grace period.

**Commit fails after blocks are uploaded.** The client retries the commit with the same upload ID; the server either finds the earlier commit (idempotent) or performs it. A conflict response leads to the conflict process, not a retry loop.

**Metadata shard primary fails.** Commits to namespaces on that shard fail for the seconds it takes to promote a replica ([[d5-replica-failover]]); clients keep working offline and retry. Reads can continue from replicas, possibly slightly stale. Commits must be replicated synchronously to at least one replica, because losing an acknowledged commit means losing the only record of which blocks form a file.

**Blob storage node or disk fails.** Erasure coding rebuilds the lost fragments from the remaining ones in the background; reads of affected blocks reconstruct on the fly. A failed block read on download is retried from another fragment set; the client also verifies each block's hash.

**Notification service down.** Devices do not hear about changes immediately, but their periodic checks (every few minutes) still sync. Correctness is unaffected because the journal is the truth.

**A client bug floods deletes.** A broken client could delete a user's whole tree in seconds. Deletes go to trash, not to immediate purge; unusual delete volumes can be paused for confirmation; and versions plus trash let the user (or support) restore everything.

**A region fails.** With blocks replicated across regions and metadata replicated to a standby region, the service fails over; the last moments of asynchronously replicated metadata may be lost, which is why commits are often replicated synchronously within a region across zones, and asynchronously across regions with a stated recovery point objective ([[d7-rto-rpo]]).

## Trade-offs

| Decision | Option A | Option B | Choose A when | Choose B when |
|---|---|---|---|---|
| Chunking | Fixed-size (a few MB) | Content-defined | Simpler metadata; mostly rewritten or media files | Many insert-style edits; bandwidth matters most |
| Dedup scope | Per user/namespace | Global | Privacy and no hash-claim risk | Maximum storage savings with proof of possession |
| Conflict policy | Conflicted copy | Last writer wins | General files; never lose work | Data where losing an edit is harmless |
| Metadata store | Sharded relational | Distributed transactional KV | Team expertise; rich queries; per-namespace transactions | Need automatic resharding at extreme scale |
| Durability | Erasure coding | Full replicas | Large, cold data; cost matters | Small, hot data; fast reads and simpler repair |
| Change detection | Long-poll notifications + journal | Periodic polling | Seconds of latency expected | Very small scale |
| Encryption | Server-side at rest | End-to-end | Need dedup, previews, search, web access | Privacy is the product, and those features can go |
| Block GC | Mark and sweep with grace | Reference counts | Safety first; self-correcting | Need fast reclamation, with careful audits |

On the module's axes: separating metadata and blobs gives low latency on small operations and cheap scale for bytes, at the cost of a two-phase protocol and a garbage collector; conditional commits give strong per-namespace consistency for the tree while letting content replicate freely; content addressing makes caching and failure recovery simple because blocks never change.

## A 45-minute interview walkthrough

**Minutes 0-5: requirements.** Ask: sync clients or web only? File size limits? Sharing? Version history and for how long? Offline editing? Scale (users, stored data, daily changes)? Then state: durability first, tree correctness, bandwidth efficiency, sync in seconds, resumable transfers.

**Minutes 5-10: estimates.** "500 million users at 10 GB actual usage is 5 exabytes; dedup and erasure coding roughly cancel, so about 5 EB on disk. 100 million daily users uploading 20 MB is 2 PB a day, around 200 Gbit/s average, so bytes must go straight to the blob store. 100 metadata calls per daily user is about 120,000 a second. 500 billion file rows means sharded metadata."

**Minutes 10-15: API and data model.** Prepare upload (missing hashes), presigned block uploads, commit with base revision, changes with a cursor and long-poll. Tables: namespaces, files with parent pointers, versions as block lists, journal.

**Minutes 15-22: high-level design.** Draw clients, metadata API and sharded DB, blob store with presigned URLs, notification service, async jobs. Walk a save from chunking to other devices downloading.

**Minutes 22-40: deep dives.** Chunking and dedup (why chunks, CDC versus fixed, chunk size, resumable protocol, the claimed-hash trap); sync and conflicts (journal and cursors, three-tree client, conditional commit, conflicted copies, tree conflicts); metadata versus blobs (why separate, erasure coding, presigned URLs, garbage collection with grace periods). Let the interviewer choose two if time is short.

**Minutes 40-45: failures and wrap-up.** Interrupted uploads, shard failover, GC safety, notification loss. Mention selective sync, end-to-end encryption and enterprise namespaces as extensions.

Mid-level candidates should reach chunked uploads, a metadata and blob split, and a basic conflict policy. Senior candidates are expected to explain content-defined chunking, conditional commits, a journal-based sync protocol, safe garbage collection and the dedup security issue without prompting.

## Common mistakes

- **Routing file bytes through application servers.** They become a bandwidth bottleneck; use presigned URLs to the blob store.
- **Storing file contents in the database.** Use an object store; keep only block lists in metadata.
- **Whole-file uploads.** No resume, no delta sync, no dedup.
- **Fixed chunks without knowing their weakness.** Insertions shift every later boundary; mention content-defined chunking.
- **Trusting a client's claim to have a block.** Enables downloading other people's data; dedup per namespace or require proof of possession.
- **Last-writer-wins for files.** Silently loses edits; use conditional commits and conflicted copies.
- **Syncing by listing folders.** Slow and racy; use a journal with cursors.
- **Eager or naive garbage collection.** Deleting a block between upload and commit, or trusting a reference count bug, loses data permanently.
- **Unit errors in storage estimates.** Check PB versus EB.

## Interview perspective

**"How do you avoid re-uploading a 2 GB file when one line changes?"** Chunks named by hash; only missing chunks are uploaded; content-defined boundaries so insertions do not shift everything.

**"Two devices edit the same file offline. What happens?"** Commit with base revision; the second commit is rejected; the client saves a conflicted copy; explain why not last-writer-wins.

**"How does a device find out what changed?"** Journal per namespace, cursor per device, long-poll notification as a hint, idempotent application of entries.

**"Why not store files in the database?"** Size, cost, access pattern; metadata needs transactions, blobs need cheap durable bulk storage.

**"How do you delete unused blocks safely?"** Mark and sweep with a grace period, soft deletes, existence checks at commit, monitoring.

**Follow-ups interviewers push on:** selective sync (the client subscribes to a subset of the tree but still tracks the journal); sharing a folder (a separate namespace mounted into each member's tree, so permissions and journals stay per namespace); public links (high-entropy tokens, CDN, expiry); bandwidth limits per user; end-to-end encryption and what it removes (dedup, previews, server-side search); enterprise admins and legal holds that block deletion ([[d7-privacy-deletion]]).

> [!INTERVIEW] What a strong answer sounds like
> "I'd treat this as two systems joined by hashes. Bytes go into an immutable, content-addressed blob store, uploaded directly by clients in chunks, so retries and dedup are free and nothing ever needs invalidating. The file tree lives in a transactional store sharded by namespace, where every commit is a compare-and-set on the revision the client started from. That's what turns 'two devices edited offline' into a conflicted copy instead of lost work."

## Practice

### Easy: count the blocks

A user saves a 1.2 GB video file. The service uses 4 MiB fixed-size blocks and SHA-256 hashes. (1) How many blocks, and how large is the block list? (2) The user trims two seconds from the start of the video and saves. Roughly what is uploaded, and why?

> [!HINT] Approach and solution
> (1) 1.2 GB ≈ 1,200,000,000 ÷ 4,194,304 ≈ 287 blocks (286 full plus a partial). The list is 287 × 32 bytes ≈ 9 KB. (2) Nearly the whole file. Trimming the start removes bytes before every boundary, so all later blocks contain different bytes. In practice video editors usually re-encode and rewrite the entire file anyway, so neither fixed nor content-defined chunking would save much here; dedup helps for exact duplicates and insertion-style edits, not for re-encoded media.

### Medium: the resurrected files

Users report that files they deleted on the web reappear a few minutes later. Investigation shows it happens when a desktop client that was offline reconnects. The client syncs by comparing its local folder to the server's current listing and uploading anything that exists locally but not on the server. Explain the bug and fix it.

> [!HINT] Approach and solution
> Comparing only "local now" with "server now" cannot tell "deleted on the server while I was away" from "created locally while I was away": both look like "exists locally, missing on the server", and the client re-uploads, resurrecting the file. Fix: keep a synced base (the last state both sides agreed on) and the journal cursor. On reconnect, pull journal entries after the cursor: the delete appears as a remote change, and since the local copy is unchanged from the synced base, the client applies the delete locally. Only files that differ from the base locally are uploaded; if a file was both deleted remotely and edited locally, keep the edit (restore it).

### Hard: design team shared drives at enterprise scale

A company has 200,000 employees and a shared drive with 400 million files and 30,000 members. Thousands of commits a minute happen in it; permissions vary by subfolder; admins can place a legal hold that prevents any deletion. Design the metadata layout, sync for members, permission checks and the legal hold.

> [!HINT] Approach and solution
> One namespace this large and busy exceeds one shard. Split it into sub-namespaces at top-level folders (each with its own journal and shard), mounted into one tree; moves across sub-namespaces become two-shard operations handled by a workflow (copy metadata, then remove, with idempotent steps), which are rare. Members' clients keep a cursor per sub-namespace they can see, so selective sync falls out naturally. Permissions: store access lists on folders with inheritance, and materialise an effective-permission index per sub-namespace, updated asynchronously but checked on every read with a version number so a revocation applies immediately at the API (deny if the index is older than the revocation). Notifications fan out per sub-namespace to watching devices, which is large (30,000 members), so deliver change hints in batches and let clients pull. Legal hold: a flag on the namespace that makes purge and garbage collection skip every block referenced by any version in it, and turns user deletes into trash-only; retention of versions is extended while the hold is active.

## Quick revision {#quick-revision}

- Requirements: upload/download any size, sync across devices, versions and trash, sharing, offline edits. Non-functional: durability, tree correctness, bandwidth efficiency, sync in seconds, resumable.
- Estimates (500M users × 10 GB, 100M DAU × 20 MB, 100 metadata ops): ~5 EB logical; ~2 PB/day upload (~185 Gbit/s avg); ~116k metadata ops/s; ~500 billion rows (~250 TB). 500M × 100 GB would be 50 EB, not 50 PB.
- Split: metadata (sharded by namespace, transactional) vs blobs (immutable, content-addressed, erasure coded, tiered); link by SHA-256 block hashes.
- Upload: chunk, hash, ask for missing, upload directly with presigned URLs in parallel, commit with base_rev; resumable and idempotent; S3 multipart for simple clients.
- Chunking: fixed chunks shift on insertion; content-defined chunking realigns; chunk size trades dedup granularity against metadata and request overhead.
- Dedup safety: never link a block just because a client claims its hash; dedup per namespace or prove possession; E2E encryption removes cross-user dedup.
- Sync: journal per namespace, cursor per device, long-poll hints, idempotent apply; client keeps remote, local and synced trees; echo suppression.
- Conflicts: conditional commit on base_rev; conflicted copy by default; edit beats delete; rename plus edit both apply; check move cycles in a transaction.
- GC: mark and sweep with a grace period; commits verify blocks exist; soft delete; monitor.
- Failures: uploads resume; commits retry idempotently; synchronous metadata replication; erasure-coded repair; notifications are only hints.

## Key takeaways {#key-takeaways}

- A file sync service is two systems joined by content hashes: a transactional metadata store for the tree and an immutable blob store for the bytes.
- Chunking with content addressing gives resumable uploads, delta sync, deduplication and safe caching in one mechanism; content-defined boundaries keep insertions cheap.
- Deduplication has a security edge: never accept a hash as proof that a client owns the data.
- Sync is a journal and a cursor; notifications only say "look now", so losing one never loses a change.
- Concurrent edits are detected by conditional commits on the base revision and resolved without losing work, usually as conflicted copies.
- Deleting blocks is where data loss happens; garbage collection must be conservative, delayed and reversible.
