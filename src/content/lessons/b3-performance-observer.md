---
summary: PerformanceObserver subscribes your code to the browser's performance timeline — navigation and resource timings, paints, layout shifts, long tasks, interactions and your own marks. You will learn how to observe each entry type, how buffering works, and how to measure the Core Web Vitals from real users correctly.
difficulty: intermediate
minutes: 50
objectives:
  - Explain the performance timeline and how PerformanceObserver differs from performance.getEntries()
  - Use observe() with type and buffered correctly, and detect supported entry types
  - Identify what each major entry type (navigation, resource, paint, LCP, layout-shift, longtask, event) measures
  - Compute LCP, CLS and INP from raw entries and know when to report them
  - Decide when to use the web-vitals library instead of hand-written observers
---

## Introduction

Lab tools such as Lighthouse measure a page on one machine with one network profile. Real users
have slow phones, flaky networks, browser extensions and their own scrolling habits. To know how
fast your site is *for them*, the page itself must record what happened and send it home. That
practice is called **Real User Monitoring (RUM)**.

The browser already keeps a log of performance events as the page runs: when navigation
started, how long each script took to download, when the first content was painted, which
element was the largest paint, every unexpected layout shift, every slow interaction. That log is
the **performance timeline**, and each item in it is a **PerformanceEntry** with a `name`, an
`entryType`, a `startTime` and a `duration`, plus fields specific to its type.

**PerformanceObserver** is the subscription API for that timeline. Instead of asking "what
entries exist right now?" over and over, you register for the entry types you care about and the
browser calls you as new entries are recorded. Some entry types — the ones behind the Core Web
Vitals — are *only* available through an observer.

This is a measurement API built into the page, distinct from the DevTools Performance panel,
which profiles what the browser did on your own machine (see [[b3-devtools-performance]]).

## Before you start

- **The Performance API basics** — `performance.now()`, `performance.mark()` and
  `performance.measure()`. See [[b3-performance-api]] and [[b3-performance-now]].
- **Core Web Vitals** — what LCP, CLS and INP mean to users. See [[b3-core-web-vitals]].
- **Long tasks and the event loop** — why a 200 ms task blocks input. See
  [[b3-long-tasks-browser]] and [[b3-browser-event-loop]].

## The intuition

Think of the browser as keeping a flight recorder. Every notable event is written to it with a
timestamp. `performance.getEntries()` is like opening the recorder and reading what is there so
far: useful, but you have to remember to come back, and some channels are never stored there at
all. PerformanceObserver is like asking the recorder to forward you a copy of every new line on
the channels you choose, including lines that were written just before you asked, if you say
`buffered: true`.

## Observing the timeline

The pattern is the same for every entry type. These examples use `mark` and `measure`, which
also exist in Node.js, so the output below was captured by running them with Node 22.

```js title="observe-measures.js"
const observer = new PerformanceObserver((list) => {
  for (const entry of list.getEntries()) {
    console.log(entry.entryType, entry.name, entry.duration >= 0);
  }
});
observer.observe({ type: 'measure' });

performance.mark('work-start');
let total = 0;
for (let i = 0; i < 1e6; i++) total += i;
performance.mark('work-end');
performance.measure('work', 'work-start', 'work-end');
console.log('measured synchronously; total =', total);
```

```output
measured synchronously; total = 499999500000
measure work true
```

The callback receives a `PerformanceObserverEntryList`, whose `getEntries()` returns the new
entries (there are also `getEntriesByType` and `getEntriesByName`). Notice the order: the
`console.log` after `measure()` runs first. Entries are delivered **asynchronously**, in batches.
In browsers, delivery is queued as a task with low priority, so the callback may run some time
later — idle time is used when available — which keeps measurement from adding to the very jank
it measures.

### buffered: catching what already happened

Many entries are recorded before your monitoring script runs: the navigation timing, the first
paints, often the Largest Contentful Paint. With `buffered: true`, the first callback also
receives entries that were recorded before you called `observe`:

```js title="buffered.js"
performance.mark('boot');
performance.measure('boot-to-now', 'boot');

const late = new PerformanceObserver((list) => {
  console.log('late observer saw:', list.getEntries().map((e) => `${e.entryType}:${e.name}`));
  late.disconnect();
});
late.observe({ type: 'mark', buffered: true });
```

```output
late observer saw: [ 'mark:boot' ]
```

The mark was created before the observer existed, yet it was delivered. Without
`buffered: true`, this observer would print nothing. The browser keeps each entry type in its
own **buffer** of limited size (for example, the resource timing buffer defaults to 250 entries
and can be changed with `performance.setResourceTimingBufferSize()`); entries beyond a full
buffer are dropped from the buffer but still sent to observers that are already registered. When
a buffered observer's first callback knows entries were lost, it receives a third argument with
`droppedEntriesCount`.

