---
summary: Core Web Vitals are three field metrics — Largest Contentful Paint, Interaction to Next Paint and Cumulative Layout Shift — that measure loading, responsiveness and visual stability as users experience them. You will learn exactly how each is defined and measured, what thresholds count as good, and how to diagnose and fix each one, along with the supporting metrics FCP and TTFB.
difficulty: intermediate
minutes: 60
objectives:
  - Explain what LCP, INP and CLS each measure and state their "good" thresholds at the 75th percentile
  - Break an LCP time into its four subparts and choose a fix for the largest one
  - Decompose an interaction's latency into input delay, processing time and presentation delay
  - Calculate a layout shift score and a CLS value from session windows
  - Use FCP and TTFB to tell server problems from rendering problems
---

## Introduction

"Make the site faster" is not an actionable goal. Faster at what? Showing the first pixel, showing the article, responding to a click? In 2020 Google proposed a small, stable set of metrics that each capture one part of the user experience, and called them **Core Web Vitals**. Since March 2024 they are:

| Metric | Question it answers | Good | Poor |
|---|---|---|---|
| Largest Contentful Paint (LCP) | When is the main content visible? | ≤ 2.5 s | > 4.0 s |
| Interaction to Next Paint (INP) | How quickly does the page respond to input? | ≤ 200 ms | > 500 ms |
| Cumulative Layout Shift (CLS) | Does content move unexpectedly? | ≤ 0.1 | > 0.25 |

Values between the two columns are rated "needs improvement". A page **passes** a metric when its 75th-percentile value (p75) across real visits is in the good range, evaluated separately for mobile and desktop. Using p75 means a page is not judged by its luckiest users, but one extreme outlier cannot fail it either.

Two **supporting metrics** are not Core Web Vitals but are essential for diagnosis: First Contentful Paint (FCP, good ≤ 1.8 s) and Time to First Byte (TTFB, good ≤ 0.8 s). They explain *why* LCP is slow.

The vitals matter beyond engineering pride: they are part of Google Search's page experience signals, and they are the numbers product teams track. This lesson teaches each metric precisely enough that you can reason about edge cases, read field data, and know which lever moves which number. It builds on [[b3-browser-performance]]; measuring the metrics in your own code is covered in [[b3-performance-api]].

## Before you start

- **The rendering pipeline and paint** — what it means for content to be painted. See [[b3-critical-rendering-path]] and [[b3-paint]].
- **The event loop and long tasks** — why input waits while JavaScript runs. See [[b3-browser-event-loop]] and [[b3-long-tasks-browser]].
- **Layout** — how the browser positions boxes, and why inserting content moves other content. See [[b3-layout]].

## The intuition

Picture opening a news article on your phone. First, the screen is white (waiting for the server — **TTFB**). Then the logo and headline appear (**FCP**). A moment later the large photo and the first paragraph are in place — now the page "looks loaded" (**LCP**). You start reading, an advert loads above the paragraph and the text jumps down (**CLS**). You tap the "expand comments" button and wait a moment before anything changes (**INP**).

Each metric is anchored to a moment you, the user, would notice. That is the design principle: the metric should get worse exactly when the experience gets worse.

## Where the numbers come from

Every vital is built on browser APIs that report **performance entries** (see [[b3-performance-api]]): `largest-contentful-paint` entries for LCP, `event` entries for INP, `layout-shift` entries for CLS, and `paint` and `navigation` entries for FCP and TTFB. These APIs are implemented in Chromium-based browsers; Firefox and Safari have added some of them over time (for example LCP and INP support in recent versions), so check current browser-support tables before relying on cross-browser field data. Google's open-source `web-vitals` JavaScript library wraps the entries and applies the exact rules described below, which is why teams use it instead of reimplementing them.

```mermaid title="Where each metric falls on a page load timeline"
flowchart LR
  A["Navigation starts (time 0)"] --> B["First byte of HTML: TTFB"]
  B --> C["First text or image painted: FCP"]
  C --> D["Largest element painted: LCP"]
  D --> E["User interactions: INP measured until page is left"]
  A -.-> F["Layout shifts: CLS accumulates for the whole page life"]
```

