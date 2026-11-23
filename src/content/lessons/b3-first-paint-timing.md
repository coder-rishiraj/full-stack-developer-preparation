---
summary: First Paint and First Contentful Paint mark the moments a user first sees something change and first sees real content. You will learn exactly what each metric measures, how the browser reports them, what delays them, and how to measure and improve them in the lab and in the field.
difficulty: intermediate
minutes: 40
objectives:
  - Define First Paint and First Contentful Paint and explain what does and does not count as contentful
  - Read paint timings with PerformanceObserver and explain the buffered flag
  - Break FCP into its parts (server time, resource loading, rendering) and identify the slow part
  - Apply fixes for slow FCP — less render-blocking work, faster server response, font strategy
  - Interpret FCP thresholds and percentiles correctly in field data
---

## Introduction

When a user clicks a link, the most anxious period is the white screen before anything appears. During it, they cannot tell whether the site is working at all. Two browser metrics time that period:

- **First Paint (FP)** — the time at which the browser first renders *anything* that differs from the previous screen, such as a background colour.
- **First Contentful Paint (FCP)** — the time at which the browser first renders *content*: text, an image, a non-white canvas or an SVG.

Both are measured from the start of navigation. FCP is the one teams track, because a coloured background tells the user little, while the first heading or logo tells them the page is arriving. FCP is not one of the three Core Web Vitals, but it is a standard diagnostic metric alongside them, reported by Lighthouse, PageSpeed Insights and the Chrome User Experience Report, and it bounds [[b3-lcp|Largest Contentful Paint]] from below: the largest element cannot appear before the first one.

Everything earlier in this module — [[b3-html-parsing|parsing]], [[b3-script-loading|script loading]], [[b3-stylesheet-loading|stylesheet loading]], [[b3-resource-priority|resource priority]] — shows up in this one number.

## Before you start

- **The critical rendering path** — what has to happen before pixels appear. See [[b3-critical-rendering-path]].
- **Render-blocking CSS** — why first paint waits for stylesheets. See [[b3-render-blocking-css]].
- **The Performance API** — `performance.now()` and performance entries. See [[b3-performance-api]] and [[b3-performance-observer]].

## The intuition

Think of a theatre curtain rising. **First Paint** is the moment the curtain moves and you see stage lights — something is happening. **First Contentful Paint** is the moment the first actor walks on — there is something to watch. Largest Contentful Paint, later, is the moment the main character appears. Each is a point in time, not a duration of quality; a page can have a fast FCP and still feel slow if the important content appears much later.

## What counts as contentful

FCP fires on the first frame that paints at least one of:

- **Text**, including text in a web font — but only once it is actually visible. Text hidden while a font loads (the "flash of invisible text") does not count until it renders.
- **Images**, including CSS background images, and `<video>` poster images.
- **Non-white `<canvas>`** content.
- **`<svg>`** content.

These do not count: background colours, borders and white canvases. A page whose first frame is only a branded background colour gets an FP at that frame but no FCP until text or an image appears. In many pages FP and FCP are the same frame.

## Measuring in the browser

The browser records paints as `PerformancePaintTiming` entries of type `"paint"`, named `"first-paint"` and `"first-contentful-paint"`. Their `startTime` is milliseconds since navigation start.

```js title="observe-paint.js"
const observer = new PerformanceObserver((list) => {
  for (const entry of list.getEntries()) {
    console.log(entry.name, Math.round(entry.startTime), 'ms');
  }
});
// buffered: true also delivers entries recorded before this code ran.
observer.observe({ type: 'paint', buffered: true });
```

That code needs a real page load. In Chromium it logs two lines like `first-paint 412 ms` and `first-contentful-paint 412 ms` (numbers depend on the page and network). Browser support differs: Chromium reports both entries, Firefox and Safari support paint timing too (Firefox 84+, Safari 14.1+), but not every engine reports `first-paint`. Code should rely on `first-contentful-paint` and not assume `first-paint` exists.

Three details matter in practice:

- **`buffered: true` is essential.** Your analytics script usually loads after the first paint. Without the flag, the observer only sees future entries and would record nothing.
- **Background tabs distort the number.** If a page loads in a background tab, it may not paint until the user switches to it, inflating FCP. Measurement libraries ignore FCP when the page was hidden before the paint (`document.visibilityState`).
- **One FCP per page load.** It is not reported again for client-side route changes in a single-page app, and a page restored from the back/forward cache does not produce new paint entries (libraries such as `web-vitals` report a separate value for bfcache restores, measured from the `pageshow` event).

For production, Google's `web-vitals` library wraps these rules: `onFCP((metric) => sendToAnalytics(metric))`.

Older code may use `performance.getEntriesByType('paint')`, which returns already recorded entries but misses a paint that happens later, so the observer is preferred.

## What makes FCP slow

