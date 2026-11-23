---
summary: requestAnimationFrame asks the browser to call your function once, just before it draws the next frame. You will learn where that call sits in the event loop, what the timestamp argument means, how to stop a pending frame with cancelAnimationFrame, and why rAF replaced setTimeout for animation.
difficulty: intermediate
minutes: 45
objectives:
  - Explain where animation frame callbacks run in the browser's rendering steps and why that position matters
  - Predict which frame a callback runs in, including callbacks registered from inside another callback
  - Use the timestamp argument to write animations that move at the same speed on 60 Hz and 120 Hz displays
  - Cancel pending frames correctly with cancelAnimationFrame and stop animation loops on cleanup
  - Compare requestAnimationFrame with setTimeout for animation and choose the right tool
---

## Introduction

A screen does not show motion continuously. It shows a still picture, replaces it with another still picture a fraction of a second later, and repeats. A typical laptop display does this 60 times a second; many phones and gaming monitors do it 90, 120 or 144 times a second. Each of those pictures is a **frame**, and the rate is the display's **refresh rate**.

If your code changes the page so that something appears to move — a progress bar growing, a card sliding in, a ball bouncing on a `<canvas>` — the change only becomes visible when the browser produces its next frame. So the ideal moment to update an animation is *once per frame, just before the browser draws it*. Updating more often wastes work the user never sees; updating at the wrong moment makes motion uneven.

`requestAnimationFrame` (usually shortened to **rAF**) gives you exactly that moment. You hand it a function, and the browser calls the function once, right before it computes styles, layout and paint for the next frame:

```js
requestAnimationFrame((timestamp) => {
  console.log('about to draw a frame; frame time =', timestamp);
});
```

That one call is the foundation for nearly every hand-written animation on the web, for canvas games, for scroll effects, and for the scheduling tricks React, animation libraries and virtual-scroll lists use internally. This lesson covers the API itself: when callbacks run ([[b3-raf-callback-timing]]), how to cancel them ([[b3-cancel-animation-frame]]) and why rAF beats timers for animation ([[b3-raf-vs-settimeout]]). The follow-on lessons build on it: [[b3-raf-patterns]] (game loops and scroll-linked effects), [[b3-raf-measure-layout]] and [[b3-raf-double-buffer]].

## Before you start

- **The browser event loop** — tasks, microtasks and the idea that the browser renders between tasks. See [[b3-browser-event-loop]] and [[b1-event-loop]].
- **The rendering pipeline** — style, layout, paint and composite. See [[b3-critical-rendering-path]], [[b3-layout]] and [[b3-paint]].
- **Timers** — how `setTimeout` schedules a task. See [[b3-timers-browser]].
- **Frame budget** — at 60 Hz you have about 16.7 ms per frame. See [[b3-frame-budget]].

## The intuition

Think of a stage play performed as a series of photographs. Between photographs, the stagehands may move the props. A photographer rings a bell just before each shot. If the stagehands wait for the bell and then move everything at once, every photo shows a consistent scene. If instead they wander on stage whenever they like, some moves land between two shots and are never photographed, and some photos catch a half-finished rearrangement.

`requestAnimationFrame` is "wake me when the bell rings". Your callback is the stagehand; the browser's paint is the photograph. The analogy has one limit worth stating: the bell does not ring at a perfectly steady rate. If the stage crew (the main thread) is busy with something else, the next photo is late, and the bell rings late too. rAF aligns you with frames; it cannot make frames happen on time if the main thread is blocked.

## The API in one page

The browser exposes two functions on `window` (and on workers that own an `OffscreenCanvas`, in browsers that support that):

```js
const id = requestAnimationFrame(callback); // schedule callback for the next frame
cancelAnimationFrame(id);                   // un-schedule it if it has not run yet
```

Four rules describe almost everything about them:

1. **One call, one callback.** rAF is not `setInterval`. The callback runs once. To animate continuously, the callback asks for the next frame itself.
2. **The callback receives a timestamp.** It is a `DOMHighResTimeStamp` — milliseconds, with a fractional part, measured from the same origin as `performance.now()`. It marks the start of the frame being produced.
3. **The return value is a handle.** A non-zero integer you can pass to `cancelAnimationFrame`.
4. **Callbacks only run when the page is rendering.** Browsers pause rAF in background tabs and usually in hidden or off-screen iframes, because there is nothing to draw.

The standard loop therefore looks like this (it needs a page, so it was not run for this lesson):

