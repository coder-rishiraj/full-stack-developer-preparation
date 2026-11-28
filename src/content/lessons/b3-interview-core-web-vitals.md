---
summary: Core Web Vitals turn "the page feels slow" into three numbers — LCP for loading, INP for responsiveness and CLS for visual stability. You will learn what each one measures inside the browser, how to find which part of the pipeline is hurting it, and how to answer the classic interview prompt "this page has bad vitals, fix it".
difficulty: intermediate
minutes: 45
objectives:
  - Explain what LCP, INP and CLS measure and state their "good" thresholds and the 75th-percentile rule
  - Break a slow LCP into its four sub-parts and choose the fix that targets the largest one
  - Diagnose a poor INP by splitting an interaction into input delay, processing and presentation delay
  - Compute CLS from layout-shift entries using session windows, and prevent the common causes of shifts
  - Design a measurement plan that combines field data (real users) with lab data (Lighthouse, DevTools)
---

## Introduction

"Our product page feels slow" is not something an engineer can fix. It could mean the hero image arrives late, that the "Add to cart" button freezes for half a second, or that the text jumps down just as the user tries to tap it. These are three different problems with three different causes in the browser, and fixing the wrong one wastes a sprint.

**Core Web Vitals** are Google's attempt to name those three experiences with numbers that can be measured on real users' devices:

| Metric | Question it answers | Good | Poor |
|---|---|---|---|
| **Largest Contentful Paint (LCP)** | When did the main content appear? | ≤ 2.5 s | > 4.0 s |
| **Interaction to Next Paint (INP)** | When the user acted, how long until the screen responded? | ≤ 200 ms | > 500 ms |
| **Cumulative Layout Shift (CLS)** | How much did visible content jump around unexpectedly? | ≤ 0.1 | > 0.25 |

Values between the two columns are rated "needs improvement". A page passes a metric when the **75th percentile** of real page loads is in the good range, measured separately for mobile and desktop. The 75th percentile matters: it means a quarter of your users can have a worse experience than the number you report, and fixing only the fast devices does not move it.

INP replaced the older First Input Delay (FID) metric as a Core Web Vital in March 2024. FID only measured the *waiting* before the first interaction's handler started; INP measures the whole time to the next frame, for all interactions on the page. Interview answers that still talk about FID are out of date.

This lesson is the interview-scenario version of [[b3-core-web-vitals]]: it assumes you know roughly what the metrics are and focuses on reasoning from a bad number to a fix.

## Before you start

- **The rendering pipeline** — style, layout, paint, composite, and when the browser produces a frame. See [[b3-critical-rendering-path]] and [[b3-reflow-repaint]].
- **The event loop** — tasks, microtasks and why a long task blocks input. See [[b3-browser-event-loop]] and [[b3-long-tasks-browser]].
- **Resource loading** — what `preload`, `preconnect` and lazy loading do. See [[b3-resource-hints]] and [[b3-lazy-loading]].

## The intuition

Think of a restaurant. **LCP** is how long until your main course is on the table — the drinks arriving first does not count. **INP** is how long the waiter takes to acknowledge you every time you raise a hand, judged by the slowest acknowledgement of the evening, not the first. **CLS** is how often your plate gets moved while you are reaching for it.

Each metric maps to a different part of the browser. LCP is mostly a *network and priority* problem: is the important resource discovered early and fetched first? INP is a *main-thread* problem: is JavaScript hogging the single thread that also handles input and rendering? CLS is a *layout* problem: does the page reserve space for things before they arrive? Keeping that mapping in your head is what lets you diagnose quickly.

## LCP: loading the main content

LCP reports the render time of the largest image or text block visible in the viewport, relative to when the navigation started. Candidates are `<img>` elements, `<image>` inside SVG, the poster of a `<video>`, elements with a CSS `background-image` loaded via `url()`, and block-level elements containing text. The browser emits a new candidate each time a larger element paints, and stops once the user interacts (click, tap, key press) or scrolls, because after that the "main content" is no longer what the user is looking at.

### The four sub-parts

When LCP is an image, its time splits cleanly into four consecutive pieces. This breakdown is the single most useful tool for an interview answer, because each piece has different fixes.

