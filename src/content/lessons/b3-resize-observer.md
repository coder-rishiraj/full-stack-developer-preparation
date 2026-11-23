---
summary: ResizeObserver reports when an element's own size changes, whatever caused it — a window resize, a sidebar collapsing, content loading or a font swap. You will learn which box it measures, when in the frame it runs, how to read its entries, and how to avoid the resize loop that its design guards against.
difficulty: intermediate
minutes: 40
objectives:
  - Explain why window resize events cannot detect component-level size changes
  - Choose between content-box, border-box and device-pixel-content-box observation
  - Read contentBoxSize, borderBoxSize and devicePixelContentBoxSize from an entry
  - Explain where ResizeObserver runs in the rendering pipeline and why loops are cut off
  - Build container-aware components and canvases that respond to their own size
---

## Introduction

Modern layouts are made of components that do not know how big they will be. A chart sits in a
grid cell that shrinks when a sidebar opens. A text field grows as the user types. A card's
height changes when its image loads. A dashboard panel is dragged wider by the user. In all of
these, the component's **own** size changed, often without the browser window changing at all.

The only built-in signal used to be the `resize` event on `window`. It fires when the viewport
changes size, so it misses every one of the cases above. Developers worked around it by polling
`offsetWidth` on a timer, or by checking sizes inside every animation frame, both of which waste
work and force layout reads.

**ResizeObserver** gives elements their own resize notifications. You observe an element; the
browser checks its size as part of rendering each frame, after layout, and calls you back with
the new dimensions when they differ from what it last reported. It is the script-side partner of
CSS container queries: container queries let *styles* depend on a container's size, and
ResizeObserver lets *code* do the same.

## Before you start

- **The CSS box model** — content box, padding, border, and `box-sizing`. See
  [[b3-layout-box-model]].
- **The rendering steps** — style, layout, paint, and where script runs between them. See
  [[b3-render-steps]] and [[b3-browser-event-loop]].
- **Layout thrashing** — why reading sizes after writing styles is expensive. See
  [[b3-layout-thrashing]].

## The intuition

Imagine a tape measure clipped to a box. Each time the browser finishes arranging the page for a
frame, it glances at the tape. If the reading is different from the last one it gave you, it
tells you the new number. If nothing changed, it stays quiet, however much else on the page moved.

Two things in that picture are exact. You are told the size **after layout**, so the number is
already correct and costs nothing to read. And you are told about **changes**, compared against
the last reported value, not about events. The analogy stops where your callback changes sizes
itself: the browser then has to measure again in the same frame, and it limits how far that can
go, as the internals section explains.

## Element Resize Detection {#b3-ro-element-resize}

**Element resize detection** means being notified when one particular element's dimensions
change, instead of when the window does. ResizeObserver is the platform API for it.

### The basic pattern

```js title="resize-basic.js"
const panel = document.createElement('div');
panel.style.cssText = 'width: 50%; padding: 10px; border: 2px solid; box-sizing: border-box';
panel.textContent = 'Resize the window or me';
document.body.append(panel);

const observer = new ResizeObserver((entries) => {
  for (const entry of entries) {
    const content = entry.contentBoxSize[0];
    const border = entry.borderBoxSize[0];
    console.log(
      `content ${Math.round(content.inlineSize)}x${Math.round(content.blockSize)},`,
      `border ${Math.round(border.inlineSize)}x${Math.round(border.blockSize)}`,
    );
  }
});

observer.observe(panel);
```

When this runs in a page, the first line appears right away without any resizing: like
IntersectionObserver, ResizeObserver delivers an **initial observation** for a rendered element,
reporting its current size. In a 1,000-pixel-wide document the first line would read something
like `content 476x18, border 500x42`: the border box is half the width, and the content box is
24 pixels narrower (10 px padding and 2 px border on each side). Every time the window or the
panel's text changes the size, another line appears. (Browser-only behaviour; the figures depend
on the window and font, so they are described rather than captured.)

### Logical sizes: inlineSize and blockSize

The size objects use **logical** dimensions. `inlineSize` is the size in the direction text
runs, and `blockSize` is the size in the direction lines stack. In horizontal writing (English,
Hindi, Arabic) that means width and height. In vertical writing modes (traditional Japanese,
for example) they swap. Writing your code in terms of inline and block sizes keeps it correct
for any writing mode; if you only support horizontal text, read them as width and height.

