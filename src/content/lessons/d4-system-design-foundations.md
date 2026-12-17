---
summary: System design is the work of deciding which parts a software system needs, how they talk, where data lives and what happens when something breaks. This lesson gives you the vocabulary and the habits every later system design topic builds on — the line between high-level and low-level design, thinking in components and data flow, the four qualities every design is judged on, and the discipline of letting requirements, not fashion, pick the parts.
difficulty: beginner
minutes: 70
objectives:
  - Explain what system design is, what decisions it covers and how it differs from writing code for one program
  - Distinguish high-level design from low-level design and say which questions belong to each
  - Describe a system as components, interfaces and data flows, and trace one request through it
  - Define scalability, reliability, performance and maintainability precisely and show how they pull against each other
  - Justify every component in a design from a stated requirement or number, and reject components that have no such justification
---

## Introduction

Imagine you have written a small web application. It runs on your laptop, stores data in a single database file and serves one user: you. Now a million people want to use it, from five continents, at the same time, and some of them will pay you money. Suddenly a set of questions appears that no amount of clean code answers. Where does the data live so that it survives a disk failure? How many machines do you need, and how do requests find them? What does a user in Sydney wait for when your only server is in Virginia? What happens at 2 a.m. when one machine dies?

**System design** is the discipline that answers those questions. It is the work of choosing the parts of a software system — servers, databases, caches, queues, networks — deciding how they connect, where each piece of data lives, how the system grows, and how it behaves when parts fail. It is also how you explain those choices to other engineers, which is why it is a standard interview for mid-level and senior roles.

This lesson is the foundation for the whole system design track. It does not teach any one building block in depth; later lessons do that for load balancing, caching, replication, partitioning and the rest. Instead it gives you the frame you will hang them on: what the discipline covers, how it splits into high-level and low-level work, how to think in components and data flows, which qualities a design is judged on, and the habit that separates good designers from people who draw many boxes — **every part must be justified by a requirement**.

## Before you start

- **Basic web requests** — know that a browser sends an HTTP request to a server and gets a response. See [[c4-http]].
- **Databases at the level of tables and queries** — know what a row, an index and a query are. See [[c7-crud]].
- **One low-level design problem** — having seen how a single program is split into classes helps you see where high-level design stops. [[d3-parking-lot]] is the best example.
- Nothing else is assumed. Terms such as cache, replica and load balancer are defined when they first appear.

## The intuition: planning a restaurant, not cooking a dish

Think about the difference between cooking a meal and opening a restaurant. Cooking is about technique: the order you add ingredients, the temperature, the timing. Opening a restaurant is about a different set of decisions. How many tables? How big is the kitchen, and how many cooks can work in it at once? Where is the cold store, and what happens if its compressor fails on a Saturday night? Do diners order at the counter or at the table? What do you do when a coach party of 60 arrives without warning?

None of those decisions makes any single dish taste better. All of them decide whether the restaurant works. A great chef with a badly planned kitchen still serves cold food late.

Software is the same. Writing a function well is cooking. **System design is planning the restaurant**: the number and kind of stations (components), how orders move between them (data flow), how many people you can serve at peak (scalability and performance), what keeps you open when equipment fails (reliability), and whether a new cook can find things on their first day (maintainability).

The analogy has a limit worth stating. A restaurant's capacity is visible — you can count the chairs. A software system's capacity is invisible until you measure or estimate it, which is why system design leans on numbers far more than restaurant planning does. Much of this track is about producing those numbers.

## What system design is {#d4-what-is-system-design}

System design is the set of decisions that shape a software system *above the level of a single program*: which components exist, what each is responsible for, how they communicate, where data is stored and copied, and how the whole behaves under growth and failure. The output is not code. It is an architecture — usually a diagram plus a written explanation of the choices and the reasons for them.

### The decisions it covers

It helps to see the decisions as a list, because each one turns into a later lesson in this track:

| Decision | Example question | Where it is taught |
|---|---|---|
| Decomposition | Is this one service or three? | [[d7-monolith-vs-microservices]] |
| Data storage | Relational database, key-value store or object storage? | [[d5-data-modeling]], [[d5-relational]] |
| Data placement | One copy or several? Split across machines by what key? | [[d4-replication]], [[d4-partitioning]] |
| Traffic routing | How does a request find a healthy server? | [[d4-load-balancing]] |
| Speed | What can be served from memory instead of disk? | [[d5-caching]] |
| Communication | Does the caller wait for an answer, or hand the work to a queue? | [[d6-sync-vs-async-api]], [[d5-queues]] |
| Consistency | May a user see slightly old data? For how long? | [[d4-consistency]] |
| Failure handling | What happens when a machine, a network link or a whole data centre is lost? | [[d4-fault-tolerance]] |
| Capacity | How many machines, how much storage, how much bandwidth? | [[d8-estimation-method]] |

You will notice that most of these are not about any one technology. "Use PostgreSQL" is an answer to the storage question, but the design work is knowing *why* — what the data looks like, how it is read, what guarantees it needs — so that you would also know when PostgreSQL is the wrong answer.

### What makes it different from programming

Three things make system design a separate skill from writing good code.

First, **the computer is plural**. A program runs in one process where a function call either returns or throws. A system spans many machines connected by a network, and a call to another machine can succeed, fail, or — the case that makes distributed systems hard — leave you not knowing which. That uncertainty, called **partial failure**, shapes almost every decision in this track ([[d4-partial-failure]]).

Second, **the answers are trade-offs, not truths**. A sorting algorithm can be proven optimal. A system design cannot, because it balances goals that conflict: speed against cost, freshness against availability, simplicity against flexibility. A good design is one whose trade-offs match the requirements, and the designer's job is to name those trade-offs out loud.

