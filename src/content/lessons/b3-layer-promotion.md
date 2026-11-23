---
summary: Layer promotion is the browser's decision to paint part of the page into its own compositor layer so it can be moved, faded or scrolled on the GPU without repainting. You will learn what triggers promotion and demotion, why layers make animations smooth, and why too many layers make pages slower and memory-hungry.
difficulty: advanced
minutes: 35
objectives:
  - Explain what a compositor layer is and why promoted content can animate without repaint
  - Identify the common triggers for promotion, including implicit promotion through overlap
  - Estimate the memory cost of a layer and recognise a layer explosion
  - Design a promote-animate-demote pattern with will-change
  - Debug promotion decisions with the DevTools Layers panel and paint flashing
---

## Introduction

Animating an element's `left` property makes the browser redo layout and repaint every frame. Animating `transform: translateX()` on the same element can run at a steady 60 frames per second even while JavaScript is busy. The difference is not the property name itself: it is that the browser can put the element on its own **compositor layer**, a separately painted bitmap that the GPU can move, scale, rotate and fade without asking the main thread to paint anything again.

Deciding which parts of the page get their own layer is **layer promotion**; merging a layer back into its parent when it is no longer worth keeping is **demotion**. These decisions are mostly made by the browser, but your CSS strongly influences them. Get them right and animations and scrolling stay smooth. Get them wrong in one direction and animations jank because they repaint every frame; get them wrong in the other and the page holds hundreds of layers, uses hundreds of megabytes of GPU memory, and spends more time managing layers than it saved.

This lesson explains what a layer is, what triggers promotion, what promotion costs and how to control it deliberately. Details of layer heuristics are engine-specific; the description below follows Chromium's behaviour and notes where engines differ only in general terms.

## Before you start

- **Paint and compositing stages** — paint records drawing operations; compositing assembles painted pieces into the final frame. See [[b3-paint]] and [[b3-compositing]].
- **Compositor layers and the compositor thread** — see [[b3-compositor-layers]] and [[b3-compositor-thread]].
- **Which properties trigger which stages** — see [[b3-transform-opacity-compositing]] and [[b3-reflow-repaint]].
- **Stacking contexts** — `z-index` and paint order, needed to understand overlap.

## The intuition

Picture an animated film made with transparent sheets, as in classic cel animation. The background is painted once on one sheet. A character is painted on a separate clear sheet laid on top. To move the character, the animator slides the sheet; the background is never repainted. That is what a compositor layer is: a sheet that has been painted once and can then be slid, faded or scaled cheaply.

Two consequences follow, and both carry over to browsers. First, sliding works only for changes a sheet can express as a whole: moving, scaling, rotating or changing transparency. If the character's shirt changes colour, the sheet must be repainted. Second, sheets are not free. Each one takes material and storage, and if anything painted *below* the character must appear *above* it, it also needs its own sheet, so sheets multiply.

## What a layer is

During paint, the browser turns the page into drawing commands grouped by paint order. Without promotion, most of the page is rasterised into one surface (split into tiles). A promoted element gets its own **composited layer**: its contents (and descendants that paint with it) are rasterised into a separate GPU texture. The **compositor**, which in Chromium runs on its own thread, combines the textures into the final frame, applying each layer's transform, opacity, clip and scroll offset.

That is why `transform` and `opacity` are special. Changing them on a promoted element is a change to how the compositor draws an existing texture, not a change to the texture's pixels. The main thread does not need to run style, layout or paint, so the animation keeps going even when the main thread is blocked by a long task. Changing `width`, `top`, `background-color` or `box-shadow` changes the pixels or geometry, so the texture must be repainted (and for geometry, layout must run first).

## What triggers promotion {#promotion-triggers}

Browsers promote an element when it is likely to benefit, or when correctness requires it. In Chromium, the DevTools Layers panel lists a **compositing reason** for each layer; common ones include:

| Trigger | Example | Why |
|---|---|---|
| 3D or perspective transform | `transform: translateZ(0)`, `rotateY(30deg)` | 3D transforms are applied by the compositor |
| `will-change` hint | `will-change: transform` or `opacity` | Author says the property is about to animate |
| Active animation of `transform`, `opacity` or some `filter`s | CSS animation or Web Animations API | Lets the animation run on the compositor |
| Elements with their own rendering surface | `<video>`, `<canvas>` with WebGL or accelerated 2D, `<iframe>` | Content is produced separately and composited in |
| Scrolling containers | `overflow: auto` with scrollable content | Lets scrolling happen on the compositor |
| Fixed positioning | `position: fixed` (in many cases) | Stays still while the page scrolls under it |
| `backdrop-filter` | Frosted glass panels | Needs what is behind it as input |
| **Overlap** | Element painted above a promoted layer | Required to keep correct paint order |

The last row deserves its own section because it causes most unexpected layers.

