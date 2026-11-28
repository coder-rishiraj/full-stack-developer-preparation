---
summary: Debounce, throttle, setTimeout and requestAnimationFrame all "run something later", but they answer different questions — wait until the user stops, run at most this often, run after a delay, or run right before the next frame. You will learn how each is scheduled by the browser and how to pick the right one for search boxes, scroll handlers and animations.
difficulty: intermediate
minutes: 40
objectives:
  - Explain where setTimeout and requestAnimationFrame callbacks run in the browser event loop
  - Implement debounce and throttle and trace their behaviour on a burst of events
  - Choose between debounce, throttle, rAF and setTimeout for a given UI problem and justify the choice
  - Explain timer clamping and background-tab throttling and how they affect timing assumptions
  - Combine rAF with event handlers to coalesce high-frequency visual updates
---

## Introduction

Browsers fire some events far more often than your code needs. A user typing "headphones" produces ten `input` events in about a second. Scrolling fires `scroll` events on most frames. Moving the mouse fires `pointermove` events at the input device's rate, which can be higher than the screen's. If each event triggers a network request or a layout-heavy DOM update, the page wastes bandwidth and drops frames.

There are four common tools, and interviews ask you to choose between them:

- **`setTimeout(fn, ms)`** — run `fn` once, *no sooner than* `ms` milliseconds from now.
- **Debounce** — a wrapper (built on `setTimeout`) that runs `fn` only after calls have *stopped* for `ms`.
- **Throttle** — a wrapper that runs `fn` *at most once* per `ms`, however often it is called.
- **`requestAnimationFrame(fn)`** (rAF) — run `fn` once, right before the browser's next rendering step.

The short version: debounce when you want the *final* value (search after typing stops), throttle when you want *regular* updates during a long burst (progress tracking while scrolling), and rAF whenever the work is *visual* and should line up with frames. Raw `setTimeout` is for "later, roughly" — and is the wrong tool for animation.

## Before you start

- **The browser event loop** — tasks, microtasks and the rendering step. See [[b3-browser-event-loop]] and [[b3-event-loop-rendering-sync]].
- **Closures** — debounce and throttle keep their timer in a closure. See [[b1-debounce]] and [[b1-throttle]] for the JavaScript-level implementations.
- **Rendering cost** — why updating layout every event is expensive. See [[b3-reflow-repaint]].

## The intuition

Imagine an elevator. A **debounced** elevator waits until people stop arriving for five seconds, then leaves once — efficient, but someone who keeps arriving can delay it forever. A **throttled** elevator leaves every two minutes no matter what, taking whoever is inside — regular, but some people wait. A **`setTimeout`** elevator leaves "in about a minute", but if the operator is busy it leaves later. An **rAF** elevator leaves exactly when the building's clock ticks, once per tick, and does not run at all while the building is closed (the tab is hidden).

## Where each callback runs

The browser's main thread runs a loop. Each turn it takes one **task** from a queue (an event, a timer callback, a message), runs it to completion, drains the **microtask** queue (promise callbacks), and then — if it is time for a new frame — performs a **rendering step**: it runs rAF callbacks, then recalculates style, layout and paint.

```mermaid title="One event-loop turn with a frame"
flowchart LR
  T["Task: event or timer callback"] --> M["Microtasks: promise callbacks"]
  M --> F{"Frame due?"}
  F -- yes --> R["rAF callbacks"]
  R --> S["Style, layout, paint"]
  F -- no --> T
  S --> T
```

This placement explains the behaviour of each tool:

- A `setTimeout` callback is a task. It runs some time after the delay expires, whenever the loop picks it — possibly mid-frame, possibly after a frame was already painted. If it changes the DOM, that change is shown at the *next* rendering step.
- An rAF callback runs inside the rendering step, after all DOM changes from preceding tasks and before style and layout. Any DOM change you make there is painted in that same frame. There is exactly one rendering step per frame — about every 16.7 ms on a 60 Hz display, 8.3 ms at 120 Hz — so rAF automatically matches the display rate.
- Debounce and throttle are just *policies* built on timers or timestamps. They run their callback as a normal task (or inside whatever event handler triggered them).