Third, **numbers matter**. Whether you need one database or fifty depends on how many requests arrive per second and how much data there is. A design without numbers is a guess. The estimation module ([[d8-estimation-method]]) exists because designers who can multiply a few assumptions together in their head make better decisions than designers who cannot.

### Where you meet it

In a job, system design shows up as design documents written before a large feature is built, as architecture reviews, and as incident reviews after something breaks. In interviews, it shows up as a 45–60 minute conversation that starts from a vague prompt such as "design a URL shortener" and is judged on how you clarify the problem, structure a solution, go deep on the hard parts and discuss trade-offs. The interview framework lesson ([[d9-interview-framework]]) covers that format; this lesson gives you the vocabulary it assumes.

```quiz
Q: A teammate says "the system design is done — we picked Kafka, Redis and PostgreSQL." What is missing?
- [ ] Nothing; choosing the technologies is the design
- [x] The reasons: which requirement each part serves, how data flows between them and what happens when each fails
- [ ] A class diagram for every service
- [ ] The exact number of lines of code
> A list of technologies is a shopping list, not a design. The design is the set of decisions and their justification — what each component is responsible for, how requests and data move, what the numbers say, and how the system fails. A class diagram belongs to low-level design inside one service, not to the system-level choices being discussed.
```

## High-level vs low-level design {#d4-hld-vs-lld}

**High-level design (HLD)** decides the parts of a system and how they connect: services, databases, caches, queues, the network paths between them, and the data each one owns. **Low-level design (LLD)** zooms into one of those parts and decides how its code is organised: classes, interfaces, methods, data structures, design patterns and the order of operations inside a request. HLD answers "what are the boxes and arrows?"; LLD answers "what is inside this box?".

### An example of the same feature at both levels

Take a feature: users can upload a profile photo, and everyone else sees it next to their posts.

At the **high level**, the questions are about components and data placement. The photo bytes are large and rarely change, so they go to object storage (a service built for storing files, such as Amazon S3), not the main database. The database stores only the photo's URL. Photos are read far more often than they are written, so they are served through a content delivery network (CDN) — a set of caching servers close to users — instead of from the application servers. Resizing the photo into thumbnails is slow, so the upload request puts a job on a queue and a separate worker does the resizing. Each of those decisions is about which box does what, and each changes the cost, speed and failure behaviour of the whole system.

At the **low level**, the questions are about code inside one of those boxes. In the worker, is there an `ImageResizer` interface with one implementation per output size, or one class with a size parameter? How does the worker report progress? What does it do with a corrupt image — throw, return a result type, or mark the job failed? Is the retry policy a strategy object ([[d2-strategy]]) so it can change without touching the resizing code?

```mermaid title="The same feature at two levels of zoom"
flowchart LR
    subgraph HLD ["High-level: boxes and arrows"]
        U["Client"] --> API["API service"]
        API --> OS[("Object storage")]
        API --> Q["Resize queue"]
        Q --> W["Resize worker"]
        W --> OS
        CDN["CDN"] --> OS
    end
    subgraph LLD ["Low-level: inside the worker"]
        J["JobHandler"] --> R["ImageResizer interface"]
        R --> T["ThumbnailResizer"]
        R --> L["LargeResizer"]
        J --> P["RetryPolicy strategy"]
    end
    W -.->|"zoom in"| J
```

What to notice: the dotted arrow is the boundary. Everything on the left is decided by asking about load, data and failure across machines; everything on the right is decided by asking about responsibilities and change inside one program.

### What belongs where

| Question | HLD or LLD | Why |
|---|---|---|
| Should photos live in the database or object storage? | HLD | It changes cost, throughput and which component owns the bytes |
| How many API servers do we need at peak? | HLD | It is about capacity across machines |
| What happens if the resize worker crashes mid-job? | HLD (and LLD) | HLD decides there is a queue with retries; LLD makes the job safe to retry |
| Should `Photo` be a class or a record? | LLD | It is about code inside one service |
| Which design pattern models the retry policy? | LLD | It is about structure inside one program |
| Which fields does the `POST /photos` API accept? | Both | HLD defines the contract between components; LLD implements it |

The last row matters. **Interfaces sit on the boundary.** The API between two services is a high-level decision because both sides depend on it, and changing it later is expensive. How each side implements it is low-level.

### Why the split exists

The split is not bureaucratic. It exists because the two levels change at different speeds and have different costs of being wrong. Swapping one class for another inside a service is a code change that takes an afternoon. Moving photos out of the database into object storage after launch is a data migration that touches every service reading photos, and may take months. High-level decisions are expensive to reverse, so they deserve the slower, number-driven thinking this track teaches. Low-level decisions are cheaper to reverse, so they can follow the faster object-oriented principles of [[d1-solid]] and the patterns of the design-pattern module.

The levels also inform each other. A high-level decision to make the resize job retryable forces a low-level requirement that the job be **idempotent** — safe to run twice without doing damage ([[d4-idempotency]]). A low-level discovery that resizing a large image takes 4 seconds of CPU forces a high-level decision about how many workers you need. Good designers move between the levels deliberately and say when they are doing it.

### In interviews

Interviews are usually labelled one or the other. An HLD interview ("design Instagram") expects boxes, data flow, numbers and trade-offs, and is hurt by spending ten minutes on class hierarchies. An LLD interview ("design a parking lot", see [[d3-parking-lot]]) expects classes, interfaces and runnable code, and is hurt by talking about sharding. When a prompt is ambiguous, ask which the interviewer wants. Saying "I'll treat this as a high-level design and zoom into one component's internals if we have time" is a strong opening.

