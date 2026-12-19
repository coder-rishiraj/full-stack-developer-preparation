---
summary: Design a real-time leaderboard for a game with tens of millions of players that shows the global top 100, each player's exact rank and the players around them, updated within a second of every match. The lesson covers requirements, estimates, API, data model and architecture, then goes deep on sorted sets and rank queries, on sharding, top-K and global merges, and on seasons, ties and anti-cheat, with runnable simulations including a skip list with rank spans.
difficulty: advanced
minutes: 105
objectives:
  - Gather requirements for a game leaderboard and estimate update rate, read rate and memory from stated assumptions
  - Explain how a sorted set built on a skip list with spans answers rank, top-K and "around me" queries in logarithmic time
  - Shard a leaderboard that outgrows one node and compute global top-K and global rank with scatter-gather merges or histograms
  - Design seasons, tie-breaking rules and server-side anti-cheat checks, and keep the leaderboard rebuildable from a durable source of truth
  - Present the whole design, its failures and its trade-offs in a 45-minute interview
---

## Introduction

Competitive games show players where they stand: "You are #48,826 of 20 million", "Top 100 this season", "3 places behind your friend Bo". After every match, a player's score changes, and they expect the board to reflect it almost at once. The difficulty is not storing scores; a table with a player id and a number is trivial. The difficulty is answering **"what is my rank?"** quickly when millions of scores change every minute. In a plain database, rank means counting how many players have a higher score, which is a scan or an index range count over millions of rows for every request, and it gets slower as the game grows.

A **real-time leaderboard** is a service that keeps players ordered by score at all times so that four queries are fast: update a score, read the top N, read a player's rank, and read the players just above and below someone. The standard tool is a **sorted set**, a data structure that keeps members ordered by score and can tell any member's position in logarithmic time. Redis offers one as a built-in type, which is why "use Redis sorted sets" is the usual first answer in interviews. A good answer goes further: why a sorted set can answer rank quickly, what to do when one node is not enough, and how to handle seasons, ties and cheaters.

An everyday picture: a marathon's results board. Runners cross the line and the board inserts each one in order; anyone can ask "what place did number 4,312 finish?" and get an answer at once, without recounting everyone. The analogy holds for ordered insertion and instant rank lookup. It breaks in one important way: marathon times are final, while game scores keep changing, so the board must move a player from one position to another thousands of times per second.

This lesson follows the fixed D10 structure. Its deep dives are the three nested concepts: sorted sets and rank queries; sharding, top-K and global merges; and seasons, ties and anti-cheat.

## Before you start

- [[d5-key-value]] and [[d5-caching]] introduce in-memory stores like Redis, where leaderboards usually live.
- [[d5-sharding]] and [[d4-hot-partitions]] explain splitting data across nodes and what happens when one part gets most of the traffic.
- [[d4-idempotency]] explains why repeated score submissions must not add points twice.
- [[d5-event-streaming]] covers the event log that carries match results to the leaderboard.
- [[d10-rate-limiter]] designs the per-player limits reused in anti-cheat checks.
- Familiarity with binary search trees and their O(log n) operations helps with the skip list section.

## Requirements

### Functional requirements

1. **Update score**: after a match, add points to a player's score (or set a new best score, depending on the game).
2. **Top N**: show the top 100 (paged further on request) of a leaderboard.
3. **My rank**: show a player's exact rank and score.
4. **Around me**: show the 5 players above and below a player.
5. **Multiple boards**: global, per region, per season, and a friends board.
6. **Seasons**: boards reset on a schedule; final standings are archived and rewards granted.

Out of scope unless asked: matchmaking, the game itself, payments for rewards.

### Non-functional requirements

| Requirement | Target | Why |
|---|---|---|
| Freshness | A finished match appears on the board within about 1 s | Players check right after a match |
| Read latency | Top N and my rank under 50 ms at p99 | Shown on the end-of-match screen |
| Correctness | Exact ranks for the top 10,000; approximate ranks (for example "top 12%") acceptable below that if needed | Prizes depend on top ranks; nobody checks rank 3,104,229 against 3,104,231 |
| Integrity | Scores come only from validated match results; no double counting | Cheating and replays ruin competitive games |
| Durability | Losing the in-memory board must not lose scores | The board can be rebuilt; the history cannot |
| Availability | Reads keep working if updates are delayed | A slightly stale board is better than none |

The correctness row is a choice worth saying aloud in an interview: being exact everywhere is expensive at scale, and most products only need exactness near the top.

## Scale estimates

Assumptions:

- 100 million registered players, 20 million daily active players.
- Each active player finishes 10 matches a day, and each match updates the player's score once.
- Each active player views a leaderboard screen 20 times a day; a view reads the top 100 and the player's own rank and neighbours.
- Peak traffic is 5x the average (evenings, weekend events).
- A sorted-set entry costs roughly 100 bytes of memory including member id and structure overhead. This is an order-of-magnitude figure; the exact number depends on the store, its encoding and the id length.

**Updates.** 20 × 10⁶ × 10 = 200 million per day; 200 × 10⁶ / 86,400 ≈ **2,300 per second** on average and about **12,000 per second** at peak.

**Reads.** 20 × 10⁶ × 20 = 400 million views per day ≈ 4,600 per second, **23,000 per second** at peak. Each view is 2-3 operations (top 100, rank, neighbours), so up to about 70,000 operations per second at peak. The top-100 part is identical for everyone and can be cached for a second or two, which removes a third of the load.

**Memory.** One global all-time board for 100 million players: 100 × 10⁶ × 100 B = **10 GB**. A seasonal board only holds players who played this season, say 40 million: 4 GB. Regional boards hold the same players split up, another 4 GB. All of it fits in the memory of one large server.

**What this means.** Memory is not the problem. The question is throughput and availability: a single Redis instance executes commands on one thread and can typically handle on the order of 100,000 simple operations per second, depending on hardware and command mix. Our peak of 12,000 updates plus about 50,000 uncached reads fits on one primary with replicas for reads, with modest headroom. At 10x the players, or with heavier commands, it would not, which is when the sharding deep dive matters. Saying "one node is enough today; here is what I would do at 10x" is a stronger answer than sharding by reflex.

## API

```http
POST /v1/matches/{matchId}/results          (called by game servers, not clients)
{ "season": "2024-s3", "results": [ { "playerId": "p_9f2", "points": 30 },
                                     { "playerId": "p_771", "points": -12 } ],
  "durationSec": 612, "signature": "..." }
200 OK  { "applied": 2 }

GET /v1/leaderboards/{board}/top?limit=100&offset=0
GET /v1/leaderboards/{board}/players/{playerId}            → { rank, score, percentile }
GET /v1/leaderboards/{board}/players/{playerId}/around?n=5
GET /v1/leaderboards/{board}/friends/{playerId}
```