### Implicit promotion through overlap

Suppose element A is promoted because it animates, and element B comes *later in paint order* and overlaps A on screen. B must appear on top of A. But A now lives in a separate texture that the compositor draws after the main page texture, so if B stayed in the main texture, A would be drawn over it. To preserve the correct stacking, the browser must promote B too. This is **implicit promotion** (or "assumed overlap" when the browser cannot be sure and promotes conservatively, for example during an animation whose future position is unknown).

Each implicitly promoted element can in turn force others above it into layers. Chromium reduces the damage with **layer squashing**: several elements that need promotion only for overlap reasons can be merged into one shared layer when that preserves paint order. Squashing cannot always apply, so a single animated element low in the stacking order with many overlapping siblings above it can still create many layers. The usual fix is to give the animated element a higher `z-index` (within its stacking context) so that fewer things paint above it.

## The cost of a layer {#layer-cost}

A layer's texture stores a colour for each device pixel, typically 4 bytes (red, green, blue, alpha). On a high-density screen, a CSS pixel is `devicePixelRatio` device pixels in each direction, so memory grows with the *square* of the ratio. The estimate below is a lower bound: real engines add tiles, padding and sometimes extra buffers.

```js title="layer-memory.js"
// Rough GPU memory for one layer: width x height x DPR^2 x 4 bytes (RGBA)
function layerBytes(cssWidth, cssHeight, dpr) {
  return cssWidth * dpr * cssHeight * dpr * 4;
}
const mb = (b) => (b / 1024 / 1024).toFixed(1) + ' MB';
console.log('card 300x200 @1x :', mb(layerBytes(300, 200, 1)));
console.log('card 300x200 @2x :', mb(layerBytes(300, 200, 2)));
console.log('full 1440x900 @2x:', mb(layerBytes(1440, 900, 2)));
console.log('50 cards @2x     :', mb(50 * layerBytes(300, 200, 2)));
```

```output
card 300x200 @1x : 0.2 MB
card 300x200 @2x : 0.9 MB
full 1440x900 @2x: 19.8 MB
50 cards @2x     : 45.8 MB
```

The arithmetic shows why "promote everything" is a bad idea. Fifty card layers on a retina screen cost tens of megabytes before overhead; on a phone with a small GPU memory budget, that can cause textures to be evicted and re-rasterised, checkerboarding while scrolling, or tab crashes. Memory is not the only cost: every layer must be rasterised, uploaded to the GPU and tracked by the compositor each frame, and rebuilding the layer tree itself takes main-thread time.

There are visual costs too. A layer is rasterised at a fixed scale, so scaling it up with `transform: scale()` can look blurry until the browser re-rasterises it. In some engines, text in a layer without an opaque background loses sub-pixel (LCD) anti-aliasing and looks slightly thinner.

## Demotion {#layer-demotion}

Promotion is not permanent. The browser reconsiders layers when styles change. When a transform or opacity animation finishes, when `will-change` is removed, or when overlap disappears, an element can be **demoted**: its content is painted back into its parent layer and its texture released. Demotion costs one repaint of the area, which is why permanently toggling between promoted and non-promoted states on every hover can itself cause jank: each switch repaints.

This gives the standard pattern for expensive animations: **promote just before, animate, demote after**.

```js title="slide-panel.js"
// Runs in a page; assumes <div id="panel"> exists.
const panel = document.getElementById('panel');

function openPanel() {
  // Promote ahead of time so the first frame does not pay for rasterisation
  panel.style.willChange = 'transform';
  requestAnimationFrame(() => {
    panel.classList.add('open'); // .open { transform: translateX(0); transition: ... }
  });
}

panel.addEventListener('transitionend', () => {
  // Demote once idle so the texture memory is released
  panel.style.willChange = 'auto';
});
```

Setting `will-change` one frame before the change gives the browser time to create and rasterise the layer, so the first animation frame does not include that work. Removing it on `transitionend` returns memory. This code needs a page and was not run for this lesson; see [[b3-will-change]] for more on the hint and [[b3-raf]] for `requestAnimationFrame`.

For an element that animates constantly, such as a persistent spinner or a sticky header, leaving it promoted is reasonable; the pattern above is for occasional animations.

## How it works internally

```mermaid title="From styles to a frame with promoted layers"
flowchart LR
  A["Style + layout"] --> B["Paint: record draw ops"]
  B --> C["Layerisation: decide promotions, squash overlap layers"]
  C --> D["Raster each layer to GPU textures"]
  D --> E["Compositor draws textures with transform and opacity"]
  F["transform/opacity change"] --> E
```

