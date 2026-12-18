---
summary: A video platform such as YouTube accepts huge uploads, turns each one into many streamable versions, and plays them to a billion people with fast start-up and few stalls, while counting views and serving metadata at enormous scale. This lesson designs one end to end, then goes deep on the upload and transcoding pipeline, CDN delivery with adaptive bitrate streaming, and metadata, view counting and the boundary with recommendations, ending with a 45-minute interview walkthrough.
difficulty: advanced
minutes: 120
objectives:
  - Estimate upload volume, storage for originals and renditions, encoding compute, CDN egress and view-event rates, stating every assumption
  - Design a resumable upload and an asynchronous, parallel transcoding pipeline with a clear video state machine
  - Explain segments, manifests and adaptive bitrate selection, and size a CDN hierarchy using cache hit ratios under skewed popularity
  - Design metadata storage and view counting that tolerate duplicates and hot videos, and draw the boundary between this system and recommendations
  - Walk through failures in upload, transcoding, CDN and counting, and present the design in a 45-minute interview
---

## Introduction

A **video streaming platform** lets anyone upload a video and lets anyone else watch it, on any device and connection, a few minutes later. YouTube is the reference example; the same design underlies course platforms, social video apps and internal video tools. The product looks simple: upload a file, press play. Behind it, every upload is converted into a dozen versions for different screens and network speeds, every view is streamed in small pieces from a cache near the viewer, and the player constantly decides which version to fetch next.

An analogy: think of a publisher that receives manuscripts and sells books worldwide. A manuscript (the uploaded original) arrives once and is kept safely in the archive. The publisher prints it in several formats, from a pocket paperback to a large-print hardback (the renditions at different resolutions), splits it into chapters (segments), and stocks the popular titles in bookshops near every reader (CDN edges), while rare titles are shipped from the central warehouse on request (the origin). A reader on a crowded train (a slow connection) gets the pocket edition of the next chapter; at home on Wi-Fi they get the large print. The analogy breaks at speed: a reader switching between editions mid-book is rare, but a video player switches between renditions every few seconds, without the viewer noticing.

Interviewers like this problem because its dominant cost is unusual. Most designs are limited by database load; a video platform is limited by bytes: petabytes stored per day and hundreds of terabits per second delivered. Good answers keep bytes out of application servers, push delivery to the edge, make the heavy processing asynchronous, and keep the small, hot metadata separate. This lesson follows the module's fixed structure: requirements, estimates, API, data model, high-level design, three deep dives, scaling, failures, trade-offs and an interview walkthrough.

## Before you start

- **Object storage and multipart upload** for large files. See [[d5-object-storage]], [[d5-large-file-multipart]] and [[d5-presigned-upload]].
- **CDNs**: edge caches, origin shields and TTLs. See [[d5-cdn]], [[d5-edge-origin]] and [[d5-cdn-ttl-invalidation]].
- **Queues and workflow engines** for multi-step background jobs. See [[d5-queues]] and [[d4-workflow-engines]].
- **Bandwidth estimates**: bits versus bytes, average versus peak. See [[d8-bandwidth]] and [[d8-average-vs-peak]].
- **Event streaming and stream aggregation** for counts. See [[d5-event-streaming]] and [[d5-batch-vs-stream]].
- **Hot keys** and caching skewed workloads. See [[d5-hot-partitions]] and [[d5-caching]].

## Requirements

### Functional requirements

1. **Upload** a video (up to several hours and tens of gigabytes) with a title, description and visibility (public, unlisted, private).
2. **Process** it into formats playable on phones, browsers and TVs, at several resolutions.
3. **Watch** a video with quick start-up, seeking, and quality that adapts to the connection.
4. **Metadata and engagement**: show title, channel, view count, likes and comments.
5. **Discovery**: search and recommendations exist, but are separate systems this design feeds and calls, not designs in scope.

Out of scope unless asked: live streaming (discussed as a variation), monetisation and ads, creator analytics dashboards, the internals of search and recommendation models.

### Non-functional requirements

- **Fast start and few stalls.** Playback should start within about two seconds for popular content, and **rebuffering** (the video freezing to load) should be rare. These are the metrics viewers notice most.
- **Global reach.** Viewers everywhere, on networks from fibre to congested mobile.
- **Durability of originals.** An uploaded original must never be lost; renditions can always be regenerated from it.
- **Upload resilience.** Uploads over unreliable connections must resume, not restart.
- **Processing can take minutes.** A video need not be watchable instantly after upload; low-resolution versions first, more later, is acceptable.
- **Counts may lag and be approximate** in real time; they must be roughly right and resistant to inflation.
- **Cost efficiency.** Storage and egress bills dominate; the design must keep both in check.

## Scale estimates

Assume **500 hours of video uploaded every minute** (a figure YouTube has published; treat it as an order of magnitude that changes over time), originals averaging **10 Mbit/s**, a rendition ladder from 144p to 1080p in **two codecs**, **1 billion hours watched per day** at an average delivered bitrate of **3 Mbit/s**, and **5 billion views a day**. Encoding cost is an assumption: on average 4 CPU-hours to encode one hour of video into one rendition (low resolutions are much cheaper, high ones and newer codecs much more expensive).

```js title="video-estimate.js"
// Back-of-the-envelope numbers for a video platform. Every assumption is a named constant.
const UPLOAD_HOURS_PER_MIN = 500;   // hours of video uploaded per minute (public figure, approx.)
const ORIGINAL_MBPS = 10;           // average bitrate of uploaded originals
const LADDER_MBPS = [0.1, 0.3, 0.7, 1.5, 3, 6];   // 144p..1080p renditions for one codec
const CODECS = 2;                   // e.g. H.264 for compatibility + a newer, smaller codec
const ENCODE_CPU_PER_HOUR = 4;      // CPU-hours to encode one hour into one rendition (assumed)
const WATCH_HOURS_PER_DAY = 1e9;    // hours watched per day
const AVG_DELIVERED_MBPS = 3;       // average bitrate actually streamed
const PEAK_FACTOR = 2;
const VIEWS_PER_DAY = 5e9;

const u = (n, unit) => {
  for (const [v, s] of [[1e18, "E"], [1e15, "P"], [1e12, "T"], [1e9, "G"], [1e6, "M"], [1e3, "k"]]) {
    if (n >= v) return (n / v).toFixed(1) + " " + s + unit;
  }
  return n.toFixed(0) + " " + unit;
};
const uploadSecPerDay = UPLOAD_HOURS_PER_MIN * 60 * 24 * 3600;   // seconds of video per day
const originals = (uploadSecPerDay * ORIGINAL_MBPS * 1e6) / 8;
const ladder = LADDER_MBPS.reduce((a, b) => a + b, 0) * CODECS;
const renditions = (uploadSecPerDay * ladder * 1e6) / 8;
console.log("video uploaded per day ", (uploadSecPerDay / 3600).toLocaleString("en-US"), "hours");
console.log("originals per day      ", u(originals, "B"));
console.log("renditions per day     ", u(renditions, "B"), `(ladder ${ladder.toFixed(1)} Mbit/s)`);
const cpuHours = (uploadSecPerDay / 3600) * LADDER_MBPS.length * CODECS * ENCODE_CPU_PER_HOUR;
console.log("encoding CPU-hours/day ", u(cpuHours, ""), "->", u(cpuHours / 24, ""), "cores busy");
const egressBits = WATCH_HOURS_PER_DAY * 3600 * AVG_DELIVERED_MBPS * 1e6;
console.log("egress per day         ", u(egressBits / 8, "B"), " avg", u(egressBits / 86400, "bit/s"),
  " peak", u((egressBits / 86400) * PEAK_FACTOR, "bit/s"));
console.log("view events/s          ", u(VIEWS_PER_DAY / 86400, ""));
```

