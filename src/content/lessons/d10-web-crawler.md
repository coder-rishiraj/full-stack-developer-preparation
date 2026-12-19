---
summary: A web crawler discovers and downloads pages from the public web, politely and without end, so that a search engine, archive or dataset always has a fresh copy. This lesson designs one that fetches a billion pages a month, then goes deep on the URL frontier and politeness, URL and content deduplication with Bloom filters and SimHash, and running a distributed fetcher fleet that survives failures, ending with a 45-minute interview walkthrough.
difficulty: advanced
minutes: 110
objectives:
  - Estimate fetch rate, bandwidth, open connections, page storage and seen-set memory for a large crawler, stating every assumption
  - Design a URL frontier that orders work by priority while keeping every host within its politeness limit and obeying robots.txt
  - Choose between an exact seen set and a Bloom filter, size a Bloom filter, and detect duplicate and near-duplicate pages with checksums and SimHash
  - Partition hosts across a distributed fetcher fleet, classify fetch failures for retry, and recover from node, DNS and storage failures
  - Recognise crawler traps and present the whole design in a 45-minute interview
---

## Introduction

A **web crawler** (also called a spider or bot) is a program that starts from a list of known web addresses, downloads those pages, finds the links inside them, and then downloads the pages those links point to, again and again. Search engines use crawlers to build their index; web archives use them to keep copies of the web over time; researchers and AI teams use them to collect text datasets; companies use narrow crawlers to watch prices or check their own sites for broken links. The task sounds like a loop of five lines. At the scale of billions of pages, almost every line of that loop becomes its own design problem.

An analogy: imagine a census office that must visit every house in a country that keeps building new streets. It starts with a list of known addresses. Each visit reveals neighbours' addresses that go on the to-visit list, unless someone has already been there. The office has thousands of census takers, but it must not send twenty of them to the same block of flats on one morning (the residents would complain, and the building manager might ban them), and some buildings put a sign on the door saying which floors visitors may not enter. Popular areas are revisited often because they change; quiet villages less often. The analogy breaks in two places: houses do not appear by the million overnight, and no real street is infinitely long, while a website can generate endless pages from a single calendar widget.

Interviewers like this problem because it has no single hot path to optimise. The hard parts are discipline and bookkeeping: deciding what to fetch next, never overloading a site, never fetching the same thing twice, not getting stuck in traps, and keeping a fleet of thousands of fetchers working when networks, servers and sites misbehave. This lesson follows the module's fixed structure: requirements, estimates, API, data model, high-level design, three deep dives, scaling, failures, trade-offs and an interview walkthrough.

## Before you start

- **Breadth-first search** on a graph: the web is a directed graph and the basic crawl is a BFS over it. See [[a8-bfs]].
- **Queues and producer-consumer pipelines**: the crawler is a chain of stages connected by queues. See [[d5-queues]] and [[d5-producer-consumer]].
- **Bloom filters**: compact, probabilistic set membership. See [[d5-bloom-filter]].
- **Consistent hashing**: assigning keys to nodes so that few keys move when a node changes. See [[d4-consistent-hashing]].
- **Rate limiting** ideas, applied here to our own outgoing requests. See [[d10-rate-limiter]].
- **Retries and idempotency**: retrying safely with backoff. See [[d7-retry-strategies]] and [[d4-idempotency]].
- **Object storage and search indexing**, where the crawler's output goes. See [[d5-object-storage]] and [[d5-search-indexing-pipeline]].

## Requirements

### Functional requirements

1. **Start from seeds.** Accept a set of seed URLs (popular sites, sitemaps, previously known URLs) and crawl outward from them.
2. **Fetch pages** over HTTP and HTTPS, follow redirects, and store the response body and headers.
3. **Extract links** from HTML, turn relative links into absolute URLs, normalise them, and add the ones not yet known to the work list.
4. **Respect site rules**: obey `robots.txt` and keep the request rate to every site low.
5. **Avoid duplicates**: do not fetch the same URL twice in one crawl cycle, and recognise pages whose content is identical or nearly identical to one already stored.
6. **Recrawl** pages over time, more often for pages that change often or matter more.
7. **Hand off** fetched content to downstream consumers (an indexer, an archive, a dataset builder) without waiting for them.

Out of scope unless the interviewer asks: rendering JavaScript-heavy pages in a headless browser (discussed as a variation), downloading images and video, indexing and ranking themselves, and crawling content behind logins.

### Non-functional requirements

- **Politeness.** Never overload a website. This is a hard constraint, not an optimisation: an impolite crawler gets blocked, harms small sites, and can get its operator into legal and reputational trouble.
- **Scalability.** A billion pages a month as a starting point, with a design that grows to tens of billions by adding machines.
- **Robustness.** The web is full of malformed HTML, endless redirect chains, servers that accept a connection and never answer, multi-gigabyte "pages" and deliberate traps. None of these may stop or slow the whole crawler.
- **Freshness.** Important, fast-changing pages (news front pages) are revisited within hours; stable pages within weeks.
- **Extensibility.** New content types, new extractors and new consumers can be plugged in without redesigning the core.
- **Recoverability.** A crashed node or a restart loses at most a few minutes of work, never the crawl's state.

## Scale estimates

Assume **1 billion pages a month**, an average HTML size of **100 KB** (only the HTML is fetched, not images or scripts), compression of about **4:1** when stored, **40 links** per page of which **a quarter** are new, a fetch that keeps a connection busy for **1.5 seconds** on average (DNS, TCP and TLS set-up, server think time, transfer), raw pages kept for **a year**, and a seen set of **10 billion** URLs.

```js title="crawl-estimate.js"
// Back-of-the-envelope numbers for a web crawler. Every assumption is a named constant.
const PAGES_PER_MONTH = 1e9;      // pages fetched per month (target)
const AVG_HTML_KB = 100;          // average HTML size fetched (assumed; images not fetched)
const COMPRESSION = 4;            // HTML compresses roughly 4:1 with gzip/zstd (assumed)
const LINKS_PER_PAGE = 40;        // outgoing links extracted per page (assumed)
const NEW_URL_SHARE = 0.25;       // share of extracted links not seen before (assumed)
const PEAK_FACTOR = 2;            // crawlers run flat out; 2x leaves headroom for bursts
const FETCH_SECONDS = 1.5;        // average time one fetch keeps a connection busy
const MONTHS_KEPT = 12;           // raw pages kept a year before older versions expire
const SEEN_URLS = 10e9;           // URLs ever discovered, size of the seen set

const u = (n, unit) => {
  for (const [v, s] of [[1e15, "P"], [1e12, "T"], [1e9, "G"], [1e6, "M"], [1e3, "k"]]) {
    if (n >= v) return (n / v).toFixed(1) + " " + s + unit;
  }
  return n.toFixed(1) + " " + unit;
};
const secondsPerMonth = 30 * 24 * 3600;
const qps = PAGES_PER_MONTH / secondsPerMonth;
console.log("fetches/s  avg", qps.toFixed(0), " peak", (qps * PEAK_FACTOR).toFixed(0));
const bytesPerSec = qps * AVG_HTML_KB * 1000;
console.log("download   avg", u(bytesPerSec * 8, "bit/s"), " peak", u(bytesPerSec * 8 * PEAK_FACTOR, "bit/s"));
console.log("open conns    ", (qps * PEAK_FACTOR * FETCH_SECONDS).toFixed(0), "(Little's law at peak)");
const monthRaw = PAGES_PER_MONTH * AVG_HTML_KB * 1000;
console.log("raw HTML/month", u(monthRaw, "B"), " compressed", u(monthRaw / COMPRESSION, "B"));
console.log("kept 1 year   ", u((monthRaw / COMPRESSION) * MONTHS_KEPT, "B"), "(x3 replicas:",
  u((monthRaw / COMPRESSION) * MONTHS_KEPT * 3, "B") + ")");
const linksPerSec = qps * LINKS_PER_PAGE;
console.log("links found/s ", u(linksPerSec, ""), " new URLs/s", u(linksPerSec * NEW_URL_SHARE, ""));
console.log("seen set exact", u(SEEN_URLS * 8, "B"), "(8-byte fingerprints)");
const bloomBits = -(SEEN_URLS * Math.log(0.01)) / Math.log(2) ** 2;
console.log("seen set bloom", u(bloomBits / 8, "B"), "(1% false positives)");
```

```output
fetches/s  avg 386  peak 772
download   avg 308.6 Mbit/s  peak 617.3 Mbit/s
open conns     1157 (Little's law at peak)
raw HTML/month 100.0 TB  compressed 25.0 TB
kept 1 year    300.0 TB (x3 replicas: 900.0 TB)
links found/s  15.4 k  new URLs/s 3.9 k
seen set exact 80.0 GB (8-byte fingerprints)
seen set bloom 12.0 GB (1% false positives)
```

