---
summary: requestIdleCallback lets you run low-priority work only when the browser has nothing more important to do. You will learn when idle periods occur, how to use the deadline correctly, why the timeout option exists, and what not to do inside an idle callback.
difficulty: intermediate
minutes: 30
objectives:
  - Explain when the browser starts an idle period and why it is capped at 50 ms
  - Write an idle callback that processes a queue using `deadline.timeRemaining()`
  - Use the `timeout` option and `didTimeout` to guarantee progress
  - Choose between `requestIdleCallback`, `requestAnimationFrame`, `setTimeout` and `scheduler.postTask`
  - Avoid DOM writes and long work inside idle callbacks
---

## Introduction

Some work on a page matters, but not right now: sending analytics events, prefetching data for a page the user might open, warming a cache, building a search index for later. If that work runs in the middle of a scroll or right after a click, it competes with the things the user is waiting for. If it never runs, you lose the benefit.

`requestIdleCallback(callback, options)` solves this by asking the browser: "call me when you are idle". The browser runs the callback in an **idle period**, a stretch of time when it has finished the current frame's work, has no pending input and does not need to render again yet. It also tells the callback how long it may run, so the work fits into the gap instead of creating a new long task.

The API is defined in the W3C "Cooperative Scheduling of Background Tasks" specification. Chrome (since 47) and Firefox (since 55) support it. Safari did not ship it for many years; check a current compatibility table before relying on it, and always provide a fallback.

## Before you start

- [[b3-browser-event-loop]] — where idle callbacks sit in a turn of the loop: after tasks, microtasks and rendering.
- [[b3-long-tasks-browser]] — why work over 50 ms hurts responsiveness. Idle callbacks are designed to stay under that.
- [[b3-frame-budget]] — how a frame's time is split. Idle time is what is left over.

## The intuition

Think of a cleaner in an office who only vacuums when the meeting room is empty. Before starting, they check the room booking: "free for 12 minutes". They vacuum for about 10 minutes and leave before the next meeting. If the room is booked all day, a manager can say "vacuum by 6 pm whatever happens", and the cleaner will then go in even if it is busy. That deadline is the `timeout` option.

## How idle periods work

The browser enters an idle period in two situations.

1. **Between frames.** While the page is animating or the user is interacting, the browser produces a frame, and if the frame finished early, the time until the next frame is due is idle. At 60 Hz this is at most what remains of about 16.67 ms, often only a few milliseconds.
2. **When nothing is happening.** If there are no frames to produce and no tasks waiting, the browser starts longer idle periods, each capped at **50 ms**. The cap ensures that if the user suddenly clicks, the click waits at most 50 ms for the idle work to stop, which keeps responses within the 100 ms that feels instant.

Your callback receives an **`IdleDeadline`** object:

- `deadline.timeRemaining()` returns the milliseconds left in the current idle period (never more than 50, and `0` once it is over). Call it repeatedly; the value decreases as you work.
- `deadline.didTimeout` is `true` if the callback was run because its `timeout` expired rather than because the browser became idle.

`requestIdleCallback` returns a numeric id, and `cancelIdleCallback(id)` cancels a callback that has not run yet. Callbacks run in the order they were requested, and if a callback calls `requestIdleCallback` again, the new callback runs in the **next** idle period, not the current one.

## The standard pattern: drain a queue cooperatively

The intended way to use the API is to keep a queue of small jobs and process as many as fit in the remaining time, then reschedule:

```js title="idle-queue.js"
// A rough fallback for environments without requestIdleCallback (Node, older Safari).
// It is NOT real idle detection: it only gives each callback a 50 ms budget.
const ric = globalThis.requestIdleCallback ?? ((cb) => setTimeout(() => {
  const start = performance.now();
  cb({ didTimeout: false, timeRemaining: () => Math.max(0, 50 - (performance.now() - start)) });
}, 1));

const queue = Array.from({ length: 5 }, (_, i) => `analytics-event-${i + 1}`);

function flush(deadline) {
  // Keep a safety margin: stop while time remains, not when it hits zero.
  while (queue.length > 0 && deadline.timeRemaining() > 5) {
    console.log('sent', queue.shift());
  }
  if (queue.length > 0) ric(flush); // more next idle period
  else console.log('queue empty');
}
ric(flush);
console.log('page keeps working; idle work is scheduled');
```

```output
page keeps working; idle work is scheduled
sent analytics-event-1
sent analytics-event-2
sent analytics-event-3
sent analytics-event-4
sent analytics-event-5
queue empty
```

The output comes from running with the fallback in Node; in a browser the real API decides when `flush` runs, but the structure is the same. Three choices make this code correct. First, it **checks `timeRemaining()` before each job**, so it stops when the idle period ends instead of guessing how many jobs fit. Second, each job is **small**: one job that takes 30 ms would overrun a 5 ms idle period regardless of the check. Third, it **reschedules itself** when work remains, so a large queue spreads across many idle periods.

The fallback is common in production code, but be honest about what it is: `setTimeout` does not know whether the browser is idle. It only bounds each batch to 50 ms, which still prevents long tasks.

## The timeout option

On a busy page, idle periods may be rare. On a page that animates constantly, there may be none for a long time. If the work must happen eventually, pass a timeout:

```js title="timeout.js (browser)"
requestIdleCallback((deadline) => {
  if (deadline.didTimeout) {
    // Not idle: we were forced to run. Do the minimum and leave quickly.
    sendBeaconWithPendingEvents();
    return;
  }
  while (deadline.timeRemaining() > 1 && hasMoreWork()) doOneUnit();
}, { timeout: 2000 });
```

