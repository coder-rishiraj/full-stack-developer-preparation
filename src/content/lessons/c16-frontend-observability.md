---
summary: Backend dashboards can be green while users stare at a frozen page. You will learn how Real User Monitoring measures what people actually experience, what the Core Web Vitals mean and how to read them, how to capture and group browser errors, how to join a browser span to the backend trace it caused, and how to measure API latency from the client's side.
difficulty: intermediate
minutes: 60
objectives:
  - Explain LCP, INP and CLS, their thresholds, and why they are judged at the 75th percentile
  - Design a Real User Monitoring pipeline that collects, samples, segments and reports field data
  - Capture browser errors and unhandled rejections with source maps, release tags and grouping
  - Link a browser span to backend spans with traceparent and configure CORS so the header is allowed
  - Break client-observed API latency into network, queueing and server time with Resource Timing and Server-Timing
---

## Introduction

A backend team can watch every server metric in [[c16-metrics]], every request in [[c16-tracing]], and still miss what users feel. The server says the `/orders` endpoint answers in 80 ms at p99. The user on a mid-range phone over a train's mobile connection waits four seconds for the page to show anything, then taps a button that does nothing for half a second because the main thread is busy parsing JavaScript. None of that time is on the server.

**Frontend observability** closes that gap. It collects telemetry from the place the product is actually used, the browser, and connects it to the backend telemetry you already have. It answers questions a server cannot: how long did the page take to become useful, did it respond when tapped, did it jump around, which JavaScript errors did people hit, and how much of a slow API call was the network rather than our code.

This lesson covers five pieces. **Core Web Vitals** are the standard user-experience metrics. **Real User Monitoring (RUM)** is the pipeline that measures them on real devices. **Frontend error tracking** catches exceptions the server never sees. **Trace linking** joins a click in the browser to the backend spans it caused. **Client-side latency** shows API timing from the caller's side. Browser APIs in this lesson are described from the W3C specifications and browser documentation; the browser snippets were not run here, while the Node-runnable examples were.

## Before you start

- [[c16-latency-percentiles]]: why averages hide pain and what p75 or p99 mean. Web Vitals are judged at a percentile.
- [[c16-tracing]] and [[c16-otel]]: spans, trace ids and OpenTelemetry (OTel). The trace-linking section extends them into the browser.
- [[c16-header-propagation]]: how `traceparent` carries context between services.
- [[b3-core-web-vitals]] (optional): the frontend track's deeper treatment of how to *improve* the vitals. This lesson is about *measuring* them.
- [[b3-cors]]: why a browser refuses some cross-origin requests. Trace headers trigger it.

## The intuition

Think of a restaurant. The kitchen keeps a log: each dish took eight minutes to cook. That is server-side monitoring. But a diner experiences more than cooking time: the wait for a table, the waiter taking the order, the walk from kitchen to table, the dish arriving with the wrong side. A restaurant that only reads the kitchen log will believe service is excellent while reviews say otherwise.

RUM is asking every diner, automatically, how long each stage felt and what went wrong, then joining that to the kitchen log by order number. The order number is the trace id. The analogy stops working in one place: diners volunteer opinions, while RUM measures objective timings and errors, and it measures *every* visit you choose to sample, not only the people who complain.

## Core Web Vitals (LCP, INP, CLS) {#c16-web-vitals}

**Core Web Vitals** are three metrics, defined by Google and the Chrome team and implemented as browser performance APIs, that each capture one part of how a page feels: how fast the main content appears, how quickly the page responds to input, and how stable the layout is. They matter for two reasons. They are good proxies for user frustration, and Google uses them as a search ranking signal, so product and marketing teams care about them too.

### Largest Contentful Paint (LCP)

**Largest Contentful Paint (LCP)** is the time from the start of navigation until the largest image or text block in the viewport is rendered. "Largest" is the point: a spinner or a header bar paints early but tells the user nothing, while the hero image or the main article text is what they came for. The browser reports *candidates* as larger elements render, and the last candidate before the user first interacts (click, tap or key press) is the final LCP. Scrolling also stops further candidates.

Thresholds: **good ≤ 2.5 s**, **needs improvement ≤ 4 s**, **poor > 4 s**. Slow LCP usually comes from a slow server response (Time to First Byte, TTFB), render-blocking CSS or scripts, a late-discovered hero image, or client-side rendering that waits for JavaScript and an API call before showing anything. That last cause is where frontend and backend meet: an API that takes 900 ms in a client-rendered page adds roughly 900 ms to LCP.

