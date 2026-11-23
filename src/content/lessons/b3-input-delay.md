---
summary: Input delay is the time between a user's click, tap or key press and the moment your event handler starts running. You will learn where it comes from, how it fits into Interaction to Next Paint, how to measure it with the Event Timing API, and how to reduce it.
difficulty: intermediate
minutes: 40
objectives:
  - Explain the three phases of an interaction's latency and which one is input delay
  - Measure input delay from a `PerformanceEventTiming` entry
  - Diagnose the causes of high input delay, from long tasks to hydration
  - Apply fixes that reduce input delay, processing time and presentation delay
  - Explain how INP is calculated and why it replaced FID
---

## Introduction

A user taps "Add to cart". Nothing happens for a quarter of a second, then the badge updates. Was the add-to-cart code slow? Often not. The code may have taken 10 ms, but it could not *start* until the main thread finished something else. The gap between the tap and the start of your handler is **input delay**, and it is usually caused by work that has nothing to do with the button.

**Responsiveness** is the broader quality of a page reacting quickly to input. Since March 2024, Google measures it in the field with **Interaction to Next Paint (INP)**, one of the three Core Web Vitals. INP looks at the full latency of interactions, and input delay is its first phase. This lesson explains all three phases, but focuses on input delay because it is the one most often caused by code outside the handler you are looking at.

## Before you start

- [[b3-browser-event-loop]] — input is delivered as a task and must wait for the running task.
- [[b3-long-tasks-browser]] — the main cause of input delay.
- [[b3-frame-budget]] — the third phase ends with a frame being presented.
- [[b3-core-web-vitals]] and [[b3-inp]] — the metric family this belongs to.

## The intuition

Calling a support line has three waits: on hold until an agent is free (input delay), the agent working on your problem (processing), and the confirmation email arriving (presentation). A fast agent does not help if you spend minutes on hold. Hiring faster agents does not shorten the hold if the agents are all busy with other callers.

## The three phases of an interaction

When the user interacts, the browser records three intervals:

1. **Input delay**: from the moment the input happened (the operating system's event timestamp) until the first event listener starts.
2. **Processing duration**: the time to run all listeners for all events in the interaction. A tap produces several events, such as `pointerdown`, `pointerup` and `click`; their handlers all count.
3. **Presentation delay**: from the end of the handlers until the browser presents the next frame showing the result, including style, layout, paint and compositing.

```mermaid title="Latency of one interaction"
flowchart LR
  A["User taps"] -->|"input delay"| B["First listener starts"]
  B -->|"processing duration"| C["Last listener ends"]
  C -->|"presentation delay"| D["Next frame on screen"]
```

The **interaction latency** is the sum of all three. **INP** takes the latency of (almost) every click, tap and key-press interaction during the page visit and reports one of the worst: for pages with many interactions, it ignores one highest value per 50 interactions so a single outlier does not dominate. Scroll and hover are not interactions for INP. Thresholds, assessed at the 75th percentile of page visits: **200 ms or less is good**, over **500 ms is poor**.

INP replaced **First Input Delay (FID)**. FID measured only the input delay of the **first** interaction, so a page could score well while every later click was slow, and it ignored processing and presentation entirely.

## Where input delay comes from

Input delay exists because input is a task, and the event loop runs one task at a time ([[b3-browser-event-loop]]). If the user taps 5 ms into a 200 ms task, the tap waits about 195 ms. Common sources:

- **Long tasks during load.** Parsing and executing large JavaScript bundles, framework **hydration** (attaching handlers to server-rendered HTML), and third-party scripts. Users often tap as soon as content is visible, which is exactly when these run.
- **Timers and intervals** that do heavy work, such as polling, carousels or ad refreshes.
- **Previous interactions.** If one click triggers 300 ms of work, the next key press waits behind it. This is why typing in a slow search box feels worse with each character.
- **Rendering work.** A heavy style recalculation or layout for a previous frame occupies the main thread too.

The following simulation (Node, timer standing in for the tap) shows a 120 ms task delaying a handler by about that much:

```js title="input-delay-sim.js"
function busy(ms) {
  const start = performance.now();
  while (performance.now() - start < ms) {}
}
const clickTime = performance.now(); // the user taps now...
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

The number varies slightly per machine; the point is that the handler's own speed is irrelevant to this delay.

## Measuring it with the Event Timing API

The **Event Timing API** exposes per-event timing as `PerformanceEventTiming` entries. Each entry has:

| Field | Meaning |
|---|---|
| `startTime` | when the input occurred |
| `processingStart` | when the browser started dispatching the event to listeners |
| `processingEnd` | when the listeners finished |
| `duration` | from `startTime` to the next frame presented after processing, rounded to 8 ms |
| `interactionId` | non-zero for events that belong to one interaction; events of the same tap share it |

From those, the three phases are simple subtraction:

```js title="phases.js"
// Fields copied from a PerformanceEventTiming entry (values in ms).
const entry = {
  name: 'click',
  startTime: 1000,        // when the OS delivered the input
  processingStart: 1130,  // when the first listener started
  processingEnd: 1190,    // when the last listener finished
  duration: 256,          // until the next frame was presented (8 ms granularity)
};
const inputDelay = entry.processingStart - entry.startTime;
const processing = entry.processingEnd - entry.processingStart;
const presentation = entry.startTime + entry.duration - entry.processingEnd;
console.log({ inputDelay, processing, presentation, total: entry.duration });
```

```output
{ inputDelay: 130, processing: 60, presentation: 66, total: 256 }
```

This interaction is poor (over 200 ms) and the breakdown says why: more than half is input delay, so optimising the click handler would barely help. In a browser you collect real entries with an observer (not run here):

```js title="observe-events.js (browser)"
new PerformanceObserver((list) => {
  for (const e of list.getEntries()) {
    if (!e.interactionId) continue; // not part of a discrete interaction
    const delay = e.processingStart - e.startTime;
    console.log(e.name, `delay ${Math.round(delay)} ms`, `total ${e.duration} ms`);
  }
}).observe({ type: 'event', buffered: true, durationThreshold: 16 });
```

`durationThreshold` lowers the reporting threshold from the default 104 ms to as little as 16 ms. In production, Google's `web-vitals` library computes INP for you and, in its attribution build, reports the phase breakdown and the element that was interacted with.

## Reducing input delay

Because input delay is caused by *other* work, the fixes target that work:

1. **Break up long tasks** so input can slip in between pieces: yield with `scheduler.yield()` or `setTimeout` ([[b3-scheduler-posttask]]).
2. **Reduce JavaScript at load**: code-split, defer non-critical scripts, lazy-hydrate components that are not interactive yet.
3. **Defer non-urgent work** to idle time ([[b3-idle-callback]]) or to `background` priority.
4. **Move computation to a worker** ([[b3-web-workers]]).
5. **Debounce expensive reactions to rapid input**, so key presses do not pile up work ([[b1-debounce]]).

For the other two phases: keep handlers small by doing the visible update first and yielding before the rest (processing), and keep the DOM change cheap, for example by avoiding huge re-renders and layout thrashing (presentation). A common shape for a handler:

```js title="handler.js (browser)"
button.addEventListener('click', async () => {
  button.textContent = 'Saving…';   // the visible feedback, done first
  await yieldToMain();              // let the browser paint it
  await saveDraft();                // the rest can take longer
  updateRelatedWidgets();
});
```

`yieldToMain` is the `scheduler.yield()`-with-fallback helper from [[b3-scheduler-posttask]]. The interaction's next paint now happens right after the label changes, so the measured latency is short even though the whole job is not.

## In real systems

Server-rendered React and Next.js pages often show the worst input delay during hydration: the HTML looks ready, but handlers are not attached and the main thread is busy. React 18's selective hydration prioritises the part of the page the user interacts with. E-commerce teams commonly find that tag managers and third-party scripts dominate input delay. Chrome's User Experience Report (CrUX) and Search Console report INP from real Chrome users, which is how most teams first notice a problem.

## Common mistakes

- **Optimising only the handler.** If input delay is the largest phase, the cause is elsewhere on the main thread.
- **Testing only on fast hardware.** Use CPU throttling or real mid-range devices.
- **Updating the UI after the slow work.** Show feedback first, then yield, then do the work.
- **Thinking FID is still the metric.** INP replaced it as a Core Web Vital in March 2024.

## Interview perspective

Expect "what is INP and how do you improve it?" Name the three phases, the thresholds (200 / 500 ms at p75), and give a fix per phase. A strong follow-up answer explains why input delay often comes from unrelated scripts and how to prove it with the Performance panel's Interactions track or `processingStart - startTime`. See also [[b3-interview-core-web-vitals]].

```quiz
Q: An interaction has input delay 20 ms, processing 300 ms, presentation 30 ms. What is the best first fix?
- [ ] Remove third-party scripts that run at load
- [x] Split the event handler so the visible update happens before a yield
- [ ] Use `will-change` on the button
> Processing dominates, so the handler itself is the problem. Removing load-time scripts targets input delay, which is already small here.
```

```quiz
Q: Why did INP replace FID?
- [ ] FID was too hard to measure
- [x] FID measured only the first interaction's input delay, ignoring later interactions and processing and presentation time
- [ ] INP only measures scrolling
> A page could have a fast first input but slow handlers or slow later interactions. INP covers all interactions and all three phases.
```

## Practice

1. Add the event observer to a page with a slow handler and a slow interval timer. Identify which interactions are dominated by input delay.
2. Install the `web-vitals` attribution build on a test page and log the INP breakdown.
3. Rewrite a search box that filters 10,000 items on every key press so INP stays under 200 ms.

## Quick revision {#quick-revision}

- Interaction latency = input delay + processing duration + presentation delay.
- Input delay = `processingStart - startTime`; caused by whatever was already on the main thread.
- INP: near-worst interaction latency of the visit; good ≤ 200 ms, poor > 500 ms, at p75. Replaced FID in March 2024.
- Event Timing API: `PerformanceObserver` with `type: 'event'`, `interactionId`, `durationThreshold` (min 16).
- Causes: load-time JS, hydration, third-party scripts, timers, previous interactions.
- Fixes: break up long tasks, less JS at load, defer to idle/background, workers, feedback first then yield.

## Key takeaways {#key-takeaways}

- Input delay is waiting time before your handler runs, and it is usually caused by other code.
- INP measures full interaction latency in three phases; fix the largest phase first.
- `processingStart - startTime` tells you the input delay of any measured event.
- Keep every task short so input never waits long, and paint feedback before slow work.