This browser snippet was not run here. With `{ timeout: 2000 }`, if no idle period has come within 2 seconds, the browser queues the callback as an ordinary task. It then runs even though the page is busy, `didTimeout` is `true`, and `timeRemaining()` returns `0`. That is why the callback should check `didTimeout` and do only essential work in that case; otherwise the timeout path becomes the long task you were trying to avoid.

## What not to do in an idle callback

**Do not change the DOM.** The idle period comes *after* the frame has been rendered. A DOM change made now invalidates style and layout and will be processed in the next frame, possibly forcing layout at an awkward moment, and the time it costs is hard to predict, so it can overrun the deadline. If idle work produces something to display, schedule the DOM update with `requestAnimationFrame` ([[b3-raf]]).

**Do not resolve or reject promises that trigger large work.** Their callbacks run as microtasks right after your idle callback returns, still inside the idle period's time slice, and that work is not covered by your deadline checks.

**Do not rely on it for timing-critical work.** Background tabs and battery-saving modes can delay idle callbacks heavily. Anything with a user-visible deadline belongs in a normal task or rAF.

## Choosing the right scheduling API

| Need | Use | Why |
|---|---|---|
| Update visuals for the next frame | `requestAnimationFrame` | runs just before style and layout |
| Run soon, after the current task | `setTimeout(fn, 0)` or `scheduler.postTask` | a regular task, cannot be starved by idleness |
| Run low-priority work without hurting responsiveness | `requestIdleCallback` | runs only in idle periods, with a deadline |
| Prioritised tasks with cancellation | `scheduler.postTask` | explicit priorities: `user-blocking`, `user-visible`, `background` |
| Heavy computation | Web Worker | leaves the main thread entirely |

`scheduler.postTask(fn, { priority: 'background' })` ([[b3-scheduler-posttask]]) covers similar ground with a simpler, promise-based API, but it does not give you a deadline. A long background task still blocks input once it starts. `requestIdleCallback` is the API that tells you *how much* time you have.

## In real systems

React's original Fiber design was inspired by `requestIdleCallback`; React later replaced it with its own scheduler built on `MessageChannel`, partly because idle periods were too infrequent and the API was missing in Safari. Analytics libraries flush queued events in idle callbacks. Frameworks and routers use idle time to prefetch code for likely next pages. Google's "idle until urgent" pattern defers initialisation of an object to an idle callback but runs it immediately if the object is needed first.

## Common mistakes

- **Doing all the work in one go.** Ignoring `timeRemaining()` turns the idle callback into a long task.
- **Writing to the DOM.** Schedule visual changes with rAF instead.
- **No timeout for important work.** On a constantly animating page, the callback may wait indefinitely.
- **Assuming the API exists everywhere.** Feature-detect and fall back.

## Interview perspective

A typical question: "how would you send analytics without slowing down the page?" Strong answers mention batching events, flushing them in `requestIdleCallback` with `timeRemaining()` checks, a `timeout` to bound delay, and `navigator.sendBeacon` on page hide. Follow-ups ask why the cap is 50 ms (so input waits at most 50 ms) and why DOM writes do not belong there (the frame has already been produced).

```quiz
Q: What does `deadline.timeRemaining()` return when an idle callback runs because its timeout expired?
- [ ] 50
- [x] 0
- [ ] The timeout value that was passed
> A timed-out callback is run as a normal task while the browser is not idle, so there is no idle time left: `timeRemaining()` returns 0 and `didTimeout` is true. The callback should do minimal work.
```

```quiz
Q: Why are idle periods capped at 50 ms even when the page is completely quiet?
- [ ] To save battery
- [x] So input arriving during idle work waits at most 50 ms, keeping responses under about 100 ms
- [ ] Because timers cannot be shorter than 50 ms
> The cap bounds how long a user's input can be delayed by idle work, leaving the rest of the 100 ms perceived-instant budget for the handler and the next frame.
```

## Practice

1. Build a queue of 10,000 tiny jobs and process it with `requestIdleCallback`, logging how many jobs each callback completed. Compare a quiet page with one running a CSS animation.
2. Add a `timeout` and log `didTimeout`. Make the page busy with a rAF loop and observe when timeouts occur.
3. Implement "idle until urgent": a getter that returns a value computed in idle time, or computes it synchronously if requested first.

## Quick revision {#quick-revision}

- `requestIdleCallback(cb, { timeout })` runs `cb` in an idle period; returns an id for `cancelIdleCallback`.
- Idle periods: leftover time after a frame, or up to 50 ms chunks when nothing else happens.
- `IdleDeadline`: `timeRemaining()` (≤ 50, decreases), `didTimeout`.
- Pattern: small jobs, check `timeRemaining()` before each, reschedule if work remains.
- Timeout: runs as a normal task with 0 time remaining; do minimal work.
- No DOM writes (use rAF), no heavy promise chains, no timing-critical work.
- Not in all browsers (historically Safari); feature-detect and fall back.

## Key takeaways {#key-takeaways}

- `requestIdleCallback` schedules low-priority work for when the browser has nothing better to do.
- The deadline tells you how long you may run; respect it by working in small units.
- `timeout` guarantees progress, but a timed-out callback runs while the page is busy.
- Visual changes belong in `requestAnimationFrame`, not in idle callbacks.
