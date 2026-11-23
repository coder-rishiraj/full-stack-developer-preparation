---
summary: Reading sizes and positions from the DOM can force the browser to compute layout immediately, and doing that between writes is one of the most common causes of jank. You will learn when a layout read is cheap or expensive, how requestAnimationFrame fits into a read-then-write discipline, and which tools measure without forcing layout at all.
difficulty: intermediate
minutes: 35
objectives:
  - Explain what forced synchronous layout is and which DOM reads trigger it
  - Predict whether a measurement inside a rAF callback is cheap or forces layout
  - Restructure interleaved reads and writes into a measure phase followed by a mutate phase
  - Choose between rAF measurement, ResizeObserver and IntersectionObserver for a given need
---

## Introduction

Many interface features need to know the size or position of an element: a tooltip positioned next to its button, a masonry grid placing cards, an accordion animating to its content's height, a "sticky" sidebar that must know where the footer starts. JavaScript gets those numbers by reading layout properties such as `offsetWidth`, `clientHeight`, `scrollTop` or `getBoundingClientRect()`.

These reads look like ordinary property lookups, but they are not. The browser computes layout lazily: when you change a style, it marks layout as out of date and waits to recompute until the next frame. If you then *read* a layout value, the browser cannot answer from stale data, so it stops your JavaScript and computes layout right now. That is **forced synchronous layout** (also called a forced reflow). Done once, it is harmless. Done in a loop that alternates writes and reads, it becomes **layout thrashing**: dozens of full layout passes inside one frame.

This lesson is about measuring layout *at the right time*. `requestAnimationFrame` is part of the answer, but only if you understand exactly where its callback runs.

## Before you start

- **requestAnimationFrame and its timing** — the callback runs before style and layout of each frame. See [[b3-raf]], especially [[b3-raf-callback-timing]].
- **Layout and reflow** — what layout computes and what invalidates it. See [[b3-layout]], [[b3-reflow-repaint]] and [[b3-reflow-triggers]].
- **Layout thrashing** — the problem in detail. See [[b3-layout-thrashing]].

## The intuition

Imagine a librarian who keeps a printed catalogue of where every book sits. Rearranging shelves does not reprint the catalogue immediately; the librarian waits until the end of the day and reprints once. But if you ask "where is book 42?" right after moving books, the librarian must reprint the whole catalogue before answering. Ask after every single move and the catalogue is reprinted fifty times in an afternoon.

The cheap way to work is: look up everything you need first, write it down, then do all the moving. That ordering — **all reads, then all writes** — is the entire technique. rAF matters because it tells you *when* the catalogue is fresh and *when* the reprint is about to happen anyway.

## What makes a read expensive

A read is expensive only if layout is **dirty** — something has changed since the last layout — at the moment you read. The browser then performs style recalculation and layout synchronously before returning the value. Reads that can force this include, among others:

- `offsetTop`, `offsetLeft`, `offsetWidth`, `offsetHeight`, `offsetParent`
- `clientTop`, `clientLeft`, `clientWidth`, `clientHeight`
- `scrollTop`, `scrollLeft`, `scrollWidth`, `scrollHeight`, and calls such as `scrollIntoView()`
- `getBoundingClientRect()`, `getClientRects()`
- `getComputedStyle(el)` property reads that depend on layout (such as `width` when it is `auto`)
- `window.innerWidth`/`innerHeight` in some situations, and `focus()`

Writes that dirty layout include changing geometry-affecting styles (`width`, `top`, `font-size`, `display`), adding or removing elements, changing text, and toggling classes that do any of those. Changing only `transform` or `opacity` dirties style and compositing but usually not layout.

The cost depends on how much of the page the change affects, which can be a few elements or the whole document. Chrome DevTools' Performance panel marks forced layouts with a purple "Layout" block and a warning that names the line that caused it.

## Counting forced layouts

The program below is a model, not a browser: it imitates the "layout is dirty" flag so you can count how many forced layouts two orderings produce. Four boxes each need their width doubled.

```js title="layout-model.js"
// A model of the browser's "layout is dirty" flag, to count forced layouts.
let dirty = false;
let layouts = 0;
const boxes = Array.from({ length: 4 }, () => ({ width: 100, style: 100 }));

function read(box) {            // like offsetWidth: needs up-to-date layout
  if (dirty) { layouts++; dirty = false; }
  return box.width;
}
function write(box, w) {        // like style.width = ...: invalidates layout
  box.style = w;
  box.width = w;
  dirty = true;
}

// Interleaved: read, write, read, write ... (page starts dirty, as after an event)
dirty = true;
for (const b of boxes) write(b, read(b) * 2);
console.log('interleaved forced layouts:', layouts);

// Batched: all reads, then all writes (what a measure phase in rAF does)
layouts = 0; dirty = true;      // start from a dirty page, as after an event
const widths = boxes.map(read);
boxes.forEach((b, i) => write(b, widths[i] * 2));
console.log('batched forced layouts:', layouts);
```

