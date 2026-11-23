---
summary: A long task is any piece of main-thread work that runs for more than 50 ms without a break. You will learn why that threshold exists, how to detect long tasks with the Long Task API, which symptoms they cause, and how to break them up.
difficulty: intermediate
minutes: 40
objectives:
  - Explain what a long task is and why the threshold is 50 ms
  - Observe long tasks with `PerformanceObserver` and read a `PerformanceLongTaskTiming` entry
  - Recognise the symptoms of a blocked main thread and link each to its cause
  - Calculate Total Blocking Time from a list of task durations
  - Choose a fix for a long task: chunking, yielding, deferring or moving work to a worker
---

## Introduction

In [[b3-browser-event-loop]] you saw that the main thread runs one task at a time and that nothing, not even a click or a repaint, can interrupt a running task. That rule is harmless when tasks are short. It becomes a problem when one task runs for a long time: everything else waits.

A **long task** is a task that occupies the main thread for **more than 50 milliseconds**. The term comes from the W3C Long Tasks specification, and the 50 ms threshold is the same one used by Lighthouse, Total Blocking Time and Chrome's performance tools. Long tasks are the most common reason a page "feels slow" even when it loads quickly: buttons that react late, typing that lags, scrolling that stutters.

This lesson covers what counts as a long task, how to measure it in production, what users experience when the main thread is blocked, and the standard ways to fix it.

## Before you start

- [[b3-browser-event-loop]] — tasks, microtasks and the rendering step. A long task is defined in those terms.
- [[b3-frame-budget]] — how much time one frame allows. Long tasks are measured against a different, longer budget, and the lesson explains why.
- Basic familiarity with the browser DevTools Performance panel helps but is not required.

## The intuition

Imagine a shop with one cashier. If every customer takes 10 seconds, a new arrival barely waits. If one customer insists on paying for 300 items one by one, everyone behind them waits minutes, no matter how quick their own purchase is. The cashier is not slow; the queue is blocked by one large job. The fix is not a faster cashier but letting other customers through between batches of that big order.

## Why 50 ms

Research summarised in Google's RAIL model found that users perceive a response within about **100 ms** as immediate. If the browser receives a click at a random moment during a running task, the click waits, on average, for half of that task, and in the worst case for all of it. Keeping every task at 50 ms or less leaves the other 50 ms of the 100 ms budget for the event handler itself and the next frame. So 50 ms is not a frame budget (that is about 16.67 ms at 60 Hz); it is a **responsiveness** budget.

A long task is measured from the start of the task to its end, including every microtask that ran in its checkpoint. Rendering work (style, layout, paint) performed in the same turn can also count when the browser attributes it to the task; the details vary by browser and tool.

## Total Blocking Time

Lighthouse and lab tools summarise long tasks as **Total Blocking Time (TBT)**: for each long task between First Contentful Paint and the moment the page becomes reliably interactive, add up the part of its duration **beyond** 50 ms. A 70 ms task contributes 20 ms; a 40 ms task contributes nothing.

```js title="tbt.js"
// Total Blocking Time: the part of each long task beyond 50 ms.
const taskDurations = [30, 120, 70, 250, 45]; // ms, from a trace
const blocking = taskDurations.map((d) => Math.max(0, d - 50));
const tbt = blocking.reduce((sum, b) => sum + b, 0);
console.log('blocking per task:', blocking);
console.log(`Total Blocking Time: ${tbt} ms`);
```

```output
blocking per task: [ 0, 70, 20, 200, 0 ]
Total Blocking Time: 290 ms
```

The excess-only rule matters: ten 49 ms tasks add nothing to TBT, while one 500 ms task adds 450 ms. That matches user experience, because input can slip between short tasks but must wait out a long one. TBT is a lab metric; in the field, the user-facing result is measured by Interaction to Next Paint ([[b3-inp]]).

## Long Task API / PerformanceLongTaskTiming {#b3-long-task-api}

The **Long Task API** lets a page observe its own long tasks while real users use it. It is part of the Performance Timeline: you create a `PerformanceObserver` for the entry type `"longtask"`, and the browser delivers a **`PerformanceLongTaskTiming`** entry for each task longer than 50 ms.

```js title="observe-long-tasks.js (browser)"
const observer = new PerformanceObserver((list) => {
  for (const entry of list.getEntries()) {
    console.log(
      `long task: ${Math.round(entry.duration)} ms`,
      `at ${Math.round(entry.startTime)} ms`,
      `name=${entry.name}`,
      entry.attribution.map((a) => a.containerType).join(',')
    );
  }
});
observer.observe({ type: 'longtask', buffered: true });
```

This snippet needs a browser and was not run here. Each entry has these fields:

| Field | Meaning |
|---|---|
| `entryType` | always `"longtask"` |
| `startTime` | when the task started, in ms since the page's time origin |
| `duration` | how long it ran, in ms (always above 50) |
| `name` | which browsing context caused it: `"self"`, `"same-origin-ancestor"`, `"same-origin-descendant"`, `"cross-origin-ancestor"`, `"cross-origin-descendant"`, `"unknown"` and similar values |
| `attribution` | a list of `TaskAttributionTiming` objects with `containerType` (`"window"`, `"iframe"`, `"embed"`, `"object"`), `containerSrc`, `containerId` and `containerName` |

