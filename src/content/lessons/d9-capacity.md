---
summary: After requirements, a design interview needs three short, concrete artefacts — a capacity estimate, an API and a data model — and each must earn its place by driving a design decision. This lesson teaches how to estimate only the numbers that change the design, how to write a compact API with idempotent writes, cursor pagination and a consistent error contract, and how to derive a schema, keys and indexes from the critical access patterns, using a photo-sharing service as the running example.
difficulty: intermediate
minutes: 115
objectives:
  - Run a three-to-five-minute capacity estimate in an interview, stating assumptions and rounding, and tie every number to a design decision
  - Choose which quantities to estimate (QPS, storage, bandwidth, cache, fan-out) by asking which decision each one could flip
  - Design a compact resource-oriented API for the core use cases, including authentication, versioning and long-running operations
  - Make write endpoints safe to retry with idempotency keys, paginate lists with cursors, and define a consistent error contract
  - Derive tables, primary keys, partition keys and indexes from the critical access patterns, and explain the read and write cost of denormalisation
---

## Introduction

Once the requirements are on the board, a design interview moves from *what* to *how much* and *through what interface*. Three short artefacts bridge the gap between the requirement list and the architecture diagram:

- a **capacity estimate** — a handful of numbers (peak requests per second, storage growth, bandwidth, cache size) derived from the agreed scale;
- an **API** — the few calls clients make, with their inputs, outputs and failure behaviour;
- a **data model** — the main entities, how they are keyed, and how the most important queries will find them.

Candidates often treat these as boxes to tick. They spend six minutes on arithmetic that never influences anything, list twenty endpoints with every field, and draw an entity-relationship diagram worthy of a database course. The interviewer learns little from any of it. The useful version is short and sharp: each number answers a design question, each endpoint maps to a core use case and shows how retries and lists behave, and each table is keyed for the query that hits it hardest.

This lesson teaches that version. It uses one running example throughout — a **photo-sharing service** with followers and a home feed — so you can see the three artefacts connect: the estimate shows reads outnumber writes 200 to 1 and that one celebrity post would touch 50 million rows; the API exposes a cursor-paginated feed and an idempotent upload; the data model contains a precomputed feed table whose design follows directly from those numbers.

The estimation arithmetic itself is taught in the D8 lessons — [[d8-estimation-method]], [[d8-qps]], [[d8-storage]] and [[d8-server-requirements]]. API building blocks are in D6, from [[d6-api-foundations]] to [[d6-pagination]] and [[d6-idempotency]]. Data modelling foundations are in [[d5-data-modeling]]. This lesson is about using all three under interview conditions.

## Before you start

- **Requirements** — the functional list, scale assumptions and per-operation targets these artefacts are built from. See [[d9-requirements]].
- **Back-of-the-envelope arithmetic** — DAU to QPS, peak factors, bytes per year. [[d8-qps]] and [[d8-storage]] cover it step by step; [[d8-powers-of-two]] helps with units.
- **HTTP and REST basics** — methods, status codes, resources. See [[d6-rest]] and [[d6-resource-modelling]].
- **Indexes and partitioning** — what an index is for and what a partition (shard) key does. [[d5-secondary-indexes]], [[d5-sharding]] and [[d4-shard-key-selection]] explain them.

## The intuition: a removal company's survey

When you book a house move, a surveyor visits. They do not count every book and spoon. They count the things that decide the job: how many rooms, the large items (piano, wardrobes), whether there is a lift or narrow stairs, how far the new house is. From that they pick the size of the truck, the number of movers and whether the piano needs a specialist. Counting spoons would take longer and change nothing. That is **estimating only what changes the decision**.

Then they agree the **contract** with you: what they will move, what happens if something is broken, what you do if the truck is late, and how you refer to your booking when you call back — the booking reference means that if you phone twice about the same move, you do not get two trucks. That is the **API**, and the booking reference is an **idempotency key**.

Finally, they label every box by **destination room**, not by the room it came from or by what is inside, because the one question that matters on arrival is "where does this go?". That is **modelling data by access pattern**: you organise storage around the question that will be asked most often and most urgently.

The analogy stops at scale. A removal company handles one move at a time; a system handles thousands of "moves" a second, so a labelling scheme that makes one question fast can make another impossibly slow. Choosing which question to optimise is the real decision, and the numbers are how you make it.

## Capacity estimation in the interview

**Capacity estimation** in a design interview is a few minutes of back-of-the-envelope arithmetic that turns the agreed scale into the numbers the design depends on: peak read and write rates, storage growth, bandwidth, cache size and, when relevant, fan-out. It comes right after requirements and before the API, because its conclusions — "reads dominate", "photos cannot live in the database", "we need a CDN" — shape every later choice.

### Where it sits and how long it takes

Three to five minutes in a 45-minute interview, a little more in a 60-minute one ([[d9-time-budget]]). That is enough for one chain of arithmetic with five to eight results. It is not enough to estimate everything, which is why the next section is about choosing.

Some interviewers skip estimation ("don't worry about numbers, assume it's large") and some make it the centre of the conversation. If they skip it, still state the two or three conclusions you would have reached ("I'll assume reads dominate heavily and that media is too large for the database — tell me if that's wrong"), because the design will rely on them.

### The method in four steps

1. **Write the assumptions** in one block, as round numbers: users, actions per user, object sizes, peak factor, follower counts. Every later number derives from this block, so an interviewer who disagrees with a result can point at the input.
2. **Compute rates.** Daily volume ÷ ~10^5 seconds gives the average; multiply by the peak factor. Separate reads and writes.
3. **Compute sizes.** Bytes per object × objects per day × 365 for yearly growth; bandwidth as peak rate × bytes per response; cache as hot items × bytes per item.
4. **Say the conclusion for each number.** "So reads are 200 times writes: optimise the read path first." A number without a conclusion is wasted time.

### Rounding rules that keep it fast

Precision is not the goal; the order of magnitude is. A few habits make the arithmetic quick and safe:

- A day is 86,400 seconds; use 10^5 and remember the result is about 15% low (or use 86,400 when a number is near a threshold).
- 1 million per day ≈ 12 per second; 1 billion per day ≈ 12,000 per second.
- Round inputs to one significant figure (50 million, not 47.3 million) and results to one or two.
- Keep units in the arithmetic (`50M × 0.1 × 2.5 MB`) so that bytes and bits, and per-day and per-second, are never confused. Network bandwidth is usually quoted in bits per second; storage in bytes.
- Sanity-check each result against something you know: if a startup's metadata comes out at petabytes, an assumption is wrong.

### A corrected example from the notes

A common sample answer for a paste-sharing service estimates 10 million new pastes a day at 10 KB each — about 100 GB a day, 36 TB a year — and then says "cache the top 20% of pastes, so about 7 TB of cache". The first part is fine. The cache figure is not: it takes 20% of a *whole year's* data, as if every paste ever written were equally likely to be read. In practice reads concentrate heavily on recent and popular pastes, so the cache should be sized from the **hot working set** — for example, 20% of one day's new pastes is about 20 GB, which fits comfortably in memory on one or two cache nodes. The lesson is that a cache is sized from the access pattern (what is read often), not from total storage. [[d8-cache-sizing]] covers working-set estimation.

## Estimate what changes the design {#d9-estimate-only-decisions}

**Estimating what changes the design** means computing only the numbers that could flip a design decision, and for each one, knowing in advance which decision and roughly where the threshold lies. Instead of "let me estimate QPS, storage, bandwidth and servers", the question becomes "do photos fit in the database?", "do we need a cache?", "can we afford to precompute every user's feed?" — and the estimate answers those, nothing more.

### Why fewer numbers are better

Every estimate costs interview time, and every number you write invites a follow-up. A number that does not lead to a decision costs time and adds nothing. Worse, a long list of numbers buries the two that matter. Interviewers consistently reward candidates who say "the number that matters here is X, because it decides Y" over candidates who produce a page of arithmetic.

The skill is knowing, for each kind of system, which numbers are decisive. Some common ones:

| Question the design must answer | Number that answers it | Rough threshold that flips it |
|---|---|---|
| Do we need a cache or read replicas? | Peak read QPS on the main read path | Beyond what one database comfortably serves (often a few thousand to low tens of thousands of simple queries a second, hardware-dependent) |
| Do we need to partition writes? | Peak write QPS and write size | Beyond a single primary's write capacity (often low thousands of writes a second for transactional rows) |
| Can the blob live in the database? | Object size × objects per year | Anything over a few hundred KB per object, or terabytes per year, goes to object storage |
| Do we need a CDN? | Peak egress bandwidth | Multi-gigabit egress of cacheable content |
| Can we precompute per-user results? | Fan-out per write × write rate, and worst-case fan-out | Fan-out total beyond what the store absorbs, or single writes touching millions of rows |
| Does the hot set fit in memory? | Hot items × bytes per item | Beyond a few hundred GB per cluster becomes expensive |
| Will one key be hot? | Largest key's share of traffic | A single key needing more than one node's capacity |

The thresholds are deliberately rough and hardware-dependent; say them as assumptions ("I'll assume one primary handles about 2,000 writes a second for rows this size"). What matters is that you compare each number to *something*.

### A decision-driven estimate, run

The script applies this to the photo-sharing service. Every computed number is compared with a threshold, and the output prints the decision it drives. The assumptions are listed once at the top, as you would write them on the board.

```js title="estimate.js"
// Estimate only what changes the design: every number is compared with a threshold
// that would flip a decision. Assumptions are stated once, at the top.
const A = {
  dau: 50e6, uploadsPerUser: 0.1, feedLoadsPerUser: 20, peakFactor: 3,
  photoBytes: 2.5e6, // original plus resized copies
  metaBytes: 1000, // one post row with indexes
  imagesPerFeedPage: 20, imageBytesShown: 200e3,
  avgFollowers: 200, celebrityFollowers: 50e6,
  cachedUsersShare: 0.2, feedEntries: 500, entryBytes: 16,
};
const DAY = 86400;
function fmt(n) {
  const units = [[1e15, ' P'], [1e12, ' T'], [1e9, ' G'], [1e6, ' M'], [1e3, ' k']];
  for (const [size, suffix] of units) {
    if (n >= size) return (n / size).toFixed(1) + suffix;
  }
  return n.toFixed(0);
}

const checks = [];
function check(name, value, unit, limit, ifOver, ifUnder) {
  checks.push(`${name.padEnd(26)} ${(fmt(value) + unit).padStart(11)}  ->  ` +
    (value > limit ? ifOver : ifUnder));
}

const uploadsPeak = (A.dau * A.uploadsPerUser / DAY) * A.peakFactor;
const feedPeak = (A.dau * A.feedLoadsPerUser / DAY) * A.peakFactor;
check('upload writes (peak)', uploadsPeak, '/s', 2000,
  'partition writes', 'one primary handles writes');
check('feed reads (peak)', feedPeak, '/s', 5000,
  'cache or precompute feeds', 'database reads are fine');
check('read:write ratio', feedPeak / uploadsPeak, ':1', 10,
  'optimise the read path first', 'balanced workload');
const photoPerYear = A.dau * A.uploadsPerUser * A.photoBytes * 365;
check('photo bytes per year', photoPerYear, 'B', 10e12,
  'object storage, not the DB', 'could live in the DB');
const metaPerYear = A.dau * A.uploadsPerUser * A.metaBytes * 365;
check('post metadata per year', metaPerYear, 'B', 5e12,
  'shard metadata soon', 'one DB for a few years');
const egress = feedPeak * A.imagesPerFeedPage * A.imageBytesShown * 8;
check('image egress (peak)', egress, 'bit/s', 10e9,
  'CDN is mandatory', 'origin can serve images');
const fanoutPeak = uploadsPeak * A.avgFollowers;
check('fan-out inserts (peak)', fanoutPeak, '/s', 100000,
  'fan-out on read only', 'fan-out on write is affordable');
check('one celebrity post', A.celebrityFollowers, ' rows', 1e6,
  'hybrid: pull celebrity posts', 'push to everyone');
const cache = A.dau * A.cachedUsersShare * A.feedEntries * A.entryBytes;
check('feed cache size', cache, 'B', 1e12,
  'too big for RAM; rethink', 'fits in a small cache cluster');

checks.forEach((line) => console.log(line));
```

```output
upload writes (peak)             174/s  ->  one primary handles writes
feed reads (peak)             34.7 k/s  ->  cache or precompute feeds
read:write ratio                 200:1  ->  optimise the read path first
photo bytes per year            4.6 PB  ->  object storage, not the DB
post metadata per year          1.8 TB  ->  one DB for a few years
image egress (peak)         1.1 Tbit/s  ->  CDN is mandatory
fan-out inserts (peak)        34.7 k/s  ->  fan-out on write is affordable
one celebrity post         50.0 M rows  ->  hybrid: pull celebrity posts
feed cache size                80.0 GB  ->  fits in a small cache cluster
```

Walk through the arithmetic for the important lines, because in an interview you do it by hand:

- **Uploads.** 50M users × 0.1 uploads = 5 million photos a day. ÷ 86,400 ≈ 58 a second; × 3 ≈ 174 at peak. Small — the write path is not where the difficulty lies.
- **Feed reads.** 50M × 20 = 1 billion feed loads a day ≈ 11,600 a second; × 3 ≈ 35,000 at peak. Divided by 174 writes, the ratio is about 200:1. The design must be built around reading feeds cheaply.
- **Photo bytes.** 5M photos × 2.5 MB = 12.5 TB a day ≈ 4.6 PB a year. That rules out the database for image bytes; they go to object storage, and the database stores a pointer ([[d5-object-storage]]).
- **Metadata.** 5M × 1 KB = 5 GB a day ≈ 1.8 TB a year. A single well-provisioned relational database can hold that for a few years; partitioning can wait but should be planned.
- **Egress.** 35,000 feed loads × 20 images × 200 KB × 8 bits ≈ 1.1 terabits a second at peak. That is an upper bound — clients cache images they have already seen — but even a tenth of it is far beyond what origin servers should serve, so a CDN is not optional ([[d5-cdn]]).
- **Fan-out.** If each new photo is copied into every follower's precomputed feed, 174 posts a second × 200 average followers ≈ 35,000 feed inserts a second at peak, which a partitioned key-value or wide-column store absorbs. But one celebrity with 50 million followers would generate 50 million inserts for a single post. So precompute for ordinary users and merge celebrity posts at read time — the hybrid approach ([[d10-feed-celebrity]]).
- **Feed cache.** Keep the newest 500 entries (post id and timestamp, 16 bytes) for the most active 20% of users: 10M × 500 × 16 bytes = 80 GB. A small cache cluster holds that.

Nine numbers, nine decisions. Notice what was *not* estimated: server counts, comment volume, likes. They might matter in a deep dive, but none changes the high-level design, so they wait.

### Which numbers to skip

A good test before computing anything: *if this number came out ten times larger or smaller, would I draw a different design?* If not, skip it. For the photo service, the number of app servers does not change the design (they are stateless and scale horizontally), so it can wait until someone asks. For a video-streaming service, by contrast, bandwidth is the whole problem and must be computed carefully; for a URL shortener, storage is so small it barely matters while the read rate is everything.

### Presenting it

Write the assumptions as one line, the computed numbers as a short column, and an arrow from each to its conclusion — exactly the shape of the script's output. Then say the two or three conclusions that matter most aloud: "Reads are 200 times writes, so the read path gets the design effort. Images are petabytes and terabits, so object storage plus a CDN. And one celebrity post would touch 50 million rows, so the feed has to be hybrid." That takes fifteen seconds and sets up the rest of the interview.

```quiz
Q: A URL shortener expects 100 million new links a month and 10 billion redirects a month. Each link record is about 500 bytes. Which estimate most affects the high-level design?
- [ ] Storage: about 50 GB a month, so about 600 GB a year
- [x] Redirect rate: about 3,900 a second on average and roughly 10,000+ at peak, about 100 reads per write, so the lookup path needs caching
- [ ] Number of app servers needed for link creation
- [ ] Bandwidth for link creation requests
> 10 billion ÷ (30 × 86,400 ≈ 2.6 million seconds) ≈ 3,900 redirects a second on average, several times that at peak, against about 39 creations a second — a 100:1 read-heavy workload on tiny, rarely changing records, which is exactly what a cache serves. The storage figure is correct but small enough to fit in one database, so it changes little. Creation-side servers and bandwidth are trivial at 39 writes a second.
```

## API design {#d9-api-design}

**API design** in a system design interview is a short list of the calls clients make to the system — their paths, methods, inputs, outputs and failure behaviour — written for the core use cases only. It fixes the contract between clients and the backend, which makes the rest of the design concrete: every endpoint has to be served by some component, and every input and output has to be stored or computed somewhere. In an interview it usually takes three to five minutes and covers four to eight endpoints.