Three choices matter. Scores are written by **game servers**, never by game clients, because anything a client sends can be forged. The write is keyed by **match id**, which makes it idempotent: a game server retrying after a timeout cannot add points twice. And `board` is a name such as `global:2024-s3` or `eu:2024-s3`, so seasons and regions are separate boards rather than filters on one board.

## Data model

| Store | Key | Fields | Role |
|---|---|---|---|
| `match_results` (durable database) | match_id | season, players, points per player, duration, game server id, created_at | Source of truth; append-only |
| `player_scores` (durable database) | (season, player_id) | score, matches played, last_match_at, updated_at | Durable current score; rebuild source |
| Sorted set per board (in memory) | board name | member = player id, score = sort key | Ranks, top N, neighbours |
| `player_profiles` (database plus cache) | player_id | display name, avatar, region, flags (banned, shadow-banned) | Decorates leaderboard rows |
| `season_archive` | (season, rank range) | final standings snapshot | Rewards, history pages |

The important design rule: **the in-memory sorted set is derived data.** It can be rebuilt from `player_scores`, which can be rebuilt from `match_results`. That is what lets us keep the fast part in memory without losing anything if it crashes.

## High-level design

```mermaid title="Leaderboard: validated results become durable scores, then sorted-set updates"
flowchart LR
  GS[Game servers] --> SS[Score service]
  SS --> V{"Valid and not seen before?"}
  V -- yes --> DB[("Match results and player scores")]
  V -- no --> RV[Review queue]
  DB --> LOG[["Score change events"]]
  LOG --> UPD[Leaderboard updaters]
  UPD --> ZS[("Sorted sets: global, regional, seasonal")]
  C[Game clients] --> API[Leaderboard API]
  API --> CA[Top-N cache]
  API --> ZS
  API --> PR[("Player profiles")]
```

What to notice: writes and reads take different paths. Writes go through validation and a durable store first, then reach the sorted sets through an event log, so a slow or restarting leaderboard node never loses a match result. Reads touch only the sorted sets, a small cache and profiles, so they stay fast even if the write path is backed up.

One match, step by step:

1. The game server finishes match `m-88412` and posts signed results for its players.
2. The score service verifies the signature, checks the match id has not been applied, runs sanity checks (next sections), and in one transaction inserts the match result and updates each player's season score.
3. A change event per player (`p_9f2, 2024-s3, new score 1530`) goes to the event log, partitioned by player id so each player's updates stay in order.
4. A leaderboard updater consumes the event and runs `ZADD` on every board the player belongs to (global season board, regional board). It sets the absolute score from the event rather than incrementing, so replaying an event is harmless.
5. The player's end-of-match screen calls the API, which runs `ZREVRANK` and `ZRANGE ... REV` on the sorted set, joins display names from the profile cache, and returns within milliseconds. The top 100 comes from a cache refreshed every second.

### Why each component exists

| Component | Why it exists |
|---|---|
| Score service | One place to authenticate game servers, validate results and deduplicate by match id |
| Durable store | Source of truth; survives the loss of every in-memory node |
| Event log | Decouples the write path from leaderboard nodes; allows replay and rebuilds |
| Updaters | Apply score changes to every relevant board idempotently |
| Sorted sets | Ranked queries in O(log n) |
| Top-N cache | The most-read result is the same for everyone |
| Profiles | Names and avatars are not stored in the sorted set, which holds only ids |

## Sorted Sets & Rank Queries {#d10-leaderboard-sorted-set}

A **sorted set** is a collection of unique members, each with a numeric score, kept in order of score. It supports adding or updating a member, removing it, reading the member at any position, and finding any member's position (its **rank**), all in O(log n) time. This section explains why ordinary structures fall short, how the skip list behind Redis sorted sets answers rank queries, and which commands map to which leaderboard queries.

### Why not a database index or a heap?

A relational table with an index on score can return the top 100 fast: walk the index from the top. Rank is the problem. `SELECT COUNT(*) FROM scores WHERE score > 1530` must count every index entry above 1530; for a player at rank 10 million, that is 10 million entries per request. B-tree indexes in common databases do not store subtree counts, so they cannot skip counting. Caching ranks does not help either, because every score change can shift the rank of millions of players.

A heap gives the maximum quickly but cannot tell anyone's rank or list neighbours. A sorted array gives rank by binary search, but inserting into the middle moves on average half the array. A balanced binary search tree **augmented with subtree sizes** (an order-statistic tree) does give O(log n) rank, and is one valid answer. Redis uses a different structure with the same complexity and simpler code: a skip list with spans.

### Skip lists with spans

A **skip list** is a sorted linked list with express lanes. Level 0 links every element in order. Each element is also promoted to level 1 with probability p (Redis uses 1/4), to level 2 with probability p², and so on. Higher levels link fewer elements and therefore skip further. A search starts at the highest level, moves right while the next element is still before the target, then drops a level, like taking an express train to the right neighbourhood and then the local train. The expected number of steps is O(log n), and insertion only needs to splice links on the levels the new element occupies, with no rebalancing.

To answer rank, each link also records its **span**: how many level-0 elements it jumps over. While searching for a member, add up the spans of every link you follow; when you arrive, the sum is the member's position. Insertion and deletion update spans on the path they already walk, so they stay O(log n).

Redis's sorted set pairs this skip list with a **hash table** from member to score. "What is Bo's score?" is an O(1) hash lookup; "what is Bo's rank?" uses the score to search the skip list. Small sorted sets are stored in a compact array encoding (listpack, in recent Redis versions) and converted to the skip list once they pass configured thresholds (128 entries by default), because for small sizes a linear scan is faster and uses less memory.

```mermaid title="A skip list with spans: follow links from the top, summing spans to get rank"
flowchart LR
  H2["head L2"] -- "span 3" --> C2["cy L2"]
  C2 -- "span 3" --> N2["null"]
  H1["head L1"] -- "span 1" --> A1["ana L1"]
  A1 -- "span 2" --> C1["cy L1"]
  C1 -- "span 2" --> E1["eve L1"]
  H0["head L0"] --> A0["ana 990"]
  A0 --> B0["bo 950"]
  B0 --> C0["cy 900"]
  C0 --> D0["dee 870"]
  D0 --> E0["eve 820"]
```

To find eve's rank, start at the top lane: head to cy (span 3, total 3), cy's next top link is null, so drop a level; cy to eve (span 2, total 5). Eve is fifth, found in two hops instead of walking five elements. With millions of elements the saving is the difference between thousands of steps and a few dozen.

### Hands-on: a sorted set with rank

The program builds a sorted set with spans, loads 100,000 random players plus three named ones, and answers the four leaderboard queries. Ties are broken by member id in ascending order, as Redis orders equal scores lexicographically by member. At the end it checks every rank against a full sort.

