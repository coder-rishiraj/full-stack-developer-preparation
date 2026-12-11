---
summary: In a backend made of caches, replicas, message consumers and separate services, a write does not appear everywhere at once. You will learn what eventual consistency guarantees and what it does not, how to give users read-your-writes behaviour, how to undo multi-step work with compensations, how reconciliation catches drift, and how inbox and outbox tables make side effects reliable.
difficulty: intermediate
minutes: 60
objectives:
  - Explain what eventual consistency guarantees, where it appears in a typical backend, and which data must not rely on it
  - Implement read-your-writes using primary reads, version tokens or session routing, and choose between them
  - Design compensating actions for a multi-step workflow, including what to do when a compensation fails
  - Build a reconciliation job that detects drift between two systems and decide what it may fix automatically
  - Use transactional inbox and outbox tables to make message-driven side effects happen effectively once
---

## Introduction

A user changes their display name and presses **Save**. The API returns `200`. The page reloads and shows the old name. The user saves again; this time the new name appears. Nothing crashed and no data was lost — the second page load simply read from a database replica that had not yet received the first write. To the user it looks like a bug; to the system it is working as designed.

This is **eventual consistency**: copies of data that are updated asynchronously may disagree for a while, but if writes stop, they converge to the same value. Almost every production backend contains it, often in places nobody chose deliberately: a Redis cache in front of the database, read replicas, a search index fed by events, a reporting database loaded nightly, a second microservice that keeps its own copy of customer data.

Eventual consistency is not a defect to be removed. It is the price of availability, latency and independence: a replica can serve reads while the primary is busy, a service can keep working while another is down, a region can accept writes during a network partition. The engineering task is to know where the inconsistency windows are, keep them short, hide them where users would notice, and make sure that when a multi-step process half-fails, the system still ends in a correct state. This lesson covers those tools.

## Before you start

- [[d4-eventual-consistency]] — the system-design view, including formal consistency models.
- [[c7-read-replicas-lag]] — why replicas fall behind the primary.
- [[c12-idempotency]] — repeated processing must be harmless; every technique here relies on it.
- [[c11-outbox]] and [[c11-saga]] — the Kafka-side view of two patterns used below.

## The intuition

Think of a company announcement sent by email to every office. Head office sends it at 9:00. Some offices read it at 9:01, one office's mail server is slow and receives it at 9:20. Between 9:00 and 9:20, asking two employees "what is the new policy?" can give two different answers. By 9:30, if head office sends nothing else, everyone gives the same answer. That is eventual consistency: no guarantee about *when* every copy agrees, only that they will once updates stop.

Three practical questions fall out of the analogy. How long is the window, typically and at worst? What if the person who *wrote* the announcement asks their own office and gets the old answer (read-your-writes)? And what if two offices are told different things at once — whose version wins? The analogy breaks down on the last one: people can talk it out, but software needs an explicit **conflict-resolution** rule decided in advance.

## What eventual consistency guarantees

Formally, a system is eventually consistent if, when no new updates are made to an item, all reads of that item eventually return the last updated value. Notice what that definition leaves out: it does not bound how long "eventually" is, it says nothing about the order in which a reader sees updates, and during the window a reader may see an older value after having seen a newer one. Real systems usually provide something better than the bare definition, and it pays to know which extra **session guarantees** you have:

| Guarantee | Meaning | Typical way to get it |
|---|---|---|
| Read-your-writes | A client always sees its own earlier writes | Read from the primary, or from a replica known to be caught up |
| Monotonic reads | A client never sees time go backwards | Stick the client to one replica |
| Consistent prefix | Readers see updates in the order they were made | Single ordered log, such as one Kafka partition |
| Causal consistency | If B depends on A, nobody sees B without A | Version vectors or ordered propagation |

### Where it appears in a typical backend

