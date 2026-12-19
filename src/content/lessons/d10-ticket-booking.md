---
summary: A ticket booking system sells a fixed number of seats to far more people than there are seats, often all in the same few minutes, and must never sell one seat twice. This lesson designs a Ticketmaster- or BookMyShow-style service end to end, then goes deep on seat holds with expiry, on preventing overselling under concurrency, and on flash-sale waiting rooms, fairness and idempotent payment, ending with a 45-minute interview walkthrough.
difficulty: advanced
minutes: 115
objectives:
  - Turn ticketing requirements into normal-day and on-sale estimates, including arrival rate, admission rate and how long a sale takes to sell out
  - Design seat holds with expiry as all-or-nothing conditional updates, and explain why expiry must be checked in the write itself rather than left to a sweeper
  - Show why check-then-act oversells under concurrency and prevent it with conditional updates, row locks, optimistic versions or unique constraints, choosing among them by contention
  - Design a virtual waiting room with fair ordering, admission tokens and bot limits, and an order flow where payment retries and late payments never double-charge or oversell
  - Walk through database, payment-provider and queue failures and present the whole design in a 45-minute interview
---

## Introduction

A **ticket booking system** sells admission to something with a fixed capacity: seats at a concert, a cinema showing, a train, a match. Customers browse events, pick seats on a map or choose a quantity, pay, and receive tickets. Most days this is an ordinary e-commerce workload. On the day a famous artist's tour goes on sale, it becomes one of the hardest problems in system design: millions of people arrive within minutes for tens of thousands of seats, every one of them wants the same best seats, and the business rule is absolute: **one seat, one buyer**.

An analogy: a ticketing system is like a theatre box office with a seating chart on the counter. When you point at two seats, the clerk puts a coloured pin in each, which means "held for this customer for eight minutes". Nobody else can buy a pinned seat. If you pay in time, the pins become sold stickers; if you walk away, the pins come out and the seats go back on sale. When a big show opens, a doorman lets people into the office a few at a time so the clerk is not crushed by the crowd. The analogy shows the three ideas of this lesson: **holds that expire**, **one atomic decision per seat**, and **a queue in front of the counter**. Where it breaks: a real system has thousands of clerks working on the same chart at once, so "put a pin in it" must be a single indivisible database operation, not two people glancing at the chart and both reaching for the same seat.

This lesson follows the fixed structure of this module: requirements, estimates, API, data model, high-level design, three deep dives, scaling, failures, trade-offs and an interview walkthrough.

## Before you start

- **Transactions and isolation levels**: what a transaction guarantees and which anomalies each level allows. See [[c7-transactions]] and [[c7-isolation-levels]].
- **Row locks**: `SELECT ... FOR UPDATE`, `NOWAIT` and `SKIP LOCKED`. See [[c7-row-locks]] and [[c7-nowait-skip-locked]].
- **Optimistic locking** with a version column. See [[c8-optimistic-locking]].
- **Inventory reservation in Redis** and atomic scripts. See [[c10-inventory-reservation]] and [[c10-lua-scripting]].
- **Idempotency**: making retries safe. See [[d4-idempotency]] and [[c11-idempotent-consumers]].
- **Rate limiting and load shedding**: protecting a service from more traffic than it can serve. See [[c10-rate-limiting]] and [[d7-load-shedding]].
- **Sagas**: multi-step workflows with compensation, for payment and confirmation. See [[d4-saga]].

## Requirements

### Functional requirements

1. **Browse and search events** by city, date, artist or venue, and see prices and availability.
2. **Seat map.** For assigned seating, show which seats are available; for **general admission** (GA), show how many tickets remain per tier.
3. **Hold seats.** Selecting seats reserves them for this customer for a limited time (for example 8 minutes) while they pay.
4. **Pay and confirm.** Paying turns the hold into an order with tickets; failing to pay in time releases the seats.
5. **Tickets.** Issue digital tickets (a signed barcode or QR code) that can be scanned once at the gate.
6. **Cancel and refund** according to the event's policy.
7. **High-demand on-sales.** For popular events, put buyers in a fair waiting room and limit tickets per customer.

Out of scope unless asked: resale marketplace, dynamic pricing, seat recommendations, venue management tools.

### Non-functional requirements

- **No overselling, no double-booking.** This is a hard invariant: a seat is sold at most once, and GA sales never exceed capacity. When the system cannot be sure, it refuses rather than guesses (it favours consistency over availability for inventory).
- **Low latency for holds**, about 200 to 300 ms at p99, so seat selection feels immediate even during an on-sale.
- **Browsing can be stale.** A seat map a few seconds out of date is fine, as long as the hold itself checks the truth.
- **Fairness** during on-sales: arriving early should not be beaten by refreshing faster or by bots.
- **Exactly one charge per order**, despite retries, double clicks and duplicate payment notifications.
- **Elastic for spikes.** Peak load on an on-sale can be thousands of times a normal day's.

## Scale estimates

Assume a national ticketing platform: **1 million bookings a day** on normal days with an evening peak of 5 times the average and about 20 seat-map views per completed booking. Then a stadium on-sale: **2 million fans** arrive within **10 minutes** for **60,000 seats**, buying 2.5 tickets per order on average.

```js title="ticketing-estimate.js"
// Back-of-the-envelope numbers for a ticketing platform. Assumptions are named constants.
const BOOKINGS_PER_DAY = 1e6;        // normal day, all events
const SEAT_VIEWS_PER_BOOKING = 20;   // seat-map loads per completed booking
const PEAK_FACTOR = 5;               // evening peak versus daily average
const SECONDS = 86400;

const HOT_SALE_USERS = 2e6;          // fans arriving for one stadium on-sale
const ARRIVAL_WINDOW_S = 600;        // most arrive within 10 minutes of opening
const SEATS = 60000;                 // stadium capacity
const TICKETS_PER_ORDER = 2.5;       // average order size
const HOLD_MINUTES = 8;              // how long a hold lasts before release
const CHECKOUT_MINUTES = 4;          // typical time from hold to payment
const ROW_BYTES = 120;               // one seat row: ids, status, hold id, version

const r = (n) => n >= 1e6 ? (n / 1e6).toFixed(1) + " M" : n >= 1e3 ? (n / 1e3).toFixed(1) + " k"
  : n.toFixed(0);

const bookAvg = BOOKINGS_PER_DAY / SECONDS;
console.log("normal: bookings avg", r(bookAvg) + "/s  peak", r(bookAvg * PEAK_FACTOR) + "/s",
  " seat-map reads peak", r(bookAvg * PEAK_FACTOR * SEAT_VIEWS_PER_BOOKING) + "/s");

const arrivals = HOT_SALE_USERS / ARRIVAL_WINDOW_S;
const orders = SEATS / TICKETS_PER_ORDER;
console.log("on-sale: arrivals", r(arrivals) + "/s for", ARRIVAL_WINDOW_S / 60, "min;",
  r(orders), "orders possible;", (HOT_SALE_USERS / orders).toFixed(0), "fans per order");
// Admit buyers at a rate the inventory and payment paths can finish.
const concurrentBuyers = 5000;
const admitRate = concurrentBuyers / (CHECKOUT_MINUTES * 60);
console.log("waiting room: keep", r(concurrentBuyers), "buyers inside -> admit",
  r(admitRate) + "/s; sells out in about", (orders / admitRate / 60).toFixed(0), "min");
const REFRESHES_PER_MIN = 6;         // impatient fans reload or poll every ~10 s
console.log("without a queue: about", r(HOT_SALE_USERS * REFRESHES_PER_MIN / 60) + "/s",
  "requests once everyone has arrived");
console.log("seat table for this event:", (SEATS * ROW_BYTES / 1e6).toFixed(1), "MB;",
  "live holds at most", r(concurrentBuyers), "(TTL", HOLD_MINUTES, "min)");
```

