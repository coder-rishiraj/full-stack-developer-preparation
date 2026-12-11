---
summary: Failure recovery is everything that brings a service back to correct operation after something breaks, from automatic restarts to repairing corrupted data. You will learn when a restart helps and when a service should heal itself, how to quarantine poison messages, how runbooks support humans in an incident, how to repair data safely with backfills, and how postmortems turn incidents into lasting fixes.
difficulty: intermediate
minutes: 60
objectives:
  - Define RTO and RPO and use them to choose recovery mechanisms for a service
  - Decide whether a failure should be handled by restart, in-process self-healing or neither, and explain crash loops
  - Implement poison-message quarantine that separates permanent from transient failures and keeps a partition flowing
  - Design a data repair or backfill that is idempotent, resumable, throttled and verifiable
  - Run an incident from mitigation to a blameless postmortem whose action items prevent recurrence
---

## Introduction

At 02:10 a deploy goes out with a bug in the payment consumer. By 02:40 the consumer has crashed on the same message forty times, six hours of orders are queued behind it, and a few hundred orders that were processed before the crash have the wrong currency saved. Restarting the consumer does nothing; it crashes on the same message again.

Getting out of this takes several distinct kinds of work. Someone has to stop the damage (roll back). The stuck message has to be moved aside so the queue drains. The backlog has to be processed without charging anyone twice. The wrong rows have to be found and corrected. And afterwards, the team has to understand why the bug reached production and why it took thirty minutes to notice, so that it does not happen again.

**Failure recovery** is the name for all of that: restoring a service to *correct* operation, not merely to running processes. It is planned before failures happen — backups, idempotent consumers, dead-letter topics, runbooks — because during an incident nobody has time to design them. This lesson walks through the recovery toolbox from the most automatic (restarts) to the most human (postmortems).

## Before you start

- [[c12-health-checks]] — liveness, readiness and graceful shutdown, which drive automatic restarts.
- [[c12-idempotency]] — replaying work is only safe if repeats are harmless.
- [[c11-dlq]] and [[c11-offsets]] — dead-letter topics and how Kafka consumers track progress.
- [[c12-eventual-consistency]] — reconciliation jobs, which detect the damage that recovery repairs.

## The intuition

A hospital emergency department is a good model. Triage comes first: stabilise the patient, even with a temporary measure, before working out the cause. Some problems the body fixes itself; some need a standard procedure any trained nurse can follow from a checklist; a few need a specialist. Afterwards there is a case review — not to blame the doctor on shift, but to ask why the protocol allowed the problem and how to change it.

Software recovery follows the same order: **mitigate** (stop the harm — roll back, fail over, turn off a feature), **recover** (drain backlogs, quarantine bad input, restore data), **repair** (fix data that was damaged while things were broken), and **learn** (postmortem and prevention). The analogy is imperfect in one useful way: a hospital cannot rewind a patient, but a system with good logs, event history and backups often *can* replay the past correctly, which is why those are worth building in advance.

## Recovery objectives: RTO and RPO

Two numbers frame every recovery design. The **Recovery Time Objective** (RTO) is the longest the service may be unavailable after a failure. The **Recovery Point Objective** (RPO) is the most data, measured in time, you can afford to lose. An RTO of 15 minutes and an RPO of 1 minute means: back within 15 minutes, losing at most the last minute of writes.

The numbers decide the mechanisms. An RPO of 24 hours is met by a nightly backup. An RPO of a few minutes needs continuous archiving — in PostgreSQL, base backups plus write-ahead log (WAL) archiving for point-in-time recovery ([[c7-backup-restore]]). An RPO of zero needs synchronous replication, so no acknowledged write exists on only one machine. RTO works the same way: hours allow a manual restore, minutes need a warm standby and scripted failover, seconds need automatic failover.

