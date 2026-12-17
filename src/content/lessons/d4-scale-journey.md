---
summary: Almost every large web system grew the same way — one server, then separate tiers, then many stateless servers behind a load balancer, replicated databases, caches, a CDN and finally several data centres. This lesson walks that path one step at a time, showing which limit forces each change, what each change costs, and how to reason about vertical versus horizontal scaling, stateless versus stateful services, redundancy and multi-datacenter designs with real numbers and runnable simulations.
difficulty: intermediate
minutes: 80
objectives:
  - Trace how a single-server application evolves into a multi-tier, multi-datacenter system, and name the limit that forces each step
  - Compare vertical and horizontal scaling on cost, ceiling, complexity and failure behaviour, and choose between them for each tier
  - Explain why horizontal scaling of the application tier requires stateless servers, and move session state out of servers correctly
  - Find single points of failure and remove them with redundancy at every tier, computing the availability gained
  - Describe the routing, data-replication and failover decisions that a second data centre introduces
---

## Introduction

Every large system you have heard of was once small. The usual story starts with one machine running everything — web server, application code and database — and ends, years later, with thousands of machines in data centres on several continents. In between, the system changed shape many times, and each change was forced by a specific limit: the CPU was full, the disk was full, one machine's crash took the site down, users far away found it slow.

This lesson follows that story step by step. It is the most practical way to learn the building blocks of system design, because each block appears at the moment it becomes necessary, together with the problem it solves and the new problem it creates. The steps are, roughly:

1. one server running everything;
2. the database on its own server;
3. bigger machines (vertical scaling) until that stops working;
4. many application servers behind a load balancer (horizontal scaling), which forces servers to become stateless;
5. database replicas for reads and for failover;
6. a cache and a content delivery network (CDN) to take load off everything behind them;
7. redundancy at every tier so that no single machine can take the site down;
8. a second data centre, then more.

The order is not a law. Real systems skip steps or take them in a different order depending on their workload. What transfers is the reasoning: **measure the limit, make the smallest change that removes it, and know what the change costs.** That is the same "design for requirements" discipline introduced in [[d4-system-design-foundations]].

## Before you start

- **Components and data flow** — what a load balancer, cache and database are for, and how to trace a request. See [[d4-components-data-flow]].
- **Requirements and workload numbers** — requests per second, read/write ratio and peak versus average. See [[d4-design-constraints]].
- **DNS and HTTP basics** — a name resolves to an IP address; a browser sends an HTTP request. See [[c4-dns]] and [[c4-http]].
- **Sessions and cookies** — a server remembers a logged-in user through a session identifier sent in a cookie. See [[c4-sessions]].

## The intuition: a café that keeps getting busier

Picture a café that opens with one person doing everything: taking orders, making coffee, washing cups and doing the accounts. That is the single server. As customers arrive, the first fix is obvious: a second person at the till so the barista only makes drinks — separating the tiers. Then a faster espresso machine — vertical scaling. When one machine is not enough, three baristas work side by side and a host sends each customer to whoever is free — horizontal scaling behind a load balancer.

Now a problem appears. If a customer orders from one barista and collects from another, the second one has no idea what they ordered — unless orders are written on a shared board instead of in one barista's head. That shared board is the move to **stateless servers with external state**. Pre-made pastries in a display by the door (a cache) mean customers who only want a croissant never queue for a barista. Opening a second café across town (a second data centre) serves a new neighbourhood quickly and keeps the business running if one café floods — but now both cafés need the same menu, prices and loyalty-card balances, and keeping those in sync is the hardest part.

The analogy is useful for the shape of the steps. It breaks down on numbers: a café grows by a few staff, while a web system's load can grow a thousandfold. That is why the steps below always start from a measurement.

## Step 1: the single-server baseline {#d4-single-server}

The **single-server baseline** is a system where one machine runs everything: the web server that accepts HTTP connections, the application code, and the database that stores the data. Users reach it through DNS, which maps the site's name to that machine's IP address. It is the right starting point for almost every new product, and understanding precisely where it breaks tells you what every later step is for.

```mermaid title="Step 1: one server runs everything"
flowchart LR
    U["Users (browser, mobile app)"] -->|"1. resolve api.example.com"| DNS["DNS"]
    DNS -->|"2. IP address"| U
    U -->|"3. HTTP request"| S
    subgraph S ["Single server"]
        W["Web server + application code"] --> D[("Database")]
    end
```

What to notice: there is exactly one box that every request passes through and exactly one copy of the data. Both facts are strengths now and become the two limits later.

### Why start here

A single server is simple in ways that are easy to undervalue. There is no network between the application and the database, so queries are fast and there is no partial failure between them. There is one copy of the data, so there is no question of copies disagreeing. Deployment is copying files to one place. Debugging is reading one log. For a new product whose biggest risk is that nobody wants it, those properties are worth more than any amount of scalability.

It also handles more than people expect. A modern server with a few dozen cores, plenty of memory and a solid-state drive can serve thousands of simple web requests per second, depending heavily on what each request does. Many internal tools and small businesses never need anything more.

### Where it breaks

Watch for three distinct limits, because each one leads to a different next step:

1. **Resource contention.** The application and the database compete for the same CPU, memory and disk. A heavy report query makes web pages slow; a traffic spike starves the database. You cannot tune or size them separately.
2. **Capacity ceiling.** Eventually the one machine's CPU, memory, disk or network card is full. You can buy a bigger one (step 3), but only up to a point.
3. **Single point of failure.** If the machine, its disk, its power supply or its network link fails, the whole service is down — and if the disk is lost without a backup, the data is gone. A **single point of failure (SPOF)** is any component whose failure alone stops the whole system ([[d4-spof]]).

The first limit usually arrives first, and its fix is cheap.

> [!WARNING] Backups are not optional, even at step 1
> The cheapest reliability step is a regular backup of the database to a different machine or storage service, and a tested restore. A single server without a tested restore procedure turns a disk failure into permanent data loss.

## Step 2: separate the web and data tiers {#d4-separate-web-data-tier}

Separating the web and data tiers means running the application on one server and the database on another, connected over the network. The **web tier** (or application tier) handles HTTP requests and runs business logic; the **data tier** stores the data. It is the first and simplest structural change, and it makes every later scaling step possible because each tier can now grow on its own.

```mermaid title="Step 2: application and database on separate servers"
flowchart LR
    U["Users"] --> DNS["DNS"]
    U --> App["App server"]
    App -->|"SQL over the network"| DB[("Database server")]
```

