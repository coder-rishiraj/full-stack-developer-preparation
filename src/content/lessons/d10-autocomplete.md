---
summary: Search autocomplete suggests completions while a person is still typing, so every keystroke becomes a lookup that must return ranked, safe, fresh suggestions in a few tens of milliseconds. This lesson designs a Google-style typeahead service end to end, then goes deep on the trie and top-k prefix index, on ranking with freshness and personalization, and on caching, sharding and hot prefixes, ending with a 45-minute interview walkthrough.
difficulty: advanced
minutes: 110
objectives:
  - Turn typeahead requirements into request rate, edge-cache, index-size and log-volume estimates with every assumption stated
  - Explain why a prefix trie with precomputed top-k lists answers a prefix in time proportional to its length, and how the index is built offline and swapped atomically
  - Design a ranking that blends decayed popularity, a trending boost and a personal layer without breaking caching or leaking one user's searches to another
  - Choose between replicating the whole index, sharding by prefix range and sharding by prefix hash, and protect the system from hot prefixes with layered caches
  - Walk through index-build, shard, cache and personalization failures and present the whole design in a 45-minute interview
---

## Introduction

**Search autocomplete** (also called **typeahead**) is the list of suggestions that drops down under a search box while you type. Type `wea` and it offers `weather`, `weather tomorrow`, `weather radar`. It looks like a small feature, but it is one of the most latency-sensitive services a search product runs: it is called on almost every keystroke, by every user, and a suggestion that arrives after the next keystroke is useless.

An analogy: autocomplete is like a librarian who has memorised, for every possible beginning of a question, the ten questions people most often finish it with. The librarian does not search the shelves when you start speaking; the answers for "how do I" were prepared last night from the day's questions, and the librarian only has to recall the right card. The analogy shows the core idea, **precompute the answers offline and only look them up online**, and it shows where the work goes: into preparing the cards. Where it breaks: a real system also has to notice within minutes that a new question is suddenly popular, and add a few answers that are specific to the person asking, which a librarian with a fixed card set cannot do.

The design problem tests ideas that other problems use less: a data structure (the trie) chosen for a specific query shape, a strict split between an offline build path and an online read path, ranking that blends several signals, and caching under a very skewed load where a handful of short prefixes carry a large share of the traffic. This lesson follows the fixed structure of this module: requirements, estimates, API, data model, high-level design, three deep dives, scaling, failures, trade-offs and an interview walkthrough.

## Before you start

- **Tries**: a tree keyed by characters, where every path from the root spells a prefix. See [[a12-trie]] and the storage view in [[d5-trie-autocomplete]].
- **Top-k selection** with heaps, used when building the per-prefix lists. See [[a7-top-k]].
- **Caching layers and CDNs**: what can be cached where, and for how long. See [[d5-caching]], [[d5-cdn]] and [[d7-multi-layer-cache]].
- **Sharding and hot keys**: how data is split across machines and why skewed keys hurt. See [[d5-sharding]], [[d4-range-hash-partitioning]] and [[d5-hot-partitions]].
- **Batch versus stream processing** for building the index and spotting trends. See [[d5-batch-vs-stream]].
- **Estimation** from daily users to requests per second. See [[d8-dau-to-qps]] and [[d8-average-vs-peak]].

## Requirements

### Functional requirements

1. **Suggest completions for a prefix.** As the user types, return up to 10 suggested queries that start with what they have typed, best first.
2. **Rank by popularity**, using what people actually searched for, so common completions come first.
3. **Fresh trends.** A query that suddenly becomes popular (breaking news, a product launch) should appear within minutes to an hour, not at the next weekly rebuild.
4. **Personal suggestions.** A signed-in user's own recent searches that match the prefix may appear near the top.
5. **Locale and safety.** Suggestions depend on language and region, and offensive, dangerous or legally removed suggestions never appear; an operator can remove one within minutes.

Out of scope unless asked: the search results page itself, spelling correction of full queries, voice input, rich suggestions (images, entity cards). Typo-tolerant prefixes are discussed as an extension.

### Non-functional requirements

- **Very low latency.** People type a character every 100 to 300 milliseconds. Suggestions should be on screen within about 100 ms of a keystroke, which leaves the server a budget of roughly 10 to 30 ms at p99 once network time is subtracted.
- **High availability, graceful degradation.** If autocomplete fails the search box still works, so availability matters less than for search itself, but users notice. Prefer serving slightly stale suggestions to serving none.
- **Read-heavy and skewed.** Reads outnumber index updates by many orders of magnitude, and short prefixes are far more common than long ones.
- **Eventual freshness is fine.** Popularity counts can lag by minutes or hours; trending queries should lag by minutes.
- **Privacy.** One user's searches must never show up as another user's suggestion unless enough different people searched for the same thing.

## Scale estimates

Assume a large search engine: **500 million daily users**, each starting **10 searches** a day. Not every keystroke becomes a request: the client waits until typing pauses (**debouncing**) and skips requests for prefixes it already has, so assume **4 suggestion requests per search**. Peak traffic is **three times** the daily average. Browser and CDN caches answer **70%** of requests for anonymous, popular prefixes.

```js title="autocomplete-estimate.js"
// Back-of-the-envelope numbers for search autocomplete. Every assumption is a named constant.
const DAU = 500e6;                 // daily active users of the search box
const SEARCHES_PER_USER = 10;      // searches each user starts per day
const REQUESTS_PER_SEARCH = 4;     // suggestion calls per search after debouncing
const PEAK_FACTOR = 3;             // busiest minute versus the daily average
const EDGE_HIT_RATE = 0.7;         // share answered by browser or CDN caches
const RESPONSE_BYTES = 500;        // ten suggestions as compressed JSON
const UNIQUE_QUERIES = 100e6;      // distinct queries kept after dropping the rare tail
const PREFIX_NODES = 300e6;        // trie nodes after shared prefixes are merged
const TOP_K = 10;                  // suggestions stored at every node
const BYTES_PER_REF = 8;           // query id (4 B) + score (4 B)
const AVG_QUERY_BYTES = 25;        // stored once per distinct query
const LOG_BYTES = 200;             // one search-log record
const SECONDS = 86400;

const fmt = (n, unit) => (n >= 1e12 ? (n / 1e12).toFixed(1) + " T"
  : n >= 1e9 ? (n / 1e9).toFixed(1) + " G" : n >= 1e6 ? (n / 1e6).toFixed(1) + " M"
  : n >= 1e3 ? (n / 1e3).toFixed(1) + " k" : n.toFixed(0) + " ") + unit;

const searches = DAU * SEARCHES_PER_USER;
const avgQps = (searches * REQUESTS_PER_SEARCH) / SECONDS;
const peakQps = avgQps * PEAK_FACTOR;
console.log("searches/day:   ", fmt(searches, ""));
console.log("suggest calls:   avg", fmt(avgQps, "/s"), "  peak", fmt(peakQps, "/s"));
console.log("origin load:     peak", fmt(peakQps * (1 - EDGE_HIT_RATE), "/s"),
  "after", EDGE_HIT_RATE * 100 + "% edge hits");
console.log("egress:          peak", fmt(peakQps * RESPONSE_BYTES, "B/s"));
const topK = PREFIX_NODES * TOP_K * BYTES_PER_REF;
const strings = UNIQUE_QUERIES * AVG_QUERY_BYTES;
console.log("index:           top-k lists", fmt(topK, "B"), "+ query strings",
  fmt(strings, "B"), "=", fmt(topK + strings, "B"));
console.log("search logs:     per day", fmt(searches * LOG_BYTES, "B"));
```