| Failure | Typical recovery | What it depends on |
|---|---|---|
| Process hang or crash | Automatic restart | Liveness probe, fast startup |
| Bad deploy | Roll back, or turn off a feature flag | Backward-compatible changes |
| Database primary loss | Promote a replica | Replication, connection retry, RPO of async lag |
| Kafka broker loss | Leader election among in-sync replicas | Replication factor, `min.insync.replicas` |
| Consumer backlog | Fix the cause, scale consumers, drain | Idempotent consumers, enough partitions |
| Poison message | Quarantine to a dead-letter topic | Error classification, DLQ tooling |
| Corrupted data | Backfill, or point-in-time restore | Audit history, backups, idempotent repair |
| Region outage | Fail over to another region | Cross-region replication, rehearsed procedure |

An RPO is only real if a restore has actually been tested. A backup that has never been restored is a hope, not a recovery plan; teams that test restores regularly routinely discover missing permissions, expired keys and restores that take ten times longer than the RTO allows.

## Restart vs Self-Heal {#c12-restart-vs-heal}

When something goes wrong inside a running service, there are two broad automatic responses. A **restart** throws the process away and starts a fresh one; a **self-heal** keeps the process running and repairs the faulty part from inside — reconnecting, rebuilding a cache, resetting a stuck component. Each fits a different kind of fault, and using the wrong one turns a small problem into a large one.

### What a restart actually fixes

A restart resets everything that lives in the process's memory: thread pools, heap, caches, open connections, in-memory state machines. It therefore fixes faults whose cause is *in that memory*: a deadlock, a leaked thread pool, a slow memory leak, a corrupted local cache, a connection stuck in a bad state the client library cannot recover. It fixes nothing outside the process. The code, configuration, database contents and external services are identical after the restart, so faults that come from them reappear immediately.

That gives a simple test: **will the fresh process face the same conditions?** A deadlock that occurs once a week under a rare interleaving — yes, restart helps. A database that is down, a missing configuration value, a message the code cannot parse — no, the new process fails in the same way.

### Crash loops

When a restart does not help, an orchestrator keeps trying. Kubernetes restarts a failed container with an exponential back-off — 10 s, 20 s, 40 s and so on, capped at five minutes, and reset after the container has run successfully for ten minutes — and reports the Pod as `CrashLoopBackOff`. A crash loop is a signal, not a recovery: it means "this failure is not in memory". The fix is to find the external cause — logs from the previous container (`kubectl logs --previous`), recent deploys, configuration changes — rather than to raise restart limits.

Crash loops can also make things worse. Every restart reconnects to the database, re-joins the Kafka consumer group (triggering a rebalance that pauses all consumers in the group), and re-warms caches. Ten instances in a crash loop can keep a consumer group rebalancing continuously, so even the healthy consumers stop making progress.

### Self-healing inside the process

Many faults are better handled without leaving the process. A connection pool such as HikariCP discards broken connections and opens new ones; a Kafka client reconnects to a new partition leader after a broker failure; a [[c12-circuit-breakers|circuit breaker]] stops calling a failing dependency and probes it periodically; a cache can be rebuilt in the background while the old one keeps serving. These recover in milliseconds to seconds, keep the rest of the process serving, and avoid the cost of a cold start.

| Fault | Restart helps? | Better response |
|---|---|---|
| Deadlocked thread pool | Yes | Liveness failure → restart; then fix the bug |
| Gradual memory leak | Temporarily | Restart buys time; fix the leak |
| Database briefly unreachable | No | Pool reconnects; readiness drains if per instance |
| Kafka leader moved | No | Client refreshes metadata automatically |
| Bad configuration value | No | Roll back the configuration |
| Unparseable message | No | Quarantine it (see the next section) |
| Downstream service slow | No | Timeouts, circuit breaker, degradation |

### Designing for both

Make processes **cheap to restart**: fast startup, graceful shutdown, no state that only exists in memory. Then restarts are a safe fallback for faults you did not foresee. At the same time, make the common transient faults **self-healing** with retries, reconnects and circuit breakers, so restarts are rare. Finally, make sure a component that cannot heal *says so*: a background thread that died silently leaves a process that passes liveness while doing nothing. Have it flip an indicator — `LivenessState.BROKEN` in Spring Boot, or a metric that stops increasing and triggers an alert — so the system or a human can act.

