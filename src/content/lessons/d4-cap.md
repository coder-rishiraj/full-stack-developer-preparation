---
summary: When data is copied to several machines, the copies can disagree, and the network between them can fail. This lesson teaches what "consistent" can precisely mean (linearizable, causal, session guarantees, eventual), what the CAP theorem really says and what it does not, how PACELC adds the everyday latency cost, and how to choose a consistency level per feature instead of per company.
difficulty: intermediate
minutes: 95
objectives:
  - Define linearizability, eventual consistency, causal consistency and the session guarantees, and give a user-visible anomaly that each one prevents
  - State the CAP theorem precisely, trace why a partition forces a choice, and correct the common "pick two of three" misreading
  - Use PACELC to explain the latency cost of strong consistency when the network is healthy, with numbers
  - Distinguish linearizability from serializability and say which one a given bug violates
  - Choose a consistency level per operation for a real product and justify it on latency, cost and failure behaviour
---

## Introduction

Suppose your app keeps three copies of every user's data on three servers, so that one dead machine cannot lose anything or take the app down. A user changes their display name. The change reaches one server first and the other two a few milliseconds later. For those few milliseconds, a reader asking different servers gets different answers. Now cut the network cable between two of the servers for ten minutes. One server cannot hear about changes made on the others. A request arrives at it. Should it answer with what it has, which may be out of date, or refuse to answer until it can check with the others?

Every replicated system has to answer that question, and the answer is a product decision, not a technical detail. A social app that refuses to show a profile because one data centre is cut off has failed its users. A ticketing system that sells the same seat twice because two data centres each thought the seat was free has also failed its users, in a different way. This lesson gives you the vocabulary to state precisely what a system promises, and the reasoning to choose those promises feature by feature.

The **CAP theorem** is the famous result in this space: during a network partition, a replicated system cannot be both perfectly consistent and always available. It is quoted constantly and misquoted almost as often. We will state it exactly, see why it is true with a two-line argument and a runnable simulation, and then move past it to the questions that matter more day to day: what does strong consistency cost when nothing is broken (**PACELC**), and which weaker guarantees (**read-your-writes**, **monotonic reads**, **causal consistency**) give users a sane experience without paying that full cost.

## Before you start

- **Why we copy data at all** — redundancy, failures and the vocabulary of availability. See [[d4-system-design-foundations]] and [[d4-availability]].
- **Requirements thinking** — choosing guarantees is part of the non-functional requirements. See [[d4-design-constraints]] and [[d4-non-functional-requirements]].
- **Latency numbers** — a same-region round trip is around a millisecond or less; crossing a continent or an ocean costs tens to over a hundred milliseconds. See [[d4-performance-fundamentals]].
- **Replication basics** help but are not required: this lesson describes copies abstractly. [[d4-replication]] teaches leaders, followers and quorums in depth and is the natural next lesson.

## The intuition: two branch offices and one phone line

Picture a small company with two branch offices, one in London and one in New York, that sell tickets to the same concert. Each office keeps its own paper ledger of which seats are sold. After every sale, the clerk phones the other office so both ledgers match. Most of the time the phone call takes seconds and nobody notices the gap.

Now the phone line goes dead for an hour. A customer walks into the London office and asks for seat 12A, which London's ledger shows as free. The clerk has exactly two choices:

1. **Sell it.** The customer is happy now. But New York might have sold 12A in the last hour, and nobody will know until the line comes back. Then one of the two customers has to be told their ticket is void.
2. **Refuse until the line is back.** No seat is ever sold twice. But London is closed for business for an hour, even though its clerk, ledger and building are all fine.

There is no third choice that is both safe and open. That is the CAP theorem in one scene: the dead phone line is a **network partition**, selling is choosing **availability**, and refusing is choosing **consistency**.

The analogy also shows the part people forget. On a normal day, when the line works, London still has to *phone New York before every sale* if it wants to be certain. Each sale takes a little longer. That everyday cost, latency paid for certainty, is what PACELC adds to CAP.

The analogy stops working in one place: real clerks can notice the phone is dead. A computer usually cannot tell a dead network from a slow one. It only sees that a reply has not arrived *yet*. That uncertainty is what makes distributed systems hard, and it is taught in [[d4-partial-failure]].

## Consistency {#d4-consistency}

In distributed systems, **consistency** describes what readers can observe relative to what writers have done, when the data lives in more than one place. A **consistency model** is a contract between the storage system and its users: "if you do these operations, you will only ever see results of this shape". A stronger model rules out more surprising results; a weaker model allows more, and in exchange the system can be faster, cheaper or stay up through more kinds of failure.

The word is overloaded, and mixing up its meanings is one of the most common interview mistakes. Keep three meanings apart:

| Where you meet it | What "consistency" means there |
|---|---|
| The C in ACID ([[c7-acid]]) | The application's invariants hold after each transaction (for example, an account balance never goes negative). A property of the application plus the database's constraints, not of replication. |
| The C in CAP | **Linearizability**: the system behaves as if there were one copy of the data and every operation took effect at a single instant. A property of replicated data. |
| "Consistency models" generally | The whole family of contracts for replicated or concurrent data: linearizable, sequential, causal, session guarantees, eventual. |

### A concrete picture of what can go wrong

Take one key, `name`, stored on three replicas. Alice changes it from `"Al"` to `"Alice"`. Her write lands on replica 1 at 10:00:00.000 and is copied to replicas 2 and 3 about 300 ms later. During those 300 ms:

- Alice refreshes her own profile, her request happens to hit replica 2, and she sees `"Al"`. She thinks the save failed and tries again. (A **read-your-writes** violation.)
- Bob refreshes twice. The first request hits replica 1 and shows `"Alice"`; the second hits replica 3 and shows `"Al"`. Time seems to run backwards for him. (A **monotonic reads** violation.)
- A background job reads `"Al"` from replica 3 and uses it to print a badge. The badge is wrong even though the write "succeeded" before the job ran. (A **linearizability** violation.)

All three anomalies come from the same physical fact, copies updated at different moments, but they hurt different people in different ways, and each has its own cure. That is why there is not one consistency model but a ladder of them.

### The ladder of models

```mermaid title="Consistency models from strongest to weakest (simplified)"
flowchart TB
  SS["Strict serializability: transactions + real-time order"] --> L["Linearizability: single copy, real-time order"]
  L --> SEQ["Sequential: one agreed order, not tied to real time"]
  SEQ --> CAU["Causal: cause before effect, everywhere"]
  CAU --> SES["Session guarantees: read-your-writes, monotonic reads"]
  SES --> EV["Eventual: copies converge once writes stop"]
```

Read the diagram top to bottom: each model rules out everything the one below it rules out, plus more. Session guarantees are drawn below causal because causal consistency implies all four of them; strictly, the models form a partial order, not a perfect line, but the simplification is safe for design work. The higher you go, the more coordination between replicas each operation needs, and coordination costs round trips.

| Model | Promise in one sentence | Typical mechanism |
|---|---|---|
| Linearizable | Once a write completes, every later read anywhere returns it or something newer. | A single leader that confirms it is still leader, or a consensus protocol such as Raft ([[d4-raft]]) |
| Sequential | All clients see operations in the same order, and each client's own operations stay in program order, but that order may lag real time. | Total-order broadcast of writes; ZooKeeper's guarantee for updates is close to this |
| Causal | If one operation could have influenced another, everyone sees them in that order; unrelated operations may be seen in different orders. | Dependency tracking with version vectors or logical clocks ([[d4-logical-clocks]]) |
| Session guarantees | Within one client's session: you see your own writes, and your view never goes backwards. | Sticky routing or version tokens |
| Eventual | If writes stop, all copies eventually become equal. | Asynchronous replication, anti-entropy, merge rules |

