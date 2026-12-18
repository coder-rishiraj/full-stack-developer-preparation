---
summary: Storage estimation turns "users upload photos" into terabytes, gigabits per second and gigabytes of cache, and into the year the database disk fills. This lesson teaches the core storage formula, bandwidth and egress, cache sizing from a working set, database growth over time, the overheads that multiply raw bytes (replicas, indexes, metadata, free space), and how hot, warm and cold tiers keep the bill proportional to how often data is read.
difficulty: intermediate
minutes: 100
objectives:
  - Estimate raw and physical storage from users, objects per user, object size, growth and durability scheme, showing each multiplication
  - Convert request rates and payload sizes into peak bandwidth in Gbps and monthly transfer in TB, separating CDN, origin and internal traffic
  - Size a cache from a working set and a skewed popularity distribution, and explain why hit ratio grows more slowly than cache size
  - Project database growth including row overhead, indexes and growth rate, and predict when a volume must be expanded, partitioned or archived
  - Design a hot, warm and cold retention plan and compare its cost with keeping everything hot
---

## Introduction

Traffic estimates answer "how fast?". Storage estimates answer "how much, and for how long?". They decide how many disks a database needs, whether the data fits on one machine at all, how big the cache must be to protect that database, how many gigabits per second of network the system pushes, and — often the deciding question for a business — how large the monthly bill will be. A photo app that stores 28 TB of new images every day is a different engineering problem from one that stores 28 GB, and the difference is visible in three lines of arithmetic before a single server is bought.

Storage estimation has a reputation for being easy: multiply users by objects by size. The multiplication is easy. The mistakes are in what gets left out: the thumbnails generated from every photo, the three copies kept for durability, the indexes that are half the size of the table, the disk that must stay 30% empty, the backups, the year-five total when uploads grow 30% a year, and the egress bill for serving all of it. This lesson is about those multipliers.

It covers six connected estimates. The core **storage** formula comes first. **Bandwidth** follows from the same object sizes multiplied by request rates. **Cache size** is the part of the data that is read often enough to keep in memory. **Database growth** is storage over time for structured rows. **Replication, index and metadata overhead** is the stack of multipliers between "bytes the application wrote" and "bytes on disks you pay for". **Retention tiers** are how real systems stop paying hot-storage prices for data nobody reads.

## Before you start

- **Request rates** — bandwidth and growth are rate × size, so you need peak and average QPS and read/write split. See [[d8-qps]].
- **Units and powers of ten** — KB, MB, GB, TB, PB and their binary cousins, bits versus bytes. See [[d8-powers-of-two]]. This lesson uses decimal units (1 TB = 10^12 bytes), which is what disk vendors and cloud bills use.
- **Storage building blocks** — what object storage, a CDN and a cache are for. See [[d5-object-storage]], [[d5-cdn]] and [[d5-caching]].
- **Replication and sharding** — why data is copied and split. See [[d5-db-replication]] and [[d5-sharding]].

## The intuition: a self-storage warehouse

Imagine running a self-storage business. Each customer rents space for boxes. To plan the building, you multiply customers by boxes per customer by the size of a box. That is the core formula, and it is not wrong, but the warehouse you actually need is much larger:

- **Every box gets copies.** You promised customers nothing will ever be lost, so each box is kept in triplicate in different rooms. That is **replication**.
- **Every box needs a label and a catalogue entry,** and the catalogue cabinets take floor space too. That is **indexes and metadata**.
- **You cannot fill the aisles.** A warehouse that is 100% full cannot move anything; you keep space free to work. That is **headroom**.
- **Customers keep renting more.** Next year there will be more customers, each with more boxes. That is **growth**.
- **Most boxes are never opened again.** The ones touched this week sit by the door; the ones from five years ago can go to a cheap facility out of town where fetching one takes a day. That is **retention tiers**.
- **A small set of boxes is opened constantly,** so you keep those on a shelf behind the counter. That is the **cache**, and its size depends on how many boxes are "constantly opened", not on how many you store.
- **Moving boxes in and out needs doors and trucks.** That is **bandwidth**.

The analogy is faithful in one important way: the real cost is dominated by the multipliers, not the base number.

## Storage estimation

The core formula is a product of four or five factors:

```text
new data per day = active creators × objects per creator per day × bytes per object
total stored     = sum over the retention period of new data, × overhead multipliers
```

### Step 1: who creates data, and how much

Not every user creates data. In most products a minority creates and the majority consumes. A video platform has many more viewers than uploaders; a review site has many more readers than reviewers. Use the number of **creators** for storage and the number of **readers** for bandwidth. A common mistake is to multiply all DAU by the upload rate of an active creator, which can overstate storage by 10× or more.

The objects per creator should be a rate per day (or per year), because storage accumulates. "Each user uploads 2 photos a day" and "each user has 500 photos" are different statements: the first gives growth, the second gives a snapshot.

### Step 2: bytes per object

Typical sizes are worth knowing as starting points. They are approximate and depend on format, compression and product decisions, so state them as assumptions:

| Object | Typical size | Notes |
|---|---|---|
| A row of structured data (user, order, message) | 100 B – 2 KB | Depends on columns; text fields dominate |
| A short text post or chat message | 100 B – 1 KB | Plus metadata row and index entries |
| A JSON API response | 1 – 50 KB | Lists of items are the large ones |
| A compressed photo from a phone | 1 – 5 MB | JPEG/HEIC; a product can recompress to less |
| A thumbnail | 10 – 50 KB | One per photo, sometimes several sizes |
| A log line or event | 200 B – 2 KB | Structured JSON logs are larger |
| One minute of 1080p video | about 30 – 60 MB | At roughly 4–8 Mbps; codec and content change it |
| One minute of 4K video | about 110 – 190 MB | At roughly 15–25 Mbps |

For video, compute from **bitrate**: bytes per second = bits per second ÷ 8. At 5 Mbps, one second is 625 KB, one minute is 37.5 MB and one hour is 2.25 GB. Bitrates are in bits; storage is in bytes; forgetting the factor of 8 is the most common unit error in this whole topic.

### Step 3: derivatives

Products rarely store only what the user uploaded. A photo service generates a thumbnail and one or two display sizes; a video platform transcodes every upload into several resolutions and formats (so a one-hour upload can become five or six encodes); a document service stores a text extraction for search and a preview image. Derivatives can add anywhere from 10% (a few thumbnails) to several times the original (many video renditions). Write them down as a separate line so that the decision to keep them — or to generate them on demand and cache them — is visible.

### Step 4: time and growth

