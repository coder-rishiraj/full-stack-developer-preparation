---
summary: Design a stock exchange that accepts buy and sell orders, matches them fairly in microseconds, never loses or reorders an acknowledged order, and streams every change to thousands of subscribers. The lesson covers requirements, estimates, API, data model and architecture, then goes deep on the order book and price-time priority, deterministic matching with a sequencer and replicated journal, and market data fan-out with durability and audit, with runnable simulations.
difficulty: advanced
minutes: 110
objectives:
  - Gather requirements for an exchange and estimate order rates, peak bursts, journal storage and market data bandwidth from stated assumptions
  - Implement a limit order book with price-time priority and explain how limit, market, IOC and cancel orders change it
  - Design a deterministic matching engine around a single sequencer, an append-only journal and replicas that replay it, and explain why that gives both speed and fault tolerance
  - Design market data distribution with sequence numbers, gap detection, snapshots and retransmission, plus the durability and audit trail regulators expect
  - Walk through failures of each component and present the design in a 45-minute interview
---

## Introduction

A **stock exchange** is a marketplace where buyers and sellers of shares meet. A pension fund wants to buy 10,000 shares of a company at no more than 101.00 each; a trader somewhere wants to sell 3,000 at 100.95. The exchange's job is to find such pairs, agree a price, record the trade, and tell the whole market what happened. The New York Stock Exchange, Nasdaq, the London Stock Exchange and futures venues such as CME all do this, and so do cryptocurrency exchanges, sports-betting exchanges and the internal "crossing engines" of large brokers.

What makes the problem distinctive is that **fairness is a correctness property**. In most systems, if two requests arrive close together and are processed in either order, nobody minds. In an exchange, the order in which two buy orders are processed decides who gets the shares and who does not, and participants will sue, complain to the regulator or leave if that order is not exactly the order of arrival. On top of fairness come speed (professional traders compare venues on microseconds), and a ledger-like durability requirement: an acknowledged order or trade can never disappear, because real money settles against it two days later.

An everyday picture: a farmers' market auctioneer with two clipboards. One clipboard lists everyone who wants to buy apples, best price at the top; the other lists sellers, cheapest at the top. When a new buyer shouts a price at least as high as the top seller's, the auctioneer pairs them, crosses out the filled lines, and announces the deal through a megaphone. If two buyers offer the same price, whoever wrote their name down first goes first. Those clipboards are the first nested concept, the **order book and price-time priority**. A single auctioneer working through a queue of requests one at a time is the second, **deterministic matching and sequencing**. The megaphone, and the notebook where every announcement is copied for later inspection, is the third, **market data fan-out, durability and audit**. The analogy stops working at scale: a real exchange handles hundreds of thousands of messages per second, must survive the auctioneer's machine failing mid-sentence, and its megaphone must reach thousands of listeners in the same microsecond.

## Before you start

- [[d10-digital-wallet]] and [[d10-payments]] explain ledgers and money correctness; an exchange produces trades that feed a similar settlement ledger.
- [[d4-total-partial-order]] and [[d4-logical-clocks]] explain why a system needs one agreed order of events, which is the heart of matching.
- [[d4-leader-follower]], [[d4-replication]] and [[d4-raft]] explain how a primary and its replicas agree on a log.
- [[d4-split-brain-fencing]] explains how to stop two primaries from both acting, which matters during engine failover.
- [[d5-event-sourcing]] explains storing state as a log of events and rebuilding it by replay, which is exactly how a matching engine recovers.
- [[d5-queue-vs-pubsub]] and [[d6-websockets]] cover the delivery models used for market data.

## Requirements

### Functional requirements

1. **Order entry**: members (brokers and trading firms) submit **limit orders** (buy or sell a quantity at a given price or better) and **market orders** (buy or sell immediately at the best available prices).
2. **Cancel and modify** resting orders.
3. **Matching**: match buy and sell orders for each instrument (a **symbol**, such as `ACME`) by **price-time priority**: better price first, then earlier arrival.
4. **Execution reports**: tell both sides of each trade what was filled, at what price and quantity, and tell senders when orders are accepted, rejected, cancelled or expire.
5. **Market data**: publish every change to the book and every trade to subscribers, both as a full-depth feed and as a top-of-book summary.
6. **Pre-trade risk checks**: reject orders that break member limits (maximum order size, maximum exposure, price far from the market).
7. **Trading sessions and controls**: opening and closing auctions, trading halts and price bands that pause a symbol after violent moves.
8. **Post-trade**: hand each trade to clearing and settlement, and keep a complete audit trail for regulators.

Out of scope unless asked: clearing and settlement themselves (done by a clearing house), member onboarding, fee billing, the brokers' own apps.

### Non-functional requirements

| Requirement | Target | Why |
|---|---|---|
| Fairness | Orders for a symbol are processed strictly in the order the exchange received them; identical inputs give identical outcomes | Who trades first is worth money; regulators require fair access |
| Latency | Order-in to acknowledgement in tens of microseconds at the median, with a tight tail | Venues compete on speed and, more importantly, on predictability |
| Durability | No acknowledged order, cancel or trade is ever lost; recovery point objective (RPO) of zero | Trades settle with real money |
| Availability | Trading hours are short and fixed; an outage during them is front-page news; failover within seconds | Halting a market blocks investors and draws regulatory scrutiny |
| Throughput | Hundreds of thousands of messages per second at the open and close, with short bursts much higher | Activity clusters at session boundaries and news events |
| Auditability | Every event timestamped and retained for years, reconstructable to the microsecond | Market-abuse investigations and regulatory reporting |

Notice that the classic scale numbers (users, requests) are smaller than at a social network: an exchange may have a few hundred members. The hard part is **ordering, latency and determinism**, not horizontal scale.

## Scale estimates

Assumptions (round numbers for a large equities venue; real figures vary by venue and year, so treat them as illustrative):

- 5,000 listed symbols.
- 2 billion order messages per day (new orders, cancels and modifies). Most orders never trade; professional market makers cancel and replace constantly, so a cancel-to-trade ratio well above 10 is normal.
- One trading session of 6.5 hours = 23,400 seconds.
- Peaks at the open, at the close and on news are 10x the average.
- 1 trade per 20 order messages.
- An order message is about 100 bytes in the journal; a binary market data update is about 40 bytes.

**Order rate.** 2 × 10⁹ / 23,400 ≈ **85,500 messages per second** on average, **about 855,000 per second** at peak.

**Trades.** 2 × 10⁹ / 20 = **100 million trades per day**, about 4,300 per second on average.

**Journal storage.** 2 × 10⁹ × 100 B = **200 GB per day** of input messages, plus about 100 × 10⁶ × 200 B = 20 GB of trade records. Over 250 trading days that is about **55 TB per year** before replication. Regulators expect records for years (five to seven is common, depending on jurisdiction), so the archive grows into hundreds of terabytes, kept on cheap storage after the trading day.

**Market data bandwidth.** Nearly every order message changes the book, so the full-depth feed carries about 855,000 updates per second at peak × 40 B ≈ 34 MB/s ≈ **275 Mbit/s** per copy. If the exchange sent one TCP copy to each of 1,000 subscribers, that would be 275 Gbit/s of egress at the open. This is why exchanges publish with **UDP multicast** inside co-location data centres (one copy on the wire, replicated by switches) and use TCP and aggregated feeds only for distant or slower consumers.