```output
normal: bookings avg 12/s  peak 58/s  seat-map reads peak 1.2 k/s
on-sale: arrivals 3.3 k/s for 10 min; 24.0 k orders possible; 83 fans per order
waiting room: keep 5.0 k buyers inside -> admit 21/s; sells out in about 19 min
without a queue: about 200.0 k/s requests once everyone has arrived
seat table for this event: 7.2 MB; live holds at most 5.0 k (TTL 8 min)
```

What each line tells you:

- **Normal days are easy.** A dozen bookings a second, under 60 at peak, and about a thousand seat-map reads a second. One relational database with a read replica could carry this.
- **On-sales are a different system.** 2 million fans for 24,000 possible orders means **83 fans per order**: almost everyone will leave without tickets, and the system's real job is to turn them away fairly and quickly.
- **Without a queue, the load is enormous.** If 2 million impatient fans reload every 10 seconds, that is about 200,000 requests a second against one event's inventory, which no single database row can absorb and which bots would win.
- **A waiting room sets the pace.** If 5,000 buyers are allowed inside at once and each takes about 4 minutes to choose and pay, the room admits about 21 people a second and the stadium sells out in about 19 minutes. The database then sees tens of hold and confirm operations a second for this event, which is easy. The queue turned an impossible spike into a steady, controlled flow.
- **Inventory is small.** The whole seat table for a stadium is about 7 MB. The problem is never storage; it is contention on the same rows.

> [!NOTE] Correcting a common estimate
> A figure sometimes quoted is "50,000 concurrent users for 500 seats, so hold storage is 50,000 × 200 bytes = 10 MB". The arithmetic is right, but it assumes every waiting user holds something. With a waiting room, only the people admitted can hold seats, so live holds are bounded by the admission size (here 5,000), not by the crowd. Sizing the hold store for the crowd hides the fact that the crowd must never reach it.

## API

```http title="ticketing-api.http"
GET  /v1/events?city=lisbon&from=2027-03-01            -> list of events (cacheable)
GET  /v1/events/{event_id}/seatmap                     -> seats and status, a few seconds stale
GET  /v1/events/{event_id}/availability                -> GA counts per tier

# High-demand events: join the waiting room and poll for your turn.
POST /v1/events/{event_id}/queue                       -> { "queue_id": "q_81", "position": 41233 }
GET  /v1/queue/q_81                                    -> { "status": "admitted", "access_token": "..." }

# Hold seats (assigned seating) or a quantity (GA). The access token is required during on-sales.
POST /v1/events/{event_id}/holds
Idempotency-Key: 6f1c...                               # client-generated, one per user action
X-Access-Token: ...
{ "seat_ids": ["S104-R7-12", "S104-R7-13"] }            # or { "tier": "floor", "quantity": 2 }
-> 201 { "hold_id": "h_552", "expires_at": "2027-02-01T10:08:00Z", "total_cents": 18900 }
-> 409 { "error": "seats_unavailable", "unavailable": ["S104-R7-13"] }

POST   /v1/holds/h_552/checkout                        -> starts payment; returns order_id
DELETE /v1/holds/h_552                                 -> release early
GET    /v1/orders/{order_id}                           -> status: pending | confirmed | refunded
POST   /webhooks/payments                              <- payment provider notifications
```

Design notes: holds are **all-or-nothing**: two adjacent seats are useful together, so if either is taken the whole request fails and the response says which seat was the problem, letting the client suggest alternatives. The **idempotency key** makes a double-clicked "Hold" or a retried request return the same hold instead of creating a second one that locks extra seats. The **access token** from the waiting room is checked on every write during an on-sale, so skipping the queue does not work. Payment status is learned from the payment provider's webhook and from polling the provider, never only from the browser, because the browser can close at any moment.

## Data model

```sql title="schema (PostgreSQL)"
CREATE TABLE events (
  event_id     BIGINT PRIMARY KEY,
  venue_id     BIGINT NOT NULL,
  starts_at    TIMESTAMPTZ NOT NULL,
  on_sale_at   TIMESTAMPTZ NOT NULL,
  max_per_user INT NOT NULL DEFAULT 6
);

-- One row per seat per event: the inventory that must never be sold twice.
CREATE TABLE event_seats (
  event_id        BIGINT NOT NULL,
  seat_id         TEXT   NOT NULL,          -- "S104-R7-12": section, row, number
  price_cents     INT    NOT NULL,
  status          TEXT   NOT NULL CHECK (status IN ('AVAILABLE', 'HELD', 'SOLD')),
  hold_id         BIGINT,
  hold_expires_at TIMESTAMPTZ,
  order_id        BIGINT,
  version         INT    NOT NULL DEFAULT 0,
  PRIMARY KEY (event_id, seat_id)
);

-- General admission: a counter per tier instead of rows per seat.
CREATE TABLE ga_tiers (
  event_id BIGINT, tier TEXT, capacity INT NOT NULL, sold INT NOT NULL DEFAULT 0,
  held INT NOT NULL DEFAULT 0,
  PRIMARY KEY (event_id, tier),
  CHECK (sold + held <= capacity)           -- the database itself refuses to oversell
);

CREATE TABLE holds (
  hold_id BIGINT PRIMARY KEY, event_id BIGINT, user_id BIGINT, idempotency_key TEXT,
  expires_at TIMESTAMPTZ, status TEXT,      -- ACTIVE, CHECKED_OUT, EXPIRED, RELEASED
  UNIQUE (user_id, idempotency_key)
);

CREATE TABLE orders (
  order_id BIGINT PRIMARY KEY, hold_id BIGINT UNIQUE, user_id BIGINT, total_cents INT,
  status TEXT,                              -- PENDING_PAYMENT, CONFIRMED, REFUND_PENDING, REFUNDED
  payment_ref TEXT UNIQUE                   -- the provider's payment id, applied once
);

-- Last line of defence: one ticket per seat per event, whatever the code above did.
CREATE TABLE tickets (
  ticket_id BIGINT PRIMARY KEY, order_id BIGINT, event_id BIGINT, seat_id TEXT,
  barcode TEXT UNIQUE, scanned_at TIMESTAMPTZ,
  UNIQUE (event_id, seat_id)
);
```

This schema was written for PostgreSQL 16 and not run here. Why this shape:

- **Inventory is a row per seat** for assigned seating, so two customers wanting different seats never touch the same row and never contend. GA collapses a whole tier into **one counter row**, which is simpler but makes that row the contention point; the scaling section shows how to split it.
- **Expiry is data, not a timer.** `hold_expires_at` sits on the seat row, so any query can decide whether a hold is still valid using the database clock.
- **Constraints back up the code.** `CHECK (sold + held <= capacity)` and `UNIQUE (event_id, seat_id)` on tickets make overselling impossible even if a bug slips through the application logic. Unique `payment_ref` and `hold_id` on orders stop one payment or one hold from creating two orders.
- **Partition by event.** Every operation on inventory names one event, so the inventory tables shard naturally by `event_id`, and one hot event can be given its own database if needed.