Total storage is new data accumulated over the retention period. If the product keeps everything forever, total storage grows every year, and if usage also grows, the yearly additions grow too. The program below projects five years for a photo service.

```js title="storage-projection.js"
// Five-year storage projection for photo uploads.
const MB = 1e6, TB = 1e12, PB = 1e15;

let uploadsPerDay = 8_000_000;       // year 1
const growthPerYear = 0.30;          // uploads/day grow 30% a year
const originalBytes = 3 * MB;        // after client-side compression
const derivativeBytes = 0.5 * MB;    // thumbnail + feed-size versions
const perPhoto = originalBytes + derivativeBytes;
const durability = 1.5;              // erasure coding, see the overhead section

let logical = 0;
for (let year = 1; year <= 5; year++) {
  const added = uploadsPerDay * 365 * perPhoto;
  logical += added;
  console.log(
    `year ${year}: +${(added / PB).toFixed(1)} PB, ` +
    `total ${(logical / PB).toFixed(1)} PB logical, ` +
    `${(logical * durability / PB).toFixed(1)} PB physical`
  );
  uploadsPerDay *= 1 + growthPerYear;
}
console.log('per day in year 1:', (8e6 * perPhoto / TB).toFixed(0), 'TB');
```

```output
year 1: +10.2 PB, total 10.2 PB logical, 15.3 PB physical
year 2: +13.3 PB, total 23.5 PB logical, 35.3 PB physical
year 3: +17.3 PB, total 40.8 PB logical, 61.2 PB physical
year 4: +22.5 PB, total 63.2 PB logical, 94.8 PB physical
year 5: +29.2 PB, total 92.4 PB logical, 138.6 PB physical
per day in year 1: 28 TB
```

Eight million photos a day is 28 TB a day and about 10 PB in the first year. Without growth, five years would be 51 PB; with 30% yearly growth it is 92 PB, almost twice as much. And the physical number — what is actually on disks after durability encoding — is half as much again. Two conclusions follow immediately: this data belongs in object storage built for petabytes ([[d5-object-storage]]), not in a database or a file server; and anything that reduces bytes per photo (better compression, fewer derivatives, deduplicating identical uploads) is worth tens of petabytes.

### Step 5: what dominates

In almost every product with media, media bytes dominate and metadata bytes are a rounding error in *volume*. A photo's metadata row (owner, timestamp, location, dimensions, storage key) might be 500 bytes against 3.5 MB of image: 0.01%. That does not make metadata unimportant — it lives in a database with much more expensive storage per byte, it is read on every request, and its *count* (billions of rows) drives database design — but it means a storage estimate for a media product can spend its precision on media and round the metadata. The reverse holds for text products: a chat service's storage *is* its rows, and the database growth section below is the whole estimate.

```quiz
Q: A video platform has 2 million uploaders per day, each uploading 4 minutes of 1080p video at 5 Mbps on average. Transcoded renditions add another 50% on top of the original's size. Roughly how much new storage per day, before durability overhead?
- [ ] About 15 TB
- [ ] About 300 TB
- [x] About 450 TB
- [ ] About 3.6 PB
> 5 Mbps is 625 KB/s, or 37.5 MB per minute. 2M × 4 minutes = 8M minutes a day; × 37.5 MB = 300 TB of originals, and renditions add 50%, giving 450 TB. 300 TB forgets the renditions. 3.6 PB comes from treating megabits as megabytes (forgetting to divide by 8). 15 TB is off by a factor of 30, a slip in the minutes-to-seconds conversion.
```

## Bandwidth and egress estimation {#d8-bandwidth}

**Bandwidth** is the rate at which bytes move across a network link, and **egress** is traffic leaving a network (from your servers or cloud region to users or to another region). **Ingress** is traffic arriving. Bandwidth estimation answers two separate questions: how big must the pipes be at the busiest moment (a *rate*, in gigabits per second), and how much data moves in a month (a *volume*, in terabytes), which is what cloud providers bill for.

### The formula

```text
peak bandwidth  = peak request rate × average bytes per request (or response)
monthly volume  = average request rate × average bytes per request × seconds per month
```

Two details make or break this. First, network rates are quoted in **bits** per second and storage in **bytes**, so multiply bytes by 8 to get bits: 1 GB/s is 8 Gbps, and a "10 Gbps" network interface moves at most 1.25 GB/s. Second, peak rate decides capacity, but the *average* rate decides the monthly volume; using peak for both overstates the bill by the peak factor.

```js title="bandwidth.js"
// Bandwidth: bytes per second, bits per second, and bytes per month.
const KB = 1e3, MB = 1e6, GB = 1e9, TB = 1e12;
const toGbps = (bytesPerSec) => (bytesPerSec * 8) / 1e9;

// 1. A JSON API: 50,000 req/s at peak, 20 KB per response.
const apiPeak = 50_000 * 20 * KB;
console.log('API peak egress:', apiPeak / GB, 'GB/s =', toGbps(apiPeak), 'Gbps');

// 2. Video: 200,000 concurrent viewers at 5 Mbps each.
const videoBitsPerSec = 200_000 * 5e6;
console.log('video egress:', videoBitsPerSec / 1e12, 'Tbps');
console.log('per viewer per hour:', (5e6 / 8) * 3600 / GB, 'GB');

// 3. CDN offload: what the origin still serves at a 95% hit ratio.
const hitRatio = 0.95;
console.log('origin share of video:',
  (videoBitsPerSec * (1 - hitRatio) / 1e9).toFixed(0), 'Gbps');

// 4. Monthly transfer is the average rate, not the peak, times the month.
const avgApiBytesPerSec = apiPeak / 3;            // peak factor 3
const month = 30 * 86_400;
console.log('API egress per month:', (avgApiBytesPerSec * month / TB).toFixed(0), 'TB');
```

```output
API peak egress: 1 GB/s = 8 Gbps
video egress: 1 Tbps
per viewer per hour: 2.25 GB
origin share of video: 50 Gbps
API egress per month: 864 TB
```

The first line shows a modest-sounding API producing 8 Gbps at peak — more than a single 10 Gbps server interface should carry comfortably, so the response size alone forces several machines. The second shows why video is different in kind: 200,000 concurrent viewers is a terabit per second, which no single data centre link serves; it is only possible because a CDN serves it from hundreds of locations close to viewers. The third shows what a CDN buys: at a 95% hit ratio, the origin serves 50 Gbps instead of 1,000. The last line converts the API's average rate into a monthly volume, the number an egress bill is based on.

### For media, start from concurrency

