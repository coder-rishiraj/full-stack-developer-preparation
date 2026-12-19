---
summary: A ride-hailing service matches a rider with a nearby driver within seconds, tracks the car live, and charges a fair price at the end, across millions of drivers whose positions change every few seconds. This lesson designs an Uber- or Lyft-style system end to end, then goes deep on location updates and geospatial indexing, on driver matching and dispatch, and on the trip state machine, pricing and event flow, ending with a 45-minute interview walkthrough.
difficulty: advanced
minutes: 115
objectives:
  - Turn ride-hailing requirements into request, location-update, index-memory and storage estimates with every assumption stated
  - Design a location pipeline and an in-memory geospatial index using grid cells or geohashes, and explain how a nearby-driver query chooses which cells to search
  - Design dispatch that ranks drivers by road ETA, compares greedy and batched matching, and uses offers with timeouts and compare-and-set so no driver gets two trips
  - Model a trip as a state machine with idempotent, versioned transitions, and design upfront pricing, cell-based surge and the events that drive billing and notifications
  - Walk through failures of the location tier, dispatch, the trip database and the driver's phone, and present the whole design in a 45-minute interview
---

## Introduction

A **ride-hailing service** connects people who need a ride with drivers who are nearby and free. The rider taps a button; within seconds a specific driver has accepted, the rider sees the car moving toward them on a map, the trip happens, and the fare is charged automatically. Behind that experience are three hard problems: knowing where millions of moving cars are right now, choosing which car should serve which rider, and keeping an exact, billable record of each trip while phones lose signal and requests are retried.

An analogy: a ride-hailing system is like a taxi company's dispatch room with a huge wall map. Every few seconds, each taxi radios in its position, and a clerk moves its pin on the map. When a call comes in, the dispatcher looks at the pins near the caller, phones the best-placed driver, and if that driver does not answer within a few seconds, phones the next one. Each accepted job gets a card that moves through stages: assigned, arrived, passenger on board, finished, paid. The analogy captures the three parts of this lesson: **the map** (location index), **the dispatcher** (matching), and **the job card** (trip state machine). Where it breaks: there is no wall map big enough for millions of pins changing every four seconds, and no single dispatcher fast enough, so the map must be split into many small regions held in memory, and dispatch must run in parallel without two dispatchers ever giving the same driver two jobs.

This lesson follows the fixed structure of this module: requirements, estimates, API, data model, high-level design, three deep dives, scaling, failures, trade-offs and an interview walkthrough. A closely related problem, finding static places near a point, is covered in [[d10-proximity-service]]; here the points move constantly.

## Before you start

- **Geospatial indexing** with geohashes and grids. See [[d10-proximity-geohash]] and [[d10-proximity-radius]].
- **Partitioning and hot partitions**: splitting data by key and handling busy keys. See [[d4-partitioning]] and [[d4-hot-partitions]].
- **Persistent connections** for streaming updates to and from phones. See [[d6-websockets]] and [[d6-heartbeats-leases]].
- **Event streaming** with partitioned logs. See [[d5-event-streaming]] and [[c11-partition-keys]].
- **Idempotency and state machines**: safe retries and ordered transitions. See [[d4-idempotency]] and [[d4-outbox-cdc]].
- **Estimation** from users to requests per second. See [[d8-dau-to-qps]].

## Requirements

### Functional requirements

1. **Request a ride** with pickup, destination and product (standard, large car, premium), after seeing an **upfront fare estimate** and pickup ETA.
2. **Match** the request with a nearby available driver, who can accept or decline within a short window.
3. **Live tracking.** The rider sees the driver approach and the trip progress; the driver sees the route.
4. **Trip lifecycle**: driver arrives, trip starts, trip ends; either side can cancel under rules (fees after a grace period).
5. **Pricing**: base fare, distance, time, **surge** when demand outstrips supply in an area, minimum fare.
6. **Payment** charged automatically at the end; receipts; driver earnings.
7. **Driver location updates** every few seconds while the driver app is online.

Out of scope unless asked: shared rides (pooling), scheduled rides, food delivery, driver onboarding, fraud detection, ratings details.

### Non-functional requirements

- **Fast matching.** The system should pick and offer a driver within a second or two; most riders should have an accepted driver within about 30 seconds, including the driver's response time.
- **Fresh locations.** Positions in the index should be at most a few seconds old; older positions make ETAs and matches wrong.
- **No double assignment.** A driver is never assigned two trips at once; a trip never has two drivers. This needs strong consistency for the assignment step.
- **Exact billing.** Trip records and fares are durable and consistent; a retried "end trip" never charges twice.
- **High availability per city.** An outage in one city's dispatch should not affect another city; within a city, losing a server should cost seconds, not minutes.
- **Locations may be eventually consistent.** A location update lost now is replaced by the next one in four seconds.

## Scale estimates

Assume a global service: **25 million trips a day**, a peak **3 times** the daily average, **1.5 million drivers online** at the busiest moment, each sending a location every **4 seconds**. Trips average **20 minutes**.

```js title="ride-hailing-estimate.js"
// Back-of-the-envelope numbers for ride hailing. Every assumption is a named constant.
const TRIPS_PER_DAY = 25e6;          // completed trips worldwide
const PEAK_FACTOR = 3;               // Friday evening versus the daily average
const ONLINE_DRIVERS_PEAK = 1.5e6;   // drivers with the app online at the busiest moment
const PING_SECONDS = 4;              // driver location update interval
const PING_BYTES = 100;              // ids, lat/lng, heading, speed, accuracy, timestamp
const INDEX_ENTRY_BYTES = 200;       // in-memory entry: position, cell, status, vehicle type
const TRIP_MINUTES = 20;             // average trip length
const TRIP_ROW_BYTES = 2000;         // trip record, fare breakdown, state history
const SECONDS = 86400;

const r = (n, u) => (n >= 1e12 ? (n / 1e12).toFixed(1) + " T" : n >= 1e9 ? (n / 1e9).toFixed(1)
  + " G" : n >= 1e6 ? (n / 1e6).toFixed(1) + " M" : n >= 1e3 ? (n / 1e3).toFixed(1) + " k"
  : n.toFixed(0) + " ") + u;

const reqAvg = TRIPS_PER_DAY / SECONDS;
console.log("ride requests:  avg", r(reqAvg, "/s"), "  peak", r(reqAvg * PEAK_FACTOR, "/s"));
const pings = ONLINE_DRIVERS_PEAK / PING_SECONDS;
console.log("location pings: peak", r(pings, "/s"), "  ingest", r(pings * PING_BYTES, "B/s"));
console.log("live index:    ", r(ONLINE_DRIVERS_PEAK * INDEX_ENTRY_BYTES, "B"), "for all online drivers");
const activeTrips = reqAvg * PEAK_FACTOR * TRIP_MINUTES * 60;
console.log("trips in flight at peak:", r(activeTrips, ""));
console.log("trip storage:   per day", r(TRIPS_PER_DAY * TRIP_ROW_BYTES, "B"),
  "  per year", r(TRIPS_PER_DAY * TRIP_ROW_BYTES * 365, "B"));
console.log("raw pings kept: per day", r(pings / PEAK_FACTOR * SECONDS * PING_BYTES, "B"),
  "(using average, a third of peak)");
```

```output
ride requests:  avg 289 /s   peak 868 /s
location pings: peak 375.0 k/s   ingest 37.5 MB/s
live index:     300.0 MB for all online drivers
trips in flight at peak: 1.0 M
trip storage:   per day 50.0 GB   per year 18.3 TB
raw pings kept: per day 1.1 TB (using average, a third of peak)
```