```quiz
Q: In a high-level design interview for a chat app, which of these is the best use of five minutes?
- [ ] Writing the `Message` class with getters, setters and a builder
- [ ] Choosing between the Observer and Mediator patterns for message delivery inside the server
- [x] Deciding how a message travels from sender to recipient when they are connected to different servers, and where it is stored
- [ ] Debating tabs versus spaces in the code base
> The high-level questions are about components, data placement and data flow across machines. Two users on different servers is the central cross-machine problem in chat design. Class structure and design patterns are low-level choices that matter, but they belong inside one service and can be decided later or in an LLD interview.
```

## Components, interfaces and data flow {#d4-components-data-flow}

A **component** is a part of a system with one clear responsibility that other parts use through a defined **interface** — the set of requests it accepts and responses it gives. **Data flow** is the path a request or a piece of data takes through those components. Describing a system as components, interfaces and flows is the basic act of system design: it is how you draw a design, how you reason about its speed, and how you find what breaks when a part fails.

### The common components

Most systems you will design are built from a small set of recurring parts. You do not need to know their internals yet; you need to know what job each does.

| Component | Job in one sentence | Taught in |
|---|---|---|
| Client | The browser, mobile app or other service that starts a request | — |
| DNS | Turns a name like `api.example.com` into an IP address | [[c4-dns]] |
| Load balancer | Spreads incoming requests across several servers and skips unhealthy ones | [[d4-load-balancing]] |
| Application server | Runs your code: checks input, applies business rules, calls storage | [[d4-scale-journey]] |
| Database | Stores data durably and answers queries about it | [[d5-data-modeling]] |
| Cache | Keeps recently used data in memory so reads skip the slower database | [[d5-caching]] |
| Queue | Holds work so a producer can hand it off and a consumer can do it later | [[d5-queues]] |
| Object storage | Stores large files (images, video, backups) cheaply | [[d5-object-storage]] |
| CDN | Serves static files from servers near the user | [[d5-cdn]] |

### Interfaces are contracts

An interface says what a component promises: "send me `GET /users/42` and I will return that user's profile as JSON, or a 404 if there is none". It deliberately hides *how*: the caller does not know whether the profile came from a cache or a database. That hiding is the point. Because the caller depends only on the contract, the component behind it can change — get a cache, move to a new database, split into two services — without the caller changing.

An interface between machines promises more than a method signature does inside one program. It must also say:

- **What happens on failure.** Does the caller get an error code, a timeout, or a stale answer?
- **Whether retrying is safe.** If the caller times out and sends the request again, will a payment be taken twice? See [[d4-idempotency]].
- **How fast it usually is.** A caller that must answer users in 200 ms cannot depend on a component that often takes 500 ms.
- **How it may evolve.** Adding a field is usually safe; removing one breaks old callers. See [[d6-backward-compatibility]].

### Data flow: tracing one request

The most useful habit in system design is tracing a single request end to end, writing down each hop. Here is a request for a user profile in a small system with a cache in front of the database.

```mermaid title="Read path for GET /users/42"
sequenceDiagram
    participant C as Client
    participant LB as Load balancer
    participant App as App server
    participant Ca as Cache
    participant DB as Database
    C->>LB: GET /users/42
    LB->>App: forward to a healthy server
    App->>Ca: get user:42
    alt cache hit
        Ca-->>App: profile
    else cache miss
        Ca-->>App: not found
        App->>DB: SELECT ... WHERE id = 42
        DB-->>App: row
        App->>Ca: set user:42
    end
    App-->>LB: 200 OK + JSON
    LB-->>C: 200 OK + JSON
```

What to notice: the user's wait is the sum of every hop on the path they actually take. A cache hit skips the two slowest steps; a miss adds one extra hop (the cache lookup) before doing everything the system without a cache would have done.

Tracing reveals three things. It shows the **latency budget** — where the time goes. It shows the **dependencies** — this read needs the load balancer, an app server and either the cache or the database to be up. And it shows the **load** each component sees — every cache miss becomes a database query, so the database's load is the request rate multiplied by the miss rate.

You should trace the **write path** separately, because it is usually different. When the user updates their profile, the app writes to the database and must also deal with the cached copy — delete it, update it or let it expire. That single decision is the root of most caching bugs ([[d5-cache-invalidation]]).

### Hands-on: build the read path and measure it

The program below builds that read path from three components, each with a small interface: a `Database` with a `get`, a `Cache` with `get` and `put` that evicts the least recently used key when full, and a `ProfileService` that only knows those two interfaces. It sends 20,000 requests where a few popular users are asked for far more often than the rest — the usual shape of real traffic — and reports latency and database load with no cache, a small cache and a larger one. The random numbers are seeded, so every run prints the same result.

