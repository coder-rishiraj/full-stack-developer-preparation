---
summary: High availability is the engineering of a system that keeps serving when its parts fail. This lesson teaches how to find single points of failure, how to add redundancy that really is independent, how failover works and how it goes wrong, how active/active and active/passive designs compare, and how disaster recovery, RTO, RPO, backups and restore testing protect you when everything else has failed.
difficulty: intermediate
minutes: 110
objectives:
  - Find single points of failure along a request path, including hidden operational ones, and rank them by the downtime they cause
  - Design redundancy across hosts, zones and regions with enough spare capacity to survive the loss of a whole failure domain
  - Trace an automatic failover step by step, and use fencing to prevent split brain
  - Compare active/active and active/passive designs on cost, consistency, failover time and complexity
  - Choose a disaster-recovery strategy from RTO and RPO targets, and design backups and restore tests that meet them
---

## Introduction

Every component fails eventually. Disks wear out, servers lose power, a network switch reboots, a cloud availability zone loses cooling, an engineer runs a command against the wrong database, a release contains a bug. A system with one copy of each component is down whenever any one of them is down, and the more components it has, the more often that happens.

**High availability (HA)** is the design discipline of keeping a service working through those failures. It is built from a few ideas that this lesson teaches in order. First, find every **single point of failure**: a component whose loss stops the service. Then remove each one with **redundancy**: more than one copy, placed so that the copies do not fail together. Then make sure the system can switch from a failed copy to a working one, **failover**, quickly and without the two copies fighting. Decide whether the copies all serve traffic (**active/active**) or wait on standby (**active/passive**). And finally, accept that some failures defeat all of this (a region lost, data deleted or encrypted by ransomware) and plan **disaster recovery**, with explicit targets for how quickly you recover (**RTO**) and how much data you can lose (**RPO**), backed by backups you have actually restored.

High availability is a means, not an end. It costs money (spare capacity), complexity (replication, failover logic) and sometimes consistency (copies that disagree). The goal is not "never fail" but "fail in ways and for durations the business has agreed to", which is why the numbers in this lesson matter as much as the diagrams.

## Before you start

- **Availability, nines and the series/parallel rules** — how component availabilities combine. See [[d4-availability]] and [[d4-availability-math]].
- **Replication** — leader/follower, synchronous and asynchronous copies, replication lag. See [[d4-replication]], [[d4-sync-async-replication]] and [[d4-replication-lag]].
- **Leader election, split brain and fencing** — how a group agrees on one leader. See [[d4-leader-election]] and [[d4-split-brain-fencing]].
- **Load balancers and health checks** — how traffic avoids failed instances. See [[d4-load-balancing]] and [[d4-health-check-routing]].
- **Failure containment** — timeouts, retries and breakers that let clients survive a failover. See [[d7-failure-containment]].

## The intuition: a hospital that cannot close

A hospital cannot stop working because the power fails, so it has backup generators. But a generator nobody has started in five years may not start, so hospitals test them monthly under real load. The generator needs fuel, so the fuel supply is a dependency too. If the generator sits in the same basement that floods, the flood takes out both the mains connection and the backup; so the generator goes on a higher floor. And if the whole building is lost, patients are moved to another hospital by a plan that was written, and rehearsed, in advance.

Each part of that story is a part of this lesson. The generator is **redundancy**. Starting it when the mains fail is **failover**. Monthly tests are **failover drills** and **restore tests**. The flooded basement is a **correlated failure**, where the backup shares a cause of failure with the primary. Moving patients to another hospital is **disaster recovery**. The analogy stops working in one place: a hospital's two power sources never disagree about anything, but two copies of a database can, and much of the difficulty in software HA comes from keeping copies consistent while still switching between them quickly.

## The anatomy of an HA design

The diagram shows a typical highly available web service in one cloud region with three availability zones (AZs: separate data centres with independent power, cooling and networking, close enough for fast replication).

```mermaid title="A highly available service across three availability zones"
flowchart TB
  U["Users"] --> DNS["Managed DNS"]
  DNS --> LB["Managed load balancer (spans all AZs)"]
  LB --> A1["App servers, AZ-a"]
  LB --> A2["App servers, AZ-b"]
  LB --> A3["App servers, AZ-c"]
  A1 & A2 & A3 --> P[("DB primary, AZ-a")]
  P -->|"sync replication"| S1[("DB standby, AZ-b")]
  P -->|"async replication"| S2[("DB replica, AZ-c")]
  P -.->|"continuous backup"| BK["Backups in another region"]
```

Notice three things. Every tier has copies in more than one zone, so no single zone's loss removes a tier. The stateless tiers (load balancer, app servers) are easy to duplicate; the stateful tier (the database) needs a primary, a standby and replication, and is where most of the hard decisions live. And the backups go somewhere outside the region entirely, because some disasters take out every copy inside it.

## Single Points of Failure {#d7-spof}

A **single point of failure (SPOF)** is any component whose failure alone stops the service, or a critical part of it. The foundations lesson introduced the idea ([[d4-spof]]); this section is about finding them systematically in a real design, including the ones that do not appear on an architecture diagram, and deciding which ones to remove first.

### Walk the request path

Start with one critical user journey, such as "place an order", and list everything the request touches, in order: the user's DNS lookup, the DNS provider, the content delivery network, the load balancer, the app servers, the cache, the database, the message queue, the payment provider, the email service. Then ask of each: *if this one thing fails alone, does the journey stop?* Every "yes" is a SPOF. Then do the same for the things the request does not touch but depends on: the certificate that terminates TLS, the secrets store the app reads on start-up, the identity provider, the configuration service, the container registry needed to start new instances.

Each SPOF costs downtime in proportion to how unreliable it is. The program below takes an order path with assumed availabilities, ranks the components by the minutes of downtime per month they cause, and shows the effect of fixing the two worst. It uses the series rule (multiply the availabilities of things the request needs all of) and, for a pair of copies, the parallel rule (the pair fails only if both fail), assuming failures are independent.