```js title="sorted-set.js"
// A sorted set like the one behind a leaderboard: a skip list whose links remember how
// many entries they jump over ("span"), plus a hash map from player to score. Spans make
// "what is my rank?" O(log n) instead of a scan. Higher score ranks first; equal scores
// are ordered by player id, as Redis orders equal scores by member.
let seed = 2024;
function rand() {                                      // mulberry32: small seeded PRNG
  let t = (seed = (seed + 0x6d2b79f5) | 0);
  t = Math.imul(t ^ (t >>> 15), t | 1);
  t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
  return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
}
const MAX_LEVEL = 16;

class SortedSet {
  constructor() {
    this.head = { next: Array(MAX_LEVEL).fill(null), span: Array(MAX_LEVEL).fill(0) };
    this.level = 1; this.size = 0; this.scores = new Map();
  }
  // true when entry (s1, m1) must come before (s2, m2): higher score, then smaller id
  static before(s1, m1, s2, m2) { return s1 > s2 || (s1 === s2 && m1 < m2); }

  add(member, score) {                                  // like ZADD: insert or update
    if (this.scores.has(member)) this.remove(member);
    const update = [], rank = [];
    let x = this.head;
    for (let i = this.level - 1; i >= 0; i--) {
      rank[i] = i === this.level - 1 ? 0 : rank[i + 1];
      while (x.next[i] && SortedSet.before(x.next[i].score, x.next[i].member, score, member)) {
        rank[i] += x.span[i]; x = x.next[i];
      }
      update[i] = x;
    }
    let lvl = 1;
    while (lvl < MAX_LEVEL && rand() < 0.25) lvl++;    // Redis also uses p = 1/4
    for (let i = this.level; i < lvl; i++) {
      rank[i] = 0; update[i] = this.head; this.head.span[i] = this.size;
    }
    this.level = Math.max(this.level, lvl);
    const node = { member, score, next: [], span: [] };
    for (let i = 0; i < lvl; i++) {
      node.next[i] = update[i].next[i];
      update[i].next[i] = node;
      node.span[i] = update[i].span[i] - (rank[0] - rank[i]);
      update[i].span[i] = rank[0] - rank[i] + 1;
    }
    for (let i = lvl; i < this.level; i++) update[i].span[i]++;
    this.scores.set(member, score); this.size++;
  }

  remove(member) {
    const score = this.scores.get(member);
    const update = [];
    let x = this.head;
    for (let i = this.level - 1; i >= 0; i--) {
      while (x.next[i] && SortedSet.before(x.next[i].score, x.next[i].member, score, member)) {
        x = x.next[i];
      }
      update[i] = x;
    }
    const target = x.next[0];
    for (let i = 0; i < this.level; i++) {
      if (update[i].next[i] === target) {
        update[i].span[i] += target.span[i] - 1;
        update[i].next[i] = target.next[i];
      } else update[i].span[i]--;
    }
    this.scores.delete(member); this.size--;
  }

  rank(member) {                                        // like ZREVRANK, 0-based
    const score = this.scores.get(member);
    let x = this.head, r = 0, steps = 0;
    for (let i = this.level - 1; i >= 0; i--) {
      while (x.next[i] && (SortedSet.before(x.next[i].score, x.next[i].member, score, member) ||
        x.next[i].member === member)) {
        r += x.span[i]; x = x.next[i]; steps++;
        if (x.member === member) return { rank: r - 1, steps };
      }
    }
  }

  range(start, stop) {                                  // like ZRANGE key start stop REV
    const out = [];
    let x = this.head.next[0], i = 0;
    while (x && i <= stop) { if (i >= start) out.push(`${i + 1}. ${x.member} ${x.score}`); x = x.next[0]; i++; }
    return out;
  }
}

const lb = new SortedSet();
for (let i = 0; i < 100000; i++) lb.add('p' + i, Math.floor(rand() * 1000000));
lb.add('ana', 999990);
lb.add('bo', 512345);
lb.add('cy', 999990);                                  // same score as ana
console.log('players:', lb.size, ' skip-list levels:', lb.level);
console.log('top 5:\n  ' + lb.range(0, 4).join('\n  '));
let r = lb.rank('bo');
console.log(`bo: rank ${r.rank + 1}, found after ${r.steps} hops`);
lb.add('bo', lb.scores.get('bo') + 400000);            // like ZINCRBY
r = lb.rank('bo');
console.log(`bo after +400000: rank ${r.rank + 1}, found after ${r.steps} hops`);
const me = lb.rank('bo').rank;
console.log('around bo:\n  ' + lb.range(me - 2, me + 2).join('\n  '));

// Cross-check every rank against a plain sort.
const sorted = [...lb.scores].sort((a, b) => b[1] - a[1] || (a[0] < b[0] ? -1 : 1));
const ok = sorted.every(([m], i) => lb.rank(m).rank === i);
console.log('all ranks match a full sort:', ok);
```

```output
players: 100003  skip-list levels: 9
top 5:
  1. p36970 999996
  2. ana 999990
  3. cy 999990
  4. p29139 999990
  5. p27241 999981
bo: rank 48826, found after 48 hops
bo after +400000: rank 8674, found after 12 hops
around bo:
  8672. p10855 912374
  8673. p53652 912364
  8674. bo 912345
  8675. p98804 912339
  8676. p58613 912335
all ranks match a full sort: true
```

The output shows each leaderboard query at work. `range(0, 4)` is the top-five query. Ana and cy both have 999,990 and so does player p29139; they are ordered by member id, which is the tie behaviour you get from Redis whether you want it or not (the seasons section shows how to choose a fairer rule). Finding bo's rank among 100,003 players took 48 forward hops rather than 48,826 steps, and after the score increase only 12, because bo is now closer to the front. "Around me" is a rank lookup followed by a short range read. The final check confirms the spans stay correct through 100,000 inserts and an update. Change the promotion probability from `0.25` to `0.5` and the hop counts change while the ranks stay the same: p trades memory for search speed.

### Commands for each leaderboard query

| Leaderboard query | Redis command (version notes) | Cost |
|---|---|---|
| Set a score | `ZADD board score player` | O(log n) |
| Keep only the best score | `ZADD board GT score player` (GT since Redis 6.2) | O(log n) |
| Add points | `ZINCRBY board 30 player` | O(log n) |
| Top 100 | `ZRANGE board 0 99 REV WITHSCORES` (REV since 6.2; older code uses `ZREVRANGE`) | O(log n + 100) |
| My rank | `ZREVRANK board player` (`WITHSCORE` option since 7.2) | O(log n) |
| Around me | `ZREVRANK`, then `ZRANGE board r-5 r+5 REV` | O(log n + 11) |
| Players with score in a range | `ZCOUNT board min max` | O(log n) |
| Friends board | `ZMSCORE board f1 f2 ...` (since 6.2), then sort in the application | O(k) for k friends |
| Combine boards | `ZUNIONSTORE dest 2 a b AGGREGATE MAX` | O(n log n) over the inputs; offline only |

