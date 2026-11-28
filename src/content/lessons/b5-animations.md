---
summary: CSS animations run motion defined by `@keyframes`, with their own timeline, iteration count and direction, independent of any state change. You will learn how keyframes are interpolated, what each `animation-*` property controls, how fill modes and play state work, and how to respect users who ask for reduced motion.
difficulty: beginner
minutes: 45
objectives:
  - Write `@keyframes` rules with percentages, `from`/`to` and per-keyframe easing
  - Explain each `animation-*` longhand and read the `animation` shorthand
  - Predict what an element looks like before and after an animation using `animation-fill-mode`
  - Choose between a transition and an animation for a given interaction
  - Implement `prefers-reduced-motion` so motion is reduced without breaking the interface
---

## Introduction

A [[b5-transitions|transition]] only runs when a value changes, and only between two values. That leaves a lot of motion it cannot express: a loading spinner that rotates forever, a skeleton screen that shimmers, an attention pulse that grows and shrinks three times, an entrance that overshoots and settles. Those need motion that has its own timeline and more than two states.

**CSS animations** provide that. You define the motion once in a named **`@keyframes`** rule, a list of styles at points along the timeline, and attach it to elements with the `animation` properties. The animation starts as soon as the element has the animation applied, runs for as many iterations as you say, and can alternate direction, pause and hold its final state.

