---
summary: In a distributed system every message and request can arrive twice, or arrive and never be answered, so the only safe design is one where repeating an operation does no extra harm. This lesson teaches idempotency end to end, from delivery guarantees and acknowledgement timing to idempotency keys, inbox tables, safe retries, ordering, and what "exactly once" really promises.
difficulty: intermediate
minutes: 110
objectives:
  - Explain why a client cannot tell a lost request from a lost response, and why that makes duplicates unavoidable
  - Compare at-most-once, at-least-once and effectively-once processing, and place the acknowledgement correctly for each
  - Design an idempotency-key API and an inbox table that are safe under concurrent duplicates, payload mismatches and crashes
  - Choose retry rules, ordering guards and deduplication windows for a consumer, and estimate the storage they need
  - Explain where an "exactly once" guarantee starts and stops, and what still has to be idempotent outside it
---

## Introduction

You tap **Pay** in a shopping app. The spinner turns for ten seconds, then the screen says "Something went wrong, try again". Did the payment go through? The app does not know. The request may have been lost before it reached the server, in which case nothing happened. Or the server may have charged your card and the *reply* was lost on its way back, in which case trying again charges you twice. From the phone's side the two cases look exactly the same: silence.

That ambiguity is the root of this whole lesson. Every system that talks over a network, whether a phone calling an API, a service calling another service or a broker handing a message to a consumer, has the same three possible outcomes for each attempt: it worked and we heard, it failed and we heard, or **we do not know**. The third case is not rare. Timeouts, crashed processes, restarted pods, dropped connections and rebalancing consumer groups produce it every day at any real scale. The only way out of "we do not know" is to try again, and trying again means the same operation may run twice.

**Idempotency** is the property that makes trying again safe: an operation is idempotent when performing it several times has the same effect as performing it once. Setting a field to 5 is idempotent; adding 5 to it is not. Deleting order 42 is idempotent; sending a receipt email is not. Most useful business operations, such as charging a card, creating an order or appending to a ledger, are not naturally idempotent, so engineers make them idempotent with keys, constraints and dedup tables.

This lesson builds the topic from the ground up. It starts with the delivery guarantees that messaging systems offer and why "at least once" is the practical default, then teaches the tools that turn duplicates into no-ops: idempotency keys for APIs, inbox tables for consumers, conditional writes for state. It then covers retries, which create duplicates on purpose, ordering, which duplicates and retries break, and finally the much-misunderstood promise of "exactly once", which is real but always has a boundary. Each idea comes with a small simulation you can run and modify.

## Before you start

- **Transactions and unique constraints** — an idempotency record is only useful if it commits atomically with the work it protects. See [[c7-transactions]] and [[c7-unique-constraint]].
- **Queues and logs** — what a broker, a partition, an offset and an acknowledgement are. See [[d5-queues]] and [[d5-log-vs-queue]]; Kafka specifics are in [[c11-kafka-foundations]].
- **Timeouts and backoff** — how clients decide an attempt has failed and when to try again. See [[c4-timeouts-retries-jitter]] and [[d7-retry-strategies]].
- **Failure in distributed systems** — partial failure, crashed versus slow nodes, and fencing. See [[d4-availability]] and [[d4-split-brain-fencing]].

The Java-and-Spring view of the same ideas, with framework code, lives in [[c12-idempotency]]. This lesson is the system-design view: what the guarantees are, where the boundaries sit and how to reason about a whole pipeline.

## The intuition: the lift button and the numbered cheque

Pressing a lift's call button is idempotent. Press it once and the lift comes; press it ten more times in frustration and the lift still comes once. The button does not count presses; it records a fact, "someone is waiting on floor 3", and recording a fact twice changes nothing.

A cheque is the other kind of operation, made safe by a trick. Writing "pay Alice £100" on a scrap of paper and handing it to the bank twice would move £200. A real cheque carries a **cheque number**, and the bank refuses to honour the same number from the same account twice. The bank turned a non-idempotent instruction ("move money") into an idempotent one ("move money for cheque 001247, if not already done") by attaching a unique identifier and remembering which identifiers it has seen.

Nearly every technique in this lesson is one of those two moves. Either you rephrase the operation so that it records a fact rather than performing an action (`status = 'paid'` instead of `paid_count += 1`), or you attach an identifier to the action and keep a durable memory of the identifiers already handled. The analogy stops working in one place: the bank can take as long as it likes to check its ledger, but a distributed system has to decide quickly, while the "first" cheque may still be in the middle of being processed on another machine. Handling that concurrent duplicate correctly is where most real bugs live.

## Why duplicates cannot be avoided

Consider a client sending a request to a server across a network. Draw a timeline of what can go wrong:

```mermaid title="Three failures that look identical to the client"
sequenceDiagram
    participant C as Client
    participant S as Server
    C-xS: 1. request lost (nothing happened)
    C->>S: 2. request arrives
    Note over S: crashes before doing the work
    C->>S: 3. request arrives
    S->>S: does the work
    S--xC: reply lost (it DID happen)
    Note over C: all three end in a timeout
```

Notice that the client's view of all three cases is identical: it sent something and heard nothing before its timeout. Only in the third case did the work happen. A client that never retries loses the first two; a client that always retries duplicates the third. There is no clever protocol that fixes this from the client side alone. It is a consequence of the fact that a message cannot confirm its own delivery: the confirmation is itself a message that can be lost. (This is the same impossibility behind the classic **two generals problem**: no finite exchange of messages over an unreliable channel can give both sides certainty.)

The same shape appears between a message broker and a consumer. The broker delivers message 17; the consumer processes it and then crashes before acknowledging it. The broker, which never received the acknowledgement, cannot tell this from a consumer that crashed *before* processing, so it does the only safe thing and delivers message 17 again, perhaps to a different consumer.

Duplicates also arrive without any crash:

- **Client and proxy retries.** Mobile SDKs, HTTP client libraries, service meshes and load balancers retry on timeouts and connection resets, sometimes several layers deep.
- **Consumer group rebalancing.** When a Kafka consumer joins or leaves a group, partitions move. Records the old owner processed but had not yet committed are processed again by the new owner.
- **Visibility timeouts.** In Amazon SQS, a received message becomes invisible for a timeout (30 seconds by default). If processing takes longer, the message reappears and a second consumer picks it up while the first is still working on it.
- **Producer retries.** A producer that times out waiting for the broker's acknowledgement resends, and the broker may now store the message twice.
- **Humans.** Users double-click, refresh a form, or press back and submit again.

So the design question is never "how do we prevent duplicates?" but "**what happens when a duplicate arrives?**" A correct system answers: nothing harmful.

## What idempotency means precisely

In mathematics a function is idempotent when applying it twice equals applying it once: `f(f(x)) = f(x)`. Absolute value, rounding and "set to 5" are idempotent; "add 5" is not. In systems we use a slightly looser and more useful definition: **an operation is idempotent if executing it one or more times leaves the system in the same state as executing it exactly once**.

Three details in that definition matter in practice.

**It is about the effect, not the response.** `DELETE /orders/42` is idempotent: after one or ten calls, order 42 is gone. But the first call may return `204 No Content` and later ones `404 Not Found`. The *state* is the same; the reply differs. Whether the reply must also be identical is a design choice, and for APIs that clients retry automatically it usually should be, because a client that sees `404` on a retry may wrongly report "that order never existed". Idempotency-key systems therefore store and replay the original response.

**It is about the operation as the caller sees it, including side effects.** An endpoint that sets `status = 'shipped'` and also emails the customer is idempotent in the database and not idempotent in the customer's inbox. A design must account for every effect: rows, messages published, emails, webhook calls, charges at a payment provider.

**It is not the same as safe.** HTTP draws this distinction carefully. A **safe** method does not ask the server to change anything (GET, HEAD, OPTIONS, TRACE). An **idempotent** method may change things, but repeating it has no further effect. RFC 9110 defines PUT and DELETE as idempotent along with all safe methods; POST and PATCH are neither. That definition is a *promise your API makes*, not something HTTP enforces: a `PUT` handler that appends a history row on each call breaks the promise, and a `POST` handler with an idempotency key keeps one.

| Operation | Naturally idempotent? | Why |
|---|---|---|
| `SET balance = 90` | Yes | Writes a value, not a change |
| `UPDATE ... SET balance = balance - 10` | No | Each run subtracts again |
| `UPDATE ... SET status = 'paid' WHERE status = 'pending'` | Yes | The condition fails on the second run |
| `INSERT` with a client-chosen primary key | Yes, with a unique constraint | The second insert conflicts |
| `INSERT` with an auto-generated id | No | Each run creates a new row |
| Append to a list or log | No | Each run adds an entry |
| Send an email or push notification | No | The recipient receives each one |
| Charge a card at a payment provider | No, unless the provider accepts an idempotency key | Each call is a new charge |

The table shows the two families of fixes from the intuition. Rows three and four are idempotent because a *condition* or a *unique identifier* makes the second execution a no-op. The rest need one of those added.

```quiz
Q: A team says "our `PUT /users/7/address` endpoint is idempotent, so clients can retry it freely". The handler writes the new address and also publishes an `AddressChanged` event to Kafka. Is the claim right?
- [ ] Yes, because RFC 9110 defines PUT as idempotent, so the framework guarantees it
- [ ] No, because PUT requests can never be retried safely over HTTP
- [x] Only for the database row: every retry publishes another event, so downstream consumers must deduplicate or the handler must skip publishing when nothing changed
- [ ] Yes, because Kafka removes duplicate events automatically
> Idempotency covers every effect of the operation. Writing the same address twice leaves the row unchanged, but publishing an event on each call creates duplicates downstream. Either the handler publishes only when the stored value actually changed (and does so atomically, see [[d4-outbox-cdc]]), or every consumer handles duplicate events. RFC 9110's definition is a contract the implementation must honour, not a guarantee HTTP provides. Kafka's idempotent producer only removes duplicates caused by its own internal retries, not two separate publish calls.
```

