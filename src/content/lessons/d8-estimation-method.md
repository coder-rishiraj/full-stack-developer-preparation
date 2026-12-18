---
summary: Back-of-the-envelope estimation turns a vague product description into numbers you can design with - requests per second, storage, bandwidth, memory and servers - in a few minutes and with round arithmetic. This lesson teaches the method step by step, the powers of two and latency numbers it relies on, how to get from averages to peaks with safety margins, how to build estimates on stated assumptions, and why an answer that is right to within a factor of two or three is worth more than a precise-looking wrong one.
difficulty: intermediate
minutes: 95
objectives:
  - Apply a repeatable estimation method that starts from the decision the number must inform and ends with a design consequence
  - Recall powers of two, seconds per day, common data sizes and the latency and throughput of memory, disk and network, and use them to judge whether a design is feasible
  - Convert daily volumes into average and peak requests per second, and size capacity with explicit utilisation targets and redundancy
  - Build an estimate from stated, adjustable assumptions and identify which assumptions the result is most sensitive to
  - Do estimation arithmetic in powers of ten, keep only meaningful precision, and sanity-check results against known reference points
---

## Introduction

A product manager says: "We're building a photo-sharing app. We expect it to be big." An engineer cannot design from "big". Will the database fit on one machine or need dozens of shards? Will photos cost thousands or millions of dollars a month to store? Can one server handle the traffic, or does it need a fleet behind a load balancer? Does the hot data fit in a cache? Each of those decisions changes the architecture, and each depends on a number nobody has measured yet, because the system does not exist.

**Back-of-the-envelope estimation** is the skill of producing those numbers quickly, from a handful of assumptions and round arithmetic, accurate enough to make the decision. The name comes from doing it on the back of an envelope: no spreadsheet, no benchmarks, a few minutes. Physicists call the same skill **Fermi estimation**, after Enrico Fermi, who was famous for reaching usefully close answers to questions that seemed to have too little information.

Estimation shows up in three places. In design work, it tells you which problems you actually have: a system with 50 writes per second does not need a sharding strategy, and a system storing 100 petabytes cannot use the same storage design as one storing 100 gigabytes. In capacity planning, it gives the first sizing of servers, databases and bandwidth before load tests refine it. And in system design interviews, it is usually an explicit step: the interviewer wants to see you derive the scale, state assumptions and draw design conclusions from the numbers, not recite a memorised answer.

The goal is never the number for its own sake. A good estimate is one that changes, or confirms, a design decision. This lesson teaches the method, the reference numbers it relies on ([[d8-powers-of-two|powers of two and latency numbers]]), the step from averages to peaks ([[d8-average-vs-peak|average versus peak and safety margins]]), how to build on explicit assumptions ([[d8-assumption-driven-estimates|assumption-driven estimates]]), and the discipline of keeping only meaningful precision ([[d8-order-of-magnitude|order of magnitude over false precision]]). The modules that follow apply it to specific quantities: [[d8-qps|requests per second]], [[d8-storage|storage]], [[d8-bandwidth|bandwidth]], [[d8-cache-sizing|cache size]] and [[d8-server-requirements|servers]].

## Before you start

- **Scientific notation** — writing 50,000,000 as 5 × 10^7 and multiplying by adding exponents. The lesson revises it, but comfort with it helps.
- **Bytes and bits** — a byte is 8 bits; network speeds are quoted in bits per second, storage in bytes.
- **Throughput, latency and concurrency** — what requests per second and response time mean, and how they relate. See [[d4-performance-fundamentals]] and [[d4-throughput-concurrency]].
- **Percentiles** — why p99 latency matters more than the average for capacity. See [[d4-latency-percentiles]].
- **Functional and non-functional requirements** — estimation starts from them. See [[d4-functional-requirements]] and [[d4-non-functional-requirements]].

## The intuition: how many piano tuners?

The classic Fermi question is: how many piano tuners work in a large city? Nobody knows the answer offhand, but you can build one. Suppose the city has 3 million people, an average household has about 2.5 people, so about 1.2 million households. Perhaps one in twenty has a piano: 60,000 pianos. A piano is tuned about once a year: 60,000 tunings a year. A tuner does maybe 4 a day, 250 working days a year: 1,000 tunings a year per tuner. So about 60 tuners.

Every number in that chain is a guess, and several could be off by a factor of two. The answer is still useful, because it is very unlikely to be 6 or 6,000. Some guesses err high and some low, and the errors partly cancel. More importantly, the chain shows *which* guesses matter: if you want a better answer, finding out what fraction of households own a piano is worth more than refining the number of working days.

System estimation works the same way. "How many photos per second will this app store?" becomes users × fraction who post × posts per day ÷ seconds per day. Each factor is a guess you state and can defend, the product lands in the right order of magnitude, and the structure shows which guesses to verify. Where the analogy stops working: piano tuners are not bursty, while web traffic is, so system estimates also need the step from average to peak that the piano question never had.

## The method

Estimation is most useful when it follows the same steps every time. Doing so keeps you from computing numbers nobody needs, or forgetting the one that drives the design.

```mermaid title="Estimation as a loop from decision to decision"
flowchart TD
  A["1. Which decision does this number inform?"] --> B["2. State assumptions (users, actions, sizes)"]
  B --> C["3. Daily volumes -> per-second average"]
  C --> D["4. Average -> peak, add safety margin"]
  D --> E["5. Derive resources: storage, bandwidth, memory, servers"]
  E --> F["6. Sanity-check against reference points"]
  F --> G["7. Design consequence: shard? cache? CDN? one box?"]
  G -->|"assumption challenged"| B
```

