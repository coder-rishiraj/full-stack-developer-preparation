---
summary: Design an ad-click aggregation system that takes in about ten billion clicks a day, shows advertisers per-minute click counts within a minute, and produces bills that are correct to within a hundredth of a percent despite duplicates, late events, hot ads and fraud. The lesson covers requirements, estimates, API, data model and architecture, then goes deep on event ingestion and partitioning, windowed aggregation and late events, and deduplication and batch reconciliation, with runnable simulations of each.
difficulty: advanced
minutes: 100
objectives:
  - Gather requirements for click aggregation and estimate event rate, bandwidth, stream state and storage from stated assumptions
  - Design click ingestion with a durable log, choose a partition key, and handle a viral ad with key salting and two-stage aggregation
  - Explain event time, processing time, tumbling and sliding windows, watermarks and allowed lateness, and trace how late events update results
  - Design deduplication at the edge, in the stream and in batch, and reconcile streaming counts with batch counts into billing adjustments
  - Present the design in a 45-minute interview, including failure walkthroughs and the exactly-once question
---

## Introduction

Online advertisers often pay per click: each time someone clicks their ad, they owe the ad platform an agreed price. The platform must therefore count clicks, per ad and per campaign, for millions of ads at once. Advertisers want to watch those counts move in near real time so they can adjust budgets and bids during the day; the finance team needs final numbers that are exact enough to send as invoices, and auditable for years. Raw clicks arrive as an enormous stream (billions a day), some of them twice because of retries, some of them minutes late from phones that were offline, and some of them from bots. **Ad-click aggregation** is the system that turns that messy stream into trustworthy counts.

An everyday picture: counting votes in a national election. Ballots (clicks) arrive at local stations (edge servers) and are sent on to counting centres. The media wants running totals every few minutes (the real-time dashboard); the official result (the bill) comes later, after postal ballots that arrived late are included, duplicates are rejected and disputed ballots are checked. Both numbers come from the same ballots, and the official count corrects the provisional one. The analogy fits provisional versus final counts and late arrivals. It stops on volume and speed: here, the provisional count must be refreshed every minute, from a hundred thousand events a second.

This lesson follows the fixed D10 structure. Its three deep dives are the three nested concepts: ingestion and partitioning, windowed aggregation and late events, and deduplication and batch reconciliation.

## Before you start

- [[d5-event-streaming]], [[d5-log-vs-queue]] and [[d5-ordering-partitions]] explain durable logs such as Kafka, partitions and per-partition ordering.
- [[d5-batch-vs-stream]] and [[d5-lambda-kappa]] explain batch versus stream processing and the two classic architectures that combine them.
- [[d4-delivery-semantics]], [[d4-deduplication]] and [[d4-exactly-once-scope]] explain at-least-once delivery and what "exactly-once" can and cannot mean.
- [[d4-hot-partitions]] explains why one popular key can overload one partition.
- [[d4-distributed-time]] explains why timestamps from different machines disagree.
- [[d10-unique-id]] designs unique ids, which the click ids here rely on.

## Requirements

### Functional requirements

1. **Record clicks**: when a user clicks an ad, record the click (ad, campaign, advertiser, time, click id, coarse context) and send the user on to the advertiser's page.
2. **Real-time counts**: clicks per ad, campaign and advertiser per minute, queryable for the last few days with at most about a minute of delay.
3. **Queries**: totals for any time range at minute, hour or day granularity; top ads by clicks in the last N minutes.
4. **Billing**: final daily click counts per ad and advertiser, after deduplication and invalid-traffic filtering, exported to the billing system.
5. **Invalid-traffic filtering**: exclude duplicates, bots and fraud from billable counts, while keeping records of what was excluded and why.
6. **Audit**: keep raw click records so that any bill can be recomputed and explained, for the retention period the contracts and laws require (seven years is a common figure).

Out of scope unless asked: impression counting (similar but larger), attribution of purchases to clicks, and ad serving and auctions.

### Non-functional requirements

| Requirement | Target | Why |
|---|---|---|
| Throughput | 10 billion clicks per day; peaks about 3× average | Ads follow daily traffic and events (sports finals, sales) |
| Dashboard freshness | p99 under 60 s from click to visible count | Advertisers manage spend during the day |
| Billing accuracy | Final counts within 0.01% of the true deduplicated, valid count | Money changes hands; errors either way cost trust or revenue |
| No loss | A recorded click is never lost | Lost clicks are lost revenue and undercounting disputes |
| Redirect latency | The click redirect adds under 50 ms | Users waiting on a redirect abandon |
| Auditability | Every billed number traceable to raw events | Disputes and regulators |

A key design point appears already: there are **two different products** here, a fast provisional count and a slow exact count. Trying to make one number serve both, fast *and* final, is where designs get into trouble.

## Scale estimates

Assumptions:

- 10 billion clicks per day; peak 3× the average.
- Each click event is about 300 bytes (ids, timestamps, campaign, coarse device and geography, a signature).
- 2 million active ads, belonging to 200,000 advertisers.
- Raw events kept 7 days in the log, 7 years in compressed object storage.

**Event rate.** 10 × 10⁹ / 86,400 ≈ **116,000 clicks per second** on average; **about 350,000 per second** at peak. (The notes for this topic paired 10 billion a day with a 100,000 per second peak; 10 billion a day is already 116,000 per second on *average*, so the peak must be higher.)

**Bandwidth.** 350,000 × 300 B ≈ **105 MB/s** into the log at peak, 35 MB/s on average. With three replicas, the log cluster writes about 315 MB/s at peak.

**Log storage.** 35 MB/s × 86,400 ≈ 3 TB per day; 7 days ≈ 21 TB, × 3 replicas ≈ **63 TB**.

**Archive.** 3 TB per day compressed about 5× in a columnar format ≈ 600 GB per day; 7 years ≈ 2,555 days × 600 GB ≈ **1.5 PB** in object storage. Large but cheap per gigabyte, and in an archive tier cheaper still.

**Aggregates.** At most 2 million ads × 1,440 minutes = 2.9 billion minute rows per day, if every ad were clicked every minute. Most are not; assume about 500 million rows per day at about 50 bytes each ≈ 25 GB per day. Keep minute rows for 30 days, then roll up to hours (60× fewer rows).

**Stream state for deduplication.** Remembering every click id seen in the last 10 minutes at peak: 350,000 × 600 s = 210 million ids. At about 40 bytes per id in an embedded key-value store, ≈ **8.4 GB**, spread across the stream workers. A one-hour window would need about 50 GB: still feasible, which is why the dedup window is a tunable trade-off rather than a hard limit.

**Stream workers.** If one parallel instance of the aggregation job handles about 20,000 events per second with its state (an assumption; measure it), the peak needs 350,000 / 20,000 ≈ 18 instances; plan 32 for headroom and recovery catch-up. The log topic needs at least that many partitions; use 64 or more so the job can grow without repartitioning.

