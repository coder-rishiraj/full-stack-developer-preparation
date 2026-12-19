---
summary: A maps and navigation service draws the world at any zoom level on a billion screens, finds the fastest route across a continent in milliseconds, and keeps arrival times honest as traffic changes. This lesson designs one like Google Maps, then goes deep on map tiles served from object storage and CDNs, the road graph with routing algorithms and precomputation, and live traffic with ETA updates, ending with a 45-minute interview walkthrough.
difficulty: advanced
minutes: 115
objectives:
  - Estimate tile traffic, tile storage, concurrent navigation sessions, GPS ingest and routing load, stating every assumption
  - Explain Web Mercator tiles, raster versus vector tiles, and how pre-generated tiles are served through object storage and a CDN
  - Compare Dijkstra, A*, bidirectional search and contraction hierarchies, and explain why road routing depends on precomputation
  - Design a live-traffic pipeline from GPS probes to segment speeds, ETAs and rerouting decisions
  - Walk through failures and present a maps design in a 45-minute interview
---

## Introduction

A **maps and navigation service** does three different jobs behind one app. It **renders the map**: whatever part of the world you look at, at whatever zoom, appears within a fraction of a second. It **plans routes**: given a start and a destination, it returns the fastest way to drive, walk, cycle or take transit, with turn-by-turn directions. And it **predicts and updates arrival times** from live traffic, rerouting drivers around a crash that happened two minutes ago. Google Maps, Apple Maps, Waze and the navigation in every ride-hailing and delivery app are built from these pieces; [[d10-proximity-service]] (search for places near you) is usually a fourth piece beside them.

An analogy: a national atlas publisher, a team of route planners and a traffic radio station working together. The publisher prints the country as a stack of map sheets, from one sheet showing the whole country down to thousands of street-level sheets, and keeps copies in every bookshop so readers can grab the sheet they need (pre-generated tiles in object storage, copies in CDN caches). The route planners do not trace roads across all the street sheets for every request; they keep a separate motorway map and memorised fast connections between major junctions (precomputation over the road graph). The radio station collects reports from drivers on the road and announces slowdowns, and planners adjust routes (live traffic). The analogy breaks on scale and speed: the "radio station" hears from millions of phones every second, and the planners answer thousands of requests a second in milliseconds each.

Interviewers like this problem because the three jobs have very different shapes: tile serving is a static-content delivery problem dominated by bandwidth and caching, routing is an algorithms problem where precomputation buys several orders of magnitude, and traffic is a streaming problem with noisy data. A strong answer recognises the three, sizes each, and goes deep on the one the interviewer cares about. This lesson follows the module's fixed structure: requirements, estimates, API, data model, high-level design, three deep dives, scaling, failures, trade-offs and an interview walkthrough.

## Before you start

- **Object storage and CDNs** for serving static files at scale. See [[d5-object-storage]], [[d5-cdn]] and [[d5-cdn-ttl-invalidation]].
- **Graphs and Dijkstra's algorithm**. See [[a8-dijkstra]] and [[a8-dijkstra-priority-queue]].
- **Event streaming and stream processing** for GPS ingest. See [[d5-event-streaming]] and [[d5-batch-vs-stream]].
- **Spatial cells and geohash** from [[d10-proximity-service]]; tiles are a close relative.
- **Partitioning and caching** fundamentals. See [[d5-data-partitioning]] and [[d5-caching]].
- **WebSockets or push** for sending updates to a navigating client. See [[d6-websockets]].

## Requirements

### Functional requirements

1. **View the map**: pan and zoom anywhere in the world, from the whole planet to individual buildings, with labels in the user's language.
2. **Route**: given an origin, a destination and a mode (driving, walking, cycling), return the fastest route and a few alternatives, with distance, ETA and turn-by-turn instructions.
3. **Navigate**: follow the user's position along the route, give instructions at the right moments, and **reroute** when they leave the route or traffic changes.
4. **Live traffic**: show congestion on the map and use it in ETAs.
5. **Search** for addresses and places (geocoding), treated as a neighbouring system here.

Out of scope unless asked: public-transit timetables, street-level imagery, offline maps (discussed as a follow-up), the map-making pipeline that turns satellite imagery and surveys into map data (mentioned where it touches the design).

### Non-functional requirements

- **Fast map rendering**: a screen of map should appear in well under a second, and panning should feel continuous.
- **Fast routing**: a route in a few hundred milliseconds end to end, even across a continent.
- **Accurate ETAs**: within a few minutes for an hour-long trip; users judge the product by this.
- **Freshness**: traffic reflected within a minute or two; map data changes (new roads, closures) within days, urgent closures faster.
- **High availability**: navigation is used while driving; an outage mid-trip is dangerous. The client must degrade gracefully when the network drops.
- **Scale**: around a billion daily users of the map, tens of millions of navigation sessions a day.
- **Battery and data**: the client should not drain the phone or the data plan.

## Scale estimates

Assume **1 billion daily users** fetching **30 tiles** each after their own device cache, **100 million navigation sessions** a day lasting **25 minutes** on average, phones sampling GPS **every second** and uploading **every 15 seconds** in batches, **3 route computations** per session (initial, reroutes, alternatives), a peak of **2×** average, tiles up to **zoom 21** averaging **15 KB** each, of which only **10%** at high zoom contain anything worth storing.

```js title="maps-estimate.js"
// Back-of-the-envelope numbers for a maps and navigation service. Assumptions are named.
const DAU = 1e9;                    // people who open the map each day
const TILE_VIEWS_PER_USER = 30;     // tile requests per user per day after client caching
const NAV_SESSIONS_PER_DAY = 100e6; // turn-by-turn navigation sessions per day
const NAV_MINUTES = 25;             // average session length
const GPS_EVERY_S = 1;              // client samples GPS every second...
const UPLOAD_EVERY_S = 15;          // ...and uploads a batch every 15 seconds
const ROUTES_PER_SESSION = 3;       // initial route + reroutes + alternatives
const PEAK_FACTOR = 2;
const MAX_ZOOM = 21;
const TILE_KB = 15;                 // average stored vector tile (assumed)
const NON_EMPTY_SHARE = 0.1;        // share of high-zoom tiles that contain anything (assumed)

const f = (n) => Math.round(n).toLocaleString("en-US");
const tileQps = (DAU * TILE_VIEWS_PER_USER) / 86400;
console.log("tile requests/s     avg", f(tileQps), " peak", f(tileQps * PEAK_FACTOR));
let tiles = 0;
for (let z = 0; z <= MAX_ZOOM; z++) tiles += 4 ** z;
console.log("tiles zoom 0..21   ", (tiles / 1e12).toFixed(2), "trillion");
console.log("stored if 10% kept ", ((tiles * NON_EMPTY_SHARE * TILE_KB * 1e3) / 1e15).toFixed(1), "PB");
const concurrent = (NAV_SESSIONS_PER_DAY * NAV_MINUTES * 60) / 86400;
console.log("concurrent navigators avg", f(concurrent), " peak", f(concurrent * PEAK_FACTOR));
console.log("GPS points/s at peak ", f((concurrent * PEAK_FACTOR) / GPS_EVERY_S),
  " upload requests/s", f((concurrent * PEAK_FACTOR) / UPLOAD_EVERY_S));
console.log("route requests/s     avg", f((NAV_SESSIONS_PER_DAY * ROUTES_PER_SESSION) / 86400),
  " peak", f((NAV_SESSIONS_PER_DAY * ROUTES_PER_SESSION * PEAK_FACTOR) / 86400));
```