> [!IMPORTANT] Always pass buffered for page-load metrics
> Analytics scripts are usually loaded late. An LCP or paint observer registered without
> `buffered: true` silently misses everything that happened before it, and you report nothing or
> a wrong value.

### type versus entryTypes

`observe` accepts one of two forms:

- `observe({ type: 'resource', buffered: true })` — one type per call, supports `buffered` and
  type-specific options such as `durationThreshold` for `event` entries. Call `observe` again on
  the same observer for each further type.
- `observe({ entryTypes: ['mark', 'measure'] })` — the older form, several types at once, but no
  `buffered` and no extra options.

You cannot mix them on one observer; doing so throws. Prefer the `type` form.

### Detecting support

Browsers support different entry types. `PerformanceObserver.supportedEntryTypes` is a frozen
array of what this browser can observe. Observing an unsupported type does not throw; it logs a
console warning and nothing is ever delivered, so check first:

```js title="supported.js"
console.log(PerformanceObserver.supportedEntryTypes.includes('mark'));
```

```output
true
```

## Performance Entry Types {#b3-po-entry-types}

A **performance entry type** is a category of timeline record, identified by the string in
`entry.entryType`. Each type measures one aspect of the page and adds its own fields to the
common `name`, `startTime` and `duration`. All times are milliseconds on the same clock as
`performance.now()`, measured from the start of navigation (the **time origin**).

| `entryType` | One entry per | Key fields | Support (late 2026, verify for your audience) |
|---|---|---|---|
| `navigation` | Page navigation | `domContentLoadedEventEnd`, `loadEventEnd`, `responseStart`, `type` | All engines |
| `resource` | Fetched resource (script, image, fetch/XHR, CSS) | `initiatorType`, `transferSize`, `responseEnd`, `nextHopProtocol` | All engines |
| `mark` / `measure` | `performance.mark()` / `measure()` call | `detail` | All engines |
| `paint` | `first-paint`, `first-contentful-paint` | `startTime` | Varies; FCP widely supported |
| `largest-contentful-paint` | Each new largest content candidate | `element`, `size`, `renderTime`, `loadTime`, `url` | Chromium, Firefox; Safari recent |
| `layout-shift` | Each unexpected layout shift | `value`, `hadRecentInput`, `sources` | Chromium only |
| `longtask` | Main-thread task over 50 ms | `duration`, coarse `attribution` | Chromium only |
| `long-animation-frame` | Rendering frame delayed over 50 ms | `blockingDuration`, `scripts` | Chromium (since 123) |
| `event` | Input event slower than a threshold | `interactionId`, `processingStart`, `processingEnd` | Chromium, Firefox; Safari recent |
| `first-input` | The first discrete input | same as `event` | Chromium, Firefox |
| `element` | Elements with an `elementtiming` attribute | `identifier`, `renderTime` | Chromium only |

Support changes over time; treat the column as a starting point and rely on
`supportedEntryTypes` at runtime.

### Navigation and resource timing

The `navigation` entry describes the document request itself: DNS lookup, connection, the time
to first byte (`responseStart`), and the document lifecycle events. `type` tells you whether it
was a normal navigation, a reload or a back/forward navigation. There is one per document, so
the buffered entry is all you need.

`resource` entries describe every subresource: scripts, stylesheets, images, fonts, and
`fetch`/XHR calls. They let you find slow third-party scripts in the field or report API latency
as users experience it. Cross-origin resources hide their detailed timing and sizes (most fields
are `0`) unless the server sends a `Timing-Allow-Origin` header. Resource URLs can contain
personal data in query strings, so strip or hash them before sending to analytics.

### Paint and largest-contentful-paint

`paint` entries mark **First Paint** (anything other than the default background rendered) and
**First Contentful Paint (FCP)** (the first text, image, SVG or non-blank canvas). There are at
most one of each.

`largest-contentful-paint` entries are emitted each time a **larger** content element is
rendered during load: first perhaps a heading, then a hero image when it decodes. The last
entry before the user interacts is the page's LCP. `entry.element` points at the element, which
is very useful for debugging which image to optimise (see [[b3-lcp]]).

### layout-shift

A layout shift happens when a visible element moves between frames without user input — an
advert pushes the article down, a font swap changes line wrapping. Each entry has a `value`, the
**layout shift score** for that frame (impact fraction times distance fraction), and
`hadRecentInput`, true if the shift happened within 500 ms of a user input such as a click or
keypress (expected shifts, which do not count towards CLS). `sources` lists up to five elements
that moved, for debugging. See [[b3-cls]].