What to notice: the arrow between the app and the database is now a network hop. That one change is both the benefit (independent machines) and the new cost (latency and a new way to fail).

### What it gives you

- **No more contention.** A slow report query consumes the database server's resources, not the web server's. Each machine can be tuned for its job.
- **Independent sizing.** Databases usually want lots of memory (to keep data and indexes cached) and fast disks; application servers usually want CPU. You can buy each what it needs.
- **Independent scaling.** Later you will add many application servers; that is only possible once the database is not inside one of them.
- **Clearer security boundary.** The database server need not be reachable from the internet at all, only from the application servers.

### What it costs

Every query now crosses the network. Within one data centre that adds roughly half a millisecond per round trip (an approximate figure), which is negligible for one query and very noticeable for code that runs 200 queries per page in a loop — the "N+1 query" pattern ([[c8-lazy-loading]]). The application also gains a new failure mode: the database can be up while the network to it is down or slow, so the application needs **connection timeouts and query timeouts** rather than waiting forever.

You now have two single points of failure instead of one, so availability actually drops slightly (both must be up). The [[d4-redundancy-every-tier]] step fixes that.

### Managed databases

On cloud platforms this step often means using a managed database service rather than running your own database server. The provider handles installation, patching, backups and, optionally, a standby copy in another zone. The design is the same — the data tier is separate — but much of the operational work moves to the provider, at a higher price per unit of capacity.

## Step 3: vertical or horizontal scaling {#d4-horizontal-vs-vertical}

When a tier runs out of capacity, there are two ways to add more. **Vertical scaling** (scaling up) replaces a machine with a bigger one: more CPU cores, more memory, faster disks. **Horizontal scaling** (scaling out) adds more machines of the same size and spreads the work across them. Every large system uses both, in different tiers and at different times, and choosing correctly is one of the most frequent decisions in system design.

```mermaid title="Scaling up versus scaling out"
flowchart TB
    subgraph V ["Vertical: a bigger box"]
        S1["Server: 8 cores, 32 GB"] -->|"upgrade"| S2["Server: 64 cores, 512 GB"]
    end
    subgraph H ["Horizontal: more boxes"]
        LB["Load balancer"] --> A1["App 1"]
        LB --> A2["App 2"]
        LB --> A3["App 3"]
        LB --> A4["App 4"]
    end
```

What to notice: the vertical path changes nothing about the architecture, while the horizontal path adds a new component (the load balancer) and quietly requires every app server to be interchangeable.

### Vertical scaling: simple, until it is not

Vertical scaling needs no change to the software. The same program on a bigger machine handles more load, and everything that was simple about one machine stays simple. For databases in particular, a bigger machine is often the best first answer, because distributing a database is hard ([[d4-partitioning]]).

Its limits are real, though:

- **A ceiling.** There is a largest machine you can buy. The biggest cloud instances today have hundreds of virtual CPUs and terabytes of memory — the exact figures change every year — but a workload that grows tenfold yearly will pass them.
- **Cost that grows faster than capacity.** High-end machines cost disproportionately more: a machine with twice the cores and memory typically costs more than twice as much, and because of internal bottlenecks (memory bandwidth, locks inside the software) it does not necessarily handle twice the load.
- **Still one machine.** A bigger single machine is still a single point of failure.
- **Downtime to resize.** Moving to a bigger machine usually means a restart or a failover to a pre-provisioned bigger copy.

### Horizontal scaling: elastic, but demanding

Horizontal scaling adds capacity in units of whole machines and removes the ceiling: if one server handles 600 requests per second, twenty handle roughly 12,000, provided nothing else is shared. It also brings **fault tolerance** — losing one server out of twenty costs 5% of capacity, not 100% — and **elasticity**: servers can be added for a peak and removed afterwards, which is how cloud autoscaling saves money.

It demands three things in return:

1. **A way to spread traffic.** A **load balancer** receives every request and forwards it to one of the servers, skipping any that fail health checks ([[d4-load-balancing]]).
2. **Interchangeable servers.** Any server must be able to handle any request, which means no server may keep important data only in its own memory. That is the subject of [[d4-stateless-vs-stateful]].
3. **A shared tier that can keep up.** Twenty app servers all talking to one database turn the database into the bottleneck. Horizontal scaling of the app tier moves pressure downstream rather than removing it.

### Worked example: sizing the application tier

Suppose estimation says the peak is 10,000 requests per second, and a load test shows one application server saturates at about 1,000 requests per second. The code below sizes the tier with headroom and with the ability to lose a whole availability zone (an isolated part of a cloud region with its own power and networking).

```js title="size-app-tier.js"
// How many app servers? Size for peak, a utilization ceiling and losing a zone.
const peakRps = 10_000;          // from the traffic estimate
const rpsPerServerAtLimit = 1_000; // measured by load-testing one server
const targetUtilization = 0.6;   // leave headroom for spikes and slow requests
const zones = 3;

const usable = rpsPerServerAtLimit * targetUtilization;
const needed = Math.ceil(peakRps / usable);
console.log(`usable capacity per server: ${usable} req/s`);
console.log(`servers needed at peak:     ${needed}`);

// If a whole zone fails, the surviving zones must still carry the peak.
const perZone = Math.ceil(needed / (zones - 1));
const total = perZone * zones;
console.log(`per zone (survive 1 loss):  ${perZone}  -> total ${total}`);

for (let lost = 0; lost <= 1; lost++) {
  const alive = total - lost * perZone;
  const util = peakRps / (alive * rpsPerServerAtLimit);
  console.log(`zones lost ${lost}: ${alive} servers, ` +
              `utilization at peak ${(util * 100).toFixed(0)} %`);
}

const poolPerServer = 20;        // database connections each server keeps open
console.log(`db connections if every server opens its pool: ${total * poolPerServer}`);
```

```output
usable capacity per server: 600 req/s
servers needed at peak:     17
per zone (survive 1 loss):  9  -> total 27
zones lost 0: 27 servers, utilization at peak 37 %
zones lost 1: 18 servers, utilization at peak 56 %
db connections if every server opens its pool: 540
```

Three lessons hide in those numbers.