```output
tile requests/s     avg 347,222  peak 694,444
tiles zoom 0..21    5.86 trillion
stored if 10% kept  8.8 PB
concurrent navigators avg 1,736,111  peak 3,472,222
GPS points/s at peak  3,472,222  upload requests/s 231,481
route requests/s     avg 3,472  peak 6,944
```

What each line means for the design:

- **About 350,000 tile requests a second, 700,000 at peak.** That is far beyond what an application server fleet should handle, but trivial for a CDN as long as the tiles are static files with good cache hit ratios. Tile serving is a content-delivery problem.
- **5.86 trillion possible tiles from zoom 0 to 21.** Each zoom level has four times as many tiles as the one above (4^z), so the deepest levels dominate. Most of them are ocean, desert or forest with nothing to draw, which is why real systems either skip empty tiles, store one shared "empty ocean" tile, or generate high-zoom tiles on demand.
- **About 9 PB if 10% of tiles are stored.** Object storage handles it; with on-demand generation for the deepest zooms it can be much smaller.
- **About 1.7 million concurrent navigators on average, 3.5 million at peak**, from Little's law (100 million sessions × 25 minutes ÷ minutes in a day).
- **3.5 million GPS points a second at peak, in about 230,000 upload requests a second.** Batching every 15 seconds cuts request overhead fifteenfold; the points themselves still need a streaming pipeline that can absorb millions of events a second ([[d5-event-streaming]]).
- **About 3,500 route computations a second, 7,000 at peak.** Modest in count, but each one on a continental road graph is expensive unless the graph has been preprocessed. That is the subject of the routing deep dive.

> [!NOTE] Three workloads, three architectures
> Tiles are static bytes, so serve them from a CDN. Routing is CPU-bound graph search over an in-memory structure, so run it on a dedicated, preprocessed routing fleet. Traffic is a high-volume event stream, so run a stream-processing pipeline. Mixing them into one service is the first thing to avoid.

## API

```http title="maps-api.http"
# Tiles: static, cacheable URLs. z = zoom, x/y = tile column/row, v = data version.
GET https://tiles.cdn.example/v2025-12-01/vector/15/16372/10896.mvt
-> 200 (application/vnd.mapbox-vector-tile, Cache-Control: public, max-age=2592000, immutable)

# Traffic overlay tiles change every minute or two: short cache lifetime.
GET https://tiles.cdn.example/traffic/15/16372/10896.mvt?t=202612191030
-> 200 (Cache-Control: public, max-age=60)

# Routing.
POST /v1/routes
{ "origin": { "lat": 51.5007, "lon": -0.1246 }, "destination": { "lat": 51.4545, "lon": -2.5879 },
  "mode": "driving", "depart_at": "now", "alternatives": 2, "avoid": ["tolls"] }
-> 200 { "routes": [ { "route_id": "r_7c2", "distance_m": 189400, "eta_s": 8040,
           "polyline": "<encoded polyline>", "steps": [ { "instruction": "Turn left onto ...", ... } ],
           "traffic_delay_s": 540 } , ... ] }

# Navigation session: batched GPS upload; the response may carry ETA updates or a new route.
POST /v1/nav/sessions/ns_19/positions
{ "points": [ { "t": 1766140200, "lat": 51.4991, "lon": -0.1301, "speed": 13.2, "heading": 271 }, ... ] }
-> 200 { "eta_s": 7920, "reroute": null }
```

Design notes: tile URLs contain a **data version**, so a tile's content never changes for a given URL and can be cached for a month; publishing new map data means publishing a new version path, not purging caches. Traffic tiles are separate and short-lived for the opposite reason. Routes are returned as an encoded **polyline** (a compact string encoding of the coordinates) plus steps. GPS positions are sent in batches; a navigating client may also keep a WebSocket open so the server can push "accident ahead, faster route available" without waiting for the next upload ([[d6-websockets]]).

## Data model

Map data and the structures derived from it:

```text title="data, stores and access patterns"
Map source data (versioned; Git-like history of edits)
  nodes(id, lat, lon), ways(id, node_ids[], tags), relations(...)       -> distributed DB / files
Road graph (derived, rebuilt per map release)
  junction(id, lat, lon)
  segment(id, from_junction, to_junction, length_m, road_class,
          speed_limit, one_way, turn_restrictions, geometry)             -> in memory on routing nodes
  ch_shortcuts / partition overlays (derived by preprocessing)            -> in memory on routing nodes
Tiles (derived, per release and zoom)
  /{version}/{layer}/{z}/{x}/{y}.mvt                                      -> object storage + CDN
Traffic
  probe(device_hash, t, lat, lon, speed, heading)                         -> stream, short retention
  segment_speed(segment_id, minute, speed, confidence)                    -> in-memory KV + time series
  historical_profile(segment_id, weekday, 15-min slot, typical_speed)     -> batch-built table
Navigation sessions
  session(id, user, route_id, position, eta, last_seen)                  -> in-memory KV with TTL
```

The source map is a large, slowly changing dataset maintained by a separate map-making pipeline (editors, satellite imagery, government data, user reports). Everything the serving system uses is **derived** from a numbered release of it: tiles, the road graph and the routing precomputation. Deriving everything from one release keeps them consistent (a road that appears on the map is also routable).

## High-level design

```mermaid title="Three pipelines behind one app"
flowchart LR
  APP["Mobile and web clients"] --> CDN["CDN edge caches"]
  CDN --> OS[("Tile object storage")]
  APP --> GW["API gateway"]
  GW --> RS["Routing service (in-memory graph)"]
  GW --> NAV["Navigation sessions"]
  NAV --> ING["GPS ingest"]
  ING --> LOG["Probe event log"]
  LOG --> TP["Traffic processor: map-match, speeds"]
  TP --> SPD[("Live segment speeds")]
  SPD --> RS
  SPD --> TT["Traffic tile generator"]
  TT --> OS
  MD["Map data release"] --> BLD["Offline builders: tiles, graph, precompute"]
  BLD --> OS
  BLD --> RS
```

What to notice: map tiles never touch the API servers (clients read them from the CDN); the routing service holds a preprocessed graph in memory and reads live speeds from a fast store; GPS data flows one way through a log into the traffic processor, whose output feeds both routing and the traffic overlay tiles. The offline builders turn each map release into tiles and graphs.

The life of a navigation trip:

1. The app shows the map from tiles in its device cache and the CDN.
2. The user asks for a route; the **routing service** snaps origin and destination to the nearest road segments, runs a preprocessed shortest-path query using current segment speeds, and returns routes with ETAs.
3. While driving, the app tracks GPS locally (instructions are timed on the device, so they work without network), and uploads batches every 15 seconds.
4. The **traffic processor** matches everyone's points to road segments and computes current speeds per segment each minute.
5. The **navigation service** recomputes the ETA for active sessions whose route crosses changed segments, and if a much faster route appears, offers or applies a reroute.

## Map tiles, object storage and CDN {#d10-maps-tiles}

A **map tile** is a small square piece of the map at one zoom level, identified by three numbers: zoom `z`, column `x` and row `y`. The client works out which tiles cover the screen, downloads them (in parallel, from a cache), and draws them side by side. Pre-cutting the world into tiles turns "render this arbitrary rectangle of the world" into "fetch these 15 files", which is something CDNs do extremely well.

### The tile pyramid and Web Mercator

Almost all web maps use the **Web Mercator** projection (EPSG:3857), which maps the globe onto a square by stretching areas toward the poles; latitudes beyond about ±85.05° are cut off so the result is exactly square. At zoom 0 the whole world is one tile. Each zoom level splits every tile into four, so zoom `z` has 2^z × 2^z tiles. Each tile is traditionally 256 × 256 pixels (vector tiles are often drawn at 512). This "slippy map" scheme, popularised by OpenStreetMap and Google Maps, numbers `x` from the date line eastwards and `y` from the north edge southwards.

