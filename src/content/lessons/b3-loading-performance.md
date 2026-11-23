---
summary: Loading performance is how quickly a page goes from a click or URL to visible, usable content. You will learn the stages of a page load, why round trips and request chains matter more than raw bandwidth, and how to speed each stage up with server and CDN caching, fewer render-blocking resources, early discovery and prioritisation, smaller bytes and smart caching.
difficulty: intermediate
minutes: 50
objectives:
  - Trace a page load from navigation to LCP and identify where render-blocking resources and request chains add delay
  - Choose between defer, async, module scripts, preload, preconnect and fetchpriority for a given resource
  - Reduce bytes with compression, modern image formats, responsive images, code splitting and tree shaking
  - Design an HTTP caching strategy using fingerprinted assets and Cache-Control
  - Explain how CDNs, HTTP/2 and HTTP/3, Early Hints and the back/forward cache improve loading
---

## Introduction

When someone opens your page, every millisecond until the main content appears is spent on one of a few things: waiting for the server, waiting for round trips across the network, downloading bytes, or waiting for the browser to be *allowed* to render. **Loading performance** optimisation is the work of shrinking each of those. It shows up in Time to First Byte (TTFB), First Contentful Paint (FCP) and, most importantly, Largest Contentful Paint (LCP) — see [[b3-core-web-vitals]].

A useful surprise for beginners: on mobile networks, **latency usually matters more than bandwidth**. A 150 ms round trip is paid for every new connection and every request the browser only discovers after another one finishes. Many loading optimisations are really about *starting the important requests earlier* and *not making the browser wait*. This lesson walks through the load in order and gives the main technique for each stage. Neighbouring lessons go deeper on resource hints ([[b3-resource-hints]]), lazy loading ([[b3-lazy-loading]]), images ([[b3-image-optimization]]), fonts ([[b3-font-loading-perf]]), code splitting ([[b3-code-splitting-browser]]) and bundle size ([[b3-bundle-size]]).

## Before you start

- **The critical rendering path** — HTML parsing, CSSOM, render tree, layout, paint. See [[b3-critical-rendering-path]].
- **How scripts and stylesheets load** — parser blocking and render blocking. See [[b3-script-loading]] and [[b3-stylesheet-loading]].
- **HTTP caching and versions** — `Cache-Control`, HTTP/2 multiplexing. See [[b3-http-caching]] and [[b3-http-versions]].

## The intuition

Think of cooking dinner from a recipe that you receive one page at a time by post. The meal is ready when the slowest chain of "read page, discover next ingredient, order it, wait for delivery" finishes. Speeding it up means: get the first page faster (server and CDN), get the ingredient list on page one instead of page three (early discovery), order several ingredients at once (parallel requests), order the main course first (prioritisation), order smaller portions (fewer bytes), and keep staples in the pantry (caching).

## The stages of a page load

```mermaid title="Where loading time goes"
flowchart LR
  A["Navigation"] --> B["Redirects, DNS, TCP, TLS"]
  B --> C["Server builds HTML"]
  C --> D["HTML downloads and parses"]
  D --> E["Render-blocking CSS and sync JS"]
  E --> F["FCP"]
  D --> G["LCP resource discovered and fetched"]
  G --> H["LCP"]
  F --> H
```

The parser reads HTML top to bottom. In parallel, the **preload scanner** — a lightweight secondary parser — looks ahead in the raw HTML for `<link>`, `<script>` and `<img>` URLs and starts fetching them early, even while the main parser is blocked by a script. Resources the preload scanner cannot see (images inserted by JavaScript, fonts and background images referenced only from CSS, data fetched by a framework after it boots) are discovered late. That single fact explains many slow LCPs.

## Stage 1: the first byte

Everything waits for the HTML, so start with TTFB:

