---
summary: A proximity service answers "what is near me?" in tens of milliseconds over hundreds of millions of places, the core of apps like Yelp, Google Maps search and food delivery. This lesson designs one end to end, then goes deep on spatial indexes (geohash, quadtrees, S2 and H3 cells), correct radius search across cell boundaries, and keeping moving locations, hot areas and caches under control, ending with a 45-minute interview walkthrough.
difficulty: advanced
minutes: 100
objectives:
  - Estimate search QPS, place and index storage, and location-update rates for a nearby service, stating every assumption
  - Explain why ordinary indexes struggle with two-dimensional queries and compare geohash, quadtree, S2, H3 and R-tree indexes
  - Implement geohash encoding and a correct radius search that covers neighbouring cells and filters by true distance
  - Design for frequently moving objects, hot areas and caching, choosing between static and dynamic indexes
  - Walk through failures and present the design in a 45-minute interview
---

## Introduction

A **proximity service** (also called a nearby or location-based service) takes a position, such as a phone's latitude and longitude, and returns the things closest to it: restaurants within 2 km, the ten nearest petrol stations, friends who are within walking distance, available drivers around a pickup point. Business search apps, maps, ride-hailing, food delivery, dating apps and store locators all contain one. The query sounds like a sort by distance; with 200 million places and tens of thousands of searches a second, sorting everything for every request is out of the question, and the interesting part is how to find the right few hundred candidates without looking at the rest.

An analogy: a city library keeps a huge wall map divided into numbered squares, with a card box for each square listing every shop inside it. When someone asks "what is near the corner of King Street and Market Square?", the librarian does not read every card in the library; she finds the square the corner falls in, pulls the card boxes for that square and the squares around it, and then checks each card's exact address against the corner. Dense neighbourhoods get smaller squares so no box overflows. The analogy fails in one respect: real maps are drawn on a sphere, so "squares" shrink toward the poles and wrap around at the date line, which the design must handle.

Interviewers use this problem to test whether a candidate understands **spatial indexing**: how to turn a two-dimensional question into lookups an ordinary database or in-memory structure can answer fast, and how to avoid the classic bugs at cell boundaries. A second layer is what changes when the things being searched move (drivers, friends) instead of standing still (restaurants). This lesson follows the module's fixed structure: requirements, estimates, API, data model, high-level design, three deep dives, scaling, failures, trade-offs and an interview walkthrough.

## Before you start

- **Database indexes** and why a B-tree serves range queries on one column. See [[d5-secondary-indexes]].
- **Caching** and cache-aside reads. See [[d5-caching]] and [[d5-cache-aside-read-through]].
- **Read replicas** for read-heavy workloads. See [[d5-read-replicas]].
- **Sharding and hot partitions**. See [[d5-sharding]] and [[d5-hot-partitions]].
- **Tries and prefixes**: geohash cells nest like a trie's prefixes. See [[a12-trie]].
- **Change data capture** for keeping a derived index in sync with a database. See [[d5-cdc-materialized-views]].

## Requirements

### Functional requirements

1. **Search nearby**: given a location, a radius (say 0.5, 1, 2, 5 or 20 km) and optional filters (category, open now, rating), return matching places ordered by distance or by a mix of distance and quality, with pagination.
2. **View a place**: name, address, hours, photos, rating.
3. **Manage places**: business owners add, edit or close a place. Changes need not appear in search instantly; within minutes to a day is acceptable and should be agreed with the interviewer.
4. **Variant, if asked**: search over things that move (drivers, friends who share their location), whose positions update every few seconds.

Out of scope unless asked: reviews and photo storage in detail, text search by name (a separate search index), routing ([[d10-maps]]), and ads.

### Non-functional requirements

- **Low latency**: p99 search under about 100-200 ms end to end, since it sits on the app's main screen.
- **High availability**: a search outage makes the app useless. Prefer slightly stale results over errors.
- **Read-heavy**: searches vastly outnumber place edits.
- **Scale**: 100 million daily users, 200 million places worldwide, with very uneven density (Manhattan versus the Sahara).
- **Privacy**: users' locations are personal data. Do not store precise search locations longer than needed; avoid logging them in full.

## Scale estimates

Assume **100 million daily active users** each making **5 searches a day**, a peak of **3×** the average, **200 million places** with about **1 KB** of data each, a geo index entry of **24 bytes** (an 8-byte ID and two 8-byte coordinates), **1 million** place changes a day, and, for the moving-object variant, **5 million** movers reporting every **5 seconds**.

```js title="prox-estimate.js"
// Back-of-the-envelope numbers for a nearby-places service. Every assumption is named.
const DAU = 100e6;                 // daily active users
const SEARCHES_PER_USER = 5;       // nearby searches per user per day
const PEAK_FACTOR = 3;             // lunch and evening peaks
const PLACES = 200e6;              // businesses / points of interest worldwide
const PLACE_RECORD_BYTES = 1000;   // name, address, category, hours, rating summary...
const INDEX_ENTRY_BYTES = 24;      // place id (8) + lat (8) + lon (8) in a geo index
const PLACE_WRITES_PER_DAY = 1e6;  // new places, edits, closures per day (assumed)
const MOVERS = 5e6;                // for the variant with moving objects (drivers, friends)
const UPDATE_EVERY_S = 5;          // each mover reports its position this often

const qps = (DAU * SEARCHES_PER_USER) / 86400;
console.log("search QPS        avg", Math.round(qps).toLocaleString("en-US"),
  " peak", Math.round(qps * PEAK_FACTOR).toLocaleString("en-US"));
console.log("place records     ", (PLACES * PLACE_RECORD_BYTES / 1e9).toFixed(0), "GB");
console.log("geo index         ", (PLACES * INDEX_ENTRY_BYTES / 1e9).toFixed(1), "GB (fits in RAM)");
console.log("place writes/s    ", (PLACE_WRITES_PER_DAY / 86400).toFixed(1));
console.log("mover updates/s   ", (MOVERS / UPDATE_EVERY_S).toLocaleString("en-US"),
  " read:write", (qps / (MOVERS / UPDATE_EVERY_S)).toFixed(3));
```

```output
search QPS        avg 5,787  peak 17,361
place records      200 GB
geo index          4.8 GB (fits in RAM)
place writes/s     11.6
mover updates/s    1,000,000  read:write 0.006
```

What each line means for the design:

- **About 6,000 searches a second, 17,000 at peak.** A moderate read load, easily served by a few dozen stateless servers, provided each search is an index lookup and not a scan.
- **200 GB of place records.** One relational database with read replicas holds it; sharding is optional at this size ([[d5-relational]]).
- **About 5 GB for the geo index.** The whole spatial index fits in one machine's memory, many times over. That single number drives the architecture: rather than sharding the index, replicate it in full on every search server or cache node. Sharding by region is needed only for a much larger index or for moving objects.
- **About 12 place writes a second.** Tiny. Static places change so rarely that the index can be rebuilt or patched asynchronously.
- **One million mover updates a second.** The moving variant inverts the workload: writes outnumber reads by more than a hundred to one. That needs a different, write-optimised design, covered in the third deep dive.

> [!NOTE] Two different problems hiding under one name
> "Nearby restaurants" is a read-heavy search over static points: build a good index and replicate it. "Nearby drivers" is a write-heavy stream of moving points: keep only the latest position, in memory, partitioned by area. Ask early which one the interviewer means.

## API