`ZREVRANK` returns a 0-based position, so display rank is the result plus one. Note that `ZINCRBY` is not idempotent: replaying the same event adds the points again. That is why the updater in the high-level design writes absolute scores computed by the durable store with `ZADD`, and why the deduplication by match id happens before the sorted set.

**Friends boards** deserve a separate word. A player has perhaps 50-500 friends. Keeping a sorted set per player would mean updating hundreds of sets on every score change. It is cheaper to compute on read: fetch the friends' scores with one `ZMSCORE` on the global board (or from the durable store), sort a few hundred numbers in memory, and cache the result briefly.

### Comparing structures for rank

| Structure | Update | Rank of a player | Top N | Memory | Choose this when... |
|---|---|---|---|---|---|
| Database index plus `COUNT(*)` | O(log n) | O(rank), a range count | Fast | On disk | Small games, or ranks needed rarely |
| Sorted array | O(n) | O(log n) | Fast | Compact | Read-only boards rebuilt periodically |
| Skip list or order-statistic tree | O(log n) | O(log n) | O(log n + N) | About 100 B per entry in practice | Live boards, the default |
| Counts per score value (Fenwick tree) | O(log S) | O(log S) | Needs a member index too | O(S) for S distinct scores | Integer scores in a bounded range, huge player counts |
| Periodic batch ranking | Minutes late | O(1) lookup of a precomputed rank | Fast | Small | Ranks outside the top, shown as "updated hourly" |

## Sharding, Top-K & Global Merge {#d10-leaderboard-sharding}

When one node cannot handle a leaderboard's update rate, its availability needs, or (rarely) its memory, the board must be split across nodes. **Sharding** a leaderboard is harder than sharding most data, because its main queries, top N and rank, are global by nature: they compare every player with every other player. This section compares ways to split a board and shows how to answer global queries from the pieces with **scatter-gather merges** and **histograms**.

### First, avoid needing it

Before sharding, use cheaper options:

- **Read replicas** take the read load; the primary only handles writes. Replicas are slightly behind, which is fine for a leaderboard.
- **Cache the top N** for a second; it is the hottest read and the same for everyone.
- **Split by natural dimension**: separate boards per season, region, platform or game mode. Each is a separate key that can live on its own node, and most players only look at their own.
- **Divisions or leagues**: many games put players in groups of 50-100 matched by skill, and the board players actually look at is their division's. Each division is a tiny sorted set, sharding is trivial, and the global board becomes a less important page that can be approximate.

Only when a single board's own write rate or size exceeds a node does it need splitting. In Redis Cluster, one key always lives in one hash slot on one node, so a single sorted set cannot be spread automatically; splitting it is an application design decision.

### Option 1: shard by score range

Shard 0 holds scores 0-999, shard 1 holds 1,000-4,999, shard 2 holds 5,000 and above, for example. Top N reads only the highest shard. A player's rank is their rank inside their shard plus the sizes of all higher shards, which each shard can report in O(1). Both queries are cheap.

The costs: score distributions are skewed (most players are in the low range), so ranges must be chosen and re-chosen to balance shards. A player whose score crosses a boundary must be moved: removed from one shard and added to another, two operations on two nodes that must not leave the player in both or neither. And the top shard holds the most competitive, most active players, so it can become the hot shard.

### Option 2: shard by player id

Hash the player id to choose a shard. Load spreads evenly and an update touches exactly one shard. The global queries become scatter-gather:

- **Global top K**: ask every shard for its own top K and merge. This is exact. The global top K players must each be in their own shard's top K, because a player who is not in their shard's top K has at least K players above them in that shard alone. The merge reads S × K entries for S shards, independent of the total number of players.
- **Global rank of a player**: ask every shard how many players have a higher score (`ZCOUNT board (score +inf`) and add the answers. Exact, but every rank query now costs S calls, and the answer mixes shards read at slightly different moments.
- **Around me** globally: find the global rank, then fetch candidates near that score from every shard and merge. Expensive; often replaced by "around me" within a division or region.

### Option 3: approximate rank from a histogram

Most players do not need an exact rank. "You are in the top 23%" or "rank about 1,204,000" is enough. A background job (or each updater) maintains a **histogram**: the number of players in each score bucket, for example every 100 points. Rank estimate = players in all higher buckets + an interpolated share of the player's own bucket. The histogram is a few hundred numbers, can be summed across shards cheaply, and can be cached by every API server. Use exact sorted-set ranks for the top 10,000 (one shard, or a dedicated "top" set holding only players above a threshold), and the histogram below.

### Hands-on: top-K merge, exact rank and histogram rank

The program spreads 200,000 players with skewed scores across 4 shards by hashed id, merges each shard's top 5 into a global top 5, computes one player's exact global rank by counting across shards, and estimates the same rank from a 100-bucket histogram.

```js title="sharded-leaderboard.js"
// A leaderboard too busy for one node, split by player id hash across 4 shards.
// Global top-K: ask every shard for its own top K and merge. Exact global rank: ask every
// shard how many players beat a score and add up. Approximate rank: one small histogram.
let seed = 99;
function rand() {
  let t = (seed = (seed + 0x6d2b79f5) | 0);
  t = Math.imul(t ^ (t >>> 15), t | 1);
  t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
  return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
}
const SHARDS = 4, K = 5;
const hash = (s) => [...s].reduce((h, c) => (Math.imul(h, 31) + c.charCodeAt(0)) >>> 0, 7);
const shards = [...Array(SHARDS)].map(() => new Map());       // player -> score

const players = 200000;
for (let i = 0; i < players; i++) {
  // Scores are skewed: most players are casual, few are very strong.
  const score = Math.floor(10000 * rand() ** 3);
  const id = 'p' + i;
  shards[hash(id) % SHARDS].set(id, score);
}
const byScore = (a, b) => b[1] - a[1] || (a[0] < b[0] ? -1 : 1);

// Global top K by scatter-gather: each shard returns only K entries.
const partial = shards.map((s) => [...s].sort(byScore).slice(0, K));
const merged = partial.flat().sort(byScore).slice(0, K);
const truth = shards.flatMap((s) => [...s]).sort(byScore).slice(0, K);
console.log('shard sizes:', shards.map((s) => s.size).join(', '));
console.log('top', K, 'merged:', merged.map(([p, s]) => `${p}:${s}`).join(' '));
console.log('same as a full sort:', JSON.stringify(merged) === JSON.stringify(truth),
  `(read ${SHARDS * K} entries instead of ${players})`);

// Exact rank of one player: every shard counts scores strictly greater (like ZCOUNT).
const target = 'p4242';
const myScore = shards[hash(target) % SHARDS].get(target);
const above = shards.map((s) => [...s.values()].filter((v) => v > myScore).length);
console.log(`${target} score ${myScore}: players above per shard ${above.join(' + ')}`,
  `-> rank ${above.reduce((a, b) => a + b) + 1} (ties share a rank)`);

// Approximate rank from a histogram of 100-point buckets, kept by a background job.
const BUCKET = 100;
const hist = new Array(100).fill(0);
for (const s of shards) for (const v of s.values()) hist[Math.floor(v / BUCKET)]++;
const b = Math.floor(myScore / BUCKET);
const higherBuckets = hist.slice(b + 1).reduce((x, y) => x + y, 0);
const inBucket = hist[b];
// Assume scores are spread evenly inside the bucket.
const est = higherBuckets + Math.round(inBucket * ((b + 1) * BUCKET - 1 - myScore) / BUCKET) + 1;
console.log(`histogram estimate: rank about ${est}; top ${(100 * est / players).toFixed(1)}%`);
```