```js title="progress.js"
const bar = document.querySelector('#bar');
const DURATION = 1000; // ms
let start = null;

function step(now) {
  if (start === null) start = now;           // first frame: remember when we began
  const progress = Math.min((now - start) / DURATION, 1);
  bar.style.transform = `scaleX(${progress})`;
  if (progress < 1) requestAnimationFrame(step); // ask for the next frame
}

requestAnimationFrame(step);
```

The first frame records a start time. Every frame after that computes how far through the one-second animation we are *by elapsed time*, not by counting frames, and sets a `transform` — a property the browser can update without recalculating layout (see [[b3-transform-opacity-compositing]]). When progress reaches 1, the function simply stops asking for frames, and the loop ends.

## rAF Callback Timing {#b3-raf-callback-timing}

**rAF callback timing** means *when*, relative to everything else the browser does, your animation frame callback actually runs — and what the timestamp you receive refers to. Getting this right is what lets you write code that reads and writes the page at the cheapest possible moment.

### Where the callback sits in the event loop

The browser's event loop repeatedly picks one task (a click handler, a timer, a network response), runs it, drains the microtask queue (resolved promises), and then *may* perform a **rendering opportunity** — the step the HTML specification calls "update the rendering". Browsers take a rendering opportunity roughly once per display refresh, and skip it when nothing could have changed on screen or when the page is hidden.

Inside that rendering step, the HTML specification lists the work in a fixed order. Simplified, for one document:

```mermaid title="One rendering opportunity (simplified HTML spec order)"
flowchart TD
  A["Task finishes, microtasks drained"] --> B["Resize and scroll events"]
  B --> C["Media query changes, CSS animation and transition events"]
  C --> D["requestAnimationFrame callbacks"]
  D --> E["Style recalculation and layout"]
  E --> F["ResizeObserver callbacks"]
  F --> G["IntersectionObserver updates"]
  G --> H["Paint, then composite on the compositor"]
```

So your rAF callback runs **after** input-driven events such as `scroll` and `resize` for this frame have fired, and **before** the browser recalculates styles and layout. That is the useful part: any DOM change you make inside the callback is picked up by the style and layout pass that immediately follows, and is painted in this very frame. Nothing you write is wasted, and nothing is painted half-done.

### Which frame does my callback belong to?

The browser takes a snapshot of the list of pending callbacks at the start of the rAF step and runs only those. A callback registered *while that list is running* — including one registered from inside another rAF callback — is not part of the snapshot. It waits for the next frame. This is what makes the recursive loop safe: `requestAnimationFrame(step)` inside `step` cannot cause `step` to run twice in the same frame and spin forever.

Callbacks in the same frame run in the order they were registered, and between each callback the browser drains microtasks, just as it does after any other callback.

The real API only exists in a browser, so the program below is a small *model* of these rules, written for Node. It is not the browser's implementation; it reproduces the snapshot and cancellation rules from the specification so you can see them play out.

```js title="raf-model.js"
// A tiny model of how the browser runs animation frame callbacks.
// It is not the real browser: it only reproduces the rules from the HTML spec.
const callbacks = new Map();
let nextId = 1;
function requestAnimationFrame(cb) { callbacks.set(nextId, cb); return nextId++; }
function cancelAnimationFrame(id) { callbacks.delete(id); }

function runFrame(timestamp) {
  // Only callbacks registered before this frame started belong to it.
  const ids = [...callbacks.keys()];
  for (const id of ids) {
    const cb = callbacks.get(id);
    if (!cb) continue; // cancelled earlier in this same frame
    callbacks.delete(id);
    cb(timestamp);
  }
  console.log(`-- paint after frame at ${timestamp}ms`);
}

let b;
requestAnimationFrame((t) => {
  console.log('A runs at', t);
  cancelAnimationFrame(b);               // B is in this frame's batch: it never runs
  requestAnimationFrame((t2) => console.log('C (queued by A) runs at', t2));
});
b = requestAnimationFrame((t) => console.log('B runs at', t));
requestAnimationFrame((t) => console.log('D runs at', t));

runFrame(16.7);
runFrame(33.3);
```

```output
A runs at 16.7
D runs at 16.7
-- paint after frame at 16.7ms
C (queued by A) runs at 33.3
-- paint after frame at 33.3ms
```