```mermaid title="LCP split into sub-parts"
flowchart LR
  A["Time to First Byte"] --> B["Resource load delay"]
  B --> C["Resource load duration"]
  C --> D["Element render delay"]
```

1. **Time to First Byte (TTFB)** — from navigation start until the first byte of HTML arrives. Slow servers, redirects and no Content Delivery Network (CDN) caching land here.
2. **Resource load delay** — from TTFB until the browser *starts* fetching the LCP image. If the image is only referenced from JavaScript or a CSS file, the browser cannot discover it from the HTML, so this gap grows.
3. **Resource load duration** — the download itself. Large, uncompressed or wrongly sized images land here.
4. **Element render delay** — from download finished until the element actually paints. Render-blocking CSS, synchronous scripts, or a client-side framework that only inserts the `<img>` after hydration all show up here.

For a well-optimised page, most of the time is TTFB and download; the two "delay" parts should be close to zero. A common real-world finding is the opposite: the image downloads quickly but starts late, because it was hidden behind JavaScript.

### Fixes, matched to the sub-part

| Biggest sub-part | Typical cause | Fix |
|---|---|---|
| TTFB | Uncached server render, redirects | CDN / edge caching, remove redirect chains, stream HTML early |
| Load delay | Image discovered late or low priority | Put `<img>` in the HTML, `fetchpriority="high"`, `<link rel="preload" as="image">` for CSS backgrounds, `preconnect` to the image origin |
| Load duration | Bytes | Modern formats (AVIF/WebP), `srcset`/`sizes`, compression |
| Render delay | Blocking CSS/JS, client-only rendering | Inline critical CSS, `defer` scripts, server-render the hero |

```html title="hero.html"
<!-- The LCP image is in the HTML, high priority, and never lazy-loaded -->
<img
  src="/img/hero-800.avif"
  srcset="/img/hero-800.avif 800w, /img/hero-1600.avif 1600w"
  sizes="100vw"
  width="1600" height="900"
  fetchpriority="high"
  alt="Running shoes on a track">
```

The `width` and `height` attributes do not affect LCP directly but prevent a layout shift when the image arrives, which helps CLS. `fetchpriority="high"` tells the browser to fetch this image ahead of other images it discovers at the same time.

> [!MISTAKE] Lazy-loading the hero
> `loading="lazy"` on the LCP image delays its fetch until layout confirms it is near the viewport, which adds load delay. Lazy-load images below the fold, never the hero.

## INP: responding to input

An **interaction** is a click, a tap, or a key press (hovering and scrolling are not interactions for INP). For each one, the browser measures from the input event until the next frame is presented on screen. INP reports roughly the *worst* interaction during the page's life; on pages with many interactions, one outlier is ignored for every 50 interactions so a single freak event does not dominate.

Each interaction has three phases:

```mermaid title="One interaction measured by INP"
sequenceDiagram
  participant U as User
  participant M as Main thread
  participant S as Screen
  U->>M: click (waits while another task runs = input delay)
  M->>M: event handlers run (processing duration)
  M->>S: style, layout, paint (presentation delay)
```

- **Input delay** — the event waited because the main thread was busy with something else, for example a long analytics task or hydration.
- **Processing duration** — your `pointerdown`, `click`, `keydown` handlers running.
- **Presentation delay** — after handlers finish, the browser recalculates style and layout and paints. A handler that changes thousands of DOM nodes makes this phase long even if the JavaScript itself was quick.

Because there is only one main thread, the fix is almost always about doing less work before the next frame, or moving it out of the way:

- **Yield** inside long handlers so the browser can paint the visual feedback first. `await scheduler.yield()` (Chromium 129+) or `await new Promise(r => setTimeout(r, 0))` splits a task; see [[b3-scheduler-posttask]].
- **Update the UI first, then do the expensive part.** Show the spinner or the checked state, yield, then filter the list or send analytics.
- **Reduce rendering cost** — smaller DOM, `content-visibility: auto` for off-screen sections ([[b3-content-visibility]]), avoid layout thrashing ([[b3-interview-layout-thrashing]]).
- **Move pure computation to a Web Worker** ([[b3-web-workers]]).
- **Break up long tasks during load** (hydration, third-party scripts) because they cause input delay for early clicks.

