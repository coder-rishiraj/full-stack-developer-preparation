---
summary: Paint is the rendering stage that turns laid-out boxes into a recorded list of drawing commands, which are later rasterized into pixels. You will learn what paint records, in what order, how browsers limit repainting to the parts that changed, and how to keep expensive effects from slowing your pages down.
difficulty: intermediate
minutes: 45
objectives:
  - Explain the difference between painting (recording draw commands) and rasterization (producing pixels)
  - Describe the paint order inside a stacking context and how it decides what appears on top
  - Identify which CSS changes cause paint without layout, and which effects are expensive to paint
  - Explain invalidation and damage regions and how they limit repaint work
  - Apply paint optimizations such as containment, cheaper effects and layer choice, and verify them in DevTools
---

## Introduction

After [[b3-layout]] the browser knows where every box is and how big it is. It still does not know what any pixel looks like. A box at (40, 120) with a size of 300 by 80 might hold a blue background, a rounded border, a shadow, three lines of text in a web font and an image. Turning that description into instructions for drawing is the **paint** stage.

In modern engines paint does not write pixels directly. It **records** a list of drawing operations, such as "fill this rounded rectangle with this colour", "draw these glyphs at these positions", "draw this decoded image scaled into this rectangle". Chromium calls the result a **display list** (made of "paint ops", stored in Skia's recording format); Firefox's WebRender builds a similar display list. A later step, **rasterization**, executes those commands to produce actual pixels in tiles, often on the GPU and on threads other than the main thread.

Splitting recording from pixel production matters because it lets the browser repaint only what changed. If you change one button's background colour, the engine re-records that button's drawing commands, marks its rectangle as damaged, and re-rasterizes only the tiles that overlap that rectangle. The rest of the page's pixels are reused.

Paint is where visual richness costs time. Large `box-shadow` blurs, `filter: blur()`, complex gradients and huge images are all cheap to describe in CSS and can be expensive to rasterize, especially on low-end phones. This lesson explains how paint works so you can predict that cost.

## Before you start

- **Layout** — paint uses the geometry layout produces. See [[b3-layout]].
- **The pipeline** — style, layout, paint, composite. See [[b3-critical-rendering-path]] and [[b3-style-layout-paint-order]].
- **Stacking contexts** — how `z-index` and some properties create groups that are painted together. The CSS side is covered in [[b5-stacking-context]].

## The intuition

Imagine a sign painter given a floor plan with every rectangle already marked. The painter does not improvise: for each area, back to front, they write down a step in a notebook — "paint wall white, paint frame grey, paint lettering". Later, a crew of assistants executes the notebook, working on different patches of the wall in parallel.

The notebook is the display list; the assistants are raster threads; the patches are tiles. If the client asks for one word in different colour, the painter rewrites only the steps for that word and the assistants repaint only the patches it touches.

The analogy is accurate about ordering and partial updates. It is loose about one thing: a browser keeps several "walls" (compositor layers) and may never repaint a wall that only moves, which is the subject of [[b3-compositing]].

## What paint records

For each box, paint emits drawing commands in a fixed sequence defined by CSS (Appendix E of CSS 2.1, extended by later specs). Within one element the order is:

1. Background colour, then background images.
2. Border.
3. For block-level content: the children's backgrounds and borders, then floats, then inline content such as text, then outlines.

Text is the most involved command. The engine has already shaped the text into glyphs during layout; paint records "draw glyph run with this font, size and colour at these positions". Images are recorded as references; decoding the compressed image into a bitmap may happen during rasterization or ahead of it, on another thread.

### Paint order and stacking contexts

Paint order decides what ends up on top. A **stacking context** is a group of elements that is painted as a unit, with its own internal order, and then placed among its siblings according to its `z-index`. Inside one stacking context, the order is, from back to front:

| Step | What is painted |
|---|---|
| 1 | The stacking context root's background and border |
| 2 | Child stacking contexts with negative `z-index` |
| 3 | In-flow, non-positioned block descendants |
| 4 | Non-positioned floats |
| 5 | In-flow inline content (text, inline images) |
| 6 | Positioned descendants with `z-index: auto` or `0`, and child stacking contexts with `z-index: 0` |
| 7 | Child stacking contexts with positive `z-index`, in increasing order |

New stacking contexts are created by the root element, positioned elements with a `z-index` other than `auto`, `opacity` below 1, any `transform`, `filter`, `mix-blend-mode`, `isolation: isolate`, `will-change` naming one of those properties, `contain: paint`, and flex or grid items with a `z-index`, among others. That list is why adding `opacity: 0.99` to an element can suddenly change which of its descendants appear above unrelated elements: the element now paints as one group.

## Paint Layers & Recording {#b3-paint-layers}

**Paint layers and recording** describe how the browser organises its drawing commands into separate groups, so that groups can be redrawn, cached and moved independently. The output of paint is not one long list for the whole page, but several lists, each belonging to a layer.

Historically Chromium had a "PaintLayer" for each element that needed one (positioned elements, stacking contexts, elements with overflow clips) and then decided which of those got a "GraphicsLayer" for compositing. Since the **CompositeAfterPaint** project (shipped in Chromium around version 94, 2021), the order is cleaner: paint first records **paint chunks** — consecutive drawing commands that share the same **property tree state** (the same transform, clip, effect such as opacity, and scroll container). Then a separate step, **layerization**, groups chunks into compositor layers. Firefox's WebRender takes a related approach: it builds a display list and decides on the GPU side how to batch and cache it.

The property trees are the important idea. Instead of storing "this layer is translated by 30 pixels and half transparent" on every node, the engine keeps four trees:

- the **transform tree** (translations, scales, rotations, and scroll offsets),
- the **clip tree** (overflow clips, `clip-path`),
- the **effect tree** (opacity, filters, blend modes, masks),
- the **scroll tree** (which containers scroll and how far).

Each paint chunk points at one node in each tree. If a later frame only changes a value in the transform tree, say a `transform: translateX()` animation, the recorded commands are still valid; nothing needs repainting. The compositor applies the new transform to the already-rasterized pixels. If you change a background colour, the commands for that chunk are stale and must be re-recorded.

Recording itself is cached. Chromium keeps the previous frame's display items keyed by the object that produced them. During a repaint, objects that were not invalidated copy their old commands forward instead of regenerating them, so the cost of recording grows with what changed, not with page size.

After recording comes **rasterization**: the compositor splits each layer into tiles (commonly 256 by 256 pixels, or wider strips on some devices) and raster workers execute the commands for each tile into a bitmap or GPU texture. Chromium usually uses GPU rasterization when the GPU is available, falling back to software raster otherwise. Tiles near the viewport are rasterized first, and tiles far off screen may not be rasterized at all, which is why very fast scrolling occasionally shows blank or checkerboard areas.

You can see these layers in Chromium DevTools: the **Layers** panel shows the compositor layers and why each exists, and **Rendering → Layer borders** outlines layers and tiles on the page.

Two practical consequences follow. First, **anything that has its own layer can move or fade without repaint**, because transforms and opacity live in the property trees. Second, **a single change inside a large layer can still be cheap**, because only the damaged tiles of that layer are re-rasterized, not the whole layer.

## How repaint is limited: invalidation and damage

When a style changes, the engine compares old and new computed styles to classify the change. A change to `color`, `background-color`, `border-color`, `outline`, `box-shadow`, `visibility` or `background-image` needs **paint invalidation** but no layout. A change to `width` needs layout, and then paint for every box whose geometry moved.

Paint invalidation marks the affected object and records its old and new visual rectangles. The union of those rectangles is the **damage region** (also called the dirty rect). Only display items that intersect it are re-recorded, and only raster tiles that intersect it are re-rasterized.

The damage region can be much bigger than you expect. A `box-shadow` with a 40-pixel blur extends the visual rectangle well beyond the element's border box. An `opacity` or `filter` change on a container without its own layer invalidates every descendant painted inside it. A `background-attachment: fixed` background must be repainted whenever the page scrolls, because its position relative to the content changes. These are the cases where paint cost is surprising.

```css title="paint-only-change.css"
/* Hovering changes colour only: paint, no layout. */
.button { background: #2563eb; transition: background-color 150ms; }
.button:hover { background: #1d4ed8; }

/* Hovering changes padding: layout + paint for the button and its neighbours. */
.chip:hover { padding: 6px 14px; }
```

## Paint Optimization {#b3-paint-optimization}

**Paint optimization** means reducing how often the browser has to repaint, how large the repainted area is, and how expensive each repainted pixel is. Each of those three levers maps onto something you control in CSS and JavaScript.

**Repaint less often.** The biggest win is to keep frequent changes away from paint altogether. Animations and scroll effects that use `transform` and `opacity` on an element with its own compositor layer need no repaint per frame; the same animation using `background-position`, `box-shadow`, `width` or `color` repaints every frame. A loading spinner built from a rotating `transform` is cheaper than one that animates `border-color`. See [[b3-transform-opacity-compositing]].

**Repaint smaller areas.** `contain: paint` tells the engine that nothing inside the element paints outside its border box. The browser can then clip invalidation and skip painting the element's contents entirely when it is off screen. Apply it to self-contained components such as cards, list rows, chat bubbles and ad slots:

```css title="cards.css"
.card {
  contain: paint;          /* paint never escapes the card */
  /* or contain: content;  which is layout + paint + style */
}
```

`contain: paint` also creates a stacking context and a containing block for positioned descendants, and it clips overflow, so a dropdown inside a contained card will be cut off. Choose it for components that do not deliberately overflow. Related tools are `content-visibility: auto`, which skips layout and paint for off-screen sections (see [[b3-content-visibility]]), and [[b3-contain-property]] for the full set of containment types.

**Make each pixel cheaper.** Some effects cost far more per pixel than plain fills:

| Effect | Why it is expensive | Cheaper option |
|---|---|---|
| `filter: blur(20px)` on a large element | Each output pixel samples many input pixels | Smaller radius, smaller area, or a pre-blurred image |
| `box-shadow` with a large blur | Same blur cost, plus a larger damage area | Smaller blur; for animation, fade a pseudo-element that holds the shadow using `opacity` |
| `backdrop-filter` | Must read and blur what is behind the element every time that changes | Use sparingly, avoid over scrolling content on low-end devices |
| Large `border-radius` with `overflow: hidden` on layered content | May need a mask or an offscreen surface | Clip only where needed |
| Huge images scaled down in CSS | Decode and scale full-size bitmap | Serve images close to display size with `srcset` |

The shadow-on-hover pattern is worth seeing in full, because it shows how to turn a paint animation into a compositing one:

```css title="shadow-hover.css"
.tile { position: relative; }
.tile::after {
  content: '';
  position: absolute;
  inset: 0;
  border-radius: inherit;
  box-shadow: 0 12px 32px rgb(0 0 0 / 0.25);
  opacity: 0;                      /* shadow painted once, kept hidden */
  transition: opacity 200ms;
}
.tile:hover::after { opacity: 1; } /* animates opacity, not the shadow */
```

Animating `box-shadow` directly would repaint the blurred shadow on every frame of the transition. Here the shadow is painted once into the pseudo-element, and only its opacity changes. In Chromium the browser usually promotes an element with a running opacity animation to its own layer, so the frames are composited without repaint.

**Measure before optimizing.** In Chromium DevTools, **Rendering → Paint flashing** highlights repainted regions in green as they happen; the Performance panel shows green "Paint" and "Rasterize Paint" entries with durations. If a hover repaints the whole page, look for the property or the ancestor `opacity`/`filter` that widened the damage. If paint takes a fraction of a millisecond, optimizing it will not help; the bottleneck is elsewhere.

## In real systems

Design systems usually standardise on a handful of shadow tokens with modest blur radii and avoid `backdrop-filter` on surfaces that scroll. Infinite feeds combine virtualisation with `contain: content` on each row so that new items appended at the bottom do not repaint visible rows. Sticky headers use solid backgrounds rather than translucent blurs on low-end targets. Animation libraries such as Motion (formerly Framer Motion) and the Web Animations API default to animating `transform` and `opacity` because those can run without repaint.

## Trade-offs and alternatives

Paint optimization is a balance with memory and design intent. Giving an element its own layer avoids repaint when it moves, but each layer holds rasterized tiles in GPU memory. `contain: paint` reduces repaint areas but clips overflow. Simplifying shadows saves paint time at the cost of visual depth. On a fast desktop, most pages are not paint-bound at all; on a mid-range phone, a full-screen blur can take several milliseconds per frame. Profile on the devices your users have.

## Common mistakes

> [!MISTAKE] Treating "no layout" as "free"
> A colour or shadow change skips layout but still repaints and re-rasterizes. Animating it every frame over a large area can miss the frame budget. Only `transform` and `opacity` on a layered element avoid both.

- **Animating `box-shadow` or `filter` directly.** Each frame repaints. Animate `opacity` of a pre-painted pseudo-element instead.
- **Applying `opacity` or `filter` changes to a large container.** The whole subtree is repainted unless the container has its own layer.
- **Using `background-attachment: fixed` for parallax.** Repaints on every scroll; use a transformed layer instead.
- **Adding `contain: paint` to a component with a dropdown.** The dropdown gets clipped. Put containment on a wrapper that does not need to overflow.

## Interview perspective

Interviewers often ask "what is the difference between paint and composite?" Answer: paint records what to draw for each layer and rasterization turns that into pixels; compositing takes already-rasterized layers and combines them with their current transforms, clips and opacities into the final frame. A change that only touches transform or opacity of a layered element skips paint.

A follow-up is "how do you find out why a page repaints too much?" Describe turning on paint flashing, recording a Performance trace, finding large or frequent Paint events, and tracing them back to the property and element responsible. Mention stacking contexts if asked why an element appears above another unexpectedly.

```quiz
Q: Which hover effect avoids repainting on every animation frame?
- [ ] Transitioning `box-shadow` from none to a large blur
- [ ] Transitioning `background-color`
- [x] Transitioning the `opacity` of a pseudo-element that already has the shadow
- [ ] Transitioning `border-width`
> The pseudo-element's shadow is painted once; animating its opacity is applied by the compositor
> without re-recording or re-rasterizing. Animating `box-shadow` or `background-color` changes what
> must be drawn, so every frame repaints, and `border-width` also triggers layout.
```

```quiz
Q: Why can changing `opacity` on a container repaint a large area when the container has no layer of its own?
- [x] Its descendants are painted inside it, so the whole group must be redrawn with the new opacity
- [ ] Opacity changes always trigger layout
- [ ] Opacity is only supported in software rasterization
- [ ] The browser repaints the entire document for any opacity change
> Without a separate layer, the group's pixels are part of an ancestor layer and must be
> re-rasterized. Opacity never changes geometry, so it does not trigger layout, and invalidation is
> limited to that group's area rather than the whole document.
```

## Practice

1. Turn on paint flashing and hover over buttons on a site you use. Find one hover that repaints more than the button itself and identify the cause.
2. Build a card grid with a hover shadow implemented by animating `box-shadow`, then with the pseudo-element pattern. Compare Paint events in a Performance trace.
3. Explain, using the stacking-context paint order, why an element with `z-index: 9999` can still appear behind another element.

## Quick revision {#quick-revision}

- Paint records draw commands (display lists); rasterization later executes them into tiles of pixels, often on the GPU and off the main thread.
- Per element: background, border, children, floats, text, outline. Stacking contexts are painted as groups ordered by `z-index`.
- Stacking contexts come from positioned + `z-index`, `opacity < 1`, `transform`, `filter`, `isolation`, `contain: paint`, and more.
- Chromium (CompositeAfterPaint, about version 94) records paint chunks keyed by property-tree state (transform, clip, effect, scroll), then layerizes.
- Transform and opacity changes update property trees without re-recording; colour and shadow changes re-record and re-rasterize.
- Invalidation creates damage rects; blur, shadows, ancestor opacity/filter and fixed backgrounds widen them.
- Optimise: repaint less often (transform/opacity), smaller areas (`contain: paint`, `content-visibility`), cheaper pixels (small blurs, right-sized images).
- Measure with paint flashing, the Layers panel and Performance traces.

## Key takeaways {#key-takeaways}

- Paint decides what each layer looks like; it runs after layout and before compositing.
- The browser repaints only damaged regions, so the size of the damage determines cost.
- Stacking contexts explain both paint order and why `z-index` sometimes appears to fail.
- Some effects are cheap to write and expensive to draw; blurs and large shadows top the list.
- The cheapest repaint is the one you avoid by animating transform and opacity on a layered element.
