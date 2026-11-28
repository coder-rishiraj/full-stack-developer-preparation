---
summary: The browser event loop decides when your JavaScript runs and when the page gets a chance to render. You will learn how tasks, microtasks, requestAnimationFrame and the rendering step fit into one loop iteration, predict the output of ordering puzzles, and explain why a busy main thread freezes the page.
difficulty: intermediate
minutes: 45
objectives:
  - Explain one iteration of the browser event loop, including the rendering opportunity
  - Predict the order of synchronous code, microtasks, timers and requestAnimationFrame callbacks
  - Explain why long tasks and endless microtasks block rendering and input
  - Choose between setTimeout, queueMicrotask, requestAnimationFrame and scheduler APIs for a job
  - Break up long-running work so the page stays responsive
---

## Introduction

JavaScript in a browser tab runs on one **main thread**. That same thread also parses HTML, recalculates styles, runs layout and records paint (see [[b3-interview-rendering-path]]). So there is always a scheduling question: when a click happens, a timer expires and a `fetch` resolves, who goes first, and when does the screen update?

The answer is the **event loop**: a loop, defined in the HTML specification, that repeatedly picks a piece of work, runs it to completion, drains the queue of urgent follow-up work, and — when it is time for a new frame — lets the page render. Understanding that loop explains a whole family of interview puzzles ("what does this log?") and a whole family of real bugs (a frozen spinner, an animation that stutters, a UI update that never appears).

This lesson focuses on the browser loop and rendering. The language-level view of promises and microtasks is in [[b1-event-loop]] and [[b1-microtasks]]; the browser-specific mechanics are in [[b3-browser-event-loop]] and [[b3-event-loop-rendering-sync]].

## Before you start

- **Functions and callbacks** — passing a function to be called later.
- **Promises and `async`/`await`** — what `.then` and `await` do. See [[b1-promises]].
- **The rendering pipeline** — style, layout, paint. See [[b3-interview-rendering-path]].

## The intuition

Picture a single cook in a restaurant kitchen. Orders arrive on tickets (tasks). The cook takes one ticket and finishes it completely before looking at the next — no interrupting a dish halfway. While cooking, small "do this right after" notes appear (microtasks: "and add the sauce"); the cook handles every one of those notes before picking up the next ticket. Every so often a waiter comes to carry finished plates to the dining room (rendering), but the waiter can only take plates when the cook is between tickets.

If one ticket takes ten minutes, no plates go out for ten minutes — the dining room sees nothing happening. That is a frozen page. If the cook keeps writing new "right after" notes for themselves forever, they never return to the tickets or let the waiter in. That is microtask starvation.

The analogy stops in one place: the browser does not render after *every* task. It renders when a new frame is due, typically aligned to the display's refresh rate (about every 16.7 ms on a 60 Hz screen), and may skip rendering when nothing visible changed.

## The parts of the loop

**Call stack.** Where the currently running JavaScript lives. When the stack is empty, the current task has finished.

**Task queues.** A **task** (often called a macrotask) is a unit of work such as running a `<script>`, dispatching a click event, a `setTimeout` callback firing, or a `postMessage` arriving. Browsers keep several task queues (for example, one for user input, one for timers) and may prioritise between them — the spec lets a browser favour input over timers, for instance. Within a single queue, order is preserved.

**Microtask queue.** A **microtask** is a short job that must run as soon as the current JavaScript finishes, before anything else. Promise reactions (`.then`, `.catch`, code after `await`), `queueMicrotask`, and `MutationObserver` callbacks are microtasks. See [[b3-task-queue-microtask]].

**Rendering opportunity.** At the end of a loop iteration, if a frame is due, the browser runs the **update the rendering** steps: it handles resize and scroll events, runs `requestAnimationFrame` callbacks, recalculates style and layout, runs `ResizeObserver` and `IntersectionObserver` work, and paints. See [[b3-render-steps]].

## One iteration, step by step

```mermaid title="One event-loop iteration in a browser"
flowchart TD
  A["Pick the oldest task from a chosen task queue"] --> B["Run it until the call stack is empty"]
  B --> C["Drain the microtask queue completely"]
  C --> D{"Is a new frame due?"}
  D -- "no" --> A
  D -- "yes" --> E["Run requestAnimationFrame callbacks"]
  E --> F["Style, layout, paint"]
  F --> A
```

1. **Run one task.** The loop picks one task and runs it. JavaScript is **run-to-completion**: nothing else in this tab's main thread interrupts it, not a click, not a timer.
2. **Drain microtasks.** When the stack empties, the browser runs every microtask in the queue — including microtasks queued *by* those microtasks — until the queue is empty. Microtasks also run after each callback inside a task when the stack empties, which is why promise callbacks can run between two event listeners for the same click (when the click comes from the user, not from `el.click()`).
3. **Maybe render.** If it is time for a frame, the browser runs `requestAnimationFrame` (rAF) callbacks, then style and layout, then paint. Microtasks queued in rAF callbacks drain after each callback.
4. **Repeat.**