### Timers are minimums, not promises

`setTimeout(fn, 10)` means "not before 10 ms". If a long task is running, `fn` waits. Browsers also clamp delays: once timers are nested more than five levels deep, the minimum becomes 4 ms (HTML specification). In background tabs, browsers throttle timers to at most about once per second, and Chrome applies "intensive throttling" — chained timers aligned to once per minute — to pages hidden for more than five minutes. rAF callbacks do not run at all in hidden tabs. Code that measures elapsed time by counting callbacks breaks in all these cases; compute from timestamps instead.

## Debounce and throttle in action

The program below wires one debounced and one throttled function to the same simulated typing: five keystrokes 100 ms apart.

```js title="debounce-vs-throttle.js"
function debounce(fn, wait) {
  let timer;
  return (...args) => {
    clearTimeout(timer);                       // every new call restarts the wait
    timer = setTimeout(() => fn(...args), wait);
  };
}

function throttle(fn, wait) {
  let last = -Infinity;
  return (...args) => {
    const now = Date.now();
    if (now - last >= wait) {                  // at most one call per window
      last = now;
      fn(...args);
    }
  };
}

const start = Date.now();
const t = () => Math.round((Date.now() - start) / 100) * 100;
const search = debounce((q) => console.log(`debounced search "${q}" at ~${t()}ms`), 300);
const track = throttle((q) => console.log(`throttled track  "${q}" at ~${t()}ms`), 250);

// A user types "react" with 100 ms between keys, then stops.
'react'.split('').forEach((_, i) => {
  setTimeout(() => {
    const q = 'react'.slice(0, i + 1);
    search(q);
    track(q);
  }, i * 100);
});
```

```output
throttled track  "r" at ~0ms
throttled track  "reac" at ~300ms
debounced search "react" at ~700ms
```

Times are rounded to the nearest 100 ms because real timers drift by a few milliseconds. Trace it:

| Time | Key | Debounce | Throttle (250 ms) |
|---|---|---|---|
| 0 | r | start 300 ms timer | runs ("r"), window until 250 |
| 100 | re | restart timer | skipped |
| 200 | rea | restart timer | skipped |
| 300 | reac | restart timer | runs ("reac"), window until 550 |
| 400 | react | restart timer → fires at 700 | skipped |
| 700 | — | runs ("react") | — |

