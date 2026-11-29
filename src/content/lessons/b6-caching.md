---
summary: Frontend caching keeps copies of server data and assets close to the user so screens appear instantly and the network is used less, while rules for freshness and invalidation stop those copies from lying. You will learn the layers — HTTP cache, API query cache, in-memory cache — and how to key, expire, deduplicate and invalidate each one.
difficulty: advanced
minutes: 55
objectives:
  - Design an HTTP caching policy for HTML, hashed assets and API responses using Cache-Control, ETags and Vary
  - Explain stale-while-revalidate at the HTTP and API-client levels and when stale data is acceptable
  - Implement an in-memory cache with request deduplication and bounded size
  - Choose invalidation strategies after mutations and avoid leaking private data through caches
---

## Introduction

Open a social app, tap a profile, go back, tap it again. The second time it appears instantly. Somewhere a copy of that profile was kept, and the app chose to show it rather than wait for the network. That choice is **caching**: storing a reusable copy of a response, asset or computed result closer to where it is needed, so the next request is faster or does not happen at all.

Caching is one of the most effective performance tools and one of the most common sources of bugs. Without it, every component mount refetches the same data, every navigation shows a spinner, and bandwidth is wasted. With careless caching, a user edits their name and still sees the old one, a deploy leaves browsers running last week's JavaScript, or — worst — one user's account page is served to another from a shared cache. The skill is not "add a cache"; it is deciding for each piece of data **what the key is, how long a copy may be trusted, and what makes it invalid**.

A frontend has several cache layers, each with different rules. The browser's **HTTP cache** stores responses according to headers the server sends. A CDN stores them in between. In the application, a **query cache** (TanStack Query, SWR, Apollo, RTK Query) holds API data with its own freshness rules. And small **in-memory caches** hold computed values or deduplicate requests. Service-worker caches for offline use are covered in [[b6-offline-pwa]].

## Before you start

- [[b3-http-caching]] — how the browser HTTP cache stores and reuses responses.
- [[b3-cache-control-directives]] — the individual `Cache-Control` directives.
- [[b4-tanstack-query]] — a widely used API query cache for React.
- [[b4-optimistic-updates]] — updating the cache before the server confirms a change.
- [[d5-cache-invalidation]] — the general problem of keeping copies consistent with the source.

## The intuition

A cache is a **leased copy of the truth**. The server owns the truth. When it hands you a copy, it can also hand you a lease: "you may use this for 60 seconds without asking", or "keep it, but check with me before each use". While the lease is valid you use the copy freely. When it expires you either ask again, or — if being slightly out of date is acceptable — use the copy now and ask in the background. And if you change the truth yourself (a mutation), you tear up your own leases for anything that change affects.

Each layer below is the same idea with different mechanics. The analogy has one weak point: a lease suggests the owner tracks who has copies, but HTTP servers generally do not; once a copy with `max-age=3600` is out, the server cannot recall it. That is why long lifetimes are given only to things that never change.

```mermaid title="Cache layers between a component and the origin"
flowchart LR
  C[Component] --> M["In-memory / query cache"]
  M --> SW["Service worker cache (optional)"]
  SW --> H["Browser HTTP cache"]
  H --> CDN["CDN / shared cache"]
  CDN --> O[Origin server]
```

## HTTP Caching Strategy {#b6-http-cache-strategy}

The **HTTP cache** is built into every browser and CDN. It stores responses and reuses them according to headers, mainly `Cache-Control`, without any application code. An **HTTP caching strategy** is the set of rules a team chooses for each type of response — HTML documents, JavaScript and CSS bundles, images, API responses — so that repeat visits are fast and deploys still reach users promptly.

### The vocabulary

A response is **fresh** while its age is below its `max-age`; a fresh response is used without contacting the server. After that it is **stale**, and the cache must **revalidate**: send a conditional request such as `If-None-Match: "abc123"` (using the `ETag` from the earlier response) or `If-Modified-Since`. If nothing changed, the server replies `304 Not Modified` with no body, and the cached copy gets a new freshness lifetime. This saves bandwidth but still costs a round trip.