FCP is the sum of everything on the critical path. Splitting it into parts tells you where to look:

```mermaid title="The parts of First Contentful Paint"
flowchart LR
  A["Navigation start"] --> B["Redirects, DNS, TCP, TLS"]
  B --> C["Server think time: TTFB"]
  C --> D["Download and parse HTML head"]
  D --> E["Render-blocking CSS and scripts"]
  E --> F["Style, layout, paint"]
  F --> G["FCP"]
```

1. **Time to First Byte (TTFB).** Redirects, connection setup and the server generating HTML. If TTFB is 1.5 s, FCP cannot be under 1.5 s. See [[b3-fcp-ttfb]].
2. **Render-blocking resources.** Stylesheets in `<head>` and parser-blocking scripts before the content. Each adds at least a round trip.
3. **Late discovery.** `@import` chains, CSS from a third-party origin that needs a new connection, a font required for the first text.
4. **Main-thread work before rendering.** A large synchronous script in `<head>` executes before the parser reaches the content.
5. **Client-side rendering.** If the HTML is an empty `<div id="root">`, FCP waits for the JavaScript bundle to download, parse, execute and render. Server-side rendering usually improves FCP dramatically for this reason.
6. **Web fonts.** With `font-display: block` (and the default in most browsers for up to about 3 seconds), text is invisible while the font loads, so it does not count as contentful. `font-display: swap` or `optional` makes text paint immediately in a fallback font. See [[b3-font-display]].

### A worked comparison

Consider the same article page under two setups, on a connection with a 150 ms round trip:

| Step | Setup A (classic) | Setup B (optimised) |
|---|---|---|
| TTFB | 600 ms (no cache) | 200 ms (CDN cache hit) |
| Head resources | `app.css` with `@import` of `fonts.css` on another origin (2 round trips + new connection) | Critical CSS inlined; full CSS loaded non-blocking |
| Blocking script | `jquery.js` in `<head>` | `defer` |
| Font | `font-display: block` | `font-display: swap` |
| Approximate FCP | 600 + ~450 (imports and connection) + ~150 (script) + font wait | 200 + time to parse and paint |

The arithmetic is rough, but the lesson is real: most FCP wins come from removing whole round trips, not from shaving bytes.

## Lab and field measurement

**Lab tools** (Lighthouse, the DevTools Performance panel, WebPageTest) load the page in a controlled environment, usually with simulated slow network and CPU. They are repeatable and good for diagnosing, but they represent one device and one network.

**Field data** (Real User Monitoring through `web-vitals`, or the Chrome User Experience Report) measures real visits. It varies widely, so it is summarised with a **percentile**. The guidance from web.dev is to judge a page at the **75th percentile** of visits, with these thresholds for FCP: **good** at 1.8 seconds or less, **needs improvement** up to 3.0 seconds, **poor** above 3.0 seconds.

The program below rates a set of field samples the same way:

```js title="rate-fcp.js"
// Thresholds published for First Contentful Paint (milliseconds).
const GOOD = 1800;
const POOR = 3000;

function rate(fcp) {
  if (fcp <= GOOD) return 'good';
  if (fcp <= POOR) return 'needs improvement';
  return 'poor';
}

// Field data is judged at the 75th percentile of page loads.
function p75(values) {
  const sorted = [...values].sort((a, b) => a - b);
  const index = Math.ceil(0.75 * sorted.length) - 1;
  return sorted[index];
}

const samples = [900, 1200, 1500, 1650, 2100, 2400, 3900, 1100];
const value = p75(samples);
console.log('p75 FCP:', value, 'ms ->', rate(value));
console.log('fastest visit:', rate(Math.min(...samples)));
console.log('slowest visit:', rate(Math.max(...samples)));
```

```output
p75 FCP: 2100 ms -> needs improvement
fastest visit: good
slowest visit: poor
```

Six of the eight visits were good, yet the page as a whole needs improvement, because the 75th-percentile visit took 2.1 seconds. Using the 75th percentile (rather than the average or median) means the rating reflects the experience of most users, including those on slower devices, without being dominated by a few extreme outliers. The median here would be 1.5–1.65 s and would hide the problem. Real tools compute percentiles over thousands of samples, with slightly different interpolation, but the idea is the same.

## How the browser decides a frame is "the first paint"

Rendering happens in frames. The main thread runs style, layout and paint to produce a display list, the compositor turns it into pixels, and the frame is presented on screen. The paint timing specification ties the timestamp to the rendering update in which the paint happened. Engines pick slightly different moments in that pipeline (for example, when painting finishes or when the frame is presented to the display). Differences of a frame or two between browsers are therefore normal; compare FCP within one browser, not across them. See [[b3-render-steps]] for the frame pipeline.

## In real systems

