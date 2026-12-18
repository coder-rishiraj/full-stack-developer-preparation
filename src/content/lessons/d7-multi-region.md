---
summary: Running one system in several geographic regions buys lower latency for distant users, survival when a whole region fails, and a way to keep data inside a jurisdiction, at the price of physics, money and much harder data problems. This lesson teaches how traffic is steered between regions, how data residency shapes the architecture, how data is replicated across regions and how conflicts are resolved, how to evacuate a region safely, and how cells limit the blast radius of failures inside and across regions.
difficulty: advanced
minutes: 120
objectives:
  - Explain the three reasons to go multi-region (latency, regional failure, residency) and estimate the latency cost of crossing regions from distance alone
  - Compare DNS-based routing, anycast and global load balancers, and design request locality so a user's request stays inside one region
  - Design for data residency by separating regional data planes from a global control plane and finding the hidden paths through which personal data leaves a region
  - Choose between home-region ownership, multi-writer replication with conflict resolution, and cross-region consensus, and show how last-writer-wins and CRDT merges behave on concurrent updates
  - Size capacity so any one region can be evacuated, plan and drill an evacuation, and use cell-based architecture to shrink the blast radius of failures
---

## Introduction

A system that runs in one cloud region lives in one metropolitan area. A region is a group of data centres (on AWS, Azure and Google Cloud these are split into **availability zones**, separate buildings with independent power and networking) a few kilometres to tens of kilometres apart. Spreading a service across the zones of one region protects it against a building losing power or a rack catching fire. It does not protect against the failure of the region as a whole: a bad configuration push to the region's control plane, a networking fault that isolates the region, a storm that takes out the metro's fibre, or a dependency that only exists in that region falling over. Every major cloud provider has had region-wide incidents lasting hours.

Single-region systems also have a latency floor. A user in Sydney talking to a server in Virginia waits at least 120 ms per round trip because of the speed of light in fibre, before any server work happens. A page that needs five sequential round trips takes more than half a second to start rendering for that user, however fast the servers are.

And some data is not allowed to live anywhere you like. Banking regulators, health-data laws and national privacy laws can require that certain personal data is stored, or processed, inside a particular country or bloc.

A **multi-region architecture** runs the system in two or more geographically separate regions to address one or more of these: latency for distant users, survival of a regional failure, and data residency. It is one of the most expensive decisions in system design. Running in a second region roughly doubles infrastructure for the parts you replicate, introduces replication lag and conflicting writes, makes every deployment and incident involve more moving parts, and creates new failure modes (the link between regions can break while both regions stay up). The engineering is in choosing *which* problem you are solving, and building only as much multi-region machinery as that problem requires.

This lesson takes the pieces in the order a design conversation usually meets them: how users reach the right region ([[d7-global-traffic|global traffic routing]]), where data is allowed to live ([[d7-data-residency|data residency]]), how data moves between regions and what happens when two regions change the same thing ([[d7-cross-region-data|cross-region replication]]), how to move all traffic out of a failing region ([[d7-region-evacuation|region evacuation]]), and how to stop one failure from taking everything down ([[d7-cell-architecture|cell-based architecture]]).

## Before you start

- **Replication basics** — leaders, followers, synchronous versus asynchronous replication and replication lag. See [[d4-replication]], [[d4-sync-async-replication]] and [[d4-replication-lag]]; the database-level view is in [[d5-db-replication]] and [[d5-multi-region-replication]].
- **Consistency models** — what strong, eventual and causal consistency promise, and why the CAP and PACELC trade-offs force a choice when regions are far apart. See [[d4-consistency]], [[d4-cap]] and [[d4-pacelc]].
- **Availability, RTO and RPO** — nines, recovery time objective and recovery point objective. See [[d4-availability]], [[d7-rto-rpo]] and [[d7-disaster-recovery]].
- **Active-active and active-passive** — the two basic deployment shapes, taught in [[d7-active-active-passive]].
- **Load balancing and DNS** — what a load balancer does and how DNS resolves a name. See [[d4-load-balancing]], [[d4-geo-dns-routing]] and [[c4-dns]].
- **Conflict resolution and logical clocks** — useful for the replication section. See [[d4-conflict-resolution]] and [[d4-logical-clocks]].

## The intuition: a chain of bank branches

Picture a bank that started with one branch in one city. Every customer, wherever they live, has to travel to that branch. If the branch floods, nobody can bank. The obvious step is to open branches in other cities.

The moment there are two branches, new questions appear. Which branch should a customer go to? Usually the nearest, unless it is closed, in which case the next nearest (traffic routing). Some customers' records may, by law, never leave their country, so the London branch cannot keep a copy of a German customer's file (residency). If a customer withdraws money in London while their spouse withdraws from the same account in Paris, the two branches must not both approve the last £500 (cross-region data and conflicts). If the London branch must close for a week, the other branches need enough tellers and enough copies of the files to absorb London's customers (evacuation). And if a mistake in a new procedure is rolled out to every branch on the same morning, every branch makes the same mistake at once, so the bank rolls procedures out to a few branches first and keeps each branch's operations independent (cells).

The analogy holds well for routing, residency and evacuation. It understates one thing: a bank branch can phone another and wait a minute for an answer, while a request that must ask another region before replying pays tens to hundreds of milliseconds per question, and with thousands of requests per second the waiting adds up to real capacity and real user-visible latency.

## Why go multi-region, and why not

Before any design work, name the driver. Each of the three reasons leads to a different architecture, and confusing them produces expensive systems that do not meet the real goal.

| Driver | What it requires | What it does not require |
|---|---|---|
| **Latency** for distant users | Serving reads (and ideally writes) close to the user | Surviving a region loss; full data in every region |
| **Regional failure** survival | A second region that can take the whole load within the RTO, data replicated within the RPO | Low latency for every user |
| **Residency** | Certain data stored and processed only in specific regions | Any replication of that data at all, in fact the opposite |

A few consequences follow. If latency is the only driver, a content delivery network and read replicas in other regions may be enough; writes can stay in one region. If regional failure is the driver, a warm standby region that receives asynchronous replication may meet a 30-minute RTO at a fraction of the cost of active-active. If residency is the driver, data is deliberately *not* replicated across borders, which reduces protection against regional failure unless the jurisdiction itself has more than one region.

The common deployment shapes, from cheapest to most complex (taught in more depth in [[d7-active-active-passive]] and [[d7-disaster-recovery]]):

- **Backup and restore**: backups copied to another region; recovery means rebuilding there. RTO in hours.
- **Pilot light**: data replicated continuously to a second region, minimal compute running; on failure, scale compute up. RTO tens of minutes.
- **Warm standby**: a scaled-down but fully working copy runs in the second region; on failure, scale it up and shift traffic. RTO minutes.
- **Active-passive (hot standby)**: the second region runs at full capacity and receives no user traffic until failover.
- **Active-active**: every region serves live traffic. Lowest latency and fastest failover, highest complexity, because writes can happen in more than one place.

> [!IMPORTANT] Multi-region does not start at "active-active"
> Most systems that need regional survival are well served by one write region plus a standby with replicated data. Active-active writes are needed when users in several continents must write with low latency, or when the RTO is close to zero. Say which requirement forces it before proposing it.

## Global Traffic Routing & Locality {#d7-global-traffic}

**Global traffic routing** is the set of mechanisms that decide which region a user's request goes to. **Locality** is the design principle that, once a request arrives in a region, everything needed to serve it is found inside that region, so the request does not bounce between continents. Routing gets the user to the right place; locality makes sure being in that place is enough.

### The physics you cannot optimise away

Light in optical fibre travels at about two thirds of its speed in a vacuum: roughly 200,000 km per second, or **200 km per millisecond**. A round trip covers the distance twice, so the absolute minimum round-trip time (RTT) is about 1 ms per 100 km of straight-line distance. Real fibre routes are longer than the great circle, and routers add delay, so measured RTTs are typically 1.3 to 2 times the minimum.

