---
summary: A URL shortener turns a long link into a short code and sends anyone who opens the code to the original address. It looks trivial, but at billions of redirects a day it becomes a compact lesson in key generation, read-heavy caching, HTTP redirect semantics, asynchronous analytics and abuse prevention. This lesson designs one end to end, with estimates, a data model, a diagram, deep dives on the three hardest parts and a 45-minute interview walkthrough.
difficulty: intermediate
minutes: 110
objectives:
  - Gather functional and non-functional requirements for a URL shortener and turn them into QPS, storage, bandwidth and cache estimates
  - Design an API, data model and high-level architecture that separate the hot redirect path from link creation and analytics
  - Compare random codes, range-allocated counters and URL hashing for short-code generation, and size the base-62 keyspace
  - Design the redirect path with the right HTTP status, a sized cache, hot-key protection and request coalescing
  - Handle expiry, click analytics and abuse (malware links, enumeration, spam creation) without slowing redirects
  - Present the whole design in a 45-minute interview, choosing the deep dives that matter
---

## Introduction

A **URL shortener** takes a long web address such as `https://shop.example/products/2026/winter/coats?ref=newsletter&utm_campaign=dec` and gives back a short one such as `https://sho.rt/x7Kp2Qa`. When anyone opens the short address, the service looks up the code `x7Kp2Qa`, finds the long address, and tells the browser to go there. Services like this are used for links in text messages and printed material, for tracking how often a campaign link is clicked, and for making links readable.

An analogy: a short link is like a coat-check ticket. You hand over something bulky (the long URL) and get a small numbered ticket (the code). Anyone holding the ticket can come back and the attendant fetches the coat. The attendant's job has three properties that also define this system: handing out tickets must never give two people the same number; fetching must be fast because there is a queue; and fetching happens far more often than checking in, because one link may be clicked millions of times. The analogy breaks in one place: a coat is returned once, while a link can be "fetched" by any number of people at once, which is why caching matters so much here.

The problem is a classic first design interview question because it is small enough to finish in 45 minutes and still touches most building blocks: key generation, a key-value access pattern, caching for a read-heavy workload, HTTP semantics, asynchronous processing for analytics, and security against abuse. Getting the details right is what separates a strong answer from a box diagram.

## Before you start

- **Estimation**: converting daily volumes to requests per second and storage. See [[d8-estimation-method]] and [[d8-qps]].
- **Caching**: cache-aside reads, eviction and hit ratios. See [[d5-caching]], [[d5-cache-aside-read-through]] and [[d5-eviction-policies]].
- **Cache stampedes and hot keys**: what happens when a popular entry expires. See [[d5-cache-stampede]] and [[d5-hot-partitions]].
- **Unique ID generation**: counters, random IDs and Snowflake-style IDs. See [[d10-unique-id]].
- **Sharding and replication** at the level of [[d5-sharding]] and [[d5-read-replicas]].
- **Queues and logs** for moving work off the request path. See [[d5-queues]] and [[d5-event-streaming]].

## Requirements

### Functional requirements

Start the interview by agreeing on what the system does. A reasonable scope:

1. **Create a short link.** A user submits a long URL and receives a short URL. Optionally they choose a **custom alias** (`sho.rt/winter-sale`) and an **expiry time**.
2. **Redirect.** Opening a short URL sends the browser to the long URL.
3. **Analytics.** The link's owner can see click counts over time, and rough breakdowns by country, referrer and device.
4. **Manage links.** The owner can disable or delete a link.

Out of scope unless the interviewer asks: editing a link's destination after creation, user account management, custom domains per customer, link previews, QR codes. Saying what is out of scope is part of the answer; it keeps the 45 minutes for the hard parts.

### Non-functional requirements

These are what make the design interesting:

- **Low redirect latency.** The redirect is in the critical path of a user opening a link. A target of p99 under about 20 ms inside the data centre (network time to the user is extra) is reasonable.
- **High availability for redirects.** A dead redirect service breaks every printed flyer and every message that contains a link. Creation can tolerate brief outages better than redirection can.
- **Durability.** A mapping, once created, must never be lost or changed to point elsewhere.
- **Unpredictable codes.** It should not be possible to list all links by counting through codes, because some links are meant to be shared privately.
- **Read-heavy scale.** Far more redirects than creates (estimated below).
- **Analytics may lag.** Counts that are a minute behind are fine; slowing redirects to count clicks is not.

## Scale estimates

Assume a large public service: **100 million new links a month** and **1 billion redirects a day**, with traffic peaking at about five times the daily average once busy hours and viral links are included. Every assumption is in the program below so you can change it.

```js title="shortener-estimate.js"
// Back-of-the-envelope numbers for the URL shortener. Change any assumption.
const A = {
  createsPerMonth: 100e6,
  redirectsPerDay: 1e9,
  peakFactor: 5,             // busy hour vs daily average, plus viral headroom
  bytesPerLinkRow: 500,      // ~150 B of data + indexes, row overhead, free space
  years: 5,
  redirectResponseBytes: 500, // status line + headers; a 302 has no real body
  hotLinksPerDay: 20e6,      // distinct codes clicked in a day (assumed)
  cacheFraction: 0.2,        // cache the hottest 20% of those
  bytesPerCacheEntry: 250,   // key + URL + per-entry overhead (approximate)
};
const SEC_PER_DAY = 86_400, SEC_PER_MONTH = 30 * SEC_PER_DAY;
const fmt = (n) => n.toLocaleString('en-US', { maximumFractionDigits: 0 });

const createAvg = A.createsPerMonth / SEC_PER_MONTH;
const redirectAvg = A.redirectsPerDay / SEC_PER_DAY;
console.log(`creates:   avg ${fmt(createAvg)}/s, peak ${fmt(createAvg * A.peakFactor)}/s`);
console.log(`redirects: avg ${fmt(redirectAvg)}/s, peak ${fmt(redirectAvg * A.peakFactor)}/s`);
console.log(`read:write ratio ${fmt(redirectAvg / createAvg)}:1`);

const links = A.createsPerMonth * 12 * A.years;
console.log(`links after ${A.years} years: ${fmt(links / 1e9)} billion, ` +
  `storage ${fmt(links * A.bytesPerLinkRow / 1e12)} TB (before replication)`);

const egress = redirectAvg * A.peakFactor * A.redirectResponseBytes;
console.log(`peak redirect egress: ${fmt(egress / 1e6)} MB/s = ${fmt(egress * 8 / 1e6)} Mbit/s`);

const cacheBytes = A.hotLinksPerDay * A.cacheFraction * A.bytesPerCacheEntry;
console.log(`cache for hottest ${fmt(A.hotLinksPerDay * A.cacheFraction)} links: ` +
  `${(cacheBytes / 1e9).toFixed(1)} GB`);
```

```output
creates:   avg 39/s, peak 193/s
redirects: avg 11,574/s, peak 57,870/s
read:write ratio 300:1
links after 5 years: 6 billion, storage 3 TB (before replication)
peak redirect egress: 29 MB/s = 231 Mbit/s
cache for hottest 4,000,000 links: 1.0 GB
```

What each number decides:

- **About 200 creates per second at peak** is light; one relational database primary handles it. Code generation does not need heavy machinery.
- **About 60,000 redirects per second at peak** is too much for one database to serve comfortably, and the **300:1 read-to-write ratio** says the design is dominated by the read path. A cache is the first thing to add.
- **6 billion links and about 3 TB after five years** (about 9 TB with three replicas) fits on a handful of database nodes, or one large node with careful management. It is big enough that sharding should be planned, not necessarily done on day one.
- **Peak egress of about 230 Mbit/s** is small because a redirect has no real body; bandwidth is not a concern.
- **About 1 GB of cache** holds the hottest 4 million links. Even with replication and generous overhead, this is a small cache cluster. The cache deep dive below checks the hit ratio this buys.