### Interaction to Next Paint (INP)

**Interaction to Next Paint (INP)** measures responsiveness. For each click, tap or key press, the browser measures the time from the input until the next frame is painted, which includes waiting for the main thread to be free, running event handlers, and rendering. INP reports roughly the worst interaction of the visit; for pages with very many interactions it ignores one outlier per 50 interactions so a single freak event does not dominate.

Thresholds: **good ≤ 200 ms**, **needs improvement ≤ 500 ms**, **poor > 500 ms**. INP replaced First Input Delay (FID) as a Core Web Vital in March 2024. FID only measured the *delay before the first* handler started, so a page whose handlers took two seconds to run could still score well; INP counts the whole interaction and every interaction. Long INP almost always means long tasks on the main thread: large JavaScript bundles evaluating, heavy React re-renders, or synchronous work in a handler.

### Cumulative Layout Shift (CLS)

**Cumulative Layout Shift (CLS)** measures visual stability: how much visible content moves unexpectedly. Each shift gets a score of *impact fraction × distance fraction* (how much of the viewport the moved elements cover, times how far they moved relative to the viewport). Shifts within 500 ms of a user input are excluded, because content moving after you click "expand" is expected. Shifts are grouped into **session windows** (shifts less than 1 s apart, a window lasting at most 5 s), and CLS is the score of the worst window, not the sum over the whole visit, so a long-lived single-page app is not penalised for simply being open longer.

Thresholds: **good ≤ 0.1**, **needs improvement ≤ 0.25**, **poor > 0.25**. CLS is unitless. Typical causes are images without width and height, ads or banners injected above content, and web fonts swapping in with different metrics.

### Judging at the 75th percentile

A single page load tells you little, because devices and networks vary enormously. The standard is to collect each metric across many visits and judge the **75th percentile (p75)**, split by mobile and desktop. If p75 LCP is under 2.5 s, three quarters of visits had a good LCP. p75 rather than p50 is chosen so a page cannot pass while a large minority suffers, and rather than p99 because the extreme tail is dominated by conditions the site cannot control.

```js title="p75-lcp.js"
// LCP samples (ms) from 20 page views, as a RUM backend would receive them
const lcp = [1200, 950, 3100, 1800, 2200, 1400, 900, 5200, 1600, 2000,
             1100, 2600, 1300, 1700, 4100, 1000, 1500, 2400, 1900, 1250];

function percentile(values, p) {
  const sorted = [...values].sort((a, b) => a - b);
  // nearest-rank: the smallest value with at least p% of samples at or below it
  const rank = Math.ceil((p / 100) * sorted.length);
  return sorted[rank - 1];
}

function rate(v) {
  if (v <= 2500) return 'good';
  if (v <= 4000) return 'needs improvement';
  return 'poor';
}

const p75 = percentile(lcp, 75);
console.log(`p50 LCP: ${percentile(lcp, 50)} ms`);
console.log(`p75 LCP: ${p75} ms -> ${rate(p75)}`);
const counts = {};
for (const v of lcp) counts[rate(v)] = (counts[rate(v)] ?? 0) + 1;
console.log(counts);
```

```output
p50 LCP: 1600 ms
p75 LCP: 2200 ms -> good
{ good: 16, 'needs improvement': 2, poor: 2 }
```

The page passes at p75 even though two visits had a poor LCP of over 4 s. That is the intended trade-off, and it is also why a RUM tool should let you drill into the poor visits rather than only show the headline number.

### Lab data versus field data

**Lab data** comes from a synthetic run: Lighthouse or WebPageTest loading the page on a fixed device and network profile. It is repeatable and useful in CI, but it is one device and it cannot measure INP properly, because nobody interacts with the page (Lighthouse reports Total Blocking Time as a lab proxy). **Field data** comes from real visits. Public field data for popular sites is available in the Chrome User Experience Report (CrUX), aggregated over a rolling 28 days from Chrome users who opted in. That is too coarse and too slow to debug a release, which is why teams run their own RUM.

> [!NOTE] Browser support
> Chromium-based browsers have exposed all three metrics the longest. Support in Firefox and Safari has been arriving later and differs per metric, so check a current compatibility table before assuming a metric exists for every visitor. Missing values are a sampling bias: your INP may describe only Chrome users.