## High-level design

```mermaid title="Ticketing: browse, queue, hold, pay, confirm"
flowchart LR
  U[Customer app] --> CDN[CDN: event pages, seat-map snapshots]
  U --> WR[Waiting room]
  WR --> API[Booking API]
  U --> API
  API --> INV[Inventory service]
  INV --> DB[("Inventory DB, sharded by event")]
  API --> ORD[Order service]
  ORD --> PAY[Payment provider]
  PAY -->|webhook| ORD
  ORD --> INV
  ORD --> TIX[Ticket issuer]
  SW[Hold sweeper] --> DB
  DB --> CDC[Change stream]
  CDC --> CDN
```

What to notice: reads and writes take different paths. Event pages and seat maps come from caches and the CDN, updated from the database's change stream, so millions of people can look without touching inventory. Only admitted buyers reach the inventory service, and every decision about a seat is a single conditional write in the inventory database. Payment is outside the database's control, so the order service treats it as an asynchronous step that can succeed late, fail, or arrive twice.

The path of one purchase:

1. The customer opens the event page (served from the CDN). For a high-demand event, the page sends them to the **waiting room**; when their turn comes, they receive an **access token**.
2. They load the seat map, a snapshot a few seconds old, and pick two seats.
3. The booking API checks the token and the per-customer limit, then asks the inventory service to **hold** the seats. The inventory service runs one conditional update that marks both seats held until `now + 8 minutes`, or neither. The response carries the hold ID and expiry.
4. The customer clicks pay. The order service creates an order in `PENDING_PAYMENT` and starts a payment with the provider, using the order ID as the provider's idempotency key.
5. The provider reports the result through a webhook (and the order service polls if the webhook is late). On success, the order service asks the inventory service to **confirm**: change exactly these seats from held by this hold to sold, but only if the hold is still valid.
6. If confirmation succeeds, tickets are issued and emailed. If the hold had expired and the seats went to someone else, the order becomes `REFUND_PENDING` and the money is returned automatically.
7. Holds that are never paid simply expire. A sweeper later marks them expired and publishes the freed seats to the seat map, but correctness never depends on it.

## Seat holds, locks and expiration {#d10-ticket-holds-locks}

A **seat hold** is a temporary, exclusive reservation: for a few minutes, these seats belong to this customer, and nobody else can hold or buy them. Holds exist because paying takes time. Without them, two people could both fill in card details for the same seat, and one would be charged for a seat they cannot have. This section shows how to take a hold atomically, how expiry works without relying on timers, how confirmation must check that the hold is still alive, and how long a hold should last.

### Taking a hold: one conditional write

The rule is that checking whether seats are free and marking them held must be **one indivisible operation**. In SQL that is a single `UPDATE` whose `WHERE` clause contains the "is it free?" test:

```sql title="hold.sql (PostgreSQL, not run here)"
BEGIN;
UPDATE event_seats
SET    status = 'HELD', hold_id = $hold_id,
       hold_expires_at = now() + interval '8 minutes', version = version + 1
WHERE  event_id = $event_id
  AND  seat_id = ANY($seat_ids)
  AND  (status = 'AVAILABLE' OR (status = 'HELD' AND hold_expires_at <= now()));
-- The application compares the updated row count with the number of seats requested.
-- Equal: INSERT INTO holds ...; COMMIT.   Smaller: ROLLBACK, report the missing seats.
COMMIT;
```

Each matching row is locked as it is updated, so two transactions racing for the same seat serialize on that row: the second waits, then re-checks the `WHERE` condition against the row the first one committed, finds it no longer free, and skips it. In PostgreSQL this re-check happens even at the default `READ COMMITTED` isolation level, which is why a single conditional `UPDATE` is safe without raising the isolation level. The **row count** tells the application whether it got every seat; if not, it rolls back so a customer never ends up holding one of two adjacent seats.

The `OR (status = 'HELD' AND hold_expires_at <= now())` part is **lazy expiry**: an expired hold is treated as free by the very next write that looks at it. Note that `now()` is the database server's clock, so every application server agrees on time, whatever their own clocks say.

### Confirming: the hold must still be alive

Confirmation is the second conditional write:

```sql title="confirm.sql (PostgreSQL, not run here)"
UPDATE event_seats
SET    status = 'SOLD', order_id = $order_id, version = version + 1
WHERE  event_id = $event_id AND hold_id = $hold_id
  AND  status = 'HELD' AND hold_expires_at > now();
-- Row count must equal the number of seats in the hold, or the order cannot be confirmed.
```

The `hold_expires_at > now()` check matters. Without it, a customer whose hold expired, and whose seats were then held by someone else, could still "confirm" and overwrite the newer hold. The simulation shows holds, lazy expiry and a late confirmation, using a simulated clock in seconds:

```js title="seat-holds.js"
// Seat holds with expiry, done as all-or-nothing conditional updates.
// `now` is a simulated clock in seconds so the run is deterministic.
const HOLD_TTL = 480;                       // 8 minutes
const seats = new Map();                    // seatId -> { status, holdId, expiresAt }
for (const id of ["A1", "A2", "A3", "A4"]) seats.set(id, { status: "available" });
let nextHold = 1;

// A seat is free if it is available, or held by a hold that has run out.
const isFree = (s, now) => s.status === "available" || (s.status === "held" && s.expiresAt <= now);

function hold(user, ids, now) {
  // In SQL this is one UPDATE ... WHERE seat IN (...) AND (free condition), inside a
  // transaction that rolls back unless every row matched.
  if (!ids.every((id) => isFree(seats.get(id), now))) {
    console.log(`t=${now} ${user} hold ${ids} -> REJECTED (taken)`);
    return null;
  }
  const holdId = "h" + nextHold++;
  for (const id of ids) seats.set(id, { status: "held", holdId, expiresAt: now + HOLD_TTL });
  console.log(`t=${now} ${user} hold ${ids} -> ${holdId} until t=${now + HOLD_TTL}`);
  return holdId;
}

function confirm(user, holdId, ids, now) {
  // Succeeds only if every seat is still held by this hold and the hold is alive.
  const ok = ids.every((id) => { const s = seats.get(id);
    return s.status === "held" && s.holdId === holdId && s.expiresAt > now; });
  if (!ok) { console.log(`t=${now} ${user} confirm ${holdId} -> FAILED (hold lost)`); return false; }
  for (const id of ids) seats.set(id, { status: "sold", holdId });
  console.log(`t=${now} ${user} confirm ${holdId} -> SOLD`);
  return true;
}

const view = (now) => [...seats].map(([id, s]) =>
  `${id}:${isFree(s, now) ? "free" : s.status}`).join(" ");

const anaHold = hold("ana", ["A1", "A2"], 0);
hold("ben", ["A2", "A3"], 10);               // overlaps A2: all-or-nothing, so nothing held
const benHold = hold("ben", ["A3", "A4"], 12);
confirm("ana", anaHold, ["A1", "A2"], 200);  // paid within the window
console.log(`t=500 seats: ${view(500)}`);   // ben's hold expired at t=492
hold("cy", ["A3"], 500);                     // cy takes A3 from the expired hold
confirm("ben", benHold, ["A3", "A4"], 510);  // ben's late payment must not succeed
console.log(`t=510 seats: ${view(510)}`);
```