```output
searches/day:    5.0 G
suggest calls:   avg 231.5 k/s   peak 694.4 k/s
origin load:     peak 208.3 k/s after 70% edge hits
egress:          peak 347.2 MB/s
index:           top-k lists 24.0 GB + query strings 2.5 GB = 26.5 GB
search logs:     per day 1.0 TB
```

What each line tells you:

- **Searches and calls.** Five billion searches a day become about 230,000 suggestion calls a second on average and about 700,000 at peak. Without debouncing, a 20-character query would send 20 requests instead of 4, five times the load.
- **Origin load.** After edge caches absorb 70%, about 200,000 requests a second reach the suggestion servers at peak. If one server answers 20,000 in-memory lookups a second with headroom, that is about 10 servers per region; a real fleet is larger to spread across zones and regions, but the compute is modest. The hard parts are latency, freshness and skew, not raw throughput.
- **Egress.** 350 MB/s of responses at peak, most of it served by the CDN.
- **Index.** If 100 million distinct queries (the long tail of queries seen only once or twice is dropped) create about 300 million trie nodes, and every node stores 10 references of 8 bytes, the top-k lists take about 24 GB and the query strings 2.5 GB. The trie's child pointers add more, often as much again, depending on the encoding. Tens of gigabytes fit in the memory of one large server, which is the most important number here: **the whole index can be replicated to every server**, so sharding is optional at this size.
- **Logs.** A terabyte of search logs a day feeds the offline build.

> [!NOTE] Correcting a common estimate
> A figure sometimes quoted for this problem is "500 million daily users at 10 searches each gives about 50 million requests per second". Five billion searches a day is about 58,000 searches a second; even counting every keystroke of a 20-character query it is about 1.2 million requests a second on average. Always divide by 86,400 before multiplying by peak factors.

## API

```http title="autocomplete-api.http"
# Anonymous suggestions: identical for everyone with the same prefix and locale, so cacheable.
GET /v1/suggest?q=wea&locale=en-US&limit=10
200 OK
Cache-Control: public, max-age=300
{ "q": "wea", "index_version": "2026-12-18T06", "suggestions": [
    { "text": "weather", "kind": "popular" },
    { "text": "weather tomorrow", "kind": "popular" },
    { "text": "weather radar", "kind": "trending" } ] }

# Personal layer for a signed-in user: small, never cached by shared caches.
GET /v1/suggest/personal?q=wea&limit=3          (Authorization: Bearer ...)
200 OK
Cache-Control: private, no-store
{ "suggestions": [ { "text": "weather in lisbon", "kind": "recent" } ] }

# Remove one of my own past searches from my suggestions.
DELETE /v1/history/queries/{query_hash}

# Operator: block a suggestion everywhere within minutes.
POST /internal/v1/blocklist   { "pattern": "...", "match": "exact", "reason": "legal" }
```

Design notes: the prefix travels in the query string because the request is a cacheable `GET`, and the cache key is the full URL, so `locale` and `limit` must be part of it. Splitting the **anonymous** and **personal** responses is the key decision: the anonymous part is the same for millions of people and can sit in the CDN, while the personal part is tiny, depends on who is asking and must be marked `private`. Many products merge both on the server in one call instead; then the merged response cannot be cached in shared caches, which costs edge hit rate for signed-in users. The `index_version` lets clients and logs tell which build produced a suggestion, which matters when a bad suggestion has to be traced.

## Data model

```sql title="offline and online data (shown as SQL for readability)"
-- Raw input: one row per search, written by the search front end. Object storage, partitioned by hour.
-- search_log(ts, user_id_hash, locale, raw_query, normalized_query, clicked)

-- Aggregated by the batch job: how often each normalized query was searched, per locale and day.
CREATE TABLE query_counts (
  locale            TEXT,
  normalized_query  TEXT,
  day               DATE,
  searches          BIGINT,
  distinct_users    BIGINT,      -- used for the privacy threshold
  PRIMARY KEY (locale, normalized_query, day)
);

-- The serving index, rebuilt as an immutable snapshot. Logically: prefix -> ranked top-k.
-- prefix_index(locale, prefix, version) -> [ (query_id, score), ... up to k ]
-- query_text(query_id) -> "weather tomorrow"

-- Trending overlay, updated every minute by the stream processor.
-- trending(locale, prefix) -> [ (query_id, boost, expires_at) ]

-- Personal layer: a short list per user, newest first, in a key-value store.
-- recent_queries(user_id) -> [ (normalized_query, ts), ... up to 50 ]

-- Safety: patterns that must never be suggested, applied at build time and at serve time.
CREATE TABLE blocklist (pattern TEXT, match_kind TEXT, locale TEXT, reason TEXT, added_at TIMESTAMP);
```

Why this shape:

- **Counts are aggregated per day**, so the build can apply any time decay it wants (last 7 days weighted more than last 30) without rereading raw logs.
- **`distinct_users` gates privacy.** A query enters the global index only if many different users searched it (for example at least 50), so a person's unique search such as a home address never becomes anyone else's suggestion.
- **The serving index is immutable and versioned.** Each build writes a new snapshot; servers load it beside the old one and switch atomically. Rolling back a bad build is switching back.
- **Trending and personal data live outside the main index** because they change every minute, while the index changes hourly or daily. They are merged at request time.

## High-level design

```mermaid title="Autocomplete: offline build path and online read path"
flowchart LR
  U[Browser or app] --> CDN[CDN edge cache]
  CDN -->|miss| API[Suggest servers]
  API --> IDX[("In-memory prefix index")]
  API --> TR[("Trending overlay")]
  API --> PR[("Recent queries per user")]
  API --> BL[("Blocklist")]
  SL[Search logs] --> BATCH[Batch aggregation]
  BATCH --> BUILD[Index builder]
  BUILD --> OBJ[("Index snapshots")]
  OBJ --> IDX
  SL --> STREAM[Stream counter]
  STREAM --> TR
```

What to notice: two paths that meet only at the suggest servers. The **offline path** (bottom) turns logs into an index snapshot on a schedule and never touches user traffic. The **online path** (top) only reads: a lookup in memory, two small merges and a filter. Nothing on the read path writes to a database, which is what keeps it fast and makes it easy to scale by adding servers.

The path of one keystroke:

1. The user types `wea`. The client waits until typing pauses for about 100 to 150 ms (debounce), checks its own small cache, and sends `GET /v1/suggest?q=wea&locale=en-US`.
2. The CDN edge nearest to the user looks up that exact URL. For a popular prefix it usually has a copy younger than a few minutes and answers directly.
3. On a miss, the request reaches a suggest server in the nearest region. The server **normalizes** the prefix (lowercase, trim, Unicode normalization) and looks it up in the in-memory index, getting up to a few dozen ranked candidates.
4. It merges the trending overlay for that prefix, removes anything matching the blocklist, cuts the list to 10 and returns it with a cache header.
5. For a signed-in user, the client also calls the personal endpoint, which reads that user's recent searches, keeps those starting with `wea`, and returns at most 3. The client merges the two lists, removing duplicates.
6. Separately, when the user finally submits a search, the search front end logs it. Those logs feed tonight's build and, within a minute, the trending counters.

## Trie and top-k prefix index {#d10-autocomplete-trie}

The **prefix index** is the data structure that answers "what are the best completions of this prefix?" quickly. This section explains why a plain database query is too slow, how a **trie** turns the lookup into a walk whose length is the length of the prefix, why each node stores its own precomputed **top-k** list, and how the whole thing is built offline and swapped in safely.

### Why not ask the database

The first design most people reach for is a table of queries with counts and a query like `SELECT query FROM query_counts WHERE query LIKE 'wea%' ORDER BY searches DESC LIMIT 10`. A B-tree index on the query column does help with the `LIKE 'wea%'` part, because a prefix match is a range scan (`>= 'wea' AND < 'web'`). The problem is the `ORDER BY`: the database must read **every** row in that range to find the ten largest counts. For the prefix `w` that range contains millions of rows. Doing that on every keystroke, hundreds of thousands of times a second, is hopeless. The work per request grows with the number of matching queries, while it should stay constant.

The fix is to do the sorting once, offline, for every prefix, and store the answer.

### The trie

A **trie** (from re*trie*val) is a tree in which each edge is labelled with a character and each node represents the prefix spelled by the path from the root. The node reached by `w`, `e`, `a` represents the prefix `wea`; every query that starts with `wea` lives somewhere in the subtree below it. Finding the node for a prefix takes one step per character, so the cost depends on the prefix length (a few characters), not on how many queries exist.

On its own, a trie still leaves a problem: once you reach the `wea` node, you need the ten most popular queries in its subtree, and the subtree can be huge. Walking it per request would be as slow as the database scan. So each node also stores a **top-k list**: the k best completions of its prefix, computed when the trie is built. A lookup becomes: walk the prefix, read the list. Both steps are bounded.

```mermaid title="A trie where every node keeps its own top-3"
flowchart TD
  R["root: amazon, amazon prime, apple"] --> A["a: amazon, amazon prime, apple"]
  A --> AP["ap: apple, app store, apple watch"]
  A --> AM["am: amazon, amazon prime"]
  AP --> APP["app: apple, app store, apple watch"]
  APP --> APPL["appl: apple, apple watch, apple store"]
  R --> B["b: banana, band"]
```

What to notice: the list at each node is a small, fixed-size answer for that exact prefix. The lists repeat the same queries at many levels (`apple` appears at `a`, `ap`, `app` and `appl`), which is the price paid in memory for constant-time reads.

### Building and querying it

The simulation builds a trie from twelve queries with counts, keeping the top 3 at every node, and compares each lookup with a naive scan of all queries:

```js title="trie-top-k.js"
// A prefix trie that stores the top-k completions at every node.
const K = 3;

class Node {
  constructor() { this.children = new Map(); this.top = []; } // top: [{q, n}]
}

function insertTop(top, q, n) {
  const i = top.findIndex((e) => e.q === q);
  if (i >= 0) top.splice(i, 1);
  top.push({ q, n });
  // Highest count first; ties broken alphabetically so results are deterministic.
  top.sort((a, b) => b.n - a.n || a.q.localeCompare(b.q));
  if (top.length > K) top.length = K;
}

function build(counts) {
  const root = new Node();
  let visits = 0;
  for (const [q, n] of Object.entries(counts)) {
    let node = root;
    insertTop(node.top, q, n);
    for (const ch of q) {
      if (!node.children.has(ch)) node.children.set(ch, new Node());
      node = node.children.get(ch);
      insertTop(node.top, q, n);       // every node on the path learns about q
      visits++;
    }
  }
  return { root, visits };
}

function suggest(root, prefix) {
  let node = root, steps = 0;
  for (const ch of prefix) {
    node = node.children.get(ch);
    steps++;
    if (!node) return { list: [], steps };
  }
  return { list: node.top.map((e) => `${e.q}(${e.n})`), steps };
}

function naive(counts, prefix) {
  let scanned = 0;
  const hits = Object.entries(counts).filter(([q]) => (scanned++, q.startsWith(prefix)))
    .sort((a, b) => b[1] - a[1] || a[0].localeCompare(b[0])).slice(0, K);
  return { list: hits.map(([q, n]) => `${q}(${n})`), scanned };
}

const counts = {
  "apple": 900, "apple watch": 700, "apple store": 650, "application": 400,
  "app store": 820, "apply for passport": 300, "april weather": 120,
  "amazon": 1500, "amazon prime": 1100, "ant": 60, "banana": 200, "band": 90,
};
const { root, visits } = build(counts);
console.log("build: node visits =", visits);
for (const p of ["a", "ap", "app", "apple ", "ban", "xyz"]) {
  const t = suggest(root, p);
  const s = naive(counts, p);
  console.log(`"${p}"`.padEnd(9), "trie steps", String(t.steps).padEnd(2),
    "| scan", s.scanned, "|", t.list.join(", ") || "(none)");
}

// A new count arrives: only the nodes on that query's path change.
counts["apple watch"] = 1000;
let node = root, touched = 0;
insertTop(node.top, "apple watch", 1000);
for (const ch of "apple watch") {
  node = node.children.get(ch);
  insertTop(node.top, "apple watch", 1000);
  touched++;
}
console.log("update 'apple watch' -> 1000 touched", touched, "nodes");
console.log('"ap"     ', suggest(root, "ap").list.join(", "));
```

```output
build: node visits = 109
"a"       trie steps 1  | scan 12 | amazon(1500), amazon prime(1100), apple(900)
"ap"      trie steps 2  | scan 12 | apple(900), app store(820), apple watch(700)
"app"     trie steps 3  | scan 12 | apple(900), app store(820), apple watch(700)
"apple "  trie steps 6  | scan 12 | apple watch(700), apple store(650)
"ban"     trie steps 3  | scan 12 | banana(200), band(90)
"xyz"     trie steps 1  | scan 12 | (none)
update 'apple watch' -> 1000 touched 11 nodes
"ap"      apple watch(1000), apple(900), app store(820)
```

What happened:

1. **Building** visits one node per character of every query (109 in total here), and at each node inserts the query into that node's small sorted list, dropping anything past position k. Build cost is roughly total characters times k; for the real index that is billions of steps, which is why it runs offline.
2. **Lookups** take as many steps as the prefix has characters: 1 for `a`, 6 for `apple ` (with the trailing space). The naive scan always checks all 12 queries; with 100 million queries it would check 100 million.
3. **A missing prefix** (`xyz`) fails at its first character, so empty answers are also cheap.
4. **An increased count** (`apple watch` rising to 1000) only changes the 11 nodes on that query's own path, plus the root. That is why `ap` now lists `apple watch` first.

The last step hides a trap. Raising a count is easy to apply in place, because a query can only move up. **Lowering** a count is not: if `apple` falls out of a node's top 3, the node needs the fourth-best completion, which it never stored. Real systems therefore either keep more than k candidates per node (say 3k, then cut to k when serving) or, more commonly, never update the main index in place at all and rebuild it.

### Where the top-k lists come from: the offline build

The build pipeline runs on a schedule, for example every hour for recent data and daily for a full rebuild:

1. **Aggregate.** A batch job reads the search logs, normalizes each query (lowercase, Unicode normalization form, collapsed spaces, locale) and counts searches and distinct users per query per day.
2. **Filter.** Drop queries searched by too few distinct users (privacy), queries matching the blocklist (safety), and the long tail of one-off queries (size).
3. **Score.** Compute each query's score from the daily counts, typically with time decay so that last week counts more than last year (the ranking section covers this).
4. **Build.** Construct the trie, or the flattened `prefix -> top-k` table, per locale. A useful cap is to precompute lists only for prefixes up to, say, 20 characters; beyond that very few queries share a prefix and the server can search the small remaining subtree directly.
5. **Publish.** Write the snapshot to object storage with a version number and a checksum. Run automatic checks: size within a few percent of the last version, no blocked terms, a sample of popular prefixes return non-empty lists.
6. **Load and swap.** Each suggest server downloads the snapshot, loads it into memory beside the current one, and flips a pointer. If the checks failed, servers keep the old version.

> [!TIP] Immutable snapshots make rollback trivial
> Because servers never modify the index in place, every version is a complete file. A bad build (an offensive suggestion, a bug that empties half the lists) is undone by telling servers to load the previous version, which takes minutes and needs no repair job. This is the same idea as blue-green deployment, applied to data.

### Compact encodings: tries in practice

A pointer-based trie in a garbage-collected language wastes memory: every node is an object with a map of children. Production systems use denser encodings of the same idea:

- **Radix tree** (compressed trie): chains of single-child nodes are merged into one edge labelled with a string, so `weather` below `w` is one or two nodes instead of six.
- **Flattened key-value table**: store `prefix -> top-k` directly in a hash table or sorted array. Lookups are one hash probe; it uses more space for long prefixes but is trivial to shard and cache, because every prefix is an independent key.
- **Finite-state transducers (FSTs)**: a minimal automaton that shares both prefixes and suffixes, used for example by Lucene, the library underneath Elasticsearch and OpenSearch. Elasticsearch's completion suggester builds its in-memory structure this way. FSTs are very compact and fast to read but are built in one pass from sorted input and cannot be updated in place, which fits the rebuild-and-swap model.

Choosing among them is an engineering detail; in an interview it is enough to say "a trie with top-k per node, stored compactly, for example as a radix tree or FST, or flattened into a prefix table".

### Beyond exact prefixes

Two common extensions change the lookup:

- **Typo tolerance** (`wether` should still suggest `weather`). Walk the trie allowing up to one edit (a substituted, inserted or deleted character) within a budget, collecting nodes reached with at most one edit and merging their top-k lists with a penalty. The cost grows quickly with the edit budget and the alphabet, so systems cap it at one edit for prefixes of four or more characters.
- **Infix matches** (typing `tomorrow` to find `weather tomorrow`). A prefix trie cannot do this. Index each word start of every query as well, or use an n-gram inverted index ([[d5-inverted-index]]), at the cost of a larger index.

```quiz
Q: An engineer proposes updating the trie in place whenever a search is logged: increment the query's count and re-sort the top-k list at every node on its path. What problem does this create beyond write load?
- [ ] Tries cannot store counts larger than 32 bits
- [x] Counts that fall cannot be applied correctly, because a node that drops a query from its top-k does not know which query should replace it
- [ ] Lookups become proportional to the number of queries
- [ ] Prefixes longer than 20 characters stop working
> A node keeps only its best k completions. When a count rises, the query can only move up, so the update is local. When a count falls (decay, or a query being removed), the node must promote its (k+1)th best, which it never stored. In-place updates also mean every server mutates shared state on the read path. Rebuilding offline and swapping a snapshot, plus a small trending overlay for speed, avoids both problems. Lookups stay proportional to prefix length either way.
```

## Ranking, freshness and personalization {#d10-autocomplete-ranking}

**Ranking** decides the order of the candidates a prefix lookup returns. Raw search counts are a good start but they have three weaknesses: they remember the past too long, they notice sudden trends too late, and they ignore the person typing. This section adds **time decay** for the first, a **trending overlay** for the second and a **personal layer** for the third, and explains where each one runs so that caching and privacy still work.

### Popularity with time decay

A query's popularity should reflect recent interest. Summing all searches ever made favours queries that were huge years ago. Summing only today's searches is noisy and forgets weekly cycles. **Exponential decay** sits in between: a search that happened `age` days ago counts with weight `0.5^(age / halfLife)`. With a 7-day half-life, a search from a week ago counts half, from two weeks ago a quarter. The batch job computes this from the daily counts in `query_counts`, so changing the half-life needs no new logs.

### Trending: noticing a spike within minutes