```js title="tiles.js"
// Web Mercator ("slippy map") tile maths: which tile holds a point, and which tiles
// a phone screen needs at a given zoom.
function lonLatToTile(lon, lat, z) {
  const n = 2 ** z;
  const x = Math.floor(((lon + 180) / 360) * n);
  const rad = (lat * Math.PI) / 180;
  const y = Math.floor(((1 - Math.log(Math.tan(rad) + 1 / Math.cos(rad)) / Math.PI) / 2) * n);
  return { z, x, y };
}
function tileToLonLat(x, y, z) {                       // north-west corner of a tile
  const n = 2 ** z;
  const lon = (x / n) * 360 - 180;
  const lat = (Math.atan(Math.sinh(Math.PI * (1 - (2 * y) / n))) * 180) / Math.PI;
  return { lon, lat };
}
// Quadkey: one digit per zoom level, so a tile's key is a prefix of its children's keys.
function quadkey({ z, x, y }) {
  let key = "";
  for (let i = z; i > 0; i--) {
    const mask = 1 << (i - 1);
    key += ((x & mask ? 1 : 0) + (y & mask ? 2 : 0)).toString();
  }
  return key;
}

const london = [-0.1278, 51.5074];
for (const z of [0, 5, 10, 15]) {
  const t = lonLatToTile(...london, z);
  console.log(`zoom ${String(z).padStart(2)}: tile ${t.x}/${t.y}` +
    `  url /tiles/${z}/${t.x}/${t.y}.mvt` +
    `  quadkey ${quadkey(t) || "(root)"}`);
}

// Ground width of one 256-pixel tile at the equator and in London.
const EARTH_CIRCUMFERENCE_KM = 40075;
const dist = (km) => (km >= 1 ? km.toFixed(1) + " km" : (km * 1000).toFixed(0) + " m");
for (const z of [0, 10, 15, 18]) {
  const km = EARTH_CIRCUMFERENCE_KM / 2 ** z;
  console.log(`zoom ${z}: tile width ${dist(km)} at equator,` +
    ` ${dist(km * Math.cos((51.5 * Math.PI) / 180))} in London`);
}

// A phone screen of 390 x 844 CSS pixels centred on London at zoom 15.
const z = 15, centre = lonLatToTile(...london, z);
const cols = Math.ceil(390 / 256) + 1, rows = Math.ceil(844 / 256) + 1;   // +1 for partial tiles
console.log(`screen at zoom ${z}: about ${cols} x ${rows} = ${cols * rows} tiles` +
  ` around ${centre.x}/${centre.y}`);
const nw = tileToLonLat(centre.x, centre.y, z), se = tileToLonLat(centre.x + 1, centre.y + 1, z);
console.log("centre tile covers lon", nw.lon.toFixed(4), "to", se.lon.toFixed(4),
  " lat", se.lat.toFixed(4), "to", nw.lat.toFixed(4));
```

```output
zoom  0: tile 0/0  url /tiles/0/0/0.mvt  quadkey (root)
zoom  5: tile 15/10  url /tiles/5/15/10.mvt  quadkey 03131
zoom 10: tile 511/340  url /tiles/10/511/340.mvt  quadkey 0313131311
zoom 15: tile 16372/10896  url /tiles/15/16372/10896.mvt  quadkey 031313131130100
zoom 0: tile width 40075.0 km at equator, 24947.3 km in London
zoom 10: tile width 39.1 km at equator, 24.4 km in London
zoom 15: tile width 1.2 km at equator, 761 m in London
zoom 18: tile width 153 m at equator, 95 m in London
screen at zoom 15: about 3 x 5 = 15 tiles around 16372/10896
centre tile covers lon -0.1318 to -0.1208  lat 51.5019 to 51.5087
```

Reading the output:

- London is tile `511/340` at zoom 10 and `16372/10896` at zoom 15; the URL path is simply `/z/x/y`. Each zoom roughly doubles the tile numbers.
- The **quadkey** writes the same tile as one digit per zoom level (0-3 for the quadrant), so a tile's key is a prefix of all its children's keys, exactly like geohash prefixes ([[d10-proximity-service]]). Quadkeys are handy as storage keys because a prefix scan returns a whole area at all deeper zooms.
- A zoom-15 tile is 1.2 km wide at the equator but only 761 m in London: Mercator stretches high latitudes, so tiles there cover less ground.
- A phone screen needs about 15 tiles at one zoom. Panning brings in a row or column at a time; zooming in fetches four times as many tiles over the same area, which is why clients keep the parent tile on screen, scaled up, until the children arrive.

### Raster tiles versus vector tiles

**Raster tiles** are pre-rendered images (PNG or JPEG). The server does all the drawing; the client only displays pictures. They are simple and work everywhere, but every visual change (a new colour scheme, dark mode, another language for labels) means re-rendering and storing a whole new set of tiles, and rotating or tilting the map makes labels turn upside down.

**Vector tiles** contain the geometry and attributes (this line is a primary road named "Strand"; this polygon is a park) encoded compactly, commonly in the Mapbox Vector Tile format, which uses Protocol Buffers. The client draws them with the GPU using a style. One set of tiles serves every style, language and device resolution; the map can rotate and tilt smoothly with labels kept upright; tiles are usually smaller than equivalent images. The costs are client-side rendering work and more complex clients. Most major mapping apps moved to vector tiles in the 2010s; raster remains common for satellite imagery, which is a photograph and cannot be vectorised.

### Generating tiles

Tiles are **derived data**, produced by an offline pipeline from each map release:

1. For each zoom level, decide what to include: at zoom 5, countries, big cities and motorways; at zoom 15, every street and building. This **generalisation** (simplifying geometries, dropping minor features at low zoom) is the expensive and artistic part.
2. Cut features into tiles, clip them at tile boundaries (with a small buffer so lines join smoothly), encode and compress.
3. Write each tile to **object storage** under a versioned key such as `v2025-12-01/vector/15/16372/10896.mvt` ([[d5-object-storage]]).

The pipeline is embarrassingly parallel: each tile depends only on the features inside it, so it runs as a large batch job. Rather than regenerating the whole planet for every edit, incremental pipelines regenerate only tiles whose area contains changed features. For the deepest zooms, many systems generate tiles **on demand**: a cache miss triggers rendering of that one tile, which is then stored. Ocean and empty land tiles are deduplicated: thousands of identical "all water" tiles can point to one object.

### Serving through a CDN

Tiles are ideal CDN content: static, immutable per version, small and requested by millions of people for the same popular areas ([[d5-cdn]]).

- **Immutable URLs with long cache lifetimes.** Because the version is in the path, caches can keep a tile for weeks (`Cache-Control: max-age=2592000, immutable`). A new map release switches clients to a new version path; no purge is needed.
- **High hit ratios from skew.** Map views concentrate on cities and low zoom levels. Zoom 0-10 has about 1.4 million tiles in total, which every edge can hold; cities at high zoom are popular in their own region, so regional edges hold their own cities. The long tail (a forest at zoom 19) misses to an origin shield and then to object storage.
- **Client caching.** Apps keep recently used tiles on the device, so returning to your neighbourhood costs nothing. This is why the estimate assumed 30 network tile requests per user per day after the device cache.
- **Traffic tiles** are a separate layer with short lifetimes (about a minute), served through the same CDN; or the client draws traffic colours itself from a compact per-segment speed feed, which avoids regenerating tiles.
- **Offline maps** are the extreme of client caching: the app downloads a region's tiles and routing data in advance.