Note that INP and CLS are measured over the **whole lifetime** of the page, not just the load. A single-page application that shifts content on every route change, or a handler that becomes slow after ten minutes of use, will show up in them.

## Largest Contentful Paint (LCP) {#b3-lcp}

**Largest Contentful Paint (LCP)** is the time from the start of the navigation until the largest image or text block visible in the viewport is rendered. It approximates "when does the main content appear?", which users care about far more than when the first pixel appears. Good is 2.5 seconds or less at p75; poor is more than 4 seconds.

### Which elements count

Only some elements are **LCP candidates**:

- `<img>` elements (for animated images, the first frame),
- `<image>` elements inside an `<svg>`,
- `<video>` elements (the poster image, or the first frame when no poster is set),
- elements with a background image loaded through CSS `url()` (not gradients),
- block-level elements containing text nodes, such as paragraphs and headings.

The size used is the **visible area in the viewport**: anything clipped or off-screen is excluded, and for images the smaller of the rendered size and the intrinsic size is used, so stretching a tiny image does not make it "larger". Chrome also ignores elements with `opacity: 0` and low-information images such as full-viewport placeholders.

### How the browser reports it

LCP is not computed once. As the page loads, each time a new element becomes the largest painted so far, the browser emits a new `largest-contentful-paint` entry. The **last entry before the user first interacts** (a tap, click, keypress or scroll) is the page's LCP; the browser stops reporting after the first input because interactions often change what is visible. If the largest element is later removed, the previous candidate remains — removal does not reset LCP.

```js title="observe-lcp.js (browser only, not run here)"
new PerformanceObserver((list) => {
  const entries = list.getEntries();
  const last = entries[entries.length - 1]; // latest candidate so far
  console.log('LCP candidate', last.startTime, last.element, last.url);
}).observe({ type: 'largest-contentful-paint', buffered: true });
```

`buffered: true` delivers entries recorded before the observer was created, which matters because analytics scripts usually load after the LCP element has painted. In production you report the final value when the page becomes hidden (`visibilitychange`), which is what the `web-vitals` library does.

### The four subparts

To fix a slow LCP you need to know where the time went. When the LCP element is an image, its time splits into four consecutive parts:

| Subpart | From → to | Typical cause when large |
|---|---|---|
| Time to First Byte | navigation start → first byte of HTML | slow server, redirects, no CDN |
| Resource load delay | TTFB → image request starts | image discovered late (inserted by JS, CSS background, lazy-loaded) |
| Resource load duration | request start → image fully downloaded | image too large, wrong format, low priority |
| Element render delay | image downloaded → element painted | render-blocking CSS/JS, main thread busy, hydration |

For a well-optimised page the two "delay" parts should be small; most time should be TTFB and download. For a text LCP element, there is no resource, so it is TTFB plus render delay (often waiting for a web font or CSS).

### Improving LCP

The fixes map directly onto the subparts:

- **Reduce TTFB**: cache HTML at a CDN, avoid redirect chains, stream the response (see the FCP & TTFB section below).
- **Remove load delay**: put the hero image in the initial HTML as a real `<img>`, not something JavaScript inserts; never put `loading="lazy"` on it; if it must be a CSS background, add `<link rel="preload" as="image">`.
- **Raise priority**: `fetchpriority="high"` on the LCP image tells the browser to fetch it before other images (images start at low priority until layout shows they are in the viewport).
- **Shrink the download**: responsive `srcset`, modern formats such as AVIF or WebP, compression.
- **Cut render delay**: reduce render-blocking CSS and scripts, avoid client-side rendering of the main content, keep the main thread free during load.

```html title="A hero image that is discovered early and fetched first"
<img src="/hero-800.avif"
     srcset="/hero-800.avif 800w, /hero-1600.avif 1600w"
     sizes="100vw" width="1600" height="900"
     fetchpriority="high" alt="Product photo">
```

