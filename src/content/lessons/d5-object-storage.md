---
summary: Object storage is where modern systems keep their photos, videos, backups, logs and data-lake files. This lesson explains how it differs from block and file storage, how objects, keys and metadata work, how clients upload and download directly with pre-signed URLs, how huge files are moved safely with multipart uploads and checksums, and how providers reach eleven nines of durability with replication and erasure coding.
difficulty: intermediate
minutes: 110
objectives:
  - Compare block, file and object storage on access model, latency, consistency, cost and scale, and choose the right one for a workload
  - Design an object key scheme and a metadata table that keep the database and the object store in agreement, including reconciliation of half-finished uploads
  - Explain how a pre-signed URL is built and verified, and design a direct-to-storage upload and download flow with its security controls
  - Plan a multipart upload for a large file, including part size, parallelism, retries, resume and end-to-end checksums
  - Calculate storage overhead and approximate durability for replication and erasure-coding schemes, and explain why durability and availability are different promises
---

## Introduction

Every product that lets people attach something ends up storing bytes that are not rows: profile photos, scanned receipts, voice notes, video lectures, PDF invoices, nightly database backups, machine-learning training sets, application logs. These files are large compared with a database row, they are usually written once and read many times, and there are a great many of them. A photo app with ten million uploads a day adds tens of terabytes every day and petabytes every year.

Putting those bytes in a relational database works for a prototype and then hurts: backups balloon, replicas copy gigabytes of images on every failover, and the database's memory, which should hold hot indexes, fills with JPEG pages. Putting them on the local disk of an application server works until there are two servers, at which point half the requests cannot find the file. What large systems use instead is **object storage**: a service that stores each file as an **object** under a **key** in a flat namespace, reachable over HTTP, replicated or erasure-coded across machines and data centres, and billed by the gigabyte-month. Amazon S3, Google Cloud Storage, Azure Blob Storage, Cloudflare R2 and self-hosted systems such as MinIO and Ceph's object gateway all follow this model, and S3's API has become a de facto standard that most of the others also speak.

This lesson covers the building block from the bottom up: where object storage sits next to block and file storage, what an object really is and how to model the facts about it, how to move bytes directly between clients and storage without routing them through your servers, how to upload files of many gigabytes reliably, and what eleven nines of durability means and how it is achieved. Each section can be read on its own; together they give you everything an interviewer expects when they say "users upload photos" or "design a file-sharing service".

## Before you start

- **HTTP basics** — methods, status codes and headers, because object storage is an HTTP API. See [[c4-http]] and [[c4-headers]].
- **Replication** — copies of data on several machines and what quorum-style acknowledgement means. See [[d4-replication]]; this lesson applies those ideas to bytes rather than rows.
- **Availability arithmetic** — nines, and why redundancy multiplies reliability. See [[d4-availability]] and [[d4-availability-math]].
- **Back-of-the-envelope estimation** — converting daily counts into per-second rates and bytes into bandwidth. See [[d4-performance-fundamentals]] and [[d8-storage]].
- **Idempotency** — why a retried request must not create duplicates. See [[d4-idempotency]].

## The intuition: a warehouse with a ticket desk

Think of a large warehouse that stores parcels for thousands of businesses. You do not get a shelf of your own and you never see the racks. You walk to the desk, hand over a parcel and a label (the **key**), and the clerk files it. Later anyone holding the label can ask for that parcel and gets the whole thing back. You cannot ask the clerk to open the parcel and swap page 40 of a book inside it; you can only hand in a replacement parcel under the same label. Behind the desk the warehouse makes several copies of everything and stores them in different buildings, so a fire in one building loses nothing.

Three details of the picture carry into the real thing. First, the label is only a string. A label such as `invoices/2026/12/inv-881.pdf` looks like a folder path, but the warehouse has no folders, only labels, and you can ask "show me every label that starts with `invoices/2026/`". Second, the warehouse knows almost nothing about what a parcel means: who owns it, which order it belongs to, whether it has been checked for viruses. Those facts belong in your own records, which is why every real design pairs an object store with a database. Third, the desk can hand out **signed vouchers**: a slip that says "whoever holds this may drop off one parcel under label X before 3 pm". That is the pre-signed URL, and it lets customers deal with the warehouse directly instead of passing every parcel through your office.

The analogy stops working at speed. A warehouse desk is slow; an object store answers the first byte of a read in tens of milliseconds and can serve thousands of requests per second per key prefix, with effectively unlimited total capacity.

## Block vs File vs Object Storage {#d5-block-file-object}

Storage systems differ in **what unit you address** and **what operations you get**. That single choice decides latency, sharing, consistency and how far the system can scale. There are three families.

### Block storage

**Block storage** exposes a raw device made of fixed-size blocks (typically 512 bytes or 4 KiB), addressed by number: "read block 1,048,576", "write these 4,096 bytes at block 2,000". There are no names, no files and no permissions at this level. An operating system puts a file system (ext4, XFS, NTFS) on top, or a database manages the blocks itself. A laptop's SSD is block storage; so is a cloud volume such as Amazon EBS, Google Persistent Disk or an Azure managed disk, which is a network-attached virtual disk.

Because the unit is small and the operations are low level, block storage gives the **lowest latency** (well under a millisecond for local NVMe, around a millisecond for network SSD volumes) and supports **random in-place updates**: changing one byte in the middle of a 100 GB file rewrites one block, not the file. That is exactly what databases need, which is why PostgreSQL, MySQL and Kafka run on block storage. The cost is that a block device is normally attached to **one machine at a time**. Two servers writing to the same blocks without coordination corrupt each other's file system. A volume also lives in one zone, has a size you provision in advance, and you pay for provisioned capacity whether you use it or not.

### File storage

**File storage** exposes a shared hierarchy of directories and files over a network protocol, usually NFS (Network File System) or SMB (Server Message Block). Many machines mount the same file system at once and see the same paths. It keeps the familiar **POSIX** semantics (the Portable Operating System Interface standard that defines open, read, write, seek, rename, permissions and locks), so ordinary programs work unchanged. Amazon EFS, Azure Files, Google Filestore and an office NAS (network-attached storage) box are file storage.

The shared namespace is the reason to choose it: a fleet of render servers reading the same asset library, a legacy application that expects a directory, home directories for many users. The cost is that the file system must keep directory structure, locks and metadata consistent across clients, which makes metadata operations (listing a directory of a million files, renaming a directory) slow, and puts a practical ceiling on scale and throughput far below object storage. Latency is usually a few milliseconds per operation.

### Object storage

**Object storage** exposes a flat namespace of **objects**, each identified by a key inside a **bucket** (a named container with its own settings and permissions). The operations are whole-object and HTTP-shaped: `PUT` an object, `GET` it (or a byte range of it), `HEAD` its metadata, `DELETE` it, and `LIST` keys by prefix. There is no seek-and-write: to change an object you upload a new version of it.

Giving up in-place updates and shared locking buys enormous scale. Because each object is immutable once written and independent of every other object, the service can spread objects across thousands of machines, place copies or erasure-coded fragments in several data centres, and add capacity without anyone provisioning anything. You pay per gigabyte stored per month and per request, with no capacity planning. The price is latency: time to first byte is typically tens of milliseconds, and every operation is an HTTP request with its overhead.

```mermaid title="Three ways to address stored bytes"
flowchart LR
  subgraph Block["Block storage"]
    VM1["One server"] -->|"read/write block 2000"| Vol[("Volume")]
  end
  subgraph File["File storage"]
    S1["Server A"] -->|"open /assets/logo.png"| NFS[("Shared file system")]
    S2["Server B"] -->|"open /assets/logo.png"| NFS
  end
  subgraph Object["Object storage"]
    C1["Browser"] -->|"GET bucket/key"| OS[("Bucket")]
    C2["Service"] -->|"PUT bucket/key"| OS
  end
```

Notice the arrows. Block storage has one consumer and talks in block numbers; file storage has many consumers sharing paths and locks; object storage has unlimited consumers, including browsers on the public internet, speaking HTTP to keys.

### Side by side

| | Block | File | Object |
|---|---|---|---|
| Unit addressed | Numbered block | Path in a directory tree | Key in a flat bucket |
| Interface | Device driver (iSCSI, NVMe) | NFS / SMB, POSIX calls | HTTP API (`PUT`, `GET`, `LIST`) |
| Partial update in place | Yes, any block | Yes, seek and write | No, replace the whole object (range reads only) |
| Shared by many machines | Normally no | Yes | Yes, including the internet |
| Typical latency | Under 1 ms to about 1 ms | A few ms | Tens of ms to first byte |
| Scale | One volume, sized in advance (up to tens of TiB) | Large, but metadata-bound | Effectively unlimited objects and bytes |
| Cost model | Provisioned capacity and IOPS | Used capacity, higher per GB | Used capacity, lowest per GB, plus per request |
| Failure behaviour | Volume tied to one zone; snapshot for safety | Service-level replication within a region | Copies or fragments across zones by default |
| Choose it for | Databases, boot disks, anything needing random writes | Shared directories, lift-and-shift apps, content tools | Media, backups, logs, data lakes, static websites, ML datasets |

The numbers in the latency row are typical figures for cloud services in 2025 and vary by product tier; the ordering is what matters.

### Choosing in practice

