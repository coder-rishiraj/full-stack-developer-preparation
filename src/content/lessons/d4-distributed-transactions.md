---
summary: When one business action changes data in several services or databases, no single database transaction can make it all-or-nothing. This lesson teaches the tools engineers use instead, from two-phase commit and its blocking problem to the transactional outbox, sagas with compensations, and durable workflow engines, and how to choose between them.
difficulty: advanced
minutes: 115
objectives:
  - Explain why a local ACID transaction stops at a service or database boundary, and what goes wrong with naive dual writes
  - Trace two-phase commit through success, abort and coordinator failure, and explain why it blocks and where it is still used
  - Implement the transactional outbox and compare polling relays with change data capture
  - Design a saga with orchestration or choreography, including its compensations, pivot step and isolation countermeasures
  - Choose between 2PC, a saga, an outbox-driven flow and a durable workflow engine for a given business process, and justify the choice
---

## Introduction

Inside one database, "move £50 from Alice to Bob" is easy. You open a transaction, subtract from one row, add to another, and commit. The database guarantees **atomicity**: either both changes happen or neither does, even if the server loses power halfway. Decades of engineering went into that guarantee, and application code leans on it constantly ([[c7-acid]]).

Now split the system up. Orders live in the order service's database, stock in the inventory service's database, and money in a payment provider you do not control. Placing an order must create the order, reserve the stock and charge the card. There is no transaction that spans three databases owned by three teams, and a payment provider will never join one. If the card is charged and the stock reservation then fails, nothing rolls the charge back automatically. You have taken a customer's money for goods you cannot ship.

A **distributed transaction** is any business operation whose changes span more than one independently committing system: several databases, several services, a database and a message broker, or your service and someone else's API. This lesson is about the ways engineers keep such operations correct. There are two broad families. One tries to extend atomicity across systems with a coordination protocol, **two-phase commit**, which gives true all-or-nothing behaviour at the price of blocking and tight coupling. The other gives up on atomic commit and instead makes the process **reliably reach a consistent end state**: each step commits locally, messages between steps are made reliable with a **transactional outbox**, and failures are repaired by **compensating** the steps that already happened, organised as a **saga** or run by a **durable workflow engine**.

By the end you should be able to look at a business process, decide which of these tools fits it, and explain what the customer sees when each component fails.

## Before you start

- **Local transactions and isolation** — what atomicity, isolation levels and locks give you inside one database. See [[c7-transactions]] and [[c7-isolation-levels]].
- **Idempotency and delivery semantics** — every technique here retries steps, so each step must be safe to repeat. See [[d4-idempotency]], especially its sections on inbox tables and the scope of "exactly once".
- **Consensus and failure detection** — why a node cannot tell a crashed peer from a slow one. See [[d4-consensus]] and [[d4-availability]].
- **Messaging basics** — topics, partitions and consumers. See [[d5-queues]] and [[c11-kafka-foundations]].

The messaging-layer view of sagas and the outbox, with Kafka and Spring code, lives in [[c11-saga]] and [[c11-outbox]]. This lesson is the system-design view: guarantees, failure behaviour and the decision between approaches.

## The intuition: booking a holiday

You are booking a holiday that needs a flight, a hotel and a hire car from three different companies. You want all three or none: a hotel in Lisbon without a flight there is useless.

One way to do it is the **wedding ceremony**. An officiant asks each party, "Do you take this booking?" Each company checks availability, puts the seat, room and car on hold, and answers "I do". Only when all three have said yes does the officiant pronounce the booking made, and everyone finalises. If any says no, the officiant tells everyone to release their holds. That is **two-phase commit**. Its weakness is visible in the analogy: once a company has said "I do", it must keep the seat on hold and cannot give it to anyone else until the officiant speaks. If the officiant faints at that moment, three companies sit holding inventory, unable to sell it or confirm it, until the officiant wakes up.

The other way is the **travel agent with a cancellation policy**. The agent books the flight for real. Then books the hotel for real. Then tries the car, and the car company has nothing. So the agent cancels the hotel (perhaps with a small fee) and cancels the flight (perhaps getting a voucher instead of cash). Each booking was final when made; the "rollback" is a set of new actions that undo the *business effect*. That is a **saga** with **compensations**. Nobody waits on anybody, but for a while the world sees a flight booked for a trip that will not happen, and some cancellations are imperfect.

The analogy is faithful in one more way. The agent must not lose track halfway through: an agent who books the flight and the hotel, then goes home sick and forgets, leaves you with half a holiday. Real systems need the same memory, which is what a durable saga log or a **workflow engine** provides.

## Why one transaction cannot span services

Three facts make a single atomic commit across services impractical.

**Each database commits on its own.** A PostgreSQL commit is a decision made by one server and recorded in its own write-ahead log ([[c7-wal]]). A second database has its own log and makes its own decision. Nothing ties the two decisions together unless a protocol is added on top.

**Services own their data.** In a service-oriented architecture each service hides its database behind an API, so that teams can change schemas, scale and deploy independently. A transaction that locks rows in three services' databases at once breaks that independence: one team's slow query now holds another team's locks.

**Many participants cannot take part.** Payment providers, email services, partner APIs and most message brokers offer no way to "prepare" a change and commit it later. They act immediately.

The tempting workaround is the **dual write**: commit to the database, then publish an event or call the next service, in sequence, in application code. It works on every test run and fails in production, because a crash between the two steps leaves them inconsistent. Commit-then-publish loses events; publish-then-commit announces changes that never happened. The section on [[d4-outbox-cdc|the transactional outbox]] measures both and fixes them.

```mermaid title="The menu of approaches"
flowchart TB
    Q{"Can all the data live in one database?"} -->|yes| LT[Use one local transaction]
    Q -->|no| P{"Do all participants support prepare/commit, sit close together, and need strict atomicity?"}
    P -->|yes| TPC["Two-phase commit (XA, or a distributed SQL database)"]
    P -->|no| S{"Multi-step process that may need to undo steps?"}
    S -->|"no, only notify others"| OB["Local transaction + outbox + idempotent consumers"]
    S -->|yes| SG["Saga with compensations"]
    SG --> WE["Long, branching or human-in-the-loop? Run it on a workflow engine"]
```

Read the diagram from the top: the best distributed transaction is the one you avoid by keeping the data that must change together in one database. Only when that is impossible do you pick between atomic commit and a saga, and the outbox is the foundation that every saga's messaging stands on.

## Two-phase commit {#d4-2pc}