```output
t=0 ana hold A1,A2 -> h1 until t=480
t=10 ben hold A2,A3 -> REJECTED (taken)
t=12 ben hold A3,A4 -> h2 until t=492
t=200 ana confirm h1 -> SOLD
t=500 seats: A1:sold A2:sold A3:free A4:free
t=500 cy hold A3 -> h3 until t=980
t=510 ben confirm h2 -> FAILED (hold lost)
t=510 seats: A1:sold A2:sold A3:held A4:free
```

What happened:

1. Ana holds A1 and A2 at t=0 for 8 minutes.
2. Ben asks for A2 and A3. A2 is taken, so **nothing** is held, not even A3: the all-or-nothing rule.
3. Ben holds A3 and A4 instead. Ana pays at t=200 and her seats become sold.
4. At t=500 Ben has not paid; his hold ran out at t=492. Nobody deleted it, yet the seat view already shows A3 and A4 as free, because "free" includes "held but expired".
5. Cy holds A3 at t=500, replacing Ben's expired hold.
6. Ben's payment arrives at t=510. Confirmation checks that every seat is still held by **his** hold and that it is alive. It is not, so confirmation fails, and the order flow must refund or void his payment (the flash-sale section covers that path).

### Why not a timer or a sweeper alone

A tempting design is to schedule a job for each hold: "in 8 minutes, set these seats back to available". If that job is the only thing that frees seats, then whenever the scheduler is slow, crashes or loses jobs, seats stay held forever: **ghost holds** that show as unavailable to everyone while nobody is buying them. With lazy expiry in the write path, correctness does not depend on any background process. A **sweeper** still runs every 30 seconds or so to mark old holds expired, update the GA `held` counters, and push freed seats to the seat-map cache, so the map shows them as free promptly. If the sweeper stops, the map is a little more stale, but no seat is lost.

### Locks: pessimistic, optimistic or in Redis

The conditional update above is one of several ways to make the check-and-set atomic:

- **Pessimistic locking**: `SELECT ... FROM event_seats WHERE ... FOR UPDATE` locks the rows, the application inspects them and then updates. Useful when the decision needs logic the `WHERE` clause cannot express (for example, "no single empty seat left between two groups"). With `NOWAIT` the second transaction fails immediately instead of waiting; with `SKIP LOCKED` it skips rows others are working on, which is ideal for "give me any 2 adjacent seats in section 104", since buyers do not queue behind one another.
- **Optimistic locking**: read the rows with their `version`, decide in the application, then update `WHERE version = $seen`. Cheap when conflicts are rare; wasteful when many people want the same seat, because most attempts fail and retry.
- **Redis as a hold layer**: `SET seat:{event}:{seat} {hold_id} NX PX 480000` sets a key only if it does not exist, with an expiry of 480,000 ms. Redis is very fast and expiry is built in, so some systems take holds in Redis and write only confirmed sales to the database. The cost is two sources of truth: a Redis failover can lose recent keys (replication is asynchronous), so the database's unique constraints must still reject a second sale, and every confirmation must be checked against the database ([[c10-distributed-locks]], [[c10-lock-safety]]).

For assigned seating, the conditional update in the database is usually the best default: contention is per seat, rows are tiny, and the database is the single source of truth.

### How long should a hold last

| Hold length | Effect on buyers | Effect on inventory |
|---|---|---|
| Short (3-5 min) | Pressure; slow payers lose seats | Seats recycle quickly; fewer ghost-unavailable seats during an on-sale |
| Medium (8-10 min) | Time for card entry and 3-D Secure checks | Common default |
| Long (15+ min) | Comfortable | Seats look sold for long periods; scalpers can hold seats they do not intend to buy |

Two refinements are common. A **visible countdown** tells the customer exactly when the hold expires. A **payment extension** gives a hold a few extra minutes once the customer has submitted payment, so a slow bank challenge does not cause an expired-hold refund; the extension is capped and applies once.

```quiz
Q: Holds are released only by a scheduled job that runs 8 minutes after each hold. During a big on-sale the job queue falls 20 minutes behind. What do customers experience?
- [ ] Some seats are sold twice
- [x] Seats from abandoned holds stay unavailable for up to 28 minutes, so the event looks sold out while seats are actually free
- [ ] Holds expire early and customers lose seats while paying
- [ ] Nothing changes, because holds are stored in the database
> If the only release mechanism is a delayed job, any lag in that job keeps abandoned seats locked. Nothing is oversold (the seats are held, not double-sold), but inventory is lost for the length of the backlog, which is exactly when demand is highest. Putting the expiry condition into the hold's own `WHERE` clause (lazy expiry) frees seats the moment they expire, and the sweeper becomes a tidy-up job that correctness does not depend on.
```

## Preventing overselling under concurrency {#d10-ticket-oversell}

**Overselling** means selling more tickets than exist: two people with the same seat, or 50,010 people in a 50,000-person tier. It almost never comes from a single wrong line of code; it comes from a **race condition**, where two requests each check that inventory is available and then each write, with neither seeing the other's write in between. This section shows the race in action, compares four ways to prevent it, and explains how to handle the contention when thousands of requests target the same row.

### The race: check-then-act

The naive purchase reads the remaining count, checks it is positive, and writes back the count minus one. Each step is correct on its own. The bug is the gap between the read and the write: another request can read the same value in that gap.

| Time | Buyer 1 | Buyer 2 | `remaining` in the database |
|---|---|---|---|
| t1 | reads remaining = 1 | | 1 |
| t2 | | reads remaining = 1 | 1 |
| t3 | 1 > 0, writes remaining = 0 | | 0 |
| t4 | | 1 > 0, writes remaining = 0 | 0 |
| Result | ticket | ticket | 2 tickets sold, 1 existed |

The simulation runs five buyers against the last 2 GA tickets with three strategies. Each buyer is a JavaScript generator, and `yield` marks the point where a network round trip lets other requests run; a round-robin scheduler interleaves them deterministically, which makes the race reproducible:

```js title="oversell-race.js"
// 5 buyers race for the last 2 general-admission tickets.
// Each buyer is a generator; `yield` marks a point where another request may run
// (a network round trip to the database). The scheduler runs them round-robin.
function run(makeBuyer, label) {
  const db = { remaining: 2, sold: 0 };
  const buyers = ["b1", "b2", "b3", "b4", "b5"].map((id) => makeBuyer(db, id));
  const results = [];
  while (buyers.length) {
    for (let i = 0; i < buyers.length; i++) {
      const step = buyers[i].next();
      if (step.done) { results.push(step.value); buyers.splice(i--, 1); }
    }
  }
  console.log(`${label.padEnd(24)} sold=${db.sold} remaining=${db.remaining} ` +
    `ok=[${results.filter((r) => r.ok).map((r) => r.id)}]`);
}

// Check-then-act: read the count, decide, then write a computed value.
function* naive(db, id) {
  const seen = db.remaining;            // SELECT remaining
  yield;
  if (seen <= 0) return { id, ok: false };
  db.remaining = seen - 1;              // UPDATE ... SET remaining = <seen - 1>
  db.sold++;
  return { id, ok: true };
}

// Atomic conditional decrement: the check and the write are one statement.
function* conditional(db, id) {
  yield;                                // the request travels to the database
  // UPDATE events SET remaining = remaining - 1 WHERE id = ? AND remaining > 0
  if (db.remaining > 0) { db.remaining--; db.sold++; return { id, ok: true }; }
  return { id, ok: false };             // 0 rows updated
}

// Optimistic version check: read the row and its version, write only if unchanged.
function* optimistic(db, id) {
  for (let attempt = 1; attempt <= 3; attempt++) {
    const seen = db.remaining, version = db.version ?? 0;
    yield;
    if (seen <= 0) return { id, ok: false };
    if ((db.version ?? 0) === version) {          // UPDATE ... WHERE version = ?
      db.remaining = seen - 1; db.sold++; db.version = version + 1;
      return { id, ok: true };
    }                                             // 0 rows: someone else won, retry
  }
  return { id, ok: false };
}

run(naive, "check-then-act:");
run(conditional, "conditional update:");
run(optimistic, "optimistic + retry:");
```