The debounced search ran **once**, with the final query, 300 ms after typing stopped. That is right for a search request: intermediate queries would waste requests and might return out of order. The throttled tracker ran at a steady rate during the burst — but notice it **never saw "react"**. This simple throttle is *leading-edge only*; the last call in a burst is dropped. Production throttles (for example Lodash's `throttle`, which is leading and trailing by default) schedule one trailing call so the final state is not lost.

> [!MISTAKE] Creating the debounced function inside the handler
> `input.oninput = () => debounce(search, 300)(input.value)` creates a new debounce — with a new, empty timer — on every event, so nothing is ever cancelled. Create the debounced function once and call it from the handler. In React, keep it in `useMemo` or `useRef`, not in the render body.

## requestAnimationFrame for visual work

rAF is for anything that changes what the user sees and should be smooth: animations, following the pointer, sticky headers computed from scroll position. Two properties make it better than timers here:

1. **It runs at the right moment.** A change made in rAF is painted in the same frame. A `setTimeout(fn, 16)` loop drifts against the display's refresh, sometimes running twice in one frame (wasted work) and sometimes skipping one (a visible stutter).
2. **It pauses when hidden.** No CPU or battery is spent animating a background tab.

The callback receives a high-resolution timestamp. Base movement on elapsed time, not on frame count, so the animation runs at the same speed on 60 Hz and 120 Hz screens:

```js title="slide.js (browser, not run here)"
const box = document.querySelector('.box');
const duration = 400;
let startTime = null;

function step(now) {
  startTime ??= now;
  const progress = Math.min((now - startTime) / duration, 1);
  box.style.transform = `translateX(${progress * 300}px)`;
  if (progress < 1) requestAnimationFrame(step);
}
requestAnimationFrame(step);
```

For plain transitions, CSS transitions or the Web Animations API are preferable: they can run on the compositor thread and keep going even when the main thread is busy. Use rAF when each frame's value depends on JavaScript state.

### rAF as a throttle for events

A powerful pattern combines events with rAF: record the latest event data in the handler, and schedule at most one rAF to apply it. This **coalesces** many events into one DOM update per frame.

```js title="raf-coalesce.js (browser, not run here)"
let latestY = 0;
let scheduled = false;

window.addEventListener('scroll', () => {
  latestY = window.scrollY;        // cheap: only remember the value
  if (scheduled) return;
  scheduled = true;
  requestAnimationFrame(() => {
    scheduled = false;
    header.classList.toggle('compact', latestY > 80); // one DOM write per frame
  });
}, { passive: true });
```

The `passive: true` option tells the browser the listener will not call `preventDefault`, so scrolling does not wait for it. Many browsers already align `scroll` and `pointermove` dispatch with frames, so this pattern's main win is moving DOM writes into one place and avoiding layout thrashing ([[b3-interview-layout-thrashing]]). For "is this element visible?" questions, an `IntersectionObserver` ([[b3-intersection-observer]]) replaces scroll handlers entirely.

## Choosing the right tool

| Problem | Best fit | Why |
|---|---|---|
| Search-as-you-type request | Debounce (~200–300 ms) | Only the final query matters; avoids request floods |
| Autosave a form | Debounce, plus save on `visibilitychange` | Save after pauses, never lose the last edit |
| Infinite scroll trigger | `IntersectionObserver`, else throttle | Need regular checks during a long scroll |
| Analytics while scrolling | Throttle with trailing call | Regular samples and the final position |
| Drag, pointer-follow, scroll-linked visuals | rAF coalescing | One update per frame, painted immediately |
| Window resize relayout | rAF, or debounce if very heavy | Smooth for cheap work, once-at-end for expensive work |
| "Do this after the current task" | `setTimeout(fn, 0)` or `scheduler.postTask` | Yields to let input and rendering run |
| Animation | CSS / Web Animations API, else rAF | Frame-aligned, paused when hidden |

## In real systems

Libraries ship tested versions: Lodash's `debounce` supports `leading`, `trailing` and `maxWait` (a debounce with `maxWait` guarantees a call at least that often during a never-ending burst — effectively a throttle). React 18+ offers `useDeferredValue` and `startTransition`, which let a typed character render immediately while the expensive filtered list renders at lower priority — often better than debouncing the input, because the field itself never lags. Virtualised lists use rAF-batched scroll handling; analytics SDKs throttle scroll-depth events.

A debounce also has a user-experience cost: it adds its `wait` to every response. That is why debouncing the *visible feedback* hurts Interaction to Next Paint (INP) ([[b3-interview-core-web-vitals]]); debounce the expensive request, not the echo of the user's typing.

## Common mistakes

- **Using `setTimeout(fn, 16)` for animation.** It drifts against the refresh rate and keeps running in hidden tabs. Use rAF or CSS.
- **Forgetting to cancel.** Pending debounced calls and rAF loops outlive the component that created them. Store the id and call `clearTimeout`/`cancelAnimationFrame` on unmount; production debounces expose `cancel()`.
- **Throttling without a trailing call.** The final scroll position or value is lost.
- **Expensive work inside rAF.** rAF does not make work cheaper; a 50 ms rAF callback still drops three frames. Keep it to reading cached values and writing styles.
- **Assuming timers are exact.** Long tasks, clamping and background throttling all delay them.

## Interview perspective

**"Implement debounce."** Write the closure version above, then mention the extensions an interviewer usually asks about: preserving `this` (use a regular function and `fn.apply(this, args)`), `leading` option, `cancel` and `flush` methods, and `maxWait`. See [[b1-impl-debounce-throttle]].

**"Debounce or throttle for a scroll-position indicator?"** Neither ideally: rAF coalescing, because it is visual. Debounce would only update after scrolling stops, which looks broken.

**"Why not `setInterval(fn, 16)` for a game loop?"** Not frame-aligned, keeps running when hidden, and frames double up or are skipped. rAF with timestamp-based movement fixes all three.

**Follow-up: "What runs first, a `setTimeout(fn, 0)` or a rAF scheduled in the same task?"** It is not fixed. The timer usually runs first because it is a task that is ready immediately, but if a frame is due right then, the rendering step (with rAF) can come first. Say it depends on frame timing — that is the correct answer, not a guess.

## Practice

1. Add a trailing call to the `throttle` above so "react" is tracked at the end of the burst. Trace the new output.
2. Add `cancel()` to `debounce` and use it so a search scheduled for a closed dialog never fires.
3. Rewrite a scroll handler that sets `element.style.top` on every event to use rAF coalescing and `transform`.

```quiz
Q: A search box should query the server only after the user pauses typing. Which tool fits?
- [x] Debounce
- [ ] Throttle
- [ ] requestAnimationFrame
- [ ] setInterval
> Debounce waits until calls stop, so only the final query is sent. Throttle would send intermediate queries during typing, rAF would run once per frame (around 60 times per second), and setInterval would poll whether or not anything changed.
```

```quiz
Q: Why is requestAnimationFrame better than `setTimeout(fn, 16)` for animating an element?
- [ ] rAF callbacks run on a separate thread
- [x] rAF runs once right before each rendering step and pauses in hidden tabs
- [ ] setTimeout cannot change styles
- [ ] rAF guarantees exactly 60 frames per second
> rAF is tied to the browser's frame production, so each change is painted in the frame where it is made, at the display's actual rate (which may be 120 Hz, not 60). It still runs on the main thread, which is why heavy rAF callbacks still drop frames.
```

```quiz
Q: In the trace above, why did the throttled tracker never receive "react"?
- [ ] The debounce cancelled it
- [ ] Throttle only works with requestAnimationFrame
- [x] The call at 400 ms fell inside the window that started at 300 ms, and a leading-only throttle drops it
- [ ] Date.now() is not accurate enough
> The throttle accepted "reac" at 300 ms and ignores calls until 550 ms. Without a trailing call, the last value of the burst is simply discarded. The debounce and throttle are independent wrappers.
```

## Quick revision {#quick-revision}

- `setTimeout`: one task, *no sooner than* the delay; clamped to 4 ms after 5 nested levels; ~1 s minimum in background tabs (longer under Chrome intensive throttling).
- rAF: runs in the rendering step before style/layout/paint, once per frame at the display's rate, paused when hidden; use the timestamp argument.
- Debounce: restart a timer on every call → runs once after calls stop. For final values (search, autosave).
- Throttle: at most once per window → regular updates during a burst; add a trailing call to keep the last value.
- rAF coalescing: store latest data in the handler, one scheduled rAF applies it → one DOM write per frame.
- Prefer CSS/Web Animations for transitions, `IntersectionObserver` for visibility, `useDeferredValue` for expensive renders.
- Create debounced functions once; cancel timers and rAF on teardown.

## Key takeaways {#key-takeaways}

- Debounce answers "when did they stop?", throttle answers "how often at most?", rAF answers "when is the next frame?".
- Timers are minimum delays, not schedules; long tasks and background throttling stretch them.
- Visual updates belong in rAF (or CSS), because only rAF is synchronised with painting.
- A leading-only throttle loses the final event; production implementations add a trailing call.
- Debounce expensive work, never the user's visible feedback.
