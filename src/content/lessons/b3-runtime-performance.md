---
summary: Runtime performance is how responsive and smooth a page stays after it has loaded. You will learn why the main thread is the bottleneck, and how to keep it free by breaking up long tasks, avoiding forced layouts, reducing rendering work, choosing compositor-friendly animations, moving work off the thread and controlling memory.
difficulty: intermediate
minutes: 50
objectives:
  - Explain how long tasks, rendering work and frame budgets determine responsiveness and smoothness
  - Break a long task into chunks that yield, and explain when to use scheduler.yield(), setTimeout or a Web Worker
  - Batch DOM reads and writes to avoid layout thrashing, and schedule visual work with requestAnimationFrame
  - Reduce rendering cost with smaller DOM updates, virtualisation, content-visibility and transform/opacity animations
  - Apply debouncing and throttling to high-frequency events and identify common memory leaks
---

## Introduction

A page has loaded, its LCP is good, and yet it feels sluggish: typing into the search box lags, the list stutters while scrolling, and opening a modal takes a noticeable moment. These are **runtime performance** problems — the cost of the work a page does *while it is being used*. They show up in Interaction to Next Paint (INP, see [[b3-core-web-vitals]]) and in dropped frames.

Almost all of them come from one fact: the **main thread** runs your JavaScript, handles input events and performs style, layout and paint, and it can only do one of those things at a time. Runtime optimisation is therefore the art of giving the main thread less work, giving it the work in smaller pieces, and giving some of the work to other threads. This lesson covers the techniques, in the order you would usually reach for them. Diagnosis — finding which one you need — is covered in [[b3-perf-devtools]].

## Before you start

- **The event loop and rendering opportunities** — tasks, microtasks, and when the browser renders. See [[b3-browser-event-loop]] and [[b3-event-loop-rendering-sync]].
- **Long tasks and the frame budget** — 50 ms tasks and 16.7 ms frames. See [[b3-long-tasks-browser]] and [[b3-frame-budget]].
- **Reflow and repaint** — which changes trigger which pipeline stages. See [[b3-reflow-repaint]].

## The intuition

Picture a single checkout cashier. A customer with a trolley of 300 items occupies the cashier for ten minutes, and everyone behind them waits, even the person buying one bottle of water. Runtime optimisation offers several remedies: let the big customer pay in batches so others can slip in between (**chunking and yielding**), stop the cashier walking to the back room for every single item (**batching layout reads**), scan fewer items (**doing less work**), or open another till for jobs that do not need the cashier (**Web Workers**). The analogy is loose in one way: a browser does not reorder fairly by itself; *you* have to create the gaps.

## Why the main thread matters

On each turn of the event loop, the browser runs one task (a script, an event handler, a timer callback), then all queued microtasks, then — if it is time for a new frame — runs `requestAnimationFrame` callbacks, style, layout and paint. Input events are themselves tasks. So:

- while a task runs, **no input is handled and no frame is drawn**;
- a task's duration directly becomes **input delay** for any interaction that arrives during it;
- the work a handler triggers (style, layout, paint) becomes **presentation delay** before the user sees the result.

At 60 frames per second a frame lasts about 16.7 ms, and the browser needs part of it for its own work, leaving roughly 10 ms for JavaScript in animations and scrolling. For discrete interactions the budget is looser — users perceive under about 100 ms as instant, and INP's "good" threshold is 200 ms — but a single 300 ms task breaks either budget.

## Break up long tasks

The most important runtime technique is to stop doing large amounts of work in one task. If processing 10,000 items takes 300 ms, process them in chunks and **yield** to the event loop between chunks, so input and rendering can happen in the gaps.

```js title="chunks.js"
// One long task versus the same work split into chunks that yield.
const items = Array.from({ length: 6 }, (_, i) => i);
const yieldToEventLoop = () => new Promise((resolve) => setTimeout(resolve, 0));

async function processInChunks(chunkSize) {
  for (let i = 0; i < items.length; i += chunkSize) {
    const chunk = items.slice(i, i + chunkSize);
    console.log('processed', chunk.join(','));
    await yieldToEventLoop(); // other queued tasks get a turn here
  }
}

// Stand-in for a click handler that was queued while work was running.
setTimeout(() => console.log('-> click handler runs'), 0);
processInChunks(2).then(() => console.log('done'));
```

