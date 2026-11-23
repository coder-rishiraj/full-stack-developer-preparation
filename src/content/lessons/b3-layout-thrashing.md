---
summary: Layout thrashing happens when JavaScript alternates between changing the page and reading its geometry, forcing the browser to recompute layout over and over inside one frame. You will learn why the browser has to do this, how to recognise the pattern in real code, and how to restructure it into one batch of reads followed by one batch of writes.
difficulty: intermediate
minutes: 40
objectives:
  - Explain why a geometry read after a style write forces a synchronous layout
  - Recognise read/write interleaving in loops, event handlers, components and libraries
  - Count the layouts a piece of code causes and predict its cost
  - Refactor code to batch reads before writes, within a frame and across components
  - Use requestAnimationFrame, observers and DevTools to prevent and diagnose thrashing
---

## Introduction

Browsers try hard to do layout once per frame. When your script changes styles, the browser only notes that layout is out of date and waits until it is about to draw (see [[b3-reflow-repaint]]). That laziness is what makes ten style changes as cheap as one.

**Layout thrashing** is what happens when code defeats that laziness. If a script changes a style and then asks for a size or position, the browser cannot answer from stale data. It must stop, recalculate styles, and run layout right now — a **forced synchronous layout**. If the script then changes another style and asks again, layout is out of date again, and the browser runs it again. In a loop over 100 elements, one frame's worth of layout becomes 100 layouts. On a page with thousands of nodes, each one can take a millisecond or more, and the frame budget of about 16.7 milliseconds (see [[b3-frame-budget]]) is gone many times over.

The name comes from operating systems, where "thrashing" means a system spends its time moving data back and forth instead of doing useful work. Here the browser spends its time recomputing geometry that is immediately invalidated again.

Thrashing is common because the code that causes it looks innocent. Each line on its own is reasonable: read a width, set a width. The problem is the order. It hides in animation code, in "equal height" helpers, in tooltips that position themselves, in components that each measure themselves after rendering, and inside third-party libraries.

## Before you start

- **Layout** — what is being recomputed. See [[b3-layout]].
- **Reflow triggers** — which writes invalidate layout and which reads force it. See [[b3-reflow-triggers]].
- **requestAnimationFrame** — scheduling work for the next frame. See [[b3-raf]].

## The intuition

Imagine asking a librarian, "how many books are on shelf 3?" The librarian counts and answers. Then you add a book to shelf 3 and ask about shelf 4. Shelves are packed in order, so adding a book may have pushed books onto shelf 4; the librarian must recount. Add another, ask again, recount again. If you had asked all your questions first and then added all your books, the librarian would have counted once.

The browser is that librarian, and it is honest: it never gives you a stale answer. The only way to get fast answers is to ask your questions while nothing has changed.

## A model you can run

The cost is easiest to see in a small model of the browser's behaviour. This program is not a browser; it reproduces the one rule that matters — writes mark layout dirty, reads run layout only if it is dirty — and counts how many layouts happen:

```js title="layout-model.js"
// A tiny model of a browser's lazy layout: writes mark layout dirty,
// geometry reads run layout only if it is dirty.
let layoutDirty = false;
let layoutRuns = 0;

function runLayout() {
  layoutRuns++;
  layoutDirty = false;
}

function makeElement(width) {
  return {
    _width: width,
    get offsetWidth() {
      if (layoutDirty) runLayout(); // forced synchronous layout
      return this._width;
    },
    setWidth(px) {
      this._width = px;
      layoutDirty = true; // only flags work; nothing is computed yet
    },
  };
}

function interleaved(elements) {
  for (const el of elements) {
    el.setWidth(el.offsetWidth + 10); // read, write, read, write...
  }
}

function batched(elements) {
  const widths = elements.map((el) => el.offsetWidth); // all reads
  elements.forEach((el, i) => el.setWidth(widths[i] + 10)); // all writes
}

for (const strategy of [interleaved, batched]) {
  const els = Array.from({ length: 100 }, () => makeElement(100));
  layoutDirty = true; // something earlier in the frame changed the page
  layoutRuns = 0;
  strategy(els);
  if (layoutDirty) runLayout(); // the frame's normal rendering step
  console.log(`${strategy.name}: ${layoutRuns} layouts`);
}
```