```output
check-then-act:          sold=5 remaining=1 ok=[b1,b2,b3,b4,b5]
conditional update:      sold=2 remaining=0 ok=[b1,b2]
optimistic + retry:      sold=2 remaining=0 ok=[b1,b2]
```

What happened:

1. **Check-then-act** sold 5 tickets for 2 seats. Every buyer read `remaining = 2` before anyone wrote, each wrote `2 - 1 = 1`, and every buyer was told they succeeded. The final count even claims one ticket is left. This is the **lost update** anomaly, and in real traffic it happens whenever requests overlap, which during an on-sale is always.
2. **Conditional update** sold exactly 2. The check and the write are one statement executed by the database on the current value, so the third buyer's statement finds `remaining = 0` and updates zero rows.
3. **Optimistic with retry** also sold exactly 2, but with extra work: in the first round four of five buyers failed their version check and had to re-read and retry. Under heavy contention most optimistic attempts are wasted.

### Four ways to make it atomic

| Technique | How | Latency under contention | Consistency | Complexity | Choose it when |
|---|---|---|---|---|---|
| Conditional update | `UPDATE ... SET remaining = remaining - 1 WHERE remaining > 0` or seat `WHERE status = 'AVAILABLE'` | Good: one short row lock | Strong | Low | Default for counters and seats |
| Pessimistic lock | `SELECT ... FOR UPDATE`, decide, update | Waits queue up behind the lock | Strong | Medium; must keep transactions short | Decision needs logic that one `WHERE` cannot express |
| Optimistic version | `UPDATE ... WHERE version = $seen`, retry on 0 rows | Poor when many collide: retries | Strong | Medium | Conflicts are rare (normal days, different seats) |
| Unique constraint | `UNIQUE (event_id, seat_id)` on tickets; insert fails if taken | Good | Strong | Low | Always, as a final safety net |
| Atomic script in Redis | Lua script checks and decrements in one step | Excellent | Strong on one node; a failover can lose recent writes | Medium-high: two sources of truth | Extreme GA counters, with the database still confirming |

The constraints in the schema (`CHECK (sold + held <= capacity)` and the unique ticket key) are worth adding whatever technique the code uses. They turn a code bug from "oversold concert" into "an error in the logs".

### Isolation levels: what they do and do not fix

A common belief is that wrapping the naive read-then-write in a transaction fixes it. At PostgreSQL's default `READ COMMITTED` level it does not: both transactions read the old value, and the second write overwrites the first (the lost update shown above), because the write is `SET remaining = 1`, a value computed from a stale read. At `REPEATABLE READ`, PostgreSQL detects the concurrent update and aborts the second transaction with a serialization error, which the application must retry. At `SERIALIZABLE`, the database aborts any transaction that could produce a result impossible in some serial order. Higher isolation therefore does prevent the oversell, at the cost of aborts and retries under contention ([[c7-retry-serialization]]). The conditional update avoids the problem at the default level, because the decision is made inside the write.

### Hot rows: when everyone wants the same counter

Assigned seating spreads contention over thousands of seat rows. A big GA tier does the opposite: every purchase decrements the **same row**. Each update holds that row's lock until its transaction commits, so purchases are serialized; if a commit takes 2 ms, one row allows roughly 500 updates a second. With a waiting room limiting buyers to tens a second, that is plenty. Without one, or for a huge free-ticket giveaway, the row becomes the bottleneck. Remedies:

- **Keep the transaction tiny.** Decrement and commit; do payment and email outside the transaction.
- **Split the counter.** Divide the tier's capacity into N buckets (for example 10 rows of 5,000). Each request picks a bucket at random and decrements it; if a bucket is empty, it tries others. Contention drops by about N, and the sum of buckets still never exceeds capacity ([[c10-inventory-reservation]]).
- **Pre-allocate in memory.** A single in-memory process (or a Redis Lua script) owns the counter for one event and hands out reservations, writing to the database asynchronously, with the database's constraints confirming each sale. This gives the highest rate and the most complicated failure story.

```quiz
Q: A GA tier has 1,000 tickets. The code runs `SELECT remaining FROM tiers WHERE id = ?` and then `UPDATE tiers SET remaining = ? WHERE id = ?` with the value minus one, inside a transaction at PostgreSQL's default isolation level. What is the smallest change that makes overselling impossible?
- [ ] Add an index on `tiers.id`
- [ ] Cache `remaining` in Redis and read from there
- [x] Replace both statements with `UPDATE tiers SET remaining = remaining - 1 WHERE id = ? AND remaining > 0` and treat zero updated rows as sold out
- [ ] Move the `SELECT` after the `UPDATE`
> The bug is that the write uses a value computed from an earlier read, so concurrent transactions overwrite each other at `READ COMMITTED`. Expressing the check inside the `UPDATE` makes the database evaluate it on the current row under the row lock, so only as many updates succeed as there are tickets. An index changes speed, not correctness, and reading from a cache makes the stale-read problem worse. Raising the isolation level to `REPEATABLE READ` would also prevent the oversell, but then the losing transactions fail and must be retried.
```

## Flash-sale queues, fairness and idempotent payment {#d10-ticket-flash-sale}

A **flash sale** (or **on-sale**) is the moment tickets for a high-demand event are released: a crowd much larger than the inventory arrives at once. The previous sections made each seat decision correct; this section makes the whole sale survivable and fair. It covers the **virtual waiting room** that meters people into the purchase flow, what fairness means and how bots are handled, and the **idempotent payment** flow that keeps retries, duplicate notifications and late payments from charging twice or overselling.

### The virtual waiting room

A **virtual waiting room** is a queue in front of the purchase flow. Instead of letting 2 million people hammer the inventory service, the system lets in a controlled number of buyers per second and keeps everyone else on a lightweight waiting page that shows their position. Its parts:

- **A static waiting page** served from the CDN, so the crowd's page loads cost almost nothing.
- **A queue service** that records each arrival and assigns a position. It stores little more than `(event, queue_id, position, status)` and can be built on an in-memory sorted set or a managed queue; it is deliberately separate from the inventory database, so the crowd never touches inventory.
- **An admission controller** that moves people from waiting to admitted at a rate chosen from what the purchase flow can finish (the estimate above used about 21 per second to keep 5,000 buyers inside), and that admits more as buyers leave.
- **Access tokens.** An admitted user receives a signed, short-lived token bound to their account and this event. The booking API rejects holds without a valid token, so skipping the queue by calling the API directly does not work.