```js title="read-path.js"
// A tiny read path built from components with explicit interfaces.
// Seeded random numbers make every run print the same thing.
function mulberry32(seed) {
  return function () {
    seed |= 0; seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

class Database {                       // interface: get(key) -> { value, ms }
  constructor(rand) { this.rand = rand; this.queries = 0; }
  get(key) {
    this.queries++;
    // usually 8-12 ms, but 2% of queries hit a slow path (disk, lock wait)
    const slow = this.rand() < 0.02;
    const ms = slow ? 80 + this.rand() * 40 : 8 + this.rand() * 4;
    return { value: 'profile-' + key, ms };
  }
}

class Cache {                          // interface: get(key) -> value | undefined
  constructor(capacity) { this.capacity = capacity; this.map = new Map(); }
  get(key) {
    if (!this.map.has(key)) return undefined;
    const v = this.map.get(key);
    this.map.delete(key); this.map.set(key, v);      // mark as recently used
    return v;
  }
  put(key, value) {
    this.map.delete(key); this.map.set(key, value);
    if (this.map.size > this.capacity) {             // evict least recently used
      this.map.delete(this.map.keys().next().value);
    }
  }
}

class ProfileService {                 // interface: getProfile(id) -> { value, ms, path }
  constructor(cache, db) { this.cache = cache; this.db = db; }
  getProfile(id) {
    const appMs = 2;
    if (this.cache) {
      const hit = this.cache.get(id);
      if (hit !== undefined) return { value: hit, ms: appMs + 1, path: 'app -> cache (hit)' };
    }
    const row = this.db.get(id);
    if (this.cache) this.cache.put(id, row.value);
    const cacheMs = this.cache ? 1 : 0;
    return { value: row.value, ms: appMs + cacheMs + row.ms,
             path: this.cache ? 'app -> cache (miss) -> db' : 'app -> db' };
  }
}

// Popular users are requested far more often than others (a skewed workload).
function pickUser(rand, users) {
  return Math.floor(users * Math.pow(rand(), 5));
}

function run(label, cacheSize, trace) {
  const rand = mulberry32(42);            // drives which users are requested
  const db = new Database(mulberry32(99)); // drives database timing
  const service = new ProfileService(cacheSize ? new Cache(cacheSize) : null, db);
  const latencies = [];
  if (trace) console.log('Last six requests through the warm 10,000-key cache:');
  for (let i = 0; i < 20_000; i++) {
    const id = pickUser(rand, 100_000);   // same sequence of users in every run
    const r = service.getProfile(id);
    if (trace && i >= 19_994) {
      console.log(`  request ${i} user ${id}: ${r.path}, ${r.ms.toFixed(1)} ms`);
    }
    latencies.push(r.ms + 1);                        // + 1 ms for the load balancer hop
  }
  latencies.sort((a, b) => a - b);
  const pct = (p) => latencies[Math.ceil(p * latencies.length) - 1].toFixed(1);
  const mean = latencies.reduce((s, x) => s + x, 0) / latencies.length;
  console.log(`${label}: mean ${mean.toFixed(1)} ms, p50 ${pct(0.5)} ms, ` +
    `p99 ${pct(0.99)} ms, db queries ${db.queries} of 20000`);
}

run('no cache         ', 0, false);
run('cache 1,000 keys ', 1_000, false);
run('cache 10,000 keys', 10_000, true);
```

```output
no cache         : mean 15.0 ms, p50 13.1 ms, p99 104.8 ms, db queries 20000 of 20000
cache 1,000 keys : mean 12.7 ms, p50 13.3 ms, p99 98.8 ms, db queries 14618 of 20000
Last six requests through the warm 10,000-key cache:
  request 19994 user 7576: app -> cache (miss) -> db, 14.0 ms
  request 19995 user 42992: app -> cache (miss) -> db, 121.1 ms
  request 19996 user 14241: app -> cache (miss) -> db, 13.9 ms
  request 19997 user 6620: app -> cache (miss) -> db, 14.8 ms
  request 19998 user 22620: app -> cache (miss) -> db, 14.6 ms
  request 19999 user 17541: app -> cache (hit), 3.0 ms
cache 10,000 keys: mean 10.8 ms, p50 12.5 ms, p99 90.6 ms, db queries 11418 of 20000
```

Read the output as a designer would.

- **The cache's biggest effect is on database load, not on the typical request.** The 10,000-key cache cut database queries from 20,000 to 11,418 — a hit ratio of about 43%. That is what lets the same database serve almost twice the traffic.
- **The median barely moved.** More than half the requests still miss, so the middle request still pays for the database, plus one extra millisecond for the failed cache lookup. That is why the cache-1,000 median (13.3 ms) is slightly *worse* than no cache (13.1 ms).
- **The slowest 1% (the p99, explained in [[d4-design-goals]]) is still set by the database's slow path.** Request 19995 shows one: 121 ms. A cache does not fix a slow dependency for the requests that miss.
- **Cache size is a trade-off.** Ten times the memory bought about 16 more percentage points of hit ratio, not ten times the benefit, because the extra keys are the less popular ones.

Because `ProfileService` depends only on the `get`/`put` interface, you could swap the in-memory `Cache` for a shared cache server, or the `Database` for a replica, without touching it. That is the practical value of interfaces at system level.

> [!TIP] Try changing it
> Change the exponent in `pickUser` from 5 to 1 (every user equally popular) and run again. The hit ratio collapses. Whether a cache helps depends on the **access pattern**, which is a requirement you must ask about — see [[d4-workload-shape]].

## Scalability, reliability, performance and maintainability {#d4-design-goals}

Every design is judged on four qualities. **Scalability** is the ability to keep performing acceptably as load grows, by adding resources. **Reliability** is continuing to work correctly when things go wrong — hardware fails, software has bugs, operators make mistakes. **Performance** is how fast and how efficiently the system does its work for a given load. **Maintainability** is how easily people can operate, understand and change the system over its life. They sound like virtues to maximise, but they compete, and much of design is choosing how much of each to buy.

### Scalability: describe the load first

"Is it scalable?" has no answer until you say *scalable for what load*. Load is described by a few numbers called **load parameters**, and which ones matter depends on the system: requests per second for an API, the ratio of reads to writes for a database, the number of simultaneous connections for a chat server, the number of followers per user for a social feed.

A useful distinction: a **performance problem** makes the system slow even for one user; a **scalability problem** makes it fine for one user but slow or broken under heavy load. A page that runs a 2-second query is a performance problem. A page that runs a 5 ms query that locks a shared row is a scalability problem — invisible in testing, fatal at 10,000 users.

A system scales well when adding resources adds proportional capacity: double the servers, roughly double the requests served. Two things prevent that. A **shared bottleneck** — one database every request touches — caps the whole system no matter how many app servers you add. And **coordination cost** — servers that must agree with each other before acting — grows as you add servers. Later lessons are mostly techniques for removing one or the other: replication and caching for the first, partitioning for both.

