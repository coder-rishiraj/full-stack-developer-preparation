---
summary: A single cache is a building block; a caching strategy is a system-wide plan for which layers hold copies, how each copy is filled, written, invalidated and kept consistent, and what happens when a cache layer fails. This lesson teaches how to choose read and write policies, design invalidation that survives lost messages and races, stack browser, CDN, service and database caches, and keep the system standing when the cache tier is slow, empty or gone.
difficulty: advanced
minutes: 110
objectives:
  - Choose between cache-aside, read-through, write-through, write-around, write-behind and refresh-ahead for a workload, and justify the choice by consistency, latency and failure behaviour
  - Design cache invalidation with TTLs, delete-on-write, change-data-capture events and versioned keys, and bound the worst-case staleness when messages are lost
  - Plan a multi-layer cache (browser, CDN, in-process, distributed, database) with the right HTTP headers and TTLs per layer, and estimate the load that reaches each layer
  - Explain the write races that leave a cache permanently stale and prevent them with delete-after-commit, versioned writes, leases and read-your-writes routing
  - Protect a system from cache failure, stampedes and cold restarts with timeouts, circuit breakers, local fallbacks, request coalescing and database admission limits
---

## Introduction

Adding a cache to one service is easy: put Redis in front of the database, check it before querying, store the result afterwards. [[d5-caching]] teaches that building block in depth: where caches live, cache-aside and its relatives, eviction policies, invalidation basics and stampedes.

This lesson is about what happens when caching becomes a **system-wide strategy**. A real product page is cached in the user's browser, at a Content Delivery Network (CDN) edge, in each application instance's memory, in a shared Redis cluster, and in the database's own buffer pool. A price change has to reach every one of those copies, in the right order, without leaving any of them stale for longer than the business tolerates. The cache tier now carries 95% of the read traffic, which means the database is sized for the 5% that misses, which means a cache outage is a database outage unless you planned for it.

The questions this lesson answers are therefore system questions. For each kind of data, which layers may hold it and for how long? When it changes, how does every copy find out, and what if that message is lost? Which write policy keeps the cache and the database in agreement under concurrent writes? And what does the system do when the cache is slow, cold, or gone?

> [!NOTE] Why caching is called hard
> A well-known quip attributed to Phil Karlton says there are only two hard things in computer science: cache invalidation and naming things. The hard part is not storing copies; it is knowing when a copy is wrong.

## Before you start

- [[d5-caching]] — cache-aside, read-through, write-through, write-behind, eviction, TTL and stampede basics. This lesson builds on them and does not re-derive them.
- [[d5-cdn]] — what an edge cache is and how CDN TTLs and purges work.
- [[d4-eventual-consistency]] and [[d4-session-guarantees]] — the vocabulary for "stale", "read-your-writes" and "monotonic reads".
- [[d4-outbox-cdc]] — reliable events from database changes; used here to drive invalidation.
- [[d4-queueing-saturation]] — why a database pushed past its capacity gets slower for everyone.
- Helpful: [[c4-cache-control]] for HTTP caching headers, and [[c10-cache-aside]] for the Redis mechanics.

## The intuition: copies of a price list

Imagine a shop chain with a head office that sets prices. Every store keeps a printed price list at the till so cashiers do not phone head office for every item; some cashiers also scribble the prices of the ten best-sellers on a sticky note. Customers take photos of the price board on their phones.

When head office changes a price, how do all those copies get updated? Head office could send a fax to every store (an invalidation message), but a fax machine might be out of paper. Stores could reprint the list every morning regardless (a time-to-live). The sticky notes are the most dangerous copy: nobody tracks them. The customers' photos cannot be updated at all; they just get old.

Now the other questions. If the head office's phone line goes down, can stores keep selling using their printed lists? (Serving stale data during an outage.) If every store's list is thrown away at once, can head office handle every cashier in the country phoning in at the same minute? (A cold cache and a stampede.) If two managers at head office change the same price within a second, and the faxes arrive in the wrong order, which price ends up on the till? (A write race.)

Every one of those questions has a direct counterpart in a cached system. The analogy stops at one point: software copies can be updated in microseconds and checked automatically, so the goal is not "never stale" but **stale for a bounded, known and acceptable time, per kind of data**.

## Choosing a strategy: the decisions per kind of data

A caching strategy is not one decision for the whole system. Prices, product descriptions, user profiles, session tokens and stock counts have different tolerances for staleness and different read and write patterns. For each kind of data, decide five things:

| Decision | Options | What drives it |
|---|---|---|
| **Which layers may cache it** | browser, CDN, service memory, distributed cache, none | Is it per-user or shared? Is it sensitive? How stale may it be? |
| **How it gets into the cache (read policy)** | cache-aside, read-through, refresh-ahead | Who should own the loading logic; is the miss latency acceptable? |
| **What happens on write (write policy)** | invalidate (delete), write-through, write-around, write-behind | Read-after-write needs, write volume, durability |
| **How copies learn of changes** | TTL only, delete-on-write, change events, versioned keys, purge by tag | Staleness budget and how many copies exist |
| **What happens when the cache fails** | bypass to source, serve stale, degrade, shed | Source capacity versus normal miss rate |

### The read and write policies at a glance

These are taught with code in [[d5-caching]]; here they are compared as system choices.

| Policy | How it works | Consistency after a write | Write latency | Risk | Choose this when... |
|---|---|---|---|---|---|
| **Cache-aside** (lazy loading) | App checks cache; on miss reads the database and fills the cache | Stale until invalidation or TTL | Unchanged (write goes to DB) | Race between fill and write (see below) | Default for read-heavy data; app controls everything |
| **Read-through** | Cache library or proxy loads from the database on miss | Same as cache-aside | Unchanged | Same; loader logic hidden in the cache layer | You want one shared loader for many callers |
| **Write-through** | Every write updates the database and the cache together, synchronously | Fresh for reads through this cache | Higher (two writes) | Caches data that may never be read; partial failure between the two writes | Data that is read soon after it is written |
| **Write-around** (invalidate on write) | Write goes to the database; the cache entry is deleted | Next read reloads fresh | Unchanged | Next read is a miss | Most mutable data; simplest correct choice |
| **Write-behind** (write-back) | Write goes to the cache; flushed to the database later | Fresh in cache; database lags | Lowest | Data loss if the cache dies before flushing | Very high write rates where some loss or delay is tolerable (counters, telemetry) |
| **Refresh-ahead** | Entries refreshed in the background before they expire | Bounded by refresh interval | Unchanged | Refreshes data nobody reads | Hot keys where a miss is expensive |

### Hands-on: three write policies on one workload

The model below runs 2,050 operations (30% writes) over 50 keys, half the traffic on five hot keys, against three write policies. Write-behind flushes dirty keys every 100 operations, and the cache process crashes after the last operation.

