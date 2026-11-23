---
summary: Most real requestAnimationFrame code follows a handful of patterns. You will learn the single shared loop, the "schedule once per frame" flag, the game loop with delta time and fixed timesteps, and scroll-linked animation that stays smooth without blocking scrolling.
difficulty: intermediate
minutes: 45
objectives:
  - Implement a rAF loop that starts on demand, stops when idle and cancels cleanly
  - Coalesce many events into one update per frame with a scheduled flag
  - Design a game loop with delta time, a fixed-timestep accumulator and interpolation
  - Build scroll-linked effects that read scroll position cheaply and write only compositor-friendly styles
  - Choose between a rAF pattern, CSS scroll-driven animations and IntersectionObserver
---

## Introduction

[[b3-raf]] explained what `requestAnimationFrame` does: it runs your callback once, just before the browser renders the next frame, and passes a frame timestamp. Knowing the API is not the same as knowing how to structure code around it. Real animation code has to answer questions the API leaves open. How do you stop a loop when nothing is moving? What if fifty events arrive in one frame? How do you keep physics stable on a laptop that drops frames? How do you tie an effect to scrolling without making scrolling stutter?

This lesson collects the patterns that answer those questions. They appear in animation libraries, canvas games, charting tools, carousels and scroll-driven marketing pages, and in the internals of frameworks. Each pattern is small; the skill is recognising which one a problem needs.

## Before you start

- **requestAnimationFrame basics** — callbacks, timestamps, cancellation. See [[b3-raf]].
- **Frame budget** — roughly 16.7 ms per frame at 60 Hz, shared with style, layout and paint. See [[b3-frame-budget]].
- **Compositing** — why `transform` and `opacity` are cheap to animate. See [[b3-transform-opacity-compositing]].
- **Scroll events** — how and when they fire. See [[b3-scroll-events]].

## The intuition

Think of a newsroom that prints one edition per hour. Reporters phone in updates whenever they have news — sometimes ten in a minute, sometimes none for an hour. A sensible editor does not reprint the paper for every call. They note the latest facts and, when the press is about to run, write one consistent edition from them.

Every pattern in this lesson is a variation on that editor. Events and state changes arrive at their own pace; the screen updates at the frame rate; your job is to collect inputs cheaply between frames and do the visual work once, at the frame.

## Pattern 1: schedule at most once per frame

The simplest and most widely useful pattern does not run a continuous loop at all. Many inputs — `pointermove`, `resize`, `input`, WebSocket messages — can arrive several times within one frame. Updating the DOM for each is wasted work, because only the last update before the frame is visible.

```js title="coalesce.js"
let latest = null;
let scheduled = false;

window.addEventListener('pointermove', (e) => {
  latest = { x: e.clientX, y: e.clientY }; // cheap: remember, do not render
  if (scheduled) return;                   // a frame is already booked
  scheduled = true;
  requestAnimationFrame(() => {
    scheduled = false;                     // allow the next frame to be booked
    cursor.style.transform = `translate(${latest.x}px, ${latest.y}px)`;
  });
});
```

The event handler does two cheap things: store the newest value and book a frame if none is booked. The rAF callback reads the newest value once and writes the DOM once. Resetting `scheduled` at the *start* of the callback means an event arriving during the frame books the following one. This is often called **rAF throttling**: unlike a timer-based throttle, it adapts to the real frame rate and never fires more often than the screen can show.

## Pattern 2: a shared loop that sleeps when idle

When several things animate at once, run one loop rather than one per animation. The loop keeps a set of active animations, calls each with the same timestamp, removes finished ones, and stops requesting frames when the set is empty.

```js title="ticker.js"
const active = new Set();
let frameId = 0;

function frame(now) {
  for (const anim of active) {
    if (anim(now) === false) active.delete(anim); // animation says it is done
  }
  frameId = active.size ? requestAnimationFrame(frame) : 0; // sleep when idle
}

export function add(anim) {
  active.add(anim);
  if (!frameId) frameId = requestAnimationFrame(frame);    // wake up on demand
  return () => active.delete(anim);                         // per-animation cancel
}
```