For streaming, the cleanest estimate is **concurrent viewers × bitrate**, because a stream holds a steady rate for its whole duration. Concurrent viewers come from Little's law (see [[d8-concurrent-connections]]): viewing sessions started per second × average viewing time. Adaptive bitrate streaming means viewers on poor connections receive lower renditions, so the average delivered bitrate is below the top rendition's; using the top bitrate for everyone gives a safe upper bound.

### Separate the paths

A single bandwidth number hides four flows that are sized and priced differently:

| Flow | Typical size | Who pays / what limits it |
|---|---|---|
| Users ↔ CDN edge | Largest for media products | CDN contract; priced per GB delivered, usually cheaper at high volume |
| CDN ↔ origin | (1 − hit ratio) × edge traffic | Origin servers' network and cloud egress pricing |
| Users → origin (uploads) | Large for file and video products | Ingress is usually free on major clouds, but servers and load balancers still carry it |
| Internal (between zones, regions and services) | Replication, service calls, backups | Cross-zone and cross-region transfer is often billed per GB; easy to forget |

**Internal traffic** deserves its own line. Every database write is shipped to each replica; if the replicas are in other availability zones (as they should be for resilience), that traffic crosses zones and many clouds bill it. Cross-region replication of an object store copies every byte uploaded to a second region. A service mesh where every call crosses a zone boundary pays for it on each call. These charges are small per gigabyte and large in aggregate.

Uploads deserve attention for a different reason. A service where users upload large files should usually let them upload **directly to object storage** using a pre-signed URL, so the bytes never pass through application servers at all ([[d5-presigned-upload]]). The estimate that justifies this is simple: 2,000 concurrent uploads at 20 Mbps each is 40 Gbps of ingress that the application tier would otherwise need network and memory for.

### Headroom on links

Like any shared resource, a network link degrades as it approaches full use: queues in switches and network cards grow, packets are dropped, and TCP backs off. Plan links and network interfaces to stay well below line rate at peak — commonly around 50–70% — and remember that protocol overhead (TCP/IP headers, TLS framing, HTTP headers) adds a few percent on top of payload bytes, more for many tiny requests.

### Compression

Text compresses well: JSON, HTML and logs often shrink 70–90% with gzip or Brotli, so a "20 KB response" might be 4 KB on the wire. Images and video are already compressed, so HTTP compression gains almost nothing on them. When you estimate API bandwidth, say whether sizes are before or after compression. [[c4-compression]] covers the mechanics.

```quiz
Q: An API serves 30,000 requests/s at peak, with 40 KB uncompressed JSON responses that compress to 8 KB. Roughly what peak egress does the network carry with compression on?
- [ ] About 240 Mbps
- [x] About 1.9 Gbps
- [ ] About 9.6 Gbps
- [ ] About 1.2 GB/s
> 30,000 × 8 KB = 240 MB/s; × 8 bits per byte ≈ 1.9 Gbps. 9.6 Gbps is the uncompressed figure (30,000 × 40 KB = 1.2 GB/s, which is also the fourth option in bytes). 240 Mbps comes from forgetting that the result was in megabytes, not megabits.
```

## Cache-size estimation {#d8-cache-sizing}

A cache keeps frequently read data in memory so the database does not have to serve it ([[d5-caching]]). Cache sizing answers: how much memory is needed to reach a target **hit ratio** — the fraction of reads answered from the cache? Too little memory and most reads miss, so the database is barely protected. Too much and you pay for RAM holding data that is rarely read. The key insight is that the answer depends on how *skewed* access is, not on the total size of the data.

### Working set

The **working set** is the data actually read within some window — the last hour, the last day, the cache's TTL. In most products it is a small fraction of all stored data. A store with 10 million products might see 90% of its views land on 500,000 of them this week; a social network's reads concentrate on recent posts; a URL shortener's reads concentrate on links shared in the last few days. Sizing a cache for the working set rather than the whole dataset is what makes caching affordable.

```text
cache memory ≈ keys in working set × (average value size + per-key overhead) × replication
```

### Skew: why the curve flattens

Access to most real data follows a **power law** (often modelled as a **Zipf distribution**): the most popular item is read far more than the tenth, which is read far more than the thousandth. Under a Zipf distribution with exponent `s`, the item ranked `i` is read in proportion to 1/i^s. The larger `s`, the more concentrated the reads. The program below computes the hit ratio of an ideal cache that holds the `k` most popular of one million keys.

```js title="zipf-cache.js"
// Hit ratio of a cache that holds the k most popular of n keys,
// when popularity follows a Zipf distribution with exponent s.
function harmonic(n, s) {
  let sum = 0;
  for (let i = 1; i <= n; i++) sum += 1 / Math.pow(i, s);
  return sum;
}

const n = 1_000_000;
for (const s of [0.8, 1.0]) {
  const all = harmonic(n, s);
  const row = [0.001, 0.01, 0.1, 0.2, 0.5].map((fraction) => {
    const k = n * fraction;
    const hit = harmonic(k, s) / all;
    return `${(fraction * 100).toString().padStart(4)}% -> ${(hit * 100).toFixed(0)}%`;
  });
  console.log(`s=${s}: ${row.join(' | ')}`);
}
```

```output
s=0.8:  0.1% -> 21% |    1% -> 36% |   10% -> 61% |   20% -> 71% |   50% -> 86%
s=1:  0.1% -> 52% |    1% -> 68% |   10% -> 84% |   20% -> 89% |   50% -> 95%
```

Read the `s=1` row: caching the top 0.1% of keys already answers 52% of reads; the top 1% answers 68%; but going from 20% of keys to 50% — two and a half times the memory — only raises the hit ratio from 89% to 95%. **Hit ratio grows roughly logarithmically with cache size**, so each extra percentage point costs more memory than the last. The `s=0.8` row shows that less-skewed traffic needs a much larger cache for the same hit ratio. That is why "what hit ratio will we get?" cannot be answered without knowing the access pattern, and why teams replay real access logs against simulated cache sizes when they can.

These are ideal numbers: the cache is assumed to know exactly which keys are most popular. A real LRU cache does somewhat worse because it evicts by recency, and popularity shifts over time. Treat the curve as an upper bound and leave margin.

### Why the miss ratio is the number that matters

The database sees the *misses*, so a cache's value is measured in miss ratio. Going from a 90% to a 95% hit ratio looks like a 5-point improvement; it halves database read load (from 10% of reads to 5%). Going from 95% to 99% cuts it by another five times. When the database is the bottleneck, size the cache from the database's capacity backwards: "the database can serve 4,000 reads/s comfortably; peak reads are 80,000/s; so the miss ratio must be at most 5%; so the cache must hold enough of the working set for a 95% hit ratio".