> [!MISTAKE] Lazy-loading the hero image
> `loading="lazy"` delays a request until layout confirms the image is near the viewport. For the LCP image that guarantees a load delay. Lazy-load below-the-fold images only.

## Interaction to Next Paint (INP) {#b3-inp}

**Interaction to Next Paint (INP)** measures responsiveness: for the interactions a user makes during the whole visit, how long it takes from the input until the browser paints the next frame showing a response. The page's INP is (close to) its **worst** interaction latency. Good is 200 ms or less at p75; poor is above 500 ms. INP replaced First Input Delay (FID) as a Core Web Vital on 12 March 2024.

### Why FID was replaced

FID measured only the *first* interaction, and only its *input delay* — the time before the handler started. A page could have a good FID because the first click happened when the main thread was idle, even if its handlers then took 400 ms, or if later interactions were slow. INP fixes both gaps: it looks at all interactions and at the full latency until the user sees something change.

### What counts as an interaction

INP considers **clicks, taps (pointer down and up) and key presses**, including the events they produce. Hovering and scrolling are not interactions for INP. A single interaction can fire several events (`pointerdown`, `pointerup`, `click`); they are grouped by an `interactionId` and the longest duration in the group is used.

### The three phases

Every interaction's latency is the sum of three phases:

1. **Input delay** — from the input until event handlers start. Large when the main thread is busy with another task at the moment of input.
2. **Processing time** — the event handlers themselves, plus any synchronous work they trigger.
3. **Presentation delay** — from handlers finishing until the next frame is painted: style recalculation, layout, paint and compositing for the changes the handler made.

```js title="inp-phases.js"
// An interaction's latency has three parts; INP reports (roughly) the worst one.
const interactions = [
  { name: 'open menu', inputDelay: 12, processing: 40, presentation: 18 },
  { name: 'type in search', inputDelay: 90, processing: 160, presentation: 30 },
  { name: 'add to cart', inputDelay: 5, processing: 70, presentation: 25 },
];
for (const i of interactions) {
  i.latency = i.inputDelay + i.processing + i.presentation;
  console.log(i.name.padEnd(15), i.latency, 'ms');
}
const worst = Math.max(...interactions.map((i) => i.latency));
const rating = worst <= 200 ? 'good' : worst <= 500 ? 'needs improvement' : 'poor';
console.log(`INP ~ ${worst} ms (${rating})`);
```

```output
open menu       70 ms
type in search  280 ms
add to cart     100 ms
INP ~ 280 ms (needs improvement)
```

The breakdown tells you what to fix: the search interaction spends most of its time in processing (160 ms), so the handler is doing too much, while its 90 ms input delay says something else was already running when the key was pressed.

"Roughly the worst" has a precise meaning: for pages with many interactions, INP ignores the single highest latency for every 50 interactions, so one freak hiccup on a page where the user clicked 200 times does not define the score. With fewer than 50 interactions, INP is the worst one.

### Improving INP

- **Shorten input delay** by breaking up long tasks so input does not wait behind them — especially during load, when hydration and third-party scripts occupy the thread.
- **Shorten processing** by doing the minimum needed to show feedback, then yielding: update the UI first, defer analytics and non-visual work (`scheduler.yield()` where supported, or `setTimeout`). Debounce expensive work triggered by typing.
- **Shorten presentation delay** by keeping DOM updates small (large DOM trees make style and layout slow), avoiding layout thrashing, and using `content-visibility` for off-screen content.

These techniques are taught in [[b3-runtime-performance]]. INP is measured in the field; in the lab, Total Blocking Time and an interaction recorded in the Performance panel are the closest proxies.

```js title="observe-interactions.js (browser only, not run here)"
new PerformanceObserver((list) => {
  for (const e of list.getEntries()) {
    if (!e.interactionId) continue; // not part of a click/tap/key interaction
    const inputDelay = e.processingStart - e.startTime;
    const processing = e.processingEnd - e.processingStart;
    const presentation = e.startTime + e.duration - e.processingEnd;
    console.log(e.name, { inputDelay, processing, presentation, total: e.duration });
  }
}).observe({ type: 'event', durationThreshold: 16, buffered: true });
```