**Matching capacity.** If processing one order takes about 1 microsecond on one CPU core, one thread handles about 1 million orders per second. The whole market's peak would fit on one core, but one hot symbol plus everything else would not leave headroom, and a single core is a single point of failure. So the engine is **partitioned by symbol** across a handful of matching engine instances, each single-threaded, each owning a disjoint set of symbols.

**Memory.** 5,000 symbols × 10,000 resting orders × 100 bytes = **5 GB**. The whole book fits in RAM on one machine, which is why matching engines keep state entirely in memory and use the journal, not a database, for durability.

These numbers drive the design: the book is small enough for memory; the order rate is high enough that a database round trip per order is out of the question; the data fan-out is large enough that multicast is necessary.

## API

Members connect over long-lived sessions rather than HTTP requests. The industry standard is the **Financial Information eXchange (FIX)** protocol, a tag-value text format; many venues also offer a compact binary protocol for speed. Logically the messages look like this:

```http
NewOrder
  clientOrderId: "c-20240603-000417"     # unique per member session; makes retries safe
  symbol: "ACME"
  side: BUY
  type: LIMIT                           # LIMIT | MARKET
  timeInForce: DAY                      # DAY | IOC | FOK | GTC
  price: 10075                          # integer ticks: 100.75 with a 0.01 tick
  quantity: 250

ExecutionReport (exchange → member)
  clientOrderId: "c-20240603-000417"
  orderId: 88123311                     # exchange-assigned
  execType: TRADE                       # NEW | TRADE | CANCELED | REJECTED | EXPIRED
  lastQty: 200, lastPrice: 10050
  leavesQty: 50, cumQty: 200
  sequence: 4471983                     # session sequence for gap detection
```

```http
CancelOrder   { clientOrderId, origClientOrderId, symbol, side }
ReplaceOrder  { clientOrderId, origClientOrderId, newPrice, newQuantity }
MarketData    (multicast, one-way) { seq, symbol, type: ADD | EXECUTE | DELETE | TRADE, ... }
Snapshot      (TCP request/response) { symbol } → full book as of sequence N
```

Four details matter. Prices are **integers in ticks** (the minimum price increment), never floating point, because 0.1 + 0.2 is not 0.3 in binary floating point and an exchange compares prices for equality constantly. Every message carries a **session sequence number**, so either side can detect a lost message and ask for it again. The member's `clientOrderId` makes a resent order recognisable, so a member who loses its connection and resends does not create a duplicate. And market data is a separate, one-way channel: subscribers do not send anything on it, which is what lets it scale through multicast.

## Data model

| Structure | Where it lives | Main fields | Notes |
|---|---|---|---|
| Order book | Matching engine memory | per symbol: bid levels and ask levels, each a FIFO of resting orders | Rebuilt from the journal on restart |
| Order | Memory and journal | orderId, member, clientOrderId, symbol, side, price, remaining qty, sequence | `sequence` is the time priority |
| Journal | Local disk on primary and replicas, then archive | seq, receive timestamp, raw input message | Append-only; the source of truth |
| Trade | Journal output, trade store | tradeId, symbol, price, qty, buy orderId, sell orderId, aggressor side, seq | Sent to clearing |
| Risk limits | Risk service memory, config database | member, max order size, max notional, credit used | Checked before sequencing |
| Reference data | Config database | symbol, tick size, lot size, price bands, session schedule, halted flag | Loaded at start of day |
| Audit store | Columnar or object storage | every input, output and market data message with timestamps | Retained for years |

The striking thing is what is missing: there is no relational database on the order path. The **journal** (a sequential log of inputs) plus in-memory state is the database. This is [[d5-event-sourcing]] in its purest form.

## High-level design

```mermaid title="Exchange: gateways, risk, sequencer, matching engines, journal and market data"
flowchart LR
  M["Members (FIX / binary sessions)"] --> GW["Order gateways"]
  GW --> RK["Pre-trade risk checks"]
  RK --> SEQ["Sequencer: assigns global sequence numbers"]
  SEQ --> J[("Replicated journal")]
  SEQ --> ME1["Matching engine: symbols A-L"]
  SEQ --> ME2["Matching engine: symbols M-Z"]
  ME1 --> OUT["Output events: acks, fills, book changes"]
  ME2 --> OUT
  OUT --> GW
  OUT --> MD["Market data publisher"]
  MD --> MC["Multicast feed A and B"]
  MD --> SNAP["Snapshot and retransmit servers"]
  OUT --> PT["Post-trade: clearing, trade store"]
  J --> AUD[("Audit archive")]
  J --> R["Replica engines replaying the journal"]
```

Notice the single funnel through the sequencer: every input, from every gateway, gets one number before any matching happens. Everything to the right of the sequencer is deterministic and can be replayed from the journal.

### Why each component exists

- **Order gateways** terminate member sessions, authenticate, validate message format, enforce per-session throttles and translate FIX into the internal binary format. They are stateless apart from the session's sequence numbers, so there are many of them and members connect to more than one.
- **Pre-trade risk checks** stop "fat finger" errors and runaway algorithms before they reach the book: an order for 10 million shares when the member's limit is 100,000 is rejected here. They sit before sequencing so a rejected order never enters the journal as a live order. Brokers must run their own such checks too (in the US, the SEC Market Access Rule, 15c3-5).
- **The sequencer** stamps every accepted input with the next number in one total order and writes it to the journal. It is the one place where "who came first" is decided.
- **The journal** is an append-only log of sequenced inputs, replicated to standby machines before the input counts as accepted.
- **Matching engines** hold the order books in memory, each single-threaded over its symbols, and turn each input into output events (acknowledgements, fills, book changes).
- **Replica engines** read the same journal and run the same code, so they hold identical books and can take over.
- **The market data publisher** turns output events into the public feed with its own sequence numbers and sends it over redundant multicast lines; **snapshot and retransmit servers** help subscribers who miss packets or join late.
- **Post-trade** forwards trades to the clearing house and stores them; it is not latency-critical and runs asynchronously from a durable log.

The order path, step by step:

```mermaid title="Life of one order, from member to fill and market data"
sequenceDiagram
  participant Mem as Member
  participant G as Gateway
  participant R as Risk
  participant S as Sequencer
  participant J as Journal replicas
  participant E as Matching engine
  participant D as Market data
  Mem->>G: NewOrder buy 250 ACME @100.75
  G->>R: validated order
  R->>S: passes limits
  S->>J: append seq 4471983
  J-->>S: replicated on standby
  S->>E: seq 4471983
  E->>E: match against asks, update book
  E-->>G: ExecutionReport NEW, TRADE 200@100.50, TRADE 50@100.50
  G-->>Mem: execution reports
  E-->>D: book changes and trades
```

The acknowledgement goes out only after the journal entry is safely on a second machine. That one rule is what makes the matching engine's in-memory state safe to lose.

## Order Book & Price-Time Priority {#d10-exchange-order-book}

An **order book** is the list of all orders for one instrument that have not yet traded and are still waiting. It has two sides. The **bid** side holds buy orders, sorted from the highest price down: the buyer willing to pay the most is first in line. The **ask** side (also called the offer side) holds sell orders, sorted from the lowest price up: the cheapest seller is first. The best bid and best ask together are the **top of book**; the gap between them is the **spread**. If the best bid is 100.00 and the best ask is 100.50, the spread is 0.50 and no trade happens until someone is willing to cross it.

### Price levels and queues

Within one side, orders at the same price form a **price level**. Each level is a first-in, first-out (FIFO) queue: the order that arrived first sits at the front. That gives the matching rule called **price-time priority**:

1. **Price first.** A buy order at 100.75 is ahead of every buy at 100.70, regardless of when either arrived. A better price always wins.
2. **Time second.** Among orders at the same price, the earlier one fills first.

"Earlier" means earlier in the exchange's sequence, not by the member's clock. This is why the sequencer in the next section matters so much: time priority is only as fair as the ordering of inputs.

A new order that can trade immediately is called the **aggressor** or **taker**; the resting order it trades with is the **maker**. Trades happen at the **resting order's price**. If the best ask is 100.50 and a buyer arrives willing to pay 100.75, the trade prints at 100.50: the buyer gets **price improvement**, and the seller, who said 100.50 was acceptable, gets exactly what they asked for. Many venues charge takers a fee and pay makers a rebate, because resting orders provide the liquidity that makes the market useful.

### Order types

| Type | Behaviour | What happens to the unfilled part |
|---|---|---|
| Limit, day | Trade at the stated price or better | Rests on the book until filled, cancelled or the session ends |
| Market | Trade immediately at whatever prices are on the book | Cancelled; usually protected by a price collar so it cannot sweep to absurd prices |
| Immediate or cancel (IOC) | Limit order that trades what it can right now | Cancelled immediately |
| Fill or kill (FOK) | Trade the whole quantity right now or nothing | The whole order is cancelled if it cannot fill completely |
| Good till cancelled (GTC) | Limit order that survives across sessions | Rests until filled or cancelled |
| Stop | Becomes a market or limit order when a trigger price trades | Held outside the visible book until triggered |
| Iceberg | Shows only a small "display" quantity; refills it from a hidden reserve | Each refill gets a new time priority at the back of the level |

Interviewers rarely want all of these, but they do ask how a market order behaves when the book is thin, and the honest answer is that a raw market order on an empty book is dangerous, so real venues cap it with price bands.

### Hands-on: a price-time order book

This simulation keeps each side as a sorted list of price levels, each with a FIFO queue. Prices are integer cents. The market order sells into the bid side and discards its unfilled remainder.

```js title="book.js"
// A limit order book with price-time priority, integer prices in cents.
class OrderBook {
  constructor() { this.bids = []; this.asks = []; this.nextTrade = 1; }
  // Each side is a list of price levels; each level is a FIFO queue.
  level(side, price) {
    const levels = side === 'buy' ? this.bids : this.asks;
    let lv = levels.find(l => l.price === price);
    if (!lv) {
      lv = { price, queue: [] };
      levels.push(lv);
      // Best price first: highest bid, lowest ask.
      levels.sort((a, b) => side === 'buy' ? b.price - a.price : a.price - b.price);
    }
    return lv;
  }
  submit(o) {
    const trades = [];
    const opp = o.side === 'buy' ? this.asks : this.bids;
    const crosses = p => o.side === 'buy' ? p <= o.price : p >= o.price;
    while (o.qty > 0 && opp.length && crosses(opp[0].price)) {
      const lv = opp[0];
      const resting = lv.queue[0];
      const q = Math.min(o.qty, resting.qty);
      trades.push(`T${this.nextTrade++} ${q}@${lv.price} ` +
        `taker=${o.id} maker=${resting.id}`);
      o.qty -= q; resting.qty -= q;
      if (resting.qty === 0) lv.queue.shift();
      if (lv.queue.length === 0) opp.shift();
    }
    if (o.qty > 0 && o.type === 'limit') this.level(o.side, o.price).queue.push(o);
    return trades;
  }
  cancel(id) {
    for (const levels of [this.bids, this.asks]) {
      for (const lv of levels) {
        const i = lv.queue.findIndex(r => r.id === id);
        if (i >= 0) {
          lv.queue.splice(i, 1);
          if (!lv.queue.length) levels.splice(levels.indexOf(lv), 1);
          return true;
        }
      }
    }
    return false;
  }
  show() {
    const fmt = lvs => lvs.map(l =>
      `${l.price}:[${l.queue.map(r => `${r.id}x${r.qty}`).join(' ')}]`).join('  ');
    console.log(`  bids ${fmt(this.bids) || '-'}`);
    console.log(`  asks ${fmt(this.asks) || '-'}`);
  }
}

const book = new OrderBook();
const orders = [
  { id: 'A', side: 'sell', type: 'limit', price: 10100, qty: 300 },
  { id: 'B', side: 'sell', type: 'limit', price: 10050, qty: 200 },
  { id: 'C', side: 'sell', type: 'limit', price: 10050, qty: 100 },
  { id: 'D', side: 'buy',  type: 'limit', price: 10000, qty: 500 },
  { id: 'E', side: 'buy',  type: 'limit', price: 10075, qty: 250 },
  { id: 'F', side: 'sell', type: 'market', price: 0,    qty: 600 },
];
for (const o of orders) {
  const desc = `${o.id} ${o.side} ${o.qty}` +
    (o.type === 'limit' ? ` @${o.price}` : ' market');
  console.log(desc);
  for (const t of book.submit({ ...o })) console.log('  ' + t);
  book.show();
}
console.log('cancel C ->', book.cancel('C'));
book.show();
```

```output
A sell 300 @10100
  bids -
  asks 10100:[Ax300]
B sell 200 @10050
  bids -
  asks 10050:[Bx200]  10100:[Ax300]
C sell 100 @10050
  bids -
  asks 10050:[Bx200 Cx100]  10100:[Ax300]
D buy 500 @10000
  bids 10000:[Dx500]
  asks 10050:[Bx200 Cx100]  10100:[Ax300]
E buy 250 @10075
  T1 200@10050 taker=E maker=B
  T2 50@10050 taker=E maker=C
  bids 10000:[Dx500]
  asks 10050:[Cx50]  10100:[Ax300]
F sell 600 market
  T3 500@10000 taker=F maker=D
  bids -
  asks 10050:[Cx50]  10100:[Ax300]
cancel C -> true
  bids -
  asks 10100:[Ax300]
```

Walk through it. B and C both sell at 100.50, and B arrived first, so B is ahead in the queue. Buyer E is willing to pay up to 100.75; the best ask is 100.50, so E crosses. E fills all 200 of B before touching C, then takes 50 from C, and both trades print at **100.50**, the resting price, not E's limit of 100.75. E's order is fully filled, so nothing rests. Then market seller F wants 600 but only 500 are bid (D at 100.00). F fills 500 and the other 100 are discarded, which is the market-order rule from the table; on a real venue a price collar would also stop F from selling far below the last trade. Finally, cancelling C removes its last 50 shares and empties the 100.50 level.

### Data structures in a real engine

The list-and-sort approach above is fine for a demo, but a real engine processes each message in about a microsecond, so every operation must be close to constant time:

- **Best price** must be found in O(1). Engines keep a pointer to the best level, and either a balanced tree or skip list of active levels (O(log L) for a new level), or, when prices fall in a narrow band, a plain array indexed by tick offset from a reference price.
- **Add at a level** is an append to a doubly linked list: O(1).
- **Cancel by order id** must not scan: a hash map from order id to its list node makes cancel O(1). Since most messages are cancels, this matters more than matching speed.
- **Memory** is preallocated in pools so the hot path never asks the garbage collector or the operating system for memory. Java engines (and there are famous ones) take great care to allocate nothing per message.

### Alternatives to price-time

Price-time is the default for equities, but not the only rule. Some futures markets use **pro-rata** matching: at the best price, an incoming order is split among resting orders in proportion to their size, sometimes with a priority allocation for the first order that set the price. Pro-rata rewards size over speed, which changes trader behaviour (people post oversized orders). Some venues run periodic **call auctions**, especially at the open and close: orders collect for a period, then the exchange picks the one price that maximises matched volume and trades everyone at it. Auctions reduce the advantage of being microseconds faster.