```output
interleaved: 101 layouts
batched: 2 layouts
```

Walk through the interleaved case. Layout starts dirty, so the first `offsetWidth` read runs layout (1). The write marks it dirty. The second element's read runs layout again (2), and so on: one forced layout per element, 100 in all, plus the normal layout at the end of the frame. In the batched version, the first read runs layout once; the remaining 99 reads find layout clean and return immediately; the writes only set the dirty flag; the frame's rendering step lays out once. Two layouts instead of 101, and the page ends in exactly the same state.

In a real browser each of those layouts may be partial (only dirty parts are recomputed), so the cost is not always 100 full-page layouts. But when each write changes something that affects the elements read next — as it does in a column of blocks where each width changes text wrapping and heights — each layout does real work.

## Read/Write DOM Interleaving {#b3-read-write-interleaving}

**Read/write interleaving** is the pattern of alternating DOM writes (changes that invalidate layout or style) with DOM reads (queries that need up-to-date layout or style) within the same synchronous run of JavaScript. Each read that follows a write forces the browser to perform style recalculation and layout immediately. Interleaving is the cause; layout thrashing is the symptom.

The classic shape is a loop that reads and writes for each element:

```js title="equal-heights-bad.js"
// Runs in a browser page. Makes every card as tall as its own content plus 20px.
const cards = document.querySelectorAll('.card');
for (const card of cards) {
  const h = card.offsetHeight;          // read: forces layout if dirty
  card.style.height = `${h + 20}px`;    // write: makes layout dirty again
}
```

Each iteration's write invalidates layout, so the next iteration's read forces it. With 200 cards, that is about 200 layouts in a single task.

Interleaving also hides across function boundaries, which is why it survives code review. Each function below is reasonable on its own:

```js title="hidden-interleave.js"
// Runs in a browser page.
function expand(panel) {
  panel.classList.add('expanded');                  // write
}

function positionTooltip(tooltip, anchor) {
  const r = anchor.getBoundingClientRect();         // read
  tooltip.style.top = `${r.bottom + 8}px`;          // write
}

document.querySelector('#toggle').addEventListener('click', () => {
  for (const panel of document.querySelectorAll('.panel')) {
    expand(panel);
    positionTooltip(panel.querySelector('.tip'), panel);
  }
});
```

The click handler interleaves: write (class), read (rect), write (top), then the next panel's write and read. Every `getBoundingClientRect()` after the first forces a layout.

Other common places where interleaving appears:

- **Animation loops** that read `offsetLeft` and set `style.left` for each moving element per frame.
- **Scroll and resize handlers** that read `scrollY` or `clientWidth` and then set styles, often for several components that each do it independently.
- **Component lifecycles**: each list row measures itself in `useLayoutEffect` (React) or `mounted` (Vue) and then sets a style. With many rows, each measurement can follow another row's write.
- **Text fitting**: shrinking a font size step by step and checking `scrollWidth` after each step until text fits.
- **Libraries**: masonry layouts, sticky polyfills, virtualised lists and charting libraries that measure DOM can thrash if called carelessly.

It matters what counts as a write and a read. Writes that only change paint (`color`, `background`) do not dirty layout, so reading geometry after them does not force layout — though it may still force a style recalculation, because the browser must check whether the style change affects layout. Reads that do not depend on layout, such as `el.textContent`, `el.dataset`, `el.classList.contains()`, or `el.style.width` (the inline style string, not the computed width), never force layout. Treat anything in the "reads that force layout" list in [[b3-reflow-triggers]] as a read for this purpose.

To find interleaving, record a Performance trace in Chromium DevTools. A thrashing script shows a long purple stripe of many small "Layout" events inside one task, each marked with a red triangle and the warning "Forced reflow is a likely performance bottleneck". Clicking one shows the JavaScript line whose read forced it.

## Batching DOM Reads & Writes {#b3-batch-dom-reads-writes}

**Batching DOM reads and writes** means arranging code so that, within a frame, all layout-dependent reads happen first, while layout is clean, and all writes happen afterwards. Reads then share a single layout, and writes share the next one at the frame's rendering step. It is the fix for read/write interleaving.