The directives that matter most:

| Directive | Meaning |
|---|---|
| `max-age=N` | Fresh for N seconds in any cache |
| `s-maxage=N` | Overrides `max-age` for shared caches (CDNs, proxies) only |
| `no-cache` | May be stored, but must be revalidated before every use |
| `no-store` | Must not be stored at all |
| `private` | Only the user's browser may store it, not shared caches |
| `public` | Shared caches may store it, even for authenticated requests |
| `immutable` | Will never change during its lifetime; do not revalidate even on reload |
| `stale-while-revalidate=N` | After expiry, may be served stale for up to N more seconds while revalidating in the background |

The most common confusion: `no-cache` does **not** mean "do not cache"; it means "always check first". `no-store` is the one that forbids storing.

### The standard strategy for a web app

Modern build tools give every JavaScript, CSS, font and image file a **content hash** in its name, such as `app.3f9a1c.js`. If the content changes, the name changes. That makes a simple, robust strategy possible:

| Resource | Header | Why |
|---|---|---|
| Hashed assets (`/assets/app.3f9a1c.js`) | `public, max-age=31536000, immutable` | The URL changes when content changes, so a copy can live for a year |
| HTML documents (`/`, `/product/42`) | `no-cache` (or a short `max-age` with `s-maxage` at the CDN) | HTML references the current hashed assets; it must be checked so new deploys are seen |
| Public API data (`/api/catalog`) | `public, max-age=60, stale-while-revalidate=300` | Slightly stale data is fine; CDN absorbs load |
| Personal API data (`/api/me`) | `private, no-cache` or `no-store` | Must never be stored in a shared cache |

The flow on deploy: the new HTML points to `app.8b21d0.js`; browsers revalidate the HTML, see it changed, and fetch the new bundle. The old bundle stays cached harmlessly. If HTML were cached for a day, users would keep loading the old app for a day — and if the old hashed files had been deleted from the server, they would hit 404s when lazy-loading chunks. Keeping previous builds' assets available for a while after deploy avoids that "chunk load error".

### Vary and cache keys

By default a cache keys a response on its URL (and method). If the response depends on a request header — `Accept-Encoding` for compressed variants, `Accept-Language` for translations — the server must send `Vary: Accept-Encoding` (and so on) so caches keep separate copies. Varying on headers with many values, such as `Cookie` or `User-Agent`, fragments a CDN cache so badly it barely hits. A better design puts the variation in the URL (`/en/products`) or keeps personalised data out of cacheable responses entirely.

Browsers also **partition** their HTTP cache by top-level site (Chrome since version 86, and other major browsers similarly), so a library loaded from a public CDN by site A is not reused by site B. The old argument that a shared CDN URL gives "free cache hits from other sites" no longer holds.

### Security: never share private responses

The worst caching bug is a shared cache storing a personalised response. If `/api/me` is served with `public, max-age=60` behind a CDN, the next user to request it in that minute may receive the previous user's data. Rules: authenticated responses default to `private` or `no-store`; CDNs should be configured not to cache requests with `Authorization` headers or session cookies unless explicitly intended; and logout should clear client-side caches (the `Clear-Site-Data` response header can instruct the browser to clear its cache and storage for the origin).

> [!MISTAKE] Caching HTML for a long time
> Giving `index.html` a long `max-age` freezes users on an old deploy and can break lazy-loaded chunks. Cache hashed assets for a year and revalidate HTML.

## API Cache & Stale-While-Revalidate {#b6-api-swr}

**Stale-while-revalidate (SWR)** is a caching strategy: when data is requested and a cached copy exists but is past its freshness window, return the cached copy immediately and fetch a fresh one in the background, then update the screen when it arrives. The user sees something instantly, and it becomes correct a moment later. The name comes from the HTTP `stale-while-revalidate` directive (RFC 5861), and the same idea powers application-level **API caches** such as TanStack Query and the SWR library.

