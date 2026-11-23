---
summary: A service worker can intercept every request its pages make and answer from a cache your own code manages, through the Cache API. You will learn how that cache differs from the HTTP cache, the standard strategies for using it (cache-first, network-first, stale-while-revalidate), and how to version and clean it so users are never stuck on old files.
difficulty: intermediate
minutes: 40
objectives:
  - Explain how the Cache API differs from the browser's HTTP cache in who controls it, how entries expire and where it sits in a request
  - Implement precaching in the install event and versioned cleanup in the activate event
  - Choose between cache-first, network-first, stale-while-revalidate, cache-only and network-only for a given resource
  - Debug stale content caused by a service worker or by the HTTP cache underneath it
---

## Introduction

The HTTP cache ([[b3-http-caching]]) is automatic: the server sends headers and the browser obeys them. That is convenient, but it gives the page no control. You cannot say "if the network is down, show the last version of this article", or "show the cached product list instantly, then refresh it". And when the device is offline, the HTTP cache can serve only resources that happen to be fresh.

A **service worker** fills that gap. It is a script the browser runs in the background, separate from any page, that can intercept every network request made by the pages it controls ([[b3-service-workers]]). Paired with the **Cache API** — a store of request/response pairs that your code reads and writes — it lets you decide, per request, whether to answer from storage, from the network, or from both. This is how Progressive Web Apps work offline and how many sites make repeat visits feel instant.

This lesson is an overview of the caching side: the Cache API ([[b3-sw-cache-api]] goes deeper), the caching strategies, and the lifecycle rules that keep the cache correct. Offline pages are covered in [[b3-sw-offline]].

## Before you start

- **HTTP caching** — freshness, validation and `Cache-Control`. See [[b3-http-caching]].
- **Service workers** — registration, scope, and the install/activate/fetch events. See [[b3-service-workers]].
- **Promises and `async`/`await`** — every Cache API method returns a promise.
- **`fetch` and `Response`** — see [[b3-fetch]].

## The intuition

The HTTP cache is like a building's automatic mail room: packages arrive with labels ("keep for a day"), and staff follow the labels. A service worker is a personal assistant standing at your office door who intercepts every request you make. The assistant keeps their own cupboard (the Cache API) and follows *your* instructions, not the labels: "always give me the cupboard copy of the logo", "for the news, try the mail room first and use the cupboard if it is closed".

The analogy also shows the danger. The assistant never throws anything out unless told to. If you tell them to always use the cupboard copy of `app.js` and never update it, you will get the old `app.js` forever.

## The Cache API

The Cache API stores **`Request` → `Response` pairs** in named caches belonging to an origin. It is available in service workers and, in secure contexts, on `window` too, through the global `caches` object.

```js title="Browser only"
const cache = await caches.open('static-v3');      // create or open by name
await cache.addAll(['/', '/styles.css', '/app.js']); // fetch and store each
const hit = await cache.match('/styles.css');       // Response or undefined
await cache.put('/offline.html', new Response('<h1>Offline</h1>', {
  headers: { 'Content-Type': 'text/html' },
}));
await cache.delete('/app.js');
const names = await caches.keys();                  // ['static-v3', ...]
await caches.delete('static-v2');                   // remove a whole cache
```

This block needs a browser page or service worker in a secure context and was not run here. Its behaviour differs from the HTTP cache in ways that matter:

| | HTTP cache | Cache API |
|---|---|---|
| Who writes entries | The browser, following response headers | Your code, explicitly |
| Expiry | `max-age`, validation, eviction | None — entries stay until you delete them or storage is cleared |
| Reads `Cache-Control`? | Yes | No; it stores whatever you `put` |
| Scope | Browser profile, partitioned by site | One origin (partitioned too when used in a third-party context) |
| Survives "clear cache" in DevTools | No | Only cleared with site data/storage |
| Size limit | Browser-managed share of disk | The origin's storage quota ([[b3-storage-quota]]) |

`cache.match` matches on the URL and method, and by default respects the stored response's `Vary` header. It ignores freshness completely: an entry stored a year ago matches as readily as one stored a second ago. If you want expiry, you implement it — for example by storing a timestamp header and checking it, or by using a library such as Workbox's expiration plugin.

`addAll` is atomic: if any one request fails or returns a non-OK status, nothing is stored and the promise rejects. That makes it the right tool for precaching an app shell, where a partial set of files would be worse than none.