```output
processed 0,1
-> click handler runs
processed 2,3
processed 4,5
done
```

The first chunk runs synchronously. When it awaits `setTimeout(…, 0)`, control returns to the event loop, which runs the waiting "click handler" task before the next chunk's timer fires. Without the `await`, all six items would be processed before the click was handled. In a browser the same gap also lets a frame be painted.

Why `setTimeout` and not `await Promise.resolve()`? A resolved promise continues in a **microtask**, and microtasks run before the event loop moves on, so they create no gap for input or rendering. Yielding needs a new **task**.

### Better ways to yield

`setTimeout(fn, 0)` has two drawbacks: nested timers are clamped to at least 4 ms after five levels, and the continuation goes to the back of the task queue, behind unrelated work such as third-party scripts. The **Prioritized Task Scheduling API** fixes this:

```js title="yield.js (browser only, not run here)"
async function yieldToMain() {
  if (globalThis.scheduler?.yield) return scheduler.yield(); // Chromium 129+
  return new Promise((resolve) => setTimeout(resolve, 0));
}

async function processAll(items) {
  let deadline = performance.now() + 40;
  for (const item of items) {
    process(item);
    if (performance.now() > deadline) { // yield only when we have run a while
      await yieldToMain();
      deadline = performance.now() + 40;
    }
  }
}
```

`scheduler.yield()` returns a promise whose continuation is scheduled ahead of other tasks of the same priority, so your work resumes promptly once input has been handled. It is available in Chromium-based browsers from version 129, hence the fallback. Yielding by elapsed time rather than after every item avoids paying the yielding overhead thousands of times. For work that can be prioritised, `scheduler.postTask(fn, { priority: 'background' })` queues it at an explicit priority (see [[b3-scheduler-posttask]]), and `requestIdleCallback` runs it only when the browser is idle (see [[b3-idle-callback]]).

### Respond first, then finish

A specific case of chunking matters most for INP: in an event handler, do the **visible update first**, yield, then do the rest (analytics, saving to storage, updating non-visible state). The frame with the user's feedback is painted before the deferred work runs.

```js title="handler.js (browser only, not run here)"
button.addEventListener('click', async () => {
  button.classList.add('is-pressed');   // the feedback the user is waiting for
  await yieldToMain();                  // let the browser paint it
  saveToIndexedDB(state);               // work the user does not see
  sendAnalytics('add_to_cart');
});
```

## Avoid forced layouts

The browser computes layout lazily: after your script changes styles, it marks the layout as dirty and recalculates it once, before the next paint. But if your script **reads** a geometry property (`offsetWidth`, `clientHeight`, `getBoundingClientRect()`, `scrollTop`, `getComputedStyle()` values) while layout is dirty, the browser must compute layout immediately to give a correct answer. That is a **forced synchronous layout**. Doing it inside a loop — write, read, write, read — causes **layout thrashing**, one full layout per iteration.

```js title="batch.js (browser only, not run here)"
// Thrashing: each read forces layout because the previous write dirtied it.
for (const card of cards) {
  card.style.height = card.scrollHeight + 'px';
}

// Batched: all reads, then all writes. One layout, after the script.
const heights = cards.map((card) => card.scrollHeight);
cards.forEach((card, i) => { card.style.height = heights[i] + 'px'; });
```

When reads and writes come from different components, schedule writes in `requestAnimationFrame` so they run together just before the frame, and do reads earlier (see [[b3-raf]] and [[b3-layout-thrashing]]).

## Reduce rendering work

Even without thrashing, style and layout can be expensive because their cost grows with the number of elements affected.

- **Keep the DOM small.** Lighthouse warns above about 1,400 elements. A table of 10,000 rows costs layout time on every change.
- **Virtualise long lists.** Render only the rows in and near the viewport, recycling elements as the user scrolls. Libraries such as TanStack Virtual or react-window do this.
- **Skip off-screen rendering** with `content-visibility: auto`, which lets the browser skip layout and paint for sections outside the viewport until they approach it; pair it with `contain-intrinsic-size` so the scrollbar stays stable (see [[b3-content-visibility]]).
- **Limit the scope of changes** with CSS `contain` (see [[b3-contain-property]]), and toggle classes on the smallest element that needs them rather than on `<body>`.
- **Update less in frameworks.** In React, avoid re-rendering large subtrees on every keystroke: keep state local, memoise expensive children, and use `useTransition` or `useDeferredValue` to mark non-urgent updates so typing stays responsive.