```quiz
Q: A platform records 2.6 billion clicks per day with a peak of 4× average. Events are 250 bytes. Roughly what peak write bandwidth reaches the log, before replication?
- [ ] About 7.5 MB/s
- [x] About 30 MB/s
- [ ] About 120 MB/s
- [ ] About 650 GB/s
> Average rate = 2.6 × 10⁹ / 86,400 ≈ 30,000 per second; peak = 4 × 30,000 = 120,000 per second; 120,000 × 250 B = 30 MB/s. 7.5 MB/s is the average, not the peak. 120 MB/s confuses events per second with bytes. Always compute the average from the daily figure first, then apply the peak factor, then multiply by size; replication multiplies the cluster's disk and network load again.
```

## API

```http title="Click recording and query API"
GET /c?imp=7Hq2…&ad=ad-881&sig=Zk3…              click redirect, called by the user's browser
-> 302 Location: https://advertiser.example/landing?utm=…

GET /v1/ads/{ad_id}/clicks?from=2026-08-17T10:00Z&to=2026-08-17T11:00Z&granularity=minute
-> { "ad_id": "ad-881", "status": "provisional",
     "points": [ { "t": "2026-08-17T10:00Z", "clicks": 412 }, ... ] }

GET /v1/advertisers/{id}/clicks?date=2026-08-16&granularity=day
-> { "status": "final", "billable_clicks": 1_204_877, "invalid_clicks": 18_203, ... }

GET /v1/ads/top?campaign=c-19&window=5m&limit=10
```

The click endpoint is a **redirect**: the ad's link points at the platform, which records the click and replies with HTTP 302 to the advertiser's real page. The link carries the **impression id** (which showing of the ad was clicked) and a **signature** made by the ad server with a secret key, so that forged or tampered links can be rejected at once. The query responses carry a `status` of `provisional` or `final`: the API tells the truth about which number the caller is looking at.

## Data model

```mermaid title="Click aggregation data model"
erDiagram
  CLICK_EVENT }o--|| AD : "for"
  AD }o--|| CAMPAIGN : "in"
  CAMPAIGN }o--|| ADVERTISER : "owned by"
  AD ||--o{ MINUTE_AGG : "aggregated into"
  ADVERTISER ||--o{ DAILY_BILLING : "billed by"
  CLICK_EVENT {
    string click_id PK
    string impression_id
    string ad_id
    timestamp event_time
    timestamp ingest_time
    string user_hash
    string ip_prefix
    string validity
  }
  MINUTE_AGG {
    string ad_id
    timestamp window_start
    int clicks
    int version
  }
  DAILY_BILLING {
    string advertiser_id
    date day
    int billable_clicks
    decimal amount
    string status
  }
```

Three stores serve three purposes. **Raw click events** go to the log, then to the archive, partitioned by date; they are the evidence. **Aggregates** go to an analytical store built for fast group-by queries over time (a column-oriented OLAP database such as ClickHouse, Apache Druid or Apache Pinot), keyed by `(ad_id, window_start)`; rows are written as **absolute totals with a version**, never as "add 3", so a replayed write overwrites rather than double-counts. **Billing records** go to a relational database with strict constraints, one row per advertiser per day, with a status (`provisional`, `final`, `adjusted`).

Two timestamps sit on every event. **Event time** is when the click happened, stamped at the edge server that received it. **Ingest time** is when the pipeline received it. All counting uses event time; the gap between them is how late an event is.

Personal data needs care: the event keeps a salted hash of the user identifier and a truncated IP prefix, enough for deduplication and fraud signals, not the raw values, and retention rules apply to them separately.

## High-level design

```mermaid title="Ad-click aggregation pipeline"
flowchart LR
  U[User clicks ad] --> E["Edge click servers: verify, redirect"]
  E --> K[("Click log: Kafka, partitioned")]
  K --> S["Stream job: dedup, filter, window"]
  S --> O[("OLAP store: minute aggregates")]
  K --> A[("Archive: object storage")]
  A --> B["Daily batch job: exact dedup, fraud labels"]
  B --> R[Reconciliation]
  O --> R
  R --> BL[("Billing DB")]
  O --> D[Advertiser dashboard]
  F[Fraud models] --> B
```

What to notice: the same raw log feeds two paths. The **streaming path** (top) is fast and provisional: it updates minute counts within seconds and powers dashboards and budget pacing. The **batch path** (bottom) is slow and final: it recomputes each day from the archived raw events, with complete deduplication and the latest fraud labels, and reconciliation turns differences into adjustments before invoices go out. This is a version of the **lambda architecture**; the deep dive on reconciliation discusses the alternative of one path.

### Walking one click through the system

1. A user taps an ad. The browser requests `/c?imp=…&sig=…` from the nearest edge click server.
2. The server checks the signature and the impression's age (clicks on impressions older than, say, an hour are suspicious), assigns a **click id** derived from the impression id (deep dive 3), stamps the event time, and appends the event to the click log. It replies with the 302 once the log has acknowledged the write, so a recorded redirect means a durable click.
3. The log stores the event in a partition chosen by the ad id (deep dive 1) and replicates it three times.
4. The stream job reads the partition, drops duplicates it has seen recently, applies fast invalid-traffic rules, and adds the click to the one-minute window it belongs to by event time.
5. When the watermark says the minute is complete (deep dive 2), the job writes the window's total to the OLAP store. A late click arriving afterwards produces an updated total for that minute.
6. The dashboard queries the OLAP store and shows the count, labelled provisional.
7. Overnight, the batch job reads the whole day from the archive, deduplicates exactly, applies fraud labels produced during the day, and computes final counts. Reconciliation compares them with the stream's totals and records adjustments; billing uses the final numbers.

### Why each component exists

| Component | Why it exists |
|---|---|
| Edge click servers | Fast redirect near the user; verify signatures; durable append before responding |
| Click log (Kafka) | Absorbs bursts, decouples producers from processors, keeps 7 days for replay, preserves order per partition |
| Stream job | Per-minute counts within seconds; first-line dedup and filtering |
| OLAP store | Fast time-range group-by queries over billions of aggregate rows |
| Archive | Cheap, long-term evidence; input to the batch job |
| Batch job | Exact, complete, late-data-inclusive counts with final fraud labels |
| Reconciliation and billing DB | Turn differences into auditable adjustments; one final number per advertiser per day |

### How the design evolves

Stage one writes each click as a database row and runs `SELECT ad_id, count(*) … GROUP BY` for dashboards and bills: correct, simple, and overwhelmed long before 100,000 writes a second. Stage two runs `UPDATE ad_counts SET clicks = clicks + 1` per click: fewer rows, but a single hot row per popular ad serialises all its updates behind one lock. Stage three is the log plus stream processing plus a nightly batch, as above. Stage four adds regional ingestion and processing with global merging, real-time fraud scoring, and budget pacing driven by the stream.

