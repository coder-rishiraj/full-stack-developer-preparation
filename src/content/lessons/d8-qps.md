---
summary: Requests per second is the number that turns "how many users" into "how many machines". This lesson teaches how to derive average and peak QPS from daily active users, split it into reads and writes, convert it into concurrent connections with Little's law, and follow it through the system as fan-out multiplies one user action into many internal requests.
difficulty: intermediate
minutes: 95
objectives:
  - Derive average and peak QPS from DAU, actions per user and a stated peak factor, showing every step of the arithmetic
  - Explain why read/write ratio must be measured per tier, and choose caches, replicas, sharding or queues from it
  - Calculate concurrent requests, open connections and pool sizes with Little's law, and explain why latency spikes multiply them
  - Trace fan-out from one external request to internal QPS per service, and estimate how fan-out amplifies tail latency and retries
  - Present a traffic estimate in an interview as a short chain of stated assumptions that leads to a design decision
---

## Introduction

"We expect ten million users" is how most system conversations begin, and it is not a number any machine can act on. A web server does not know what a user is. It knows how many requests arrive each second, how long each one takes, and how many it is holding at once. Before anyone can say how many servers, how big a database, or whether a cache is needed, someone has to translate the product's audience into those terms.

**Requests per second** — written **QPS** (queries per second) or **RPS** (requests per second); the two are used interchangeably — is that translation. It counts how many requests a component receives in one second. It is measured separately at each tier: the edge (load balancer or CDN), the application servers, each internal service, the cache and the database all have their own QPS, and the numbers differ, sometimes by orders of magnitude.

This lesson builds the method from the ground up. It starts with the conversion from daily active users to an average rate, shows why the average is the wrong number to size for and how to get a peak, splits traffic into reads and writes because they scale in different ways, turns rates into **concurrency** (how many requests or connections exist at the same instant), and finally follows a single user action as it **fans out** into many internal calls. Every step is arithmetic you can do on a whiteboard, and every result is tied to a decision it drives.

The lesson sits in the estimation module. [[d8-estimation-method]] teaches the general habit of back-of-the-envelope reasoning; this lesson applies it to traffic. [[d8-storage]] does the same for bytes, and [[d8-server-requirements]] turns the QPS you compute here into server counts.

## Before you start

- **Back-of-the-envelope method** — rounding, powers of ten and stating assumptions. See [[d8-estimation-method]], [[d8-powers-of-two]] and [[d8-order-of-magnitude]]. You need to be comfortable writing 86,400 as "about 10^5".
- **Average versus peak** — the idea that systems are sized for their busiest moment. [[d8-average-vs-peak]] covers safety margins in general; this lesson applies them to request rates.
- **Latency and throughput** — what a request's duration means and how throughput relates to concurrency. See [[d4-performance-fundamentals]] and [[d4-throughput-concurrency]].
- **The building blocks** — you will see caches ([[d5-caching]]), read replicas ([[d5-read-replicas]]), sharding ([[d5-sharding]]) and queues ([[d5-queues]]) named as consequences of the numbers. You do not need their internals; you need to know roughly what each one is for.

## The intuition: a café counter

A café sells 1,200 coffees a day and is open twelve hours. That is 100 coffees an hour, fewer than two a minute. One barista could handle that if customers arrived evenly. They do not. Between 8:00 and 9:00, 300 people come in, and between 8:15 and 8:30 a train empties and 120 of them arrive within fifteen minutes. The owner who staffed for "two a minute" has a queue out of the door every morning.

Every idea in this lesson has a counterpart at that counter:

- **Daily volume to average rate.** 1,200 a day over 12 hours is the *average*. It tells you how much coffee to buy, not how many baristas to hire.
- **Peak factor.** The busiest hour is three times the average; the busiest quarter-hour is nearly five times. Staffing follows the peak.
- **Reads and writes.** Most customers order a drink (a quick read of the menu, a standard product); a few order catering for an office, which needs the manager and takes ten minutes. They are different kinds of work and they hit different people.
- **Concurrency.** If each order takes three minutes to make and 8 orders arrive per minute at the peak, about 24 drinks are being made at once. That is what decides how many espresso machines you need, and it comes straight from rate × duration.
- **Fan-out.** One "breakfast for the office" order turns into twelve drinks, eight pastries and a card payment. The customer sees one order; the staff see twenty-one tasks.

The analogy stops working in one useful place. A barista who is overwhelmed slows down visibly and customers leave. A server that is overwhelmed often keeps accepting requests, its queues grow, every request gets slower, and slower requests mean *more* requests in progress at once. That feedback loop is why the concurrency section matters as much as the rate.

## What QPS measures

A request rate is only meaningful when three things are pinned down: *what* is being counted, *where*, and *over what window*.

**What.** At the edge, a request is usually one HTTP request. A single page view can be one request (a server-rendered HTML page) or forty (an HTML shell, a dozen API calls, images, scripts, fonts). So "page views per day" and "requests per day" can differ by more than an order of magnitude, and you must say which you mean. Inside the system, the unit changes again: a database counts queries or transactions, a cache counts get and set operations, a message broker counts messages or bytes. The honest way to write an estimate is to name the unit at each tier: "70k API requests/s at the gateway, 3.5k queries/s at the database".

**Where.** Requests thin out or multiply as they move inward. A CDN absorbs most image and script requests so the origin never sees them. A cache absorbs most reads so the database never sees them. In the other direction, one API request can call five services, so internal QPS exceeds external QPS. A single "QPS" for a whole system is almost always the edge number, and almost never the number that decides a database's size.

**Window.** A rate is a count divided by a time. "300 million requests per day" and "3,472 requests per second" describe the same total only if traffic is perfectly even. Over a day it never is. Rates measured over shorter windows (an hour, a minute, a second) reveal bigger peaks. Dashboards that average over five minutes hide bursts that last thirty seconds, and those bursts are what overflow connection pools. When someone quotes a peak, ask "peak over what window?"

Failed requests count too. A request that returns an error still consumed a connection, parsed headers, maybe queried a database before failing. Under overload the error rate rises and clients retry, so the load a component sees can grow precisely when it is least able to handle it. That is part of the fan-out story later.

