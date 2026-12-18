---
summary: Pastebin lets anyone upload a block of text and share it through a short link, optionally with an expiry time. Designing it teaches the split between small metadata in a database and large content in object storage, how to delete expired data without hurting the live system, and how a CDN turns a viral paste from an origin problem into a cache hit. This lesson designs it end to end with estimates, a data model, diagrams, runnable simulations and a 45-minute interview walkthrough.
difficulty: intermediate
minutes: 105
objectives:
  - Turn Pastebin's requirements into traffic, storage and bandwidth estimates, and show how expiry policy bounds storage growth
  - Design the API and data model with metadata in a database and paste bodies in object storage, and order the two writes safely
  - Design expiration that hides expired pastes immediately and removes them from storage in bounded batches
  - Serve popular pastes through a CDN with the right cache headers, origin shielding, request collapsing and purge on delete
  - Handle privacy (public, unlisted, private), large uploads and abuse without slowing reads
  - Present the design in a 45-minute interview and adapt it when requirements change
---

## Introduction

**Pastebin** is a service for sharing text. You paste something - a stack trace, a configuration file, a code snippet, a log excerpt - press a button, and get a link like `https://paste.example/k3Xq9Lm`. Anyone with the link can read the text. You may set it to expire after an hour, a day or a month, or keep it forever, and you may mark it public (listed and searchable), unlisted (only people with the link can find it) or private (only you, when signed in).

An analogy: a paste is like leaving a sealed envelope at a post office counter for pickup. The counter keeps a small card in a filing drawer for each envelope - its number, who left it, when it can be thrown away - and puts the envelope itself in a large back room. A clerk answering "is envelope 4127 here?" only needs the filing drawer; fetching the envelope is a separate trip. At the end of each day, someone goes through the drawer and throws out envelopes past their date. That is the shape of the design: small **metadata** in a fast database, large **content** in cheap bulk storage, and a **cleanup** process for expiry. The analogy breaks in one place: an envelope can be picked up once, while a paste can be read by a million people, which is where caching comes in.

Pastebin is a common interview question because it looks like the URL shortener ([[d10-url-shortener]]) - short codes, read-heavy traffic - but adds three problems the shortener does not have: the stored value can be megabytes instead of a hundred bytes, data must be deleted on a schedule at large volume, and content must be served (not just redirected to), which makes caching and the CDN central.

## Before you start

- **The URL shortener design** for short-code generation and the read-heavy cache pattern. See [[d10-url-shortener]] and [[d10-url-id-generation]].
- **Object storage**: what it is and how it differs from a database or a file system. See [[d5-object-storage]], [[d5-block-file-object]] and [[d5-object-metadata]].
- **CDNs and cache headers**: edge caching, TTLs and invalidation. See [[d5-cdn]] and [[d5-cdn-ttl-invalidation]].
- **Presigned uploads** for sending large files directly to storage. See [[d5-presigned-upload]].
- **Data lifecycle and retention** at the level of [[d5-data-lifecycle]] and [[d5-retention]].
- **Estimation**: see [[d8-storage]] and [[d8-qps]].

## Requirements

### Functional requirements

1. **Create a paste** with text content (up to 10 MB), an optional title and syntax language, an expiry choice (1 hour, 1 day, 30 days, never) and a visibility (public, unlisted, private).
2. **Read a paste** by its short ID: rendered with syntax highlighting, or raw text.
3. **Delete a paste** (the owner, or anyone holding the deletion token for anonymous pastes).
4. **Optional:** "burn after reading" pastes that disappear after the first view; view counts.

Out of scope unless asked: editing pastes (we treat content as immutable, which simplifies caching enormously), full-text search over public pastes, comments, user profiles.

### Non-functional requirements

- **Fast reads**: popular pastes should load in well under 100 ms worldwide; most reads should not touch the origin at all.
- **Durability**: a paste that has not expired must not be lost.
- **Expiry is exact for readers**: an expired paste must never be shown, even if its bytes have not yet been deleted.
- **Bounded storage cost**: storage must not grow without limit for content nobody can read.
- **Unguessable IDs** for unlisted pastes, because the ID is the only thing protecting them.
- **Abuse resistance**: the service must not become a host for malware, leaked credentials or spam.

## Scale estimates

Assume **10 million new pastes a day** and **100 million reads a day** (10 reads per paste), an average paste size of **8 KB** (the median is far smaller; a few large pastes pull the mean up), and a peak factor of 4. The expiry mix matters more than anything else for storage, so it is an explicit assumption.

```js title="paste-estimate.js"
// Pastebin capacity: traffic, and how expiry policy bounds storage.
const pastesPerDay = 10e6;
const readsPerDay = 100e6;
const avgPasteBytes = 8_000;     // mean; most pastes are far smaller, a few are MBs
const metaBytes = 300;           // metadata row + index entries (approximate)
const peakFactor = 4;

// Share of new pastes per expiry choice, and how long each lives (days).
const ttlMix = [
  { label: '1 hour',  share: 0.30, days: 1 / 24 },
  { label: '1 day',   share: 0.20, days: 1 },
  { label: '30 days', share: 0.20, days: 30 },
  { label: 'never',   share: 0.30, days: Infinity },
];

const perSec = (perDay) => Math.round(perDay / 86_400);
console.log(`writes avg ${perSec(pastesPerDay)}/s peak ${perSec(pastesPerDay) * peakFactor}/s; ` +
  `reads avg ${perSec(readsPerDay)}/s peak ${perSec(readsPerDay) * peakFactor}/s`);
console.log(`new content per day: ${(pastesPerDay * avgPasteBytes / 1e9).toFixed(0)} GB`);

for (const years of [1, 3, 5]) {
  const elapsed = years * 365;
  let live = 0;
  for (const { share, days } of ttlMix) {
    // A class with a finite TTL plateaus at (daily rate x lifetime);
    // the "never" class keeps growing with time.
    live += pastesPerDay * share * Math.min(days, elapsed);
  }
  const blobTB = (live * avgPasteBytes) / 1e12;
  const metaGB = (live * metaBytes) / 1e9;
  console.log(`after ${years} year(s): ${(live / 1e9).toFixed(2)} billion live pastes, ` +
    `blobs ${blobTB.toFixed(1)} TB, metadata ${metaGB.toFixed(0)} GB`);
}
const noExpiry5y = (pastesPerDay * 5 * 365 * avgPasteBytes) / 1e12;
console.log(`if nothing ever expired, 5 years would hold ${noExpiry5y.toFixed(1)} TB`);
```