In Chromium, after paint the engine decides which painted chunks need separate composited layers (the "layerisation" step), applying the triggers and overlap rules above and squashing where possible. Rasterisation turns each layer into tiles, typically on raster worker threads using the GPU. The compositor thread then produces frames. A later change to only `transform` or `opacity` of a promoted element goes straight to the last step, which is the whole point of promotion. Firefox (WebRender) and Safari use different internal architectures, but the developer-facing advice is the same: animate `transform` and `opacity`, and keep the number of large, separately animated surfaces small.

## Debugging promotion

- **Layers panel** (Chrome DevTools, under More tools): shows each layer in 3D, its size, memory estimate and compositing reasons such as "has a will-change hint" or "overlaps other composited content".
- **Rendering tab, Layer borders**: draws outlines around layers on the page.
- **Rendering tab, Paint flashing**: highlights repainted areas in green. A promoted transform animation should show no flashing on the moving element; continuous green means it is repainting.
- **Performance panel**: look for "Paint" and "Layerize"/"Update Layer Tree" events and their cost per frame.

These tools are Chromium-specific; Safari's Web Inspector has a similar Layers tab.

## Common mistakes

> [!MISTAKE] `* { will-change: transform; }` or `translateZ(0)` everywhere
> This promotes every element, multiplying memory use and layer-management time. Promote only elements that animate, and only around the animation.

- **Animating `left`, `top` or `width` and expecting GPU acceleration.** Those change geometry; layout and paint run every frame regardless of promotion. Animate `transform` instead.
- **A layer explosion from one animated element low in the stack.** Raise its `z-index` or isolate the animation so fewer elements overlap above it.
- **Leaving `will-change` set forever on many elements.** It keeps textures alive; remove it after the animation.
- **Blurry text after scaling up.** Start the element at its largest size and animate down, or let the animation end so the browser re-rasterises at the final scale.

> [!WARNING] Promotion moves cost, it does not delete it
> A promoted layer still has to be painted at least once, and any non-transform, non-opacity change to it repaints the layer. Promotion pays off only for repeated cheap changes.

## Interview perspective

> [!INTERVIEW] Why is animating `transform` faster than animating `left`?
> Because a promoted element's `transform` can be applied by the compositor to an existing texture, skipping style, layout and paint on the main thread. `left` changes geometry, so layout and paint run each frame. A strong answer adds the costs: GPU memory per layer and implicit promotion through overlap.

Likely follow-ups: what a layer explosion is and how to fix it (overlap, `z-index`, squashing), how to measure layer memory (Layers panel, the width x height x DPR² x 4 estimate), and when not to use `will-change`.

```quiz
Q: An animated element is promoted. Twenty sibling cards appear later in paint order and overlap it. What is the likely effect?
- [ ] Nothing, because only the animated element is promoted
- [x] The overlapping cards may be promoted too, to keep correct stacking order
- [ ] The animated element is demoted to avoid extra layers
- [ ] The cards are clipped by the animated layer
> Content that must paint above a composited layer cannot stay in the texture below it, so the browser promotes it (implicit promotion), possibly squashing several into one layer. Demotion would make the animation repaint every frame, so the browser does not choose it for that reason.
```

```quiz
Q: Roughly how much texture memory does a 400x300 CSS-pixel layer need at devicePixelRatio 3?
- [ ] About 0.5 MB
- [ ] About 1.4 MB
- [x] About 4.1 MB
- [ ] About 12 MB
> 400 x 3 = 1200 and 300 x 3 = 900 device pixels; 1200 x 900 x 4 bytes = 4,320,000 bytes, about 4.1 MiB. Forgetting to square the ratio gives about 1.4 MB.
```

## Practice

1. Animate a box's `left` and then its `transform` with paint flashing on; describe the difference and explain it.
2. Create one animated element at `z-index: 0` with 30 positioned cards above it. Count layers in the Layers panel, then fix the explosion.
3. Implement promote-animate-demote for a modal and confirm in the Layers panel that the layer disappears after closing.

## Quick revision {#quick-revision}

- A compositor layer is a separately rasterised texture the compositor can transform and fade without repaint.
- Triggers: 3D transforms, `will-change`, running transform/opacity animations, video/canvas/iframe, scrollers, often `position: fixed`, `backdrop-filter`, and overlap.
- Overlap forces implicit promotion; Chromium squashes where it can; raise the animated element's `z-index` to avoid explosions.
- Memory ≈ width x height x DPR² x 4 bytes per layer, before overhead.
- Demotion repaints the area into the parent; pattern is promote before, animate, demote after.
- Debug with Layers panel, layer borders, paint flashing and Performance traces.

## Key takeaways {#key-takeaways}

- Promotion makes `transform` and `opacity` changes cheap by skipping main-thread paint.
- Every layer costs GPU memory, rasterisation and management time.
- Overlap is the main cause of unexpected layers.
- Use `will-change` deliberately and remove it when the animation ends.
- Measure with DevTools rather than guessing; heuristics differ between engines and versions.
