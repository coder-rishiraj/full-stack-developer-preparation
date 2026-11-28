---
summary: After the first paint, every change to the page makes the browser redo part of its rendering pipeline. You will learn which changes cost a reflow (layout), which only a repaint, and which can skip both and run on the compositor — and how to avoid forcing layout from JavaScript.
difficulty: intermediate
minutes: 35
objectives:
  - Explain the difference between reflow, repaint and composite-only updates
  - Classify common CSS property changes by the pipeline stages they trigger
  - Identify JavaScript reads that force synchronous layout, and explain why
  - Debug layout thrashing by batching reads before writes
  - Choose animation properties that stay off the main thread
---

## Introduction

In [[b3-interview-rendering-path]] you followed the browser from bytes to the first frame: style, layout, paint, composite. That pipeline does not stop after load. Whenever the page changes — a class is toggled, text is inserted, the window is resized — the browser decides which stages are now out of date and runs them again before the next frame.

Two words describe the expensive cases. A **reflow** (Chromium and the specs say **layout**) is recomputing the size and position of boxes. A **repaint** is redrawing boxes whose appearance changed but whose geometry did not. A third, cheaper case — **composite-only** — moves or fades already-painted layers without either.

The interview question "What triggers reflow vs repaint?" checks two things: whether you know which kind of change costs what, and whether you know the trap that makes code slow without anyone noticing — **forced synchronous layout**. Both matter on real pages: a smooth 60 frames per second gives the browser about 16.7 ms per frame for everything, including your JavaScript.

## Before you start

- **The rendering pipeline** — style, layout, paint, composite. See [[b3-interview-rendering-path]].
- **The box model** — content, padding, border, margin. See [[b3-layout-box-model]].
- **DOM APIs** — `querySelector`, `classList`, `style`, and reading properties like `offsetHeight`.

## The intuition

Imagine a newspaper laid out in columns. Changing the colour of one headline means repainting that headline — nothing else moves. Making that headline one line longer pushes every article below it down the column, and maybe into the next page: the whole layout must be recomputed and then repainted. Sliding a printed sticker across the page moves something already printed without re-laying-out or re-printing anything.

Those are repaint, reflow, and composite. The analogy stops at one point: the browser is lazy. It does not reflow the moment you change something; it marks the layout "dirty" and waits until it must — normally right before the next frame. The trouble starts when your code forces it to work earlier.

## Which changes trigger what

The cost of a change depends on the earliest pipeline stage it invalidates. Everything after that stage must run too.

```mermaid title="Three update paths"
flowchart LR
  S["Style"] --> L["Layout"] --> P["Paint"] --> C["Composite"]
  W["width, top, font-size, DOM insert"] -.-> L
  K["color, background, box-shadow"] -.-> P
  T["transform, opacity"] -.-> C
```

### Reflow (layout) triggers

Anything that can change the geometry of a box triggers layout, then paint, then composite. See [[b3-reflow-triggers]].

- **Box geometry properties:** `width`, `height`, `padding`, `margin`, `border-width`, `top`/`left` on positioned elements, `display`, `position`, `float`.
- **Text and fonts:** `font-size`, `font-family`, `line-height`, changing text content, a web font finishing loading.
- **DOM structure:** adding, removing or moving elements; toggling a class that changes any of the above.
- **Environment:** resizing the window, changing the zoom, rotating a phone.
- **Content loading:** an image without `width`/`height` arriving and taking up space.

Layout is not always global. Browsers try to limit it to the affected subtree, and `contain: layout` lets you promise that an element's insides do not affect the outside. But a change high in the tree, or in a parent sized by its children, can ripple through much of the page.

### Repaint-only triggers

Properties that change how a box looks but not its size or position skip layout: `color`, `background-color`, `background-image`, `border-color`, `outline`, `box-shadow`, `visibility`, `text-decoration`. The browser re-records paint for the affected area and re-rasterises it. Repaint is cheaper than reflow but not free: a large `box-shadow` or a `filter: blur()` across a full-screen area can be expensive to paint. See [[b3-repaint-triggers]].

### Composite-only changes

If an element is on its own **compositor layer**, changing `transform` or `opacity` only changes how that layer is drawn into the final frame. No layout, no repaint. Crucially, the compositor runs on its own thread, so these animations can keep running smoothly even while the main thread is busy with JavaScript. See [[b3-transform-opacity-compositing]] and [[b3-compositor-layers]].