| Component | Why it lags | How to keep the window small |
|---|---|---|
| Cache (Redis, Caffeine) | Invalidation missed or delayed | Short TTL as a backstop, invalidate on write, versioned keys |
| PostgreSQL / MySQL read replica | Asynchronous replication | Monitor lag; route freshness-sensitive reads to the primary |
| Event consumer's local copy | Consumer lag | Monitor lag; scale consumers ([[c11-consumer-lag]]) |
| Search index, analytics store | Indexing or batch delay | Show "updated at"; never use for decisions that need truth |
| Multi-region database | Cross-region replication | Home region per entity; conflict resolution |
| CDN | Edge cache TTL | Purge on publish; content-hashed asset names |

### Conflicts

When writes can happen in more than one place, two copies can be changed concurrently. The system must pick a rule. **Last-writer-wins** (LWW) keeps the write with the latest timestamp and silently discards the other; it is simple but loses data, and depends on clocks agreeing. **Merge functions** combine changes: a set of tags can take the union, a counter can sum increments. **CRDTs** (Conflict-free Replicated Data Types) are data structures designed so concurrent updates always merge to the same result. **Business rules** escalate: two concurrent edits to an insurance claim go to a human. Most backend services avoid the problem by having a single writer per entity, which is why a single primary database plus asynchronous replicas is so common.

### What must not be eventually consistent

Eventual consistency is wrong for any decision that must hold an invariant across concurrent writers: "do not sell more seats than exist", "do not let a balance go below zero", "a username is unique". Reading a cached stock count of 1 from two instances and both selling the last seat is a classic oversell. Those checks belong on a single authoritative copy with an atomic operation — a conditional `UPDATE ... WHERE stock > 0`, a unique constraint, a row lock — and the eventually consistent copies are used only for display. See [[d4-cap]] for why distributed systems cannot have strong consistency and full availability at once during a partition.

## Read-Your-Writes Expectations {#c12-read-your-writes}

**Read-your-writes** is the guarantee that after a client writes something, that client's later reads return the write or something newer. Other users may still briefly see the old value; the writer never does. It is the session guarantee users notice most, because the person who just changed something is exactly the person who looks at it next. Breaking it causes duplicate submissions ("it did not save, let me try again"), support tickets and distrust.

### Why it breaks

A typical setup sends writes to a PostgreSQL primary and spreads reads across replicas fed by asynchronous streaming replication. Replication lag is usually milliseconds, but rises to seconds or more under heavy write load, long-running queries on the replica, or network trouble. Any read routed to a replica inside that window returns the old value. Caches cause the same effect if the write path forgets to invalidate, or if a concurrent read re-populates the cache with the old value just after invalidation.

### Four ways to provide it

**1. Read from the primary after a write.** The simplest approach: for a short period after a user writes (say 5–10 seconds, tracked in the session or a cookie), route that user's reads to the primary. It is easy to reason about, but if many users write often, the primary absorbs a lot of read traffic.

**2. Version tokens.** The write returns a position — a log sequence number, an incrementing version, a timestamp. The client sends it back on later reads. A replica serves the read only if it has applied at least that position; otherwise the read goes to the primary or waits briefly. PostgreSQL exposes positions as LSNs (`pg_current_wal_lsn()` on the primary, `pg_last_wal_replay_lsn()` on a replica), and some databases, such as MongoDB with causally consistent sessions, implement this pattern for you.

**3. Return the new state in the write response.** If `PUT /profile` returns the updated profile, the client can render it without a read at all. This removes the race for the immediate screen, though a later navigation can still hit a lagging replica.

**4. Sticky routing.** Send a user's reads to the same replica, or the same region, as their writes. This gives monotonic reads and, in multi-region setups with a home region per user, read-your-writes.

The program below models a primary, a lagging replica and the version-token approach.