```output
video uploaded per day  720,000 hours
originals per day       3.2 PB
renditions per day      7.5 PB (ladder 23.2 Mbit/s)
encoding CPU-hours/day  34.6 M -> 1.4 M cores busy
egress per day          1.4 EB  avg 125.0 Tbit/s  peak 250.0 Tbit/s
view events/s           57.9 k
```

What each line means for the design:

- **720,000 hours of new video a day** means processing never stops; the transcoding fleet is a permanent, large system, not a batch job.
- **Originals: about 3 PB a day**, over an exabyte a year. Originals are kept (renditions can be regenerated from them when codecs improve), so they go to durable, cheaper storage tiers soon after processing.
- **Renditions: about 7.5 PB a day**, more than the originals, because the ladder's bitrates in two codecs add up to 23 Mbit/s of output per second of video. This is why real platforms do not encode every rendition of every video up front: a video with ten views does not need six resolutions in two codecs. Encoding the full ladder for popular videos and a minimal set for the long tail saves most of this.
- **Encoding: about 35 million CPU-hours a day**, about 1.4 million cores kept busy. Under these assumptions this is a huge compute bill, which is why large platforms invest in faster encoders and dedicated hardware (Google has publicly described custom video transcoding chips for YouTube).
- **Egress: about 1.4 EB a day, 125 Tbit/s on average, 250 Tbit/s at peak.** No single data centre can serve this. Delivery must come from thousands of edge caches close to viewers, many inside internet service providers' own networks.
- **View events: about 58,000 per second**, an ordinary stream for an event pipeline, but concentrated on a few hot videos at any moment.

> [!NOTE] Correcting a common figure
> Some write-ups describe this problem as "500 million hours uploaded per day". The widely quoted figure is 500 hours per minute, which is 720,000 hours per day, about 700 times less. The difference changes the size of the transcoding fleet by the same factor, so it is worth getting right.

## API

```http title="video-api.http"
# 1. Start a resumable upload session; metadata can be sent now or later.
POST /v1/uploads
{ "title": "Trip to Lofoten", "visibility": "public", "size_bytes": 4831838208 }
-> 201 { "upload_id": "up_9c1", "video_id": "v_Q2x8", "chunk_size": 16777216 }

# 2. Send the file in chunks; the server records how much it has.
PUT /v1/uploads/up_9c1   Content-Range: bytes 0-16777215/4831838208     -> 308 (resume incomplete)
PUT /v1/uploads/up_9c1   Content-Range: bytes 16777216-.../4831838208   -> ...
GET /v1/uploads/up_9c1   -> 308, Range: bytes=0-201326591   # after a dropped connection: resume here
# final chunk -> 200 { "video_id": "v_Q2x8", "status": "processing" }

# 3. Watch: the page asks for metadata and a manifest URL; the player streams from the CDN.
GET /v1/videos/v_Q2x8
-> 200 { "title": "...", "channel": {...}, "status": "ready", "view_count": 18342,
         "manifest_url": "https://cdn.example/v_Q2x8/master.m3u8?exp=...&sig=..." }
GET https://cdn.example/v_Q2x8/720p/seg_00042.m4s          # by the player, from the edge

# 4. Engagement.
POST /v1/videos/v_Q2x8/views   { "watch_session": "ws_77", "position_s": 31 }   -> 202
POST /v1/videos/v_Q2x8/likes                                                     -> 204
```

Design notes: the upload is a **session** with byte ranges, so the client can ask how much arrived and continue from there (the shape here follows the common resumable-upload pattern several large APIs use). The `video_id` is assigned at the start, so the creator can fill in details while the upload runs. The watch API returns a **manifest URL**, not video bytes: the player then talks only to the CDN. View reports return `202 Accepted`, because counting is asynchronous.

## Data model

```sql title="metadata schema"
CREATE TABLE videos (
  video_id     TEXT PRIMARY KEY,
  channel_id   TEXT,
  title        TEXT,
  description  TEXT,
  visibility   TEXT,          -- public | unlisted | private
  status       TEXT,          -- uploading | processing | ready | failed | blocked
  duration_s   INT,
  original_key TEXT,          -- object-store key of the original upload
  created_at   TIMESTAMP,
  published_at TIMESTAMP
);
CREATE TABLE renditions (
  video_id TEXT, codec TEXT, height INT, bitrate_kbps INT,
  manifest_key TEXT, segment_prefix TEXT, ready_at TIMESTAMP,
  PRIMARY KEY (video_id, codec, height)
);
CREATE TABLE channels (channel_id TEXT PRIMARY KEY, owner_id TEXT, name TEXT, ...);

-- Counters live in their own store, updated by the aggregation pipeline, not by requests.
CREATE TABLE video_stats (video_id TEXT PRIMARY KEY, views BIGINT, likes BIGINT,
                          updated_at TIMESTAMP);
```

**Bytes live in object storage**, never in the database: the original under `originals/{video_id}`, and each rendition as a manifest plus thousands of small segment files under `renditions/{video_id}/{codec}/{height}/`. Comments are their own service and store, partitioned by video. The search index and recommendation features are derived from these tables through change events.

Why this shape:

- **Video metadata is small and read-heavy.** Billions of rows of a few kilobytes each, read on every page view: a sharded store keyed by `video_id`, with a cache in front, fits ([[d5-sharding]]).
- **Renditions are separate rows** because they become ready at different times and may be added later (a new codec, or a higher resolution once a video becomes popular).
- **Stats are separate** so that millions of view increments never touch the video row or invalidate its cache entry.
- **The status column** drives a state machine; only `ready` videos are playable, and `blocked` handles copyright or policy takedowns.

## High-level design

```mermaid title="Video platform: upload, processing, delivery and counting"
flowchart LR
  CR[Creator] --> UP[Upload service]
  UP --> RAW[("Originals in object storage")]
  UP --> WF[Processing workflow]
  WF --> ENC[Encoding workers]
  ENC --> SEG[("Renditions and manifests")]
  WF --> META[("Video metadata")]
  V[Viewer] --> API[Watch API]
  API --> META
  V --> CDN[CDN edge caches]
  CDN --> SH[Regional shield]
  SH --> SEG
  V --> EV[["View events"]]
  EV --> AGG[Count aggregation]
  AGG --> STATS[("Video stats")]
```

What to notice: there are three separate paths. The upload path writes the original once and hands everything else to an asynchronous workflow. The watch path splits into a small request to the API for metadata and a large stream of segment requests to the CDN, which only rarely reach the origin. The counting path runs off events, so viewing never waits for a database write.

The life of a video:

1. The creator's app opens an upload session and sends the file in chunks to the upload service, which writes them to object storage (or hands out presigned URLs to write directly).
2. When the last chunk arrives, the original is complete; the service sets the status to `processing` and starts a workflow.
3. The workflow inspects the file, splits it, encodes renditions in parallel on many workers, packages segments and manifests, generates thumbnails and captions, and runs copyright and policy checks.
4. As soon as a minimal set of renditions is ready and checks pass, the status becomes `ready` and the video is playable; higher resolutions are added as they finish.
5. A viewer opens the video page. The watch API returns metadata and a signed manifest URL. The player fetches the manifest and then segments from the nearest CDN edge, choosing a rendition for each segment.
6. The player reports views and watch progress as events; an aggregation pipeline turns them into counts.

## Upload, transcode and processing pipeline {#d10-video-upload-transcode}

The **upload and processing pipeline** takes a creator's file from their device into durable storage, then converts it into everything playback needs: several **renditions** (the same video encoded at different resolutions and bitrates), split into short **segments** with **manifests** that list them, plus thumbnails, captions and policy checks. **Transcoding** means decoding the uploaded video and encoding it again in different formats; it is the most compute-intensive step and the reason processing takes minutes.

### Resumable upload

Uploads are large (a 4K hour can be tens of gigabytes) and come from home and mobile connections that drop. The upload is therefore a **session**: the server creates an upload ID, the client sends chunks with byte ranges, and the server persists each chunk before acknowledging it. After a disconnect, the client asks how many bytes arrived and continues from there. Chunks can go in parallel when the storage system supports multipart assembly ([[d5-large-file-multipart]]). The upload service authenticates the creator and enforces size and rate limits, but the bytes should go straight into object storage, not through a fleet of application servers that would need tens of gigabits of bandwidth.

The original is written to durable storage before anything else happens. It is the one irreplaceable artefact: every rendition, thumbnail and future re-encode comes from it.

### Why transcode at all