| Change | Layout | Paint | Composite |
|---|---|---|---|
| `el.style.width = '200px'` | Yes | Yes | Yes |
| Insert a `<li>` into a list | Yes | Yes | Yes |
| `el.style.color = 'red'` | No | Yes | Yes |
| `el.style.boxShadow = '…'` | No | Yes | Yes |
| `el.style.transform = 'translateX(50px)'` (layered) | No | No | Yes |
| `el.style.opacity = 0.5` (layered) | No | No | Yes |

The exact list of which property triggers what varies a little between engines and versions; check the Performance panel rather than memorising a table.

> [!NOTE] `visibility` vs `display`
> `visibility: hidden` keeps the element's box, so toggling it is a repaint. `display: none` removes the box, so toggling it is a reflow of everything around it.

## How it works internally: dirty bits and forced layout

When you write `el.style.width = '200px'`, the browser does not lay out the page immediately. It marks the style and layout as **dirty** and returns. If you make ten more changes, they all accumulate. Before the next frame, the browser runs style and layout once for all of them. This batching is why plain DOM writes are cheaper than people expect.

But some JavaScript reads need an up-to-date layout to return a correct answer. Reading `el.offsetHeight` after changing its width must reflect the new width. So the browser has to stop and run style and layout **right now**, synchronously, in the middle of your script. That is a **forced synchronous layout** (also called forced reflow).

Properties and methods that can force layout include:

- `offsetWidth`, `offsetHeight`, `offsetTop`, `offsetLeft`, `offsetParent`
- `clientWidth`, `clientHeight`, `clientTop`, `clientLeft`
- `scrollWidth`, `scrollHeight`, `scrollTop`, `scrollLeft`
- `getBoundingClientRect()`, `getClientRects()`
- `getComputedStyle(el)` property reads (for layout-dependent values)
- `window.innerWidth`/`innerHeight`, `scrollTo()`, `el.focus()` and `scrollIntoView()`

A read only forces layout if something is dirty. Reading `offsetHeight` twice in a row with no write between costs one layout at most.

## Worked example: layout thrashing

The real performance bug is alternating reads and writes in a loop. Each write dirties layout; each following read forces it. This is **layout thrashing**. The code below was not run for this lesson (it needs a page); it illustrates the pattern described in [[b3-layout-thrashing]].

```js title="thrash.js (slow)"
const boxes = document.querySelectorAll('.box');

// Each iteration: read (forces layout because the previous write dirtied it),
// then write (dirties layout again). N boxes → N forced layouts.
for (const box of boxes) {
  const width = box.parentElement.offsetWidth;   // read
  box.style.width = width / 2 + 'px';            // write
}
```

With 500 boxes this can force 500 layouts in one task. The fix is to separate the two phases: do all the reads, then all the writes.

```js title="batched.js (fast)"
const boxes = [...document.querySelectorAll('.box')];

// Phase 1: read everything while layout is clean — at most one layout.
const widths = boxes.map((box) => box.parentElement.offsetWidth);

// Phase 2: write everything; layout runs once, before the next frame.
boxes.forEach((box, i) => {
  box.style.width = widths[i] / 2 + 'px';
});
```

The second version does exactly the same work but lets the browser lay out once. When reads and writes come from different components that you cannot reorder by hand, schedule writes in `requestAnimationFrame` so they run together just before the frame, or use a small read/write scheduler. See [[b3-raf-measure-layout]] and [[b3-interview-layout-thrashing]].

In the Performance panel, thrashing shows as many purple "Layout" blocks inside one task, each marked with a warning "Forced reflow is a likely performance bottleneck", and a call stack pointing at the line that read the property.

### Animating the right properties

The same reasoning chooses animation properties. Animating `left` from `0` to `300px` triggers layout and paint on every frame, on the main thread. Animating `transform: translateX(300px)` gives the same visual movement through the compositor alone.

```css title="slide.css"
/* Costly: layout + paint every frame */
.panel-slow { position: relative; transition: left 300ms; }
.panel-slow.open { left: 300px; }

/* Cheap: compositor only, keeps running if the main thread is busy */
.panel-fast { transition: transform 300ms; will-change: transform; }
.panel-fast.open { transform: translateX(300px); }
```

`will-change: transform` hints that the element should get its own layer in advance, avoiding a repaint when the animation starts. Use it on elements that really animate; every layer costs GPU memory.

