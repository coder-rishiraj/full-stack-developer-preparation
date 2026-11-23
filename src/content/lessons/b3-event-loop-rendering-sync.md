---
summary: JavaScript and rendering share the main thread and meet at a few well-defined points: between tasks, just before style and layout in requestAnimationFrame, when your code forces a synchronous layout, and after layout in ResizeObserver. You will learn each sync point, what it guarantees, and how to use it to make DOM updates correct and fast.
difficulty: advanced
minutes: 40
objectives:
  - Identify the points in the event loop where rendering can happen and where it cannot
  - Explain forced synchronous style and layout and which APIs trigger it
  - Use `requestAnimationFrame`, double rAF and `ResizeObserver` to run code at the right moment relative to a frame
  - Make CSS transitions start reliably by controlling when styles are flushed
  - Batch DOM reads and writes so each frame lays out once
---

## Introduction

Your JavaScript and the browser's rendering work take turns on the same thread. Most of the time you do not have to think about it: you change the DOM, and some milliseconds later the change appears. But a large class of frontend bugs and slowdowns comes from not knowing **exactly when** those turns happen. A CSS transition does not animate, a measurement returns the old size, a spinner never shows, a list update causes 300 layouts instead of one. Each of these is a question of **synchronisation** between the event loop and rendering.

This lesson collects the **sync points**: the moments where JavaScript's view of the page and the rendered page are brought into agreement. Some are scheduled by the browser (the rendering step), and some are forced by your code (reading layout).

## Before you start

- [[b3-browser-event-loop]] — tasks, microtasks, the rendering steps and the style, layout, paint order. This lesson assumes that model.
- [[b3-raf]] — `requestAnimationFrame` basics.
- [[b3-layout-thrashing]] — the performance problem one of these sync points causes.

## The intuition

Think of a shared document with a "publish" button. You can edit freely in your draft (the DOM and styles), but readers only see the published version (the screen). Publishing happens on a schedule, between your editing sessions. There is one exception: if you ask "how many pages is the document now?", the system must lay out your draft right away to answer, even though it is not published yet. That forced, unscheduled layout is cheap once and expensive if you ask after every keystroke.

## Sync point 1: rendering happens only between tasks

The browser can update the rendering only after a task and its microtasks finish ([[b3-browser-event-loop]]). Within one task, any number of DOM changes are collected and rendered together, and intermediate states are never shown. This is a **guarantee you can rely on**: setting `display: none` and back in the same task will not flash.

It is also a **trap**. If you need an intermediate state to be visible, such as a loading indicator before heavy work, you must end the task and let a frame render before continuing.

## Sync point 2: requestAnimationFrame, just before style and layout

`requestAnimationFrame(cb)` callbacks run inside the rendering step, after scroll and resize events and right before style and layout are computed for the frame. Writes made there are guaranteed to be in **that** frame. That makes rAF the correct place to apply visual changes driven by events that may fire more often than frames (`pointermove`, `scroll`, WebSocket messages).

A useful consequence: rAF runs *before* the paint of the frame. To run code **after** a change has been painted, the classic technique is **double rAF**: the first callback runs before frame N is painted, and a rAF requested inside it runs before frame N+1, which means frame N has been painted ([[b3-raf-double-buffer]]).

```js title="after-paint.js (browser)"
function afterNextPaint(cb) {
  requestAnimationFrame(() => {
    // Runs before this frame paints; schedule for the next one.
    requestAnimationFrame(cb);
  });
}

spinner.hidden = false;
afterNextPaint(() => doHeavyWork()); // the spinner is on screen by now
```

This snippet needs a browser and was not run. An alternative is `requestAnimationFrame(() => setTimeout(cb, 0))`, which runs in the first task after the frame; it is usually sooner than a second rAF but not tied to the next frame. Note that rAF callbacks do not run in background tabs, so code waiting on them waits until the tab is visible.

## Sync point 3: forced synchronous style and layout