| Rule | Rewards | Typical use | Drawback |
|---|---|---|---|
| Price-time (FIFO) | Speed and early commitment | Equities, most crypto exchanges | Speed race; queue position becomes valuable |
| Pro-rata | Size | Some interest-rate futures | Encourages oversized orders that may be cancelled |
| Call auction | Being in by the deadline | Open, close, reopening after halts | Not continuous; price discovered only at intervals |

## Deterministic Matching & Sequencing {#d10-exchange-matching}

**Deterministic matching** means that the matching engine's output depends only on its input sequence: give it the same inputs in the same order and it produces exactly the same trades, the same book and the same messages, every time, on any machine. **Sequencing** is the act of putting all inputs into that one agreed order before the engine sees them. Together they solve the two hardest requirements at once: fairness (one clear answer to "who was first") and fault tolerance (a standby can rebuild the exact state by replaying the same sequence).

### Why one thread per book

The natural instinct for a high-throughput service is to add threads. For a matching engine that is the wrong instinct. Two threads matching orders for the same symbol would need locks around the book; locks add latency and jitter, and worse, the outcome would depend on which thread grabbed the lock first, which is decided by the operating system scheduler. That is non-determinism: replaying the same inputs might give different fills.

So each book is owned by exactly **one thread** that processes messages one after another, with no locks. A single core doing nothing but in-memory work on hot caches is astonishingly fast: well-tuned engines process on the order of a million messages per second per core. LMAX, a London exchange, published its architecture around 2010-2011 to show that a single-threaded business-logic processor fed by a ring buffer (the "Disruptor") could handle millions of orders per second; that design influenced a generation of trading systems. Throughput beyond one core comes from **partitioning by symbol**: symbols A-L on one engine, M-Z on another. Orders for different symbols never interact, so there is nothing to coordinate between partitions.

### The sequencer

Members connect to many gateways, and messages from different gateways reach the engine over different network paths. Without a single point of ordering, two orders arriving within a microsecond could be seen in one order by the primary engine and the opposite order by its replica, and the two would diverge. The **sequencer** fixes this by being the one component that assigns a monotonically increasing number to every input. From then on, the sequence number *is* time: time priority in the book is sequence order, and replay uses sequence order.

The sequencer itself must be very simple and very fast, because every message passes through it. In some designs it is a separate process; in others it is the input stage of the primary matching engine itself. Either way it writes each sequenced input to the **journal** and replicates it before the result is acknowledged.

### Journal, replication and acknowledgement

The order of operations for each input is:

1. The sequencer assigns sequence number N.
2. The input is appended to the local journal and sent to at least one replica (a hot standby, often in the same data centre, plus an asynchronous copy to a disaster-recovery site).
3. Once the replica confirms it has the entry (in memory or on disk, depending on the venue's risk appetite), the engine processes it and its output is released to members and the market.

Because the engine is deterministic, the replica does not need the engine's output, only its input. It runs the same code over the same journal and ends with identical books. This **state machine replication** is the same idea as Raft's replicated log ([[d4-raft]]): agree on the log, and identical state machines agree on the state. Exchanges usually use a simpler primary-backup scheme than full consensus, because a human operations team is watching and failover is a controlled event, but the principle is the same.

Replicating before acknowledging costs a network round trip within the data centre, a few microseconds with kernel-bypass networking. That is the price of RPO zero. If the primary dies after acknowledging an order, the replica already has it.

### Determinism takes discipline

Determinism is easy to state and easy to break by accident. Every source of hidden input must be removed from the engine's logic:

- **Wall-clock time.** The engine must not call the system clock to decide anything (expiry, auction end). Time enters as a sequenced message: the sequencer injects "timer: 09:30:00.000000" events, and every replica sees them at the same point in the sequence.
- **Iteration order.** Iterating a hash map whose order depends on memory addresses or random seeds can differ between runs. Use ordered structures wherever order affects output.
- **Randomness.** Any random choice must use a seed that is itself part of the journal.
- **Floating point.** Prices and quantities are integers.
- **Configuration.** Reference data changes (a new tick size, a halt) arrive as sequenced messages, not by editing a file under a running engine.
- **External calls.** The engine never calls a database or another service mid-match; anything it needs is in memory or arrives as an input.

### Hands-on: replay and the cost of no sequencer

This simulation runs the same journal through a primary and a backup, and compares hashes of their state and trade logs. Then it shows what happens if two gateways deliver two same-price orders in opposite orders.

```js title="replay.js"
// Deterministic matching: same input sequence -> same trades on every replica.
function engine() {
  const bids = [], asks = [];      // resting orders, kept sorted by priority
  const trades = [];
  function submit(seq, o) {
    const opp = o.side === 'buy' ? asks : bids;
    const crosses = r => o.side === 'buy' ? r.price <= o.price : r.price >= o.price;
    let qty = o.qty;
    while (qty > 0 && opp.length && crosses(opp[0])) {
      const r = opp[0], q = Math.min(qty, r.qty);
      trades.push(`seq${seq}:${o.id}x${r.id} ${q}@${r.price}`);
      qty -= q; r.qty -= q;
      if (r.qty === 0) opp.shift();
    }
    if (qty > 0) {
      const own = o.side === 'buy' ? bids : asks;
      own.push({ ...o, qty, seq });
      // Price first, then sequence number (time) as the tie-breaker.
      own.sort((a, b) => (o.side === 'buy' ? b.price - a.price : a.price - b.price)
        || a.seq - b.seq);
    }
  }
  return { submit, trades, state: () => JSON.stringify({ bids, asks, trades }) };
}

// Tiny 32-bit FNV-1a hash to compare replica states.
const hash = s => {
  let h = 0x811c9dc5;
  for (const c of s) { h ^= c.charCodeAt(0); h = Math.imul(h, 0x01000193) >>> 0; }
  return h.toString(16).padStart(8, '0');
};

const inputs = [
  { id: 'S1', side: 'sell', price: 5000, qty: 100 },
  { id: 'B1', side: 'buy',  price: 5000, qty: 60 },
  { id: 'B2', side: 'buy',  price: 5000, qty: 60 },
  { id: 'S2', side: 'sell', price: 4990, qty: 80 },
];

// The sequencer stamps each input once; the journal is the source of truth.
const journal = inputs.map((o, i) => ({ seq: i + 1, o }));

const primary = engine(), backup = engine();
for (const { seq, o } of journal) primary.submit(seq, o);
for (const { seq, o } of journal) backup.submit(seq, o);  // replay of the journal
console.log('primary trades:', primary.trades.join(' | '));
console.log('backup  trades:', backup.trades.join(' | '));
console.log('state hashes  :', hash(primary.state()), hash(backup.state()));

// Without a sequencer, two gateways may deliver B1 and B2 in different orders.
const racy = engine();
[inputs[0], inputs[2], inputs[1], inputs[3]].forEach((o, i) => racy.submit(i + 1, o));
console.log('racy   trades:', racy.trades.join(' | '));
console.log('racy hash     :', hash(racy.state()));
```

```output
primary trades: seq2:B1xS1 60@5000 | seq3:B2xS1 40@5000 | seq4:S2xB2 20@5000
backup  trades: seq2:B1xS1 60@5000 | seq3:B2xS1 40@5000 | seq4:S2xB2 20@5000
state hashes  : e137f92a e137f92a
racy   trades: seq2:B2xS1 60@5000 | seq3:B1xS1 40@5000 | seq4:S2xB1 20@5000
racy hash     : 215c3c9f
```

The primary and backup match hash for hash: the backup is a perfect copy without ever receiving the primary's output. In the racy run, B2 was seen first, so B2 got 60 shares from S1 instead of B1. The final book happens to look the same (S2's leftover 60 rests at 49.90 in both), but **who traded what** differs, which is exactly the thing members care about. A replica that saw the racy order would report different fills from the primary, and after a failover members would see contradictory history. Note also the last trade: S2 was willing to sell at 49.90 but traded at 50.00, the resting bid's price.