### Why a single number is still useful

Real traffic is a mix of endpoints with wildly different costs: a health check takes microseconds, a search query takes 200 ms of CPU. Treating them as one number is a simplification, and you should know when it breaks (the [[d8-server-requirements]] lesson splits traffic by cost). But a rate per tier is the backbone of every capacity conversation because it connects everything else. Bandwidth is QPS × bytes per request. Concurrency is QPS × latency. Storage growth is write QPS × bytes per write × time. Server count is QPS ÷ capacity per server. Get the rate wrong by 10× and every downstream number is wrong by 10×.

## From DAU to average and peak QPS {#d8-dau-to-qps}

The standard conversion starts from **daily active users (DAU)** — the number of distinct users who use the product at least once in a day — and multiplies through to a per-second rate. It has three steps, and each one has a judgement call you should state out loud.

### Step 1: requests per day

```text
requests/day = DAU × actions per user per day × requests per action
```

**Actions per user** comes from how the product is used. A chat user might send 40 messages and receive 80 a day. A news reader might open 10 articles. A photo app user might scroll through 50 feed pages. If you are given monthly active users (MAU) instead, convert with an explicit ratio: DAU/MAU is often quoted between about 20% for occasional-use products and 50% or more for daily habits such as messaging. Say which you assume.

**Requests per action** is where front-end design leaks into capacity. Opening a feed might cost one API call for the post list, then one per image (served by the CDN, not your servers), plus a call for unread notifications. Count only the requests that reach the tier you are sizing.

### Step 2: average QPS

```text
average QPS = requests/day ÷ 86,400
```

A day has 86,400 seconds. For mental arithmetic, round it to 10^5: dividing by 100,000 is shifting the decimal point five places, and the result is about 14% low, which is well inside the uncertainty of every other assumption. So one million requests a day is about 10 per second (11.6 exactly); one billion a day is about 10,000 per second (11,574 exactly).

A few conversions are worth memorising because they come up constantly:

| Per day | Average per second | Rounded |
|---|---|---|
| 1 million | 11.6 | ~10 |
| 10 million | 116 | ~100 |
| 100 million | 1,157 | ~1,000 |
| 1 billion | 11,574 | ~10,000 |
| 10 billion | 115,741 | ~100,000 |

### Step 3: peak QPS

```text
peak QPS = average QPS × peak factor
```

The **peak factor** is the ratio of the busiest window's rate to the day's average. It exists because users are not spread evenly over 24 hours: they sleep, commute, and watch television at the same times. Typical values, stated as rough starting assumptions rather than facts:

| Traffic shape | Typical peak factor (busiest hour vs daily average) | Why |
|---|---|---|
| Global product, users spread across time zones | 1.5–2× | One region's night is another's evening |
| Consumer app concentrated in one or two time zones | 2–4× | Strong evening peak, near-zero at 4 a.m. |
| Business tool (one region) | 3–5× | Nothing at night or weekends, everything 9–5 on weekdays |
| Event-driven (ticket sales, sports, flash sales) | 10–100× or more | Everyone arrives in the same minute |

The peak factor also depends on the window. The busiest *hour* might be 2.5× the average, but the busiest *minute* inside that hour can be another 1.5–2× above the hour's average, and the busiest second higher still. For sizing servers, a peak over a minute or so is the useful number: shorter bursts are absorbed by queues and buffers, longer ones are what autoscaling must handle.

### Hands-on: estimates for three products

The program below turns assumptions into rates. Change the numbers and watch which result moves.

```js title="dau-to-qps.js"
// Turn product assumptions into average and peak request rates.
const SECONDS_PER_DAY = 86_400;

function estimate({ name, dau, readsPerUser, writesPerUser, peakFactor }) {
  const avgRead = (dau * readsPerUser) / SECONDS_PER_DAY;
  const avgWrite = (dau * writesPerUser) / SECONDS_PER_DAY;
  const ratio = Math.round(readsPerUser / writesPerUser);
  console.log(
    `${name.padEnd(14)} avg ${String(Math.round(avgRead)).padStart(6)} r/s` +
    ` ${String(Math.round(avgWrite)).padStart(5)} w/s | peak` +
    ` ${String(Math.round(avgRead * peakFactor)).padStart(6)} r/s` +
    ` ${String(Math.round(avgWrite * peakFactor)).padStart(5)} w/s | ${ratio}:1`
  );
}

estimate({ name: 'photo feed', dau: 50e6, readsPerUser: 100,
           writesPerUser: 2, peakFactor: 3 });
estimate({ name: 'chat', dau: 20e6, readsPerUser: 80,
           writesPerUser: 40, peakFactor: 2 });
estimate({ name: 'url shortener', dau: 5e6, readsPerUser: 20,
           writesPerUser: 0.2, peakFactor: 5 });
```

```output
photo feed     avg  57870 r/s  1157 w/s | peak 173611 r/s  3472 w/s | 50:1
chat           avg  18519 r/s  9259 w/s | peak  37037 r/s 18519 w/s | 2:1
url shortener  avg   1157 r/s    12 w/s | peak   5787 r/s    58 w/s | 100:1
```

Three things are worth noticing. First, the photo feed has by far the most traffic, but almost all of it is reads; its 3.5k peak writes per second are modest. Second, chat has a third of the photo feed's reads but five times its writes, which makes it the harder database problem despite the smaller numbers. Third, the URL shortener is small: 6k reads per second at peak is a few servers and a cache. An estimate that says "small" is as valuable as one that says "huge", because it licenses a simple design.

In an interview you would not print six significant figures. You would say "about 60k reads per second on average, call it 200k at peak", and move on.

### Where the peak factor comes from

If you have real traffic data, you do not need to guess the peak factor; you can compute it from the shape of the day. The next program takes the share of daily traffic that arrives in each hour for a consumer app used mostly in one time zone.

