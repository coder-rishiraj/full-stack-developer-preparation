---
summary: HTTP caching decides whether a browser or CDN may reuse a response without asking the server, and getting it wrong means either slow pages or users stuck on old code. You will learn how freshness and revalidation work and how to design a caching strategy for HTML, hashed assets, APIs and private data.
difficulty: intermediate
minutes: 40
objectives:
  - Explain freshness, staleness and revalidation, and what `max-age`, `no-cache`, `no-store` and `private` each change
  - Trace a conditional request with `ETag` / `If-None-Match` and explain when a `304` is returned
  - Design cache headers for HTML, fingerprinted assets, public APIs and personalised responses
  - Choose between long-lived caching with URL versioning, `stale-while-revalidate` and CDN purging
  - Debug common caching bugs such as stale HTML referencing deleted assets and cached private data
---

## Introduction

Every time a page loads, the browser may need dozens of files: the HTML document, JavaScript bundles, CSS, fonts, images, and API responses. Downloading all of them on every visit wastes the user's time and your bandwidth. Reusing an old copy when it has changed shows the user broken or outdated content. **HTTP caching** is the set of rules, carried in response headers, that tells every cache between the server and the user exactly how long a response may be reused and how to check whether it is still current.

There are several caches on the path. The **browser cache** (a private cache, one per user profile) stores responses on disk and in memory. **Shared caches** — CDNs and reverse proxies — store one copy and serve it to many users. A **service worker** can add its own programmable cache on top. All the standard HTTP ones follow the same model, defined in RFC 9111.

In an interview, "design a caching strategy" is a design question, not a trivia question. The interviewer wants to hear that different kinds of resources need different rules, why, and how you ship a new version without users getting stuck on the old one.

## Before you start

- **HTTP requests and responses** — status codes and headers. See [[b3-fetch]].
- **Cache-Control directives** in detail. See [[b3-cache-control-directives]] and [[b3-http-caching]].
- **Where browsers store cached responses** (memory vs disk). See [[b3-memory-disk-cache]].

## The intuition

Think of a carton of milk with a "best before" date. Before the date, you drink it without asking anyone — that is a **fresh** response, reused with no network request. After the date, you do not throw it away immediately; you ask the shop "is the milk I have still fine?" If the shop says "yes, same batch", you keep drinking it without buying a new carton. That question is **revalidation**, and the short "yes, same batch" answer is a `304 Not Modified` response, which carries no body.

Some products should never be kept at all (a receipt with your card details): that is `no-store`. Some may only sit in *your* fridge, not the shared office fridge: that is `private`. And some never change once printed, because a new edition gets a new name: those are fingerprinted assets with a one-year lifetime.

## Freshness: may I reuse this without asking?

A stored response is **fresh** while its **age** (how long since the server generated it) is less than its **freshness lifetime**. The lifetime comes from:

- `Cache-Control: max-age=N` — fresh for N seconds. This is the main control.
- `s-maxage=N` — overrides `max-age` for shared caches (CDNs) only.
- `Expires: <date>` — an older absolute-date header, ignored when `max-age` is present.
- **Heuristic freshness** — if none of these is present but `Last-Modified` is, caches may guess a lifetime. A common heuristic is 10% of the time since last modification. This surprises people: a response with *no* caching headers can still be cached. Always send explicit headers.

When a response is fresh, the browser uses it without any network request. In DevTools, the Network panel shows these as served "(memory cache)" or "(disk cache)" with no request timing. See [[b3-devtools-network]].

## Revalidation: is my stale copy still good?

When a response is **stale**, the cache can send a **conditional request** that includes a validator from the stored response:

- `ETag` — an opaque identifier for this version, often a content hash. The cache sends it back in `If-None-Match`.
- `Last-Modified` — a timestamp. The cache sends it back in `If-Modified-Since`. Timestamps have one-second resolution, so `ETag` is more precise.

If the resource is unchanged, the server replies `304 Not Modified` with no body, and the cache refreshes its copy's metadata. If it changed, the server sends `200` with the new body. Revalidation still costs a round trip, but saves the transfer. See [[b3-cache-validation]] and [[b3-etag]].

```js title="etag-handler.js"
// A server handler that supports conditional requests with ETag
const body = JSON.stringify({ plan: 'pro', seats: 12 });

function etagOf(text) {
  // Tiny FNV-1a hash; real servers use a content hash or a version number
  let h = 0x811c9dc5;
  for (let i = 0; i < text.length; i++) h = Math.imul(h ^ text.charCodeAt(i), 0x01000193);
  return `"${(h >>> 0).toString(16)}"`;
}

function handle(requestHeaders) {
  const etag = etagOf(body);
  const headers = { 'Cache-Control': 'no-cache', ETag: etag };
  if (requestHeaders['if-none-match'] === etag) {
    return { status: 304, headers, body: '' }; // "your copy is still good"
  }
  return { status: 200, headers, body };
}

const first = handle({});
console.log(first.status, first.headers.ETag, first.body.length, 'bytes');

const second = handle({ 'if-none-match': first.headers.ETag });
console.log(second.status, second.body.length, 'bytes');
```