Three things happened. A and D ran in the first frame in registration order. B was cancelled by A *before its turn* in the same frame, so it never ran — cancellation works even mid-batch. C was requested during the first frame, so it ran in the second. Every callback in a frame received the **same** timestamp.

### What the timestamp means

The timestamp passed to your callback is the time the frame started being processed, on the `performance.now()` clock. Because every callback in a frame receives the same value, several independent animations stay in step with one another. It also means that by the time a later callback runs, `performance.now()` is already a little *larger* than the timestamp: the timestamp says "this frame began at", not "you are being called at".

The gap between consecutive timestamps is the real frame interval: about 16.7 ms on a 60 Hz display, 8.3 ms on 120 Hz, and larger whenever a frame was dropped because the main thread was busy. Never hard-code 16.67; measure the delta. Firefox and other privacy-focused configurations also coarsen high-resolution timers slightly, so do not rely on sub-millisecond precision.

### When callbacks do not run

The browser may skip rendering opportunities, and with them your callbacks. It does so when the tab is in the background, when the window is minimised, and commonly for iframes that are hidden or scrolled out of view. A loop that was running at 60 frames per second simply stops being called and resumes when the page is visible again. The next timestamp then jumps by however long the page was hidden — seconds or hours. Code that computes `now - last` must clamp that delta, or an object will teleport across the screen on return. If you need to know about visibility explicitly, listen for `visibilitychange` ([[b3-page-visibility]]).

> [!NOTE] Not the same as "after paint"
> rAF runs *before* the paint of the frame it belongs to. If you need code to run after a frame has been painted — to measure the cost of a render, or to start a CSS transition from a committed starting state — you need the pattern in [[b3-raf-double-buffer]].

## cancelAnimationFrame {#b3-cancel-animation-frame}

**`cancelAnimationFrame(id)`** removes a callback that was scheduled with `requestAnimationFrame` and has not yet run. The `id` is the integer `requestAnimationFrame` returned. If the callback already ran, or the id is unknown, the call does nothing and does not throw — which makes it safe to call defensively.

### Why you need it

A rAF loop keeps itself alive: each frame schedules the next. Nothing outside the loop stops it unless you either make the loop decide to stop (as `progress.js` did when progress reached 1) or cancel the pending frame. Cancelling matters in three common situations:

- **A component unmounts or a view closes.** If the loop keeps running, it touches DOM nodes that are no longer on the page, holds references that prevent garbage collection, and burns CPU (and battery) every frame.
- **A new animation replaces an old one.** If a user clicks "open" twice quickly, you want one animation, not two loops fighting over the same `transform`.
- **The user pauses.** A "pause" button for a canvas game should stop scheduling frames, not keep running a loop that does nothing.

### The pattern: keep the latest id

Because each frame schedules a *new* callback with a *new* id, you must store the id from the most recent call, not the first one:

```js title="spinner.js"
let frameId = 0;
let angle = 0;

function tick() {
  angle = (angle + 4) % 360;
  spinner.style.transform = `rotate(${angle}deg)`;
  frameId = requestAnimationFrame(tick);   // overwrite with the newest id
}

function start() {
  if (frameId) return;                     // already running: do not stack loops
  frameId = requestAnimationFrame(tick);
}

function stop() {
  cancelAnimationFrame(frameId);
  frameId = 0;
}
```

The `if (frameId) return` guard in `start` is the second half of the pattern. Without it, calling `start()` twice creates two independent loops, each scheduling itself, and `stop()` can only cancel the one whose id it last saw — the other keeps running forever. That bug often shows up as an animation that runs twice as fast after a user double-clicks.

Note the order inside `tick`. The id is updated at the end of each frame, so at any moment `frameId` holds the id of the single pending callback. `stop()` can be called from anywhere — a click handler, a timer, another rAF callback — and it cancels exactly that pending callback.

### Cleanup in React

In React, the same rule appears as an effect cleanup. The effect starts a loop; the function it returns cancels the pending frame when the component unmounts or the effect re-runs:

```jsx title="Clock.jsx"
function Clock() {
  const [ms, setMs] = useState(0);

  useEffect(() => {
    let id;
    const start = performance.now();
    const loop = (now) => {
      setMs(Math.round(now - start));
      id = requestAnimationFrame(loop);
    };
    id = requestAnimationFrame(loop);
    return () => cancelAnimationFrame(id); // stop the loop when Clock goes away
  }, []);

  return <p>Elapsed: {ms} ms</p>;
}
```

