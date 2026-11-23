---
summary: Compositing is the final rendering stage, where the browser combines separately rasterized layers into the frame you see, applying each layer's transform, clip and opacity. You will learn how compositor layers are created, why the compositor thread and the GPU make transform and opacity animations smooth, and what layers cost.
difficulty: intermediate
minutes: 45
objectives:
  - Explain what the compositor does and why it runs on its own thread
  - List the reasons an element gets its own compositor layer and recognise accidental promotion
  - Explain which parts of rendering the GPU accelerates and where it does not help
  - Choose transform and opacity for animations and justify why they skip layout and paint
  - Diagnose layer explosion and excess memory use with DevTools
---

## Introduction

A page that scrolls at 60 frames per second has about 16.7 milliseconds per frame (see [[b3-frame-budget]]). If every frame required the browser to lay out and repaint the whole page, smooth scrolling and animation would be out of reach on most devices. **Compositing** is the technique that avoids that.

The idea is to split the page into several **layers**, rasterize each layer into a bitmap (usually a GPU texture) once, and then, every frame, combine those bitmaps into the final image. Combining is cheap: the GPU is built to draw textured rectangles with a transform and a transparency. So when the only thing that changes between frames is a layer's position, scale, rotation or opacity, the browser does not need to repaint anything. It reuses the existing pixels and draws them in a new place.