The uploaded file can be in any container and codec, at any resolution and bitrate, often far too large to stream (a phone's 4K recording might be 50 Mbit/s). Viewers need:

- **Several resolutions and bitrates**, so a slow phone can stream 360p while a TV gets 4K. Together these form the **bitrate ladder**.
- **Widely supported codecs.** H.264 (AVC) plays nearly everywhere; newer codecs such as VP9 and AV1 give similar quality at noticeably lower bitrates, but need newer devices. Platforms usually encode a compatible codec for everyone and a more efficient one for devices that support it, because at this egress volume, a 30% smaller file is a 30% smaller delivery bill.
- **Segmented, streamable packaging** (next section), so the player can switch quality every few seconds.

### The processing workflow

Processing is a **directed acyclic graph** of tasks, run by a workflow engine that tracks each step, retries failures and records progress ([[d4-workflow-engines]]):

```mermaid title="Processing DAG for one upload"
flowchart TB
  IN["Original in storage"] --> PR["Probe and validate"]
  PR --> SP["Split at keyframes into ~10 s chunks"]
  SP --> E1["Encode chunks: 360p"]
  SP --> E2["Encode chunks: 720p"]
  SP --> E3["Encode chunks: 1080p"]
  E1 --> PK["Package segments and manifests"]
  E2 --> PK
  E3 --> PK
  PR --> TH["Thumbnails"]
  PR --> AU["Audio: captions, fingerprint"]
  AU --> CI["Copyright and policy checks"]
  PK --> PUB["Publish: status ready"]
  CI --> PUB
```

What to notice: encoding runs per chunk and per rendition, so one long video becomes hundreds of independent tasks spread across many workers; thumbnails, captions and copyright checks run alongside it; publishing waits for both packaging and the policy checks.

The key steps:

1. **Probe and validate.** Read the container and streams; reject corrupt or unsupported files early, with a clear error to the creator.
2. **Split.** Cut the video into chunks at **keyframes** (frames that can be decoded without earlier frames), so each chunk can be encoded independently.
3. **Encode in parallel.** Each (chunk, rendition) pair is a task on a queue. A one-hour video split into 10-second chunks is 360 chunks; with six renditions, 2,160 tasks. If each takes 40 seconds and 500 workers are available, the whole video finishes in about three minutes of wall-clock time ((2,160 ÷ 500) rounded up to 5 rounds × 40 s), instead of hours sequentially.
4. **Package.** Join encoded chunks and cut them into delivery segments, write manifests, store everything under the rendition's prefix.
5. **Side tasks.** Thumbnails from sampled frames; speech recognition for automatic captions; audio and video fingerprints matched against a reference database for copyright; classifiers for policy violations.
6. **Publish.** Set status to `ready`, publish an event so the search index and recommendation features pick it up, and notify subscribers.

### Making the pipeline robust and affordable

- **Idempotent tasks.** A task writes its output to a path determined by its inputs (`renditions/v_Q2x8/h264/720/chunk_0042`); rerunning it overwrites the same object, so retries after worker crashes are safe ([[d4-idempotency]]).
- **Progressive publishing.** Publish once a low and a medium rendition are ready; add 1080p and 4K when they finish. Viewers can start watching minutes earlier.
- **Priorities.** Separate queues for short videos, popular creators and re-encodes, so a backlog of 10-hour streams does not block a news clip ([[d7-priority-fairness]]).
- **Lazy encoding for the long tail.** Most videos get few views. Encode a minimal ladder first; add expensive renditions and codecs only when a video's views cross a threshold. The estimate showed renditions outweighing originals, and this is where the saving comes from.
- **Status visible to creators.** The state machine (`uploading → processing → ready`, or `failed` with a reason, or `blocked`) drives what the creator sees and what viewers can play.

```quiz
Q: A team runs transcoding synchronously inside the upload request: the HTTP response returns when all renditions are encoded. What goes wrong first at scale?
- [ ] Object storage cannot accept files that large
- [x] Requests stay open for minutes to hours, tying up upload servers and failing whenever a connection or server drops, so long videos almost never finish
- [ ] Viewers see the video too early
- [ ] The CDN cannot cache the renditions
> Encoding takes minutes to hours, far longer than any HTTP request should live. Any dropped connection or server restart throws away all the work, and every upload server holds an expensive encoding job per open request. Making processing an asynchronous workflow with per-chunk tasks makes it resumable, parallel and independent of the creator's connection. Storage limits and CDN caching are unaffected.
```

## CDN and adaptive bitrate streaming {#d10-video-cdn-abr}

**Adaptive bitrate (ABR) streaming** is how a video player delivers smooth playback over a changing network: the video is stored as short segments at several bitrates, and the player picks, segment by segment, the highest quality it can download in time. A **content delivery network (CDN)** is the layer of caches near viewers that serves those segments, so the bytes travel a short distance and the origin storage sees only a small fraction of requests. Together they decide what viewers notice most: how fast a video starts and whether it stalls.

### Segments and manifests

Each rendition is cut into **segments** of a few seconds each (2 to 6 seconds is common) and described by a **manifest**: a small text file listing the available renditions and the URL of every segment. Two standard formats exist: **HLS** (HTTP Live Streaming, specified in RFC 8216, with `.m3u8` playlists) and **MPEG-DASH** (an ISO standard, with `.mpd` manifests). Packaging segments in the Common Media Application Format (**CMAF**) lets one set of segment files serve both, halving storage for that layer.

Segments are ordinary static files fetched with plain HTTP requests, which is the important design property: any HTTP cache or CDN can serve them, and the origin is a simple object store.

Segment length is a trade-off. Short segments let the player react to network changes faster and start playback sooner (the first segment is smaller), but mean more requests, more manifest entries and slightly worse compression, because each segment must begin with a keyframe. Long segments are more efficient but slower to adapt.

### How the player chooses

The player keeps a **buffer** of downloaded video ahead of the playback position. Each time it needs the next segment it estimates what it can afford:

- **Throughput-based**: estimate bandwidth from recent segment downloads, and choose the highest bitrate below a safety fraction of it.
- **Buffer-based**: when the buffer is low, choose a low bitrate to refill it quickly; when it is high, risk a higher one. (Published algorithms such as BOLA select bitrates from buffer level alone.)
- **Start low.** The first segment is fetched at a low bitrate so the first frame appears quickly, then quality ramps up.

The simulation compares a player that always fetches 1080p with a simple adaptive player that combines both rules, over the same network trace: good, then a sharp dip to about 1 Mbit/s, then recovery.

```js title="abr.js"
// A player choosing a rendition for each 4-second segment, versus a fixed 1080p player.
const LADDER = [                      // rendition name and bitrate in Mbit/s
  ["240p", 0.3], ["360p", 0.7], ["480p", 1.5], ["720p", 3], ["1080p", 6]];
const SEG = 4;                        // seconds of video per segment
// Measured network throughput (Mbit/s) while each segment downloads: good, a dip, recovery.
const NET = [12, 11, 12, 10, 9, 2.5, 1.2, 1.0, 1.5, 4, 8, 10, 11, 12, 12, 11];

function play(choose) {
  let buffer = 0, stall = 0, switches = 0, prev = null, history = [];
  const picks = [];
  NET.forEach((mbps, i) => {
    const [name, rate] = choose(buffer, history);
    const downloadTime = (rate * SEG) / mbps;       // seconds to fetch this segment
    if (i > 0) {                                     // playback drains the buffer meanwhile
      if (downloadTime > buffer) { stall += downloadTime - buffer; buffer = 0; }
      else buffer -= downloadTime;
    }
    buffer += SEG;
    history.push(mbps);
    if (prev && prev !== name) switches++;
    prev = name; picks.push(name);
  });
  return { stall: stall.toFixed(1), switches, picks };
}
const fixed = () => LADDER[4];
// Throughput rule: harmonic mean of the last 3 measurements, use 80% of it.
// Buffer rule: with under 8 s buffered, take the lowest rung to refill quickly.
function abr(buffer, history) {
  if (history.length === 0) return LADDER[1];        // start low: fast first frame
  if (buffer < 8) return LADDER[0];
  const recent = history.slice(-3);
  const est = recent.length / recent.reduce((s, x) => s + 1 / x, 0);
  let pick = LADDER[0];
  for (const r of LADDER) if (r[1] <= 0.8 * est) pick = r;
  return pick;
}
for (const [label, fn] of [["fixed 1080p", fixed], ["adaptive", abr]]) {
  const r = play(fn);
  console.log(`${label.padEnd(11)} stalled ${r.stall.padStart(5)} s, switches ${r.switches}`);
  console.log("  ", r.picks.join(" "));
}
```

```output
fixed 1080p stalled  48.8 s, switches 0
   1080p 1080p 1080p 1080p 1080p 1080p 1080p 1080p 1080p 1080p 1080p 1080p 1080p 1080p 1080p 1080p
adaptive    stalled   0.9 s, switches 8
   360p 240p 240p 1080p 1080p 1080p 720p 240p 240p 360p 360p 480p 720p 1080p 1080p 1080p
```

The fixed player stalls for about 49 seconds in total: during the dip, each 4-second 1080p segment (24 Mbit) takes up to 24 seconds to download, far longer than the buffer lasts. The adaptive player starts at 360p, refills its buffer at 240p, climbs to 1080p while the network is good, and drops to 720p and then 240p when the dip arrives. It still stalls for 0.9 seconds, because it chose 1080p for the segment during which the network collapsed; no player can predict a sudden drop, and the buffer is what absorbs it. It then climbs back step by step as throughput recovers. Eight quality switches is high; production players add hysteresis (switch up only after sustained headroom) because frequent visible changes also annoy viewers.

### The CDN hierarchy

At 250 Tbit/s of peak egress, delivery must be spread across many locations. The usual hierarchy:

- **Edge caches** in many cities, and on the largest platforms inside internet service providers' own networks (Google Global Cache and Netflix Open Connect are public examples), serve most requests from a few milliseconds away.
- **Regional shields** (mid-tier caches) sit between edges and the origin; an edge miss goes to the shield first, so the origin sees one request per region rather than one per edge ([[d5-edge-origin]]).
- **The origin** is the object store holding all renditions.

How well this works depends on **popularity skew**: a small share of videos receives most views. The simulation sends 400,000 requests for 100,000 videos with Zipf-like popularity to 8 edge caches using least-recently-used eviction, and varies the cache size:

```js title="cdn-cache.js"
// Edge caches in front of an origin: hit ratio under skewed (Zipf-like) video popularity.
function rng(seed) { // mulberry32
  return () => {
    seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const rand = rng(3);
const VIDEOS = 100000, REQUESTS = 400000, EDGES = 8;
const cum = []; let total = 0;
for (let k = 0; k < VIDEOS; k++) { total += 1 / Math.pow(k + 1, 1.1); cum.push(total); }
function pick() {
  const x = rand() * total; let lo = 0, hi = VIDEOS - 1;
  while (lo < hi) {
    const m = (lo + hi) >> 1;
    if (cum[m] < x) lo = m + 1; else hi = m;
  }
  return lo;
}
const stream = Array.from({ length: REQUESTS }, () => [pick(), Math.floor(rand() * EDGES)]);

class LRU {                       // a Map keeps insertion order: oldest entry first
  constructor(cap) { this.cap = cap; this.m = new Map(); }
  get(k) {
    if (!this.m.has(k)) return false;
    this.m.delete(k); this.m.set(k, true); return true;
  }
  put(k) {
    this.m.set(k, true);
    if (this.m.size > this.cap) this.m.delete(this.m.keys().next().value);
  }
}
function run(edgeShare, shieldShare) {
  const edges = Array.from({ length: EDGES }, () => new LRU(VIDEOS * edgeShare));
  const shield = shieldShare ? new LRU(VIDEOS * shieldShare) : null;
  let edgeHits = 0, origin = 0;
  for (const [v, e] of stream) {
    if (edges[e].get(v)) { edgeHits++; continue; }
    edges[e].put(v);
    if (shield && shield.get(v)) continue;          // regional shield absorbs the miss
    if (shield) shield.put(v);
    origin++;
  }
  return [(100 * edgeHits / REQUESTS).toFixed(1), (100 * origin / REQUESTS).toFixed(1)];
}
console.log("edge cache  shield      edge hit %  reaches origin %");
for (const [e, s] of [[0.01, 0], [0.05, 0], [0.2, 0], [0.05, 0.3]]) {
  const [hit, org] = run(e, s);
  console.log(`${(e * 100 + "%").padEnd(11)} ${(s ? s * 100 + "%" : "none").padEnd(11)}`,
    hit.padStart(10), org.padStart(17));
}
```

```output
edge cache  shield      edge hit %  reaches origin %
1%          none              66.3              33.7
5%          none              77.1              22.9
20%         none              79.1              20.9
5%          30%               77.1              10.8
```

An edge that can hold 1% of the catalogue already serves two-thirds of requests, because the hottest videos dominate. Growing it twentyfold, to 20%, adds only 13 points: the long tail of rarely watched videos keeps missing, and each of the 8 edges has to miss once on every video before caching it. A shared shield holding 30% of the catalogue halves what reaches the origin (from 22.9% to 10.8%) without changing edge hit rates, because it turns eight separate first misses into one. Real CDNs see higher hit ratios than this small run, since each popular segment is requested many more times than here, but the shape holds: edges handle the head, shields and the origin handle the tail.

Practical techniques on top:

- **Pre-positioning.** Push segments of videos expected to be popular (a big channel's new upload) to edges before requests arrive, and pre-warm the first segments, which every viewer requests.
- **Immutable URLs.** A segment's URL never changes meaning, so it can be cached with a long TTL and never invalidated; a re-encode gets a new URL ([[d5-cdn-ttl-invalidation]]).
- **Signed URLs** with expiry for private or paid content, verified at the edge without calling the origin.
- **Startup tuning.** Cache manifests and first segments aggressively, keep TLS connections warm, and start at a low bitrate: start-up time is mostly round trips, so fewer and shorter ones matter more than bandwidth.

> [!TIP] Bits, bytes and egress
> Network capacity is quoted in bits per second and storage in bytes. A 3 Mbit/s stream is 375 KB/s, 1.35 GB per hour. Mixing the two units is the most common error in video estimates, and it is off by a factor of eight.

```quiz
Q: A viewer on a train has 4 Mbit/s that sometimes drops to under 1 Mbit/s for 20 seconds. The ladder is 0.7, 1.5, 3 and 6 Mbit/s with 4-second segments. Which player behaviour gives the best experience?
- [ ] Always stream 3 Mbit/s, because it fits the usual bandwidth
- [x] Pick from measured throughput with a safety margin, keep a buffer of tens of seconds, and drop to 0.7 Mbit/s when the buffer runs low, then climb back
- [ ] Always stream 0.7 Mbit/s, to never stall
- [ ] Switch to 6 Mbit/s whenever the network is fast, to build quality quickly
> A fixed 3 Mbit/s stream needs 12 seconds to fetch each 4-second segment during a dip to 1 Mbit/s, so a 20-second dip drains the buffer and stalls. Always streaming 0.7 Mbit/s never stalls but wastes the good periods. Jumping to 6 Mbit/s whenever the network looks fast leaves little margin. A throughput estimate with a margin plus a buffer-driven fall-back keeps playing through dips while using good bandwidth when it is there.
```

## Metadata, views and recommendation boundaries {#d10-video-metadata-counter}

Beyond the bytes, a video platform keeps **metadata** (titles, channels, status, renditions), **engagement counts** (views, likes, comments), and feeds a **recommendation** system that decides what to show next. Each has very different load and consistency needs from the video bytes. This section covers how metadata is stored and served, how billions of views are counted without a hot database row, and where the boundary sits between this design and the recommendation system it uses.

### Serving metadata

Every watch page needs the video's metadata: tens of thousands of reads per second in total, and for a viral video, a large share of them on one key. The design:

- **A sharded store keyed by `video_id`**, with replicas for reads. Writes are rare (upload, edits, status changes).
- **A cache in front** with a TTL of minutes, invalidated on edits. For the hottest videos, a small in-process cache on watch servers absorbs the hot key ([[d7-multi-layer-cache]]).
- **Channel pages** ("all videos by this channel, newest first") use a secondary table partitioned by `channel_id` and sorted by publish time, maintained from change events.
- **The search index** is built asynchronously from the same change events: a new video becomes searchable seconds to minutes after it is published ([[d5-search-indexing-pipeline]]).

Visibility and status are checked on every watch request: a `blocked` video must stop playing even though its segments are still cached at the edge. Using short-lived signed manifest URLs bounds how long a removed video remains playable from caches.

### Counting views

A view count looks like `UPDATE videos SET views = views + 1`. At 58,000 views per second, concentrated on whichever videos are viral right now, that design fails in three ways: one row receives thousands of writes per second (a **hot row**); each write invalidates the cached video entry; and the count is easy to inflate with scripts or by replaying a video repeatedly.

The standard design treats views as **events** and counts them in a stream:

1. The player sends a view event once playback passes a threshold (watching a few seconds, not just loading the page), including an event ID and a watch-session ID.
2. Events go into a partitioned log, keyed by `video_id`.
3. Aggregators consume the log. They **deduplicate** redelivered events by event ID (the log delivers at least once), apply **counting rules** (one view per viewer per video per time window; bot and fraud filters), and add up counts in memory.
4. Every few seconds, each aggregator flushes one increment per video to the stats store, rather than one write per view.

```js title="view-counter.js"
// Counting views: dedupe retried events, aggregate in memory, flush one write per video.
const events = [                       // at-least-once delivery: e3 arrives twice
  { id: "e1", video: "v1", viewer: "u1", t: 10 },
  { id: "e2", video: "v1", viewer: "u2", t: 12 },
  { id: "e3", video: "v2", viewer: "u1", t: 13 },
  { id: "e3", video: "v2", viewer: "u1", t: 13 },  // redelivered after a consumer crash
  { id: "e4", video: "v1", viewer: "u1", t: 15 },  // same viewer replays within 30 s
  { id: "e5", video: "v1", viewer: "u3", t: 40 },
  { id: "e6", video: "v1", viewer: "u1", t: 70 },  // same viewer, much later: counts
];
const REPEAT_WINDOW = 30;              // policy: one view per viewer per video per 30 s
const seenIds = new Set();             // in production: a TTL store keyed by event id
const lastCounted = new Map();         // "video|viewer" -> time of last counted view
const pending = new Map();             // video -> views not yet flushed
let naiveWrites = 0, dbWrites = 0;
const db = new Map();

for (const e of events) {
  naiveWrites++;                       // what "UPDATE ... SET views = views + 1" would cost
  if (seenIds.has(e.id)) continue;     // duplicate delivery
  seenIds.add(e.id);
  const key = `${e.video}|${e.viewer}`;
  if (lastCounted.has(key) && e.t - lastCounted.get(key) < REPEAT_WINDOW) continue;
  lastCounted.set(key, e.t);
  pending.set(e.video, (pending.get(e.video) ?? 0) + 1);
}
for (const [video, n] of pending) {    // one flush per interval: one write per video
  db.set(video, (db.get(video) ?? 0) + n); dbWrites++;
}
console.log("counted:", JSON.stringify(Object.fromEntries(db)));
console.log(`events ${events.length}, naive writes ${naiveWrites}, batched writes ${dbWrites}`);
```

```output
counted: {"v1":4,"v2":1}
events 7, naive writes 7, batched writes 2
```

Seven events arrive. The redelivered `e3` is dropped by its event ID; `e4` is the same viewer replaying `v1` within 30 seconds, so the counting rule ignores it; `e6` is the same viewer 60 seconds later and counts. The final counts are 4 views for `v1` and 1 for `v2`, written to the database with 2 writes instead of 7. At real scale the ratio is far larger: a viral video receiving 10,000 views per second gets one database write per flush interval.

Further details:

- **Fraud filtering** usually happens in two stages: a fast real-time filter in the stream, and a slower batch audit that can correct counts later. That is why public counts sometimes pause or drop on very fast-growing videos.
- **Hot videos in the stream.** Keying the log by `video_id` sends all of a viral video's events to one partition. Pre-aggregate in the players' regional collectors, or key by `(video_id, random shard)` and combine the shards in a second stage ([[d5-hot-partitions]]).
- **Display.** The watch page reads the count from a cache refreshed every few seconds; showing a number a few seconds old is fine.
- **Likes** are different from views: each user can like a video once and can undo it, so likes are stored as `(video_id, user_id)` rows (for correctness and "did I like this?") plus an aggregated count maintained the same way as views.
- **Unique viewers** can be estimated with a HyperLogLog sketch per video and day, which uses a few kilobytes regardless of audience size.

### Where recommendations begin

Recommendations drive most of the watch time on large platforms, but designing the model is a separate interview. What this design must provide is a clean boundary:

- **Inputs it produces**: watch events (what, how long, skipped or finished), likes, subscriptions, searches and new-video events, all on the event log. The recommendation system consumes them to build features and train models.
- **The call it makes**: the watch page and home page ask a recommendation service for a list of video IDs for this user and context, with a strict timeout (say 100 ms).
- **The fallback it needs**: if that call fails or times out, show something reasonable without it, such as popular videos in the viewer's region or more videos from the same channel, computed in batch and cached ([[d7-fallbacks]]).
- **What it hydrates**: the IDs it gets back are turned into titles and thumbnails through the same metadata cache.

Internally, recommendation systems typically run as the staged pipeline described for ranked feeds in [[d10-news-feed]]: cheap candidate generation from many sources, then ranking by a learned model, then filtering for policy and diversity.

```quiz
Q: A video goes viral and receives 40,000 views per second. The view count is stored in the videos table and updated with one UPDATE per view. Which change fixes the problem without losing accuracy over time?
- [ ] Add more read replicas for the videos table
- [ ] Increase the database's connection pool
- [x] Send views as events with IDs, deduplicate and aggregate them in a stream, and flush one increment per video every few seconds to a separate stats store
- [ ] Count views only on the client and upload the total when the user leaves
> The bottleneck is 40,000 writes per second on one row, which replicas do not help (they serve reads) and a bigger pool only worsens (more contention on the same row lock). Event aggregation turns those writes into one write per flush and moves counts out of the cached video row. Client-side totals are lost when apps crash and are trivially faked.
```

## Scaling and bottlenecks

| Stage | Design | What breaks next |
|---|---|---|
| 1. Start | Upload to a server; one encoding job; serve MP4 files from the same servers | Bandwidth of the web servers; no adaptation to network speed |
| 2. Storage and CDN | Originals and renditions in object storage; a CDN in front; metadata DB | Encoding backlog grows with uploads; one-file playback stalls |
| 3. Pipeline and ABR | Chunked parallel encoding via a workflow engine; HLS/DASH segments; ABR players | Encoding cost; long-tail storage; view-count hot rows |
| 4. Efficiency | Lazy renditions for the long tail; newer codecs for popular videos; event-based counting; storage tiers | Egress cost and peak capacity in each region |
| 5. Edge everywhere | Caches inside ISPs; pre-positioning; regional shields; hardware encoding | Operating a global fleet; long-tail origin load |

Specific bottlenecks:

- **Egress** is the largest cost and capacity limit; the answers are high edge hit ratios, efficient codecs for popular content, and caches inside ISPs.
- **Encoding capacity** is elastic: autoscale workers from queue depth, run low-priority re-encodes on spare capacity, and use dedicated hardware where volume justifies it.
- **Storage** is controlled by tiering originals to cold storage after processing, encoding fewer renditions for unpopular videos, and deleting renditions that can be regenerated.
- **Metadata** is read-heavy and cacheable; the hot key is a viral video's metadata and stats, handled with local caches.

## Failure handling

**Upload interrupted.** The session remembers received ranges; the client resumes. Abandoned sessions expire after a day or so and their chunks are deleted.

**An encoding worker crashes.** The workflow engine notices the task's heartbeat stopped and reschedules the task on another worker; outputs are deterministic paths, so a partial output is overwritten. A task that fails repeatedly (a corrupt chunk) moves the video to `failed` with a reason rather than retrying forever ([[d5-ack-visibility-dlq]]).

**Encoding backlog** (a spike of uploads). Videos stay in `processing` longer. Priority queues keep short and important videos moving, and progressive publishing makes low resolutions available first.

**A CDN edge fails.** DNS or anycast routing sends its viewers to the next nearest edge, which has a lower hit ratio for their content at first; the shield absorbs the extra misses. Players retry failed segment requests, possibly from an alternate CDN host listed in the manifest ([[d5-cdn-fallback]]).

**Origin storage degraded.** Popular content keeps playing from edges and shields; long-tail videos fail to start. Protect the origin with request coalescing at the shield so a burst of misses for one segment becomes one origin read.

**View pipeline lags or loses a partition.** Counts freeze or lag; playback is unaffected. The log retains events, so aggregators catch up from their last committed offsets, with deduplication preventing double counts.

**A video must be taken down** (copyright or policy). Set its status to `blocked`; the watch API stops returning manifests, and signed URLs already issued expire within minutes; purge its segments from the CDN for faster effect.

## Trade-offs

| Decision | Option A | Option B | Choose A when | Choose B when |
|---|---|---|---|---|
| Rendition strategy | Full ladder at upload | Minimal ladder, more on demand | Popular creators; storage is cheap relative to delay | Long-tail uploads; storage and encode cost dominate |
| Codec | H.264 only | H.264 plus VP9/AV1 | Simplicity; small scale | Egress cost matters; modern devices are common |
| Segment length | Short (2 s) | Longer (6 s) | Fast start and adaptation; live streams | Efficiency and fewer requests for long videos |
| Delivery | Commercial CDN | Own edge network and ISP caches | Up to large scale; time to market | Egress volume makes owning cheaper |
| View counting | Stream aggregation | Database increments | Any real scale; fraud filtering needed | Tiny scale; simplicity |
| Counter freshness | Updates every few seconds | Exact real-time | Public display | Never required for views |
| Encoding hardware | General CPUs | Dedicated encoders | Flexibility; modest volume | Very high, steady volume |

On the module's axes: CDN delivery gives the lowest latency and cost per byte at the price of eventual consistency for removals; asynchronous transcoding trades time-to-watch for reliability and parallelism; event-based counts trade exactness and freshness for throughput, cost and fraud resistance.

## A 45-minute interview walkthrough

**Minutes 0-5: requirements.** Ask: upload and watch, or also live? Which devices? How many uploads and views? Do counts need to be exact? Which parts of discovery are in scope? State: fast start, few stalls, durable originals, resumable uploads, processing in minutes, approximate counts.

**Minutes 5-10: estimates.** "500 hours a minute is 720,000 hours a day. At 10 Mbit/s that's about 3 PB of originals a day; renditions in two codecs are more than that again, so lazy encoding matters. A billion watch-hours at 3 Mbit/s is 1.4 EB a day, about 125 Tbit/s average, which only an edge network can serve."

**Minutes 10-15: API and data model.** Resumable upload session; watch API returning metadata and a signed manifest URL; view events. Videos, renditions and stats tables; bytes in object storage.

**Minutes 15-22: high-level design.** Draw upload service, originals, workflow and encoders, renditions storage, CDN with shields, watch API and metadata, event log and aggregation. Walk the life of a video from upload to first view.

**Minutes 22-40: deep dives.** The pipeline (chunked parallel encoding, DAG, idempotent tasks, progressive publishing, lazy ladders); delivery (segments and manifests, ABR logic, CDN hierarchy and hit ratios, startup); counting (events, dedupe, windows, batch flush, hot partitions). Follow the interviewer if they steer toward recommendations or live streaming.

**Minutes 40-45: failures and wrap-up.** Worker crash, encoding backlog, edge failure, takedowns. Close with costs: egress, encoding and storage, and the levers for each.

Mid-level candidates should separate metadata from bytes, use a CDN, and make transcoding asynchronous. Senior candidates are expected to quantify egress and encoding, explain ABR and segments, discuss CDN hierarchy and hit ratios, and treat view counting and long-tail storage as real design problems.

## Common mistakes

- **Serving video bytes from application servers or the database.** Bytes belong in object storage behind a CDN.
- **Synchronous transcoding in the upload request.** Make it an asynchronous, resumable workflow.
- **One file per video.** Without segments and multiple renditions, players cannot adapt and stall on slow networks.
- **Encoding everything for every video.** The long tail makes this the largest waste of storage and compute.
- **Bits versus bytes.** Off by eight in bandwidth estimates.
- **Counting views with database increments.** Hot rows, cache churn and easy fraud; use events and aggregation.
- **Forgetting takedowns.** Cached segments keep playing; use signed, expiring URLs and status checks.
- **Designing the recommendation model instead of the boundary.** Unless asked, define its inputs, its call with a timeout, and the fallback.

## Interview perspective

**"How does upload work for a 20 GB file on a bad connection?"** Resumable session, chunked byte ranges, persisted before acknowledgement, resume by asking for the received range, direct-to-storage writes.

**"What happens between upload and playable?"** The workflow: probe, split at keyframes, parallel encode per chunk and rendition, package, side tasks, policy checks, progressive publish, state machine.

**"How does playback adapt to the network?"** Segments and manifests; throughput- and buffer-based selection; start low; hysteresis.

**"How do you serve 100+ Tbit/s?"** Edge caches near viewers and inside ISPs, shields, popularity skew and hit ratios, pre-positioning, efficient codecs.

**"How do you count views?"** Events, dedupe by ID, counting rules, stream aggregation with periodic flush, fraud filtering, approximate display.

**Follow-ups interviewers push on:** live streaming (a continuous pipeline: ingest over a protocol such as RTMP or SRT, encode in real time, very short segments, latency of seconds, no lazy encoding); 4K and HDR (more renditions, more expensive encodes); copyright fingerprinting; private and paid content (signed URLs, DRM); regional restrictions (checked in the watch API, enforced by signed URLs); deleting a channel's data ([[d7-privacy-deletion]]).

> [!INTERVIEW] What a strong answer sounds like
> "The dominant number is egress: a billion watch-hours at 3 megabits is over a hundred terabits a second, so the origin must serve only a small fraction of it. I'd store every rendition as immutable two-to-six-second segments under URLs that never change, so edges can cache them forever. Hit ratios follow popularity skew: edges handle the head, a regional shield collapses misses for the tail, and lazy encoding stops us paying for six renditions of videos nobody watches."

## Practice

### Easy: egress for one popular video

A video is 12 minutes long and is watched to the end by 2 million viewers in its first day, at an average of 4 Mbit/s. (1) How much data does that day's viewing deliver? (2) If the edge hit ratio for it is 99%, how much reaches the origin or shields?

> [!HINT] Approach and solution
> (1) One view: 12 × 60 s × 4 Mbit/s = 2,880 Mbit = 360 MB. Two million views: 720 TB. (2) 1% of 720 TB = 7.2 TB reaches the next tier. Since the video's renditions total a few gigabytes, nearly all of those misses are edges fetching the same segments for the first time or after eviction; a shield turns them into far fewer origin reads.

### Medium: the encoding backlog

The platform encodes six renditions in two codecs for every upload. Uploads double for a week because of a viral trend; the encoding fleet is fixed for that week, and processing delays grow from 5 minutes to 6 hours. Propose changes to bring the delay down without buying hardware, and estimate their effect.

> [!HINT] Approach and solution
> The fleet's work is uploads × renditions × codecs. Encode only two renditions (360p and 720p) in H.264 at upload, and add the rest when a video passes, say, 1,000 views: since most uploads get few views, this cuts initial work from 12 encodes per video to 2, about a sixfold reduction, which more than absorbs the doubling. Publish progressively after the first rendition. Put short videos and popular creators in a higher-priority queue. Move re-encodes (codec upgrades of old videos) to off-peak or pause them. Check that the split step is chunking long videos so they spread across workers rather than blocking one worker for hours.

### Hard: design live streaming

Add live streaming: a creator streams from an app, and up to 5 million viewers watch with under 10 seconds of delay from camera to screen. Design ingest, processing, delivery and what changes from the on-demand design.

> [!HINT] Approach and solution
> Ingest: the creator's app sends a continuous stream to the nearest ingest point (RTMP, SRT or WebRTC), which forwards it to a live encoder in the same region; keep a standby encoder ready for failover. Processing: encode in real time into a small ladder (say 4 renditions), cutting 1-2 second segments (or partial segments with low-latency HLS/DASH extensions), and update the manifest as segments appear; there is no lazy encoding or long DAG, and policy checks run on samples in parallel. Delivery: segments are pushed to shields and pulled by edges; 5 million viewers at 3 Mbit/s is 15 Tbit/s, served almost entirely from edges since everyone requests the same few segments, with request coalescing at every tier because millions of requests for a new segment arrive within the same second. Manifests change every segment, so they get TTLs of about one segment duration. Players keep a smaller buffer (a few seconds) to meet the latency goal, which makes stalls more likely on bad networks; ABR must be more conservative. The recording is saved and processed by the on-demand pipeline afterwards.

## Quick revision {#quick-revision}

- Requirements: upload, process, watch with adaptation, metadata and counts; fast start, few stalls, durable originals, resumable uploads, minutes of processing, approximate counts.
- Estimates (500 h/min, 10 Mbit/s originals, 2-codec ladder, 1B watch-hours at 3 Mbit/s, 5B views/day): 720k hours/day; ~3 PB originals/day; ~7.5 PB renditions/day; ~35M CPU-hours/day (assumed rate); ~1.4 EB/day egress, ~125 Tbit/s avg, 250 peak; ~58k view events/s. "500 hours per minute", not per day in millions.
- Upload: resumable session with byte ranges; persist chunks before acking; write originals straight to object storage; originals are the only irreplaceable artefact.
- Pipeline: probe, split at keyframes, encode chunk × rendition in parallel, package, thumbnails, captions, fingerprints, policy, publish; idempotent tasks; progressive publishing; priorities; lazy ladders for the long tail.
- Playback: segments of 2-6 s; HLS (RFC 8216) and DASH manifests; CMAF shares segments; ABR = throughput estimate with margin + buffer rules + start low + hysteresis.
- CDN: edges (some inside ISPs), regional shields, origin; hit ratio follows popularity skew; long tail misses; pre-position, immutable URLs with long TTLs, signed URLs, coalescing.
- Metadata: sharded by video_id, cached, status state machine, change events to search and recommendations.
- Views: events with IDs, dedupe, counting windows, stream aggregation, periodic flush, fraud filters, approximate display; likes as rows plus counts.
- Recommendations: consume events; called with a timeout; fallback to popular lists.

## Key takeaways {#key-takeaways}

- A video platform is limited by bytes, not queries: storage per day and egress per second drive almost every decision.
- Keep the original safe, then make processing an asynchronous, parallel, idempotent workflow; publish low resolutions first and encode expensive renditions only for videos that earn them.
- Segments, manifests and an adaptive player are what make playback smooth; the buffer absorbs sudden drops that no player can predict.
- CDN hit ratios come from popularity skew: edges serve the head, shields collapse misses for the tail, and immutable segment URLs make caching safe.
- Views are events, not database increments: deduplicate, apply counting rules, aggregate, and flush in batches.
- Recommendations are a separate system; this design's job is to feed it events, call it with a timeout, and fall back gracefully.
