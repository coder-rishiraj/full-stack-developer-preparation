---
summary: An idempotent operation has the same effect whether it runs once or many times. You will learn why retries, double-clicks and message redelivery make idempotency mandatory for writes, and how idempotency keys, database uniqueness guards and replay windows turn an at-least-once world into side effects that happen effectively once.
difficulty: intermediate
minutes: 55
objectives:
  - Explain why a client cannot tell "the request failed" from "the response was lost", and why that forces idempotent writes
  - Classify operations as naturally idempotent or not, including HTTP methods and SQL statements
  - Implement an Idempotency-Key store that replays stored responses, rejects mismatched bodies and handles concurrent duplicates
  - Use UNIQUE constraints and upserts so the database itself rejects duplicate effects
  - Design effectively-once processing for external side effects and choose a TTL for idempotency records
---

## Introduction

A customer taps **Pay** in a mobile app. The request reaches the payment service, the card is charged, and the service sends back `201 Created`. Then the train enters a tunnel and the response never arrives. The app sees a timeout. What should it do?

If it gives up, the customer thinks the payment failed even though the money left their account. If it sends the request again, the payment service has no way of knowing this is the same payment, and the card is charged twice. Neither outcome is acceptable, and the client cannot choose correctly because, from where it sits, **"the server never received my request" and "the server did the work but the reply was lost" look identical**.

**Idempotency** is the property that resolves this. An operation is idempotent when performing it several times has the same effect as performing it once. If the payment endpoint is idempotent, the client can retry without fear: the second request either does nothing new or returns the result of the first.

The same problem appears everywhere in backend systems. [[c12-retries|Retries]] re-send requests after timeouts. Users double-click submit buttons. Load balancers and service meshes retry on connection resets. Message brokers such as Kafka deliver messages **at least once**, so a consumer may process the same message twice after a crash or rebalance. Webhook providers resend events until they get a `2xx`. Every one of these mechanisms is only safe if the operation on the receiving end is idempotent.

This lesson covers the whole toolkit: operations that are idempotent by nature, explicit idempotency keys, database guards that make duplicates impossible, the harder problem of side effects in systems you do not control, and how long to remember that a request was seen.

## Before you start

- [[c12-retries]] — why clients retry, and which failures are ambiguous.
- [[c12-timeouts]] — a timeout tells you that you stopped waiting, not that the server stopped working.
- [[c11-at-least-once]] — why messaging systems prefer duplicates to loss.
- Basic SQL (`INSERT`, `UPDATE`, primary keys) and HTTP methods.

## The intuition

Think of an elevator call button. Pressing it once calls the elevator. Pressing it ten more times while you wait does not call ten elevators; the button is already lit, and extra presses change nothing. That button is idempotent. A vending machine coin slot is not: every coin you insert adds credit.

Many real operations are like the coin slot, and you cannot change what they mean: "charge this card 50 dollars" really does mean take money each time. What you can change is how the system *recognises a repeat*. If every payment request carries a label — "this is payment attempt `k-1` from user 42" — the server can remember which labels it has already handled and answer repeats from memory instead of charging again. That label is an **idempotency key**, and most of this lesson is about using it correctly.

The analogy stops at one point: the elevator button is idempotent because of what it does, with no memory needed. A payment endpoint with keys is idempotent because the server *remembers*, and memory can be lost, raced or expired. Those failure modes are what make idempotency an engineering problem rather than a definition.

## What idempotency means precisely

Formally, an operation `f` is idempotent when `f(f(x)) = f(x)`: applying it twice leaves the system in the same state as applying it once. For APIs the useful definition is about **effects on the server's state**, not about responses. RFC 9110 (HTTP Semantics) defines a method as idempotent if "the intended effect on the server of multiple identical requests" is the same as for a single request.

Three consequences follow from that definition.

First, the response may differ. `DELETE /orders/7` returns `204` the first time and `404` the second, yet it is idempotent because the order is gone either way. An idempotency-key design that replays the original response is stricter than this, and that strictness helps clients, but it is not required by the definition.

Second, idempotency is about *identical* requests. "Set the price to 10" and "set the price to 12" are different requests; running them in either order is a question of ordering and concurrency, not idempotency.

Third, idempotency is not the same as being **safe**. A safe operation (such as `GET`) has no intended effect at all. Every safe operation is idempotent; many idempotent operations (`PUT`, `DELETE`) are not safe.

Idempotency is also distinct from **exactly-once delivery**. Networks cannot guarantee a message is delivered exactly once to a process that may crash. What systems actually build is *at-least-once delivery plus idempotent processing*, which gives an **effectively-once** effect. That combination is the theme of the rest of the lesson.