```output
shard sizes: 50007, 50003, 49993, 49997
top 5 merged: p14183:9999 p55149:9999 p55937:9999 p71646:9999 p140536:9998
same as a full sort: true (read 20 entries instead of 200000)
p4242 score 109: players above per shard 38998 + 38814 + 38929 + 38796 -> rank 155538 (ties share a rank)
histogram estimate: rank about 155751; top 77.9%
```

The merge needed 20 entries and matched a full sort of 200,000, which is the property proved above. The exact rank for `p4242` needed one count from every shard; with 4 shards that is fine, with 100 shards on every end-of-match screen it is a lot of fan-out. The histogram estimate is off by about 200 positions, 0.14%, because many players share low scores (the skewed distribution puts about 2,000 players in each low bucket, and they are not spread evenly within it). For a player at rank 155,000 nobody can tell the difference, and the estimate costs one in-memory calculation. Note also how ties are reported: counting "players strictly above" gives every tied player the same rank, which is usually what players expect, unlike the sorted set's position.

### Sharding strategies compared

| Strategy | Update cost | Top N | Exact rank | Balance | Complexity | Choose this when... |
|---|---|---|---|---|---|---|
| One node plus replicas | 1 op | 1 op | 1 op | n/a | Lowest | Up to roughly 100k ops/s and memory of one server |
| Natural partitions (region, season, division) | 1 op | 1 op per board | 1 op per board | Uneven but independent | Low | Players mostly care about their own partition |
| Score-range shards | 1 op, 2 when crossing a boundary | Top shard only | Local rank + sizes of higher shards | Needs rebalancing as scores move | Medium | Global exact ranks at very high scale |
| Player-hash shards | 1 op | Merge S × K entries | S counts | Even | Medium | High write rate, top N plus approximate ranks |
| Hash shards plus histogram | 1 op plus a counter | Merge | Approximate, O(1) | Even | Medium | Huge boards where only the top needs exact ranks |

## Seasons, Ties & Anti-Cheat {#d10-leaderboard-season}

Real leaderboards live in time and attract people who want to win by any means. This section covers **seasons** (boards that start, end, get archived and reset), **ties** (how to rank players with equal scores in a way players accept), and **anti-cheat** (keeping invalid scores off the board, and handling the ones that get through).

### Seasons

A **season** is a time-boxed competition: weekly, monthly or a few months long. Treat each season as its own board with its own key, for example `lb:global:2024-s3`, instead of resetting one key in place. This makes the reset atomic and free: at the boundary, updaters start writing to the new key; the old one stays readable for final standings.

Steps at the end of a season:

1. **Freeze.** At the boundary time (defined in UTC, published in advance), the score service stops accepting results for the old season. Matches that started before the boundary and end after it need a rule (count in the old season if started before, for example) applied consistently.
2. **Grace period.** Wait for in-flight events to drain and for anti-cheat reviews of top players to finish before announcing winners.
3. **Snapshot.** Read the final standings in pages from the sorted set and write them to `season_archive` in durable storage. Rewards are granted from the archive, never from the live set, and the grant is keyed by (season, player) so it is idempotent.
4. **Expire.** Set a TTL on the old key so memory is reclaimed after a few days.

**Soft resets** are common in ranked modes: the new season starts each player at a fraction of their old rating, or at a rating derived from it, so strong players do not have to grind from zero against beginners. That is a one-off batch job writing initial scores into the new board before the season opens. **Rolling windows** ("best players of the last 7 days") are a different design: keep one board per day and combine the last 7 at read time or with a periodic `ZUNIONSTORE`, rather than trying to subtract expiring points from one board.

### Ties

Ties are frequent when scores are small integers (wins, points out of 100). Three common policies:

- **Shared rank** (standard competition ranking, "1, 2, 2, 4"): everyone with the same score gets the same rank. Computed as "number of players with a strictly higher score, plus one". Fair, but the top-10 list can have 14 people in it.
- **First to reach wins**: among equal scores, whoever reached the score earlier ranks higher. Common for prizes.
- **Secondary statistic**: fewer matches played, higher win rate, or lower completion time.

A sorted set sorts by one number, then by member id, which is an arbitrary tie-break. To implement "first to reach wins", pack both values into the score: the points in the high part and an inverted timestamp in the low part. Scores in Redis sorted sets are IEEE 754 double-precision floats, which represent integers exactly only up to 2⁵³, so the two parts must fit in 53 bits together.

### Hands-on: packed tie-breaks and result validation

The first half of the program packs points and "seconds since season start" into one number and shows what happens when the points part grows too large. The second half is the score service's validation of submitted match results.

```js title="ties-and-cheats.js"
// Two practical leaderboard problems. (1) Ties: pack "who got there first" into the one
// number a sorted set can sort by, and see where a double runs out of exact integers.
// (2) Cheating: the score service checks every submitted result before it touches the board.

// (1) composite = points * 2^32 + (2^32 - 1 - secondsSinceSeasonStart)
// Higher points win; for equal points, the earlier achiever has the larger composite.
const SHIFT = 2 ** 32;
const encode = (points, secs) => points * SHIFT + (SHIFT - 1 - secs);
const decode = (c) => ({ points: Math.floor(c / SHIFT), secs: SHIFT - 1 - (c % SHIFT) });
const board = [
  ['ana', encode(1500, 86400)],          // reached 1500 on day 1
  ['bo', encode(1500, 3600)],            // reached 1500 after one hour: ranks above ana
  ['cy', encode(1499, 60)],
].sort((a, b) => b[1] - a[1]);
for (const [p, c] of board) console.log(p.padEnd(4), c, JSON.stringify(decode(c)));

console.log('largest exact integer in a double: 2^53 =', Number.MAX_SAFE_INTEGER + 1);
for (const points of [2 ** 21 - 1, 2 ** 21 + 5]) {
  const a = encode(points, 10), b = encode(points, 11);
  console.log(`points ${points}: t=10 vs t=11 ->`, a === b ? 'SAME score, tie-break lost' : 'distinct');
}

// (2) Server-side validation of match results before they reach the board.
const seen = new Set();
const lastMatches = new Map();                // player -> timestamps of recent matches
const RULES = { maxPointsPerMatch: 50, maxMatchesPerHour: 20, minMatchSeconds: 90 };
function submit(r) {
  if (!r.signedByGameServer) return 'rejected: not signed by a game server';
  if (seen.has(r.matchId)) return 'ignored: duplicate match id (idempotent)';
  if (r.points > RULES.maxPointsPerMatch) return 'flagged: impossible points for one match';
  if (r.durationSec < RULES.minMatchSeconds) return 'flagged: match too short';
  const recent = (lastMatches.get(r.player) ?? []).filter((t) => r.at - t < 3600);
  if (recent.length >= RULES.maxMatchesPerHour) return 'throttled: too many matches this hour';
  seen.add(r.matchId);
  lastMatches.set(r.player, [...recent, r.at]);
  return `accepted: +${r.points}`;
}
const results = [
  { matchId: 'm1', player: 'ana', points: 30, durationSec: 600, at: 0, signedByGameServer: true },
  { matchId: 'm1', player: 'ana', points: 30, durationSec: 600, at: 5, signedByGameServer: true },
  { matchId: 'm2', player: 'eve', points: 5000, durationSec: 600, at: 9, signedByGameServer: true },
  { matchId: 'm3', player: 'eve', points: 40, durationSec: 12, at: 20, signedByGameServer: true },
  { matchId: 'x9', player: 'eve', points: 45, durationSec: 600, at: 30, signedByGameServer: false },
];
for (const r of results) console.log(`${r.matchId} ${r.player}: ${submit(r)}`);
```