```js title="peak-from-curve.js"
// Share of a day's requests arriving in each hour (sums to 100).
// A consumer app in one main time zone: quiet at night, busy evenings.
const hourly = [
  1.0, 0.6, 0.4, 0.3, 0.3, 0.5, 1.2, 2.8, 4.2, 4.6, 4.8, 5.0,
  5.8, 5.6, 4.9, 4.8, 5.0, 6.0, 7.0, 8.4, 9.2, 8.8, 5.9, 2.9,
];
const total = hourly.reduce((a, b) => a + b, 0);
const dailyRequests = 300_000_000;

const avgQps = dailyRequests / 86_400;
const busiest = Math.max(...hourly);
const peakHourQps = (dailyRequests * busiest / total) / 3_600;

console.log('shares sum to', total.toFixed(1));
console.log('busiest hour index', hourly.indexOf(busiest));
console.log('average QPS', Math.round(avgQps));
console.log('peak-hour QPS', Math.round(peakHourQps));
console.log('peak factor', (peakHourQps / avgQps).toFixed(2));
// Inside the busiest hour, minutes and seconds are uneven too.
console.log('with a 1.5x within-hour burst', Math.round(peakHourQps * 1.5));
```

```output
shares sum to 100.0
busiest hour index 20
average QPS 3472
peak-hour QPS 7667
peak factor 2.21
with a 1.5x within-hour burst 11500
```

The busiest hour (20:00–21:00) carries 9.2% of the day's traffic instead of the 4.17% an even spread would give, which is where the factor of 2.21 comes from: 9.2 ÷ 4.17. The final line applies an assumed 1.5× burst inside that hour. That combined factor of about 3.3 over the daily average is why "peak factor 3" is a common default for consumer products. Notice that the quietest hour is 0.3%, about a thirtieth of the busiest: if you autoscale, the fleet at 4 a.m. can be a small fraction of the fleet at 9 p.m.

### Peaks you cannot read off a curve

Daily curves describe ordinary days. The peaks that cause outages usually come from somewhere else, and an estimate should name them:

- **Scheduled events.** A ticket sale that opens at 10:00 sees most of its traffic in the first minutes. A push notification sent to every user at once produces a wave of app opens within seconds. Here the useful number is "how many users act within the first N seconds", not a daily total.
- **Batch and background jobs.** A nightly export, a reindex, a backfill or a cron job that touches every user adds load that is not in the user-facing curve. A job scheduled at "00:00" by every customer of a multi-tenant system is its own spike.
- **Retries and reconnects.** After a brief outage, every client reconnects and retries at once. That **thundering herd** can be several times normal peak and arrives exactly when the system is recovering. [[d7-retry-strategies]] and [[d6-reconnect-resume]] cover the client-side defences (backoff with jitter).
- **Growth.** Capacity is bought for the next six to eighteen months, not for today. Multiply today's peak by the expected growth over that period.

### Presenting the estimate

A good DAU-to-QPS estimate in a design discussion takes under a minute and reads like this:

> "Assume 50 million DAU. Each user loads the feed about 20 times a day, so a billion feed requests a day, about 12k a second on average. Usage is evening-heavy in one region, so peak around 3× — call it 35k a second. Posting is rare, maybe 1 post per user per week, so roughly 7 million posts a day, about 80 a second on average, a few hundred at peak. Reads dominate by about 150 to 1."

Each number is rounded, each assumption is spoken, and the final sentence states the conclusion that will shape the design. That last part matters most: an estimate is only worth doing if it changes a decision.

```quiz
Q: A product has 20 million DAU, each making 50 API requests a day, with a peak factor of 3. Roughly what peak QPS should you plan for at the API tier?
- [ ] About 3,500
- [ ] About 11,600
- [x] About 35,000
- [ ] About 1,000,000
> 20M × 50 = 1 billion requests a day. Divided by 86,400 that is about 11,600 per second on average; × 3 gives about 35,000 at peak. 11,600 is the average, which is the tempting wrong answer: sizing for it means running at three times capacity during the evening peak. One million confuses requests per day with requests per second at the wrong power of ten.
```

## Read/write ratios {#d8-read-write-ratios}

The **read/write ratio** is the proportion of operations that read data versus those that change it. A social feed might be read 100 times for every post written; an analytics ingestion pipeline might write 100 events for every query; a banking ledger sits close to 1:1 because most interactions record a transaction. The ratio matters because reads and writes scale in completely different ways, so the ratio decides which scaling tools are even available to you.

### Why reads and writes scale differently

A **read** does not change anything, so it can be answered by any copy of the data that is fresh enough. You can put the data in a cache, in five read replicas, in a CDN, or in a precomputed view, and add more copies when reads grow. Reads scale by **copying**.

A **write** changes the authoritative state, so it must reach the single place that owns that piece of data (the primary database, the shard leader, the partition leader) and then be propagated to every copy. Adding copies does not help writes; it makes each write *more* expensive, because every replica must apply it. Writes scale by **splitting**: partitioning data so that different writes go to different owners ([[d5-sharding]]), or by **deferring** work behind a queue so that bursts are absorbed and processed at a steady rate ([[d5-queues]]).

That asymmetry gives the core rule of thumb:

| Workload | Typical examples | Main scaling tools |
|---|---|---|
| Read-heavy (10:1 and up) | Feeds, product catalogues, URL redirects, profile pages | Caches, CDNs, read replicas, denormalised read models |
| Balanced (around 1:1 to 3:1) | Chat, banking ledgers, collaborative editing | Partitioning by key, careful consistency choices, fewer replicas |
| Write-heavy (1:10 and below) | Metrics, logs, clickstreams, IoT sensors | Append-only logs, batching, queues, column stores, time-partitioned tables |

The examples are illustrations, not laws. "Social feed is 100:1" is a common interview assumption; your product may differ, and a new feature can flip it.

### The ratio is different at every tier

The ratio users generate and the ratio the database sees are not the same, and confusing them is one of the most common estimation mistakes.

Take a product page with 100 reads for each write at the API. A cache in front of the database answers 95% of reads. The database now sees 5 reads per write: the cache turned a 100:1 workload into a 5:1 workload. Then consider what each write costs inside the database: the row update, two secondary index updates, a write-ahead log record, and replication to two replicas. Measured in disk writes, the database may now be **write-dominated**, even though users mostly read.