### Start from the core use cases

Derive endpoints from the functional requirements, one or two per core use case. For the photo service:

```text
POST   /v1/uploads                       -> 201 {uploadId, uploadUrl}     # get a place to upload
POST   /v1/posts                         -> 201 {postId}                  # publish a post
       body {uploadId, caption}; header Idempotency-Key
GET    /v1/feed?cursor=&limit=20         -> 200 {items[], nextCursor}     # home feed
GET    /v1/users/{userId}/posts?cursor=  -> 200 {items[], nextCursor}     # profile grid
PUT    /v1/users/{userId}/followers/me   -> 204                          # follow (idempotent)
DELETE /v1/users/{userId}/followers/me   -> 204                          # unfollow
```

Six endpoints, each tied to a requirement: upload and publish, read the feed, view a profile, follow and unfollow. Comments and likes are out of scope or mentioned in a line.

A few choices in that list are worth saying out loud because they show judgement:

- **Uploading is split from publishing.** The client first asks for an upload location and sends the image bytes directly to object storage using a short-lived signed URL; then it publishes the post referencing the upload. App servers never stream gigabytes of image data, and a failed publish does not require re-uploading the photo ([[d5-presigned-upload]]).
- **Follow is a `PUT` on a sub-resource, not a `POST /follow`.** "Make me a follower of this user" is naturally idempotent — doing it twice leaves one follow relationship — and `PUT` expresses that. A `POST` would need an idempotency key to be safe to retry.
- **The feed is a resource of the current user** (`/v1/feed`, user from the token), not `/v1/users/{id}/feed`, which would invite the question of whether one user may read another's feed.

### Resources, methods and status codes

Most interview APIs are **resource-oriented** (REST style): URLs name things (nouns), and HTTP methods say what to do to them.

| Method | Meaning | Safe to retry? | Typical success status |
|---|---|---|---|
| `GET` | Read a resource or list | Yes (no side effects) | 200 |
| `POST` | Create a new resource, or trigger an action | No, unless made idempotent with a key | 201 (created), 202 (accepted for async work) |
| `PUT` | Create or fully replace at a known URL | Yes, by definition (same request, same result) | 200 or 204 |
| `PATCH` | Partially update | Depends on the patch (set a field: yes; increment: no) | 200 or 204 |
| `DELETE` | Remove | Yes (deleting twice leaves it deleted) | 204 |

"Safe to retry" is the property HTTP calls **idempotent**: making the same request several times has the same effect on the server as making it once. It matters because networks fail in ways where the client does not know whether its request was processed; the next section deals with the methods that are not idempotent by nature.

Use status codes for what they mean: 400 for malformed input, 401 when not authenticated, 403 when authenticated but not allowed, 404 for missing resources, 409 for a conflict with current state, 422 for a well-formed request that cannot be processed, 429 when rate-limited, and 5xx only for server-side failures. Returning 200 with an error in the body breaks clients, caches and monitoring, all of which read the status code.

### Authentication, versioning and identifiers

Three lines on the board settle questions the interviewer might otherwise raise later:

- **Authentication.** "Clients send a bearer token (for example an OAuth 2.0 access token or a session token); the gateway validates it and passes the user id to services." That is usually enough ([[d6-authentication]]).
- **Versioning.** A `/v1/` prefix (or a version header) lets you make breaking changes later without breaking old mobile apps that cannot be force-upgraded. Additive changes — new optional fields — do not need a new version ([[d6-versioning]]).
- **Identifiers.** Expose opaque ids (random or time-ordered 64-bit ids, UUIDs) rather than database auto-increment numbers. Auto-increment ids leak business volume, let anyone enumerate resources, and become awkward once data is partitioned across databases. Time-ordered ids such as Snowflake-style ids also sort by creation time, which helps pagination ([[d10-id-uuid-snowflake]]).

### Long-running operations

Some actions take longer than a client should wait on one HTTP request: transcoding a video, generating an export, processing a batch. Do not hold the request open. Return **202 Accepted** with a job resource, and let the client poll it or receive a webhook or push notification when it completes:

```text
POST /v1/exports            -> 202 {jobId, status: "queued"}
GET  /v1/exports/{jobId}    -> 200 {status: "running" | "done" | "failed", resultUrl?}
```

For the photo service, resizing a photo into several sizes is fast enough to do asynchronously after the publish call returns: the post is created at once, and its thumbnails appear a second or two later. [[d6-sync-vs-async-api]] and [[d6-export-jobs]] cover the patterns.

### REST, gRPC or GraphQL

REST over HTTP with JSON is the default for public and mobile APIs and is almost always the right choice in an interview. Two alternatives are worth a sentence when they fit:

| Style | Latency | Payload efficiency | Complexity | Failure behaviour | Choose this when… |
|---|---|---|---|---|---|
| REST + JSON | Good | Moderate (text) | Low; universal tooling, HTTP caching | Plain HTTP semantics; retries by method | Public, mobile and browser APIs; default |
| gRPC | Lower (binary, HTTP/2 multiplexing) | High (Protocol Buffers) | Medium; needs generated stubs | Deadlines and status codes built in | Internal service-to-service calls with strict contracts |
| GraphQL | Fewer round trips for complex screens | Client picks fields | Higher; query cost control and caching are harder | One endpoint; partial errors in the body | Many client types needing different shapes of the same data |
| WebSocket / SSE | Lowest for server-to-client push | Efficient for small messages | Stateful connections to manage | Reconnect and resume logic needed | Real-time updates (chat, live location, notifications) |

A common, defensible combination is REST at the edge for clients and gRPC between internal services. [[d6-rest-vs-grpc-vs-graphql]] compares them in depth.

> [!MISTAKE] Listing every field and every CRUD endpoint
> Twenty endpoints with full JSON schemas take ten minutes and tell the interviewer nothing about your design judgement. List the endpoints for core use cases, show the important fields, and spend the saved minutes on idempotency, pagination and the hard parts of the architecture.

```quiz
Q: A client needs to start a video transcode that takes several minutes. Which API shape is best?
- [ ] `POST /v1/videos/{id}/transcode` that returns 200 with the transcoded file URL when finished
- [x] `POST /v1/videos/{id}/transcodes` that returns 202 with a job id, plus `GET /v1/transcodes/{jobId}` for status (and optionally a webhook)
- [ ] `GET /v1/videos/{id}?transcode=true`
- [ ] A WebSocket that streams the transcoding progress as the only interface
> Holding an HTTP request open for minutes ties up connections and fails on any network hiccup, leaving the client unsure whether the work started. Returning 202 with a job resource makes the work trackable and the request quick. A `GET` must not trigger side effects. A WebSocket for progress can be a nice extra, but the job resource is still needed so status survives reconnects.
```

## Idempotency, pagination and error contracts {#d9-api-idempotency-pagination}

Three API details separate a sketch from a design that survives real clients: **idempotency** (a retried write has the same effect as a single write), **pagination** (large lists are returned in stable pages), and an **error contract** (every failure is reported in one predictable shape that tells the client whether to retry). Interviewers ask about all three because each one hides a real failure mode — duplicate charges, missing or repeated feed items, retry storms — that shows up only at scale.

### Idempotency: why retries create duplicates

A mobile client sends `POST /v1/posts`. The server creates the post and sends `201`. The response is lost — the phone switched from Wi-Fi to cellular. From the client's point of view, the request timed out; it cannot tell whether the post was created. If it retries, it may create a second post. If it does not, the user may lose the post. Neither is acceptable, and for payments the duplicate is a double charge.

The standard fix is an **idempotency key**: a unique value the client generates once per logical operation (a UUID is typical) and sends with every attempt, usually in an `Idempotency-Key` header. The server remembers the key along with the response it produced. A repeat request with the same key returns the stored response instead of doing the work again. The script shows the difference, including a misuse case — the same key sent with a different body.

