---
summary: The Prioritized Task Scheduling API, `scheduler.postTask` and `scheduler.yield`, lets you queue main-thread work with an explicit priority, cancel it, change its priority later, and break long work into pieces without losing your place. You will learn how it works, how it differs from setTimeout and requestIdleCallback, and how to use it safely given its browser support.
difficulty: intermediate
minutes: 35
objectives:
  - Schedule work with `scheduler.postTask` using the three priorities and read its returned promise
  - Cancel and reprioritise tasks with `TaskController` and `TaskSignal`
  - Use `scheduler.yield()` to break up a long task and explain why it beats `setTimeout` for continuations
  - Compare `postTask` with `setTimeout`, `requestIdleCallback` and microtasks
  - Write feature-detected code with a fallback for browsers without the API
---

## Introduction

Until recently, JavaScript on the main thread had only blunt tools for scheduling. `setTimeout(fn, 0)` queues a task but says nothing about how important it is. `requestIdleCallback` waits for idle time, which may never come on a busy page. Microtasks run immediately and cannot be interrupted. None of them let you say "this is urgent, that can wait", and none let you cancel queued work cleanly.

The **Prioritized Task Scheduling API**, developed in the WICG and shipped in Chromium (version 94 for `postTask`, 129 for `yield`), adds a global `scheduler` object with two main methods:

- `scheduler.postTask(callback, options)` queues a **task** with a priority, optional delay and optional abort signal, and returns a promise for the callback's result.
- `scheduler.yield()` returns a promise that resolves in a new task, letting a long-running function pause, let the browser handle input and rendering, then continue with **priority over other pending work**.

Support in other engines has been arriving more slowly and unevenly, so always feature-detect.

## Before you start

- [[b3-browser-event-loop]] — the difference between tasks and microtasks is the whole point of this API.
- [[b3-long-tasks-browser]] — why breaking up work matters.
- [[b3-idle-callback]] — the older API for low-priority work, compared below.
- [[b1-promises]] and [[b1-async-await]] — `postTask` and `yield` are promise-based.

## The intuition

A hospital emergency room has triage. Patients are not seen strictly in arrival order: a heart attack goes before a sprained ankle, which goes before a routine check-up. Within each category, arrival order holds. A patient can be re-triaged if their condition changes, and a booked appointment can be cancelled. `postTask` brings that triage to the main thread's queue. It does not make any patient's treatment shorter, which is why breaking up long work still matters.

## The three priorities

| Priority | Meaning | Typical use |
|---|---|---|
| `user-blocking` | the user is waiting for this right now | responding to input, critical rendering |
| `user-visible` (default) | visible to the user but not blocking interaction | rendering below the fold, non-critical UI updates |
| `background` | not time-critical | analytics, prefetching, cache warming, logging |

The browser runs higher-priority `postTask` tasks before lower-priority ones that are ready, and keeps first-in-first-out order within one priority. How these priorities interleave with the browser's own work (input events, timers, rendering) is an implementation decision; in Chromium, `user-blocking` tasks rank close to input, and `background` tasks below other work.

This toy model, runnable in Node, shows only the ordering rule: one task per turn, highest priority first.

```js title="priority-model.js"
// A toy model of prioritised task queues, to show the ordering rule.
// Real browsers implement this inside the event loop; this is only a sketch.
const queues = { 'user-blocking': [], 'user-visible': [], background: [] };
let scheduled = false;

function postTask(fn, { priority = 'user-visible' } = {}) {
  return new Promise((resolve) => {
    queues[priority].push(() => resolve(fn()));
    if (!scheduled) { scheduled = true; setTimeout(runNext, 0); }
  });
}

function runNext() {
  // Pick the highest non-empty priority, run ONE task, then yield again.
  const q = queues['user-blocking'].length ? queues['user-blocking']
    : queues['user-visible'].length ? queues['user-visible'] : queues.background;
  q.shift()();
  const left = Object.values(queues).some((list) => list.length);
  if (left) setTimeout(runNext, 0); else scheduled = false;
}

postTask(() => console.log('background: prefetch'), { priority: 'background' });
postTask(() => console.log('user-visible: render list'));
postTask(() => console.log('user-blocking: respond to click'), { priority: 'user-blocking' });
postTask(() => 42, { priority: 'background' }).then((v) => console.log('result', v));
```

