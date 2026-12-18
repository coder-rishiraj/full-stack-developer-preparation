---
summary: A data model decides what a system can answer quickly, what it can keep correct, and what it costs to run for years. This lesson teaches how to model data for real systems, starting from entities and the rules that must always hold, then designing keys and tables from the queries the system must serve, choosing where to normalize and where to duplicate, paying for secondary indexes knowingly, and planning how data ages, moves and is finally deleted.
difficulty: intermediate
minutes: 105
objectives:
  - Identify the entities, relationships and invariants of a domain and decide where each invariant is enforced
  - Derive a schema and key design from a list of access patterns, with their frequency, latency and consistency needs
  - Compare normalized and denormalized designs on read cost, write cost and consistency, and choose for a given workload
  - Estimate the write amplification of secondary indexes and choose between local and global indexes in a partitioned store
  - Design a retention, archival and deletion policy that meets cost and compliance requirements, including erasure requests and legal holds
---

## Introduction

Ask two engineers to store "orders" and you may get two very different designs. One creates `customers`, `orders`, `order_lines` and `products` tables linked by foreign keys. The other creates a single table keyed by customer id, where each customer's orders sit next to each other, sorted newest first, each carrying a copy of the product names and prices it was sold at. Both are reasonable. Which one is *right* depends on questions that have nothing to do with the data itself: which screens load it, how often, how fast they must be, what must never be wrong, how long the data is kept and who may ask for it to be deleted.

A **data model** is the set of decisions about how a system represents its information: what the things are, how they relate, what rules they obey, how they are keyed and indexed, where copies live, and how long each piece is kept. It is the most expensive decision in a system to change later. Code can be rewritten in a sprint; a model holding three years of data in production, read by ten services, takes quarters to migrate. That is why system design interviews spend real time on it, and why experienced engineers start a design by asking "what are the entities and what are the queries?" before drawing a single box.

This lesson works through data modeling in the order a design actually proceeds. It starts with **entities, relationships and invariants**: the things the system is about and the rules that must always be true of them. It then turns to **access patterns**, the queries the system must serve, and shows how they drive keys and table shapes, especially in partitioned and NoSQL stores. It covers the central trade-off between **normalization and denormalization**, the hidden write cost of **secondary indexes**, and finally the **lifecycle** of data: retention, archival, deletion and the compliance rules that govern them. Each part has a small simulation or worked estimate, because the trade-offs are about numbers.

## Before you start

- **Relational basics** — tables, primary and foreign keys, joins. See [[c7-relational-model]] and [[c7-relational-keys]].
- **Indexes** — what a B-tree index is and why it speeds up reads. See [[c7-indexes]] and [[c7-btrees]].
- **Partitioning** — how data is split across machines by a key, and why a bad key creates hot spots. See [[d4-partitioning]] and [[d4-shard-key-selection]].
- **Transactions** — what can be changed atomically. See [[c7-transactions]].

Database families (relational, document, key-value, wide-column, graph) and how to choose among them are taught in [[d5-sql-vs-nosql]]; this lesson focuses on modeling decisions that apply whichever you choose.

## The intuition: a kitchen, not a warehouse

A warehouse stores goods so that each item has exactly one place and can be found by its code: shelf 14, bin C. Nothing is duplicated, so the inventory count is always right. But to cook a meal from a warehouse you walk to twenty bins.

A restaurant kitchen is organised around the dishes it cooks. The cook's station has the dozen things the menu needs most often, within arm's reach, even though the same ingredients also sit in the storeroom. The salt is in three places. When the menu changes, the stations are reorganised. The kitchen accepts duplication and a bit of re-stocking work because service speed matters more than tidiness.

A **normalized** relational model is the warehouse: each fact stored once, any question answerable by walking to the right bins (joins), and no risk of two copies disagreeing. An **access-pattern-first** model is the kitchen: data arranged around the specific questions the application asks most, with copies placed where they are needed, at the cost of keeping those copies in step. Real systems use both: a warehouse as the source of truth, and kitchens (caches, read models, search indexes, denormalized tables) for the hot paths.

The analogy has one limit worth stating. A kitchen's duplicated salt never becomes "wrong salt". A duplicated customer name *can* become wrong when the customer changes it and one copy is not updated. Every copy you make comes with a plan for keeping it correct, or a decision that it is allowed to be stale.

## The modeling process

```mermaid title="From domain to a running model"
flowchart TB
    D[Understand the domain] --> E["Entities, relationships, invariants"]
    E --> A["Access patterns: queries, frequency, latency, consistency"]
    A --> S["Choose stores (one or several)"]
    S --> K["Keys, tables, documents"]
    K --> I["Indexes and denormalized copies"]
    I --> L["Lifecycle: retention, archival, deletion"]
    L -.->|"new feature or scale change"| A
```

Read it as a loop, not a waterfall. The first two boxes are the inputs every later choice depends on; the dashed arrow is a reminder that new features add access patterns, and the model must be revisited when they do. Skipping straight to "keys and tables" is the most common modeling mistake in interviews and in practice.

## Entities, relationships and invariants {#d5-entities-relationships}

An **entity** is a thing the system needs to remember, with an identity that persists while its attributes change: a customer, an order, a product, a trip. A **relationship** is a connection between entities: a customer *places* orders; an order *contains* products. An **invariant** is a rule that must be true of the data at all times, such as "an order's total equals the sum of its lines" or "a seat is sold at most once per flight". Identifying these three, before thinking about tables or databases, is the foundation of a model, because they decide what must be stored together and what must change atomically.

### Entities and identity

The test for an entity is **identity**: does the system care *which one* it is, independently of its current attributes? A customer who changes their email is the same customer, so a customer is an entity. An address on an order, by contrast, is often a **value**: it matters only for what it says, and two identical addresses are interchangeable. Values can be stored inside the entity that owns them (as columns, or an embedded object), while entities need their own identifier.

Choosing that identifier is a real decision:

- A **natural key** is an attribute that is already unique in the real world: an ISBN, a country code, an email. It needs no extra column, but real-world "unique" facts change (people change emails) or turn out not to be unique, so natural keys are best for reference data that truly never changes.
- A **surrogate key** is an identifier the system invents with no business meaning: an auto-increment integer or a UUID. It never needs to change. Most entities should use one, with a separate unique constraint on any natural key the business relies on. See [[c7-natural-surrogate-keys]].
- Between surrogates, **sequential integers** are compact and index-friendly but reveal counts and require a central sequence; **random UUIDs (v4)** can be generated anywhere (including on clients, which helps idempotency, see [[d4-idempotency]]) but scatter inserts across a B-tree index; **time-ordered UUIDs (v7)** and Snowflake-style ids combine distributed generation with roughly sequential order ([[c7-uuid]], [[d10-unique-id]]).

### Relationships, cardinality and optionality

Every relationship has a **cardinality**: one-to-one, one-to-many or many-to-many. It also has an **optionality** on each side: must an order have a customer? Can a product exist with no orders? These two facts decide the physical design:

- **One-to-many** (a customer has many orders): the "many" side holds a reference to the "one" side (`orders.customer_id`).
- **Many-to-many** (orders contain many products; a product appears in many orders): a **junction** entity holds pairs, and it often turns out to be an entity in its own right with its own attributes. `order_lines(order_id, product_id, qty, unit_price)` is more than a link: it records the quantity and the price *at the time of sale*.
- **One-to-one** (a user has one profile): either merge into one table or split for access or security reasons (keep rarely-read or sensitive columns apart).

```mermaid title="An e-commerce core model"
erDiagram
    CUSTOMER ||--o{ ORDER : places
    ORDER ||--|{ ORDER_LINE : contains
    PRODUCT ||--o{ ORDER_LINE : "sold as"
    CUSTOMER ||--o{ ADDRESS : has
    ORDER }o--|| ADDRESS : "ships to (snapshot)"
```

Notice the symbols: `||--o{` reads "exactly one to zero or more", and `||--|{` reads "exactly one to one or more", so an order must have at least one line. The last relationship is labelled "snapshot" for a reason explained below: the order should record *where it was shipped*, not point to an address the customer may later edit.

### References versus snapshots

A subtle and important modeling decision is whether a relationship should **reference** the current state of another entity or **snapshot** its state at a moment in time. An order line that stores only `product_id` will display today's product name and price, which is wrong for an invoice: the customer paid last month's price. An order line that stores `product_id` *and* `unit_price` and `product_name` at the time of sale is correct, and it is **not** denormalization: the price at sale is a different fact from the product's current price, and it must never change when the product does. Invoices, shipping addresses on orders, exchange rates applied to a payment and the terms a user accepted are all snapshots. Getting this wrong produces bugs that only appear months later, when someone edits a product and old invoices change.

### Invariants and where to enforce them

Invariants are the business rules the data must obey. Some examples, and the mechanism that best enforces each:

| Invariant | Enforce with | Why there |
|---|---|---|
| Every order has a customer | `NOT NULL` + foreign key | The database checks every write, from every service and every script |
| An email belongs to at most one account | `UNIQUE` constraint | Only the database sees all concurrent inserts ([[c7-unique-constraint]]) |
| Quantity is positive; status is one of a known set | `CHECK` constraint or enum type | Cheap, local, impossible to bypass |
| A room is not double-booked for overlapping dates | PostgreSQL exclusion constraint, or a lock on the room's row | Concurrent bookings must be serialised somewhere |
| Order total equals the sum of its lines | The code that owns the order (an aggregate), in one transaction | Spans several rows; easiest to keep in one place |
| An order can only ship after it is paid | A state machine in the owning service, with a conditional update | A business process rule ([[d4-idempotency]] shows conditional updates) |
| Stock never goes below zero across warehouses | One owner per stock counter, conditional decrement | Spans systems; see [[d4-distributed-transactions]] |