1. **Start from the decision.** Ask what the number will decide. "Do we need to shard the database?" needs write QPS and total data size. "Can we cache the hot set in memory?" needs the size of the hot data. "Will video egress dominate the budget?" needs bandwidth. Estimating everything wastes time; in an interview, compute what your design choices depend on and say why.
2. **State assumptions.** Daily active users, actions per user per day, the size of each object, how long data is kept, the read-to-write ratio. Write them down where everyone can see and challenge them.
3. **Convert daily volumes to per-second averages.** A day has 86,400 seconds; use 10^5 for mental arithmetic.
4. **Go from average to peak** with a peak factor, then add headroom and redundancy.
5. **Derive the resources**: storage per day and over the retention period (with replication), bandwidth in and out, memory for caches, and the number of servers or shards.
6. **Sanity-check** each result against what you know: is 20 TB a day plausible for this product? Does one server really handle that QPS?
7. **State the design consequence.** "Writes are about 350 per second at peak: one primary database handles that; reads are 50,000 per second: we need caching and read replicas. Storage is about 100 PB over five years: object storage, not the database."

The last step is the one candidates most often skip. A number without a conclusion has not done its job.

## Powers of Two, Time & Latency Numbers {#d8-powers-of-two}

Estimation is fast only if a small set of reference numbers is in your head: the **powers of two** that define data sizes, the number of **seconds** in a day, month and year, the **sizes** of common data, and the **latency and throughput** of memory, disks and networks. These numbers turn "is this feasible?" into arithmetic.

### Powers of two and their decimal approximations

Computers count memory in powers of two, and 2^10 = 1,024 is close enough to 1,000 that each step of ten powers of two is roughly three powers of ten.

```js title="powers.js"
// Powers of two that estimation leans on, and their decimal approximations.
const units = ['', 'Ki (thousand)', 'Mi (million)', 'Gi (billion)', 'Ti (trillion)', 'Pi (quadrillion)'];
for (let k = 1; k <= 5; k++) {
  const exact = 2 ** (10 * k);
  const decimal = 10 ** (3 * k);
  const errorPct = ((exact / decimal - 1) * 100).toFixed(1);
  console.log(`2^${10 * k}`.padEnd(5), `= ${exact.toLocaleString('en-US').padEnd(25)}`,
    `~10^${3 * k}`.padEnd(6), `${units[k].padEnd(16)} off by ${errorPct}%`);
}

// Seconds in common periods, and the rounded values worth memorising.
const day = 24 * 60 * 60;
console.log(`\nseconds per day:   ${day.toLocaleString('en-US')}  (~10^5)`);
console.log(`seconds per month: ${(30 * day).toLocaleString('en-US')}  (~2.5 x 10^6)`);
console.log(`seconds per year:  ${(365 * day).toLocaleString('en-US')}  (~3 x 10^7)`);
console.log(`1 million per day = ${(1e6 / day).toFixed(1)} per second`);
```

```output
2^10  = 1,024                     ~10^3  Ki (thousand)    off by 2.4%
2^20  = 1,048,576                 ~10^6  Mi (million)     off by 4.9%
2^30  = 1,073,741,824             ~10^9  Gi (billion)     off by 7.4%
2^40  = 1,099,511,627,776         ~10^12 Ti (trillion)    off by 10.0%
2^50  = 1,125,899,906,842,624     ~10^15 Pi (quadrillion) off by 12.6%

seconds per day:   86,400  (~10^5)
seconds per month: 2,592,000  (~2.5 x 10^6)
seconds per year:  31,536,000  (~3 x 10^7)
1 million per day = 11.6 per second
```

The error column shows when the approximation is safe: at kilo, mega and giga the difference is under 8%, far smaller than the uncertainty in any traffic guess. At peta it reaches 12.6%, still harmless for estimation, but it is the reason a "1 TB" disk shows as about 931 GiB in an operating system that counts in powers of two. The prefixes **KiB, MiB, GiB** (kibibyte and so on) mean the powers of two exactly; **KB, MB, GB** strictly mean powers of ten, though many tools use them loosely. For estimation, treat them as equal.

The time constants are the other half. A day is 86,400 seconds; rounding to 100,000 makes division easy and *underestimates* the per-second rate by about 14%, an error the peak factor later swamps. The most useful derived fact is the last line: **one million events per day is about 12 per second**. From it: 100 million per day ≈ 1,200 per second; a billion per day ≈ 12,000 per second.

### Sizes of common data

| Thing | Typical size | Note |
|---|---|---|
| A boolean, a byte | 1 byte | Often padded larger in objects |
| An `int` / a `long` / a timestamp | 4 / 8 / 8 bytes | |
| A UUID | 16 bytes binary, 36 characters as text | Text form more than doubles it |
| A short text post with metadata | 0.5–1 KB | Text plus IDs, timestamps, counters |
| A database row in a typical table | 100 bytes – 1 KB | Plus index overhead, often similar size again |
| A compressed web image (thumbnail / full) | 20–100 KB / 0.5–3 MB | |
| A phone photo at full resolution | 2–5 MB | Before server-side compression |
| One minute of video (streaming, HD) | about 20–60 MB | Depends heavily on bitrate and codec |
| One log line | 100 bytes – 1 KB | Structured logs at the higher end |

These are ranges because real values depend on encoding, compression and schema. In an estimate, pick a round value in the range and say it.

### Latency numbers

The most influential table in system design lists how long common operations take. Exact values depend on hardware generation, and published versions vary, so the useful thing to remember is the **order of magnitude** and the **ratios** between rows.

| Operation | Approximate time | Relative to a memory reference |
|---|---|---|
| CPU L1 cache reference | ~1 ns | 1/100 |
| CPU L2 cache reference | ~4 ns | 1/25 |
| Main memory reference | ~100 ns | 1 |
| Compress 1 KB with a fast compressor | ~1–3 µs | ~10–30× |
| Read 1 MB sequentially from memory | ~10–100 µs | ~100–1,000× |
| Random 4 KB read from an NVMe SSD | ~20–100 µs | ~200–1,000× |
| Round trip within one data centre or zone | ~0.1–0.5 ms | ~1,000–5,000× |
| Read 1 MB sequentially from an NVMe SSD | ~0.2–1 ms | |
| Round trip between zones in one region | ~1–2 ms | |
| Hard disk seek | ~2–10 ms | ~100,000× |
| Read 1 MB sequentially from a hard disk | ~5–10 ms | |
| Round trip across a continent | ~30–80 ms | |
| Round trip between continents | ~70–250 ms | ~1,000,000× |