- **Headroom is deliberate.** Servers are not run at 100%: as utilization approaches saturation, queues form and latency climbs steeply ([[d4-queueing-saturation]]). Targeting about 60% leaves room for spikes and slow requests.
- **Surviving a failure costs capacity.** To lose one of three zones and still carry the peak, you run 27 servers where 17 would do on a good day. That 59% overhead is the price of the availability requirement — a number worth stating in an interview.
- **The downstream tier feels it.** 27 servers with 20 database connections each would open 540 connections. PostgreSQL's default `max_connections` is 100, and each connection consumes memory on the database server. Scaling the app tier forces a plan for the database: smaller pools, a connection pooler such as PgBouncer ([[c7-session-transaction-pooling]]), or fewer, larger app servers.

### Choosing per tier

| | Vertical | Horizontal |
|---|---|---|
| Latency | Best for one request (no extra hops) | Adds a load-balancer hop; otherwise similar |
| Consistency | Easy: one copy of state | Easy for stateless tiers; hard for data tiers (copies or partitions) |
| Cost | Cheap at small sizes, super-linear at the top end | Roughly linear in machines, plus coordination and operations |
| Complexity | Low: no architecture change | Higher: load balancing, statelessness, deployments across many nodes |
| Failure behaviour | One machine: total outage when it fails | Partial: losing 1 of N costs 1/N of capacity |
| Ceiling | The largest machine available | Very high for stateless tiers; limited by shared dependencies |

**Choose vertical when** the tier is hard to distribute (a relational database primary), the load is within a large machine's reach for the foreseeable future, or you need a quick fix while you plan. **Choose horizontal when** the tier is stateless (web and application servers, workers), you need fault tolerance, load varies enough that elasticity saves money, or you have reached the ceiling. The common pattern is: **scale the application tier out early, scale the database up for as long as reasonable, then add replicas for reads and partition only when writes or data size demand it.**

```quiz
Q: A database primary is at 90% CPU at peak. Reads are 85% of its queries and are mostly the same product-page queries. What is the best first step?
- [ ] Shard the database across 8 machines immediately
- [ ] Add more application servers
- [x] Check for slow queries and missing indexes, then offload reads with a cache or read replicas; move to a bigger instance if needed
- [ ] Switch to a different database product
> The cheapest wins come first: a missing index can cut CPU dramatically. With a read-heavy, repetitive workload, a cache or read replicas remove most of the load without changing how writes work. Sharding solves write throughput and data size problems, at high complexity, and neither is indicated here. More application servers would send even more queries to the saturated database.
```

## Step 4: make the application tier stateless {#d4-stateless-vs-stateful}

A **stateless service** keeps no client-specific data in its own memory between requests: everything it needs to handle a request either arrives with the request (a token, an ID) or is fetched from a shared store. Any instance can serve any request. A **stateful service** keeps data that matters in its own memory or disk — a user's session, a game room, a partition of a database — so particular requests must reach a particular instance. Horizontal scaling of the application tier depends on making it stateless; the state does not disappear, it moves to a tier designed to hold it.

### The problem, in a simulation

Before the load balancer arrived, keeping a logged-in user's session in the application server's memory was harmless: there was only one server. With three servers, it breaks in two ways. The program below logs 20 users in, then has each add items to a cart four times, with server B crashing half-way. It compares three designs: sessions in each server's memory with round-robin routing, sessions in memory with **sticky sessions** (the load balancer sends each user to the same server every time), and sessions in a shared store with round-robin routing.

```js title="where-is-the-session.js"
// Where does the session live? Three designs, one server crash.
class SharedStore { constructor() { this.data = new Map(); } }

class AppServer {
  constructor(name, sharedStore) {
    this.name = name;
    this.up = true;
    this.local = new Map();          // in-process memory: dies with the server
    this.store = sharedStore;        // null means "keep sessions locally"
  }
  sessions() { return this.store ? this.store.data : this.local; }
  login(user) { this.sessions().set('session:' + user, { user, cart: [] }); }
  addToCart(user, item) {
    const s = this.sessions().get('session:' + user);
    if (!s) return false;            // the user looks logged out
    s.cart.push(item);
    return true;
  }
  crash() { this.up = false; this.local = new Map(); }
}

function run(label, { shared, sticky }) {
  const store = shared ? new SharedStore() : null;
  const servers = ['A', 'B', 'C'].map((n) => new AppServer(n, store));
  let rr = 0;
  const route = (user) => {
    const alive = servers.filter((s) => s.up);
    if (sticky) {                    // same user -> same server while it lives
      const home = servers[user % servers.length];
      return home.up ? home : alive[user % alive.length];
    }
    return alive[rr++ % alive.length];   // plain round robin
  };

  const users = Array.from({ length: 20 }, (_, i) => i);
  users.forEach((u) => route(u).login(u));
  let ok = 0, failed = 0;
  for (let step = 0; step < 4; step++) {
    if (step === 2) servers[1].crash();  // server B dies half-way through
    for (const u of users) {
      if (route(u).addToCart(u, 'item' + step)) ok++; else failed++;
    }
  }
  console.log(`${label.padEnd(30)} ok ${String(ok).padStart(3)}  ` +
              `failed ${String(failed).padStart(3)}`);
}

run('local memory + round robin', { shared: false, sticky: false });
run('local memory + sticky', { shared: false, sticky: true });
run('shared store + round robin', { shared: true, sticky: false });
```

```output
local memory + round robin     ok  14  failed  66
local memory + sticky          ok  66  failed  14
shared store + round robin     ok  80  failed   0
```

Trace what happened in each design.

- **Local memory with round robin** failed 66 of 80 requests. A user's login landed on one server and their next request usually on another, which had never heard of them. They appear logged out at random. Even before the crash, every request in the first two rounds failed, because 20 users across 3 servers shifted each user to a different server each round.
- **Sticky sessions** fixed the routing: every request before the crash succeeded. But the 7 users whose home was server B lost their sessions — and their carts — when it crashed, so their 14 later requests failed. Sticky sessions also make load uneven (one heavy user is stuck to one server) and make it awkward to remove a server for a deploy, because its users' sessions go with it.
- **A shared store** made every server interchangeable. The crash of B did not matter: the next request went to A or C, which read the same session. That is what "stateless application tier" means in practice.

### How to make a service stateless

The recipe is to find every piece of per-user or per-request state the server keeps between requests, and move it:

| State | Stateless home | Notes |
|---|---|---|
| Login session | A shared session store (for example Redis, see [[c10-session-store]]) keyed by a session ID in a cookie, or a signed token the client sends | Signed tokens such as JWTs carry claims in the request, but revoking them before expiry still needs a shared deny-list or short lifetimes ([[c9-session-vs-token-auth]]) |
| Shopping cart, drafts | The database or a shared store keyed by user | Durable across devices too |
| Uploaded files | Object storage, not the server's local disk | A local file is invisible to the other servers and lost when the server is replaced |
| In-memory caches | Acceptable if they are only caches (data also exists elsewhere) | Each server's copy may differ briefly; never the only copy |
| Scheduled jobs | A shared scheduler or a queue with workers | A cron job on "server 1" runs zero or N times when servers come and go |

The result is a tier you can grow, shrink, restart and redeploy freely. Autoscaling, rolling deployments and replacing failed machines all become routine operations.

### When stateful is right

Statelessness is the default for the application tier, not a universal rule. Some components are stateful by nature: a database primary holds the data; a partition leader in a message log owns its partition; a WebSocket server holds open connections for the users connected to it; a multiplayer game server holds a match in memory because a round trip to a shared store on every move would be too slow. For these, the design question changes from "how do I remove the state?" to "how do I place it, copy it and recover it?" — routing requests by key ([[d4-consistent-hashing]]), replicating the state ([[d4-replication]]) and electing a new owner when one fails ([[d4-leader-election]]). A useful hybrid, common in chat systems, keeps connections stateful but persists the important state (messages, room membership) to a shared store, so a client that reconnects to a different server can carry on.

> [!MISTAKE] "We'll just use sticky sessions"
> Sticky sessions hide the problem until the first crash or deploy, then lose every session on that server. They are acceptable as a performance optimisation on top of a shared store (local caching of a session that also exists elsewhere), not as the only copy.

```quiz
Q: An app tier of 10 servers keeps each user's uploaded profile photo on the local disk of whichever server received the upload. What goes wrong first, and what is the fix?
- [ ] Nothing, as long as sticky sessions are enabled
- [ ] The photos are fine, but uploads are slow
- [x] Other servers cannot serve the photo, and it is lost when that server is replaced; store photos in shared object storage and keep only the URL
- [ ] The database fills up with photo bytes
> A file on one server's disk exists only on that server, so any request routed elsewhere gets a missing image, and autoscaling or replacing that server deletes it. Sticky sessions would route the uploader back to the same server but not other users viewing the photo. Object storage gives every server (and a CDN) the same copy, and the database stores only a reference.
```

## Step 5: replicate the database

With a stateless app tier that can grow, the database becomes both the bottleneck and the biggest single point of failure. **Replication** keeps copies of the database on several servers. In the common **primary–replica** (leader–follower) arrangement, all writes go to one **primary**, which streams its changes to one or more **replicas**; reads can be served by the replicas ([[d4-leader-follower]], [[d5-read-replicas]]).

```mermaid title="Step 5: primary for writes, replicas for reads"
flowchart LR
    U["Users"] --> LB["Load balancer"]
    LB --> A1["App 1"]
    LB --> A2["App 2"]
    LB --> A3["App 3"]
    A1 -->|"writes"| P[("Primary")]
    A2 -->|"writes"| P
    A1 -.->|"reads"| R1[("Replica 1")]
    A2 -.->|"reads"| R2[("Replica 2")]
    A3 -.->|"reads"| R1
    P -->|"replication stream"| R1
    P -->|"replication stream"| R2
```

What to notice: writes still converge on one machine, so replication scales reads, not writes. The replication arrows are the new source of trouble: replicas lag behind the primary.

Replication gives you two things. **Read scaling**: a read-heavy workload (the 40:1 photo app from [[d4-workload-shape]]) can add replicas until reads are cheap. **Failover**: if the primary dies, a replica can be promoted to become the new primary.

It brings two costs. **Replication lag**: replicas are updated slightly after the primary — usually milliseconds, sometimes seconds under load — so a user who writes and immediately reads from a replica may not see their own change ([[d4-replication-lag]], [[d5-read-after-write]]). The usual fix is to send a user's reads to the primary for a short time after they write, or for data they own. And **failover risk**: if replication is asynchronous, the newest writes on a failed primary may not have reached any replica and are lost when a replica is promoted ([[d4-sync-async-replication]]).

## Step 6: add a cache and a CDN

Two more components take load off everything behind them.

A **cache** keeps frequently read data in memory — in a shared store such as Redis or Memcached — so most reads skip the database ([[d5-caching]]). For read-heavy, skewed workloads, a cache with a high hit ratio can reduce database read load by an order of magnitude, as the simulations in [[d4-components-data-flow]] and [[d4-latency-freshness-cost]] showed. The costs are stale data and the work of keeping the cache in step with the database ([[d5-cache-invalidation]]).

A **content delivery network (CDN)** is a network of caching servers placed in many cities. Static content — images, video, JavaScript and CSS files — is served from the CDN location nearest the user instead of from your servers ([[d5-cdn]]). For the photo app, where image bandwidth at peak was about 33 Gbit/s, the CDN carries almost all of that traffic. Users far from your data centre see far lower latency, because a request to a nearby city takes a few milliseconds instead of a cross-ocean round trip of 100 ms or more.

```mermaid title="Steps 4 to 6 together: one data centre"
flowchart LR
    U["Users"] --> CDN["CDN (static files)"]
    U --> LB["Load balancer"]
    CDN -->|"on miss"| OS[("Object storage")]
    LB --> A1["App servers (stateless)"]
    A1 --> C[("Cache")]
    A1 --> SS[("Session store")]
    A1 --> P[("DB primary")]
    A1 -.-> R[("DB replicas")]
    P --> R
```

What to notice: users now touch two entry points — the CDN for static files and the load balancer for dynamic requests — and the app servers hold no state of their own; every box to their right does.

At this point, a further step often appears: a **message queue** between the web tier and slow work. Sending email, resizing images and generating reports are handed to a queue and done by separate worker servers, so user requests return quickly and the workers can scale on queue length ([[d5-queues]]). And once the database's *write* load or data size exceeds one primary, the last structural step is **partitioning** (sharding): splitting the data across several primaries by a key ([[d4-partitioning]]). Partitioning is powerful and expensive; it comes last because everything before it is cheaper.

## Step 7: redundancy at every tier {#d4-redundancy-every-tier}

Redundancy at every tier means that no single machine, process or network path can stop the system: every tier has at least two instances, placed so that one fault cannot take out both, and the system routes around a failed instance automatically. Scaling out the app tier gave it redundancy almost by accident. The other tiers — the load balancer, the database, the cache, the session store, even DNS — need it deliberately, because availability is set by the weakest link on the request path.