> [!NOTE] Correcting a common inconsistency
> Many write-ups say "10:1 reads to writes" and also "1 billion redirects a day" with 100 million new links a month. Those cannot both be true: 1 billion a day is 30 billion a month, a ratio of 300:1. State your assumptions and check that they agree; interviewers notice.

## API

Three endpoints for users and one for redirects. The redirect lives at the root of the short domain so the URL stays short; the management API is versioned under `/v1`.

```http title="api.http"
POST /v1/links
Idempotency-Key: 6f1c2a9e-...            # retried requests return the same link
{ "long_url": "https://shop.example/...", "custom_alias": "winter-sale",
  "expires_at": "2027-01-31T00:00:00Z" }
-> 201 Created
{ "code": "winter-sale", "short_url": "https://sho.rt/winter-sale",
  "expires_at": "2027-01-31T00:00:00Z" }

GET /{code}
-> 302 Found              Location: https://shop.example/...
-> 404 Not Found          (never existed)
-> 410 Gone               (expired or disabled)

GET /v1/links/{code}/stats?from=2026-12-01&to=2026-12-18&granularity=day
-> 200 { "total": 48211, "series": [...], "top_countries": [...] }

DELETE /v1/links/{code}
-> 204 No Content         (soft delete: the code is never reused)
```

Design notes worth saying aloud: creation takes an **idempotency key** so a client that times out and retries does not create two links (see [[d6-idempotency]]); custom alias conflicts return `409 Conflict`; the redirect returns `410 Gone` for expired links so clients and crawlers learn the link is permanently dead; and deletion is a soft delete, because reusing a deleted code would send old printed links to a new, unrelated destination.

## Data model

The core access pattern is a single lookup by code, so the main table is keyed by code:

```sql title="schema.sql"
-- Unrun fragment: shown for PostgreSQL 16; no database was available here.
CREATE TABLE links (
  code        VARCHAR(16)  PRIMARY KEY,   -- generated code or custom alias
  long_url    TEXT         NOT NULL,
  owner_id    BIGINT,                     -- NULL for anonymous links
  created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
  expires_at  TIMESTAMPTZ,                -- NULL = never
  status      SMALLINT     NOT NULL DEFAULT 0   -- 0 active, 1 disabled, 2 deleted
);
CREATE INDEX links_owner ON links (owner_id, created_at DESC);  -- "my links" page

-- Pre-aggregated analytics, written by the stream processor, not the redirect path.
CREATE TABLE link_clicks_daily (
  code    VARCHAR(16) NOT NULL,
  day     DATE        NOT NULL,
  clicks  BIGINT      NOT NULL,
  PRIMARY KEY (code, day)
);
```

Three decisions are embedded here:

1. **Custom aliases share the code namespace.** An alias is a code chosen by the user rather than generated. Keeping both in one primary-key column means one uniqueness constraint protects both, and one lookup serves both. (A separate alias table pointing at a generated code adds a second lookup to every alias redirect for no benefit.)
2. **Raw clicks are not stored in this database.** At a billion clicks a day, one row per click would dwarf the link data within a week. Raw click events go to a log and then to cheap storage; only aggregates come back here.
3. **The database could be relational or a key-value store.** Lookups are by primary key, there are no joins on the hot path, and the data is a few terabytes. A sharded relational database (PostgreSQL, MySQL) and a managed key-value or wide-column store (DynamoDB, Cassandra) both fit. Relational wins on familiarity, the owner-index query, and transactional uniqueness; key-value stores win on built-in partitioning and multi-region replication. See [[d5-sql-vs-nosql]]. Either way, the shard key is the code, which spreads load evenly because codes are random.

## High-level design

```mermaid title="URL shortener: create, redirect and analytics paths"
flowchart LR
  U["Browser"] --> CDN["CDN / edge"]
  CDN --> LB["Load balancer"]
  LB --> R["Redirect service"]
  LB --> W["Link API (create, stats)"]
  R --> C[("Cache cluster")]
  R --> DB[("Links DB, sharded by code")]
  W --> DB
  W --> S["URL safety check"]
  R -->|"click event"| K["Event log"]
  K --> A["Stream aggregator"]
  A --> AN[("Analytics store")]
  W --> AN
```

What to notice: the **redirect service** and the **link API** are separate services even though they share the database. The redirect path is the one that must be fast and always up; it does exactly one thing (look up a code, return a redirect, emit an event) and scales on its own. The create path does the slow, careful work (validation, safety checks, uniqueness) without competing with redirects for resources. Analytics flows *out* of the redirect path as events and never blocks it.

**Create flow:** the link API validates the URL (scheme is `http` or `https`, length limit, not pointing at the shortener itself), checks it against URL reputation lists, generates a code (or checks the custom alias), inserts the row with a uniqueness constraint, and returns the short URL.

**Redirect flow:** the redirect service reads the code from the cache; on a miss it reads the database and fills the cache; it checks status and expiry; it returns `302` with a `Location` header; and it appends a click event to a local buffer that is shipped to the event log in batches.

**Analytics flow:** a stream processor consumes click events, filters obvious bots, and updates per-link counters by minute and day in the analytics store, which the stats API reads.

Each component exists because of a requirement: the cache because of the 300:1 read ratio and the latency target; the separate redirect service because of the availability target; the event log because analytics may lag but redirects may not; the safety check because of abuse.

## ID generation and base 62 {#d10-url-id-generation}

Every new link needs a **short code**: a string that is unique across all links ever created, as short as possible, and hard to guess. This section compares the ways to produce one, and shows the encoding that turns a number into a short string.

### Base 62: numbers as short strings

A URL path can safely contain the digits `0-9`, the letters `a-z` and `A-Z`, and a few symbols. Using the 62 letters and digits as "digits" of a number system gives **base 62**: each character carries one of 62 values, so a 7-character code can represent 62^7, about 3.5 trillion, distinct values. Encoding works like writing a number in any base: repeatedly take the remainder when dividing by 62 to get the last digit, then divide.

```js title="base62.js"
// Base62: digits, then lowercase, then uppercase.
const ALPHABET =
  '0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ';

function encode(n) {
  if (n === 0n) return ALPHABET[0];
  let out = '';
  while (n > 0n) {
    out = ALPHABET[Number(n % 62n)] + out;
    n /= 62n;
  }
  return out;
}

function decode(code) {
  let n = 0n;
  for (const ch of code) {
    const digit = ALPHABET.indexOf(ch);
    if (digit < 0) throw new Error(`bad character ${ch}`);
    n = n * 62n + BigInt(digit);
  }
  return n;
}

for (const n of [0n, 61n, 62n, 125n, 3_844n, 1_000_000n, 56_800_235_583n]) {
  const code = encode(n);
  console.log(`${String(n).padStart(12)} -> ${code.padEnd(7)} -> ${decode(code)}`);
}

console.log('\nKeyspace by length:');
for (const len of [6, 7, 8]) {
  console.log(`  ${len} chars: ${(62 ** len).toExponential(2)} codes`);
}

const maxSnowflake = 2n ** 63n - 1n;
console.log(`\nLargest 63-bit id is ${encode(maxSnowflake).length} chars: ` +
  encode(maxSnowflake));

// Chance that one new random 7-char code hits an existing one.
const space = 62 ** 7;
for (const stored of [1e8, 1e9, 6e9, 1e11]) {
  const p = stored / space;
  console.log(`  ${stored.toExponential(0)} stored -> ` +
    `${(p * 100).toFixed(3)}% per attempt`);
}
```