### Failover

When the primary engine fails, the standby has already applied every journaled input up to the last replicated sequence number. Failover is:

1. Detect failure (missed heartbeats over a short window, or an operator decision).
2. **Fence** the old primary so it cannot keep publishing: revoke its network path to the market data and gateway networks, or bump an epoch number that downstream components check ([[d4-split-brain-fencing]]).
3. The standby finishes applying any journaled inputs it has, then starts accepting new inputs from the sequencer (or becomes the sequencer).
4. Gateways resend any order whose acknowledgement they had not received; the `clientOrderId` lets the engine recognise duplicates of journaled orders.

Because outputs are only released after replication, no member ever received an acknowledgement for an input the standby lacks. Inputs that were in flight and not yet journaled are lost, but their senders never got an acknowledgement, so they resend or treat the order as not accepted.

### Matching approaches compared

| Approach | Latency | Fairness and consistency | Cost and complexity | Failure behaviour | Choose this when |
|---|---|---|---|---|---|
| Single-threaded engine per symbol partition, sequencer, replicated journal | Microseconds | Total order per partition, fully deterministic | Specialist engineering, careful tuning | Hot standby replays the journal; seconds to fail over | Any real exchange or high-volume crossing engine |
| Multi-threaded engine with locks on each book | Higher and jittery | Outcome depends on scheduling; replay not guaranteed | Looks simple, hard to get right | Replica divergence; hard to audit | Rarely; perhaps a low-volume internal tool |
| Database-backed matching (each order a transaction) | Milliseconds | Serializable isolation can give a total order | Familiar tools | Database failover rules apply | Small venues, auctions, prediction markets with low rates |
| Consensus log (Raft) feeding replicated engines | Tens to hundreds of microseconds more per order | Strong, automatic leader election | Higher; consensus round per batch | Automatic failover without operator | Crypto exchanges or venues wanting automatic failover across zones |

## Market Data Fan-out, Durability & Audit {#d10-exchange-market-data}

**Market data** is the exchange's public record of what is happening: every order added to the book, every cancel, every trade, and summaries such as the best bid and ask. **Fan-out** means delivering that stream to everyone who subscribes, which may be thousands of trading firms, data vendors and the exchange's own systems. **Durability and audit** mean that every input, output and published message is stored so that the day can be reconstructed exactly, years later. These three belong together because they all consume the same ordered output of the matching engine.

### Feed types

Exchanges publish several levels of detail:

- **Full depth, order by order** (sometimes called level 3): every individual add, modify, execute and delete, with order ids. Subscribers rebuild the entire book themselves. Nasdaq's ITCH feed is a well-known example.
- **Aggregated depth** (level 2): total quantity at each price level, for the top N levels.
- **Top of book** (level 1): best bid and ask and their sizes, plus last trade.
- **Consolidated feeds**: in the US, the securities information processors combine top-of-book and trades from all exchanges into one public feed. Direct exchange feeds usually reach co-located subscribers faster than the consolidated feed.

Order-by-order feeds are the cheapest for the exchange to produce, because each engine event becomes one small message, and the most work for subscribers. Aggregated feeds require the publisher to maintain its own copy of the book to compute level totals.

### Why multicast, and why two copies

The estimate showed about 275 Mbit/s at peak per copy. Sending a separate TCP stream to each of 1,000 subscribers would multiply that by 1,000 and make the fastest subscriber's latency depend on how busy the publisher is with the slowest. Inside a co-location data centre (where trading firms rent rack space next to the exchange), the exchange instead sends **UDP multicast**: one packet onto the network, copied by switches to every subscribed port. Every subscriber receives each packet at essentially the same time, which is also a fairness requirement: an exchange must not give some subscribers its data earlier than others who paid for the same service.

UDP does not retransmit lost packets. Exchanges handle this with three layers:

1. **Sequence numbers** on every message, so a subscriber notices a gap immediately.
2. **A and B feeds**: the same stream published twice over physically separate networks. Subscribers take whichever copy of each sequence number arrives first ("line arbitration"); a packet lost on one line is usually present on the other.
3. **Recovery services**: a retransmission server that resends a range of sequence numbers on request (over TCP or unicast UDP), and a **snapshot** service that sends the full book as of some sequence number, for subscribers who lose a lot or join mid-day.

Slower or remote consumers (retail brokers, websites) are served downstream by aggregators that consume multicast and re-publish over TCP or WebSockets ([[d6-websockets]]), often conflated: if 50 updates arrive for one symbol in 100 ms, a slow client gets only the latest state rather than all 50.

### Hands-on: gap detection and snapshot recovery

This simulation publishes six aggregated level updates (price and total size). One subscriber receives everything; the other loses sequence 3. On the gap, the lossy subscriber requests a snapshot (here, as of sequence 4), buffers live updates meanwhile, then applies only buffered updates newer than the snapshot.

```js title="feed.js"
// Market data: incremental updates with sequence numbers, gap detection,
// and recovery from a snapshot plus buffered updates.
const updates = [
  { seq: 1, price: 10050, size: 200 },   // size = total quantity at that level
  { seq: 2, price: 10000, size: 500 },
  { seq: 3, price: 10050, size: 300 },
  { seq: 4, price: 10100, size: 100 },
  { seq: 5, price: 10050, size: 0 },     // level removed
  { seq: 6, price: 10000, size: 450 },
];

// The publisher keeps the authoritative view and can snapshot it at any seq.
function snapshotAt(seq) {
  const levels = new Map();
  for (const u of updates.filter(u => u.seq <= seq)) {
    if (u.size === 0) levels.delete(u.price); else levels.set(u.price, u.size);
  }
  return { seq, levels };
}

function subscriber(name, dropped) {
  let expected = 1, levels = new Map(), buffer = [], recovering = false;
  const apply = u => {
    if (u.size === 0) levels.delete(u.price); else levels.set(u.price, u.size);
    expected = u.seq + 1;
  };
  for (const u of updates) {
    if (dropped.includes(u.seq)) continue;          // lost on the network
    if (recovering) { buffer.push(u); continue; }
    if (u.seq === expected) { apply(u); continue; }
    console.log(`${name}: gap, expected ${expected} got ${u.seq}; requesting snapshot`);
    recovering = true; buffer.push(u);
    // The snapshot arrives later; here it reflects seq 4.
    const snap = snapshotAt(4);
    levels = new Map(snap.levels); expected = snap.seq + 1;
    for (const b of buffer) {
      if (b.seq < expected) continue;              // already in the snapshot
      apply(b);
    }
    buffer = []; recovering = false;
    console.log(`${name}: recovered from snapshot@${snap.seq}`);
  }
  const view = [...levels].sort((a, b) => a[0] - b[0])
    .map(([p, s]) => `${p}=${s}`).join(' ');
  console.log(`${name}: last seq ${expected - 1}, book ${view}`);
}

subscriber('clean', []);
subscriber('lossy', [3]);
```

