---
summary: setTimeout and setInterval schedule code to run later as tasks on the browser's event loop. You will learn why a delay is only a minimum, how browsers clamp and throttle timers, how setInterval differs from a chain of setTimeout calls, and which alternative to use for animation and precise timing.
difficulty: intermediate
minutes: 40
objectives:
  - Schedule, pass arguments to and cancel timers with setTimeout, setInterval and their clear functions
  - Explain, with the event loop, why a timer's delay is a minimum and never a guarantee
  - Predict the order of synchronous code, microtasks and timer callbacks
  - Explain nesting clamps, background-tab throttling and the maximum delay
  - Choose between setInterval, recursive setTimeout and requestAnimationFrame
---

## Introduction

Web pages constantly need to do something *later*: hide a toast after three seconds, poll a server every thirty, debounce a search box until the user stops typing, retry a failed request after a pause. The browser provides two functions for this, `setTimeout` (run once after a delay) and `setInterval` (run repeatedly). They look trivial, and most of the time they are. But they are also the source of classic bugs: animations that stutter, countdowns that drift, polling that stops in background tabs, and `setTimeout(fn, 0)` that does not run "immediately".

All of those follow from one fact: **a timer does not run your code at a time; it queues a task after a time**, and the task waits its turn on the single main thread. This lesson builds that model and then covers the browser-specific rules — clamping, throttling, limits — that sit on top of it.

Timers are defined by the HTML Standard as methods of `window` (and of worker global scopes), not by the JavaScript language. Node.js has functions with the same names and similar behaviour, but different return values and no tab throttling. Where the examples below are runnable, their output was checked in Node and the ordering is the same in browsers; timing values differ between machines.

## Before you start

- [[b1-settimeout]] — the language-level introduction to `setTimeout`, callbacks and closures.
- [[b3-browser-event-loop]] — tasks, the task queue and rendering steps. This lesson applies that model.
- [[b3-task-queue-microtask]] — microtasks run before the next task, which decides ordering below.
- [[b1-closures]] — timer callbacks are closures over the variables around them.

## The API

```js title="timer-api.js"
const timeoutId = setTimeout(callback, delayMs, arg1, arg2); // once
const intervalId = setInterval(callback, delayMs, arg1);      // repeatedly
clearTimeout(timeoutId);
clearInterval(intervalId);
```

The delay is in milliseconds and defaults to 0. Extra arguments after the delay are passed to the callback, which avoids wrapping it in an arrow function. In browsers, both functions return a positive integer **ID**; passing it to the matching clear function cancels the timer if it has not run yet. Clearing an ID that already ran, or an invalid ID, does nothing. Timeouts and intervals share one pool of IDs per global object, so `clearTimeout` can cancel an interval — but use the matching function for readability. In Node, the return value is a `Timeout` object rather than a number.

```js title="timer-basics.js"
function greet(name, punctuation) {
  console.log(`Hello, ${name}${punctuation}`);
}
const id = setTimeout(greet, 20, 'Ravi', '!');
const cancelled = setTimeout(() => console.log('never runs'), 10);
clearTimeout(cancelled);

let ticks = 0;
const intervalId = setInterval(() => {
  ticks++;
  console.log('tick', ticks);
  if (ticks === 3) clearInterval(intervalId);
}, 5);
```

```output
tick 1
tick 2
tick 3
Hello, Ravi!
```

The cancelled timer never runs. The interval fires at roughly 5, 10 and 15 ms and then clears itself; the 20 ms greeting comes after. If the machine were busy, the exact interleaving near 15–20 ms could change, which is the first hint that delays are not exact.

`setTimeout` also accepts a string of code instead of a function, which is evaluated like `eval`. Never use it: it is slow, has surprising scope, and is blocked by a Content Security Policy without `'unsafe-eval'`.

## The model: a delay is a minimum

