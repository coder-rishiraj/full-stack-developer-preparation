---
summary: The Performance API is the set of browser interfaces that expose high-resolution timestamps and timing entries for navigations, resources, paints, user interactions and your own code. You will learn its shared entry model, how to read it with PerformanceObserver, and how to use performance.now(), Navigation Timing, Resource Timing and User Timing to measure real users.
difficulty: intermediate
minutes: 55
objectives:
  - Explain the performance timeline, entry types and why PerformanceObserver with buffered entries is preferred over polling
  - Measure durations correctly with performance.now() and explain why Date.now() is unsuitable
  - Break a page load into DNS, connection, server and download phases using a PerformanceNavigationTiming entry
  - Read Resource Timing entries, including cross-origin limits and the buffer size
  - Instrument application code with performance.mark() and performance.measure() and send the results to analytics
---

## Introduction

DevTools can show you how *your* machine loads a page, but your users are on other machines. To know how long the page took for a commuter on a mid-range phone, the measurement has to happen in their browser and be sent back to you. The **Performance API** is the family of web platform interfaces that makes that possible. It gives you:

- a precise clock (`performance.now()`),
- detailed timings for the page navigation itself (Navigation Timing),
- timings for every resource the page fetched (Resource Timing),
- named marks and measures for your own code (User Timing),
- and entries for paints, long tasks, layout shifts, LCP and interactions, which power the [[b3-core-web-vitals]].

All of these share one data model — the **performance timeline** of `PerformanceEntry` objects — so once you understand it, every individual API is a variation on the same pattern. This is the field-measurement half of the workflow described in [[b3-browser-performance]]; the lab half is [[b3-perf-devtools]].

## Before you start

- **The event loop** — callbacks run later as tasks, so observers deliver entries asynchronously. See [[b3-browser-event-loop]].
- **Page load events** — `DOMContentLoaded` and `load`, which Navigation Timing records. See [[b3-page-load-events]].
- **HTTP basics** — DNS, TCP, TLS and caching, whose phases appear in timing entries. See [[b3-browser-http]] and [[b3-http-caching]].

## The intuition

Think of the browser as keeping a **logbook** for the page. Every time something measurable happens — the HTML arrived, an image finished downloading, a frame was painted, your code called `mark()` — it writes a line: what kind of event (`entryType`), a `name`, when it started (`startTime`) and how long it lasted (`duration`). All times are milliseconds since one shared starting point, the **time origin**, which for a page is roughly the moment its navigation started.

You can read the logbook afterwards (`performance.getEntriesByType(...)`) or ask to be told about new lines as they are written (`PerformanceObserver`). That is the whole model.

## The performance timeline

Every entry inherits four properties from `PerformanceEntry`:

| Property | Meaning |
|---|---|
| `entryType` | the kind of entry: `navigation`, `resource`, `mark`, `measure`, `paint`, `longtask`, `event`, `layout-shift`, `largest-contentful-paint`, … |
| `name` | a URL for resource/navigation entries, a label for marks and measures, `first-contentful-paint` for paints |
| `startTime` | milliseconds since the time origin |
| `duration` | milliseconds, or 0 for point-in-time entries such as marks |

Each type adds its own fields. You can check which types the current browser supports with `PerformanceObserver.supportedEntryTypes`.

### Reading entries: polling versus observing

There are two ways to read the timeline. The older one is to **poll** the buffer: `performance.getEntries()`, `getEntriesByType(type)` or `getEntriesByName(name)`. That works for types that are kept in the buffer (navigation, resource, mark, measure, paint), but you have to guess when to look, and some types — `longtask`, `event`, `layout-shift`, `largest-contentful-paint` — are only available through an observer.

The modern way is a **`PerformanceObserver`**:

```js title="observer.js (browser only, not run here)"
const po = new PerformanceObserver((list) => {
  for (const entry of list.getEntries()) {
    console.log(entry.entryType, entry.name, Math.round(entry.startTime));
  }
});
po.observe({ type: 'resource', buffered: true });
```

