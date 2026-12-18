---
summary: A Content Delivery Network (CDN) answers user requests from caches spread around the world instead of from your servers, cutting latency, origin load and bandwidth cost. This lesson explains edge locations and origins, how cache keys decide what counts as the same response, how TTLs, purges and versioned assets keep content fresh, what static and dynamic content can safely be cached, how origin shielding and stale serving protect the origin and survive outages, and what edge compute adds.
difficulty: intermediate
minutes: 105
objectives:
  - Trace a request through DNS or anycast routing, an edge PoP, a shield tier and the origin, and estimate latency and origin load at a given hit ratio
  - Design cache keys and Cache-Control headers for static assets, HTML, media and API responses without leaking private data
  - Choose between TTL expiry, purges and versioned asset URLs for a freshness requirement, and plan a deploy that never serves mismatched assets
  - Explain how origin shielding, request collapsing, stale-if-error and origin failover protect the origin, and calculate their effect
  - Decide which personalisation and request logic belongs in edge compute, and recognise its limits
---

## Introduction

Your servers sit in one or two regions. Your users do not. A visitor in Mumbai loading a site hosted in northern Virginia waits for light to cross the planet several times before the first byte arrives, and every image, script and video segment repeats the trip. Meanwhile the same logo, the same JavaScript bundle and the same popular video are sent from your servers millions of times a day, paying bandwidth for bytes that never change.

A **Content Delivery Network (CDN)** is a large, geographically distributed fleet of caching reverse proxies run by a provider such as Cloudflare, Akamai, Amazon CloudFront, Fastly or Google Cloud CDN. Users connect to a nearby **edge** location instead of to you; the edge serves cached responses directly and fetches from your **origin** only when it does not have a fresh copy. A CDN is the caching ideas of [[d5-caching]] applied at the scale of the internet, controlled mostly through HTTP headers rather than code.

The benefits are large and concrete. Latency falls because the TCP and TLS handshakes happen with a server tens of milliseconds away instead of hundreds. Origin load falls because a 99% hit ratio means the origin sees 1% of requests. Bandwidth costs fall, and the CDN's enormous capacity absorbs traffic spikes and denial-of-service attacks that would flatten a single region. The risks are the familiar ones from caching, amplified: content that is stale in hundreds of places at once, private responses cached and shown to strangers, and an origin that collapses when the CDN suddenly stops absorbing traffic. This lesson covers the mechanisms behind both.

## Before you start

- **HTTP caching headers** — `Cache-Control`, `ETag`, `Vary` and conditional requests are the CDN's control panel. See [[c4-http-caching]], [[c4-cache-control]], [[c4-etag-last-modified]] and [[c4-vary]].
- **DNS and TLS** — how a name becomes an address, and what a TLS handshake costs. See [[c4-dns]] and [[c4-tls]].
- **Caching fundamentals** — hit ratio arithmetic, TTLs, invalidation and stampedes. See [[d5-caching]].
- **Object storage** — the most common CDN origin for static files and media. See [[d5-object-storage]].
- **Load balancing and geo-routing** — how traffic is steered to locations. See [[d4-load-balancing]] and [[d4-geo-dns-routing]]. The networking view of CDNs is in [[c4-cdn]].

## The intuition: the newspaper and the corner kiosks

A newspaper prints in one city. If every reader had to travel to the printing plant for a copy, readers far away would get the news late, and the plant's front door would be jammed. Instead, bundles are trucked to kiosks in every neighbourhood. Readers walk to the nearest kiosk; the kiosk sells from its stack and only calls the plant when it runs out.

The kiosk is an **edge location**, the plant is the **origin**, and the delivery network between them is the CDN. The rest of the lesson fits the picture:

- **Freshness.** A morning paper is good until the evening edition. The kiosk throws out yesterday's stack on a schedule: a **TTL**. When the plant prints a correction at noon, it phones every kiosk to pull the old edition: a **purge**. Or it prints the correction as a separately numbered edition so nobody can confuse the two: a **versioned URL**.
- **What counts as the same paper.** The city edition and the regional edition share a name but are different papers; the kiosk must stock them separately. That is the **cache key**.
- **Regional depots.** Hundreds of kiosks calling the plant at once would overwhelm its phone line, so kiosks order from a regional depot, which calls the plant once. That is an **origin shield**.
- **Things a kiosk cannot sell.** Your personal bank statement is not printed in bundles. Private, per-person content is not cached at shared edges, or only in carefully separated form.

Where the analogy stops: a real kiosk holds a few titles; a CDN edge holds millions of objects and decides which to keep with an eviction policy, and a "phone call to the plant" is an HTTP request that takes tens to hundreds of milliseconds.

## Why distance matters: the numbers

Light in optical fibre travels at roughly 200,000 km per second, so every 1,000 km of cable adds about 5 ms one way, 10 ms round trip, before any router or server does anything. Mumbai to northern Virginia is about 13,000 km in a straight line and more by cable, so round trips of around 200 ms are normal.

A new HTTPS request over TCP and TLS 1.3 needs one round trip for the TCP handshake, one for the TLS handshake, and one for the request and the first part of the response: about **3 round trips** before content starts to arrive.

| Path | Round-trip time | Time to first byte, new connection |
|---|---|---|
| Mumbai user to origin in Virginia | ≈ 200 ms | ≈ 3 × 200 = 600 ms |
| Mumbai user to a Mumbai edge, cache hit | ≈ 10 ms | ≈ 3 × 10 = 30 ms |
| Mumbai user to edge, miss, edge reuses a warm connection to origin | 10 ms + 200 ms | ≈ 30 + 200 = 230 ms |

The last row is why CDNs help even for content they cannot cache: the slow handshakes happen over the short hop, and the long hop reuses a connection the edge keeps open. HTTP/3 over QUIC combines the transport and TLS handshakes into one round trip, which shortens all three rows; the advantage of the short hop remains.

### Worked estimate: a global news and video site

Assumptions: 100 million monthly users; a peak of 1,000,000 requests per second across all edges; an average response of 60 KB (a mix of small HTML and API responses, images and video segments); the origin can serve 5,000 requests per second.

1. **Edge bandwidth at peak**: 1,000,000 × 60 KB = 60 GB/s ≈ **480 Gbit/s**. No single origin region could serve this cheaply; spreading it over hundreds of edges is the point.
2. **Origin load at a 95% hit ratio**: 5% × 1,000,000 = **50,000 requests per second**, ten times what the origin can take.
3. **Required hit ratio**: the origin can take 5,000, so misses must be at most 5,000 / 1,000,000 = 0.5%: a **99.5% hit ratio**. A "95%+ hit ratio target" is not enough for this origin; the number has to come from the origin's capacity.
4. **Origin bandwidth at 99.5%**: 0.005 × 60 GB/s = 300 MB/s ≈ **2.4 Gbit/s**.

Step 3 is the lesson: the target hit ratio is derived from origin capacity, and reaching 99.5% across many edges is exactly what the cache-key and shielding techniques below are for.

## Edge PoPs, Origins & Cache Keys {#d5-edge-origin}

A CDN is built from **points of presence (PoPs)**: data centres or racks in cities around the world, each running many caching servers. Your **origin** is wherever the authoritative content lives, usually a load balancer in front of your application or an object-storage bucket. The **cache key** is the identifier an edge uses to decide whether a stored response can answer a new request. This section follows a request from the user to the origin and back, and shows why the cache key, more than anything else, determines the hit ratio.

### Getting the user to the right PoP

Users must reach a nearby, healthy PoP. CDNs do this in two main ways:

- **DNS-based steering.** Your hostname (for example `cdn.example.com`) is a CNAME to the CDN's domain. The CDN's DNS servers answer each lookup with the address of a PoP chosen for the resolver's location, current load and health. Changes take effect as DNS records expire, typically within seconds to a minute ([[c4-dns-cache-ttl]]).
- **Anycast.** Every PoP announces the same IP addresses with BGP, the internet's routing protocol, and the network delivers each packet to the topologically nearest announcement. A PoP that fails stops announcing and traffic shifts to the next nearest one in seconds, without waiting for DNS ([[c4-anycast-geo-routing]]).

Many providers combine the two. Either way the user's TCP and TLS handshakes terminate at the edge, which holds the certificate for your domain ([[c4-tls-termination]]).

### What happens at the edge