The waiting page polls the queue service every 10 to 30 seconds. That polling is the largest traffic in the system, so the response is tiny and served by a horizontally scaled, stateless tier reading a fast store.

### Fairness

"First come, first served" sounds fair but rewards the wrong things when a sale has a start time. Everyone who opened the page before 10:00 is equally early; ordering them by the millisecond their request reached the server rewards network latency and automated scripts. The common approach is:

- **Before opening:** everyone who arrives during a pre-sale window (say the 15 minutes before) gets a **random position** among that group.
- **After opening:** later arrivals queue behind them in arrival order.
- **Limits:** a maximum number of tickets per account and per payment card, one queue position per account, and **verified fan** registration ahead of the sale for the most extreme demand, where accounts are checked in advance and invited by code.

Bots are handled in layers: rate limits per IP address and account, browser challenges at queue entry, device and behaviour signals, and the per-account limits that make running many bots less profitable. No layer is perfect, so the inventory rules (per-account limits enforced at hold time) are the backstop.

### Idempotent payment and confirmation

Payment crosses a boundary the system does not control. The customer's browser may retry; the payment provider may send its webhook twice or late; the network may drop the response after the provider has charged the card. The order flow must produce **exactly one** outcome per order. Three mechanisms combine:

1. **An idempotency key per order** sent to the payment provider. If the order service retries the charge, the provider returns the original result instead of charging again ([[d10-payment-idempotency]] covers this in depth).
2. **Deduplicated notifications.** The order row stores the provider's payment ID with a unique constraint; a second webhook for the same payment finds the order already updated and does nothing.
3. **A defined path for late payments.** If the payment succeeds after the hold expired and the seats were resold, confirmation fails (as in the seat-hold simulation), and the order moves to `REFUND_PENDING`, which refunds automatically. An even safer pattern is to **authorize** the card first (reserving funds without moving them), then confirm the seats, then **capture** the payment; if confirmation fails, the authorization is voided and the customer is never charged.

The simulation shows a small waiting room with random pre-sale ordering and single-use tokens, then the confirmation step receiving a retry, a duplicate webhook and a payment that arrived after its hold was lost:

```js title="waiting-room-and-confirm.js"
// A virtual waiting room plus idempotent order confirmation. Deterministic PRNG.
let seed = 7;
const rand = () => ((seed = (seed * 1103515245 + 12345) % 2147483648) / 2147483648);

// 1. Fans who arrive before the sale opens get a random place; later fans queue behind.
const early = ["u1", "u2", "u3", "u4", "u5", "u6"];
const late = ["u7", "u8"];
const shuffled = early.map((u) => [rand(), u]).sort((a, b) => a[0] - b[0]).map((x) => x[1]);
const queue = [...shuffled, ...late];
console.log("queue order:", queue.join(" "));

// 2. Admit 3 per tick; each admitted fan gets a one-time token valid for this sale.
const tokens = new Map();
let tick = 0;
while (queue.length) {
  const batch = queue.splice(0, 3);
  batch.forEach((u, i) => tokens.set(`tok-${tick}-${i}`, { user: u, used: false }));
  console.log(`tick ${tick}: admit ${batch.join(" ")}`);
  tick++;
}

// The booking API accepts a request only with an unused token; sharing it does not help.
function enter(token) {
  const t = tokens.get(token);
  if (!t) return "rejected: no token";
  if (t.used) return "rejected: token already used";
  t.used = true;
  return `ok, ${t.user} may pick seats`;
}
console.log("enter tok-0-2:", enter("tok-0-2"));
console.log("enter tok-0-2:", enter("tok-0-2"));
console.log("enter forged :", enter("tok-9-9"));

// 3. Idempotent confirmation: one order per idempotency key, whatever arrives twice.
const orders = new Map();               // idempotencyKey -> order
const paymentsSeen = new Set();         // provider payment ids already applied
function confirmOrder(key, holdValid, paymentId) {
  if (orders.has(key)) return `replay -> ${orders.get(key).status}`;
  if (paymentsSeen.has(paymentId)) return "duplicate payment event ignored";
  paymentsSeen.add(paymentId);
  const order = { status: holdValid ? "CONFIRMED" : "REFUND_ISSUED" };
  orders.set(key, order);
  return order.status;
}
console.log("client confirm      :", confirmOrder("ord-u3-1", true, "pay_91"));
console.log("client retry        :", confirmOrder("ord-u3-1", true, "pay_91"));
console.log("provider webhook x2 :", confirmOrder("ord-u3-1", true, "pay_91"));
console.log("paid after hold lost:", confirmOrder("ord-u8-1", false, "pay_92"));
console.log("orders:", [...orders].map(([k, o]) => `${k}=${o.status}`).join(" "));
```

```output
queue order: u2 u6 u3 u1 u5 u4 u7 u8
tick 0: admit u2 u6 u3
tick 1: admit u1 u5 u4
tick 2: admit u7 u8
enter tok-0-2: ok, u3 may pick seats
enter tok-0-2: rejected: token already used
enter forged : rejected: no token
client confirm      : CONFIRMED
client retry        : replay -> CONFIRMED
provider webhook x2 : replay -> CONFIRMED
paid after hold lost: REFUND_ISSUED
orders: ord-u3-1=CONFIRMED ord-u8-1=REFUND_ISSUED
```

What happened:

1. **Pre-sale arrivals are shuffled.** u1 to u6 arrived before opening and receive random positions (u2 first, u4 sixth); u7 and u8 arrived after opening and queue behind them in order. The pseudo-random generator is seeded, so the order is reproducible.
2. **Admission is metered**: three people per tick. Each admitted person gets a token.
3. **Tokens work once.** u3's token admits them to the purchase flow; replaying it, or forging one, is rejected. (Real tokens are signed with a server key and expire after a few minutes; this sketch uses a lookup table.)
4. **Confirmation is idempotent.** The client's first confirm creates the order. The client's retry and two copies of the provider's webhook all carry the same order key, so they replay the stored result instead of creating new orders.
5. **A late payment is refunded.** u8 paid after their hold was lost; the order records `REFUND_ISSUED`, and no seat was taken from anyone.

### What happens during an on-sale, step by step

1. Minutes before the start, the event page switches to the waiting page; arrivals get queue IDs. The inventory and seat-map caches are warmed.
2. At the start time, pre-sale arrivals are shuffled and admission begins at the planned rate.
3. Admitted buyers see the seat map (a cached snapshot updated every few seconds) and hold seats with conditional writes.
4. The admission controller watches active buyers, hold conversion and inventory latency, and adjusts the rate: faster if buyers finish quickly, slower if the inventory database is under strain.
5. When remaining inventory reaches zero (counting active holds), the waiting room tells everyone still queued that the event is sold out, but keeps a small trickle admitted in case holds expire.
6. After the sale, the sweeper releases expired holds, and freed seats go to the next people in line.

