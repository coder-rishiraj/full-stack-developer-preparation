---
summary: A news feed shows each person the recent posts of everyone they follow, ranked and paged, within a fraction of a second. This lesson designs a Twitter-style home timeline end to end, with estimates, an API, a data model and a diagram, then goes deep on fan-out on write versus read, the celebrity problem and ranked, cached, cursor-paginated reads, finishing with a 45-minute interview walkthrough.
difficulty: advanced
minutes: 120
objectives:
  - Turn feed requirements into QPS, fan-out write, storage and timeline-cache estimates with every assumption stated
  - Compare fan-out on write, fan-out on read and the hybrid, and predict the read and write cost of each for a given follow graph
  - Explain why one account with tens of millions of followers breaks a push-only design, and design the hybrid threshold, the read-time merge and hot-key protection
  - Design the read path with candidate generation, ranking, post hydration, caching and cursor pagination that never repeats or skips posts
  - Walk through failures of the timeline cache, fan-out workers, the event log and the ranker, and present the whole design in a 45-minute interview
---

## Introduction

When you open a social app, the first screen is your **home feed**: the recent posts of the people and pages you follow, newest or most interesting first. The design problem sounds like one database query ("give me posts by people I follow, newest first"), and for a small site it is. At the scale of a large social network, with hundreds of millions of people opening the app several times a day and a few accounts followed by tens of millions, that one query becomes the hardest part of the product to keep fast.

An analogy: think of a newspaper distributor. One way to work is **home delivery**: every time a paper is printed, a courier drops a copy in each subscriber's mailbox. Reading is instant, because your mailbox already holds everything, but printing a paper with fifty million subscribers means fifty million deliveries before the last subscriber sees it. The other way is the **newsstand**: papers are printed once and left at the stand, and each reader walks around collecting the latest issue of every paper they follow. Printing is cheap, but every reader does a lot of walking every time they want to read. Real feeds combine both: home delivery for ordinary papers, and a trip to the newsstand only for the handful of giant ones. The analogy stops working in one place: a mailbox copy of a post is only an ID pointing back to one stored post, so "delivering" a post costs a small write, not a copy of the whole post.

This problem is a favourite in interviews because it forces a decision with no free answer: you pay for each post either when it is written or when it is read, and the follow graph's skew decides which is cheaper. It also tests caching, asynchronous pipelines, hot keys, pagination and ranking. This lesson follows the same structure as every design problem in this module: requirements, estimates, API, data model, high-level design, three deep dives, scaling, failures, trade-offs and an interview walkthrough.

## Before you start

- **Fan-out and amplification**: one action that triggers many writes. See [[d8-fanout-amplification]].
- **Estimation**: from daily users to requests per second and storage. See [[d8-estimation-method]] and [[d8-dau-to-qps]].
- **Caching**: cache-aside reads, eviction and sizing. See [[d5-caching]], [[d5-cache-aside-read-through]] and [[d8-cache-sizing]].
- **Hot keys**: why one popular key overloads one node. See [[d5-hot-partitions]] and [[d4-hot-partitions]].
- **Event logs and queues**: moving work off the request path. See [[d5-event-streaming]] and [[d5-queues]].
- **Pagination**: why cursors beat offsets on changing lists. See [[d6-pagination]] and [[d6-offset-vs-cursor]].
- **Time-ordered IDs**: Snowflake-style IDs that sort by creation time. See [[d10-unique-id]].
- **Wide-column storage** for append-heavy data partitioned by key. See [[d5-wide-column]].

## Requirements

### Functional requirements

A sensible scope to agree with the interviewer:

1. **Post.** A user publishes a short post (text, optionally images or video stored elsewhere).
2. **Follow.** A user follows or unfollows another user. Following is one-directional, as on Twitter/X; a mutual "friends" model is a variation discussed later.
3. **Home feed.** A user sees posts from accounts they follow, newest first or ranked by relevance, and scrolls back through older posts page by page.
4. **Engagement counts.** Each post shows like and reply counts.

Out of scope unless asked: search, trending topics, direct messages, notifications ([[d10-notification-system]] covers those), ads, and the content of the user's own profile page (the "user timeline", which is just that author's posts and is easy by comparison).

### Non-functional requirements

- **Fast feed reads.** Opening the app should show a feed with p99 latency under about 200 ms on the server side. The feed is the first screen; a slow feed is a slow app.
- **Freshness within seconds.** A new post should appear in followers' feeds within a few seconds, not instantly. This is a deliberate relaxation: **eventual consistency** is acceptable here, and it is what makes asynchronous fan-out possible.
- **Availability over consistency.** Showing a slightly stale feed is far better than showing an error. When parts of the system fail, the feed should degrade (older, unranked, missing a few posts) rather than disappear.
- **Handle extreme skew.** Some accounts have tens of millions of followers; some users follow thousands of accounts. The design must survive both ends.
- **Respect visibility.** Deleted posts, blocked and muted accounts, and private accounts must not leak into feeds, even if a cached copy still holds their IDs.
- **Counts may lag.** A like count that is a few seconds behind is fine.

## Scale estimates

Assume a large public network: **300 million daily active users**, each loading or refreshing the feed **10 times a day**, and **500 million new posts a day**. The average account has **200 followers** (across the whole graph, average follows and average followers are the same number, because every follow edge has one end of each kind). Peak traffic is about **three times** the daily average.

```js title="feed-estimate.js"
// Back-of-the-envelope numbers for a news feed. Every assumption is a named constant.
const DAU = 300e6;                 // daily active users
const FEED_LOADS_PER_USER = 10;    // home-feed opens or refreshes per user per day
const POSTS_PER_DAY = 500e6;       // new posts per day
const AVG_FOLLOWERS = 200;         // average followers per author (equals average follows)
const PEAK_FACTOR = 3;             // busy hour versus daily average
const POST_BYTES = 1000;           // text + metadata per post row, media stored elsewhere
const TIMELINE_LEN = 800;          // post IDs kept per cached home timeline
const ID_BYTES = 8;                // one 64-bit post ID
const OVERHEAD = 8;                // realistic in-memory cost per entry / raw ID size
const PAGE = 20;                   // posts per feed page
const SECONDS = 86400;

const fmt = (n) => n >= 1e12 ? (n / 1e12).toFixed(1) + " T"
  : n >= 1e9 ? (n / 1e9).toFixed(1) + " G"
  : n >= 1e6 ? (n / 1e6).toFixed(1) + " M"
  : n >= 1e3 ? (n / 1e3).toFixed(1) + " k" : n.toFixed(0);

const postsPerSec = POSTS_PER_DAY / SECONDS;
const readsPerSec = (DAU * FEED_LOADS_PER_USER) / SECONDS;
const fanoutWrites = postsPerSec * AVG_FOLLOWERS;
const rawTimelineBytes = DAU * TIMELINE_LEN * ID_BYTES;

console.log("posts/s        avg", fmt(postsPerSec), " peak", fmt(postsPerSec * PEAK_FACTOR));
console.log("feed reads/s   avg", fmt(readsPerSec), " peak", fmt(readsPerSec * PEAK_FACTOR));
console.log("push writes/s  avg", fmt(fanoutWrites), " peak", fmt(fanoutWrites * PEAK_FACTOR));
console.log("post hydrations/s at peak", fmt(readsPerSec * PEAK_FACTOR * PAGE));
console.log("post storage per day", fmt(POSTS_PER_DAY * POST_BYTES) + "B",
  " per year", fmt(POSTS_PER_DAY * POST_BYTES * 365) + "B (before replication)");
console.log("timeline cache raw IDs", fmt(rawTimelineBytes) + "B",
  " with overhead", fmt(rawTimelineBytes * OVERHEAD) + "B");
```