A practical rule, worth remembering, is that an architecture designed for one level of load rarely survives a tenfold increase unchanged. Designing for the load you have plus one order of magnitude, and knowing what you would change for the next one, is usually the right ambition. [[d4-scale-journey]] walks through those changes step by step.

### Reliability: faults are not failures

Two words that sound the same mean different things. A **fault** is one component deviating from its specification — a disk dies, a process crashes, a network link drops packets. A **failure** is the system as a whole stopping providing its service to users. Reliability engineering is about stopping faults from becoming failures. You cannot prevent faults; with enough machines they are a daily event. You can design so that a dead disk is a non-event because the data has another copy.

Faults come from three sources, and a design should name what it does about each:

- **Hardware faults** — disks, memory, power supplies, network switches. These are fairly independent of each other, so redundancy (two of everything) handles them well.
- **Software faults** — a bug triggered by a particular input, a memory leak, a dependency that slows down. These are dangerous because they are **correlated**: the same bug is on every server, so redundancy does not help. Defences include gradual rollouts, timeouts, and isolating failures so one bad component cannot drag down others ([[d7-cascading-failures]]).
- **Human faults** — a wrong configuration pushed, a table dropped. Studies of large internet services have repeatedly found operator configuration errors to be a leading cause of outages. Defences: easy rollback, staged deployment, good defaults and tools that make the safe action the easy one.

**Availability** is the share of time the system is usable, usually expressed in "nines": 99.9% ("three nines") allows about 8.8 hours of downtime a year, 99.99% about 53 minutes. Availability is one part of reliability — a system can be up and still return wrong answers, which is unreliable but available. [[d4-reliability-vs-availability]] separates the two carefully, and [[d4-availability-math]] shows how to compute them.

### Performance: averages hide the users who suffer

Performance has two main measures. **Latency** is how long one request takes. **Throughput** is how many requests the system completes per second. They are related but not the same: a highway can carry many cars per hour (high throughput) while each car takes an hour to make the journey (high latency).

Latency is not one number; it is a distribution. The output of the read-path program above showed a mean of about 11–15 ms but a slowest 1% around 90–105 ms. Designers describe latency with **percentiles**: the **p50** (median) is the time half of requests beat, the **p99** is the time 99% beat. The p99 matters more than it seems, because the slow requests often belong to the most valuable users (the ones with the most data), and because a page that makes 50 backend calls is slowed by whichever call is slowest. [[d4-latency-percentiles]] covers this in depth.

It helps to carry a rough sense of how long things take. These are order-of-magnitude figures that change with hardware generations; treat them as approximate:

| Operation | Rough time |
|---|---|
| Read from main memory | ~100 nanoseconds |
| Random read from a solid-state drive (SSD) | ~10–100 microseconds |
| Round trip between two servers in the same data centre | ~0.5 milliseconds |
| Simple indexed database query, including the network hop | ~1–10 milliseconds |
| Round trip between continents (e.g. US to Europe) | ~70–150 milliseconds |

The gaps between rows are factors of 10 to 1,000. That is why the biggest performance wins come from *changing which row you are on* — serving from memory instead of disk, from a nearby server instead of across an ocean — not from micro-optimising code.

### Maintainability: the cost that arrives later

Most of a system's cost is not building it but running and changing it for years. Maintainability has three parts:

- **Operability** — can the people running it see what it is doing (metrics, logs, traces), deploy safely, and recover from problems without heroics?
- **Simplicity** — can a new engineer understand it? Every extra component is something to learn, monitor, upgrade and debug at 2 a.m.
- **Evolvability** — can it change when requirements change? Clean interfaces between components are what make this possible.

Maintainability is the quality most often sacrificed in interviews and in early-stage companies, and the one that hurts most later. A design with eight services and three databases might handle more load than one with a single service and one database, but if the load does not require it, the extra parts are pure maintenance cost.

### How the goals pull against each other

| Improve... | ...by doing this | ...and you usually pay in |
|---|---|---|
| Scalability | Splitting data across many machines | Maintainability (more moving parts), consistency (cross-machine queries are harder) |
| Reliability | Keeping several copies in different places | Cost (more machines), write latency (copies must be updated), complexity |
| Performance | Caching data close to users | Freshness (cached copies go stale), memory cost, invalidation bugs |
| Maintainability | Keeping one service and one database | Scalability ceiling, a larger blast radius when that one part fails |

There is no setting where all four are maximised. A design is good when its position on each trade-off matches what the requirements actually ask for.

```quiz
Q: Each of 4 components on a request path is available 99.9% of the time, independently, and the request needs all four. Roughly how available is the request path?
- [ ] 99.9%, because every component has the same availability
- [ ] 99.99%, because more components add redundancy
- [x] About 99.6%, because 0.999 multiplied by itself four times is about 0.996
- [ ] About 96%, because four failures of 1% each add up
> Components in series multiply: the request works only if all four are up, so availability is 0.999⁴ ≈ 0.996, about 35 hours of downtime a year instead of 8.8. More components on a path lower availability unless they are redundant copies; redundancy (copies in parallel) is what raises it. The 96% option uses a 1% failure rate per component, which is ten times the stated 0.1%.
```

## Design for requirements, not buzzwords {#d4-design-for-requirements}

Designing for requirements means that every component in a design exists because a stated requirement or a calculated number needs it, and that you can say which one. Its opposite — designing for buzzwords — is adding technologies because famous companies use them or because they sound impressive: microservices, Kafka, Kubernetes, sharding, a graph database, all for a system that a single server could run. It is the most common way beginners lose system design interviews, and a common way real projects waste years.

### Why buzzword designs happen

Most design material online is about very large systems — how a global video service or social network works — because those are interesting. A learner absorbs the parts list and reproduces it for every problem. But those systems arrived at their architecture under load parameters millions of times larger than most systems will ever see, and paid for it with large teams. Copying the parts without the load copies the costs without the benefits.