The key conclusions follow directly. **Rendering only happens between tasks**, never in the middle of one. **Microtasks always run before the next task and before rendering**. **rAF callbacks run just before paint**, which makes them the right place for visual updates.

## Worked example: predicting the order

This program runs the same way in Node and in a browser, because it only uses timers and promises.

```js title="order.js"
console.log('1: script start');

setTimeout(() => console.log('6: timeout'), 0);

Promise.resolve()
  .then(() => console.log('3: microtask 1'))
  .then(() => console.log('5: microtask 2'));

queueMicrotask(() => console.log('4: queueMicrotask'));

console.log('2: script end');
```

```output
1: script start
2: script end
3: microtask 1
4: queueMicrotask
5: microtask 2
6: timeout
```

Walk through it. The whole script is one task, so both synchronous logs print first. The `setTimeout` callback goes into the timer task queue; it can only run in a *later* task, even with a delay of `0`. `Promise.resolve().then(...)` queues "microtask 1" at once, because the promise is already resolved. The second `.then` is attached to a promise that does not exist yet in resolved form — it is queued only when microtask 1 finishes. `queueMicrotask` queues its job right after microtask 1. When the script task ends, the microtask queue holds `[microtask 1, queueMicrotask]`. Running microtask 1 queues microtask 2 at the back, so the order is 3, 4, 5. Only after the queue is empty does the loop take the next task: the timer.

`async`/`await` follows the same rules. Code before the first `await` runs synchronously; code after it is a microtask.

```js title="await-order.js"
async function load() {
  console.log('B: inside load, before await');
  await null;
  console.log('D: after await');
}

console.log('A: start');
setTimeout(() => console.log('F: timeout'), 0);
load();
Promise.resolve().then(() => console.log('E: then'));
console.log('C: end');
```

```output
A: start
B: inside load, before await
C: end
D: after await
E: then
F: timeout
```

`load()` is called synchronously, so B prints immediately. `await null` pauses `load` and queues its continuation as a microtask, which is queued before the `.then` callback written on the next line, so D prints before E. More puzzles are in [[b1-event-loop-puzzles]].

## Where rendering and requestAnimationFrame fit

The following snippet needs a page, so it was not run for this lesson; the behaviour follows from the loop described above.

```js title="no-spinner.js"
const status = document.querySelector('#status');

button.addEventListener('click', () => {
  status.textContent = 'Working…';     // DOM updated, but not yet painted
  heavySyncWork();                       // 2 seconds on the main thread
  status.textContent = 'Done';
});
```

The user never sees "Working…". Both text changes happen inside one task; rendering can only happen after the task ends, by which time the text says "Done". The page is also unresponsive for two seconds: clicks are queued as tasks that cannot run.

To let the browser paint the first message, the heavy work must start in a *later task*. `await new Promise(r => setTimeout(r, 0))` yields to the loop; a microtask (`await null`) does not, because microtasks run before rendering. Better still, move `heavySyncWork` to a Web Worker so the main thread stays free.

**`requestAnimationFrame`** schedules a callback for the next rendering opportunity. Use it for visual changes that should line up with frames — animations, measuring layout once per frame, applying batched DOM writes. A `setTimeout(fn, 16)` animation drifts out of step with the display and can run twice in one frame or skip a frame. Browsers also pause rAF in background tabs. See [[b3-raf]] and [[b3-raf-vs-settimeout]].

Timers are also less exact than they look. `setTimeout(fn, 0)` means "no sooner than 0 ms", not "now"; nested timers beyond five levels are clamped to at least 4 ms by the HTML spec, and background tabs throttle timers to once per second or less.

## Long tasks and responsiveness

A **long task** is any task longer than 50 ms. While it runs, the browser cannot respond to input or render. The **Interaction to Next Paint (INP)** metric measures how long, after a click or key press, the page takes to paint the next frame — long tasks are its most common cause.

To keep the page responsive, split work into chunks and yield between them:

```js title="chunked.js"
async function processAll(items, handle) {
  let deadline = performance.now() + 10;
  for (const item of items) {
    handle(item);
    if (performance.now() > deadline) {
      // Yield a whole task so input and rendering can run.
      await new Promise((resolve) => setTimeout(resolve, 0));
      deadline = performance.now() + 10;
    }
  }
}
```

Chromium also offers `scheduler.yield()` (Chrome 129+) and `scheduler.postTask()` with priorities; they are not available in every browser, so feature-detect them. `requestIdleCallback` runs low-priority work when the browser is idle, and is not available in all Safari versions.

> [!WARNING] Microtask loops starve rendering
> A promise chain that keeps queueing microtasks — for example a recursive `queueMicrotask` — never lets the loop reach rendering or the next task. The page freezes exactly like an infinite `while` loop. See [[b1-microtask-starvation]].