### Bytes per entry

The per-entry cost is more than the value:

- **The value as stored**, after serialisation. A Java object that is 2 KB in memory may be 600 bytes as compact JSON or 300 bytes in a binary format; measure the serialised form.
- **The key** — often 30–80 bytes for keys like `product:123456:summary:v3`.
- **Per-key overhead in the cache.** Redis keeps per-key structures (the dictionary entry, the object header, expiry metadata), and its memory allocator rounds allocations up to size classes. For small values this overhead can be comparable to the value itself. Do not guess the exact number; load a sample and measure with `MEMORY USAGE <key>` and `INFO memory` ([[c10-in-memory-storage]]).
- **Fragmentation and operating headroom.** Allocators fragment over time, and a Redis node that writes snapshots by forking can need extra memory while the snapshot runs, because pages modified during the snapshot are copied. Leave a margin rather than filling the node ([[c10-memory-fragmentation]]).
- **Replicas.** A cache with one replica per shard for availability holds every byte twice.

### A worked cache estimate

A product catalogue has 10 million products. Analytics say 500,000 of them receive about 90% of views in a week, and the cache TTL is one hour. A serialised product summary is 1.5 KB; keys average 50 bytes; assume per-entry overhead brings the total to about 1.8 KB per entry.

```text
Working set:  500,000 entries × 1.8 KB ≈ 0.9 GB
Margin for fragmentation and growth (×1.5):  ≈ 1.4 GB
One replica per shard (×2):  ≈ 2.7 GB
```

The whole hot set fits comfortably in a single small cache node with a replica. The important conclusion is not the gigabytes but that **memory is not the constraint**; throughput might be (a single cache node handles a large but finite number of operations per second), and hot keys might be (one product on the home page can receive a large share of all reads, which all land on one shard). Those decide shard count more often than size does. [[d5-eviction-policies]] and [[c11-hot-partitions]] go deeper.

### Caching whole datasets

Sometimes the entire dataset is small enough to cache completely — a few gigabytes of reference data, feature flags, a product catalogue for a small shop. Then there is no working-set calculation: cache everything, refresh on change, and the hit ratio approaches 100%. The estimate should check this case first, because it removes eviction from the design entirely.

```quiz
Q: A cache in front of a database has a 90% hit ratio at 50,000 reads/s. The database is overloaded at 5,000 reads/s. You can afford to double the cache's memory. What is the most accurate expectation?
- [ ] The hit ratio doubles, so the database load falls to zero
- [ ] The hit ratio rises to about 95%, halving database load, if access is skewed and the working set is larger than the current cache
- [x] It depends on the access pattern: with typical skew, doubling memory raises the hit ratio by a few points, so measure or simulate before promising a number
- [ ] Nothing changes, because hit ratio depends only on TTL
> Hit ratio grows much more slowly than memory under skewed access, and how much it grows depends on the skew and on how much of the working set already fits. The second option might turn out true, but stating it as a certainty without data is the mistake. Hit ratio cannot "double" past 100%, and TTL is one factor among several, not the only one.
```

## Database-growth estimation {#d8-db-growth}

Database growth estimation projects how large the structured data in a database will become over time, and therefore when its disks will fill, when queries will slow because tables and indexes no longer fit in memory, and when the data must be partitioned, archived or sharded. It matters because running out of disk on a primary database stops all writes, and resizing or resharding a large database under pressure is one of the riskiest operations in production.

### Rows per day and bytes per row

```text
rows/day       = active users × actions per user per day   (for each table that grows)
bytes per row  = column bytes + per-row overhead
table growth   = rows/day × bytes per row
with indexes   = table growth × (1 + index fraction)
```

**Column bytes** come from the schema: a 64-bit integer id is 8 bytes, a timestamp 8 bytes, a UUID 16 bytes, text is its length plus a small header. **Per-row overhead** is the storage engine's bookkeeping. In PostgreSQL, each row version carries a header of 23 bytes (padded to 24 by alignment) plus a 4-byte pointer in its page, so a table of tiny rows can be mostly overhead. Pages are not filled completely either (they leave free space for updates, controlled by `fillfactor`). For estimation, adding roughly 20–30% to column bytes is a reasonable allowance; measure on a sample table when you can with `pg_total_relation_size`.

**Indexes** are separate structures that hold the indexed columns and a pointer to the row. A table with a primary key and two secondary indexes might carry indexes totalling 30–100% of the table's size, depending on how wide the indexed columns are. Indexes on large text columns can rival the table. [[c7-index-write-cost]] covers what they cost on writes.

### Hands-on: when does the disk fill?

The program below estimates a chat-message table on PostgreSQL, then finds the month in which a 16 TB volume crosses 70% full while traffic grows 4% a month.

```js title="db-growth.js"
// Database growth for a chat-message table, and when the disk fills.
const GB = 1e9, TB = 1e12;

const messagesPerDay = 5_000_000 * 40;   // 5M DAU x 40 messages
const payloadBytes = 120;                // text and fixed columns
const rowOverhead = 24 + 4;              // PostgreSQL tuple header + line pointer
const indexFactor = 0.6;                 // two secondary indexes + primary key
const bytesPerRow = (payloadBytes + rowOverhead) * (1 + indexFactor);

const perDay = messagesPerDay * bytesPerRow;
console.log('per row incl. indexes:', Math.round(bytesPerRow), 'bytes');
console.log('per day:', (perDay / GB).toFixed(1), 'GB');
console.log('per year:', (perDay * 365 / TB).toFixed(1), 'TB');

// Traffic grows 4% a month. When does a 16 TB volume reach 70%?
const usable = 16 * TB * 0.7;
let used = 2 * TB;                       // already stored today
let daily = perDay;
for (let month = 1; month <= 36; month++) {
  used += daily * 30;
  daily *= 1.04;
  if (used >= usable) {
    console.log(`70% of 16 TB reached in month ${month}`);
    break;
  }
}
```

```output
per row incl. indexes: 237 bytes
per day: 47.4 GB
per year: 17.3 TB
70% of 16 TB reached in month 6
```

A 120-byte message becomes 237 bytes once the row header and indexes are counted: nearly double. At 200 million messages a day, that is 47 GB a day and over 17 TB a year in the primary alone. The disk crosses 70% in six months. That is the real output of the estimate: **a date**. It says this table cannot simply live on one volume forever, and gives the team six months to choose between three responses:

- **Partition by time.** Split the table into monthly partitions ([[c7-partitioning]]). Old partitions can be detached and moved to cheaper storage or dropped wholesale, which is far cheaper than deleting billions of rows one by one.
- **Archive.** Move messages older than, say, a year to object storage in a compressed columnar format, and serve the rare old-message read from there. The database keeps a bounded hot window.
- **Shard.** Split by conversation or user across several databases ([[d5-sharding]]). This handles growth in both size and write rate, at the cost of cross-shard queries and operational complexity. If write QPS is also approaching one primary's limit, sharding is coming anyway.

### Growth compounds

When usage grows by a fixed percentage, the *rate* of data growth itself grows, and total storage grows faster than linearly. A product growing 4% a month grows about 60% a year (1.04^12 ≈ 1.60). For a planning horizon, compute the additions year by year as the projection programs in this lesson do, rather than multiplying today's daily figure by 365 × years.

### Things that make tables grow faster than the formula

- **Updates in an MVCC database.** PostgreSQL implements updates by writing a new row version and leaving the old one until `VACUUM` reclaims it ([[c7-mvcc]], [[c7-vacuum]]). A frequently updated table carries dead row versions; if vacuum falls behind, the table **bloats** well beyond its live data.
- **Soft deletes.** A `deleted_at` column means deleted rows are never removed. Growth is then all inserts, regardless of how much users delete.
- **JSON or blob columns.** A flexible `metadata` column tends to grow as features add fields. A few kilobytes per row changes everything.
- **Audit and history tables.** Recording every change can make the history table larger than the table it describes.
- **Write-ahead log retention.** The database keeps its write-ahead log ([[c7-wal]]) until replicas and backups have consumed it; a lagging replica or a stuck replication slot can make it grow until the disk fills ([[c7-replication-slots]]).

### Size versus memory

A database is fast while its hot data and indexes fit in memory. Growth estimates therefore have a second threshold besides "disk full": "working set no longer fits in RAM". A 2 TB table whose recent month (60 GB) is what queries touch performs very differently from a 2 TB table queried uniformly. Time-based partitioning helps here too: queries for recent data touch only recent partitions and their smaller indexes.

```quiz
Q: A table receives 50 million rows a day of 200 bytes of column data. Indexes add 50% and row overhead adds about 30 bytes per row. Roughly how much does it grow per year?
- [ ] About 3.7 TB
- [ ] About 4.2 TB
- [x] About 6.3 TB
- [ ] About 63 TB
> (200 + 30) bytes × 1.5 for indexes = 345 bytes per row. 50M × 345 B ≈ 17 GB per day; × 365 ≈ 6.3 TB a year. 3.7 TB counts only the 200 bytes of column data; 4.2 TB adds row overhead but forgets the indexes. 63 TB is a slip of a power of ten.
```

## Replication, index and metadata overhead {#d8-replication-overhead}

The bytes an application writes — its **logical** data — are not the bytes on the disks you pay for — the **physical** storage. Between the two sits a stack of multipliers: copies for durability and availability, indexes and metadata for finding data, engine bookkeeping, and free space for operations. Each looks modest alone; together they commonly multiply logical size by 5–10× for a replicated relational database. An estimate that stops at logical bytes is wrong by that factor.

### The stack for a relational database

```js title="overhead-stack.js"
// From logical bytes to provisioned bytes for a relational database.
const TB = 1e12;
let bytes = 10 * TB;                 // rows as the application sees them
const steps = [
  ['row headers + page fill (x1.2)', 1.2],
  ['indexes (+50%)', 1.5],
  ['dead tuples / bloat (+20%)', 1.2],
  ['keep disks under 70% full', 1 / 0.7],
  ['primary + 2 replicas (x3)', 3],
];
console.log('logical data'.padEnd(34), (bytes / TB).toFixed(1), 'TB');
for (const [label, factor] of steps) {
  bytes *= factor;
  console.log(label.padEnd(34), (bytes / TB).toFixed(1), 'TB');
}
console.log('overall multiplier', (bytes / (10 * TB)).toFixed(1) + 'x');

// Durability schemes for object storage: bytes stored per logical byte.
const schemes = { '3 replicas': 3, 'RS(6,3)': (6 + 3) / 6, 'RS(10,4)': (10 + 4) / 10 };
for (const [name, f] of Object.entries(schemes)) {
  console.log(name.padEnd(10), f.toFixed(2) + 'x');
}
```

```output
logical data                       10.0 TB
row headers + page fill (x1.2)     12.0 TB
indexes (+50%)                     18.0 TB
dead tuples / bloat (+20%)         21.6 TB
keep disks under 70% full          30.9 TB
primary + 2 replicas (x3)          92.6 TB
overall multiplier 9.3x
3 replicas 3.00x
RS(6,3)    1.50x
RS(10,4)   1.40x
```

The first six lines are the relational stack. Each factor is an assumption to replace with a measurement when one exists, but the shape is typical: 10 TB of rows needs about 90 TB of provisioned disk across the cluster. Two of the factors are not storage at all but operating needs. **Free-space headroom** exists because a nearly full disk leaves no room for a vacuum, a reindex, a large migration or a burst of writes, and because some filesystems and databases slow down as they fill; operators typically alert well before 80%. **Replicas** exist for availability and read scaling ([[d5-read-replicas]]); each holds a full copy.

Backups are not on this list because they usually live elsewhere (object storage), but they belong in the total cost: a policy of daily snapshots kept for 30 days stores one full copy plus the changed data each day, and a policy of weekly fulls kept for a quarter stores up to 13 full copies unless they are incremental. Compressed backups of row data often shrink considerably, which partly offsets this.

### Durability for object storage: replication versus erasure coding

Large blob stores protect data in one of two ways. **Replication** keeps several full copies (often 3) on different machines or zones: simple, fast to read and to repair, and 3× the bytes. **Erasure coding** splits an object into `k` data fragments and computes `m` parity fragments, so that any `k` of the `k + m` fragments can rebuild the object. The scheme written RS(6,3) — Reed-Solomon with 6 data and 3 parity fragments — survives the loss of any 3 fragments while storing only 1.5× the logical bytes, as the last three lines of the program above show; RS(10,4) stores 1.4×.

Erasure coding halves the storage of 3× replication for comparable or better fault tolerance, which is why large object stores and archival systems use it. The costs are CPU to encode and decode, and slower, more network-intensive repair: rebuilding a lost fragment reads `k` others. That suits large, rarely modified objects (photos, videos, backups) and suits small, hot, frequently updated data less well. A managed object store hides its internal scheme and charges per logical gigabyte, so for a managed service the multiplier is already in the price; when estimating a self-built store, choose the factor explicitly.