### Why the HTTP cache is not enough for API data

The HTTP cache works at the network layer and knows nothing about your UI. It cannot tell a component "the data you are showing just changed", cannot be invalidated by key after a mutation, and cannot share one in-flight request between three components that mount at once. Application query caches add exactly those things: data keyed by a meaningful key (`['user', 1]`, `['posts', { page: 2 }]`), subscribers that re-render when an entry changes, deduplication of concurrent requests, background refetching, and explicit invalidation.

### How a query cache behaves

Two time settings define the lifecycle of an entry. **Stale time** is how long data counts as fresh: within it, mounting a component reads from cache with no request. After it, the data is shown but refetched in the background on triggers such as a new component mounting, the window regaining focus, or the network reconnecting. **Garbage-collection time** (`gcTime` in TanStack Query v5, called `cacheTime` before v5) is how long an entry with no subscribers is kept in memory before deletion. In TanStack Query v5 the defaults are `staleTime: 0` — data is considered stale immediately, so it is revalidated on every new mount — and `gcTime` of five minutes.

The demo below implements the core of such a cache: deduplication of concurrent requests and SWR behaviour after a stale time.

```js title="query-cache.js"
// A tiny in-memory query cache: request deduping plus stale-while-revalidate.
function createQueryCache({ staleTime }) {
  const entries = new Map();  // key -> { data, fetchedAt }
  const inFlight = new Map(); // key -> Promise, so concurrent callers share one request

  function fetchFresh(key, fetcher) {
    if (inFlight.has(key)) return inFlight.get(key);
    const p = fetcher(key)
      .then((data) => { entries.set(key, { data, fetchedAt: Date.now() }); return data; })
      .finally(() => inFlight.delete(key));
    inFlight.set(key, p);
    return p;
  }

  async function get(key, fetcher) {
    const hit = entries.get(key);
    if (!hit) return { data: await fetchFresh(key, fetcher), source: 'network' };
    if (Date.now() - hit.fetchedAt < staleTime) return { data: hit.data, source: 'fresh cache' };
    fetchFresh(key, fetcher).catch(() => {}); // revalidate in the background
    return { data: hit.data, source: 'stale cache (revalidating)' };
  }

  return { get, invalidate: (key) => entries.delete(key) };
}

let calls = 0;
let version = 1;
const fetchUser = (key) => {
  calls++;
  return new Promise((resolve) => setTimeout(() => resolve(`${key} v${version}`), 50));
};

const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
const cache = createQueryCache({ staleTime: 100 });

(async () => {
  const [a, b] = await Promise.all([cache.get('user:1', fetchUser), cache.get('user:1', fetchUser)]);
  console.log(a, b, 'network calls:', calls);
  console.log(await cache.get('user:1', fetchUser), 'calls:', calls);
  version = 2;          // the server's copy changes
  await sleep(150);     // our entry is now older than staleTime
  console.log(await cache.get('user:1', fetchUser), 'calls:', calls);
  await sleep(60);      // background revalidation has finished
  console.log(await cache.get('user:1', fetchUser), 'calls:', calls);
})();
```

```output
{ data: 'user:1 v1', source: 'network' } { data: 'user:1 v1', source: 'network' } network calls: 1
{ data: 'user:1 v1', source: 'fresh cache' } calls: 1
{ data: 'user:1 v1', source: 'stale cache (revalidating)' } calls: 2
{ data: 'user:1 v2', source: 'fresh cache' } calls: 2
```

Step by step: two components ask for `user:1` at the same moment; the second finds the first request in `inFlight` and shares it, so there is one network call. An immediate second read is within the stale time and costs nothing. After 150 ms the server's data has changed and our entry is stale: the cache returns `v1` immediately and starts a background fetch. Once that finishes, the next read returns `v2`. In a real library, the background fetch would also notify subscribed components so they re-render without anyone calling `get` again.

### When is stale acceptable?