**Two-phase commit (2PC)** is a protocol that makes a transaction spanning several databases atomic: every participant commits, or every participant aborts. One node acts as the **coordinator** (often the application server's transaction manager); the databases are **participants**. The idea is to split "commit" into two steps so that no participant commits until every participant has promised it *can*.

### The protocol

**Phase 1, prepare.** The coordinator sends `PREPARE` to every participant. Each participant does everything needed to guarantee it can commit later, whatever happens: it writes all of the transaction's changes durably to its log, checks constraints, and keeps the locks on the rows involved. Then it votes **YES** ("I promise I can commit, and I will wait for your decision") or **NO** ("I cannot; I have rolled back").

**The decision.** If every vote is YES, the coordinator decides COMMIT; if any vote is NO or a participant does not answer in time, it decides ABORT. Before telling anyone, it writes the decision **durably to its own log**. That log write is the **commit point**: the instant the transaction is committed, even though no participant has applied it yet.

**Phase 2, commit or abort.** The coordinator sends the decision to every participant. Each applies it, releases its locks and acknowledges. The coordinator keeps retrying until every participant has acknowledged; only then can it forget the transaction.

```mermaid title="Two-phase commit: the happy path"
sequenceDiagram
    participant C as Coordinator
    participant A as Orders DB
    participant B as Payments DB
    C->>A: PREPARE
    C->>B: PREPARE
    Note over A,B: write changes durably, keep locks
    A-->>C: YES
    B-->>C: YES
    Note over C: log COMMIT durably (commit point)
    C->>A: COMMIT
    C->>B: COMMIT
    A-->>C: done (locks released)
    B-->>C: done (locks released)
```

What to notice: there are two promises that cannot be taken back. A participant that votes YES gives up the right to abort on its own. A coordinator that logs COMMIT gives up the right to change its mind. Those two irrevocable points are what make 2PC atomic, and they are also what make it block.

### Hands-on: the blocking problem

The Java program simulates a coordinator and two participants on a simulated clock. Scenario 3 crashes the coordinator after collecting YES votes but before logging a decision; scenario 4 crashes it after logging COMMIT but before sending it. In both, the coordinator comes back after 30 seconds.

```java title="TwoPhaseCommit.java"
import java.util.*;

// A coordinator runs two-phase commit for a transfer across two databases.
// Time is simulated in milliseconds so every run prints the same timeline.
public class TwoPhaseCommit {
    enum State { WORKING, PREPARED, COMMITTED, ABORTED }

    static final class Participant {
        final String name; final boolean canCommit;
        State state = State.WORKING; long lockedSince = -1, lockReleased = -1;
        Participant(String name, boolean canCommit) { this.name = name; this.canCommit = canCommit; }

        boolean prepare(long now) {
            if (!canCommit) { state = State.ABORTED; return false; }  // votes NO, keeps nothing
            state = State.PREPARED;          // changes forced to disk; locks now held
            lockedSince = now;               // until the coordinator's decision arrives
            return true;
        }
        void finish(State decision, long now) {
            if (state != State.PREPARED) return;   // a repeated decision is a no-op
            state = decision; lockReleased = now;
        }
        String lockInfo() {
            if (lockedSince < 0) return "no locks held";
            return lockReleased < 0 ? "locks held since t=" + lockedSince + " (BLOCKED)"
                                    : "locks held " + (lockReleased - lockedSince) + " ms";
        }
    }

    // crashAfterVotes: coordinator dies after collecting votes, before logging a decision.
    // crashAfterLog: coordinator dies after logging COMMIT, before telling anyone.
    static void run(String label, boolean bCanCommit, boolean crashAfterVotes,
                    boolean crashAfterLog, long recoverAt) {
        List<Participant> ps = List.of(new Participant("A", true),
                                       new Participant("B", bCanCommit));
        List<String> coordinatorLog = new ArrayList<>();   // durable decision log
        long now = 0;
        boolean allYes = true;
        for (Participant p : ps) { now += 5; allYes &= p.prepare(now); }  // phase 1
        System.out.println(label);
        if (crashAfterVotes) {
            System.out.println("  t=" + now + " coordinator crashes before deciding");
            printWhileDown(ps, recoverAt / 2);
            now = recoverAt;
            // recovery finds no decision in its log: presumed abort is safe
            coordinatorLog.add("ABORT");
            System.out.println("  t=" + now + " coordinator recovers, log has no decision -> ABORT");
        } else {
            coordinatorLog.add(allYes ? "COMMIT" : "ABORT");  // the commit point
            if (crashAfterLog) {
                System.out.println("  t=" + now + " coordinator logs COMMIT, then crashes");
                printWhileDown(ps, recoverAt / 2);
                now = recoverAt;
                System.out.println("  t=" + now + " coordinator recovers, re-sends COMMIT");
            }
        }
        State decision = coordinatorLog.get(0).equals("COMMIT") ? State.COMMITTED : State.ABORTED;
        for (Participant p : ps) { now += 5; p.finish(decision, now); }   // phase 2
        for (Participant p : ps) {
            System.out.println("  " + p.name + ": " + p.state + ", " + p.lockInfo());
        }
    }

    static void printWhileDown(List<Participant> ps, long t) {
        for (Participant p : ps)   // a prepared participant may not decide on its own
            System.out.println("  t=" + t + " " + p.name + " is " + p.state + ": " + p.lockInfo());
    }

    public static void main(String[] args) {
        run("1. both vote yes", true, false, false, 0);
        run("2. B votes no", false, false, false, 0);
        run("3. coordinator crashes after votes, back in 30 s", true, true, false, 30_000);
        run("4. coordinator crashes after logging COMMIT, back in 30 s", true, false, true, 30_000);
    }
}
```

```output
1. both vote yes
  A: COMMITTED, locks held 10 ms
  B: COMMITTED, locks held 10 ms
2. B votes no
  A: ABORTED, locks held 10 ms
  B: ABORTED, no locks held
3. coordinator crashes after votes, back in 30 s
  t=10 coordinator crashes before deciding
  t=15000 A is PREPARED: locks held since t=5 (BLOCKED)
  t=15000 B is PREPARED: locks held since t=10 (BLOCKED)
  t=30000 coordinator recovers, log has no decision -> ABORT
  A: ABORTED, locks held 30000 ms
  B: ABORTED, locks held 30000 ms
4. coordinator crashes after logging COMMIT, back in 30 s
  t=10 coordinator logs COMMIT, then crashes
  t=15000 A is PREPARED: locks held since t=5 (BLOCKED)
  t=15000 B is PREPARED: locks held since t=10 (BLOCKED)
  t=30000 coordinator recovers, re-sends COMMIT
  A: COMMITTED, locks held 30000 ms
  B: COMMITTED, locks held 30000 ms
```

Scenarios 1 and 2 are the protocol working as designed: locks are held for two message round trips and released. Scenarios 3 and 4 are the reason 2PC has a bad reputation. In both, the participants sit in the **prepared** (also called **in-doubt**) state for the full 30 seconds, holding row locks that block every other transaction touching those rows. They cannot decide on their own: committing might be wrong (scenario 3's coordinator never decided COMMIT), and aborting might be wrong (scenario 4's coordinator *did* decide COMMIT, and another participant may already have applied it). From inside a participant the two scenarios look identical, which is exactly why it must wait.

Two details in the code mirror real implementations. Recovery in scenario 3 decides ABORT because the log holds no decision: this is the common **presumed abort** optimisation, safe because no participant can have been told COMMIT without a logged decision. And `finish` ignores a repeated decision, because the coordinator re-sends decisions after recovery and participants must treat them idempotently.

### Why 2PC is called a blocking protocol

The blocking in the simulation is not an implementation weakness; it is inherent. A participant that voted YES has handed its fate to the coordinator, so the coordinator is a **single point of failure** for every transaction in flight. Participants can ask each other ("did you get a decision?"), which helps if any of them received one, but if none did, they must all wait. Real transaction managers bound the damage with a replicated or quickly-restarted coordinator and an operator procedure for in-doubt transactions, but the waiting itself cannot be designed away within 2PC.

Operators sometimes break the deadlock by hand, forcing an in-doubt participant to commit or roll back without the coordinator. These are called **heuristic decisions**, and they are dangerous by name: if the operator guesses differently from what the coordinator decided, the transaction ends up committed in one database and rolled back in another, which is exactly the inconsistency 2PC exists to prevent. XA transaction managers report this as a "heuristic mixed" outcome that a human must repair.

2PC also has costs when nothing fails:

- **Latency.** At least two network round trips plus a durable log write at every participant and at the coordinator. Across regions with a 70 ms round trip, that is about 140 ms before a commit is acknowledged, compared with a few milliseconds for a local commit.
- **Lock hold time.** Locks are held from the participant's first write until phase 2 arrives, so every round trip lengthens the time other transactions wait. A row updated by every transaction (a popular product's stock count) can then commit at most about 1,000 ÷ (lock hold time in ms) transactions per second: with 150 ms of hold time, under 7 per second.
- **Availability.** A transaction can commit only when every participant and the coordinator are up and reachable. If each of three participants is available 99.9% of the time, independently, the chance that all three are up is about 0.999³ ≈ 99.7%, roughly 26 hours a year when 2PC transactions cannot commit, versus under 9 hours for a single database.
- **Coupling.** Every participant must support the protocol, and the coordinator must know them all.

### Where 2PC is used in practice

**XA transactions** are the standard interface (from the X/Open XA specification) between a transaction manager and resource managers such as databases and message brokers. In Java, the **Java Transaction API (JTA)** exposes it, and application servers or libraries like Atomikos and Narayana act as coordinators. PostgreSQL implements the participant side with `PREPARE TRANSACTION 'id'` followed later by `COMMIT PREPARED 'id'` or `ROLLBACK PREPARED 'id'`; it is disabled by default (`max_prepared_transactions = 0`), and a forgotten prepared transaction keeps its locks and also stops VACUUM from cleaning up old row versions. MySQL's InnoDB supports XA as well. XA across two databases inside one data centre, run by one team, is a reasonable tool; XA across microservices owned by different teams is almost always a mistake.

**Inside distributed databases** 2PC is everywhere, and works well, because the database removes its two big weaknesses. Google Spanner runs 2PC across shards, but each participant and the coordinator are themselves **Paxos-replicated groups**, so a coordinator "crash" is a leader election measured in seconds rather than an outage; CockroachDB and YugabyteDB use similar designs built on Raft ([[d4-raft]]). Google's Percolator (built on Bigtable, and the model for TiDB's transactions) runs a client-driven 2PC in which a **primary lock** recorded in the data store itself is the commit point, so any client can resolve an abandoned transaction by checking the primary. Kafka's own transactions are coordinated by a 2PC-like protocol between a transaction coordinator and the partitions involved. The lesson is not "2PC is bad" but "2PC with a single, unreplicated coordinator across independently owned systems is bad".

**Three-phase commit (3PC)** adds a "pre-commit" phase so that participants can finish without the coordinator, but it is only safe if message delays are bounded and the network never partitions, assumptions real networks violate. It is rarely used. The theoretically sound way to make atomic commit non-blocking is to replicate the coordinator's decision with a consensus protocol, as the distributed databases above do (formalised as **Paxos Commit** by Gray and Lamport).

> [!NOTE] Atomic commit is not consensus, but it needs it to stay available
> Consensus lets nodes agree on *any* proposed value. Atomic commit requires agreement on *commit only if every participant voted yes*. 2PC solves atomic commit but blocks if the coordinator fails. Making the coordinator a replicated state machine removes that single point of failure, which is why modern distributed SQL databases combine 2PC with Raft or Paxos rather than replacing it.

```quiz
Q: In 2PC, participant A has voted YES and then loses contact with the coordinator. Participant B, which A can still reach, also voted YES and also heard nothing. What should A do?
- [ ] Abort after a timeout, because a missing decision means the coordinator failed
- [ ] Commit after a timeout, because both known participants voted YES
- [x] Keep waiting while holding its locks, because the coordinator may have decided either way and a third participant may already have applied that decision
- [ ] Ask B to act as the new coordinator and decide by majority vote
> Having voted YES, A has given up the right to decide alone. The coordinator may have logged COMMIT before crashing (and told another participant, or will tell everyone after recovery), so aborting could split the outcome. It may equally have logged nothing, or seen a NO from a participant A does not know about, so committing could also be wrong. If any reachable participant had received the decision, A could copy it; when none has, A must block. A majority vote is not part of 2PC; making the decision survive coordinator failure requires replicating the coordinator with consensus, as Spanner-style systems do.
```