The `duration` of an event entry is rounded to the nearest 8 ms for security reasons, so the three computed phases are approximate.

## Cumulative Layout Shift (CLS) {#b3-cls}

**Cumulative Layout Shift (CLS)** measures visual stability: how much visible content moves unexpectedly during the life of the page. It is a unitless score. Good is 0.1 or less at p75; poor is above 0.25.

A **layout shift** happens when an element that was already visible changes its start position between two frames. Elements that are newly added, or that only change size without moving, do not shift by themselves — but anything they push does. Typical causes are images and iframes without reserved dimensions, adverts and embeds injected above existing content, banners inserted at the top, and web fonts that swap in with different metrics.

### Scoring a single shift

Each shift's score is the product of two fractions:

- **Impact fraction**: the share of the viewport covered by the union of the unstable elements' areas before and after the move.
- **Distance fraction**: the greatest distance any unstable element moved, divided by the viewport's larger dimension.

If an element covering 50% of the viewport moves down by a quarter of the viewport height, the union of its before and after positions covers 75% of the viewport: score = 0.75 × 0.25 ≈ 0.19. A banner that pushes a whole article down by a small amount can therefore score highly because the impact fraction is large.

### From shifts to CLS: session windows

Summing every shift over a long-lived page would punish pages for being open a long time. Since 2021 CLS uses **session windows**: shifts are grouped into a window while each one follows the previous by less than 1 second, and a window lasts at most 5 seconds. **CLS is the largest window total**, not the sum of all windows.

Shifts that happen within 500 ms of a user input are excluded (their entries have `hadRecentInput: true`), because content that moves in response to a click is expected. Animations using CSS `transform` do not cause layout shifts, because they do not change layout positions.

```js title="cls-windows.js"
// CLS = the largest "session window" sum: shifts < 1 s apart, window <= 5 s long.
function cls(shifts) {
  let best = 0, current = 0, first = 0, last = 0;
  for (const s of shifts) {
    if (s.hadRecentInput) continue; // shifts right after input are expected
    const sameWindow = current > 0 && s.t - last < 1000 && s.t - first < 5000;
    if (sameWindow) {
      current += s.value;
    } else {
      current = s.value;
      first = s.t;
    }
    last = s.t;
    best = Math.max(best, current);
  }
  return best;
}

const shifts = [
  { t: 300, value: 0.05 },
  { t: 900, value: 0.04 },
  { t: 1500, value: 0.03, hadRecentInput: true },
  { t: 4000, value: 0.06 },
  { t: 4600, value: 0.02 },
];
console.log(cls(shifts).toFixed(2));
```

```output
0.09
```

Walk through it: the shifts at 300 ms and 900 ms are 600 ms apart, so they share a window worth 0.09. The 1,500 ms shift followed a click and is skipped. The shift at 4,000 ms is more than a second after the last counted one, so it starts a new window worth 0.06 + 0.02 = 0.08. The larger window wins: CLS is 0.09, inside the good range.

### Preventing layout shifts

- Give every image, video and iframe **dimensions**: `width` and `height` attributes (browsers derive `aspect-ratio` from them) or a CSS `aspect-ratio`.
- **Reserve space** for adverts, embeds and late-loading components with a `min-height` placeholder.
- Insert dynamic content **below** the user's reading position, or in response to input.
- Reduce font-swap shifts with `font-display: optional`, preloading key fonts, or fallback fonts adjusted with `size-adjust` (see [[b3-font-loading-render]]).
- Animate with `transform` instead of `top`, `left`, `width` or `height`.
- Keep pages eligible for the back/forward cache, so returning users see the page restored without re-layout.

```css title="Reserve space before the content arrives"
.ad-slot { min-height: 250px; }
img, video { max-width: 100%; height: auto; } /* keeps the attribute aspect ratio */
```