```output
writes avg 116/s peak 464/s; reads avg 1157/s peak 4628/s
new content per day: 80 GB
after 1 year(s): 1.16 billion live pastes, blobs 9.3 TB, metadata 347 GB
after 3 year(s): 3.35 billion live pastes, blobs 26.8 TB, metadata 1004 GB
after 5 year(s): 5.54 billion live pastes, blobs 44.3 TB, metadata 1661 GB
if nothing ever expired, 5 years would hold 146.0 TB
```

What the numbers decide:

- **About 460 writes and 4,600 reads per second at peak.** Neither is large. The challenge is not request rate but bytes: 80 GB of new content a day.
- **Storage is bounded by expiry policy.** Pastes that expire plateau quickly (a 30-day paste class holds at most 30 days of that class), so after the first month only "never expire" pastes add to storage. With this mix, five years hold about 44 TB of content instead of 146 TB. This is a strong argument for making expiring pastes the default, and for asking about the expiry mix in the interview.
- **Content and metadata have very different shapes.** About 44 TB of blobs versus about 1.7 TB of metadata rows. The blobs want cheap, durable bulk storage; the metadata wants fast indexed lookups. That is the core design decision below.
- **Bandwidth**: 4,600 reads per second × 8 KB ≈ 37 MB/s, about 300 Mbit/s at peak, before any large pastes. A CDN should carry most of it.

## API

```http title="api.http"
POST /v1/pastes
{ "content": "...", "title": "nginx.conf", "language": "nginx",
  "expires_in": "1d", "visibility": "unlisted" }
-> 201 Created
{ "id": "k3Xq9Lm", "url": "https://paste.example/k3Xq9Lm",
  "raw_url": "https://raw.pasteusercontent.example/k3Xq9Lm",
  "delete_token": "dt_...", "expires_at": "2026-12-19T10:00:00Z" }

# Large pastes: ask for an upload URL, send the bytes directly to storage, then finalise.
POST /v1/pastes/uploads      { "size": 7340032, "expires_in": "30d" }
-> 200 { "id": "Pq81zXc", "upload_url": "https://storage.../...signature...",
         "expires_in_seconds": 900 }
POST /v1/pastes/Pq81zXc/finalize
-> 201 Created

GET /v1/pastes/{id}          -> 200 metadata + content (or 404 / 410)
GET raw domain /{id}         -> 200 text/plain content
DELETE /v1/pastes/{id}       -> 204   (owner session or delete_token)
```

Three choices to explain: the **raw content is served from a separate domain** so that a paste containing HTML or script can never run with the main site's cookies (the same reason GitHub serves raw files from a separate domain); **large uploads bypass the API servers** with a presigned upload URL ([[d5-presigned-upload]]); and anonymous pastes get a **delete token** returned once at creation, because there is no account to authorise deletion.

## Data model

```sql title="schema.sql"
-- Unrun fragment: shown for PostgreSQL 16; no database was available here.
CREATE TABLE pastes (
  id            VARCHAR(12)  PRIMARY KEY,          -- random base-62 code
  owner_id      BIGINT,                            -- NULL for anonymous pastes
  delete_token  BYTEA,                             -- hash of the token, never the token
  title         TEXT,
  language      VARCHAR(32),
  visibility    SMALLINT     NOT NULL,             -- 0 public, 1 unlisted, 2 private
  size_bytes    INTEGER      NOT NULL,
  storage_key   TEXT,                              -- object key; NULL if stored inline
  inline_body   TEXT,                              -- small pastes only (see below)
  created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
  expires_at    TIMESTAMPTZ,                       -- NULL = never
  burn_after_read BOOLEAN    NOT NULL DEFAULT false,
  state         SMALLINT     NOT NULL DEFAULT 0    -- 0 pending, 1 live, 2 deleted
);
CREATE INDEX pastes_expiry ON pastes (expires_at) WHERE expires_at IS NOT NULL;
CREATE INDEX pastes_owner  ON pastes (owner_id, created_at DESC);
```

Content lives in an object store under a key derived from the ID (for example `pastes/k3Xq9Lm`). View counts, if offered, live in a separate counter store updated asynchronously, so a popular paste does not turn every read into a write on its metadata row.

## High-level design

```mermaid title="Pastebin: write path, read path and cleanup"
flowchart LR
  U["Browser"] --> CDN["CDN edge"]
  CDN -->|"miss"| SH["Origin shield"]
  SH --> API["Paste service"]
  U -->|"large upload, presigned"| OS[("Object storage")]
  API --> MC[("Metadata cache")]
  API --> DB[("Metadata DB")]
  API --> OS
  API -->|"view and abuse events"| Q["Event queue"]
  Q --> W["Workers: counts, scanning"]
  SW["Expiry sweeper"] --> DB
  SW --> OS
  SW -->|"purge"| CDN
```

What to notice: reads enter through the CDN and usually stop there; only misses travel through the shield to the paste service. The service touches two stores - a database for metadata and an object store for bodies - and never stores large content in the database. Background work (view counting, abuse scanning, expiry cleanup) happens off the request path, and the sweeper purges the CDN as well as both stores.

**Create (small paste):** validate size and fields → generate an ID → write the body to object storage → insert the metadata row as live → return the URL. **Create (large paste):** reserve an ID with a `pending` metadata row → return a presigned upload URL → client uploads directly → finalise checks the object exists and has the declared size → mark live. **Read:** CDN → (miss) shield → service reads metadata (cache, then database) → checks state, visibility and expiry → fetches the body from object storage → responds with cache headers suited to the paste's visibility and remaining lifetime.

## Metadata database and object storage {#d10-paste-object-storage}