SWR is a product decision as much as a technical one. A news feed, a product list or a user's avatar can be a few seconds or minutes old without harm, so serving stale data instantly is a clear win. A bank balance just after a transfer, stock available at checkout, or permissions after a role change must not be shown stale without a signal. For those, set `staleTime: 0` and show a loading state, or show the stale value clearly marked as updating. Choose the stale time per query, not globally: user profile 5 minutes, notifications 30 seconds, a static country list `Infinity`.

### Invalidation after mutations

After the user changes data, every cached copy affected by that change is wrong. There are three common responses. **Invalidate and refetch**: mark matching keys stale (`queryClient.invalidateQueries({ queryKey: ['todos'] })` in TanStack Query) so active queries refetch. This is simplest and always correct, at the cost of a request. **Update from the response**: if the mutation returns the updated entity, write it into the cache directly with no extra request. **Optimistic update**: change the cache before the server answers, keep a snapshot, and roll back on error ([[b4-optimistic-updates]], [[b6-optimistic-sd]]); then revalidate to pick up any server-side changes. For example, after editing a profile the client writes the new name into the `['user', 1]` entry optimistically, rolls back if the server rejects it with a conflict, and finally revalidates to get the server's version.

The hard part is knowing which keys a mutation affects. Hierarchical keys help: invalidating `['posts']` matches `['posts', { page: 1 }]` and `['posts', 42]`. A new comment affects the post's comment list and probably its comment count in the feed. Writing these dependencies down per mutation is part of the design. Real-time events ([[b6-realtime-ui]]) are another invalidation source: a "post updated" event can invalidate or patch the matching key.

> [!INTERVIEW] Name the key, the freshness and the invalidation
> For each important piece of data, say three things: "keyed by user id, fresh for five minutes, invalidated after profile edits and on the `user.updated` event." That is a complete caching design for that data.

## In-Memory Cache & Request Deduping {#b6-memory-cache}

An **in-memory cache** is the simplest cache: a JavaScript `Map` or object that lives as long as the page, holding values that are expensive to fetch or compute. **Request deduplication** is a closely related technique: when several parts of the app ask for the same resource at the same moment, send one request and give every caller the same result. Both live entirely in the client, need no headers or libraries, and solve problems the HTTP cache cannot.

### Deduplicating requests

Imagine a page where the header, the sidebar and the main panel each need the current user. Each component calls `fetch('/api/me')` on mount. Three identical requests go out, even though the HTTP cache cannot help: none of the three responses has arrived yet when the others start, and `/api/me` is probably `no-cache` anyway. Deduplication stores the **promise** of an in-flight request under its key; later callers receive that same promise. When it settles, the entry is removed (or replaced with the cached data). The `inFlight` map in the query-cache example above is exactly this. The SWR library also applies a short deduplication window (two seconds by default) so that repeated calls in quick succession reuse the same result.

Two details matter. Remove failed promises from the map, otherwise one network error is cached forever. And think about cancellation: if one caller aborts with an `AbortController`, it should not cancel the shared request for the others ([[b3-abort-controller]]).

### Bounding the cache

A cache that only grows is a memory leak. A user who scrolls through 500 pages of a feed or opens 2,000 products in a long session will slowly fill memory. In-memory caches need an **eviction policy**. The usual choice is **Least Recently Used (LRU)**: when the cache is full, drop the entry that was used longest ago. A JavaScript `Map` remembers insertion order, so moving an entry to the end on each access gives an LRU in a few lines:

```js title="lru.js"
// A bounded LRU cache. Map keeps insertion order, so the first key is the least recently used.
class LruCache {
  constructor(max) { this.max = max; this.map = new Map(); }
  get(key) {
    if (!this.map.has(key)) return undefined;
    const value = this.map.get(key);
    this.map.delete(key);      // move to the most-recent end
    this.map.set(key, value);
    return value;
  }
  set(key, value) {
    this.map.delete(key);
    this.map.set(key, value);
    if (this.map.size > this.max) this.map.delete(this.map.keys().next().value);
  }
  keys() { return [...this.map.keys()]; }
}

const pages = new LruCache(3);
pages.set('/feed?page=1', '...');
pages.set('/feed?page=2', '...');
pages.set('/feed?page=3', '...');
pages.get('/feed?page=1');           // user scrolls back up
pages.set('/feed?page=4', '...');    // over capacity: evicts the least recently used
console.log(pages.keys());
```

