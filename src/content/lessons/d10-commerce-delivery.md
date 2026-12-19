---
summary: Design a platform like Amazon, Swiggy or DoorDash where millions of people browse a catalogue, search, order, pay and track a delivery in real time, and where a flash sale can send a million buyers at a hundred items in the same second. The lesson covers requirements, estimates, API, data model and architecture, then goes deep on catalogue, search and inventory, the order saga with payment and fulfilment, flash sales with hot keys and fair admission, and delivery tracking with event-driven updates, with runnable simulations.
difficulty: advanced
minutes: 120
objectives:
  - Gather requirements for a commerce and delivery platform and estimate browse, search, order, flash-sale and courier-location rates from stated assumptions
  - Design catalogue storage, a search index fed by change events, and inventory reservations that never oversell
  - Design an order saga across inventory, payment, merchant and fulfilment services, with idempotent steps, compensations and crash recovery
  - Design a flash sale that protects hot keys and admits buyers fairly, and a tracking pipeline that turns courier GPS and order events into live customer updates
  - Walk through failures of each component and present the design in a 45-minute interview
---

## Introduction

An **e-commerce platform** lets people find products, put them in a cart, pay, and receive them. A **food delivery platform** does the same with restaurant menus, but the "product" is cooked to order and carried by a courier within about half an hour. Amazon, Flipkart, Shopify stores, DoorDash, Uber Eats, Swiggy and Deliveroo all combine the same parts: a **catalogue** of things to buy, **search** over it, **inventory** that says what is actually available, an **order** process that takes payment and coordinates several parties, and **fulfilment** that gets the goods to the customer while showing progress.

Each part is a classic system design problem on its own, and the interesting difficulties lie where they meet. The catalogue is read millions of times for every write, so it wants caching and denormalised search indexes, but the stock count shown next to an item must not promise what is not there. An order touches inventory, payment, the merchant and logistics, which are separate services with separate databases, so there is no single transaction to make it all-or-nothing. A flash sale concentrates a million requests on one product row in one second. Tracking turns a stream of courier GPS points into a live map for hundreds of thousands of hungry customers.

An everyday picture: a large shopping centre with a food court. The directory boards and shop windows are the catalogue and search. The stockroom is inventory, and a shop assistant can put an item aside for you while you go to the cash desk. Paying, the kitchen accepting your order, and a runner bringing it to your table is the order saga. A queue outside a shop on the morning of a big release, with a guard letting people in a few at a time, is a flash sale with fair admission. The screen showing "your order is being prepared... on its way" is tracking. The analogy stops working at the cash desk: in a shop, paying and taking the item happen in one place, while online they happen in different systems that can each fail independently.

## Before you start

- [[d5-search]], [[d5-inverted-index]] and [[d5-search-indexing-pipeline]] explain the search index used for the catalogue.
- [[d5-cdc-materialized-views]] and [[d4-outbox-cdc]] explain feeding search and other read models from database changes.
- [[d4-saga]], [[d4-compensation]] and [[d4-workflow-engines]] explain multi-service transactions without two-phase commit.
- [[d10-payments]] and [[d10-payment-idempotency]] explain payment flows and idempotency keys; this lesson uses them as a step in the order.
- [[d10-ticket-booking]] and its sections [[d10-ticket-holds-locks]] and [[d10-ticket-flash-sale]] cover seat holds and ticket rushes, a close cousin of flash sales.
- [[d5-hot-partitions]], [[d7-load-shedding]] and [[d7-rate-limiting]] explain hot keys and protecting a system from overload.
- [[d10-uber-location-index]] covers indexing moving drivers, which applies to couriers here.

## Requirements

### Functional requirements

1. **Catalogue**: products (or restaurant menu items) with titles, descriptions, images, prices, variants and attributes; merchants manage their own listings.
2. **Search and browse**: free-text search with filters (category, price, brand, rating, delivery time, open now), sorting and ranking; restaurants and stores near the customer.
3. **Availability**: show whether an item is in stock (or a restaurant open and accepting orders) and how soon it can arrive.
4. **Cart and checkout**: add items, apply promotions, pick an address and delivery slot, pay.
5. **Order processing**: reserve stock, take payment, notify the merchant, arrange fulfilment (warehouse shipment or courier pickup), handle cancellations and refunds.
6. **Flash sales**: limited quantities at a set start time, sold fairly without overselling.
7. **Tracking**: live order status and, for food delivery, the courier's position and an estimated time of arrival (ETA); notifications at each step.

Out of scope unless asked: recommendations, reviews, seller payouts and accounting, returns logistics, fraud models (mentioned where they touch the order path).

### Non-functional requirements

| Requirement | Target | Why |
|---|---|---|
| Browse and search latency | Product page p99 under 200 ms; search p99 under 300 ms | Slow pages lose sales |
| Availability | 99.95%+ for browse, search and checkout | Downtime is lost revenue, visibly |
| Inventory correctness | Never sell more units than exist; tolerate showing "in stock" slightly stale on listing pages | Overselling means cancelled orders and angry customers |
| Order correctness | Every order ends confirmed or cancelled with money returned; no double charges | Money and trust |
| Flash-sale resilience | Survive 100x normal traffic on a few items without harming the rest of the site | Sales are planned and advertised |
| Tracking freshness | Courier position on the customer's map within a few seconds; status changes within seconds | Customers watch the map |
| Scalability | Peaks at meal times (food) and sale events (retail) | Load is very uneven |

The table already shows a split personality: browsing wants **high availability and tolerates staleness**, while stock and money need **strong correctness at the point of sale**. Much of the design is about keeping those two worlds apart.

## Scale estimates

Assumptions:

- 50 million daily active users; each views 10 product or menu pages a day.
- 200 million searches per day.
- 5 million orders per day. Normal peak (dinner) is 4x average; a big sale event is 20x average on the order path.
- A flash sale: 1 million people waiting for 10,000 units, most of them pressing Buy within the first few seconds.
- 500,000 couriers on shift at the dinner peak, each sending a GPS point every 4 seconds.
- 100 million catalogue items (products, variants and menu items) at about 5 KB of structured data each, plus images served by a content delivery network (CDN).

**Page views.** 50 × 10⁶ × 10 = 5 × 10⁸ per day ≈ **5,800 per second** average, about **29,000 per second** at a 5x peak. Most of this is served from caches and the CDN.

**Search.** 2 × 10⁸ / 86,400 ≈ **2,300 queries per second** average, perhaps 10,000 at peak, spread across a sharded search cluster.

**Orders.** 5 × 10⁶ / 86,400 ≈ **58 per second** average; 230 per second at dinner; about **1,160 per second** during a sale event. Each order makes several service calls and writes, but this is a modest rate for partitioned databases. The order path is hard because of correctness, not volume.

**Flash sale.** 1 million requests in, say, 10 seconds is **100,000 requests per second** aimed at one product's stock count. A single database row can handle perhaps a few thousand locked updates per second. This is the hot-key problem in its purest form.

**Courier locations.** 500,000 / 4 = **125,000 location writes per second** at peak. Each is about 100 bytes, so 12.5 MB/s of ingest, and keeping only the latest position per courier in memory needs 500,000 × 100 B = **50 MB**, trivial. History for analytics: 125,000 × 100 B × 4 hours of peak-like load ≈ 180 GB per day, written to cheap storage.

**Catalogue storage.** 10⁸ × 5 KB = **500 GB** of item data, which fits on one large database but is sharded for write throughput and isolation between merchants; the search index is a similar size plus overhead.

What the numbers say: reads dominate browsing and search (cache and index them); the order path is low-volume but must be correct; two hot spots need special designs: the flash-sale stock key and the courier location stream.

## API