```java title="ReadYourWrites.java"
import java.util.*;

public class ReadYourWrites {
    // A primary and a replica that applies the primary's log only when told to.
    static final List<String[]> log = new ArrayList<>();      // {key, value}
    static final Map<String, String> primary = new HashMap<>();
    static final Map<String, String> replica = new HashMap<>();
    static int replicaApplied = 0;                              // log position on replica

    static long write(String key, String value) {
        primary.put(key, value);
        log.add(new String[] {key, value});
        return log.size();                                      // position = version token
    }

    static void replicate(int entries) {
        for (int i = 0; i < entries && replicaApplied < log.size(); i++) {
            String[] e = log.get(replicaApplied++);
            replica.put(e[0], e[1]);
        }
    }

    // Read from the replica only if it has caught up to the caller's token.
    static String read(String key, long minVersion) {
        if (replicaApplied >= minVersion) return replica.get(key) + " (replica)";
        return primary.get(key) + " (primary, replica at " + replicaApplied + ")";
    }

    public static void main(String[] args) {
        write("bio", "old bio");
        replicate(1);

        long token = write("bio", "new bio");                   // user saves profile
        System.out.println("naive replica read: " + replica.get("bio"));
        System.out.println("with token " + token + ":     " + read("bio", token));
        replicate(1);                                           // replica catches up
        System.out.println("after catch-up:    " + read("bio", token));
        System.out.println("other user, no token: " + read("bio", 0));
    }
}
```

```output
naive replica read: old bio
with token 2:     new bio (primary, replica at 1)
after catch-up:    new bio (replica)
other user, no token: new bio (replica)
```

The naive read shows the bug: the replica has applied one log entry, the user's write is entry 2. With the token, the read sees the replica is behind and falls back to the primary. Once the replica catches up, the same token is satisfied by the replica, so the primary only takes the reads it must. The last line is a reminder of what read-your-writes does *not* promise: a user with no token would have accepted the stale replica if it were still behind.

### Choosing

Use primary-after-write when writes are rare per user and the primary has headroom. Use tokens when read traffic is large and you control both client and data access layer. Return-the-new-state is nearly free and worth doing everywhere. Whatever you choose, document the expected staleness per endpoint, because "is this endpoint allowed to be stale?" is a question every developer and support engineer will eventually ask.

## Compensating Actions {#c12-compensation}

A **compensating action** is a new operation that semantically undoes the effect of an earlier, already-committed one. It is how you "roll back" a workflow that spans several services or systems, where no single database transaction covers all the steps. A refund compensates a charge; releasing a reservation compensates reserving stock; sending a correction email compensates a wrong one.

### Why you cannot simply roll back

Inside one database, a transaction makes several changes atomic: they all commit or none do. Placing an order typically touches several systems — an inventory service, a payment provider, a shipping partner — each with its own storage. Distributed transactions (two-phase commit) across them are slow, couple everyone's availability, and are not offered by most external APIs at all; you cannot hold a lock in Stripe's database. So each step commits locally, and if a later step fails, the earlier steps are already real. The only way back is forward: issue new operations that cancel their effects. A sequence of local steps with a compensation for each is a **saga** ([[c11-saga]], [[d4-saga]]).

```java title="Saga.java"
import java.util.*;

public class Saga {
    record Step(String name, Runnable action, Runnable compensation) {}

    static boolean run(List<Step> steps) {
        Deque<Step> done = new ArrayDeque<>();
        for (Step s : steps) {
            try {
                s.action().run();
                done.push(s);
                System.out.println("done:        " + s.name());
            } catch (RuntimeException e) {
                System.out.println("failed:      " + s.name() + " (" + e.getMessage() + ")");
                while (!done.isEmpty()) {                       // undo in reverse order
                    Step c = done.pop();
                    c.compensation().run();
                    System.out.println("compensated: " + c.name());
                }
                return false;
            }
        }
        return true;
    }

    public static void main(String[] args) {
        Map<String, Integer> stock = new HashMap<>(Map.of("sku-1", 5));
        List<String> ledger = new ArrayList<>();

        boolean ok = run(List.of(
            new Step("reserve stock",
                () -> stock.merge("sku-1", -1, Integer::sum),
                () -> stock.merge("sku-1", 1, Integer::sum)),
            new Step("charge card",
                () -> ledger.add("charge order-9 49.00"),
                () -> ledger.add("refund order-9 49.00")),      // a new fact, not a delete
            new Step("book courier",
                () -> { throw new RuntimeException("no courier slots"); },
                () -> {})
        ));
        System.out.println("order placed: " + ok);
        System.out.println("stock: " + stock + ", ledger: " + ledger);
    }
}
```

