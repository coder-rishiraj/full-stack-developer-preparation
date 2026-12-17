---
summary: Every system design starts by turning a vague request into requirements you can design against — what the system must do, how well it must do it, what the traffic and data look like, and what is deliberately left out. This lesson teaches how to write functional and non-functional requirements, set measurable targets (SLOs), describe a workload in numbers, reason about the latency–freshness–availability–cost trade-offs those numbers force, and state scope and assumptions so a design can be judged fairly.
difficulty: beginner
minutes: 65
objectives:
  - Write functional requirements as a short, prioritised list of user-visible behaviours, and separate them from non-functional requirements
  - Turn vague qualities such as "fast" and "always up" into measurable SLIs and SLOs, and compute the error budget they allow
  - Describe a workload by its read/write mix, access patterns, data shape, skew and peak, and explain which design choices each property drives
  - Compare designs on latency, freshness, availability and cost, and choose the trade-off a given product needs
  - State scope, assumptions and explicit non-goals so that a design is checkable and an interview stays on the important problems
---

## Introduction

"Build us a photo-sharing app." An engineer who starts drawing servers after hearing that sentence is designing blind. Is it for ten friends or ten million strangers? Do photos ever get deleted? Does a new photo have to appear in followers' feeds within a second, or is a minute fine? Is losing a photo a minor annoyance or a lawsuit? Each answer changes the design, and some answers change it completely.

**Requirements** are the answers to those questions, written down. They come in two kinds. **Functional requirements** say *what* the system does — "users can upload a photo", "users see a feed of photos from people they follow". **Non-functional requirements** say *how well* it must do it — how fast, how available, how durable, how consistent, at what scale and at what cost. Alongside them sit **constraints** (things you cannot change, such as a budget, a regulation or an existing database), **assumptions** (things you decide to treat as true so you can move on) and **non-goals** (things you explicitly will not build).

This lesson teaches each of those, in the order you would use them in a real design or an interview. It builds on [[d4-system-design-foundations]], which argued that every component must be justified by a requirement. Here you learn to produce the requirements that do the justifying.

## Before you start

- **System design foundations** — what components, data flow and the four design goals are. See [[d4-system-design-foundations]].
- **Basic arithmetic with large numbers** — multiplying and dividing by 86,400 (seconds in a day) and by powers of ten. The estimation module goes deeper: [[d8-estimation-method]].
- **Caching at the level of "a fast copy of data that can go out of date"** — used in the trade-off section. See [[d5-caching]] if the idea is new.

## The intuition: an architect's brief

Before an architect draws a house, they write a **brief** with the client. How many bedrooms (what the house must provide)? How warm in winter, how quiet, how accessible for a wheelchair (how well it must perform)? What is the plot size and the budget, and what does the local planning law forbid (constraints)? What can be assumed — that mains water is available, that the ground is stable? And what is not part of the job — the garden is someone else's problem (non-goals).

A house built without a brief is not "flexible"; it is wrong in ways nobody can check. The brief is also what lets anyone judge the drawing later: you cannot say a design is good or bad except against what it was meant to do.

Software requirements play the same role, with one difference the analogy hides: software load changes by orders of magnitude over a system's life, so the brief must include numbers about the future (growth) as well as the present, and must say which ones are guesses.

## Functional requirements {#d4-functional-requirements}

A **functional requirement** describes a behaviour the system must provide to a user or to another system, stated in terms of what the user does and what they get back — not in terms of technology. "Users can share a photo with their followers" is a functional requirement. "Photos are stored in S3" is not; it is a design decision that might satisfy one.

### How to write them

Good functional requirements share four properties:

- **User-visible.** Each one starts from an actor and an action: "A user can...", "An admin can...", "The system sends...".
- **Specific enough to test.** "Users can search" is vague. "Users can search photos by caption keyword and see the newest matches first" can be checked.
- **Prioritised.** Real products have dozens of features; a design must focus on the few that shape the architecture. In an interview, three to five **core** requirements is the right number.
- **Free of solutions.** Keep "how" out, so that design choices remain open.

Here is a worked set for the photo-sharing prompt, after a short conversation with the "client".

| # | Requirement | Priority | Why it shapes the design |
|---|---|---|---|
| F1 | A user can upload a photo (up to 10 MB) with a caption | Core | Large binary writes; needs storage built for files |
| F2 | A user can follow and unfollow other users | Core | Creates a relationship graph the feed depends on |
| F3 | A user sees a feed of recent photos from people they follow, newest first | Core | The hardest read: combines many users' data per request |
| F4 | A user can like a photo and see its like count | Core | High-rate small writes on popular items |
| F5 | A user can search photos by caption | Nice to have | Needs a different index; can be deferred |
| F6 | Direct messages between users | Out of scope | A separate system (see [[d10-chat]]) |

The "why it shapes the design" column is the habit to build. A requirement that does not change the design much (editing your display name) can be mentioned and parked. A requirement that drives a whole component (the feed) deserves the time.