```output
200 "ec61e832" 25 bytes
304 0 bytes
```

The first request has no validator, so the server sends the full body and an `ETag`. The second request carries that `ETag` in `If-None-Match`; it matches, so the server answers `304` with an empty body. For a 25-byte JSON this saves little, but for a 300 KB HTML page or a large API payload on a slow connection it saves most of the time. A real `ETag` must change whenever the body changes; if you hash only part of the response, or use a value that is not unique across servers behind a load balancer, clients will either revalidate needlessly or keep stale data.

## The directives that matter

| Directive | Meaning | Common misreading |
|---|---|---|
| `max-age=N` | Fresh for N seconds in any cache | — |
| `s-maxage=N` | Lifetime for shared caches only | — |
| `no-cache` | May be stored, but must be revalidated before every use | "Do not cache" — that is `no-store` |
| `no-store` | Must not be stored anywhere | — |
| `private` | Only the user's browser may store it; CDNs must not | "Encrypted" — it is about who may store it |
| `public` | Shared caches may store it, even for authenticated requests | Needed for every cached asset — usually not |
| `immutable` | Will never change during its lifetime; do not revalidate on reload | — |
| `stale-while-revalidate=N` | After expiry, serve stale for up to N more seconds while revalidating in the background | — |
| `stale-if-error=N` | Serve stale for up to N seconds if the origin errors | — |
| `must-revalidate` | Once stale, never serve without successful revalidation | Same as `no-cache` — it only applies after expiry |

The following model puts the decision order into code. It is simplified — real caches also handle `Vary`, `private`, heuristics and request directives — but it shows how the directives combine.

```js title="cache-decision.js"
// A simplified model of how a browser cache decides what to do with a stored response
function parseCacheControl(header) {
  const out = {};
  for (const part of header.split(',')) {
    const [k, v] = part.trim().toLowerCase().split('=');
    out[k] = v === undefined ? true : Number(v);
  }
  return out;
}

function decide(cacheControl, ageSeconds) {
  const cc = parseCacheControl(cacheControl);
  if (cc['no-store']) return 'not stored: always go to network';
  if (cc['no-cache']) return 'revalidate with server before use';
  const maxAge = cc['max-age'] ?? 0;
  if (ageSeconds < maxAge) return 'fresh: serve from cache, no request';
  const swr = cc['stale-while-revalidate'] ?? 0;
  if (ageSeconds < maxAge + swr) return 'stale: serve cached, revalidate in background';
  return 'stale: revalidate (conditional request) before use';
}

const cases = [
  ['public, max-age=31536000, immutable', 86400],
  ['no-cache', 5],
  ['no-store', 0],
  ['max-age=60, stale-while-revalidate=300', 30],
  ['max-age=60, stale-while-revalidate=300', 200],
  ['max-age=60, stale-while-revalidate=300', 500],
];
for (const [cc, age] of cases) console.log(`${cc} | age ${age}s -> ${decide(cc, age)}`);
```

```output
public, max-age=31536000, immutable | age 86400s -> fresh: serve from cache, no request
no-cache | age 5s -> revalidate with server before use
no-store | age 0s -> not stored: always go to network
max-age=60, stale-while-revalidate=300 | age 30s -> fresh: serve from cache, no request
max-age=60, stale-while-revalidate=300 | age 200s -> stale: serve cached, revalidate in background
max-age=60, stale-while-revalidate=300 | age 500s -> stale: revalidate (conditional request) before use
```

Read the last three lines as a timeline for one response: fresh for the first minute, then for the next five minutes the user gets an instant (slightly old) answer while the cache fetches a new one, and after that the user waits for revalidation. `stale-while-revalidate` is how you get "always fast, rarely more than a few minutes old". It is widely supported by CDNs and in Chromium and Firefox; check current support in other browsers before depending on it for browser caching. See [[b3-stale-while-revalidate]].

## Designing the strategy

The core idea of a good strategy is to **separate resources that change at a known URL from resources whose URL changes when their content does**.

### Fingerprinted static assets: cache forever

Build tools (Vite, webpack, esbuild) emit files such as `app.3f9a1c.js`, where the hash comes from the content. A new build with different code produces a different file name. Because a given URL's content can never change, it is safe to cache it for a year:

```http title="Response header for /assets/app.3f9a1c.js"
Cache-Control: public, max-age=31536000, immutable
```

Returning users then load those assets with zero network requests. Deploying is safe because the new HTML references new names. This is **cache busting by URL**; see [[b3-cache-busting]] and [[b3-fingerprinting-assets]]. The `public` keyword is only needed if the request carried `Authorization`; it is harmless otherwise.

### HTML documents: always check

The HTML is the entry point that names all the hashed assets, and its URL (`/`, `/pricing`) never changes. If HTML were cached for an hour, users could keep loading the previous build for an hour. So HTML is usually served with:

```http title="Response header for /index.html"
Cache-Control: no-cache
ETag: "b7e1-9a2f"
```

Every navigation revalidates; an unchanged page costs only a small `304`. Some sites use a short `max-age` (for example 60 seconds) at the CDN with `s-maxage` and keep `no-cache` for browsers, so the CDN absorbs traffic while browsers still check.

### APIs and data

Public, shared data (a product catalogue, exchange rates) can use `max-age` plus `stale-while-revalidate`, often with `s-maxage` so the CDN serves most traffic. Personalised responses (`/api/me`, a cart) must be `private` so no shared cache stores one user's data and serves it to another, often with `no-cache` so the browser checks each time. Sensitive responses (banking pages, tokens) should be `no-store`.

### `Vary`

If a response depends on a request header — `Accept-Encoding` (gzip vs Brotli), `Accept-Language`, or a cookie — the server must send `Vary: <header>` so the cache stores separate entries per value. Forgetting `Vary` can serve a German page to an English user. `Vary: Cookie` effectively makes a response uncacheable in shared caches, because almost every user's cookie differs.

| Resource | Suggested headers | Why |
|---|---|---|
| `/assets/app.3f9a1c.js`, fonts, hashed images | `public, max-age=31536000, immutable` | URL changes when content changes |
| HTML documents | `no-cache` + `ETag` | Must always point at the latest build |
| Unversioned images (`/logo.png`) | `max-age=86400` + `ETag` | Moderate lifetime; cannot bust by URL |
| Public API | `max-age=60, stale-while-revalidate=300` (`s-maxage` for CDN) | Fast and nearly current |
| User-specific API | `private, no-cache` + `ETag` | Never in a shared cache |
| Secrets, payment pages | `no-store` | Never stored |

## How it works internally

A browser cache is keyed by URL and method (practically only `GET` is cached), plus the request headers named in `Vary`. Since 2020–2021, major browsers also **partition** the HTTP cache by the top-level site: a font loaded on `site-a.example` is cached separately from the same font loaded on `site-b.example`, which stops cross-site tracking through cache timing but means "shared CDN libraries are already cached" is no longer true. See [[b3-cache-partitioning]].

Reloads change the rules. A normal reload revalidates the main document; how subresources are treated varies by browser, which is why `immutable` exists. A hard reload (Shift+Reload) bypasses the cache. In `fetch`, the `cache` option (`'no-store'`, `'reload'`, `'no-cache'`, `'force-cache'`) overrides the default behaviour for one request; see [[b3-fetch-cache]].

```mermaid title="Browser cache decision for a GET request"
flowchart TD
  A["GET request"] --> B{"Stored response?"}
  B -->|no| N["Fetch from network, store if allowed"]
  B -->|yes| C{"Fresh?"}
  C -->|yes| D["Use cached copy, no request"]
  C -->|no| E{"Has ETag or Last-Modified?"}
  E -->|yes| F["Conditional request"]
  E -->|no| N
  F --> G{"Server reply"}
  G -->|304| H["Reuse body, update headers"]
  G -->|200| I["Replace stored copy"]
```

## In real systems

A typical single-page app deployed to a CDN: the build step uploads hashed assets first, then uploads `index.html` last so no HTML ever points at assets that are not there yet. Old asset versions are kept for days, because users with an already-open tab will lazy-load chunks from the *previous* build. The CDN caches HTML for a short `s-maxage` and is purged on deploy; browsers get `no-cache`. APIs behind the CDN use `s-maxage` for public endpoints and `private` for everything that depends on the session. A service worker may precache the app shell for offline use, which adds its own versioning concerns ([[b3-service-worker-cache]]).

## Trade-offs and alternatives

Long lifetimes give the best repeat-visit performance and lowest server cost, but require URL versioning; without it, you cannot take back a cached response short of users clearing their cache. Short lifetimes and `no-cache` keep data current at the cost of round trips. `stale-while-revalidate` trades a bounded amount of staleness for latency. **CDN purging** lets you invalidate shared caches immediately, but it cannot reach browser caches — which is the strongest argument for versioned URLs over long `max-age` on unversioned ones.

## Common mistakes