## Naturally Idempotent Operations {#c12-natural-idempotency}

A **naturally idempotent operation** is one whose meaning already makes repeats harmless, with no extra bookkeeping. The question to ask is: does the operation describe a *final state* or a *change*? Operations that set a value to a target state are naturally idempotent. Operations that move a value relative to its current state are not.

The program below runs two kinds of update three times each, as if a client had retried twice.

```java title="NaturalIdem.java"
import java.util.*;

public class NaturalIdem {
    public static void main(String[] args) {
        Map<String, Integer> balances = new HashMap<>(Map.of("acct", 100));
        Set<String> tags = new HashSet<>();
        for (int attempt = 1; attempt <= 3; attempt++) {
            balances.put("acct", 150);            // "set balance to 150"
            tags.add("vip");                      // "ensure tag present"
        }
        System.out.println("after 3x set:       " + balances.get("acct") + " " + tags);
        for (int attempt = 1; attempt <= 3; attempt++) {
            balances.merge("acct", 50, Integer::sum);  // "add 50"
        }
        System.out.println("after 3x increment: " + balances.get("acct"));
    }
}
```

```output
after 3x set:       150 [vip]
after 3x increment: 300
```

`put("acct", 150)` and `tags.add("vip")` describe where the state should end up, so three attempts give the same result as one. `merge(..., Integer::sum)` describes a change, so three attempts add 150 instead of 50. The same split appears at every layer of a backend.

### HTTP methods

| Method | Idempotent by definition | Why |
|---|---|---|
| `GET`, `HEAD`, `OPTIONS` | Yes (and safe) | They should not change state at all |
| `PUT` | Yes | Replaces the resource at a URL with the given representation |
| `DELETE` | Yes | After the first success the resource is gone; repeats leave it gone |
| `POST` | No | Usually means "create a new thing" or "perform an action" |
| `PATCH` | Not guaranteed | `{"op":"replace"}` is idempotent; `{"op":"increment"}` is not |

These are *promises the method makes*, and your implementation has to keep them. A `PUT /users/42` handler that also appends an audit row and sends a "profile updated" email on every call has side effects that repeat. The stored user ends up the same, but the inbox fills up. Natural idempotency covers the main state change; you still have to check every secondary effect.

A common design move is to turn a `POST` into a `PUT` by letting the client choose the identifier: instead of `POST /orders` (server assigns id), the client generates a UUID and sends `PUT /orders/3f2a...`. A repeat of the same `PUT` targets the same id and simply rewrites the same order. This works well when clients can generate ids, and it is how many internal APIs avoid separate key stores.

### SQL statements

```sql title="natural-idempotency.sql"
-- Idempotent: describes the final state
UPDATE orders SET status = 'SHIPPED' WHERE id = 7;
DELETE FROM carts WHERE user_id = 42;

-- Not idempotent: relative changes and new rows
UPDATE accounts SET balance = balance - 50 WHERE id = 1;
INSERT INTO payments (amount, user_id) VALUES (50.00, 42);

-- Made idempotent with a guard on the current state
UPDATE orders SET status = 'SHIPPED' WHERE id = 7 AND status = 'PACKED';
```

The last statement is a useful pattern called a **conditional transition**. It only moves the order from `PACKED` to `SHIPPED`; a repeat finds the order already `SHIPPED`, matches zero rows, and changes nothing. The affected-row count tells the caller whether this call did the work (1) or found it already done (0). This also protects against out-of-order messages: a late "ship" event cannot drag a `DELIVERED` order back to `SHIPPED`.

### Where natural idempotency is not enough

Natural idempotency covers "set" operations on state you own. It does not cover creating new things (each `INSERT` adds a row), moving quantities (money, stock, counters) or anything that leaves your system (emails, card charges, calls to partner APIs). For those you need the explicit techniques in the next sections. Before reaching for them, though, check whether the operation can be *redesigned* to be naturally idempotent: "reserve item for order 7" (set-like, keyed by order) is easier to make safe than "decrement stock by one".

## Idempotency-Key Headers & Stores {#c12-idempotency-keys}

An **idempotency key** is a unique value the client attaches to a non-idempotent request so the server can recognise repeats of it. The client generates the key once per *intent* — one key for "pay for order 7" — and sends the same key on every retry of that intent. The server stores the key with the outcome of the first execution; when the key arrives again, it returns the stored outcome instead of executing again.

Over HTTP the key travels in a header, conventionally `Idempotency-Key`. Stripe popularised the pattern, and the IETF HTTP APIs working group has a draft standard for it (`draft-ietf-httpapi-idempotency-key-header`, still a draft as of 2026). The draft recommends a UUID or similarly random value.