### longtask and long-animation-frame

A `longtask` entry records any main-thread task longer than 50 ms, the threshold at which input
starts to feel delayed. Its attribution is deliberately coarse (it names the frame, not the
function) to avoid exposing cross-origin details, so it tells you *that* the main thread was
blocked more than *why* (see [[b3-long-task-api]]).

The newer `long-animation-frame` (LoAF) entry, in Chromium since version 123, measures whole
rendering frames that were delayed past 50 ms, and includes a `scripts` array naming the
script URLs and functions responsible. For diagnosing slow interactions it is more useful than
`longtask`.

### event and first-input

`event` entries are **Event Timing** records for user input events (clicks, key presses,
pointer events) whose total duration — from the hardware timestamp to the next paint after the
handlers ran — exceeds a threshold. The default threshold is 104 ms; you can lower it to as
little as 16 ms with `observe({ type: 'event', durationThreshold: 16, buffered: true })`. The
important extra field is `interactionId`: all events belonging to one user interaction (for a
tap, `pointerdown`, `pointerup` and `click`) share the same non-zero id. Each entry also splits
its time into input delay (`processingStart - startTime`), processing
(`processingEnd - processingStart`) and presentation delay (the rest), which tells you whether
to blame a busy main thread, slow handlers, or expensive rendering.

`first-input` is the first such interaction, recorded regardless of threshold. It powered the
retired First Input Delay metric.

### Your own marks and measures

`mark` and `measure` entries come from your code, and let you time application-specific work
such as "search results rendered" or "checkout step 2 interactive". In current browsers and
Node, `performance.mark(name, { detail })` and `performance.measure(name, { start, end, detail })`
accept extra data that ends up on the entry, which RUM tools can forward.

## Observing Web Vitals {#b3-po-web-vitals-observe}

**Observing Web Vitals** means computing Google's user-centric metrics — Largest Contentful
Paint, Cumulative Layout Shift and Interaction to Next Paint — in real users' browsers from raw
performance entries, and reporting them. The metrics and their meaning are covered in
[[b3-core-web-vitals]]; this section is about how they are measured with PerformanceObserver,
because each has rules that a naive observer gets wrong.

| Metric | Measures | Good | Poor |
|---|---|---|---|
| Largest Contentful Paint (LCP) | Loading: when the main content rendered | ≤ 2.5 s | > 4.0 s |
| Interaction to Next Paint (INP) | Responsiveness of interactions over the visit | ≤ 200 ms | > 500 ms |
| Cumulative Layout Shift (CLS) | Visual stability | ≤ 0.1 | > 0.25 |

The thresholds are assessed at the **75th percentile** of page visits. INP replaced First Input
Delay as a Core Web Vital in March 2024. The code below uses Chromium-only entry types for CLS,
so it is browser-only and was not run for this lesson.

### LCP: take the last candidate, stop at input

```js title="observe-lcp.js"
let lcp;
const lcpObserver = new PerformanceObserver((list) => {
  const entries = list.getEntries();
  lcp = entries[entries.length - 1]; // later candidates replace earlier ones
});
lcpObserver.observe({ type: 'largest-contentful-paint', buffered: true });

function finalizeLcp() {
  if (!lcp) return;
  lcpObserver.takeRecords().forEach((e) => { lcp = e; });
  lcpObserver.disconnect();
  console.log('LCP', Math.round(lcp.startTime), 'ms', lcp.element?.tagName);
}

// The browser stops reporting new candidates after input; so do we.
for (const type of ['keydown', 'click']) {
  addEventListener(type, finalizeLcp, { once: true, capture: true });
}
addEventListener('visibilitychange', () => {
  if (document.visibilityState === 'hidden') finalizeLcp();
}, { once: true });
```

The reasoning: each entry is a new, larger candidate, so the **latest** entry wins. The browser
stops emitting candidates once the user interacts (scrolling or a keypress), because content
appearing after that is a response to the user, not page load. Finalising on the first input or
when the page is hidden captures the value at the right moment; `takeRecords()` collects any
candidate queued but not yet delivered. `startTime` is the render time where available, or the
load time for cross-origin images without `Timing-Allow-Origin`.

A further rule the `web-vitals` library also applies: if the page was loaded in a background tab,
LCP is not meaningful, because nothing was painted for the user. And on back/forward cache
restores (see the `pageshow` event with `persisted === true`), the page is shown again without a
new navigation, so RUM libraries report a fresh LCP measured from the restore.

### CLS: session windows, not a plain sum