```output
user-blocking: respond to click
user-visible: render list
background: prefetch
result 42
```

The background prefetch was posted first but runs last among the logging tasks, because both higher priorities had work ready. The last call shows the promise: whatever the callback returns becomes the resolved value.

## Using postTask in the browser

The real API has the same shape. The following browser code was not run for this lesson:

```js title="post-task.js (browser)"
if ('scheduler' in globalThis && 'postTask' in scheduler) {
  const html = await scheduler.postTask(() => renderResults(data), {
    priority: 'user-visible',
  });
  scheduler.postTask(() => sendAnalytics(), { priority: 'background', delay: 1000 });
}
```

The options are:

- `priority`: one of the three strings above.
- `delay`: milliseconds to wait before the task is *queued*, like `setTimeout`'s delay.
- `signal`: an `AbortSignal` or `TaskSignal` to cancel the task or control its priority.

The returned promise resolves with the callback's return value, or rejects if the callback throws. If the task is aborted before it runs, the promise rejects with an `AbortError` `DOMException`. Because it is a promise, an unhandled rejection from an aborted task shows up in the console; catch it when you abort on purpose.

## Cancelling and reprioritising

A **`TaskController`** is an `AbortController` that also controls priority. Its `signal` is a **`TaskSignal`** with a `priority` property and a `prioritychange` event.

```js title="task-controller.js (browser)"
const controller = new TaskController({ priority: 'background' });

const p = scheduler.postTask(() => buildSearchIndex(), { signal: controller.signal });
p.catch((err) => { if (err.name !== 'AbortError') throw err; });

searchBox.addEventListener('focus', () => {
  controller.setPriority('user-blocking'); // the user needs it now
});
window.addEventListener('pagehide', () => controller.abort());
```

Every task that shares the signal moves together: change the priority once and all of them are reordered, abort once and all pending ones are cancelled. This suits work tied to a component's lifetime, such as a route that the user navigates away from. Note that you cannot pass both a `priority` option and a signal that has its own priority expecting the signal to win; when both are given, the explicit `priority` option takes precedence for that task. If you plan to change priorities later, set priority only on the controller.

## scheduler.yield()

Breaking up a long task with `setTimeout` has a hidden cost: your continuation goes to the **back** of the task queue. If other scripts queued many tasks meanwhile (third-party widgets, timers), your work waits behind all of them. `scheduler.yield()` solves that:

```js title="yield.js (browser)"
async function processItems(items) {
  for (let i = 0; i < items.length; i++) {
    process(items[i]);
    if (i % 100 === 99) {
      await scheduler.yield(); // input and rendering can run here
    }
  }
}
```

`await scheduler.yield()` ends the current task. The browser can then handle pending input and render a frame. Your function resumes in a new task that is placed **ahead of** other tasks of the same priority, so it is not starved. When called inside a `postTask` callback, the continuation inherits that task's priority and signal.

A widely used fallback keeps the same call site working everywhere:

```js title="yield-fallback.js"
function yieldToMain() {
  if (globalThis.scheduler?.yield) return scheduler.yield();
  return new Promise((resolve) => setTimeout(resolve, 0));
}

(async () => {
  for (let step = 1; step <= 3; step++) {
    console.log('step', step);
    await yieldToMain();
  }
  console.log('done');
})();
```

```output
step 1
step 2
step 3
done
```

In Node there is no `scheduler`, so this uses the timer path; in Chromium it uses `scheduler.yield()`. Either way each step is its own task.

## How it compares

| API | Kind | Priority | Cancel | Deadline info |
|---|---|---|---|---|
| `queueMicrotask` / `await` | microtask | none (always first) | no | no |
| `setTimeout(fn, 0)` | task | none | `clearTimeout` | no |
| `requestIdleCallback` | idle task | lowest, only when idle | `cancelIdleCallback` | yes, `timeRemaining()` |
| `scheduler.postTask` | task | three levels, changeable | `AbortSignal` | no |
| `scheduler.yield` | task continuation | inherits, ahead of peers | via inherited signal | no |