```output
done:        reserve stock
done:        charge card
failed:      book courier (no courier slots)
compensated: charge card
compensated: reserve stock
order placed: false
stock: {sku-1=5}, ledger: [charge order-9 49.00, refund order-9 49.00]
```

Compensations run in **reverse order**, so each undo sees the state its forward step created. And look at the ledger: the charge is not erased. The refund is recorded as a second entry. The customer's bank statement will show both, and so should your records; a compensation restores the *business* outcome, not the exact prior state. That is the key difference from a database rollback.

### Designing compensations

**Not everything can be compensated.** An email that was sent cannot be unsent; a physical parcel that shipped cannot be un-shipped by software. Order the steps so the irreversible ones come last, after everything that can fail has succeeded. This is why many checkouts authorise a card (reversible hold) early and capture it only when the order is confirmed.

**Compensations must be idempotent and retryable.** The process running the saga can crash halfway through compensating. On restart it must re-issue compensations without refunding twice — so each refund carries an idempotency key derived from the order ([[c12-idempotency]]).

**Compensations can fail.** The payment provider may be down when you try to refund. The saga's state must be persisted (which steps done, which compensated) so a retry loop or a later job can finish the work. After a bounded number of attempts, escalate to a human with a clear record of what is outstanding; a stuck compensation is exactly the kind of case [[c12-failure-recovery]] runbooks exist for.

**Intermediate states are visible.** Between "charged" and "refunded", other parts of the system can see the charge. Use explicit states — `PENDING`, `CONFIRMED`, `CANCELLING`, `CANCELLED` — so readers know an order is not final, rather than letting them act on a half-finished workflow.

**Orchestration or choreography.** A central orchestrator (a service or a workflow engine such as Temporal or Camunda) can call each step and track state, which makes the flow visible in one place. Choreography lets each service react to the previous service's events, which avoids a central component but spreads the logic across services. For anything with more than three or four steps, an orchestrator is usually easier to debug.

## Reconciliation Jobs {#c12-reconciliation}

A **reconciliation job** periodically compares two systems that are supposed to agree and reports or repairs the differences. It is the safety net under every eventually consistent design: events get lost, consumers have bugs, webhooks are not delivered, someone edits a row by hand. No amount of careful design reduces the chance of drift to zero, so mature systems assume drift will happen and check for it.

Payments are the textbook case. Your database says which orders are paid; the payment provider's settlement report says which charges it actually captured. Each night a job joins the two by order ID and classifies every row.

```java title="Reconcile.java"
import java.util.*;

public class Reconcile {
    record Order(String id, String status, long amountCents) {}

    public static void main(String[] args) {
        // Our system of record vs. the payment provider's settlement report.
        Map<String, Order> ours = new TreeMap<>(Map.of(
            "o1", new Order("o1", "PAID", 4900),
            "o2", new Order("o2", "PENDING", 1500),
            "o3", new Order("o3", "PAID", 2000),
            "o4", new Order("o4", "PAID", 800)));
        Map<String, Long> provider = new TreeMap<>(Map.of(
            "o1", 4900L,      // matches
            "o2", 1500L,      // provider captured, we never saw the webhook
            "o3", 2500L,      // amounts disagree
            "o5", 700L));     // provider has a charge we know nothing about

        Set<String> ids = new TreeSet<>(ours.keySet());
        ids.addAll(provider.keySet());
        for (String id : ids) {
            Order o = ours.get(id);
            Long settled = provider.get(id);
            String verdict;
            if (o == null)                         verdict = "ALERT unknown charge";
            else if (settled == null)              verdict = o.status().equals("PAID")
                                                      ? "ALERT paid but not settled" : "ok";
            else if (settled != o.amountCents())   verdict = "ALERT amount mismatch";
            else if (!o.status().equals("PAID"))   verdict = "AUTO-FIX mark PAID";
            else                                   verdict = "ok";
            System.out.println(id + ": " + verdict);
        }
    }
}
```