```js title="yield-first.js"
// Paint the feedback before the heavy work so the next frame is not blocked.
async function onFilterClick(button, items, query) {
  button.setAttribute('aria-busy', 'true');            // cheap visual change
  await new Promise((resolve) => setTimeout(resolve, 0)); // let the frame render
  const visible = items.filter((item) => item.name.includes(query));
  console.log(`showing ${visible.length} of ${items.length}`);
  button.removeAttribute('aria-busy');
}

const fakeButton = { setAttribute() {}, removeAttribute() {} };
onFilterClick(fakeButton, [{ name: 'red shoe' }, { name: 'blue hat' }], 'shoe');
```

```output
showing 1 of 2
```

The program runs in Node with a stand-in button so you can see the flow; in a browser, the `setTimeout` gap is where the browser can run rendering and present the busy state. Whether the browser actually paints in that gap depends on its frame timing, which is why `scheduler.yield()` — which resumes ahead of other queued tasks — is preferred where available.

## CLS: keeping the layout stable

A **layout shift** happens when a visible element changes its start position between two frames without the user causing it. Each shift gets a score:

`layout shift score = impact fraction × distance fraction`

The *impact fraction* is the share of the viewport covered by the unstable elements (before and after positions combined). The *distance fraction* is the largest distance any of them moved, divided by the viewport's largest dimension. An ad that pushes the whole article down by a quarter of the screen produces a large score.

CLS does not add up every shift over the page's lifetime; long-lived single-page apps would be punished unfairly. Instead it groups shifts into **session windows**: a window continues while shifts come less than 1 second apart, up to a maximum of 5 seconds. CLS is the sum of the *worst* window. Shifts within 500 ms of a user input are excluded (the entry's `hadRecentInput` is `true`), because the user expected something to move.

The calculation below follows those rules on a set of recorded entries:

```js title="cls-windows.js"
// Each entry: when the shift happened (ms) and its score.
// hadRecentInput marks shifts within 500 ms of a user input.
const shifts = [
  { startTime: 1000, value: 0.05, hadRecentInput: false },
  { startTime: 1400, value: 0.04, hadRecentInput: false },
  { startTime: 1900, value: 0.03, hadRecentInput: false },
  { startTime: 4000, value: 0.20, hadRecentInput: true },  // after a click: ignored
  { startTime: 9000, value: 0.06, hadRecentInput: false },
  { startTime: 9300, value: 0.02, hadRecentInput: false },
];

function cls(entries) {
  let worst = 0;
  let windowValue = 0;
  let first = null;
  let last = null;
  for (const e of entries) {
    if (e.hadRecentInput) continue;
    const startsNewWindow =
      first === null ||
      e.startTime - last >= 1000 ||   // gap of 1 s or more
      e.startTime - first >= 5000;    // window is capped at 5 s
    if (startsNewWindow) {
      windowValue = 0;
      first = e.startTime;
    }
    windowValue += e.value;
    last = e.startTime;
    worst = Math.max(worst, windowValue);
    console.log(`t=${e.startTime} window=${windowValue.toFixed(2)}`);
  }
  return worst;
}

console.log('CLS =', cls(shifts).toFixed(2));
```

```output
t=1000 window=0.05
t=1400 window=0.09
t=1900 window=0.12
t=9000 window=0.06
t=9300 window=0.08
CLS = 0.12
```

The first three shifts are less than a second apart, so they form one window worth 0.12. The large 0.20 shift is skipped because it followed a click. The last two form a second window of 0.08. CLS is the worse window, 0.12 — "needs improvement", even though no single shift was large.

The usual causes and fixes:

| Cause | Fix |
|---|---|
| Images/iframes without dimensions | `width`/`height` attributes or CSS `aspect-ratio` so space is reserved |
| Ads, embeds, cookie banners inserted above content | Reserve a slot with `min-height`; place banners as overlays |
| Web fonts swapping with different metrics | `font-display: optional`, or `size-adjust`/`ascent-override` on the fallback; see [[b3-font-loading-perf]] |
| Late content injected above existing content | Insert below the viewport, or behind a user action |
| Animating `top`/`height` | Animate `transform`, which does not move layout boxes |

> [!NOTE] Transforms do not count
> Moving an element with `transform: translateY()` does not change its layout position, so it does not create layout-shift entries. That is one more reason to animate with transforms.

## How it works internally