```js title="write-policies.js"
// Three write policies on the same workload: 2,050 operations on 50 keys, 30% writes.
// Keys 0-4 are hot (half of all traffic). The cache process crashes at the end.
let seed = 42;
const rand = () => ((seed = (seed * 1103515245 + 12345) % 2 ** 31) / 2 ** 31);
const ops = Array.from({ length: 2050 }, () => ({
  write: rand() < 0.3,
  key: rand() < 0.5 ? Math.floor(rand() * 5) : 5 + Math.floor(rand() * 45),
}));

function run(policy) {
  const db = new Map(), cache = new Map(), dirty = new Set();
  let dbWrites = 0, dbReads = 0, cacheMisses = 0, version = 0;
  for (const [i, op] of ops.entries()) {
    if (op.write) {
      version++;
      if (policy === 'write-around') { db.set(op.key, version); dbWrites++; cache.delete(op.key); }
      if (policy === 'write-through') { db.set(op.key, version); dbWrites++; cache.set(op.key, version); }
      if (policy === 'write-back') { cache.set(op.key, version); dirty.add(op.key); }
    } else if (!cache.has(op.key)) {
      cacheMisses++; dbReads++;
      cache.set(op.key, db.get(op.key));
    }
    // write-back flushes dirty keys every 100 operations: many writes to a hot key become one
    if (policy === 'write-back' && i % 100 === 99) {
      for (const k of dirty) { db.set(k, cache.get(k)); dbWrites++; }
      dirty.clear();
    }
  }
  // crash: the cache's memory is gone; whatever the DB lacks is lost
  const lostKeys = policy === 'write-back' ? dirty.size : 0;
  return { dbWrites, dbReads, cacheMisses, lostKeys };
}

for (const p of ['write-around', 'write-through', 'write-back']) console.log(p.padEnd(13), run(p));
console.log('writes in workload:', ops.filter((o) => o.write).length);
```

```output
write-around  { dbWrites: 660, dbReads: 472, cacheMisses: 472, lostKeys: 0 }
write-through { dbWrites: 660, dbReads: 33, cacheMisses: 33, lostKeys: 0 }
write-back    { dbWrites: 375, dbReads: 33, cacheMisses: 33, lostKeys: 13 }
writes in workload: 660
```

Read the three rows as three trade-offs. **Write-around** sends every write to the database and deletes the entry, so the next read of that key misses: 472 database reads, fourteen times more than the others, because with 30% writes the hot keys are invalidated constantly. **Write-through** keeps the cache warm after every write, so misses drop to 33 (only keys never written or read before); it costs nothing extra in database writes here, but in a real system it doubles the write path and fills the cache with values that may never be read (this model has no memory limit). **Write-behind** coalesces repeated writes to hot keys into one flush per interval, cutting database writes from 660 to 375, and then loses 13 keys' latest values in the crash. The right choice depends on what you are optimising: read load (write-through), write load (write-behind, if loss is tolerable), or simplicity and freshness (write-around).

## Cache invalidation {#d7-cache-invalidation}

**Cache invalidation** is how cached copies stop being served after the source data changes: either the copy is removed or replaced, or it is marked so readers know to fetch a fresh one. Every cached value is a bet that the source has not changed since it was copied; invalidation is how you cut the bet short when it has.

There are five mechanisms. Real systems combine them, because each covers a weakness of another.

### 1. Time to live (TTL)

Every entry gets an expiry time; after it, the entry is treated as missing. TTL needs no coordination with writers and guarantees an upper bound on staleness: a value can never be older than its TTL plus the time it took to load. It is the **safety net** that catches every other mechanism's failures. Its weakness is that it is blind: a 5-minute TTL serves a changed price for up to 5 minutes, and a TTL short enough to be "fresh" turns into a high miss rate.

### 2. Delete on write (explicit invalidation)

When the application changes data, it deletes the cache key after the database transaction commits. The next reader misses and loads the new value. Deleting is preferred over writing the new value into the cache, because a delete cannot leave a wrong value behind if two writes race (shown in the consistency section). The weakness is reach: the writer must know every key that depends on the changed row (the product page, the category listing, the search result, the "related products" widget), and must reach every layer that holds them.

### 3. Change events (invalidation by data change)

Instead of every writer remembering to delete keys, invalidation is driven by the database's own record of changes. Either the writer publishes an event through an outbox in the same transaction, or a change-data-capture (CDC) process tails the database's replication log ([[d4-outbox-cdc]]) and emits a change for every committed row. An invalidation service consumes those changes and deletes the affected keys in every cache layer, including the in-process caches of every application instance.

```mermaid title="CDC-driven invalidation across layers"
flowchart LR
  W["writer service"] -->|"UPDATE ... COMMIT"| DB[("database")]
  DB -->|"replication log"| CDC["CDC reader"]
  CDC -->|"row changed: product 42"| Bus[["invalidation topic"]]
  Bus --> Inv["invalidator"]
  Inv -->|"DEL product:42"| Redis[("Redis cluster")]
  Inv -->|"purge tag product-42"| CDN["CDN"]
  Bus --> App1["app instance 1<br/>local cache"]
  Bus --> App2["app instance 2<br/>local cache"]
```

What to notice: invalidation starts from the committed change in the database, not from application code, so a writer that forgets to invalidate (a migration script, an admin tool, another service) is still covered. Every layer receives the same change.

Because the events come from committed changes, they never fire for rolled-back transactions and never fire before the commit. Facebook's 2013 paper on scaling memcache describes this design: a daemon reads the database's commit log and broadcasts deletes to cache servers in every region.

### 4. Versioned keys

Put a version in the key itself: `product:42:v17`. The current version number lives somewhere small and authoritative (a column in the row, or a tiny "version" key). A write bumps the version; readers build the key from the current version, so they never even look at the old entry, which expires unnoticed. Versioned keys make invalidation of **groups** cheap: give a whole category a version (`category:shoes:v8`), include it in every key for listings in that category, and a single increment retires thousands of entries at once. The cost is one extra lookup for the version and memory held by orphaned old versions until their TTL expires.

### 5. Purge by tag

CDNs and some caches let you attach **tags** (also called surrogate keys or cache tags) to stored responses: a product page carries tags `product-42`, `brand-acme`, `category-shoes`. A purge request for `product-42` removes every response tagged with it, wherever it is cached. This solves the reach problem at the edge, where you cannot list every URL that includes a product. Availability of tag purging varies by CDN and plan; purges also take time to propagate (typically seconds) and providers rate-limit them.

### Hands-on: how long do readers see an old price?

The simulation reads one product once a second for ten minutes. The price changes three times, and one of the three invalidation messages is lost. It compares TTL-only, delete-on-write alone, and delete-on-write with a TTL as a safety net.