## At-most-once, at-least-once and effectively-once {#d4-delivery-semantics}

**Delivery semantics** describe what a messaging pipeline promises about how many times each message is processed when things fail. There are three names in common use, and the difference between them comes down to one decision: **when the consumer acknowledges a message relative to when it performs the message's effect**.

An **acknowledgement** (ack) tells the broker "you may forget this message; do not deliver it again". In RabbitMQ it is a `basic.ack`; in SQS it is deleting the message; in Kafka it is committing the consumer's offset past the record. Whatever its name, it is the moment the broker stops being responsible for the message.

**At-most-once**: acknowledge first, then do the work. If the consumer crashes between the two, the broker has already forgotten the message and the work never happens. A message is processed zero or one times: it may be **lost**, but is never duplicated. Fire-and-forget UDP metrics, best-effort cache invalidations and "typing..." indicators in chat are fine with this: losing one costs little, and duplicates or retries would cost more.

**At-least-once**: do the work, then acknowledge. If the consumer crashes after the work but before the ack, the broker redelivers and the work happens again. A message is processed one or more times: never lost (as long as the broker stored it durably), but possibly **duplicated**. This is the default for anything that matters, because losing data is usually worse than processing it twice, and duplicates can be made harmless.

**Exactly-once**, more honestly called **effectively-once**: at-least-once delivery combined with idempotent processing, so that the duplicates which still arrive have no additional effect. The *delivery* still happens one or more times; the *effect* happens once. No broker can deliver a message exactly once to an arbitrary consumer over an unreliable network, for the reasons in the previous section. What systems can do is make the processing and the record of having processed it atomic, so a redelivery is recognised and skipped. Where that guarantee stops is the subject of [[d4-exactly-once-scope|the scope section]] below.

```mermaid title="Where the ack sits decides what a crash costs"
flowchart LR
    subgraph AMO["At-most-once"]
        A1[Receive] --> A2[Ack] --> A3[Do work]
    end
    subgraph ALO["At-least-once"]
        B1[Receive] --> B2[Do work] --> B3[Ack]
    end
    subgraph EO["Effectively-once"]
        C1[Receive] --> C2["Do work + record id, one transaction"] --> C3[Ack]
    end
```

Read each lane as a place a crash can land. In the first lane a crash after the ack loses the work. In the second a crash after the work repeats it. In the third the work and the "already done" record commit together, so a crash either loses both (and the redelivery does the work for the first time) or keeps both (and the redelivery sees the record and skips).

| Semantics | Lost on crash? | Duplicated on crash? | Ack placement | Consumer must... | Typical use |
|---|---|---|---|---|---|
| At-most-once | Yes | No | Before the work | Tolerate loss | Metrics samples, presence pings, cache hints |
| At-least-once | No | Yes | After the work | Tolerate or remove duplicates | Default for business events |
| Effectively-once | No | No (effect) | After an atomic "work + record" | Deduplicate atomically with its effect | Payments, ledgers, inventory, billing |

### Hands-on: what a crash costs in each mode

The simulation sends 10,000 "charge the card" messages through a broker to a consumer that crashes on 1% of deliveries, half the time before doing the work and half the time after the work but before the next step. It uses a seeded pseudo-random generator, so the output is the same on every run; change the seed or `CRASH_P` to experiment.

```js title="delivery-semantics.js"
// 10,000 messages pass through a broker to a consumer that charges a card.
// The consumer crashes at random moments (seeded, so every run is identical).
// Where it acks relative to the side effect decides what a crash costs.
function mulberry32(seed) {
  return () => {
    seed |= 0; seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const N = 10000, CRASH_P = 0.01;  // 1% of deliveries hit a crash at a random step

function run(mode) {
  const rand = mulberry32(42);
  const charges = new Map();      // messageId -> times the card was charged
  const processed = new Set();    // the consumer's dedup (inbox) table
  let redeliveries = 0;
  for (let id = 1; id <= N; id++) {
    let acked = false;
    while (!acked) {
      // crash happens before step `crashAt` (1 = before effect, 2 = before ack), or never
      const crashAt = rand() < CRASH_P ? (rand() < 0.5 ? 1 : 2) : 0;
      if (mode === 'at-most-once') {
        acked = true;                          // ack first: the broker forgets it now
        if (crashAt === 1) break;              // crash before the effect: never happens
        charges.set(id, (charges.get(id) ?? 0) + 1);
      } else {
        if (crashAt === 1) { redeliveries++; continue; }
        const dup = mode === 'idempotent' && processed.has(id);
        if (!dup) {
          // in 'idempotent' mode the charge and the inbox row commit together
          charges.set(id, (charges.get(id) ?? 0) + 1);
          if (mode === 'idempotent') processed.add(id);
        }
        if (crashAt === 2) { redeliveries++; continue; }
        acked = true;
      }
    }
  }
  let lost = 0, doubled = 0;
  for (let id = 1; id <= N; id++) {
    const c = charges.get(id) ?? 0;
    if (c === 0) lost++;
    if (c > 1) doubled++;
  }
  console.log(`${mode.padEnd(13)} lost ${String(lost).padStart(3)} | charged twice ` +
    `${String(doubled).padStart(3)} | redeliveries ${redeliveries}`);
}
['at-most-once', 'at-least-once', 'idempotent'].forEach(run);
```

```output
at-most-once  lost  39 | charged twice   0 | redeliveries 0
at-least-once lost   0 | charged twice  52 | redeliveries 92
idempotent    lost   0 | charged twice   0 | redeliveries 92
```

The three rows tell the whole story of this section.

- **At-most-once** never charges twice and never redelivers, but 39 customers got their goods without paying (or, in the other direction, 39 orders were never placed). The crashes after the effect cost nothing here, which is why the loss is about half the crash count.
- **At-least-once** loses nothing, but 52 customers were charged twice. Every one of the 92 redeliveries had to happen for correctness, and the ones that followed a crash *after* the charge produced a double charge.
- **Idempotent** processing gets the same 92 redeliveries, because the broker's behaviour has not changed, but the dedup check turns each duplicate into a no-op. Note the comment in the code: the charge and the `processed` entry must commit **together**. If they were two separate steps, a crash between them would bring the double charge back. That atomicity requirement shapes the rest of this lesson.

### What real brokers offer

Every mainstream broker is at-least-once when used carefully, and at-most-once when used carelessly. The details are worth knowing because interviewers ask about them.

- **Amazon SQS standard queues** promise at-least-once delivery and *best-effort* ordering: AWS documents that a message may occasionally be delivered more than once even without a consumer crash. **SQS FIFO queues** add ordering within a message group and remove duplicate *sends* that carry the same deduplication id within a 5-minute window. That window protects against producer retries; it does not stop a consumer from processing a message twice when the visibility timeout expires mid-processing. See [[c15-sqs-visibility-dlq]].
- **RabbitMQ** with manual acknowledgements is at-least-once: an unacknowledged message is requeued when its consumer's channel closes. With `autoAck` turned on, the broker treats delivery as acknowledgement, which is at-most-once.
- **Kafka** stores records in a log and the consumer tracks its position with an **offset**. Committing the offset *after* processing gives at-least-once; committing *before* gives at-most-once. With the default `enable.auto.commit=true`, the client commits, during later `poll()` calls, the offsets of records returned by earlier polls; if the loop finishes processing a batch before polling again, that behaves as at-least-once, but if records are handed to another thread, a crash can lose them. Kafka also offers transactions, covered in [[d4-exactly-once-scope|the scope section]]. See [[c11-exactly-once]] for the Kafka mechanics.

> [!IMPORTANT] Pick semantics per flow, not per system
> One order pipeline can reasonably use all three. The payment consumer must be effectively-once. The "update search index" consumer can be at-least-once with naturally idempotent writes (overwrite the document by id). The "customer is viewing this page" analytics ping can be at-most-once. Writing down the chosen semantics for each topic or queue, and why, prevents the classic bug where one team assumes "the broker delivers once" and ships a double-charge.

### Poison messages and dead-letter queues

At-least-once has a failure mode of its own: a message that *always* fails. A malformed payload, a reference to a deleted customer or a bug in one code path makes the consumer throw every time, and because the consumer never acknowledges, the broker redelivers forever. That **poison message** blocks everything behind it on an ordered partition and burns CPU on an unordered queue.

The standard fix is a **dead-letter queue (DLQ)**: after a fixed number of failed attempts, the message is moved aside to a separate queue for inspection and later replay. SQS does this with a redrive policy (`maxReceiveCount`); RabbitMQ with a dead-letter exchange; Kafka applications usually publish to a retry topic and then a DLQ topic themselves. A DLQ is only useful with an alarm on its depth and a tool to replay messages after a fix, and replay is one more source of duplicates, so it only works safely with idempotent consumers. See [[c11-dlq]] and [[d5-ack-visibility-dlq]].

```quiz
Q: A consumer reads from Kafka with auto-commit disabled. For each record it inserts a row into PostgreSQL, then commits the Kafka offset. The process is killed between the insert and the offset commit. What happens next?
- [ ] The record is lost, because the offset was never committed
- [x] After restart (or rebalance) the record is delivered again and inserted a second time unless the insert is deduplicated
- [ ] Kafka detects the duplicate and skips it automatically
- [ ] PostgreSQL rolls back the insert because the Kafka commit failed
> This is at-least-once: work first, acknowledgement second. The next consumer resumes from the last committed offset, which is before this record, so it processes it again. PostgreSQL has no idea a Kafka commit was pending; its transaction already committed. Kafka's idempotent producer and transactions do not reach into an external database. The fix is to make the insert idempotent (a unique constraint on the record's id with `ON CONFLICT DO NOTHING`) or to store the offset in the same PostgreSQL transaction as the row.
```