Compositing is also why scrolling usually stays smooth while JavaScript is busy. In Chromium, Firefox and Safari, compositing runs on a separate **compositor thread** (in Chromium, inside the renderer process, with the final drawing done by the GPU process; Firefox's WebRender similarly runs off the main thread). Scrolling a layer and running a transform or opacity animation can proceed there even when the main thread is blocked by a long task.

## Before you start

- **Layout and paint** — compositing comes after both and depends on their output. See [[b3-layout]] and [[b3-paint]], especially the section on [[b3-paint-layers]].
- **The event loop** — the main thread runs JavaScript, style, layout and paint; the compositor thread does not run your code. See [[b3-browser-event-loop]].
- **CSS transforms and animations** — the authoring side is in [[b5-animations]].

## The intuition

Think of an animated film made with transparent sheets, the way classic cartoons were. The background is painted once on one sheet. A character is painted on a second sheet. To make the character walk across the scene, the animator slides the character's sheet a little for each frame and photographs the stack. Nobody repaints the background.

Each sheet is a compositor layer; sliding and fading sheets is compositing; the camera is the GPU producing the frame. If the character needs to change expression, someone has to paint a new drawing on that sheet — that is a repaint. The analogy breaks in one respect: browser layers are stored as tiles of memory, so every extra sheet has a real memory cost, and a stack with thousands of sheets is slower to photograph, not faster.

## How a frame is assembled

```mermaid title="Main thread and compositor thread"
flowchart LR
  subgraph Main["Main thread"]
    A["JS"] --> B["Style"] --> C["Layout"] --> D["Paint (record)"]
  end
  subgraph Comp["Compositor thread"]
    E["Layerize + commit"] --> F["Raster tiles (workers / GPU)"] --> G["Draw: apply transforms, clips, opacity"]
  end
  D --> E
  G --> H["GPU process: frame to screen"]
```

When the main thread finishes a frame's work, it **commits** the updated layer list, property trees and display lists to the compositor. The compositor schedules rasterization of any dirty tiles on worker threads (or the GPU), then produces a **compositor frame**: a list of quads, each saying "draw this tile texture at this position, with this transform, clip and opacity". The GPU process draws the quads into the back buffer and presents it on the next display refresh (double buffering).

Between commits, the compositor can produce new frames on its own if it knows how. It knows how to scroll layers whose scroll container is composited, and how to advance CSS animations and Web Animations of `transform`, `opacity` and (in Chromium) some `filter` values on layered elements. It does not know how to run JavaScript, change a colour, or move anything that needs layout.

## Compositor Layers {#b3-compositor-layers}

A **compositor layer** is a part of the page that the browser rasterizes separately and keeps as its own set of textures, so that it can be moved, scaled, faded or scrolled without repainting the rest of the page. Most of the page lives in a few large layers; selected elements are **promoted** to layers of their own.

In current Chromium, after paint records paint chunks (see [[b3-paint-layers]]), the **layerization** step decides which chunks need separate layers. The main reasons an element is promoted are:

| Reason | Example |
|---|---|
| A 3D transform or perspective | `transform: translateZ(0)`, `rotateY(30deg)` |
| An active animation or transition of `transform`, `opacity`, or `filter` | `transition: transform 300ms` while running |
| `will-change` naming `transform`, `opacity` and similar | `will-change: transform` (see [[b3-will-change]]) |
| Composited scrolling | A scroll container whose contents can scroll on the compositor |
| `position: fixed` or `sticky` that must stay put while content scrolls | Fixed headers |
| `<video>`, `<canvas>` with WebGL or accelerated 2D, plugins, iframes from other processes | Media and cross-process content |
| Overlap | An element that must paint above an already-composited layer |

The last row causes most surprises. Suppose an element A is promoted because it animates. Element B, later in paint order, overlaps A on screen. B must be drawn on top of A, but A is now a separate texture drawn by the compositor. To keep the order right, the browser has to put B in a layer above A as well. B is promoted not because of anything about B, but because of where it sits. This is **implicit promotion** (or "overlap promotion"), and a single animated element under a long list can, in bad cases, promote many siblings. Chromium mitigates this with **layer squashing**: overlapping elements that need layers are merged into a shared layer when possible.

Each layer costs memory: its tiles are textures of about width × height × 4 bytes (RGBA). A full-screen layer on a 1080 × 2400 phone screen is about 10 MB. A few layers are normal; hundreds of large ones exhaust GPU memory, make each commit and draw slower, and on mobile can cause the browser to drop tiles or fall back to software. This is **layer explosion**.

To inspect layers, open Chromium DevTools → More tools → **Layers**. It shows each layer, its size, its estimated memory, and "Compositing reasons" such as "has a will-change hint" or "overlaps other composited content". The **Rendering → Layer borders** overlay draws orange outlines around layers on the page.

## GPU Acceleration {#b3-gpu-acceleration}

**GPU acceleration** in the browser means using the graphics processor, rather than the CPU, for the parts of rendering that consist of drawing many pixels in parallel. GPUs are designed to take textures and draw them with transforms and blending at very high throughput, so they are a natural fit for compositing and, increasingly, for rasterization.

It is worth being exact about which stages the GPU does and does not run:

| Stage | Where it runs (typical Chromium on desktop and modern Android) |
|---|---|
| JavaScript, style, layout | Main thread, CPU |
| Paint (recording display lists) | Main thread, CPU |
| Rasterization of tiles | GPU raster via Skia, issued from the GPU process; CPU raster workers as fallback |
| Image decoding | CPU worker threads (some formats hardware-decoded) |
| Compositing (drawing layer quads) | GPU, driven by the compositor thread and GPU process |
| Video decoding | Often dedicated hardware |

So "GPU acceleration" does not make layout or JavaScript faster. A page that is slow because a script runs for 300 milliseconds or because layout touches 20,000 nodes gets no benefit from promoting elements to layers.

What the GPU does make cheap is **moving and blending existing textures**. Applying a transform matrix to a quad, or multiplying its pixels by an opacity, is a tiny amount of work for a GPU. That is the whole reason transform and opacity animations are smooth: they turn a per-frame repaint into a per-frame matrix update.

The phrase "hardware-accelerated CSS" in older articles usually refers to promoting an element with `transform: translateZ(0)` or `translate3d(0, 0, 0)` — the "null transform hack". It worked because 3D transforms forced a layer. Today the explicit way to ask for a layer is `will-change: transform`, and modern browsers promote animating elements automatically, so the hack is rarely needed and applying it widely causes layer explosion.

Some limits to keep in mind:

- **Texture uploads.** A layer whose content changes must be re-rasterized and its tiles updated on the GPU. Animating something that repaints every frame on a layer can be slower than without the layer, because you pay for both paint and upload.
- **Text quality.** Text rasterized into a layer that is then scaled by the compositor is a scaled bitmap. During a `scale()` animation the browser may show slightly blurry text and re-rasterize at the final scale afterwards. Text on layers may also lose subpixel (LCD) antialiasing in some browsers and platforms, appearing slightly thinner.
- **Fallbacks.** If the GPU is blocklisted, the driver crashes, or a layer exceeds the maximum texture size, browsers fall back to software rasterization or compositing, and the same page becomes much slower. `chrome://gpu` shows the current status in Chromium.

## transform & opacity Compositing {#b3-transform-opacity-compositing}

**Transform and opacity compositing** is the rule that changes to an element's `transform` or `opacity` can be applied by the compositor alone, without running style recalculation for other elements, layout or paint — provided the element is on its own compositor layer. That makes them the two properties to reach for whenever something on screen must move, scale, rotate, or fade at 60 frames per second or more.

Why these two? Because neither affects geometry or what is drawn inside the element.

- `transform` is applied after layout. A translated element keeps its original box for the purposes of layout: siblings do not move, the parent does not resize. Only the final position of its pixels changes, which is a matrix applied to the layer's quad.
- `opacity` multiplies the alpha of already-painted pixels. Nothing inside the element needs to be drawn differently.

Compare two ways to slide a panel in from the left:

```css title="slide-in.css"
/* Layout every frame: left is a geometry property. */
.panel-slow { position: absolute; left: -320px; transition: left 300ms ease-out; }
.panel-slow.open { left: 0; }

/* Composite only: the panel is painted once, then moved as a texture. */
.panel-fast { position: absolute; left: 0; transform: translateX(-100%);
  transition: transform 300ms ease-out; }
.panel-fast.open { transform: translateX(0); }
```

For `.panel-slow`, each frame of the transition runs style, layout for the panel, paint for the area it moved across, and compositing. For `.panel-fast`, the browser promotes the panel when the transition starts, rasterizes it once, and each frame only updates the transform node in the property tree. In Chromium the transition then runs on the compositor thread, so it stays smooth even if the main thread is busy.

The same rule works from JavaScript with the Web Animations API, which runs on the compositor for the same properties:

```js title="fade-slide.js"
// Runs in a browser page.
const toast = document.querySelector('.toast');
toast.animate(
  [
    { transform: 'translateY(16px)', opacity: 0 },
    { transform: 'translateY(0)', opacity: 1 },
  ],
  { duration: 250, easing: 'ease-out', fill: 'forwards' },
);
```

By contrast, a `requestAnimationFrame` loop that sets `el.style.transform` each frame still avoids layout and paint, but it runs on the main thread, so a long task will freeze it. Prefer declarative CSS or Web Animations when the motion does not depend on per-frame JavaScript input. See [[b3-raf]] for when a script-driven loop is still the right tool.

Limits of the rule:

- **The element must be layered.** Most browsers promote automatically when the animation starts, which can cause a one-time paint and upload at the start. For a large element that janks on the first frame, `will-change: transform` shortly before the animation pre-promotes it (see [[b3-will-change]]).
- **Not every property is compositor-only.** `filter` can be composited in Chromium for some functions, but blur on a large element is still costly per frame. `clip-path`, `background-position`, `box-shadow`, `color`, `width`, `top` and `left` are not compositor-only.
- **Transforms change stacking and containment.** Any `transform` other than `none` creates a stacking context and becomes the containing block for `position: fixed` descendants, so a fixed child inside a transformed parent no longer sticks to the viewport.
- **Scaling resamples pixels.** Scaling text up via `transform: scale(2)` uses the rasterized bitmap, which may look blurred until the browser re-rasterizes.

## In real systems

Mobile-style interfaces on the web rely on compositing for drawers, bottom sheets, modals, carousels and page transitions, all built on `transform` and `opacity`. The View Transitions API (Chromium 111+, Safari 18+) takes snapshots of old and new states and animates them as composited images. Libraries such as Motion and GSAP animate transforms by default and document why. Scroll-driven animations (`animation-timeline: scroll()`, Chromium 115+) can run on the compositor when they animate compositor-friendly properties, which replaces many JavaScript scroll handlers.

## Trade-offs and alternatives

Compositing exchanges memory for speed. Each promoted layer costs texture memory and some per-frame drawing time; on low-memory phones, too many layers make things worse. Promote what is actually animating, for as long as it is animating, and leave the rest of the page in shared layers. When a change must affect layout, such as an accordion that should push content down, compositing cannot help directly; consider animating a transform of the content below, or accept the layout cost with `contain` limiting its scope.

## Common mistakes

> [!MISTAKE] `translateZ(0)` or `will-change: transform` on everything
> Every element becomes a layer, memory rises, and compositing slows. Promote only elements that animate, and only around the time they animate.

- **Animating `top`/`left` or `width`/`height` and expecting GPU smoothness.** Those run layout each frame regardless of layers.
- **Assuming all scrolling is free.** Composited scrolling avoids main-thread work for moving content, but newly exposed tiles still need raster, and scroll event handlers that change layout still run on the main thread.
- **Forgetting overlap promotion.** An animated element beneath many siblings can promote them all. Give the animated element a higher position in paint order or isolate it.
- **Animating `filter: blur()` on a large hero image.** It may be composited but is still heavy per frame.

## Interview perspective

"Why are `transform` and `opacity` cheap to animate?" is one of the most common front-end performance questions. A complete answer: they do not affect layout or the element's painted content; once the element has its own compositor layer, the compositor updates a transform matrix or an alpha value and the GPU redraws the existing texture; in Chromium the animation can run on the compositor thread, independent of the main thread.

Follow-ups probe the costs: "what is layer explosion?", "why is text blurry during a scale animation?", "what does `will-change` do?" and "would promoting more elements make a slow page faster?" — the last one is a trap; it makes a layout- or script-bound page no faster and adds memory.

```quiz
Q: A carousel moves slides by animating `left`. Switching to `transform: translateX()` makes it smooth. What changed?
- [ ] The GPU now runs the layout calculation
- [x] Each frame no longer needs layout or paint; the compositor moves an existing texture
- [ ] `transform` animations run at a higher frame rate than the display
- [ ] `left` was being animated in software and `transform` in hardware layout
> Layout and paint always run on the main thread on the CPU. Moving the slide with a transform
> leaves its layout box where it was, so neither stage needs to run; the compositor applies a new
> matrix to the already-rasterized layer.
```

```quiz
Q: Why can an element that has no animation and no `will-change` still end up on its own compositor layer?
- [ ] All elements with `position: relative` are layered
- [x] It overlaps a composited layer and must be drawn above it
- [ ] The browser layers every element in the viewport
- [ ] Elements with text are always promoted
> To preserve paint order, an element that paints above an already-composited layer must itself be
> composited above it. That is overlap (implicit) promotion; squashing can merge such elements,
> but they still exist as layers.
```

## Practice

1. Build the two slide-in panels above. Record a Performance trace of each with 4× CPU throttling and compare the main-thread work per frame.
2. Open the Layers panel on a complex site and list the compositing reason for the five largest layers. Is any promotion accidental?
3. Run a long busy loop (`while (Date.now() < end) {}`) for two seconds while a CSS `transform` animation and a `left` animation run side by side. Describe which one freezes and why.

## Quick revision {#quick-revision}

- Compositing combines rasterized layers into the final frame using each layer's transform, clip and opacity.
- The compositor thread can scroll and run transform/opacity animations while the main thread is busy.
- Layers come from 3D transforms, running transform/opacity/filter animations, `will-change`, composited scrolling, fixed/sticky, video/canvas/iframes, and overlap.
- Each layer costs about width × height × 4 bytes; too many cause layer explosion.
- The GPU accelerates rasterization and compositing, not JavaScript, style or layout.
- `transform` and `opacity` skip layout and paint on a layered element; `top`, `left`, `width`, `box-shadow`, `color` do not.
- Transforms create stacking contexts and a containing block for fixed descendants; scaled layers can blur text.
- Inspect with the Layers panel, layer borders, and `chrome://gpu`.

## Key takeaways {#key-takeaways}

- Compositing lets the browser reuse pixels between frames instead of repainting them.
- Smooth motion comes from animating transform and opacity on a layered element, ideally declaratively so it can run off the main thread.
- Layers are a resource with a memory cost; promote deliberately and temporarily.
- GPU acceleration speeds up drawing pixels, not deciding where they go.
- Overlap can promote elements you never asked for, so check the Layers panel when memory or jank is unexplained.