Read the table as a set of conclusions rather than values:

- **Memory is about a thousand times faster than a network round trip**, which is why a cache in the same process beats a cache across the network, and a network cache beats a database read from disk.
- **SSDs closed most of the gap with memory for random reads** compared to hard disks, which is why modern databases handle random access well; but memory is still hundreds of times faster.
- **Sequential beats random.** Reading 1 MB sequentially from a hard disk takes about the same as one or two seeks, which is why log-structured storage and batching win on spinning disks.
- **Cross-region round trips are tens to hundreds of milliseconds**, set by the speed of light (see [[d7-global-traffic]]). A request that makes five sequential cross-region calls cannot be fast.

Translating the table into request budgets is a common move: if the p99 target is 200 ms, and the request needs a cache read (0.5 ms), two database queries (5 ms each) and one call to another service in the same zone (10 ms), the server-side work fits easily; a call to another continent would not.

### Throughput rules of thumb

Latency says how long one operation takes; throughput says how many per second a resource handles. These rough figures are a starting point, to be replaced by measurement as soon as it exists:

| Resource | Rough capacity | Depends on |
|---|---|---|
| One application server, simple API requests | 1,000–10,000+ requests/s | Language, work per request, I/O waits |
| One relational database primary, simple indexed queries | Thousands to tens of thousands/s | Query shape, hardware, write ratio, indexes |
| One in-memory key-value node | ~100,000+ simple operations/s | Value size, pipelining, cores |
| Network card | 10–25 Gbit/s common in cloud servers (more available) | Instance type |
| NVMe SSD sequential | ~1–7 GB/s | Device, queue depth |
| Memory bandwidth per server | Tens of GB/s | CPU, channels |

The ranges are wide on purpose. What matters is the shape of the conclusion: 300 writes per second is comfortably one database; 300,000 writes per second is a sharded system; 50 Gbit/s of egress is more than one server's network card and belongs on a CDN.

```quiz
Q: A service receives 250 million requests per day. Roughly what is its average request rate?
- [ ] About 250 per second
- [x] About 3,000 per second
- [ ] About 25,000 per second
- [ ] About 250,000 per second
> 250 million ÷ 86,400 s ≈ 2,900 per second. With the shortcut, 1 million per day ≈ 12 per second, so 250 million ≈ 3,000 per second. Dividing by 10^5 instead gives 2,500, close enough for design purposes; the other options are off by a factor of ten or more.
```

## Average vs Peak & Safety Margins {#d8-average-vs-peak}

Daily totals give an **average** rate, but systems fail at their **peak**: the busiest hour, minute or second. **Peak-to-average ratio** (or peak factor) describes how much busier the peak is than the average. A **safety margin** is the extra capacity on top of the expected peak that absorbs bursts, slow dependencies, estimation error and failures. Sizing for the average is the most common estimation mistake, and it produces systems that work all day and fall over at 8 p.m.

### Where peaks come from

- **Daily cycles.** Consumer traffic follows people's waking hours: low at night, rising in the morning, peaking in the evening. Business software peaks in working hours. A global user base smooths this somewhat, since time zones overlap, but most products have a dominant region.
- **Weekly and seasonal cycles.** Weekends, month-end (billing, payroll), holidays, back-to-school, tax season. Retail peaks around big sales events can be many times a normal day.
- **Events.** A push notification sent to all users at once, a television mention, a product launch, a sports final. These create **spikes** over minutes or seconds.
- **Self-inflicted load.** Retries after an outage, a cron job that every client runs at the top of the hour, caches that all expire together (see [[d5-cache-stampede]]).

### From a daily shape to a sizing number

```js title="peak-sizing.js"
// Requests per second for each hour of one day (a typical diurnal shape).
const hourly = [
  800, 500, 350, 300, 300, 400, 900, 1800, 2600, 2900, 3000, 3100,
  3300, 3100, 2900, 2800, 2900, 3200, 3800, 4500, 4800, 4200, 2800, 1500,
];
const avg = hourly.reduce((a, b) => a + b, 0) / hourly.length;
const peakHour = Math.max(...hourly);
console.log(`daily average: ${avg.toFixed(0)} rps`);
console.log(`peak hour:     ${peakHour} rps  (${(peakHour / avg).toFixed(1)}x average)`);
console.log(`quietest hour: ${Math.min(...hourly)} rps`);

// Within the peak hour, traffic is burstier still: assume the busiest minute
// is 1.5x the hour's mean. Then size servers with headroom and N+1.
const peakMinute = peakHour * 1.5;
const perServerMax = 400;          // rps one server handles at its latency target
const targetUtilisation = 0.6;     // leave room for bursts and slow dependencies
const needed = Math.ceil(peakMinute / (perServerMax * targetUtilisation));
console.log(`busiest minute: ${peakMinute} rps -> ${needed} servers at 60%, ${needed + 1} with N+1`);
console.log(`sized on the average instead: ${Math.ceil(avg / perServerMax)} servers`);
```

```output
daily average: 2365 rps
peak hour:     4800 rps  (2.0x average)
quietest hour: 300 rps
busiest minute: 7200 rps -> 30 servers at 60%, 31 with N+1
sized on the average instead: 6 servers
```

The day's average is about 2,400 requests per second, the evening peak hour is twice that, and the quietest hour is one sixteenth of the peak. Averages hide this range completely. Then the sizing layers on top:

- **Peak within the peak.** An hourly average still smooths minute-to-minute bursts. The example assumes the busiest minute is 1.5 times the peak hour; real ratios depend on the traffic, and with access to metrics you would measure them.
- **Target utilisation.** A server that can handle 400 requests per second at its latency target should not be planned to run at 400. As utilisation approaches 100%, queues grow and latency rises sharply (the queueing behaviour in [[d4-queueing-saturation]]), and any slow dependency or garbage-collection pause tips it over. Planning for 50–70% leaves room; the example uses 60%.
- **Redundancy.** Add at least one server beyond what the load needs (**N + 1**) so a failure or a deploy does not leave the fleet short, and for zone or region failures, size so the survivors can carry the load (see [[d7-region-evacuation]]).