```mermaid title="The same traffic, three different ratios"
flowchart LR
  U["Users: 100 reads, 1 write"] --> C["Cache: absorbs 95 reads"]
  C --> D["Database: 5 reads, 1 write"]
  D --> X["Disk: 5 reads, about 4 writes per write (row, 2 indexes, log)"]
```

The lesson for estimation is to state the ratio per tier: "100:1 at the API, about 5:1 at the database after a 95% cache hit rate". The first number justifies the cache; the second decides whether read replicas are worth having.

### Write amplification hiding inside "reads"

Some designs convert reads into writes deliberately. A **fan-out-on-write** feed precomputes each user's timeline: when someone posts, the post is inserted into the timeline of every follower. Reads become cheap single lookups, but one post by a user with 10,000 followers is 10,000 writes. The user-facing ratio is still heavily read-dominated; the storage layer underneath is now handling a large write load. The fan-out section below works through this, and [[d5-cdc-materialized-views]] covers the general pattern of maintaining read models.

The reverse also happens: a read-heavy endpoint that updates a "last seen" timestamp or a view counter on every read turns every read into a write. Those small writes are often the first thing to overload a primary database. Batching them in memory or a counter service and flushing periodically is the usual fix.

### Ratios move

A ratio measured last quarter is not a guarantee. A launch that lets users react to messages can double write traffic overnight. A flash sale turns a 50:1 catalogue into a burst of order writes. A data migration or backfill is entirely writes. Plan for the ratio under the conditions that stress the system, and check the write path separately: caches and replicas hide read growth, but nothing hides write growth from the primary.

### Read-your-writes and the ratio

Read-heavy designs lean on replicas and caches, which lag behind the primary. That is usually acceptable for other users' content. It is not acceptable for a user who has just changed their own profile and reloads the page to see their change. Products that scale reads with replicas therefore route a small fraction of reads — the ones that must see the user's own recent writes — to the primary, or use a version token to wait for the replica to catch up. Those reads count against the primary's capacity. [[d5-read-after-write]] covers the techniques; for estimation, it means the primary's read load is not zero even with replicas.

```quiz
Q: A service has a 200:1 read/write ratio at the API and its primary database is at 90% CPU from write traffic. Which change helps most?
- [ ] Add three more read replicas
- [ ] Increase the cache size so the hit ratio rises from 95% to 99%
- [x] Partition the writes across several primaries, or move non-urgent writes behind a queue
- [ ] Put the API behind a CDN
> The bottleneck is writes on the primary. Replicas, caches and CDNs all scale reads; none of them reduces the number of writes the primary must apply, and replicas each have to replay every write too. Only splitting the writes (sharding) or deferring and batching them (a queue) relieves a write-bound primary. The high read ratio at the API is a distraction here: it describes users, not the database's bottleneck.
```

## Concurrent connections {#d8-concurrent-connections}

A rate says how many requests *arrive* each second. Many limits, though, are about how many exist *at the same time*: threads in a pool, connections to a database, open sockets on a load balancer, memory held per in-flight request. **Concurrency** is the number of things in progress at one instant, and it is the quantity that runs out first in many real outages.

### Little's law

The bridge between rate and concurrency is **Little's law**:

```text
L = λ × W
items in the system = arrival rate × average time each item spends in the system
```

It holds for any stable system over a long enough window, whatever the arrival pattern or service order. If 20,000 requests arrive per second and each spends 50 ms on the server, then on average 20,000 × 0.05 = 1,000 requests are in progress at any moment. The law is a statement about averages, so peaks in concurrency are higher than the average it gives, but as an estimate it is reliable and fast.

The law applies at every level. Replace "requests" with "connections", "database transactions", "messages in a queue" or "users with the app open" and it still holds.

```js title="littles-law.js"
// Little's law: items in the system = arrival rate x time each one stays.
function inFlight(ratePerSecond, secondsEach) {
  return ratePerSecond * secondsEach;
}

// Short HTTP requests: 20,000 req/s, each held 50 ms on the server.
console.log('HTTP requests in flight:', inFlight(20_000, 0.050));

// The same requests when a slow dependency pushes latency to 2 s.
console.log('in flight when latency hits 2 s:', inFlight(20_000, 2));

// Long-lived WebSocket connections: 400 new connections/s,
// each stays open for an average session of 25 minutes.
console.log('open WebSockets:', inFlight(400, 25 * 60));

// Database: 3,000 queries/s holding a pooled connection 4 ms each.
console.log('busy DB connections:', inFlight(3_000, 0.004));
```

```output
HTTP requests in flight: 1000
in flight when latency hits 2 s: 40000
open WebSockets: 600000
busy DB connections: 12
```

The second line is the most important result in this section. The arrival rate did not change, but a slow dependency raised the time each request spends in the system by 40×, so concurrency rose by 40×. A server with a pool of 2,000 worker threads was comfortable at 1,000 in flight; at 40,000 it is exhausted, new requests queue, queueing adds more latency, and the problem feeds itself. This is the mechanism behind most cascading failures, and it is why timeouts exist: a timeout caps W, which caps L. [[d7-timeouts-deadlines]] and [[d7-cascading-failures]] build on exactly this.

### Concurrent users, connections and requests are different numbers

Three quantities get confused:

- **Concurrent users** — people with the product open right now. With 40 million DAU spending an average of 30 minutes a day in the app, average concurrency is 40M × 30 ÷ 1,440 minutes ≈ 830,000 users, and the evening peak might be 2–3× that.
- **Concurrent connections** — open network connections to your servers. With plain HTTP/1.1 keep-alive, an idle user may still hold a connection for a while; with HTTP/2, one connection carries many requests; with WebSockets or server-sent events, every active user holds one long-lived connection for the whole session. This number can be close to concurrent users.
- **Concurrent requests** — requests currently being processed. A user reading a page is connected but not requesting anything. This number is usually far smaller: QPS × server-side latency.