CLS was originally the sum of all layout shift scores for the life of the page, which unfairly
punished long-lived single-page apps. Since 2021 it is defined as the **largest session window**:
shifts are grouped into windows where each shift is less than 1 second after the previous one
and the whole window spans at most 5 seconds. A window's score is the sum of its shifts, and CLS
is the maximum window score.

```js title="observe-cls.js"
let cls = 0;
let windowValue = 0;
let windowEntries = [];

new PerformanceObserver((list) => {
  for (const entry of list.getEntries()) {
    if (entry.hadRecentInput) continue; // expected shifts after user input do not count
    const first = windowEntries[0];
    const last = windowEntries[windowEntries.length - 1];
    if (last && entry.startTime - last.startTime < 1000
             && entry.startTime - first.startTime < 5000) {
      windowValue += entry.value;
      windowEntries.push(entry);
    } else {
      windowValue = entry.value;
      windowEntries = [entry];
    }
    cls = Math.max(cls, windowValue);
  }
}).observe({ type: 'layout-shift', buffered: true });
```

CLS can grow for the whole life of the page, so it must be reported when the page is being
hidden (`visibilitychange` to `hidden`), using `navigator.sendBeacon()` so the request survives
the page closing. `unload` and `beforeunload` are unreliable on mobile and block the
back/forward cache, so do not use them for this.

### INP: worst interactions, grouped by interactionId

INP observes `event` entries, groups them by `interactionId` (taking the longest `duration` per
interaction), and reports approximately the worst interaction. To ignore one-off outliers on busy
pages, it skips one of the slowest interactions for every 50 interactions; for most pages with
fewer than 50 interactions, INP is the single slowest. Implementing that correctly — including
`first-input` as a fallback, the `durationThreshold`, and keeping only the top ten candidates —
takes enough care that hand-written versions are usually subtly wrong.

### Use the web-vitals library in production

Google's `web-vitals` package (around 2 KB) implements all of the above, including the
background-tab, back/forward cache, prerender and visibility rules:

```js title="report-vitals.js"
import { onLCP, onINP, onCLS } from 'web-vitals';

function send(metric) {
  const body = JSON.stringify({
    name: metric.name, value: metric.value, rating: metric.rating, id: metric.id,
  });
  navigator.sendBeacon('/analytics', body);
}

onLCP(send);
onINP(send);
onCLS(send);
```

This needs the npm package and a real page, so it cannot run in the lesson runner. Each `on…`
function calls `send` when the metric is final for the page (often when the page is hidden), and
`metric.rating` is `'good'`, `'needs-improvement'` or `'poor'` by the thresholds above. The
library's "attribution" build adds debugging details such as the LCP element and the INP event
target, which is how teams turn a bad number into a specific fix.

> [!NOTE] Field and lab numbers differ
> Your RUM numbers will not match Lighthouse. Lighthouse cannot measure INP at all (no real user
> interacts), and field CLS includes shifts after load that a lab run never sees. Treat field data
> as the truth about users and lab data as a debugging tool.

## How it works internally

The Performance Timeline specification defines a per-document list of registered observers and
per-type buffers. When the browser creates an entry (for example, the rendering step decides a
new LCP candidate was painted), it runs "queue a PerformanceEntry": the entry is appended to the
matching buffer if that type is buffered and there is room, and to the internal queue of every
observer registered for that type. If any observer received an entry, the browser queues a task
on the performance timeline task source, which it may run during idle time, and that task invokes
each observer's callback with its queued entries.

Several entry types are produced by other parts of the pipeline: paint timing and LCP by the
rendering step after a frame is presented, layout shifts by layout comparison between frames,
event timing by input dispatch plus the following paint. This is why their timestamps are
"render times" rather than the time your callback runs.

## In real systems

Performance observers power RUM products (Datadog RUM, New Relic Browser, Sentry Performance,
Vercel Speed Insights) and the Chrome User Experience Report that Google Search uses as a page
experience signal. In-house teams commonly: send Web Vitals with the page route and device class,
alert when the 75th percentile crosses a threshold, track `resource` timings of third-party
scripts, and record custom `measure` entries around key user journeys. Long animation frame
entries are increasingly used to find which script caused a poor INP.

## Trade-offs and alternatives

`performance.getEntriesByType()` is fine for entry types that are buffered and finished, such as
the single navigation entry after `load`. It cannot see `largest-contentful-paint`,
`layout-shift`, `event` or `longtask` (these are only exposed through observers) and requires
you to poll. Lab tools such as Lighthouse and the DevTools Performance panel give detailed
traces but only for your machine. RUM gives real distributions but coarse attribution. Mature
teams use both.

