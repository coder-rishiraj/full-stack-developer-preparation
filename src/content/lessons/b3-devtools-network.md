---
summary: The Network panel records every request a page makes, with headers, bodies, timing and the code that caused it. You will learn to read the request table and waterfall, throttle the connection to test realistic conditions, and trace a request back through its initiator chain.
difficulty: intermediate
minutes: 50
objectives:
  - Read a request's headers, payload, response and timing breakdown in the Network panel
  - Interpret the waterfall to identify blocking, queuing, slow servers and slow downloads
  - Use network throttling and explain what it does and does not simulate
  - Trace why a request happened using the Initiator column and initiator chain
  - Filter, block and export requests (HAR) during debugging
---

## Introduction

Almost every frontend bug touches the network somewhere. The data is missing because a request returned `401`. The page is slow because a font was discovered late. A cache header is wrong, so users download the same 2 MB bundle on every visit. The **Network panel** is where you see this directly: one row per request, with everything the browser sent and received and how long each phase took.

It is the ground truth for HTTP in the browser. Your code may *think* it sent a JSON body with an `Authorization` header; the Network panel shows what actually left the browser and what came back, including requests your code never wrote — images, fonts, preflights, service-worker fetches.

## Before you start

- **Fetch and HTTP** — methods, status codes and headers. See [[b3-fetch]] and [[b3-fetch-headers]].
- **HTTP caching** — `Cache-Control`, validation, memory and disk cache. See [[b3-cache-control-headers]] and [[b3-memory-disk-cache]].
- **Critical rendering path** — why CSS and synchronous scripts block rendering. See [[b3-critical-rendering-path]].
- **CORS** — preflight requests appear in this panel. See [[b3-cors-preflight]].

## The intuition

Think of the panel as a courier company's tracking system. Each parcel (request) has a manifest (request headers and payload), a delivery receipt (status and response headers), the contents (response body), and a tracking history (timing: waiting at the depot, travelling, being handed over). The waterfall is the depot's departure board: all parcels on one timeline, so you can see that six were stuck waiting for a van while the important one sat at the back of the queue. The initiator is the "sent by" field — who ordered this parcel.

## The request table

Open DevTools *before* loading the page, then reload; the panel only records while open. Each row is one request. Default columns include:

- **Name** — the last part of the URL. Hover for the full URL.
- **Status** — HTTP status, or a reason the request never completed: `(failed)`, `(blocked:mixed-content)`, `(canceled)`, `CORS error`, `(pending)`.
- **Type** — `document`, `stylesheet`, `script`, `font`, `fetch`, `xhr`, `preflight`, `websocket` and so on.
- **Initiator** — what triggered it (covered below).
- **Size** — transferred bytes over resource size. `(memory cache)`, `(disk cache)`, `(ServiceWorker)` or `(prefetch cache)` means no network transfer happened.
- **Time** and **Waterfall**.

Right-click the header to add columns such as **Priority**, **Protocol** (`h2`, `h3`), **Remote Address**, and **Response Headers** like `cache-control`. Priority is worth adding: it shows how the browser ranked each resource ([[b3-resource-priority]]).

The bottom status bar summarises request count, bytes transferred versus resource size, and `DOMContentLoaded`/`Load` times.

### Inspecting one request

Click a row to open the detail tabs:

- **Headers** — General (URL, method, status, remote address, referrer policy), Response Headers, Request Headers. "View source" shows raw text. This is where you check `Cache-Control`, `Set-Cookie`, `Access-Control-Allow-Origin` and `Content-Type`.
- **Payload** — query string parameters and request body (form data or JSON), parsed and as source.
- **Preview** — a formatted view (JSON tree, rendered image).
- **Response** — the raw body.
- **Initiator** — the call stack and chain that caused it.
- **Timing** — the phase-by-phase breakdown.
- **Cookies** — cookies sent and received, with any that were blocked and why.

### Filtering and searching

The filter bar accepts text and properties: `status-code:404`, `method:POST`, `domain:api.example.com`, `larger-than:100k`, `mime-type:image/webp`, `-domain:*.google-analytics.com` (a leading `-` negates). Type buttons (`Fetch/XHR`, `JS`, `CSS`, `Img`, `Font`, `Doc`, `WS`) narrow by type. `Ctrl+F` / `Cmd+F` in the panel searches headers and response bodies across all requests — the quick way to find which request returned a particular value.