## Real User Monitoring {#c16-rum}

**Real User Monitoring (RUM)** is the practice of measuring performance and errors inside real users' browsers during real visits, sending those measurements to a backend, and analysing them like any other telemetry. It is the field-data side of frontend observability. The contrast is **synthetic monitoring**, where a robot loads the page from a known location on a schedule; synthetic checks tell you whether the site is up and catch regressions in a controlled setting, while RUM tells you what users actually experienced across every device, network and country.

### What a RUM agent collects

A RUM agent is a small script loaded early on the page. Its raw material is a set of browser APIs:

| Source | What it gives |
|---|---|
| `PerformanceObserver` with `largest-contentful-paint`, `layout-shift`, `event` entries | The inputs for LCP, CLS and INP |
| Navigation Timing (`PerformanceNavigationTiming`) | DNS, connect, TTFB and load timings for the page itself |
| Resource Timing (`PerformanceResourceTiming`) | The same phases for every script, image and `fetch` |
| Long Tasks and Long Animation Frames | Main-thread work over 50 ms, the usual cause of bad INP |
| `error` and `unhandledrejection` events | JavaScript failures (next section) |
| Context | Page route, release version, device class, connection type, country |

Writing the metric logic yourself is error-prone: the session windows for CLS and the interaction grouping for INP are subtle. Most teams use Google's small open-source `web-vitals` library or a vendor agent that wraps it. With `web-vitals` (version 4 and later; `onFID` was removed in v4):

```ts title="rum.ts (browser fragment)"
import { onCLS, onINP, onLCP, type Metric } from 'web-vitals';

const queue: object[] = [];

function record(metric: Metric) {
  queue.push({
    name: metric.name,            // 'LCP' | 'INP' | 'CLS'
    value: metric.value,
    rating: metric.rating,        // 'good' | 'needs-improvement' | 'poor'
    id: metric.id,                // unique per page load, for deduplication
    route: location.pathname.replace(/\/\d+/g, '/:id'), // low-cardinality route
    release: '2026.12.1',
  });
}

onLCP(record);
onINP(record);
onCLS(record);

// Flush when the page is hidden: the last reliable moment on mobile
addEventListener('visibilitychange', () => {
  if (document.visibilityState === 'hidden' && queue.length > 0) {
    navigator.sendBeacon('/rum', JSON.stringify(queue.splice(0)));
  }
});
```

This is a browser-only fragment that needs the `web-vitals` package, so it does not run on this page. Three decisions in it matter. INP and CLS are not final until the visit ends, so the library reports them late, often when the page becomes hidden; that is why the flush happens on `visibilitychange` to `hidden`. Mobile browsers often kill a backgrounded tab without firing `unload`, so `visibilitychange` is the reliable hook. `navigator.sendBeacon` queues a small POST that the browser delivers even as the page goes away, where a normal `fetch` might be cancelled (`fetch` with `keepalive: true` is the alternative). And the route is templated (`/orders/:id`), because raw URLs would create one series per order, the cardinality problem in [[c16-cardinality-cost]].

### The pipeline

```mermaid title="A RUM pipeline"
flowchart LR
  B["Browser agent"] -->|"sendBeacon, batched"| C["Collector endpoint"]
  C --> F["Filter bots, validate, enrich geo"]
  F --> S["Sample and store events"]
  S --> A["Aggregate p75 by route, device, release"]
  A --> D["Dashboards and alerts"]
  S --> X["Drill into single sessions"]
```

The collector is a public endpoint that anyone can post to, so it must validate payloads, cap their size and rate-limit, and it should drop obvious bots. Enrichment adds coarse geography from the IP address and then discards the address. Events are stored raw for drill-down for a short time and aggregated into percentiles by route, device class, country and release for long-term dashboards.

### Segmenting and sampling

A global p75 hides almost everything. A release that makes the checkout page slow on Android can vanish inside a site-wide number dominated by fast desktop visits to the home page. The useful views are **segmented**: by route, by device class (mobile or desktop, sometimes by device memory), by connection type, by country, and above all by **release**, so a deploy that moves p75 INP from 180 ms to 320 ms on one route is visible within an hour.