### Finding the core requirements

Three questions surface the requirements that matter:

1. **What is the one thing a user comes here to do?** For a photo app, it is viewing the feed. That is the path to optimise.
2. **What creates data, and what reads it?** List the writes (upload, follow, like) and the reads (feed, profile, search). Each read must be served from data some write created — this pairs up the flows you will design.
3. **What would make the product useless if it were missing?** That is a core requirement. Everything else can be "nice to have".

### Edge cases are requirements too

Some functional requirements hide in edge cases, and they change designs. What happens when a user deletes a photo — must it vanish from every follower's feed immediately? Can a user make their account private, and does that apply to photos already in other people's feeds? What happens to a celebrity with 50 million followers when they post? Asking one or two of these shows depth; asking twenty wastes the session. Pick the ones that would change your architecture.

```quiz
Q: Which of these is a well-written functional requirement for a ride-hailing app?
- [ ] The system uses WebSockets for driver locations
- [ ] The app must be fast
- [x] A rider can see nearby available drivers on a map, updated every few seconds
- [ ] Driver locations are stored in Redis with geospatial indexes
> A functional requirement names an actor, an action and an observable result, without choosing technology. WebSockets and Redis are design decisions that might satisfy the requirement, and "fast" is a non-functional quality that needs a number before it is useful. "Updated every few seconds" is borderline non-functional, but stating it alongside the behaviour is acceptable and useful.
```

## Non-functional requirements and SLOs {#d4-non-functional-requirements}

A **non-functional requirement** (NFR) states how well the system must perform its functions: how fast, how available, how durable, how consistent, how secure, at what scale and within what cost. Functional requirements decide which components exist; non-functional requirements decide how those components are built, how many there are and where they run. Two systems with identical features — a hobby photo site and a large social network — differ almost entirely in their NFRs.

### The usual categories

| Category | Question it answers | Example target |
|---|---|---|
| Scale | How much load, now and in two years? | 50 M daily active users, 1,500 feed reads/s at peak |
| Latency | How long may a request take? | Feed loads with p99 under 300 ms |
| Availability | What share of the time must it work? | Feed available 99.95% of each month |
| Durability | How likely is stored data to be lost? | An uploaded photo is never lost once acknowledged |
| Consistency | How fresh must reads be? | A user always sees their own new post; followers may see it within 10 s |
| Security and privacy | Who may see what; what regulation applies? | Private accounts' photos visible only to approved followers |
| Cost | What may it cost to run? | Under a stated monthly infrastructure budget |

Not every system needs every row, and an interview usually focuses on three or four. The art is choosing the ones that **conflict** in this system, because that is where design decisions live. For a photo feed, the conflict is usually latency and availability against freshness. For a payment system, it is consistency and durability against latency.

### From adjectives to numbers: SLIs, SLOs and SLAs

"Fast" and "highly available" cannot be designed against or checked. Turning them into numbers takes three linked terms, defined fully in [[d7-sli]], [[d7-slo]] and [[d7-sla]]:

- A **service level indicator (SLI)** is a measurement of behaviour users care about. Example: the fraction of feed requests that return successfully in under 300 ms.
- A **service level objective (SLO)** is a target for an SLI over a time window. Example: 99.9% of feed requests in each 30-day window succeed in under 300 ms.
- A **service level agreement (SLA)** is a contract with customers that says what happens — usually a refund or credit — if a stated level is missed. SLAs are normally looser than internal SLOs so the team has warning before money is at stake.

Writing NFRs as SLOs forces useful precision. It makes you say *which* operation (feed reads, not "the system"), *which* percentile (p99, not average), and *over what window*. It also produces an **error budget**: the amount of failure the target allows. An SLO of 99.9% over 30 days allows 0.1% of that window to be bad:

- 30 days = 30 × 24 × 60 = 43,200 minutes.
- 0.1% of 43,200 = **43.2 minutes** of full outage, or the equivalent in partially failed requests.

That number changes behaviour. A team with 43 minutes a month cannot afford a deployment process that takes the service down for 10 minutes each week. A team with a 99% SLO (about 7.2 hours a month) can. The step from 99.9% to 99.99% (4.3 minutes a month) usually means redundancy across data centres and fully automated failover — a far more expensive design. That is why the right SLO is the lowest one users will be happy with, not the highest one you can imagine.

### Durability is not availability

These two are easy to confuse and lead to different designs. **Availability** is whether you can reach the data right now. **Durability** is whether the data still exists at all. A photo service can be unavailable for an hour (bad) and lose nothing; or it can be available all year and quietly lose 0.01% of photos to disk failures (often much worse, because it is permanent). Durability is achieved by keeping several copies on independent hardware, ideally in separate locations, and by backups. Large object stores advertise very high design durability — Amazon S3, for example, states a design target of 99.999999999% ("eleven nines") for objects over a year — but such figures are design targets from the provider, not guarantees against every cause of loss, such as a bug or an accidental delete in your own code.

