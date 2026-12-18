---
summary: Distributed systems have no shared clock and no instant messages, so deciding "what happened first" and "who is in charge" takes deliberate protocols. This lesson explains why physical clocks cannot order events across machines, how Lamport and vector clocks capture causality, the difference between total and partial order, how consensus lets a group agree despite crashes, how leader election and Raft work in detail, how gossip spreads membership and failure information, and how leases and fencing tokens stop a deposed leader from causing split brain.
difficulty: advanced
minutes: 115
objectives:
  - Explain why wall-clock timestamps cannot safely order events across machines, and choose between wall, monotonic, logical and hybrid clocks for a task
  - Compute Lamport and vector timestamps for a message trace and use them to decide whether two events are causally related or concurrent
  - Explain what consensus guarantees, why it needs a majority, and calculate how many failures a cluster of a given size tolerates
  - Trace a Raft leader election and log repair, and state the rules that keep committed entries safe
  - Compare gossip-based membership with a consensus-backed coordination service and say when each fits
  - Design lock and leader handover that stays safe under pauses and partitions using leases, epochs and fencing tokens
---

## Introduction

On one machine, order is free. The CPU executes one instruction after another, the operating system has one clock, and "the write that happened last" is a well-defined idea. Spread the same program across machines connected by a network and both of these disappear. Each machine has its own clock, and the clocks disagree. Messages take an unknown time to arrive, may be lost, and may arrive in a different order from the one they were sent in. A machine that stops answering might be dead, slow, paused for garbage collection, or cut off; from the outside these look identical.

Yet many systems need exactly the things that are hard here. A database with several replicas needs every replica to apply writes in the same order. A job scheduler needs *exactly one* scheduler running, not zero and not two. A lock service must never let two clients believe they hold the same lock. A cluster needs to know which of its members are alive.

This lesson covers the tools engineers use for these problems: what physical clocks can and cannot do, **logical clocks** that order events by cause and effect instead of by time, **consensus**, the protocol family that lets a group of machines agree on a value or an order of operations even when some of them crash, **leader election** and the **Raft** algorithm in detail, **gossip** for spreading information cheaply across large clusters, and **leases and fencing tokens** for making leadership safe in practice. Most engineers never implement consensus themselves, but almost every system they build leans on it through etcd, ZooKeeper, Consul, Kafka, Kubernetes or a distributed database, and interviews probe whether you understand what those systems guarantee and what they do not.

## Before you start

- **Replication and failover** — leaders, followers, replication logs and why failover is dangerous. See [[d4-replication]] and [[d4-leader-follower]].
- **Quorums** — why majorities overlap. See [[d4-quorums]].
- **Consistency models** — linearizability, causal consistency and the CAP trade-off. See [[d4-cap]], [[d4-causal-consistency]] and [[d4-linearizability-serializability]].
- **Partial failure** — in a distributed system some parts fail while others keep running, and you often cannot tell which. See [[d4-partial-failure]].
- **Heartbeats and leases** at the service level. See [[d6-heartbeats-leases]].

## The intuition: a committee that can only write letters

Imagine five committee members in five cities who must make decisions together, but who can communicate only by post. Letters take anywhere from a day to a month, and some get lost. Each member's watch is slightly wrong, and nobody knows by how much. A member may fall ill for weeks without warning, and from the others' point of view, an ill member and a slow post office look the same.

How do they agree on anything? Some rules suggest themselves. They should not decide by "whoever's letter is dated latest wins", because the dates come from the watches and the watches disagree. They can, however, track *cause and effect*: if a letter says "replying to your letter of the 3rd", it was certainly written after that letter. To make binding decisions, they can require that a majority (three of five) agree in writing; two different majorities always share at least one member, so two contradictory decisions can never both get a majority. And to avoid endless discussion, they can elect a chair who proposes decisions; if the chair goes quiet for too long, they elect a new one, and they number the chairs so that a letter from a former chair can be recognised and ignored.

That is almost exactly how real systems work: logical clocks track cause and effect, majorities make decisions safe, an elected leader makes them efficient, and increasing numbers (terms, epochs, fencing tokens) stop old leaders from causing harm. Where the analogy stops working: computers fail by crashing or pausing far more often than by lying, and the protocols in this lesson assume nodes may crash but do not deliberately send false messages.

## Distributed clock and time issues {#d4-distributed-time}

Every computer has a clock, and it is tempting to treat its readings as the truth: stamp each event with the current time and sort by timestamp. Across machines this is unsafe, because **clocks on different machines disagree, drift, and can jump**, and the network delay between machines is unknown. Understanding exactly how they fail tells you when a timestamp is good enough and when you need something else.

### Two kinds of clock on every machine

- A **wall clock** (time-of-day clock) returns the current date and time: `System.currentTimeMillis()` in Java, `Date.now()` in JavaScript, `CLOCK_REALTIME` on Linux. It is meant to be comparable across machines, because it is synchronised with the outside world, usually by the **Network Time Protocol (NTP)**. But it can **jump**: backwards when NTP decides the local clock is ahead and steps it, forwards after a VM resumes, or oddly around a leap second.
- A **monotonic clock** returns a counter that only goes forward: `System.nanoTime()` in Java, `performance.now()` in JavaScript, `CLOCK_MONOTONIC` on Linux. It is designed for measuring **elapsed time on one machine**: timeouts, latencies, lease durations. Its absolute value is meaningless (often time since boot), so comparing it between two machines is meaningless too.

The rule that follows: **measure durations with the monotonic clock; never compare wall-clock readings from different machines to decide order unless you have a bound on how far apart they can be.**

### How far apart are clocks in practice?

A computer's clock is driven by a quartz crystal whose frequency varies with temperature and manufacturing. Typical drift is tens of parts per million; Google's Spanner paper assumes up to 200 ppm. At 200 ppm, a clock gains or loses 200 microseconds per second, which is 17 seconds per day if never corrected. NTP corrects it periodically, and the achievable accuracy depends on the network path to the time server: within a data centre with good time sources, around a millisecond or better; over the public internet, typically tens of milliseconds, and much worse during network congestion. Worse failures are common in real fleets: a machine whose NTP daemon is misconfigured or blocked by a firewall drifts for days unnoticed; a VM paused for live migration resumes with a stale clock; a server with a dead battery boots in 1970.

Two more sources of trouble:

- **Leap seconds.** Occasionally a second is inserted into UTC. Systems handled this badly (a 2012 leap second famously caused high CPU in Linux systems running Java and other software). Large operators now **smear** the extra second over many hours, slightly slowing their clocks, which means their clocks briefly disagree with clocks that do not smear. The international standards body decided in 2022 to stop adding leap seconds by 2035.
- **Pauses.** A process can stop for a long time between reading the clock and acting on the reading: a stop-the-world garbage collection pause, a VM being descheduled, the operating system swapping memory to disk, a laptop lid closing. To the process, no time passed; to everyone else, seconds did.

### What goes wrong: last writer wins with skewed clocks

Many replicated stores resolve conflicting writes with **last writer wins (LWW)**: keep the version with the highest timestamp ([[d4-conflict-resolution]]). If the timestamps come from the nodes' wall clocks, clock skew silently decides which write survives. The simulation gives replica B a clock 80 ms behind real time; a user renames themselves twice, 30 ms apart, and the two requests reach different replicas.

```js title="lww-clock-skew.js"
// Two replicas resolve conflicts by "last writer wins" on their local wall-clock timestamps.
// Replica B's clock runs 80 ms behind real time. A user changes their display name twice,
// 30 ms apart; the first request happens to reach A, the second reaches B.
const SKEW = { A: 0, B: -80 };                     // ms offset of each node's clock from true time
const clock = (node, trueTime) => trueTime + SKEW[node];

const writes = [
  { node: 'A', trueTime: 1_000, value: 'Sam' },
  { node: 'B', trueTime: 1_030, value: 'Samira' },   // the user's real final choice
];
const stamped = writes.map(w => ({ ...w, ts: clock(w.node, w.trueTime) }));
for (const w of stamped)
  console.log(`true t=${w.trueTime} ms  node ${w.node}  stamped ts=${w.ts}  value=${w.value}`);

// Both replicas exchange writes and keep the one with the larger timestamp.
const winner = stamped.reduce((a, b) => (b.ts > a.ts ? b : a));
console.log(`LWW keeps "${winner.value}" -> the later write "Samira" is silently lost`);

// How far apart must the writes be before skew stops reordering them?
for (const gap of [30, 79, 80, 81, 200]) {
  const a = clock('A', 1_000), b = clock('B', 1_000 + gap);
  console.log(`gap ${String(gap).padStart(3)} ms: later write ${b > a ? 'wins' : 'LOST'}`);
}
```

```output
true t=1000 ms  node A  stamped ts=1000  value=Sam
true t=1030 ms  node B  stamped ts=950  value=Samira
LWW keeps "Sam" -> the later write "Samira" is silently lost
gap  30 ms: later write LOST
gap  79 ms: later write LOST
gap  80 ms: later write LOST
gap  81 ms: later write wins
gap 200 ms: later write wins
```

The user's final choice is thrown away, with no error anywhere. The sweep shows the general rule: with a skew of S between two clocks, **any two writes less than S apart can be ordered the wrong way round**. (At exactly 80 ms the timestamps tie, and the tie is broken arbitrarily.) A node whose clock runs fast is worse still: its writes win every conflict until real time catches up, and a write "from the future" can block all updates to a key for as long as the skew.

### What to use instead

| Need | Use | Why |
|---|---|---|
| Timeout, retry delay, latency measurement, lease duration on one machine | Monotonic clock | Never jumps; only elapsed time matters |
| Show a time to a human, schedule "at 3 pm", record when something happened approximately | Wall clock (NTP-synced) | Comparable to the outside world; small errors acceptable |
| Order events across machines by cause and effect | Logical clocks (Lamport, vector), next section | Do not depend on physical time at all |
| One agreed order of all writes | A single sequencer or consensus log ([[d4-total-partial-order]]) | The order is decided, not inferred from clocks |
| Timestamps that are roughly real-time *and* respect causality | Hybrid logical clocks | Physical time plus a logical counter |
| Globally consistent timestamps across data centres | Bounded-uncertainty clocks (Spanner TrueTime) | Explicit error bound plus waiting it out |

Two of these deserve a closer look.

**Hybrid logical clocks (HLC)** combine a physical timestamp with a small logical counter. Each node keeps the maximum physical time it has seen (its own or in any message received) plus a counter to break ties; the result stays close to real time, never goes backwards, and if event A caused event B then A's timestamp is smaller. CockroachDB, YugabyteDB and MongoDB's cluster time use hybrid logical clocks. They do not remove skew; they guarantee causality on top of approximately correct physical time.