Teams track FCP alongside LCP in Real User Monitoring dashboards, segmented by device class and country, because a site that is fast on office broadband may be slow on mid-range phones. Typical improvements in order of impact: caching HTML at the edge (lower TTFB), removing redirects, inlining critical CSS, deferring scripts, preconnecting to required origins, server-side rendering for client-rendered apps, and switching fonts to `swap`. A skeleton screen or app shell can make FCP fast, but if it only shows grey boxes the user still waits — which is why LCP was introduced as the headline loading metric.

## Trade-offs and alternatives

Optimising FCP alone can be misleading: painting a spinner early improves FCP without helping the user. Pair it with LCP (main content), Cumulative Layout Shift ([[b3-cls]], stability) and Interaction to Next Paint ([[b3-inp]], responsiveness). Inlining critical CSS improves FCP but increases HTML size and loses separate caching; `font-display: swap` improves FCP but can cause a visible font change and layout shift.

## Common mistakes

> [!MISTAKE] Observing paint without buffered: true
> The paint usually happens before your analytics code runs, so the observer reports nothing. Always pass `buffered: true`.

- **Comparing lab FCP with field FCP.** They measure different conditions; use lab for diagnosis, field for truth.
- **Averaging FCP.** Averages hide slow users; use the 75th percentile.
- **Counting background-tab loads.** Discard samples where the page was hidden before first paint.
- **Assuming `first-paint` exists everywhere.** Not every engine reports it; use FCP.
- **Treating a fast FCP as a fast page.** Check LCP to see when the main content arrives.

## Interview perspective

**"What is the difference between FP and FCP?"** FP is any visual change, such as a background colour; FCP is the first text, image, SVG or non-white canvas. Teams track FCP because it means the user sees content.

**"FCP is 3.5 s. How do you investigate?"** Split it: check TTFB in the navigation timing entry, then the render-blocking resources in the Network waterfall, then main-thread work in the Performance panel, then fonts. Propose fixes per part.

**"Why the 75th percentile?"** It represents most users including slower ones while being robust to outliers.

## Practice

1. Add the paint observer to a test page, then add a 2-second delayed stylesheet in `<head>` and observe FCP move. Explain why.
2. In the rating program, change one sample so that the page becomes "good" at the 75th percentile with the fewest changes.
3. List three changes that improve FCP without affecting LCP, and one that improves both.

```quiz
Q: A page's first frame shows only a dark background colour; text appears 400 ms later. What are FP and FCP?
- [ ] Both at the first frame
- [x] FP at the first frame, FCP when the text appears
- [ ] FCP at the first frame, FP when the text appears
- [ ] Neither is recorded until the largest element paints
> A background colour is a paint but not content. FCP needs text, an image, SVG or non-white canvas. The last option describes LCP.
```

```quiz
Q: Why does `observer.observe({ type: 'paint', buffered: true })` need `buffered: true`?
- [ ] It improves the accuracy of the timestamps
- [x] The first paint usually happened before the observer was created, and buffered delivers past entries
- [ ] Without it the browser does not record paint entries
- [ ] It makes the observer fire on every frame
> Paint entries are recorded regardless, but an observer only receives entries after it starts unless buffered is set. Analytics code typically loads after FCP.
```

```quiz
Q: Which change is most likely to improve FCP on a server-rendered page with a 1.6 s TTFB?
- [ ] Compressing images further
- [ ] Adding fetchpriority="high" to the footer logo
- [x] Caching the HTML at a CDN edge to cut server response time
- [ ] Lazy-loading the hero image
> FCP cannot be earlier than TTFB, so a 1.6 s TTFB dominates. Image compression helps later paints, and lazy-loading the hero image makes LCP worse.
```

## Quick revision {#quick-revision}

- FP: first frame that differs visually. FCP: first frame with text, image (incl. CSS background), SVG or non-white canvas.
- Invisible text during font loading does not count; background colours and white canvases do not count.
- Measure: `PerformanceObserver` with `type: 'paint', buffered: true`; entries `first-paint` and `first-contentful-paint`; rely on FCP; `first-paint` is not reported everywhere.
- Ignore loads hidden before paint; FCP is once per page load (bfcache restores measured separately).
- FCP = TTFB + render-blocking resources + main-thread work + render; fonts and client-side rendering add more.
- Thresholds at p75: good ≤ 1.8 s, poor > 3.0 s. Not a Core Web Vital, but diagnostic and a lower bound for LCP.
- Fixes: edge-cache HTML, remove redirects, inline critical CSS, defer scripts, preconnect, SSR, `font-display: swap`.

## Key takeaways {#key-takeaways}

- FCP marks when the user first sees real content and is limited by everything on the critical rendering path.
- Measure it with a buffered PerformanceObserver in the field and diagnose it with lab tools.
- Break slow FCP into server time, blocking resources, main-thread work and fonts, then fix the largest part.
- Judge at the 75th percentile and always look at LCP too, since early paint is not the same as useful content.