What each line means for the design:

- **About 400 fetches a second on average, 800 at peak.** That is a small number for one web service, but each fetch goes to a different, slow, unreliable remote server. The constraint is not CPU; it is the number of requests in flight and the politeness rules.
- **About 300 Mbit/s of download, 600 at peak.** A handful of well-connected machines could carry it. Bandwidth is not the bottleneck at this scale; it becomes one at tens of billions of pages a month.
- **About 1,200 open connections at peak.** By **Little's law** (requests in flight = arrival rate × time each request takes), 772 fetches per second that each last 1.5 seconds keep about 1,160 connections open. This is why fetchers use asynchronous input and output: a thread per connection works, but an event loop handling thousands of sockets per machine is cheaper ([[d4-throughput-concurrency]]).
- **25 TB of compressed HTML a month, 900 TB a year with three replicas.** This belongs in object storage, written in large batched files, not in a database.
- **15,000 links found a second, about 4,000 of them new.** Every one of the 15,000 must be checked against the seen set, so that check must be fast, and the frontier must absorb 4,000 additions a second while handing out only 400. The frontier therefore grows, and must live mostly on disk.
- **The seen set: 80 GB exact, or 12 GB as a Bloom filter at 1% false positives.** Both fit across a few machines' memory; the deep dive explains when the 85% saving is worth the errors.

> [!NOTE] Pages per month versus pages discovered
> The crawl rate (400 per second) and the discovery rate (4,000 new URLs per second) differ by ten times. A crawler always knows about far more URLs than it can fetch. That gap is why prioritisation matters: the frontier decides which tenth of the known web gets fetched.

## API

A crawler has no end users calling it per request. Its interfaces are an operator API for control, and an output contract for consumers.

```http title="crawler-control.http"
# Add seeds, optionally with a priority and a recrawl interval.
POST /v1/seeds
{ "urls": ["https://news.example/", "https://docs.example/sitemap.xml"],
  "priority": "high", "recrawl": "PT6H" }
-> 202 { "accepted": 2, "duplicates": 0 }

# Per-host policy overrides (operators lower rates for sites that complained).
PUT /v1/hosts/shop.example/policy
{ "min_delay_ms": 5000, "max_pages_per_day": 20000, "blocked": false }
-> 200

# Status of one URL, for debugging.
GET /v1/urls?url=https%3A%2F%2Fnews.example%2Fa%2Fstory%3Fid%3D7
-> 200 { "state": "fetched", "last_fetch": "2026-12-18T09:12:44Z", "http_status": 200,
         "content_hash": "9f2c...", "next_fetch_after": "2026-12-18T15:12:44Z" }

# Fleet health.
GET /v1/stats -> 200 { "fetches_per_s": 412, "frontier_urls": 3.1e9, "hosts_active": 812044,
                       "error_rate": 0.031, "dns_p99_ms": 38 }
```

The **output contract** is an event per fetched page on a log such as Kafka ([[d5-event-streaming]]): `{url, final_url, fetched_at, http_status, content_type, content_hash, blob_ref, outlinks_count}`. The page body itself is not in the event; `blob_ref` points to where it sits in object storage. Consumers (indexer, archive, dataset builder) read at their own pace and the crawler never waits for them.

## Data model

Three kinds of state, each in a store that fits its access pattern:

```sql title="crawler state (wide-column or key-value store)"
-- One row per known URL, keyed by a 64-bit fingerprint of the normalised URL.
-- Billions of rows, point reads and writes only: a wide-column/KV store fits.
url_state (
  url_fp          BIGINT PRIMARY KEY,   -- hash of normalised URL
  url             TEXT,
  host            TEXT,
  state           TEXT,                 -- discovered | queued | fetched | gone | failed
  priority        REAL,
  last_fetch_at   TIMESTAMP,
  next_fetch_at   TIMESTAMP,            -- recrawl schedule
  etag            TEXT,                 -- for conditional GETs
  last_modified   TEXT,
  content_hash    BIGINT,               -- exact duplicate detection
  simhash         BIGINT,               -- near-duplicate detection
  fail_count      INT
)

-- One row per host: politeness and robots.txt state, read on every scheduling decision.
host_policy (
  host            TEXT PRIMARY KEY,
  robots_txt      BLOB,                 -- parsed rules, cached
  robots_fetched  TIMESTAMP,
  min_delay_ms    INT,
  next_allowed_at TIMESTAMP,
  error_rate      REAL,                 -- recent failures; high values slow the host down
  pages_today     INT
)
```

Page bodies go to **object storage** as large append-only container files (the archive world uses the **WARC** format, Web ARChive, which packs many request and response records into one compressed file), each a few hundred megabytes to a gigabyte. Writing millions of 100 KB objects individually would be slow and expensive; batching them into big files is the standard approach, with `(file, offset, length)` as the `blob_ref`.

## High-level design

```mermaid title="Crawler components and data flow"
flowchart LR
  SEED["Seeds and sitemaps"] --> FR["URL frontier"]
  FR --> FE["Fetchers (async HTTP)"]
  DNS["DNS cache"] --> FE
  RB["robots.txt cache"] --> FR
  FE --> ST[("Page store: WARC files")]
  FE --> PA["Parser and link extractor"]
  PA --> CD{"Content seen?"}
  CD --> UN["URL normaliser and filters"]
  UN --> US{"URL seen?"}
  US -->|new| FR
  FE --> EV["Fetch events log"]
  EV --> IX["Indexer, archive, datasets"]
```

What to notice: the loop is closed (the frontier feeds fetchers, whose output feeds the frontier), so the system's growth is self-sustaining; the two diamond-shaped checks are where duplicates are stopped; and consumers hang off a log at the side, so a slow indexer never slows the crawl.

The life of one URL:

1. The **frontier** picks `https://news.example/a/story?id=7` because it has high priority and the host `news.example` has not been contacted for long enough. It first checks the cached `robots.txt` for that host; the path is allowed.
2. A **fetcher** resolves the host name through its **DNS cache**, opens (or reuses) a connection, and sends `GET` with `If-None-Match` set to the stored ETag. The server returns `200` with 87 KB of HTML.
3. The fetcher appends the response to the current **WARC file** in object storage and publishes a fetch event.
4. The **parser** extracts 52 links, resolves relative ones against the page URL, and computes the page's checksum and SimHash. If the content matches a stored page exactly, its links are not processed again.
5. Each link goes through the **normaliser and filters** (scheme allowed, URL not too long, path not a known trap pattern), then the **seen-URL check**. About a quarter are new; they are written to `url_state` and added to the frontier with a priority.
6. The page's `url_state` row gets `last_fetch_at`, the content hash and a `next_fetch_at` based on how often it seems to change.

The three hardest parts are the next three sections: the frontier, deduplication, and running the fleet at scale.

## URL frontier, priority and politeness {#d10-crawler-frontier}

The **URL frontier** is the crawler's to-do list: the data structure that holds every URL discovered but not yet fetched and decides which one to fetch next. It has two jobs that pull in opposite directions. **Priority** says fetch the most valuable URL first. **Politeness** says never send requests to one website faster than it can comfortably handle. A plain queue does neither, and a plain priority queue gets the first right and the second badly wrong, because the most valuable URLs tend to cluster on the same few large sites.

### Why a single queue fails

A first design is breadth-first search: a FIFO queue of URLs, workers taking from the head. Links on a page usually point to the same site (navigation menus, article lists), so a FIFO queue soon holds long runs of URLs from one host. A hundred workers taking the next hundred URLs send a hundred simultaneous requests to that host. For a small site on shared hosting, that is indistinguishable from an attack. The site's operators block the crawler, and the crawler has done harm.

Swapping in a priority queue makes it worse: high-priority URLs are concentrated on high-importance sites, so all workers pile onto those.

### Politeness rules

**Politeness** means limiting the load a crawler places on each site. The standard rules:

- **One connection at a time per host**, or a very small number for large sites that allow it.
- **A gap between requests** to the same host. Crawlers commonly use either a fixed minimum delay (one to several seconds) or a delay proportional to how long the last fetch took. The Mercator crawler, an influential research design from the late 1990s, waited ten times the duration of the previous download; a slow, struggling server is automatically given more room.
- **Back off when the site says so.** `429 Too Many Requests` and `503 Service Unavailable`, especially with a `Retry-After` header, mean slow down for the whole host, not only retry that one URL. A rising error rate or rising response time should also reduce the rate automatically.
- **Identify yourself.** Send a descriptive `User-Agent` with a URL explaining the crawler and how to contact its operators, so site owners can set rules for it or complain to a person.

