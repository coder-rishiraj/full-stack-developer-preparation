---
summary: The Chrome DevTools Performance panel records everything the browser did while a page loaded or responded to input, and shows it as tracks of network activity, frames and main-thread work. You will learn how to record a trustworthy profile, read a flame chart, analyse main-thread tasks, and turn what you see into a specific fix.
difficulty: intermediate
minutes: 50
objectives:
  - Record a Performance profile with realistic CPU and network throttling and explain why throttling matters
  - Read a flame chart, distinguishing total time from self time and callers from callees
  - Classify main-thread work into scripting, rendering, painting and idle, and identify long tasks
  - Use the Bottom-Up, Call Tree and Event Log views to find the most expensive functions
  - Diagnose forced synchronous layout, slow event handlers and late-loading resources from a trace
---

## Introduction

Field data tells you that INP on the product page is 420 ms. It does not tell you *why*. To find out, you need to watch the browser work: which function ran, how long it took, what it caused (style recalculation, layout, paint), and what else was happening on the network at the time. The **Performance panel** in Chrome DevTools does exactly that. It records a **trace** — a timeline of everything the renderer process did — and draws it as a set of tracks you can zoom, select and query.

Learning to read a trace is the core diagnostic skill of frontend performance work. This lesson uses Chrome's panel because it is the most complete; Firefox's Profiler and Safari's Timelines show the same ideas with different layouts. The UI described here matches recent Chrome versions; button names move between releases, but the concepts are stable. These traces cannot be recorded on this page, so the descriptions below come from the Chrome DevTools documentation and were not run here.

## Before you start

- **The event loop** — the main thread runs tasks, then renders. See [[b3-browser-event-loop]] and [[b3-event-loop-rendering-sync]].
- **The rendering pipeline** — style, layout, paint and composite. See [[b3-reflow-repaint]] and [[b3-compositing]].
- **Long tasks** — tasks over 50 ms. See [[b3-long-tasks-browser]].
- **What to measure** — the metrics from [[b3-core-web-vitals]].

## The intuition

A trace is like a security-camera recording of a kitchen with several cooks, played back at variable speed. Each cook has a lane (the main thread, the compositor, the raster threads, the network). In each lane you see what they worked on and for how long. When an order (a click) took too long, you scrub to that moment and see that the head cook was busy with a forty-plate order (a long task) and, inside it, spent most of the time re-measuring the table layout over and over (forced layouts).

## Recording a useful profile

A trace is only useful if it resembles what users experience. Two settings matter most:

- **CPU throttling** — DevTools can slow the CPU by 4x or 6x (and recent versions suggest a calibrated value for your machine). Developer laptops are often several times faster than the phones in your field data.
- **Network throttling** — presets such as "Fast 4G" and "Slow 4G" add latency and limit bandwidth.

Then choose the kind of recording:

| You want to investigate | Do this |
|---|---|
| Page load (LCP, FCP, blocking resources) | "Record and reload" — DevTools reloads the page and stops after it settles |
| An interaction (INP, jank) | Click Record, perform the interaction, click Stop |
| An animation or scroll | Record while scrolling or while the animation runs |

Record in an **Incognito window** or a clean profile, because browser extensions inject scripts that appear in the trace. Keep recordings short — a few seconds — so the trace is easy to navigate. Recent Chrome versions also open the Performance panel with a **live metrics** view that shows LCP, CLS and INP for your local interactions as you use the page, which is a quick way to find the interaction worth recording.

## The tracks

After recording, the panel shows, from top to bottom:

- **Overview** — a mini-timeline with CPU usage (coloured by category), frames-per-second hints and network activity. Drag across it to zoom into a range.
- **Network** — every request as a bar, so you can see which ones overlapped rendering and which arrived late.
- **Frames** — each produced frame; dropped or partially presented frames are marked.
- **Timings** — markers for FCP, LCP, DOMContentLoaded and load, plus your own `performance.mark()`/`measure()` entries (see [[b3-performance-api]]).
- **Interactions** — each recorded click, tap or key press with its duration; long ones are highlighted.
- **Layout shifts** — each shift, which you can select to see which elements moved.
- **Main** — the main-thread flame chart, the track you will spend the most time in.
- **Other threads** — compositor, raster, GPU and any workers.