The browser's main thread runs one task at a time: a script, an event handler, a timer callback. When you call `setTimeout(fn, 100)`, the browser starts a clock outside the main thread. After 100 ms it **queues a task** that will call `fn`. That task runs when the main thread finishes what it is doing, runs all pending microtasks, and the event loop picks it. So the delay is the *earliest* moment `fn` can run.

```js title="delay-is-minimum.js"
const start = Date.now();
setTimeout(() => console.log('waited at least 50 ms:', Date.now() - start >= 50), 50);
const end = Date.now() + 100;
while (Date.now() < end) {} // busy work blocks the only thread
console.log('busy loop finished');
```

```output
busy loop finished
waited at least 50 ms: true
```

The timer was due at 50 ms, but the thread was busy until 100 ms, so the callback ran after about 100 ms. In a real page, a long task like that loop also freezes clicks, scrolling and rendering ([[b3-long-tasks-browser]]).

### Ordering with microtasks

Because a timer callback is a separate task, all synchronous code and all microtasks queued before it run first, even with a delay of 0:

```js title="ordering.js"
console.log('1: script starts');
setTimeout(() => console.log('5: timeout 0'), 0);
setTimeout(() => console.log('6: timeout 10'), 10);
Promise.resolve().then(() => console.log('3: microtask'));
queueMicrotask(() => console.log('4: queueMicrotask'));
console.log('2: script ends');
```

```output
1: script starts
2: script ends
3: microtask
4: queueMicrotask
5: timeout 0
6: timeout 10
```

The script is one task. When it ends, the microtask queue is drained (lines 3 and 4). Only then does the event loop take the next task, the 0 ms timer. `setTimeout(fn, 0)` therefore means "after the current task and its microtasks, and after any tasks already due", not "now". Developers use it deliberately to let the browser render or handle input before continuing, though `scheduler.yield()` (Chromium) and `requestAnimationFrame` are more precise tools for that today.

```mermaid title="Path of a timer callback"
flowchart LR
  A["setTimeout(fn, 100)"] --> B["Timer runs off the main thread"]
  B -->|"100 ms elapsed"| C["Task queued"]
  C --> D{"Main thread free and microtasks drained?"}
  D -->|"no"| D
  D -->|"yes"| E["fn() runs"]
```

## Browser rules on top of the model

### Nesting clamp

The HTML Standard says that once timers are nested more than five levels deep — a timeout callback scheduling another timeout, and so on — any delay below 4 ms is raised to 4 ms. The rule exists because early pages used `setTimeout(fn, 0)` loops that spun the CPU. The consequence is that a recursive `setTimeout(step, 0)` loop runs at most about 250 times per second after its first few iterations. Older browsers also clamped every delay to at least 1 ms; Chrome removed that in version 101, so do not rely on either side of it.

### Background throttling

Browsers slow down timers in pages the user cannot see, to save battery and CPU:

- In a hidden tab, timers in all major browsers run at most about **once per second**.
- Chrome adds **intensive throttling** (since Chrome 88): after a page has been hidden for five minutes, chained timers are batched to run once per minute, with exceptions such as pages playing audio.
- Iframes that are off-screen or cross-origin may also be throttled, and power-saving modes can throttle visible pages.

So a page that counts seconds with `setInterval(tick, 1000)` and `count++` will be wrong after the user switches tabs. Compute elapsed time from timestamps (`Date.now()` or `performance.now()`) instead of counting callbacks, and pause work when hidden using the [[b3-page-visibility]] API.

### Maximum delay

Browsers store the delay as a signed 32-bit integer, so the maximum is 2,147,483,647 ms (about 24.8 days). A larger value overflows and the timer fires almost immediately. Node prints a `TimeoutOverflowWarning` and uses 1 ms; browsers do it silently. For very long waits, schedule a shorter timer that checks the target time and reschedules.

### `this` inside callbacks