## Transactional outbox and change data capture {#d4-outbox-cdc}

The **transactional outbox** is a pattern for reliably publishing a message whenever a database change commits. Instead of writing to the database and then publishing to a broker as two separate steps, the service writes the message into an **outbox table in the same database, in the same local transaction** as the business change. A separate process, the **relay**, reads committed outbox rows and publishes them to the broker. Because the business row and the outbox row commit or roll back together, a committed change always has its message, and a rolled-back change never does. **Change data capture (CDC)** is a way to build that relay, or to skip the outbox table entirely, by reading the database's own replication log.

The outbox is the most widely useful idea in this lesson. Every saga, every event-driven service and every "update the search index when the product changes" pipeline needs it, because they all start with the dual-write problem.

### The dual-write problem, measured

The simulation saves 10,000 orders and must publish an `OrderPlaced` event for each. The process crashes on 1% of orders at a random step. It compares committing then publishing, publishing then committing, and the outbox, whose relay can also crash between publishing a row and marking it sent.

```js title="dual-write-vs-outbox.js"
// An order service saves 10,000 orders and must publish OrderPlaced for each.
// The process crashes on 1% of orders at a random step. Compare three designs.
function mulberry32(seed) {
  return () => {
    seed |= 0; seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const N = 10000;

function report(label, orders, published) {
  const counts = new Map();
  for (const id of published) counts.set(id, (counts.get(id) ?? 0) + 1);
  let lost = 0, ghost = 0, dup = 0;
  for (const id of orders) if (!counts.has(id)) lost++;
  for (const [id, c] of counts) { if (!orders.has(id)) ghost++; if (c > 1) dup++; }
  console.log(`${label.padEnd(20)} orders ${orders.size} | events lost ${String(lost).padStart(2)}` +
    ` | events for missing orders ${String(ghost).padStart(2)} | duplicates ${dup}`);
}

// Dual write A: commit to the database, then publish to the broker.
function commitThenPublish() {
  const rand = mulberry32(5), orders = new Set(), published = [];
  for (let id = 1; id <= N; id++) {
    const crash = rand() < 0.01;
    orders.add(id);                         // database COMMIT
    if (crash) continue;                    // dies before publishing
    published.push(id);
  }
  report('commit, then publish', orders, published);
}
// Dual write B: publish first, then commit.
function publishThenCommit() {
  const rand = mulberry32(5), orders = new Set(), published = [];
  for (let id = 1; id <= N; id++) {
    const crash = rand() < 0.01;
    published.push(id);                     // broker has it
    if (crash) continue;                    // dies before COMMIT: order rolled back
    orders.add(id);
  }
  report('publish, then commit', orders, published);
}
// Outbox: the order and its event row commit together; a relay publishes rows
// and marks them sent. The relay can crash between publishing and marking.
function outbox() {
  const rand = mulberry32(5), orders = new Set(), outboxRows = [], published = [];
  for (let id = 1; id <= N; id++) {
    const crash = rand() < 0.01;
    if (crash && rand() < 0.5) continue;    // dies before COMMIT: neither row exists
    orders.add(id); outboxRows.push({ id, sent: false });   // one transaction
  }
  for (const row of outboxRows) {           // relay loop, restarted after each crash
    while (!row.sent) {
      published.push(row.id);
      if (rand() < 0.01) continue;          // relay dies before marking: re-sends later
      row.sent = true;
    }
  }
  report('transactional outbox', orders, published);
}
commitThenPublish(); publishThenCommit(); outbox();
```

```output
commit, then publish orders 10000 | events lost 101 | events for missing orders  0 | duplicates 0
publish, then commit orders 9899 | events lost  0 | events for missing orders 101 | duplicates 0
transactional outbox orders 9950 | events lost  0 | events for missing orders  0 | duplicates 87
```

**Commit, then publish** lost 101 events: 101 orders exist that no downstream service will ever hear about, so they are never charged, packed or emailed. **Publish, then commit** produced 101 events for orders that do not exist, so downstream services charge and ship for phantom orders. Neither ordering is safe, and no amount of try/catch fixes it, because the crash can be a power cut.

The **outbox** row has neither problem: every order has its event and no event lacks its order. It trades both failures for **duplicates** (87 events were published twice, because the relay crashed after publishing and before marking the row sent). That is the right trade: duplicates are what idempotent consumers exist to absorb ([[d4-idempotency]]), while lost and phantom events are silent corruption. The outbox gives **at-least-once** publishing; pair it with an **inbox** on the consumer and the effect becomes once.

### Implementing the outbox

```sql title="Outbox table and the write path"
CREATE TABLE outbox (
  id           bigserial   PRIMARY KEY,         -- also gives a publish order
  aggregate_id text        NOT NULL,            -- e.g. the order id: the partition key
  event_type   text        NOT NULL,
  payload      jsonb       NOT NULL,
  created_at   timestamptz NOT NULL DEFAULT now(),
  published_at timestamptz                      -- null until the relay sends it
);
CREATE INDEX outbox_unpublished ON outbox (id) WHERE published_at IS NULL;

BEGIN;
INSERT INTO orders (id, customer_id, status, total) VALUES ($1, $2, 'pending', $3);
INSERT INTO outbox (aggregate_id, event_type, payload)
VALUES ($1, 'OrderPlaced', jsonb_build_object('orderId', $1, 'total', $3));
COMMIT;
```

The payload should carry a unique **event id** (the outbox row id works, or a UUID) so consumers can deduplicate, and the **aggregate id** so the relay can use it as the broker's partition key, keeping all of one order's events in order.

There are two ways to build the relay.

**Polling publisher.** A background worker repeatedly selects unpublished rows in id order, publishes them, and marks them published:

```sql title="Polling relay batch"
SELECT id, aggregate_id, event_type, payload
FROM outbox
WHERE published_at IS NULL
ORDER BY id
LIMIT 500
FOR UPDATE SKIP LOCKED;     -- several relay instances can share the work
-- publish each row to the broker and wait for its acks, then:
UPDATE outbox SET published_at = now() WHERE id = ANY($1);
```

It is simple, needs nothing but SQL, and works with any database. Its costs are polling load and latency (a 100 ms poll interval adds up to 100 ms of delay), and one subtle ordering trap: `bigserial` ids are assigned when rows are *inserted*, but transactions *commit* in a different order, so a poller can see id 101 committed before id 100 commits and publish them out of order or, with a naive "last id seen" cursor, skip id 100 forever. Selecting by `published_at IS NULL` rather than by a cursor avoids the skip; strict per-aggregate ordering additionally requires publishing one aggregate's events serially. `SKIP LOCKED` ([[c7-nowait-skip-locked]]) lets several relay instances run without fighting over rows, at the cost of any global order between them.

**Log-based CDC.** Every database already records every committed change in a log for replication: PostgreSQL's write-ahead log, read through **logical decoding**, and MySQL's row-based **binlog**. A CDC tool such as **Debezium** connects as a replication client, reads committed changes in commit order, and publishes them to Kafka. Pointed at the outbox table, it becomes a relay with no polling, low latency and commit-order delivery; Debezium even ships an "outbox event router" that turns outbox rows into properly keyed events. It can also capture changes from the business tables directly, with no outbox at all ([[d5-cdc-materialized-views]]).

```mermaid title="Two ways to relay outbox rows"
flowchart LR
    APP[Order service] -->|"one transaction"| DB[("orders + outbox")]
    DB -->|"SELECT ... SKIP LOCKED"| POLL[Polling relay]
    DB -->|"WAL / binlog stream"| CDC["CDC connector (e.g. Debezium)"]
    POLL --> K[(Broker)]
    CDC --> K
    K --> C1[Billing consumer with inbox]
    K --> C2[Search indexer]
```

Notice that both relays sit *after* the commit. Neither can publish anything that did not commit, which is the whole point.

| Relay | Latency | Ordering | Database load | Operational cost | Choose this when... |
|---|---|---|---|---|---|
| Polling publisher | Poll interval (tens to hundreds of ms) | Per aggregate with care; not global across instances | A query per poll, plus updates | Low: SQL and a worker | Moderate volume, simple stack, any database |
| CDC on the outbox table | Usually well under a second | Commit order | Reads the log; no extra queries | A CDC platform (Kafka Connect, replication slots) to run and monitor | High volume, strict ordering, Kafka already in use |
| CDC on business tables, no outbox | Same as above | Commit order | Same | Same, plus consumers coupled to your table schema | Feeding internal read models or search from your own tables |

CDC on business tables is convenient but leaks your schema: every column rename becomes a breaking change for consumers. The outbox lets you publish a deliberate, versioned event contract while keeping CDC's delivery mechanics.

### Cleaning up and sizing

Outbox rows are temporary. Assume 2,000 orders per second at peak, 600 per second on average, two events per order and 1 KB per row.

