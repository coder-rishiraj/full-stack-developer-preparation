---
summary: Design a distributed job scheduler that holds about ten million one-shot and recurring jobs, starts up to 50,000 runs a second at the top of the hour, fires each run within a minute of its time, and keeps going when scheduler nodes and workers die. The lesson covers requirements, estimates, API, data model and architecture, then goes deep on the scheduling index and timing wheels, on leases, ownership and failover, and on retries, deduplication and misfires, with runnable simulations of each.
difficulty: advanced
minutes: 105
objectives:
  - Gather requirements for a distributed scheduler and estimate its run rate, write load, worker concurrency and storage from stated assumptions
  - Compare database polling, sorted sets, timing wheels and delay queues as the index of due jobs, and explain how a hashed or hierarchical timing wheel fires timers cheaply
  - Design shard ownership and run claiming with leases, heartbeats and fencing tokens, and trace what happens when a scheduler or worker pauses or dies
  - Apply retry policies, deduplication keys, overlap rules and misfire policies so that at-least-once execution stays safe
  - Present the design in a 45-minute interview, including the midnight spike and failure walkthroughs
---

## Introduction

Software is full of work that must happen later or happen again: send a reminder email in one hour, cancel an unpaid order after 30 minutes, generate every tenant's invoice on the first of the month, refresh a search index every ten minutes, retry a failed webhook in five minutes. On one server, the classic answer is **cron**, the Unix daemon that reads a table of schedules and starts commands at the listed times. Cron breaks as soon as the work matters: if that one server is down at 00:00 the nightly job does not run, if you put cron on every server the job runs once per server, nobody can see which runs succeeded, and a crontab file cannot hold the ten million "remind this user at 14:05" timers a product creates.

A **distributed job scheduler** is the shared service that takes "run this job at this time" or "run this job on this schedule" from any team, stores it durably, starts each run close to its due time on a pool of workers, retries failures, and records what happened. It must keep firing when any single machine dies, and it must not fire the same run twice in a way that hurts anyone.

An everyday picture: a hospital's medication round. Each patient has a chart saying which dose is due when, some once ("antibiotic at 14:00"), some recurring ("insulin before every meal"). A charge nurse owns each ward and looks at what is due in the next few minutes; nurses carry out the doses and sign the chart. If a nurse is called away mid-round, someone else must pick up her patients, but must check the chart first so nobody gets a double dose. The analogy fits ownership, due lists and signing off. It breaks on scale and on one point that matters a great deal: in a computer system the nurse who was "called away" may come back minutes later, unaware that she was replaced, and try to give the dose anyway. Much of this lesson is about stopping that.

This lesson follows the fixed D10 structure: requirements, estimates, API, data model, high-level design, then deep dives on the three hardest parts, which are the three nested concepts: the scheduling index and timing wheels, leases and failover, and retries, deduplication and misfires.

## Before you start