```http title="nearby-api.http"
# Search. Location goes in the request; responses are small and paginated.
GET /v1/search/nearby?lat=51.5005&lon=-0.1246&radius_m=1000&category=coffee&limit=20
-> 200 {
  "results": [
    { "place_id": "p_81f2", "name": "Bean There", "lat": 51.5012, "lon": -0.1231,
      "distance_m": 127, "rating": 4.6, "open_now": true },
    ...
  ],
  "next_cursor": "eyJkIjoxMjcsImlkIjoicF84MWYyIn0", "radius_used_m": 1000
}

# Place details.
GET /v1/places/p_81f2 -> 200 { "place_id": "p_81f2", "name": "...", "hours": {...}, ... }

# Owners manage places (authenticated).
POST  /v1/places        { "name": "...", "lat": 51.5012, "lon": -0.1231, "category": "coffee" }
PATCH /v1/places/p_81f2 { "hours": {...} }
DELETE /v1/places/p_81f2
```

Design notes: the cursor encodes the last distance and ID returned, so the next page continues from there rather than re-running an offset ([[d6-offset-vs-cursor]]). `radius_used_m` tells the client when the server expanded the radius because there were too few results. Coordinates in a query string end up in access logs and proxies by default; a privacy-conscious design either sends them in a `POST` body or makes sure logging truncates them (four decimal places is about 11 metres, two is about 1 km).

## Data model

```sql title="places (relational, source of truth)"
CREATE TABLE places (
  place_id    BIGINT PRIMARY KEY,
  name        TEXT NOT NULL,
  category    TEXT NOT NULL,
  lat         DOUBLE PRECISION NOT NULL,
  lon         DOUBLE PRECISION NOT NULL,
  geohash     CHAR(12) NOT NULL,     -- derived from lat/lon, for prefix lookups
  rating      REAL,
  hours       JSONB,
  updated_at  TIMESTAMPTZ NOT NULL
);
CREATE INDEX places_geohash ON places (geohash);   -- prefix = cell = B-tree range scan
```

The `geohash` column turns a spatial question into a range query that an ordinary B-tree answers: all places whose geohash starts with `gcpuvp` form one contiguous key range. A dedicated spatial database such as PostgreSQL with PostGIS offers the same capability natively (a `geography` column with a GiST index and `ST_DWithin` for radius queries); Redis offers `GEOADD` and `GEOSEARCH` (the latter from Redis 6.2) on top of sorted sets. Whichever is used, the search tier usually keeps its own **in-memory index** of `(cell → [place_id, lat, lon, category, rating])`, built from this table, because 5 GB fits in memory and memory is fastest.

## High-level design

```mermaid title="Nearby search: read path and index updates"
flowchart LR
  C["Mobile app"] --> LB["Load balancer"]
  LB --> LBS["Search service (stateless, in-memory geo index)"]
  LB --> PS["Place service"]
  LBS --> CA[("Result cache by cell")]
  LBS --> DET["Place details cache"]
  PS --> DB[("Places DB: primary")]
  DB --> RR[("Read replicas")]
  DET --> RR
  DB --> CDC["Change stream (CDC)"]
  CDC --> IB["Index builder"]
  IB --> LBS
```

What to notice: the read path (search) never touches the primary database; it answers from an in-memory index and caches. Writes go to the primary, and a change stream carries them to the index builder, which updates every search server. The two paths are deliberately decoupled, which is why place edits take a little while to appear in search.

The flow of one search:

1. The app sends its location, radius and filters. The search service picks a **geohash precision** whose cells are at least as large as the radius (deep dive 2).
2. It computes the user's cell and the eight cells around it, and checks the **result cache** for each `(cell, category)` key. Misses are filled from the in-memory index.
3. It filters the candidates by **true distance** (haversine) and by the other filters, sorts, and takes the first page.
4. If there are too few results, it **expands** to a coarser precision and repeats.
5. It fetches display details for the page of IDs from the details cache (backed by read replicas) and returns.

## Geohash, quadtree and S2 cells {#d10-proximity-geohash}

A **spatial index** is a data structure that answers questions about location ("which points are inside this area?") without checking every point. The ideas in this section all share one trick: divide the map into **cells**, give each cell an identifier, and store each place under the identifier of the cell it falls in. A nearby search then becomes "fetch the places in a few cells", which a hash map, a B-tree range scan or a sorted set can do quickly.

### Why ordinary indexes struggle

Suppose places sit in a table with B-tree indexes on `lat` and on `lon`. The query "within 1 km of (51.50, -0.12)" becomes `lat BETWEEN 51.491 AND 51.509 AND lon BETWEEN -0.134 AND -0.106`. The database can use one index, say on `lat`, which returns a thin horizontal stripe around the whole planet: every place at that latitude, from Canada to Kazakhstan. It must then check each one's longitude. Intersecting two such stripes is still far more work than the answer needs. A **one-dimensional index cannot keep two-dimensional neighbours together**. Every technique below maps 2D positions to keys so that nearby places mostly get nearby keys.

### Fixed grid

The simplest idea is a fixed grid: cut the world into equal cells of, say, 1 km, and index places by cell number. It works, but density varies by orders of magnitude. A cell in central Tokyo might hold thousands of places, and a cell in the ocean holds none. Users in dense areas get slow queries over huge cells; the empty cells waste nothing but also help nothing. Every better scheme is a way to make cell size adapt.

### Geohash

A **geohash** encodes a latitude and longitude as a short string, where each extra character makes the cell smaller and every cell's string is a prefix of the strings of the cells inside it. To compute one:

1. Start with the whole longitude range [-180, 180]. If the point's longitude is in the upper half, write bit 1 and keep that half, otherwise write 0 and keep the lower half.
2. Do the same for latitude in [-90, 90].
3. Alternate, longitude first, halving the range each time.
4. Group the bits five at a time and write each group as one character of a base-32 alphabet (`0-9` and letters without `a`, `i`, `l`, `o`).

Five bits per character, alternating between the two coordinates, means each character divides a cell into 32 smaller ones, and cells alternate between square-ish and two-to-one rectangles.