- Rows per day: 600 × 2 × 86,400 ≈ **104 million**; about **100 GB per day** if never deleted.
- Retention: keep published rows a few days for debugging and replay, then drop them. Deleting 100 million rows a day row by row would hurt; partition the outbox by day and drop whole partitions, or delete in small batches continuously.
- Polling relay at peak: 4,000 events per second in batches of 500 is 8 batches per second, each a `SELECT` and an `UPDATE`. Comfortable for PostgreSQL, but it means extra writes on the primary; CDC avoids the `UPDATE`s.

> [!WARNING] A stuck CDC slot can fill your disk
> PostgreSQL keeps write-ahead log segments until every replication slot has consumed them. If the CDC connector stops (a crashed connector, a misconfiguration), the primary keeps all WAL from that point, and the disk fills. Monitor slot lag and set `max_slot_wal_keep_size` (PostgreSQL 13 and later) so a dead consumer cannot take down the database. See [[c7-replication-slots]].

### The listen-to-yourself alternative

A variation publishes *first*, to a durable log, and has the service update its own database by consuming its own event, with the log as the single source of truth. It avoids dual writes by having only one write, at the cost of the service not seeing its own change until it consumes it. Event sourcing ([[d5-event-sourcing]]) takes this further by making the log of events the primary store.

```quiz
Q: A service uses a polling relay that remembers "the highest outbox id I have published" and each time selects rows with `id > last_id`. Under load, a few events are never published, even though their orders committed. Why?
- [ ] The broker drops messages when it is busy
- [ ] `FOR UPDATE SKIP LOCKED` hides rows permanently
- [x] Ids are assigned at insert time, but transactions commit out of id order, so the relay can move past an id whose transaction had not yet committed and never come back to it
- [ ] Outbox rows are deleted before they are read
> Two concurrent transactions may take ids 100 and 101, with 101 committing first. The poller sees 101, publishes it, and sets `last_id = 101`. When 100 commits a moment later, `id > 101` never selects it. Selecting rows by an explicit "not yet published" marker (or reading the database's commit-ordered change log with CDC) avoids the gap. This is a classic and hard-to-spot outbox bug.
```

## Saga: orchestration vs choreography {#d4-saga}

A **saga** is a long-running business transaction split into a sequence of **local transactions**, each committed independently in one service, where every step that can be undone has a matching **compensating transaction**. If all steps succeed, the saga is complete. If a step fails, the saga runs the compensations of the steps that already committed, in reverse order, bringing the system back to a consistent state. The idea comes from a 1987 paper by Hector Garcia-Molina and Kenneth Salem about long-lived transactions inside one database; microservices adopted it because it needs no cross-service locks and no participant that supports "prepare".

A saga deliberately gives up two of the four ACID properties across services. It keeps **atomicity in the business sense** (eventually all steps take effect or all are compensated) and each step keeps its local **durability and consistency**. It gives up **isolation**: between steps, other transactions can see the partial state, such as an order whose stock is reserved but whose payment has not been taken. Living with that missing isolation is most of the craft of saga design.

### A checkout saga, step by step

Consider checkout across three services. The order service creates the order as `PENDING`. Then:

| Step | Service | Forward action | Compensation |
|---|---|---|---|
| 1 | Order | Create order `PENDING` | Mark order `CANCELLED` |
| 2 | Inventory | Reserve stock for the order | Release the reservation |
| 3 | Payment | Authorise the card (place a hold) | Void the authorisation |
| 4 | Shipping | Book a courier slot | Cancel the booking |
| 5 | Order | Mark order `CONFIRMED`, capture payment | (none: the saga is complete) |

If the courier has no slots at step 4, the saga voids the authorisation (compensates 3), releases the stock (compensates 2) and cancels the order (compensates 1). No locks were held across services at any point; each step committed and released its own locks in milliseconds.

The order of steps is a design decision, not an accident. Steps that are **likely to fail** (stock checks) or **easy to compensate** (a card authorisation can be voided with no customer-visible charge) come early. Steps that are **hard to undo** (capturing the payment, sending the parcel) come late. That ordering idea is formalised below as the pivot transaction.

### Orchestration

In an **orchestrated** saga, one component, the **orchestrator**, tells each participant what to do and decides what happens next based on the replies. It is a state machine: it stores the saga's current state durably, sends a command (a request or a message) to the next participant, waits for the reply, records the result and moves on. On failure it walks backwards through the compensations.

```mermaid title="Orchestrated checkout saga (failure at shipping)"
sequenceDiagram
    participant O as Orchestrator
    participant I as Inventory
    participant P as Payment
    participant S as Shipping
    O->>I: ReserveStock(order 7)
    I-->>O: Reserved
    O->>P: Authorize(order 7)
    P-->>O: Authorized
    O->>S: BookCourier(order 7)
    S-->>O: NoSlots
    O->>P: VoidAuthorization(order 7)
    P-->>O: Voided
    O->>I: ReleaseStock(order 7)
    I-->>O: Released
    Note over O: order 7 CANCELLED
```

What to notice: the whole business process is visible in one place. To learn what checkout does, or why order 7 was cancelled, you read the orchestrator's definition and its log for order 7.

### Choreography

In a **choreographed** saga there is no central controller. Each service listens for events and reacts by doing its step and publishing an event of its own. The order service publishes `OrderCreated`; inventory hears it, reserves stock and publishes `StockReserved`; payment hears that, authorises and publishes `PaymentAuthorized`; and so on. Failure is also an event: shipping publishes `CourierUnavailable`, payment hears it and voids, publishing `PaymentVoided`, which inventory hears and releases.

```mermaid title="Choreographed checkout saga"
flowchart LR
    O[Order] -->|OrderCreated| I[Inventory]
    I -->|StockReserved| P[Payment]
    P -->|PaymentAuthorized| S[Shipping]
    S -->|CourierBooked| O
    S -.->|CourierUnavailable| P
    P -.->|PaymentVoided| I
    I -.->|StockReleased| O
```

Solid arrows are the forward path, dashed arrows the compensation path. Notice that the process exists only as the sum of every service's subscriptions; no single place shows it.

### Choosing between them

| Concern | Orchestration | Choreography |
|---|---|---|
| Where the process is defined | One orchestrator definition | Spread across every participant's event handlers |
| Coupling | Orchestrator knows every participant; participants know nothing of each other | Each service knows the events it reacts to; adding a step means changing who listens to what |
| Debugging "why did order 7 fail?" | Read one saga log | Correlate events across services by order id (needs tracing) |
| Single point of failure | The orchestrator (mitigated by durable state and several instances) | None central; but a missing subscriber silently stalls the saga |
| Risk of cycles and surprises | Low: the flow is explicit | Higher: events can trigger chains nobody designed |
| Latency | One extra hop per step through the orchestrator | Direct service-to-service via events |
| Choose this when... | More than three or four steps, branching, timeouts, or compensation logic that must be auditable | Two or three steps, simple linear flows, teams that already communicate through domain events |

Most teams that start with choreography for a growing process move to orchestration when they can no longer answer "what state is this order in, and why?" without reading five services' logs.

### Hands-on: 1,000 sagas with failures and retries

The simulation runs 1,000 checkout sagas through an orchestrator. Each step fails for business reasons at a small rate (5% out of stock, 3% card declined, 2% no courier) and also suffers transient timeouts, half of which happen *after* the step took effect (the reply was lost). Steps are retried on timeouts up to 5 times; business rejections are final. Each service stores its effect keyed by saga id, so a retry of a step that already happened is a no-op. Compensations retry until they succeed.

```js title="checkout-saga.js"
// An orchestrator runs 1,000 checkout sagas. Each step is a local transaction in
// another service; each has a compensation. Steps fail for business reasons
// (out of stock, card declined) or transiently (timeouts, retried with the same key).
function mulberry32(seed) {
  return () => {
    seed |= 0; seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const rand = mulberry32(2024);
// Each service keeps its state keyed by saga id, so a retried call is a no-op.
const stockHolds = new Map(), paymentAuths = new Map(), shipments = new Map();
let calls = 0;

function service(name, store, businessFailRate) {
  return {
    name,
    act(id) {
      calls++;
      if (rand() < 0.05) throw new Error('timeout');           // request lost
      if (store.has(id)) return;                               // duplicate: no-op
      if (rand() < businessFailRate) throw new Error('rejected');
      store.set(id, 'held');
      if (rand() < 0.05) throw new Error('timeout');           // done, but reply lost
    },
    compensate(id) {
      calls++;
      if (rand() < 0.10) throw new Error('timeout');
      store.delete(id);                                        // deleting twice is harmless
    },
  };
}
const steps = [
  service('reserve stock', stockHolds, 0.05),
  service('authorize payment', paymentAuths, 0.03),
  service('book shipping', shipments, 0.02),
];

function withRetry(fn, log) {
  for (let attempt = 1; ; attempt++) {
    try { return fn(); } catch (e) {
      if (e.message !== 'timeout' || attempt === 5) throw e;   // business errors are final
      log.push('retry');
    }
  }
}

const outcomes = {};
let sampleTrace = null;
for (let id = 1; id <= 1000; id++) {
  const log = [];
  let done = 0, outcome = 'confirmed';
  try {
    for (const s of steps) { withRetry(() => s.act(id), log); log.push(s.name); done++; }
  } catch (e) {
    outcome = `failed at ${steps[done].name} (${e.message})`;
    for (let i = done - 1; i >= 0; i--) {                    // undo in reverse order
      // a compensation must eventually succeed, so it retries without a limit
      for (;;) { try { steps[i].compensate(id); break; } catch { log.push('retry'); } }
      log.push('undo ' + steps[i].name);
    }
  }
  outcomes[outcome] = (outcomes[outcome] ?? 0) + 1;
  if (!sampleTrace && done === 2) sampleTrace = `saga ${id}: ${log.join(' -> ')}`;
}
for (const [k, v] of Object.entries(outcomes).sort((a, b) => b[1] - a[1]))
  console.log(String(v).padStart(4), k);
console.log(sampleTrace);
const confirmed = outcomes.confirmed;
console.log(`holds left: stock ${stockHolds.size}, payment ${paymentAuths.size}, ` +
  `shipping ${shipments.size} (should all equal ${confirmed}) | service calls ${calls}`);
```

