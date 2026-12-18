---
summary: The high-level architecture is the one diagram that shows how your design meets its requirements - the boxes, the arrows between them, and which arrows the user waits on. This lesson teaches how to build it in an interview, how to trace the critical read and write paths through it, where to draw the line between synchronous and asynchronous work, how to give every component one clear job and owner, and how to draw a diagram an interviewer can read at a glance.
difficulty: intermediate
minutes: 100
objectives:
  - Build a high-level architecture in layers, starting from the requirements and capacity numbers, with five to ten components that each have a stated job
  - Trace the critical read path hop by hop, estimate its latency and database load, and explain how caches, replicas and CDNs change both
  - Trace the critical write path, identify its commit point, and make it durable, idempotent and safe against partial failure with an outbox
  - Decide which work belongs on the synchronous path and which belongs behind a queue, and explain what the asynchronous choice costs
  - Assign each component a single responsibility and each data store a single owner, and draw a diagram whose arrows say what flows, how, and whether anyone waits
---

## Introduction

Suppose someone asks you to design a photo-sharing app. You have agreed the requirements (people post photos, follow each other and scroll a home feed), and you have estimated the load (tens of thousands of feed reads per second, a few hundred posts per second). Now you need to show how the system actually works. Where does a request go when someone opens the app? What happens between pressing "Post" and a follower seeing the photo? Which parts can fall behind for a few seconds without anyone noticing, and which parts must answer before the user's spinner stops?

The **high-level architecture** (HLA, also called the high-level design) answers those questions with one diagram and a short narration. It shows the major components - clients, edge, load balancers, services, caches, databases, object storage, queues, workers, search - and the arrows between them, labelled with what flows and whether the caller waits. It is deliberately coarse: it does not show classes, tables or every microservice. Its job is to make the design *checkable*. Once it is on the board, you and the interviewer can trace each requirement through it, point at the box that will break first, and agree which parts deserve a deep dive.

This lesson teaches the HLA as five skills, each with its own section:

- tracing the **critical read path**, the route of the most frequent or most latency-sensitive read;
- tracing the **critical write path**, the route of the write that must never be lost or duplicated;
- drawing **synchronous and asynchronous boundaries**, deciding what the user waits for;
- assigning **component responsibilities and ownership**, so every box has one job and every piece of data one owner;
- making the **diagram legible**, so arrows carry labels and the story reads at a glance.

The same skills are what real engineers use when they write a design document. The interview version is compressed into about ten minutes, but the reasoning is identical.

## Before you start

- **Requirements** - the HLA exists to satisfy the functional and non-functional requirements you agreed. See [[d9-requirements]], [[d9-functional]] and [[d9-non-functional]].
- **Capacity estimation** - the numbers that decide whether you need a cache, a queue or shards. See [[d9-capacity]] and [[d8-estimation-method]].
- **API and data model** - the endpoints and entities the diagram serves. See [[d9-api-design]] and [[d9-data-modelling]].
- **Building blocks** - you should know roughly what a load balancer, cache, CDN, queue, replica and object store do: [[d4-load-balancing]], [[d5-caching]], [[d5-cdn]], [[d5-queues]], [[d5-db-replication]] and [[d5-object-storage]].
- **Components and data flow** - the general idea of drawing a system as components with flows between them is introduced in [[d4-components-data-flow]].

## The intuition: a transit map, not a blueprint

Think of a city's metro map. It does not show the shape of the tunnels, the size of the stations or the electrical wiring. It shows stations, the lines that join them, and where you change trains. That is exactly enough to answer the question a traveller has - "how do I get from here to there, and how many changes?" - and anyone can read it in seconds.

An HLA is a transit map for requests and data. The stations are components. The lines are flows, and each one has a type, like a metro line has a colour: a synchronous HTTP call the user waits on, an asynchronous event dropped on a queue, a replication stream copying data in the background. Tracing a request is like planning a journey: you follow the line from the client to the data and count the stops, because each stop costs time and each stop can be closed.

The analogy breaks in one useful place. On a metro map, every line runs while you travel on it. In a system, some lines are *deferred*: the event you put on a queue may be processed a second later, or an hour later if the workers are down. The traveller (the user) has already left. A good HLA makes clear which lines the user rides and which ones carry freight after the user has gone home - that is the synchronous/asynchronous boundary, and it is the single most important label on the diagram.

## Where the HLA fits in an interview

The HLA comes after you have pinned down requirements, sketched the scale and named the core API, and before deep dives. In a 45-minute interview a typical budget is about 5 minutes of requirements, 3-5 minutes of estimation, about 5 minutes of API and data model, 10 minutes of HLA, 10-15 minutes of deep dives, and a few minutes at the end for wrap-up. ([[d9-time-budget]] covers the budget in detail.)

Two rules keep the HLA useful. First, **build it from the requirements outward**. Take the first core use case ("post a photo"), draw the minimum boxes that make it work, then take the next ("view home feed") and add only what it needs. This keeps every box justified. Second, **draw the simple version first, then evolve it** where the numbers demand it. A single database box becomes "primary plus replicas" when you point at the read load; a direct call becomes a queue when you point at the work the user should not wait for. Starting from a 30-box enterprise diagram tells the interviewer you are reciting, not designing. See [[d9-top-down-iteration]] for this iterate-from-simple habit.

## The running example: Snapshot

This lesson uses one design throughout: **Snapshot**, a photo-sharing app.

**Functional requirements.** Users post a photo with a caption; follow other users; open a home feed showing recent posts from people they follow, newest first; and get a notification when someone they follow posts.

**Non-functional requirements.** The feed should load in under 200 ms at the 99th percentile on the server side (excluding image downloads, which go through a CDN). A post, once the user sees "Posted", must never be lost. A follower may see a new post a few seconds late. Availability target 99.9%.

**Capacity, worked step by step.** Every assumption is stated so it can be challenged.

| Quantity | Assumption | Arithmetic | Result |
|---|---|---|---|
| Daily active users | given | - | 50 million |
| Feed reads per day | 10 opens per user per day | 50 M x 10 | 500 million |
| Average feed reads/s | 1 day is about 86,400 s, call it 10^5 | 5 x 10^8 / 10^5 | about 5,000/s (more exactly 5,800/s) |
| Peak feed reads/s | peak about 3x average, plus headroom | 5,800 x 3, rounded up | **20,000/s** |
| Posts per day | 1 in 10 users posts once a day | 50 M x 0.1 | 5 million |
| Peak posts/s | 5 M / 86,400 = 58/s average, x3 | 58 x 3 | **about 175/s** |
| Feed inserts from fan-out | 300 followers per poster on average | 5 M x 300 per day | 1.5 billion/day, about 17,000/s average, about 52,000/s at peak |
| Original photo storage | 2 MB per photo | 5 M x 2 MB | 10 TB per day, about 3.6 PB per year |
| Feed response size | 20 posts x 1 KB of metadata | 20 x 1 KB | 20 KB, so 20,000/s x 20 KB = 400 MB/s from the API tier |
| Thumbnail bandwidth | 20 thumbnails x 30 KB per feed open | 600 KB x 20,000/s | 12 GB/s, about 96 Gbit/s |
| Feed cache | 500 post ids x 8 bytes per user | 50 M x 4 KB | 200 GB |

Each number points at a box. The 96 Gbit/s of thumbnails can only come from a **CDN**. The 3.6 PB a year belongs in **object storage**, not a database. The 20,000 reads/s and 200 GB working set say a **feed cache** in memory (a handful of cache nodes) is affordable and necessary. The 52,000 fan-out inserts per second at peak - many times the 175 posts/s that cause them - say fan-out must be **asynchronous work done by workers**, not something the post request waits for. You have not drawn a box yet, and already the numbers have chosen half the architecture.

## Building the diagram in layers

Most web-scale HLAs are built from the same layers. Knowing them lets you draw quickly and spot what is missing.