Observers themselves are cheap, but what you do in the callback is not free: avoid heavy work,
batch reporting, and sample traffic if volume is a concern.

## Common mistakes

**Omitting `buffered: true`.** The observer misses the LCP and paints that happened before it was
registered.

**Using the first LCP entry.** Later entries supersede earlier ones; the latest before input is
the LCP.

**Summing all layout shifts.** CLS uses the largest session window and excludes shifts with
`hadRecentInput`.

**Reporting on `unload`.** Unreliable on mobile and breaks the back/forward cache; report on
`visibilitychange` to `hidden` with `sendBeacon`.

**Mixing `type` and `entryTypes`.** Throws; use separate `observe` calls with `type`.

**Sending raw resource URLs.** They can contain tokens or personal data.

## Interview perspective

**"How would you measure Core Web Vitals for real users?"** Describe PerformanceObserver with
`buffered: true` for `largest-contentful-paint`, `layout-shift` and `event`, the special rules for
each metric, reporting on visibility change with `sendBeacon`, aggregation at the 75th
percentile, and say you would use the `web-vitals` library rather than reimplementing it.

**"Why does LCP sometimes change after the page looks loaded?"** A larger element rendered later,
for example a hero image that finished decoding, produced a new candidate.

**"What is INP and how is it different from FID?"** FID measured only the input delay of the
first interaction; INP measures the full latency (delay, processing, presentation) of essentially
the worst interaction during the visit.

## Practice

1. Write an observer that logs every resource over 100 KB (`transferSize`), with its
   `initiatorType`, and strips query strings from the URL.
2. Add `performance.mark` and `performance.measure` around a slow function in a page, observe the
   measure, and print its duration.
3. Observe `event` entries with `durationThreshold: 16`, group them by `interactionId`, and print
   the longest interaction and its input delay, processing time and presentation delay.
4. Explain, using the session-window rule, why two shifts of 0.06 two seconds apart give a CLS of
   0.06 and not 0.12.

```quiz
Q: An analytics script registers `observe({ type: 'largest-contentful-paint' })` three seconds after the page loaded. The LCP happened at 1.8 s. What does the observer receive?
- [ ] The 1.8 s entry, because LCP entries are always replayed
- [x] Nothing for that paint, because `buffered: true` was not set
- [ ] A `TypeError`, because LCP requires `entryTypes`
- [ ] An entry with `startTime` 3000
> Entries recorded before `observe()` are delivered only when `buffered: true` is passed with the
> `type` form. Without it, the observer only sees future candidates, and there are none after
> load, so the LCP is silently missed.
```

```quiz
Q: A page has layout shifts of 0.05 at 1.0 s, 0.05 at 1.5 s and 0.08 at 4.0 s, none after input. What is CLS?
- [ ] 0.18
- [x] 0.10
- [ ] 0.08
- [ ] 0.05
> The first two shifts are less than 1 s apart, so they form one window worth 0.10. The third
> comes 2.5 s after the previous shift, so it starts a new window worth 0.08. CLS is the largest
> window, 0.10, not the sum of all shifts.
```

## Quick revision {#quick-revision}

- `new PerformanceObserver((list, observer, { droppedEntriesCount }) => …)`;
  `observe({ type, buffered: true })`; `disconnect`, `takeRecords`.
- `type` form supports `buffered` and options; `entryTypes` form does not; never mix.
- Delivery is asynchronous, batched, low priority.
- `PerformanceObserver.supportedEntryTypes` for feature detection.
- Entry types: `navigation`, `resource`, `mark`, `measure`, `paint`, `largest-contentful-paint`,
  `layout-shift`, `longtask`, `long-animation-frame`, `event`, `first-input`, `element`.
- LCP = last candidate before input or hide; CLS = max session window (gaps < 1 s, ≤ 5 s),
  excluding `hadRecentInput`; INP = worst interaction by `interactionId` (skip one per 50).
- Thresholds at p75: LCP ≤ 2.5 s, INP ≤ 200 ms, CLS ≤ 0.1.
- Report on `visibilitychange` → `hidden` with `sendBeacon`; use the `web-vitals` library.

## Key takeaways {#key-takeaways}

- The performance timeline is the browser's own log of timing events; PerformanceObserver
  subscribes to it by entry type.
- `buffered: true` is essential for anything that may have happened before your script ran.
- Each entry type measures one thing, and several, including LCP, layout shifts and event timing,
  are only available through observers.
- Web Vitals have precise definitions — last LCP candidate, session-windowed CLS, interaction-based
  INP — that naive code gets wrong.
- In production, use the `web-vitals` library, report when the page is hidden, and compare field
  data at the 75th percentile.