```output
o1: ok
o2: AUTO-FIX mark PAID
o3: ALERT amount mismatch
o4: ALERT paid but not settled
o5: ALERT unknown charge
```

The job walks the **union** of both key sets, because the interesting cases are rows that exist on only one side. It then separates differences into two kinds. `o2` has an obvious, safe repair: the provider has the money, our webhook was lost, so marking the order paid is what the webhook would have done. Every other case needs a human, because the right fix is not knowable from the data: `o3` might be a pricing bug or a partial capture, `o5` might be fraud or a test charge.

### Designing a reconciliation job

**Decide the source of truth per field.** For "was the money captured", the provider is authoritative; for "what did the customer order", your database is. Repairs always flow from the source of truth to the copy.

**Allow for in-flight data.** `o4` might simply not be in today's report yet because settlement runs a day behind. Real jobs only compare records older than a **settling window** (for example, created more than 48 hours ago), or they will raise false alerts on every recent row.

**Auto-fix only what is unambiguous, and do it idempotently.** A repair should be the same operation the normal path would have performed — ideally by re-emitting the missing event or calling the same handler — so the fix goes through the same validation and produces the same side effects. Re-running the job must not apply a repair twice.

**Report, measure and alert.** Count discrepancies by type each run. A sudden rise is often the first sign of a bug in the normal path, and the trend tells you whether the system is healthy. A reconciliation job that fixes things silently can hide a broken pipeline for months.

**Scale it.** Comparing millions of rows one at a time is slow. Compare by partitions (per day, per customer range), compare hashes of partitions first and only diff the ones that differ, and read from replicas so the job does not load the primary. Distributed databases use the same idea internally — Cassandra's anti-entropy repair compares Merkle trees of replicas.

## User-Visible Consistency Trade-offs {#c12-user-visible-consistency}

**User-visible consistency** is about what the *person* sees when the system underneath is eventually consistent. The same technical lag can be invisible, mildly confusing or seriously harmful depending on where it shows up, and product design can hide much of it. The engineering decision is, per screen and per action, how fresh the data must be and what to show while it is not.

### Classify by consequence

Start by asking what goes wrong if a user sees data that is a few seconds old.

| Data | Stale for seconds is | Approach |
|---|---|---|
| Like counts, view counts, follower lists | Unnoticeable | Eventually consistent everywhere; caches with TTLs |
| Product catalogue, descriptions | Acceptable | Cache; purge on publish |
| User's own profile after edit | Confusing | Read-your-writes |
| Order status after checkout | Alarming ("did my payment go through?") | Read from the source of truth on the confirmation page |
| Stock at the moment of purchase, account balance before a transfer | Harmful | Strongly consistent check on the authoritative copy |

Notice that the same entity can sit in different rows depending on the moment. A product's stock count shown on a listing page can be a cached "In stock"; the decrement at checkout must be atomic on the primary. Splitting **display reads** from **decision reads** is the most useful habit this section teaches.

### Design techniques that hide the window

**Optimistic UI.** Update the screen immediately with the value the user entered, and reconcile when the server responds. Users perceive no lag, and the client already knows what it wrote. The cost is handling the rare failure honestly: revert the change and say so.

**Pending states.** Instead of pretending an asynchronous process has finished, show that it is in progress: "Payment processing", "Your export will be ready in a few minutes", a spinner on the item. Users tolerate waiting far better than contradictions.

**Freshness labels.** "Updated 2 minutes ago" on a dashboard turns a confusing mismatch into an explained one.

**Acknowledge, then notify.** `202 Accepted` with a status URL or a later notification is better than a synchronous call that times out while the work continues in the background.

**Do not mix sources on one screen.** A page that reads the order list from a replica and the order count from the primary can show "3 orders" above a list of two. Read related values from the same source, or the same snapshot.

### The cost of stronger guarantees

Every step towards stronger consistency costs something: more load on the primary, higher latency for cross-region reads, lower availability when the authoritative copy is unreachable. The right answer is rarely "strong everywhere" or "eventual everywhere"; it is a short, explicit list of the few reads that must be fresh, and permission for everything else to lag. Writing down a **staleness budget** per endpoint ("search results: up to 60 s; order status on confirmation page: 0 s") turns a vague worry into a testable requirement.