Three details matter. First, the callback runs **asynchronously**, in a later task, with a batch of entries — never in the middle of the work being measured. Second, `buffered: true` replays entries recorded before `observe()` was called; without it, an analytics script that loads late misses the navigation's early resources and paints. Third, the form `observe({ type, buffered })` takes one type; to observe several types, call `observe` once per type (the older `entryTypes: [...]` form accepts a list but does not support `buffered`).

## performance.now() {#b3-performance-now}

`performance.now()` returns the number of milliseconds since the **time origin**, as a floating-point number with sub-millisecond resolution. It is the clock you should use whenever you measure how long something took in JavaScript, in the browser and in Node.js (where it is also a global).

```js title="now.js"
// performance.now() is monotonic and relative to performance.timeOrigin.
const t0 = performance.now();
let x = 0;
for (let i = 0; i < 1e6; i++) x += i;
const t1 = performance.now();

console.log(typeof t0, t1 >= t0);
console.log(Math.abs(performance.timeOrigin + t1 - Date.now()) < 50);
console.log('sum', x);
```

```output
number true
true
sum 499999500000
```

The program does not print the duration itself because it varies on every run; it checks the two properties that matter. `t1 >= t0` always holds, and `timeOrigin + now()` is approximately the current Unix time in milliseconds, which is how you convert a performance timestamp into wall-clock time when you need one.

### Why not Date.now()?

`Date.now()` reads the **wall clock**: the system time, which can be changed by the user, adjusted by network time synchronisation, or jump at a daylight-saving fix. If the clock is corrected backwards during your measurement, `end - start` can be negative or wildly wrong. `performance.now()` is **monotonic**: it never goes backwards and runs at a constant rate, regardless of the system clock. It also has finer resolution: `Date.now()` returns whole milliseconds, while a short function may take 0.2 ms.

### The time origin

For a document, the time origin is the start of the navigation that created it, so `performance.now()` in an early script is often already a few hundred milliseconds. In a dedicated [[b3-web-workers|Web Worker]] the origin is when the worker was created, so `now()` values from a page and a worker are not directly comparable; convert both with their own `performance.timeOrigin`.

### Precision is deliberately reduced

After the Spectre vulnerabilities (2018), high-resolution timers became a security risk, because precise timing lets a page infer memory contents through cache side channels. Browsers therefore **coarsen** `performance.now()` and add jitter. In Chromium the resolution is 100 microseconds for ordinary pages and 5 microseconds for pages that are [[b3-cross-origin-isolation|cross-origin isolated]]; Firefox and Safari use their own, similar limits. For performance work this is fine — anything worth optimising takes far longer — but do not benchmark nanosecond operations by timing a single call. Run them many times and divide.

> [!TIP] Microbenchmarks lie
> Timing a function once on a warm machine tells you little: the JIT may not have optimised it yet, or may have optimised it away. Time many iterations, discard the first runs, and remember the user's device is slower.

## Performance Timing / Navigation Timing {#b3-performance-timing}

**Navigation Timing** describes how the current document itself was loaded: redirects, DNS, connection, request, response, parsing and load events. It is the tool for answering "where did the time go before the page even started rendering?" in field data.

### The legacy interface and the modern one

The original Navigation Timing Level 1 exposed `performance.timing`, an object of absolute Unix timestamps (`navigationStart`, `responseStart`, `loadEventEnd`, …). It is **deprecated**: it uses wall-clock times, has no sub-millisecond precision, and does not fit the entry model. Use Level 2 instead: a single `PerformanceNavigationTiming` entry, read with

```js title="nav-timing.js (browser only, not run here)"
const [nav] = performance.getEntriesByType('navigation');

const phases = {
  redirect: nav.redirectEnd - nav.redirectStart,
  dns: nav.domainLookupEnd - nav.domainLookupStart,
  connect: nav.connectEnd - nav.connectStart, // includes TLS
  tls: nav.secureConnectionStart > 0 ? nav.connectEnd - nav.secureConnectionStart : 0,
  serverWait: nav.responseStart - nav.requestStart,
  download: nav.responseEnd - nav.responseStart,
  domInteractive: nav.domInteractive,
  domContentLoaded: nav.domContentLoadedEventEnd,
  load: nav.loadEventEnd,
};
console.table(phases);
console.log(nav.type, nav.transferSize);
```

