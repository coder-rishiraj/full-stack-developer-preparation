---
summary: Nesting one requestAnimationFrame inside another delays code until the browser has rendered a frame. You will learn why a single rAF is not enough to start a CSS transition from a fresh state, what the double rAF actually guarantees, and the cheaper or more precise alternatives.
difficulty: intermediate
minutes: 25
objectives:
  - Explain why a style set and changed within the same frame produces no CSS transition
  - Trace which frame each callback of a double rAF runs in and what has been rendered by then
  - Choose between double rAF, a forced style flush, transitionstart events and @starting-style
  - Use double rAF to run code after a paint without misrepresenting what it guarantees
---

## Introduction

A common bug report goes like this: "I add an element with `opacity: 0`, then set `opacity: 1` so it fades in, but it just appears. There is no transition." The code is not wrong in intent. The problem is timing. A CSS transition runs when the browser sees a property change from one **computed style** to another. If both changes happen before the browser recalculates styles, it only ever sees the final value. There was no "before" state for it to transition from.

Developers often reach for `requestAnimationFrame` to fix this, find that one is sometimes not enough, and discover the **double rAF**: a rAF callback that schedules a second rAF, and does the work in the inner one.

```js
requestAnimationFrame(() => {
  requestAnimationFrame(() => {
    // runs after the browser has rendered at least one frame
  });
});
```

This short lesson explains why that works, what it really guarantees, and when a different tool is better. The pattern's name in this curriculum, "double buffer", borrows from graphics, where one buffer is shown while the next is drawn; the analogy is loose — what the pattern gives you is "one full rendering step between my two pieces of work".

## Before you start

- **rAF callback timing** — callbacks run before style, layout and paint; callbacks scheduled from inside a rAF callback run in the next frame. See [[b3-raf-callback-timing]].
- **Measuring layout** — forced style and layout, read/write ordering. See [[b3-raf-measure-layout]].
- **The rendering steps** — style, layout, paint and compositing. See [[b3-style-layout-paint-order]].

## Why one rAF is not enough

Follow the fade-in through the frames. Suppose the code runs in a click handler:

```js title="fade-single.js"
button.addEventListener('click', () => {
  panel.style.opacity = '0';           // starting state (panel has a transition on opacity)
  requestAnimationFrame(() => {
    panel.style.opacity = '1';         // target state
  });
});
```

The click handler runs as a task and sets `opacity: 0`. No style recalculation happens yet. At the next rendering opportunity the browser runs rAF callbacks *before* recalculating styles, so `opacity: 1` is set — and only then does style recalculation run. It sees `1` as the new value, and the starting `0` was never computed. Whether a transition appears depends on what the panel's computed opacity was *before* the click: if it was already `1`, nothing visibly changes.

The single rAF moved the second write to a different *task*, but not to the other side of a style recalculation. That is the whole issue.

## Double rAF Pattern {#b3-raf-double-buffer}

The **double rAF pattern** schedules work in a rAF callback nested inside another rAF callback. Because a callback registered during the rAF step always runs in the *following* rendering opportunity ([[b3-raf-callback-timing]]), the inner callback runs one full rendering step after the outer one — after the browser has recalculated styles, laid out and painted the frame that the outer callback belonged to.

```js title="fade-double.js"
button.addEventListener('click', () => {
  panel.style.opacity = '0';
  requestAnimationFrame(() => {        // frame N: runs before frame N's style pass
    requestAnimationFrame(() => {      // frame N+1: frame N, with opacity 0, was rendered
      panel.style.opacity = '1';       // now a real change from 0 to 1: transition runs
    });
  });
});
```

This needs a page and was not run for this lesson. The timeline makes the guarantee concrete:

| When | What happens | Computed opacity |
|---|---|---|
| Click task | `opacity = '0'` written; outer rAF scheduled | old value (not recalculated) |
| Frame N, rAF step | Outer callback runs, schedules inner | old value |
| Frame N, style/layout/paint | Browser computes and paints `0` | **0** |
| Frame N+1, rAF step | Inner callback writes `opacity = '1'` | 0 |
| Frame N+1, style | Change from 0 to 1 detected; transition starts | animating |

So the double rAF delays your work until **after at least one style recalculation, layout and paint** of the earlier state. It does not promise that the pixels are already on the screen — compositing and display happen later, on other threads — and it costs one to two frames of delay, roughly 16–33 ms at 60 Hz, which is visible in fast interactions.

### Other uses

The same "after a rendering step" timing is used to:

- **Measure render cost.** Record `performance.now()` before a DOM update and again in a double rAF; the difference approximates how long until the update was rendered. Tools often combine rAF with a `MessageChannel` or `setTimeout(0)` instead, which runs as a task right after the frame's rendering work.
- **Wait for a mounted element's first paint** before starting an expensive follow-up, so the user sees content sooner.
- **Defer non-urgent work** past the next frame without the longer and unpredictable delay of `requestIdleCallback` ([[b3-idle-callback]]).

### What the pattern does not do