One loop means one timestamp for everything, so animations stay synchronised. It also means an idle page requests no frames at all — important on battery-powered devices, where a loop that runs forever doing nothing keeps the CPU awake. Libraries such as GSAP and Motion use this design internally.

## Game Loop Pattern {#b3-raf-game-loop}

A **game loop** is the code that, every frame, reads input, advances the state of a simulation (positions, velocities, collisions, timers), and draws the result. Browser games, physics demos, particle effects and interactive canvas charts all have one. In the browser, the loop is driven by `requestAnimationFrame`, and the interesting design question is how the *simulation* handles time when frames arrive at uneven intervals.

### Version 1: variable timestep (delta time)

The first idea is to measure how much time passed since the previous frame and advance the simulation by exactly that much:

```js title="variable-step.js"
let last = null;

function loop(now) {
  if (last === null) last = now;
  const dt = Math.min((now - last) / 1000, 0.1); // seconds, clamped after pauses
  last = now;

  update(dt);   // e.g. x += velocity * dt
  render();
  requestAnimationFrame(loop);
}
requestAnimationFrame(loop);
```

This already fixes the refresh-rate problem: an object with `velocity = 200` moves 200 pixels per second on 60 Hz and on 144 Hz displays. The clamp to 0.1 s matters: when a hidden tab becomes visible, rAF resumes and the first `dt` could be minutes, which would teleport every object.

Variable timesteps are fine for simple motion. They become a problem once the simulation involves collisions, springs or gravity integrated step by step. Those calculations give slightly different results for different step sizes — a ball might clear a wall at 60 Hz and pass through it during a 50 ms hitch — and the game becomes non-deterministic: the same inputs produce different outcomes on different machines.

### Version 2: fixed timestep with an accumulator

The standard fix, popularised by Glenn Fiedler's article "Fix Your Timestep!", separates two clocks. **Rendering** happens once per rAF callback, at whatever rate the display allows. **Simulation** advances in fixed steps — say exactly 1/60 s — as many times as needed to catch up with real time. An **accumulator** holds the leftover time that is not yet enough for a full step.

The program below drives such a loop with made-up timestamps, so you can see the numbers in Node. In a page, `frame` would be the rAF callback and `now` its timestamp.

```js title="fixed-step.js"
// Fixed-timestep game loop driven by made-up frame timestamps.
const STEP = 1000 / 60;        // simulate physics at exactly 60 updates per second
const MAX_FRAME = 250;         // ignore huge gaps (tab was hidden, debugger paused)

let accumulator = 0;
let last = null;
let updates = 0;
const ball = { x: 0, prevX: 0, v: 120 }; // v in pixels per second

function update(dtMs) {
  ball.prevX = ball.x;
  ball.x += ball.v * (dtMs / 1000);
  updates++;
}

function frame(now) {
  if (last === null) last = now;
  let delta = Math.min(now - last, MAX_FRAME);
  last = now;
  accumulator += delta;
  let steps = 0;
  while (accumulator >= STEP) {
    update(STEP);
    accumulator -= STEP;
    steps++;
  }
  const alpha = accumulator / STEP;      // how far we are into the next step
  const drawX = ball.prevX + (ball.x - ball.prevX) * alpha;
  console.log(`t=${now.toString().padStart(4)} steps=${steps} ` +
    `drawX=${drawX.toFixed(2)}`);
}

// 144 Hz frames, then a 40 ms stall, then a 5 s gap from a hidden tab.
for (const t of [0, 6.9, 13.9, 20.8, 27.8, 67.8, 5067.8]) frame(t);
console.log('total updates:', updates);
```

```output
t=   0 steps=0 drawX=0.00
t= 6.9 steps=0 drawX=0.00
t=13.9 steps=0 drawX=0.00
t=20.8 steps=1 drawX=0.50
t=27.8 steps=0 drawX=1.34
t=67.8 steps=3 drawX=6.14
t=5067.8 steps=15 drawX=36.14
total updates: 19
```