## The idempotency toolbox

Before looking at keys and dedup tables in depth, it helps to see the whole toolbox, because the cheapest tool that fits is usually the right one. There are four techniques, from cheapest to most general.

**1. Rephrase the operation as a state.** Instead of "add 10 credits", send "the credit grant for referral R is 10". Instead of "increment the view counter", record "user U viewed post P" in a set and count the set. Instead of "mark paid" as an event, write `status = 'paid'`. Operations that assign a value rather than apply a delta are idempotent by construction. This is the first thing to try, and it is why HTTP `PUT` (replace the whole resource) is idempotent while `PATCH` with "append to this list" is not.

**2. Make the write conditional.** A **conditional write** applies only if the current state is what the caller expects: `UPDATE orders SET status = 'paid' WHERE id = 42 AND status = 'pending'`, or "set the balance to 90 if the version is still 7" (**compare-and-set**, CAS). The first execution matches and changes the row; a duplicate finds the state already moved and updates zero rows. DynamoDB condition expressions, `If-Match` headers with ETags in HTTP, and optimistic locking columns ([[c8-optimistic-locking]]) all work this way. Conditional writes double as protection against *stale* writers, as with fencing tokens in [[d4-split-brain-fencing]].

**3. Let a unique constraint reject the duplicate.** If the operation creates something, give that something an identifier chosen *before* the first attempt (by the client, or derived from the input) and put a unique constraint on it. The second insert fails or, with `INSERT ... ON CONFLICT DO NOTHING`, quietly does nothing. A payment row whose primary key is the client's payment id cannot be created twice. See [[c12-db-unique-guards]].

**4. Remember what you have done.** When the operation's effect is not a single row, such as a call to a payment provider, an email or several writes across tables, keep a separate durable record of the identifiers already handled, and consult it before acting. For APIs this is an **idempotency key** store; for message consumers it is an **inbox** or processed-messages table. This is the most general tool and the most expensive, and the next section covers it in detail.

Techniques 3 and 4 both depend on a **stable identifier** that is the same on every attempt. The identifier must be created once, before the first attempt, and reused by every retry. A client that generates a fresh UUID inside its retry loop has defeated the whole mechanism.

## Deduplication keys and inbox tables {#d4-deduplication}

A **deduplication key** is a unique identifier attached to an operation so that the receiver can recognise a repeat of it. The receiver keeps a durable record of keys it has handled, and when a key arrives that is already in the record, it skips the work and, for APIs, returns the result it gave the first time. On the API side the key is usually called an **idempotency key** and travels in an `Idempotency-Key` HTTP header. On the messaging side the key is the message's id (or a business id inside it), and the record is called an **inbox table** or processed-messages table. Both are the numbered-cheque idea from the intuition, implemented carefully.

### Idempotency keys for APIs

The client generates a random key, typically a UUID v4, when the user *initiates* an action, for example when the checkout screen opens, and sends it with every attempt of that action:

```http title="Request with an idempotency key"
POST /v1/payments HTTP/1.1
Idempotency-Key: 4f1c2b7e-9a1d-4c3e-8b2f-51d0e6a7c913
Content-Type: application/json

{"amount": 5000, "currency": "gbp", "source": "card_123"}
```

The server's job is more subtle than "look the key up, and if absent, do the work". A correct implementation handles five cases:

1. **New key**: claim it, do the work, store the response, return it.
2. **Key already completed, same request**: return the stored response, including its status code, without doing anything.
3. **Key already used with a different request body**: this is a client bug (a reused key for a different intent). Reject it, because silently returning the old result would tell the client its new request succeeded.
4. **Key currently in progress** (a concurrent duplicate): reject it with a "try again shortly" answer, or wait for the first attempt to finish. Never run the work a second time.
5. **Key expired**: the server has forgotten it, so it is treated as new. The expiry window must be longer than any realistic retry window.

An IETF draft standardising the header (the *Idempotency-Key HTTP Header Field*, still a draft at the time of writing) suggests status codes for these: `400 Bad Request` when a required key is missing, `422 Unprocessable Content` when a key is reused with a different payload, and `409 Conflict` when a request with the same key is still being processed. Implementations vary, so document your choices. Stripe, whose API popularised the pattern, stores the status code and body of the first request that began executing, including server errors, and keeps keys for at least 24 hours.

To recognise case 3, the server stores a **fingerprint** of the request alongside the key, such as a SHA-256 hash of a canonical form of the body (sorted fields, normalised numbers) plus the method and path. Comparing fingerprints catches a client that accidentally reuses a key for a different payment.

The key must also be **scoped**. Two different customers might, by bug or malice, send the same key. Store and look up keys per authenticated principal (`(account_id, key)` as the unique pair), so one user's key can never return another user's response. Some systems also scope by endpoint.

```mermaid title="Idempotency-key decision flow"
flowchart TB
    R[Request with key K] --> L{"Row for (user, K)?"}
    L -->|no| CL["Insert row: in_progress, fingerprint"]
    CL --> W[Do the work]
    W --> S["Update row: done, status, body"]
    S --> OUT[Return response]
    L -->|yes| F{Fingerprint matches?}
    F -->|no| E422[422: key reused]
    F -->|yes| ST{Row status?}
    ST -->|in_progress| E409[409: still running]
    ST -->|done| RP[Replay stored response]
```

The important detail in this diagram is the first box on the "no" branch: the server **claims the key before doing the work**, with an insert that can only succeed once. That is what stops two concurrent duplicates from both doing the work.

### Hands-on: the race that check-then-act loses

The most common bug in idempotency code is to *check* for the key, do the work, then *save* the key. Two duplicate requests that arrive together both pass the check before either saves. The simulation runs a payment handler twice concurrently with the same key, then retries once more after both finish, then reuses the key with a different amount. `tick()` yields control, standing in for a database round trip, so the two calls interleave exactly as two server threads would.

```js title="idempotency-key-race.js"
// A payment endpoint receives the same request twice at the same moment (a client
// retried after a timeout while the first attempt was still running).
// `tick` yields to the event loop, standing in for a database round trip.
const tick = () => Promise.resolve();

function makeServer(atomicClaim) {
  const keys = new Map();   // idempotency key -> { hash, status, response }
  const charges = [];
  async function pay(key, body) {
    const hash = JSON.stringify(body);           // real systems hash a canonical form
    await tick();                                // read the key row
    const row = keys.get(key);
    if (row) {
      if (row.hash !== hash) return { status: 422, body: 'key reused with a different body' };
      if (row.status === 'in_progress') return { status: 409, body: 'original still running' };
      return row.response;                       // replay the stored answer
    }
    if (atomicClaim) {
      // INSERT ... ON CONFLICT DO NOTHING: only one caller can create the row
      if (keys.has(key)) return { status: 409, body: 'original still running' };
      keys.set(key, { hash, status: 'in_progress' });
    }
    await tick();                                // call the card network
    charges.push(body.amount);
    const response = { status: 201, body: `charge ${charges.length}` };
    await tick();                                // save the result
    keys.set(key, { hash, status: 'done', response });
    return response;
  }
  return { pay, charges };
}

async function scenario(label, atomicClaim) {
  const s = makeServer(atomicClaim);
  const body = { amount: 50, to: 'acct_7' };
  const [a, b] = await Promise.all([s.pay('k1', body), s.pay('k1', body)]);
  const late = await s.pay('k1', body);                 // retry after both finished
  const wrong = await s.pay('k1', { amount: 500, to: 'acct_7' });
  console.log(label);
  console.log('  concurrent:', a.status, a.body, '|', b.status, b.body);
  console.log('  late retry:', late.status, late.body);
  console.log('  same key, new body:', wrong.status, wrong.body);
  console.log('  card charged', s.charges.length, 'time(s)');
}
async function main() {
  await scenario('check-then-act (racy)', false);
  await scenario('atomic claim', true);
}
main();
```

```output
check-then-act (racy)
  concurrent: 201 charge 1 | 201 charge 2
  late retry: 201 charge 2
  same key, new body: 422 key reused with a different body
  card charged 2 time(s)
atomic claim
  concurrent: 201 charge 1 | 409 original still running
  late retry: 201 charge 1
  same key, new body: 422 key reused with a different body
  card charged 1 time(s)
```

In the racy version both concurrent calls read "no row", both charge the card, and the second one's save overwrites the first. Even the late retry is now wrong: it replays "charge 2", so the client has two charges and a record of only one of them. In the atomic version the second concurrent call finds the claim already in place and gets `409`; the client's retry policy waits and tries again, and the late retry correctly replays "charge 1". The mismatched body is rejected in both versions, because fingerprint checking does not depend on the race.

In a real service the atomic claim is a single statement that the database guarantees can succeed only once:

```sql title="Claiming a key atomically in PostgreSQL"
CREATE TABLE idempotency_keys (
  account_id   bigint      NOT NULL,
  key          text        NOT NULL,
  fingerprint  bytea       NOT NULL,
  status       text        NOT NULL,          -- 'in_progress' | 'done'
  response     jsonb,
  locked_until timestamptz,                   -- lets a crashed attempt be retried
  created_at   timestamptz NOT NULL DEFAULT now(),
  PRIMARY KEY (account_id, key)
);

-- Returns a row only for the caller that created the claim.
INSERT INTO idempotency_keys (account_id, key, fingerprint, status, locked_until)
VALUES ($1, $2, $3, 'in_progress', now() + interval '60 seconds')
ON CONFLICT (account_id, key) DO NOTHING
RETURNING key;
```

If `RETURNING` gives back a row, this request owns the key. If not, the code reads the existing row and follows the decision flow above. The `locked_until` column handles a case the simulation skipped: the first attempt crashes after claiming the key and never finishes. Without an expiry on the claim, every retry would get `409` forever. With it, a retry after the lock expires may take over the claim, which is safe only if the work itself can be safely resumed or repeated, as the next section discusses.