### Let the numbers decide: a worked example

A team is building an internal tool for booking meeting rooms at a company of 5,000 employees. Someone proposes: "a microservice per entity, Kafka between them, Cassandra for storage, a Redis cache, and Kubernetes across three regions." Before agreeing, do the arithmetic. Every assumption is stated so it can be challenged.

- Users: 5,000 employees. Assume each makes 4 bookings and views the calendar 20 times on a working day.
- Writes: 5,000 × 4 = 20,000 bookings a day.
- Reads: 5,000 × 20 = 100,000 calendar views a day.
- Working hours concentrate the traffic. Assume it all happens in 8 hours = 28,800 seconds, with a peak of 3 times that average.
- Peak writes: 20,000 / 28,800 ≈ 0.7 per second, × 3 ≈ **2 per second**.
- Peak reads: 100,000 / 28,800 ≈ 3.5 per second, × 3 ≈ **10–11 per second**.
- Storage: one booking row ≈ 200 bytes. 20,000 × 250 working days × 200 bytes ≈ 1 GB a year.

A single modest relational database server handles thousands of simple indexed queries per second and holds hundreds of gigabytes comfortably (an approximate figure that depends on hardware and query shape, but the margin here is two or three orders of magnitude). The whole system fits on one application server and one database, with a standby copy of the database for reliability. The proposed architecture would add five or six components, each needing monitoring, upgrades and on-call knowledge, and would deliver nothing the requirements ask for.

The requirement that *does* need care here is not scale at all. It is **correctness**: two people must not book the same room for the same slot. That is solved by a database constraint or a transaction ([[c7-crud]]), which is far easier to get right in one relational database than across a distributed store. The buzzword design would have made the real requirement harder.

### Each component needs a reason

A useful exercise is to require one sentence of justification for each component, tied to a requirement or a number. Here is what those sentences look like when they are valid:

| Component | Valid reason (example) | Not a reason |
|---|---|---|
| Cache | "Reads are 50,000/s at peak, 95% hit the same 1% of items, and the database handles 5,000/s" | "Caching makes things fast" |
| Queue | "Video transcoding takes 2 minutes; the upload request must return in under a second" | "Event-driven is modern" |
| Sharding | "We store 40 TB and write 80,000 rows/s, beyond one machine" | "It needs to scale" |
| Microservices | "Four teams deploy independently and the payment part has a separate compliance boundary" | "Monoliths do not scale" |
| Multi-region | "Users in Asia need p99 under 100 ms, and the business needs to survive the loss of a region" | "For high availability" |
| NoSQL store | "Access is always by one key, writes are 200,000/s, and we need no joins" | "SQL does not scale" |

Notice the pattern: every valid reason contains a number or a specific property of the workload. Every invalid reason is a slogan.

### Simple first, then evolve — but name the next step

"Start simple" does not mean "ignore scale". It means build what the current numbers need, and know which component breaks first as the numbers grow and what you would do then. For the meeting-room tool, a strong designer says: "One app server and one database with a standby. If the company grew 100 times, the first pressure would be read traffic on the calendar view; I'd add a read replica or a cache then." That shows you know the tools without paying for them early.

In interviews, the prompt usually *does* specify large scale — hundreds of millions of users — and then the large-scale components are justified. The skill being tested is the same: introduce each component when a number demands it, and say which number.

> [!MISTAKE] Drawing the "standard architecture" before asking a question
> Starting an interview by drawing load balancer, microservices, Kafka, Redis and a sharded database signals memorisation. Interviewers then ask "why do you need Kafka here?", and an answer without a number is a weak signal. Ask about users, traffic and data first; add parts as the numbers require them.

```quiz
Q: A startup expects 200 requests per second at peak next year, almost all reads of product pages, with 50,000 products. An engineer proposes sharding the product database across 16 machines. What is the best response?
- [ ] Agree, because sharding early avoids a painful migration later
- [x] Push back: one database (plus a replica or cache if needed) handles this easily, and sharding adds cross-shard queries, rebalancing and operational cost for no benefit
- [ ] Replace the database with a graph database instead
- [ ] Use 16 shards but put them all on one machine
> 50,000 products is a tiny data set (likely well under a gigabyte) and 200 reads/s is far below what one database server handles. Sharding solves "too much data or too many writes for one machine", which is not this system's problem, and it brings real costs: queries that span shards, rebalancing and harder operations. If reads grow, a cache or read replica is the cheaper next step.
```

## Failure walkthrough: what happens when the database goes down

Tracing failures through the components is as important as tracing requests. Take the read path from earlier — load balancer, two app servers, a cache and a single database — and stop the database at 14:00.

1. **14:00:00** — The database process crashes. Nothing notices yet.
2. **14:00:00–14:00:05** — Requests for popular users still succeed: they hit the cache. Requests for less popular users miss the cache, and the app server opens a query to the database. With no response, each such request waits until its **timeout**. If no timeout is set, it waits indefinitely, holding a thread or connection.
3. **14:00:05** — If timeouts are long, app server threads fill up with requests waiting on a dead database. Now even cache *hits* cannot be served, because there are no free threads to serve them. A database outage has become a whole-site outage. This is the most important lesson of the walkthrough: **a slow failure is often worse than a fast one**.
4. **With short timeouts** (say 200 ms) and a fallback, the picture is different: misses fail quickly with an error page, threads stay free, and the 43% of traffic the cache can answer keeps working. The site is degraded, not down. Timeouts and fallbacks are taught in [[d7-timeouts-deadlines]] and [[d7-fallbacks]].
5. **Writes** fail outright, because there is no other place to commit them. Users cannot update profiles until the database returns.
6. **14:03** — The database restarts. Its own cache of disk pages is empty, so the first minutes are slow, and the application's cache holds entries that expired during the outage — a burst of misses arrives at a database that is still warming up. Systems often fall over a second time at this moment.
7. **What redundancy would change**: with a standby database receiving a copy of every write, a failover tool promotes the standby within seconds to a minute or so. Reads and writes resume. The design question becomes how many recent writes, if any, can be lost at the switch — covered in [[d4-sync-async-replication]].