### Find the single points of failure

The method is mechanical. Trace a request through the diagram and, for each component, ask: if this one instance disappears now, does the request still succeed? Any "no" is a single point of failure. In the step 6 diagram, a careless build has several: one load balancer, one database primary with no standby, one cache server whose loss sends every read to the database at once, one session store.

### The arithmetic of redundancy

Components on a request path are in **series**: the request needs all of them, so their availabilities multiply. Copies of a component are in **parallel**: the tier fails only if every copy fails at once, so the *unavailabilities* multiply. The program below applies those two rules to the journey so far, assuming each single instance is available 99.9% of the time.

```js title="availability-by-tier.js"
// Availability of a request path: every tier in series, copies in parallel.
const MINUTES_PER_YEAR = 365 * 24 * 60;

const series = (...parts) => parts.reduce((a, p) => a * p, 1);
// n independent copies: the tier is down only if every copy is down at once
const parallel = (a, n) => 1 - Math.pow(1 - a, n);

function report(label, a) {
  const minutes = (1 - a) * MINUTES_PER_YEAR;
  console.log(`${label.padEnd(36)} ${(a * 100).toFixed(4).padStart(8)} %` +
              `  ~${Math.round(minutes).toLocaleString('en-US').padStart(5)} min down/year`);
}

const box = 0.999;   // assume each single machine or service is up 99.9% of the time

report('one server does everything', box);
report('web + db on separate servers', series(box, box));
report('LB + web + cache + db, one of each', series(box, box, box, box));
report('two of each (independent failures)',
  series(parallel(box, 2), parallel(box, 2), parallel(box, 2), parallel(box, 2)));

// Copies that share a rack, power feed or zone do not fail independently.
// (The two-zone line treats each tier separately: a rough approximation.)
const zone = 0.9995;          // assumed availability of the shared zone itself
report('two of each, all in one zone',
  series(zone, parallel(box, 2), parallel(box, 2), parallel(box, 2), parallel(box, 2)));
report('two of each, spread over two zones',
  series(parallel(box * zone, 2), parallel(box * zone, 2),
         parallel(box * zone, 2), parallel(box * zone, 2)));
```

```output
one server does everything            99.9000 %  ~  526 min down/year
web + db on separate servers          99.8001 %  ~1,051 min down/year
LB + web + cache + db, one of each    99.6006 %  ~2,099 min down/year
two of each (independent failures)    99.9996 %  ~    2 min down/year
two of each, all in one zone          99.9496 %  ~  265 min down/year
two of each, spread over two zones    99.9991 %  ~    5 min down/year
```

The table tells the story of this whole lesson in six lines.

- **Splitting into tiers without redundancy makes availability worse.** Each new single component is another thing that can break: four tiers of one instance each give about 35 hours of downtime a year, four times the single server's.
- **Two of each, failing independently, is dramatically better** — on paper. The 2 minutes a year is an ideal: it assumes failover is instant and that the two copies never fail for the same reason.
- **Copies that share a failure domain are not independent.** Putting both copies in one zone means a zone outage (power, cooling, network) takes both. The whole system can then be no more available than the zone — here about 4.4 hours a year.
- **Spreading copies across zones** recovers most of the benefit. This is why cloud architectures place instances in at least two, usually three, availability zones.

The model also leaves out the largest real-world causes of outages: a software bug or bad configuration deployed to every copy at once. Redundancy protects against independent faults; staged rollouts, quick rollback and isolation protect against correlated ones ([[d4-design-goals]]).

### Redundancy tier by tier

| Tier | Redundancy technique | Failover speed (typical, approximate) | What can be lost |
|---|---|---|---|
| DNS | Several name servers, often a managed provider with many locations | Resolver retries; near-instant | Nothing; changes propagate by TTL |
| Load balancer | A pair with a floating IP, or a managed load balancer spread across zones | Seconds | In-flight connections |
| App servers | N+1 or more across zones; health checks remove failed ones | Seconds (next health-check interval) | In-flight requests only, if stateless |
| Cache | Replicas per shard, or tolerate loss and refill from the database | Seconds | Cached data (refilled, but a cold cache floods the database) |
| Session store | Replicated store | Seconds | Recent sessions, depending on replication |
| Database | Standby replica with automated promotion | Tens of seconds to minutes | Recent writes if replication is asynchronous |
| Data overall | Backups in a different location, point-in-time recovery | Hours | Data since the last backup |

Two forms of standby are common. **Active–passive** keeps a standby that takes over only when the active fails — simple, but the standby's capacity sits idle and the switch takes time. **Active–active** has every copy serving traffic all the time — no idle capacity and no switch, but each copy must be able to carry the extra load when another fails (the N+1 sizing above), and for data tiers it raises the question of conflicting writes ([[d7-active-active-passive]]).

### Failure walkthrough: an app server dies at peak

1. **t = 0 s.** App server 7 of 27 crashes (out of memory). Requests in flight on it fail; clients see errors or retry.
2. **t = 0–10 s.** The load balancer still sends it new requests until its **health check** fails — typically a few consecutive failed checks at intervals of a few seconds. Those requests fail too. Shorter intervals detect failure faster but risk removing servers that are only briefly slow ([[d4-health-check-routing]]).
3. **t ≈ 10 s.** Server 7 is marked unhealthy and removed from rotation. Traffic spreads across the 26 remaining servers; utilization rises from about 37% to about 38%.
4. **Nothing else is lost**, because the tier is stateless: sessions live in the shared store.
5. **Minutes later.** Autoscaling or the orchestrator starts a replacement; it passes its health checks and joins.

### Failure walkthrough: the database primary dies

1. **t = 0 s.** The primary's host fails. Writes start failing; reads served by replicas continue.
2. **t = 0–30 s.** A failover controller confirms the primary is really gone, not just slow — declaring it dead too eagerly risks two primaries at once ("split brain", [[d4-split-brain-fencing]]).
3. **t ≈ 30–60 s.** The most up-to-date replica is promoted. Other replicas are re-pointed to follow it. Application servers must reconnect to the new primary, via an updated DNS name or a proxy.
4. **Writes resume.** If replication was asynchronous, writes acknowledged by the old primary in its last moments may be missing. The requirements decide whether that is acceptable ([[d4-design-constraints]]); if it is not, the design needs synchronous replication to at least one standby, at the cost of write latency.
5. **Later.** The old primary, if it comes back, must not accept writes; it is rebuilt as a replica.