Most real systems use all three, each where it fits. A photo-sharing service runs PostgreSQL on block volumes, stores the photos themselves in object storage, and may use a small shared file system for a legacy image-processing tool. Questions that decide the choice:

1. **Does the workload change bytes in the middle of existing files?** Databases and virtual machine disks do; use block storage. Photos, videos and backups do not; use object storage.
2. **Do many machines need the same files through ordinary file calls?** If yes and the program cannot be changed to speak HTTP, use file storage.
3. **Will the data grow without a clear limit, or be read by clients outside your network?** Object storage, usually fronted by a CDN ([[d5-cdn]]).
4. **Is latency per operation critical below a few milliseconds?** Block storage, or a cache in front of object storage ([[d5-caching]]).

> [!NOTE] Object storage is not a file system, even when it looks like one
> Tools such as `s3fs` or Mountpoint for Amazon S3 mount a bucket as a directory. They translate file calls into HTTP requests and cannot change the underlying model: renaming a "directory" copies and deletes every object under the prefix, appending to a file rewrites it, and two writers do not get file locks. Use them for read-heavy or sequential workloads, not as a drop-in replacement for a shared file system.

```quiz
Q: A team wants to run PostgreSQL with its data directory on an object storage bucket mounted as a file system, to save money. What is the main reason this is a bad idea?
- [ ] Object storage is less durable than block storage
- [x] PostgreSQL rewrites small parts of its files in place and relies on fsync and file semantics that object storage does not provide, so every page write would become a whole-object rewrite with high latency
- [ ] Object storage cannot hold files larger than 1 GB
- [ ] Buckets can only be read over the public internet
> A database updates 8 KiB pages in the middle of large files and calls `fsync` to make them durable in order. Object storage only replaces whole objects, each operation costs tens of milliseconds, and the mount layer cannot give the same durability ordering. Object storage is actually *more* durable than a single volume, can hold multi-terabyte objects, and can be private. Databases belong on block storage; they can still ship their backups and archived WAL files to object storage.
```

## Objects, Metadata & Immutable Blobs {#d5-object-metadata}

An **object** is three things stored together under one key: the **data** (the bytes, sometimes called the blob, short for binary large object), **system metadata** that the service maintains (size, last-modified time, content type, an entity tag or checksum, storage class, encryption settings, version ID) and **user metadata**, a small set of key-value headers you attach when writing (for example `x-amz-meta-uploaded-by: user-42`). This section explains how to name objects, what "immutable" really means, and why the facts your application cares about belong in a database rather than in the object store.

### Keys, buckets and the missing folders

A **bucket** is a top-level container. Its name is usually globally unique within the provider, and settings such as region, versioning, encryption, access policy and lifecycle rules apply per bucket. Inside it, an object's **key** is an arbitrary string up to about 1,024 bytes. The namespace is **flat**: `users/42/avatar.jpg` is one string, not a file inside folder `42` inside folder `users`. Consoles draw folders because listing by **prefix** with a **delimiter** (`/`) lets them group keys, but nothing is stored for the folder itself.

This has practical consequences. There is no cheap rename: "moving" `users/42/` to `archive/users/42/` means copying every object and deleting the originals. Listing is paginated (1,000 keys per page in S3) and costs a request per page, so listing a prefix with a hundred million keys is slow and not free. And the key often determines how the service spreads load internally. S3, for example, documents per-prefix request rates of at least 3,500 writes and 5,500 reads per second and splits busy prefixes automatically over time; a design that funnels every request through one prefix, such as keys that start with today's date, concentrates load while that split catches up. Spreading keys under many prefixes, for instance by starting them with a hash or a random ID, removes the issue.

A good key scheme therefore has three properties:

- **Generated by the server, never by the user.** User-supplied file names collide, contain path tricks (`../`) and leak personal data into URLs and logs. Keep the original file name as metadata in your database.
- **Unique and unguessable where access is not otherwise controlled.** A random identifier such as a UUID or a 128-bit random token, as in `photos/8f3a…/original.jpg`.
- **Grouped by lifecycle.** Objects that should expire together or move to a cheaper class together share a prefix (`tmp/`, `exports/2026-12/`), because lifecycle rules match by prefix and tags.

### Immutable blobs and versions

Objects are written whole and **never modified in place**. A second `PUT` to the same key replaces the object atomically: readers see either the complete old object or the complete new one, never a mixture. Most designs go one step further and **never overwrite at all**: each new version of a file gets a new key, and the database row points at the current key. This is the **immutable blob** pattern, and it pays off in several places. Caches and CDNs can keep an immutable object forever because its content can never change under that key ([[d5-cdn-ttl-invalidation]]). There is no window in which a reader sees an old version from one replica and a new one from another. Rolling back means pointing the row back at the previous key.

A stronger form is **content addressing**: the key is a hash of the content, such as `blobs/sha256/9f86d0…`. Identical files map to the same key, giving free deduplication, and the key itself verifies the content. File-sync products and container registries use this idea; Docker image layers, for example, are addressed by their SHA-256 digest.

When objects *are* overwritten, **versioning** keeps the old ones. With versioning enabled on a bucket, each `PUT` creates a new version with its own version ID, and a `DELETE` adds a **delete marker** rather than removing data, so an accidental overwrite or deletion can be undone. Versions are billed as stored bytes, so versioned buckets need lifecycle rules that expire noncurrent versions after some days.

Consistency is simpler than it used to be. Since December 2020 S3 gives **strong read-after-write consistency** for all `PUT`, `DELETE` and `LIST` operations: once a write is acknowledged, every subsequent read and list sees it. Google Cloud Storage and Azure Blob Storage also document strong consistency for object reads after writes. Older articles that warn about eventually consistent overwrites on S3 describe behaviour that no longer applies. What object stores generally do **not** give you is multi-object transactions: there is no way to write two objects atomically, which is one more reason the database is the place where you record "this upload is complete".

Since 2024, S3 also supports **conditional writes**: a `PUT` with `If-None-Match: *` succeeds only if the key does not exist, and `If-Match` with an entity tag succeeds only if the object has not changed since you read it. That turns a key into a compare-and-set slot, useful for leases and for "create once" semantics, without a separate lock service.

### The pointer pattern: bytes in the store, facts in the database

The object store answers "what bytes are stored under this key". Your application needs to know much more: who owns the file, whether the upload finished, whether a virus scan passed, which thumbnails exist, whether the owner deleted their account, who it is shared with. Those facts need queries, indexes, joins and transactions, which object storage does not offer. So every serious design keeps a **metadata table** in a database, with one row per logical file that points at the object's key.

```sql title="A metadata table for uploaded photos"
CREATE TABLE photos (
  id            UUID PRIMARY KEY,
  owner_id      BIGINT NOT NULL,
  object_key    TEXT NOT NULL UNIQUE,      -- e.g. photos/8f3a.../original
  status        TEXT NOT NULL,             -- PENDING, READY, QUARANTINED, DELETED
  content_type  TEXT,
  size_bytes    BIGINT,
  sha256        TEXT,                      -- verified after upload
  original_name TEXT,                      -- user's file name, never used as the key
  created_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ON photos (owner_id, created_at DESC);
```

The database is the **source of truth** for what exists from the product's point of view; the object store is the source of truth for the bytes. Listing a user's photos is an indexed query on `photos`, not a `LIST` on the bucket, which would be slower, paginated and unable to filter by anything but prefix.

### Keeping the two in agreement

There is no transaction that spans a database and an object store, so they drift apart in predictable ways:

- A row exists in `PENDING` but the client never uploaded the bytes (closed the app, lost signal).
- The bytes arrived but the client never called "complete", so the row is still `PENDING`.
- A row was deleted but its object was not (an operator ran a manual `DELETE`, or the object deletion failed).
- An object exists that no row mentions, an **orphan**, still costing money every month.

The standard answer has two parts. First, order operations so the common failure leaves a harmless state: create the `PENDING` row before issuing an upload URL, and on deletion mark the row `DELETED` first and remove bytes afterwards, so you can never point at bytes that are gone. Second, run a **reconciler**: a periodic job that walks both sides and repairs what it can. Storage event notifications (S3 can publish "object created" events to a queue or function) let you mark uploads complete without trusting the client, and the reconciler catches whatever the events missed.

The simulation below creates 1,000 uploads over ten hours, makes some clients vanish before uploading and some after uploading but before confirming, deletes three rows by hand to create orphans, and then runs one reconciliation pass.