Walk through it. On the 144 Hz frames, less than one step's worth of time (16.7 ms) accumulates per frame, so most frames run **zero** updates and one occasionally runs one. When a 40 ms stall happens, the frame at 67.8 runs **three** updates to catch up, so the simulation stays in step with the wall clock. After the five-second gap, the delta is clamped to 250 ms, so the loop runs 15 updates rather than 300 — the game effectively pauses instead of fast-forwarding. In every case, `update` is called with the same `STEP`, so the physics are deterministic.

### Interpolation

If rendering simply drew `ball.x`, motion on a 144 Hz screen would look steppy: the position changes only on frames where an update ran. The last two lines fix this with **interpolation**. The loop keeps the previous and current simulated positions and draws a blend of them, weighted by `alpha` — how far real time has progressed into the next step. Rendering is therefore one step behind the simulation (16.7 ms here), which is why `drawX` is still 0 on the first frames. That small latency is the usual price for smooth, deterministic motion.

### Guarding against the spiral of death

If one `update` takes longer than `STEP` to compute, each frame accumulates more time than it can consume, runs more updates, takes even longer, and the page freezes. That feedback is called the **spiral of death**. The `MAX_FRAME` clamp bounds it: at most 250 ms of simulation is attempted per frame. Some games also cap the number of steps per frame and drop the remainder.

### Input and drawing

Input events arrive as separate tasks between frames. A clean design records them into an input state object (`keys.left = true`) in the event handlers and lets `update` read that state, so every simulation step sees consistent input. Drawing belongs in the render phase only, and for a `<canvas>` it means clearing and redrawing the scene from the current (interpolated) state. Keep `update` free of DOM reads: a layout read inside a hot loop is the easiest way to blow the frame budget ([[b3-raf-measure-layout]]).

> [!TIP] When a variable timestep is enough
> Tweening a UI element, a progress indicator or a decorative particle effect does not need a fixed timestep. Use the accumulator when the simulation's result must not depend on frame rate: collisions, multiplayer state, replays.

## Scroll-Synced Animation {#b3-raf-scroll-sync}

A **scroll-synced animation** is a visual effect whose progress is driven by how far the user has scrolled instead of by time: a reading-progress bar, a header that shrinks, a parallax background, an image that fades in as it enters the viewport. The challenge is doing it without making scrolling itself janky.

### Why this is harder than it looks

On modern browsers, scrolling is usually handled by the **compositor thread**: it moves already-painted layers without waiting for JavaScript. That is why pages scroll smoothly even when the main thread is busy. A `scroll` event, however, runs on the main thread. Browsers dispatch it at most once per frame as part of the rendering steps, before rAF callbacks. If your handler does expensive work — forcing layout by reading `getBoundingClientRect()` after writing styles, or changing properties that trigger layout — the effect lags behind the scroll position, and anything tied to the main thread visibly stutters.

Two other details matter. A `touchstart` or `wheel` listener that might call `preventDefault()` forces the browser to wait for JavaScript before scrolling; marking listeners `{ passive: true }` tells it not to wait (Chrome and Firefox already treat document-level `touchstart`, `touchmove` and `wheel` listeners as passive by default). `scroll` events themselves cannot be cancelled, so `passive` makes no difference to them.

### The classic pattern

The pattern combines the coalescing flag from Pattern 1 with a strict rule: read in the event, write in rAF, and write only cheap properties.

```js title="progress-bar.js"
const bar = document.querySelector('.reading-progress');
let scrollY = window.scrollY;
let ticking = false;

function render() {
  ticking = false;
  const max = document.documentElement.scrollHeight - window.innerHeight;
  const progress = max > 0 ? scrollY / max : 0;
  bar.style.transform = `scaleX(${progress})`; // compositor-friendly: no layout
}

window.addEventListener('scroll', () => {
  scrollY = window.scrollY;     // reading scroll position is cheap
  if (!ticking) {
    ticking = true;
    requestAnimationFrame(render);
  }
}, { passive: true });
```

This needs a page, so it was not run here. The handler only stores `scrollY` and books a frame. `render` runs once per frame and writes a single `transform`, which the compositor can apply without layout or paint ([[b3-transform-opacity-compositing]]). Reading `scrollHeight` and `innerHeight` in `render` is safe because nothing has been written to the DOM earlier in that frame, so layout is not dirty; if it might be, cache those values and refresh them on `resize`. The `.reading-progress` element should have `transform-origin: left`.