The `name` and `attribution` fields tell you **which frame** was responsible, for example a third-party ad iframe, but not **which script or function**. That limitation is deliberate (it avoids leaking information across origins) and is the API's main weakness. Your observer callback is also called in a later task, so it reports after the fact; it cannot stop a long task.

Support matters. The Long Task API is implemented in Chromium-based browsers; it is not available in Firefox or Safari at the time of writing, so feature-detect before using it:

```js title="detect.js (browser)"
if (PerformanceObserver.supportedEntryTypes?.includes('longtask')) {
  // safe to observe long tasks
}
```

Chromium (from version 123) also ships the **Long Animation Frames API** (entry type `"long-animation-frame"`, often called LoAF). Instead of single tasks, it reports frames that took longer than 50 ms from start to paint, and lists the scripts that ran in them with their source URL and function name. It answers "which script?" where the Long Task API cannot, so new monitoring code usually prefers it where available and keeps `longtask` as a fallback.

In practice, Real User Monitoring (RUM) libraries batch these entries and send summaries (count, total duration, worst task, attribution) to an analytics endpoint. Sending one request per entry would itself create main-thread work, so batching matters.

## Main-Thread Blocking Symptoms {#b3-main-thread-blocking}

**Main-thread blocking** means the main thread is busy with a task and cannot start anything else. Users never see "a long task"; they see its symptoms. Learning to map a symptom back to its cause is the key debugging skill.

**Delayed input.** A click, tap or key press is queued as a task and must wait for the current one to finish. The button seems dead, then reacts all at once. This waiting time is the *input delay* part of an interaction; see [[b3-input-delay]]. The following simulation in Node shows the effect with a timer standing in for the click:

```js title="blocked-click.js"
function busy(ms) {
  const start = performance.now();
  while (performance.now() - start < ms) {}
}
const clickTime = performance.now(); // the user clicks now...
setTimeout(() => {
  // ...but the handler can only start once the current task ends
  const delay = performance.now() - clickTime;
  console.log(`input delay ~${Math.round(delay / 10) * 10} ms`);
}, 0);
busy(120); // a long task that was already running
console.log('long task ends');
```

```output
long task ends
input delay ~120 ms
```

The exact number depends on the machine and timer precision, but it is always at least the remaining length of the blocking task.

**Frozen visual updates.** No frame can be produced during a task, so text typed into an input does not appear, hover styles do not change, and JavaScript-driven animations (including `requestAnimationFrame` loops) stop. Animations of `transform` and `opacity` that run on the compositor thread can continue, which is a useful clue in DevTools: if a CSS spinner keeps turning but nothing else updates, the main thread is blocked.

**Janky or delayed scrolling.** Ordinary scrolling is handled by the compositor and stays smooth. But if the page has a non-passive `wheel` or `touchmove` listener, the compositor must ask the main thread whether `preventDefault()` will be called, and it waits for the blocking task to end. Marking such listeners `{ passive: true }` removes that dependency.

**Late timers and network callbacks.** `setTimeout` callbacks, `fetch` resolutions and `message` events all queue behind the long task, so polling intervals drift and UI updates from network data appear late.

**Poor metrics.** Long tasks during load raise TBT and can delay Largest Contentful Paint; long tasks during use raise INP ([[b3-core-web-vitals]]).

| Symptom | Likely cause | Where to look |
|---|---|---|
| Click reacts late | long task before the handler | DevTools Performance: red-cornered task bars |
| Typing lags | heavy work in `input` handler, or re-rendering on each key | handler duration in the Interactions track |
| Scroll stutters | non-passive touch/wheel listener plus long tasks | Event listeners panel, passive flag |
| JS animation freezes | long task blocking rAF | gaps in the Frames track |

## How it works internally

The browser measures a task from when the event loop starts running it to when its microtask checkpoint finishes. If the duration exceeds 50 ms, it creates a `PerformanceLongTaskTiming` entry and queues it for any observers. DevTools uses the same instrumentation: in the Performance panel's Main track, a task longer than 50 ms gets a red triangle in its corner and the part beyond 50 ms is hatched red.

## Breaking up long tasks

There are four standard fixes, and the right one depends on the work.

1. **Do less.** Remove work that is not needed now: lazy-load code, avoid re-rendering unchanged components, cache results.
2. **Chunk and yield.** Split the work into pieces under 50 ms and yield to the event loop between them with a **task**, not a microtask, so input can run. `setTimeout(resolve, 0)` works everywhere; `scheduler.yield()` in Chromium resumes your work with higher priority ([[b3-scheduler-posttask]]).
3. **Defer.** Run non-urgent work later, for example in `requestIdleCallback` ([[b3-idle-callback]]).
4. **Move it off the main thread.** Parsing, compression and number crunching can run in a Web Worker ([[b3-worker-heavy-computation]]). A worker cannot touch the DOM, so only pure computation moves.