```output
[ '/feed?page=3', '/feed?page=1', '/feed?page=4' ]
```

Page 1 was read after pages 2 and 3 were inserted, so it moved to the most-recent end. When page 4 pushed the size over three, page 2 — now the least recently used — was evicted. Query libraries take a different approach with the same aim: they evict entries that have had no subscribers for `gcTime`. Time-based expiry (TTL) can be combined with either.

### Keys must capture every input

A cache key must include every input that changes the result. A search cache keyed only by the query string will return English results to a user who switched to French, or one user's results to another after an account switch in the same tab. Include the locale, the user or tenant id, filters and sort order — and normalise them, so `{ sort: 'new', page: 1 }` and `{ page: 1, sort: 'new' }` produce the same key. Clear user-scoped caches on logout.

### Memoising computation

Some expensive values are computed rather than fetched: a filtered and sorted list of 10,000 rows, a parsed Markdown document, a formatted chart dataset. Memoising them (with `useMemo` in a component, or a module-level cache keyed by input) avoids repeating the work on every render ([[b4-memoization-perf]]). The same rules apply: key by all inputs, bound the size, and remember that a memoised value is only as fresh as its inputs.

| Layer | Lives | Keyed by | Invalidated by | Good for |
|---|---|---|---|---|
| HTTP cache | Across sessions (disk/memory) | URL (+ `Vary`) | Headers, URL change | Assets, public API responses |
| Query cache | The page session (optionally persisted) | Query key | Stale time, explicit invalidation, events | API data shown in UI |
| In-memory map / LRU | The page session | Your key | Eviction, TTL, manual clear | Dedupe, computed values, small lookups |

## In real systems

A typical React application serves hashed assets from a CDN with year-long immutable caching and revalidated HTML, uses TanStack Query or a similar library for all server state with per-query stale times, invalidates by key after mutations and on real-time events, and keeps a few small LRU caches for things like image dimensions or search suggestions ([[b6-search-architecture]]). Apps that need instant startup sometimes persist the query cache to IndexedDB and show it on the next visit while revalidating — the SWR idea across sessions, which must be cleared on logout and versioned when data shapes change.

## Trade-offs and alternatives

Longer freshness means fewer requests and faster screens but more chance of showing outdated data. Invalidate-and-refetch is simple and correct but costs a request; writing mutation responses into the cache is efficient but requires knowing every affected key. Optimistic updates feel instant but need rollback and conflict handling. Shared (CDN) caching gives the biggest scale wins but carries the highest risk of leaking private data. Persisting caches across sessions speeds startup but adds versioning and privacy concerns. Sometimes not caching is right: highly sensitive or rapidly changing data with `no-store` and a clear loading state.

## Common mistakes

- **Reading `no-cache` as "do not store".** It means "revalidate before use". Use `no-store` to forbid storage.
- **Long-caching HTML or unhashed assets.** Users get stuck on old deploys. Hash assets; revalidate HTML.
- **Personal data in shared caches.** Mark it `private` or `no-store` and configure the CDN to bypass authenticated requests.
- **Incomplete cache keys.** Results leak across locales, filters or users. Put every input in the key.
- **Unbounded in-memory caches.** Long sessions leak memory. Use LRU or time-based eviction.
- **Caching rejected promises.** One failure blocks all future attempts. Remove failed entries.
- **Forgetting invalidation after mutations.** Users see their own edits disappear. List affected keys per mutation.

## Interview perspective

