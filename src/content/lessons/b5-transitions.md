---
summary: A CSS transition animates a property from its old value to its new value whenever that value changes. You will learn the four transition properties, how the browser decides what to interpolate, which properties can be animated cheaply on the compositor, and how to avoid the classic bugs with `display`, `height: auto` and `transition: all`.
difficulty: beginner
minutes: 40
objectives:
  - Write transitions with `transition-property`, `duration`, `timing-function` and `delay`, and explain the shorthand
  - Predict which property changes will animate, which will jump, and why
  - Explain the reversing behaviour of interrupted transitions and how `transitionend` fires
  - Choose compositor-safe properties (`transform`, `opacity`) and explain why they avoid layout and paint
  - Debug transitions that do not run, including `display: none` and `height: auto` cases
---

## Introduction

Without motion, every state change on a web page is a cut: the button is blue, then it is dark blue; the menu is closed, then it is open. Cuts are fine for many things, but for small state changes they feel abrupt, and for spatial changes (a panel sliding in, a card expanding) they hide *where* things went. A short, smooth change tells the user what happened.

A **CSS transition** is the simplest way to get that. You do not describe an animation step by step. You declare, on an element, "when property X changes, take 200 ms to get there". Then whenever X changes for any reason (a `:hover` rule starts matching, a class is added from JavaScript, a media query flips), the browser animates from the old computed value to the new one.

