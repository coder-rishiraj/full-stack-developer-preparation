---
summary: Availability is the share of time, or of requests, for which a system does its job. This lesson separates availability from reliability, classifies the ways components fail, explains why partial failure is the normal state of a distributed system, shows how to find and remove single points of failure, and teaches the arithmetic — series, parallel, k-of-n, MTBF and MTTR, correlated failures — with simulations that show where the textbook formulas break.
difficulty: intermediate
minutes: 100
objectives:
  - Distinguish availability, reliability and durability, and compute availability from MTBF and MTTR
  - Classify failures as crash, omission, timing or Byzantine, and name the detection and defence for each
  - Explain why a timeout leaves a caller unsure whether work happened, and design calls that stay correct under partial failure
  - Find single points of failure in an architecture, including hidden ones, and choose redundancy and degradation strategies to remove them
  - Compute end-to-end availability for components in series, in parallel and in k-of-n groups, and explain how correlated failures break the independent-failure formulas
---

## Introduction

Every system breaks. Disks die, processes crash, networks drop packets, someone pushes a bad configuration on a Friday afternoon. With a handful of machines these are rare events; with thousands, something is failing at every moment. **Availability** is the measure of how well a system keeps serving its users despite that, and designing for it is a large part of what separates a production system from a demo.

This lesson covers the whole subject at the level a design review or a senior interview expects. It starts with precise vocabulary — availability is not the same as reliability, and neither is the same as durability. It then catalogues how components fail, because a defence only works against the failure it was designed for. It explains **partial failure**, the property that makes distributed systems hard: some parts work while others do not, and a caller often cannot tell which. It shows how to find single points of failure, including the ones that do not appear on the diagram. And it teaches the arithmetic that turns "we have two of everything" into a number — along with the reason that number is usually optimistic.

It builds on the reliability vocabulary in [[d4-design-goals]] and the SLO language of [[d4-non-functional-requirements]], and extends the per-tier redundancy of [[d4-redundancy-every-tier]]. It sets up replication ([[d4-replication]]), consensus ([[d4-consensus]]) and the resilience patterns of module D7 ([[d7-circuit-breakers]], [[d7-failover]], [[d7-cascading-failures]]).

## Before you start

- **Components and data flow** — be able to trace a request through the parts of a system. See [[d4-components-data-flow]].
- **SLIs and SLOs** — know that a target such as "99.9% of requests succeed over 30 days" is a requirement. See [[d4-non-functional-requirements]].
- **Redundancy per tier** — the idea of running two or more of each component across zones. See [[d4-redundancy-every-tier]].
- **Basic probability** — if two independent events have probabilities p and q, both happen with probability p × q. Nothing more is assumed.

## The intuition: a twin-engine aircraft

An airliner has two engines so that losing one is not a disaster: it can fly, and land, on the other. That is **redundancy**, and it raises the chance the flight is completed. But both engines drink from the same fuel system. If the fuel is contaminated, both engines fail together, and having two did not help at all. That is a **correlated failure**, and it is the reason real availability is lower than the arithmetic of "two independent copies" suggests.

Now imagine the control tower loses radio contact with the aircraft. Has it crashed? Is its radio broken? Is the tower's radio broken? Is the aircraft in a radio dead zone and fine? The tower cannot tell; silence looks the same in every case. That is **partial failure**, and it is the everyday condition of a computer that sends a request over a network and hears nothing back.

Finally, notice two different questions an airline asks. "What fraction of scheduled flights actually operated?" is availability. "Did every flight that operated arrive safely with the right passengers?" is reliability. An airline that cancelled every flight would be perfectly safe and completely unavailable; one that flew every flight to the wrong city would be available and unreliable. Software systems are judged on both, and the trade between them is a design decision.

The analogy has limits: aircraft components are engineered and certified for independence to a degree software rarely is, and a computer can fail in stranger ways — such as answering, quickly and confidently, with the wrong data — that a jet engine cannot.

## What availability measures

**Availability** is the fraction of time, or of requests, for which a system provides its service correctly. Two definitions are common, and they can differ a lot:

- **Time-based**: uptime ÷ (uptime + downtime). A service down for 43 minutes in a 30-day month is 99.9% available. Simple, but it treats a 3 a.m. outage the same as one at peak, and it needs a rule for what counts as "down" (all requests failing? half?).
- **Request-based**: successful requests ÷ valid requests. If 1 million requests arrive and 1,200 fail, availability is 99.88%. This weights outages by how many users they hurt, and it handles partial outages naturally, which is why most service level indicators are defined this way ([[d7-sli]]).