The result is 31 servers. Sizing on the average would have given 6, a fleet that runs fine overnight and collapses every evening.

### Choosing a peak factor without data

When you have no traffic data (a new product, an interview), use a stated rule of thumb and say why:

| Traffic type | Typical peak-to-average | Reason |
|---|---|---|
| Global consumer app, many time zones | 2–3× | Time zones overlap and smooth the peak |
| Single-country consumer app | 3–5× | Everyone is awake at the same time |
| Business tool in one region | 3–10× | Near zero at night and weekends |
| Event-driven (ticket sales, flash sales, live sports) | 10–100× or more | Demand concentrates into minutes |

For interviews, "assume peak is about 3 times average" for a general consumer product is a reasonable, commonly used default; for a ticketing or flash-sale design, the spike *is* the problem, and the estimate should be about the spike itself (how many users hit "buy" in the first minute).

### Safety margins are not padding

A safety margin should have a reason, and the reasons should not be double-counted. Headroom for bursts and latency (target utilisation), redundancy for failures (N + 1, zone loss), and margin for estimation error and growth (plan for the next 6–12 months of growth, then revisit) are three different things. Multiplying every number by "2 to be safe" at each step compounds into an estimate eight times too large, which is wasteful and, in an interview, a sign that the candidate does not know where risk actually is.

For storage, peaks matter less (disks fill gradually), but **growth** matters more: plan capacity for the retention period, include replication and index overhead, and leave room to act before a disk is full (alert at 70–80%). See [[d8-db-growth]] and [[d8-utilization-headroom]].

```quiz
Q: A team estimates 1,000 requests per second on average and sizes servers to run at 100% utilisation at exactly that rate. Which outcome is most likely?
- [ ] The system runs at 50% most of the day and is over-provisioned
- [x] At the daily peak, typically several times the average, servers saturate, queues build and latency and errors climb
- [ ] Latency stays constant because the load balancer spreads the traffic
- [ ] Nothing, because averages already include the peak hours
> An average includes the quiet night hours, so the evening peak can be two to five times higher. Even at the average, 100% utilisation leaves no room for bursts, and queueing makes latency grow sharply long before 100%. A load balancer spreads load across servers but cannot add capacity.
```

## Assumption-Driven Estimates {#d8-assumption-driven-estimates}

An **assumption-driven estimate** makes every input explicit, writes it down, and derives every result from those inputs, so the reasoning can be checked and the numbers recomputed when an assumption changes. It is the opposite of quoting a number from memory ("Instagram stores 100 PB") or computing with hidden guesses. The assumptions are the estimate; the arithmetic is mechanical once they are set.

### Where assumptions come from

Good assumptions are grounded, in this order of preference:

1. **Given or measured data.** The interviewer says "100 million daily active users"; the product has analytics; a similar existing feature has known usage.
2. **Derived from behaviour.** "A typical user opens the app about 5 times a day and views about 6 posts each time: 30 views a day." Behavioural reasoning is easy to challenge and adjust, which is a strength.
3. **Known reference points.** Public figures for comparable products, ratios from similar systems you have worked on (for example, social apps often have read-to-write ratios of 100:1 or more).
4. **Stated guesses.** When nothing else exists, guess a round number, say it is a guess, and note it as a candidate for checking.

In an interview, it is good practice to propose assumptions and ask the interviewer to confirm or correct them: "I'll assume 50 million daily active users, and that one in five posts a photo per day. Does that match what you had in mind?"

### Building the model

```js title="photo-app-estimate.js"
// Back-of-the-envelope model for a photo-sharing app. Every input is an
// assumption stated up front, so anyone can challenge and change it.
const A = {
  dailyActiveUsers: 50e6,
  uploadsPerUserPerDay: 0.2,     // 1 in 5 users posts a photo each day
  viewsPerUserPerDay: 30,
  photoBytes: 2e6,               // 2 MB stored original, after compression
  thumbBytes: 50e3,              // 50 KB served in feeds
  peakToAverage: 3,
  replicas: 3,
  retentionYears: 5,
};
const SECONDS_PER_DAY = 86_400;

const uploadsPerDay = A.dailyActiveUsers * A.uploadsPerUserPerDay;
const viewsPerDay = A.dailyActiveUsers * A.viewsPerUserPerDay;
const writeQps = uploadsPerDay / SECONDS_PER_DAY;
const readQps = viewsPerDay / SECONDS_PER_DAY;

const storagePerDay = uploadsPerDay * A.photoBytes;
const storageTotal = storagePerDay * 365 * A.retentionYears * A.replicas;
const egressPeak = readQps * A.peakToAverage * A.thumbBytes;

const fmt = (n) => n.toExponential(1);
console.log('uploads/day      ', fmt(uploadsPerDay));
console.log('write QPS avg/pk ', Math.round(writeQps), '/', Math.round(writeQps * A.peakToAverage));
console.log('read QPS avg/pk  ', Math.round(readQps), '/', Math.round(readQps * A.peakToAverage));
console.log('read:write ratio ', Math.round(viewsPerDay / uploadsPerDay), ': 1');
console.log('new storage/day  ', (storagePerDay / 1e12).toFixed(0), 'TB');
console.log('5-year, 3 copies ', (storageTotal / 1e15).toFixed(1), 'PB');
console.log('peak egress      ', (egressPeak * 8 / 1e9).toFixed(0), 'Gbit/s');
```

```output
uploads/day       1.0e+7
write QPS avg/pk  116 / 347
read QPS avg/pk   17361 / 52083
read:write ratio  150 : 1
new storage/day   20 TB
5-year, 3 copies  109.5 PB
peak egress       21 Gbit/s
```

Walk through what each line tells the designer:

- **10 million uploads a day, about 350 per second at peak.** Writing a metadata row per upload is light work for one database primary. Sharding the metadata is not needed for throughput (it may be for total size later).
- **About 17,000 views per second on average, 52,000 at peak.** Reads dominate, 150 to 1. That points to caching feed data and serving images from a CDN rather than application servers.
- **20 TB of new photos a day, about 110 PB over five years with three copies.** This is an object storage problem, not a database problem, and storage is likely to be a top cost; storage classes and lifecycle policies matter (see [[d5-object-storage]] and [[d8-retention-tiers]]).
- **About 21 Gbit/s of thumbnail egress at peak.** More than a single server's network card. A CDN is required, and its bill is another top cost (see [[d8-bandwidth]]).

The model separates the **metadata path** (rows in a database, small and many) from the **blob path** (photo bytes in object storage, large and fewer), which is one of the most useful habits in estimation: the two have completely different scaling problems, and mixing them ("each photo is a 2 MB database row") leads to wrong designs.

### Sensitivity: which assumption matters?

Once the model exists, ask which assumption moves the result most, because that is the one to verify. Storage is directly proportional to `uploadsPerUserPerDay` and `photoBytes`: doubling either doubles 110 PB to 220 PB. Read QPS is proportional to `viewsPerUserPerDay`. The peak factor changes egress and server counts but not storage. In this model, the fraction of users who upload and the stored size per photo are the most important assumptions to pin down, because they drive the largest cost. Saying this aloud in an interview shows you understand the model, not only the arithmetic.

### Keep assumptions consistent

A model can be internally inconsistent without any arithmetic error. Common examples: using daily active users for one number and monthly active users for another; assuming 2 MB photos for storage but 2 MB per view for bandwidth when feeds serve thumbnails; counting replicas in storage but forgetting that the CDN serves most reads, so origin egress is a fraction of total egress. Re-read the assumption list after computing and check that every result used the right one.

```quiz
Q: In the photo-sharing model, which change would most reduce the five-year storage estimate?
- [ ] Lowering the peak-to-average ratio from 3 to 2
- [ ] Reducing the thumbnail size from 50 KB to 30 KB
- [x] Storing photos at 1 MB instead of 2 MB after compression
- [ ] Assuming users view 20 photos a day instead of 30
> Total storage = uploads per day × stored photo size × days × replicas. Halving the stored size halves the total. The peak factor and views affect QPS and egress, not storage; thumbnail size affects feed bandwidth, not the stored originals.
```

## Order-of-Magnitude over False Precision {#d8-order-of-magnitude}

The **order of magnitude** of a number is its size measured in powers of ten: 3,000 and 7,000 are both "thousands", 10^3 to 10^4. **False precision** is reporting more digits than the inputs justify: "we will need 347.22 writes per second" when the daily users figure was a guess to within a factor of two. Estimation aims for the right order of magnitude, ideally within a factor of two or three, because that is what design decisions depend on, and extra digits waste time and imply confidence that does not exist.

### Why rounding is safe

```js title="rounding.js"
// Precise arithmetic versus rounded "one significant figure" arithmetic.
const precise = (47_300_000 * 0.23 * 1.8e6) / 86_400;   // bytes per second
const rounded = (5e7 * 0.2 * 2e6) / 1e5;
console.log(`precise: ${(precise / 1e6).toFixed(1)} MB/s`);
console.log(`rounded: ${(rounded / 1e6).toFixed(1)} MB/s  (ratio ${(rounded / precise).toFixed(2)})`);

// Each input is uncertain. Low and high guesses multiply through.
const inputs = [
  ['daily users', 3e7, 7e7],
  ['uploads per user per day', 0.1, 0.4],
  ['bytes per upload', 1e6, 3e6],
];
let low = 1, high = 1;
for (const [name, lo, hi] of inputs) {
  low *= lo;
  high *= hi;
  console.log(`${name.padEnd(26)} ${lo.toExponential(0)} .. ${hi.toExponential(0)}`);
}
const perSecond = (x) => x / 86_400 / 1e6;
console.log(`range: ${perSecond(low).toFixed(0)} .. ${perSecond(high).toFixed(0)} MB/s` +
  ` (x${(high / low).toFixed(0)} wide)`);
console.log(`orders of magnitude spanned: ${Math.log10(high / low).toFixed(1)}`);
```

```output
precise: 226.6 MB/s
rounded: 200.0 MB/s  (ratio 0.88)
daily users                3e+7 .. 7e+7
uploads per user per day   1e-1 .. 4e-1
bytes per upload           1e+6 .. 3e+6
range: 35 .. 972 MB/s (x28 wide)
orders of magnitude spanned: 1.4
```

The first part computes an upload bandwidth two ways. Carrying the "precise" inputs (47.3 million users, 0.23 uploads, 1.8 MB, 86,400 seconds) gives 226.6 MB/s. Rounding every input to one significant figure, and the day to 10^5 seconds, gives 200 MB/s. The two differ by 12%, while the rounded version can be done in your head: 5 × 2 × 2 = 20, and 10^7 × 10^-1 × 10^6 ÷ 10^5 = 10^7, so 2 × 10^8 bytes per second.

The second part shows why the 12% does not matter. The honest uncertainty in the inputs is far larger: plausible ranges for three assumptions multiply into a range from 35 to 972 MB/s, a factor of 28. Next to that, rounding error is noise. Reporting "226.6 MB/s" suggests knowledge we do not have; reporting "a few hundred MB/s, roughly 2 Gbit/s" is honest and is all the design needs.

The range also shows the extremes are unlikely: all three inputs would have to be at their low (or high) end at once. Typical errors partly cancel, which is why chained estimates usually land within a factor of a few of the truth, as in the piano-tuner question.

### Arithmetic in powers of ten

To do this quickly, write every number as a small coefficient times a power of ten, multiply the coefficients, and add the exponents:

- 50 million users × 30 views = 5 × 10^7 × 3 × 10^1 = 15 × 10^8 = 1.5 × 10^9 views per day.
- ÷ 10^5 seconds per day = 1.5 × 10^4 = about 15,000 views per second.
- × 50 KB = 1.5 × 10^4 × 5 × 10^4 = 7.5 × 10^8 bytes per second ≈ 750 MB/s ≈ 6 Gbit/s on average.

Keep one or two significant figures in coefficients. Round in convenient directions (86,400 → 10^5; 2.6 million seconds per month → 2.5 × 10^6), and when rounding several numbers, let some round up and some down so the errors do not all push the same way.

### Thresholds are what matter

The design rarely depends on whether a number is 3,000 or 4,000. It depends on which side of a **threshold** it falls: does the data fit in one machine's memory (hundreds of GB) or not? Can one database primary take the writes (low thousands of complex writes, more for simple ones) or must writes be sharded? Does egress fit a few servers' network cards, or does it need a CDN? Is the dataset gigabytes, terabytes or petabytes? Each jump in order of magnitude typically changes the architecture; changes within one order of magnitude usually change the number of machines.

When an estimate lands close to a threshold, say so, and say what you would do: "Hot data is about 200 GB, close to what fits in memory on one large instance; I'd plan a small cache cluster of three to four nodes so we are not on the edge."

### Sanity checks

Before trusting a result, compare it with something you know:

- **Per-user check.** Divide the total by users: 110 PB over 50 million users is 2.2 GB per user over five years, about 1,100 photos each at 2 MB. Is that plausible for active users posting one in five days? 0.2 × 365 × 5 = 365 photos, × 3 replicas ≈ 1,100 stored copies. Consistent.
- **Physical check.** Does the bandwidth exceed what one server's network card can carry? Does the storage exceed what a rack holds? Then the design needs distribution.
- **Reference check.** Compare with known systems of similar scale. If your estimate says a chat app with 1 million users needs 500 servers, something is off by orders of magnitude.
- **Unit check.** Bits versus bytes (a factor of 8), per day versus per second (10^5), MB versus GB (10^3). Unit errors are the most common source of results that are wildly wrong.

```quiz
Q: An estimate gives "3,472.2 writes per second" from an assumed 100 million daily users and 3 writes per user per day. What is the best way to present it?
- [ ] 3,472.2 writes/s, since the arithmetic is exact
- [x] About 3,500 writes/s on average, roughly 10,000 at peak, enough to need a careful look at whether one database primary can take it
- [ ] Somewhere between 1 and 1 million writes/s
- [ ] It cannot be estimated without production data
> The inputs are round guesses, so the decimal places carry no information. A rounded figure with its peak and its design consequence is what the reader needs. A range spanning six orders of magnitude is too vague to decide anything, and estimation exists precisely because production data does not exist yet.
```

## Worked example: estimating a URL shortener

A complete estimate, in the order an interview would take it. The product: users submit long URLs and get short links; anyone clicking a short link is redirected.

**Decisions the numbers inform.** How many writes and reads per second (database choice, caching), how much storage over the retention period (one database or sharded), how long the short code must be (key space), and whether the hot set fits in a cache.

**Assumptions** (stated and confirmed with the interviewer):

| Assumption | Value | Reason |
|---|---|---|
| New short links per month | 100 million | Given |
| Read-to-write ratio | 100:1 | Links are created once, clicked many times |
| Retention | 5 years | Given |
| Size per link record | 500 bytes | Long URL ~100–200 bytes, short code, owner, timestamps, plus index overhead |
| Peak factor | 3 | General consumer traffic |
| Hot set | 20% of links get 80% of clicks | Common skew assumption |

**Traffic.** Writes: 10^8 per month ÷ 2.5 × 10^6 seconds per month = 40 per second average, about 120 at peak. Reads: 100 × 40 = 4,000 per second average, 12,000 at peak. *Consequence:* writes are trivial for one database; reads are moderate and highly cacheable, so a cache in front of the database will serve most redirects.

**Storage.** 10^8 per month × 60 months = 6 × 10^9 links over five years. × 500 bytes = 3 × 10^12 bytes = 3 TB. With replication (3 copies), about 9 TB. *Consequence:* this fits on one large database server with replicas, though a sharded key-value store also works and makes growth easy; it is not a petabyte problem.

**Key space.** Codes use 62 characters (a–z, A–Z, 0–9). Six characters give 62^6 ≈ 5.7 × 10^10 codes, about 10 times the 6 × 10^9 links needed; seven characters give 3.5 × 10^12. *Consequence:* 7 characters leaves ample room for growth and random generation with few collisions.

**Cache.** Daily reads are 4,000 × 10^5 = 4 × 10^8. If 20% of the links clicked each day account for most traffic, and a day sees on the order of tens of millions of distinct links, caching the hot 20% of those at 500 bytes each needs on the order of a few GB. *Consequence:* a small in-memory cache cluster holds the hot set comfortably.

**Bandwidth.** A redirect response is under 1 KB: 12,000 per second × 1 KB = 12 MB/s at peak, about 100 Mbit/s. *Consequence:* negligible.

**Summary to say aloud.** "About 100 writes and 10,000 reads per second at peak, 9 TB over five years with replication, 7-character codes, a few GB of hot cache. The design needs a cache in front of a modest database; scale is not the hard part here, uniqueness of codes and redirect latency are."

## Failure walkthrough: when an estimate is wrong

Estimates fail in predictable ways, and walking through one shows why the method insists on peaks, margins and stated assumptions.

A team launches a ticket-booking feature sized from an average: 2,000 requests per second expected, 8 servers at 400 requests per second each, run at 60%. (1) Sales open at 10:00 and a popular event draws 30,000 requests per second in the first minute, fifteen times the average, because the traffic is event-driven, not diurnal. (2) Servers saturate within seconds; latency climbs from 100 ms to several seconds. (3) Clients time out and retry, so the real load grows further (retries are a multiplier the estimate forgot). (4) The database connection pool fills, and the database, sized for the average write rate, slows down for every feature, not only bookings. (5) Autoscaling starts new servers, but they need minutes to boot and warm up, longer than the spike.

