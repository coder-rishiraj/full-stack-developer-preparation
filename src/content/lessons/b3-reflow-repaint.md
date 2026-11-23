---
summary: Reflow (re-running layout) and repaint (re-drawing pixels) are the two kinds of rendering work a page pays for every time something changes after load. You will learn the three cost tiers of a change, which CSS properties and DOM operations land in each, how the browser batches the work, and how to keep updates in the cheapest tier.
difficulty: intermediate
minutes: 40
objectives:
  - Classify a style or DOM change as composite-only, repaint, or reflow plus repaint
  - Explain how browsers batch invalidations and what forces them to run early
  - List the DOM APIs that force synchronous layout and the operations that trigger repaint
  - Predict the scope of a reflow from the layout mode and containment of the changed element
  - Use DevTools to confirm which stages a change runs
---

## Introduction

The first render of a page builds everything from scratch: style, layout, paint, composite (see [[b3-critical-rendering-path]]). After that, a page is never static. A menu opens, a counter ticks, a list grows, the window is resized. Each change has to be reflected on screen, and the browser's goal is to redo as little of the pipeline as possible.

Two words describe the redo work. **Reflow** means running layout again for some part of the page, because a geometry-affecting value changed. **Repaint** means recording and rasterizing drawing commands again for some area, because what that area looks like changed. A third kind of update, **composite-only**, needs neither: the browser reuses existing pixels and only changes how layers are combined.

Knowing which tier a change falls into is one of the most practical performance skills in front-end work. Moving an element with `left` instead of `transform` can be the difference between smooth motion and a stutter; reading `offsetHeight` in the wrong place can turn one layout into a hundred.

## Before you start

- **Layout** — what reflow recomputes. See [[b3-layout]].
- **Paint** — what repaint redraws. See [[b3-paint]].
- **Compositing** — the stage composite-only changes go straight to. See [[b3-compositing]].
- **The event loop's rendering step** — when the browser normally does this work. See [[b3-browser-event-loop]].

## The intuition: three cost tiers

Think of a printed brochure being revised. Changing the colour of a heading means reprinting one page: that is a **repaint**. Making a paragraph longer means text moves onto the next page, the page numbers shift, and the table of contents changes: that is a **reflow**, and it is followed by reprinting every page that moved. Sliding a sticker across the cover means nobody reprints anything: that is **composite-only**.

```mermaid title="Which stages a change re-runs"
flowchart LR
  S["Style recalc"] --> L["Layout"] --> P["Paint + raster"] --> C["Composite"]
  W["width, font-size, DOM insert"] -.-> S
  K["color, background, box-shadow"] -.-> S
  T["transform, opacity on a layer"] -.-> C
```

| Tier | Runs | Typical properties | Relative cost |
|---|---|---|---|
| Composite-only | Composite (sometimes style) | `transform`, `opacity` on a layered element | Lowest |
| Repaint | Style, paint, raster, composite | `color`, `background-color`, `background-image`, `border-color`, `box-shadow`, `outline`, `visibility` | Medium, proportional to area |
| Reflow + repaint | Style, layout, paint, raster, composite | `width`, `height`, `padding`, `margin`, `border-width`, `top`/`left`, `font-size`, `font-family`, `line-height`, `display`, `position`, text content, adding or removing nodes | Highest, proportional to how far it spreads |

Reflow almost always implies repaint, because boxes that moved must be redrawn in their new places. Repaint does not imply reflow: changing a colour cannot move anything. Note also that changing `transform` or `opacity` on an element that is not yet layered may cause a repaint of the area while the browser promotes it; once layered, further changes are composite-only.

## How the browser batches work

Browsers are lazy on purpose. A style write does not run layout. It records the new value and sets flags: this element needs style recalculation; after recalculation, if a geometry-affecting value changed, this box needs layout and its ancestors have a child needing layout; if a visual value changed, this region needs paint.

The flags are processed in the **rendering step** of the event loop, which normally runs once per display frame, after tasks and microtasks and after `requestAnimationFrame` callbacks (see [[b3-raf]]). So this code causes one layout and one paint, not three of each:

```js title="batched-writes.js"
// Runs in a browser page.
const card = document.querySelector('.card');
card.style.width = '320px';     // flags layout
card.style.padding = '24px';    // flags layout again (same flag)
card.style.color = 'navy';      // flags paint
// Nothing has been computed yet. At the next frame:
// style recalc -> layout -> paint -> composite, once.
```

The batching breaks when JavaScript needs an up-to-date answer before the frame. Reading `card.offsetHeight` after those writes forces the browser to perform style recalculation and layout **synchronously**, right in the middle of the script. That is a **forced synchronous layout**. It is not a bug by itself; it becomes one when it happens repeatedly, which is [[b3-layout-thrashing]].

Repaint can also be forced, but rarely in practice: almost no JavaScript API waits for paint. Reading pixel data from a canvas or calling some screenshot-like APIs can, but ordinary DOM code cannot force paint the way it forces layout.

## What Triggers Reflow {#b3-reflow-triggers}

**Reflow triggers** are the changes and reads that make the browser run layout again. They fall into two groups: changes that **invalidate** layout (they mark it dirty, so it will run at the next frame) and reads that **force** layout (they make a dirty layout run immediately).

### Changes that invalidate layout

- **Geometry properties.** Anything that feeds the box model or placement: `width`, `height`, `min-*`/`max-*`, `padding`, `margin`, `border-width`, `box-sizing`, `top`/`right`/`bottom`/`left`, `position`, `float`, `display`, `flex-*`, `grid-*`, `gap`, `overflow`, `vertical-align`.
- **Text metrics.** `font-size`, `font-family`, `font-weight`, `line-height`, `letter-spacing`, `white-space`, `word-break`, `text-transform`. A web font finishing loading also triggers reflow for text using it, because glyph widths change (see [[b3-font-loading-render]]).
- **DOM structure and content.** `appendChild`, `insertBefore`, `remove`, `replaceChildren`, setting `textContent` or `innerHTML`, changing an image's `src` when its size is not reserved.
- **Class or attribute changes** that cause any of the above through selectors. Toggling a class on `<body>` can change the computed style of every element, and therefore relayout everything.
- **Environment changes.** Resizing the window or rotating the device, changing zoom, or a scrollbar appearing (which narrows the content area).

### Reads that force layout

These return geometry, so they must be up to date. If layout is dirty, reading them runs style and layout on the spot:

| Category | Members |
|---|---|
| Element box metrics | `offsetTop`, `offsetLeft`, `offsetWidth`, `offsetHeight`, `offsetParent`, `clientTop`, `clientLeft`, `clientWidth`, `clientHeight` |
| Scroll metrics | `scrollTop`, `scrollLeft`, `scrollWidth`, `scrollHeight`, and calling `scrollBy`, `scrollTo`, `scrollIntoView` |
| Rectangles | `getBoundingClientRect()`, `getClientRects()` |
| Computed style | `getComputedStyle(el)` property reads that depend on layout (for example `width` of an `auto`-width element); in practice treat any read as potentially forcing |
| Text and focus | `innerText` (layout-aware, unlike `textContent`), `focus()` (may scroll into view) |
| Window | `window.innerWidth`, `innerHeight`, `scrollX`, `scrollY` |
| Ranges | `Range.getBoundingClientRect()`, `getClientRects()` |

Paul Irish maintains a well-known list of "what forces layout" for Chromium; the exact set differs a little between engines.

### How far a reflow spreads

The cost of a reflow is roughly the number of boxes the engine has to revisit. That depends on where the change happens:

- A change inside an **absolutely positioned** element usually stays inside it, because it does not affect its siblings' positions.
- A change to a **block in normal flow** can move every later sibling and resize ancestors whose height is `auto`.
- A change to a **flex item or grid cell** can resize its siblings, since they share the container's space (see [[b3-layout-flex-grid]]).
- A change to a **table cell** in an `auto`-layout table can change column widths for the whole table.
- A change of **root-level font size or a global class** can reflow the entire document.
- An element with `contain: layout` (or `contain: content`/`strict`) acts as a **layout boundary**: its inside cannot affect the outside, so reflow stops there (see [[b3-contain-property]]).

## What Triggers Repaint {#b3-repaint-triggers}