```quiz
Q: A click handler sets `el.textContent = 'Loading'`, then runs a 1-second synchronous loop, then sets it to 'Ready'. What does the user see?
- [ ] 'Loading' for one second, then 'Ready'
- [x] The old text for one second, then 'Ready'
- [ ] 'Loading' permanently
- [ ] It depends on whether the handler is async
> Rendering only happens between tasks. Both changes happen inside one task, so the first is never painted.

Q: Which callback runs first after the current script finishes: a `setTimeout(fn, 0)` callback or a `.then` callback on an already-resolved promise?
- [x] The `.then` callback, because microtasks drain before the next task
- [ ] The `setTimeout` callback, because it was scheduled first
- [ ] They run at the same time on different threads
- [ ] It is random
> The timer callback is a task that waits for the next loop iteration. The promise reaction is a microtask, and the microtask queue is drained as soon as the stack is empty — before any new task.
```

## In real systems

React batches state updates within an event and commits them in one go, so the browser renders once. React's concurrent rendering splits rendering work into small slices and yields to the browser between them, so input stays responsive during large updates — the same chunking idea as above, built into the framework ([[b4-concurrent-rendering]]). Web Workers move CPU-heavy work such as parsing large files or image processing off the main thread entirely. In the Performance panel, long tasks are shown with red corners, and the flame chart shows exactly which function filled them ([[b3-devtools-performance]]).

## Trade-offs and alternatives

| Tool | Runs | Good for | Watch out for |
|---|---|---|---|
| `queueMicrotask` / promise | Before the next task and before rendering | Finishing related state changes atomically | Does not let the page paint; can starve |
| `setTimeout(fn, 0)` | A later task | Yielding to input and rendering | Clamping and background throttling |
| `requestAnimationFrame` | Just before the next paint | Animation, frame-aligned DOM writes | Paused in background tabs |
| `scheduler.postTask` / `yield` | Prioritised tasks | Long work with priorities | Not supported in every browser |
| Web Worker | Another thread | Heavy computation | No DOM access; data must be copied or transferred |

## Common mistakes

> [!MISTAKE] "`setTimeout(fn, 0)` runs immediately"
> It runs in a later task — after all current microtasks and possibly after a render. It is a way to yield, not a way to run sooner.

**Using `await` to "let the UI update".** Code after `await` on a resolved value is a microtask; the browser has not rendered in between.

**Assuming event listeners run in parallel.** Two handlers for the same event run one after another on the same thread.

**Animating with `setInterval`.** It is not synchronised with frames; use `requestAnimationFrame`.

## Interview perspective

> [!INTERVIEW] A strong answer
> "The main thread runs one task at a time to completion. After each task, it drains the microtask queue — promise reactions, `queueMicrotask`, `MutationObserver`. Then, if a frame is due, it runs `requestAnimationFrame` callbacks, style, layout and paint. So microtasks always beat timers, rendering never happens mid-task, and long tasks block both input and paint. To stay responsive I split work and yield with a task, or move it to a worker."

Expect a "what does this log?" puzzle mixing `setTimeout`, promises and `async` functions; solve it aloud by listing the synchronous output, then the microtask queue in order, then tasks. Follow-ups include *where does rAF run?* (in the rendering step, before style/layout), *why is a Promise-based loop able to freeze the page?*, and *how would you keep typing responsive during a heavy filter?* (debounce, chunk with yields, or a worker — see [[b3-interview-debounce-raf]]).

## Practice

1. Predict, then run in Node, a script that mixes two timers, a resolved promise with three chained `.then`s, and an `async` function with two `await`s.
2. Fix the "Working…" example so the message paints before the heavy work starts, in two different ways.
3. Explain why a `MutationObserver` callback sees several DOM changes at once rather than one at a time.
4. Write a `processAll` variant that uses `scheduler.yield()` when available and falls back to `setTimeout`.

## Quick revision {#quick-revision}

- One task runs to completion, then all microtasks drain, then maybe render, then the next task.
- Tasks: scripts, events, timers, `postMessage`, network callbacks. Microtasks: promise reactions, `await` continuations, `queueMicrotask`, `MutationObserver`.
- Microtasks queued during draining run in the same drain — endless queueing starves rendering.
- Render step: rAF callbacks → style → layout → paint, roughly once per display frame.
- Rendering never happens mid-task; a long task (>50 ms) blocks input and paint (hurts INP).
- `setTimeout(0)` yields a task; `await` does not yield to rendering.
- Yield with `setTimeout`, `scheduler.yield()` where supported, or move work to a Web Worker.

## Key takeaways {#key-takeaways}

- The event loop alternates between running one task, draining microtasks and occasionally rendering.
- Microtasks run before any timer or event callback, which explains most ordering puzzles.
- The screen only updates between tasks, so synchronous work hides intermediate UI states and freezes input.
- `requestAnimationFrame` is the frame-aligned hook for visual work; timers are for yielding and delays.
- Responsive pages keep tasks short by chunking work, yielding to the loop, or using workers.