```http title="request.http"
POST /v1/payments HTTP/1.1
Content-Type: application/json
Idempotency-Key: 8e03978e-40d5-43e8-bc93-6894a57f9324

{"orderId": "o-7", "amount": 50.00, "currency": "EUR"}
```

### What the server must do

A correct key store handles four situations, not one.

1. **New key.** Execute the operation, store the key together with a fingerprint of the request and the response, and return the response.
2. **Completed key, same request.** Return the stored response without executing. The client sees exactly what it would have seen if the first response had arrived.
3. **Completed key, different request.** The client has a bug: it reused a key for a different payment. Executing would be wrong and replaying the old response would be misleading, so reject it. The IETF draft suggests `422 Unprocessable Content`; Stripe returns a `400` idempotency error. Some APIs use `409`.
4. **Key currently in progress.** The first request is still running when the retry arrives (the client timed out early). Executing in parallel would double the side effect, so reject with `409 Conflict` and let the client retry later.

The fourth case is the one most homemade implementations miss. A plain "check, then execute, then store" sequence has a race window: two requests with the same key can both check, both see nothing, and both execute.

### A working store

The program below implements all four cases in memory. In production the map would be a database table or Redis, but the logic is the same.

```java title="IdempotentPayments.java"
import java.util.*;
import java.util.concurrent.*;

public class IdempotentPayments {
    record StoredResponse(String requestHash, int status, String body) {}

    // In production this is a database table or Redis; a map shows the logic.
    static final ConcurrentHashMap<String, StoredResponse> store = new ConcurrentHashMap<>();
    static final Set<String> IN_PROGRESS = ConcurrentHashMap.newKeySet();
    static int chargesMade = 0;
    static int nextChargeId = 100;

    static String pay(String userId, String key, String body) {
        String scopedKey = userId + ":" + key;   // keys belong to one caller
        String hash = Integer.toHexString(body.hashCode());

        StoredResponse done = store.get(scopedKey);
        if (done != null) {
            if (!done.requestHash().equals(hash)) {
                return "422 key reused with a different request body";
            }
            return done.status() + " " + done.body() + " (replayed)";
        }
        if (!IN_PROGRESS.add(scopedKey)) {
            return "409 a request with this key is still in progress";
        }
        try {
            chargesMade++;                         // the side effect we must not repeat
            String result = "{\"chargeId\":" + (nextChargeId++) + "}";
            store.put(scopedKey, new StoredResponse(hash, 201, result));
            return "201 " + result;
        } finally {
            IN_PROGRESS.remove(scopedKey);
        }
    }

    public static void main(String[] args) {
        System.out.println(pay("u42", "k-1", "{\"amount\":50}"));
        System.out.println(pay("u42", "k-1", "{\"amount\":50}"));   // client retry
        System.out.println(pay("u42", "k-1", "{\"amount\":75}"));   // buggy client
        System.out.println(pay("u7",  "k-1", "{\"amount\":50}"));   // other user, same key
        System.out.println("charges made: " + chargesMade);
    }
}
```

```output
201 {"chargeId":100}
201 {"chargeId":100} (replayed)
422 key reused with a different request body
201 {"chargeId":101}
charges made: 2
```

Walk through it. The first call finds no entry, claims the key with `IN_PROGRESS.add` (which returns `false` if another thread already claimed it, so exactly one caller wins), charges, and stores the response with a hash of the body. The retry finds the stored entry, the hashes match, and it replays `chargeId 100` without charging. The third call reuses the key with a different amount; the hash differs, so it is rejected. The fourth call uses the same key string from a *different user*. Because the key is scoped as `userId:key`, it is a different key and executes normally. Without scoping, user 7 would have received user 42's payment response — both a correctness bug and a data leak.

Two details are simplified for clarity. `String.hashCode()` is a 32-bit hash and collides easily; a real fingerprint uses SHA-256 over a canonical form of the body. And the claim and the result live in two structures; in a database they are one row with a status column, as shown next.

### A database-backed store

For money and orders, keep the key in the same relational database as the business data, so the key and the effect commit together or not at all.

```sql title="idempotency_keys.sql"
CREATE TABLE idempotency_keys (
    tenant_id     TEXT        NOT NULL,
    key           TEXT        NOT NULL,
    request_hash  TEXT        NOT NULL,
    status        TEXT        NOT NULL,      -- 'IN_PROGRESS' or 'COMPLETED'
    response_code INT,
    response_body JSONB,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (tenant_id, key)
);

-- Step 1: claim. Exactly one concurrent request gets a row back.
INSERT INTO idempotency_keys (tenant_id, key, request_hash, status)
VALUES ($1, $2, $3, 'IN_PROGRESS')
ON CONFLICT (tenant_id, key) DO NOTHING
RETURNING key;
```