Each of `contentBoxSize`, `borderBoxSize` and `devicePixelContentBoxSize` is an **array** of
`ResizeObserverSize` objects. Today it always has exactly one element. It is an array because
the specification anticipates elements that are split into several fragments, such as text in a
multi-column layout, each with its own box. Read `[0]`.

The entry also has the older `contentRect` property, a `DOMRectReadOnly` of the content box.
Its `width` and `height` work in every supporting browser, but it predates the logical sizes and
has no border-box counterpart. New code should use the size arrays.

### Choosing the box to observe

The second argument to `observe` chooses which box triggers notifications:

```js title="observe-box.js"
const card = document.createElement('div');
document.body.append(card);
const ro = new ResizeObserver((entries) => console.log(entries.length));
ro.observe(card, { box: 'border-box' });
```

| `box` | Fires when this changes | Use it for |
|---|---|---|
| `'content-box'` (default) | Size inside padding and border | Laying out children, text measurement |
| `'border-box'` | Size including padding and border | Positioning popovers, matching outer dimensions |
| `'device-pixel-content-box'` | Content box in physical device pixels | Sizing a `<canvas>` backing store exactly |

The choice affects **when** you are called. If only the padding changes, the border box changes
but the content box may not, so a `'content-box'` observer stays silent. All three size arrays
are present on the entry regardless of which box you observed, but `devicePixelContentBoxSize`
is only supported in Chromium-based browsers and Firefox at the time of writing; check before
relying on it.

### Example: a canvas that stays sharp

A `<canvas>` has two sizes: the CSS size it occupies on the page, and the size of its pixel
buffer (`canvas.width` and `canvas.height`). If the buffer is smaller than the number of physical
pixels it covers, drawings look blurry on high-density screens. The precise fix is to match the
buffer to the device-pixel size of the content box:

```js title="crisp-canvas.js"
const canvas = document.createElement('canvas');
canvas.style.cssText = 'width: 100%; height: 200px; display: block';
document.body.append(canvas);
const ctx = canvas.getContext('2d');

function draw() {
  ctx.clearRect(0, 0, canvas.width, canvas.height);
  ctx.lineWidth = 2;
  ctx.strokeRect(10, 10, canvas.width - 20, canvas.height - 20);
}

const observer = new ResizeObserver(([entry]) => {
  const dp = entry.devicePixelContentBoxSize?.[0];
  const width = dp ? dp.inlineSize
    : Math.round(entry.contentBoxSize[0].inlineSize * devicePixelRatio);
  const height = dp ? dp.blockSize
    : Math.round(entry.contentBoxSize[0].blockSize * devicePixelRatio);
  if (canvas.width !== width || canvas.height !== height) {
    canvas.width = width;   // resizing the buffer clears it, so redraw afterwards
    canvas.height = height;
    draw();
  }
});

try {
  observer.observe(canvas, { box: 'device-pixel-content-box' });
} catch {
  observer.observe(canvas); // browsers without device-pixel-content-box support
}
```

The callback prefers the exact device-pixel size and falls back to multiplying the CSS size by
`devicePixelRatio`, which can be off by a pixel because of rounding. It only touches the buffer
when the size actually changed, since assigning `canvas.width` clears the drawing. Changing the
buffer does not change the element's CSS size (that is fixed by the style), so this callback
does not trigger itself again.

### Example: a component that adapts to its container

```js title="container-aware.js"
const card = document.createElement('article');
card.innerHTML = '<img alt=""><div class="body">Product details</div>';
document.body.append(card);

const layoutObserver = new ResizeObserver((entries) => {
  for (const entry of entries) {
    const width = entry.contentBoxSize[0].inlineSize;
    entry.target.classList.toggle('card--wide', width >= 480);
  }
});
layoutObserver.observe(card);
```

Toggling a class here changes styling based on the card's own width, which works wherever the
card is placed. Today, for pure styling, a CSS container query (`container-type: inline-size`
and `@container (min-width: 480px)`) does this without script and is preferable. ResizeObserver
remains the tool when the response is **behaviour** rather than style: choosing how many chart
ticks to draw, switching a toolbar into an overflow menu, computing how many virtualized rows fit
(see [[b4-virtualization]]), or telling a third-party map library to recalculate its viewport.