```js title="invalidation-window.js"
// How long do readers see an old price? One product, read once per second for 10 minutes.
// The price changes at t=100, 250 and 400. Invalidation messages arrive 1 s after a write,
// except the one for t=250, which is lost (a crashed consumer, a dropped message).
const writes = [100, 250, 400];
const lost = new Set([250]);

function simulate({ ttl, invalidate }) {
  let dbVersion = 0, cached = null; // cached = { version, expiresAt }
  const pending = []; // invalidations in flight: time they land
  let staleReads = 0, longest = 0, staleSince = null;
  for (let t = 0; t < 600; t++) {
    if (writes.includes(t)) {
      dbVersion++;
      if (invalidate && !lost.has(t)) pending.push(t + 1);
    }
    while (pending.length && pending[0] <= t) { pending.shift(); cached = null; }
    if (cached && ttl && t >= cached.expiresAt) cached = null;
    if (!cached) cached = { version: dbVersion, expiresAt: t + ttl };
    if (cached.version !== dbVersion) {
      staleReads++;
      staleSince ??= t;
      longest = Math.max(longest, t - staleSince + 1);
    } else staleSince = null;
  }
  return { staleReads, longestStaleSeconds: longest };
}

console.log('TTL 300 s only        ', simulate({ ttl: 300, invalidate: false }));
console.log('TTL 30 s only         ', simulate({ ttl: 30, invalidate: false }));
console.log('delete on write, no TTL', simulate({ ttl: 0, invalidate: true }));
console.log('delete on write + 300 s', simulate({ ttl: 300, invalidate: true }));
console.log('delete on write + 30 s ', simulate({ ttl: 30, invalidate: true }));
```

```output
TTL 300 s only         { staleReads: 400, longestStaleSeconds: 200 }
TTL 30 s only          { staleReads: 60, longestStaleSeconds: 20 }
delete on write, no TTL { staleReads: 152, longestStaleSeconds: 151 }
delete on write + 300 s { staleReads: 152, longestStaleSeconds: 151 }
delete on write + 30 s  { staleReads: 3, longestStaleSeconds: 1 }
```

Four lessons from five lines:

1. **TTL alone trades staleness for misses.** A 300-second TTL served the old price for 400 of 600 reads. A 30-second TTL cut that to 60, at the cost of ten times as many reloads.
2. **Delete-on-write alone is excellent until a message is lost.** When the `t=250` delete vanished, the stale value survived for 151 seconds, until the next successful invalidation happened to clear it. With no later write it would have stayed forever.
3. **A TTL longer than the gap between writes is no safety net.** With a 300-second TTL the lost message still caused 151 stale seconds: the entry had been refilled at `t=101` and would not expire until `t=401`.
4. **Delete-on-write plus a short TTL** gives the best of both: normal staleness is the invalidation delay (1 second here), and the worst case after a lost message is bounded by the TTL. That pairing is the standard recommendation.

### Worked estimate: invalidation fan-out

A catalogue receives 1,000 product updates per second at peak. Each update must invalidate the product's key in Redis, in the local caches of 60 application instances, and on the CDN.

- **Redis deletes:** 1,000 per second, trivial for a Redis cluster (one node handles on the order of 100,000 simple operations per second).
- **Local-cache messages:** if every instance receives every invalidation, that is 1,000 × 60 = **60,000 messages per second** delivered across the fleet. Each instance processes 1,000 per second, which is fine; the broker's fan-out is what you size. If updates grow to 10,000 per second, the fleet receives 600,000 messages per second, and local caching for this data starts to cost more than it saves. Options: shorter local TTLs with no messages, or only caching rarely changing data locally.
- **CDN purges:** 1,000 per second exceeds what most CDN purge APIs accept. Batch purges by tag every few seconds, or set a short CDN TTL for prices and purge only on large changes.

The general rule: invalidation cost grows with **writes × copies**. The more layers and instances hold a value, the more expensive each write becomes.

> [!MISTAKE] Deleting before the commit
> If you delete the cache key and *then* commit the database transaction, a reader can slip in between: it misses, reads the database (which still has the old value, because the transaction has not committed), and refills the cache with the old value. That stale entry then lives until its TTL. Always invalidate after the commit, or drive invalidation from committed changes (CDC or outbox).

```quiz
Q: A product price is cached in Redis with a 24-hour TTL, and the price service deletes the key after each update. One day a deployment of the price service's consumer silently drops messages for 20 minutes. What is the worst-case staleness for a price changed during that window, and what is the cheapest fix?
- [ ] 20 minutes; nothing needs fixing because the consumer recovered
- [x] Up to 24 hours (until the TTL expires or the next successful update); shorten the TTL to the staleness the business accepts, such as 5 minutes, as a safety net
- [ ] Zero, because Redis replicates deletes to replicas
- [ ] Up to 24 hours; fix by switching from delete-on-write to write-through
> A lost delete leaves the old value in place until something else removes it: the TTL, or a later update whose delete succeeds. With a 24-hour TTL that can be a day. The TTL is the only mechanism that bounds staleness when invalidation messages are lost, so set it to the longest staleness the business can tolerate. Write-through has the same dependency on the message being delivered; replication copies the deletes that happen, not the ones that never happened.
```

## Browser, CDN, service & database caches {#d7-multi-layer-cache}

A request for a product page can be answered by up to five caches before it reaches the database's disks. A **multi-layer cache** is that stack of caches on one request path, each closer to the user and smaller than the one behind it. Designing it means choosing, per kind of data, which layers may keep it and for how long, so that the cheapest layer answers most requests without any layer serving data that is too old or that belongs to someone else.

```mermaid title="Cache layers on one read path"
flowchart LR
  B["browser cache<br/>per user"] --> CDN["CDN edge<br/>shared, per region"]
  CDN --> LB["load balancer"]
  LB --> L1["in-process cache<br/>per instance"]
  L1 --> L2["distributed cache<br/>Redis or Memcached"]
  L2 --> DB[("database<br/>buffer pool and replicas")]
```

What to notice: each layer to the left is closer to the user, faster and cheaper per request, but holds less, is shared among fewer people (or more, for the CDN), and is harder to invalidate.

### Layer by layer

| Layer | Typical hit latency | Shared by | Invalidation | Good for | Never put here |
|---|---|---|---|---|---|
| **Browser** (HTTP cache) | 0 ms (no request) | One user | Cannot purge; only expiry or a new URL | Static assets with versioned URLs, per-user data with short `max-age` | Anything that must change instantly |
| **CDN edge** | 5-30 ms (nearby edge) | All users in a region | Purge by URL or tag; TTL | Public pages, images, API responses identical for many users | Per-user or authorised data without careful keying |
| **In-process** (L1) | Under 1 µs to a few µs | One app instance | TTL; broadcast messages | Small, hot, rarely changing data (config, feature flags, top products) | Large or fast-changing data |
| **Distributed** (L2) | About 0.2-1 ms in one data centre | All app instances | Delete, version, TTL | Computed objects, sessions, query results | Data that must never be stale (balances) unless versioned |
| **Database** caches | Buffer pool: memory speed inside the DB | All queries | Automatic | Hot rows and index pages | (Not under your control directly) |

Latencies are typical orders of magnitude and vary with hardware and distance.

### HTTP caching: controlling the browser and the CDN

The browser and CDN layers are controlled through HTTP response headers, mainly `Cache-Control`. The directives you need:

- `max-age=N` — any cache may reuse the response for N seconds.
- `s-maxage=N` — overrides `max-age` for **shared** caches (CDNs and proxies), so you can let the CDN keep a page for 5 minutes while browsers keep it for 30 seconds.
- `public` / `private` — `private` forbids shared caches from storing the response; use it for anything specific to the logged-in user.
- `no-cache` — caches may store the response but must **revalidate** with the origin before each reuse. Despite the name, it does not forbid storing.
- `no-store` — do not store at all. Use for sensitive data (bank statements, tokens).
- `stale-while-revalidate=N` — after expiry, a cache may serve the stale response for up to N more seconds while it fetches a fresh one in the background (defined in RFC 5861; supported by modern browsers and most CDNs).
- `stale-if-error=N` — a cache may serve a stale response for up to N seconds if the origin returns an error (also RFC 5861; support varies by CDN).
- `immutable` — the response will never change at this URL; browsers skip revalidation even on reload.