The batch index is rebuilt every hour or day, which is far too slow when tickets for a big concert go on sale and millions start typing `taylor swift t`. A **stream processor** reads the search log as it is written and keeps counts per query in short windows (for example per minute, per 5 minutes). For each query it compares the recent rate with a **baseline** (the same query's rate in previous hours or days). A query whose ratio jumps above a threshold, and which has enough absolute volume to matter, is written to the **trending overlay** for its prefixes with a boost and an expiry time.

The serving path merges the overlay into the main index's candidates at request time. Two design rules keep this safe:

- **Cap the boost.** A trend should move a query up the list, not let a burst of one-off searches dominate. A fixed boost factor or a capped ratio is safer than multiplying by the raw ratio.
- **Let it expire.** Trending entries carry an expiry so a spike that ended stops being promoted even if the stream job stalls. The next batch build absorbs genuine long-term interest into the main index.

Trending is also the easiest place to manipulate a system: a botnet searching for a phrase looks like a trend. Counting **distinct users** rather than searches, ignoring traffic flagged by abuse detection, and passing new trending entries through the safety filter limit the damage.

### Personalization as a merge layer

A user who searched for `tennis court booking` yesterday probably wants it again when they type `te`. Personal suggestions come from that user's own recent searches, kept in a small per-user list in a fast key-value store. They are **merged** with the global candidates at request time, not built into the index, because:

- the index is shared by everyone and cached at the edge; personal data must never enter it;
- personal lists change with every search, while the index changes hourly;
- the merge is cheap: filter at most 50 recent queries by prefix and give each a score.

A personal score usually starts above the global leader's score and fades with age (here, half every 24 hours), so a fresh personal search appears first and an old one sinks back among global results. Deeper personalization (location, language mix, interests learned by a model) works the same way, as a re-ranking of a candidate set, and has to fit in the few milliseconds the latency budget allows.

### A worked example

The simulation ranks five candidates for the prefix `t` from three days of counts, applies a capped trending boost, then merges one user's recent searches:

```js title="rank-and-merge.js"
// Ranking candidates for one prefix: decayed popularity, a trending boost,
// and a personal layer merged on top. All numbers are illustrative.
const HALF_LIFE_DAYS = 7;
const decay = (ageDays) => Math.pow(0.5, ageDays / HALF_LIFE_DAYS);

// Daily counts for the last 3 days per query (index 0 = today).
const history = {
  "taylor swift":         [40000, 41000, 39000],
  "taylor swift tickets": [90000, 8000, 7000],   // tickets went on sale today
  "tax calculator":       [30000, 31000, 30500],
  "target":               [52000, 50000, 51000],
  "tesla stock":          [20000, 21000, 19500],
};

function popularity(daily) {
  return daily.reduce((s, c, age) => s + c * decay(age), 0);
}
function trendRatio(daily) {
  const baseline = (daily[1] + daily[2]) / 2;      // yesterday and the day before
  return daily[0] / Math.max(baseline, 1);
}

const candidates = Object.entries(history).map(([q, d]) => {
  const pop = popularity(d);
  const ratio = trendRatio(d);
  const boost = ratio > 3 ? 1.5 : 1;                // capped boost, not raw ratio
  return { q, pop: Math.round(pop), ratio: ratio.toFixed(1), score: pop * boost };
});

const show = (title, list) => {
  console.log(title);
  list.forEach((c, i) => console.log(`  ${i + 1}. ${c.q.padEnd(22)} score ${Math.round(c.score)}`
    + (c.ratio ? `  (pop ${c.pop}, today/baseline ${c.ratio})` : "")));
};

const global = [...candidates].sort((a, b) => b.score - a.score).slice(0, 4);
show("global top-4 for prefix 't':", global);

// Personal layer: this user's own recent searches that match the prefix.
const recent = [{ q: "tennis court booking", ageHours: 2 }, { q: "target", ageHours: 30 }];
const merged = new Map(global.map((c) => [c.q, { ...c }]));
const top = global[0].score;
for (const r of recent) {
  const personal = top * 1.1 * Math.pow(0.5, r.ageHours / 24);   // fades in about a day
  const cur = merged.get(r.q);
  if (cur) cur.score = Math.max(cur.score, personal);
  else merged.set(r.q, { q: r.q, score: personal, personal: true });
}
const final = [...merged.values()].sort((a, b) => b.score - a.score).slice(0, 4)
  .map((c) => ({ q: c.q + (c.personal ? " *" : ""), score: c.score }));
show("after merging this user's recent searches (* = personal):", final);
```

```output
global top-4 for prefix 't':
  1. taylor swift tickets   score 154482  (pop 102988, today/baseline 12.0)
  2. target                 score 139123  (pop 139123, today/baseline 1.0)
  3. taylor swift           score 109128  (pop 109128, today/baseline 1.0)
  4. tax calculator         score 83098  (pop 83098, today/baseline 1.0)
after merging this user's recent searches (* = personal):
  1. tennis court booking * score 160393
  2. taylor swift tickets   score 154482
  3. target                 score 139123
  4. taylor swift           score 109128
```

What happened:

1. **Decayed popularity.** `target` has the highest steady volume, so its decayed score (139,123) is the largest base score. `taylor swift tickets` had small volumes until today.
2. **Trending.** `taylor swift tickets` went from about 7,500 a day to 90,000 today, twelve times its baseline. The boost is capped at 1.5x, which is still enough to lift it to first place. Multiplying by the raw ratio of 12 would have pushed its score past a million, making it impossible for anything else to compete for days.
3. **Personal merge.** This user searched `tennis court booking` two hours ago, so it scores 10% above the global leader, decayed slightly, and appears first. They also searched `target` 30 hours ago; its personal score has decayed below its global score, so the global score stands and `target` stays third. `tax calculator` drops off the list of four.

### Safety and privacy rules

Ranking also has to remove things. Suggestions are a product statement ("people search for this"), so they are filtered more strictly than search results:

- **Blocklists** of offensive, dangerous or legally removed suggestions apply twice: at build time so blocked queries never enter the index, and at serve time so an operator can block a new one in minutes without waiting for a build. A classifier can flag new trending candidates for review before they are boosted.
- **Privacy threshold.** Only queries searched by many distinct users enter the global index.
- **Output encoding.** Suggestions come from user input; clients must render them as text, never as HTML, or a crafted query becomes a cross-site scripting attack ([[c9-xss]]).
- **User control.** A user can delete a query from their own history, which removes it from their personal layer immediately.

```quiz
Q: A team wants personalized suggestions and decides to build one index per signed-in user offline, caching each user's responses at the CDN keyed by user ID. Which problem is most serious?
- [ ] Per-user tries cannot store top-k lists
- [ ] The CDN cannot cache responses that include a query string
- [x] Index size and build time grow with the number of users, and edge caching keyed per user has almost no hit rate, while a shared global index plus a small request-time personal merge gets the same result cheaply
- [ ] Personalized suggestions are not allowed by HTTP caching rules
> Hundreds of millions of per-user indexes multiply storage and build time by the number of users, and each cached response would serve one person, so the edge hit rate collapses. Personal signals are small and change constantly; merging them at request time on top of a shared, cacheable global candidate list is the standard design. HTTP caching works fine with query strings; personal responses just need `Cache-Control: private`.
```

## Caching, sharding and hot prefixes {#d10-autocomplete-cache-shard}

**Caching** and **sharding** are how the read path stays fast under very skewed traffic. Autocomplete load is dominated by a small set of short prefixes: almost every query starts with one of a few dozen letters, so `s`, `th` or `w` are requested constantly, while `weather in lisb` is rare. This section looks at the caching layers from the browser inward, then at three ways to split the index across servers, and finally at **hot prefixes**: the specific keys that can overload one machine.

### Caching from the outside in

Each layer removes load from the one behind it:

1. **The client.** Debouncing sends fewer requests. The client caches responses by prefix for the session, so deleting a character (back to `wea` from `weat`) needs no request. It also cancels in-flight requests for prefixes the user has typed past, and ignores responses that arrive out of order (a slow `we` response must not overwrite a fast `wea` one).
2. **The CDN edge.** Anonymous responses are identical for everyone with the same prefix and locale, so they carry `Cache-Control: public, max-age=...` with a short lifetime, minutes rather than hours, to keep trending suggestions fresh. Popular prefixes stay warm at every edge location.
3. **The suggest server.** An in-process cache of fully merged responses for the hottest prefixes saves the merge work, and **request coalescing** makes concurrent misses for the same prefix share one computation ([[d5-cache-stampede]]).
4. **The index itself** is in memory, so even a complete miss is a memory lookup, not a disk or network read.

One subtle point: the client cannot always compute `wea`'s suggestions by filtering the list it got for `we`. The top 10 for `we` might contain only two queries starting with `wea`, while the true top 10 for `wea` has eight more that were not popular enough to make the `we` list. Filtering is only safe when the shorter prefix returned fewer than `limit` results, which means its list was complete.

### Option 1: replicate the whole index

The estimate put the index at tens of gigabytes. That fits in memory on one large server, so the simplest design gives **every server a full copy**. Any server can answer any prefix, load balancing is trivial, there are no hot shards, and adding capacity means adding replicas. The costs are that each build must be copied to every server, and that the index must stay below one machine's memory. For a single-locale product, or a product with a catalog rather than web-scale queries, this is usually the right answer, and it is a strong first thing to say in an interview.

### Option 2: shard by prefix range

When the index outgrows one machine (many locales, longer prefixes precomputed, richer per-query data), it must be split. The natural split for a trie is by **range of first characters**: shard 1 holds prefixes starting `a` to `f`, shard 2 `g` to `m`, and so on. Each shard holds whole subtrees, and a request goes to the shard owning its first character. The trouble is that first letters are not evenly used. In English, far more queries start with `s` or `t` than with `x` or `q`.

### Option 3: shard by prefix hash

With a **flattened** index (each prefix is its own key with its own top-k list), prefixes can be spread by a hash of the whole prefix. `s`, `se` and `sea` land on unrelated shards, so no shard owns a whole popular letter. A request still touches exactly one shard, because the lookup is a single key. What hashing cannot fix is a single key that is hot on its own: all requests for `s` still go to the one shard owning `s`.

The simulation sends 100,000 requests, with Zipf-like popularity (the r-th most popular prefix gets weight 1/r), to 4 shards under both schemes, and measures how much a tiny cache absorbs:

```js title="shard-and-cache.js"
// How request load spreads over 4 shards under two sharding schemes,
// and how much a small per-server cache absorbs. Deterministic PRNG.
let seed = 42;
const rand = () => ((seed = (seed * 1103515245 + 12345) % 2147483648) / 2147483648);

// Prefixes with Zipf-like popularity: rank r gets weight 1/r.
const words = ["s", "se", "sea", "the", "th", "w", "we", "wea", "a", "am", "ama", "c", "co",
  "cov", "f", "fa", "fac", "g", "go", "goo", "n", "ne", "new", "p", "pr", "pri", "y", "yo"];
const weights = words.map((_, r) => 1 / (r + 1));
const total = weights.reduce((a, b) => a + b, 0);
function pick() {
  let x = rand() * total;
  for (let i = 0; i < words.length; i++) { x -= weights[i]; if (x <= 0) return words[i]; }
  return words[words.length - 1];
}

const SHARDS = 4;
// Scheme A: ranges of the first letter (a-f, g-m, n-s, t-z).
const byRange = (p) => { const c = p[0]; return c <= "f" ? 0 : c <= "m" ? 1 : c <= "s" ? 2 : 3; };
// Scheme B: hash of the whole prefix (FNV-1a).
const byHash = (p) => { let h = 2166136261; for (const ch of p) { h ^= ch.charCodeAt(0);
  h = Math.imul(h, 16777619) >>> 0; } return h % SHARDS; };

const N = 100000;
const loadA = Array(SHARDS).fill(0), loadB = Array(SHARDS).fill(0);
const reqs = [];
for (let i = 0; i < N; i++) { const p = pick(); reqs.push(p); loadA[byRange(p)]++; loadB[byHash(p)]++; }
const pct = (arr) => arr.map((x) => (100 * x / N).toFixed(1) + "%").join("  ");
console.log("range by first letter:", pct(loadA));
console.log("hash of whole prefix: ", pct(loadB));

// An LRU cache of 5 entries in front of the index.
function lruHitRate(cap) {
  const cache = new Map(); let hits = 0;
  for (const p of reqs) {
    if (cache.has(p)) { hits++; cache.delete(p); }
    else if (cache.size >= cap) cache.delete(cache.keys().next().value);
    cache.set(p, true);
  }
  return (100 * hits / N).toFixed(1) + "%";
}
console.log("LRU hit rate: 5 entries", lruHitRate(5), "| 10 entries", lruHitRate(10));
console.log("top 3 prefixes carry", (100 * (weights[0] + weights[1] + weights[2]) / total).toFixed(1)
  + "% of traffic");
```

```output
range by first letter: 18.1%  3.8%  54.4%  23.8%
hash of whole prefix:  26.2%  27.4%  36.6%  9.9%
LRU hit rate: 5 entries 42.1% | 10 entries 64.0%
top 3 prefixes carry 46.7% of traffic
```

What the numbers show:

1. **Range sharding is badly skewed.** The `n` to `s` shard receives 54% of the load because it owns the very popular `s` prefixes and others, while the `g` to `m` shard gets under 4%. You would size every shard for the busiest one and waste most of the fleet.
2. **Hash sharding is better but not even.** The busiest shard has 37%, not 25%, because a few individual prefixes carry most of the traffic and each lives on exactly one shard. With 28 keys this effect is exaggerated; with millions of prefixes the spread is much smoother, but the hottest few keys remain concentrated.
3. **A small cache absorbs a lot.** The top 3 prefixes carry 47% of the traffic, so a cache of only 5 entries has a 42% hit rate and 10 entries reach 64%. Real traffic is similarly skewed, which is why edge and in-process caches matter more than clever sharding.

### Hot prefixes

The busiest keys are the one- and two-character prefixes, and during events a specific prefix (`tay`) can spike. Protections, roughly in order of importance:

- **Replicate, do not just shard.** Each shard has several replicas behind a load balancer, so a hot key's load is spread across copies. Hot keys can be replicated more widely than cold ones.
- **Pin the hottest answers.** The few thousand most requested prefixes per locale are precomputed into a small table that every suggest server holds in memory, regardless of sharding, and that the CDN keeps warm.
- **Coalesce and cap.** Concurrent misses for the same key share one computation; per-client rate limits stop scrapers from hammering the service ([[d10-rate-limiter]]).
- **Minimum prefix length.** Many products do not suggest anything for one character, or show a fixed list, which removes the hottest keys entirely.

### Regions and index distribution

Suggest servers run in every region, each with local copies of the index snapshots for the locales served there, so a request never crosses an ocean. The build runs centrally (or per region for local data) and publishes snapshots to object storage; servers pull new versions and swap. The trending overlay is small and is replicated to every region every minute. Personal histories live in the user's home region and are read through a low-latency key-value store; if that store is slow, the server skips the personal layer rather than delay the response.

```quiz
Q: The index is 30 GB and fits in memory on each suggest server. A colleague proposes sharding it by first letter across 26 servers "to scale". What is the best response?
- [ ] Agree, because sharding always reduces latency
- [ ] Agree, but use 36 shards to include digits
- [x] Prefer full replication: any server answers any prefix, there are no hot shards, and capacity grows by adding replicas; shard only when the index no longer fits, and then by prefix hash with replicas rather than by first letter
- [ ] Store the index in a relational database instead, so it does not need memory
> Sharding adds routing and creates skew (first letters are very unevenly used) without any benefit while the index fits on one machine. Full replication spreads every key's load across all servers. When sharding becomes necessary, hashing whole prefixes of a flattened index spreads load better than letter ranges, and replicas plus caches handle the remaining hot keys. A relational database would bring back the per-request scan the index exists to avoid.
```

## Scaling and bottlenecks

| Stage | Design | What breaks next |
|---|---|---|
| 1. Start | `LIKE 'prefix%' ORDER BY count` on the main database | Scans grow with matches; latency and database load explode |
| 2. In-memory trie | Nightly batch builds a trie with top-k; servers load it | Trends appear a day late; build and load times grow |
| 3. Fresh and cached | Hourly builds, versioned snapshots, trending overlay from a stream, CDN for anonymous prefixes | Index too large for one machine once many locales are added |
| 4. Sharded | Flattened prefix table sharded by hash, replicas per shard, pinned hot prefixes | Ranking quality and personalization within the latency budget |
| 5. Smarter ranking | Candidate generation from the index, then a learned re-ranker on the top few dozen | Model serving cost and explaining why a suggestion appeared |

Specific scaling points:

- **Reads scale by replication.** Suggest servers are stateless apart from the read-only snapshot, so capacity is added by adding servers.
- **Builds scale by partitioning the batch job** by locale and by prefix range. The serving layout can be hash-sharded even if the build is range-partitioned.
- **The personal store scales like any key-value store**, sharded by user ID; each request reads one key.
- **The bottleneck that remains is latency**, which is why every additional signal must be cheap and optional.

## Failure handling

**The index build fails or produces a bad snapshot.** Validation checks (size, sample prefixes, blocklist scan) stop publication, and servers keep serving the previous version. Suggestions are a few hours staler, which users do not notice. If a bad version did go live (an offensive suggestion slipped through), operators add the term to the serve-time blocklist immediately and roll servers back to the previous snapshot.

**A suggest server or a whole shard fails.** With full replication, the load balancer routes around it. With sharding, each shard's replicas cover for one another; if every replica of a shard is down, requests for its prefixes return the pinned hot-prefix answers where available and an empty list otherwise. The search box still works.

**The trending stream stalls.** Overlay entries expire on their own, so suggestions fall back to the batch ranking. Alert on overlay age.

**The personal store is slow or down.** The server waits only a few milliseconds for it (a strict timeout, behind a circuit breaker, [[d7-circuit-breakers]]) and otherwise returns global suggestions only.

**The CDN has an outage.** Traffic shifts to the origin, multiplying origin load by about three (from 30% of requests to 100%). Keep enough origin capacity for that or shed load by raising the minimum prefix length and dropping personal suggestions first ([[d7-load-shedding]]).

**A flash event creates a hot prefix.** Hit rates on that prefix are high because everyone asks the same thing; coalescing prevents a burst of identical misses when its cache entry expires, and pinned answers keep it in memory everywhere.

## Trade-offs

| Decision | Option A | Option B | Choose A when | Choose B when |
|---|---|---|---|---|
| Index structure | Trie with top-k per node (or FST) | Flattened prefix to top-k table | Memory matters; one machine holds it | Need hash sharding and per-key caching |
| Updates | Rebuild and swap snapshots | Update counts in place | Almost always; safe rollback | Small catalogs where rebuilds are cheap anyway |
| Freshness | Batch only | Batch plus streaming trending overlay | Catalog search with slow-changing data | Web or news search where trends matter |
| Distribution | Full replica on every server | Shards with replicas | Index fits in memory | Many locales or large per-query data |
| Shard key | Prefix range | Prefix hash | Range scans needed for fuzzy search | Even load matters most |
| Personalization | Separate private call merged on client | Merged on server | Maximise CDN hits for signed-in users | Simpler clients, one round trip |
| Engine | Custom in-memory service | Search engine suggester (Elasticsearch or OpenSearch) | Very high QPS, tight latency, custom ranking | Product or catalog search at moderate scale |

On the module's five axes: an in-memory precomputed index gives the lowest **latency** at the cost of **consistency** (suggestions lag the logs by minutes to hours, which is acceptable here); full replication is the lowest **complexity** and best **failure behaviour** until memory **cost** forces sharding; and every freshness or personalization feature adds work on the read path that must degrade gracefully.

## A 45-minute interview walkthrough

**Minutes 0-5: requirements.** Ask: web-scale search or a product catalog? How many suggestions? Personalization? How fresh must trends be? Locales? Typo tolerance? Safety requirements? Then state the non-functional requirements: about 100 ms end to end, so a server budget of tens of milliseconds; read-heavy and skewed; staleness of minutes to hours is fine.

**Minutes 5-10: estimates.** "500 million daily users at 10 searches each is 5 billion searches a day, about 58,000 a second. With debouncing, about 4 requests per search, that is about 230,000 requests a second, 700,000 at peak; the CDN can take most of the anonymous popular prefixes. The index is tens of gigabytes, which fits in memory, so I can replicate it."

**Minutes 10-15: API and data model.** A cacheable `GET /suggest?q=&locale=`, a private personal endpoint, a blocklist API. Data: logs, daily counts with distinct users, the immutable prefix index snapshot, a trending overlay, per-user recent queries.

**Minutes 15-22: high-level design.** Draw the offline path (logs, aggregation, build, snapshots) and the online path (CDN, suggest servers, in-memory index, overlay, personal store). Walk one keystroke through it.

**Minutes 22-40: deep dives.** Pick two or three: the trie with top-k and why not a database query; ranking with decay, trending and personal merge; caching and sharding with hot prefixes. Follow the interviewer's interest.

**Minutes 40-45: failures and wrap-up.** Bad build and rollback, shard failure, stream stall, personal store timeout. Mention typo tolerance and learned ranking as extensions.

At mid-level, separating the offline build from the online lookup and explaining the trie with top-k is a good result. At senior level, interviewers expect snapshot versioning and rollback, a trending path with its abuse risks, privacy thresholds, a cache design that respects personalization, and a reasoned choice between replication and sharding.

## Common mistakes

- **Querying the primary database on every keystroke.** The `ORDER BY` over every match is the cost; precompute top-k per prefix.
- **Sending a request per keystroke.** Debounce, cancel stale requests and cache prefixes on the client.
- **Mutating the index on the read path.** Rebuild offline and swap; use a small overlay for fast-moving data.
- **Sharding by first letter.** Letters are very unevenly used; replicate if it fits, otherwise hash prefixes and replicate shards.
- **Putting personal data in cacheable responses.** Mark personal responses private, or keep the personal layer in a separate call.
- **Using raw counts forever.** Without decay, old interests dominate; without a trending path, new ones appear too late.
- **Forgetting safety and privacy.** Blocklists at build and serve time, distinct-user thresholds, and escaping suggestions on display.
- **Letting out-of-order responses win.** A slow response for an older prefix must not replace a newer one in the UI.

## Interview perspective

**"Why not just use a database?"** A strong answer explains that the prefix filter is cheap with a B-tree but the sort by popularity scans every match, and that precomputing top-k per prefix turns each request into a bounded lookup.

**"How do you keep suggestions fresh?"** Hourly or daily rebuilds of an immutable snapshot, plus a streaming trending overlay with capped boosts and expiry, merged at request time.

**"How do you personalize without hurting latency or caching?"** Keep a short per-user recent-queries list, merge at request time with a strict timeout, and keep it out of shared caches.

**"How do you scale to many locales?"** Separate index per locale; replicate where it fits, shard by prefix hash where it does not; pin hot prefixes; CDN for anonymous responses.

**"What if an offensive suggestion appears?"** Serve-time blocklist for an immediate fix, then roll back or rebuild; build-time filters and review of trending candidates to prevent repeats.

**Follow-ups interviewers push on:** typo tolerance (edit-distance walk with a budget); languages without spaces or with input methods, such as Chinese or Japanese, where the typed characters are not the final characters (index the phonetic input as well as the final text); infix matches; manipulation by bots; measuring quality (how often users pick a suggestion, keystrokes saved); A/B testing ranking changes.

> [!INTERVIEW] What a strong answer sounds like
> "I'll split this into an offline path and an online path. Offline, I aggregate the search logs, apply time decay and privacy thresholds, and build an immutable index where every prefix already has its top suggestions, so online a request is one in-memory lookup. A streaming job adds trending queries within minutes as a small overlay, and personal history is merged at request time from a per-user store. The anonymous part is cacheable at the CDN, which takes most of the traffic, and because the index fits in memory I'd replicate it rather than shard it until it doesn't."

## Practice

### Easy: size the request rate

A shopping site has 20 million daily users. Each does 3 searches a day; the client debounces so each search sends 5 suggestion requests. Peak is 4 times the average, and the CDN answers 60% of requests. (1) What is the peak request rate at the origin? (2) If one server handles 15,000 requests a second at 60% utilisation, how many servers do you need?

> [!HINT] Approach and solution
> (1) 20,000,000 × 3 × 5 = 300 million requests a day. Divide by 86,400: about 3,470 a second on average; at 4 times, about 13,900 a second at peak. The origin sees 40% of that: about 5,560 a second. (2) At 60% utilisation one server should carry 9,000 a second, so one server suffices; deploy at least three across zones for availability. The lesson: for most products, autocomplete compute is small; the design effort goes into latency, freshness and quality.

### Medium: the stale-suggestions bug

After a launch event, users keep seeing an old product name as the first suggestion for three days, while the new name only appears in fourth place. The design: a daily build ranks queries by the total searches in the last 30 days; there is no trending path. Explain the cause and fix it.

> [!HINT] Approach and solution
> A 30-day unweighted total lets the old name's long history outweigh the new name's few days of heavy search. Fix the ranking: use exponential decay with a half-life of a few days so recent searches dominate, and add a trending overlay from a stream processor that compares the last hour's rate with a baseline, boosts queries with a large, capped ratio and expires the boost after a few hours. Also run the build more often (hourly incremental builds over recent days, merged with a daily full build). As a stopgap, operators can pin or demote a suggestion through a curated override list applied at serve time.

### Hard: multi-locale index at web scale

You must serve 40 locales. The largest locale's index is 60 GB; all locales together are 400 GB. Servers have 128 GB of memory. Peak origin load is 300,000 requests a second, with 30% going to the largest locale. Design the index layout, routing and hot-prefix protection.

> [!HINT] Approach and solution
> The full index (400 GB) does not fit on one server, but most locales do. Group locales into serving pools: small locales packed together so that each pool's indexes fit in about 80 GB (leaving room to load the next snapshot beside the current one during a swap, which temporarily doubles memory for the locale being replaced). The largest locale (60 GB, plus 60 GB during a swap, which is too tight) is split into two shards by hash of the flattened prefix key, each about 30 GB, with replicas sized for its 90,000 requests a second. The routing layer maps `(locale, prefix)` to a pool and, for sharded locales, hashes the prefix to a shard. Every server additionally holds a pinned table of the top few thousand prefixes for its locales; CDN caching takes most anonymous traffic. Snapshots are swapped shard by shard with health checks, and the previous version is kept for rollback.

## Quick revision {#quick-revision}

- Requirements: top 10 completions per prefix, popularity ranking, minutes-fresh trends, personal recent searches, locale and safety filtering. Non-functional: ~100 ms end to end (tens of ms on server), read-heavy and skewed, eventual freshness, privacy.
- Estimates (500M DAU, 10 searches, 4 requests per search): ~230k requests/s avg, ~700k peak; ~200k at origin with 70% edge hits; index tens of GB (fits in memory); ~1 TB of logs a day.
- Index: trie (or radix tree, FST, flattened prefix table) with a precomputed top-k per node; lookup cost = prefix length; build offline, publish immutable versioned snapshots, swap atomically, roll back by version.
- In-place updates fail for falling counts (no (k+1)th candidate) and put writes on the read path.
- Ranking: exponential time decay of daily counts; trending overlay from stream windows vs baseline, capped boost, expiry, distinct-user counting; personal layer merged at request time with age decay.
- Safety and privacy: blocklist at build and serve time, distinct-user threshold, escape output, user deletion of history.
- Caching: client debounce/cache/cancel; CDN for anonymous responses with short TTL; in-process cache and request coalescing; index in memory. Client filtering of a shorter prefix's list is safe only if that list was incomplete.
- Distribution: replicate the whole index if it fits; otherwise shard a flattened table by prefix hash with replicas; range by first letter is skewed. Pin hot prefixes; minimum prefix length.
- Failures: keep old snapshot on bad build; route around shards; overlay expires if stream stalls; personal layer has strict timeout; plan for CDN loss.

## Key takeaways {#key-takeaways}

- Autocomplete is a lookup, not a search: the work of sorting candidates is done offline for every prefix, so each request is a bounded in-memory read.
- A trie with top-k per node makes a lookup cost proportional to the prefix length; compact forms (radix trees, FSTs, flattened tables) keep the memory manageable.
- Immutable, versioned index snapshots make builds safe: validate, swap atomically, roll back by switching versions.
- Freshness and personalization are thin layers merged at request time on top of a shared index, each with a cap, an expiry or a timeout so it can fail without breaking suggestions.
- Traffic is extremely skewed toward short prefixes, so layered caches and replication matter more than clever sharding; replicate the whole index while it fits.
- Suggestions are a public statement built from private input: filter for safety at build and serve time, and require many distinct users before a query becomes a suggestion.
