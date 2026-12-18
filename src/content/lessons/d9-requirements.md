---
summary: Requirements gathering is the first phase of a design interview, where a one-line prompt becomes a precise, agreed problem. This lesson teaches how to write functional requirements as actors and actions, turn vague quality wishes into measurable non-functional targets, pick the few core use cases worth designing for, pin down scale, geography and tenancy, and set consistency, latency and availability targets per operation — with the arithmetic and simulations that show why each one changes the design.
difficulty: intermediate
minutes: 110
objectives:
  - Write functional requirements as actors, actions and an explicit out-of-scope list, and map each to the API and data it implies
  - Convert vague quality goals into measurable non-functional targets such as p99 latency, availability in nines and durability, and compute the downtime a target allows
  - Prioritise use cases by frequency, criticality and architectural impact to choose the two or three the design must centre on
  - Elicit scale, geography and tenant model, and explain how each changes peak load, latency floors and isolation
  - Choose consistency, latency and availability targets per operation rather than per system, and justify them with the user-visible consequence
---

## Introduction

Every system design prompt is underspecified on purpose. "Design a ride-hailing app" could mean a single city's taxi dispatch or a global platform with hundreds of thousands of drivers sending their location every few seconds. "Design a document store" could be a team wiki or a multi-tenant product serving thousands of companies with strict data-residency rules. The architecture for each pair is completely different. **Requirements gathering** is the phase in which you find out which problem you have actually been given, and write it down so that you and the interviewer agree.

The output is a short, structured list on the whiteboard:

- **functional requirements** — what the system does, as actors and actions;
- an **out-of-scope** list — what it deliberately does not do;
- **non-functional requirements** — how well it must do it, as measurable targets;
- **scale, geography and tenancy** — how much, where, and for whom;
- **consistency, latency and availability targets** for the operations that matter most.

Everything later in the interview is checked against this list. Capacity estimates take their inputs from it, the API is derived from the functional bullets, the architecture is justified by the non-functional targets, and the trade-off discussion at the end comes back to it. A design that is technically impressive but misses a requirement on the list fails; a simple design that meets every item passes.

This lesson builds on the general idea of requirements from [[d4-functional-requirements]], [[d4-non-functional-requirements]] and [[d4-scope-assumptions]], and focuses on doing it well in five to eight minutes of an interview. [[d9-interview-framework]] shows where this phase sits in the hour; [[d9-capacity]] picks up the numbers you gather here.

## Before you start

- **The interview framework** — the phases of a design interview and the time budget for each. See [[d9-interview-framework]] and [[d9-time-budget]]; requirements is the first phase.
- **Latency percentiles** — what p50 and p99 mean. [[d4-latency-percentiles]] explains them; this lesson uses them as targets.
- **Availability** — the idea of "nines" and why serial dependencies reduce availability. [[d4-availability]] and [[d7-availability-calc]] go deeper.
- **Consistency models** — strong, eventual, read-your-writes. [[d4-consistency]] and [[d4-session-guarantees]] define them; here you choose between them per operation.
- **QPS estimation** — DAU to requests per second. [[d8-qps]] has the arithmetic.

## The intuition: a caterer taking a booking

Someone calls a caterer and says, "We'd like catering for a party." A careless caterer quotes a price and starts buying food. A good one asks a short, ordered set of questions.

*What is the event and what must happen?* A seated dinner with three courses, a cake, and a bar. Not a breakfast, not a buffet. *How many guests?* 120, give or take ten. *Where?* A venue two hours away with a small kitchen. *Any hard constraints?* Four guests have nut allergies; the venue must be empty by midnight. *What matters most?* That the main course comes out hot and at the same time for everyone; the cake can be simple.

Each answer maps to a part of this lesson. The event type and courses are **functional requirements**; "no breakfast, no buffet" is the **out-of-scope** list. 120 guests is **scale**; two hours away with a small kitchen is **geography and constraints**. The allergies are a **hard requirement** with zero tolerance for error — like data that must never be lost. "Main course hot and simultaneous" is a **latency and consistency target** on the one operation that matters most, while "cake can be simple" says other operations can be relaxed. A caterer who treated every dish with allergy-level care and banquet-level timing would be too expensive; one who treated the allergies casually would be dangerous. Good requirements tell you where to spend care.

The analogy holds closely, with one difference: a caterer's client usually knows the answers. An interviewer sometimes does not have them in mind and expects *you* to propose reasonable ones. That is why proposing defaults is part of the skill.

## What a good requirements list looks like

Before going into each part, here is a finished example, so you can see the destination. The prompt was "design a ride-hailing service".

```text
FUNCTIONAL
  Rider: request a ride (pickup, drop-off), see driver approaching + ETA, cancel
  Driver: go online/offline, receive and accept a ride offer, send location
  System: match rider to a nearby available driver
  OUT OF SCOPE: payments (external provider), ratings, pooling, scheduled rides, surge pricing
SCALE (proposed, confirmed)
  20M rides/day; 500k drivers online at peak; driver location every 4 s; peak factor 3
GEOGRAPHY / TENANCY
  Many cities, several countries; each city served from its nearest region; one consumer tenant
TARGETS
  Match a rider in < 5 s at p99 (business target), rider sees driver position within ~2 s
  A driver must never be assigned two rides at once (strong consistency on assignment)
  Location reads may be a few seconds stale (eventual)
  Ride request path 99.99% available; trip history 99.9%
  Accepted ride records must not be lost (durable before acknowledging)
```

Every line is short, checkable, and capable of changing the design. The rest of the lesson teaches how to get there.

```mermaid title="How each part of the requirements list feeds the rest of the interview"
flowchart LR
  F["Functional + out of scope"] --> API["API endpoints"]
  F --> DM["Entities and data model"]
  S["Scale, geography, tenancy"] --> EST["Capacity estimates"]
  N["NFR targets: latency, availability, consistency"] --> ARCH["Architecture choices"]
  EST --> ARCH
  DM --> ARCH
  U["Core use cases"] --> DD["Deep dives"]
```

What to notice: no part of the requirements list is decoration. Functional requirements produce the API and entities, scale produces the estimates, the targets justify architectural choices, and the core use cases decide where the deep dives go.

## Functional requirements {#d9-functional}

**Functional requirements** describe *what the system does*: the capabilities a user or another system can observe, written as actors performing actions. "A rider can request a ride from a pickup to a drop-off point." "A driver can accept or decline a ride offer." "A moderator can hide a comment." They say nothing about how — no databases, no protocols, no response times. Those belong to non-functional requirements and to the design itself.

### Actors and verbs

The most reliable way to write functional requirements is to name the **actors** first — the kinds of user or system that interact with the product — and then list what each one does, using concrete verbs.

For a URL shortener:

- **Creator:** shortens a long URL, optionally with a custom alias and an expiry date.
- **Visitor:** opens a short URL and is redirected to the long one.
- **Creator:** views click counts for their links.

For a group chat app:

- **User:** sends a message to a one-to-one or group conversation; receives messages in real time when online; sees messages sent while offline when reconnecting.
- **User:** sees which messages have been delivered and read (maybe).
- **Group admin:** adds and removes members.

Naming actors does useful work. It surfaces flows you might miss (who creates a group? who removes a member?), and it tells you early whether you need authentication and authorisation — if there are admins, you need roles. Two to four actors is typical; ten is a sign the scope is too wide.

Verbs matter because each one becomes an API call or a background process. "Handle messages" cannot be designed; "send", "receive in real time", "fetch history" can, and each implies something different: a write endpoint, a push channel, a paginated read.

### From requirement to API and data

A functional requirement is well written when you can immediately see the API call and the data it implies. That is the test.