### Useful toggles

- **Preserve log** keeps requests across navigations — essential for login redirects and form posts.
- **Disable cache** bypasses the HTTP cache while DevTools is open, to simulate a first visit.
- **Request blocking** (right-click → Block request URL or domain) makes requests fail, to test how the page behaves without a third-party script or when an API is down.
- **Override content / headers** (right-click) uses Local Overrides to serve your edited response, useful to test a header fix before deploying.
- **Copy** offers `Copy as fetch` and `Copy as cURL`, which reproduce the exact request (including cookies — treat the copy as secret).
- **Export HAR** saves every request as an HTTP Archive file. Since Chrome 116 the default export removes sensitive data such as cookies and `Authorization` headers; exporting "with sensitive data" requires a setting. Treat any HAR as confidential anyway.

## Network Waterfall Analysis {#b3-network-waterfall}

The **waterfall** is the timeline column of the Network panel: each request is a horizontal bar positioned by when it started and stretched by how long it took, with colours for each phase. Reading it tells you not just which requests were slow but *why* — blocked by the browser, waiting on the server, or downloading too many bytes — and which requests had to wait for others.

### The phases of one request

Hover a bar, or open the **Timing** tab, to see its phases:

| Phase | Meaning | Usually caused by |
|---|---|---|
| **Queueing** | Waiting in the browser before it can start | Lower priority than other requests; connection limit; waiting for a disk cache entry |
| **Stalled** | Waiting after queueing, before sending | Connection reuse or proxy negotiation |
| **DNS Lookup** | Resolving the hostname | First request to a new domain |
| **Initial connection / SSL** | TCP handshake and TLS negotiation | First request to a new origin; long round trips |
| **Request sent** | Writing the request | Almost always tiny |
| **Waiting for server response** (shown as TTFB in older versions) | From sending until the first byte of the response | Server processing, database queries, distance |
| **Content Download** | Receiving the body | Large responses, slow bandwidth |

The browser allows about **six concurrent connections per origin over HTTP/1.1**. If a page requests twenty images from one HTTP/1.1 origin, later ones sit in Queueing until a connection frees up — the classic "staircase" shape. HTTP/2 and HTTP/3 multiplex many requests on one connection, so that staircase disappears, though the browser still prioritises ([[b3-http2]]).

The timing breakdown points straight at the right fix:

- **Long waiting for server response** → backend or CDN work: caching, query optimisation, edge rendering. No amount of frontend bundling helps.
- **Long content download** → too many bytes: compression, image formats, code splitting.
- **Long DNS/connection on a critical resource** → a third-party origin discovered late; `preconnect` ([[b3-resource-hints]]) or self-hosting.
- **Long queueing** → too many requests competing, or the resource has low priority; reduce requests or raise priority with `fetchpriority` or `preload`.

### Reading the shape of the whole waterfall

Two vertical lines mark events: **blue** for `DOMContentLoaded` (HTML parsed and deferred scripts run) and **red** for `load` (all subresources finished). The shape between them tells a story.

A **chain** of requests that each start only when the previous one ends is a **request chain** (or critical request chain). For example: HTML → CSS → a font referenced inside that CSS. The font cannot be discovered until the CSS has downloaded and been parsed, so its bar starts late regardless of its size:

```mermaid title="A three-level request chain delays the font"
gantt
  dateFormat X
  axisFormat %L ms
  section Requests
  index.html   :0, 300
  app.css      :300, 600
  font.woff2   :600, 900
  hero.jpg     :350, 800
```

Here the font is at the end of a three-step chain, so text in that font cannot render until about 900 ms even though the font file itself took only 300 ms. Flattening the chain — `<link rel="preload" as="font" crossorigin>` in the HTML — lets the font start at roughly the same time as the CSS. The **preload scanner** ([[b3-preload-scanner]]) already discovers resources referenced directly in HTML early; resources referenced from CSS or JavaScript, or injected by script, are discovered late.

Other telling shapes:

- **A gap with no requests** after the HTML: the main thread is busy (parsing a huge synchronous script) and nothing new is being discovered. Switch to the Performance panel to see why.
- **The LCP image starts late**: it is probably lazy-loaded, set as a CSS background, or rendered by JavaScript. Check its Initiator and Priority columns; the fix is usually removing `loading="lazy"` from it and adding `fetchpriority="high"` ([[b3-lcp]]).
- **Many small JS files in sequence**: dynamic imports that each import the next. A module preload ([[b3-modulepreload]]) or bundling fixes the chain.