## Where the service worker sits

A page's request first goes to the controlling service worker's `fetch` event. Whatever the worker does, if it calls `fetch()` that request then goes through the normal HTTP cache and network. So there are two caches in series: yours, then the browser's.

```mermaid title="A request from a controlled page"
sequenceDiagram
  participant P as Page
  participant SW as Service worker
  participant C as Cache API
  participant H as HTTP cache
  participant N as Network
  P->>SW: fetch event for /app.js
  SW->>C: caches.match(request)
  alt cached
    C-->>SW: Response
  else not cached
    SW->>H: fetch(request)
    H->>N: only if not fresh in HTTP cache
    N-->>H: response
    H-->>SW: response
    SW->>C: cache.put(request, copy)
  end
  SW-->>P: respondWith(response)
```

The consequence: a service worker that "fetches the latest version" can still receive a stale copy from the HTTP cache if the response had a long `max-age`. When precaching, request versioned URLs, or pass `{ cache: 'reload' }` / `{ cache: 'no-cache' }` to bypass or revalidate the HTTP cache.

## Caching strategies

A **strategy** is the rule a `fetch` handler uses to combine cache and network. Five cover almost every case.

**Cache-first** (also "cache falling back to network"): answer from the cache if present, otherwise fetch and store. Fastest, works offline, but never updates an entry on its own. Right for fingerprinted assets whose URL changes with their content ([[b3-fingerprinting-assets]]), fonts and images.

**Network-first** (also "network falling back to cache"): try the network; if it fails (offline, or after a timeout you choose), use the cache. Always fresh when online. Right for HTML pages and API data where correctness matters more than speed. Its weakness is a slow but working connection: without a timeout, the user waits for the network.

**Stale-while-revalidate**: answer from the cache immediately if present, and at the same time fetch a fresh copy to update the cache for next time. Fast and self-updating, but the user sees data one visit old. Right for avatars, non-critical API data, and content where "slightly old" is acceptable. The HTTP version of the same idea is [[b3-stale-while-revalidate]].

**Cache-only**: answer only from the cache. Used for precached app-shell files that must be served without touching the network.

**Network-only**: never use the cache. Used for requests that must not be stored or replayed, such as `POST`s, payments and analytics.

The program below models the first three strategies with a `Map` as the cache and a fake network that can be switched off. It is a simulation in plain JavaScript — the real handlers follow — so you can run it anywhere and see how each strategy answers.

```js title="strategies.js"
const cache = new Map([['/news', 'news@v1']]);
let online = true;
let serverVersion = 'news@v2';

async function network(url) {
  if (!online) throw new Error('offline');
  return serverVersion;
}

async function cacheFirst(url) {
  if (cache.has(url)) return `${cache.get(url)} (cache)`;
  const body = await network(url);
  cache.set(url, body);
  return `${body} (network)`;
}

async function networkFirst(url) {
  try {
    const body = await network(url);
    cache.set(url, body);
    return `${body} (network)`;
  } catch {
    return cache.has(url) ? `${cache.get(url)} (cache, offline)` : 'error';
  }
}

async function staleWhileRevalidate(url) {
  const cached = cache.get(url);
  const refresh = network(url).then((body) => cache.set(url, body)).catch(() => {});
  if (cached) return `${cached} (cache, refreshing)`;
  await refresh;
  return `${cache.get(url)} (network)`;
}

async function main() {
  console.log('cache-first:   ', await cacheFirst('/news'));
  console.log('swr, 1st call: ', await staleWhileRevalidate('/news'));
  await Promise.resolve(); // let the background refresh finish
  console.log('swr, 2nd call: ', await staleWhileRevalidate('/news'));
  serverVersion = 'news@v3';
  online = false;
  console.log('network-first: ', await networkFirst('/news'));
  online = true;
  console.log('network-first: ', await networkFirst('/news'));
}
main();
```

```output
cache-first:    news@v1 (cache)
swr, 1st call:  news@v1 (cache, refreshing)
swr, 2nd call:  news@v2 (cache, refreshing)
network-first:  news@v2 (cache, offline)
network-first:  news@v3 (network)
```