```output
           0 -> 0       -> 0
          61 -> Z       -> 61
          62 -> 10      -> 62
         125 -> 21      -> 125
        3844 -> 100     -> 3844
     1000000 -> 4c92    -> 1000000
 56800235583 -> ZZZZZZ  -> 56800235583

Keyspace by length:
  6 chars: 5.68e+10 codes
  7 chars: 3.52e+12 codes
  8 chars: 2.18e+14 codes

Largest 63-bit id is 11 chars: aZl8N0y58M7
  1e+8 stored -> 0.003% per attempt
  1e+9 stored -> 0.028% per attempt
  6e+9 stored -> 0.170% per attempt
  1e+11 stored -> 2.840% per attempt
```

Read the output top to bottom. Small numbers produce short codes (`61` is the single character `Z`, `62` rolls over to `10`, exactly as 10 does in decimal). Six characters reach about 57 billion and seven reach about 3.5 trillion, which is the size that matters here: our five-year estimate is 6 billion links, so 7 characters gives a keyspace almost 600 times larger than we will ever fill. A 63-bit number (the largest non-negative `long` in Java, and the size of a Snowflake-style ID) needs 11 characters - worth knowing, because "use Snowflake IDs" produces codes noticeably longer than random 7-character ones.

The last four lines answer the collision question for random codes. If a code is chosen uniformly at random, the chance it is already taken equals the fraction of the keyspace in use. After 6 billion links, a new random code collides 0.17% of the time - roughly one create in 600 needs a second attempt. At 100 billion links it would be about 3%, which is still workable but is the signal to move to 8 characters.

The same encoding in Java, with overflow checking on decode so a malicious long code cannot silently wrap around:

```java title="Base62.java"
import java.security.SecureRandom;

public class Base62 {
    private static final String ALPHABET =
        "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";

    static String encode(long n) {
        if (n < 0) throw new IllegalArgumentException("negative id");
        if (n == 0) return "0";
        StringBuilder sb = new StringBuilder();
        while (n > 0) {
            sb.append(ALPHABET.charAt((int) (n % 62)));
            n /= 62;
        }
        return sb.reverse().toString();
    }

    static long decode(String code) {
        long n = 0;
        for (char c : code.toCharArray()) {
            int digit = ALPHABET.indexOf(c);
            if (digit < 0) throw new IllegalArgumentException("bad char " + c);
            n = Math.multiplyExact(n, 62) + digit;   // throws instead of wrapping
        }
        return n;
    }

    // Random 7-character code. SecureRandom so codes cannot be predicted.
    static String randomCode(SecureRandom rnd) {
        char[] out = new char[7];
        for (int i = 0; i < out.length; i++) out[i] = ALPHABET.charAt(rnd.nextInt(62));
        return new String(out);
    }

    public static void main(String[] args) {
        long[] ids = {0, 61, 62, 1_000_000, 3_521_614_606_207L, Long.MAX_VALUE};
        for (long id : ids) {
            String code = encode(id);
            System.out.printf("%,26d -> %-11s -> %d%n", id, code, decode(code));
        }
        String code = randomCode(new SecureRandom());
        System.out.println("random code: " + code.length() + " chars, decodes below 62^7: "
            + (decode(code) <= 3_521_614_606_207L));
    }
}
```

```output
                         0 -> 0           -> 0
                        61 -> Z           -> 61
                        62 -> 10          -> 62
                 1,000,000 -> 4c92        -> 1000000
         3,521,614,606,207 -> ZZZZZZZ     -> 3521614606207
 9,223,372,036,854,775,807 -> aZl8N0y58M7 -> 9223372036854775807
random code: 7 chars, decodes below 62^7: true
```

Two details in the Java version matter in production. `Math.multiplyExact` throws on overflow instead of wrapping, so a crafted 12-character code cannot decode to a small, valid-looking number. And random codes use `SecureRandom`, because a predictable random generator makes codes guessable, which defeats the point of random codes. (The printed random code is not shown because it changes on every run; only its properties are printed.)

> [!TIP] Ambiguous characters
> Codes that people read aloud or type from paper benefit from dropping look-alike characters such as `0`/`O` and `1`/`l`/`I`. Removing them leaves a 57- or 58-character alphabet (this is the idea behind "base 58"), which costs only slightly more length for the same keyspace.

### Three ways to choose the number

**1. Random codes with a uniqueness check.** Generate 7 random base-62 characters and insert the row with the code as primary key. If the insert fails with a uniqueness violation, generate another and retry. This needs no coordination between servers, gives unpredictable codes for free, and the database constraint is the single source of truth, so two servers that happen to pick the same code at the same instant cannot both succeed. The cost is an occasional retry, which grows as the keyspace fills. The simulation below shows how quickly that cost rises in a deliberately tiny keyspace.

**2. A counter, allocated in ranges.** Keep a global counter in a small, strongly consistent store. Instead of asking it for every ID, each application server claims a **block** of, say, 1,000 IDs with one atomic update and hands them out locally until the block runs out. Collisions are impossible and no retry is needed. The cost: raw counter values are sequential, so the codes would be guessable (`00000g9`, `00000ga`, `00000gb`...). The fix is to pass the counter through a **keyed permutation** - a reversible scrambling function that maps each number in the keyspace to a different number in the same keyspace - before encoding. If the server crashes mid-block, the unused IDs are simply skipped, which is harmless.

**3. A hash of the long URL.** Hash the URL (with MD5, SHA-256 or similar) and take the first 42 bits, encoded as 7 characters. The appeal is deduplication: the same URL always produces the same code. The problems: truncated hashes collide, so you still need a check-and-retry (for example by appending a counter to the input and rehashing); two different users shortening the same URL now share one link and one set of analytics, which is usually wrong; and the same URL with different expiry times cannot get different codes. Deduplication, if wanted, is better done with an index on the long URL per owner.

The program shows range allocation, scrambling, and how retries grow as a keyspace fills:

```js title="id-generators.js"
const ALPHABET =
  '0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ';
const LEN = 7;
const SPACE = 62 ** LEN;             // 3,521,614,606,208 codes (< 2^42)

function encodeFixed(n) {            // always exactly LEN characters
  let out = '';
  for (let i = 0; i < LEN; i++) {
    out = ALPHABET[n % 62] + out;
    n = Math.floor(n / 62);
  }
  return out;
}

// 1. Range allocation: a central counter hands out blocks, servers count locally.
class RangeCounter {
  constructor(blockSize) { this.next = 1; this.blockSize = blockSize; }
  claimBlock() {                     // one atomic database update in real life
    const start = this.next;
    this.next += this.blockSize;
    return { next: start, end: start + this.blockSize };
  }
}
class AppServer {
  constructor(counter) { this.counter = counter; this.block = null; }
  nextId() {
    if (!this.block || this.block.next === this.block.end) {
      this.block = this.counter.claimBlock();
    }
    return this.block.next++;
  }
}
const counter = new RangeCounter(1000);
const a = new AppServer(counter);
const b = new AppServer(counter);
console.log('Range allocation (block size 1000):');
console.log('  A:', [a.nextId(), a.nextId(), a.nextId()].join(', '));
console.log('  B:', [b.nextId(), b.nextId(), b.nextId()].join(', '));
console.log('  A:', a.nextId());

// 2. Keyed permutation: a 4-round Feistel network on 42 bits (two 21-bit halves),
// with "cycle walking" to stay inside [0, SPACE). Same id + key -> same code,
// different ids -> different codes, and the mapping can be reversed.
const HALF = 21, MASK = (1 << HALF) - 1;
const KEYS = [0x5bd1e995, 0x1b873593, 0x27d4eb2f, 0x165667b1]; // secret in real use
function round(half, key) {
  let h = Math.imul(half ^ key, 0x9e3779b1);
  h ^= h >>> 15;
  h = Math.imul(h, 0x85ebca6b);
  return (h ^ (h >>> 13)) & MASK;
}
function feistel(x, keys) {
  let left = Math.floor(x / 2 ** HALF), right = x % 2 ** HALF;
  for (const k of keys) [left, right] = [right, left ^ round(right, k)];
  return left * 2 ** HALF + right;
}
function feistelInverse(y, keys) {
  let left = Math.floor(y / 2 ** HALF), right = y % 2 ** HALF;
  for (const k of [...keys].reverse()) [left, right] = [right ^ round(left, k), left];
  return left * 2 ** HALF + right;
}
function scramble(id) {
  let x = feistel(id, KEYS);
  while (x >= SPACE) x = feistel(x, KEYS);   // cycle walking
  return x;
}
function unscramble(code) {
  let x = feistelInverse(code, KEYS);
  while (x >= SPACE) x = feistelInverse(x, KEYS);
  return x;
}
console.log('\nSequential ids, plain vs scrambled:');
for (const id of [1001, 1002, 1003, 1004]) {
  const s = scramble(id);
  console.log(`  ${id}  plain ${encodeFixed(id)}  scrambled ${encodeFixed(s)}` +
    `  back ${unscramble(s)}`);
}

// 3. Random codes with retry, in a deliberately tiny keyspace so collisions show.
function mulberry32(seed) {          // small deterministic PRNG
  return () => {
    seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const rand = mulberry32(42);
const TINY = 62 ** 3;                // 238,328 codes
console.log('\nRandom codes in a 3-character keyspace (238,328 codes):');
const taken = new Set();
for (const fill of [0.1, 0.5, 0.9]) {
  let made = 0, tries = 0;
  while (taken.size < fill * TINY) {
    let code;
    do { code = Math.floor(rand() * TINY); tries++; } while (taken.has(code));
    taken.add(code);
    made++;
  }
  console.log(`  filling to ${fill * 100}%: ${(tries / made).toFixed(2)} attempts per new code`);
}
```

```output
Range allocation (block size 1000):
  A: 1, 2, 3
  B: 1001, 1002, 1003
  A: 4

Sequential ids, plain vs scrambled:
  1001  plain 00000g9  scrambled Wzx1kd7  back 1001
  1002  plain 00000ga  scrambled Y9AEv9a  back 1002
  1003  plain 00000gb  scrambled KbQmcIT  back 1003
  1004  plain 00000gc  scrambled i4YxLT8  back 1004

Random codes in a 3-character keyspace (238,328 codes):
  filling to 10%: 1.05 attempts per new code
  filling to 50%: 1.47 attempts per new code
  filling to 90%: 4.02 attempts per new code
```

Three observations. First, servers A and B never coordinate per ID; A's fourth ID is `4` because it is still inside its block, and the gap between A's and B's IDs is expected. Second, the scrambled codes share no visible pattern even though their inputs are consecutive, and each one decodes back to its input, so the mapping is a true one-to-one function (a 4-round Feistel network with "cycle walking", a standard way to build a permutation over a range that is not a power of two). This is **obfuscation, not encryption**: the round function here is a fast hash, not a vetted cipher, so treat the keys as making enumeration impractical rather than impossible. If unguessability is a security requirement (private documents behind links), use random codes from a secure generator, and longer ones. Third, the retry cost stays near one attempt until the keyspace is half full, then climbs; at the real 7-character keyspace we stay below 0.2% full for years.

### Comparing the options

| | Random + uniqueness check | Counter ranges + scrambling | Hash of URL |
|---|---|---|---|
| Create latency | One insert; rare retry | One insert; no retry; occasional block claim | One insert; retry on collision |
| Coordination | None (database constraint) | A small counter service | None |
| Guessability | Unpredictable with a secure generator | Predictable unless scrambled; scrambling is obfuscation | Predictable to anyone who knows the URL |
| Same URL, same code | No | No | Yes (often unwanted) |
| Failure behaviour | Database down: creates fail | Counter service down: creates fail once local blocks run out | Database down: creates fail |
| Complexity | Lowest | Moderate | Moderate (collision handling) |
| Choose this when | Default; keyspace under a few percent full | Very high create rates, or you need dense, short codes | Product promises one code per URL |

**Custom aliases** go through the same insert with the alias as the code, and must be checked against a **reserved list** (`api`, `login`, `admin`, `v1`, the names of your own routes) and against offensive or impersonating words. Generated codes can collide with existing aliases; the uniqueness constraint catches that like any other collision.

```quiz
Q: The links table holds 6 billion random 7-character base-62 codes. Roughly how often does a newly generated random code collide with an existing one?
- [ ] Never; 7 characters is enough to guarantee uniqueness
- [x] About 0.17% of attempts, so about one create in 600 needs a retry
- [ ] About 50%, because of the birthday paradox
- [ ] About 6%, because 6 billion is 6% of the keyspace
> The chance one new code is taken equals the fraction of the keyspace in use: 6×10^9 ÷ 3.52×10^12 ≈ 0.17%. The birthday paradox describes the chance that *some* pair among many codes collides, which is near certain at this scale, and that is exactly why a uniqueness check is needed; it does not describe the per-attempt retry rate. Randomness never guarantees uniqueness on its own.
```

## Read-heavy cache and the redirect path {#d10-url-read-heavy-cache}

The **redirect path** is the code that runs when someone opens a short link: look up the code, decide the response, send it. It handles about 300 requests for every create, it is on the user's critical path, and it must keep working when other parts of the system are struggling. This section designs it: which HTTP status to return, how to cache, how large the cache must be, and how to survive a link going viral.

### Which redirect status?

HTTP has several redirect statuses, and the choice changes how much traffic you see:

| Status | Meaning | Cached by browsers? | Effect on analytics |
|---|---|---|---|
| `301 Moved Permanently` | The resource has moved for good | Yes, by default ("heuristically cacheable" in RFC 9110), unless headers say otherwise | Repeat clicks from the same browser may never reach you |
| `302 Found` | Temporary redirect | Only if the response explicitly allows it | Every click reaches you (unless you allow caching) |
| `307` / `308` | Temporary / permanent, and the method must not change | 308 like 301; 307 like 302 | Same as their counterparts; matters only for non-GET requests |

The usual choice is **302** when click analytics matter, because every click comes back to the service and can be counted. A 301 is kinder to search engines and saves repeat requests, but a browser that cached it goes straight to the destination next time, so the click is invisible. The choice is not purely binary: a 301 with `Cache-Control: max-age=...` limits how long browsers keep it, and a 302 with `Cache-Control: private, max-age=...` allows some caching. What matters in an interview is naming the trade-off: fewer requests to serve versus every click being observed, and the ability to disable a link quickly (a link cached as permanent in millions of browsers cannot be taken back).

### Cache-aside on the redirect path

The redirect service uses **cache-aside** ([[d5-cache-aside-read-through]]): read the cache; on a miss, read the database, store the result in the cache with a time to live (TTL), and return it. Links almost never change after creation, which makes this an unusually easy cache: invalidation is rare (disable, delete, expiry), so entries can have long TTLs, and the main question is size.