## Poison Messages & Quarantine {#c12-poison-messages}

A **poison message** is a message that a consumer fails to process every time it receives it — malformed JSON, a schema the code does not understand, a reference to a record that does not exist, a value that trips a bug. **Quarantine** means moving it out of the main flow, usually to a **dead-letter topic** or queue (DLQ), so the rest of the messages can be processed while someone works out what to do with it.

### Why one message can stop everything

A Kafka consumer processes a partition in order and commits an offset meaning "everything before this is done". If the message at offset 1 always throws, the consumer can never commit past it. If the failure crashes the process, the restarted consumer fetches offset 1 again and crashes again — the scenario in the introduction. Every message behind it in that partition waits, so a single bad record can create a backlog of hours. Queue systems such as RabbitMQ or SQS have the same problem in a different shape: the message is redelivered over and over, consuming capacity, unless a maximum receive count sends it to a dead-letter queue.

### Classify before retrying

The key decision is whether a failure is **permanent** or **transient**. A parse error, a validation failure or a missing required field will fail identically on every attempt, so retrying wastes time while the partition is blocked. A database timeout, a `503` from a downstream service or a lock conflict may succeed on the next attempt, so a few retries with back-off are worth it ([[c12-retryable-errors]]). Only after the retries are exhausted does a transient failure become a quarantine case.

```java title="Quarantine.java"
import java.util.*;

public class Quarantine {
    record Message(long offset, String body) {}

    static final int MAX_ATTEMPTS = 3;
    static final List<String> deadLetters = new ArrayList<>();
    static int dbHiccups = 1;                                       // fail once, then recover

    static void process(Message m) {
        if (!m.body().startsWith("{"))
            throw new IllegalArgumentException("not JSON");         // permanent: retry is futile
        if (m.offset() == 2 && dbHiccups-- > 0)
            throw new IllegalStateException("db timeout");          // transient: retry may work
        System.out.println("offset " + m.offset() + " processed");
    }

    static void quarantine(Message m, String reason, int attempts) {
        deadLetters.add(m.offset() + ": " + m.body() + " [" + reason + "]");
        System.out.println("offset " + m.offset() + " quarantined after " + attempts
                + " attempt(s): " + reason);
    }

    public static void main(String[] args) {
        List<Message> partition = List.of(
            new Message(0, "{\"order\":1}"),
            new Message(1, "<order>2</order>"),                     // the poison message
            new Message(2, "{\"order\":3}"));

        long committed = 0;
        for (Message m : partition) {
            for (int attempt = 1; ; attempt++) {
                try {
                    process(m);
                    break;
                } catch (IllegalArgumentException e) {
                    quarantine(m, e.getMessage(), attempt);
                    break;
                } catch (IllegalStateException e) {
                    System.out.println("offset " + m.offset() + " attempt " + attempt
                            + " failed: " + e.getMessage());
                    if (attempt == MAX_ATTEMPTS) { quarantine(m, e.getMessage(), attempt); break; }
                }
            }
            committed = m.offset() + 1;     // move past it either way: the partition keeps flowing
        }
        System.out.println("committed offset: " + committed);
        System.out.println("dead-letter topic: " + deadLetters);
    }
}
```

```output
offset 0 processed
offset 1 quarantined after 1 attempt(s): not JSON
offset 2 attempt 1 failed: db timeout
offset 2 processed
committed offset: 3
dead-letter topic: [1: <order>2</order> [not JSON]]
```

Follow offset 1: the parse failure is permanent, so it goes to the dead-letter list on the first attempt instead of being retried. Offset 2 hits a transient database timeout, is retried, and succeeds. The consumer commits offset 3 — the partition is fully drained — and the bad message is preserved with the reason it failed. In Spring for Apache Kafka the same behaviour comes from a `DefaultErrorHandler` with a back-off and a `DeadLetterPublishingRecoverer`, where exception types can be marked as not retryable.

### What a good dead-letter record contains

A quarantined message is useless if nobody can tell why it failed. Publish it with its original topic, partition and offset, the exception class and message, the consumer version and a timestamp, usually as headers alongside the unchanged original payload. Spring's recoverer adds such headers by default.