```quiz
Q: During an on-sale, the payment provider's webhook for one order arrives twice, ten seconds apart, and the customer's browser also retries the confirmation call. What prevents three orders or three charges?
- [ ] The waiting room admits each customer only once
- [ ] Seat holds expire after 8 minutes
- [x] The charge uses the order ID as the provider's idempotency key, and the order row stores the provider's payment ID under a unique constraint, so repeats replay the existing result
- [ ] Webhooks are delivered exactly once by the provider
> Providers deliver webhooks at least once, and browsers retry, so duplicates are normal. The idempotency key stops the provider from charging twice when the order service retries, and the unique payment ID (or order key) on the order row makes every later copy a no-op that returns the existing state. The waiting room and hold expiry address other problems: load and abandoned seats.
```

## Scaling and bottlenecks

| Stage | Design | What breaks next |
|---|---|---|
| 1. Start | One database; read seats, then update | Double booking from check-then-act races |
| 2. Correct | Conditional updates, holds with lazy expiry, unique constraints | On-sale traffic overwhelms the database and app servers |
| 3. Read/write split | CDN for event pages, cached seat-map snapshots, read replicas for browsing | Bots and refresh storms still reach the hold API |
| 4. Waiting room | Queue with admission tokens, per-account limits, rate limits | One hot event's GA counter row; payment provider limits |
| 5. Isolate hot events | Inventory sharded by event; hot events on dedicated shards; split GA counters | Cross-region buyers and multi-region availability |

Specific scaling points:

- **Browsing scales by caching.** Seat-map snapshots are rebuilt every few seconds from the change stream and served from the CDN. A buyer may see a seat as free that was just taken; the hold returns 409 and the client refreshes that section.
- **Inventory scales by event.** All writes for an event go to one shard, which keeps transactions local and simple. Spreading events over shards scales the platform; a single huge event is handled by the waiting room, not by splitting it across databases.
- **Payment provider limits** can be the real ceiling during an on-sale. Agree on limits in advance, and let the admission rate follow the provider's capacity.
- **Ticket issuing and email are asynchronous**, through a queue after confirmation, so they never slow the purchase path.

## Failure handling

**The inventory database primary fails mid-sale.** Holds and confirmations fail; the booking API returns errors and the waiting room pauses admission. A replica is promoted ([[d5-replica-failover]]). With synchronous replication to the standby, no committed hold or sale is lost; with asynchronous replication, the last few commits may be missing, which is why many ticketing systems use synchronous replication for inventory. The system **fails closed**: it stops selling rather than selling from a possibly stale copy.

**The payment provider times out.** The order stays `PENDING_PAYMENT`; the hold is extended once; a background job queries the provider by idempotency key until the outcome is known. If the payment succeeded, confirmation proceeds (or refunds if the hold was lost); if it failed, the hold is released.

**Payment succeeded, but confirmation crashed before writing.** The webhook or the polling job retries confirmation. A reconciliation job compares the provider's successful payments with confirmed orders every few minutes and completes or refunds any stragglers.

**The sweeper stops.** No correctness impact thanks to lazy expiry; seat maps show expired holds as taken a little longer. Alert on the age of the oldest expired-but-unswept hold.

**The waiting-room service fails.** Admission pauses, so the crowd waits on the static page; inventory stays safe. The queue state must be replicated so positions survive a restart; if positions are lost, re-queueing everyone randomly is fairer than letting everyone in.

**A cache serves a stale seat map.** Customers try seats that are gone and get 409s. Annoying, never incorrect, because the hold checks the database.

**A Redis hold layer loses keys in a failover** (if used). Some seats appear free in Redis while held in the database; the database's conditional confirm and unique ticket constraint reject the second buyer at confirmation, who is refunded or never charged with the authorize-then-capture flow.

## Trade-offs

| Decision | Option A | Option B | Choose A when | Choose B when |
|---|---|---|---|---|
| Atomic seat decision | Conditional update in the database | Pessimistic `FOR UPDATE` | Simple free or taken checks | Complex seat rules evaluated in code |
| Hold store | Database rows with expiry columns | Redis keys with TTL, database confirms | One source of truth; moderate rates | Extreme hold rates and you can run two stores carefully |
| Expiry | Lazy, in the write's `WHERE` clause, plus a sweeper | Timer or sweeper only | Always for correctness | Never as the only mechanism |
| GA inventory | One counter row | Split counter buckets | Waiting room keeps the rate modest | Very high purchase rate per tier |
| On-sale access | Waiting room with random pre-sale order | Open access, first come first served | Demand far above supply | Normal sales |
| Payment | Authorize, confirm seats, capture | Charge, then confirm, refund on failure | Card payments that support authorization | Methods without separate authorization |
| Allocation | First come first served within the queue | Lottery after a registration window | Moderate oversubscription | Extreme demand, where a lottery is fairer and calmer |

On the module's five axes: database conditional updates give strong **consistency** with low **complexity**; Redis holds buy **latency** at the cost of complexity and a weaker **failure** story; the waiting room adds infrastructure **cost** that is idle most of the year, but it is what keeps latency and correctness intact during the few minutes that matter.

## A 45-minute interview walkthrough

**Minutes 0-5: requirements.** Ask: assigned seating, GA or both? Hold duration? Expected on-sale size? Per-customer limits? Refund policy? State the invariant first: never sell a seat twice, never exceed capacity. Browsing may be stale; holds must be exact.

**Minutes 5-10: estimates.** "A normal day is about a million bookings, a dozen a second. The interesting case is an on-sale: 2 million people for 60,000 seats, 83 fans per order. If they all reload, that's around 200,000 requests a second at one event, so I'll put a waiting room in front and admit about 20 buyers a second, which sells the stadium in about 20 minutes and keeps inventory writes in the tens a second."

**Minutes 10-15: API and data model.** Queue join and status, hold with idempotency key and access token, checkout, order status, payment webhook. Seats as rows with status, hold ID and expiry; GA as counters with a check constraint; unique ticket per seat.

**Minutes 15-22: high-level design.** Draw the CDN and seat-map cache, waiting room, booking API, inventory service and database, order service, payment provider, sweeper. Walk one purchase from queue to ticket.

**Minutes 22-40: deep dives.** Holds (conditional update, lazy expiry, confirm checks the hold); overselling (show the check-then-act race, then the fixes and their contention behaviour); on-sale (waiting room, fairness, bots, idempotent payment and late payments).

**Minutes 40-45: failures and wrap-up.** Database failover fails closed; payment timeouts resolved by polling and reconciliation; sweeper loss harmless. Mention lotteries, resale and dynamic pricing as extensions.

At mid-level, an atomic hold with expiry and a clear explanation of the race is a good result. At senior level, interviewers expect the waiting-room design with its admission math, fairness reasoning, the late-payment path, hot-row handling for GA, and a failure story that fails closed.

## Common mistakes

- **Check-then-act without atomicity.** Reading availability and writing later is the classic oversell; put the check inside the write.
- **Believing a transaction alone fixes it.** At `READ COMMITTED`, a read-modify-write inside a transaction still loses updates.
- **Relying on a timer to expire holds.** A lagging scheduler creates ghost holds; check expiry in the write path.
- **Confirming without checking the hold is alive.** A late payment then overwrites someone else's newer hold.
- **Letting the crowd reach inventory.** Without a waiting room, bots and refreshes decide who gets tickets and the database falls over.
- **Caching availability for writes.** Seat maps may be stale; holds must always consult the database.
- **Non-idempotent payment handling.** Duplicate webhooks and retries must replay, not create new orders or charges.
- **No constraint backstop.** Unique and check constraints are cheap insurance against code bugs.