```js title="rank-spofs.js"
// Every request needs all of these in series. Which ones cost the most downtime?
const MIN_PER_MONTH = 30 * 24 * 60;            // 43,200 minutes in a 30-day month
const components = [
  { name: 'DNS (managed, anycast)', a: 0.99995 },
  { name: 'Load balancer (one VM)', a: 0.999 },
  { name: 'App servers (6, any 4 enough)', a: 0.999999 },
  { name: 'Redis (one node)', a: 0.999 },
  { name: 'PostgreSQL (one primary)', a: 0.9995 },
  { name: 'Payment provider', a: 0.9995 },
];
const report = list => {
  const total = list.reduce((p, c) => p * c.a, 1);
  for (const c of [...list].sort((x, y) => x.a - y.a)) {
    const mins = ((1 - c.a) * MIN_PER_MONTH).toFixed(1);
    console.log(`  ${c.name.padEnd(32)} ${(c.a * 100).toFixed(4).padStart(8)}%  ~${mins.padStart(5)} min/month`);
  }
  console.log(`  path availability ${(total * 100).toFixed(3)}%  -> ~${((1 - total) * MIN_PER_MONTH).toFixed(0)} min/month down`);
};
console.log('before:');
report(components);
// Fix the two worst SPOFs: a pair of load balancers and a replicated Redis.
const pair = a => 1 - (1 - a) ** 2;            // either copy is enough, failures independent
const after = components.map(c =>
  c.name.startsWith('Load') ? { name: 'Load balancer (pair)', a: pair(0.999) } :
  c.name.startsWith('Redis') ? { name: 'Redis (primary + replica)', a: pair(0.999) } : c);
console.log('after removing two SPOFs:');
report(after);
```

```output
before:
  Load balancer (one VM)            99.9000%  ~ 43.2 min/month
  Redis (one node)                  99.9000%  ~ 43.2 min/month
  PostgreSQL (one primary)          99.9500%  ~ 21.6 min/month
  Payment provider                  99.9500%  ~ 21.6 min/month
  DNS (managed, anycast)            99.9950%  ~  2.2 min/month
  App servers (6, any 4 enough)     99.9999%  ~  0.0 min/month
  path availability 99.695%  -> ~132 min/month down
after removing two SPOFs:
  PostgreSQL (one primary)          99.9500%  ~ 21.6 min/month
  Payment provider                  99.9500%  ~ 21.6 min/month
  DNS (managed, anycast)            99.9950%  ~  2.2 min/month
  Load balancer (pair)              99.9999%  ~  0.0 min/month
  App servers (6, any 4 enough)     99.9999%  ~  0.0 min/month
  Redis (primary + replica)         99.9999%  ~  0.0 min/month
  path availability 99.895%  -> ~45 min/month down
```

The ranking makes the priorities obvious. Six app servers contribute almost nothing; the single load balancer and the single Redis node together cost about 86 minutes a month. Pairing each removes nearly all of that, and the path goes from about 132 to about 45 minutes of downtime a month. The remaining cost now sits in the database primary and the payment provider, which are next on the list. The "pair" figures are optimistic, because they assume failover between the copies is instant and the copies fail independently; real failover takes seconds to minutes, and the next two sections deal with both assumptions.

### Hidden SPOFs

The SPOFs that cause the worst outages are usually the ones nobody drew:

- **Shared configuration and deployment.** Six redundant servers that all load the same bad config file, or receive the same bad release in the same minute, fail together. The deployment pipeline is a SPOF for correctness.
- **Certificates and secrets.** An expired TLS certificate or a revoked credential stops every replica at once.
- **Control planes.** Starting new instances may need the cloud provider's API, the container registry and the orchestrator. If your recovery plan needs those during an outage, they are SPOFs for recovery.
- **One NAT gateway, one VPN tunnel, one firewall.** Network paths are often single even when servers are not.
- **Third-party services.** Payment, identity, email or maps providers sit on the critical path with their own availability.
- **People and knowledge.** Only one engineer knows how to fail over the database; only one has the credentials.
- **Leaders.** A scheduler or cron host that must run on exactly one machine, with nothing to elect a replacement.

### Remove, reduce or accept