> [!IMPORTANT] Choose per operation, not per company
> Real products mix models. The ticket purchase in a booking app needs linearizable inventory; the event description on the same page can be minutes stale. "Our database is eventually consistent" or "we are a CP company" is rarely the right level of statement. "Seat reservation is linearizable; seat maps may be up to 5 s stale; a user always sees their own bookings" is.

```quiz
Q: A team says "our order service is consistent because every transaction preserves the rule that stock never goes below zero." Which kind of consistency are they describing?
- [ ] The C in CAP: every read sees the latest write
- [x] The C in ACID: application invariants hold after each transaction
- [ ] Eventual consistency: replicas converge over time
- [ ] Causal consistency: causes are seen before effects
> "Stock never goes below zero" is an application invariant, which is the ACID meaning of consistency. It says nothing about whether a read from a replica sees the latest write, which is what CAP's C (linearizability) is about. A system can preserve the invariant on its primary and still serve stale stock counts from replicas, so the two properties are independent and must be stated separately.
```

## Strong vs eventual consistency {#d4-strong-consistency}

**Strong consistency** is the informal name for the top of the ladder; in precise writing it usually means **linearizability**. **Eventual consistency** is the informal name for the bottom. Most design discussions start as a choice between these two, so it is worth seeing each one exactly and what it costs.

### Linearizability, precisely

A system is **linearizable** if every operation appears to take effect atomically at some single instant between the moment it was sent and the moment its response came back, and all clients agree on the resulting order. The definition is due to Herlihy and Wing (1990). Two consequences make it useful:

1. **Recency.** Once any client has seen a write complete, no client anywhere can read an older value afterwards. "Afterwards" means real time: if read B starts after write A finished, B sees A.
2. **One copy.** The system behaves as though there were exactly one copy of the data. You can reason about it as you would a single variable in memory guarded by a lock.

Linearizability is what makes these operations safe across machines:

- **Uniqueness constraints**: "register username `ada` only if nobody has it".
- **Locks and leader leases**: "I hold the lock" must be true for everyone at once, or two workers both think they own it ([[d4-split-brain-fencing]]).
- **Compare-and-set on money or stock**: "decrement stock only if it is still 1".

The cost is coordination. To answer a read with certainty, the replica serving it must know it has the latest value, which means either being the one leader that every write passes through (and confirming it still *is* the leader), or checking with a majority of replicas. Either way, operations wait for network round trips, and when the network splits, the replicas that cannot reach the majority must stop answering. We will measure both costs below.

### Eventual consistency, precisely

**Eventual consistency** promises one thing: if no new writes arrive, then after some unbounded time all replicas hold the same value. The term was popularised by Werner Vogels's writing on Amazon's systems in the late 2000s. It is a **liveness** property (something good eventually happens) and makes no **safety** promise (nothing bad happens in the meantime). In particular, it does not say *how long* "eventually" is, and it does not say *which* value the replicas converge to. If two writes conflicted, they may converge to either one, or to a merge.

What you buy with it is independence: every replica can answer every read and accept every write using only its own copy, so latency is local and a partition does not stop anyone. We return to how replicas converge in [[d4-eventual-consistency]].

### The same timeline under both models

| Time | Event | Linearizable store | Eventually consistent store |
|---|---|---|---|
| t0 | Alice writes `name = "Alice"`; the write is acknowledged | Every replica that will serve reads now has it, or will check before answering | One replica has it; others will get it soon |
| t0 + 10 ms | Bob reads `name` from a different replica | `"Alice"`, guaranteed | `"Alice"` or `"Al"` |
| t0 + 20 ms | Bob reads again | `"Alice"` | Could even be `"Al"` after `"Alice"` (a different replica) |
| t0 + 2 s | Anyone reads | `"Alice"` | Almost certainly `"Alice"` if replication is healthy, but no bound is promised |

### What strong consistency costs in numbers

Assume three replicas of a key in three regions: US East (the leader), US West and Europe. Assumed round-trip times, approximate and varying with providers and routes: US East to US West about 65 ms, US East to Europe about 80 ms, within a region about 1 ms.

- **Linearizable write via a majority (2 of 3)**: the leader writes locally and waits for the fastest other replica. Commit takes at least about 65 ms, the US West round trip.
- **Same write from a user in Europe**: the request first travels to the leader (about 80 ms round trip), then the leader waits for its majority (about 65 ms). Roughly 145 ms or more before the user sees success.
- **Asynchronous write, acknowledged by the leader alone**: about 1–5 ms, the local disk flush. The copies follow later.
- **Hot key ceiling**: if every update to one key is a read-then-compare-and-set that must finish before the next begins (a single counter for a flash sale, for example), each takes at least about 65 ms, so that key handles at most about 1,000 / 65 ≈ 15 updates per second. Many unrelated keys can still commit in parallel, so total throughput is fine; it is *contended* keys that suffer.

That 15-per-second figure is why designs for very hot counters split the counter into shards or switch to a mergeable counter (see [[d4-conflict-resolution]]).

```quiz
Q: A single global "seats remaining" counter for a concert is stored linearizably with replicas in three regions, and each purchase does read-check-decrement as one compare-and-set. The nearest majority round trip is 60 ms. Roughly what is the maximum purchase rate for that one counter, and what is a standard fix?
- [ ] About 60,000 per second; no fix needed
- [x] About 16 per second; split inventory into several independently locked pools or per-section counters
- [ ] About 1 per second; switch to eventual consistency for seat sales
- [ ] Unlimited, because compare-and-set operations run in parallel
> Each compare-and-set on the same key must complete before the next one can safely see its result, so they are serialised: 1,000 ms / 60 ms ≈ 16 per second. The fix keeps the strong guarantee but reduces contention, for example per-section counters or pre-split inventory pools, each a separate key. Switching seat sales to eventual consistency would allow overselling, which is the failure the business cares most about; "unlimited" ignores that operations on one key cannot overlap.
```

## Eventual consistency {#d4-eventual-consistency}

**Eventual consistency** means replicas may disagree for a while, but if writes stop, they converge to the same value. It is the default behaviour of asynchronous replication, of caches with expiry times, of the Domain Name System (DNS), of content delivery networks and of many NoSQL databases' faster settings. You use it whenever you read from a replica that might be behind, often without saying so.

### What it promises and what it does not

It promises **convergence**: no replica stays different forever, provided writes stop and the replicas can talk. It does not promise:

- **A time bound.** Usually replicas converge in milliseconds to seconds; under load, after a partition, or with a broken replication process, it can be minutes or hours. If your product needs a bound, you must monitor and alert on replication lag yourself ([[d4-replication-lag]]).
- **Which value wins.** If two writes to the same key happened concurrently on different replicas, the system needs a **convergence rule**. Common ones are *last writer wins* (keep the write with the higher timestamp, discard the other), *keep both and let the application merge*, and data types designed to merge automatically (CRDTs). [[d4-conflict-resolution]] compares them.
- **Any ordering within a session.** A single user may not see their own write, and may see newer then older data, unless the system adds session guarantees on top.

### How replicas converge

Systems combine three mechanisms, which [[d4-quorums]] explains in more detail:

- **Replication on write**: the receiving replica forwards each write to the others, usually in the background.
- **Read repair**: when a read contacts several replicas and notices one is behind, it writes the newer value back to it.
- **Anti-entropy**: a background process compares replicas (often using hash trees so only differing ranges are exchanged) and copies over whatever is missing.

### When it is the right choice

Eventual consistency is right when a stale read is harmless or self-correcting and availability or latency matters more. Like counts, view counts, recommendation lists, product descriptions, profile photos, a news feed and analytics dashboards are all classic cases. Ask the deciding question: **if a user sees a value that is a few seconds old, what is the worst thing that happens?** If the answer is "they see 1,203 likes instead of 1,205", eventual is fine. If the answer is "two people own the same seat" or "a withdrawn balance is spent twice", it is not.