| Functional requirement | API it implies | Data it implies |
|---|---|---|
| Creator shortens a URL with optional alias and expiry | `POST /links {url, alias?, expiresAt?}` | `links(code, long_url, owner_id, expires_at)` |
| Visitor opens a short URL and is redirected | `GET /{code}` → 301/302 redirect | Lookup by `code` |
| Creator views click counts | `GET /links/{code}/stats` | Click events or counters per code |
| User receives messages sent while offline | `GET /conversations/{id}/messages?after=` | Messages ordered per conversation |
| Driver sends location every few seconds | Streaming or `POST /drivers/me/location` | Latest position per driver, spatial index |

If a requirement does not suggest any API or data, it is probably too vague ("users can interact with content") or actually non-functional ("the app should be fast").

### Out of scope

The **out-of-scope** list is as important as the in-scope one. It names features that a reasonable person might expect but that you will not design in this interview: "no payments (assume an external provider), no ratings, no pooling, no scheduled rides". Saying it explicitly does three things. It bounds the time: you will not be asked halfway through why payments are missing. It shows judgement: knowing what to leave out is a senior skill. And it gives the interviewer a chance to object — if they say "actually, I'd like to talk about surge pricing", you have learned what they want to evaluate, at minute 5 rather than minute 35.

Phrase out-of-scope items with a reason or a boundary when one exists: "payments through an external provider — we call it and store the result" is better than "no payments", because the design still needs a place where that call happens.

### Edge cases worth one line

Some functional details look small but change the design. They deserve a single line each, not a discussion:

- **Custom aliases** in a URL shortener create a uniqueness constraint and a race between two users wanting the same alias.
- **Editing and deleting** messages turns an append-only log into something with versions and tombstones.
- **Offline delivery** in chat requires stored messages and a way to fetch what was missed.
- **Cancellation** in a booking system releases capacity and interacts with waitlists.

Mention them, decide quickly (in or out), and move on.

### When scope changes mid-interview

Interviewers sometimes add a feature later: "now users want to edit messages". Treat it as a requirement change, not an interruption. Acknowledge it, say what it affects ("messages need a version or edited-at field, clients that already received the message must get an update event, and search indexes must be updated"), add it to the list, and decide with the interviewer whether to design it now or note it. [[d9-running-decisions]] shows how a decision log makes this quick.

> [!MISTAKE] "The system should be fast" as a functional requirement
> Speed, scale, reliability and security are qualities, not functions. Putting them in the functional list hides them among features and leaves them unmeasurable. Move them to the non-functional list and give each a number.

```quiz
Q: Which of these is a well-formed functional requirement for a file-sharing service?
- [ ] The system must handle 10 million users
- [ ] Uploads must complete within 2 seconds at p99
- [x] An owner can share a file with another user by email, granting view or edit access
- [ ] The system must use object storage for files
> A functional requirement names an actor and an observable capability; this one also implies an API (`POST /files/{id}/shares`) and data (a permissions table). User count and upload latency are non-functional targets, and object storage is a design decision that should follow from requirements rather than be one.
```

## Non-functional requirements {#d9-non-functional}

**Non-functional requirements** (NFRs) describe *how well* the system must perform its functions: how fast, how available, how durable, how consistent, how secure, at what cost, and how it must grow. They are often called quality attributes. Two systems with identical functional requirements — say, two chat apps — can need entirely different architectures because one must serve a thousand users at 99% availability and the other a hundred million at 99.99%.

### Make every target measurable

An NFR is only useful if you could test it. "Fast" cannot be tested; "the timeline loads in under 300 ms for 99% of requests" can. "Highly available" cannot; "99.95% of ride requests succeed over a month" can. The forms that matter most in interviews:

| Category | Measurable form | Example target | What it pushes the design towards |
|---|---|---|---|
| Latency | Percentile of response time for a named operation | Feed load p99 < 300 ms | Caches, precomputation, CDNs, fewer hops |
| Throughput | Peak requests or events per second | 125,000 location writes/s | Partitioning, write-optimised stores, batching |
| Availability | Percentage of successful requests or minutes up, over a window | Ride request 99.99% monthly | Redundancy in every tier, multi-zone or multi-region, failover |
| Durability | Probability data survives, or "no acknowledged write lost" | Accepted bookings never lost | Synchronous replication, write-ahead logs, backups |
| Consistency | Which model per data, and staleness bound | Seat inventory linearizable; seat map ≤ 5 s stale | Single-leader writes, transactions, or relaxed caches |
| Scalability | Growth the design must absorb without re-architecture | 10× users in 2 years | Horizontal scaling, shard plan |
| Security and compliance | Specific obligations | Encrypt PII at rest; EU data stays in EU | Encryption, key management, data residency |
| Cost | Budget or cost per unit | Under $0.01 per 1,000 redirects | Cheaper storage tiers, caching, fewer replicas |

The latency target names a **percentile**. Averages hide the slow requests that users notice; p99 says "99 out of 100 requests are at least this fast". Use p99 (or p95) for user-facing targets, and say which operation it applies to. [[d4-latency-percentiles]] explains why the tail matters.

### What the nines really allow

Availability targets are written in **nines**: 99.9% is "three nines". Each extra nine cuts the allowed downtime by ten, and the cost of achieving it rises steeply. Knowing the downtime each target allows makes the conversation concrete. The script computes it, then shows what happens when a request depends on several components in series.

```js title="nines.js"
// Downtime allowed by an availability target, and what chaining components does to it.
const minutesPerMonth = 30 * 24 * 60; // a 30-day month
const minutesPerYear = 365 * 24 * 60;

function fmt(minutes) {
  if (minutes >= 60 * 24) return `${(minutes / 60 / 24).toFixed(1)} days`;
  if (minutes >= 60) return `${(minutes / 60).toFixed(1)} h`;
  if (minutes >= 1) return `${minutes.toFixed(1)} min`;
  return `${(minutes * 60).toFixed(0)} s`;
}

for (const a of [0.99, 0.999, 0.9995, 0.9999, 0.99999]) {
  const down = 1 - a;
  const label = `${(a * 100).toFixed(3)}%`.padEnd(8);
  console.log(`${label} per month ${fmt(down * minutesPerMonth).padStart(9)}` +
    `   per year ${fmt(down * minutesPerYear).padStart(9)}`);
}

// A request that needs all of these to work is only as available as their product.
const chain = {
  'load balancer': 0.9999, 'app tier': 0.9995, cache: 0.999, database: 0.9995,
};
const serial = Object.values(chain).reduce((p, x) => p * x, 1);
console.log(`\nserial chain of 4: ${(serial * 100).toFixed(3)}%` +
  ` -> ${fmt((1 - serial) * minutesPerMonth)} down per month`);

// Two independent copies where either one is enough.
const db = 0.9995;
const pair = 1 - (1 - db) * (1 - db);
console.log(`two independent DB copies: ${(pair * 100).toFixed(5)}%` +
  ` (failover itself not counted)`);
```

```output
99.000%  per month     7.2 h   per year  3.7 days
99.900%  per month  43.2 min   per year     8.8 h
99.950%  per month  21.6 min   per year     4.4 h
99.990%  per month   4.3 min   per year  52.6 min
99.999%  per month      26 s   per year   5.3 min

serial chain of 4: 99.790% -> 1.5 h down per month
two independent DB copies: 99.99997% (failover itself not counted)
```

Read the first table as a budget. At 99.9% the system may be down about 43 minutes a month — enough for a careful deploy that goes wrong and is rolled back by hand. At 99.99% it is about 4 minutes, which rules out any recovery that needs a human to wake up and log in; failover must be automatic. At 99.999% it is 26 seconds a month, which few systems achieve and which requires redundancy across regions and extremely careful change management.