Cache-first returns `v1` even though the server has `v2`: it never looks. The first stale-while-revalidate call also returns `v1`, but starts a refresh; by the second call the cache holds `v2`. Network-first offline falls back to what the cache had, then online returns the newest `v3`. In this simulation the background refresh completes after one microtask because the fake network resolves immediately; with a real network it completes whenever the response arrives, so the second call might still see the old value.

## A real service worker

The worker below precaches an app shell during `install`, deletes old caches during `activate`, and routes requests by type in `fetch`. It runs only as a registered service worker in a browser and was not executed here.

```js title="sw.js (browser only)"
const VERSION = 'v3';
const SHELL = `shell-${VERSION}`;
const RUNTIME = `runtime-${VERSION}`;
const SHELL_FILES = ['/', '/offline.html', '/assets/app.3f9a1c.js', '/assets/app.8c21d0.css'];

self.addEventListener('install', (event) => {
  // The worker is not installed until this promise settles.
  event.waitUntil(
    caches.open(SHELL).then((cache) =>
      cache.addAll(SHELL_FILES.map((url) => new Request(url, { cache: 'reload' }))),
    ),
  );
});

self.addEventListener('activate', (event) => {
  // Remove caches from earlier versions so old files cannot be served.
  event.waitUntil(
    caches.keys().then((names) =>
      Promise.all(names.filter((n) => ![SHELL, RUNTIME].includes(n)).map((n) => caches.delete(n))),
    ),
  );
});

self.addEventListener('fetch', (event) => {
  const { request } = event;
  if (request.method !== 'GET') return; // network-only: let the browser handle it

  if (request.mode === 'navigate') {
    // HTML: network-first, offline page as the last resort.
    event.respondWith(
      fetch(request).catch(async () => (await caches.match(request)) ?? caches.match('/offline.html')),
    );
    return;
  }

  if (new URL(request.url).pathname.startsWith('/assets/')) {
    // Hashed assets never change at a given URL: cache-first.
    event.respondWith(
      caches.match(request).then((hit) => hit ?? fetchAndStore(request)),
    );
  }
});

async function fetchAndStore(request) {
  const response = await fetch(request);
  if (response.ok) {
    const cache = await caches.open(RUNTIME);
    await cache.put(request, response.clone()); // a body can be read only once
  }
  return response;
}
```

Walk through the important choices. The cache names include a version, so a new worker writes to new caches and `activate` deletes the old ones; without that cleanup, old files accumulate and might be served. `{ cache: 'reload' }` in `install` stops the precache from picking up stale copies from the HTTP cache. `response.clone()` is needed because a `Response` body is a stream that can be consumed once: one copy goes into the cache, the other to the page. Non-`GET` requests and URLs the handler does not route fall through to the browser's normal behaviour because `respondWith` is never called. Only `ok` responses are stored, so a temporary `500` is not cached forever.

### Updates and the lifecycle

When you deploy a changed `sw.js`, the browser notices the byte difference on its next update check (on navigation, and at least every 24 hours). The new worker installs alongside the old one but **waits** until every tab controlled by the old worker closes. Only then does it activate and clean up. This protects running pages from having their files deleted mid-session, but it also means users can run the old version for a long time. `self.skipWaiting()` and `clients.claim()` make the new worker take over immediately; use them only if old pages can cope with new assets. By default (the registration option `updateViaCache: 'imports'`) the browser bypasses the HTTP cache when it checks `sw.js` itself, while scripts loaded with `importScripts` may still come from the HTTP cache, for at most 24 hours. Serving `sw.js` with `no-cache` remains a sensible safety net.

## In real systems

Most production sites use **Workbox**, Google's service-worker library, rather than hand-written handlers. Its build plugins generate a precache manifest of hashed files with revision info, and its routing module expresses strategies declaratively (`new StaleWhileRevalidate()`, `new NetworkFirst({ networkTimeoutSeconds: 3 })`) with plugins for expiration and cache size limits. Frameworks such as Next.js and Vite have PWA plugins built on Workbox. Chrome DevTools' Application panel ([[b3-devtools-service-workers]]) shows registered workers, lets you tick "Update on reload" and "Bypass for network", and lists Cache Storage contents.

## Trade-offs and alternatives

A service worker cache gives offline support and precise control that headers cannot express. The costs are real: it is code that can have bugs, it can serve stale content indefinitely, it uses the origin's storage quota, and its first install costs bandwidth for files the user may never need. For a site that does not need offline support, well-chosen HTTP headers often give most of the benefit with none of the risk. For client data rather than files, IndexedDB ([[b3-indexeddb]]) is usually the better store.