### Quarantine is not the end

A dead-letter topic is a to-do list, not a bin. Alert on its growth (a DLQ that receives one message a week and suddenly receives a thousand an hour means a deploy or a producer broke something), and have a process for each message: fix the code and **replay** the messages through the normal path, correct the data and replay, or discard deliberately with a record of why. Replays must go through idempotent handlers, since some of the messages may have partly succeeded before failing ([[c11-dlq-replay]]).

One ordering caution: moving a message aside lets *later* messages for the same entity be processed before it. If offset 1 was "create order 2" and offset 5 is "cancel order 2", the cancel now arrives first. Where per-key order matters, consumers either park all later messages for that key too, or the handlers must tolerate out-of-order events — for example by ignoring a cancel for an order they have not seen yet and letting the replayed create check for it.

## Runbooks & Manual Intervention {#c12-manual-intervention}

A **runbook** is a written, tested procedure for handling a specific operational situation: what the symptoms look like, how to confirm the cause, and the exact steps to mitigate and recover. **Manual intervention** is any recovery step a human performs because automation does not, or should not, handle it. Runbooks exist so that the person on call at 3 a.m. — who may not have written the service — can act correctly under pressure, instead of improvising commands against production.

### When humans should act

Automate what is frequent, well understood and safe to get wrong: restarts, scaling, failing over a replica in a managed database. Keep humans in the loop for actions that are rare, destructive or need judgement: restoring a database to a point in time (which discards later writes), failing over a whole region, replaying a dead-letter topic of payment events, deleting data. A useful rule is that automation should never take an action whose undo is harder than the original problem.

### What a good runbook contains

A runbook is linked directly from the alert that fires, so the on-call engineer starts on the right page. It then answers, in order:

1. **What this alert means** in user terms ("checkout payments are not being confirmed").
2. **How to confirm** — dashboards, queries and log searches, with links, and what normal looks like.
3. **Immediate mitigation** — the safest step that stops user harm: roll back, disable a feature flag, shed load. Mitigation comes before diagnosis.
4. **Recovery steps** — exact commands with placeholders, expected output after each, and how to tell it worked.
5. **Escalation** — who to page, and when (for example "if not mitigated in 20 minutes").
6. **Things not to do** — "do not reset the consumer group to earliest; the topic holds 7 days of payments".

```markdown title="runbooks/payment-consumer-lag.md"
## Payment consumer lag > 10 minutes
Meaning: payments are captured but orders stay PENDING; customers see "processing".
Confirm: Grafana "payments/consumer" — lag per partition; logs for `PaymentConsumer` errors.
Mitigate: if a deploy in the last hour, roll back: `kubectl rollout undo deploy/payment-consumer`.
If one partition is stuck on one offset: check the DLQ handler is enabled (see section 4).
Recover: lag drains on its own once errors stop; consumers scale to at most 12 (= partitions).
Do NOT: reset offsets to earliest, or delete the consumer group.
Escalate: payments on-call after 20 minutes, or immediately if the DLQ grows > 100/min.
```

### Keeping runbooks true

An out-of-date runbook is dangerous, because it is followed with confidence. Keep runbooks in the same repository as the service so changes to the system and the procedure are reviewed together; give each an owner and a "last verified" date; and exercise them in **game days** — scheduled drills where the team deliberately causes a failure in a safe environment (or carefully in production) and follows the runbook. Every step a responder had to improvise during a real incident is a runbook change in the postmortem.

### Safety during manual steps

Humans make more mistakes under pressure, so manual steps need guardrails: read-only queries before write queries, a second person reviewing any destructive command, `--dry-run` flags, operating on a small subset first, and a record of every command run (an incident channel or a terminal recording). The aim is that every manual action is deliberate, visible and reversible where possible.

The most valuable runbook step is often the one that turns into code. If responders always run the same three commands, script them; if the script proves safe over several incidents, consider automating it fully. Runbooks are the path by which manual recovery becomes self-healing.