```js title="reconcile.js"
// Bytes live in the object store, facts about them in a database. Uploads can die halfway,
// so the two drift apart. A reconciler compares them and repairs what it safely can.
function rng(seed) {
  return () => {
    seed |= 0; seed = (seed + 0x6D2B79F5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const rand = rng(2026);
const db = new Map();          // photo id -> { key, status, createdAt }
const store = new Map();       // object key -> { size }
const HOUR = 3600;

// 1,000 uploads over 10 hours. Each: insert a PENDING row, client PUTs bytes, then
// "complete" marks the row READY. Some clients vanish before or after the PUT.
for (let i = 1; i <= 1000; i++) {
  const t = Math.floor(i * 36);                    // one upload every 36 s
  const key = `photos/${i.toString(36).padStart(4, '0')}/original`;
  db.set(i, { key, status: 'PENDING', createdAt: t });
  const r = rand();
  if (r < 0.05) continue;                          // client never uploaded
  store.set(key, { size: 1_500_000 + Math.floor(rand() * 1_000_000) });
  if (r < 0.09) continue;                          // uploaded, never called complete
  db.get(i).status = 'READY';
}
// An operator deleted 3 rows by hand without deleting their objects.
for (const id of [17, 400, 777]) db.delete(id);

function reconcile(now) {
  const GRACE = 1 * HOUR;          // a PENDING upload younger than this may still finish
  const stats = { promoted: 0, expired: 0, orphansDeleted: 0, orphanBytes: 0 };
  const referenced = new Set();
  for (const [id, row] of db) {
    referenced.add(row.key);
    if (row.status !== 'PENDING' || now - row.createdAt < GRACE) continue;
    if (store.has(row.key)) { row.status = 'READY'; stats.promoted++; }  // bytes arrived
    else { db.delete(id); stats.expired++; }                             // never arrived
  }
  for (const [key, obj] of store) {
    if (!referenced.has(key)) { stats.orphansDeleted++; stats.orphanBytes += obj.size; store.delete(key); }
  }
  return stats;
}
const count = s => [...db.values()].filter(r => r.status === s).length;
console.log(`before: rows READY ${count('READY')}, PENDING ${count('PENDING')}, objects ${store.size}`);
const s = reconcile(10 * HOUR);
console.log(`reconcile: promoted ${s.promoted}, expired ${s.expired}, ` +
  `orphans deleted ${s.orphansDeleted} (${(s.orphanBytes / 1e6).toFixed(1)} MB)`);
console.log(`after:  rows READY ${count('READY')}, PENDING ${count('PENDING')}, objects ${store.size}`);
```

```output
before: rows READY 916, PENDING 81, objects 960
reconcile: promoted 38, expired 35, orphans deleted 3 (5.8 MB)
after:  rows READY 954, PENDING 8, objects 957
```

Walk through the numbers. Before reconciliation, 81 rows are stuck in `PENDING` and there are 960 objects for 997 rows, so the sides clearly disagree. The pass promotes 38 rows whose bytes did arrive, expires 35 rows whose bytes never came, and deletes the 3 orphans the operator created. Eight rows stay `PENDING` because they are younger than the one-hour **grace period**: their clients may still be uploading, and expiring them now would break a live upload. The grace period is the key design choice; too short and you delete in-progress work, too long and abandoned rows linger.

Two refinements make this production-safe. Before promoting a row, check the object with a `HEAD` request and compare its size and checksum to what the client declared, so a truncated upload is not marked ready. And never delete an orphan the moment you see it: in a real system the object might belong to an upload whose row is being written right now. Delete only orphans older than the grace period, or tag new objects and let a lifecycle rule remove untagged ones.

### Storage classes and lifecycle rules

Not all bytes are read equally. A photo is viewed heavily in its first week and rarely after a year; a backup is read only during a disaster. Providers offer **storage classes** that trade storage price against retrieval price and delay: a standard class for hot data, infrequent-access classes that cost roughly half as much per gigabyte but charge per retrieval and have a minimum storage duration, and archive classes (S3 Glacier tiers, GCS Archive, Azure Archive) that cost a small fraction of standard but take minutes to hours to restore. **Lifecycle rules** move objects between classes or delete them automatically by age, prefix or tag: "move `photos/` to infrequent access after 90 days", "delete `tmp/` after 1 day", "expire noncurrent versions after 30 days", "abort incomplete multipart uploads after 7 days". Prices and minimum durations change over time and by region, so check the current price list when estimating; what stays true is the shape of the trade-off.

```quiz
Q: Your service stores each user's documents under keys like `docs/{userId}/{originalFileName}` and lists a user's documents with a bucket LIST call. Which change fixes the most problems at once?
- [ ] Turn on bucket versioning
- [ ] Rename keys to start with the upload date so they sort chronologically
- [x] Generate opaque keys on the server, store owner, file name and status in a metadata table, and list documents from the table
- [ ] Move the bucket to an infrequent-access storage class
> User-supplied file names collide when a user uploads two files with the same name, leak personal data into URLs, and allow path tricks; listing via the bucket gives no filtering, sorting or status. A metadata table with server-generated keys fixes all of these and lets you track upload status. Versioning only protects overwrites. Date-first keys concentrate load on one prefix at a time. Storage class affects cost, not correctness.
```

## Pre-Signed Upload / Download Flows {#d5-presigned-upload}

A **pre-signed URL** is a link to one object that carries its own permission: the URL includes an expiry time and a cryptographic signature made with credentials the storage service trusts, so anyone holding it can perform exactly one kind of request (say, `PUT` this key) until it expires, without having any credentials of their own. Pre-signed URLs let browsers and mobile apps upload and download directly to and from object storage while your application stays in control of who may do what.

### Why not stream uploads through the API?

The obvious design sends the file to your API server, which writes it to the bucket. It works, and it wastes your most expensive tier. Take a photo app with 10 million uploads a day of 3 MB each:

1. Average upload rate: 10,000,000 / 86,400 s ≈ **116 uploads per second**. With a peak of three times the average, about **350 per second**.
2. Peak inbound bytes: 350 × 3 MB ≈ 1,050 MB/s ≈ **8.4 Gbit/s**. Proxying means the same bytes leave the API servers again towards storage, so the API tier moves about **17 Gbit/s** at peak.
3. Connection time: a phone uploading 3 MB over a 1 Mbit/s uplink takes about 24 seconds. By **Little's law** (concurrency = arrival rate × time in system), the API tier holds 350 × 24 ≈ **8,400 open uploads** at peak, each pinning memory and a connection or thread.

None of that work is business logic. With pre-signed URLs the API handles two tiny requests per upload (ask for a URL, confirm completion) and the object store, which is built to absorb bulk bytes from millions of clients, takes the 8.4 Gbit/s.

### The upload flow

```mermaid title="Direct upload with a pre-signed URL"
sequenceDiagram
  participant C as Client
  participant API as API server
  participant DB as Metadata DB
  participant S as Object store
  participant Q as Event queue
  C->>API: POST /photos (type, size)
  API->>API: authorise, validate, choose key
  API->>DB: insert row (PENDING)
  API-->>C: photo id, pre-signed PUT URL (5 min)
  C->>S: PUT bytes to the URL
  S-->>C: 200 with ETag
  S->>Q: object created event
  Q->>API: worker: HEAD, verify size and checksum
  API->>DB: status READY (or QUARANTINED)
```

The important points in the diagram: the API decides the key and records the upload *before* any bytes move, the bytes go straight from client to store, and the row becomes `READY` because the **store's own event** arrived and the worker checked the object, not merely because the client said so. A client can still call a "complete" endpoint to make the UI snappy, but the server verifies before trusting it.

### How the signature works

The signing side (your API, using a service credential) builds a **canonical string** from the parts of the request that must not change: method, bucket and key, expiry, and any headers it wants to pin such as `Content-Type`. It computes an HMAC (hash-based message authentication code, here with SHA-256) of that string with a secret key and puts the result in the query string. The storage service, which knows the same secret (or the key it was derived from), rebuilds the canonical string from the incoming request, recomputes the HMAC and compares. If anyone changes the key, the method or the expiry, the signatures no longer match. Real schemes such as AWS Signature Version 4 derive a signing key per date, region and service and sign more fields, but the principle is identical.

The Java program below implements a toy version of the scheme and shows which tampering it catches.

```java title="Main.java"
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

// A toy pre-signed URL scheme: the API server and the storage service share a secret.
// The server signs (method, bucket, key, expiry); storage recomputes and compares.
// Real schemes (for example AWS Signature Version 4) sign more fields the same way.
public class Main {
    static final byte[] SECRET = "demo-secret-never-ship-this".getBytes(StandardCharsets.UTF_8);

    static String sign(String method, String path, long expiresAt) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(SECRET, "HmacSHA256"));
        String toSign = method + "\n" + path + "\n" + expiresAt;
        return HexFormat.of().formatHex(mac.doFinal(toSign.getBytes(StandardCharsets.UTF_8)));
    }

    static String presign(String method, String path, long now, long ttlSeconds) throws Exception {
        long exp = now + ttlSeconds;
        return path + "?expires=" + exp + "&sig=" + sign(method, path, exp);
    }

    // What the storage service does for every request that carries a signature.
    static String verify(String method, String url, long now) throws Exception {
        String path = url.substring(0, url.indexOf('?'));
        String query = url.substring(url.indexOf('?') + 1);
        long exp = Long.parseLong(query.split("&")[0].split("=")[1]);
        String sig = query.split("&")[1].split("=")[1];
        byte[] expected = sign(method, path, exp).getBytes(StandardCharsets.UTF_8);
        // Constant-time comparison so timing does not leak how many characters matched.
        if (!MessageDigest.isEqual(expected, sig.getBytes(StandardCharsets.UTF_8))) {
            return "403 SignatureDoesNotMatch";
        }
        if (now > exp) return "403 Request has expired";
        return "200 OK";
    }

    public static void main(String[] args) throws Exception {
        long now = 1_766_000_000L;                       // a fixed clock keeps output stable
        String url = presign("PUT", "/uploads/user-42/photo-9.jpg", now, 300);
        System.out.println("URL: " + url.substring(0, 70) + "...");
        System.out.println("PUT at +10s:        " + verify("PUT", url, now + 10));
        System.out.println("GET with PUT URL:   " + verify("GET", url, now + 10));
        String otherKey = url.replace("user-42", "user-43");
        System.out.println("edited key:         " + verify("PUT", otherKey, now + 10));
        String longer = url.replace("expires=" + (now + 300), "expires=" + (now + 86_400));
        System.out.println("edited expiry:      " + verify("PUT", longer, now + 10));
        System.out.println("PUT at +301s:       " + verify("PUT", url, now + 301));
    }
}
```