Even done well, this effect is always computed on the main thread and lands in the next frame, so it can trail the true scroll position by a frame, and a long task anywhere on the page freezes it while scrolling continues.

### Better: let the browser do it

**CSS scroll-driven animations** link a normal CSS animation's progress to a scroll position, with no JavaScript:

```css title="progress.css"
.reading-progress {
  transform-origin: left;
  animation: grow linear both;
  animation-timeline: scroll(root);   /* progress = how far the page is scrolled */
}
@keyframes grow {
  from { transform: scaleX(0); }
  to   { transform: scaleX(1); }
}
```

`animation-timeline: scroll()` ties progress to a scroll container; `view()` ties it to an element's journey through the viewport, which covers most fade-in and parallax effects. Because the browser knows the relationship ahead of time, it can run `transform` and `opacity` versions on the compositor, perfectly in sync with scrolling. Support: Chrome and Edge 115+, and Safari 26; Firefox has long kept it behind a flag, so check current support and feature-detect with `@supports (animation-timeline: scroll())` and keep the rAF version, or a static design, as a fallback.

### Visibility triggers are not scroll sync

If the effect only needs to *start* when an element enters view — a fade-in that then plays on its own — you do not need per-frame scroll data at all. Use [[b3-intersection-observer]], which tells you when visibility crosses thresholds, computed by the browser without scroll handlers.

| Need | Best tool |
|---|---|
| Progress continuously follows scroll | CSS scroll-driven animation; rAF pattern as fallback |
| Start an animation when an element appears | IntersectionObserver plus a CSS transition |
| Effect depends on JS logic per frame (canvas, physics) | rAF pattern with cached reads |

> [!MISTAKE] Measuring inside the scroll handler after writing
> Writing `el.style.top = ...` and then reading `el.offsetTop` in the same handler forces the browser to compute layout synchronously on every scroll event. Read all values first, then write in rAF, and prefer `transform` to `top`.

## How it works internally

All of these patterns rely on the same ordering inside one rendering opportunity: events (including `scroll` and `resize`) fire first, then rAF callbacks, then style, layout and paint, then the compositor produces the frame. The coalescing flag works because many events can run as separate tasks between two rendering opportunities, but only one rAF step occurs per frame. The game loop's accumulator works because rAF timestamps reflect real elapsed time, including dropped frames. Scroll sync is limited because the compositor can scroll without the main thread, so main-thread effects are always at least one step behind it — which is exactly the gap CSS scroll-driven animations close.

## Trade-offs and alternatives

A rAF pattern gives you full control and works for anything you can compute in JavaScript, at the cost of main-thread time and the risk of jank when that thread is busy. CSS transitions, CSS animations, the Web Animations API and scroll-driven animations hand the work to the browser, often to the compositor, but only express what CSS can express. A Web Worker with `OffscreenCanvas` can run a canvas game loop off the main thread entirely; it has its own `requestAnimationFrame` in browsers that support it, though input still arrives on the main thread and must be forwarded.

## Common mistakes

- **One loop per object.** A hundred particles each with its own rAF loop means a hundred callbacks and a hundred timestamps. Use one loop.
- **Loops that never sleep.** A loop that keeps requesting frames when nothing moves drains battery. Stop when idle and restart on demand.
- **Unclamped delta time.** A tab returning from the background produces a huge delta. Clamp it.
- **Updating physics with variable steps** where determinism matters. Use the accumulator.
- **Layout properties in scroll effects.** Animating `top`, `height` or `margin` triggers layout every frame. Use `transform` and `opacity`.
- **Non-passive touch or wheel listeners** that never call `preventDefault()`. Mark them passive so scrolling does not wait for JavaScript.

## Interview perspective