```output
clean: last seq 6, book 10000=450 10100=100
lossy: gap, expected 3 got 4; requesting snapshot
lossy: recovered from snapshot@4
lossy: last seq 6, book 10000=450 10100=100
```

Both subscribers end with the same book. The important rule is in the buffer loop: updates already covered by the snapshot (sequence ≤ 4) are skipped, and later ones are applied in order. If the lossy subscriber had applied update 4 on top of a stale book without recovering, it would show 200 shares at 100.50 that no longer exist, and a trading algorithm might try to buy them. A subscriber that has a gap must either recover or mark its book as stale; silently continuing is the one wrong answer.

### Durability: the journal is the record

The matching engine's journal of sequenced inputs, plus the deterministic engine, is enough to regenerate every output. In practice exchanges store more than the minimum, because regulators and investigators want to see what was actually sent, not what would be sent if the code were rerun:

- **Inputs** with gateway receive timestamps and sequencer timestamps.
- **Outputs**: every execution report and every market data message, with send timestamps.
- **Reference data and control events**: halts, session changes, risk limit changes, with who made them.

During the day these live on fast local disks on the primary and replicas. After the close, the day's logs are copied to an archive (object storage or a columnar store queried by surveillance tools) and checked: replaying the input journal must reproduce the output journal exactly. That replay check is a powerful end-of-day test that catches non-determinism bugs.

### Audit and clocks

Market-abuse investigations ask questions like "which orders did this firm send in the 300 microseconds before that trade?" Answering requires precise, trustworthy timestamps. Exchanges synchronise clocks with the Precision Time Protocol (PTP) to GPS-disciplined sources, and regulations set maximum divergence from Coordinated Universal Time (UTC): the EU's MiFID II rules (RTS 25) and the US Consolidated Audit Trail (CAT) both set tolerances, tightest for trading venues and high-frequency activity. Exact tolerances differ by rule and role, so check the current text for the jurisdiction you are designing for.

Note the division of labour: the **sequence number** decides fairness; the **timestamp** is evidence. The engine never uses timestamps to order inputs, because two clocks can disagree even when tightly synchronised.

The audit store is append-only and protected from modification: write-once object storage or hash chaining where each record includes the hash of the previous one, so a deleted or altered record is detectable.

### Fan-out and audit choices compared

| Choice | Latency | Consistency | Cost | Failure behaviour | Choose this when |
|---|---|---|---|---|---|
| UDP multicast, A/B lines, retransmit and snapshot | Lowest, equal for all | Ordered by sequence; gaps detectable | Specialist network gear, co-location | Lost packets recovered from the other line or servers | Primary feed to co-located professionals |
| TCP per subscriber | Higher; slow readers back up the sender unless isolated | Reliable, ordered per connection | Egress grows with subscribers | One slow client must be disconnected, not waited for | Remote members, smaller venues |
| Pub/sub broker such as Kafka ([[d5-event-streaming]]) | Milliseconds | Ordered per partition, replayable | Moderate, familiar | Broker replication | Internal consumers: surveillance, post-trade, analytics |
| WebSocket with conflation | Tens of milliseconds | Latest state, intermediate updates dropped | Cheap per user | Reconnect plus snapshot | Retail apps and websites |
| Journal replay only (no stored outputs) | Not applicable | Exact if engine deterministic | Least storage | Depends on keeping old engine versions runnable | Supplement, not replacement, for regulated records |

## Scaling and bottlenecks

- **Hot symbols.** One symbol cannot be split across engines without breaking price-time priority, so a symbol's ceiling is one core. Keep the per-message path tiny, move very active symbols onto their own engine, and balance partitions by message rate rather than alphabet.
- **The sequencer.** Every input passes through it. Keep it minimal (stamp, journal, forward), batch replication of several inputs into one network write, and use one sequencer per engine partition if a global order across partitions is not needed. Most exchanges need order only per symbol, which allows per-partition sequencers.
- **Gateways.** Scale horizontally; each member gets sessions on several gateways for redundancy, and per-session throttles stop one member from flooding the system.
- **Network and kernel overhead.** At these latencies the operating system's network stack is a bottleneck; exchanges use kernel-bypass networking, pinned CPU cores, and machines tuned to avoid pauses (no swapping, garbage-collection-free hot paths).
- **Market data egress.** Multicast for co-located subscribers; downstream aggregators with conflation for everyone else.
- **Post-trade and storage.** Asynchronous from a durable log, so a slow clearing interface never slows matching.
- **Peaks.** The open and close are predictable; capacity is planned for them with large headroom, and auctions at those moments spread the burst into a single matching event.

## Failure walkthroughs

### The primary matching engine crashes mid-session

1. Heartbeats stop; the monitoring system (or an operator) declares the primary dead within a short window.
2. The old primary is fenced off from the gateway and market data networks so a half-alive process cannot publish.
3. The standby has applied every input up to the last replicated sequence number, so its book is identical to the primary's last acknowledged state.
4. The standby begins processing new inputs and publishing with continuing sequence numbers. Market data subscribers see no gap, or a small one they fill from retransmission.
5. Gateways resend unacknowledged orders; duplicates of journaled orders are recognised by `clientOrderId` and answered with the original acknowledgement.

The visible effect is a pause of a few seconds, not lost trades. Some venues prefer to halt the affected symbols briefly, publish a "resume" message, and let members reconcile their open orders through status requests.

### A replica falls behind or disconnects

If acknowledgements wait for the replica, a slow replica slows the market. Venues set a policy: with two standbys, wait for one; if the only standby disconnects, either halt trading (safety first) or continue unreplicated for a short window with operator approval. A design that silently continues without a replica has quietly given up RPO zero, which should be an explicit, logged decision.

### A gateway fails

Members' sessions on that gateway drop. They reconnect to another gateway and use FIX resend logic (sequence numbers per session) to find out which of their messages were received. Orders already sequenced are unaffected. Many venues offer "cancel on disconnect": when a member's session drops, its resting orders are cancelled automatically, so a firm that lost connectivity is not left with stale quotes in the market.

### Market data packets are lost

Subscribers detect gaps by sequence number, fill them from the B line, then from the retransmission server, then from a snapshot. The publisher is unaffected. If the retransmission server is overloaded (many subscribers lost the same burst), snapshots are the fallback; publishing periodic snapshots on their own multicast channel avoids a request storm.

### A runaway algorithm floods orders

The member's per-session throttle limits messages per second; pre-trade risk limits cap order size and total exposure; a member-level "kill switch" lets the exchange or the member cancel all orders and block new ones. Market-wide, price bands and trading halts pause a symbol whose price moves too far too fast, and a call auction reopens it.

### A non-determinism bug is deployed

The end-of-day replay finds that replaying inputs does not reproduce outputs, or, worse, a standby diverges during the day (hash comparisons of state at checkpoints catch this). The fix is to treat it as a severity-one incident: the primary's published outputs are authoritative because members acted on them, the standby is rebuilt from the primary's state, and the bug is found before the next session. This is why engines compare state checksums between primary and standby periodically during the day.

### The whole data centre fails

A disaster-recovery site receives the journal asynchronously, so a few milliseconds of inputs may be missing. Exchanges generally do not fail over silently across sites during a session: they halt, reconcile what the DR site has against members' records, and reopen, often the next day. Regulators accept a halt; they do not accept an inconsistent market.

## Trade-offs and alternatives