## Step 8: multi-datacenter evolution {#d4-multi-datacenter-evolution}

Multi-datacenter evolution is the step where a system that ran in one data centre (or one cloud region) starts running in two or more, far apart. It is taken for two reasons: **availability** — surviving the loss of an entire data centre or region, which zone redundancy cannot cover — and **latency** — serving users on other continents from nearby, since no amount of optimisation beats the speed of light across an ocean. It is the most expensive step in the journey, because it forces decisions about routing users, copying data over long, slow, unreliable links and failing over a whole site.

```mermaid title="Step 8: two data centres with geo-routing"
flowchart TB
    U1["Users in Europe"] --> GD["Geo-aware DNS / global load balancer"]
    U2["Users in Asia"] --> GD
    GD -->|"nearest healthy site"| DC1
    GD -->|"nearest healthy site"| DC2
    subgraph DC1 ["Data centre 1 (Europe)"]
        L1["Load balancer"] --> W1["App servers"] --> D1[("Database")]
    end
    subgraph DC2 ["Data centre 2 (Asia)"]
        L2["Load balancer"] --> W2["App servers"] --> D2[("Database")]
    end
    D1 <-->|"cross-region replication (asynchronous, ~100+ ms away)"| D2
```

What to notice: the stateless tiers are simply duplicated. The hard part is the single arrow between the two databases — everything about consistency and failover in a multi-site design is about that arrow.

### Routing users

**Geo-aware DNS** (GeoDNS) answers a DNS lookup with the IP address of the data centre nearest the user, judged by the location of their DNS resolver. A **global load balancer** or **anycast** (the same IP address announced from many locations, with the network delivering each packet to the nearest) does the same job at a different layer ([[d4-geo-dns-routing]], [[d7-global-traffic]]). When a site fails health checks, routing sends its users to the next nearest site. DNS-based failover is slowed by caching: resolvers and clients may hold the old answer for the record's time to live and sometimes longer, so DNS records used for failover usually have short TTLs.

### Copying data

The stateless tiers are easy to copy; the data is not. Options, from simplest to hardest:

- **Active–passive across regions.** All writes go to the primary region; the other region holds an asynchronously updated replica and a scaled-down copy of the app tier, ready to take over. Reads may be served locally (slightly stale). Simple, but writes from far users pay the cross-region round trip, and failover loses any writes not yet replicated.
- **Data partitioned by region.** Each user's data lives in their "home" region; requests for it are routed there. Most traffic stays local, and there are no write conflicts, but cross-region interactions (a European user messaging an Asian user) need extra work. Regulatory data-residency rules often push designs this way ([[d7-data-residency]]).
- **Active–active, multi-leader.** Both regions accept writes for the same data and replicate to each other. Lowest latency everywhere, but two users can change the same record in different regions at the same moment, creating **write conflicts** that must be detected and resolved ([[d4-single-multi-leader]], [[d4-conflict-resolution]]). Choose this only for data that tolerates it — counters, carts, presence — or with a database built for it.

### What changes operationally

A second site doubles much of the infrastructure, and the passive copy in an active–passive design is capacity you pay for and hope not to use. Deployments must roll out to each site, ideally one at a time so a bad release does not hit both. Configuration, secrets and schema changes must stay in step. And **failover must be rehearsed**: a standby site that has never taken real traffic will fail in surprising ways the day it is needed. Teams that rely on regional failover typically practise it on a schedule ([[d7-region-evacuation]], [[d7-disaster-recovery]]).

### Failure walkthrough: a whole region goes dark

1. **Detection.** Health checks from outside the region fail; monitoring alerts. Automated systems or an on-call engineer decide this is a regional outage, not a blip — false alarms here are costly.
2. **Traffic.** Global routing stops sending users to the failed region. Users whose DNS answers are cached keep trying the old address until their cached record expires.
3. **Data.** In an active–passive design, the replica in the surviving region is promoted to primary. Writes in the last seconds before the outage that had not replicated are missing; how many depends on replication lag (the **recovery point objective**, [[d7-rto-rpo]]).
4. **Capacity.** The surviving region now takes all traffic. If it was sized only for its own users, it overloads — unless it was sized with headroom or can scale out fast. Shedding low-priority traffic protects the core path ([[d7-load-shedding]]).
5. **Return.** When the failed region recovers, its old data must be reconciled with the writes that happened elsewhere before it can serve traffic again.

> [!TIP] Ask before going multi-region
> Multi-region is justified by a requirement: users on several continents with tight latency targets, an availability target a single region cannot meet, or a legal rule about where data lives. Without one, a single region with redundancy across zones is usually the better design.

```quiz
Q: Users in Australia see 300 ms extra latency on every page because the only data centre is in Virginia. Pages are mostly static images and scripts, plus a few personalised API calls. What is the cheapest effective first step?
- [ ] Build an active–active second region in Australia with multi-leader replication
- [x] Put static content behind a CDN with Australian locations, then measure what latency remains on the API calls
- [ ] Buy a bigger server in Virginia
- [ ] Shard the database by country
> Most of the page weight is static, which a CDN serves from a nearby city with no change to the data tier. A bigger server cannot reduce network distance. A second region with multi-leader writes is the expensive answer and introduces write conflicts; it is justified only if the remaining personalised API latency still breaks a requirement. Sharding addresses data size and write throughput, not distance.
```

## The whole journey at a glance

| Step | Limit that forces it | Change | New cost or problem |
|---|---|---|---|
| 1 Single server | — | Everything on one machine | Contention, ceiling, single point of failure |
| 2 Separate tiers | App and DB compete for resources | Database on its own server | Network hop; two SPOFs |
| 3 Scale up | One machine's CPU/memory full | Bigger machines | Super-linear cost, hard ceiling, still a SPOF |
| 4 Scale out + stateless | Ceiling or need for fault tolerance on the app tier | Load balancer, many stateless app servers, shared session store | Pressure moves to the database; connection counts |
| 5 Replicate DB | DB read load; DB is a SPOF | Primary + replicas, failover | Replication lag; failover can lose writes |
| 6 Cache, CDN, queue | Repeated reads; static bandwidth; slow work in requests | Cache, CDN, queue + workers | Staleness, invalidation, asynchronous failure handling |
| 7 Redundancy everywhere | Any single instance can cause an outage | Two or more of everything across zones | Cost of spare capacity; failover design |
| 8 Multi-datacenter | Regional outages; distant users | Geo-routing, cross-region replication | Write conflicts or lost writes; operational doubling |
| (later) Partition | DB writes or data size beyond one primary | Shard by key | Cross-shard queries, rebalancing, hot keys |