The second part shows why that matters for design. A request that must pass through a load balancer, an app tier, a cache and a database — each reasonably reliable on its own — succeeds only when all four work, so its availability is the product: about 99.79%, or roughly an hour and a half of failure a month, worse than any single component. That is why "make the cache a hard dependency" is an availability decision, not only a performance one. The last line shows the opposite effect: two independent copies where either is enough fail only when both fail, which is how redundancy buys nines. The caveat in the output matters — real failover takes time and can itself fail, and failures are often correlated (same zone, same bad deploy), so real gains are smaller than the formula suggests. [[d7-availability-calc]] covers this properly.

### Ask, propose, or tier

If the interviewer gives targets, write them down. If not, **propose** them with a reason: "For a social feed I'd target p99 under 300 ms and 99.9% availability; for posting, I'd rather accept a slower response than lose a post." Most interviewers accept reasonable defaults and are more interested in what you do with them.

Better still, **tier** the targets by feature. Not every operation deserves the same bar, and pretending otherwise is expensive. In a ride-hailing service, requesting a ride and the driver's assignment need high availability and strong correctness; trip history can be a few minutes stale and live at 99.9%; analytics can be a day behind. Saying "I'll hold the request path to 99.99% and the history page to 99.9%" shows you understand that availability is bought, not declared.

### Conflicting requirements

Some targets pull against each other, and recognising the conflict is part of the requirements phase:

- **Strong consistency and very low global latency.** A write that must be acknowledged by replicas on two continents cannot finish faster than a round trip between them (the scale-and-geography section computes those floors). You can have strong consistency within a region, or low global latency with asynchronous replication, but not both for the same write.
- **Very high availability and strong consistency during network partitions.** When replicas cannot talk, a system must either reject some requests or risk serving different answers. [[d4-cap]] and [[d4-pacelc]] give the formal version.
- **Low cost and high durability or availability.** More replicas and more regions cost more.

When you spot one, say it and resolve it per operation: "seat booking must be strongly consistent, so it runs in one region; browsing seat maps can be served from caches everywhere".

> [!NOTE] Durability numbers are design targets
> Object stores advertise durability figures such as "eleven nines" (99.999999999%). These are design goals computed from replication and repair models, not measured guarantees, and they do not protect against a bug or a user deleting data. When you write a durability requirement, say what it must survive: a disk, a machine, a zone, a region, or an accidental delete (which needs backups or versioning, not more replicas).

```quiz
Q: A team sets a 99.99% monthly availability target for its checkout API. About how much downtime does that allow in a 30-day month, and what does it imply?
- [ ] About 43 minutes; manual failover by an on-call engineer is fine
- [x] About 4.3 minutes; failover must be automatic because a human response alone would use the whole budget
- [ ] About 26 seconds; the system must be active-active across regions
- [ ] About 7 hours; a single server is enough
> 0.01% of 43,200 minutes is 4.32 minutes. Paging someone, waking them and having them diagnose and fail over typically takes longer than that, so the design needs automatic detection and failover. 43 minutes is the 99.9% budget and 26 seconds is the 99.999% budget.
```

## Prioritise core use cases {#d9-core-use-cases}

A **core use case** is one of the two or three user journeys that the design must be built around, because they are the most frequent, the most critical when they fail, or the most demanding on the architecture. **Prioritising core use cases** means choosing those explicitly from the full functional list and saying that the design centres on them, with the rest handled briefly or left out. In 35–50 minutes of design time you cannot design ten flows well; you can design three.

### Three questions for each use case

For each functional requirement, ask:

1. **How often does it happen?** A flow that is 80% of traffic dominates capacity. Reading a feed, opening a short link and sending a location update are high-frequency; changing a profile picture is not.
2. **How bad is it if it fails?** Losing a payment or double-booking a seat is a serious failure; a delayed "likes" count is not.
3. **How much does it shape the architecture?** Some flows force specific components — real-time location forces a high-write spatial index, real-time chat forces persistent connections — while others are ordinary request/response calls any design handles.

A use case that scores high on any of these, and especially on several, is core. A use case that scores low on all three is a candidate for "mention in one line" or out of scope.

### A worked prioritisation

The script scores ride-hailing use cases on those three questions. Frequency is taken as a share of all requests; criticality and architectural impact are 1–3 judgements. Frequency is compressed with a logarithm so that one enormous flow does not drown out everything else — a flow that is 100 times more frequent should matter more, but not 100 times more.

```js title="use-cases.js"
// Rank candidate use cases so the interview covers what matters first.
// frequency: share of traffic; critical: 1-3, how bad it is if broken;
// shaping: 1-3, how much it changes the architecture.
const useCases = [
  { name: 'request a ride', frequency: 0.05, critical: 3, shaping: 3 },
  { name: 'driver location updates', frequency: 0.80, critical: 3, shaping: 3 },
  { name: 'see ride status / ETA', frequency: 0.12, critical: 2, shaping: 2 },
  // Payment is delegated to an external provider, so it shapes little here.
  { name: 'pay at trip end', frequency: 0.02, critical: 3, shaping: 1 },
  { name: 'rate the driver', frequency: 0.01, critical: 1, shaping: 1 },
  { name: 'view trip history', frequency: 0.005, critical: 1, shaping: 1 },
  { name: 'promo codes', frequency: 0.003, critical: 1, shaping: 1 },
];

// Frequency is compressed with a log so one huge flow does not drown everything else.
const score = (u) => (Math.log10(u.frequency * 1000) + 1) * u.critical * u.shaping;

const ranked = useCases.map((u) => ({ ...u, score: score(u) }))
  .sort((a, b) => b.score - a.score);
ranked.forEach((u, i) => {
  const tier = i < 3 ? 'CORE' : i < 4 ? 'mention' : 'out of scope';
  console.log(`${u.score.toFixed(1).padStart(5)}  ${u.name.padEnd(24)} ${tier}`);
});
```

```output
 35.1  driver location updates  CORE
 24.3  request a ride           CORE
 12.3  see ride status / ETA    CORE
  6.9  pay at trip end          mention
  2.0  rate the driver          out of scope
  1.7  view trip history        out of scope
  1.5  promo codes              out of scope
```

The scores themselves mean nothing; the ranking and the gaps do. Driver location updates come first because they are most of the traffic *and* they force a specific architecture (a write-heavy, frequently overwritten spatial index). Requesting a ride is only 5% of requests but is the product's reason to exist and forces the matching logic. Ride status rounds out the core because it drives the push or polling channel to the rider. Payment is critical, but because the brief delegates it to an external provider, its architectural footprint is a single call and a stored result, so it earns a "mention" — one line in the design, not a deep dive. Ratings, history and promo codes are easy to add later and change nothing structural.

You will not run a script in an interview. You will do this in your head in thirty seconds and say the result: "The design centres on three flows: drivers streaming location, riders requesting and being matched, and riders watching the driver approach. Payment is a call to a provider at trip end. Ratings, history and promos are out of scope for now — they're standard CRUD."

### MVP versus later

A related move is to separate the **minimum viable product** from later versions when the interviewer's prompt is broad: "For version 1, one-to-one and group messaging with offline delivery. Read receipts and typing indicators in version 2." This is a scope cut with a promise. It is often easier for an interviewer to accept than a flat "out of scope", and it signals that the design should leave room for the later features (for example, a message status field that read receipts can use).

### Use cases drive deep dives