The central design decision in Pastebin is to **split metadata from content**: small, structured, frequently queried fields (ID, owner, visibility, expiry, size, storage location) go in a database; the paste body goes in an **object store** - a storage service such as Amazon S3, Google Cloud Storage or Azure Blob Storage that stores opaque byte blobs under keys, with very high durability and low cost per gigabyte, but no queries beyond "get, put, delete or list by key prefix". This section explains why the split pays off, how to write to two stores without a shared transaction, and when keeping small bodies inline is worth it.

### Why not just put the text in the database?

A first design often stores the content in a `TEXT` column. That works at small scale, and it is worth saying so. It breaks down as the numbers grow:

- **Size and cost.** Five years of content is about 44 TB in our estimate. Database storage is provisioned on fast disks, replicated per replica, and included in every backup; object storage is cheaper per gigabyte, and the provider handles durability (S3 is designed for eleven nines of durability).
- **Memory pressure.** Databases keep hot pages in memory. Large text values push useful index pages out of the buffer cache, making every metadata query slower.
- **Operations.** Backups, restores, replica rebuilds and migrations all take time proportional to data size. A 2 TB metadata database rebuilds in hours; a 46 TB one in days.
- **Serving.** Object stores can serve bytes directly to a CDN or to a client with a presigned URL, without passing through application servers.

The trade-off is that a read now touches two systems, and a write must update two systems that do not share a transaction.

| | Content in the database | Metadata in DB, content in object storage | Small inline, large in object storage |
|---|---|---|---|
| Read latency | One query | Two round trips (metadata, then body), hidden by caching | One query for most pastes |
| Consistency | One transaction | Two writes; needs careful ordering and cleanup | Two writes only for large pastes |
| Cost at 44 TB | High (fast disks × replicas × backups) | Low | Low |
| Complexity | Lowest | Moderate | Highest (two code paths) |
| Failure behaviour | Database down: everything down | Object store down: content unavailable, metadata fine | Mixed |
| Choose this when | Small scale, short retention | Default at scale | Most pastes are tiny and read latency matters |

The inline option is a judgement call. If most pastes are under a few kilobytes, storing those directly in the metadata row saves an object-store round trip on most reads and avoids millions of tiny objects (object stores often charge per request, so many tiny objects cost more than their size suggests). A threshold of a few kilobytes keeps rows small. The price is two code paths to maintain and test.

### Writing to two stores without a transaction

The database and the object store cannot commit together. If the service crashes between the two writes, one store has data the other does not know about. The **order** of the writes decides which kind of inconsistency you get, and one kind is much worse than the other.

```js title="create-order.js"
// Two stores, no shared transaction: which write goes first?
function makeSystem() {
  return { blobs: new Map(), meta: new Map() };   // object store, metadata DB
}

function createPaste(sys, id, text, order, failSecondWrite, now) {
  const writeBlob = () => sys.blobs.set(`pastes/${id}`, { text, createdAt: now });
  const writeMeta = () => sys.meta.set(id, { key: `pastes/${id}`, size: text.length });
  const [first, second] = order === 'meta-first' ? [writeMeta, writeBlob] : [writeBlob, writeMeta];
  first();
  if (failSecondWrite) return 'create failed (client sees 500)';
  second();
  return '201 created';
}

function readPaste(sys, id) {
  const m = sys.meta.get(id);
  if (!m) return '404 not found';
  const blob = sys.blobs.get(m.key);
  return blob ? `200 "${blob.text}"` : '500 metadata points at a missing object';
}

// Cleanup: delete objects with no metadata row, once they are older than a grace
// period (so an upload whose metadata insert is still in progress is not removed).
function reconcile(sys, now, graceMs) {
  let removed = 0;
  for (const [key, blob] of sys.blobs) {
    const id = key.slice('pastes/'.length);
    if (!sys.meta.has(id) && now - blob.createdAt > graceMs) {
      sys.blobs.delete(key);
      removed++;
    }
  }
  return removed;
}

for (const order of ['meta-first', 'blob-first']) {
  const sys = makeSystem();
  console.log(`--- ${order} ---`);
  console.log('create p1:', createPaste(sys, 'p1', 'hello', order, false, 0));
  console.log('create p2:', createPaste(sys, 'p2', 'oops', order, true, 0));
  console.log('read p1:  ', readPaste(sys, 'p1'));
  console.log('read p2:  ', readPaste(sys, 'p2'));
  console.log(`stores: ${sys.blobs.size} objects, ${sys.meta.size} metadata rows`);
  if (order === 'blob-first') {
    console.log('reconcile at t=10 min removed', reconcile(sys, 600_000, 3_600_000));
    console.log('reconcile at t=2 h removed', reconcile(sys, 7_200_000, 3_600_000));
    console.log(`stores: ${sys.blobs.size} objects, ${sys.meta.size} metadata rows`);
  }
}
```

```output
--- meta-first ---
create p1: 201 created
create p2: create failed (client sees 500)
read p1:   200 "hello"
read p2:   500 metadata points at a missing object
stores: 1 objects, 2 metadata rows
--- blob-first ---
create p1: 201 created
create p2: create failed (client sees 500)
read p1:   200 "hello"
read p2:   404 not found
stores: 2 objects, 1 metadata rows
reconcile at t=10 min removed 0
reconcile at t=2 h removed 1
stores: 1 objects, 1 metadata rows
```

With **metadata first**, a failure between the writes leaves a metadata row pointing at nothing. Worse, a reader who got the ID (perhaps the client received it before the error, or a retry reused it) gets a server error, and the row looks live to every system that reads metadata. With **blob first**, a failure leaves an **orphan object**: bytes nobody points to. Readers see a clean 404, because no metadata exists. The orphan costs a little storage until a **reconciler** removes it. Note the grace period: at ten minutes the reconciler leaves the orphan alone, because an upload whose metadata insert is merely slow would look identical; at two hours it is safely removed.

So the rule is: **write the blob first, the metadata last, and make metadata the commit point**. The paste exists exactly when its metadata row says it is live. Deletion runs in the opposite order: mark the metadata deleted first (readers immediately get 404 or 410), then delete the object.