## Animate on the compositor

Which CSS properties you animate decides how much of the pipeline runs every frame:

| Animated property | Pipeline stages per frame | Cost |
|---|---|---|
| `width`, `height`, `top`, `left`, `margin` | style, layout, paint, composite | highest |
| `color`, `background-color`, `box-shadow` | style, paint, composite | medium |
| `transform`, `opacity` | composite only (when the element has its own layer) | lowest |

Animations of `transform` and `opacity` can run on the **compositor thread**, so they stay smooth even while the main thread is busy. Use `transform: translateX()` instead of `left`, and `scale()` instead of `width`. `will-change: transform` asks the browser to promote an element to its own layer ahead of time, but every layer costs memory, so apply it only to elements that are about to animate (see [[b3-will-change]] and [[b3-layer-promotion]]). For animations driven by JavaScript, update values inside `requestAnimationFrame`, never in `setInterval`, so each update lines up with a frame.

## Handle high-frequency events

`scroll`, `resize`, `pointermove` and `input` can fire dozens of times per second. Running expensive work on each one wastes the main thread.

**Debouncing** waits until events stop for a given time, then runs once — right for "search after the user stops typing". **Throttling** runs at most once per interval — right for "update a position indicator while scrolling".

```js title="debounce.js"
// Debounce: run the expensive handler once input has paused for `wait` ms.
function debounce(fn, wait) {
  let timer;
  return (...args) => {
    clearTimeout(timer);
    timer = setTimeout(() => fn(...args), wait);
  };
}

const search = debounce((q) => console.log('search for', JSON.stringify(q)), 100);
const keystrokes = ['r', 're', 'rea', 'reac', 'react'];
keystrokes.forEach((q, i) => setTimeout(() => search(q), i * 30));
setTimeout(() => search('react hooks'), 400);
```

```output
search for "react"
search for "react hooks"
```

Five keystrokes arrive 30 ms apart, so each one cancels the previous timer and only the last ("react") runs, 100 ms after it. The later call at 400 ms is a separate burst and runs on its own. Debounce the expensive part (the search request or filter), not the visible echo of the keystroke, which must stay immediate.

Use **passive listeners** for scroll and touch handlers that never call `preventDefault()`: `addEventListener('touchstart', fn, { passive: true })` lets the browser scroll without waiting for your handler. For visibility-based work ("load more when the footer appears", "pause video when off-screen") use `IntersectionObserver` instead of measuring in scroll handlers.

## Move work off the main thread

Work that does not touch the DOM — parsing large JSON, filtering big datasets, image processing, syntax highlighting, encryption — can run in a [[b3-web-workers|Web Worker]] on another thread. The main thread stays free for input; the cost is that data must be copied (structured clone) or transferred between threads, so workers suit large computations, not tiny ones. Libraries like Comlink make worker calls look like async function calls. `OffscreenCanvas` moves canvas drawing to a worker too.

## Control memory

Memory problems become runtime problems: a heap that keeps growing makes garbage collection run more often and pause longer, and eventually the tab is killed. The common leaks in single-page apps are:

- event listeners, intervals and observers that are never removed when a component unmounts;
- **detached DOM nodes** — elements removed from the page but still referenced from JavaScript, often from a cache or closure;
- unbounded caches and arrays (logs, message histories) that only grow.

Clean up in the same place you subscribe (an `AbortController` signal can remove many listeners at once), bound caches, and use the Memory panel's heap snapshots to find detached nodes. Reduce allocation in hot paths such as scroll and animation handlers to avoid frequent minor GCs.

## In real systems

A dashboard team finds INP of 600 ms when changing a date range. The handler fetches data, then synchronously recalculates aggregates over 200,000 rows and re-renders 40 charts. They move aggregation into a Web Worker, render the charts in the viewport first and the rest after `scheduler.yield()`, and debounce the date slider. INP drops below 200 ms. Elsewhere, an infinite feed slows down after ten minutes; a heap snapshot shows 30,000 detached `<article>` nodes held by an analytics map keyed by element. Switching that map to a `WeakMap` fixes it.

