---
summary: Browsers keep cached resources in two tiers, a fast in-memory cache tied to the page and a persistent disk-backed HTTP cache, and since 2020–2021 they also split the cache by the site you are visiting. You will learn what each tier holds, why DevTools shows "(memory cache)" or "(disk cache)", and how cache partitioning changed the economics of shared CDNs.
difficulty: intermediate
minutes: 35
objectives:
  - Explain what the memory cache and the disk cache each hold and how long entries survive
  - Interpret the Size column in DevTools, including "(memory cache)", "(disk cache)" and transferred sizes
  - Explain which parts of browser caching developers control and which are browser heuristics
  - Describe how cache partitioning keys entries by top-level site and why browsers introduced it
  - Predict whether a third-party resource will be a cache hit across two different sites
---

## Introduction

Reload a page with DevTools' Network panel open and look at the Size column. Some resources say **(memory cache)** and took 0 ms. Others say **(disk cache)** and took a few milliseconds. Others show real byte counts because they came from the network. All three kinds were allowed by the same `Cache-Control` headers ([[b3-http-caching]]), so why are they served differently?

The answer is that "the browser cache" is not one store. Browsers keep a **memory cache**: resources held in RAM by the page's renderer, often already decoded and ready to use. Behind it sits the **disk cache**: the HTTP cache proper, written to files, shared by all tabs of the browser profile and surviving restarts. A request checks the fast tier first and falls back to the slower one, then to the network.

This matters to an engineer for two reasons. First, debugging: knowing which tier answered tells you whether a resource was even fetched, and why a change did not appear. Second, design: since Chrome 86 (October 2020) and Firefox 85 (January 2021) — and in Safari since 2013 — the HTTP cache is **partitioned** by the site you are visiting. A font downloaded on one site is no longer reused on another. That one change invalidated a decade of advice about loading libraries from shared public CDNs, and it is taught in the [[b3-cache-partitioning]] section below.

## Before you start

- **HTTP caching** — freshness, validation, `Cache-Control`. See [[b3-http-caching]].
- **Browser processes** — the browser process, renderer processes and the network service. See [[b3-browser-processes]].
- **Origins and sites** — what makes two URLs same-origin or same-site. See [[b3-cors]].

## The intuition

Think of a carpenter's workshop. Tools in use sit on the **workbench**: instantly at hand, but the bench is small and is cleared at the end of each job. Everything else lives in the **storeroom**: much larger, still in the building, a short walk away, and kept between jobs. If a tool is in neither place, someone drives to the **hardware store** — the network.

The memory cache is the workbench of one page. The disk cache is the storeroom shared by the whole browser profile. The analogy breaks in one way: the storeroom is not one big room any more. Since partitioning, each site you visit has its own shelf, and a tool bought while working on one site's shelf cannot be borrowed for another's.

## What the memory cache holds

The **memory cache** is an in-process store inside the renderer that belongs to the current page (in Chromium it lives in Blink, the rendering engine). It keeps resources the document has already loaded or preloaded — images, scripts, stylesheets, fonts — so that a second request for the same URL from the same page can be satisfied without going to the HTTP cache at all.

Its properties follow from where it lives:

- **It is fast.** No inter-process message, no file read; DevTools reports 0 ms. For images it can hand over the already-decoded bitmap rather than the compressed bytes.
- **It is short-lived.** It is tied to the renderer and the document. Close the tab, or navigate to a different site, and its contents are gone. That is why "(memory cache)" appears mostly on reloads and same-page repeat requests and rarely on the first load of a new session.
- **It is small and managed by the browser.** Its size limits and eviction policy are implementation details. You cannot configure it, and no header targets it specifically.
- **It follows document semantics, not only HTTP ones.** The HTML standard keeps a "list of available images" per document, so the same image URL used twice on a page is typically reused even if its response was `no-store`. HTTP caching rules decide whether a response is stored for *later* requests; the memory cache mostly deduplicates within the current page.

A common situation: a page includes `logo.svg` in the header and again in the footer. The first use fetches it (network or disk cache); the second is a memory-cache hit, so only one entry for `logo.svg` appears as a real load.

## What the disk cache holds

