---
summary: At 60 frames per second the browser has about 16.67 ms to produce each frame, and your JavaScript shares that time with style, layout, paint and the browser's own work. You will learn where the number comes from, how the budget is spent, what happens when a frame misses it, and how to keep animations and scrolling smooth.
difficulty: intermediate
minutes: 35
objectives:
  - Derive the frame budget for a given refresh rate and explain why it is less than the full interval in practice
  - Break down a frame into JavaScript, style, layout, paint and composite time
  - Explain what a dropped frame is and how users perceive it
  - Plan animation work to fit the budget using `requestAnimationFrame` and compositor-only properties
  - Distinguish the frame budget from the 50 ms long-task budget
---

## Introduction

Smooth motion on a screen is an illusion made of still images shown in quick succession. A typical display refreshes **60 times per second**, so to keep motion smooth the browser should deliver a new image, a **frame**, for each refresh. One second divided by 60 is **16.67 ms**. That interval is the **frame budget**: everything needed to produce the next frame has to fit inside it.

If a frame takes longer, the display shows the previous image again. Users perceive that as a stutter, called **jank**. Scrolling, animations, drag-and-drop and typing feedback all depend on hitting the budget consistently, not just on average.

## Before you start

- [[b3-browser-event-loop]] — rendering is one step of the event loop, and it cannot happen in the middle of a task.
- [[b3-layout]], [[b3-paint]] and [[b3-compositing]] — the stages that share the budget with your code.
- [[b3-raf]] — the API for running code once per frame.

## The intuition

Think of a film projector that must have the next picture ready every 1/60 of a second. A team prepares each picture: one writes the script (JavaScript), one arranges the set (style and layout), one paints (paint), one assembles it in the projector (composite). If the team is late, the projector shows the old picture again, and the audience notices the hiccup. A team that is usually early but sometimes very late is worse than one that is consistently on time.

## Where 16.67 ms comes from

The budget is simply one second divided by the refresh rate:

```js title="budgets.js"
for (const hz of [30, 60, 90, 120, 144]) {
  const frame = 1000 / hz;
  console.log(`${hz} Hz -> ${frame.toFixed(2)} ms per frame`);
}
```

```output
30 Hz -> 33.33 ms per frame
60 Hz -> 16.67 ms per frame
90 Hz -> 11.11 ms per frame
120 Hz -> 8.33 ms per frame
144 Hz -> 6.94 ms per frame
```

High-refresh displays are now common on phones and laptops, so "16 ms" is only the 60 Hz case. On a 120 Hz screen, the budget is about 8.33 ms. `requestAnimationFrame` follows the display's rate in most browsers, which is why animation code must use elapsed time rather than assuming a fixed number of frames per second.

## The budget is smaller than it looks

Your JavaScript does not get all 16.67 ms. In each frame the main thread must also run style recalculation, layout, and paint recording, and the browser has its own housekeeping: input handling, garbage collection, and coordination with the compositor and GPU processes. Google's RAIL guidance suggests aiming for about **10 ms of your own work per frame** at 60 Hz, leaving the rest for the browser. That is a rule of thumb, not a specification value.

A frame's main-thread work typically looks like this:

| Step (main thread) | Example time |
|---|---|
| Input and event handlers | 3 ms |
| `requestAnimationFrame` callbacks | 3 ms |
| Style recalculation | 2 ms |
| Layout | 3 ms |
| Paint recording | 2 ms |
| Spare time before the next refresh | about 3.67 ms |
| Total | 16.67 ms |

The numbers are illustrative; a real trace varies frame by frame.

After paint recording, the frame is handed to the compositor thread, rasterised and presented; that part runs off the main thread in parallel with the next frame's work.

## Dropped frames and what users see

If the main thread's work for a frame takes 25 ms at 60 Hz, the browser cannot present a new frame at the 16.67 ms refresh, so the screen shows the old frame for two refreshes. That is one **dropped frame** (some tools say "missed" or "partially presented"). A single drop during a fast scroll is noticeable; regular drops make motion look uneven.

Consistency matters more than average speed. An animation that alternates between 10 ms and 25 ms frames averages 17.5 ms, but stutters on every other frame. That is why profiling looks at individual frames in the DevTools Performance panel's Frames track, not averages.

A long task ([[b3-long-tasks-browser]]) is a frame-budget failure on a larger scale: a 200 ms task drops about 12 frames at 60 Hz. During that time, only compositor-driven animations can continue.

## Frame budget vs the 50 ms long-task budget

The two budgets answer different questions:

| | Frame budget | Long-task threshold |
|---|---|---|
| Value | 1000 / refresh rate (16.67 ms at 60 Hz) | 50 ms |
| Applies when | something is animating or scrolling | always, for responsiveness |
| Question it answers | Is motion smooth? | Can input be handled within about 100 ms? |
| Metric | dropped frames, frame rate | Long Task API, TBT, INP |

