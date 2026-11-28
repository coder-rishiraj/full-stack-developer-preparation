---
summary: The browser offers four main observer APIs — Intersection, Resize, Mutation and Performance — that replace polling and scroll or resize handlers with efficient, batched callbacks. You will learn what each one watches, when its callback runs, and how to pick the right one for lazy loading, responsive components, DOM change tracking and performance monitoring.
difficulty: intermediate
minutes: 35
objectives:
  - Explain the shared observer pattern (create, observe, callback with batched entries, disconnect)
  - Choose between IntersectionObserver, ResizeObserver, MutationObserver and PerformanceObserver for a given requirement
  - Explain when each observer's callback runs relative to the event loop and rendering
  - Implement lazy loading, infinite scroll and element-size-driven layout without scroll or resize handlers
  - Debug observer pitfalls such as ResizeObserver loops, missing disconnects and observing too broadly
---

## Introduction

Many UI features need to react when *something about the page changes*: an image scrolls into view, a card becomes narrower, a third-party widget inserts nodes, or the browser records a slow interaction. The old way was to listen to `scroll` and `resize` events or to poll with `setInterval`, and then measure with `getBoundingClientRect()`. That approach runs on the main thread far more often than needed, forces layout work on every call, and misses changes that have no event at all — an element can change size because its *content* changed, with no window resize.

**Observer APIs** flip this around. You tell the browser what you care about, and it calls you, in batches, only when that thing changes, at a point in the frame where the information is cheap to provide. There are four you need to know:

- **`IntersectionObserver`** — is an element visible within a viewport or container, and how much of it?
- **`ResizeObserver`** — what size is an element's box now?
- **`MutationObserver`** — which nodes, attributes or text in the DOM changed?
- **`PerformanceObserver`** — which performance entries (paints, layout shifts, long tasks, interactions) has the browser recorded?

The interview question "when would you use each observer?" tests whether you understand what each one measures and its timing, not whether you remember the constructor syntax.

## Before you start

- **The browser event loop and rendering steps** — tasks, microtasks, and where style, layout and paint happen. See [[b3-browser-event-loop]] and [[b3-event-loop-rendering-sync]].
- **The DOM** — nodes, attributes and the difference between an element and its children.
- Each observer has a detailed lesson: [[b3-intersection-observer]], [[b3-resize-observer]], [[b3-mutation-observer]] and [[b3-performance-observer]].

## The intuition

Polling is a security guard who walks every corridor every second to see whether a door is open. Observers are door sensors: each door reports when it opens, and the reports are collected and delivered in one bundle. The four observers are four kinds of sensor — a visibility sensor, a tape measure, a tamper alarm on the DOM, and a stopwatch log. You choose by asking *what physical fact you need to know*.

The analogy has one limit: sensors do not report every intermediate state. Observers batch and coalesce changes, so you get the state at delivery time, not every step in between.

## The shared pattern

All four follow the same shape:

```js title="observer-pattern.js"
const observer = new IntersectionObserver((entries, obs) => {
  for (const entry of entries) {
    // one entry per observed target (or recorded event) that changed
  }
}, { /* options */ });

observer.observe(target);    // start watching (call again for more targets)
observer.unobserve(target);  // stop watching one target
observer.disconnect();       // stop everything; do this on teardown
```