This lesson covers the keyframes syntax in [[b5-animations#b5-keyframes|@keyframes]], the controlling properties, how animations interact with the cascade, and accessibility in [[b5-animations#b5-prefers-reduced-motion|prefers-reduced-motion]].

## Before you start

- [[b5-transitions]] — easing functions, interpolation and why `auto` does not animate all apply here unchanged.
- [[b5-compositor-safe-motion]] — which properties are cheap to animate. Animations run every frame, often forever, so this matters even more than for transitions.

## The intuition

If a transition is "glide to wherever the CSS now says", an animation is a short film you have storyboarded. The `@keyframes` rule is the storyboard: at 0% the box looks like this, at 50% like this, at 100% like that. The browser draws the frames in between. The `animation` properties are the projector settings: how long the film is, how many times to play it, whether to play it backwards on alternate runs, and whether to leave the last frame on screen when it ends.

## @keyframes {#b5-keyframes}

The **`@keyframes`** at-rule defines a named animation as a sequence of **keyframes**: style blocks attached to positions along the animation's timeline, written as percentages. The browser interpolates between neighbouring keyframes to produce every frame in between.

```css title="pulse.css"
@keyframes pulse {
  0% {
    transform: scale(1);
    opacity: 1;
  }
  50% {
    transform: scale(1.15);
    opacity: 0.7;
  }
  100% {
    transform: scale(1);
    opacity: 1;
  }
}

.badge {
  animation: pulse 1.2s ease-in-out 3;
}
```

The badge grows to 115% and fades a little halfway through each 1.2 s cycle, returns to normal, and does this three times. Here is how the parts work.

### Selectors and grouping

`from` is the same as `0%` and `to` is the same as `100%`. Several positions can share a block: `0%, 100% { transform: scale(1); }` makes the pulse above shorter to write. Keyframes do not have to be written in order, but writing them in order keeps them readable.

### Missing keyframes and missing properties

If there is no `0%` or `100%` keyframe, the browser uses the element's current computed value (what it would be without the animation) for that end. This lets one animation start from wherever an element is:

```css title="fade-in.css"
@keyframes fade-in {
  from {
    opacity: 0;
  }
  /* no "to": ends at the element's own opacity */
}
```

The same rule applies per property: a property that appears in some keyframes but not others is interpolated only between the keyframes that mention it, and the implicit ends fill in from the computed value.

### Easing per keyframe

`animation-timing-function` applies to *each segment between keyframes*, not to the whole animation. With `ease-in-out` on the pulse, the growth from 0% to 50% eases in and out, and so does the shrink from 50% to 100%. You can also set `animation-timing-function` inside a keyframe block; it then controls the segment that starts at that keyframe.

```css title="drop.css"
@keyframes drop {
  0% {
    transform: translateY(-100px);
    animation-timing-function: ease-in; /* accelerates while falling */
  }
  70% {
    transform: translateY(0);
    animation-timing-function: ease-out; /* slows on the small bounce */
  }
  85% {
    transform: translateY(-12px);
    animation-timing-function: ease-in;
  }
  100% {
    transform: translateY(0);
  }
}
```

### What cannot go in a keyframe

Properties that are not animatable are ignored inside keyframes, and so is `!important`: a declaration marked `!important` in a keyframe is dropped. Discrete properties (like `visibility`) are allowed and flip halfway between the two keyframes, unless one side is `visible` for `visibility`, which behaves as described in [[b5-transitions]].

### Names and scope

Keyframe names are global to the document. If two stylesheets define `@keyframes fade`, the one that comes last in the cascade wins entirely; the browser does not merge them. In large codebases this is a real collision risk, which is one reason tools like [[b5-css-architecture#b5-css-modules|CSS Modules]] also scope keyframe names.

## The animation properties

| Property | What it controls | Default |
|---|---|---|
| `animation-name` | Which `@keyframes` to run | `none` |
| `animation-duration` | Length of one iteration | `0s` |
| `animation-timing-function` | Easing per keyframe segment | `ease` |
| `animation-delay` | Wait before the first iteration; negative starts part-way | `0s` |
| `animation-iteration-count` | Number of iterations, may be fractional, or `infinite` | `1` |
| `animation-direction` | `normal`, `reverse`, `alternate`, `alternate-reverse` | `normal` |
| `animation-fill-mode` | Styles applied before and after the active period | `none` |
| `animation-play-state` | `running` or `paused` | `running` |

The shorthand accepts these in almost any order, except that the first time value is the duration and the second is the delay. Multiple animations are comma-separated: `animation: spin 1s linear infinite, fade-in 300ms ease-out;`.

`alternate` runs odd iterations forwards and even ones backwards, so a pulse can be written with only two keyframes. With `alternate`, easing is also reversed on backwards runs.

### Fill mode

By default an animation affects the element only while it is active, and the delay does not count as active. Before it starts and after it ends, the element shows its normal styles. That causes two familiar glitches: an element that should fade in appears at full opacity during the delay, and an element that animates to `opacity: 0` pops back to visible when the animation ends.

- **`forwards`** keeps the last keyframe's values after the animation ends.
- **`backwards`** applies the first keyframe's values during the delay.
- **`both`** does both.

```css title="staggered.css"
.list-item {
  animation: fade-in 300ms ease-out both;
}
.list-item:nth-child(2) { animation-delay: 60ms; }
.list-item:nth-child(3) { animation-delay: 120ms; }
```

With `both`, the second and third items stay invisible during their delays instead of flashing.

> [!WARNING] forwards is not the same as changing the style
> A filled animation's values override normal declarations, even later ones. If an element is held at `opacity: 0` by `forwards`, setting `opacity: 1` in CSS later has no effect while the animation stays applied. For a permanent state change, update the real style (for example, add a class) and remove the animation.

### Animations and the cascade

Animation values sit in their own cascade origin: they override every normal declaration, but `!important` declarations and transitions beat them (see [[b5-cascade-origin-order]]). Changing `animation-name` restarts the animation; changing the duration of a running animation updates it in place. Removing the animation property stops it at once with no transition back. To replay an animation from JavaScript, you remove it and re-add it after a style recalculation, or use the Web Animations API (`element.getAnimations()`), which exposes CSS animations as objects you can pause, seek and restart.

Events `animationstart`, `animationiteration`, `animationend` and `animationcancel` are dispatched on the element. An infinite animation never fires `animationend`.

### Transition or animation?

| Situation | Use |
|---|---|
| Responding to a state change (hover, open, selected) | Transition |
| Motion with more than two states, or loops | Animation |
| Motion when an element first appears | Animation, or a transition with `@starting-style` |
| Needs to reverse smoothly if interrupted | Transition |

Transitions reverse gracefully when the user changes their mind mid-way; animations do not reverse when the triggering class is removed, they stop. That makes transitions the better default for interactive state.

## Worked example: a loading spinner

```html title="spinner.html"
<div class="spinner" role="status">
  <span class="visually-hidden">Loading</span>
</div>

<style>
  @keyframes spin {
    to {
      transform: rotate(360deg);
    }
  }

  .spinner {
    width: 32px;
    height: 32px;
    border: 3px solid rgb(0 0 0 / 0.15);
    border-top-color: steelblue;
    border-radius: 50%;
    animation: spin 0.8s linear infinite;
  }

  .visually-hidden {
    position: absolute;
    width: 1px;
    height: 1px;
    overflow: hidden;
    clip-path: inset(50%);
    white-space: nowrap;
  }
</style>
```

The keyframes have only `to`, so the start is the element's own transform (`none`, equivalent to `rotate(0deg)`). `linear` keeps the speed constant, because easing would make the spinner lurch once per turn. `infinite` loops forever. Only `transform` changes, so the rotation can run on the compositor and keeps turning while the main thread is busy, which is exactly when a spinner is visible. `role="status"` with hidden text tells screen reader users that something is loading, since the motion itself conveys nothing to them.

## prefers-reduced-motion {#b5-prefers-reduced-motion}

**`prefers-reduced-motion`** is a CSS media feature that reports whether the user has asked their operating system to minimise non-essential motion. Its values are `reduce` (the user turned the setting on) and `no-preference`. Every current major browser supports it.

### Why it exists

For people with vestibular disorders, large movement on screen (parallax scrolling, zooming transitions, elements sliding across the page) can cause dizziness, nausea and headaches, sometimes lasting hours. Others find motion distracting, which matters for people with attention-related conditions. Operating systems added a switch for this: "Reduce motion" on macOS and iOS, "Show animations" (off) on Windows, "Remove animations" on Android, and similar settings in desktop Linux environments. Browsers expose it to pages through this media feature. Web Content Accessibility Guidelines (WCAG) 2.2 success criterion 2.3.3, "Animation from Interactions" (level AAA), asks that motion triggered by interaction can be disabled unless it is essential.

### Reduce, do not remove meaning

The goal is to reduce *motion*, not to remove feedback. A panel that slides in can instead fade in or appear instantly; the user still needs to see it open. A spinner may keep a slow rotation or switch to a pulsing opacity, because it still needs to show that something is happening. Fades and colour changes are generally acceptable; movement across distance, scaling, rotation, parallax and auto-playing motion are what to reduce.

```css title="reduced-motion.css"
.drawer {
  transform: translateX(-100%);
  transition: transform 300ms ease-out;
}
.drawer.is-open {
  transform: translateX(0);
}

@media (prefers-reduced-motion: reduce) {
  .drawer {
    /* same state change, no sliding: the drawer fades instead */
    transform: none;
    opacity: 0;
    visibility: hidden;
    transition: opacity 150ms, visibility 150ms;
  }
  .drawer.is-open {
    opacity: 1;
    visibility: visible;
  }
}
```

### Motion as an enhancement

A more robust structure is to write the static version first and add motion only for users with no preference. If the media query is unsupported or a new animation is added later, the default is calm:

```css title="opt-in.css"
.hero-title {
  opacity: 1;
}

@media (prefers-reduced-motion: no-preference) {
  .hero-title {
    animation: fade-in 400ms ease-out both, rise 400ms ease-out both;
  }
}

@keyframes fade-in {
  from { opacity: 0; }
}

@keyframes rise {
  from { translate: 0 16px; }
}
```

Many projects also add a global safety net that shortens all animations and transitions when `reduce` is set:

```css title="safety-net.css"
@media (prefers-reduced-motion: reduce) {
  *,
  *::before,
  *::after {
    animation-duration: 0.01ms !important;
    animation-iteration-count: 1 !important;
    transition-duration: 0.01ms !important;
    scroll-behavior: auto !important;
  }
}
```

The tiny non-zero duration (instead of `0s`) keeps `animationend` and `transitionend` events firing, so JavaScript that waits for them does not hang. The trade-off is that it is a blunt tool: it also removes motion that was essential or harmless. Treat it as a backstop, and still design specific reduced versions for important motion.

### Reading it from JavaScript

Motion driven by JavaScript (scroll-linked effects, carousels that auto-advance, canvas animations, animation libraries) is not affected by CSS media queries, so it must check the preference itself with `window.matchMedia('(prefers-reduced-motion: reduce)')`, read its `matches` boolean, and listen for its `change` event, because users can toggle the setting while the page is open. Popular libraries such as Motion (formerly Framer Motion) offer a hook or option that reads this for you. This was not run here because it needs a browser.

> [!TIP] Test it
> Turn on your operating system's reduce-motion setting, or use the rendering panel in Chromium DevTools or Firefox's preferences to emulate `prefers-reduced-motion: reduce`, and walk through every animated part of the interface.

## Common mistakes

**Forgetting the fill mode.** Elements flash before a delayed entrance or snap back after an exit. Use `both` for entrances, and for exits change the real style when the animation ends.

**Animating layout properties in a loop.** An infinite animation on `width` or `top` runs layout every frame for as long as the page is open, draining battery. Use `transform`.

**Using an animation for interactive state.** Toggling a class that runs an "open" animation, then removing it, makes the element snap closed. A transition reverses properly.

**Colliding keyframe names.** Two `@keyframes fade` rules from different files silently replace each other.

**Treating reduced motion as "disable everything".** Users still need feedback; replace movement with fades or instant changes rather than removing state changes.

## Interview perspective

Expect "transition vs animation": transitions react to state changes between two values and reverse when interrupted; animations run their own multi-step timeline, can loop and start without a state change. Expect "what does `animation-fill-mode: forwards` do and what is its downside?" (it holds the last frame but overrides later style changes). Accessibility-aware interviewers ask how you handle `prefers-reduced-motion`; a strong answer mentions vestibular disorders, the opt-in `no-preference` pattern, reducing rather than removing feedback, and checking `matchMedia` for JavaScript-driven motion.

```quiz
Q: An element has `animation: fade-in 300ms ease-out 500ms` and the keyframes start at `opacity: 0`. Its normal style is `opacity: 1`. What does the user see during the first 500 ms?
- [ ] Nothing, because the element is at opacity 0 from the start
- [x] The element at full opacity, which then jumps to 0 and fades in
- [ ] The element fading in slowly over 800 ms
- [ ] The element at opacity 0.5
> With the default `animation-fill-mode: none`, keyframe values only apply while the animation is
> active, and the delay is not part of that. The element shows its normal `opacity: 1`, jumps to 0
> when the animation starts and then fades. `backwards` or `both` applies the first keyframe during
> the delay and fixes the flash.
```

```quiz
Q: What is the best response to `prefers-reduced-motion: reduce` for a side panel that slides in?
- [ ] Never open the panel
- [ ] Keep the slide but make it twice as fast
- [x] Open the panel with a short fade or instantly, without the sliding movement
- [ ] Nothing, because the setting only affects the operating system
> The preference asks for less motion, not less functionality. Movement across distance is the
> trigger to avoid, so a fade or instant change keeps the feedback. A faster slide is still a slide,
> and browsers expose the OS setting to pages precisely so they can respond to it.
```

## Practice

1. Write a skeleton-loading shimmer with one `@keyframes` rule animating `transform` on a pseudo-element, and a reduced-motion version that shows a static placeholder.
2. Build a staggered list entrance with `animation-delay` and `fill-mode: both`, then wrap it in a `no-preference` media query.
3. Rewrite a three-keyframe pulse as a two-keyframe animation using `animation-direction: alternate`, and explain why the iteration count must change.

## Quick revision {#quick-revision}

- `@keyframes name { from {} 50% {} to {} }`; missing `0%`/`100%` use the element's computed value; `!important` and non-animatable properties inside keyframes are ignored.
- Easing applies to each segment between keyframes; can be set per keyframe.
- Keyframe names are global; the last definition wins entirely.
- Longhands: name, duration, timing-function, delay (negative starts part-way), iteration-count (`infinite`), direction (`alternate`), fill-mode, play-state.
- Fill: `backwards` applies the first frame during the delay, `forwards` holds the last frame, `both` does both; filled values override later normal styles.
- Animation origin beats normal declarations; `!important` and transitions beat animations.
- Transitions for interactive state (they reverse); animations for loops, multi-step and entrances.
- `prefers-reduced-motion: reduce` comes from the OS setting; reduce movement, keep feedback; prefer opt-in via `no-preference`; JavaScript checks `matchMedia` and listens for `change`.

## Key takeaways {#key-takeaways}

- An animation is a timeline defined once with `@keyframes` and applied with `animation-*` properties; it does not need a state change to run.
- Fill mode decides what the element looks like before and after the animation and causes most flash bugs.
- Loops run forever, so keep them on `transform` and `opacity`.
- Choose transitions for state the user can toggle and animations for self-running motion.
- Respect `prefers-reduced-motion` by replacing movement with calmer feedback, ideally by making motion opt-in.