### Consistency as a requirement

Consistency, in this sense, is how fresh and how ordered the data a user reads must be. It deserves its own careful lesson ([[d4-consistency]]), but at the requirements stage you only need to ask plain questions:

- After I post, must *I* see my post immediately? (Almost always yes — see [[d5-read-after-write]].)
- Must *everyone else* see it immediately, or within seconds, or within minutes?
- Can two users ever see different like counts for the same photo? For how long?
- Is there anything where a stale read causes real harm — a double booking, an overdrawn balance?

The answers tell you where strong guarantees are required (bookings, balances, inventory) and where **eventual consistency** — copies agree after a short delay — is acceptable (feeds, like counts, view counters). Most products need both in different places, and saying which is which is a strong design signal.

```quiz
Q: A service has an SLO of 99.95% successful requests per 30-day window. Roughly how much full downtime does its error budget allow per window?
- [ ] About 4 minutes
- [x] About 22 minutes
- [ ] About 3.6 hours
- [ ] About 43 minutes
> The budget is 0.05% of the window. 30 days is 43,200 minutes, and 0.0005 × 43,200 = 21.6 minutes. 43 minutes is the budget for 99.9%; about 4 minutes is 99.99%; 3.6 hours is 99.5%. The budget can also be spent on partial failures — for example 1% of requests failing for about 36 hours.
```

## Read/write mix, access patterns and data shape {#d4-workload-shape}

The **workload shape** is a description, in numbers and patterns, of how a system will actually be used: how many reads compared with writes, which queries are made and how often, how big and how structured the data is, how unevenly the load falls across items and across time. It matters because two systems with the same request rate can need completely different designs. A system doing 10,000 key lookups per second needs a different store from one doing 10,000 full-text searches per second.

### The properties to pin down

| Property | What to ask | What it drives |
|---|---|---|
| Read/write ratio | How many reads for every write? | Read-heavy → caches, replicas, CDNs. Write-heavy → append-friendly storage, partitioning, batching |
| Access patterns | Which queries? By key, by range, by time, by text, by location, aggregations? | The data model and the indexes or specialised stores you need |
| Data size and growth | How big is one item, how many items, growth per day, retention? | Storage choice, partitioning, archival |
| Data shape | Fixed fields or flexible documents? Many relationships? Large blobs? | Relational vs document vs object storage ([[d5-polyglot-persistence]]) |
| Skew | Are some keys or users far hotter than others? | Hot partitions, cache effectiveness, special handling for celebrities |
| Time pattern | Daily peaks, spikes (ticket launches, live events), seasonality? | Peak capacity, autoscaling, queues to absorb bursts |
| Fan-out | Does one action trigger many others? (one post → millions of feeds) | Whether work is done on write or on read ([[d10-feed-fanout-write-read]]) |

### Hands-on: turn assumptions into workload numbers

Here is the photo-sharing app's workload, computed from stated assumptions. Change any assumption and run it again — that is exactly what happens in a design review when someone challenges a number.

```js title="photo-workload.js"
// Turn stated assumptions into the numbers that drive design decisions.
const assumptions = {
  dailyActiveUsers: 2_000_000,
  photosPostedPerUserPerDay: 0.5,
  feedViewsPerUserPerDay: 20,
  photosPerFeedView: 10,
  avgPhotoBytes: 300_000,         // after compression, one size only
  metadataBytesPerPhoto: 500,
  peakToAverage: 3,               // evening peak is ~3x the daily average
  retentionYears: 5,
};

const SECONDS_PER_DAY = 86_400;
const a = assumptions;

const writesPerDay = a.dailyActiveUsers * a.photosPostedPerUserPerDay;
const readsPerDay = a.dailyActiveUsers * a.feedViewsPerUserPerDay;
const avgWriteQps = writesPerDay / SECONDS_PER_DAY;
const avgReadQps = readsPerDay / SECONDS_PER_DAY;
const photoBytesPerDay = writesPerDay * a.avgPhotoBytes;
const egressBytesPerSecPeak =
  (avgReadQps * a.peakToAverage) * a.photosPerFeedView * a.avgPhotoBytes;
const metadataTotal = writesPerDay * 365 * a.retentionYears * a.metadataBytesPerPhoto;
const photoTotal = photoBytesPerDay * 365 * a.retentionYears;

const fmt = (n) => Math.round(n).toLocaleString('en-US');
const gb = (b) => (b / 1e9).toFixed(1) + ' GB';
const tb = (b) => (b / 1e12).toFixed(1) + ' TB';

console.log('feed reads  : avg', fmt(avgReadQps), 'QPS, peak', fmt(avgReadQps * a.peakToAverage), 'QPS');
console.log('photo posts : avg', fmt(avgWriteQps), 'QPS, peak', fmt(avgWriteQps * a.peakToAverage), 'QPS');
console.log('read:write  :', fmt(readsPerDay / writesPerDay), ': 1');
console.log('new photos  :', gb(photoBytesPerDay), 'per day');
console.log('5-year store:', tb(photoTotal), 'photos +', gb(metadataTotal), 'metadata');
console.log('peak egress :', (egressBytesPerSecPeak * 8 / 1e9).toFixed(1), 'Gbit/s of images');
```