```quiz
Q: A team serves map tiles from URLs like `/tiles/15/16372/10896.png` and, after each weekly map update, purges the whole CDN. What is the main problem, and the fix?
- [ ] Tiles should be stored in a relational database instead
- [x] Every purge empties caches worldwide, so the origin is hit by a flood of misses at once; putting a data version in the URL lets new tiles be fetched gradually while old cached ones stay valid until clients switch
- [ ] PNG tiles cannot be cached by CDNs
- [ ] The zoom level should not be part of the URL
> Purging hundreds of millions of cached tiles at once turns a weekly release into a self-inflicted cache stampede: hit ratios drop to near zero and the tile origin must serve everything. With versioned, immutable URLs, the new version is fetched as clients move to it, popular tiles warm quickly, and nothing has to be purged. Databases are the wrong store for billions of static files, PNGs cache fine, and zoom is essential to the address.
```

## Road graph, routing and precomputation {#d10-maps-routing-graph}

Routing finds the fastest path through the **road graph**: a directed graph whose **nodes** are junctions and whose **edges** are road segments between them, each with a **weight** equal to the time it takes to drive (length divided by expected speed). The edges are directed because of one-way streets, and turns can carry their own costs and restrictions ("no left turn"). A continental road network has tens to hundreds of millions of nodes. The algorithmic question is how to answer thousands of shortest-path queries a second on a graph that size in milliseconds.

### Building the graph

The graph is derived from the map data in each release: every drivable road becomes one or more directed edges; junctions become nodes; road class, speed limit, surface and historical traffic give each edge a default travel time; turn restrictions are encoded either as forbidden edge pairs or by turning each road segment into a node in an "edge-based" graph so turns become edges with costs. Different travel modes (car, bicycle, walking) get different graphs or different weights on the same one.

Origin and destination are first **snapped** to the nearest suitable road segment, using a spatial index over segment geometries (the techniques of [[d10-proximity-service]]). Snapping matters more than it looks: a point at the edge of a motorway should snap to the local road beside it if that is where the car actually is.

### Dijkstra and why it is too slow

**Dijkstra's algorithm** settles nodes in order of distance from the start, using a priority queue, until it settles the destination ([[a8-dijkstra]]). It is correct for non-negative weights, and its work grows with the number of nodes closer than the destination. For a 300 km trip, that is a disc 300 km across: millions of junctions, roughly a second or more of CPU per query on a large network. At thousands of queries a second, that is far too slow, and it gets worse for longer trips.

### A* and bidirectional search

**A\*** adds a heuristic: an estimate of the remaining time from each node to the destination, which pulls the search toward the target. If the estimate never overestimates (it is **admissible**), A* still finds the optimal path. For travel time, straight-line distance divided by the fastest speed on the network is admissible. In practice the gain on road networks is limited, because the heuristic must assume the fastest possible road everywhere, so it is weak. **Bidirectional Dijkstra** runs one search forward from the origin and one backward from the destination and stops when they meet, which roughly halves the area searched (two small discs instead of one big one).

### Precomputation: contraction hierarchies

The breakthrough for road routing is to spend hours **preprocessing** the graph once per map release so each query explores only a tiny part of it. The best-known technique is **contraction hierarchies** (CH), published by Geisberger and colleagues in 2008.

The idea follows how people drive: a long trip uses local roads near the start, then ever more important roads, then local roads again near the end. CH makes this exact:

1. Put all nodes in an order of "importance", with quiet residential junctions first and motorway interchanges last.
2. **Contract** nodes one at a time in that order. Contracting node `v` removes it from the graph; for every pair of its remaining neighbours `u` and `w` where the shortest path from `u` to `w` went through `v`, add a **shortcut** edge `u → w` with the combined weight, so distances between remaining nodes are preserved. A short local search (a **witness search**) checks whether some other path is already as short, in which case no shortcut is needed.
3. At query time, run a bidirectional search in which **each side only moves to more important nodes**. The forward search climbs from the origin, the backward search climbs from the destination, and they meet near the top of the hierarchy. The best meeting point gives the shortest distance; the shortcuts are unpacked into original road segments to produce the route.

The simulation below builds a 40 × 40 grid of streets with faster arterial roads every eighth row and column, then compares the work done by Dijkstra, A* and a CH query on 200 random trips, checking that all three find the same travel times.