## Inbox/Outbox for Reliable Side Effects {#c12-inbox-outbox-reliability}

The **outbox** and **inbox** patterns make "change my database *and* tell another system" reliable when the database and the messaging system cannot share a transaction. The outbox protects the sending side: a change and the event announcing it are committed together. The inbox protects the receiving side: a message that is delivered twice is applied once. Together they turn at-least-once messaging into effectively-once side effects.

### The dual-write problem

A service that saves an order and then publishes `OrderPlaced` to Kafka performs two writes to two systems. If the process crashes between them, or the publish fails after the commit, the order exists but nobody downstream hears of it. Reversing the order is no better: publish first, and a failed commit leaves the world believing in an order that does not exist. Retrying does not help, because after a crash nothing remembers there was a retry to do.

### The outbox

Write the event into an `outbox` table **in the same database transaction** as the business change. Either both rows commit or neither does. A separate **relay** then reads unpublished outbox rows and publishes them, marking each one as sent (or deleting it) after the broker acknowledges.

```sql title="outbox.sql"
BEGIN;
INSERT INTO orders (id, customer_id, total_cents, status)
VALUES ('o-9', 'c-42', 4900, 'PLACED');
INSERT INTO outbox (id, aggregate_id, type, payload)
VALUES (gen_random_uuid(), 'o-9', 'OrderPlaced', '{"orderId":"o-9","total":4900}');
COMMIT;
```

The relay can poll the table, or use **change data capture** (CDC) such as Debezium reading the database's write-ahead log, which avoids polling load and preserves commit order. Either way the relay can crash after publishing but before marking a row sent, so it will sometimes publish the same event twice. The outbox guarantees **at-least-once** publication, never exactly-once. `gen_random_uuid()` is built into PostgreSQL 13 and later. [[c11-transactional-outbox]] covers relay implementations in detail.

### The inbox

Because the outbox, the broker and consumer restarts can all redeliver, the consumer must tolerate duplicates. The inbox pattern records each processed message ID in an `inbox` (or `processed_messages`) table with a unique constraint, **in the same transaction** as the business change the message causes. A duplicate fails the insert, and the handler skips it.

```java title="Inbox.java"
import java.util.*;

public class Inbox {
    // Stand-ins for two tables updated in ONE database transaction.
    static final Set<String> processedMessageIds = new HashSet<>();   // inbox table
    static final Map<String, Integer> points = new HashMap<>();       // business table
    static final List<String> outbox = new ArrayList<>();            // outbox table

    static void handle(String messageId, String user, int earned) {
        // BEGIN TRANSACTION
        if (!processedMessageIds.add(messageId)) {     // INSERT ... ON CONFLICT DO NOTHING
            System.out.println(messageId + " duplicate, skipped");
            return;                                    // COMMIT (nothing changed)
        }
        points.merge(user, earned, Integer::sum);
        outbox.add("PointsAwarded " + user + " +" + earned);
        // COMMIT: all three changes become visible together, or none do
        System.out.println(messageId + " applied");
    }

    public static void main(String[] args) {
        handle("m-1", "ana", 10);
        handle("m-2", "ana", 5);
        handle("m-1", "ana", 10);      // broker redelivers after a consumer restart
        System.out.println("points=" + points + " outbox=" + outbox.size() + " events");
    }
}
```

```output
m-1 applied
m-2 applied
m-1 duplicate, skipped
points={ana=15} outbox=2 events
```

The in-memory collections stand in for tables; in production the three changes are one PostgreSQL transaction, and the check is `INSERT INTO inbox (message_id) VALUES (?) ON CONFLICT DO NOTHING` followed by testing the affected row count. Without the inbox, the redelivered `m-1` would have awarded 25 points and emitted a third event. Note the handler also writes to an *outbox*: a consumer that produces events uses both patterns at once, so every hop in a chain of services is protected.

### Side effects outside your database