Below the tracks, the **Summary**, **Bottom-Up**, **Call Tree** and **Event Log** tabs describe whatever range or event is selected.

## Flame Chart Reading {#b3-flame-chart}

A **flame chart** is a picture of call stacks over time. The horizontal axis is **time**; the vertical axis is **call depth**. Each bar is one call (a task, an event dispatch, a function, a browser operation such as Layout), its **width is how long it lasted**, and the bars underneath it are what it called. In Chrome the chart grows *downwards*: the top bar of each column is the task, and the deepest bar is the innermost function.

### Reading one column

Imagine this stack at the moment a click is handled:

```text
Task                                   ██████████████████████████  180 ms
  Event: click                         ██████████████████████████
    onFilterClick                      ██████████████████████████
      applyFilters                     ███████████████████
        Array.filter                   ████
        renderRows                     ██████████████
          Recalculate Style / Layout       ████  ████  ████
      sendAnalytics                                       ██████
```

The `Task` bar covers the whole 180 ms, so this is a long task, and Chrome marks it with a red triangle and red hatching on the part beyond 50 ms. Under it, the browser dispatched a `click` event to your handler `onFilterClick`. Most of the handler's width belongs to `applyFilters`, and most of that belongs to `renderRows`. Inside `renderRows`, several narrow purple Layout bars appear *in the middle of JavaScript* — a sign of forced synchronous layout, explained in the next section. Finally `sendAnalytics` takes a visible slice even though the user does not need it before seeing the result.

### Total time and self time

Two numbers describe every function:

- **Total time** — the width of its bar: its own work plus everything it called.
- **Self time** — the part of that width not covered by any child bar: work done in the function's own code.

A function with a large total time but small self time is a **dispatcher**: the cost is in what it calls, so look lower. A function with large self time is where the CPU actually burned — a tight loop, a big regular expression, a JSON parse. In the sketch, `onFilterClick` has almost no self time; `Array.filter` and the Layout bars have most of it.

### The tabs below the chart

| Tab | Organises time by | Use it to |
|---|---|---|
| Summary | category (Scripting, Rendering, Painting, …) | see what kind of work dominated a selection |
| Bottom-Up | functions sorted by **self time**, expandable to show callers | find the hottest functions, then who called them |
| Call Tree | root activities, expanding to callees (top-down) | see which entry point (an event, a timer) caused the cost |
| Event Log | chronological list of events | find the exact order of what happened |

A good habit is to select a long task, open **Bottom-Up**, sort by self time, and expand the top entry to see its callers. That answers "what was expensive, and which of my code triggered it?" in two clicks.

### Making function names readable

Production code is minified, so bars read `a`, `t` or `Xe`. If your build publishes **source maps**, DevTools maps those back to original names and files. Without them, use a production build with source maps locally, or a development build — but remember development builds of frameworks (React includes extra checks) are slower and can mislead.

### Colours and markers

Bars are coloured by category: **yellow for scripting** (JavaScript), **purple for rendering** (style recalculation and layout), **green for painting** (paint, raster, composite), and grey for other browser work. Function bars in JavaScript get colours by script so you can tell your code from third parties. Red triangles mark long tasks and warnings; clicking a flagged event shows the warning text in the Summary tab.

> [!TIP] Flame chart versus flame graph
> A *flame graph* (as in many CPU profilers) merges identical stacks and sorts them alphabetically, so its x-axis is not time. A *flame chart* keeps time order. DevTools' main track is a flame chart, so you can see *when* something happened, which matters for input and frames.

## Main-Thread Analysis {#b3-main-thread-analysis}

**Main-thread analysis** means reading the Main track to understand what kept the main thread busy and how that affected loading, responsiveness and frames. The main thread runs JavaScript, parses HTML, recalculates styles, performs layout and records paint, one task at a time, so any time it is busy is time it cannot respond to the user.

### Classify the work

Start with the Summary tab for a whole range (for example, the first five seconds of a page load, or an interaction). It breaks time into categories:

| Category | Colour | Includes | Large means |
|---|---|---|---|
| Scripting | yellow | parse/compile, function calls, GC, timers, event handlers | too much JavaScript or slow handlers |
| Rendering | purple | Recalculate Style, Layout, Update Layer Tree | big DOM, complex selectors, layout thrashing |
| Painting | green | Paint, Composite Layers, raster | large or many paint areas, expensive effects |
| System / other | grey | browser internals | usually not actionable |
| Idle | white | nothing to do | good during interactions |

A page-load range dominated by Scripting points to bundle size and startup work (parsing, compiling, framework hydration). An interaction dominated by Rendering points to the size of the DOM change or to forced layouts.

### Find the long tasks

Next, scan the Main track for **long tasks** (red-flagged, over 50 ms). For each one ask three questions:

1. **When did it run?** During load it delays FCP and LCP render, and adds Total Blocking Time. During an interaction it is input delay or processing time for INP.
2. **What started it?** The top of the stack: `Evaluate Script` (a script running for the first time), `Event: click`, `Timer Fired`, `Animation Frame Fired`, `Function Call` from a promise or message.
3. **Where is the self time?** Use Bottom-Up for that task.

### Recognise common patterns

**Forced synchronous layout (layout thrashing).** Normally the browser performs layout once, after your JavaScript finishes. If your code *changes* styles and then *reads* geometry (`offsetHeight`, `getBoundingClientRect()`), the browser must lay out immediately to answer, and if you do this in a loop it lays out repeatedly. In the trace you see many small purple Layout bars inside a yellow JavaScript bar, and DevTools attaches a warning: "Forced reflow is a likely performance bottleneck", with a link to the line that read the geometry. The fix is to batch reads before writes (see [[b3-layout-thrashing]]).

```js title="thrash.js (browser only, not run here)"
// Each iteration writes a style, then reads layout: N forced layouts.
for (const row of rows) {
  row.style.width = container.offsetWidth / 2 + 'px';
}

// Read once, then write: one layout after the script finishes.
const half = container.offsetWidth / 2;
for (const row of rows) row.style.width = half + 'px';
```

**Big Evaluate Script during load.** A single wide `Evaluate Script` or `Compile Code` block in the first seconds means a large bundle executes up front. Code splitting and deferring non-critical scripts are the fixes ([[b3-loading-performance]]).

**Long Recalculate Style.** A wide style recalculation with a large "elements affected" count in Summary means a change invalidated styles across a big DOM — toggling a class on `<body>` that many selectors depend on, for example.

**Hydration.** In server-rendered React apps, a long task shortly after FCP that runs framework code is hydration attaching event handlers; clicks during it wait (poor input delay).

**Third parties.** Group the Bottom-Up view by domain or by product to see how much time analytics, adverts and widgets take. Recent Chrome versions can also dim third-party activity in the trace.

**Garbage collection.** Frequent "Minor GC" or "Major GC" bars inside scripting mean the code allocates many short-lived objects, for example creating arrays inside a scroll handler.

### Connect to the network and frames

Main-thread analysis is not only about CPU. Look up at the Network track while looking at the Main track: if the main thread is **idle** while the page waits, the bottleneck is the network (a late or slow request), not JavaScript. If frames are dropped during a scroll while the main thread is idle, check the compositor and raster threads for expensive paints.

### From trace to fix

Turn every finding into a concrete statement: "`renderRows` forces layout 120 times per click because it reads `offsetHeight` after setting styles; batching reads will remove about 90 ms of the 180 ms task." Then change one thing, record again with the same throttling, and compare. DevTools lets you load two traces (or save and reload them) to compare before and after.

## Worked example: diagnosing a slow filter click

1. Field data: INP p75 is 380 ms on the catalogue page; attribution says the slowest interaction targets `#filter-panel input`.
2. Lab: open the page with 4x CPU throttling, start recording, tick a filter checkbox, stop.
3. The Interactions track shows a 360 ms interaction. Its breakdown: 15 ms input delay, 290 ms processing, 55 ms presentation delay.
4. In Main, the click task is 300 ms. Bottom-Up shows `Layout` with 160 ms self time across 140 calls and `renderRows` as the top caller; the forced-reflow warning points to a line reading `offsetHeight`.
5. Fix: read sizes once, write all styles afterwards, and render only visible rows with a virtual list. Re-record: the interaction is now 120 ms.