## FCP & TTFB {#b3-fcp-ttfb}

**First Contentful Paint (FCP)** and **Time to First Byte (TTFB)** are the two earliest milestones in a page load. They are not Core Web Vitals, but they are the first things to check when LCP is slow, because they tell you whether the problem is the server or the rendering.

### Time to First Byte

**TTFB** is the time from the start of the navigation until the first byte of the HTML response arrives. It includes everything before the server's answer reaches the browser: redirects, service worker startup, DNS lookup, TCP connection, TLS handshake, sending the request, and the server's processing time. Good is 0.8 s or less; poor is above 1.8 s.

In the [[b3-performance-api|Navigation Timing]] entry it is `responseStart` (relative to a start time of 0):

```js title="ttfb.js (browser only, not run here)"
const [nav] = performance.getEntriesByType('navigation');
console.log('TTFB', nav.responseStart, 'ms');
console.log('of which DNS', nav.domainLookupEnd - nav.domainLookupStart);
console.log('of which server wait', nav.responseStart - nav.requestStart);
```

A large `responseStart - requestStart` means the server is slow to produce HTML (database queries, uncached rendering). Large DNS or connection times point at the network path; a CDN close to the user reduces those. Redirects add a full round trip each — linking to `http://` that redirects to `https://www.` costs two. Fixes include caching rendered HTML at the edge, streaming the `<head>` before the body is ready, and the `103 Early Hints` status, which lets the server tell the browser which resources to preload while it is still computing the page.

TTFB sets a floor for every later metric: if HTML arrives at 1.5 s, LCP cannot be under 1.5 s.

### First Contentful Paint

**FCP** is the time until the browser first renders any content from the DOM: text, an image (including a background image), an SVG, or a non-white `<canvas>`. Good is 1.8 s or less; poor is above 3 s. It answers "is anything happening?" and is reported as a `paint` entry named `first-contentful-paint`.

The gap between TTFB and FCP is mostly **render-blocking work**: the browser will not paint until it has the CSS in the `<head>` and has run synchronous scripts that precede the content (see [[b3-stylesheet-loading]] and [[b3-script-loading]]). Web fonts can also delay text painting for up to about 3 seconds under `font-display: block`.

### Reading them together

| Observation | Likely cause |
|---|---|
| TTFB high | server, redirects, network distance |
| TTFB good, FCP high | render-blocking CSS or scripts, fonts |
| FCP good, LCP much later | main image discovered late, large image, client-side rendering |
| LCP good, INP poor | heavy JavaScript or handlers after load |

Single-page applications that render everything in JavaScript often show a good TTFB (the HTML is a small shell) with a poor FCP and LCP, because nothing appears until the bundle downloads and runs.

## In real systems

Teams collect vitals with the `web-vitals` library, which handles the edge cases above (buffered entries, back/forward cache restores, reporting on `visibilitychange`), and send each value with **attribution** — which element was the LCP, which interaction was slowest, which element shifted — to their analytics. Google Search Console and PageSpeed Insights show CrUX field data per URL and origin. Lighthouse in CI guards lab proxies (LCP, TBT, CLS) on every change.

## Trade-offs and alternatives

The vitals are deliberately few, so they miss things: a page can pass all three while its search results take five seconds to arrive after a click on a client-side route. Single-page app soft navigations are not separate page loads for LCP, which is why Chrome has been experimenting with soft-navigation measurement. For product-specific moments ("search results visible") teams add custom metrics with [[b3-performance-api|User Timing]]. Treat the vitals as a baseline, not the full picture.

## Common mistakes

- **Comparing lab LCP to field LCP directly.** The lab has one device and no cache; the field has every device and real cache states. Use the lab to diagnose, the field to judge.
- **Expecting FID-era behaviour from INP.** A quiet first click no longer saves you; every interaction counts, including those long after load.
- **Thinking CLS only happens during load.** Infinite feeds and late banners shift content minutes later.
- **Measuring with `onload` and `setTimeout`.** Hand-rolled measurements miss buffered entries and bfcache restores; use `PerformanceObserver` with `buffered: true` or the `web-vitals` library.