The **disk cache** is the browser's HTTP cache — the store governed by `Cache-Control`, `ETag` and the rest of RFC 9111. In Chromium it lives in the network service, outside the renderer, and is shared by every tab in the profile. Entries survive tab closes and browser restarts until they are evicted.

- **It holds the compressed response bytes and headers**, not decoded objects. Using an entry means reading it from storage and decoding it again.
- **Its size is chosen by the browser**, typically a share of free disk space, and old entries are evicted when it fills. Eviction is mostly least-recently-used. A year-long `max-age` is therefore a *maximum*, not a guarantee: a rarely visited site's assets may be evicted within days.
- **It respects HTTP caching rules.** `no-store` responses are never written. Stale entries are revalidated with conditional requests.
- **Private browsing keeps it in memory.** In an incognito or private window, Chromium and Firefox keep the "disk" cache in RAM so that nothing is written to disk; DevTools may still label hits "(disk cache)".

## How a request moves through the tiers

```mermaid title="Order of lookup for a subresource"
flowchart TD
  A["Page requests /img/hero.webp"] --> SW{"Service worker controls page?"}
  SW -- "yes" --> SWH["Service worker fetch handler decides"]
  SW -- "no" --> M{"In this page's memory cache?"}
  M -- yes --> MH["(memory cache), about 0 ms"]
  M -- no --> D{"In HTTP cache under this partition key?"}
  D -- "yes, fresh" --> DH["(disk cache), a few ms"]
  D -- "yes, stale" --> V["Conditional request, maybe 304"]
  D -- no --> N["Network, then store if allowed"]
  SWH -- "calls fetch()" --> D
```

The ordering at the top is approximate: the memory cache serves requests from the renderer before they reach the network stack, and a service worker sits on the network side of it. Exact behaviour varies between browsers and versions; the useful point is that each tier is a fallback for the one above it. The [[b3-service-worker-cache]] lesson covers the service-worker branch.

### Reading DevTools

| What DevTools shows | What it means |
|---|---|
| Size `(memory cache)`, time 0 ms | Served from the page's in-memory store; no network, no disk |
| Size `(disk cache)`, a few ms | Fresh HTTP cache hit; no network request was sent |
| Size `(ServiceWorker)` | Response came from a service worker |
| Status `304`, small size | Stale entry revalidated; body reused from the disk cache |
| Status `200`, full size | Downloaded from the network |

The Size column has two numbers when you enable large request rows: transferred bytes over the wire and the decoded resource size. A `304` shows a small transferred size and a large resource size, which is what a successful validation should look like.

## Which tier gets used — and what you control

You control **whether** a response is cacheable and **for how long** it is fresh. You do not control **which tier** serves it. Whether a script on a reload comes from memory or disk depends on whether the renderer process was reused, how much memory pressure there is, and the browser's own heuristics. Two reloads of the same page can show different labels.

That has a practical consequence for performance testing. A first visit (cold cache), a repeat visit after restarting the browser (disk cache only) and a reload (memory and disk cache) give very different numbers. Lab tools such as Lighthouse measure the cold case by default, which is what new users experience.

## Cache Partitioning (Third-Party) {#b3-cache-partitioning}

**Cache partitioning** means the browser adds the site you are visiting to the key under which it stores cached resources. Before partitioning, a cached response was keyed by its URL alone, so `https://cdn.example/lib.js` downloaded while you browsed `news.example` would be reused on `shop.example`. With partitioning, the same URL loaded on two different top-level sites is stored twice and downloaded twice. It applies to the HTTP cache and also, in modern browsers, to other network state such as connection pools and DNS caches.

### Why browsers did it

A shared cache leaks information across sites. Three attacks motivated the change:

- **History sniffing by timing.** A malicious page requests a resource that only `bank.example` uses and measures how fast it loads. A near-instant load means it was cached, so the user has visited the bank.
- **Cross-site tracking.** A tracker serves a resource with a unique `ETag` or unique content to each visitor. Because the cache is shared, every site embedding the tracker can recognise the same browser, even after cookies are cleared.
- **Cross-site search attacks (XS-Leaks).** Whether a search-result page caused a particular image to be cached can reveal what the user searched for on another site.