- **Use a CDN** (Content Delivery Network): servers close to users cut the round-trip time for DNS, connection and request. Cache HTML at the edge where it is the same for many users, or at least static assets.
- **Avoid redirect chains.** Each redirect is another full round trip before the real request.
- **Make the server fast**: cache rendered pages or expensive queries; stream HTML so the `<head>` (with its CSS and preload links) leaves the server before the body is ready.
- **Send 103 Early Hints** where the server and CDN support it: an interim response listing `Link: rel=preload` or `rel=preconnect` headers that the browser acts on while the server is still computing the final response.
- **Use HTTP/2 or HTTP/3.** HTTP/2 multiplexes many requests on one connection, so a page no longer needs several connections per origin; HTTP/3 (over QUIC) sets up connections faster and avoids TCP head-of-line blocking on lossy mobile networks.

## Stage 2: stop blocking the render

The browser will not paint until it has built the CSS Object Model (CSSOM) for every stylesheet in the `<head>`, because painting without styles would show an unstyled flash. And a classic `<script>` without `async` or `defer` stops the parser until it has downloaded and run, because it might call `document.write` or read the DOM above it. Those are **render-blocking** and **parser-blocking** resources.

| Script tag | Download | Runs | Blocks parser? | Order kept? |
|---|---|---|---|---|
| `<script src>` | immediately | as soon as downloaded | yes | yes |
| `<script defer src>` | in parallel | after parsing, before `DOMContentLoaded` | no | yes |
| `<script async src>` | in parallel | as soon as downloaded | only while running | no |
| `<script type="module" src>` | in parallel | like `defer` by default | no | yes |

For most application code, `defer` (or a module script) is the right choice. Use `async` for independent scripts such as analytics, whose execution order does not matter.

For CSS:

- keep the CSS needed for the first screen small, and consider **inlining critical CSS** in the `<head>` so the first paint needs no extra request (see [[b3-critical-css]]);
- load styles for other pages or media conditions separately — `<link rel="stylesheet" media="print">` does not block rendering on screen;
- avoid `@import` inside CSS, which creates a chain: the browser discovers the imported file only after downloading the first.

## Stage 3: discover and prioritise the important resources

Browsers assign each request a priority: CSS in the `<head>` and fonts are high; scripts depend on their attributes; images start low and are raised when layout shows they are in the viewport. You can help in three ways (see [[b3-resource-hints]] and [[b3-resource-priority]]):

- **`<link rel="preconnect" href="https://cdn.example.com">`** opens the DNS, TCP and TLS connection to an origin you will need soon, saving a round trip or more. Limit it to two or three critical origins; unused connections waste work.
- **`<link rel="preload" href="…" as="font" crossorigin>`** fetches a resource the preload scanner cannot find by itself — a font referenced from CSS, a background image used as the LCP element. Preloading resources you do not use soon wastes bandwidth and competes with critical ones; Chrome warns in the console when a preloaded resource is not used within a few seconds.
- **`fetchpriority="high"`** on the LCP `<img>` raises its priority from the start; `fetchpriority="low"` lowers it for, say, a carousel's hidden slides.

Why preload helps is easiest to see as arithmetic. A font referenced only from CSS is a **request chain**: HTML, then CSS, then font, each costing a round trip.

```js title="request-chain.js"
// A request chain: each resource is only discovered after the previous one arrives.
const rtt = 150; // ms round trip on a mobile network, connection already open
const download = { html: 100, css: 80, font: 120 };

const chained = Object.values(download).reduce((t, d) => t + rtt + d, 0);
// With <link rel="preload"> for the font, it starts as soon as the HTML is parsed,
// in parallel with the CSS, instead of after the CSS arrives.
const htmlDone = rtt + download.html;
const preloaded = htmlDone + Math.max(rtt + download.css, rtt + download.font);

console.log(`chained:   font ready at ${chained} ms`);
console.log(`preloaded: font ready at ${preloaded} ms`);
```

```output
chained:   font ready at 750 ms
preloaded: font ready at 520 ms
```

This is a simplified model — it ignores bandwidth sharing and assumes the HTML is parsed the moment it arrives — but the shape is real: removing a link from the chain saves a whole round trip plus a download, which on mobile is more than most byte savings.

Equally important is **not** fetching what is not needed yet. `loading="lazy"` on below-the-fold images and iframes defers them until the user scrolls near them (see [[b3-lazy-loading]]), freeing bandwidth for the LCP image. Never lazy-load the LCP image itself.

## Stage 4: send fewer bytes