For a typical request/response API, concurrent requests decides the thread and pool sizing and is modest. For a real-time product (chat, live scores, collaborative editing, notifications), concurrent connections decides the number of gateway servers and is huge. [[d6-websockets]] and [[d6-websocket-scaling]] cover how those connection fleets are built.

### What each open connection costs

A connection is not free even when idle. Each one costs:

- **A file descriptor.** Linux processes have a per-process limit on open files (often 1,024 by default for an interactive shell, raised for servers through `ulimit -n` or the service manager). A gateway meant to hold 100,000 connections must be configured for it.
- **Kernel memory** for socket state and send/receive buffers, which grow with traffic. Idle connections are cheap (a few kilobytes); busy ones with large buffers cost much more.
- **Application memory** for whatever per-connection state the server keeps: session data, subscription lists, TLS state, buffers. This is usually the dominant cost and depends entirely on the implementation, so measure it rather than assume it.
- **A thread, in thread-per-connection designs.** A classic Java server that dedicates a platform thread to each connection reserves a stack per thread (the default maximum is 1 MB on 64-bit Linux, though only touched pages use physical memory) and pays context-switch costs. Event-loop servers (Node.js, Netty, nginx) and Java 21 virtual threads hold many connections per OS thread instead, which is how a single machine holds hundreds of thousands of mostly idle connections. See [[c3-virtual-threads]] and [[c6-thread-per-request]].

A rough estimate for a connection-heavy tier therefore reads: "2.5 million concurrent connections at peak; assume 100,000 per gateway node with 20 KB of application state each, which is 2 GB of RAM per node; that is 25 nodes, about 35 with headroom and a zone failure." The constants are assumptions to be checked by a load test, and the [[d8-server-requirements]] lesson shows how.

### Connection limits further in

Concurrency matters at every hop, and the inner hops usually have much smaller limits than the edge:

- **Database connections.** PostgreSQL's default `max_connections` is 100, and each connection is a separate backend process with its own memory. If 60 application instances each open a pool of 20 connections, they ask for 1,200, which a single primary cannot serve well. Little's law gives the real need: 3,000 queries per second at 4 ms each keeps only 12 connections busy on average. Pools should be sized from that number plus headroom, not from "one per thread". A connection pooler such as PgBouncer sits between many application instances and the database for this reason. See [[c7-connection-pooling]] and [[c7-max-connections]].
- **Outbound connections.** A service calling another service through a single destination address and port can run out of ephemeral ports on the client side if it opens a new connection per request; reusing connections through a pooled HTTP client avoids it ([[c4-httpclient-pooling]]).
- **Load balancers and proxies** have connection and new-connection-per-second limits of their own, often expressed in their pricing.

```quiz
Q: An API serves 5,000 requests/s with 40 ms average latency. A downstream dependency slows down and average latency becomes 800 ms, while the request rate stays the same. What happens to the number of in-flight requests?
- [ ] It stays about 200, because the request rate did not change
- [x] It rises from about 200 to about 4,000
- [ ] It falls, because slower requests finish less often
- [ ] It rises to about 5,000, because every request in the second is in flight
> Little's law: in-flight = rate × time in system. 5,000 × 0.04 = 200 before; 5,000 × 0.8 = 4,000 after, a 20× rise with no change in traffic. The tempting answer assumes concurrency depends only on rate. If the server's worker pool is smaller than 4,000, requests now queue, which raises latency further — the start of a cascading failure, and the reason timeouts cap time in system.
```

## Fan-out and internal request amplification {#d8-fanout-amplification}

**Fan-out** is the number of downstream requests one incoming request causes. A user opens their home feed: the API gateway calls an authentication service, the feed service, a post service, a profile service, a like-count service and an ad ranker. Each of those may call a cache and a database. The user made one request; the system handled dozens. The ratio between internal and external request volume is the **amplification factor**, and it is the reason internal services and databases can see far more QPS than the edge.

### Counting internal QPS

The method is to write down the call graph for each important user action and multiply. The next program does it for a home-feed request where some calls are batched and some are not.

```js title="fanout.js"
// One external "open home feed" request and the internal calls it causes.
const edgeQps = 20_000;
const callsPerRequest = {
  auth: 1,          // verify the session token
  feed: 1,          // fetch the list of post ids
  posts: 1,         // one batched call for 20 posts
  profiles: 20,     // one call per post author (no batching)
  likeCounts: 20,   // one call per post
  adRanker: 1,
};

let internal = 0;
for (const [service, calls] of Object.entries(callsPerRequest)) {
  internal += edgeQps * calls;
  console.log(service.padEnd(10), (edgeQps * calls).toLocaleString('en-US'));
}
console.log('internal total', internal.toLocaleString('en-US'));
console.log('amplification', internal / edgeQps + 'x');

// Tail latency: if each call is slow 1% of the time, how often is
// at least one of N parallel calls slow?
for (const n of [1, 10, 44, 100]) {
  const pSlow = 1 - Math.pow(0.99, n);
  console.log(`N=${String(n).padStart(3)} P(at least one slow) = ` +
    `${(pSlow * 100).toFixed(1)}%`);
}

// Retries multiply load: 3 layers, each retrying up to 3 times in total.
console.log('worst-case attempts at the bottom layer:', 3 ** 3);
```

```output
auth       20,000
feed       20,000
posts      20,000
profiles   400,000
likeCounts 400,000
adRanker   20,000
internal total 880,000
amplification 44x
N=  1 P(at least one slow) = 1.0%
N= 10 P(at least one slow) = 9.6%
N= 44 P(at least one slow) = 35.7%
N=100 P(at least one slow) = 63.4%
worst-case attempts at the bottom layer: 27
```

The edge sees 20,000 requests per second; the services behind it see 880,000. Almost all of that comes from two unbatched calls that go once per post. Replacing "one call per author" with "one call for all 20 authors" brings the profile service from 400,000 to 20,000 QPS. **Batching** (sending one request for many items) is the first remedy for read fan-out, and it is why internal APIs grow `getMany`/multi-get endpoints. The second remedy is caching closer to the caller so repeated lookups never leave the process.