```output
posts/s        avg 5.8 k  peak 17.4 k
feed reads/s   avg 34.7 k  peak 104.2 k
push writes/s  avg 1.2 M  peak 3.5 M
post hydrations/s at peak 2.1 M
post storage per day 500.0 GB  per year 182.5 TB (before replication)
timeline cache raw IDs 1.9 TB  with overhead 15.4 TB
```

Walk through what each line means for the design:

- **Posts.** 500 million a day is about 5,800 per second, 17,000 at peak. Storing the post itself is an ordinary write rate for a sharded store.
- **Feed reads.** 3 billion loads a day is about 35,000 per second, 100,000 at peak. Reads outnumber posts six to one, but the real cost of each depends on the fan-out strategy.
- **Push writes.** If every post is copied (as an ID) into every follower's timeline, 5,800 posts per second times 200 followers is about 1.2 million timeline writes per second on average and 3.5 million at peak. This one number is why fan-out is the central decision: the system does far more timeline writes than any other kind of work.
- **Hydration.** Each feed page shows 20 posts. Turning 20 IDs into full posts (author name, text, media links, counts) at 100,000 pages per second is 2 million post lookups per second, so posts must be served from a cache, fetched in batches.
- **Post storage.** About 500 GB a day, roughly 180 TB a year before replication (three replicas make it about 550 TB). Media is separate and much larger; it goes to object storage behind a CDN ([[d5-object-storage]], [[d5-cdn]]).
- **Timeline cache.** Keeping the newest 800 post IDs for each daily user is 300 million × 800 × 8 bytes, about 1.9 TB of raw IDs. In-memory data structures cost several times the raw size (pointers, per-entry headers, the score stored next to each ID), so the assumed 8× overhead gives about 15 TB of cache memory. This is why real systems store compact lists of IDs, keep timelines only for recently active users, and cap the length.

> [!NOTE] Correcting a common estimate
> A figure you may meet is "300M timelines × 500 IDs × 8 bytes ≈ hundreds of gigabytes". The arithmetic gives 1.2 TB of raw IDs, and the real memory footprint is several times that. Getting this order of magnitude right matters: it decides whether timelines fit on a handful of machines or need a large cluster.

## API

The feed needs only a few endpoints. Clients talk to it over HTTPS with a user token; the server derives the user from the token, never from a parameter.

```http title="feed-api.http"
POST /v1/posts
Idempotency-Key: 7d1c...                      # retrying the request never posts twice
{ "text": "Ship day", "media_ids": ["m_19"] }
-> 201 { "post_id": "1872390212349911040", "created_at": "2026-12-18T09:30:00Z" }

GET /v1/feed?limit=20                          # first page
GET /v1/feed?limit=20&cursor=eyJzIjoiczEi...   # next page, cursor copied from previous response
-> 200 {
     "items": [ { "post_id": "...", "author": { "id": "...", "name": "..." },
                  "text": "...", "media": [...], "like_count": 41, "reply_count": 3 } ],
     "next_cursor": "eyJzIjoiczEiLCJwIjoyMH0",
     "new_items_available": false
   }

POST   /v1/users/{id}/follow     -> 204
DELETE /v1/users/{id}/follow     -> 204
DELETE /v1/posts/{id}            -> 204       # author only; hides everywhere within seconds
POST   /v1/posts/{id}/likes      -> 204
```

Three choices here are deliberate. The **cursor** is an opaque token, not a page number: its contents are the server's business (an ID, or a reference to a saved ranking), which lets the server change the pagination scheme without breaking clients; the deep dive on pagination explains why offsets fail. The **idempotency key** on create protects against the mobile client retrying after a timeout and producing a duplicate post ([[d6-idempotency]]). And `new_items_available` lets the client show a "new posts" banner instead of inserting new posts into the list the user is reading, which would make the screen jump.

## Data model

Four kinds of data with very different access patterns:

```sql title="schema (wide-column style, shown as SQL)"
-- Posts: written once, read by ID and by author. Partition by author, newest first.
CREATE TABLE posts_by_author (
  author_id   BIGINT,
  post_id     BIGINT,          -- Snowflake-style: sorts by creation time
  text        TEXT,
  media_ids   TEXT,
  deleted     BOOLEAN,
  PRIMARY KEY (author_id, post_id)
);  -- clustering order: post_id DESC, so "latest N by author" is one partition read

-- Post lookup by ID for hydration (or a cache keyed by post_id in front of the table above).
CREATE TABLE posts_by_id (post_id BIGINT PRIMARY KEY, author_id BIGINT, text TEXT, ...);

-- Follow graph stored in both directions, because both questions are asked.
CREATE TABLE followers (user_id BIGINT, follower_id BIGINT, PRIMARY KEY (user_id, follower_id));
CREATE TABLE following (user_id BIGINT, followee_id BIGINT, PRIMARY KEY (user_id, followee_id));

-- Counts: kept separately so likes never rewrite the post row.
CREATE TABLE post_counts (post_id BIGINT PRIMARY KEY, likes BIGINT, replies BIGINT);
```

The **home timeline** is not in this database at all. It lives in an in-memory store as one list per user, `timeline:{user_id} -> [post_id, post_id, ...]`, newest first, capped at about 800 entries. It is a **derived** structure: everything in it can be rebuilt from the follow graph and the posts table, which is why losing it is a performance problem, not a data-loss problem.

Why each choice:

- **Post IDs are time-ordered** (a timestamp in the high bits, as in [[d10-unique-id]]). Sorting by ID is sorting by time, so a timeline never needs to store timestamps, and a cursor can be "posts older than this ID".
- **The follow graph is stored twice.** Fan-out needs "who follows author A?" and the read-time merge needs "whom does user U follow?". One table answers one question efficiently; storing both directions turns each into a single partition read. A follow or unfollow writes both rows; if one write fails, a repair job reconciles them.
- **A wide-column store** fits posts: writes are appends, reads are "latest N in a partition" or "one row by key", and it partitions and replicates by key without joins ([[d5-wide-column]]). A sharded relational database also works; the access patterns are what matter.
- **Counts are separate** because a viral post may receive thousands of likes a second; updating the post row each time would make that row a hot spot and invalidate the post's cache entry constantly. Counters are covered in the celebrity deep dive.

## High-level design

```mermaid title="News feed: write path, fan-out and read path"
flowchart LR
  C[Client] --> GW[API gateway]
  GW --> PS[Post service]
  PS --> PDB[("Posts store")]
  PS --> LOG[["Event log: post created"]]
  LOG --> FO[Fan-out workers]
  FO --> G[("Follow graph")]
  FO --> TL[("Timeline cache")]
  GW --> FS[Feed service]
  FS --> TL
  FS --> CL[("Celebrity recent posts")]
  FS --> RK[Ranker]
  FS --> PC[("Post and count cache")]
  PC --> PDB
```

What to notice: the write path stops at the event log. The client gets `201 Created` as soon as the post is durable in the posts store and the event is in the log; delivering it to followers happens afterwards, in the fan-out workers. The read path touches only caches in the common case: the precomputed timeline, a small store of recent posts by very popular accounts, and the post cache for hydration.

The **write path**, step by step:

1. The post service validates the post, assigns a time-ordered ID, and writes it to the posts store. Media was uploaded beforehand to object storage, and the post only references it.
2. In the same unit of work it publishes a `post_created` event to the log. Writing the row and the event atomically needs the outbox pattern or change data capture ([[d4-outbox-cdc]]); otherwise a crash between the two leaves a post nobody's feed will ever receive.
3. The service responds to the client. The author's own feed shows the post immediately because the client inserts it locally; the author does not wait for fan-out.
4. Fan-out workers consume the event, look up the author's followers in pages of a few thousand, and append the post ID to each follower's timeline list, trimming it to the cap. If the author is above the celebrity threshold, the workers skip this step and only add the post to the celebrity recent-posts store.

The **read path**:

1. The feed service reads the user's timeline list (one cache read) and the recent posts of any celebrities the user follows (one read each, usually a handful).
2. It merges the lists, removes posts the user must not see (deleted, blocked, muted), and asks the ranker to order the candidates if the feed is ranked.
3. It hydrates the top page of IDs into full posts with one batched lookup to the post cache, plus the counts.
4. It returns the page and a cursor for the next one.

Every component exists for a reason the estimates gave: the log decouples a 17,000-per-second write path from a 3.5-million-per-second fan-out; the timeline cache turns a 100,000-per-second read path into single-key lookups; the post cache absorbs 2 million hydrations per second; the celebrity store exists because pushing celebrity posts is too expensive, as the next sections show.

## Fan-out on write vs read {#d10-feed-fanout-write-read}

**Fan-out** is the work of getting one post in front of all the people who follow its author. The two basic strategies differ only in *when* that work happens. **Fan-out on read** (the pull model) does it when a follower opens the feed: gather the recent posts of everyone they follow and merge them. **Fan-out on write** (the push model) does it when the author posts: append the post's ID to a precomputed timeline for every follower, so reading is a single lookup. Choosing between them, or mixing them, is the core decision in any feed design.

### Fan-out on read (pull)

The simplest correct feed is a query. For user U who follows F accounts:

```sql title="pull feed (conceptual)"
SELECT post_id FROM posts_by_author
WHERE author_id IN (SELECT followee_id FROM following WHERE user_id = :u)
ORDER BY post_id DESC
LIMIT 20;
```

On one database this is fine for a small site. At scale, the posts are partitioned by author, so the `IN` list becomes F separate partition reads, usually on F different machines, followed by a merge of F sorted lists. A user following 200 accounts triggers 200 reads per feed load; at 100,000 feed loads per second that is 20 million partition reads per second, and the feed's latency is set by the slowest of the 200 (the **tail at scale** effect: with many parallel calls, one slow call is almost certain).

Pull has real strengths. Writing a post is one row, whatever the author's follower count. The feed is always fresh, because it is computed from the posts themselves. Unfollowing, deleting or blocking takes effect instantly. Inactive users cost nothing. And there is no large derived structure to store or rebuild.

### Fan-out on write (push)

Push precomputes the answer. When an author posts, a worker appends the post ID to the timeline of every follower. Reading becomes one lookup of one key, `timeline:{user_id}`, which an in-memory store answers in well under a millisecond.

The cost moves to writes. Each post costs as many writes as its author has followers, which the estimate put at 1.2 million timeline writes per second on average. Those writes are small (an 8-byte ID appended to a list) and independent, so they spread well across a sharded cache, but they cost memory for every timeline and work for every follower, including followers who will not open the app this week.

The fan-out worker's loop is short:

```text title="fan-out worker (pseudocode)"
on post_created(post_id, author_id):
    if is_celebrity(author_id): add to celebrity_recent(author_id); return
    for page in followers(author_id, page_size = 5000):
        for each shard, group of followers on that shard:
            pipeline: LPUSH timeline:{f} post_id ; LTRIM timeline:{f} 0 799   # for every f
    commit the log offset only after every page is written     # at-least-once
```

Details that matter in production:

- **Batching by shard.** Followers are grouped by the cache shard that holds their timeline and written in one pipelined round trip per shard, not one network call per follower.
- **At-least-once delivery.** The worker commits its position in the log only after finishing, so a crash means the event is processed again ([[d4-delivery-semantics]]). Appending the same ID twice must therefore be harmless: either check the head of the list before pushing, or deduplicate when reading. A sorted set keyed by post ID is naturally idempotent, which is one reason some designs choose it despite its higher memory cost.
- **Skip inactive users.** Pushing to someone who has not opened the app in 30 days wastes a write and memory. Keep timelines only for active users; when an inactive user returns, rebuild the timeline with a pull and then resume pushing.
- **Cap the list.** Nobody scrolls back 10,000 posts in the home feed. Keep the newest 800 or so; deeper history falls back to a pull from the posts store.

### Measuring the trade on a real-looking graph

The difference between the strategies depends on the shape of the follow graph, so the simulation below builds one. Twenty thousand users each follow 100 accounts: 80% of follows go to random "friends" and 20% go to popular accounts chosen with a skewed (power-law) weight, which produces a few very popular accounts, as real networks do. Each user posts once and opens the feed once. The program counts the timeline writes (push work) and the reads per feed load (pull work) for pure push, pure pull, and the hybrid at several thresholds; the hybrid is explained fully in the next section.

```js title="fanout.js"
// Push, pull and hybrid fan-out on a skewed follow graph. Deterministic (seeded PRNG).
function rng(seed) { // mulberry32
  return () => {
    seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const rand = rng(42);
const USERS = 20000, FOLLOWS_EACH = 100;
const POPULAR_SHARE = 0.2; // share of follows aimed at popular accounts; rest are friends

// Popularity is skewed: user k is chosen with weight 1 / (k + 1)^1.1.
const cum = []; let total = 0;
for (let k = 0; k < USERS; k++) { total += 1 / Math.pow(k + 1, 1.1); cum.push(total); }
function pickUser() {
  const x = rand() * total; let lo = 0, hi = USERS - 1;
  while (lo < hi) {
    const mid = (lo + hi) >> 1;
    if (cum[mid] < x) lo = mid + 1; else hi = mid;
  }
  return lo;
}
const followees = [], followers = new Array(USERS).fill(0);
for (let u = 0; u < USERS; u++) {
  const set = new Set();
  while (set.size < FOLLOWS_EACH) {
    const v = rand() < POPULAR_SHARE ? pickUser() : Math.floor(rand() * USERS);
    if (v !== u) set.add(v);
  }
  followees.push([...set]);
  for (const v of set) followers[v]++;
}
const sorted = [...followers].sort((a, b) => b - a);
console.log("followers: max", sorted[0], " 10th", sorted[9], " median",
  sorted[USERS / 2], " users with 0:", followers.filter((f) => f === 0).length);

// Every user posts once; every user loads the feed once.
function cost(threshold) {
  const celeb = (a) => followers[a] > threshold;
  let writes = 0, maxWrites = 0;
  for (let a = 0; a < USERS; a++) if (!celeb(a)) {
    writes += followers[a]; maxWrites = Math.max(maxWrites, followers[a]);
  }
  let reads = 0, maxReads = 0;
  for (let u = 0; u < USERS; u++) {
    // One read of the precomputed timeline (none in pure pull) plus one per celebrity.
    const timelineRead = threshold < 0 ? 0 : 1;
    const r = followees[u].filter(celeb).length + timelineRead;
    reads += r; maxReads = Math.max(maxReads, r);
  }
  const celebs = followers.filter((f) => f > threshold).length;
  return { celebs, writes, maxWrites, avgReads: (reads / USERS).toFixed(1), maxReads };
}
console.log("strategy          celebs   writes  biggest-post  reads/feed  worst-feed");
for (const [name, t] of [["push (no limit)", Infinity], ["hybrid T=2000", 2000],
  ["hybrid T=500", 500], ["hybrid T=100", 100], ["pull (T=0)", -1]]) {
  const c = cost(t);
  console.log(name.padEnd(17), String(c.celebs).padStart(6), String(c.writes).padStart(8),
    String(c.maxWrites).padStart(13), c.avgReads.padStart(11), String(c.maxReads).padStart(11));
}
```