**Validators** make revalidation cheap: the origin sends an `ETag` (a version identifier) or `Last-Modified`; on revalidation the cache sends `If-None-Match` with the ETag, and if nothing changed the origin replies `304 Not Modified` with no body.

The most effective pattern for static assets is **versioned URLs**: build tools put a content hash in the file name (`app.3f9a1c.js`) and serve it with `Cache-Control: public, max-age=31536000, immutable`. The file is cached for a year by every layer; when the content changes, the HTML references a new file name, so there is nothing to invalidate. The HTML page itself gets a short TTL or `no-cache`.

```http
# A versioned static asset: cache everywhere for a year, never revalidate.
Cache-Control: public, max-age=31536000, immutable

# A public product page: browsers 60 s, CDN 5 min, serve stale briefly while refreshing.
Cache-Control: public, max-age=60, s-maxage=300, stale-while-revalidate=30
ETag: "p42-v17"

# A logged-in user's account page: browser only, always revalidate.
Cache-Control: private, no-cache

# A statement with financial data: never store.
Cache-Control: no-store
```

### Hands-on: how much load reaches each layer

Each layer's hit ratio applies only to what reaches it, so layers multiply. The model below follows 100,000 page requests per second through four cache layers with typical hit ratios, then repeats the calculation after a full CDN purge, and after a purge combined with an empty Redis.

```js title="layer-load.js"
// Requests per second reaching each layer of a product-page read path.
// Each layer answers its hit ratio of what reaches it and passes the rest down.
function flow(totalRps, layers) {
  let rps = totalRps;
  const rows = [];
  for (const [name, hit] of layers) {
    rows.push(`${name.padEnd(14)} receives ${String(Math.round(rps)).padStart(7)} rps`);
    rps *= 1 - hit;
  }
  rows.push(`${'database'.padEnd(14)} receives ${String(Math.round(rps)).padStart(7)} rps`);
  return rows.join('\n');
}

const normal = [
  ['browser', 0.4],
  ['CDN', 0.85],
  ['in-process', 0.5],
  ['Redis', 0.9],
];
console.log('normal day, 100,000 page requests/s\n' + flow(100_000, normal));

// A full CDN purge: for a few minutes the CDN hit ratio collapses to 0.
const purged = normal.map(([n, h]) => [n, n === 'CDN' ? 0 : h]);
console.log('\nright after a full CDN purge\n' + flow(100_000, purged));

// Redis cluster down as well (worst case: a deploy that also flushed the cache).
const bothCold = purged.map(([n, h]) => [n, n === 'Redis' ? 0 : h]);
console.log('\nCDN purged and Redis empty\n' + flow(100_000, bothCold));
```

```output
normal day, 100,000 page requests/s
browser        receives  100000 rps
CDN            receives   60000 rps
in-process     receives    9000 rps
Redis          receives    4500 rps
database       receives     450 rps

right after a full CDN purge
browser        receives  100000 rps
CDN            receives   60000 rps
in-process     receives   60000 rps
Redis          receives   30000 rps
database       receives    3000 rps

CDN purged and Redis empty
browser        receives  100000 rps
CDN            receives   60000 rps
in-process     receives   60000 rps
Redis          receives   30000 rps
database       receives   30000 rps
```

On a normal day the database sees 450 requests per second, less than half a percent of user traffic. That is the whole point of layering, and also its danger. A full CDN purge multiplies origin traffic by 6.7 (9,000 → 60,000 at the app tier) and database traffic by the same factor (450 → 3,000). If Redis is also empty, the database receives 30,000 requests per second, about 67 times normal. A database sized for 450 cannot absorb that. Three design rules follow:

1. **Size every layer for the failure of the layer in front of it**, or have a plan (admission limits, stale serving) for when it fails. The failure section below covers the plan.
2. **Avoid global purges.** Purge by tag or URL; never "purge everything" during peak hours.
3. **Never couple the failure of two layers**: a deployment that changes key formats (making every Redis key unreachable) should not ship together with a CDN configuration change.

### What may go where: keying and privacy

Shared caches serve one stored response to many users, so a response must be cached under a key that includes everything that changes it. The HTTP `Vary` header tells caches which request headers are part of the key (`Vary: Accept-Encoding` stores separate compressed and uncompressed copies). Caching a response that depends on a cookie or an `Authorization` header in a shared cache, without that header in the key, can show one user's data to another. Default rule: per-user responses are `private`; if you need edge caching for logged-in pages, cache the shared parts (product data) at the edge and fetch the personal parts (cart count, name) separately. See [[c4-cache-privacy]].

### Sizing the in-process and distributed layers

Worked example. A catalogue has 2 million products; the average cached product object is 4 KB serialised. Popularity is highly skewed: the top 20% of products receive about 90% of views (an assumption you should check against real access logs).

- **Distributed cache for the hot set:** 20% × 2,000,000 = 400,000 products × 4 KB = 1.6 GB. Add about 50% for key overhead, allocator fragmentation and growth: about 2.4 GB, plus replicas. A small Redis cluster holds it easily; caching all 2 million (8 GB of data, about 12 GB with overhead) is also affordable and removes most misses on the long tail.
- **In-process cache:** each instance has, say, 512 MB to spare. The top 1% of products (20,000 × 4 KB = 80 MB) fits comfortably and might catch half of all lookups. Caching more locally would multiply memory across 60 instances (60 × 512 MB = 30 GB fleet-wide) and multiply invalidation messages, for little extra hit ratio.

```quiz
Q: A team caches the API response for `GET /me/orders` at the CDN with `Cache-Control: public, max-age=60` to reduce load. What is the problem?
- [ ] The TTL is too short to help
- [ ] CDNs cannot cache JSON
- [x] The response is per-user but marked public, so the CDN can serve one user's orders to another user requesting the same URL
- [ ] The response must include an ETag to be cacheable
> `/me/orders` has the same URL for every user, and the user's identity is in a cookie or token. Marked `public`, a shared cache may store the first user's response under that URL and return it to everyone. Per-user responses must be `private` (browser cache only) or, if edge caching is essential, keyed on the user, which removes most of the benefit. JSON is cacheable, a 60-second TTL can help, and ETags are optional validators.
```

## Cache consistency & write policies {#d7-cache-consistency}

**Cache consistency** is the degree to which what readers get from a cache matches the source of truth. A cache is a copy, so it is never strongly consistent with the database for free; the question is what guarantees you give and how you keep them under concurrent reads and writes. In practice you aim for one of these, per kind of data:

| Guarantee | Meaning | Typical data |
|---|---|---|
| **Bounded staleness** | A value is never older than T seconds | Product descriptions, recommendation lists |
| **Eventual consistency** | All copies converge after writes stop; no bound | Counters, analytics, view counts |
| **Read-your-writes** | A user always sees their own updates immediately | Profile edits, settings, posts |
| **Monotonic reads** | A user never sees a value older than one they already saw | Feeds, order status |
| **Strong** | Every read sees the latest committed write | Balances, stock for the last item; usually means "do not cache" or verify against the source |