If the `INSERT` returns a row, this request owns the key: it runs the business logic and, **in the same transaction**, inserts the payment row and updates the key row to `COMPLETED` with the response. If the `INSERT` returns nothing, another request already owns the key; the handler reads the existing row and returns the stored response, a `409` if it is still `IN_PROGRESS`, or a `422` if `request_hash` differs. The primary key turns "two requests raced" into "one insert succeeded and one did nothing", which is exactly the guarantee the in-memory version needed `IN_PROGRESS` for.

### Which responses to store

Store the outcome of anything the operation *decided*: successes and business rejections such as `402 card declined`. A retry of a declined payment should get the same decline, not a second attempt. Do **not** store transient failures you want the client to retry, such as a `503` because the database was unreachable before any work happened — delete or never complete the key so the retry can execute. Stripe documents the same rule: results are saved once an endpoint starts executing, but requests that fail validation or conflict with a concurrent request are not.

### Client responsibilities

The server can only deduplicate what the client labels consistently. The client must generate the key **before the first attempt** and reuse it on every retry, including retries after an app restart for important operations (persist it with the pending action). Generating a fresh UUID inside the retry loop silently disables the whole mechanism. Retrying with the same key is also only meaningful for the same request body; if the user edits the amount, that is a new intent and needs a new key.

## DB UNIQUE / Upsert Guards {#c12-db-unique-guards}

A **uniqueness guard** makes the database itself refuse a duplicate effect. Instead of the application checking "have I done this before?" and then acting — a check that can race — you declare a `UNIQUE` constraint on the value that identifies the effect, and let the database's index enforce it atomically.

The key insight is that a `SELECT` followed by an `INSERT` is two operations, and another transaction can slip in between them:

| Time | Request A | Request B |
|---|---|---|
| t1 | `SELECT ... WHERE order_id = 7` returns nothing | |
| t2 | | `SELECT ... WHERE order_id = 7` returns nothing |
| t3 | `INSERT payment for order 7` | |
| t4 | | `INSERT payment for order 7` — duplicate |

Under PostgreSQL's default `READ COMMITTED` isolation, nothing stops step t4. Even `REPEATABLE READ` does not stop it, because neither transaction read a row the other changed. A unique index does stop it: the second insert waits for the first transaction to commit and then fails with a unique-violation error (SQLSTATE `23505`).

### Choosing what to make unique

The constraint must sit on a column that identifies the *business effect*, not on a surrogate id the database generates. Generated ids are different on every insert, so they never collide and protect nothing.

```sql title="unique-guards.sql"
-- One payment per order
ALTER TABLE payments ADD CONSTRAINT uq_payment_order UNIQUE (order_id);

-- One processed record per message
CREATE TABLE processed_events (
    consumer_group TEXT NOT NULL,
    event_id       UUID NOT NULL,
    processed_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (consumer_group, event_id)
);
```

Good candidates are natural business keys (`order_id` for a payment, `(user_id, coupon_code)` for a coupon redemption), the idempotency key itself, or a message's event id.

### Upsert: deciding what a duplicate means

PostgreSQL's `INSERT ... ON CONFLICT` (since 9.5) lets you say what should happen when the constraint fires, without an error and in one atomic statement.

```sql title="upserts.sql"
-- Duplicate means "already done": ignore it
INSERT INTO payments (order_id, amount, user_id)
VALUES ('o-7', 50.00, 42)
ON CONFLICT (order_id) DO NOTHING
RETURNING id;

-- Duplicate means "latest state wins": overwrite
INSERT INTO product_prices (sku, price, updated_at)
VALUES ('SKU-1', 19.99, now())
ON CONFLICT (sku) DO UPDATE
SET price = EXCLUDED.price, updated_at = EXCLUDED.updated_at;
```

`DO NOTHING` with `RETURNING id` returns a row only if the insert happened. An empty result tells the application "this was a duplicate"; it can then `SELECT` the existing payment and return it, so the client sees the same result either way. `DO UPDATE` turns the insert into a set-style write, which is naturally idempotent: applying the same price twice leaves the same price. `EXCLUDED` refers to the row that was proposed for insertion. MySQL offers `INSERT ... ON DUPLICATE KEY UPDATE`, and SQL Server and Oracle use `MERGE`.

### The dedup table for consumers

For a message consumer the standard pattern is to insert the event id and apply the business change **in one transaction**:

```sql title="consumer-dedup.sql"
BEGIN;
INSERT INTO processed_events (consumer_group, event_id)
VALUES ('billing', 'e5b1...')
ON CONFLICT DO NOTHING;
-- if 0 rows inserted: ROLLBACK and acknowledge the message, it was a duplicate
UPDATE accounts SET balance = balance - 50 WHERE id = 1;
COMMIT;
```

If the consumer crashes after `COMMIT` but before committing its Kafka offset, the message is redelivered, the insert hits the existing row, and the balance update is skipped. If it crashes before `COMMIT`, both changes roll back together, and the redelivery processes it for the first time. Putting the dedup row and the effect in separate transactions brings back exactly the window this design closes. The Kafka-specific side of this is covered in [[c11-idempotent-consumers]].

### Limits

A unique guard only protects effects inside that database. It cannot stop a duplicate email or a duplicate charge at a card network, because those happen outside the transaction. It also needs the constraint across the whole data set: if payments are sharded by user but the unique column is `order_id`, a per-shard unique index does not guarantee global uniqueness unless the shard key is part of the constraint.

## Effectively-Once Side Effects {#c12-exactly-once-effect}

An **effectively-once side effect** is an external action — charging a card, sending an email, calling a partner API — that happens once from the world's point of view, even though your code may run more than once. True exactly-once *execution* is impossible when processes can crash between "did the thing" and "recorded that I did the thing". What you can achieve is that repeated execution does not repeat the *effect*.

### The crash window

Consider a handler that charges a card through a payment provider and then records the charge:

```mermaid title="Where a crash causes a duplicate"
sequenceDiagram
  participant H as Handler
  participant P as Payment provider
  participant DB as Database
  H->>P: charge 50
  P-->>H: ok, ch_1
  Note over H: crash here
  H->>DB: save ch_1 (never runs)
  Note over H: retry runs handler again
  H->>P: charge 50
  P-->>H: ok, ch_2 (duplicate)
```

There is no ordering of these two steps that is safe on its own. Charge first and save second, and a crash in between charges twice on retry. Save first and charge second, and a crash in between records a charge that never happened. A database transaction cannot wrap the provider call, because the provider is not part of your transaction. Every effectively-once technique is a way around this window.

### Technique 1: pass the key downstream

If the external system accepts an idempotency key, derive one from your own stable identifier and send it on every attempt. Stripe, Adyen, PayPal and many other payment APIs support this. Your handler can then crash and retry freely: the provider sees the same key and returns `ch_1` again instead of creating `ch_2`. This is the most robust approach because the deduplication lives where the effect happens. Derive the key deterministically (for example `"order-o-7-payment"`), not randomly per attempt, so a restarted process produces the same key.

### Technique 2: record intent first, then reconcile

When the external system has no idempotency support, record what you are *about* to do before doing it: insert a row `payment o-7: PENDING` and commit, call the provider, then update the row to `SUCCEEDED`. A crash now leaves a `PENDING` row behind instead of a silent duplicate. A recovery job finds old `PENDING` rows and asks the provider "did a charge for o-7 happen?" (by searching with a reference you attached) before deciding to retry or mark it done. This does not make duplicates impossible, but it turns them from invisible into detectable and repairable.

### Technique 3: the transactional outbox

Many side effects are "tell another system something happened". Instead of calling that system directly, write the message to an **outbox** table in the same transaction as the business change. A separate relay reads the outbox and publishes. The business change and the decision to notify commit atomically; the relay may publish twice after a crash, so consumers must deduplicate by event id. The pattern is taught in full in [[c11-outbox]].

### Technique 4: make the receiver idempotent

When you control the receiving system, give every message a unique id and deduplicate there, using the dedup table from [[c12-db-unique-guards|the previous section]]. At-least-once delivery plus an idempotent receiver is effectively-once. Kafka's exactly-once semantics (idempotent producers plus transactions) give this guarantee *inside* a Kafka read-process-write pipeline, but as soon as the processing calls a database or HTTP API outside Kafka, you are back to needing one of these techniques ([[c11-effectively-once]]).

### Emails and notifications

Notifications are the case people forget. A duplicated "your order shipped" email is a minor annoyance; a duplicated SMS with a one-time code or a duplicated push alert about a bank transfer erodes trust. Many email providers accept a message id or idempotency key for this reason. Where they do not, a `sent_notifications` table with a unique `(user_id, notification_type, reference_id)` key, checked in the same transaction that enqueues the send, removes most duplicates. Accept that a crash exactly between "provider accepted" and "row saved" can still duplicate, and decide whether that rare case matters enough to justify reconciliation.

## Idempotency Record TTL & Replay Windows {#c12-idempotency-ttl}