```http
GET  /v1/search?q=running+shoes&size=10&maxPrice=8000&sort=relevance&cursor=...
GET  /v1/products/{productId}                     → details, price, availability hint
GET  /v1/stores?lat=12.97&lng=77.59&open=true     → nearby restaurants or stores

POST /v1/cart/items              { productId, variantId, qty }
POST /v1/checkout
Idempotency-Key: 9a1d7c52-5e0b-4f0e-8c6a-1f3d2b7e4a90
{ "cartId": "cart_8f2", "addressId": "addr_19", "paymentMethodId": "pm_card_77",
  "expectedTotal": { "value": 12497, "currency": "INR" } }

202 Accepted
{ "orderId": "ord_01J9ZK4P7Q", "status": "PENDING" }

GET  /v1/orders/{orderId}                         → status, items, ETA
GET  /v1/orders/{orderId}/events                  → Server-Sent Events: status, courier position
POST /v1/orders/{orderId}/cancel
POST /v1/sales/{saleId}/queue                     → joins the waiting room; returns a ticket
GET  /v1/sales/{saleId}/queue/{ticket}            → position, or an admission token
```

Three details matter. Checkout carries an **idempotency key** so a double tap or a retry after a timeout cannot create two orders or two charges ([[d6-idempotency]]). It sends the **expected total**, so if a price changed since the cart was built, the server rejects the checkout and shows the new price rather than charging a surprise amount. And checkout returns **202 Accepted** with a pending order, because the order passes through several services; the client follows progress through the events stream. Flash sales add a separate **queue** endpoint so the hot product is never reached without an admission token.

## Data model

| Store | Key | Main fields | Notes |
|---|---|---|---|
| Catalogue (document or relational) | product_id | merchant, title, attributes, variants, images, status, version | Source of truth for listings, sharded by merchant or product |
| Prices and promotions | (product_id, variant_id) | list price, sale price, valid from/to | Separate because they change often |
| Search index | document per variant or menu item | denormalised text, facets, price, rating, geo point, in-stock flag | Derived from catalogue, inventory and ratings |
| Inventory | (sku, location) | on_hand, reserved, version | Strongly consistent; sharded by SKU |
| Reservations | (sku, order_id) | qty, expires_at, status | Holds during checkout |
| Orders | order_id | customer, merchant, items, amounts, status, saga state, version | Sharded by order_id; index by customer |
| Payments | payment_id | order_id, idempotency key, provider reference, status | See [[d10-payments]] |
| Deliveries | delivery_id | order_id, courier_id, pickup and drop-off, status, ETA | Food and last-mile |
| Courier locations | courier_id | lat, lng, heading, timestamp | In memory (latest) plus a stream (history) |
| Outbox | (service, seq) | event type, payload | One per service, for reliable events |

**Merchants own their catalogue; the platform owns inventory and orders.** Splitting catalogue (rich, read-heavy, eventually consistent) from inventory (tiny, write-heavy, strongly consistent) is the most important data-model decision here.

## High-level design

```mermaid title="Commerce and delivery: read side, order saga, flash-sale gate and tracking"
flowchart LR
  U["Apps and web"] --> CDN["CDN: images, static pages"]
  U --> GW["API gateway"]
  GW --> CAT["Catalogue service"]
  GW --> SRCH["Search service"]
  GW --> CART["Cart and checkout"]
  GW --> WR["Waiting room for sales"]
  WR --> CART
  CART --> ORCH["Order orchestrator"]
  ORCH --> INV["Inventory service"]
  ORCH --> PAY["Payment service"]
  ORCH --> MER["Merchant service and tablet app"]
  ORCH --> FUL["Fulfilment and dispatch"]
  CAT --> BUS["Event bus"]
  INV --> BUS
  ORCH --> BUS
  BUS --> IDX["Search indexer"]
  IDX --> SRCH
  CR["Courier apps"] --> LOC["Location ingest"]
  LOC --> FUL
  BUS --> TRK["Tracking and notifications"]
  LOC --> TRK
  TRK --> U
```

Notice the two halves. The left and top (catalogue, search, CDN) are a **read side** fed asynchronously through the event bus. The middle (cart, orchestrator, inventory, payment, merchant, fulfilment) is the **write side**, where correctness lives. The waiting room sits in front of checkout only for flash sales, and tracking consumes events from both the order flow and courier locations.

### Why each component exists

- **CDN** serves images and cacheable pages near users, removing most bytes from the origin ([[d5-cdn]]).
- **Catalogue service** stores and validates merchant listings, and publishes a change event for every update.
- **Search service** answers queries from an inverted index with facets, geo filters and ranking; it never queries the catalogue database on the request path.
- **Cart and checkout** builds the order, recomputes prices and promotions on the server, and hands a validated order to the orchestrator.
- **Order orchestrator** runs the order saga: it calls inventory, payment, merchant and fulfilment in order, records progress, and compensates on failure.
- **Inventory service** owns stock counts and reservations, with atomic conditional updates.
- **Payment service** authorises, captures, voids and refunds through payment providers, idempotently.
- **Merchant service** delivers orders to the merchant (a restaurant tablet or a warehouse system) and records acceptance and readiness.
- **Fulfilment and dispatch** assigns couriers (food) or creates shipments (retail), and computes ETAs.
- **Waiting room** absorbs flash-sale crowds and admits buyers at a controlled rate.
- **Location ingest** receives courier GPS points at high rate and keeps the latest position per courier.
- **Tracking and notifications** turns order events and positions into customer-facing updates and push messages.

## Catalog, Search & Inventory {#d10-commerce-catalog-search}

The **catalogue** is the collection of everything that can be bought: each product's title, description, images, attributes (size, colour, cuisine), variants and price. **Search** lets people find items by typing words and applying filters, and ranks the results. **Inventory** is the count of units actually available to sell, per item and per location (warehouse, store or restaurant). They look like one thing to a shopper ("is this shoe in my size, and can I get it tomorrow?") but have very different data shapes and consistency needs, so a good design keeps them separate and connects them with events.

### The catalogue

Catalogue data is rich, irregular and read-heavy. A television has screen size and refresh rate; a T-shirt has size and colour; a biryani has spice level and add-ons. A **document store** or a relational table with a JSON attributes column handles this flexibility well ([[d5-document]]). Writes come from merchants and internal teams (thousands per second at most), reads from every page view (tens of thousands per second), so the catalogue is served through caches: a distributed cache in front of the database for product details, and the CDN for images and fully rendered pages where possible ([[d5-cache-aside-read-through]]).

Each catalogue change bumps a **version** and writes an event to an outbox in the same transaction ([[d4-outbox-cdc]]). Downstream consumers (search indexer, caches, recommendation features) process these events. Using a version makes consumers safe against reordering: an indexer that receives version 7 after version 8 ignores it.

**Prices** often live in their own service, because they change far more often than descriptions (promotions, dynamic pricing) and are legally sensitive: the price charged must match the price shown at checkout. The checkout path always recomputes prices on the server from the price service, never trusting the cart or the search index.

### Search

Search runs on an **inverted index** ([[d5-inverted-index]]): for every word, the list of documents containing it. A search engine such as Elasticsearch or OpenSearch, or a custom engine at very large scale, holds one **denormalised document** per searchable item: title and description text (analysed into words, with stemming and synonyms), facet fields (brand, category, price, rating, dietary tags), a geo point for restaurants, and an **in-stock** or **open now** flag.

The indexing pipeline consumes catalogue, price, rating and inventory events, builds the denormalised document, and writes it to the index ([[d5-search-indexing-pipeline]]). This makes the index **eventually consistent**: a price change appears in search results after a few seconds. That is acceptable because search is a discovery tool, and the product page and checkout use authoritative data.

A query runs in phases:

1. **Retrieve**: match words and apply hard filters (category, price range, within delivery radius, open now), across all index shards in parallel.
2. **Rank**: score candidates by text relevance plus business signals: popularity, conversion rate, rating, delivery time, sponsored placement, personalisation.
3. **Facet**: count results per brand, price band and so on, for the filter sidebar.
4. **Page**: return the top results with a cursor ([[d6-offset-vs-cursor]]).