What counts as "one site" matters. Limiting per host name is simplest, but thousands of host names (`a.blogs.example`, `b.blogs.example`) can share one server, and a single host name can be served by a large CDN that copes with far more. Production crawlers often apply limits at several levels: per host name, per IP address, and per registered domain.

### robots.txt

**`robots.txt`** is a plain-text file at the root of a host (`https://news.example/robots.txt`) in which the site states which paths crawlers may fetch. It was an informal convention from 1994 and was standardised as the **Robots Exclusion Protocol** in RFC 9309 (2022). A minimal example:

```text title="robots.txt"
User-agent: *
Disallow: /search
Disallow: /cart/
Allow: /cart/help

User-agent: ExampleBot
Disallow: /
```

Rules are grouped by `User-agent`; a crawler follows the group that matches its product token most specifically, or the `*` group. When several rules match a path, RFC 9309 says the most specific (longest) match wins, and `Allow` wins a tie. Points from the RFC that a crawler design must handle:

- **Caching.** Fetch `robots.txt` once per host and cache it; the RFC says crawlers should not use a cached copy for more than 24 hours, except when the file cannot be fetched.
- **Missing or forbidden file.** A 4xx response (such as 404) means no rules apply; the crawler may fetch anything.
- **Server error.** A 5xx response or network failure means the crawler must assume it may fetch nothing from that host until it can read the file. This protects a site that is struggling.
- **Redirects.** The crawler should follow at least five redirects when fetching `robots.txt`.
- **Size.** Crawlers must parse at least the first 500 KiB of the file.
- **Not security.** `robots.txt` is advisory. It tells well-behaved crawlers what to skip; it does not stop anyone, and listing private paths in it advertises them.

`Crawl-delay` is a common extension that asks for a gap between requests, but it is not part of RFC 9309, and major crawlers treat it differently (some honour it, Google's documentation says Googlebot ignores it). A crawler can choose to honour it as a minimum. **Sitemaps** (XML files listing a site's URLs, often referenced from `robots.txt`) are the friendly counterpart: they tell the crawler what exists and, through `lastmod`, roughly when it changed.

Because every URL must pass the `robots.txt` check, the frontier stores the parsed rules in `host_policy` and checks them before a URL is handed out, not after it is fetched.

### Front queues and back queues

The classic structure, introduced by Mercator and taught in information-retrieval textbooks, splits the frontier in two:

- **Front queues** handle priority. There is one queue per priority level. New URLs are given a priority and put in the matching queue.
- **Back queues** handle politeness. Each back queue holds URLs of **exactly one host**. A fetcher may only take from a back queue whose host is allowed to be contacted now.
- A **ready heap** (a min-heap keyed by time) holds, for each back queue, the earliest moment its host may next be contacted. A fetcher pops the heap's top entry, waits if that time is still in the future, takes one URL from that host's queue, and pushes the host back with time `now + delay`.
- When a back queue empties, it is refilled by taking URLs from the front queues, choosing which front queue to take from with a bias toward high priority (for example, three turns for high, two for medium, one for low). A URL whose host already has a back queue joins that queue.

```mermaid title="Mercator-style frontier"
flowchart LR
  NEW["New URLs with priority"] --> PRI["Prioritiser"]
  PRI --> F1["Front queue: high"]
  PRI --> F2["Front queue: medium"]
  PRI --> F3["Front queue: low"]
  F1 --> SEL["Biased selector"]
  F2 --> SEL
  F3 --> SEL
  SEL --> B1["Back queue: news.example"]
  SEL --> B2["Back queue: shop.example"]
  SEL --> B3["Back queue: blog.example"]
  B1 --> H{"Ready heap: next allowed time per host"}
  B2 --> H
  B3 --> H
  H --> W["Fetcher workers"]
```

What to notice: priority decides the order in which URLs reach the back queues; politeness decides the order in which back queues are served; the heap means a worker never scans thousands of queues to find one it may use.

The textbook rule of thumb is about three times as many back queues as fetcher threads, so there is nearly always a host ready to serve. With too few back queues, workers sit idle waiting for politeness gaps; with too many, memory is wasted on queues that are rarely served.

### A runnable frontier

The simulation below builds a small frontier with three priority levels, per-host back queues and a ready heap, and compares it with a naive FIFO. Two workers each spend 200 ms per fetch; the polite frontier enforces at least 1,000 ms between two fetches of one host. Time is simulated, so the output is the same on every run.

```js title="frontier.js"
// A small polite URL frontier: priority front queues feed per-host back queues,
// and a min-heap of "host is next allowed at time t" decides what to fetch next.
// Time is virtual (milliseconds), so the run is deterministic.

class MinHeap {
  constructor() { this.a = []; }
  // A sorted array is enough for a demo; a real heap gives O(log n) push and pop.
  // Ties go to the host that became ready first (seq), which keeps priority order.
  push(x) {
    x.seq = this.seq = (this.seq ?? 0) + 1;
    this.a.push(x);
    this.a.sort((p, q) => p.at - q.at || p.seq - q.seq);
  }
  pop() { return this.a.shift(); }
}

class Frontier {
  constructor({ delayMs, weights }) {
    this.front = [[], [], []];          // 0 = high, 1 = medium, 2 = low priority
    this.back = new Map();              // host -> FIFO of URLs for that host only
    this.ready = new MinHeap();         // { host, at }: earliest next fetch per host
    this.delayMs = delayMs;             // politeness gap between two fetches of a host
    this.weights = weights;             // how often each front queue is drained
    this.turn = 0;
  }
  add(url, priority) { this.front[priority].push(url); }
  // Move URLs from front queues to back queues, picking queues by weight.
  refill() {
    while (this.front.some((q) => q.length)) {
      const p = this.weights[this.turn++ % this.weights.length];
      const url = this.front[p].shift();
      if (!url) continue;
      const host = new URL(url).host;
      if (!this.back.has(host)) {
        this.back.set(host, []);
        this.ready.push({ host, at: 0 });
      }
      this.back.get(host).push(url);
    }
  }
  // Return the next URL that may be fetched at or after `now`, and when.
  next(now) {
    const slot = this.ready.pop();
    if (!slot) return null;
    const at = Math.max(now, slot.at);
    const url = this.back.get(slot.host).shift();
    if (this.back.get(slot.host).length) {
      this.ready.push({ host: slot.host, at: at + this.delayMs });
    } else {
      this.back.delete(slot.host);
    }
    return { url, at };
  }
}

const seeds = [
  ["https://news.example/a", 0], ["https://news.example/b", 0], ["https://news.example/c", 0],
  ["https://news.example/d", 1], ["https://shop.example/1", 1], ["https://shop.example/2", 2],
  ["https://blog.example/x", 2], ["https://blog.example/y", 2], ["https://wiki.example/p", 1],
];

function maxPerHostInWindow(log, windowMs) {
  let worst = 0;
  for (const e of log) {
    const n = log.filter((f) => f.host === e.host && f.at >= e.at && f.at < e.at + windowMs).length;
    worst = Math.max(worst, n);
  }
  return worst;
}

// Naive crawler: one FIFO, 2 workers, each fetch takes 200 ms.
{
  const log = [];
  const free = [0, 0];
  for (const [url] of seeds) {
    const w = free[0] <= free[1] ? 0 : 1;
    log.push({ at: free[w], host: new URL(url).host, url, w });
    free[w] += 200;
  }
  console.log("naive FIFO: max fetches to one host in 1 s =", maxPerHostInWindow(log, 1000),
    " finished at", Math.max(...free), "ms");
}

// Polite frontier: same workers, 1,000 ms minimum gap per host.
const f = new Frontier({ delayMs: 1000, weights: [0, 0, 0, 1, 1, 2] });
for (const [url, p] of seeds) f.add(url, p);
f.refill();
const log = [];
const free = [0, 0];
for (;;) {
  const w = free[0] <= free[1] ? 0 : 1;
  const job = f.next(free[w]);
  if (!job) break;
  log.push({ at: job.at, host: new URL(job.url).host, url: job.url, w });
  free[w] = job.at + 200;
}
for (const e of log) console.log(`t=${String(e.at).padStart(4)}ms worker${e.w}  ${e.url}`);
console.log("polite: max fetches to one host in 1 s =", maxPerHostInWindow(log, 1000));
console.log("finished at", Math.max(...free), "ms");
```

```output
naive FIFO: max fetches to one host in 1 s = 4  finished at 1000 ms
t=   0ms worker0  https://news.example/a
t=   0ms worker1  https://shop.example/1
t= 200ms worker0  https://wiki.example/p
t= 200ms worker1  https://blog.example/x
t=1000ms worker0  https://news.example/b
t=1000ms worker1  https://shop.example/2
t=1200ms worker0  https://blog.example/y
t=2000ms worker1  https://news.example/c
t=3000ms worker0  https://news.example/d
polite: max fetches to one host in 1 s = 1
finished at 3200 ms
```

