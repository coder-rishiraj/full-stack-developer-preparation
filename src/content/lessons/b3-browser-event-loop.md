---
summary: The browser event loop decides when your JavaScript runs, when promise callbacks run, and when the page is actually redrawn. You will learn the exact order of tasks, microtasks and rendering steps so you can predict output, avoid frozen pages and place work where it belongs.
difficulty: intermediate
minutes: 55
objectives:
  - Explain the loop of one task, a microtask checkpoint and an optional rendering update
  - Predict the output order of code that mixes synchronous code, promises, `await` and timers
  - Compare task sources with the microtask queue and explain why microtasks can starve rendering
  - Trace the rendering steps of a frame, including where `requestAnimationFrame` and observers run
  - Explain the style, layout, paint and composite order and which CSS changes skip which stages
---

## Introduction

A web page runs almost all of its JavaScript on one thread, the **main thread**. That same thread also handles clicks and key presses, parses HTML, computes styles, lays out boxes and records what to paint. One thread, many jobs. Something has to decide which job runs next, and that something is the **event loop**.

The event loop is defined in the HTML Standard, not in the JavaScript language specification. JavaScript (ECMAScript) only says that promise reactions are queued as "jobs"; the browser decides *when* those jobs run relative to clicks, timers, network responses and drawing frames. That is why the same promise code can be explained by the language but the timing of a repaint can only be explained by the browser.

Understanding the loop answers practical questions that come up every week in frontend work. Why does the page freeze while a loop runs? Why does a spinner never appear if you show it and then do heavy work in the same function? Why does `setTimeout(fn, 0)` run after a resolved promise? Why does changing `transform` animate smoothly while changing `width` stutters? All of these are consequences of one ordering rule, which this lesson builds up step by step.

## Before you start

- [[b1-event-loop]] — the general idea of a call stack plus queues, as taught for JavaScript. This lesson adds the browser-specific parts.
- [[b1-microtasks]] — what a microtask is and which APIs create one (`then`, `await`, `queueMicrotask`).
- [[b1-promises]] — how a promise settles and schedules its callbacks.
- [[b3-layout]] and [[b3-paint]] — what layout and paint compute. They are summarised here, and taught in depth in their own lessons.

## The intuition

Picture a single chef in a restaurant kitchen. Orders (tasks) arrive from different sources: the dining room, delivery apps, the phone. The chef takes **one order at a time** and cooks it completely. While cooking, the chef may write small sticky notes, "add the garnish when this is done" (microtasks). Before taking the next order, the chef clears **every** sticky note, including notes written while clearing notes. Then, roughly every 16 ms, a waiter comes by to take finished plates to the tables (rendering). The waiter can only come when the chef is between orders.

The analogy gets three things right: one worker, whole orders at a time, and sticky notes that must all be handled before anything else. It stops working in one place: a real browser may skip the waiter's visit when nothing on the plates has changed, or when the tab is in the background.

## The loop in one picture