### Fan-out multiplies tail latency

When a request waits for N parallel calls, it is as slow as the slowest of them. If each call is slow (say, beyond its 99th-percentile latency) 1% of the time, the chance that *at least one* of N calls is slow is 1 − 0.99^N. With 100 calls, 63% of user requests hit at least one slow call: the downstream service's p99 has become the user's median. This is the **tail at scale** effect, and it means a design with high fan-out needs much tighter tail latency from each dependency than one with low fan-out. Common defences are reducing N (batching), setting a deadline and returning partial results, and **hedged requests**: sending a duplicate request to a second replica if the first has not answered within, say, its p95 latency, and using whichever answers first. Hedging trades a few percent of extra load for a much shorter tail. [[d4-latency-percentiles]] explains the percentile vocabulary.

### Write fan-out

Fan-out also happens on writes. In the fan-out-on-write feed design, a post is copied into each follower's precomputed timeline. The amplification is the average follower count, and it is skewed: if the average is 200 but some accounts have 50 million followers, one post from such an account is 50 million timeline inserts. Designs handle this with a hybrid: fan out on write for ordinary accounts, and for very large accounts store the post once and merge it into followers' feeds at read time. The estimate that motivates the hybrid is exactly this multiplication.

Other common write fan-outs:

- **Replication.** Every write to a primary is applied by every replica: a write rate of 2,000/s on a primary with two replicas is 6,000 applications per second across the cluster, plus network transfer for each.
- **Indexes.** Each secondary index on a table is updated on every insert (and on updates that touch indexed columns). Five indexes turn one row insert into six structure updates.
- **Event consumers.** One "order placed" event consumed by six services is six downstream writes.
- **Notifications.** One message in a 500-member group chat is 500 deliveries, and possibly 500 push notifications.

### Retries amplify, too

Retries are fan-out in time. If a gateway retries a failed call up to 3 attempts, the service behind it retries its own dependency up to 3 attempts, and that one retries the database up to 3 attempts, a single failing request can become 3 × 3 × 3 = 27 attempts at the bottom layer. Retries are triggered by failures, and failures cluster during overload, so this multiplication arrives at the worst moment: the overloaded database receives up to 27× its normal traffic. The fixes are to retry at one layer only (usually the outermost, or the one closest to the failure), to use a **retry budget** (for example, retries may add at most 10% to traffic), and to back off with jitter. [[d7-retry-strategies]] covers them.

### Cache misses as amplification

A cache reduces load only while it is warm. If a cache with a 95% hit ratio is lost, the database's read rate jumps by 20× (from 5% of reads to 100%). Any estimate that relies on a cache to keep the database within capacity must also say what happens when the cache is cold: after a restart, after a deploy that changes cache keys, or after an eviction storm. [[d5-cache-stampede]] and [[d5-cold-warm-cache]] cover the protections.

```mermaid title="One external request, amplified inward"
flowchart TB
  E["Edge: 20k req/s"] --> G["API gateway: 20k"]
  G --> A["Auth: 20k"]
  G --> F["Feed: 20k"]
  G --> P["Profiles: 400k unbatched or 20k batched"]
  G --> L["Like counts: 400k"]
  P --> PC["Profile cache"]
  PC -->|"5% misses"| PD["Profile DB: 20k or 1k"]
```

```quiz
Q: An endpoint calls 50 backend shards in parallel and waits for all of them. Each shard answers within 20 ms 99% of the time and takes about 200 ms otherwise. Roughly what fraction of user requests take about 200 ms?
- [ ] About 1%, the same as each shard
- [ ] About 50%, because half the shards are slow
- [x] About 40%, because the chance that at least one of 50 is slow is 1 − 0.99^50
- [ ] 100%, because one of 50 shards is always slow
> The request waits for the slowest of 50 independent calls. The probability that all 50 are fast is 0.99^50 ≈ 0.605, so about 39.5% of requests include at least one slow shard and take about 200 ms. The 1% answer forgets that the request depends on all shards at once; 100% treats an expected value (0.5 slow shards per request) as a certainty.
```

## How the pieces combine: a full traffic estimate

This section works one estimate end to end, the way you would in a design interview or a design document. The product is a photo-sharing app with a home feed, likes and posting.

### Assumptions

| Quantity | Assumption | Note |
|---|---|---|
| DAU | 40 million | Given, or derived as 100M MAU × 40% |
| Feed page loads per user per day | 50 | Several sessions, several pages each |
| Likes per user per day | 10 | Writes |
| Posts per user per day | 0.2 | One post every five days |
| Images viewed per user per day | 200 | Served by a CDN |
| Sessions per user per day | 6, averaging 5 minutes | Each holds a connection for notifications |
| Peak factor | 3 | Evening-heavy, mostly one region |
| Average follower count | 200 | Skewed; some accounts far larger |

### Rates

```text
Feed reads:  40M × 50  = 2 billion/day   → ~23,000/s avg → ~70,000/s peak
Likes:       40M × 10  = 400 million/day → ~4,600/s avg  → ~14,000/s peak
Posts:       40M × 0.2 = 8 million/day   → ~93/s avg     → ~280/s peak
Images:      40M × 200 = 8 billion/day   → ~93,000/s avg → ~280,000/s peak (CDN)
```

### Ratios and fan-out

At the API, peak reads (feed loads) are about 70,000 per second and peak writes (likes and posts) about 14,300. That is roughly 5:1, much less read-heavy than "social media is 100:1" suggests, because likes are frequent writes. That is a useful thing to discover: likes need their own write path, probably counters aggregated in memory or in a dedicated store, not a row update on the post per like.

Posts fan out to follower timelines: 8 million posts × 200 followers = 1.6 billion timeline inserts per day, about 18,500/s on average and 56,000/s at peak. The rarest user action (posting) creates the largest internal write stream. Accounts with millions of followers are excluded from fan-out and merged at read time.

If each feed load reads 20 posts through one batched multi-get from a cache with a 95% hit ratio, the post store sees about 70,000 × 5% ≈ 3,500 multi-get requests per second at peak. If the cache is cold it sees 70,000, which is a 20× swing the database must survive or be protected from.