The browser calls a timer callback with `this` set to the `window` (in a worker, the worker global). A method passed directly therefore loses its object: `setTimeout(counter.increment, 100)` calls `increment` with `this === window`. Pass an arrow function, `() => counter.increment()`, or a bound function. See [[b1-this-lost]].

## setInterval versus recursive setTimeout

`setInterval(fn, 1000)` schedules `fn` every 1000 ms measured from when the interval was set up, regardless of how long `fn` takes. It does not stack up calls: if `fn` takes longer than the interval, the next call happens as soon as possible after it, so the gap between calls shrinks to nothing. And if `fn` starts asynchronous work, such as a `fetch`, the interval does not wait for it at all, so requests can overlap when the network is slow.

A **recursive `setTimeout`** schedules the next run at the end of the current one, guaranteeing a gap between runs:

```js title="polling.js"
// Poll every 5 s *after* the previous request finishes; back off on errors.
async function poll(delay = 5000) {
  try {
    const res = await fetch('/api/status');
    render(await res.json());
    delay = 5000;
  } catch {
    delay = Math.min(delay * 2, 60_000); // exponential back-off, capped
  }
  pollTimer = setTimeout(poll, delay, delay);
}
let pollTimer = setTimeout(poll, 0);
```

This pattern never overlaps requests, adapts its delay, and stops cleanly with `clearTimeout(pollTimer)`. (It uses `fetch` and a `render` function from the surrounding page, so it is a fragment, not a standalone program.)

| | `setInterval` | Recursive `setTimeout` |
|---|---|---|
| Gap between runs | Shrinks when the callback is slow | At least the delay, always |
| Async work | Can overlap | Waits for completion |
| Changing the delay | Clear and recreate | Pass a new delay each time |
| Drift over long periods | Low for fast callbacks | Accumulates callback time |

Neither is a precise clock. For a countdown display, render from the difference between now and a target timestamp on each tick, so a late tick shows the right value.

## Timers and animation

Moving something with `setInterval(move, 16)` tries to match a 60 Hz display, but timers are not synchronised with the screen's refresh. Some frames get two updates and some none, which looks like stutter, and the timer keeps running at its throttled rate in background tabs. `requestAnimationFrame(callback)` runs the callback just before the browser paints the next frame, at the display's refresh rate (60, 120 Hz or more), and pauses in hidden tabs. Use it for anything visual; see [[b1-requestanimationframe-js]] and [[b3-cancel-animation-frame]].

## How it works internally

Each global object (window or worker) keeps a **map of active timers** from ID to deadline. When a timer is created, the browser records it and asks its scheduler to wake up at the deadline. At that moment the scheduler queues a task on the timer task source. In Chromium, that task source has its own queue, and the event loop may prioritise input or rendering ahead of it, which is another reason callbacks can be late. For a repeating timer, the browser runs the callback and then schedules the next occurrence. Clearing removes the entry from the map, so a task that was already queued finds no entry and does nothing.

Timer resolution itself is limited: operating systems wake threads at a coarse granularity, and browsers deliberately coarsen high-resolution clocks to defend against timing side-channel attacks.

## Common mistakes

- **Expecting `setTimeout(fn, 0)` to run before promises.** Microtasks always run first.
- **Counting ticks to measure time.** Throttling and late callbacks make counts wrong; subtract timestamps.
- **Not clearing timers on teardown.** In a React component, a timer started in `useEffect` must be cleared in its cleanup, or it runs after unmount and can update stale state.
- **`setInterval` with `fetch`.** Requests pile up on a slow network; use recursive `setTimeout`.
- **Passing an object method directly.** `this` becomes `window`.
- **Calling the callback instead of passing it.** `setTimeout(save(), 1000)` runs `save` now and schedules its return value.

## Interview perspective

Expect an ordering puzzle mixing `console.log`, `setTimeout(…, 0)` and promises: answer by naming the current task, the microtask checkpoint and the next task, as in the ordering example. Follow-ups include "Why is my interval slower in a background tab?" (throttling), "Implement debounce" (clear and reset a timeout on every call), and "How would you build an accurate countdown?" (timestamps, not counters, plus `requestAnimationFrame` or a coarse timer for repainting).