```js title="geohash.js"
// Geohash: interleave longitude and latitude bisection bits, write them in base 32.
const BASE32 = "0123456789bcdefghjkmnpqrstuvwxyz";   // no a, i, l, o

function encode(lat, lon, precision) {
  let latLo = -90, latHi = 90, lonLo = -180, lonHi = 180;
  let hash = "", bits = 0, value = 0, evenBit = true;   // first bit is longitude
  while (hash.length < precision) {
    if (evenBit) {
      const mid = (lonLo + lonHi) / 2;
      if (lon >= mid) { value = value * 2 + 1; lonLo = mid; } else { value *= 2; lonHi = mid; }
    } else {
      const mid = (latLo + latHi) / 2;
      if (lat >= mid) { value = value * 2 + 1; latLo = mid; } else { value *= 2; latHi = mid; }
    }
    evenBit = !evenBit;
    if (++bits === 5) { hash += BASE32[value]; bits = 0; value = 0; }
  }
  return hash;
}

function bounds(hash) {
  let latLo = -90, latHi = 90, lonLo = -180, lonHi = 180, evenBit = true;
  for (const ch of hash) {
    const v = BASE32.indexOf(ch);
    for (let b = 4; b >= 0; b--) {
      const bit = (v >> b) & 1;
      if (evenBit) { const m = (lonLo + lonHi) / 2; bit ? (lonLo = m) : (lonHi = m); }
      else { const m = (latLo + latHi) / 2; bit ? (latLo = m) : (latHi = m); }
      evenBit = !evenBit;
    }
  }
  return { latLo, latHi, lonLo, lonHi };
}

// Neighbour: step from the cell centre by one cell width/height and re-encode.
function neighbours(hash) {
  const b = bounds(hash);
  const dLat = b.latHi - b.latLo, dLon = b.lonHi - b.lonLo;
  const cLat = (b.latLo + b.latHi) / 2, cLon = (b.lonLo + b.lonHi) / 2;
  const out = [];
  for (const dy of [1, 0, -1]) for (const dx of [-1, 0, 1]) {
    if (dx === 0 && dy === 0) continue;
    const lon = ((cLon + dx * dLon + 540) % 360) - 180;   // wrap across the date line
    out.push(encode(Math.max(-90, Math.min(90, cLat + dy * dLat)), lon, hash.length));
  }
  return out;
}

console.log("Wikipedia example:", encode(57.64911, 10.40744, 11));
const tower = [48.8584, 2.2945];                          // a landmark in Paris
for (const p of [4, 5, 6, 7]) console.log(`precision ${p}:`, encode(...tower, p));
console.log("neighbours of", encode(...tower, 6), "->", neighbours(encode(...tower, 6)).join(" "));

// Cell size at the equator: width shrinks with cos(latitude), height does not.
const KM_PER_DEG = 111.32;
console.log("len  cell width x height at equator   at latitude 60");
for (let p = 1; p <= 9; p++) {
  const b = bounds("s".repeat(p));
  const w = (b.lonHi - b.lonLo) * KM_PER_DEG, h = (b.latHi - b.latLo) * KM_PER_DEG;
  const fmt = (km) => (km >= 1 ? km.toFixed(1) + " km" : (km * 1000).toFixed(1) + " m");
  console.log(String(p).padStart(3), ` ${fmt(w)} x ${fmt(h)}`.padEnd(32),
    `${fmt(w * Math.cos(Math.PI / 3))} x ${fmt(h)}`);
}

// The boundary problem: two points 30 m apart with no common prefix.
const a = encode(51.5074, -0.0001, 6), b2 = encode(51.5074, 0.0001, 6);
console.log("Greenwich meridian, 14 m apart:", a, b2);
```

```output
Wikipedia example: u4pruydqqvj
precision 4: u09t
precision 5: u09tu
precision 6: u09tun
precision 7: u09tunq
neighbours of u09tun -> u09tgz u09tup u09tur u09tgy u09tuq u09tgv u09tuj u09tum
len  cell width x height at equator   at latitude 60
  1  5009.4 km x 5009.4 km           2504.7 km x 5009.4 km
  2  1252.3 km x 626.2 km            626.2 km x 626.2 km
  3  156.5 km x 156.5 km             78.3 km x 156.5 km
  4  39.1 km x 19.6 km               19.6 km x 19.6 km
  5  4.9 km x 4.9 km                 2.4 km x 4.9 km
  6  1.2 km x 611.5 m                611.5 m x 611.5 m
  7  152.9 m x 152.9 m               76.4 m x 152.9 m
  8  38.2 m x 19.1 m                 19.1 m x 19.1 m
  9  4.8 m x 4.8 m                   2.4 m x 4.8 m
Greenwich meridian, 14 m apart: gcpvpb u10j00
```

Reading the output:

- The encoder reproduces the well-known reference value `u4pruydqqvj` for the point (57.64911, 10.40744), which is a good sign the bit order is right.
- Each extra character refines the previous one: `u09t`, `u09tu`, `u09tun`, `u09tunq`. A prefix query on `u09tun` returns everything in that roughly 1.2 km × 0.6 km cell (narrower in Paris, as the next lines show).
- The table shows the cell sizes. Height is the same everywhere, but width shrinks with the cosine of the latitude, so at 60° north a cell is half as wide as at the equator. Choose precision with the latitude in mind.
- The last line is the **boundary problem**: two points 14 metres apart on either side of the Greenwich meridian share **no prefix at all** (`gcpvpb` and `u10j00`), because the first bisection already separated them. The reverse is also true at a smaller scale: a shared prefix proves closeness, but no shared prefix does not prove distance. Every correct geohash search therefore looks at neighbouring cells too (deep dive 2).

Geohash's strengths are simplicity and storage: it is a string column with a B-tree index, or a key in any key-value store, and prefixes give coarser cells for free. Its weaknesses are the boundary jumps, cells that are not uniform in size or shape across latitudes, and a fixed set of sizes (each step is 32 times smaller in area, or 4 to 8 times smaller in each dimension).

### Quadtree

A **quadtree** adapts cell size to density. Start with one square covering the region. When a square holds more than a set number of places (say 100), split it into four equal quadrants and move its places into them; repeat. Dense areas end up with small, deep cells; sparse areas stay as large leaves. A search walks down from the root, visiting only squares that intersect the query circle.

```js title="quadtree.js"
// A point quadtree that splits a square when it holds more than CAPACITY places.
// Dense areas end up with small, deep cells; empty areas stay as large leaves.
const CAPACITY = 100;

class QuadNode {
  constructor(x0, y0, size, depth) {
    Object.assign(this, { x0, y0, size, depth, pts: [], kids: null });
  }
  insert(p) {
    if (this.kids) return this.child(p).insert(p);
    this.pts.push(p);
    if (this.pts.length > CAPACITY && this.depth < 20) {
      const h = this.size / 2;
      this.kids = [[0, 0], [h, 0], [0, h], [h, h]]
        .map(([dx, dy]) => new QuadNode(this.x0 + dx, this.y0 + dy, h, this.depth + 1));
      for (const q of this.pts) this.child(q).insert(q);
      this.pts = [];
    }
  }
  child(p) {
    const h = this.size / 2;
    return this.kids[(p.x >= this.x0 + h ? 1 : 0) + (p.y >= this.y0 + h ? 2 : 0)];
  }
  // Visit only nodes whose square intersects the query circle.
  query(cx, cy, r, out, stats) {
    stats.nodes++;
    const nx = Math.max(this.x0, Math.min(cx, this.x0 + this.size));
    const ny = Math.max(this.y0, Math.min(cy, this.y0 + this.size));
    if ((nx - cx) ** 2 + (ny - cy) ** 2 > r * r) return;
    if (this.kids) { for (const k of this.kids) k.query(cx, cy, r, out, stats); return; }
    for (const p of this.pts) {
      stats.checked++;
      if ((p.x - cx) ** 2 + (p.y - cy) ** 2 <= r * r) out.push(p);
    }
  }
  leaves(acc = []) {
    if (this.kids) this.kids.forEach((k) => k.leaves(acc)); else acc.push(this);
    return acc;
  }
}

// A 100 km x 100 km region: 40,000 places packed in a 4 km city centre, 10,000 spread out.
let seed = 7;
const rand = () => ((seed = (Math.imul(seed, 1664525) + 1013904223) >>> 0) / 2 ** 32);
const pts = [];
for (let i = 0; i < 40000; i++) pts.push({ x: 48 + rand() * 4, y: 48 + rand() * 4 });
for (let i = 0; i < 10000; i++) pts.push({ x: rand() * 100, y: rand() * 100 });

const root = new QuadNode(0, 0, 100, 0);
for (const p of pts) root.insert(p);
const leaves = root.leaves();
const byDepth = {};
for (const l of leaves) byDepth[l.depth] = (byDepth[l.depth] ?? 0) + 1;
console.log("leaves:", leaves.length, " leaves per depth:", JSON.stringify(byDepth));
console.log("smallest leaf:", Math.min(...leaves.map((l) => l.size)).toFixed(3), "km",
  " largest leaf:", Math.max(...leaves.map((l) => l.size)).toFixed(1), "km");
for (const [name, cx, cy] of [["city centre", 50, 50], ["countryside", 15, 80]]) {
  const out = [], stats = { nodes: 0, checked: 0 };
  root.query(cx, cy, 1, out, stats);
  console.log(`${name}: 1 km radius -> ${out.length} places, visited ${stats.nodes} nodes,` +
    ` distance-checked ${stats.checked} of ${pts.length}`);
}
```