The general rule is to push each invariant as close to the data as possible. A database constraint is enforced for every writer, including the one-off migration script and the new service someone builds next year; application code is enforced only for the code paths that remember to call it. Invariants that span several rows are best owned by one piece of code that is the only way to change those rows.

### Aggregates: the unit of consistency

That "one owner" idea has a name in domain-driven design: an **aggregate** is a cluster of entities that must be consistent with each other, changed only through one root entity, and saved in one transaction. An order and its lines form an aggregate: you never change a line without going through the order, because the order's total and status must stay consistent with them. A customer is a *different* aggregate: an order refers to a customer by id but does not change it.

Aggregates matter for system design for a practical reason: **an aggregate is the natural unit to keep on one partition and change in one transaction**. If invariants only ever span one aggregate, the model can be partitioned by aggregate id and never needs a distributed transaction. When a rule spans aggregates ("a customer may have at most 3 unpaid orders"), either the boundary is drawn too small or the rule is enforced asynchronously, eventually.

The Java program models the order aggregate. Every change goes through a method that checks the rules first, so no sequence of calls can leave an order invalid.

```java title="OrderInvariants.java"
import java.util.*;

// An Order is an aggregate: the order and its lines change together, and every
// change goes through methods that keep the order's rules (invariants) true.
public class OrderInvariants {
    enum Status { DRAFT, PLACED, SHIPPED }
    record Line(String sku, int qty, long unitPriceCents) {
        Line {   // compact constructor: a line can never exist in an invalid state
            if (qty <= 0) throw new IllegalArgumentException("qty must be positive: " + qty);
            if (unitPriceCents < 0) throw new IllegalArgumentException("negative price");
        }
        long totalCents() { return qty * unitPriceCents; }
    }

    static final class Order {
        private final List<Line> lines = new ArrayList<>();
        private Status status = Status.DRAFT;
        private long totalCents = 0;          // stored, so it must always equal sum(lines)

        void addLine(String sku, int qty, long price) {
            if (status != Status.DRAFT) throw new IllegalStateException("order is " + status);
            if (lines.size() == 50) throw new IllegalStateException("max 50 lines");
            Line l = new Line(sku, qty, price);
            lines.add(l);
            totalCents += l.totalCents();     // updated in the same method: cannot drift
        }
        void place() {
            if (lines.isEmpty()) throw new IllegalStateException("cannot place an empty order");
            status = Status.PLACED;
        }
        void ship() {
            if (status != Status.PLACED) throw new IllegalStateException("ship needs PLACED, is " + status);
            status = Status.SHIPPED;
        }
        @Override public String toString() {
            return status + " " + lines.size() + " line(s), total " + totalCents + " cents";
        }
    }

    static void attempt(String what, Runnable r) {
        try { r.run(); System.out.println("ok:       " + what); }
        catch (RuntimeException e) { System.out.println("rejected: " + what + " -> " + e.getMessage()); }
    }

    public static void main(String[] args) {
        Order o = new Order();
        attempt("ship a draft", o::ship);
        attempt("place an empty order", o::place);
        attempt("add 2 x book at 1299", () -> o.addLine("book", 2, 1299));
        attempt("add 0 x pen", () -> o.addLine("pen", 0, 150));
        attempt("place", o::place);
        attempt("add a line after placing", () -> o.addLine("pen", 1, 150));
        attempt("ship", o::ship);
        System.out.println(o);
    }
}
```

```output
rejected: ship a draft -> ship needs PLACED, is DRAFT
rejected: place an empty order -> cannot place an empty order
ok:       add 2 x book at 1299
rejected: add 0 x pen -> qty must be positive: 0
ok:       place
rejected: add a line after placing -> order is PLACED
ok:       ship
SHIPPED 1 line(s), total 2598 cents
```

Every invalid transition is refused, and the stored total (2 × 1,299 = 2,598) can never disagree with the lines, because the only code that adds a line also updates the total. The "max 50 lines" rule is worth noticing too: bounding an aggregate's size keeps it small enough to load, lock and save as one unit, which matters when it becomes one row, one document or one partition.

> [!TIP] Write the invariants down before the schema
> In an interview or a design review, listing three to five invariants ("a seat is sold once", "a balance never goes negative", "an order's lines are immutable after payment") immediately tells everyone which data must live together, which writes need transactions or conditional updates, and which can be eventually consistent. It is the fastest way to show you are designing a system rather than drawing boxes.

```quiz
Q: An invoice page shows each order line's product name by joining `order_lines.product_id` to `products.name`. A product is renamed from "Basic Kettle" to "Kettle v2". What goes wrong, and what is the fix?
- [ ] Nothing; showing the current name is always correct
- [ ] The join becomes slow; add an index on `products.name`
- [x] Old invoices now show a name the customer never bought; store the name and unit price on the order line as a snapshot at the time of sale
- [ ] The rename should be blocked by a foreign key constraint
> An invoice records what was sold, at what price, at that moment. The product's current name and price are different facts. Storing them on the order line is a snapshot, not a denormalized copy to keep in sync: it must deliberately *not* change when the product does. Foreign keys keep the reference valid but say nothing about the name; an index does not change what the join returns.
```

## Model from access patterns {#d5-access-patterns}

An **access pattern** is a specific way the application reads or writes data: "show a customer's 20 most recent orders", "look up an order by id", "list products in a category sorted by price", "record a location ping every 4 seconds". **Modeling from access patterns** means listing these first, with how often each runs, how fast it must be and how fresh its data must be, and then designing keys, tables and indexes so that each important pattern is served by one cheap, direct lookup. It is the opposite of designing a "correct" schema and hoping the queries will be fast.

### Why relational and NoSQL modeling start differently

A relational database lets you model the data first and decide queries later. Because it can join, filter and sort any table by any column, and because a new index can be added afterwards, a normalized schema can serve queries nobody anticipated, at some cost. That flexibility is why relational databases are the default for systems whose queries are still evolving.

Partitioned key-value and wide-column stores (DynamoDB, Cassandra, Bigtable) are designed for predictable latency at huge scale, and they get it by giving up general querying. A query is fast only if it names a **partition key** (which machine holds the data) and, optionally, a range of a **sort key** (where within that partition). Anything else becomes a scan of every partition. In these stores, the access patterns *are* the schema: you design one table layout per pattern, or overload one table to serve several. Even in a relational database, the same thinking decides indexes, partitioning and which data to denormalize once the system is large.

### Writing the access-pattern table

The output of this step is a table. For a food delivery app's order service it might look like this:

| # | Access pattern | Type | Peak rate | Latency target | Consistency needed |
|---|---|---|---|---|---|
| 1 | Create an order | Write | 2,000/s | < 100 ms | Strong (no lost or duplicate orders) |
| 2 | Get order by id (tracking screen, polled) | Read | 30,000/s | < 20 ms | Read-your-writes for the customer |
| 3 | Customer's recent orders, newest first, paginated | Read | 5,000/s | < 50 ms | Seconds-stale is fine |
| 4 | Restaurant's open orders, oldest first | Read | 3,000/s | < 50 ms | Must see new orders within a second or two |
| 5 | Update order status (accepted, picked up, delivered) | Write | 8,000/s | < 100 ms | Strong; transitions must be ordered |
| 6 | Monthly sales report per restaurant | Read | a few per hour | minutes | Can run on a replica or warehouse |

Patterns 2 to 4 tell you most of what the key design must be: orders must be fetchable by order id, by customer sorted by time, and by restaurant filtered by status sorted by time. Pattern 6 tells you what *not* to optimise in the primary store: analytics belongs in a separate system fed by change data capture ([[d5-cdc-materialized-views]]).

A worked estimate from the same table shows the scale the model must handle. Assume 2,000 orders per second at peak and 600 per second averaged over the day, about 2 KB per order with its lines, and two years of history kept online.

- Orders per day: 600 × 86,400 ≈ **52 million**.
- Storage for two years: 52 million × 730 days × 2 KB ≈ **76 TB** before replication. That alone means the orders store must be partitioned ([[d5-sharding]]), and that old orders deserve a cheaper tier (see [[d5-retention|the retention section]]).
- Reads: patterns 2 to 4 add up to about 38,000 reads per second at peak, mostly by key. Pattern 2 at 30,000 per second is also an obvious caching candidate.

### From patterns to keys

With the patterns listed, each one gets a key design:

- **Pattern 2 (by order id)**: partition key `order_id`. One partition, one item.
- **Pattern 3 (customer's recent orders)**: partition key `customer_id`, sort key `created_at` (descending), so the newest orders are the first items in the customer's partition and a page is one range read.
- **Pattern 4 (restaurant's open orders)**: partition key `restaurant_id#status`, sort key `created_at`, so "open orders for restaurant R" is one partition read in time order. Because only open orders need this view, it can be a sparse index or a separate small table that the status update moves orders out of.

A relational design serves all three from one `orders` table with three indexes: `(order_id)` as the primary key, `(customer_id, created_at DESC)` and a partial index `(restaurant_id, created_at) WHERE status IN ('placed', 'accepted')`. A DynamoDB design might use one table with `order_id` as the key and two global secondary indexes, or a **single-table design** that stores several item types in one table with generic keys (`PK = CUSTOMER#42`, `SK = ORDER#2026-12-18T10:00#981`) so that related items share a partition and come back in one query. Single-table design minimises round trips at the cost of a schema that is hard to read and to change; it is a tool for well-understood, stable access patterns, not a default.

### Hands-on: the cost of the wrong key

The simulation stores 200,000 orders from 10,000 users in a 16-partition store, first keyed by order id, then keyed by user id with orders sorted by time inside each partition. It runs "the 10 most recent orders of user u4242" against both, then tries "get order o123456 by id" against the user-keyed design.

```js title="key-design.js"
// 200,000 orders from 10,000 users stored in a 16-partition key-value store.
// Query: "the 10 most recent orders of user 4242". Two key designs compared.
function mulberry32(seed) {
  return () => {
    seed |= 0; seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const rand = mulberry32(1);
const P = 16;
const hash = (s) => { let h = 2166136261; for (const c of s) h = Math.imul(h ^ c.charCodeAt(0), 16777619); return (h >>> 0) % P; };
const orders = [];
for (let i = 0; i < 200000; i++)
  orders.push({ orderId: `o${i}`, userId: `u${Math.floor(rand() * 10000)}`, ts: i });

// Design A: partition key = orderId (good for "get order by id").
const A = Array.from({ length: P }, () => []);
for (const o of orders) A[hash(o.orderId)].push(o);
// Design B: partition key = userId, sort key = ts (items kept sorted per user).
const B = Array.from({ length: P }, () => new Map());
for (const o of orders) {
  const part = B[hash(o.userId)];
  if (!part.has(o.userId)) part.set(o.userId, []);
  part.get(o.userId).push(o);                     // inserted in ts order
}

function recentA(user) {
  let partitions = 0, scanned = 0, hits = [];
  for (const part of A) {                         // scatter to every partition
    partitions++;
    for (const o of part) { scanned++; if (o.userId === user) hits.push(o); }
  }
  hits.sort((x, y) => y.ts - x.ts);
  return { partitions, scanned, top: hits.slice(0, 10).map(o => o.orderId) };
}
function recentB(user) {
  const list = B[hash(user)].get(user) ?? [];     // one partition, one key
  const top = list.slice(-10).reverse();          // read the tail of the sorted range
  return { partitions: 1, scanned: top.length, top: top.map(o => o.orderId) };
}
const a = recentA('u4242'), b = recentB('u4242');
console.log('A (key = orderId):  partitions', a.partitions, '| items scanned', a.scanned);
console.log('B (key = userId+ts): partitions', b.partitions, '| items scanned', b.scanned);
console.log('same answer:', JSON.stringify(a.top) === JSON.stringify(b.top), '|', b.top.slice(0, 3).join(', '));
// The price of B: "get order o123456 by id" no longer has a key to use.
let scanned = 0, found = null;
for (const part of B) for (const list of part.values()) for (const o of list) {
  scanned++; if (o.orderId === 'o123456') found = o;
}
console.log('B, get by orderId without an index: items scanned', scanned, '->', found.userId);
```

```output
A (key = orderId):  partitions 16 | items scanned 200000
B (key = userId+ts): partitions 1 | items scanned 10
same answer: true | o178017, o172405, o171754
B, get by orderId without an index: items scanned 200000 -> u9403
```

Both designs return the same ten orders, but design A asks every partition and scans all 200,000 items, while design B reads exactly ten items from one partition: a 20,000-fold difference that grows with the data. The last line is the other half of the lesson: design B cannot answer "get by order id" without scanning everything. **No single key serves every pattern.** Real designs pick the primary key for the most important pattern and add a secondary index or a second table for each other important pattern, or embed the partition key in the identifier (an order id like `u9403-o123456` lets a by-id lookup find the user's partition without an index).

### Choosing a partition key

The partition key must satisfy two requirements that pull against each other: it must **group** the data a query needs (all of a customer's orders together), and it must **spread** load evenly across partitions (no single customer or restaurant overwhelming one machine). Signs of a good key are high cardinality (millions of distinct values), even request rates per value, and queries that rarely need more than one partition. Watch for **hot keys**: a celebrity's followers, a flash sale's single product, "today" as a partition key for time-series data. Techniques for those, such as adding a suffix to split one hot key into several, are in [[d4-hot-partitions]] and [[d4-shard-key-selection]].

> [!WARNING] Unbounded partitions
> A partition key like `customer_id` is fine for orders, because a customer has thousands of orders at most. It is dangerous for data that grows without limit per key, such as `device_id` for sensor readings every second (31 million a year). Partitions that grow forever eventually exceed the store's per-partition limits and become hot. Add a time bucket to the key (`device_id#2026-12`) so each partition is bounded.

```quiz
Q: A team stores chat messages in Cassandra with partition key `conversation_id` and clustering (sort) key `sent_at`. A new feature needs "all messages sent by user U in the last 24 hours, across all conversations". What is the right modeling response?
- [ ] Run the query with a filter on `sender_id`; Cassandra will find the rows efficiently
- [ ] Change the partition key to `sender_id`, since it is the newest access pattern
- [x] Add a second table written alongside the first, partitioned by `sender_id` plus a day bucket and sorted by `sent_at`, so the new pattern is one partition read
- [ ] Add a secondary index on `sent_at`
> Without the partition key, the query must visit every partition, which in Cassandra means every node; it is refused unless you force it with `ALLOW FILTERING`, and it does not scale. Changing the key would break the existing "messages in a conversation" pattern, which is still the most important one. Writing each message to two tables, each keyed for one pattern, is the standard wide-column answer (a per-sender table bucketed by day keeps partitions bounded). An index on `sent_at` still does not group by sender.
```

## Normalization vs denormalization {#d5-normalization-denormalization}

**Normalization** is organising data so that each fact is stored exactly once, which removes the anomalies that come from keeping several copies of the same fact. **Denormalization** is deliberately storing a fact in more than one place, or storing a precomputed result, so that reads are cheaper. Every real system does both: the source of truth is usually normalized, and copies are denormalized for the hot read paths. The skill is deciding which facts to copy, where, and how the copies are kept in step.

### What normalization prevents

Consider a single table that records orders with everything in one row:

| order_id | customer_id | customer_email | product_id | product_name | qty |
|---|---|---|---|---|---|
| 981 | 42 | ana@example.com | 7 | Kettle | 1 |
| 982 | 42 | ana@example.com | 9 | Mug | 4 |
| 983 | 51 | li@example.com | 7 | Kettle | 2 |

Ana's email appears in every row of every order she places. That causes three classic problems:

- **Update anomaly**: Ana changes her email; if one row is missed, the table now holds two emails for one customer, and which is right depends on which row you read.
- **Insertion anomaly**: a new customer who has not ordered cannot be recorded, because there is no order row to put them in.
- **Deletion anomaly**: deleting Li's only order also deletes the only record of Li's email.

Normalization removes them by splitting the table so that each fact depends on exactly one key: customer facts in `customers`, product facts in `products`, and order rows holding only references and the facts that belong to the order itself. The **normal forms** formalise this: **first normal form (1NF)** says each column holds a single value (no lists in a cell); **second (2NF)** says every non-key column depends on the *whole* key, not part of it; **third (3NF)** says non-key columns depend on the key and nothing else (no column that is really a fact about another column, like `customer_email` depending on `customer_id`). In practice, "every fact in one place, every table about one thing" gets you to 3NF. The formal rules are taught in [[c7-normalization]] and [[c7-third-normal-form]].

### What denormalization buys

A normalized schema pays at read time. Showing an order with its customer and product names takes a join across three or four tables, and a feed page showing posts with their authors' names and like counts may touch thousands of rows. At small scale joins are cheap. At large scale, or once tables are partitioned across machines so that a join becomes a cross-partition query ([[d4-cross-shard-queries]]), the read cost dominates. Denormalization moves that cost to write time. Common forms:

- **Duplicated attributes**: copy `author_name` into each post so a feed needs no join.
- **Precomputed aggregates**: store `like_count` on the post instead of counting the `likes` table on every view.
- **Embedded documents**: store an order's lines inside the order document (a natural fit for document databases when the lines are always read with the order and are bounded in number).
- **Materialized views and read models**: a separate table or store shaped exactly like a screen, rebuilt from the source of truth by the database, a job or a stream of change events. The pattern of separate write and read models is often called **CQRS** (command query responsibility segregation).
- **Search indexes and caches**: denormalized by nature, fed from the primary store ([[d5-search-indexing-pipeline]], [[d7-caching-strategies]]).

### Hands-on: the price of a copied name

The simulation models a social app with 2,000 authors and 300,000 posts, where a few authors write most of the posts. Feed pages show 20 posts with author names; there are 5 million feed pages and 50 author renames per day. It compares storing the name once with copying it into every post.

```js title="normalize-or-copy.js"
// A social app: 2,000 authors, 300,000 posts with a skewed distribution (a few
// authors write most posts). Feed pages show 20 posts with each author's name.
// Compare storing the name once (normalized) with copying it into every post.
function mulberry32(seed) {
  return () => {
    seed |= 0; seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const rand = mulberry32(8);
const AUTHORS = 2000, POSTS = 300000;
const postsBy = new Array(AUTHORS).fill(0);
for (let i = 0; i < POSTS; i++) {
  const a = Math.floor(AUTHORS * Math.pow(rand(), 3));   // skew: low ids write more
  postsBy[a]++;
}
// One day of traffic.
const FEED_PAGES = 5_000_000, RENAMES = 50;

// Normalized: posts(author_id), authors(id, name). A page = 1 posts query + 1
// batched author lookup (or a join that touches both tables).
const normReads = FEED_PAGES * 2;
// A rename touches exactly one row, whatever the author's post count.
const normRenameWrites = RENAMES * 1;

// Denormalized: posts(author_id, author_name). A page = 1 query.
const denReads = FEED_PAGES * 1;
// A rename must rewrite every post by that author. Who renames? Assume renames
// are spread evenly over authors: expected rows = 50 x average posts per author;
// worst case = the busiest author renaming.
const avgPosts = POSTS / AUTHORS;
const maxPosts = Math.max(...postsBy);
const denRenameWritesAvg = RENAMES * avgPosts;

console.log(`busiest author has ${maxPosts} posts; average ${avgPosts}`);
console.log(`normalized:   ${normReads.toLocaleString('en-US')} read queries/day, ` +
  `${normRenameWrites} row writes for ${RENAMES} renames`);
console.log(`denormalized: ${denReads.toLocaleString('en-US')} read queries/day, ` +
  `${denRenameWritesAvg.toLocaleString('en-US')} row writes for ${RENAMES} renames ` +
  `(one rename by the busiest author: ${maxPosts.toLocaleString('en-US')} rows)`);
// While a big rename is being applied in batches of 1,000 rows every 100 ms,
// readers see a mix of old and new names for this long:
console.log(`inconsistency window for the busiest author: ${((maxPosts / 1000) * 0.1).toFixed(1)} s`);
```

```output
busiest author has 24163 posts; average 150
normalized:   10,000,000 read queries/day, 50 row writes for 50 renames
denormalized: 5,000,000 read queries/day, 7,500 row writes for 50 renames (one rename by the busiest author: 24,163 rows)
inconsistency window for the busiest author: 2.4 s
```

For this workload denormalizing is clearly worth it: it halves the queries on the hottest path (5 million saved per day) and costs 7,500 extra row writes per day, which is nothing. But look at the two details that a back-of-the-envelope average hides. The **skew**: one author has 24,163 posts, so their rename is a 24,000-row write that must be batched to avoid long locks. And the **inconsistency window**: while the batches run, readers see a mix of old and new names for a couple of seconds. For a display name that is fine. For a price, a permission or an account status it might not be, which is exactly where you would keep the fact normalized or snapshot it deliberately.

### Keeping copies in step

Every denormalized copy needs an answer to "how does it get updated, and how stale may it be?" The options, from tightest to loosest:

| Mechanism | Staleness | Cost | Failure behaviour | Choose this when... |
|---|---|---|---|---|
| Same transaction as the source write | None | Write latency; only within one database | All or nothing | Copy and source share a database and the copy is small |
| Database trigger or materialized view refresh | None to minutes | Hidden work inside writes or periodic refresh cost | Slows writes; refresh can lag | Simple derived data inside one database |
| Change data capture or outbox events to a consumer | Sub-second to seconds | A pipeline to run | Copy lags; never lost if the pipeline is at-least-once and idempotent | Copies in other stores (search, cache, other services) |
| Periodic batch rebuild | Hours | Recompute cost | Stale until the next run | Reports, recommendations, anything tolerant of a day's lag |
| Read-time fallback (copy as a hint, verify on use) | Bounded by the check | An extra read on the critical path | Self-healing | Caches, where correctness matters only at the moment of use |

The asynchronous options rely on the ideas in [[d4-outbox-cdc]]: publish changes reliably from the source's transaction and apply them idempotently, with a version guard so that an old change arriving late cannot overwrite a newer one ([[d4-ordering-duplicates]]).

### When to normalize and when to copy

| Situation | Lean towards |
|---|---|
| The fact changes often and must be right everywhere at once (balances, permissions, stock) | Normalized, one owner |
| The fact changes rarely and is read constantly (names, avatars, category labels) | Denormalized copy, updated asynchronously |
| The read path is a hot, latency-critical screen | Denormalized read model shaped for the screen |
| The data is partitioned and the join would cross partitions | Denormalize, or co-locate related data on one partition |
| Queries are still changing, scale is modest | Normalized relational schema with indexes |
| A value must reflect a past moment (price at sale) | Snapshot, which is not denormalization |

```quiz
Q: A product page shows the average rating and review count. The `reviews` table has 400 million rows; the page is viewed 20,000 times per second; about 50 reviews are written per second. Which design is best?
- [ ] Compute `AVG(rating)` and `COUNT(*)` from `reviews` on each page view, with an index on `product_id`
- [x] Store `rating_sum` and `rating_count` on the product (or a stats row), updated when a review is written, and compute the average on read
- [ ] Recompute every product's average in a nightly batch job
- [ ] Store each review's rating on the product row as an array
> The read rate is 400 times the write rate, so paying a small cost on each of 50 writes per second to save an aggregate over thousands of rows on each of 20,000 reads per second is the right trade. Storing the sum and count (rather than the average) makes the update a simple increment and keeps it exact; under heavy contention on a popular product, the counter can be split into several rows. A nightly batch would show stale ratings for up to a day, and an unbounded array on the product row grows without limit.
```

## Secondary indexes and write amplification {#d5-secondary-indexes}

A **secondary index** is an additional data structure that lets a store find rows by something other than their primary key: users by email, orders by status, products by category and price. It is a copy of one or more columns, kept sorted (or hashed) and pointing back to the full row. Every index makes some reads fast and every write slower, because each insert, update or delete must also change every index the row appears in. That extra work is **write amplification**: the ratio between the data physically written and the data the application asked to write. Indexes are the most common source of it in a database, and in a partitioned store they also decide whether a query touches one machine or all of them.

### What an index costs on each write

For a B-tree index in a relational database ([[c7-btrees]]):

- An **insert** writes the row plus one entry in each index.
- A **delete** removes the row and an entry from each index (in PostgreSQL, the row is marked dead and index entries are cleaned up later by VACUUM, which is deferred work rather than no work).
- An **update** that changes an indexed column removes the old entry and inserts a new one in every index on that column. In PostgreSQL, an update that changes *no* indexed column and fits on the same page can be a **heap-only tuple (HOT)** update that skips index maintenance entirely; one indexed column in the `SET` list is enough to lose that.

Every index entry change is also written to the write-ahead log and shipped to every replica, so the amplification is multiplied by the replication factor. Log-structured stores (Cassandra, RocksDB-based systems) add another layer: data is rewritten several times as compaction merges files, so their write amplification includes compaction as well as indexes.

The simulation in the next subsection shows the counts; the arithmetic for a single table is simple enough to do by hand. With k indexes, an insert writes 1 + k entries; an update that changes every indexed column writes 1 + 2k. A table with six indexes turns each insert into **7** writes and such an update into **13**. A worked estimate: an `events` table taking 20,000 inserts per second with 5 indexes performs about 20,000 × 6 = **120,000** row and index writes per second, plus their log records, before replication. Removing two little-used indexes cuts that to 80,000, a third less disk and log traffic for the same application load. This is why "add an index" is not a free fix for a slow query on a write-heavy table, and why unused indexes are worth finding and dropping ([[c7-index-write-cost]]).

### Making indexes earn their place

Several kinds of index reduce the cost or increase the benefit:

- A **composite index** on `(customer_id, created_at)` serves "a customer's orders by date" with one index instead of two, and serves queries on its leading column alone. Column order matters: equality columns first, then the range or sort column ([[c7-composite-indexes]]).
- A **covering index** includes every column a query needs, so the database answers from the index without visiting the table (an index-only scan). It is faster for that query and larger to maintain.
- A **partial index** indexes only rows matching a condition, such as `WHERE status = 'open'`. If 2% of orders are open, the index is a fiftieth of the size and only writes that touch open orders pay for it ([[c7-partial-indexes]]).
- An **expression index** indexes a computed value, such as `lower(email)`, so case-insensitive lookups use it.

Building an index on a large live table is itself an operational event: a plain `CREATE INDEX` in PostgreSQL blocks writes to the table for the whole build, which can take an hour on a big table. `CREATE INDEX CONCURRENTLY` avoids the long block at the cost of a slower build that can fail and leave an invalid index behind to clean up ([[c7-concurrent-index-build]]).

### Local and global indexes in a partitioned store

Once a table is partitioned across machines by its primary key, an index on another column has to live somewhere, and there are two choices.

A **local index** (also called document-partitioned) is kept on each partition and indexes only that partition's rows. Writes stay on one partition and the index is updated in the same local transaction, so it is always consistent with the data. But a query by the indexed column has no idea which partitions hold matches, so it must ask all of them and merge the results: **scatter-gather**. Cassandra's secondary indexes, Elasticsearch's per-shard indexes, MongoDB's indexes on a sharded collection and DynamoDB's **local secondary indexes** (which share the table's partition key) work this way.

A **global index** (term-partitioned) is partitioned by the indexed value itself, independently of the data. All index entries for `email = ana@example.com` live on one index partition, so a lookup asks that one partition and then fetches the row from its home. But a single row write now touches the row's partition *and* the index partitions of each indexed value, usually on different machines. Most systems update global indexes **asynchronously** to avoid a distributed transaction on every write, so reads from the index can be briefly stale. DynamoDB's **global secondary indexes** are the best-known example: they support only eventually consistent reads, and a GSI that cannot keep up with writes throttles writes to the base table.

### Hands-on: local versus global

The simulation stores 10,000 users sharded 8 ways by user id, with indexes on email (unique, high cardinality) and country (low cardinality, half the users in one country). It counts writes per shard, how many inserts touch more than one shard, and how many shards two queries need: find a user by email, and list users in Germany.

```js title="local-vs-global-index.js"
// 10,000 users, sharded 8 ways by user_id, with secondary indexes on email and
// country. Count shard work for writes and reads with local vs global indexes.
function mulberry32(seed) {
  return () => {
    seed |= 0; seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const rand = mulberry32(4);
const SHARDS = 8;
const hash = (s) => { let h = 2166136261; for (const c of s) h = Math.imul(h ^ c.charCodeAt(0), 16777619); return (h >>> 0) % SHARDS; };
// Country is low-cardinality and skewed: half of users are in 'US'.
const COUNTRIES = ['US', 'US', 'US', 'US', 'IN', 'BR', 'DE', 'GB'];
const users = Array.from({ length: 10000 }, (_, i) => ({
  id: `u${i}`, email: `user${i}@example.com`,
  country: COUNTRIES[Math.floor(rand() * COUNTRIES.length)],
}));

function simulate(design) {
  const writesPerShard = new Array(SHARDS).fill(0);
  let crossShardInserts = 0;
  for (const u of users) {
    const home = hash(u.id);
    writesPerShard[home]++;                               // the row itself
    // where each index entry lives
    const emailShard = design === 'local' ? home : hash('email:' + u.email);
    const countryShard = design === 'local' ? home : hash('country:' + u.country);
    writesPerShard[emailShard]++; writesPerShard[countryShard]++;
    if (new Set([home, emailShard, countryShard]).size > 1) crossShardInserts++;
  }
  // Reads: find one user by email, and list users in 'DE'.
  const byEmail = design === 'local' ? SHARDS : 2;        // index shard + row shard
  const deUsers = users.filter(u => u.country === 'DE');
  const byCountry = design === 'local' ? SHARDS
    : 1 + new Set(deUsers.map(u => hash(u.id))).size;     // index shard + row shards
  console.log(`${design} indexes`);
  console.log(`  index + row writes: ${writesPerShard.reduce((a, b) => a + b)} ` +
    `| inserts touching >1 shard: ${crossShardInserts}`);
  console.log(`  busiest shard ${Math.max(...writesPerShard)} writes, quietest ` +
    `${Math.min(...writesPerShard)}`);
  console.log(`  find by email: ${byEmail} shards | list 'DE' users: ${byCountry} shards`);
}
simulate('local');
simulate('global');
```

```output
local indexes
  index + row writes: 30000 | inserts touching >1 shard: 0
  busiest shard 3753 writes, quietest 3747
  find by email: 8 shards | list 'DE' users: 8 shards
global indexes
  index + row writes: 30000 | inserts touching >1 shard: 10000
  busiest shard 7493 writes, quietest 2498
  find by email: 2 shards | list 'DE' users: 9 shards
```

Both designs write the same 30,000 entries (each user is one row plus two index entries, an amplification of 3). The differences are in *where*.

- **Local indexes** keep every insert on one shard, balanced across shards, but every index query is a scatter-gather to all 8 shards. At 8 shards that is tolerable; at 200 shards a "find by email" that asks every shard is slow and its latency is set by the slowest shard.
- **Global indexes** turn "find by email" into 2 shard requests, a big win for a high-cardinality, selective lookup. But every insert now touches more than one shard, so the index is updated asynchronously or through a distributed transaction. And the **country** index shows the trap of a global index on a low-cardinality column: all "US" entries live on one index shard, which becomes the busiest shard in the cluster (7,493 writes against 2,498 on the quietest), and listing German users still needs a request to every shard that holds a German user's row, nine in total.

### Choosing

| Index type | Read cost by indexed value | Write cost | Consistency | Choose this when... |
|---|---|---|---|---|
| No index (scan) | Every row | None | Exact | Rare queries, small tables, or offline analytics |
| Local secondary index | All partitions (scatter-gather) | One partition, same transaction | Always consistent | Queries that also filter by partition key, or few partitions |
| Global secondary index | One index partition plus row fetches | Several partitions, usually asynchronous | Eventually consistent | Selective, high-cardinality lookups (email, external id) at scale |
| Separate table keyed for the pattern | One partition | Your code writes both, or a stream does | Depends on how it is kept in step | Wide-column stores; patterns needing a different sort order |
| Search engine | Full-text, facets, many filters | A separate pipeline | Seconds behind | Text search and multi-attribute filtering |

Indexes for low-cardinality columns (status, country, boolean flags) are usually poor choices in partitioned stores and often in relational ones too: a partial index on the rare value, or a separate small table of the interesting rows, works better. Deeper treatment of global indexes appears in [[d5-global-secondary-index]].

```quiz
Q: A PostgreSQL `orders` table takes 5,000 inserts and 15,000 status updates per second. It has indexes on `(id)`, `(customer_id, created_at)`, `(restaurant_id)`, `(status)` and `(updated_at)`. Disk write load is too high. Which change helps most with the least risk?
- [ ] Add a covering index so updates become index-only
- [x] Replace the `(status)` index with a partial index on open statuses and drop the `(updated_at)` index if no important query uses it, so most status updates stop rewriting index entries
- [ ] Drop the primary key index, since ids are generated sequentially
- [ ] Move to a larger instance; indexes do not affect write cost
> Each status update changes `status` and `updated_at`, so it rewrites entries in both of those indexes (and loses PostgreSQL's HOT optimisation, so the other indexes are touched too). At 15,000 updates per second that dominates the write load. A partial index on the few open statuses only changes when an order enters or leaves that set, and an unused `updated_at` index is pure cost. The primary key cannot be dropped; a covering index adds write cost rather than removing it.
```

## Retention, archival, deletion and compliance {#d5-data-lifecycle}

**Data lifecycle management** is planning what happens to data over its whole life: where it is stored while it is new and heavily used, where it moves as it ages, how it is archived when it is needed only rarely, and how and when it is finally and verifiably deleted, all within the rules set by law, contracts and the business. A model that only describes how data is created and read is half a model. The other half decides storage cost, query speed on the hot set, and whether the company can honour a customer's deletion request or a regulator's audit.

### Data ages, and its use changes

Most data follows the same curve: read intensely when new, rarely after a few weeks, almost never after a year, but sometimes still required for years for legal or financial reasons. An order is viewed constantly while it is being delivered, occasionally for a month (returns, support), rarely afterwards, and must still be producible for tax purposes for several years. Logs are queried heavily for a week and almost never after a month. Storing all of it on the fastest, most expensive storage for its whole life wastes money and slows every query that has to wade through it.

The answer is **tiering**: moving data through storage classes as it ages.

```mermaid title="A typical lifecycle for order and audit data"
flowchart LR
    H[("Hot: primary database, 0-30 days")] --> W[("Warm: object storage as Parquet, to 1 year")]
    W --> C[("Cold: archive storage, to 7 years")]
    C --> X[Verified deletion]
    E["Erasure request"] -.-> H
    E -.-> W
    E -.-> C
    LH["Legal hold"] -.->|"pauses deletion"| C
```

The solid path is the normal ageing of data. The dashed arrows are the two things that interrupt it: an erasure request must reach every tier, not only the database, and a legal hold must stop scheduled deletion for the data it covers.

### Archival

**Archiving** moves data out of the operational system to cheaper storage while keeping it retrievable. Good archives share a few properties. They use an **open, columnar format** such as Parquet, partitioned by date (`orders/year=2025/month=03/`), so they can be queried directly by engines like Athena, Trino or Spark without restoring them into a database. They are **immutable**, and for records that must be provably unaltered (financial ledgers, audit logs) stored with write-once-read-many protection such as S3 Object Lock. They carry their **schema** with them, because the application's schema will have changed by the time anyone reads a five-year-old archive. And the archive job is **idempotent and verified**: it writes a partition, checks row counts and checksums against the source, and only then marks the source partition as safe to drop.

### Deletion: soft, hard and tombstones

Deleting is harder than it looks, and a model must say which kind of deletion each entity gets:

- **Soft delete** sets a `deleted_at` flag and hides the row from the application. It makes undo and audit easy, but the data still exists, so it is not deletion in any legal sense; every query must remember the filter; and unique constraints must account for deleted rows (a partial unique index `WHERE deleted_at IS NULL`).
- **Hard delete** removes the row. In PostgreSQL the space is reclaimed only after VACUUM; in log-structured stores the delete is written as a **tombstone** that hides older versions until compaction removes both. In Cassandra, tombstones are kept for `gc_grace_seconds` (10 days by default) so that replicas that missed the delete do not resurrect the data; large numbers of tombstones slow reads.
- **Anonymisation** replaces personal fields with irreversible placeholders while keeping the record for aggregate use (an order that no longer says who placed it still counts towards revenue). True anonymisation must make re-identification impractical; replacing a name with a stable hash of the name is **pseudonymisation**, which data protection law still treats as personal data.

### Compliance: erasure, holds and backups

Several regulations shape lifecycle design. The best known is the EU's **General Data Protection Regulation (GDPR)**: its storage-limitation principle says personal data should be kept no longer than necessary for its purpose, and its **right to erasure** (Article 17) lets individuals ask for their personal data to be deleted, with exceptions, for example where the law requires the data to be kept or it is needed for legal claims. Controllers must answer such a request without undue delay and generally within one month, extendable in some cases. Other regimes (California's CCPA/CPRA, sector rules for health and finance) add their own rights and minimum retention periods. Requirements vary by jurisdiction and change; system designers work with legal teams to turn them into a policy rather than guessing.

Three design consequences follow:

**Erasure must reach every copy.** The user's data is in the primary database, its replicas, the cache, the search index, the analytics warehouse, object storage, logs, the data science team's extract and backups. An erasure design keeps an inventory of where personal data flows (which the data model should make explicit, by tagging columns and datasets as personal), fans out a delete to each store, retries until each succeeds, and **verifies** afterwards. A delete that reaches the database but not the search index is a compliance failure.

**Backups need a plan.** Editing years of immutable backups to remove one person is impractical. Common approaches are short backup retention (so deleted data ages out of backups within a stated period, and restored backups are re-scrubbed against a log of erasures before use), or **crypto-shredding**: encrypt each user's personal data with a per-user key, and erase the user by destroying the key, leaving the bytes in old backups unreadable.

**Legal holds override automation.** When litigation or an investigation is expected, a **legal hold** requires the relevant data to be preserved, even if the normal policy would delete it. Retention jobs and erasure workflows must check holds before deleting, and record why something was not deleted.

### Hands-on: an erasure that reaches every store

The simulation erases one user from five stores, each of which fails 30% of the time. The job records its progress per store, retries until each purge succeeds (deleting an absent id is a no-op, so retries are safe), destroys the user's encryption key so that backup copies become unreadable, and then verifies every store. Change `legalHold` to include `'u-123'` to see the hold path.

```js title="erasure-fan-out.js"
// A user asks to be erased. Their data lives in five places. Each purge can fail
// transiently; the job retries idempotently and records progress, and a verifier
// checks every store afterwards. Backups cannot be edited, so the user's data in
// them is encrypted with a per-user key that is destroyed ("crypto-shredding").
function mulberry32(seed) {
  return () => {
    seed |= 0; seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const rand = mulberry32(17);
const user = 'u-123';
const stores = {
  database:   new Set([user, 'u-9']),
  search:     new Set([user, 'u-9']),
  cache:      new Set([user]),
  analytics:  new Set([user, 'u-4']),
  objectFiles:new Set([user]),
};
const keyVault = new Map([[user, 'k-ABC'], ['u-9', 'k-XYZ']]); // per-user encryption keys
const legalHold = new Set();                                    // e.g. add 'u-123' to see it
const progress = {};                                            // durable job state

function purge(name) {
  if (rand() < 0.3) throw new Error(`${name} unavailable`);
  stores[name].delete(user);                     // deleting an absent id is a no-op
}
if (legalHold.has(user)) {
  console.log('legal hold: erasure deferred, request recorded');
} else {
  for (const name of Object.keys(stores)) {
    let attempts = 0;
    while (progress[name] !== 'done') {
      attempts++;
      try { purge(name); progress[name] = 'done'; } catch (e) { /* retry with backoff */ }
    }
    console.log(`${name.padEnd(11)} purged after ${attempts} attempt(s)`);
  }
  keyVault.delete(user);                         // backups now hold unreadable bytes
  console.log('per-user key destroyed: copies in backups can no longer be decrypted');
  const leftovers = Object.entries(stores).filter(([, s]) => s.has(user)).map(([n]) => n);
  console.log('verifier: remaining copies ->', leftovers.length ? leftovers : 'none');
  console.log('other users untouched:', stores.database.has('u-9') && keyVault.has('u-9'));
}
```

```output
database    purged after 1 attempt(s)
search      purged after 2 attempt(s)
cache       purged after 3 attempt(s)
analytics   purged after 2 attempt(s)
objectFiles purged after 2 attempt(s)
per-user key destroyed: copies in backups can no longer be decrypted
verifier: remaining copies -> none
other users untouched: true
```

Four of the five stores failed at least once, and the erasure still completed, because progress is recorded per store and each purge is idempotent. In production the same shape appears as an erasure workflow (often on a workflow engine, [[d4-workflow-engines]]) triggered by a `UserErasureRequested` event, with an audit record of each store's completion and an alert if the deadline approaches. Order matters in one place: purge caches and search after (or together with) the primary store, otherwise a cache refill can copy the data back from a primary that still has it.

```quiz
Q: A user's erasure request is processed by deleting their rows from PostgreSQL. A month later a support agent finds the user's profile in the search results of the admin tool. What went wrong, and what is the structural fix?
- [ ] PostgreSQL did not run VACUUM; run it more often
- [x] The search index is a separate copy that the deletion never reached; maintain an inventory of every store holding personal data and fan erasure out to each, with verification
- [ ] Search engines cannot delete documents, so personal data must never be indexed
- [ ] The request should have been handled by soft delete
> Every denormalized copy (search, caches, analytics, files, backups) is a place personal data lives. Deleting from the source of truth does not reach them unless the design makes it: an inventory of data flows, an erasure process that targets each store idempotently, and a verifier that checks afterwards. VACUUM reclaims space inside PostgreSQL but has nothing to do with the search index. Search engines delete documents routinely. Soft delete would leave the data in place, which is the opposite of erasure.
```

## Data retention policies {#d5-retention}

A **data retention policy** states, for each class of data, how long it is kept, in which form and tier, what happens when that period ends, and what can override it. It turns legal requirements, cost targets and product needs into rules that machines enforce automatically. Without one, the default is "keep everything forever", which means storage costs that only grow, slower queries and backups, and personal data held long after any purpose for it has ended.

### Classify first

Retention is set per **data class**, not per table, because one table may hold several classes and one class spans many stores. A practical retention matrix for an online shop might look like this (periods are illustrative; real ones come from legal and finance teams and vary by country):

| Data class | Live (hot) | Archive | Then | Why |
|---|---|---|---|---|
| Sessions and auth tokens | Hours to 30 days, by TTL | None | Delete | Security; no value once expired |
| Application logs | 14–30 days searchable | 90 days in object storage | Delete | Debugging; logs often contain personal data |
| Orders and invoices | 2 years in the database | Until the legal minimum, often 6–10 years depending on jurisdiction | Delete or anonymise | Tax and accounting law |
| Payment card data | Never stored by the merchant beyond a provider token | None | Not applicable | Card industry rules limit storage |
| Product analytics events | 90 days raw | Aggregates kept indefinitely | Delete raw | Aggregates answer most questions without personal data |
| Customer support chats | 1 year | 2 more years | Delete | Dispute handling |
| Security audit logs | 1 year searchable | Several years, write-once | Delete | Security investigations, compliance |

Each row needs an **owner** who can explain it, and the policy should say what event starts the clock: creation time, the last activity, or the closure of an account.

### Enforcement mechanisms

Each store has its own tool, and a good model chooses keys and layouts so that the tool is cheap to apply:

- **Time-partitioned tables**: in PostgreSQL, partition large time-series tables by day or month ([[c7-declarative-partitioning]]) and expire data by detaching and dropping whole partitions ([[c7-partition-maintenance]]).
- **TTL (time to live)**: Redis `EXPIRE`, Cassandra's per-write `TTL` and table `default_time_to_live`, MongoDB TTL indexes, DynamoDB TTL. Expiry is not always instant: DynamoDB documents that expired items are deleted in the background, typically within a few days, so queries must filter out expired items themselves, and Cassandra's expired cells become tombstones with the costs described above.
- **Object storage lifecycle rules**: S3 (and equivalents in other clouds) can transition objects to cheaper storage classes after N days and expire them after M days, by prefix or tag. Object Lock adds write-once retention that even administrators cannot shorten in compliance mode.
- **Log and search retention**: Kafka topics have `retention.ms` (7 days by default) or log compaction that keeps the latest record per key; Elasticsearch and OpenSearch use index lifecycle policies that roll over daily indexes and delete old ones.
- **Backups**: their own retention schedule (for example daily backups for 35 days, monthly for a year), stated in the policy and aligned with erasure commitments.

### Hands-on: what tiering and partition drops save

The simulation takes an audit-event store that writes 20 GB per day, applies a policy of 30 days in the database, object storage until one year and archive storage until seven years, and compares the monthly storage bill after three years with keeping everything in the database. It then compares the work of expiring a day of data by row deletes with dropping a partition. The prices are assumed round numbers per GB-month in the general range of cloud list prices at the time of writing; substitute your provider's current figures.

```js title="retention-tiers.js"
// An audit-event store writes 20 GB per day. Policy: 30 days in the database,
// then object storage (standard) until day 365, then archive storage until year 7,
// then delete. Compare the monthly bill after three years with keeping it all hot.
// Prices are ASSUMED round figures per GB-month; check your provider's current list.
const GB_PER_DAY = 20;
const PRICE = { database: 0.115, object: 0.023, archive: 0.004 };
const DAYS = 3 * 365;                      // look at the bill after three years

function tierOf(ageDays) {
  if (ageDays < 30) return 'database';
  if (ageDays < 365) return 'object';
  if (ageDays < 7 * 365) return 'archive';
  return 'deleted';
}
const gb = { database: 0, object: 0, archive: 0, deleted: 0 };
for (let age = 0; age < DAYS; age++) gb[tierOf(age)] += GB_PER_DAY;

const tiered = gb.database * PRICE.database + gb.object * PRICE.object + gb.archive * PRICE.archive;
const allHot = DAYS * GB_PER_DAY * PRICE.database;
console.log('after 3 years, GB per tier:', JSON.stringify(gb));
console.log(`monthly bill, all in the database: $${allHot.toFixed(0)}`);
console.log(`monthly bill, tiered:              $${tiered.toFixed(0)}`);

// Removing expired data from the database: row deletes vs dropping a partition.
const ROWS_PER_DAY = 40_000_000, INDEXES = 3;
console.log(`daily expiry by DELETE: ${ROWS_PER_DAY.toLocaleString('en-US')} row deletions, ` +
  `${(ROWS_PER_DAY * INDEXES).toLocaleString('en-US')} index entries left for cleanup, ` +
  `WAL and replica traffic for each`);
console.log('daily expiry by DROP of yesterday-minus-30 partition: 1 metadata change');
```

```output
after 3 years, GB per tier: {"database":600,"object":6700,"archive":14600,"deleted":0}
monthly bill, all in the database: $2519
monthly bill, tiered:              $282
daily expiry by DELETE: 40,000,000 row deletions, 120,000,000 index entries left for cleanup, WAL and replica traffic for each
daily expiry by DROP of yesterday-minus-30 partition: 1 metadata change
```

After three years the tiered policy costs about a ninth as much each month, and the gap keeps widening because database storage grows linearly while the archive tier is cheap. (Database storage is usually also replicated two or three times and backed up, so the real difference is larger.) The second half is the operational lesson: expiring 40 million rows a day with `DELETE` generates 40 million row deletions, 120 million dead index entries for VACUUM to clean up and a flood of write-ahead log for replicas, every day; dropping a daily partition is a quick catalogue change. Partitioning by time is what makes retention cheap, which is why retention belongs in the data model and not in a cleanup script written later.

### Pitfalls to design around

- **Clocks and TTLs.** A TTL computed from an application server's clock that runs fast deletes data early; use the database's time or a trusted clock, and set TTLs with margin.
- **Derived copies outlive their source.** A cache, search index or data lake extract with no retention of its own quietly keeps data the policy says is gone. Every store in the inventory needs its own rule.
- **Archiving without verifying.** Dropping a partition before the archive copy is verified loses records you may be legally required to keep. Archive, verify counts and checksums, then drop.
- **Retention that ignores holds.** Automated deletion must check legal holds first, and record that it did.
- **Backups longer than the data.** If data is deleted after 90 days but backups are kept for a year, restoring a backup brings deleted data back. Align the periods or re-apply erasures after any restore.

> [!INTERVIEW] What interviewers listen for
> When an interviewer asks how long you keep the data, a strong answer names the classes, gives each a hot period and an archive period with a reason, says how expiry is enforced (time partitions, TTL, lifecycle rules), and mentions erasure requests, legal holds and backups in one sentence each. It shows you think about the system's third year, not only its first week.

```quiz
Q: A team stores 2 years of click events in one PostgreSQL table and runs `DELETE FROM clicks WHERE created_at < now() - interval '90 days'` nightly. The job takes hours, replicas fall behind and the table keeps growing on disk. What is the best fix?
- [ ] Run the DELETE more often in smaller batches and add an index on `created_at`
- [ ] Switch to soft deletes with a `deleted_at` column
- [x] Partition the table by day or month, archive each partition to object storage when it ages out, and drop it instead of deleting rows
- [ ] Increase the server's disk size
> Row-by-row deletion of tens of millions of rows creates dead tuples, index cleanup work and heavy write-ahead log traffic, which is why replicas lag and the table bloats. Batching softens the spikes but does the same total work. Time partitioning turns expiry into dropping a partition, a fast metadata operation, and makes archiving a whole-partition copy. Soft deletes keep everything and make the problem worse; a bigger disk only delays it.
```

## Worked design: a marketplace's orders and reviews

This puts every section together for one system. A marketplace lets buyers order from many sellers and review products.

**Entities and invariants.** Buyer, Seller, Product, Order (with OrderLines), Review. Invariants: an order has at least one line; a line's price is a snapshot at purchase; an order's total equals the sum of its lines; a buyer may review a product only after buying it, and at most once per product; a product's rating shown on its page may lag by a few seconds.

**Aggregates.** Order (with its lines) is one aggregate, changed in one transaction. Review is its own aggregate, keyed by `(product_id, buyer_id)` with a unique constraint, which enforces "at most once" in the database. "Only after buying" spans aggregates, so it is checked at write time against the buyer's order history (a read, then the insert), accepting that a refund afterwards does not remove the review.

**Access patterns and estimates.** Assume 20 million buyers, 2 million products, 500,000 orders and 200,000 reviews per day, with peaks of three times the average.

| Pattern | Peak rate (approx.) | Design |
|---|---|---|
| Place order | 500,000 / 86,400 × 3 ≈ 17/s | Insert order and lines in one transaction; outbox event |
| Buyer's order history, newest first | ≈ 300/s | Index `(buyer_id, created_at DESC)` |
| Seller's open orders | ≈ 200/s | Partial index `(seller_id, created_at) WHERE status IN ('paid', 'packed')` |
| Product page: rating and first 10 reviews | ≈ 20,000/s | `rating_sum`, `rating_count` on a product-stats row; reviews indexed `(product_id, created_at DESC)`; page cached for 60 s |
| Write a review | 200,000 / 86,400 × 3 ≈ 7/s | Insert review; increment stats in the same transaction |

Storage: orders at about 2 KB with lines ≈ 1 GB per day, ≈ 365 GB per year; reviews at about 1 KB ≈ 0.2 GB per day. This fits comfortably in a single primary relational database with read replicas for years, so the model stays **normalized**, with exactly two deliberate denormalizations: the product stats counter (read-heavy aggregate) and the snapshot fields on order lines (which are not really denormalization). Text search over reviews goes to a search index fed by change data capture.

**Lifecycle.** Orders live in the database for 2 years, partitioned by month, then move to Parquet in object storage until the legal minimum for invoices, then are deleted or anonymised. Reviews stay while the product is listed. On an erasure request, the buyer's profile is deleted, their orders are anonymised (buyer id replaced by a tombstone id, address removed) because invoices must be kept, and their reviews are either deleted or shown as "former customer", depending on the legal team's reading of the policy.

**What would change at 100 times the scale?** Orders would be partitioned by `buyer_id` (the dominant read), with a global index or a seller-keyed table for the seller's view; product stats counters would be split into several rows per popular product; and the review list per product would be served from a cache or a read model rather than the primary.

## Failure walkthroughs

### A new index is built on a busy table

An engineer runs `CREATE INDEX ON orders (seller_id)` on a 400 GB table at noon. PostgreSQL takes a lock that blocks inserts and updates on `orders` for the whole build. Checkout requests queue, connection pools fill, and the site goes down for forty minutes. Prevention: always use `CREATE INDEX CONCURRENTLY` on live tables, run schema changes through a reviewed migration process, and test the build time on a copy of production data first.

### A denormalized copy drifts

Author names are copied into posts and updated by a consumer of `AuthorRenamed` events. A bug in the consumer drops events for an hour. Afterwards, some posts show old names indefinitely, because nothing re-checks them. Detection and repair: a periodic **reconciliation job** that compares copies with the source (sampled, or by a checksum per author) and re-emits fixes; and consumers that apply events with a version guard, so replaying the hour of events after the bug fix is safe.

### A hot partition appears

Orders are partitioned by `seller_id`. A single seller runs a flash sale and receives 40% of all orders for two hours. Their partition saturates while the others idle; checkout latency for that seller climbs into seconds. Short-term: throttle or queue that seller's writes. Longer-term: choose a key that spreads writes (`order_id` for writes, with a seller index for reads), or split hot sellers' keys with a suffix. See [[d4-hot-partitions]].

### An erasure misses a store

A new analytics pipeline copies user events into a data lake, but nobody adds it to the personal-data inventory. Erasure requests delete from every *known* store. An audit finds erased users in the lake. Prevention: classify datasets at creation (schema tags for personal fields), make adding a new store to the inventory part of launching it, and run the verifier against every registered store after each erasure.

### Retention deletes data under legal hold

A nightly job drops monthly partitions older than two years. Legal had placed a hold on one customer's records for a dispute, but the hold lived in a spreadsheet. The partition containing those records is dropped. Prevention: holds stored in a system the retention job reads before deleting, partitions archived and verified before they are dropped, and alerts when a drop is skipped because of a hold.

## In real systems

- **Relational first.** Most products start with a normalized PostgreSQL or MySQL schema, add indexes per access pattern, partition time-series tables and add read replicas, and move hot read paths to caches or read models as they grow.
- **DynamoDB and single-table design.** Teams with stable, high-volume access patterns model one table per service around partition and sort keys, with a handful of global secondary indexes, accepting that new patterns may need data migrations.
- **Cassandra and query-per-table.** Wide-column users design one table per query and write each record to several tables, often with day or month buckets in partition keys to bound partition size.
- **Document databases.** MongoDB users embed bounded child data (order lines in orders) and reference unbounded or shared data (products, customers).
- **Event-sourced systems** store an append-only log of facts and build every read model from it, which makes denormalized views rebuildable by replay ([[d5-event-sourcing]]).
- **Lifecycle tooling.** S3 lifecycle rules and Object Lock, Elasticsearch index lifecycle management, Kafka retention and compaction, and data catalogs that tag personal data to drive erasure.

## Trade-offs and alternatives

| Decision | Option | Read latency | Write cost | Consistency | Complexity | Choose this when... |
|---|---|---|---|---|---|---|
| Schema style | Normalized relational | Joins; good with indexes | Lowest | Strong, one copy | Low | Queries evolving, moderate scale |
| | Access-pattern-first (key-value, wide-column) | One partition read | Writes to several tables or indexes | Copies may lag | Higher; hard to add new patterns | Known patterns, very large scale |
| Shared fact | Reference (join or lookup) | Extra lookup | One write per change | Always current | Low | Facts that change and must be current |
| | Denormalized copy | No lookup | Fan-out on change | Briefly stale | Sync pipeline to run | Read-heavy, rarely changing facts |
| | Snapshot | No lookup | None after creation | Deliberately historical | Low | Values tied to a past event |
| Index | Local | Scatter-gather | Same partition | Consistent | Low | Few partitions or queries that include the partition key |
| | Global | One index partition | Cross-partition, async | Eventually consistent | Medium | Selective lookups at scale |
| Expiry | Row delete | n/a | High, plus cleanup | n/a | Low to start | Small tables, irregular deletes |
| | Partition drop or TTL | n/a | Near zero | n/a | Requires time-based layout | Time-series and high-volume data |

## Common mistakes

**Starting from tables instead of patterns.** A schema designed without the queries in hand ends up needing scans or cross-partition joins for the most important screen. Fix: write the access-pattern table first.

**Copying data without a sync plan.** A denormalized field with no owner and no update path drifts. Fix: for every copy, state how it is updated and how stale it may be.

**Treating snapshots as copies to sync.** Updating old invoices when a product is renamed. Fix: recognise historical facts and never update them.

**Indexing everything.** Each index slows every write and grows storage and replication traffic. Fix: index for measured patterns, prefer composite and partial indexes, drop unused ones.

**Global indexes on low-cardinality columns.** All entries for a popular value land on one partition. Fix: partial indexes, separate tables of the interesting rows, or a search engine.

**Unbounded partitions and documents.** A partition per device or an array of every comment inside a post grows forever. Fix: time buckets in keys and references instead of unbounded embedding.

**Retention as an afterthought.** Tables with no time partitioning, deleted by giant `DELETE` jobs years later. Fix: decide retention per data class at design time and partition accordingly.

**Erasure that stops at the database.** Search indexes, caches, data lakes and backups keep the data. Fix: a personal-data inventory, fan-out erasure with verification, crypto-shredding or aligned backup retention.

## Interview perspective

In system design interviews, the data model is usually the step after requirements and estimates: "what does the schema look like?" A strong candidate turns it into a conversation about entities and queries rather than a list of columns.

**Questions to expect, and what a strong answer covers:**

- *"Design the data model for X."* Entities and relationships (a quick ER sketch), two to four invariants and how each is enforced, the access-pattern table with rates, then keys and indexes per pattern, and the store choice justified by those patterns.
- *"SQL or NoSQL here?"* Answer from the access patterns and scale: a normalized relational model unless a specific pattern or scale argues otherwise ([[d5-sql-vs-nosql]]).
- *"How do you show the like count / author name without a join on every read?"* Denormalized counters or copies, how they are updated, how stale they may be, and how hot counters are split.
- *"What is your partition key?"* The dominant pattern, cardinality, hot-key risk, bounded partition size; what the other patterns use instead.
- *"How long do you keep the data, and how do you delete a user?"* Retention per class with tiering and time partitions; erasure fan-out, backups and legal holds.

**Follow-ups interviewers push on:** what happens when a new query arrives that the keys do not support (secondary index, second table, or migration); how a secondary index affects write throughput; how to migrate a schema without downtime ([[c7-schema-migrations]]); what the consistency of a global index is; how to handle a celebrity key.

**Signals of a strong answer:** numbers next to each access pattern; naming invariants and where they are enforced; distinguishing snapshot from denormalized copy; explicit staleness for every copy; a retention sentence.

**Mistakes that cost candidates:** listing columns without queries; picking a NoSQL store "for scale" with no key design; partition keys with low cardinality or obvious hot spots; ignoring deletes and data growth entirely.

## Practice

### Easy: find the anomalies

A table `enrolments(student_id, student_name, course_id, course_title, teacher_email, grade)` holds one row per student per course. Name one update, one insertion and one deletion anomaly, and propose a normalized design.

> [!HINT] Hint
> For each column, ask which key it is really a fact about: the student, the course, or the enrolment.

**Solution.** `student_name` depends on `student_id`, and `course_title` and `teacher_email` depend on `course_id`, not on the whole `(student_id, course_id)` key. **Update anomaly**: changing a course's teacher means updating every enrolment row for that course; missing one leaves two teachers. **Insertion anomaly**: a new course with no students cannot be recorded. **Deletion anomaly**: removing the last student from a course loses the course's title and teacher. Normalized: `students(student_id, name)`, `courses(course_id, title, teacher_email)` (or a `teachers` table if teachers have more facts), and `enrolments(student_id, course_id, grade)` with a composite primary key and foreign keys to both.

### Medium: key design for a messaging app

A messaging app must support: (1) the latest 50 messages in a conversation, scrolling back further; (2) a user's conversation list ordered by latest activity; (3) unread counts per conversation per user. Peak load is 200,000 messages per second. Design partition and sort keys for a wide-column store and estimate the size of one conversation partition per year for an active group chat with 2,000 messages per day of 300 bytes.

> [!HINT] Hint
> Each pattern gets its own table keyed for it. Check that no partition grows without bound.

**Solution.** **Messages**: partition key `(conversation_id, month)`, clustering key `message_id` as a time-ordered id, descending; pattern 1 reads the newest month's partition from the top and steps to earlier months to scroll back. **Conversation list**: partition key `user_id`, clustering key `last_activity` descending (rows are moved when activity changes, or a sort happens on a small set in the application); pattern 2 is one partition read. **Unread counts**: partition key `user_id`, clustering key `conversation_id`, with a counter or a "last read message id" per conversation; the unread count is computed from the last-read id and the latest message id. Size: 2,000 × 300 bytes × 365 ≈ **219 MB per year** for one busy conversation, too large for a single comfortable partition in many wide-column stores, which is why the key includes the month (about 18 MB per partition). At 200,000 messages per second the write load spreads across millions of conversation partitions, so no single node is hot unless one conversation is enormous (a channel with millions of members, which then needs its own treatment).

### Hard: retention and erasure for a fitness app

A fitness app stores users' GPS workout tracks (1 MB each, 5 million new tracks per day), heart-rate samples, profile data and payment records. Requirements: tracks are viewed often in the first month and rarely afterwards but users expect to see their history forever while their account exists; payment records must be kept for 7 years; users can delete their account and expect their personal data gone within 30 days; monthly storage cost must be predictable. Design the retention policy, storage layout and erasure process, with a storage estimate for the first year.

> [!HINT] Hint
> Separate data classes, decide tiers per class, and think about how a deletion can reach tracks stored as objects in cheap archive storage, and payment records that must be kept.

**Solution.**

- **Classes and tiers.** Tracks: the newest 30 days in a hot object storage class with metadata in the database; then automatically transitioned to an infrequent-access class (still retrievable in milliseconds, which matters because users expect history on demand); not moved to deep archive, whose retrieval takes hours. Heart-rate samples: raw for 90 days in a time-partitioned table, then downsampled to per-minute aggregates kept while the account exists. Profile: live while the account exists. Payment records: in the database for 2 years, then archived write-once until 7 years, then deleted.
- **Storage estimate (tracks).** 5 million × 1 MB = **5 TB per day**, about **1.8 PB in the first year**. At that size the object storage class is the dominant cost decision, so lifecycle rules (by object age) are essential, and compression of tracks (GPS data compresses well) is worth measuring.
- **Layout for erasure.** Store tracks under a per-user prefix (`tracks/{user_id}/{track_id}`) so deleting a user is a prefix deletion, not a search. Encrypt each user's tracks and profile with a per-user key, so that copies in backups and replicas become unreadable when the key is destroyed.
- **Erasure process.** An `AccountDeletionRequested` event starts a workflow that deletes the profile, deletes the user's track prefix and heart-rate rows, removes them from caches and search, destroys the per-user key, and **anonymises** payment records (replacing the user reference with a tombstone id) rather than deleting them, because the 7-year legal requirement is an exception to erasure that the privacy notice should state. Each step is idempotent and recorded; a verifier checks every store; the workflow alerts if it nears the 30-day commitment.
- **Holds.** The retention and erasure jobs check a legal-hold table before deleting anything and record skipped deletions for review.

## Quick revision {#quick-revision}

- Model in order: **entities and invariants → access patterns → stores → keys → indexes and copies → lifecycle**; revisit when patterns change.
- **Entity** = identity that persists; **value** = defined by its content. Prefer **surrogate keys**, with unique constraints on business keys. UUIDv7/Snowflake ids are time-ordered and distributed.
- Relationships: cardinality and optionality; many-to-many junctions are often entities. **Snapshot** historical values (price at sale, shipping address); a snapshot is not denormalization.
- Enforce **invariants** as close to the data as possible: NOT NULL, UNIQUE, CHECK, FK, exclusion constraints; multi-row rules in one owning **aggregate** changed in one transaction. Aggregates are the natural unit to partition by.
- **Access-pattern table**: pattern, read/write, peak rate, latency, consistency. Relational stores can query anything; partitioned stores answer fast only with the **partition key** (+ sort key range). No single key serves every pattern.
- Good partition keys: high cardinality, even load, bounded size (add time buckets); beware hot keys.
- **Normalization** removes update, insertion and deletion anomalies (1NF/2NF/3NF). **Denormalization** (copies, counters, embedding, read models, CQRS) moves cost from reads to writes; every copy needs an update mechanism and a staleness budget.
- **Secondary indexes**: insert = 1 + k writes; full indexed update = 1 + 2k; multiplied by WAL and replicas. Use composite, covering, partial and expression indexes deliberately; drop unused ones; build with `CONCURRENTLY`.
- **Local index**: write on one partition, reads scatter-gather. **Global index**: read one partition, writes cross partitions and are usually async (DynamoDB GSIs are eventually consistent). Avoid global indexes on low-cardinality columns.
- **Lifecycle**: hot → warm → cold → verified deletion. Archive to open columnar formats (Parquet), immutable, verified before dropping the source.
- Deletion: soft delete is not erasure; tombstones and VACUUM; anonymisation vs pseudonymisation.
- **Compliance**: GDPR storage limitation and right to erasure (answer within one month, with exceptions); erasure must reach every copy; backups via short retention or **crypto-shredding**; **legal holds** override deletion.
- **Retention policy** per data class with an owner and a reason; enforce with time partitions, TTLs (not always instant), object lifecycle rules, Kafka/ILM retention, separate backup retention.

## Key takeaways {#key-takeaways}

- A data model is decided by its queries and its rules, not by the shape of the data alone: list entities, invariants and access patterns before choosing tables or databases.
- Keep the source of truth normalized and enforce invariants as close to the data as possible; aggregates define what changes together and what can live on one partition.
- In partitioned stores, the key design is the query design: pick keys that group what a pattern reads and spread load evenly, and add an index or a second table for each other important pattern.
- Denormalize deliberately for hot reads, with a named update mechanism and a staleness budget for every copy, and recognise snapshots, which must never be updated.
- Every index is a tax on every write; local and global indexes trade read fan-out against write fan-out and consistency.
- Plan the whole lifecycle at design time: time-partition growing data, tier it by age, and make deletion, erasure, backups and legal holds part of the model.