A common chunking helper yields every ~50 ms rather than after a fixed number of items, so it adapts to slow devices:

```js title="yield-by-deadline.js"
function yieldToMain() {
  return new Promise((resolve) => setTimeout(resolve, 0));
}

async function processAll(items, handle) {
  let deadline = performance.now() + 50;
  let yields = 0;
  for (const item of items) {
    handle(item);
    if (performance.now() >= deadline) {
      await yieldToMain(); // let input and rendering run
      yields++;
      deadline = performance.now() + 50;
    }
  }
  return yields;
}

const items = Array.from({ length: 2_000_000 }, (_, i) => i);
let sum = 0;
processAll(items, (n) => { sum += Math.sqrt(n); }).then((yields) => {
  console.log(`processed ${items.length} items`);
  console.log(`yields: ${yields} (depends on how fast this machine is)`);
});
```

```output
processed 2000000 items
yields: 1 (depends on how fast this machine is)
```

The yield count is machine-dependent. On a fast laptop two million square roots can finish inside one 50 ms window, so the helper yields once or not at all; on a slow phone it yields many times. That adaptive behaviour is the point: the code bounds the length of each task rather than the number of items. Checking the clock costs a little, so for very cheap items, check every few hundred items instead of every item.

## Common mistakes

- **Yielding with `await Promise.resolve()`.** It continues in the same task, so the long task is not broken up.
- **Assuming the Long Task API tells you which function was slow.** It only attributes to frames. Use DevTools or Long Animation Frames for scripts.
- **Optimising average task time.** Users notice the worst task, not the average. Look at the longest tasks and at the 75th-percentile INP.
- **Measuring only on a fast laptop.** A 30 ms task on a developer machine can be 150 ms on a mid-range phone. Use CPU throttling in DevTools.

## Interview perspective

Interviewers often ask "what is a long task and how would you find one in production?" A good answer gives the 50 ms definition and its reason (100 ms perceived response), mentions `PerformanceObserver` with `"longtask"`, admits its attribution limit, and names Long Animation Frames as the newer alternative. A follow-up is "the page freezes on a button click, how do you fix it?": profile, find the long task, then choose between doing less, chunking with task-based yields, deferring, or a worker, and explain why `await` alone does not help.

```quiz
Q: Tasks of 40 ms, 90 ms and 160 ms run during page load. What is their Total Blocking Time?
- [ ] 290 ms
- [x] 150 ms
- [ ] 250 ms
> Only the part above 50 ms counts: 0 + 40 + 110 = 150 ms. 290 ms is the total duration, which overstates blocking because input can be handled within any task's first 50 ms of budget.
```

```quiz
Q: What can a `PerformanceLongTaskTiming` entry tell you about a long task?
- [ ] The function name and line number that ran
- [x] Its start time, duration and which frame or container it came from
- [ ] How much memory it allocated
> The Long Task API attributes work to browsing contexts (window, iframe) only. Script-level detail comes from DevTools or the Long Animation Frames API in Chromium.
```

```quiz
Q: A CSS `transform` spinner keeps rotating, but typing into a text box shows nothing. What is the most likely explanation?
- [x] The main thread is blocked; the spinner runs on the compositor thread
- [ ] The GPU is overloaded
- [ ] The input has `pointer-events: none`
> Compositor-driven animations do not need the main thread, so they continue during a long task. Showing typed characters needs input handling and a new frame from the main thread, which must wait.
```

## Practice

1. Add the long-task observer to a page with a button that runs a 300 ms loop. Click it and read the entry's fields.
2. Rewrite that loop with the deadline-based helper and confirm in DevTools that no task exceeds 50 ms.
3. Given a trace with tasks of 20, 55, 300 and 75 ms, compute TBT by hand.

## Quick revision {#quick-revision}

- Long task: main-thread task over 50 ms (from task start to end of its microtasks).
- Why 50 ms: leaves room within a 100 ms perceived-instant response.
- TBT: sum of (duration minus 50) for long tasks between FCP and interactive; lab metric.
- `PerformanceObserver` + `type: 'longtask'` gives `PerformanceLongTaskTiming`: `startTime`, `duration`, `name`, `attribution` (frame-level only). Chromium only.
- Long Animation Frames (`long-animation-frame`, Chromium 123+): frame-level with script attribution.
- Symptoms: late clicks, laggy typing, frozen JS animations, scroll jank with non-passive listeners, late timers, poor INP.
- Fixes: do less, chunk with task yields, defer to idle, move to a worker.

## Key takeaways {#key-takeaways}

- Any main-thread task over 50 ms is a long task, and it blocks input and rendering for its whole length.
- TBT sums only the excess over 50 ms, matching how users experience blocking.
- The Long Task API tells you when and in which frame, not which function.
- Symptoms such as late clicks and frozen animations point back to the main thread.
- Break work up with task-based yields; microtask-based `await` does not help.