| Decision | Option A | Option B | Choose A when | Choose B when |
|---|---|---|---|---|
| State storage | In memory plus replicated journal | Database per order | Microsecond latency and high rates | Low volume, simple operations matter more |
| Ordering | Single sequencer per partition | Timestamps from gateways | Always for matching | Never for priority; timestamps are evidence only |
| Replication before ack | Synchronous to a hot standby | Asynchronous | RPO zero needed (always for trades) | Disaster-recovery copy at a distant site |
| Failover | Operator-confirmed | Automatic consensus | Mature venue with tight ops team, wants to avoid split-brain surprises | Cloud-hosted venue across zones |
| Matching rule | Continuous price-time | Periodic auctions | Liquid instruments, continuous trading | Opens, closes, illiquid instruments, reducing the speed race |
| Market data transport | Multicast with recovery | TCP or WebSockets | Co-located professionals | Remote and retail consumers |

## In real systems

Major equity exchanges run matching engines as in-memory, single-threaded state machines partitioned by symbol, with hot standbys fed by replicated input logs; LMAX's public write-ups of its Disruptor-based design are the best-known description. Nasdaq's ITCH market data protocol publishes order-level events over UDP multicast framed by its MoldUDP64 protocol, which carries sequence numbers and supports retransmission requests. CME publishes futures market data on duplicate A and B multicast channels with recovery feeds. Most venues accept orders over FIX and a faster native binary protocol. In the US, exchanges report to the Consolidated Audit Trail, and broker-dealers must apply pre-trade risk controls under the Market Access Rule. Cryptocurrency exchanges use the same order book and price-time rules, usually with WebSocket market data and lower latency goals, and some have run matching on a consensus log for automatic failover.

## Common mistakes

- **Using a database per order.** A transaction per order costs milliseconds and puts the database's lock manager in charge of fairness. Keep state in memory and make the journal durable.
- **Multi-threading one book.** Locks add jitter and break determinism. Use one thread per book and partition by symbol.
- **Ordering by timestamps.** Clocks on different machines disagree; ties and skew make priority arguable. Order by sequence number assigned at one point.
- **Floating-point prices.** Equality comparisons fail on values like 0.1 + 0.2. Use integer ticks.
- **Acknowledging before replicating.** A crash then loses an order the member believes is live. Replicate the input, then release the output.
- **Hidden inputs in the engine.** Reading the clock, iterating unordered maps, or loading config mid-session makes replicas diverge. Inject time and config as sequenced events.
- **Ignoring gaps in market data.** A subscriber that keeps applying updates after a gap shows a wrong book. Detect, recover from the other line, retransmit or snapshot, or mark stale.
- **Letting slow consumers slow the market.** One TCP subscriber with a full buffer must be disconnected or conflated, never waited for.
- **Splitting one symbol across engines to scale.** It breaks price-time priority across the split. Scale by moving symbols, not splitting them.

## Interview perspective

### A 45-minute walkthrough

| Time | Phase | What to say and draw |
|---|---|---|
| 0-5 min | Clarify | Equities or crypto, order types, number of symbols, latency expectations (microseconds or milliseconds), whether market data and post-trade are in scope, regulatory context |
| 5-10 min | Requirements and estimates | Fairness and determinism first; 2 billion messages/day ≈ 85k/s, 855k/s peak; 5 GB book in memory; 200 GB/day journal; 275 Mbit/s market data per copy at peak |
| 10-15 min | API and data model | Order entry sessions with sequence numbers and `clientOrderId`; integer ticks; order book per symbol; journal as source of truth; trades |
| 15-22 min | High-level design | Gateways → risk → sequencer → journal and matching engines per symbol partition → outputs to members, market data, post-trade; replicas replay journal |
| 22-35 min | Deep dives | Price-time book structure and complexity of add, cancel, match; single-threaded deterministic engine, sequencer, replicate-then-ack, failover with fencing; multicast A/B, gap recovery, snapshots, audit and clocks |
| 35-42 min | Failures and scale | Engine crash, replica lag, gateway loss, lost packets, runaway algorithm, hot symbols, DR site |
| 42-45 min | Wrap up | Metrics: p50 and p99.9 order latency, replication lag, gap rate on feeds, standby checksum mismatches, reject rates |

### Questions and follow-ups

- **"Why not scale the matching engine with more threads?"** Locks and scheduling make results non-deterministic and add jitter; one thread per book is faster and replayable; scale across symbols.
- **"How do you make it fault tolerant without a database?"** Sequenced input journal replicated before acknowledgement; deterministic engine; standby replays the journal; fence the old primary on failover.
- **"Two orders arrive at the same microsecond. Who wins?"** Whichever the sequencer numbered first. The sequence is the definition of time priority.
- **"How does a subscriber know it missed data?"** Sequence numbers per feed; A/B arbitration, retransmit request, snapshot plus buffered updates.
- **"What does a market order do on an empty book?"** Fills what it can, the rest is cancelled; price collars and bands stop it from trading at absurd prices.
- **"How would you handle one very hot symbol?"** Give it its own engine and core, keep the hot path allocation-free; you cannot split it without breaking priority.
- **"What would you change for a crypto exchange in the cloud?"** Millisecond targets, WebSocket feeds with conflation, possibly a consensus log for automatic failover across zones, wallet and custody integration.

**Strong signals:** naming determinism and a single sequencer early, replicate-then-acknowledge, integer prices, per-symbol partitioning, gap detection for market data. **Mistakes that cost candidates:** a database transaction per order, a load balancer spraying orders for one symbol across many matching servers, and treating market data as an ordinary REST API.

## Tests

```quiz
Q: The best ask is 100.50 for 200 shares. A buy limit order for 100 shares at 100.80 arrives. What happens?
- [ ] It rests on the bid side at 100.80 because it does not equal the ask price
- [ ] It trades 100 shares at 100.80, the buyer's limit
- [x] It trades 100 shares at 100.50, the resting order's price
- [ ] It trades 100 shares at the midpoint, 100.65
> The buy crosses the spread because 100.80 ≥ 100.50, so it trades immediately against the best ask. Trades print at the resting (maker) order's price, so the buyer pays 100.50 and gets price improvement. A crossing order never rests, the buyer's limit is only a maximum, and continuous price-time books do not split the difference.
```

```quiz
Q: Why do exchanges run each order book on a single thread instead of using many threads with locks?
- [ ] Single-threaded code needs less memory
- [x] One thread gives a deterministic order of processing that replicas can reproduce, with no lock contention or jitter
- [ ] Modern CPUs cannot run more than one thread per process
- [ ] Locks are not available in languages like Java and C++
> With one thread the processing order is exactly the input order, so replaying the journal reproduces every trade, and there is no lock contention adding variable latency. With several threads the operating system scheduler would influence who trades first. Memory is not the reason, CPUs run many threads, and locks are available everywhere; they are simply the wrong tool here.
```

```quiz
Q: A matching engine acknowledges orders to members and then asynchronously writes them to a replicated journal. The primary crashes. What is the risk?
- [ ] None; the standby can ask members for their orders
- [x] Orders that members were told are live may be missing on the standby, so after failover the book and trade history can contradict what members saw
- [ ] Only market data is affected; orders are safe
- [ ] The standby will have extra orders the primary never saw
> Acknowledging before replication means the acknowledgement can outlive the only copy of the order. The standby then lacks orders members believe are resting, and any trades they would have made. Members cannot be relied on to resend orders they believe were accepted, market data derived from them is also wrong, and a standby cannot have orders that were never journaled.
```