All three rely on one site observing the cache state that another site created. Partitioning removes that shared state.

### How the key is built

The browser defines the key in terms of **sites**: scheme plus registrable domain, so `https://www.shop.example` and `https://img.shop.example` are the same site, `https://shop.example` and `https://news.example` are different. Browsers differ in the details:

| Browser | Since | Key added to the URL |
|---|---|---|
| Safari | 2013 | Top-level site |
| Chrome | 86 (2020) | Top-level site and the site of the frame making the request; a later change also records whether the frame chain is cross-site |
| Firefox | 85 (2021) | Top-level site (as part of its wider network partitioning) |

So in Chrome a resource loaded by an iframe from `ads.example` embedded in `news.example` is keyed by both. The same ad iframe on `shop.example` gets a separate entry.

### Watching it happen

The program below models a partitioned cache keyed by top-level site and URL (the Safari and Firefox scheme; Chrome adds the frame site as well). It shows the before-and-after for a library loaded from a public CDN.

```js title="partitioned-cache.js"
function makeCache(partitioned) {
  const entries = new Set();
  return function load(topLevelSite, url) {
    const key = partitioned ? `${topLevelSite} ${url}` : url;
    const hit = entries.has(key);
    entries.add(key);
    return hit ? 'hit ' : 'MISS';
  };
}

const lib = 'https://cdn.example/react@19.0.0/react.min.js';
const visits = [
  ['https://news.example', lib],
  ['https://shop.example', lib],
  ['https://news.example', lib],
  ['https://news.example', 'https://news.example/app.js'],
];

for (const partitioned of [false, true]) {
  const load = makeCache(partitioned);
  console.log(partitioned ? 'partitioned:' : 'shared (old):');
  for (const [site, url] of visits) {
    const file = url.split('/').pop();
    console.log(`  on ${site.padEnd(22)} ${file.padEnd(14)} ${load(site, url)}`);
  }
}
```

```output
shared (old):
  on https://news.example   react.min.js   MISS
  on https://shop.example   react.min.js   hit 
  on https://news.example   react.min.js   hit 
  on https://news.example   app.js         MISS
partitioned:
  on https://news.example   react.min.js   MISS
  on https://shop.example   react.min.js   MISS
  on https://news.example   react.min.js   hit 
  on https://news.example   app.js         MISS
```

The second line of each block is the difference. Under the old shared cache, `shop.example` benefits from the copy `news.example` downloaded — and, equally, can detect by timing that the user visited a site using that library. Under partitioning it misses, so the download repeats but nothing leaks. Repeat visits to the same site (third line) still hit, which is where nearly all cache benefit comes from anyway.

### What it changed for engineers

The old argument for loading jQuery or a font from a public CDN was "the user probably has it cached from another site". That benefit is gone in every major browser. Self-hosting the same file on your own domain or CDN is now usually as fast or faster, because it avoids an extra DNS lookup, connection and TLS handshake to a third-party host, and it removes a third-party dependency from your security and privacy story. Google Fonts and similar services still work fine; they are simply no longer faster than self-hosting by virtue of being shared.

Chrome's published measurements when it shipped partitioning reported only a small increase in overall cache miss rate (a few percent) and little change in page-load metrics, because cross-site hits were rarer than people assumed: sites use different library versions and different CDN URLs, so the "everyone already has it" case was uncommon.

Partitioning is related to, but separate from, third-party cookie restrictions ([[b3-third-party-cookies]]) and storage partitioning, which apply the same idea to cookies, `localStorage` and IndexedDB inside third-party iframes.

> [!INTERVIEW] "Should we load React from a public CDN for caching?"
> A good answer explains cache partitioning: browsers key the HTTP cache by top-level site, so a copy cached on another site is not reused on yours. The remaining arguments for a public CDN are hosting convenience and edge locations, both of which your own CDN can provide, while a third-party host adds a connection and a supply-chain risk.

## In real systems