**Spanner's TrueTime** takes a different route. Google equips data centres with GPS receivers and atomic clocks, and the TrueTime API returns not a single time but an **interval** [earliest, latest] that is guaranteed to contain the true time; the published uncertainty is typically a few milliseconds. When a transaction commits with timestamp t, Spanner **waits until it is certain t has passed everywhere** (until `earliest` exceeds t) before making the commit visible. That "commit wait" makes timestamp order match real-time order across the world, at the cost of a few milliseconds per commit and specialised time infrastructure. AWS and other clouds now offer precise time services with published error bounds, which brings the idea within reach of other systems, but the principle is the same: you can only use physical time for ordering if you know, and wait out, its error.

```quiz
Q: A job runner records `started = System.currentTimeMillis()` and kills a job if `System.currentTimeMillis() - started > 60_000`. Occasionally jobs are killed after only a few seconds. What is the most likely cause and fix?
- [ ] The JVM's garbage collector is resetting the clock; increase the heap size
- [x] NTP stepped the wall clock forward during the job, so the difference jumped; measure elapsed time with the monotonic `System.nanoTime()` instead
- [ ] Two machines' clocks disagree; synchronise them with NTP
- [ ] `currentTimeMillis` overflows after 60 seconds; use a `long`
> The wall clock can jump forwards or backwards when NTP corrects it (or after a VM resumes), so subtracting two wall-clock readings does not measure elapsed time reliably. `System.nanoTime()` is monotonic and intended exactly for durations on one machine. Only one machine is involved here, so cross-machine synchronisation is not the issue, and `currentTimeMillis` already returns a `long`.
```

## Lamport and vector clocks {#d4-logical-clocks}

A **logical clock** assigns numbers to events so that the numbers reflect cause and effect, without consulting physical time at all. The idea comes from Leslie Lamport's 1978 paper on time and ordering in distributed systems, one of the most cited papers in computing. It starts from a precise definition of "before" that does not mention clocks.

### Happened-before

Event A **happened before** event B, written A → B, if any of these holds:

1. A and B are on the same process and A came first in that process's own sequence.
2. A is the sending of a message and B is the receipt of that same message.
3. There is some C with A → C and C → B (the relation chains).

If neither A → B nor B → A, the events are **concurrent**, written A ∥ B. Concurrent does not mean "at the same instant"; it means neither could have influenced the other, because no chain of messages connects them. This is the only notion of order that a distributed system can observe directly, and it is exactly what causal consistency preserves ([[d4-causal-consistency]]).

### Lamport timestamps

Each process keeps one integer counter, starting at 0:

- Before each local event or send, increment the counter; the event gets the new value. A message carries the sender's counter.
- On receiving a message with counter m, set the counter to max(own, m), then increment; the receive event gets that value.

The guarantee: **if A → B, then L(A) < L(B)**. The converse is *not* true: L(A) < L(B) does not tell you that A happened before B. Lamport timestamps can never order an effect before its cause, but they impose an order on concurrent events too, so you cannot tell from them alone whether two events are related.

### Vector clocks

A **vector clock** fixes that by keeping one counter *per process*. With n processes, each process holds a vector of n integers:

- Before each local event or send, increment *your own* entry. A message carries the whole vector.
- On receiving a message, take the element-wise maximum of your vector and the message's vector, then increment your own entry.

Compare two vectors entry by entry. If every entry of V(A) is ≤ the matching entry of V(B), and at least one is strictly less, then **A → B**. If some entries are larger on each side, the events are **concurrent**. Vector clocks capture happened-before *exactly*: they tell you both "this caused that" and "these are unrelated".

### Hands-on: timestamps for a small trace

Three processes, two messages: P1 sends m1 to P2, and P2 later sends m2 to P3. The program assigns both kinds of timestamp and then compares four pairs of events.

```js title="logical-clocks.js"
// Three processes exchange two messages. Each event gets a Lamport timestamp and a vector clock.
const procs = ['P1', 'P2', 'P3'];
const lamport = { P1: 0, P2: 0, P3: 0 };
const vector = { P1: [0, 0, 0], P2: [0, 0, 0], P3: [0, 0, 0] };
const inFlight = {};                       // message name -> timestamps carried with it
const events = {};

function step(name, p, kind, msg) {
  const i = procs.indexOf(p);
  if (kind === 'recv') {                   // merge what the message carried, then tick
    lamport[p] = Math.max(lamport[p], inFlight[msg].l);
    vector[p] = vector[p].map((x, j) => Math.max(x, inFlight[msg].v[j]));
  }
  lamport[p] += 1;                         // every event ticks the local counter
  vector[p][i] += 1;                       // ...and its own entry in the vector
  if (kind === 'send') inFlight[msg] = { l: lamport[p], v: [...vector[p]] };
  events[name] = { p, l: lamport[p], v: [...vector[p]] };
  const what = kind === 'local' ? 'local' : `${kind} ${msg}`;
  console.log(`${name}  ${p}  ${what.padEnd(9)} Lamport ${lamport[p]}  vector [${vector[p]}]`);
}
step('a', 'P1', 'local');
step('b', 'P1', 'send', 'm1');
step('c', 'P2', 'local');
step('d', 'P2', 'recv', 'm1');
step('e', 'P2', 'send', 'm2');
step('f', 'P3', 'local');
step('g', 'P3', 'recv', 'm2');
step('h', 'P1', 'local');

function compare(x, y) {                   // vector clocks decide happened-before exactly
  const X = events[x].v, Y = events[y].v;
  const le = X.every((v, j) => v <= Y[j]), ge = X.every((v, j) => v >= Y[j]);
  if (le && !ge) return `${x} -> ${y} (happened before)`;
  if (ge && !le) return `${y} -> ${x} (happened before)`;
  return `${x} || ${y} (concurrent)`;
}
console.log('');
for (const [x, y] of [['a', 'g'], ['b', 'c'], ['f', 'b'], ['h', 'e']])
  console.log(`${compare(x, y).padEnd(28)} Lamport ${x}=${events[x].l}, ${y}=${events[y].l}`);
```

```output
a  P1  local     Lamport 1  vector [1,0,0]
b  P1  send m1   Lamport 2  vector [2,0,0]
c  P2  local     Lamport 1  vector [0,1,0]
d  P2  recv m1   Lamport 3  vector [2,2,0]
e  P2  send m2   Lamport 4  vector [2,3,0]
f  P3  local     Lamport 1  vector [0,0,1]
g  P3  recv m2   Lamport 5  vector [2,3,2]
h  P1  local     Lamport 3  vector [3,0,0]

a -> g (happened before)     Lamport a=1, g=5
b || c (concurrent)          Lamport b=2, c=1
f || b (concurrent)          Lamport f=1, b=2
h || e (concurrent)          Lamport h=3, e=4
```

```mermaid title="The trace as a space-time diagram"
sequenceDiagram
  participant P1
  participant P2
  participant P3
  Note over P1: a [1,0,0]
  Note over P2: c [0,1,0]
  Note over P3: f [0,0,1]
  P1->>P2: m1 sent at b [2,0,0]
  Note over P2: d receive [2,2,0]
  P2->>P3: m2 sent at e [2,3,0]
  Note over P3: g receive [2,3,2]
  Note over P1: h [3,0,0]
```

What to notice in the diagram: a chain of messages connects a to g (a, then b on P1, m1 to d, e on P2, m2 to g), so a happened before g, and both clocks agree. Event h on P1 happens after P1 sent m1 but nothing connects it to e, so they are concurrent, yet Lamport gives h = 3 and e = 4, an order that means nothing. Similarly f (Lamport 1) and b (Lamport 2) are concurrent. Lamport timestamps never contradict causality; vector clocks additionally *reveal* concurrency, which is what a replicated store needs in order to detect conflicting writes rather than silently picking one.

### Costs and variants

- **Size.** A vector clock has one entry per process, so it grows with the number of participants. For thousands of clients, entries are usually kept per *replica* (server), not per client, giving **version vectors**: one counter per replica that accepted writes, used by Dynamo-style stores and CRDTs to detect concurrent updates ([[d4-conflict-resolution]]). Entries for retired replicas must be pruned carefully.
- **Dotted version vectors** refine version vectors to avoid false conflicts when many clients write through the same replica (used in Riak).
- **Hybrid logical clocks** keep a single physical-plus-logical timestamp: the size of a Lamport clock, the causality guarantee of a Lamport clock, and values close to real time. Like Lamport clocks, they cannot detect concurrency.

```quiz
Q: Event X has vector clock [3, 1, 0] and event Y has [2, 2, 0]. Their Lamport timestamps are 4 and 5. What can you conclude?
- [ ] X happened before Y, because its Lamport timestamp is smaller
- [ ] Y happened before X, because its second entry is larger
- [x] X and Y are concurrent: X is ahead in the first entry and Y in the second, so neither vector dominates
- [ ] Nothing, because vector clocks and Lamport timestamps contradict each other
> Happened-before requires one vector to be less than or equal to the other in every entry. Here 3 > 2 in the first entry and 1 < 2 in the second, so neither dominates and the events are concurrent. The Lamport timestamps 4 < 5 do not contradict this: a smaller Lamport timestamp is necessary for "happened before" but not sufficient, which is exactly the limitation vector clocks remove.
```

## Total vs partial ordering {#d4-total-partial-order}

An **ordering** is a rule for saying which of two things comes first. A **total order** compares *every* pair: for any two elements, one is before the other (numbers are totally ordered: 3 < 5). A **partial order** compares only some pairs and leaves others incomparable (sets ordered by "is a subset of": {a} ⊂ {a, b}, but {a} and {b} are incomparable). The distinction is at the heart of distributed consistency, because **causality is only a partial order**: happened-before relates events connected by messages and says nothing about concurrent ones.

### Why the difference matters

Many problems only need the partial order. If every replica applies causally related updates in causal order ("the reply is never shown before the question"), users see a sensible world, and concurrent updates can be applied in any order as long as they commute or are merged ([[d4-causal-consistency]]). Systems that only need causal order can stay available during network partitions.

Other problems need a total order that **every node agrees on**:

- A **replicated database** must apply writes to the same key in the same order on every replica, or replicas diverge.
- A **uniqueness constraint**, such as "username `ana` can be claimed only once", needs everyone to agree which of two concurrent claims came first.
- A **lock** needs everyone to agree who requested it first.

### Lamport timestamps give a total order, but not a useful enough one

You can turn Lamport timestamps into a total order by breaking ties with the process id: order by (timestamp, process id). This order is consistent with causality (if A → B then A comes first) and every pair is comparable. The program below applies it to eight events from three processes, taken from the trace in [[d4-logical-clocks]]: P1 has events a, b and h and sends message m1 at b; P2 has c, receives m1 at d and sends m2 at e; P3 has f and receives m2 at g. Each event is listed with its process, Lamport timestamp and vector clock.