> [!TIP] One observer, many elements
> Like the other observers, one ResizeObserver can watch many elements, and entries for all of
> them arrive in one callback. A shared observer with a `WeakMap` from element to handler is a
> common pattern in component libraries.

### Cleanup

`observer.unobserve(element)` stops watching one element, and `observer.disconnect()` stops all
of them. In a React component, create the observer in an effect and disconnect in the cleanup
(see [[b4-effect-cleanup]] and [[b4-measuring-dom]]). An element that is removed from the
document but still observed reports a size of zero once, and is not collected while you keep a
reference to it, so disconnect when the owning component unmounts.

## How it works internally

ResizeObserver is defined in the W3C Resize Observer specification and plugs into the HTML
"update the rendering" step, **after style and layout and before paint**. Each observed element
keeps a record of the last size it reported. Every frame the browser runs this loop:

```mermaid title="Resize observation inside one frame"
flowchart TD
  A["Style and layout done"] --> B["Gather elements whose observed box changed, at depth > shallowest delivered"]
  B --> C{"Any found?"}
  C -- "yes" --> D["Deliver callbacks"]
  D --> E["Recalculate style and layout"]
  E --> B
  C -- "no" --> F{"Skipped deeper-blocked changes?"}
  F -- "yes" --> G["Fire 'ResizeObserver loop' error event"]
  F -- "no" --> H["Paint"]
  G --> H
```

Gathering compares each observed element's current box with its last reported size. Elements
that changed produce entries, and the callbacks run **synchronously inside the rendering step**,
before the frame is painted. That timing is the point of the design: if your callback adjusts
the layout, for example by choosing a different number of columns, the user never sees an
intermediate frame with the wrong layout.

Because callbacks can change sizes, the browser recalculates layout and gathers again. To make
sure this terminates, each pass only accepts elements that are **deeper in the DOM tree** than
the shallowest element processed in the previous pass. A change at the same depth or shallower is
held over. Since a tree has finite depth, the loop always ends. If anything was held over, the
browser fires an `error` event on `window` with the message
`ResizeObserver loop completed with undelivered notifications.` (older Chromium versions said
`ResizeObserver loop limit exceeded`). The held-over notifications are delivered in the next
frame.

That error is not thrown into your code and does not stop the page; it surfaces in error
monitoring tools and in some test runners. It means "a callback changed the size of an element
at or above the depth being processed", and it is worth fixing because the layout took an extra
frame to settle.

### Avoiding resize loops

The common cause is a callback that changes the size of the element it observes:

```js title="loop-bug.js"
const box = document.createElement('div');
document.body.append(box);
new ResizeObserver(([entry]) => {
  // Bug: each new width changes the width again.
  box.style.width = `${entry.contentBoxSize[0].inlineSize + 1}px`;
}).observe(box);
```

Every pass changes the observed element itself, so the browser holds it over and reports the loop
error every frame. The fixes depend on intent:

- **Change something else.** Adjust children (deeper elements, which are allowed) or styles
  that do not affect the observed box.
- **Make the change converge.** Only write when the computed target value differs from the
  current one, so the second pass is a no-op.
- **Defer it deliberately.** If a change to a shallower element is unavoidable, schedule it with
  `requestAnimationFrame`, accepting a one-frame delay in exchange for no loop error.

## In real systems

- **Charts and maps**: charting libraries such as ECharts and Chart.js (with its `responsive`
  option) watch their container and redraw at the new size.
- **Virtualized lists and grids** recompute visible rows when the scroll container changes size.
- **Auto-growing text areas and chat inputs** respond to the content height.
- **Overflow menus**: toolbars measure available width and move items into a "More" menu.
- **Embedded iframes** report their content height to the parent page with `postMessage` so the
  frame can be resized to fit.
- **Sticky headers and layout offsets**: measuring a header's height to set a CSS custom
  property used elsewhere.

## Trade-offs and alternatives

| Approach | Detects | Cost | Notes |
|---|---|---|---|
| `window` `resize` event | Viewport changes only | Fires often during drags | Misses element-level changes |
| Polling `offsetWidth` | Anything, eventually | Forced layout on every poll | Wasteful and delayed |
| CSS container queries | Container size, for styles | None in script | Prefer for pure styling |
| ResizeObserver | Element box changes | Per-frame comparison of observed boxes | Script behaviour based on size |