The most important row difference: microtasks do not let input or rendering run, while everything below them does. And `postTask` with `background` priority is not the same as idle: a background task, once started, runs to completion even if the user clicks. Keep background tasks short too.

## In real systems

Chrome's guidance for improving INP recommends `scheduler.yield()` with a `setTimeout` fallback as the default way to break up long tasks. Framework schedulers (React's included) predate this API and implement similar priority queues on top of `MessageChannel`; `postTask` brings a native version that all scripts on the page share, so priorities from different libraries can be compared. Analytics and prefetch code uses `background` priority; input-driven rendering uses `user-blocking`.

## Common mistakes

- **Calling `scheduler.postTask` without feature detection.** It throws a `ReferenceError` where unsupported.
- **Treating priority as a speed-up.** Priority changes order, not duration. A 300 ms `user-blocking` task is still a long task.
- **Ignoring rejections from aborted tasks.** Catch `AbortError` when aborting on purpose.
- **Using `await Promise.resolve()` instead of `scheduler.yield()`.** The former is a microtask and yields nothing to the browser.

## Interview perspective

Questions here often follow an INP discussion: "how would you break up a 400 ms handler?" Strong answers do the urgent visual update first, then `await scheduler.yield()` (with fallback) before the rest, and explain that `yield` continuations go ahead of other queued tasks while `setTimeout` continuations go to the back. Another angle: "how is postTask different from requestIdleCallback?" Priority-based queueing and cancellation versus idle-only execution with a deadline.

```quiz
Q: Why can `await scheduler.yield()` finish a long job sooner than `await new Promise(r => setTimeout(r, 0))`?
- [ ] It runs the continuation as a microtask
- [x] Its continuation is queued ahead of other pending tasks of the same priority
- [ ] It moves the work to a background thread
> Both end the current task so input and rendering can run. A `setTimeout` continuation joins the back of the queue behind other scripts' tasks; a `yield` continuation is prioritised. It is still a task on the main thread, not a microtask or another thread.
```

```quiz
Q: A `postTask` call with a `TaskController` signal is aborted before it runs. What happens to its promise?
- [ ] It resolves with `undefined`
- [x] It rejects with an `AbortError`
- [ ] It stays pending forever
> Aborting removes the task from the queue and rejects the returned promise with an `AbortError` `DOMException`, so callers can tell cancellation apart from completion.
```

## Practice

1. Post five tasks with mixed priorities in Chromium and log their order. Then post them inside one `user-blocking` task and compare.
2. Build a search index in `background` tasks controlled by a `TaskController`, and raise the priority when the search box gains focus.
3. Replace a `setTimeout` chunking loop with the `yieldToMain` helper and measure INP with the DevTools Performance panel.

## Quick revision {#quick-revision}

- `scheduler.postTask(fn, { priority, delay, signal })` queues a task and returns a promise of `fn`'s result.
- Priorities: `user-blocking` > `user-visible` (default) > `background`; FIFO within a priority.
- `TaskController` (extends `AbortController`): `setPriority()`, `abort()`; signal has `priority` and `prioritychange`.
- Aborted task: promise rejects with `AbortError`.
- `scheduler.yield()`: end the task, let input/render run, resume ahead of same-priority tasks; inherits priority inside `postTask`.
- Chromium 94+ (`postTask`), 129+ (`yield`); feature-detect, fall back to `setTimeout`.
- Priority changes order, not duration; keep every task short.

## Key takeaways {#key-takeaways}

- `postTask` adds explicit priorities, delays and cancellation to main-thread tasks.
- A shared `TaskController` cancels or reprioritises a whole group of tasks at once.
- `scheduler.yield()` is the preferred way to split long tasks, because continuations are not starved.
- Microtasks never yield to the browser; `postTask` and `yield` always create real tasks.
- Feature-detect and keep a `setTimeout` fallback.