```output
followers: max 19011  10th 4391  median 87  users with 0: 0
strategy          celebs   writes  biggest-post  reads/feed  worst-feed
push (no limit)        0  2000000         19011         1.0           1
hybrid T=2000         22  1875384          1904         7.2          14
hybrid T=500          91  1812849           493        10.4          21
hybrid T=100        2891  1453576           100        28.3          50
pull (T=0)         20000        0             0       100.0         100
```

Read the table row by row:

- **Pure push** costs 2,000,000 writes (20,000 posts × 100 followers on average) and exactly one read per feed load. But the single biggest post costs 19,011 writes, because one account is followed by almost everybody. That single post is the problem the next section addresses.
- **Pure pull** costs no writes at all and 100 reads per feed load: one per followed account, every time.
- **Hybrid with a threshold of 2,000 followers** treats just 22 accounts (0.1% of users) as celebrities. Total writes fall only about 6%, but the largest single fan-out drops tenfold, from 19,011 to 1,904, and each feed load does 7.2 reads on average (the timeline plus about 6 celebrity lists).
- **Lowering the threshold** cuts writes further but drives reads up quickly. At 100 followers, 2,891 accounts are "celebrities" and the average feed needs 28 reads.

The lesson of the table: push is efficient for the bulk of the graph, and the hybrid is not mainly about total cost. It is about removing the few enormous fan-outs that create bursts, which the celebrity section quantifies.

### Comparing the strategies

| Property | Fan-out on read (pull) | Fan-out on write (push) | Hybrid |
|---|---|---|---|
| Feed read latency | High and variable: F parallel reads, tail dominated | Very low: one key | Low: one key plus a few celebrity reads |
| Cost of a post | One write | One write per follower | One write per follower, except celebrities |
| Freshness | Immediate | Seconds of fan-out lag | Seconds for normal authors, immediate for celebrities |
| Memory | None beyond posts | A timeline per active user (TBs) | Same as push, slightly less |
| Unfollow, delete, block | Instant | Stale IDs remain until filtered or trimmed | Filter at read time |
| Complexity | Low | Medium: workers, rebuilds | Highest: two paths and a merge |
| Failure behaviour | Post store slow means every feed is slow | Fan-out lag delays posts; feeds still load | Feeds load; celebrity reads are a hot spot to protect |
| Choose it when | Small scale, few follows, or mostly inactive readers | Bounded follower counts (friends networks) | Heavy skew: a few accounts with millions of followers |

> [!TIP] The question that decides it
> Compare the expected cost per post (followers × timeline write cost) with the expected cost per feed load (accounts followed × post-list read cost), weighted by how often each happens. Read-heavy products with bounded follower counts favour push; write-heavy or extremely skewed graphs need pull for part of the graph.

```quiz
Q: A professional network has 50 million users. Connections are mutual and capped at 30,000 per user, the median is 400, and people read the feed far more often than they post. Which fan-out strategy fits best?
- [ ] Pure fan-out on read, because mutual connections make pull cheaper
- [x] Fan-out on write for everyone, because the cap bounds the worst post at 30,000 timeline writes and reads dominate
- [ ] Hybrid with a threshold of 400, because the median is 400
- [ ] Pure fan-out on read, because 30,000 connections is too many to push
> The celebrity problem comes from unbounded follower counts. With a hard cap of 30,000, the largest fan-out is 30,000 small writes, which a worker pool finishes in well under a second. Reads dominate, so precomputing timelines is the right trade. Pull would make every one of the frequent reads touch hundreds of partitions. A threshold at the median would make half of all users "celebrities" and push most of the read cost back onto readers.
```

## Celebrity / hot-key problem {#d10-feed-celebrity}

The **celebrity problem** is what happens to a push-based feed when one account has an enormous number of followers. A single post from that account must be written into tens of millions of timelines, and the account's posts are read far more than anyone else's. It is a special case of the **hot-key problem**: load concentrated on one key (one author's fan-out, one post's counters, one cache entry) instead of spreading across the cluster. Real social graphs always have this shape, so a feed design that ignores it is incomplete.

### Why one post can stall everyone

Suppose the fan-out fleet can perform 600,000 timeline writes per second and ordinary traffic uses 400,000 of them (2,000 posts a second, 200 followers each). An account with 30 million followers posts. If its fan-out job goes into the same first-in, first-out queue as everyone else's, the simulation shows what happens to the ordinary posts queued behind it:

```js title="celebrity-queue.js"
// One celebrity post in a shared fan-out queue. Fluid model, one step per second.
const CAPACITY = 600000;        // timeline writes per second the worker fleet can do
const NORMAL_POSTS = 2000;      // ordinary posts arriving per second
const NORMAL_FOLLOWERS = 200;   // followers of each ordinary author
const CELEB_FOLLOWERS = 30e6;   // one account with 30 million followers
const CELEB_AT = 5;             // second at which the celebrity posts

function run(mode) {
  const queue = [];             // FIFO of { arrived, left } fan-out jobs
  const delay = {};             // second -> how long that second's ordinary posts waited
  for (let t = 0; t < 400; t++) {
    queue.push({ arrived: t, left: NORMAL_POSTS * NORMAL_FOLLOWERS, normal: true });
    if (t === CELEB_AT && mode === "fifo") {
      queue.push({ arrived: t, left: CELEB_FOLLOWERS, normal: false });
    }
    let budget = CAPACITY;
    while (budget > 0 && queue.length) {
      const job = queue[0];
      const done = Math.min(budget, job.left);
      job.left -= done; budget -= done;
      if (job.left === 0) {
        queue.shift();
        if (job.normal) delay[job.arrived] = t - job.arrived;
      }
    }
  }
  return delay;
}
const fifo = run("fifo"), hybrid = run("hybrid");
console.log("posted at  wait (shared FIFO)  wait (hybrid: celebrity not pushed)");
for (const t of [4, 5, 6, 30, 60, 120, 140, 160]) {
  console.log(String(t).padStart(9), String(fifo[t] ?? "still queued").padStart(19) + " s",
    String(hybrid[t]).padStart(20) + " s");
}
```

```output
posted at  wait (shared FIFO)  wait (hybrid: celebrity not pushed)
        4                   0 s                    0 s
        5                   0 s                    0 s
        6                  50 s                    0 s
       30                  42 s                    0 s
       60                  32 s                    0 s
      120                  12 s                    0 s
      140                   5 s                    0 s
      160                   0 s                    0 s
```

The ordinary posts made just after the celebrity's wait 50 seconds to reach their followers, because the celebrity job occupies the whole fleet: 30 million writes at 600,000 per second is 50 seconds. After that, the backlog of ordinary posts drains only with the 200,000 writes per second of spare capacity, so delays persist for more than two and a half minutes. Nothing failed, yet the feed's freshness promise is broken for every user. A popular account posting several times during a live event, or several celebrities posting at once, makes it worse. Meanwhile the celebrity's own followers receive the post at very different times: the first follower in the list sees it immediately, the last one 50 seconds later.