```quiz
Q: Estimate the peak full-depth market data rate. A venue receives 1.2 billion order messages in a 6-hour session, peak is 8x average, and each update is 50 bytes. Roughly what bandwidth does one copy of the feed need at peak?
- [ ] About 22 Mbit/s
- [x] About 178 Mbit/s
- [ ] About 1.8 Gbit/s
- [ ] About 444 Mbit/s
> 6 hours = 21,600 s. 1.2 × 10⁹ / 21,600 ≈ 55,600 messages per second; × 8 ≈ 444,000 per second at peak. × 50 B ≈ 22.2 MB/s, × 8 bits ≈ 178 Mbit/s. 22 Mbit/s forgets to convert bytes to bits; 444 Mbit/s confuses messages with megabits; 1.8 Gbit/s is ten times too high.
```

```quiz
Q: A subscriber receives market data sequence numbers 1001, 1002, 1004. What should it do?
- [ ] Apply 1004 and continue; one missing update rarely matters
- [ ] Reconnect and start from the next message
- [x] Treat its book as unreliable, fill 1003 from the other feed line or a retransmission request, or rebuild from a snapshot and apply only buffered updates newer than it
- [ ] Ask the matching engine to resend its whole journal
> A missing update can mean a level that no longer exists is still shown, or a trade is missed, so the subscriber must recover before trusting its book. The cheap paths are the redundant line and retransmission; the fallback is a snapshot plus newer buffered updates. Ignoring the gap gives a wrong book, reconnecting alone does not recover the lost update, and the matching engine does not serve subscribers directly.
```

## Practice

### Easy: trace the book

Start with an empty book. Process: (1) sell 100 @ 20.10, (2) sell 50 @ 20.05, (3) buy 120 @ 20.00, (4) buy 80 @ 20.10, (5) IOC sell 150 @ 20.00. List every trade and the final book.

> [!HINT] Hint
> Trades print at the resting order's price. An IOC order trades what it can at its limit or better and cancels the rest.

**Solution.** After (1)-(3) the asks are 20.05: 50, 20.10: 100 and the bids are 20.00: 120. Order (4) buys up to 20.10: it takes 50 @ 20.05, then 30 @ 20.10 from order (1), leaving 70 @ 20.10 on the ask side. Order (5) sells down to 20.00: the best bid is 120 @ 20.00, so it trades 120 @ 20.00; the remaining 30 cannot trade at 20.00 or better and are cancelled because it is IOC. Final book: bids empty; asks 70 @ 20.10. Trades: 50 @ 20.05, 30 @ 20.10, 120 @ 20.00.

### Medium: partition the engines

A venue lists 8,000 symbols. At peak it processes 1.5 million messages per second. The 20 busiest symbols together account for 30% of messages, the busiest alone for 4%. One engine thread handles 400,000 messages per second at a safe utilisation. How would you partition symbols, and how many engine threads do you need?

> [!HINT] Hint
> First check whether the single busiest symbol fits on one thread, then size the rest.

**Solution.** The busiest symbol is 4% × 1.5 M = 60,000 messages per second, well within one thread, so no symbol needs splitting (which is good, because splitting is not allowed). Total load 1.5 M / 400,000 = 3.75, so at least 4 threads; plan **6 to 8** so that a burst concentrated on a few symbols, or the loss of one machine, still leaves headroom. Assign symbols by measured message rate, not alphabetically: put the 20 hot symbols (450,000 messages per second) spread across all engines, roughly 3 per engine, then fill each engine with cold symbols until each carries a similar share. Review the assignment weekly, and move symbols only between sessions, because a move mid-session would require transferring a live book.

### Hard: an opening auction

Design the opening call auction for a symbol. From 08:00 to 09:30 orders are collected but not matched. At 09:30 the exchange must choose one price, match as many shares as possible at that price, and then start continuous trading. Explain the price-choosing rule, how it fits the deterministic engine, and what market data you publish before the open.

> [!HINT] Hint
> For each candidate price, count the buy quantity willing to pay at least that price and the sell quantity willing to accept at most that price. Time in the engine must come from the sequence.

**Solution.**

1. **Collection.** Orders arrive through the normal path and are sequenced and journaled; the engine stores them in the book with a flag that suppresses matching. Cancels and modifies work as usual.
2. **Price rule.** For each candidate price p (each price with an order on it), demand(p) = total buy quantity with limit ≥ p (market buys count everywhere); supply(p) = total sell quantity with limit ≤ p. Executable volume is min(demand, supply). Choose the price with the largest executable volume. Ties are broken by the smallest imbalance |demand − supply|, then by the price closest to a reference price (for example the previous close). Every venue documents its own tie-breakers; the important thing is that they are deterministic.
3. **Allocation.** At the chosen price, fill orders by price priority then time priority (sequence number) on each side until the executable volume is used up. The last order on the heavier side may be partially filled.
4. **Determinism.** The auction does not start when the engine's clock says 09:30; the sequencer injects an "uncross ACME" event at 09:30, so the primary and every replica run the auction at the same point in the input sequence and get identical results.
5. **Market data.** During collection, publish an **indicative price** and **imbalance** (which side has excess quantity) periodically, so participants can add orders to balance it. At the uncross, publish one auction trade message with the price and total volume, then the remaining book, then switch to continuous updates.
6. **Safeguards.** If the indicative price is far from the reference price, extend the auction by a few minutes (price monitoring extension) and publish that decision as a sequenced event.

## Quick revision {#quick-revision}

- An exchange matches buyers and sellers per symbol; fairness (who was first) and determinism are correctness properties.
- Estimates: 2 billion messages/day ≈ 85k/s, 855k/s peak; book about 5 GB in memory; journal about 200 GB/day; full-depth feed about 275 Mbit/s per copy at peak, so multicast.
- Order book: bids high to low, asks low to high; each price level a FIFO queue; price-time priority; trades at the resting price; aggressor takes, resting order makes.
- Order types: limit, market (collared), IOC, FOK, GTC, stop, iceberg. Alternatives: pro-rata, call auctions.
- Real engines: O(1) best price, O(1) add, O(1) cancel via id map, preallocated memory, integer ticks.
- One thread per book, partitioned by symbol; no locks; no clock, randomness, unordered iteration or config reads inside matching.
- Sequencer assigns the total order; journal input; replicate to standby before releasing output; standby replays the same journal; fence old primary on failover; `clientOrderId` dedupes resends.
- Market data: order-by-order, aggregated depth, top of book; UDP multicast on A and B lines; sequence numbers; retransmit and snapshot recovery; conflated TCP or WebSocket feeds for slow consumers.
- Durability and audit: store inputs, outputs and control events with PTP-synchronised timestamps; end-of-day replay must reproduce outputs; append-only, tamper-evident archive.
- Failure handling: engine crash → standby; replica loss → explicit policy; gateway loss → reconnect and resend, cancel on disconnect; runaway algorithms → throttles, risk limits, kill switch, price bands.

## Key takeaways {#key-takeaways}

- The order book is two sorted sides of FIFO price levels; price-time priority and trading at the resting price are the rules that make it fair.
- A single sequencer defines time; a single-threaded, deterministic engine per symbol partition turns that sequence into trades in microseconds.
- Durability comes from replicating the input journal before acknowledging, not from a database; any standby that replays the journal holds the identical book.
- Determinism must be protected deliberately: time, configuration and randomness enter only as sequenced inputs.
- Market data is a sequenced, one-way stream delivered by multicast to co-located subscribers, with redundant lines, retransmission and snapshots to recover gaps.
- Every input and output is kept with precise timestamps so any moment of the trading day can be reconstructed for audit.