Reading the output:

- The **naive FIFO** finishes in 1,000 ms but sends four requests to `news.example` within one second, because its first four URLs are all from that host.
- The **polite frontier** never sends more than one request per host per second. At t = 0 the two workers take the first two ready hosts (`news.example`, then `shop.example`), and at t = 200 ms they move to other hosts instead of returning to `news.example`. From t = 1,000 ms on, hosts become ready again one by one.
- Within `news.example`, the order is `a`, `b`, `c`, then `d`: the high-priority URLs were moved into the back queue before the medium one.
- The cost of politeness is visible: 3,200 ms instead of 1,000 ms, and from t = 1,200 ms one worker is often idle, because this toy crawl has only four hosts. A real frontier keeps hundreds of thousands of hosts active, so there is almost always a ready host and politeness costs throughput only on the last few hosts with deep queues. This is the key insight: **crawl throughput comes from breadth across hosts, never from depth on one host.**

### Choosing priorities

Priority is a score, and the signals that feed it depend on the crawler's purpose:

- **Importance of the page or site**: link-based scores in the PageRank family, the number of known inbound links, or traffic data. A link from a highly ranked page is worth more than a link from an unknown one.
- **Depth**: pages many clicks from a site's home page are usually less valuable, and very deep paths are a sign of a trap.
- **Freshness need**: a news front page whose content changed on each of the last five visits should come back in hours; a page unchanged for a year can wait.
- **Purpose-specific signals**: a focused crawler (only recipes, only one language) scores links by how likely their target is to be on topic, using anchor text and the topic of the linking page.
- **Fairness**: so that a few giant sites do not take the whole budget, cap the share of each crawl cycle any host or domain may use.

### Recrawling and freshness

A crawler that only discovers new URLs goes stale. Every fetched URL gets a `next_fetch_at`. A common policy estimates each page's change rate from history: if the content hash changed on most recent visits, shorten the interval (for example, halve it, down to a floor); if it did not change, lengthen it (up to a ceiling). Recrawls should use **conditional requests**: send `If-None-Match` with the stored ETag or `If-Modified-Since` with the stored date, and a server that supports them replies `304 Not Modified` with no body, saving both sides bandwidth. Recrawl URLs and newly discovered URLs then compete in the same frontier, usually with a budget split between them.

### Where the frontier lives

With billions of URLs, the frontier cannot sit in memory. Implementations keep the head of each queue in memory and the rest in disk-backed files or a key-value store, appending at the tail and reading in batches at the head. Since each host's back queue is consumed slowly (one URL every few seconds), only a small buffer per host needs to be in memory. A sharded frontier is split by host, which the failure and scale section explains.

```quiz
Q: A crawler has 1,000 fetcher workers and a frontier that is a single priority queue sorted by page importance. What is the most likely failure?
- [ ] The crawler will fetch unimportant pages first
- [x] Workers will send many simultaneous requests to the few large sites that hold most high-priority URLs, overloading them and getting the crawler blocked
- [ ] The priority queue cannot hold more than a million URLs
- [ ] Duplicate URLs will be fetched many times
> Important URLs cluster on important sites, so the top of a global priority queue is dominated by a few hosts, and 1,000 workers taking from it hit those hosts in parallel. Politeness has to be enforced structurally, with per-host back queues and a time-ordered ready heap. Priority order itself is fine, the size limit is an implementation detail, and duplicates are the seen set's job.
```

## URL and content deduplication with Bloom filters {#d10-crawler-dedup}

**Deduplication** in a crawler has two separate meanings. **URL deduplication** stops the crawler from fetching an address it already knows, which is checked fifteen thousand times a second in our estimate. **Content deduplication** recognises that two different addresses returned the same page, or nearly the same page, so the copy is not stored, indexed or mined for links again. Without both, a crawler spends most of its budget on repeats: studies of large crawls have long reported that a substantial fraction of fetched pages are exact or near duplicates of others (mirrors, printer-friendly versions, session IDs, tracking parameters).

### Step one: normalise URLs

Before asking "have I seen this URL?", the crawler turns each URL into a **canonical form**, so trivially different spellings compare equal. Safe normalisations, most of them defined in RFC 3986 (the URI syntax standard):

- lower-case the scheme and host (`HTTPS://News.Example` → `https://news.example`);
- remove the default port (`:443` for HTTPS, `:80` for HTTP);
- resolve `.` and `..` path segments;
- drop the fragment (`#comments`), which is never sent to the server;
- normalise percent-encoding (upper-case hex digits, decode unreserved characters).

Crawler-specific normalisations are judgement calls: removing known tracking parameters (`utm_source`), removing session IDs, sorting query parameters. They are usually right but not always: some sites do treat parameter order or a "tracking" parameter as meaningful. Two things a crawler must **not** assume without evidence are that `http://` and `https://` serve the same page, or that `www.example.com` and `example.com` do. Learn those equivalences from redirects the sites send, and from the `<link rel="canonical">` element pages use to name their preferred URL (treat it as a hint, since sites misconfigure it).

### Step two: the seen-URL set

The **seen set** answers "has this normalised URL ever been added?" Two options.

**An exact set** stores a 64-bit fingerprint of each URL (a hash of its normalised form). Ten billion fingerprints at 8 bytes is 80 GB, sharded by fingerprint across machines, in memory or in a key-value store with a memory cache. Lookups are batched: the parser collects the links of many pages, groups them by shard, and sends one batched request per shard. A 64-bit hash of 10 billion items has a small but non-zero chance of collisions (about 2.7 expected pairs by the birthday bound, n² / 2⁶⁵), which is acceptable: a colliding URL is skipped, rarely. This option also stores useful data per URL (state, next fetch time), which is why `url_state` exists anyway.

**A Bloom filter** is a bit array of `m` bits with `k` hash functions. Adding an item sets the `k` bits its hashes point to; checking an item looks at those `k` bits, and if any is zero the item was definitely never added. If all are one, the item was **probably** added, because other items may have set those bits. So a Bloom filter has **no false negatives** and a tunable rate of **false positives** ([[d5-bloom-filter]]).

The sizing formulas, for `n` items and a target false-positive rate `p`:

- bits needed: `m = -n · ln(p) / (ln 2)²`, which is about **9.6 bits per item for 1%** and 14.4 for 0.1%;
- best number of hash functions: `k = (m / n) · ln 2`, about 7 for 1%;
- expected false-positive rate with given `m`, `n`, `k`: `(1 - e^(-k·n/m))^k`.

What a false positive means in a crawler is the key interview point: the filter says "seen" for a URL that was never seen, so **that URL is never crawled**. At 1%, one new page in a hundred is silently lost. For a search engine, losing 1% of the long tail is usually an acceptable price for an 85% memory saving; for an archive that promises completeness it might not be. Bloom filters also cannot delete items (clearing a bit could remove other items), so a filter built for one crawl cycle is rebuilt rather than edited; a **counting Bloom filter** (small counters instead of bits) supports deletion at several times the memory.

A practical pattern uses both: a Bloom filter in each parser's memory as a fast first check that answers "definitely new" for most links without a network call, backed by the exact, sharded `url_state` store for the links the filter says might be seen, when exactness matters.

### Step three: duplicate content

Two different URLs can return the same bytes. The cheapest check is a **checksum** of the page body, such as a 64-bit hash, stored in a content-hash index: if a new page's hash already exists, store a pointer instead of the content and do not extract its links again. Exact hashing breaks on the smallest change, though: a timestamp, a visitor counter, a rotating advert or a different session ID in a link makes every copy unique. Hashing only the extracted main text, rather than the raw HTML, already helps a lot.

**Near-duplicate detection** finds pages that are almost the same. The widely used technique for web crawling is **SimHash**, introduced by Moses Charikar (2002) and applied to web crawling at Google by Manku, Jain and Das Sarma (2007), who used 64-bit fingerprints across about 8 billion pages and treated pages whose fingerprints differ in at most 3 bits as near-duplicates. SimHash works like this:

1. Break the text into features, such as overlapping three-word phrases (**shingles**).
2. Hash each feature to `b` bits.
3. Keep `b` counters. For each feature, add 1 to counter `i` if bit `i` of its hash is 1, otherwise subtract 1. (Weighted versions add a feature's weight instead.)
4. The fingerprint's bit `i` is 1 if counter `i` ended positive.

Similar documents share most features, so most counters end with the same sign and the fingerprints differ in only a few bits. Unrelated documents agree on about half the bits by chance. Finding all stored fingerprints within 3 bits of a new one, among billions, uses a trick from the Manku paper: split the 64 bits into blocks; if two fingerprints differ in at most 3 bits, at least one of 4 blocks (by the pigeonhole principle) is identical in both, so keep several tables sorted by different blocks and only compare candidates that match exactly on one block.

An alternative is **MinHash**, which estimates the **Jaccard similarity** (the size of the intersection of two sets of shingles divided by the size of their union) and is often combined with locality-sensitive hashing for large-scale search. SimHash fingerprints are smaller (one 64-bit word per page), which suits a crawler that must keep one per page.

### A runnable deduplication toolkit

The program below normalises URLs, measures a Bloom filter's false-positive rate at three sizes against the formula, and computes small 32-bit SimHash fingerprints (64 bits is the production choice; 32 keeps the demo readable).

```js title="dedup.js"
// URL normalisation, a Bloom filter for "seen" URLs, and SimHash for near-duplicate pages.

// 1. Normalise so that trivially different spellings of one URL become one string.
function normalize(raw) {
  const u = new URL(raw);   // lower-cases scheme and host, resolves dots, drops default ports
  u.hash = "";             // fragments never reach the server
  const drop = new Set(["utm_source", "utm_medium", "utm_campaign", "sessionid"]);
  const kept = [...u.searchParams]
    .filter(([k]) => !drop.has(k))
    .sort(([a], [b]) => a.localeCompare(b));     // parameter order rarely matters
  u.search = new URLSearchParams(kept).toString();
  return u.toString();
}
for (const raw of [
  "HTTPS://News.Example:443/a/./b/../story?utm_source=x&id=7#comments",
  "https://news.example/a/story?id=7",
  "https://news.example/a/story?b=2&a=1",
]) console.log(normalize(raw));

// 2. Bloom filter: k bit positions per item from two 32-bit FNV-1a hashes (double hashing).
function fnv1a(str, seed) {
  let h = 0x811c9dc5 ^ seed;
  for (let i = 0; i < str.length; i++) { h ^= str.charCodeAt(i); h = Math.imul(h, 0x01000193); }
  return h >>> 0;
}
class Bloom {
  constructor(m, k) { this.m = m; this.k = k; this.bits = new Uint8Array(Math.ceil(m / 8)); }
  *positions(s) {
    const h1 = fnv1a(s, 0), h2 = fnv1a(s, 0x9e3779b9) | 1;
    for (let i = 0; i < this.k; i++) yield (h1 + Math.imul(i, h2) >>> 0) % this.m;
  }
  add(s) { for (const p of this.positions(s)) this.bits[p >> 3] |= 1 << (p & 7); }
  has(s) { for (const p of this.positions(s)) if (!(this.bits[p >> 3] & (1 << (p & 7)))) return false; return true; }
}
const n = 10000;
for (const bitsPerItem of [5, 10, 15]) {
  const m = n * bitsPerItem;
  const k = Math.max(1, Math.round((m / n) * Math.LN2));
  const bf = new Bloom(m, k);
  for (let i = 0; i < n; i++) bf.add(`https://site${i % 97}.example/page/${i}`);
  let fp = 0;
  for (let i = 0; i < n; i++) if (bf.has(`https://site${i % 97}.example/other/${i}`)) fp++;
  const theory = (1 - Math.exp((-k * n) / m)) ** k;
  console.log(`bits/item=${bitsPerItem} k=${k}  measured FP ${(100 * fp / n).toFixed(2)}%` +
    `  theory ${(100 * theory).toFixed(2)}%  memory ${m / 8 / 1024 | 0} KiB`);
}

// 3. SimHash: similar texts get fingerprints that differ in few bits.
function simhash(text) {
  const words = text.toLowerCase().match(/[a-z0-9]+/g);
  const v = new Array(32).fill(0);
  for (let i = 0; i + 2 < words.length; i++) {     // 3-word shingles as features
    const h = fnv1a(words.slice(i, i + 3).join(" "), 0);
    for (let b = 0; b < 32; b++) v[b] += (h >>> b) & 1 ? 1 : -1;
  }
  return v.reduce((acc, x, b) => (x > 0 ? acc | (1 << b) : acc), 0) >>> 0;
}
const hamming = (a, b) => { let x = (a ^ b) >>> 0, c = 0; while (x) { x &= x - 1; c++; } return c; };
const base = "the city council approved the new bike lane plan on tuesday after a long debate " +
  "about parking spaces, bus routes and safety near the two primary schools on main street";
const docs = {
  copy: base,
  tweaked: base.replace("tuesday", "monday") + " updated 10:42",
  other: "quarterly results beat expectations as cloud revenue grew while hardware sales " +
    "fell sharply in europe and the company raised its outlook for the rest of the year",
};
for (const [name, text] of Object.entries(docs)) {
  console.log(`${name.padEnd(7)} simhash ${simhash(text).toString(16).padStart(8, "0")}` +
    `  bits different from base: ${hamming(simhash(base), simhash(text))}`);
}
```

```output
https://news.example/a/story?id=7
https://news.example/a/story?id=7
https://news.example/a/story?a=1&b=2
bits/item=5 k=3  measured FP 6.95%  theory 9.18%  memory 6 KiB
bits/item=10 k=7  measured FP 0.66%  theory 0.82%  memory 12 KiB
bits/item=15 k=10  measured FP 0.06%  theory 0.07%  memory 18 KiB
copy    simhash 09794d28  bits different from base: 0
tweaked simhash 0dd90d38  bits different from base: 5
other   simhash 30c2972b  bits different from base: 17
```

Reading the output:

- The first two URLs normalise to the same string: the host and scheme case, the default port, the `./b/..` path, the tracking parameter and the fragment all disappear. The third shows parameters sorted.
- The **Bloom filter** at 10 bits per item with 7 hashes measures 0.66% false positives against a predicted 0.82%, close to the "about 1% at 9.6 bits" rule. Each extra 5 bits per item cuts the rate roughly tenfold. The measured rate sits slightly below theory here because the formula is an average over random hash behaviour; a different set of test strings gives slightly different numbers, but the same order of magnitude.
- **SimHash**: the identical copy differs in 0 bits; the copy with one word changed and a timestamp added differs in 5 of 32 bits; the unrelated article differs in 17, close to the 16 expected by chance. A threshold of a few bits separates the two cases. An exact checksum would have called the tweaked page entirely different.

### Crawler traps

A **crawler trap** is a set of URLs that never ends, whether by accident or on purpose. Common forms:

- **Calendars** with "next month" links, forever into the future.
- **Faceted navigation** on shops: every combination of filters and sort orders is a different URL for mostly the same products. Ten filters with a few values each produce millions of URLs.
- **Session IDs** in URLs, so every visit creates new addresses for every page.
- **Relative-link loops** that build ever-deeper paths (`/a/b/a/b/a/b/...`), often caused by a broken link on a misconfigured server.
- **Deliberate traps** that generate unlimited pages to waste crawler resources or detect bots.

No single rule catches them all, so crawlers layer cheap limits: a maximum URL length (a few thousand characters), a maximum path depth, a maximum number of pages per host per cycle (adjusted by the host's importance), detection of repeating path segments, a cap on query-parameter combinations per path, and near-duplicate content detection (trap pages often look alike). The per-host budget is the safety net: whatever the trap, it can only consume that host's share.

```quiz
Q: A crawler's Bloom filter for seen URLs is sized for 1 billion URLs at a 1% false-positive rate, but the crawl has grown to 3 billion URLs in it. What happens?
- [ ] Lookups become three times slower
- [ ] The filter starts returning false negatives, so URLs are fetched twice
- [x] More bits are set, the false-positive rate rises far above 1%, and a growing share of genuinely new URLs are wrongly treated as seen and never crawled
- [ ] Nothing changes; Bloom filters resize automatically
> A Bloom filter never returns false negatives, so duplicates do not slip through; instead its error grows in the other direction. With k = 7 and three times the items, the formula gives (1 - e^(-21/9.6))^7, about 44% false positives: over two in five new URLs would be silently dropped. Lookup time depends on k, not on the number of items, and standard Bloom filters cannot be resized; they are rebuilt, or scalable variants add new filters as they fill.
```

## Distributed fetchers, retry and storage {#d10-crawler-failure-scale}

A crawler at this scale is a **fleet**: dozens to thousands of machines running fetchers, parsers, frontier shards and storage writers. This section covers how work is divided among them, what the fetchers must defend against, how failed fetches are retried, how storage is written, and what happens when parts of the fleet fail.

### Partition by host

The single most useful design decision is to **assign each host to exactly one frontier and fetcher node**. Politeness then becomes local: the node that owns `news.example` knows when it last contacted it and needs no coordination with other nodes. The robots.txt cache, DNS cache and connection pool for that host also live on one node, where they are reused.

Assignment uses **consistent hashing** on the host name (or registered domain) ([[d4-consistent-hashing]]). When a link extractor on any node finds a URL, it hashes the URL's host and forwards the URL to the owning node, in batches. Plain `hash(host) mod N` would also spread hosts, but changing `N` (adding or losing a node) reassigns most hosts and their in-memory politeness state; consistent hashing moves only the hosts of the node that changed.

```js title="fleet.js"
// Two mechanisms that keep a distributed crawler running when parts of it fail:
// (1) hosts are assigned to fetcher nodes with consistent hashing, so losing a node
//     moves only that node's hosts; (2) failed fetches are retried by error class.