### Where the record lives: atomicity with the work

The idempotency record protects the work only if the two cannot get out of step. There are three situations, from easiest to hardest.

**The work is local database writes.** Put the claim, the business writes and the stored response in **one database transaction**. Either all commit or none do. A crash before commit leaves no claim, so the retry does the work fresh. This is the ideal case and the reason to keep idempotency records in the same database as the data they protect, rather than in a separate cache.

**The work calls an external system that accepts its own idempotency key.** Payment providers such as Stripe and Adyen accept an idempotency key on their API. Derive the downstream key from your own key (for example, your key itself, or `payment:{your_key}`) so that if your service crashes after calling the provider and retries, the provider deduplicates the second call. Passing the key down the chain is what makes a multi-hop flow idempotent end to end.

**The work calls an external system with no idempotency support.** Sending an SMS through a provider that has no dedup, or calling a legacy partner API, cannot be made perfectly idempotent. The best you can do is record your *intent* before the call, record the *outcome* after it, and on a retry that finds an intent with no outcome, **ask** the external system what happened (query by a reference you sent) before deciding whether to call again. When the external system cannot be queried either, you must choose between possible loss and possible duplication, which is the at-most-once versus at-least-once choice again, made consciously for that one call.

### Inbox tables for message consumers

A message consumer has the same problem with a different shape. Each message carries a unique id assigned by the producer (or the consumer derives one, such as `topic-partition-offset` for Kafka, which is unique as long as the topic is not recreated). The consumer keeps an **inbox table** of ids it has processed, and in one transaction it inserts the id and performs its writes:

```sql title="An idempotent consumer with an inbox table"
CREATE TABLE inbox (
  consumer     text        NOT NULL,         -- one consumer's dedup is not another's
  message_id   text        NOT NULL,
  processed_at timestamptz NOT NULL DEFAULT now(),
  PRIMARY KEY (consumer, message_id)
);

BEGIN;
INSERT INTO inbox (consumer, message_id) VALUES ('billing', $1)
  ON CONFLICT DO NOTHING;
-- If the insert affected 0 rows, this message was already handled: ROLLBACK and ack.
UPDATE accounts SET balance = balance - $2 WHERE id = $3;
INSERT INTO ledger (message_id, account_id, amount) VALUES ($1, $3, -$2);
COMMIT;
-- ack the message only after COMMIT succeeds
```

The `consumer` column matters: the billing service and the email service both consume `OrderPlaced`, and each must track its own progress. The ack comes after the commit, so this is at-least-once delivery with effectively-once effects. The pairing of an inbox on the consumer with an **outbox** on the producer, which makes publishing atomic with the producer's own writes, is covered in [[d4-outbox-cdc]].

### Producer-side deduplication

Duplicates can also be stopped at the broker. **Kafka's idempotent producer** (on by default since Kafka 3.0 via `enable.idempotence=true`) gives each producer a producer id and numbers its records per partition; the broker discards a record whose sequence number it has already written, which removes duplicates caused by the producer's *internal* retries after a lost acknowledgement. It does not help when the application itself calls `send` twice, for example after its own process restarts. **SQS FIFO** queues deduplicate sends with the same deduplication id within five minutes. Both are useful, both are narrow: they remove one source of duplicates, not all of them, so consumers still deduplicate.

### How long to remember: windows and storage

Keys cannot be kept forever, so every dedup store has a **window**: the time after which a key is forgotten. The window must exceed the longest gap between an original attempt and its last retry, including retries after outages, DLQ replays and a mobile app that comes back online the next morning. Common choices are 24 hours for API keys, and for consumers somewhat longer than the broker's retention, since a replay from the start of a topic re-delivers everything the topic still holds.

A worked estimate shows the store is affordable. Assumptions: 2,000 payment requests per second at peak, an average of 800 per second over the day, a 24-hour window, and about 600 bytes per row (key, fingerprint, a stored JSON response, timestamps and index overhead).

- Keys per day: 800 × 86,400 ≈ **69 million rows**.
- Storage: 69 million × 600 bytes ≈ **41 GB** for the live window. Comfortable for one PostgreSQL instance, though deleting 69 million rows a day one by one is not; partition the table by day and drop yesterday's partition instead ([[d5-retention]]).
- Writes: each request adds an insert and an update, so about 4,000 extra row writes per second at peak, in the same transactions as the business writes. This is the real cost, and it is why high-volume systems sometimes put a fast first-line check in Redis (`SET key value NX EX 86400`) in front of the database, while still keeping the authoritative unique constraint in the database.

> [!WARNING] A cache is not a dedup store
> A Redis `SET NX` alone is a weak guard: if Redis loses the key (eviction under memory pressure, failover to a replica that had not received it, a restart without persistence), a duplicate slips through. And because Redis and your database are separate systems, a crash between the Redis claim and the database commit can leave a claim with no work, blocking retries until the key expires. Use the cache to make the common case fast, and the database's unique constraint as the guarantee.

```quiz
Q: A mobile client generates an idempotency key inside its retry helper, like `retry(() => post('/orders', body, { 'Idempotency-Key': uuid() }))`. The server implements keys perfectly. What happens when the first attempt's response is lost?
- [ ] The server recognises the retry and returns the stored response
- [x] Each attempt carries a new key, so the server sees two unrelated requests and creates two orders
- [ ] The server rejects the retry with 422 because the fingerprint matches a different key
- [ ] The server returns 409 because the first order is still in progress
> The key is only useful if every attempt of the same intent carries the same key. Generating it inside the function that the retry helper calls produces a fresh UUID per attempt, so the server has no way to link them. The key must be created once, when the user starts the action (for example when the checkout screen loads or the button is first pressed), stored, and reused for every retry of that action.
```

## Retries and non-idempotent side effects {#d4-retries-side-effects}

A **retry** is sending the same request again after an attempt failed or timed out. Retries are how distributed systems survive the constant trickle of transient faults: a dropped connection, a pod restarted by a deploy, a brief overload. They are also a machine for creating duplicates, because the most common trigger for a retry, a timeout, is exactly the case where the client does not know whether the first attempt worked. This section is about retrying safely: which failures to retry, how to space retries out, how many to allow, and how to handle side effects that cannot be made idempotent.

### Hands-on: the money a retry creates

The simulation has 1,000 clients each adding $10 to a wallet over a network that loses 10% of requests on the way in and 20% of responses on the way back. When a response is lost, the server *did* apply the change. Clients retry up to four times. The first server applies every request it receives; the second remembers request ids. Each client creates its request id once and reuses it on every retry.

```js title="retry-side-effects.js"
// 1,000 clients each try to add $10 to a wallet over a flaky network.
// 10% of requests are lost on the way in; 20% of responses are lost on the way back
// (the server DID apply the change). Clients retry up to 4 times on timeout.
function mulberry32(seed) {
  return () => {
    seed |= 0; seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const CLIENTS = 1000, MAX_ATTEMPTS = 5;

function run(label, handler) {
  const rand = mulberry32(7);
  const server = { balance: 0, seen: new Set() };
  let gaveUp = 0, attempts = 0;
  for (let c = 0; c < CLIENTS; c++) {
    const requestId = `req-${c}`;           // generated ONCE, reused by every retry
    let ok = false;
    for (let a = 1; a <= MAX_ATTEMPTS && !ok; a++) {
      attempts++;
      if (rand() < 0.10) continue;          // request lost: server never saw it
      handler(server, requestId, 10);       // server applies the operation
      if (rand() < 0.20) continue;          // response lost: client times out
      ok = true;
    }
    if (!ok) gaveUp++;
  }
  const expected = (CLIENTS - gaveUp) * 10;
  console.log(`${label.padEnd(22)} balance ${server.balance} | clients told OK ` +
    `${CLIENTS - gaveUp} | extra money ${server.balance - expected} | attempts ${attempts}`);
}

// 1. Blind increment: every arrival adds money.
run('increment', (s, id, amt) => { s.balance += amt; });
// 2. Same increment, but the server remembers request ids it has applied.
run('increment + request id', (s, id, amt) => {
  if (s.seen.has(id)) return;
  s.seen.add(id); s.balance += amt;
});
```

```output
increment              balance 12360 | clients told OK 998 | extra money 2380 | attempts 1376
increment + request id balance 10000 | clients told OK 998 | extra money 20 | attempts 1376
```

Two lessons hide in these four numbers.

The first is the obvious one: blind retries of a non-idempotent increment created $2,380 out of thin air, an error of almost 24%, from a network that is flaky but nowhere near broken. Every lost response turned into an extra deposit.

The second is subtler and is the reason this section exists. Even the idempotent server shows $20 of "extra money": two clients gave up after five attempts and reported failure to their users, yet the server applied their deposits. **A client that gives up does not know the operation failed.** "We tried five times and never heard back" is still the unknown outcome, not a failure. The correct response is to surface it as "pending, check status", keep the request id, and either retry later or query the server's status endpoint with that id. Showing the user "Payment failed, please try again" invites them to start a *new* intent with a *new* key, which is how real systems double-charge customers whose first payment actually went through.

### What to retry

Not every failure deserves a retry. Retrying the wrong ones wastes capacity and can make an outage worse.

| Failure | Retry? | Reason |
|---|---|---|
| Connection refused, connection reset before the request was sent | Yes | The server did not receive it |
| Timeout waiting for the response | Only if the operation is idempotent | The server may have done the work |
| `503 Service Unavailable`, `429 Too Many Requests` | Yes, after the delay in `Retry-After` if present | The server is asking you to come back |
| `500 Internal Server Error` | Usually, if idempotent | May be transient; may also be a bug that will fail every time |
| `400`, `401`, `403`, `404`, `422` | No | The request itself is wrong; it will fail identically |
| `409 Conflict` from an idempotency-key store ("still in progress") | Yes, after a short wait | The original is still running |