- [[d5-queues]] and [[d5-ack-visibility-dlq]] explain message queues, acknowledgements, visibility timeouts and dead-letter queues; the scheduler hands due runs to workers through queues.
- [[d4-delivery-semantics]] and [[d4-idempotency]] explain at-least-once delivery and why every job handler must tolerate a second run.
- [[d4-leader-election]], [[d6-heartbeats-leases]] and [[d4-split-brain-fencing]] cover the coordination ideas the ownership design relies on.
- [[d7-retry-strategies]] covers exponential backoff and jitter.
- [[d4-distributed-time]] explains why clocks on different machines disagree, which matters for "run at 12:00".
- [[d4-consistent-hashing]] and [[d4-partitioning]] explain how jobs are spread across shards.
- [[d8-qps]] and [[d4-throughput-concurrency]] give the estimation tools (requests per second and Little's law).

## Requirements

### Functional requirements

1. **One-shot jobs**: run job type `T` with payload `P` at time `t` ("send reminder at 2026-08-17T12:00Z"), or after a delay.
2. **Recurring jobs**: run on a cron expression or fixed interval, in a named time zone ("09:00 Europe/Berlin every weekday").
3. **Manage jobs**: cancel, pause, resume, reschedule, and update payload or schedule.
4. **Retries** with a per-job policy: maximum attempts, backoff, total deadline; exhausted runs go to a **dead-letter queue (DLQ)** that operators can inspect and replay.
5. **Status and history**: each run's state (scheduled, running, succeeded, failed, dead-lettered), attempts, timings and error.
6. **Overlap and misfire rules** for recurring jobs: what to do if the previous run is still going, and what to do with fire times that were missed while the system was down.

Out of scope unless the interviewer asks: dependency graphs between jobs (directed acyclic graph (DAG) workflows), running arbitrary user code (we call registered handlers), and sub-second precision.

### Non-functional requirements

| Requirement | Target | Why |
|---|---|---|
| Timeliness | 99.9% of runs start within 60 s of their due time; most within a few seconds | Reminders and timeouts lose value when late |
| Durability | An accepted job is never lost | A missed invoice run or order-timeout job is a real business failure |
| Execution guarantee | At-least-once; duplicates rare and harmless because handlers are idempotent | Exactly-once execution of side effects is not achievable across failures |
| Scale | 10 million active jobs, 50,000 run starts per second at peak | Top-of-hour and midnight schedules bunch up |
| Availability | No single scheduler or worker failure stops firing; failover within about 30 s | Each lost second of firing becomes a backlog |
| Isolation | A slow or failing job type does not delay the others | One team's broken job must not starve everyone |
| Visibility | Lag, success rate and DLQ depth per job type | Operators must see trouble before users do |

The word **lag** recurs throughout: it is how late a run starts, `actual start time − scheduled time`. It is the scheduler's main health signal.

## Scale estimates

Assumptions (state them, then let the interviewer change them):

- 10 million active job definitions: about 8 million pending one-shot jobs (reminders, timeouts) and 2 million recurring schedules.
- 400 million run executions per day in total.
- Traffic bunches at the top of each hour and at midnight UTC; peak is about 10× the average.
- 99.9% of runs are short (median 2 s, mostly calls to other services); 0.1% are long batch jobs averaging 10 minutes.
- A job definition row is about 1 KB with indexes; a run-history row about 300 bytes; history is kept 30 days hot.

**Run rate.** 400 × 10⁶ / 86,400 ≈ **4,630 runs per second** on average; at 10× the peak is about **46,000 per second**, so plan for 50,000.

**Write load on the job store.** Each run writes at least twice: insert the run record and move the job's `next_fire_at` (or mark a one-shot job done), then update the run on completion. Call it three writes per run: about 14,000 writes per second on average and 150,000 at peak. A single relational primary handles a few thousand to a few tens of thousands of small writes per second depending on hardware, so the job store must be **sharded**: with 32 shards, peak is under 5,000 writes per second each.

**Definition storage.** 10 million × 1 KB = 10 GB. Small; storage is not the constraint, write rate is.

**Run history.** 400 million × 300 B = 120 GB per day; 30 days ≈ **3.6 TB**, before replication. Partition the history by day and drop whole partitions, rather than deleting rows.

**Worker concurrency.** Little's law says the number of jobs in progress equals arrival rate × time each spends in the system. Short jobs at peak: 50,000 × 2 s = **100,000 concurrent runs**. If one worker process runs 100 I/O-bound jobs at a time, that is 1,000 processes at peak and about 4,630 × 2 / 100 ≈ 93 on average, which is why workers autoscale. Long jobs: 0.1% × 4,630 ≈ 4.6 per second × 600 s ≈ **2,800 concurrent** long runs. They are few in count but each holds a slot for ten minutes, so they get their own pool; mixed into the short pool, a burst of them would occupy slots that thousands of short jobs need.

**In-memory look-ahead.** If each scheduler keeps the next 5 minutes of due jobs in memory: at peak, 50,000 × 300 s = 15 million entries across the cluster, at about 100 bytes each ≈ 1.5 GB in total, or under 50 MB per scheduler with 32 of them. Cheap.

**The midnight spike.** If 1 million recurring jobs are written as `0 0 * * *`, all of them fall due in the same second. Dispatching them takes 20 s at the full 50,000 per second, and the downstream services they call get hit all at once. Spreading them with a per-job offset across 10 minutes gives 1,000,000 / 600 ≈ 1,700 per second, which is well under the steady average. This one number usually decides whether a design survives midnight.

```quiz
Q: A scheduler starts 20,000 runs per second at peak. Runs take 3 s on average and each worker process handles 50 concurrent runs. Roughly how many worker processes are needed at peak, before headroom?
- [ ] 400
- [x] 1,200
- [ ] 6,667
- [ ] 60,000
> Little's law: concurrent runs = 20,000 per second × 3 s = 60,000. At 50 per process, 60,000 / 50 = 1,200 processes. 400 forgets the 3-second duration (20,000 / 50). 60,000 is the number of concurrent runs, not processes. 6,667 divides rate by duration instead of multiplying. Add headroom (say 30%) on top for bursts and slow downstreams.
```

## API

Clients talk to the scheduler over HTTP; workers talk to it through a queue and a small run protocol.

```http title="Client API"
POST /v1/jobs
Idempotency-Key: order-981-timeout
{ "type": "cancel_unpaid_order", "run_at": "2026-08-17T12:30:00Z",
  "payload": { "order_id": 981 },
  "retry": { "max_attempts": 5, "base_delay_s": 2, "max_delay_s": 300, "deadline_s": 3600 } }
-> 201 { "job_id": "j_7Kq2", "next_fire_at": "2026-08-17T12:30:00Z" }

POST /v1/schedules
{ "type": "daily_report", "cron": "0 9 * * 1-5", "timezone": "Europe/Berlin",
  "overlap": "forbid", "misfire": "fire_once", "jitter_s": 300, "payload": {} }
-> 201 { "job_id": "j_9Lm1", "next_fire_at": "2026-08-18T07:02:41Z" }

GET    /v1/jobs/{job_id}                 definition and next fire time
PATCH  /v1/jobs/{job_id}                 pause, resume, change schedule or payload
DELETE /v1/jobs/{job_id}                 cancel
GET    /v1/jobs/{job_id}/runs?cursor=…   run history, newest first
POST   /v1/runs/{run_id}/retry           replay a failed or dead-lettered run
```

Three API decisions carry weight later. The `Idempotency-Key` header makes job creation safe to retry: if the order service times out and posts again, it gets the same `j_7Kq2` back rather than a second timeout job ([[d6-idempotency]]). The schedule carries a **time zone**, because "09:00 every weekday" means different instants in winter and summer, and a **jitter** window that the scheduler uses to spread fire times. And the response returns the computed `next_fire_at`, which is UTC: in the example, 09:00 Berlin summer time is 07:00 UTC, plus a jitter of 2 minutes 41 s chosen once for this job.

The worker side is a protocol rather than a public API:

```http title="Worker protocol"
(queue message)  { "run_id": "j_7Kq2@2026-08-17T12:30:00Z", "job_id": "j_7Kq2", "type": "...",
                   "payload": {...}, "attempt": 1 }
POST /internal/runs/{run_id}/claim       -> { "lease_token": 17, "lease_expires_at": "...+60s" }
POST /internal/runs/{run_id}/heartbeat   { "lease_token": 17 } -> extends the lease
POST /internal/runs/{run_id}/complete    { "lease_token": 17, "status": "succeeded" | "failed",
                                           "error": "...", "retryable": true }
```

The **run id** is the job id plus the scheduled fire time. That is deliberate: there can only ever be one run for "job j_7Kq2 at 12:30", however many times something tries to create it. The deep dive on deduplication builds on this.

## Data model

```mermaid title="Scheduler data model"
erDiagram
  JOB ||--o{ RUN : "fires"
  RUN ||--o{ ATTEMPT : "tries"
  SHARD_LEASE ||--o{ JOB : "owns shard of"
  JOB {
    string job_id PK
    int shard_id
    string type
    string schedule_kind
    string cron_expr
    string timezone
    timestamp next_fire_at
    string payload_ref
    string status
    int version
  }
  RUN {
    string run_id PK
    string job_id FK
    timestamp scheduled_for
    string state
    int attempt
    int lease_token
    timestamp lease_expires_at
  }
  ATTEMPT {
    string run_id FK
    int attempt
    string worker_id
    timestamp started_at
    timestamp finished_at
    string outcome
  }
  SHARD_LEASE {
    int shard_id PK
    string owner
    int token
    timestamp expires_at
  }
```

Notice that the job (what to run and when next) and the run (one firing of it) are separate. The job row is small and hot: it is read every time it fires and updated to the next fire time. Run rows are append-mostly history, partitioned by day. `RUN` has a unique key on `(job_id, scheduled_for)`, written as the run id, so a second attempt to create the same firing fails instead of creating a duplicate.

**Storage choices.** Job definitions go in a sharded relational database (or a strongly consistent key-value store) because creating and firing need conditional updates: "set `next_fire_at` to 13:00 only if it is still 12:00 and my lease token is still 17". The key index is `(shard_id, next_fire_at)` restricted to active jobs, which answers "what is due in my shard in the next five minutes" as a range scan. Large payloads go in object storage, and the row keeps a reference (`payload_ref`), so the hot table stays small. Shard leases live in a coordination service such as etcd or ZooKeeper, which provides consensus-backed leases. Secrets never go into payloads; a payload refers to a secret by name and the worker fetches it from a vault at run time.

## High-level design

```mermaid title="Distributed job scheduler"
flowchart LR
  C[Client services] --> API[Job API]
  API --> DB[("Job store, sharded by job_id")]
  CO[("Coordinator: etcd")] -.->|"shard leases"| S1["Scheduler node: shards 0-7"]
  CO -.-> S2["Scheduler node: shards 8-15"]
  DB --> S1
  DB --> S2
  S1 --> Q1[["Queue: short jobs"]]
  S2 --> Q1
  S1 --> Q2[["Queue: long jobs"]]
  Q1 --> W1[Short-job workers]
  Q2 --> W2[Long-job workers]
  W1 --> DB
  W2 --> DB
  W1 --> DLQ[["Dead-letter queue"]]
```

What to notice: the API and workers are stateless and scale freely; the only component with ownership is the scheduler tier, and ownership is per shard through leases held in the coordinator, so any scheduler node can take over any shard. Firing (deciding a run is due) is separated from executing (running the handler), with a queue between them so that a burst of due runs becomes a queue backlog instead of overloaded workers.

### Walking one job through the system

1. **Create.** The order service posts a one-shot job for 12:30. The API checks the idempotency key, picks the shard (`hash(job_id) mod 32`), and inserts the row with `next_fire_at = 12:30`. If 12:30 is inside the look-ahead window of the shard's owner, the API also nudges that scheduler node so it loads the job now rather than on its next refresh.
2. **Load.** Every few seconds, each scheduler node runs a range query per owned shard: active jobs with `next_fire_at` before now + 5 minutes that it has not loaded yet. It puts them into an in-memory **timing wheel** (deep dive 1).
3. **Fire.** When the wheel reaches 12:30, the node runs one transaction on the shard: insert run `j_7Kq2@12:30` (ignored if it exists), set the job's `next_fire_at` to the next fire time (or mark a one-shot job done), and write an outbox row for the queue message, all conditioned on the node's current shard lease token (deep dive 2).
4. **Dispatch.** A relay publishes the outbox row to the right queue: short or long pool, and per job type for isolation ([[d4-outbox-cdc]]). Writing the message into the database in the same transaction, then publishing, avoids the gap where a run was recorded but its message was never sent.
5. **Execute.** A worker receives the message, claims the run (a run lease with a token), heartbeats while running, and calls the registered handler with the run id as its idempotency key.
6. **Complete.** On success, the worker marks the run succeeded (only if its lease token still matches) and acknowledges the queue message. On failure, it reports `retryable` or not; the scheduler computes a backoff and puts the run back into the due index with a later time, or moves it to the DLQ (deep dive 3).

### Why each component exists

| Component | Why it exists |
|---|---|
| Job API | Validation, idempotent creation, authentication and per-tenant quotas in one place |
| Sharded job store | Durable source of truth and the due index; sharded for write rate, not size |
| Coordinator (etcd or ZooKeeper) | Gives each shard exactly one current owner, with leases and monotonically increasing tokens |
| Scheduler nodes | Turn "due at 12:30" into a run at 12:30 with little lag, using an in-memory index of the near future |
| Outbox relay and queues | Decouple firing from execution; absorb bursts; separate pools by type and duration |
| Workers | Stateless execution of registered handlers, scaled by queue depth and lag |
| DLQ and admin UI | Somewhere for runs that keep failing, with inspection and replay |
| Metrics | Lag, success rate, DLQ depth and age, per job type and shard |

### How the design evolves

It helps to say in an interview that most companies reach this design in stages. Stage one is cron on a single server: simple, but a single point of failure with no history. Stage two is a jobs table in one database, with workers polling `SELECT ... FOR UPDATE SKIP LOCKED` (shown in deep dive 1): durable and visible, good to a few hundred or a few thousand runs per second, then the polling load and the single primary limit it. Stage three adds sharding, leased scheduler nodes with in-memory timing wheels, and queues between firing and execution: the design in this lesson. Stage four adds multi-region operation and a workflow engine (Temporal, Cadence, Airflow) for multi-step jobs with dependencies.

## Scheduling index and timing wheel {#d10-scheduler-timing-wheel}

A **scheduling index** is the data structure that answers one question, over and over: "which jobs are due now?" Everything about the scheduler's timeliness and cost depends on how cheaply it answers that. A **timing wheel** is one such structure: a circular array of time slots, where each slot holds the timers that expire in that slot, and a cursor advances one slot per tick. Adding a timer and firing due timers both take constant time per timer, however many million timers are waiting.

### The naive approaches and why they hurt

The first idea is to scan everything: every second, read all job rows and check `next_fire_at <= now`. With 10 million rows that is 10 million comparisons a second, nearly all of them on jobs due days from now. The fix is an index sorted by due time, so the question becomes a range scan from the start of the index to "now". In a database:

```sql title="Due-index polling in PostgreSQL (unrun fragment)"
-- Index: CREATE INDEX jobs_due ON jobs (shard_id, next_fire_at) WHERE status = 'active';
-- Several pollers can run this at once: SKIP LOCKED makes each skip rows that
-- another transaction has already locked, instead of waiting for them.
BEGIN;
SELECT job_id, type, payload_ref, next_fire_at
FROM jobs
WHERE shard_id = 7 AND status = 'active' AND next_fire_at <= now()
ORDER BY next_fire_at
LIMIT 500
FOR UPDATE SKIP LOCKED;
-- insert runs, advance next_fire_at, write outbox rows, then:
COMMIT;
```

This fragment was not run (no PostgreSQL was available when the lesson was written). `FOR UPDATE SKIP LOCKED` exists since PostgreSQL 9.5 and is the standard way to let many pollers share one table without blocking each other or taking the same row. It is a good design up to a point. Its weaknesses are the polling interval (poll every 10 s and a job can be 10 s late; poll every 100 ms and an idle system still runs ten queries a second per poller per shard) and the write rate of a single primary per shard.

The second idea is an in-memory sorted set. Redis sorted sets keep members ordered by a numeric score, so the score can be the due time in milliseconds:

```text title="Redis sorted set as a due index (unrun fragment)"
ZADD due:7 1786969800000 j_7Kq2            # add, score = due time in ms
ZRANGEBYSCORE due:7 -inf 1786969800000 LIMIT 0 500   # what is due now
ZREM due:7 j_7Kq2                          # returns 1 only for the caller that removed it
```

Adding and removing cost O(log n); reading due items costs O(log n + k) for k items. `ZREM` returning 1 to exactly one caller gives a simple claim, though in practice the read and remove are done together in a Lua script so they are atomic. A sorted set is fast, but it is memory-resident and its durability depends on Redis persistence settings, so it usually serves as a cache of the near future in front of a durable store, not as the only copy.

The third idea is a **delay queue**: a message queue that hides each message until its delay passes. Amazon SQS supports per-message delays up to 15 minutes, and RabbitMQ has a delayed-message plugin; Apache Kafka has no per-message delay at all (consumers must hold messages back themselves, for example in topics per delay level). Delay queues are fine for retries a few minutes out; they do not fit "remind me in three weeks", cannot be cancelled or listed easily, and hide future work where operators cannot see it.

### How a timing wheel works

Picture a clock face with 8 positions, each worth one second, and a hand that moves one position per tick. A timer due in 3 seconds goes into the position 3 ahead of the hand. When the hand reaches a position, every timer there fires. Adding is one array index calculation; firing looks at one position only. A timer further away than one lap (more than 8 seconds here) still goes into a position, with a **round count**: the number of full laps it must still wait. When the hand passes, timers with rounds left are decremented and stay. This is a **hashed timing wheel**, from George Varghese and Tony Lauck's 1987 paper on timer data structures.

```js title="timing-wheel.js"
// A hashed timing wheel: 8 slots, one tick per second. A timer that is further away than
// one lap stores how many full laps ("rounds") it must still wait.
class TimingWheel {
  constructor(slots) {
    this.slots = Array.from({ length: slots }, () => []);
    this.cursor = 0;            // slot that the next tick will process
    this.now = 0;               // ticks processed so far
  }
  schedule(name, delay) {       // delay in ticks, at least 1
    const slot = (this.cursor + delay - 1) % this.slots.length;
    const rounds = Math.floor((delay - 1) / this.slots.length);
    this.slots[slot].push({ name, rounds });
    return { slot, rounds };
  }
  tick() {                      // O(entries in one slot), not O(all timers)
    this.now++;
    const bucket = this.slots[this.cursor];
    const due = [], keep = [];
    for (const t of bucket) (t.rounds === 0 ? due : keep).push(t);
    for (const t of keep) t.rounds--;
    this.slots[this.cursor] = keep;
    this.cursor = (this.cursor + 1) % this.slots.length;
    return { due: due.map((t) => t.name), scanned: bucket.length };
  }
}

const wheel = new TimingWheel(8);
for (const [name, delay] of [['email', 3], ['report', 10], ['cleanup', 17],
                             ['retry', 5], ['sms', 3], ['digest', 8]]) {
  const { slot, rounds } = wheel.schedule(name, delay);
  console.log(`schedule ${name.padEnd(7)} in ${String(delay).padStart(2)}s -> slot ${slot}, rounds ${rounds}`);
}
let scannedTotal = 0;
for (let i = 0; i < 18; i++) {
  const { due, scanned } = wheel.tick();
  scannedTotal += scanned;
  if (due.length) console.log(`t=${wheel.now}s fire ${due.join(', ')} (scanned ${scanned})`);
}
console.log(`18 ticks scanned ${scannedTotal} entries in total`);
```

```output
schedule email   in  3s -> slot 2, rounds 0
schedule report  in 10s -> slot 1, rounds 1
schedule cleanup in 17s -> slot 0, rounds 2
schedule retry   in  5s -> slot 4, rounds 0
schedule sms     in  3s -> slot 2, rounds 0
schedule digest  in  8s -> slot 7, rounds 0
t=3s fire email, sms (scanned 2)
t=5s fire retry (scanned 1)
t=8s fire digest (scanned 1)
t=10s fire report (scanned 1)
t=17s fire cleanup (scanned 1)
18 ticks scanned 9 entries in total
```

Walk through it. The first tick processes slot 0 (the cursor starts there and each tick is "the second that just ended"), so a delay of `d` ticks lands in slot `(cursor + d − 1) mod 8`. `email` and `sms` share slot 2 and fire together at t=3. `report` (10 s) lands in slot 1 with one round: at t=2 the cursor passes slot 1, sees `rounds 1`, decrements it, and keeps the timer; at t=10 the cursor comes round again and it fires. `cleanup` waits two full laps in slot 0 and fires at t=17. Over 18 ticks the wheel looked at 9 entries in total, while a "check every timer every tick" design would have looked at up to 6 × 18 = 108. With millions of timers that ratio is the whole point.

The cost of rounds is that a slot holding many far-future timers gets scanned every lap. A **hierarchical timing wheel** fixes that with wheels of growing granularity, like a clock's seconds, minutes and hours hands: a timer three hours away sits in the hours wheel; when its hour comes up, it is moved down into the minutes wheel, then into the seconds wheel, and fires from there. Each timer is moved at most once per level, and no slot is crowded with timers that are not close. Apache Kafka's broker uses a hierarchical timing wheel to expire delayed requests (its "purgatory"), Netty's `HashedWheelTimer` is a hashed wheel (by default 512 slots with 100 ms ticks), and the Linux kernel's timer subsystem is a wheel too.

Two properties to state precisely. **Precision is the tick**: a wheel with 1 s ticks fires a timer up to 1 s late, never early, and a coarser tick means less work. For a scheduler whose target is "within 60 s", a tick of 1 s is plenty. **The wheel is in memory**: it loses everything on a crash. That is why the wheel never holds the truth.

### The two-tier design: durable index plus in-memory wheel

The scheduler combines the two approaches. The durable store keeps every job and its `next_fire_at`, indexed by `(shard_id, next_fire_at)`. Each scheduler node, for each shard it owns, loads the **look-ahead window** (the next 5 minutes, say) into a timing wheel, then refreshes every few seconds to pick up new jobs. The wheel fires on time with constant work per timer; the store guarantees that a crashed node loses nothing, because the next owner reloads the same window from the store.

```mermaid title="Two-tier scheduling index"
flowchart LR
  DB[("Job store: index on shard_id, next_fire_at")] -->|"every 5 s: due before now + 5 min"| L[Loader]
  API[Job API] -->|"nudge: new job due soon"| L
  L --> W["Timing wheel: 1 s ticks"]
  W -->|"tick: due timers"| F["Fire transaction"]
  F --> DB
```

The loop to notice is that firing writes back to the same store: the fire transaction moves `next_fire_at` forward, so a reload never picks up a fired run again. Some details make this correct:

- **Loading is idempotent.** The loader tracks which job ids (and fire times) are already in the wheel, so a refresh that overlaps the previous one does not double-insert.
- **Changes after loading.** A job cancelled or rescheduled after it was loaded is still in the wheel. The fire transaction checks the row (`status = 'active' AND next_fire_at = :expected`) and does nothing if it changed. The wheel can be stale; the store decides.
- **Very near jobs.** A job created for "in 2 seconds" would wait for the next refresh. The API's nudge (a message to the shard owner) inserts it straight away; the refresh is the safety net if the nudge is lost.
- **Catching up.** After a failover, the new owner's first query returns everything overdue as well; those go straight to firing, oldest first, subject to the misfire policy.

### Spreading the midnight spike

A wheel fires 1 million timers in the 00:00 slot as fast as the node can process them, and that is exactly the problem: the queue and downstream services see a wall of work. Three defences work together. **Jitter at creation**: for schedules where the exact second does not matter (the daily report), pick a random offset within a window once, when the schedule is created, and add it to every fire time. Choosing it once makes the job fire at the same offset every day, which is predictable for its owner. **Dispatch rate limits** per job type, so that even a spike is fed to workers at a rate the downstream can take. **Priority** between queues, so that a timeout that a user is waiting on is not stuck behind a million reports.

### Choosing the index

| Option | Fire latency | Durability | Cost and complexity | Failure behaviour | Choose this when |
|---|---|---|---|---|---|
| DB polling with `SKIP LOCKED` | Poll interval (seconds) | Durable | Simplest; DB load grows with poll rate | A dead poller loses nothing | Up to a few thousand runs per second; you already run Postgres |
| Redis sorted set | Milliseconds | Depends on persistence; usually a cache | Moderate; memory for every timer | Failover can lose recent writes unless rebuilt from the store | Near-future window in front of a durable store |
| Delay queue | Delay granularity | Durable | Low; limited delays (SQS: 15 min) | Hard to cancel or inspect | Short retry delays |
| In-memory timing wheel over a durable store | Tick (1 s) | Durable via the store | Highest; needs ownership and reload logic | Reload window on failover | Millions of timers, high fire rates, tight lag targets |

```quiz
Q: A hashed timing wheel has 60 slots of 1 s each, and the cursor will process slot 10 on its next tick. A timer is scheduled with a delay of 130 s. Where does it go?
- [ ] Slot 10, rounds 2
- [x] Slot 19, rounds 2
- [ ] Slot 20, rounds 1
- [ ] Slot 19, rounds 1
> Using the rule from the lesson's wheel, slot = (cursor + delay − 1) mod 60 = (10 + 129) mod 60 = 139 mod 60 = 19, and rounds = floor((delay − 1) / 60) = floor(129 / 60) = 2. Check: the cursor reaches slot 19 after 10 ticks, then again after 70 and 130; the timer is skipped twice (rounds 2, then 1) and fires on the third visit, at tick 130. "Rounds 1" would fire it at tick 70, a minute early.
```

## Leases, ownership and failover {#d10-scheduler-leases}

A **lease** is a lock with an expiry time: the holder may act as owner until the lease expires, and must keep renewing it (by heartbeats) to stay owner. If the holder crashes, it stops renewing, the lease lapses, and someone else can take over without anyone having to detect the crash directly. The scheduler uses leases twice: a **shard lease** decides which scheduler node fires jobs for each shard, and a **run lease** decides which worker is executing each run. Leases alone cannot prevent two owners acting at once, which is why they are paired with **fencing tokens**, numbers that increase with every new lease so that stale owners can be recognised and refused.

### Why plain locks and plain timeouts are not enough

Suppose two scheduler nodes both fire shard 7. Every job in it runs twice. The obvious fix is a lock in the coordinator: "only the holder of `shard-7` fires". A plain lock without expiry fails when its holder crashes, since the lock is then held forever. A lock with expiry (a lease) fixes that, but creates the opposite problem: the holder may not have crashed. It may be in a long garbage collection pause, its virtual machine may be suspended, or its network may be cut off from the coordinator while it can still reach the database. When it wakes, its lease has expired and another node owns the shard, but the paused node does not know that; from its point of view no time has passed since it last checked. It carries on with what it was doing.

There is no way to rule this out with timing alone: a process can be paused between checking "is my lease still valid?" and the very next instruction. So the *resource being protected* has to reject the stale owner.

### Fencing tokens

Every time the coordinator grants a lease, it hands out a token one higher than the last one for that shard. etcd's revision numbers and ZooKeeper's zxid can serve this purpose. The owner attaches its token to every write it makes to the job store, and the store refuses any write carrying a token lower than the highest it has seen for that shard. A paused node with token 1 that wakes after node B got token 2 is refused at the store, however confident it is.

The simulation below runs a virtual clock. Scheduler A holds shard 7's lease, renews it once, then stalls mid-firing; the lease lapses, B takes over and records the 12:00 run; then A wakes and finishes its own write.

```js title="lease-fencing.js"
// Shard ownership with a lease and a fencing token, on a virtual clock (seconds).
// Scheduler A owns shard 7, then stalls (a long GC pause). Its lease expires, B takes
// over and fires the 12:00 run. A wakes up still believing it is the owner.
function simulate(useFencing) {
  const coordinator = { owner: null, expiresAt: -1, token: 0 };
  const store = { highestToken: 0, runs: [] };          // the job store
  const log = [];

  function acquire(node, now, ttl) {
    if (coordinator.owner && now < coordinator.expiresAt) return null;
    coordinator.owner = node;
    coordinator.expiresAt = now + ttl;
    coordinator.token++;
    log.push(`t=${now} ${node} acquires lease, token ${coordinator.token}, expires t=${now + ttl}`);
    return coordinator.token;
  }
  function renew(node, now, ttl) {
    if (coordinator.owner !== node || now >= coordinator.expiresAt) return false;
    coordinator.expiresAt = now + ttl;
    log.push(`t=${now} ${node} renews lease, expires t=${now + ttl}`);
    return true;
  }
  function recordRun(node, token, runId, now) {
    if (useFencing && token < store.highestToken) {
      log.push(`t=${now} ${node} write ${runId} with token ${token}: REJECTED (seen ${store.highestToken})`);
      return;
    }
    store.highestToken = Math.max(store.highestToken, token);
    store.runs.push(runId);
    log.push(`t=${now} ${node} write ${runId} with token ${token}: accepted`);
  }

  const TTL = 10;
  const tokenA = acquire('A', 0, TTL);
  renew('A', 4, TTL);                       // heartbeat: lease now ends at t=14
  // A starts firing the 12:00 run at t=5, reads the due job, then pauses until t=30.
  const tokenB = acquire('B', 14, TTL);   // A sent no heartbeat, so the lease lapsed
  recordRun('B', tokenB, 'job-42@12:00', 16);
  recordRun('A', tokenA, 'job-42@12:00', 30); // A resumes and finishes what it started
  log.push(`runs recorded: ${store.runs.length}`);
  return log;
}
console.log('without fencing:');
for (const line of simulate(false)) console.log('  ' + line);
console.log('with fencing tokens:');
for (const line of simulate(true)) console.log('  ' + line);
```

```output
without fencing:
  t=0 A acquires lease, token 1, expires t=10
  t=4 A renews lease, expires t=14
  t=14 B acquires lease, token 2, expires t=24
  t=16 B write job-42@12:00 with token 2: accepted
  t=30 A write job-42@12:00 with token 1: accepted
  runs recorded: 2
with fencing tokens:
  t=0 A acquires lease, token 1, expires t=10
  t=4 A renews lease, expires t=14
  t=14 B acquires lease, token 2, expires t=24
  t=16 B write job-42@12:00 with token 2: accepted
  t=30 A write job-42@12:00 with token 1: REJECTED (seen 2)
  runs recorded: 1
```

Both runs are identical up to t=16; the only difference is the store's check. Without it, A's late write creates a second run of the 12:00 job. With it, the store has seen token 2, so A's token 1 is refused, and A should treat that refusal as "I am no longer the owner": drop its wheel and stop. In a relational store the check is part of the fire transaction: the shard has a row holding the highest token seen, and the transaction does `UPDATE shard_fence SET token = :mine WHERE shard_id = 7 AND token <= :mine`, aborting if no row was updated. In this design a second, independent defence also applies: the run id `job-42@12:00` is a unique key, so even without fencing, A's insert of the same run would collide. Fencing matters most for the writes that are not naturally unique, such as moving `next_fire_at`, writing retries or changing state.

### Choosing lease durations

The **lease time-to-live (TTL)** trades failover speed against false failovers. With a 10 s TTL and heartbeats every 3 s, a dead node's shards are taken over within about 10 to 13 s; but a 10 s garbage collection pause or a brief network blip also causes a takeover. With a 60 s TTL, false takeovers are rare but a real crash means up to a minute without firing for those shards, which uses most of a 60 s lag budget before catch-up even starts. Values between 10 and 30 s with heartbeats at a third of the TTL are common.

Clocks matter here. The coordinator measures the TTL on its own clock; the holder can only measure elapsed time on its own clock. A lease holder should use a **monotonic clock** (one that never jumps backwards when the wall clock is corrected) and should consider itself expired somewhat *before* the TTL runs out, to leave a margin for clock rate differences and message delays. Fencing covers what the margin cannot.

### Run leases: the same idea for workers

A worker that claims a run takes a run lease: a conditional update that moves the run from `queued` to `running`, sets `lease_expires_at = now + 60 s`, and increments `lease_token`. While the handler runs, the worker heartbeats every 20 s to extend the lease. If the worker dies, the lease expires; a **reaper** in the scheduler finds runs whose lease has expired and puts them back in the due index for another attempt. The queue's own visibility timeout ([[d5-ack-visibility-dlq]]) does the same thing at the message level; the run lease adds a token, so a worker that was presumed dead but was only slow cannot mark the run succeeded or failed after another worker took it.

The run lease cannot stop the side effect the slow worker already caused. If the handler sent an email before stalling, the second worker will send it again unless the handler is idempotent. **Leases decide who is allowed to record results; idempotent handlers decide whether doing the work twice is harmless.** Both are needed.

Long jobs need heartbeats rather than long TTLs. A 10-minute report with a fixed 15-minute lease takes 15 minutes to recover when its worker dies at minute 1. A 60 s lease renewed every 20 s recovers in about a minute, whatever the job's length.

### Failover and rebalancing

```mermaid title="A scheduler node dies"
sequenceDiagram
  participant A as Scheduler A
  participant E as etcd
  participant B as Scheduler B
  participant DB as Job store
  A->>E: heartbeat (lease shard 7, token 41)
  Note over A: crashes at 12:00:03
  E-->>E: lease expires at 12:00:15
  B->>E: acquire shard 7
  E-->>B: granted, token 42
  B->>DB: load shard 7 due before 12:05:15, including overdue
  B->>DB: fire overdue runs with token 42
  Note over B: lag for shard 7 peaked near 15 s, then catches up
```

What to notice: the gap between the crash and the takeover is the lease TTL, and the new owner's first load includes everything that became due during the gap, so nothing is lost; it is only late.

Shards are assigned to nodes either by the nodes racing for leases (each node tries to hold about `shards / nodes` of them) or by a small assignment service that writes the desired assignment into the coordinator and lets each node acquire what it is assigned. Using many more shards than nodes (say 256 shards for 16 nodes) makes rebalancing smooth: when a node joins or leaves, a few shards move, not half of them. Graceful handoff during deploys avoids lag entirely: the old owner stops firing, releases the lease explicitly (rather than waiting for expiry), and the new owner acquires it at once.

**Split brain** is the name for two nodes acting as owner at the same time. With leases and fencing it can happen briefly (both believe they own shard 7), but only one can *write*. Without fencing, the result is double firing; this is the failure the notes list as "leader split-brain double cron fire", and the fix is fencing at the store, not a better leader election.

A single global leader (one node fires everything) is simpler and is fine at small scale; it is a design stage, not a mistake. Its limits are throughput (one node's capacity) and the blast radius of its pauses (all jobs are late, not 1/32 of them).

```quiz
Q: A worker claimed a run with lease token 8, then stalled for 3 minutes. The lease expired after 60 s, another worker claimed the run with token 9 and finished it. The first worker wakes and reports "succeeded" with token 8. What should happen, and what problem remains?
- [ ] Accept it, because a success is harmless to record twice
- [x] Reject the write because 8 is lower than 9; the remaining risk is that both workers performed the handler's side effects, which only an idempotent handler makes safe
- [ ] Accept it and cancel the second worker's result, because the first worker claimed the run first
- [ ] Reject it, and this fully guarantees the job's work happened exactly once
> The store refuses any write with a token lower than the highest it has seen, so the stale report is dropped and the run's history stays consistent. But fencing only protects the scheduler's own records. Whatever the first worker did before stalling (sending an email, calling a payment API) already happened, so the handler must be idempotent, for example by passing the run id as an idempotency key downstream. Claiming that fencing guarantees exactly-once side effects is the common mistake.
```

## Retry, deduplication and misfires {#d10-scheduler-retry-dedup}

Three questions decide what a scheduler does when things do not go to plan. **Retry**: a run failed; should it run again, when, and how many times? **Deduplication**: the same run may be fired or delivered more than once; how do we make the second one harmless? **Misfire**: a fire time passed while nothing was able to fire it (the scheduler was down, the job was paused, the previous run was still going); should it run late, once, many times, or not at all? Each has a policy, set per job, and each interacts with the guarantee the whole system gives, which is **at-least-once execution**: every run happens, possibly more than once.

### Retries

Not every failure deserves a retry. A timeout, an HTTP 503 or a dropped connection is **transient** and may well succeed later. "Customer 981 does not exist" or a validation error is **permanent**: retrying wastes capacity and delays the alert to a human. The handler classifies its own failures and reports `retryable: true` or `false`; unknown exceptions default to retryable but with a finite attempt budget, because a programming bug looks like a generic exception and would otherwise retry forever.

Retries are scheduled, not slept on. A worker that sleeps 30 s between attempts holds a slot doing nothing; instead the run goes back into the due index with `next_attempt_at = now + backoff`, and the worker moves on. That reuses the whole timing machinery and survives worker crashes.

The backoff is **capped exponential with jitter**: the delay ceiling doubles with each attempt (2 s, 4 s, 8 s, …) up to a maximum, and the actual delay is chosen at random below the ceiling ("full jitter"). The doubling stops a failing downstream from being hammered; the randomness stops thousands of runs that failed together from retrying together and failing together again ([[d7-retry-strategies]]). Each job also has a **retry deadline**: a reminder for a meeting is worthless an hour after the meeting, so "5 attempts or 1 hour, whichever comes first".

When the budget is spent, the run goes to the **dead-letter queue** with its last error, attempt count and payload reference. A DLQ needs an owner (alerts on depth and age, per job type), tools to inspect and replay one run or a batch after a fix, and expiry-awareness: replaying a week of "send the 09:00 reminder" runs at 15:00 is usually wrong.

### Deduplication

Duplicates enter at three places, and each has its own key.

1. **Job creation.** The client retries a `POST /v1/jobs` after a timeout. The `Idempotency-Key` header, stored with the job, returns the first job instead of creating a second.
2. **Firing.** Two scheduler nodes, or one node after a crash and reload, fire the same `(job, scheduled time)`. The run id `job_id@scheduled_for` is a unique key, so the second insert does nothing; fencing tokens stop stale owners' other writes.
3. **Execution.** The queue delivers the same message twice, or a worker dies after the side effect but before acknowledging, and the run is retried. The scheduler cannot prevent this. The handler receives the run id and uses it as an **idempotency key** for its side effects: the payment API call carries it, the email service drops a second send with the same key, the database write is an upsert keyed by it. A small "completed runs" table checked at the start of the handler catches the common case cheaply, but it is not enough on its own: the crash can happen after the side effect and before the table is written, so the side effect itself must be keyed.

This is why the notes' phrase "exactly-once" needs care. The scheduler can make *recording* a run exactly-once (unique run ids, fencing). It cannot make the *handler's effects on other systems* exactly-once; it can only deliver at least once and rely on the handler to make repeats harmless ([[d4-exactly-once-scope]]).

The simulation runs three runs through retries and a DLQ, and then delivers one run a second time after it succeeded.

```js title="retry-dedup.js"
// Retries with capped exponential backoff and full jitter, a dead-letter queue, and
// deduplication by run id. Deterministic: a seeded random generator and a virtual clock.
function mulberry32(seed) {
  return () => {
    seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const random = mulberry32(7);
const BASE = 2, CAP = 60, MAX_ATTEMPTS = 5;
const backoff = (attempt) => Math.floor(random() * Math.min(CAP, BASE * 2 ** attempt));

// Handlers: "flaky" fails twice with a timeout, "poison" always throws a bad-input error.
const failuresLeft = { flaky: 2 };
const handlers = {
  flaky: () => { if (failuresLeft.flaky-- > 0) throw { retryable: true, msg: 'timeout' }; },
  poison: () => { throw { retryable: true, msg: 'NullPointer in parser' }; },
  invalid: () => { throw { retryable: false, msg: 'unknown customer' }; },
};

const due = [];                      // [time, run] - stands in for the due index
const completed = new Set();         // run ids whose effect is done (dedup table)
const dlq = [];
const enqueue = (time, run) => { due.push([time, run]); due.sort((a, b) => a[0] - b[0]); };

enqueue(0, { runId: 'flaky@09:00', type: 'flaky', attempt: 1 });
enqueue(0, { runId: 'poison@09:00', type: 'poison', attempt: 1 });
enqueue(0, { runId: 'invalid@09:00', type: 'invalid', attempt: 1 });
enqueue(30, { runId: 'flaky@09:00', type: 'flaky', attempt: 1 }); // duplicate dispatch

while (due.length) {
  const [now, run] = due.shift();
  if (completed.has(run.runId)) { console.log(`t=${now} ${run.runId} skipped: already done`); continue; }
  try {
    handlers[run.type]();
    completed.add(run.runId);
    console.log(`t=${now} ${run.runId} attempt ${run.attempt}: success`);
  } catch (err) {
    if (!err.retryable || run.attempt >= MAX_ATTEMPTS) {
      dlq.push({ ...run, reason: err.msg });
      console.log(`t=${now} ${run.runId} attempt ${run.attempt}: ${err.msg} -> DLQ`);
      continue;
    }
    const wait = backoff(run.attempt);
    console.log(`t=${now} ${run.runId} attempt ${run.attempt}: ${err.msg}, retry in ${wait}s`);
    enqueue(now + wait, { ...run, attempt: run.attempt + 1 });
  }
}
console.log(`DLQ: ${dlq.map((r) => `${r.runId} (${r.reason}, ${r.attempt} attempts)`).join('; ')}`);
```

```output
t=0 flaky@09:00 attempt 1: timeout, retry in 0s
t=0 poison@09:00 attempt 1: NullPointer in parser, retry in 0s
t=0 invalid@09:00 attempt 1: unknown customer -> DLQ
t=0 flaky@09:00 attempt 2: timeout, retry in 7s
t=0 poison@09:00 attempt 2: NullPointer in parser, retry in 5s
t=5 poison@09:00 attempt 3: NullPointer in parser, retry in 8s
t=7 flaky@09:00 attempt 3: success
t=13 poison@09:00 attempt 4: NullPointer in parser, retry in 12s
t=25 poison@09:00 attempt 5: NullPointer in parser -> DLQ
t=30 flaky@09:00 skipped: already done
DLQ: invalid@09:00 (unknown customer, 1 attempts); poison@09:00 (NullPointer in parser, 5 attempts)
```

Read the output by run. `invalid` reports a permanent error and goes straight to the DLQ after one attempt, without wasting four more. `flaky` fails twice and succeeds on attempt 3. `poison` is a bug reported as a generic retryable exception; it uses its whole budget of five attempts over 25 s and then goes to the DLQ, where a person will see it. The delays (0, 7, 5, 8, 12 s) look irregular because full jitter picks uniformly below a ceiling of 4, 8, 16, 32 s: a delay of 0 is a legitimate draw. Production systems often set a small minimum delay for that reason. Finally, the duplicate delivery of `flaky@09:00` at t=30 is recognised by its run id and skipped. The seeded generator makes this output repeatable; change the seed and the delays change, while the pattern stays the same.

### Overlap: when the previous run is still going

A job scheduled every 5 minutes whose run sometimes takes 7 minutes will overlap itself. The **overlap policy** says what to do: **allow** (start the new run anyway; fine for independent work), **forbid** (skip the new fire time, or queue it until the current run ends), or **replace** (cancel the running one and start the new one, for jobs where only the latest matters). Kubernetes CronJob exposes the same three choices as `concurrencyPolicy: Allow | Forbid | Replace`. Forbid needs the scheduler to know a run is in progress, which the run table and run lease provide.

### Misfires: fire times nobody fired

A **misfire** is a fire time that passed without a run being started on time, because the scheduler was down, the shard was failing over, the job was paused, or overlap was forbidden. When the scheduler gets to it, it applies the job's **misfire policy**:

- **Catch up**: run every missed fire time, oldest first, usually with a cap. Right for jobs where each period is its own unit of work ("aggregate the 03:00 hour").
- **Fire once**: run one run now for all missed times, then resume the schedule. Right for "refresh the cache" style jobs where doing it once brings everything up to date.
- **Skip**: do nothing until the next regular fire time. Right when a late run is wrong ("send the 07:00 good-morning push" at 11:00).

There is also a **starting deadline**: a missed run more than N seconds late counts as a misfire, a run less late than that simply runs late. Quartz Scheduler calls these misfire instructions (for example `MISFIRE_INSTRUCTION_FIRE_ONCE_NOW` and `MISFIRE_INSTRUCTION_DO_NOTHING` for cron triggers), and Kubernetes CronJob has `startingDeadlineSeconds`; it also refuses to start a job that has missed more than 100 schedules, logging an error instead, as a guard against an unbounded catch-up.

```js title="misfire.js"
// An hourly job (minute 0). The scheduler is down from 02:10 to 06:40. What runs when it
// comes back depends on the misfire policy. Times are minutes since midnight.
const fmt = (m) => `${String(Math.floor(m / 60)).padStart(2, '0')}:${String(m % 60).padStart(2, '0')}`;
const nextFire = (after) => (Math.floor(after / 60) + 1) * 60;   // next whole hour

function recover(policy, lastFired, now, maxCatchUp = 3) {
  const missed = [];
  for (let t = nextFire(lastFired); t <= now; t = nextFire(t)) missed.push(t);
  let runs;
  if (policy === 'catch-up') runs = missed.slice(-maxCatchUp);  // capped catch-up
  else if (policy === 'fire-once') runs = missed.length ? [missed[missed.length - 1]] : [];
  else runs = [];                                               // skip
  return { missed, runs, next: nextFire(now) };
}

const lastFired = 2 * 60, backAt = 6 * 60 + 40;
for (const policy of ['catch-up', 'fire-once', 'skip']) {
  const { missed, runs, next } = recover(policy, lastFired, backAt);
  console.log(`${policy.padEnd(9)} missed [${missed.map(fmt).join(' ')}] ` +
    `-> run now as [${runs.map(fmt).join(' ')}], next ${fmt(next)}`);
}
```

```output
catch-up  missed [03:00 04:00 05:00 06:00] -> run now as [04:00 05:00 06:00], next 07:00
fire-once missed [03:00 04:00 05:00 06:00] -> run now as [06:00], next 07:00
skip      missed [03:00 04:00 05:00 06:00] -> run now as [], next 07:00
```

The job last fired at 02:00; four fire times passed during the outage. Catch-up with a cap of 3 runs the three most recent, each with its own run id (`@04:00`, `@05:00`, `@06:00`) so each processes its own hour, and drops the oldest, which an operator can replay from history if it matters. Fire-once runs a single run labelled with the latest missed time. Skip waits for 07:00. In all three, the next regular fire time is unchanged: misfire handling never shifts the schedule.

### Time zones and daylight saving time

Recurring schedules in local time have two awkward days a year. When clocks go forward (for example 02:00 becomes 03:00), a job at 02:30 local time has no 02:30 that day; when clocks go back, 01:30 happens twice. The scheduler must pick a documented rule (the common choice is: run a skipped local time at the next valid instant, and run a repeated local time once, at its first occurrence) and compute `next_fire_at` in UTC using a time zone database that is kept up to date, since governments change their rules. Schedules that are really about elapsed time ("every 6 hours") should be stored in UTC to avoid the issue entirely.

### Policy summary

| Decision | Options | Choose this when |
|---|---|---|
| Retry classification | Retryable vs permanent, defaulting unknown errors to retryable with a budget | Always: permanent errors go to the DLQ at once |
| Backoff | Capped exponential with full jitter; per-job deadline | Any retry that hits a shared downstream |
| Dedup at creation | Client idempotency key | Clients retry on timeout (always) |
| Dedup at firing | Unique run id `job@scheduled_for` plus fencing | Multiple scheduler nodes or failover (always) |
| Dedup at execution | Run id passed as an idempotency key to side effects | Any side effect outside the scheduler's database |
| Overlap | Allow, forbid, replace | Allow for independent work; forbid for jobs that must not run concurrently; replace when only the latest matters |
| Misfire | Catch up (capped), fire once, skip; starting deadline | Catch up for per-period work, fire once for refreshes, skip for time-bound messages |

```quiz
Q: An hourly billing aggregation job processes "the previous hour's events". The scheduler was down for three hours. Which misfire policy is right, and why?
- [ ] Skip, because running late could overload the database
- [ ] Fire once, because one run can process all three hours
- [x] Catch up, running each missed fire time as its own run with its own run id
- [ ] Allow overlap, so the three missed runs and the next run all start together
> Each fire time owns one hour of events, so each missed hour needs its own run; a single "fire once" run would process only the hour its timestamp names, leaving two hours unbilled unless the handler was written to cover a range. Skip loses billing data. Catch-up can be rate-limited to protect the database. Overlap policy is a separate question about concurrent runs, not about missed ones.
```

## Scaling and bottlenecks

| Bottleneck | Symptom | Fix |
|---|---|---|
| Job store write rate | Fire transactions slow, lag grows across all shards | More shards; keep run history in a separate, time-partitioned store; batch fire transactions (fire 100 due jobs per transaction) |
| Hot shard | One shard's lag grows while others are fine | Shard by `job_id` hash, not by tenant or job type; split hot shards; many more shards than nodes |
| Midnight and top-of-hour spikes | Queue depth jumps, downstreams time out | Creation-time jitter, per-type dispatch rate limits, priority queues |
| Long jobs blocking short ones | Short-job lag grows while workers are "busy" | Separate pools and queues by expected duration; enforce timeouts |
| Noisy tenant or job type | One type's failures and retries consume capacity | Per-type queues and concurrency limits, per-tenant quotas at the API |
| Fragile downstream | Retries pile up against a failing service | Circuit breaker per downstream; pause the job type's queue; retry deadlines |
| Run history growth | Storage and index bloat | Daily partitions dropped after 30 days; archive to object storage |
| Coordinator load | Lease renewals for thousands of shards | One lease per node covering a set of shards, or fewer, larger shards |

**Batching** is the cheapest large win: a scheduler node that fires 500 due runs in one transaction and one queue publish batch does a fraction of the per-run overhead of firing them one at a time. **Autoscaling** workers on lag (not CPU) matches the business metric: workers waiting on slow downstreams use little CPU while the queue grows.

**Multiple regions.** The simplest approach is one active region owning each shard, with the job store replicated to a standby region; on region failure, the standby's schedulers take over shard leases, accepting a few minutes of lag and whatever replication lag lost. Running every region active for the same shard needs cross-region fencing and is rarely worth it for a scheduler; partitioning tenants by home region is the usual compromise ([[d7-multi-region]]).

## Failure walkthroughs

### A scheduler node crashes during the 00:00 spike

1. Node A owns shards 0-7 and is firing the midnight wave when it crashes at 00:00:04.
2. Its runs already committed (run rows and outbox entries) are safe and will be dispatched by the relay. Runs it had loaded but not fired are only in its lost wheel; they are still due in the store.
3. A's shard leases expire around 00:00:15. Other nodes acquire them with higher tokens and load everything due before 00:05:15, including the overdue midnight jobs.
4. They fire overdue jobs oldest first, under each job's misfire policy (the starting deadline is generous, so these are just late) and under per-type rate limits.
5. Lag for shards 0-7 peaks around 15 to 30 s, inside the 60 s target. No run is lost; any run A fired whose transaction committed is not fired again, because the new owner sees its `next_fire_at` already advanced and its run id already exists.

### A worker dies halfway through a run

1. A worker claims run `r@12:00` with token 5 and a 60 s lease, and calls the payment service, which succeeds; then the worker's machine fails before it records success.
2. Heartbeats stop. After the lease expires, the reaper puts the run back in the due index as attempt 2.
3. Another worker claims it with token 6 and calls the payment service again with the same idempotency key (the run id). The payment service returns the original result without charging again.
4. The second worker records success with token 6. The run shows two attempts, one effect.

Without the idempotency key, step 3 charges the customer twice; the notes list this as the classic failure ("non-idempotent handler double-charges user").

### A downstream service is down for 20 minutes

1. Every run of `sync_crm` fails with timeouts and is retried with backoff; the retries also fail.
2. The circuit breaker for the CRM opens after the failure rate crosses its threshold, and the scheduler pauses dispatch for that job type instead of burning attempts ([[d7-circuit-breakers]]).
3. New fire times keep creating runs, which wait in the paused queue. Other job types are unaffected because they have their own queues and workers.
4. When the CRM recovers, the breaker lets trial runs through, then reopens dispatch at a controlled rate; runs past their retry deadline go to the DLQ instead of running hours late.

### The coordinator (etcd) is unavailable

Nodes cannot renew leases. Each node stops firing when its own conservative view of its lease runs out, which is the safe choice: firing without a valid lease risks double firing for non-unique writes. Firing stops cluster-wide until the coordinator returns, and lag grows; nothing is lost, because the store still holds every job. This is why the coordinator is a replicated cluster of three or five members spread over availability zones, which survives the loss of a minority ([[d4-raft]]).

### Clock skew on a scheduler node

A node whose wall clock is 2 minutes fast would fire jobs 2 minutes early. Defences: synchronise clocks with the Network Time Protocol (NTP) and alert on drift; compute "now" for due queries from the database's clock (`now()` in the query) rather than the node's; and never let an individual node's clock decide lease validity. Early firing is often worse than late firing for user-visible jobs, so the fire transaction can also refuse to fire a run more than a second ahead of the database's time.

## Trade-offs and alternatives

| Choice | Option A | Option B | Guidance |
|---|---|---|---|
| Who fires | Single leader | Sharded owners with leases | Single leader until one node's throughput or pause blast radius is a problem |
| Due index | DB polling | In-memory wheel over a durable store | Polling until lag targets or poll load force the wheel |
| Firing to execution | Direct call from scheduler to worker | Queue between them | Queue: absorbs spikes, isolates types, allows separate scaling |
| Claiming | Queue visibility timeout only | Run lease with fencing token in the store | Add the run lease when run state must be accurate and stale workers must be refused |
| Precision | 1 s ticks | 100 ms ticks | Finer ticks cost CPU and rarely matter for business jobs |
| Execution guarantee | At-least-once with idempotent handlers | Exactly-once claims | At-least-once; exactly-once effects are not achievable across systems |
| Build or buy | Custom scheduler | Managed (EventBridge Scheduler, Cloud Scheduler), library (Quartz clustering, Celery beat), workflow engine (Temporal) | Buy unless scale, cost or control requires building |

**Workflow engines** are the natural next step for multi-step jobs. Temporal and Cadence persist every step of a workflow and replay it after failures, so durable timers, retries and dependencies come built in; Apache Airflow schedules data pipelines as DAGs and since version 2.0 can run several schedulers at once, coordinating through database row locks. Kubernetes CronJob runs a container on a cron schedule and suits tens or hundreds of cluster tasks, not millions of per-user timers. Managed cloud schedulers remove the operating burden and charge per invocation.

## In real systems

Quartz Scheduler (Java) runs in clustered mode by having every node share one database and take row locks before acquiring triggers, which is stage two of this lesson's evolution. Sidekiq and Celery keep scheduled jobs in Redis sorted sets keyed by run time. Kafka's broker, Netty and the Linux kernel all use timing wheels for large numbers of short timers. Large internal schedulers at big technology companies are generally described as sharded, lease-owned and store-backed, with separate pools per job class; the details differ and are rarely published in full, so treat any specific internal architecture you read about as one example rather than the standard.

## Common mistakes

- **Cron on every app server.** Every server runs the job. Fix: one scheduler service, or at least a lease so only one instance fires.
- **Trusting a lease to prevent duplicates.** A paused holder does not know its lease expired. Fix: fencing tokens checked by the store, and unique run ids.
- **Non-idempotent handlers.** Retries and redeliveries repeat side effects. Fix: pass the run id as an idempotency key to every external effect.
- **Sleeping between retries in the worker.** Wastes a slot and loses the retry if the worker dies. Fix: put the retry back into the due index with a backoff time.
- **Retrying permanent errors.** Fills the system with doomed work and delays the alert. Fix: classify errors; permanent ones go to the DLQ at once.
- **Every daily job at `0 0 * * *`.** Builds a thundering herd at midnight. Fix: jitter chosen once per job at creation, plus dispatch rate limits.
- **Polling the database every second for all jobs without an index.** Fix: index on `(shard_id, next_fire_at)` and range scans, or a timing wheel over a look-ahead window.
- **Mixing ten-minute and two-second jobs in one pool.** Long jobs occupy slots short ones need. Fix: separate pools by expected duration.
- **Ignoring misfires and time zones.** After an outage, a naive scheduler either forgets the missed runs or fires hundreds at once; DST days run jobs twice or never. Fix: explicit misfire policies with caps and a documented DST rule.

## Interview perspective

### A 45-minute walkthrough

| Time | Phase | What to say and draw |
|---|---|---|
| 0-5 min | Clarify | One-shot and cron, volume, precision needed, execution guarantee, job duration spread, multi-tenant, regions |
| 5-10 min | Requirements and estimates | 400M runs/day: 4.6k/s average, about 50k/s peak; 3 writes per run so sharding; Little's law for 100k concurrent short runs; midnight spike arithmetic |
| 10-15 min | API and data model | `POST /jobs` with idempotency key, `POST /schedules` with time zone, overlap, misfire, jitter; job vs run tables; run id = job@scheduled_for |
| 15-22 min | High-level design | API → sharded store → leased scheduler nodes with wheels → outbox → queues by class → workers; walk one job |
| 22-35 min | Deep dives | Due index options and the timing wheel; shard and run leases with fencing; retries, three dedup layers, overlap and misfires |
| 35-42 min | Failures and scale | Node crash at midnight, worker crash mid-payment, downstream outage, coordinator outage, clock skew |
| 42-45 min | Wrap up | Metrics (lag p99 by type, success rate, DLQ depth and age), build-versus-buy, workflow engines as the next step |

### Questions and follow-ups

- **"Why not cron on each server?"** Duplicate runs, no failover, no history, no scale beyond one crontab.
- **"How do you avoid running a job twice?"** You cannot fully; you make recording exact (unique run ids, fencing) and effects idempotent (run id as an idempotency key). Explain why leases alone fail.
- **"A million jobs at midnight?"** Jitter at creation, batched firing, per-type rate limits, priority queues, autoscaling on lag.
- **"How does the scheduler find due jobs?"** Index by due time; in-memory timing wheel over a look-ahead window; reload on failover.
- **"How would you support dependencies between jobs?"** Store a DAG; a run becomes due when its parents succeed; or adopt a workflow engine.
- **"How do you handle a job that runs longer than its interval?"** Overlap policy: allow, forbid, replace.
- **"What do you monitor?"** Lag (now minus scheduled time) as the SLO, per type and shard; success and retry rates; DLQ depth and oldest age; lease takeovers.

**Strong signals:** separating firing from execution, unique run ids and fencing tokens, honest at-least-once language, jitter and rate limits for spikes, explicit misfire and overlap policies. **Mistakes that cost candidates:** a single queue polled by everyone with no ownership model, claiming exactly-once, ignoring the midnight spike, and no plan for a worker dying mid-run.

```quiz
Q: Which design best meets "fire within 60 s, survive scheduler crashes, no double firing of cron runs" at 50,000 runs per second?
- [ ] One leader node holding every job in a Redis sorted set, with a standby that takes over by heartbeat
- [ ] Every worker polls the jobs table every second and runs whatever is due
- [x] Jobs sharded in a durable store; each shard owned by one scheduler node through a lease with fencing tokens; nodes keep the next few minutes in a timing wheel; runs keyed by job and fire time and dispatched through queues
- [ ] A Kafka topic per minute of the day, consumed when that minute arrives
> The sharded, leased design scales firing horizontally, recovers in about one lease TTL by reloading from the durable store, and prevents double firing with unique run ids plus fencing. The single leader is limited to one node's throughput and loses the sorted set's recent writes on failover unless it is rebuilt. Polling by every worker multiplies database load and needs row locking to avoid duplicates. Topics per minute cannot easily cancel, reschedule or represent far-future jobs.
```

## Practice

### Easy: pick the policies

For each job, choose retry, overlap and misfire policies: (a) "cancel order if unpaid" 30 minutes after checkout; (b) "rebuild search index" every 10 minutes, taking 2 to 15 minutes; (c) "send 08:00 daily summary email" in the user's time zone; (d) "aggregate yesterday's sales" at 01:00 UTC.

> [!HINT] Hint
> Ask: does a late run still have value, does each fire time own distinct work, and can two runs safely run at the same time?

**Solution.** (a) Retry transient errors with backoff for up to an hour; overlap does not apply (one-shot); misfire: fire late (cancelling a still-unpaid order late is still correct, and the handler checks payment state first). (b) Retry with a small budget, because the next fire time will rebuild anyway; overlap: forbid, since two concurrent rebuilds waste work and can conflict; misfire: fire once. (c) Retry briefly with a deadline of about an hour; overlap: allow (different users) or not applicable per user; misfire: skip after the deadline, since a "morning" summary at 15:00 is confusing; use local time with a DST rule. (d) Retry with a generous budget; overlap: forbid; misfire: catch up, because each day's run owns that day's data, and the run id carries the date.

### Medium: size the scheduler

A product has 30 million pending reminders and 500,000 hourly jobs that all fire at minute 0. Reminders fire at about 2,000 per second on average. Each run costs 3 store writes; each store shard sustains 4,000 writes per second. (1) What is the write rate at the top of the hour if hourly jobs fire in 10 s with no jitter? (2) How many shards does that need? (3) If hourly jobs get creation-time jitter across 10 minutes, how many shards are needed now?

> [!HINT] Hint
> Add the steady reminder rate to the spike rate before multiplying by writes per run.

**Solution.**

1. Spike: 500,000 / 10 s = 50,000 runs per second, plus 2,000 reminders = 52,000 runs per second; × 3 writes = 156,000 writes per second.
2. 156,000 / 4,000 = 39 shards at full load; with 30% headroom about 51, so 64 (a power of two eases later splits).
3. Jitter: 500,000 / 600 s ≈ 833 per second, plus 2,000 = 2,833 runs per second; × 3 = 8,500 writes per second; 8,500 / 4,000 ≈ 2.1, so 3 shards at full load, 4 with headroom. Jitter cuts the store size by more than ten times; the remaining reason to keep more shards is failover blast radius.

### Hard: design dependent jobs

Extend the scheduler so a job can declare dependencies: "run `publish_report` after `extract_sales` and `extract_costs` have both succeeded for the same day". Runs of each job are daily. Describe the data model, how a dependent run becomes due, how failures and retries of parents affect it, and how you avoid firing it twice.

> [!HINT] Hint
> Treat each day's set of runs as one instance of a graph. A dependent run is "due" when an event (a parent succeeding) makes its condition true, not when a clock reaches a time.

**Solution.**

1. **Model.** A `workflow` defines nodes (jobs) and edges (dependencies). A `workflow_run` is one instance, keyed by `(workflow_id, logical_date)`, for example `sales-report@2026-08-17`. Each node gets a run with id `workflow_run_id/node`, holding state (`waiting`, `due`, `running`, `succeeded`, `failed`) and a count of unfinished parents.
2. **Starting.** The cron schedule fires the workflow run, not the nodes. The fire transaction creates the workflow run and all node runs, marking nodes with no parents as `due` (they enter the due index with `next_fire_at = now`).
3. **Becoming due.** When a node run succeeds, its completion transaction decrements `unfinished_parents` on each child and marks a child `due` when the count reaches 0. Because this happens in the same transaction as the parent's success (and is guarded by the parent's lease token), a redelivered completion cannot decrement twice: the transaction first checks that the parent was not already `succeeded`.
4. **Failures.** Parents retry under their own policies. If a parent ends in the DLQ, its children stay `waiting` and the workflow run is marked `blocked`, with an alert; after a fix, replaying the parent resumes the graph. A per-workflow deadline marks the run failed if it does not finish by, say, 06:00.
5. **No double firing.** Node run ids are unique per workflow instance, so a second "make due" is a no-op; fencing guards the counter updates; handlers use the node run id as their idempotency key.
6. **Backfills.** Re-running `2026-08-10` creates a new workflow run for that logical date, which is distinct from today's because the date is in the key.
7. **When to stop building.** At this point the design is a workflow engine; in an interview, say that Airflow (for data pipelines) or Temporal (for application workflows) provides this and is often the better choice than extending a scheduler.

## Quick revision {#quick-revision}

- A distributed scheduler stores one-shot and recurring jobs durably, fires each run near its due time, executes it on workers through queues, retries failures and records history. Lag (start minus scheduled time) is the key metric.
- Estimates: 400M runs/day ≈ 4.6k/s average, about 50k/s peak; about 3 store writes per run means the store is sharded for write rate; Little's law gives concurrent runs = rate × duration; separate pools for long jobs.
- Job (definition, next fire time) and run (one firing) are separate; run id = `job_id@scheduled_for` is unique.
- Due index options: DB polling with `FOR UPDATE SKIP LOCKED`, Redis sorted sets, delay queues (SQS up to 15 min; Kafka has none), in-memory timing wheels.
- Hashed timing wheel: slot = (cursor + delay − 1) mod N, plus rounds for timers beyond one lap; firing touches one slot per tick. Hierarchical wheels cascade timers from coarse to fine. Precision equals the tick.
- Two-tier design: durable store is the truth; each shard owner loads the next few minutes into a wheel; fire transactions re-check the row.
- Midnight spikes: jitter chosen once at creation, batched firing, per-type rate limits, priority queues.
- Leases give ownership with expiry; heartbeats renew them; TTL trades failover speed against false takeovers.
- A paused holder does not know its lease expired; fencing tokens checked by the store refuse stale writers.
- Run leases with tokens let only the current worker record results; idempotent handlers make repeated side effects harmless.
- Retries: classify transient vs permanent; capped exponential backoff with full jitter; attempt and time budgets; schedule retries through the due index; DLQ with owner, alerts and expiry-aware replay.
- Dedup at three layers: idempotency key on creation, unique run id on firing, run id as idempotency key on execution. At-least-once execution; exactly-once effects are not achievable.
- Overlap policy: allow, forbid, replace. Misfire policy: catch up (capped), fire once, skip, with a starting deadline. Document the DST rule.

## Key takeaways {#key-takeaways}

- Separate deciding that a run is due from executing it, with a queue in between, so spikes become backlog and job types stay isolated.
- Keep the truth in a durable, sharded store indexed by due time; use an in-memory timing wheel only as a fast view of the next few minutes, reloadable by any new owner.
- Leases decide ownership but cannot stop a paused node from acting; fencing tokens at the store and unique run ids make stale actions harmless.
- Execution is at-least-once, so every handler must be idempotent, using the run id as its key for external side effects.
- Retries need classification, backoff with jitter, budgets and a DLQ; misfires and overlaps need explicit per-job policies.
- The midnight spike is an estimation problem first: jitter and rate limits usually matter more than adding machines.