### Large request rows and the overview

Above the table, the **overview** shows the whole recording in miniature; drag on it to zoom the table to a time range. The settings gear's **Big request rows** shows two lines per row (for example transferred and decoded size). Sorting the Waterfall column by "Total duration" or "Response time" surfaces the worst requests.

### A worked analysis

Suppose a product page has an LCP of 4.1 s on throttled 4G. In the waterfall:

1. `index.html` waits 900 ms for the server. That alone uses a quarter of the budget; first target is server or CDN caching.
2. `main.css` and `vendor.js` start at 1.0 s. `vendor.js` is 600 KB and downloads for 1.4 s, and it is a synchronous script in `<head>`, so rendering waits on it.
3. `hero.webp` starts at 2.6 s, after `app.js` runs and inserts the `<img>`. Its Initiator is `app.js`, confirming client-side discovery.

The fixes follow directly: cache the HTML at the edge, mark `vendor.js` as `defer`, and render the hero `<img>` in the HTML with `fetchpriority="high"`. Each corresponds to one observation, which is what waterfall analysis is for.

## Network Throttling {#b3-network-throttling}

**Network throttling** makes DevTools slow the tab's network down to simulate a slower connection — adding latency and limiting download and upload speed. Developers usually work on fast office or home connections, so throttling is how you see what users on mobile networks experience.

### Using it

The throttling dropdown sits in the Network panel toolbar (default **No throttling**). Recent Chrome versions offer presets named **Fast 4G**, **Slow 4G** and **3G** (older versions had "Fast 3G" and "Slow 3G"), plus **Offline**. **Add…** creates custom profiles with your own download, upload and latency values. The same control is available in the Performance panel's capture settings, alongside **CPU throttling** (for example 4× or 6× slowdown, with a calibration option in recent versions), which matters as much as the network for mobile users.

**Offline** makes requests fail as if the network were down, which is how you test a service worker's offline behaviour ([[b3-devtools-service-workers]]) and your app's error states ([[b3-fetch-network-errors]]).

### What throttling actually does

DevTools throttling is applied inside the browser's network stack, per request, by **delaying** each response by the configured latency and **pacing** the delivered bytes to the configured throughput. It is a useful approximation but not a network simulator:

- It does not model **packet loss**, jitter, TCP slow start, or the effect of many requests competing on a real constrained link. Real mobile networks are bursty, not a steady 1.6 Mbps.
- Latency is added at the request level, so connection setup costs (DNS, TCP, TLS round trips) are not multiplied the way they would be on a real high-latency link.
- It applies only to the current tab and only while DevTools is open.
- Requests served from the memory cache or by a service worker from its cache are not slowed, because no network fetch happens.