```text title="redirect handler (pseudocode)"
entry = cache.get(code)
if entry is missing:
    entry = db.get(code)                       # one primary-key read
    cache.set(code, entry or NOT_FOUND, ttl)   # cache misses too, with a short ttl
if entry is NOT_FOUND:            return 404
if entry.status != active:        return 410
if entry.expires_at <= now:       return 410
emit click event (non-blocking)
return 302 Location: entry.long_url
```

Note the **negative caching** of unknown codes: someone scanning random codes would otherwise send every request to the database. A short TTL (a minute) bounds the damage if a code is created right after a miss was cached; alternatively, the create path deletes any cached "not found" entry for the new code. A Bloom filter of existing codes ([[d5-bloom-filter]]) is another way to reject unknown codes without touching the database.

### How big must the cache be?

Link popularity is extremely skewed: a few links get enormous traffic and most get a handful of clicks. A **Zipf distribution**, where the k-th most popular item gets traffic proportional to 1/k, is a common model for this kind of skew. The simulation sends skewed traffic at a least-recently-used (LRU) cache of four sizes and measures the hit ratio.

```js title="redirect-cache.js"
// How big must the redirect cache be? Simulate skewed (Zipf-like) traffic
// against an LRU cache and measure the hit ratio.
function mulberry32(seed) {
  return () => {
    seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

const LINKS = 200_000;        // links that receive any traffic in the window
const REQUESTS = 600_000;
const SKEW = 1.0;             // Zipf exponent: link k gets traffic ~ 1 / k^SKEW

// Cumulative distribution so we can sample a link rank with binary search.
const cdf = new Float64Array(LINKS);
let total = 0;
for (let k = 1; k <= LINKS; k++) { total += 1 / k ** SKEW; cdf[k - 1] = total; }
function sample(rand) {
  const x = rand() * total;
  let lo = 0, hi = LINKS - 1;
  while (lo < hi) { const mid = (lo + hi) >> 1; if (cdf[mid] < x) lo = mid + 1; else hi = mid; }
  return lo;
}

class LruCache {               // a Map keeps insertion order: oldest entry first
  constructor(capacity) { this.capacity = capacity; this.map = new Map(); }
  get(key) {
    if (!this.map.has(key)) return undefined;
    const value = this.map.get(key);
    this.map.delete(key); this.map.set(key, value);   // mark as most recent
    return value;
  }
  set(key, value) {
    this.map.delete(key);
    this.map.set(key, value);
    if (this.map.size > this.capacity) this.map.delete(this.map.keys().next().value);
  }
}

for (const size of [200, 2_000, 10_000, 40_000]) {
  const rand = mulberry32(7);  // same request stream for every cache size
  const cache = new LruCache(size);
  let hits = 0;
  for (let i = 0; i < REQUESTS; i++) {
    const code = sample(rand);
    if (cache.get(code) !== undefined) hits++;
    else cache.set(code, `https://example.com/page/${code}`);  // miss: read DB, fill
  }
  const pct = (100 * size / LINKS).toFixed(1).padStart(4);
  console.log(`cache ${String(size).padStart(7)} entries (${pct}% of links): ` +
    `hit ratio ${(100 * hits / REQUESTS).toFixed(1)}%`);
}
```

```output
cache     200 entries ( 0.1% of links): hit ratio 32.8%
cache    2000 entries ( 1.0% of links): hit ratio 53.3%
cache   10000 entries ( 5.0% of links): hit ratio 68.1%
cache   40000 entries (20.0% of links): hit ratio 80.3%
```

The shape is the lesson: caching a tenth of a percent of the links already absorbs about a third of the traffic, but each further step buys less. Going from 5% to 20% of links (four times the memory) moves the hit ratio from 68% to 80%. Real link traffic is often more skewed than this model (one viral link can carry a large share of all clicks), which helps the cache. In the design, size from the estimate (about 1 GB for 4 million hot links) and then measure the real hit ratio in production; the database must be sized for the miss traffic: at 60,000 redirects per second and an 80% hit ratio, about 12,000 database reads per second, which is reasonable spread over read replicas and shards. Note the simulation counts a cold cache filling up as misses, which is realistic for a restart.

### Hot keys and the stampede

A viral link creates two problems. First, a **hot key**: every request for that code lands on the one cache shard that owns it. A cache node serving 100,000+ reads per second for one key can saturate its network or CPU. Fixes: an in-process cache in each redirect server for the hottest few thousand codes (a few seconds of TTL is enough to absorb almost all repeated requests), or replicating hot keys across several cache nodes. Second, a **stampede** ([[d5-cache-stampede]]): when the hot entry expires or is evicted, every request in flight misses at once and they all query the database for the same row.

```js title="stampede.js"
// A viral link's cache entry expires while 500 requests are in flight.
// Compare plain cache-aside with request coalescing ("single flight").
const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms));

function makeDb() {
  const db = { queries: 0 };
  db.lookup = async (code) => {
    db.queries++;
    await sleep(20);                       // a 20 ms database read
    return 'https://example.com/launch';
  };
  return db;
}

async function run(label, coalesce) {
  const db = makeDb();
  const cache = new Map();                 // empty: the entry just expired
  const inFlight = new Map();              // code -> promise of the lookup

  async function resolve(code) {
    if (cache.has(code)) return cache.get(code);
    if (coalesce && inFlight.has(code)) return inFlight.get(code);
    const pending = db.lookup(code).then((url) => {
      cache.set(code, url);
      inFlight.delete(code);
      return url;
    });
    if (coalesce) inFlight.set(code, pending);
    return pending;
  }

  // 500 requests arrive 0.02 ms apart, all before the first lookup returns.
  const requests = [];
  for (let i = 0; i < 500; i++) {
    requests.push(resolve('x7Kp2Qa'));
    if (i % 50 === 49) await sleep(1);
  }
  const urls = await Promise.all(requests);
  console.log(`${label.padEnd(16)} requests ${urls.length}, database queries ${db.queries}`);
}

(async () => {
  await run('plain', false);
  await run('coalesced', true);
})();
```

```output
plain            requests 500, database queries 500
coalesced        requests 500, database queries 1
```

With plain cache-aside, all 500 requests that arrive during the 20 ms database read become 500 identical database queries. With **request coalescing** (also called single flight), the first miss starts the lookup and stores its promise; later requests for the same code wait on that promise instead of starting their own. One query serves all 500. In a real deployment, coalescing inside each redirect server limits duplicates to one per server; a short lock in the shared cache, or refreshing hot entries before they expire, limits it further.

### Serving redirects from the edge

At very high scale, redirects can be answered by the **CDN** ([[d5-cdn]]) without reaching the origin at all: the CDN caches the 302 response itself (when the origin marks it cacheable for a short time) or runs edge code that looks up codes in an edge key-value store. This cuts latency for users far from your data centres and absorbs viral spikes. It costs analytics fidelity (edge hits must be logged at the edge and shipped back) and makes disabling a link slower (edge copies must be purged or expire). A common compromise is a short edge TTL - tens of seconds - which absorbs spikes while keeping disable time bounded.

```mermaid title="Redirect path, fastest answer first"
flowchart LR
  B["Browser"] --> E{"Edge has fresh copy?"}
  E -->|"yes"| R1["302 from edge"]
  E -->|"no"| L{"In-process cache?"}
  L -->|"yes"| R2["302 from redirect server"]
  L -->|"no"| C{"Cache cluster?"}
  C -->|"yes"| R2
  C -->|"no, coalesced"| D[("Database or replica")]
  D --> R2