High-traffic sites sample. Vitals are aggregates, so a 10 % random sample of page loads gives accurate percentiles at a tenth of the cost, as long as sampling is decided **once per page load** (so all of a visit's metrics and errors are kept or dropped together) and the rate is recorded so counts can be scaled back up. Errors are often sampled at a higher rate than performance events because they are rarer and individually more useful.

> [!WARNING] Privacy
> RUM runs on users' devices, so it is covered by privacy law and consent rules. Do not send full URLs with query strings (they often hold emails or tokens), form contents, or user ids unless your privacy policy and consent flow allow it. Session replay tools, which record the DOM, need masking of inputs by default. See [[c16-pii-redaction]].

## Frontend Error Tracking {#c16-fe-error-tracking}

**Frontend error tracking** means capturing JavaScript exceptions and failed operations in the browser, sending them with enough context to debug, and grouping identical failures so a team sees "this bug hit 3,200 users since release 2026.12.1" rather than 3,200 separate messages. The server never sees these errors: a `TypeError` in a click handler means a button silently does nothing, and the only evidence is in the user's browser.

### Capturing errors

Two global events catch what your code does not:

```ts title="errors.ts (browser fragment)"
function report(kind: string, error: unknown, extra: Record<string, unknown> = {}) {
  const err = error instanceof Error ? error : new Error(String(error));
  const payload = {
    kind,
    message: err.message,
    stack: err.stack,             // minified positions; resolved later with source maps
    route: location.pathname,
    release: '2026.12.1',
    ...extra,
  };
  navigator.sendBeacon('/errors', JSON.stringify(payload));
}

// Uncaught exceptions thrown synchronously or from callbacks
addEventListener('error', (event) => {
  if (event.error) report('error', event.error);
});

// Promises rejected with nobody awaiting them: most async bugs land here
addEventListener('unhandledrejection', (event) => {
  report('unhandledrejection', event.reason);
});
```

The `error` event fires for uncaught exceptions; the `unhandledrejection` event fires when a promise rejects and no handler is attached, which is where most bugs in `async` code end up. Resource failures (an image or script that fails to load) fire `error` on the element and do not bubble, so agents listen in the capture phase if they want them. Errors that your code catches and handles are not reported by these events; frameworks add hooks for them, such as React error boundaries, which catch render errors and let you report them before showing a fallback UI.

Failed API calls are a separate category. A `fetch` that returns 500 is not an exception at all, since `fetch` only rejects on network failure, so the agent instruments `fetch` and records non-2xx responses with their URL template, status and trace id. Grouping those by endpoint often finds backend problems that server-side error rates already show, but from the user's side, including requests that never reached the server (DNS failures, blocked by an extension, offline).

### Making stacks readable

Production JavaScript is bundled and minified, so a stack trace says `at e (main.4f2a.js:1:48213)`. A **source map** is a file the bundler emits that maps every position in the minified file back to the original file, line, column and name. Error-tracking services resolve stack frames with them server-side. The usual practice is to upload source maps to the error-tracking service during the build, tagged with the release, and not to serve them publicly, since they expose your original source. If the release tag on the error does not match the uploaded maps, frames stay unreadable, so the release string must come from the same build. [[b1-source-maps]] explains the format.

> [!MISTAKE] All errors say "Script error."
> A script loaded from another origin (a CDN) that throws will report only `Script error.` with no stack, because browsers hide details of cross-origin scripts. Fix it with both halves: the `<script crossorigin="anonymous">` attribute and an `Access-Control-Allow-Origin` header on the CDN response.

### Grouping and noise

Error trackers compute a **fingerprint** per event, typically from the error type and the top in-app stack frames after source mapping, and count events and distinct users per fingerprint. That turns a flood into a short list ranked by users affected, and lets a team mark an issue as resolved in a release and get notified if it comes back.

Browser error streams are noisy. Extensions inject scripts that throw, old browsers lack APIs, bots run half your code, and benign messages such as `ResizeObserver loop completed with undelivered notifications` appear constantly. Filter by stack origin (only frames from your own bundles), ignore known benign messages deliberately, and alert on *rates and new fingerprints after a release* rather than on raw counts. An error that 0.5 % of sessions hit on every release is a backlog item; a fingerprint that appears for the first time in the new release and climbs is a page-worthy regression.

## Linking Browser Spans to Backend Traces {#c16-fe-be-trace-link}

**Linking browser spans to backend traces** means starting the distributed trace in the browser, so that a user's click, the `fetch` it sends and every backend span it causes all share one trace id. Without it, a slow interaction in RUM and a slow request in your tracing backend are two unconnected facts; with it, you can open the click and see that 1.4 s of it was a database query three services away.

### How the context crosses the network

Browser tracing uses the same mechanism as service-to-service tracing ([[c16-traceparent-baggage]]). The OpenTelemetry JavaScript SDK for the web creates a span for the user interaction or page load, and its `fetch` and `XMLHttpRequest` instrumentation creates a child span per request and adds a `traceparent` header. The backend's OTel instrumentation reads that header and makes its server span a child of the browser span.

```js title="traceparent.js"
// Build a W3C traceparent header the way a browser tracer does
function randomHex(bytes) {
  const a = new Uint8Array(bytes);
  crypto.getRandomValues(a);
  return Array.from(a, (b) => b.toString(16).padStart(2, '0')).join('');
}

function makeTraceparent(traceId, spanId, sampled) {
  return `00-${traceId}-${spanId}-${sampled ? '01' : '00'}`;
}

function parseTraceparent(header) {
  const m = /^00-([0-9a-f]{32})-([0-9a-f]{16})-([0-9a-f]{2})$/.exec(header);
  if (!m) return null;
  const [, traceId, parentId, flags] = m;
  if (/^0+$/.test(traceId) || /^0+$/.test(parentId)) return null; // all-zero ids are invalid
  return { traceId, parentId, sampled: (parseInt(flags, 16) & 1) === 1 };
}

const header = makeTraceparent(randomHex(16), randomHex(8), true);
console.log(header.length, header.split('-').map((p) => p.length));
const fixed = '00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01';
console.log(parseTraceparent(fixed));
console.log(parseTraceparent('00-00000000000000000000000000000000-00f067aa0ba902b7-01'));
```

```output
55 [ 2, 32, 16, 2 ]
{
  traceId: '4bf92f3577b34da6a3ce929d0e0e4736',
  parentId: '00f067aa0ba902b7',
  sampled: true
}
null
```

The header is always 55 characters: version `00`, a 16-byte trace id, the 8-byte id of the *parent* span (here the browser's fetch span), and flags whose low bit says whether the caller sampled the trace. The parser rejects all-zero ids, as the W3C spec requires. A real SDK does all of this for you; the snippet shows what is on the wire.

```mermaid title="One click, one trace"
sequenceDiagram
  participant U as User
  participant B as Browser (OTel web SDK)
  participant G as API gateway
  participant O as orders-api
  U->>B: click "Place order"
  Note over B: span "click place-order", trace 4bf9...
  B->>G: OPTIONS preflight (traceparent is not a safelisted header)
  G-->>B: 204, Access-Control-Allow-Headers: traceparent, tracestate
  B->>G: POST /orders, traceparent: 00-4bf9...-<fetch span>-01
  G->>O: POST /orders, traceparent: 00-4bf9...-<gateway span>-01
  O-->>G: 201
  G-->>B: 201
  Note over B: fetch span ends, exported with trace 4bf9...
```

### The CORS step

If the API is on a different origin than the page (`app.example.com` calling `api.example.com`), adding a `traceparent` header makes the request non-simple, so the browser sends a **CORS preflight** `OPTIONS` request first ([[b3-cors-preflight]]). The API must answer with `Access-Control-Allow-Headers` that includes `traceparent` (and `tracestate` if used), or the browser blocks the real request and the feature breaks the application. For this reason the OTel fetch instrumentation does **not** add the header to cross-origin requests by default; you list the origins you control in its `propagateTraceHeaderCorsUrls` option. Never propagate to third-party origins: their CORS policy will reject the header, and you would leak your trace ids to them.

The preflight is an extra round trip per new URL and method combination until its result is cached (`Access-Control-Max-Age`, which browsers cap, Chromium at two hours). Serving the API on the same origin through a path prefix (`/api`) avoids preflights entirely.

### The page load itself

A `fetch` can carry a header, but the initial HTML document request cannot, because the browser makes it before any of your JavaScript exists. The common workaround reverses the direction: the server includes the trace context of the request that rendered the page, either in a `<meta name="traceparent">` tag that the OTel document-load instrumentation reads, or in a `Server-Timing: traceparent;desc="00-..."` response header readable through Navigation Timing. The browser then makes its page-load span part of that server trace.

### Sampling and the two halves

The browser usually makes the sampling decision for traces it starts, and the backend honours the sampled flag with a parent-based sampler. If the backend uses its own ratio sampler and ignores the parent, you get browser spans whose backend half was dropped, or the reverse. Browser spans are exported to an OTel Collector over HTTP (OTLP/HTTP), which needs its own CORS configuration and should sit behind a proxy that rate-limits and authenticates, since it is a public endpoint.

## API Latency from the Client Perspective {#c16-client-metrics}

**Client-perspective API latency** is how long an API call takes as measured by the code that makes it, in the browser or a mobile app, from the moment the request is issued until the response body has arrived. It always includes more than the server's own number: name resolution, connection and TLS set-up, queueing in the browser, the trip through CDNs, load balancers and gateways, and downloading the body. A server histogram for `POST /orders` and a client histogram for the same call can disagree by hundreds of milliseconds, and both are correct.

### Breaking a request into phases

The Resource Timing API records timestamps for every request the page makes, `fetch` calls included. Subtracting adjacent timestamps gives the phases:

```js title="client-phases.js"
// One fetch seen from the browser (Resource Timing, ms since navigation start)
const entry = {
  startTime: 1000, domainLookupStart: 1002, domainLookupEnd: 1030,
  connectStart: 1030, secureConnectionStart: 1055, connectEnd: 1110,
  requestStart: 1110, responseStart: 1410, responseEnd: 1480,
};
const serverDuration = 120; // from the Server-Timing header: app;dur=120

const phases = {
  'queue/stall': entry.domainLookupStart - entry.startTime,
  dns: entry.domainLookupEnd - entry.domainLookupStart,
  'tcp+tls': entry.connectEnd - entry.connectStart,
  'waiting (TTFB)': entry.responseStart - entry.requestStart,
  download: entry.responseEnd - entry.responseStart,
};
const total = entry.responseEnd - entry.startTime;
for (const [k, v] of Object.entries(phases)) console.log(`${k.padEnd(15)} ${String(v).padStart(4)} ms`);
console.log(`${'total'.padEnd(15)} ${String(total).padStart(4)} ms`);
const waiting = phases['waiting (TTFB)'];
console.log(`server work ${serverDuration} ms, network+proxies in TTFB ${waiting - serverDuration} ms`);
```

```output
queue/stall        2 ms
dns               28 ms
tcp+tls           80 ms
waiting (TTFB)   300 ms
download          70 ms
total            480 ms
server work 120 ms, network+proxies in TTFB 180 ms
```

The numbers are an illustrative entry, typed in so the program runs anywhere; in a browser you would get them from `performance.getEntriesByType('resource')` or a `PerformanceObserver`. Read the result from top to bottom. 110 ms went on setting up a new connection (DNS plus TCP plus TLS, where `secureConnectionStart` marks the TLS start); a reused keep-alive connection would show zero for both. The 300 ms "waiting" phase is the time to first byte, which contains the server's work plus the network round trip plus every proxy in between. The server reported its own time with a **`Server-Timing`** response header (`Server-Timing: app;dur=120`), which the browser exposes on the entry's `serverTiming` list, so the remaining 180 ms is outside your application code: network latency, the gateway, or a load balancer queue.

For cross-origin requests, the detailed timestamps are zeroed and `serverTiming` is empty unless the response carries a **`Timing-Allow-Origin`** header naming your page's origin. Without it you get only `startTime` and the total duration. This catches many teams whose API lives on a separate subdomain.

### What to measure and how

Record a client-side histogram per API **route template** and status class, segmented like other RUM data (device, connection type, country, release). Track percentiles, not averages ([[c16-p50-p95-p99]]). Record failures that have no status at all: timeouts, aborts and network errors, which never appear on the server. And include retries: if the client retries a failed call, the user waited for both attempts, so the client span should cover the whole operation, with child spans per attempt.

Comparing the two sides is the diagnostic. When server p95 is flat but client p95 climbs, the cause is between them: a CDN or gateway change, TLS or connection-reuse problems, a region with poor routing, or larger response bodies on slow connections. When both climb together, the server is the place to look. When client latency is high only on one route in one release, look at the frontend itself: requests issued one after another (a waterfall) instead of in parallel, or queued behind other requests on a busy HTTP/1.1 connection, where browsers allow only about six connections per host.

> [!TIP]
> An SLO that matters to users is best measured at the client or as close to it as possible, for example at the edge load balancer. A server-side SLO can be met while users are failing, because requests that never arrive are invisible to the server.

## How it works internally

All of the browser measurements come from the **Performance Timeline**: the browser writes entries (navigation, resource, paint, layout shift, event timing) into a buffer, and `PerformanceObserver` delivers them to your callback asynchronously, after the work is done, so observing has little effect on the page. Timestamps are `DOMHighResTimeStamp` values in milliseconds relative to the page's time origin, deliberately coarsened (to around 100 µs or less precise, depending on isolation) to limit timing attacks.

The agent's own cost matters: a RUM script that blocks the main thread worsens the INP it is measuring. Good agents load asynchronously, do almost nothing during the visit except buffer small objects, and send in batches when the page is hidden. Browser spans are exported the same way, through a batching span processor that flushes on `visibilitychange`.

On the backend, RUM events land in two kinds of store: an event store for raw sessions (retained for days) and a metrics store of pre-aggregated histograms per segment (retained for months). The trace links let a tracing backend show the browser span as the root of the trace, with the fetch span, the gateway and the services beneath it.

## In real systems

Vendor RUM products (Datadog RUM, New Relic Browser, Sentry, Grafana Faro, Elastic RUM, Dynatrace) bundle all five pieces, and Sentry and similar tools started from error tracking and grew performance features. Open-source stacks combine `web-vitals`, the OpenTelemetry web SDK and an OTel Collector, sending traces to Tempo or Jaeger and metrics to Prometheus or a time-series store. Teams with a mature setup typically have a release dashboard showing p75 LCP, INP and CLS and the error rate per route, before and after each deploy, with alerts on regressions of the new release against the previous one. Synthetic checks run alongside for availability and for pages that receive too little traffic to measure in the field.

## Trade-offs and alternatives

| Approach | Strengths | Limits |
|---|---|---|
| Synthetic (Lighthouse, scripted browsers) | Repeatable, works before launch and in CI, no privacy concerns | One device and network, no real INP, misses real-world variety |
| CrUX public field data | Free, real Chrome users | 28-day aggregate, Chrome only, no per-release or per-route detail for most sites |
| Self-run RUM | Real users, any segmentation, links to traces | Script weight, ingestion cost, privacy work, needs enough traffic |
| Server-side only | Already exists, cheap | Blind to rendering, client errors and network |

RUM's main costs are the extra script on every page, the volume of events (which sampling controls), and the privacy obligations. Its main limit is traffic: a page with a hundred visits a day does not give stable percentiles, and synthetic monitoring is the better tool there.

## Common mistakes

- **Reporting averages of Web Vitals.** A mean LCP is pulled around by a few very slow visits and hides the distribution. Use p75 per segment, as the thresholds assume.
- **Sending metrics on `unload`.** Mobile browsers often never fire it, so late-finalised metrics (INP, CLS) are lost exactly for mobile users. Flush on `visibilitychange` to `hidden` with `sendBeacon`.
- **Raw URLs as labels.** `/orders/81723` as a dimension creates unbounded cardinality. Template routes before sending.
- **Unmapped stack traces.** Source maps uploaded for the wrong release, or not at all, make every error unreadable. Upload maps in the same build step that sets the release tag.
- **Propagating `traceparent` everywhere.** Adding it to third-party requests breaks them through CORS and leaks ids. Allow-list your own origins and allow the header in your API's CORS configuration.
- **Trusting `fetch` to throw on HTTP errors.** It resolves for 404 and 500. Record `response.ok` and status explicitly.

## Interview perspective

- *"Our backend p99 is 150 ms but users say the app is slow. How do you investigate?"* Good answers separate where time goes: measure LCP and INP in the field, break API calls into phases with Resource Timing and Server-Timing, check for request waterfalls and main-thread long tasks, and link browser spans to backend traces to see the whole path. The key insight is that the server's number is only one slice of the user's wait.
- *"Why did INP replace FID?"* FID measured only the input delay of the first interaction; INP covers processing and rendering time for all interactions, so it reflects responsiveness through the whole visit.
- *"How does a trace start in the browser and continue in Java?"* The web SDK creates a span and injects `traceparent` into `fetch`; cross-origin calls need the header allowed in CORS; the backend instrumentation extracts it and creates a child span. Mention parent-based sampling so both halves are kept.
- A follow-up is often about cost: sample per page load, keep errors at a higher rate, aggregate early.

## Practice

1. A route's p75 LCP is 2.3 s on desktop and 4.6 s on mobile. The site-wide p75 is 2.4 s. Explain what a single dashboard number hides here and which segments you would add.
2. Write the CORS response headers an API on `api.example.com` must send so that `app.example.com` can call it with `traceparent` and `tracestate`, and the browser can read its detailed Resource Timing and `Server-Timing` data.
3. After a release, error volume doubles, but 90 % of the new events have the message `Script error.` and no stack. Give the likely cause and the two-part fix.
4. Client p95 for `GET /catalog` rose from 300 ms to 700 ms while server p95 stayed at 90 ms. List three places the extra time could be, and which Resource Timing phase would show each.

```quiz
Q: A page's INP is 450 ms. Which description is correct?
- [ ] The page took 450 ms to show its first content
- [x] Roughly the slowest interaction took 450 ms from input to the next painted frame, which rates as needs improvement
- [ ] The first click waited 450 ms before its handler started, which is poor
> INP measures input to next paint across all interactions, reporting about the worst one; 450 ms is between the 200 ms and 500 ms thresholds. First content is a paint metric, and "delay before the first handler" describes the retired FID.
```

```quiz
Q: A browser `fetch` to `https://api.example.com` with an added `traceparent` header fails before reaching the server. What is the most likely cause?
- [ ] The trace id is not valid hexadecimal
- [ ] Browsers forbid setting `traceparent`
- [x] The CORS preflight response does not list `traceparent` in `Access-Control-Allow-Headers`
> A custom header makes the cross-origin request non-simple, so the browser sends a preflight `OPTIONS`; if the response does not allow the header, the real request is never sent. `traceparent` is not a forbidden header name, and a malformed id would reach the server and simply be ignored.
```

```quiz
Q: Why are Core Web Vitals judged at the 75th percentile rather than the median?
- [ ] The median cannot be computed from browser data
- [x] So a page cannot pass while a large minority of visits have a poor experience, without letting rare extreme conditions dominate
- [ ] p75 is always lower than the median, making targets easier
> p75 means at least three quarters of visits met the threshold. The median would allow half of visits to be poor; p99 would be driven by unusual devices and networks. Higher percentiles are never lower than the median.
```

## Quick revision {#quick-revision}

- **LCP**: navigation start to largest image or text block rendered. Good ≤ 2.5 s, poor > 4 s.
- **INP**: input to next paint, about the worst interaction of the visit. Good ≤ 200 ms, poor > 500 ms. Replaced FID in March 2024.
- **CLS**: worst session window of unexpected layout shifts (impact × distance). Good ≤ 0.1, poor > 0.25. Shifts within 500 ms of input excluded.
- Judge vitals at **p75**, separately for mobile and desktop; lab data cannot measure real INP.
- **RUM**: agent on real pages, `PerformanceObserver` plus `web-vitals`, flush on `visibilitychange` with `sendBeacon`, template routes, segment by release, sample per page load, respect privacy.
- **Error tracking**: `error` and `unhandledrejection` events, framework hooks, non-2xx `fetch` results; upload **source maps** per release; fingerprint and alert on new or rising issues; `Script error.` needs `crossorigin` plus CORS.
- **Trace linking**: web SDK injects `traceparent` into `fetch`; allow it in CORS (`Access-Control-Allow-Headers`); allow-list own origins; page load linked via `<meta>` or `Server-Timing`; parent-based sampling.
- **Client latency** = connection set-up + queueing + network + proxies + server + download. Resource Timing gives phases; `Server-Timing` gives server time; cross-origin detail needs `Timing-Allow-Origin`.

## Key takeaways {#key-takeaways}

- The server's latency is one slice of what the user waits for; frontend observability measures the rest where it happens.
- LCP, INP and CLS describe loading, responsiveness and stability, and are read at p75 per segment, never as averages.
- A RUM pipeline is a telemetry pipeline with extra constraints: unreliable page lifecycles, a public ingestion endpoint, cardinality from URLs, and privacy law.
- Browser errors are invisible to the backend; source maps, release tags and fingerprints turn them into a ranked, actionable list.
- One trace id from click to database is achieved with `traceparent` on `fetch`, made possible by an explicit CORS allowance.
- Comparing client and server percentiles for the same call tells you whether to look in your code, the network path or the frontend.