## Interview perspective

Expect "What are Core Web Vitals and how would you improve each?". Give the three metrics with thresholds and p75, then one causal fix for each: LCP — discover and prioritise the hero image early; INP — break up long tasks and yield after visual feedback; CLS — reserve space for media and injected content. Follow-ups often probe precision: "Why did INP replace FID?" (all interactions, full latency to paint), "Does CLS keep growing forever?" (no — largest session window), "What are the LCP subparts?".

```quiz
Q: A page's LCP image starts downloading 1.6 s after TTFB because a JavaScript carousel inserts it. What is the most direct fix?
- [ ] Convert the image to AVIF
- [x] Put the first image in the server HTML as an `<img>` with `fetchpriority="high"`
- [ ] Add `loading="lazy"` to the image
> The problem is resource load delay: the browser cannot request an image it has not discovered. Serving it in the HTML lets the preload scanner find it immediately. A smaller format helps load duration, not discovery, and lazy-loading would delay it further.
```

```quiz
Q: A user clicks a button. Input delay is 20 ms, handlers take 30 ms, and style, layout and paint after the handler take 260 ms. Where should you focus?
- [ ] Input delay, because long tasks are always the cause
- [ ] Processing time, because handlers are JavaScript
- [x] Presentation delay, probably a large DOM update or forced layout
> The latency is 310 ms and 260 ms of it happens after the handlers finish, while the browser renders their changes. Reducing the size of the DOM change or the layout work it triggers is the lever.
```

```quiz
Q: Two session windows contain shifts totalling 0.07 and 0.12, plus a 0.2 shift that happened 200 ms after a key press. What is CLS?
- [ ] 0.39
- [ ] 0.19
- [x] 0.12
> CLS is the largest window, not the sum of windows, and shifts within 500 ms of user input are excluded. So the answer is max(0.07, 0.12) = 0.12.
```

## Practice

1. Take a page you know and write down its probable LCP element on mobile and on desktop; explain why they might differ.
2. An element covering 30% of the viewport moves down by 10% of the viewport height, and the union of its old and new positions covers 40%. Compute the shift score.
3. A search box filters a 5,000-row table on every keystroke and INP is 450 ms. Propose two changes and say which INP phase each reduces.
4. TTFB is 1.9 s on mobile only. List three causes you would check in the navigation entry.

## Quick revision {#quick-revision}

- Core Web Vitals (since March 2024): LCP ≤ 2.5 s, INP ≤ 200 ms, CLS ≤ 0.1 — good at p75; poor above 4 s, 500 ms, 0.25.
- LCP: largest visible image/text block; last candidate before first input; subparts TTFB → load delay → load duration → render delay.
- LCP fixes: image in HTML, `fetchpriority="high"`, never lazy-load it, smaller formats, less render-blocking work.
- INP: clicks, taps, keys over whole visit; latency = input delay + processing + presentation; worst (ignore one per 50).
- INP replaced FID: FID measured only the first input's delay.
- CLS: shift score = impact fraction × distance fraction; largest session window (gaps < 1 s, ≤ 5 s); excludes shifts within 500 ms of input.
- CLS fixes: dimensions on media, reserved space, `transform` animations, font fallbacks.
- TTFB ≤ 0.8 s: redirects, DNS, connect, TLS, server time. FCP ≤ 1.8 s: first text/image; gap after TTFB is render-blocking work.

## Key takeaways {#key-takeaways}

- Each Core Web Vital maps to one user-visible moment: main content shown, response to input, content staying put.
- Judge by the 75th percentile of field data, separately for mobile and desktop.
- Break LCP into subparts and fix the largest; most slow LCPs are late discovery or render delay, not bandwidth.
- INP covers every interaction for the whole visit; make handlers show feedback fast and yield.
- CLS is the worst burst of unexpected movement; reserve space for anything that arrives late.
- TTFB and FCP tell you whether the delay is the server or the rendering.