ResizeObserver does not tell you *why* the size changed, and it does not report position changes:
an element that moves without resizing produces nothing. For position or visibility, use
[[b3-intersection-observer]]; for DOM structure, [[b3-mutation-observer]].

## Common mistakes

**Calling `getBoundingClientRect()` in the callback.** The entry already has the sizes. A fresh
layout read is usually free here (layout is current), but if your callback has already written
styles, the read forces another layout.

**Changing the observed element's size in its own callback.** Produces the loop error and an
extra frame. Change children or converge.

**Assuming `contentRect` includes padding.** It is the content box. Use `borderBoxSize` for the
outer size.

**Debouncing the observer to "reduce events".** The browser already reports at most once per
frame per element. Debouncing (see [[b1-debounce]]) only makes sense for expensive work like a
network request, and it reintroduces the visible intermediate frames that the observer's timing
avoids.

**Forgetting the initial observation.** The callback runs once soon after `observe()`. Code that
assumes "callback means the user resized something" will misfire.

## Interview perspective

**"Why not use `window.onresize`?"** It fires for the viewport only; element sizes change for many
other reasons. ResizeObserver reports per element, after layout, once per frame.

**"Where in the frame does the callback run, and why does that matter?"** After layout and
before paint, inside the rendering step. Size-dependent layout changes made in the callback appear
in the same frame, avoiding flicker.

**"What is the 'ResizeObserver loop' error?"** Explain the depth rule: each pass only processes
elements deeper than the previous pass's shallowest; changes that violate it are deferred and
reported as an error event. Fix by not resizing the observed element or ancestors in the callback.

## Practice

1. Build a "responsive table" component that switches to a stacked card layout below 500px of
   its own width, first with ResizeObserver, then with a container query. Compare the code.
2. Make a `<textarea>` that reports its height to a status line as the user types, using
   `borderBoxSize`.
3. Reproduce the loop error in a scratch page, read it in the console, then fix it two different
   ways.

```quiz
Q: A sidebar collapses, making a chart's container 200px wider. The window size did not change. Which API notifies the chart?
- [ ] The window `resize` event
- [ ] A MutationObserver on the container with `attributes: true`
- [x] A ResizeObserver on the container
- [ ] An IntersectionObserver on the container
> Only ResizeObserver reports changes to an element's own box. The window did not resize, and the
> container's attributes did not change — its size changed through layout — so MutationObserver
> sees nothing. IntersectionObserver reports visibility crossings, not sizes.
```

```quiz
Q: Why does the browser fire "ResizeObserver loop completed with undelivered notifications"?
- [ ] The callback threw an exception
- [ ] More than 1,000 elements are being observed
- [x] A callback changed the size of an element that is not deeper than those already processed this frame
- [ ] The observed element was removed from the DOM
> To guarantee termination, each re-gather only accepts elements deeper than the shallowest one
> delivered in the previous pass. A size change at the same depth or shallower is deferred to the
> next frame and reported with this error event.
```

## Quick revision {#quick-revision}

- `new ResizeObserver((entries, observer) => …).observe(el, { box })`; `unobserve`,
  `disconnect`.
- `box`: `'content-box'` (default), `'border-box'`, `'device-pixel-content-box'`.
- Entry: `target`, `contentBoxSize[0]`, `borderBoxSize[0]`, `devicePixelContentBoxSize[0]`
  (`inlineSize`/`blockSize`), legacy `contentRect`.
- Initial observation after `observe()` for a rendered element.
- Runs in "update the rendering" after layout, before paint; callbacks are synchronous there.
- Re-gathers with a depth rule; violations → `error` event "ResizeObserver loop completed with
  undelivered notifications", delivered next frame.
- Do not resize the observed element in its own callback; no need to debounce for frequency.
- Container queries for styling; ResizeObserver for behaviour.

## Key takeaways {#key-takeaways}

- ResizeObserver reports changes to an element's own box, which the window `resize` event cannot.
- The sizes in the entry are computed after layout, so reading them is cheap and correct.
- Choose the observed box deliberately; device-pixel sizes exist for sharp canvases.
- Callbacks run before paint, so size-driven layout changes land in the same frame.
- The depth rule keeps the loop finite; the loop error means a callback resized something it
  should not have.
- Prefer CSS container queries for pure styling, and disconnect observers when components unmount.