## Data Repair & Backfills {#c12-data-repair}

**Data repair** fixes records that are wrong because of a bug, a partial failure or a bad manual change. A **backfill** is a job that computes or rewrites a field across many existing records — to repair them, or to populate a new column after a schema change. Both modify production data in bulk, often while the system is serving traffic, so they need to be designed as carefully as any feature.

### First, stop the bleeding and measure the damage

Before repairing anything, make sure no more bad data is being written: roll back or fix the code first. Then find the affected records precisely — by time window (between the bad deploy and the rollback), by version marker, or by a query that detects the invalid state. Use audit tables, event history or logs to reconstruct what the correct values should be. If correct values cannot be derived, a point-in-time restore of a copy of the database lets you read the old values without overwriting live data.

### Properties of a safe repair job

**Idempotent.** Running the job twice must give the same result as running it once. Express each change as "set to the correct value where it is wrong" (`UPDATE ... SET currency = 'EUR' WHERE currency IS NULL AND id BETWEEN ...`), never as a relative change (`amount = amount * 100`), which corrupts data again on a re-run.

**Resumable.** A job over millions of rows will be interrupted — by a deploy, a timeout, a crash. Process rows in batches ordered by a key and persist a **checkpoint** (the last key processed) so a restart continues where it stopped.

**Throttled.** One huge `UPDATE` locks many rows, bloats the WAL, can stall replicas and may hit statement timeouts. Small batches with a pause between them keep the job's impact on live traffic bounded, and the throttle should be adjustable while running.

**Verifiable.** Before running, count the affected rows; after running, run the detection query again and expect zero. Log how many rows each batch changed.