Performance teams measure three scenarios separately: cold load, warm repeat visit, and reload. Real-user monitoring often splits metrics by whether the main bundle came from cache (the Resource Timing API's `transferSize` is `0` for a cache hit with no network transfer). Long-lived hashed assets ([[b3-fingerprinting-assets]]) are what make the warm case fast; partitioning means each site must earn its own cache hits.

## Common mistakes

**Assuming `max-age=31536000` keeps a file for a year.** Eviction under disk pressure can remove it much sooner. Design for misses.

**Treating "(memory cache)" as a sign of a caching header.** It appears on reloads regardless of whether you set `max-age`; it says nothing about how the response will behave on a new visit.

**Benchmarking with a warm cache.** The developer's machine has everything cached; users on a first visit do not. Test cold, and test repeat visits after a browser restart.

**Choosing a public CDN for "shared caching".** That benefit ended with partitioning.

## Interview perspective

Expect "What is the difference between memory cache and disk cache?" Answer with lifetime (page vs profile), location (renderer RAM vs the network service's storage), contents (decoded objects vs response bytes) and control (neither tier is chosen by headers; headers decide cacheability and freshness). A follow-up is often "Why did my resource show `(disk cache)` and not hit the network after I deployed?" — because it was still fresh under its `max-age`, which leads into cache busting ([[b3-cache-busting]]).

## Practice

1. Open a site you use daily, open DevTools' Network panel, and load it three ways: first in a new private window, then reload, then close the window, open a normal tab and load it. Note which resources come from memory, disk and network each time.
2. Extend `partitioned-cache.js` to Chrome's scheme by adding the frame site to the key. Load `https://ads.example/pixel.gif` from an `ads.example` iframe on two different top-level sites and show both miss.
3. Explain in two sentences why partitioning by top-level site stops a timing attack that detects whether you have visited `bank.example`.

```quiz
Q: A page shows the same `avatar.png` in three places. DevTools shows one network load and the other two as "(memory cache)". Why?
- [ ] The response had `Cache-Control: max-age` set to a long value
- [x] The page's in-memory cache reuses a resource the document has already loaded, independent of the HTTP freshness headers
- [ ] The disk cache was full, so the browser fell back to memory
- [ ] The service worker duplicated the response
> The memory cache deduplicates requests within the current page. It is a property of the document, not of `Cache-Control`, which is why it appears even for resources with short or no freshness. A full disk cache would cause a network fetch, not a memory hit.
```

```quiz
Q: With HTTP cache partitioning, a user visits `news.example`, which loads `https://cdn.example/lib.js`, then visits `shop.example`, which loads the same URL. What happens on `shop.example`?
- [ ] Cache hit, because the URL is identical
- [x] Cache miss, because the entry is keyed by the top-level site as well as the URL
- [ ] Cache hit only if the response was `public`
- [ ] The request is blocked as cross-site
> Partitioned caches add the top-level site to the key, so the copy stored under `news.example` is invisible on `shop.example`. `public` is about shared caches like CDNs, not browser partitions, and the request is allowed — it is simply downloaded again.
```

## Quick revision {#quick-revision}

- Memory cache: per page/renderer, RAM, decoded objects, ~0 ms, cleared with the page; deduplicates same-page requests even for `no-store` images.
- Disk cache: the HTTP cache; per profile, persistent, compressed bytes and headers, governed by `Cache-Control`; evicted under pressure (mostly LRU).
- Private windows keep the HTTP cache in RAM.
- Headers decide cacheability and freshness; the browser decides which tier serves a hit.
- DevTools: `(memory cache)`, `(disk cache)`, `(ServiceWorker)`, `304` small transfer, `200` full transfer.
- Partitioning: cache key includes top-level site (Safari 2013, Chrome 86 also frame site, Firefox 85). Stops timing history-sniffing, ETag tracking, XS-Leaks.
- Consequence: no cross-site reuse from public CDNs; self-host libraries and fonts.

## Key takeaways {#key-takeaways}

- The browser has a fast, page-scoped memory cache and a persistent, profile-wide disk HTTP cache; requests fall through them in order.
- You cannot choose the tier; you choose whether a response may be cached and for how long.
- Long `max-age` values are upper bounds, because browsers evict entries when the cache fills.
- Every major browser partitions its HTTP cache by the top-level site, which closes cross-site leaks and tracking at the cost of cross-site reuse.
- Because of partitioning, public shared CDNs no longer offer a caching advantage over hosting assets yourself.