> [!MISTAKE] "Eventually consistent" is not "a bit stale but otherwise normal"
> Eventual consistency on its own allows the user to not see their own write, to see data go backwards, and to see a reply before the message it replies to. Products built on it usually add session guarantees or causal consistency for exactly these reasons. Saying "we use eventual consistency" without saying which of those you add is an incomplete answer.

## The CAP theorem

Now we can state CAP precisely, because we have the vocabulary it needs.

### Where it comes from

Eric Brewer presented CAP as a conjecture in a keynote at the PODC conference in 2000. Seth Gilbert and Nancy Lynch published a formal proof in 2002. The proven version uses precise definitions that are narrower than the everyday words:

- **C, consistency**, means **linearizability** of reads and writes on a single piece of data.
- **A, availability**, means **every request received by a non-failing node must eventually get a non-error response**. Not "99.99% uptime": *every* node that is up must answer *every* request, with no time limit but also without refusing.
- **P, partition tolerance**, means the system keeps meeting its guarantees even when the network loses an arbitrary number of messages between nodes. A **partition** is the situation where some nodes are alive but cannot reach each other.

The theorem: **when a network partition occurs, a system cannot provide both C and A.** It must give up one of them for the duration of the partition.

### Why it is true

The argument is short enough to do in your head. Take two replicas, X and Y, and cut the link between them.

```mermaid title="A partition forces a choice"
sequenceDiagram
  participant C1 as Client 1
  participant X as Replica X
  participant Y as Replica Y
  participant C2 as Client 2
  Note over X,Y: network link X-Y is cut
  C1->>X: write v = 2
  X--xY: replicate v = 2 (lost)
  X-->>C1: OK (if X stays available)
  C2->>Y: read v
  Note over Y: Y cannot know about v = 2
  Y-->>C2: v = 1 (stale) or ERROR
```

What to notice: Y receives a read after X has acknowledged a write. Y has no way to learn about that write because every message to it is lost. If Y answers, it must answer `v = 1`, which breaks linearizability (the write completed before the read started, so the read should see it). If Y refuses or waits until the link returns, it breaks availability. Waiting forever is the same as not answering. No algorithm can escape this, because no algorithm can make information cross a link that drops every message.

### The misreading: "pick any two of three"

CAP is often drawn as a triangle where you "pick two": CA, CP or AP. That picture is misleading for two reasons.

**Partitions are not optional.** You do not choose whether your network fails; on any system with more than one machine, links do sometimes drop or delay messages long enough to look dropped. So P is not a feature you can trade away. The real statement is **"when partitioned, choose C or A"**. Outside a partition, a system can be both linearizable and fully available.

**"CA" does not describe a distributed system.** A single database server with no replicas is sometimes called CA. But clients can still be cut off from that server, and then those clients get no answer, so it is not available to them. What the single server really offers is *no replication to disagree*. Calling it CA hides the fact that it has a different failure mode (total outage when it dies), not a better one.

### More things CAP does not say

- **It says nothing about latency.** A system that answers every request after 30 seconds is "available" in CAP's sense. Real users disagree. PACELC (next section) fills this gap.
- **It only considers one kind of fault.** Crashed nodes, slow disks, bugs and clock errors are outside its model.
- **CAP availability is not operational availability.** A system that refuses writes in a minority partition (so "not available" in CAP terms) can still meet a 99.99% uptime target, because partitions are rare and short, and clients on the majority side are fine. Conversely, many systems marketed as "highly available" do not meet CAP's very strict definition.
- **The choice is per operation and can change over time.** One database can serve linearizable writes and stale-but-available reads at the same moment. Brewer's own 2012 retrospective, "CAP Twelve Years Later", makes the point that designers should manage partitions explicitly (detect them, decide per operation, and recover afterwards) rather than pick a label once.

> [!NOTE] Is CAP still useful?
> As a precise theorem it is narrow; researchers have since proved sharper results, and some authors argue it is best avoided in design discussions. As an interview and design-review tool it remains useful in one specific form: for each operation, *what should happen on the side of a partition that cannot reach the others?* Answer that, and you have done what CAP asks.

### Labelling real systems honestly

You will be asked "is X CP or AP?". The careful answer names the operation and configuration, because most real systems let you choose. Behaviour summarised below is from the products' documentation and can change between versions; treat it as a guide, not a guarantee.

| System and setting | Behaviour on the minority side of a partition | Rough label |
|---|---|---|
| etcd, ZooKeeper writes (consensus with a majority) | Minority members cannot commit writes | CP |
| etcd reads (default "linearizable" mode) | Must confirm with a majority, so fail on the minority side | CP |
| ZooKeeper reads (default) | Served locally by the connected server; may be stale; a `sync` call first makes them up to date | Not linearizable by default |
| Cassandra at consistency level `ONE` | Any reachable replica answers | AP |
| Cassandra at `QUORUM` with replication factor 3 | Needs 2 of 3 replicas; fails if it cannot reach them | Leans CP for availability purposes, but plain quorum reads and writes are still not linearizable (see [[d4-quorums]]) |
| DynamoDB default reads | Eventually consistent | AP-leaning |
| DynamoDB with `ConsistentRead` | Strongly consistent within a region (not offered on global secondary indexes) | CP-leaning |
| PostgreSQL primary with asynchronous standbys and automatic failover | During a partition the old primary may keep accepting writes that are later lost when a standby is promoted, unless fencing prevents it | Neither, precisely; needs fencing and synchronous replication to approach CP |

The last row is the one that surprises people. "SQL is CP" is a myth: a relational primary with asynchronous replicas and automatic failover can lose acknowledged writes, which no linearizable system may do.

### Hands-on: one partition, two behaviours

The simulation below has three replicas and a seat that can be claimed once. It cuts the network into `{A}` and `{B, C}`, sends Alice's claim to A and Bob's to B, then heals the partition. In **CP mode**, an operation needs a majority (2 of 3) of replicas it can reach. In **AP mode**, each replica answers from its own copy and the copies are merged afterwards with last-writer-wins.

```js title="cap-partition.js"
// Three replicas, one network partition, two ways to behave.
// CP: an operation needs a majority (2 of 3) of replicas it can reach.
// AP: every replica answers from its own copy; copies are merged after the partition heals.
const NODES = ['A', 'B', 'C'];

class Cluster {
  constructor(mode) {
    this.mode = mode;
    this.clock = 0;                                  // logical time, one tick per operation
    this.data = {};                                  // node -> { value, ts, writer }
    for (const n of NODES) this.data[n] = { value: 'free', ts: 0, writer: '-' };
    this.groups = [NODES];                           // who can talk to whom
  }
  partition(...groups) { this.groups = groups; }
  heal() {
    this.groups = [NODES];
    // anti-entropy: every replica adopts the newest version (last writer wins)
    const newest = NODES.map(n => this.data[n]).sort((x, y) => y.ts - x.ts)[0];
    for (const n of NODES) this.data[n] = { ...newest };
  }
  reachable(node) { return this.groups.find(g => g.includes(node)); }

  claim(node, user) {                                // "take the seat if it is free"
    this.clock++;
    const peers = this.reachable(node);
    if (this.mode === 'CP' && peers.length < 2) return 'ERROR: no majority, try later';
    const current = this.mode === 'CP' ? this.newestIn(peers) : this.data[node];
    if (current.value !== 'free') return `REFUSED: taken by ${current.value}`;
    const version = { value: user, ts: this.clock, writer: node };
    // CP writes to the whole majority it can see; AP writes to its own side of the split
    for (const p of peers) this.data[p] = { ...version };
    return `OK: seat is ${user}'s`;
  }
  read(node) {
    this.clock++;
    const peers = this.reachable(node);
    if (this.mode === 'CP' && peers.length < 2) return 'ERROR: no majority';
    return this.mode === 'CP' ? this.newestIn(peers).value : this.data[node].value;
  }
  newestIn(peers) { return peers.map(p => this.data[p]).sort((x, y) => y.ts - x.ts)[0]; }
}