All the fields are **relative to the time origin**, so `startTime` of the navigation entry is 0 and fields such as `domInteractive` are already "milliseconds since navigation start". Fields for phases that did not happen are 0 — for example `secureConnectionStart` on plain HTTP or on a reused connection — which is why the TLS line checks it.

### The phases in order

```mermaid title="Navigation Timing phases"
flowchart LR
  A["startTime 0"] --> B["redirects"]
  B --> C["service worker / cache"]
  C --> D["DNS lookup"]
  D --> E["TCP + TLS connect"]
  E --> F["request sent"]
  F --> G["responseStart (TTFB)"]
  G --> H["responseEnd"]
  H --> I["DOM parsing: domInteractive"]
  I --> J["DOMContentLoaded"]
  J --> K["load event"]
```

Some fields deserve a note:

- `responseStart` is the [[b3-core-web-vitals|Time to First Byte]].
- `domInteractive` is when the parser finished the document; `domContentLoadedEventEnd` is after deferred scripts and `DOMContentLoaded` handlers ran.
- `type` tells you how the user arrived: `navigate`, `reload`, `back_forward` or `prerender`. Pages restored from the back/forward cache do not create a new navigation entry; listen for `pageshow` with `event.persisted` instead.
- `transferSize` is the bytes received over the network including headers; 0 means the document came from a cache.

### Using it

The value of Navigation Timing in RUM is segmentation. If p75 TTFB is poor, splitting it into redirect, DNS, connect and server-wait shows whether to work on the server, the CDN or the links that cause redirects. A long `domContentLoadedEventEnd - domInteractive` points at deferred scripts or heavy `DOMContentLoaded` handlers.

## Resource Timing API {#b3-resource-timing}

The **Resource Timing API** creates a `PerformanceResourceTiming` entry for every resource the document fetches — stylesheets, scripts, images, fonts, `fetch()` and `XMLHttpRequest` calls — with the same network phases as Navigation Timing. (In fact `PerformanceNavigationTiming` extends `PerformanceResourceTiming`.) It is how you find slow or oversized resources in real users' sessions.

```js title="resources.js (browser only, not run here)"
const slow = performance.getEntriesByType('resource')
  .filter((r) => r.duration > 500)
  .map((r) => ({
    url: r.name,
    type: r.initiatorType,       // 'img', 'script', 'link', 'fetch', 'css', ...
    ms: Math.round(r.duration),
    bytes: r.transferSize,       // 0 when served from cache
    cached: r.transferSize === 0 && r.decodedBodySize > 0,
  }));
console.table(slow);
```

### Key fields

| Field | Meaning |
|---|---|
| `name` | the resource URL |
| `initiatorType` | what started the request: element name (`img`, `script`, `link`), `css` for `url()` in CSS, `fetch`, `xmlhttprequest`, … |
| `startTime`, `responseEnd`, `duration` | when the fetch started and finished |
| `domainLookupStart` … `responseStart` | the same network phases as navigation |
| `transferSize` | bytes over the network, including headers |
| `encodedBodySize` / `decodedBodySize` | body size before and after decompression |
| `nextHopProtocol` | e.g. `h2` or `h3` |
| `renderBlockingStatus` | `blocking` or `non-blocking` (Chromium) |

`initiatorType` describes *who* started the request, not the content type: an image loaded by `fetch()` reports `fetch`.

### Cross-origin restrictions

For a resource from another origin, detailed timing could leak information (for example, whether a user is logged in somewhere, by measuring response sizes or cache hits). So unless the response includes a **`Timing-Allow-Origin`** header naming your origin (or `*`), the browser reports only `startTime`, `duration` and `responseEnd` and sets the detailed phase fields and the size fields to 0. A CDN or third-party API you control should send `Timing-Allow-Origin` so that your RUM can see inside its requests.

### The buffer limit