```js title="routing.js"
// Shortest travel time on a grid road network: Dijkstra, A*, and a contraction
// hierarchy (CH) built once in advance. Counts "settled" nodes as the measure of work.
class Heap {                                    // binary min-heap of [key, node]
  constructor() { this.a = []; }
  push(k, v) {
    const a = this.a; a.push([k, v]);
    for (let i = a.length - 1; i > 0;) {
      const p = (i - 1) >> 1; if (a[p][0] <= a[i][0]) break;
      [a[p], a[i]] = [a[i], a[p]]; i = p;
    }
  }
  pop() {
    const a = this.a, top = a[0], last = a.pop();
    if (a.length) {
      a[0] = last;
      for (let i = 0; ;) {
        const l = 2 * i + 1, r = l + 1; let m = i;
        if (l < a.length && a[l][0] < a[m][0]) m = l;
        if (r < a.length && a[r][0] < a[m][0]) m = r;
        if (m === i) break; [a[m], a[i]] = [a[i], a[m]]; i = m;
      }
    }
    return top;
  }
  get size() { return this.a.length; }
}

// 40 x 40 grid, 0.5 km blocks. Every 8th row and column is an arterial road at 80 km/h;
// other streets are 30 km/h. Weights are travel times in seconds; roads are two-way.
const N = 40, BLOCK_KM = 0.5;
const id = (r, c) => r * N + c;
const xy = (v) => [(v % N) * BLOCK_KM, Math.floor(v / N) * BLOCK_KM];
const adj = Array.from({ length: N * N }, () => new Map());
const addEdge = (u, v, w) => {
  if (!adj[u].has(v) || adj[u].get(v) > w) { adj[u].set(v, w); adj[v].set(u, w); }
};
for (let r = 0; r < N; r++) for (let c = 0; c < N; c++) {
  if (c + 1 < N) addEdge(id(r, c), id(r, c + 1), (BLOCK_KM / (r % 8 === 0 ? 80 : 30)) * 3600);
  if (r + 1 < N) addEdge(id(r, c), id(r + 1, c), (BLOCK_KM / (c % 8 === 0 ? 80 : 30)) * 3600);
}

function search(graph, s, t, h = () => 0) {     // Dijkstra, or A* when h is given
  const dist = new Map([[s, 0]]), done = new Set(), pq = new Heap();
  pq.push(h(s), s);
  while (pq.size) {
    const [, u] = pq.pop();
    if (done.has(u)) continue;
    done.add(u);
    if (u === t) break;
    for (const [v, w] of graph[u]) {
      const d = dist.get(u) + w;
      if (d < (dist.get(v) ?? Infinity)) { dist.set(v, d); pq.push(d + h(v), v); }
    }
  }
  return { time: dist.get(t), settled: done.size };
}
// Straight-line distance at the top speed never overestimates the remaining time.
const aStarH = (t) => (v) => {
  const [x1, y1] = xy(v), [x2, y2] = xy(t);
  return (Math.hypot(x1 - x2, y1 - y2) / 80) * 3600;
};

// ---- Contraction hierarchy preprocessing ----
const g = adj.map((m) => new Map(m));            // working copy that gains shortcuts
const rank = new Array(N * N).fill(-1);
let shortcuts = 0;
// Is there a path u -> target no longer than `limit` that avoids `skip`? The search is
// capped at 60 nodes; giving up early only adds an unneeded shortcut, never a wrong answer.
function witness(u, target, limit, skip) {
  const dist = new Map([[u, 0]]), pq = new Heap(); pq.push(0, u);
  let settled = 0;
  while (pq.size && settled++ < 60) {
    const [d, x] = pq.pop();
    if (d > limit) return false;
    if (x === target) return true;
    if (d > dist.get(x)) continue;
    for (const [y, w] of g[x]) {
      if (y === skip || rank[y] !== -1) continue;
      const nd = d + w;
      if (nd < (dist.get(y) ?? Infinity)) { dist.set(y, nd); pq.push(nd, y); }
    }
  }
  return false;
}
function neededShortcuts(v) {
  const nb = [...g[v]].filter(([u]) => rank[u] === -1), out = [];
  for (let i = 0; i < nb.length; i++) for (let j = i + 1; j < nb.length; j++) {
    const [u, wu] = nb[i], [w, ww] = nb[j];
    if (!witness(u, w, wu + ww, v)) out.push([u, w, wu + ww]);
  }
  return { out, degree: nb.length };
}
const priority = (v) => { const { out, degree } = neededShortcuts(v); return out.length - degree; };
const pq = new Heap();
for (let v = 0; v < N * N; v++) pq.push(priority(v), v);
let order = 0;
while (pq.size) {
  const [p, v] = pq.pop();
  if (rank[v] !== -1) continue;
  const now = priority(v);
  if (now > p) { pq.push(now, v); continue; }    // lazy update: re-queue if it got worse
  for (const [u, w, d] of neededShortcuts(v).out) {
    if (!g[u].has(w) || g[u].get(w) > d) { g[u].set(w, d); g[w].set(u, d); shortcuts++; }
  }
  rank[v] = order++;
}
// Query graph: keep only edges that go "up" the hierarchy.
const up = g.map((m, v) => new Map([...m].filter(([u]) => rank[u] > rank[v])));

function chQuery(s, t) {                          // bidirectional upward Dijkstra
  const df = new Map([[s, 0]]), db = new Map([[t, 0]]);
  const run = (start, dist) => {
    const pq = new Heap(); pq.push(0, start); const done = new Set();
    while (pq.size) {
      const [d, u] = pq.pop();
      if (done.has(u)) continue; done.add(u);
      for (const [v, w] of up[u]) {
        if (d + w < (dist.get(v) ?? Infinity)) { dist.set(v, d + w); pq.push(d + w, v); }
      }
    }
    return done.size;
  };
  const settled = run(s, df) + run(t, db);
  let best = Infinity;
  for (const [v, d] of df) if (db.has(v)) best = Math.min(best, d + db.get(v));
  return { time: best, settled };
}

let seed = 11;
const rand = () => ((seed = (Math.imul(seed, 1664525) + 1013904223) >>> 0) / 2 ** 32);
const totals = { dijkstra: 0, astar: 0, ch: 0 };
let mismatches = 0;
const PAIRS = 200;
for (let i = 0; i < PAIRS; i++) {
  const s = Math.floor(rand() * N * N), t = Math.floor(rand() * N * N);
  const a = search(adj, s, t), b = search(adj, s, t, aStarH(t)), c = chQuery(s, t);
  if (Math.abs(a.time - b.time) > 1e-6 || Math.abs(a.time - c.time) > 1e-6) mismatches++;
  totals.dijkstra += a.settled; totals.astar += b.settled; totals.ch += c.settled;
}
console.log(`graph: ${N * N} junctions, ${adj.reduce((n, m) => n + m.size, 0) / 2} road segments`);
console.log(`CH preprocessing added ${shortcuts} shortcuts`);
for (const [k, v] of Object.entries(totals)) {
  console.log(`${k.padEnd(9)} average settled nodes per query: ${(v / PAIRS).toFixed(0)}`);
}
console.log("answers that differ from Dijkstra:", mismatches);
const ex = search(adj, id(1, 1), id(38, 37));
console.log(`example corner-to-corner: ${(ex.time / 60).toFixed(1)} minutes`);
```

```output
graph: 1600 junctions, 3120 road segments
CH preprocessing added 2565 shortcuts
dijkstra  average settled nodes per query: 753
astar     average settled nodes per query: 244
ch        average settled nodes per query: 126
answers that differ from Dijkstra: 0
example corner-to-corner: 31.9 minutes
```

Reading the output:

- All three methods agree on every one of the 200 trips: A* and CH are exact, not approximations.
- **Dijkstra settles about 750 of the 1,600 junctions per query**, nearly half the graph, because it spreads in all directions until it reaches the destination.
- **A\* settles about 240**, using the straight-line heuristic at arterial speed.
- **CH settles about 125**, after preprocessing added 2,565 shortcuts (almost as many as the original 3,120 segments). A grid is a poor case for CH, because every junction looks equally important; real road networks have a strong hierarchy (residential streets, main roads, motorways), and on continental networks published results show CH queries settling only hundreds of nodes and finishing in around a millisecond, thousands of times faster than Dijkstra.
- The cost moved to preprocessing: computing the order and the shortcuts. On a continental network this takes minutes to hours and is repeated for every map release.

### Precomputation and live traffic

Plain CH has a weakness: the order and shortcuts are computed for one set of weights. When traffic changes the weight of a segment, every shortcut that contains it becomes wrong. Two approaches handle this:

- **Customisable route planning** (CRP), described by Microsoft Research around 2011, splits preprocessing in two. The slow, **metric-independent** part partitions the graph into nested cells and is computed once per map release. The fast **customisation** part recomputes the shortest distances across each cell's boundary for the current weights, taking seconds for a whole continent, and can run every minute with fresh traffic. Queries then search the origin and destination cells in detail and jump across the rest using the cell overlays. OSRM, a widely used open-source router, offers both CH and a multi-level variant of this idea ("MLD").
- **Customisable contraction hierarchies** keep a fixed node order and recompute only shortcut weights when weights change.

Other practical pieces: **alternative routes** (find paths that share little with the best one and are not much longer); **time-dependent routing** (the weight of a segment depends on the time you reach it, so a trip leaving at 7:30 sees rush hour arriving 40 minutes later); and **partitioning the routing fleet**: a continental graph with precomputation fits in the memory of one large server (tens of gigabytes), so routing servers usually hold whole regions and are replicated for throughput, rather than splitting a single query across machines.

```quiz
Q: Why does contraction-hierarchy routing answer queries thousands of times faster than Dijkstra on a continental road network, while still returning exactly the shortest path?
- [ ] It uses a heuristic that skips paths unlikely to be optimal, accepting a small error
- [x] Preprocessing adds shortcut edges that preserve shortest distances, so each query searches only upward through a small set of important nodes from both ends
- [ ] It caches the answer for every pair of junctions
- [ ] It only considers motorways
> Contracting nodes in order of importance and adding shortcuts wherever a shortest path passed through a removed node keeps every distance exact. Queries then climb the hierarchy from both ends and meet near the top, visiting hundreds of nodes instead of millions. No approximation is involved; storing all pairs would need about n² entries, impossible for 100 million nodes; and local roads are still used near the start and end.
```

## Live traffic and ETA updates {#d10-maps-live-traffic}

**Live traffic** is the system's estimate of how fast cars are moving on each road segment right now, built from the GPS positions that navigating phones (and other sources) send. It feeds three things: the colours on the traffic layer, the weights used for routing, and the **estimated time of arrival** (ETA) for each active trip. A good traffic pipeline turns millions of noisy, irregular position reports a second into a stable, minute-by-minute speed per segment, quickly enough that a crash two minutes ago changes the routes of the drivers heading toward it.

### From GPS probes to segment speeds