It does not wait for images to decode, fonts to load or the compositor to finish. It does not run in hidden tabs (rAF is paused there, so the inner callback waits too). And nesting a third rAF adds delay without adding any new guarantee.

## Alternatives

**Force a style recalculation.** Reading a value that requires up-to-date styles makes the browser compute the starting state synchronously:

```js title="fade-reflow.js"
panel.style.opacity = '0';
getComputedStyle(panel).opacity;   // forces style recalculation: 0 is now the computed value
panel.style.opacity = '1';         // transition from 0 to 1 starts this frame
```

This starts the transition in the very next frame, with no delay. The cost is a forced style (and possibly layout, if you read a layout property such as `offsetWidth`) — cheap for one element, expensive inside a loop ([[b3-raf-measure-layout]]). Many libraries use exactly this.

**`@starting-style`.** For elements that are inserted or switch from `display: none`, CSS now has a way to declare the "before" state directly, so no JavaScript timing is needed:

```css title="panel.css"
.panel {
  opacity: 1;
  transition: opacity 200ms;
}
@starting-style {
  .panel { opacity: 0; }   /* used as the start value on the element's first style */
}
```

`@starting-style` is supported in Chrome and Edge 117+, Safari 17.5+ and Firefox 129+. Where available, it is the clearest fix for enter transitions.

**Web Animations API.** `panel.animate([{ opacity: 0 }, { opacity: 1 }], 200)` states both keyframes explicitly, so there is no dependence on a previously computed style at all.

| Approach | Delay before animation starts | Cost and caveats |
|---|---|---|
| Double rAF | One to two frames | No forced work; paused in hidden tabs |
| Forced style read | None | Forced style/layout; dangerous in loops |
| `@starting-style` | None | CSS only; for first style of an element |
| `element.animate()` | None | Keyframes explicit; no transition-based CSS reuse |

## Common mistakes

> [!MISTAKE] Using a single rAF for enter transitions
> One rAF moves the write to the next frame's rAF step, which still comes *before* that frame's style recalculation. The start state is never computed.

- **Assuming double rAF means "pixels are on screen".** It means a rendering step happened on the main thread. Display timing is not observable this way.
- **Stacking nested rAFs inside a loop** over many elements. Schedule one double rAF for the whole batch.
- **Using `setTimeout(fn, 0)` instead.** It may run before the next rendering opportunity, in which case it behaves no better than doing nothing.

## Interview perspective

When asked "why does my transition not run when I add a class right after inserting the element?", explain computed style: the transition needs a style recalculation to observe the starting value. Offer fixes in order of preference — `@starting-style` or `element.animate()` for new code, a forced style read for an immediate start, or a double rAF to avoid forced work at the cost of a frame — and explain that one rAF fails because it runs before the style pass.

## Practice

1. Build a toast that slides in when added to the DOM, three ways: double rAF, `getComputedStyle` read and `@starting-style`. Compare the delays in the Performance panel.
2. Use a double rAF to log how long a list of 1,000 new rows takes to render, and compare with a `MessageChannel` posted from inside a single rAF.

```quiz
Q: Why does a single requestAnimationFrame fail to start a fade-in transition after setting `opacity: 0`?
- [ ] rAF callbacks cannot change styles
- [x] The rAF callback runs before that frame's style recalculation, so the starting value is never computed
- [ ] Transitions ignore changes made in rAF callbacks
- [ ] rAF runs after paint, which is too late
> In each rendering opportunity, rAF callbacks run first and style recalculation second, so both writes are seen as one change to the final value. A nested rAF moves the second write to after a full rendering step.
```

```quiz
Q: What does the inner callback of a double rAF guarantee?
- [ ] The frame is visible on the physical display
- [ ] All images and fonts have loaded
- [x] At least one style recalculation, layout and paint step has run since the outer callback
- [ ] Exactly 33.3 ms have passed
> The inner callback is registered during frame N's rAF step, so it runs in frame N+1, after frame N's rendering work. Display, decoding and font loading are separate and not guaranteed, and the delay depends on the refresh rate and main-thread load.
```

## Quick revision {#quick-revision}

- A transition needs a computed "before" value; set-then-change within one style pass produces no transition.
- Single rAF: still before that frame's style recalculation — not enough.
- Double rAF: inner callback runs in the next frame, after style, layout and paint of the previous one. Costs one to two frames; paused in hidden tabs.
- Alternatives: forced style read (`getComputedStyle(el).opacity`) for an immediate start; `@starting-style` (Chrome 117+, Safari 17.5+, Firefox 129+); `element.animate()` with explicit keyframes.
- Also used to run code after a render (timing measurements, deferring follow-up work).

## Key takeaways {#key-takeaways}

- The double rAF exists because rAF callbacks run *before* style recalculation in each frame.
- Nesting gives one full rendering step between two pieces of work, which is what an enter transition's starting state needs.
- It guarantees main-thread rendering work has happened, not that pixels have reached the screen.
- Prefer `@starting-style` or the Web Animations API for new code; use a forced style read when you need the animation to start immediately.