### Concurrency

```text
Sessions/day:     40M × 6 = 240 million → ~2,800 new sessions/s avg
Open connections: 2,800/s × 300 s ≈ 830,000 average → ~2.5 million at peak
Feed requests in flight at peak: 70,000/s × 0.1 s server time = 7,000
```

### What the numbers decide

1. Images are the largest request volume and must be served by a CDN; the origin should see only misses.
2. The feed read path needs a cache and precomputed timelines; 70k/s of feed reads would otherwise each touch many rows.
3. Likes are a high-rate small-write stream and get their own counter design.
4. Timeline fan-out (56k inserts/s at peak) is the largest internal write load, so it runs asynchronously behind a queue and skips very large accounts.
5. 2.5 million concurrent connections need a dedicated, horizontally scaled connection gateway.

Each conclusion follows from a number. That is the test of a useful estimate.

## In real systems

Production teams do the same arithmetic, but they start from measured data whenever it exists, and they measure in more detail than an interview estimate:

- **Per-endpoint rates.** Dashboards show request rate, error rate and latency per endpoint and per service, because a single aggregate hides the expensive endpoint that is actually growing. The RED method (rate, errors, duration) and the golden signals in [[d7-golden-signals]] are built around rates.
- **Peak-to-average tracking.** Teams record the daily peak and the ratio to the daily average, and how both trend week over week. A rising peak factor (traffic concentrating in fewer hours) can require more capacity even when daily volume is flat.
- **Event calendars.** Retailers, ticketing and streaming companies plan for known events (sales, launches, finals) with separate estimates and pre-scaled capacity, because autoscaling reacts in minutes and those peaks arrive in seconds.
- **Load shedding and rate limiting.** Since estimates can be wrong, systems enforce limits below their tested capacity so that excess traffic is rejected cheaply rather than slowing everyone. [[d7-load-shedding]] and [[d6-rate-limiting]] cover the mechanisms.
- **Concurrency limits instead of rate limits.** Some services limit in-flight requests directly, because concurrency, not rate, is what exhausts threads and memory, and Little's law means a concurrency cap automatically tightens when latency grows.

## Trade-offs and alternatives

QPS is the right unit for request/response systems. Other systems have better units:

| System | Better unit | Why |
|---|---|---|
| Streaming ingestion (logs, metrics, events) | Events per second and bytes per second | Event size varies widely; brokers and disks are limited by bytes |
| Video and file delivery | Concurrent streams × bitrate, or Gbps | Bandwidth, not request count, is the constraint |
| Batch jobs | Records per hour and job duration | The goal is to finish within a window, not to respond quickly |
| Real-time connections | Concurrent connections and messages per second | Most connections are idle most of the time |
| Databases | Transactions or queries per second, plus IOPS | Query cost varies far more than request count |

Even for APIs, a raw request count treats all requests as equal. A **weighted** estimate — "search costs 20× a profile read" — is more accurate when endpoint costs differ widely, and it is what the capacity-model section of [[d8-server-requirements]] builds. The trade-off is time: in an interview, one or two weighted classes ("cheap reads, expensive searches, writes") are usually enough.

The other alternative is not to estimate and to measure instead. For an existing system, measured traffic beats any estimate. Estimation is for systems that do not exist yet, for changes that will alter traffic (a new feature, a new market), and for checking that measurements make sense.

## Common mistakes

- **Sizing for the average.** The average is what you pay for over a month; the peak is what you must survive. State a peak factor every time, and name the window it applies to.
- **Mixing page views and requests.** One page view can be one request or forty. Say which you are counting and at which tier.
- **One QPS for the whole system.** The database's rate after the cache, and each service's rate after fan-out, are the numbers that decide those components' sizes. Compute them separately.
- **Counting users instead of active users.** Registered accounts or MAU overstate daily traffic. Convert explicitly with a DAU/MAU ratio and say what it is.
- **Measuring the ratio at the wrong layer.** "Our app is 100:1 read-heavy" says nothing about the database after a 95% cache hit ratio and with index and replication writes. State it per tier.
- **Ignoring background traffic.** Cron jobs, backfills, reindexing, analytics exports and health checks are real load that does not appear in a DAU calculation.
- **Forgetting retries and reconnect storms.** They arrive during failures, multiply through layers, and can exceed the normal peak.
- **Confusing concurrent users with concurrent requests.** A million users with the app open might produce only a few thousand requests in flight. Size thread pools from requests in flight and connection gateways from open connections.
- **False precision.** "17,361 QPS" suggests a certainty the inputs do not have. Round to one or two significant figures and spend the time on the conclusions.

## Interview perspective

Capacity estimation usually appears early in a design interview, right after requirements, and interviewers are listening for structure and judgement more than for exact numbers. [[d9-capacity]] covers how to fit it into the interview's time budget; the content below is the traffic part.

**"How many requests per second will this system handle?"** A strong answer is a short chain: DAU, actions per user, requests per day, divide by 10^5, apply a peak factor, split reads and writes. Each assumption is said aloud and rounded. It ends with a conclusion: "so reads dominate by about 100:1, and a cache is the first thing the design needs". A weak answer gives a number with no derivation, or spends five minutes on precise arithmetic.

**"What peak factor would you use and why?"** Tie it to the product: a global product with users in every time zone has a flatter curve than a regional one; a ticket sale needs an event-specific estimate. Mention that the factor depends on the window.

**"Your read/write ratio is 100:1. How does that shape the design?"** Reads scale with copies (cache, CDN, replicas); writes need a single owner and scale by partitioning or queuing. Then note that the database's ratio is different after the cache, and check the write path separately.

**"How many connections or threads do you need?"** Use Little's law out loud: rate × time in system. Distinguish open connections (WebSocket-style) from requests in flight. Mention that a latency spike multiplies concurrency, which is why timeouts and pool limits exist.

**Follow-ups to expect:** "What if one service in the call path gets slow?" (concurrency rises, pools fill, cascading failure; timeouts and circuit breakers). "What happens when the cache is cold?" (database load jumps by 1 ÷ miss ratio). "What about a celebrity user?" (write fan-out skew; hybrid push/pull). "What if traffic doubles in six months?" (show which tier hits its limit first).