function fnv1a(str) {
  let h = 0x811c9dc5;
  for (let i = 0; i < str.length; i++) { h ^= str.charCodeAt(i); h = Math.imul(h, 0x01000193); }
  h ^= h >>> 16; h = Math.imul(h, 0x85ebca6b); h ^= h >>> 13;   // extra mixing for spread
  return h >>> 0;
}
function ring(nodes, vnodes = 100) {
  const points = [];
  for (const n of nodes) for (let v = 0; v < vnodes; v++) points.push([fnv1a(`${n}#${v}`), n]);
  return points.sort((a, b) => a[0] - b[0]);
}
function owner(points, key) {
  const h = fnv1a(key);
  for (const [p, n] of points) if (p >= h) return n;
  return points[0][1];
}
const hosts = Array.from({ length: 10000 }, (_, i) => `site${i}.example`);
const nodes = ["fetch-a", "fetch-b", "fetch-c", "fetch-d"];
const before = ring(nodes), after = ring(nodes.filter((n) => n !== "fetch-c"));
let moved = 0, modMoved = 0;
const load = {};
for (const h of hosts) {
  const o1 = owner(before, h), o2 = owner(after, h);
  load[o1] = (load[o1] ?? 0) + 1;
  if (o1 !== o2) moved++;
  if (fnv1a(h) % 4 !== fnv1a(h) % 3) modMoved++;
}
console.log("hosts per node:", JSON.stringify(load));
console.log(`fetch-c fails: consistent hashing moves ${moved} hosts (${(100 * moved / hosts.length).toFixed(1)}%),` +
  ` hash mod N would move ${modMoved} (${(100 * modMoved / hosts.length).toFixed(1)}%)`);