## Event ingestion and partitioning {#d10-ad-ingestion}

**Ingestion** is everything from the click on the user's device to the event being durably stored in the pipeline's log. **Partitioning** is how that log is split into independent ordered sequences (partitions), and which events go to which partition. Together they decide whether the system can absorb 350,000 events a second without losing any, and whether the downstream aggregation can scale out evenly.

### Capturing the click

There are two common ways to capture a click. In the **redirect** method, described above, the link goes to the platform, which records the click and redirects. It is reliable, because the platform sees every click before the user leaves, but adds a network round trip to the user's journey, so the click servers run at the edge, close to users, and do only the minimum: verify, stamp, append, redirect. In the **beacon** method, the browser or app sends a small asynchronous request to the platform while navigating straight to the advertiser. It adds no latency, but beacons are lost when the page unloads too fast or a blocker intervenes. Many platforms use redirects for billable clicks and beacons for less critical events.

Clicks from apps that were offline are buffered on the device and sent later, sometimes hours later, carrying their original event time. These are the late events of deep dive 2.

### Why a log, not a database

Writing each click straight to a database means 350,000 transactional writes a second at peak, each updating indexes, and a database that is now a dependency of every redirect. A **durable, partitioned log** such as Apache Kafka is built for exactly this: appends go to the end of a partition file, batched and replicated, so a modest cluster sustains hundreds of megabytes a second. Readers track their own position (offset) and can re-read: the stream job after a crash, a new job version over last week's data, or the archiver. That replay ability is what makes everything downstream recoverable ([[d5-log-vs-queue]]).

The edge server's write must be durable before it answers: the producer waits for the write to reach all in-sync replicas (`acks=all` in Kafka) so a broker failure right after the acknowledgement loses nothing. To survive a brief log outage, edge servers buffer to local disk and send later, which is safe because every event carries its click id and event time. Kafka's idempotent producer (on by default since Kafka 3.0) prevents duplicates caused by the producer's own retries within a session; duplicates from other sources remain, which deep dive 3 handles.

### Choosing the partition key

The stream job counts clicks per ad. If every click for an ad lands in the same partition, one stream task sees all of that ad's clicks and can count them alone, with no coordination. So the natural partition key is **`ad_id`**. With 2 million ads hashed over 64 or more partitions, load is even on average. Two alternatives and why they are worse: partitioning by click id (random) spreads load perfectly but scatters every ad's clicks over all partitions, so counting needs a shuffle and a merge; partitioning by advertiser puts a large advertiser's whole traffic on one partition.

The problem with `ad_id` is the **viral ad**: a single ad during a major sports final can produce a large fraction of all clicks, and all of them land on one partition and one task, while the others idle. The fix is **key salting** with **two-stage aggregation**: for ads detected as hot, append a salt (`ad-viral#0` … `ad-viral#7`) chosen per click, which spreads that ad over several partitions; each stage-one task produces partial counts per salted key per window; a small stage two removes the salt and adds the partial counts. Counting is associative (partial counts add up), which is what makes this split legal. A median or a unique-user count would need mergeable summaries instead (for example HyperLogLog sketches for unique counts).

The program partitions 100,000 clicks over 8 partitions when one ad produces 30% of them, then salts that ad over 8 sub-keys:

```js title="partition-skew.js"
// Partitioning click events by ad_id across 8 partitions, when one viral ad produces 30%
// of all clicks. Then the same stream with the hot ad "salted" across 8 sub-keys, and a
// second stage that adds the partial counts back together.
const hash = (s) => {
  let h = 0x811c9dc5;
  for (let i = 0; i < s.length; i++) h = Math.imul(h ^ s.charCodeAt(i), 0x01000193) >>> 0;
  h ^= h >>> 16; h = Math.imul(h, 0x85ebca6b) >>> 0; h ^= h >>> 13;
  return h >>> 0;
};
const P = 8;
const events = [];
for (let i = 0; i < 100_000; i++) {
  const ad = i % 10 < 3 ? 'ad-viral' : `ad-${i % 997}`;   // 30% go to one ad
  events.push({ ad, clickId: `c${i}` });
}
// A salted key "ad#3" goes to the ad's home partition plus 3, so salts never collide.
const partitionOf = (key) => {
  const [base, salt] = key.split('#');
  return (hash(base) + Number(salt ?? 0)) % P;
};
function load(keyOf) {
  const perPartition = new Array(P).fill(0);
  for (const e of events) perPartition[partitionOf(keyOf(e))]++;
  const max = Math.max(...perPartition), avg = events.length / P;
  return `${perPartition.join(' ')}  (max/avg ${(max / avg).toFixed(2)})`;
}
console.log('by ad_id:        ', load((e) => e.ad));
const HOT = new Set(['ad-viral']), SALTS = 8;
const salted = (e) => (HOT.has(e.ad) ? `${e.ad}#${hash(e.clickId) % SALTS}` : e.ad);
console.log('hot ad salted:   ', load(salted));

// Stage 1 counts per salted key; stage 2 strips the salt and sums the partial counts.
const stage1 = new Map();
for (const e of events) stage1.set(salted(e), (stage1.get(salted(e)) ?? 0) + 1);
const stage2 = new Map();
for (const [k, n] of stage1) { const ad = k.split('#')[0]; stage2.set(ad, (stage2.get(ad) ?? 0) + n); }
const partials = [...stage1.keys()].filter((k) => k.startsWith('ad-viral#')).length;
console.log(`ad-viral total after merge: ${stage2.get('ad-viral')} from ${partials} partial counts`);
```

```output
by ad_id:         8564 8011 9270 9122 7858 9331 8643 39201  (max/avg 3.14)
hot ad salted:    12509 11795 12971 12887 11511 13053 12359 12915  (max/avg 1.04)
ad-viral total after merge: 30000 from 8 partial counts
```

Partitioned by `ad_id`, the partition holding the viral ad receives 39,201 events, more than three times the average; the whole pipeline's speed is set by that one task. With the hot ad salted, the busiest partition is only 4% above average, and stage two rebuilds the exact total of 30,000 from 8 partial counts. One detail in the code matters: the partitioner sends salt `s` to the ad's home partition plus `s`, rather than hashing the salted string. An earlier version hashed `ad-viral#0` … `#7` and several of them happened to collide on the same partitions, leaving the skew only halved; with few salts and few partitions, explicit placement beats hashing.

Salting has costs: a second aggregation stage, an extra few seconds of latency for that ad's totals, and the need to know which ads are hot. Detection is usually automatic: the stream job counts per-ad rates and publishes a "hot list" that edge servers or a repartitioning step read; salting every ad all the time would make every count two-stage for no benefit.

### Ordering and partitions

Kafka keeps order only within a partition. Partitioning by ad keeps each ad's clicks in arrival order, which is convenient but not essential: counts do not depend on order, and windowing uses event time, not arrival order. This is worth saying in an interview, because candidates often spend time protecting an ordering the problem does not need.