- **Compress text** (HTML, CSS, JavaScript, JSON, SVG) with Brotli or gzip. Brotli usually produces smaller files for static assets; both are supported by all modern browsers. Do not compress already-compressed formats like JPEG or WOFF2.
- **Optimise images**, usually the largest bytes on a page: modern formats (AVIF, WebP), the right dimensions for the display via `srcset` and `sizes`, and sensible quality settings (see [[b3-image-optimization]]).
- **Ship less JavaScript.** JavaScript is the most expensive byte: it must be downloaded, then parsed, compiled and executed on the main thread. Split code by route and load features on demand with dynamic `import()` ([[b3-code-splitting-browser]]); let the bundler remove unused exports (**tree shaking**), and check what libraries cost before adding them ([[b3-bundle-size]]).
- **Subset and compress fonts** with WOFF2, and load only the weights you use (see [[b3-font-loading-perf]]).

```html title="Loading patterns together in the head"
<head>
  <link rel="preconnect" href="https://img.example-cdn.com">
  <link rel="preload" href="/fonts/inter-latin.woff2" as="font" type="font/woff2" crossorigin>
  <style>/* critical above-the-fold CSS inlined here */</style>
  <link rel="stylesheet" href="/app.3f9a1c.css">
  <script type="module" src="/app.8b21e0.js"></script>
  <script async src="https://analytics.example.com/tag.js"></script>
</head>
```

Each line has a reason: connect early to the image CDN, fetch the font that CSS would otherwise reveal late, paint the first screen from inline CSS, load the rest of the CSS and the app without blocking the parser, and let analytics run whenever it arrives.

## Stage 5: cache for repeat visits

The fastest request is one that is never made. A good strategy separates two kinds of file (see [[b3-http-caching]] and [[b3-cache-busting]]):

- **Fingerprinted static assets** (`app.8b21e0.js`, whose name changes whenever its content changes): `Cache-Control: public, max-age=31536000, immutable`. The browser can keep them for a year without revalidating, and a deploy simply references new names.
- **HTML and other unversioned URLs**: `Cache-Control: no-cache` (store, but revalidate every time with `ETag` or `Last-Modified`, which returns a small `304 Not Modified` when unchanged), or a short `max-age` with `stale-while-revalidate` where slightly stale content is acceptable.

A [[b3-service-workers|service worker]] can go further, serving the app shell from a cache even offline. And the **back/forward cache (bfcache)** keeps a whole page in memory when the user navigates away, so pressing Back restores it instantly. Pages lose bfcache eligibility for reasons such as an `unload` event listener or `Cache-Control: no-store` on the HTML (in Chrome), so avoid `unload` and use `pagehide` instead.

## Rendering strategy

Where the HTML is produced has a large effect. A **client-side rendered** single-page app sends a nearly empty HTML shell; nothing meaningful appears until the JavaScript bundle downloads, runs and fetches data, so FCP and LCP depend on the bundle. **Server-side rendering (SSR)** and **static generation** send the content in the HTML, so the preload scanner finds images immediately and the first paint does not wait for JavaScript, at the cost of server work (and hydration work on the client afterwards). Streaming SSR sends the shell first and fills in slower parts as they are ready. For content-heavy pages, rendering on the server or at build time is usually the biggest single LCP improvement.

## In real systems

A marketing site's mobile LCP is 4.2 s. Navigation Timing shows 900 ms TTFB from an origin server on another continent; a waterfall shows the hero is a CSS background image discovered after the CSS downloads, and a 600 KB JavaScript bundle blocks the parser. The team serves HTML from a CDN edge cache (TTFB 250 ms), turns the hero into an `<img fetchpriority="high">` in the HTML with AVIF `srcset`, marks the bundle `defer` and splits off the carousel and chat widget with dynamic imports. LCP falls to 1.9 s. Fingerprinted assets with a one-year `max-age` make repeat visits faster still.

## Trade-offs and alternatives

Inlined CSS cannot be cached separately, so keep it small. Preloading too many resources makes them compete and can slow the LCP. Splitting code into many small chunks can create request waterfalls on navigation; prefetch the likely next route during idle time. SSR improves LCP but adds server cost and can worsen INP during hydration on low-end devices. Third-party tags often dominate load cost; load them with `async`, after the main content, or through a facade (for example a static preview of a video player that loads the real player on click).