// Retry policy by outcome class. Times are minutes on a virtual clock.
const policy = (status, attempt) => {
  if (status === 200) return { action: "store" };
  if (status === 301) return { action: "follow redirect (new URL enters frontier)" };
  if (status === 404 || status === 410) return { action: "mark gone, recheck in 30 days" };
  if (status === 429) return { action: "retry", after: 60, note: "slow the whole host down" };
  if (attempt >= 3) return { action: "park in dead-letter table" };
  return { action: "retry", after: 5 * 2 ** (attempt - 1) };      // 5, 10, 20 minutes
};
const scripted = {
  "https://a.example/ok": [200],
  "https://b.example/flaky": [503, "timeout", 200],
  "https://c.example/down": [503, 503, 503],
  "https://d.example/old": [404],
  "https://e.example/busy": [429, 200],
};
for (const [url, outcomes] of Object.entries(scripted)) {
  let t = 0, line = [];
  for (let attempt = 1; attempt <= outcomes.length; attempt++) {
    const r = policy(outcomes[attempt - 1], attempt);
    line.push(`t=${t}m ${outcomes[attempt - 1]} -> ${r.action}${r.after ? ` in ${r.after}m` : ""}${r.note ? ` (${r.note})` : ""}`);
    if (r.action !== "retry") break;
    t += r.after;
  }
  console.log(url.padEnd(24), line.join("; "));
}
```

```output
hosts per node: {"fetch-d":2826,"fetch-c":2584,"fetch-a":2205,"fetch-b":2385}
fetch-c fails: consistent hashing moves 2584 hosts (25.8%), hash mod N would move 7529 (75.3%)
https://a.example/ok     t=0m 200 -> store
https://b.example/flaky  t=0m 503 -> retry in 5m; t=5m timeout -> retry in 10m; t=15m 200 -> store
https://c.example/down   t=0m 503 -> retry in 5m; t=5m 503 -> retry in 10m; t=15m 503 -> park in dead-letter table
https://d.example/old    t=0m 404 -> mark gone, recheck in 30 days
https://e.example/busy   t=0m 429 -> retry in 60m (slow the whole host down); t=60m 200 -> store
```

Reading the output:

- With 100 virtual nodes per machine, the 10,000 hosts are spread across four nodes within about 15% of the mean (2,205 to 2,826). More virtual nodes would even this out further; real systems also weigh hosts by how much work they bring, since one large host can need far more fetches than a thousand small ones.
- When `fetch-c` fails, exactly its 2,584 hosts (25.8%) move, all of them to the surviving nodes; every other host keeps its owner and its politeness state. With `mod N`, about three quarters of all hosts would change owner, so every node would lose and rebuild most of its per-host state at once.
- The retry policy treats outcome classes differently, which is the subject of the next subsection.

### Inside a fetcher

A fetcher node is an asynchronous HTTP client running thousands of concurrent requests. The defences that matter:

- **Timeouts on every phase**: DNS lookup, connect, TLS handshake, time to first byte, and total download. A server that accepts a connection and then sends one byte a minute (deliberately or not) must not hold a slot forever ([[d7-timeouts-deadlines]]).
- **A maximum body size** (a few megabytes for HTML). Truncate or abandon larger responses; a misconfigured server can stream an endless response.
- **Content-type checks** before downloading the body, so a crawler meant for HTML does not download a 2 GB video.
- **Redirect limits**: follow a small number (five is common) and treat each redirect target as a URL that must pass the seen set and robots checks, because the redirect may go to another host with its own rules.
- **DNS caching.** Resolving a host name for every fetch adds latency and hammers resolvers; the Mercator authors reported DNS as a major bottleneck in early crawlers. Fetcher nodes run a local caching resolver (respecting record TTLs) and resolve host names ahead of time for queued hosts.
- **Connection reuse.** Several URLs from one host, fetched seconds apart, can reuse one HTTP/1.1 keep-alive or HTTP/2 connection, saving the TCP and TLS set-up.
- **Safe parsing.** HTML parsers must tolerate any malformed input without crashing the process; run parsing in separate worker processes so a pathological page kills only that worker.

### Retry by error class

Not every failure deserves a retry, and retrying the wrong ones is how a crawler becomes impolite. The simulation's policy shows the classes:

| Outcome | Meaning | Action |
|---|---|---|
| `200` | Success | Store, parse, schedule recrawl |
| `304` | Unchanged since last fetch | Update `last_fetch_at`; lengthen recrawl interval |
| `301`, `308` | Moved permanently | Record the mapping; add the target as a new URL |
| `302`, `307` | Moved temporarily | Follow, but keep crawling the original URL |
| `404`, `410` | Gone | Mark gone; recheck rarely (pages do come back) |
| `429`, `503` with `Retry-After` | Site asks for less traffic | Slow the **whole host**; retry after the stated time |
| other `5xx`, timeout, connection reset | Transient failure | Retry with exponential backoff and jitter, a few times |
| DNS name does not exist | Domain gone | Mark the host dead for a while; drop its queue |
| Repeated failure after retries | Persistent problem | Park in a dead-letter table for later inspection |

**Exponential backoff** (5, 10, 20 minutes in the simulation) gives a struggling server time to recover; adding random **jitter** stops thousands of retries scheduled for the same moment from arriving together ([[d7-retry-strategies]]). Retries are scheduled through the frontier itself, as a URL with a `not_before` time, so they still obey politeness. A host whose error rate climbs gets its delay increased automatically, which is the crawler's version of a circuit breaker ([[d7-circuit-breakers]]).

### Storage

Fetched pages are written in **large append-only files** (WARC or a similar container), compressed per record so one page can be read without decompressing the whole file. Each fetcher writes its own files, closes them at a size limit (say 1 GB) or a time limit, and uploads them to object storage ([[d5-object-storage]]). The `blob_ref` is `(file, offset, length)`. Writing is **idempotent by design**: a file is uploaded under a unique name only once it is complete, and a crash before upload loses only the pages in that unfinished file, which are refetched because their `url_state` was never marked `fetched`.

URL state lives in a **wide-column or key-value store** sharded by URL fingerprint ([[d5-wide-column]]): billions of rows, point reads and writes, no joins. Host policy is small (one row per host, tens of millions of hosts) and is cached on the node that owns each host.

A large crawler may also be **geographically distributed**: fetchers in several regions, each crawling hosts that are network-close to it, which cuts latency and cross-region bandwidth. The host-to-region assignment is just another level of partitioning.

### When parts of the fleet fail

**A fetcher node crashes.** Its hosts are reassigned by the ring to the survivors. The in-flight fetches are lost; because `url_state` was not yet updated to `fetched`, those URLs are still pending and are fetched again by the new owner. Politeness state for those hosts is lost too, so the new owner starts each with a conservative delay. The new owner rebuilds the hosts' queues from the frontier's persistent store. Lease-based ownership (a node owns its hosts only while it renews a lease in a coordination service) stops a node that was only slow, not dead, from also fetching those hosts after they moved ([[d6-heartbeats-leases]]).

**The frontier store is unavailable.** Fetchers keep working through their in-memory buffers for minutes; new links are buffered locally (bounded) or dropped and rediscovered later. Crawling slows but data is not corrupted. The frontier's persistent part is replicated, and it is checkpointed so a full restart resumes from the last checkpoint, not from the seeds.

**DNS resolvers fail or slow down.** With local caches, hosts already resolved keep working. Fetchers stop taking hosts whose resolution has expired, rather than letting thousands of fetches wait on DNS timeouts.

**Object storage writes fail.** Fetchers keep files on local disk and retry the upload; if local disk fills, they stop fetching (backpressure, [[d7-backpressure]]) rather than discarding pages they have downloaded.

**A site starts failing or rate-limiting.** The host's error rate rises, its delay increases, and its queue drains slowly. The rest of the crawl is unaffected because work is spread across hosts.

**The crawler is misbehaving** (a bug sends too many requests to one host, or crawls a disallowed path). This is the worst failure, because the harm is outside the system. Defences: a global per-host rate limiter checked before every fetch, independent of the scheduler; a kill switch per host and per domain operated from the control API; monitoring of requests per host with alerts; and a published contact address so site owners can report problems.

```quiz
Q: The fleet uses `hash(host) mod N` to assign hosts to 40 fetcher nodes. One node dies and N becomes 39. Why is this worse than consistent hashing for a crawler specifically?
- [ ] mod N cannot spread hosts evenly
- [ ] The dead node's URLs are lost permanently
- [x] Almost every host changes owner, so nearly all per-host politeness timers, robots caches and connections are lost at once, and new owners must restart every host conservatively or risk bursts
- [ ] It makes Bloom filter lookups fail
> With mod N, a host keeps its owner only if hash mod 40 equals hash mod 39, which is true for about 1 in 40 hosts, so nearly all hosts move. In a crawler, ownership carries state: when each host was last contacted, its robots rules, its open connections. Losing it everywhere means either a fleet-wide slowdown or impolite bursts. With consistent hashing only the dead node's hosts (about 1/40) move. mod N spreads evenly enough, URL state survives in the store either way, and Bloom filters are unrelated.
```

## Scaling and bottlenecks

| Stage | Design | What breaks next |
|---|---|---|
| 1. One machine | In-memory queue and seen set; threads per fetch | Memory for the frontier; impolite bursts; one crash loses everything |
| 2. Polite single node | Front and back queues; robots cache; frontier on disk; async fetches | One machine's connections and DNS throughput, around a few hundred pages a second |
| 3. Partitioned fleet | Hosts assigned by consistent hashing; sharded URL state; batched seen checks; WARC files in object storage | Seen-set lookups and frontier writes at 10,000+ links a second |
| 4. Efficient at scale | Bloom filters in front of exact stores; near-duplicate detection; adaptive recrawl; conditional GETs | Trap and spam sites wasting budget; freshness for millions of fast-changing pages |
| 5. Global | Regional fetchers near their hosts; separate fast crawl for news and sitemaps | Coordinating priorities and budgets across regions |

Specific bottlenecks:

- **Politeness, not hardware, caps per-host throughput.** Scaling comes from crawling more hosts in parallel; a crawl dominated by a few big sites will be slow whatever the fleet size, unless those sites allow higher rates.
- **The seen-set check** runs for every extracted link, ten times the fetch rate. Batch lookups per shard, filter locally with Bloom filters, and drop obviously bad links (wrong scheme, too long) before the check.
- **DNS** becomes a bottleneck early; cache and prefetch.
- **Frontier writes** grow with discovery. Store the frontier as append-only per-host files and accept that most discovered URLs will wait a long time.
- **Parsing and rendering CPU.** Plain HTML parsing is cheap. Rendering JavaScript in a headless browser costs one to two orders of magnitude more per page, so render only sites whose content needs it, in a separate, smaller queue.

## Failure handling

The failure walkthroughs in the deep dive covered fetcher crashes, frontier and storage outages, DNS problems and misbehaving sites. Two more that interviewers ask about:

**The whole crawler restarts** (a bad deployment). `url_state` and the persisted frontier survive. On start, nodes take ownership of their host ranges, rebuild in-memory queue heads from the persisted frontier, and begin with conservative politeness delays. Pages in WARC files that were not completed are refetched. Nothing restarts from the seeds.

**A downstream consumer (the indexer) is down for a day.** Fetch events accumulate in the log, which retains them for days ([[d5-retention]]); pages are in object storage. When the indexer returns, it reads from its last committed offset and catches up. The crawler is not affected, which is the point of the log in between.

## Trade-offs

| Decision | Option A | Option B | Choose A when | Choose B when |
|---|---|---|---|---|
| Crawl order | Breadth-first | Priority (importance, freshness) | Small or single-site crawl | Any large crawl with more URLs than budget |
| Seen-URL set | Exact, sharded fingerprints | Bloom filter | Completeness matters; you need per-URL state anyway | Memory is tight; losing a small share of new URLs is acceptable |
| Content dedup | Exact checksum | SimHash near-duplicates | Cheap first pass; archives that must keep every variant | Search and datasets where near copies waste budget |
| Host assignment | Consistent hashing | Central scheduler handing out URLs | Large fleets; politeness local to a node | Small crawls; global priority must be exact |
| Politeness delay | Fixed per host | Adaptive (response time, errors) | Simple, predictable | Mixed sites; protect slow servers automatically |
| Page storage | Large WARC-style files | One object per page | Billions of pages; cost and throughput | Small crawls; simplicity of per-page access |
| Rendering | Raw HTML only | Headless browser for some sites | Most of the web; cost | Sites whose content appears only after JavaScript runs |

On the module's axes: per-host partitioning gives low coordination cost and simple failure recovery at the price of uneven load for huge hosts; Bloom filters trade a small, permanent loss of coverage (a consistency cost) for memory; adaptive politeness lowers throughput on slow sites to protect them; and a log between crawler and consumers trades some latency for independent failure.

## A 45-minute interview walkthrough

**Minutes 0-5: requirements.** Ask: what is the crawl for (search index, archive, dataset)? HTML only, or images and rendered pages? How many pages, how fresh? Must robots.txt be obeyed (yes)? State the non-functional ones: politeness first, then scale, robustness against bad sites and traps, freshness, recoverability.

**Minutes 5-10: estimates.** "A billion pages a month is about 400 a second, 800 at peak. At 100 KB each, that's 300 to 600 megabits a second, not a problem. Little's law with 1.5-second fetches means about 1,200 open connections, so asynchronous fetchers. 25 TB compressed per month goes to object storage. Forty links per page means 15,000 seen-set checks a second, which is the hot path, and the seen set for 10 billion URLs is 80 GB exact or 12 GB as a 1% Bloom filter."

**Minutes 10-15: API and data model.** Control API for seeds and host policy; fetch events as the output contract. `url_state` keyed by URL fingerprint in a wide-column store; `host_policy` per host; pages in WARC files in object storage.

**Minutes 15-22: high-level design.** Draw the loop: frontier, fetchers with DNS cache, page store, parser, content dedup, URL normaliser and filters, seen check, back to the frontier, with an event log to consumers. Walk one URL through it.

**Minutes 22-40: deep dives.** Frontier (why one queue fails, front and back queues, the ready heap, robots.txt rules, priority signals, recrawl with conditional GETs). Deduplication (normalisation, exact versus Bloom seen set with sizing and what a false positive costs, checksums and SimHash, traps). Fleet (partition by host with consistent hashing, fetcher defences, retry by error class, storage). Follow the interviewer's lead on which to go deepest.

**Minutes 40-45: failures and wrap-up.** Node crash and lease-based reassignment, frontier store outage, DNS, misbehaving crawler kill switch. Close with what you would build next: JavaScript rendering for selected sites, a focused news crawler, spam and quality scoring.

Mid-level candidates should produce the loop, per-host politeness, robots.txt and URL dedup. Senior candidates are expected to explain the two-level frontier, quantify the seen set and the Bloom filter's cost in lost pages, handle near-duplicates and traps, partition by host, and talk through failures and politeness incidents.

## Common mistakes

- **No per-host limit.** Unlimited parallel fetching from a global queue overloads sites. Politeness must be structural, not a comment.
- **Treating robots.txt as optional or fetching it per request.** Cache it per host for up to a day, apply it before fetching, and treat a 5xx on robots.txt as "fetch nothing for now".
- **Forgetting normalisation**, so `?utm_source=` variants and fragments create millions of duplicates; or over-normalising, by assuming `http` equals `https` or `www` equals the bare domain.
- **Using a Bloom filter without saying what a false positive costs.** In a crawler it means a page that is never fetched.
- **Ignoring traps.** Calendars and faceted navigation eat whole budgets; per-host page caps are the safety net.
- **Retrying everything the same way.** 404s should not be retried soon; 429 and 503 mean slow the host, not hammer it with retries.
- **Storing pages in a relational database** or as billions of tiny objects. Batch into large files in object storage.
- **Coupling the indexer to the crawler** so a slow indexer stalls fetching. Put a log between them.

## Interview perspective

**"How do you make sure you don't overload a website?"** One host per back queue, a ready heap of next-allowed times, a delay that grows with response time and errors, `Retry-After` respected, one owner node per host so the limit is local, and a global per-host limiter as a safety net.

**"How do you avoid crawling the same page twice?"** Normalise URLs, check a sharded seen set (exact fingerprints, or a Bloom filter with a stated false-positive cost), and detect duplicate content with checksums and near-duplicates with SimHash so copies under different URLs are not processed again.

**"How do you prioritise?"** Front queues by priority, with scores from link-based importance, depth, change rate and purpose; a budget split between new URLs and recrawls; per-host caps for fairness.

**"How do you handle a node failing?"** Hosts reassigned via consistent hashing and leases; unfinished URLs remain pending in `url_state`; conservative restart of politeness; WARC files only published when complete.

**"How do you keep the index fresh?"** Recrawl intervals adapted to observed change rates, conditional GETs, sitemaps with `lastmod`, and a separate fast lane for news-like sources.

**Follow-ups interviewers push on:** JavaScript-rendered pages (a separate rendering queue with headless browsers, much more expensive); crawling the same site from many regions; detecting spam and low-quality sites; handling `<link rel="canonical">`; respecting `noindex` and `nofollow` (they are page-level directives, not robots.txt rules: a page must be fetched to see them); deep web content behind forms (usually out of scope); and legal and ethical constraints (terms of service, personal data, opt-out signals for AI training such as dedicated user-agent groups in robots.txt).

> [!INTERVIEW] What a strong answer sounds like
> "Throughput in a crawler comes from breadth, not depth: I can only touch each host every few seconds, so I need hundreds of thousands of hosts in flight. That drives the frontier design, with per-host back queues and a heap of next-allowed times, and it drives partitioning: each host belongs to one node, so politeness needs no coordination. The hot path is the seen check at ten times the fetch rate, so I'd batch it per shard and put a Bloom filter in front, accepting that a 1% false positive means 1% of new pages are never fetched."

## Practice

### Easy: Bloom filter sizing

A focused crawler expects 200 million URLs and wants at most 0.1% false positives in its seen-URL Bloom filter. How much memory does the filter need, and how many hash functions? How does that compare with storing 8-byte fingerprints?

> [!HINT] Approach and solution
> Use `m = -n ln(p) / (ln 2)²`. ln(0.001) is about -6.91 and (ln 2)² is about 0.480, so m ≈ 200M × 6.91 / 0.480 ≈ 2.88 billion bits, which is about 360 MB (14.4 bits per URL). The best k is (m/n) ln 2 ≈ 14.4 × 0.693 ≈ 10 hash functions. Exact 8-byte fingerprints need 200M × 8 = 1.6 GB, about 4.4 times as much. Both fit on one machine, so at this size the exact set is a reasonable choice if losing 1 in 1,000 new URLs matters.

### Medium: a site with 50 million pages

A partner site has 50 million product pages and allows at most 2 requests per second. Your crawl cycle is 30 days. Can you crawl it fully each cycle? If not, what do you do?

> [!HINT] Approach and solution
> 2 requests per second × 86,400 s × 30 days = 5.18 million fetches per cycle, about a tenth of the site. A full crawl each cycle is impossible within the agreed rate. Options: ask for the site's sitemaps with `lastmod` and fetch only pages that changed; use conditional GETs so unchanged pages cost a `304` (still a request, but cheap for both sides); prioritise pages by traffic or inbound links so the important tenth is always fresh and the rest rotates over ten cycles; detect and skip faceted-navigation duplicates (often most of such a site's URLs); and if the partnership allows, ask for a data feed instead of crawling. Raising the rate without permission is not an option.

### Hard: news freshness within 10 minutes

The product team wants new articles from 50,000 news sites indexed within 10 minutes of publication, on top of the general crawl. Design the addition.

> [!HINT] Approach and solution
> Polling every article is impossible; poll the places where new articles appear. For each site, identify its feeds (RSS or Atom), news sitemaps and front or section pages. A separate, high-priority "fresh" frontier polls those every few minutes: 50,000 sites × say 3 feed URLs ÷ 300 s = 500 requests a second, so it is a real but bounded load, made cheap with conditional GETs (most polls return `304`). Adapt poll intervals per feed to how often it actually changes, down to a floor that respects politeness. New article URLs found there go straight to the fast lane, skipping the general frontier's backlog, but still through the same seen set and the same per-host politeness limiter (shared with the general crawl, so the two crawls together stay within each site's limit). Fetch events from the fast lane go to a separate topic the indexer consumes with priority. Measure end to end: publication time (from the feed or page metadata) to indexed time, as a percentile.

## Quick revision {#quick-revision}

- Loop: seeds → frontier → fetch → store → parse → content dedup → normalise and filter → seen check → frontier. Consumers read fetch events from a log.
- Estimates (1B pages/month, 100 KB, 4:1 compression, 40 links, 1.5 s fetch): ~400 fetches/s avg, ~800 peak; ~300-600 Mbit/s; ~1,200 open connections (Little's law); 25 TB/month compressed; 15k links/s checked, ~4k new; seen set 80 GB exact vs 12 GB Bloom at 1%.
- Frontier: front queues for priority, back queues one host each, ready heap of next-allowed times, biased refill; about 3 back queues per worker thread; mostly on disk.
- Politeness: one connection per host, delay fixed or proportional to fetch time, back off on 429/503 and errors, identify the bot; limits per host, IP and domain.
- robots.txt (RFC 9309): cache ≤ 24 h; 4xx → no rules; 5xx/unreachable → fetch nothing; longest match wins, Allow wins ties; parse ≥ 500 KiB; Crawl-delay is a non-standard extension; advisory, not security.
- Recrawl: adaptive intervals from change history; conditional GETs (ETag, If-Modified-Since → 304); sitemaps with lastmod.
- Dedup: normalise (RFC 3986 plus tracking params; not http=https or www=apex without evidence); exact fingerprint set vs Bloom filter (m = -n ln p / (ln 2)², ~9.6 bits/item at 1%, k ≈ 7; false positive = page never crawled; no deletes); checksum for exact copies; SimHash 64-bit, ≤ 3 bits apart = near-duplicate; MinHash for Jaccard.
- Traps: calendars, facets, session IDs, path loops; caps on URL length, depth, pages per host; repeated segments.
- Fleet: hosts owned by one node via consistent hashing with leases; async fetchers with phase timeouts, body limits, redirect limits, DNS cache, keep-alive; retry by class with backoff and jitter; dead-letter table; WARC files in object storage; URL state in a wide-column store.

## Key takeaways {#key-takeaways}

- A crawler is a self-feeding loop, and its hard problems are scheduling and bookkeeping rather than raw throughput.
- Politeness is a hard constraint that shapes the whole design: per-host back queues, a ready heap and host ownership by one node turn it into local, structural rules.
- Throughput comes from crawling many hosts at once; no amount of hardware makes one host faster to crawl.
- Deduplicate at three levels: normalised URLs, exact content and near-duplicate content. A Bloom filter saves memory, but every false positive is a page that will never be fetched.
- Expect the web to be hostile: timeouts on every phase, size and redirect limits, trap detection and per-host budgets keep bad sites from hurting the crawl.
- Partition by host, persist URL state and the frontier, publish storage files only when complete, and put a log between the crawler and its consumers, so any part can fail and recover without losing the crawl.