### The races that leave a cache stale for good

Staleness for a few seconds is normal. The dangerous bugs are races that leave a stale value in the cache **with nothing scheduled to remove it** (other than the TTL, if you set one). Three classic races:

**Race 1: two writers updating the cache.** Writers A and B both update the database and then write their new value into the cache (set-on-write). If A's database write happens first but its cache write arrives last, the cache ends up with A's older value while the database has B's newer one.

**Race 2: a slow reader and a writer (cache-aside fill race).** Reader R misses and reads the old value from the database. Before R writes it into the cache, writer W updates the database and deletes the cache key. Then R's delayed fill puts the old value into the cache. Delete-on-write does not save you here, because the delete happened *before* the stale fill. ([[d5-caching]] simulates this race and shows the lease-based fix.)

**Race 3: replica lag.** The writer updates the primary and deletes the cache key; a reader misses and loads from a read replica that has not yet applied the write; it caches the old value. The cache now holds a value older than the database's primary, with no further delete coming.

### Hands-on: set, delete or versioned set

The simulation replays race 1: two concurrent price updates, with A's cache step delayed until after B's.

```js title="write-race.js"
// Two requests update the same price at nearly the same time. Each one writes the
// database, then updates the cache. The network delays B's database write and A's cache
// write, so the steps interleave as shown. What does the cache hold at the end?
const schedule = [
  ['A', 'db'],     // A writes price = 10 (version 1)
  ['B', 'db'],     // B writes price = 12 (version 2): the database is now correct
  ['B', 'cache'],
  ['A', 'cache'],  // A's cache step arrives last
];
const updates = { A: 10, B: 12 };

function run(policy) {
  const db = { price: 5, version: 0 };
  let cache = { price: 5, version: 0 };
  const seen = {}; // what each request wrote to the database
  for (const [who, step] of schedule) {
    if (step === 'db') {
      db.price = updates[who]; db.version++;
      seen[who] = { price: db.price, version: db.version };
    } else if (policy === 'set') {
      cache = seen[who];                          // overwrite blindly
    } else if (policy === 'delete') {
      cache = null;                               // next reader reloads from the database
    } else if (policy === 'versioned set') {
      if (!cache || seen[who].version > cache.version) cache = seen[who]; // newer wins
    }
  }
  const read = cache ?? { ...db }; // a later reader: a miss reloads from the database
  return `cache ${read.price}, db ${db.price} -> ${read.price === db.price ? 'consistent' : 'STALE'}`;
}

for (const p of ['set', 'delete', 'versioned set']) console.log(p.padEnd(14), run(p));
```

```output
set            cache 10, db 12 -> STALE
delete         cache 12, db 12 -> consistent
versioned set  cache 12, db 12 -> consistent
```

Blind set leaves the cache at 10 while the database says 12, and nothing will correct it until the TTL. Delete is immune to this race because deletes commute: two deletes in any order leave the same empty entry, and the next reader loads whatever the database has. A **versioned set** (compare-and-set on a version number that the database assigns, such as a row version column or an update timestamp from the primary) is also safe, because an older version can never overwrite a newer one. In Redis this check is done atomically in a Lua script or with `WATCH`/`MULTI`; Memcached offers compare-and-swap (`cas`) tokens.

### Fixes, by race

| Race | Fix | How it works |
|---|---|---|
| Two writers setting the cache | Delete instead of set; or versioned set | Deletes commute; versions only move forward |
| Slow reader fill after a delete | **Leases** (fill tokens) | On miss the cache hands out a token; a delete invalidates outstanding tokens, so the late fill is rejected. Facebook's memcache paper describes this |
| Slow reader fill after a delete | **Delayed double delete** | Delete after commit, then delete again a short time later (longer than a typical read-and-fill), catching most late fills. Cheap, probabilistic |
| Replica lag | Read from the primary on a miss shortly after a write; or include a version and reject older | Ensures fills never come from a replica that is behind the delete |
| Any of the above | Short TTL | Bounds the damage of any race you did not prevent |

### Read-your-writes with a cache

A user edits their display name and reloads the page. With cache-aside and asynchronous invalidation, they may see the old name for a second, which feels like the save failed. Options, from simplest:

1. **Write-through for the writer's own view.** After the database commit, the request that made the change writes the new value into the cache (with a version check) before returning. Other users may still see the old value briefly; the writer never does.
2. **Session pinning.** For a short window after a write (say 10 seconds), route that user's reads for that object past the cache to the primary. Store the "last write time" in the session.
3. **Version tokens.** Return the new version to the client; the client sends it with the next read; the server serves from cache only if the cached version is at least that new.

These are the same session guarantees taught in [[d4-session-guarantees]], applied to a cache instead of a replica.

### Data that should not be cached (or only with verification)

Some data needs strong consistency: account balances, the last unit of stock in a flash sale, permission revocations. Caching these is possible only if the cache is never the final authority. For example, show a cached stock count on the product page ("only 3 left") but check and decrement stock in the database inside the purchase transaction; cache a user's permissions for 30 seconds, but make revocation of an admin role delete that key synchronously and accept that the worst case is 30 seconds of access. State the bound explicitly, because a security reviewer will ask.

```quiz
Q: A service uses cache-aside with delete-on-write. Reads on a miss go to a read replica that typically lags the primary by 200 ms. Users occasionally see a profile change revert to the old value for the full 10-minute TTL. Which change addresses the cause?
- [ ] Switch from delete-on-write to set-on-write
- [ ] Increase the TTL so misses happen less often
- [x] On a miss shortly after a write (or always for this data), load from the primary, or reject fills whose version is older than the latest written version
- [ ] Add a second Redis replica
> The delete happens, then a reader misses and loads from a replica that has not yet applied the write, and caches the old value with a fresh 10-minute TTL. Loading fills from the primary, or comparing versions so stale fills are rejected, removes the race. Set-on-write introduces the two-writer race. A longer TTL makes the stale value last longer. More Redis replicas do not change where the stale value came from.
```

## Cache failure, stampede & bypass {#d7-cache-failure}

**Cache failure** covers everything that makes the cache stop doing its job: a cache node crashing, the whole cluster becoming unreachable, the cache becoming slow, the cache restarting empty, or a hot key expiring while thousands of requests want it. The common thread is that the system has been sized on the assumption that most reads never reach the database. When that assumption breaks, the database receives a multiple of its normal load, and a cache incident turns into a full outage unless you have planned the **bypass**: what reads do when the cache cannot answer.

### Four kinds of failure

| Failure | What happens | Primary defence |
|---|---|---|
| **Node loss** | Keys on that node miss; with client-side consistent hashing, about 1/N of keys move to other nodes and miss once | Replicas per shard; consistent hashing so only that share moves ([[d4-consistent-hashing]]) |
| **Cluster unreachable** | Every read misses; all load falls on the database | Circuit breaker, local fallback, database admission limit, serve stale, degrade |
| **Cache slow** | Calls take hundreds of ms or hang; request threads pile up waiting | Short timeouts (a few ms above normal p99), breaker, treat slow as down |
| **Cold restart or mass expiry** | Hit ratio near zero until refilled; stampedes on hot keys | Warming, request coalescing, staggered restarts, jittered TTLs ([[d5-cache-stampede]], [[d5-cold-warm-cache]]) |