```quiz
Q: Which change can usually be handled without layout or paint?
- [ ] Changing `margin-left` from 0 to 20px
- [ ] Changing `background-color`
- [x] Changing `transform` on an element with its own compositor layer
- [ ] Changing `font-size`
> Transforms on a layered element only change how the compositor draws that layer. Margin and font size change geometry (layout); background colour changes appearance (paint).

Q: Why does reading `el.offsetHeight` right after `el.style.padding = '20px'` cost more than reading it before the write?
- [ ] `offsetHeight` always triggers a full page reload
- [x] The write marks layout dirty, so the read forces the browser to run layout synchronously to return a correct value
- [ ] Inline styles are slower than class names
- [ ] Reads are always asynchronous
> Writes are batched and cheap until something needs the result. A geometry read after a write must be accurate, so the browser runs layout immediately, inside your script.
```

## In real systems

Virtual-DOM frameworks such as React batch DOM writes during commit, which avoids the most obvious thrashing — but code in `useLayoutEffect` or a ref callback that reads `getBoundingClientRect()` after writes can still force layout. Virtualised lists keep the number of DOM nodes small so each layout is cheap. Skeleton screens and fixed `width`/`height` (or `aspect-ratio`) on images prevent late content from reflowing the page, which is what the **Cumulative Layout Shift (CLS)** metric measures. `content-visibility: auto` lets the browser skip layout and paint for off-screen sections until they approach the viewport.

## Trade-offs and alternatives

Promoting everything to its own layer to "make it composite-only" backfires: each layer costs memory and compositing time, and too many layers slow the page down. Composite-only animation also limits what you can animate — you cannot animate a box's real size with `transform: scale` without distorting its contents, so some animations (accordions, for example) need layout or a technique such as FLIP (measure First and Last positions, Invert with a transform, Play). Sometimes a single reflow is fine; the goal is avoiding repeated or forced reflows in hot paths, not avoiding layout altogether.

## Common mistakes

> [!MISTAKE] "Every DOM write causes a reflow"
> Writes only mark layout dirty. Layout runs once before the next frame — unless a read forces it earlier. The cost comes from the read-after-write pattern, not from writes on their own.

**Using `top`/`left` for animation.** These trigger layout on every frame. Use `transform`.

**Forgetting image dimensions.** An image without size attributes has zero height until it loads, then pushes content down — a reflow and a visible layout shift.

**Reading layout in a scroll handler, then writing.** Scroll handlers run often; a read-write pair in each one thrashes. Read once, write in `requestAnimationFrame`.

**Overusing `will-change`.** Applying it to many elements wastes memory; add it shortly before an animation and remove it afterwards where practical.

## Interview perspective

> [!INTERVIEW] A strong answer
> "A reflow — layout — happens when geometry may change: size, position, fonts, DOM structure, viewport. A repaint happens when only appearance changes, like colour or shadow. `transform` and `opacity` on a layer can skip both and run on the compositor thread. The browser batches changes, so the real danger is forced synchronous layout: reading `offsetHeight` or `getBoundingClientRect()` after a write. In loops that becomes layout thrashing; the fix is to batch reads, then writes, or schedule writes with `requestAnimationFrame`."

Likely follow-ups: *Is `visibility: hidden` a reflow?* (No — repaint; the box remains.) *How would you find a forced reflow?* (Performance panel warnings with stack traces.) *Why do `transform` animations stay smooth when JavaScript is busy?* (The compositor thread can produce frames without the main thread.)

## Practice

1. Classify these as reflow, repaint or composite: `outline-color`, `border-width`, `opacity`, `textContent` change, `scrollTop` read after a write.
2. Rewrite a loop that sets each card's height to match its tallest sibling so it forces at most one layout.
3. Record a Performance profile of a page with an animated sidebar and confirm whether the animation triggers layout.
4. Explain why changing a parent's `font-size` can be more expensive than changing a leaf element's `width`.

## Quick revision {#quick-revision}

- Pipeline: style → layout → paint → composite; a change re-runs from the earliest stage it affects.
- Reflow (layout): geometry — size, position, fonts, text, DOM changes, viewport resize.
- Repaint: appearance only — colour, background, shadow, outline, `visibility`.
- Composite-only: `transform`, `opacity` on a layered element; runs on the compositor thread.
- Writes are batched; reads like `offsetHeight`, `getBoundingClientRect()`, `getComputedStyle` force layout if dirty.
- Layout thrashing: read/write alternation in a loop. Fix: read all, then write all; use `requestAnimationFrame`.
- Set image dimensions; use `contain` and `content-visibility` to limit layout scope.

## Key takeaways {#key-takeaways}

- Reflow recomputes geometry and is followed by repaint; repaint redraws appearance without moving boxes.
- `transform` and `opacity` animations can avoid both and keep running when the main thread is busy.
- Browsers are lazy about layout; your code makes it expensive by reading geometry right after writing it.
- Batch reads before writes, and measure with the Performance panel instead of trusting memorised lists.