```output
interleaved forced layouts: 4
batched forced layouts: 1
```

With interleaving, every read after a write pays for a full layout: the cost grows with the number of elements (four here, four hundred in a long list). Batched, one layout serves all reads, and the writes are left dirty for the browser to lay out once, in its normal rendering step. In a real page the batched version may force zero layouts if nothing was dirty when the reads began.

## Where rAF fits

Recall the order inside one rendering opportunity: input and scroll events, then **rAF callbacks**, then style and layout, then paint ([[b3-raf-callback-timing]]). Two facts follow.

**First, layout at the start of a rAF callback is only clean if nothing dirtied it since the last frame.** The previous frame's layout is still valid unless an event handler, timer, or earlier rAF callback in this frame changed the DOM. So "reading in rAF is free" is a myth; reading in rAF is free *when no one has written yet*. If a click handler toggled a class half a frame ago, your first read in rAF forces layout — once.

**Second, writes made in a rAF callback cost nothing extra.** They are absorbed by the style and layout pass that runs immediately afterwards, which would happen anyway.

That makes rAF the natural place for the **write** phase. For reads, there are two sound arrangements:

1. **Read in the event, write in rAF.** In a `scroll` or `resize` handler, layout from the previous frame is often still clean, so read what you need there, store it, and apply writes in a rAF callback. This is the scroll pattern from [[b3-raf-scroll-sync]].
2. **Read first, then write, inside one rAF callback.** At most one forced layout (if something was dirty), and then every write lands in the upcoming layout.

```js title="tooltips.js"
// Position every visible tooltip next to its anchor, once per frame.
function positionTooltips(pairs) {
  requestAnimationFrame(() => {
    // Measure phase: all reads, no writes.
    const rects = pairs.map(({ anchor }) => anchor.getBoundingClientRect());

    // Mutate phase: all writes, no reads.
    pairs.forEach(({ tip }, i) => {
      const r = rects[i];
      tip.style.transform = `translate(${r.left}px, ${r.bottom + 8}px)`;
    });
  });
}
```

This needs a page and was not run for this lesson. Every `getBoundingClientRect()` call shares one layout at most, and the `transform` writes do not dirty layout at all. If the second loop read `tip.offsetWidth` to centre the tooltip, every iteration after the first write would force layout again — the thrashing pattern, now hidden inside a rAF callback, where it is just as costly.

## Scaling the discipline: measure/mutate queues

Real applications have many independent components, each wanting to read and write. Ordering them by hand is impractical. Libraries such as **fastdom** keep two queues and flush them in a rAF callback: first every queued `measure` job, then every queued `mutate` job. Component code says *what* it needs to read and write; the scheduler guarantees the order:

```js title="measure-mutate.js"
const reads = [];
const writes = [];
let scheduled = false;

function flush() {
  scheduled = false;
  reads.splice(0).forEach((job) => job());   // all reads first
  writes.splice(0).forEach((job) => job());  // then all writes
}

function schedule() {
  if (!scheduled) { scheduled = true; requestAnimationFrame(flush); }
}

export const measure = (job) => { reads.push(job); schedule(); };
export const mutate = (job) => { writes.push(job); schedule(); };
```

`splice(0)` empties each queue before running it, so a job that queues more work during the flush schedules it for the next frame instead of growing the list being iterated. A mutate job that queues a measure job gets its result one frame later — the price of never mixing phases. React performs a similar separation internally: its commit phase applies all DOM mutations, and `useLayoutEffect` runs afterwards, when you may read layout (forcing one layout) and write synchronously before paint.

## Measuring without forcing layout

Often you do not need to ask for layout at all; you need to be told when it changes.

- **[[b3-resize-observer]]** reports an element's new size after the browser has performed layout in the rendering step, so reading `entry.contentRect` or `entry.borderBoxSize` costs nothing extra. Use it for "re-run my layout when this container resizes".
- **[[b3-intersection-observer]]** reports visibility and intersection rectangles, computed by the browser, without any scroll handler.
- **CSS** may remove the need to measure: container queries, `position: sticky`, CSS Grid and the anchor-positioning features in newer browsers handle many cases that used to require JavaScript measurement.