```output
bo   6446745907695 {"points":1500,"secs":3600}
ana  6446745824895 {"points":1500,"secs":86400}
cy   6442450943939 {"points":1499,"secs":60}
largest exact integer in a double: 2^53 = 9007199254740992
points 2097151: t=10 vs t=11 -> distinct
points 2097157: t=10 vs t=11 -> SAME score, tie-break lost
m1 ana: accepted: +30
m1 ana: ignored: duplicate match id (idempotent)
m2 eve: flagged: impossible points for one match
m3 eve: flagged: match too short
x9 eve: rejected: not signed by a game server
```

Bo and ana both have 1,500 points, and bo ranks first because he reached it earlier; decoding recovers both values. With 32 bits for the time part (enough for about 136 years of seconds), 21 bits remain for points: up to 2,097,151 the two timestamps stay distinct, and just above it they collapse into the same double and the tie-break silently disappears. The fix is to size the fields from the game's real limits (points in a season, season length in seconds) and to check them when encoding. If both parts do not fit, store points as the score and break ties in the application for the few tied players actually displayed.

The validation half shows four outcomes: an accepted result, a replay of the same match id that is ignored rather than counted twice, an impossible score and an impossibly short match that are flagged for review rather than applied, and an unsigned submission that is rejected.

### Anti-cheat

Cheating attacks the leaderboard at different layers, and each layer needs its own defence.

1. **Forged submissions.** Never accept scores from game clients. Scores come from game servers (or from a server that verifies a replay), and submissions are signed with keys only game servers hold. The score service rejects anything unsigned or signed by an unknown key.
2. **Replays and double counting.** Every result carries a unique match id; the score service applies each match once. This also protects against honest retries.
3. **Impossible values.** Hard limits derived from the game rules: maximum points per match, minimum match duration, maximum matches per hour (a token bucket per player). Results that break them are held for review rather than applied.
4. **Statistical outliers.** Some cheats produce possible but unlikely results: win rates, accuracy or score gain far above a player's history or the population. A streaming job flags players whose rate of gain is several standard deviations above their peers, and the review queue (human or automated, possibly replaying recorded matches) decides.
5. **Collusion and account boosting.** Players feeding wins to one account show up as repeated matches between the same small group of accounts; graph analysis of who plays whom finds them.

**Responding** matters as much as detecting. Removing a cheater is `ZREM` on every board they are on, plus correcting `player_scores` so a rebuild does not bring them back. Many games use a **shadow ban** for suspected cheaters: their own client still shows them on the board, while everyone else's view excludes them, which slows down cheaters testing what gets detected. That is implemented in the read path: the API filters flagged ids when serving other players, or flagged players are moved to a separate board. For prize-bearing top ranks, a **verification delay** is normal: the top 100 shown publicly may lag by a few minutes, or prizes are confirmed only after the season's review window.

### Season and integrity trade-offs

| Choice | Latency | Fairness | Cost | Complexity | Failure behaviour | Choose this when... |
|---|---|---|---|---|---|---|
| New key per season | None | n/a | Memory for old board until TTL | Low | Old season stays readable | Always |
| Reset one key in place | None | n/a | Lowest | Low, but risky | Lost standings if reset runs early | Never for prizes |
| Shared ranks for ties | None | High | None | Low | Lists longer than N | Casual boards |
| Packed time tie-break | None | High, predictable | None | Medium (bit budget) | Silent collapse if fields overflow | Prize boards |
| Apply then review | Instant | Cheaters visible briefly | Low | Low | Rollbacks needed | Casual games |
| Review before top ranks are public | Minutes for the top | High | Reviewers | Medium | Top board lags | Competitive and prize games |

## Scaling and bottlenecks

- **Single-threaded store.** A Redis node runs commands one at a time; one slow command (a huge `ZRANGE`, a `ZUNIONSTORE` over millions of entries) delays every other command. Keep page sizes small, run unions on replicas or offline.
- **Hot keys.** The global board's key gets every update. Read replicas absorb reads; natural partitioning or sharding spreads writes.
- **Event bursts.** A tournament ending sends thousands of results at once. The event log buffers them; updaters can coalesce several updates for the same player into one `ZADD` with the latest score.
- **Profile joins.** Each top-100 response needs 100 names; fetch them in one batch from a cache, not 100 separate calls.
- **Rebuild time.** Rebuilding a 40-million-entry board from the durable store means reading 40 million rows and issuing pipelined `ZADD`s, minutes rather than hours if batched. Keep a replica so a rebuild is rarely needed.
- **Many boards.** Regional, platform and mode boards multiply writes per match. Each update touches 2-5 boards; size updater throughput for that multiple.

## Failure walkthroughs

### The leaderboard primary crashes

1. A replica is promoted (Redis Sentinel or Cluster failover) within seconds. Updates acknowledged by the old primary but not yet replicated are lost from the sorted set.
2. Those updates are not lost from the system: they are in the durable store and the event log. Updaters resume from their last committed log offset, slightly earlier than the crash, and re-apply events. Because they write absolute scores with `ZADD`, re-applying is harmless.
3. Reads continue from replicas throughout; the board may be a few seconds stale.

### The event log or updaters fall behind

1. Matches are still validated and stored durably; players' scores are correct in the database.
2. The sorted set lags: a player's end-of-match screen may show the old rank. The API can patch this by reading the player's fresh score from the durable store and showing "rank updating" or an estimated rank from the histogram.
3. Updaters scale out (partitioned by player id) and drain the backlog.