What a better estimate would have changed: the assumption list would have named the traffic type (event-driven) and the peak (users who are waiting at 10:00 × attempts per user in the first minute); the conclusion would have been a design change, not only more servers, such as a waiting room that admits users at a fixed rate, pre-scaled capacity before the sale, and retry limits with backoff. The arithmetic was not the problem; the missing assumption was.

## In real systems

- **Capacity planning** in production starts from estimates like these and replaces assumptions with measurements: real traffic curves give real peak factors, load tests give real per-server throughput, and storage growth is projected from actual daily growth. The method stays the same; the inputs get better.
- **Design documents** at many companies include an estimation section with stated assumptions, so that reviewers can challenge the inputs and later readers can see why the system was sized as it was.
- **Cost reviews** use the same arithmetic to project infrastructure spend per user or per transaction before launch, often revealing that bandwidth or storage, not compute, dominates (see [[d8-cost-envelope]]).
- **Incident retrospectives** frequently trace overloads to an estimate that used the average instead of the peak, or forgot a multiplier such as retries or fan-out ([[d8-fanout-amplification]]).

## Trade-offs and alternatives

| Approach | Strength | Weakness | Use when |
|---|---|---|---|
| Back-of-the-envelope estimate | Minutes; shows structure and sensitivities | Uncertain by a factor of 2–3 or more | Early design, interviews, sanity checks |
| Spreadsheet capacity model | Many inputs, scenarios, growth over time | Takes hours; can hide false precision | Planning budgets and procurement |
| Load testing | Real per-server numbers | Needs a running system; synthetic traffic differs from real | Before launch, after major changes |
| Production measurement | Ground truth | Only after the fact | Ongoing capacity management |

These are not alternatives so much as stages: estimate first to choose an architecture, model to plan, test to validate, measure to manage. A team that skips estimation designs blindly; a team that trusts its estimate over later measurements is overconfident.

## Common mistakes

- **Computing without a purpose.** Ten numbers that no design decision uses. Fix: start from the decision; compute what it needs.
- **Sizing for the average.** Fix: apply a stated peak factor, then a target utilisation and redundancy.
- **Hidden assumptions.** Numbers appear without saying where they came from. Fix: write the assumption list first and derive everything from it.
- **False precision.** "We need 347.22 servers." Fix: one or two significant figures, and ranges where uncertainty is large.
- **Unit errors.** Bits versus bytes, per day versus per second, decimal versus binary prefixes at large scales. Fix: write units next to every number and check them at the end.
- **Mixing metadata and blobs.** Treating a 2 MB photo as a database row. Fix: estimate the metadata path and the object path separately.
- **Forgetting multipliers.** Replication (often 3×), indexes, fan-out (one post delivered to thousands of feeds), retries, backups. Fix: a short checklist of multipliers after the base number.
- **Padding at every step.** "Times 2 to be safe" on each line compounds. Fix: put margin in one place, for named reasons.
- **No conclusion.** Fix: end every estimate with "so the design needs X".

## Interview perspective

In most system design interviews, estimation takes about five minutes, after requirements and before the high-level design. Interviewers are not checking arithmetic speed; they are checking that you can turn vague scale into numbers, choose sensible assumptions, and use the numbers to justify the design. Some interviewers now skip or shorten estimation and ask you to estimate only where a decision depends on it (see [[d9-estimate-only-decisions]]); either way, the skill is the same.

> [!INTERVIEW] What a strong answer sounds like
> "Let me size the parts that affect the design. Assuming 50 million daily users and one photo upload per five users per day, that's 10 million uploads a day, about 120 per second, 350 at peak: one metadata database handles that. Views at 30 per user per day are about 15,000 per second, 50,000 at peak, so reads dominate 150 to 1 and we want feed caching and a CDN for images. Photos at 2 MB are 20 TB a day, roughly 100 PB over five years with replication, which is object storage with lifecycle tiers, and egress for thumbnails is about 20 Gbit/s at peak, which is CDN territory. The assumption I'd most want to verify is photo size, because storage cost is linear in it."

Questions to be ready for:

- **"How many servers do we need?"** Peak QPS ÷ (per-server capacity × target utilisation), plus redundancy; say what per-server capacity you assumed and why.
- **"How much storage over five years?"** Objects per day × size × days × replication, separating metadata from blobs, plus index overhead.
- **"Will it fit in memory?"** Size the hot set (often a fraction of total data), compare with a single node's memory, decide on a cache cluster size.
- **"What if traffic is 10 times higher?"** Re-run the model; say which components cross a threshold (database writes, network) and what changes in the design.
- **"Which of your assumptions worries you most?"** The one the result is most sensitive to, and how you would verify it.

Follow-ups that probe depth: "How did you get the peak factor?", "What's 2^32?" (about 4.3 billion; for example the IPv4 address space, or the limit of a 32-bit unsigned counter), "Why 500 bytes per row?", "What changes if we keep data forever?".

## Practice

### Easy: per-second conversions

Convert each to an average per second, then to a peak per second with a factor of 3: (a) 20 million messages a day; (b) 1.5 billion page views a month; (c) 300,000 orders a day; (d) 6 billion events a day.

> [!HINT] Hint
> Use 1 million per day ≈ 12 per second, and 2.5 × 10^6 seconds per month.

> [!HINT] Solution
> (a) 20 × 12 ≈ 230 per second average, about 700 at peak. (b) 1.5 × 10^9 ÷ 2.5 × 10^6 = 600 per second average, 1,800 at peak. (c) 0.3 × 12 ≈ 3.5 per second average, about 10 at peak: tiny. (d) 6,000 × 12 ≈ 70,000 per second average, about 200,000 at peak: a large, distributed ingestion problem.

### Medium: size a chat service's message store