```output
 893 confirmed
  61 failed at reserve stock (rejected)
  28 failed at authorize payment (rejected)
  18 failed at book shipping (rejected)
saga 89: reserve stock -> authorize payment -> retry -> undo authorize payment -> undo reserve stock
holds left: stock 893, payment 893, shipping 893 (should all equal 893) | service calls 3214
```

The last line is the invariant that matters: exactly 893 stock holds, 893 payment authorisations and 893 shipments remain, matching the 893 confirmed orders. Every failed saga cleaned up after itself, and no retry created a second hold, even though some timeouts hid a step that had succeeded. The sample trace shows saga 89 reserving stock and authorising payment, failing at shipping, then compensating payment and stock in reverse order, with one timeout retried along the way.

Three properties made that work, and each is a rule of saga design:

1. **Every step is idempotent**, keyed by the saga id, because the orchestrator retries steps whose outcome it does not know.
2. **Compensations are idempotent and retried until they succeed**, because a compensation that gives up leaves the system permanently inconsistent. Releasing a reservation twice must be harmless; releasing one that was never made must also be harmless (a compensation can arrive for a step whose forward action timed out and never happened).
3. **The orchestrator's progress is durable.** The simulation keeps it in memory; a real orchestrator writes each transition to its database (a **saga log**) before acting, so that after a crash it resumes from the last recorded step rather than starting again or forgetting the saga. That durability is exactly what [[d4-workflow-engines|workflow engines]] provide.

### Pivot, compensatable and retriable steps

A useful way to structure a saga classifies each step:

- **Compensatable** steps can be undone by a compensation: reserving stock, authorising a card, booking a slot.
- The **pivot** step is the point of no return: once it succeeds, the saga will run to completion. It is typically the step that cannot be compensated, or that you choose not to compensate, such as capturing the payment or handing the parcel to the courier.
- **Retriable** steps come after the pivot and are guaranteed to succeed eventually if retried: marking the order confirmed, sending the confirmation email, updating loyalty points.

A well-shaped saga is *compensatable steps, then one pivot, then retriable steps*. Before the pivot, any failure is undone; after it, failures are retried until they succeed, never compensated. If a step after the pivot can fail permanently, the saga is badly ordered.

### Living without isolation

Because each step commits immediately, other transactions see the saga's intermediate states, which can cause anomalies familiar from weak isolation levels ([[c7-isolation-anomalies]]):

- **Dirty reads**: a reporting job counts order 7 as a sale while its saga is about to be compensated.
- **Lost updates**: two sagas read the same reservation count and both write.
- **Fuzzy reads**: a saga reads a customer's credit limit in step 1 and again in step 4 and gets different answers.

Saga literature lists **countermeasures**, and they are worth knowing by name:

- **Semantic lock**: mark records the saga is working on with a status (`PENDING`, `RESERVED`), and make other operations respect it, for example refusing to cancel an order while its payment step is in flight, or excluding `PENDING` orders from sales reports.
- **Commutative updates**: design changes so their order does not matter (increment and decrement rather than read-then-write).
- **Pessimistic view**: reorder steps so that the riskiest updates happen in retriable steps, reducing the window in which dirty data is visible.
- **Reread value**: before overwriting, check that the record has not changed since the saga read it (optimistic locking), and fail or restart if it has.
- **By value**: choose the mechanism per request by risk, for example a 2PC-style hold for high-value transfers and a saga for everything else.

The semantic lock is the one almost every real saga uses; the `PENDING` order status in the checkout example *is* a semantic lock.

```quiz
Q: A checkout saga runs: reserve stock, capture payment, book courier, send confirmation email. Courier booking fails permanently for about 1% of orders, after the customer's card has been charged. What is the design problem, and the fix?
- [ ] There is no problem; the saga can refund the payment as a compensation
- [ ] The saga should use 2PC instead so the capture can be rolled back
- [x] The pivot (capturing payment) comes before a step that can fail permanently; authorise the card early (compensatable), book the courier, and capture payment as the pivot after the risky steps
- [ ] Courier booking should be retried forever until it succeeds
> A refund works but is a poor compensation: the customer sees a charge and a refund, refunds take days and may cost fees. The real issue is ordering. Steps that can fail permanently belong before the pivot, and the pivot should be the step you least want to undo. Authorising (a hold) is cheap to void, so it can come early, and capture becomes the pivot once stock and courier are secured. Retrying a permanent failure forever leaves the saga stuck; 2PC is not available with a card network.
```

## Compensation and semantic rollback {#d4-compensation}

A **compensating transaction** is a new action that semantically undoes the business effect of an earlier, already-committed action. It is not a database rollback: the original change committed, other systems may have seen it, and it stays in the history. The compensation is a second change, appended after it, that brings the business back to an acceptable state. That is why it is called **semantic rollback**: it reverses the *meaning*, not the bytes.

### Why compensation is not undo

Rolling back a database transaction makes it as if the change never happened. Compensation cannot do that, for three reasons.

**Others may have seen or acted on the change.** Once stock was reserved, another customer may have been told "out of stock". Once a confirmation email was sent, the customer has read it. A compensation cannot unsend an email; it can only send another ("sorry, your order was cancelled").

**The world may have moved on.** By the time a booking is cancelled, the price may have changed, a fee may apply, or the original item may be gone. A compensation must work against the *current* state, not restore a snapshot.

**Some actions have no inverse at all.** A shipped parcel cannot be unshipped; it can only be returned through a new process. A payout to a bank account cannot be recalled reliably. Such steps belong at or after the pivot.

So designing compensations is a product question as much as an engineering one. The table shows typical forward actions and their real-world compensations:

| Forward action | Compensation | What remains visible |
|---|---|---|
| Reserve stock | Release the reservation | Briefly reduced availability for other shoppers |
| Authorise a card (hold) | Void the authorisation | A pending hold on the statement for a short time, depending on the bank |
| Capture a payment | Refund | A charge and a refund; fees may not be returned |
| Send confirmation email | Send cancellation email | Both emails |
| Allocate loyalty points | Deduct the same points, possibly below zero | A ledger entry and its reversal |
| Book a flight | Cancel, possibly with a fee or for a voucher | Cancellation fee or partial value |

### Rules for writing compensations

**Compensate by recording, not deleting.** Model state changes as entries that can be reversed by new entries: a ledger records `-50` to reverse `+50`; a reservation table marks a row `released` rather than deleting it. This keeps an audit trail of what happened, which support teams and regulators need, and makes compensations naturally idempotent ("mark released if not already released").

**Make compensations idempotent and commutative with their forward step.** Messages can arrive twice and out of order, so a compensation can arrive before the forward action it cancels (the forward request timed out in transit and arrives later). Handle it by recording the cancellation: if `ReleaseStock(order 7)` arrives when no reservation for order 7 exists, record "order 7 cancelled", so that a late `ReserveStock(order 7)` is refused instead of creating an orphaned hold.

**Compensations must eventually succeed.** A forward step may fail for a business reason; a compensation may not, because there is nothing further back to fall to. Design them so that the only possible failures are transient (retry with backoff) and, for the rare compensation that still cannot complete (the refund API rejects a closed card), route the saga to a **manual intervention queue** with an alert, rather than dropping it.

**Compensate in reverse order.** Undoing step 3 before step 2 mirrors the dependency order of the forward path: a payment authorisation referred to a stock reservation, so void it before releasing the stock.

### Try-Confirm-Cancel: designing for compensation up front

**Try-Confirm-Cancel (TCC)** is a pattern that makes every step compensatable by splitting it into a reservation and a confirmation. In the **Try** phase each participant *reserves* resources without making them final: a seat is held, funds are frozen, stock is set aside, typically with an expiry. In the **Confirm** phase each reservation is made permanent. In the **Cancel** phase each reservation is released. It looks like 2PC at the business level, with two crucial differences: reservations are ordinary committed rows (no database locks held), and they **expire on their own** if the coordinator disappears, so participants never block indefinitely.

Card payments work this way already: an authorisation is a Try (funds are held, and the hold lapses on its own after some days, depending on the card network and issuer), capture is Confirm and void is Cancel. Hotel and ticketing systems hold seats with a countdown timer for the same reason ([[d10-ticket-holds-locks]]). When you design a new service that will take part in sagas, offering reserve/confirm/cancel operations with an expiry makes every saga that uses it simpler.

```mermaid title="Try-Confirm-Cancel with an expiring reservation"
stateDiagram-v2
    [*] --> Reserved: Try
    Reserved --> Confirmed: Confirm
    Reserved --> Released: Cancel
    Reserved --> Released: expiry timer
    Confirmed --> [*]
    Released --> [*]
```

The edge to notice is the expiry: a reservation that nobody confirms releases itself, so a crashed orchestrator costs only some temporarily held inventory, never a permanent leak.