Core use cases are where the deep dives go later in the interview. If you prioritised well, the hardest parts of the design are in those flows, and the deep dives write themselves: "Let's go deeper on how we store and query 125,000 location updates a second" follows directly from naming location updates as core. If the deep dives end up on a flow you called minor, the prioritisation was wrong.

> [!TIP] Say why each core use case is core
> "Location updates are core because they're 80% of writes and force the spatial index" is far stronger than "the core use cases are A, B and C". The reason is what the interviewer is scoring.

```quiz
Q: For a video-sharing site, which use case is most likely to be core even though it is less frequent than watching videos?
- [ ] Editing a video's title
- [x] Uploading a video, because it drives transcoding, storage and the processing pipeline
- [ ] Changing account settings
- [ ] Viewing the "about" page
> Uploading is much rarer than watching, but it forces large parts of the architecture: resumable uploads, object storage, an asynchronous transcoding pipeline, and multiple renditions for streaming. Title edits and settings are ordinary metadata writes that any design handles, so they score low on frequency, criticality and architectural impact.
```

## Scale, geography and tenant model {#d9-scale-geography}

Three questions about context shape a design as much as any feature: **how much** traffic and data there is (scale), **where** users and data are (geography), and **for whom** the system runs — one organisation or many sharing it (the tenant model). They are asked together because each one changes the same things: how many machines, where they are, and how work is isolated.

### Scale: the numbers to ask for

Scale questions give the inputs for capacity estimation. The essentials:

- **Active users.** Daily active users (DAU) for consumer products, or concurrent users for real-time ones. Monthly active users (MAU) overstates daily load; if given MAU, ask for or assume a DAU/MAU ratio.
- **Actions per user.** How many reads and writes each user makes per day — posts, views, messages, location updates.
- **Data sizes.** Typical size of the main object (a message, a photo, a document) and of large outliers.
- **Growth.** Expected growth over the planning horizon (one to three years), so the design does not need rebuilding at 2×.
- **Skew.** Are some keys far hotter than others — celebrities, viral posts, one huge customer? Skew is often more dangerous than total volume.

Scale questions are most valuable when they expose a number that changes the design. In ride-hailing, the ride request rate is modest: 20 million rides a day is about 230 a second on average, roughly 700 at a peak factor of 3. The location stream is not: 500,000 drivers online at peak, each sending a position every 4 seconds, is 125,000 writes a second. That one question moves the hard part of the design from "matching" to "ingesting and indexing locations". [[d8-qps]] shows the full method.

### Geography: where users are changes everything

**Geography** covers where users are, where data must live, and how far apart those are. It affects three things.

**The shape of traffic.** Users in one country peak at the same local hour; users spread across continents peak at different hours, so the global curve is flatter and the peak factor smaller. **Latency floors.** Light in optical fibre travels at roughly two-thirds of its speed in a vacuum, about 200 km per millisecond, so distance alone sets a minimum round-trip time that no software can remove. **Law.** Data-residency rules may require that certain users' data stays in a particular country or region ([[d7-data-residency]]).

The script illustrates the first two. It models each region's traffic as a daily curve peaking at 20:00 local time, combines regions with their traffic shares, and computes peak divided by average. Then it computes the minimum round-trip time for some long routes.

```js title="geography.js"
// Geography changes the shape of traffic and sets a floor on latency.
// 1) Peak factor: each region has an evening peak at its own local time.
function localCurve(localHour) {
  // A simple daily shape: quiet at 4:00, busiest at 20:00 local time.
  return 1 + 0.8 * Math.cos(((localHour - 20) / 24) * 2 * Math.PI);
}
const regions = [
  { name: 'Americas', utcOffset: -5, share: 0.4 },
  { name: 'Europe', utcOffset: 1, share: 0.35 },
  { name: 'Asia', utcOffset: 8, share: 0.25 },
];

function peakFactor(list) {
  const perHour = [];
  for (let utc = 0; utc < 24; utc++) {
    let load = 0;
    for (const r of list) load += r.share * localCurve((utc + r.utcOffset + 24) % 24);
    perHour.push(load);
  }
  const avg = perHour.reduce((a, b) => a + b, 0) / 24;
  return (Math.max(...perHour) / avg).toFixed(2);
}
const europeOnly = [{ ...regions[1], share: 1 }];
console.log(`one region only:     peak/avg = ${peakFactor(europeOnly)}`);
console.log(`three regions mixed: peak/avg = ${peakFactor(regions)}`);

// 2) Latency floor: light in optical fibre covers roughly 200 km per millisecond.
const routes = [['New York', 'London', 5570], ['London', 'Singapore', 10900],
  ['Frankfurt', 'Sydney', 16500], ['San Francisco', 'Virginia', 3900]];
for (const [a, b, km] of routes) {
  const rttFloor = (2 * km) / 200;
  console.log(`${`${a} - ${b}`.padEnd(25)} ${String(km).padStart(6)} km` +
    `  RTT floor ~${rttFloor.toFixed(0)} ms`);
}
```

```output
one region only:     peak/avg = 1.80
three regions mixed: peak/avg = 1.26
New York - London           5570 km  RTT floor ~56 ms
London - Singapore         10900 km  RTT floor ~109 ms
Frankfurt - Sydney         16500 km  RTT floor ~165 ms
San Francisco - Virginia    3900 km  RTT floor ~39 ms
```

The first two lines show why "where are the users?" belongs in requirements. With the same daily volume, a single-region product needs capacity for 1.8 times its average; a product spread over three continents needs only about 1.26 times, because one region's evening is another's night. The curve here is a smooth idealisation — real traffic has sharper peaks, and events such as a global sports final synchronise regions — but the direction is right: concentrated audiences need more headroom.

The distance lines are **floors**, computed from great-circle distances. Real round trips are longer, often by a third to a half, because cables do not follow great circles and routers add delay. Even the floor is decisive: any operation that needs a synchronous round trip between London and Singapore cannot complete in under about 110 ms. A requirement of "globally consistent writes with p99 under 50 ms" is therefore physically impossible, and saying so in the requirements phase, with the number, is a strong signal.

Geography questions to ask: Which countries or regions are users in? Is the product used across regions (a global chat) or mostly within one (local food delivery)? Are there data-residency obligations? Must the system survive the loss of a whole region? Each answer changes whether you design for one region with several zones, for several independent regional deployments, or for one global system with replicated data — see [[d7-multi-region]].

### Tenant model: who shares the system

A **tenant** is a customer organisation whose users and data are logically separate from other customers'. Consumer apps usually have one tenant (everyone is in the same product). Business software (B2B) usually serves many tenants — thousands of companies, each with its own users, data and sometimes its own configuration. The **tenant model** is how those tenants share infrastructure, and it is a requirement because it decides isolation, cost and failure behaviour.

| Model | How it works | Isolation | Cost per tenant | Failure behaviour | Choose this when… |
|---|---|---|---|---|---|
| Pooled (shared everything) | All tenants share the same services and tables, rows tagged with `tenant_id` | Logical only; a query bug can leak data | Lowest | One bad tenant (noisy neighbour) can slow everyone | Many small tenants, similar workloads |
| Bridge (shared services, separate schemas or databases) | Shared app tier; each tenant's data in its own schema or database | Stronger data isolation | Medium | A heavy tenant hurts only its own database, but shares app capacity | Tenants need data separation or per-tenant backups |
| Silo (dedicated stack per tenant) | Each tenant gets its own deployment | Strongest | Highest | Failures contained to one tenant | Few large or regulated tenants, contractual isolation |
| Hybrid / tiered | Small tenants pooled; large or premium tenants siloed | Varies by tier | Matches revenue | Large tenants isolated, small ones share | Tenant sizes span orders of magnitude |