```

What to notice: each layer answers faster and absorbs more traffic than the one behind it, and only coalesced misses reach the database. Each layer also adds staleness when a link is disabled, so the TTLs must be short enough that "disable" takes effect within an acceptable time.

```quiz
Q: A marketing team wants exact click counts, and also wants redirects as fast as possible worldwide. Which response design fits best?
- [ ] 301 with no Cache-Control header, so browsers cache the redirect forever
- [x] 302 from the redirect service (optionally cached at the CDN for a few seconds with clicks logged at the edge), with click events sent asynchronously
- [ ] 302 with the click count incremented in the database before responding
- [ ] 200 with an HTML page that runs JavaScript to navigate
> A 302 brings every click back to infrastructure you control, so it can be counted; short edge caching with edge logging keeps worldwide latency low without losing clicks. A permanently cached 301 hides repeat clicks completely. A synchronous database increment puts a write in the hot path and creates a hot row for viral links. An HTML page adds a full page load and breaks clients that do not run JavaScript.
```

## Expiry, analytics and abuse prevention {#d10-url-expiry-abuse}

Three concerns sit around the core redirect: links that should stop working after a date (**expiry**), counting clicks without slowing redirects (**analytics**), and stopping people from using the service to spread malware, phishing and spam (**abuse prevention**). Each is easy to get subtly wrong, and each tends to be a follow-up question.

### Expiry

An expiring link must stop redirecting at its expiry time, exactly, from the user's point of view. Storage cleanup can happen later. So the design splits into two parts:

1. **Check on read.** The redirect path compares `expires_at` with the current time on every request and returns `410 Gone` once it has passed. Cached entries carry the expiry time, so the cache does not need to be purged at the moment of expiry; the check happens after the cache read. (Alternatively, set the cache TTL to no later than the expiry time.)
2. **Clean up in the background.** A periodic job finds expired links through an index on `expires_at` and marks or archives them in batches. Deleting the row is optional; the code must stay reserved either way.

**Do not reuse expired codes**, or at least not for a long time. Old messages, documents and printed material still contain the short link; reusing the code silently redirects those readers to whatever the new owner chose, which is a phishing gift. The keyspace is large enough that reuse saves nothing.

### Analytics without slowing redirects

At 60,000 redirects per second, writing a row or incrementing a counter in the database per click would turn the read-heavy system into a write-heavy one, and a viral link would make its counter row a hot spot. Instead:

1. The redirect server appends a small **click event** (code, timestamp, country from the IP address, referrer, user-agent class) to an in-memory buffer and returns immediately.
2. The buffer is flushed in batches to a durable **event log** (Kafka or a managed equivalent; see [[d5-event-streaming]]).
3. A **stream processor** aggregates events into per-link counts by minute and day, writes them to the analytics store, and archives raw events to object storage for later reprocessing.

What this costs: counts lag by seconds to minutes; events in a server's buffer are lost if it crashes before flushing (bounded by flush interval, often acceptable for analytics; if not, write to a local disk log first); and the pipeline delivers **at least once**, so the aggregator should deduplicate by event ID if exact counts matter ([[d4-deduplication]]). Bot traffic (link-preview fetchers in messaging apps, crawlers, security scanners) should be filtered or reported separately, because a link pasted into a chat may be fetched by preview bots before any person clicks it. **Unique visitors** across billions of events are usually counted approximately with a HyperLogLog sketch rather than exactly.

### Abuse prevention

A shortener hides the destination, which makes it attractive to attackers: a short link to a phishing page looks harmless. Spam filters and browsers may start distrusting your whole domain if abuse goes unchecked, which breaks every legitimate link too. The layers of defence:

- **Check destinations at creation**, against URL reputation services (for example Google Safe Browsing) and your own blocklist of domains. Block or flag matches.
- **Re-check later.** A destination can turn malicious after the link was created (a domain changes hands, a site is compromised). Periodically rescan active links, especially popular ones, and disable links whose destination goes bad.
- **Rate-limit creation** per IP address, per account and per API key ([[d6-rate-limiting]]), with tighter limits for anonymous users. Bulk creation is a common abuse signature.
- **Make codes unguessable** (random or scrambled) so private links cannot be enumerated, and rate-limit or slow down clients that produce many 404s, which is what scanning looks like.
- **Offer an interstitial warning page** for suspicious links, and a preview feature (`sho.rt/x7Kp2Qa+` showing the destination) so cautious users can check before following.
- **Support takedown.** A `status` flag disables a link instantly at the origin; the CDN and cache TTLs bound how long disabled links keep working, which is one more reason to keep them short.
- **Validate the URL.** Allow only `http` and `https`, reject links to the shortener's own domain (redirect loops) and to private network addresses if the service ever fetches destinations itself.

The program combines these on a toy scale: a token-bucket rate limit on creation, a blocklist check, an expiry check on read, and click events buffered for aggregation.

```js title="link-guard.js"
// Create and redirect paths with expiry, a domain blocklist, per-IP rate limits
// and buffered click counting. Time is passed in explicitly so runs repeat exactly.
const links = new Map();             // code -> { url, expiresAt }
const blockedDomains = new Set(['malware.example', 'phish.example']);
const buckets = new Map();           // ip -> { tokens, last }
const clickBuffer = [];              // flushed to the analytics pipeline in batches

function allowCreate(ip, now, ratePerSec = 1, burst = 3) {   // token bucket
  const b = buckets.get(ip) ?? { tokens: burst, last: now };
  b.tokens = Math.min(burst, b.tokens + ((now - b.last) / 1000) * ratePerSec);
  b.last = now;
  buckets.set(ip, b);
  if (b.tokens < 1) return false;
  b.tokens -= 1;
  return true;
}

function create(ip, code, url, ttlMs, now) {
  if (!allowCreate(ip, now)) return '429 Too Many Requests';
  const host = new URL(url).hostname;
  if (blockedDomains.has(host)) return '400 destination blocked';
  links.set(code, { url, expiresAt: ttlMs ? now + ttlMs : null });
  return `201 created ${code}`;
}

function redirect(code, now) {
  const link = links.get(code);
  if (!link) return '404 Not Found';
  if (link.expiresAt !== null && now >= link.expiresAt) return '410 Gone';
  clickBuffer.push({ code, hour: Math.floor(now / 3_600_000) });  // no DB write here
  return `302 Location: ${link.url}`;
}

const log = (t, what, result) =>
  console.log(`t=${String(t).padStart(7)}ms  ${what.padEnd(26)} ${result}`);

log(0,    'create a1 (1 hour ttl)', create('10.0.0.1', 'a1', 'https://docs.example/x', 3_600_000, 0));
log(10,   'create a2',              create('10.0.0.1', 'a2', 'https://shop.example/y', null, 10));
log(20,   'create a3 (malware)',    create('10.0.0.1', 'a3', 'https://malware.example/z', null, 20));
log(30,   'create a4',              create('10.0.0.1', 'a4', 'https://blog.example/w', null, 30));
log(1_200,'create a4 again',        create('10.0.0.1', 'a4', 'https://blog.example/w', null, 1_200));
log(2_000,'redirect a1',            redirect('a1', 2_000));
log(2_500,'redirect a2',            redirect('a2', 2_500));
log(3_000,'redirect zz',            redirect('zz', 3_000));
log(3_600_000, 'redirect a1',       redirect('a1', 3_600_000));