### Metadata overhead

Every stored object has metadata: its key, size, owner, content type, checksums, timestamps, access-control information, and the index entries that let it be found. For large objects, this is negligible in bytes. For **many small objects**, it is not:

- An object store that charges or allocates a minimum billable size per object (some infrequent-access storage classes do) makes millions of 2 KB objects far more expensive than their bytes suggest. Packing small records into larger files avoids it.
- A filesystem allocates in blocks (often 4 KB), so a 100-byte file occupies a whole block, plus an inode.
- A search index stores the original document, an inverted index, and often per-field structures; its size can exceed the raw documents ([[d5-inverted-index]]).
- A message broker stores each message with headers, keys and timestamps, and replicates it (Kafka topics commonly use a replication factor of 3, see [[c11-retention]]).

For a system built from many small records — events, logs, messages, sensor readings — measure the per-record overhead on a sample, because it can exceed the payload.

### Overhead in memory, too

The same multipliers apply to caches: per-key overhead, replicas and headroom (covered in the cache section above). And they apply to time-series and analytics stores in reverse: columnar formats compress repetitive data so well (often 5–10× for logs and metrics) that the physical size is much *smaller* than the logical. Compression is the one multiplier below 1, and it is why archives are stored in compressed columnar formats.

```quiz
Q: You estimate 4 TB of logical row data for a PostgreSQL cluster with a primary and two replicas. Which provisioned total is most defensible?
- [ ] 4 TB, because replicas are copies of the same data
- [ ] 12 TB, three copies of the logical data
- [x] Roughly 30–40 TB, after row overhead, indexes, bloat allowance, free-space headroom and three copies
- [ ] 400 TB, to be safe
> Each node needs row overhead, indexes and free space on top of the logical data — roughly 4 × 1.2 × 1.5 × 1.2 ÷ 0.7 ≈ 12 TB per node in the model above — and there are three nodes. 12 TB counts the copies but none of the per-node overhead. 400 TB is padding without reasoning: "to be safe" is not an assumption anyone can check.
```

## Hot, warm and cold retention tiers {#d8-retention-tiers}

Data is read most when it is new. Today's logs are searched during incidents; last quarter's are read for an occasional audit; logs from three years ago are kept because a regulation says so. Photos are viewed heavily in the days after posting and rarely afterwards. **Retention tiering** stores data on storage whose cost and speed match how often it is read: **hot** storage (fast, expensive) for recent data, **warm** storage (slower, cheaper) for older data, **cold** or archive storage (very cheap, slow to retrieve) for data kept mainly for compliance or rare recovery, and **deletion** when the retention period ends.

### Steady state: retention caps total storage

Without deletion, storage grows forever. With a retention period, it reaches a **steady state**: once data older than the retention period is deleted as fast as new data arrives, the total stays at

```text
steady-state storage = ingest per day × retention days   (for each tier)
```

This is the most useful formula for logs, metrics, events and any data with a defined lifetime. It also shows why retention policy is a design decision with a price: keeping logs for 90 days instead of 30 triples the storage.

### Hands-on: tiered versus all-hot

The program below keeps one year of logs (2 TB ingested per day) in three tiers, and compares it with keeping the whole year in the hot search cluster. Prices are illustrative placeholders, not quotes from any provider; real prices vary by provider, region and commitment, but the ratios between tiers are of this order.

```js title="retention-tiers.js"
// Steady-state storage and monthly cost for logs kept in three tiers.
// Prices are illustrative placeholders in $ per GB-month, not quotes.
const GB = 1e9, TB = 1e12;
const ingestPerDay = 2 * TB;

const tiers = [
  { name: 'hot (search cluster, SSD)', days: 7, price: 0.10, copies: 2 },
  { name: 'warm (object storage)', days: 83, price: 0.0125, copies: 1 },
  { name: 'cold (archive class)', days: 275, price: 0.001, copies: 1 },
];

const money = (n) => '$' + Math.round(n).toLocaleString('en-US');
let total = 0;
for (const t of tiers) {
  const storedGB = (ingestPerDay * t.days * t.copies) / GB;
  const cost = storedGB * t.price;
  total += cost;
  console.log(t.name.padEnd(26), `${storedGB / 1000} TB`.padStart(7),
    money(cost) + '/month');
}
console.log('tiered total'.padEnd(34), money(total) + '/month');

const allHotGB = (ingestPerDay * 365 * 2) / GB;
console.log('all 365 days hot'.padEnd(26), `${allHotGB / 1000} TB`.padStart(7),
  money(allHotGB * 0.10) + '/month');
```

```output
hot (search cluster, SSD)    28 TB $2,800/month
warm (object storage)       166 TB $2,075/month
cold (archive class)        550 TB $550/month
tiered total                       $5,425/month
all 365 days hot           1460 TB $146,000/month
```

Keeping only one week hot, with two copies for availability, and moving everything older to object storage and then to an archive class costs under 4% of keeping the whole year hot under these assumptions. The comparison actually understates the gap, because a hot search cluster also needs CPU and memory proportional to its data, which this program does not count. That is why log platforms, observability vendors and data lakes are all built on tiered storage.

### What each tier gives up

Cheaper tiers are cheaper because they give something up, and a tiering design must say what:

| Tier | Typical technology | Read latency | What you trade |
|---|---|---|---|
| Hot | Database or search cluster on SSD, in-memory caches | Milliseconds | Highest cost per GB; needs compute sized with data |
| Warm | Standard or infrequent-access object storage, compressed columnar files | Tens to hundreds of ms per object; queries scan files | Ad-hoc queries are slower; infrequent-access classes add per-GB retrieval fees |
| Cold | Archive storage classes, tape-backed services | Minutes to hours to restore before reading | Retrieval delay and fees; minimum storage durations |
| Deleted | — | — | The data is gone; required by privacy rules for some data |

Archive classes come with two conditions that change the arithmetic. **Minimum storage durations**: an object deleted or moved before a minimum period is billed as if stored for the full period (on Amazon S3, at the time of writing, 30 days for Standard-IA, 90 days for Glacier Instant Retrieval and Glacier Flexible Retrieval, and 180 days for Glacier Deep Archive). **Retrieval cost and delay**: reading from an archive tier costs per gigabyte, and the slower archive classes take minutes to hours before data is readable. A tier that is read more often than planned can end up costing more than the warm tier it replaced. [[c15-s3-storage-classes]] and [[c15-s3-lifecycle]] cover the AWS specifics; other clouds have equivalent classes with their own rules.