## Common mistakes

- **Lazy-loading or late-inserting the LCP image.** It guarantees a resource load delay.
- **Synchronous scripts in the `<head>`** without `defer` or `async`, blocking parsing for every visitor.
- **Long caching on unversioned URLs.** Users keep stale files after a deploy; only fingerprinted files should be `immutable`.
- **Preloading everything**, which cancels the benefit of prioritisation.
- **Chasing bytes while ignoring round trips.** Removing one link from a request chain often beats shaving 20 KB.
- **CSS `@import` chains** and fonts discovered only through CSS without a preload.

## Interview perspective

A classic question: "Walk me through what you would do to improve the load time of a page." Structure the answer by stage — TTFB (CDN, caching, redirects), render-blocking (defer, critical CSS), discovery and priority (HTML-visible LCP image, preload, preconnect, `fetchpriority`), bytes (compression, images, code splitting), caching (fingerprinting, `Cache-Control`). Follow-ups include "`async` versus `defer`", "why is the preload scanner important?", and "how do you cache-bust?".

```quiz
Q: A page's web font is referenced only from the main stylesheet, and text appears late. What is the most targeted fix?
- [ ] Mark the stylesheet `async`
- [x] Add `<link rel="preload" as="font" type="font/woff2" crossorigin>` for the font in the HTML
- [ ] Add `loading="lazy"` to the stylesheet
> The font is at the end of a request chain: HTML, then CSS, then font. Preloading lets the preload scanner start it with the CSS, saving a round trip. Stylesheets have no `async` or `loading` attributes. Font preloads need `crossorigin` because fonts are always fetched in CORS mode.
```

```quiz
Q: Which pair of `Cache-Control` policies fits a site whose JS files are named like `app.8b21e0.js`?
- [ ] HTML: `max-age=31536000, immutable`; JS: `no-cache`
- [x] HTML: `no-cache`; JS: `max-age=31536000, immutable`
- [ ] Both: `no-store`
> Fingerprinted files change name when their content changes, so they can be cached forever. HTML references those names and must be revalidated so users get new references after a deploy. `no-store` prevents all caching and also disqualifies pages from the bfcache in Chrome.
```

## Practice

1. Open the Network panel on a site you use, sort by start time, and find one request chain of three or more links. Propose how to shorten it.
2. Rewrite a `<head>` with three synchronous scripts (app, analytics, a polyfill needed by the app) using the right `defer`/`async` attributes, and justify the order.
3. Using the request-chain model above, compute the saving from preconnecting to an image CDN when a new connection costs two round trips of 120 ms.

## Quick revision {#quick-revision}

- Latency and request chains often matter more than bandwidth on mobile.
- Preload scanner finds URLs in raw HTML; JS-inserted images, CSS-only fonts and backgrounds are discovered late.
- TTFB: CDN, no redirects, server caching, streaming, 103 Early Hints, HTTP/2 or HTTP/3.
- Render blocking: CSS in `<head>`, sync scripts. Use `defer`/module for app code, `async` for independent scripts, inline critical CSS, avoid `@import`.
- Priority: `preconnect` (2–3 origins), `preload` for late-discovered critical resources, `fetchpriority="high"` on LCP image; lazy-load only below the fold.
- Bytes: Brotli/gzip for text, AVIF/WebP with `srcset`, code splitting, tree shaking, WOFF2 subsets.
- Caching: fingerprinted assets `max-age=31536000, immutable`; HTML `no-cache` with ETag; service worker; bfcache (avoid `unload`).
- SSR/static HTML puts LCP content in the first response.

## Key takeaways {#key-takeaways}

- A page load is a chain of stages; find the slowest stage before optimising.
- Getting important resources discovered and requested early is often the biggest win.
- Keep render-blocking CSS and JavaScript to the minimum the first screen needs.
- Send fewer bytes, especially JavaScript, which also costs main-thread time.
- Cache fingerprinted assets forever and revalidate HTML.
- Server-rendered or static HTML lets the browser start on the main content immediately.
