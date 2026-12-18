---
summary: After the high-level diagram, a system design interview zooms in. This lesson teaches how to pick and run a component deep dive, then the six angles interviewers probe - scaling the bottleneck, reliability, node and region failure, consistency, security and observability - each with worked numbers, runnable simulations and the failure walkthroughs that show the design holds up.
difficulty: advanced
minutes: 130
objectives:
  - Choose the component to deep dive on from the critical paths and capacity numbers, and run the dive in a fixed order - problem, options, mechanism, failure, scale, observability
  - Find the first bottleneck as load grows, and choose the scaling lever that fits it, distinguishing cheap stateless scaling from stateful re-partitioning
  - Compute availability and error budgets, and design for at-least-once delivery with idempotent consumers, replication and backups matched to the stated targets
  - Walk through the loss of an instance, a cache node, a database primary, an availability zone and a region, stating detection, impact, recovery time and data loss
  - Pick a consistency model per operation, enforce correctness at the database where it matters, and cover authentication, authorisation, tenant isolation, data protection and the metrics, traces and alerts that prove the design works
---

## Introduction

The high-level architecture shows that a design *could* work. The deep dives show that it *will*: that the busiest component can carry ten times today's load, that a crashed database does not lose the posts users were promised, that two people cannot claim the same username, that one tenant cannot read another's data, and that the team will know about a problem before users do.

A **component deep dive** is the part of a system design interview where you take one box or one flow from the diagram and go down a level: the algorithm, the data structures, the numbers, and above all what happens when things go wrong. It usually fills the second half of the interview. The interviewer may pick the target ("tell me more about the fan-out"), or may wait to see whether you pick the right one yourself.

Interviewers probe deep dives from six recurring angles, and each has its own section in this lesson:

- **Scaling the bottleneck** - which part breaks first as load grows, and how you scale it.
- **Reliability and failure handling** - redundancy, replication, idempotency and degradation matched to the availability target.
- **What if this node or region dies?** - concrete failure walkthroughs with detection, recovery time and data loss.
- **Consistency and correctness** - which reads may be stale, and how you make invariants hold under concurrency.
- **Security and privacy** - who can do what, how data is protected, and how tenants are isolated.
- **Observability and operations** - the metrics, logs, traces and alerts that tell you the design is working.

The running example is **Snapshot**, the photo-sharing app from [[d9-hla]]: 50 million daily users, 20,000 feed reads per second at peak, about 175 posts per second at peak, an average of 300 followers per poster, a feed cache filled by asynchronous fan-out workers, and a posts database with a primary and replicas.

## Before you start

- **High-level architecture** - deep dives zoom into a diagram you have already drawn; see [[d9-hla]], especially the critical read and write paths.
- **Capacity estimation** - every scaling argument starts from the numbers; see [[d9-capacity]] and [[d8-qps]].
- **Building blocks** - sharding ([[d5-sharding]]), replication ([[d4-replication]]), caching ([[d5-caching]]), queues ([[d5-queues]]) and consistency models ([[d4-consistency]]) are used throughout and are taught in their own lessons.
- **Failure containment** - timeouts, retries, circuit breakers and bulkheads are taught in [[d7-failure-containment]]; this lesson applies them.
- **SLIs and SLOs** - the vocabulary for reliability targets; see [[d7-sli]] and [[d7-slo]].

## The intuition: the mechanic's bench

A car inspection starts with a walk around the whole car: lights work, tyres have tread, nothing leaks. That is the high-level architecture. Then the mechanic picks the part most likely to fail or most expensive to get wrong - the brakes on a car that tows a caravan, the timing belt on one with 150,000 km - and puts it on the bench. On the bench they measure it, stress it, ask what happens if it fails at speed, and check that the warning light would come on in time.

A deep dive is the bench. You do not put every part on it; there is no time, and most parts are ordinary. You pick the one or two parts where the design is actually decided, and you test them from several angles: load (scaling), redundancy (reliability), sudden failure (node and region loss), correctness under concurrency (consistency), abuse (security) and warning lights (observability).

The analogy stops at one point. A car part is tested alone; a system component almost never fails alone. A slow database slows every service that calls it, and a cache that restarts empty sends its whole load to the database. Every deep dive must look along the arrows as well as inside the box.

## Choosing and running a deep dive

### Which component to pick

Good deep-dive targets share at least one of these properties:

1. **On a critical path.** The component is on the read path users feel most or the write path that must not fail.
2. **Closest to a limit.** Your capacity estimate put it nearest to saturation, or its load grows faster than traffic (fan-out, for example).
3. **Hardest correctness requirement.** Something must never happen: double charges, overselling, duplicate usernames, lost messages.
4. **The interesting part of this problem.** Every design problem has one or two mechanisms that make it that problem: the matching engine in a stock exchange, fan-out in a news feed, the token bucket in a rate limiter, presence in a chat app.

For Snapshot, fan-out scores on all four: it sits behind the critical write path, its load is 300 times the post rate, a celebrity post is its hardest case, and it is what makes a feed system a feed system. The feed read path is the natural second choice.

Offer the choice explicitly: "The two parts I think are hardest are fan-out for high-follower accounts and the feed cache under a cold restart. I'd like to start with fan-out unless you'd prefer something else." This shows judgment and lets the interviewer steer without wasting time.

### A fixed order for every dive

Running each dive in the same order keeps you from rambling and ensures you cover the angles interviewers grade:

1. **Restate the problem with numbers.** "Peak 175 posts/s, average 300 followers, so about 52,000 feed inserts/s; the largest accounts have 50 million followers."
2. **Name two or three options** and pick one, with the reason ([[d9-compare-alternatives]]).
3. **Explain the mechanism** - the data structure and algorithm, at whiteboard level, not line-by-line code.
4. **Break it.** What happens on retry, on crash, on a hot key, on a slow dependency?
5. **Scale it.** Which number limits it, and what you change at 10x.
6. **Observe it.** The one or two metrics that tell you it is healthy.

### A short example: Snapshot's fan-out