For more faithful results, tools throttle lower in the stack: Lighthouse uses **simulated throttling** by default (it loads the page fast and models a slow network mathematically), WebPageTest throttles at the packet level, and OS-level tools (such as macOS's Network Link Conditioner) affect every connection on the machine. Field data from real users is the final word.

### Using throttling well

1. **Reproduce timing bugs.** Race conditions that never appear on a fast connection — a stale response arriving after a newer one ([[b3-race-conditions-fetch]]), a loading spinner that flashes — often show up immediately under Slow 4G.
2. **Check loading states.** Throttle and click through the app: does every action show feedback? Are layouts stable while images load ([[b3-cls]])?
3. **Measure the right thing.** Combine with "Disable cache" for a first visit, then turn the cache back on to measure a repeat visit.
4. **Turn it off afterwards.** The setting persists in DevTools for that tab; forgetting it is a classic "why is everything slow today?" moment. A warning icon on the Network tab reminds you it is on.

You can also throttle individual requests in recent Chrome versions (right-click a request → throttle requests matching this URL), which helps when you want only one slow API endpoint.

## Request Initiator Chain {#b3-network-initiator}

The **initiator** of a request is whatever caused the browser to make it: the HTML parser reading a tag, a stylesheet referencing a font, a script calling `fetch`, a redirect, or a preflight. The **initiator chain** follows those causes back step by step to the original document. It answers "why was this requested, and why so late?".

### Where to see it

The **Initiator** column shows the immediate cause, for example `(index):12` (the HTML parser at line 12), `app.css` (referenced in a stylesheet), `app.js:140` (a script), `Redirect`, `Preflight` or `Other` (navigation, the address bar, or a browser feature). Clicking a script link opens Sources at the line that made the request.

The **Initiator tab** for a selected request shows two things:

- **Request call stack** — for script-initiated requests, the JavaScript stack at the moment `fetch`, `XMLHttpRequest`, `import()` or a DOM insertion triggered the load. With async stack traces, it spans `await` and timers, so you can see which component and which event caused a fetch even when it went through a data-fetching library.
- **Request initiator chain** — the tree of resources from the document down to this request. For a font this might be: `index.html` → `main.css` → `inter.woff2`.

Holding **Shift** while hovering a row is a shortcut: the initiators of the hovered request are highlighted in **green**, and requests it initiated (its dependants) in **red**.

### What the chain tells you

The depth of the chain is the number of sequential round trips needed before the resource can even start. A resource at depth 3 has to wait for two other downloads and their parsing. That is why the same fix comes up repeatedly: move discovery earlier, closer to the HTML.

| Initiator chain | Problem | Fix |
|---|---|---|
| HTML → CSS → font | Font discovered after CSS | `<link rel="preload" as="font" type="font/woff2" crossorigin>` |
| HTML → CSS → `@import` CSS | Serial stylesheets | Bundle or link both from HTML |
| HTML → JS → `fetch('/api/…')` | Data waits for JS download and execution | Server-render data, or start the fetch in an inline script |
| HTML → JS → `<img>` inserted | LCP image discovered late | Put the `<img>` in the HTML |
| JS → dynamic `import()` → `import()` | Waterfall of chunks | Preload with `modulepreload`, flatten imports |

### Unexpected requests

The chain is also how you find **who** made a request you did not expect. A tracking pixel to an unknown domain might show `gtm.js` → `analytics.js` → `pixel.gif`: a tag manager loaded a script that loaded the pixel. A duplicate API call might show two different component stacks, each calling the same endpoint on mount. A `preflight` row's initiator is the request it precedes, which tells you the `fetch` call whose custom header or method triggered the extra round trip ([[b3-cors-preflight]]).

### A worked example

A dashboard's `/api/summary` request starts 1.8 s after navigation. Its Initiator column says `chunk-dashboard.js:88`. The chain is `index.html` → `main.js` → `chunk-dashboard.js` → `/api/summary`. The call stack shows `useEffect` in `Dashboard` calling `fetchSummary`.

So the data fetch waits for: HTML, then `main.js` to download and run, then the router to load the dashboard chunk, then React to render and run effects. Four steps in series. Possible fixes are to start the request in parallel with chunk loading (a route loader that fetches as navigation begins), or to render the summary on the server. The chain made the serial dependency visible; the call stack showed which code to change.

## How it works internally

The Network panel is built from Chrome DevTools Protocol `Network` domain events: `requestWillBeSent` (with an `initiator` object containing type, URL, line and stack), `responseReceived`, `dataReceived`, `loadingFinished` and `loadingFailed`. Timing comes from the network service's own measurements (the same data that feeds the Resource Timing API, [[b3-resource-timing]], though page scripts see less detail for cross-origin resources without `Timing-Allow-Origin`). Response bodies are kept in a limited buffer, which is why very large or old responses sometimes show "This request has no response data available". Throttling is applied with the `Network.emulateNetworkConditions` command.

## In real systems

Performance work usually starts with a waterfall from a throttled cold load. Incident response uses HAR exports from affected users. Security reviews scan the list of third-party domains a page contacts. API debugging relies on "Copy as cURL" to reproduce a failing request outside the browser. And caching audits sort by Size to confirm static assets come from `(disk cache)` on repeat visits.

## Common mistakes

- **Opening the panel after loading** and concluding a request never happened. Open first, then reload; use Preserve log across redirects.
- **Blaming the frontend for long server waits.** If "waiting for server response" dominates, the fix is on the server or CDN.
- **Treating DevTools throttling as a real phone.** Add CPU throttling, and validate with field data.
- **Forgetting throttling or Disable cache is on.** Both persist and make everything look slow or uncached.
- **Sharing HAR files or cURL copies carelessly.** They can contain tokens and cookies.
- **Ignoring preflights.** An extra `OPTIONS` before every API call doubles round trips; the initiator shows which header or method triggers it.

## Interview perspective

**"A page loads slowly. What do you look for in the waterfall?"** Long server waits on the document, render-blocking CSS and synchronous scripts before first paint, deep request chains for the LCP resource and fonts, queueing from too many requests on HTTP/1.1, and large downloads. Tie each to a fix.

**"What does Chrome's network throttling not capture?"** Packet loss, variability, realistic connection-setup costs and CPU speed. Mention Lighthouse's simulated throttling, WebPageTest, and real-user data.

**"How do you find what triggered an unexpected request?"** The Initiator column and tab: call stack for script requests, chain for resource requests, Shift-hover to highlight initiators.

```quiz
Q: In the Timing tab, a request shows 1.9 s of "Waiting for server response" and 40 ms of "Content Download". What is the best first fix?
- [ ] Compress the response with Brotli
- [ ] Add `preconnect` to the API origin
- [x] Investigate server-side processing or add caching at the server/CDN
- [ ] Split the JavaScript bundle
> The time is spent before the first byte arrives, so the server is slow to respond. Compression shortens the download phase, which is already short, and `preconnect` only removes DNS/TCP/TLS setup time.
```

```quiz
Q: Why does a web font referenced only inside a CSS file often start downloading late?
- [x] It cannot be discovered until the CSS has downloaded and been parsed, putting it at depth 2 in the initiator chain
- [ ] Fonts always have the lowest priority
- [ ] Browsers download fonts only after the `load` event
- [ ] The HTTP cache refuses to store fonts
> The preload scanner sees only resources referenced in HTML. A font in `@font-face` is found after the CSS arrives and the browser knows the font is needed. Fonts actually get high priority once discovered; the delay is discovery.
```

```quiz
Q: Which statement about DevTools network throttling is accurate?
- [ ] It throttles every tab and app on the computer
- [ ] It also slows down the CPU to mobile speed
- [x] It delays responses and limits throughput per request in the browser, but does not model packet loss or variability
- [ ] It slows responses served from a service worker cache
> Throttling is applied in the browser's network stack for that tab. CPU throttling is a separate setting in the Performance panel, and responses that do not go to the network are not throttled.
```

## Practice

1. Load a site with "Disable cache" and Slow 4G. Identify the LCP resource in the waterfall, its initiator chain depth, and its Priority.
2. Find a request whose Size shows `(disk cache)` on reload. Inspect its `Cache-Control` header and explain why it was cached.
3. Block a site's analytics domain with request blocking and confirm the page still works.
4. Write a page whose script fetches an API on click; use Copy as fetch on the request and run it in the Console.
5. Shift-hover the font requests on a site and draw its initiator chain on paper.

## Quick revision {#quick-revision}

- Open Network before loading; Preserve log across navigations; Disable cache simulates first visits while DevTools is open.
- Size `(memory cache)`/`(disk cache)`/`(ServiceWorker)` = no network transfer.
- Filters: `status-code:`, `method:`, `domain:`, `larger-than:`, `mime-type:`, leading `-` negates.
- Timing phases: Queueing, Stalled, DNS, Connection/SSL, Request sent, Waiting for server response (TTFB), Content Download.
- Long server wait → backend/CDN; long download → fewer bytes; long DNS/connect → preconnect; long queueing → fewer requests or higher priority.
- Blue line = `DOMContentLoaded`, red line = `load`.
- HTTP/1.1 ≈ 6 connections per origin; HTTP/2/3 multiplex.
- Throttling: presets plus custom profiles and Offline; approximate (no packet loss), per tab; pair with CPU throttling.
- Initiator: parser line, stylesheet, script stack, redirect, preflight; Shift-hover shows initiators green, dependants red.
- Deep initiator chains delay discovery; fix with preload, inlining references in HTML, or parallel data fetching.
- HAR and Copy as cURL may contain secrets.

## Key takeaways {#key-takeaways}

- The Network panel shows what the browser really sent and received, which settles arguments about what code "should" have done.
- Each timing phase maps to a different fix, so read the breakdown before optimising.
- The waterfall's shape — chains, gaps, staircases — reveals discovery and prioritisation problems.
- Throttling exposes slow-network behaviour cheaply but is an approximation; confirm with real devices and field data.
- The initiator chain explains why a request happened and why it started when it did; shortening that chain is one of the most effective loading optimisations.