```quiz
Q: In what order are A, B and C logged?  `setTimeout(() => log('A'), 0); Promise.resolve().then(() => log('B')); log('C');`
- [ ] A, B, C
- [ ] C, A, B
- [x] C, B, A
- [ ] B, C, A
> `C` runs synchronously in the current task. When that task ends, the microtask queue (`B`) is drained. Only then can the event loop run the timer task (`A`). A 0 ms delay does not make a timer jump ahead of microtasks.
```

```quiz
Q: A callback that does a fetch is scheduled with `setInterval(cb, 2000)`. The network becomes slow and each request takes 5 s. What happens?
- [ ] The interval waits for each request to finish before starting the next
- [x] New requests start every 2 s while earlier ones are still in flight, so they overlap
- [ ] The browser cancels the interval automatically
- [ ] Each callback is delayed until the previous fetch resolves
> `setInterval` does not know about promises: the callback returns as soon as `fetch` starts, so the next call is scheduled on time. Recursive `setTimeout` after `await` avoids the overlap.
```

```quiz
Q: A timer callback calls `setTimeout(next, 0)`, which calls it again, many times. Why does the loop run no faster than about 250 iterations per second after a few levels?
- [ ] Each `setTimeout` call takes 4 ms of CPU time
- [x] The HTML Standard raises delays below 4 ms to 4 ms once nesting exceeds five levels
- [ ] Browsers merge timers with the same callback
- [ ] Microtasks are run between each iteration
> The nesting clamp exists to stop runaway zero-delay loops. 1000 ms / 4 ms gives about 250 iterations per second; the CPU cost of the call itself is tiny.
```

## Practice

1. Implement `debounce(fn, ms)` and `throttle(fn, ms)` using only `setTimeout` and `clearTimeout`, and explain the difference with a search box and a scroll handler.
2. Build a countdown to a target `Date` that stays correct after the tab has been hidden for two minutes.
3. Write `sleep(ms)` returning a promise, then use it to rewrite the polling example with a `while` loop and an `AbortController` to stop it.
4. Predict, then run, the order of output for a script that mixes two `setTimeout(…, 0)` calls, a promise chain of three `.then`s and a `queueMicrotask` inside the first timer.

## Quick revision {#quick-revision}

- `setTimeout(fn, ms, ...args)` once; `setInterval(fn, ms, ...args)` repeatedly. Return a numeric ID in browsers (Node: `Timeout` object). `clearTimeout`/`clearInterval` cancel; shared ID pool.
- Delay = minimum. Callback is a task; runs after current task, its microtasks, and earlier due tasks.
- Order: sync → microtasks (`then`, `queueMicrotask`) → timer tasks.
- Nesting > 5 levels: delays < 4 ms clamped to 4 ms.
- Hidden tabs: ~1 per second; Chrome intensive throttling after 5 min hidden: once per minute for chained timers.
- Max delay 2^31 − 1 ms (~24.8 days); larger overflows and fires almost immediately.
- `this` in callback = global object; wrap methods in arrows.
- `setInterval` ignores callback duration and async work; recursive `setTimeout` guarantees gaps.
- Animation: `requestAnimationFrame`. Measure time with timestamps, not tick counts. Clear timers on teardown.

## Key takeaways {#key-takeaways}

- A timer queues a task after a delay; the main thread decides when it actually runs, so delays are lower bounds.
- Microtasks always run before the next timer, which explains every `setTimeout(…, 0)` ordering puzzle.
- Browsers clamp nested short timers and throttle hidden pages, so long-running timers must compute time from timestamps.
- Prefer recursive `setTimeout` for polling and anything asynchronous, and `requestAnimationFrame` for visual updates.
- Always keep the ID and clear the timer when the work it belongs to ends.