## Interview perspective

**"How do you prevent two people buying the same seat?"** A conditional update that marks the seat held only if it is free or its hold expired, checked by row count, all-or-nothing for multiple seats, with a unique constraint on tickets as the final guard.

**"What happens when a user abandons checkout?"** The hold expires by time; the next write treats it as free; the sweeper updates the seat map. No timer needs to fire for correctness.

**"100,000 people want 1,000 seats in the first minute. Walk me through it."** Waiting room with random pre-sale ordering, admission at a rate the flow can finish, signed tokens checked on every write, per-account limits, cached seat maps, conditional holds.

**"Payment succeeded but the hold expired. Now what?"** Confirm fails; refund automatically, or better, authorize before confirming and capture only after the seats are confirmed.

**"How would you handle general admission with 100,000 tickets?"** One counter with a check constraint if the waiting room limits the rate; split counters if not; possibly an in-memory or Redis allocator with the database confirming.

**Follow-ups interviewers push on:** keeping groups together and avoiding single empty seats (use `FOR UPDATE SKIP LOCKED` over candidate blocks and apply seat rules in code); real-time seat-map updates (push changes over WebSockets or server-sent events from the change stream, [[d6-sse]]); resale and transfers (ownership changes recorded as new events, barcodes rotated); lotteries for extreme demand; scanning tickets at the gate offline (signed barcodes verifiable without the network, synced to prevent double entry).

> [!INTERVIEW] What a strong answer sounds like
> "The invariant is one seat, one buyer, so every seat decision is a single conditional write in the database: hold only if the seat is free or its hold has expired, confirm only if this hold is still alive. Expiry is part of the condition, not a timer, so nothing depends on a background job. On-sales are a load problem layered on top: a waiting room admits buyers at a rate the inventory and payment paths can finish, with random ordering for people who arrived before the start and signed tokens so nobody skips it. Payment is idempotent by order ID, and a payment that arrives after its hold expired is refunded automatically."

## Practice

### Easy: admission rate

A theatre has 2,400 seats and an on-sale with 150,000 people in the waiting room. Orders average 3 tickets. You want 1,000 buyers inside the purchase flow at any time; each takes about 5 minutes from admission to paying or leaving. (1) What admission rate should you use? (2) Roughly how long until the theatre sells out, assuming every admitted buyer buys? (3) How many people in the queue can possibly get tickets?

> [!HINT] Approach and solution
> (1) 1,000 buyers ÷ 300 seconds ≈ 3.3 admissions a second. (2) 2,400 ÷ 3 = 800 orders. At 3.3 a second, 800 admissions take about 240 seconds, but each buyer takes 5 minutes to finish, so the last seats sell at about 4 + 5 = 9 minutes (fewer if some admitted buyers leave, more if many abandon holds). (3) About 800 of 150,000, roughly 0.5%. The waiting room should tell the rest early, rather than let them wait for nothing.

### Medium: the phantom sold-out bug

During last week's sale, the event showed "sold out" for 25 minutes while 600 seats were actually free, then those seats reappeared and sold. The design: holds are rows in a `holds` table; a cron job runs every minute and deletes holds older than 10 minutes and resets their seats; the hold query checks `status = 'AVAILABLE'` only. Logs show the cron job's run time grew from 2 seconds to 3 minutes under load, and two runs overlapped. Diagnose and fix.

> [!HINT] Approach and solution
> Correctness depends entirely on the cron job, and its runs slowed down and overlapped (probably contending for the same rows), so expired holds stayed in place: seats were ghost-held. Fix: put expiry into the hold condition, `status = 'AVAILABLE' OR (status = 'HELD' AND hold_expires_at <= now())`, so expired holds are reusable instantly; make confirmation check `hold_expires_at > now()`. Keep the sweeper but make it incremental (process expired holds in small batches with `FOR UPDATE SKIP LOCKED`, so concurrent runs share the work instead of blocking each other), and alert on the oldest expired-unswept hold. The seat-map cache should compute "available" with the same expiry rule.

### Hard: a 200,000-ticket free festival giveaway

A city festival gives away 200,000 free GA tickets, limit 2 per person, opening at noon. Expect 3 million people. There is no payment step, so buyers finish in seconds. Design the inventory and admission so the giveaway does not oversell, is fair, and finishes in under 15 minutes.

> [!HINT] Approach and solution
> Without payment, buyers finish in seconds, so the waiting room can admit quickly: 200,000 tickets ÷ 2 per order = 100,000 orders in 15 minutes ≈ 110 orders a second; plan for 300 to 500 a second to finish early. A single GA counter row at a few hundred updates a second is near its limit, so split the capacity into 20 bucket rows of 10,000, each with `CHECK (sold <= capacity)`, and pick buckets at random, falling back to others when one is empty. Enforce "2 per person" with a unique row per (event, verified account) inserted in the same transaction as the decrement. Fairness: everyone who arrives before noon gets a random position; require accounts verified in advance (phone number) to reduce bots. Tokens from the waiting room are required for the claim call. When all buckets hit zero, the waiting room announces "all tickets claimed" immediately. Optionally, run it as a lottery: registration for a day, random draw, which removes the noon spike entirely.

## Quick revision {#quick-revision}

- Invariant: one seat, one buyer; GA never above capacity. Fail closed when unsure. Browsing may be stale; holds must be exact.
- Estimates (2M fans, 60k seats, 2.5 per order): 83 fans per order; ~200k req/s without a queue; admit ~21/s to keep 5,000 buyers inside; sells out in ~20 min; seat table ~7 MB.
- Holds: one conditional `UPDATE` marks all requested seats held if free or expired; row count must match; all-or-nothing. Use the database clock.
- Lazy expiry inside the write; sweeper only tidies and refreshes the seat map. Confirm only if the hold is still held by this hold ID and not expired.
- Oversell: check-then-act loses updates even inside a `READ COMMITTED` transaction. Fixes: conditional update (default), `FOR UPDATE` (complex rules, `SKIP LOCKED` for best-available), optimistic versions (rare conflicts), Redis Lua (extreme rates, database confirms). Always add unique and check constraints.
- Hot GA row: keep transactions tiny, split counters into buckets, or an in-memory allocator.
- Waiting room: static page from CDN, queue service, admission controller, signed short-lived tokens checked on writes. Fair order: random among pre-sale arrivals, then arrival order; per-account limits; bot defences in layers.
- Payment: idempotency key per order, unique provider payment ID on orders, late payment after expiry is refunded; authorize, confirm, then capture avoids charging at all.
- Failures: database failover fails closed; payment timeout leads to polling and reconciliation; sweeper loss is harmless; queue state replicated.

## Key takeaways {#key-takeaways}

- Ticketing is defined by one invariant, one seat one buyer, and every seat decision should be a single conditional write that the database evaluates on current data.
- Holds make payment possible; put their expiry into the write's condition so no background job is needed for correctness, and confirm only holds that are still alive.
- Overselling comes from check-then-act races; conditional updates fix them cheaply, other techniques trade contention behaviour and complexity, and constraints are the safety net.
- On-sales are a load and fairness problem: a waiting room turns a crowd into a metered flow, random pre-sale ordering removes the speed race, and tokens stop queue skipping.
- Payment is an external, retrying, at-least-once system; idempotency keys, unique payment references and an automatic refund path make every order end in exactly one state.