The pattern generalises. For every component in a design, ask: what depends on it, how long do callers wait when it is gone, what still works, and how does it come back? A design that answers those questions for each box is a reliable design.

## In real systems

Real design work is written down. Before building something large, engineers write a **design document**: the problem, the requirements and their numbers, the proposed architecture with a diagram, alternatives that were considered and why they were rejected, and the risks. Reviewers mostly attack the numbers and the rejected alternatives — a design that never considered a simpler option is a red flag.

Real systems also evolve rather than arrive. Large services commonly began as one application on one database and grew components one at a time as specific limits were hit; [[d4-scale-journey]] retells that path. The components in an architecture diagram are a snapshot of the problems the team has had so far.

Finally, real systems are judged on the four goals through **measurements**, not opinions: latency percentiles, error rates and availability measured against agreed targets called service level objectives ([[d4-non-functional-requirements]], [[d7-slo]]). A design is not finished until you know how you would measure whether it meets its goals.

## Trade-offs and alternatives

The first architectural choice in almost every design is how much to split. This table compares the three starting points you will meet most often.

| Approach | Latency | Consistency | Cost | Complexity | Failure behaviour | Choose this when... |
|---|---|---|---|---|---|---|
| One server running app and database | Lowest (no network hops) | Simple: one copy of the data | Lowest | Lowest | Everything fails together; data at risk on disk loss | Prototypes, internal tools, tiny load, downtime acceptable |
| Several app servers, one primary database (plus standby) | Low; one network hop to the database | Strong on the primary | Moderate | Moderate | App servers fail independently; database failover takes seconds to minutes | Most products up to large scale; the default starting point |
| Many services with their own data stores | Higher; calls cross services | Harder; data spread across stores | Highest | Highest | Failures can be isolated, but there are many more of them | Many teams needing independent deploys, or parts with very different scale or compliance needs |

The middle row is the honest default for most requirements. Moving right is justified by numbers or organisational needs; moving left is justified by very low stakes.

## Common mistakes

**Designing before clarifying.** Starting with components before knowing the users, traffic, data size and what "correct" means produces a design for an imagined problem. Ask first; [[d4-design-constraints]] shows how.

**Confusing HLD and LLD in an interview.** Spending a high-level interview on class hierarchies, or an LLD interview on sharding, uses the time on the wrong questions. Say which level you are working at.

**Treating scalability as a property without a load.** "This design is scalable" means nothing until you say for what load parameter and up to what number, and what breaks first beyond it.

**Ignoring the write path.** Many designs trace reads carefully and never say what happens to cached copies, replicas or search indexes when data changes. That gap is where stale-data bugs live.

**Assuming redundancy fixes everything.** Two copies protect against independent hardware faults. They do nothing against a bug or a bad configuration deployed to both. Name the fault you are protecting against.

**Adding components without a sentence of justification.** Every cache, queue, shard and service is maintenance cost. If you cannot say which requirement or number needs it, remove it.

## Interview perspective

Foundations are rarely asked as a standalone question, but they are tested in every system design interview through how you behave in the first ten minutes and how you justify choices later.

> [!INTERVIEW] What a strong opening sounds like
> "Before drawing anything, I'd like to pin down what the system must do and how big it is — the number of users, requests per second, how much data and what read-to-write ratio — and which matters more here, freshness or availability. Then I'll sketch the simplest design that meets those numbers, trace a read and a write through it, and add components only where the numbers say the simple design breaks."

Questions you may be asked directly, and what a strong answer covers:

- **What is the difference between high-level and low-level design?** HLD chooses components, data placement and communication across machines; LLD designs the code inside one component. Interfaces between components are the shared boundary. Mention that HLD decisions are expensive to reverse.
- **What does scalability mean?** Keeping acceptable performance as a named load parameter grows, by adding resources. Distinguish a performance problem (slow for one user) from a scalability problem (slow under load). Name the two obstacles: shared bottlenecks and coordination cost.
- **Reliability versus availability?** Reliability is doing the right thing despite faults; availability is the fraction of time the system responds. A system that is up but returns wrong data is available and unreliable.
- **Why not use microservices from day one?** They buy independent deployment and isolation at a high cost in latency, consistency and operations. Without several teams or very different scaling needs, a single well-structured service is cheaper and faster to change.
- **How do you decide whether you need a cache?** From the read rate, the database's capacity, the access pattern (is a small set of items hot?) and how stale the data may be. Show the arithmetic.

Follow-ups interviewers push on: "What happens when this box goes down?" (walk the failure as above), "What breaks first at ten times the load?", "What would you remove if you had half the budget?" and "How would you know it is working?" (metrics and targets).

Common mistakes that cost candidates: listing technologies without reasons, never doing arithmetic, ignoring failure, and not checking requirements with the interviewer before designing.

## Practice

### Easy: classify the questions

Sort these into high-level design, low-level design or both: (a) whether to store chat messages in a relational database or a wide-column store; (b) whether `Message` should be immutable; (c) the JSON fields of `POST /messages`; (d) how many WebSocket servers are needed for 2 million connections; (e) which pattern to use for message formatting plugins.

> [!HINT] Hint
> Ask of each question: does the answer change how machines interact or where data lives, or only how code is arranged inside one program?