- *How would you implement a sticky header that shrinks on scroll?* Store `scrollY` in a passive listener, apply a class or a `transform` in one rAF per frame, cache measurements, and mention that a CSS scroll-driven animation or a sentinel with IntersectionObserver may remove the JavaScript entirely.
- *Your canvas game runs faster on a 144 Hz monitor. Why, and how do you fix it?* Per-frame increments; switch to delta time, and to a fixed timestep with an accumulator if physics must be deterministic.
- *What is the spiral of death?* Updates taking longer than the step they simulate, causing ever more catch-up work; clamp the frame delta or cap steps per frame.
- *Difference between throttling with rAF and with `setTimeout`?* rAF follows the actual frame rate and pauses when hidden; a timer guesses an interval and is unrelated to frames.

## Practice

1. Turn `ticker.js` into a module with `add`, `remove` and a `pause()` that stops the loop without losing active animations.
2. Change `STEP` in `fixed-step.js` to `1000 / 30` and predict `steps` for each frame before running it.
3. Build a reading-progress bar with CSS `animation-timeline: scroll()` and the rAF fallback, choosing between them with `CSS.supports('animation-timeline: scroll()')`.
4. Add a spring (`velocity += (target - x) * k * dt`) to the game loop and compare its behaviour under a variable and a fixed timestep with an artificial 50 ms hitch.

```quiz
Q: In the scroll pattern, why does the handler only store `scrollY` and set a flag instead of updating the DOM directly?
- [ ] Scroll handlers cannot change styles
- [ ] `window.scrollY` is only accurate inside rAF callbacks
- [x] So that the DOM is written once per frame, right before rendering, whatever the number of events
- [ ] Because passive listeners are not allowed to modify the DOM
> Updates made more often than once per frame are never seen, and doing them in rAF puts them just before the style and layout pass. Passive listeners can modify the DOM; they only promise not to call `preventDefault()`.
```

```quiz
Q: A fixed-timestep loop with `STEP = 16.7 ms` receives a frame 50 ms after the previous one. What does it do?
- [ ] Calls `update(50)` once
- [x] Calls `update(16.7)` twice or three times depending on the accumulated remainder, keeping the leftover in the accumulator
- [ ] Skips the frame because it is late
- [ ] Calls `update(16.7)` once and drops the rest
> The accumulator turns elapsed time into whole steps of identical size, carrying any remainder forward. Calling `update(50)` is the variable-timestep approach the pattern exists to avoid.
```

```quiz
Q: Which approach keeps a scroll-progress bar perfectly in sync with scrolling even while the main thread runs a long task?
- [ ] A passive scroll listener with a rAF callback
- [ ] A `setInterval` that reads `scrollY` every 10 ms
- [x] A CSS animation with `animation-timeline: scroll()` animating `transform`
- [ ] An IntersectionObserver on the bar
> Scroll-driven CSS animations can run on the compositor, which also performs the scrolling, so neither depends on the main thread. Any JavaScript approach stalls while a long task runs.
```

## Quick revision {#quick-revision}

- **Once per frame**: store latest event data, book one rAF with a flag, reset the flag at the start of the callback.
- **Shared loop**: one rAF loop, a set of animations, same timestamp for all, stop requesting frames when the set is empty.
- **Game loop**: input → update → render each frame; use delta time; clamp big deltas.
- **Fixed timestep**: accumulator += delta; while accumulator ≥ STEP run `update(STEP)`; render interpolated with `alpha = accumulator / STEP`; clamp to avoid the spiral of death.
- **Scroll sync**: passive listener stores `scrollY`; rAF writes `transform`/`opacity`; cache layout reads; main-thread effects can lag by a frame.
- **Prefer** CSS scroll-driven animations (`scroll()`, `view()`) where supported; IntersectionObserver for start-on-visible effects.

## Key takeaways {#key-takeaways}

- Collect inputs cheaply whenever they arrive and do visual work once per frame in rAF.
- One shared loop that sleeps when idle is cheaper and more consistent than many loops.
- Delta time makes speed independent of refresh rate; a fixed timestep with an accumulator also makes the simulation deterministic.
- Interpolation trades one step of latency for smooth rendering of a fixed-rate simulation.
- Scroll-linked effects should read in the event, write compositor-friendly properties in rAF, and give way to CSS scroll-driven animations where browsers support them.