```js title="idempotency.js"
// A client posts a photo, the response is lost, the client retries.
// Without an idempotency key the server creates two posts; with one it replays.
function makeServer(useKeys) {
  const posts = [];
  const seen = new Map(); // idempotency key -> { bodyHash, response }
  let nextId = 100;
  return {
    posts,
    handle(req) {
      if (useKeys && req.key) {
        const prior = seen.get(req.key);
        if (prior && prior.bodyHash !== JSON.stringify(req.body)) {
          return { status: 422, error: 'key reused with a different body' };
        }
        if (prior) return { ...prior.response, replayed: true };
      }
      const post = { id: nextId++, caption: req.body.caption };
      posts.push(post);
      const response = { status: 201, id: post.id };
      if (useKeys && req.key) {
        seen.set(req.key, { bodyHash: JSON.stringify(req.body), response });
      }
      return response;
    },
  };
}

function client(server, label) {
  const req = { key: 'k-7f3a', body: { caption: 'sunset' } };
  server.handle(req); // the server commits, but the response is lost on the network
  const retry = server.handle(req); // the client times out and retries
  const misuse = server.handle({ key: 'k-7f3a', body: { caption: 'beach' } });
  const pad = ' '.repeat(label.length);
  console.log(`${label}: retry -> ${JSON.stringify(retry)}`);
  console.log(`${pad}  reused key, new body -> ${JSON.stringify(misuse)}`);
  console.log(`${pad}  posts stored: ${server.posts.length}`);
}

client(makeServer(false), 'no keys  ');
client(makeServer(true), 'with keys');
```

```output
no keys  : retry -> {"status":201,"id":101}
           reused key, new body -> {"status":201,"id":102}
           posts stored: 3
with keys: retry -> {"status":201,"id":100,"replayed":true}
           reused key, new body -> {"status":422,"error":"key reused with a different body"}
           posts stored: 1
```

Without keys, the retry creates post 101 — a duplicate the user will see in their profile — and the misbehaving third request creates another. With keys, the retry gets back exactly the original response (post 100), marked as a replay, and the server stores one post. The server also stores a fingerprint of the original body, so a client bug that reuses a key for a *different* operation is rejected with 422 instead of silently returning the wrong post.

The script is single-threaded, so it skips three details a real implementation must handle, and which make good interview follow-ups:

- **Atomicity.** The key and the result must be recorded in the same transaction as the side effect (for example, an `idempotency_keys` table in the same database as the posts, with a unique constraint on the key). If the post is committed but the key is not, a retry duplicates it; if the key is committed but the post is not, a retry wrongly returns success.
- **Concurrent duplicates.** Two attempts can arrive at the same time on different servers. The first to insert the key wins; the other should either wait for the result or get **409 Conflict** ("request in progress") and retry shortly.
- **Retention.** Keys are kept for a bounded time — commonly 24 hours to a few days — long enough to cover client retries, then deleted.

Idempotency is needed for every non-idempotent write that clients may retry: creating posts, sending messages, placing orders, charging cards. `PUT` and `DELETE` are idempotent by design if implemented correctly, and `GET` never needs it. [[d6-idempotency]] and [[d10-payment-idempotency]] go deeper.

### Pagination: offset versus cursor

Any endpoint that returns a list must return it in pages, or a user with 100,000 posts will produce a 100,000-item response. There are two common styles.

**Offset pagination** asks for "items 40–59": `?offset=40&limit=20`. It is simple and lets a client jump to page 7. It has two problems. Performance: to return items 40,000–40,019, most databases must walk past the first 40,000 rows, so deep pages get slower. Correctness: if items are inserted or deleted between page requests, every later item shifts position, so the reader sees duplicates or misses items.

**Cursor pagination** (also called keyset pagination) asks for "the 20 items after this one": the server returns an opaque `nextCursor` encoding the sort key of the last item returned (for a feed, its timestamp and id), and the next request asks for items strictly older than that. The database uses an index to jump straight there, so every page is equally fast, and inserts above the cursor cannot shift what comes next.

The script runs both on a newest-first feed while the data changes between pages.

```js title="pagination.js"
// A feed sorted newest first. Between page 1 and page 2, two new posts arrive
// and one post from page 1 is deleted. Compare offset and cursor pagination.
let posts = [];
for (let id = 1; id <= 12; id++) posts.push({ id, ts: id * 10 });
const newestFirst = () => [...posts].sort((a, b) => b.ts - a.ts || b.id - a.id);

function offsetPage(offset, limit) {
  return newestFirst().slice(offset, offset + limit).map((p) => p.id);
}
function cursorPage(cursor, limit) {
  // Cursor = (ts, id) of the last item seen; ask for strictly older items.
  const rows = newestFirst().filter((p) => !cursor ||
    p.ts < cursor.ts || (p.ts === cursor.ts && p.id < cursor.id));
  const page = rows.slice(0, limit);
  const last = page[page.length - 1];
  return { ids: page.map((p) => p.id), next: last && { ts: last.ts, id: last.id } };
}

const page1Offset = offsetPage(0, 4);
const page1Cursor = cursorPage(null, 4);
console.log(`page 1 (both):  ${page1Offset.join(' ')}`);

posts.push({ id: 13, ts: 130 }, { id: 14, ts: 140 }); // two new posts on top
posts = posts.filter((p) => p.id !== 10); // a page-1 post is deleted

console.log(`page 2 offset:  ${offsetPage(4, 4).join(' ')}   <- 9 shown twice`);
const page2 = cursorPage(page1Cursor.next, 4);
console.log(`page 2 cursor:  ${page2.ids.join(' ')}   <- continues after 9`);

// Deletions shift offsets the other way: drop two items from page 1 instead.
posts = [];
for (let id = 1; id <= 12; id++) posts.push({ id, ts: id * 10 });
offsetPage(0, 4); // reader sees 12 11 10 9
posts = posts.filter((p) => p.id !== 12 && p.id !== 11);
const after = offsetPage(4, 4).join(' ');
console.log(`after 2 deletes, offset page 2: ${after}   <- 8, 7 skipped`);
```

```output
page 1 (both):  12 11 10 9
page 2 offset:  9 8 7 6   <- 9 shown twice
page 2 cursor:  8 7 6 5   <- continues after 9
after 2 deletes, offset page 2: 6 5 4 3   <- 8, 7 skipped
```

Two new posts at the top push everything down by two, and one deletion pulls it up by one, so the offset reader's second page starts one position too early and shows post 9 again. The cursor reader asks for "older than post 9" and continues correctly. In the second scenario, two deletions on page 1 pull everything up by two, so the offset reader skips posts 8 and 7 entirely — they slid onto page 1, which the reader has already seen. The cursor includes the id as a tie-breaker, because two posts can share a timestamp; without it, items with equal timestamps at a page boundary could be skipped.

| Style | Latency on deep pages | Consistency under writes | Complexity | Failure behaviour | Choose this when… |
|---|---|---|---|---|---|
| Offset | Grows with offset | Duplicates and gaps when items move | Lowest | Wrong but no errors | Small, rarely changing lists; admin UIs needing "page 7 of 30" |
| Cursor (keyset) | Constant, uses an index | Stable; new items appear only when you return to the top | Medium: needs a unique, ordered sort key | Cursor may refer to a deleted item — still works, since it encodes values not positions | Feeds, timelines, chat history, any large or changing list |
| Snapshot / token over a frozen result | Constant | Perfectly stable view | Highest: server stores the result set | Tokens expire | Search results that must not shift while paging |

Make cursors **opaque** to clients (for example, base64-encoded JSON, ideally signed), so the server can change what is inside them without breaking anyone. [[d6-offset-vs-cursor]] and [[d6-pagination-consistency]] cover the details.

### Error contracts

An **error contract** is the promise that every failure comes back in the same structure, with a correct HTTP status and enough information for the client to decide what to do. A simple, widely used shape:

```json title="error response (HTTP 429)"
{
  "error": {
    "code": "RATE_LIMITED",
    "message": "Too many uploads. Try again in 30 seconds.",
    "retryable": true,
    "requestId": "req_8c1e2f"
  }
}
```

The fields each do a job. The **status code** lets generic infrastructure (load balancers, caches, client libraries, dashboards) treat the response correctly without parsing the body. A stable **machine-readable code** lets clients branch on the error without parsing human text. The **message** is for developers and, sometimes, users. A **retryable** hint (or the `Retry-After` header for 429 and 503) tells clients whether and when to retry, which is what prevents retry storms. A **request id** ties the client's report to the server's logs. RFC 9457 ("Problem Details for HTTP APIs") standardises a similar JSON shape if you want to name a standard.

The retry guidance matters most at scale. Clients should retry only errors that can succeed on a second attempt (timeouts, 429, 503, some 5xx), only when the request is idempotent or carries an idempotency key, and with exponential backoff plus random jitter so that thousands of clients do not retry in lockstep. Errors like 400, 403 and 422 must never be retried; the same request will fail the same way. [[d6-error-modelling]] and [[d7-retry-strategies]] go further.