| Partition key | Load balance | Counting cost | Hot-ad behaviour | Choose this when |
|---|---|---|---|---|
| `ad_id` | Even on average | Local per task | One partition overloaded | Default, with salting for detected hot ads |
| `ad_id` + salt for hot ads | Even | Two stages for hot ads | Spread over salts | Viral ads are a known risk |
| Click id (random) | Perfect | Shuffle and merge for every ad | No hot partition | Pre-aggregation stage before a keyed stage |
| Advertiser id | Uneven | Local per advertiser | Large advertisers overload | Rarely; only for per-advertiser logic |

```quiz
Q: An ad gets 60,000 clicks per second during a live event; each stream task handles 20,000 events per second, and the topic has 128 partitions keyed by `ad_id`. What happens, and what is the fix?
- [ ] Nothing, because 128 partitions × 20,000 per second is ample capacity
- [x] That ad's partition and task receive 60,000 per second, three times what one task handles, so its lag grows without bound; salt the ad over at least 4 sub-keys and merge partial counts in a second stage
- [ ] Kafka automatically splits hot partitions; no change needed
- [ ] Switch to processing-time windows so the task can skip events
> Total capacity is irrelevant when one key maps to one partition and one task: 60,000 per second on a task that handles 20,000 means lag grows by 40,000 events every second. Salting over 4 sub-keys gives 15,000 per second per task (use more for headroom), and because counts add, a second stage restores the exact total. Kafka does not split partitions automatically, and changing the time semantics does not reduce the work.
```

## Windowed aggregation and late events {#d10-ad-window-aggregation}

**Windowed aggregation** means grouping an endless stream into finite time buckets (windows) and computing a result per bucket, such as "clicks on ad 881 between 10:00 and 10:01". **Late events** are events that arrive after the system might reasonably have considered their window finished: the phone was offline, a server buffered, a network hiccupped. A streaming system must decide when a window's result is ready to publish, and what to do with events for it that arrive afterwards. Those two decisions control the trade-off between freshness and completeness.

### Event time versus processing time

**Processing time** is the clock of the machine processing the event. **Event time** is when the click actually happened. Counting by processing time is simple (put the event in whatever minute it is now) but wrong for billing and analysis: a backlog after an outage would pile an hour of clicks into the minute the pipeline recovered, and replaying last week's data would put it all in today's windows. Counting by event time gives the same answer whenever and however often the data is processed, which is what makes replays and reconciliation possible. The cost is that the system must wait, because it never knows for certain that all of a minute's events have arrived.

### Window types

- **Tumbling windows**: fixed size, back to back, no overlap: 10:00-10:01, 10:01-10:02. Each event belongs to exactly one window. The right choice for per-minute counts.
- **Sliding (hopping) windows**: fixed size, starting at regular intervals that are shorter than the size: "last 5 minutes, updated every minute". Each event belongs to several windows. Good for "top ads in the last 5 minutes".
- **Session windows**: per key, a window that stays open while events keep arriving and closes after a gap of inactivity. Good for user behaviour, rarely for billing counts.

A practical trick: compute only one-minute tumbling counts in the stream, and build larger or sliding windows by summing minute counts at query time. Sums of minute counts are exact, and the stream job stays simple.

### Watermarks: deciding a window is complete

A **watermark** is the stream processor's running estimate of "event time has now reached T: I do not expect any more events older than T". When the watermark passes a window's end, the window **fires**: its result is emitted. A common way to compute it is a **bounded out-of-orderness** rule: watermark = largest event time seen so far − a fixed bound (say 30 s). The bound is chosen from measurements: if 99.9% of events arrive within 30 s of their event time, most windows are complete when they fire.

Some events will still be later than the watermark. **Allowed lateness** keeps a window's state for an extra period after it fires; late events within that period update the window and cause an **updated result** to be emitted (the sink overwrites the previous total, which is why aggregates are stored as absolute values). Events later than that are sent to a **side output**: not dropped silently, but routed to a separate stream where they are counted and kept for the batch path. Apache Flink and Apache Beam expose all three ideas (watermarks, allowed lateness, side outputs for late data) under these names.

The program runs eleven out-of-order events through one-minute windows with a 30 s watermark bound and 60 s of allowed lateness:

```js title="watermarks.js"
// One-minute tumbling windows on event time, with a watermark that trails the largest
// event time seen by 30 s, and 60 s of allowed lateness. Events arrive out of order.
// Times are seconds after 12:00:00; "at" is when the event reaches the processor.
const events = [
  { at: 5, t: 3 }, { at: 20, t: 18 }, { at: 41, t: 40 }, { at: 62, t: 58 },  // 58 is late-ish
  { at: 70, t: 65 }, { at: 80, t: 50 },             // 50 arrives after 65: out of order
  { at: 95, t: 92 }, { at: 101, t: 55 },            // 55 arrives after window 0 fired
  { at: 130, t: 125 }, { at: 200, t: 190 },
  { at: 205, t: 59 },                               // 59 is past allowed lateness
];
const WINDOW = 60, BOUND = 30, LATENESS = 60;
const counts = new Map(), fired = new Set();
let watermark = -Infinity;
const fmt = (w) => `[${w}-${w + WINDOW})`;

for (const e of events) {
  const w = Math.floor(e.t / WINDOW) * WINDOW;
  if (watermark >= w + WINDOW + LATENESS) {
    console.log(`at ${e.at}s: event t=${e.t} for ${fmt(w)} too late -> side output`);
  } else {
    counts.set(w, (counts.get(w) ?? 0) + 1);
    if (fired.has(w)) console.log(`at ${e.at}s: late event t=${e.t} -> UPDATE ${fmt(w)} = ${counts.get(w)}`);
  }
  watermark = Math.max(watermark, e.t - BOUND);
  for (const [win, n] of [...counts].sort((a, b) => a[0] - b[0])) {
    if (!fired.has(win) && watermark >= win + WINDOW) {
      fired.add(win);
      console.log(`at ${e.at}s: watermark ${watermark}s -> FIRE ${fmt(win)} = ${n}`);
    }
  }
}
```

```output
at 95s: watermark 62s -> FIRE [0-60) = 5
at 101s: late event t=55 -> UPDATE [0-60) = 6
at 200s: watermark 160s -> FIRE [60-120) = 2
at 205s: event t=59 for [0-60) too late -> side output
```

Trace it. The first window `[0-60)` collects events at 3, 18, 40, 58 and also 50, which arrived out of order after the event at 65; because counting is by event time, 50 still goes in the right window. The window does not fire when the clock passes 60, nor when the event at 65 arrives (watermark 35), but at the event with time 92, which moves the watermark to 62, past the window's end: it fires with 5. The event at 55 arrives at 101, after the firing but within the 60 s of allowed lateness, so the window updates to 6 and a new total is written. Window `[60-120)` fires only at 200, when the event at 190 moves the watermark to 160; a quiet stream holds windows open, which is why real systems also advance watermarks on idle partitions after a timeout. Finally, the event at 59 arrives at 205: the watermark (160) is past the window's end plus lateness (120), so it goes to the side output. The batch path will still count it.