```js title="lamport-total-order.js"
// The eight events from the Lamport/vector example, as (name, process, Lamport, vector).
const ev = [
  ['a', 1, 1, [1, 0, 0]], ['b', 1, 2, [2, 0, 0]], ['c', 2, 1, [0, 1, 0]],
  ['d', 2, 3, [2, 2, 0]], ['e', 2, 4, [2, 3, 0]], ['f', 3, 1, [0, 0, 1]],
  ['g', 3, 5, [2, 3, 2]], ['h', 1, 3, [3, 0, 0]],
];
// Total order: by Lamport timestamp, ties broken by process number.
const total = [...ev].sort((x, y) => x[2] - y[2] || x[1] - y[1]);
console.log('total order:', total.map(e => `${e[0]}(${e[2]},P${e[1]})`).join(' < '));

// Check: every happened-before pair (vector x <= y, x != y) keeps its order.
const pos = Object.fromEntries(total.map((e, i) => [e[0], i]));
const before = (x, y) => x[3].every((v, j) => v <= y[3][j]) && x[3].some((v, j) => v < y[3][j]);
let causal = 0, respected = 0, concurrent = 0;
for (const x of ev) for (const y of ev) {
  if (x === y) continue;
  if (before(x, y)) { causal++; if (pos[x[0]] < pos[y[0]]) respected++; }
  else if (!before(y, x) && x[0] < y[0]) concurrent++;
}
console.log(`happened-before pairs: ${causal}, kept in order: ${respected}`);
console.log(`concurrent pairs given an arbitrary order by the tie-break rule: ${concurrent}`);
```

```output
total order: a(1,P1) < c(1,P2) < f(1,P3) < b(2,P1) < h(3,P1) < d(3,P2) < e(4,P2) < g(5,P3)
happened-before pairs: 16, kept in order: 16
concurrent pairs given an arbitrary order by the tie-break rule: 12
```

All 16 causal pairs keep their order, and the 12 concurrent pairs get an order too, chosen arbitrarily but identically by everyone who knows all the events. That last condition is the catch. Suppose two users claim the username `ana` at nearly the same moment on different nodes. The node that received one claim cannot decide on its own whether it wins, because a claim with a *smaller* timestamp might still be on its way from another node. It can only know once it has heard from every node, so a single slow or crashed node blocks all decisions. **A total order that you can only know after the fact is not enough for decisions that must be made now.**

### Total order broadcast

What such decisions need is **total order broadcast** (also called atomic broadcast): a way to deliver messages to all nodes so that every node delivers the **same messages in the same order**, reliably even if nodes crash, and once a message is delivered its position is fixed. With it, the username problem is easy: append "claim `ana`" to the broadcast log, and the first claim in the log wins, on every node. A database that applies writes in log order on every replica is a **replicated state machine**, the foundation of etcd, ZooKeeper and every consensus-replicated database.

Total order broadcast is equivalent to consensus: each position in the log is a consensus decision about which message goes there, and conversely, consensus can be built on top of total order broadcast. There are two practical ways to get it:

- **A single sequencer.** One node (a leader, or a single Kafka partition's leader) assigns the order. Simple and fast, but when it fails, choosing a new sequencer safely is itself a consensus problem.
- **A consensus protocol** such as Raft, Multi-Paxos or Zab, which is a sequencer plus a safe way to replace it.

| Ordering | What it guarantees | Coordination needed | Available in a partition? | Typical use |
|---|---|---|---|---|
| None (eventual) | Replicas converge eventually | None | Yes | Caches, counters with CRDTs |
| Causal (partial) | Effects never seen before causes | Metadata (vector or hybrid clocks) | Yes | Comments, social feeds, collaborative apps |
| Total, decided after the fact (Lamport + id) | Same order everywhere once all events are known | Hear from everyone | No progress if any node is silent | Rarely used alone |
| Total order broadcast / consensus log | Same order, decided as you go | Majority agreement per entry | Only on the majority side | Metadata stores, locks, replicated databases |

```quiz
Q: A system must guarantee that each coupon code is redeemed at most once, with redemption requests arriving at any of five servers. Which ordering mechanism is sufficient?
- [ ] Vector clocks on every redemption, so concurrent redemptions are detected
- [ ] Lamport timestamps with process-id tie-breaks, letting each server decide independently
- [x] A totally ordered log agreed by consensus (or a single sequencer for coupon codes), where the first redemption in the log wins
- [ ] NTP-synchronised timestamps, choosing the earliest redemption
> At-most-once redemption is a uniqueness decision that must be made when the request arrives. Vector clocks only detect that two redemptions were concurrent, after both happened. Lamport ordering needs every server's events before a server can be sure no earlier claim exists. NTP timestamps can be wrong by more than the gap between requests. A consensus log, or one sequencer per coupon (for example, a conditional write on one database row), decides the winner immediately and identically everywhere.
```

## Consensus: agreeing despite failures

**Consensus** is the problem of getting several nodes to agree on a single value, such as "who is the leader", "is this transaction committed", or "which command goes in log position 42", in a way that stays correct when some nodes crash and messages are delayed or lost. Formally, a consensus algorithm must guarantee:

- **Agreement**: no two nodes decide differently.
- **Validity (integrity)**: the decided value was proposed by some node, and each node decides at most once; a decision is never changed.
- **Termination**: every node that does not crash eventually decides.

The first two are **safety** properties: "nothing bad ever happens". Termination is a **liveness** property: "something good eventually happens". The distinction matters because the classic algorithms are designed to keep safety **always**, even during partitions, delays and crashes, and to guarantee liveness only when the network behaves reasonably for long enough.

### Why majorities

Consensus algorithms that tolerate crashes decide by **majority quorum**: a value is decided once more than half the nodes have accepted it. Any two majorities of the same group overlap in at least one node, so if one majority accepted value X, any later majority contains a node that knows about X, and the algorithm uses that node to prevent a conflicting decision. This is the same overlap argument as read/write quorums ([[d4-quorums]]), applied to decisions.

The arithmetic follows directly. A cluster of n nodes needs ⌊n/2⌋ + 1 to agree and therefore tolerates f = ⌊(n − 1)/2⌋ crashed or unreachable nodes:

| Nodes | Majority | Failures tolerated | Comment |
|---|---|---|---|
| 1 | 1 | 0 | No fault tolerance |
| 2 | 2 | 0 | Worse than 1: two machines that can fail, still no tolerance |
| 3 | 2 | 1 | The common minimum |
| 4 | 3 | 1 | Same tolerance as 3, one more machine to wait for |
| 5 | 3 | 2 | Common for important metadata; survives a failure during maintenance |
| 7 | 4 | 3 | Rare; every write waits for four nodes |

This is why consensus clusters have **odd sizes**: an even size adds cost without adding tolerance. Bigger is not better either: every decision waits for a majority, so more members mean more network traffic and a slower median of acknowledgements. Most deployments use 3 or 5 voting members; ZooKeeper and etcd add non-voting members (observers, learners) to scale reads without slowing writes.

### The limits: what consensus cannot do

- **The FLP result.** Fischer, Lynch and Paterson proved in 1985 that in a fully **asynchronous** system, where messages can be delayed arbitrarily and there are no clocks, no deterministic algorithm can guarantee consensus terminates if even one node may crash. The reason is that you can never distinguish a crashed node from a slow one. Practical algorithms escape this by assuming **partial synchrony**: the network may misbehave for a while, but eventually delivers messages within some bound. They use timeouts to suspect failures; a wrong suspicion may cost liveness (repeated elections) but never safety.
- **Byzantine faults.** Raft, Paxos and Zab assume nodes may crash, restart and lose messages, but never lie. Tolerating nodes that send deliberately false or corrupted messages (**Byzantine fault tolerance**, as in PBFT and blockchain protocols) needs more than two-thirds of nodes to be honest (n ≥ 3f + 1) and far more messages. Inside one organisation's data centre, crash fault tolerance is the norm.
- **Partitions.** If a majority cannot communicate, no decision is possible: a three-node cluster split into one and two keeps working on the side of two and stops on the side of one. In CAP terms, consensus systems are **CP** ([[d4-cap]]).

### What consensus is used for

Several problems that look different are all consensus in disguise:

- **Leader election**: agree on exactly one leader for a term.
- **Replicated log / state machine**: agree on the command at each log position, so every replica applies the same commands in the same order (total order broadcast).
- **Atomic commit**: agree on commit or abort across the participants of a distributed transaction ([[d4-2pc]]; note that classic two-phase commit is *not* fault-tolerant consensus, because a coordinator crash can block it).
- **Locks and leases**: agree on who holds a lock.
- **Membership and configuration**: agree on which nodes are in the cluster and where shards live.

In practice, almost nobody implements consensus inside an application. You use a **coordination service** that implements it once, well-tested: ZooKeeper (Zab), etcd and Consul (Raft), or the consensus built into a database or broker. The application then gets linearizable reads and writes, compare-and-set, leases, watches and leader election from a few API calls.

### Worked estimate: what does a consensus write cost?

A configuration store runs etcd on 3 nodes in three availability zones of one region. Assumptions: round trip between zones 1 ms; a durable disk write (fsync) on a good SSD 1 ms; client to leader round trip 1 ms.

- **Latency of one write**: client to leader, leader writes its log and sends to followers in parallel, the faster follower writes its log and replies, leader commits and replies. Roughly 1 (client round trip) + 1 (leader fsync) + 1 (follower round trip) + 1 (follower fsync, partly overlapping with the leader's) ≈ **3–4 ms**.
- **Throughput**: one at a time, about 250–300 writes per second. Real implementations **batch** and **pipeline**: many client writes share one log append and one round of messages, so etcd and similar stores reach thousands to tens of thousands of small writes per second on good hardware. Throughput is bounded by the single leader's disk and network.
- **Five nodes across three regions** (two, two and one), with 70 ms between regions: a majority of 3 needs at least one other region, so every write takes at least one cross-region round trip, about **75–80 ms**. That is the price of surviving a region failure with consensus; it is why such clusters hold small, important metadata rather than high-volume data.
- **Sizing**: etcd's documentation recommends keeping its data small (the default storage quota is 2 GB, with a suggested maximum of 8 GB). Consensus stores are for kilobytes to gigabytes of critical state, not terabytes.

## Leader election {#d4-leader-election}

**Leader election** is choosing exactly one node out of a group to act as the coordinator for a while, and replacing it automatically when it fails. Many designs need a single leader: a database primary that orders all writes, a scheduler that must run each job once, a Kafka controller that assigns partition leaders, a process that owns a shard. With zero leaders, nothing happens; with two, they make conflicting decisions (**split brain**). Leader election aims for at most one leader at a time and a new one soon after the old one fails.

### Terms and majorities

Two ideas appear in every safe election scheme.

First, leadership is **numbered**. Each election starts a new **term** (Raft), **epoch** (Zab, Kafka) or **ballot** (Paxos), a number larger than any before. Every message carries the sender's term, and a node that sees a higher term than its own immediately recognises that it is out of date: a leader that sees a higher term steps down. Old leaders can still exist, but their messages are recognisable as stale.

Second, winning requires a **majority** of votes, and each node votes at most once per term. Two candidates cannot both collect a majority in the same term, because the majorities would share a voter who voted twice. This is what makes "at most one leader per term" a guarantee rather than a hope.

### Detecting that the leader is gone

A leader sends **heartbeats** every so often (Raft's paper suggests intervals of tens of milliseconds; etcd defaults to 100 ms). A follower that hears nothing for an **election timeout** (etcd's default is 1,000 ms; MongoDB's default is 10 seconds) assumes the leader has failed and starts an election. The timeout is a trade-off: short timeouts recover quickly but trigger false elections during network blips or long garbage-collection pauses; long ones mean more downtime when the leader really dies. A rule of thumb is to set the election timeout to around ten times the heartbeat interval and well above the network's worst normal round trip.

### Split votes and randomised timeouts

If several followers time out at nearly the same moment, they all become candidates in the same term, each votes for itself, and the remaining votes are split so nobody reaches a majority. Everyone waits and tries again in the next term. Raft's fix is simple: each node draws its election timeout **at random** from a range, so usually one node times out clearly first and wins before the others start.

The simulation models a five-node cluster whose leader has died. The four survivors draw timeouts from a range; a vote request takes 10 ms to arrive; a node that times out before the first request reaches it becomes a competing candidate; non-candidates vote for the first request they receive. It is simplified (fixed network delay, no log comparison), but it shows the effect of the range's width.

```js title="election-timeouts.js"
// A 5-node Raft-style cluster loses its leader at t = 0. The 4 survivors each wait a random
// election timeout, then campaign. A RequestVote takes 10 ms to arrive; each node votes for the
// first candidate it hears from in a term, and a candidate needs 3 votes (a majority of 5).
// How does the width of the timeout range change split votes and time to a new leader?
function mulberry32(seed) {
  return () => {
    seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const DELAY = 10, MAJORITY = 3, SURVIVORS = 4;

function elect(rand, lo, hi) {
  const timeout = () => lo + rand() * (hi - lo);
  let reset = new Array(SURVIVORS).fill(0);        // when each node last reset its timer
  for (let round = 1; ; round++) {
    const deadline = reset.map(r => r + timeout());
    const first = Math.min(...deadline);
    // Nodes that time out before the first RequestVote reaches them also become candidates.
    const cands = deadline.map((d, i) => i).filter(i => deadline[i] < first + DELAY);
    const votes = new Map(cands.map(c => [c, 1]));  // every candidate votes for itself
    for (let n = 0; n < SURVIVORS; n++) {
      if (cands.includes(n)) continue;
      const pick = cands.reduce((a, b) => (deadline[b] < deadline[a] ? b : a));
      votes.set(pick, votes.get(pick) + 1);         // first request to arrive gets the vote
    }
    const winner = cands.find(c => votes.get(c) >= MAJORITY);
    if (winner !== undefined) return { round, time: deadline[winner] + 2 * DELAY };
    // Split vote: nobody won this term. Everyone restarts its timer and tries a new term.
    reset = deadline.map((d, i) => (cands.includes(i) ? d : first + DELAY));
  }
}
console.log('timeout range   1st-round wins   mean rounds   mean ms   worst ms');
for (const [lo, hi] of [[150, 155], [150, 200], [150, 300]]) {
  const rand = mulberry32(99);
  let firstRound = 0, rounds = 0, total = 0, worst = 0;
  const TRIALS = 10_000;
  for (let t = 0; t < TRIALS; t++) {
    const r = elect(rand, lo, hi);
    if (r.round === 1) firstRound++;
    rounds += r.round; total += r.time; worst = Math.max(worst, r.time);
  }
  console.log(`${`${lo}-${hi} ms`.padEnd(14)}  ${(100 * firstRound / TRIALS).toFixed(1).padStart(13)}%` +
    `   ${(rounds / TRIALS).toFixed(2).padStart(11)}   ${(total / TRIALS).toFixed(0).padStart(7)}` +
    `   ${worst.toFixed(0).padStart(8)}`);
}
```

```output
timeout range   1st-round wins   mean rounds   mean ms   worst ms
150-155 ms                0.0%         27.19      4158      31424
150-200 ms               81.7%          1.22       216       1047
150-300 ms               97.4%          1.03       205        648
```

With an almost fixed timeout (150–155 ms, narrower than the 10 ms message delay), every survivor times out before any vote request arrives, every round is a four-way split, and electing a leader takes 27 rounds and over 4 seconds on average. Widening the range to 150–300 ms makes the first round succeed 97% of the time. The mean time to a new leader barely changes between 150–200 and 150–300 because the *earliest* of four random timeouts is what matters, but the worst case improves a lot. The Raft paper recommends a range such as 150–300 ms for exactly this reason: it must be much wider than the time a vote request takes to arrive.

### Common election mechanisms

**Consensus-based election (Raft, Zab, Paxos).** The nodes elect a leader among themselves by majority vote, as above. Used inside etcd, Consul, ZooKeeper, Kafka's KRaft controllers, CockroachDB, TiKV and MongoDB replica sets (whose protocol is Raft-like).

**Election through a coordination service.** Application instances do not vote among themselves; they ask a consensus-backed service to pick one.

- *ZooKeeper*: each candidate creates an **ephemeral sequential** node under `/election`, such as `/election/n_0000000017`. The candidate with the lowest number is the leader. Each other candidate watches only the node immediately before its own (not the leader's), so when a node disappears exactly one candidate is notified, avoiding a "herd" of reactions. Ephemeral nodes vanish when their creator's session expires, which is how a crashed leader is removed.
- *etcd*: candidates call the election API (`Campaign`), which writes a key attached to a **lease**; the oldest key wins. The leader keeps the lease alive with keep-alive messages; if it stops, the lease expires, the key is deleted and the next candidate becomes leader.
- *Kubernetes*: controllers use a `Lease` object in the API server (itself backed by etcd); the holder renews it periodically, and others take over when renewals stop.

**Lease in a database row.** A table row `(name, holder, expires_at)` updated with a conditional write ("set holder = me, expires_at = now + 30 s where expires_at < now or holder = me"). Simple and common for background jobs; it is only as safe as the database's consistency and the clock assumptions behind `expires_at`, and it needs fencing (below).

**The Bully algorithm.** A classic textbook algorithm: the live node with the highest id becomes leader, and a node that notices the leader is gone challenges all higher-id nodes and takes over if none answers. It assumes reliable failure detection; during a network partition each side elects its own highest node, so it produces split brain. It is worth knowing for interviews mainly to explain why production systems use majorities instead.

| Mechanism | Safety under partition | Failover time | Dependencies | Choose this when... |
|---|---|---|---|---|
| Raft/Zab inside the system | One leader per term; minority side has none | Election timeout plus a round trip (sub-second to seconds) | None external; 3 or 5 nodes | You are building or running the replicated system itself |
| ZooKeeper or etcd election | As good as the service, plus fencing | Session or lease timeout (seconds) | A coordination service | Application instances need one active leader |
| Kubernetes Lease | Depends on lease timing; add fencing | Lease duration (seconds) | Kubernetes API | Controllers and operators running in Kubernetes |
| Database row lease | Depends on the database and clocks; add fencing | Lease duration | The database | Simple background jobs where a rare overlap is tolerable or fenced |
| Bully, or "lowest IP wins" | Split brain in partitions | Fast | Reliable failure detection (not realistic) | Teaching only |

> [!WARNING] Electing a leader is not enough
> Every scheme above guarantees at most one leader *per term*, as seen by the voting members. It cannot stop an old leader that has not yet noticed it was replaced (because it is paused or cut off) from continuing to act. That needs epochs checked by the resources it writes to, or fencing tokens: see [[d4-split-brain-fencing]].

```quiz
Q: A team runs a 4-node consensus cluster "so that it can survive two failures". Is that right?
- [ ] Yes: 4 nodes minus 2 failures leaves 2, which is enough to keep running
- [x] No: a majority of 4 is 3, so it tolerates only one failure, the same as a 3-node cluster, while every write waits for one more node
- [ ] Yes, as long as the two failed nodes are in the same zone
- [ ] No: consensus clusters cannot tolerate any failures without a manual failover
> Decisions need a strict majority, ⌊4/2⌋ + 1 = 3 votes. With two nodes down only two remain, which is not a majority, so the cluster stops making decisions. To survive two failures you need five nodes. Even sizes add cost without adding tolerance, which is why clusters use 3 or 5 voters.
```

## Raft details {#d4-raft}

**Raft** is a consensus algorithm for managing a replicated log, published by Diego Ongaro and John Ousterhout in 2014 with the explicit goal of being easier to understand than Paxos. It splits the problem into three parts, **leader election**, **log replication** and **safety**, and it is the algorithm behind etcd, Consul, CockroachDB, TiKV, Kafka's KRaft mode and many more. This section goes one level deeper than an interview usually requires, because understanding the rules is what lets you reason about failure cases.

### Roles, terms and persistent state

Each server is a **follower**, a **candidate** or the **leader**. Time is divided into **terms**, numbered consecutively; each term begins with an election and has at most one leader. Every server stores durably (on disk, before replying to any message): its **current term**, whom it **voted for** in that term, and its **log**, a list of entries each holding a command and the term in which the leader received it. In addition, each server tracks the **commit index** (the highest log entry known to be committed), and the leader tracks, for each follower, **nextIndex** (the next entry to send) and **matchIndex** (the highest entry known to be on that follower).

```mermaid title="Raft server states"
stateDiagram-v2
  [*] --> Follower
  Follower --> Candidate: "election timeout, no heartbeat"
  Candidate --> Candidate: "split vote, timeout: new term"
  Candidate --> Leader: "votes from a majority"
  Candidate --> Follower: "sees current leader or higher term"
  Leader --> Follower: "sees a higher term"
```

What to notice: the only way to become leader is through a majority vote, and any server, including the leader, drops back to follower the moment it sees a higher term.

### Election, with one crucial restriction

A follower whose election timer fires increments its term, becomes a candidate, votes for itself and sends **RequestVote** to all others, including its term and the index and term of its last log entry. A server grants its vote if it has not voted in this term **and** the candidate's log is at least as **up to date** as its own: the candidate's last entry has a higher term, or the same term and an index at least as large. This **election restriction** guarantees that a new leader already holds every committed entry, because a committed entry is on a majority, and the candidate needs votes from a majority, so at least one voter has the entry and refuses to vote for a candidate that lacks it.

### Log replication and the consistency check

The leader appends each client command to its own log, then sends **AppendEntries** to followers with the new entries plus the index and term of the entry immediately before them (`prevLogIndex`, `prevLogTerm`). A follower accepts only if its own log has an entry at `prevLogIndex` with term `prevLogTerm`. If not, it rejects, and the leader decrements that follower's `nextIndex` and retries further back. Once they match, the follower deletes any entries after that point that conflict with the leader's and appends the leader's entries. Empty AppendEntries messages double as heartbeats.

This check produces the **log matching property**: if two logs contain an entry with the same index and term, the logs are identical up to that index. A follower's log therefore always converges on a prefix of the leader's.

### Commitment, and why "replicated on a majority" is not quite enough

An entry is **committed** once the leader has stored it on a majority of servers, *and* it is from the leader's current term. The leader then advances its commit index, applies the entry to its state machine, replies to the client, and tells followers the new commit index in later messages so they apply it too. Entries before a committed entry are committed as well.

The "current term" condition matters. An entry from an earlier term that happens to sit on a majority can still be overwritten if the leader crashes, because a server holding a different entry at that index from a *later* term could win an election (the Raft paper illustrates this as its "Figure 8" scenario). So a new leader never commits old entries by counting copies; it commits an entry from its own term, which commits everything before it. In practice each new leader immediately appends a **no-op entry** in its term for this purpose.

### Hands-on: a new leader repairs three logs

The program below shows a new leader in term 8 with eleven entries (each shown by its term; index 11 is a no-op it has appended). Follower F1 is two entries behind, F2 is far behind, and F3 holds eight entries from older terms that never committed (a former leader in terms 2 and 3 accepted them but crashed before replicating them to a majority). The fifth server, F4, is offline.

```js title="raft-log-repair.js"
// A new Raft leader (term 8) brings three followers' logs in line with its own.
// Each log entry is shown by its term; index 1 is the first entry.
const leader = [1, 1, 1, 4, 4, 5, 5, 6, 6, 6, 8];  // the term-8 entry at index 11 is brand new
const followers = {
  F1: [1, 1, 1, 4, 4, 5, 5, 6, 6],                  // missing the last two entries
  F2: [1, 1, 1, 4],                                 // far behind
  F3: [1, 1, 1, 2, 2, 2, 3, 3, 3, 3, 3],            // has entries from an old, failed leader
};
const term = (log, i) => (i === 0 ? 0 : log[i - 1]); // term at index i (index 0 = empty prefix)
const matchIndex = {};

for (const [name, log] of Object.entries(followers)) {
  let next = leader.length + 1;                     // optimistic: assume follower is up to date
  let rpcs = 0;
  for (;;) {
    rpcs++;
    const prev = next - 1;                          // AppendEntries consistency check
    const ok = prev <= log.length && term(log, prev) === term(leader, prev);
    if (!ok) { next--; continue; }                  // reject: leader backs up one entry
    const removed = log.length - prev;
    log.length = prev;                              // drop any conflicting suffix...
    log.push(...leader.slice(prev));                // ...and append the leader's entries
    matchIndex[name] = log.length;
    console.log(`${name}: matched at index ${prev} after ${rpcs} AppendEntries; ` +
      `discarded ${Math.max(0, removed)} entr${removed === 1 ? 'y' : 'ies'}; log now [${log}]`);
    break;
  }
}
// Commit rule: the leader commits the highest index stored on a majority of the 5 nodes
// (leader + F1..F3; F4 is offline), but only by counting an entry from its own term.
function commitIndex(matches, log, currentTerm) {
  const sorted = [...matches].sort((a, b) => b - a);
  const idx = sorted[2];                            // 3rd highest of 5: stored on >= 3 nodes
  const verdict = term(log, idx) === currentTerm ? `commit up to ${idx}` : 'cannot commit by counting';
  console.log(`matches [${sorted}] -> majority holds up to ${idx} (term ${term(log, idx)}): ${verdict}`);
}
commitIndex([leader.length, ...Object.values(matchIndex), 0], leader, 8);
// The same cluster a moment earlier, before the leader appended its term-8 entry:
commitIndex([10, 10, 10, 10, 0], leader.slice(0, 10), 8);
```

```output
F1: matched at index 9 after 3 AppendEntries; discarded 0 entries; log now [1,1,1,4,4,5,5,6,6,6,8]
F2: matched at index 4 after 8 AppendEntries; discarded 0 entries; log now [1,1,1,4,4,5,5,6,6,6,8]
F3: matched at index 3 after 9 AppendEntries; discarded 8 entries; log now [1,1,1,4,4,5,5,6,6,6,8]
matches [11,11,11,11,0] -> majority holds up to 11 (term 8): commit up to 11
matches [10,10,10,10,0] -> majority holds up to 10 (term 6): cannot commit by counting
```

Read it step by step. For F1, the leader first tries `prevLogIndex` 11, then 10, both missing on F1, then 9, where both logs have term 6: match, append two entries. F2 needs eight attempts because it is seven entries short. F3 is the interesting one: its entries at indexes 4 to 11 have terms 2 and 3, which never match the leader's 4, 5 and 6, so the leader backs up to index 3 and F3 **discards eight uncommitted entries**. That is safe precisely because those entries were never committed: no client was ever told they succeeded. The last two lines show the commit rule: with the term-8 entry on four of five servers, everything up to 11 commits; a moment earlier, entries up to 10 sat on a majority too, but they are from term 6, so the term-8 leader could not commit them by counting.

Backing up one entry per message is slow for a far-behind follower; real implementations let the follower reply with the conflicting term and its first index so the leader can skip a whole term at once, and they send a **snapshot** instead when the follower is further behind than the leader's retained log.

### Further details you should recognise

- **Log compaction and snapshots.** The log cannot grow forever. Each server periodically snapshots its state machine and discards the log entries the snapshot covers; a leader sends a snapshot (`InstallSnapshot`) to a follower that needs discarded entries.
- **Membership changes.** Adding or removing servers must not let two different majorities exist at once (one under the old configuration and one under the new). The paper's **joint consensus** requires majorities of both old and new configurations during the transition; most implementations instead change **one server at a time**, which is safe because consecutive single-server configurations always overlap. Learners (non-voting members that catch up first) avoid a slow new member stalling commits.
- **Linearizable reads.** Serving a read from the leader's local state is not automatically safe: a leader that has been replaced but does not know it yet would return stale data. Options: put the read through the log (slow), use **ReadIndex** (the leader confirms it is still leader with a round of heartbeats to a majority, then serves the read once its state machine has applied up to the commit index at that moment), or use a **leader lease** (skip the heartbeat round while the lease, measured with monotonic clocks, says no other leader can exist; this depends on bounded clock drift). etcd uses ReadIndex for linearizable reads by default and also offers cheaper serializable reads that may be stale.
- **Pre-vote.** A server cut off from the cluster keeps timing out and incrementing its term; when it reconnects, its high term forces the healthy leader to step down for nothing. With **pre-vote**, a would-be candidate first asks whether it *could* win, without incrementing its term, and only proceeds if a majority would vote for it. etcd and others implement it.
- **Client interaction.** Clients send requests to the leader (followers redirect them). If a leader crashes after committing but before replying, the client retries and the command could execute twice, so clients attach unique ids and the state machine discards duplicates ([[d4-idempotency]]).

### Raft compared with Paxos and Zab

**Paxos** (Leslie Lamport, published 1998) decides a single value in two phases: a proposer obtains promises from a majority not to accept older proposals (prepare/promise), then asks them to accept its value (accept/accepted). **Multi-Paxos** runs this for a sequence of log slots with a stable leader skipping the first phase, which makes it look much like Raft in steady state. Paxos permits more flexibility (for example, any node can propose) but leaves much of a practical system unspecified, which is why Raft's complete, prescriptive description won wide adoption. **Zab** (ZooKeeper Atomic Broadcast) is a leader-based atomic broadcast protocol with epochs and a recovery phase, close to Raft in spirit. Google's Chubby lock service and Spanner use Paxos variants.

| Aspect | Raft | Multi-Paxos | Zab |
|---|---|---|---|
| Leader | Required; strong leader | Optional in theory, used in practice | Required |
| Election restriction | Only candidates with up-to-date logs win | New leader learns missing values during the prepare phase | New leader synchronises followers in a recovery phase |
| Specification | Complete, including membership and compaction | Core is minimal; much left to implementers | Specified for ZooKeeper |
| Where you meet it | etcd, Consul, CockroachDB, TiKV, Kafka KRaft | Chubby, Spanner, many in-house systems | ZooKeeper |

```quiz
Q: In a 5-node Raft cluster, the term-4 leader appends entry 20, replicates it to two followers (so 3 of 5 servers hold it) and crashes before telling anyone it is committed. No server holds any entry from a later term. What happens to entry 20?
- [ ] It is lost, because it was never committed
- [ ] It is already committed, so the new leader can apply it immediately without any further step
- [x] It survives: a candidate lacking it cannot collect a majority, because the two live followers holding it refuse to vote for a less up-to-date log; it becomes committed once the new leader commits an entry from its own term after it
- [ ] The cluster must be restored from a snapshot before it can continue
> The four live servers are the two followers holding entry 20 and two that lack it. A candidate without entry 20 can get at most two votes (its own and the other lacking server), short of the three it needs, so the next leader holds entry 20 and, by log matching, will replicate it everywhere. But a new leader does not commit an old-term entry by counting copies; it commits its own term's no-op, which commits entry 20 with it. The danger the rule protects against (the Raft paper's Figure 8) needs a competing entry from a later term at the same index, which this scenario rules out. No client was told entry 20 succeeded, so the retry with a unique id stays safe either way.
```

## Gossip protocols {#d4-gossip}

A **gossip protocol** (also called an epidemic protocol) spreads information through a cluster the way a rumour spreads through an office: every so often, each node picks a few other nodes at random and exchanges what it knows with them. No node is in charge, no node needs to know the state of the whole system up front, and yet news reaches every node quickly and reliably. Gossip is used mostly for **cluster membership** (who is in the cluster, who is alive, what address and data ranges each node has) and **failure detection**, and as a background repair mechanism for replicated data.

### How fast does it spread?

Suppose one node learns a fact. In each round, every node that knows it tells a couple of random peers. The number of informed nodes roughly multiplies each round until most nodes know, then the last few stragglers are reached by the many nodes now gossiping. The total number of rounds grows with the **logarithm** of the cluster size: doubling the cluster adds about one round.

```js title="gossip-spread.js"
// One node learns a fact (say "node 17 is down"). Every round, each node that knows it
// tells `fanout` peers chosen at random (push gossip). How many rounds until all N know?
function mulberry32(seed) {
  return () => {
    seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
function spread(n, fanout, rand) {
  const knows = new Uint8Array(n);
  knows[0] = 1;
  let count = 1, rounds = 0, messages = 0;
  const trace = [];
  while (count < n) {
    rounds++;
    const tellers = [];
    for (let i = 0; i < n; i++) if (knows[i]) tellers.push(i);
    for (const _ of tellers)
      for (let f = 0; f < fanout; f++) {
        const peer = Math.floor(rand() * n);
        messages++;
        if (!knows[peer]) { knows[peer] = 1; count++; }
      }
    trace.push(count);
  }
  return { rounds, messages, trace };
}
const rand = mulberry32(5);
const r = spread(1000, 2, rand);
console.log('N=1000, fanout 2, nodes informed after each round:');
console.log(' ', r.trace.join(' '));
console.log('');
console.log('     N  fanout  rounds  messages per node   log2(N)');
for (const n of [100, 1000, 10000])
  for (const fanout of [1, 3]) {
    const x = spread(n, fanout, rand);
    console.log(`${String(n).padStart(6)}  ${String(fanout).padStart(6)}  ${String(x.rounds).padStart(6)}` +
      `  ${(x.messages / n).toFixed(1).padStart(17)}   ${Math.log2(n).toFixed(1).padStart(7)}`);
  }
```

```output
N=1000, fanout 2, nodes informed after each round:
  3 9 27 77 205 474 809 966 995 1000

     N  fanout  rounds  messages per node   log2(N)
   100       1      11                4.3       6.6
   100       3       6                7.6       6.6
  1000       1      17                7.0      10.0
  1000       3       8                8.5      10.0
 10000       1      25               11.6      13.3
 10000       3      10                9.5      13.3
```

The first line shows the classic S-curve: slow start (3, 9, 27), explosive middle (205, 474, 809), and a tail while the last few nodes are found. The table shows the scaling: going from 100 to 10,000 nodes, a hundred times more, takes only about two to four times as many rounds, and each node sends only about ten messages in total. With a one-second gossip interval, news reaches 10,000 nodes in about ten seconds with fanout 3. That is the attraction: **cost per node stays small and nearly flat as the cluster grows, and there is no central point to overload or lose.**

Three styles exist. In **push**, informed nodes send to random peers (as simulated). In **pull**, every node asks random peers what is new, which finishes the tail faster, because uninformed nodes are the ones asking. **Push-pull** exchanges state both ways and converges fastest. Real implementations exchange *digests* (node id and version per piece of state) first and then send only what the other side lacks, to save bandwidth.

### Failure detection: SWIM and phi accrual

Knowing who is alive is the most common use of gossip. Two techniques are worth recognising.

**SWIM** (Scalable Weakly-consistent Infection-style process group Membership, 2002) avoids all-to-all heartbeats. Each period, a node pings one random member. If no ack arrives in time, it asks k other members to ping that node on its behalf (an **indirect ping**), which separates "the target is down" from "the path between me and the target is bad". If nobody gets an answer, the target is marked **suspect** rather than dead, and the suspicion is gossiped; the suspect can refute it by gossiping that it is alive with a higher incarnation number. Only if the suspicion is not refuted within a timeout is the node declared dead, and that news is gossiped too. HashiCorp's memberlist library (behind Consul and Nomad's gossip layer, via Serf) is based on SWIM with extensions.

The **phi accrual failure detector** (2004) replaces a fixed timeout with a suspicion level. Each node records the intervals between heartbeats it receives from a peer and computes φ, a number that grows the longer the current silence lasts *relative to that peer's normal pattern*. A peer whose heartbeats are usually regular becomes suspect quickly; one on a jittery link is given more slack. Cassandra and Akka use it; Cassandra's `phi_convict_threshold` defaults to 8.

### Anti-entropy

Gossip also repairs data. Two replicas periodically compare what they store and fix differences. To avoid sending everything, they compare **Merkle trees**: trees of hashes over ranges of keys, where a parent's hash covers its children. If the root hashes match, the replicas agree; if not, they descend only into subtrees whose hashes differ, finding the divergent keys with little data exchanged. Cassandra's repair and Dynamo-style stores use this ([[d4-quorums]]).

### Gossip versus a consensus-backed registry

| Aspect | Gossip membership | Consensus-backed registry (etcd, ZooKeeper) |
|---|---|---|
| Consistency of views | Eventually consistent; nodes may briefly disagree on who is alive | Linearizable; everyone sees the same membership |
| Scale | Thousands of nodes; cost per node nearly flat | Writes go through one leader; watches fan out from a few servers |
| Behaviour in a partition | Each side keeps working and marks the other side dead | Only the majority side can change membership |
| Central dependency | None (seed nodes only help new nodes join) | The registry cluster |
| Speed of news | Seconds (log N rounds of the gossip interval) | Milliseconds to commit; watchers notified promptly |
| Choose this when... | Large peer-to-peer clusters where approximate, fast-enough membership is fine | Decisions that must be unique: leader, lock holder, shard ownership |

Many systems use both: Cassandra gossips membership and token ownership, but uses a Paxos-based protocol for lightweight transactions; Consul gossips membership among thousands of agents and uses Raft among a handful of servers for its catalogue and key-value store.

**Seed nodes** are a few well-known addresses that a new node contacts to join the gossip. They are not leaders: once joined, a node gossips with everyone, and losing all seeds only stops *new* nodes from joining.

```quiz
Q: A 2,000-node cluster uses gossip for membership. A network partition splits it into 1,200 and 800 nodes for ten minutes. What happens to membership, and what follows from it?
- [ ] Gossip stops on both sides until the partition heals, because no majority can be formed
- [x] Each side keeps gossiping and, after the failure-detection timeouts, marks the other side's nodes as down; anything that needs a single agreed decision, such as one leader or one owner per shard, must come from a quorum-based mechanism rather than gossip
- [ ] The 800-node side shuts itself down because it lacks seed nodes
- [ ] Membership stays correct on both sides because SWIM's indirect pings route around the partition
> Gossip has no notion of a majority: both sides converge on their own view, each believing the other is dead. That is fine for routing around failures, but if both sides used their membership view to elect a leader or claim data ownership, they would create split brain. Decisions that must be unique belong to consensus, which only the majority side can reach. Indirect pings help when a single path is bad, not when every path to the other side is cut.
```

## Split brain, leases and fencing tokens {#d4-split-brain-fencing}

**Split brain** is the state in which two nodes both believe they are the leader (or both believe they hold the same lock) and both act on that belief: accepting writes, running the same job, or modifying the same file. Its results range from duplicated work to silently corrupted data, and they are often discovered long after the fact. This section explains how it happens even with a correct election protocol, and the two tools that prevent the damage: **leases**, which bound how long a leader may act without reconfirming, and **fencing tokens**, which let the protected resource reject a stale leader.

### How split brain happens

Elections guarantee at most one leader *per term*, as decided by a majority. They cannot reach inside the old leader's process. Three common scenarios:

1. **Partition.** The old leader is cut off from the majority, which elects a new leader. The old leader, still reachable by some clients, keeps serving them until it notices it has lost contact.
2. **Process pause.** The leader stops for longer than the election timeout (a long garbage-collection pause, a VM migration, a swap storm). The others elect a new leader. The old one wakes up, has no idea time passed, and finishes the write it was in the middle of.
3. **Lease expiry by the wrong clock.** A lock holder checks "my lease is valid until 12:00:30, and my clock says 12:00:20, so I can write". If its clock is slow, or it pauses between the check and the write, the lease has in fact expired and someone else holds the lock.

The pause scenario is the hardest, because no amount of checking helps: the process can pass every check and then pause right before the write.

```mermaid title="A paused lock holder and a fencing token"
sequenceDiagram
  participant C1 as Client 1
  participant L as Lock service
  participant C2 as Client 2
  participant S as Storage
  C1->>L: acquire
  L-->>C1: granted, token 33, lease 10 s
  Note over C1: GC pause of 15 s, lease expires
  C2->>L: acquire
  L-->>C2: granted, token 34
  C2->>S: write with token 34
  S-->>C2: ok, highest token is now 34
  Note over C1: wakes, believes it still holds the lock
  C1->>S: write with token 33
  S-->>C1: rejected, 33 is older than 34
```

What to notice: client 1 did nothing wrong by its own reckoning; it could not know it had been paused. The protection works because **the storage, not the client, makes the final check**.

### Leases

A **lease** is a lock or leadership grant that expires automatically after a fixed duration unless renewed. Leases solve the "crashed holder never releases" problem: if the holder dies, the lease runs out and someone else can take over, with no human involved. The holder renews well before expiry (say, every 3 seconds for a 10-second lease) and must stop acting if a renewal fails.

Leases depend on time, so they need care:

- The **grantor** (the lock service) decides expiry by its own clock and should wait a little longer than the lease before granting it to someone else, to absorb clock-rate differences.
- The **holder** should measure the remaining lease with its **monotonic** clock from the moment it *sent* the request (the conservative choice), and stop acting with a safety margin before expiry.
- Even done perfectly, a lease cannot protect against a pause between "check lease" and "perform write". That is why leases are combined with fencing.

### Fencing tokens

A **fencing token** is a number, issued with each grant of a lock or leadership, that **increases every time** the lock is granted. The holder sends its token with every write to the protected resource, and the resource **remembers the highest token it has accepted and rejects any write with a lower one**. A deposed holder's token is necessarily lower than its successor's, so its late writes bounce, however long it was paused.

Where do tokens come from? Anything monotonic and agreed: ZooKeeper's `zxid` or a znode's version, etcd's revision or lease id, the Raft term of a leader, or a counter incremented with a compare-and-set in a consistent store. The Java program below simulates the scenario in the diagram, with and without a storage that checks tokens.

```java title="FencingDemo.java"
import java.util.ArrayList;
import java.util.List;

public class FencingDemo {
    // A lock service that grants time-limited leases, each with a strictly increasing token.
    static class LockService {
        private long nextToken = 33;
        private String holder;
        private long expiresAt;

        Long acquire(String client, long now, long leaseSec) {
            if (holder != null && now < expiresAt) return null;   // still held by someone
            holder = client;
            expiresAt = now + leaseSec;
            return nextToken++;
        }
    }

    // Storage that remembers the highest token it has seen, if fencing is switched on.
    static class Storage {
        private final boolean fencing;
        private long highestToken = -1;
        final List<String> log = new ArrayList<>();

        Storage(boolean fencing) { this.fencing = fencing; }

        boolean write(String client, long token, String data, long now) {
            if (fencing && token < highestToken) {
                log.add("t=" + now + "s REJECTED " + client + " (token " + token
                        + " < " + highestToken + ")");
                return false;
            }
            highestToken = Math.max(highestToken, token);
            log.add("t=" + now + "s wrote '" + data + "' for " + client + " (token " + token + ")");
            return true;
        }
    }

    static void run(boolean fencing) {
        LockService locks = new LockService();
        Storage storage = new Storage(fencing);
        long leaseSec = 10;

        long t1 = locks.acquire("client-1", 0, leaseSec);        // t = 0 s: client-1 gets the lock
        // client-1 now stalls in a 15-second garbage-collection pause (t = 1 s .. 16 s).
        Long early = locks.acquire("client-2", 5, leaseSec);  // t = 5 s: still held
        Long t2 = locks.acquire("client-2", 11, leaseSec);    // t = 11 s: lease has expired
        storage.write("client-2", t2, "balance=70", 12);
        storage.write("client-1", t1, "balance=100", 16);        // wakes up, still "holds" it

        System.out.println((fencing ? "With" : "Without") + " fencing:");
        System.out.println("  client-2 at t=5s got lock? " + (early != null)
                + "; at t=11s got token " + t2);
        storage.log.forEach(line -> System.out.println("  " + line));
    }

    public static void main(String[] args) {
        run(false);
        run(true);
    }
}
```

```output
Without fencing:
  client-2 at t=5s got lock? false; at t=11s got token 34
  t=12s wrote 'balance=70' for client-2 (token 34)
  t=16s wrote 'balance=100' for client-1 (token 33)
With fencing:
  client-2 at t=5s got lock? false; at t=11s got token 34
  t=12s wrote 'balance=70' for client-2 (token 34)
  t=16s REJECTED client-1 (token 33 < 34)
```

Without fencing, client 1's stale write lands last and overwrites client 2's correct balance: classic split-brain corruption, with every component behaving "correctly". With fencing, the storage rejects it. Notice what the lock service did right in both runs: it refused client 2 at t = 5 s and granted at t = 11 s. The lock service alone could not prevent the corruption; **the check has to happen where the data is**. The time handling is simulated with plain numbers so the run is deterministic; a real system would also use a monotonic clock on the holder's side.

### When the resource cannot check tokens

Fencing requires the protected resource to cooperate. Options when it does not:

- **Conditional writes as fencing**: make every write conditional on the current owner or epoch stored with the data (`UPDATE ... WHERE owner_epoch = 41`). Databases and object stores with compare-and-set can do this even if they do not know about locks.
- **Quorum-based leadership in the data system itself**: in Raft, a deposed leader's AppendEntries carry an old term and every follower rejects them, so the replicated log is self-fencing. Split brain matters most when leadership is decided in one system and the data lives in another.
- **STONITH** ("shoot the other node in the head"): before promoting a new leader, forcibly power off or isolate the old one (through a power controller, the cloud API, or revoking its storage or network access). Common in database high-availability clusters; it fails if the fencing action itself cannot reach the old node, so the safe behaviour is then to *not* promote.
- **Make the work idempotent**: if running a job twice is harmless, a brief overlap of two leaders costs only wasted work ([[d4-idempotency]]).

> [!NOTE] The Redlock debate
> Redis's documentation describes Redlock, an algorithm for a distributed lock across several independent Redis nodes. Martin Kleppmann published a well-known critique in 2016 arguing that, because it relies on timing assumptions and does not produce fencing tokens, it is unsafe for locks that protect correctness; Redis's author published a rebuttal. The practical lesson accepted on both sides is narrower: a lock used purely for **efficiency** (avoid doing the same work twice) can tolerate occasional overlap, while a lock used for **correctness** (never corrupt the data) needs a consensus-backed lock service *and* fencing at the resource.

```quiz
Q: A service elects its leader with a 15-second etcd lease. The leader renews every 5 seconds and checks "lease still valid" before each write to a shared object store. Writes from an old leader occasionally overwrite a new leader's output. What is the most robust fix?
- [ ] Shorten the lease to 5 seconds and renew every second
- [ ] Synchronise all clocks with NTP so lease checks are accurate
- [x] Attach a monotonic fencing token (for example the etcd revision of the leadership key) to every write, and make the object store accept a write only if its token is at least the highest seen (for example with a conditional write on a stored epoch)
- [ ] Have the leader check the lease twice before every write
> Any check made by the leader can be invalidated by a pause between the check and the write, so tighter timing, better clocks or more checks only make the race rarer. Fencing moves the final decision to the resource, which compares tokens and rejects stale ones regardless of how long the old leader was paused. If the store cannot compare tokens itself, a conditional write on a stored epoch achieves the same effect.
```

## Failure walkthroughs

### The Raft leader crashes

Setup: a 3-node etcd cluster in three zones, heartbeat 100 ms, election timeout randomised around 1,000–2,000 ms (etcd randomises above its configured base).

1. **t = 0** — The leader's machine loses power. Writes in flight that were committed on a majority but not yet answered are durable; the clients never hear back.
2. **t = 0–1.2 s** — Followers hear no heartbeats. Clients' writes time out or are refused; reads that require linearizability also fail, because only a leader can serve them.
3. **t ≈ 1.2 s** — Follower B's timer fires first. It increments the term, votes for itself and asks C. C's log is no more up to date than B's, so C votes yes: B has 2 of 3 and becomes leader.
4. **t ≈ 1.2 s** — B appends a no-op in the new term and replicates it to C, committing everything that was on a majority under the old leader. It begins heartbeats.
5. **Clients** retry against the new leader (clients learn it from any member). Requests retried with unique ids are applied once.
6. **Later** — The old leader reboots, sees the higher term in B's messages, becomes a follower and has any uncommitted tail of its log overwritten. Total write unavailability: around one to two seconds.

### A partition isolates the leader with a minority

1. A 5-node cluster: leader L and follower F1 in zone A; F2, F3, F4 in zones B and C. Zone A is cut off.
2. L keeps receiving client writes in zone A, appends them, but can reach only F1: two of five, not a majority. **Nothing commits**; those clients time out.
3. In zones B and C, after an election timeout, F2 is elected in a higher term with votes from F3 and F4. Clients that can reach B and C carry on.
4. If L uses leader leases for local reads, it must stop serving them once its lease (shorter than the election timeout) runs out; otherwise zone A clients could read stale data while F2 accepts new writes.
5. When the partition heals, L sees the higher term, steps down, and discards its uncommitted entries. No client was told those writes succeeded, so nothing acknowledged is lost. The minority side paid in availability, not correctness.

### A long pause in a lock holder

1. A batch worker holds a ZooKeeper lock for "nightly-billing" and pauses for 40 seconds in garbage collection; its session timeout is 30 seconds.
2. ZooKeeper expires the session and deletes the ephemeral lock node; a standby worker acquires the lock and starts billing.
3. The first worker resumes and, unaware, continues issuing invoices.
4. With fencing (the billing table stores the lock's version or `zxid` per run, and each invoice insert checks it), the old worker's inserts fail and it exits. Without it, customers are billed twice; with idempotent invoice ids per customer and period, the duplicates are rejected anyway. Both are reasons to design for overlap rather than assume it cannot happen.

### A clock jumps

1. NTP on one database node had been failing for a week; its clock drifted 4 seconds slow. A fix is deployed and NTP steps the clock forward by 4 seconds.
2. Anything that measured durations with the wall clock (timeouts, rate limits, lease remaining) sees 4 seconds vanish at once: leases appear expired, timeouts fire, rate-limit windows reset.
3. Anything that ordered writes by this node's wall-clock timestamps (last writer wins) had been losing this node's writes for a week whenever another node wrote the same key within 4 seconds.
4. Fixes: durations on monotonic clocks, ordering with logical or hybrid clocks or a single sequencer, and monitoring clock offset as a health signal (alert well before the offset reaches the maximum the system assumes).

## In real systems

- **etcd** is a Raft-based key-value store and the backing store for Kubernetes. It provides linearizable reads and writes, multi-version revisions, leases, watches and an election API; clusters are typically 3 or 5 members with small data.
- **ZooKeeper** uses Zab and offers a hierarchical namespace with ephemeral and sequential nodes, watches and sessions; it has long been the coordination service for Hadoop, HBase, older Kafka and many in-house systems.
- **Consul** uses Raft among a few server nodes for its catalogue and key-value store, and SWIM-based gossip among all agents for membership and failure detection.
- **Kafka** originally kept its metadata in ZooKeeper; **KRaft** mode moves it into a Raft-replicated metadata log inside Kafka's own controllers, and Kafka 4.0 removed ZooKeeper support altogether. Per-partition replication still uses leader epochs and in-sync replica sets rather than full consensus.
- **MongoDB** replica sets elect a primary with a Raft-inspired protocol, and use hybrid logical clocks for cluster time.
- **CockroachDB, TiKV and YugabyteDB** run one Raft group per data range, so a large cluster has many thousands of independent Raft groups, and use hybrid logical clocks for transaction timestamps.
- **Spanner** uses Paxos groups per split plus TrueTime's bounded clock uncertainty and commit wait to give externally consistent transactions worldwide.
- **Cassandra** gossips membership and token ownership, detects failures with phi accrual, repairs with Merkle trees, and uses Paxos for lightweight transactions (`IF NOT EXISTS`).
- **Redis Cluster** gossips cluster state over its cluster bus and uses a majority of primaries to authorise a replica's failover, with configuration epochs to order competing claims.

## Trade-offs and alternatives

| Approach | Latency | Consistency | Cost | Complexity | Failure behaviour | Choose this when... |
|---|---|---|---|---|---|---|
| Single node, no coordination | Lowest | Trivially consistent | Lowest | Lowest | Down when it is down | A brief outage is acceptable and failover can be manual |
| Primary with async failover, no consensus | Low | Strong on the primary; risk of loss and split brain on failover | Low | Moderate; needs fencing | Fast failover, possible lost or duplicated writes | Most application databases, with fencing and careful tooling |
| Consensus cluster (etcd, ZooKeeper, Raft inside the store) | One majority round trip per write (milliseconds in a region, tens of milliseconds across regions) | Linearizable | 3–5 nodes, ideally across zones | Low to use, high to build | Minority side unavailable; automatic, safe leader change | Leader election, locks, configuration, shard maps, metadata, consistent databases |
| Gossip membership | No write path; news in seconds | Eventually consistent views | Low per node | Moderate | Each partition side keeps working with its own view | Large clusters needing approximate liveness and topology |
| Logical or hybrid clocks | Metadata overhead only | Causal ordering; HLC close to real time | Low | Low to moderate | No coordination, so no unavailability | Ordering events, detecting conflicts, MVCC timestamps without special hardware |
| Bounded-uncertainty clocks (TrueTime-style) | Commit wait of a few milliseconds | Externally consistent timestamps | High (time infrastructure) | High | Waits grow if uncertainty grows | Globally distributed transactional databases |

## Common mistakes

**Ordering events by wall-clock timestamps from different machines.** Skew of even tens of milliseconds reorders writes. Use a sequencer, a consensus log, or logical or hybrid clocks, and keep wall-clock timestamps for display.

**Measuring timeouts and leases with the wall clock.** NTP steps make durations jump. Use the monotonic clock.

**Running an even-sized consensus cluster, or two nodes.** Four nodes tolerate one failure, like three; two tolerate none. Use 3 or 5 voters.

**Spreading a consensus cluster so that one site holds a majority.** With nodes 2 + 1 across two data centres, losing the site with two stops the cluster. Use three sites (even if the third holds only one tie-breaking member).

**Assuming that a correct election prevents split brain.** It prevents two leaders in the same term, not an old leader acting late. Fence at the resource.

**Building a "lock" from a cache key with a time-to-live and no fencing for correctness-critical work.** Pauses and failovers let two holders overlap. Use a consensus-backed lock plus fencing, or make the work idempotent.

**Using a consensus store as a general database.** etcd and ZooKeeper are built for small, critical, slowly changing data. High write volume or large values hurt every client of the cluster, including Kubernetes itself.

**Election timeouts that are too short or not randomised.** Short timeouts turn garbage-collection pauses and network blips into elections; fixed timeouts cause repeated split votes.

**Treating gossip membership as agreement.** Gossip views diverge during partitions; never derive a unique decision (leader, owner) from them alone.

## Interview perspective

These topics appear as deep dives once you have drawn a design: "your scheduler has a leader, what if it dies?", "how do two replicas agree on order?", "why not use timestamps?", "how does Kafka or Cassandra know which nodes are alive?", "how do you implement a distributed lock?".

> [!INTERVIEW] What a strong answer sounds like
> "Only one scheduler instance may assign jobs, so I'd run three instances and elect a leader through etcd: each campaigns on a key attached to a 10-second lease, the holder renews every 3 seconds, and if it dies the lease expires and another takes over within about 10 seconds. Election alone isn't enough, because a paused old leader could still act, so every job assignment carries the leader's etcd revision as a fencing token, and the jobs table only accepts an assignment whose token is at least the highest it has stored. Workers also use job ids as idempotency keys, so a rare double assignment can't double-execute. etcd itself is a 3-node Raft cluster across three zones, so it survives one zone, and writes cost a few milliseconds, which is fine for a few hundred assignments a second."

Questions you should expect, and what a strong answer covers:

- **"Why can't we order events by timestamp?"** Skew, drift, jumps and pauses; the LWW data-loss example; monotonic clocks for durations; logical, hybrid or bounded-uncertainty clocks, or a sequencer, for order.
- **"Explain Lamport clocks / vector clocks."** Happened-before; the update rules; Lamport is consistent with causality but cannot detect concurrency; vector clocks can, at a size cost; version vectors in practice.
- **"What is consensus and why majorities?"** Agreement, validity, termination; safety always, liveness under partial synchrony; overlap of majorities; 2f + 1 nodes for f failures; CP behaviour; FLP as the reason for timeouts.
- **"How does Raft work?"** Terms, randomised election timeouts, the up-to-date vote rule, AppendEntries with the consistency check, commit on a majority in the current term, followers' logs repaired by the leader.
- **"How do you elect a leader in your system?"** Use a coordination service or the database's own consensus; leases; terms; and fencing.
- **"How do nodes know who is alive?"** Heartbeats and timeouts; gossip with SWIM or phi accrual for large clusters; a registry with leases for strongly consistent membership.

Follow-ups interviewers push on: "What if the leader is only slow, not dead?", "What happens in a 2–3 split?", "Why not two nodes?", "How long does failover take, in numbers?", "Can a Raft cluster scale writes?" (no, one leader per group; shard into many groups), and "How does a deposed leader find out?".

Mistakes that cost candidates: using `System.currentTimeMillis()` or `Date.now()` to order cross-machine events; claiming consensus guarantees progress during any partition; proposing an even number of nodes; describing leader election without fencing; confusing consensus with load balancing or gossip; and proposing to implement Paxos or Raft from scratch instead of using etcd or ZooKeeper.

## Practice

### Easy: vector clock verdicts

For each pair of vector clocks from a three-process system, say whether the first happened before the second, after it, or concurrently: (a) [2, 0, 1] and [3, 1, 1]; (b) [1, 2, 0] and [2, 1, 0]; (c) [4, 2, 2] and [4, 2, 2]; (d) [0, 0, 3] and [1, 1, 3].

> [!HINT] Hint
> A happened before B if every entry of A is less than or equal to B's and at least one is strictly less.

> [!HINT] Solution
> (a) 2 ≤ 3, 0 ≤ 1, 1 ≤ 1, with strict inequalities: **first happened before second**. (b) 1 < 2 but 2 > 1: **concurrent**. (c) Identical vectors: the **same event** (two distinct events on the same process always differ in that process's entry). (d) 0 ≤ 1, 0 ≤ 1, 3 ≤ 3: **first happened before second**.

### Medium: size and place a coordination cluster

A platform runs in three regions (A, B, C) with 60–80 ms round trips between regions and 1 ms between zones within a region. It needs a coordination service for leader election and shard ownership that keeps working if any one region is lost. (1) How many voting members, and where? (2) Estimate write latency for a client in region A. (3) The team proposes 2 members in A and 1 in B to "keep writes fast". What does that design survive, and what does it not? (4) Reads of shard ownership happen 50,000 times per second; how do you serve them without overloading the cluster?

> [!HINT] Hint
> Surviving a region means no region may hold a majority. Write latency is set by the nearest majority, not by the slowest member.

> [!HINT] Solution
> (1) Five voters spread 2 + 2 + 1 across A, B and C (or three voters, one per region). No region holds a majority (3 of 5), so losing any one region leaves at least three members, a majority.
>
> (2) With the leader in A and two members there, a write commits once three members have it: the two in A plus the nearest remote member. Latency ≈ client round trip (1 ms) + fsync (about 1 ms) + one cross-region round trip (about 60–70 ms) ≈ **65–75 ms**. If the leader moves to C (one member), it still needs two others, both remote, still about one cross-region round trip.
>
> (3) With 2 members in A and 1 in B, writes commit within region A in a few milliseconds, but losing region A loses the majority, so the service stops: it does not meet the requirement. It survives losing B, or one of the members in A, only.
>
> (4) Do not send 50,000 reads per second to the consensus cluster. Clients **cache** the shard map and **watch** for changes (etcd watches or ZooKeeper watches), so reads are local memory lookups and the cluster sends only changes. Stale cache entries are made safe by **epochs**: each shard owner checks the epoch on requests and rejects ones with an older map version, so a client with a stale view gets a "moved" error and refreshes.

### Hard: a scheduler that never runs a job twice

Design a distributed cron service for 200,000 jobs per day across 5,000 tenants, where each job run must start within 5 seconds of its scheduled time, no run may be executed twice for effects that matter (emails, charges), and the system must survive the loss of any single machine or zone. Cover leader election (or why not one leader), how due jobs are claimed by workers, what happens when a worker pauses mid-job, how clocks are used, and what the failure behaviour is if the coordination service is unavailable.

> [!HINT] Hint
> A single leader is a bottleneck and a single point of slowness; partitioning jobs among several leaders may help. Think about claims with leases and fencing at the place where effects happen, and which clock decides "is this job due".

> [!HINT] Solution
> **Scale check**: 200,000 runs per day is about 2.3 per second on average; peaks at the top of the hour may be 100 times that, about 230 per second, still modest.
>
> **Partitioned leadership**: split jobs into, say, 64 partitions by hash of job id. Each partition has one **scheduler leader**, elected through etcd (a 3-node cluster across three zones) with a 10-second lease; any scheduler instance can lead any partition, so load spreads and a failure affects only the partitions its instance led, which move within about 10 seconds. Each leadership grant comes with a **fencing token** (the etcd revision of the leader key).
>
> **Clocks**: "is this job due" is decided by the partition leader's wall clock (synchronised with NTP and monitored for offset), because schedules are in human time; a few hundred milliseconds of skew is acceptable against a 5-second start target. Leases and timeouts use monotonic clocks.
>
> **Claiming and running**: when a run is due, the leader inserts a row `runs(job_id, scheduled_for, token, state='claimed')` into a consistent database with a **unique constraint on (job_id, scheduled_for)**, so a second leader (a deposed one, or a duplicate trigger) cannot create a second run. The insert is conditional on the partition's stored token (`WHERE token >= highest_seen`), so a paused old leader's claim is rejected. A worker picks up the run with its own lease (visibility timeout) and fencing token from the database row's version.
>
> **Effects exactly once**: the worker passes an **idempotency key** derived from `(job_id, scheduled_for)` to every side effect: the email service and the payment provider deduplicate on it ([[d4-idempotency]]). If a worker pauses beyond its lease, the run is reassigned; when the old worker wakes, its status update is rejected by the version check, and any effect it repeats is deduplicated by the key. "Never executed twice" is therefore a property of effects, achieved by idempotency, not of processes, which no lease can guarantee.
>
> **Coordination service down**: current leaders keep their leases only until expiry, then must stop scheduling (they cannot prove leadership). New runs are delayed, not duplicated; due runs are caught up from the database when etcd returns, with a rule for how late is too late (skip or run late, per job). Workers already holding runs finish them, since their fencing is in the database. The design prefers delay over duplication, which matches the requirement.

## Quick revision {#quick-revision}

- No global clock, unbounded message delay, and crash-versus-slow is indistinguishable: these three facts drive everything here.
- Wall clocks are synced by NTP (about 1 ms in a data centre, tens of ms over the internet), drift (Spanner assumes up to 200 ppm, 17 s per day uncorrected) and jump; monotonic clocks are for durations on one machine only. Pauses (GC, VM) stop time for a process.
- LWW with wall-clock timestamps loses any write that comes within the skew of another. Use a sequencer, consensus, logical or hybrid clocks, or TrueTime-style bounded uncertainty with commit wait.
- Happened-before: same process order, send before receive, transitive; otherwise concurrent. Lamport: tick on each event, max + 1 on receive; A → B implies L(A) < L(B), not the converse. Vector clocks: one entry per process, element-wise max on receive; exact detection of causality and concurrency. Version vectors per replica in practice. HLC: physical time plus counter, causal, close to real time.
- Causality is a partial order; Lamport plus process id gives a total order consistent with it, but only knowable after hearing from everyone. Decisions now need total order broadcast, which is equivalent to consensus (or a single sequencer).
- Consensus: agreement, validity, termination; safety always, liveness under partial synchrony (FLP). Majority quorums overlap; n = 2f + 1; odd sizes, 3 or 5 voters. CP during partitions. Crash faults, not Byzantine.
- Leader election: terms or epochs, one vote per term, majority wins; heartbeats and randomised election timeouts (Raft suggests 150–300 ms); coordination services (ZooKeeper ephemeral sequential nodes, etcd leases, Kubernetes Lease). Bully elects two leaders in a partition.
- Raft: follower, candidate, leader; vote only for a log at least as up to date; AppendEntries with prevLogIndex and prevLogTerm; log matching; commit on a majority and only by counting current-term entries (no-op on election); snapshots; single-server membership changes; ReadIndex or leases for linearizable reads; pre-vote.
- Gossip: random peer exchange, O(log N) rounds, flat per-node cost; push, pull, push-pull; SWIM with indirect pings and suspicion; phi accrual; Merkle-tree anti-entropy; seed nodes; eventually consistent views, never a source of unique decisions.
- Split brain: two nodes acting as leader. Causes: partition, pause, wrong-clock lease checks. Leases bound the damage and self-expire; fencing tokens (monotonic per grant) checked at the resource stop stale writes; also conditional writes on epochs, STONITH and idempotent work.

## Key takeaways {#key-takeaways}

- Physical clocks cannot order events across machines safely; measure durations with monotonic clocks and order events with logical clocks, a sequencer or consensus.
- Lamport timestamps never contradict causality; vector clocks additionally reveal which events are concurrent, which is what conflict detection needs.
- Consensus lets a group agree despite crashes by requiring overlapping majorities; it is always safe, live only when a majority can communicate, and best consumed through etcd, ZooKeeper or a database rather than built.
- Leader election gives at most one leader per term, using numbered terms, majority votes and randomised timeouts; Raft adds log rules that keep every committed entry through leader changes.
- Gossip spreads membership and failure information to thousands of nodes in a logarithmic number of rounds, but its views are eventual and must not decide anything that has to be unique.
- A correct election does not stop an old leader acting late; leases limit how long it believes in itself, and fencing tokens checked by the resource make its late actions harmless.