"Successful" must be defined too. A response that takes 30 seconds is not useful to a user even if it returns 200. Many SLIs therefore count a request as good only if it succeeds *and* meets a latency threshold, and only count server-caused errors (a 500 is the service's fault; a 404 for a missing page usually is not).

Availability targets are usually expressed in **nines**:

| Availability | Downtime per year | Per 30-day month | Typical use |
|---|---|---|---|
| 99% ("two nines") | ~3.65 days | ~7.2 hours | Internal tools, batch systems |
| 99.9% ("three nines") | ~8.8 hours | ~43 minutes | Many business applications |
| 99.95% | ~4.4 hours | ~22 minutes | Customer-facing APIs |
| 99.99% ("four nines") | ~53 minutes | ~4.3 minutes | Payments, core platform services |
| 99.999% ("five nines") | ~5.3 minutes | ~26 seconds | Telecom, critical infrastructure |

Each extra nine cuts allowed downtime by ten, and usually costs far more than the last one: at four nines, a single incident that takes 15 minutes to diagnose uses three months of budget, so humans cannot be in the recovery path. The amount of failure an SLO permits is the **error budget**, a tool for deciding how fast to ship changes ([[d7-error-budgets]]).

## Reliability vs Availability {#d4-reliability-vs-availability}

**Reliability** is the ability of a system to keep doing the right thing — the correct function, with correct data — over a period of time, despite faults. **Availability** is the fraction of time (or of requests) for which the system is ready to serve. They are related but not the same: availability asks "can I use it now?", reliability asks "can I trust what it does, and for how long will it keep working?". A third word, **durability**, is about data alone: the probability that data you stored is not lost ([[d5-storage-durability]]).

### Examples that pull them apart

- **Available but unreliable.** A service that always responds quickly but occasionally returns another user's data, or a stale balance, is up 100% of the time and untrustworthy. A cache serving very old data during an outage can be this, by design.
- **Reliable but less available.** A database that refuses writes when it cannot confirm they reached a majority of replicas is choosing correctness over availability ([[d4-cap]]). A bank that takes its ledger offline for an hour of maintenance every Sunday is completely trustworthy and 99.4% available.
- **Available and reliable, but not durable.** An in-memory cache can be up and correct for months and then lose everything on restart; that is acceptable only because it is not the source of truth.

### MTBF, MTTR and the formula that connects them

Reliability engineering describes failures with two averages:

- **Mean time between failures (MTBF)** — how long, on average, the component runs before it fails. Higher is more reliable.
- **Mean time to repair (MTTR)** — how long, on average, it takes to restore service after a failure: detect, diagnose, fix, verify. (The same initials are also used for mean time to recover; the idea is the same.)

Over a long period, the component is up for MTBF and down for MTTR in each cycle, so:

> availability = MTBF ÷ (MTBF + MTTR)

This formula holds a design insight. There are two ways to raise availability: fail less often (raise MTBF) or recover faster (cut MTTR). A server that fails every 2,000 hours and takes 2 hours to fix is 99.9% available; cut repair to 10 minutes — automatic failover instead of a person being paged — and it is 99.99% available *without failing any less often*. In practice, **cutting MTTR is usually cheaper than raising MTBF**: detection with good monitoring, automatic restarts and failover, fast rollback of bad deploys, and practised runbooks. The simulation in [[d4-availability-math]] computes these figures.

Reliability over time has its own number: the probability of running for a period t without any failure. For components whose failures arrive at a roughly constant rate (true for many hardware faults in mid-life, not for software with memory leaks), this is about e^(−t / MTBF). A component with an MTBF of 2,000 hours has about a 70% chance of surviving 30 days (720 hours) without a failure: e^(−0.36) ≈ 0.70. That tells you something availability hides: a 99.9%-available component still fails, on average, more than once in a typical quarter.

```quiz
Q: Service A fails about once a week and recovers automatically in 30 seconds. Service B fails about once a year and takes 6 hours to restore from backup. Which has higher availability, and which would you rather run a payment ledger on?
- [ ] A has higher availability and is the better ledger, because it is up more
- [x] A has higher availability (about 99.995% vs 99.93%), but which suits a ledger depends on reliability: whether A's frequent crashes can lose or corrupt in-flight writes
- [ ] B has higher availability because it fails less often
- [ ] They are equal because both are eventually restored
> A: 52 failures × 0.5 minutes = 26 minutes down per year → about 99.995%. B: 6 hours down per year → about 99.93%. A is more available. But a ledger cares about correctness: if each of A's 52 crashes can lose an in-flight write, A is less reliable despite being more available. Availability counts downtime; reliability asks whether the system does the right thing. Both must be stated.
```

## Crash, Omission, Timing & Byzantine Failures {#d4-failure-modes}

A **failure mode** is a way a component can deviate from what it is supposed to do. Distributed-systems theory sorts them into a few classes, from mildest to worst: **crash** failures (the component stops), **omission** failures (it drops some messages), **timing** failures (it responds, but too late or with a wrong clock), and **Byzantine** (arbitrary) failures (it does anything, including sending wrong or conflicting answers). The classification matters because each class needs different detection and different defences, and an algorithm built to survive one class can be broken by the next.

### The classes

**Crash failures.** A process or machine stops and sends nothing more. In the **crash-stop** model it never returns; in the more realistic **crash-recovery** model it may come back later, having lost whatever was only in memory but keeping what was written to disk. Crashes are the friendliest failure: the component is either working or silent. Defences are redundancy and failover — and making sure anything important is on durable storage before acknowledging it.

**Omission failures.** A component fails to send or receive some messages while otherwise working: a network that drops packets, a full queue that discards messages, a server that is too overloaded to read its socket. The component is alive, so a crash detector may say "healthy". Defences are acknowledgements, retries and sequence numbers that reveal gaps ([[d4-ordering-duplicates]]).

**Timing failures.** A component responds correctly but outside its expected time — a request that takes 30 seconds because of a garbage-collection pause, a disk that has started to slow down before dying, or a clock that has drifted so its timestamps are wrong ([[d4-distributed-time]]). Timing failures are the hardest to handle because to a caller, very slow is indistinguishable from dead until a timeout decides. A component that has become slow but not dead is often called **fail-slow**, and it frequently causes more damage than a clean crash, because it holds resources and keeps passing health checks.

**Byzantine failures.** A component behaves arbitrarily: it sends wrong results, corrupts data, or tells different peers different things. The name comes from the "Byzantine generals" problem posed by Lamport, Shostak and Pease in 1982. Causes range from malicious actors to bit flips in memory and disk corruption. Tolerating f Byzantine nodes requires at least 3f + 1 nodes in total (compared with 2f + 1 for crash failures using majority quorums), plus complex protocols, so most systems inside one organisation's data centres assume nodes are not Byzantine and protect against the common cases more cheaply: checksums on data and messages, authenticated connections, and validation of inputs. Blockchains and some aerospace systems are the main users of full Byzantine fault tolerance.

### Failures you will meet in practice

The classes are the theory; production incidents are usually one of these patterns, each a combination of them.

| Failure | What it looks like | Class | Usual defence |
|---|---|---|---|
| Machine or process crash | Connections refused, no heartbeats | Crash | Redundant instances, health checks, failover |
| Network partition | Two groups of nodes each think the other is dead | Omission | Quorums, fencing, choosing consistency or availability ([[d4-cap]]) |
| Slow node or dependency | Tail latency spikes, threads pile up | Timing | Timeouts, outlier ejection, hedged reads |
| Gray failure | Health checks pass but some users fail | Omission / timing | Checks that mirror real traffic, client-side error tracking |
| Clock skew | Events ordered wrongly, leases misjudged | Timing | Logical clocks, bounded-skew monitoring ([[d4-logical-clocks]]) |
| Split brain | Two nodes both act as leader | Crash + omission | Fencing tokens, leases, majority quorums ([[d4-split-brain-fencing]]) |
| Data corruption | Wrong bytes read back without error | Byzantine (accidental) | Checksums, scrubbing, backups |
| Cascading failure | One overloaded part overloads the next | Timing → crash | Load shedding, backpressure, bulkheads ([[d7-cascading-failures]]) |
| Correlated failure | Many "independent" copies fail together | Any | Diversity: zones, staged rollouts, different versions |

Two entries deserve a closer look. A **gray failure** — a term popularised by a 2017 paper from Microsoft researchers — is a failure that some observers see and others do not: the load balancer's health check succeeds while real users' requests time out, because the check exercises a different path. Many long outages are gray failures, because automated recovery never triggers. **Correlated failure** is the general problem behind the aircraft fuel example: the same bug deployed to every server, the same expired certificate on every node, the same power feed to "redundant" racks. Redundancy defends only against failures that are independent.

```quiz
Q: A storage node starts returning reads in 2–8 seconds instead of 5 ms because its disk is failing, but it still answers health checks (which do not read from disk). Which class is this, and what is the most important defence?
- [ ] A crash failure; restart the node
- [ ] A Byzantine failure; add a 3f + 1 voting protocol
- [x] A timing (fail-slow) failure that is also a gray failure; caller timeouts plus outlier detection based on real request latency
- [ ] An omission failure; add retries without timeouts
> The node answers correctly but far too late, so it is a timing failure; because the health check misses it, it is also a gray failure. Timeouts stop callers from holding resources for seconds, and outlier detection based on real latency removes the node even though its health check passes. Restarting will not fix a failing disk, Byzantine protocols are far heavier than needed, and retries without timeouts only queue more requests on the slow node.
```

## Partial Failure Is the Default {#d4-partial-failure}

**Partial failure** means that some parts of a system fail while others keep working — and, crucially, that the working parts often cannot tell exactly what failed. On one computer, a function call either returns or throws, and if the machine dies, everything dies together. In a distributed system, a request to another machine can succeed, fail, or produce **no answer at all**, and no answer is ambiguous: the request may never have arrived, the remote machine may have done the work and crashed before replying, the reply may have been lost, or everything may be fine and merely slow. Accepting that ambiguity as normal, not exceptional, is the central mindset shift of distributed systems.

### Why "no answer" is ambiguous

Follow a single call from an order service to a payment service:

```mermaid title="Four ways a call can end with silence"
sequenceDiagram
    participant O as Order service
    participant P as Payment service
    O->>P: charge 40 EUR (lost on the way)
    Note over O: timeout: was it charged? No
    O->>P: charge 40 EUR
    Note over P: charges, then crashes before replying
    Note over O: timeout: was it charged? Yes
    O->>P: charge 40 EUR
    P-->>O: OK (reply lost on the way)
    Note over O: timeout: was it charged? Yes
    O->>P: charge 40 EUR
    Note over P: busy, will reply in 9 s
    Note over O: timeout: was it charged? Not yet, but it will be
```

What to notice: the order service sees exactly the same thing — a timeout — in all four cases, but the truth differs. Retrying blindly double-charges in three of them; giving up silently loses money or orders in the first.

It is not possible in general to fix this with a better detector. In a network with no upper bound on message delay, a slow machine and a dead one look the same; this is the root of the famous **FLP result** (Fischer, Lynch and Paterson, 1985), which shows that in a fully asynchronous system no algorithm can guarantee that nodes reach agreement if even one may crash. Real systems escape it by assuming delays are *usually* bounded and using timeouts, accepting that a timeout is a guess.

### Hands-on: what a timeout does to a payment

The program below sends 10,000 charge requests across a network that loses 3% of requests and 3% of responses. It compares three clients: one that never retries, one that retries up to three times, and one that retries with an **idempotency key** — a unique ID per order that lets the server recognise a repeated request and return the original result instead of charging again ([[d4-idempotency]]).

```js title="partial-failure.js"
// Partial failure: a timeout does not tell you whether the work happened.
// 10,000 "charge the customer" calls cross a network that loses 3% of
// requests (server never sees them) and 3% of responses (server did the work).
function mulberry32(seed) {
  return function () {
    seed |= 0; seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
function run(label, maxAttempts, useIdempotencyKey) {
  const rand = mulberry32(8);
  const charges = new Map();           // order id -> times money was taken
  const seenKeys = new Set();          // server-side record of idempotency keys
  let clientSawSuccess = 0, clientGaveUp = 0;
  for (let order = 0; order < 10_000; order++) {
    let ok = false;
    for (let attempt = 1; attempt <= maxAttempts && !ok; attempt++) {
      if (rand() < 0.03) continue;                    // request lost: timeout
      // the server receives the request
      if (!(useIdempotencyKey && seenKeys.has(order))) {
        charges.set(order, (charges.get(order) || 0) + 1);
        seenKeys.add(order);
      }
      if (rand() < 0.03) continue;                    // response lost: timeout
      ok = true;
    }
    if (ok) clientSawSuccess++; else clientGaveUp++;
  }
  const once = [...charges.values()].filter((c) => c === 1).length;
  const twiceOrMore = [...charges.values()].filter((c) => c >= 2).length;
  const never = 10_000 - charges.size;
  console.log(`${label.padEnd(30)} client: ${clientSawSuccess} ok, ${clientGaveUp} gave up | ` +
    `charged 0x: ${never}, 1x: ${once}, 2x+: ${twiceOrMore}`);
}
run('no retry', 1, false);
run('retry up to 3, no key', 3, false);
run('retry up to 3, idempotency key', 3, true);
```

```output
no retry                       client: 9430 ok, 570 gave up | charged 0x: 290, 1x: 9710, 2x+: 0
retry up to 3, no key          client: 9999 ok, 1 gave up | charged 0x: 0, 1x: 9715, 2x+: 285
retry up to 3, idempotency key client: 9999 ok, 1 gave up | charged 0x: 0, 1x: 10000, 2x+: 0
```

- **Not retrying is wrong in both directions.** The client gave up on 570 orders, but only 290 of those were never charged; the other 280 customers were charged for an order the client thinks failed.
- **Retrying without a key fixes the first problem and creates a worse one.** Every order is now charged at least once, but 285 customers are charged twice: the request arrived, the reply was lost, and the retry charged again.
- **Retrying with an idempotency key gives the right answer**: every order charged exactly once, from the server's point of view, even though the network lost hundreds of messages. One order still shows as "gave up" to the client while the server charged it; a reconciliation job that compares the two sides catches that rare case.

### Designing for partial failure

The defences follow from the ambiguity:

- **Every remote call has a timeout**, chosen from the latency budget, so silence becomes a decision instead of a hang ([[d7-timeouts-deadlines]]).
- **Retries are safe only for idempotent operations.** Reads are naturally idempotent; writes need idempotency keys or conditional updates. Retries need limits, exponential backoff and jitter so they do not multiply load during an outage ([[d7-retry-strategies]]).
- **State the delivery guarantee.** Most systems choose **at-least-once** delivery plus deduplication, because exactly-once delivery across a network is not achievable in general ([[d4-delivery-semantics]]).
- **Reconcile.** For money and inventory, periodically compare the records of both sides and fix differences.
- **Design for degraded operation**, so the parts that work keep working while others fail — the subject of [[d4-fault-tolerance]].

```quiz
Q: A client sends "transfer 100 EUR from A to B" and gets a timeout. Which response is correct?
- [ ] Report the transfer as failed, because there was no success response
- [ ] Retry immediately with a new request, because timeouts mean the request was lost
- [x] Treat the outcome as unknown: retry with the same idempotency key (or query the transfer's status) so the server can return the original result if it already ran
- [ ] Assume success, because most requests succeed
> A timeout tells you nothing about whether the transfer happened: the request or the reply may have been lost, or the server may still be working. Reporting failure risks a transfer the user does not know about; retrying with a new request risks doing it twice; assuming success risks losing it. Reusing the idempotency key (or asking for the status by ID) turns the ambiguity into a definite answer.
```

## Single Points of Failure {#d4-spof}

A **single point of failure (SPOF)** is any component, resource or dependency whose failure alone stops the whole system (or a critical function of it). It does not have to be a server: a single DNS provider, one TLS certificate, one configuration service, one network link, one region, one engineer who alone knows how to restore the database — each is a SPOF if its loss stops the service. Finding and removing SPOFs is the first step of availability work, because no amount of redundancy elsewhere compensates for one.

### How to find them

The method from [[d4-redundancy-every-tier]] still applies: trace each critical request through the architecture and ask of every component, "if this single instance disappeared now, would the request fail?". Do it for the write path, the read path and the *operational* paths too — deploying, failing over, restoring from backup. Then look for the ones that are not on the diagram:

- **Shared infrastructure**: DNS, the identity provider, the secrets store, the container registry, the configuration service, the network between zones. Deploys and restarts often depend on these even when steady-state traffic does not.
- **Expiry-based resources**: TLS certificates, API keys, domain registrations. They fail all at once, everywhere, on a date.
- **Control planes**: the system that schedules containers or performs failover. If failover itself depends on something that is down, it does not happen.
- **Human and process SPOFs**: one person with the access or knowledge to recover; a runbook nobody has tested.

### Failure domains

A **failure domain** is a set of components that can fail together because they share something: a host (shared CPU and power supply), a rack (shared top-of-rack switch and power), an availability zone (shared building, power and cooling), a region (shared geography and regional control plane), and a software version (shared bugs). Removing a SPOF means placing copies in *different* failure domains at the level you need to survive.

```mermaid title="Redundancy only helps across failure domains"
flowchart TB
    subgraph RegionX ["Region"]
        subgraph ZA ["Zone A"]
            A1["App"] 
            DB1[("DB primary")]
        end
        subgraph ZB ["Zone B"]
            A2["App"]
            DB2[("DB standby")]
        end
        CFG["Config service (one instance)"]
    end
    A1 --> CFG
    A2 --> CFG
    DB1 -->|"replicates"| DB2
```

What to notice: app servers and the database survive a zone loss, but both app servers read their configuration from one service in one place. If that service is down when the apps restart, neither app can start — a SPOF hiding behind a redundant-looking diagram. The fix is to run the config service redundantly *and* have apps start from a cached last-known-good configuration.

### Not every SPOF must go

Removing a SPOF costs money and complexity. A design should list its SPOFs and make an explicit choice for each: remove it, reduce its impact (degrade instead of fail), or accept it with a documented reason and a recovery plan. A single region is a SPOF that most companies accept, because multi-region costs are high and region-wide outages are rare; an internal reporting database with no standby may be acceptable if a few hours of downtime cost little. [[d7-spof]] goes further into reviewing designs for SPOFs.

```quiz
Q: A service runs 9 app servers across 3 zones, a database with a synchronous standby in another zone, and a managed multi-zone load balancer. All app servers fetch a signing key from one secrets server at startup and cache it. Which statement is most accurate?
- [ ] There is no single point of failure, because every tier has copies
- [x] The secrets server is a SPOF for starting or restarting app servers, even though steady-state traffic does not touch it
- [ ] The load balancer is the only SPOF
- [ ] The database standby makes the secrets server irrelevant
> In steady state the cached key means the secrets server is not on the request path, so a quick trace of requests misses it. But during a deploy, an autoscaling event or a zone failover — exactly when you need new servers — they cannot start without it. SPOF reviews must include operational paths such as startup, deploys and failover, not only the request path.
```

## Fault Tolerance, Redundancy & Graceful Degradation {#d4-fault-tolerance}

**Fault tolerance** is the ability of a system to keep providing its service when some of its components fail. It rests on three ideas. **Redundancy** means having spare copies — of servers, data, network paths or whole sites — so that another can take over. **Failure containment** means stopping one failure from spreading to other parts. **Graceful degradation** means that when something cannot be saved, the system loses the least important functions first and keeps the core working. A fault-tolerant design says, for each likely fault, which of these it relies on.

### Redundancy: active and standby

| Pattern | How it works | Failover time | Cost | Main risk |
|---|---|---|---|---|
| Active-active | All copies serve traffic; losing one shifts its share to the rest | Near zero (balancer stops routing) | Must hold spare capacity on every copy | Copies of *state* must stay consistent |
| Hot standby | Standby runs and receives replicated data, ready to take over | Seconds to a minute | A second full copy that serves nothing | Promotion logic and split brain |
| Warm standby | Standby runs at small scale; scaled up on failover | Minutes | Lower | Scale-up may be slow or fail under pressure |
| Cold standby / backups | Resources created and data restored when needed | Hours | Lowest | Restore may be untested or too slow |

Stateless tiers are naturally active-active: any app server can take any request. Stateful tiers — databases, queues, leaders — are harder, because only one copy may accept writes at a time unless the system is built for multi-writer conflict handling ([[d4-single-multi-leader]]). Their failover needs a decision about which copy is now authoritative, and a way to stop the old one from continuing to act as leader (**fencing**, [[d4-split-brain-fencing]]).

Two sizing rules matter. **N+1** (or N+2) means running one (or two) more instances than the load needs, so that losing one does not overload the rest. And the spare capacity must be **already running** where possible: a failover plan that depends on launching new resources during a zone outage competes with every other customer doing the same thing. Designs that keep working without needing to change anything during a failure are sometimes called **statically stable**.

### Containment: stop the spread

Most large outages are not one failure but a chain. Containment breaks the chain:

- **Timeouts** stop slow dependencies from holding resources forever ([[d7-timeouts-deadlines]]).
- **Circuit breakers** stop calling a dependency that is failing, giving it room to recover ([[d7-circuit-breakers]]).
- **Bulkheads** give different kinds of work separate thread pools, connection pools or even separate clusters, so one flooded workload cannot exhaust resources others need ([[d7-bulkheads]]).
- **Load shedding and backpressure** reject excess work early rather than letting queues grow until everything times out ([[d7-load-shedding]]).
- **Cells and blast-radius limits** split users across independent copies of the whole stack, so a bad deploy or a poison request affects only one cell's users ([[d7-cell-architecture]]).

### Graceful degradation

When a dependency is down, ask what the user can still be given. Typical degradation levels, from mildest:

1. **Hide an optional feature** — no recommendations or reviews on the product page.
2. **Serve stale data** — cached prices or timelines from a few minutes ago, labelled if necessary ([[d7-fallbacks]]).
3. **Read-only mode** — browsing works, changes are refused with a clear message.
4. **Queue writes for later** — accept orders into a durable queue and confirm by email when processing resumes.
5. **Static fallback** — a simple page from a CDN explaining the outage.

Each level must be designed and tested in advance; a fallback that has never run in production usually fails when needed. Deciding which features are core and which can be dropped is a product decision as much as an engineering one, and belongs in the requirements ([[d4-scope-assumptions]]).

```quiz
Q: A ride-hailing app's pricing service fails during peak. Which fallback best preserves availability without misleading users or losing money?
- [ ] Return a 500 error for all ride requests until pricing recovers
- [ ] Charge every ride a price of zero so trips can continue
- [x] Use the last cached price for each area, cap the surge multiplier, show the price as an estimate, and reconcile later
- [ ] Retry the pricing service in a tight loop until it answers
> A cached, capped estimate keeps the core function (booking rides) working and tells the user the truth about the price's status, with reconciliation fixing differences afterwards. Failing everything throws away availability; charging zero loses money; tight retry loops add load to a failing service and can delay its recovery.
```

## Availability Math & Dependency Composition {#d4-availability-math}

**Availability math** is the arithmetic of combining the availability of components into the availability of the whole system. Components a request needs *all* of are in **series**, and their availabilities multiply, so the whole is less available than any part. Copies where *any one* is enough are in **parallel**, and their unavailabilities multiply, so the whole is more available than any part. Groups where at least **k of n** copies must work (quorums) fall in between. These rules let you predict a design's availability before building it — as long as you remember the assumption they all make: that failures are independent.

### The rules

- **Series** (all needed): A = A₁ × A₂ × … × Aₙ. Two 99.9% components: 0.999 × 0.999 = 99.8%.
- **Parallel** (any one enough): A = 1 − (1 − A₁) × (1 − A₂) × … Two 99.9% copies: 1 − 0.001² = 99.9999%.
- **k of n** (at least k of n identical copies, each with availability a): sum the probabilities of exactly k, k+1, …, n copies being up, using the binomial formula. A 3-node database cluster that needs a majority (2 of 3) of 99.9% nodes is about 99.9997% available.
- **Optional dependency with a working fallback**: if the system can serve without it, it is removed from the series product. This is often the cheapest availability gain in a design.
- **Fan-out**: a request that needs n services in series multiplies n availabilities. 30 services at 99.95% each give 0.9995³⁰ ≈ 98.5% — over five days a year of failure, built from parts that each look excellent.

### Hands-on: a checkout's availability

The program below computes the availability of a checkout request built from an app tier of three servers (any one enough), a 3-node database that needs 2 of 3, an external payments provider and a fraud check. It then shows the effect of making the fraud check optional, the cost of a 30-service chain, and the MTBF/MTTR relationship from [[d4-reliability-vs-availability]]. All component figures are assumptions for the exercise.

```js title="availability-math.js"
// Availability arithmetic for a checkout request. Every figure is an assumption.
const MIN_PER_YEAR = 365 * 24 * 60;
const series = (...a) => a.reduce((x, y) => x * y, 1);              // all needed
const parallel = (...a) => 1 - a.reduce((x, y) => x * (1 - y), 1);   // any one is enough
function kOfN(k, n, a) {                                             // at least k of n up
  let p = 0;
  const choose = (n, r) => { let c = 1; for (let i = 1; i <= r; i++) c = (c * (n - r + i)) / i; return c; };
  for (let up = k; up <= n; up++) p += choose(n, up) * a ** up * (1 - a) ** (n - up);
  return p;
}
function show(label, a) {
  const down = (1 - a) * MIN_PER_YEAR;
  const text = down >= 120 ? `${(down / 60).toFixed(1)} hours` : `${down.toFixed(1)} minutes`;
  console.log(`${label.padEnd(44)} ${(a * 100).toFixed(5).padStart(9)}%  ${text.padStart(13)} down/year`);
}

const server = 0.995, db = 0.999, payments = 0.998, fraud = 0.99;
show('one app server', server);
show('three app servers, any one enough', parallel(server, server, server));
show('database replicas: 2 of 3 must be up', kOfN(2, 3, db));
show('payments provider (external)', payments);
show('fraud check (external)', fraud);
const appTier = parallel(server, server, server);
const dbTier = kOfN(2, 3, db);
show('checkout, fraud check required', series(appTier, dbTier, payments, fraud));
show('checkout, fraud check optional (fallback)', series(appTier, dbTier, payments));
// A page that needs 30 internal services, each 99.95%, all required:
show('30 required services at 99.95% each', 0.9995 ** 30);
// Mean time between failures (MTBF) and mean time to repair (MTTR):
const mtbfHours = 2000, mttrHours = 2;
show('MTBF 2000 h, MTTR 2 h', mtbfHours / (mtbfHours + mttrHours));
show('same MTBF, MTTR cut to 10 minutes', mtbfHours / (mtbfHours + 10 / 60));
```

```output
one app server                                99.50000%     43.8 hours down/year
three app servers, any one enough             99.99999%    0.1 minutes down/year
database replicas: 2 of 3 must be up          99.99970%    1.6 minutes down/year
payments provider (external)                  99.80000%     17.5 hours down/year
fraud check (external)                        99.00000%     87.6 hours down/year
checkout, fraud check required                98.80169%    105.0 hours down/year
checkout, fraud check optional (fallback)     99.79969%     17.5 hours down/year
30 required services at 99.95% each           98.51082%    130.5 hours down/year
MTBF 2000 h, MTTR 2 h                         99.90010%      8.8 hours down/year
same MTBF, MTTR cut to 10 minutes             99.99167%   43.8 minutes down/year
```

- **Redundancy makes the app and database tiers almost irrelevant** — on paper. Three 99.5% servers in parallel are down about 4 seconds a year (printed as 0.1 minutes); a 2-of-3 database about 1.6 minutes. Capacity is a separate check: "any one enough" assumes one server can carry all the load, which is rarely true. In practice, the right model is "enough servers to carry peak", a k-of-n calculation.
- **External dependencies in series dominate.** The checkout is 98.8% available — 105 hours a year — almost entirely because of the payments provider and the fraud check, which you cannot make redundant by adding servers.
- **Making one dependency optional is worth more than any amount of server redundancy.** With a fallback for the fraud check (approve small orders and review them later, for example), availability rises to 99.80%, saving about 87 hours a year.
- **Chains of "good" services are bad.** Thirty required services at 99.95% each give 98.5%. This is the availability argument against long synchronous call chains in microservice designs ([[d7-monolith-vs-microservices]]).
- **Repair speed is as strong a lever as failure rate.** Cutting MTTR from 2 hours to 10 minutes moves the same component from three nines to nearly four.

### Hands-on: when copies fail together

Every formula above assumes independent failures. The second program checks that assumption by simulating 100 years minute by minute: two replicas, either of which can serve, each failing about once a month and taking 4 hours to repair. Scenario B adds a **shared cause** — a bad configuration push or a zone outage — that takes both down together about four times a year for an hour.

```js title="correlated-failures.js"
// A hundred simulated years, minute by minute. Two replicas, either can serve.
// Each replica fails on its own about once a month and takes 4 hours to fix.
// Scenario B adds a shared cause (a bad config push, a zone outage) that
// takes down BOTH replicas about 4 times a year for an hour.
function mulberry32(seed) {
  return function () {
    seed |= 0; seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const MINUTES = 100 * 365 * 24 * 60;
const MTBF = 30 * 24 * 60, MTTR = 4 * 60;          // minutes
const SHARED_PER_YEAR = 4, SHARED_LEN = 60;

function simulate(shared) {
  const rand = mulberry32(1234);
  const downUntil = [0, 0];                         // replica i is down while t < downUntil[i]
  let sharedUntil = 0, oneDown = 0, bothDown = 0;
  for (let t = 0; t < MINUTES; t++) {
    for (let i = 0; i < 2; i++) {
      if (t >= downUntil[i] && rand() < 1 / MTBF) downUntil[i] = t + MTTR;
    }
    if (shared && t >= sharedUntil && rand() < SHARED_PER_YEAR / (365 * 24 * 60)) {
      sharedUntil = t + SHARED_LEN;
    }
    const aDown = t < downUntil[0] || t < sharedUntil;
    const bDown = t < downUntil[1] || t < sharedUntil;
    if (aDown) oneDown++;                           // replica A on its own
    if (aDown && bDown) bothDown++;                 // the service is down
  }
  return { single: 1 - oneDown / MINUTES, pair: 1 - bothDown / MINUTES, bothDown };
}
const fmt = (a) => (a * 100).toFixed(4) + '%';
const predictedSingle = MTBF / (MTBF + MTTR);
console.log(`formula: single ${fmt(predictedSingle)}, pair if independent ` +
  `${fmt(1 - (1 - predictedSingle) ** 2)}`);
for (const [label, shared] of [['A: independent failures only', false],
                               ['B: plus a shared cause      ', true]]) {
  const r = simulate(shared);
  console.log(`${label}  single ${fmt(r.single)}  pair ${fmt(r.pair)}  ` +
    `(pair down ${(r.bothDown / 100 / 60).toFixed(1)} h/year)`);
}
```

```output
formula: single 99.4475%, pair if independent 99.9969%
A: independent failures only  single 99.4265%  pair 99.9969%  (pair down 0.3 h/year)
B: plus a shared cause        single 99.3735%  pair 99.9508%  (pair down 4.3 h/year)
```

- **With independent failures, the formula is right.** The simulated pair (99.9969%) matches 1 − (1 − a)² exactly: the pair is down only about 20 minutes a year, when both replicas happen to be broken at once.
- **A small shared cause wipes out most of the benefit.** Four one-hour shared events a year — a cause much rarer than each replica's own failures — take the pair from about 0.3 hours down a year to 4.3 hours. The pair's availability is now set almost entirely by the shared cause, not by the replicas.
- **The lesson for design**: the availability of redundant copies is bounded by what they share. That is why copies are spread across zones, deploys are staged so a bad version never reaches every copy at once ([[d7-production-readiness]]), and critical systems avoid sharing even configuration pipelines. When you quote a parallel-availability number, say what you assumed was independent.

### Using the math in a design

A practical procedure: draw the request path; mark each component as required or optional; group copies into parallel or k-of-n blocks; multiply the blocks in series; then list the shared causes (zone, region, deploy pipeline, DNS, identity provider) and treat each as an extra component in series. The result is an *upper bound* on availability; real incidents from software and human error usually land below it. Compare it with the SLO, and spend effort on the factor that dominates — usually an external dependency, a long chain, or a shared cause, rarely the number of servers. [[d7-availability-calc]] applies this to full architectures.

```quiz
Q: A request needs an API gateway (99.99%), an auth service (99.95%), and a product service backed by a database with automatic failover between two copies, each 99.9%, with failover that works 99% of the time. Roughly what is the request's availability, ignoring shared causes?
- [ ] About 99.99%, because the database is redundant
- [x] About 99.94%, dominated by the auth service
- [ ] About 99.8%, because the two database copies multiply in series
- [ ] Exactly 99.9%, the weakest component's availability
> The database pair fails when the primary is down and failover does not save it. The primary is down 0.1% of the time; failover fails 1% of those times, and both copies are down together about 0.0001%: unavailability ≈ 0.001 × 0.01 + 0.000001 ≈ 0.000011, so the database tier is about 99.999%. Series: 0.9999 × 0.9995 × 0.99999 ≈ 0.9994, about 99.94%. Redundant tiers do not multiply in series, and the auth service — a single required dependency — dominates.
```

## Failure walkthroughs

### The primary database dies

A service with stateless app servers in three zones, a PostgreSQL primary in zone A with a synchronous standby in zone B and an asynchronous replica in zone C, and an automatic failover manager.

1. **t = 0** — the primary's host fails. In-flight transactions are lost; their clients get connection errors. Writes stop. Reads that go to replicas continue.
2. **t = 0–15 s** — the failover manager misses heartbeats. It waits a few intervals so that a short network hiccup does not trigger a failover (a false positive would cause an unnecessary outage, or worse, two primaries).
3. **t ≈ 15 s** — it fences the old primary (cuts it off from storage or revokes its lease, so it cannot accept writes if it comes back) and promotes the synchronous standby, which has every committed transaction.
4. **t ≈ 20–30 s** — the service's database endpoint (a DNS name or proxy) points to the new primary. App servers' connection pools discover broken connections and reconnect. Requests that were retried with idempotency keys succeed; others reported errors.
5. **Afterwards** — the cluster runs with one fewer copy until the old host is replaced. A second failure in this window would be serious, so rebuilding redundancy is part of the incident, not an afterthought.
6. **What the design traded**: synchronous replication meant no committed data was lost (recovery point zero) at the cost of slower writes during normal operation; about 30 seconds of write unavailability (recovery time) was accepted. [[d7-rto-rpo]] treats these two numbers in depth.

### A bad configuration reaches every server

1. **t = 0** — a configuration change with a typo is pushed to all 60 app servers at once. Each reloads it and begins rejecting requests.
2. **t = 0–60 s** — all copies fail together; zone redundancy does not help, because the fault is in the one thing they share: the configuration. Health checks fail everywhere and the balancer may fail open, sending traffic to servers that cannot serve it.
3. **t ≈ 5 min** — alerts fire, an engineer identifies the change and rolls it back; recovery depends entirely on how fast rollback is.
4. **What would change the outcome**: staged rollout (one server, then one zone, then the rest, with automatic checks between stages) would have limited the blast radius to one server; validation of the configuration before pushing would have caught the typo; and a fast, practised rollback cuts MTTR. This is the most common shape of real outages, and it is why reliability work spends so much effort on change management.

## In real systems

Teams express availability as SLOs on request-based SLIs, measured at the load balancer or from synthetic clients, and manage the gap with error budgets: when the budget is spent, reliability work takes priority over features ([[d7-slo]], [[d7-error-budgets]]). Contracts with customers (SLAs) are set looser than internal SLOs so that the company finds out about problems before it owes refunds ([[d7-sla]]).

Large operators design around failure domains explicitly: instances spread across zones, data replicated across zones synchronously and across regions asynchronously, and deploys staged one zone or cell at a time. They run **game days** and chaos experiments — deliberately killing instances, cutting network links or failing over databases in controlled conditions — because recovery procedures that are never exercised do not work when needed. And every significant incident ends in a blameless postmortem that asks which failure class it was, why detection took as long as it did, and which shared cause turned a small fault into a large outage.

The pattern in published postmortems across the industry is consistent: hardware failures are mostly absorbed by redundancy, and the outages that reach users are dominated by software changes, configuration changes, overload and dependencies — correlated causes that redundancy alone does not address.

## Trade-offs and alternatives

| Approach | Latency | Consistency | Cost | Complexity | Failure behaviour | Choose this when... |
|---|---|---|---|---|---|---|
| Single instance plus backups | Lowest | Simple | Lowest | Lowest | Down for hours on failure; data since last backup lost | Internal tools, low stakes, downtime acceptable |
| Active-passive (hot standby) | Unchanged; sync replication adds write latency | Strong if replication is synchronous | ~2× for the stateful tier | Moderate (failover, fencing) | Seconds to a minute of unavailability on failover | Stateful primaries such as relational databases |
| Active-active within a region | Unchanged | Easy for stateless tiers; hard for shared state | N+1 spare capacity | Moderate | Losing a copy is nearly invisible | Stateless services; the default for app tiers |
| Multi-zone everything | +~1 ms per cross-zone hop | Sync replication across zones is practical | Cross-zone traffic and spare capacity | Moderate | Survives a zone loss | Most production services |
| Multi-region active-passive | Unchanged for most users | Async replication: recent writes may be lost on failover | High | High | Minutes of failover; some data loss possible | Must survive region loss; can accept short outage |
| Multi-region active-active | Low for users everywhere | Conflicts or global coordination needed | Highest | Highest | Region loss nearly invisible if capacity holds | Global products with strict availability and latency targets |
| Graceful degradation | Often lower during incidents (less work) | May serve stale data | Low to moderate | Moderate (fallbacks must be tested) | Partial service instead of outage | Almost always, for optional features |

## Common mistakes

**Confusing availability with reliability.** A system that answers quickly with wrong data is available and unreliable. State both requirements.

**Multiplying parallel availabilities without stating independence.** Two copies on the same deploy pipeline, the same zone or the same configuration are not independent; the formula overstates their availability, sometimes by orders of magnitude.

**Forgetting external and shared dependencies.** DNS, identity, payments, certificates and the deploy system are in series with everything. They usually dominate the result.

**Counting redundancy without capacity.** Three servers "in parallel" protect availability only if the survivors can carry the load. Size for N+1 at a safe utilisation.

**Treating a timeout as a failure.** A timeout means "unknown". Retrying without idempotency causes duplicates; giving up silently loses work.

**Deep health checks and liveness probes on shared dependencies.** They turn a dependency blip into a fleet-wide removal or restart ([[d4-health-check-routing]]).

**Never testing failover and fallbacks.** Untested recovery paths fail. Exercise them regularly.

**Ignoring MTTR.** Teams chase more redundancy when faster detection, rollback and automated failover would buy more availability for less.

## Interview perspective

Availability questions test whether you think about failure systematically or hope it will not happen. Interviewers expect numbers, failure walkthroughs and trade-offs.

> [!INTERVIEW] What a strong answer sounds like
> "The target is 99.95% for reads and 99.9% for writes. App servers are stateless across three zones, sized N+1 per zone so losing a zone keeps us under 70% CPU. The database has a synchronous standby in a second zone with automatic, fenced failover, so a primary loss costs about 30 seconds of writes and no data. Payments is an external dependency in series, so I'd queue orders when it's down and confirm by email — that takes it off the critical path. The biggest remaining risk is a bad deploy, so rollouts go one zone at a time with automatic rollback."

Questions you may be asked, and what a strong answer covers:

- **"What does 99.99% availability mean in practice?"** About 53 minutes a year or 4.3 minutes a month; no human can be in the recovery loop; the SLI definition (time- or request-based, what counts as success).
- **"Availability versus reliability?"** Ready to serve versus doing the right thing over time; examples of each without the other; durability as a third property.
- **"How would you make this design highly available?"** Find SPOFs including hidden ones, redundancy across failure domains, failover with fencing for stateful tiers, containment, graceful degradation, MTTR reduction.
- **"Compute the availability of this path."** Series multiply, parallel multiply unavailabilities, k-of-n binomial; optional dependencies removed; state independence and shared causes.
- **"What happens when the database primary dies?"** Detection, fencing, promotion, reconnection, retries with idempotency, the RPO/RTO trade of sync versus async replication.
- **"A request times out — what do you do?"** Unknown outcome; idempotency keys; bounded retries with backoff and jitter; reconciliation.

Follow-ups interviewers push on: "What if both zones share a dependency?", "How do you avoid split brain on failover?", "What do users see during the outage?", "How would you test this?" (game days, chaos experiments), and "Which nine is worth paying for?" (cost versus business impact).

Mistakes that cost candidates: claiming "no single point of failure" without checking DNS, config, auth and deploys; quoting parallel availability as if failures were independent; designing only for crashes and not for slowness; and ignoring what users experience during degradation.

## Practice

### Easy: nines and budgets

(a) How much downtime does 99.95% allow in a 30-day month? (b) A service had 2 incidents in a quarter, of 25 and 40 minutes. Did it meet a 99.9% quarterly target? (c) A component has MTBF 500 hours and MTTR 30 minutes. What is its availability?

> [!HINT] Hint
> Downtime = (1 − availability) × period. A quarter is about 91 days. For (c), use MTBF ÷ (MTBF + MTTR) in the same units.

> [!HINT] Solution
> (a) 0.0005 × 30 × 24 × 60 = **21.6 minutes**. (b) A 91-day quarter has 131,040 minutes; 99.9% allows 0.001 × 131,040 ≈ **131 minutes**. 25 + 40 = 65 minutes, so **yes**, with about half the budget left. (c) 500 ÷ (500 + 0.5) = **99.90%**. Halving MTTR to 15 minutes would give 99.95% without any change in failure rate.

### Medium: find the SPOFs and fix the math

An internal API runs on 4 app servers in one zone behind one NGINX instance, using one PostgreSQL server with nightly backups, one Redis instance for sessions, and calls a third-party address-validation API (99.5%) on every signup. Assume each self-hosted component is 99.9% available and independent. (a) List the SPOFs. (b) Estimate the signup path's availability. (c) Propose changes, in priority order, and estimate the new availability.

> [!HINT] Hint
> Every single-instance component on the path is a SPOF, and so is the single zone. Multiply series components; parallel copies multiply unavailabilities. Ask whether address validation must block signup.

> [!HINT] Solution
> (a) SPOFs: the NGINX instance, the PostgreSQL server, the Redis instance, the single zone (all four app servers share it), and the address-validation API on the signup path. The app tier is not a SPOF at the instance level, as long as three servers can carry the load. (b) Path ≈ NGINX × app tier × PostgreSQL × Redis × validation ≈ 0.999 × ~1 × 0.999 × 0.999 × 0.995 ≈ **99.2%**, about 70 hours a year — dominated by the validation API, then the three single instances (zone failures would lower this further). (c) In priority order: **1. Make validation optional** — accept the signup, validate asynchronously and flag bad addresses — removing 0.995 from the product (→ about 99.7%). **2. Database standby** with automatic failover in a second zone (→ PostgreSQL tier ≈ 99.999%). **3. A second balancer** (an active-passive pair or a managed balancer) and **Redis with a replica** (or move sessions to signed tokens). **4. Spread app servers over two or three zones.** With those, the self-hosted tiers each approach 99.99%+ and the path reaches roughly **99.97%**, now limited by shared causes such as deploys — which staged rollouts address.

### Hard: choose a redundancy strategy under a budget

A payments ledger must offer 99.99% availability for writes and must never lose an acknowledged transaction. Today it runs one primary database (MTBF 4,000 hours, MTTR 3 hours for manual restore). Options: (A) add an asynchronous replica in another region with manual failover (MTTR 30 minutes); (B) add a synchronous standby in another zone of the same region with automatic fenced failover (MTTR 1 minute, failover success 99.5%); (C) do both. Compute the write availability of today's setup, A and B, judge each against both requirements, and recommend one. Assume failures of the two database copies are independent and ignore other components.

> [!HINT] Hint
> Availability = MTBF ÷ (MTBF + MTTR). When failover fails, you fall back to the slow repair path. Asynchronous replication can lose the last few acknowledged writes at failover; synchronous cannot.

> [!HINT] Solution
> **Today:** 4,000 ÷ 4,003 = **99.925%** — below 99.99%, about 6.6 hours down a year. **A:** each failure now costs 30 minutes: 4,000 ÷ 4,000.5 ≈ **99.9875%** — just under the target, and asynchronous replication means transactions acknowledged in the last moments before a failure may be lost on failover, violating "never lose an acknowledged transaction". **B:** each failure costs 1 minute when failover works (99.5%) and about 3 hours when it does not (0.5%): expected downtime per failure ≈ 0.995 × 1 + 0.005 × 180 ≈ 1.9 minutes; availability ≈ 4,000 ÷ (4,000 + 1.9 / 60) ≈ **99.9992%**, and synchronous replication loses no acknowledged writes. B meets both requirements. **Recommendation:** B, because it alone meets both requirements, at the cost of slightly higher write latency (each commit waits for the standby, about 1 ms within a region). Add A's cross-region asynchronous replica later as disaster recovery for a full region loss, accepting a small potential data loss in that rare case and documenting it ([[d7-disaster-recovery]]). Also note that these figures assume independence: the shared causes — the database software version, the region, the operator's runbook — need staged upgrades and failover drills, or the real number will be lower.

## Quick revision {#quick-revision}

- Availability = fraction of time (uptime ÷ total) or of requests (good ÷ valid) served correctly; define "good" (success, latency threshold, server-caused errors only).
- Nines: 99.9% ≈ 8.8 h/year, 43 min/month; 99.95% ≈ 4.4 h/year, 22 min/month; 99.99% ≈ 53 min/year, 4.3 min/month; 99.999% ≈ 5.3 min/year.
- Reliability = doing the right thing over time despite faults; availability = ready to serve; durability = stored data not lost. Each can exist without the others.
- Availability = MTBF ÷ (MTBF + MTTR). Cutting MTTR (detection, automatic failover, fast rollback) is usually cheaper than raising MTBF. Survival over time t ≈ e^(−t/MTBF) for constant failure rates.
- Failure classes: crash (crash-stop, crash-recovery), omission (lost messages), timing (slow, clock skew; fail-slow), Byzantine (arbitrary; needs 3f + 1 nodes vs 2f + 1 for crashes). Practical patterns: partitions, gray failure, split brain, corruption, cascades, correlated failures.
- Partial failure: a timeout means "unknown" — request lost, work done but reply lost, or still running. Defences: timeouts, idempotency keys, bounded retries with backoff and jitter, at-least-once plus dedupe, reconciliation. FLP: slow and dead are indistinguishable in a fully asynchronous system.
- SPOF = a single thing whose failure stops the service, including DNS, certificates, config, identity, control planes, people. Check request, deploy, startup and failover paths. Copies must be in different failure domains (host, rack, zone, region, software version).
- Fault tolerance = redundancy (active-active, hot/warm/cold standby; N+1; pre-provisioned capacity) + containment (timeouts, circuit breakers, bulkheads, shedding, cells) + graceful degradation (hide features, stale data, read-only, queue writes, static page).
- Math: series multiply; parallel A = 1 − Π(1 − Aᵢ); k-of-n binomial; optional dependencies with fallback drop out; n services in series: 0.9995³⁰ ≈ 98.5%.
- Correlated causes cap parallel availability; model shared causes as series components. The computed number is an upper bound.

## Key takeaways {#key-takeaways}

- Availability, reliability and durability are different promises; a design must state which it makes and how each is measured.
- Know your failure classes: crashes are the easy case, while slow, gray and correlated failures cause most real outages.
- In a distributed system a timeout means "unknown"; idempotency and reconciliation, not hope, make retries safe.
- Remove single points of failure across real failure domains, and look for the hidden ones on startup, deploy and failover paths.
- Series dependencies multiply downwards and parallel copies multiply unavailability, but only for independent failures — shared causes usually set the real limit.
- Fast recovery and graceful degradation often buy more availability than extra copies: design what users get when things break, and test it.