For food delivery, the hard filter "can deliver to me" is geographic: restaurants within a radius, or within a delivery zone polygon, filtered by current courier capacity and preparation time. The index stores each restaurant's location and zone, and the query includes the customer's location ([[d10-proximity-service]] covers geo indexing in depth).

Search is sharded by document (each shard holds a slice of items and answers every query for its slice), with replicas for read throughput. Popular queries ("pizza", "iphone") are cached for a few seconds.

### Inventory

Inventory answers two questions with different strictness:

- **"Show availability"** on listing and product pages: a cached or indexed in-stock flag, perhaps "only 3 left", tolerating a few seconds of staleness.
- **"Sell this unit"** at checkout: an authoritative, atomic decision that must never sell a unit twice.

The authoritative store keeps, per (SKU, location), **on hand** (physically present) and **reserved** (held for checkouts in progress). **Available = on hand − reserved.** At checkout the order reserves units with a conditional update, for example:

```sql title="reserve.sql (unrun fragment; PostgreSQL-style)"
-- Reserve 2 units only if they are available; the check and the change are one statement.
UPDATE inventory
   SET reserved = reserved + 2, version = version + 1
 WHERE sku = 'SHOE-42-BLK' AND location = 'BLR-1'
   AND on_hand - reserved >= 2;
-- 1 row updated: reserved. 0 rows: insufficient stock.
```

A **reservation** row records the order, quantity and an **expiry time**. If payment succeeds, the reservation is **committed** (on hand decreases, reserved decreases). If payment fails or the customer abandons checkout, the reservation is **released** or simply **expires**, returning units to available stock. Expiry protects against orders that die halfway without cleaning up.

### Hands-on: reservations with expiry

```js title="reserve.js"
// Inventory with reservations: available = onHand - reserved; holds expire.
class Inventory {
  constructor(onHand) { this.onHand = onHand; this.holds = new Map(); this.now = 0; }
  reserved() { let r = 0; for (const h of this.holds.values()) r += h.qty; return r; }
  expire() {
    for (const [id, h] of this.holds) if (h.expiresAt <= this.now) this.holds.delete(id);
  }
  // The check and the hold happen as one step (a conditional update in a real store).
  reserve(orderId, qty, ttl = 600) {
    this.expire();
    if (this.holds.has(orderId)) return 'already held';           // idempotent retry
    if (this.onHand - this.reserved() < qty) return 'insufficient';
    this.holds.set(orderId, { qty, expiresAt: this.now + ttl });
    return 'held';
  }
  commit(orderId) {                       // payment succeeded: stock leaves the shelf
    const h = this.holds.get(orderId);
    if (!h) return 'no hold';
    this.onHand -= h.qty; this.holds.delete(orderId);
    return 'committed';
  }
  release(orderId) { return this.holds.delete(orderId) ? 'released' : 'no hold'; }
  show(label) {
    this.expire();
    console.log(`${label.padEnd(28)} onHand=${this.onHand} reserved=${this.reserved()}` +
      ` available=${this.onHand - this.reserved()}`);
  }
}

const sku = new Inventory(5);
console.log('o1 reserve 2:', sku.reserve('o1', 2));
console.log('o2 reserve 2:', sku.reserve('o2', 2));
console.log('o3 reserve 2:', sku.reserve('o3', 2));
console.log('o1 retry    :', sku.reserve('o1', 2));
sku.show('after reservations');
console.log('o1 commit   :', sku.commit('o1'));
sku.show('o1 paid');
sku.now = 601;                            // o2 abandoned checkout; its hold lapses
sku.show('10 minutes later');
console.log('o3 reserve 2:', sku.reserve('o3', 2));
console.log('o2 commit   :', sku.commit('o2'));
sku.show('final');
```

```output
o1 reserve 2: held
o2 reserve 2: held
o3 reserve 2: insufficient
o1 retry    : already held
after reservations           onHand=5 reserved=4 available=1
o1 commit   : committed
o1 paid                      onHand=3 reserved=2 available=1
10 minutes later             onHand=3 reserved=0 available=3
o3 reserve 2: held
o2 commit   : no hold
final                        onHand=3 reserved=2 available=1
```

With 5 units, two orders of 2 succeed and a third is refused because only 1 is available. A retry of `o1` with the same order id is recognised and does not reserve twice. After `o1` pays, on hand drops to 3. Order `o2` abandons checkout; after 10 minutes its hold expires and the units return, so `o3` can now reserve them. The last lines show the important edge case: `o2` comes back late and tries to commit, but its hold is gone. The order service must treat that as a failure of the reservation step (try to reserve again, or cancel and refund), never as permission to decrement stock without a hold. The expiry time is therefore set comfortably longer than normal checkout and payment time.

### Restaurant availability

Food delivery inventory is different: a restaurant rarely counts portions. Availability is "open and accepting orders", "item available today" (a toggle on the restaurant tablet) and **capacity**: how many orders the kitchen can take in the next 15 minutes. Platforms throttle a restaurant (show it as busy, or lengthen its displayed preparation time) when its queue grows. These flags flow into search through the same event pipeline, with tighter freshness goals (seconds).

### Choices compared

| Choice | Latency | Consistency | Cost | Failure behaviour | Choose this when |
|---|---|---|---|---|---|
| Stock checked only at checkout, cached flag on pages | Fast pages | Pages may be seconds stale; checkout exact | Low | Occasional "sold out at checkout" | Most catalogues |
| Live stock on every page view from the inventory DB | Slower pages | Fresher | High read load on the strongest store | Inventory overload takes browsing down | Rarely; perhaps for the last few units |
| Reserve at add-to-cart | Neutral | Strong, but carts hold stock nobody buys | Many expired holds | Stock locked by abandoned carts | Scarce items, tickets, flash sales (with short holds) |
| Reserve at checkout, commit on payment | Neutral | Strong at sale time | Moderate | Expired holds return stock | Default for retail |
| Search index queried directly from catalogue DB | Slow, limited relevance | Fresh | DB overload | Search outage = DB outage | Very small shops only |

## Order Saga, Payment & Fulfillment {#d10-commerce-order-saga}

An **order saga** is the sequence of steps that turns a checkout into a delivered order, run across several services that each have their own database: reserve stock, take payment, get the merchant to accept, arrange fulfilment. Because no single database transaction can cover all of them, a **saga** runs each step as a local transaction and, if a later step fails, runs **compensating** steps that undo the earlier ones ([[d4-saga]]). The goal is that every order ends in a clean final state, confirmed or cancelled, with stock and money where they should be, even when services and the orchestrator itself fail midway.

### The steps and their order

A typical food or retail order:

1. **Create order** in `PENDING` state, idempotently by the checkout's idempotency key.
2. **Reserve stock** (retail) or check the restaurant is accepting orders (food). Compensation: release the reservation.
3. **Authorise payment**: the card issuer holds the amount but does not move money yet. Compensation: void the authorisation.
4. **Merchant accepts**: the restaurant taps Accept on its tablet, or the warehouse system confirms it can pick the items. Compensation: cancel at the merchant.
5. **Capture payment**: move the authorised money. Compensation: refund.
6. **Dispatch**: assign a courier or create a shipment.
7. **Deliver**, then the order is `DELIVERED`.

The order is chosen deliberately. **Cheap, easily reversed steps go first**: a stock hold costs nothing to release. **Authorise before capture**: authorising first means the payment cannot fail later for lack of funds, while voiding an authorisation is cleaner for the customer than a refund (no money ever left the account). **Capture after the merchant accepts**: if the restaurant is closed or out of an ingredient, the customer is never charged. Retail sometimes captures only at shipment, for the same reason.

### Orchestration or choreography

There are two ways to drive a saga:

- **Orchestration**: one **orchestrator** service tells each participant what to do and records progress. The flow lives in one place, which makes it easy to understand, monitor and change. Workflow engines (Temporal, AWS Step Functions, Cadence) are built for this ([[d4-workflow-engines]]).
- **Choreography**: each service reacts to events from others ("PaymentAuthorised" → merchant service notifies the restaurant). No central coordinator, but the flow is spread across services and hard to see.