## In real systems

Engineers keep traces as evidence in performance bug reports, because a trace shows the cause unambiguously. Teams automate the same measurements with Lighthouse and tools that drive Chrome via the DevTools Protocol (Puppeteer, Playwright) to record traces in CI and fail builds that regress. The Performance panel can also import traces recorded elsewhere, including ones exported from those tools.

## Trade-offs and alternatives

A lab trace is one run on one machine, so run several times and look for consistent patterns, not exact numbers. Profiling has overhead, especially with "Enable advanced paint instrumentation", which slows painting — turn it on only when investigating paint. Lighthouse summarises a load with scores and suggestions; it is a good starting point but explains less than a trace. The Memory panel, not the Performance panel, is the tool for leaks.

## Common mistakes

- **Profiling without throttling**, then concluding there is no problem.
- **Reading a development build's trace** as if it were production.
- **Confusing total time with self time**, and optimising a function that only dispatches to others.
- **Ignoring idle gaps**; if the main thread is idle while waiting, the fix is on the network side.
- **Profiling with extensions enabled**, which add their own scripts and tasks.

## Interview perspective

A typical prompt: "A button feels slow. Walk me through debugging it." Describe recording with throttling, finding the interaction, splitting it into input delay, processing and presentation, selecting the long task, using Bottom-Up for self time, recognising forced reflow or heavy rendering, fixing one cause and re-recording. Interviewers also ask how to read a flame chart: x is time, y is stack depth, width is duration, self time is what children do not cover.

```quiz
Q: In the flame chart, `handleClick` has a total time of 200 ms and a self time of 2 ms. What does that tell you?
- [ ] `handleClick` itself is the bottleneck
- [x] Almost all the cost is in functions `handleClick` calls, so look at its children
- [ ] The measurement is wrong because self time cannot be so small
> Total time includes callees; self time is the function's own code. A small self time means it mainly dispatches work, so optimising its own lines will not help.
```

```quiz
Q: A trace shows many short purple Layout bars inside one yellow JavaScript bar, with a "Forced reflow" warning. What is the most likely cause?
- [ ] Too many network requests
- [ ] A CSS animation on `transform`
- [x] Code that alternates style writes and geometry reads, forcing layout repeatedly
> Layout normally runs once after JavaScript. Layout inside JavaScript means the script asked for geometry after invalidating it; doing that in a loop causes repeated layouts. Transform animations run on the compositor and do not trigger layout.
```

## Practice

1. Record a page load of a news site with 4x throttling. Find the LCP marker in the Timings track and identify what the main thread was doing just before it.
2. Write a small page that adds 1,000 list items, reading `offsetHeight` after each insertion. Record it, find the forced-reflow warning, fix it, and compare traces.
3. In a trace of your own app, use Bottom-Up grouped by domain to measure how much scripting time third parties use.

## Quick revision {#quick-revision}

- Record with CPU (4x/6x) and network throttling, in a clean profile; "Record and reload" for loads, manual record for interactions.
- Tracks: Network, Frames, Timings (FCP, LCP, your marks), Interactions, Layout shifts, Main, other threads.
- Flame chart: x = time, y = stack depth (grows down), width = duration; red triangles = long tasks.
- Total time includes children; self time does not. Bottom-Up sorts by self time; Call Tree is top-down; Event Log is chronological.
- Colours: yellow scripting, purple rendering, green painting, grey system.
- Patterns: layout inside JS = forced reflow; big Evaluate Script = big bundle; idle main thread while waiting = network bottleneck.
- Change one thing, re-record with the same settings, compare.

## Key takeaways {#key-takeaways}

- A trace shows what the browser actually did, so it turns a field metric into a cause.
- Realistic throttling is what makes a lab trace represent real users.
- Read flame charts by width and depth, and look for self time to find where CPU was spent.
- Classify main-thread time first, then inspect long tasks: when they ran, what started them, where their self time is.
- Purple inside yellow means forced layout; idle main thread during a wait means the network is the bottleneck.