```mermaid title="A CDN request, hit and miss"
sequenceDiagram
  participant U as User in Mumbai
  participant E as Edge PoP Mumbai
  participant S as Shield PoP Singapore
  participant O as Origin in Virginia
  U->>E: GET /img/42.jpg?w=800
  E->>E: build cache key, look up
  alt fresh copy at edge
    E-->>U: 200, Age 340, cache HIT
  else miss or expired
    E->>S: GET via warm connection
    alt shield has it
      S-->>E: 200
    else shield misses too
      S->>O: GET (or conditional GET with ETag)
      O-->>S: 200 or 304, Cache-Control max-age=86400
      S-->>E: 200
    end
    E->>E: store under the cache key
    E-->>U: 200, cache MISS
  end
```

Notice the three tiers and that only one of them talks to the origin. The edge and shield both store the response; the `Age` header tells the client how long it has been cached, and the cache-status header (`X-Cache`, or the standard `Cache-Status` field from RFC 9211) tells you which tier answered, which is the first thing to check when debugging. When an expired copy has an `ETag`, the fetch can be a **conditional request**: the origin answers `304 Not Modified` with no body if nothing changed, and the edge extends the copy's lifetime cheaply.

### Pull and push

Most CDNs are **pull** CDNs: the edge fetches from the origin on the first request and caches according to headers. Nothing must be uploaded in advance, which suits large or changing catalogues; the first request in each region is slower. A **push** CDN (or the "storage" products many CDNs offer) has you upload content to the provider ahead of time; nothing touches your origin at request time, which suits large, rarely changing files such as software downloads, at the cost of managing uploads and storage. Pulling from an object-storage bucket gives most of push's benefits with pull's simplicity, and is the common modern arrangement.

### The cache key

By default a cache key is roughly the scheme, host, path and full query string. Two requests with the same key share one stored response; two requests with different keys are cached separately even if the origin would have returned identical bytes. Getting the key wrong fails in one of two directions:

- **Too broad**: the key ignores something that changes the response, so one user's response is served to another. Ignoring the `Accept-Language` header on a page that is translated serves French to English readers. Ignoring the session cookie on a personalised page serves one person's account page to everyone: a data leak.
- **Too narrow**: the key includes something that does not change the response, so identical content is stored many times and the hit ratio collapses. Tracking parameters (`utm_source=…`), parameter order (`?a=1&b=2` versus `?b=2&a=1`), random cache-busters and full `User-Agent` strings are the usual culprits.

The `Vary` response header tells caches which request headers are part of the key: `Vary: Accept-Encoding` stores gzip and Brotli variants separately, which is correct and cheap. `Vary: User-Agent` stores a copy per browser build string, of which there are thousands.

The simulation below sends 100,000 requests for 200 product images, with realistic noise: half the requests order the query parameters differently, 30% carry one of 40 marketing tracking parameters, and clients send 300 distinct `User-Agent` strings. It counts distinct cache entries and the hit ratio of an infinitely large cache under four key designs.

```js title="cachekey.js"
// The same 200 product images requested 100,000 times. Clients add tracking parameters,
// order query parameters differently, and send many User-Agent strings. How the CDN builds
// its cache key decides whether these count as one object or thousands.
function rng(seed) {
  return () => {
    seed |= 0; seed = (seed + 0x6D2B79F5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const rand = rng(8);
const pickFrom = a => a[Math.floor(rand() * a.length)];
const campaigns = Array.from({ length: 40 }, (_, i) => `utm_source=mail${i}`);
const agents = Array.from({ length: 300 }, (_, i) =>
  `Mozilla/5.0 (${i % 3 === 0 ? 'iPhone' : i % 3 === 1 ? 'Android' : 'Windows'}) build/${i}`);
const requests = [];
for (let i = 0; i < 100_000; i++) {
  const img = Math.floor(200 * rand() ** 2);            // some images far more popular
  const params = [`w=${pickFrom([400, 800])}`, 'fmt=webp'];
  if (rand() < 0.5) params.reverse();                    // same params, different order
  if (rand() < 0.3) params.push(pickFrom(campaigns));    // marketing links add tracking
  requests.push({ url: `/img/${img}.jpg?${params.join('&')}`, ua: pickFrom(agents) });
}
const deviceClass = ua => /iPhone|Android/.test(ua) ? 'mobile' : 'desktop';
const normalise = url => {
  const [path, q] = url.split('?');
  const kept = q.split('&').filter(p => !p.startsWith('utm_')).sort();
  return `${path}?${kept.join('&')}`;
};
const keyFns = {
  'full URL + Vary: User-Agent': r => `${r.url}|${r.ua}`,
  'full URL': r => r.url,
  'sorted, tracking params removed': r => normalise(r.url),
  'normalised + device class': r => `${normalise(r.url)}|${deviceClass(r.ua)}`,
};
for (const [name, fn] of Object.entries(keyFns)) {
  const seen = new Set(); let hits = 0;
  for (const r of requests) { const k = fn(r); if (seen.has(k)) hits++; else seen.add(k); }
  console.log(`${name.padEnd(31)} | distinct keys ${String(seen.size).padStart(6)} | ` +
    `hit ratio ${(100 * hits / requests.length).toFixed(1)}%`);
}
```

```output
full URL + Vary: User-Agent     | distinct keys  85141 | hit ratio 14.9%
full URL                        | distinct keys  18058 | hit ratio 81.9%
sorted, tracking params removed | distinct keys    400 | hit ratio 99.6%
normalised + device class       | distinct keys    800 | hit ratio 99.2%
```

The same 400 distinct responses (200 images at two widths) turn into 85,141 cache entries when the key includes the `User-Agent`, and the hit ratio is 14.9%: most requests are effectively uncached. Keying on the raw URL is better but still stores 18,058 entries because of parameter order and tracking tags. **Normalising** the key (sorting parameters and dropping known tracking ones) reaches the ideal of 400 entries and a 99.6% hit ratio. If the origin really does serve different images to phones, adding a coarse **device class** (two values) instead of the raw `User-Agent` costs only 0.4 points. In a real CDN with limited space per PoP and TTLs, a fragmented key does even worse, because the extra variants also evict each other.

Most CDNs let you configure exactly which query parameters, headers and cookies enter the key (CloudFront calls this a cache policy; Fastly and Cloudflare offer similar controls or edge code). The rule: **include everything that changes the response, nothing else**, and normalise what you include.

### Protecting the origin

If the origin is reachable directly, attackers and misconfigured clients can bypass the CDN, its caching and its protections. Restrict the origin to the CDN: for a bucket origin, use the provider's origin access control so only the CDN can read it; for a load-balancer origin, allow only the CDN's published address ranges, require a secret header the CDN adds, or use mutual TLS between CDN and origin ([[c4-mtls]]). CDNs also put a **web application firewall (WAF)** and DDoS absorption at the edge, so malicious traffic is filtered in hundreds of locations before it can concentrate on your servers.

```quiz
Q: After a CDN rollout, the hit ratio for product images is only 30%, even though there are only 5,000 images and they rarely change. The origin sets Cache-Control: public, max-age=86400 and Vary: User-Agent, and marketing emails link to images with utm_ parameters. What should you change first?
- [ ] Increase max-age to one year
- [ ] Add more PoPs
- [x] Remove Vary: User-Agent (or reduce it to a small device class) and exclude tracking parameters from the cache key
- [ ] Switch from a pull CDN to a push CDN
> The TTL is already a day, so expiry is not the problem; the key is. Varying on the full User-Agent splits each image into hundreds of variants, and tracking parameters split them again, so most requests look new to the edge. Fixing the key brings 5,000 images back to about 5,000 cache entries per PoP. A longer TTL or more PoPs does nothing for fragmented keys, and push versus pull changes how content arrives, not how keys are built.
```

## TTL, Invalidation & Versioned Assets {#d5-cdn-ttl-invalidation}

A CDN must know how long a cached response stays valid and how to get rid of it early when content changes. There are three tools: a **TTL** set through HTTP headers, an explicit **purge** (also called invalidation) through the CDN's API, and **versioned URLs** that make invalidation unnecessary by giving each version of a file its own address. Production sites use all three, each for a different kind of content.

### TTLs through headers

The origin tells caches how long a response is fresh with `Cache-Control`:

- `max-age=N`: fresh for N seconds in any cache, browsers included.
- `s-maxage=N`: overrides `max-age` for **shared** caches such as CDNs and proxies, letting you cache at the edge for an hour while browsers keep it for a minute. Some CDNs also honour a CDN-only header (`CDN-Cache-Control`, standardised in RFC 9213, or the older `Surrogate-Control`), which is stripped before the response reaches the browser.
- `public` / `private`: `private` forbids shared caches from storing the response at all; it may still be cached in the user's own browser.
- `no-cache`: may be stored but must be **revalidated** with the origin before each use (a conditional request answered with `304` when unchanged). `no-store`: must not be stored anywhere.
- `stale-while-revalidate=N` and `stale-if-error=N` (RFC 5861): permission to serve an expired copy for N more seconds while fetching a new one in the background, or while the origin is failing.
- `immutable`: tells browsers not to revalidate even on reload, for content that never changes under that URL.

CDNs usually let you override or set defaults for TTLs in their configuration, but keeping the policy in origin headers keeps it next to the code that knows what the content is. The detailed semantics of each directive are covered in [[c4-cache-control]].

### TTL versus purge, measured

The simulation follows one news article read 20 times a second at one edge for six hours, edited twelve times. It compares TTL-only caching at three TTLs with a one-day TTL plus a purge on every edit that takes 5 seconds to reach the edge.

```js title="freshness.js"
// A news article is read 20 times per second at one edge for 6 hours and edited 12 times
// at fixed times. Compare TTL-only caching with long TTLs plus a purge on every edit.
// A purge takes 5 seconds to reach the edge (propagation is not instant).
const RATE = 20, HOURS = 6, END = HOURS * 3600;
const edits = Array.from({ length: 12 }, (_, i) => 1000 + i * 1700);   // edit times, seconds
const versionAt = t => edits.filter(e => e <= t).length;               // origin's version
function run(label, ttl, purgeDelay) {
  let cached = null;                    // { version, expiresAt }
  let fetches = 0, stale = 0, worst = 0;
  const purges = purgeDelay === null ? [] : edits.map(e => e + purgeDelay);
  let nextPurge = 0;
  for (let i = 0; i < END * RATE; i++) {
    const t = i / RATE;
    while (nextPurge < purges.length && purges[nextPurge] <= t) { cached = null; nextPurge++; }
    if (!cached || t >= cached.expiresAt) {
      cached = { version: versionAt(t), expiresAt: t + ttl }; fetches++;
    }
    const current = versionAt(t);
    if (cached.version < current) {
      stale++;
      worst = Math.max(worst, t - edits[cached.version]);   // seconds since the missed edit
    }
  }
  console.log(`${label.padEnd(24)} | origin fetches ${String(fetches).padStart(5)} | ` +
    `stale responses ${String(stale).padStart(6)} | worst staleness ${worst.toFixed(0)} s`);
}
run('TTL 30 s', 30, null);
run('TTL 5 min', 300, null);
run('TTL 1 h', 3600, null);
run('TTL 1 day + purge', 86_400, 5);
```

```output
TTL 30 s                 | origin fetches   720 | stale responses   2400 | worst staleness 20 s
TTL 5 min                | origin fetches    72 | stale responses  24000 | worst staleness 200 s
TTL 1 h                  | origin fetches     6 | stale responses 338000 | worst staleness 3400 s
TTL 1 day + purge        | origin fetches    13 | stale responses   1200 | worst staleness 5 s
```

TTL-only caching forces a choice. A 30-second TTL keeps staleness to at most 30 seconds (20 here, because of where the edits fell) but costs 720 origin fetches for one article at one edge; multiply by thousands of articles and hundreds of PoPs. A one-hour TTL needs only 6 fetches but serves the old version for up to 3,400 seconds after an edit, 338,000 wrong responses. A long TTL **plus a purge on publish** gets the best of both: 13 fetches (the first load plus one after each edit) and staleness bounded by purge propagation, 5 seconds here. That is why content-management systems hook publishing to the CDN's purge API.

### Purging in practice

CDNs offer purges by exact URL, by prefix or wildcard, and on some products by **tag**: the origin labels responses with tags (`Surrogate-Key: article-981 author-12`, or `Cache-Tag` on some platforms), and one purge of `author-12` removes every page that mentions that author, without knowing their URLs. Practical points:

- **Propagation is not instant.** Depending on the provider and product, a purge reaches all PoPs in well under a second to a few minutes. Your freshness bound includes it.
- **Purges can cost money and have rate limits.** Some providers charge per invalidated path beyond a monthly allowance or limit concurrent invalidations. Design so that routine releases do not need mass purges.
- **Purge everything is a cold start.** Every PoP misses at once and the origin receives the full request rate. Prefer targeted purges; if you must purge widely, do it off-peak with shielding in place.
- **Soft purge** (offered by some CDNs) marks content stale instead of deleting it, so it can still be served under `stale-while-revalidate` or `stale-if-error` while fresh copies are fetched. It avoids a miss storm.

### Versioned assets: never invalidate at all

For static build output (JavaScript bundles, CSS, fonts, images), the best invalidation is none. Build tools put a hash of the file's content in its name: `app.3f9a1c.js`. A changed file gets a new name, so the old URL's content **never changes** and can be cached essentially forever with `Cache-Control: public, max-age=31536000, immutable`. The HTML page that references these files is the only thing that must change on deploy, and it gets a short TTL (or `no-cache` with revalidation, or a purge on deploy).

This creates a **deploy-order rule**: upload new hashed assets to the origin *before* publishing HTML that references them, and keep old assets available for a while after. Otherwise a user can receive new HTML that points at a bundle the origin does not yet have, or old HTML, still cached in a browser, pointing at a bundle you deleted. Keeping a few previous releases' assets in the bucket costs little and removes a whole class of broken-page incidents.

| Content | Strategy | Example header | Staleness | Origin cost |
|---|---|---|---|---|
| Hashed JS, CSS, fonts, build images | Versioned URL, cache forever | `public, max-age=31536000, immutable` | None (new URL per version) | One fetch per PoP per version |
| HTML pages that reference assets | Short TTL or revalidate, purge on deploy | `public, s-maxage=60, max-age=0, stale-while-revalidate=300` | Seconds to a minute | Frequent but cheap revalidations |
| Articles and product pages | Long edge TTL + purge or tag purge on change | `s-maxage=86400` + `Surrogate-Key: product-42` | Purge propagation | Low |
| User uploads under immutable keys | Versioned key, long TTL | `public, max-age=31536000, immutable` | None | Low |
| Private or per-user responses | Not cached at the edge | `private, no-store` or `private, max-age=0` | Not applicable | Every request |

```quiz
Q: A team deploys a single-page app by overwriting /app.js and /index.html in the origin bucket, both cached with max-age=3600. After each deploy, some users get a blank page for up to an hour. What is the cause, and what is the standard fix?
- [ ] The CDN is serving corrupted files; purge everything after each deploy
- [x] Caches hold mismatched versions of index.html and app.js; use content-hashed asset names cached immutably, a short TTL or revalidation for index.html, and upload assets before the HTML
- [ ] The bucket is eventually consistent; wait a minute before deploying the HTML
- [ ] Browsers ignore max-age for JavaScript; set no-store on app.js
> Overwriting both files under the same names means some caches (edge or browser) hold the new index.html with the old app.js, or the reverse, until each copy's hour runs out, and the mismatched pair fails. Hashed file names make each bundle version its own immutable URL, so any HTML version finds exactly the code it was built with; only the small HTML file needs a short TTL. Purging everything shortens the window but causes a miss storm and still races with browser caches. S3 has been strongly consistent since 2020, and no-store on the bundle throws away the main benefit of the CDN.
```

## Static vs Dynamic Content Caching {#d5-static-dynamic-cdn}

**Static content** is the same for every user and changes only when you deploy or publish: images, scripts, stylesheets, fonts, downloads, video segments. **Dynamic content** is generated per request: personalised pages, search results, API responses, anything depending on who is asking or on data that changes constantly. Static content is the CDN's natural workload. Dynamic content is more nuanced: some of it can be cached for a short time, some can be cached in parts, and the rest still benefits from the CDN's network even when nothing is cached.

### Static content and media

Static files are cached with long TTLs and versioned names, as above. Two kinds deserve a note:

- **Video streaming.** Modern streaming (HLS and MPEG-DASH) splits each video into segments of a few seconds at several bitrates, each a separate small file listed in a manifest. Segments are immutable and highly cacheable; manifests for live streams change every few seconds and get TTLs of about one segment duration. This design is what lets a CDN deliver a live event to millions of viewers: each PoP fetches each segment once ([[d10-youtube]]).
- **Images in many sizes.** Rather than pre-generating every size, many sites use an image service at or behind the CDN that resizes on request (`/img/42.jpg?w=400&fmt=webp`) and caches each variant, which makes key normalisation (allowed widths, format) important.

### Caching dynamic responses

Dynamic does not always mean uncacheable. Ask two questions about each response: *is it the same for many users?* and *how stale may it be?*

- **Public dynamic data** (a product's price and stock badge, a sports score, a search for a popular term) is the same for everyone at a given moment. Caching it for even **1 to 5 seconds** ("micro-caching") collapses thousands of identical requests per second into one origin request per PoP per few seconds, with staleness users rarely notice.
- **Per-segment data** (a page that differs only by country or language) is cached with that dimension in the key: `Vary: Accept-Language`, or a normalised country header the CDN adds.
- **Per-user data** (account pages, carts, inboxes) must not be cached in shared caches. Mark it `Cache-Control: private` or `no-store` and make sure the CDN respects it.

**Page composition** turns mostly-public pages into mostly-cached pages. The page shell (layout, navigation, article body) is cached for everyone, and the small personal parts (the user's name, cart count, recommendations) are fetched separately by the browser from an uncached API, or assembled at the edge from fragments (Edge Side Includes, ESI, is an older markup standard for this; edge compute is the modern way, covered below).

### The leak to avoid

The most damaging CDN incident is a cached personalised response. The typical path: an API endpoint returns account details, the origin sends no `Cache-Control` header, and a CDN rule configured to "cache everything under `/api/`" stores the first user's response and serves it to everyone. Defences in depth:

- The origin sends explicit `Cache-Control: private, no-store` on every authenticated response, rather than relying on defaults.
- CDN rules do not cache responses to requests that carry an `Authorization` header or session cookie, nor responses that set cookies (`Set-Cookie`), unless an explicit allow rule says so.
- Cookies are excluded from the cache key *and* forwarded to the origin only for paths that need them.
- Monitoring alerts on cache hits for paths that should never be cached.

Web cache deception and cache poisoning attacks exploit the same gaps: tricking a CDN into caching a private page under a public-looking URL, or into storing a response influenced by an unkeyed header. Strict path rules and keying every header that affects the response close both.

### Dynamic acceleration without caching

Even a response that is never cached is usually faster through a CDN: TLS terminates near the user, the edge keeps long-lived, pre-warmed connections to the origin, providers route edge-to-origin traffic over their own backbone or optimised paths, and HTTP/2 or HTTP/3 to the user multiplexes requests. The CDN also filters attacks before they reach you. That is why APIs and logged-in pages are routed through CDNs too, with caching off.

| Content | Same for many users? | Acceptable staleness | Edge treatment | Origin load |
|---|---|---|---|---|
| Hashed assets, video segments | Yes | Never changes | Cache forever | Near zero |
| Article, product page | Yes | Minutes, or purge on change | Long TTL + purge | Low |
| Price, stock, scores, trending | Yes | Seconds | Micro-cache 1–5 s, stale-while-revalidate | One request per PoP per few seconds |
| Page by country or language | Per segment | Minutes | Key on the segment | Low |
| Account, cart, inbox | No | None | No caching; acceleration only | Every request |
| Writes (POST, PUT, DELETE) | No | Not applicable | Pass through | Every request |

```quiz
Q: A ticketing site's event page shows seats remaining and receives 40,000 requests per second across 50 PoPs when sales open. The count changes constantly. The origin can handle 2,000 requests per second for this page. Which approach fits?
- [ ] Mark the page no-store, since the data is dynamic
- [x] Cache the page publicly at the edge for about 2 seconds with stale-while-revalidate and request collapsing, so each PoP asks the origin about once every 2 seconds
- [ ] Cache it for 1 hour and purge on every seat sale
- [ ] Cache a copy per user so everyone sees accurate counts
> With a 2-second edge TTL, 50 PoPs send roughly 50 / 2 = 25 origin requests per second, far below the 2,000 limit, and the displayed count is at most a couple of seconds old, which users accept because the actual purchase re-checks availability at the origin. no-store sends all 40,000 requests to the origin. Purging on every sale means thousands of purges per second and constant misses. Per-user copies have the same freshness problem and destroy the hit ratio.
```

## Origin Shielding & CDN Failure Fallback {#d5-cdn-fallback}

A CDN protects the origin only as long as it absorbs requests. **Origin shielding** adds a middle caching tier so that misses from many edges are combined before they reach the origin. **Failure fallback** is everything that keeps users served when the origin, a PoP or the CDN itself fails: serving stale copies, failing over to a secondary origin, and steering traffic to another CDN. This section covers both, because they are two halves of the same goal: the origin should see a small, steady trickle of requests, and its failure should not become the users' failure.

### Why many edges hurt the origin

Each PoP has its own cache. An object requested once an hour in each of 300 cities is a miss in each of them, so the origin serves it 300 times an hour, even though from the origin's point of view nothing changed. The more PoPs a CDN has, the better its latency and the more often the long tail of content misses somewhere. **Tiered caching** fixes this: edges that miss ask a **shield** (also called a mid-tier, regional edge cache or parent), a larger cache in a location near the origin, and only the shield's misses reach the origin. CloudFront's regional edge caches and Origin Shield, Fastly's shielding and Cloudflare's Tiered Cache are implementations of the idea.

Shields also perform **request collapsing**: when many requests for the same uncached object arrive at once, the shield sends one request to the origin and answers all of them from it. That is the CDN-scale version of single-flight from [[d5-cache-stampede]], and it is what saves the origin when a new video goes viral or a purge empties every edge.

```mermaid title="Tiered caching with an origin shield"
flowchart LR
  U1["Users, Mumbai"] --> E1["Edge Mumbai"]
  U2["Users, Tokyo"] --> E2["Edge Tokyo"]
  U3["Users, Frankfurt"] --> E3["Edge Frankfurt"]
  U4["Users, Sao Paulo"] --> E4["Edge Sao Paulo"]
  E1 -->|miss| SH["Shield near origin"]
  E2 -->|miss| SH
  E3 -->|miss| SH
  E4 -->|miss| SH
  SH -->|"miss, collapsed"| O[("Origin")]
```

What to notice: four edges, one path to the origin. However many PoPs miss an object, the origin sees at most one request for it per shield TTL.

The simulation below sends 600,000 requests for 20,000 objects to 30 PoPs of uneven size over an hour, with a 10-minute TTL, with and without a shield.

```js title="shield.js"
// 30 edge PoPs serve 600,000 requests for 20,000 objects (Zipf popularity) over one hour.
// Each PoP caches what it fetched for a 10-minute TTL. Without a shield, every PoP miss
// goes to the origin. With a shield, PoP misses go to one regional shield cache first.
function rng(seed) {
  return () => {
    seed |= 0; seed = (seed + 0x6D2B79F5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const POPS = 30, OBJECTS = 20_000, REQUESTS = 600_000, TTL = 600, DURATION = 3600;
const cdf = []; let sum = 0;
for (let i = 1; i <= OBJECTS; i++) { sum += 1 / i; cdf.push(sum); }
function run(withShield) {
  const rand = rng(21);
  const pick = () => {
    const x = rand() * sum; let lo = 0, hi = OBJECTS - 1;
    while (lo < hi) { const m = (lo + hi) >> 1; if (cdf[m] < x) lo = m + 1; else hi = m; }
    return lo;
  };
  const edge = Array.from({ length: POPS }, () => new Map());   // object -> expiresAt
  const shield = new Map();
  let edgeHits = 0, shieldHits = 0, origin = 0;
  for (let i = 0; i < REQUESTS; i++) {
    const t = i * DURATION / REQUESTS;
    const pop = Math.floor(rand() * rand() * POPS);   // some PoPs are much busier than others
    const obj = pick();
    if ((edge[pop].get(obj) ?? -1) > t) { edgeHits++; continue; }
    if (withShield && (shield.get(obj) ?? -1) > t) {
      shieldHits++;
    } else {
      origin++;
      if (withShield) shield.set(obj, t + TTL);
    }
    edge[pop].set(obj, t + TTL);
  }
  const pct = n => (100 * n / REQUESTS).toFixed(1) + '%';
  console.log(`${withShield ? 'with shield   ' : 'without shield'} | edge hit ${pct(edgeHits)} | ` +
    `shield hit ${pct(shieldHits)} | origin fetches ${origin} (${pct(origin)}), ` +
    `${(origin / DURATION).toFixed(1)}/s`);
}
run(false);
run(true);
```

```output
without shield | edge hit 63.4% | shield hit 0.0% | origin fetches 219480 (36.6%), 61.0/s
with shield    | edge hit 63.4% | shield hit 25.4% | origin fetches 66888 (11.1%), 18.6/s
```

The edges' own hit ratio is the same in both runs (63.4%), because the shield does not change what each PoP stores. But 25.4% of all requests were edge misses that the shield answered, so origin fetches fall from 219,480 to 66,888, about **3.3 times fewer**, from 61 to under 19 per second. The cost is a slightly longer path for edge misses and some extra cache storage. Shields pay off most for long-tail content and many PoPs; for a few very hot objects that every PoP already holds, they change little.

### When the origin fails

Without a fallback, an origin outage turns into a user outage as soon as cached copies expire. The CDN has three main ways to keep serving:

- **Serve stale on error.** If a response was cached with `stale-if-error` (or the CDN is configured to serve stale content when the origin returns 5xx errors or times out), the edge keeps serving the expired copy instead of an error. Users see slightly old content rather than a failure.
- **Fail over to a secondary origin.** Origin groups (CloudFront), backup origins or load-balancing pools let the CDN retry a failed request against another origin: a replica bucket in another region, a standby deployment, or a static "degraded mode" site.
- **Serve a friendly error page from the edge**, cached long in advance, for whatever cannot be served at all.

The simulation runs an edge serving 100 requests per second for 2,000 pages with a 60-second TTL; the origin is down for ten minutes in the middle of the hour.

```js title="outage.js"
// An edge serves 100 requests/s for 2,000 pages (Zipf popularity) with a 60-second TTL.
// The primary origin is down from t = 1,800 s to t = 2,400 s. What do users get?
function rng(seed) {
  return () => {
    seed |= 0; seed = (seed + 0x6D2B79F5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const PAGES = 2000, RATE = 100, TTL = 60, END = 3600, DOWN = [1800, 2400];
const cdf = []; let sum = 0;
for (let i = 1; i <= PAGES; i++) { sum += 1 / i; cdf.push(sum); }
function run(label, { staleIfError, secondary }) {
  const rand = rng(4);
  const cache = new Map();             // page -> { storedAt }
  const out = { fresh: 0, stale: 0, secondary: 0, errors: 0 };
  for (let i = 0; i < END * RATE; i++) {
    const t = i / RATE;
    const x = rand() * sum; let lo = 0, hi = PAGES - 1;
    while (lo < hi) { const m = (lo + hi) >> 1; if (cdf[m] < x) lo = m + 1; else hi = m; }
    const entry = cache.get(lo);
    if (entry && t < entry.storedAt + TTL) { out.fresh++; continue; }
    const originUp = t < DOWN[0] || t >= DOWN[1];
    if (originUp) { cache.set(lo, { storedAt: t }); out.fresh++; continue; }
    if (secondary) { cache.set(lo, { storedAt: t }); out.secondary++; continue; }
    if (staleIfError && entry && t < entry.storedAt + TTL + staleIfError) { out.stale++; continue; }
    out.errors++;                      // 502/504 to the user
  }
  const during = (DOWN[1] - DOWN[0]) * RATE;
  console.log(`${label.padEnd(30)} | errors ${String(out.errors).padStart(5)} ` +
    `(${(100 * out.errors / during).toFixed(1)}% of outage traffic) | stale ${out.stale} | ` +
    `from secondary ${out.secondary}`);
}
run('no fallback', {});
run('stale-if-error 1 day', { staleIfError: 86_400 });
run('failover to secondary origin', { secondary: true });
```

```output
no fallback                    | errors 58215 (97.0% of outage traffic) | stale 0 | from secondary 0
stale-if-error 1 day           | errors     0 (0.0% of outage traffic) | stale 58215 | from secondary 0
failover to secondary origin   | errors     0 (0.0% of outage traffic) | stale 0 | from secondary 9577
```

With no fallback, 97% of requests during the outage fail: once each page's 60-second TTL runs out, every request for it errors. With `stale-if-error`, every page that had been cached before the outage keeps being served, here all of them, because the popular pages had all been requested in the first half hour; a page never cached before the outage would still fail. With a secondary origin, the 9,577 requests that needed the origin are answered from the standby and users get fresh content, but only if the secondary has current data and enough capacity for the full miss traffic. Most production setups combine the two: stale serving for continuity, failover for freshness.

### When the CDN fails

CDNs are very reliable, but they have had global incidents, usually from a bad configuration or software release pushed to every PoP at once. Options, from cheapest to most robust:

- **A tested bypass.** A runbook and DNS record to send traffic straight to the origin. The origin must then absorb the full request rate, which at a 99.5% hit ratio is 200 times its normal load, so this works only for low-traffic sites or with origin-side caching and rate limits.
- **Multi-CDN.** Two providers serve the same hostnames; DNS steering (with health checks and short TTLs) sends users to the healthy one or splits traffic between them. It requires keeping configuration, cache keys, TLS certificates, purges and logs consistent across two products, which is real ongoing work, so it is mainly used by large sites where an hour of outage costs more than that work.

Two smaller failure modes are worth knowing: a **misconfiguration that bypasses the cache** (a new header in the key, a rule marking everything uncacheable) quietly sends 100% of traffic to the origin, so alert on hit ratio and origin request rate, not only on errors; and **expired TLS certificates at the edge** take a site down as completely as an outage, so automate renewal and alert on expiry ([[c4-cert-operations]]).

```quiz
Q: A site's origin can handle 3,000 requests per second. Its CDN has 200 PoPs and a 99% edge hit ratio on 400,000 requests per second. An engineer purges everything during peak to fix one wrong image. What is the likely result, and what would have avoided it?
- [ ] No impact, because the CDN serves stale copies during a purge
- [ ] A small rise in origin traffic, since only one image changed
- [x] Every PoP misses at once, origin traffic jumps from about 4,000 to hundreds of thousands of requests per second and it falls over; a targeted URL or tag purge (ideally a soft purge) and an origin shield with request collapsing avoid it
- [ ] The CDN rejects the purge because it is too large
> Before the purge the origin saw 1% of 400,000 = 4,000 requests per second, already above its 3,000 capacity (which itself needs fixing). After purging everything, each of 200 PoPs must re-fetch every object it serves, so in the first moments nearly all requests miss. A hard purge removes the copies, so nothing stale is left to serve. Purging only the wrong image's URL or tag touches one object; a soft purge keeps it servable while refetching; a shield collapses 200 PoP misses per object into one origin request.
```

## Edge Compute & Personalization {#d5-edge-compute}

**Edge compute** runs your code inside the CDN's PoPs, on the request path, before or after the cache. Instead of only storing and forwarding responses, the edge can inspect and rewrite requests, make routing decisions, assemble responses from cached parts and personalise them, all within a few milliseconds of the user. Examples include Cloudflare Workers, Fastly Compute, CloudFront Functions and Lambda@Edge, Akamai EdgeWorkers, and the edge functions of hosting platforms such as Vercel and Netlify.

### What runs well at the edge

The edge is good at logic that needs only the request and small amounts of data, and that benefits every request:

- **Request normalisation and routing**: cleaning cache keys, redirecting by country or language, choosing an origin, A/B test assignment, canary routing of a percentage of users to a new deployment.
- **Authentication checks**: verifying a signed token (a JWT, JSON Web Token, or a signed cookie) and rejecting unauthorised requests before they reach the origin, and signing URLs for private media ([[d6-authentication]]).
- **Security and bot filtering**: rate limiting per client, blocking abusive patterns, adding security headers.
- **Response transformation**: resizing images, compressing, injecting headers, rewriting HTML.
- **Personalisation by assembly**: serving a cached template chosen by coarse attributes (country, experiment arm, device class) and filling in a few per-user details from a cookie or a small fetch, so the expensive page stays cacheable.

### Hands-on: personalising without losing the cache

The simulation compares four ways to serve a home page that varies by country (6), experiment arm (2) and the signed-in user's name, for 50,000 page views by 5,000 users. Experiment arms are assigned with a stable hash of the user ID, so a user always sees the same arm and the decision can be made at any edge without a lookup.

```js title="edge.js"
// A home page varies by country (6), experiment arm (2) and the signed-in user's name.
// 50,000 page views from 5,000 users. Compare what reaches the origin when the page is
// rendered at the origin every time, cached per user, or assembled at the edge from a
// cached template per (country, arm) plus a tiny per-user fragment.
function rng(seed) {
  return () => {
    seed |= 0; seed = (seed + 0x6D2B79F5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
function fnv1a(s) {                        // stable hash: the same user always gets one arm
  let h = 0x811c9dc5;
  for (const c of s) { h ^= c.charCodeAt(0); h = Math.imul(h, 0x01000193) >>> 0; }
  return h;
}
const rand = rng(3);
const COUNTRIES = ['IN', 'US', 'DE', 'BR', 'JP', 'GB'];
const users = Array.from({ length: 5000 }, (_, i) => ({
  id: `u${i}`, country: COUNTRIES[Math.floor(rand() * rand() * COUNTRIES.length)],
}));
const views = Array.from({ length: 50_000 }, () => users[Math.floor(users.length * rand() ** 1.5)]);
const arm = u => (fnv1a(u.id) % 100 < 50 ? 'A' : 'B');
const PAGE_KB = 120, FRAGMENT_KB = 2;

function report(label, requests, kb) {
  console.log(`${label.padEnd(26)} | origin requests ${String(requests).padStart(6)} | ` +
    `origin MB ${(kb / 1024).toFixed(0).padStart(5)}`);
}
report('render at origin', views.length, views.length * PAGE_KB);
const perUser = new Set(); let misses = 0;
for (const u of views) if (!perUser.has(u.id)) { perUser.add(u.id); misses++; }
report('cache whole page per user', misses, misses * PAGE_KB);
const templates = new Set(); let tMiss = 0;
for (const u of views) {
  const key = `${u.country}:${arm(u)}`;
  if (!templates.has(key)) { templates.add(key); tMiss++; }
}
report('edge assembly + API call', tMiss + views.length, tMiss * PAGE_KB + views.length * FRAGMENT_KB);
// If the name travels in a signed cookie, the edge fills it in without asking the origin.
report('edge assembly + cookie', tMiss, tMiss * PAGE_KB);
const armA = users.filter(u => arm(u) === 'A').length;
console.log(`templates cached: ${templates.size}; users in arm A: ${armA} of ${users.length}`);
```

```output
render at origin           | origin requests  50000 | origin MB  5859
cache whole page per user  | origin requests   4996 | origin MB   585
edge assembly + API call   | origin requests  50012 | origin MB    99
edge assembly + cookie     | origin requests     12 | origin MB     1
templates cached: 12; users in arm A: 2497 of 5000
```

Rendering everything at the origin costs 50,000 full renders, about 5.9 GB of page data from the origin. Caching whole pages per user cuts that to one render per user (4,996) but stores 5,000 copies of nearly identical pages per PoP, has a hit ratio limited by how often each user returns, and in a real system each copy would also expire and need invalidating whenever any part changes. Edge assembly caches only **12 templates** (6 countries × 2 arms). If the per-user part comes from a small origin API, origin requests stay high but bytes drop sixty-fold, to 99 MB, because each call returns 2 KB instead of 120 KB. If the user's display name travels in a signed cookie that the edge can verify and read, the origin serves only the 12 template fills. The stable hash splits users evenly (2,497 of 5,000 in arm A) without any shared state, which is what makes assignment at hundreds of independent edges possible.

### Limits to design around

Edge platforms are deliberately constrained, and the constraints shape what belongs there:

- **Short CPU budgets and small memory.** Typically milliseconds to tens of milliseconds of CPU per request and tens to a few hundred megabytes of memory, varying by product and plan. CloudFront Functions, for instance, is limited to very lightweight header and URL manipulation; Lambda@Edge and Workers allow more. Heavy rendering or computation belongs at the origin.
- **Data is far away or eventually consistent.** Your database lives in one region, so a database query from an edge in Sydney to a primary in Virginia is slower than doing the whole request at the origin. Edge key-value stores replicate data to PoPs but are generally eventually consistent, with updates taking seconds or longer to spread. Strongly consistent edge state exists (Cloudflare Durable Objects, for example) but places each object in one location. Keep edge logic to data that is in the request, in signed tokens, or tolerant of staleness, such as configuration and feature flags.
- **Every PoP runs your code.** A bug ships everywhere at once. Deploy edge code with the same staged rollouts, tests and fast rollback as anything else.
- **Vendor lock-in.** Runtimes, APIs and limits differ between providers, which makes multi-CDN harder when the edge holds real logic.

A useful test: put logic at the edge when it makes the response cacheable, stops bad requests early, or needs only what the request carries. Keep it at the origin when it needs the database, strong consistency or significant computation.

```quiz
Q: A team wants to move their checkout API, which reads cart items from a PostgreSQL primary in Virginia and writes orders, into edge functions to make it faster for users in Asia. What is the main problem?
- [ ] Edge functions cannot make outbound HTTP requests
- [x] Each database round trip now crosses from the Asian edge to Virginia, so a checkout with several queries becomes slower, and the writes still need the single primary; the edge helps only with TLS termination and early validation
- [ ] Edge functions cannot read cookies
- [ ] Checkout pages are static content
> Moving code closer to the user only helps if its data moves too. Checkout makes several round trips to a primary database in one region; from an edge in Singapore each costs about 200 ms instead of about 1 ms from an app server in Virginia, so the request gets slower. The right split is to terminate TLS and validate tokens at the edge, then forward the request over the CDN's warm connection to the origin, which talks to its nearby database.
```

## Worked example: CDN design for a global news and video site

**Requirements.** 100 million monthly users worldwide; articles, images and on-demand plus live video; breaking-news edits must appear within 10 seconds; logged-in users see their name and saved articles; the origin (an API cluster in one region and an object-storage bucket for media) can serve 5,000 requests per second; the site must stay readable if the origin fails.

**Estimates** (from the earlier calculation): 1,000,000 requests per second at peak and about 480 Gbit/s from the edges; a 99.5% hit ratio is needed to keep the origin under 5,000 requests per second.

**Design.**

```mermaid title="CDN layout for a news and video site"
flowchart LR
  U["Users worldwide"] --> E["Edge PoPs: TLS, WAF, edge functions"]
  E --> SH["Origin shield"]
  SH -->|"/assets, /media, /video"| B[("Media bucket, CDN-only access")]
  SH -->|"/ and /article pages"| API["Web and API origin"]
  E -->|"/api/me, no caching"| API
  CMS["CMS publish"] -->|"tag purge"| E
  API --> DB[("Database")]
```

Notice that the personal API path bypasses the shield and the cache entirely, while everything shared goes through both cache tiers.

| Path | Cache-Control (from origin) | Key | Freshness mechanism |
|---|---|---|---|
| `/assets/*.{hash}.js`, `.css` | `public, max-age=31536000, immutable` | Path only | Versioned names |
| `/media/{id}/{size}.webp` | `public, max-age=31536000, immutable` | Path, allowed widths | Immutable keys; new key on re-upload |
| `/video/{id}/{bitrate}/seg-{n}.m4s` | `public, max-age=31536000, immutable` | Path | Immutable segments |
| `/live/{id}/manifest.m3u8` | `public, s-maxage=2, stale-while-revalidate=4` | Path | Short TTL ≈ segment length |
| `/article/{slug}` | `public, s-maxage=86400, max-age=60, stale-if-error=86400` + `Surrogate-Key: article-{id}` | Path, country | Tag purge on publish, propagation within seconds |
| `/` (home page) | `public, s-maxage=10, stale-while-revalidate=30, stale-if-error=86400` | Path, country, arm | 10-second micro-cache |
| `/api/me`, `/api/saved` | `private, no-store` | Not cached | Always origin |

**Personalisation.** The home and article pages are cached per country and experiment arm. An edge function verifies the session cookie's signature, assigns the experiment arm by hashing the user ID, and inserts the user's display name from the signed cookie; the saved-articles list loads from `/api/saved` in the browser.

**Breaking news.** The content-management system purges the article's tag and the home page on publish; with purge propagation of a few seconds and the home page's 10-second micro-cache, edits appear within the 10-second requirement.

**Failure.** Shared pages carry `stale-if-error` for a day, so an origin outage leaves the site readable with slightly old content; the media bucket is replicated to a second region configured as a failover origin; the CDN's error page covers anything else. Alerts fire on hit ratio below 99%, origin requests above 4,000 per second, and certificate expiry within 21 days.

## Failure walkthroughs

### The origin API goes down at peak

1. Cached pages keep being served while fresh. As their TTLs expire, the edge tries the origin, gets errors or timeouts, and serves the stale copy under `stale-if-error`.
2. Personalised API calls fail; the page shell renders without the user's saved list, and the browser shows a retry message for that panel.
3. Pages never cached before the outage get the edge's error page.
4. When the origin recovers, the shield's request collapsing turns the refresh of thousands of expired pages into one origin request per page.

### A bad deploy sets `Cache-Control: public` on `/api/me`

1. The first user's account response is cached at their edge and served to the next users who hit that edge: a privacy incident.
2. Detection: an alert on cache hits for paths that must never hit, or user reports.
3. Response: disable caching for the path with a CDN rule (which does not depend on the origin's headers), purge the path everywhere, roll back the deploy, and assess which users saw which data.
4. Prevention: CDN rules that refuse to cache authenticated requests regardless of origin headers, and tests that assert headers on private endpoints.

### One PoP fails

1. With anycast, routers withdraw its route and users reach the next nearest PoP within seconds; with DNS steering, the CDN stops returning that PoP and resolvers move as records expire.
2. Users in that city see higher latency, and the next PoP's cache is colder for their content, so the shield absorbs extra misses briefly.
3. No action is needed from you; this is the CDN's job, and it is why a CDN improves availability as well as latency.

### A purge-all during peak empties every edge

1. All PoPs miss on their next request for every object.
2. Without a shield, origin traffic jumps from 0.5% to nearly 100% of requests and the origin saturates; with a shield and collapsing, the origin sees roughly one request per distinct object, which may still be large but is bounded.
3. Recovery: rate-limit at the origin, serve stale where the CDN still has soft-purged copies, and let caches refill. Prevention: targeted and soft purges only, and a runbook that requires approval for full purges.

## In real systems

- **Cloudflare** runs an anycast network with caching, WAF, DDoS protection, Tiered Cache, and Workers for edge compute, with KV and Durable Objects for edge data.
- **Amazon CloudFront** uses DNS-based routing to edge locations, regional edge caches and an optional Origin Shield, origin groups for failover, origin access control for S3 buckets, signed URLs and cookies, and two edge-compute tiers (CloudFront Functions and Lambda@Edge) ([[c15-cloudfront]]).
- **Fastly** is known for very fast purges and surrogate-key (tag) purging, shielding, and Fastly Compute running WebAssembly at the edge.
- **Akamai**, one of the oldest CDNs, has a very large number of edge locations, many inside internet service providers' networks.
- **Netflix Open Connect** is a purpose-built CDN: Netflix places its own caching appliances inside internet providers and pre-positions content overnight, a push model, because its catalogue and demand are predictable.
- Large sites such as major news and e-commerce platforms commonly use **multi-CDN** setups with DNS-based traffic steering between providers.

## Trade-offs and alternatives

| Choice | Latency | Freshness / consistency | Cost | Complexity | Failure behaviour | Choose this when |
|---|---|---|---|---|---|---|
| No CDN, single region | High for distant users | Always current | Origin bandwidth for everything | Lowest | Origin outage = full outage | Users are near the origin and traffic is low |
| Pull CDN, TTL only | Low on hits | Up to the TTL | Low | Low | Stale-if-error can mask outages | Content tolerates minutes of staleness |
| Pull CDN + purge / tag purge | Low | Purge propagation | Purge fees at some providers | Moderate | Purge-all risks a miss storm | Content changes unpredictably and must update fast |
| Versioned URLs | Lowest (cache forever) | Exact (new URL per version) | Lowest | Build tooling | Old versions stay valid | Static build assets, user media |
| Push CDN or pre-positioning | Low from the first request | Exact after upload | Storage at the CDN | Upload management | No origin needed at request time | Large, predictable files (downloads, video libraries) |
| Origin shield | Slightly higher on edge misses | Same as edges | Shield traffic charges | Low | Shield becomes a hot path; usually redundant | Many PoPs, long-tail content, fragile origin |
| Multi-CDN | Can pick the best per region | Purges must reach both | Two contracts, duplicate configuration | High | Survives one provider's outage | Downtime is very costly and traffic is large |
| Edge compute | Saves origin round trips | Edge data eventually consistent | Per-request compute | Moderate to high | Bugs deploy everywhere | Logic that needs only request data or keeps pages cacheable |

## Common mistakes

**Caching authenticated responses.** The most serious CDN error. Send explicit `private, no-store` on personal responses and configure the CDN to bypass the cache for authenticated requests regardless.

**Fragmented cache keys.** Raw query strings with tracking parameters, cookies in the key, or `Vary: User-Agent` quietly destroy the hit ratio. Normalise keys and include only what changes the response.

**Overwriting static files in place.** Same-name assets with long TTLs produce mismatched versions after deploys. Use content-hashed names and short TTLs on HTML.

**Purging everything as routine.** It is a cold start for the whole CDN at the worst possible moment. Use targeted, tag or soft purges.

**Leaving the origin open.** If the origin answers anyone, the CDN's caching and WAF can be bypassed. Restrict the origin to the CDN.

**Setting the hit-ratio target without the origin's capacity.** "95% is good" means 50,000 origin requests per second at 1 million requests per second. Derive the target from what the origin can serve.

**Assuming the CDN makes the origin's capacity irrelevant.** Purges, new content, a CDN misconfiguration or a CDN bypass all send real traffic to the origin. Size and protect it for those events.

**Moving database-bound logic to the edge.** It moves the code away from its data. Keep the edge for request-local logic.

## Interview perspective

CDNs appear in nearly every design with users in many regions or with media: "design YouTube", "design Instagram", "design a news site", "how do you make the static assets fast?" A short, correct CDN paragraph with numbers and headers signals experience.

> [!INTERVIEW] What a strong answer sounds like
> "All static assets and media go through a CDN with content-hashed or immutable URLs, cached for a year. HTML is cached at the edge with short TTLs and purged by tag when editors publish, so updates are live within seconds. At a million requests per second the origin can only take 5,000, so I need a 99.5% hit ratio; I'd normalise cache keys, put an origin shield in front of the origin to collapse misses from hundreds of PoPs, and serve stale content if the origin fails. Personal data comes from an uncached API with private, no-store headers; the edge only verifies tokens and picks the experiment arm."

Questions to expect, and what a strong answer covers:

- **"How does a CDN make this faster?"** Short-hop handshakes, cached responses near users, warm connections to origin; latency numbers.
- **"What do you cache, and for how long?"** Per-content-type headers: immutable assets, short-TTL or purged HTML, micro-cached public data, nothing private.
- **"How do you update content that's cached all over the world?"** TTL versus purge versus versioned URLs; propagation time; deploy ordering.
- **"What's your cache key?"** What changes the response; normalisation; `Vary`.
- **"What if the origin goes down? What if the CDN goes down?"** Stale-if-error, failover origins, shields, multi-CDN and its cost.
- **"Can you cache personalised pages?"** Assembly: cached templates plus small personal fragments, at the edge or in the browser.

Follow-ups interviewers push on: "What hit ratio do you need and why?", "How long until a correction is visible?", "How do you stop the CDN caching one user's data for another?", "What happens to the origin after a purge?", "How do you serve private videos?" (signed URLs or cookies) and "Why not add more origin regions instead?".

Mistakes that cost candidates: saying "put it behind a CDN" with no caching policy; caching API responses without thinking about authentication; ignoring invalidation; forgetting that the first request in each region misses; and treating the CDN as infinitely protective of an under-sized origin.

## Practice

### Easy: write the headers

Write a `Cache-Control` header for each response and give one reason: (a) `/static/main.8c1f2e.js`; (b) `/index.html` of a single-page app; (c) `GET /api/products/42`, public product data where a price may be 30 seconds stale; (d) `GET /api/account`; (e) a public PDF brochure at `/files/brochure.pdf` that marketing replaces a few times a year under the same name.

> [!HINT] Hint
> Ask whether the URL's content can ever change, who may see it, and how stale it may be.

> [!HINT] Solution
> (a) `public, max-age=31536000, immutable`: the hash makes the URL's content permanent. (b) `public, max-age=0, s-maxage=60, stale-while-revalidate=300`, or `no-cache` to always revalidate with an `ETag`: it must update quickly on deploy because it decides which bundles load; purge it on deploy if the edge TTL is longer. (c) `public, s-maxage=30, max-age=0, stale-while-revalidate=30`: the edge serves for 30 seconds within the staleness budget; browsers revalidate. (d) `private, no-store`: personal data, never in shared caches. (e) `public, max-age=3600, s-maxage=86400` plus a purge of that URL when marketing replaces it, or better, publish the new file under a versioned name and redirect the stable URL to it.

### Medium: plan a safe deploy

A single-page app is served from an object-storage bucket through a CDN. Each release produces about 40 hashed asset files and a new `index.html`. Releases happen 10 times a day. Some users keep a tab open for days. Design the deploy procedure, the headers, what is purged, and how long old assets are kept, so no user ever loads a broken page.

> [!HINT] Hint
> Think about the two orders a user might see: new HTML with old assets, and old HTML (still in a browser or edge) asking for old assets.

> [!HINT] Solution
> **Headers**: hashed assets `public, max-age=31536000, immutable`; `index.html` `public, max-age=0, s-maxage=30` (or `no-cache` with an `ETag`). **Order**: (1) upload the 40 new hashed assets; they have new names, so nothing current references them yet and nothing needs purging; (2) upload the new `index.html`; (3) purge only `/index.html` (one path), or let its 30-second edge TTL expire; (4) never delete assets during the deploy. **Retention**: old HTML can live in a browser tab for days and lazily load code-split chunks later, so keep at least the last several releases' assets (for example 30 days, set with a lifecycle rule on an `assets/` prefix or by tagging assets with their release). At 10 releases a day and 40 files, that is about 12,000 files, trivial for object storage. **Purge budget**: one path per release, 10 per day, well within any provider's free allowance. **Optional**: the app checks a small `version.json` (short TTL) and prompts long-lived tabs to reload when a new release is out.

### Hard: design delivery for a live sports stream

Design CDN delivery for a live football final watched by 5 million concurrent viewers worldwide. The stream uses HLS with 4-second segments at bitrates of 1, 3 and 6 Mbit/s (assume an average of 3 Mbit/s); the packaging origin is in one region and can serve 2,000 requests per second. Estimate edge bandwidth and segment request rate, explain how the origin survives, choose TTLs for segments and playlists, describe what happens when a popular PoP fails at kick-off and when the packager stalls for 10 seconds, and say whether you would use more than one CDN.

> [!HINT] Hint
> Each viewer requests one segment every 4 seconds plus the playlist about as often. Count distinct objects per 4 seconds, not total requests, for the origin. Think about request collapsing for a segment that every PoP wants at the same moment.

> [!HINT] Solution
> **Bandwidth**: 5,000,000 × 3 Mbit/s = **15 Tbit/s** at the edges, a load only large CDNs (or several together) can carry. **Requests**: each viewer fetches one segment per 4 s and refreshes a media playlist about every 4 s: 5,000,000 / 4 × 2 ≈ **2.5 million requests per second**.
>
> **Origin load**: every 4 seconds there are 3 new segments (one per bitrate) and 3 updated media playlists plus a rarely changing master playlist. If 300 PoPs each fetched each new object directly, that is 300 × 6 / 4 ≈ 450 requests per second: within 2,000, but bursty, since every PoP wants the new segment in the same instant. With a two-level shield (say 5 regional shields) and request collapsing at each tier, the origin sees about 5 × 6 / 4 ≈ **8 requests per second**. Collapsing matters because thousands of requests for a brand-new segment arrive at each PoP within milliseconds.
>
> **TTLs**: segments are immutable: `max-age=31536000, immutable` (in practice the CDN can keep them a few minutes for live-rewind). Media playlists change every segment: `s-maxage=2` (about half the segment duration) so viewers learn of new segments quickly without each PoP hammering the shield; the master playlist can cache for minutes. Use `stale-if-error` of about 10 seconds on playlists so a brief packager stall serves the last playlist instead of errors.
>
> **PoP failure at kick-off**: anycast or DNS steering moves its viewers to neighbouring PoPs, which must absorb a sudden surge; because segments are shared by everyone, the neighbours already hold the current segments (collapsing handles the rest), so the cost is capacity, not origin load. Players buffer 2 to 3 segments, so a switch costs at most a brief bitrate drop.
>
> **Packager stalls for 10 seconds**: no new segments exist; playlists stop advancing (served stale from cache); players drain their buffer of 8 to 12 seconds and some may stall briefly. The fix is upstream: a redundant packaging pipeline in a second region with the CDN configured to fail over to it on errors, both producing identical segment names so caches stay valid.
>
> **Multi-CDN**: yes, for an event of this size. 15 Tbit/s may exceed one provider's spare capacity in some regions, and a single provider's incident during the final is unacceptable. Use DNS or player-side steering between two or three CDNs, all pulling from the same shields or origin, with segment naming and headers identical across them; the players' ability to switch CDN between segments makes this simpler for video than for web pages.

## Quick revision {#quick-revision}

- CDN = many caching reverse proxies (PoPs) near users; origin = your server or bucket. Benefits: latency (short-hop TCP/TLS, cached responses), origin offload, bandwidth cost, DDoS/WAF at the edge. Routing by DNS steering or anycast.
- ~5 ms per 1,000 km one way in fibre; a new HTTPS request ≈ 3 round trips. Edges keep warm connections to the origin, so even uncached requests get faster.
- Hit-ratio target comes from origin capacity: allowed misses = origin capacity / total rate (1M rps with a 5k-rps origin needs 99.5%).
- Pull CDN fetches on first request; push or pre-positioning uploads ahead. Bucket origins + pull give most of push's benefit.
- Cache key = what makes two requests "the same": include everything that changes the response, nothing else; sort parameters, drop tracking parameters, avoid `Vary: User-Agent`, never key on raw cookies. Restrict the origin to the CDN.
- Headers: `max-age`, `s-maxage` (shared caches), `CDN-Cache-Control`/`Surrogate-Control`, `private`, `no-cache` (revalidate), `no-store`, `immutable`, `stale-while-revalidate`, `stale-if-error`. `ETag` + `304` for cheap revalidation; `Age` and `Cache-Status` for debugging.
- Freshness: TTL only (trade origin load vs staleness), long TTL + purge on change (staleness = propagation), tag purges, soft purges; purge-all is a cold start. Versioned (hashed) asset names cached forever; HTML short TTL; upload assets before HTML and keep old ones.
- Static: cache forever with versioned names; video segments immutable, live playlists TTL ≈ segment length. Dynamic public data: micro-cache 1–5 s. Per-segment: key on the segment. Per-user: `private, no-store`, accelerate only. Assemble pages from cached shells plus small personal parts.
- Shields (tiered caching) and request collapsing turn many PoP misses into one origin request. Fallback: stale-if-error, secondary origin groups, edge error pages; multi-CDN with DNS steering for provider outages. Alert on hit ratio and origin rate, not only errors.
- Edge compute: request-local logic (routing, auth checks, A/B by stable hash, rewriting, assembly). Limits: small CPU/memory, data far away or eventually consistent, global blast radius. Keep database-bound logic at the origin.

## Key takeaways {#key-takeaways}

- A CDN is caching at internet scale: it wins on latency by moving handshakes and bytes close to users, and on cost by keeping the origin's share of traffic tiny.
- The cache key and the headers are the design: key on exactly what changes the response, and state each content type's lifetime explicitly.
- Never invalidate what you can version; purge what you cannot, by URL or tag rather than everything; and remember that propagation time is part of your freshness bound.
- Private responses must be marked private and excluded by CDN rules as well, because one cached account page is a data breach.
- Derive the hit-ratio target from the origin's capacity, then use normalised keys, shields and request collapsing to reach it, and stale serving or failover to survive origin failures.
- Edge compute is valuable for logic that needs only the request and keeps pages cacheable; logic that needs the database belongs next to the database.