The inbox works because the dedup record and the effect share one transaction. An effect in another system — sending an email, calling a payment API — cannot join that transaction. For those, pass a stable **idempotency key** derived from the message (for example the message ID) to the external API so it deduplicates on its side, or record "about to send" and "sent" states so a retry can check before acting. When the external system offers neither, the best you can do is make duplicates rare and detectable, which is another job for reconciliation.

### Housekeeping

Both tables grow forever unless cleaned. Delete published outbox rows after a short period, and keep inbox rows for longer than the longest possible redelivery delay — including replays from a dead-letter topic or a reset of consumer offsets ([[c11-dlq-replay]]). Deleting inbox rows too early re-opens the door to duplicates during exactly the replays the inbox was meant to protect.

## In real systems

An e-commerce backend shows every tool in this lesson. The order service writes orders and outbox rows in PostgreSQL; Debezium relays them to Kafka; inventory, payment and notification services consume with inbox tables. The checkout saga is run by an orchestrator that reserves stock, authorises payment, confirms, then captures, with compensations for each step. The product listing reads a Redis cache with a 60-second TTL, while the checkout's stock decrement is a conditional `UPDATE` on the primary. The order confirmation page reads from the primary. A nightly reconciliation compares orders with the payment provider's settlement file and with the warehouse's shipment records, auto-fixes missed webhooks and pages finance for mismatched amounts. Dashboards show replication lag, consumer lag and reconciliation discrepancy counts side by side.

## Trade-offs and alternatives

| Approach | Gains | Costs |
|---|---|---|
| Eventual consistency with async propagation | Availability, low latency, independent services | Stale reads, conflict handling, harder debugging |
| Strong consistency on one authoritative copy | Simple reasoning, invariants hold | Single bottleneck, unavailable when it is down |
| Distributed transactions (2PC/XA) | Atomic across resources | Slow, blocking on coordinator failure, rarely supported by external APIs |
| Sagas with compensation | Works across any services and APIs | Visible intermediate states, compensation logic per step |
| Globally consistent databases (Spanner, CockroachDB) | Strong consistency across regions | Higher write latency, cost, vendor-specific behaviour |

Eventual consistency suits feeds, catalogues, search, analytics, notifications and caches. It does not suit balances, stock decrements, uniqueness or anything where acting on old data causes harm that cannot be compensated.

## Common mistakes

- **Making decisions from a cache or replica.** Checking stock in Redis and then selling. Decide on the authoritative copy with an atomic operation; use copies to display.
- **Assuming "eventually" means "quickly".** Lag is usually small and occasionally huge. Monitor it and design for the worst case you can tolerate.
- **Compensations that are not idempotent.** A saga that retries a refund refunds twice. Give every compensation an idempotency key.
- **Irreversible steps early in a saga.** Sending the confirmation email before payment succeeds. Put irreversible steps last.
- **Reconciliation that only auto-fixes.** Silent repair hides a broken pipeline. Count, report and alert on discrepancies.
- **Publishing after commit without an outbox.** A crash between the two loses the event. Write the event in the same transaction.
- **Inbox entries expired before replays.** Duplicates reappear when a dead-letter topic is replayed. Retain dedup records longer than any replay window.

## Interview perspective

**"What is eventual consistency, and where would you use it?"** Give the definition (converges if writes stop, no bound on when), then examples from a real stack: caches, replicas, event-driven copies. Then — the part that distinguishes strong answers — say where you would *not* use it, and how you would protect invariants such as stock.

**"A user updates their profile and sees the old value. Fix it."** Explain the replica-lag cause, then offer read-from-primary-after-write, version tokens and returning the new state, with the trade-off for each.

**"How do you keep the order and payment services consistent?"** A saga with explicit states and idempotent compensations, an outbox on the producing side, an inbox on the consuming side, and a reconciliation job as the backstop. Interviewers often follow with "what if the refund fails?" — persist saga state, retry with the same key, escalate after a limit.

**Trap: "Use Kafka exactly-once and you won't need any of this."** Kafka's transactions give exactly-once for read-process-write *within Kafka*; they do not cover writes to your database or calls to external APIs.