What each line tells you:

- **Ride requests are modest.** About 290 a second on average and under 900 at peak worldwide. Each request does real work (fare estimate, nearby search, ETA calls, offers), but the request rate itself is not the challenge.
- **Location updates dominate.** 375,000 updates a second at peak, more than 400 times the ride-request rate. The whole design has to keep this stream cheap: small messages, in-memory updates, no synchronous database writes per update. Riders on a trip also send locations, and every update fans out to the rider watching that car, so the real stream is larger still.
- **The live index is small.** At 200 bytes per online driver, every driver's current position fits in 300 MB. Memory is not the reason to split the index; update rate and locality are.
- **A million trips in flight** at peak: a million rows that change state several times each, plus their tracking streams.
- **Storage is moderate.** Trips are about 50 GB a day and 18 TB a year. Raw location history is about a terabyte a day if every ping is kept; it goes to cheap storage for analytics, route reconstruction and disputes, not to the operational database.

> [!NOTE] Correcting a common estimate
> A figure sometimes quoted is "5 million drivers pinging every 4 seconds gives 1.25 million location writes a second". That assumes every registered driver is online at the same moment. Only a fraction are online at once; with 1.5 million online at peak the rate is about 375,000 a second. Another occasionally quoted assumption, "3 concurrent rides per driver at peak", applies only to pooled rides; a standard driver has at most one trip at a time.

## API

```http title="ride-hailing-api.http"
# Rider
POST /v1/fare-quotes   { "pickup": {...}, "dropoff": {...}, "product": "standard" }
-> 200 { "quote_id": "q_71", "fare_cents": 2450, "surge": 1.3, "pickup_eta_s": 240,
         "expires_at": "...T10:02:00Z" }
POST /v1/trips         Idempotency-Key: 9b2e...   { "quote_id": "q_71" }
-> 202 { "trip_id": "t_9", "state": "REQUESTED" }
GET  /v1/trips/t_9                                  -> state, driver, vehicle, ETA
POST /v1/trips/t_9/cancel  { "expected_version": 2 }

# Driver: one long-lived connection carries location up and offers down.
WS   /v1/driver/stream
  -> { "type": "location", "lat": 37.7752, "lng": -122.4190, "heading": 90,
       "speed_mps": 8.1, "accuracy_m": 6, "ts": 1734600000123, "seq": 5541 }
  <- { "type": "offer", "offer_id": "o_3", "trip_id": "t_9", "pickup": {...},
       "expires_in_s": 15 }
  -> { "type": "offer_response", "offer_id": "o_3", "accept": true }
POST /v1/trips/t_9/events  Idempotency-Key: ...   { "action": "arrive" | "start" | "complete",
                                                     "expected_version": 3 }
```

Design notes: the **fare quote** locks the price the rider saw (including surge) for a few minutes, so the request refers to a quote instead of re-computing a possibly different price. Creating a trip is **idempotent**: a rider who taps twice on a slow network gets one trip. The driver's **persistent connection** carries location upward and offers downward with low overhead, and the `seq` number lets the server drop out-of-order updates. State changes carry `expected_version`, so an action based on a stale screen is rejected rather than applied on top of a newer state (the trip-state section shows this).

## Data model

```sql title="durable data (relational, sharded by city or trip id)"
CREATE TABLE trips (
  trip_id        BIGINT PRIMARY KEY,
  city_id        INT NOT NULL,
  rider_id       BIGINT NOT NULL,
  driver_id      BIGINT,
  state          TEXT NOT NULL,         -- REQUESTED, DRIVER_ASSIGNED, DRIVER_ARRIVED, ...
  version        INT NOT NULL,
  quote_id       BIGINT NOT NULL,
  pickup         POINT, dropoff POINT,
  fare_cents     INT,                   -- final fare after completion
  requested_at   TIMESTAMPTZ, completed_at TIMESTAMPTZ
);
CREATE TABLE trip_events (               -- append-only history of every transition
  trip_id BIGINT, version INT, event_id TEXT UNIQUE, from_state TEXT, to_state TEXT,
  actor TEXT, at TIMESTAMPTZ, PRIMARY KEY (trip_id, version)
);
CREATE TABLE fare_quotes (quote_id BIGINT PRIMARY KEY, rider_id BIGINT, fare_cents INT,
  surge_x100 INT, breakdown JSONB, expires_at TIMESTAMPTZ);
```

```text title="in-memory and streaming data"
driver_state (in the location/dispatch tier, per city shard):
  driver_id -> { lat, lng, heading, cell, status: OFFLINE|AVAILABLE|OFFERED|ON_TRIP,
                 vehicle_type, last_seen_ms, seq }
cell_index:   cell_id -> set of available driver ids
surge:        (city, cell) -> { multiplier, updated_at }
location log: partitioned stream of every ping (key = driver_id), kept for days, then archived
```

Why this shape:

- **Two kinds of data with opposite needs.** Driver positions change every few seconds, are only useful while fresh, and can be rebuilt from the next ping: they live **in memory** and are never written synchronously to a database. Trips change a few times, must never be lost, and are billed: they live in a **durable, transactional store**.
- **The trip's history is append-only**, one row per transition with a unique event ID, which gives idempotency and an audit trail for disputes.
- **Driver status lives with the location index**, because dispatch needs to filter "available" and "near" in one place, and the status change on assignment must be atomic with removing the driver from the available set.
- **Sharding by city** (or by region of the map) works because almost every operation is local: a rider in Paris is matched with a driver in Paris.

## High-level design

```mermaid title="Ride hailing: location path, dispatch path and trip path"
flowchart LR
  D[Driver app] --> GW[Connection gateways]
  R[Rider app] --> API[API gateway]
  GW --> LOC[Location service]
  LOC --> IDX[("In-memory geo index per city")]
  LOC --> LOG[("Location stream")]
  API --> TRIP[Trip service]
  TRIP --> DB[("Trip database")]
  TRIP --> DISP[Dispatch service]
  DISP --> IDX
  DISP --> ETA[Routing and ETA service]
  DISP --> GW
  API --> PRICE[Pricing service]
  LOG --> SURGE[Surge calculator]
  SURGE --> PRICE
  DB --> EV[Trip event stream]
  EV --> PAY[Payments and receipts]
```

What to notice: the **location path** (driver app to gateways to location service to in-memory index) is separate from the **trip path** (rider app to trip service to database). The high-volume stream never touches the trip database. Dispatch is where they meet: it reads the in-memory index to find candidates and writes the assignment through the trip service. Everything that happens after a state change (payments, receipts, notifications, analytics) is driven by the trip event stream, so the trip service does not call them one by one.

The path of one ride:

1. The rider enters a destination. The pricing service computes a fare quote from the route's distance and time, the product's rates and the **surge multiplier** of the pickup cell; the quote is stored with a short expiry.
2. The rider confirms. The trip service creates the trip in `REQUESTED` (idempotently, by the client's key) and hands it to dispatch for that city.
3. Dispatch asks the geo index for available drivers near the pickup, gets road ETAs for the best few from the routing service, ranks them, and **offers** the trip to the best driver through that driver's connection gateway. The driver is marked `OFFERED` so no other trip can offer to them.
4. The driver accepts within 15 seconds. Dispatch asks the trip service to assign: the trip moves to `DRIVER_ASSIGNED` with the driver's ID, and the driver's status becomes `ON_TRIP`. If the driver declines or times out, dispatch offers to the next candidate.
5. While the driver approaches, their location updates flow to the rider's app (through the rider's connection or polling), with the ETA refreshed.
6. The driver taps "arrived", "start" and "complete". Each is a versioned, idempotent transition. On completion, the trip service computes the final fare and emits a `TripCompleted` event.
7. Payments charges the rider's saved method, receipts are sent, and the driver is back in the available set.