When nothing is moving, the page does not need a frame every 16.67 ms, and work up to 50 ms keeps the page responsive. During an animation or scroll, any main-thread task longer than the frame budget causes visible stutter.

## Staying within the budget

**Do visual work in `requestAnimationFrame`.** rAF callbacks run right before style and layout, so your changes land in the frame being built. Timer-driven animation drifts out of phase with the display and may update twice in one frame or not at all.

```js title="animate.js (browser)"
const box = document.querySelector('.box');
let start;
function step(now) {
  start ??= now;
  const elapsed = now - start;
  // Position depends on time, not frame count, so it is correct at any refresh rate.
  const x = Math.min(elapsed / 1000, 1) * 300;
  box.style.transform = `translateX(${x}px)`;
  if (elapsed < 1000) requestAnimationFrame(step);
}
requestAnimationFrame(step);
```

This browser snippet was not run here. It moves a box 300 px in one second and finishes at the same time on 60 Hz and 120 Hz screens, with twice as many steps on the faster one.

**Animate compositor-friendly properties.** Changing `transform` and `opacity` on an element with its own layer skips layout and paint ([[b3-style-layout-paint-order]]); changing `left` or `width` does not. CSS animations and the Web Animations API on these properties can run entirely on the compositor thread, which keeps them smooth even when the main thread is busy.

**Avoid forced layouts.** Reading geometry after writing styles in the same frame forces an extra layout ([[b3-layout-thrashing]]). Read first, write later, ideally reading at the start of the rAF callback.

**Keep handlers for frequent events cheap.** `scroll`, `pointermove` and `input` can fire every frame. Store the latest value in the handler and do the work in a single rAF callback.

**Move heavy work out of frames.** Anything that cannot fit belongs in a worker, an idle callback or a task scheduled when nothing is animating.

## In real systems

Virtualised lists (only rendering visible rows) exist to keep scroll frames inside budget for lists of thousands of items. Animation libraries such as Framer Motion and GSAP drive frames with rAF and prefer transforms. Games and canvas visualisations measure per-frame time and lower quality when the budget is exceeded. Chrome DevTools' Rendering tab can show a frame-rate meter, and the Performance panel colours frames by whether they were presented on time.

## Common mistakes

- **Assuming 60 Hz.** Animations driven by frame counts run twice as fast on 120 Hz screens. Use elapsed time.
- **Spending the whole 16.67 ms in JavaScript.** Style, layout and paint need time too; aim for about 10 ms or less.
- **Animating layout properties.** `top`, `left`, `width`, `height` trigger layout every frame.
- **Judging smoothness by average FPS.** Look for individual dropped frames.

## Interview perspective

Typical questions: "why 16 ms?" (1000 / 60, and less at higher refresh rates), "what happens if a frame takes 30 ms?" (the previous frame is shown again; frames are dropped), and "how would you make this animation smooth?" (rAF, transforms and opacity, no forced layout, offload work). Linking the frame budget to the event loop, that rendering cannot happen until the current task ends, shows a complete model. See [[b3-interview-debounce-raf]].

```quiz
Q: What is the frame budget on a 120 Hz display?
- [ ] 16.67 ms
- [x] About 8.33 ms
- [ ] 50 ms
> 1000 ms / 120 = 8.33 ms. 16.67 ms is the 60 Hz value, and 50 ms is the long-task threshold, which concerns responsiveness rather than smooth motion.
```

```quiz
Q: An animation's frames alternate between 10 ms and 22 ms at 60 Hz. What does the user see?
- [ ] Smooth motion, because the average is 16 ms
- [x] Regular stutter, because every 22 ms frame misses a refresh
- [ ] Nothing changes, the browser waits for all frames
> Each frame must be ready by its own refresh. A 22 ms frame misses its slot, so the previous image is shown twice; averages hide this.
```

## Practice

1. Animate a box with `left` and then with `transform` while a 30 ms busy loop runs in an interval. Compare the Frames track for both.
2. Rewrite a `pointermove` handler that resizes an element directly so it stores the pointer position and applies it in one rAF callback per frame.
3. Compute the frame budget for a 75 Hz monitor and how many frames a 150 ms task would drop there.

## Quick revision {#quick-revision}

- Frame budget = 1000 / refresh rate: 16.67 ms at 60 Hz, 8.33 ms at 120 Hz.
- JavaScript shares the budget with style, layout, paint and browser work; aim for about 10 ms of your own at 60 Hz.
- Missed budget: the previous frame is shown again (dropped frame, jank).
- Consistency beats averages.
- Frame budget = smoothness; 50 ms long-task threshold = responsiveness.
- Tools: rAF with elapsed time, `transform`/`opacity`, no forced layouts, cheap frequent handlers, workers.

## Key takeaways {#key-takeaways}

- Each frame must be produced within one display refresh interval, about 16.67 ms at 60 Hz.
- Your code gets only part of that time; the rendering pipeline needs the rest.
- One slow frame is visible as stutter, so measure individual frames.
- rAF plus compositor-only properties is the standard recipe for smooth animation.