| Layer | Typical components | What to say about it |
|---|---|---|
| Client | Mobile app, web app | What it caches locally, how it retries |
| Edge | DNS, CDN, web application firewall (WAF) | Static and media bytes served near the user; TLS terminated here or at the load balancer |
| Ingress | Load balancer, API gateway | Spreads traffic; authenticates, rate-limits and routes requests |
| Services | Stateless application services | One job each; scale horizontally behind the load balancer |
| Cache | In-memory key-value cache (for example Redis or Memcached) | What is cached, the expected hit ratio, how entries are invalidated |
| Data | Primary database, read replicas, object storage | Who owns each store; what is sharded and by which key |
| Async | Queue or log (for example Kafka, SQS), worker fleet | Which events flow, who consumes them, what happens on failure |
| Derived data | Search index, analytics store | Fed from the primary data by events or change data capture (CDC), and allowed to lag |

You do not need product names. "A durable log, such as Kafka" is fine; so is "a queue". What matters is the property you rely on: durability, ordering per key, replay. Naming a product is useful only when you can say why that product's properties fit.

Here is Snapshot's HLA, drawn after walking through the two core use cases.

```mermaid title="Snapshot high-level architecture"
flowchart LR
  C["Mobile / web client"]
  CDN["CDN: thumbnails and photos"]
  GW["Load balancer + API gateway"]
  PS["Post service"]
  FS["Feed service"]
  US["User and follow service"]
  OS[("Object storage: photos")]
  PDB[("Posts DB: primary + replicas")]
  UDB[("Users and follows DB")]
  FC[("Feed cache")]
  Q[["Event log: PostCreated"]]
  W["Workers: thumbnails, fan-out, notify, index"]
  C -->|"1. GET /feed (sync)"| GW
  C -->|"image GETs"| CDN
  CDN -.->|"miss: fetch origin"| OS
  GW -->|"sync"| FS
  GW -->|"sync"| PS
  FS -->|"read post ids"| FC
  FS -->|"hydrate posts"| PDB
  PS -->|"insert post + outbox"| PDB
  PS -.->|"async: PostCreated"| Q
  Q -.->|"async"| W
  W -->|"write"| FC
  W -->|"lookup followers"| US
  US --> UDB
  W -->|"thumbnails"| OS
```

Notice three things. Solid arrows are synchronous calls; dashed arrows are asynchronous or background flows, and every dashed arrow starts after the user has their answer. Each data store has one service that writes it: the post service writes posts, the workers write the feed cache, the user service writes follows. And there are eleven boxes, not thirty; the workers are one box because in the HLA they are one idea ("background processing of PostCreated"), even though in production they may be four deployments.

> [!NOTE] Correcting a common sketch
> Many quick sketches draw `Cache -->|miss| DB` and `DB --> Replica` on the read path. Both arrows mislead. With the usual **cache-aside** pattern the *service* reads the cache, and on a miss the *service* queries the database and writes the result back; the cache never calls the database. And replicas are not a hop after the primary on a read - the service reads a replica directly, while replication flows from primary to replica in the background. Drawing the arrows correctly matters because the failure behaviour follows the arrows: if the cache dies, a cache-aside service can still reach the database itself.

## Critical Read Path {#d9-critical-read-path}

The **critical read path** is the route taken by the read that matters most to the product, usually the one that is most frequent, most latency-sensitive, or both. For a feed app it is "open the home feed"; for a URL shortener it is the redirect; for an online shop it is the product page. It is "critical" because it sets the latency the user feels and the load the data tier must carry. Tracing it means following one request from the client to the data and back, naming each hop, and saying what each hop costs and what happens if it fails.

### Finding it

Look at your requirements and capacity numbers and ask which read has the highest rate and the tightest latency target. In Snapshot that is the feed: 20,000 requests per second at peak with a 200 ms p99 target. The profile page and search are reads too, but they run at a fraction of the rate and with looser targets, so they are not where the design is decided. A system can have more than one critical read path - a chat app has "load recent messages" and "receive a live message" - but rarely more than two or three.

### Walking it hop by hop

For Snapshot, "open home feed" goes like this:

1. The client sends `GET /feed?cursor=...` over a kept-alive HTTPS connection. Image bytes are fetched separately from the CDN using URLs in the response, so they are not on this path.
2. The **load balancer** picks a healthy gateway instance.
3. The **API gateway** verifies the access token (a signature check, no database call), applies the per-user rate limit, and routes to the feed service.
4. The **feed service** reads the user's precomputed feed - a list of post ids - from the **feed cache**. One key per user, one round trip.
5. It **hydrates** the ids into posts: a batched lookup of post metadata (caption, author, thumbnail URL, like count), first from a post-metadata cache and, for misses, from a **read replica** of the posts database.
6. It returns the page and a cursor for the next page.

```mermaid title="Critical read path: open home feed"
sequenceDiagram
  participant C as Client
  participant G as LB + gateway
  participant F as Feed service
  participant FC as Feed cache
  participant PC as Post cache
  participant R as Posts replica
  C->>G: GET /feed (token)
  G->>F: user id, cursor
  F->>FC: get feed:user
  FC-->>F: 20 post ids
  F->>PC: multi-get post metadata
  PC-->>F: 19 hits, 1 miss
  F->>R: select 1 missing post
  R-->>F: row
  F->>PC: fill missing entry
  F-->>C: 20 posts + next cursor
```

Read it top to bottom: every arrow here is synchronous, so every arrow is time the user waits. There are two cache round trips and, only on a miss, one database query. Nothing on this path writes to the database.

### Estimating its latency and load

What does each hop cost, and how much does the cache hit ratio matter? The program below simulates 100,000 feed requests with deterministic pseudo-random latencies for each hop: about 2 ms for load balancing and in-region network, 1 ms in the gateway, 4 ms of feed-service work and 1 ms for a cache lookup, with a small chance of each hop being slow. A miss adds a database query of about 25 ms, sometimes much more.

```js title="read-path.js"
// Read path for "open a feed page": edge -> load balancer -> feed API -> cache, DB on a miss.
// Deterministic pseudo-random numbers so every run prints the same thing.
function rng(seed) {
  return () => {
    seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const rand = rng(42);
// Latency of one hop: usually near `base`, occasionally up to `tail` ms.
const hop = (base, tail) => (rand() < 0.02 ? base + rand() * tail : base * (0.8 + rand() * 0.4));

function simulate(hitRatio, peakRps) {
  const samples = [];
  for (let i = 0; i < 100000; i++) {
    let ms = hop(2, 10); // load balancer and network inside the region
    ms += hop(1, 5);    // gateway: auth token check, rate limit
    ms += hop(4, 20);   // feed service: build the response
    ms += hop(1, 4);    // cache lookup
    if (rand() >= hitRatio) ms += hop(25, 150); // miss: query the database, then fill cache
    samples.push(ms);
  }
  samples.sort((a, b) => a - b);
  const pct = (p) => samples[Math.floor(p * samples.length)].toFixed(1);
  const dbQps = Math.round(peakRps * (1 - hitRatio));
  return { p50: pct(0.5), p99: pct(0.99), dbQps };
}

console.log('hit ratio   p50 ms   p99 ms   DB reads/s at 20,000 req/s');
for (const h of [0, 0.8, 0.95, 0.99]) {
  const r = simulate(h, 20000);
  console.log(`${String(h).padEnd(10)}  ${r.p50.padStart(6)}   ${r.p99.padStart(6)}   ${String(r.dbQps).padStart(6)}`);
}
```

```output
hit ratio   p50 ms   p99 ms   DB reads/s at 20,000 req/s
0             33.3    108.7    20000
0.8            8.3     38.6     4000
0.95           8.1     36.4     1000
0.99           8.1     28.0      200
```