Normally style and layout are computed in the rendering step. But some APIs need up-to-date values **immediately**, so they make the browser compute style and layout in the middle of your task. This is **forced synchronous layout** (or forced reflow). The main triggers are:

- Reading geometry: `offsetTop/Left/Width/Height`, `clientWidth/Height`, `scrollTop/Height`, `getBoundingClientRect()`, `getClientRects()`.
- Reading computed style: `getComputedStyle(el).width` and similar layout-dependent values.
- Some actions: `el.focus()`, `scrollIntoView()`, `innerText` reads, and setting `scrollTop`.

A forced layout is cheap if nothing changed since the last one, because the browser keeps the result. It is expensive when you **write then read** repeatedly, since every write invalidates the result and every read recomputes it. That loop is **layout thrashing**. The fix is to batch: do all reads, then all writes. Libraries such as fastdom formalise this with a read queue and a write queue flushed once per frame. This Node-runnable version uses a timer in place of rAF:

```js title="batcher.js"
// A tiny read/write batcher in the style of the fastdom library.
// In a browser, `nextFrame` would be requestAnimationFrame.
const nextFrame = globalThis.requestAnimationFrame ?? ((cb) => setTimeout(cb, 16));
const reads = [];
const writes = [];
let pending = false;

function schedule() {
  if (pending) return;
  pending = true;
  nextFrame(() => {
    pending = false;
    // All reads first, while layout is still valid; then all writes.
    reads.splice(0).forEach((fn) => fn());
    writes.splice(0).forEach((fn) => fn());
  });
}
const measure = (fn) => { reads.push(fn); schedule(); };
const mutate = (fn) => { writes.push(fn); schedule(); };

// Calls arrive interleaved, as they would from different components.
mutate(() => console.log('write A'));
measure(() => console.log('read A'));
mutate(() => console.log('write B'));
measure(() => console.log('read B'));
console.log('calls queued; one frame will run them');
```

```output
calls queued; one frame will run them
read A
read B
write A
write B
```

The calls arrived as write, read, write, read, which in a browser would force a layout at each read. The batcher reorders them so the reads see one valid layout and the writes are laid out once by the rendering step that follows the rAF callback.

## Sync point 4: style flushes and CSS transitions

A CSS transition animates from the **computed style before** a change to the computed style after it. The "before" value only exists if the browser computed style while the element was in its starting state. Consider adding an element and starting its fade-in in one task:

```js title="transition.js (browser)"
const toast = document.createElement('div');
toast.className = 'toast';          // .toast { opacity: 0; transition: opacity .3s }
document.body.append(toast);
toast.classList.add('visible');     // .toast.visible { opacity: 1 }
```

The toast appears at full opacity with no animation. Within one task, style was never computed for the `opacity: 0` state; when the rendering step computes it, the element is already `visible`, so there is no "before" to transition from. Three fixes, each placing a sync point between the two states:

1. **Force a style flush:** read `toast.offsetWidth` (or `getComputedStyle(toast).opacity`) before adding the class. Simple, but it costs a forced layout.
2. **Wait a frame:** add the class in a double rAF, so a frame with the start state is rendered first.
3. **Avoid the problem:** use the Web Animations API (`toast.animate([{ opacity: 0 }, { opacity: 1 }], 300)`) or CSS `@starting-style` (supported in current Chromium, Safari and Firefox releases), which declare the start state explicitly.

## Sync point 5: observers after layout