For an order flow with five or more steps, timeouts and many compensations, orchestration is usually the better choice; choreography suits simple two-step reactions such as "order delivered → send receipt".

### Making steps safe to retry

Networks fail between "the payment service did it" and "the orchestrator heard about it". So every step is **idempotent**, keyed by (order id, step): calling "authorise payment for order 123" twice must produce one authorisation, and the payment service passes an idempotency key to the provider for the same reason ([[d10-payment-idempotency]]). The orchestrator **persists progress** after each step, so a restarted orchestrator resumes where the last one stopped. Combined, these give effectively-once behaviour on top of at-least-once calls.

Compensations must be idempotent too, and they must be **able to run after the step they undo has partly happened**: voiding an authorisation that does not exist is a no-op, not an error.

### Hands-on: a saga with compensations and a crash

```js title="order-saga.js"
// An orchestrated order saga with compensations and crash recovery.
// Each step has an action and a compensation; the orchestrator persists progress.
function makeServices(failures) {
  const calls = [];
  const svc = (name, fail) => (orderId) => {
    // Idempotent by (step, orderId): a repeated call returns the first result.
    const key = `${name}:${orderId}`;
    if (svc.done.has(key)) { calls.push(`${name} (dup ignored)`); return svc.done.get(key); }
    const ok = !failures.includes(name);
    calls.push(`${name} ${ok ? 'ok' : 'FAILED'}`);
    if (ok) svc.done.set(key, ok);
    return ok;
  };
  svc.done = new Map();
  return {
    calls,
    steps: [
      { name: 'reserveStock',     do: svc('reserveStock'),     undo: svc('releaseStock') },
      { name: 'authorizePayment', do: svc('authorizePayment'), undo: svc('voidAuthorization') },
      { name: 'restaurantAccept', do: svc('restaurantAccept'), undo: svc('cancelAtRestaurant') },
      { name: 'capturePayment',   do: svc('capturePayment'),   undo: svc('refundPayment') },
    ],
  };
}

function runSaga(orderId, s, store, crashAfter = -1) {
  // Resume from the persisted step index; nothing is held only in memory.
  let i = store.get(orderId)?.next ?? 0;
  for (; i < s.steps.length; i++) {
    if (!s.steps[i].do(orderId)) {
      for (let j = i - 1; j >= 0; j--) s.steps[j].undo(orderId);  // reverse order
      store.set(orderId, { next: i, status: 'CANCELLED' });
      return 'CANCELLED';
    }
    store.set(orderId, { next: i + 1, status: 'IN_PROGRESS' });
    if (i === crashAfter) return 'CRASHED';
  }
  store.set(orderId, { next: i, status: 'CONFIRMED' });
  return 'CONFIRMED';
}

for (const [label, failures] of [['happy path', []],
                                 ['card declined', ['authorizePayment']],
                                 ['restaurant says no', ['restaurantAccept']]]) {
  const s = makeServices(failures), store = new Map();
  const result = runSaga('o-1', s, store);
  console.log(`${label}: ${result}\n  ${s.calls.join(', ')}`);
}

// Crash after step 1 (authorizePayment) was recorded; a new orchestrator resumes.
const s = makeServices([]), store = new Map();
console.log('crash run:', runSaga('o-2', s, store, 1));
store.set('o-2', { ...store.get('o-2'), next: 1 });  // progress write for step 1 was lost
console.log('resumed  :', runSaga('o-2', s, store));
console.log('  ' + s.calls.join(', '));
```

```output
happy path: CONFIRMED
  reserveStock ok, authorizePayment ok, restaurantAccept ok, capturePayment ok
card declined: CANCELLED
  reserveStock ok, authorizePayment FAILED, releaseStock ok
restaurant says no: CANCELLED
  reserveStock ok, authorizePayment ok, restaurantAccept FAILED, voidAuthorization ok, releaseStock ok
crash run: CRASHED
resumed  : CONFIRMED
  reserveStock ok, authorizePayment ok, authorizePayment (dup ignored), restaurantAccept ok, capturePayment ok
```

When the card is declined, only the stock hold needs undoing. When the restaurant refuses, the orchestrator voids the authorisation and releases stock, **in reverse order**, and the customer was never charged because capture had not happened. The crash scenario is the subtle one: the orchestrator authorised the payment, but its record of that progress was lost, so the resumed orchestrator calls "authorise" again. The payment service recognises the repeated (step, order) key and returns the original result, so the customer is authorised once. Without idempotent steps, every orchestrator crash risks a double charge.

### Timeouts and the "unknown" outcome

The most dangerous result of a remote call is not failure, it is **no answer**. If "capture payment" times out, the money may or may not have moved. The orchestrator must not compensate blindly (refunding money that was never captured creates a mess) and must not give up. It **retries the same idempotent call** until it gets a definite answer, or queries the payment service for the status of that key. Only a definite failure triggers compensation.

Some steps need business timeouts: if the restaurant does not accept within 5 minutes, the orchestrator treats it as a refusal, compensates, and tells the customer. If the restaurant taps Accept at minute 6, its late acceptance is rejected because the order is already `CANCELLED`: a state machine on the order guards every transition.

### Payment and fulfilment details

**Payment** uses authorise-then-capture where the payment method supports it (cards do; some wallets and bank transfers do not, which changes the flow to charge-then-refund). Payment provider webhooks confirm final states, and daily reconciliation against the provider's settlement files catches anything the saga missed ([[d10-payment-reconciliation]]).

**Fulfilment** differs by business. Retail: the warehouse management system picks and packs, a carrier is booked, and tracking events come from the carrier. Food: dispatch picks a courier by distance, current load and predicted preparation time, ideally timing arrival for when the food is ready ([[d10-uber-matching]] covers matching drivers to requests). If no courier accepts within a few minutes, dispatch widens the radius or raises the courier fee, and as a last resort the order is cancelled and compensated.

**Partial fulfilment** is common in retail: three items ordered, one turns out to be damaged in the warehouse. The saga then splits: two items continue, and a partial refund (a compensation for one line) is issued for the third. Modelling compensations per order line, not per order, makes this natural.

### Saga designs compared

| Design | Latency | Consistency | Complexity | Failure behaviour | Choose this when |
|---|---|---|---|---|---|
| Orchestrated saga (workflow engine or own orchestrator) | One call chain; each step adds a hop | Eventually consistent; clean final states | Moderate; logic in one place | Durable progress; resume after crash | Multi-step orders with timeouts and compensations |
| Choreographed saga (events only) | Similar | Same | Logic scattered across services | Hard to see stuck orders | Few steps, loosely coupled teams |
| Two-phase commit across services | Blocking; coordinator holds locks | Atomic | Requires all participants to support it | Coordinator failure blocks participants | Rarely across services; payment providers do not support it ([[d4-2pc]]) |
| Single database for everything | Lowest | Atomic transactions | Simple at first | Becomes a scaling and team bottleneck | Small shops and early-stage products |

## Flash Sales, Hot Keys & Fair Admission {#d10-commerce-flash-sale}