### Choosing the numbers

The watermark bound and allowed lateness trade freshness against completeness and memory:

- A **small bound** (5 s) fires windows quickly, good for dashboards, but more events arrive after firing and cause updates.
- A **large bound** (5 minutes) makes first results more complete but delays every dashboard by 5 minutes.
- **Allowed lateness** keeps window state in memory longer: one window per active ad per minute of lateness. An hour of lateness for 2 million ads means up to 120 million open windows.

A common setting for this problem: a bound of 10 to 30 s (dashboards within a minute), allowed lateness of 10 to 60 minutes (covering most network and buffering delays), and the side output plus the batch path for anything later, such as phones that come online the next morning. Measure lateness as a distribution (event time versus ingest time) and choose the bound from its percentiles.

### State, checkpoints and exactly-once in the stream

The stream job's state (open windows, recent click ids) must survive crashes. Flink takes periodic **checkpoints**: it injects markers into the input streams, and each operator, on receiving the markers, snapshots its state to durable storage, together with the input offsets at that point. After a crash, the job restores the last checkpoint and re-reads the log from the saved offsets. The state and the input position then agree, so each event affects the state **exactly once**, even though some events are physically processed twice.

Output is the harder part. Windows that fired after the checkpoint will fire again after recovery. Either the sink takes part in the checkpoint (a transactional sink that commits only when the checkpoint completes, such as Kafka transactions), or the writes are **idempotent**: writing `(ad-881, 10:00) = 412, version 3` twice leaves the same row. For aggregates, idempotent upserts of absolute totals are simpler and are the usual choice ([[d4-exactly-once-scope]]).

| Choice | Latency | Completeness | Cost | Choose this when |
|---|---|---|---|---|
| Processing-time windows | Lowest | Wrong under backlogs and replays | Lowest | Operational metrics where "now" is what matters |
| Event time, small bound, long lateness | Low first result | Complete after updates | Window state for the lateness period | Dashboards that tolerate revisions |
| Event time, large bound | High | High at first result | Delay on every window | Downstream consumers that cannot handle updates |
| Batch over the full day | Hours | Complete | Recompute cost | Billing and final numbers |

```quiz
Q: A dashboard shows clicks per minute. The team sets the watermark bound to 2 s and allowed lateness to 0, because "the dashboard must be fast". What will advertisers see, and what is a better setting?
- [ ] Exact counts with 2-second freshness
- [x] Undercounts for most minutes, because events more than 2 s late are dropped from the stream totals; keep the small bound but allow lateness of tens of minutes so windows update, and route anything later to the batch path
- [ ] Overcounts, because late events are counted twice
- [ ] No change from a large bound, because the watermark only affects memory
> With zero allowed lateness, every event later than the watermark goes to the side output instead of its window, so the published totals stay low and never recover in the stream. Clicks from mobile networks routinely arrive seconds late. A small bound is fine for freshness as long as lateness is allowed and the sink accepts updated totals. Events are not counted twice; they are missing.
```

## Deduplication and batch reconciliation {#d10-ad-dedup-reconcile}

**Deduplication** removes repeated records of the same click, so each real click is counted once. **Batch reconciliation** is the process of recomputing counts from the complete raw data after the fact and comparing them with the counts the streaming path produced, turning any difference into recorded adjustments. Together they are how a system that processes events at least once, in a hurry, still produces bills that are exact.

### Where duplicates come from

- **Clients**: a browser double-click, or an app that retries a beacon because the response was lost.
- **Edge to log**: an edge server retries an append after a timeout, although the first attempt succeeded.
- **Inside the pipeline**: the stream job restarts and re-reads part of the log; a backfill reprocesses a day.
- **Deliberate repetition**: the same user clicking the same ad twelve times in a minute. Technically separate clicks; usually not billable. This is invalid traffic, a policy question rather than a technical duplicate.

The pipeline-internal duplicates are handled by checkpoints and idempotent sinks (deep dive 2). The others need a **dedup key** that is the same for every copy of one click and different for different clicks.

### Choosing the dedup key

A random id generated per request is useless: each retry gets a new one. The key must come from something stable. The ad server issues each **impression** (each showing of an ad) a unique id and signs it into the ad's link. The click id is then derived from the impression id, for example `click_id = hash(impression_id)`, so a double-click, a retried beacon and a re-sent edge write all carry the same click id. The policy "at most one billable click per impression" follows naturally; many platforms add rules such as "at most one billable click per user per ad per few minutes" on top, which are fraud rules handled the same way.

### Dedup in the stream

The stream job keeps the set of click ids seen within a **dedup window** (10 minutes in the estimates) in its keyed state, partitioned like the events. Each event checks the set; if the id is there, it is dropped; if not, it is added with an expiry. State size is bounded by rate × window, so the window is a cost trade-off: longer windows catch later duplicates and cost more memory.

A **Bloom filter** is sometimes suggested here to save memory. It never misses a duplicate, but it sometimes reports a new click as "seen before" (a false positive), which would silently drop real, billable clicks. For a dashboard that may be acceptable; for billing, an exact set (in an embedded store such as RocksDB, which spills to disk) or an exact batch dedup is required. Similarly, **HyperLogLog** sketches (Redis implements them with a standard error of 0.81%) are excellent for approximate *unique user* counts, but they cannot produce billable click counts.

Duplicates later than the dedup window get through the stream. That is acceptable only because the batch path exists.

### The batch path

Every night (or every hour), a batch job reads the complete raw data for the period from the archive. It has everything the stream lacked: the whole day of click ids at once, so deduplication is exact over any distance in time; all late events, including those the stream sent to the side output; and the **final fraud labels**. Fraud detection is partly real-time (simple rules: impossible click rates, known bot user agents, data-centre IP ranges) and partly offline (models that look at patterns across hours and many users). The industry distinguishes general invalid traffic, filterable by lists and simple rules, from sophisticated invalid traffic that needs analysis; much of the latter is only identified hours later, after the stream has already counted those clicks.

The batch output is the **final** count per ad and advertiser per day. Reconciliation compares it with the stream's provisional totals:

```js title="reconciliation.js"
// The streaming path deduplicates click ids it has seen in the last 10 minutes; the daily
// batch job deduplicates over the whole day and drops clicks later flagged as fraud.
// Reconciliation compares the two per ad and produces billing adjustments.
const clicks = [];                       // [arrival minute, clickId, adId]
let n = 0;
for (let m = 0; m < 60; m++) {
  clicks.push([m, `c${n++}`, 'ad-1'], [m, `c${n++}`, 'ad-2']);
  if (m % 2 === 0) clicks.push([m, `c${n++}`, 'ad-3']);
}
clicks.push([3, 'c4', 'ad-2']);          // client retry 2 minutes after the original
clicks.push([45, 'c10', 'ad-1']);        // a retry replayed 40 minutes later (queue backlog)
clicks.sort((a, b) => a[0] - b[0]);
const fraud = new Set(['c90', 'c91', 'c92', 'c93']);   // flagged hours later by the fraud model

const DEDUP_TTL = 10;
const lastSeen = new Map(), stream = new Map();
for (const [m, id, ad] of clicks) {
  if (lastSeen.has(id) && m - lastSeen.get(id) < DEDUP_TTL) continue;  // duplicate inside TTL
  lastSeen.set(id, m);
  stream.set(ad, (stream.get(ad) ?? 0) + 1);
}

const batch = new Map(), unique = new Map();
for (const [, id, ad] of clicks) unique.set(id, ad);          // whole-day dedup
for (const [id, ad] of unique) if (!fraud.has(id)) batch.set(ad, (batch.get(ad) ?? 0) + 1);

console.log('ad    stream  batch  adjustment');
for (const ad of ['ad-1', 'ad-2', 'ad-3']) {
  const s = stream.get(ad), b = batch.get(ad), d = b - s;
  console.log(`${ad}  ${String(s).padStart(6)} ${String(b).padStart(6)}  ${d === 0 ? '0' : (d > 0 ? '+' : '') + d}`);
}
console.log(`raw events ${clicks.length}, unique ${unique.size}, fraud ${fraud.size}`);
```

```output
ad    stream  batch  adjustment
ad-1      61     58  -3
ad-2      60     59  -1
ad-3      30     29  -1
raw events 152, unique 150, fraud 4
```

Follow each ad. `ad-2`'s click `c4` was retried two minutes later; the stream's 10-minute dedup window caught it, so the stream counted 60. `ad-1`'s click `c10` was replayed 40 minutes later, outside the window, so the stream counted it twice (61). The fraud model, run later, flagged four clicks: two on `ad-1`, one each on the others. The batch job, deduplicating over the whole hour and applying the labels, finds 58, 59 and 29. The adjustments, −3, −1 and −1, are exactly the late duplicate plus the fraud for each ad. In this run every adjustment is negative, the usual direction (late duplicates and fraud inflate stream counts), but adjustments can be positive too, when clicks went to the stream's side output as too late and the batch path counted them.

### What reconciliation does with differences

1. **Compute** final counts per ad and day from raw data; compare with the stream's totals for the same keys.
2. **Check tolerances**: small differences (well under 0.1%) are expected; large ones signal a bug or an incident (a stream job that lost data, a fraud model that went wild) and block automatic billing until a person looks.
3. **Record adjustments** as new rows, not edits: `(advertiser, day, stream_total, final_total, adjustment, reason)`. Billing uses the final total; the audit trail shows why it differs from what the dashboard said.
4. **Publish**: mark the day `final` in the API, update dashboard history to final numbers, and send invoices.
5. **Late corrections**: if fraud is found days later, run the batch again for those days and issue a credit as a further adjustment, never by silently changing an issued invoice.

### Lambda or kappa

Running two code paths (stream and batch) that must agree on the definition of a valid click is the main cost of the **lambda architecture**: two implementations of the counting rules drift apart. The **kappa architecture** keeps one streaming code path and produces "final" numbers by re-running the same job over the retained log with long allowed lateness and the latest fraud labels joined in. It removes the duplicate logic, but needs the log (or the archive, readable as a stream) to hold the full period, and a replay framework. Many teams end with a hybrid: one shared library defines validity and counting, used by both a streaming job and a batch job, so the code is written once even if it runs twice ([[d5-lambda-kappa]]).

| Approach | Accuracy | Latency to final | Cost and complexity | Failure behaviour | Choose this when |
|---|---|---|---|---|---|
| Stream only, at-least-once | Overcounts duplicates outside the window | Seconds | Lowest | Duplicates on restart unless sinks are idempotent | Dashboards, not billing |
| Stream with exact keyed dedup and idempotent sinks | Exact within the dedup window | Seconds | State grows with window | Restores from checkpoints | Provisional counts and budget pacing |
| Batch only | Exact | Hours | Simple jobs | Rerun the job | Billing when no real-time view is needed |
| Lambda (stream + batch + reconciliation) | Exact final, fast provisional | Seconds and hours | Two paths to keep consistent | Batch corrects stream | Ad billing (this lesson) |
| Kappa (replayable stream) | Exact if replay includes late data | Seconds, final after replay | One code path; long retention | Replay to fix | Teams with mature streaming infrastructure |

```quiz
Q: An interviewer asks: "Can you guarantee exactly-once counting so you can bill straight from the stream?" Which answer is strongest?
- [ ] Yes: enable Kafka exactly-once and Flink checkpoints, and the stream totals are the bill
- [ ] No: distributed systems cannot count accurately, so bills are always estimates
- [x] Checkpoints and idempotent or transactional sinks make each logged event affect the counts once, but that does not remove duplicates that arrive as separate log entries outside the dedup window, late events past allowed lateness, or fraud found later; so bill from a batch recomputation and reconcile
- [ ] Yes, as long as a Bloom filter removes duplicates before counting
> Stream exactly-once covers processing of the events in the log: a crash does not count an event twice. It says nothing about two different log entries for the same click, events the stream judged too late, or clicks later labelled as fraud. Those are why billing uses a complete batch computation with reconciliation. Bloom filters drop some real clicks through false positives, which is unacceptable for billing.
```

## Scaling and bottlenecks

| Bottleneck | Symptom | Fix |
|---|---|---|
| Hot ad | One partition's consumer lag grows | Hot-key detection, salting, two-stage aggregation |
| Log throughput | Producer latency rises at peak | More partitions and brokers; batching and compression at the edge |
| Stream state size | Checkpoints slow, recovery long | Shorter dedup window; incremental checkpoints; more parallelism |
| Late-data volume | Many window updates; sink write load | Larger watermark bound; coalesce updates per minute |
| OLAP query load | Dashboard latency spikes | Pre-rolled hourly and daily tables; query caching; limit time ranges per query |
| Batch job runtime | Final numbers late | Partition the archive by date and ad; incremental (hourly) batch runs |
| Archive size | Storage cost | Columnar compression, cold storage tiers, dropping fields not needed for audit |

**Multiple regions.** Clicks are received and logged in the region nearest the user. Each region aggregates its own clicks; a global view sums regional minute counts, which is valid because counts add. Deduplication must then be global for clicks that could be recorded in two regions (a retry routed elsewhere); deriving the click id from the impression id makes this possible in the batch path, which reads all regions' archives together.

## Failure walkthroughs

### The stream job crashes