This and the following blocks need a real page, so they are not run here. The callback receives an **array of entries**, because the browser batches all changes since the last delivery. One observer can watch many targets, which is much cheaper than one observer per element. And observers keep working until you disconnect them, so components must disconnect on unmount (in React, in the effect's cleanup).

## IntersectionObserver: visibility

`IntersectionObserver` reports when a target's intersection with a **root** (the viewport by default, or a scroll container) crosses one of the **thresholds** you set. Each entry has `isIntersecting`, `intersectionRatio` (0 to 1), and the relevant rectangles.

Options:

- `root` — the scrolling ancestor to measure against; `null` means the viewport.
- `rootMargin` — grow or shrink the root box, using CSS margin syntax. `'200px 0px'` reports elements 200 px *before* they enter the viewport, which is how you start loading early.
- `threshold` — a number or array of ratios at which to fire, such as `[0, 0.5, 1]`.

```js title="lazy-images.js"
const io = new IntersectionObserver((entries, obs) => {
  for (const entry of entries) {
    if (!entry.isIntersecting) continue;
    const img = entry.target;
    img.src = img.dataset.src;   // start the download
    obs.unobserve(img);          // one-shot: never needed again
  }
}, { rootMargin: '200px 0px' });

document.querySelectorAll('img[data-src]').forEach((img) => io.observe(img));
```

The callback runs only when an image crosses the 200 px band, not on every scroll event. Intersection is computed by the browser as part of the rendering update, and callbacks are delivered later as a task, so they never block scrolling. The trade-off is that delivery is **asynchronous**: do not use it for pixel-perfect scroll-linked effects such as parallax (use CSS scroll-driven animations or `position: sticky` there).

Typical uses: lazy-loading images and components (for plain images, `loading="lazy"` does this natively), infinite scroll via a sentinel element at the end of a list, pausing videos or animations that scroll out of view, "seen" analytics (for example 50% visible for one second), and highlighting the current section in a table of contents.

## ResizeObserver: element size

`ResizeObserver` reports when an element's box size changes, for *any* reason: window resize, a sibling growing, text wrapping differently, a font loading, a sidebar collapsing. Window `resize` events cannot see most of those. Each entry has `contentRect` and the more precise `contentBoxSize`, `borderBoxSize` and `devicePixelContentBoxSize` arrays.

```js title="responsive-chart.js"
const ro = new ResizeObserver((entries) => {
  for (const entry of entries) {
    const { inlineSize: width } = entry.contentBoxSize[0];
    chart.resize(Math.round(width)); // redraw a canvas chart for its new width
  }
});
ro.observe(document.querySelector('#chart-container'));
```

**Timing.** ResizeObserver callbacks run during the rendering steps, *after layout and before paint*. That is what makes them useful: you can read the new size and adjust (for example, redraw a canvas) and the user sees the corrected result in the same frame, with no flicker.

**The loop rule.** If your callback changes the size of an observed element, the browser must lay out again and re-check. To prevent infinite loops, it only re-delivers for elements deeper in the tree than those it already processed in that frame; the rest are deferred to the next frame and the browser reports the error "ResizeObserver loop completed with undelivered notifications" (Chromium used to say "ResizeObserver loop limit exceeded"). It is often harmless, but it signals that your callback changes the thing it measures. Avoid setting the observed element's own size from the callback.

For purely visual responsiveness, prefer **CSS container queries** (`@container`), which need no JavaScript. Use `ResizeObserver` when code must know the size: canvas and charts, virtualised lists, text truncation logic, or choosing a different component.

## MutationObserver: DOM changes

`MutationObserver` reports changes to the DOM tree: child nodes added or removed, attributes changed, text changed. You must say what to watch, because watching everything is expensive. See [[b3-mo-observe-options]].

```js title="watch-widget.js"
const mo = new MutationObserver((records) => {
  for (const r of records) {
    if (r.type === 'childList') {
      r.addedNodes.forEach((n) => {
        if (n.nodeType === Node.ELEMENT_NODE && n.matches('.chat-message')) {
          announce(n.textContent); // e.g. update a screen-reader live region
        }
      });
    }
  }
});
mo.observe(document.querySelector('#third-party-chat'), {
  childList: true,   // direct children added or removed
  subtree: true,     // ...anywhere below the target
});
```

**Timing.** Mutation records are queued as changes happen and the callback is delivered as a **microtask**. Several synchronous DOM changes in one task produce one callback with several records, delivered right after the current script finishes and before rendering. That makes MutationObserver fast and precise, but a heavy callback still runs on the main thread before the next paint, and mutating the DOM inside the callback can trigger itself again.

Use it when you do not own the code that changes the DOM: integrating third-party widgets, browser extensions, editors built on `contenteditable`, polyfills, or test utilities that wait for elements to appear. In code you control, prefer calling your own function where the change is made; in React, the state change *is* the event.

## PerformanceObserver: what the browser measured

`PerformanceObserver` delivers **performance entries** — timing records the browser creates — as they are recorded. It is how Real User Monitoring (RUM) libraries collect metrics from real users.

```js title="observe-lcp.js"
const po = new PerformanceObserver((list) => {
  for (const entry of list.getEntries()) {
    console.log('LCP candidate', Math.round(entry.startTime), entry.element);
  }
});
// buffered: true also delivers entries recorded before this code ran
po.observe({ type: 'largest-contentful-paint', buffered: true });
```

Useful entry types include `largest-contentful-paint`, `layout-shift` (for Cumulative Layout Shift), `event` (interaction timing, the basis of Interaction to Next Paint), `longtask` and `long-animation-frame` (main-thread blocking), `resource` and `navigation` (network timing), and `paint`. Support differs by browser: several of these are Chromium-only or newer elsewhere, so check `PerformanceObserver.supportedEntryTypes` before observing. The `web-vitals` library wraps these details correctly; see [[b3-po-web-vitals-observe]] and [[b3-interview-core-web-vitals]].

`buffered: true` matters because analytics scripts usually load late; without it you would miss the first paint and early layout shifts. Callbacks are delivered asynchronously, at low priority, so observing performance does not itself hurt performance much.

## Choosing the right observer

| Requirement | Observer | Why not something else |
|---|---|---|
| Load images or components near the viewport | Intersection | Scroll handlers run constantly and force layout reads |
| Infinite scroll | Intersection on a sentinel | Same; also works inside scroll containers |
| Track ad or impression visibility | Intersection with thresholds | Gives ratio without measuring yourself |
| Redraw a canvas when its container changes | Resize | `window.resize` misses container-only changes |
| Pure visual change by width | CSS container queries | No JavaScript needed |
| React to nodes inserted by code you do not own | Mutation | No events exist for this |
| Wait for an element in a test | Mutation (often via a library) | Polling is slower and flakier |
| Measure LCP, CLS, INP, long tasks for real users | Performance | Only the browser knows these timings |

```mermaid title="Where each observer's callback is delivered"
flowchart LR
  A["Script task runs, changes DOM"] --> B["Microtasks: MutationObserver callbacks"]
  B --> C["Rendering: style and layout"]
  C --> D["ResizeObserver callbacks, then layout again if needed"]
  D --> E["Paint"]
  C --> F["Intersections computed"]
  F --> G["Later task: IntersectionObserver callbacks"]
  E --> H["Later, low priority: PerformanceObserver callbacks"]
```

The diagram simplifies the HTML specification's "update the rendering" steps, but the ordering is the part to remember: Mutation is a microtask after the change; Resize runs inside rendering before paint; Intersection and Performance are delivered later, asynchronously.

## In real systems

Production code tends to share observers. A React hook such as `useInView` keeps one `IntersectionObserver` per options object and maps targets to callbacks, because thousands of observers cost more than one with thousands of targets. Virtualised lists use `ResizeObserver` to measure rows of unknown height. Design systems use `ResizeObserver` for components such as tabs that collapse into a "More" menu. Monitoring tools (Sentry, Datadog RUM, the `web-vitals` library) are built on `PerformanceObserver`. Test libraries such as Testing Library's `waitFor` and `findBy*` queries use `MutationObserver` to re-check when the DOM changes, with a timer as fallback.

## Common mistakes

- **Never disconnecting.** Observers keep their targets and callbacks alive. Disconnect in cleanup, or `unobserve` one-shot targets.
- **One observer per element.** Create one and `observe` many targets.
- **Changing the observed size inside a ResizeObserver callback.** Causes the loop error and layout thrash. Change something else, or defer to the next frame.
- **`MutationObserver` on `document` with `subtree`, `attributes` and `characterData`.** Every change in the app now runs your code. Observe the narrowest target and options.
- **Expecting IntersectionObserver to be synchronous.** It reports after the fact; use it for loading and visibility, not scroll-linked animation.
- **Missing early performance entries.** Observe with `buffered: true`.
- **Forgetting the initial callback.** `IntersectionObserver` and `ResizeObserver` deliver an initial entry for each newly observed target; code must handle "not intersecting" on the first call.

## Interview perspective

**"How would you implement infinite scroll?"** Put a sentinel element after the list, observe it with `IntersectionObserver` and a `rootMargin` so loading starts early, guard against concurrent loads, and unobserve when there is no more data. Mention why this beats a scroll handler.

**"How do you know when a component's width changes?"** `ResizeObserver` (or CSS container queries if no code needs the number), with an explanation of its before-paint timing and the loop error.

**"When would you use MutationObserver in a React app?"** Rarely — for DOM you do not control, such as third-party embeds or `contenteditable`.

**"How do you measure Core Web Vitals in production?"** `PerformanceObserver` with `buffered: true`, usually through the `web-vitals` library, sending results with `navigator.sendBeacon` on page hide.

> [!INTERVIEW] Lead with the fact being observed
> Visibility → Intersection. Box size → Resize. DOM structure → Mutation. Browser timing → Performance. Then add the timing detail: Mutation is a microtask, Resize is before paint, the other two are asynchronous.

## Practice

1. Implement a `useInView(ref, options)` React hook that disconnects on unmount and reports `true` once the element is at least 50% visible.
2. A tabs component must move overflowing tabs into a "More" menu. Which observer do you use, what do you observe, and how do you avoid the loop error?
3. Explain why an analytics script that starts a `PerformanceObserver` for `largest-contentful-paint` without `buffered: true` reports nothing on fast pages.

```quiz
Q: A card's width changes because a sidebar next to it collapses, while the window size stays the same. Which approach detects this?
- [ ] A `window` `resize` event listener
- [x] A ResizeObserver on the card (or a CSS container query for purely visual changes)
- [ ] A MutationObserver with `attributes: true`
- [ ] An IntersectionObserver with `threshold: 1`
> The window did not resize, so no `resize` event fires, and no attribute of the card changed. Only ResizeObserver tracks the element's box size, whatever caused it.
```

```quiz
Q: When is a MutationObserver callback delivered after a script appends three elements in one task?
- [ ] Immediately, once per append, inside each `appendChild` call
- [x] Once, as a microtask after the current script finishes, with three records
- [ ] At the next animation frame, after paint
- [ ] Only when the browser is idle
> Mutation records are queued and the callback runs as a microtask at the end of the current task, batching all changes before rendering.
```

```quiz
Q: Why does lazy loading with IntersectionObserver perform better than a scroll handler that calls getBoundingClientRect?
- [ ] IntersectionObserver runs on a separate CPU core for all callbacks
- [x] The browser computes intersections during rendering and calls you only when a threshold is crossed, instead of running your code and forcing layout on every scroll event
- [ ] getBoundingClientRect is deprecated
- [ ] Scroll events do not fire on mobile
> Scroll handlers fire very often and each layout read can force style and layout work. IntersectionObserver reuses the browser's own geometry and delivers batched entries only on threshold crossings.
```

## Quick revision {#quick-revision}

- Pattern: `new XObserver(cb, opts)` → `observe(target)` → batched entries → `unobserve` / `disconnect`.
- **Intersection**: visibility vs root; `root`, `rootMargin`, `threshold`; async delivery. Lazy load, infinite scroll, impressions.
- **Resize**: element box size for any cause; runs after layout, before paint; loop error if callback resizes observed element. Prefer container queries for CSS-only needs.
- **Mutation**: DOM child, attribute, text changes; microtask delivery; observe narrowly. For DOM you do not own.
- **Performance**: LCP, layout-shift, event, longtask, resource entries; `buffered: true`; check `supportedEntryTypes`.
- Always disconnect on teardown; share one observer across many targets.

## Key takeaways {#key-takeaways}

- Observers replace polling and frequent event handlers with batched callbacks delivered when the browser already has the answer.
- Pick the observer by the fact you need: visibility, size, DOM structure, or browser timing.
- Timing differs: Mutation is a microtask, Resize is inside rendering before paint, Intersection and Performance are asynchronous.
- Many targets on one observer, narrow options, and disconnecting on teardown keep observers cheap and leak-free.
- Prefer platform features such as `loading="lazy"` and container queries when no JavaScript needs the information.