A slow cache is often worse than a dead one. A dead cache fails fast; a slow one holds every request thread for the full timeout, so the application runs out of threads even though the database is idle.

### Hands-on: three ways to survive a cache outage

The model below has 40 application nodes serving 50,000 reads per second, normally with a 95% cache hit ratio, so the database (with a safe limit of 6,000 queries per second) sees 2,500. It compares what happens when the shared cache tier fails under three designs.

```js title="cache-outage.js"
// The shared cache tier fails while 40 app nodes serve 50,000 reads/s.
// Normally 95% are cache hits, so the database (safe limit 6,000 queries/s) sees 2,500.
// Each node has 200 request threads. Design 3 adds a small in-process copy of the
// hottest keys on each node (an L1) that answers 60% of reads, even when stale.
const RPS = 50_000, NODES = 40, THREADS = 200, DB_SAFE = 6_000, L1_HIT = 0.6;

function report(name, { served, dbQps, note }) {
  const pct = ((served / RPS) * 100).toFixed(0);
  console.log(`${name.padEnd(30)} served ${String(Math.round(served)).padStart(6)}/s (${pct}%)` +
    `  db asked ${String(Math.round(dbQps)).padStart(6)}/s  ${note}`);
}

// 1. Cache is unreachable and every miss falls through to the database.
{
  const dbQps = RPS;
  // Past its safe limit the database queues; optimistically assume it still completes
  // its safe limit (real databases often do worse as contention grows).
  report('bypass everything', { served: DB_SAFE, dbQps, note: 'db overloaded, rest time out' });
}
// 2. Cache is slow (2 s per call) instead of down, and the client has no short timeout.
{
  // Little's law: completions/s = threads in use / time each request holds a thread.
  const served = (NODES * THREADS) / 2.0;
  report('slow cache, no timeout', { served, dbQps: 0, note: 'threads stuck waiting on cache' });
}
// 3. 20 ms cache timeout + circuit breaker, L1 answers what it can,
//    and a per-node limiter caps database queries at the safe total.
{
  const fromL1 = RPS * L1_HIT;
  const wantDb = RPS - fromL1;
  const dbQps = Math.min(wantDb, DB_SAFE);
  report('breaker + L1 + db limiter', {
    served: fromL1 + dbQps, dbQps,
    note: `${Math.round(wantDb - dbQps)}/s get a degraded reply`,
  });
}
```

```output
bypass everything              served   6000/s (12%)  db asked  50000/s  db overloaded, rest time out
slow cache, no timeout         served   4000/s (8%)  db asked      0/s  threads stuck waiting on cache
breaker + L1 + db limiter      served  36000/s (72%)  db asked   6000/s  14000/s get a degraded reply
```

**Bypass everything** sends 50,000 queries per second at a database that can safely take 6,000. Even under the generous assumption that it keeps completing 6,000, users get 12% success, and in practice an overloaded database often completes far fewer as lock contention, connection exhaustion and timeouts compound ([[d7-overload-control]]). **The slow cache** is worse: with 8,000 threads each held for 2 seconds, Little's law ([[d4-queueing-saturation]]) caps throughput at 4,000 requests per second, and the database sits idle. **The planned bypass** keeps 72% of requests fully served and gives the remaining 28% a fast degraded answer (a cached-elsewhere version, a placeholder, or a 503 with `Retry-After`), while the database stays at its safe limit.

### The bypass plan, step by step

1. **Timeouts on every cache call**, set just above the cache's normal p99 (often 5-50 ms for an in-region Redis). A cache call that takes longer is treated as a miss.
2. **A circuit breaker around the cache client** ([[d7-circuit-breakers]]). After a burst of timeouts or errors, stop calling the cache for a cool-down period and probe occasionally. This removes the per-request timeout cost entirely while the cache is down.
3. **A local fallback.** A small in-process cache of the hottest keys, kept even past expiry, can answer a large share of reads during an outage. Serving a slightly stale product description is far better than an error.
4. **Admission control in front of the database.** Cap concurrent database queries per instance so the total stays below the database's safe limit (for example 6,000 queries per second ÷ 40 instances = 150 per instance; with 5 ms queries, Little's law gives about 150 × 0.005 ≈ 1 concurrent query per instance on average, so a cap of a few concurrent queries per instance with a short wait queue). Requests that cannot be admitted fail fast. See [[d7-bounded-queues]].
5. **Request coalescing.** Concurrent misses for the same key in one instance share one database query (single-flight). Across 40 instances, a hot key can still cause 40 queries per refresh; that is acceptable, while 4,000 is not.
6. **Degrade explicitly.** Decide per endpoint what a degraded answer looks like: product page without the "customers also bought" widget, search results without personalisation, a static fallback page.
7. **Recover carefully.** When the cache returns empty, a sudden switch from "breaker open" to "all traffic to the cache" sends a wave of misses to the database. Let the breaker close gradually (half-open probing with a rising share of traffic) and rely on coalescing while the cache warms.

> [!IMPORTANT] Fail open or fail closed?
> Bypassing a failed cache is **failing open**: you keep serving by going to the source. That is right for read caches. For a cache that enforces something (rate-limit counters, session revocation lists, idempotency keys), failing open can admit abuse or duplicate payments. Decide per use, write it down, and test it.

### Stampedes at system scale

A **cache stampede** (or thundering herd) is many concurrent requests missing the same key at once and all rebuilding it. [[d5-cache-stampede]] simulates the per-key defences: single-flight, stale-while-revalidate, probabilistic early refresh, and TTL jitter. At system scale three extra patterns cause stampedes:

- **Synchronised expiry.** A bulk job loads 100,000 keys at midnight with the same 1-hour TTL; at 01:00 they all expire together. Add random jitter to TTLs (for example ±10%).
- **Deploys that change key formats.** Version 2 of a service uses `product:v2:42` instead of `product:42`; every instance that deploys starts with a 0% hit ratio. Roll out gradually, or pre-warm new keys before switching reads.
- **Mass purges** at the CDN or cache, as in the layer-load model above. Purge narrowly.

### Penetration and hot keys

Two more failure patterns come from traffic shape rather than outages:

- **Cache penetration** is repeated requests for keys that do not exist (`/product/99999999`), each missing the cache and hitting the database. Cache the "not found" result briefly (a negative cache entry with a short TTL), and for high-volume cases use a Bloom filter of existing IDs to reject impossible keys before the database ([[d5-bloom-filter]]).
- **Hot keys** are single keys so popular that the one cache shard holding them saturates (a celebrity's profile, a viral product). Defences: an in-process L1 for the hottest keys, replicating the key under several names (`hot:42:1` to `hot:42:8`) and reading a random one, or reading hot keys from replicas.

### Failure walkthroughs

**One Redis shard primary dies.**

1. The cluster detects the failure (Redis Cluster or Sentinel, typically within seconds, depending on configured timeouts) and promotes a replica.
2. During detection, requests for keys on that shard time out or error; the client's short timeout turns them into misses, and the database briefly receives that shard's share of misses (about 1/N of normal cache traffic).
3. Writes acknowledged by the old primary but not yet replicated are lost (Redis replication is asynchronous). For a cache, that means a few deleted keys may reappear with old values: another reason for TTLs.
4. After promotion, traffic returns to normal. The client must refresh its cluster topology.

**The whole cache cluster is unreachable for 10 minutes.**

1. Cache calls time out; breakers open on every instance within seconds.
2. Reads use the L1 fallback; misses beyond it pass through the database admission limit; the rest get degraded responses.
3. Writes still go to the database; invalidation messages for the cache fail or queue. When the cache returns, it may hold values that were changed during the outage. Options: flush the cache on recovery (and accept a warming period), or rely on short TTLs. If the outage outlasted the TTL, entries have already expired.
4. Breakers move to half-open; traffic shifts back gradually; hit ratio recovers as the cache warms.

**A deploy flushes the cache during peak.**

1. Hit ratio drops from 95% to near zero; database load jumps twentyfold.
2. Single-flight limits each hot key to one rebuild per instance; the admission limit protects the database; latency rises for misses.
3. Prevention: never flush on deploy; version keys and warm the new version before switching; deploy cache changes off-peak.

## How it works internally: where a cached read spends its time

A cache hit in a distributed cache is not free. The application serialises the key, sends a request over a pooled TCP connection, the cache server looks up the key in a hash table and returns the value bytes, and the application deserialises them into an object. In one data centre the network round trip dominates, typically a few hundred microseconds; deserialising a large object (a 50 KB JSON product with reviews) can cost as much again. That is why in-process caches exist: a local hash-map lookup that returns an already-built object takes well under a microsecond.

The cost of an in-process cache is **coherence**: 60 instances each have their own copy, and each must be told about changes. Three mechanisms are used: short TTLs with no messages (simplest; staleness bounded by the TTL), a publish/subscribe channel that every instance listens to for invalidations (staleness bounded by message delay, plus the TTL for lost messages), and server-assisted client caching, in which the distributed cache itself remembers which client has which key and pushes invalidations (Redis 6 introduced this as "client-side caching" with key tracking). Whichever you use, the database stays the source of truth and every cache layer is disposable: the system must be correct, though slower, with every cache empty.

## In real systems

- **Facebook's memcache** deployment (described in their NSDI 2013 paper) used delete-on-write driven by the MySQL commit log, leases to stop stale fills and thundering herds, regional pools of cache servers, and a small "gutter" pool that takes over for failed servers so their keys do not all fall through to the database.
- **E-commerce product pages** typically combine versioned static assets cached for a year, HTML cached at the CDN for minutes with tag-based purges on product change, product data in Redis with delete-on-write plus a TTL, and stock counts read from the database (or a fast counter service) at purchase time.
- **Session and token data** often live in a distributed cache as the primary store with replication and persistence enabled; then it is no longer a cache and must be treated as a database (backups, failover, capacity).
- **ORMs** such as Hibernate provide a second-level cache ([[c8-second-level-cache]]); in a multi-instance deployment it needs a distributed or invalidation-aware provider, or writes on one instance leave others stale.
- **Feature flags and configuration** are classic in-process cache data: tiny, read on every request, changed rarely, refreshed by polling every few seconds or by push.

## Trade-offs and alternatives

| Choice | Latency | Consistency | Cost | Complexity | Failure behaviour | Choose this when... |
|---|---|---|---|---|---|---|
| TTL only | Good | Bounded by TTL | Lowest | Lowest | Self-healing; stale up to TTL | Staleness of the TTL is acceptable everywhere |
| Delete-on-write + TTL | Good | Seconds normally; TTL worst case | Low | Low-moderate | Lost deletes bounded by TTL | Default for mutable shared data |
| CDC-driven invalidation | Good | Seconds; covers all writers | Moderate (CDC pipeline) | Moderate | Pipeline lag shows as staleness; TTL backs it up | Many writers or many layers to invalidate |
| Versioned keys | One extra lookup | Readers never see old versions once the version is read | Memory for orphaned versions | Moderate | Version store is a dependency | Group invalidation; immutable snapshots |
| Write-through | Best for read-after-write | Fresh for this cache | Caches unread data | Moderate | Partial failure between two writes | Data read right after it is written |
| Write-behind | Best for writes | Database lags | Low database load | High | Data loss on cache crash | Counters, telemetry, tolerable loss |
| Multi-layer (L1 + L2 + CDN) | Best | Weakest; many copies | Invalidation fan-out | High | Layers protect each other if sized for it | Very high read volume, skewed popularity |
| No cache; scale the database | Database latency | Strong | Replicas cost more than cache memory | Low | Database is the only failure domain | Low read volume, or data that must be exact |

Alternatives to caching worth naming in an interview: **read replicas** (fresher, but each replica costs a full database), **materialised views or precomputed tables** (the database stores the computed answer and keeps it up to date), and **denormalised read models** built from events ([[d5-cdc-materialized-views]]).

## Common mistakes

- **Treating the cache as the source of truth** in cache-aside (writing only to the cache). Fix: the database is authoritative; the cache is disposable.
- **Invalidating before commit.** Readers refill the old value. Fix: delete after commit, or drive invalidation from CDC or an outbox.
- **No TTL as a safety net.** One lost delete leaves data stale forever. Fix: every entry has a TTL equal to the staleness you can tolerate.
- **Set-on-write with concurrent writers.** The older value can win. Fix: delete, or versioned compare-and-set.
- **Filling from lagging replicas** right after a write. Fix: fill from the primary after recent writes, or version the fills.
- **No timeout on cache calls.** A slow cache exhausts threads. Fix: tight timeouts and a circuit breaker.
- **Sizing the database for the hit ratio.** A cache outage becomes a database outage. Fix: admission limits, local fallbacks and degraded modes, or capacity for the miss storm.
- **Global purges and key-format changes at peak.** Fix: purge by tag, version keys, warm before switching.
- **Caching per-user responses as `public`.** Data leaks across users. Fix: `private` or per-user keys.
- **Caching everything in every layer.** Invalidation cost grows with writes × copies. Fix: put each kind of data only in the layers its staleness budget and change rate allow.

## Interview perspective

**Questions you will hear:**

- "How would you cache the product page for a large shop?" Strong answers go layer by layer: versioned static assets, CDN for the public HTML with tag purges, Redis for product data with delete-on-write and a TTL, live stock at purchase time, and per-user parts fetched separately.
- "How do you keep the cache consistent with the database?" Delete after commit, CDC or outbox for reliability, TTL as safety net, versioned writes or leases for races, read-your-writes for the writer.
- "What happens if Redis goes down?" Timeouts, breaker, local fallback, database admission limits, degraded responses, careful recovery; name the database's safe limit and the miss storm size.
- "Cache-aside or write-through?" Depends on read-after-write needs and on whether written data is read soon; explain the costs of each.

**Follow-ups they push on:**

- "Two updates arrive close together; can the cache end up wrong?" Describe the set-on-write race and why delete or versioned set prevents it.
- "Your invalidation message was lost. What now?" TTL bounds it; CDC makes loss rarer; monitoring of invalidation lag detects it.
- "How much memory do you need?" Work through hot-set size × object size × overhead × replicas.
- "How do you handle a viral item?" Hot keys: L1, key replication, read from replicas, request coalescing.

**Mistakes that cost candidates:** saying "add Redis" without a write policy or invalidation plan; ignoring what happens when the cache fails; caching per-user data at a CDN; claiming a cache can give strong consistency without explaining how.

## Practice

### Easy: pick headers

Choose `Cache-Control` headers for: (a) `logo.8c1e2f.svg`; (b) a public blog article that may be edited; (c) a user's notification count; (d) a password reset page.

> [!HINT] Hint
> Ask: does the URL change when the content changes? Is it the same for every user? Is it sensitive?

**Solution.** (a) `public, max-age=31536000, immutable`: the hash in the name means content never changes at this URL. (b) `public, max-age=60, s-maxage=600, stale-while-revalidate=60`, with an `ETag`, plus a CDN purge by URL or tag when the article is edited: browsers check back every minute, the CDN holds it for ten minutes unless purged. (c) `private, no-cache` (or `private, max-age=10` if a few seconds of lag is fine): per-user, never in a shared cache. (d) `no-store`: sensitive and single-use.

### Medium: bound the staleness

A pricing team changes prices up to 500 times per second. Prices are cached in Redis (cache-aside) and in an in-process cache on 50 app instances. Business rule: no customer may see a price more than 30 seconds old, and at checkout the price must be exact. Design the invalidation and estimate the message load.

> [!HINT] Hint
> Separate "browsing" from "checkout". What bounds staleness if a message is lost? What does the in-process cache cost in messages?

**Solution.**

1. **Checkout** reads the price from the database (or from Redis with a version check against the database's current version) inside the order transaction. The cache is never the authority for what the customer pays.
2. **Redis**: delete after commit, driven by CDC from the prices table so every writer is covered; TTL 30 seconds as the safety net, which by itself guarantees the 30-second rule even if every message were lost.
3. **In-process cache**: two options. (i) TTL of 5 seconds and no messages: staleness at most 5 seconds plus the Redis staleness, with no fan-out. (ii) Pub/sub invalidations: 500 × 50 = 25,000 messages per second across the fleet. Option (i) meets the rule and is far simpler; choose it unless the extra hit ratio of a longer local TTL is worth the messages.
4. **Worst case** with option (i): a lost Redis delete (up to 30 s) plus local TTL (up to 5 s) = 35 seconds, which breaks the rule. Fix: set the Redis TTL to 25 seconds so 25 + 5 ≤ 30.
5. **Monitor** invalidation lag (time from commit to Redis delete) and the share of checkout price mismatches between cache and database.

### Hard: survive the cache

An API serves 80,000 reads per second at a 97% Redis hit ratio. The database handles 5,000 queries per second safely. A Redis cluster failure last month caused a 40-minute full outage. Design the failure handling, with numbers.

> [!HINT] Hint
> How many queries does the database receive when Redis is gone? How much of that can a local cache absorb? What happens to the rest? What happens when Redis comes back empty?

**Solution.**

1. **Size the problem.** Normal database load: 80,000 × 3% = 2,400 queries per second. With Redis gone: 80,000 per second, 16 times the safe limit.
2. **Fail fast.** Redis client timeout 20 ms; circuit breaker opens after, say, 50% errors over 5 seconds; probes every few seconds when open.
3. **L1 fallback.** An in-process cache of the top keys per instance, retained up to 10 minutes past expiry during an outage. If access is skewed so the top 2% of keys gets 70% of reads, L1 can answer about 56,000 of the 80,000 per second (assuming each instance's L1 covers that hot set).
4. **Admission.** The remaining 24,000 per second exceed 5,000. A per-instance concurrency limit (sized so the fleet total stays under 5,000 per second) admits about 5,000; prioritise endpoints by importance (checkout and account pages before recommendations), see [[d7-priority-fairness]].
5. **Degrade.** The other ~19,000 per second get a fast degraded response: a static placeholder for widgets, a `503` with `Retry-After` for non-critical APIs. Result: about 61,000 of 80,000 requests (76%) fully served instead of a total outage.
6. **Recovery.** Redis returns empty. Half-open the breaker gradually (10% → 50% → 100% of traffic over a few minutes); single-flight per instance keeps hot-key rebuilds to one per instance; keep the database limiter in place so the warming storm cannot exceed 5,000 per second.
7. **Prevention.** Redis replicas across zones, alerts on hit ratio and Redis latency, game-day tests that disable Redis in a staging environment and verify the numbers above.

## Quick revision {#quick-revision}

- A caching **strategy** decides, per kind of data: layers, read policy, write policy, invalidation, failure behaviour.
- **Write-around/delete-on-write** is the simplest correct default; **write-through** helps read-after-write; **write-behind** cuts write load but loses data on crash.
- **Invalidation mechanisms**: TTL (safety net), delete after commit, CDC or outbox events, versioned keys (cheap group invalidation), purge by tag (CDNs). Combine delete-on-write with a TTL equal to the tolerable staleness.
- A TTL longer than the time between writes does not protect against lost invalidations.
- **Invalidation cost = writes × copies**; in-process caches multiply messages by instance count.
- **HTTP**: `max-age`, `s-maxage`, `private`, `no-cache` (revalidate), `no-store`, `stale-while-revalidate`, `stale-if-error`, `immutable`, ETag + `304`. Versioned asset URLs remove invalidation.
- Layers multiply: database load = traffic × product of miss ratios. A purge or empty layer multiplies load on everything behind it.
- **Races**: two writers with set-on-write; slow fill after delete; fills from lagging replicas. Fixes: delete (commutes), versioned compare-and-set, leases, delayed double delete, fill from primary, short TTL.
- **Read-your-writes**: write-through for the writer, session pinning to the primary, or version tokens.
- **Cache failure**: timeouts + breaker, L1 fallback, database admission limit, degraded replies, gradual recovery. A slow cache is worse than a dead one.
- Fail open for read caches; decide carefully for caches that enforce limits or security.
- Stampede sources at scale: synchronised TTLs, key-format deploys, mass purges. Penetration: negative caching, Bloom filters. Hot keys: L1, key replication.

## Key takeaways {#key-takeaways}

- Caching at system scale is a per-data-type plan for layers, write policy, invalidation and failure, not a single decision to "add Redis".
- Delete after commit, drive invalidation from committed changes where you can, and always keep a TTL equal to the staleness the business can tolerate, because messages get lost.
- Deletes and versioned writes are safe under races; blind sets and fills from lagging replicas are how caches become stale with nothing to fix them.
- Every layer you add improves hit ratio and multiplies invalidation cost and staleness paths; put each kind of data only where its freshness needs allow, and never cache per-user responses in shared caches.
- The database is sized for the miss rate, so a cache failure is an overload event: fail fast, fall back locally, admit only what the database can take, degrade the rest, and recover gradually.
- Make every cache disposable: the system must stay correct, if slower, with every cache empty.