Browsers keep only **250 resource entries** in the performance buffer by default. A page that loads more (image-heavy feeds, long-lived single-page apps) stops recording new ones once full, and fires a `resourcetimingbufferfull` event. You can enlarge the buffer with `performance.setResourceTimingBufferSize(n)` or empty it with `performance.clearResourceTimings()`, but the better approach is a `PerformanceObserver`, which receives every entry regardless of the buffer.

> [!MISTAKE] Reading "duration" as download time
> `duration` covers the whole fetch: queueing, DNS, connection, waiting for the server and download. A 900 ms image may be 850 ms of waiting for a connection. Look at the phases before concluding that the file is too large.

## User Timing API (mark / measure) {#b3-user-timing}

The browser can time network requests and paints by itself, but it cannot know when *your* moments happen: "search results rendered", "checkout form ready", "chart redrawn". The **User Timing API** lets you add those to the performance timeline with two methods: `performance.mark()` records a named point in time, and `performance.measure()` records the duration between two points.

```js title="user-timing.js"
// User Timing: name points in time, then measure the gap between them.
performance.mark('parse:start', { detail: { rows: 3 } });
const rows = JSON.parse('[{"id":1},{"id":2},{"id":3}]');
performance.mark('parse:end');

const m = performance.measure('parse', 'parse:start', 'parse:end');
console.log(m.entryType, m.name, m.duration >= 0);
console.log(performance.getEntriesByName('parse:start')[0].detail);
console.log(performance.getEntriesByType('mark').map((e) => e.name));

performance.clearMarks();
console.log(performance.getEntriesByType('mark').length, rows.length);
```

```output
measure parse true
{ rows: 3 }
[ 'parse:start', 'parse:end' ]
0 3
```

Step by step: each `mark()` creates a `PerformanceMark` entry with `duration` 0 and the current `performance.now()` as its `startTime`. The optional `detail` can hold any structured-cloneable data, which is useful for attaching context such as the number of rows. `measure('parse', start, end)` finds the most recent marks with those names and creates a `PerformanceMeasure` whose `duration` is the gap. Since User Timing Level 3 (supported in current browsers and Node.js 16+), both methods **return the entry**, so you can read `m.duration` directly. `clearMarks()` removes marks from the buffer; `clearMeasures()` does the same for measures.

### Measure options

`measure()` accepts flexible arguments:

- `measure(name)` — from the time origin to now.
- `measure(name, startMark)` — from a mark to now.
- `measure(name, { start, end, duration, detail })` — `start` and `end` can be mark names or timestamps, and you give at most two of `start`, `end` and `duration`. To measure from a Navigation Timing field, pass its value as a number, e.g. `{ start: nav.responseStart }`.

### Why use it instead of performance.now() arithmetic

You could compute `performance.now()` differences yourself. Marks and measures are better for three reasons. They appear in the **DevTools Performance panel** in the Timings track, aligned with network and main-thread activity, so your own milestones are visible in every trace. They can be collected by a single `PerformanceObserver` and sent to analytics, instead of each feature inventing its own reporting. And they are cheap: creating a mark costs microseconds.

```js title="report-measures.js (browser only, not run here)"
new PerformanceObserver((list) => {
  for (const m of list.getEntries()) {
    navigator.sendBeacon('/rum', JSON.stringify({
      name: m.name, ms: Math.round(m.duration), detail: m.detail,
    }));
  }
}).observe({ type: 'measure', buffered: true });
```

`navigator.sendBeacon` queues the data so it is sent even if the user navigates away. In practice teams batch entries and send them on `visibilitychange` to the `hidden` state to reduce requests.

> [!WARNING] Mark names are global
> Two components both calling `mark('start')` overwrite each other's meaning, and `measure()` picks the most recent mark with that name. Namespace names (`search:start`) and clear them when done.

## In real systems

A typical RUM setup combines all of these: the `web-vitals` library for LCP, INP and CLS; the navigation entry for TTFB phases and navigation type; resource entries filtered to the LCP image, fonts and API calls; and User Timing measures for product milestones like "time to first search result". Everything is batched and sent with `sendBeacon` when the page is hidden, then aggregated by percentile per page type and device class. Frameworks also emit User Timing: React's development build and profiling tools record component work in the Performance panel's timings tracks.