Because S3 has provided strong read-after-write consistency for new objects since December 2020, a reader who sees the metadata row will also find the object. On a store without that guarantee, the read path would need a short retry for a missing object that metadata says exists.

### The presigned upload path

For a 10 MB paste, sending the bytes through the API servers wastes their bandwidth and memory. Instead the API issues a **presigned URL**: a time-limited URL, signed with the service's credentials, that allows exactly one operation (a PUT or POST of one key) directly against the object store. The flow follows the same ordering rule: the metadata row starts as `pending` (invisible to readers), the client uploads, and the finalise call verifies the object (size, and ideally a checksum the client declared) before flipping the row to `live`. Pending rows whose upload never arrives are cleaned up by the same reconciler. To enforce the size limit in the store itself rather than trusting the client, use an upload policy with a content-length condition (S3's presigned POST supports a `content-length-range` condition).

### Key design and the object store's limits

Object keys can simply be `pastes/{id}`. Older advice recommended random prefixes to spread load across an object store's internal partitions; since 2018, S3 scales automatically and supports at least 3,500 writes and 5,500 reads per second per key prefix, far above our peak, so no special key design is needed. Keeping the expiry class in object **tags** or the key prefix (`pastes/30d/{id}`) does help, because storage lifecycle rules can target a prefix or a tag.

```quiz
Q: The paste service writes metadata first and then uploads the body to object storage. Occasionally the upload fails after the metadata insert succeeds. What do readers of those pastes see, and what is the better design?
- [ ] They see a 404; the design is fine
- [x] Metadata says the paste exists but the body is missing, so readers get an error; write the body first and insert metadata as the commit point, and clean up orphaned bodies with a reconciler
- [ ] They see an empty paste; add a retry loop around the read
- [ ] Nothing, because object storage and the database commit atomically
> Metadata is what every reader consults to decide whether a paste exists, so a row without its body produces errors for a paste that appears to exist. Reversing the order converts the failure into an orphan blob, which no reader can reach and a background job can remove after a grace period. The two stores share no transaction, so atomic commit across them is not available; retries on read only hide the inconsistency.
```

## Expiration and cleanup {#d10-paste-expiration}

**Expiration** means a paste stops being readable at its expiry time and its storage is eventually reclaimed. These are two separate requirements with different strictness, and treating them separately is the key to a good design. **Visibility** must be exact: nobody may read a paste after its expiry time. **Deletion** can lag: bytes that nobody can read may sit on disk for a while, costing a little storage, as long as the backlog stays bounded.

### Exact visibility: check on read

Every read compares `expires_at` with the current time and returns `410 Gone` (or 404) once it has passed. This check does not depend on any cleanup job having run, so even if the sweeper is hours behind, readers never see expired content. The CDN must also respect expiry: the origin sets the cache lifetime to no more than the paste's remaining lifetime (`max-age = min(normal TTL, seconds until expiry)`), so an edge copy expires no later than the paste does.

### Eventual deletion: the sweeper

A background **sweeper** finds expired pastes through the `expires_at` index and deletes them in batches: mark the metadata row deleted, delete the object, purge the CDN path if the paste might be cached. Batches are bounded (for example, a few thousand rows per run, with a pause between runs) so cleanup never competes seriously with live traffic.