An idempotency record cannot be kept forever: a busy API creates millions of keys per day, and each stored response takes space. The **TTL (time to live)** of an idempotency record is how long the server remembers a key. The period during which a retry is recognised is the **replay window**. A retry inside the window is deduplicated; a retry after it is treated as a brand-new request.

The program below uses a fixed clock to show exactly what happens at the edge of a 24-hour window.

```java title="ReplayWindow.java"
import java.time.*;
import java.util.*;

public class ReplayWindow {
    record Entry(String response, Instant expiresAt) {}

    static final Duration TTL = Duration.ofHours(24);
    static final Map<String, Entry> store = new HashMap<>();
    static int charges = 0;

    static String handle(String key, Instant now) {
        Entry e = store.get(key);
        if (e != null && now.isBefore(e.expiresAt())) {
            return e.response() + " replayed";
        }
        charges++;                                  // record missing or expired
        String response = "charge#" + charges;
        store.put(key, new Entry(response, now.plus(TTL)));
        return response + " executed";
    }

    public static void main(String[] args) {
        Instant t0 = Instant.parse("2026-01-01T09:00:00Z");
        System.out.println("t+0h  " + handle("k-1", t0));
        System.out.println("t+1m  " + handle("k-1", t0.plus(Duration.ofMinutes(1))));
        System.out.println("t+23h " + handle("k-1", t0.plus(Duration.ofHours(23))));
        System.out.println("t+25h " + handle("k-1", t0.plus(Duration.ofHours(25))));
        System.out.println("charges = " + charges);
    }
}
```

```output
t+0h  charge#1 executed
t+1m  charge#1 replayed
t+23h charge#1 replayed
t+25h charge#2 executed
charges = 2
```

Retries one minute and 23 hours later are recognised. The retry at 25 hours arrives after the record expired, so the server has no memory of `k-1` and charges again. The TTL is therefore not a performance setting; it is the boundary of the guarantee.

### Choosing the TTL

The window must be longer than the longest delay with which a legitimate duplicate can arrive. Work it out from the slowest retrier in the system:

- an interactive client with a few [[c12-exponential-backoff|backoff]] retries finishes within seconds to minutes;
- a mobile app that queues actions offline may resend hours later;
- a webhook sender may retry for days (Stripe retries webhook deliveries for up to three days in live mode);
- a message replay from a Kafka topic with seven-day retention can redeliver a week-old event.

Stripe keeps API idempotency keys for at least 24 hours, which comfortably covers interactive retries. A consumer dedup table must cover the broker's redelivery and replay horizon, which may mean days or the topic's full retention. If you cannot afford to remember that long, make sure duplicates beyond the window are caught by something else — usually a business-level unique constraint, which never expires. A payment table with `UNIQUE (order_id)` still blocks a second payment for order `o-7` three months later, long after the idempotency key is gone. That layering is the safest design: the key store gives exact response replay for recent retries; the business constraint gives permanent protection against the effect.

### Expiry mechanics

In Redis, set the expiry atomically with the claim (`SET key value NX EX 86400`); setting it in a separate command risks a key that never expires if the process dies in between. In a relational database, store `created_at` and delete old rows with a scheduled job in batches, or partition the table by day and drop whole partitions, which is far cheaper than deleting millions of rows. Measure the TTL from when the request *completed*, or at least make sure a long-running request cannot have its `IN_PROGRESS` record expire while it is still running — otherwise a retry would start a second execution.

### Stuck in-progress records

If a server crashes after claiming a key but before completing it, the key is stuck `IN_PROGRESS` and every retry gets `409` forever. Give in-progress records their own short lease (for example a few minutes, longer than the worst-case request time). After the lease expires, a retry may take over the key — which is only safe if the half-finished first attempt either rolled back or used one of the effectively-once techniques above.

## How it works internally

Putting the pieces together, a production idempotent `POST` goes through these steps:

```mermaid title="Idempotent POST with a database-backed key"
flowchart TD
  A["Request with Idempotency-Key"] --> B{"Key header present?"}
  B -- no --> X["400 or treat as unsafe"]
  B -- yes --> C["INSERT key IN_PROGRESS ON CONFLICT DO NOTHING"]
  C --> D{"Row inserted?"}
  D -- yes --> E["Run business logic and write effect"]
  E --> F["Mark key COMPLETED with response, same transaction"]
  F --> G["Return response"]
  D -- no --> H{"Existing row state"}
  H -- "hash differs" --> I["422 key reused"]
  H -- "IN_PROGRESS" --> J["409 retry later"]
  H -- "COMPLETED" --> K["Replay stored response"]
```