The simplest form is two loops instead of one:

```js title="equal-heights-good.js"
// Runs in a browser page.
const cards = [...document.querySelectorAll('.card')];
const heights = cards.map((card) => card.offsetHeight);        // phase 1: read all
cards.forEach((card, i) => {
  card.style.height = `${heights[i] + 20}px`;                  // phase 2: write all
});
```

This is the same transformation as the model above: one forced layout at most (for the first read, if earlier code dirtied layout) and one normal layout at the end of the frame.

When reads and writes come from different parts of the code, a simple pair of loops is not enough; you need a shared schedule. The standard tool is **`requestAnimationFrame`**: work scheduled with it runs just before the browser's rendering step. A small scheduler can collect reads and writes from anywhere and run them in two phases:

```js title="dom-scheduler.js"
// Runs in a browser page. A minimal version of the idea behind the fastdom library.
const reads = [];
const writes = [];
let scheduled = false;

function schedule() {
  if (scheduled) return;
  scheduled = true;
  requestAnimationFrame(() => {
    // All reads first: layout is computed at most once for the whole batch.
    while (reads.length) reads.shift()();
    // Then all writes: they only dirty layout, which the frame's render step resolves.
    while (writes.length) writes.shift()();
    scheduled = false;
  });
}

export function measure(fn) { reads.push(fn); schedule(); }
export function mutate(fn) { writes.push(fn); schedule(); }

// Usage from independent components:
measure(() => {
  const r = anchor.getBoundingClientRect();
  mutate(() => { tooltip.style.transform = `translateY(${r.bottom + 8}px)`; });
});
```

This keeps every component's code local while guaranteeing reads and writes are grouped. A write scheduled from inside a read runs in the same frame's write phase, which is exactly what you want. (Writes that schedule new reads would run them in the next frame; this minimal version does not handle that case, which is one reason the real `fastdom` library exists.)

Several other tools achieve batching without manual scheduling:

- **Cache measurements that do not change.** If a container's width only changes on resize, measure it once in a `ResizeObserver` callback and reuse the value instead of reading `clientWidth` on every scroll event (see [[b3-resize-observer]]). Observer callbacks run after layout in the rendering step, so reading the sizes they deliver does not force anything.
- **Use `IntersectionObserver` instead of reading positions on scroll.** It reports visibility changes without any synchronous geometry reads (see [[b3-intersection-observer]]).
- **Prefer transforms for per-frame motion.** If an animation writes `transform` instead of `left`, the write does not dirty layout at all, so a read in the same frame does not force layout. See [[b3-raf-measure-layout]] for measuring in animation loops.
- **Let the framework batch writes.** React and Vue apply all DOM changes for an update in one commit. Then do measurements in a single place (for example one `useLayoutEffect` in a parent that measures all children) instead of one per child.
- **Write with classes, not per-element styles.** Toggling one class on a container is one write, and the browser resolves all affected descendants in one style recalculation.

Batching does not remove the need for layout; it removes the repeats. If a single layout is slow because the DOM is huge, the cure is to reduce DOM size (virtualisation, [[b4-virtualization]]) or scope layout with `contain` ([[b3-contain-property]]).

## In real systems

Layout thrashing is a frequent cause of slow Interaction to Next Paint (INP) scores, because it usually happens inside event handlers. Teams find it with the Performance panel's forced-reflow warnings and with Long Animation Frames (LoAF) data, which in Chromium 123+ attributes long frames to scripts and reports `forcedStyleAndLayoutDuration`. Libraries that must measure DOM, such as virtual list implementations and popover positioning libraries like Floating UI, are designed to read once per frame and write with transforms. Masonry-style grids are increasingly replaced by CSS (grid with `masonry` is under standardisation as of 2025) partly to avoid measurement loops in JavaScript.

## Trade-offs and alternatives

Batching makes code less linear: values must be stored between phases, and deferring work to `requestAnimationFrame` means changes appear one frame later, which can cause a visible flash if the first frame paints before measurements are applied. For layout-critical measurements during a React render, `useLayoutEffect` runs before paint, so one forced layout there is the correct trade-off. The goal is not "never read geometry after a write" but "never do it repeatedly in one frame".