Not every SPOF is worth removing. For each, choose deliberately: **remove** it with redundancy (pairs, clusters, multi-zone); **reduce** its impact by taking it off the critical path (send emails through a queue so an email outage delays emails instead of failing orders; cache the identity provider's signing keys so logins keep working briefly without it); or **accept** it, writing down the risk and the expected downtime, when the cost of removal exceeds the value (an internal reporting tool can have a single database).

```quiz
Q: A service runs 12 app servers across three zones, a managed multi-zone load balancer and a replicated database. Every instance reads its database password from one secrets service at start-up, and that service runs on one VM. Which statement is right?
- [ ] There is no SPOF, because every tier on the request path is redundant
- [x] The secrets service is a SPOF for recovery and scaling: running instances keep working, but no new instance can start while it is down
- [ ] The secrets service is not a SPOF because it is not on the request path
- [ ] The load balancer is the SPOF because it is managed
> Running instances already hold the password, so ordinary requests keep working; but any instance that restarts, and any new instance added to handle load or replace a failure, cannot start. During an incident that is exactly when you need new instances, so the secrets service is a hidden SPOF that turns a small failure into a growing one. Making it redundant, or caching secrets safely on the host, removes it.
```

## Redundancy {#d7-redundancy}

**Redundancy** means having more of something than you strictly need, so that losing some of it leaves enough. It is the only way to remove a SPOF, and it has two halves that are easy to forget: the spare copies must have **enough capacity** to carry the load alone, and they must **not fail for the same reason** at the same time.

### How much spare

Redundancy is usually described by how many units you have compared with how many you need:

- **N+1**: one more than needed. Survives the loss of any one unit.
- **N+2**: two more. Survives one failure during the maintenance of another, which is when many outages happen.
- **2N**: a full second copy. Survives the loss of half the fleet, such as one of two sites.

The unit that matters is the **failure domain** you want to survive. Surviving one server is cheap; surviving a whole availability zone means the remaining zones must carry all the traffic. The program works out the cost.

```js title="zone-capacity.js"
// Peak load needs 60 servers' worth of capacity. How much must we provision so that
// losing one whole availability zone (AZ) still leaves enough?
const PEAK = 60;
const row = (...c) => console.log(c.map((x, i) => String(x).padStart([3, 7, 6, 12, 12][i])).join(''));
row('AZs', 'per AZ', 'total', 'max util', 'extra cost');
for (const zones of [1, 2, 3, 4, 6]) {
  if (zones === 1) { row(1, PEAK, PEAK, 'n/a', '0%'); continue; }
  const perZone = Math.ceil(PEAK / (zones - 1));   // the survivors must carry everything
  const total = perZone * zones;
  const util = Math.round((PEAK / total) * 100);
  const extra = Math.round(((total - PEAK) / PEAK) * 100);
  row(zones, perZone, total, util + '%', extra + '%');
}
```

```output
AZs per AZ total    max util  extra cost
  1     60    60         n/a          0%
  2     60   120         50%        100%
  3     30    90         67%         50%
  4     20    80         75%         33%
  6     12    72         83%         20%
```

With two zones, each must be able to carry all the traffic, so you buy twice what you need and run each at no more than 50% at peak. With three zones, each carries half, so you buy 1.5 times and can run at 67%. More zones make zone-level redundancy cheaper, which is one reason cloud designs favour three zones. The "max util" column is a real operating limit: a fleet that runs at 80% across three zones does not survive losing a zone, however many servers it has.

### Stateless and stateful redundancy

Redundancy is easy for **stateless** components (web servers, API servers that keep no data between requests): run more copies behind a load balancer and any copy can serve any request. It is hard for **stateful** components (databases, caches, queues, file stores), because each copy must hold the same data. That needs **replication**, and replication forces a choice ([[d4-sync-async-replication]]): **synchronous** replication waits for the copy to confirm each write, so no confirmed write is lost if the primary dies but every write pays the round trip; **asynchronous** replication does not wait, so writes are fast but the newest ones can be lost. Consensus-based stores (etcd, ZooKeeper, CockroachDB, many managed databases) use **quorums** instead: a write succeeds when a majority confirms it, so 3 copies tolerate 1 failure and 5 tolerate 2 ([[d4-quorums]]).

### Independence: the assumption that breaks

The parallel rule says two 99.9% copies give 99.9999%, but only if they fail independently. In practice copies share causes of failure, and a **correlated failure** takes out several at once:

| Shared cause | Example | Defence |
|---|---|---|
| Same location | Both replicas on one rack, one power feed, one zone | Spread across hosts, racks and zones (anti-affinity) |
| Same software | A bug or bad config deployed to all replicas at once | Staged rollouts, one zone or cell at a time |
| Same load | All replicas overloaded by the same traffic spike | Headroom, load shedding |
| Same dependency | All replicas need one DNS, one identity provider | Treat the dependency as part of the design |
| Same operator action | A command run against every replica | Guard rails, limited blast-radius tooling |
| Same input | A "poison" request that crashes whichever replica gets it | Input validation, cell isolation, crash-loop detection |

**Diversity** is the strongest defence: copies that differ in location, software version or even vendor are less likely to fail together. It costs more to operate, so it is used selectively, for example a second DNS provider for a service whose DNS outage would be catastrophic.

```quiz
Q: A team runs 4 database replicas, all in one availability zone, and computes availability as 1 - (0.001)^4. What is wrong?
- [ ] Nothing; four replicas give twelve nines
- [ ] The formula should multiply availabilities, not unavailabilities
- [x] The replicas share a zone (and probably software and configuration), so their failures are correlated and the formula vastly overstates availability
- [ ] Four replicas is too many; three would be more available
> The parallel formula assumes independence. A zone outage, a bad config push or a shared bug takes out all four at once, so real availability is limited by those shared causes, not by the product of individual failure rates. Spreading replicas across zones and staging changes is what makes the formula closer to true.
```

## Failover {#d7-failover}

**Failover** is the act of moving work from a failed component to a healthy one. For stateless components it is mostly automatic and quick: the load balancer's health check fails and it stops sending traffic there. For stateful components it is a sequence of steps, each of which can go wrong, and the hardest problem is making sure that only one copy acts as the primary at a time.

### The steps of a database failover

1. **Detect.** Something notices the primary is unhealthy: missed heartbeats, failed health queries, replication stopped. Detection has a built-in trade-off: a short timeout detects real failures fast but also "detects" brief pauses and network blips, causing needless failovers; a long timeout is calm but slow.
2. **Decide.** One authority decides to fail over. If several monitors could decide independently, they could promote different replicas. In practice the decision is made through a consensus system (etcd, ZooKeeper, Consul) or a managed service's control plane, so there is exactly one decision.
3. **Fence the old primary.** Make sure the old primary cannot accept writes even if it is still alive. This can mean revoking its lease, cutting its access to shared storage, raising an **epoch** (generation number) that storage and replicas check, or in the bluntest form powering it off (STONITH, "shoot the other node in the head").
4. **Promote.** Choose the most up-to-date replica (the synchronous standby, if there is one), let it apply any replicated changes it has received, and make it writable.
5. **Redirect.** Point clients at the new primary: update a DNS name, a virtual IP, a proxy's target, or the service registry. Clients with open connections to the old primary must notice and reconnect.
6. **Recover the old primary.** When it returns, it must not rejoin as primary. It rejoins as a replica, usually after discarding any writes it accepted that never reached the new primary.

### Fencing in action

The danger fencing prevents is **split brain**: two nodes both believe they are the primary and both accept writes, so the data diverges. A classic cause is a long pause. The primary freezes (a long garbage-collection pause, a virtual machine being migrated, a stalled disk), the monitor sees no heartbeats and promotes the standby, and then the old primary wakes up with no idea that time has passed. The simulation runs this on a virtual clock.

```js title="failover-fencing.js"
// Automatic failover with a fencing epoch. Virtual time in seconds.
// The primary sends heartbeats every second; the monitor declares it dead after 3 s of
// silence. The old primary is not dead, only paused (a long garbage-collection pause).
const storage = { epoch: 1, rows: [] };      // shared disk / replicated log that checks epochs
function write(node, epoch, value, t) {
  if (epoch < storage.epoch) {
    console.log(`t=${t}s  ${node} write "${value}" REJECTED (epoch ${epoch} < ${storage.epoch})`);
    return;
  }
  storage.rows.push(value);
  console.log(`t=${t}s  ${node} write "${value}" accepted (epoch ${epoch})`);
}
let lastHeartbeat = 0, primary = 'db-a', epochOf = { 'db-a': 1 };
const pausedFrom = 2, pausedUntil = 9;          // db-a freezes from t=2 to t=9
for (let t = 0; t <= 10; t++) {
  const aAwake = t < pausedFrom || t >= pausedUntil;
  if (aAwake) lastHeartbeat = primary === 'db-a' ? t : lastHeartbeat;
  if (t === 1) write('db-a', epochOf['db-a'], 'order 1', t);
  if (primary === 'db-a' && t - lastHeartbeat >= 3) {
    storage.epoch++;                            // fence first: old epoch can no longer write
    epochOf['db-b'] = storage.epoch;
    primary = 'db-b';
    console.log(`t=${t}s  no heartbeat for ${t - lastHeartbeat}s -> promote db-b with epoch ${storage.epoch}`);
  }
  if (t === 7) write('db-b', epochOf['db-b'], 'order 2', t);
  if (t === 9) {
    console.log(`t=${t}s  db-a wakes up, still believes it is primary`);
    write('db-a', epochOf['db-a'], 'order 3', t);
  }
}
console.log(`final rows: ${JSON.stringify(storage.rows)}`);
```

```output
t=1s  db-a write "order 1" accepted (epoch 1)
t=4s  no heartbeat for 3s -> promote db-b with epoch 2
t=7s  db-b write "order 2" accepted (epoch 2)
t=9s  db-a wakes up, still believes it is primary
t=9s  db-a write "order 3" REJECTED (epoch 1 < 2)
final rows: ["order 1","order 2"]
```

At t = 4 the monitor has heard nothing for 3 seconds, so it raises the epoch to 2 *before* promoting db-b. At t = 9 db-a wakes up and tries to write with epoch 1; the storage rejects it because a newer epoch exists. Without the epoch check, "order 3" would be accepted by a node that is no longer primary, and two histories would exist. The key design choice is that the check happens **where the write lands** (the storage, the replicas, or the downstream system), not in the old primary's own logic, because the old primary cannot be trusted to know it is stale. [[d4-split-brain-fencing]] develops fencing tokens further.

```mermaid title="Failover with fencing, as a sequence"
sequenceDiagram
  participant M as Monitor (consensus)
  participant A as db-a (old primary)
  participant B as db-b (standby)
  participant C as Clients
  A-xM: heartbeats stop (paused)
  M->>M: raise epoch to 2
  M->>B: promote with epoch 2
  M->>C: update endpoint to db-b
  C->>B: writes resume
  A->>B: wakes, sends write with epoch 1
  B-->>A: rejected, stale epoch
```

Read the sequence top to bottom: the epoch is raised before anything is promoted, so there is never a moment where two nodes hold a valid epoch.

### How long failover takes

Failover time adds up from its steps: detection (often 10–30 s, to avoid false alarms), decision and fencing (seconds), promotion (seconds, longer if the replica must replay a backlog), and redirection (from instant with a proxy to the DNS TTL plus client caching with DNS). Managed databases typically complete a zone-level failover in about one to two minutes; it varies by product and by load, and providers publish their own figures. Clients see errors or timeouts during that window, so they need retries with backoff, idempotent writes, and connection pools that detect dead connections ([[d7-failure-containment]]).

Two problems are worth naming. **Flapping** is repeated failover back and forth when a health signal hovers around its threshold; the fix is **hysteresis** (require several consecutive failures to fail over, and a cool-down before failing over again). **Data loss on promotion** happens with asynchronous replication: writes the old primary confirmed but had not yet sent are gone. With a synchronous standby, the standby has every confirmed write, which is why HA databases usually keep one synchronous copy in another zone.

### Automatic or manual?

Automatic failover gives short recovery times for common failures, and is the norm for zone-level database failover and everything stateless. Manual failover (a human confirms) is safer where a wrong decision is very expensive and failures are rare, such as moving a whole region's traffic, because an automated system that misreads a network partition can cause more damage than the outage. Many teams automate within a region and keep cross-region failover as a scripted, one-command, human-approved operation.

```quiz
Q: A database fails over automatically when the primary misses heartbeats for 2 seconds. Once a week, during a nightly batch job, the primary pauses for about 3 seconds in garbage collection, and the cluster fails over. What is the best fix?
- [ ] Remove automatic failover and page a human instead
- [x] Raise the detection threshold and require consecutive failures (hysteresis), fix the pause, and keep fencing in place
- [ ] Lower the threshold to 1 second so failover finishes faster
- [ ] Add a second standby so there are more candidates to promote
> The failovers are false positives: the primary is healthy but briefly paused. A threshold longer than known pauses, with several consecutive misses required, stops them; tuning the garbage collector removes the cause; and fencing still protects against the paused node writing after a real failover. Removing automation throws away fast recovery for real failures, and a shorter threshold makes false failovers more frequent.
```

## Active/Active vs Active/Passive {#d7-active-active-passive}

When a component has redundant copies, the copies can be used in two ways. In **active/passive** (also primary/standby), one copy serves traffic and the others wait, ready to take over. In **active/active**, all copies serve traffic at the same time, and when one fails the others absorb its share. The choice applies at every level: two load balancers, two database nodes, two data centres, two regions.

```mermaid title="Active/passive (left) and active/active (right)"
flowchart LR
  subgraph AP["Active/passive"]
    C1["Clients"] --> P1["Primary (serving)"]
    P1 -->|"replicates"| S1["Standby (idle)"]
  end
  subgraph AA["Active/active"]
    C2["Clients"] --> X1["Site 1 (serving)"]
    C2 --> X2["Site 2 (serving)"]
    X1 <-->|"replicate both ways"| X2
  end
```

Notice the arrows between the copies: one direction for active/passive, both directions for active/active. That second arrow is where active/active's difficulty lives.

### Variants of passive

Standbys vary in how ready they are, and readiness costs money:

- **Hot standby**: running, replicating continuously, able to take over in seconds or minutes.
- **Warm standby**: running at reduced size, replicating; it must scale up before it can take full traffic.
- **Cold standby**: not running; it must be started (and its data restored or attached) before use. Cheapest, slowest.

### Comparison

| Aspect | Active/passive | Active/active |
|---|---|---|
| Capacity use | Standby capacity sits idle (or serves only reads) | All capacity serves traffic, but each copy must keep headroom to absorb a failed peer: with two sites, each runs at no more than 50% |
| Failover time | Detection plus promotion plus redirection: seconds to minutes | Often near zero for stateless traffic: the load balancer stops sending to the failed copy |
| Writes and consistency | One writer; no conflicts | Several writers need conflict handling, or data partitioned so each record has one home |
| Confidence in the backup | The standby is exercised only in failovers and drills, so problems hide | Every copy serves real traffic all the time, so it is known to work |
| Complexity | Lower | Higher: routing, two-way replication, conflict resolution |
| Choose it when | Stateful systems with one writer (most relational databases); cost matters | Stateless tiers; read-heavy data; data that can be partitioned by user or region; near-zero failover needed |

The row about confidence is underrated. A passive standby that has never taken traffic may have a stale configuration, a missing permission, or too little capacity, and you discover it at the worst time. Active/active tests itself continuously. That is why stateless tiers are almost always active/active, and why even active/passive databases are usually given read traffic on their replicas.

For stateful active/active across sites, the common safe approach is to give each record a single **home**: users in Europe write to the European site, users in America to the American site, and each site replicates its data to the other for reads and for disaster recovery. True multi-writer designs need conflict resolution such as last-writer-wins or CRDTs ([[d4-conflict-resolution]]) and are covered with multi-region design in [[d7-multi-region]].

```quiz
Q: A team runs two regions active/active, each at 70% of its capacity at peak. What happens when one region fails?
- [ ] Nothing visible; active/active means instant failover
- [x] The surviving region receives 140% of its capacity and must shed or fail some traffic; active/active needs each site at or below 50% for a full two-site failover
- [ ] The surviving region runs at 70% because traffic is split evenly
- [ ] The failed region's traffic is lost but the other region's users are unaffected
> Total load is 2 x 70% = 140% of one region. When one region fails, all of it goes to the survivor, which cannot serve it. Active/active removes failover delay but not the need for spare capacity; with two sites each must stay at or below half its capacity, or the team must plan to shed lower-priority traffic during a regional failure.
```

## Disaster Recovery {#d7-disaster-recovery}

**Disaster recovery (DR)** is the plan, infrastructure and practice for restoring service after a failure that the normal high-availability design cannot absorb. HA handles a server, a disk or a zone; DR handles losing a whole region, a provider account, or the data itself.

### What counts as a disaster

It is tempting to think of disasters as physical (fire, flood, power), but the most common ones are logical:

- **Region-wide outage**: a cloud region, or a critical regional service such as its identity or storage control plane, is unavailable for hours.
- **Data destruction by mistake**: a migration drops a column, a script deletes the wrong rows, an engineer runs a command against production.
- **Data corruption by software**: a bug writes bad data for days before anyone notices.
- **Malicious action**: ransomware encrypts data, or a compromised account deletes resources and backups.
- **Loss of a provider or account**: an account is suspended, or a vendor fails.

The logical cases teach the most important DR lesson: **replication is not backup**. Replication copies every change, including the dropped table and the corrupted rows, to every replica within milliseconds. Only a copy that is **separate in time** (a backup or snapshot from before the damage) and **separate in control** (stored where the same mistake or attacker cannot delete it) can undo them.

### DR strategies

Cloud providers describe a ladder of strategies, each faster and more expensive than the last:

| Strategy | What runs in the recovery site | Typical RTO | Typical RPO | Cost |
|---|---|---|---|---|
| Backup and restore | Nothing; backups are stored there | Hours to a day or more | Since the last backup (minutes with continuous log archiving, a day with nightly backups) | Lowest |
| Pilot light | Data replicated continuously; servers defined but off or minimal | Tens of minutes to hours | Seconds to minutes | Low |
| Warm standby | A scaled-down, running copy of the full stack | Minutes | Seconds to minutes | Medium |
| Multi-site active/active | Full stacks serving traffic in each site | Near zero for traffic; data depends on replication | Near zero to seconds | Highest |

These figures are typical ranges, not guarantees; your real numbers come from measuring your own drills. The choice is made per service from its RTO and RPO (next section) and its value: a payments service may justify warm standby or active/active, while an internal analytics tool can live with backup and restore.

```mermaid title="Warm-standby DR: replication, detection and switch-over"
flowchart TB
  P["Primary region: full stack"] -->|"async replication"| W["DR region: small running copy"]
  P -.->|"backups, separate account"| V["Immutable backup vault"]
  D["Region failure declared"] --> S["Scale up DR stack"]
  S --> PR["Promote DR database"]
  PR --> R["Switch DNS / global LB to DR"]
  R --> CHK["Smoke tests, then open to users"]
```

Notice that the backup vault is separate from both regions' normal access paths; it protects against the logical disasters that replication would copy into the DR region.

### The DR plan

A DR plan is a runbook that someone else could follow at 3 a.m. It covers:

- **Who declares a disaster**, and on what evidence. Declaring is a business decision as well as a technical one, because failing over a region has costs and risks of its own.
- **The order of recovery**, following dependencies: network and DNS, identity and secrets, databases, queues and caches, stateless services, then background workers. A service that starts before its database is ready fails in confusing ways.
- **How to verify** the recovered system: smoke tests, data checks (row counts, latest timestamps), and checks that integrations (payment providers, email) point at the right place.
- **Communication**: status page updates, customer messages, internal updates at fixed intervals.
- **Failback**: how to return to the primary site later, which is a second migration with its own data synchronisation and risk. Teams often stay in the DR site until a quiet period.

The plan must also survive the disaster. If the runbook lives in a wiki hosted in the failed region, or the credentials needed to fail over are stored only there, the plan has a SPOF. Keep copies of runbooks and break-glass credentials outside the systems they recover.

### Drills

A DR plan that has not been exercised does not work; it only describes what you hope would happen. **Game days** (planned exercises in which the team performs the failover, in staging and then in production during low traffic) find the missing permission, the hard-coded region name, the service that nobody listed, and the step that takes an hour instead of five minutes. Measure the real RTO and RPO in each drill and compare them with the targets.

```quiz
Q: A database has a synchronous replica in a second zone and an asynchronous replica in a second region. An engineer accidentally runs a migration that deletes half the customers table. Which copy can restore the deleted rows?
- [ ] The synchronous replica, because it has every confirmed write
- [ ] The cross-region replica, because it is in another region
- [x] Neither replica; only a backup or point-in-time recovery from before the migration can
- [ ] Either replica, if you fail over quickly enough
> Both replicas apply the delete as soon as they receive it: within milliseconds for the synchronous one and seconds for the asynchronous one. Replication protects against losing a machine or a site, not against bad writes. Restoring the rows needs a copy from before the mistake, such as a snapshot plus log replay to a point just before the migration ran.
```

## RTO, RPO, Backups & Restore Testing {#d7-rto-rpo}

Two numbers turn "we should recover quickly and not lose much" into targets that can be designed and tested:

- **Recovery Time Objective (RTO)**: the longest acceptable time from the start of an outage until service is restored. "Checkout must be back within 15 minutes."
- **Recovery Point Objective (RPO)**: the largest acceptable amount of data loss, measured as time. "We may lose at most the last 1 minute of orders." An RPO of zero means no confirmed write may ever be lost.

```mermaid title="RPO looks back from the failure; RTO looks forward"
flowchart LR
  LB["Last recoverable copy"] -->|"RPO: data lost in this gap"| F["Failure"]
  F -->|"RTO: time until service restored"| R["Service restored"]
```

The business sets these numbers by asking what an hour of downtime and an hour of lost data would cost, and the architecture then has to meet them. RPO is mostly decided by **how data is copied**: synchronous replication gives an RPO of zero for the failures it covers; asynchronous replication gives an RPO equal to the replication lag (usually seconds); backups give an RPO equal to the time since the last backup. RTO is mostly decided by **how much has to happen before traffic flows**: a hot standby with automatic failover takes minutes; restoring terabytes from backup takes hours.

### Kinds of backup

- **Full backup**: a complete copy. Simple to restore, slow and large to take.
- **Incremental backup**: only what changed since the previous backup of any kind. Small and fast; a restore needs the last full backup plus every incremental since, in order.
- **Differential backup**: everything changed since the last full backup. Grows during the week; a restore needs only the full plus the latest differential.
- **Snapshots**: storage-level, point-in-time copies (of a disk or a managed database), usually incremental under the hood and quick to take.
- **Continuous log archiving and point-in-time recovery (PITR)**: databases write every change to a log before applying it (PostgreSQL's write-ahead log, MySQL's binary log). Archiving that log continuously, on top of periodic base backups, lets you restore to any moment: restore the base backup, then replay the log up to, say, 14:31:59, just before the bad migration. This gives an RPO of seconds to a minute and is the standard for production databases; managed databases offer it as a setting.

### Working the numbers

A 2 TB database takes 2,000 writes per second. Disaster strikes at 17:40. The program compares three backup plans for data loss and estimates the restore time for the best one. The restore figures are assumptions stated in the code: copying at 400 MB/s, and replaying logs eight times faster than they were written.

```js title="backup-rpo-rto.js"
// How much data would we lose, and how long would a restore take, under three backup plans?
// The database is 2 TB and takes 2,000 writes per second. Disaster strikes at 17:40.
const failAt = 17 * 60 + 40;                     // minutes after midnight
const plans = [
  { name: 'nightly full backup at 01:00', lastCopy: () => 60 },
  { name: 'nightly full + hourly incremental', lastCopy: m => Math.floor(m / 60) * 60 },
  { name: 'nightly full + continuous log archive (1 min)', lastCopy: m => m - 1 },
];
const fmt = m => `${String(Math.floor(m / 60)).padStart(2, '0')}:${String(m % 60).padStart(2, '0')}`;
for (const p of plans) {
  const last = p.lastCopy(failAt);
  const lostMin = failAt - last;
  const lostWrites = lostMin * 60 * 2000;
  console.log(`${p.name}\n  newest recoverable point ${fmt(last)}; lose ${lostMin} min` +
    ` = ${lostWrites.toLocaleString('en-US')} writes`);
}
// Restore time for the third plan: copy 2 TB at 400 MB/s, then replay the logs
// written since the 01:00 full backup.
const copyHours = (2e12 / 400e6) / 3600;
const replayHours = ((failAt - 60) / 60) / 8;    // assume replay runs 8x faster than real time
console.log(`restore estimate: copy ${copyHours.toFixed(1)} h + replay ${replayHours.toFixed(1)} h` +
  ` + checks ~0.5 h = ${(copyHours + replayHours + 0.5).toFixed(1)} h`);
```

```output
nightly full backup at 01:00
  newest recoverable point 01:00; lose 1000 min = 120,000,000 writes
nightly full + hourly incremental
  newest recoverable point 17:00; lose 40 min = 4,800,000 writes
nightly full + continuous log archive (1 min)
  newest recoverable point 17:39; lose 1 min = 120,000 writes
restore estimate: copy 1.4 h + replay 2.1 h + checks ~0.5 h = 4.0 h
```

The nightly backup loses almost 17 hours of work: 120 million writes. Hourly incrementals cut that to 40 minutes. Continuous log archiving cuts it to about a minute. But the restore still takes about 4 hours, because 2 TB must be copied and a day's logs replayed. If the RTO is 15 minutes, no backup plan meets it, and the design needs a running replica (hot or warm standby) for the common failures, keeping backups for the logical disasters that replicas cannot fix. That is the usual shape: **replicas for RTO, backups for the disasters replication copies**.

### Making backups trustworthy

The **3-2-1 rule** is a long-standing guideline: keep at least **3** copies of the data, on **2** different kinds of storage, with **1** copy off-site. Modern versions add an **immutable** or offline copy (write-once storage, such as object-lock retention, that even an administrator cannot delete before its retention period ends) and **zero** errors in verified restores. Other essentials:

- **Separate control.** Backups in a different account or project, with different credentials, so a compromised production account cannot delete them.
- **Encryption, with keys that survive.** Backups encrypted with a key that is lost in the disaster are unrecoverable. Keep key material recoverable in the DR location.
- **Retention long enough to catch slow damage.** If corruption can go unnoticed for two weeks, seven days of backups is not enough.
- **Monitoring.** Alert when a backup fails, is late, or is suspiciously small.

### Restore testing

A backup is only as good as the last successful restore. Backups fail silently: the job runs but writes an empty file, the format changes after an upgrade, the restore needs a tool version nobody has. A well-known 2017 incident at GitLab illustrates it: after an accidental deletion on the production database, the team found that several of their backup methods had not been working, and restored from a copy about six hours old. **Restore testing** means regularly (monthly or quarterly, and automatically where possible) restoring a real backup into an isolated environment, timing it, and checking the result: the database starts, row counts and the latest timestamps are as expected, and the application can run against it. The measured restore time is your real RTO for the backup-and-restore path; the newest point you could restore to is your real RPO.

```quiz
Q: A service's RTO is 4 hours and its RPO is 5 minutes. Its database is 500 GB. Which plan meets both at the lowest cost?
- [ ] Nightly full backups stored in another region
- [x] Daily base backups plus continuous write-ahead-log archiving to another region, with a restore that has been timed at under 4 hours
- [ ] A synchronous replica in another region, with automatic failover
- [ ] Hourly snapshots in the same region
> Continuous log archiving gives an RPO of about a minute, within 5 minutes, and a 500 GB restore plus a day of log replay fits comfortably in 4 hours if a drill has shown it does. Nightly backups miss the RPO by hours; hourly snapshots miss it too and are lost with the region; a synchronous cross-region replica meets both but costs far more and adds write latency, which the 4-hour RTO does not require.
```

## Failure walkthrough: the primary database's zone goes down

A shop runs in one region across three zones as in the anatomy diagram: app servers in all three, a PostgreSQL primary in zone A, a synchronous standby in zone B, an asynchronous replica in zone C, continuous backups to another region. At 14:02 zone A loses power.

1. **14:02:00.** A third of the app servers vanish. The load balancer's health checks fail for them within about 10 seconds and it stops routing there. The remaining two zones run at 67% of total capacity. *Because the fleet ran at 60% overall, the survivors are at about 90%: tight but working.*
2. **14:02:00–14:02:30.** The database primary is gone. Writes fail; reads that went to the primary fail. App servers' calls time out after 200 ms instead of hanging, and their breakers on the database open after a few seconds, so the site shows "checkout temporarily unavailable" while browsing continues from replicas and caches.
3. **14:02:30.** The HA manager (through its consensus store, running across three zones, still with a majority in B and C) declares the primary dead, raises the epoch, and promotes the synchronous standby in zone B. No confirmed order is lost: the standby had every committed write.
4. **14:02:45.** The database endpoint (a DNS name with a 5-second TTL, or a proxy) now points to zone B. App servers' connection pools discard dead connections and reconnect. Breakers go half-open, trial writes succeed, breakers close.
5. **14:03:00.** Checkout works again. Orders placed during the gap were retried by clients with idempotency keys, so none were duplicated. Measured RTO for writes: about one minute. RPO: zero.
6. **14:03 onward.** The replica in zone C now replicates from the new primary. The cluster has no synchronous standby until a new one is created, so the team (or automation) adds one in zone C. When zone A returns, its old primary is rebuilt as a replica; it is never allowed to rejoin as primary.

What would have made this an outage: a single-zone database, no fencing (two primaries when zone A's network flickers back), app servers at 80% (the survivors at 120%), clients with 30-second timeouts and no breakers, or a DNS TTL of an hour.

## In real systems

**Managed databases** (Amazon RDS and Aurora, Google Cloud SQL, Azure SQL and others) offer multi-zone HA with automatic failover, point-in-time recovery from continuous backups, and cross-region read replicas that can be promoted for DR. Self-managed PostgreSQL commonly uses Patroni, which keeps the leader's identity in etcd, ZooKeeper or Consul so that exactly one node is primary, with a proxy or DNS name in front.

**Load balancers and DNS** handle stateless failover. Cloud load balancers span zones by design; global load balancers and DNS services with health checks steer traffic between regions. DNS-based failover is bounded by TTLs and by resolvers and clients that cache longer than the TTL says, so critical paths often prefer anycast or a global load balancer.

**Large platforms** run active/active across zones for every stateless tier, keep databases in a primary-plus-standby arrangement with replicas serving reads, and treat whole-region failover as a practised, human-approved operation. Many run regular game days, and some inject failures continuously in production (Netflix's Chaos Monkey, which randomly terminates instances, is the best-known example) so that redundancy is proven rather than assumed.

## Trade-offs and alternatives

| Choice | Availability gain | Cost | Consistency impact | Complexity | Choose it when |
|---|---|---|---|---|---|
| Multi-instance stateless tier | Survives instance loss | Low (N+1) | None | Low | Always for production |
| Multi-zone deployment | Survives a zone | Medium (50% extra with 3 zones) | Sync replication adds a few ms per write | Medium | Any service with an availability target above about 99.9% |
| Synchronous standby | Failover with RPO 0 | One extra database | Write latency of a cross-zone round trip | Medium | Data whose loss is unacceptable |
| Async replicas | Fast failover, read scaling | Replicas | Possible loss of the newest writes on failover | Medium | Most read-heavy systems; cross-region DR |
| Multi-region active/passive | Survives a region | High | Async lag sets RPO | High | Revenue-critical services, regulatory DR requirements |
| Multi-region active/active | Survives a region with near-zero RTO | Highest (each region at or below 50%) | Conflicts unless data is partitioned by home region | Highest | Global user bases with strict availability targets |
| Backups with PITR | Recovers from logical disasters | Low | None | Low–medium | Always, in addition to any replication |

Alternatives to more redundancy include **accepting downtime** with a documented target (internal tools), **reducing dependencies** on the critical path so fewer components must be available, and **graceful degradation** so that a failed component removes a feature rather than the service ([[d7-fallbacks]]).

## Common mistakes

- **Redundant servers, single database.** The classic SPOF. Fix: a standby in another zone with automatic failover.
- **Replicas in one zone.** Correlated failure. Fix: spread replicas across zones with anti-affinity.
- **No headroom.** Three zones at 80% cannot lose one. Fix: plan capacity for the loss of the largest failure domain.
- **Failover without fencing.** Split brain and divergent data. Fix: epochs or leases checked where writes land, and a single decision-maker.
- **Hair-trigger detection.** False failovers during pauses. Fix: thresholds above known pauses, consecutive failures, cool-downs.
- **Treating replicas as backups.** Deletes and corruption replicate instantly. Fix: backups separate in time and in control, with PITR.
- **Never restoring a backup.** Silent backup failures are found during the disaster. Fix: scheduled, timed restore tests with checks.
- **DR plans that depend on the failed site.** Runbooks, credentials or keys stored only in the primary region. Fix: keep them where the DR team can reach them during the disaster.
- **Untested standby.** A passive copy with stale config and missing capacity. Fix: regular failover drills, or give it real read traffic.

## Interview perspective

In a system design interview, HA questions come after the happy-path design: "What happens if this database goes down?", "How would you make this survive a data-centre outage?", "What are your RTO and RPO?". The interviewer wants to see that you know where the SPOFs are, that you can reason about failover and data loss precisely, and that you match the cost to the requirement rather than making everything multi-region.

> [!INTERVIEW] What a strong answer sounds like
> "Stateless tiers run in three zones behind a managed load balancer, sized so two zones can carry peak, which means about 65% utilisation. Postgres has a synchronous standby in a second zone and an async replica in the third, managed by Patroni on etcd, so zone failover is automatic in about a minute with no lost commits, and fencing is by the leader key. For a region loss we have an async replica in a second region, about a few seconds of lag, and a scripted, human-approved failover with an RTO of 30 minutes, which we drill quarterly. Separately we have continuous WAL archiving to an immutable bucket in another account, so we can restore to any point in the last 30 days if someone drops a table."

Questions to be ready for:

- **"Where are the single points of failure?"** Walk the request path; include DNS, load balancers, certificates, secrets, control planes, third parties and people.
- **"How does your failover work?"** Detect, decide, fence, promote, redirect, rejoin; timings; what clients see; how split brain is prevented.
- **"Active/active or active/passive?"** Capacity headroom, write conflicts, failover time, confidence in the standby.
- **"What are the RTO and RPO, and how does your design meet them?"** Sync versus async replication for RPO; standby readiness for RTO; backups and PITR for logical disasters.
- **"How do you know your backups work?"** Restore tests, timed, with data checks.

Follow-ups interviewers push on: "Your two regions each run at 70%; what happens on failover?", "The network between zones partitions; which side keeps the primary?" (the side with the consensus majority), "Someone deletes a table at 14:31; walk me through recovery." Mistakes that cost candidates: saying "add a replica" without saying how failover and fencing work, claiming zero data loss with asynchronous replication, forgetting the capacity needed to absorb a failure, and confusing replication with backup.

## Practice

### Easy: name the SPOFs

A startup runs: one domain at one DNS provider; one VM running Nginx as a load balancer; four app servers in one zone; one PostgreSQL server with nightly backups to the same disk; one Redis node for sessions; a cron job on app server 1 that charges subscriptions. List every SPOF and one fix for each, and say which two you would fix first and why.

> [!HINT] Hint
> Walk a login request and a subscription renewal from start to finish. Then look for things that affect all servers at once.

> [!HINT] Solution
> SPOFs: the Nginx VM (fix: managed load balancer or a pair with a floating IP); the single zone (fix: spread app servers over two or three zones); PostgreSQL (fix: managed database with a standby in another zone); backups on the same disk (fix: backups to object storage in another region and account, plus PITR); Redis for sessions (fix: replicated Redis, or stateless signed session tokens); the cron job on app server 1 (fix: a scheduler with leader election, or a managed scheduler, with idempotent charges); arguably the DNS provider (fix: a managed DNS with a strong record, or a secondary provider for a critical domain). Fix first: the database (it holds the only copy of the data and its backups are on the same disk, so a disk failure loses everything permanently), then the load balancer (every request passes through one VM).

### Medium: capacity and failover arithmetic

A service needs 48 servers at peak. It must survive the loss of one availability zone. (a) How many servers does it need with 2, 3 and 4 zones, and what is the maximum peak utilisation in each? (b) Its database fails over in 40 seconds of detection plus 15 seconds of promotion plus a DNS TTL of 30 seconds. Estimate the worst-case write outage and suggest two ways to cut it.

> [!HINT] Hint
> Survivors must carry all 48. For (b), add the stages; think about which stages can shrink without causing false failovers.

> [!HINT] Solution
> (a) 2 zones: each must carry 48, so 96 servers, 50% maximum utilisation. 3 zones: two must carry 48, so 24 each, 72 total, 67%. 4 zones: three carry 48, so 16 each, 64 total, 75%. (b) Worst case about 40 + 15 + 30 = 85 seconds, plus client reconnection. Cuts: replace DNS redirection with a proxy or virtual IP that switches instantly (saves up to 30 s); reduce detection to about 10–15 seconds with several consecutive failed checks rather than one long timeout, while keeping it above known pause times; keep a synchronous standby that is already caught up so promotion is fast. Clients should retry writes with idempotency keys during the window.

### Hard: choose a DR design

A payments company processes 1,500 writes per second to a 4 TB PostgreSQL database in one cloud region. Requirements: survive a zone loss with RTO under 2 minutes and RPO 0; survive a region loss with RTO under 30 minutes and RPO under 10 seconds; recover from an accidental delete or ransomware with RPO under 5 minutes and RTO under 6 hours. Design the replication, backups, failover and testing, and check each requirement with numbers.

> [!HINT] Hint
> Three requirements, three mechanisms: something for zones, something for regions, something for logical disasters. Check each restore time with an assumed copy speed.

> [!HINT] Solution
> **Zone loss**: a synchronous standby in a second zone (and an asynchronous replica in a third), managed by a consensus-backed HA manager with fencing. Committed writes are on the standby, so RPO is 0. Detection about 15 s, promotion about 10 s, redirection through a proxy about 5 s, so roughly 30–60 s with reconnections, under 2 minutes.
>
> **Region loss**: an asynchronous replica in a second region, with replication lag monitored and alerted above 5 s. RPO is the lag at the moment of failure, normally well under 10 s. Keep a warm standby of the application stack there (scaled down) with infrastructure defined as code; the failover runbook is one command, approved by an incident commander: fence the old region (revoke its database credentials, stop its writers), promote the replica, scale up the app tier, switch the global load balancer. Drilled, this fits in 15–25 minutes.
>
> **Logical disasters**: daily base backups plus continuous WAL archiving to object storage in a separate account, with object lock (immutable retention of 35 days) and encryption keys recoverable from the DR region. RPO is the archive delay, about a minute, under 5 minutes. RTO: copying 4 TB at 500 MB/s takes about 2.2 hours; replaying up to a day of WAL (about 130 million writes) at several times real speed adds 1–3 hours; total roughly 3.5–5.5 hours, inside 6 hours but with little margin, so either take base backups twice a day or keep a delayed replica (one that applies changes an hour behind) for fast recovery from mistakes noticed within the hour.
>
> **Testing**: monthly automated restore of the latest backup to an isolated environment with timing and data checks; quarterly zone failover in production at low traffic; twice-yearly region failover drill; alerts on backup failures, replication lag and missing WAL segments.

## Quick revision {#quick-revision}

- High availability keeps a service working through component failures; disaster recovery restores it after failures HA cannot absorb.
- SPOF: any component whose lone failure stops a critical journey. Walk the request path, then look for hidden ones: config and deploys, certificates, secrets, control planes, network paths, third parties, people, singleton leaders. Remove, reduce (take off the critical path) or accept with a documented risk.
- Rank SPOFs by downtime they cause: (1 - availability) x minutes in the period.
- Redundancy: N+1, N+2, 2N; plan for the largest failure domain. With k zones, each zone needs 1/(k-1) of peak; max utilisation (k-1)/k.
- Stateless redundancy is easy; stateful needs replication (sync: no loss, slower writes; async: fast, may lose newest writes; quorum: majority).
- Parallel availability math assumes independence; correlated failures (same zone, software, config, load, operator) break it. Diversity and staged rollouts help.
- Failover: detect, decide (one authority), fence, promote, redirect, rejoin old primary as replica. Fencing (epochs, leases, STONITH) is checked where writes land and prevents split brain. Use hysteresis against flapping.
- Active/passive: one writer, idle or read-only standby, failover delay, standby may rot. Active/active: all serve, near-zero failover, needs headroom (two sites at or below 50%) and conflict handling or per-record home.
- Hot, warm and cold standbys trade cost for readiness.
- Disasters are often logical (deletes, corruption, ransomware). Replication is not backup.
- DR ladder: backup and restore, pilot light, warm standby, multi-site active/active.
- RTO: maximum time to restore. RPO: maximum data loss, as time. RPO comes from how data is copied; RTO from what must happen before traffic flows.
- Backups: full, incremental, differential, snapshots, continuous log archiving with PITR. 3-2-1 plus immutable copy, separate account, recoverable keys, long enough retention.
- Only a tested restore proves a backup; drills measure real RTO and RPO.

## Key takeaways {#key-takeaways}

- Availability comes from finding every single point of failure, including the operational ones nobody draws, and either removing it or taking it off the critical path.
- Redundancy works only with enough spare capacity to absorb the lost part and with copies that do not share a cause of failure.
- Failover is a sequence: detect, decide once, fence, promote, redirect. Fencing where the writes land is what prevents split brain.
- Active/active proves its capacity every day but needs headroom and conflict handling; active/passive is simpler but its standby must be exercised.
- Replicas protect against losing machines and sites; only backups separate in time and control protect against losing the data itself.
- RTO and RPO turn recovery into design targets, and only drills and restore tests show whether you meet them.