```output
leaves: 1120  leaves per depth: {"4":252,"5":12,"7":28,"8":44,"9":272,"10":512}
smallest leaf: 0.098 km  largest leaf: 6.3 km
city centre: 1 km radius -> 7904 places, visited 441 nodes, distance-checked 10094 of 50000
countryside: 1 km radius -> 5 places, visited 17 nodes, distance-checked 45 of 50000
```

Reading the output:

- With 40,000 places packed into a 4 km city centre and 10,000 scattered over 100 km, the tree has leaves from 6.3 km across (depth 4, countryside) down to under 100 m (depth 10, centre). No leaf holds more than 100 places.
- A 1 km search in the countryside visits 17 nodes and checks 45 places. The same search in the centre visits 441 nodes and checks about 10,000, because there are genuinely 7,904 places within 1 km. The index cannot make the answer smaller; the product must, by searching a smaller radius in dense areas or returning only the nearest k.

Quadtrees are usually built **in memory** on each search server at start-up from the places table (a few minutes for 200 million points) and then patched as changes arrive, or rebuilt nightly and swapped in. Their cells have no simple global string form, so they suit a fully in-memory index better than a database column. Splitting at fixed midpoints keeps cell boundaries predictable, which helps caching. Rebuilding is cheap because places change slowly.

### S2 and H3

**S2** is a library open-sourced by Google. It projects the sphere onto the six faces of a cube and orders the cells on each face along a **Hilbert curve**, a space-filling curve that visits every cell of a grid while keeping consecutive cells adjacent, so nearby cells usually get nearby 64-bit IDs. Cells form a hierarchy of 31 levels (0 to 30), from a whole cube face down to about a square centimetre. Two features make S2 attractive: cells are of much more uniform size across the globe than geohash cells, and the library can **cover** any region (a circle, a polygon such as a delivery zone) with a small set of cells of mixed levels, each of which is a contiguous ID range. A radius search becomes "scan these few ID ranges".

**H3**, open-sourced by Uber, divides the globe into **hexagons** at 16 resolutions (0 to 15). A hexagon's six neighbours are all at the same distance from its centre, which suits smoothing, ring searches ("all cells within k steps") and aggregation of things like demand per area. The catch: hexagons cannot nest exactly (a parent's children do not exactly cover it), and every resolution includes 12 pentagons. H3 shines for analytics and matching; S2 and geohash for indexing points.