Problem: 52,000 inserts per second at peak, but a celebrity with 50 million followers turns one post into 50 million inserts. Options: **push** (fan-out on write into each follower's feed cache), **pull** (assemble on read from followed authors), and a **hybrid**. Pick: hybrid - push for ordinary accounts, pull for accounts above a threshold (say 100,000 followers), merged at read time. Mechanism: workers consume `PostCreated` partitioned by author id, page through the author's followers in batches of 1,000, and append the post id to each follower's feed list, trimmed to 500 entries. Break it: a worker crash mid-batch redelivers the event, so appends must be idempotent (feed entries keyed by post id, so a second append is a no-op). Scale it: workers are stateless and scale with partitions; the feed cache scales by adding shards. Observe it: consumer lag and the time from post commit to the last follower insert. The rest of this lesson takes those angles one at a time; [[d10-feed-celebrity]] and [[d10-feed-fanout-write-read]] take the fan-out design itself further.

```quiz
Q: You have 15 minutes left after drawing the HLA for a ticket-booking system. Which deep dive is most valuable?
- [ ] How the CDN caches event images
- [ ] How the admin dashboard paginates past events
- [x] How seat holds prevent two buyers from getting the same seat during a sale spike
- [ ] Which programming language the booking service uses
> Seat holds are on the critical write path, carry the hardest correctness requirement (never double-sell) and face the highest contention during a spike, so they score on every criterion. CDN images and admin pagination are ordinary and off the critical path. Language choice is rarely what a system design interview is testing.
```

## Scaling the Bottleneck {#d9-scaling}

**Scaling the bottleneck** means finding the component that will saturate first as load grows and choosing the change that removes that limit at the lowest cost. The word "bottleneck" matters: adding capacity anywhere else does nothing, because throughput is set by the narrowest part. In an interview, the question usually arrives as "traffic grows ten times - what breaks first?", and a strong answer is specific: it names the component, shows the arithmetic, and picks a lever that fits that component's nature.

### Find it with numbers, not instinct

Write down each tier's load as a function of growth and compare it with what that tier can take. The program below does this for Snapshot at today's load, at 3x and at 10x. The capacity figures are illustrative planning limits (in a real system you would get them from load tests), and "plan now" marks anything above 70% utilisation, a common threshold for leaving headroom for peaks and failures.

```js title="bottleneck.js"
// Which tier breaks first as Snapshot grows? Load per tier vs what it can take.
const base = { feedReads: 20000, posts: 175, followersAvg: 300, hitRatio: 0.99 };
const tiers = [
  // capacity numbers are illustrative planning limits, not vendor figures
  { name: 'feed service (40 instances x 1,000 req/s)', cap: 40000, load: (g) => base.feedReads * g },
  { name: 'feed cache (6 nodes x 100k ops/s)', cap: 600000,
    load: (g) => base.feedReads * g + base.posts * g * base.followersAvg },
  { name: 'posts DB replicas (2 x 3,000 reads/s)', cap: 6000,
    load: (g) => base.feedReads * g * (1 - base.hitRatio) },
  { name: 'posts DB primary (2,000 writes/s)', cap: 2000, load: (g) => base.posts * g },
  { name: 'fan-out workers (60,000 inserts/s)', cap: 60000,
    load: (g) => base.posts * g * base.followersAvg },
];
for (const growth of [1, 3, 10]) {
  console.log(`growth x${growth}`);
  for (const t of tiers) {
    const util = t.load(growth) / t.cap;
    const flag = util > 1 ? 'OVER' : util > 0.7 ? 'plan now' : 'ok';
    console.log(`  ${t.name.padEnd(44)} ${(util * 100).toFixed(0).padStart(4)}%  ${flag}`);
  }
}
```

```output
growth x1
  feed service (40 instances x 1,000 req/s)      50%  ok
  feed cache (6 nodes x 100k ops/s)              12%  ok
  posts DB replicas (2 x 3,000 reads/s)           3%  ok
  posts DB primary (2,000 writes/s)               9%  ok
  fan-out workers (60,000 inserts/s)             88%  plan now
growth x3
  feed service (40 instances x 1,000 req/s)     150%  OVER
  feed cache (6 nodes x 100k ops/s)              36%  ok
  posts DB replicas (2 x 3,000 reads/s)          10%  ok
  posts DB primary (2,000 writes/s)              26%  ok
  fan-out workers (60,000 inserts/s)            263%  OVER
growth x10
  feed service (40 instances x 1,000 req/s)     500%  OVER
  feed cache (6 nodes x 100k ops/s)             121%  OVER
  posts DB replicas (2 x 3,000 reads/s)          33%  ok
  posts DB primary (2,000 writes/s)              88%  plan now
  fan-out workers (60,000 inserts/s)            875%  OVER
```

Read it as a story. Today, the fan-out workers are already the tightest tier, because their load is posts times followers. At 3x, the feed service and workers are over, but both are **stateless**: you add instances (or let an autoscaler do it) and the problem is gone. At 10x, the stateful tiers appear: the feed cache is over and the posts primary is at 88%. Those are the real scaling decisions, because stateful tiers cannot be fixed by adding identical copies. Notice too what is *not* on the list: thanks to the 99% hit ratio, the replicas are at 33% even at 10x. A design that put the posts database first in its scaling story would be solving the wrong problem.

### Match the lever to the bottleneck

| Bottleneck | Lever | Cost and catch |
|---|---|---|
| Stateless service CPU or concurrency | Add instances behind the load balancer; autoscale on CPU or in-flight requests | Cheap; set a maximum so scale-out does not overwhelm the database behind it |
| Read load on a database | Cache (with a stated hit ratio), CDN for static content, read replicas | Staleness; replica lag; cache invalidation |
| Write load on one database primary | Vertical scaling first, then shard by a high-cardinality key | Sharding makes cross-shard queries and transactions hard; resharding is a project |
| Memory or throughput of a cache | Add shards (consistent hashing keeps most keys in place) | Hot keys still land on one shard |
| Work that fans out | Asynchronous queue with partitioned workers; batching | Delay; per-partition ordering only |
| A single hot key or celebrity | Replicate the key, split it into sub-keys, cache it locally, or switch it to a different strategy (pull instead of push) | Extra complexity for one key; merge logic |
| Storage volume | Object storage; tiering of cold data; retention limits | Slower access to cold tiers |
| Global latency | CDN, regional read replicas, then multi-region writes | Cross-region consistency is hard and expensive; do it last |

**Vertical scaling** (a bigger machine) is underrated in interviews. A single modern database server with plenty of memory and fast SSDs can handle far more than many candidates assume, and it keeps transactions and joins simple. Saying "the primary is at 26% at 3x; I would move to a larger instance at 10x before considering sharding, and shard by author id when a single machine is no longer enough" is a mature answer. The point where sharding becomes necessary depends heavily on hardware, query shapes and data size, so state it as a measured threshold, not a fixed number.

### Sharding the feed cache: what actually happens

At 10x the feed cache needs about twice as many nodes. With keys assigned by **consistent hashing** (each node owns several positions on a hash ring), adding nodes moves only the keys whose positions now fall to the new nodes - roughly the new nodes' share of the ring - instead of reshuffling nearly every key as `hash(key) % N` would. Moved keys miss once and are rebuilt, so add nodes gradually, off-peak, and watch the database load from rebuilds. [[d4-consistent-hashing]] and [[d4-virtual-nodes]] show the mechanism with a simulation.

### Staged evolution

Interviewers like to hear a design evolve rather than leap: **stage 1**, one region, stateless services across three zones, a primary with replicas, cache-aside, async fan-out; **stage 2** (about 3x), autoscaled services and workers, more cache shards, hybrid fan-out for large accounts; **stage 3** (about 10x), a bigger primary or sharded posts by author id, regional read replicas and CDN tuning; **stage 4**, multi-region writes only if latency or regulation requires it. Each stage is triggered by a number crossing a threshold, which links naturally to [[d9-residual-risk]].

### Failure walkthrough: autoscaling crushes the database

1. A traffic spike raises CPU on the feed service; the autoscaler doubles instances from 40 to 80.
2. Each instance has a database connection pool of 50. Connections to the replicas jump from 2,000 to 4,000, past the replicas' connection limit.
3. New connections are refused; requests that miss the cache fail; clients retry; misses rise.
4. The fix is in the design: a **maximum** on autoscaling, a connection pooler in front of the database (such as PgBouncer for PostgreSQL), and sizing pools from what the database can take divided by instances, not a fixed number per instance.

The lesson: scaling one tier moves load onto the next. Every scaling lever must be checked against the tier behind it.

```quiz
Q: A service's 30 stateless instances are at 85% CPU, and its database primary is at 40% of its write capacity. Traffic will double next quarter. What should you do first?
- [ ] Shard the database, since it will be the long-term bottleneck
- [x] Add service instances (with an autoscaling maximum), and check that the database's connection limits and write capacity still fit at double load
- [ ] Add a cache in front of the database for writes
- [ ] Move to a multi-region active-active deployment
> The service is the current bottleneck and it is stateless, so adding instances is the cheapest fix. Doubling traffic puts the primary at about 80% of write capacity - close to a planning threshold, so it is worth watching, but sharding now is premature. Caches help reads, not writes. Multi-region adds large complexity and does not address CPU on the service tier.
```

## Reliability & Failure Handling {#d9-reliability}

**Reliability**, in a design interview, means showing how the architecture meets its stated availability and durability targets: redundancy so a failed part has a replacement, replication and backups so data survives, idempotency so retries are safe, and graceful degradation so a failure costs features rather than the whole product. **Failure handling** is the active side - timeouts, retries, circuit breakers and fallbacks that react when a dependency misbehaves. They belong together because the target (say 99.9%) decides how much of each you need, and the failure-handling patterns are how a redundant system actually uses its redundancy.

### Start from the target

Availability targets translate into downtime you can afford, called the **error budget**:

```js title="availability.js"
// Availability of the "open feed" path, assuming independent failures.
const serial = (...a) => a.reduce((x, y) => x * y, 1);           // all must work
const parallel = (a, n) => 1 - Math.pow(1 - a, n);                // any one of n works
const minutesPer30Days = 30 * 24 * 60;
const show = (label, a) => console.log(
  `${label.padEnd(40)} ${(a * 100).toFixed(4).padStart(8)}%  ` +
  `${(minutesPer30Days * (1 - a)).toFixed(1).padStart(6)} min down / 30 days`);

show('one instance of each tier', serial(0.995, 0.995, 0.999, 0.999));
show('3 instances per stateless tier', serial(parallel(0.995, 3), parallel(0.995, 3), 0.999, 0.999));
show('+ cache and DB with failover replica', serial(parallel(0.995, 3), parallel(0.995, 3),
  parallel(0.999, 2), parallel(0.999, 2)));
show('+ a sync call to a 99.9% third party', serial(parallel(0.995, 3), parallel(0.995, 3),
  parallel(0.999, 2), parallel(0.999, 2), 0.999));

console.log('\nerror budget per 30 days:');
for (const slo of [0.99, 0.999, 0.9995, 0.9999]) {
  console.log(`  ${(slo * 100 + "%").padEnd(7)} -> ${(minutesPer30Days * (1 - slo)).toFixed(1)} minutes`);
}
```

```output
one instance of each tier                 98.8046%   516.4 min down / 30 days
3 instances per stateless tier            99.8001%    86.4 min down / 30 days
+ cache and DB with failover replica      99.9998%     0.1 min down / 30 days
+ a sync call to a 99.9% third party      99.8998%    43.3 min down / 30 days

error budget per 30 days:
  99%     -> 432.0 minutes
  99.9%   -> 43.2 minutes
  99.95%  -> 21.6 minutes
  99.99%  -> 4.3 minutes
```

Four conclusions. **Components in series multiply**: four tiers that are each 99.5-99.9% available give under 99%. **Redundancy in parallel helps enormously** - on paper. The 99.9998% line is far too optimistic because it assumes failures are independent and failover is instant. In reality, failures are **correlated** (a bad deploy hits all three instances; a zone outage takes the primary and its same-zone replica), and failover takes time (a database failover commonly takes tens of seconds to a couple of minutes). Most real downtime comes from changes and correlated faults, not random hardware loss. **One synchronous dependency caps you**: adding a 99.9% third party on the request path drops the whole path to about 99.9%, no matter how redundant everything else is. That is the quantitative argument for making non-essential dependencies asynchronous or giving them fallbacks. Finally, a 99.9% target leaves about **43 minutes a month** (43.2 per 30-day month), which is less than one slow manual recovery - so recovery must be automatic.

### The reliability toolkit, mapped to Snapshot

| Requirement | Mechanism | Snapshot's version |
|---|---|---|
| Survive loss of an instance | Several instances per tier, health checks, load balancer removes failed ones | 3+ instances of every service across 3 zones |
| Survive loss of a zone | Spread every tier across zones with headroom for N-1 | Services in 3 zones; database standby in another zone |
| Never lose a committed post | Synchronous replication to a standby; backups with point-in-time recovery (PITR) | Primary with synchronous standby; continuous WAL archiving; daily snapshot |
| Safe retries | Idempotency keys on writes; idempotent consumers | Client post key; feed append keyed by post id |
| Contain slow dependencies | Timeouts, retries with backoff and jitter, circuit breakers, bulkheads | Notification provider behind a breaker; feed hydration with a 50 ms timeout |
| Degrade, do not die | Fallbacks per feature | Stale feed from cache; placeholder thumbnails; notifications delayed |
| Recover from bad data or deploys | Backups that are restored in tests; canary deploys; feature flags | Monthly restore drill; 1% canary for 30 minutes |

Two distinctions are worth stating aloud. **Availability is not durability**: a system can be up but have lost data (an async replica promoted after a crash), or down but have lost nothing. **Replication is not a backup**: a mistaken `DELETE` replicates to every replica in milliseconds; only a backup or PITR brings it back.

### At-least-once delivery needs idempotent consumers

Queues and logs almost always deliver **at least once**: if a consumer does the work and crashes before acknowledging, the message comes back. Exactly-once *delivery* across a network is not something you can rely on; what you can build is an exactly-once *effect* by making the consumer idempotent ([[d4-delivery-semantics]], [[d4-exactly-once-scope]]).

```js title="idempotent-consumer.js"
// At-least-once delivery: a consumer crashes after doing the work but before
// acknowledging message m3, so the broker delivers m3 again.
const deliveries = ['m1', 'm2', 'm3', 'm3', 'm4'];
function consume(idempotent) {
  const sent = [];             // push notifications actually sent
  const processed = new Set(); // in production: a table with a unique key, written with the effect
  for (const id of deliveries) {
    if (idempotent && processed.has(id)) continue; // seen before: acknowledge, do nothing
    sent.push(id);
    processed.add(id);
  }
  return sent;
}
console.log('naive     :', consume(false).join(' '));
console.log('idempotent:', consume(true).join(' '));
```

```output
naive     : m1 m2 m3 m3 m4
idempotent: m1 m2 m3 m4
```

The naive consumer sends the m3 notification twice. The idempotent one records processed message ids and skips repeats. The subtle part is *where* that record lives: if the effect is a database write, record the id in the same transaction so the two cannot diverge. If the effect is an external call (sending a push notification), there is a window between "sent" and "recorded" where a crash causes a duplicate; you shrink it with a provider-side idempotency key if one exists, or accept rare duplicates for low-stakes effects. A Redis `SET key value NX` with an expiry is a common, cheap dedup record for such cases, but it is a best-effort guard, not a transaction with the effect.

### Tier the reliability

Not every path deserves the same investment. In Snapshot, posting and reading feeds are tier 1; notifications and search are tier 2 (delays acceptable); analytics is tier 3 (can be rebuilt from logs). A payments system would put money movement above everything, with synchronous replication, strict idempotency and reconciliation. Saying which tier each path is in, and spending complexity accordingly, is a strong reliability signal; [[d4-reliability-vs-availability]] and [[d7-high-availability]] go deeper.

### Failure walkthrough: the notification provider goes slow

1. The push provider's latency rises from 80 ms to 20 s. Notification workers have a 2 s timeout, so calls fail after 2 s instead of hanging.
2. Retries with exponential backoff and jitter are attempted up to three times; failures accumulate.
3. A circuit breaker opens after 50% of calls in its window fail. Workers stop calling the provider and **pause consumption** rather than burning messages into the dead-letter queue.
4. Notifications queue up; posting and feeds are unaffected because notifications are asynchronous and in their own worker pool (a bulkhead).
5. When half-open trial calls succeed, consumption resumes and the backlog drains. Messages that fail permanently (invalid device tokens) go to a dead-letter queue for inspection, not endless retry.

```quiz
Q: A team claims their service is 99.99% available because it runs 3 replicas of every component. Which reply is most accurate?
- [ ] Correct: three replicas of a 99.9% component give 99.9999999%
- [x] Only if failures are independent and failover is instant; correlated failures (deploys, zone outages) and failover time usually dominate, so the claim must be measured, not multiplied
- [ ] Replicas reduce availability, because more machines means more failures
- [ ] Availability depends only on the database, so the other replicas do not matter
> The parallel formula assumes independence, which real systems rarely have: one bad config push or one zone outage can take all replicas at once, and every failover has a gap. That is why availability is measured with SLIs rather than computed from component counts. More machines do fail more often individually, but with failover they raise availability, so "replicas reduce availability" is wrong. Every tier on the request path counts, not only the database.
```

## What If This Node or Region Dies? {#d9-failure-handling}

This section is about concrete **failure walkthroughs**: taking one piece of infrastructure - an instance, a cache node, a database primary, a message broker, an availability zone, or a whole region - and narrating, step by step, what happens when it disappears. For each you state four things: **detection** (how and how fast the system notices), **impact** (what users see meanwhile), **recovery time** (how long until normal, the RTO, recovery time objective) and **data loss** (how much committed data can be lost, the RPO, recovery point objective). Interviewers ask "what if this dies?" because a design that works only when everything works is not a design.

### Know your failure domains

A **failure domain** is a set of things that fail together. From small to large: a process, a host, a rack, an **availability zone** (AZ, one or more data centres with independent power and networking, within a region), and a **region** (a geographic area with several zones). Cloud providers design zones within a region to fail independently but sit close enough (single-digit milliseconds apart) for synchronous replication. Regions are far apart, so synchronous replication between them adds tens of milliseconds or more to every write. These two facts drive most multi-AZ and multi-region designs ([[d7-multi-region]], [[d7-rto-rpo]]).

### Walkthroughs by component

**A stateless service instance dies.** Detection: the load balancer's health check fails within a few seconds (for example, two missed checks at 5-second intervals). Impact: requests in flight on that instance fail; clients retry and land elsewhere. Recovery: the orchestrator replaces the instance in a minute or two, but the service is already fine on the others. Data loss: none, because the instance held no state. This is the payoff of stateless design.

**A cache node dies.** Detection: client connection errors, cluster health checks. Impact: keys on that node miss; their load moves to the database. Recovery: a replica is promoted in seconds if configured; otherwise the node restarts empty and warms up. Data loss: none in the database sense - the cache was a copy - but the **load** is real: with six nodes and a 99% hit ratio, losing one node sends about a sixth of reads to the database at once. Protect the database with request coalescing and a cap on concurrent rebuilds ([[d7-cache-failure]]).

**The database primary dies.** Detection: the managed service or a consensus-based failover manager notices missed heartbeats. Impact: writes fail; reads from replicas continue. Recovery: a standby is promoted, typically in tens of seconds to a couple of minutes, and clients reconnect through an updated DNS name or proxy. Data loss: zero for transactions acknowledged under synchronous replication; for asynchronous replication, whatever had not reached the standby. Watch for **split brain** - the old primary coming back and accepting writes - which is prevented by fencing (the old primary is cut off from storage or clients before the new one takes over; see [[d4-split-brain-fencing]]).

**A message broker node dies.** Detection: broker cluster membership. Impact: partitions led by that node pause briefly until a replica becomes leader; producers retry. Data loss: none for messages acknowledged after replication to a quorum of in-sync replicas (in Kafka, `acks=all` with a suitable `min.insync.replicas`); possible for messages acknowledged by the leader alone.

### Losing a zone: is there enough headroom?

A zone outage removes every instance in it at once, so the remaining zones must carry the full load. The program checks Snapshot's feed tier (20,000 req/s, 1,000 req/s per instance).

```js title="zone-loss.js"
// Losing one availability zone: does the rest of the fleet cope?
function zoneLoss(zones, instancesPerZone, peakRps, perInstanceRps) {
  const before = peakRps / (zones * instancesPerZone * perInstanceRps);
  const after = peakRps / ((zones - 1) * instancesPerZone * perInstanceRps);
  console.log(`${zones} zones x ${instancesPerZone}: utilisation ${(before * 100).toFixed(0)}% -> ` +
    `${(after * 100).toFixed(0)}% after losing a zone ${after > 0.85 ? '(overloaded)' : '(ok)'}`);
}
zoneLoss(2, 20, 20000, 1000); // 40 instances, two zones
zoneLoss(3, 14, 20000, 1000); // 42 instances, three zones
zoneLoss(3, 20, 20000, 1000); // 60 instances, three zones

// Region failover with asynchronous replication: writes in the lag window are lost.
const writesPerSec = 175;
for (const lagSec of [0.5, 5, 60]) {
  console.log(`replication lag ${String(lagSec).padStart(4)} s -> up to ` +
    `${Math.round(writesPerSec * lagSec)} committed posts lost at peak (RPO = ${lagSec} s)`);
}
```

```output
2 zones x 20: utilisation 50% -> 100% after losing a zone (overloaded)
3 zones x 14: utilisation 48% -> 71% after losing a zone (ok)
3 zones x 20: utilisation 33% -> 50% after losing a zone (ok)
replication lag  0.5 s -> up to 88 committed posts lost at peak (RPO = 0.5 s)
replication lag    5 s -> up to 875 committed posts lost at peak (RPO = 5 s)
replication lag   60 s -> up to 10500 committed posts lost at peak (RPO = 60 s)
```

With two zones, the same 50% utilisation that looks comfortable becomes 100% after a zone loss - an outage by overload, even though nothing in the surviving zone failed. Three zones with about the same instance count survive at 71%. In general, to survive the loss of one of *z* zones you must run at or below (z-1)/z of capacity, minus a margin: 50% for two zones, about 67% for three. That is why three zones are the common default for tier-1 services.

### Losing a region

The second half of the output is the region question. Most databases replicate **asynchronously** across regions, because waiting for a far-away region on every write is slow. If the primary region is lost, the standby region has everything except the replication lag. At Snapshot's peak write rate, half a second of lag means about 88 posts that users were told were saved could be lost; a minute of lag (possible when replication falls behind under load) means thousands. You can either accept that RPO for posts (and say so), or pay for synchronous cross-region commits on the paths that cannot accept it.

A region failover walkthrough for Snapshot (active-passive, with a warm standby region):

1. **Detect.** Synthetic probes from outside the region fail; the provider's status confirms a regional event. Because failing over has costs (possible data loss, cache warm-up), the decision is usually a human one following a runbook, made within minutes - automatic regional failover is risky because a network partition can make a healthy region look dead.
2. **Fence.** Stop writes to the old region (if any part of it is still reachable) to avoid two primaries.
3. **Promote.** Promote the standby region's database replica to primary. Note the replication position: posts after it are lost or must be reconciled later.
4. **Shift traffic.** Update DNS or the global load balancer to send users to the standby region. DNS caching means some clients take minutes to move; low TTLs and anycast-based global load balancers move faster.
5. **Warm up.** The standby's caches are cold. Expect high database load and slower feeds; scale the standby's service tier up as part of the runbook (a **warm** standby runs at reduced size and must grow).
6. **Recover and fail back** later, deliberately, after reconciling any writes stranded in the old region.

RTO here is perhaps 15-60 minutes depending on how much is automated; RPO is the replication lag at the moment of failure. Active-active multi-region designs shorten RTO to the time to shift traffic, but they force you to handle concurrent writes in two regions, which brings conflict resolution into the data model ([[d7-active-active-passive]], [[d4-conflict-resolution]]).

### Static stability

A design is **statically stable** if it keeps working through a failure without needing to *do* anything new - without launching instances, changing DNS or calling a control plane that might itself be affected. Running with N-1 headroom in every zone is statically stable for a zone loss; relying on the autoscaler to add capacity after the zone is gone is not, because the autoscaler may be slow or impaired during the very event. Prefer static stability for tier-1 paths.

```quiz
Q: Snapshot replicates its posts database asynchronously to a second region with a typical lag of 2 seconds. The primary region is lost at peak (175 posts/s). What should the design promise?
- [ ] No data loss, because there is a replica in another region
- [x] An RPO of a few seconds: up to about 350 recent posts may be lost unless they are reconciled from the old region later
- [ ] An RPO of zero, provided failover happens within 2 seconds
- [ ] Nothing can be said until the incident happens
> With asynchronous replication, whatever had not reached the replica when the region failed is missing: 175 x 2 = 350 posts at peak. How quickly you fail over does not change what was already lost; RPO is set by lag, RTO by the failover procedure. A replica is not a guarantee of zero loss unless writes wait for it. The design should state its RPO in advance - that is the point of the walkthrough.
```

## Consistency & Correctness {#d9-consistency}

**Consistency**, in a design deep dive, is the question "when one client changes something, what can other clients (and the same client) read, and when?" **Correctness** is the related question "which rules must never be broken, even when requests race, retry or arrive out of order?" A strong answer does not pick one label for the whole system. It goes operation by operation: likes may lag, the poster must see their own post, and a username must belong to exactly one person. Then it names the mechanism that delivers each guarantee.

### The levels, in practical terms

| Guarantee | What a reader can see | Typical mechanism | Snapshot example |
|---|---|---|---|
| Strong (linearizable) | Every read reflects the latest completed write, as if there were one copy | Single primary with reads from it; consensus (Raft/Paxos); conditional writes | Claiming a username |
| Read-your-writes | A user always sees their own writes; others may lag | Route the writer's reads to the primary for a while; version tokens | Editing your bio |
| Monotonic reads | A user never sees data go backwards | Pin a user's reads to one replica | Feed does not flicker between old and new |
| Causal | If B depends on A, nobody sees B without A | Track dependencies; per-key ordering | A reply never appears before its comment |
| Eventual | Replicas converge if writes stop; reads may be stale meanwhile | Asynchronous replication, caches with TTL, derived stores | Like counts, search index, follower feeds |

[[d4-consistency]], [[d4-linearizability-serializability]] and [[d4-session-guarantees]] define these precisely. A note on terms that are often blurred: a Kafka-style log gives a total order **per partition**, which is a useful ordering guarantee for events with the same key, but it is not the same as the formal "sequential consistency" model, and it says nothing about order across partitions.

### Caches and replicas are consistency decisions

Every copy you add is a place where a read can be stale. A cache entry with a 60-second TTL is a promise that readers may be up to 60 seconds behind (plus however long invalidation takes). A read replica is behind by its replication lag. When you add a cache or a replica in your HLA, you have chosen eventual consistency for whatever reads go through it - so say so, and say why that is acceptable for that data.

### Read-your-writes in practice

The most common staleness complaint is a user who changes something and immediately sees the old value. The program simulates a bio edit with a replica that applies changes 300 ms after the primary, and a simple rule: for 1 second after a user's own write (longer than the worst expected lag), read that user's data from the primary.

```js title="consistency.js"
// 1. Read-your-writes: a user edits their bio, then reloads the profile.
//    The replica applies changes 300 ms after the primary.
const lagMs = 300;
const primary = { bio: 'old' }, replicaLog = [];
function write(t, bio) { primary.bio = bio; replicaLog.push({ visibleAt: t + lagMs, bio }); }
function readReplica(t) {
  let bio = 'old';
  for (const e of replicaLog) if (e.visibleAt <= t) bio = e.bio;
  return bio;
}
const lastWriteAt = new Map(); // user -> time of their last write (e.g. kept in a cookie)
function readProfile(user, t, rule) {
  const recent = t - (lastWriteAt.get(user) ?? -Infinity) < 1000; // 1 s > worst expected lag
  return rule && recent ? primary.bio + ' (primary)' : readReplica(t) + ' (replica)';
}
write(0, 'new'); lastWriteAt.set('ana', 0);
for (const t of [50, 400]) {
  console.log(`t=${String(t).padStart(3)}ms  always replica: ${readProfile('ana', t, false).padEnd(14)}` +
    `  RYW rule: ${readProfile('ana', t, true)}`);
}

// 2. Claiming a unique username: check-then-insert vs a unique constraint.
function claim(useConstraint) {
  const taken = new Set();
  const results = [];
  // Both requests check before either inserts: the race window.
  const checks = ['ana', 'ana'].map(() => !taken.has('ana'));
  for (const [i, free] of checks.entries()) {
    if (useConstraint) {
      // The database decides atomically at insert time.
      if (taken.has('ana')) { results.push(`req${i + 1}: rejected`); continue; }
    } else if (!free) { results.push(`req${i + 1}: rejected`); continue; }
    taken.add('ana');
    results.push(`req${i + 1}: got it`);
  }
  return results.join(', ');
}
console.log('check then insert :', claim(false));
console.log('unique constraint :', claim(true));
```

```output
t= 50ms  always replica: old (replica)   RYW rule: new (primary)
t=400ms  always replica: new (replica)   RYW rule: new (primary)
check then insert : req1: got it, req2: got it
unique constraint : req1: got it, req2: rejected
```

The read-your-writes rule fixes the 50 ms read, when the replica still shows the old bio. Only the writer's reads are sent to the primary, and only briefly, so the primary's extra load is small. Variants of the same idea: store the write's log position (a version token) in the client's session and read from any replica that has caught up to it; or pin the user to the primary region after a write in a multi-region setup ([[d5-read-after-write]]).

### Enforce invariants where the data lives

The second half of the program shows the classic race. Two requests both check "is `ana` free?", both see yes, and both insert. Application-level check-then-act cannot be made safe by being careful, because the gap between check and act is where the other request runs. The fix is to let the database decide atomically: a **unique constraint** (the second insert fails), a **conditional update** (`UPDATE seats SET holder = ? WHERE id = ? AND holder IS NULL`, then check the affected row count), **optimistic concurrency** with a version column (`... WHERE id = ? AND version = ?`), or a row lock (`SELECT ... FOR UPDATE`) inside a transaction. These are cheap, local to one row, and correct. Distributed locks in a cache are a weaker substitute: a lock holder can pause (garbage collection, network delay) past its lease and act after the lock has passed to someone else, unless the protected resource checks a fencing token.

### Correctness across services

When an operation spans services or stores - reserve a seat, charge a card, issue a ticket - a single database transaction is no longer available. The options are a **saga** (a sequence of local transactions with compensating actions on failure, [[d4-saga]]), the **outbox** for reliable events ([[d4-outbox-cdc]]), and **idempotency** on every step. Two-phase commit exists but is rarely the right answer across independent services because a stalled coordinator blocks participants ([[d4-2pc]]). Correctness then also needs **reconciliation**: a periodic job that compares the stores and repairs or flags mismatches, because no protocol removes every edge case.

### Failure walkthrough: replica lag spikes

1. A large batch update makes a replica fall 30 seconds behind.
2. Feed hydration reads from that replica: users see captions edited in the last 30 seconds in their old form, and newly created posts missing from hydration (the feed cache has the id, the replica does not have the row yet).
3. The feed service treats "id in feed but row missing" as "skip for now" rather than an error, so feeds stay usable.
4. A replica-lag metric crosses its threshold (say 5 s); the load balancer for replica reads stops sending traffic to that replica until it catches up. The writer's own reads go to the primary throughout, so nobody sees their own changes vanish.

```quiz
Q: A flash sale sells 100 units. The service checks stock with a read from a replica, and if stock is positive it inserts an order and decrements stock on the primary. During the sale, 140 orders succeed. What is the best fix?
- [ ] Shorten the cache TTL on the stock count to one second
- [ ] Read stock from the primary instead of the replica, keeping the same check-then-decrement logic
- [x] Decrement atomically with a condition, e.g. `UPDATE stock SET n = n - 1 WHERE sku = ? AND n > 0`, and create the order only if a row was updated
- [ ] Make the stock count eventually consistent and refund the extra buyers
> The oversell comes from a race between check and act, and replica lag widens it. Reading the primary narrows the window but does not close it: two requests can still both read 1 and both decrement. A conditional update lets the database decide atomically, so exactly 100 succeed. Shorter TTLs reduce staleness but not the race. Refunding is a business fallback, not a correctness mechanism.
```

## Security & Privacy {#d9-security}

**Security**, in a design deep dive, means showing who can do what in your system and how that is enforced at every layer: **authentication** (proving who the caller is), **authorisation** (checking that this caller may do this action on this resource), protection of data **in transit** and **at rest**, **isolation** between users or tenants, defence against **abuse**, and the handling of **secrets**. **Privacy** adds what data you collect, who can see it, how long you keep it and how you delete it. Interviewers expect the depth to match the system: a public pastebin needs abuse controls and little else; a healthcare portal needs nearly everything on this page.

### The layers on a request path

```mermaid title="Security controls along Snapshot's request path"
flowchart LR
  C["Client"] -->|"TLS"| E["Edge: WAF, DDoS protection"]
  E --> G["Gateway: authenticate token, rate limit"]
  G -->|"mTLS, user id in signed token"| S["Service: authorise action on resource"]
  S --> D[("Data: encrypted at rest, per-tenant keys where needed")]
  S -.->|"audit event"| A[["Audit log"]]
```

Notice that authorisation sits in the service, not only at the gateway. The gateway can establish *who* the caller is, but only the service that owns the data knows *whose* post this is. Notice also the audit arrow: sensitive actions leave a record that the service itself cannot quietly edit.

### Authentication and authorisation

**Authentication** in most modern designs uses an identity provider issuing tokens through OAuth 2.0 and OpenID Connect. A common pattern is a short-lived signed **access token** (for example, a JWT valid for 5-15 minutes) that services can verify without a database call, plus a longer-lived **refresh token** stored server-side so it can be revoked. The trade-off: self-contained tokens are fast and scale well, but cannot be revoked before they expire, so keep them short-lived; server-side sessions are instantly revocable but need a lookup per request ([[d6-authentication]]).

**Authorisation** is checking the action against the resource. Role-based access control (RBAC) answers "may an admin delete posts?"; ownership or relationship checks answer "is this user the author of post p2?". The most common real vulnerability here is called broken object-level authorisation: the service checks that the token is valid but not that the resource belongs to the caller.

### Isolation: never let one user's data reach another

The program below shows two classic leaks: a shared cache keyed only by URL path, and a delete endpoint that authenticates but does not authorise.

```js title="security.js"
// A shared cache keyed only by URL path leaks one user's private page to another.
function makeServer(cacheKey) {
  const cache = new Map();
  return (req) => {
    const key = cacheKey(req);
    if (cache.has(key)) return cache.get(key) + '  [cache]';
    const body = `drafts of ${req.user}`; // private, per-user content
    cache.set(key, body);
    return body + '  [origin]';
  };
}
const badKey = (req) => req.path;
const goodKey = (req) => `${req.tenant}:${req.user}:${req.path}`;
for (const [name, key] of [['key = path', badKey], ['key = tenant:user:path', goodKey]]) {
  const handle = makeServer(key);
  console.log(name);
  console.log('  ana  ->', handle({ tenant: 't1', user: 'ana', path: '/me/drafts' }));
  console.log('  ben  ->', handle({ tenant: 't1', user: 'ben', path: '/me/drafts' }));
}

// Authorisation must check the resource's owner, not just that a token is valid.
const posts = { p1: { owner: 'ana' }, p2: { owner: 'ben' } };
function deletePost(user, id, checkOwner) {
  if (!user) return '401 not authenticated';
  if (checkOwner && posts[id].owner !== user) return '403 not your post';
  return `204 deleted ${id}`;
}
console.log('authn only :', deletePost('ana', 'p2', false));
console.log('authn+authz:', deletePost('ana', 'p2', true));
```

```output
key = path
  ana  -> drafts of ana  [origin]
  ben  -> drafts of ana  [cache]
key = tenant:user:path
  ana  -> drafts of ana  [origin]
  ben  -> drafts of ben  [origin]
authn only : 204 deleted p2
authn+authz: 403 not your post
```

Ben is shown Ana's drafts because `/me/drafts` is the same path for both. The same bug happens at the CDN when a personalised response is cached without `Cache-Control: private` (or `no-store`), and in multi-tenant SaaS when a cache key or query omits the tenant id. The rules: personalised responses are never cached in shared caches unless the key includes the identity; every query in a multi-tenant store includes the tenant id (optionally enforced by the database, as with PostgreSQL row-level security); and every mutating endpoint checks ownership.

### Protecting data

- **In transit:** TLS everywhere, including between internal services (mutual TLS, often provided by a service mesh), because "inside the network" is not a security boundary ([[d7-zero-trust]]). TLS 1.3 (RFC 8446) is current; HSTS tells browsers to refuse plain HTTP.
- **At rest:** disk or storage encryption is standard on managed services; sensitive fields (government ids, health data) may also get application-level encryption with keys held in a key management service (KMS), usually via **envelope encryption** (data encrypted with a data key, which is itself encrypted by a master key in the KMS). See [[d7-encryption-key-management]].
- **Secrets:** API keys and database passwords live in a secrets manager, injected at runtime and rotated, never in code or images.
- **Logs:** personal data stays out of logs, or is masked. Logs are copied to many places and kept for a long time, which makes them a common source of leaks.

### Abuse and privacy

Rate limits on login, signup, password reset and expensive endpoints stop credential stuffing and scraping ([[d6-rate-limiting]]). Uploads need size and type checks and, for a photo app, malware and content moderation scanning before thumbnails are shared. On privacy, laws such as the EU's GDPR give users a right to have their data erased; your design needs a deletion pipeline that reaches every copy - primary, replicas, caches, search index, analytics, backups (often handled by expiring backups on a schedule, or by crypto-shredding, which deletes a per-user key so that encrypted copies become unreadable). Data residency rules may require that some users' data stay in a region ([[d7-data-residency]], [[d7-privacy-deletion]]).

| Control | Protects against | Cost | Choose it when... |
|---|---|---|---|
| Short-lived JWT access tokens | Token theft impact, database load per request | Cannot revoke mid-life | Most APIs, with refresh tokens kept server-side |
| Server-side sessions | Need for instant revocation | Lookup per request | Admin consoles, banking |
| mTLS between services | Spoofed internal callers, sniffing | Certificate management (a mesh automates it) | Any multi-service system holding user data |
| Field-level encryption | Exposure of a database dump or a curious operator | Cannot query or index encrypted fields easily | Highly sensitive fields only |
| Row-level security per tenant | A missing `tenant_id` filter in code | Policy management, some query overhead | Shared-schema multi-tenant SaaS |

### Failure walkthrough: a leaked access token

1. An attacker obtains Ana's access token from a compromised browser extension.
2. They can act as Ana until the token expires - 10 minutes, because it is short-lived. They cannot refresh it without the refresh token, which is bound to her device and stored server-side.
3. Anomaly detection notices requests for Ana's account from a new country; the refresh token is revoked and Ana is asked to sign in again.
4. Audit logs show exactly which actions were taken with the token, so damage can be assessed and reversed. Without short expiry, server-side refresh tokens and audit logs, each of these steps would be impossible or slow.

[[d7-threat-modeling]] shows how to find such scenarios systematically.

```quiz
Q: A SaaS product serves dashboards at `/api/dashboard` for many companies. Responses are cached at the CDN for 60 seconds to cut origin load. What is the main risk, and the fix?
- [ ] The cache will be stale for 60 seconds; reduce the TTL to 5 seconds
- [x] One tenant can receive another tenant's cached dashboard; mark responses private or include the tenant and user identity in the cache key, and authorise at the origin
- [ ] The CDN will be overloaded; add more edge locations
- [ ] Dashboards should be served over plain HTTP so the CDN can inspect them
> The path is the same for every tenant, so a shared cache keyed by path returns whoever loaded it first. Shortening the TTL makes the leak briefer, not absent. The fix is `Cache-Control: private` (or no shared caching) or a cache key that includes identity, and the origin must still authorise each request. CDN capacity is not the issue, and plain HTTP would make things worse.
```

## Observability & Operations {#d9-observability}

**Observability** is the ability to understand what a running system is doing - and why - from the signals it emits: **metrics** (numbers over time), **logs** (records of events) and **traces** (the path and timing of one request across services). **Operations** covers what the team does with those signals: service level objectives that define "working", alerts that page someone when users are affected, dashboards per user journey, and runbooks for known failures. In a deep dive, observability is how you prove the other five angles: the bottleneck you predicted, the reliability you promised and the consistency lag you accepted are all things you must be able to *measure*.

### What to measure

Three well-known checklists cover most needs. **RED** (rate, errors, duration) describes request-driven services from the caller's point of view. **USE** (utilisation, saturation, errors) describes resources such as CPU, disks, connection pools and queues. Google's **four golden signals** (latency, traffic, errors, saturation) combine the two ([[d7-golden-signals]]). For asynchronous parts, add **consumer lag** - how far behind the newest message the consumer is, ideally as the age of the oldest unprocessed message - because a queue can be error-free while falling hours behind.

For Snapshot, a minimal set: feed `GET` rate, error ratio and p50/p99 latency; post `POST` success ratio; feed-cache hit ratio; replica lag; fan-out consumer lag and time from commit to last follower insert; database connection pool saturation; notification breaker state.

### From signals to SLOs to pages

A **service level indicator** (SLI) is a measured ratio, such as "fraction of feed requests that return successfully in under 200 ms". A **service level objective** (SLO) is the target for it, say 99.9% over 30 days, which leaves an **error budget** of 0.1% of requests. Rather than paging on CPU above 80% (which often harms nobody), mature teams page on the **burn rate** - how fast the error budget is being consumed. A burn rate of 1 spends exactly the whole budget in 30 days; a burn rate of 14.4 sustained for one hour spends 2% of it, which is worth waking someone for. Checking a long and a short window together catches real incidents quickly and stops paging soon after recovery. This multi-window, multi-burn-rate approach is described in Google's SRE workbook ([[d7-error-budgets]]).

```js title="burn-rate.js"
// RED metrics for one minute of feed requests, then an SLO burn-rate check.
function rng(seed) {
  return () => {
    seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const rand = rng(7);
// 60 s at 200 req/s on one instance; 2% of calls hit a slow, failing dependency.
const requests = [];
for (let i = 0; i < 12000; i++) {
  const bad = rand() < 0.02;
  requests.push({ ms: bad ? 400 + rand() * 600 : 5 + rand() * 30, status: bad && rand() < 0.5 ? 503 : 200 });
}
const rate = requests.length / 60;
const errors = requests.filter((r) => r.status >= 500).length / requests.length;
const sorted = requests.map((r) => r.ms).sort((a, b) => a - b);
const p = (q) => sorted[Math.floor(q * sorted.length)].toFixed(0);
console.log(`Rate ${rate} req/s | Errors ${(errors * 100).toFixed(2)}% | Duration p50 ${p(0.5)} ms, p99 ${p(0.99)} ms`);

// SLO: 99.9% of requests succeed over 30 days -> error budget 0.1%.
// Burn rate = observed error ratio / budgeted error ratio (1x spends the budget in exactly 30 days).
const budget = 0.001;
// Error ratios measured over several windows (the last minute is the one computed above;
// the longer windows are assumed values for this incident, which began about 4 hours ago).
const ratio = { '5m': errors, '30m': 0.0105, '1h': 0.0102, '6h': 0.0071 };
const rules = [
  // long window, short window, threshold, share of the 30-day budget spent in the long window
  { long: '1h', short: '5m', threshold: 14.4, spends: '2%' },
  { long: '6h', short: '30m', threshold: 6, spends: '5%' },
];
for (const r of rules) {
  const bl = ratio[r.long] / budget, bs = ratio[r.short] / budget;
  const fire = bl > r.threshold && bs > r.threshold;
  console.log(`${r.long}/${r.short} rule (> ${r.threshold}x, ${r.spends} of budget): ` +
    `burn ${bl.toFixed(1)}x / ${bs.toFixed(1)}x -> ${fire ? 'PAGE' : 'no page'}`);
}
const hoursToEmpty = (30 * 24) / (ratio['1h'] / budget);
console.log(`at the 1 h pace the whole 30-day budget lasts ${hoursToEmpty.toFixed(0)} hours`);
```

```output
Rate 200 req/s | Errors 1.10% | Duration p50 20 ms, p99 727 ms
1h/5m rule (> 14.4x, 2% of budget): burn 10.2x / 11.0x -> no page
6h/30m rule (> 6x, 5% of budget): burn 7.1x / 10.5x -> PAGE
at the 1 h pace the whole 30-day budget lasts 71 hours
```

The first line is RED for one minute: 200 requests per second, 1.1% errors, a median of 20 ms but a p99 of 727 ms - the median alone would hide the problem entirely. The burn-rate lines show why two rules exist. The incident burns budget at about 10x: not fast enough for the "page within minutes" rule (14.4x), but fast enough for the six-hour rule (6x), which pages because the budget would otherwise be gone in about three days. A CPU alert would probably not have fired at all, since only 2% of requests touch the slow dependency.

### Traces, logs and correlation

When the p99 rises, metrics tell you *that* it rose; a **distributed trace** tells you *where*. Each service creates spans (timed operations) and passes a trace id to the next hop in a header - the W3C Trace Context `traceparent` header is the standard, and OpenTelemetry is the common vendor-neutral way to produce traces, metrics and logs. Logs should be **structured** (key-value or JSON) and carry the same trace id, so one request can be followed across services. Asynchronous hops need the trace context copied into message headers, or the trail ends at the queue.

At Snapshot's 20,000 requests per second, tracing every request is expensive. **Head sampling** keeps a fixed fraction (say 1%) decided at the start; **tail sampling** decides after the request finishes and can keep all slow or failed requests plus a small sample of the rest, which is far more useful for debugging and costs more to run. Watch **metric cardinality** too: a metric labelled with user id has 50 million series and will overwhelm most metrics systems; keep user-level detail in logs and traces.

| Signal | Answers | Cost driver | Keep it useful by... |
|---|---|---|---|
| Metrics | Is it healthy? How much? Trends | Number of distinct label combinations | Low-cardinality labels; RED/USE per service |
| Logs | What exactly happened to this request? | Volume x retention | Structured fields, trace ids, sampling of info-level logs, no personal data |
| Traces | Where did the time go across services? | Sample rate | Propagation everywhere, including queues; tail sampling for errors |
| SLO dashboards and burn alerts | Are users affected, and how badly? | Little | One per user journey, tied to the stated NFRs |

### Operations that close the loop

Every alert should link to a **runbook** saying what to check and what to do. Deploys should be **canaried** (a small share of traffic first, compared on the same SLIs) and rolled back automatically when they burn budget. **Game days** deliberately cause failures - kill a cache node, fail over the database - to prove the walkthroughs in this lesson are true. And an **error budget policy** says what happens when the budget is spent: typically, risky launches pause until reliability work restores it ([[d7-production-readiness]]).

### Failure walkthrough: a silent consumer

1. A bug makes fan-out workers skip posts with emoji captions. No errors are logged; the workers acknowledge and move on.
2. RED metrics on the workers look perfect. CPU is normal. Consumer lag is zero.
3. The SLI "time from post commit to appearing in a sample follower's feed" is measured by a **synthetic probe**: a test account posts every minute and a follower account checks its feed. When the probe posts an emoji caption, the check fails, and the end-to-end SLI drops.
4. The alert fires; the trace for the probe's post shows the worker span ending without a feed write; the bug is found in minutes rather than from user complaints days later.

The lesson: per-component metrics cannot see a correctness failure that every component considers success. Measure the user journey end to end as well.

```quiz
Q: Which alert best matches "page a human only when users are being hurt"?
- [ ] CPU above 80% on any feed-service instance for 5 minutes
- [ ] Any single 500 error on the post endpoint
- [x] The feed SLI's error budget burning faster than 14.4x over both the last hour and the last 5 minutes
- [ ] Database disk usage above 60%
> Burn-rate alerts are tied to the user-facing objective and fire in proportion to impact; the two-window check makes them both fast and quick to clear. High CPU may harm nobody, a single error is normal at scale, and disk usage is a capacity warning that should open a ticket, not wake someone up - though it deserves its own non-paging alert.
```

## Putting the angles together: one deep dive, six lenses

In an interview you rarely do six separate dives. You do one or two, and run each through the lenses. A compressed example on Snapshot's feed cache:

- **Scaling:** 20,000 reads plus 52,000 inserts per second at peak; 6 shards today, about 12 at 10x; consistent hashing to add shards with limited key movement; hot celebrity feeds are not an issue because celebrity posts are pulled, not pushed.
- **Reliability:** each shard has a replica in another zone with automatic promotion; the cache is a derived store, so it can be rebuilt from posts and follows.
- **Node and region loss:** a lost shard sends one-sixth of reads to the rebuild path, bounded by coalescing and a rebuild concurrency cap; in a region failover the standby's cache starts cold and the runbook scales up rebuild capacity.
- **Consistency:** eventual - feeds may be seconds behind; the poster's own posts are merged from the primary; feed entries keyed by post id make duplicate fan-out harmless.
- **Security:** feed keys are per user and never served from a shared HTTP cache; private accounts' posts are filtered by the follow relationship at fan-out and rechecked at hydration.
- **Observability:** hit ratio, per-shard ops/s and memory, rebuild rate, commit-to-feed latency SLI, and a synthetic follower probe.

That paragraph-length answer, given in two or three minutes with the numbers, is what a strong deep dive sounds like.

## In real systems

Production design reviews are structured the same way, often with literal headings for each angle. Many companies' design-doc templates have sections for scalability, availability, security and privacy review, and observability, and a launch is blocked until each has an owner and an answer. A **production readiness review** before launch checks that SLOs, dashboards, alerts, runbooks, load tests and failover drills exist.

The order in which teams invest is also telling. Early on, they scale vertically and rely on managed databases' multi-zone failover; they add caches when the data tier is measured to be the bottleneck; they shard when a single primary is measured to be insufficient; they go multi-region when latency for distant users or regulation demands it. Security and observability are not stages; they are present from the first version, because retrofitting authorisation checks or trace propagation into a large system is far more expensive than building them in.

## Trade-offs and alternatives

| Decision | Option A | Option B | Latency | Consistency | Cost and complexity | Failure behaviour | Choose A when... |
|---|---|---|---|---|---|---|---|
| Scale a database | Vertical (bigger primary) | Shard | Same | Keeps transactions and joins | A is cheap to operate; B is a long project | A has one big failure domain; B limits blast radius | Load fits one machine with headroom |
| Replication to standby | Synchronous | Asynchronous | A adds a round trip per commit | A: zero RPO | A: needs nearby standby | A: writes stall if standby is slow | Data loss is unacceptable and standby is in-region |
| Multi-region | Active-passive | Active-active | B serves users nearer | A: single writer, simple | B needs conflict handling | A: RTO of a failover; B: shift traffic | Regional failover in minutes-to-an-hour is acceptable |
| Delivery semantics | At-least-once + idempotency | Attempted exactly-once delivery | Similar | Both give one effect if done right | A is simpler and portable | A duplicates are harmless by design | Almost always |
| Access tokens | Short-lived JWT | Server-side session | A avoids a lookup | - | B needs a fast session store | A cannot be revoked mid-life | High-traffic APIs with refresh tokens |
| Trace sampling | Head sampling | Tail sampling | - | - | B needs a buffering collector | B keeps the interesting traces | Budget is tight and traffic is uniform |

## Common mistakes

- **Diving on the wrong component.** Spending ten minutes on the CDN when the problem's difficulty is in the booking logic. Fix: pick by critical path, nearest limit and hardest invariant, and offer the choice.
- **Scaling without a bottleneck.** "We shard, add Kafka and go multi-region" with no number pointing at any of them. Fix: compute utilisation per tier and scale the one that is over.
- **Forgetting that scaling moves load.** Autoscaling a service until the database runs out of connections. Fix: cap scale-out; use connection poolers; check the tier behind.
- **Multiplying nines without caveats.** Claiming 99.999% from replica counts. Fix: name correlated failures and failover time; measure with SLIs.
- **"We have replicas" as a backup strategy.** Fix: backups plus point-in-time recovery, restored regularly in tests.
- **Retries without idempotency.** Duplicate posts, charges or notifications. Fix: idempotency keys stored with the effect; idempotent consumers.
- **Region failover with no RPO.** Fix: state replication mode and lag, and therefore how much data a regional loss can cost.
- **One consistency label for the whole system.** Fix: decide per operation, and name the mechanism.
- **Check-then-act in application code.** Oversells and duplicate usernames. Fix: unique constraints, conditional updates, version columns.
- **Authorisation only at the gateway.** Fix: the owning service checks ownership on every resource.
- **Caching personalised responses in shared caches.** Fix: identity in the key or `Cache-Control: private`.
- **Alerting on causes instead of symptoms.** Pages for CPU, silence for user-facing errors. Fix: SLO burn-rate paging, cause metrics on dashboards.

## Interview perspective

Deep dives are where interviewers separate levels. A mid-level candidate can describe a cache; a senior candidate can say what its hit ratio does to the database, what happens when a node dies, how stale the data may be, who may read it and how they would know it is healthy. The interviewer is probing whether you have operated systems, not only drawn them.

> [!INTERVIEW] What a strong deep-dive answer sounds like
> "The hardest part here is fan-out, so let me go there. Peak is about 175 posts a second, average 300 followers, so around 52,000 feed inserts a second - our workers are already at 88% of what we provisioned, so that's the first thing to scale, and it's easy because they're stateless and partitioned by author id. The real risk is a 50-million-follower account: pushing that is 50 million inserts for one post, so above 100,000 followers we switch to pull and merge at read time. Deliveries are at-least-once, so the append is keyed by post id and a redelivery is a no-op. If a cache shard dies, its users fall back to rebuilding from posts with coalescing and a concurrency cap, so the database sees a bounded spike. Feeds are eventually consistent, a few seconds; the poster's own posts are merged from the primary. And I'd watch consumer lag and a commit-to-feed latency SLI with a synthetic follower."

Questions to expect, and what a strong answer covers:

- **"What breaks first at 10x?"** Per-tier utilisation from your numbers; the stateful tier that crosses the line; the lever and its catch.
- **"How do you get to 99.9%? 99.99%?"** Error budget in minutes; multi-zone with N-1 headroom; automated failover; idempotent retries; removing synchronous dependencies; the difference between computed and measured availability.
- **"What if this node, zone or region dies?"** Detection, impact, RTO, RPO, and the mitigation already on the diagram.
- **"Can a user see stale data here? Can two users get the same X?"** Per-operation consistency; read-your-writes; database-enforced invariants.
- **"How is this secured?"** Authentication, object-level authorisation, tenant isolation, encryption, secrets, abuse limits, deletion.
- **"How would you know it's broken?"** SLIs per journey, burn-rate alerts, traces through queues, synthetic probes.

Follow-ups interviewers push on: "Your failover took two minutes - what did users see?", "The replica you promoted was 10 seconds behind - what happened to those writes?", "Your rate limiter's cache is down - fail open or closed?" (usually open for ordinary traffic to protect availability, closed for sensitive endpoints such as login; see [[d10-rate-limit-fail-open]]), "Your alert didn't fire for a bug that dropped 3% of posts - why?" (component metrics cannot see silent correctness failures; measure end to end).

Mistakes that cost candidates: going wide instead of deep ("we'd also add a search service, and analytics, and..."), giving mechanisms with no numbers, ignoring failure entirely until asked, and answering security with "we use HTTPS".

## Practice

### Easy: name the RTO and RPO

For each setup, state the RTO and RPO you would expect and why. (a) A PostgreSQL primary with a synchronous standby in another zone and automatic failover. (b) The same database with only nightly backups, restored manually. (c) A cross-region asynchronous replica with typical lag of 1 s, promoted manually by an on-call engineer following a runbook.

> [!HINT] Hint
> RPO is about what the surviving copy already has; RTO is about how long it takes to start serving from it.

> [!HINT] Solution
> (a) RPO zero for acknowledged transactions, because each commit waited for the standby; RTO roughly tens of seconds to a couple of minutes for detection, promotion and client reconnection. (b) RPO up to 24 hours - everything since the last backup - unless write-ahead logs are archived for point-in-time recovery, which would bring it down to minutes; RTO of hours, since a large restore and manual steps take time. (c) RPO about the lag at failure, typically around 1 s but larger if replication had fallen behind; RTO of perhaps 15-60 minutes, dominated by the human decision, DNS or traffic shift and cache warm-up.

### Medium: size the notification pipeline

A notification system must deliver 1 million push notifications per minute at peak. Each call to the push provider takes about 50 ms, and the provider allows at most 20,000 requests per second from your account. Workers consume from a partitioned queue. Estimate the concurrency you need, decide the number of partitions, and describe how duplicates and provider outages are handled.

> [!HINT] Hint
> Convert to per second, then use Little's law: concurrency = throughput x time per call. Check the provider's limit.

> [!HINT] Solution
> **Rate:** 1,000,000 / 60 = about 16,700 calls/s - under the provider's 20,000/s limit, but only with about 17% headroom, so add a client-side rate limiter at around 18,000/s and alert as peak approaches the cap. **Concurrency:** 16,700 x 0.05 s = about 835 calls in flight. With async I/O, a worker process might hold 100 concurrent calls, so about 9 processes; round up to 12 for headroom and for losing a zone (four per zone across three zones). **Partitions:** enough to spread across workers and allow growth, say 24 or 48, keyed by user id so one user's notifications stay in order. **Duplicates:** at-least-once delivery, so each notification carries an id; the worker records sent ids (for example with a short-lived `SET NX` entry) and skips repeats; rare duplicates remain possible if a worker crashes between sending and recording, which is acceptable for notifications. **Outages:** 2 s timeout, three retries with backoff and jitter, then a circuit breaker that pauses consumption so the queue absorbs the backlog; permanently failing messages (invalid tokens) go to a dead-letter queue. **Observability:** send rate versus provider cap, error ratio, consumer lag, breaker state. See [[d10-notification-system]].

### Hard: deep dive on seat holds for a ticketing flash sale

A concert has 50,000 seats. At sale start, 2 million users arrive within 5 minutes; about 400,000 will try to select seats. Users must not be able to buy the same seat twice, a selected seat is held for 10 minutes while the user pays, and unpaid holds must return to sale. Run a full deep dive: numbers, options, mechanism, consistency, failure walkthroughs (database primary failure; payment provider slow; a user's payment succeeds after the hold expired), security and abuse, and observability.

> [!HINT] Hint
> Separate admission (protecting the system from 2 million arrivals) from the seat hold itself (a contended write on 50,000 rows). Make the hold a conditional write with an expiry.

> [!HINT] Solution
> **Numbers.** 2 M arrivals in 300 s is about 6,700 per second on the landing page, mostly cacheable. 400,000 seat attempts over the first few minutes is roughly 1,000-2,000 per second against 50,000 rows - a modest rate for a database, but intensely contended on the best seats.
>
> **Options.** (1) A distributed lock per seat in a cache plus a database write - two systems to keep consistent. (2) A conditional update in the database - one atomic step. (3) A virtual waiting room that admits users in batches, combined with (2). Choose (3) plus (2): the waiting room protects everything behind it, and the database enforces the invariant.
>
> **Mechanism.** Admitted users get a signed admission token. A hold is `UPDATE seats SET holder = :user, hold_until = now() + interval '10 minutes', version = version + 1 WHERE seat_id = :id AND (holder IS NULL OR hold_until < now())`; one row updated means success, zero means taken. Seat maps are served from a cache refreshed every second or two (eventual - a seat may look free and fail to hold, which the UI handles). Payment carries an idempotency key; on success, `UPDATE seats SET status = 'sold' WHERE seat_id = :id AND holder = :user AND hold_until > now()` in the same transaction as the order and an outbox event.
>
> **Consistency.** Strong for holds and sales (a single primary, conditional writes); eventual for the seat map and for "sold out" banners.
>
> **Failure walkthroughs.** *Primary fails:* holds and purchases fail for about a minute during promotion to the synchronous standby; zero committed holds are lost; clients retry with idempotency keys; the waiting room pauses admission until writes recover. *Payment provider slow:* a 3 s timeout, a breaker, and a pending-payment state; hold expiry is extended once for users whose payment is in flight, so a slow provider does not turn into lost sales. *Payment succeeds after hold expiry:* the conditional sale update affects zero rows; if the seat is still free, re-hold and sell; if someone else holds it, refund automatically and notify the user - a reconciliation job checks every payment against an order.
>
> **Security and abuse.** Admission tokens are signed and single-use; per-account and per-device hold limits (for example 6 seats); bot detection at the waiting room; holds require a verified account.
>
> **Observability.** Holds attempted, succeeded and conflicted per second; hold-to-sale conversion; expired-hold returns; payment latency and breaker state; waiting-room admission rate; alerts on the sale-success SLI burn rate. See [[d10-ticket-booking]] and [[d10-ticket-holds-locks]].

## Quick revision {#quick-revision}

- Pick a deep dive by: on a critical path, nearest its limit, hardest invariant, the mechanism that defines the problem. Offer the choice.
- Run every dive in order: problem with numbers, options, mechanism, failures, scale, observability.
- Scaling: compute utilisation per tier as load grows; scale the tier that crosses ~70%. Stateless tiers scale by adding instances; stateful ones need vertical scaling, sharding or re-partitioning. Scaling one tier moves load to the next - cap autoscaling, pool connections.
- Levers: cache/CDN/replicas for reads; vertical then shard for writes; queues for fan-out; special handling for hot keys; multi-region last.
- Availability: serial components multiply; parallel redundancy helps only if failures are independent and failover is fast. 99.9% = 43.2 min per 30 days; 99.99% = 4.3 min.
- Availability is not durability; replication is not backup. At-least-once delivery plus idempotent consumers gives one effect per message.
- Failure walkthrough = detection, impact, RTO, RPO. Instance: none lost. Cache node: load spike to DB. Primary: failover in tens of seconds to minutes; sync replication gives zero RPO; fence the old primary. Zone: run at or below (z-1)/z utilisation. Region: async replication means RPO = lag; failover is usually a runbook decision.
- Consistency per operation: strong for invariants (enforced by unique constraints, conditional updates, versions); read-your-writes for a user's own changes; eventual for counts, feeds, search. Caches and replicas are staleness decisions.
- Security: authenticate at the edge, authorise in the owning service (object-level), isolate tenants in queries and cache keys, TLS and mTLS, encryption at rest with KMS, secrets managed, rate-limit abuse paths, keep personal data out of logs, design deletion.
- Observability: RED for services, USE for resources, consumer lag for queues, SLIs per journey, burn-rate paging (14.4x over 1 h and 5 min; 6x over 6 h and 30 min), traces propagated through queues, tail sampling, low-cardinality metrics, synthetic probes, runbooks.

## Key takeaways {#key-takeaways}

- A deep dive goes down one level on the component that decides the design, and tests it from six angles: scale, reliability, failure, consistency, security and observability.
- Scaling decisions come from per-tier numbers; stateless tiers are cheap to scale, stateful tiers are where the real choices are.
- Reliability is budgeted: the availability target sets the error budget, and redundancy, idempotency and degradation are spent where the tier of each path demands.
- Every "what if this dies?" answer states detection, user impact, recovery time and data loss - and points at a mechanism already in the design.
- Consistency is chosen per operation, and invariants are enforced atomically by the store that owns the data, not by careful application code.
- Security and observability are not add-ons: authorisation at the data owner, tenant-aware keys, and SLO-based alerting on user journeys are part of the design from the start.