## Common mistakes

**No version in cache names, no cleanup in `activate`.** Old caches keep serving old files after deploys. Fix: version the names and delete everything else on activate.

**Cache-first for HTML.** The page shell never updates; users see the old site until they clear data. Fix: network-first or stale-while-revalidate for navigations.

**Caching error and opaque responses.** A cross-origin `no-cors` request returns an **opaque** response whose status is reported as `0`, so you cannot tell success from failure — and browsers count each opaque response as a large padded size against the quota. Fix: check `response.ok`, and use CORS for cross-origin resources you cache.

**Forgetting the HTTP cache under the worker.** The worker "fetches" a fresh copy but receives a stale one from the HTTP cache. Fix: versioned URLs or `{ cache: 'no-cache' }`.

**Long `Cache-Control` on `sw.js`.** Updates are delayed. Fix: serve it with `no-cache`.

## Interview perspective

Common questions are "How does a service worker cache differ from the HTTP cache?" (programmatic, no expiry, sits in front, origin-scoped, quota-limited) and "Which strategy would you use for X?" Good answers justify the choice by how often the resource changes and how bad stale content would be: hashed assets cache-first, HTML network-first, avatars and feeds stale-while-revalidate, payments network-only. A senior follow-up is "How do you ship an update without breaking open tabs?" — versioned caches, cleanup in `activate`, waiting by default, and a prompt asking the user to reload when a new worker is waiting.

## Practice

1. Change `strategies.js` so the network takes 50 ms (`await new Promise(r => setTimeout(r, 50))`) and give `networkFirst` a 20 ms timeout that falls back to the cache. Show the output with the network online.
2. Add an expiry rule to the simulated `cacheFirst`: store a timestamp with each entry and treat entries older than 60 seconds as misses.
3. In `sw.js`, add a stale-while-revalidate route for `/api/feed` that keeps the page responsive and updates the cache in the background, making sure the background work is passed to `event.waitUntil`.

```quiz
Q: A response was stored with `cache.put` and had `Cache-Control: max-age=60`. Two days later, `caches.match` is called for the same URL. What happens?
- [ ] It returns `undefined` because the entry expired after 60 seconds
- [x] It returns the stored response, because the Cache API ignores freshness headers
- [ ] It revalidates the entry with the server first
- [ ] It throws because the entry is stale
> The Cache API stores exactly what you put and never expires entries on its own. Expiry, if you want it, is your code's job. Revalidation and `max-age` are HTTP-cache behaviour, which is a different store.
```

```quiz
Q: Which strategy suits HTML navigations for a site that must show the latest content online but still work offline?
- [ ] Cache-first
- [ ] Cache-only
- [x] Network-first, falling back to a cached page or an offline page
- [ ] Network-only
> Network-first gives the newest page whenever the network works and uses the cache only when it does not. Cache-first would pin users to an old page shell; network-only would fail offline.
```

## Quick revision {#quick-revision}

- Service worker = background script intercepting its pages' requests via the `fetch` event; Cache API = named stores of Request → Response pairs, via `caches`.
- Cache API: written by your code, no expiry, ignores `Cache-Control`, origin-scoped, counts against storage quota; `addAll` is all-or-nothing.
- Two caches in series: the worker's `fetch()` still goes through the HTTP cache — use `{ cache: 'reload' }` or versioned URLs when precaching.
- Strategies: cache-first (hashed assets), network-first (HTML, critical data), stale-while-revalidate (non-critical, fast), cache-only (precached shell), network-only (`POST`, payments).
- Lifecycle: install (precache) → waiting → activate (delete old versioned caches) → fetch. `skipWaiting`/`clients.claim` force takeover.
- Pitfalls: no cleanup, cache-first HTML, caching opaque or error responses, long-cached `sw.js`.

## Key takeaways {#key-takeaways}

- A service worker lets your code, not response headers, decide how each request uses the cache.
- The Cache API never expires anything, so correctness depends on versioned cache names and cleanup in `activate`.
- Match the strategy to how often a resource changes and how harmful stale content would be.
- Requests the worker makes still pass through the HTTP cache, so both layers must be configured together.
- For sites without offline needs, good HTTP caching headers may give most of the benefit with far less risk.