> [!IMPORTANT] Idempotency and retries are one design
> Telling clients to retry on timeout is only safe if every retried write is idempotent. Saying "the client retries with backoff, and the `POST` carries an idempotency key so retries can't duplicate" in one breath is what interviewers are listening for.

```quiz
Q: A chat app's message history uses `?offset=N&limit=50`. Users report that when they scroll up through history while friends are actively chatting, they sometimes see the same message twice. What is the best fix?
- [ ] Increase the page size to 500 so fewer pages are needed
- [x] Switch to cursor pagination keyed on (sent_at, message_id), asking for messages strictly older than the last one returned
- [ ] Cache each page on the client for five minutes
- [ ] Lock the conversation while a user is paging
> New messages arriving at the newest end shift every offset by one, so the next page starts one item earlier and repeats a message. A cursor encodes the position by value — "older than this message" — so arrivals cannot shift it, and the id tie-breaker handles equal timestamps. Larger pages only reduce how often it happens; client caching does not fix the shifted offsets; locking a busy conversation is not acceptable.
```

## Data modelling {#d9-data-modelling}

**Data modelling** in a design interview means naming the core entities, deciding how each is stored and keyed, and showing how the important queries will find their data. It is narrower than database design in general: you do not need every column or a full entity-relationship diagram. You need the three to six tables or collections that carry the core use cases, their primary keys, the partition (shard) key if the data will be split across machines, the indexes the hot queries rely on, and a reason for the kind of store each lives in.

### Entities and relationships first

Start from the nouns in the functional requirements. For the photo service: **users**, **posts** (a photo with a caption), **follows** (a user follows another user), and the **feed** (the posts a user should see). Then the relationships: a user has many posts; a user follows many users and is followed by many (a many-to-many relationship, stored as its own table); a feed is a per-user list of post references.

```mermaid title="Core entities of the photo service"
erDiagram
  USER ||--o{ POST : creates
  USER ||--o{ FOLLOW : "follows (follower)"
  USER ||--o{ FOLLOW : "is followed (followee)"
  USER ||--o{ FEED_ENTRY : "has in feed"
  POST ||--o{ FEED_ENTRY : "appears in"
```

What to notice: `FOLLOW` and `FEED_ENTRY` are both relationship tables, and `FEED_ENTRY` is derived data — every row could be recomputed from posts and follows. That is the sign of **denormalisation**, a deliberate copy made to speed up a read, and it will need a reason.

### Choose the store per entity

Different entities have different shapes and access patterns, so they need not all live in the same kind of database. The usual choices in interviews:

| Store type | Good at | Weak at | Typical entities |
|---|---|---|---|
| Relational (PostgreSQL, MySQL) | Transactions, constraints, joins, flexible queries | Horizontal write scaling needs manual sharding | Users, orders, payments, anything with invariants |
| Key-value (Redis, DynamoDB used simply) | Very fast lookup by key | Queries by anything other than the key | Sessions, short-link lookups, caches, counters |
| Wide-column (Cassandra, Bigtable, DynamoDB with sort keys) | High write throughput, range reads within a partition | Ad-hoc queries, cross-partition transactions | Feeds, messages, time series, activity logs |
| Document (MongoDB) | Nested records read together, flexible schema | Many-to-many relationships, cross-document transactions at scale | Product catalogues, profiles with nested settings |
| Object storage (S3-style) | Huge immutable blobs, cheap and durable | Small random updates, queries | Photos, videos, backups, exports |
| Search index (Elasticsearch, OpenSearch) | Full-text and faceted search | Being the source of truth | Search over posts, products |

For the photo service: users, posts and follows in a relational database (moderate volume, relationships, and the 1.8 TB a year fits); photo bytes in object storage with only the key in the post row (petabytes); feeds in a wide-column or key-value store, because the feed is a high-write, per-user, time-ordered list read by key. That is **polyglot persistence** — several stores, each for what it does best ([[d5-polyglot-persistence]]). The cost is more systems to operate and keep in sync, so do it only when the access patterns require it; "everything in PostgreSQL until the numbers say otherwise" is a respectable starting point.

### Keys: primary, partition and sort

Three kinds of key decide how data is found:

- The **primary key** identifies a row uniquely (`post_id`).
- The **partition key** (shard key) decides which machine holds a row when the data is split. Rows with the same partition key live together, so a query that supplies it touches one machine; a query that does not must ask every machine ([[d4-cross-shard-queries]]).
- The **sort key** (or clustering key) orders rows within a partition, so range queries like "newest 20" read contiguous data.

In a wide-column feed table the primary key is often the pair (partition key `user_id`, sort key `created_at, post_id`): all of one user's feed lives on one partition, newest first. The partition key should be **high-cardinality** (many distinct values) and **evenly loaded**, and it should be the value the hottest query filters on.

### Normalise, then denormalise on purpose