The write cost is not the only hot spot:

- **The celebrity's post is read by everyone.** Millions of feed loads hydrate the same post ID within minutes, so one key in the post cache receives a large share of all hydration traffic.
- **Its counters are hot.** Hundreds of thousands of likes a minute on one post means one counter row taking all of those increments.
- **Its follower list is huge.** Reading 30 million follower IDs (240 MB at 8 bytes each) for one fan-out is itself a heavy scan.

### The hybrid: push for most, pull for the few

The standard fix treats accounts differently by follower count:

1. Accounts below a **threshold** (say, a few hundred thousand followers in a network of this size; the 2,000 in the simulation is scaled down to its 20,000 users) are pushed as before.
2. Accounts above it are **not fanned out**. Their posts go into a small "recent posts" list per celebrity, kept in memory.
3. At read time, the feed service fetches the user's pushed timeline plus the recent-post lists of the celebrities that user follows, and merges them by post ID.

The fan-out simulation earlier showed the effect: the largest fan-out falls by a factor of ten, and each feed read adds only a handful of extra lookups, because each user follows few celebrities even though each celebrity has many followers. The read-side merge is cheap: a few sorted lists of a few hundred IDs each, merged in memory.

To make the read side work, the feed service must know which of the user's followees are celebrities. Keep a per-user list of "followed celebrities" (usually short) alongside the timeline, updated when the user follows or unfollows a celebrity, or derive it by intersecting the user's following list with the global celebrity set, which is small enough to hold in memory on every feed server.

### Choosing and maintaining the threshold

There is no standard number. The threshold balances two costs: lower values move more work to reads (more celebrity lists per feed load), higher values leave larger fan-outs in the write path. Practical guidance:

- Size it so that the largest pushed fan-out finishes within the freshness target with ordinary traffic present. With 200,000 spare writes per second and a 5-second target, pushes up to about a million followers are tolerable.
- Use **hysteresis**: mark an account as a celebrity at, say, 1.1 × the threshold and unmark it at 0.9 ×, so accounts near the line do not flip back and forth.
- When an account crosses the line, nothing needs migrating: its old posts are already in timelines (pushed) and new ones will be pulled. When it drops below, its recent posts must be pushed to followers' timelines once, or the read merge must keep pulling its list until those posts age out.
- Some designs also consider **follower activity**: push a celebrity's post only to followers active in the last few hours (who will read soon), and let everyone else pull it when they return. This keeps celebrities' posts instant for engaged fans without paying for dormant ones.

### Protecting the other hot keys

Hybrid fan-out handles the write storm, but the celebrity's data is still hot on the read side:

- **Celebrity recent-post lists** are read on most feed loads. Replicate each list to several cache nodes (or every feed server's local memory) and refresh it every second or two; a one-second staleness is invisible, and it turns millions of reads of one key into local lookups ([[d7-multi-layer-cache]]).
- **Viral post bodies** get the same treatment: a small in-process cache on feed servers with a short TTL for the most-requested post IDs, and request coalescing so that a cache miss triggers one load, not thousands ([[d5-cache-stampede]]).
- **Counters** are sharded: the like count for a post is kept as N sub-counters, each increment goes to a random one, and reads sum them (or a background job sums them every second into a cached total). Increments can also be buffered in each server for a second and applied as one `+k`. Counts become slightly approximate in real time, which the requirements allowed.
- **Fan-out lanes.** Even with the hybrid, run large-but-not-celebrity fan-outs in a separate queue or partition from small ones, so a burst of big jobs cannot delay ordinary ones, as the simulation showed. Splitting a big job into chunks of a few thousand followers lets many workers share it.

> [!WARNING] Private accounts and blocks
> Pull-based celebrity posts are fetched by the reader at read time, so the visibility checks must run at read time too. If a celebrity blocks a user, that user's merge must exclude the celebrity's list; a design that filters only during fan-out would miss it.

```quiz
Q: A news app uses the hybrid model with a threshold of 1 million followers. A sports league's account, with 40 million followers, posts 30 times during a two-hour final. Engineers see feed latency spike and one cache node at 100% CPU. What is the most likely cause and fix?
- [ ] The fan-out workers are overloaded; increase the worker count
- [x] Every feed load reads the league's recent-posts list from one cache node; replicate that list across nodes or into feed servers' local memory with a short refresh interval
- [ ] The threshold is too high; lower it to 100,000 so more accounts are pulled
- [ ] Timelines are too long; reduce the cap from 800 to 200
> In the hybrid model the league's posts are not fanned out, so the workers are not the bottleneck. Instead, every follower who opens the feed reads the same key, which lives on one node: a read hot key. Replicating the small list (or caching it in each feed server for a second) spreads that load. Lowering the threshold makes more accounts pulled, which increases read-side load. Timeline length does not affect this key.
```

## Ranking, cache and cursor pagination {#d10-feed-ranking-pagination}

The read path turns a list of candidate post IDs into the page a user sees. It has three jobs: **ranking** (deciding the order, either newest-first or by predicted interest), **caching and hydration** (turning IDs into full posts fast enough), and **pagination** (letting the user scroll back without seeing a post twice or missing one while new posts keep arriving). Each has a simple version and a version that survives scale.

### Chronological versus ranked feeds

A **chronological feed** sorts by post ID, which is time. It is predictable, cheap, and trivially paginated, and users understand it. Its weakness is that someone who follows 1,000 accounts sees only the last hour of posts, dominated by whoever posts most.

A **ranked feed** orders posts by a predicted score, such as the probability the user will like, reply to or spend time on each post. It shows the best posts from a longer window but costs more computation, is harder to paginate, and is harder to explain. Many products offer both, or rank within a recent window.

Ranking at 100,000 feed loads per second is done in **stages**, so the expensive model sees only a few hundred posts:

1. **Candidate generation.** Gather a few hundred to a few thousand post IDs cheaply: the pushed timeline, celebrity lists, and possibly extra sources (posts liked by people you follow, suggested accounts).
2. **Filtering.** Remove deleted, blocked, muted and already-seen posts. This must run on every request because the timeline cache can hold stale IDs.
3. **Light ranking.** A cheap model or formula scores all candidates and keeps the top few hundred.
4. **Heavy ranking.** A machine-learning model scores those few hundred using features: the author's relationship with the viewer (affinity), the post's age, its engagement so far, the viewer's past behaviour with similar posts.
5. **Re-ranking for diversity.** Rules adjust the final order: no more than two posts in a row from one author, mix of media types, freshness boosts.

Features are **precomputed** asynchronously and stored in a feature store keyed by user, author and post, because computing "how often has this viewer liked this author's posts in the last 30 days" at request time would blow the latency budget. A realistic server-side budget for the feed:

| Step | Budget |
|---|---|
| Read timeline and celebrity lists | 5 ms |
| Filter (visibility checks, batched) | 10 ms |
| Fetch features for 500 candidates | 20 ms |
| Light rank + heavy rank of top 200 | 50 ms |
| Hydrate 20 posts and counts (one batch) | 10 ms |
| Overhead, serialisation, network inside the data centre | 25 ms |
| **Total, leaving margin under the 200 ms p99 target** | **about 120 ms** |

If the ranker is slow or down, the feed service falls back to chronological order after a timeout. A slightly worse order is far better than an error ([[d7-fallbacks]]).

### Caches on the read path

The feed uses several caches, each holding a different kind of data:

| Cache | Key | Holds | Invalidation |
|---|---|---|---|
| Timeline | `user_id` | Up to ~800 post IDs, newest first | Appended by fan-out; trimmed; rebuilt on miss |
| Celebrity recent posts | `author_id` | Last few hundred post IDs | Updated on post; replicated widely |
| Post objects | `post_id` | Text, author, media references | Posts rarely change; delete sets a tombstone |
| Counters | `post_id` | Like and reply counts | Short TTL or periodic refresh from sharded counters |
| User and graph | `user_id` | Profile, following list, block and mute lists | Invalidated on change |
| Ranked page snapshot | `session_id` | The ranked ordering for this scroll session | Expires after ~30 minutes |

**Hydration** must be batched. Fetching 20 posts one by one costs 20 round trips; a single multi-get to the post cache costs one round trip per cache shard involved. Missing posts are then fetched in one batch from the store and written back to the cache.

A **timeline cache miss** (a returning inactive user, or a lost cache node) is handled by a rebuild: fetch the user's following list, pull the latest posts of each followee from the posts store, merge, keep the newest 800, and write the timeline. This is exactly a pull-model read, so it is slow (hundreds of milliseconds), which is acceptable occasionally but dangerous when many users miss at once, as the failure section explains.

### Pagination that does not repeat or skip

The user scrolls; the client asks for the next page. Two schemes:

- **Offset pagination** asks for "items 20 to 39". If three new posts arrived since the first page, every item has shifted down three places, so the second page starts with three posts the user has already seen. Deleting a post shifts the other way and silently skips one.
- **Cursor pagination** asks for "the 20 items after the last one I saw". For a chronological feed, the cursor is the last post ID: page 2 is "posts with ID less than X". New posts have larger IDs, so they never appear in later pages; they appear in the next refresh at the top.

A ranked feed is not sorted by ID, so "less than X" does not work. The usual solution is a **ranked snapshot**: when the user starts a scroll session, the server ranks a batch of candidates once, stores the ordered list in a cache under a session ID for about 30 minutes, and the cursor encodes `(session_id, position)`. Each later page is a slice of the same list, so the order is stable. When the snapshot runs out or expires, the server ranks the next batch excluding posts already shown (tracked as a small "seen" set for the session).

The simulation below shows the merge of pushed and pulled lists, the offset bug, the ID cursor, and the ranked snapshot:

```js title="feed-page.js"
// Merge, rank and paginate a home feed. Post IDs grow with time (Snowflake-style).
const pushed = [118, 112, 109, 104, 101, 97, 93];         // precomputed timeline, newest first
const celebLists = { star: [116, 103, 95], athlete: [110, 99] }; // pulled on read
const muted = new Set([104]);                              // viewer muted this post's author

// 1. Merge the sorted lists (each newest first) and drop what the viewer must not see.
function merge(lists) {
  const out = [], idx = lists.map(() => 0);
  for (;;) {
    let best = -1;
    lists.forEach((l, i) => {
      if (idx[i] < l.length && (best < 0 || l[idx[i]] > lists[best][idx[best]])) best = i;
    });
    if (best < 0) return out;
    out.push(lists[best][idx[best]++]);
  }
}
let feed = merge([pushed, ...Object.values(celebLists)]).filter((id) => !muted.has(id));
console.log("merged:", feed.join(" "));

// 2. Offset pagination breaks when new posts arrive between page requests.
const offsetPage = (all, offset, limit) => all.slice(offset, offset + limit);
const cursorPage = (all, beforeId, limit) => all.filter((id) => id < beforeId).slice(0, limit);
const page1 = offsetPage(feed, 0, 4);
console.log("page 1:", page1.join(" "));
feed = [121, 120, ...feed];                                // two new posts arrive
console.log("offset page 2:", offsetPage(feed, 4, 4).join(" "),
  "<- repeats", page1.slice(-2).join(" "));
console.log("cursor page 2:", cursorPage(feed, page1.at(-1), 4).join(" "),
  "  (cursor = before", page1.at(-1) + ")");

// 3. A ranked feed is not in ID order, so the cursor points into a saved ranking.
const engagement = { 121: 3, 120: 40, 118: 5, 116: 900, 112: 2, 110: 300, 109: 8 };
const score = (id) => Math.log1p(engagement[id] ?? 0) - 0.15 * (121 - id); // popularity - age
const snapshot = feed.slice(0, 7).sort((a, b) => score(b) - score(a) || b - a);
console.log("ranked snapshot:", snapshot.join(" "));
const sessions = new Map([["s1", snapshot]]);              // kept for ~30 min in a cache
const rankedPage = (session, pos, limit) => sessions.get(session).slice(pos, pos + limit);
console.log("ranked page 1:", rankedPage("s1", 0, 3).join(" "), " next cursor s1:3");
console.log("ranked page 2:", rankedPage("s1", 3, 3).join(" "), " next cursor s1:6");
```

```output
merged: 118 116 112 110 109 103 101 99 97 95 93
page 1: 118 116 112 110
offset page 2: 112 110 109 103 <- repeats 112 110
cursor page 2: 109 103 101 99   (cursor = before 110)
ranked snapshot: 116 110 120 121 118 109 112
ranked page 1: 116 110 120  next cursor s1:3
ranked page 2: 121 118 109  next cursor s1:6
```

Follow it in order:

1. The merge combines the pushed timeline with two celebrity lists into one newest-first list, and removes post 104, whose author the viewer muted. The muted post was still in the pushed timeline; filtering on read is what keeps it out.
2. Page 1 shows posts 118, 116, 112 and 110. Then posts 121 and 120 arrive.
3. Offset pagination asks for items 4 to 7 of the new list and gets 112 and 110 again: the two new posts pushed everything down two places.
4. Cursor pagination asks for posts older than 110 and gets 109, 103, 101 and 99: no repeats, nothing skipped. The two new posts will be at the top of the next refresh.
5. The ranked feed scores the newest seven posts by engagement minus an age penalty, which puts the very popular 116 and 110 first and pushes the low-engagement but newer 112 to the end. The cursor `s1:3` then points into the saved ranking, so page 2 continues the same order even though no IDs are compared.

Encode cursors as opaque strings (for example base64 of a small JSON object with a signature) so clients cannot construct or tamper with them, and so the server can change their contents later ([[d6-pagination-consistency]]).

### Freshness: showing new posts

Two mechanisms tell the user new posts exist. On refresh, the client calls the feed endpoint without a cursor and gets the newest page. While the user is reading, the client can poll a cheap endpoint ("are there posts newer than ID X?", answered from the timeline head) every minute, or the server can push a hint over an existing real-time connection. Either way, new posts are shown behind a "new posts" banner the user taps, never inserted into the list being read.

```quiz
Q: A ranked feed uses the cursor "last post ID shown; next page = posts with smaller IDs". Users report that scrolling down shows posts they never saw ranked on page 1 but that are much older than posts they did see, and that some good recent posts never appear. Why?
- [ ] The ranker is non-deterministic, so the same request gives different orders
- [x] Ranked order is not ID order, so "IDs smaller than the last shown" skips every candidate newer than that post that had not been shown yet
- [ ] Offset pagination would fix it because offsets do not depend on IDs
- [ ] The timeline cache is too short, so recent posts were trimmed
> The last post on a ranked page might be old (it ranked high because of engagement). Using its ID as a boundary discards every newer candidate that had not yet appeared, so good recent posts vanish, and the next page is drawn only from older posts. The fix is a cursor into a saved ranked snapshot (session and position), or a seen-set. Offsets also break, because the ranking changes between requests and new posts shift positions.
```

## Scaling and bottlenecks

The design grows in stages; each stage is triggered by a specific bottleneck.

| Stage | Design | What breaks next |
|---|---|---|
| 1. Start | One relational database; feed = pull query with a join | Query cost grows with follows and data size; slow for heavy users |
| 2. Cache reads | Post cache and following-list cache; pull merge in the feed service | Read fan-out: hundreds of partition reads per feed load at peak |
| 3. Push | Fan-out workers write timelines into a sharded in-memory store via an event log | Celebrity posts stall the fan-out fleet; memory grows with users |
| 4. Hybrid | Celebrities pulled at read time; timelines only for active users; lanes for big fan-outs | Hot celebrity keys and viral posts; ranking cost |
| 5. Ranked and global | Staged ranking with a feature store; replicated hot lists; regional caches | Cross-region freshness; cost of memory and ranking compute |

Specific bottlenecks and their remedies:

- **Timeline memory.** Cap timelines, keep them only for users active in the last few weeks, store compact ID lists, and shard by `user_id` ([[d5-sharding]]).
- **Fan-out throughput.** Partition the event log so workers scale horizontally; batch writes per shard; split huge jobs into chunks.
- **Follow-graph reads.** Fan-out reads follower lists in pages; keep the graph in a store partitioned by `user_id` with both directions materialised.
- **Hydration.** Batched multi-gets; replicate hot post entries; keep post objects small (no counts inside).
- **Multi-region.** Each region runs feed services and timeline caches for its users. Posts replicate between regions asynchronously, and each region runs its own fan-out for its own users' timelines. A follower in another region sees a post after replication lag plus fan-out lag, which the freshness requirement of "seconds" tolerates ([[d7-multi-region]]).

## Failure handling

**A timeline cache node fails.** The users whose timelines lived there miss. If each miss triggers a full rebuild (a pull over all followees), the posts store suddenly receives a large burst of heavy reads: with 100,000 feed loads per second and one of 50 nodes lost, about 2,000 rebuilds per second, each touching hundreds of partitions. Protect it: serve a degraded feed (celebrity lists and the latest posts of the top few followees) while a rate-limited background job rebuilds timelines; replicate cache shards so a replica takes over; coalesce concurrent rebuilds for the same user. Never let rebuilds run unbounded.

**Fan-out workers fall behind.** Feeds still load, but new posts appear late. Monitor **fan-out lag** (time from post to last timeline write) as a service level indicator. Scale workers from the log's backlog; the log retains events, so nothing is lost while workers catch up ([[d5-load-buffering]]).

**The event log is unavailable.** The outbox pattern keeps post-created events in the posts database until the log returns, so posting still works and fan-out resumes later. Without an outbox, the post service must fail the post or risk posts that never reach followers.

**The posts store is degraded.** Feeds whose candidates are cached still render from the post cache; hydration misses return posts as "unavailable" placeholders or are dropped from the page. New posts fail, which is visible but contained.

**The ranker is down or slow.** The feed service times out the ranking call (for example after 60 ms) and returns the candidates in chronological order.

**A post is deleted.** Its ID remains in millions of timelines. Mark the post deleted in the posts store and cache (a tombstone), and filter on hydration, so it disappears from every feed within the post cache's refresh time. Optionally, a background job removes the ID from timelines; it is not required for correctness.

**A user unfollows or blocks someone.** Their timeline still contains the old followee's posts. Filter by the current following and block lists on read (both cached per user), and let the old IDs age out.

## Trade-offs

| Decision | Option A | Option B | Choose A when | Choose B when |
|---|---|---|---|---|
| Fan-out | Push (precomputed timelines) | Pull (merge on read) | Read-heavy, bounded follower counts | Write-heavy, few readers, or small scale |
| Celebrity handling | Hybrid: pull above a threshold | Push to active followers only | Very skewed graph, strict fan-out capacity | Celebrity freshness matters most and active followers are a small share |
| Timeline store | Compact ID lists in memory | Sorted sets with scores | Memory cost dominates | Need idempotent inserts and re-scoring in place |
| Feed order | Chronological | Ranked (staged ML) | Predictability, simple pagination, low cost | Users follow many accounts; engagement matters |
| Pagination | ID cursor | Ranked snapshot cursor | Chronological feed | Ranked feed |
| Counts | Sharded counters, approximate in real time | Single counter row | Viral posts possible | Low traffic per item |
| Consistency of deletes and blocks | Filter on every read | Remove from timelines | Always required for correctness | As an addition, to save filtering work |

On the five axes the module uses: push gives the lowest read latency but costs memory and write throughput and is eventually consistent; pull is consistent and cheap to store but slow and fragile under load; the hybrid has the best latency and cost at scale but the highest complexity, and its failure mode (hot celebrity keys) needs explicit protection.

## A 45-minute interview walkthrough

**Minutes 0-5: requirements.** Ask: one-directional follows or mutual friends? Chronological or ranked? How many users, how many posts a day, how many follows per user, and what is the largest follower count? How fresh must posts be? Then state: post, follow, home feed with pagination, counts; feed p99 under 200 ms, freshness within seconds, availability over consistency, and the skew.

**Minutes 5-10: estimates.** "300 million daily users loading 10 times a day is 35,000 feed reads per second, 100,000 at peak. 500 million posts a day is 6,000 posts per second. If I push every post to 200 followers, that is 1.2 million timeline writes per second. Caching 800 IDs for each daily user is about 2 TB of raw IDs, more with overhead, so a sharded in-memory cluster."

**Minutes 10-15: API and data model.** Write post, feed with an opaque cursor, follow and unfollow. Sketch posts partitioned by author with time-ordered IDs, the follow graph in both directions, separate counters, and the timeline as a derived cache.

**Minutes 15-22: high-level design.** Draw the diagram: post service, posts store, event log, fan-out workers, timeline cache, feed service, post cache, ranker. Walk the write path to the log, the asynchronous fan-out, and the read path.

**Minutes 22-40: deep dives.** Start with fan-out: compare push and pull with the numbers, then raise the celebrity problem yourself ("one account with 50 million followers is 50 million writes; at a million writes a second that's nearly a minute of the whole fleet"), and present the hybrid with its threshold, the read-time merge and hot-key replication. Then pagination and ranking: why offsets repeat posts, ID cursors for chronological feeds, ranked snapshots for ranked ones, and the staged ranking pipeline with its latency budget.

**Minutes 40-45: failures and wrap-up.** Cache node loss and rebuild storms, fan-out lag, ranker fallback, delete and block filtering. Close with what you would build first (push plus filtering) and what you would add at the next order of magnitude (hybrid, ranking, regions).

At mid-level, a clear push-versus-pull comparison and the hybrid are a good result. At senior level, interviewers expect you to quantify the fan-out, raise the celebrity problem and hot keys unprompted, handle pagination of a ranked feed, and discuss what happens when the cache is lost.

## Common mistakes

- **Designing the feed as a SQL join at read time and stopping there.** It works for a demo; at scale each feed load touches hundreds of partitions. Present it as the starting point, then explain why you move on.
- **Pushing to every follower of every account.** One celebrity post becomes tens of millions of writes and delays everyone else's posts. Always address skew.
- **Treating the timeline cache as the source of truth.** It is derived and can be lost; posts and the follow graph are the truth, and the design needs a rebuild path.
- **Storing full posts in each timeline.** It multiplies storage by the follower count and makes edits and deletes impossible to apply. Store IDs; hydrate on read.
- **Offset pagination.** New posts shift positions and users see repeats; use cursors.
- **Filtering blocks and deletes only during fan-out.** Timelines keep stale IDs; filter on every read.
- **Unbounded rebuilds after a cache failure.** The rebuild storm overloads the posts store; rate-limit and degrade.
- **Updating counts in the post row.** Viral posts make that row hot and invalidate the post cache constantly; keep sharded counters separately.

## Interview perspective

**"Push or pull?"** A strong answer compares cost per post and cost per feed load with numbers, explains why the follow graph's skew matters, and lands on the hybrid with a justified threshold rather than reciting it.

**"A celebrity with 50 million followers posts. Walk me through what happens."** Show the write cost and the delay it causes in a shared queue, then the hybrid path: the post goes to the celebrity's recent list; followers' feed services pull and merge it. Then address the read hot key and the counters.

**"How do you paginate a ranked feed?"** Explain why ID cursors and offsets both fail, then describe a ranked snapshot per session with an opaque cursor and a seen-set for continuation.

**"How do you rank without blowing the latency budget?"** Staged ranking: cheap candidate generation, filtering, light ranker, heavy model on a few hundred items, precomputed features, a fallback to chronological on timeout.

**"What happens if the timeline cache loses a node?"** Rebuild from the source of truth, rate-limited, with a degraded feed meanwhile; replicas to avoid it in the first place.

**Follow-ups interviewers push on:** private accounts (push only to approved followers; check visibility on read); editing a post (posts are referenced by ID, so editing the post row is enough); muting a word (filter on read); a "friends" network with mutual connections and a cap (push for everyone); showing the post to the author immediately (client-side insertion); counting views (asynchronous events and approximate counts, as in [[d10-url-shortener]]'s analytics).

> [!INTERVIEW] What a strong answer sounds like
> "Pushing is cheap for the median author, about 200 writes, but the top accounts have tens of millions of followers. At a million writes a second, one of their posts monopolises fan-out for most of a minute. So I'll push for accounts under roughly a million followers and pull the rest at read time. Each user follows only a few such accounts, so the merge adds a handful of lookups, and I'll replicate those celebrity lists because every feed load reads them."

## Practice

### Easy: fan-out arithmetic

A network has 50 million daily users and 20 million posts a day. Authors average 150 followers. (1) What is the average timeline-write rate under pure push? (2) If the fan-out fleet can sustain 200,000 writes per second, how long does a post from an account with 8 million followers occupy the whole fleet?

> [!HINT] Approach and solution
> (1) 20 million ÷ 86,400 ≈ 231 posts per second; × 150 ≈ 35,000 timeline writes per second on average. (2) 8,000,000 ÷ 200,000 = 40 seconds with no other traffic. With the normal 35,000 per second also running, only 165,000 per second are spare, so about 48 seconds, during which every other post in the same queue waits. This account should be pulled, or its fan-out put in a separate lane.

### Medium: the cold-cache incident

The timeline cache has 40 shards with no replicas. One shard's machine dies during peak (100,000 feed loads per second spread evenly). A rebuild reads the user's 200 followees' latest posts: 200 partition reads, about 150 ms. The posts store comfortably serves 4 million partition reads per second and is already at 2.5 million. (1) What load do unbounded rebuilds add? (2) Design the mitigation.

> [!HINT] Approach and solution
> (1) One shard is 1/40 of users, so about 2,500 feed loads per second miss; each rebuild is 200 reads, adding 500,000 reads per second at first, raising the store to 3 million. That fits on paper, but retries and users refreshing an empty feed multiply it, and each user's repeated loads trigger repeated rebuilds unless coalesced. (2) Coalesce: one rebuild per user at a time, with other requests waiting for it or getting the degraded feed. Rate-limit rebuilds to a budget (for example 300,000 extra reads per second) and serve a degraded feed above it: celebrity lists plus the newest posts of the 20 most-interacted-with followees. Write rebuilt timelines back as they finish so the miss rate falls quickly. Long term: replicate shards so a replica takes over in seconds.

### Hard: design a mutual-friends feed with groups

A network has mutual friendships capped at 5,000, plus public "groups" that anyone can join, with up to 20 million members. Posts in groups appear in members' feeds. Users read their feed 15 times a day and the feed is ranked. Design fan-out, ranking candidates and pagination, and explain how deleting a group post works.

> [!HINT] Approach and solution
> Friend posts: push to all friends, since the 5,000 cap bounds fan-out at 5,000 writes. Group posts: treat large groups like celebrities. Groups above a threshold (say 100,000 members) are pulled: each group keeps a recent-posts list, and each user's feed service reads the lists of the groups they belong to. Users in hundreds of groups would make this costly, so cap the number of groups pulled per feed load to the ones the user interacts with most, and push small-group posts normally. Candidates: pushed timeline + pulled group lists, filtered, then staged ranking. Pagination: ranked snapshot per session with a cursor `(session, position)` and a seen-set. Deleting a group post: tombstone the post in the store and post cache; hydration filters it out within the cache refresh time; removing IDs from pushed timelines is an optional cleanup. Also check membership on read so a user who leaves a group stops seeing its posts immediately.

## Quick revision {#quick-revision}

- Requirements: post, follow, home feed (chronological or ranked) with pagination, counts; p99 under 200 ms; freshness in seconds; availability over consistency; extreme skew.
- Estimates (300M DAU, 10 loads/day, 500M posts/day, 200 followers): ~35k feed reads/s (100k peak), ~6k posts/s, ~1.2M push writes/s, 2M hydrations/s at peak, ~2 TB raw timeline IDs (several times more in memory).
- Data: posts partitioned by author with time-ordered IDs; follow graph in both directions; counters separate; timeline = derived, capped list of IDs per active user.
- Pull: cheap writes, fresh, slow and tail-heavy reads. Push: one-key reads, write cost = followers, fan-out lag, memory. Hybrid: push most, pull celebrities.
- Fan-out workers: consume from a log, page through followers, batch by shard, at-least-once with idempotent inserts, skip inactive users, cap the list.
- Celebrity problem: one post = tens of millions of writes; in a shared queue it delays everyone (30M at 600k/s = 50 s). Threshold with hysteresis; separate lanes; push to active followers as a variant.
- Hot keys: replicate celebrity lists and viral posts; coalesce misses; shard counters.
- Ranking: candidates, filter, light rank, heavy rank, diversity; precomputed features; chronological fallback on timeout.
- Pagination: offsets repeat or skip; ID cursor for chronological; ranked snapshot `(session, position)` for ranked; opaque cursors; "new posts" banner.
- Failures: cache loss means rate-limited rebuilds plus a degraded feed; fan-out lag is an SLI; outbox for events; tombstones and read-time filtering for deletes and blocks.

## Key takeaways {#key-takeaways}

- A feed's cost is paid either when posts are written (push) or when feeds are read (pull); the follow graph's skew decides the mix.
- Push suits the bulk of authors, but a handful of accounts with enormous followings must be pulled at read time, or their posts monopolise fan-out and delay everyone.
- The precomputed timeline is a cache of IDs, not the source of truth: it must be capped, filtered on read, and rebuildable without a stampede.
- Ranked feeds need staged ranking with precomputed features, and a cursor into a saved ranking rather than an ID boundary or an offset.
- Hot keys move rather than vanish: after fixing the write storm, protect celebrity lists, viral posts and counters on the read side.
- In the interview, let the numbers lead you to the celebrity problem and say what changes at the next order of magnitude.