## Location updates and geospatial indexing {#d10-uber-location-index}

The **location index** answers one question many times a second: which available drivers are near this point right now? It must also absorb hundreds of thousands of position updates a second. This section explains why an ordinary database index handles the query badly, how a **grid** or **geohash** turns a two-dimensional search into a few key lookups, how to choose which cells to search, and how the update pipeline and partitioning keep it all in memory.

### Why not a database query on latitude and longitude

The obvious query is `SELECT ... FROM drivers WHERE lat BETWEEN ? AND ? AND lng BETWEEN ? AND ? AND status = 'AVAILABLE'`. A normal B-tree index sorts by one column: an index on `lat` finds every driver in a thin horizontal band around the whole planet at that latitude, then filters by longitude, and a composite `(lat, lng)` index does not help with two ranges at once. Spatial indexes such as PostgreSQL's GiST with PostGIS do answer this query well, but the bigger problem is the write rate: each of 375,000 updates a second would be a durable, indexed write, most of which are obsolete four seconds later. The location index wants something lighter: memory-only, overwrite-in-place, and simple to partition.

### Turning space into keys: grids and geohashes

The idea behind every practical spatial index is to divide the map into **cells** and give each cell an ID. A driver belongs to exactly one cell, the one containing their position. The index is then a plain map from cell ID to the set of drivers in it. A nearby search becomes: work out which cells overlap the search circle, read those cells' driver sets, and filter by exact distance.

There are several ways to define cells:

- **A fixed latitude/longitude grid**: cell = `(floor(lat / size), floor(lng / size))`. The simplest possible scheme, and enough for a city-sized index.
- **Geohash**: interleaves the bits of longitude and latitude (one bit for each halving of the range) and writes them in base 32. Each extra character narrows the cell by a factor of 32. Nearby points usually share a long common prefix, so a geohash prefix is a cell at a coarser level, which makes multi-resolution search easy. A 6-character geohash cell is roughly 1.2 km by 0.6 km at the equator.
- **Quadtrees**: recursively split a square into four until each leaf holds at most N drivers, so busy downtowns get small cells and empty countryside gets large ones. Adapts to density, but the tree changes as drivers move.
- **Hierarchical cell systems** such as Google's S2 (squares projected onto a sphere) and Uber's H3 (hexagons). Hexagons have the useful property that all six neighbours are the same distance from the centre, which simplifies "rings" of neighbours for surge areas and supply analysis.

### A grid index, step by step

The simulation implements geohash encoding (checked against the widely published example point), then a grid index with 0.01-degree cells. A search sizes the ring of cells to cover the radius, reads those cells and filters by great-circle distance:

```js title="geo-index.js"
// Geohash encoding plus a cell-based index of drivers, searched cell by cell.
const BASE32 = "0123456789bcdefghjkmnpqrstuvwxyz";

function encode(lat, lng, precision) {
  let latLo = -90, latHi = 90, lngLo = -180, lngHi = 180;
  let hash = "", bits = 0, ch = 0, evenBit = true;    // bits alternate: lng, lat, lng, ...
  while (hash.length < precision) {
    if (evenBit) {
      const mid = (lngLo + lngHi) / 2;
      if (lng >= mid) { ch = ch * 2 + 1; lngLo = mid; } else { ch = ch * 2; lngHi = mid; }
    } else {
      const mid = (latLo + latHi) / 2;
      if (lat >= mid) { ch = ch * 2 + 1; latLo = mid; } else { ch = ch * 2; latHi = mid; }
    }
    evenBit = !evenBit;
    if (++bits === 5) { hash += BASE32[ch]; bits = 0; ch = 0; }
  }
  return hash;
}

console.log("check:", encode(57.64911, 10.40744, 11), "(published example: u4pruydqqvj)");

// Distance on a sphere (haversine), in km.
function km(a, b) {
  const R = 6371, rad = Math.PI / 180;
  const dLat = (b.lat - a.lat) * rad, dLng = (b.lng - a.lng) * rad;
  const h = Math.sin(dLat / 2) ** 2 +
    Math.cos(a.lat * rad) * Math.cos(b.lat * rad) * Math.sin(dLng / 2) ** 2;
  return 2 * R * Math.asin(Math.sqrt(h));
}

// A grid of fixed-size cells (0.01 degrees, about 1.1 km north-south) keyed by "row:col".
const CELL = 0.01;
const cellOf = (p) => `${Math.floor(p.lat / CELL)}:${Math.floor(p.lng / CELL)}`;
const cells = new Map();                 // cell -> Set(driverId)
const drivers = new Map();               // driverId -> { lat, lng, cell }

function update(id, lat, lng) {
  const prev = drivers.get(id);
  const cell = cellOf({ lat, lng });
  if (prev && prev.cell !== cell) cells.get(prev.cell).delete(id);   // moved cells
  if (!cells.has(cell)) cells.set(cell, new Set());
  cells.get(cell).add(id);
  drivers.set(id, { lat, lng, cell });
}

function nearby(p, radiusKm) {
  // Cells are narrower east-west away from the equator, so size the ring of cells
  // from the narrowest side; then filter candidates by true distance.
  const cellKm = Math.min(CELL * 111.2, CELL * 111.2 * Math.cos(p.lat * Math.PI / 180));
  const rings = Math.ceil(radiusKm / cellKm);
  const [row, col] = cellOf(p).split(":").map(Number);
  const found = [];
  let checked = 0;
  for (let dr = -rings; dr <= rings; dr++) for (let dc = -rings; dc <= rings; dc++) {
    for (const id of cells.get(`${row + dr}:${col + dc}`) ?? []) {
      checked++;
      const d = km(p, drivers.get(id));
      if (d <= radiusKm) found.push([id, d]);
    }
  }
  found.sort((a, b) => a[1] - b[1]);
  return { rings, checked, found: found.map(([id, d]) => `${id} ${d.toFixed(2)}km`) };
}

// Drivers around a rider at (37.7750, -122.4183), San Francisco.
update("d1", 37.7752, -122.4190);
update("d2", 37.7801, -122.4100);   // a nearby cell
update("d3", 37.7698, -122.4250);
update("d6", 37.7650, -122.4340);   // 1.8 km away: in a scanned cell, beyond the radius
update("d4", 37.8040, -122.4000);   // about 3.6 km away: outside the search
update("d5", 37.7745, -122.4115);
const rider = { lat: 37.7750, lng: -122.4183 };
console.log("rider cell", cellOf(rider), "geohash-6", encode(rider.lat, rider.lng, 6));
let res = nearby(rider, 1.5);
console.log("rings", res.rings, "checked", res.checked, "->", res.found.join(", "));
update("d4", 37.7760, -122.4170);   // d4 drives toward the rider and changes cells
res = nearby(rider, 1.5);
console.log("after d4 moves: checked", res.checked, "->", res.found.join(", "));
```

```output
check: u4pruydqqvj (published example: u4pruydqqvj)
rider cell 3777:-12242 geohash-6 9q8yyk
rings 2 checked 5 -> d1 0.07km, d5 0.60km, d3 0.83km, d2 0.92km
after d4 moves: checked 6 -> d1 0.07km, d4 0.16km, d5 0.60km, d3 0.83km, d2 0.92km
```

What happened:

1. **Geohash check.** The encoder reproduces the well-known example `u4pruydqqvj` for a point in Denmark, which confirms the bit interleaving. The rider's point in San Francisco has the 6-character geohash `9q8yyk`; every point in the same small cell shares that prefix.
2. **Choosing cells.** A 0.01-degree cell is about 1.1 km north to south but only about 0.88 km east to west at San Francisco's latitude (longitude lines converge toward the poles). To be sure a 1.5 km circle is covered, the search needs `ceil(1.5 / 0.88) = 2` rings of cells around the rider's cell, a 5 by 5 block. Searching only the rider's cell and its 8 neighbours, a common shortcut, covers at least one cell width (here 0.88 km) in every direction and would silently miss drivers between 0.88 and 1.5 km away.
3. **Filtering.** The scan checked 5 drivers in those cells. d6 was in a scanned cell but 1.8 km away, beyond the radius, so the exact distance filter dropped it. d4, 3.6 km away, was not in any scanned cell and cost nothing.
4. **An update moves a driver between cells.** When d4 drives close, the update removes it from its old cell's set and adds it to the new one. The next search finds it at 0.16 km. Updates are cheap: two set operations and an overwrite.

Straight-line distance is only the first filter. A driver 300 m away across a river may be 10 minutes away by road; dispatch ranks candidates by **road ETA** (next section).

### The update pipeline

Each online driver app sends its position every few seconds over its persistent connection to a **connection gateway**. The gateway forwards updates to the **location service** shard that owns the driver's city or region. The location service:

1. **Drops stale or out-of-order updates** using the per-driver `seq` (a delayed packet must not move the car backwards).
2. **Overwrites** the driver's entry and, if the cell changed, moves the driver between cell sets.
3. **Refreshes `last_seen`.** Drivers whose last update is older than about 20 to 30 seconds are treated as offline for dispatch, which handles apps that lost signal or crashed.
4. **Appends the raw update to the location stream** asynchronously, partitioned by driver ID, for tracking consumers, the surge calculator, analytics and trip-route reconstruction ([[c11-partition-keys]]).

Nothing in this path waits for a disk. If the location service loses an update, the next one replaces it in four seconds.

Redis offers the same building blocks off the shelf: `GEOADD` stores a member's position in a sorted set using a 52-bit geohash as the score, and `GEOSEARCH` (Redis 6.2 and later, replacing the older `GEORADIUS`) returns members within a radius or box. It is a reasonable choice for a moderate fleet; at very large scale teams often build a custom in-memory service so that status filtering, cell sizes and partitioning are under their control.

### Partitioning the index

The index is partitioned **geographically**, usually by city or metropolitan region, because a rider's search never needs drivers in another city. Each partition is owned by a small set of replicas holding the full state in memory. Within a very large city, the partition can be split by cell ranges, and searches near a boundary query two partitions. Hot spots (a stadium emptying, an airport) are handled by the cell structure: a search reads only the cells it needs, and a dense area simply has more drivers per cell, which favours smaller cells there (a quadtree, or a finer resolution level of geohash, S2 or H3).

If a partition's server dies, a replica takes over; if all replicas are lost, the index rebuilds itself within one update interval, because every online driver sends a new position within four seconds. That self-healing property is why the index can live in memory without durable storage.

```quiz
Q: A team implements nearby-driver search by reading the rider's grid cell and its 8 neighbours. Cells are 1 km wide. Product asks for a 2 km search radius. What goes wrong?
- [ ] Nothing: 9 cells always cover twice the cell size
- [x] Drivers between 1 and 2 km away in some directions are missed, because one ring of 1 km cells only guarantees about 1 km of coverage from the rider
- [ ] The search returns drivers from other cities
- [ ] Geohash precision must be increased to 12 characters
> The rider can be anywhere inside their own cell, possibly at its edge, so one ring of neighbours guarantees coverage only out to one cell width in every direction. A 2 km radius needs two rings of 1 km cells (a 5 by 5 block), or larger cells. After reading the cells, filter by exact distance so the corners of the block, which lie beyond the radius, are dropped. Cell count, not geohash length, is the issue.
```

## Driver matching and dispatch {#d10-uber-matching}

**Dispatch** (or **matching**) decides which driver serves which ride request, and makes sure that decision sticks: each driver gets at most one trip, each trip at most one driver, and a driver who does not respond is skipped quickly. This section walks through candidate selection, the difference between matching requests one at a time and in small batches, and the offer protocol with timeouts and compare-and-set.

### From nearby drivers to a ranked list

For a new request, dispatch:

1. **Retrieves candidates** from the geo index: available drivers of the right vehicle type within a radius, starting small (say 2 km) and widening if too few are found.
2. **Computes road ETAs** for the closest 10 to 20 by straight-line distance, from a routing service that knows the road graph and current traffic ([[d10-maps-routing-graph]]). This is the expensive step, so it is limited to a short list and cached between popular cells.
3. **Ranks** by ETA, adjusted by other factors: the driver's heading (a car already driving toward the pickup is better than one that must turn around), acceptance history, and whether the driver is about to finish a nearby trip.
4. **Offers** the trip to the best candidate.

### Greedy versus batched matching

The simplest policy is **greedy**: handle requests in arrival order and give each one the closest free driver. It is fast and easy to explain, but it can make choices that are bad overall: giving the first rider their closest driver may take away the only driver close to the second rider. An alternative is **batched matching**: collect requests and available drivers for a short window, a second or two, and solve an **assignment problem** that minimises total (or worst) ETA across the batch. Ride-hailing companies have described using batched matching in busy areas for this reason; the window adds a small delay to each match in exchange for better overall pickup times.

### Offers, timeouts and no double assignment

A matched driver is not yet assigned: the driver must accept. While an offer is outstanding, nobody else may offer to that driver, and if the driver does not respond in time the offer must lapse cleanly. The protocol:

- **Offer**: atomically change the driver's status from `AVAILABLE` to `OFFERED(trip)`, a **compare-and-set** (CAS) that fails if the status is anything else. If it fails, another request got there first; move to the next candidate.
- **Accept**: only valid if the driver's status is still `OFFERED` for **this** trip; then it becomes `ON_TRIP` and the trip records the driver, again as one conditional write.
- **Timeout or decline**: the status returns to `AVAILABLE` and dispatch offers the trip to the next candidate. A tap on "accept" that arrives after the timeout finds the status changed and is ignored.

Running a city's dispatch decisions through one owner process (for example, one leader per city shard) makes these CAS operations local memory operations. Running dispatch on many servers is also possible, as long as the CAS is executed by whichever component owns the driver's status, such as the location shard or a database row with a version.

The simulation compares greedy and batched matching on three requests and three drivers, then runs the offer protocol through a timeout and a stale reply:

```js title="dispatch.js"
// Dispatch: greedy first-come matching versus a short batch, then offers with timeouts.
// ETA in minutes from each driver to each rider (from a routing engine in real life).
const eta = {
  r1: { dA: 2, dB: 3, dC: 9 },
  r2: { dA: 3, dB: 9, dC: 10 },
  r3: { dA: 8, dB: 4, dC: 5 },
};
const riders = ["r1", "r2", "r3"];   // order in which requests arrived
const driversAll = ["dA", "dB", "dC"];

// Greedy: each request, in arrival order, takes the closest free driver.
function greedy() {
  const free = new Set(driversAll), plan = [];
  for (const r of riders) {
    const best = [...free].sort((a, b) => eta[r][a] - eta[r][b])[0];
    free.delete(best); plan.push([r, best, eta[r][best]]);
  }
  return plan;
}

// Batch: collect requests for a couple of seconds, then minimise total ETA.
// Brute force over permutations is fine for 3; real systems use assignment solvers.
function batch() {
  let best = null;
  const perms = (arr) => arr.length <= 1 ? [arr] :
    arr.flatMap((x, i) => perms([...arr.slice(0, i), ...arr.slice(i + 1)]).map((p) => [x, ...p]));
  for (const p of perms(driversAll)) {
    const plan = riders.map((r, i) => [r, p[i], eta[r][p[i]]]);
    const total = plan.reduce((s, x) => s + x[2], 0);
    if (!best || total < best.total) best = { plan, total };
  }
  return best.plan;
}

const show = (name, plan) => console.log(name.padEnd(7), plan.map(([r, d, m]) => `${r}<-${d}(${m}m)`)
  .join(" "), " total", plan.reduce((s, x) => s + x[2], 0), "min  worst",
  Math.max(...plan.map((x) => x[2])), "min");
show("greedy", greedy());
show("batch", batch());

// Offers: a driver can hold only one offer; accept must win a compare-and-set.
const driverState = { dA: "available", dB: "available", dC: "available" };
function offer(driver, ride) {
  if (driverState[driver] !== "available") return `${ride}: ${driver} busy, skip`;
  driverState[driver] = `offered:${ride}`;              // CAS available -> offered
  return `${ride}: offer sent to ${driver} (15 s to answer)`;
}
function respond(driver, ride, accepted) {
  if (driverState[driver] !== `offered:${ride}`) return `${ride}: ${driver} reply ignored (stale)`;
  driverState[driver] = accepted ? `on_trip:${ride}` : "available";
  return `${ride}: ${driver} ${accepted ? "ACCEPTED" : "declined/timed out"}`;
}
console.log(offer("dA", "r2"));
console.log(offer("dA", "r1"));                 // dA already holds r2's offer
console.log(respond("dA", "r2", false));        // timeout: dA goes back to available
console.log(offer("dB", "r2"));                 // next-best driver for r2
console.log(respond("dA", "r2", true));         // late tap after the timeout: ignored
console.log(respond("dB", "r2", true));
console.log("states:", JSON.stringify(driverState));
```

```output
greedy  r1<-dA(2m) r2<-dB(9m) r3<-dC(5m)  total 16 min  worst 9 min
batch   r1<-dB(3m) r2<-dA(3m) r3<-dC(5m)  total 11 min  worst 5 min
r2: offer sent to dA (15 s to answer)
r1: dA busy, skip
r2: dA declined/timed out
r2: offer sent to dB (15 s to answer)
r2: dA reply ignored (stale)
r2: dB ACCEPTED
states: {"dA":"available","dB":"on_trip:r2","dC":"available"}
```

What happened:

1. **Greedy** gave r1 its closest driver dA (2 minutes). That left r2 with dB at 9 minutes: total 16 minutes, worst 9.
2. **Batch** saw all three requests together and gave dA to r2 and dB to r1 instead. r1 waits one minute longer, but r2 waits 6 minutes less: total 11 minutes, worst 5. Over a busy city, these small rearrangements add up to shorter waits and more trips per driver hour.
3. **Offers lock the driver.** dA holds an offer for r2, so r1's dispatcher cannot offer to dA and skips it.
4. **Timeout.** dA does not answer; the offer lapses, dA becomes available, and r2 is offered to dB.
5. **A late reply is stale.** dA's accept arrives after the timeout. The status check sees that dA is no longer `OFFERED` for r2, so the reply is ignored and r2 cannot end up with two drivers. dB accepts.

### Other dispatch concerns

- **Timeout length** trades speed for acceptance: 10 to 20 seconds is typical. Offering to several drivers at once (first to accept wins) is faster but irritates the drivers who lose; most systems offer to one at a time.
- **Supply near the end of a trip.** A driver dropping off someone 300 m from a new request may be a better match than a free driver 3 km away. Dispatch can include drivers whose trip ends within a few minutes near the pickup.
- **Pickup ETA as a promise.** The ETA shown at request time is an estimate from the index; after matching, the real driver's ETA is shown and refreshed from their pings.
- **Fairness to drivers** matters too: pure ETA ranking can starve drivers waiting at the edge of a busy area. Some systems add queues at airports and similar places.

```quiz
Q: Two dispatch servers handle requests in the same area. Both read driver dA as available and both send dA an offer. dA accepts both. What design choice prevents this?
- [ ] Shorter offer timeouts
- [ ] Ranking drivers by road ETA instead of straight-line distance
- [x] Making the offer a compare-and-set on the driver's status (available to offered for one trip), executed by the single component that owns that status, so the second offer fails and moves to another driver
- [ ] Sending offers through the rider's connection instead of the driver's
> Two readers seeing "available" is a check-then-act race. The fix is to make the status change itself conditional and atomic in one owner (an in-memory shard leader or a versioned database row): only one offer can move dA from available to offered. The losing dispatcher sees the CAS fail and offers to its next candidate. Timeouts and ranking do not prevent the race.
```

## Trip state machine, pricing and event flow {#d10-uber-trip-state}

A **trip state machine** defines every state a trip can be in and every allowed move between states. It is the authoritative record of what happened, the thing billing and disputes rely on, and the source of the events that drive everything else (payments, receipts, notifications, analytics). This section defines the machine, shows how transitions stay correct under retries and stale clients, then covers how fares and surge are computed and how events flow out reliably.

### States and transitions

```mermaid title="Trip state machine"
stateDiagram-v2
  [*] --> REQUESTED
  REQUESTED --> DRIVER_ASSIGNED: driver accepts
  REQUESTED --> CANCELLED: rider cancels or no driver found
  DRIVER_ASSIGNED --> REQUESTED: driver unassigned, re-dispatch
  DRIVER_ASSIGNED --> DRIVER_ARRIVED: driver arrives
  DRIVER_ASSIGNED --> CANCELLED: rider or driver cancels
  DRIVER_ARRIVED --> IN_PROGRESS: trip starts
  DRIVER_ARRIVED --> CANCELLED: no-show or cancel
  IN_PROGRESS --> COMPLETED: trip ends
  COMPLETED --> [*]
  CANCELLED --> [*]
```

What to notice: there is no way out of `IN_PROGRESS` except `COMPLETED` (a trip with a passenger on board cannot be "cancelled", only ended early), and the only backward edge is a driver unassigning before arrival, which sends the trip back to dispatch. Cancellation fees depend on which state the trip was in and for how long, which is why every transition's time is recorded.

### Correct transitions under retries and stale views

Mobile networks drop responses, and apps retry. Two people (rider and driver) act on the same trip from different screens. Two rules keep the record correct:

- **Idempotent events.** Each action carries an event ID; the trip service records applied IDs (the unique `event_id` in `trip_events`) and treats a repeat as a no-op that returns the current state.
- **Versioned transitions.** Each action states the version the client saw. The update is `UPDATE trips SET state = ?, version = version + 1 WHERE trip_id = ? AND version = ? AND state = ?`. If someone else changed the trip in between, the update affects zero rows; the client re-reads and decides again with fresh information.

The simulation applies a sequence of events, including a retry, a stale cancel and a forbidden cancel, then computes fares in integer cents:

```js title="trip-state.js"
// Trip state machine with idempotent, versioned transitions and a fare in cents.
const transitions = {
  REQUESTED:      { assign: "DRIVER_ASSIGNED", cancel: "CANCELLED" },
  DRIVER_ASSIGNED:{ arrive: "DRIVER_ARRIVED", cancel: "CANCELLED", unassign: "REQUESTED" },
  DRIVER_ARRIVED: { start: "IN_PROGRESS", cancel: "CANCELLED" },
  IN_PROGRESS:    { complete: "COMPLETED" },
  COMPLETED: {}, CANCELLED: {},
};

const trip = { id: "t9", state: "REQUESTED", version: 0, applied: new Set(), events: [] };

function apply(eventId, action, expectedVersion) {
  if (trip.applied.has(eventId)) return `${eventId} ${action}: duplicate, no change`;
  if (expectedVersion !== trip.version)
    return `${eventId} ${action}: version ${expectedVersion} != ${trip.version}, rejected`;
  const next = transitions[trip.state][action];
  if (!next) return `${eventId} ${action}: not allowed from ${trip.state}`;
  // In a database: UPDATE trips SET state=?, version=version+1 WHERE id=? AND version=?
  trip.applied.add(eventId);
  trip.events.push(`${trip.state}->${next}`);
  trip.state = next; trip.version++;
  return `${eventId} ${action}: ${trip.state} (v${trip.version})`;
}

console.log(apply("e1", "assign", 0));
console.log(apply("e1", "assign", 0));      // driver app retried the same request
console.log(apply("e2", "arrive", 1));
console.log(apply("e3", "cancel", 1));      // rider cancels using a stale view
console.log(apply("e4", "start", 2));
console.log(apply("e5", "cancel", 3));      // cannot cancel a trip in progress
console.log(apply("e6", "complete", 3));
console.log("history:", trip.events.join(", "));

// Fare in integer cents: never floating-point money.
function fare({ km, minutes, surgeX100 }) {
  const BASE = 250, PER_KM = 120, PER_MIN = 30, BOOKING_FEE = 200, MINIMUM = 700;
  const metered = BASE + Math.round(km * PER_KM) + minutes * PER_MIN;
  const surged = Math.round((metered * surgeX100) / 100);   // surge multiplies the metered part
  return Math.max(surged + BOOKING_FEE, MINIMUM);
}
const cents = (c) => `$${(c / 100).toFixed(2)}`;
console.log("fare 8.4 km, 19 min, 1.0x:", cents(fare({ km: 8.4, minutes: 19, surgeX100: 100 })));
console.log("fare 8.4 km, 19 min, 1.6x:", cents(fare({ km: 8.4, minutes: 19, surgeX100: 160 })));
console.log("fare 0.9 km,  4 min, 1.0x:", cents(fare({ km: 0.9, minutes: 4, surgeX100: 100 })));
```

```output
e1 assign: DRIVER_ASSIGNED (v1)
e1 assign: duplicate, no change
e2 arrive: DRIVER_ARRIVED (v2)
e3 cancel: version 1 != 2, rejected
e4 start: IN_PROGRESS (v3)
e5 cancel: not allowed from IN_PROGRESS
e6 complete: COMPLETED (v4)
history: REQUESTED->DRIVER_ASSIGNED, DRIVER_ASSIGNED->DRIVER_ARRIVED, DRIVER_ARRIVED->IN_PROGRESS, IN_PROGRESS->COMPLETED
fare 8.4 km, 19 min, 1.0x: $20.28
fare 8.4 km, 19 min, 1.6x: $31.25
fare 0.9 km,  4 min, 1.0x: $7.00
```

What happened:

1. **Retry.** The driver app sent `assign` (e1) twice; the second copy is recognised by its event ID and changes nothing.
2. **Stale cancel.** The rider's app still showed version 1 (driver assigned) when it sent cancel, but the driver had already arrived (version 2). The versioned update rejects it; the app re-reads, shows "your driver has arrived", and if the rider still cancels, a new cancel at version 2 applies with the no-show or late-cancel fee rules for that state.
3. **Forbidden transition.** Cancelling an in-progress trip is not an edge in the machine and is refused whatever the version.
4. **History** lists exactly four transitions, which is what billing and support see.
5. **Fares.** The meter is 250 cents base, 120 per km and 30 per minute: an 8.4 km, 19-minute trip is 250 + 1,008 + 570 = 1,828 cents, plus a 200-cent booking fee, $20.28. At 1.6x surge the metered part becomes 2,925 cents, $31.25 with the fee. A 0.9 km trip would be $6.78 and is raised to the $7.00 minimum. All arithmetic is in integer cents; floating-point dollars accumulate rounding errors ([[d10-payment-ledger]]).

### Upfront pricing and quotes

Most services now show the price before the ride. The pricing service estimates the route's distance and duration with the routing service, applies the product's rates, the pickup cell's surge multiplier, tolls and fees, and stores a **quote** with an expiry of a few minutes. The trip references the quote, so the rider pays what they agreed to unless the trip changes materially (a different destination, a much longer route caused by the rider), in which case the fare is recomputed from the recorded route. The quote also records which surge multiplier applied, so a later surge change cannot alter an accepted price.

### Surge pricing per cell

**Surge** raises prices in an area when requests outnumber available drivers, which both rations demand and attracts drivers to the area. It is computed **per cell** (an H3 hexagon, a geohash cell or a hand-drawn zone), never city-wide, because supply and demand are local: a stadium emptying should not raise prices across town.

A surge calculator reads the location stream (supply: available drivers per cell) and the request stream (demand: requests and app opens per cell) in short windows, computes a target multiplier from the ratio, **smooths** it so it does not jump every minute, **caps** it, and rounds it to a displayable step:

```js title="surge.js"
// Surge per cell: compare demand with supply each minute, smooth, cap, and round.
const CAP = 3.0, STEP = 0.1, SMOOTHING = 0.5;   // new = old + 0.5 * (target - old)

function target(requests, freeDrivers) {
  const ratio = requests / Math.max(freeDrivers, 1);
  if (ratio <= 1) return 1.0;                  // enough drivers: no surge
  return Math.min(1 + (ratio - 1) * 0.5, CAP); // gentle slope, hard cap
}

// Requests and free drivers per minute in one cell as a concert ends.
const minutes = [[20, 30], [60, 25], [140, 20], [150, 30], [90, 45], [40, 50]];
let current = 1.0;
minutes.forEach(([req, free], m) => {
  const t = target(req, free);
  current = current + SMOOTHING * (t - current);
  const shown = Math.max(1, Math.round(current / STEP) * STEP);
  console.log(`min ${m}: requests ${String(req).padStart(3)} free ${String(free).padStart(2)}` +
    `  target ${t.toFixed(2)}  shown ${shown.toFixed(1)}x`);
});
```

```output
min 0: requests  20 free 30  target 1.00  shown 1.0x
min 1: requests  60 free 25  target 1.70  shown 1.4x
min 2: requests 140 free 20  target 3.00  shown 2.2x
min 3: requests 150 free 30  target 3.00  shown 2.6x
min 4: requests  90 free 45  target 1.50  shown 2.0x
min 5: requests  40 free 50  target 1.00  shown 1.5x
```

What happened: as a concert ends, requests jump from 20 to 140 a minute while free drivers fall to 20. The target multiplier hits the 3.0x cap, but smoothing moves the shown value gradually: 1.4x, 2.2x, 2.6x. As drivers arrive (supply 45, then 50) and demand falls, the target drops and the shown multiplier eases back down rather than collapsing at once. Smoothing avoids prices flickering between quote and request, and the cap protects riders from extreme prices; many jurisdictions also limit surge during emergencies, so the cap is a policy setting per city. The numbers here are illustrative, not any company's actual formula.

### Event flow after each transition

Every transition produces an event (`TripRequested`, `DriverAssigned`, `TripStarted`, `TripCompleted`, `TripCancelled`) that other services need: payments charge on completion, receipts are emailed, the driver's earnings are updated, analytics and fraud systems consume all of them. The trip service must not call each of these in turn inside the request, and it must not commit the state change and then fail to publish the event. The **transactional outbox** solves both: the same database transaction that updates the trip inserts the event into an outbox table, and a relay publishes outbox rows to the event stream, retrying until acknowledged ([[d4-outbox-cdc]], [[c11-outbox]]). Consumers are idempotent by event ID, because the relay may publish an event more than once.