A **normalised** schema stores each fact once (the author's username lives only in the users table) and joins at read time. It is easy to keep correct. A **denormalised** schema copies data to where it is read (the username is copied into each feed entry, or the whole feed is precomputed) so that reads are a single lookup. It is fast to read and expensive to keep consistent: when a username changes, every copy must be updated, or readers see the old one for a while.

The rule of thumb for interviews: normalise by default; denormalise where a hot read path would otherwise need an expensive join or scatter-gather, and say how the copies are kept up to date (synchronously in the same transaction, asynchronously from an event stream, or rebuilt periodically) and how stale they may be. [[d5-normalization-denormalization]] covers the theory.

### Two corrections to common rules of thumb

You will often see "the primary key should be the shard key" and "never use a monotonically increasing shard key". Both need qualification:

- The partition key should be the **leading part** of the key that the hottest query filters on, not necessarily the whole primary key. A feed table's primary key is (`user_id`, `created_at`, `post_id`), but only `user_id` is the partition key; including the timestamp in the partition key would scatter one user's feed across machines.
- A monotonically increasing key (a timestamp or auto-increment id) is a problem for **range partitioning**, where all new writes land in the last range and one machine takes every insert. Under **hash partitioning**, consecutive ids hash to different partitions, so the hot-tail problem does not arise — though range scans by that key are then lost. Say which partitioning scheme you mean ([[d4-range-hash-partitioning]]).

```quiz
Q: A ride-hailing trips table will be partitioned across many machines. The hottest query is "a rider's recent trips, newest first". Which partition key is best?
- [ ] `trip_id`, an auto-increment number, with range partitioning
- [x] `rider_id`, with trips ordered by start time inside each partition
- [ ] `city`, so all trips in a city are together
- [ ] `start_time` truncated to the day
> Partitioning by `rider_id` puts all of one rider's trips on one partition, sorted by time, so the hottest query reads a contiguous range on a single machine. Auto-increment ids with range partitioning send every new trip to the last partition and make the rider query hit every machine. City is low-cardinality and skewed (a big city overloads one partition), and a daily time key puts all of today's writes on one partition.
```

## Schema from critical access patterns {#d9-schema-access-patterns}

**Designing a schema from critical access patterns** means listing the most important queries the system must serve — with their rates and latency targets — before choosing tables, keys and indexes, and then shaping the storage so each of those queries is cheap. An **access pattern** is a specific query with its inputs and output: "given a user id, return the newest 20 feed items", "given a post id, return the post with its author name", "given a user id, add a follow". The idea is that storage is organised for the questions it must answer quickly, not for an abstract picture of the domain.

### Why access patterns come before tables

A schema can be perfectly normalised and still unusable at scale. Consider a home feed defined as "the newest 20 posts by anyone I follow". In a single normalised database, that is one query: join follows to posts, filter by follower, sort by time, limit 20. At small scale it is fine. At 35,000 feed requests a second, each touching posts from 200 followees, it is not — and no amount of tuning changes the fact that the query has to gather rows from 200 authors. The data model has to change so that the hot query does less work. You can only see that if you start from the query and its rate.

This matters even more for key-value and wide-column stores, which support efficient lookups only by key: if a query was not designed into the keys, it may be impossible to serve without a full scan.

### The procedure

1. **List the critical access patterns** from the core use cases, with their peak rates (from the estimate) and latency targets (from the requirements). Three to six patterns is typical.
2. **For each, write the key it is looked up by and the order it is returned in.** "Feed: by `user_id`, newest first, 20 at a time."
3. **Design tables, partition keys, sort keys and indexes** so the highest-rate patterns are single-partition range reads or key lookups.
4. **Check the write side.** Every index and every denormalised copy costs work on write. Compute the write amplification for the hottest write.
5. **Check skew.** Find the largest key (the celebrity, the biggest tenant, the viral post) and make sure no single partition receives more than one machine can handle.

For the photo service:

| Access pattern | Rate (peak) | Target | Lookup by | Order |
|---|---|---|---|---|
| Read home feed | ~35,000/s | p99 < 300 ms | `user_id` | Newest first, 20 per page |
| Read a user's own posts (profile) | ~5,000/s (assumed) | p99 < 300 ms | `author_id` | Newest first |
| Read a post by id | Follows from both above | p99 < 50 ms | `post_id` | — |
| Publish a post | ~174/s | p99 < 1 s | — | — |
| Follow / unfollow | ~500/s (assumed) | p99 < 500 ms | (`follower_id`, `followee_id`) | — |
| List who a user follows | Used by feed building | — | `follower_id` | — |

### Comparing schemas by rows touched

The script builds a small deterministic social graph — 10,000 users, each following about 200 others, plus one "celebrity" that everyone follows — and 100,000 posts. It then counts the rows touched to answer "newest 20 posts from people I follow" under three schemas, and the rows written per post for the precomputed option.

```js title="access-patterns.js"
// The same "home feed" query against three schemas. We count rows touched per read
// and rows written per post, because those are what the access pattern costs.
let seed = 7;
function rand() { // mulberry32: small, seeded, so every run builds the same graph
  seed = (seed + 0x6d2b79f5) | 0;
  let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
  t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
  return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
}

const USERS = 10000, FOLLOWS = 200, POSTS_PER_USER = 10, PAGE = 20;
const followees = new Map(); // user -> set of authors they follow
const followers = new Map(); // author -> list of their followers
for (let u = 0; u < USERS; u++) followers.set(u, []);
for (let u = 1; u < USERS; u++) {
  const set = new Set([0]); // user 0 is a celebrity everyone follows
  while (set.size < FOLLOWS) set.add(1 + Math.floor(rand() * (USERS - 1)));
  set.delete(u);
  followees.set(u, set);
  for (const a of set) followers.get(a).push(u);
}
const posts = [];
let ts = 0;
for (let round = 0; round < POSTS_PER_USER; round++) {
  for (let a = 0; a < USERS; a++) posts.push({ author: a, ts: ts++ });
}

// (a) posts table, no useful index: scan every post, keep followees' ones.
const reader = 42;
const scanned = posts.filter((p) => followees.get(reader).has(p.author)).length;
console.log(`(a) full scan:          ${posts.length} rows read (${scanned} matched)`);

// (b) index on (author, ts): one seek per followee, then a merge that pulls rows
// lazily: the head row of every followee, plus PAGE - 1 more to fill the page.
const seeks = followees.get(reader).size;
console.log(`(b) index per followee: ${seeks} index seeks,` +
  ` ${seeks + PAGE - 1} rows read`);

// (c) precomputed feed table keyed by reader: one range read of PAGE rows.
console.log(`(c) feed table:         1 seek, ${PAGE} rows read`);

// The price of (c) is paid at write time: one row per follower.
const normal = followers.get(1234).length;
const celebrity = followers.get(0).length;
console.log(`\nwrite cost of (c): typical post -> ${normal} feed rows,` +
  ` celebrity post -> ${celebrity} feed rows`);
```

```output
(a) full scan:          100000 rows read (2000 matched)
(b) index per followee: 200 index seeks, 219 rows read
(c) feed table:         1 seek, 20 rows read

write cost of (c): typical post -> 187 feed rows, celebrity post -> 9999 feed rows
```

Read the three read costs as the story of designing from access patterns:

- **(a) No index.** The database reads all 100,000 posts to find the 2,000 by followees, then sorts. The cost grows with the whole table. This is the schema you get by modelling entities and forgetting the query.
- **(b) Index on (`author_id`, `created_at`).** Each followee's posts are sorted together, so the query seeks once per followee and merges the newest heads: 200 seeks and about 219 rows. Much better — and this is the **fan-out-on-read** (pull) model. Its cost grows with the number of people followed, and at 35,000 feed loads a second it means about 7 million index seeks a second across the posts table, which would need to be partitioned by author.
- **(c) Precomputed feed table keyed by `user_id`.** One seek, 20 rows. This is the **fan-out-on-write** (push) model: the work moves to the write side, where each post is copied into every follower's feed.

The last line shows that moved cost. A typical post writes 187 feed rows; the celebrity's post writes 9,999 — every user in this toy graph. Scale that to a real celebrity with 50 million followers and one post becomes 50 million writes, which is why the estimate earlier concluded "hybrid". The schema that follows:

```sql title="photo service schema (relational part, illustrative)"
CREATE TABLE users (
  user_id     BIGINT PRIMARY KEY,          -- time-ordered 64-bit id
  username    TEXT UNIQUE NOT NULL,
  is_celebrity BOOLEAN NOT NULL DEFAULT false  -- follower count above a threshold
);
CREATE TABLE posts (
  post_id     BIGINT PRIMARY KEY,
  author_id   BIGINT NOT NULL REFERENCES users,
  photo_key   TEXT NOT NULL,                -- object-storage key, not the bytes
  caption     TEXT,
  created_at  TIMESTAMPTZ NOT NULL
);
CREATE INDEX posts_by_author ON posts (author_id, created_at DESC, post_id DESC);
CREATE TABLE follows (
  follower_id BIGINT NOT NULL,
  followee_id BIGINT NOT NULL,
  created_at  TIMESTAMPTZ NOT NULL,
  PRIMARY KEY (follower_id, followee_id)
);
CREATE INDEX follows_by_followee ON follows (followee_id, follower_id);
```

```text
feed (wide-column or key-value store, not SQL):
  partition key: user_id      sort key: (created_at DESC, post_id DESC)
  value: post_id, author_id   (keep only the newest ~500 entries per user)
```

This schema was not run against a database; it is shown as an illustration of the keys. Each part traces to an access pattern. `posts_by_author` serves the profile grid and the pull side of the hybrid feed. `follows` has a primary key leading with `follower_id` (whom do I follow? — used to merge celebrity posts at read time) and a second index leading with `followee_id` (who follows this author? — used when fanning out a new post). The feed table is partitioned by the reader, sorted newest first, and capped, which is what keeps it at about 80 GB in the cache estimate. `is_celebrity` lets the fan-out worker skip pushing for authors with huge follower counts; their posts are merged in at read time instead.

```mermaid title="Hybrid feed: push for ordinary authors, pull for celebrities"
flowchart LR
  P["New post"] --> W{"Author is celebrity?"}
  W -->|"no"| F["Fan-out worker: insert into each follower's feed"]
  W -->|"yes"| S["Store in posts only"]
  F --> FT[("Feed table by user_id")]
  R["Feed read"] --> FT
  R --> C["Fetch recent posts of followed celebrities"]
  C --> PB[("posts_by_author index")]
  FT --> M["Merge, sort, return 20"]
  C --> M
```

What to notice: the read path does one precomputed lookup plus a few celebrity lookups (a typical user follows a handful of celebrities, not 200), and the write path never touches millions of rows. [[d10-feed-fanout-write-read]] and [[d10-feed-celebrity]] develop this design fully.

### Write amplification and skew checks

Step 4 and step 5 of the procedure are where many candidate schemas fail. **Write amplification** is the number of physical writes a single logical write causes: the post row, each secondary index entry, each denormalised copy, each replica. For the photo service, one post costs one row, one index entry, and about 200 feed rows on average — roughly 200× amplification — which is affordable at 174 posts a second (about 35,000 feed inserts a second) only because the estimate checked it.

**Skew** is the other check: the largest key must fit on one partition. Celebrities are skew on the write side (fan-out) and on the read side (everyone reads their posts, so their rows are hot); the fix is to stop pushing their posts and to cache them heavily. [[d4-hot-partitions]] and [[d5-hot-partitions]] cover the general techniques.

> [!TIP] Write the access patterns on the board before the tables
> A three-line list — "feed by user newest-first 35k/s; post by id; follow by (follower, followee)" — makes every key choice that follows obviously justified, and interviewers often say that is the single clearest signal of data-modelling skill.

```quiz
Q: In a pull (fan-out-on-read) feed, a user follows 1,000 accounts. Roughly how many index seeks does one feed page cost, and what is the main alternative?
- [ ] 1 seek; there is no better alternative
- [ ] 20 seeks, one per returned item; caching is the alternative
- [x] About 1,000 seeks, one per followed account; the alternative is precomputing feeds on write (push), with celebrities pulled at read time
- [ ] 1,000,000 seeks; sharding the posts table is the alternative
> With an index on (author, time), a pull feed must look at the newest posts of every followed account, so the cost is about one seek per followee — 1,000 here — before merging. Pushing posts into a per-user feed table at write time makes the read a single seek, at the cost of one write per follower, which is why very-high-follower accounts are pulled instead. Sharding spreads the seeks across machines but does not reduce their number.
```

## Worked example: from requirements to API and schema in eleven minutes

Here is how the three artefacts appear in a 45-minute interview for the photo service, starting right after requirements (about minute 9).

**Minutes 9–12: estimate.** The candidate writes the assumptions line — 50M DAU, 0.1 uploads and 20 feed loads per user per day, peak ×3, 2.5 MB per photo, 200 average followers, largest account 50M — and the nine-line column from the estimate section, then says: "Reads are 200 times writes; images are petabytes and terabits, so object storage and a CDN; the feed must be hybrid because of celebrities. Metadata fits one relational database for now."

**Minutes 12–15: API.** Six endpoints, written as above, with three remarks: upload goes direct to object storage via a signed URL; `POST /v1/posts` carries an `Idempotency-Key`; lists use cursors. One line for errors: "a standard error body with a code, a retryable flag and a request id; 429 with `Retry-After`".

**Minutes 15–20: data model.** The access-pattern list first, then the tables and the feed store, each key justified by a pattern. The candidate names the hybrid fan-out and points to the celebrity number from the estimate.

At minute 20, the board has a set of numbers, a contract and a schema that are consistent with each other, and the high-level design follows almost mechanically: clients → CDN for images; API gateway → app services; posts and follows in a relational database with replicas; object storage for photos; a fan-out worker reading a queue of new posts; a feed store and feed cache. [[d9-hla]] takes it from there.

## Failure walkthroughs

### What happens when the idempotency store is unavailable

1. A client publishes a post. The service tries to record the idempotency key and cannot reach the store holding keys.
2. If the service proceeds without the key, the post is created but a retry will create a duplicate — idempotency is silently lost exactly when the system is unhealthy, which is when retries are most common.
3. If the service refuses the request with 503 and `Retry-After`, the user sees an error but nothing is duplicated.

The safer design keeps the key in the **same database and transaction** as the post, so there is no separate store to fail: either both are written or neither is. If keys must live elsewhere (for example a shared cache), the rule should be "fail closed" for operations where duplicates are harmful (payments, orders) and possibly "fail open" for harmless ones (a duplicate like is easy to deduplicate later). Saying which, per endpoint, is part of the error contract.

### What happens when the feed cache cluster is lost

1. The feed cache (80 GB across a few nodes) goes down. Feed reads fall through to the feed table in the wide-column store.
2. If the feed store was sized only for cache misses, the sudden 35,000 reads a second can overload it, and p99 latency rises past the 300 ms target.
3. Mitigations: size the feed store to survive full read load (it is a simple key lookup, which wide-column stores handle well); replicate the cache across zones so one node's loss loses only a slice; serve a degraded feed (the first page only, or posts from the most-followed accounts) if the store is struggling; and warm a replacement cache gradually.

The estimate made this walkthrough possible: knowing the cache holds 80 GB and fronts 35,000 reads a second is what tells you the blast radius.

### What happens during a retry storm

1. The posts database slows down during a spike; `POST /v1/posts` starts taking 5 seconds.
2. Mobile clients time out after 3 seconds and retry. Each retry is a new request, so load on the slow database rises, which makes it slower still.
3. With an error contract that returns 503 with `Retry-After`, clients using exponential backoff with jitter, and idempotency keys on every post, the retries spread out and never duplicate. Without those, the storm can turn a slowdown into an outage and leave users with duplicate posts when it clears. [[d7-cascading-failures]] covers the general pattern.

## In real systems

- **Capacity models in production** start from the same arithmetic but are refreshed from measured traffic; launch reviews compare forecasts with dashboards and adjust headroom ([[d8-capacity-model]]).
- **Public APIs** from large payment and cloud providers use idempotency keys on non-idempotent writes, cursor-based pagination on lists, and structured error bodies with machine-readable codes — the three patterns in this lesson are industry practice, not interview inventions.
- **API contracts** are commonly written in OpenAPI (for REST) or Protocol Buffers (for gRPC) and checked in CI, so that a breaking change is caught before deployment ([[d6-schema-contracts]], [[d6-contract-testing]]).
- **Access-pattern-first modelling** is the standard way to design for DynamoDB-style and Cassandra-style stores, whose documentation explicitly recommends listing queries before tables. Relational systems benefit too, mainly in index design.
- **Feeds at large social networks** use mixtures of push and pull, with thresholds and special handling for very large accounts; the precise designs are proprietary and change over time, so present the hybrid as a pattern, not as any specific company's architecture.

## Trade-offs and alternatives

| Feed model | Read latency | Consistency / freshness | Cost | Complexity | Failure behaviour | Choose this when… |
|---|---|---|---|---|---|---|
| Pull (fan-out on read) | Higher; one seek per followee | Always current | Low storage, high read compute | Low | Slow reads under load; no backlog | Few reads per write, or small follow counts |
| Push (fan-out on write) | Lowest; one range read | Slight delay while fan-out runs | High write volume and storage | Medium | Fan-out backlog delays posts; celebrity posts explode | Read-heavy, bounded follower counts |
| Hybrid | Low; one read plus a few celebrity lookups | Near-current | Moderate | Highest | Two paths to monitor; threshold tuning | Read-heavy with a skewed follower distribution (most social products) |

| Idempotency approach | Latency | Consistency | Cost | Complexity | Failure behaviour |
|---|---|---|---|---|---|
| Natural idempotency (`PUT`, set-to-value) | None added | Exact | None | Lowest | Retries always safe |
| Idempotency key in the same DB transaction | One extra row write | Exact, atomic with the effect | Small storage for retention window | Medium | Fails with the DB, never inconsistent |
| Idempotency key in a separate cache | Small | Can disagree with the DB on crashes | Cache capacity | Medium | Must choose fail-open or fail-closed |
| Deduplicate later (by content or event id) | None at write time | Duplicates visible until cleaned | Background job | Medium | Good for analytics, poor for money |

## Common mistakes

- **Estimating everything.** Server counts, bandwidth and storage for a problem where only the read rate matters. Ask "would a 10× different number change my design?" before computing it.
- **Numbers without conclusions.** Every estimate should end with an arrow to a decision.
- **Sizing a cache from total storage.** Size it from the hot working set — recent and popular items — not from a year of data.
- **Mixing bits and bytes.** Bandwidth is usually in bits per second; a factor of 8 error is easy to make and easy to avoid by writing units.
- **Twenty endpoints.** List the core ones; spend the time on idempotency, pagination and errors.
- **Non-idempotent writes with client retries.** Any `POST` that clients retry needs an idempotency key stored atomically with the effect.
- **Offset pagination on feeds.** Deep pages are slow and live data causes duplicates and gaps. Use cursors with a unique tie-breaker.
- **200 OK with an error body.** Use status codes properly, plus a consistent error shape with a retryable hint.
- **Tables before queries.** A normalised schema that the hot query cannot use is the most common data-model failure. List access patterns first.
- **Low-cardinality or skewed partition keys.** Country, city or status as partition keys overload a few partitions; the biggest key decides whether a design works.
- **Storing blobs in database rows.** Keep images and videos in object storage; store the key and metadata in the database.
- **Denormalising without saying how copies stay in sync.** Name the mechanism and the staleness you accept.

## Interview perspective

**"Estimate the scale of this system."** Write assumptions in one line, compute five to eight numbers, and attach a decision to each. Do not spend more than five minutes. If you are unsure of a threshold, state it as an assumption.

**"Why do you need a CDN / cache / sharding?"** Point at the number: "1.1 terabits a second of image egress at peak", "35,000 feed reads a second", "a single celebrity post is 50 million feed rows".

**"Design the API."** Endpoints for core use cases only; method and path; key inputs and outputs. Then volunteer the three details: idempotency on retried writes, cursor pagination on lists, the error contract. Mention auth and versioning in one line each.

**"What if the client retries?" / "What if the same request arrives twice at once?"** Idempotency key, stored in the same transaction as the effect, unique constraint, 409 for in-flight duplicates, 422 for key reuse with a different body, retention window.

**"Offset or cursor?"** Cursor for feeds and large changing lists, because of constant-time deep pages and stability under inserts; offset only where "jump to page N" matters and data rarely changes.

**"Walk me through the schema."** Start with the access-pattern list and rates, then tables with primary, partition and sort keys, then indexes, then where you denormalised and why, then the skew check.

**Follow-ups to expect:** "What happens when a celebrity posts?" (hybrid fan-out). "How do you change a username shown in a million feed entries?" (store only ids in the feed and look up names at read time, or update asynchronously and accept staleness). "How would the schema change at 10× scale?" (partition posts by author, follows by follower; the feed store already scales by user).

> [!INTERVIEW] What separates strong answers
> In weak answers the estimate, the API and the schema sit side by side without connecting. In strong ones they form a chain: the estimate finds the celebrity problem, the data model resolves it with a hybrid feed, and the API's cursor pagination works because the feed table is sorted by time with an id tie-breaker.

```quiz
Q: A notes app has 2 million DAU. Each user creates 3 notes a day; each note averages 5 KB including indexes. Roughly how much new note data per year should you plan for, and what does it imply?
- [ ] About 11 GB a year; it fits in memory
- [x] About 11 TB a year; a single relational database works for the first year or two, with a partitioning plan for later
- [ ] About 11 PB a year; it needs object storage
- [ ] About 110 TB a year; it needs sharding from day one
> 2M × 3 = 6 million notes a day; × 5 KB = 30 GB a day; × 365 ≈ 11 TB a year. That is large but within what one well-provisioned relational database (plus replicas) handles for a while, so start simple and plan partitioning by user id. 11 GB drops a factor of 1,000; petabytes adds one.
```

## Practice

### Easy: decide what to estimate

For each prompt, name the two numbers you would estimate first and the decision each one drives: (a) a URL shortener; (b) a video-streaming service; (c) a chat app with group conversations.

> [!HINT] Approach
> Ask which number, if ten times larger, would change the design most for each product.

**Solution.** (a) Redirect read rate (drives caching and whether a single database suffices) and read/write ratio (confirms a read-optimised design); storage is small and rarely decisive. (b) Peak egress bandwidth (drives the CDN and encoding ladder) and stored bytes per year for all renditions (drives storage tiers and cost). (c) Peak messages per second times average group size, i.e. deliveries per second (drives the fan-out and gateway design), and concurrent connections (drives the number of WebSocket gateway nodes).

### Medium: design an API with safe retries and pagination

Design the API for a "saved items" feature in a shopping app: users can save a product, unsave it, and list their saved items newest first. Mobile clients retry on timeout. Give the endpoints, say which are naturally idempotent, how the list is paginated, and the error body for a request to save a product that does not exist.

> [!HINT] Approach
> Saving can be modelled as a `PUT` on a sub-resource, which removes the need for an idempotency key. The list needs a cursor with a tie-breaker.

**Solution.** `PUT /v1/me/saved-items/{productId}` → 204 (idempotent: saving twice leaves one saved item; store with primary key `(user_id, product_id)` and an upsert that keeps the original `saved_at`). `DELETE /v1/me/saved-items/{productId}` → 204 (idempotent; deleting an unsaved item still returns 204, or 404 if you prefer strictness — pick one and document it). `GET /v1/me/saved-items?cursor=&limit=20` → 200 `{items: [{productId, savedAt}], nextCursor}`, ordered by `(saved_at DESC, product_id DESC)`, cursor encoding the last item's pair, backed by an index on `(user_id, saved_at DESC, product_id DESC)`. Non-existent product: HTTP 404 with `{"error": {"code": "PRODUCT_NOT_FOUND", "message": "Product 123 does not exist", "retryable": false, "requestId": "..."}}` — clients must not retry it. No idempotency keys are needed because every write is naturally idempotent.

### Hard: model data for a group chat from its access patterns

Design the data model for group chat with these access patterns: (1) load the newest 50 messages of a conversation, then page backwards; (2) list a user's conversations ordered by most recent activity; (3) send a message (peak 50,000 messages a second, average group size 6, largest group 100,000 members); (4) show unread counts per conversation. Give tables or partitions with keys, explain write amplification for sending a message, and handle the largest group.

> [!HINT] Approach
> Messages partition naturally by conversation. The conversation list is per user and changes on every message, which is the expensive part. Very large groups need a different strategy for that list and for unread counts.

**Solution.** *Messages:* wide-column table partitioned by `conversation_id`, sorted by `(message_id DESC)` with time-ordered ids; access pattern 1 is a single-partition range read with a cursor on `message_id`. Very active conversations can be bucketed by time (`conversation_id`, `month`) so one partition does not grow forever. *Membership:* `members(conversation_id, user_id)` and its inverse `user_conversations(user_id, conversation_id)`. *Conversation list (pattern 2):* `inbox(user_id, last_activity DESC, conversation_id)` — but updating it for every member on every message means a write amplification of about 6 inbox updates per message on average (300,000 writes a second at peak), and 100,000 for the largest group. *Unread counts (pattern 4):* store per member a `last_read_message_id`; the unread count is computed as messages newer than that (capped display such as "99+"), rather than incrementing a counter for every member on every message. *Large groups:* above a threshold (say 1,000 members), do not update each member's inbox entry on every message; instead clients fetch the large group's latest activity at read time (pull) and merge it into the inbox list, mirroring the celebrity strategy in feeds, and deliver real-time messages only to members currently connected. State the trade-off: inbox ordering for large groups is computed at read time and can be slightly stale.

## Quick revision {#quick-revision}

- After requirements: estimate (3–5 min), API (3–5 min), data model (4–6 min). Each must feed a decision.
- Estimation method: assumptions in one line → rates (÷ ~86,400, × peak) → sizes (× 365) → a conclusion per number. 1M/day ≈ 12/s; 1B/day ≈ 12k/s.
- Estimate only what changes the design: ask "would 10× different change what I draw?". Compare each number with a stated threshold.
- Photo example: 174 writes/s, 35k feed reads/s (200:1), 4.6 PB/yr photos → object storage, 1.1 Tbit/s egress → CDN, 50M-row celebrity post → hybrid feed, 80 GB feed cache.
- Size caches from the hot working set, not total storage. Bandwidth in bits; storage in bytes.
- API: 4–8 endpoints for core use cases; nouns + methods; correct status codes; bearer-token auth; `/v1/`; opaque, ideally time-ordered ids; 202 + job resource for long work; uploads direct to object storage via signed URLs.
- Idempotent by nature: `GET`, `PUT`, `DELETE`. `POST` needs an `Idempotency-Key`, stored atomically with the effect, unique; replay on repeat; 422 on reuse with a different body; 409 while in flight; retain ~1 day or more.
- Cursor pagination: encode the last item's (sort value, id); constant-time pages; stable under inserts and deletes. Offset: simple, slow when deep, duplicates and gaps under writes.
- Error contract: correct status, stable code, message, retryable hint / `Retry-After`, request id. Retry only retryable errors, with backoff and jitter, and only idempotent requests.
- Data model: entities → store per entity → primary, partition and sort keys → indexes → denormalise on purpose with a sync mechanism.
- Partition key = leading key of the hottest query, high-cardinality, evenly loaded. Monotonic keys hurt range partitioning, not hash partitioning.
- Schema from access patterns: list queries with rates first; make the hottest a single-partition read; check write amplification and the largest key.
- Feed: pull = one seek per followee; push = one seek per read but one write per follower; hybrid pulls celebrities.

## Key takeaways {#key-takeaways}

- Estimates, APIs and data models are only valuable when they drive decisions; each number should end in a conclusion and each table should exist for a query.
- Estimate the few numbers that could flip a design choice, state assumptions as round numbers, and compare each result with a threshold.
- Keep the API small and focused on core use cases, and show judgement in the details that fail at scale: idempotent writes, cursor pagination and a consistent, retry-aware error contract.
- Idempotency keys must be stored atomically with the side effect, and retries must be bounded and spread out, or the system creates duplicates and storms exactly when it is weakest.
- Start the data model from access patterns with their rates, choose partition keys that match the hottest query and spread load evenly, and denormalise deliberately with a stated way of keeping copies in sync.
- Skew — one celebrity, one giant tenant, one viral item — decides whether a data model works; always check the largest key, not just the average.