Each turn of the browser event loop does the following (simplified from the HTML Standard's "event loop processing model"):

1. Choose **one task** from one of the task queues and run it to completion.
2. Perform a **microtask checkpoint**: run microtasks until the microtask queue is empty.
3. If this is a **rendering opportunity**, run the "update the rendering" steps: events like `resize` and `scroll`, `requestAnimationFrame` callbacks, style, layout, observers, then paint.
4. If there is time left before the next frame and nothing urgent is waiting, run **idle callbacks** ([[b3-idle-callback]]).

```mermaid title="One turn of the browser event loop"
flowchart TD
  A["Pick one task from a task queue"] --> B["Run it to completion"]
  B --> C["Microtask checkpoint: drain the whole queue"]
  C --> D{"Rendering opportunity?"}
  D -- yes --> E["Update the rendering: rAF, style, layout, paint"]
  D -- no --> F{"Idle time before next frame?"}
  E --> F
  F -- yes --> G["requestIdleCallback callbacks"]
  F -- no --> A
  G --> A
```

**Run to completion** is the rule that matters most. Once a task starts, nothing else on the main thread can interrupt it: no click handler, no timer, no repaint. If your task takes 300 ms, the user sees a frozen page for 300 ms. That is the root of [[b3-long-tasks-browser]] and [[b3-input-delay]].

A microtask checkpoint also happens whenever the JavaScript call stack becomes empty during a task, for example between two event listeners that the browser calls for one user click. So "after each task" is a good first model, and "whenever the stack empties" is the precise one.

## Task Queue vs Microtask Queue {#b3-task-queue-microtask}

The browser keeps two kinds of queues, and the difference between them explains most event-loop puzzles.

A **task** (often called a *macrotask*, though the specification only says "task") is a unit of work the browser schedules from a **task source**. Examples: running a `<script>` element, dispatching a user's `click` event, firing a `setTimeout` or `setInterval` callback, delivering a `message` from `postMessage` or a `MessageChannel`, and many network and DOM events. The specification allows one event loop to have **several task queues**, and the browser chooses which queue to take the next task from. Chromium, for example, gives user input higher priority than timers so that clicks are not stuck behind a backlog of `setTimeout` callbacks. Within one task source, order is preserved; across sources, it is not guaranteed.

A **microtask** is a smaller unit of work queued for "as soon as the current JavaScript finishes". Microtasks come from promise reactions (`.then`, `.catch`, `.finally`), the continuation after `await`, `queueMicrotask(fn)` and `MutationObserver` callbacks. There is **one** microtask queue, and the checkpoint runs it **until it is empty**, including microtasks added while it is running.

| | Task queue(s) | Microtask queue |
|---|---|---|
| Created by | `setTimeout`, `setInterval`, events, `postMessage`, `<script>`, network callbacks | promise reactions, `await`, `queueMicrotask`, `MutationObserver` |
| How many per loop turn | one | all of them, including newly added ones |
| Queues per event loop | several, browser chooses between them | one |
| Can rendering happen in between? | yes, between two tasks | no, the queue drains first |

Here is the classic ordering test. It runs the same way in Node and in browsers because it only uses timers and promises.

```js title="order.js"
console.log('1 script start');
setTimeout(() => console.log('8 timeout (a task)'), 0);
Promise.resolve()
  .then(() => console.log('4 first then'))
  .then(() => console.log('7 second then'));
queueMicrotask(() => console.log('5 queueMicrotask'));
(async () => {
  console.log('2 async function body runs synchronously');
  await null;
  console.log('6 after await');
})();
console.log('3 script end');
```

```output
1 script start
2 async function body runs synchronously
3 script end
4 first then
5 queueMicrotask
6 after await
7 second then
8 timeout (a task)
```

Walk through it. The whole script is one task, so lines 1, 2 and 3 print first: an `async` function runs synchronously until its first `await`. When the script finishes, the stack is empty and the microtask checkpoint begins. The queue holds three microtasks, in the order they were queued: the first `then`, the `queueMicrotask` callback, and the continuation after `await null`. Running the first `then` queues the second `then` at the back, so it prints after `6`. Only when the microtask queue is completely empty does the loop take the next task: the timer.

The "drain until empty" rule has a sharp consequence. If microtasks keep queuing microtasks, the loop never reaches the next task or the rendering step:

```js title="starve.js"
setTimeout(() => console.log('timer finally runs'), 0);
let count = 0;
function again() {
  count++;
  if (count < 100000) queueMicrotask(again); // each microtask queues another
  else console.log(`microtask queue drained after ${count} microtasks`);
}
queueMicrotask(again);
console.log('script end');
```

```output
script end
microtask queue drained after 100000 microtasks
timer finally runs
```

In a browser, those 100,000 microtasks also run before any frame can be painted. With no limit, the page would freeze exactly like an infinite `while` loop. This is called **microtask starvation**; see [[b1-microtask-starvation]]. Timers, by contrast, give the browser a chance to handle input and render between callbacks.

> [!MISTAKE] "await yields to the browser"
> `await somePromise` pauses your function, but the rest runs as a microtask. If the promise is already resolved, nothing else (no click, no paint) gets to run in between. To let the browser breathe, yield to a **task**: `setTimeout`, `MessageChannel`, or `scheduler.yield()` where supported ([[b3-scheduler-posttask]]).

A browser-only detail worth knowing: when the user clicks, the browser dispatches the event as one task and calls each listener in turn. After each listener returns, the stack is empty, so microtasks queued by the first listener run *before* the second listener. If you instead call `button.click()` from script, the listeners run inside your script's stack, and the microtasks wait until your script ends. The same listeners therefore produce different interleavings for real clicks and synthetic ones.

## Rendering Steps in the Loop {#b3-render-steps}

Updating the screen is not a separate thread racing your code. It is a **step of the event loop** on the main thread, called "update the rendering" in the HTML Standard. It runs only at a **rendering opportunity**, which in practice means the browser has decided a new frame is due, usually in time with the display's refresh rate (60 times a second on a 60 Hz screen, so roughly every 16.67 ms; see [[b3-frame-budget]]).

The browser may skip a rendering opportunity when nothing visible has changed, when the tab is hidden, or when it judges that rendering now would not help. It is allowed to render less often than the display refreshes, and it never renders in the middle of a task.

When the step does run, the specification lists its sub-steps in a fixed order for each document. The ones you will meet most often are:

1. Run the **resize** steps (fire `resize` if the viewport size changed).
2. Run the **scroll** steps (fire `scroll` events for scrolled elements and the document).
3. Evaluate **media queries** and report changes (`matchMedia` listeners).
4. Update **animations** and send animation events (CSS and Web Animations).
5. Run **animation frame callbacks**: every function passed to `requestAnimationFrame` ([[b3-raf]]).
6. Update **style and layout**, then deliver **`ResizeObserver`** notifications (which may cause another layout).
7. Update **`IntersectionObserver`** observations.
8. **Paint**: produce the frame for display.

```mermaid title="Rendering steps in one frame"
flowchart LR
  A["resize, scroll events"] --> B["media queries, animations"]
  B --> C["requestAnimationFrame callbacks"]
  C --> D["style + layout"]
  D --> E["ResizeObserver"]
  E --> F["IntersectionObserver"]
  F --> G["paint, then composite"]
```

This ordering explains several pieces of everyday advice. `scroll` and `resize` events are naturally limited to about once per frame because they are fired from this step, not from every pixel of movement. `requestAnimationFrame` callbacks run **just before** style and layout, so a style change made there is picked up by the very frame being prepared; a change made in `setTimeout` may land just after a frame was drawn and wait a whole frame. `ResizeObserver` callbacks run after layout, so sizes they read are fresh; if a callback changes layout again, the browser repeats layout (and gives up after a bounded number of rounds, reporting an error rather than looping forever).

Microtask checkpoints still apply inside this step: each `requestAnimationFrame` callback is JavaScript, and promise callbacks it queues run as soon as it returns, before the next rAF callback and well before paint.

Here is a browser-only sketch of the difference between "changes in one task" and "changes across tasks". It was not run for this lesson; the behaviour follows from the processing model above.

```js title="box.js (browser)"
const box = document.querySelector('.box');

// Case 1: both writes happen in one task. Rendering cannot run between them,
// so the user never sees red; the frame shows only blue.
box.style.background = 'red';
box.style.background = 'blue';

// Case 2: the second write is in a later task. A frame may or may not be
// painted in between, depending on timing, so red may flash briefly.
box.style.background = 'red';
setTimeout(() => { box.style.background = 'blue'; }, 0);
```

The first case shows why "show a spinner, then do heavy work" in one function fails: the spinner change is only visible after the task ends, and by then the work is done too. Rendering sync points are covered in [[b3-event-loop-rendering-sync]].

## Style → Layout → Paint → Composite Order {#b3-style-layout-paint-order}

Once the loop reaches the paint part of the rendering step, the browser turns the DOM and CSS into pixels through a pipeline. The stages always run in the same order, and each one depends on the output of the one before it.

**Style** (also called *recalculate style*) matches CSS rules to elements and produces the **computed style** for each element: every property resolved to a value, such as `display: flex` or `color: rgb(0, 0, 0)`. Changing a class name invalidates style for that element and possibly its descendants and siblings.

**Layout** (also called *reflow*) uses computed styles to work out the geometry of every box: its position and size in pixels. Layout is often the expensive stage, because one element's size can push others around. Changing `width`, `height`, `margin`, `font-size` or content text usually requires layout. See [[b3-layout]] and [[b3-reflow-repaint]].

**Paint** records drawing commands for each layer: "fill this rectangle with this colour, draw this text here, draw this shadow". Changing `color`, `background-color` or `box-shadow` usually needs paint but not layout. Chromium records the commands on the main thread and **rasterises** them (turns them into actual pixels) on other threads. See [[b3-paint]].

**Composite** takes the painted layers, positions them with their transforms and opacity, and produces the final frame. In Chromium this happens on the **compositor thread** and the GPU, not on the main thread. See [[b3-compositing]] and [[b3-compositor-thread]].

| Property changed | Style | Layout | Paint | Composite |
|---|---|---|---|---|
| `width`, `top`, `font-size`, text content | yes | yes | yes | yes |
| `color`, `background-color`, `box-shadow` | yes | no | yes | yes |
| `transform`, `opacity` on a composited layer | yes | no | no | yes |

The table is the practical result of the ordering: **a change triggers its stage and every stage after it, but not the ones before it.** That is why animating `transform` is cheaper than animating `left`. Moving an element with `left` runs layout and paint every frame on the main thread; moving it with `transform: translateX()` on its own layer only re-composites, which the compositor thread can do even while the main thread is busy. The exact set of properties that skip stages is an engine detail and can change between browser versions, so verify with the DevTools Performance panel rather than memorising lists. See [[b3-transform-opacity-compositing]].

The order also explains **forced synchronous layout**. Normally the browser waits until the rendering step to compute layout. But if your JavaScript writes a style and then *reads* geometry (`offsetWidth`, `getBoundingClientRect()`), the browser must run style and layout immediately so the value it returns is correct. Doing that read-after-write repeatedly in a loop is **layout thrashing** ([[b3-layout-thrashing]]):

```js title="thrash.js (browser)"
const items = document.querySelectorAll('.item');

// Slow: each iteration writes, then reads, forcing layout every time.
for (const el of items) {
  el.style.width = el.parentElement.offsetWidth / 2 + 'px';
}

// Faster: read everything first, then write everything.
const widths = [...items].map((el) => el.parentElement.offsetWidth);
items.forEach((el, i) => { el.style.width = widths[i] / 2 + 'px'; });
```

In the first loop, each write invalidates layout and the next read forces it to run again, so a list of 500 items can cause 500 layouts in one task. In the second, the reads happen while layout is still valid, and the writes are batched so the browser lays out once, in the rendering step.

## How it works internally

Each browser tab's page runs in a renderer process. Inside it, the main thread runs the event loop described above, while other threads handle networking, rasterisation and compositing. When a network response arrives, the network thread does not run your callback: it posts a task to the main thread's queue. When the user scrolls, the compositor thread can often scroll the already-painted layers by itself and only *then* post a `scroll` event task, which is why scrolling can stay smooth even when the main thread is busy, unless there is a non-passive `wheel` or `touchmove` listener the compositor has to wait for.

Timers are tasks with a minimum delay. `setTimeout(fn, 0)` does not mean "run now"; it means "queue a task once at least 0 ms has passed". Browsers clamp nested timers (after five levels of nesting) to at least 4 ms, and throttle timers in background tabs much more heavily. See [[b3-timers-browser]].

Workers ([[b3-web-workers]]) have their own event loop with tasks and microtasks, but no rendering step, because a worker has no document to draw.

## Worked example: why the spinner never shows

A user clicks "Export". The handler shows a spinner, then builds a large file synchronously:

```js title="export.js (browser)"
button.addEventListener('click', () => {
  spinner.hidden = false;      // a DOM change, queued for the next frame
  const csv = buildHugeCsv();  // 800 ms of synchronous work
  download(csv);
  spinner.hidden = true;
});
```

The whole listener is one task. The spinner change is real, but rendering cannot run until the task ends, and by then `hidden` is `true` again. The user sees nothing for 800 ms and then nothing at all. The fixes all give the loop a chance to render between "show" and "work": split the work into chunks that yield to a task, wait for a frame (see the double rAF pattern in [[b3-raf-double-buffer]]), or move the work to a worker. The following Node-runnable simulation shows yielding with a timer letting a queued "click" run between chunks:

```js title="chunks.js"
function busy(ms) {
  const start = performance.now();
  while (performance.now() - start < ms) {} // stands in for real work
}
// Pretend the user clicks right away; the handler is queued as a task.
setTimeout(() => console.log('  -> click handler runs'), 0);

async function processInChunks() {
  for (let chunk = 1; chunk <= 3; chunk++) {
    busy(40);
    console.log(`chunk ${chunk} done`);
    await new Promise((resolve) => setTimeout(resolve, 0)); // yield
  }
}
processInChunks();
```

```output
chunk 1 done
  -> click handler runs
chunk 2 done
chunk 3 done
```

Change the yield to `await Promise.resolve()` and the click handler prints only after all three chunks, because a resolved promise continues as a microtask inside the same task.

## In real systems

React schedules state updates and, in React 18 and later, batches them so that several `setState` calls in one task cause one render. Its scheduler yields back to the browser between chunks of rendering work using `MessageChannel` tasks, which is the same idea as the chunking example. Vue and Svelte flush DOM updates in a microtask (`nextTick` in Vue), so all changes made synchronously are applied together before the browser renders. Animation libraries drive frames with `requestAnimationFrame` and prefer `transform` and `opacity`. Performance tools such as Lighthouse and the Chrome DevTools Performance panel visualise exactly these pieces: tasks as grey bars, microtasks inside them, and the purple (style, layout) and green (paint) blocks of each frame.

## Trade-offs and alternatives

Microtasks are the right tool when work must happen *before* anything else observes the state, such as finishing a batch of DOM updates or resolving promises in order. Their cost is that they cannot be interrupted. Tasks are the right tool when you want the browser to stay responsive between pieces of work, at the cost of a small delay (and possible clamping) for each one. `requestAnimationFrame` is the right tool for visual updates tied to frames, and `requestIdleCallback` for work that can wait. For truly heavy computation, no scheduling trick on the main thread beats moving it to a worker.

## Common mistakes

- **Expecting `setTimeout(fn, 0)` to run before promise callbacks.** It is a task; promise callbacks are microtasks and always drain first.
- **Using `await` or `Promise.resolve()` to "yield to the UI".** It continues in the same task. Yield with a task-based API instead.
- **Interleaving DOM writes and geometry reads in a loop.** Each read after a write forces layout. Batch reads, then writes.
- **Animating `top`, `left`, `width` or `height`.** These need layout and paint every frame. Use `transform` and `opacity` where the effect allows.
- **Believing the browser renders after every DOM change.** It renders at most once per rendering opportunity, between tasks.

## Interview perspective

A common opener is "explain the event loop". A strong answer names the three phases (one task, drain microtasks, maybe render), states run-to-completion, and gives a consequence such as a frozen page during a long loop. Follow-ups usually ask for an output-ordering puzzle (walk through queues aloud, as in `order.js`), why `requestAnimationFrame` is better than `setTimeout` for animation (it runs in the rendering step just before style and layout, in step with the display), and why `transform` animations stay smooth (they only need compositing, which happens off the main thread). Mentioning that the event loop is defined by the HTML Standard, not by ECMAScript, shows you understand where the browser's part begins. More practice: [[b3-interview-event-loop]] and [[b1-event-loop-puzzles]].

```quiz
Q: A click handler does `el.style.color = 'red'`, then `await Promise.resolve()`, then `el.style.color = 'blue'`. What can the user see?
- [ ] A red flash, because `await` lets the browser paint
- [x] Only blue, because the code after `await` runs as a microtask before rendering
- [ ] Only red, because the second write is ignored
> The continuation after `await` is a microtask, and the microtask queue drains before the loop reaches the rendering step. Both writes therefore happen before any frame is painted. A red flash would need the second write to be in a later task.
```

```quiz
Q: Which change usually skips both layout and paint?
- [ ] Changing `width` from `100px` to `200px`
- [ ] Changing `background-color`
- [x] Changing `transform` on an element with its own compositor layer
> `transform` and `opacity` on a composited layer only require compositing. `width` changes geometry (layout and everything after), and `background-color` needs a new paint but not layout.
```

```quiz
Q: Why does an infinite chain of `queueMicrotask` calls freeze the page?
- [ ] Microtasks run on a separate thread that blocks the main thread
- [x] The microtask checkpoint runs until the queue is empty, so the loop never reaches tasks or rendering
- [ ] Browsers limit the page to one microtask per frame
> The checkpoint drains the queue including newly added microtasks. If each one queues another, the checkpoint never finishes, so no input task or rendering step can run.
```

## Practice

1. Predict the output of a script that logs `A`, schedules `setTimeout(() => log('B'))`, then `Promise.resolve().then(() => { log('C'); setTimeout(() => log('D')); })`, then logs `E`. Run it in Node to check.
2. In a blank page, make a button that sets a box red, does a 500 ms busy loop, and sets it blue. Record it in the DevTools Performance panel and find the task and the single frame after it.
3. Rewrite the layout-thrashing loop for a list of 1,000 items and compare both versions in the Performance panel.

## Quick revision {#quick-revision}

- One loop turn: run one task, drain all microtasks, then render if this is a rendering opportunity, then idle callbacks if there is time.
- Run to completion: nothing on the main thread interrupts a running task, including paint.
- Tasks: timers, events, `postMessage`, scripts. Several queues; browser picks between sources.
- Microtasks: `then`, `await` continuations, `queueMicrotask`, `MutationObserver`. One queue, drained completely, including new ones.
- Rendering steps in order: resize, scroll, media queries, animations, rAF callbacks, style and layout, ResizeObserver, IntersectionObserver, paint.
- Pipeline: style, layout, paint, composite. A change runs its stage and all later ones.
- `transform`/`opacity` on a layer: composite only. Colours: paint and composite. Geometry: everything.
- Reading geometry after a write forces synchronous layout; repeating that is layout thrashing.

## Key takeaways {#key-takeaways}

- The browser event loop is defined in the HTML Standard and alternates tasks, microtask checkpoints and rendering.
- A task runs to completion, so long synchronous work blocks input and painting.
- Microtasks drain completely before the next task or frame; `await` does not yield to the browser.
- Rendering happens at most once per rendering opportunity, with rAF callbacks just before style and layout.
- Style, layout, paint and composite run in order; cheaper animations change only later stages.