> [!HINT] Solution
> (a) HLD — it decides where data lives and shapes cost and throughput. (b) LLD — it is about one class inside one service. (c) Both — the API contract is a high-level boundary between client and server, and its implementation is low-level. (d) HLD — it is capacity across machines. (e) LLD — a design-pattern choice inside one program, for example Strategy or Chain of Responsibility.

### Medium: trace and find the dependency

A news site serves article pages. The request path is CDN → load balancer → app server → cache → database, and the app server also calls a recommendations service that takes 40 ms and is 99.5% available. The page cannot render without recommendations. Trace a page request on a cache hit, list which components must be up, compute the availability contributed by the recommendations service alone, and propose one change to the interface between the app and the recommendations service that would improve reliability.

> [!HINT] Hint
> A component on the critical path multiplies into overall availability. Ask whether the page truly needs recommendations to be useful.

> [!HINT] Solution
> On a cache hit for the article, the path is CDN (if the page is not cached there) → load balancer → app server → cache, plus the call to recommendations, which adds about 40 ms to every request. Components that must be up: load balancer, an app server, the cache (or the database on a miss) and the recommendations service. The recommendations service alone limits the page to 99.5% availability — about 44 hours of failure a year — worse than everything else on the path combined if each of those is 99.9% or better. Change the interface so recommendations are optional: call it with a short timeout (say 50–100 ms) and, on timeout or error, render the page without recommendations or with a cached default list. The page's availability is then set by the components that are really required, and the recommendations service's outages become degraded pages instead of failed ones.

### Hard: justify or remove

A design for a recipe website (expected 300,000 daily users, 8 page views each, 2,000 new recipes a day, peak three times average) contains: 12 microservices, Kafka, a sharded PostgreSQL cluster with 8 shards, Redis, Elasticsearch, a CDN and active-active deployment in two regions. Estimate the peak read and write rates and the yearly data growth (assume 5 KB of text per recipe, images stored separately), then decide for each component whether to keep, simplify or remove it, with a one-sentence reason.

> [!HINT] Hint
> Compute requests per second first. Then for each component ask "which number or requirement needs this?". Search and images may have reasons that raw traffic does not.

> [!HINT] Solution
> Reads: 300,000 × 8 = 2.4 million page views a day ÷ 86,400 s ≈ 28 per second on average, ≈ 85 per second at peak. Writes: 2,000 recipes a day ≈ 0.02 per second, essentially nothing. Text growth: 2,000 × 5 KB = 10 MB a day ≈ 3.7 GB a year.
>
> - **12 microservices** — simplify to one service (or a modular monolith); there is no team-scale or load reason for twelve.
> - **Kafka** — remove; there is no high-rate event stream. If a background job is needed (say, image resizing), a simple queue suffices.
> - **8-shard PostgreSQL** — replace with one PostgreSQL primary plus a standby; a few GB and under 100 reads/s are far inside one server's capacity.
> - **Redis** — optional; keep only if page rendering is measurably expensive. A CDN in front of mostly static recipe pages may make it unnecessary.
> - **Elasticsearch** — keep if users search recipes by ingredients and words with ranking, which is a real requirement relational `LIKE` queries handle poorly; otherwise PostgreSQL full-text search is a simpler start.
> - **CDN** — keep; recipe images are large static files read far more than written, the textbook CDN case.
> - **Active-active two regions** — remove unless there is an explicit availability or latency requirement; a single region with multiple availability zones and backups fits a recipe site.
>
> The resulting design is one service, one database with standby, object storage for images, a CDN and possibly a search index — each with a reason.

## Quick revision {#quick-revision}

- System design = choosing components, their responsibilities, how they communicate, where data lives, how the system grows and how it fails — and justifying each choice.
- HLD = boxes and arrows across machines (services, stores, caches, queues, data placement). LLD = code inside one box (classes, interfaces, patterns). Interfaces between components are the shared boundary; HLD decisions are costlier to reverse.
- Component = one responsibility behind an interface. A system-level interface must also define failure behaviour, retry safety, expected latency and how it evolves.
- Trace each request: latency is the sum of hops on the path taken; availability multiplies along the path; each cache miss becomes database load (load = rate × miss ratio). Trace the write path separately.
- Scalability = acceptable performance as a named load parameter grows. Obstacles: shared bottlenecks and coordination cost. Performance problem = slow for one user; scalability problem = slow under load.
- Reliability: faults (component misbehaves) vs failures (service stops). Hardware faults are independent (redundancy helps); software and human faults are correlated (rollouts, isolation, rollback help).
- Availability in nines: 99.9% ≈ 8.8 h/year down; 99.99% ≈ 53 min/year. Series components multiply: 0.999⁴ ≈ 99.6%.
- Performance: latency (time per request, use percentiles p50/p99) vs throughput (requests per second). Memory ~100 ns, SSD ~10–100 µs, same-DC round trip ~0.5 ms, intercontinental ~70–150 ms.
- Maintainability = operability + simplicity + evolvability; every extra component costs it.
- Every component needs a reason containing a number or a workload property. Build for current load plus one order of magnitude, and name what breaks next.
- Slow failures (no timeouts) turn one dead dependency into a whole-site outage.

## Key takeaways {#key-takeaways}

- System design is decision-making across machines: components, data placement, communication, growth and failure — with a reason for each choice.
- High-level design picks the boxes and arrows; low-level design fills one box with code; the interfaces between boxes belong to both.
- Thinking in components, interfaces and traced data flows lets you predict latency, load and failure impact before building anything.
- Scalability, reliability, performance and maintainability compete; a good design buys as much of each as the requirements ask for, no more.
- Numbers, not fashion, justify components: if no requirement or estimate needs a part, it is cost without benefit.
- For every component, ask what happens when it is slow or gone — and make sure the answer is "degraded", not "down".