Three lessons come out of these four lines. First, the **median stops improving early**: from 80% hits onward, the typical request never touches the database, so p50 sits at about 8 ms. Second, the **p99 is set by misses** until the miss rate falls to about 1%: with 5% misses, the slowest 1% of requests are all misses, so p99 is roughly the database's latency. Third, and most important for the architecture, **the database load falls in direct proportion to the miss rate**: 20,000 reads/s with no cache, 1,000 at 95% hits, 200 at 99%. That is the real reason the cache is on the diagram. A single PostgreSQL primary can serve a few thousand simple indexed reads per second on ordinary hardware (the exact figure depends heavily on hardware, row size and query shape, so measure before relying on it), and 20,000 would need many replicas, while 1,000 is comfortable for one or two.

The numbers here are illustrative, not measurements of any real system; the shape of the result is what carries over.

### What else changes the read path

- **A CDN** takes image bytes off the path entirely. Without it, the 96 Gbit/s of thumbnails would flow through your load balancers and services.
- **Read replicas** spread the misses across several copies of the database. They add **replication lag**: a replica may be a fraction of a second behind the primary, so a user who just edited a caption might read the old one. Route that user's reads to the primary for a short time after their write if read-your-writes matters (see [[d5-read-after-write]]).
- **Precomputation** moves work from the read path to the write path. Snapshot's feed is precomputed by fan-out workers so that reading it is one key lookup. The alternative - assembling the feed at read time from the latest posts of everyone the user follows - is a scatter-gather over hundreds of authors per request. Which one wins depends on the read/write ratio and follower counts; [[d10-feed-fanout-write-read]] goes deep.
- **Pagination with a cursor** keeps each response small and the query an index range scan; see [[d6-offset-vs-cursor]].

### Failure walkthrough: the feed cache cluster loses a node

1. One of six feed-cache nodes crashes. Keys hashed to it (about a sixth of users) now miss.
2. For those users, the feed service falls back to building the feed at read time from the posts and follows data. This is slower (perhaps 100-300 ms) and puts new load on the post replicas.
3. If the cache cluster has replicas, a replica is promoted within seconds and the misses stop. If not, the node restarts empty, and the workers' fan-out only refills feeds for new posts - so the service must also rebuild feeds lazily on miss.
4. The danger is a **stampede**: thousands of concurrent misses all rebuilding feeds and hammering the replicas. Request coalescing (one rebuild per key at a time) and a cap on concurrent rebuilds keep it bounded; see [[d5-cache-stampede]].

The user impact is a slower feed for a sixth of users for a short time, not an outage - but only because the read path was designed with a fallback and a bound.

```quiz
Q: Snapshot's feed cache hit ratio drops from 99% to 90% after a bad deploy. Peak traffic is 20,000 feed reads per second. What is the most important effect?
- [ ] The median feed latency rises sharply for all users
- [x] Database reads rise from about 200 to about 2,000 per second, ten times the load the replicas were sized for
- [ ] Nothing measurable, because 90% is still a high hit ratio
- [ ] The CDN starts serving stale thumbnails
> Database load is proportional to the miss rate: 20,000 x 0.01 = 200 versus 20,000 x 0.10 = 2,000. A tenfold load increase on the data tier is what turns a cache problem into an outage. The median barely moves because 90% of requests still hit the cache. "90% is high" ignores that the miss rate, not the hit rate, sets database load. The CDN serves image bytes and is unaffected by the feed cache.
```

## Critical Write Path {#d9-critical-write-path}

The **critical write path** is the route of the write the product cannot afford to get wrong - lose, apply twice, or apply in a half-finished state. For Snapshot it is "create a post"; for a payments system it is "charge the card"; for a booking site it is "reserve the seat". Tracing it means answering three questions for that write: **what must be durably stored before we tell the user it worked** (the commit point), **what happens if the request is retried**, and **what happens if the process crashes halfway**. Reads can be retried or served stale; writes change the world, so their path deserves the most careful narration in the HLA.

### Finding the commit point

The **commit point** is the moment after which the write is permanent and before which it can be safely abandoned. Everything the user waits for should lead up to it; everything after it can be asynchronous. For Snapshot:

1. The client asks the post service for an upload URL. The service returns a **presigned URL** - a time-limited, signed link that lets the client upload the photo directly to object storage without the bytes passing through your servers ([[d5-presigned-upload]]).
2. The client uploads the 2 MB photo to object storage. The upload is not yet a post. Uploads land under a staging prefix, and an object-storage lifecycle rule deletes anything still there after a day, so abandoned uploads clean themselves up; creating the post moves or marks the object as kept.
3. The client calls `POST /posts` with the storage key, caption and an **idempotency key** (a unique id the client generates once per post attempt).
4. The post service validates the request and, in **one database transaction**, inserts the post row and an outbox row describing a `PostCreated` event, and records the idempotency key.
5. The transaction commits. **This is the commit point.** The service returns `201 Created`.
6. Afterwards, a relay publishes the outbox row to the event log, and workers make thumbnails, fan the post out to followers' feeds, send notifications and update the search index.

```mermaid title="Critical write path: create a post"
sequenceDiagram
  participant C as Client
  participant P as Post service
  participant O as Object storage
  participant D as Posts DB primary
  participant L as Event log
  participant W as Workers
  C->>P: request upload URL
  P-->>C: presigned URL
  C->>O: PUT photo bytes
  C->>P: POST /posts (key, caption, idempotency key)
  P->>D: BEGIN; insert post; insert outbox row; COMMIT
  D-->>P: committed
  P-->>C: 201 Created
  D-)L: relay publishes PostCreated
  L-)W: thumbnails, fan-out, notify, index
```

Notice that the user's spinner stops at `201 Created`, right after the commit. The last two arrows use the asynchronous arrow style: they happen later, they may be retried, and the user does not wait for them.

### Why the write must be idempotent

Mobile networks drop responses. If the client sends `POST /posts`, the server commits, and the response is lost, the client cannot tell whether the post exists. It will retry. Without protection, the retry creates a second post. With an **idempotency key**, the service finds the key already recorded and returns the original response instead of inserting again. The key must be stored in the same transaction as the post; storing it separately (say, in a cache) reopens the window where one succeeds and the other does not. [[d4-idempotency]] and [[d6-idempotency]] cover the mechanics.

### Why not write to the database and then publish?

The tempting design is a **dual write**: insert the post, then publish `PostCreated` to the queue in the same request handler. It fails in exactly the case that matters. If the process crashes, is redeployed or times out between the two steps, the post exists but no event was ever published, so no follower ever sees it, no thumbnail is made, and nothing retries. Publishing first and inserting second fails the other way: followers get an event for a post that does not exist.

The **transactional outbox** fixes this by making the event part of the same transaction as the post. A separate relay process (or a change-data-capture connector reading the database log) publishes unsent outbox rows and marks them sent. If the relay crashes, it resumes from the unsent rows. The cost is that an event may be published more than once (the relay can crash after publishing but before marking), so consumers must be idempotent. [[d4-outbox-cdc]] goes deeper.

The program below simulates six posts with a crash just after post 4's database commit.

```js title="outbox.js"
// Dual write vs outbox: the process crashes after the DB commit of post 4,
// before it can publish the event. Which posts never reach followers' feeds?
function run(useOutbox) {
  const db = { posts: [], outbox: [] };
  const queue = [];
  for (let id = 1; id <= 6; id++) {
    if (useOutbox) {
      // One transaction writes the post and the event row together.
      db.posts.push(id);
      db.outbox.push({ id, sent: false });
    } else {
      db.posts.push(id); // transaction 1: the post
    }
    if (id === 4) continue; // crash here: the in-process publish never happens
    if (!useOutbox) queue.push(id); // dual write: publish straight to the queue
  }
  if (useOutbox) {
    // A relay reads unsent rows (after restart too) and publishes them.
    for (const row of db.outbox) if (!row.sent) { queue.push(row.id); row.sent = true; }
  }
  const missing = db.posts.filter((p) => !queue.includes(p));
  console.log(`${useOutbox ? 'outbox    ' : 'dual write'}: saved ${db.posts.length}, ` +
    `published ${queue.length}, never fanned out: [${missing}]`);
}
run(false);
run(true);
```