The timeout row is the one that matters for this lesson. HTTP client libraries often retry only idempotent methods automatically for this reason; for example, many default to retrying `GET`, `PUT` and `DELETE` but not `POST`. Adding an idempotency key to a `POST` is what lets you add it to the retryable list. See [[c12-retryable-errors]] and [[c4-http-retries]].

### How to space retries: backoff and jitter

Retrying immediately turns a struggling server's problem into a crisis: if a server slows down because it is overloaded, every client timing out and retrying at once doubles its load. **Exponential backoff** waits longer after each failure (for example 100 ms, 200 ms, 400 ms, 800 ms, up to a cap), and **jitter** randomises each wait so that thousands of clients that failed at the same moment do not retry at the same moment. A common choice, "full jitter", waits a random time between zero and the exponential value. See [[c12-exponential-backoff]] for the mechanics.

### How many: retry amplification

Retries compound across layers. Suppose a mobile app retries 3 times, its API gateway retries 3 times, and the gateway calls an order service that retries its database call 3 times. If the database becomes unavailable, one user tap becomes up to 4 × 4 × 4 = **64 database attempts** (one original plus three retries at each of three layers). A small outage at the bottom becomes a 64-fold load spike exactly when the bottom layer is least able to cope.

A worked estimate makes this concrete. Assume 2,000 user requests per second, the three-layer stack above, and a database that starts failing every call.

- Without retries: 2,000 database calls per second, all failing quickly.
- With 3 retries at each layer and no budget: up to 2,000 × 64 = **128,000** calls per second, roughly 64 times normal load, hitting a database that is already in trouble and likely keeping it down after the original cause is fixed.
- With retries **only at the outermost layer** (inner layers fail fast) and a **retry budget** that caps retries at 10% of traffic: at most about 2,000 × 1.1 = **2,200** calls per second.

The rules that follow are standard in production systems: retry at one layer (usually the one closest to the user or the one that holds the idempotency key), cap retries with a budget or token bucket so they can never exceed a fraction of normal traffic ([[c12-retry-budgets]]), and stop retrying entirely while a circuit breaker is open ([[c12-breaker-vs-retry]]). Each retry also needs its own **deadline**: a request whose caller gave up 2 seconds ago should not still be retrying ([[c12-deadline-propagation]]).

### Side effects that cannot be made idempotent

Some effects have no key, no condition and no unique row: an SMS through a provider with no dedup, a physical action like dispensing cash, a webhook to a partner that only appends. For these, three practical patterns remain.

**Order the steps so the risky effect comes last and is recorded first.** Write your intent ("sending SMS for order 42, attempt reference X") in a durable record, perform the effect, then mark it done. On a retry that finds the intent but no "done" mark, you know you are in the uncertain window and can apply a specific policy for this effect rather than blindly repeating.

**Ask before repeating.** If the external system lets you query by a reference you supplied, a retry in the uncertain window first asks "did reference X happen?" and acts only on "no". This is how robust payment integrations handle provider timeouts even when the provider supports keys: the status query is the source of truth.

**Choose the cheaper failure deliberately.** For a "your order has shipped" email, a rare duplicate is harmless and a rare loss is annoying, so at-least-once is right. For a "transfer £5,000" instruction to a bank with no idempotency, a duplicate is a disaster and a delay is recoverable, so you send at most once, and route anything uncertain to a human or a reconciliation job that compares your records with the bank's statement ([[d10-payment-reconciliation]]).

> [!MISTAKE] Doing the side effect before recording the key
> A handler that charges the card, then inserts the idempotency row in a separate step, has a crash window between the two. If the process dies there, the retry finds no row and charges again. Claim the key first (or in the same transaction as local writes), pass a derived key to any downstream API that accepts one, and record the outcome last. The order of these three steps is the whole correctness argument.

```quiz
Q: A checkout service retries its call to the payment provider up to 3 times on timeout. After 3 timeouts it shows the user "Payment failed" and lets them press Pay again, which creates a new idempotency key. What is the risk, and the fix?
- [ ] No risk, because the provider deduplicates every request automatically
- [ ] The risk is too many retries; the fix is to reduce to 1 retry
- [x] Some of the "failed" payments actually succeeded, so pressing Pay again charges twice; the fix is to show "pending", query the provider by the original key or reference, and only allow a new attempt once the first is confirmed failed
- [ ] The risk is that the provider bans the merchant; the fix is exponential backoff
> Timeouts are unknown outcomes. A charge whose response was lost three times may well have succeeded, and a new key tells the provider "this is a different payment". The service should keep the original key, mark the order as pending, resolve the outcome by querying the provider (or waiting for its webhook), and only then either confirm the order or allow a genuinely new attempt. Backoff and fewer retries reduce load, but they do not fix the double charge.
```

## Ordering, duplicates and consumer correctness {#d4-ordering-duplicates}

A consumer is **correct** when the state it builds is the state that the events describe, no matter how the pipeline delivered them. Duplicates are only one way delivery differs from the ideal. Events can also arrive **out of order**: an order's `Shipped` event can reach a consumer before its `Paid` event. This section explains where reordering comes from, why deduplication alone does not fix it, and the three guards a consumer can use.

### Where reordering comes from

Reordering is not a sign of a broken broker. It falls out of the same mechanisms that give scale and reliability:

- **Parallel consumers.** An unordered queue (SQS standard, a RabbitMQ queue with several consumers, a worker pool) hands consecutive messages to different workers. A slow worker finishes message 1 after a fast worker finishes message 2.
- **Retries.** Message 1 fails and goes back on the queue (or to a retry topic) while message 2 succeeds. When message 1 is retried, it is processed after message 2.
- **Several producers.** Two services, or two instances of one service, publish events about the same entity. There is no single clock ordering their sends.
- **Partitioning by the wrong key.** Kafka preserves order only within a partition. If an order's events are keyed by something other than the order id (or not keyed at all), they spread across partitions and lose relative order. See [[d5-ordering-partitions]].

Kafka's within-partition ordering is the strongest common guarantee: records with the same key go to the same partition, and a single consumer in a group reads that partition in order. But even this has a catch. A producer with `max.in.flight.requests.per.connection` above 1 and retries enabled could historically reorder records when an earlier batch failed and was retried after a later one succeeded; the idempotent producer prevents this by using sequence numbers (it allows up to 5 in-flight requests while preserving order). And as soon as the consumer hands records from one partition to a thread pool, the order is gone again.

### Hands-on: three consumers, one disordered stream

The simulation generates 500 orders, each emitting four status events in order (created, paid, shipped, delivered, with versions 1 to 4). The pipeline adds random delays that reorder some events and duplicates 5% of them. Three consumers build each order's current status:

- **last arrival**: apply every event as it arrives;
- **version guard**: apply an event only if its version is newer than the stored one;
- **sequence buffer**: apply only the *next expected* version, and park early arrivals until the gap is filled.

```js title="ordering-guards.js"
// 500 orders each emit four status events in order: created(1), paid(2),
// shipped(3), delivered(4). The pipeline reorders some (retries, parallel
// consumers) and duplicates 5%. Three consumers build the order's status.
function mulberry32(seed) {
  return () => {
    seed |= 0; seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const rand = mulberry32(11);
const STATUS = ['', 'created', 'paid', 'shipped', 'delivered'];
const stream = [];
for (let o = 0; o < 500; o++) {
  for (let v = 1; v <= 4; v++) {
    const at = o * 10 + v * 2 + rand() * 7;   // jitter of up to 7 ticks reorders some
    stream.push({ order: o, version: v, at });
    if (rand() < 0.05) stream.push({ order: o, version: v, at: at + rand() * 20 });
  }
}
stream.sort((a, b) => a.at - b.at);           // arrival order at the consumer

function consume(label, apply) {
  const state = new Map();
  let illegal = 0;
  for (const e of stream) if (apply(state, e) === 'illegal') illegal++;
  let wrong = 0;
  for (let o = 0; o < 500; o++) if ((state.get(o)?.version ?? 0) !== 4) wrong++;
  console.log(`${label.padEnd(16)} wrong final status ${String(wrong).padStart(3)} | ` +
    `illegal jumps applied ${illegal}`);
}

// Naive: last event to arrive wins.
consume('last arrival', (s, e) => {
  const cur = s.get(e.order)?.version ?? 0;
  s.set(e.order, { version: e.version });
  if (e.version !== cur + 1) return 'illegal';
});
// Version guard: ignore anything not newer than what we have (drops stale + dups).
consume('version guard', (s, e) => {
  const cur = s.get(e.order)?.version ?? 0;
  if (e.version <= cur) return;
  s.set(e.order, { version: e.version });
  if (e.version !== cur + 1) return 'illegal';  // skipped a step (e.g. paid missing)
});
// Sequence buffer: apply only the next expected version; park early arrivals.
consume('sequence buffer', (s, e) => {
  const st = s.get(e.order) ?? { version: 0, parked: new Map() };
  s.set(e.order, st);
  if (e.version <= st.version) return;          // duplicate or stale
  st.parked.set(e.version, e);
  while (st.parked.has(st.version + 1)) { st.parked.delete(st.version + 1); st.version++; }
});
console.log('events delivered:', stream.length, 'for', 500 * 4, 'distinct events');
```

```output
last arrival     wrong final status 185 | illegal jumps applied 1058
version guard    wrong final status   0 | illegal jumps applied 374
sequence buffer  wrong final status   0 | illegal jumps applied 0
events delivered: 2101 for 2000 distinct events
```

**Last arrival** ends with 185 of 500 orders in the wrong final state: an order that was delivered shows as "paid" because the late `Paid` event (or a late duplicate) overwrote `Delivered`. Deduplicating by event id would not fix this; most of these are not duplicates at all, only old events arriving late.