```js title="latency-routing.js"
// Light in optical fibre covers about 200 km per millisecond (two thirds of c).
const FIBRE_KM_PER_MS = 200;

function minRttMs(distanceKm) {
  // Round trip = there and back; real paths are longer than the great circle.
  return (2 * distanceKm) / FIBRE_KM_PER_MS;
}

const routes = [
  ['New York -> Virginia', 350],
  ['New York -> Frankfurt', 6200],
  ['Mumbai -> Singapore', 3900],
  ['Sydney -> Oregon', 12300],
];
for (const [name, km] of routes) {
  console.log(`${name.padEnd(24)} ${km} km  min RTT ~${minRttMs(km).toFixed(0)} ms`);
}

// A latency-based router: pick the healthy region with the lowest measured RTT.
const regions = {
  'us-east': { healthy: true },
  'eu-west': { healthy: true },
  'ap-south': { healthy: true },
};
const measuredRtt = { // from one client in Paris, in milliseconds
  'us-east': 85, 'eu-west': 12, 'ap-south': 120,
};

function route(rtts) {
  const candidates = Object.entries(rtts)
    .filter(([region]) => regions[region].healthy)
    .sort((a, b) => a[1] - b[1]);
  return candidates.length ? candidates[0][0] : null;
}

console.log('Paris client ->', route(measuredRtt));
regions['eu-west'].healthy = false; // health checks fail in eu-west
console.log('Paris client after eu-west fails ->', route(measuredRtt));
```

```output
New York -> Virginia     350 km  min RTT ~4 ms
New York -> Frankfurt    6200 km  min RTT ~62 ms
Mumbai -> Singapore      3900 km  min RTT ~39 ms
Sydney -> Oregon         12300 km  min RTT ~123 ms
Paris client -> eu-west
Paris client after eu-west fails -> us-east
```

The first half shows the floor: a transatlantic round trip cannot be faster than about 60 ms, and a Sydney user talking to the US west coast pays at least 120 ms per round trip. Measured numbers are higher (New York to Frankfurt is typically 80–90 ms). The second half is the core of a latency-based router: among healthy regions, pick the one with the lowest RTT *measured from that client's network*. When `eu-west` fails its health checks, the Paris client moves to `us-east`, and its latency goes from 12 ms to 85 ms. That is the cost of failover users will feel, and it is why the design should say which region is each region's fallback.

Two numbers to carry into every multi-region discussion: within a region, between zones, a round trip is about 1–2 ms; between continents it is 60–250 ms. Any design where one user request makes several sequential calls across regions is a slow design.

### Mechanism 1: DNS-based routing

The client looks up `api.example.com`; an authoritative DNS service that knows about regions returns a different IP address depending on who is asking. Managed DNS services offer several **routing policies**: by the resolver's geographic location (**geolocation** or GeoDNS), by measured latency from the resolver's network to each region (**latency-based**), by a configured percentage split (**weighted**, useful for gradual migrations), and **failover** (return the primary region's address while its health check passes, otherwise the secondary's). See [[d4-geo-dns-routing]] for the basics.

DNS routing is cheap and works with any protocol, but it has three weaknesses that matter for failover:

1. **It routes by resolver, not by user.** The DNS server sees the IP address of the recursive resolver, which may be a public resolver far from the user. The EDNS Client Subnet extension lets resolvers pass part of the client's address, but not all resolvers send it.
2. **Answers are cached.** A record with a 60-second TTL may still be used for minutes, because some resolvers and client libraries hold answers longer than the TTL, and long-lived connections do not re-resolve at all. DNS failover therefore takes from about a minute to tens of minutes to move most traffic, with a tail that moves later.
3. **Health is coarse.** The DNS service's health check sees "region responds" or "region does not respond", not "region is responding slowly to 10% of users".

### Mechanism 2: anycast

With **anycast**, the same IP address is announced to the internet from many locations using BGP, the internet's routing protocol. Each user's packets follow the network's routing to whichever announcing location is "closest" in routing terms. Content delivery networks, public DNS resolvers and global load-balancer products (for example Google Cloud's global external Application Load Balancer and AWS Global Accelerator) use anycast front doors. See [[c4-anycast-geo-routing]].

The advantages over DNS: there is nothing for clients to cache, because the address never changes, and withdrawing a location's route moves its traffic within seconds to minutes as BGP converges. The caveat is that "closest" in BGP is about network paths and policy, not measured latency, so a user can occasionally land on a farther location. Anycast also works best when the anycast location is an *edge proxy* that terminates the connection close to the user and then forwards the request to a region.

### Mechanism 3: global load balancers and edge proxies

The pattern most large services use combines both: an anycast address leads users to the nearest **edge point of presence (PoP)**, a small site with proxies. The edge terminates TCP and TLS close to the user (so the handshakes, which cost several round trips, happen over a short distance), and then forwards the request over the provider's private backbone to a chosen region, using a long-lived, already-warm connection. The edge proxy makes the region choice per request, using live health and load data, which makes failover fast and fine-grained: it can move 5% of traffic, or only one API path, or only users whose home region is down.

This is the same idea as the CDN in [[d5-cdn]] and the edge in [[d5-edge-origin]]; the difference is that the edge forwards dynamic API traffic, not only cached files.

```mermaid title="Request path with an anycast edge in front of three regions"
flowchart LR
  U["User in Paris"] --> E["Nearest edge PoP (anycast IP, TLS ends here)"]
  E -->|"healthy, lowest latency"| EU["eu-west region"]
  E -.->|"fallback if eu-west unhealthy"| US["us-east region"]
  E -.-> AP["ap-south region"]
  EU --> D1["Regional services and data"]
```

What to notice: the user's connection always ends at the nearby edge, whatever region serves the request, so a failover changes only the solid arrow inside the provider's network and the user never has to re-resolve a name or open a new connection to a far address.

### Choosing among them

| | DNS routing | Anycast to regions | Anycast edge + global LB |
|---|---|---|---|
| Failover speed | Minutes, with a long tail | Seconds to minutes (BGP) | Seconds, per request |
| Granularity | Per resolver | Per network path | Per request, path, user |
| Works for any protocol | Yes | Mostly (TCP needs stable routes) | HTTP and supported protocols |
| Cost and complexity | Lowest | Needs your own IP space or a provider | Provider product or a large edge fleet |
| Typical use | Simple active-passive, internal names | CDNs, DNS, DDoS absorption | Large consumer and SaaS APIs |

### Locality: keep each request inside one region

Routing a user to the nearest region is wasted if the request then reads from a database in another region. **Request locality** means every dependency on the request's critical path is available in the region that receives it: the stateless services, the caches, the database (or a replica), the search index, the authentication data.

There is a second kind of locality: **data locality**, sending the request to the region where the user's data lives. In a **home-region** design, each user or tenant has a home region where their data is mastered. The edge must route requests to that home region, not merely the nearest one. A London user travelling in Tokyo is routed by the edge to the London region, paying the longer RTT, because that is where their writes are authoritative. The edge learns the home region from a signed cookie, a claim in the access token, or a lookup in a small global directory that maps user IDs to regions.

Common locality breakers, and the fix for each:

- **A global service in one region.** The login service, feature-flag service or billing API exists only in `us-east`, so every request in Europe calls across the Atlantic. Fix: replicate the read path of these services into every region, or cache their answers with an expiry long enough to ride out an outage.
- **Synchronous calls to another region's database.** Fix: read from a local replica and accept staleness, or route the request to the data's home region at the edge, once, instead of from deep inside the call graph.
- **Chatty cross-region workflows.** A checkout that makes six calls to a service in another region pays six intercontinental round trips. Fix: move the workflow to where the data is, or batch.