```quiz
Q: A saga's compensation `ReleaseStock(order 9)` arrives at the inventory service, but there is no reservation for order 9. A few seconds later the original `ReserveStock(order 9)` arrives (it had been delayed in a retry queue). What should the inventory service do?
- [ ] Ignore the release (nothing to release) and then process the reservation normally
- [ ] Reject the release with an error so the orchestrator retries it later
- [x] Record that order 9 was cancelled when the release arrives, and refuse the late reservation
- [ ] Process both in arrival order and let a nightly job fix the result
> Compensations can overtake the actions they cancel. If the service ignores the early release and then reserves, it leaves an orphaned hold that no saga will ever release. Recording the cancellation (a tombstone keyed by order id) makes the forward action check it and refuse. Returning an error would make the orchestrator retry a compensation that has nothing to do, possibly forever, and a nightly repair leaves stock wrongly held for hours.
```

## Durable workflow engines {#d4-workflow-engines}

A **durable workflow engine** is a platform that runs multi-step processes reliably: it records every step's progress in durable storage, retries failed steps, keeps timers that can wait for days, and resumes a process exactly where it left off after any crash. Instead of hand-building a saga orchestrator with a state table, a retry scheduler and a recovery job, you write the process as ordinary-looking code or a state-machine definition, and the engine makes it survive failures. Temporal (and its predecessor, Uber's Cadence), AWS Step Functions, Azure Durable Functions, Camunda and Netflix's Conductor are well-known examples.

### What problem they solve

Look at what the hand-built orchestrator in the saga section needs to be correct in production: a durable record of each saga's state, written before every action; a scheduler that retries timed-out steps with backoff; recovery logic that finds sagas stuck mid-flight after a crash and resumes them; timers ("cancel the order if not paid within 30 minutes", "send a reminder in 3 days") that survive restarts; a way to see every saga's state and history; and versioning, because sagas started under last week's code are still running when this week's code deploys. Every team that builds this by hand builds a partial, buggy workflow engine. A workflow engine is that infrastructure, done once.

### How durable execution works

Engines use one of two models.

**State-machine definitions** (AWS Step Functions, BPMN engines like Camunda) describe the process as data: states, transitions, retry policies, error handlers, parallel branches and waits, typically in JSON, YAML or a diagram. The engine persists the current state after each transition. It is easy to visualise and audit, and harder to express complex logic in.

**Durable execution of code** (Temporal, Cadence, Azure Durable Functions) lets you write the workflow as a normal function in a general-purpose language. The engine records an **event history**: every activity scheduled, every result returned, every timer fired. If the worker running the function crashes, another worker re-runs the function *from the beginning*, and the engine **replays** the history: each time the code calls an activity that already completed, the engine returns the recorded result instead of running the activity again. The code fast-forwards to the point where history ends and then continues live.

That replay model imposes two rules that every engineer using these tools must understand:

- **Workflow code must be deterministic.** Replay works only if the code makes the same calls in the same order every time. Reading the system clock, generating random numbers, calling APIs directly or iterating over an unordered map inside workflow code breaks replay. Engines provide deterministic replacements (a workflow-time clock, side-effect recording) and push all real I/O into **activities**.
- **Activities run at least once.** An activity that completes but whose result is not yet recorded when the worker crashes will run again. Activities must therefore be idempotent, which brings everything in [[d4-idempotency]] back.

### Hands-on: replay after crashes