**Version guard** gets every final state right, because a stale event can never overwrite a newer one. This is the right guard when the consumer only needs the **latest state**, as a search index, a cache or a read model does. But it applied 374 "illegal jumps", such as going straight from `created` to `shipped`, and then discarded the late `Paid` event. If the consumer's job is to *react to each transition* (send the "payment received" email, start fulfilment only after payment), the version guard silently skips work.

**Sequence buffer** applies every transition exactly once and in order, at the cost of memory for parked events and a question the simulation does not answer: what to do if a gap never fills because an event was lost. Real implementations park with a timeout, then alert, fetch the missing state from the source service, or route the entity to a DLQ.

### Choosing a guard

| Guard | Handles duplicates | Handles reordering | Preserves every transition | Cost | Choose this when... |
|---|---|---|---|---|---|
| Dedup by event id only | Yes | No | Yes, but in the wrong order | An inbox row per event | Events are independent (each is its own fact) |
| Version / timestamp guard | Yes (older or equal is ignored) | Yes, for latest state | No | One version column | You keep a projection of current state |
| Sequence buffer per entity | Yes | Yes | Yes | Memory, gap timeouts, tooling | Downstream actions depend on each step |
| Commutative operations | Needs dedup too | Yes, by design | Yes | Redesigning the data | The state can be a set, a max, or a sum of uniquely identified items |
| Single ordered partition per entity | Needs dedup too | Yes, if the whole path stays ordered | Yes | Throughput limited per key; no parallelism within a key | Per-entity order matters and keys are many and evenly spread |

The version must come from the **source of truth**, such as the row's version column in the producer's database, a per-entity sequence number or the log position, not from the consumer's clock or the producer's wall clock. Two machines' clocks disagree by milliseconds or more ([[d4-consensus]] discusses why), so "newer timestamp wins" can let an older event win.

**Commutative** operations deserve a closer look because they dissolve the problem rather than guard against it. If the state is "the set of payment ids applied to this invoice", adding payment B then A gives the same set as A then B, and adding A twice does nothing. The balance is computed by summing the set. That is why ledgers are modelled as append-only lists of uniquely identified entries rather than a single mutable balance: the entries can arrive in any order and be deduplicated by id. Data types built around this idea (CRDTs) appear in [[d4-replication]].

### Correctness under parallelism

Scaling a consumer usually means more parallelism, and more parallelism means more reordering. The standard compromise keeps order where it matters and parallelism everywhere else: **partition by entity id** so that all events for one order land on one partition, process one partition at a time per consumer, and scale by adding partitions (more orders in parallel), not threads per partition. If a single partition's throughput is not enough, process records in parallel *across keys* but serially *within a key* (a per-key queue inside the consumer). This is also what [[c11-key-affinity]] describes for Kafka.

> [!TIP] Make the event carry enough to be applied alone
> An event that says "status changed" forces the consumer to fetch the current status from the producer, which may already have moved on. An event that carries the entity's id, its new state and its version can be applied, guarded and deduplicated without any other call. Self-contained events are easier to make correct.

```quiz
Q: A search-indexing consumer receives `ProductUpdated` events (full product document plus the row's version number) from an unordered queue with several workers. Occasionally the index shows an older price than the database. What is the simplest correct fix?
- [ ] Deduplicate events by event id with an inbox table
- [ ] Switch to a single worker so events are processed in arrival order
- [x] Write to the index only if the event's version is greater than the version already stored for that product (a conditional write)
- [ ] Add a sequence buffer that parks events until every earlier version has arrived
> The index only needs the latest state, and each event carries the whole document with its version, so a version guard is exactly right: a late, older event is ignored. Dedup by event id does nothing here because the stale events are not duplicates. A single worker still processes the queue's delivery order, which is not the publish order once retries happen. A sequence buffer would also work but is far more complex than needed, since no step in between has to be applied.
```

## Why "exactly once" has a scope {#d4-exactly-once-scope}

"Exactly once" is a phrase that ends arguments in design meetings and starts incidents in production. Some systems really do offer **exactly-once semantics**, but every such guarantee holds only inside a boundary: a set of systems whose state can be changed in one atomic step. Inside the boundary, each input's effect is applied once even when processing is retried. Outside it, at the first email, HTTP call or separate database, the old choice between at-most-once and at-least-once returns. Understanding a guarantee means knowing where its boundary is.

### The pattern underneath every exactly-once guarantee

Every real exactly-once mechanism has the same structure. A processor reads input from some position, computes, writes output, and records its new input position. If the **output and the position are committed atomically**, a crash at any moment leaves them consistent: either both reflect the input (so the restart continues after it) or neither does (so the restart processes it fresh, and the half-finished attempt left nothing behind). Redelivery still happens; it cannot produce a second effect.

**Kafka transactions** apply this to read-process-write pipelines whose input and output are both Kafka topics. A producer with a `transactional.id` writes its output records *and* the consumer group's new offsets in one transaction; downstream consumers configured with `isolation.level=read_committed` see the output only if the transaction committed. Combined with the idempotent producer and fencing of "zombie" instances that still use an old transactional id, this gives exactly-once processing from topic to topic. Kafka Streams turns it on with `processing.guarantee=exactly_once_v2`. See [[c11-eos-transactions]].

**Apache Flink** checkpoints the state of every operator and the source positions consistently (using barriers that flow through the job, a version of the Chandy–Lamport snapshot algorithm). After a failure it rolls everything back to the last checkpoint and replays. That makes Flink's *internal state* exactly-once. For the *output* to be exactly-once too, the sink must either be idempotent or take part in the checkpoint via a two-phase commit, as Flink's Kafka sink does with Kafka transactions.

**A consumer that stores its offset in its own database** achieves the same thing with plain SQL: write the results and the new offset in one database transaction, and on startup read the offset from the database rather than from Kafka.

### Hands-on: the boundary in action

The simulation runs a consumer over 5,000 payment records. For each record it adds the amount to a running total in its database and emails a receipt. It crashes on 2% of records at a random point and resumes from its last saved offset. In one run the offset is committed to the broker *separately* after the email; in the other it is saved in the *same database transaction* as the total.

```js title="exactly-once-scope.js"
// A consumer reads 5,000 payment records from a log, adds each amount to a
// running total in its database, and emails a receipt. It crashes 2% of the time
// at a random point and restarts from the last offset it saved.
function mulberry32(seed) {
  return () => {
    seed |= 0; seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const LOG = Array.from({ length: 5000 }, (_, i) => ({ offset: i, amount: 1 }));

function run(label, offsetInSameTxn) {
  const rand = mulberry32(3);
  const db = { total: 0, offset: 0 };   // durable state in the consumer's database
  let brokerOffset = 0;                 // offset saved in the broker (separate system)
  let emails = 0, crashes = 0;
  let pos = 0;                          // where the restarted consumer resumes
  while (pos < LOG.length) {
    const rec = LOG[pos];
    const crashAt = rand() < 0.02 ? 1 + Math.floor(rand() * 3) : 0; // 1..3
    // step 1: one database transaction
    if (offsetInSameTxn) { db.total += rec.amount; db.offset = pos + 1; }
    else db.total += rec.amount;
    if (crashAt === 1) { crashes++; pos = offsetInSameTxn ? db.offset : brokerOffset; continue; }
    // step 2: side effect outside the database
    emails++;
    if (crashAt === 2) { crashes++; pos = offsetInSameTxn ? db.offset : brokerOffset; continue; }
    // step 3: (separate mode only) commit the offset to the broker
    if (!offsetInSameTxn) brokerOffset = pos + 1;
    pos++;
  }
  console.log(`${label.padEnd(26)} total ${db.total} (expected 5000) | ` +
    `receipts ${emails} | crashes ${crashes}`);
}
run('offset committed separately', false);
run('offset in same transaction', true);
```

```output
offset committed separately total 5069 (expected 5000) | receipts 5036 | crashes 69
offset in same transaction total 5000 (expected 5000) | receipts 4968 | crashes 67
```

With the offset committed separately, the database total is 69 too high and 36 customers received two receipts: plain at-least-once. With the offset in the same transaction, the **total is exactly right**: the database effect is exactly-once. But look at the receipts: 4,968, which means **32 customers received none**. The crash after the transaction but before the email left the offset already advanced, so the restart skipped the email. Making the database exactly-once did not make the email exactly-once; it moved the email from at-least-once to at-most-once. The email is outside the boundary.

The fix is not to pull the email inside (an SMTP server cannot join a database transaction) but to treat it as its own at-least-once step with its own dedup: in the same database transaction, write an "email owed for payment P" row (an outbox entry, [[d4-outbox-cdc]]), and have a separate sender deliver owed emails, marking each sent. The sender may occasionally send twice after a crash, and the email provider's own idempotency or a "sent" check narrows that to a tiny window.

```mermaid title="The boundary of an exactly-once guarantee"
flowchart LR
    subgraph B["Inside: one atomic commit"]
        IN[Input offset] --- ST[State and output]
    end
    SRC[(Source log)] --> B
    B --> EM[Email provider]
    B --> API[Partner API]
    B --> DB2[(Another database)]
```

Everything inside the box commits together and gets exactly-once effects. Each arrow leaving the box is a separate system, and each one needs its own idempotency: a key the receiver honours, a dedup table on the receiver's side, or a conscious acceptance of rare loss or duplication.

### Reading vendor claims

When a product says "exactly once", ask three questions. **Exactly once from where to where?** Kafka's guarantee is topic to topic; a Kafka consumer writing to PostgreSQL is outside it unless the offset goes into PostgreSQL. **Exactly once delivery or exactly once effect?** Delivery more than once is unavoidable in general; effect once is achievable within a boundary. **What happens on the edges?** Producers sending into the system (is the producer idempotent?) and consumers acting outside it (are their effects idempotent?) are where duplicates sneak back in.