Questions to ask: Is this single-tenant or multi-tenant? How many tenants, and how unequal are they in size? (Tenant size usually follows a heavy-tailed distribution: a few enormous customers and many tiny ones.) Do any tenants need dedicated infrastructure, their own encryption keys, or their data in a specific region? Do limits apply per tenant (rate limits, storage quotas)?

Tenancy shapes later design choices directly. A pooled model needs `tenant_id` in every key and index, per-tenant rate limiting to contain noisy neighbours, and careful authorisation so one tenant never reads another's data. A large tenant in a pooled model is a hot partition waiting to happen — the B2B equivalent of a celebrity in a social network ([[d4-hot-partitions]]). [[d7-cell-architecture]] describes a common way of grouping tenants into isolated cells.

```quiz
Q: A product will serve users in North America, Europe and Asia. The interviewer asks for every write to be strongly consistent worldwide with p99 write latency under 50 ms. What is the best response during requirements?
- [ ] Accept it; a fast enough consensus protocol can achieve it
- [x] Point out that cross-continent round trips alone exceed 50 ms, and propose strong consistency within a region (or per data owner) with asynchronous replication elsewhere, or a relaxed latency target
- [ ] Accept it and plan to solve it with caching
- [ ] Drop the consistency requirement entirely
> Distance sets a floor: London to Singapore is about 11,000 km, roughly 110 ms round trip at the speed of light in fibre, before any processing. A strongly consistent write that must be confirmed across continents cannot beat that, whatever the protocol. Caching helps reads, not the latency of consistent writes. The right move is to name the conflict and resolve it per operation — not to silently drop a requirement.
```

## Consistency, latency and availability targets {#d9-consistency-latency-needs}

The non-functional section introduced these three as categories. This section is about setting them **per operation**, which is how strong candidates handle them. A **consistency target** says what a reader may see after a write: always the latest value, their own writes at least, or any value that is eventually correct. A **latency target** is a percentile bound for one named operation. An **availability target** is the fraction of requests for that operation that must succeed. Setting them per operation, rather than one set for the whole system, is what lets a design be both correct where it must be and cheap and fast everywhere else.

### Why "per operation" and not "per system"

Consider a ticketing site. Three operations, three very different needs:

- **Reserving a seat.** Two people must never get the same seat. This needs strong consistency on the seat's state — a conditional write or a transaction against a single source of truth. It can be slower (a few hundred milliseconds is fine) and it is acceptable, during an outage, to refuse reservations rather than risk double-selling.
- **Showing the seat map.** Readers can tolerate a map a few seconds old; a seat that shows as free but is taken will be caught at reservation. This read can be cached aggressively, must be fast (it is the most frequent request), and should stay available even if the reservation system is struggling.
- **Order history.** Can be minutes stale, can be slower, and a short outage is an inconvenience.

A single system-wide target — say "strongly consistent, 100 ms, 99.99%" — would either be unachievable for the seat map at peak or wasteful for history. Per-operation targets resolve that.

### Choosing a consistency level

The practical choices for an interview, from strongest to weakest:

| Level | What a reader sees | Typical latency cost | Cost and complexity | Failure behaviour | Choose this when… |
|---|---|---|---|---|---|
| Strong (linearizable) | Always the latest acknowledged write | Highest: reads or writes go to a leader or quorum | Single leader or consensus; hard to scale writes | May refuse requests during partitions or failover | Money, inventory, uniqueness (usernames, seats), locks |
| Read-your-writes | Your own writes immediately; others' possibly stale | Low for most reads; extra routing for the writer | Session tracking or routing a user to the primary briefly | Stale reads for others; the writer is protected | Posting content, editing profiles, settings |
| Monotonic reads | Never older data than you already saw | Low | Sticky routing to one replica, or version tracking | Can still be stale, but never goes backwards | Feeds, comment threads, timelines |
| Eventual | Any replica's value; converges over time | Lowest | Cheapest; replicas and caches anywhere | Stays available; may show stale data | Counts, likes, view counters, recommendations, analytics |

[[d4-strong-consistency]], [[d4-session-guarantees]] and [[d4-eventual-consistency]] explain each model in depth.

The useful question to ask the interviewer — or yourself — is about the user-visible consequence: *what goes wrong if a reader sees a value that is a few seconds old?* If the answer is "a seat is double-sold" or "money is spent twice", you need strong consistency on that write. If it is "the like count is off by three", eventual is fine. If it is "I posted and my post isn't there", you need read-your-writes for the author, which is much cheaper than strong consistency for everyone.

### Read-your-writes in practice

The most common consistency requirement in interviews is read-your-writes, because nearly every product has a "post something, then see it" flow. Replicas apply writes after a delay called **replication lag**, so a user whose next read goes to a replica may not see their own post. The script models a write followed by four reloads at different moments, under three amounts of lag, comparing "always read from a replica" with "for two seconds after a user's own write, send that user's reads to the primary".

```js title="replica-lag.js"
// Read-your-writes: a user posts, then reloads. Which reads see the post?
// The primary applies writes at once; the replica applies them lagMs later.
function simulate(lagMs, policy) {
  const writeAt = 1000; // the post is accepted at t = 1000 ms
  const readTimes = [1050, 1200, 1500, 3500]; // the user's reloads
  return readTimes.map((t) => {
    // Policy "pin": for 2 s after their own write, a user's reads go to the primary.
    const usePrimary = policy === 'pin' && t - writeAt < 2000;
    const visible = usePrimary || t >= writeAt + lagMs;
    return `${t - writeAt}ms:${visible ? 'seen' : 'MISSING'}`;
  }).join('  ');
}

for (const lag of [100, 800, 3000]) {
  console.log(`lag ${String(lag).padStart(4)} ms`);
  console.log(`  replica only    ${simulate(lag, 'replica')}`);
  console.log(`  pin to primary  ${simulate(lag, 'pin')}`);
}
```

```output
lag  100 ms
  replica only    50ms:MISSING  200ms:seen  500ms:seen  2500ms:seen
  pin to primary  50ms:seen  200ms:seen  500ms:seen  2500ms:seen
lag  800 ms
  replica only    50ms:MISSING  200ms:MISSING  500ms:MISSING  2500ms:seen
  pin to primary  50ms:seen  200ms:seen  500ms:seen  2500ms:seen
lag 3000 ms
  replica only    50ms:MISSING  200ms:MISSING  500ms:MISSING  2500ms:MISSING
  pin to primary  50ms:seen  200ms:seen  500ms:seen  2500ms:MISSING
```

With 100 ms of lag, only a very fast reload misses the post. With 800 ms, every reload in the first half-second misses it — and a user who reloads to check their post is exactly the user who will notice. Pinning the author's reads to the primary for two seconds fixes both cases, at the cost of sending a small fraction of reads (only recent writers) to the primary. The last line shows the catch: when lag grows to 3 seconds — which happens during load spikes or replica trouble — the read at 2.5 seconds falls outside the pin window *and* before the replica has caught up, so the post vanishes. A pin window must be longer than the worst lag you expect, or the system should track the write's position in the replication log and wait for a replica that has reached it. Stating a requirement like "the author sees their own post immediately" in the requirements phase is what prompts this design later. [[d5-read-after-write]] covers the mechanisms.

### Choosing latency targets, and why percentiles do not add

Latency targets should be set for the user-facing operations on the core use cases, at a percentile (usually p99), with a number that reflects the product: interactive page loads often target a few hundred milliseconds end to end; an autocomplete keystroke needs well under 100 ms to feel instant; a background export can take minutes. Then the target has to be split across the hops a request makes — a **latency budget**.