`ResizeObserver` callbacks run in the rendering step **after** layout, so the sizes they deliver are fresh and reading them does not force another layout. If a callback changes layout (for example, resizing a child based on the parent's new width), the browser lays out again and delivers notifications for elements deeper in the tree, repeating a bounded number of times; when it has to stop, it fires a "ResizeObserver loop completed with undelivered notifications" error event. `IntersectionObserver` is updated after that, also in the rendering step. Using observers instead of polling `getBoundingClientRect()` in scroll handlers removes a common source of forced layouts.

## Sync point 6: microtasks inside the rendering step

Each rAF and observer callback is JavaScript, and after each one returns, the microtask queue drains. So a promise resolved in a rAF callback continues **within the same rendering step**, before style and layout. Frameworks rely on this: a state change in a rAF callback that schedules a microtask-based DOM flush (as Vue's `nextTick` does) still lands in the current frame.

## Putting it together

```mermaid title="Where JavaScript meets rendering in one loop turn"
sequenceDiagram
  participant T as Task (event handler)
  participant M as Microtasks
  participant R as Rendering step
  T->>T: DOM writes are queued, not rendered
  T->>T: geometry read forces style + layout now
  T->>M: task ends, drain microtasks
  M->>R: rendering opportunity
  R->>R: rAF callbacks (last chance to write for this frame)
  R->>R: style, layout
  R->>R: ResizeObserver, IntersectionObserver
  R->>R: paint, hand frame to compositor
```

## In real systems

React commits DOM changes in one synchronous batch and runs `useLayoutEffect` right after the commit, before the browser paints, which is why measuring there does not flash; `useEffect` runs later, normally after paint ([[b4-uselayouteffect]]). Animation libraries batch reads and writes per frame. Virtualised lists use `ResizeObserver` to learn row heights without forcing layouts. Performance audits frequently find "Forced reflow" warnings in the DevTools Performance panel, which point at exactly the read-after-write pattern above.

## Common mistakes

- **Expecting an intermediate DOM state to be visible within one task.** It never is; end the task and wait for a frame.
- **Reading layout inside a loop of writes.** Batch reads before writes.
- **Starting a transition in the same task that inserted the element.** Flush style, wait a frame, or use `@starting-style`.
- **Using one rAF to mean "after paint".** One rAF runs before the next paint; use two.

## Interview perspective

Common questions: "why does my transition not run when I add an element and a class together?", "what is forced synchronous layout?", "when does `useLayoutEffect` run compared with paint?". Good answers name the sync point involved and the cost of each fix. Being able to draw the sequence above from memory is a strong signal. See also [[b3-interview-layout-thrashing]].

```quiz
Q: Which line forces the browser to run layout synchronously?
- [ ] `el.classList.add('wide')`
- [x] `const h = el.offsetHeight` right after changing `el.style.width`
- [ ] `requestAnimationFrame(update)`
> Writing a style only invalidates layout. Reading a geometry property afterwards requires a correct, current value, so the browser must compute style and layout immediately.
```

```quiz
Q: Code inside a `requestAnimationFrame` callback runs relative to the frame's paint how?
- [x] Before style, layout and paint of the frame being prepared
- [ ] After the frame has been painted
- [ ] In parallel with paint on another thread
> rAF callbacks run at the start of the rendering step, so their writes appear in that frame. To run after paint, request a second rAF from the first.
```

## Practice

1. Reproduce the instant-toast bug, then fix it in all three ways and compare them in the Performance panel.
2. Write a `pointermove` handler that reads the pointer, stores it, and updates an element's `transform` once per frame using rAF.
3. Take a loop that sets each item's height from its sibling's height and rewrite it with the read/write batcher.

## Quick revision {#quick-revision}

- No rendering inside a task: DOM changes in one task appear together, intermediate states never show.
- rAF: runs before style/layout of the next frame; best place for visual writes. Double rAF to run after paint.
- Forced sync layout: geometry and computed-style reads after writes; repeated = layout thrashing; batch reads then writes.
- Transitions need a computed "before" style: flush with a read, wait a frame, or use WAAPI / `@starting-style`.
- `ResizeObserver` after layout (fresh sizes, bounded loop); `IntersectionObserver` after that.
- Microtasks drain after each rAF and observer callback, still before paint.

## Key takeaways {#key-takeaways}

- JavaScript and rendering synchronise at specific points; knowing them explains many visual bugs.
- The browser renders only between tasks, and rAF is the last chance to change a frame.
- Reading layout after writing forces it immediately; batch reads before writes.
- Transitions and "show then work" patterns need a real frame between states.