```output
feed reads  : avg 463 QPS, peak 1,389 QPS
photo posts : avg 12 QPS, peak 35 QPS
read:write  : 40 : 1
new photos  : 300.0 GB per day
5-year store: 547.5 TB photos + 912.5 GB metadata
peak egress : 33.3 Gbit/s of images
```

Each line points at a design decision, and that is the reason to compute it:

- **1,389 feed reads per second at peak** is well within what a few application servers and a cache handle. Feed *computation* (merging posts from everyone you follow) is the hard part, not raw request rate.
- **35 writes per second** is tiny for metadata. Write scaling is not this system's problem.
- **40 reads per write** says read-optimise: precompute or cache feeds, replicate metadata for reads.
- **Under 1 TB of metadata in five years** fits on one well-provisioned database server with replicas. No sharding is needed for metadata on these numbers.
- **547 TB of photos** does not belong in a database at all. It belongs in object storage ([[d5-object-storage]]).
- **33 Gbit/s of image traffic at peak** is the real scaling problem. Serving that from your own application servers would be expensive and slow for distant users; it is the textbook case for a CDN ([[d5-cdn]]).

Notice the result: the numbers moved the design's attention from "scale the database" (not needed) to "serve images from the edge" (essential). That is what workload analysis is for. [[d8-dau-to-qps]] and [[d8-storage]] practise this arithmetic further.

### Access patterns decide the data model

The read/write ratio tells you *how much*; access patterns tell you *what kind*. List each query with its rough frequency:

| Query | Frequency | Pattern | Implication |
|---|---|---|---|
| Get photo by ID | Very high | Point lookup by key | Any store; cache-friendly |
| Feed: newest photos from people I follow | Very high | Many-key merge, sorted by time | Precomputed per-user feed lists, or a fan-out design |
| Photos by one user, newest first | High | Range scan by (user, time) | Index or partition key on user, sorted by time |
| Who follows user X | Medium | Graph adjacency list | Relationship table indexed both ways |
| Search captions for "sunset" | Low | Full-text | A search index ([[d5-search]]), not the main store |
| Daily uploads per country | Rare | Aggregation | Offline analytics, not the serving path |

Designing the data model from this list ([[d5-access-patterns]]) produces indexes that match real queries. Designing it from the entities alone often produces a beautiful schema that cannot serve the feed quickly.

### Skew: the average lies

Averages describe a workload where everything is equally popular. Real workloads are **skewed**: a small fraction of items gets most of the traffic. A celebrity's post is read millions of times; most posts are read a handful of times. Skew cuts both ways. It makes caches effective — caching the hottest 1% of items might serve most reads. It also creates **hot spots** — the single partition holding the celebrity's data receives far more load than the average suggests ([[d4-hot-partitions]]). Always ask: "What is the most popular single item, and how much traffic does it get?"

## Latency, freshness, availability and cost trade-offs {#d4-latency-freshness-cost}

Once the requirements are numbers, they start to conflict. Four qualities collide in almost every system: **latency** (how quickly a user gets an answer), **freshness** (how up to date that answer is), **availability** (whether they get an answer at all when something is broken) and **cost** (what it takes to provide all that). You can usually buy any two or three cheaply; buying all four at a high level is expensive or impossible. The design work is deciding, per feature, which ones matter.

### Why they conflict

The conflicts have physical causes, which is why no clever technology removes them.

- **Latency against freshness.** The fastest answer comes from a copy near the user — a cache, a replica, a CDN. A copy is, by definition, something that may lag behind the original. Making the copy always fresh means checking with the original, which costs a round trip and brings the latency back.
- **Availability against freshness.** When the network between two data centres fails, a server that cannot reach the latest data has two options: answer with what it has (available but possibly stale) or refuse to answer (fresh but unavailable). This choice, formalised as the CAP theorem and extended by PACELC, is taught in [[d4-cap]] and [[d4-pacelc]].
- **Everything against cost.** Lower latency needs more servers in more places and more memory for caches. Higher availability needs redundant copies and spare capacity. Fresher data needs more coordination traffic. Every improvement is paid for in machines, bandwidth or engineering time.

### Hands-on: one cache, five freshness settings

The simulation below makes one of these trade-offs concrete. A database holds 2,000 items with a skewed popularity. For 10 simulated minutes, 1,000 reads and about 10 writes arrive each second, interleaved. Reads go through a cache whose entries expire after a **time to live (TTL)**. For each TTL it reports how many reads per second reach the database (a proxy for cost and latency) and how many reads returned an out-of-date value (freshness). The last line adds deleting the cache entry on every write.