### Lifecycle policies

Moving data between tiers is automated with **lifecycle policies**: rules such as "transition objects under `logs/` to infrequent access after 30 days, to archive after 90, and delete after 400". The database equivalent is time-based partitioning, where an old partition is detached, exported to object storage, and dropped. Doing it by rule rather than by hand is what makes retention reliable; a retention policy that depends on someone remembering to run a script is a policy that fails silently. [[d5-data-lifecycle]] and [[d5-retention]] cover the design side.

### Retention is also a legal question

How long to keep data is not only a cost decision. Financial and healthcare records often have minimum retention periods set by regulation; personal data under privacy laws such as the GDPR should be kept no longer than needed and deleted on request. A retention design therefore states, per data type, the minimum period (compliance), the maximum period (privacy), and the tiers in between. Deletion across tiers is harder than it sounds: a user's data may sit in the hot database, warm exports, cold archives and backups. [[d7-privacy-deletion]] covers how systems make deletion reach all of them.

```quiz
Q: A service ingests 500 GB of audit events a day and must keep them for 7 years for compliance, but they are almost never read after 60 days. Which plan is most appropriate?
- [ ] Keep all 7 years in the primary database so audits are fast
- [ ] Keep 60 days in the database and delete the rest to save money
- [x] Keep about 60 days hot, move older data to compressed files in object storage, and transition data older than about a year to an archive class, with lifecycle rules enforcing each step
- [ ] Put everything in the archive class from day one
> Seven years in the database is about 1.3 PB before overhead on the most expensive storage, for data that is almost never read. Deleting after 60 days breaks the compliance requirement. Archiving from day one makes the recent, occasionally read data slow and costly to retrieve, and minimum storage durations penalise early moves. Tiering matches cost to access frequency while meeting the retention rule.
```

## Putting it together: a storage section for a design

Here is how the estimates combine in a design document for a photo-sharing product with 40 million DAU, 8 million photo uploads a day, and the traffic numbers from [[d8-qps]] (70,000 feed reads/s at peak, 280,000 image fetches/s at peak).

```text
Media storage
  8M uploads/day × (3 MB original + 0.5 MB derivatives) = 28 TB/day ≈ 10 PB/year
  Object storage with erasure coding (×1.5): ≈ 15 PB physical in year 1
  Growth 30%/year: ≈ 92 PB logical by year 5 → lifecycle to infrequent access after 90 days

Metadata database
  8M rows/day × ~1 KB (row + indexes) = 8 GB/day ≈ 3 TB/year
  × 3 nodes, 70% fill: ≈ 13 TB provisioned per year of data → fits one cluster for years

Bandwidth
  280k image fetches/s × 200 KB average (feed-sized images) = 56 GB/s ≈ 450 Gbps at the edge
  CDN hit ratio 95% → origin ≈ 22 Gbps
  Uploads: 8M × 3 MB = 24 TB/day ≈ 280 MB/s average → direct-to-object-storage uploads

Cache
  Feed metadata for the last 48 hours of posts: 16M posts × 1 KB ≈ 16 GB, ×2 for replicas
```

Each block ends in a decision: object storage with lifecycle rules, a single metadata cluster, a CDN as a hard requirement, direct uploads, and a modest cache. That is the form an interviewer or a reviewer wants to see.

## In real systems

- **Measure, then extrapolate.** Teams track table sizes, index sizes, bucket sizes and their growth rates on dashboards and alert on *forecast* exhaustion ("disk full in 30 days") rather than on a static threshold, because a static 80% alert fires too late for a fast-growing table.
- **Storage classes and lifecycle rules are standard practice** on object stores, and many organisations enforce them by default for new buckets.
- **Columnar formats for warm data.** Logs and events move from hot stores into compressed columnar files (Parquet, ORC) in object storage, queried by engines that scan only the needed columns.
- **Egress is watched as closely as storage.** For media and data-distribution businesses, delivery bandwidth is often the largest infrastructure cost, which is why CDN hit ratio is a business metric.
- **Cost allocation.** Large organisations tag storage by team or product so that growth is visible to whoever causes it. [[c15-cost-explorer-budgets]] covers the AWS tooling.

## Trade-offs and alternatives

**Estimate versus measure.** For an existing system, measured growth beats estimates. Estimation is for new systems, new features and sanity checks. A common middle path is to launch with generous elastic storage (managed databases that grow volumes automatically, object storage with no fixed capacity) and to set alerts on growth rate; this defers decisions without removing them — a database still eventually needs partitioning or sharding, and elastic storage still gets billed.

**Replication versus erasure coding.** Replication is simpler and repairs faster; erasure coding is cheaper per byte. Hot, small, frequently updated data favours replication; large, cold, immutable data favours erasure coding.

**Bigger cache versus faster database.** Past a certain point, extra cache memory buys little hit ratio. Sometimes a read replica, a better index or a denormalised read model is the cheaper way to cut database load.

**Retention versus usefulness.** Shorter retention cuts cost and privacy risk; longer retention supports analytics, debugging and compliance. The answer differs per data type, and the estimate is how you show the cost of each option.

## Common mistakes

- **Bits and bytes.** Network rates are in bits per second; storage in bytes. Divide bitrates by 8 to get bytes; multiply byte rates by 8 to get link speeds.
- **Using all users instead of creators.** Storage comes from those who create data; bandwidth comes from those who read it.
- **Forgetting derivatives, replicas and indexes.** Each is commonly a multiplier of 1.1–3×, and together they dominate.
- **Linear growth for a growing product.** Compound the growth rate year by year.
- **Peak rate for monthly volume.** Monthly transfer uses the average rate; peak rate sizes links.
- **Sizing a cache for the whole dataset or by key count alone.** Size it for the working set, in bytes per entry including overhead, and check throughput and hot keys separately.
- **Expecting hit ratio to scale with memory.** Under skewed access it grows roughly logarithmically; doubling memory might add only a few points.
- **No retention policy.** "Keep everything forever" is a decision with a growing bill and a privacy risk; make it explicitly or set limits.
- **Forgetting internal traffic.** Cross-zone replication, cross-region copies and service-to-service calls are billed and limited too.

## Interview perspective

Storage and bandwidth usually follow the traffic estimate. Interviewers look for a clear formula, sensible object sizes, the multipliers, and conclusions about which storage technology fits.