All three metrics come from performance entries the browser exposes through `PerformanceObserver` ([[b3-performance-observer]]): `largest-contentful-paint`, `layout-shift`, and `event` (with `interactionId` grouping the events of one interaction). The `web-vitals` npm library from Google wraps these with the edge cases handled — back/forward cache restores, tab visibility changes, prerendered pages — and is what most production code uses:

```js title="report-vitals.js (browser, not run here)"
import { onLCP, onINP, onCLS } from 'web-vitals/attribution';

function send(metric) {
  // sendBeacon survives the page being hidden or unloaded
  navigator.sendBeacon('/vitals', JSON.stringify({
    name: metric.name,
    value: metric.value,
    rating: metric.rating,
    attribution: metric.attribution, // e.g. LCP sub-parts, INP phases, shifted element
  }));
}

onLCP(send);
onINP(send);
onCLS(send);
```

This block needs a bundler and the `web-vitals` package, so it is not runnable on this page. The `attribution` build is what makes field data actionable: it reports the LCP element and its sub-parts, the INP interaction's target and its three phases, and the element responsible for the largest shift.

Two internal details affect your numbers. First, INP and CLS are reported when the page is hidden (tab switch, navigation away), because that is when their final values are known — so report on `visibilitychange`, not on `unload`. Second, these APIs are implemented in Chromium-based browsers; Firefox supports LCP since version 122 but not the layout-shift or event-timing pieces in the same way, and Safari has historically supported none of them. Field data from the Chrome User Experience Report (CrUX) therefore reflects Chrome users only.

## Worked scenario: an e-commerce product page

An interviewer says: "Product page, mobile p75 LCP 4.1 s, INP 380 ms, CLS 0.22. Walk me through it."

A strong answer is structured, not a list of tips:

1. **Confirm with field data.** Look at CrUX or your own Real User Monitoring (RUM) with attribution. Lab tools (Lighthouse) use one simulated device and cannot measure INP at all, since there is no user; they report Total Blocking Time (TBT) as a proxy.
2. **LCP.** Attribution says the LCP element is the product image, with 1.8 s of resource load delay. The image is set by the React gallery component after hydration. Fix: render the first image in server HTML with `fetchpriority="high"`; lazy-load the rest of the gallery.
3. **INP.** The worst interaction is "select size", 380 ms, mostly processing duration: the handler re-renders the whole page and calls three analytics libraries synchronously. Fix: update only the size selector, yield, then send analytics; memoise the recommendations list so it does not re-render.
4. **CLS.** The largest shift is the review-stars widget loading above the price. Fix: reserve its height with `min-height`.
5. **Verify.** Ship behind a flag, compare p75 of the treated group after a few days (field data needs real traffic), and add a Lighthouse CI budget to stop regressions in the lab.

## Trade-offs and alternatives

Core Web Vitals are deliberately few. They miss things that matter to particular apps — time to a usable search result, smoothness of long scroll lists, server errors. Teams usually add custom metrics with the User Timing API (`performance.mark`) for their key journey.

Optimising for the metric rather than the user is a real risk. Hiding content until it is fully loaded can improve CLS while making the page feel slower; preloading too many resources can delay the one that matters, because bandwidth is shared. Every `preload` and `fetchpriority="high"` should be justified by the LCP element.

Lab and field data disagree for good reasons: the lab runs one device on one network with no user, cold caches and no ads, while the field includes old phones, warm caches and real interactions. Use the lab to debug and prevent regressions, and the field to decide whether you are done.

## Common mistakes

- **Reporting averages.** Means hide the slow tail. Use p75 (and look at p95 when debugging).
- **Fixing INP with a debounce.** Debouncing an input delays the response, which can make INP *worse*. INP wants visible feedback quickly; defer the expensive part, not the feedback. See [[b3-interview-debounce-raf]].
- **Treating Lighthouse's score as the goal.** Lighthouse cannot see INP and uses a fixed throttled device; a 100 score does not mean real users pass.
- **Preloading everything.** Too many high-priority requests compete with the LCP resource.
- **Sending metrics on `unload`.** That event is unreliable on mobile and blocks the back/forward cache; use `visibilitychange` with `sendBeacon` ([[b3-interview-spa-navigation]]).

## Interview perspective