The variable `id` lives in the effect's closure ([[b1-closures]]), so the cleanup function sees the latest id even though the loop has replaced it many times. In development, React 18 and 19 Strict Mode mount, unmount and remount effects once to expose missing cleanups; without the `cancelAnimationFrame` line you would see two loops running.

> [!MISTAKE] Cancelling with a stale id
> Saving the id only from the first `requestAnimationFrame` call and cancelling that later does nothing useful: that callback already ran. Always store the id returned by the most recent call.

### Edge cases

Cancelling a callback that belongs to the frame currently running works as long as its turn has not come yet, as the model in [[b3-raf-callback-timing]] showed. Cancelling inside the callback itself is pointless — it is already running — but cancelling the *next* frame it scheduled is legitimate. Ids are only meaningful for the document (or worker) that issued them, and browsers do not reuse an id while it is pending.

## rAF vs setTimeout for Animation {#b3-raf-vs-settimeout}

Before `requestAnimationFrame` existed (it became widely available around 2012), animation code used timers: `setTimeout(step, 16)` or `setInterval(step, 1000 / 60)`, aiming for roughly 60 updates per second. **rAF vs setTimeout** is the comparison of those two approaches, and the reasons rAF won are a compact tour of how browsers render.

### Problem 1: timers are not tied to frames

A timer callback is an ordinary task. The browser runs it whenever the delay has elapsed and the main thread is free, which has nothing to do with when the display refreshes. With a 16 ms timer on a 60 Hz screen (16.67 ms), the two clocks drift relative to each other. Most frames get exactly one update; but every so often two timer callbacks land within one frame (one update is never seen) or none lands in a frame (the previous picture is shown twice). The eye reads that unevenness as **jank** — a visible stutter — even though the average rate looks right.

rAF removes the problem by construction: the browser calls you once per rendering opportunity, right before it renders.

### Problem 2: timers guess the refresh rate

`setTimeout(step, 16)` assumes 60 Hz. On a 120 Hz display, half the frames show no change, so motion looks no smoother than on a 60 Hz screen. On a slow device that can only render 30 frames per second, a timer still fires about 60 times per second, doing work for frames that will never be drawn. rAF runs at whatever rate the browser is actually rendering.

### Problem 3: timers keep running when nobody is watching

Browsers throttle timers in background tabs (typically to at most once per second, and more aggressively after a few minutes in Chrome), but they do not stop them. rAF callbacks stop entirely while the page is hidden. For a page that animates continuously, that is a real saving in CPU time and battery.

### Problem 4: timer delays are minimums

A timer's delay is the *earliest* it can run; nested timers are clamped to at least 4 ms after five levels of nesting, and a long task delays everything ([[b3-timers-browser]]). rAF is also delayed by a busy main thread — nothing can preempt running JavaScript — but it does not add clamps or drift on top.

### Frame counting versus elapsed time

There is one mistake both styles share: moving a fixed amount per callback. The program below simulates one second of an animation that should move at 200 pixels per second, on three displays, using the timestamps rAF would deliver:

```js title="per-frame-vs-time.js"
// Same animation, two displays: one adds a fixed step per frame,
// the other scales by the time that really passed.
const SPEED = 200; // pixels per second

function simulate(hz, frames) {
  let perFrameX = 0;
  let timedX = 0;
  let last = 0;
  for (let i = 1; i <= frames; i++) {
    const now = (i * 1000) / hz;      // the timestamp rAF would pass in
    perFrameX += 200 / 60;            // assumes every frame is 1/60 s
    timedX += SPEED * ((now - last) / 1000);
    last = now;
  }
  console.log(`${hz} Hz, 1 second: per-frame x=${perFrameX.toFixed(0)}, ` +
    `time-based x=${timedX.toFixed(0)}`);
}

simulate(60, 60);
simulate(120, 120);
simulate(30, 30);
```

```output
60 Hz, 1 second: per-frame x=200, time-based x=200
120 Hz, 1 second: per-frame x=400, time-based x=200
30 Hz, 1 second: per-frame x=100, time-based x=200
```

The per-frame version runs twice as fast on a 120 Hz phone and half as fast on a struggling laptop. The time-based version — speed multiplied by the delta between timestamps — travels 200 pixels in one second everywhere. Using rAF fixes *when* you update; using the timestamp fixes *how much* you update.

### Comparison