- **Reading `no-cache` as "don't cache".** It means "revalidate every time". Use `no-store` to prevent storage.
- **Long `max-age` on HTML.** Users load an old build that may reference deleted chunks, producing "ChunkLoadError" crashes. Keep HTML on `no-cache`.
- **Deleting old assets on deploy.** Open tabs still request them. Keep previous builds' assets for a while.
- **Caching personalised responses publicly.** Missing `private` lets a CDN serve one user's data to another. Treat this as a security bug.
- **No caching headers at all.** Heuristic caching may kick in and keep a response for hours.
- **Forgetting `Vary`.** A compressed or localised response is served to a client that cannot use it.
- **Relying on query strings like `?v=2` everywhere.** It works, but some old proxies ignored query strings; content hashes in file names are more robust and automatic.

## Interview perspective

**"Design the caching for a React SPA on a CDN."** Walk through resource classes: hashed assets one year `immutable`; `index.html` `no-cache` with `ETag` (short `s-maxage` plus purge at the CDN); public API with `max-age` and `stale-while-revalidate`; user data `private`; secrets `no-store`. Mention deploy order and keeping old assets.

**"What is the difference between `no-cache` and `no-store`?"** Stored-but-revalidate versus never stored.

**"How do you force users to get a new version?"** Change the URL (content hash) for assets; keep HTML revalidating; purge the CDN. You cannot remotely clear a browser's fresh cached copy of an unversioned URL.

**Follow-up: "What does a 304 save?"** The body transfer, not the round trip.

> [!TIP] Frame the answer around URLs
> Start with "Is this URL's content allowed to change?" If no, cache it forever. If yes, it must be revalidated, and you choose how stale you can tolerate.

## Practice

1. A user reports a blank page after a deploy, with "Failed to fetch dynamically imported module" in the console. Explain how cache headers and deploy steps caused it and fix both.
2. Write headers for `/api/products` (same for every user, updated every few minutes) and `/api/cart`.
3. An image at `/avatar/42.png` changes when the user uploads a new one. Propose two ways to keep it cached without showing an old avatar for long.

```quiz
Q: A response has `Cache-Control: no-cache` and an `ETag`. What happens on the next request for it?
- [ ] The browser never stores it, so it downloads the full response again
- [x] The browser sends a conditional request with `If-None-Match` and reuses its copy if the server answers 304
- [ ] The browser uses its copy without contacting the server for a default period
- [ ] The CDN stores it but the browser does not
> `no-cache` allows storage but requires revalidation before every use. `no-store` is the directive that prevents storage.
```

```quiz
Q: Why is it safe to give `/assets/app.3f9a1c.js` a one-year `max-age` but not `/index.html`?
- [ ] JavaScript files are smaller than HTML
- [ ] Browsers ignore `max-age` on HTML
- [x] The asset's name changes whenever its content changes, while the HTML's URL stays the same across deploys
- [ ] `immutable` only works on JavaScript files
> A fingerprinted URL always has the same content, so a cached copy can never be wrong. The HTML URL is reused, so a long lifetime would pin users to an old build.
```

```quiz
Q: Which header combination prevents a CDN from serving one user's account data to another user?
- [ ] `Cache-Control: public, max-age=60`
- [ ] `Cache-Control: no-cache`
- [x] `Cache-Control: private` (or `no-store`)
- [ ] `Cache-Control: immutable`
> `private` forbids shared caches from storing the response; `no-store` forbids all caches. `no-cache` alone still allows a shared cache to store and revalidate it.
```

## Quick revision {#quick-revision}

- Fresh = age < `max-age` (or `s-maxage` for CDNs) → reuse with no request. Stale → revalidate.
- Revalidation: `If-None-Match` (ETag) / `If-Modified-Since` → `304` (no body) or `200`.
- `no-cache` = store but always revalidate. `no-store` = never store. `private` = browser only.
- `immutable` = do not revalidate on reload. `stale-while-revalidate` = serve stale, refresh in background.
- Strategy: hashed assets 1 year `immutable`; HTML `no-cache` + ETag; public API short `max-age` + SWR; user data `private`; secrets `no-store`.
- `Vary` for header-dependent responses; cache partitioned by top-level site.
- Deploy: upload assets before HTML; keep old assets; purge CDN for HTML.

## Key takeaways {#key-takeaways}

- Caching is a contract written in response headers that every cache on the path obeys.
- The decisive question is whether a URL's content can change; immutable URLs get long lifetimes, mutable ones get revalidation.
- `no-cache` and `no-store` are different, and confusing them is the most common caching bug.
- Never let a shared cache store personalised data; use `private` or `no-store`.
- You cannot recall a fresh response from browsers, so ship changes through new URLs and keep HTML revalidating.