### All in-memory data is lost

1. Start empty boards; serve a "leaderboard rebuilding" state or the last cached top 100.
2. Rebuild each board from `player_scores` with pipelined `ZADD`s, the current season first.
3. Replay events that arrived during the rebuild from the log position recorded at its start.

### A cheat tool spreads during a weekend event

1. Statistical detection flags a wave of players gaining points far faster than normal.
2. The team raises limits' strictness (lower max points per hour) and switches the event's top board to "verified only".
3. Confirmed cheaters are removed with `ZREM` and corrected in `player_scores`; their matches are marked invalid in `match_results`, and opponents' scores may be recomputed.
4. Prizes are granted only from the archived, reviewed standings.

## Trade-offs and alternatives

| Decision | Options | Guidance |
|---|---|---|
| Rank structure | Database count, sorted set, Fenwick tree over scores, batch ranks | Sorted set for live boards; batch or histogram for the long tail |
| Source of truth | Sorted set only, durable store plus sorted set | Durable store; the sorted set is a rebuildable index |
| Update style | `ZINCRBY` deltas, absolute `ZADD` | Absolute scores from the durable store, for idempotent replays |
| Scale-out | Replicas, natural partitions, score-range shards, hash shards | In that order; most games never need the last two |
| Rank exactness | Exact everywhere, exact at top plus approximate below | Exact at the top, percentile below |
| Ties | Member id order, shared rank, time tie-break | Choose deliberately and publish the rule |

## In real systems

Redis sorted sets are the most common building block for game leaderboards, and cloud providers' managed Redis-compatible services document leaderboards as a primary use case. Game backend platforms offer leaderboards as a managed feature with seasons, resets and tie policies. Large games often show divisions or leagues of around 100 players rather than one global board, partly for engagement (a reachable goal) and partly because it removes the hardest scaling problem. Databases such as PostgreSQL can compute ranks with window functions (`RANK() OVER (ORDER BY score DESC)`), which is perfectly good for periodic batch ranking and small boards, but each query sorts or scans, so it is not used for live ranks over millions of players.

## Common mistakes

1. **Computing rank with `COUNT(*)` on every request.** Cost grows with rank; the slowest queries come from the most numerous players.
2. **Treating the sorted set as the only copy.** A crash or a bad command loses scores permanently.
3. **Accepting scores from clients.** Any client value can be forged.
4. **Using `ZINCRBY` with at-least-once events.** A replayed event adds points twice; write absolute scores or deduplicate first.
5. **Sharding before measuring.** One node with replicas handles many games; sharding adds scatter-gather costs.
6. **Packing tie-breaks without a bit budget.** Past 2⁵³ the tie-break silently vanishes.
7. **Resetting a season in place.** One mistaken job deletes the standings prizes depend on.
8. **One sorted set per player for friends boards.** Hundreds of writes per score change; compute friends boards on read.

## Interview perspective

### A 45-minute walkthrough

| Time | Phase | What to say and draw |
|---|---|---|
| 0-5 min | Clarify | Players and DAU, update frequency, which boards (global, regional, friends, seasons), exact or approximate ranks, ties, prizes |
| 5-10 min | Requirements and estimates | 2,300 updates/s average, 12k peak; 23k views/s peak; 10 GB for 100 million entries: one node fits, throughput is the limit |
| 10-15 min | API and data model | Results from game servers keyed by match id; top, rank, around-me, friends endpoints; durable scores plus sorted sets |
| 15-22 min | High-level design | Score service → durable store → event log → updaters → sorted sets; API with top-N cache and profiles. Walk one match |
| 22-35 min | Deep dives | Why databases are slow at rank, skip lists with spans, commands; sharding options, top-K merge proof, histogram ranks; seasons, ties with packed scores, anti-cheat layers |
| 35-42 min | Failures and scale | Primary crash and replay, lagging updaters, full rebuild, cheat waves; hot keys and slow commands |
| 42-45 min | Wrap up | Metrics: update-to-visible latency, rank query p99, rebuild time, flagged results; divisions as the next product step |

### Questions and follow-ups

- **"Why is rank hard in a database?"** Index range counts are O(rank); sorted sets with spans are O(log n).
- **"How does a sorted set find rank?"** Skip list levels plus spans summed along the search path; hash table for member to score.
- **"What if one Redis node is not enough?"** Replicas, natural partitions, then hash or score-range shards with merges or histograms; explain which queries get expensive.
- **"Prove that merging each shard's top K gives the global top K."** Anyone outside their shard's top K has K players above them already.
- **"How do you break ties?"** Choose a policy; pack an inverted timestamp into the score within 53 bits, or shared ranks.
- **"How do you stop cheating?"** Server-authoritative signed results, idempotent match ids, rule limits, statistical detection, review, shadow bans, verified top boards.
- **"What happens when Redis loses data?"** Rebuild from durable scores and replay the log; absolute writes make replay safe.

**Strong signals:** explaining why rank is the hard query, treating the sorted set as derived data, doing the memory arithmetic before sharding, and giving a concrete tie and anti-cheat policy. **Mistakes that cost candidates:** "just use `ORDER BY`", sharding by reflex with no plan for global rank, and trusting client scores.

## Tests

```quiz
Q: Why can a skip list with spans return a player's rank in O(log n), while a B-tree index on score needs a range count?
- [ ] Skip lists keep elements in a hash table
- [x] Each skip-list link stores how many elements it jumps over, so summing spans along the search path gives the position
- [ ] Skip lists store the rank inside every element
- [ ] B-trees cannot store duplicate scores
> Spans let the search accumulate position as it moves, touching O(log n) links. Storing the rank in every element would need updating millions of elements on each change. The hash table maps member to score but does not give position. B-trees can store duplicates; common database B-trees simply do not keep subtree counts, so counting entries above a score is linear in the rank.
```

```quiz
Q: A board is sharded by player id across 8 shards. To show the global top 50, how many entries must you read, and is the result exact?
- [ ] 50 entries from the largest shard; approximate
- [ ] All entries from all shards; exact
- [x] 50 from each shard, 400 in total, merged; exact
- [ ] 7 from each shard; approximate
> Every global top-50 player is in their own shard's top 50, because anyone below that already has 50 players above them in their shard. Reading 8 × 50 entries and merging is therefore exact. One shard misses players elsewhere; reading everything works but is wasteful; 7 per shard (50 / 8 rounded) fails when the top players happen to cluster in one shard.
```

```quiz
Q: Estimate memory. A seasonal board holds 60 million players at about 100 bytes per entry, and there are 3 regional boards holding the same players split by region. Roughly how much memory do the season's boards need?
- [ ] About 6 GB
- [x] About 12 GB
- [ ] About 24 GB
- [ ] About 600 MB
> Global board: 60 million × 100 B = 6 GB. The regional boards together hold the same 60 million players once more: another 6 GB, 12 GB total. 6 GB forgets the regional boards; 24 GB counts each regional board as if it held everyone; 600 MB is off by a factor of 10. Replicas multiply this again, and it still fits on one large server.
```