**Repaint triggers** are changes that alter what pixels look like without (necessarily) changing geometry. They make the browser re-record drawing commands for the affected area and re-rasterize the tiles it covers.

The common triggers are:

- **Colour and fill:** `color`, `background-color`, `background-image`, `background-position`, `background-size`, `border-color`, `border-style`, `outline`, `text-decoration`, `caret-color`.
- **Effects that are painted:** `box-shadow`, `text-shadow`, `border-radius`, and on elements without their own layer, `filter`, `clip-path`, `mask`, `mix-blend-mode`.
- **Visibility:** `visibility: hidden` and back. The box stays (no reflow), but its pixels appear or disappear. `display: none` is different: it removes the box, so it triggers reflow (see [[b3-display-none-visibility]]).
- **Opacity and transform without a layer:** the first change may repaint while the element is promoted, or repaint its group if the browser chooses not to promote it.
- **Content updates that keep size:** an image swapped for another with the same reserved dimensions, a canvas being drawn into (the canvas's own content repaints), a `:hover` or `:focus` style that only changes colours.
- **Scrolling** content that cannot be composited, such as an element with a `background-attachment: fixed` background, or a scroll container the browser could not promote.
- **Every reflow**, for the areas whose boxes moved or resized.

Repaint cost depends on **area × complexity**. A colour change on a 20-pixel icon is negligible. The same change on a full-screen panel with a large blurred shadow can take several milliseconds on a phone. The damage area is often larger than the element: shadows extend it, and an `opacity` or `filter` change on a non-layered ancestor forces repaint of its whole subtree (see [[b3-paint-optimization]]).

To see repaint triggers in action, enable **Rendering → Paint flashing** in Chromium DevTools: every repainted rectangle flashes green. Hovering over a button that only changes colour should flash only the button. If the whole page flashes, some ancestor-level change is widening the damage.

## Worked example: one hover, three implementations

A product card should lift slightly and become more prominent on hover. Here are three implementations, one in each tier:

```css title="card-hover.css"
/* 1. Reflow + repaint: margin changes geometry, neighbours shift. */
.card-a:hover { margin-top: -4px; border-width: 2px; }

/* 2. Repaint only: colours and shadow change, nothing moves. */
.card-b:hover { background: #f8fafc; box-shadow: 0 8px 24px rgb(0 0 0 / 0.2); }

/* 3. Composite only: the card moves as a texture; the shadow layer fades. */
.card-c { transition: transform 150ms; }
.card-c:hover { transform: translateY(-4px); }
.card-c::after { /* pre-painted shadow, see the paint lesson */
  content: ''; position: absolute; inset: 0; box-shadow: 0 8px 24px rgb(0 0 0 / 0.2);
  opacity: 0; transition: opacity 150ms;
}
.card-c:hover::after { opacity: 1; }
```

In a Performance trace with a grid of cards, version 1 shows a Layout event on every hover that touches the hovered card's row and every row after it in normal flow, followed by Paint. Version 2 shows Paint and Raster for the card's area, including the shadow's blur radius. Version 3, once the card and pseudo-element are layered, shows mainly composite work. (These descriptions follow from how the engines work; exact timings depend on the device and were not measured here.) `.card-c` also needs `position: relative` for the pseudo-element; it is omitted for brevity.

## In real systems

Frameworks reduce reflow counts by batching. React batches state updates within an event (and, since React 18, across promises and timeouts too) and commits DOM changes in one pass, so the browser sees a burst of writes and lays out once. It does not prevent forced layouts: a `useLayoutEffect` that measures with `getBoundingClientRect()` runs right after the DOM commit and forces layout synchronously, which is often what you want for measuring, but costly if every list row does it.

`ResizeObserver` and `IntersectionObserver` are the standard way to react to geometry without forcing layout: their callbacks run after the browser has already done layout in the rendering step (see [[b3-resize-observer]] and [[b3-intersection-observer]]). Resize handlers that read layout should be throttled to once per frame with `requestAnimationFrame`.

## Trade-offs and alternatives

Not every reflow is worth avoiding. An accordion opening should push the following content down; animating its `height` costs reflow per frame, while a transform-based alternative is more complex and may not move surrounding content naturally. Options include animating `grid-template-rows` from `0fr` to `1fr` (still reflow, but browser-driven), animating a `transform` for the motion and setting final height once, or accepting the cost for small elements. The aim is to make expensive work rare and contained, not to eliminate it.

## Common mistakes

> [!MISTAKE] "Reflow" and "repaint" used as if they were the same
> They are separate stages with different triggers. A colour change repaints without reflow; a width change reflows and then repaints. Mixing them up leads to fixes that target the wrong stage.

- **Toggling a class on `<body>` or `<html>` to change one component.** Style recalc touches every element and may reflow the page. Scope classes to the component.
- **Using `display: none` to hide something that will reappear immediately.** It reflows twice. For quick toggles, `visibility` or `opacity` keep the layout stable.
- **Measuring in a scroll handler and then writing styles.** Each event forces layout. Read once per frame and write after.
- **Not reserving image space.** Images without `width`/`height` attributes (or `aspect-ratio`) reflow when they load, also causing layout shift.

## Interview perspective

Expect "what is the difference between reflow and repaint, and which is more expensive?" A good answer defines both, explains that reflow usually implies repaint but not the reverse, and adds the composite-only tier with `transform` and `opacity`. Then give examples in each tier.

The follow-up is often "which JavaScript operations force a reflow?" Name the geometry getters, `getComputedStyle`, `getBoundingClientRect`, `scrollTop`, and `focus()`, and explain that they only force work if layout is dirty. Strong candidates mention containment and observers as ways to limit or avoid the cost.

```quiz
Q: Which change can be applied without running layout or paint, assuming the element is already on its own layer?
- [ ] `visibility: hidden`
- [ ] `background-color: red`
- [x] `opacity: 0.5`
- [ ] `padding: 0`
> Opacity is applied by the compositor to existing layer pixels. `visibility` and
> `background-color` change pixels, so they repaint; `padding` changes geometry, so it reflows
> and repaints.
```

```quiz
Q: A script sets `el.style.width = '200px'` and immediately reads `el.offsetWidth`. What happens?
- [x] The browser runs style and layout synchronously so the read returns the new width
- [ ] The read returns the old width until the next frame
- [ ] The browser throws because layout is pending
- [ ] Nothing extra happens; reads never trigger layout
> Geometry reads must reflect current styles, so a pending layout is performed immediately. That is
> a forced synchronous layout; it is fine once but expensive when repeated in a loop.
```

## Practice

1. Classify each into composite-only, repaint, or reflow: changing `letter-spacing`, `outline-color`, `transform: rotate()`, `textContent`, `visibility`, `border-radius`.
2. Turn on paint flashing and Layout Shift Regions on a page you built; trigger each interaction and note which tier it lands in.
3. Rewrite a scroll handler that reads `scrollY` and sets `top` on a header so that it sets `transform` once per frame instead.

## Quick revision {#quick-revision}

- Three tiers: composite-only (`transform`, `opacity` on a layer), repaint (colours, shadows, visibility), reflow + repaint (geometry, fonts, DOM structure).
- Reflow implies repaint for moved areas; repaint never implies reflow.
- Writes set dirty flags; layout and paint run once in the frame's rendering step.
- Reading geometry (`offset*`, `client*`, `scroll*`, `getBoundingClientRect`, `getComputedStyle`, `innerText`, `focus`) while dirty forces synchronous layout.
- Reflow scope: absolute elements stay local, normal flow shifts later siblings, flex/grid/table couple siblings, global classes hit everything, `contain: layout` stops it.
- Repaint cost is area × complexity; shadows, filters and ancestor opacity widen damage.
- Tools: paint flashing, Performance panel Layout/Paint events, `ResizeObserver`, `IntersectionObserver`, `requestAnimationFrame`.

## Key takeaways {#key-takeaways}

- Every visual update lands in one of three cost tiers, and you choose the tier through the properties you change.
- The browser batches changes until the next frame unless your code forces layout early by reading geometry.
- The scope of a reflow matters as much as the fact that it happens; containment and out-of-flow positioning shrink it.
- Repaint cost grows with area and effect complexity, not with the number of properties changed.
- Measure with DevTools before optimizing, and accept reflow where it is the honest way to move content.