Transitions cover most interface motion: hover and focus feedback, menus and drawers, toasts fading in, toggles sliding. When you need motion that runs on its own, loops, or has more than two states, you move up to [[b5-animations]]. This lesson also covers which properties are cheap to animate, the topic of [[b5-transitions#b5-compositor-safe-motion|compositor-safe animation]].

## Before you start

- [[b5-cascade]] — transitions animate between *computed values*, and the cascade is what produces them.
- [[b3-render-steps]] — style, layout, paint and composite. You need the names of these steps to understand why some properties animate smoothly and others stutter.

## The intuition

Think of a transition as a rule about *how to arrive*, not about *where to go*. CSS rules still decide the destination: `.button:hover { background: darkblue; }`. The transition is a separate instruction attached to the element: "whenever your background changes, glide there over 150 ms instead of jumping".

That split explains most transition behaviour. The transition never starts on its own, because it has no destination of its own. It only reacts to a change in a computed value. If nothing changes, nothing animates.

## The four properties

```css title="button.css"
.button {
  background-color: steelblue;
  transition-property: background-color;
  transition-duration: 150ms;
  transition-timing-function: ease-out;
  transition-delay: 0s;
}

.button:hover {
  background-color: darkblue;
}
```

- **`transition-property`** names what to animate. It accepts a comma-separated list, the keyword `all`, or `none`.
- **`transition-duration`** is how long the change takes. The default is `0s`, which is why nothing animates until you set it.
- **`transition-timing-function`** is the **easing**: how progress is distributed over time. `linear` moves at constant speed; `ease` (the default) starts slowly, speeds up and slows down at the end; `ease-in` starts slowly; `ease-out` ends slowly; `ease-in-out` does both. `cubic-bezier(x1, y1, x2, y2)` defines a custom curve, and `steps(n)` jumps in `n` discrete steps. The `linear()` function, which takes a list of points and can describe bounce or spring shapes, is supported in current Chrome, Edge, Firefox and Safari (since late 2023).
- **`transition-delay`** waits before starting. A negative delay starts the transition part-way through.

The shorthand puts them together. The first time value is the duration and the second is the delay:

```css title="shorthand.css"
.card {
  transition: transform 200ms ease-out, box-shadow 200ms ease-out 50ms;
}
```

Here `transform` starts at once and `box-shadow` starts 50 ms later. Each comma-separated group is one transition.

### Easing in practice

Easing matters more than duration for how motion feels. Elements *entering* the screen usually use `ease-out`: they arrive quickly and settle, so the user sees the new content without waiting. Elements *leaving* usually use `ease-in`: they start slowly and accelerate away. `linear` looks mechanical for movement but is right for things like progress bars or rotating spinners where constant speed is the point.

Durations for interface feedback are short: roughly 100–200 ms for hover and press states, 200–400 ms for panels and larger movements. Longer than that and the interface starts to feel slow, because the user has to wait for the motion before they can act.

## What can be transitioned

The browser can only animate between two values if it knows how to compute the values in between, called **interpolation**. Each CSS property has an **animation type** in its specification:

| Animation type | Examples | Behaviour |
|---|---|---|
| By computed value | `width`, `opacity`, `color`, `transform`, `box-shadow` | Smooth interpolation |
| Discrete | `display`, `visibility`, `font-family`, `justify-content` | Flips from one value to the other |
| Not animatable | `transition-*` themselves, `animation-*` | Never animated |

Colours interpolate per channel, lengths numerically, transforms function by function when the lists match. Two subtleties catch people.

**Keywords like `auto` cannot be interpolated.** `height: 0` to `height: auto` jumps, because the browser has no number for `auto` to interpolate towards. The common workarounds are animating `max-height` to a value larger than the content (which gets the timing wrong, since most of the duration is spent on height the content does not use), animating `grid-template-rows` from `0fr` to `1fr` on a grid wrapper, or the new `interpolate-size: allow-keywords` property, which enables keyword interpolation in Chromium 129 and later but was not in Firefox or Safari as of 2025, so treat it as progressive enhancement.

**`visibility` is discrete but special.** When one end is `visible`, the interpolated value is `visible` for the whole transition. That is useful: transitioning `opacity` together with `visibility` lets an element fade out and *then* become invisible to clicks and screen readers.

```css title="fade.css"
.toast {
  opacity: 0;
  visibility: hidden;
  transition: opacity 200ms ease-in, visibility 200ms;
}

.toast.is-open {
  opacity: 1;
  visibility: visible;
  transition: opacity 200ms ease-out, visibility 0s;
}
```

### The display: none problem

`display` used to be impossible to transition: an element with `display: none` has no box, so there is nothing to animate from, and switching to `display: none` removes the box before any fade can be seen. Two newer features fix this in supporting browsers. `transition-behavior: allow-discrete` lets discrete properties like `display` take part in a transition, flipping at the end when hiding. `@starting-style` gives an element a "before" style for its first style update, so an element that just appeared (or was just inserted) has something to transition from. Both are in Chrome 117+, Safari 17.4+ and Firefox (`@starting-style` from 129). The `visibility` pattern above works everywhere and is still the safe default.

## How transitions run

When the style system recomputes an element and finds that a property listed in `transition-property` has a new computed value, it creates a transition from the **before-change style** to the new value and starts sampling it every frame. A few consequences follow.

**The change must happen between two style computations.** If JavaScript adds an element to the page and sets its final style in the same task, the browser never computed the "before" style, so there is nothing to transition from. This is why old code forces a style read (for example `el.offsetWidth`) between the two writes, and why `@starting-style` exists.

**Interrupted transitions reverse sensibly.** If you hover a button for half of a 200 ms transition and then move away, the browser does not start a full 200 ms trip back. The specification shortens the reverse transition in proportion to how far the forward one got, so the button returns in about 100 ms from where it was. Without this, quick hover in and out would look sluggish.

**Transitions fire events.** `transitionrun`, `transitionstart`, `transitionend` and `transitioncancel` are dispatched on the element. `transitionend` fires once per property that finished, so a transition on `transform` and `opacity` fires it twice; check `event.propertyName`. It does not fire if the transition was cancelled, for example because the element was set to `display: none` mid-transition, so code that waits for it to clean up should also have a fallback.

## Compositor-Safe Animation {#b5-compositor-safe-motion}

**Compositor-safe animation** means animating only properties that the browser can update without re-running layout or paint, so each frame is just the compositor moving or fading an already-painted layer. In practice that means `transform` and `opacity` (and, in most engines, `filter`). Animations that stay on those properties remain smooth even when the main thread is busy with JavaScript.

### Why some properties are expensive

Every frame the browser may run these steps for changed elements: **style** (compute values), **layout** (compute sizes and positions), **paint** (record drawing commands and rasterise pixels), and **composite** (combine painted layers into the final image). The details are in [[b3-render-steps]] and [[b3-compositing]].

What a property costs depends on which steps it invalidates:

| Property animated | Steps re-run each frame | Typical cost |
|---|---|---|
| `width`, `height`, `top`, `left`, `margin`, `padding`, `font-size` | Style, layout, paint, composite | Highest: layout can affect siblings and parents |
| `background-color`, `color`, `box-shadow`, `border-radius` | Style, paint, composite | Medium: repaint of the element's area |
| `transform`, `opacity` | Composite only (once the element has its own layer) | Lowest |

Animating `left` from `0` to `300px` means that, sixty times per second, the browser recalculates the element's position and possibly everything around it, then repaints. Animating `transform: translateX(300px)` moves the same pixels without either. A transform does not change layout at all: the element keeps its original space in the flow, and neighbours do not move. That is exactly why it is cheap, and also why it is not a drop-in replacement when you *want* neighbours to move.

### The compositor thread

Modern browsers run compositing on a separate **compositor thread** (see [[b3-compositor-thread]]). When an element is on its own **compositor layer** and only its `transform` or `opacity` is animating, the compositor can run the animation by itself, producing new frames without asking the main thread. If a long JavaScript task blocks the main thread for 300 ms, a compositor-driven transform keeps moving while a `left` animation freezes for those 300 ms. This applies to CSS transitions and animations and to the Web Animations API; it does not apply to motion you drive yourself from JavaScript (setting `style.transform` in a `requestAnimationFrame` loop still needs the main thread for every frame).

### Layer promotion and will-change

An element gets its own layer when the browser decides it is worth it; an active transform or opacity animation usually triggers that. You can hint ahead of time with `will-change`:

```css title="drawer.css"
.drawer {
  transform: translateX(-100%);
  transition: transform 250ms ease-out;
}

.drawer.is-open {
  transform: translateX(0);
}

/* Promote only while the drawer can be interacted with, not permanently */
.drawer-container:hover .drawer,
.drawer.is-open {
  will-change: transform;
}
```

`will-change` is a hint, not a speed switch. Each layer costs GPU memory proportional to its pixel size, and promoting hundreds of elements (`* { will-change: transform; }`) can make a page slower or crash it on low-memory phones. Use it sparingly, on elements about to animate, and remove it afterwards when practical. Promotion also creates a stacking context, which can change how `z-index` behaves; see [[b5-stacking-context]].

### Translating common effects

Most motion can be rewritten in terms of transform and opacity:

- **Slide in** — `transform: translateX(...)` instead of `left` or `margin-left`.
- **Grow or expand** — `transform: scale(...)`, accepting that text scales too; for size changes that must reflow content, animate the real size and keep the element small.
- **Shadow on hover** — instead of animating `box-shadow`, put the larger shadow on a pseudo-element and fade its `opacity`.
- **Reorder in a list** — the FLIP technique (First, Last, Invert, Play): measure the old position, apply the new layout, apply a transform that puts the element back where it was, then transition the transform to zero.

```css title="shadow-hover.css"
.card {
  position: relative;
  transition: transform 150ms ease-out;
}

.card::after {
  content: "";
  position: absolute;
  inset: 0;
  border-radius: inherit;
  box-shadow: 0 12px 24px rgb(0 0 0 / 0.2);
  opacity: 0;
  transition: opacity 150ms ease-out;
  pointer-events: none;
}

.card:hover {
  transform: translateY(-2px);
}

.card:hover::after {
  opacity: 1;
}
```

The shadow is painted once onto the pseudo-element's layer; hovering only changes its opacity and the card's transform.

> [!NOTE] Measure, do not assume
> Compositor rules differ slightly between engines and versions, and a small element repainting its background is often cheap enough. Use the browser's performance panel (paint flashing and the frames track) to confirm a stutter before rewriting an animation. These behaviours were described from the engines' documentation and were not measured for this lesson.

## Common mistakes

**No duration.** `transition-property: opacity` alone does nothing, because `transition-duration` defaults to `0s`.

**`transition: all`.** It animates every property that changes, including ones you did not intend (a layout property changed by a media query, a colour set by a theme switch), and costs the browser a check of every property. List the properties you mean.

**Putting the transition only on the hover state.** `.button:hover { transition: ... }` animates entering hover, but when the hover ends the rule stops matching, the transition declaration goes with it, and the button snaps back. Put the transition on the base rule, unless you want different in and out timings, in which case declare one on each.

**Expecting `height: auto` or `display` to animate.** They do not, for the reasons above; use the grid, `visibility` or `@starting-style` patterns.

**Animating layout properties for movement.** Use `transform`; reserve `width`, `top` and friends for cases where surrounding layout must actually change.

**Ignoring motion preferences.** Some users get dizzy from motion. Respect `prefers-reduced-motion`, covered in [[b5-animations#b5-prefers-reduced-motion|prefers-reduced-motion]].

## Interview perspective

A common question is "why is animating `transform` faster than animating `left`?" A strong answer names the pipeline: `left` changes geometry, so layout and paint run every frame on the main thread; `transform` is applied at composite time to an already-painted layer, and can be run by the compositor thread even when JavaScript is busy. Follow up by mentioning the cost side: layers use memory, so `will-change` is a targeted hint.

Another is "a hover transition works going in but snaps going out, why?", which tests whether you know the transition must be declared on the state being returned to. "How would you animate an accordion opening?" tests the `auto` problem: mention `grid-template-rows: 0fr` to `1fr`, or `max-height` with its timing flaw, or `interpolate-size` with its support caveat.

```quiz
Q: A button has `transition: transform 200ms` in its base rule and `transform: scale(1.1)` on `:hover`. The user hovers for 100 ms and then leaves. What happens?
- [ ] The button finishes growing to 1.1, then shrinks over 200 ms
- [ ] The button snaps back to scale 1 instantly
- [x] The button reverses from its current scale, taking roughly 100 ms to return
- [ ] Nothing animates because the hover was shorter than the duration
> Interrupted transitions reverse from the current value, and the specification shortens the
> reverse in proportion to how far the forward transition got. It does not finish first, and it
> does not snap, because the transition is declared on the base rule that applies when hover ends.
```

```quiz
Q: Which change can a browser animate entirely on the compositor thread once the element has its own layer?
- [ ] `left: 0` to `left: 200px`
- [ ] `width: 100px` to `width: 300px`
- [ ] `background-color: white` to `background-color: black`
- [x] `opacity: 0` to `opacity: 1`
> Opacity (like transform) is applied when layers are composited, so no layout or paint is
> needed. `left` and `width` change geometry and need layout; `background-color` needs a repaint.
```

## Practice

1. Build a button with hover and `:focus-visible` states that change `background-color` and `transform: translateY(-1px)`, with different easing for entering and leaving.
2. Build a dropdown that fades and slides in using only `opacity`, `transform` and `visibility`, and confirm with the keyboard that it cannot be tabbed into while hidden.
3. Build an accordion using the `grid-template-rows: 0fr` / `1fr` technique and compare it with a `max-height` version with a very large maximum.

## Quick revision {#quick-revision}

- A transition animates a property between its old and new computed values when it changes; it never starts on its own.
- Longhands: `transition-property`, `-duration` (default `0s`), `-timing-function` (default `ease`), `-delay`. In the shorthand, the first time is duration, the second is delay.
- Entering: `ease-out`; leaving: `ease-in`; feedback 100–200 ms, panels 200–400 ms.
- `auto` and discrete properties do not interpolate; use grid `0fr`→`1fr`, `visibility` + `opacity`, or `@starting-style` with `transition-behavior: allow-discrete`.
- Interrupted transitions reverse from the current value with a shortened duration.
- `transitionend` fires per property and not at all when cancelled.
- Compositor-safe: `transform` and `opacity` skip layout and paint and can run on the compositor thread; layout properties are the most expensive.
- `will-change` promotes a layer: costs memory, creates a stacking context, use sparingly.

## Key takeaways {#key-takeaways}

- Transitions describe how to arrive at a new value; the cascade decides the value.
- Declare transitions on the base state and list specific properties instead of `all`.
- Only interpolable values animate smoothly; keywords like `auto` and `display: none` need dedicated techniques.
- Animate `transform` and `opacity` for movement and fades so frames stay smooth even when the main thread is busy.
- Layer promotion is a trade of memory for smoothness; measure before optimising.