1. A task manager dies. Flink restarts the job from the last checkpoint (say 30 s old), restoring open windows and dedup state, and rewinds the log offsets to that checkpoint.
2. The job re-reads 30 s of events. Windows that fired during those 30 s fire again with the same totals; the sink upserts `(ad, window) = total` and the rows end unchanged.
3. Dashboards show a short delay. Counts are neither lost nor doubled.

### A log broker fails

The partitions it led elect new leaders among their in-sync replicas. Edge producers with `acks=all` see a few failed writes and retry; the idempotent producer prevents duplicates from those retries. Events stay in the edge server's local buffer until acknowledged, so nothing is lost; a few seconds of extra latency on redirects is the visible effect.

### A regional outage delays an hour of mobile clicks

Phones buffer clicks and send them when the region is back, an hour late. The stream's allowed lateness (say 30 minutes) is exceeded, so these clicks go to the side output and do not appear in the provisional dashboard for that hour. The batch path includes them; reconciliation produces positive adjustments for the affected ads, and the dashboard's history is updated when the day is finalised. The side-output volume metric spikes, which tells operators to expect this.

### The fraud model flags a click farm two days later

Clicks from a cluster of devices are labelled invalid on day three. The batch job reruns for days one and two with the new labels; reconciliation produces negative adjustments; billing issues credits on the next invoice with a reason code. The raw events are not deleted, only labelled, so the decision can be reviewed or reversed.

### A bug double-counts in the stream for six hours

A deploy breaks the dedup step. Monitoring compares the stream's duplicate rate and per-ad click rates with their usual ranges and alerts. Dashboards were wrong for six hours, but bills come from the batch path, which uses its own dedup over raw data, so invoices are unaffected. After the fix, the stream job can be replayed from the log for those six hours to correct dashboard history.

## Trade-offs and alternatives

| Choice | Option A | Option B | Guidance |
|---|---|---|---|
| Click capture | Redirect | Beacon | Redirect for billable clicks; beacon for non-billable interactions |
| Time semantics | Processing time | Event time | Event time for anything billed or replayed |
| Partition key | `ad_id` | Random then keyed | `ad_id` with salting for hot ads |
| Dedup state | Exact keyed set | Bloom filter | Exact for billing; Bloom only for approximate dashboards |
| Sink semantics | Transactional | Idempotent upserts of totals | Idempotent upserts: simpler, works with any store that can upsert |
| Architecture | Lambda | Kappa | Lambda with shared counting code is common; kappa when replay infrastructure is strong |
| Aggregate store | OLAP column store | Key-value counters | OLAP for flexible time-range queries; key-value for a few fixed lookups (budget pacing) |

## In real systems

Large ad platforms have published variations on this design. Google's Photon paper (2013) described joining query and click event streams exactly once across data centres for ad billing, using a shared, replicated record of processed event ids. The Dataflow model paper (2015), which led to Apache Beam, introduced much of today's vocabulary for watermarks, triggers and allowed lateness using advertising examples. Kafka plus Flink (or Spark Structured Streaming), with ClickHouse, Druid or Pinot for aggregates and a data lake for the batch path, is the common open-source assembly. Industry bodies define invalid traffic categories and audit measurement methods, which is one reason platforms keep raw events and labelling decisions for years.

## Common mistakes

- **Updating a counter row per click.** Hot rows serialise; the database becomes the bottleneck. Fix: a log and windowed aggregation.
- **Counting by processing time.** Backlogs and replays put clicks in the wrong minutes. Fix: event time with watermarks.
- **Dropping late events silently.** Totals are low forever. Fix: allowed lateness, side outputs, and the batch path.
- **Random request ids as dedup keys.** Retries get new ids. Fix: derive the click id from the signed impression id.
- **Bloom filters or HyperLogLog for billable counts.** Both are approximate. Fix: exact dedup for billing; sketches for dashboards and unique users.
- **Writing increments to the sink.** Replays double-count. Fix: absolute totals with versions, upserted.
- **Billing from the stream.** It cannot see late fraud labels or far-apart duplicates. Fix: final counts from batch, with reconciliation and recorded adjustments.
- **Ignoring hot ads.** One partition lags while others idle. Fix: detection, salting and two-stage aggregation.

## Interview perspective

### A 45-minute walkthrough

| Time | Phase | What to say and draw |
|---|---|---|
| 0-5 min | Clarify | Clicks only or impressions too; freshness for dashboards; billing accuracy; fraud; regions; retention |
| 5-10 min | Requirements and estimates | 10B/day ≈ 116k/s average, 350k/s peak; 105 MB/s; 63 TB of log; 1.5 PB archive; dedup state ≈ 8 GB for 10 minutes |
| 10-15 min | API and data model | Signed redirect; provisional vs final in the API; raw events, minute aggregates (absolute totals with versions), billing rows |
| 15-22 min | High-level design | Edge → log → stream → OLAP → dashboard; log → archive → batch → reconciliation → billing |
| 22-35 min | Deep dives | Partitioning by ad and salting hot ads; event-time windows, watermarks, lateness, side outputs; dedup keys, stream vs batch dedup, reconciliation, lambda vs kappa |
| 35-42 min | Failures and scale | Stream crash and replay, broker failure, late mobile clicks, fraud found later, dedup bug |
| 42-45 min | Wrap up | Metrics (consumer lag, watermark delay, late-event rate, duplicate rate, reconciliation difference), evolution |

### Questions and follow-ups

- **"Why not a database counter per ad?"** Write rate and hot rows; show the arithmetic.
- **"How do you handle a viral ad?"** Salting and two-stage aggregation; why counts can be split and medians cannot.
- **"What about late events?"** Event time, watermark bound from measured lateness, allowed lateness with updates, side output to batch.
- **"How do you avoid double billing?"** Stable click ids from impressions, exact dedup in batch, idempotent sinks, reconciliation with recorded adjustments.
- **"Exactly-once?"** Precisely what checkpoints give, and what they do not.
- **"How would you detect click fraud?"** Real-time rules at the edge and in the stream, offline models later, labels rather than deletions, and the batch path to apply them.

**Strong signals:** separating provisional and final numbers, event time with watermarks, stable dedup keys, idempotent absolute-total writes, and reconciliation with an audit trail. **Mistakes that cost candidates:** per-click database updates, processing-time windows, Bloom filters or HyperLogLog for billing, and "Kafka exactly-once solves it".

```quiz
Q: Which design best meets "dashboard within a minute, bills exact, survive replays" at 350,000 clicks per second?
- [ ] Edge servers increment per-ad counters in a sharded key-value store; billing reads the counters at midnight
- [ ] Write every click to a relational table and run GROUP BY queries for dashboards and bills
- [x] Edge servers append to a partitioned log; a stream job counts one-minute event-time windows with dedup and upserts absolute totals for dashboards; a daily batch over archived raw events computes final counts, reconciled with the stream into recorded adjustments
- [ ] A stream job with processing-time windows writes the bill directly, using a Bloom filter for dedup
> The log-plus-two-paths design meets every requirement: the log absorbs the rate and allows replay; event-time windows and idempotent totals keep dashboards correct under replays; the batch path gives exact, auditable final numbers. Counter increments double-count on retries and cannot be recomputed; relational GROUP BY over raw rows does not keep up; processing-time windows and Bloom filters make bills wrong.
```