The phones that send positions are called **probes**. Their reports arrive in batches every 15 seconds, out of order across devices, with GPS errors of several metres (worse among tall buildings). The pipeline, running on a stream processor reading the probe log ([[d5-streams]]):

1. **Anonymise.** Strip user identity; use a rotating per-trip identifier, and drop the first and last minutes of trips so that homes cannot be inferred. Probe data is personal location data and must be treated as such.
2. **Map-match.** Decide which road segment each point is on. Snapping each point to the nearest road fails at junctions and on parallel roads (a motorway beside a service road). **Map matching** considers the whole sequence: a standard approach models the true road segments as hidden states of a Hidden Markov Model, scoring each candidate by distance from the GPS point and by whether consecutive candidates are connected by a plausible driving path, and picks the most likely sequence.
3. **Compute traversal speeds**: from consecutive matched points, how fast this car moved along each segment.
4. **Aggregate per segment per time window** (say each minute), using a **median** or trimmed mean rather than a plain average, so one delivery van stopping to unload does not mark the road as jammed and one motorcyclist weaving through traffic does not mark it as clear.
5. **Blend with history.** Many segments have few or no probes in a given minute. Each segment has a **historical profile**: typical speed for each 15-minute slot of the week, built offline from months of data. With enough live probes, trust the live speed; with few, lean on history; smoothing (such as an exponentially weighted moving average) avoids flapping between the two.
6. **Publish** the speed table to the routing fleet's fast store and to the traffic-tile or traffic-feed generator.