```js title="ttl-tradeoff.js"
// Freshness versus database load: one cache, different time-to-live settings.
function mulberry32(seed) {
  return function () {
    seed |= 0; seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

const KEYS = 2_000, SECONDS = 600, READS_PER_S = 1_000, WRITES_PER_S = 10;

function simulate(ttl, invalidateOnWrite) {
  const rand = mulberry32(7);
  const pick = () => Math.floor(KEYS * Math.pow(rand(), 3));   // skewed: few hot keys
  const dbVersion = new Array(KEYS).fill(0);
  const cache = new Map();          // key -> { version, expiresAt }
  let dbReads = 0, staleReads = 0, reads = 0;
  for (let now = 0; now < SECONDS; now++) {
    // writes and reads are interleaved within each second
    for (let op = 0; op < READS_PER_S + WRITES_PER_S; op++) {
      const k = pick();
      if (rand() < WRITES_PER_S / (READS_PER_S + WRITES_PER_S)) {
        dbVersion[k]++;
        if (invalidateOnWrite) cache.delete(k);
        continue;
      }
      reads++;
      const entry = cache.get(k);
      if (entry && entry.expiresAt > now) {
        if (entry.version < dbVersion[k]) staleReads++;
        continue;
      }
      dbReads++;
      if (ttl > 0) cache.set(k, { version: dbVersion[k], expiresAt: now + ttl });
    }
  }
  return { dbPerSecond: dbReads / SECONDS, stalePct: (100 * staleReads) / reads };
}

console.log('policy                 db reads/s   stale reads');
for (const ttl of [0, 1, 10, 60, 300]) {
  const r = simulate(ttl, false);
  console.log(`TTL ${String(ttl).padStart(3)} s              ` +
    `${r.dbPerSecond.toFixed(0).padStart(6)}      ${r.stalePct.toFixed(2).padStart(6)} %`);
}
const inv = simulate(300, true);
console.log(`TTL 300 s + invalidate ${inv.dbPerSecond.toFixed(0).padStart(6)}      ` +
  `${inv.stalePct.toFixed(2).padStart(6)} %`);
```

```output
policy                 db reads/s   stale reads
TTL   0 s                1000        0.00 %
TTL   1 s                 599        2.99 %
TTL  10 s                 155       14.07 %
TTL  60 s                  33       31.95 %
TTL 300 s                   7       59.32 %
TTL 300 s + invalidate     16        0.00 %
```

Read the table as a menu of trade-offs.

- **No cache (TTL 0)**: every read hits the database — perfectly fresh, highest load.
- **A one-second TTL** already removes 40% of database reads at the cost of about 3% of reads being up to a second old. For many features, that is a bargain.
- **Long TTLs** cut database load by over 99% but serve stale data on a large share of reads. The stale share is high here because writes, like reads, concentrate on the hot keys — the items people read most are also the ones that change most.
- **Invalidating on write** gives both low load and fresh reads in this simulation, but it is not free in real systems: every write path must know which cache keys to delete, and with many servers a delete can race with a concurrent read that refills the cache with the old value. The simulation runs one operation at a time, so it cannot show that race; [[d5-cache-invalidation]] does.

The right row depends on the requirement. A like count can live with the 60-second row. A product's price at checkout cannot use any cached row without a check against the source of truth.

### Choosing per feature, not per system

| Feature | Latency need | Freshness need | Availability need | A reasonable choice |
|---|---|---|---|---|
| Social feed | High (users scroll) | Low (seconds to minutes is fine) | High | Serve from cache or precomputed feeds; accept staleness |
| Like count | Medium | Very low (approximate is fine) | High | Cached counter updated asynchronously |
| Bank balance at transfer | Medium | Very high (must be exact) | Medium (refusing briefly beats being wrong) | Read the primary; refuse rather than guess |
| Seat booking | Medium | Very high for the final booking | Medium | Show cached availability, confirm against the source of truth |
| Product images | High | Very low (images rarely change) | High | CDN with long TTL and versioned URLs |

The general shape: **cheap and fast with stale data is right for most reads; slow and exact is right for the few operations where staleness causes harm.** Strong designs make that split explicit.

### A failure walkthrough: when the primary region goes down

The trade-offs are clearest under failure. Suppose a product runs its primary database in region A, with an asynchronously updated replica in region B, and region A becomes unreachable.

1. **Detection (seconds to a minute).** Health checks from region B and from the load balancers stop getting answers from A.
2. **The decision the requirements must already have made.** Region B's replica may be missing the last few seconds of writes, because replication was asynchronous.
   - For the **feed and likes**, the requirement said availability beats freshness, so traffic fails over to B and serves slightly old data. Users barely notice.
   - For **account balances**, the requirement said correctness beats availability. Promoting a replica that may be missing recent transfers could create money out of nothing, so transfers are paused until A returns or until an operator confirms what was lost.
3. **Recovery.** When A returns, any writes that reached A but not B must be reconciled — a step that is easy to forget and painful to do without a plan ([[d7-failover]], [[d7-rto-rpo]]).