## Practice

### Easy: pick the window and key

For each requirement, choose the window type, partition key and whether the result needs exact deduplication: (a) clicks per ad per minute for the dashboard; (b) "top 10 ads in the last 15 minutes, updated every minute"; (c) unique users who clicked each campaign today; (d) the number of billable clicks per advertiser for yesterday.

> [!HINT] Hint
> Ask whether each event belongs to one bucket or several, whether results must add up across partitions, and whether the number is used for money.

**Solution.** (a) One-minute tumbling windows on event time, keyed by `ad_id`; stream dedup within its window is enough because the number is provisional. (b) Sum the minute counts from (a) over the last 15 minutes at query time (equivalent to a 15-minute window sliding every minute); a top-k over the summed counts; no extra dedup. (c) A HyperLogLog sketch per campaign per day, keyed by campaign; sketches merge across partitions and minutes; approximate is fine for reporting, not for billing. (d) A daily batch job over raw events, keyed by advertiser after joining ads to advertisers, with exact dedup over the whole day and fraud labels applied.

### Medium: size the dedup state and partitions

Peak traffic is 500,000 clicks per second. The stream dedups over 20 minutes; each stored click id costs 48 bytes including overhead. One stream task handles 25,000 events per second, and you want 50% headroom. The biggest single ad peaks at 40,000 clicks per second. (1) How large is the dedup state? (2) How many tasks and partitions? (3) How many salts does the biggest ad need?

> [!HINT] Hint
> State is rate × window × bytes. Tasks come from rate ÷ per-task capacity with headroom. Salts must bring the hot ad below one task's capacity, also with headroom.

**Solution.**

1. 500,000 × 1,200 s = 600 million ids × 48 B ≈ **28.8 GB**, spread across the tasks (about 0.6 GB each with 48 tasks), held in an embedded store that can spill to disk.
2. 500,000 / 25,000 = 20 tasks at full load; with 50% headroom, 30. Partitions should be at least the task count and allow growth: 64 partitions, with 32 to 48 tasks.
3. With headroom, a task should take at most about 16,700 per second (25,000 / 1.5). 40,000 / 16,700 ≈ 2.4, so at least 3 salts; use 4 or 8 to allow for growth, placed on distinct partitions.

### Hard: budget pacing on top of the counts

Advertisers set daily budgets (for example $5,000 per day at $0.50 per click). The platform must stop showing an ad within about a minute of its budget running out, across 30 ad-serving regions, without overspending by more than 2%. Clicks are counted by the pipeline above. Design budget pacing: where the spend counter lives, how ad servers learn that a budget is exhausted, and how to handle the lag between a click and its count.

> [!HINT] Hint
> The stream's counts are fast but provisional and arrive a minute late; meanwhile ad servers keep serving. Think about what fraction of the budget can be spent during that minute, and about slowing down before the limit rather than stopping at it.

**Solution.**

1. **Spend from the stream.** The stream job also maintains per-ad (and per-campaign) spend for today: provisional clicks × price, updated every few seconds, written to a low-latency key-value store keyed by campaign. These numbers include some duplicates and fraud; that errs towards stopping early, which is the safe direction.
2. **Exposure during lag.** At most about a minute passes between a click and its count. If a campaign spends $5,000 per day evenly, a minute is about $3.50; but at a spike (a viral moment) it may spend $100 in a minute. So stopping exactly at the limit overspends by up to a minute's spend at the current rate.
3. **Pacing, not just stopping.** Ad servers read each campaign's remaining budget and recent spend rate every few seconds from a replicated, read-optimised copy in their region. They throttle serving as the remaining budget approaches the expected in-flight spend: serve with probability falling towards zero when `remaining < 2 × (spend rate × lag)`. This keeps overspend within the 2% target even at spikes.
4. **Region split.** Allocate each region a share of the remaining budget proportional to its recent spend, refreshed every minute, so 30 regions do not each spend the last dollar. Unused share is reallocated.
5. **Hard stop.** When provisional spend reaches the budget, the campaign is marked exhausted; the flag propagates to all regions within seconds.
6. **Settling.** Billing uses final counts. If final spend exceeds the budget (because provisional counts lagged), the platform absorbs the overspend beyond the contract's allowance rather than charging it, a policy many platforms state explicitly; if final spend is lower (fraud removed), the advertiser is billed less, and tomorrow's pacing is unaffected.

## Quick revision {#quick-revision}

- Two products from one log: provisional per-minute counts in seconds (dashboards, pacing) and final, exact counts in hours (billing, audit). The API labels which is which.
- Estimates: 10B clicks/day ≈ 116k/s average, about 350k/s at 3× peak; 300 B events ≈ 105 MB/s peak; 7-day log ≈ 63 TB replicated; 7-year archive ≈ 1.5 PB; 10-minute dedup state ≈ 8 GB.
- Capture by signed redirect (reliable) or beacon (no latency, lossy); edge servers append to the log with `acks=all` before redirecting and buffer locally during outages.
- A partitioned log absorbs bursts and allows replay; partition by `ad_id`; salt hot ads and aggregate in two stages, which works because counts add.
- Event time, not processing time; tumbling one-minute windows, larger windows by summing minutes.
- Watermark = max event time − bound; windows fire when the watermark passes their end; allowed lateness emits updated totals; later events go to a side output and the batch path.
- Checkpoints give exactly-once state updates; sinks upsert absolute totals with versions so replays are harmless.
- Dedup key derived from the signed impression id; stream dedup over a bounded window; exact dedup in batch. Bloom filters and HyperLogLog are approximate: not for billing.
- Fraud: fast rules in real time, models later; label, never delete.
- Reconciliation: batch final counts vs stream totals per ad and day; tolerances; adjustments recorded as new rows; credits for late findings.
- Lambda (two paths, shared counting code) vs kappa (one replayable stream).

## Key takeaways {#key-takeaways}

- Separate fast provisional counts from slow final counts; bill only from the final ones, and say which is which in the API.
- Put clicks into a durable, partitioned log first; it absorbs bursts, decouples components and makes every downstream mistake fixable by replay.
- Count by event time with watermarks and allowed lateness, and never drop late events silently.
- Deduplicate with keys derived from what the click is (the impression), exactly in batch, and make every write idempotent by storing absolute totals.
- Hot ads break partitioning by key; detect them and split their counting into salted partial counts that are summed afterwards.
- Reconciliation with recorded adjustments is what turns an at-least-once, hurried pipeline into numbers that can be invoiced and audited.