```quiz
Q: A checkout reads remaining stock from Redis (refreshed every 30 s) and allows the purchase if it is above zero. What is the best fix for overselling?
- [ ] Reduce the Redis TTL to 1 second
- [ ] Read stock from a database replica instead
- [x] Decrement stock with an atomic conditional update on the primary and use the cache only for display
- [ ] Add a reconciliation job that cancels oversold orders nightly
> Any copy can be stale, however short the TTL or lag, so two buyers can both see the last unit. The invariant must be enforced where writes are serialised: `UPDATE ... SET stock = stock - 1 WHERE id = ? AND stock > 0`. Reconciliation would detect overselling after customers were already promised items.
```

```quiz
Q: In a saga, the payment step succeeded and the shipping step failed. Why is the payment compensated with a refund rather than by deleting the charge record?
- [x] The charge really happened in an external system; the compensation is a new operation, and both facts should be recorded
- [ ] Deleting rows is slower than inserting them
- [ ] Refunds are always idempotent, deletes are not
- [ ] The database transaction for the charge is still open
> Each saga step commits on its own, so the charge exists at the provider regardless of your database. Undoing it means issuing a refund and recording it alongside the charge. Refunds are only idempotent if you give them an idempotency key; that is a design requirement, not a property.
```

```quiz
Q: Why must the inbox record and the business change be written in the same database transaction?
- [ ] So the broker knows the message was processed
- [ ] Because unique constraints only work inside transactions
- [x] Otherwise a crash between the two either loses the effect or applies it again on redelivery
> If the effect commits but the inbox row does not, a redelivery applies it twice; if the inbox row commits first and the effect fails, the message is marked done but never applied. One transaction makes "processed" and "applied" the same fact. The broker learns nothing from the inbox; offsets are a separate mechanism.
```

## Practice

1. List every copy of user profile data in a system you know (caches, replicas, other services, search). For each, estimate the normal and worst-case staleness and say who would notice.
2. Extend `ReadYourWrites` so a read whose token is ahead of the replica waits up to 50 ms for the replica before falling back to the primary. What does this trade?
3. Design a saga for booking a trip (flight, hotel, car). Which steps are hardest to compensate, and in what order should they run?
4. Add a settling window to `Reconcile` so orders created in the last 48 hours are skipped, and add a count of each verdict at the end.
5. A consumer sends a welcome email per `UserRegistered` message. Explain why an inbox table alone does not prevent duplicate emails, and design what does.

## Quick revision {#quick-revision}

- Eventual consistency: if writes stop, copies converge; no bound on when, no ordering promise by default.
- Session guarantees: read-your-writes, monotonic reads, consistent prefix, causal.
- Appears in caches, replicas, event-fed copies, search, multi-region, CDNs; monitor every lag.
- Conflicts: last-writer-wins (loses data), merges, CRDTs, business rules; single writer avoids them.
- Never decide invariants (stock, balance, uniqueness) from a copy; use atomic operations on the authority.
- Read-your-writes: primary after write, version tokens (LSN), return new state, sticky routing.
- Compensation: new operation undoing an effect; reverse order; idempotent; can fail → persist, retry, escalate; irreversible steps last.
- Reconciliation: union of keys, source of truth per field, settling window, auto-fix only unambiguous, alert on counts.
- UX: separate display reads from decision reads; optimistic UI, pending states, freshness labels, staleness budget per endpoint.
- Outbox: event row in the same transaction as the change; relay publishes at least once.
- Inbox: processed-message ID with unique constraint in the same transaction as the effect; keep longer than any replay.

## Key takeaways {#key-takeaways}

- Eventual consistency is a deliberate trade for availability and independence; the job is to know where the windows are and how long they last.
- Users mostly need read-your-writes, not global strong consistency, and it can be provided cheaply for the few reads that need it.
- Multi-service workflows undo failures with idempotent compensations, ordered so irreversible steps come last.
- Reconciliation is the backstop that finds the drift every other mechanism misses, and its discrepancy counts are a health signal.
- Outbox on the sending side and inbox on the receiving side turn at-least-once messaging into effectively-once side effects.