**Reversible.** Record the old values (in a side table, or by keeping the job's input) so the repair itself can be undone if it turns out to be wrong.

The program below shows batching, a checkpoint, and why the `WHERE` condition makes re-runs harmless.

```java title="Backfill.java"
import java.util.*;

public class Backfill {
    // rows: id -> currency code; the bug wrote null for some rows.
    static final TreeMap<Integer, String> rows = new TreeMap<>();
    static int checkpoint = 0;               // persisted between runs in real life

    // One batch: fix only rows that still need it, then advance the checkpoint.
    static int runBatch(int batchSize) {
        int fixed = 0;
        SortedMap<Integer, String> batch = rows.tailMap(checkpoint, false);
        int seen = 0;
        for (Map.Entry<Integer, String> e : batch.entrySet()) {
            if (seen++ == batchSize) break;
            if (e.getValue() == null) {      // WHERE currency IS NULL: re-running is harmless
                e.setValue("EUR");
                fixed++;
            }
            checkpoint = e.getKey();
        }
        return fixed;
    }

    public static void main(String[] args) {
        for (int id = 1; id <= 10; id++) rows.put(id, id % 3 == 0 ? null : "EUR");

        System.out.println("batch 1 fixed " + runBatch(4) + ", checkpoint=" + checkpoint);
        System.out.println("-- job crashes and restarts from the checkpoint --");
        int batch = 2, fixed;
        while (checkpoint < rows.lastKey()) {
            fixed = runBatch(4);
            System.out.println("batch " + batch++ + " fixed " + fixed + ", checkpoint=" + checkpoint);
        }
        checkpoint = 0;                       // someone re-runs the whole job by mistake
        System.out.println("full re-run fixed " + runBatch(100));
        System.out.println("nulls left: " + rows.values().stream().filter(Objects::isNull).count());
    }
}
```

```output
batch 1 fixed 1, checkpoint=4
-- job crashes and restarts from the checkpoint --
batch 2 fixed 1, checkpoint=8
batch 3 fixed 1, checkpoint=10
full re-run fixed 0
nulls left: 0
```

Rows 3, 6 and 9 were broken. Each batch covers four keys after the checkpoint, so after the simulated crash the job continues from key 4 rather than starting over. The accidental full re-run changes nothing, because the condition only matches rows that are still wrong. In a real database the checkpoint lives in a table, each batch is one short transaction that also updates the checkpoint, and the batch query uses the key range (`WHERE id > :checkpoint ORDER BY id LIMIT 500`) so it can use the primary-key index instead of scanning.

### Repairing derived data and downstream systems

Fixing the source table is often not enough: caches, search indexes, read models and other services hold copies derived from the bad values. Options include emitting correction events through the normal outbox so every consumer updates itself, rebuilding a read model from the source, or — for event-sourced and Kafka-backed systems — **replaying** from an offset or timestamp. Replays re-run consumers over history, so they are only safe with idempotent consumers; resetting a consumer group to the earliest offset without that is a classic way to send every customer their last month of emails again. Run a reconciliation afterwards ([[c12-reconciliation]]) to confirm all copies agree.

## Incident → Postmortem → Prevention {#c12-postmortem-loop}

The **postmortem loop** is the cycle that turns each incident into a lasting improvement: respond to the incident, write a **postmortem** (also called an incident review) that explains what happened and why, agree on **action items** that address the causes, and track those items to completion. Without the loop, the same classes of failure recur; with it, each incident makes the system slightly harder to break.

### During the incident

Effective response separates roles. An **incident commander** coordinates and decides; they usually do not type commands themselves. Responders investigate and act. A communications lead updates stakeholders and customers ([[c14-incident-comms]]). Someone keeps a timestamped log of observations and actions in the incident channel — that log becomes the postmortem's timeline. The priority order is fixed: mitigate user impact first, understand the cause second. Rolling back a suspect deploy is correct even before you know it is the cause, because it is cheap and reversible.

### The postmortem

A postmortem is written soon after the incident, while memory is fresh, and typically contains:

- **Summary and impact**: what users experienced, for how long, how many were affected, and which objectives were breached (for example error-budget consumption against an [[c12-slos|SLO]]).
- **Timeline**: from the triggering change to full resolution, including when it was detected and by what.
- **Causes**: the technical trigger and the conditions that allowed it — why tests did not catch it, why the alert fired late, why the rollback took 20 minutes.
- **What went well and what did not**: including luck ("the on-call engineer happened to know the consumer").
- **Action items**: specific, owned, dated.

### Blameless does not mean causeless

A **blameless** postmortem assumes people acted reasonably given what they knew and the tools they had. "Engineer ran the wrong command" is not a root cause; the questions are why the command was easy to run against production, why nothing asked for confirmation, and why the runbook did not warn against it. Blame makes people hide information, which makes the next postmortem less accurate. Blamelessness is about where to look for fixes — the system, not the person — not about avoiding hard conclusions.

Real incidents rarely have one root cause. The introduction's incident needed a bug, missing test coverage for that message format, a consumer without dead-letter handling, an alert on lag that was set too loose, and a deploy at 2 a.m. without a canary. Each is a place to intervene, and the "five whys" technique is useful only if you allow it to branch.

### Action items that prevent recurrence

Good action items change the system, and are prioritised by how much future harm they prevent:

| Weak action item | Stronger action item |
|---|---|
| "Be more careful with deploys" | Canary stage that compares error rates before full rollout |
| "Remember to check the DLQ" | Alert on dead-letter topic growth, linked to a runbook |
| "Add a test" | Contract test with the producer's schema for every message type |
| "Document the fix" | Script the recovery steps and reference them from the runbook |

Track action items in the normal backlog with owners and due dates, review open items regularly, and look across postmortems for patterns: three incidents caused by schema changes point to a missing schema-compatibility check, not three separate bugs. [[c16-post-incident-telemetry]] covers adding the observability an incident showed you were missing.

```mermaid title="The postmortem loop"
flowchart LR
    A["Detect (alert, SLO burn)"] --> B["Mitigate (rollback, flag, failover)"]
    B --> C["Recover (drain, quarantine, repair)"]
    C --> D["Postmortem (timeline, causes)"]
    D --> E["Action items (owned, dated)"]
    E --> F["Prevention (tests, alerts, automation, runbooks)"]
    F --> A
```

## Worked example: the 02:10 incident end to end

Returning to the introduction, here is how the toolbox fits together.

1. **Detect.** The consumer-lag alert fires at 02:35 ([[c11-consumer-lag-alerting]]). The runbook linked from it shows one partition stuck on a single offset and a crash-looping consumer.
2. **Mitigate.** `kubectl rollout undo` restores the previous consumer version. The old version also fails on the message, so the trigger is the message itself, produced by a new upstream version.
3. **Recover.** The responder enables the dead-letter handler (configured but disabled), the poison message is quarantined, and the partition drains. Consumers are scaled from 3 to 12 — not beyond, because the topic has 12 partitions and extra consumers in a group would sit idle. Idempotent handlers ensure redelivered messages from the crashes do not double-capture payments.
4. **Repair.** A query finds orders written by the buggy version with a null currency between 02:10 and 02:40. A batched, idempotent backfill sets the correct currency from the payment provider's records, and correction events update the reporting store. Reconciliation the next morning shows zero mismatches.
5. **Learn.** The postmortem's action items: a schema-compatibility check between producer and consumer in CI; the DLQ handler on by default; a lower lag alert threshold; and a script for the backfill, added to the runbook.

Every step relied on something built before the incident: idempotency, a DLQ, partitions to scale into, a runbook, audit data to compute the correct values. That is the central lesson of failure recovery.

## Trade-offs and alternatives

| Investment | Buys | Costs |
|---|---|---|
| Multi-AZ replicas, automated failover | Short RTO for infrastructure loss | Running cost, failover testing |
| Multi-region active-passive | Survives a region outage | Doubled infrastructure, replication lag adds to RPO |
| Point-in-time recovery | Undo data corruption | Storage for WAL archives, slow restores of large databases |
| Dead-letter topics | Partitions keep flowing past bad input | Tooling and ownership for the DLQ |
| Runbooks and game days | Faster, safer human response | Ongoing maintenance |
| Postmortem process | Fewer repeat incidents | Engineering time for reviews and action items |

For an internal tool with no strict availability needs, accepting downtime and restoring from a daily backup can be the right choice. For payment, order or identity paths, skipping recovery design is not.

## Common mistakes

- **Restarting to fix an external problem.** A crash loop means the cause is outside the process; read the previous container's logs and recent changes.
- **Retrying permanent errors.** A parse error retried forever blocks the partition. Classify errors; quarantine permanent ones immediately.
- **Treating the DLQ as a bin.** Unmonitored dead letters are silent data loss. Alert on growth and own the replay process.
- **Replaying without idempotency.** Resetting offsets to earliest re-runs every side effect. Make handlers idempotent before any replay.
- **Relative updates in repair scripts.** `amount = amount * 100` re-corrupts on re-run. Use absolute, conditional updates.
- **Untested backups.** The RPO is unknown until a restore succeeds within the RTO.
- **Scaling consumers past the partition count.** Extra consumers in a group get no partitions and do nothing.
- **Postmortems that end in "be careful".** Prefer changes to the system: tests, alerts, guardrails, automation.

## Interview perspective

**"What are RTO and RPO?"** Define them, then show you can use them: an RPO of minutes rules out nightly backups; an RPO of zero needs synchronous replication; an RTO of seconds needs automatic failover.

**"A Kafka consumer is six hours behind after a bug fix. What do you do?"** Confirm the bug is fixed and errors have stopped; check for a stuck partition and quarantine poison messages; make sure processing is idempotent; scale consumers up to the partition count; watch lag drain. Say what you would *not* do — reset offsets blindly — and why.

**"How would you fix a million rows a bug corrupted?"** Stop the writes first, identify the affected set precisely, derive correct values from an authoritative source, run a batched, checkpointed, idempotent job with throttling, verify, then repair downstream copies and reconcile.

**"What makes a good postmortem?"** Blameless, timeline-based, multiple contributing causes, and specific owned action items that change the system. Mention tracking them to completion.

```quiz
Q: A consumer Pod is in CrashLoopBackOff because it throws on the same message after every restart. What is the most effective first step?
- [ ] Increase the container's memory limit
- [ ] Raise the liveness probe's failure threshold
- [x] Quarantine the failing message to a dead-letter topic so the partition can advance
- [ ] Delete the Pod so Kubernetes creates a fresh one
> The failure is in the input, not in the process's memory, so any new process fails identically. Moving the message aside lets the consumer commit past it. Recreating the Pod or relaxing probes only changes how often the same crash happens.
```

```quiz
Q: Which repair statement is safe to run more than once?
- [ ] `UPDATE orders SET total = total * 100 WHERE created_at > '2026-12-01'`
- [x] `UPDATE orders SET currency = 'EUR' WHERE currency IS NULL AND region = 'DE'`
- [ ] `INSERT INTO refunds (order_id, amount) SELECT id, total FROM orders WHERE status = 'FAILED'`
- [ ] `DELETE FROM order_items WHERE id IN (SELECT id FROM order_items LIMIT 1000)`
> The second sets an absolute value only where the row is still wrong, so a re-run matches nothing. The first multiplies again on each run, the third inserts duplicate refunds unless guarded by a unique constraint, and the fourth deletes a different arbitrary thousand rows each time.
```

```quiz
Q: A postmortem concludes "the engineer ran a destructive command against production by mistake." Which action item best follows blameless practice?
- [ ] Require that engineer to take extra training
- [ ] Add "be careful with production commands" to the team handbook
- [x] Add a confirmation step and dry-run mode to the tool, and remove production write access from default credentials
- [ ] Close the postmortem, since the cause is known
> Blameless reviews ask why the system made the mistake easy. Guardrails in the tool and credentials prevent the next person, under the same pressure, from making the same error. Training and reminders depend on memory under stress, which is exactly what failed.
```

## Practice

1. Pick a service you know and write its RTO and RPO. List the mechanisms that would actually meet them and any that are missing.
2. Extend `Quarantine` so a quarantined message also blocks later messages with the same key until it is resolved. What does this cost in throughput?
3. Write a runbook for "database primary failed over" for a Spring Boot service: symptoms, confirmation, mitigation, recovery, and what not to do.
4. Design a backfill that populates a new `orders.customer_country` column from `customers.country` for 50 million rows while the system serves traffic. Include batch size, checkpointing, throttling and verification.
5. Take a real or imagined incident and write three weak and three strong action items for it.

## Quick revision {#quick-revision}

- Recovery order: detect → mitigate → recover → repair → learn.
- RTO: maximum downtime. RPO: maximum data loss window. They choose the mechanisms; untested backups make RPO fiction.
- Restart fixes faults in process memory (deadlock, leak, bad local state); not external causes (config, data, dependencies).
- CrashLoopBackOff: back-off 10 s doubling to a 5-minute cap; means the fault survives restarts — investigate.
- Self-heal: pool reconnects, client metadata refresh, circuit breakers; flag components that cannot heal.
- Poison message: fails every time and blocks a partition; classify permanent vs transient; quarantine permanent at once, transient after bounded retries.
- DLQ records keep the payload plus origin and error headers; alert on growth; replay through idempotent handlers; watch per-key ordering.
- Runbooks: linked from alerts; meaning, confirm, mitigate, recover, escalate, do-not; versioned with the code; exercised in game days.
- Repairs: stop bad writes first; idempotent absolute updates, batches with checkpoints, throttled, verified, reversible; fix downstream copies and reconcile.
- Replays need idempotent consumers; scale consumers only up to the partition count.
- Postmortems: blameless, timeline, multiple contributing causes, owned and dated action items that change the system.

## Key takeaways {#key-takeaways}

- Recovery means returning to correct operation, and it depends almost entirely on things built before the failure: idempotency, dead-letter handling, backups, audit data and runbooks.
- A restart only helps when the fault lives in the process's memory; repeated restarts are a signal to look elsewhere.
- Poison messages must be classified and quarantined so one bad record cannot stall a partition, and the quarantine must be monitored and drained.
- Bulk data repair is production code: idempotent, resumable, throttled, verified and followed by reconciliation of every downstream copy.
- The postmortem loop, done blamelessly with real action items, is what stops the same incident from happening again.