A common mistake is to split a p99 budget by adding each hop's p99. Slow events at different hops rarely coincide, so the end-to-end p99 is usually less than the sum of the per-hop p99s. The simulation draws 100,000 requests through three hops, each of which is usually fast and occasionally slow, and compares them.

```js title="latency-budget.js"
// Why p99 targets need their own budget: percentiles do not add like averages.
// A seeded generator keeps the output identical on every run.
let seed = 42;
function rand() { // mulberry32
  seed |= 0; seed = (seed + 0x6d2b79f5) | 0;
  let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
  t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
  return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
}

// Each hop is usually fast and occasionally slow (a GC pause, a cache miss, a retry).
function hop(fast, slow, slowChance) {
  return rand() < slowChance ? slow * (0.5 + rand()) : fast * (0.5 + rand());
}
const hops = {
  gateway: () => hop(4, 40, 0.01),
  service: () => hop(20, 150, 0.02),
  database: () => hop(8, 120, 0.02),
};

function pct(values, p) {
  const sorted = [...values].sort((a, b) => a - b);
  return sorted[Math.ceil((p / 100) * sorted.length) - 1];
}

const N = 100000;
const samples = { gateway: [], service: [], database: [], total: [] };
for (let i = 0; i < N; i++) {
  let total = 0;
  for (const [name, f] of Object.entries(hops)) {
    const ms = f();
    samples[name].push(ms);
    total += ms;
  }
  samples.total.push(total);
}

let sumP99 = 0;
for (const name of Object.keys(samples)) {
  const p50 = pct(samples[name], 50), p99 = pct(samples[name], 99);
  if (name !== 'total') sumP99 += p99;
  const show = (ms) => ms.toFixed(0).padStart(4);
  console.log(`${name.padEnd(9)} p50 ${show(p50)} ms   p99 ${show(p99)} ms`);
}
console.log(`sum of the three p99s: ${sumP99.toFixed(0)} ms`);
const target = 200;
const met = samples.total.filter((ms) => ms <= target).length / N;
console.log(`requests within ${target} ms end to end: ${(met * 100).toFixed(2)}%`);
```

```output
gateway   p50    4 ms   p99    6 ms
service   p50   20 ms   p99  154 ms
database  p50    8 ms   p99  119 ms
total     p50   32 ms   p99  188 ms
sum of the three p99s: 278 ms
requests within 200 ms end to end: 99.35%
```

Adding the per-hop p99s gives 278 ms and would suggest the system cannot meet a 200 ms p99 target. Measured end to end, the p99 is 188 ms and 99.35% of requests finish within 200 ms. The gap exists because a request is rarely unlucky at two hops at once. The lesson for requirements is twofold: set the latency target **end to end on the user-facing operation**, which is what users feel; and when budgeting per hop, give each hop a budget at a higher percentile (or a timeout) rather than splitting the end-to-end p99 by addition. The opposite effect appears with **fan-out**: a request that waits for *many* parallel calls is slow if *any* of them is slow, so its tail grows quickly with the number of calls — see [[d8-fanout-amplification]]. The numbers here come from a made-up distribution; real systems often have correlated slowness (one overloaded machine slows several hops at once), which narrows the gap.

### Availability per operation, and what "degraded" means

Availability targets should also be per operation, and they should say what happens when the target cannot be met. Useful phrases: "reading comments stays available even if posting is down"; "if the recommendation service is down, show the feed without recommendations"; "if payment authorisation is unavailable, the order is held, not failed". These **degradation modes** are requirements: they tell the design where to put fallbacks, timeouts and queues. [[d7-fallbacks]] covers how to implement them.

Two related targets come up whenever data loss is possible. **Recovery Point Objective (RPO)** is how much recently written data may be lost in a disaster (zero for payments, minutes for analytics). **Recovery Time Objective (RTO)** is how long the service may take to come back. They decide between synchronous and asynchronous replication and between hot and cold standbys ([[d7-rto-rpo]]).

### Putting it together: a targets table

For the ticketing example, a targets table written during requirements might look like this:

| Operation | Consistency | Latency (p99) | Availability | If degraded |
|---|---|---|---|---|
| Reserve seat | Strong on seat state | 500 ms | 99.95% | Refuse new reservations; never double-sell |
| View seat map | Eventual, ≤ 5 s stale | 150 ms | 99.99% | Serve last cached map |
| Pay for reserved seats | Strong; exactly one charge per order | 2 s | 99.95% | Hold reservation for 10 min, retry |
| Order history | Read-your-writes | 400 ms | 99.9% | Show "temporarily unavailable" |

Each row will justify a component later: the seat map row justifies a cache or CDN, the reserve row a conditional write on a single partition per event, the payment row an idempotency key and a hold timer.

```quiz
Q: In a social app, which operation most needs read-your-writes rather than eventual consistency?
- [ ] Showing the global "trending topics" list
- [ ] Showing the like count on someone else's post
- [x] Showing a user their own profile right after they changed their display name
- [ ] Computing weekly engagement analytics
> The user who just changed their name will immediately check it, and if a replica serves the old value they will think the change failed and try again. Read-your-writes protects exactly that user cheaply. Trending lists, other people's like counts and analytics are fine being seconds or hours stale.
```

## Worked example: requirements for a ride-hailing service

Here is the requirements phase for the ride-hailing prompt, as it might run in about seven minutes, with the reasoning a candidate would say aloud.

**1. Actors and functions (about 2 minutes).** "There are riders, drivers, and the matching system. Riders request a ride with pickup and drop-off, see a driver assigned and approaching with an ETA, and can cancel. Drivers go online and offline, send their location while online, and accept or decline offers. The system matches a request to a nearby available driver. I'll treat payments as a call to an external provider at trip end, and leave out ratings, pooled rides, scheduled rides and surge pricing — is that okay?" The interviewer agrees but asks that cancellation be kept.

**2. Core use cases (30 seconds).** "The design centres on three flows: location streaming, request-and-match, and tracking the driver. Location is the heavy one; matching is the critical one."

**3. Scale (about 1.5 minutes).** The interviewer says "a large national service, a few countries". The candidate proposes and gets agreement on: 20 million rides a day; 500,000 drivers online at peak; location every 4 seconds; peak factor 3. Then says the conclusions aloud:

```text
ride requests: 20M / ~86,400 = ~230/s average, x3 = ~700/s peak    -> modest
location writes: 500,000 drivers / 4 s = 125,000/s at peak          -> the hard part
location payload ~100 B -> 125,000 x 100 B = ~12.5 MB/s inbound     -> fine for bandwidth
only the latest position per driver is needed for matching          -> overwrite, not append
```

**4. Geography and tenancy (30 seconds).** "Riders and drivers are local to a city, so each city can be served by its nearest region; matching never crosses regions. Single consumer tenant."

**5. Targets (about 2 minutes).**

| Operation | Consistency | Latency | Availability | If degraded |
|---|---|---|---|---|
| Driver assignment | Strong: one driver, one active ride | Match within 5 s (p99) | 99.99% | Retry matching; never double-assign |
| Driver location ingest | Latest-wins; old updates may be dropped | Ingest p99 < 100 ms | 99.99% | Drop updates under load; positions are replaced every 4 s anyway |
| Rider sees driver position | Eventual, ≤ ~2 s stale | Update every 1–2 s | 99.9% | Show last known position |
| Ride record (requested, accepted, completed) | Durable before acknowledging | p99 < 300 ms | 99.99% | Do not acknowledge until stored |

The candidate reads the list back, gets a nod, and moves on to estimates. Notice how much of the later design is already implied: an in-memory geospatial index partitioned by city for locations ([[d10-uber-location-index]]), a conditional write or lock on driver state for assignment ([[d10-uber-matching]]), a push channel to the rider, and a durable store for trip state ([[d10-uber-trip-state]]).