Other sources help: road sensors, reports from users (Waze's crowd reports are the best-known example), incident feeds from road authorities, and planned closures.

### ETA

The simplest ETA adds up each segment's length divided by its current speed along the route. That ignores the fact that by the time you reach a segment 40 minutes away, its speed will have changed; better ETAs use **predicted** speeds for the time you will reach each segment, combining live speed for near segments with historical and forecast speeds for far ones. Large mapping providers train machine-learning models on past trips to predict ETAs and correct systematic biases (Google has publicly described using graph neural networks for this). ETAs also add turn and junction delays, and for driving, an estimate of parking time is sometimes added.

### Updating ETAs and rerouting

For each active navigation session, the system recomputes the ETA when segment speeds on its remaining route change. It does not rerun routing for millions of sessions every minute. Instead, it indexes sessions by the segments of their remaining route; when the traffic processor reports a significant change on a segment, only the sessions crossing it are re-evaluated. Those sessions get a fresh ETA, and a new route search runs only if the change is large.

**Rerouting** needs **hysteresis**: switching routes for a 20-second saving annoys drivers and can cause oscillation (everyone switches to the side road, which then jams). Systems switch only when the saving exceeds a threshold, sometimes ask the driver to confirm, and may spread drivers across alternatives rather than sending everyone the same way.

The simulation below has two routes between the same points. A crash at minute 3 slows segment `B2` of the motorway route to 12 km/h, and the queue spreads back to `B1` at minute 5. Probes are noisy, the quiet alternative gets few probes, and the system reroutes only when the alternative saves at least two minutes.

```js title="traffic.js"
// Live traffic: GPS probes give speeds per road segment, an estimator smooths them,
// and the ETA of the active route and an alternative is recomputed each minute.
// A crash on segment "B2" at minute 3 cuts its speed from 90 to 12 km/h.
const segments = {                      // km, free-flow km/h (also the historical speed)
  A1: [4, 60], B1: [6, 90], B2: [8, 90], B3: [5, 90], A2: [3, 50],   // motorway route
  C1: [5, 50], C2: [9, 60], C3: [6, 60],                             // alternative route
};
const routes = {
  motorway: ["A1", "B1", "B2", "B3", "A2"],
  alternative: ["A1", "C1", "C2", "C3", "A2"],
};
const MIN_PROBES = 3;                   // fewer live probes than this: trust history instead
const ALPHA = 0.5;                      // weight of the newest minute in the moving average
const REROUTE_SAVING_S = 120;           // switch only if the alternative saves 2+ minutes

const estimate = Object.fromEntries(Object.entries(segments).map(([k, [, v]]) => [k, v]));
function trueSpeed(seg, minute) {
  if (seg === "B2" && minute >= 3) return 12;
  if (seg === "B1" && minute >= 5) return 45;     // queue spreads back to the previous segment
  return segments[seg][1];
}
let seed = 3;
const rand = () => ((seed = (Math.imul(seed, 1664525) + 1013904223) >>> 0) / 2 ** 32);
const eta = (route) => route.reduce((s, seg) => s + (segments[seg][0] / estimate[seg]) * 3600, 0);
const mmss = (s) => `${Math.floor(s / 60)}:${String(Math.round(s % 60)).padStart(2, "0")}`;

let active = "motorway";
for (let minute = 0; minute <= 8; minute++) {
  for (const seg of Object.keys(segments)) {
    // Busy segments get many probes per minute, quiet ones few; each probe is noisy (+-15%).
    const n = seg.startsWith("C") ? Math.floor(rand() * 3) : 4 + Math.floor(rand() * 6);
    const probes = Array.from({ length: n }, () => trueSpeed(seg, minute) * (0.85 + rand() * 0.3));
    if (probes.length >= MIN_PROBES) {
      probes.sort((a, b) => a - b);
      const median = probes[Math.floor(probes.length / 2)];   // robust to a stray fast car
      estimate[seg] = ALPHA * median + (1 - ALPHA) * estimate[seg];
    } else {
      estimate[seg] = 0.8 * estimate[seg] + 0.2 * segments[seg][1];   // drift back to history
    }
  }
  const m = eta(routes.motorway), a = eta(routes.alternative);
  let note = "";
  const other = active === "motorway" ? "alternative" : "motorway";
  if (eta(routes[active]) - eta(routes[other]) > REROUTE_SAVING_S) {
    active = other;
    note = "  -> reroute";
  }
  console.log(`min ${minute}: B2 est ${estimate.B2.toFixed(0).padStart(3)} km/h` +
    `  ETA motorway ${mmss(m)}` +
    `  alternative ${mmss(a)}  active ${active}${note}`);
}
```

```output
min 0: B2 est  88 km/h  ETA motorway 20:09  alternative 28:34  active motorway
min 1: B2 est  88 km/h  ETA motorway 20:18  alternative 28:40  active motorway
min 2: B2 est  92 km/h  ETA motorway 20:02  alternative 28:34  active motorway
min 3: B2 est  52 km/h  ETA motorway 24:02  alternative 28:19  active motorway
min 4: B2 est  32 km/h  ETA motorway 29:43  alternative 28:17  active motorway
min 5: B2 est  22 km/h  ETA motorway 37:51  alternative 28:11  active alternative  -> reroute
min 6: B2 est  17 km/h  ETA motorway 45:28  alternative 28:19  active alternative
min 7: B2 est  15 km/h  ETA motorway 50:22  alternative 28:44  active alternative
min 8: B2 est  13 km/h  ETA motorway 54:17  alternative 28:38  active alternative
```

Reading the output:

- **Minutes 0-2**: the motorway estimate hovers near its true 90 km/h; noise moves the ETA by seconds.
- **Minute 3**: the crash happens. The estimate for `B2` falls only to 52 km/h, because the moving average blends the new median (about 12) with the previous estimate. That is the price of smoothing: fewer false alarms, slower reaction.
- **Minute 4**: the motorway ETA (29:43) is already slightly worse than the alternative (28:17), but the 86-second difference is under the two-minute threshold, so the driver is not rerouted yet. This is hysteresis at work.
- **Minute 5**: with the queue spreading to `B1`, the motorway's ETA reaches 37:51, the saving is nearly 10 minutes, and the session reroutes.
- **Minutes 5-8**: the alternative's ETA wobbles by seconds because its segments often have fewer than three probes, so their estimates drift toward history instead of following noisy single readings.
- The ETA here assumes current speeds hold for the whole trip; a production ETA would use predicted speeds per segment at the time the car reaches it.

### Freshness, scale and failure

At 3.5 million points a second, the probe log is partitioned by region (or by geographic cell), so each stream-processing worker owns the segments of one area and the aggregation per segment needs no cross-worker coordination ([[d5-ordering-partitions]]). Late batches (a phone that was offline) are accepted within a short **allowed lateness** window and then dropped for live purposes, though they still feed the historical profiles.

If the traffic pipeline stalls, routing falls back to the last published speeds and then to historical profiles: ETAs get less accurate but navigation keeps working. Alerts fire on the age of the speed table. On the client, navigation continues offline using the route and instructions already downloaded; positions are buffered and uploaded when the network returns.

```quiz
Q: The traffic processor computes each segment's speed as the plain average of all probe speeds in the last minute. A delivery van stops on a quiet residential street for five minutes, reporting 0 km/h, while two cars pass at 30 km/h. What happens, and what is the better design?
- [ ] Nothing; averages are always fine for traffic
- [x] The street is marked as heavily congested because the stopped van drags the average down; use a median or trimmed mean, require a minimum probe count, filter stationary probes, and blend with the historical profile when live data is thin
- [ ] The van's reports should be used and the cars' ignored
- [ ] The segment should be removed from routing
> A plain average is pulled hard by outliers, and on a quiet street one stationary vehicle is a large share of the data. Robust statistics (median), minimum sample sizes, filtering of probes that are parked rather than in traffic, and blending with history keep the speed honest. Removing the segment or trusting only the van would make routes worse.
```

## Scaling and bottlenecks

| Stage | Design | What breaks next |
|---|---|---|
| 1. Start | Render map images on request; Dijkstra on a database graph | Rendering CPU; routing seconds per query |
| 2. Pre-rendered tiles | Raster tiles in object storage behind a CDN; graph in memory | Restyling and languages multiply storage; routing still slow for long trips |
| 3. Vector tiles and CH | Vector tiles, client rendering; contraction hierarchies per release | Live traffic cannot change CH weights quickly |
| 4. Live traffic | Probe log, map matching, segment speeds; CRP-style customisation every minute; ETA updates by segment index | Probe volume; ETA accuracy for far segments |
| 5. Prediction and global scale | Predicted speeds and ML ETAs; regional routing fleets; incremental tile builds | Map-data freshness; cost of global CDN and stream processing |

Specific bottlenecks:

- **Tile bandwidth** is handled by the CDN and device caches; the levers are immutable versioned URLs, vector tiles (smaller, one set for every style) and pre-warming caches before big events.
- **Routing CPU** is handled by precomputation; scale out by replicating regional routing servers; route caching helps little because origins and destinations vary, except for popular pairs (airport to city centre).
- **Map releases** must rebuild tiles, graphs and precomputation consistently; incremental builds limit the cost.
- **Probe ingest** is handled by batching on the client and partitioning the stream by region.

## Failure handling

**CDN edge outage.** Clients are routed to other edges; device caches keep the familiar areas visible. The tile origin is protected by shields and coalescing ([[d5-cdn-fallback]]).

**A bad map release** (a motorway missing from the graph). Releases are versioned: roll back by pointing clients and routing servers at the previous version. Validate releases before rollout with test routes whose results are known, and roll out gradually by region.

**A routing server crashes.** It is stateless apart from the in-memory graph; the load balancer sends requests to replicas. Starting a new server means loading tens of gigabytes of graph and precomputation, which takes minutes, so keep spare capacity rather than relying on fast autoscaling.

**Traffic pipeline stalls.** Routing uses the last published speeds, then historical profiles. ETAs degrade; routing works.

**The client loses network mid-trip.** The route, instructions and nearby tiles are already on the device; GPS works without network; the app keeps guiding and can even reroute locally from cached road data if it has it. Positions are buffered for upload.

**A sudden closure** (a bridge closed by police). Speeds alone react slowly, since there may be no probes on a closed road. Incident feeds and user reports set a closure flag that the routing customisation treats as an infinite weight, propagated within a minute.

## Trade-offs

| Decision | Option A | Option B | Choose A when | Choose B when |
|---|---|---|---|---|
| Tile format | Raster | Vector | Satellite imagery; very simple clients | Street maps; many styles and languages; rotation |
| Tile generation | Pre-generate all zooms | Pre-generate low zooms, render deep zooms on demand | Small regions; predictable cost | Planet scale with mostly empty deep tiles |
| Routing algorithm | Dijkstra / A* | CH or CRP with precomputation | Small graphs; prototypes | Any continental network at production QPS |
| Precomputation | Plain CH | CRP / customisable CH | Static weights | Weights change every minute with traffic |
| Traffic estimate | Fast reaction (little smoothing) | Heavy smoothing | Dense probes on major roads | Sparse probes; avoid false alarms |
| Rerouting | Automatic, small threshold | Confirm, large threshold | Delivery fleets optimising time | Consumer drivers; avoid oscillation |
| Client | Thin (server does work) | Thick (tiles, route, instructions on device) | Web pages with short sessions | Navigation; offline resilience |

On the module's axes: CDN-served immutable tiles give the lowest latency and cost but need versioning discipline; precomputation trades hours of offline compute and memory for millisecond queries; traffic smoothing trades reaction time for stability; and a thick navigation client trades app complexity for availability when the network fails.

## A 45-minute interview walkthrough

**Minutes 0-5: requirements.** Ask which parts matter: map display, routing, navigation with traffic, search? Driving only? Global or one country? State: fast rendering, routes in hundreds of milliseconds, accurate ETAs, traffic within a minute or two, high availability while driving.

**Minutes 5-10: estimates.** "A billion users at 30 tiles a day is 350,000 tile requests a second, so tiles must come from a CDN. Zoom 21 has trillions of tiles, so deep zooms are generated on demand and empty ones deduplicated. 100 million navigation sessions of 25 minutes means about 1.7 million concurrent navigators; with 1-second GPS that's millions of points a second, batched every 15 seconds. Routing is only thousands of requests a second, but each is expensive without precomputation."

**Minutes 10-15: API and data model.** Versioned tile URLs; route request and response with polyline and steps; batched GPS upload. Data: source map release, derived tiles in object storage, road graph and precomputation in memory, segment speeds, historical profiles.

**Minutes 15-22: high-level design.** Draw the three pipelines: tiles (builders, object storage, CDN), routing (in-memory graph, live speeds), traffic (ingest, log, map matching, aggregation, publish). Walk through a trip.

**Minutes 22-40: deep dives.** Tiles (Web Mercator pyramid, raster versus vector, generation, CDN caching and versioning). Routing (graph, snapping, Dijkstra's cost, A*, bidirectional, contraction hierarchies and shortcuts, CRP for traffic, alternatives). Traffic (probes, map matching, robust aggregation, history blending, ETA, segment-indexed session updates, rerouting hysteresis).

**Minutes 40-45: failures and wrap-up.** Bad release rollback, routing server loss, traffic stall fallback, client offline, sudden closures. Mention privacy of probe data.

Mid-level candidates should separate tiles (CDN) from routing (graph search) and know Dijkstra and A*. Senior candidates are expected to size the tile pyramid, explain why precomputation like contraction hierarchies is necessary and how it coexists with live traffic, and design the probe pipeline with map matching, robust aggregation and rerouting hysteresis.

## Common mistakes

- **Rendering map images per request on application servers.** Pre-generate tiles and serve them from a CDN.
- **Purging caches for map updates** instead of versioning tile URLs.
- **Running plain Dijkstra on a continental graph per request** and assuming more servers will fix it.
- **Assuming A\* solves it.** It helps, but the admissible heuristic on roads is weak; precomputation is what scales.
- **Ignoring traffic's effect on precomputation.** Changing weights invalidates plain CH shortcuts.
- **Averaging raw probe speeds.** Use map matching and robust statistics, and blend with history.
- **Rerouting everyone on every small change**, causing oscillation and annoyed drivers.
- **Making navigation depend on the network.** Instructions, route and nearby tiles belong on the device.
- **Treating probe data casually.** It reveals where people live and work; anonymise and minimise.

## Interview perspective

**"How does the map load so fast?"** Tiles: Web Mercator pyramid, `z/x/y` addressing, vector tiles, generated offline into object storage, served by CDN with versioned immutable URLs, device caching.

**"How do you compute a route across a country in milliseconds?"** Road graph in memory; Dijkstra's cost; bidirectional search and A* as improvements; contraction hierarchies or CRP precomputation; snapping; alternatives.

**"How do you incorporate live traffic?"** Probe pipeline with map matching, per-minute robust segment speeds, history blending, published to routing; CRP customisation or customisable CH so weights update every minute.

**"How do you update ETAs for millions of drivers?"** Index sessions by remaining segments; recompute only affected sessions; reroute with hysteresis; push updates to clients.

**Follow-ups interviewers push on:** offline maps (download region tiles and a compact routing graph); transit routing (timetable-based algorithms, a different graph model); geocoding and address search (text search plus spatial ranking); multi-stop routes for delivery (a travelling-salesman-style optimisation, usually heuristic); map editing and data quality; how to test ETA accuracy (compare predicted and actual trip times by percentile and region).

> [!INTERVIEW] What a strong answer sounds like
> "I'd treat this as three systems. Tiles are static: generate vector tiles per map release, store them under versioned paths, and let the CDN and the phone's cache absorb hundreds of thousands of requests a second. Routing is a graph problem: Dijkstra over a continent is about a second per query, so I'd preprocess with a partition-based scheme like CRP, because its customisation step can re-apply live traffic weights every minute, which plain contraction hierarchies can't do cheaply. Traffic is a stream: map-match probes, take medians per segment per minute, blend with history, and only re-evaluate sessions whose routes cross changed segments."

## Practice

### Easy: tiles for a city

A city is about 30 km × 30 km at latitude 50°. Roughly how many zoom-16 tiles cover it, and how much storage if each vector tile averages 20 KB?

> [!HINT] Approach and solution
> At zoom 16 a tile is 40,075 km ÷ 65,536 ≈ 611 m wide at the equator, times cos(50°) ≈ 0.643, so about 393 m on the ground at 50°. Mercator tiles are square on the map, so they also cover about 393 m north-south there. 30 km ÷ 0.393 km ≈ 76 tiles per side, so about 76² ≈ 5,800 tiles. At 20 KB each, about 116 MB. Each extra zoom level multiplies the count by 4, so zoom 18 would be about 93,000 tiles and 1.9 GB.

### Medium: speeding up a slow router

A routing service runs bidirectional A* on an in-memory graph of 50 million nodes. p50 latency is 400 ms and long trips take 3 seconds. Traffic weights change every 2 minutes. Propose a design to get p99 under 100 ms.

> [!HINT] Approach and solution
> Search-based methods cannot get there for long trips; precompute. Because weights change every 2 minutes, plain CH would need full re-preprocessing (minutes to hours) each time, so use a two-phase scheme: partition the graph into a multi-level hierarchy of cells once per map release (metric-independent), then every 2 minutes run customisation with the latest speeds to recompute each cell's boundary-to-boundary distances (seconds, parallel across cells), and swap the new overlay in atomically. Queries search only the origin and destination cells at full detail and use overlays elsewhere, settling thousands rather than millions of nodes: a few milliseconds. Keep replicas per region to scale throughput, and handle closures as infinite weights in the next customisation (or as a fast patch for affected cells).

### Hard: privacy-preserving traffic

Design the probe pipeline so that traffic quality stays high while no one, including employees, can reconstruct an individual's trips from stored data.

> [!HINT] Approach and solution
> On the device: do not send the first and last few hundred metres of a trip; send positions under a random trip identifier that changes per trip (or every few minutes), never the account ID. In ingest: strip IP addresses and device identifiers at the edge; keep raw probes only in memory or in a log with a retention of hours, long enough for reprocessing after an outage. In processing: map-match and aggregate per segment per minute, and publish only aggregates that include at least k distinct probes (k-anonymity style thresholds); add small noise to low-volume aggregates if needed. Historical profiles are built from aggregates, not raw traces. Access controls and audit logs on the raw log; deletion of a user's data is simple because nothing stored is linked to the account. Trade-off: rotating identifiers break long-trace map matching, so rotate at a period longer than the matching window (minutes), and accept less data on very quiet roads.

## Quick revision {#quick-revision}

- Three workloads: tiles (static bytes → CDN), routing (graph search → preprocessed in-memory fleet), traffic (event stream → stream processing).
- Estimates (1B DAU × 30 tiles, 100M nav sessions × 25 min, GPS 1 s, upload 15 s, 3 routes/session, 2× peak): ~350k tile req/s avg, ~700k peak; 5.86 trillion tiles z0-21 (4^z per zoom); ~9 PB if 10% stored at 15 KB; ~1.7M concurrent navigators avg, 3.5M peak; ~3.5M GPS points/s, ~230k uploads/s at peak; ~3.5k routes/s avg.
- Tiles: Web Mercator (EPSG:3857, ±85.05°), z/x/y slippy scheme, 256 px; quadkey = prefix per zoom; zoom-15 tile ≈ 1.2 km at equator. Raster = images; vector = geometry + style, smaller, rotatable, one set for all styles. Versioned immutable URLs, long TTLs, no purges; on-demand deep zooms; dedupe ocean tiles; device cache; offline maps.
- Routing: graph of junctions and directed segments with travel-time weights and turn costs; snap endpoints; Dijkstra too slow on continents; A* (admissible heuristic, weak on roads); bidirectional halves area; contraction hierarchies (order, contract, shortcuts, upward bidirectional query, unpack) → ms queries; CRP / MLD splits preprocessing so traffic customisation takes seconds; time-dependent routing; alternatives.
- Traffic: probes → anonymise → map-match (HMM) → traversal speeds → per-segment per-minute median → blend with historical profile → publish; partition by region; allowed lateness.
- ETA: sum of predicted segment times; ML corrections; update only sessions whose remaining route crosses changed segments; reroute with a savings threshold (hysteresis).
- Failures: versioned rollback of releases; routing replicas with slow warm-up; fallback to historical speeds; client keeps navigating offline; closures as infinite weights.

## Key takeaways {#key-takeaways}

- A maps product is three systems with different shapes: static tile delivery, CPU-bound graph search and a high-volume traffic stream. Design and scale each one separately.
- Tiles turn rendering into file delivery; versioned, immutable tile URLs let CDNs and devices cache them for weeks without purges.
- Road routing at production speed depends on precomputation such as contraction hierarchies, which keeps answers exact while cutting the search to a tiny fraction of the graph.
- Live traffic changes edge weights constantly, so the precomputation must allow fast re-customisation, as CRP-style schemes do.
- Traffic estimates come from noisy probes: map-match them, aggregate robustly, blend with history, and reroute only when the saving is worth it.
- Navigation must keep working without the network, and probe data must be handled as the sensitive location data it is.