**"How much storage do we need over five years?"** Give new data per day (creators × objects × size), then per year, then the multipliers you are applying (derivatives, durability), then growth. Say what dominates: "media is 99.99% of the bytes, so the metadata database is small; the photos go to object storage with lifecycle tiering".

**"How much bandwidth?"** Peak rate × payload, in Gbps, separated into edge, origin and upload. For video, concurrent viewers × bitrate. Then: "so a CDN is mandatory, and the origin sees only the miss traffic".

**"How big a cache?"** Working set, not total data. Bytes per entry with overhead. Target hit ratio derived from what the database can handle. Mention skew and diminishing returns, and that hot keys and throughput may decide shard count more than memory.

**"When will the database need sharding?"** Bytes per row with indexes, rows per day, growth, a threshold (disk at 70%, working set exceeding RAM, or write QPS near the primary's limit), and the date it is reached. Then the options: time partitioning, archiving, sharding.

**Follow-ups to expect:** "What if users upload 4K video?" (bitrate ×4–5; storage and bandwidth scale accordingly). "How do you handle the celebrity whose photo gets 50 million views?" (CDN and hot-key handling). "What about deletions under GDPR?" (deletion must reach every tier, including backups and archives).

> [!INTERVIEW] Precision where it matters
> Say "about 10 petabytes a year" rather than "10.22 PB". Spend the saved time on the multipliers and the decision: interviewers remember "and therefore object storage with lifecycle rules" far longer than the digits.

## Practice

### Easy: a document service

A document-editing product has 10 million DAU. 20% of them create one new document a day, averaging 50 KB of content. Each document gets a 20 KB preview image. Storage uses 3× replication.

1. Compute new logical and physical storage per day and per year.
2. 80% of document opens are for documents edited in the last 30 days. Estimate the cache needed to hold metadata (2 KB each) for documents created in the last 30 days.

> [!HINT] Approach
> 2M documents/day × 70 KB = 140 GB/day logical, 420 GB/day physical; per year about 51 TB logical and 153 TB physical. Metadata for 60M documents × 2 KB = 120 GB, plus overhead and replicas: a few hundred gigabytes across a cache cluster, or a smaller cache holding only the most-opened subset.

### Medium: a video platform's first year

A video platform has 1 million uploads a day averaging 6 minutes. The original is kept at 8 Mbps; four renditions total 1.2× the original's size. Viewers watch 200 million hours a day; the average delivered bitrate is 3 Mbps; the CDN hit ratio is 97%.

1. Compute new storage per day and in the first year, before durability overhead.
2. Compute average and peak (factor 2) edge bandwidth, and the origin bandwidth.
3. Which number would you show first to argue for erasure coding, and which for a CDN contract?

> [!HINT] Approach
> 8 Mbps = 1 MB/s = 60 MB/min; 6 minutes = 360 MB; with renditions 2.2 × 360 = 792 MB per upload; about 790 TB a day, about 290 PB a year. 200M hours a day is about 8.3 million concurrent viewers on average; × 3 Mbps = 25 Tbps average, 50 Tbps peak at the edge; the origin sees 3% of that.

### Hard: a logging platform with a budget

An internal logging platform ingests 5 TB a day of JSON logs. Engineers search the last 3 days constantly, the last 30 days during incidents, and older logs only for audits. Compliance requires 1 year of retention. The hot search cluster stores 2 copies and its index adds 50% to the raw size; compressed columnar files in object storage are 15% of the raw size.

1. Design hot, warm and cold tiers with retention days per tier, and compute steady-state storage per tier.
2. Using the illustrative prices from this lesson, estimate monthly storage cost, and compare with keeping 30 days in the hot cluster.
3. A new service doubles log volume overnight. Which tier fills first, and what control would you add so a single service cannot do that again?

> [!HINT] Approach
> Hot: 3 days × 5 TB × 1.5 × 2 = 45 TB. Warm: 27 days × 5 TB × 0.15 ≈ 20 TB, searchable through a slower query engine. Cold: 335 days × 0.75 TB ≈ 250 TB. The hot cluster fills first because it has the least headroom and the most expensive capacity; per-service ingest quotas or sampling of verbose logs at the collector stop one producer from consuming it.

## Quick revision {#quick-revision}

- New data/day = creators × objects/day × bytes per object (+ derivatives). Use creators for storage, readers for bandwidth.
- Video bytes/s = bitrate ÷ 8. 5 Mbps → 37.5 MB/min → 2.25 GB/hour.
- Compound growth: add each year's data with the growth applied; 4%/month ≈ 60%/year.
- Bandwidth = rate × bytes. 1 GB/s = 8 Gbps. Peak rate sizes links; average rate × seconds/month gives billed volume.
- Separate edge, CDN-to-origin, uploads and internal (cross-zone, cross-region) traffic. Origin = edge × (1 − CDN hit ratio).
- Cache ≈ working-set entries × (value + key + overhead) × replicas, with headroom for fragmentation and snapshots.
- Under Zipf access, hit ratio grows roughly logarithmically with cache size; the miss ratio is what the database sees.
- Database row = columns + per-row overhead (PostgreSQL: ~24-byte header + 4-byte pointer) + indexes (often 30–100%).
- Growth estimates should produce a date: when the disk hits ~70%, when the working set exceeds RAM, when write QPS nears the primary's limit.
- Typical relational stack: ×1.2 row overhead, ×1.5 indexes, ×1.2 bloat, ÷0.7 headroom, ×3 nodes ≈ 9× logical.
- Erasure coding RS(k,m) stores (k+m)/k: RS(6,3) = 1.5× vs 3× for triple replication; cheaper storage, costlier repair.
- Steady state with retention = ingest/day × retention days per tier. Tier hot/warm/cold by read frequency; mind minimum durations and retrieval fees.
- Retention has legal minimums and privacy maximums; deletion must reach every tier and backups.

## Key takeaways {#key-takeaways}

- The core storage formula is simple; the estimate is made or broken by derivatives, durability copies, indexes, headroom and growth, which together often multiply raw bytes several times.
- Bandwidth is rate times size: peak rate sizes the pipes, average rate sets the monthly bill, and a CDN changes which of your systems carries the bytes.
- Size caches for the working set and a target miss ratio, not for the whole dataset; skewed access means each extra gigabyte buys less hit ratio than the last.
- A database growth estimate should end in a date, giving time to partition, archive or shard before the disk or memory runs out.
- Retention policy turns unbounded growth into a steady state, and tiering keeps rarely read data on storage priced for rare reads.
- Every storage number should lead to a decision about which technology holds the data and for how long.