## Failure walkthroughs

Requirements decide what the system does when things break, so the failure discussions later in the interview depend on targets set now.

### What happens when the database primary fails — under two different requirement sets

Take the ride-record store, a primary with replicas, and walk through a primary failure.

1. The primary stops responding. Writes of new ride records start failing or timing out.
2. Health checks notice after a few seconds; a failover process promotes a replica to primary.
3. Clients reconnect to the new primary; writes resume.

Now the requirements decide the details. **If RPO is zero** ("accepted ride records must not be lost"), replication to at least one replica must be synchronous, so every acknowledged write already exists on the promoted replica. Failover loses nothing, but every write paid an extra round trip, and if the synchronous replica is also down, writes must stop. **If RPO is "a few seconds"**, asynchronous replication is allowed: writes are faster and keep working with replicas down, but the last moments of acknowledged writes may be missing from the new primary — a rider was told "driver assigned" and the record is gone. For ride records, the first requirement is the right one, which is why the targets table said "durable before acknowledging".

**If the availability target is 99.99%** (4.3 minutes a month), the failover in step 2 must be automatic and fast; a manual one would consume the budget. **If it is 99.9%**, a carefully run manual failover may be acceptable.

### What happens when a requirement was missed

Suppose the candidate never asked about cancellation and the interviewer raises it at minute 30. Step by step: the matching flow assumed a request always ends in a trip; cancellation means a driver who was assigned must be released and made available again, atomically with the ride's state change, or the driver is stuck "busy" forever. The fix is a state machine for the ride (requested → assigned → arrived → in progress → completed, with cancelled reachable from the first three) and a single transaction or conditional write that changes the ride state and the driver's availability together. It is a manageable change at minute 30, but it costs time that should have gone to a deep dive — and the interviewer notes that a core flow was missed. One question at minute 3 would have saved it.

## In real systems

- **Product requirement documents and design docs** begin with the same sections: goals, non-goals, user stories, and requirements with numbers. The out-of-scope list is usually called "non-goals".
- **Service Level Objectives (SLOs)** are non-functional requirements made operational: a target on an indicator (latency, availability) over a window, with an error budget that says how much failure is allowed before reliability work takes priority. See [[d7-slo]] and [[d7-error-budgets]].
- **Tiered criticality** is common in large organisations: services are classified by how critical they are, and each class has its own availability, on-call and change-management rules — the per-operation targets of this lesson applied across a company.
- **Multi-tenant SaaS** products publish per-tenant limits (API rate limits, storage quotas) and often offer dedicated or regional deployments for large or regulated customers, which is the hybrid tenant model in practice.
- **Compliance requirements** (data residency, encryption, audit logs, right to deletion) appear as non-functional requirements and frequently drive architecture more than performance does. [[d7-privacy-deletion]] and [[d7-encryption-key-management]] cover common ones.

## Trade-offs and alternatives

The main trade-off in requirements gathering is time against certainty.

| Approach | Time used | Risk | Choose this when… |
|---|---|---|---|
| Ask every question | High (10+ minutes) | Little time left to design; feels like an interrogation | Never in a 45-minute interview |
| Ask what changes the design, propose the rest | Medium (5–8 minutes) | Some assumptions may be wrong, but they are visible and correctable | Default |
| Propose a complete set and ask for a nod | Low (2–4 minutes) | Interviewer may accept defaults that hide what they wanted to explore | Prompt is already detailed, or interviewer says "you decide" |
| Skip requirements | None | Designing the wrong system | Never |

And the main trade-off within requirements is how strict to make targets, which the table below summarises.

| Stricter target | Benefit | Cost | Complexity | Failure behaviour |
|---|---|---|---|---|
| Strong instead of eventual consistency | No stale reads | Higher latency, less write scalability | Consensus or single leader | Refuses requests in partitions |
| p99 50 ms instead of 300 ms | Snappier UX | Caches, precomputation, regional deployments | More moving parts | More to invalidate and keep warm |
| 99.99% instead of 99.9% | 10× less downtime | Redundancy, automatic failover, multi-zone at least | Much harder change management | Needs automatic recovery |
| RPO zero instead of seconds | No lost acknowledged writes | Synchronous replication latency | Quorum or sync replicas | Writes stop if sync replicas are lost |
| Silo instead of pooled tenancy | Strong isolation | Much higher per-tenant cost | Many deployments to operate | Failures contained per tenant |

## Common mistakes

- **Skipping requirements because the prompt "seems clear".** Even "design a URL shortener" hides choices (custom aliases, analytics, expiry) that change the design. Spend at least two minutes.
- **Mixing functional and non-functional.** "Users can post quickly" is two requirements: posting (functional) and a latency target (non-functional). Separate lists make both checkable.
- **Unmeasurable targets.** "Fast", "scalable" and "highly available" are wishes. Give each a number, an operation and, for latency, a percentile.
- **One target for the whole system.** Five nines and strong consistency everywhere is unaffordable and unnecessary. Tier targets per operation.
- **Forgetting the out-of-scope list.** Without it, the interviewer may expect features you never planned to design.
- **Asking about technology during requirements.** "Can I use Kafka?" is not a requirement. Ask what the system must do.
- **Ignoring skew.** Average load fits; one celebrity, one viral item or one giant tenant does not. Ask about the largest key, not only the total.
- **Ignoring geography until late.** "Global" changes the data layer more than almost any feature. Ask in the first five minutes.
- **Adding percentiles.** Summing per-hop p99s overstates end-to-end p99; set the target end to end and use timeouts per hop.
- **Not reading the list back.** The confirmation sentence is what turns notes into an agreement.

## Interview perspective

**"What questions would you ask before designing X?"** Interviewers sometimes ask this directly. A strong answer is grouped: functional scope and out-of-scope, scale (users, actions, sizes, growth, skew), quality targets per key operation, and constraints (geography, tenancy, compliance, existing systems). For each question, say what it would change.

**"Assume whatever you like."** Propose a complete set in one go, state the reasoning for the important ones, and ask for a nod. Then move on.

**"Why did you choose 99.99% for that?"** Tie it to the user consequence and the cost: "requesting a ride is the business; every failed request is a lost trip; 99.99% means failover must be automatic, which we need anyway."

**"What if we need strong consistency globally?"** Name the physical floor (cross-continent round trips), and offer per-operation alternatives: strong within a home region, asynchronous elsewhere; or accept higher write latency for that one operation.

**Follow-ups to expect:** "What if a large customer needs their own deployment?" (tenancy tiers). "What if the scope expands to include X?" (add it to the list, say what it affects). "Which of these requirements is hardest to meet?" (usually the one combining high frequency with strict consistency).

**What separates strong candidates:** written, separated lists; numbers on every target; targets set per operation with a degradation mode; skew and geography raised unprompted; and a confirmation before moving on — all in under eight minutes.

> [!INTERVIEW] A compact template for the board
> F: actor — verb — object (3–6 lines). OUT: (2–5 items, with reasons). SCALE: users, actions/user, sizes, peak factor, growth, biggest key. WHERE/WHO: regions, residency, tenancy. TARGETS: per key operation — consistency, p99, availability, if-degraded.

```quiz
Q: A messaging product expects 50 million DAU, each sending 40 messages a day. Peak factor is 3. Roughly what peak message-send rate should the requirements record?
- [ ] About 2,300 per second
- [ ] About 23,000 per second
- [x] About 70,000 per second
- [ ] About 2 million per second
> 50M × 40 = 2 billion messages a day. Dividing by about 86,400 gives roughly 23,000 a second on average; times 3 is about 70,000 at peak. 23,000 is the average, the tempting wrong answer — sizing for it would overload the system every evening. 2,300 is off by a power of ten.
```