```output
URL: /uploads/user-42/photo-9.jpg?expires=1766000300&sig=79534b8863cd10f1c7...
PUT at +10s:        200 OK
GET with PUT URL:   403 SignatureDoesNotMatch
edited key:         403 SignatureDoesNotMatch
edited expiry:      403 SignatureDoesNotMatch
PUT at +301s:       403 Request has expired
```

Read the five results. The genuine request succeeds. Using the URL with a different method fails, because the method is part of the signed string: an upload URL cannot be reused to read the object. Editing the key to reach another user's file fails, and so does stretching the expiry, because both are signed. After the expiry the signature is still valid but the request is refused. Notice what the scheme does *not* protect: anyone who obtains the URL before it expires can use it. The secret never leaves the server, but the URL itself is a bearer token.

### Controls that make direct uploads safe

A pre-signed `PUT` lets a stranger write bytes into your bucket, so constrain it:

- **Short expiry.** Minutes for uploads, minutes to an hour for downloads. AWS Signature Version 4 caps pre-signed URLs at seven days, and a URL signed with temporary credentials stops working when those credentials expire, whichever comes first.
- **The server chooses the key.** Never let the client pick it, or one user can overwrite another's object.
- **Pin what you can.** Sign the `Content-Type` and, where supported, a checksum, so the client must send what it declared. To enforce a maximum size, use a **pre-signed POST** with a policy document (S3 supports a `content-length-range` condition) or check the size after upload and reject the object.
- **Treat uploads as untrusted until verified.** Land them in a private quarantine prefix or bucket, run content checks (file type sniffing, image decoding, malware scanning) from the storage event, and only then copy or mark them as servable.
- **Keep the bucket private.** Block public access at the account and bucket level; reads go through pre-signed GET URLs or a CDN that authenticates to the bucket ([[d5-edge-origin]]).
- **Keep URLs out of logs and analytics.** A pre-signed URL in an access log or a `Referer` header is a usable credential until it expires.
- **Configure CORS (Cross-Origin Resource Sharing)** on the bucket so browsers on your web origin, and only that origin, may `PUT` to it.

Revoking a pre-signed URL before it expires is hard: you would have to revoke the credentials that signed it, which invalidates every URL they signed. That is the main reason expiries are short.

### The download flow

Downloads mirror uploads. For private files, the API checks that the requester may see the file, then returns a pre-signed `GET` URL (or a redirect to one) with a short expiry. The browser fetches the bytes directly from storage. Two variations are common. **Content-Disposition** can be fixed in the signed request so the file downloads with its friendly original name instead of the opaque key. And for files read by many users, such as public photos or course videos, you put a CDN in front of the bucket and sign **CDN URLs or cookies** instead, so repeated reads are served from edge caches rather than the bucket ([[d5-cdn]]). Range requests (`Range: bytes=…`) let video players and download managers fetch only the parts they need, and work with pre-signed URLs too.

```quiz
Q: A pre-signed PUT URL with a 15-minute expiry leaked into a public chat 5 minutes after it was issued. What can someone who finds it do?
- [ ] Read every object in the bucket until the URL expires
- [ ] Nothing, because the signature is tied to the original client's IP address by default
- [x] Upload bytes to that one key with that method until the 15 minutes are up, unless the upload already completed and the server rejects or replaces later writes
- [ ] Use the signature to sign their own URLs for other keys
> The signature covers one method, one key and one expiry, so the finder can only repeat that request: here, write that key for the remaining 10 minutes. They cannot read other objects or derive new signatures, because the signing secret never left the server. Signatures are not bound to IP addresses by default (some services allow such conditions). Defences: short expiries, server-side verification after upload, and conditional writes or a fresh key per attempt so a later PUT cannot silently replace a verified file.
```

## Multipart Uploads, Chunking & Checksums {#d5-large-file-multipart}

A **multipart upload** sends one large object as many independently uploaded **parts** that the storage service stitches together at the end. It exists because a single multi-gigabyte HTTP request is fragile: if the connection drops at 95%, everything starts again, one TCP stream rarely fills a fast link, and nothing checks the data piece by piece. Splitting the file fixes all three. This section covers how multipart uploads work, how to size parts, how to resume, and how checksums prove that the bytes you stored are the bytes you sent.

### How a multipart upload works

The protocol in S3, and in most S3-compatible stores, has four calls:

1. **Initiate.** `CreateMultipartUpload` for a key returns an **upload ID**. Nothing is visible under the key yet.
2. **Upload parts.** `UploadPart` with the upload ID and a **part number** (1 to 10,000) sends one part. Parts may be uploaded in any order and in parallel, and re-uploading a part number replaces that part. Each response returns the part's ETag. Each part can have its own pre-signed URL, so browsers can upload parts directly.
3. **Complete.** `CompleteMultipartUpload` with the ordered list of part numbers and their ETags (and checksums, if used) assembles the object atomically. Only now does the key become readable.
4. **Abort**, if you give up. Until it is completed or aborted, an upload's parts are stored and **billed** but invisible. A lifecycle rule that aborts incomplete multipart uploads after a few days is standard hygiene; without one, abandoned parts accumulate silently.

S3's limits are a useful reference: parts from 5 MiB to 5 GiB (the last part may be smaller), at most 10,000 parts per upload, and a single non-multipart `PUT` of up to 5 GB. AWS recommends multipart for objects above roughly 100 MB. Other services have similar but not identical limits (Google Cloud Storage offers both an S3-compatible multipart API and its own resumable uploads; Azure uses blocks committed with a block list), so check the documentation of the one you use.

### Choosing a part size

Part size trades the cost of a failure against the number of requests. Work it through for a 20 GiB video uploaded from a home connection at 50 Mbit/s with a 1% chance that any given minute of transfer hits an error:

- With **8 MiB parts**: 20 × 1,024 / 8 = **2,560 parts**. Each takes 8 × 8 / 50 ≈ 1.3 s. A failure costs one 1.3-second retry. Comfortably under the 10,000-part limit.
- With **64 MiB parts**: 320 parts of about 10.7 s each. A failure wastes up to 10.7 s, still fine.
- The **limit** check: the smallest part size that fits a file of size F is F / 10,000. A 5 TiB object needs parts of at least 5 × 1,048,576 / 10,000 ≈ 525 MiB.

A common rule of thumb is 8 to 100 MiB for ordinary networks, larger only when the file is so big that the 10,000-part limit forces it. Unreliable mobile links favour the small end.

**Parallelism** is the other lever. One TCP connection's throughput is limited by its window and the round-trip time, so uploading 4 to 16 parts at once usually fills a fast link far better than one stream. More parallelism also means more memory for buffers and more contention on a slow uplink, so clients typically cap it and adapt.

### Resuming after a crash

Because the server keeps uploaded parts under the upload ID, a client that crashes can resume: it calls `ListParts` to learn which part numbers already arrived (with their ETags and sizes), uploads only the missing ones, and completes. The client must persist the upload ID and the part plan (file identity, part size) somewhere that survives a restart, such as local storage on a phone or the metadata row in your database. That is what makes a "resumable upload" feature work.

### Checksums: proving the bytes arrived intact

TCP has a checksum, and TLS authenticates every record, so why add more? Because corruption happens outside the network too: in client memory, a buggy proxy, a disk controller or a storage node. An **end-to-end checksum** is computed by the sender from the original bytes and verified by the receiver against what it stored, so anything that went wrong anywhere in between is caught.

- **Per-part checksums.** Send a checksum with each part (S3 accepts `Content-MD5` and, since 2022, CRC32, CRC32C, SHA-1 and SHA-256, with CRC64NVME added later). The service recomputes it on receipt and rejects the part with an error (S3 returns `BadDigest`) if they differ, so only that part is retried.
- **A whole-object checksum.** Record a SHA-256 of the full file in your metadata table so you can verify downloads and detect silent corruption years later.
- **ETags are not file hashes.** For a single-part unencrypted upload, S3's ETag happens to be the MD5 of the content; for a multipart upload it is derived from the parts' checksums and ends with `-N` (the number of parts), and for some encryption modes it is neither. Treat an ETag as an opaque version identifier and use explicit checksums for integrity.

Recent AWS SDKs compute CRC checksums on uploads by default, so you often get per-part protection without writing code, but it is worth knowing what is being checked.

### Hands-on: retries, corruption and resume

The simulation below uploads a 2,000,000-byte file in 256 KiB parts (scaled down so it runs instantly; real S3 parts are at least 5 MiB). The network sometimes times out and sometimes flips a bit in flight. Every part carries a CRC32 that the server checks. The client crashes after four parts, and a second session resumes from the server's part list.