The danger is a sweeper that cannot keep up. Expiry arrives in waves (everyone's one-hour pastes from the busy hour expire together), and if each run deletes less than arrives, the backlog grows without limit. The simulation runs two sweepers against the same workload: 1,000 new pastes an hour, half living one hour and half living three.

```js title="expiry-sweeper.js"
// Expired pastes must disappear for readers immediately (check on read) and
// from storage eventually (a sweeper deleting in batches from an expires_at index).
const HOUR = 3_600_000;

function simulate(batchLimit) {
  const pastes = new Map();          // id -> expiresAt
  let nextId = 0, deleted = 0;
  console.log(`--- sweeper deletes at most ${batchLimit} per run ---`);
  for (let hour = 1; hour <= 6; hour++) {
    const now = hour * HOUR;
    // 1,000 new pastes per hour: half live 1 hour, half live 3 hours.
    for (let i = 0; i < 1000; i++) {
      pastes.set(`p${nextId++}`, now + (i % 2 === 0 ? 1 : 3) * HOUR);
    }
    // Sweeper: oldest-expired first, bounded batch (keeps DB load predictable).
    const due = [...pastes].filter(([, exp]) => exp <= now).sort((a, b) => a[1] - b[1]);
    for (const [id] of due.slice(0, batchLimit)) { pastes.delete(id); deleted++; }
    const backlog = [...pastes.values()].filter((exp) => exp <= now).length;
    const live = pastes.size - backlog;
    console.log(`hour ${hour}: live ${live}, expired-but-stored ${backlog}, deleted so far ${deleted}`);
  }
  return pastes;
}

function read(pastes, id, now) {     // the read path never trusts the sweeper
  const exp = pastes.get(id);
  if (exp === undefined) return '404 Not Found';
  return now >= exp ? '410 Gone' : '200 OK';
}

const slow = simulate(400);
const [staleId] = [...slow].find(([, exp]) => exp <= 6 * HOUR);
console.log(`read ${staleId} at hour 6: ${read(slow, staleId, 6 * HOUR)} (still stored, never served)`);
simulate(1500);
```

```output
--- sweeper deletes at most 400 per run ---
hour 1: live 1000, expired-but-stored 0, deleted so far 0
hour 2: live 1500, expired-but-stored 100, deleted so far 400
hour 3: live 2000, expired-but-stored 200, deleted so far 800
hour 4: live 2000, expired-but-stored 800, deleted so far 1200
hour 5: live 2000, expired-but-stored 1400, deleted so far 1600
hour 6: live 2000, expired-but-stored 2000, deleted so far 2000
read p1001 at hour 6: 410 Gone (still stored, never served)
--- sweeper deletes at most 1500 per run ---
hour 1: live 1000, expired-but-stored 0, deleted so far 0
hour 2: live 1500, expired-but-stored 0, deleted so far 500
hour 3: live 2000, expired-but-stored 0, deleted so far 1000
hour 4: live 2000, expired-but-stored 0, deleted so far 2000
hour 5: live 2000, expired-but-stored 0, deleted so far 3000
hour 6: live 2000, expired-but-stored 0, deleted so far 4000
```

With a limit of 400 deletions per run, the backlog of expired-but-stored pastes grows every hour (100, 200, 800, 1,400, 2,000) because about 1,000 pastes expire per hour once the workload is steady. The storage cost grows with it, yet readers are unaffected: the read of a stale paste returns `410 Gone` because the read path checks expiry itself. With a limit of 1,500, the backlog stays at zero. The lesson for production: **monitor the expired-but-not-deleted backlog** and alert when it grows, and size the sweeper for the expiry rate at peak, not the average.

### Ways to delete in bulk

| Method | How it works | Strengths | Weaknesses | Choose this when |
|---|---|---|---|---|
| Sweeper over an `expires_at` index | Periodic batched deletes | Precise; works with any store; can purge CDN and objects together | Row-by-row deletes create database churn (in PostgreSQL, dead tuples for vacuum to clean) | Default for metadata |
| Time-partitioned tables | Partition metadata by expiry day; drop whole partitions | Dropping a partition is nearly free; no vacuum churn | Only for fixed expiry classes; "never" pastes need their own partition; queries must handle partitions | Very large volumes with a few fixed expiry options |
| Database TTL features | The store deletes expired items itself (DynamoDB TTL, Cassandra TTL, Redis expiry) | No job to run | Deletion timing is loose (DynamoDB documents deletion typically within a few days); Cassandra TTLs create tombstones that cost read performance until compaction | When the store offers it and visibility is checked on read anyway |
| Object-store lifecycle rules | The store expires objects by age, filtered by prefix or tag | No per-object delete calls; scales without effort | Granularity is whole days of object age, and removal is asynchronous; useless for one-hour pastes | Bulk content of day-or-longer expiry classes |

The combination that works well: check expiry on read; delete metadata with a batched sweeper (or partition drops); delete one-hour and one-day bodies with the sweeper; and let lifecycle rules on the `30d/` prefix catch long-lived bodies, with the sweeper as backup. On S3, objects past their lifecycle expiration are no longer billed for storage even before they are physically removed.

### "Burn after reading"

A paste that must disappear after its first view needs the read to be **atomic**: two people opening the link at the same moment must not both see it. A plain "read, then delete" lets both reads through. Instead, the read path performs a conditional update that only one caller can win, for example `UPDATE pastes SET state = 2 WHERE id = $1 AND state = 1 RETURNING storage_key`; the caller that gets a row back serves the content, the other gets 404. Burn-after-reading pastes must also be marked uncacheable (`Cache-Control: no-store`), or the CDN would serve the "single" view to the next reader as well. Note that link-preview bots in chat apps may consume the one view before the human does; some services show an interstitial "click to reveal" page for this reason.

```quiz
Q: The expiry sweeper fell six hours behind during a database maintenance window. What do readers who open expired pastes during this time see?
- [ ] The paste content, until the sweeper catches up
- [x] 410 Gone (or 404), because the read path checks expires_at itself; only storage cost is affected by the backlog
- [ ] A 500 error, because the sweeper holds locks on the rows
- [ ] It depends on whether the object store's lifecycle rule has run
> Visibility and deletion are deliberately separated: the read path compares expires_at with the current time on every request, so the sweeper's progress affects storage, not correctness. That is why a sweeper can be batched, rate-limited and occasionally late. A design that relied on deletion to hide expired content would leak it exactly when cleanup falls behind.
```

## Hot content and the CDN {#d10-paste-hot-content}

**Hot content** is a small number of pastes that receive a large share of reads: a paste linked from a popular forum thread or a news story can get millions of views in an hour. The tool for this is the **CDN** (content delivery network): a set of caching servers in many locations that serve cached responses close to users and pass only misses back to your servers, the **origin**. Paste content is immutable, which makes it an almost ideal CDN workload. The hard parts are the exceptions: privacy, deletion and expiry.

### Cache headers by visibility

The origin tells caches what they may do through the `Cache-Control` header:

| Paste | Header (example) | Why |
|---|---|---|
| Public, never expires | `Cache-Control: public, max-age=300, s-maxage=86400` | Browsers re-check after 5 minutes; the CDN (`s-maxage` applies to shared caches) keeps it a day. Immutable content, so long edge TTLs are safe |
| Public or unlisted, expires in 40 minutes | `Cache-Control: public, max-age=300, s-maxage=2400` | The edge TTL is capped at the remaining lifetime so no copy outlives the paste |
| Private | `Cache-Control: private, no-store` | Must not be stored in shared caches; authorisation happens at the origin on every request |
| Burn after reading | `Cache-Control: no-store` | A cached copy would be a second "first" view |

**Unlisted** pastes deserve a careful sentence in the interview: they are protected only by the unguessability of their ID. Caching them at the CDN is reasonable, because the cache key includes the ID, so only someone with the link can get the cached copy. But unlisted is not secret: the link can be forwarded, logged in browser history and server logs, or fetched by link-preview bots. Pastes that need real protection should be private, with authorisation at the origin (or signed URLs at the edge).

### Absorbing a viral paste

Even with caching, a viral paste can hurt the origin in three ways: every edge location misses once per TTL; many requests arriving at one edge during a miss can each go to the origin; and every edge location's misses add up. Two CDN features address these. **Request collapsing** makes an edge send one request upstream for a key while others for the same key wait for that response. An **origin shield** is a designated mid-tier cache: all edges fetch from the shield, and only the shield fetches from the origin, so the origin sees one request per TTL instead of one per edge.

The simulation sends 120,000 requests over two minutes for one paste through 20 edges, deletes the paste at 90 seconds, and counts origin requests and how many readers still got the deleted paste.

```js title="cdn-hot-paste.js"
// A paste goes viral: 120,000 requests in 120 s, spread over 20 CDN edge locations.
// Count requests that reach the origin, and readers who still get the paste after
// its owner deletes it.
const EDGES = 20, REQUESTS = 120_000, DURATION_MS = 120_000;
const TTL_MS = 60_000, FETCH_MS = 200;     // cache lifetime, time for one fetch
const DELETED_AT = 90_000;

function run({ shield, collapse, purge }) {
  let originHits = 0, staleServed = 0;
  // The origin answers with the paste, or (after deletion) a cacheable 410.
  const origin = (t) => { originHits++; return t >= DELETED_AT ? 'gone' : 'paste'; };
  const newLayer = () => ({ body: null, readyAt: -1, until: -1 });
  const edges = Array.from({ length: EDGES }, newLayer);
  const mid = newLayer();                  // the origin shield (a regional cache)

  // Read through one cache layer. A miss either starts a fetch, or, if a fetch
  // is already in flight, waits for it (collapse) or sends its own (no collapse).
  function get(layer, t, upstream) {
    if (t < layer.until && t >= layer.readyAt) return layer.body;           // hit
    if (t < layer.readyAt) return collapse ? layer.body : upstream(t);      // in flight
    layer.body = upstream(t);
    layer.readyAt = t + FETCH_MS;
    layer.until = layer.readyAt + TTL_MS;
    return layer.body;
  }
  const viaShield = (t) => get(mid, t, origin);

  let purged = false;
  for (let i = 0; i < REQUESTS; i++) {
    const t = Math.floor((i * DURATION_MS) / REQUESTS);
    if (purge && !purged && t >= DELETED_AT) {          // delete triggers a purge
      [...edges, mid].forEach((layer) => { layer.until = -1; layer.readyAt = -1; });
      purged = true;
    }
    const body = get(edges[i % EDGES], t, shield ? viaShield : origin);
    if (t >= DELETED_AT && body === 'paste') staleServed++;
  }
  return { originHits, staleServed };
}

for (const [name, opts] of [
  ['edges, no collapsing',       { shield: false, collapse: false, purge: false }],
  ['edges, collapsing',          { shield: false, collapse: true,  purge: false }],
  ['edges + shield, collapsing', { shield: true,  collapse: true,  purge: false }],
  ['... plus purge on delete',   { shield: true,  collapse: true,  purge: true }],
]) {
  const { originHits, staleServed } = run(opts);
  console.log(`${name.padEnd(27)} origin requests ${String(originHits).padStart(4)}, ` +
    `paste served after delete ${staleServed}`);
}
```

```output
edges, no collapsing        origin requests  400, paste served after delete 30000
edges, collapsing           origin requests   40, paste served after delete 30000
edges + shield, collapsing  origin requests    2, paste served after delete 30000
... plus purge on delete    origin requests    3, paste served after delete 0
```

Read the rows in order. Without collapsing, every request that arrives at an edge while its fetch is in flight also goes to the origin: 400 origin requests. Collapsing makes it one fetch per edge per TTL: 20 edges × 2 TTL periods = 40. Adding a shield cuts it to one per TTL period: 2. A viral paste now costs the origin almost nothing.

The fourth column is the catch. After the owner deletes the paste at 90 seconds, edges keep serving their cached copy until it expires: 30,000 more readers see content that no longer exists. For a deleted paste that might contain an accidentally leaked password, that is unacceptable. **Purging** on delete (an API call to the CDN that invalidates the path at every edge, usually taking effect within seconds) brings it to zero, at the cost of one more origin request to learn that the paste is gone, which the edge then caches as a `410` for a short time. In practice, delete and takedown flows call the CDN's purge API, and the expiry sweeper purges pastes that might be cached; edge TTLs are kept modest so that even a failed purge has a bounded exposure.

### Other layers for hot content

- **Metadata cache.** On CDN misses, the paste service reads metadata on every request; a cache of metadata keyed by ID (Redis or in-process) keeps those reads off the database. Remember to invalidate it on delete.
- **Serve stale on origin errors.** `stale-if-error` (RFC 5861) lets a CDN keep serving a cached public paste if the origin is failing, which turns an origin outage into degraded freshness instead of errors. Never use it for private content, and be aware it conflicts with fast deletion.
- **Signed URLs for large bodies.** For big pastes, the service can answer with a redirect to a short-lived signed object-store or CDN URL, so the bytes never pass through application servers.

```mermaid title="Request path for a popular paste"
sequenceDiagram
  participant B as Browser
  participant E as CDN edge
  participant S as Origin shield
  participant O as Paste service
  participant ST as Object store
  B->>E: GET /k3Xq9Lm
  E->>S: miss (one collapsed request)
  S->>O: miss (one per TTL)
  O->>ST: get pastes/k3Xq9Lm
  ST-->>O: body
  O-->>S: 200, s-maxage capped by expiry
  S-->>E: 200 (cached)
  E-->>B: 200 (cached for later readers)
```

What to notice: of the many browsers asking for this paste, only one request per TTL travels the whole chain; every other reader stops at an edge or at the shield. The `s-maxage` set by the origin is what ties caching to expiry.

```quiz
Q: A paste is unlisted and expires in 10 minutes. Which response header policy is correct for the CDN?
- [ ] `Cache-Control: no-store`, because unlisted pastes are private
- [ ] `Cache-Control: public, s-maxage=86400`, because paste content is immutable
- [x] `Cache-Control: public, s-maxage=600` (or less), so edges may cache it but no copy outlives the paste
- [ ] No header; the CDN will work it out
> Unlisted pastes are reachable by anyone with the link, and the cache key contains the ID, so shared caching does not widen access; refusing to cache them gives up the main scaling tool. A 24-hour edge TTL would keep serving the paste for almost a day after it expired, violating the exact-expiry requirement. Without a header, CDNs apply their own defaults, which may cache too long or not at all.
```

## Scaling and bottlenecks

| Stage | Design | Bottleneck it removes | What breaks next |
|---|---|---|---|
| 1 | One service, one database with content in a `TEXT` column | - | Database size, buffer cache pressure, backup time |
| 2 | Content to object storage; metadata stays | Database size | Read bandwidth through the service |
| 3 | CDN with shield, cache headers by visibility, metadata cache | Origin read load and latency | Large uploads through the API; expiry volume |
| 4 | Presigned uploads; batched sweeper or partitioned metadata; lifecycle rules | API bandwidth; cleanup churn | Global write latency, abuse volume |
| 5 | Multi-region: object replication, regional read paths, abuse pipeline | Users far from one region | Cross-region consistency for deletes and new pastes |

The write path scales easily (hundreds per second). The read path is dominated by the CDN hit ratio: at 4,600 reads per second and a 90% hit ratio, the origin sees about 460 per second, which a few service instances handle. If the CDN is misconfigured (for example, a header that disables caching), the origin's load jumps tenfold at once, so watch the CDN hit ratio as a top-level metric.

## Failure handling

**Object store unavailable or slow.** Cached public pastes keep being served by the CDN (longer with `stale-if-error`). Uncached reads fail; return 503 quickly with a timeout rather than tying up service threads. Creates fail because the body cannot be written; the API returns an error and the client retries with the same idempotency key.

**Metadata database primary fails.** Reads continue from replicas and caches. Creates and deletes fail until failover. A delete that fails must be reported to the user, not silently queued, because users delete pastes urgently (a leaked secret).

**Service crashes between the two writes.** With blob-first ordering, the result is an orphan object, removed by the reconciler after the grace period.

**Sweeper stops or falls behind.** No correctness impact (reads check expiry); storage grows. The backlog metric alerts the team.

**CDN purge fails.** Deleted content stays visible at edges until the edge TTL expires. Retry purges, keep edge TTLs modest, and for urgent takedowns (legal requests, leaked credentials) verify the purge by fetching from several locations.

**Abuse flood.** A script creates millions of pastes containing spam links. Rate limits per IP and account cap the rate; new pastes from low-reputation sources can be held as unlisted-only or scanned before becoming public.

## Security and abuse

- **IDs**: random, 8 or more base-62 characters for unlisted pastes (62^8 ≈ 2.2×10^14), generated with a secure random source, as in [[d10-url-id-generation]]. Sequential IDs would let anyone crawl every paste.
- **Rendering**: serve raw content as `text/plain; charset=utf-8` with `X-Content-Type-Options: nosniff` from a separate domain, and escape content when rendering the highlighted view, so a paste cannot execute script in the main site's origin.
- **Secrets**: pastes frequently contain leaked credentials. Scanning public pastes for well-known key formats and notifying (or letting providers revoke) is a common practice.
- **Malware and phishing**: scan links inside public pastes; support takedown requests with a fast path that deletes, purges and logs.
- **Rate limits** on creation per IP, per account and per API key; tighter for anonymous users ([[d6-rate-limiting]]).
- **Delete tokens** are stored hashed, like passwords, so a database leak does not let attackers delete pastes.

## Trade-offs

| Decision | Option A | Option B | Choose A when | Choose B when |
|---|---|---|---|---|
| Content storage | Object storage | Database column | Terabytes of content; long retention | Small scale; short retention; one store to operate |
| Small pastes | Inline in metadata row | Always object storage | Most pastes are tiny; read latency matters | Simplicity; one code path |
| Large uploads | Presigned direct upload | Through the API | Large bodies; bandwidth cost | Small limit (say 512 KB); simpler client |
| Cleanup | Batched sweeper | Partition drop or store TTL | Precise, purges CDN and objects together | Huge volume with fixed expiry classes |
| Edge caching of unlisted | Cache with TTL ≤ remaining life | Do not cache | Default; ID is the access control | Content sensitivity demands origin checks on every read |
| View counts | Async, approximate | Synchronous increment | Any scale | Tiny scale or a strict product need |

## A 45-minute interview walkthrough

**Minutes 0-5: requirements.** Ask about size limit, expiry options, visibility levels, whether pastes are editable, whether there are accounts, and read/write volumes. Confirm: immutable content, expiry exact for readers, unlisted means "unguessable link".

**Minutes 5-10: estimates.** Writes and reads per second, 80 GB/day of content, and the key insight: expiry policy bounds storage (show the plateau). Separate content size from metadata size.

**Minutes 10-15: API and data model.** Create, presigned upload and finalise, read, raw read on a separate domain, delete with token. Metadata table with `storage_key`, `expires_at` index, `state`.

**Minutes 15-25: high-level design.** CDN and shield, paste service, metadata database and cache, object storage, event queue and workers, sweeper. Walk create, read and delete.

**Minutes 25-40: deep dives.** Pick two: the metadata/content split with write ordering (blob first, metadata as commit point, reconciler), expiration (check on read, bounded sweeper, lifecycle rules, burn-after-reading atomicity), or CDN behaviour (headers by visibility, TTL capped by expiry, shield and collapsing, purge on delete).

**Minutes 40-45: wrap-up.** Failures (object store down, sweeper behind, purge failed), abuse controls, and the next scaling step.

A strong senior answer brings up the two-store consistency problem and the cache-versus-deletion tension without being asked, and quantifies the CDN's effect on origin load.

## Common mistakes

- **Storing all content in the database** at large scale, then fighting backup times and buffer-cache pressure.
- **Writing metadata before content**, creating pastes that exist but cannot be read.
- **Relying on cleanup for visibility**, so expired pastes leak when the sweeper falls behind.
- **Unbounded deletes**: one huge `DELETE ... WHERE expires_at < now()` that locks, bloats or saturates the database.
- **Caching beyond expiry** with a long fixed `s-maxage`, or caching private pastes at shared caches.
- **Forgetting purge on delete**, so deleted pastes stay visible at edges.
- **Sequential or short IDs**, which let anyone enumerate unlisted pastes.
- **Serving raw pastes from the main domain**, inviting script injection.
- **Counting views synchronously** on the metadata row.

## Interview perspective

**"Where do you store a 5 MB paste versus a 2 KB paste?"** Body in object storage, metadata in the database; optionally inline tiny bodies in the metadata row. Explain cost, memory and operations, and the two-store consistency cost.

**"How do you make sure the database and object store agree?"** Blob first, metadata as commit point, pending state for uploads, reconciler with a grace period; deletion in the reverse order.

**"How do you expire pastes?"** Check on read for exact visibility; bounded batched deletion; partition drops or lifecycle rules for bulk; monitor the backlog; cap CDN TTLs at remaining lifetime.

**"A paste is on the front page of a news site. What happens?"** CDN absorbs it; shield and collapsing make origin load one request per TTL; metadata cache; quantify.

**"A user pasted their production password by accident and deletes it. Is it gone?"** Metadata marked deleted immediately; object deleted; CDN purged; but copies may persist in browser caches, link-preview services and anyone who already read it. Explain the limits honestly.

**Follow-ups:** editable pastes (versioned content keys, cache invalidation on edit), full-text search of public pastes ([[d5-search]]), multi-region (object replication is asynchronous; deletes must propagate everywhere), syntax highlighting server-side versus client-side (client-side keeps the server simple and the cached response raw).

> [!INTERVIEW] The sentence that shows depth
> "Expiry has two parts with different guarantees: readers must never see an expired paste, so the read path checks `expires_at` and the CDN TTL is capped at the remaining lifetime; storage reclamation can lag, so a batched sweeper deletes metadata, objects and edge copies, and we alert on the backlog."

## Practice

### Easy: storage with a new expiry mix

Product changes the default expiry from "never" to "30 days", so the mix becomes 30% 1 hour, 20% 1 day, 45% 30 days and 5% never. Using the same volume (10 million pastes a day, 8 KB average), estimate stored content after five years.

> [!HINT] Approach and solution
> Expiring classes plateau at daily volume × share × lifetime: 1 hour: 10M × 0.3 × 1/24 ≈ 0.125M pastes; 1 day: 2M; 30 days: 10M × 0.45 × 30 = 135M. Never: 10M × 0.05 × 1,825 days ≈ 912.5M. Total ≈ 1.05 billion pastes × 8 KB ≈ 8.4 TB, against about 44 TB with the original mix. Change `ttlMix` in `paste-estimate.js` to check. The never-expiring class still dominates after a few years, because it is the only one that keeps growing.

### Medium: design the delete flow

Write the step-by-step delete flow for an anonymous paste with a delete token, including CDN purge and failure handling. Say what a reader sees at each step and what happens if the service crashes after each step.

> [!HINT] Approach and solution
> (1) Verify the token by hashing it and comparing with the stored hash. (2) Update metadata `state = deleted` (the commit point): from now on origin reads return 404/410. (3) Invalidate the metadata cache entry. (4) Call the CDN purge API for the paste's URLs (rendered and raw): edge readers stop seeing it within seconds. (5) Delete the object. (6) Return 204. Crash after 2: readers at the origin see it deleted, but caches and edges may serve it until their TTLs expire, and the object is an orphan; a background job finds rows marked deleted whose cleanup is unfinished (record a cleanup status column) and finishes steps 3-5. Crash after 4: only the object remains, an orphan removed by the reconciler. The user should get 204 only after step 2 succeeded; if steps 3-5 are deferred to a job, say so in the response ("deleted; cached copies clear within a minute").

### Hard: burn-after-reading at scale, across regions

Pastes can be marked "burn after reading". The service runs in two regions, each with a metadata replica, and users in both regions may open the same link at the same instant. Design the read path so exactly one person ever sees the content, and explain what it costs in latency and availability.

> [!HINT] Approach and solution
> The guarantee needs one place that decides who wins: a conditional update on a single authoritative copy of the paste's metadata (the primary in its home region, or a strongly consistent store with a compare-and-set). Reads of burn-after-reading pastes therefore bypass replicas, caches and the CDN (`no-store`) and go to the home region; the winner's request performs `UPDATE ... SET state = deleted WHERE id = ? AND state = live RETURNING storage_key`, then streams the object and deletes it. The loser gets 404. Costs: cross-region latency for users far from the home region; unavailability of these pastes if the home region or its primary is down (you choose consistency over availability for this feature, which is the right call given its promise). Edge cases: link-preview bots consuming the one view (use a "click to reveal" interstitial that requires a POST); the winner's connection dropping mid-stream (the content is still gone; document this). Encoding the home region in the ID avoids a lookup to find where to send the request.

## Quick revision {#quick-revision}

- Requirements: create (10 MB max, expiry, visibility), read (rendered and raw), delete (owner or token); immutable content; exact expiry for readers; unguessable unlisted IDs.
- Estimates (stated assumptions): 10M writes/day ≈ 116/s (464 peak); 100M reads/day ≈ 1,157/s (4,628 peak); 80 GB/day new content; expiring classes plateau, "never" grows; five years ≈ 44 TB content vs 146 TB with no expiry; metadata ≈ 1.7 TB.
- Split: metadata in a database, bodies in object storage; optionally inline tiny bodies. Object storage is cheap, durable, serves bytes directly; costs a second round trip and a two-store consistency problem.
- Write blob first, metadata last as the commit point; delete in reverse order; pending state for presigned uploads; reconciler with a grace period removes orphans.
- Expiry: check on every read (410); delete eventually in bounded batches; monitor the backlog; partition drops, store TTLs and lifecycle rules (day granularity, asynchronous) for bulk.
- Burn after reading: conditional update so exactly one reader wins; `no-store`.
- CDN: `s-maxage` capped at remaining lifetime; `private, no-store` for private; unlisted cacheable because the ID is the access control; shield plus collapsing make origin load about one request per TTL; purge on delete.
- Security: raw content on a separate domain as `text/plain` with `nosniff`; secure random IDs; hashed delete tokens; rate limits; secret and malware scanning.

## Key takeaways {#key-takeaways}

- Pastebin is a read-heavy store of immutable blobs: keep small metadata in a database and large content in object storage, and let a CDN carry the reads.
- Two stores without a shared transaction need a deliberate write order: content first, metadata as the commit point, and a reconciler for what is left behind.
- Separate "no one can read it" (exact, checked on every read) from "it is deleted" (eventual, batched, monitored); expiry policy is also the main lever on storage cost.
- CDN caching must follow privacy and lifetime: cap edge TTLs at the paste's remaining life, never cache private pastes, and purge on delete.
- Unlisted is not private; only unguessable IDs protect it, and real secrecy needs authorisation at the origin.