For payment, a common sequence is to **authorize** an amount on the rider's card when the trip is requested (reserving funds), and **capture** the final fare on `TripCompleted`. If the capture fails (card expired), the trip is still complete; the rider's account records an outstanding balance that must be settled before the next ride. The payment system itself is covered in [[d10-payments]].

```quiz
Q: The trip service updates the trip to COMPLETED in its database and then calls the payment service directly. The process crashes between the two steps. What happens, and what fixes it?
- [ ] Nothing: the payment service polls the trip database every hour
- [x] The trip is complete but nobody is charged; writing a TripCompleted event to an outbox table in the same transaction, published by a relay with retries to idempotent consumers, guarantees the charge eventually happens exactly once in effect
- [ ] The rider is charged twice when the process restarts
- [ ] The trip returns to IN_PROGRESS automatically
> A database commit and a network call cannot be made atomic, so a crash between them loses the second step. The outbox makes the event part of the same commit; the relay keeps publishing until the stream accepts it, and the payment consumer deduplicates by event ID (and uses an idempotency key with the payment provider), so a re-published event does not charge twice.
```

## Scaling and bottlenecks

| Stage | Design | What breaks next |
|---|---|---|
| 1. Start | Monolith; drivers' positions in a SQL table; nearest-driver query on lat/lng | Location write rate and two-range queries |
| 2. In-memory index | Positions in memory (grid or Redis GEO); trips in SQL | One index for the world; one dispatcher |
| 3. Partition by city | Location and dispatch shards per city; persistent driver connections through gateways | Hot cells in big events; greedy matching inefficiency |
| 4. Smarter dispatch | Road ETAs, batched matching, surge per cell from streams | Trip database writes and cross-service calls on state changes |
| 5. Event-driven core | Trip state machine with outbox; payments, receipts, analytics as consumers; multi-region per city group | Operating many regions and keeping pricing consistent |

Specific scaling points:

- **Connection gateways** scale horizontally with persistent connections ([[d6-websocket-scaling]]); 1.5 million drivers at about 100,000 connections per gateway is 15 gateways plus headroom.
- **Location shards** scale with cities; the busiest cities get several shards by cell range.
- **The routing service** is often the most expensive dependency: each match needs ETAs for many candidates. Cache ETAs between cells for a minute and compute only for the short list.
- **The trip database** is sharded by trip ID or by city; a city's active trips (tens of thousands) fit comfortably in one shard's working set.

## Failure handling

**A location shard crashes.** Its replica takes over. If state is lost, it is rebuilt within one or two update intervals from incoming pings. During those seconds, dispatch for that area sees few drivers and may widen its search or wait briefly.

**A connection gateway crashes.** Drivers' apps reconnect with jittered backoff to other gateways ([[d6-reconnect-resume]]). Offers sent during the gap may be lost; the offer timeout returns those trips to dispatch.

**Dispatch for a city fails.** A standby takes over leadership for the city shard (leader election with fencing, [[d4-split-brain-fencing]]). Outstanding offers are recovered from driver statuses (which drivers are `OFFERED`, for which trips); requests not yet offered are re-dispatched. Riders see a few extra seconds of "finding your driver".

**The trip database primary fails.** New trips and transitions fail until a replica is promoted; apps retry with the same event IDs, which are idempotent. Trips in progress are unaffected physically; the driver's app buffers "start" and "complete" actions with timestamps and replays them.

**The driver's phone loses signal mid-trip.** The app keeps recording GPS points locally and uploads them when it reconnects; the final fare is computed from the reconstructed route. If the phone dies completely, the fare falls back to the quote or the estimated route, and support can adjust.

**The routing service is slow.** Dispatch falls back to straight-line distance with a road factor for ranking, accepting slightly worse matches rather than no matches ([[d7-fallbacks]]).

**Surge calculation stops.** Multipliers carry an `updated_at`; stale multipliers decay to 1.0 after a few minutes rather than freezing at a high value.

## Trade-offs

| Decision | Option A | Option B | Choose A when | Choose B when |
|---|---|---|---|---|
| Location store | Custom in-memory index | Redis GEO | Very large fleets; custom filtering and partitioning | Moderate scale; want off-the-shelf |
| Cells | Fixed grid or geohash | Hexagons (H3) or adaptive quadtree | Simple, uniform density | Varied density; ring analysis for surge |
| Matching | Greedy per request | Short batches | Sparse areas; low latency matters most | Dense areas; total wait time matters |
| Offers | One driver at a time | Several drivers, first to accept | Fair to drivers; most cases | Very low acceptance rates; urgent requests |
| Location transport | Persistent connection | HTTP posts every few seconds | Also need to push offers down | Simpler clients, lower update rates |
| Pricing | Upfront quote | Metered fare at the end | Riders want certainty | Routes very unpredictable |
| Side effects of state changes | Outbox and event stream | Direct calls from trip service | Many consumers, must not be lost | Prototype with one consumer |

On the module's five axes: the in-memory index gives the lowest **latency** and gives up durability, which is acceptable because the data is rebuilt in seconds (its **failure behaviour** is self-healing); assignment and trip state take strong **consistency** through compare-and-set and versions, accepting a little **complexity**; batched matching spends a second of latency to buy efficiency, and the **cost** is dominated by the location stream and routing calls, so both are kept as small as possible.

## A 45-minute interview walkthrough

**Minutes 0-5: requirements.** Ask: which products? Upfront pricing? Surge? Pooling? Scale (trips a day, drivers online)? Matching time target? State the non-functional requirements: fresh locations, no double assignment, exact billing, city-level isolation.

**Minutes 5-10: estimates.** "25 million trips a day is about 300 requests a second, under 1,000 at peak. The big number is location: 1.5 million drivers online pinging every 4 seconds is 375,000 updates a second. All current positions fit in a few hundred megabytes, so the index lives in memory, partitioned by city, and updates never hit a database synchronously."

**Minutes 10-15: API and data model.** Fare quote, idempotent trip creation, driver stream for locations and offers, versioned trip events. In-memory driver state and cell index; durable trips, trip events and quotes.

**Minutes 15-22: high-level design.** Draw gateways, location service and index, location stream, dispatch, routing, trip service and database, pricing, surge, event stream, payments. Walk one ride from quote to payment.

**Minutes 22-40: deep dives.** Location index (cells, choosing rings, update pipeline, partitioning); dispatch (candidate retrieval, road ETA, greedy vs batch, offers with CAS and timeouts); trip state machine (states, idempotent versioned transitions, quotes, surge per cell, outbox events).

**Minutes 40-45: failures and wrap-up.** Location shard rebuild from pings, dispatch failover with fencing, trip database failover with idempotent retries, phone offline mid-trip. Extensions: pooling, scheduled rides, airport queues, GPS spoofing detection.

At mid-level, separating the location path from the trip path and explaining a cell-based index is a good result. At senior level, interviewers expect the coverage reasoning for cell search, the offer protocol that prevents double assignment, batching trade-offs, versioned state transitions with an outbox, and per-cell surge with smoothing.

## Common mistakes