> [!INTERVIEW] The one-sentence answer
> "Exactly-once delivery isn't possible over an unreliable network, but exactly-once *effect* is, within a boundary where the effect and the record of having processed the input commit atomically; everything that crosses that boundary, such as an external API, an email or another database, needs its own idempotency key or dedup." Interviewers listen for the word *boundary*.

```quiz
Q: A Kafka Streams application runs with `processing.guarantee=exactly_once_v2`. For each input record it updates a state store, writes an output record to a topic, and calls a partner's REST API to notify them. Which of these effects are covered by the exactly-once guarantee?
- [ ] All three, because exactly-once mode applies to the whole application
- [x] The state store update and the output record, but not the REST call, which can repeat after a failure and needs its own idempotency key
- [ ] Only the output record; state stores are at-least-once
- [ ] None; exactly_once_v2 only removes duplicate producer sends
> Kafka Streams' exactly-once mode commits state store changelog writes, output records and input offsets in one Kafka transaction, so all three Kafka-side effects are applied once. The REST call happens outside that transaction: if the task fails after calling the partner and before the transaction commits, the input is reprocessed and the partner is called again. Pass a stable key (for example derived from the input record's topic, partition and offset) so the partner can deduplicate, or move the call to a separate consumer of the output topic with its own dedup.
```

## Failure walkthroughs

Each walkthrough follows one fault through an idempotent payment flow: a client with an idempotency key, an API that claims the key in PostgreSQL in the same transaction as its ledger writes, a call to a payment provider that accepts a derived key, and an outbox event consumed by an email service with an inbox table.

### The API process crashes after charging the provider, before committing

1. The API claims key K (inside an open transaction), calls the provider with derived key `pay:K`, and the provider charges the card.
2. The API process is killed before `COMMIT`. PostgreSQL rolls back the transaction, so the claim on K disappears with it.
3. The client times out and retries with K. The API finds no row, claims K again and calls the provider with `pay:K` again.
4. The provider recognises `pay:K` and returns the *original* charge instead of creating a new one. The API commits the claim, the ledger entry and the stored response.

The customer is charged once. Notice what made this safe: the downstream key was *derived* from the client's key, so the second call was recognisably the same intent. Had the API generated a fresh provider key per attempt, step 3 would have charged twice. If the provider did *not* support keys, the API would instead commit an "intent" row before calling and, on finding an intent without an outcome, query the provider by reference before calling again.

### The idempotency store is unavailable

If the key table lives in the same PostgreSQL as the ledger, "the store is down" means "the database is down", and the API returns `503` with nothing written: correct and simple. If the keys live in a separate Redis that is down, the API must choose: **fail closed** (reject payments until Redis returns, losing availability) or **fail open** (process without dedup, risking duplicates). For money, fail closed, or fall back to the database's unique constraint as the guarantee. This is one more reason to keep the authoritative record next to the data.

### A key expires before a very late retry

A mobile client queues a payment while offline and retries 30 hours later, after the 24-hour key window. The server has forgotten K and treats the retry as new, so if the first attempt had succeeded, the customer is charged twice. Defences, in order of strength: a natural unique key on the business object (the order id can only be paid once, so the ledger rejects a second payment for it regardless of keys); a key window sized to the client's real retry horizon; and clients that refuse to retry an intent older than the server's window, asking the user to check status instead.

### The email consumer crashes after sending, before committing its inbox row

1. The email service receives `OrderPaid(P)`, sends the receipt through the email provider, then crashes before inserting `P` into its inbox and committing.
2. The broker redelivers `OrderPaid(P)`. The inbox has no `P`, so the receipt is sent again.

This is the boundary problem from the previous section: the email provider is outside the consumer's transaction. The result is a rare duplicate email, which is usually acceptable. If it is not, pass `P` as the provider's idempotency or message-id header where supported, so the provider drops the second send.

## Worked design: an idempotent transfer API

A wallet service must let users send money to each other from mobile apps on unreliable networks. Requirements: no transfer may ever happen twice; a retry within 24 hours must return the original result; peak load is 2,000 transfers per second, with an average of 500 per second over a day; about 2% of requests are retried.

**API.** `POST /v1/transfers` with `Idempotency-Key` (required, a UUID generated when the user opens the confirm screen) and body `{from, to, amount, currency}`. Responses: `201` with the transfer, `409` if the key is in progress, `422` if the key was used with a different body, and `GET /v1/transfers?idempotency_key=K` so clients can resolve unknown outcomes.

**Data model.** `idempotency_keys(account_id, key, fingerprint, status, response, locked_until, created_at)` with primary key `(account_id, key)`, partitioned by day; `transfers(id, idempotency_key UNIQUE, from, to, amount, created_at)`; `ledger_entries(transfer_id, account_id, amount)`. The unique constraint on `transfers.idempotency_key` is a second, independent guard.