## In real systems

Real systems rarely follow this path cleanly. Cloud platforms make some steps nearly free from day one: a managed database with a standby in another zone, a managed load balancer across three zones and a CDN can all be configured in an afternoon, so many teams start at what this lesson calls step 7. Others skip steps because their workload is unusual — a video service needs a CDN almost immediately, while an internal analytics tool may never need one.

The underlying lesson holds regardless. Each step exists because of a measured limit, and each one adds cost and new failure modes. Teams that scale well watch the metrics that predict the next limit — database CPU and connection counts, cache hit ratio, replication lag, p99 latency per tier — and make the next change before the limit is hit, not during the outage.

## Trade-offs and alternatives

| Option | Latency | Consistency | Cost | Complexity | Failure behaviour | Choose this when... |
|---|---|---|---|---|---|---|
| Single server | Lowest | Trivial | Lowest | Lowest | Total outage on any fault | Prototypes, internal tools, low stakes |
| One region, redundant tiers across zones | Low for nearby users | Strong on the primary; replicas slightly stale | Moderate (spare capacity) | Moderate | Survives machine and zone loss | Most products; the default target |
| Active–passive multi-region | Low reads locally; far writes pay distance | Stale reads remote; failover may lose recent writes | High (idle standby region) | High | Survives region loss after a failover | An availability target beyond one region, writes mostly from one area |
| Region-partitioned data | Low for most requests | Strong within a region | High | High | A region's outage affects its own users unless also replicated | Clear user geography, data residency rules |
| Active–active multi-leader | Lowest everywhere | Conflicts must be resolved | Highest | Highest | Keeps serving through region loss | Global low-latency writes on data that tolerates merging |

**Serverless and fully managed platforms** are an alternative to building most of this yourself: the provider scales and replicates the compute and storage, and you pay per request. They trade control and sometimes cost at high steady load for far less operational work, and they still need the design thinking here — especially about state, limits and where data lives ([[d7-serverless]]).

## Common mistakes

**Scaling the wrong tier.** Adding app servers when the database is saturated makes things worse — more connections and more queries to the bottleneck. Find the bottleneck first.

**Scaling out a stateful app.** Adding servers behind a load balancer while sessions, uploads or scheduled jobs live on individual servers causes random logouts, missing files and duplicated jobs.

**Forgetting downstream limits.** Every app server opens database connections; 50 servers with pools of 20 is 1,000 connections. Plan pooling with the scale-out.

**Redundancy in one failure domain.** Two copies on the same host, rack or zone fail together. Spread copies across zones.

**Never testing failover.** A standby that has never been promoted, or a backup never restored, is a hope rather than redundancy.

**Going multi-region without a requirement.** It doubles cost and adds consistency problems; a CDN and zone redundancy often meet the actual need.

**Treating the journey as a checklist.** Drawing every step's components for a system with 50 requests per second is the buzzword design [[d4-design-for-requirements]] warns against.

## Interview perspective

"How would you scale this?" is asked in almost every system design interview, and "walk me through scaling a web app from one server to millions of users" is a classic standalone question. Interviewers listen for whether each step is motivated by a limit and whether you know its cost.

> [!INTERVIEW] What a strong answer sounds like
> "I'd start with the app and database on separate servers. The first limit is usually database reads, so I'd add a cache for hot data and read replicas, accepting a little lag — authors read their own writes from the primary. To scale the app tier I'd make it stateless by moving sessions to Redis and files to object storage, then put several servers behind a load balancer across three zones, sized so losing one zone still carries the peak. The database gets a standby in another zone with automatic failover. Static content goes to a CDN. Only if writes outgrow one primary would I shard, and only if we need to survive a region loss or serve another continent would I add a second region."

Questions and what a strong answer covers:

- **Vertical or horizontal?** Per tier: stateless tiers out, databases up first, then replicas, then partitioning. Mention cost curve, ceiling, SPOF and complexity.
- **Why must app servers be stateless to scale out?** Any server must handle any request, and servers come and go; local state is lost or invisible. Name where each kind of state moves.
- **What's wrong with sticky sessions?** Uneven load, sessions lost on crash or deploy, harder scale-in. Acceptable only on top of a shared store.
- **How do you remove single points of failure?** Trace the request path; two or more instances per tier in separate failure domains; automatic health-checked failover; show the availability arithmetic.
- **What happens when the primary database fails?** Detection, promotion, reconnection, possible lost writes with asynchronous replication, split-brain prevention.
- **When would you go multi-region, and how do you keep data in sync?** A latency, availability or residency requirement; active–passive vs partitioned vs active–active, and the conflict or data-loss trade-off each brings.

Follow-ups they push on: "Your database is at 95% CPU — what now?", "How many app servers do you need?" (show the sizing with headroom and failure), "What does a cold cache do after a restart?", "How do you deploy without downtime?" and "What happens to users mid-session during a region failover?"

Common mistakes that cost candidates: jumping straight to sharding or multi-region, scaling out without addressing state, ignoring the database connection limit, quoting availability without saying what fails together, and describing a step without its cost.

## Practice

### Easy: name the next step

For each symptom, name the step from this lesson that addresses it and one cost it brings. (a) A nightly report makes the website slow because they share a machine. (b) Users report being logged out randomly after a second app server was added. (c) The database is at 80% CPU, 90% of queries are reads of the same popular items. (d) Users in Brazil wait 2 seconds for images served from Europe.

> [!HINT] Hint
> Match each symptom to the limit in the "whole journey" table.

> [!HINT] Solution
> (a) Separate the web and data tiers (and ideally run reports on a replica); cost: a network hop and a second machine to run. (b) Make the app tier stateless by moving sessions to a shared store; cost: an extra component and a network round trip per request to read the session. (c) Add a cache for the hot items and/or read replicas; cost: stale reads and invalidation work, or replication lag. (d) Put images behind a CDN with South American locations; cost: CDN fees and cache-invalidation rules for changed images (versioned URLs avoid most of them).

### Medium: size and protect a tier