**R-trees** take a different approach: rather than fixed cells, they group nearby objects into bounding rectangles, nested in a balanced tree like a B-tree. They handle shapes (polygons, lines), not only points, and are what spatial databases use under the hood (PostGIS's GiST index is R-tree-like).

| Index | How cells are made | Strengths | Weaknesses | Choose it when |
|---|---|---|---|---|
| Fixed grid | Equal cells | Trivial | Ignores density | Uniform data, prototypes |
| Geohash | Alternating bisection, base-32 prefix | String key, works in any DB or KV store; prefixes nest | Boundary jumps; uneven cell shapes; coarse size steps | Simple service on an existing database or Redis |
| Quadtree | Split a square when full | Adapts to density | In-memory structure; rebuilds; no global key | In-memory index on search servers |
| S2 | Cube faces + Hilbert curve, 31 levels | Uniform cells; region covering; 64-bit IDs | Library dependency; harder to explain | Global scale, polygons, sharding by cell ranges |
| H3 | Hexagons, 16 resolutions | Equal-distance neighbours; great for aggregation | Imperfect nesting; pentagons | Ride-hailing demand, analytics, ring searches |
| R-tree | Nested bounding boxes | Shapes as well as points; inside databases | Harder to shard; updates can degrade it | Spatial SQL (PostGIS), polygon queries |

```quiz
Q: A team stores geohashes of length 6 and answers "places near me" with `WHERE geohash LIKE 'gcpvpb%'` using only the user's own cell. What goes wrong?
- [ ] The query cannot use an index
- [x] Places just across a cell edge, sometimes a few metres away, are missed, and the result also includes far corners of the cell that may be outside the radius
- [ ] Length-6 geohashes are too small to be unique
- [ ] Geohash only works in the northern hemisphere
> A prefix query on one cell is fast (it is a B-tree range scan), but cells have hard edges. A user near an edge is often closer to places in the next cell than to the far corner of their own, and across the meridian or the equator the neighbouring cell may not even share a first character. Correct searches query the 3 x 3 block of cells and then filter by true distance. Geohash works everywhere, and uniqueness is not the issue: many places share a cell by design.
```

## Radius search and boundary expansion {#d10-proximity-radius}

**Radius search** answers "everything within r metres of this point". With a cell index, it has three steps: choose a cell size, collect candidates from the cells that could contain an answer, and filter those candidates by their true distance. Each step has a classic mistake, and this section shows how to avoid all three, then how to grow the search when it finds too little.

### Step 1: choose the cell size

If every cell is at least as wide and as tall as the radius, then any point within the radius of the user lies in the user's cell or one of the eight cells around it. The reasoning: the user is somewhere inside their cell; moving at most `r` in any direction can cross at most one cell boundary horizontally and one vertically, since cells are at least `r` across. So pick the **finest precision whose cell's smaller side is at least the radius** (taking latitude into account for width).

With geohash at the equator: precision 6 cells are about 1.2 km × 0.61 km, so they suit radii up to about 600 m; precision 5 (4.9 km square) suits up to about 4.9 km; precision 4 (39 km × 19.5 km) up to about 19 km. For 1 km and 2 km radii, precision 5 is the safe choice. A finer precision would need more than nine cells; a coarser one returns many more candidates to filter.

### Step 2: collect the 3 × 3 block

Compute the user's cell and its eight **neighbours**, and fetch the places in all nine. Neighbours can be computed by moving one cell width or height from the centre and re-encoding, which also handles the date line (wrap longitude) and the poles (clamp latitude, where fewer distinct neighbours exist). With S2, the library computes a **covering**: the small set of cells, possibly at mixed levels, that together contain the circle; this is tighter than a 3 × 3 block.

### Step 3: filter by true distance

Cells are rectangles; the query is a circle. Every candidate is checked with a real distance formula and dropped if it is too far. The usual formula is **haversine**, the great-circle distance on a sphere of radius about 6,371 km: accurate to about 0.5% compared with the Earth's actual ellipsoid shape, which is plenty for "what is near me". For short distances a cheaper **equirectangular approximation** (scale the longitude difference by the cosine of latitude and use Pythagoras) is accurate enough and is often used as a pre-filter. Sorting candidates by this distance gives the order.

### A runnable comparison

The program puts 20,000 places in central London, places the user near a cell edge on purpose, and compares brute force with three cell strategies for a 500 m radius.

```js title="radius.js"
// Radius search three ways over the same 20,000 places: brute force, one geohash cell,
// and the cell plus its eight neighbours, then filtered by true distance.
const BASE32 = "0123456789bcdefghjkmnpqrstuvwxyz";
function encode(lat, lon, precision) {
  let latLo = -90, latHi = 90, lonLo = -180, lonHi = 180;
  let hash = "", bits = 0, v = 0, even = true;          // first bit is longitude
  while (hash.length < precision) {
    if (even) {
      const m = (lonLo + lonHi) / 2;
      if (lon >= m) { v = v * 2 + 1; lonLo = m; } else { v *= 2; lonHi = m; }
    } else {
      const m = (latLo + latHi) / 2;
      if (lat >= m) { v = v * 2 + 1; latLo = m; } else { v *= 2; latHi = m; }
    }
    even = !even;
    if (++bits === 5) { hash += BASE32[v]; bits = 0; v = 0; }
  }
  return hash;
}
function cellSize(precision) {                 // degrees of lon and lat covered by one cell
  const lonBits = Math.ceil((5 * precision) / 2), latBits = Math.floor((5 * precision) / 2);
  return { dLon: 360 / 2 ** lonBits, dLat: 180 / 2 ** latBits };
}
function neighbours(lat, lon, p) {             // the cell containing the point and the 8 around it
  const { dLon, dLat } = cellSize(p);
  const out = new Set();
  for (const dy of [-1, 0, 1]) {
    for (const dx of [-1, 0, 1]) out.add(encode(lat + dy * dLat, lon + dx * dLon, p));
  }
  return [...out];
}
function haversineKm(lat1, lon1, lat2, lon2) {
  const R = 6371, rad = Math.PI / 180;
  const dLat = (lat2 - lat1) * rad, dLon = (lon2 - lon1) * rad;
  const a = Math.sin(dLat / 2) ** 2 +
    Math.cos(lat1 * rad) * Math.cos(lat2 * rad) * Math.sin(dLon / 2) ** 2;
  return 2 * R * Math.asin(Math.sqrt(a));
}

// Deterministic pseudo-random places around central London.
let seed = 42;
const rand = () => ((seed = (Math.imul(seed, 1664525) + 1013904223) >>> 0) / 2 ** 32);
const places = Array.from({ length: 20000 }, (_, id) => {
  const lat = 51.45 + rand() * 0.1, lon = -0.2 + rand() * 0.2;
  return { id, lat, lon, gh6: encode(lat, lon, 6), gh5: encode(lat, lon, 5) };
});
// The "index": geohash prefix -> list of places (a sorted key range in a real store).
const index = new Map();
for (const p of places) {
  for (const k of [p.gh5, p.gh6]) (index.get(k) ?? index.set(k, []).get(k)).push(p);
}

function search(lat, lon, radiusKm, precision, withNeighbours) {
  const cells = withNeighbours ? neighbours(lat, lon, precision) : [encode(lat, lon, precision)];
  const candidates = cells.flatMap((c) => index.get(c) ?? []);
  const hits = candidates.filter((p) => haversineKm(lat, lon, p.lat, p.lon) <= radiusKm);
  return { cells: cells.length, candidates: candidates.length, hits: hits.length };
}
const user = { lat: 51.5005, lon: -0.1246 };         // near a cell edge, on purpose
const radiusKm = 0.5;
const truth = places.filter((p) => haversineKm(user.lat, user.lon, p.lat, p.lon) <= radiusKm).length;
console.log("user cell (precision 6):", encode(user.lat, user.lon, 6));
console.log("brute force:            scanned", places.length, " within 500 m:", truth);
const variants = [["one cell, precision 6  ", 6, false], ["9 cells, precision 6   ", 6, true],
                  ["9 cells, precision 5   ", 5, true]];
for (const [name, p, nb] of variants) {
  const r = search(user.lat, user.lon, radiusKm, p, nb);
  console.log(`${name} cells ${r.cells}  candidates ${String(r.candidates).padStart(5)}` +
    `  within 500 m: ${r.hits}`);
}
```

```output
user cell (precision 6): gcpuvp
brute force:            scanned 20000  within 500 m: 111
one cell, precision 6   cells 1  candidates    57  within 500 m: 55
9 cells, precision 6    cells 9  candidates   579  within 500 m: 111
9 cells, precision 5    cells 9  candidates 12872  within 500 m: 111
```

Reading the output:

- **Brute force** checks all 20,000 places and finds 111 within 500 m. This is the ground truth.
- **One cell** is fast (57 candidates) but finds only 55 of the 111. The user stands near an edge, so half the answers lie in neighbouring cells. This is the boundary bug, and it does not show up in tests that place the user in the middle of a cell.
- **Nine cells at precision 6** finds all 111 from 579 candidates. At London's latitude, a precision-6 cell is about 760 m wide and 610 m tall, both at least 500 m, so the 3 × 3 rule holds.
- **Nine cells at precision 5** is also correct, but filters 12,872 candidates for the same 111 results: cells too coarse for the radius make each query 22 times more expensive. Choosing precision from the radius matters.

### Expanding when there are too few results

A user in a village searching for "coffee within 1 km" may find nothing. Two common policies:

- **Expand the radius**: retry at the next coarser precision (or larger S2 level), up to a maximum, and tell the client the radius used. Each step is about four to eight times larger in each dimension for geohash, so step through radii such as 0.5, 1, 2, 5, 20 km and pick precision per step.
- **Nearest k instead of radius**: "the 10 nearest coffee shops, however far". Search rings outward (the 3 × 3 block, then the 5 × 5 ring, and so on, or successive S2 coverings) until at least k candidates are found **and** the ring is large enough that nothing outside it could be closer than the k-th result. Stopping as soon as k candidates appear is a classic bug: a closer place may sit in an unvisited cell just across the edge.

### Ranking and pagination

Pure distance order is rarely what users want; apps blend distance with rating, popularity, open-now and personal signals. A common shape is: retrieve candidates by geography (a few hundred), then score them with a ranking function, then paginate. Cursor pagination encodes the last `(score, place_id)`, so new places appearing between pages do not shift results. Since results are recomputed from the user's position, a user who moves between pages gets slightly different results; most apps accept that, or pin the search location in the cursor.

### Edge cases on a sphere

- **Date line**: longitude jumps from 180 to -180. Neighbour computation must wrap, and a bounding box that crosses it must be split in two.
- **Poles**: cells converge; geohash cells near the poles are slivers. Few products care, but the code must not crash.
- **Very large radii** (country-wide): cell-based search degrades; use a coarse precision and expect to rank many candidates, or use a different product flow.

```quiz
Q: A "10 nearest pharmacies" query searches the user's geohash cell, finds 14 pharmacies, sorts them by distance and returns the closest 10. What is the flaw?
- [ ] It should have returned all 14
- [ ] Sorting by distance is too slow for 14 items
- [x] A pharmacy in a neighbouring cell may be closer than some of the 10 returned, because the user can be much closer to a cell edge than to the far side of their own cell
- [ ] Geohash cannot be used for nearest-neighbour queries
> Finding k candidates is not enough; you must also be sure nothing unvisited could be closer. That needs the search area to extend at least as far as the k-th result's distance in every direction, which means also scanning neighbouring cells (and expanding further if the k-th distance is larger than the covered area). Geohash supports k-nearest queries when used this way.
```

## Location updates, hotspots and caching {#d10-proximity-hotspots}

This section covers the parts of a proximity service that change over time: how new and edited places reach the index, what changes when the points themselves move every few seconds, how to deal with areas that attract far more traffic than others (**hotspots**), and how to cache results that depend on a user's exact position.

### Static places: slow writes, fast reads

Places change about a dozen times a second worldwide in the estimate. Options for getting those changes into the search tier:

- **Rebuild nightly**: the index builder reads all places, builds the in-memory index (geohash map or quadtree), and search servers load the new version and swap it in atomically. Simple and robust; edits appear the next day.
- **Stream changes**: the database's change stream (CDC) publishes each insert, update and delete; every search server applies them to its in-memory index within seconds or minutes ([[d4-outbox-cdc]]). Combine with a periodic full rebuild to correct any drift.

A business owner who edits their hours and does not see it in search for a few minutes is acceptable; one who never sees it is a bug. Show the owner their own edit directly from the database (read-your-writes for the owner only, [[d5-read-after-write]]).

### Moving objects: a write-heavy problem

For drivers, couriers or friends sharing their location, each object sends its position every few seconds. Five million movers every 5 seconds is a million writes a second, and only the **latest** position matters. The design changes:

- Keep positions **in memory** only, with a time to live: a driver who has not reported for 30 seconds disappears from results. History, if needed, goes to a separate log for analytics.
- Index by cell: a map from `cell → set of object IDs`, plus `object ID → (lat, lon, cell, timestamp)`. On each update, if the cell did not change (the common case, since a car moves a few dozen metres in 5 seconds and cells are hundreds of metres), update only the position. If it changed, move the ID from the old cell's set to the new one.
- **Partition by region**: one node (or a few replicas) owns each area of cells, so updates and searches for that area go to the same place. S2 cell ID ranges or geohash prefixes make natural partition keys ([[d5-data-partitioning]]).
- **Reduce update volume** at the source: send updates only when the object moved more than some distance or after a maximum interval, and less often when it is stationary.

Redis is a common building block here: `GEOADD` stores members in a sorted set scored by a 52-bit geohash, and `GEOSEARCH` returns members within a radius or box. One sorted set per region keeps each set small and lets regions live on different shards. The [[d10-uber]] lesson builds this for ride-hailing in depth.

### Hotspots

Load on a proximity service follows people, and people cluster. A stadium during a match, a festival, an airport, central business districts at lunchtime: a handful of cells receive a large share of all searches and, in the moving variant, of all updates.

The simulation below sends 50,000 searches, 80% of them from a 2 km × 2 km stadium district, and measures two things: how much a cache helps with different cache keys, and how concentrated the load is.

```js title="hotcache.js"
// Caching nearby searches. Users in a busy area send slightly different coordinates,
// so caching on the exact point almost never hits; caching on (cell, radius, category)
// lets everyone in the same cell share one entry.
const BASE32 = "0123456789bcdefghjkmnpqrstuvwxyz";
function encode(lat, lon, precision) {
  let latLo = -90, latHi = 90, lonLo = -180, lonHi = 180;
  let hash = "", bits = 0, v = 0, even = true;
  while (hash.length < precision) {
    if (even) {
      const m = (lonLo + lonHi) / 2;
      if (lon >= m) { v = v * 2 + 1; lonLo = m; } else { v *= 2; lonHi = m; }
    } else {
      const m = (latLo + latHi) / 2;
      if (lat >= m) { v = v * 2 + 1; latLo = m; } else { v *= 2; latHi = m; }
    }
    even = !even;
    if (++bits === 5) { hash += BASE32[v]; bits = 0; v = 0; }
  }
  return hash;
}
class LRU {
  constructor(cap) { this.cap = cap; this.map = new Map(); this.hits = 0; this.misses = 0; }
  get(k) {
    if (!this.map.has(k)) { this.misses++; return undefined; }
    const v = this.map.get(k); this.map.delete(k); this.map.set(k, v); this.hits++; return v;
  }
  set(k, v) {
    this.map.set(k, v);
    if (this.map.size > this.cap) this.map.delete(this.map.keys().next().value);
  }
}

let seed = 2026;
const rand = () => ((seed = (Math.imul(seed, 1664525) + 1013904223) >>> 0) / 2 ** 32);
// 80% of queries come from a 2 km x 2 km stadium district during an event, the rest citywide.
const queries = Array.from({ length: 50000 }, () => {
  const hot = rand() < 0.8;
  const lat = hot ? 51.555 + rand() * 0.018 : 51.4 + rand() * 0.2;
  const lon = hot ? -0.295 + rand() * 0.029 : -0.3 + rand() * 0.4;
  return { lat, lon, category: ["food", "coffee", "parking"][Math.floor(rand() * 3)] };
});

const keyers = {
  "exact coordinates     ": (q) => `${q.lat},${q.lon},${q.category}`,
  "geohash 6 + category  ": (q) => `${encode(q.lat, q.lon, 6)},1km,${q.category}`,
  "geohash 5 + category  ": (q) => `${encode(q.lat, q.lon, 5)},1km,${q.category}`,
};
for (const [name, key] of Object.entries(keyers)) {
  const cache = new LRU(10000);
  for (const q of queries) {
    const k = key(q);
    if (cache.get(k) === undefined) cache.set(k, "results");
  }
  console.log(`${name} hit ratio ${(100 * cache.hits / queries.length).toFixed(1)}%` +
    `  distinct keys ${cache.misses}`);
}
// How skewed is the load? Share of all queries landing in the busiest precision-6 cells.
const counts = new Map();
for (const q of queries) {
  const c = encode(q.lat, q.lon, 6);
  counts.set(c, (counts.get(c) ?? 0) + 1);
}
const sorted = [...counts.values()].sort((a, b) => b - a);
console.log("precision-6 cells used:", sorted.length, " busiest cell:", sorted[0],
  "queries", `(${(100 * sorted[0] / queries.length).toFixed(1)}%)`,
  " top 5 cells:", `${(100 * sorted.slice(0, 5).reduce((a, b) => a + b) / queries.length).toFixed(1)}%`);
```

```output
exact coordinates      hit ratio 0.0%  distinct keys 50000
geohash 6 + category   hit ratio 92.5%  distinct keys 3740
geohash 5 + category   hit ratio 99.6%  distinct keys 180
precision-6 cells used: 1379  busiest cell: 4675 queries (9.3%)  top 5 cells: 42.0%
```

Reading the output:

- Caching on **exact coordinates** gives a 0% hit ratio: no two phones report the same position to six decimal places. This is the most common caching mistake in this problem.
- Caching on **(geohash 6, radius, category)** gives 92.5%, because everyone in the same 1 km cell shares one entry. The cached value is the candidate list for the cell's 3 × 3 block; each request then filters and sorts it by its own exact position, so results stay correct.
- **Geohash 5** cells hit 99.6% but each entry covers a much larger area, so each request filters many more candidates. Cell size trades hit ratio against work per request.
- The **busiest single cell** receives 9.3% of all queries and the top 5 cells 42%. If the index were partitioned by cell with one node per partition, the node owning the stadium would get several times its share. That is the definition of a hot partition ([[d4-hot-partitions]]).

Ways to handle hotspots:

- **Replicate, do not partition, the read index.** For static places the whole index fits in memory (5 GB), so every search server has every cell, and load spreads evenly across servers regardless of where users are. This is the strongest argument for full replication.
- **Cache per cell** with a short TTL (seconds to minutes for places; a second or two for moving objects), and use request coalescing so a burst of misses for one hot cell triggers one computation ([[d5-cache-stampede]]).
- **Split hot partitions** in the moving-object design: adaptive cells (quadtree or finer S2 levels) for dense areas, so a stadium is spread over many small partitions, each owned by a different node.
- **Read replicas per hot region** for moving objects, accepting that replicas lag by a fraction of a second.
- **Degrade gracefully**: in a very dense cell, reduce the radius or return the nearest k so each response stays bounded, as the quadtree example's 7,904-place answer showed.
- **Pre-warm** caches for known events (a stadium's match schedule is public).

### Privacy

Location is sensitive. Keep precise positions only as long as needed (moving objects: seconds; search queries: do not store raw coordinates, aggregate to coarse cells for analytics). Let users control sharing in the friends-nearby variant, show approximate distances rather than exact positions to other users, and remember that repeated distance answers can be combined to locate someone (trilateration), so round distances and rate-limit queries about a specific person.

```quiz
Q: A nearby-drivers service stores driver positions in a database table and runs `UPDATE drivers SET lat=?, lon=?, geohash=? WHERE id=?` for each report, with a B-tree index on geohash. With 1 million updates a second, what is the main problem?
- [ ] Geohash cannot represent driver positions accurately enough
- [x] Every update rewrites a row and its index entry durably, which is far more write load than needed for data that is useless after a few seconds; an in-memory, region-partitioned store with TTLs fits the workload
- [ ] Reads will return stale positions because of the B-tree
- [ ] Drivers will be double-counted in searches
> Positions are high-volume, short-lived and only the latest value matters. Durable row updates with index maintenance cost disk writes and log traffic for data nobody will read again. Keeping latest positions in memory, partitioned by area, updating the cell set only when a driver crosses a cell boundary, and expiring silent drivers, matches the workload. Precision is fine at length 8 or more, and a correct update moves the index entry, so neither staleness nor double counting is the core issue.
```

## Scaling and bottlenecks

| Stage | Design | What breaks next |
|---|---|---|
| 1. Start | One database; `lat/lon BETWEEN` queries | Range scans over whole latitude bands; slow at a few million places |
| 2. Geo column | Geohash column with B-tree, or PostGIS; read replicas | Database CPU at thousands of QPS; repeated identical work |
| 3. In-memory index | Search servers hold the full geo index (about 5 GB) built from the DB; CDC updates; result cache per cell | Index build time; memory per server as data grows |
| 4. Global | Regional deployments with each region's index; S2 coverings; ranking service | Hot regions; cross-region consistency of place edits |
| 5. Moving objects | Region-partitioned in-memory stores with TTLs; adaptive partitions for dense areas | Hot cells during events; update bandwidth |

Specific bottlenecks:

- **Candidate counts in dense areas** dominate CPU. Bound them: smaller radius, nearest-k, or limit candidates per cell by a quality score.
- **Index size**: at 5 GB it is replicated everywhere. If it grew to hundreds of GB (more attributes, many more objects), shard by region and route requests by the user's cell, accepting hotspot management.
- **Details lookups** for each result page: cache place details by ID; batch fetches.

## Failure handling

**A search server crashes.** It is stateless apart from its in-memory index, which it reloads from the latest snapshot plus the change stream on restart. The load balancer stops sending it traffic in the meantime ([[d4-health-check-routing]]).

**The index builder or change stream stops.** Search continues on the last loaded index; new and edited places stop appearing. Alert on index age. Freshness degrades, availability does not.

**The places database primary fails.** Owners cannot edit for the failover period; searches and detail views continue from the index and replicas ([[d5-replica-failover]]).

**The result cache cluster fails.** Searches fall back to the in-memory index. Load per search rises, but the index was sized to serve without the cache, so latency rises rather than errors. Coalescing prevents a stampede when the cache returns.

**A region partition in the moving-object store fails.** Drivers in that region briefly vanish from results until a replica takes over and drivers' next reports (seconds later) repopulate it. Because positions are refreshed every few seconds, losing them is cheap: the state rebuilds itself.

**Clock or GPS errors.** A phone reports a position in the ocean or jumps 50 km in one second. Validate updates (maximum plausible speed) and drop outliers.

## Trade-offs

| Decision | Option A | Option B | Choose A when | Choose B when |
|---|---|---|---|---|
| Index location | In the database (geohash column, PostGIS) | In memory on search servers | Small scale; simplicity; one source of truth | Thousands of QPS; index fits in RAM |
| Cell scheme | Geohash | S2 / H3 | Simple keys; works with any store | Global uniformity; polygons; ring or aggregation queries |
| Adaptivity | Fixed precision chosen by radius | Quadtree / mixed-level coverings | Predictable cells; cache-friendly | Extreme density differences |
| Read index distribution | Fully replicated | Sharded by region | Index fits in memory | Index too large; moving objects |
| Freshness of place edits | Nightly rebuild | CDC stream | Edits are rare and can wait a day | Edits should appear in minutes |
| Result shape | Radius | Nearest k | Map views; "within walking distance" | Sparse areas; "closest open pharmacy" |
| Moving objects store | Database rows | In-memory with TTL | Low update rates; durability needed | High update rates; only latest value matters |

On the module's axes: replicated in-memory indexes give the lowest latency and best hotspot behaviour at the cost of memory and eventual consistency for edits; geohash keeps complexity low at the cost of boundary handling and uneven cells; S2 costs library complexity and buys uniform cells and tight coverings.

## A 45-minute interview walkthrough

**Minutes 0-5: requirements.** Ask: static places or moving objects? What radii? Ranking by distance only, or blended? How quickly must edits appear? Expected users and places? State: p99 under 200 ms, highly available, read-heavy, privacy of locations.

**Minutes 5-10: estimates.** "100 million users at 5 searches a day is about 6,000 QPS, 17,000 peak. 200 million places at 1 KB is 200 GB, fine for one database with replicas. The geo index at 24 bytes per place is under 5 GB, so I'll replicate it in memory on every search server instead of sharding it. Edits are about a dozen a second, so the index can be updated asynchronously."

**Minutes 10-15: API and data model.** Nearby search with radius, filters, limit and cursor; place details; owner CRUD. Places table with a derived geohash column; in-memory cell map on search servers.

**Minutes 15-22: high-level design.** Draw the read path (load balancer, search service with in-memory index, cell cache, details cache) and the write path (place service, primary DB, CDC, index builder). Walk through one search.

**Minutes 22-40: deep dives.** Spatial indexes (why B-trees struggle, geohash with its boundary problem, quadtree for density, S2 and H3, R-trees in databases). Radius search (precision from radius, 3 × 3 neighbours, haversine filtering, expansion and nearest-k correctness, ranking and pagination). Updates and hotspots (CDC versus rebuild, moving objects in memory with TTLs, cache by cell not coordinates, hot cells and replication).

**Minutes 40-45: failures and wrap-up.** Search server restart, stale index, cache loss, moving-object partition loss; privacy. Mention what you would add: text search by name, personalised ranking.

Mid-level candidates should reach a geohash or quadtree index with neighbour search and a cache. Senior candidates are expected to explain the boundary problem precisely, choose precision from the radius, size the index and decide to replicate it, separate static and moving workloads, and handle hotspots and nearest-k correctness.

## Common mistakes

- **Querying `lat BETWEEN ... AND lon BETWEEN ...` with two B-tree indexes** and expecting it to scale.
- **Searching only the user's own cell.** Always cover the neighbours and filter by true distance.
- **Choosing precision without regard to radius or latitude.** Too fine misses results; too coarse filters thousands of candidates.
- **Stopping a nearest-k search at the first k candidates.** Verify nothing unvisited could be closer.
- **Caching on exact coordinates.** Cache by cell and filter per request.
- **Sharding a 5 GB index by region** and then fighting hot partitions, instead of replicating it.
- **Treating moving objects like places**, with durable writes per update.
- **Ignoring privacy**: logging raw coordinates, showing exact positions of other people.

## Interview perspective

**"How do you find places within 2 km quickly?"** Cell-based index (geohash precision 5, or an S2 covering), fetch the 3 × 3 block, filter by haversine, rank, paginate. Explain why a plain B-tree on latitude and longitude is not enough.

**"What is the problem with geohash?"** Boundary discontinuities (close points with no shared prefix), non-uniform cells by latitude, coarse precision steps. Fixed by neighbour search and by choosing precision from the radius.

**"Geohash or quadtree?"** Geohash: simple keys in any store, fixed sizes. Quadtree: adapts to density, in memory, rebuilt or patched. Both are valid; justify with the data distribution and where the index lives.

**"How would you scale to 100,000 QPS?"** The index fits in memory, so replicate it on more search servers; cache per cell; regional deployments.

**"What changes for nearby drivers?"** Writes dominate: in-memory latest positions with TTLs, region partitioning, cell set updates only on boundary crossings, hot-cell splitting.

**Follow-ups interviewers push on:** filtering by "open now" (precompute per hour or filter at query time); polygons such as delivery zones (S2 coverings or PostGIS); multi-region data placement; ranking with personalisation; how to test correctness (compare against brute force on random points, especially near cell edges and the date line).

> [!INTERVIEW] What a strong answer sounds like
> "The geo index is only about 5 GB, so I wouldn't shard it; every search server holds all of it in memory, which also makes stadium-style hotspots a non-issue for reads. I'd pick the geohash precision from the radius so the 3-by-3 block is guaranteed to contain every answer, then filter by haversine. Edits reach the index through CDC within a minute. If we're tracking moving drivers instead, the workload flips to a million writes a second, and I'd switch to in-memory, region-partitioned latest-position stores with TTLs."

## Practice

### Easy: pick a precision

Users search with radii of 200 m, 1 km and 10 km, mostly between latitudes 35° and 55°. Using the cell-size table, which geohash precision would you use for each radius so that the 3 × 3 block is guaranteed to contain all answers?

> [!HINT] Approach and solution
> A cell's height is fixed by precision; its width shrinks by cos(latitude), which at 55° is about 0.57. Precision 7 is 153 m square at the equator (only 88 m wide at 55°): too small for 200 m. Precision 6 is 611 m tall and 1.2 km × 0.57 ≈ 700 m wide at 55°: fine for 200 m (but returns more candidates than needed). For 1 km: precision 6 is too small (611 m); precision 5 is 4.9 km tall and about 2.8 km wide at 55°: use 5. For 10 km: precision 5 is too small; precision 4 is 19.5 km tall and 39 km × 0.57 ≈ 22 km wide: use 4. Alternatively use an S2 covering, which avoids these coarse steps.

### Medium: nearest k correctly

Describe an algorithm for "the 5 nearest open pharmacies" using geohash cells that is guaranteed correct, and explain when it stops.

> [!HINT] Approach and solution
> Start at a precision suited to the typical answer distance (say precision 6). Search the user's cell and neighbours; collect open pharmacies with their haversine distances. Let d5 be the 5th smallest distance found (infinity if fewer than 5). Let R be the guaranteed covered radius: the distance from the user to the nearest edge of the searched block, which is at least one cell's smaller side. If at least 5 were found and d5 ≤ R, stop: nothing outside the block can be closer. Otherwise widen the search (the next ring of cells, or the next coarser precision with its 3 × 3 block), update R and repeat, up to a maximum distance after which you return what you have. Test against brute force with users placed on cell edges.

### Hard: friends nearby

Design "friends nearby": 50 million users share their location; each sees which of their friends (average 300) are within 5 km, updated about once a minute. Estimate the load and design the system.

> [!HINT] Approach and solution
> Assume 10 million users active at once, each reporting every 30 s: about 330,000 updates a second. A spatial index is not the best tool here, because each user only cares about their own few hundred friends, not everyone nearby. Store each active user's latest position in an in-memory store keyed by user ID with a TTL. On each update, publish it to a channel per user; each active user's session server subscribes to the channels of their active friends (pub/sub, [[d5-queue-vs-pubsub]]), computes the distance on receipt, and pushes changes to the client over a WebSocket. Fan-out is updates × active friends: if 30 of a user's friends are active, 330,000 × 30 ≈ 10 million distance checks a second spread over the session servers, which is affordable because each check is a few arithmetic operations. Shard the pub/sub by user ID with consistent hashing. A spatial index helps only for "people nearby who are not friends". Privacy: opt-in, show approximate distances, round positions, expire data quickly.

## Quick revision {#quick-revision}

- Two problems: static places (read-heavy, replicate an in-memory index) versus moving objects (write-heavy, in-memory latest positions with TTL, partition by region).
- Estimates (100M DAU × 5 searches, 3× peak, 200M places): ~6k QPS avg, ~17k peak; 200 GB records; ~5 GB geo index (fits in RAM); ~12 place writes/s; movers 5M every 5 s = 1M updates/s.
- B-trees on lat and lon separately return whole stripes of the planet; spatial indexes map 2D to keys that keep neighbours together.
- Geohash: alternate lon/lat bisection, 5 bits per base-32 char, prefixes nest; precision 5 ≈ 4.9 km, 6 ≈ 1.2 × 0.61 km, 7 ≈ 153 m (equator; width × cos lat); boundary problem: close points can share no prefix.
- Quadtree: split when a node exceeds capacity; adapts to density; in-memory; rebuild or patch.
- S2: cube faces + Hilbert curve, levels 0-30, 64-bit IDs, region coverings. H3: hexagons, 16 resolutions, equal-distance neighbours, 12 pentagons, imperfect nesting. R-tree: bounding boxes, used in spatial databases.
- Radius search: pick finest precision whose smaller side ≥ radius; fetch 3 × 3 block; filter with haversine (R ≈ 6,371 km); rank; cursor pagination.
- Expansion: coarser precision steps; nearest-k stops only when the k-th distance ≤ guaranteed covered radius.
- Date line wraps; poles clamp.
- Caching: key by (cell, radius, filters), never exact coordinates; cache the 3 × 3 candidate list and filter per request; coalesce misses.
- Hotspots: replicate the read index; split hot partitions for movers; pre-warm for events; bound candidates in dense cells.
- Privacy: no raw coordinates in logs, approximate distances for people, short retention.

## Key takeaways {#key-takeaways}

- A proximity service turns a two-dimensional question into a few one-dimensional lookups by dividing the map into cells with keys; geohash, quadtrees, S2 and H3 are different ways to draw those cells.
- Cells have edges, so a correct radius search always covers neighbouring cells and filters by true distance; precision must be chosen from the radius and latitude.
- The static-place index is small enough to replicate in memory on every server, which gives low latency and removes read hotspots; edits flow in asynchronously.
- Moving objects invert the workload into a write-heavy stream of short-lived positions, best kept in memory, partitioned by region and expired by TTL.
- Cache by cell, never by exact coordinates, and filter cached candidates per request.
- Location is personal data: minimise what is stored and logged, and never expose more precision than the product needs.