Notice that the failure did not create these decisions. The requirements did. If nobody wrote down "balances: refuse rather than guess", the on-call engineer has to decide at 3 a.m.

## Scope, assumptions and explicit non-goals {#d4-scope-assumptions}

**Scope** is the boundary of what a design covers. **Assumptions** are facts you choose to treat as true — usually numbers or environmental conditions — so you can make progress without knowing everything. **Non-goals** are things you deliberately will not address, written down so nobody expects them. Together they make a design checkable: a reader can see exactly what problem was solved and which conditions it depends on.

### Why writing them down matters

A design that does not state its assumptions cannot be wrong, which also means it cannot be judged right. If you assume 2 million daily users and someone else assumes 200 million, you will both draw "correct" designs that look nothing alike. Stating "I'm assuming 2 million daily active users and a 40:1 read/write ratio" turns a disagreement about architecture into a disagreement about one number, which is quick to settle.

Assumptions also mark where a design will need to change. Each one is a condition; when it stops being true — users grow tenfold, or a regulation arrives — the parts of the design that depended on it must be revisited. Keeping the list makes that review possible.

### Good and bad assumptions

| Assumption | Good or bad | Why |
|---|---|---|
| "2 M daily active users, peak 3× average" | Good | Specific, checkable, drives capacity numbers |
| "Photos average 300 KB after compression" | Good | Drives storage and bandwidth; easy to correct |
| "The network is reliable" | Bad | It is false, and designs built on it fail in production ([[d4-partial-failure]]) |
| "We'll use the cloud so scale is not a concern" | Bad | Cloud capacity is purchased and finite; the design still needs numbers |
| "Clocks on all servers are perfectly in sync" | Bad | Clocks drift; ordering by wall-clock time across servers is unsafe ([[d4-distributed-time]]) |
| "Users are authenticated by an existing service" | Good | Removes a whole subsystem from scope legitimately |

The pattern: good assumptions are specific and could be measured; bad assumptions wish away one of the hard properties of distributed systems.

### Non-goals keep the design focused

Non-goals are often the most useful part of the list. For the photo app, reasonable non-goals might be: "no video in this version", "no direct messaging", "search is best-effort and may lag by minutes", "no multi-region active-active; a single region with zone redundancy". Each one removes a large design problem and states a trade-off openly. A reviewer who disagrees can say so before any work is wasted.

In an interview, non-goals are how you spend your limited time on the hard parts. Saying "I'll leave authentication, payments and analytics out of scope unless you'd like me to cover them" takes ten seconds and frees ten minutes for the feed.

### How much to ask, and when to assume

A common worry is asking too many questions. A workable rule for interviews: spend around five minutes on requirements, ask about the things that would change the architecture (scale, read/write mix, freshness, durability, the core features), and *propose* reasonable assumptions for everything else rather than asking. "I'll assume 300 KB per photo after compression — does that sound right?" is faster than "How big are photos?", and shows you know the typical values.

> [!MISTAKE] Treating requirements as a formality
> Rattling off "functional: upload, view; non-functional: scalable, available, low latency" and moving on wastes the step. "Scalable" and "available" with no numbers constrain nothing. Give each non-functional requirement a number, and say which two conflict in this system.

```quiz
Q: In a design interview for a URL shortener, which statement best uses scope and assumptions?
- [ ] "I'll design for unlimited scale so we don't need numbers."
- [ ] "I'll ask the interviewer for the exact size of every field before starting."
- [x] "I'll assume 100 M new links a month and 100 reads per link; custom domains and analytics are out of scope unless you want them."
- [ ] "Let's assume the network never fails, to keep it simple."
> Stating specific, checkable numbers and explicit non-goals gives the design a target and keeps time for the hard parts. "Unlimited scale" constrains nothing, asking about every field wastes the session, and assuming a reliable network removes exactly the failure cases the interviewer wants to discuss.
```

## In real systems

In companies, requirements live in a **product requirements document** (functional) and a **design document** (non-functional, assumptions, alternatives). SLOs are not just written; they are measured continuously from real traffic, displayed on dashboards and attached to alerts, and the error budget is used to decide whether the team ships new features or spends the month on reliability ([[d7-error-budgets]]).

Requirements also change. The photo app that assumed 2 million users may reach 50 million; a new privacy law may make "delete everything about this user within 30 days" a hard requirement. Teams that kept their assumptions written down can find every part of the design that depended on the old number. Teams that did not discover them one outage at a time.

Finally, real non-functional requirements include things interviews rarely mention but production cannot ignore: how fast you must recover from a disaster and how much data you may lose (recovery time and recovery point objectives, [[d7-rto-rpo]]), where data may legally be stored ([[d7-data-residency]]), and how long logs and records must be kept.

## Trade-offs and alternatives

The main choice at the requirements stage is how strong a guarantee to promise. Compare three levels for the same feature — showing a user's post to their followers:

| Promise | Latency | Consistency | Cost | Complexity | Failure behaviour | Choose this when... |
|---|---|---|---|---|---|---|
| Followers see it within minutes | Lowest (serve from caches and precomputed feeds) | Eventual, with long lag | Lowest | Low | Keeps serving old feeds during failures | Feeds, recommendations, counters |
| Followers see it within seconds | Low | Eventual, short lag | Moderate (more update traffic) | Moderate | Mostly keeps serving; small freshness gaps after failover | Social posts, comments, notifications |
| Everyone sees it immediately, in the same order | Higher (coordination on every write) | Strong | Highest | High | May refuse writes or reads during network partitions | Money, inventory, bookings, anything where stale reads cause harm |

A useful default is: promise the author read-your-own-writes (they always see their own post), and promise everyone else the weakest freshness the product can tolerate.

## Common mistakes

**Requirements without numbers.** "Low latency" and "high availability" constrain nothing. Every NFR needs a number, a percentile or a window.

**Designing for the average instead of the peak.** Systems fail at peak. A daily average of 500 requests per second with a 3× evening peak and a 10× launch spike needs capacity for the spike, or a plan to queue or shed it.

**Ignoring skew.** An even workload is the exception. Ask about the hottest item and the biggest user.

**One consistency level for everything.** Requiring strong consistency everywhere makes the whole system slow and fragile; allowing eventual consistency everywhere causes double bookings. Choose per feature.

**Confusing durability with availability.** "Five nines" of availability says nothing about whether data survives a disk failure. Ask both questions.

**Too many requirements.** Listing fifteen features in an interview leaves no time to design any of them. Pick three to five core ones and park the rest as out of scope.

## Interview perspective

Requirements are the first phase of every design interview and the one candidates most often rush. Interviewers watch whether you ask questions that change the design and whether you can turn answers into numbers.

> [!INTERVIEW] What a strong requirements phase sounds like
> "Core features: upload a photo, follow users, see a feed of followed users' photos, and like photos. Search and messaging are out of scope. For scale I'll assume 2 million daily users, 20 feed views and half a photo upload per user per day — that's about 1,400 feed reads per second at peak, 40 reads per write, and roughly 300 GB of new photos daily. The feed should load in under 300 ms at p99 and be available 99.9% of the month; followers can see a new post a few seconds late, but the author must see it immediately. Uploaded photos must never be lost. So the tension is fast, available reads against freshness — I'll design the feed path around that."

Questions interviewers ask on this topic:

- **"What are the functional and non-functional requirements?"** A strong answer prioritises a short functional list and gives NFRs with numbers, then names the conflicting pair.
- **"How would you define 'highly available' here?"** An SLO: which operation, what percentage, over what window, and the resulting error budget.
- **"Is this read-heavy or write-heavy, and what follows from that?"** The ratio, then two consequences (for read-heavy: caching, replicas, precomputation; for write-heavy: partitioning, append-friendly storage, batching).
- **"Which data can be stale, and for how long?"** A per-feature answer, with read-your-own-writes for the author.
- **"What would change at 10× the users?"** Name which assumption breaks first and which component it affects.

Follow-ups they push on: "What is the peak, not the average?", "What is the hottest item?", "Is losing one record acceptable?", "What does the SLA promise customers versus your internal SLO?" and "What are you choosing not to build?"

Common mistakes that cost candidates: skipping requirements to start drawing, adjective-only NFRs, no arithmetic, a single consistency level for everything, and spending fifteen minutes asking questions without proposing assumptions.

## Practice

### Easy: sort the statements

Classify each as a functional requirement, a non-functional requirement, a constraint, an assumption or a non-goal: (a) "Users can reset their password by email." (b) "p99 login latency under 500 ms." (c) "Must run on the company's existing PostgreSQL cluster." (d) "About 1 million logins a day." (e) "Single sign-on with partner companies is not part of this release." (f) "Passwords must be stored hashed, never in plain text."

> [!HINT] Hint
> A constraint is something imposed from outside that you cannot change; an assumption is a number or condition you choose to treat as true.

> [!HINT] Solution
> (a) Functional — a user-visible behaviour. (b) Non-functional — a latency target, ideally stated as an SLO over a window. (c) Constraint — an existing system you must use. (d) Assumption — a load estimate to design against, checkable later. (e) Non-goal — explicitly out of scope. (f) Non-functional (security) — it says how the function must be done, not what the user can do; in regulated settings it is also a constraint.

### Medium: SLOs and error budgets

A checkout API has an SLO of 99.95% of requests succeeding within 800 ms, per 30-day window, and handles 2 million requests a month. (1) How many bad requests does the budget allow per window? (2) A deploy last Tuesday failed 4% of requests for 2 hours; traffic in those hours was 3,000 requests per hour. How much budget did it use? (3) The team wants to move to 99.99%. Name two design changes that would likely be needed.

> [!HINT] Hint
> The budget is the allowed fraction of bad requests multiplied by total requests. A partial outage spends budget in proportion to the requests it fails.