The database primary key resolves races; the request hash catches client bugs; the status column distinguishes "running" from "done"; the stored response gives exact replay; and the TTL bounds storage. External calls inside "run business logic" carry a downstream idempotency key derived from the request.

## In real systems

**Payment APIs.** Stripe accepts `Idempotency-Key` on all `POST` requests, stores the first response (including errors once execution has started) and replays it for at least 24 hours. Payment teams generally keep keys in the primary database for money paths, not in a cache, because losing the store (a Redis restart without persistence) silently re-enables duplicates.

**Cloud APIs.** AWS EC2's `RunInstances` takes a `ClientToken`; a repeat with the same token returns the original instances rather than launching more. Many AWS and Google Cloud create APIs have a similar request-id parameter.

**Message consumers.** Kafka and SQS consumers deduplicate with a processed-events table or by making writes upserts keyed by event id. Kafka's idempotent producer (default since Kafka 3.0) removes duplicates caused by producer retries *within a partition*, but it does nothing about consumers reprocessing after a crash.

**Webhook handlers.** Providers resend events until they get a `2xx`, and each event carries an id. Handlers store the event id under a unique constraint before acting, and return `200` for duplicates so the provider stops retrying.

**Spring applications.** There is no built-in Spring idempotency filter; teams write a `HandlerInterceptor` or servlet filter that reads the header, claims the key, and caches the response body for replay, keeping the business write and key completion in one `@Transactional` method. See [[d4-idempotency]] for the distributed-systems view across services.

## Trade-offs and alternatives

| Approach | Strength | Cost or limit |
|---|---|---|
| Natural idempotency (`PUT`, set-style writes) | No storage, no coordination | Only fits "set state" operations |
| Client-chosen ids (`PUT /orders/{uuid}`) | Simple, permanent dedup | Clients must generate ids; ids leak into URLs |
| Idempotency-Key store | Exact response replay for any `POST` | Storage, TTL, in-progress handling, client discipline |
| UNIQUE constraint / upsert | Atomic, permanent, enforced by the database | Only for effects inside that database |
| Downstream idempotency keys | Protects external effects at the source | Only where the provider supports keys |
| Intent record plus reconciliation | Works with any external system | Duplicates detectable, not prevented; needs a recovery job |

Idempotency is not free: every write path gains a lookup and a write, and the key table can be one of the busiest tables in the system. Use it for operations where a duplicate costs money, inventory or trust. Pure reads need none of this. Operations that are intentionally cumulative — page-view counters, analytics events — may accept rare duplicates rather than pay for deduplication, as long as that decision is explicit.

## Common mistakes

- **Generating a new key on every retry.** The server sees unrelated requests and executes each one. Generate the key once per user intent, before the first attempt.
- **Check-then-insert without a constraint.** Two concurrent requests both see "not processed" and both act. Let a primary key or unique index arbitrate.
- **Performing the effect, then saving the key in a separate step.** A crash between them loses the record and the retry repeats the effect. Commit the key and the effect in one transaction, or pass a key downstream for external effects.
- **Keys not scoped to the caller.** Two clients happen to use the same key string, and one gets the other's response. Scope keys by tenant or authenticated user.
- **Ignoring the request body.** Replaying a stored `50` payment response for a request that now says `75` hides a client bug. Store a hash and reject mismatches.
- **Storing transient failures.** If a `503` from a database outage is stored, every retry replays the failure. Store only outcomes the operation actually decided.
- **Idempotency keys in a volatile cache only.** A Redis flush or failover without persistence forgets every key in the window. Keep money-path keys durable, and back them with business unique constraints.
- **Believing `GET` needs a key.** Reads are already idempotent; keys belong on non-idempotent writes.

## Interview perspective

**"Design an idempotent payment API."** Strong answers cover: the client sends an `Idempotency-Key` generated once per payment; the server claims it with `INSERT ... ON CONFLICT DO NOTHING` on `(tenant, key)`; it stores a request hash and returns `422` for mismatches and `409` while in progress; the payment row and key completion commit together; the call to the card processor carries a downstream key; and `UNIQUE (order_id)` on payments provides permanent protection after the key's 24-hour TTL.

**"Is `PUT` idempotent? Is `POST`?"** `PUT` is idempotent by HTTP semantics because it replaces state; `POST` is not. Then add the nuance: a `PUT` handler with side effects (emails, audit rows) can still repeat those effects, and a `POST` can be made idempotent with a key.

**"How does a Kafka consumer avoid processing duplicates?"** At-least-once delivery means duplicates will happen. Store the event id in a processed-events table in the same transaction as the business write, or make the write an upsert. Kafka transactions only cover Kafka-to-Kafka flows.