Use rAF measurement when you need values on demand for a specific frame — positioning, a FLIP animation, a drag operation — and the observers when you need to react to changes.

## A FLIP animation, briefly

**FLIP** (First, Last, Invert, Play) animates a layout change with only cheap transforms. Measure the element's position (First), apply the layout change (Last) and measure again, apply a `transform` that moves it back to where it was (Invert), then in the next frame remove the transform with a transition (Play). The two measurements force layout deliberately, once each, and the animation itself runs on the compositor. The "next frame" step is where the double-rAF technique in [[b3-raf-double-buffer]] often appears.

## Common mistakes

> [!MISTAKE] Assuming rAF makes reads free
> A read in rAF is cheap only if nothing has dirtied layout yet in this frame. A read after a write is forced layout wherever it happens.

- **Reading inside the write loop.** `el.style.height = el.scrollHeight + 'px'` in a loop over many elements forces a layout per element. Read all heights first.
- **Measuring in a scroll handler after writing.** Same bug, run once per frame during scrolling.
- **Reading back what you just wrote.** If you set `width` to 200 pixels, store 200; do not read `offsetWidth` to find out.
- **Polling sizes every frame.** A rAF loop that calls `getBoundingClientRect()` on many elements forever wastes budget even when layout is clean. Use ResizeObserver.
- **Expecting values from hidden elements.** Elements with `display: none` have no layout; their measurements are 0.

## Interview perspective

- *What is layout thrashing, and how do you fix it?* Alternating DOM writes and layout reads, each read forcing a synchronous layout; fix by batching reads before writes, caching values, and using observers.
- *Is reading `offsetHeight` inside `requestAnimationFrame` free?* Only if layout is clean at that moment; any earlier write in the frame makes it a forced layout.
- *How would you animate an element to `height: auto`?* Measure `scrollHeight` once (one forced layout), set the explicit height start value, then on the next frame set the target so a CSS transition runs, and reset to `auto` on `transitionend` — or use `interpolate-size: allow-keywords` in browsers that support it (Chrome 129+).

## Practice

1. Rewrite `for (const el of items) el.style.width = el.parentNode.offsetWidth / 2 + 'px'` so it forces at most one layout.
2. Add a `measure`/`mutate` pair to a resize handler that keeps a grid of cards square, and explain which frame the writes appear in.
3. Replace a rAF loop that polls a chart container's size with a ResizeObserver, and describe what work disappears.

```quiz
Q: A click handler adds a class that changes an element's padding. Half a frame later, a rAF callback reads `el.offsetHeight`. What happens?
- [ ] Nothing: reads inside rAF never force layout
- [x] The read forces one synchronous layout, because the class change left layout dirty
- [ ] The read returns the old height and layout happens after the callback
- [ ] The browser throws because layout is dirty
> Layout is lazy but reads must be accurate, so any read while layout is dirty computes it on the spot. rAF only guarantees that writes made in the callback are absorbed by the upcoming layout.
```

```quiz
Q: Which ordering inside one rAF callback causes the fewest layouts?
- [ ] Write to element 1, read element 1, write to element 2, read element 2
- [x] Read all elements, then write to all elements
- [ ] Write to all elements, then read all elements
- [ ] The order does not matter inside rAF
> One layout (at most) serves every read when no writes come between them, and writes made last are laid out once by the normal rendering step. Writing first and then reading forces a layout before the first read and makes the frame do the work twice.
```

## Quick revision {#quick-revision}

- Layout is computed lazily; a layout read while layout is dirty forces **synchronous layout**. Read-write-read-write loops cause **layout thrashing**.
- Layout-forcing reads: `offset*`, `client*`, `scroll*`, `getBoundingClientRect()`, layout-dependent `getComputedStyle`, `focus()`, `scrollIntoView()`.
- rAF runs before style and layout: writes in rAF are free; reads in rAF are free only if nothing wrote earlier in the frame.
- Pattern: read in the event or at the start of rAF, then write; or use measure/mutate queues (fastdom).
- Prefer `transform`/`opacity` writes; cache values you wrote; use ResizeObserver and IntersectionObserver instead of polling.

## Key takeaways {#key-takeaways}

- A layout read is only expensive when something has invalidated layout, but then it costs a full layout pass immediately.
- The fix is ordering, not avoidance: group all measurements before all mutations.
- rAF is the right place for mutations because the browser lays out right after it; it does not make reads after writes cheap.
- Observers let the browser hand you sizes and intersections it already computed, so you never force layout to get them.