for (const mode of ['CP', 'AP']) {
  const c = new Cluster(mode);
  const confirmed = [];
  console.log(`--- ${mode} ---`);
  c.partition(['A'], ['B', 'C']);
  console.log('partition: {A} | {B, C}');
  const r1 = c.claim('A', 'alice'); console.log(`alice claims via A -> ${r1}`);
  const r2 = c.claim('B', 'bob');   console.log(`bob   claims via B -> ${r2}`);
  if (r1.startsWith('OK')) confirmed.push('alice');
  if (r2.startsWith('OK')) confirmed.push('bob');
  console.log(`read via A -> ${c.read('A')}   read via C -> ${c.read('C')}`);
  c.heal();
  console.log('partition heals, replicas merge');
  const owner = c.read('A');
  console.log(`read via A -> ${owner}`);
  const broken = confirmed.filter(u => u !== owner);
  console.log(`confirmations sent: ${confirmed.join(', ') || 'none'};` +
    ` broken promises: ${broken.join(', ') || 'none'}`);
}
```

```output
--- CP ---
partition: {A} | {B, C}
alice claims via A -> ERROR: no majority, try later
bob   claims via B -> OK: seat is bob's
read via A -> ERROR: no majority   read via C -> bob
partition heals, replicas merge
read via A -> bob
confirmations sent: bob; broken promises: none
--- AP ---
partition: {A} | {B, C}
alice claims via A -> OK: seat is alice's
bob   claims via B -> OK: seat is bob's
read via A -> alice   read via C -> bob
partition heals, replicas merge
read via A -> bob
confirmations sent: alice, bob; broken promises: alice
```

Read the two runs side by side.

- **CP** turned Alice away with an error. That is the availability it gave up: replica A was healthy but useless to her. In exchange every confirmation it sent stayed true, and even a read on A was refused rather than risk a stale answer.
- **AP** answered everyone and both claims "succeeded". While partitioned, the two sides disagreed (A says alice, C says bob). After the merge, last-writer-wins kept Bob's later write, and Alice's confirmation became a **broken promise**: the system told her she had the seat and then took it away. The real cost of AP for this operation is the apology email, the refund and the support ticket.
- **The majority side kept working in CP mode.** Bob was served normally. CP does not mean "the whole system stops"; it means the side that cannot prove it has the latest data stops.

> [!TIP] Try changing it
> Change the partition to `c.partition(['A', 'B'], ['C'])` and send Bob's claim to C. Now Alice succeeds and Bob is refused in CP mode. Then change the claim operation into something that merges safely, such as adding to a set of "interested users", and notice that AP has no broken promises at all: whether AP is acceptable depends on whether the operation's conflicts can be merged.

```quiz
Q: During a partition, a CP-configured system refuses writes on the minority side. A product manager says "so CP systems have worse availability than AP systems". What is the most accurate response?
- [ ] Correct: CP systems are down whenever any node is down
- [ ] Wrong: CP systems are always more available because data is never lost
- [x] Only during partitions and only for clients stuck on the minority side; the majority side keeps serving, and measured uptime can still be very high
- [ ] Wrong: CAP says partitions never happen in a single data centre
> CAP's availability is a strict all-nodes, all-requests property. A CP system loses it only for operations that land on the side without a majority, only while the partition lasts. Clients that reach the majority are served, and partitions are usually rare and short, so operational availability (the fraction of successful requests over a month) can be excellent. Partitions do happen inside data centres too: switch failures, misconfigured firewalls and long garbage-collection pauses all look like partitions to the other nodes.
```

## PACELC: partition and normal-operation trade-offs {#d4-pacelc}

**PACELC** extends CAP to cover the time when nothing is broken. Daniel Abadi proposed it in 2010 and published it in IEEE Computer in 2012. It reads as a sentence: **if there is a Partition (P), choose between Availability (A) and Consistency (C); Else (E), choose between Latency (L) and Consistency (C).**

The second half is the part that matters most often, because systems spend nearly all their time without a partition. Even then, keeping replicas strongly consistent means each write (and, for some designs, each read) waits for other replicas to respond. That wait is network latency, and across regions it is tens to hundreds of milliseconds. A system that does not wait answers faster but may let readers see stale data. So the latency-versus-consistency trade-off is paid on *every* request, while the availability-versus-consistency trade-off is only paid during the rare partition.

### Reading a PACELC label

A system's label has two halves: what it does when partitioned (PA or PC) and what it does otherwise (EL or EC).

| Label | Meaning | Typical design | Example (default configuration; most are tunable) |
|---|---|---|---|
| PA/EL | Stay available in a partition; favour latency normally | Leaderless or multi-leader, asynchronous replication, local reads | Dynamo-style stores such as Cassandra at low consistency levels |
| PC/EC | Refuse on the minority side; pay latency for consistency normally | Consensus or synchronous replication, leader-confirmed reads | etcd, ZooKeeper writes, Google Spanner |
| PC/EL | Refuse in a partition, but use fast possibly-stale reads normally | Single leader; reads from asynchronous followers | A relational primary with read replicas, used that way |
| PA/EC | Stay available in a partition, but coordinate normally | Rare; systems that are strongly consistent normally but fall back to local answers when partitioned | Abadi's paper placed some configurations of MongoDB of that era here; treat this as historical |

Labels are a summary of *defaults*. Cassandra with `QUORUM` reads and writes moves toward EC; DynamoDB with strongly consistent reads moves toward EC for those reads. The useful habit is not memorising labels; it is asking of each operation: *does this read or write wait for other replicas, and how far away are they?*

### Worked estimate: what EC costs a global product

Assumptions: a profile service with users split evenly across US, Europe and Asia. 6,000 profile reads per second and 300 writes per second at peak. Replicas in all three regions. Approximate round trips: in-region 1 ms; US–Europe 80 ms; US–Asia 150 ms; Europe–Asia 200 ms.

**Option EL: every read from the local replica, writes go to a leader in the US and replicate asynchronously.**

- Reads: about 1–5 ms for everyone.
- Writes from US users: about 5 ms. From Europe: about 80 ms (to the US and back). From Asia: about 150 ms.
- Staleness: a reader in Asia may see a profile up to the replication lag old; typically about a second or less on a healthy link, more under load.

**Option EC: linearizable reads and writes via a majority of the three regions, leader in the US.**

- Writes: the leader waits for the nearest other region, Europe, about 80 ms, on top of the client's trip to the leader. US user: about 80 ms. Europe: about 160 ms. Asia: about 230 ms.
- Reads must also confirm with a majority (or go through the leader with a lease): a user in Asia pays at least the trip to the US, about 150 ms, on *every* page view.
- At 6,000 reads per second, two-thirds of them from outside the US, that is about 4,000 reads per second paying 80–150 ms of extra latency, to protect display names that could safely be a second stale.

The conclusion is the PACELC lesson: **strong consistency for profile display is paying a large, constant tax for a benefit nobody needs**. The same arithmetic for a bank transfer gives the opposite answer, because there the 150 ms is cheap compared with a wrong balance.

```quiz
Q: Which statement best captures what PACELC adds to CAP?
- [ ] Partitions can be avoided by buying a better network, so only latency matters
- [x] Even with no partition, stronger consistency costs latency on every operation, so systems also choose between latency and consistency in normal operation
- [ ] Systems must choose two of partition tolerance, availability, consistency and latency
- [ ] Latency and consistency are the same thing measured differently
> CAP only describes behaviour during a partition. PACELC adds the "else" case: when the network is fine, a strongly consistent operation still has to wait for other replicas, which costs latency, while a weakly consistent one can answer locally. Because partitions are rare and that latency is paid on every request, the else branch often dominates the decision. Partitions cannot be engineered away, and latency and consistency are separate properties that trade against each other.
```

## Read-your-writes, monotonic reads and session guarantees {#d4-session-guarantees}

**Session guarantees** are promises a system makes to *one client* about the sequence of operations that client performs, rather than about the whole system. They were defined by Terry and colleagues in 1994 for the Bayou project, which needed mobile clients to see sensible data while talking to whichever replica was nearby. They are popular in practice because they fix the anomalies users actually notice, at a fraction of the cost of linearizability.

There are four classic guarantees, plus one closely related property:

| Guarantee | Promise to the client | The bug it prevents |
|---|---|---|
| **Read-your-writes** | After you write, your later reads reflect that write (or something newer). | You save your bio, reload, and the old bio is back. |
| **Monotonic reads** | Once you have seen a version, you never later see an older one. | A comment appears, then disappears on refresh, then reappears. |
| **Monotonic writes** | Your writes are applied everywhere in the order you made them. | You rename a document then delete a paragraph; a replica applies the delete to the old version and the rename is lost. |
| **Writes-follow-reads** | A write you make after reading something is ordered after the thing you read. | You reply to a post; a replica receives your reply before the post. |
| **Consistent prefix reads** (from Kleppmann's terminology) | You see writes in an order that some real history could have produced, never effects without causes. | You see an answer before the question it answers. |

Writes-follow-reads and consistent prefix reads are really about causality, so they lead into the next section.

### How systems implement them

**Read from the leader after you write.** For a short window after a user writes (say 10 seconds), send that user's reads to the leader or primary, which always has the latest data. Simple and common. Its cost is extra leader load, estimated below, and it only covers data the user wrote, not data they read from elsewhere.

**Sticky routing.** Always send a given user to the same replica (for example by hashing the user ID). That replica's view only moves forward, so **monotonic reads** holds for free. It does not give read-your-writes on its own: the sticky replica may still be behind the leader. And it breaks when that replica fails and the user moves to another one that may be further behind.

**Version tokens (the most robust approach).** Every write returns a version: a log position, a timestamp from the leader, or a version vector. The client keeps the highest version it has written or read and sends it with each request. A replica that has not yet reached that version either waits until it has or forwards the request to one that has. This gives read-your-writes and monotonic reads together, across devices if the token is stored server-side with the session. Real examples: MongoDB's causally consistent sessions pass a cluster time with each operation; PostgreSQL exposes write-ahead log positions (log sequence numbers) that an application can compare against a replica's replay position.

### Hands-on: three routing policies under replication lag

In this simulation a user saves a new bio (version 2) and reloads four times, at 50, 150, 300 and 500 ms after the save. Reads go to one of two followers: `f1` usually catches up within 20–120 ms; `f2` is struggling and takes 100–900 ms. We run 1,000 users and count anomalies under three policies: pick a follower at random, stick to one follower per user, and carry a version token.

```js title="session-guarantees.js"
// One leader, two followers that lag behind it. A user saves a new bio (version 2),
// then reloads the page four times. Which version does each reload show?
function mulberry32(seed) {                       // small seeded random generator
  return function () {
    seed |= 0; seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const READ_TIMES = [50, 150, 300, 500];           // ms after the write
const SESSIONS = 1000;

// A follower shows version 2 only once its lag has passed.
function versionAt(lagMs, t) { return t >= lagMs ? 2 : 1; }

function run(policy, rand) {
  let ryw = 0, mono = 0, toLeader = 0;
  for (let s = 0; s < SESSIONS; s++) {
    const lag = { f1: 20 + rand() * 100, f2: 100 + rand() * 800 }; // f2 is struggling
    const sticky = s % 2 === 0 ? 'f1' : 'f2';     // stands in for hash(userId)
    let token = 2;                                 // the client saw its own write: v2
    let lastSeen = 0;
    for (const t of READ_TIMES) {
      const coin = rand() < 0.5 ? 'f1' : 'f2';
      const replica = policy === 'random' ? coin : sticky;
      let v = versionAt(lag[replica], t);
      // a follower older than the token cannot answer; the leader can
      if (policy === 'token' && v < token) { toLeader++; v = 2; }
      if (v < 2) ryw++;                            // user does not see their own edit
      if (v < lastSeen) mono++;                    // page went back in time
      lastSeen = Math.max(lastSeen, v);
      if (policy === 'token') token = Math.max(token, v);
    }
  }
  const reads = SESSIONS * READ_TIMES.length;
  console.log(`${policy.padEnd(7)}: own-write missing ${String(ryw).padStart(4)}/${reads}, ` +
    `went back in time ${String(mono).padStart(3)}, sent to leader ${toLeader}`);
}
for (const policy of ['random', 'sticky', 'token']) run(policy, mulberry32(42));
```

```output
random : own-write missing 1968/4000, went back in time 473, sent to leader 0
sticky : own-write missing 1955/4000, went back in time   0, sent to leader 0
token  : own-write missing    0/4000, went back in time   0, sent to leader 1955
```

What the numbers show:

- **Random routing** fails both ways. Nearly half the reloads miss the user's own edit (the reads are deliberately soon after the write, the worst case), and 473 times a page showed the new bio and then the old one.
- **Sticky routing** fixes monotonic reads completely, because one follower's view never goes backwards, but does nothing for read-your-writes.
- **The token** fixes both, and its price is visible: 1,955 of 4,000 reads (about 49%) were too fresh for the follower and went to the leader. In a real system, waiting briefly for the follower to catch up is often cheaper than forwarding, and reads that happen seconds rather than milliseconds after a write rarely need either.

### Estimating the cost of "read from the leader after a write"

Assumptions: 50,000 reads per second across the fleet, mostly served by followers. 2,000 users per second perform a write. After writing, a user makes about one read every 5 seconds (0.2 reads per second).

- **With a 60-second leader window**: users inside their window at any moment = 2,000 per second × 60 s = 120,000. Their reads = 120,000 × 0.2 = 24,000 per second to the leader, which is 48% of all reads. That defeats the point of having followers.
- **With a 5-second window**: 2,000 × 5 = 10,000 users × 0.2 = 2,000 reads per second, 4% of reads. Affordable, provided replication lag is reliably under 5 seconds, which you must monitor.

The window must be longer than the worst normal lag and short enough to keep leader load small. When lag can spike above any affordable window, version tokens are the better tool.

```quiz
Q: Users of a notes app sometimes see a note they just created vanish on refresh, then reappear a minute later. Reads go to any of four replicas behind a load balancer. Which change fixes this with the least extra load on the primary?
- [ ] Make all reads linearizable by routing every read to the primary
- [ ] Stick each user to one replica by hashing the user ID
- [x] Return a version with each write and have the client send it on reads; a replica behind that version waits briefly or forwards the read
- [ ] Increase the cache expiry time
> The symptom is a read-your-writes violation. Sending every read to the primary fixes it but moves all read load to one machine. Sticky routing only gives monotonic reads; the sticky replica can still be behind the write. A version token targets exactly the reads that need fresher data, so only those wait or forward. A longer cache expiry would make stale data last longer, not shorter.
```

## Causal consistency {#d4-causal-consistency}

**Causal consistency** guarantees that if one operation could have influenced another, every replica shows them in that order. Operations that could not have influenced each other (they are **concurrent**) may appear in different orders on different replicas. It sits between eventual consistency and linearizability, and it has a special property, discussed below, that makes it attractive for globally distributed systems.

### What "could have influenced" means

The idea comes from Leslie Lamport's 1978 paper on time and ordering in distributed systems. Operation A **happens before** operation B if:

- they are on the same client and A came first, or
- B read a value that A wrote (so B's author could have seen A), or
- there is a chain of such steps from A to B.

If neither happens before the other, they are concurrent. Causal consistency respects every happens-before relationship and nothing more.

Examples of causal relationships that users notice:

- A question and the answer to it. The answer's author read the question first.
- Removing your ex from a photo album's audience, then uploading a photo. The upload must not be visible to them, so the permission change must apply first everywhere.
- A bank posting "deposit received" and then the customer withdrawing against it.

Linearizability enforces these orders too, but it also enforces a single total order between unrelated operations (two people in different countries liking different posts), which is where most of its coordination cost goes. Causal consistency only pays for the orders that matter for meaning.

### How it is implemented

Each write carries information about what its author had seen: either an explicit list of the writes it depends on, or a **version vector** (one counter per replica or client) summarising everything seen. A replica receiving a write checks that all its dependencies are already applied. If not, it **buffers** the write until they arrive. Logical clocks and version vectors are taught in [[d4-logical-clocks]] and [[d4-distributed-time]].

### Hands-on: a reply that overtakes its question

```js title="causal-delivery.js"
// Ann posts a question; Ben sees it and replies. The two writes reach replica EU in the
// wrong order. Each write lists the writes it depends on (what its author had seen).
const writes = [
  { id: 'q1', text: 'Ann: has anyone seen my cat?', deps: [] },
  { id: 'r1', text: 'Ben: yes, she is in the garden', deps: ['q1'] },
];
const arrivalAtEU = ['r1', 'q1'];                 // the reply overtakes the question

function replay(causal) {
  const applied = new Set(), pending = [], screen = [];
  const apply = w => { applied.add(w.id); screen.push(w.text); };
  for (const id of arrivalAtEU) {
    const w = writes.find(x => x.id === id);
    if (causal && !w.deps.every(d => applied.has(d))) {
      pending.push(w);
      console.log(`  ${id} arrives, waits for ${w.deps.join(', ')}`);
      continue;
    }
    apply(w);
    console.log(`  ${id} arrives, applied -> screen: [${screen.join(' | ')}]`);
    // a newly applied write may unblock buffered ones
    for (let i = 0; i < pending.length; i++) {
      if (pending[i].deps.every(d => applied.has(d))) {
        const [ready] = pending.splice(i, 1); i = -1;
        apply(ready);
        console.log(`  ${ready.id} released   -> screen: [${screen.join(' | ')}]`);
      }
    }
  }
}
console.log('eventual only:'); replay(false);
console.log('causal:');        replay(true);
```

```output
eventual only:
  r1 arrives, applied -> screen: [Ben: yes, she is in the garden]
  q1 arrives, applied -> screen: [Ben: yes, she is in the garden | Ann: has anyone seen my cat?]
causal:
  r1 arrives, waits for q1
  q1 arrives, applied -> screen: [Ann: has anyone seen my cat?]
  r1 released   -> screen: [Ann: has anyone seen my cat? | Ben: yes, she is in the garden]
```

With eventual consistency alone, a reader in Europe briefly sees an answer to a question that does not exist yet. Both copies still converge to the same two messages, so eventual consistency is satisfied; it is just confusing. With causal delivery the reply waits a few milliseconds in a buffer until the question arrives. Nothing coordinated with another region; the replica only had to know what the reply depended on.

### Why causal consistency matters for global systems

Causal consistency does not need a replica to contact any other replica before answering, so it can stay available during a partition: each side keeps serving and keeps causal order among what it has. Research by Mahajan, Alvisi and Dahlin (2011) showed that a variant called real-time causal consistency is the strongest model achievable by a system that stays available under partitions (under their precise model). In other words, if you require AP behaviour, causal is roughly as strong as you can get. Linearizability is out of reach by CAP itself.

The costs are metadata (dependency information on every write, which grows with the number of writers if not compacted) and complexity. Few general-purpose databases expose full causal consistency as a setting; MongoDB's causally consistent client sessions provide it within a session, and many systems provide it implicitly by funnelling related writes through one leader.

## Linearizability vs serializability {#d4-linearizability-serializability}

These two words sound alike, are both described as "strong", and are mixed up in interviews more than any other pair. They answer different questions.

**Linearizability** is a **recency guarantee on single objects** (one key, one register, one row). Each operation appears to happen at one instant between its start and its end, in real-time order. It says nothing about groups of operations.

**Serializability** is an **isolation guarantee on transactions**, which may read and write many objects. The result of running transactions concurrently is the same as running them one after another in *some* order. It does not require that order to match real time: a serializable database may order a transaction that started later *before* one that finished earlier, as long as the outcome is equivalent to some serial order. Isolation levels are taught in [[c7-isolation-levels]] and [[c7-serializable-ssi]].

**Strict serializability** (also called strong serializability, or "external consistency" in Google Spanner's documentation) is both: transactions behave as if run one at a time, *and* in an order consistent with real time.

| | Linearizable | Serializable | Strict serializable |
|---|---|---|---|
| Unit | Single operation on one object | Transaction over many objects | Transaction over many objects |
| Real-time order respected | Yes | No | Yes |
| Prevents | Stale reads after a completed write | Write skew, lost updates, anomalies between concurrent transactions | Both |
| Example | etcd key read and write; a lock service | PostgreSQL `SERIALIZABLE`; reading an asynchronous replica of a serializable database | Google Spanner read-write transactions; a single-node database run with one transaction at a time |

### Two examples that separate them

**Serializable but not linearizable.** A PostgreSQL primary runs transactions at `SERIALIZABLE`. A report reads from an asynchronous replica 2 seconds behind. Every snapshot it sees is the result of a valid serial order of transactions, so it is serializable, but it is a snapshot from the past: a payment that completed a second ago is missing. A user who just paid and then sees "unpaid" on the report has hit a linearizability violation, not an isolation bug.

**Linearizable but not serializable.** Two keys in a linearizable key-value store, `alice_on_call` and `bob_on_call`, both `true`. Alice's code reads both, sees that Bob is on call, and sets her own key to `false`. Bob's code does the same at the same time. Every single read and write was linearizable, yet afterwards nobody is on call. That is **write skew**, a transaction-isolation anomaly. Fixing it needs a transaction across both keys (or a single key holding both), not a stronger per-key guarantee.

> [!INTERVIEW] A one-sentence answer
> "Linearizability is about single objects being up to date in real time; serializability is about multi-object transactions not interfering; strict serializability is both, and it is what a user usually imagines when they say 'just make it correct'."

## How strong consistency is achieved internally

This section connects the models to mechanisms you will meet in later lessons, so you know why some designs give linearizability and others only appear to.

**A single leader with leader-confirmed reads.** All writes go to one leader, which orders them. Reads served by the leader see every acknowledged write, *provided the node really is still the leader*. A leader cut off by a partition may not know it has been replaced, and could answer from an old state. Consensus systems guard against this: in Raft, a leader confirms it still has a majority before answering a read (the "read index" technique) or relies on a time-bounded lease ([[d4-raft]], [[d4-leader-election]]).

**Synchronous replication plus fencing.** A primary waits for a standby to confirm each write, and a failover mechanism ensures the old primary cannot keep serving after it is replaced, for example with fencing tokens ([[d4-split-brain-fencing]]). Without the fencing, two primaries can each believe they are in charge.

**Consensus per operation.** Every write is agreed by a majority through a protocol such as Raft or Paxos ([[d4-consensus]]). This is how etcd, ZooKeeper's writes, and the per-range replication in systems like CockroachDB and Spanner work.

**Not by quorum overlap alone.** Leaderless stores that read and write a majority of replicas (`W + R > N`) look strongly consistent, but concurrent writes, last-writer-wins with skewed clocks, and partially failed writes can all produce non-linearizable results. Making quorums linearizable requires extra steps, such as readers writing back what they read before returning. [[d4-quorums]] walks through the edge cases.

**Spanner's clock approach.** Google Spanner uses tightly synchronised clocks with a known error bound (TrueTime) and waits out that uncertainty before committing, so that commit timestamps match real-time order. This is why it can offer strict serializability globally, at the cost of commit waits of a few milliseconds and specialised time infrastructure.

## Failure walkthrough: the link between two data centres fails

A ticketing platform runs replicas in two data centres, DC-1 (two replicas) and DC-2 (one replica), with a third-site arbiter that only votes. The inter-DC link fails at 18:00 during a popular on-sale. Follow both configurations.

**CP configuration (consensus, majority of 3 votes: DC-1 holds 2).**

1. **18:00:00** — The link drops. DC-2's replica stops hearing heartbeats from the leader in DC-1.
2. **18:00:00–18:00:05** — DC-2 users' purchase requests reach their local application servers, which forward them to the leader in DC-1. The forwarded calls time out. If timeouts are long, application threads in DC-2 fill up waiting (the slow-failure pattern from [[d4-system-design-foundations]]).
3. **18:00:05** — DC-2's replica tries to start an election, but it can reach only itself (1 of 3 votes), so it cannot become leader. Correctly, it refuses writes. DC-1 still has 2 of 3 votes and continues as normal.
4. **During the partition** — DC-1 users buy tickets normally. DC-2 users see "purchases temporarily unavailable" if the product has a good error path, or timeouts if not. Event pages can still be served from DC-2's local, possibly stale, copy if the product chose eventual reads for browsing.
5. **Global traffic management** can steer DC-2 users to DC-1 if DC-1 is reachable from the internet ([[d4-geo-dns-routing]]); then they are served, with higher latency.
6. **18:20** — The link returns. DC-2's replica catches up from the leader's log. No conflicts exist, because only one side accepted writes.

**AP configuration (each DC accepts writes locally, merges later).**

1. **18:00** — The link drops. Both DCs keep accepting purchases.
2. **During the partition** — Each DC sells from its own view of inventory. Popular seats are sold on both sides. Customers in both DCs receive confirmation emails.
3. **18:20** — The link returns. Replication exchanges both sides' writes; the merge rule (say last writer wins) picks one owner per double-sold seat.
4. **Afterwards** — The losers have confirmed tickets that no longer exist. Support has to contact them, refund, and possibly offer compensation ([[d4-compensation]]). The business cost is measured in apologies.

The point is not that CP is right. For the *event description* or *the list of shows*, AP is right and CP would have taken DC-2's browsing offline for nothing. The point is that each operation's behaviour during the 20 minutes should be decided in advance and written down.

## In real systems

**Most production databases let you choose per request.** Cassandra takes a consistency level per query (`ONE`, `QUORUM`, `LOCAL_QUORUM`, `ALL` and others) and offers Paxos-based "lightweight transactions" for compare-and-set. DynamoDB reads are eventually consistent unless you set `ConsistentRead`. MongoDB combines read concern and write concern settings, including a `"linearizable"` read concern for single-document reads and `"majority"` as the default write concern in recent versions. etcd serves linearizable reads by default and offers "serializable" (local, possibly stale) reads as a faster option, which is the PACELC trade-off exposed as a flag. Check the exact names and defaults for your version.

**Products split data by consistency need.** An e-commerce site keeps inventory and payments in a strongly consistent store, the product catalogue in a replicated or cached store that can be seconds stale, and reviews and recommendations in an eventually consistent one. Dating apps and social apps make the same split between matches or follows (where a missed update is confusing) and feeds (where it is not).

**Read-your-writes is nearly universal.** Almost every user-facing product provides it in some form: reading from the primary after a write, cookies that pin a user to a fresh replica, or tokens.

**Testing matters more than labels.** Independent testing (notably the Jepsen analyses) has repeatedly found databases that did not deliver the consistency they documented under partitions and clock problems. Mature teams test their own failover and partition behaviour rather than trusting a datasheet.

## Trade-offs and alternatives

| Choice | Latency | Consistency | Cost | Complexity | Failure behaviour | Choose this when... |
|---|---|---|---|---|---|---|
| Linearizable (consensus or leader-confirmed) | Highest: majority round trip per write, often per read; cross-region 50–200 ms | Strongest single-object guarantee | More replicas (at least 3 for a majority), cross-region traffic | Moderate if bought from a database; high if built | Minority side refuses; majority continues | Uniqueness, locks, leader election, inventory, balances, anything where a stale read causes a wrong irreversible action |
| Causal | Low: local reads and writes; buffering adds small delays | Cause-before-effect everywhere; concurrent operations may differ | Metadata on every write | High; few off-the-shelf options | Every side keeps serving; converges on heal | Collaboration, comments and replies, permission changes before content, geo-distributed apps that must stay available |
| Session guarantees on eventual | Low; occasional forwarding or waiting | Each user sees a sane, forward-moving view of their own actions | Some extra leader reads, token plumbing | Low to moderate | Every side keeps serving; a user moved to a lagging replica may wait | Most user-facing reads: profiles, settings, carts, timelines |
| Eventual only | Lowest | Convergence only | Lowest | Low to build, but merge rules needed | Every side keeps serving; conflicts resolved later, possibly losing writes | Counters, likes, metrics, caches, recommendations, any data where stale or merged values are harmless |

## Common mistakes

**Saying "pick two of CAP".** Partitions are not optional. The fix is to say "during a partition, each operation must either refuse or risk staleness".

**Calling a single database "CA".** It is not distributed, so CAP does not describe it. Describe its real failure behaviour instead: it is unavailable whenever it or the network path to it fails.

**Treating `W + R > N` as linearizable.** Quorum overlap reduces stale reads but has edge cases (concurrent writes, failed partial writes, sloppy quorums, clock-based merges). Use consensus or a leader for operations that need linearizability.

**Confusing linearizability with serializability.** A stale read from a serializable replica is a recency problem; write skew on linearizable keys is an isolation problem. Name which one you are fixing.

**One consistency label for the whole system.** Inventory and likes do not need the same guarantee. Decide per operation, and write the decision into the API documentation.

**Forgetting the user's own session.** Choosing eventual consistency and stopping there produces "my edit disappeared" bugs. Add read-your-writes and monotonic reads explicitly.

**Assuming "eventually" means "quickly".** Without lag monitoring and alerts, a stuck replication process can leave replicas hours apart while everything reports healthy.

## Interview perspective

CAP and consistency come up in two ways: as a direct conceptual question ("explain CAP"), and, more often, inside a design problem when the interviewer asks "what happens if this region is cut off?" or "can this read be stale?".

> [!INTERVIEW] What a strong answer sounds like
> "Partitions will happen, so for each operation I'll decide what the cut-off side does. Seat reservation must never double-sell, so it goes through a strongly consistent store and the minority side refuses with a clear error. Event pages and seat maps can be a few seconds stale, so they're served locally from replicas and caches, which also keeps latency low when nothing is broken, the PACELC side of it. Users always see their own bookings: I'll return a version with each booking and route reads that carry it to a replica that's caught up."

Questions you should be ready for, and what a strong answer covers:

- **"Explain the CAP theorem."** Define C as linearizability and A as every non-failing node answering every request; state the theorem as a choice *during partitions*; correct the two-of-three framing; mention that it ignores latency, then bring in PACELC.
- **"Is PostgreSQL CP or AP?"** It depends on configuration: a single node is not distributed; a primary with asynchronous replicas and automatic failover can lose acknowledged writes; synchronous replication with fencing approaches CP; reads from replicas are stale. Asking "which operation, which configuration?" is itself the strong signal.
- **"Linearizability versus serializability?"** Single-object recency versus multi-object isolation; give one example of each failing independently; name strict serializability.
- **"How do you give users read-your-writes on top of replicas?"** Leader reads for a window, sticky sessions (monotonic only), version tokens; estimate the leader load.
- **"Which consistency would you pick for X?"** Use the deciding question: what is the worst outcome of a stale read, and is it reversible?

Follow-ups interviewers push on: "How long is the stale window, and how would you know?" (lag metrics and alerts), "What does the user see on the minority side?" (an error path, not a hang), "How do you merge after an AP partition?" (merge rules, CRDTs, compensation), and "What does this strong consistency cost in latency per request?" (do the round-trip arithmetic).

Mistakes that cost candidates: reciting "CP or AP" labels without per-operation reasoning, claiming quorums are linearizable, using "consistency" without saying which meaning, and choosing strong consistency everywhere without acknowledging the latency it adds across regions.

## Practice

### Easy: classify the features

For a food-delivery app, choose the weakest guarantee that is still correct for each: (a) the restaurant's menu and photos; (b) applying a one-time promo code; (c) a customer seeing the order they just placed in "My orders"; (d) the live courier location on the map; (e) charging the customer's card exactly once.

> [!HINT] Hint
> For each, ask what the worst outcome of a stale or conflicting read is, and whether it can be undone cheaply.

> [!HINT] Solution
> (a) Eventual: a menu a few minutes old at worst shows an item that is out of stock, which the order step catches. (b) Linearizable (or a transaction on the primary): a stale read would let the same code be used twice, and "once" is a uniqueness constraint. (c) Read-your-writes: other users do not need to see the order instantly, but the customer must, or they will order again. (d) Eventual, with monotonic reads so the courier never jumps backwards on the map; each update replaces the last, and a second-old position is fine. (e) Linearizable for the idempotency record of the payment ([[d4-idempotency]]): the check "has this payment key been used?" must see every earlier attempt, or retries will double-charge.

### Medium: fix the disappearing comment

A forum uses one primary and three asynchronous replicas. Writes go to the primary; reads go to a random replica. Users report: (1) after posting a comment, it is sometimes missing on reload; (2) comment threads sometimes show replies without the comment they reply to; (3) when refreshing repeatedly, a comment sometimes appears and disappears. Typical replication lag is 100 ms, with spikes to 8 s during nightly batch jobs. Name the guarantee each report violates, propose a fix for each, and estimate the extra primary load if you used a 10-second "read from primary after writing" window, given 30,000 reads per second in total, 500 comment posts per second, and posters making one read every 2 seconds afterwards.

> [!HINT] Hint
> The three symptoms are three different guarantees. For the estimate, count how many users are inside their window at any moment and multiply by their read rate.

> [!HINT] Solution
> (1) Read-your-writes. (2) Consistent prefix / causal ordering: the reply is visible before its cause. (3) Monotonic reads.
>
> Fixes: for (1) and (3) together, give each write a version (the primary's log position) and have the client send the highest version it has seen; a replica behind it waits up to, say, 200 ms and then forwards to the primary. Sticky routing alone would fix (3) but not (1). For (2), either serve a thread from a single replica that applies the log in order and never shows a reply whose parent it lacks, or attach the parent's ID as a dependency and hide replies whose parent has not arrived, as in the causal delivery example.
>
> Estimate for the 10-second window: users in the window = 500 posts per second × 10 s = 5,000. Their reads = 5,000 × 0.5 per second = 2,500 reads per second to the primary, about 8% of 30,000. Affordable normally, but the 8-second lag spikes are close to the 10-second window, so a fixed window is fragile; version tokens adapt automatically to the actual lag.

### Hard: a global username and profile service

Design the consistency choices for a username registration and profile service with users in the US, Europe and Asia. Requirements: usernames are globally unique; profiles (display name, bio, avatar) are read 50,000 times per second and updated 500 times per second; a user must see their own profile edits immediately; a region cut off from the others for an hour must still let its users browse profiles and edit their bio. Assume round trips of 1 ms in-region, 80 ms US–Europe, 150 ms US–Asia, 200 ms Europe–Asia. Give the PACELC behaviour per operation, the latency of each operation for an Asian user, and what happens in Asia during a one-hour partition.

> [!HINT] Hint
> Uniqueness forces one decision; everything else can be weaker. Put the strong part where most registrations happen or where the majority sits, and calculate an Asian user's latency to it.

> [!HINT] Solution
> **Username registration: PC/EC.** A consensus group with one voter per region (US, Europe, Asia), leader in the US. A registration is a compare-and-set that commits on a majority: leader plus Europe, about 80 ms. For an Asian user, add the trip to the US leader: about 150 + 80 ≈ 230 ms. Registration is rare and a quarter of a second is acceptable. During a partition that isolates Asia, Asia's voter is in the minority, so registrations from Asia fail with "try again later" (or are routed over the internet to another region if reachable). Uniqueness is never violated.
>
> **Profile reads: PA/EL.** Every region holds an asynchronously replicated copy and serves reads locally: about 1–5 ms for Asian users. During the partition, Asian users browse profiles as they were at the moment of the split, plus local edits.
>
> **Profile edits: PA/EL with merge.** Each user has a home region (where they registered) that normally takes their edits, about 1–5 ms for an Asian user editing in Asia. To meet "a cut-off region can still edit bios", allow edits in any region during a partition, with a per-field merge on heal: last writer wins on display name and bio is acceptable (the user edited their own profile; the latest edit is what they want; record both in an audit log for the rare conflict). Use a timestamp from a hybrid logical clock rather than raw wall clocks to limit skew errors.
>
> **Read-your-writes**: the edit returns a version; the client sends it on reads; the local replica normally already has it because the edit was local. If the user's request goes to another region (travel, failover), that region waits or forwards when it is behind the version.
>
> **During the one-hour partition in Asia**: browsing works with data up to an hour stale for other regions' users; Asian users' own edits work and are visible to them; registration fails in Asia only. On heal, replication exchanges the hour of edits, merges by per-field last writer wins, and anti-entropy confirms all regions match. The design pays the cost of strong consistency only for the one operation whose invariant needs it.

## Quick revision {#quick-revision}

- "Consistency" has three meanings: ACID C (application invariants), CAP C (linearizability), and the family of consistency models for replicated data. Say which one you mean.
- Linearizable: each operation takes effect at one instant between start and end; once a write completes, no one reads older data; behaves like one copy. Needed for uniqueness, locks, compare-and-set on money and stock.
- Eventual: copies converge if writes stop. No time bound, no promise about which concurrent write wins, no session ordering.
- CAP (Brewer 2000, proof Gilbert and Lynch 2002): during a partition, choose linearizability or "every non-failing node answers every request". Not "pick two"; partitions are not optional; "CA" is not a distributed system. Ignores latency and other faults.
- PACELC (Abadi): if Partition, A or C; Else, Latency or C. The else branch is paid on every request: cross-region strong writes cost a majority round trip (tens to 200 ms).
- Hot key under linearizable compare-and-set: max rate about 1,000 ms / round-trip ms per key.
- Session guarantees (Terry et al. 1994): read-your-writes, monotonic reads, monotonic writes, writes-follow-reads; plus consistent prefix reads. Implement with leader reads for a window (estimate load = writers per second × window × read rate), sticky routing (monotonic only) or version tokens (both).
- Causal: cause before effect everywhere; concurrent operations may differ. Implemented with dependency tracking and buffering. Roughly the strongest model that stays available during partitions.
- Linearizability = single-object, real-time recency. Serializability = transactions equivalent to some serial order, not necessarily real-time. Strict serializability = both (Spanner's external consistency).
- Quorum overlap (`W + R > N`) is not linearizable by itself. Leader reads need leadership confirmation (Raft read index or leases) and fencing.
- Decide per operation: deciding question is "what is the worst result of a stale read, and is it reversible?".

## Key takeaways {#key-takeaways}

- Replicated data can disagree, and a consistency model is the contract that says which disagreements users can observe.
- CAP says only that a partition forces each operation to refuse or risk staleness; it is a per-operation, during-partition choice, not a permanent label.
- PACELC is the bigger everyday force: strong consistency costs a round trip to other replicas on every operation, even when nothing is broken.
- Most user-visible bugs from replication are session anomalies, and read-your-writes plus monotonic reads fix them cheaply.
- Causal consistency keeps cause before effect without global coordination, which makes it the natural strong-but-available choice.
- Linearizability and serializability solve different problems; strict serializability is both.
- Good designs spend strong consistency only on the operations whose invariants need it and say so explicitly.