```quiz
Q: Updaters consume score events with at-least-once delivery. Which write keeps the sorted set correct when an event is delivered twice?
- [ ] `ZINCRBY board 30 player` for each event
- [x] `ZADD board 1530 player`, using the absolute score computed by the durable store
- [ ] `ZINCRBY` followed by `ZREVRANK` to check the result
- [ ] Deleting the player and re-adding them with `ZINCRBY`
> Setting an absolute score is idempotent: applying it twice leaves 1,530. Incrementing twice adds 60 points. Checking the rank afterwards cannot tell whether points were double counted, and delete plus increment loses the earlier total. Deduplication by match id happens before the durable store; the sorted set write must still be safe to repeat.
```

## Practice

### Easy: map queries to operations

For a board `lb:eu:2024-s3`, write the operation for: (a) record that player `p7` now has 2,140 points; (b) show ranks 1-20; (c) show `p7`'s rank as players see it; (d) show the 3 players above and below `p7`; (e) count players with at least 2,000 points.

> [!HINT] Hint
> Redis ranks are 0-based and the board is highest-first, so use the REV forms.

**Solution.** (a) `ZADD lb:eu:2024-s3 2140 p7`. (b) `ZRANGE lb:eu:2024-s3 0 19 REV WITHSCORES`. (c) `ZREVRANK lb:eu:2024-s3 p7`, then add 1 for display. (d) With r from (c): `ZRANGE lb:eu:2024-s3 max(r-3,0) r+3 REV WITHSCORES`. (e) `ZCOUNT lb:eu:2024-s3 2000 +inf`.

### Medium: size a tie-break encoding

A game awards at most 40 points per match, a player can finish at most 30 matches a day, and seasons last 90 days. You want "first to reach the score wins" with one-second resolution. Design the packed score and check it fits in a double exactly.

> [!HINT] Hint
> Find the maximum points in a season and the number of seconds in a season, then count the bits each needs.

**Solution.** Maximum points: 40 × 30 × 90 = 108,000, which needs 17 bits (2¹⁷ = 131,072). Seconds in a season: 90 × 86,400 = 7,776,000, which needs 23 bits (2²³ = 8,388,608). Total 40 bits, well under 53. Encoding: `score = points × 2²³ + (2²³ − 1 − secondsSinceStart)`. Decoding: `points = floor(score / 2²³)`, `secs = 2²³ − 1 − (score mod 2²³)`. Spare bits allow millisecond resolution (90 days in ms needs 33 bits; 17 + 33 = 50, still fits) if needed. Validate both fields at encode time and reject out-of-range values rather than silently overflowing.

### Hard: a global board for 1 billion players

A mobile game reaches 1 billion players with 300 million daily active players and 60,000 score updates per second at peak. Product wants exact ranks for the top 100,000 and a percentile for everyone else, plus a global top 100 updated within 2 seconds. Design it.

> [!HINT] Hint
> Separate the small set that needs exactness from the huge set that does not. Ask what the minimum score to be in the top 100,000 is, and how often that changes.

**Solution.**

1. **Size.** 1 billion entries at about 100 B is 100 GB per board, and 60,000 updates per second is near or above one node's comfortable write rate with several boards per match. A single sorted set is the wrong tool for everyone.
2. **Durable scores.** All scores live in a sharded durable store keyed by player id, updated by the score service as before.
3. **Top board.** Keep a sorted set containing only players whose score is at least a threshold T, chosen so the set holds somewhat more than 100,000 players (for example 150,000). The updater adds a player when their score reaches T and removes the lowest entries periodically. Updates near the top are a small fraction of traffic, so one primary with replicas handles it. Exact ranks and the top 100 come from this set; the top 100 is cached for 1 second.
4. **Threshold maintenance.** A job checks the set's size every minute; if it drops toward 100,000 (scores rising), it lowers T and backfills candidates from the durable store's score index; if it grows too large, it raises T and trims.
5. **Everyone else.** Maintain a histogram of scores in fine buckets, updated by updaters with sharded counters (increment the new bucket, decrement the old) and merged every few seconds. A player's percentile is computed from the cached histogram in microseconds.
6. **Freshness.** Score events flow through the log; the top set is updated within about a second. Histogram merges every few seconds are fine for percentiles.
7. **Failure.** The top set rebuilds from the durable store by querying scores ≥ T (an index on score in the durable store serves this range read); histograms rebuild from a full scan job, and in the meantime the last snapshot is served.

## Quick revision {#quick-revision}

- A leaderboard needs fast updates, top N, my rank and around me; rank is the hard query.
- Estimates: 20 million DAU × 10 matches ≈ 2,300 updates/s, 12k peak; 23k views/s peak; about 100 B per entry, so 100 million players ≈ 10 GB: one node fits; throughput and availability drive scaling.
- Database `COUNT(*)` for rank costs O(rank); a sorted set answers in O(log n).
- Redis sorted set: skip list with spans (rank by summing spans) plus a hash table (member to score); small sets use a compact encoding.
- Commands: `ZADD` (GT for best score), `ZINCRBY`, `ZRANGE ... REV`, `ZREVRANK`, `ZCOUNT`, `ZMSCORE` for friends; ranks are 0-based.
- Durable store is the source of truth; sorted sets are rebuildable indexes fed by an event log with absolute, idempotent writes.
- Scale order: replicas, top-N cache, natural partitions (season, region, division), then score-range or hash shards.
- Hash shards: global top K = merge each shard's top K (exact); global rank = sum of per-shard counts; histograms give cheap approximate ranks.
- Seasons: new key per season, freeze at a UTC boundary, grace period, snapshot to durable archive, TTL on old key; soft resets and rolling windows are separate jobs.
- Ties: shared rank, first-to-reach, or secondary stats; pack points and inverted time within 53 bits.
- Anti-cheat: server-authoritative signed results, idempotent match ids, rule limits, statistical detection, review, shadow bans, verified prize boards.

## Key takeaways {#key-takeaways}

- The defining query of a leaderboard is rank; structures that track how many elements each link skips, like skip lists with spans, make it logarithmic.
- Keep scores durable elsewhere and treat the in-memory sorted set as a rebuildable index updated with idempotent absolute writes.
- Do the memory and throughput arithmetic before sharding; most boards fit on one node with replicas, and natural partitions solve most of the rest.
- When a board must be sharded, global top K is an exact, cheap merge, while exact global rank is expensive; combine an exact top set with approximate ranks below.
- Seasons should be new boards, not resets, with archived standings as the basis for rewards.
- Fair ranking needs an explicit tie policy and layered anti-cheat, starting with never trusting scores from clients.
