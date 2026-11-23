---
summary: HTTP caching lets browsers and CDNs reuse earlier responses instead of downloading them again. You will learn how a response's headers decide whether it may be stored, how long it stays fresh, and how a stale copy is cheaply re-checked with ETag or Last-Modified so that pages are fast without serving outdated code or leaking private data.
difficulty: intermediate
minutes: 60
objectives:
  - Explain the difference between freshness and validation, and trace what the browser does for a fresh, stale and missing cache entry
  - Choose Cache-Control directives for HTML documents, fingerprinted assets, public APIs and private responses
  - Trace a conditional request with ETag/If-None-Match or Last-Modified/If-Modified-Since through to a 304 or 200 response
  - Compute a response's freshness lifetime from max-age, s-maxage, Expires or the Last-Modified heuristic
  - Debug common caching bugs such as users stuck on an old bundle or a CDN serving one user's data to another
---

## Introduction

Open a news site, click an article, then press the back button. The second time the home page appears, the logo, the fonts, the stylesheet and most of the JavaScript are not downloaded again. They come from a copy the browser kept the first time. That copy is the **HTTP cache**, and the rules that decide when the browser may use it are **HTTP caching**.

Caching exists because the network is the slowest part of almost every page load. A request to a server on another continent costs 100–300 ms of round trips before a single byte of the body arrives, and on a mobile connection it can be much worse. A response read from the local cache costs a few milliseconds. Multiply that by the 50–100 files a typical page needs and the difference is the difference between a page that appears instantly and one that visibly assembles itself. Caching also cuts bandwidth bills and server load: a response served from a cache is a request the origin server never sees.

The difficulty is that a cached copy can be **wrong**. If you deploy a fix to `app.js` and a user's browser keeps using last week's copy, the user still has the bug. If a CDN caches the response to `/api/me` for one user and hands it to the next, you have a data leak. So HTTP caching is really two questions answered by headers on every response:

1. May this response be stored, and by whom (only the user's browser, or shared caches like CDNs too)?
2. For how long may a stored copy be used without asking the server, and how does the cache check with the server once that time is up?

The rules are standardised in **RFC 9111** (HTTP Caching, 2022), with conditional requests defined in **RFC 9110** (HTTP Semantics). Every browser, CDN and proxy implements the same model, which is why understanding it once pays off at every layer.

This lesson teaches the model and its four building blocks, each in its own section: the [[b3-cache-control-directives|Cache-Control directives]] that set the policy, [[b3-etag|ETag and If-None-Match]] and [[b3-last-modified|Last-Modified and If-Modified-Since]] that make re-checking cheap, and the distinction between [[b3-cache-validation|validation and freshness]] that ties them together.

## Before you start

- **How a browser makes HTTP requests** — request/response, methods, headers. See [[b3-browser-http]].
- **HTTP headers** — what a header is and the common request/response headers. See [[b3-http-headers]].
- **Status codes** — at least `200 OK` and `304 Not Modified`. See [[b3-http-status-codes]].
- **`fetch`** — useful for the section on cache modes. See [[b3-fetch]].

## The intuition

Think of a cache entry as milk in the fridge with a **best-before date** printed on it. Before the date, you drink it without thinking — that is a **fresh** response, used with no network request at all. After the date, the milk is **stale**. You do not throw it away automatically; you smell it first. Smelling is much cheaper than buying a new carton. If it is fine, you keep using it and mentally push the date forward. If it has gone off, you buy a new one.

In HTTP, the best-before date is set by `Cache-Control: max-age` (or `Expires`). "Smelling it" is a **conditional request**: the browser asks the server "I have the version identified by `"abc123"` — is it still current?" If it is, the server replies `304 Not Modified` with no body, a few hundred bytes instead of a few hundred kilobytes. If not, it replies `200 OK` with the new content.

The analogy stops working in one place: milk decides for itself when it goes off, but a cached response has no idea whether the file on the server changed. A fresh cached copy can be outdated — the server may have deployed new code a minute after the response was stored. The cache only knows what the headers promised. That is why choosing the headers is an engineering decision, not a formality.

## Where caches live

A response can be stored in several places between your server and the user's screen:

| Cache | Who it serves | Examples | Controlled by |
|---|---|---|---|
| **Private cache** | One user | The browser's HTTP cache (memory and disk, see [[b3-memory-disk-cache]]) | `Cache-Control`, `private` allowed |
| **Shared cache** | Many users | CDN edges, reverse proxies such as Varnish or nginx, corporate proxies | `Cache-Control`, `s-maxage`, `public`, `private` forbids |
| **Service worker cache** | One origin's pages for one user | The Cache API your own code fills | Your JavaScript, not headers ([[b3-service-worker-cache]]) |
| **Application cache** | One page session | TanStack Query, SWR, Redux | Library options such as `staleTime` |

The first two follow HTTP caching rules automatically. The last two are programmable layers that sit on top: a service worker intercepts requests before they reach the HTTP cache, and a library like [[b4-tanstack-query]] keeps data in JavaScript memory and never consults HTTP headers when deciding whether to refetch. A single `fetch` can therefore pass through four caches, and a bug in any of them looks like "the page shows old data".

## The lifecycle of a cached request

When the page asks for a URL, the browser's HTTP cache goes through these steps (simplified from RFC 9111):

```mermaid title="What the HTTP cache does for a GET request"
flowchart TD
  A["Page requests /app.js"] --> B{"Stored response for this key?"}
  B -- no --> N["Send request to server"]
  B -- yes --> C{"Fresh? (age < freshness lifetime)"}
  C -- yes --> D["Use stored copy: no network"]
  C -- no --> E{"Has ETag or Last-Modified?"}
  E -- no --> N
  E -- yes --> F["Send conditional request"]
  F --> G{"Server reply"}
  G -- "304 Not Modified" --> H["Reuse stored body, update headers"]
  G -- "200 OK" --> I["Replace stored response"]
  N --> J["Store if allowed by Cache-Control"]
```

Three ideas in that diagram deserve names.

The **cache key** identifies which stored response matches a request. At its core it is the method and the URL — `GET https://example.com/app.js`. Change one character of the URL, even a query string like `?v=2`, and it is a different key with no stored response; that is the basis of [[b3-cache-busting]]. Browsers add more to the key: the `Vary` header (below) and, since 2020–2021, the site of the page making the request ([[b3-cache-partitioning]]).

**Freshness** decides whether the stored copy can be used with no network traffic at all. **Validation** is what happens when it cannot: a cheap conditional request that either confirms the copy (`304`) or replaces it (`200`). These two mechanisms are independent, and confusing them is behind most caching mistakes, so they get their own section, [[b3-cache-validation]].

Only some responses are cacheable at all. In practice browsers cache responses to `GET` (and `HEAD`) requests. A response to `POST` is almost never reused. Status codes matter too: `200`, `203`, `204`, `206`, `300`, `301`, `308`, `404`, `405`, `410`, `414` and `501` are "heuristically cacheable" in RFC 9110, meaning a cache may store them even without explicit freshness headers; others such as `302` or `500` are cached only when headers explicitly say so.

## Cache-Control Directives {#b3-cache-control-directives}

**`Cache-Control`** is the response header (and, less often, request header) that carries the caching policy as a comma-separated list of **directives**. It replaced the older `Expires` and `Pragma` headers and is the first thing to set for every response you serve. A directive is either a bare token such as `no-store` or a token with a value such as `max-age=3600`.

```http
Cache-Control: public, max-age=31536000, immutable
```

That one line says: any cache may store this response, it stays fresh for 31,536,000 seconds (365 days), and while fresh, do not even revalidate it when the user reloads. Each directive controls one aspect of the policy, so it helps to group them by the question they answer.

### Who may store it

**`no-store`** forbids storing the response in any cache, private or shared. The next request goes to the network as though the first had never happened. Use it for responses that must never sit on disk: banking pages, responses containing tokens, one-time data.

**`private`** allows only private caches — the user's own browser — to store the response. A CDN must not. This is correct for anything personalised: `/api/me`, a dashboard, a cart.

**`public`** explicitly allows shared caches to store the response, even in cases where they normally would not. The main such case is a request that carried an `Authorization` header: by default a shared cache must not store responses to authenticated requests, and `public` (or `s-maxage`, or `must-revalidate`) overrides that. For an ordinary unauthenticated response that already has `max-age`, adding `public` changes nothing, though many teams write it for readability.

### How long it stays fresh

**`max-age=N`** says the response is fresh for N seconds after it was generated. While fresh, a cache answers from storage without contacting the server. `max-age=0` makes it stale immediately.

**`s-maxage=N`** does the same but only for shared caches, and overrides `max-age` there. It lets you say "browsers may keep this for 60 seconds, but the CDN may keep it for an hour" — useful because you can purge a CDN on deploy, but you cannot purge a user's browser.

```http
Cache-Control: public, max-age=60, s-maxage=3600
```

**`Expires`** is a separate, older header holding an absolute date (`Expires: Wed, 21 Oct 2026 07:28:00 GMT`). It depends on clocks being in sync and is ignored when `max-age` is present. You will still see it from older servers.

**`immutable`** (RFC 8246) promises that the content at this URL will never change. While the response is fresh, the browser should not revalidate it even when the user presses reload. Firefox and Safari honour it. Chrome does not implement the directive, but since 2017 its normal reload revalidates only the main document and not fresh subresources, which gives much the same result. Use `immutable` only for URLs that contain a content hash, such as `app.3f9a1c.js` ([[b3-fingerprinting-assets]]); on any other URL it locks users onto old content.

### What to do when stale

**`no-cache`** is the most misunderstood directive. It does *not* mean "do not cache". It means the response may be stored, but must be **revalidated with the server before every use**. Combined with an `ETag`, it gives "always correct, but usually cheap": each use costs one round trip, but an unchanged file comes back as a tiny `304`. This is the right default for HTML documents. It is equivalent in practice to `max-age=0, must-revalidate`.

**`must-revalidate`** says that once the response is stale, the cache must not use it without successful validation. Caches are normally allowed to serve stale content in some situations — for example when the origin is unreachable. With `must-revalidate`, a cache that cannot reach the server returns an error (typically `504 Gateway Timeout`) instead. **`proxy-revalidate`** is the same rule for shared caches only.

**`stale-while-revalidate=N`** allows the cache to serve a stale response for up to N extra seconds while it revalidates in the background, and **`stale-if-error=N`** allows serving a stale response for N seconds if revalidation fails with an error (both from RFC 5861). The first gets its own lesson, [[b3-stale-while-revalidate]]. Browser support for `stale-if-error` is weak; it is mainly a CDN feature.

### Request directives

Browsers also send `Cache-Control` on requests. When you hard-reload a page (Ctrl+Shift+R or Cmd+Shift+R), the browser sends `Cache-Control: no-cache` (and the legacy `Pragma: no-cache`), telling every cache on the path to go back to the origin. Other request directives include `max-age=0` (do not accept a stale or aged copy) and `only-if-cached` (answer from cache or fail). You rarely write these by hand; in JavaScript, the `cache` option of `fetch` sets them for you (see "Worked examples" below).

### Choosing directives

| Resource | Recommended header | Why |
|---|---|---|
| Fingerprinted JS/CSS/fonts (`app.3f9a1c.js`) | `public, max-age=31536000, immutable` | A new version gets a new URL, so the old one can be kept forever |
| HTML documents, `index.html` | `no-cache` plus `ETag` | Must always point at the latest asset URLs; `304` keeps it cheap |
| Public API that changes occasionally | `public, max-age=60, stale-while-revalidate=300` plus `ETag` | Short staleness is acceptable; background refresh hides latency |
| Personalised API (`/api/me`) | `private, no-cache` or `private, max-age=0` | The browser may keep it, a CDN never |
| Secrets, tokens, banking pages | `no-store` | Never write to disk anywhere |

> [!MISTAKE] Reading `no-cache` as "do not cache"
> A team sets `Cache-Control: no-cache` on sensitive data, believing it prevents storage. It does not: the response is stored and revalidated on each use. If the goal is to keep data out of every cache, the directive is `no-store`. If the goal is "always check for a newer version", `no-cache` is right and `no-store` would throw away the cheap `304` path.

## ETag & If-None-Match {#b3-etag}

An **ETag** (entity tag) is a response header carrying an opaque identifier for one specific version of a resource. The server chooses it; the client never interprets it. If the content changes, the ETag must change. When a cached response goes stale, the browser sends that identifier back in an **`If-None-Match`** request header, asking "send me the resource only if its current ETag is none of these". If the server's current ETag matches, it replies **`304 Not Modified`** with no body.

```http
HTTP/1.1 200 OK
Content-Type: application/javascript
Cache-Control: no-cache
ETag: "33a64df5"

...92 KB of JavaScript...
```

On the next use, because of `no-cache`, the browser revalidates:

```http
GET /app.js HTTP/1.1
If-None-Match: "33a64df5"
```

```http
HTTP/1.1 304 Not Modified
Cache-Control: no-cache
ETag: "33a64df5"
```

The `304` response has headers but no body. The browser takes the body from its stored copy, updates the stored headers with the ones in the `304` (so a new `Cache-Control` takes effect), and hands the page a normal `200`-looking response. The cost was one round trip and a few hundred bytes instead of 92 KB.

### How servers generate ETags

The specification only requires that different versions get different tags. Common choices are:

- **A hash of the content** — for example the first 16 hex characters of SHA-256 of the body. Correct and portable across servers, but the server must read the whole body to compute it.
- **File metadata** — nginx's default static-file ETag is the file's modification time and size in hex, such as `"6716b0c2-1a3f"`. Cheap, but two servers that received the same file at different times produce different tags, so a load balancer alternating between them causes needless `200`s.
- **A version number from the database** — for API resources, a row's `version` or `updated_at` column. Cheap and meaningful.

### Strong and weak ETags

A tag in plain quotes, `"33a64df5"`, is **strong**: it promises the bytes are identical. A tag prefixed with `W/`, `W/"33a64df5"`, is **weak**: it promises only that the two versions are semantically equivalent — perhaps differing in whitespace or compression. `If-None-Match` always uses **weak comparison**, which ignores the `W/` prefix, so both kinds work for cache validation. Strong comparison matters for `If-Match` (below) and for range requests, where byte-for-byte identity is required to stitch partial downloads together.

Compression is the usual source of weak tags. When nginx gzips a response on the fly, it converts a strong ETag to weak, because the compressed bytes are not the bytes the tag described. That is correct behaviour. What breaks caching is a server that generates the ETag *after* non-deterministic compression or templating, so that the same content gets a different tag on every request; every revalidation then returns `200` and the ETag is useless.

### Matching rules

`If-None-Match` can list several tags (`If-None-Match: "a", "b"`) or the wildcard `*`, which matches any current representation. The server returns `304` for `GET` and `HEAD` if any listed tag matches. If a request carries both `If-None-Match` and `If-Modified-Since`, RFC 9110 requires the server to evaluate `If-None-Match` and ignore the date — tags are more precise.

### The same header family for safe updates

ETags are also the standard tool for **optimistic concurrency control**. A client that read a document with `ETag: "v7"` sends `PUT /docs/42` with `If-Match: "v7"`. If someone else has saved in the meantime, the current tag is `"v8"`, the condition fails, and the server answers `412 Precondition Failed` instead of silently overwriting the other user's change. This is not caching, but interviewers like to ask about it because it shows you understand what an ETag really is: a version identifier.

> [!WARNING] ETags as tracking identifiers
> Because the browser echoes the ETag back, a tracker can assign each visitor a unique tag and recognise them on the next visit, even after cookies are deleted. This is one reason browsers now partition the HTTP cache by top-level site ([[b3-cache-partitioning]]).

## Last-Modified & If-Modified-Since {#b3-last-modified}

**`Last-Modified`** is a response header carrying the date and time the server believes the resource last changed. It is the older of the two validators, from HTTP/1.0. When a stored response with `Last-Modified` goes stale, the browser revalidates by sending that date back in **`If-Modified-Since`**; the server replies `304 Not Modified` if the resource has not changed since then, or `200` with the new content if it has.

```http
HTTP/1.1 200 OK
Last-Modified: Tue, 03 Nov 2026 09:14:05 GMT
Cache-Control: max-age=600
```

Ten minutes later, the entry is stale:

```http
GET /report.pdf HTTP/1.1
If-Modified-Since: Tue, 03 Nov 2026 09:14:05 GMT
```

```http
HTTP/1.1 304 Not Modified
Last-Modified: Tue, 03 Nov 2026 09:14:05 GMT
Cache-Control: max-age=600
```

The date format is fixed: the **IMF-fixdate** form `Tue, 03 Nov 2026 09:14:05 GMT`, always in GMT, always to the second. Static-file servers fill it in from the file system's modification time, so you get it for free; for dynamic content you must supply it from data, such as the newest `updated_at` among the rows a page shows.

### Why it is weaker than ETag

The one-second resolution is the main limitation. If a file changes twice within one second, both versions carry the same `Last-Modified`, and a client that fetched the first version will be told `304` for the second. The program below shows the effect: two edits 400 ms apart produce identical header values.

```js title="last-modified-precision.js"
// Two edits made 400 ms apart, as a server would record them.
const firstEdit = new Date(Date.UTC(2026, 10, 3, 9, 14, 5, 300));
const secondEdit = new Date(firstEdit.getTime() + 400);

// HTTP dates have one-second resolution: toUTCString() drops milliseconds.
const lm1 = firstEdit.toUTCString();
const lm2 = secondEdit.toUTCString();

console.log('first :', lm1);
console.log('second:', lm2);
console.log('distinguishable?', lm1 !== lm2);

// Server-side check for If-Modified-Since, comparing whole seconds.
function notModified(ifModifiedSince, lastModified) {
  return Date.parse(lastModified) <= Date.parse(ifModifiedSince);
}
console.log('server answers 304?', notModified(lm1, lm2));
```

```output
first : Tue, 03 Nov 2026 09:14:05 GMT
second: Tue, 03 Nov 2026 09:14:05 GMT
distinguishable? false
server answers 304? true
```

The client holding the first edit is told it is up to date, though it is not. Other problems follow from the same root — a date is a proxy for "the content changed", not proof of it:

- **Several servers, different timestamps.** If a deploy copies files to three machines at slightly different times, each reports a different `Last-Modified` for identical content, and clients revalidating against a different machine get needless `200`s.
- **Touched but unchanged files.** A build that rewrites every file, even unchanged ones, bumps every timestamp and invalidates every cache entry.
- **Content that changes without a file change.** A page assembled from a database has no single file whose date means anything.

ETags avoid all three because they describe the content, so prefer them when you can. Sending both is common and harmless: the browser sends both conditional headers, and servers use `If-None-Match` when present.

### Last-Modified also sets freshness when nothing else does

If a response has `Last-Modified` but no `max-age` and no `Expires`, caches may invent a freshness lifetime — **heuristic freshness**. RFC 9111 suggests, and browsers use, 10% of the time since the last modification: a file last changed 10 days ago is treated as fresh for one day. This is a frequent source of "why is the browser using an old file without asking?": the server sent no `Cache-Control`, and the file had not changed in a while. The fix is to always send an explicit `Cache-Control`.

## Cache Validation vs Freshness {#b3-cache-validation}

HTTP caching has two separate mechanisms, and keeping them apart is the key to reasoning about any caching behaviour. **Freshness** answers "may I use this stored copy *without asking anyone*?" **Validation** answers "now that I must ask, can I confirm cheaply that my copy is still good?" Freshness is time-based and costs no network traffic. Validation is content-based and costs one round trip but usually no body.

| | Freshness | Validation |
|---|---|---|
| Question | Is the copy within its lifetime? | Does the server still have this version? |
| Set by | `max-age`, `s-maxage`, `Expires`, heuristic | `ETag`, `Last-Modified` |
| Network cost | None | One round trip; `304` has no body |
| Risk | Serving outdated content until it expires | Latency of the round trip |
| When used | Every request with a stored response | Once the response is stale, or always with `no-cache` |

### Computing freshness

A cache computes two numbers. The **freshness lifetime** comes from the first of these that is present: `s-maxage` (shared caches only), `max-age`, `Expires` minus the response's `Date`, or the 10% heuristic. The **current age** is how long ago the origin generated the response: the time the copy has sat in this cache, plus the value of any `Age` header added by upstream caches such as a CDN. A response is fresh while age is less than lifetime.

The `Age` header matters more than it looks. If a CDN stored a response with `max-age=600` five minutes ago, it sends `Age: 300` to the browser, and the browser treats the copy as fresh for only 300 more seconds — not 600. The program below implements these rules for a few realistic responses.

```js title="freshness.js"
function parseCacheControl(value = '') {
  const out = {};
  for (const part of value.split(',')) {
    const [k, v] = part.trim().toLowerCase().split('=');
    if (k) out[k] = v === undefined ? true : Number(v);
  }
  return out;
}

// Freshness lifetime in seconds, following RFC 9111 section 4.2.1.
function freshnessLifetime(h, shared) {
  const cc = parseCacheControl(h['cache-control']);
  if (shared && 's-maxage' in cc) return cc['s-maxage'];
  if ('max-age' in cc) return cc['max-age'];
  if (h.expires) return (Date.parse(h.expires) - Date.parse(h.date)) / 1000;
  if (h['last-modified']) {
    // Heuristic: 10% of the time since the last change.
    const sinceChange = (Date.parse(h.date) - Date.parse(h['last-modified'])) / 1000;
    return Math.floor(sinceChange * 0.1);
  }
  return 0;
}

function describe(name, h, secondsInCache, shared = false) {
  const lifetime = freshnessLifetime(h, shared);
  const age = Number(h.age ?? 0) + secondsInCache;
  const state = age < lifetime ? 'fresh' : 'stale';
  console.log(`${name.padEnd(18)} lifetime=${lifetime}s age=${age}s -> ${state}`);
}

const date = 'Tue, 03 Nov 2026 12:00:00 GMT';
describe('hashed asset', { date, 'cache-control': 'max-age=31536000, immutable' }, 86400);
describe('html no-cache', { date, 'cache-control': 'no-cache' }, 0);
describe('cdn says Age', { date, 'cache-control': 'max-age=600', age: '300' }, 400);
describe('browser view', { date, 'cache-control': 'max-age=60, s-maxage=3600' }, 120);
describe('cdn view', { date, 'cache-control': 'max-age=60, s-maxage=3600' }, 120, true);
describe('no headers', { date, 'last-modified': 'Tue, 24 Oct 2026 12:00:00 GMT' }, 3600);
```

```output
hashed asset       lifetime=31536000s age=86400s -> fresh
html no-cache      lifetime=0s age=0s -> stale
cdn says Age       lifetime=600s age=700s -> stale
browser view       lifetime=60s age=120s -> stale
cdn view           lifetime=3600s age=120s -> fresh
no headers         lifetime=86400s age=3600s -> fresh
```

Read the lines one at a time. The hashed asset is a day old with a year of lifetime, so it is used with no request. The `no-cache` page is stale the moment it is stored, so every use triggers validation — which is exactly what `no-cache` is for. The `Age: 300` response has been in the browser for only 400 seconds but is already stale, because the CDN had held it for 300 seconds first. The same `s-maxage` response is stale for the browser and fresh for the CDN. The last line is the heuristic in action: no `Cache-Control` at all, but because the file was last changed ten days earlier, the cache treats it as fresh for a day.

(Real `no-cache` handling is a "must revalidate" flag rather than a zero lifetime; the parser above does not special-case it, and the result is the same.)

### Why you need both

Freshness alone forces a bad choice: a long `max-age` gives speed but leaves users on old content, a short one makes every request a full download once it expires. Validation alone (`no-cache` everywhere) keeps content correct but costs a round trip per resource per page load. Production sites combine them by resource type. Assets whose URL changes with their content get freshness so long it never runs out. Documents whose URL never changes get validation on every use. Data that may lag a little gets short freshness plus `stale-while-revalidate`.

### What the browser shows you

In Chrome DevTools' Network panel, a fresh hit shows `(memory cache)` or `(disk cache)` in the Size column and a `200` status with no request sent. A successful validation shows status `304` with a small transferred size. A full download shows `200` with the full size. Ticking "Disable cache" bypasses the HTTP cache entirely while DevTools is open — useful for testing, and a frequent reason developers cannot reproduce a caching bug their users see.

## Vary: when one URL has several versions

Some URLs return different content depending on request headers. The same `/app.js` may be sent gzip-compressed to one client and Brotli-compressed to another; `/` may be English or German depending on `Accept-Language`. The **`Vary`** response header lists the request headers the response depends on, and caches add those header values to the cache key:

```http
Content-Encoding: br
Vary: Accept-Encoding
```

Without `Vary: Accept-Encoding`, a shared cache that stored a Brotli response could hand it to a client that only understands gzip, producing garbage. `Vary: Origin` is needed when a response's CORS headers depend on the requesting origin ([[b3-cors]]). Be sparing: `Vary: User-Agent` splits the cache into thousands of near-identical entries, and `Vary: *` makes the response effectively uncacheable.

## Worked examples

### A full validation round trip

The program below simulates a browser cache talking to a server that serves a file with `Cache-Control: max-age=60` and a content-hash ETag. A fake clock replaces real time so the output is deterministic. It walks through the four situations you meet in practice: miss, fresh hit, stale-but-unchanged, and stale-and-changed.

```js title="validation-roundtrip.js"
// FNV-1a: a tiny, non-cryptographic hash, enough to tag versions here.
function hash(text) {
  let h = 0x811c9dc5;
  for (const ch of text) h = Math.imul(h ^ ch.charCodeAt(0), 0x01000193) >>> 0;
  return h.toString(16).padStart(8, '0');
}

// --- server ---
let fileBody = 'console.log("v1")';
function server(req) {
  const etag = `"${hash(fileBody)}"`;
  const headers = { 'cache-control': 'max-age=60', etag };
  if (req.headers['if-none-match'] === etag) return { status: 304, headers, body: '' };
  return { status: 200, headers, body: fileBody };
}

// --- browser HTTP cache ---
let now = 0; // seconds
const store = new Map();
function browserFetch(url) {
  const entry = store.get(url);
  if (entry && now - entry.storedAt < 60) {
    return `t=${now}s  fresh hit, no request          body=${entry.body}`;
  }
  const headers = entry ? { 'if-none-match': entry.etag } : {};
  const res = server({ url, headers });
  if (res.status === 304) {
    entry.storedAt = now; // revalidated: freshness restarts
    return `t=${now}s  sent ${headers['if-none-match']} -> 304  body=${entry.body}`;
  }
  store.set(url, { body: res.body, etag: res.headers.etag, storedAt: now });
  return `t=${now}s  ${entry ? 'changed' : 'miss'} -> 200 ${res.headers.etag}  body=${res.body}`;
}

console.log(browserFetch('/app.js'));
now = 30; console.log(browserFetch('/app.js'));
now = 90; console.log(browserFetch('/app.js'));
fileBody = 'console.log("v2")'; // a deploy happens
now = 120; console.log(browserFetch('/app.js'));
now = 160; console.log(browserFetch('/app.js'));
```

```output
t=0s  miss -> 200 "0efdc318"  body=console.log("v1")
t=30s  fresh hit, no request          body=console.log("v1")
t=90s  sent "0efdc318" -> 304  body=console.log("v1")
t=120s  fresh hit, no request          body=console.log("v1")
t=160s  changed -> 200 "d3ab121d"  body=console.log("v2")
```

Trace it line by line. At `t=0` there is nothing stored, so the request goes out and the `200` is stored with its ETag. At `t=30` the entry is 30 seconds old, under 60, so the cache answers without the server. At `t=90` it is stale; the cache sends `If-None-Match`, the content is unchanged, the server replies `304`, and the 60-second clock restarts. Then a deploy changes the file — and at `t=120` the user *still* gets `v1`, because the copy was revalidated at `t=90` and is fresh until `t=150`. Only at `t=160` does validation discover the new ETag and download `v2`.

The `t=120` line is the most important line in this lesson: **during the freshness window, the browser cannot learn about a deploy.** That is why a URL that never changes, such as `index.html`, must not get a long `max-age`, and why assets that do get one must change URL when their content changes.

### Controlling the HTTP cache from `fetch`

`fetch` uses the HTTP cache by default, exactly like an `<img>` or `<script>` tag. The `cache` option changes that for one request ([[b3-fetch-cache]]):

| `cache` value | Behaviour |
|---|---|
| `default` | Normal rules: fresh hit, else validate, else fetch |
| `no-store` | Ignore the cache completely and do not store the response |
| `reload` | Always go to the network, then store the response |
| `no-cache` | Always validate, even if the stored copy is fresh |
| `force-cache` | Use any stored copy, even stale; fetch only on a miss |
| `only-if-cached` | Stored copy or a network error; only with `mode: 'same-origin'` |

```js title="Browser only"
// Checking for a new deployment: bypass freshness, keep the cheap 304 path.
const res = await fetch('/version.json', { cache: 'no-cache' });

// One-off token exchange: never written to the cache.
await fetch('/api/token', { method: 'POST', cache: 'no-store' });
```

These lines run in a browser page; they are not runnable outside one. Two details surprise people. First, sending credentials (cookies) does *not* make `fetch` bypass the cache; a personalised response with a `max-age` is reused like any other, so personalised endpoints must send `private, no-cache` or `no-store` themselves. Second, when the browser revalidates on your behalf and gets a `304`, your code sees `status 200` with the cached body — the `304` is invisible. Only if you add `If-None-Match` yourself does the Fetch standard switch the request to `no-store` mode and hand you the raw `304`.

## In real systems

A typical single-page application built with Vite or webpack ships three kinds of response with three policies. The build writes `assets/index-3f9a1c.js` with a content hash in its name, and the server (or CDN) sends it with `public, max-age=31536000, immutable`. `index.html` references those names and is sent with `no-cache` and an ETag, so every visit asks the server once and usually gets a `304`. API responses are `private, no-cache` for user data, and `public, max-age=60, stale-while-revalidate=300` for shared data such as a product catalogue. Deploying a new version means uploading new hashed files and then the new `index.html`; the next visit revalidates the HTML, sees new script names, and downloads only what changed. This pattern is taught in [[b3-cache-busting]].

CDNs add a second level. They respect `s-maxage` and `Cache-Control`, add an `Age` header, and many let you purge URLs on deploy, which is why it is safe to give a CDN a much longer lifetime than browsers. Data-fetching libraries such as [[b4-tanstack-query]] and [[b4-swr]] add a third, in JavaScript memory, which decides whether to call `fetch` at all; when it does call `fetch`, the HTTP cache still applies underneath.

## Trade-offs and alternatives

Long freshness gives the best performance and the worst staleness. It is only safe when the URL changes with the content. Validation-only (`no-cache`) is always correct but costs a round trip per resource per load — tolerable for one HTML document, not for 80 assets. `no-store` is the safest for privacy and the slowest, and also disables the back/forward cache for the page in some browsers ([[b3-bfcache]]).

HTTP/2 and HTTP/3 make requests cheaper by multiplexing them over one connection, but they do not remove round-trip latency or bytes, so they complement caching rather than replace it. Service workers ([[b3-service-worker-cache]]) give full programmatic control and offline support, at the cost of code you must maintain and a new way to serve stale content forever if you get it wrong.

## Common mistakes

**Caching `index.html` for a long time.** If the HTML document gets `max-age=86400`, users keep running yesterday's HTML, which references yesterday's script names, for up to a day after every deploy. If those old files have been deleted from the server, the app breaks completely. Fix: `no-cache` with an ETag on documents.

**`public` caching of personalised responses.** A response to `/api/me` sent with `public, max-age=300` can be stored by a CDN and served to the next user who asks for `/api/me`. The HTTP caching specification does not forbid storing responses that carry `Set-Cookie`; some CDNs refuse to by default, but relying on that is a gamble. Fix: `private` or `no-store` for anything that depends on who is asking.

**Missing `Vary: Accept-Encoding` behind a shared cache.** The CDN caches one encoding and serves it to every client. Fix: let the server add `Vary` whenever it negotiates content.

**ETags that change on every request.** A framework that hashes the rendered HTML including a timestamp or a CSRF token produces a new ETag each time, so validation always returns `200`. Fix: hash only the stable content, or derive the tag from data versions.

**Testing with DevTools' "Disable cache" ticked.** The bug only users see cannot be reproduced. Fix: untick it, and read the Size and Status columns.

## Interview perspective

**"What is the difference between `no-cache` and `no-store`?"** `no-store` forbids storage anywhere. `no-cache` allows storage but requires revalidation before every use. A strong answer adds when you use each: `no-cache` for HTML so that deploys are seen and `304`s keep it cheap; `no-store` for secrets.

**"How would you cache a single-page app's assets?"** Content-hashed filenames with `max-age=31536000, immutable`; `index.html` with `no-cache` and an ETag. Explain why: the HTML is the only URL that never changes, and it is the pointer to everything else.

**"Walk me through a `304`."** Stored response with `ETag`, becomes stale, browser sends `If-None-Match`, server compares, replies `304` with headers and no body, browser reuses the body and refreshes the stored headers. Mention that `If-None-Match` wins over `If-Modified-Since`.

**Follow-ups to expect:** how the `Age` header affects freshness; why `Last-Modified` is weaker; what `s-maxage` is for; how the HTTP cache differs from a React Query cache (the HTTP cache follows server headers and is shared by all code on the page; the library cache follows client options and lives in JavaScript memory).

## Practice

1. For each response, state whether a browser may store it, whether a CDN may store it, and when the browser will next contact the server: (a) `Cache-Control: private, max-age=300`; (b) `Cache-Control: no-cache` with `ETag`; (c) `Cache-Control: public, max-age=60, s-maxage=86400`; (d) no caching headers, `Last-Modified` 30 days ago.
2. Modify `validation-roundtrip.js` so the server sends `Cache-Control: no-cache` instead of `max-age=60`. Predict, then check, what each of the five lines prints.
3. Add `Age` header support to the simulation: make the server include `age: '40'` and show that the copy is stale 20 seconds after it is stored.
4. A user reports that after your deploy they see a blank page and a `404` for `main.81ac2.js` in the console. Explain the likely `Cache-Control` mistake and the fix.

```quiz
Q: A response has `Cache-Control: no-cache` and `ETag: "x1"`. What happens the next time the page needs it?
- [ ] It is downloaded again in full because it was never stored
- [x] The stored copy is revalidated with `If-None-Match: "x1"`, and a `304` lets the browser reuse it
- [ ] It is used from cache with no request until the ETag changes
- [ ] The browser refuses to use it and shows an error
> `no-cache` means "store, but check with the server before every use". The check is a conditional request, so an unchanged resource costs only a bodyless `304`. "Never stored" describes `no-store`, and "used with no request" describes a fresh response under `max-age`.
```

```quiz
Q: A CDN returns a response with `Cache-Control: max-age=600` and `Age: 500`. For how long will the browser treat it as fresh?
- [ ] 600 seconds
- [x] About 100 seconds
- [ ] 500 seconds
- [ ] It is already stale
> Freshness lifetime is measured from when the origin generated the response. `Age: 500` says the copy is already 500 seconds old, so only 100 seconds of the 600 remain. Ignoring `Age` would let content sit in two caches for twice the intended time.
```

```quiz
Q: Why is `immutable` safe on `app.3f9a1c.js` but dangerous on `app.js`?
- [ ] `immutable` only works on files with dots in the name
- [ ] Browsers ignore `immutable` on unhashed URLs
- [x] A content-hashed URL changes when the content changes, so the old URL really never changes; `app.js` keeps its URL across deploys
- [ ] Hashed files are smaller, so caching them longer costs less disk
> `immutable` tells the browser not to revalidate while fresh. That is a promise about the URL. With a hash in the name, a new build produces a new URL, so the promise holds. On `app.js`, a deploy changes the content behind the same URL and users keep the old code until the year-long lifetime ends.
```

```quiz
Q: Two edits to a static file happen 300 ms apart. A client holding the first version revalidates with only `If-Modified-Since`. What is the risk?
- [x] Both versions have the same second-resolution `Last-Modified`, so the server may answer `304` and the client keeps the outdated first version
- [ ] The server rejects the date format and returns `400`
- [ ] The browser converts the date to an ETag automatically
- [ ] There is no risk; HTTP dates include milliseconds
> HTTP dates are accurate to one second. Two changes within the same second are indistinguishable, so date-based validation can wrongly confirm a stale copy. A content-based ETag changes whenever the bytes do.
```

## Quick revision {#quick-revision}

- HTTP cache = stored responses reused by browsers (private) and CDNs/proxies (shared); rules in RFC 9111.
- **Freshness**: no network while age < lifetime. Lifetime from `s-maxage` (shared) > `max-age` > `Expires − Date` > heuristic 10% of `Date − Last-Modified`. Age includes the `Age` header.
- **Validation**: stale copy + validator → conditional request → `304` (reuse body, refresh headers) or `200` (replace).
- `no-store` = never store. `no-cache` = store, revalidate every use. `private` = browser only. `public` = shared caches allowed (even with `Authorization`). `must-revalidate` = never serve stale unvalidated. `immutable` = do not revalidate while fresh.
- ETag: opaque version id; strong `"x"` vs weak `W/"x"`; `If-None-Match` uses weak comparison and beats `If-Modified-Since`; `If-Match` → `412` for safe updates.
- Last-Modified: 1-second resolution, clock- and file-time-dependent; prefer ETag.
- `Vary` adds request headers to the cache key; always `Vary: Accept-Encoding` with compression.
- SPA recipe: hashed assets `public, max-age=31536000, immutable`; HTML `no-cache` + ETag; user APIs `private`/`no-store`.
- `fetch` `cache` option: `default`, `no-store`, `reload`, `no-cache`, `force-cache`, `only-if-cached`; credentials do not bypass the cache.

## Key takeaways {#key-takeaways}

- Every response carries its own caching policy in `Cache-Control`; caches follow it, so the server is responsible for getting it right.
- Freshness is free but blind: during the freshness window a cache cannot learn that the server's content changed.
- Validation with an ETag costs a round trip but usually no body, which makes "always check" affordable for HTML.
- Long-lived caching is only safe when the URL changes with the content, which is why builds put content hashes in asset filenames.
- `no-cache` and `no-store` mean different things; personalised data must be `private` or `no-store`, never `public`.
- When debugging, check every layer — service worker, HTTP cache, CDN, library cache — and read DevTools' Size and Status columns before guessing.