The simulation is a tiny durable-execution engine. The workflow is a generator function that yields activity calls; the engine records results in a history array (standing in for the engine's database). Workers crash 30% of the time, either before or after running an activity, and each new attempt re-runs the workflow from the top.

```js title="durable-execution.js"
// A tiny durable-execution engine. Workflow code is a generator that yields
// activity calls. The engine records each result in a history (durable storage);
// after a crash it re-runs the code from the top and feeds recorded results back
// instead of calling the activities again.
function mulberry32(seed) {
  return () => {
    seed |= 0; seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const rand = mulberry32(99);
const executions = {};                       // how often each activity really ran

const activities = {
  reserveStock: (o) => `hold-${o}`,
  chargeCard: (o) => `charge-${o}`,
  waitDays: (d) => `timer fired after ${d} days`,   // a durable timer
  shipOrder: (o) => `parcel-${o}`,
};

function* checkout(orderId) {                 // must be deterministic: no clocks, no random
  const hold = yield ['reserveStock', orderId];
  const charge = yield ['chargeCard', orderId];
  yield ['waitDays', 3];                       // e.g. cooling-off period
  const parcel = yield ['shipOrder', orderId];
  return `${hold}, ${charge}, ${parcel}`;
}

function runOnce(history, crashP) {
  const gen = checkout(42);
  let step = gen.next(), i = 0;
  while (!step.done) {
    const [name, arg] = step.value;
    let result;
    if (i < history.length) {
      result = history[i];                     // replay: no side effect
    } else {
      if (rand() < crashP) throw new Error('worker crashed before ' + name);
      executions[name] = (executions[name] ?? 0) + 1;
      result = activities[name](arg);          // the real side effect
      if (rand() < crashP) throw new Error('worker crashed after ' + name);
      history.push(result);                    // durably recorded
    }
    i++;
    step = gen.next(result);
  }
  return step.value;
}

const history = [];
for (let attempt = 1; ; attempt++) {
  try {
    const out = runOnce(history, 0.3);
    console.log(`attempt ${attempt}: completed -> ${out}`);
    break;
  } catch (e) {
    console.log(`attempt ${attempt}: ${e.message}; history has ${history.length} result(s)`);
  }
}
console.log('real executions:', JSON.stringify(executions));
```

```output
attempt 1: worker crashed before reserveStock; history has 0 result(s)
attempt 2: worker crashed after chargeCard; history has 1 result(s)
attempt 3: worker crashed after chargeCard; history has 1 result(s)
attempt 4: worker crashed before chargeCard; history has 1 result(s)
attempt 5: worker crashed after waitDays; history has 2 result(s)
attempt 6: worker crashed before shipOrder; history has 3 result(s)
attempt 7: worker crashed before shipOrder; history has 3 result(s)
attempt 8: completed -> hold-42, charge-42, parcel-42
real executions: {"reserveStock":1,"chargeCard":3,"waitDays":2,"shipOrder":1}
```

Follow the history count. After attempt 2, `reserveStock`'s result is recorded, so every later attempt replays it without calling the stock service again: it ran exactly once. The workflow's *logic* survived seven crashes and finished with the right answer, and the code never had to say "if we already reserved, skip".

Now look at `chargeCard`: it really ran **three times**, because attempts 2 and 3 crashed after charging but before the result was recorded. This is the at-least-once nature of activities, shown directly. In a real system the charge activity must pass an idempotency key derived from the workflow (for example `charge:order-42`) to the payment provider, so the three calls produce one charge. Similarly `waitDays` "fired" twice; real engines store timers durably on the server side, so a timer survives worker crashes without being restarted, but the activities around them still need idempotency.

### What the engines provide

| Capability | Why it matters for sagas |
|---|---|
| Durable state and event history | The process resumes after any crash; you can inspect exactly what happened |
| Retry policies per step (backoff, maximum attempts, non-retryable errors) | Transient failures handled without custom code |
| Durable timers and timeouts | "Cancel if unpaid in 30 minutes" or "remind in 7 days" survive restarts and deploys |
| Signals and queries | External events (a webhook, a human approval) can be delivered into a running workflow |
| Child workflows, parallel branches | Fan-out steps and sub-processes with their own histories |
| Visibility | Search running and finished workflows by id, type or status |
| Versioning | Running workflows keep replaying with the logic they started with while new ones use new logic |

Some concrete facts, correct at the time of writing (check the current documentation, as limits change): AWS Step Functions offers **Standard** workflows, which run for up to a year with exactly-once execution of each workflow step and a full execution history, and **Express** workflows, which run for up to five minutes at much higher throughput with at-least-once (asynchronous) or at-most-once (synchronous) execution. Temporal limits the size of one workflow's event history, so very long-running workflows periodically restart themselves with fresh history ("continue-as-new").

### Versioning: the hard part

A workflow started on Monday may still be waiting for a payment on Friday, after three deploys. When it resumes, it replays Monday's history through Friday's code. If Friday's code calls activities in a different order, replay fails, because history and code disagree. Engines that replay code therefore provide explicit versioning: the code branches on a version marker recorded in the history ("if this workflow started before change X, do the old thing"). Old branches can be deleted only after every workflow that started before the change has finished. Treat workflow code like a database schema: every change is a migration.

### When to use a workflow engine

| Situation | Better fit |
|---|---|
| Two services, one event, no undo needed | Outbox + idempotent consumer |
| Three or four steps, short-lived, simple compensation | A hand-written orchestrator with a saga state table, or choreography |
| Many steps, branching, waits measured in hours or days, human approvals | Workflow engine |
| Processes that must be auditable step by step (loans, onboarding, refunds) | Workflow engine, often a BPMN one for business visibility |
| Very high throughput, short, stateless transformations | Stream processing, not a workflow engine |

The costs are real: another critical system to run (or a managed service to pay for), a programming model with determinism rules that surprise newcomers, versioning discipline, and per-step overhead (each activity is a round trip through the engine's persistence). For a checkout saga at a few thousand orders per second it is usually worth it; for a single "publish an event after commit" it is overkill.

```quiz
Q: In a Temporal-style workflow, a developer writes `if (Date.now() > deadline) cancelOrder()` directly in the workflow function. Why is this a bug?
- [ ] `Date.now()` is not available in workflow code
- [x] On replay after a crash, the code reads a different time and may take a different branch than the original run did, so the replayed code no longer matches the recorded history
- [ ] The engine retries the call to `Date.now()` too many times
- [ ] Timers are only allowed in activities, not in workflows
> Durable execution rebuilds the workflow's state by re-running its code against the recorded history. Anything non-deterministic, such as the wall clock, random numbers or direct I/O, can change between the original run and a replay hours later, sending the code down a different path that the history does not contain. Engines provide a deterministic workflow clock and durable timers for exactly this purpose; real I/O belongs in activities.
```

## Failure walkthroughs

The walkthroughs use the checkout saga: an orchestrator (or workflow engine) with a durable saga log, services that each use a local transaction plus an outbox, and consumers with inbox tables.

### The orchestrator crashes in the middle of a saga

1. The orchestrator has recorded "stock reserved" for order 7 and sent `Authorize(order 7)` to payment, then crashes.
2. Payment authorises the card and publishes `Authorized(order 7)` through its outbox. Nobody is listening for that saga right now, so the reply waits in the broker (or the HTTP response is lost).
3. A new orchestrator instance starts, scans the saga log for sagas not in a final state, and finds order 7 at "authorisation requested".
4. It re-sends `Authorize(order 7)`. Payment's inbox (or its natural key on the saga id) recognises the duplicate and replies with the existing authorisation.
5. The orchestrator records "authorised" and continues to shipping.

No step ran twice, and the saga finished. The requirements that made it work: progress written before each action, a recovery scan, and idempotent participants.

### A participant is down for an hour

Shipping is unavailable. The orchestrator's calls to `BookCourier` time out and are retried with backoff. Two designs are possible, and the choice is a product decision. **Keep retrying** (the order stays `PENDING` with "awaiting courier" shown to the customer) if the step is expected to succeed eventually. **Give up after a deadline** and compensate (void and release) if holding stock and an authorisation for longer is worse than losing the sale. A workflow engine expresses this as a retry policy with a maximum duration followed by the compensation branch. What must never happen is an unbounded retry with no visibility: build an alert on sagas older than their expected duration.

### A compensation keeps failing

Shipping failed, so the saga must void the card authorisation, but the payment provider rejects the void because the authorisation already expired. That is actually fine (the hold is gone), and the compensation should treat "already expired" as success. Compensations must distinguish "the effect is already undone" (success) from "cannot undo" (escalate). If the provider rejects for another reason, the saga moves to a `COMPENSATION_FAILED` state, an alert fires, and a person resolves it from a manual-intervention queue that shows the saga's full history.

### The 2PC coordinator's disk is lost

With XA across two databases, the coordinator's transaction log is the only record of commit decisions. Lose it while transactions are in doubt and the participants cannot be told the outcome. An operator must inspect each in-doubt transaction (`pg_prepared_xacts` in PostgreSQL, `XA RECOVER` in MySQL) and make heuristic decisions, accepting the risk of a mixed outcome. This is why coordinator logs live on replicated storage and why distributed SQL databases replicate the coordinator with consensus.

### The outbox relay falls behind

A deploy breaks the relay; outbox rows accumulate for 20 minutes. Orders are still accepted and committed. Downstream services see events late: payment is taken 20 minutes after ordering, emails arrive late. When the relay recovers it publishes the backlog in order. Nothing is lost, which is the outbox's whole value, but the user-visible delay is real, so alert on the age of the oldest unpublished row.

## Worked design: checkout across services

**Problem.** An online shop splits checkout across an order service, an inventory service, a payment service (wrapping an external provider) and a shipping service. Requirements: no double charge, no overselling, no lost orders; a customer sees a final answer within a few seconds in the normal case; stock is not held for more than 15 minutes for an abandoned or failing checkout. Load: 500 orders per second at peak, 150 on average.

**Approach.** An orchestrated saga run on a workflow engine (or a saga orchestrator with a durable log), because the process has four participants, compensations, a timeout and a need for per-order visibility.

**Steps and classification.**

1. Create order `PENDING` (compensatable: cancel).
2. Reserve stock with a 15-minute expiry (compensatable: release; TCC Try).
3. Authorise the card, idempotency key `auth:{orderId}` (compensatable: void).
4. Book a courier slot (compensatable: cancel booking).
5. **Pivot**: capture the payment, key `capture:{orderId}`.
6. Retriable: confirm the stock reservation, mark the order `CONFIRMED`, emit `OrderConfirmed` via outbox, send the email.

**Estimates.**

- Activity calls: 6 steps × 500 orders per second ≈ **3,000 step executions per second** at peak, plus about 5% retries.
- Engine persistence: each step writes a few history events (scheduled, started, completed); at roughly 3 writes per step, ≈ **9,000 small writes per second** at peak. That is a sizeable database or a managed service tier; it is the main cost of the approach and should be load-tested.
- Saga history storage: around 20 events × 1 KB ≈ 20 KB per order; 150 × 86,400 ≈ 13 million orders per day ≈ **260 GB of history per day**, retained for perhaps 30 days for support and audit, then archived.
- Latency: each step is an intra-region call of perhaps 20–100 ms (the payment provider dominates), so the happy path takes about 0.5–1 second end to end; the client gets `202 Accepted` with the order id at once and polls or receives a push for the result.

**Why not 2PC?** The payment provider and courier API cannot prepare; the four services are owned by different teams; and holding locks for the duration of a call to a card network would serialise sales of popular products.

**Failure behaviour.** Any failure before the pivot compensates in reverse order and the customer sees "order could not be completed" with no charge (an authorisation hold may appear briefly). Failures after the pivot are retried until they succeed. Abandoned checkouts free stock through the reservation expiry even if every component crashes.

## In real systems

- **Distributed SQL databases** (Spanner, CockroachDB, YugabyteDB, TiDB) run 2PC internally on consensus-replicated groups, letting applications use ordinary multi-row transactions across shards ([[d4-cross-shard-queries]]).
- **XA** still appears in enterprise Java stacks that update two databases or a database and a JMS broker inside one data centre.
- **Outbox with Debezium and Kafka** is the standard way event-driven services publish reliably; many teams start with a polling relay and move to CDC at higher volume.
- **Uber** built Cadence to run long-lived business workflows, and its creators later founded Temporal; Netflix built Conductor; AWS Step Functions orchestrates serverless workflows. Payment, onboarding, refund and fulfilment flows are typical users.
- **Card payments** are TCC in practice: authorise, capture, void, refund.
- **Airline and hotel booking** hold inventory with expiring reservations and run sagas across suppliers that accept cancellation with fees.

## Trade-offs and alternatives

| Approach | Latency | Consistency | Cost and complexity | Failure behaviour | Choose this when... |
|---|---|---|---|---|---|
| One local transaction (redesign so data lives together) | Lowest | Full ACID | Lowest, if the domain allows it | One database's availability | The data that must change together can share a database |
| 2PC / XA across independent databases | 2+ round trips; locks held throughout | Atomic, isolated | Coordinator, XA-capable participants, recovery procedures | Blocks with locks held if the coordinator fails | Few participants, one data centre, one team, strict atomicity needed |
| Distributed SQL (2PC over consensus) | Consensus plus 2PC round trips | Atomic, serializable | A managed or self-run distributed database | Survives node failures; slows under partitions | You want ACID across shards without building sagas |
| Outbox + idempotent consumers | Local commit; downstream later | Eventual; at-least-once events | Outbox table and relay; inbox on consumers | Downstream delayed, never lost | One service changes state and others must react |
| Choreographed saga | Low per step | Eventual; no isolation | Spread logic; needs tracing | A missing handler stalls silently | Short, linear flows between a few services |
| Orchestrated saga | One extra hop per step | Eventual; no isolation, countermeasures needed | Orchestrator state, recovery, compensations | Resumes after crashes; compensates on failure | Multi-step processes with undo, owned by one team |
| Workflow engine | Per-step persistence overhead | Same as orchestrated saga | A platform to run, determinism and versioning rules | Durable timers, retries, full history | Long-running, branching or human-in-the-loop processes |

The first row is the most underused. Before reaching for any distributed transaction, ask whether the boundary is in the wrong place: if orders and order lines are in different services, merging them removes a saga entirely.

## Common mistakes

**Dual writes.** Committing to the database and then publishing (or calling another service) in sequence. Fix: an outbox, or CDC.

**Assuming compensation equals rollback.** A refund is not an un-charge; an email cannot be unsent. Fix: design compensations with product owners and order steps so the hard-to-undo ones come last.

**Non-idempotent steps and compensations.** Orchestrators retry; brokers redeliver. Fix: key every step by the saga id and make compensations safe to repeat and safe to arrive first.

**Forgetting the missing isolation.** Reports count pending orders as sales; a second saga reads a reservation the first will release. Fix: semantic locks (status fields) and queries that respect them.

**In-memory orchestration.** An orchestrator that keeps saga state in memory loses every in-flight saga on a restart. Fix: persist each transition before acting, or use a workflow engine.

**2PC across services owned by different teams.** It couples availability and deploys and holds locks across network calls. Fix: a saga with an outbox, or move the data together.

**Unbounded retries with no alert.** A saga stuck on a dead participant looks like a slow saga forever. Fix: deadlines, a compensation path on timeout and an alert on saga age.

**Non-deterministic workflow code.** Clocks, random numbers and direct I/O inside replayed workflows. Fix: engine-provided time and timers; I/O in activities.

## Interview perspective

Distributed transactions appear in almost every e-commerce, payments, booking or wallet design, usually as "the order service and the payment service have separate databases; how do you keep them consistent?"

**Questions to expect, and what a strong answer covers:**

- *"Explain two-phase commit. What are its problems?"* Prepare and commit phases; the coordinator's durable decision as the commit point; prepared participants holding locks; blocking when the coordinator fails after votes; latency of two round trips; availability multiplying across participants; heuristic decisions; where it is still used (XA in one data centre, inside distributed databases with replicated coordinators).
- *"How would you implement checkout across inventory and payment without 2PC?"* An orchestrated saga; steps, compensations, pivot; authorise-then-capture; idempotency keys per step; outbox for events; a `PENDING` status as a semantic lock; timeouts with expiring reservations.
- *"How do you make sure an event is published when the database commits?"* The dual-write problem and both of its failure directions; the outbox; polling relay versus CDC; at-least-once and consumer idempotency.
- *"Orchestration or choreography?"* The comparison table, with a recommendation tied to the number of steps and the need for visibility.
- *"What if the compensation fails?"* Retries with backoff, idempotent compensations, "already undone" as success, a manual intervention queue with alerts.

**Follow-ups interviewers push on:** what the customer sees during the saga (pending states, notifications); what happens when the orchestrator crashes mid-saga (durable log and recovery); how two concurrent sagas on the same stock interact (reservations, semantic locks, conditional decrements); how to version a long-running process; whether "exactly once" is achievable across services (only effects, through idempotency).

**Signals of a strong answer:** starting by asking whether the data can live together; ordering steps deliberately around a pivot; naming the outbox before being asked; giving the failure behaviour of each component.

**Mistakes that cost candidates:** proposing 2PC across microservices and a third-party API; describing compensation as "rollback"; leaving out idempotency; drawing a choreography with no way to answer "what state is order 7 in?".

## Practice

### Easy: classify the saga steps

A hotel booking saga has these steps: (a) check the guest's loyalty status; (b) hold a room for 10 minutes; (c) authorise the guest's card; (d) charge a non-refundable deposit; (e) send the confirmation email; (f) add the booking to the guest's account page. Classify each as compensatable, pivot or retriable, give each compensatable step a compensation, and say whether the order is right.

> [!HINT] Hint
> Find the step that is hardest to undo. Everything that can fail and can be undone should come before it; everything after it must be able to succeed by retrying.

**Solution.** (a) Read-only: it changes nothing, so it needs no compensation; put it first. (b) Compensatable: release the hold (and it expires by itself). (c) Compensatable: void the authorisation. (d) **Pivot**: a non-refundable deposit cannot be cleanly undone. (e) Retriable: retry until sent. (f) Retriable: an idempotent write keyed by booking id. The order is right: reads first, compensatable steps next, the pivot, then retriable steps. If the deposit step can fail after the card is authorised (for example a fraud check rejects it), the saga voids the authorisation and releases the room.

### Medium: estimate 2PC's cost on a hot row

A team proposes XA across an orders database and a stock database in two different regions with a 60 ms round trip. Each 2PC transaction holds a lock on the product's stock row from its update until phase 2 completes. Ignoring disk time, how long is the lock held, and what is the maximum number of orders per second for a single best-selling product? What would you propose instead?

> [!HINT] Hint
> Count the round trips between the update of the stock row and the release of its lock. A row lock serialises transactions on that row.

**Solution.** Follow the lock from the moment the remote stock database applies the update: the update's reply travels back to the coordinator (half a round trip), `PREPARE` travels out (half), the vote travels back (half), and `COMMIT` travels out (half), at which point the participant releases the lock. That is about 2 round trips ≈ **120 ms** of lock time, more with disk flushes and any other work in the transaction. Transactions on the same row are serialised, so the product can sell at most about 1,000 ÷ 120 ≈ **8 orders per second**, regardless of how many servers there are. Instead: keep stock in one region with a conditional decrement (`UPDATE stock SET qty = qty - 1 WHERE sku = $1 AND qty > 0`) as a local transaction, reserve via a saga step, and publish the order through an outbox. For very hot items, split the stock into several counter rows (each holding part of the quantity) to spread the lock contention.

### Hard: design a money transfer between two wallet services

Wallets are sharded: Alice's wallet is on shard 1 (its own database), Bob's on shard 2. Design `transfer(from, to, amount)` so that money is never created or destroyed, the sender cannot overspend, a retried request never transfers twice, and the transfer survives any single process crash. Compare a 2PC design with a saga design, then choose.

> [!HINT] Hint
> In the saga, the debit and the credit are separate local transactions. What state is the money in between them, and what happens if the credit can never complete? Model each wallet's changes as ledger entries.

**Solution.**

*2PC design.* A coordinator with a durable log prepares a debit on shard 1 (`balance >= amount` checked, row locked) and a credit on shard 2, then commits both. Atomic and isolated, but both wallets are locked across two round trips, a coordinator failure blocks both rows, and a hot wallet (a merchant) serialises all its transfers on that lock. It is reasonable only if both shards are in one data centre, under one team, with a replicated coordinator, which is effectively what a distributed SQL database provides.

*Saga design.*

1. The API takes an idempotency key K and creates a transfer record T = `PENDING` (in a transfers database, or on shard 1) in one transaction with an outbox event.
2. **Debit step** on shard 1, keyed by T: one local transaction inserts a ledger entry `-amount` for Alice and a row "T debited", conditional on her balance covering it. If funds are short, the step fails and T becomes `FAILED` (no compensation needed). The money is now "in flight": it has left Alice and is held against T, which accounting can see.
3. **Credit step** on shard 2, keyed by T: insert `+amount` for Bob and "T credited". This step is the pivot and also retriable: crediting a valid account cannot fail permanently except if the account was closed.
4. If the credit fails permanently, **compensate** the debit: insert `+amount` for Alice with reference T, mark T `REVERSED`.
5. Mark T `COMPLETED`.

Invariants: every step is an idempotent insert keyed by T, so retries cannot double anything; money is never created, because the credit happens only after a recorded debit, and a reconciliation job checks that for every T the sum of its ledger entries across shards is zero once T is final; Alice cannot overspend, because the conditional debit is a local serialisable check. Between steps 2 and 3 Bob does not yet see the money, which is acceptable for most products if the UI shows the transfer as pending.

*Choice.* The saga, run on a durable orchestrator or workflow engine: it never holds locks across shards, survives crashes by resuming from its log, and gives an audit trail. 2PC is the right answer only when the platform already provides replicated-coordinator transactions across shards.

## Quick revision {#quick-revision}

- A local transaction ends at one database's commit; services with separate databases, brokers and external APIs need another mechanism.
- **Dual write** (commit then publish, or publish then commit) loses events or creates phantom ones on a crash. Never do it.
- **2PC**: prepare (participants make changes durable, keep locks, vote) → coordinator logs decision (commit point) → commit/abort. Atomic, but **blocks** with locks held if the coordinator fails after votes; heuristic decisions risk mixed outcomes; latency ≥ 2 round trips; availability multiplies across participants.
- 2PC works well **inside distributed databases** whose coordinator is replicated by consensus (Spanner, CockroachDB). 3PC is unsafe under partitions and rarely used.
- **Transactional outbox**: business row + outbox row in one local transaction; a relay publishes at-least-once; consumers dedupe with an inbox. Relay by polling (`SKIP LOCKED`, watch commit-order gaps) or **CDC** (WAL/binlog, e.g. Debezium; watch replication-slot lag).
- **Saga**: local transactions + compensations, run forward and compensated in reverse. Gives up isolation: use **semantic locks**, commutative updates, reread checks.
- **Orchestration** (central state machine, visible, auditable) vs **choreography** (events, decoupled, harder to trace). Orchestrate for more than a few steps.
- Steps: **compensatable** → one **pivot** → **retriable**. Put risky and hard-to-undo steps in the right place.
- **Compensation** is semantic rollback: a new action that reverses business meaning; must be idempotent, retried until success, tolerant of arriving first; escalate failures to people.
- **TCC**: Try (reserve with expiry), Confirm, Cancel. Card authorise/capture/void is TCC.
- **Workflow engines** (Temporal, Step Functions, Camunda): durable history, retries, timers, signals, versioning. Code-replay engines need **deterministic workflow code**; **activities run at least once** and must be idempotent.

## Key takeaways {#key-takeaways}

- The best distributed transaction is one you avoid by keeping data that must change together in one database.
- Two-phase commit gives real atomicity but blocks when its coordinator fails; use it inside one data centre or inside databases that replicate the coordinator, not across independently owned services.
- The transactional outbox is the foundation for everything else: it turns a local commit into a reliable, at-least-once event, and idempotent consumers turn that into a single effect.
- A saga trades isolation for availability: it commits step by step and repairs failures with compensations, which are new business actions, not rollbacks.
- Order saga steps around a pivot, make every step and compensation idempotent, and persist progress before acting.
- Workflow engines package durable state, retries and timers so you do not build them by hand, at the cost of determinism and versioning discipline.