A chat app has 20 million daily active users, each sending 40 messages a day. Messages average 100 bytes of text plus 150 bytes of metadata. Messages are kept for 3 years, stored with 3 replicas, with indexes adding 50% on top of the data. Estimate: average and peak message writes per second (peak factor 4, since the users are concentrated in one country), storage per day, total storage after 3 years, and say whether this fits one database server or needs sharding.

> [!HINT] Hint
> Compute raw bytes per day first, then apply index overhead and replicas once each.

> [!HINT] Solution
> Messages per day: 2 × 10^7 × 40 = 8 × 10^8. Writes: 8 × 10^8 ÷ 86,400 ≈ 9,300 per second average (≈ 8,000 with the 10^5 shortcut), about 37,000 at peak. Bytes per message: 250. Raw per day: 8 × 10^8 × 250 = 2 × 10^11 = 200 GB. With indexes (× 1.5): 300 GB per day. Over 3 years (about 1,100 days): 330 TB per copy; with 3 replicas, about 1 PB. Conclusion: both the peak write rate (tens of thousands per second) and the total size (hundreds of TB per copy) exceed a single relational database server's comfortable range, so this needs a sharded or wide-column store partitioned by conversation (see [[d5-wide-column]]), and probably tiering of old messages to cheaper storage.

### Hard: estimate and decide for a video-upload platform

A short-video platform expects 200 million daily active users. Assume 2% upload one video a day, averaging 30 seconds; uploads are transcoded into 4 renditions totalling 3 times the original size; the original is 10 MB per 30-second video. Each user watches 40 videos a day, averaging 15 seconds watched at 2 Mbit/s. Estimate upload QPS, daily new storage (originals plus renditions), egress at peak (factor 3), and the number of transcoding workers if one worker transcodes one 30-second video in 60 seconds. Then name the three design decisions these numbers force, and the assumption the egress figure is most sensitive to.

> [!HINT] Hint
> Egress = concurrent viewing seconds × bitrate. Count viewing seconds per day first, then divide by seconds per day.

> [!HINT] Solution
> **Uploads**: 2 × 10^8 × 0.02 = 4 × 10^6 a day ≈ 46 per second average, about 140 at peak. **Storage**: originals 4 × 10^6 × 10 MB = 40 TB a day; renditions 3 × 40 = 120 TB; total 160 TB a day, about 58 PB a year before replication. **Egress**: viewing seconds per day = 2 × 10^8 × 40 × 15 = 1.2 × 10^11 s. Average concurrent streams = 1.2 × 10^11 ÷ 86,400 ≈ 1.4 × 10^6. × 2 Mbit/s ≈ 2.8 Tbit/s average, about 8 Tbit/s at peak. **Transcoding**: each upload needs 60 worker-seconds; at peak 140 per second × 60 = 8,400 workers busy, so about 10,000–12,000 with headroom at 70–80% utilisation; these are batch jobs, so autoscaled and suited to spot capacity. **Decisions**: (1) video delivery must be on a large CDN, possibly several, since terabits per second cannot come from origin servers; (2) storage at tens of petabytes a year needs object storage with aggressive lifecycle tiering and deletion of unpopular renditions; (3) transcoding is a large, elastic, queue-driven batch fleet decoupled from upload. **Sensitivity**: egress is linear in watch time per user and in bitrate; bitrate is the assumption to pin down, and adaptive bitrate per device and network is the main lever to reduce it.

## Quick revision {#quick-revision}

- Estimate to **decide**: start from the decision (shard? cache? CDN?), end with the design consequence.
- Method: decision → assumptions → per-second averages → peak and margin → storage, bandwidth, memory, servers → sanity check → conclusion.
- 2^10 ≈ 10^3 (K), 2^20 ≈ 10^6 (M), 2^30 ≈ 10^9 (G), 2^40 ≈ 10^12 (T), 2^50 ≈ 10^15 (P); errors 2–13%, harmless. 2^32 ≈ 4.3 × 10^9.
- Seconds: day 86,400 ≈ 10^5; month ≈ 2.5 × 10^6; year ≈ 3 × 10^7. **1 million/day ≈ 12/s.**
- Latency orders: L1 ~1 ns; memory ~100 ns; SSD random read ~20–100 µs; same-zone RTT ~0.1–0.5 ms; cross-zone ~1–2 ms; disk seek ~2–10 ms; intercontinental RTT ~70–250 ms. Memory ≈ 1,000× faster than a network round trip.
- Throughput rough: app server 10^3–10^4 req/s; DB primary 10^3–10^4 simple queries/s; in-memory KV node ~10^5 ops/s; NIC 10–25 Gbit/s.
- Peak-to-average: 2–3× global consumer, 3–5× single country, up to 10× business, 10–100× events. Size for the busiest minute, not the day.
- Servers = peak ÷ (per-server capacity × target utilisation 50–70%) + redundancy (N + 1, zone/region loss).
- Margins have named reasons (bursts, failures, growth); do not multiply "×2" at every step.
- **Assumptions** first, explicit and adjustable; prefer given data → behaviour → references → stated guesses. Check sensitivity: which input moves the result most.
- Separate **metadata** (rows, QPS) from **blobs** (bytes, storage, egress). Remember multipliers: replication, indexes, fan-out, retries.
- Keep 1–2 significant figures; arithmetic in powers of ten; thresholds (fits in memory? one DB? one NIC?) matter more than digits. Check units (bits vs bytes ×8).

## Key takeaways {#key-takeaways}

- Back-of-the-envelope estimation exists to make design decisions before measurements exist; every estimate should end with what it means for the architecture.
- A small set of memorised numbers (powers of two, seconds per day, data sizes, latency and throughput orders of magnitude) makes feasibility checks a matter of mental arithmetic.
- Systems fail at their peaks, so convert daily totals to per-second averages, apply a stated peak factor, and size with target utilisation and redundancy rather than at the average.
- State every assumption, derive every result from the list, and identify which assumption the answer is most sensitive to; that is where verification effort belongs.
- An answer right to within a factor of two or three, presented with its reasoning, is more useful than a precise-looking number, because input uncertainty dwarfs rounding error and design changes happen at order-of-magnitude thresholds.