| | `setTimeout` / `setInterval` | `requestAnimationFrame` |
|---|---|---|
| When it runs | When the delay has passed, as a normal task | Once per rendering opportunity, before style and layout |
| Rate | Whatever delay you choose | The display's refresh rate, lower if frames are dropped |
| Background tab | Throttled, still runs | Paused |
| Argument | None (or your own arguments) | Frame timestamp |
| Good for | Delays, polling, debouncing, work unrelated to painting | Visual updates: DOM styles, canvas drawing, scroll effects |

### When not to use either

For many UI animations you need neither. CSS transitions and animations, and the Web Animations API (`element.animate()`), let the browser run `transform` and `opacity` animations on the compositor thread ([[b3-compositor-thread]]), where they keep moving even if the main thread is briefly blocked. Reach for rAF when the motion depends on JavaScript state each frame: physics, canvas drawing, values derived from scroll position or pointer movement, or batching DOM writes. Use timers for things that are about time rather than frames — a toast that disappears after five seconds, a retry after a delay.

> [!INTERVIEW] "Why is requestAnimationFrame better than setTimeout(fn, 16)?"
> Give the mechanism, not a slogan: rAF runs once per rendering opportunity right before style, layout and paint, so updates are never wasted or doubled; it follows the real refresh rate; it pauses in hidden tabs; and it gives a shared frame timestamp for time-based motion. Then add the limit: it cannot help if a long task blocks the main thread.

## How it works internally

Browsers drive rendering from the display's **vsync** signal — the moment the screen starts showing a new picture. In Chromium, the compositor receives vsync ticks and, when the page needs a new frame (something requested rAF, an animation is running, or the DOM changed), it asks the main thread to begin a frame. The main thread, once its current task finishes, runs the "update the rendering" steps: events, rAF callbacks, style, layout, then paint, which produces a list of drawing commands. Those are handed to the compositor thread, which rasterises and composites layers and sends the result to the GPU. Firefox and Safari differ in names and threading but follow the same HTML-specified order on the main thread.

Two consequences follow. First, the **frame budget** — about 16.7 ms at 60 Hz — covers your rAF callbacks *plus* style, layout and paint; if your callback alone takes 14 ms, the frame will likely be late. Second, because rendering happens only between tasks, a single 200 ms task delays every pending rAF callback by up to 200 ms. rAF schedules work at the right moment; it does not create time.

## In real systems

- **Animation libraries** such as GSAP and Motion run a single shared rAF loop and update every active tween in it, rather than one loop per animation. One loop means one timestamp, consistent motion, and a single place to stop when nothing is animating.
- **Canvas and WebGL apps** — games, charts, maps — render inside a rAF loop. The loop and its fixed-timestep variants are covered in [[b3-raf-game-loop]].
- **Scroll- and pointer-linked effects** store the latest event values and apply them in one rAF callback per frame ([[b3-raf-scroll-sync]]).
- **Frameworks** use rAF to batch visual work. Virtual-scroll lists, for example, often measure and position rows in a rAF callback so all row updates land in one frame.
- **Layout measurement** code batches DOM reads and writes around rAF to avoid layout thrashing ([[b3-raf-measure-layout]], [[b3-layout-thrashing]]).

## Common mistakes

**Moving by a fixed amount per frame.** The animation's speed then depends on the display's refresh rate. Multiply by the time delta from the timestamp instead.

**Not clamping the delta after a pause.** When a hidden tab becomes visible, the first delta can be minutes long. Clamp it (for example to 100 ms) or reset `last` on `visibilitychange`.

**Starting a loop on every event.** Calling `requestAnimationFrame(loop)` from every `scroll` or `click` without a guard stacks loops. Keep one id and check it, or use a "scheduled" flag.

**Forgetting to cancel.** A loop that outlives its component leaks memory and CPU. Pair every loop with a `cancelAnimationFrame` in cleanup.

**Doing heavy work inside the callback.** Your callback shares the frame budget with style, layout and paint. Move expensive computation out (precompute, use a worker) and keep the callback to reads and writes of visual state.

**Expecting rAF to run in the background.** Do not use rAF for timing logic that must continue when the tab is hidden, such as a countdown that must end on time. Compute remaining time from `Date.now()` or `performance.now()` when the page becomes visible.

## Interview perspective

Interviewers use rAF to test whether you understand rendering, not to test syntax. Typical questions:

- *Where does a rAF callback run relative to microtasks, timers and paint?* After the current task and its microtasks, inside the rendering step, after scroll and resize events and before style, layout and paint.
- *If I call `requestAnimationFrame` inside a rAF callback, when does the new callback run?* In the next frame, because the browser snapshots the callback list.
- *Implement a function that animates an element's `x` from 0 to 300 over 500 ms.* Record the start timestamp, compute progress from elapsed time, clamp to 1, optionally apply an easing function, stop when done, and return a cancel function.
- *Follow-up: what happens on a 120 Hz screen, or if the tab is hidden for a minute?* Time-based progress handles the first; the clamp at 1 (or a delta clamp in an open-ended loop) handles the second.

## Practice

1. Write `animate(el, from, to, duration)` that moves an element with `transform: translateX`, returns a function that cancels the animation, and resolves a promise when it finishes.
2. Add an ease-in-out curve: replace `progress` with `progress < 0.5 ? 2 * progress ** 2 : 1 - (-2 * progress + 2) ** 2 / 2` and explain why the end time does not change.
3. Using the model in `raf-model.js`, predict and then check the output if A cancels D instead of B, and if D registers a new callback.
4. Log the deltas between rAF timestamps for five seconds in your own browser, then switch tabs and back. Explain the largest delta you see.

```quiz
Q: A rAF callback calls `requestAnimationFrame(again)`. When does `again` run?
- [ ] Immediately after the current callback, in the same frame
- [x] In the next rendering opportunity
- [ ] After the next `setTimeout(fn, 0)` task
- [ ] Only after the current frame is painted and a timer fires
> The browser snapshots the list of callbacks at the start of the rAF step, so anything registered while that list runs belongs to the next frame. If it ran in the same frame, a recursive loop would never let the browser paint.
```

```quiz
Q: Why does `x += 3` inside a rAF loop make an animation run twice as fast on a 120 Hz display?
- [ ] rAF runs callbacks twice per frame on fast displays
- [x] rAF runs once per frame, and a 120 Hz display produces twice as many frames per second
- [ ] The timestamp argument is in different units on fast displays
- [ ] 120 Hz displays skip style recalculation
> rAF follows the real refresh rate, so a fixed step per callback becomes a speed that depends on the hardware. Scaling movement by the elapsed time between timestamps makes the speed identical everywhere.
```

```quiz
Q: A loop stores `const id = requestAnimationFrame(tick)` once at start-up, then `tick` keeps calling `requestAnimationFrame(tick)`. Later `cancelAnimationFrame(id)` is called. What happens?
- [ ] The loop stops, because all frames share one id
- [x] Nothing useful: that first callback already ran, and the loop continues with newer ids
- [ ] The browser throws because the id is stale
- [ ] The loop stops after the current frame finishes
> Every call to `requestAnimationFrame` returns a new id. Cancelling an id whose callback has already run is a silent no-op, so the loop must store the id from its most recent call.
```

## Quick revision {#quick-revision}

- `requestAnimationFrame(cb)` runs `cb` once, before the next frame's style, layout and paint; it returns an id for `cancelAnimationFrame`.
- Order in a rendering opportunity: scroll/resize events, animation events, **rAF callbacks**, style and layout, ResizeObserver, IntersectionObserver, paint.
- Callbacks registered during the rAF step run next frame; all callbacks in one frame receive the same timestamp (frame start, `performance.now()` clock).
- Cancelling works for any callback whose turn has not come, even in the current frame; cancelling an unknown or finished id is a no-op.
- Store the latest id; guard against starting a second loop; cancel on unmount.
- rAF pauses in hidden tabs; clamp large deltas when it resumes.
- Versus timers: aligned to frames, follows real refresh rate, paused when hidden, provides a timestamp. Neither helps when a long task blocks the main thread.
- Move by `speed * delta`, never by a fixed step per frame. Prefer CSS or Web Animations for simple transform/opacity animations.

## Key takeaways {#key-takeaways}

- rAF gives you the one moment in each frame when changing the page is never wasted: right before the browser computes and paints the frame.
- The callback runs once; continuous animation is a callback that reschedules itself, and anything scheduled during the rAF step waits for the next frame.
- The timestamp is shared by every callback in the frame; use deltas between timestamps for refresh-rate-independent motion and clamp them after pauses.
- `cancelAnimationFrame` needs the id from the most recent request, and every loop needs a cleanup path.
- rAF beats `setTimeout` for visual updates because it follows the real frame clock, but it cannot rescue a main thread blocked by long tasks.