> [!INTERVIEW] What separates strong answers
> Strong candidates use the estimate to make a decision. "70k reads per second at peak means a single database will not do; with a 95% hit-ratio cache the database sees 3.5k, which one primary plus a replica handles" is worth more than any amount of arithmetic that leads nowhere.

## Practice

### Easy: a news site

A news site has 8 million DAU. Each user reads 6 articles a day; each article page makes 3 API requests to your servers (images go to a CDN). Traffic peaks in the morning at about 4× average. Comments are posted at a rate of 1 per 50 article reads.

1. Compute average and peak API QPS.
2. Compute peak comment-write QPS and the read/write ratio at the API.
3. One of the three API requests per page fetches the comment count. The comment count is cached with a 98% hit ratio. How many comment-count reads per second reach the database at peak?

> [!HINT] Approach
> 8M × 6 × 3 = 144 million requests a day, about 1,700/s average and 6,700/s at peak. Article reads are 48 million a day; comments are a fiftieth of that, about 960,000 a day: 11/s average, about 44/s at peak. Comment-count reads at peak are a third of 6,700, about 2,200/s; 2% of that is about 45/s at the database.

### Medium: a chat service's gateways

A chat app has 30 million DAU. Each user opens the app 8 times a day for an average of 4 minutes, holding one WebSocket connection per session. Each user sends 50 messages a day; the average conversation has 3 participants including the sender. Peak factor is 2.5.

1. How many WebSocket connections are open on average and at peak?
2. How many messages per second are sent at peak, and how many deliveries does that cause?
3. If one gateway node holds 150,000 connections at its tested limit and you run nodes at 60% of that limit, how many nodes do you need at peak?

> [!HINT] Approach
> Sessions: 240 million a day, about 2,800 starts per second; × 240 seconds ≈ 670,000 open on average, about 1.7 million at peak. Messages: 1.5 billion a day ≈ 17,000/s average, ≈ 43,000/s at peak; each goes to 2 other participants, so about 87,000 deliveries/s. Nodes: 1.7M ÷ (150k × 0.6) ≈ 19, before adding spares for a zone failure.

### Hard: find the hidden hot spot

An e-commerce product page makes one API call to the product service, which calls: pricing (1 call), inventory (1 call per variant; products average 8 variants), reviews summary (1 call) and recommendations (1 call). The recommendations service picks 12 items and, for each one separately, calls the product service's lightweight summary endpoint, which calls pricing once. Edge traffic at peak is 15,000 product-page requests per second. Every service retries failed calls up to 3 attempts in total.

1. Compute peak QPS at each service, including the product service's own traffic from recommendations.
2. Which service has the largest load, and what single change reduces it the most?
3. During an incident, inventory starts failing 50% of the time. Estimate inventory's incoming load including retries, and explain why this makes recovery harder.
4. Propose a retry policy that bounds the worst case, and say what it costs.

> [!HINT] Approach
> Product service: 15k page calls + 15k × 12 = 180k summary calls = 195k. Pricing: also 15k + 180k = 195k, the hidden hot spot, because the recommendation path reaches it through the product service. Inventory: 15k × 8 = 120k; reviews and recommendations 15k each. One batched summary call for all 12 items cuts both product service and pricing to about 30k; batching variants cuts inventory to 15k. With a 50% failure rate and 3 attempts, expected attempts per inventory call are 1 + 0.5 + 0.25 = 1.75, so about 210k/s, and any upstream layer that also retries multiplies it again. A retry budget (retries at most 10% of calls) or retrying only at the edge bounds it, at the cost of more user-visible errors during the incident.

## Quick revision {#quick-revision}

- QPS/RPS = requests per second at a named tier; edge, services, cache and database each have their own number.
- Average QPS = DAU × actions per user × requests per action ÷ 86,400 (≈ 10^5). 1 million/day ≈ 12/s; 1 billion/day ≈ 12k/s.
- Peak QPS = average × peak factor. Global 1.5–2×, regional consumer 2–4×, business hours 3–5×, events 10–100×. Name the window (hour, minute).
- Extra peaks: scheduled events, push notifications, batch jobs, retry and reconnect storms, growth over the planning horizon.
- Reads scale by copying (cache, CDN, replicas); writes scale by splitting (shards) or deferring (queues). Replicas make writes more expensive, not cheaper.
- The read/write ratio differs per tier: a cache turns 100:1 into 5:1 at the database; indexes, logs and replication multiply each write.
- Little's law: in-flight = rate × time in system. Latency spikes multiply concurrency at constant traffic; timeouts cap it.
- Concurrent users ≠ open connections ≠ requests in flight. Size gateways from connections, pools from in-flight requests.
- Database pools from Little's law (queries/s × query time), not "one per thread"; PostgreSQL default `max_connections` is 100.
- Fan-out: internal QPS = external × calls per request. Batch per-item calls; cache close to the caller.
- With N parallel calls each slow 1% of the time, P(slow request) = 1 − 0.99^N (63% at N = 100).
- Retries multiply across layers (3 attempts × 3 layers = 27×); retry at one layer, use budgets and jittered backoff.
- Losing a cache with hit ratio h multiplies database reads by 1 ÷ (1 − h).

## Key takeaways {#key-takeaways}

- QPS is the translation from users to infrastructure, and every other estimate — bandwidth, concurrency, storage growth, server count — is built on it.
- Size for the peak over a stated window, not the daily average, and name the special peaks (events, retries, batch jobs) that a daily curve does not show.
- Reads and writes scale differently, so split them, and state the ratio at each tier because caches, indexes and replication change it.
- Little's law turns rates into concurrency; a slow dependency raises concurrency even when traffic is flat, which is how overload spreads.
- Fan-out makes internal load and tail latency much larger than the edge suggests; batching, caching, deadlines and disciplined retries keep it bounded.
- An estimate is only worth doing if it ends in a decision: round the numbers, state the assumptions, and say what the result means for the design.