A **flash sale** sells a limited quantity of a product, often at a large discount, starting at an announced moment. Within seconds, far more people try to buy than there are units: a million people for 10,000 phones. A **hot key** is a single piece of data (here, the product's stock count) that receives a disproportionate share of all traffic. **Fair admission** means deciding who gets to try to buy in a way customers accept as fair, while keeping the system up. The goals are: never oversell, never let the sale take down the rest of the site, and give every buyer an honest chance.

### Why the normal design breaks

The reservation design above works for ordinary traffic. At 100,000 requests per second on one SKU, three things go wrong:

1. **The hot row.** Every reservation is a conditional update of the same inventory row. A database serialises updates to one row with a lock; even at a millisecond per update, that is about 1,000 per second. Requests pile up, connections run out, and the inventory database, which every other product also depends on, slows for everyone.
2. **Check-then-act races.** Any design that reads stock in one step and decrements it in another oversells under concurrency.
3. **Collateral damage.** The traffic also hits the gateway, product page, cart and payment services. A sale on one item can degrade the whole platform.

### Hands-on: three ways to sell 100 units to 5,000 buyers

The simulation sells 100 units to 5,000 buyers who arrive within one second, comparing a racy read-then-write, a correct atomic decrement on one key, and a waiting room in front of a stock split into four buckets.

```js title="flash-sale.js"
// Flash sale: 100 units, 5,000 buyers arriving within one second.
// Deterministic pseudo-random numbers (mulberry32) so the output is stable.
function rng(seed) {
  return () => {
    seed |= 0; seed = (seed + 0x6D2B79F5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const STOCK = 100, BUYERS = 5000;

// 1) Read-then-write with a 5 ms gap between check and update: requests overlap.
{
  let stock = STOCK, sold = 0;
  const rand = rng(1);
  const arrivals = Array.from({ length: BUYERS }, () => Math.floor(rand() * 1000));
  arrivals.sort((a, b) => a - b);
  const pending = [];                       // reads waiting to write
  for (const t of arrivals) {
    while (pending.length && pending[0].writeAt <= t) {
      pending.shift(); stock -= 1; sold += 1;
    }
    if (stock > 0) pending.push({ writeAt: t + 5 });   // saw stock, will decrement
  }
  sold += pending.length; stock -= pending.length;
  console.log(`read-then-write : sold ${sold}, final stock ${stock}`);
}

// 2) Atomic conditional decrement on one key: correct, but every buyer hits one key.
{
  let stock = STOCK, sold = 0, hits = 0;
  for (let i = 0; i < BUYERS; i++) { hits++; if (stock > 0) { stock--; sold++; } }
  console.log(`atomic one key  : sold ${sold}, final stock ${stock}, ops on hot key ${hits}`);
}

// 3) Waiting room admits 300 tokens; stock split into 4 buckets with atomic decrements.
{
  const rand = rng(7);
  const tokens = 300;
  const buckets = [25, 25, 25, 25];
  let sold = 0, retries = 0, admitted = 0;
  for (let i = 0; i < BUYERS && admitted < tokens; i++, admitted++) {
    let b = Math.floor(rand() * 4);
    // An empty bucket sends the buyer to the next one; stop when all are empty.
    let tried = 0;
    while (buckets[b] === 0 && tried < 4) { b = (b + 1) % 4; tried++; retries++; }
    if (buckets[b] > 0) { buckets[b]--; sold++; }
  }
  console.log(`waiting room    : admitted ${admitted}, sold ${sold}, ` +
    `buckets ${buckets.join('/')}, bucket retries ${retries}, ` +
    `turned away at the door ${BUYERS - admitted}`);
}
```

```output
read-then-write : sold 123, final stock -23
atomic one key  : sold 100, final stock 0, ops on hot key 5000
waiting room    : admitted 300, sold 100, buckets 0/0/0/0, bucket retries 819, turned away at the door 4700
```

The racy version sells 123 units of 100, because during each 5 ms gap between "I saw stock" and "I decremented", other buyers also saw stock. The atomic version is correct but sends all 5,000 requests to one key; at real flash-sale scale that is 100,000 operations per second on one row. The waiting-room version admits only 300 buyers (three times the stock, to allow for people who abandon payment), so the stock buckets see a few hundred operations instead of 5,000, and 4,700 buyers are told "sold out" at the door without touching inventory at all. The 819 bucket retries are the price of splitting: once buckets empty, buyers probe the others before learning everything is gone, so in practice a "sold out" flag is set as soon as all buckets reach zero.

### Defences, layer by layer

**1. Keep the crowd at the edge.** The sale page is static and served by the CDN, with a countdown driven by the client clock checked against the server. The Buy button is enabled only at the start time. Bots and scripts are filtered with rate limits per account and device, and bot detection at the edge ([[d7-rate-limiting]]).

**2. A waiting room with admission tokens.** Buyers who click Buy join a **virtual queue** in a fast store, get a ticket and a position, and poll (or are pushed) until admitted. The queue admits buyers at a rate the checkout path can handle, for example 2,000 per second, by issuing short-lived signed **admission tokens**. Only requests carrying a valid token reach the reservation service. The total number of tokens can be capped at a small multiple of stock; once stock is gone, the queue tells everyone still waiting.

**3. Atomic, in-memory stock.** The sale's stock lives in an in-memory store (such as Redis) with an atomic decrement or a small server-side script that checks and decrements in one step ([[d10-ticket-oversell]] shows the same technique for tickets). A single in-memory key can handle on the order of 100,000 simple operations per second, far more than a database row, and the waiting room keeps traffic well below that.

**4. Split the hot key.** If even one in-memory key is too hot, split stock into N **buckets** (`sale:42:stock:0` ... `sale:42:stock:3`), each on a different node, and send each buyer to one at random. Total stock is the sum; overselling is still impossible because each bucket is decremented atomically. The cost is the "last units" problem seen in the simulation: some buckets empty before others, so buyers must probe other buckets or a coordinator must rebalance near the end ([[d5-hot-partitions]]).

**5. Reserve first, persist asynchronously.** A successful in-memory decrement becomes a reservation with a short expiry (say 5 minutes to pay). The reservation is written to a durable queue and then to the order database, so the database receives orders at the admitted rate, not the arrival rate. Abandoned reservations expire and their units return to the pool (and the queue admits a few more buyers).

**6. Isolate the blast radius.** Run the sale's checkout capacity in its own pool or cell ([[d7-bulkheads]]), with load shedding that returns a friendly "sold out" or "try again" before overload reaches shared services ([[d7-load-shedding]]).

### What "fair" means

Fairness is a product decision with technical consequences:

| Admission policy | How it works | Fair in the sense of | Drawback |
|---|---|---|---|
| First come, first served by arrival | Queue ordered by server arrival time | Rewarding speed | Favours fast connections and bots; arrival order within milliseconds is noise |
| Randomised pre-queue | Everyone who arrives before the start, plus the first few seconds, gets a random position | Equal chance for everyone present at the start | Feels arbitrary to people who were "first" |
| Lottery with registration | Register beforehand; winners drawn and given a time slot | Equal chance, no rush at all | Slower; requires planning |
| Per-customer limits | At most 1 or 2 units per account, address or card | Spreads units across more people | Needs identity checks against multiple accounts |

Large ticketing and retail sites commonly combine a randomised start for people already waiting with first-come order afterwards, per-customer limits, and bot filtering.

### Flash-sale designs compared

| Design | Latency for buyers | Correctness | Cost | Failure behaviour | Choose this when |
|---|---|---|---|---|---|
| Database row with conditional update | Rises sharply under load | Correct | Low | Row lock contention slows the whole inventory DB | Small sales, hundreds of buyers |
| In-memory atomic counter | Low | Correct if atomic; durability via async persist | Moderate | Node failure needs a recovery plan (replica, recount from reservations) | Most flash sales |
| Bucketed counters | Low | Correct; uneven depletion at the end | Moderate | Partial outage affects only some buckets | Extreme rates on one SKU |
| Waiting room plus tokens in front of any of the above | Wait in queue, then fast | Correct; admission controlled | Extra component | Queue absorbs spikes; site stays up | Any advertised, high-demand sale |
| Lottery | No rush | Correct | Low | Nothing to overload | Very scarce items, regulated or reputation-sensitive drops |

## Delivery Tracking & Event-Driven Updates {#d10-commerce-tracking}

**Delivery tracking** shows the customer where their order is: a status timeline ("accepted, being prepared, picked up, arriving") and, for food and last-mile delivery, the courier's position on a map with an estimated arrival time. **Event-driven updates** means that every change is published as an event by the service where it happens, and tracking, notifications, analytics and support tools consume those events instead of polling each service. The difficulty is that events arrive late, twice, or out of order, and courier GPS arrives far faster than any customer needs it.

### Two streams

Tracking combines two very different streams:

- **Order events** (`ACCEPTED`, `PREPARING`, `READY`, `PICKED_UP`, `DELIVERED`, `CANCELLED`): low volume (a handful per order), each one important, never to be lost. They come from the orchestrator, the merchant app and the courier app, through service outboxes onto an event bus such as Kafka ([[d5-event-streaming]]), partitioned by order id so events for one order stay in order on the bus.
- **Courier locations**: high volume (125,000 per second at peak in our estimate), each one disposable, because only the latest position matters. They go to a location ingest tier that keeps the latest point per courier in memory (and in a geo index for dispatch), and samples the stream to cheap storage for analytics and ETA model training.

Mixing them would be a mistake: putting every GPS point through the same durable, ordered pipeline as order events wastes capacity, while treating order events as disposable loses "Delivered".

### An order state machine that tolerates messy events

Even with per-order partitioning, events can arrive late or twice: the restaurant tablet loses its connection and retries, a courier app sends "picked up" before the restaurant's "ready" arrives, a consumer is replayed after a crash. The tracking service keeps an explicit **state machine** for each order and applies each event only if it is new, in order, and a legal transition.

```js title="tracking.js"
// Order tracking: a state machine that tolerates duplicate and out-of-order events,
// plus location updates that are throttled before fan-out to the customer.
const allowed = {
  PLACED: ['ACCEPTED', 'CANCELLED'],
  ACCEPTED: ['PREPARING', 'CANCELLED'],
  PREPARING: ['READY'],
  READY: ['PICKED_UP'],
  PICKED_UP: ['DELIVERED'],
  DELIVERED: [], CANCELLED: [],
};
const order = { status: 'PLACED', version: 0, seen: new Set() };

function onEvent(e) {
  if (order.seen.has(e.id)) return `${e.id} ${e.status}: duplicate, ignored`;
  order.seen.add(e.id);
  if (e.version <= order.version) return `${e.id} ${e.status}: stale v${e.version}, ignored`;
  if (!allowed[order.status].includes(e.status)) {
    return `${e.id} ${e.status}: illegal from ${order.status}, parked for review`;
  }
  order.status = e.status; order.version = e.version;
  return `${e.id} ${e.status}: applied (v${e.version})`;
}

const events = [
  { id: 'e1', status: 'ACCEPTED',  version: 1 },
  { id: 'e3', status: 'READY',     version: 3 },   // arrives before PREPARING
  { id: 'e2', status: 'PREPARING', version: 2 },
  { id: 'e3', status: 'READY',     version: 3 },   // redelivered
  { id: 'e4', status: 'PICKED_UP', version: 4 },
  { id: 'e9', status: 'ACCEPTED',  version: 1 },   // late retry from the restaurant app
  { id: 'e5', status: 'DELIVERED', version: 5 },
];
// Buffer events that skip ahead, and apply them when the gap is filled.
const buffered = [];
for (const e of events) {
  if (e.version > order.version + 1 && !order.seen.has(e.id)) {
    buffered.push(e); console.log(`${e.id} ${e.status}: early, buffered`); continue;
  }
  console.log(onEvent(e));
  buffered.sort((a, b) => a.version - b.version);
  while (buffered.length && buffered[0].version === order.version + 1) {
    console.log(onEvent(buffered.shift()) + ' (from buffer)');
  }
}
console.log('final:', order.status);

// Courier sends GPS every 4 s; the customer gets an update at most every 10 s
// or when the courier moved more than 150 m since the last one sent.
let lastSent = null, sent = 0;
const pings = Array.from({ length: 30 }, (_, i) => ({ t: i * 4, metres: i * 40 }));
for (const p of pings) {
  if (!lastSent || p.t - lastSent.t >= 10 || p.metres - lastSent.metres > 150) {
    lastSent = p; sent++;
  }
}
console.log(`GPS pings ${pings.length}, pushed to customer ${sent}`);
```

```output
e1 ACCEPTED: applied (v1)
e3 READY: early, buffered
e2 PREPARING: applied (v2)
e3 READY: applied (v3) (from buffer)
e3 READY: duplicate, ignored
e4 PICKED_UP: applied (v4)
e9 ACCEPTED: stale v1, ignored
e5 DELIVERED: applied (v5)
final: DELIVERED
GPS pings 30, pushed to customer 10
```

`READY` (version 3) arrives before `PREPARING` (version 2), so it is buffered and applied as soon as the gap closes. Its redelivery is recognised by event id and ignored. A late retry of `ACCEPTED` carries an old version and cannot move the order backwards. The version numbers come from the orchestrator, which owns the order's state; services that only observe (the courier app) report facts that the orchestrator turns into versioned events. In real systems a buffered event cannot wait forever: after a short timeout, the tracking service asks the order service for the current state.

The second part shows **throttling**: 30 GPS points over two minutes become 10 customer updates, sent every 10 seconds or after a significant move. The customer's map animates smoothly between points on the client, so fewer updates look just as live.

### Fan-out to customers

Customers watching an order hold a Server-Sent Events or WebSocket connection to a tracking gateway ([[d6-sse]]). The tracking service publishes each order's updates to a channel keyed by order id; the gateway holding that customer's connection subscribes and forwards. Push notifications (mobile) go out for the important transitions only (accepted, picked up, arriving, delivered), through a notification service that deduplicates by (order, status) so a replayed event does not notify twice ([[d10-notification-system]]).

The order service's database remains the source of truth: if a customer's connection drops, the app reloads `GET /v1/orders/{id}` and reconnects, rather than relying on having seen every event.

### ETA

An estimated time of arrival is a prediction, recomputed as events arrive: preparation time (from the restaurant's history and current queue), courier travel to the restaurant, waiting time, and travel to the customer (road network, traffic, time of day; [[d10-maps-routing-graph]] covers routing). Platforms typically train models on past deliveries and recompute ETA on each significant event or every minute, smoothing changes so the displayed time does not jump around. Showing a range ("25-35 min") is more honest than a single minute.

### Tracking choices compared

| Choice | Freshness | Cost | Complexity | Failure behaviour | Choose this when |
|---|---|---|---|---|---|
| Client polls order API every few seconds | Poll interval | High read load at scale | Lowest | Stateless, robust | Small scale, or fallback |
| SSE or WebSocket push from a tracking gateway | Seconds | Long-lived connections | Moderate | Reconnect, then GET for truth | Live tracking at scale |
| Every GPS point through the durable event bus | Seconds | High storage and throughput | Moderate | Durable but wasteful | When every point must be retained in order (audit, disputes), sampled otherwise |
| Latest location in memory, sampled history | Seconds | Low | Moderate | Lose a few points on node failure; next ping fixes it | Default for courier positions |
| Choreographed notifications per service | Seconds | Low | Duplicate and missed notifications across services | Hard to reason about | Avoid; centralise in a notification service |

## Scaling and bottlenecks

- **Read side.** CDN for images and static pages, caches for product details, sharded and replicated search; scale horizontally, cache popular queries briefly.
- **Inventory.** Shard by SKU; most SKUs are cold. Hot SKUs (sales, viral products) move to in-memory counters with waiting rooms and buckets.
- **Orders.** Shard by order id; secondary index by customer for "my orders". The orchestrator scales as stateless workers over a durable workflow store.
- **Payment providers** have their own rate limits; at sale peaks, queue captures and keep authorisations within provider limits, and use more than one provider for resilience.
- **Meal-time peaks** for food are predictable; dispatch and courier supply are the real bottleneck, managed with surge pricing, batching (one courier carries two nearby orders) and longer displayed ETAs.
- **Location ingest** partitions by courier id or by city; dispatch queries a geo index per city.
- **Event bus** partitions by order id; consumers scale with partitions; lag is monitored per consumer.

## Failure walkthroughs

### The search cluster is degraded

Search latency rises and some shards time out. The search service returns partial results from healthy shards (marked as partial internally), serves cached results for popular queries, and falls back to category browsing. Checkout is unaffected because it never depends on search. Indexing lag grows; once the cluster recovers, the indexer catches up from the event bus.

### The orchestrator crashes mid-order

Its workflow state is durable. Another orchestrator instance picks up the order, sees the last recorded step, and retries the next step with the same idempotency keys. Repeated calls are recognised by participants. The customer sees a slightly longer "placing order" spinner.

### The payment provider times out on capture

The outcome is unknown. The orchestrator retries the same idempotent capture, and queries the provider's status for that key; it does not refund or cancel until it has a definite answer. If the provider is down for long, captures queue, the order proceeds on the strength of the authorisation (which holds funds for several days), and reconciliation confirms later.

### A restaurant tablet goes offline

New orders cannot be delivered to the restaurant. The merchant service detects missing heartbeats, marks the restaurant temporarily unavailable (search hides it within seconds via an event), and orders already sent but not accepted time out and are compensated with an apology. A phone call fallback by operations staff is common for high-value merchants.

### The in-memory flash-sale counter node fails

If the counter has a replica, failover takes seconds; a few decrements acknowledged on the primary but not yet replicated could be lost, which would allow **overselling** by those units. The safe recovery is to recompute remaining stock from durable reservations (stock minus reservations recorded), pause admission during recovery, and resume. Some sales deliberately hold back a small buffer of units to absorb this risk.

### The event bus has a long consumer lag

Tracking shows stale statuses and notifications arrive late. Customers' apps, on reconnect, call the order API, which reads the order database directly, so the truth is still visible. Operations scale up consumers or temporarily drop low-value consumers (analytics) to let tracking catch up.

### A courier's phone loses signal

The customer's map freezes at the last known point. The tracking service marks the position stale after a threshold and the app says "location updating"; ETA falls back to a model estimate from the last point. When signal returns, the courier app sends buffered status events (picked up, delivered) with their original timestamps and versions, and the state machine applies them in order.

## Trade-offs and alternatives

| Decision | Option A | Option B | Choose A when | Choose B when |
|---|---|---|---|---|
| Catalogue and inventory | Separate stores linked by events | One table | Large catalogue, many merchants, high read load | Small shop |
| Stock reservation moment | At checkout | At add to cart | Normal retail | Scarce items with short holds |
| Saga control | Orchestration | Choreography | Many steps, timeouts, compensations | Two or three loosely coupled reactions |
| Payment flow | Authorise then capture | Charge then refund | Card payments, merchant acceptance uncertain | Methods without authorisation |
| Flash-sale stock | In-memory counter behind a waiting room | Database row | High-demand advertised drops | Small, low-demand promotions |
| Location data | Latest in memory, sampled history | Full durable stream | Customer tracking and dispatch | Disputes and compliance needing full traces |

## In real systems

Large retailers separate catalogue, pricing, inventory and order services and connect them with event streams; search runs on dedicated engines fed by indexing pipelines rather than on the transactional databases. Order flows at companies such as Uber and DoorDash have been described publicly as built on durable workflow engines (Uber created Cadence, which Temporal later grew out of), precisely to make long-running sagas with retries and timeouts reliable. Ticketing and sneaker-drop sites popularised virtual waiting rooms; cloud and CDN providers now sell them as managed products. Food delivery platforms keep courier positions in memory for dispatch, use geospatial indexes such as Uber's H3 hexagonal grid, and train ETA models on historical trips. Specific internal designs change often, so treat any one company's description as a snapshot in time.

## Common mistakes

- **Showing stock from the transactional inventory on every page view.** It puts browse load on the most sensitive database. Use a cached or indexed flag and check authoritatively at checkout.
- **Check-then-decrement inventory.** Oversells under concurrency. Use a single conditional update or an atomic in-memory operation.
- **Charging before the merchant confirms.** Leads to refunds for every refusal. Authorise first, capture after acceptance.
- **Compensating on a timeout.** The step may have succeeded. Retry idempotently or query status until the outcome is known.
- **Non-idempotent saga steps.** An orchestrator restart double-charges. Key every step by (order, step).
- **Letting a flash sale hit the main inventory database directly.** Locks spread to every product. Put a waiting room and an in-memory counter in front.
- **Treating GPS points like order events.** Wastes durable capacity, or worse, treats order events as disposable. Separate the streams.
- **Trusting event arrival order.** Status can go backwards. Use versions, idempotency by event id and a state machine.

## Interview perspective

### A 45-minute walkthrough

| Time | Phase | What to say and draw |
|---|---|---|
| 0-5 min | Clarify | Retail, food or both; marketplace or first-party stock; payment methods; flash sales in scope; live courier tracking; scale |
| 5-10 min | Requirements and estimates | 29k page views/s peak, 2.3k searches/s, 58 orders/s average and 1,160/s at sale peak, 100k/s on one SKU in a flash sale, 125k courier pings/s |
| 10-15 min | API and data model | Checkout with idempotency key and expected total, 202 and events; catalogue versus inventory split; reservations; orders with saga state |
| 15-22 min | High-level design | Read side (CDN, catalogue, search via events) and write side (cart, orchestrator, inventory, payment, merchant, fulfilment); waiting room; tracking |
| 22-35 min | Deep dives | Pick two or three: reservations and expiry; saga order, idempotency, unknown outcomes; flash-sale layers and fairness; tracking state machine and throttling |
| 35-42 min | Failures and scale | Search degradation, orchestrator crash, payment timeout, tablet offline, counter failover, bus lag, courier offline |
| 42-45 min | Wrap up | Metrics: checkout success rate, oversell count (should be zero), stuck orders by step, sale admission rate, tracking freshness, ETA error |

### Questions and follow-ups

- **"How do you make sure you never oversell?"** One atomic conditional decrement per reservation in the authoritative store; reservations with expiry; commit only with a valid hold.
- **"What if payment succeeds but the restaurant rejects?"** Authorise first, capture after acceptance; on rejection, void the authorisation; if already captured, refund.
- **"The orchestrator dies after charging. What happens?"** Durable progress plus idempotent steps; the resumed orchestrator's repeated call returns the original result.
- **"A million users hit Buy at noon. Walk me through it."** CDN page, bot filtering, waiting room with tokens, in-memory atomic stock, buckets if needed, async persistence, bulkheads, fair admission policy.
- **"How fresh is the search index, and is that acceptable?"** Seconds behind via events; acceptable because checkout uses authoritative stock and prices.
- **"How do you show the courier on the map without melting your servers?"** Latest position in memory, throttle per customer, client-side animation, push over SSE, sample history.

**Strong signals:** separating read side and write side, inventory reservations with expiry, authorise-then-capture ordering, idempotent saga steps and handling unknown outcomes, layered flash-sale defences with a stated fairness policy. **Mistakes that cost candidates:** a single distributed transaction across services, reading stock and writing it in separate steps, and pushing every GPS point to every client.

## Tests

```quiz
Q: Checkout shows an item "in stock" from the search index, but the inventory service refuses the reservation. What does that indicate?
- [ ] A bug: search and inventory must always agree
- [x] Expected behaviour: the index is eventually consistent, and the authoritative check at reservation correctly prevented overselling
- [ ] The reservation should be forced through because the customer saw "in stock"
- [ ] The inventory service should read from the search index instead
> The search index is updated asynchronously from inventory events, so it can be seconds behind. The authoritative inventory check is what protects against overselling; the app should show "just sold out" and suggest alternatives. Forcing the reservation would oversell, and reading inventory from a derived index reverses the source of truth.
```

```quiz
Q: In the order saga, why is payment authorised before the restaurant accepts, but captured only after?
- [ ] Authorisation is faster than capture
- [ ] Restaurants need to see that money has moved before cooking
- [x] Authorisation guarantees the funds will be available without moving money, so a refusal is undone by a void rather than a refund
- [ ] Capturing first is not allowed by card networks
> Authorising early removes the risk of a declined card after the kitchen has started, while capturing later means a rejected order costs the customer nothing: voiding a hold is cleaner than refunding a charge. Speed is not the reason, restaurants do not need captured money to cook, and capture-first is allowed but creates refunds.
```

```quiz
Q: The orchestrator's call to capture payment times out. What should it do next?
- [ ] Immediately refund the customer to be safe
- [ ] Mark the order cancelled and release the stock
- [x] Retry the same idempotent capture or query its status until the outcome is definite, then continue or compensate
- [ ] Capture again with a new idempotency key
> A timeout means the outcome is unknown: the capture may have succeeded. Refunding or cancelling could undo a successful payment or leave money captured for a cancelled order. A new idempotency key could double-charge. Retrying with the same key (or querying it) gives a definite answer safely.
```

```quiz
Q: Estimate the load on a flash sale's stock key. 600,000 people press Buy within 4 seconds, each retrying twice on failure. Without a waiting room, roughly how many stock operations per second hit the key at the start?
- [ ] About 15,000
- [ ] About 150,000
- [x] About 450,000
- [ ] About 4.5 million
> Each person makes up to 3 attempts (1 plus 2 retries), so 600,000 × 3 = 1.8 million operations in 4 seconds ≈ 450,000 per second. 150,000 ignores retries; 15,000 and 4.5 million are off by large factors. Either way this is far beyond a database row and close to the limit of a single in-memory key, which is why waiting rooms and buckets exist.
```

```quiz
Q: The tracking service receives "PICKED_UP" (version 4) while the order is still "PREPARING" (version 2). What is the best handling?
- [ ] Apply it immediately; the latest event always wins
- [ ] Discard it as invalid
- [x] Buffer it briefly until "READY" (version 3) arrives, then apply both in order; if the gap persists, fetch the current state from the order service
- [ ] Set the status back to "PLACED" and start over
> Events can arrive out of order on retries and different producers. Buffering by version preserves the state machine's legal transitions, and fetching the truth after a timeout prevents a stuck display. Applying blindly would skip states and break notifications; discarding loses a real event; resetting makes no sense.
```

## Practice

### Easy: write the compensations

For each failure, list which compensations run, in order: (a) stock reserved, payment authorisation declined; (b) stock reserved, payment authorised, restaurant rejects; (c) stock reserved, authorised, accepted, captured, then no courier can be found within 20 minutes.

> [!HINT] Hint
> Compensate completed steps only, in reverse order. A captured payment is undone by a refund, an uncaptured one by a void.

**Solution.** (a) Release stock. (b) Void the authorisation, then release stock. (c) Cancel at the restaurant (with possible payment to the restaurant for food already cooked, a business rule), refund the captured payment, then release or write off stock (food that was cooked cannot be returned to inventory). Notify the customer at each cancellation, and record compensations as their own events for reconciliation.

### Medium: size the waiting room

A sale has 20,000 units. About 25% of admitted buyers abandon before paying, and each admitted buyer takes about 90 seconds to finish checkout. The checkout path, including payment, can handle 500 new checkouts per second. How fast should the waiting room admit buyers, how many tokens should it issue in total, and how long until the sale sells out?

> [!HINT] Hint
> Admit at the rate checkout can absorb; issue enough tokens that expected completions cover stock.

**Solution.** Admission rate: at most 500 per second (the checkout path's limit), perhaps 450 to keep headroom. Tokens: with 25% abandonment, about 20,000 / 0.75 ≈ 26,700 tokens are needed for expected completions to cover stock; issue them in waves rather than all at once, because abandoned reservations return units that later waves can buy. Time: 26,700 / 450 ≈ 60 seconds to admit everyone, plus about 90 seconds of checkout for the last admitted, so the sale effectively ends in around 2.5 minutes, with a short tail while expired holds are released and offered to the next people in the queue. Everyone else in the queue should be told "sold out" as soon as remaining stock plus active holds reaches zero, not when the queue drains.

### Hard: multi-restaurant group orders

A team orders lunch from three restaurants in one checkout, paid on one card, delivered together. Design the saga, the payment flow and the tracking, and say what happens when one restaurant rejects.

> [!HINT] Hint
> Think of one parent order with three child orders. Decide in advance which failures cancel everything and which allow a partial order.

**Solution.**

1. **Model.** A parent order with three child orders, one per restaurant, each with its own state machine and version. The parent's state is derived: `CONFIRMED` when all required children are accepted, `PARTIAL` or `CANCELLED` per policy.
2. **Payment.** One authorisation for the total on the card, keyed by the parent order. Capture per child as each is accepted (partial captures, if the provider supports multiple partial captures against one authorisation), or capture once when all are accepted. Void the remainder of the authorisation for rejected children.
3. **Saga.** In parallel, send each child to its restaurant with a 5-minute acceptance timeout. The policy asks the customer up front: "if one restaurant cannot take the order, cancel all or continue with the rest?" On rejection with "continue", the rejected child is compensated (void its share, remove its items), the others proceed, and the customer is notified with the new total. With "cancel all", the orchestrator cancels the accepted children (and pays the restaurants a cancellation fee if they started cooking, a business rule), voids the authorisation, and notifies.
4. **Dispatch.** Either one courier with a multi-stop route timed so the earliest-ready food waits least, or separate couriers arriving within a window. The dispatch decision needs all three restaurants' preparation estimates.
5. **Tracking.** The customer sees one timeline with per-restaurant sub-statuses, and the courier(s) on the map; notifications are sent for the parent milestones (all picked up, arriving) rather than every child event.
6. **Idempotency.** Steps keyed by (child order, step); the parent's capture and void keyed by (parent, amount, purpose), so retries never double-charge.

## Quick revision {#quick-revision}

- Commerce and delivery split into a read side (catalogue, search, CDN; eventually consistent, cached) and a write side (cart, orders, inventory, payment, merchant, fulfilment; correct at the point of sale).
- Estimates: 29k page views/s peak, 2.3k searches/s, 58 orders/s average and about 1,160/s at sale peaks, 100k/s on one SKU in a flash sale, 125k courier pings/s, 500 GB catalogue.
- Checkout API: idempotency key, expected total, 202 with pending order, events stream.
- Catalogue: flexible documents, versioned, outbox events, cached; prices recomputed at checkout.
- Search: denormalised documents in an inverted index built from events; retrieve, rank, facet, page; geo filters for restaurants; seconds of staleness acceptable.
- Inventory: on hand and reserved; available = on hand − reserved; one conditional update per reservation; holds expire; commit only with a valid hold.
- Order saga: reserve → authorise → merchant accepts → capture → dispatch; compensations in reverse order; orchestration for multi-step flows; idempotent steps keyed by (order, step); durable progress; retry unknown outcomes, never compensate blindly; business timeouts.
- Flash sale: CDN page and bot filtering, waiting room with admission tokens, in-memory atomic stock, bucketed hot keys, short reservations persisted asynchronously, bulkheads and load shedding; choose and state a fairness policy.
- Tracking: separate durable order events (per-order partitions, versions, state machine, dedupe, buffer early events) from disposable GPS (latest in memory, throttle per customer, sampled history); push via SSE or WebSockets with the order API as truth; ETA as a recomputed prediction.

## Key takeaways {#key-takeaways}

- Keep browsing fast and tolerant of staleness, and make the sale itself strictly correct; connect the two with versioned events.
- Inventory is never oversold when every reservation is a single atomic conditional update and every commit requires a live hold.
- An order is a saga: cheap reversible steps first, authorise before the merchant accepts and capture after, idempotent steps, durable progress, and patience with unknown outcomes.
- Flash sales are won at the edge: a waiting room and an in-memory counter keep a million buyers away from the databases that the rest of the site needs.
- Fairness in a sale is a stated policy, not an accident of network timing.
- Tracking treats order events as precious and ordered, and GPS points as disposable and throttled.