An API must handle 24,000 requests per second at peak. Load testing shows one server saturates at 1,500 requests per second. The team targets at most 65% utilization at peak and wants to survive the loss of one of three zones. Each server opens a database pool of 10 connections, and the database allows 300 connections. (1) How many servers per zone and in total? (2) What is utilization at peak in normal operation and after losing a zone? (3) Does the database connection limit hold, and if not, what are two fixes?

> [!HINT] Hint
> Usable capacity per server is saturation × target utilization. The servers in two zones must carry the whole peak.

> [!HINT] Solution
> (1) Usable per server = 1,500 × 0.65 = 975 req/s. Servers needed at peak = ⌈24,000 / 975⌉ = ⌈24.6⌉ = 25. To survive losing a zone, two zones must hold 25: ⌈25 / 2⌉ = 13 per zone, 39 in total. (2) Normal: 24,000 / (39 × 1,500) ≈ 41%. After losing a zone: 24,000 / (26 × 1,500) ≈ 62%, under the 65% ceiling. (3) 39 × 10 = 390 connections, above the limit of 300. Fixes: put a connection pooler (such as PgBouncer in transaction mode) between the app servers and the database so hundreds of client connections share a smaller number of database connections; reduce each server's pool (to 7, giving 273), checking that request latency does not suffer from waiting for a connection; or move read traffic to replicas so the primary's limit covers only writes.

### Hard: plan the evolution of a growing product

An online learning platform today runs on one server with PostgreSQL: 20,000 daily users, mostly in India, watching video lessons (served from the same server) and taking quizzes. In 18 months the business expects 2 million daily users across India, Southeast Asia and Europe, a contract requiring 99.95% monthly availability, and a rule that European users' personal data stays in the EU. Describe the sequence of changes, in order, with the limit or requirement that justifies each, and draw (in words or Mermaid) the final architecture. Say what you would not do and why.

> [!HINT] Hint
> Separate the three forces: video bandwidth (a CDN problem), availability (redundancy across zones, maybe regions) and data residency (where personal data lives). Video is the largest load by far.

> [!HINT] Solution
> 1. **Move video off the server now.** Video bandwidth dwarfs everything else. Store videos in object storage and serve them through a CDN with locations in India, Southeast Asia and Europe. This removes most load and most user-facing latency at once.
> 2. **Separate tiers and add backups.** Put PostgreSQL on its own managed instance with automated backups and point-in-time recovery.
> 3. **Make the app tier stateless and scale out across zones.** Sessions in a shared store, quiz uploads in object storage; several app servers behind a load balancer across three zones, sized so one zone's loss still carries peak.
> 4. **Database redundancy.** A synchronous or semi-synchronous standby in another zone with automated failover; one or two read replicas for course catalogue and progress reads. Cache the catalogue, which is read constantly and changes rarely.
> 5. **Check the SLO.** 99.95% allows about 22 minutes of bad time a month. Zone-redundant tiers plus a database failover of about a minute fit, provided deployments are staged and roll back automatically. A second region for availability alone is probably not required; state that judgement and the risk (a full-region outage would breach the SLO).
> 6. **Data residency.** Create an EU region that holds EU users' personal data (accounts, progress, quiz answers), with its own app tier and database; route EU users there by account home region. Course content (videos and catalogue) is not personal data and is shared through the CDN. Asian users stay in the India region.
>
> Final shape: a CDN in front of object storage for video; a global DNS layer routing users to their home region; in each of two regions (India and EU), a load balancer, stateless app servers across three zones, a cache, a PostgreSQL primary with a zone standby and read replicas, and a queue with workers for certificates and emails.
>
> **Not doing:** sharding PostgreSQL (2 million users' progress records fit comfortably in one primary per region on these numbers); active–active multi-leader replication between regions (unnecessary, since each user's data has one home); microservices for each feature (no team or scale reason yet).

## Quick revision {#quick-revision}

- Journey: single server → separate web/data tiers → scale up → stateless app tier behind a load balancer (scale out) → DB replicas → cache, CDN, queue → redundancy in every tier across zones → multiple data centres → partitioning when writes or size outgrow one primary.
- Each step is forced by a measured limit and brings a new cost; make the smallest change that removes the current limit.
- Single server limits: contention, capacity ceiling, single point of failure. Back it up and test restores from day one.
- Separate tiers: independent sizing and scaling, security boundary; costs a network hop (~0.5 ms in a data centre), needs timeouts, adds a second SPOF.
- Vertical: no code change, but ceiling, super-linear cost, still a SPOF, resize downtime. Horizontal: elastic, fault tolerant, but needs a load balancer, stateless servers and a downstream tier that can keep up.
- Rule of thumb: app tier out early; database up, then replicas, then shards.
- Sizing: servers = ⌈peak ÷ (saturation × target utilization)⌉; to survive losing one of Z zones, put ⌈servers ÷ (Z − 1)⌉ in each zone. Check database connections: servers × pool size vs `max_connections` (PostgreSQL default 100).
- Stateless: no per-client state kept between requests; sessions to a shared store or signed tokens (revocation still needs state), files to object storage, jobs to a shared scheduler or queue. Sticky sessions lose state on crash or deploy.
- Stateful by nature: DB primaries, partition leaders, WebSocket and game servers — place, replicate and recover the state instead.
- Replication: primary takes writes, replicas serve reads; replication lag breaks read-your-writes; asynchronous failover can lose recent writes.
- Availability: series multiply availabilities; parallel copies multiply unavailabilities. Four single tiers at 99.9% ≈ 99.6%; two of each ≈ 99.9996% if independent, but copies in one zone are capped by the zone.
- Multi-datacenter: for region-level availability, distant-user latency or residency. Routing by GeoDNS, global load balancer or anycast; data by active–passive, region partitioning or multi-leader (conflicts). Rehearse failover.

## Key takeaways {#key-takeaways}

- Large systems grow one forced step at a time; knowing which limit forces which step is more useful than memorising the final diagram.
- Scale stateless tiers horizontally and keep the database on one primary as long as reasonable, adding replicas and caches before partitioning.
- Horizontal scaling only works once servers are interchangeable — state moves to stores built to hold it, and scaling out moves pressure to those stores.
- Every new tier without redundancy lowers availability; redundancy helps only when copies sit in separate failure domains and failover is automatic and tested.
- A second data centre buys region-level resilience and lower latency for distant users at the price of cross-region data replication, conflicts or lost writes, and doubled operations — take it when a requirement demands it.