**Flow.** In one transaction: claim the key, check the balance (`SELECT ... FOR UPDATE` on the sender's account), insert the transfer and two ledger entries, store the response, mark the key done, and write an outbox row for `TransferCompleted`. Commit, then return.

**Estimates.**

- Key rows per day: 500 × 86,400 ≈ 43 million; at about 500 bytes each, **≈ 22 GB** for a one-day window, dropped by daily partition.
- Extra writes: claim plus completion ≈ 2 row writes per transfer, ≈ 4,000 per second at peak, all inside transactions that already write the ledger.
- Retries: 2% of 2,000 ≈ 40 per second at peak hit the replay path, each a single primary-key read.
- Hot accounts: a popular merchant receiving thousands of transfers per second serialises on its row lock; that bottleneck is about the ledger design (see [[d10-wallet-ledger-balance]]), not about idempotency.

**Failure handling.** Walkthroughs above apply. A background job finds keys stuck `in_progress` past `locked_until`, checks whether a transfer row exists for them and repairs the key's status, so clients never see `409` indefinitely.

## In real systems

- **Payment APIs.** Stripe, Adyen, Square and PayPal all accept an idempotency key on requests that create or change money movements; Stripe's documentation describes saving the first result for a key and comparing parameters on reuse. Card networks themselves deduplicate on transaction references. Internally, payment companies also treat the ledger's unique constraints as the final guard. See [[d10-payment-idempotency]].
- **Cloud APIs.** AWS EC2's `RunInstances` takes a `ClientToken`; many AWS and Google Cloud create operations accept a request id for the same purpose, so an automation tool that retries does not launch two fleets.
- **Messaging.** Kafka offers the idempotent producer and transactions; SQS FIFO offers a 5-minute deduplication window; teams consuming either still build inbox tables, because neither covers a consumer's external effects.
- **Stream processors.** Flink and Kafka Streams provide exactly-once state, and document which sinks extend that to output.
- **Webhooks.** Stripe retries failed webhook deliveries for days and documents that an endpoint may receive the same event more than once; GitHub attaches a unique delivery id to each webhook and lets failed deliveries be redelivered. Receivers are expected to deduplicate on the event or delivery id and to respond quickly, doing the work asynchronously, because a slow handler looks like a failed delivery.

## Trade-offs and alternatives

| Approach | Latency cost | Consistency it gives | Storage and complexity | Behaviour when its store fails | Choose this when... |
|---|---|---|---|---|---|
| Natural idempotency (set state, conditional update) | None | Exact, per entity | None | Nothing extra to fail | The operation can be phrased as a state or a guarded transition |
| Unique constraint on a client-chosen id | One index check | Exact, per created object | One unique index | Same as the database | The operation creates one row you can name in advance |
| Idempotency key table in the same database | 1–2 extra writes in the transaction | Exact, with response replay | A table, a window, cleanup | Same as the database | APIs that clients retry automatically, especially money |
| Key in Redis in front of the database | Sub-millisecond check | Best effort unless backed by a database constraint | Two systems to keep consistent | Fail open (duplicates) or closed (outage) | Very high volume, with a database constraint behind it |
| Inbox table for consumers | 1 extra write per message | Exactly-once effect within the consumer's database | A table and a window | Same as the database | Any consumer whose effect matters |
| Broker transactions (Kafka EOS) | Transaction commit per batch, tens of milliseconds | Exactly-once from topic to topic | Broker configuration, transactional ids, `read_committed` consumers | Stalls until the broker recovers | Stream processing where input and output are Kafka |
| Accept duplicates | None | At-least-once | None | Not applicable | Effects are harmless when repeated (cache refresh, analytics with tolerance) |

The general guidance: push idempotency as close to the data as possible (natural idempotency and constraints first), add a key table where an operation spans several writes or calls an external system, and use broker-level guarantees as an optimisation for pipelines that stay inside the broker, never as a replacement for idempotent consumers.

## Common mistakes

**Assuming the broker delivers once.** Every mainstream broker can deliver a message more than once. Fix: write every consumer as if each message arrives twice, and test it that way by replaying a batch in staging.

**Generating the idempotency key per attempt.** A key created inside the retry loop links nothing. Fix: create it once per user intent, persist it on the client, and reuse it.

**Check, then act, then record.** Two concurrent duplicates both pass the check. Fix: claim the key with an atomic insert before doing the work.

**Storing the key in a different system from the work.** A crash between "key saved" and "work committed" (or the reverse) breaks the guarantee in one direction or the other. Fix: one transaction, or a derived key passed to the downstream system.

**Ignoring payload mismatches.** Returning the stored response for a reused key with a different body tells the client a new request succeeded when it did not run. Fix: store a fingerprint and reject mismatches.

**Treating "gave up retrying" as "failed".** The operation may have happened. Fix: report an unknown outcome as pending and resolve it by querying with the original key.

**Retrying at every layer.** Retries multiply across layers into load spikes. Fix: retry at one layer, with backoff, jitter and a budget.

**Using wall-clock timestamps to order events.** Clocks on different machines disagree. Fix: use versions or sequence numbers from the source of truth.

**Believing "exactly once" covers everything the process does.** It covers only the systems that commit atomically together. Fix: list every external effect and give each its own idempotency.

## Interview perspective

Idempotency comes up in almost every system design interview that involves payments, orders, messaging or webhooks, often as a follow-up: "what happens if the client retries?" or "what if the consumer crashes after charging?"

**Questions you should expect, and what a strong answer covers:**

- *"How do you stop a retried POST from creating a duplicate order?"* Client-generated idempotency key created once per intent; server claims it atomically (unique constraint or `INSERT ... ON CONFLICT`) in the same transaction as the order; stores the response and replays it; fingerprint check with `422` on mismatch; `409` for in-progress duplicates; a window of at least 24 hours; keys scoped to the authenticated user.
- *"At-least-once versus exactly-once?"* Ack placement; at-least-once as the practical default; exactly-once as at-least-once plus idempotent processing; the boundary.
- *"Kafka has exactly-once, so why do I need an inbox table?"* Kafka's guarantee is topic to topic; a consumer that writes to a database or calls an API is outside it unless it stores offsets with its results.
- *"Two identical requests arrive at the same millisecond on different servers. What happens?"* Both try to insert the claim; the database lets one win; the other gets `409` or waits. Mention that a check in application memory or a non-atomic read cannot solve this.
- *"How long do you keep keys, and what does it cost?"* Size the window from the client's retry horizon; estimate rows per day times bytes; daily partitions dropped rather than row deletes.

**Follow-ups interviewers push on:** what happens if the process crashes between calling the payment provider and committing (derived downstream key); what if the provider has no idempotency support (intent record plus status query, or reconciliation); how do you handle out-of-order events (version guard or sequence buffer, partition by entity); how do retries interact with an outage (amplification, budgets, circuit breakers).

**Signals of a strong answer:** naming the unknown-outcome problem explicitly; putting the claim and the work in one transaction; passing keys downstream; treating "exactly once" as scoped; distinguishing duplicates from reordering.

**Mistakes that cost candidates:** saying "we'll use exactly-once delivery" with no mechanism; a dedup check that is not atomic; a Redis-only dedup for payments without discussing what happens when Redis loses data; forgetting the side effects outside the database (emails, webhooks).

## Practice

### Easy: classify the operations

For each operation, say whether it is naturally idempotent, and if not, the cheapest way to make it so: (a) `PUT /users/7/avatar` with the image bytes; (b) `POST /comments` creating a comment; (c) `UPDATE inventory SET qty = qty - 1 WHERE sku = 'X'`; (d) `UPDATE orders SET status = 'cancelled' WHERE id = 9 AND status IN ('pending', 'paid')`; (e) sending a password-reset email.

> [!HINT] Hint
> Ask of each one: if it runs twice, is the system in the same state as after one run? Then look for a condition, a client-chosen id or a key that would make the second run a no-op.

**Solution.** (a) Idempotent: it replaces the avatar with the same bytes; a second call changes nothing (unless the handler also appends history). (b) Not idempotent: each call creates a new comment. Have the client send a comment id (UUID) and put a unique constraint on it, or use an idempotency key. (c) Not idempotent: each run decrements again. Record reservations as rows with a unique reservation id (`INSERT INTO reservations (id, sku) ...`) and compute available stock from them, or guard with a dedup table keyed by the order line. (d) Idempotent: the condition fails on the second run because the status is already `cancelled`. (e) Not idempotent, and usually *acceptable* to send twice; if not, record "reset email sent for token T" and skip if present.

### Medium: size an inbox and pick a window

A billing consumer processes 3,000 events per second at peak and 1,200 per second on average. The topic retains 7 days of data, and the team sometimes replays the whole topic after a bug fix. Each inbox row is about 120 bytes including index overhead. How long should the dedup window be, how much storage does it need, and how would you delete old rows?

> [!HINT] Hint
> A replay re-delivers everything the topic still holds, so the window must cover the topic's retention. Use the average rate for storage and think about how to delete a day of rows cheaply.

**Solution.** A full replay can re-deliver any event from the last 7 days, so the window must be **at least 7 days**, plus a margin (say 8). Rows: 1,200 × 86,400 × 8 ≈ **829 million**. Storage: 829 million × 120 bytes ≈ **100 GB**, which is large but workable; partition the inbox table by day and drop the oldest partition each night, because deleting 100 million rows a day individually would cause heavy write load and table bloat. Alternatives that reduce storage: dedup by a *business* key that is naturally unique in the billing tables (each invoice line has a unique event id column), so no separate inbox is needed; or store offsets in the billing database in the same transaction (offset-in-sink), so a replay of already-processed offsets is skipped by position rather than by id. That last option works only if replays restart from the stored offset, so a deliberate "reprocess everything" replay would need to reset it consciously.

### Hard: an idempotent order pipeline end to end

Design the order flow for a shop: the app submits an order; the order service records it and reserves stock in an inventory service (separate database); payment is taken through an external provider that supports idempotency keys; a confirmation email is sent. The broker is Kafka. Requirements: no double charge, no double reservation, no lost orders; emails may very rarely duplicate. Explain every key and where it is checked, and walk through a crash between charging and recording the charge.

> [!HINT] Hint
> Start from the client's key and follow it through every hop. At each hop, decide what the dedup record is and what it commits atomically with. Use an outbox to publish events (see [[d4-outbox-cdc]]).

**Solution.**

1. **Client to order service.** The app creates key K when the checkout screen opens. `POST /orders` with K. The order service, in one transaction, claims `(user, K)`, inserts the order with status `pending` and id O, and writes an outbox row `OrderPlaced(O)`. Replays of K return the stored response with O.
2. **Order service to Kafka.** An outbox relay publishes `OrderPlaced(O)` at least once, keyed by O so all of O's events share a partition.
3. **Inventory consumer.** In one transaction in the inventory database: insert into its inbox `(inventory, event_id)`; insert reservation rows with a unique `(order_id, sku)`; write an outbox row `StockReserved(O)`. A redelivery hits the inbox conflict and skips; even without the inbox, the reservation's unique key prevents a second hold.
4. **Payment step.** A payment consumer reacts to `StockReserved(O)`. It records an intent row for O, calls the provider with key `charge:O` (derived from the order, not random), and in one transaction records the charge, marks the intent done, inserts the inbox row and writes `OrderPaid(O)` to its outbox.
5. **Crash between charging and recording.** The provider charged the card, the consumer died before committing. Kafka redelivers `StockReserved(O)`. The inbox has no row (the transaction rolled back), so the consumer calls the provider again with `charge:O`. The provider returns the original charge. The consumer records it and commits. One charge.
6. **Email.** An email consumer reacts to `OrderPaid(O)`, sends with the provider's message id set to `receipt:O` where supported, then records it in its inbox. A crash after sending and before recording can duplicate the email, which the requirements allow.
7. **Ordering and versions.** The order service's read model of the order's status applies events with a version guard, so a late `StockReserved` never overwrites `Paid`.

No step relies on exactly-once delivery: every consumer is at-least-once with an inbox or a natural unique key, and the one external effect that must not repeat (the charge) uses a key derived from the order id.

## Quick revision {#quick-revision}

- A request that times out has an **unknown outcome**: it may or may not have run. Retrying is the only way forward, so duplicates are unavoidable.
- **Idempotent** = running it N ≥ 1 times leaves the same state as running it once. It is about every effect (rows, events, emails, charges), not only the response.
- **Safe** (no change requested: GET, HEAD) is different from **idempotent** (PUT, DELETE per RFC 9110). POST and PATCH are neither unless you make them so.
- **At-most-once**: ack before work; may lose. **At-least-once**: work before ack; may duplicate. **Effectively-once**: at-least-once + idempotent processing committed atomically with a dedup record.
- Toolbox, cheapest first: set state instead of applying a delta; conditional writes (CAS, `WHERE status = ...`); unique constraint on a pre-chosen id; idempotency-key store or inbox table.
- **Idempotency keys**: generated once per user intent; claimed atomically before work; stored with a request fingerprint and the response; `422` on body mismatch, `409` while in progress (IETF draft codes); scoped per user; window ≥ the client's retry horizon (24 h is common).
- Keep the key **in the same transaction** as local writes; pass a **derived key** to downstream APIs.
- **Inbox table**: `(consumer, message_id)` primary key, inserted in the same transaction as the consumer's writes; ack after commit.
- Retries: only for retryable errors; exponential backoff + jitter; retry at one layer; **retry budgets**; deadlines. Layered retries multiply (3 layers × 3 retries = up to 64 attempts).
- A client that **gave up** does not know the operation failed: show "pending" and resolve by key.
- Reordering ≠ duplication. **Version guard** for latest-state projections; **sequence buffer** when each transition matters; **partition by entity id**; versions from the source of truth, never wall clocks.
- **Exactly once has a boundary**: within systems that commit atomically (Kafka topic-to-topic transactions, Flink checkpoints, offset stored with results). Every effect outside needs its own idempotency.
- Poison messages go to a **DLQ** after N attempts; replay needs idempotent consumers.

## Key takeaways {#key-takeaways}

- Networks cannot distinguish a lost request from a lost reply, so every important operation will eventually run twice. Design for the duplicate, not against it.
- Prefer operations that are idempotent by nature, such as setting state, conditional updates and client-chosen unique ids, before reaching for dedup tables.
- An idempotency record protects the work only if it is claimed atomically before the work and committed in the same transaction as it; check-then-act loses races.
- At-least-once delivery plus idempotent consumers is the practical recipe for "exactly once", and it always has a boundary beyond which each effect needs its own key.
- Retries are both the cure and a hazard: retry only what is safe, space and cap retries, and treat "gave up" as unknown, not failed.
- Duplicates and reordering are different problems; dedup by id fixes the first, versions and per-entity ordering fix the second.