## Trade-offs and alternatives

Yielding makes total work slightly longer and introduces intermediate states: if a user acts between chunks, the code must cope with partially updated data. Workers add messaging overhead and complexity, and cannot touch the DOM. Virtualisation breaks browser find-in-page and can complicate accessibility, because off-screen items are not in the DOM. `content-visibility` and `will-change` trade memory or layout guarantees for speed. Measure before and after, and prefer the simplest change that fixes the measured bottleneck.

## Common mistakes

- **Yielding with a microtask** (`await Promise.resolve()` or `queueMicrotask`) and expecting the browser to paint or handle input. Only a new task creates the gap.
- **Debouncing the feedback** instead of the work, so the UI feels unresponsive.
- **Adding `will-change` to everything**, which creates many layers and uses large amounts of GPU memory.
- **Animating `top`/`left`** in a busy app; the animation stutters whenever the main thread is busy.
- **Forgetting cleanup** of listeners and timers in components, which leaks memory and runs handlers for components no longer on screen.

## Interview perspective

Interviewers often ask "How would you keep the UI responsive while processing a large dataset?" A strong answer: chunk the work and yield with `scheduler.yield()` or `setTimeout` (explaining why a promise does not yield), or move it to a Web Worker if it does not need the DOM; then follow-ups on layout thrashing ("why is reading `offsetHeight` after a style change slow?"), debounce versus throttle, and why `transform` animations are smoother than `left`.

```quiz
Q: Inside a loop over 5,000 items, which line actually lets the browser handle a pending click between iterations?
- [ ] `await Promise.resolve()`
- [ ] `queueMicrotask(() => {})`
- [x] `await new Promise((r) => setTimeout(r, 0))`
> Microtasks run to completion before the event loop takes another task, so a promise or `queueMicrotask` creates no opening for input or rendering. A timer schedules a new task, which lets queued input tasks run first.
```

```quiz
Q: A sidebar slides in by animating `left` from -300px to 0, and it stutters while data loads. What change helps most?
- [ ] Animate `margin-left` instead
- [x] Animate `transform: translateX()` instead, so the compositor can run it
- [ ] Use `setInterval` with a 16 ms delay to drive the animation
> `left` and `margin-left` require layout on every frame on the busy main thread. `transform` can be animated on the compositor thread without layout or paint. `setInterval` is not aligned with frames and still runs on the main thread.
```

## Practice

1. Write a function that sums the squares of 10 million numbers in chunks, yielding every 30 ms, and log how many times it yielded.
2. Implement `throttle(fn, interval)` and test it with timers that call it every 10 ms for 200 ms.
3. Take a list of 5,000 elements whose heights you set in a read-write loop; record a trace, then batch reads and writes and compare.

## Quick revision {#quick-revision}

- Main thread: JS, input, style, layout, paint — one task at a time; tasks delay input and frames.
- Budgets: ~16.7 ms per frame at 60 Hz; long task > 50 ms; INP good ≤ 200 ms.
- Chunk and yield with a new task: `scheduler.yield()` (Chromium 129+), fallback `setTimeout(0)`; microtasks do not yield.
- Respond first (visual change), yield, then do invisible work.
- Batch reads before writes; geometry reads after writes force layout; schedule writes in `requestAnimationFrame`.
- Smaller DOM, virtualisation, `content-visibility: auto`, `contain`.
- Animate `transform`/`opacity`; use `will-change` sparingly.
- Debounce = run after a pause; throttle = at most once per interval; passive listeners; `IntersectionObserver`.
- Workers for heavy non-DOM work; clean up listeners, avoid detached nodes, bound caches.

## Key takeaways {#key-takeaways}

- Runtime performance is about keeping the main thread free so input is handled and frames are drawn on time.
- Breaking work into chunks that yield to a new task is the single most effective fix for poor INP.
- Read layout before writing styles, and never alternate the two in a loop.
- Less DOM and smaller updates make every style and layout pass cheaper.
- Animate only compositor-friendly properties, and move heavy non-DOM work to workers.
- Memory leaks become slowness over time; clean up what you subscribe to.