In frontend design rounds caching usually appears within a larger question — a feed, a product page, an autocomplete. Strong answers treat it in layers: HTTP headers for assets and public data, a query cache for UI data, small in-memory caches for deduping and computation. Expect follow-ups such as "a user edits their profile and the old name still shows in the header — why and how do you fix it?" (the header's query was not invalidated; invalidate or update the `user` key), "how do you deploy without users getting stale JavaScript?" (hashed immutable assets, revalidated HTML, keep old chunks available), and "what could go wrong with putting a CDN in front of your API?" (shared caching of private responses, `Vary` fragmentation).

```quiz
Q: Which header lets a browser store `index.html` but forces it to check with the server before each use?
- [ ] `Cache-Control: no-store`
- [x] `Cache-Control: no-cache`
- [ ] `Cache-Control: max-age=31536000, immutable`
> `no-cache` allows storage but requires revalidation, typically answered with a cheap `304` if the HTML has not changed. `no-store` forbids storing at all, losing the 304 benefit. A year-long immutable lifetime would freeze users on an old deploy.
```

```quiz
Q: Three components mount together and each requests `/api/me`. What prevents three network requests?
- [ ] The HTTP cache, because the URL is identical
- [x] Request deduplication that shares one in-flight promise per key
- [ ] Setting `Vary: Cookie`
> None of the responses exist yet when the second and third requests start, so the HTTP cache has nothing to reuse (and personal responses are often `no-cache`). Storing the in-flight promise lets later callers share it. `Vary` only affects which stored responses match.
```

```quiz
Q: With stale-while-revalidate, what does the user see when they request data whose cached copy is past its stale time?
- [ ] A loading spinner until fresh data arrives
- [x] The cached copy immediately, replaced by fresh data when the background request finishes
- [ ] An error, because the copy has expired
> That is the defining behaviour: serve the stale copy now and revalidate in the background. A spinner is what happens with no cached copy (or when a team chooses not to show stale data), and expiry is not an error.
```

## Practice

1. Write the `Cache-Control` headers for a site with HTML pages, hashed bundles, product images, a public catalogue API and a `/api/cart` endpoint, with one sentence of justification each.
2. Extend `createQueryCache` with `subscribe(key, callback)` so components are notified when a background revalidation finishes.
3. List the query keys affected by "user deletes a comment" in a social app, and decide for each whether to invalidate, update directly or remove.
4. Add a TTL to `LruCache` so entries older than N milliseconds are treated as misses.

## Quick revision {#quick-revision}

- A cache is a leased copy of server truth: decide the key, the freshness window and the invalidation trigger.
- Fresh (age < `max-age`) → used without a request. Stale → revalidate with `ETag`/`If-None-Match` → `304` if unchanged.
- `no-cache` = store but revalidate; `no-store` = never store; `private` = browser only; `s-maxage` = shared caches; `immutable` = never revalidate.
- Strategy: hashed assets `max-age=31536000, immutable`; HTML revalidated; public API short `max-age` + `stale-while-revalidate`; personal API `private`/`no-store`.
- `Vary` adds headers to the key; avoid `Vary: Cookie`. Browser caches are partitioned per top-level site.
- Query cache: keys, stale time, `gcTime` (TanStack Query v5 defaults `staleTime: 0`, `gcTime` 5 min), refetch on mount/focus/reconnect, dedupe.
- After mutations: invalidate and refetch, write the response into the cache, or update optimistically with rollback.
- In-memory: dedupe by storing in-flight promises (delete on failure), bound with LRU/TTL, keys include every input, clear on logout.

## Key takeaways {#key-takeaways}

- Every cache needs three decisions: what the key is, how long a copy is trusted, and what invalidates it.
- Content-hashed assets can be cached for a year; HTML must be revalidated so deploys reach users.
- Stale-while-revalidate trades a short window of outdated data for instant screens — choose it per query based on how harmful staleness is.
- Query caches add what HTTP caching lacks: keys, subscribers, deduplication and explicit invalidation after mutations.
- Bound in-memory caches, key them completely, and never let personal data reach a shared cache.