```js title="multipart.js"
// Multipart upload with per-part checksums, retries and resume after a client crash.
// Scaled down: a 2,000,000-byte file in 256 KiB parts (real S3 parts are 5 MiB to 5 GiB).
function rng(seed) {                       // mulberry32: small deterministic PRNG
  return () => {
    seed |= 0; seed = (seed + 0x6D2B79F5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const TABLE = new Uint32Array(256).map((_, n) => {
  let c = n;
  for (let k = 0; k < 8; k++) c = c & 1 ? 0xEDB88320 ^ (c >>> 1) : c >>> 1;
  return c >>> 0;
});
function crc32(bytes) {
  let c = 0xFFFFFFFF;
  for (const b of bytes) c = TABLE[(c ^ b) & 0xFF] ^ (c >>> 8);
  return (c ^ 0xFFFFFFFF) >>> 0;
}
const hex = n => n.toString(16).padStart(8, '0');

const rand = rng(42);
const file = new Uint8Array(2_000_000).map(() => Math.floor(rand() * 256));
const PART = 256 * 1024;
const parts = [];
for (let off = 0, no = 1; off < file.length; off += PART, no++)
  parts.push({ no, bytes: file.subarray(off, off + PART) });

// The "server" keeps uploaded parts per upload id, like an object store does.
const server = { uploads: new Map() };
const uploadId = 'up-7f3a';
server.uploads.set(uploadId, new Map());
function putPart(id, no, bytes, claimedCrc) {
  if (crc32(bytes) !== claimedCrc) return { ok: false, err: 'BadDigest' };
  server.uploads.get(id).set(no, crc32(bytes));
  return { ok: true };
}
const net = rng(3);
function send(part) {                              // flaky network: drops and bit flips
  const r = net();
  if (r < 0.15) return { ok: false, err: 'Timeout' };
  let bytes = part.bytes;
  if (r < 0.22) { bytes = bytes.slice(); bytes[100] ^= 0x01; }    // corrupted in flight
  return putPart(uploadId, part.no, bytes, crc32(part.bytes));
}
function uploadMissing(label, crashAfter = Infinity) {
  const done = server.uploads.get(uploadId);     // ListParts: what the server already has
  let sent = 0, attempts = 0;
  for (const part of parts) {
    if (done.has(part.no)) continue;
    if (sent === crashAfter) { console.log(`${label}: client crashed after ${sent} parts`); return; }
    let ok = false;
    for (let a = 1; a <= 4 && !ok; a++) {
      attempts++;
      const res = send(part);
      ok = res.ok;
      if (!ok) console.log(`${label}: part ${part.no} attempt ${a} failed (${res.err}), retrying`);
    }
    if (!ok) { console.log(`${label}: giving up on part ${part.no}; resume will retry it`); return; }
    sent++;
  }
  console.log(`${label}: sent ${sent} parts in ${attempts} attempts`);
}
console.log(`file ${file.length} bytes, ${parts.length} parts, whole-file crc32 ${hex(crc32(file))}`);
uploadMissing('session 1', 4);
console.log(`server has parts: ${[...server.uploads.get(uploadId).keys()].join(',')}`);
uploadMissing('session 2');
// Complete: the client lists every part's checksum; the server checks each one.
const stored = server.uploads.get(uploadId);
const allMatch = parts.every(p => stored.get(p.no) === crc32(p.bytes));
const listCrc = new Uint8Array(parts.flatMap(p => {
  const c = stored.get(p.no); return [c >>> 24, (c >>> 16) & 255, (c >>> 8) & 255, c & 255];
}));
console.log(`complete: all parts match = ${allMatch}, ` +
  `composite checksum ${hex(crc32(listCrc))}-${parts.length}`);
```

```output
file 2000000 bytes, 8 parts, whole-file crc32 11680188
session 1: part 2 attempt 1 failed (Timeout), retrying
session 1: part 3 attempt 1 failed (Timeout), retrying
session 1: client crashed after 4 parts
server has parts: 1,2,3,4
session 2: part 6 attempt 1 failed (BadDigest), retrying
session 2: part 8 attempt 1 failed (BadDigest), retrying
session 2: part 8 attempt 2 failed (Timeout), retrying
session 2: sent 4 parts in 7 attempts
complete: all parts match = true, composite checksum 49c8ac00-8
```

Trace what happened. Timeouts on parts 2 and 3 cost one extra attempt each, not a restart of the file. The crash after four parts lost nothing: session 2 asked the server what it had and uploaded only parts 5 to 8. Parts 6 and 8 were corrupted in flight; the server's CRC check rejected them with `BadDigest` and the client resent only those parts. At completion every stored part's checksum matches the original, and the **composite checksum** (a checksum of the part checksums, suffixed with the part count) identifies the assembled object, in the same spirit as S3's multipart ETags and composite checksums. Note that it is *not* the whole-file CRC printed on the first line, which is why you record a whole-file hash separately if you need one.

The retry loop has one more property worth noticing: retrying a part is **idempotent**, because uploading part 6 twice replaces part 6. That is what makes blind retries safe here, in contrast to retrying an "append" ([[d4-retries-side-effects]]).

### Chunking beyond uploads

The same idea, cutting files into pieces addressed by checksum, underpins file-sync products. A desktop sync client splits each file into chunks (often a few megabytes), hashes each chunk, and asks the server which hashes it already has; only new chunks are uploaded. Editing one paragraph of a large document then transfers one chunk, and identical files across users are stored once. **Fixed-size chunking** is simple but an insertion near the start shifts every later boundary; **content-defined chunking** chooses boundaries from a rolling hash of the content so that boundaries move with the data and an insertion changes only nearby chunks. This is the core of designs like [[d10-drive]].

On the read side, **range GETs** are multipart's mirror image: a downloader fetches several byte ranges in parallel and resumes from the last complete range after a failure.

```quiz
Q: A client uploads a 300 GiB database backup to S3 with 16 MiB parts. What happens?
- [ ] The upload succeeds; part size only affects speed
- [x] It fails, because 300 GiB / 16 MiB = 19,200 parts, more than the 10,000-part limit; the part size must be at least about 31 MiB
- [ ] It fails, because single objects are limited to 100 GiB
- [ ] It succeeds, but S3 merges small parts automatically into 5 GiB parts
> The number of parts is file size divided by part size: 300 × 1,024 / 16 = 19,200, above the 10,000 limit. The minimum part size is 300 × 1,024 / 10,000 ≈ 30.7 MiB, so 32 or 64 MiB parts work. S3's long-standing object size limit is 5 TB, far above 300 GiB, and the service never re-chunks parts for you. Good clients compute the part size from the file size before starting.
```

## Durability, Replication & Erasure Coding {#d5-storage-durability}

**Durability** is the probability that data you stored is still there, uncorrupted, after some period, usually a year. **Availability** is the probability that you can reach it right now. They are different promises: an object store can be briefly unavailable (requests time out during an incident) while losing nothing, and a system can be perfectly available while silently serving a corrupted file. Object stores are designed for extreme durability, and this section explains how, with the arithmetic behind the famous "eleven nines".

### What eleven nines means

S3's standard storage classes are designed for 99.999999999% durability per object per year. Translated: the expected annual chance of losing a given object is about 10⁻¹¹. If you store ten million objects, 10⁷ × 10⁻¹¹ = 10⁻⁴ objects are expected to be lost per year, or one object every ten thousand years on average. The availability figure for the same storage class is far lower, a design target of 99.99% with a 99.9% service-level agreement, which allows hours of errors per year. Durability numbers are design estimates from failure models, not measured guarantees, and they say nothing about the most common cause of data loss in practice: **people and software deleting or overwriting data**. Versioning, object lock (write-once retention that even administrators cannot shorten), backups to a separate account and cross-region replication are the defences against those.

### Replication

The simplest way to survive a disk failure is to keep **full copies** on different disks, machines and, ideally, availability zones (separate data centres within a region). With three copies, any two can be lost and the object is still readable, and a lost copy is rebuilt by reading one surviving copy. Reads are cheap: any one copy serves them. The cost is **storage overhead**: three copies means 3 bytes of raw disk per byte of data, a 200% overhead that becomes painful at petabyte scale.

### Erasure coding

**Erasure coding** stores data with far less overhead for the same or better protection. The object is split into **k data fragments**, and **m parity fragments** are computed from them, giving n = k + m fragments placed on different disks. The code is designed so that **any k of the n fragments** are enough to rebuild the object. Such a scheme is written RS(k, m) for the common Reed-Solomon codes; RS(6, 3) stores 9 fragments, tolerates any 3 losses, and uses 9 / 6 = 1.5 bytes of disk per byte of data.

The smallest example is a single parity fragment computed with XOR (exclusive or), which is what RAID 5 does. Take three data bytes `0x5A`, `0x3C` and `0xF0`. The parity is `0x5A ⊕ 0x3C ⊕ 0xF0 = 0x96`. Lose the second byte, and XOR everything that survives: `0x5A ⊕ 0xF0 ⊕ 0x96 = 0x3C`, the missing byte. XOR parity tolerates one loss; Reed-Solomon codes generalise the idea with arithmetic over finite fields so that m parity fragments tolerate any m losses.

Nothing is free. Erasure coding costs:

- **Repair traffic.** Rebuilding one lost fragment requires reading k surviving fragments, not one. When a 20 TB disk dies, RS(6, 3) reads about 6 × 20 = 120 TB across the cluster to rebuild it, versus 20 TB for replication. Codes such as Azure's Local Reconstruction Codes add extra local parity so that most single-fragment repairs read fewer fragments.
- **Read and write work.** Writes must compute parity; reads must gather k fragments from k machines (a small object may be stored replicated instead, because fragmenting it costs more than it saves). Reading while a fragment is missing requires decoding, so degraded reads are slower.
- **CPU and complexity.** Encoding and decoding are real computation, although modern CPUs do it at gigabytes per second.

### Hands-on: overhead versus durability

The model below is deliberately rough. Each fragment sits on its own disk; disks fail independently at 2% a year; a failed fragment is rebuilt within 24 hours; data is lost only if more fragments than the scheme tolerates fail within one such window. It ignores correlated failures, which the next subsection discusses, so the absolute numbers are optimistic. The *comparison* between schemes is what it is for.

```js title="durability.js"
// Rough durability model: each fragment sits on its own disk. A disk fails with an
// annual failure rate (AFR); a failed fragment is rebuilt within a repair window.
// Data is lost only if more fragments fail inside one window than the scheme tolerates.
// Independent failures only: real systems also face correlated loss (a rack, a bad batch).
const AFR = 0.02;                // 2% of disks fail per year (assumption)
const WINDOW_HOURS = 24;          // time to notice and rebuild a lost fragment
const p = AFR * WINDOW_HOURS / 8760;     // chance one disk fails inside one window
const windowsPerYear = 8760 / WINDOW_HOURS;

function choose(n, k) { let r = 1; for (let i = 1; i <= k; i++) r = r * (n - k + i) / i; return r; }
// P(at least `need` of n fragments fail in one window)
function atLeast(n, need) {
  let s = 0;
  for (let j = need; j <= n; j++) s += choose(n, j) * p ** j * (1 - p) ** (n - j);
  return s;
}
const schemes = [
  { name: '2 copies', n: 2, k: 1 },
  { name: '3 copies', n: 3, k: 1 },
  { name: 'RS(6,3)', n: 9, k: 6 },
  { name: 'RS(10,4)', n: 14, k: 10 },
];
console.log('scheme    | raw bytes per byte | survives | repair reads | annual loss  | nines');
for (const s of schemes) {
  const tolerate = s.n - s.k;                      // fragments you can lose
  const annual = windowsPerYear * atLeast(s.n, tolerate + 1);
  const nines = -Math.log10(annual);
  console.log(`${s.name.padEnd(9)} | ${(s.n / s.k).toFixed(2).padStart(18)} | ` +
    `${String(tolerate).padStart(8)} | ${String(s.k).padStart(12)} | ` +
    `${annual.toExponential(1).padStart(11)} | ${nines.toFixed(1)}`);
}
```

```output
scheme    | raw bytes per byte | survives | repair reads | annual loss  | nines
2 copies  |               2.00 |        1 |            1 |      1.1e-6 | 6.0
3 copies  |               3.00 |        2 |            1 |     6.0e-11 | 10.2
RS(6,3)   |               1.50 |        3 |            6 |     4.1e-13 | 12.4
RS(10,4)  |               1.40 |        4 |           10 |     3.6e-16 | 15.4
```

The table shows why large object stores erasure-code. RS(6, 3) uses **half the disk** of three-way replication and is roughly a hundred times more durable in this model, because it survives three simultaneous losses instead of two. RS(10, 4) is cheaper still and more durable again. The "repair reads" column is the bill: every rebuild of a lost fragment reads 6 or 10 fragments instead of 1. Also notice how strongly the **repair window** matters: the loss probability scales with p raised to the number of failures needed, so halving the time to repair improves three-copy durability by a factor of about four. Fast detection and parallel rebuild are as important as the choice of code.

### Placement, correlated failures and bit rot

Independent-failure models flatter every scheme, because real failures are correlated. A power event takes out a rack; a firmware bug hits every disk from one batch; a whole availability zone floods. Durable systems therefore spread fragments across **failure domains**: no two fragments of an object on the same disk, machine or rack, and fragments spread over several zones so that losing one zone leaves at least k fragments. RS(6, 3) placed as three fragments in each of three zones survives a whole-zone loss exactly (three fragments lost, three tolerated). RS(10, 4) spread over three zones does not: a zone holds about five of the fourteen fragments, one more than it can lose. Region-wide disasters need a copy in another region, which is what **cross-region replication** provides, asynchronously, with the same lag and loss-window reasoning as database replication ([[d4-sync-async-replication]]).

Disks also decay silently: a sector that read correctly last year can return wrong data today, a phenomenon called **bit rot**. Object stores store a checksum with every fragment and run **scrubbers** that read fragments in the background, compare them to their checksums and rebuild any that fail. Without scrubbing, a corrupted fragment would only be discovered when it was needed for a repair, at the worst possible time.

```quiz
Q: A storage team must store 12 PB of logical data across three availability zones and survive the loss of a whole zone. Which scheme meets the requirement with the least raw disk?
- [ ] Three-way replication, one copy per zone (36 PB raw)
- [ ] RS(10, 4), fragments spread evenly over the three zones (16.8 PB raw)
- [x] RS(6, 3), three fragments per zone (18 PB raw)
- [ ] Two-way replication in two of the zones (24 PB raw)
> Losing a zone removes every fragment in it. RS(6, 3) with three fragments per zone loses exactly three, which it tolerates, for 1.5 × 12 = 18 PB. RS(10, 4) is cheaper (1.4 × 12 = 16.8 PB) but a zone holds about five of its fourteen fragments, more than the four it can lose, so a zone failure makes data unreadable. Two copies in two zones fails if the wrong zone is lost together with a disk in the other; three full copies work but cost twice as much as RS(6, 3).
```

## How an object store works internally

You rarely build an object store, but knowing its parts explains its behaviour and is the core of the case study [[d10-object-storage]]. A typical design separates three concerns.

```mermaid title="Inside an object store"
flowchart TB
  C["Clients (HTTP)"] --> FE["Front end: TLS, auth, signature check, rate limits"]
  FE --> MD[("Metadata service: bucket + key -> version, size, checksum, placement")]
  FE --> PL["Placement: choose disks in different racks and zones"]
  PL --> Z1["Storage nodes, zone A"]
  PL --> Z2["Storage nodes, zone B"]
  PL --> Z3["Storage nodes, zone C"]
  BG["Background: repair, scrub, lifecycle, garbage collection"] --> MD
  BG --> Z1
  BG --> Z2
  BG --> Z3
```

Notice that the bytes and the index of the bytes live in different systems, exactly as in your application's own pointer pattern, and that background processes do as much work as the request path.

A `PUT` arrives at a stateless **front end** that terminates TLS, checks the signature and permissions, and applies rate limits. The front end asks a **placement** component for a set of storage nodes in distinct failure domains, streams the data to them (as replicas or as erasure-coded fragments), waits for enough of them to confirm the write is on disk, and only then writes a record to the **metadata service**: bucket, key, version, size, checksum and where the fragments are. Writing the metadata record last is what makes the `PUT` atomic: until it exists, readers cannot find the object; once it exists, all fragments are already durable. A `GET` looks up the metadata record, fetches enough fragments in parallel (often more than k, using the first k that arrive to cut tail latency), checks checksums and streams the result.

The metadata service is itself a large, partitioned, replicated key-value database, partitioned by bucket and key ([[d4-partitioning]]), and it is the part that must be strongly consistent. Background workers repair lost fragments, scrub for bit rot, apply lifecycle rules and garbage-collect fragments of deleted or overwritten objects.

## Worked example: storage for a photo-sharing app

Put the pieces together for a realistic design: a photo app where users upload from phones and view photos in feeds worldwide.

**Requirements.** Functional: upload a photo, view it in feeds at several sizes, delete a photo, delete an account with all its photos. Non-functional: uploads never routed through API servers; no acknowledged photo ever lost; feed images load quickly worldwide; private photos never exposed; storage cost kept in check.

**Assumptions.** 10 million uploads a day; originals average 3 MB; three resized derivatives total 0.5 MB per photo; each photo is viewed 100 times on average, mostly as a 200 KB feed-size image; peak traffic is three times the average.

**Estimates, step by step.**

| Quantity | Calculation | Result |
|---|---|---|
| Upload rate | 10,000,000 / 86,400 s, × 3 at peak | ≈ 116/s average, 350/s peak |
| Upload bandwidth at peak | 350 × 3 MB | ≈ 1 GB/s ≈ 8.4 Gbit/s into storage |
| New storage per day | 10,000,000 × 3.5 MB | 35 TB/day |
| Storage after one year | 35 TB × 365 | ≈ 12.8 PB (logical) |
| Views | 10,000,000 × 100 / 86,400, × 3 at peak | ≈ 11,600/s average, 35,000/s peak |
| View bandwidth at peak | 35,000 × 200 KB | ≈ 7 GB/s ≈ 56 Gbit/s, served by a CDN |
| Origin load with a 95% CDN hit rate | 5% of 35,000 | ≈ 1,750 GET/s to the bucket |
| Metadata rows per year | 3.65 billion × about 300 bytes | ≈ 1.1 TB/year before indexes |