// The analytics consumer aggregates the buffered events per code per hour.
const counts = {};
for (const { code, hour } of clickBuffer) {
  const key = `${code}@hour${hour}`;
  counts[key] = (counts[key] ?? 0) + 1;
}
console.log('click counts:', counts);
```

```output
t=      0ms  create a1 (1 hour ttl)     201 created a1
t=     10ms  create a2                  201 created a2
t=     20ms  create a3 (malware)        400 destination blocked
t=     30ms  create a4                  429 Too Many Requests
t=   1200ms  create a4 again            201 created a4
t=   2000ms  redirect a1                302 Location: https://docs.example/x
t=   2500ms  redirect a2                302 Location: https://shop.example/y
t=   3000ms  redirect zz                404 Not Found
t=3600000ms  redirect a1                410 Gone
click counts: { 'a1@hour0': 1, 'a2@hour0': 1 }
```

Follow the timeline. The bucket allows a burst of three creates; the blocked malware link still consumed a token, so the fourth create at 30 ms is rejected with `429`. Rate limits count attempts, not successes, which is deliberate: an attacker probing the blocklist should not get free attempts. After about a second, enough tokens have refilled and the retry succeeds. On the read side, the unknown code gets `404`, and the expired link gets `410` exactly at its expiry time even though it is still stored. Only successful redirects produce click events, and the aggregation happens after the fact, outside the redirect.

```quiz
Q: A user's one-month campaign link expired yesterday. A different user now requests the same custom alias for a new campaign. What should the system do?
- [ ] Give it to them; the old link is expired so the alias is free
- [x] Refuse (or only allow after a long quarantine), because old copies of the link still exist in emails and print and would now lead somewhere the original audience never intended
- [ ] Give it to them and purge the CDN so the old link stops working
- [ ] Give it to them, but redirect old clicks to the old destination using the click timestamp
> Expired links still circulate. Reassigning the alias silently sends everyone holding an old copy to the new owner's destination, which is a ready-made phishing vector and confusing even when innocent. The keyspace is not scarce, so the safe default is never reuse, or reuse only after a long quarantine with explicit policy. CDN purging is irrelevant to the reuse problem, and the request timestamp cannot tell an old copy from a new one.
```

## Scaling and bottlenecks

The design evolves in stages, and naming the trigger for each stage shows judgement:

| Stage | Design | What breaks next |
|---|---|---|
| 1. Start | One service, one relational database with a replica, an in-process cache | Database read load as traffic grows |
| 2. Read scaling | Separate redirect service; cache cluster; read replicas | Hot keys on single cache nodes during viral spikes |
| 3. Hot keys and spikes | In-process cache for hottest codes; request coalescing; short CDN caching | Data size (terabytes) and write volume of analytics |
| 4. Data growth | Shard links by code; analytics in its own pipeline and store | Latency for users far from the one region |
| 5. Global | Redirect services and caches in several regions, reading regional replicas; creates go to one primary region, or regions own code ranges | Cross-region replication lag for brand-new links |

The last row hides a subtle issue: a link created in one region and opened a second later in another may not have replicated yet. Options: on a regional miss, fall back to the primary region before returning 404; or encode the owning region in the code so the redirect knows where to look. See [[d7-multi-region]].

## Failure handling

**Cache cluster goes down.** All redirect reads fall through to the database, multiplying its read load by 1 ÷ miss ratio (with an 80% hit ratio, five times). If the database was sized only for misses, it saturates and redirects fail. Mitigations: in-process caches keep serving the hottest codes; read replicas are sized for partial cache loss; request coalescing limits duplicate queries; load shedding protects the database ([[d7-load-shedding]]). When the cache returns cold, the same pressure repeats, so warm it gradually.

**Database primary fails.** Redirects keep working from replicas and caches (reads only). Creates fail until a replica is promoted, typically within seconds to a minute with automated failover ([[d5-replica-failover]]). With asynchronous replication, a link created just before the failure may be lost; the client saw `201`, so either use synchronous replication to one replica for the links table (creates are only 200 per second, so the latency cost is affordable) or accept and document the small window.

**Counter service fails** (range-allocation design only). Servers continue from their current blocks; creates fail only when blocks run out, which is why blocks are sized to last minutes.

**Event log unavailable.** Redirects must continue. Buffers fill; once full, the redirect server drops click events (and counts how many it dropped) rather than blocking. Analytics will be incomplete for the outage window; that is the right trade.

**A region goes down.** DNS or global load balancing sends users to another region ([[d7-failover]]); its caches are cold for that traffic, so expect higher database load until they warm.

**A malicious link goes viral.** The takedown flag disables it at the origin; caches and the CDN keep serving it until their TTLs expire or a purge reaches them. Keeping edge TTLs short, and purging on disable, bounds the exposure.

## Trade-offs

| Decision | Option A | Option B | Choose A when | Choose B when |
|---|---|---|---|---|
| Redirect status | 302 | 301 | Click analytics or quick disable matter | Fewer repeat requests and search-engine signals matter more |
| Code generation | Random + uniqueness check | Counter ranges + scrambling | Default; simple and unguessable | Very high create rates; need the shortest dense codes |
| Database | Sharded relational | Managed key-value / wide-column | Team knows it; need owner queries and transactions | Want built-in partitioning and multi-region replication |
| Click counting | Async through an event log | Synchronous counter update | Any real scale; counts may lag | Tiny scale; simplicity matters more than redirect latency |
| Edge redirects | CDN caches redirects briefly | All redirects at origin | Global audience, spiky traffic | Exact per-click logging at one place; instant disable |
| Expired data | Keep row, mark expired | Delete row | Need to reserve the code and keep history | Storage pressure, with codes reserved elsewhere |

## A 45-minute interview walkthrough

**Minutes 0-5: requirements.** Ask: who creates links (anonymous users, logged-in users, API customers)? Are custom aliases and expiry needed? Do we need analytics, and how fresh? What scale (links per month, clicks per day)? Any geography constraints? Then state the list: create, redirect, analytics, manage; non-functional: low redirect latency, high redirect availability, durable mappings, unguessable codes, analytics can lag.

**Minutes 5-9: estimates.** "100 million links a month is about 40 creates per second, 200 at peak. A billion redirects a day is about 12,000 per second, 60,000 at peak. That is 300 reads per write, so the design centres on the read path. Five years is 6 billion links, about 3 TB. Seven base-62 characters give 3.5 trillion codes, so random codes stay sparse."

**Minutes 9-15: API and data model.** Write the four endpoints with statuses, including 404 vs 410 and idempotency keys on create. Write the `links` table with `code` as primary key, and say raw clicks do not go in it.

**Minutes 15-25: high-level design.** Draw the diagram: redirect service and link API separated, cache, sharded database, event log and aggregator, safety check. Walk the create path, then the redirect path, then analytics.

**Minutes 25-40: deep dives.** Choose two, and say why: code generation (random versus counter, keyspace, collisions, guessability) and the redirect path (302 versus 301, cache sizing, hot keys, stampede, edge). If the interviewer steers to abuse or analytics, follow them.

**Minutes 40-45: wrap-up.** Failure handling in a sentence each (cache down, primary down, log down), the scaling stages, and what you would build first versus later.

What to say about level: at mid-level, a complete design with one solid deep dive is a good outcome; at senior level, the interviewer expects you to pick the deep dives yourself, quantify the cache and database load, and raise abuse and failure handling without prompting.

## Common mistakes

- **Using an auto-increment ID directly as the code.** Codes become sequential and anyone can enumerate every link. Use random codes or scramble the counter.
- **Generating a random code without a uniqueness constraint.** Checking "does it exist?" and then inserting is a race between two servers. Let the primary-key constraint decide, and retry on violation.
- **Choosing 301 without thinking about analytics and disabling.** Browsers cache it; clicks disappear and malicious links cannot be withdrawn from those browsers.
- **Counting clicks synchronously in the database.** It turns every read into a write and creates hot rows for viral links. Emit events and aggregate asynchronously.
- **Storing only in the cache.** A cache is not durable; the database is the source of truth.
- **Ignoring hot keys and stampedes.** The average load fits; one viral link concentrated on one cache node does not.
- **Reusing expired codes.** Old copies of the link then point somewhere new.
- **Inconsistent estimates.** Check that the read/write ratio, daily redirects and monthly creates agree.
- **Forgetting abuse.** A shortener without abuse controls becomes a malware distributor, and its domain gets blocked.

## Interview perspective

**"How do you generate short codes?"** A strong answer compares at least two methods, sizes the keyspace (62^7 ≈ 3.5 trillion), computes the collision rate at the expected fill (well under 1%), and explains the uniqueness constraint and retry. It also addresses guessability.

**"301 or 302?"** Explain browser caching, analytics and the ability to disable links; mention that `Cache-Control` can limit caching either way.

**"How would you handle 100,000 redirects per second for one link?"** Hot key: in-process caches, replicated hot keys, short CDN caching, and request coalescing on misses. Estimate how much each layer absorbs.

**"How do you count clicks?"** Asynchronous events through a log, stream aggregation, at-least-once delivery with deduplication if exact counts are required, bot filtering, approximate unique visitors.

**"How do you stop abuse?"** Reputation checks on create and periodic re-checks, rate limits, unguessable codes, takedown with bounded propagation, interstitial warnings.

**Follow-ups interviewers push on:** custom domains per customer (the domain becomes part of the key, and TLS certificates must be managed per domain); editing a link's destination (breaks the "mapping never changes" assumption, so caches need invalidation on edit); multi-region creates (code ranges per region, or a single write region); a link preview page; GDPR-style deletion of analytics data for a user.

> [!INTERVIEW] What a strong answer sounds like
> "Because reads outnumber writes 300 to 1, I'll spend the deep dive on the redirect path. At 60k peak redirects per second and an 80% cache hit ratio, the database sees about 12k reads per second, which three read replicas handle. The risk is not the average, it's a viral link: one key on one cache node. I'd add a small in-process cache with a five-second TTL and coalesce misses, so the database sees at most one query per server per expiry."

## Practice

### Easy: size the keyspace

A regional shortener expects 50 million links over its lifetime. (1) What is the shortest base-62 code length that keeps the per-attempt collision rate for random codes below 1%? (2) Below 0.01%?

> [!HINT] Approach and solution
> The per-attempt collision rate is links ÷ keyspace. (1) Need 62^n > 50×10^6 ÷ 0.01 = 5×10^9. 62^5 ≈ 9.2×10^8 is too small; 62^6 ≈ 5.7×10^10 works, giving about 0.09%. So 6 characters. (2) Need 62^n > 5×10^11: 62^6 is too small, 62^7 ≈ 3.5×10^12 works (about 0.0014%). So 7 characters.

### Medium: the cold-cache morning

The cache cluster was restarted at 08:00, just before the daily peak of 60,000 redirects per second. The cache normally reaches an 80% hit ratio after about ten minutes. The database tier (replicas) handles 20,000 reads per second before latency climbs steeply. (1) What load does the database see in the first seconds, and what happens? (2) Propose three mitigations and estimate their effect.

> [!HINT] Approach and solution
> (1) With an empty cache, nearly every request misses: up to 60,000 reads per second, three times the database's comfortable limit, so latency explodes, requests time out, and clients retry, making it worse. (2) Request coalescing: duplicate misses for the same code collapse; since traffic is skewed, the hottest codes dominate, so the database sees roughly one query per distinct code per server rather than one per request, often a large reduction in the first seconds. In-process caches on redirect servers that survived the restart keep serving the hottest codes. Warming: before shifting traffic to the new cache, preload the top few million codes from yesterday's analytics (about 1 GB, loaded in well under a minute). Load shedding as the last resort: reject a fraction of requests quickly rather than letting all of them time out. Longer term: restart cache nodes one at a time, never all at once.

### Hard: design the global version

Users are now spread evenly across three continents and want redirects in under 50 ms including network time. Links are created anywhere and must work everywhere within two seconds. Design the multi-region version: where data lives, how codes are generated without cross-region coordination, how a link created in Europe is found by a user in Asia one second later, and what happens when one region fails.

> [!HINT] Approach and solution
> Deploy redirect services, caches and read replicas of the links table in each region; serve redirects locally, with the CDN in front for the hottest codes. Codes: random codes make cross-region collisions possible but rare (still caught if all regions insert into one logically global table); to avoid cross-region writes entirely, give each region its own code prefix or counter range, so each region owns a disjoint part of the keyspace and inserts locally. Replication: each region's new links replicate asynchronously to the others, usually well under a second, but not guaranteed. For the "one second later in Asia" case, a regional miss for a code owned by another region (the prefix tells you which) is forwarded to that region before returning 404, and the answer is cached. Failure: if a region fails, users are routed elsewhere; links created there in the last moments before failure may not have replicated, so they 404 until the region returns, unless creates replicate synchronously to a second region (costing create latency). Analytics: events are aggregated per region and merged centrally.

## Quick revision {#quick-revision}

- Requirements: create (alias, expiry), redirect, analytics, manage. Non-functional: fast and highly available redirects, durable mappings, unguessable codes, analytics can lag.
- Estimates (stated assumptions): 100M creates/month ≈ 40/s (200 peak); 1B redirects/day ≈ 12k/s (60k peak); 300:1; 6B links and ~3 TB in five years; ~1 GB caches the hottest 4M links; egress tiny.
- API: `POST /v1/links` (idempotency key, 409 on alias conflict), `GET /{code}` → 302 / 404 / 410, stats endpoint, soft `DELETE`.
- Data: `links(code PK, long_url, owner_id, created_at, expires_at, status)`; aliases share the code column; raw clicks go to a log, aggregates to an analytics store. Shard by code.
- Base 62: 62^6 ≈ 5.7×10^10, 62^7 ≈ 3.5×10^12, 62^8 ≈ 2.2×10^14; a 63-bit ID needs 11 characters. Per-attempt collision rate = fill fraction.
- Code generation: random + primary-key constraint + retry (default); counter in ranges + keyed permutation (no retries, obfuscation only); hash of URL (dedup, collisions, shared analytics).
- Redirects: 302 for analytics and quick disable; 301 cached by browsers; Cache-Control can bound either.
- Cache-aside with long TTLs, negative caching for unknown codes, LRU hit ratio grows slowly with size under skew; size the database for misses.
- Viral links: in-process cache, hot-key replication, request coalescing, short CDN caching.
- Expiry: check on every read (410), clean up in batches, never reuse codes.
- Analytics: buffered events → log → stream aggregation; at-least-once, dedupe if exact; filter bots; HyperLogLog for uniques.
- Abuse: reputation checks at create and periodically, rate limits counting attempts, unguessable codes, scan detection, takedown flag with short TTLs, interstitials.
- Failures: cache loss multiplies database reads by 1 ÷ miss ratio; replicas keep redirects up when the primary fails; event-log outage drops analytics, never redirects.

## Key takeaways {#key-takeaways}

- A URL shortener is a read-heavy key-value lookup; the read-to-write ratio, not the total data size, shapes the design.
- Random 7-character base-62 codes with a primary-key uniqueness check are simple, unguessable and rarely collide at realistic scale; counters need scrambling and hashes need collision handling.
- The redirect status is a product decision: 302 keeps every click visible and links revocable, 301 saves traffic at the cost of both.
- Caching works because popularity is skewed, but the database must be sized for misses and the design must survive a cold cache and a viral key.
- Analytics and abuse handling belong off the redirect path: events flow out asynchronously, and safety checks run at creation and periodically afterwards.
- In the interview, let the estimates choose the deep dives, and say what would change at the next order of magnitude.