## Practice

### Easy: separate the lists

A candidate wrote these requirements for a photo-sharing app: "users upload photos; fast uploads; follow other users; feed of followed users' photos; highly available; comments; scale to lots of users; photos never lost". Rewrite them into functional, out-of-scope and non-functional lists, making every non-functional item measurable with a proposed number.

> [!HINT] Approach
> Pull out the qualities ("fast", "highly available", "lots of users", "never lost") and give each an operation and a number. Decide whether comments are core or out of scope.

**Solution.** *Functional:* a user uploads a photo with a caption; a user follows and unfollows other users; a user views a feed of recent photos from people they follow, newest first; a user comments on a photo. *Out of scope:* stories, video, direct messages, search, ranking (feed is reverse chronological). *Non-functional:* upload acknowledged within 2 s p99 for photos up to 10 MB (processing may continue asynchronously); feed loads in under 300 ms p99; feed reads 99.9% available, upload 99.9%; 50 million DAU, 2 uploads per 10 users per day, 30 feed loads per user per day (proposed); an acknowledged photo is never lost — stored in at least two zones before acknowledging, with versioned storage to survive accidental deletion.

### Medium: per-operation targets for a bank transfer feature

Design the targets table (consistency, p99 latency, availability, degradation mode) for these operations in a consumer banking app: view balance, view transaction history, transfer money to another customer at the same bank, and see a push notification of an incoming transfer. Justify each consistency choice by its user-visible consequence.

> [!HINT] Approach
> Ask for each: what goes wrong if the reader sees an old value? Money moving needs exactly-once semantics; notifications can be late but should not be duplicated in a confusing way.

**Solution.** *Transfer:* strong consistency on both balances and exactly one effect per request (idempotency key), because a stale balance could allow overdrawing and a retry could double-send; p99 1–2 s is acceptable; 99.95% availability; if degraded, refuse new transfers with a clear message rather than risk partial completion. *View balance:* read-your-writes at minimum — after a transfer the sender must see the reduced balance — and ideally read from the primary or a replica known to be up to date; p99 300 ms; 99.99% because it is the most viewed screen; if degraded, show the last known balance labelled with its time. *Transaction history:* read-your-writes for the user's own recent transfers, otherwise eventual is fine; p99 500 ms; 99.9%; if degraded, show balance only. *Incoming notification:* eventual, may arrive seconds late; latency target "within 30 s for 99%"; 99.9%; if degraded, deliver late rather than drop; notifications must be idempotent per transfer so retries do not produce duplicates.

### Hard: requirements for a multi-tenant analytics product

The prompt is "design a product analytics service that companies embed in their apps to record user events and view dashboards". Write a complete requirements list: functional and out of scope, core use cases with reasons, scale with stated assumptions and the two numbers that will most affect the design, geography including residency, tenant model with justification, and a per-operation targets table. Then name one conflict between requirements and how you would resolve it.

> [!HINT] Approach
> Two very different operations: event ingestion (huge, write-only, can be slightly delayed) and dashboard queries (read-heavy, aggregate, can be slightly stale). Tenant sizes are extremely skewed. Some customers will be in the EU.

**Solution.** *Functional:* a tenant's app sends events (name, user id, properties, timestamp) via SDK or HTTP API; tenant users define dashboards with counts, funnels and retention over time ranges; tenant admins manage API keys and members. *Out of scope:* session replay, A/B testing, raw data export (later). *Core use cases:* event ingestion (dominant volume, forces a write-optimised pipeline), dashboard queries (forces pre-aggregation or a columnar store), and tenant isolation (forces per-tenant limits and keys). *Scale (assumed):* 10,000 tenants; total 20 billion events a day, about 230,000 a second on average and 700,000 at a peak factor of 3; average event 500 bytes, about 10 TB a day raw; the largest tenant sends 15% of all events. The two decisive numbers are the 700,000 events a second peak (ingestion must be partitioned and buffered) and the 15% single-tenant share (one tenant would overwhelm any partitioning by `tenant_id` alone). *Geography:* EU tenants require EU data residency, so deploy separate EU and US stacks, with a tenant pinned to one. *Tenant model:* hybrid — small tenants pooled with `tenant_id` in every key and per-tenant ingest rate limits; the largest few tenants in dedicated partitions or cells so they cannot starve others. *Targets:* ingestion accepted p99 < 100 ms, 99.99%, durable once acknowledged, events visible in dashboards within 5 minutes (eventual); dashboard queries p99 < 2 s for 30-day ranges, 99.9%, may be up to 5 minutes stale; if ingestion backs up, accept and buffer events rather than reject (the SDK also buffers and retries with idempotent event ids); if queries are slow, serve cached results with a "data as of" label. *Conflict:* tenants want "real-time" dashboards, but sub-second freshness on 700,000 events a second across 10,000 tenants is very expensive; resolve it by offering a 5-minute freshness for all dashboards and a small real-time counter view, computed from a stream, for a few headline metrics.

## Quick revision {#quick-revision}

- Requirements turn the prompt into an agreed problem: functional, out of scope, non-functional, scale/geography/tenancy, per-operation targets. Read it back before moving on.
- Functional = actor + verb + object. Each line should imply an API call and data. 3–6 lines; name 2–4 actors.
- Out-of-scope list bounds time and surfaces what the interviewer cares about; give reasons ("payments via external provider").
- Non-functional = measurable: latency as a percentile for a named operation, availability in nines over a window, durability as "survives what", consistency per data.
- Downtime per 30-day month: 99% ≈ 7.2 h; 99.9% ≈ 43 min; 99.95% ≈ 22 min; 99.99% ≈ 4.3 min; 99.999% ≈ 26 s.
- Serial dependencies multiply availability (four components at 99.9–99.99% ≈ 99.79%); independent redundant copies raise it.
- Core use cases: frequent, critical, or architecture-shaping. Design around 2–3; mention or cut the rest; deep dives go to core flows.
- Scale: DAU, actions per user, sizes, growth, and skew (largest key or tenant).
- Geography: spread-out users flatten peaks (1.8× vs 1.26× in the model); fibre covers ~200 km/ms, so London–Singapore RTT ≥ ~110 ms. No globally strong writes under ~100 ms.
- Tenant models: pooled, bridge, silo, hybrid; trade isolation against cost; watch noisy neighbours and giant tenants.
- Consistency per operation: strong for money, inventory, uniqueness; read-your-writes for "post then see"; eventual for counts and analytics. Ask "what goes wrong if this is a few seconds old?"
- Read-your-writes via pinning: the pin window must exceed worst-case lag, or track replication position.
- Percentiles do not add: set p99 end to end; per-hop sums overstate it. Fan-out does the opposite.
- State degradation modes and RPO/RTO as requirements.

## Key takeaways {#key-takeaways}

- Requirements gathering decides which system you are designing; everything later in the interview is checked against the list you write now.
- Functional requirements are actors doing concrete things, each implying an API and data; the out-of-scope list is as important as the in-scope one.
- Non-functional requirements must be measurable, and the cost of each extra nine or each step towards strong consistency is real, so tier them by operation.
- Choose two or three core use cases by frequency, criticality and architectural impact, and let them decide where the deep dives go.
- Scale, geography and tenancy shape the design as much as features: ask about skew, where users are, residency, and how customers share the system.
- Set consistency, latency and availability per operation, justified by what the user would experience if it failed, and include what the system does when it is degraded.