**Cost and lifecycle.** At approximate list prices (S3 Standard around $0.023 per GB-month and Standard-IA around $0.0125 in a major US region; prices change, so check current figures), a full year's 12.8 PB in Standard costs about 12,775,000 GB × $0.023 ≈ **$294,000 per month**. A lifecycle rule that moves originals older than 90 days to the infrequent-access class keeps about 3.15 PB hot (≈ $72,000) and 9.6 PB cool (≈ $120,000), about **$193,000 per month**, a third less. The catch is the per-GB retrieval charge on infrequent-access reads, which is acceptable here because old photos are rarely viewed and the CDN serves most of those views anyway.

**API.**

```http title="Photo upload and view API"
POST   /v1/photos                 -> 201 { photoId, uploadUrl, expiresAt }
POST   /v1/photos/{id}/complete   -> 202 (verification continues asynchronously)
GET    /v1/photos/{id}            -> 200 { status, urls: { small, medium, large } }
DELETE /v1/photos/{id}            -> 204
```

**Architecture.**

```mermaid title="Photo storage architecture"
flowchart LR
  App["Mobile app"] -->|"1. request upload"| API["Photo API"]
  API --> DB[("Metadata DB")]
  App -->|"2. PUT original"| B[("Uploads bucket, private")]
  B -->|"3. created event"| Q["Queue"]
  Q --> W["Workers: verify, scan, resize"]
  W --> P[("Photos bucket, private")]
  W --> DB
  Viewer["Feed viewer"] --> CDN["CDN"]
  CDN -->|"miss, authenticated"| P
```

Notice the two buckets. Uploads land in a private quarantine bucket with a lifecycle rule that deletes anything older than a day; only workers that have verified, scanned and resized a photo write it into the serving bucket. Viewers never touch either bucket directly; they get CDN URLs, signed for private photos.

**Data flow.** The app asks the API for an upload slot; the API inserts a `PENDING` row and returns a pre-signed URL for a key such as `uploads/{photoId}`. The app uploads (multipart for large videos, a single `PUT` for photos). The bucket's event lands on a queue; a worker checks size and checksum, decodes the image to prove it is an image, strips location metadata from the EXIF block if the product requires it, generates derivatives under immutable keys such as `photos/{photoId}/v1/800.jpg`, and marks the row `READY` with the derivative keys. Feeds read rows from the database and build CDN URLs from the keys.

**Deletion.** Deleting a photo marks the row `DELETED` immediately, so it disappears from every feed query. A worker then deletes the original, the derivatives and any noncurrent versions, and purges CDN copies if they could be cached beyond their expiry. Account deletion enqueues the same work for every photo the user owns; because the database lists them, the job does not need to list the bucket. Write down how long each step may take: regulations such as the GDPR (General Data Protection Regulation) require erasure without undue delay, and backups and replicas must be covered by the policy too ([[d5-data-lifecycle]]).

## Failure walkthroughs

### A storage node holding a fragment dies

1. The node stops answering heartbeats; the metadata service marks its disks unavailable after a timeout.
2. Reads of objects with a fragment there still succeed: the front end fetches k fragments from the remaining ones. Latency rises slightly for objects that now need decoding.
3. The repair service lists every fragment that lived on the dead disks and schedules rebuilds across many nodes in parallel, reading k fragments for each and writing the new fragment to a disk in the correct failure domain.
4. When repair finishes, every object is back to full redundancy. The danger window is the repair time: a second and third failure *in the same objects' fragment sets* during that window is what durability models count.

### The client loses connectivity halfway through a 4 GB upload

1. Parts already uploaded stay stored under the upload ID; nothing is visible under the final key.
2. When the app restarts, it reads its saved upload ID and part size, calls `ListParts`, and uploads only the missing parts, then completes.
3. If the user never returns, the multipart upload stays incomplete. The lifecycle rule aborts it after seven days and the parts stop costing money. The reconciler expires the `PENDING` row after its grace period.

### The object store returns errors for twenty minutes

1. Uploads fail: the app shows "upload paused" and retries with backoff; the pre-signed URL may expire during the outage, so the app asks the API for a fresh one.
2. Views of photos already in CDN caches keep working. Views that miss the CDN fail; a CDN configured to serve stale content when the origin errors (`stale-if-error`) keeps serving older copies ([[d5-cdn-fallback]]).
3. The metadata database is unaffected, so feeds still load their text and layout; only images are degraded. No data is lost, because availability, not durability, was affected.

### Someone runs a script that deletes the wrong prefix

1. With versioning on, every delete created a delete marker; removing the markers restores the objects. Without versioning, the objects are gone from this bucket.
2. If a replica exists in another account or region with delete-marker replication turned off, it still has the data.
3. The lesson is that durability engineering did not help here: only versioning, object lock, replication to an isolated account and least-privilege credentials protect against your own mistakes.

## In real systems

- **Amazon S3** is the reference design: buckets, keys, versioning, lifecycle, multipart, pre-signed URLs and event notifications, with strong read-after-write consistency since 2020. S3 Express One Zone trades multi-zone durability for single-digit-millisecond latency in one zone.
- **Google Cloud Storage** and **Azure Blob Storage** offer the same model with their own APIs; Azure distinguishes block blobs (uploaded as blocks then committed), append blobs and page blobs (random-access, used for virtual disks).
- **Cloudflare R2**, **Backblaze B2** and others speak the S3 API and compete partly on egress pricing, which matters when many bytes leave the provider.
- **MinIO** and **Ceph** (with its RADOS Gateway) are self-hosted object stores used on premises and in Kubernetes clusters; Ceph's CRUSH algorithm computes placement from a cluster map rather than looking it up.
- **Facebook's f4** warm-blob store used RS(10, 4) within a data centre plus XOR across data centres to cut its effective replication factor to about 2.1, a published example of erasure coding saving petabytes. **HDFS** supports erasure-coding policies such as RS-6-3 since Hadoop 3.
- **Data lakes** keep tables as files (Parquet) in object storage, with table formats such as Apache Iceberg and Delta Lake adding transactions on top using atomic metadata pointers, the pointer pattern again.

## Trade-offs and alternatives

| Choice | Latency | Consistency | Cost | Complexity | Failure behaviour | Choose this when |
|---|---|---|---|---|---|---|
| Bytes in the database (`BYTEA`, `BLOB`) | Low for small values | Transactional with the row | High per GB; bloats backups and replicas | Lowest | Fails with the database | Files are tiny (a few KB) and few, and transactional coupling matters |
| Object storage + metadata table | Tens of ms per object | Strong per object; no multi-object transactions | Lowest per GB, plus requests | Moderate: reconciliation, events | Durable across zones; availability incidents degrade reads | Almost every media, document, backup and data-lake workload |
| Shared file system | A few ms | POSIX semantics | Higher per GB | Low for legacy apps | Regional service | Programs need ordinary file calls on shared data |
| Block volume on one server | Sub-ms | Single writer | Provisioned capacity | Low | Lost with the volume unless snapshotted | Databases and local scratch, not user files |
| Proxy uploads through the API | Adds a hop | Simple | API bandwidth and connections | Low | API saturation under upload spikes | Tiny files, or content you must transform before storing |
| Pre-signed direct upload | Fastest path | Needs verify step | Cheapest | Moderate | Store absorbs spikes | Anything over a few hundred KB from many clients |
| Replication | Fast reads and repairs | — | 2–3× raw storage | Simple | Survives copies − 1 losses | Small or hot objects, metadata |
| Erasure coding | Reads gather k fragments | — | 1.2–1.5× raw storage | Higher | Survives m losses; heavy repair traffic | Large, cooler objects at scale |

## Common mistakes

**Using the user's file name as the key.** Two uploads of `IMG_0001.jpg` overwrite each other, names leak into URLs and logs, and crafted names cause path tricks in tools that map keys to files. Generate keys on the server and store the name as metadata.

**Treating the client's "done" as the truth.** A client can call "complete" without uploading, or upload something other than what it declared. Verify with the store's event and a `HEAD` before marking a file ready.

**No lifecycle rules.** Incomplete multipart uploads, noncurrent versions and temporary exports quietly accumulate cost. Add abort, expiry and transition rules on day one.

**Public buckets.** Many large data leaks were buckets left world-readable. Block public access by default and serve through pre-signed URLs or a CDN with origin access control.

**Listing the bucket to answer product questions.** `LIST` is paginated, slow on huge prefixes and filters only by prefix. Query the metadata table instead.

**Confusing durability with backup.** Eleven nines does not protect against `aws s3 rm --recursive` on the wrong prefix. Enable versioning or object lock and replicate critical data to an isolated account.

**Trusting the ETag as a content hash.** It is not one for multipart or some encrypted objects. Store a SHA-256 or use the service's explicit checksums.

**Long-lived pre-signed URLs.** A seven-day URL in a forwarded email is a seven-day credential. Issue short-lived URLs on demand.

## Interview perspective

Object storage appears whenever a design involves user files: "design Instagram", "design Dropbox", "design YouTube", "users can attach receipts". The interviewer expects you to move bytes out of the API tier and the database without being asked.

> [!INTERVIEW] What a strong answer sounds like
> "Photos go to object storage, not the database. The client asks our API for an upload slot; we create a pending row and return a pre-signed URL that expires in five minutes, for a key we generate. The phone uploads directly, so our servers never carry the 8 Gbit/s of peak upload traffic. The bucket emits an event, a worker verifies, scans and resizes the photo and marks the row ready. Reads go through a CDN with signed URLs for private photos. Storage is about 35 TB a day, so lifecycle rules move originals to a cheaper class after 90 days and abort incomplete uploads after a week."