## Common mistakes

> [!MISTAKE] Thinking the fix is to avoid reads
> Reads are not the problem; reads after writes are. A thousand reads on a clean layout cost one layout. Move reads before writes rather than removing them.

- **Measuring each item inside its own component effect.** With 500 rows, that is 500 interleaved read/write pairs during mount. Measure once in a parent, or use `ResizeObserver`.
- **Debouncing a scroll handler but still interleaving inside it.** Debouncing reduces how often it runs, not how many layouts each run forces.
- **Assuming `el.style.width` reads the rendered width.** It reads the inline style string; for the rendered size use a geometry API in the read phase.
- **Adding `requestAnimationFrame` around writes only.** If other code reads layout later in the same frame, the deferred writes may still interleave with those reads. Use one shared read phase and one write phase.

> [!INTERVIEW] What interviewers listen for
> Can you explain *why* the browser must recompute (it never returns stale geometry), count the layouts in a loop, and show the two-phase fix? Mentioning DevTools' forced-reflow warning and observers as alternatives marks real experience.

## Interview perspective

A typical prompt hands you the "equal heights" loop and asks what is wrong. Explain the dirty flag, the forced layout on each read, the count (n layouts instead of 1), and rewrite it as read-all then write-all. A follow-up asks how to coordinate reads and writes across many components: describe a requestAnimationFrame-based scheduler (fastdom) or observers. Another asks whether `display: none` elements cause thrashing; they do not participate in layout, so their reads return 0 quickly, but writes on them can still dirty style.

```quiz
Q: In a loop over 50 elements, each iteration reads `el.getBoundingClientRect()` then sets `el.style.top`. Roughly how many forced layouts happen?
- [ ] 0, because the browser batches style writes
- [ ] 1, because layout is cached for the whole loop
- [x] About 50, one per read after the previous write
- [ ] 100, one per read and one per write
> Writes only mark layout dirty; they never run layout themselves. Each read that follows a write
> finds layout dirty and forces it, so the count tracks the reads, about one per iteration.
```

```quiz
Q: Which read does NOT force layout even if layout is dirty?
- [ ] `el.offsetHeight`
- [ ] `el.getBoundingClientRect()`
- [x] `el.dataset.id`
- [ ] `el.scrollTop`
> `dataset` reads a `data-*` attribute value, which does not depend on geometry. The other three
> return layout-derived numbers, so the browser must bring layout up to date before answering.
```

## Practice

1. Change the model program so each write affects only every tenth element's layout, and reason about whether a real browser's partial layout would make interleaving cheaper.
2. Find a component in a project you know that measures itself after render. Count the measurements on a page with many instances and refactor them into one batched measurement.
3. Record a Performance trace of the bad equal-heights loop on 300 cards, find the forced reflow warning, then compare with the batched version.

## Quick revision {#quick-revision}

- Layout thrashing: repeated forced synchronous layouts within one frame, caused by interleaving DOM writes and layout-dependent reads.
- Writes only set a dirty flag; reads (`offset*`, `client*`, `scroll*`, `getBoundingClientRect`, `getComputedStyle`, `innerText`) run layout if dirty.
- Interleaved loop over n elements: about n layouts. Batched: at most one forced layout plus the frame's normal one.
- Interleaving hides across functions, components' layout effects, scroll/resize handlers and libraries.
- Fixes: read-all-then-write-all, a requestAnimationFrame read/write scheduler (fastdom), cached measurements, `ResizeObserver`/`IntersectionObserver`, transforms instead of geometry writes, framework-level batching.
- Diagnose with DevTools "Forced reflow" warnings and LoAF `forcedStyleAndLayoutDuration`.

## Key takeaways {#key-takeaways}

- The browser never returns stale geometry, so a read after a write always pays for layout.
- The cost of thrashing is the number of times layout runs, which the order of your code controls.
- Group reads first and writes second, within a frame and across components.
- Observers and cached measurements remove many reads entirely.
- Batching fixes repeated layouts; a single slow layout needs a smaller or contained DOM instead.