## Trade-offs and alternatives

The Performance API reports what the browser knows, with privacy limits: coarsened clocks, cross-origin restrictions and rounded event durations. It cannot see time spent outside the page, such as an app's native code. Collecting every entry from every user is expensive; most teams sample a percentage of sessions. Browser support differs by entry type — `longtask`, `event` and `layout-shift` were Chromium-first — so feature-detect with `PerformanceObserver.supportedEntryTypes`.

## Common mistakes

- **Using `Date.now()` for durations.** It is not monotonic and has only millisecond resolution.
- **Observing without `buffered: true`.** Late-loading scripts miss entries recorded before they ran.
- **Relying on `performance.timing`.** It is deprecated; use the `navigation` entry.
- **Assuming all resources are recorded.** The 250-entry buffer fills up; use an observer.
- **Expecting detailed cross-origin timings.** Without `Timing-Allow-Origin`, phases and sizes are 0.

## Interview perspective

Common questions: "How would you measure how long a feature takes for real users?" (User Timing marks around the work, an observer, `sendBeacon`, p75 per segment). "Why `performance.now()` over `Date.now()`?" (monotonic, sub-millisecond, independent of clock changes; resolution coarsened for Spectre). "How do you find which third-party script is slow in production?" (Resource Timing filtered by origin, with the caveat about `Timing-Allow-Origin`).

```quiz
Q: A resource entry for `https://cdn.other.com/lib.js` has a duration of 640 ms but every phase field is 0. Why?
- [ ] The file was served from the memory cache
- [x] The response lacked a `Timing-Allow-Origin` header allowing your origin
- [ ] The resource buffer was full
> Cross-origin resources expose only start time, duration and end unless they opt in with `Timing-Allow-Origin`. A full buffer would mean no entry at all, and a cached file would still show phase fields for a same-origin resource.
```

```quiz
Q: Which clock should you use to measure a function's run time in the browser?
- [ ] `Date.now()`, because it is synchronised with real time
- [x] `performance.now()`, because it is monotonic and has sub-millisecond resolution
- [ ] `new Date().getTime()`, because it avoids the Spectre limits
> `Date.now()` and `getTime()` read the same wall clock, which can jump when the system time changes. `performance.now()` never goes backwards; its precision is coarsened but still far finer than whole milliseconds.
```

## Practice

1. Write a snippet that prints, for the current page, the five resources with the largest `transferSize`, and mark which are cross-origin without `Timing-Allow-Origin`.
2. Add `mark`/`measure` calls around a data-loading function in one of your projects, record a Performance trace, and find your measure in the Timings track.
3. From a navigation entry, compute the share of TTFB spent waiting on the server.

## Quick revision {#quick-revision}

- Timeline entries: `entryType`, `name`, `startTime`, `duration`, all ms from the time origin.
- Read with `getEntriesByType` (buffered types only) or `PerformanceObserver` with `buffered: true`.
- `performance.now()`: monotonic, sub-ms, relative to `timeOrigin`; coarsened (Chromium 100 µs, 5 µs cross-origin isolated).
- Navigation Timing L2: `getEntriesByType('navigation')[0]`; `responseStart` = TTFB; `performance.timing` is deprecated.
- Resource Timing: one entry per fetch; `initiatorType`, phases, `transferSize` 0 if cached; cross-origin details need `Timing-Allow-Origin`; buffer default 250.
- User Timing: `mark(name, { detail })`, `measure(name, start, end)` or options object; both return the entry; shows in DevTools Timings.
- Send RUM with `sendBeacon` on `visibilitychange` to hidden.

## Key takeaways {#key-takeaways}

- The Performance API is one logbook of timing entries, read by polling or, better, by observing.
- Measure durations with `performance.now()`, never with the wall clock.
- Navigation and Resource Timing split network time into phases, so you can tell server, network and size problems apart.
- User Timing puts your own milestones next to the browser's, both in field data and in DevTools traces.
- Privacy and security limits — clock coarsening, `Timing-Allow-Origin`, rounded durations — shape what you can measure.