**"What replaced FID and why?"** INP, in March 2024. FID measured only the input delay of the first interaction, so a page could pass while having slow handlers or slow rendering on every later click. INP covers all three phases across all interactions.

**"Our LCP is bad but the image is small."** Ask for the sub-parts. A small image with bad LCP usually has high load delay (late discovery) or render delay (blocking CSS/JS, client rendering), not a download problem.

**"How would you find what causes layout shifts?"** The `web-vitals/attribution` build or a `PerformanceObserver` for `layout-shift` entries; each entry's `sources` lists the shifted nodes with before/after rectangles. DevTools' Performance panel highlights layout-shift regions ([[b3-devtools-performance]]).

**Follow-up: "Can an SPA route change have its own LCP?"** Not by the standard definition: LCP stops at the first interaction and belongs to the hard navigation. Chromium has experimented with soft-navigation measurement, but it is not part of Core Web Vitals as of 2026 releases; say that you would add custom User Timing marks for route changes.

## Practice

1. Take any page you work on, open DevTools → Performance, record a load, and identify the LCP element and how long its request waited before starting.
2. Change the CLS calculator so the 9000/9300 shifts have values 0.10 and 0.05. Which window wins now, and what is CLS?
3. Write a click handler that toggles a "selected" class and then sorts 50,000 items; restructure it so the class change can paint before the sort runs.

```quiz
Q: A product page's LCP image downloads in 200 ms, but there is 1.5 s between the HTML arriving and the image request starting. What is the most direct fix?
- [ ] Compress the image to AVIF
- [x] Make the image discoverable in the HTML with `fetchpriority="high"` instead of inserting it from JavaScript
- [ ] Add `loading="lazy"` to the image
- [ ] Move the server closer to users
> The gap is resource load delay — the browser started fetching late. Compression shortens load duration (already 200 ms), lazy loading makes the delay longer, and a closer server reduces TTFB, which is not the dominant part.
```

```quiz
Q: Which change can improve INP for a slow "Apply filter" button?
- [ ] Debouncing the click handler by 300 ms
- [ ] Replacing `transform` animations with `top`
- [x] Updating the button's state first, yielding to the browser, and then filtering the list
- [ ] Preloading the page's fonts
> INP ends at the next paint after the interaction. Showing feedback and yielding lets that paint happen early. A debounce adds delay before anything happens, `top` animations add layout work, and fonts affect loading, not interaction latency.
```

```quiz
Q: Shifts of 0.05, 0.05 and 0.05 happen 300 ms apart, then much later one shift of 0.12. What is CLS?
- [ ] 0.27
- [x] 0.15
- [ ] 0.12
- [ ] 0.05
> CLS is the largest session window, not the total. The three close shifts form one window of 0.15; the later shift is its own window of 0.12. Summing everything (0.27) was the old definition before session windows were introduced in 2021.
```

## Quick revision {#quick-revision}

- LCP ≤ 2.5 s, INP ≤ 200 ms, CLS ≤ 0.1, judged at the **75th percentile** of real loads, mobile and desktop separately.
- INP replaced FID in March 2024; it covers input delay + processing + presentation for all clicks, taps and key presses.
- LCP sub-parts: TTFB → load delay → load duration → render delay; fix the biggest one.
- LCP fixes: image in HTML, `fetchpriority="high"`, never lazy-load the hero, preload CSS backgrounds, CDN, modern formats, inline critical CSS.
- INP fixes: feedback first then yield (`scheduler.yield()`), smaller DOM/re-renders, workers, break up long tasks.
- CLS = worst session window (gap < 1 s, max 5 s); shifts within 500 ms of input excluded; reserve space, animate transforms, tune font fallbacks.
- Measure with `web-vitals/attribution` + `sendBeacon` on `visibilitychange`; lab (Lighthouse/TBT) for debugging, field (CrUX/RUM) for truth.

## Key takeaways {#key-takeaways}

- Each vital points at a different part of the browser: LCP at discovery and priority, INP at the main thread, CLS at layout.
- Diagnose by breaking the metric into its phases before choosing a fix.
- Field data at p75 decides success; lab data helps you find causes and catch regressions.
- Most LCP problems are "the browser found the image too late", not "the image is too big".
- Good INP means fast visual feedback, not fewer events.
- CLS is the worst burst of shifts, so reserving space for late content is the main defence.