- **Writing every location ping to the primary database.** It is the largest stream in the system and obsolete in seconds; keep it in memory and stream it for analytics.
- **Searching a fixed 3 by 3 block of cells for any radius.** Size the rings from the radius and the narrowest cell side, then filter by exact distance.
- **Ranking by straight-line distance only.** Rivers, one-way streets and traffic make road ETA the real measure.
- **Offering a driver two trips.** Use compare-and-set on the driver's status, owned by one component.
- **Trip status as a free-form field.** Without a state machine, impossible transitions (cancel an in-progress trip) slip through.
- **Ignoring stale clients and retries.** Versioned, idempotent transitions keep the record exact.
- **City-wide surge.** Supply and demand are local; compute per cell, smooth and cap.
- **Calling payments directly after the commit.** Use an outbox so a crash cannot lose the charge.

## Interview perspective

**"How do you find drivers near a rider?"** A cell-based in-memory index (grid, geohash, S2 or H3), search the cells that cover the radius, filter by distance, rank by road ETA; partitioned by city; updated from pings.

**"How do you handle 375,000 location updates a second?"** Persistent connections to gateways, sharded in-memory overwrite, drop out-of-order updates by sequence number, asynchronous stream for everything else, no synchronous database writes.

**"How do you make sure two riders do not get the same driver?"** Offer as compare-and-set on driver status; accept valid only for the outstanding offer; timeouts return the driver; late replies are ignored.

**"How does surge work?"** Per-cell supply and demand from streams, a target multiplier from the ratio, smoothing, caps, and a quote that locks the price the rider accepted.

**"What happens if the driver's phone goes offline during the trip?"** The app buffers GPS points and actions with timestamps and replays them idempotently; the fare uses the reconstructed route or falls back to the quote.

**Follow-ups interviewers push on:** pooled rides (matching a new request into an existing trip's route with detour limits); airport queues (first-in-first-out driver queues in a geofence); detecting GPS spoofing (impossible speeds, inconsistent sensor data); ETA accuracy; multi-region deployment (cities pinned to regions, [[d7-cell-architecture]]); scheduled rides (dispatch triggered shortly before pickup).

> [!INTERVIEW] What a strong answer sounds like
> "I'll separate three paths. Locations: 375,000 pings a second go over persistent connections into an in-memory cell index sharded by city, overwritten in place and streamed asynchronously; if a shard dies, it rebuilds from the next pings. Dispatch: for each request I search the cells that cover the radius, get road ETAs for a short list, and offer the trip to one driver with a compare-and-set on their status and a 15-second timeout, batching requests in busy areas. Trips: a state machine in a transactional store, with idempotent, versioned transitions and an outbox that emits events for payments and receipts."

## Practice

### Easy: size the location tier

A regional ride service has 200,000 drivers online at peak, each sending a location every 5 seconds in a 120-byte message. (1) What is the update rate and ingest bandwidth? (2) If one location shard can process 30,000 updates a second at 60% utilisation, how many shards do you need? (3) How much memory holds all current positions at 250 bytes each?

> [!HINT] Approach and solution
> (1) 200,000 ÷ 5 = 40,000 updates a second; × 120 bytes = 4.8 MB/s. (2) At 60% utilisation one shard should carry 18,000 a second, so 40,000 ÷ 18,000 ≈ 2.2, so 3 shards, plus replicas for failover; partition them by city so each city's searches stay on one shard. (3) 200,000 × 250 bytes = 50 MB. Memory is trivial; the update rate and partitioning decide the design.

### Medium: the missing nearby drivers bug

Riders in a northern city (latitude 60 degrees) report "no drivers available" while the driver map shows cars a kilometre away. The index uses 0.01-degree grid cells and always searches the rider's cell plus its 8 neighbours, with a 1.2 km radius. Diagnose and fix.

> [!HINT] Approach and solution
> At latitude 60 degrees, a 0.01-degree cell is about 1.1 km north to south but only 1.1 × cos(60°) ≈ 0.56 km east to west. One ring of neighbours therefore covers only about 0.56 km east and west of the rider, so drivers 0.6 to 1.2 km away in those directions are never read. Fix: compute the number of rings from the radius divided by the narrowest cell side (here ceil(1.2 / 0.56) = 3 rings, a 7 by 7 block), or use a cell system with roughly equal-area cells such as H3 or S2, and filter results by true distance. Add a test with riders at high latitudes and near cell edges.

### Hard: batched matching at a stadium

A stadium releases 8,000 people in 20 minutes; 1,500 request rides, and 600 drivers are within 3 km. Design how dispatch should behave in that area: candidate retrieval, matching policy, surge, and pickup logistics, and say what you would measure.

> [!HINT] Approach and solution
> Demand (1,500) far exceeds supply (600), so surge rises in the stadium's cells, which brings more drivers from nearby cells and moves some riders to wait; cap and smooth it. Use batched matching with a 2-second window: each batch includes all open requests and available drivers within a few kilometres, solved as an assignment minimising total pickup ETA, with a maximum ETA constraint so nobody is offered a 25-minute pickup. Include drivers finishing trips nearby. Use designated pickup zones around the stadium (a geofence with fixed pickup points) so drivers are not sent into gridlocked streets, and compute ETAs to those points. Candidate retrieval reads only the cells around the zones; the stadium cells are hot, so keep that shard's capacity high and precompute ETAs from surrounding cells to the pickup points every minute. Measure time to match, pickup ETA accuracy, offer acceptance rate, cancellation rate and the surge multiplier's response time.

## Quick revision {#quick-revision}

- Requirements: quote with surge, request, match, live tracking, trip lifecycle with cancellations, fare and payment, driver pings. Non-functional: match in seconds, fresh locations, no double assignment, exact billing, city isolation.
- Estimates (25M trips/day, 1.5M online drivers, 4 s pings): ~290 requests/s avg, ~870 peak; 375k location updates/s; live index ~300 MB; ~1M trips in flight; ~50 GB trips/day.
- Location index: cells (grid, geohash, quadtree, S2, H3) mapping to driver sets; search rings sized by radius ÷ narrowest cell side; filter by exact distance; rank by road ETA. Geohash interleaves lng/lat bits in base 32; shared prefix ≈ nearby.
- Update pipeline: persistent connections, drop out-of-order by seq, overwrite in memory, move cell sets, expire drivers silent for ~30 s, stream asynchronously. Partition by city; rebuild from pings.
- Dispatch: retrieve, road ETA for a short list, rank, offer. Greedy is simple; batches of 1-2 s minimise total ETA. Offer = CAS available→offered(trip); accept valid only for that offer; timeout returns driver; late replies ignored.
- Trip state machine: REQUESTED, DRIVER_ASSIGNED, DRIVER_ARRIVED, IN_PROGRESS, COMPLETED, CANCELLED; idempotent by event ID; versioned conditional updates; stale clients re-read.
- Pricing: upfront quote stored with expiry and surge; fares in integer cents; surge per cell from supply/demand, smoothed, capped, decays if stale.
- Events: transactional outbox → stream → idempotent consumers (payments, receipts, analytics). Authorize at request, capture at completion.

## Key takeaways {#key-takeaways}

- Ride hailing splits into three paths with opposite needs: a huge, disposable location stream; a fast, consistent dispatch decision; and a small, exact, durable trip record.
- Spatial search becomes key lookups by dividing the map into cells; the number of cells to read must be derived from the radius and the cell size, then results filtered by real distance and ranked by road ETA.
- Driver positions belong in memory, partitioned by city, because they are rebuilt from the next ping within seconds; that self-healing is what makes skipping durability safe.
- Dispatch must never give a driver two trips: offers are compare-and-set operations with timeouts, and late replies are ignored; batching trades a second of delay for better overall pickups.
- A trip is a state machine with idempotent, versioned transitions, priced by a locked quote with per-cell surge, and its events reach payments and receipts through an outbox, not direct calls.