```output
dual write: saved 6, published 5, never fanned out: [4]
outbox    : saved 6, published 6, never fanned out: []
```

With dual writes, post 4 is saved but silently never delivered - the worst kind of bug, because nothing errors and the user who posted sees their post on their own profile. With the outbox, the event survives the crash because it was committed with the post.

### Other things to say about the write path

- **Where the write goes.** All writes for a post go to the primary of the posts database (or, once sharded, the primary of the shard that owns that post's key). Say which key decides the shard - for posts, often the author's user id, so a user's posts are together.
- **Durability.** "Committed" should mean the write survives the loss of one machine. On a managed relational database that usually means a synchronous standby in another availability zone (AZ), so a primary failure loses no committed transactions. Say whether you accept that cost on this path; for posts, yes.
- **Write rate.** At 175 posts/s the primary is far from its limit. The hidden write load is the fan-out (52,000 feed inserts/s at peak), which is why it does not go to the posts database at all but to the feed cache, written by workers.
- **Validation and abuse.** Size limits, content type checks and per-user post rate limits belong before the commit, not after.

### Failure walkthrough: the posts primary fails mid-request

1. The client calls `POST /posts`. The post service begins a transaction; the primary crashes before commit.
2. The service gets a connection error and returns `503`. Nothing was committed: the transaction is atomic, so there is no half-written post.
3. The managed database promotes the synchronous standby in another zone, typically within a minute or two.
4. The client retries with the same idempotency key, with backoff. During failover, retries fail fast; after it, one succeeds and creates exactly one post.
5. If the original transaction *had* committed just before the crash and only the response was lost, the synchronous standby has the commit, and the retry finds the idempotency key and returns the original `201`.

Every step works because of a choice made on the HLA: a transactional database with a synchronous standby, a single commit point, and an idempotency key stored with the write.

```quiz
Q: In Snapshot's write path, the post service inserts the post, commits, and then publishes `PostCreated` directly to Kafka. A deploy restarts the service between the commit and the publish. What happens?
- [ ] The database rolls back the post because the request did not finish
- [ ] Kafka detects the missing event and requests it again
- [x] The post exists but is never fanned out, thumbnailed or indexed, and nothing will retry it
- [ ] The client retries and the post is fanned out twice
> The commit already happened, so there is nothing to roll back, and Kafka cannot know about an event that was never sent. The client may have received `201` before the restart, so it has no reason to retry; even if it did, an idempotency key would make the retry a no-op that also publishes nothing. The fix is the transactional outbox: commit the event row with the post, and let a relay publish it.
```

## Synchronous vs Asynchronous Boundaries {#d9-sync-async-boundaries}

A **synchronous** step is one the caller waits for: the response depends on it, so its latency and its failures become the caller's. An **asynchronous** step is handed off - usually by writing a message to a queue or log - and done later by someone else, while the caller moves on. The **boundary** is the line on your diagram where waiting stops. Choosing where to put it is one of the most consequential decisions in an HLA, because it decides the latency the user sees, how failures spread, and what the system can promise at the moment it says "done".

### The questions that place the boundary

Ask these about every piece of work triggered by a request:

1. **Does the user need the result to continue?** Checking a password, reserving a seat and returning search results are synchronous by nature. Sending a welcome email is not.
2. **Must it be true at the moment we answer?** If the response says "your seat is reserved", the reservation must be committed before the response. If it says "your post is live", fan-out to every follower need not be finished - "live" can mean "saved and on its way".
3. **Is it slow, bursty or dependent on something unreliable?** Thumbnails take hundreds of milliseconds; email providers have outages; fan-out size depends on follower count. Work like this is better behind a queue, where it can be retried and spread out without the user waiting.
4. **Can it be retried safely?** Asynchronous work is retried by machines, sometimes many times. It needs idempotent consumers and a place for messages that keep failing (a dead-letter queue).

### What the boundary is worth

The program below adds up the steps of creating a post, first with everything inline and then with only the steps up to the commit point on the synchronous side. The step latencies are illustrative.

```js title="write-path.js"
// Posting a photo: which steps must the user wait for?
const steps = [
  { name: 'authenticate + validate', ms: 3, mustBeSync: true },
  { name: 'store original in object storage', ms: 120, mustBeSync: true },
  { name: 'insert post row (primary DB)', ms: 8, mustBeSync: true },
  { name: 'enqueue "post created" event', ms: 4, mustBeSync: true },
  { name: 'make 3 thumbnails', ms: 3 * 150, mustBeSync: false },
  { name: 'fan out to 300 follower feeds', ms: 300 * 2, mustBeSync: false },
  { name: 'push notifications', ms: 90, mustBeSync: false },
  { name: 'update search index', ms: 40, mustBeSync: false },
];
const total = (list) => list.reduce((sum, s) => sum + s.ms, 0);
const syncOnly = steps.filter((s) => s.mustBeSync);
// The queue step only exists in the async design, so leave it out of the all-sync total.
const allSync = steps.filter((s) => !s.name.startsWith('enqueue'));
console.log(`everything inline : user waits ${total(allSync)} ms`);
console.log(`async after commit: user waits ${total(syncOnly)} ms`);
console.log(`work moved behind the queue: ${total(steps) - total(syncOnly)} ms per post`);

// A burst: posts arrive faster than workers can process them for a few seconds.
const workersPerSec = 300; // posts per second the worker fleet can finish
const arrivals = [150, 150, 1000, 1000, 1000, 150, 150, 150, 150, 150, 150, 150];
let backlog = 0;
console.log('\nsecond  arrived  processed  backlog  wait for newest (s)');
arrivals.forEach((a, sec) => {
  backlog += a;
  const done = Math.min(backlog, workersPerSec);
  backlog -= done;
  const wait = (backlog / workersPerSec).toFixed(1);
  console.log(`${String(sec).padStart(6)}  ${String(a).padStart(7)}  ${String(done).padStart(9)}` +
    `  ${String(backlog).padStart(7)}  ${wait.padStart(5)}`);
});
```

```output
everything inline : user waits 1311 ms
async after commit: user waits 135 ms
work moved behind the queue: 1180 ms per post

second  arrived  processed  backlog  wait for newest (s)
     0      150        150        0    0.0
     1      150        150        0    0.0
     2     1000        300      700    2.3
     3     1000        300     1400    4.7
     4     1000        300     2100    7.0
     5      150        300     1950    6.5
     6      150        300     1800    6.0
     7      150        300     1650    5.5
     8      150        300     1500    5.0
     9      150        300     1350    4.5
    10      150        300     1200    4.0
    11      150        300     1050    3.5
```

The first three lines are the latency argument: the user waits 135 ms instead of 1.3 s, and 1,180 ms of work per post moves behind the queue. (In the real flow the photo upload goes directly to object storage before `POST /posts`, but it is still synchronous from the user's point of view.)

The table is the **load-absorption** argument, and its cost. A three-second burst at 1,000 posts/s - say, midnight on New Year's Eve - arrives faster than the 300 posts/s the workers can finish. Inline, that burst would have needed more than three times the processing capacity at that instant, or requests would have failed. With a queue, nothing fails: the backlog grows to 2,100 and then drains at the spare capacity of 150 posts/s, taking about 14 more seconds after the table ends. The price is **delay**: at the worst point, a new post waits about 7 seconds before fan-out starts. The requirement said "a follower may see a new post a few seconds late", so this is acceptable; if it were not, the fix is more workers or autoscaling them on queue depth.

How big must the worker fleet be? By **Little's law** (concurrency = throughput x time per item), finishing 300 posts/s at 1.18 s of work each needs about 300 x 1.18 = 354 posts in progress at once - a few hundred concurrent worker slots, spread across machines. That number goes in your HLA narration next to the workers box.

### What asynchrony costs

| Concern | Synchronous step | Asynchronous step |
|---|---|---|
| User-visible latency | Adds its full latency | Adds only the enqueue (a few ms) |
| When the result is visible | Immediately, when the response returns | After queue delay plus processing - eventual |
| Failure of the step | Fails or slows the request; user sees it | Retried in the background; user may never know |
| Bursts | Must provision for peak, or shed requests | Queue absorbs the burst; backlog drains later |
| Guarantees needed | Usually none beyond the transaction | Idempotent consumers, retry policy, dead-letter queue, lag monitoring |
| Debugging | One request, one trace | Work spans processes and time; needs event ids and tracing across the queue |
| Ordering | Natural (one call after another) | Only per partition or key, if the queue offers it |

Choose synchronous when the response must reflect the result, the work is fast and reliable, or the user must be told about failure right now (a declined card). Choose asynchronous when the work is slow, bursty, fans out, talks to unreliable third parties, or produces derived data (thumbnails, search indexes, analytics) that may lag.

### Patterns at the boundary

- **Accept, then process.** For long jobs (video transcoding, data exports), return `202 Accepted` with a job id and let the client poll a status endpoint or receive a push notification when done. See [[d6-sync-vs-async-api]].
- **Read-your-writes across the boundary.** The poster must see their own post immediately even though fan-out is asynchronous. The feed service can merge the user's own recent posts (read from the posts database) into their feed, so the asynchronous delay is invisible to the person most likely to notice it.
- **Synchronous calls between services are boundaries too.** If the feed service calls the user service synchronously on every request, the feed's availability is now at most the product of both. Prefer passing data in events or caching it locally when freshness allows; see [[d6-service-communication]].
- **Do not hide a synchronous dependency behind a queue.** If the user must wait for the worker's result anyway (the request handler enqueues and then blocks waiting for a reply), you have added latency and failure modes without gaining anything.

### Failure walkthrough: the worker fleet stops

1. A bad deploy crashes every worker. The post service keeps accepting posts: they commit, the outbox relay keeps publishing, and the queue grows.
2. Users can still post and still read feeds; posters see their own posts (merged from the posts database). Followers stop seeing new posts, thumbnails show a placeholder, notifications stop.
3. An alert on **consumer lag** (age of the oldest unprocessed message) fires within minutes. This is why lag, not just error rate, must be monitored for every asynchronous boundary.
4. The deploy is rolled back. Workers resume from their last committed offset and work through the backlog. Because consumers are idempotent, any messages processed twice around the crash cause no duplicates.
5. If the queue's retention is shorter than the outage, messages are lost - so the retention period (often days for a log like Kafka) is part of the design, not a default to ignore.

Had fan-out been synchronous, the same deploy would have made posting itself fail for everyone.

```quiz
Q: A ride-hailing app's "request ride" endpoint must find a nearby driver. Which part should stay on the synchronous path?
- [ ] Sending the rider a receipt email
- [ ] Writing the request to the analytics warehouse
- [x] Recording the ride request durably and returning a ride id the client can track
- [ ] Matching a driver, because the rider is waiting
> The rider needs to know the request was accepted and needs an id to watch - that must be committed before responding. Matching can take seconds and involves offers to drivers who may decline, so it is better done asynchronously, with the client receiving updates by push or polling. Receipts and analytics are clearly background work. "The rider is waiting" does not mean the HTTP request must wait: the user waits on the screen, but the request can return as soon as the ride is recorded.
```

## Component Responsibilities & Ownership {#d9-component-responsibilities}

A **component responsibility** is the one job a box on your diagram exists to do, stated in a short sentence: "the feed service builds and serves home feeds". **Ownership** has two meanings, and an HLA should be clear about both: which component is the **only writer** of each piece of data, and (in a real organisation) which team runs it and is paged when it breaks. Clear responsibilities make the diagram explainable; clear ownership makes the system changeable, because each piece of data has exactly one place that defines its rules.

### One job per box

If you cannot say what a box does in one sentence without "and also", it is two boxes, or it is not a box at all. Here are Snapshot's responsibilities.

| Component | Responsibility | Owns (sole writer of) | State |
|---|---|---|---|
| API gateway | Authenticate, rate-limit and route requests | Nothing | Stateless |
| Post service | Create, edit, delete and read posts; issue upload URLs | Posts DB, outbox | Stateless; state in Posts DB |
| User and follow service | Profiles and the follow graph | Users and follows DB | Stateless; state in its DB |
| Feed service | Serve a user's home feed page | Nothing (reads feed cache, post data) | Stateless |
| Fan-out workers | Turn `PostCreated` into feed-cache inserts | Feed cache | Stateless; state in cache |
| Media workers | Make thumbnails | Thumbnail objects | Stateless |
| Notification workers | Deliver push notifications | Notification log | Stateless |
| Object storage | Store photo bytes durably | (Written by clients via presigned URLs, and media workers, under prefixes the post service controls) | Stateful |

Notice that **every service is stateless** - it keeps no data between requests that it cannot lose - and the state lives in a few named stores. This is what lets the load balancer send any request to any instance and lets you add instances under load ([[d4-stateless-vs-stateful]]). The stateful boxes are the ones that need the careful replication and backup story.

### One writer per data store

The most common ownership mistake in an HLA is two services writing the same table. It looks harmless on the diagram, but it means two code bases enforce (or forget) the same invariants, schema changes need coordination between teams, and when data goes wrong nobody can say which writer did it. The rule is: **each data store has exactly one owning service; everyone else goes through that service's API or consumes its events.** Readers can sometimes read a replica or a cache directly for speed, but writes always go through the owner.

Shared databases are not always wrong - a modular monolith with one database and clear module boundaries is often the right starting point ([[d7-monolith-modular-monolith]]) - but even then, each table should have one module that writes it.

### Checking a design mechanically

You can check responsibilities and ownership as a set of rules. The program below is a small "architecture linter" that runs the checks an experienced interviewer runs in their head: every store has one writer, every arrow is labelled with its mode and what flows on it, every service has a stated job, every requirement can be traced through boxes that exist, and the diagram is not too crowded.

```js title="arch-lint.js"
// A tiny "architecture linter": the checks an interviewer runs in their head.
function lint(design) {
  const problems = [];
  const names = new Set(design.components.map((c) => c.name));
  // 1. Every data store has exactly one owning service that writes to it.
  for (const store of design.components.filter((c) => c.kind === 'store')) {
    const writers = design.edges.filter((e) => e.to === store.name && e.writes).map((e) => e.from);
    if (writers.length !== 1) problems.push(`${store.name}: ${writers.length} writers (${writers.join(', ')})`);
  }
  // 2. Every arrow says sync or async and what travels on it.
  for (const e of design.edges) {
    if (!e.mode || !e.label) problems.push(`${e.from} -> ${e.to}: unlabelled arrow`);
    if (!names.has(e.from) || !names.has(e.to)) problems.push(`${e.from} -> ${e.to}: unknown box`);
  }
  // 3. Every service has a one-line job; a box nobody can explain is noise.
  for (const c of design.components) {
    if (c.kind === 'service' && !c.job) problems.push(`${c.name}: no stated responsibility`);
  }
  // 4. Every functional requirement is traced through named boxes that exist.
  for (const [req, path] of Object.entries(design.requirements)) {
    const missing = path.filter((n) => !names.has(n));
    if (missing.length) problems.push(`"${req}" passes through missing ${missing.join(', ')}`);
  }
  // 5. Legibility: a first diagram with too many boxes hides the story.
  if (design.components.length > 12) problems.push(`${design.components.length} boxes: group them`);
  return problems;
}

const draft = {
  components: [
    { name: 'Gateway', kind: 'service', job: 'auth, rate limit, routing' },
    { name: 'PostService', kind: 'service', job: 'create and read posts' },
    { name: 'FeedService', kind: 'service' },
    { name: 'PostsDB', kind: 'store' },
  ],
  edges: [
    { from: 'Gateway', to: 'PostService', mode: 'sync', label: 'POST /posts' },
    { from: 'PostService', to: 'PostsDB', mode: 'sync', label: 'insert post', writes: true },
    { from: 'FeedService', to: 'PostsDB', writes: true },
  ],
  requirements: { 'view home feed': ['Gateway', 'FeedService', 'FeedCache'] },
};
console.log('draft:');
for (const p of lint(draft)) console.log('  - ' + p);

const fixed = {
  components: [
    ...draft.components.slice(0, 2),
    { name: 'FeedService', kind: 'service', job: 'build and serve home feeds' },
    { name: 'PostsDB', kind: 'store' },
    { name: 'FeedCache', kind: 'store' },
    { name: 'EventQueue', kind: 'queue' },
  ],
  edges: [
    ...draft.edges.slice(0, 2),
    { from: 'PostService', to: 'EventQueue', mode: 'async', label: 'PostCreated event' },
    { from: 'EventQueue', to: 'FeedService', mode: 'async', label: 'PostCreated event' },
    { from: 'FeedService', to: 'FeedCache', mode: 'sync', label: 'append post id', writes: true },
    { from: 'Gateway', to: 'FeedService', mode: 'sync', label: 'GET /feed' },
  ],
  requirements: { 'view home feed': ['Gateway', 'FeedService', 'FeedCache'] },
};
const left = lint(fixed);
console.log('fixed: ' + (left.length ? left.join('; ') : 'no problems found'));
```

```output
draft:
  - PostsDB: 2 writers (PostService, FeedService)
  - FeedService -> PostsDB: unlabelled arrow
  - FeedService: no stated responsibility
  - "view home feed" passes through missing FeedCache
fixed: no problems found
```

The draft has the four classic faults: the feed service writes the posts table (two owners), an arrow with no label, a box with no job, and a requirement whose path mentions a component that was never drawn. The fix gives the feed its own store, which it alone writes, and connects it to posts through an event, so the post service remains the only writer of posts. (In this simplified version the feed service consumes the events itself; Snapshot's full design gives that job to separate fan-out workers, which is the same idea with the work split into its own deployable unit.)

### How to split responsibilities

Split along lines that change together and scale differently. Posts and feeds are split because they have different access patterns (one write, hundreds of feed inserts) and different data stores. Thumbnails are split from fan-out because one is CPU-heavy and the other is cache-write-heavy. But do not split what always changes together: a "caption service" separate from the post service would turn every post edit into a distributed transaction. In an interview, err toward fewer, well-named services and say where you would split later; [[d9-no-premature-complexity]] covers why.

**Conway's law** - the observation that systems tend to mirror the communication structure of the organisations that build them - is the organisational side of this. If two teams must both change the posts table, they must coordinate on every change. Drawing one owner per store is also drawing one accountable team ([[d7-boundaries-conways-law]]).

### Failure walkthrough: two writers disagree

1. Early on, both the post service and a moderation tool write the `posts` table directly. The post service enforces "a deleted post must be removed from search"; the moderation tool sets `deleted = true` with a SQL update.
2. A moderator removes an abusive post. The row is marked deleted, but because the moderation tool did not write an outbox event, no `PostDeleted` event is published.
3. The post stays in followers' feeds and in search. Users report it; nobody can find which path deleted it without emitting the event.
4. The fix is ownership: the moderation tool calls the post service's delete API, which writes the row and the event in one transaction.

```quiz
Q: In an interview HLA, the analytics service, the post service and the feed service all write to the same posts table. What is the strongest objection?
- [ ] One table cannot handle three services' connections
- [x] Three writers means the table's invariants and schema have no single owner, so every change needs coordination and bad data has no clear source
- [ ] Analytics should use a NoSQL database instead
- [ ] Services must never read each other's data
> Connection count is a capacity detail and easily solved with pooling. The real problem is ownership: rules about what a valid post is, and side effects like publishing events, live in three code bases. Making the post service the only writer, with others using its API or its events, fixes that. Reading another service's data through a replica or events is fine; it is shared writing that causes the damage. The database technology is irrelevant to the ownership question.
```

## Diagram Legibility & Data-Flow Labels {#d9-diagram-legibility}

**Diagram legibility** is how quickly someone who did not draw the diagram can read the story from it: what the user does, where the request goes, what is stored where, and what happens later. **Data-flow labels** are the words on the arrows that make that possible - what travels on the arrow, and whether the sender waits. An unlabelled arrow says only "these two things are connected", which is true of almost any two boxes. In an interview the diagram is shared working memory: the interviewer uses it to steer and to remember what you said, so a diagram they cannot read wastes the most valuable ten minutes of the session.

### Rules that make diagrams readable

1. **Flow in one direction.** Put clients on the left (or top) and data on the right (or bottom), with services between. Requests travel left to right; responses are implied. Arrows that run backwards should be rare and meaningful (a callback, a replication stream).
2. **Label every arrow** with what flows (`GET /feed`, `PostCreated`, `photo bytes`, `replication`) and, where it is not obvious, the mode. A consistent visual code helps: **solid for synchronous**, **dashed for asynchronous or background**.
3. **Use shapes consistently.** Rectangles for stateless services, cylinders for databases and stores, a distinct shape for queues and logs. A reader then sees at a glance where state lives.
4. **Number the steps of the critical paths.** "1. GET /feed, 2. read feed cache, 3. hydrate posts" turns the diagram into a script you can talk through, and the interviewer can say "go back to step 3".
5. **Keep to about 5-12 boxes.** Group related things: "workers" rather than four worker types; "Posts DB (primary + 2 replicas)" rather than three cylinders. Expand a box only during a deep dive, preferably in a separate small diagram.
6. **Show read and write paths separately when they differ.** Either two diagrams, or one diagram traced twice with different numbering. A tangle of 20 arrows that mixes both is the most common unreadable diagram.
7. **Annotate the numbers that justify boxes.** "20k reads/s", "99% hit", "52k inserts/s at peak", "200 GB". These connect the diagram back to your estimates.
8. **Name roles, not products, unless the product matters.** "Cache" or "event log" is fine; if you write "Kafka", be ready to say why its properties (partitioned, replayable log) matter here.

### Before and after

Here is a diagram that is technically correct but hard to read.

```mermaid title="Hard to read: unlabelled, mixed, no direction"
flowchart TB
  A["Client"] --- B["Service"]
  B --- C[("DB")]
  B --- D["Cache"]
  B --- E["Queue"]
  E --- F["Worker"]
  F --- D
  F --- C
  A --- G["CDN"]
  G --- H["Storage"]
  F --- H
```

Every connection is a plain line: you cannot tell who calls whom, what flows, or what the user waits for. "Service" hides four jobs. Both the service and the worker write the database, and nothing says why.

And here is the same system drawn with the rules applied, showing only the write path.

```mermaid title="Readable: labelled, directional, numbered write path"
flowchart LR
  C["Client"] -->|"1. upload photo (presigned PUT)"| OS[("Object storage")]
  C -->|"2. POST /posts (sync)"| PS["Post service"]
  PS -->|"3. tx: post row + outbox row"| PDB[("Posts DB")]
  PDB -.->|"4. relay: PostCreated"| Q[["Event log"]]
  Q -.->|"5. consume"| W["Workers"]
  W -->|"6a. thumbnails"| OS
  W -->|"6b. append to followers' feeds"| FC[("Feed cache")]
```

Notice how the numbering makes the commit point visible (step 3 is the last solid step), the dashed arrows show exactly where the user stops waiting, and each store has a single labelled writer in this view.

### Narrating the diagram

A legible diagram is half the job; the other half is the narration. A good pattern for each path is: **trigger, hops, commit or response, then background**. For example: "A user opens the app; the client calls `GET /feed` through the gateway, which checks the token and the rate limit; the feed service reads 20 post ids from the feed cache - one key per user, 99% hit rate - and hydrates them from the post cache, falling back to a replica; the response is about 20 KB, and images load separately from the CDN. Nothing on this path writes." Thirty seconds, and the interviewer knows the path, the latency budget and the load on each store.

### Tooling in real teams

Teams often use the **C4 model** (context, containers, components, code - four zoom levels of architecture diagram, proposed by Simon Brown) to keep diagrams at a consistent level of detail; the interview HLA corresponds roughly to its "container" level. Diagrams-as-code tools such as Mermaid keep diagrams in version control next to the design document, so they are reviewed and updated like code.

```quiz
Q: Halfway through your HLA the interviewer says "I can't tell which of these calls the user waits on." What is the best fix?
- [ ] Add more boxes so each step has its own component
- [ ] Switch to naming specific cloud products on every box
- [x] Mark synchronous arrows solid and asynchronous ones dashed, label each with what flows, and number the steps of the critical path
- [ ] Explain verbally and leave the diagram as it is, since diagrams are informal
> The question is about flow and waiting, which arrow style and labels answer directly; numbering makes the path traceable. More boxes make the diagram harder to read. Product names say nothing about who waits. Verbal explanations are forgotten, while the diagram stays on the board for the rest of the interview - it should carry the answer.
```

## Failure walkthroughs across the whole HLA

The nested sections each walked through one failure. In an interview you should be able to point at **any** box and say what happens when it fails. A compact way is a table, built by walking the diagram left to right.

| Component fails | Read path effect | Write path effect | Mitigation already in the HLA |
|---|---|---|---|
| CDN edge or region | Images slow or missing for some users | None | Multiple CDN edges; origin fallback; placeholder images |
| One gateway or service instance | None visible; load balancer removes it | In-flight requests fail and are retried | Stateless instances in several AZs; health checks |
| Feed cache node | Slower feeds for keys on that node | Fan-out inserts for that node fail and are retried | Cache replicas; rebuild on miss with coalescing |
| Posts DB primary | Reads continue from replicas | Writes fail for one or two minutes during failover | Synchronous standby; client retries with idempotency key |
| Event log | None | Posts commit; outbox rows accumulate unsent | Outbox relay resumes when the log returns |
| Workers | Followers do not see new posts; posters still see their own | None for the poster | Lag alert; idempotent consumers; queue retention |
| Notification provider | None | None | Retries with backoff; dead-letter queue |

Read the table as a test of the HLA itself: each row's mitigation points to a box or a label already on the diagram. If a row's answer is "I would need to add something", that is a gap to fix. [[d9-failure-handling]] and [[d9-deep-dives]] take this further.

## In real systems

A design document at most companies has an architecture section that looks very much like an interview HLA: a context diagram, a container-level diagram, a walk through the main request flows, a list of components with owners, and a section on data flow and storage. The difference is depth around the edges: real documents also cover migration from the current system, rollout, cost and operational readiness ([[d7-production-readiness]]).

Some patterns from production carry straight into the interview:

- **Separate read and write models** when their shapes differ sharply. Snapshot's feed cache is a read model built from post events; at larger scale this is called command query responsibility segregation (CQRS) and pairs naturally with change data capture ([[d5-cdc-materialized-views]]).
- **Edge-heavy designs.** Media-heavy products push as much as possible to the CDN, including signed URLs for private content, so the origin sees a tiny fraction of byte traffic ([[d5-static-dynamic-cdn]]).
- **Asynchronous by default for side effects.** Mature systems treat notifications, search indexing, analytics and emails as consumers of domain events, so adding a new side effect means adding a consumer, not editing the write path.
- **Ownership in code.** Many organisations record a service's owning team in a service catalogue, and the paging system routes alerts to that team. "Who owns this box?" has a literal answer.

## Trade-offs and alternatives

| Decision | Option A | Option B | Choose A when... | Choose B when... |
|---|---|---|---|---|
| Feed assembly | Precompute on write (fan-out) | Assemble on read (fan-in) | Reads far outnumber posts and most authors have modest followings | Follower counts are huge or feeds are rarely read |
| Side effects of a write | Synchronous in the request | Asynchronous via events | The response must reflect the result, and the step is fast and reliable | The step is slow, bursty, retried or produces derived data |
| Event publishing | Dual write | Transactional outbox or CDC | Losing an occasional event is acceptable (rarely true) | Every committed change must produce its event |
| Media bytes | Through your services | Direct to object storage via presigned URLs, served by CDN | Files are tiny and need inline processing | Files are large or bandwidth is high |
| Data ownership | Shared database across services | One owner per store | A modular monolith with clear module boundaries | Independent services and teams |
| Diagram scope | One combined diagram | Separate read and write diagrams | The paths share most components | The paths diverge (different stores or async steps) |

The latency, consistency and cost dimensions run through all of these. Moving work off the synchronous path lowers latency and raises burst tolerance, but turns "done" into "eventually done" and adds operational surface (queues, consumers, lag alerts). Precomputing reads makes them cheap and fast but multiplies write work and storage. Every arrow you make asynchronous is an arrow whose failure is silent unless you monitor it.

## Common mistakes

- **Drawing boxes before requirements and numbers.** The HLA then has a cache "because systems have caches". Fix: justify each box by a requirement or a number.
- **Thirty microservices on the first diagram.** It signals pattern-matching, not design, and leaves no time for depth. Fix: 5-12 boxes; group; expand only in deep dives.
- **Unlabelled arrows.** The interviewer cannot tell what flows or who waits. Fix: label every arrow; solid for sync, dashed for async.
- **One "database" box for everything.** It hides the read/write split, ownership and the choice of store per data type. Fix: name stores by data (posts, follows, feed cache, photos) and mark primary and replicas where load demands.
- **Everything synchronous.** Thumbnails, fan-out and emails inside the request make posting slow and fragile. Fix: put the commit point on the sync path and everything else behind a queue.
- **Dual writes to database and queue.** Silent lost events on crashes. Fix: transactional outbox or CDC.
- **Async with no consumer story.** "Put it on Kafka" without idempotent consumers, retries, dead-letter handling and lag alerts. Fix: say all four for every queue on the diagram.
- **Several writers per store.** Fix: one owning service per store; others use its API or events.
- **Not narrating the paths.** A diagram without the read and write walk-throughs is a picture, not a design. Fix: trace both critical paths, out loud, with numbers.

## Interview perspective

Interviewers use the HLA phase to see whether you can turn requirements into a working system and whether your design is grounded in the numbers. They are watching for three things: that every box has a reason, that you can trace the important requests through it, and that you know which parts the user waits for.

> [!INTERVIEW] What a strong HLA narration sounds like
> "Let me start with posting, since it's the write that must never be lost. The client uploads the photo straight to object storage with a presigned URL, then calls POST /posts with an idempotency key. The post service writes the post and an outbox row in one transaction on the primary - that's the commit point, and we return 201. Everything after that is async: a relay publishes PostCreated, and workers make thumbnails, fan out to followers' feed caches and send notifications. Peak is about 175 posts a second but 52,000 feed inserts, which is why fan-out is async and goes to the cache, not the database. Now the read path: GET /feed reads the user's post ids from the feed cache - one key, 99% hit - hydrates from a post cache and replicas, and images come from the CDN. That keeps database reads around 200 a second at 20,000 requests."

Questions to expect, and what a strong answer covers:

- **"Walk me through what happens when a user opens the app."** Every hop of the read path, what is cached, the hit-ratio assumption and the resulting database load, where images come from.
- **"What happens when a user posts?"** The commit point, idempotency, the outbox, and what is asynchronous.
- **"Why is this a queue and not a direct call?"** Latency, burst absorption, isolation from slow or failing consumers - and what it costs (eventual visibility, idempotency, lag monitoring).
- **"Which part of this breaks first at 10x?"** Point at the box your estimate says is closest to its limit (here, fan-out volume and the feed cache) and say how it scales.
- **"Who writes to this table?"** One owner, and how others get the data.

Follow-ups interviewers push on: "The poster refreshes and doesn't see their post - why, and how do you fix it?" (asynchronous fan-out; merge own posts on read). "A celebrity with 50 million followers posts - what happens to your fan-out?" (hybrid push/pull; see [[d10-feed-celebrity]]). "The queue is down - can users still post?" (yes, with the outbox). "Your cache restarts empty at peak - what happens to the database?" (stampede; coalescing and limits).

Mistakes that cost candidates: skipping the diagram and talking abstractly; drawing a generic diagram unconnected to the problem's numbers; failing to separate the read and write paths; claiming "it's all async" for a step the response depends on; and treating the HLA as finished when it is drawn rather than when the paths have been traced through it.

## Practice

### Easy: place the boundary

For an online shop's "place order" request, mark each step synchronous or asynchronous and justify it: (a) check that the items are in stock and reserve them; (b) charge the card; (c) send the confirmation email; (d) update the "customers also bought" recommendations; (e) write the order row; (f) notify the warehouse system.

> [!HINT] Hint
> Ask what the response "Order placed" must guarantee at the moment it is sent.

> [!HINT] Solution
> (a) Synchronous: the response promises the items, so the reservation must be committed first. (b) Usually synchronous: the user must be told now if the card is declined. (Some shops authorise synchronously and capture later, which is a valid refinement.) (e) Synchronous: the order row, together with an outbox event, is the commit point. (c) Asynchronous: the email can follow seconds later and can be retried. (d) Asynchronous: derived data that may lag by minutes or hours. (f) Asynchronous via an event from the outbox: the warehouse system may be slow or down, and the order should still be accepted; the event is retried until delivered.

### Medium: trace and estimate a read path

A URL shortener serves 100,000 redirects per second at peak. Each redirect looks up a short code to get the long URL. Codes are never edited after creation. The team proposes: load balancer, redirect service, a cache with a 98% hit ratio, and a database. Draw the read path, estimate database reads per second, and say what changes if you add a CDN or edge cache that serves 70% of redirects.

> [!HINT] Hint
> Database load = requests reaching the service x miss ratio. Immutable data is easy to cache anywhere.

> [!HINT] Solution
> **Path:** client, then `GET /abc123` to load balancer, then redirect service, then cache lookup `code -> URL`; on a miss the service queries the database and fills the cache; it responds `301` or `302` with the `Location` header. **Load without an edge cache:** 100,000 x 0.02 = 2,000 database reads/s - manageable with a couple of replicas. **With an edge cache serving 70%:** only 30,000/s reach the service, and 30,000 x 0.02 = 600 database reads/s. Because codes are immutable, cached entries never go stale, so long TTLs are safe; the only staleness issue is deleted or abusive links, handled by a purge. One subtlety: a `301` may be cached by browsers indefinitely, which removes the request entirely but also removes your ability to count clicks; many shorteners use `302` for that reason. See [[d10-url-shortener]].

### Hard: design the HLA for ride receipts and trip history

A ride-hailing app must (1) record trip events (start, GPS points every 4 seconds, end) from 500,000 concurrent active trips; (2) show a rider their completed trip with a map and fare within 10 seconds of the trip ending; (3) let riders browse trip history; (4) email a receipt. Produce the HLA: components with responsibilities and owners, the critical write path with its commit point, the sync/async boundaries, the critical read path for trip history, a failure walkthrough for the event pipeline, and estimates for event rate and storage.

> [!HINT] Hint
> Separate the high-volume location stream from the low-volume trip lifecycle. Ask which writes must be durable before acknowledging and which can be batched.

> [!HINT] Solution
> **Estimates.** 500,000 trips / 4 s = 125,000 location events/s. At about 100 bytes each, that is 12.5 MB/s, about 1 TB per day if all are kept. Trip lifecycle events are tiny in comparison: if an average trip lasts 20 minutes, about 500,000 / 1,200 s = about 420 trips end per second.
>
> **Components.** Driver app; ingestion gateway (authenticate, rate-limit, accept batches of GPS points); a partitioned **event log** keyed by trip id (durable, ordered per trip); **trip service** (owns the trips table: state machine created, started, ended, fare); **location archiver** workers (own compressed route objects in object storage); **receipt workers** (own the email log); **history service** (serves trip history, reading the trips table and route objects); CDN for map tiles.
>
> **Write paths.** GPS points: the gateway appends to the event log and acknowledges after the log's replicated write - that is the commit point for location data; no database write per point. Trip end: the driver app calls `POST /trips/{id}/end` with an idempotency key; the trip service, in one transaction, sets the state to ended, computes or stores the fare, and writes an outbox row `TripEnded`. Commit point: that transaction.
>
> **Async boundaries.** Archivers consume location events, buffer per trip, and on `TripEnded` write a compressed route object (a 20-minute trip is about 300 points, roughly 30 KB raw and a fraction of that after delta encoding and compression) and record its key in the trip row through the trip service's API. Receipt workers consume `TripEnded`, wait for the route object (or render without a map after a timeout), and send the email idempotently by trip id.
>
> **Read path.** `GET /trips?cursor=` hits the history service, which runs an index range scan on `(rider_id, ended_at desc)` on a replica, returning summaries; the detail view fetches the route object via a signed CDN URL. Within 10 s of trip end, the rider's own read can be routed to the primary to avoid replica lag.
>
> **Failure walkthrough.** If the archivers stop, the trip still ends and the fare is shown (from the trip service); the map is missing until archivers catch up from the log, which is why log retention must exceed the worst expected outage (say 3-7 days). If the log is unavailable, drivers' apps buffer GPS points locally and upload later; trip start and end still work because they go to the trip service and outbox. Lag alerts on the archiver and receipt consumers detect both cases.

## Quick revision {#quick-revision}

- The HLA is the main diagram: 5-12 components, labelled arrows, tied to requirements and capacity numbers. Build it use case by use case, simplest first.
- Layers: client, edge (DNS, CDN, WAF), ingress (load balancer, gateway), stateless services, caches, data (primary, replicas, object storage), async (queue/log, workers), derived data (search, analytics).
- Critical read path: the most frequent or latency-sensitive read. Trace every hop. Database load = request rate x miss ratio. p50 is set by hits; p99 by misses until the miss rate is about 1% or less.
- Cache-aside: the service reads the cache and, on a miss, queries the database and fills the cache. Replicas are read directly; replication flows primary to replica in the background.
- Critical write path: the write that must not be lost or duplicated. Identify the commit point; make the write idempotent with a client-generated key stored in the same transaction.
- Dual writes lose events on crashes. Use a transactional outbox or CDC; consumers must be idempotent because events can be delivered twice.
- Sync/async boundary: sync up to the commit point; async for slow, bursty, unreliable or derived work. Async buys latency and burst absorption; costs eventual visibility, idempotency, retries, DLQs and lag monitoring.
- Size workers with Little's law: concurrency = throughput x time per item.
- One job per component; stateless services; one owning writer per data store; others use its API or events.
- Legibility: one flow direction, every arrow labelled with what flows, solid for sync and dashed for async, consistent shapes, numbered critical-path steps, separate read and write paths, numbers annotated.
- For every box, know what happens when it fails, and point at the mitigation on the diagram.

## Key takeaways {#key-takeaways}

- The HLA is how you prove the design works: every requirement traced through named components, every component justified by a requirement or a number.
- The critical read path decides latency and data-tier load; caches, CDNs and precomputation exist to keep most reads off the database.
- The critical write path is designed around its commit point: durable before the response, idempotent under retries, and safe against crashes through an outbox.
- The synchronous/asynchronous boundary is the most important line on the diagram: it sets what the user waits for, what "done" means, and where failures stay invisible unless monitored.
- Clear ownership - one job per component, one writer per store - keeps invariants in one place and makes the system explainable and changeable.
- A legible diagram with labelled, directional, numbered flows turns ten minutes of drawing into shared working memory for the rest of the interview.