> [!HINT] Solution
> (1) 0.05% of 2,000,000 = 1,000 bad requests per 30 days. (2) The deploy failed 4% × 3,000 × 2 = 240 requests — 24% of the month's budget in one incident. (3) At 99.99%, the budget is 200 bad requests a month. Likely changes: progressive rollouts (canary a small share of traffic and roll back automatically on errors) so a bad deploy fails a few requests instead of hundreds, and redundancy with automatic failover for every dependency on the request path, possibly across availability zones, since a single database failover of a minute could exhaust the budget. Monitoring must also detect problems within minutes.

### Hard: requirements for a ticket-sale launch

A concert-ticketing company sells 50,000 seats for a popular show; sales open at 10:00 and historically 1 million people try to load the event page in the first two minutes. Write: three to five functional requirements, non-functional requirements with numbers, the workload shape (reads, writes, skew, time pattern) with estimates, the freshness/availability choice for (a) the seat map and (b) the purchase, and three explicit non-goals.

> [!HINT] Hint
> The time pattern is the whole problem: compute the peak rate in the first minutes, not the daily average. Then ask which operation must never be wrong.

> [!HINT] Solution
> **Functional:** a user can view the event and an approximate seat map; select seats and hold them for a limited time (say 10 minutes); pay to confirm the hold into a ticket; receive a confirmation. A held seat is released if payment does not complete.
>
> **Workload:** 1 million users in 120 seconds ≈ 8,300 page loads per second on average in that window, with the first seconds far higher — plan for tens of thousands per second at the very start. Each user refreshes the seat map several times, so seat-map reads may reach hundreds of thousands per second. Writes: at most 50,000 successful purchases, but many more hold attempts (perhaps several per seat as holds expire and fail). Skew is extreme: one event, and the best sections are the hottest keys. After about 30 minutes, traffic collapses.
>
> **Non-functional:** event page p99 under 1 s during the surge; no seat ever sold twice (strict correctness); a hold, once confirmed to the user, is honoured; payment confirmations durable; availability of the purchase path 99.9% during the sale window; graceful degradation (a waiting room) rather than errors when overloaded.
>
> **Trade-offs:** (a) Seat map: serve from a cache or CDN refreshed every few seconds — stale availability is acceptable because the hold step checks the truth. (b) Purchase/hold: strongly consistent against a single source of truth with a conditional update ("hold seat 12F only if it is free"); prefer refusing or queueing a request over risking a double sale.
>
> **Non-goals:** resale and ticket transfers; dynamic pricing; recommendations for other events. (A virtual waiting room to meter users into the purchase flow is a design choice that these numbers strongly suggest; [[d10-ticket-booking]] develops it.)

## Quick revision {#quick-revision}

- Requirements = functional (what) + non-functional (how well) + constraints (imposed) + assumptions (chosen, checkable) + non-goals (excluded).
- Functional requirements: actor + action + observable result; no technology; 3–5 core ones prioritised; note why each shapes the design.
- NFR categories: scale, latency, availability, durability, consistency, security/privacy, cost. Focus on the ones that conflict in this system.
- SLI = measurement users care about; SLO = target for an SLI over a window; SLA = contract with consequences, looser than the SLO.
- Error budget = (1 − SLO) × window. 30 days = 43,200 min: 99% ≈ 7.2 h, 99.9% ≈ 43 min, 99.95% ≈ 22 min, 99.99% ≈ 4.3 min.
- Durability (data still exists) ≠ availability (reachable now).
- Workload shape: read/write ratio, access patterns, data size/growth, data shape, skew, time pattern and peaks, fan-out. Design for the peak and the hottest key, not the average.
- Photo example: 2 M DAU → ~1,400 peak feed reads/s, 40:1 reads to writes, 300 GB photos/day, ~33 Gbit/s peak image egress → CDN and object storage matter more than database scaling.
- Latency vs freshness (copies are fast but lag), availability vs freshness (during partitions: stale answer or no answer), everything vs cost.
- TTL simulation: 1 s TTL cut database reads 40% for ~3% stale reads; 300 s cut 99% but ~59% stale on hot, often-written keys.
- Choose consistency per feature: read-your-own-writes for authors; strong for money, bookings, inventory; eventual for feeds and counters.
- Good assumptions are specific and measurable; bad ones wish away network failures, clock drift or finite capacity.

## Key takeaways {#key-takeaways}

- Requirements are what make a design checkable; without them every design is equally right and equally wrong.
- Functional requirements decide which components exist; non-functional requirements decide how many, how they are built and where they run.
- Turn every quality into a number — an SLO with a percentile and a window — and use the error budget it implies to judge design and process choices.
- The workload's shape — ratio, patterns, size, skew and peaks — often moves the hard problem somewhere unexpected, such as image bandwidth rather than database load.
- Latency, freshness, availability and cost trade off for physical reasons; pick the balance per feature, strong where staleness causes harm and relaxed everywhere else.
- State assumptions and non-goals out loud: they focus the design on the hard parts and show exactly when it will need to change.