A useful discipline is a **latency budget** per request: if the target is a 200 ms p99 and the user is 30 ms from the region, there is 170 ms for everything inside, and a single cross-region call (80 ms or more) would take half of it.

```quiz
Q: A team switches their API's DNS record from eu-west to us-east during an outage, with a 60-second TTL. Ten minutes later, a noticeable share of traffic still reaches eu-west. What is the most likely reason?
- [ ] The TTL was too short, so resolvers ignored it
- [x] Some resolvers and clients cache answers past the TTL, and long-lived connections never re-resolve the name
- [ ] DNS routing always moves traffic in exactly one TTL period
- [ ] Anycast routes are overriding the DNS answer
> DNS failover is only as fast as every cache between the authoritative server and the client. Some resolvers extend TTLs, some runtimes cache names for the process lifetime, and keep-alive and HTTP/2 connections keep using the old address until they close. A short TTL helps but does not bound the tail. Anycast is a different mechanism that this team is not using.
```

## Data Residency & Sovereignty {#d7-data-residency}

**Data residency** is a requirement about *where* data is stored and processed: "personal data of EU customers is stored in EU regions". **Data sovereignty** is the broader idea that data is subject to the laws of the country where it is located, which is why companies and governments care about location in the first place. **Data localisation** is the strictest form: a law that requires some data to remain inside a country, sometimes forbidding even copies abroad.

The legal landscape varies by country and changes over time, and the details are for lawyers, but an engineer needs to recognise the shape of the requirements:

- The EU's **General Data Protection Regulation (GDPR)** does not, in general, require data to stay in the EU. It restricts **transfers** of personal data to countries outside the European Economic Area unless there is a legal basis, such as an adequacy decision for the destination or contractual safeguards. Many companies choose EU residency anyway, because it simplifies compliance and customers ask for it.
- Some countries have localisation laws for specific data. Examples commonly cited are Russia's requirement that personal data of its citizens is first stored in databases located in Russia, China's rules that certain personal information and "important data" collected in China is stored there with assessments required before export, and the Reserve Bank of India's 2018 direction that payment system data is stored only in India.
- Sector rules add more: health, financial and government data often carry contractual or regulatory location requirements, and enterprise customers frequently write residency into their contracts.

> [!WARNING] This is architecture, not legal advice
> Which data counts, whether processing (not only storage) must stay in-region, and whether support staff abroad may view it are legal questions. The design goal is to make residency *possible and verifiable*, so whatever the lawyers decide can be enforced.

### The architecture: regional data planes, a global control plane

The standard design separates two kinds of system:

- A **regional data plane** in each residency zone holds and processes the regulated data: the databases, object storage, search indexes, caches, queues and the services that read them. Data in the EU data plane never replicates outside it.
- A thin **global control plane** holds only what must be global and contains no regulated data: the directory that maps each tenant or user to its home region (keyed by an opaque ID, not an email address), configuration, deployment tooling, and aggregated metrics.

```mermaid title="Residency with region-pinned tenants"
flowchart TB
  subgraph G["Global control plane (no personal data)"]
    DIR["Tenant directory: tenant id -> home region"]
    CFG["Config, deploys, aggregate metrics"]
  end
  EDGE["Edge / global LB"] --> DIR
  EDGE -->|"tenant t-42 is EU"| EU
  EDGE -->|"tenant t-77 is IN"| IN
  subgraph EU["EU data plane"]
    EUA["Services"] --> EUD[("EU databases, backups, keys")]
  end
  subgraph IN["India data plane"]
    INA["Services"] --> IND[("India databases, backups, keys")]
  end
```

What to notice: the only arrows that cross between zones go through the global control plane, and it carries a tenant ID and a region name, never the tenant's data. Every store that holds personal data, including backups and keys, sits inside one zone's box.