**Follow-ups to expect:** "What if the same key arrives with a different body?" (reject, it is a client bug). "How long do you keep keys?" (longer than the slowest retrier; back it with a non-expiring business constraint). "What if the server crashes mid-request?" (in-progress lease, transactional effect, reconciliation for external calls).

## Practice

1. Classify each as naturally idempotent or not, and fix the ones that are not: `UPDATE users SET email = ? WHERE id = ?`; `UPDATE stock SET qty = qty - 1 WHERE sku = ?`; `POST /emails/send`; `DELETE FROM sessions WHERE token = ?`.
2. Extend `IdempotentPayments` so that a request whose charge throws an exception removes its in-progress claim and stores nothing, then show that a retry executes successfully.
3. Replace `String.hashCode()` with a SHA-256 hex digest using `java.security.MessageDigest`, and explain why the change matters.
4. Design the tables for a coupon-redemption endpoint where each user may redeem each coupon once, ever, and retries must return the original redemption.
5. A webhook provider retries for up to 72 hours, and your idempotency store keeps keys for 24. List two ways a duplicate could slip through and how you would close each.

```quiz
Q: A client times out waiting for `POST /payments` and retries. Why can it not decide on its own whether the retry is safe?
- [ ] Because HTTP does not allow retries of POST
- [x] Because a timeout cannot distinguish "never processed" from "processed but the response was lost"
- [ ] Because the server always rolls back timed-out requests
- [ ] Because the retry will use a different TCP connection
> A timeout only means the client stopped waiting. The server may have charged the card already. HTTP permits retrying POST; it just gives no safety guarantee, and servers do not roll back work because a client went away.
```

```quiz
Q: Two requests with the same idempotency key arrive at the same moment. Which design guarantees only one executes?
- [ ] SELECT the key, and INSERT it if no row is found
- [ ] Wrap the SELECT and INSERT in a READ COMMITTED transaction
- [x] INSERT the key into a table where it is the primary key, using ON CONFLICT DO NOTHING, and proceed only if a row was inserted
- [ ] Store the key in a local HashMap on each server
> The primary key makes the database arbitrate atomically: one insert wins and the other inserts nothing. SELECT-then-INSERT has a race window that READ COMMITTED does not close, and a per-server map does not see requests landing on other instances.
```

```quiz
Q: Your idempotency keys expire after 24 hours. A webhook for the same payment is redelivered after 30 hours. What prevents a second payment?
- [ ] Nothing can prevent it once the key has expired
- [ ] The HTTP layer rejects duplicate webhooks automatically
- [x] A non-expiring business constraint such as UNIQUE (order_id) on the payments table
- [ ] Increasing the Redis memory limit
> After the TTL the key store has no memory of the request, so it would execute again. A business-level unique constraint never expires and blocks the duplicate effect itself, which is why the two are layered.
```

## Quick revision {#quick-revision}

- Idempotent: repeating an operation has the same effect on server state as doing it once; responses may differ.
- Clients cannot distinguish a lost request from a lost response, so retried writes must be idempotent.
- Naturally idempotent: set-style writes, `PUT`, `DELETE`, conditional transitions (`WHERE status = 'PACKED'`). Not: `POST`, increments, inserts, external calls.
- Idempotency-Key: client generates once per intent, reuses on retries; server scopes by tenant/user, stores request hash plus response.
- Cases: new → execute; completed + same body → replay; completed + different body → 422 (or 400/409); in progress → 409.
- Claim keys with `INSERT ... ON CONFLICT DO NOTHING` on a primary key; commit key completion with the business write.
- Unique constraints on business keys block duplicates atomically and permanently; upsert `DO NOTHING` / `DO UPDATE` decides what a duplicate means.
- Consumers: processed-events row plus business write in one transaction.
- External effects: downstream idempotency key, intent record plus reconciliation, outbox, idempotent receivers.
- TTL must exceed the slowest legitimate retry; back expiring keys with non-expiring business constraints; give in-progress records a lease.

## Key takeaways {#key-takeaways}

- Retries, double-submits and at-least-once delivery all produce duplicates, so every non-idempotent write that can be repeated needs a deduplication strategy.
- Prefer operations that are naturally idempotent; redesign "change by" operations into "set to" operations where you can.
- An idempotency key store must handle concurrent duplicates and mismatched bodies, not only completed repeats, and must be scoped to the caller.
- Let the database enforce uniqueness; application-level check-then-act races.
- Exactly-once execution is impossible across crashes; effectively-once effects come from at-least-once delivery plus idempotent processing.
- The TTL of idempotency records is the edge of the guarantee, so size it from the slowest retrier and add permanent business constraints behind it.