Questions you should expect, and what a strong answer covers:

- **"Where do you store the files?"** Object storage for bytes, a database table for metadata, with the key as the pointer; why not the database (size, backups, replicas) and why not local disk (multiple servers).
- **"How does upload work?"** Pre-signed URL flow, server-chosen keys, short expiry, verification on the storage event, quarantine before serving.
- **"What about a 10 GB video?"** Multipart: part size, parallel parts, per-part URLs, resume with `ListParts`, checksums, abort rule.
- **"How durable is it?"** Durability versus availability; replication versus erasure coding; zones as failure domains; versioning against human error.
- **"Block, file or object, and why?"** The access-model comparison and an example of each in the same system.

Follow-ups interviewers push on: "What if the client uploads but never calls complete?", "How do you stop someone uploading a 50 GB file to your bucket?", "How do you delete everything for a user?", "What happens if the bucket is down?", "How would you deduplicate identical uploads?" and "How much will this cost per month?".

Mistakes that cost candidates: storing blobs in the relational database at scale; routing uploads through application servers without noticing the bandwidth; making the bucket public for convenience; forgetting the metadata table, so there is no way to list or authorise; and quoting eleven nines as if it covered accidental deletion.

## Practice

### Easy: pick the storage

For each workload, choose block, file or object storage and give one reason: (a) a PostgreSQL data directory; (b) 40 TB of nightly database backups kept for 90 days; (c) a team of video editors on 20 workstations opening the same project folder with a desktop editing tool; (d) user-uploaded PDF receipts in an expense app; (e) the boot disk of a virtual machine.

> [!HINT] Hint
> Ask: does it rewrite bytes in place, do many machines need ordinary file calls, and will it grow without limit or be read over HTTP?

> [!HINT] Solution
> (a) Block: the database updates pages in place and needs low latency and `fsync`. (b) Object: write once, read rarely, grows steadily; lifecycle rules can expire backups after 90 days and move older ones to an archive class. (c) File: many machines share one directory through an application that expects a file system. (d) Object, with a metadata table recording owner, expense ID and status, and pre-signed URLs for upload and viewing. (e) Block: an operating system boots from a block device.

### Medium: resumable video upload from phones

Design upload for a course platform where instructors upload lecture videos of up to 20 GB from phones and laptops over unreliable connections. Cover the part size, how the client gets permission for each part, what state is stored where, how resume works after the app is killed, how you verify the result, and what cleans up abandoned uploads.

> [!HINT] Hint
> Check the 10,000-part limit for 20 GB first. The upload ID and the part plan must survive the app being killed. Think about who can sign URLs.

> [!HINT] Solution
> **Part size**: 20 GiB / 10,000 ≈ 2 MiB minimum, below S3's 5 MiB floor, so the floor does not bind; choose 16 MiB (1,280 parts), small enough that a retry on a weak connection costs seconds. **Start**: the client calls `POST /videos` with size and content type; the API checks the instructor's quota and the size limit, creates a `videos` row (`UPLOADING`, key `uploads/{videoId}`), calls `CreateMultipartUpload` and stores the upload ID and part size on the row. **Per-part permission**: the client requests pre-signed `UploadPart` URLs in batches (for example 50 at a time, 15-minute expiry); the API only signs part numbers within the planned range for that upload ID. **Client state**: the video ID, upload ID and part size are saved on the device; the server's truth is the store's part list. **Resume**: after a restart the client asks the API for the upload's status; the API calls `ListParts` and returns the missing part numbers, and the client uploads only those, 4 to 6 in parallel. **Verify**: each part carries a CRC32C checksum the store checks; the client computes a whole-file SHA-256 while reading parts and sends it with "complete"; the API completes the upload with the part list, and a worker triggered by the object-created event verifies size and hash, then starts transcoding. **Cleanup**: a lifecycle rule aborts incomplete multipart uploads after 7 days; the reconciler marks rows still `UPLOADING` after 7 days as `ABANDONED` and frees the instructor's quota.

### Hard: choose an erasure-coding scheme

A company is building an internal object store for 30 PB of logical data in one region with three availability zones. Disks are 20 TB and fail at about 2% a year; the cluster has 3,000 disks, each able to give 100 MB/s to repair work. Requirements: survive the loss of an entire zone with all data readable; keep raw storage below 2 × logical; keep rebuild of one failed disk under an hour. Compare three-way replication, RS(6, 3) and RS(12, 4) and recommend one. Estimate raw capacity, zone-loss behaviour, repair read volume for one failed disk and its rebuild time.

> [!HINT] Hint
> For zone loss, count how many fragments of one object sit in each zone. For repair, a lost fragment needs k reads; the cluster's repair bandwidth is the number of disks times 100 MB/s.

> [!HINT] Solution
> **Raw capacity.** Three copies: 90 PB (3×), over the 2× budget. RS(6, 3): 30 × 9/6 = 45 PB (1.5×). RS(12, 4): 30 × 16/12 = 40 PB (1.33×).
>
> **Zone loss.** Three copies, one per zone: losing a zone leaves two copies, fine. RS(6, 3) with 3 fragments per zone: a zone loss removes 3, exactly the tolerance, fine, though the data has no remaining redundancy until repaired. RS(12, 4) over three zones puts 5 or 6 fragments in a zone; losing one removes more than 4, so data becomes unreadable. RS(12, 4) fails the requirement (it would need a fourth zone at 4 fragments each).
>
> **Repair for one 20 TB disk.** Replication reads 20 TB. RS(6, 3) reads 6 × 20 = 120 TB. Cluster repair bandwidth: 3,000 × 100 MB/s = 300 GB/s. Rebuild times: replication 20,000 GB / 300 GB/s ≈ 67 s; RS(6, 3) 120,000 / 300 ≈ 400 s, under 7 minutes, well inside the hour (in practice throttled to protect foreground traffic, so tens of minutes).
>
> **Recommendation.** RS(6, 3) with three fragments per zone: within budget at 1.5×, survives a zone loss, and rebuilds a disk in minutes with wide parallelism. Keep small objects (say under 1 MB) three-way replicated, because fragmenting them costs more in requests and metadata than it saves. Add scrubbing, rack-aware placement within each zone, and cross-region replication or backups for region-level disasters and human error, which no code protects against.

## Quick revision {#quick-revision}

- Block: numbered blocks, one machine, sub-ms, in-place writes; for databases and boot disks. File: shared POSIX tree over NFS/SMB, a few ms; for shared directories. Object: flat bucket of keys over HTTP, whole-object writes, tens of ms, unlimited scale, lowest cost per GB.
- An object = key + bytes + system metadata + small user metadata. The namespace is flat; "folders" are prefixes. No rename, paginated `LIST`, per-prefix request rates (S3: ≥3,500 writes and 5,500 reads per second per prefix, scaling automatically).
- Treat blobs as immutable: new key per version, or content-addressed keys; versioning keeps overwritten and deleted objects. S3 is strongly consistent for reads and lists after writes since December 2020; no multi-object transactions; conditional writes since 2024.
- Pointer pattern: database row (owner, status, checksum, key) is the product's truth; object store holds bytes. Order writes so failures leave harmless states, and reconcile pending rows and orphans with a grace period.
- Pre-signed URL: HMAC signature over method, key, expiry (and pinned headers) made with a server credential; a bearer token until expiry (SigV4 maximum seven days). Server picks key, short expiry, quarantine and verify on the storage event, private bucket, CORS, keep URLs out of logs.
- Multipart: initiate → upload parts (any order, parallel, idempotent per part number) → complete (atomic) or abort. S3: parts 5 MiB to 5 GiB, ≤10,000 parts; minimum part size = file size / 10,000. Resume with `ListParts`. Abort incomplete uploads with a lifecycle rule.
- Checksums end to end: per part (CRC32C, SHA-256, `Content-MD5`), whole-file hash in metadata; ETags are opaque, not file hashes for multipart.
- Durability ≠ availability. Eleven nines ≈ lose one of ten million objects every ten thousand years; it does not cover human error.
- Replication: n copies, survives n − 1 losses, overhead n×, cheap repair. RS(k, m): any k of k + m fragments rebuild; overhead (k + m)/k; repair reads k fragments. Shorter repair windows and failure-domain placement matter as much as the code. Scrub for bit rot.

## Key takeaways {#key-takeaways}

- Choose storage by access model: block for in-place random writes, file for shared POSIX directories, object for everything written once and read many times at scale.
- Keep bytes in object storage and facts in a database, link them with server-generated keys, and reconcile the two because no transaction spans both.
- Pre-signed URLs move bulk bytes directly between clients and storage; the server keeps control by choosing keys, signing narrowly, expiring quickly and verifying after upload.
- Multipart uploads make large transfers parallel, resumable and verifiable; size parts from the file size and the 10,000-part limit, and always clean up incomplete uploads.
- Erasure coding gives better durability than replication at half the disk, paid for in repair traffic and read fan-in; placement across zones decides what disasters it survives.
- Durability numbers describe hardware failures; versioning, object lock and isolated copies are what protect data from people and bugs.