Each tenant is **pinned** to a home region at sign-up (by the customer's choice or their billing country) and every request is routed there. This is the home-region model from the routing section, now enforced for compliance rather than performance. The data plane in each zone must be complete: if the EU stack needs a service that exists only in the US, regulated data will cross the border to reach it.

### The hidden exits

Teams that get the main database right often leak regulated data through side doors. A residency review walks through every place data goes:

| Path | How it leaks | Fix |
|---|---|---|
| Logs and traces | Request bodies, emails, IP addresses shipped to a central logging cluster in another region | Regional log pipelines; scrub or tokenise personal fields before anything is shipped globally |
| Backups and disaster recovery copies | Cross-region backup replication enabled by default | Back up to a second region *inside* the same zone, if one exists |
| Analytics and data warehouse | Nightly export of all tables to one global warehouse | Regional warehouses, or export only aggregated or pseudonymised data |
| Search and caches | A global search cluster indexes documents from all regions | Per-region indexes |
| Support and admin tools | A support agent abroad opens a customer record | Access controls by staff location, or tools that run in-region with masked fields |
| Third-party processors | Email, payments, error tracking vendors located elsewhere | Choose vendors with in-region processing, record transfers |
| Encryption keys | Keys held in a global key service | Per-region key management, so data abroad is unreadable even if copied (see [[d7-encryption-key-management]]) |
| Machine-learning training | Models trained centrally on all users' data | Train per region or on data that is anonymised for real |

### Costs and design consequences

Residency fragments the system. Each residency zone is a separate deployment to operate, with its own capacity and on-call footprint. Cross-tenant features become hard: a global search across all customers, or a user collaborating with a user from another zone, needs an explicit design (for example, keeping shared objects in the owner's region and letting the other user access them remotely, with consent recorded). Small zones may not have a second region within the same jurisdiction, so regional failure protection there is weaker, and the business must accept that or pay for an extra arrangement.

A useful rule: **decide the residency boundary early**. Moving a tenant's data from one region to another later is a full data migration, with the downtime and verification problems of [[d5-online-migrations]].

```quiz
Q: A company stores EU customers' records only in its Frankfurt database. Which of these is most likely to still break its EU residency commitment?
- [ ] Routing EU users to the Frankfurt region through an edge PoP in Amsterdam
- [x] Application logs, including request bodies with customer emails, are shipped to a central logging cluster in Virginia
- [ ] Storing the tenant directory entry "tenant t-42 is in eu-central" in a global table
- [ ] Running the same service code version in every region
> Logs are one of the most common hidden exits: they carry personal data out of the region without anyone thinking of them as a database. The edge PoP in Amsterdam is inside the EU and only forwards traffic. A directory entry with an opaque tenant ID and a region name contains no personal data. Code versions are not data.
```

## Cross-Region Replication & Conflict Handling {#d7-cross-region-data}

**Cross-region replication** copies data from one region to others so that other regions can serve reads locally and can take over if the source region fails. **Conflict handling** is what the system does when two regions modify the same data before they have seen each other's change. The second problem exists only if more than one region accepts writes for the same data, which is why the first design decision is *who may write what, where*.

### Three write models

**1. Single write region (primary region).** All writes go to one region; others hold asynchronous read replicas. Reads are local and fast; writes from distant users pay the round trip to the primary region. There are no conflicts. On regional failure, a replica is promoted, and any writes not yet replicated are lost: the RPO equals the replication lag at the moment of failure, typically under a second to a few seconds in healthy systems, but unbounded if the link was degraded. Managed products in this family include Amazon Aurora Global Database (one writer region, storage-level replication to secondary regions) and cross-region read replicas in PostgreSQL and MySQL.

**2. Home region per record (partitioned writes).** Each user, tenant or object has a home region that alone accepts its writes; other regions have read replicas of it. Different users write in different regions, so writes are local for most users, and there are still no conflicts, because each record has exactly one writer. This is the model used with residency above. Its weak spots are records that genuinely belong to several users in different regions (a shared document, a chat channel) and global uniqueness constraints (two users in different regions picking the same username).

**3. Multi-writer (active-active writes).** Any region accepts writes to any record and replicates asynchronously to the others. Writes are always local and the system tolerates any one region failing without promotion. The price is **conflicts**: two regions can change the same record concurrently. Amazon DynamoDB global tables in their default mode, Apache Cassandra with multiple data centres, and Azure Cosmos DB with multi-region writes all work this way, each with a conflict policy.

A fourth option sidesteps conflicts by paying latency: **cross-region consensus**. Every write is committed by a quorum of replicas in different regions using a consensus protocol (see [[d4-consensus]] and [[d4-raft]]), so the system stays strongly consistent and survives the loss of a region with no data loss. Google Spanner and CockroachDB can be deployed this way. The cost is physical: a write cannot commit faster than the round trip to the nearest quorum of regions. With replicas in Virginia, Ohio and Oregon, a write from Virginia needs Ohio's acknowledgement (about 10–15 ms); with replicas spread across three continents, every write pays 70–150 ms or more.

| Model | Write latency for a distant user | Conflicts | Data loss on region failure | Typical use |
|---|---|---|---|---|
| Single write region | High (cross-region) | None | Up to replication lag | Most systems; admin and financial data |
| Home region per record | Low for most users | None for single-owner data | Up to replication lag | SaaS tenants, residency |
| Multi-writer async | Low | Yes, must resolve | Up to replication lag, writes elsewhere continue | Carts, sessions, presence, counters |
| Cross-region consensus | Quorum RTT | None | None (with a surviving quorum) | Ledgers, inventory, global uniqueness |

### Why conflicts happen

With asynchronous replication, region A applies a write locally, replies to the user, and ships the change to B a little later. If B accepts a write to the same record during that window, neither saw the other's change first. These writes are **concurrent**: there is no order between them that both regions observed. Version vectors (see [[d4-logical-clocks]]) can detect this: each region keeps a counter per region, and two versions conflict when neither vector is greater than or equal to the other in every position. Detecting a conflict is the easy part; deciding the outcome is the design.

### Resolution strategy 1: last writer wins

**Last writer wins (LWW)** keeps the version with the later timestamp and discards the other. It is simple, every region converges to the same value, and it is the default in several databases. It is also *lossy*: one of the two concurrent writes silently disappears.

```js title="conflicts.js"
// Both regions start from the same replicated cart.
const base = { items: ['book'], updatedAt: 1000 };

// Concurrently, before replication catches up:
const usEast = { items: [...base.items, 'pen'], updatedAt: 1005 };   // user's phone
const euWest = { items: [...base.items, 'lamp'], updatedAt: 1007 };  // user's laptop

// Strategy 1: last writer wins, by timestamp.
function lww(a, b) {
  return a.updatedAt >= b.updatedAt ? a : b;
}
console.log('LWW result:  ', lww(usEast, euWest).items);

// Strategy 2: merge as a set of added items (an add-only set, the simplest CRDT).
function mergeAdds(a, b) {
  return [...new Set([...a.items, ...b.items])].sort();
}
console.log('Set merge:   ', mergeAdds(usEast, euWest));

// Order does not matter, and merging twice changes nothing.
console.log('Commutative: ', mergeAdds(euWest, usEast));
const once = { items: mergeAdds(usEast, euWest) };
console.log('Idempotent:  ', mergeAdds(once, once));

// The add-only set cannot express removal. Removing 'book' in one region
// is undone by the merge, because the other region still has it.
const usAfterRemove = { items: ['pen'] };
console.log('Remove lost: ', mergeAdds(usAfterRemove, euWest));
```

```output
LWW result:   [ 'book', 'lamp' ]
Set merge:    [ 'book', 'lamp', 'pen' ]
Commutative:  [ 'book', 'lamp', 'pen' ]
Idempotent:   [ 'book', 'lamp', 'pen' ]
Remove lost:  [ 'book', 'lamp', 'pen' ]
```

Walk through it. The cart starts as `['book']` in both regions. The phone adds a pen in `us-east` at time 1005; the laptop adds a lamp in `eu-west` at 1007. With LWW, the `eu-west` version is newer, so the pen vanishes from the cart. The user did nothing wrong and will not understand why their pen is gone.

LWW is worse than it looks because "later" is measured by clocks on different machines. Clocks drift (see [[d4-distributed-time]]); if `us-east`'s clock runs 5 ms fast, a write made *after* the other in real time can lose. LWW is acceptable when overwriting really is the intended meaning (a user's latest profile photo, the last known position of a delivery driver) and losing a concurrent write is harmless. It is not acceptable for anything that accumulates: carts, counters, balances, lists, permissions.

### Resolution strategy 2: merge with CRDTs

A **conflict-free replicated data type (CRDT)** is a data structure whose merge operation is **commutative** (merging A into B gives the same result as B into A), **associative** (grouping does not matter) and **idempotent** (merging the same state twice changes nothing). Those three properties guarantee that every region converges to the same state no matter the order or number of times it receives updates, without coordination. The `mergeAdds` function above is the simplest CRDT, a grow-only set: union is commutative, associative and idempotent, and the output shows both orders giving the same result and a repeated merge changing nothing.

The last line of output exposes its limit: a grow-only set cannot remove. `us-east` removed the book, but the merge brought it back from `eu-west`. Real CRDTs solve this by keeping a little metadata. An **observed-remove set (OR-set)** tags every add with a unique ID; a remove deletes only the tags the removing region has seen.

```js title="orset.js"
// Observed-remove set: every add gets a unique tag; a remove deletes only
// the tags that the removing replica has seen.
class ORSet {
  constructor(region) {
    this.region = region;
    this.counter = 0;
    this.adds = new Map();      // element -> Set of tags
    this.removed = new Set();   // tags known to be removed
  }
  add(el) {
    const tag = `${this.region}:${++this.counter}`;
    if (!this.adds.has(el)) this.adds.set(el, new Set());
    this.adds.get(el).add(tag);
  }
  remove(el) {
    for (const tag of this.adds.get(el) ?? []) this.removed.add(tag);
  }
  merge(other) {
    for (const [el, tags] of other.adds) {
      if (!this.adds.has(el)) this.adds.set(el, new Set());
      for (const t of tags) this.adds.get(el).add(t);
    }
    for (const t of other.removed) this.removed.add(t);
  }
  values() {
    return [...this.adds]
      .filter(([, tags]) => [...tags].some((t) => !this.removed.has(t)))
      .map(([el]) => el)
      .sort();
  }
}

const us = new ORSet('us');
us.add('book');
const eu = new ORSet('eu');
eu.merge(us);              // replication: both regions now have 'book'

us.remove('book');         // phone removes the book in us-east
us.add('pen');
eu.add('lamp');            // laptop adds a lamp in eu-west, concurrently

us.merge(eu);
eu.merge(us);
console.log('us-east:', us.values());
console.log('eu-west:', eu.values());

// Concurrent add and remove of the same element: the add wins.
eu.add('book');            // eu re-adds with a new tag the us side never saw
us.remove('book');         // us removes only the tags it has seen so far
us.merge(eu);
console.log('after concurrent re-add:', us.values());
```

```output
us-east: [ 'lamp', 'pen' ]
eu-west: [ 'lamp', 'pen' ]
after concurrent re-add: [ 'book', 'lamp', 'pen' ]
```

Now the removal survives the merge: the book's only tag, `us:1`, is in the removed set, and both regions converge to `['lamp', 'pen']` with no item lost. The last step shows the OR-set's policy for a genuinely concurrent add and remove: `eu-west` re-adds the book with a new tag `eu:2` that `us-east` had not seen, so `us-east`'s remove cannot cover it and the add wins. That is a deliberate choice ("add wins"), and a reasonable one for a cart.

CRDTs exist for counters (each region increments its own slot; the value is the sum), registers, maps, sequences for collaborative text, and more. Their costs: metadata grows (tombstones for removed tags need garbage collection once every region has seen them), the semantics are fixed by the data type and may not match a business rule, and they cannot enforce invariants such as "the balance never goes below zero", because enforcing a limit needs coordination.

### Resolution strategy 3: application-level merge

Some databases keep both conflicting versions (**siblings**) and hand them to the application on the next read, which merges with business logic and writes back the result. This gives full control and full responsibility: every reader must handle siblings correctly. A related approach records conflicts in a queue for a background job or a human to resolve, which works for rare, high-value conflicts such as two administrators editing the same contract.

### Resolution strategy 4: avoid conflicts by design

The most reliable strategy is to make conflicts impossible for the data that cannot tolerate them:

- Give each record a **single owner region** (home region) and route its writes there.
- Model data as **append-only events** with unique IDs (each region writes its own events; a cart is the fold of all events), which turns updates into inserts that never conflict.
- For **invariants** like "seat 14C is sold once" or "username is unique", use a single authority for that key: a strongly consistent global table, or a reservation in the key's home region, paying the cross-region latency only for that operation.

### Reads after failover and replication lag

Even without conflicts, asynchronous replication changes what users see. After a user writes in their home region and is then routed to another region (failover, or a misrouted request), they may not see their own write. The session guarantees of [[d4-session-guarantees]] and the read-after-write techniques of [[d5-read-after-write]] apply across regions too: carry a version or timestamp of the user's last write in their session, and have a lagging region either wait for replication to catch up to it or forward the read to the home region.

Monitor **replication lag per region pair** as a first-class metric. During a failover, the lag at the moment of failure is the amount of recent data at risk; it is the real RPO, whatever the design document says.

```quiz
Q: A multi-region active-active key-value store uses last-writer-wins. Which data is the safest fit for it?
- [ ] A shopping cart that users edit from several devices
- [ ] A per-user count of unread notifications that several services increment
- [x] A user's current display-name setting, where the newest value should replace older ones
- [ ] The remaining stock of a limited product
> LWW keeps one of two concurrent writes and drops the other. That matches "the latest setting replaces the old one", and losing a near-simultaneous rename is harmless. A cart loses items, a counter loses increments, and stock needs a coordinated check to avoid overselling, which no asynchronous merge can give.
```

## Region Evacuation & Failover Drills {#d7-region-evacuation}

**Region evacuation** is moving all traffic, and the responsibility for all writes, out of one region into the others, either because the region is failing or as a planned operation (maintenance, a risky migration, a drill). A **failover drill** is a deliberate, scheduled evacuation done to prove that it works and to measure how long it takes. The two belong together: an evacuation procedure that has never been run is a hypothesis, and in an incident it tends to fail in the places nobody tested.

### Capacity: the survivors must absorb the load

The most common reason evacuations fail is arithmetic. If three regions each run at 70% utilisation and one disappears, the other two receive 50% more traffic and run at 105%: they fall over, and a regional outage becomes a global one.

To survive losing any one of *N* equally loaded regions, each region must be able to serve the peak load divided by *N − 1*, not by *N*.

```js title="evacuation-capacity.js"
// Peak global load and how much each region must be able to serve
// so that any one region can be evacuated without overloading the rest.
const peakRps = 120_000;
const targetUtilisation = 0.7; // keep 30% headroom even after a failover

console.log('regions | normal load/region | load after losing 1 | provision/region | total vs 1 region');
for (const n of [2, 3, 4, 6]) {
  const normal = peakRps / n;
  const afterLoss = peakRps / (n - 1);
  const provision = afterLoss / targetUtilisation;
  const overhead = (provision * n) / (peakRps / targetUtilisation);
  console.log(
    `${String(n).padStart(7)} | ${normal.toFixed(0).padStart(18)} | ${afterLoss.toFixed(0).padStart(19)} |` +
    ` ${provision.toFixed(0).padStart(16)} | ${overhead.toFixed(2)}x`,
  );
}
```

```output
regions | normal load/region | load after losing 1 | provision/region | total vs 1 region
      2 |              60000 |              120000 |           171429 | 2.00x
      3 |              40000 |               60000 |            85714 | 1.50x
      4 |              30000 |               40000 |            57143 | 1.33x
      6 |              20000 |               24000 |            34286 | 1.20x
```

The last column is the total fleet cost relative to a single region sized for the same peak, and it equals *N / (N − 1)*. Two regions in active-active must each be sized for the whole peak, doubling cost. Three regions need 1.5 times, and six need 1.2 times. This is one reason large systems run in more than two regions: the more regions share the load, the cheaper the spare capacity becomes. It also shows why two-region active-active is often not cheaper than active-passive: both pay for two full copies.

Two refinements. First, capacity is not only servers: database write throughput, connection limits, cache memory (a cold cache in the receiving region sends a burst of misses to its database, see [[d5-cold-warm-cache]]), and per-region cloud quotas all have to absorb the extra load. Second, relying on autoscaling during the evacuation is risky, because the failing region may be the one that hosts part of the cloud's control plane, and every other customer is scaling up in the same surviving regions at the same time. A system that keeps working without having to make any changes when a dependency fails is called **statically stable**; for evacuation, that means the spare capacity is already running.

### The steps of an evacuation

```mermaid title="An unplanned region evacuation"
sequenceDiagram
  participant M as Monitoring
  participant O as On-call / automation
  participant E as Edge / global LB
  participant D as Databases
  participant R as Surviving regions
  M->>O: Region eu-west SLO burning fast
  O->>O: Decide: evacuate (runbook criteria met)
  O->>E: Drain eu-west in steps (25%, 50%, 100%)
  E->>R: Traffic arrives, watch saturation
  O->>D: Promote replicas for eu-west-homed data
  D-->>O: Promoted, record replication lag at cut-over
  O->>R: Verify writes, queues, schedulers in new owners
  O->>O: Announce, keep eu-west fenced until repaired
```

1. **Detect and decide.** Clear criteria in the runbook ("error rate above X for Y minutes in one region while others are healthy") avoid an hour of debate. Fully automatic evacuation is attractive but dangerous: a monitoring fault or a problem that is actually global can trigger evacuations that move load into regions with the same problem. Many teams automate the mechanics and keep a human decision, or automate only for well-understood signals.
2. **Drain traffic gradually.** Shift traffic at the edge or DNS in steps, watching the receiving regions' saturation (see [[d7-golden-signals]]). Gradual draining also warms caches.
3. **Move write ownership.** For single-writer and home-region data, promote the replicas in a surviving region. Use fencing so the old primary cannot accept writes if it comes back confused (see [[d4-split-brain-fencing]]). Record the replication lag at the cut-over; that is the data at risk.
4. **Move the background work.** Queues, scheduled jobs, stream consumers and leader-elected singletons that ran in the evacuated region must run somewhere else. These are the pieces most often forgotten, because they do not appear in request dashboards.
5. **Verify.** Synthetic transactions in every region, checks that writes succeed for users homed in the evacuated region, and that no global dependency still points at it.
6. **Fail back deliberately.** Returning traffic is a second migration: re-sync data written during the evacuation, reconcile any writes stranded in the failed region (they may have to be replayed or reviewed by hand), and drain back in steps.

### Hidden dependencies on the failed region

A system can appear multi-region and still have a single-region heart. Typical examples: a global identity service, secrets store or container registry hosted in one region; a DNS or certificate automation running there; deployment pipelines that cannot run when that region is down (so you cannot ship a fix); a third-party provider that is itself single-region. A dependency review asks, for each region: "if this region disappeared right now, what in the *other* regions breaks?" The best answer comes from actually turning a region off.

### Drills

Drills turn the procedure into a practised skill and produce real numbers for RTO and RPO. A maturity path many teams follow:

1. **Tabletop exercise**: walk through the runbook on paper and find missing steps.
2. **Drain a region's traffic during low load**, keep data ownership in place. Proves routing and capacity.
3. **Full planned evacuation** including data promotion, at normal load. Proves the database and background work.
4. **Unannounced or chaos-style evacuation**, run regularly. Netflix publicly described evacuating whole AWS regions on purpose (a practice it called Chaos Kong) to keep this ability real.

Each drill measures time to detect, time to decide, time to drain, time to promote, data lost (lag at cut-over), errors seen by users, and what broke. The output is fixed runbook steps and automation, and the drill is repeated until the numbers meet the objectives. The link to error budgets is direct: a drill spends a little reliability in a controlled way to avoid spending a lot in an uncontrolled one (see [[d7-error-budgets]]).

```quiz
Q: A service runs active-active in 3 regions, each normally at 60% CPU at peak. Roughly what CPU will the 2 surviving regions run at if one region is evacuated at peak?
- [ ] 60%, because the load balancer spreads it evenly
- [ ] 80%
- [x] 90%
- [ ] 120%
> Total load is 3 × 60% = 180% of one region's capacity. Spread over 2 regions, that is 90% each, which leaves little headroom and may push latency up sharply (see queueing in [[d4-queueing-saturation]]). Each region would have to run at about 47% normally to land at 70% after losing one.
```

## Cell-Based Architecture {#d7-cell-architecture}

**Cell-based architecture** splits a system into many independent, identical copies called **cells**, each serving a fixed subset of users or tenants with its own complete stack: application servers, databases, caches and queues. A thin **cell router** in front decides which cell owns each request. If a cell fails, because of a bad deployment, a poison request, a corrupt database or an overloaded customer, only the users in that cell are affected. The fraction of users hurt by a failure is called the **blast radius**, and cells exist to make it small and predictable.

### Why regions alone are not enough

A multi-region system protects against a region failing. But many large outages are not regional: a configuration change rolled out to every region at once, a software bug triggered by an unusual request that every region receives, a database schema migration that locks a table, a noisy customer whose traffic saturates a shared database. Those failures hit every region together, because every region runs the same code and the same configuration on the same shared components.

Cells attack this. Each cell is a smaller, complete instance of the system. Changes are rolled out **one cell at a time** (or in waves: one cell, then 10%, then the rest), so a bad change hurts one cell's users and is caught before it spreads. A customer that triggers a crash affects its own cell. A database meltdown is limited to one cell's database. And cells give a natural unit of scale: when traffic grows, add cells instead of making one giant cluster bigger, which also means the largest system you have to operate and test is one cell.

### The cell router

The router maps a **partition key**, usually a tenant ID or user ID, to a cell. It must be the most reliable component in the system, because it is shared by all cells, so it is kept deliberately **thin**: it reads the key, looks up the cell, forwards the request, and does nothing else. No business logic, no heavy dependencies.

```js title="cell-router.js"
// A thin cell router: a placement table decides which cell owns each tenant.
const cells = ['cell-1', 'cell-2', 'cell-3', 'cell-4'];
const placement = new Map(); // tenant -> cell, stored durably in real systems

function hash(s) {
  let h = 2166136261;                    // FNV-1a, 32-bit
  for (const ch of s) {
    h ^= ch.charCodeAt(0);
    h = Math.imul(h, 16777619) >>> 0;
  }
  return h;
}

function cellFor(tenant) {
  if (!placement.has(tenant)) {
    placement.set(tenant, cells[hash(tenant) % cells.length]); // first placement
  }
  return placement.get(tenant);
}

const tenants = ['alpha', 'bravo', 'charlie', 'delta', 'echo', 'foxtrot', 'golf', 'hotel', 'india', 'juliet'];
for (const t of tenants) console.log(t.padEnd(9), '->', cellFor(t));

// A bad deploy breaks cell-2. Only its tenants are affected.
const broken = 'cell-2';
const hit = tenants.filter((t) => cellFor(t) === broken);
console.log(`\n${broken} fails: ${hit.length}/${tenants.length} tenants affected ->`, hit);

// Moving a big tenant is a table update plus a data migration, not a rehash.
placement.set('echo', 'cell-4');
console.log('echo now ->', cellFor('echo'));
```

```output
alpha     -> cell-4
bravo     -> cell-4
charlie   -> cell-2
delta     -> cell-2
echo      -> cell-1
foxtrot   -> cell-4
golf      -> cell-2
hotel     -> cell-2
india     -> cell-1
juliet    -> cell-3

cell-2 fails: 4/10 tenants affected -> [ 'charlie', 'delta', 'golf', 'hotel' ]
echo now -> cell-4
```

Three design points are visible in this small program. First, placement is a **table**, not a pure hash: the hash only chooses an initial cell, and the table then remembers it. That matters because moving a tenant between cells (to rebalance, or to give a very large customer a cell of its own) must be a deliberate migration of that tenant's data followed by one table update; a pure `hash % cells` would move most tenants whenever a cell is added. Second, with only ten tenants, placement is uneven (`cell-2` received four, `cell-3` one), so the blast radius of `cell-2` is 40%, not the 25% you might expect. Real systems place by measured load and capacity, not by hash alone. Third, the failure of `cell-2` hurts exactly its tenants and nobody else: that is the property the whole architecture is built for.

In production the placement table is small (one row per tenant), replicated to every router instance and cached in memory, so the router keeps working with the last known table even if the table's database is unavailable. That is static stability again.

### Sizing cells

Cell size is a trade-off. **Small cells** give a small blast radius and are easy to test at full scale, but cost more in fixed overhead (each cell has its own databases and minimum fleet) and make large tenants hard to fit. **Large cells** amortise overhead but hurt more users when they fail. Teams usually pick a maximum cell size that has been load-tested, and create new cells when existing ones approach it. A customer bigger than one cell either gets a dedicated cell or is the sign that the partition key needs to be finer (per workspace rather than per company, for example).

### Shuffle sharding

A refinement for shared resources is **shuffle sharding**: instead of assigning each customer to one cell of workers, assign each customer to a random *combination* of a few workers out of many. With 8 workers and 2 per customer, there are 28 possible pairs; a customer whose requests crash workers takes down its own two workers, and most other customers share at most one of those workers with it, so they keep being served by their other worker. The blast radius drops from "everyone in the cell" to "the few customers that share the exact same combination". It suits stateless request handling, where a customer can be served by any of its workers.

### Cells, shards, zones and regions

These terms overlap, so it helps to be precise:

| Unit | What it splits | What it isolates |
|---|---|---|
| **Shard** | One data store, by key ([[d5-sharding]]) | Data volume and write load; the application tier is still shared |
| **Availability zone** | Physical infrastructure in a region | Power, building and network failures |
| **Region** | Geography | Regional disasters, latency, residency |
| **Cell** | The whole stack, by customer | Software, configuration, data and noisy-neighbour failures |

They compose. A typical large SaaS runs several regions; each region contains many cells; each cell spans the region's availability zones; and each cell's database may itself be sharded. A tenant's home region and cell are both recorded in the global directory, so the edge routes to the region and the regional router to the cell.

### What gets harder

Anything that spans cells: a search across all tenants, a global report, a user who belongs to two tenants in different cells, or a migration that must run in every cell. Teams handle these with asynchronous aggregation (each cell publishes events to a global analytics pipeline), with a small number of explicitly global services that are themselves built with extra care, and with tooling that operates cells as a fleet (deploy, migrate, observe). Without that tooling, a hundred cells means a hundred times the operational toil.

```quiz
Q: Why is a cell router usually backed by a placement table instead of computing `hash(tenant) % numberOfCells` on every request?
- [ ] Hashing is too slow for a high-traffic router
- [x] Adding a cell would change the modulo result for most tenants, silently moving them away from the cell that holds their data
- [ ] Tables are required for TLS termination
- [ ] Hashing cannot handle string tenant IDs
> A cell owns the tenant's data, so a tenant can only change cells through a data migration. With `hash % n`, changing `n` reassigns most keys at once. A table makes each tenant's cell an explicit, durable decision that changes only when an operator migrates that tenant. Hashing is fast and handles strings fine.
```

## Worked example: taking a team-chat SaaS global

Walking through one design pulls the pieces together. The product is a team-chat service for businesses, currently in `us-east` only.

**Requirements.** Customers in Europe complain of slow message sends (about 250 ms). Several large EU customers require EU data residency in their contracts. The business wants to survive a regional outage with an RTO of 30 minutes and an RPO of under 1 minute. Users in one workspace are usually in the same geography, but some workspaces include people on several continents. Peak load is 50,000 message sends per second and 400,000 reads per second globally, about 70% from North America and 30% from Europe.

**Partition key and home region.** A workspace is the natural unit: messages, channels and files belong to it, and residency contracts are per customer. Each workspace gets a home region at creation (EU or US). All writes for a workspace go to its home region; there are no write conflicts for messages. The global directory maps workspace ID to home region and cell.

**Routing.** An anycast edge terminates TLS near users and routes by the workspace in the request (from the access token) to the home region. A European user in a US-homed workspace pays the transatlantic round trip for writes, which is acceptable because it is a minority case. Real-time delivery (see [[d6-websockets]]) connects to the home region too, since that is where messages are ordered.

**Residency.** EU-homed workspaces have their data, backups, search index, logs and encryption keys in two EU regions; the US workspaces in two US regions. The global control plane holds workspace IDs, region and cell assignments, and billing aggregates without message content.

**Replication and failover.** Within each geography, the home region replicates asynchronously to a standby region in the same geography (EU to EU, US to US), keeping the RPO at the replication lag (seconds, monitored with an alert at 30 seconds). Evacuation promotes the standby. Capacity: each geography has two regions; to evacuate one, the other must carry the full peak of that geography. The US needs 70% of 50,000 = 35,000 sends per second in each US region; the EU needs 15,000 in each EU region. That is a full second copy in each geography; the business accepts the cost for the RPO and residency guarantees.

**Cells.** Each region runs workspaces in cells of at most about 5,000 sends per second each, so the US home region has at least 7 cells at peak, and the EU home region at least 3. Deployments go one cell at a time per region, with automated rollback on error-rate increase. A single giant customer that exceeds one cell gets a dedicated cell.

**Global uniqueness.** Workspace URLs (`acme.chat.example`) must be unique worldwide, so they are reserved in a small strongly consistent global table. The write is rare, so its cross-region latency does not matter, and it holds no message content.

**Drills.** Quarterly, each geography drains its primary region and promotes the standby during low traffic, measuring RTO and data loss; after two clean runs, drills move to normal traffic hours.

## In real systems

- **Most large consumer services** front everything with anycast edges and global load balancers, so that region choice is made per request with live health data. DNS-only routing is common for internal services and simpler active-passive setups.
- **Databases built for multiple regions** expose the trade-offs as configuration: Cassandra's `LOCAL_QUORUM` versus `EACH_QUORUM` consistency levels choose between region-local latency and cross-region agreement; DynamoDB global tables reconcile concurrent writes with last-writer-wins in their default mode; Aurora Global Database keeps one writer region; Spanner and CockroachDB place consensus replicas across regions and let you pin data to regions for latency or residency.
- **SaaS companies selling to enterprises** commonly offer EU (and other) data residency by deploying a complete regional stack and pinning each customer, exactly the home-region model above.
- **Cloud providers themselves** use cells and staged rollouts heavily; AWS has written publicly about cell-based architecture and shuffle sharding as standard practice for its services, and several SaaS companies have described moving to cellular designs to cut blast radius after large outages.
- **Evacuation drills** are routine at companies that depend on multi-region for availability; the discipline of turning a region off on purpose is what keeps the capacity, runbooks and hidden-dependency list honest.

## Trade-offs and alternatives

| Decision | Choose this when | Pay this |
|---|---|---|
| Stay single-region, multi-zone | The RTO allows hours for a rare regional event; users are mostly near one region | Regional outages are outages; distant users are slower |
| CDN and edge only | Latency of static and cacheable content is the main pain | Dynamic writes still cross the ocean |
| Read replicas in other regions | Reads dominate and some staleness is fine | Writes remain far for distant users; promotion on failure |
| Warm standby / active-passive | Need regional survival with a minutes-scale RTO, simpler data model | Paying for idle or under-used capacity; failover must be drilled |
| Home-region active-active | Users and data cluster by tenant or geography; residency needed | Directory and routing complexity; cross-region collaboration paths |
| Multi-writer with CRDT or LWW | Data that merges naturally; writes must be local everywhere | Conflict semantics; lost updates with LWW; no invariants |
| Cross-region consensus | No data loss allowed and global invariants | Write latency of a quorum round trip; higher cost |
| Cells | Blast radius of software and tenant failures must shrink | Fleet tooling, cross-cell features, router as a critical component |

The usual progression for a growing system: multi-zone first; then a CDN; then read replicas or a standby region for disaster recovery; then home-region active-active when latency or residency demands it; and cells when the system and its customer base are large enough that a single bad change affecting everyone is the dominant risk.

## Common mistakes

- **Going active-active without a reason.** The team builds multi-writer replication "for availability" when a standby region would meet the RTO. Fix: tie each multi-region feature to a requirement (latency target, RTO/RPO, residency clause).
- **Forgetting capacity for evacuation.** Regions run at 70% and cannot absorb a neighbour. Fix: provision each region for peak ÷ (N − 1), and test it with drills.
- **Using last-writer-wins for accumulating data.** Carts lose items, counters lose increments. Fix: CRDTs for mergeable data, a single owner region for data with invariants.
- **Trusting wall-clock timestamps across regions.** Clock skew decides which write survives. Fix: if LWW is used, accept that, or use hybrid logical clocks or version vectors to detect concurrency.
- **A single-region dependency in a multi-region system.** Identity, secrets, deploy tooling or a vendor lives in one region. Fix: the dependency review question, and region-off drills that would expose it.
- **Residency that covers only the main database.** Logs, backups, analytics and support tools carry data out. Fix: audit every data path; regional pipelines and keys.
- **Assuming DNS failover is instant.** Caches and long-lived connections keep traffic flowing to the failed region. Fix: anycast or edge-based routing for fast failover; client retries that re-resolve.
- **Cell routers with business logic.** A "thin" router that grows features becomes the new shared failure point. Fix: keep it to lookup and forward, with a locally cached placement table.

## Interview perspective

Multi-region questions come up as follow-ups ("what if a region goes down?", "how do you serve users in Asia?") and as the explicit focus of senior-level designs. The strongest answers start by asking *why*: which of latency, regional survival and residency is the requirement, and what RTO and RPO are acceptable.

> [!INTERVIEW] What a strong answer sounds like
> "I'd start with one write region per tenant, chosen at sign-up, with an asynchronous standby in a second region of the same geography for disaster recovery: RPO is the replication lag, which we alert on above 30 seconds, and RTO is a drilled 15-minute promotion. An anycast edge routes each request to the tenant's home region. I'd keep data with invariants, like payments, single-writer; the only global data is a strongly consistent directory and the uniqueness table for workspace names. Each region needs to carry its geography's peak if its pair fails, so we provision for that and prove it in quarterly drills. Inside regions, cells cap the blast radius of bad deploys."

Questions you should be ready for:

- **"How would you make this system survive a region outage?"** RTO/RPO first, then the deployment shape, data replication and its lag, traffic failover mechanism, capacity for evacuation, background work, drills.
- **"Users in Asia say the app is slow. What do you do?"** Measure where the time goes (handshakes, round trips, server time); edge termination and CDN first; then read replicas or a regional home for Asian tenants; avoid chatty cross-region calls.
- **"Two users edit the same record from different regions at the same time. What happens?"** Name the write model. With single-owner data it cannot happen. With multi-writer, describe detection (version vectors) and resolution (LWW and its loss, CRDT merge, application merge), and which data gets which.
- **"How do you guarantee EU data stays in the EU?"** Regional data planes, home-region pinning, global control plane without personal data, the hidden exits list, per-region keys.
- **"What is a cell and why would you use one?"** Blast radius of non-regional failures, thin router, staged rollout per cell, sizing.

Follow-ups interviewers push on: "What's your RPO, really?" (the replication lag at failure time, not a design wish), "What if the link between regions breaks but both stay up?" (split brain: fencing, a witness or quorum in a third region, or accepting a read-only mode in one side), "How long does DNS failover take?", and "How do you handle a globally unique username?"

## Practice

### Easy: name the driver

For each scenario, say which driver (latency, regional failure, residency) is in play and the cheapest architecture that meets it: (a) a marketing site whose images load slowly in Brazil; (b) a payroll system for German companies whose contracts require data in Germany; (c) a trading API that must keep running if its cloud region fails, with at most 5 seconds of lost data and 5 minutes of downtime; (d) a mobile game where players in Asia have 300 ms lag on every action.

> [!HINT] Hint
> Ask which part of the request is slow or at risk, and whether writes, reads or storage location is the issue.

> [!HINT] Solution
> (a) Latency, for static content: a CDN with a point of presence in South America; no second region needed. (b) Residency: host the whole data plane, backups, logs and keys in a German region (ideally a second German region or zone setup for disaster recovery); no cross-border replication. (c) Regional failure with tight RPO and RTO: a hot standby region with continuous replication whose lag is monitored and kept under 5 seconds (or synchronous replication to a nearby region if 5 seconds cannot be guaranteed), automated promotion, pre-provisioned capacity, and drills. (d) Latency for interactive writes: game servers in an Asian region, with players matched to the nearest region and game state owned by the region hosting the match.

### Medium: size a three-region active-active deployment

A service peaks at 90,000 requests per second, spread 50% `us-east`, 30% `eu-west`, 20% `ap-south` by user location. Each server handles 1,000 requests per second at 70% CPU (the maximum you allow). When a region is evacuated, its traffic is split equally between the other two. Compute the number of servers each region needs so that the loss of any one region keeps every surviving region within the limit.

> [!HINT] Hint
> Each region's requirement is the worst case over the three possible evacuations: its own normal load plus half of the largest other region's load.

> [!HINT] Solution
> Normal loads: us 45,000, eu 27,000, ap 18,000. For each region, the worst case is receiving half the largest *other* region. us: 45,000 + max(27,000, 18,000) ÷ 2 = 45,000 + 13,500 = 58,500 → 59 servers. eu: 27,000 + 45,000 ÷ 2 = 49,500 → 50 servers. ap: 18,000 + 45,000 ÷ 2 = 40,500 → 41 servers. Total 150 servers versus 90 for no spare capacity, an overhead of about 1.67 times, higher than the 1.5 times for equal regions because traffic is skewed toward us-east. Note also that ap-south more than doubles during a us-east evacuation, so its database and caches must be sized for that, not only its servers.

### Hard: design a global shopping cart and checkout

An online store has customers in North America, Europe and Asia and runs in three regions. Requirements: adding to cart and viewing the cart must take under 100 ms for everyone; carts must never lose items when a customer uses two devices; checkout must never sell more units than are in stock; EU customers' order history must stay in the EU; the store must survive a region failure with checkout unavailable for at most 10 minutes. Describe the write model for carts, inventory and orders; conflict handling; routing; residency; and what happens to a checkout in progress when its region fails.

> [!HINT] Hint
> Carts, inventory and orders have different consistency needs. Give each the cheapest model that meets its rule.

> [!HINT] Solution
> **Carts**: multi-writer, replicated to all regions, modelled as an observed-remove set of line items (or append-only add/remove events with unique IDs); every region accepts cart writes locally, so latency is low everywhere and concurrent edits from two devices merge without loss. Quantities per item use a per-region counter CRDT or "add wins" line items.
>
> **Inventory**: needs a coordinated decrement. Options: one owner region per warehouse's stock (checkout reserves stock with a conditional write in that region, paying one cross-region round trip at checkout only), or cross-region consensus storage for stock counts. To reduce latency, allocate stock quotas per region (each region may sell up to its allocation locally and requests more from the owner when low); this bounds overselling to zero while keeping most checkouts local.
>
> **Orders**: home region by customer's residency (EU customers in an EU region with an EU standby), single-writer, asynchronous replication to the standby in the same geography. Payment uses an idempotency key ([[d6-idempotency]]) so a retried checkout cannot charge twice.
>
> **Routing**: anycast edge; cart reads and writes go to the nearest region; checkout goes to the customer's home region; inventory reservations go to the stock owner region.
>
> **Region failure mid-checkout**: the client retries with the same idempotency key after the edge reroutes. If the order region failed, the standby is promoted (within the 10-minute RTO); the order record may or may not have replicated. Because the reservation and payment were made with idempotency keys, the retry either finds the replicated order or redoes the reservation and payment safely, and the payment provider deduplicates by key. Stock reserved in a failed owner region is unavailable until its standby is promoted; quotas already allocated to surviving regions keep sales going.

## Quick revision {#quick-revision}

- Three drivers: **latency** (serve near users), **regional failure** (survive losing a region within RTO/RPO), **residency** (data stays in a jurisdiction). Name the driver before choosing an architecture.
- Fibre: about 200 km per ms; minimum RTT ≈ 1 ms per 100 km. Intercontinental RTT 60–250 ms; in-region zone-to-zone 1–2 ms.
- Routing: **DNS** (geo, latency, weighted, failover; cached, minutes to fail over), **anycast** (one IP, BGP picks the site, seconds to minutes), **anycast edge + global LB** (TLS near user, per-request region choice, fastest failover).
- **Locality**: every dependency on the critical path is in the serving region; **home region** routing sends a user to the region that owns their data.
- Residency: **regional data planes** with all regulated data; a **global control plane** with only opaque IDs and config. Check logs, backups, analytics, search, support tools, vendors, keys.
- Write models: **single write region** (no conflicts, writes far), **home region per record** (no conflicts, local for most), **multi-writer** (conflicts), **cross-region consensus** (strong, quorum-RTT writes).
- **LWW** drops one concurrent write and depends on clocks; fine for "latest value wins", wrong for carts, counters, stock.
- **CRDTs**: merge is commutative, associative, idempotent → convergence without coordination; OR-set handles removal with tags; cannot enforce invariants.
- Evacuation capacity: each of N regions sized for peak ÷ (N − 1); fleet cost N ÷ (N − 1) times. Capacity includes databases, caches, quotas.
- Evacuation steps: decide, drain gradually, promote with fencing, move background work, verify, fail back deliberately. **RPO = replication lag at cut-over.**
- **Static stability**: spare capacity already running; don't depend on control planes during the event.
- **Cells**: complete stack per subset of customers; thin router with cached placement table; deploy cell by cell; blast radius = cell's share of customers. **Shuffle sharding** assigns customers to random worker combinations.

## Key takeaways {#key-takeaways}

- Multi-region solves three different problems, and each needs a different design; the cheapest architecture that meets the actual requirement is usually not active-active.
- The speed of light sets a latency floor that no software removes, so the design goal is to keep each request's critical path inside one region and to route users to the region that owns their data.
- Data residency is enforced by architecture: complete regional data planes, a global control plane free of personal data, and an audit of every side path through which data leaves.
- Conflicts exist only where more than one region writes the same data; avoid them with ownership for data with invariants, and use CRDT-style merges, not last-writer-wins, for data that accumulates.
- A region can be evacuated only if the survivors have the capacity already running and the procedure has been practised; drills are how RTO and RPO become measured facts.
- Cells contain the failures that regions do not, such as bad deploys and noisy customers, by giving each subset of customers an independent stack behind a deliberately simple router.
