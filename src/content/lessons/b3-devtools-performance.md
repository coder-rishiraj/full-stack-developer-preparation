---
summary: The Performance panel records a timeline of everything the browser did — scripting, style, layout, paint, network and frames — so you can see why a page loads slowly or an interaction feels sluggish. You will learn to record a reliable profile, read the flame chart, and use the panel's insights and live metrics to go from symptom to cause.
difficulty: intermediate
minutes: 50
objectives:
  - Record a load or interaction profile under realistic CPU and network conditions
  - Read the main-thread flame chart to find long tasks and the functions inside them
  - Use the Summary, Bottom-Up, Call Tree and Event Log views to attribute time
  - Interpret live Core Web Vitals and the Insights sidebar to locate LCP, INP and CLS problems
  - Recognise forced synchronous layout and other common patterns in a trace
---

## Introduction

"The page feels slow" is not something you can fix. "A 380 ms click handler recalculates layout 120 times because it reads `offsetHeight` inside a loop" is. The **Performance panel** gets you from the first statement to the second. It records a **trace** — a detailed timeline of what every thread in the page's renderer did, millisecond by millisecond — and lays it out so you can see where time went.

The Network panel tells you when bytes arrived. The Performance panel tells you what the browser *did* with them: parsing HTML, running JavaScript, recalculating styles, computing layout, painting and compositing frames. Most user-visible slowness after the first bytes arrive is main-thread work, and this is the only place you see it in full.

## Before you start

- **The browser event loop and tasks** — a long task blocks input. See [[b3-browser-event-loop]] and [[b3-long-tasks-browser]].
- **The rendering steps** — style, layout, paint, composite. See [[b3-render-steps]] and [[b3-style-layout-paint-order]].
- **Core Web Vitals** — LCP, INP, CLS. See [[b3-core-web-vitals]].
- **The Network panel** — waterfalls appear inside traces too. See [[b3-devtools-network]].

## The intuition

Imagine a single cook (the main thread) in a restaurant kitchen. Orders (tasks) arrive: run this script, handle this click, render the next frame. The cook does one at a time. If a task takes ten minutes, customers who press the bell (users clicking) wait. A performance recording is a time-lapse video of the kitchen with a label on every action: you can see the cook stuck chopping onions (a long JavaScript task) while the bell rang three times. The flame chart is that video drawn as stacked bars: what the cook was doing, and inside it, what sub-step.

## Recording & Profiling {#b3-devtools-record-profile}

**Recording** in the Performance panel means capturing a trace while you load the page or perform an interaction; **profiling** means reading that trace to attribute time to specific work. A good recording is short, focused on one scenario, and captured under conditions close to what real users have.

### Two ways to record

- **Record and reload** (the circular-arrow button, or `Ctrl+Shift+E` / `Cmd+Shift+E`) reloads the page and stops automatically shortly after it has loaded. Use it for load performance.
- **Record** (the circle, `Ctrl+E` / `Cmd+E`) starts capturing; you interact with the page — click, type, scroll — then press Stop. Use it for interaction and runtime performance. Keep it short: a few seconds around the action.

### Capture settings

The gear icon opens capture settings. The important ones:

- **CPU throttling** — slows the main thread by a factor (4×, 6×, 20×). A developer laptop is often several times faster than a mid-range phone, so an un-throttled 50 ms task may be 300 ms for users. Recent versions can calibrate presets to approximate low-tier and mid-tier mobile devices.
- **Network throttling** — the same presets as the Network panel ([[b3-network-throttling]]).
- **Screenshots** — captures filmstrip frames so you can see what the user saw at each moment.
- **Memory** — adds a JS heap, document, node and listener counter graph, useful for spotting leaks.
- **Disable JavaScript samples** — reduces overhead but removes function-level detail; usually leave it off.
- **Enable advanced paint instrumentation** — records detailed paint data, with significant overhead; turn it on only when investigating paint.

Record in an **Incognito/Guest window** so extensions do not add work to the trace, and close other heavy tabs.

### The layout of a trace

After recording you see, top to bottom:

1. The **timeline overview**: CPU usage chart (colour-coded by category), network activity and screenshots. Drag to select a range; everything below zooms to it.
2. **Tracks** for each thread or data type: **Network**, **Frames**, **Timings** (marks like FCP and LCP), **Interactions**, **Layout shifts**, **Main** (the main thread), **Compositor**, **Raster**, **GPU** and worker threads.
3. The **bottom panel** with Summary, Bottom-Up, Call Tree and Event Log tabs for the current selection.

Navigate with `W`/`S` to zoom and `A`/`D` to pan, or scroll with the mouse (the panel lets you switch between "classic" and "modern" navigation in its settings).

### Reading the Main track

The **Main** track is a **flame chart**: time runs left to right, and the call stack grows downward. The top bar of a stack is a **task** (for example "Task" with a child "Event: click", "Evaluate Script" or "Function Call"). Below it are the JavaScript functions it called, then the functions they called. Width is duration. Colours: yellow for scripting, purple for rendering (Recalculate Style, Layout), green for painting, blue for HTML parsing, grey for system/other.

A task longer than **50 ms** is a **long task**, marked with a red triangle in its corner and red striping for the portion beyond 50 ms. Long tasks block input, so they are the first thing to look for.

Clicking any bar fills the Summary tab with its total time, self time, and a link to the source line. **Self time** is time spent in that function itself; **total time** includes everything it called. A function with large total time but small self time is a pass-through; the culprit is deeper.

### The analysis tabs

- **Summary** — a breakdown by category (Scripting, Rendering, Painting, System, Idle) for the selection.
- **Bottom-Up** — activities sorted by **self time**, aggregated across the whole selection. Answers "which functions themselves cost the most?". Group by URL or domain to see which third-party script is expensive.
- **Call Tree** — activities from the root down, with total time. Answers "which top-level work (event, script evaluation) led to the cost?".
- **Event Log** — every event in chronological order, filterable by duration.

### Forced synchronous layout

One pattern deserves special attention. If JavaScript writes a style and then reads a layout property (`offsetHeight`, `getBoundingClientRect()`), the browser must run layout immediately to answer. Doing that in a loop is **layout thrashing** ([[b3-layout-thrashing]]):

```js title="thrash.js (browser, not run here)"
for (const el of items) {
  el.style.height = `${el.offsetHeight + 10}px`; // read, then write, every iteration
}
```

In a trace this appears as a script bar with many small purple **Layout** bars underneath, each marked with a red triangle and a warning: *Forced reflow is a likely performance bottleneck*. Clicking one shows the line that triggered it. The fix is to batch all reads, then all writes:

```js title="batched.js (browser, not run here)"
const heights = items.map((el) => el.offsetHeight);           // all reads
items.forEach((el, i) => { el.style.height = `${heights[i] + 10}px`; }); // all writes
```

### Annotating and sharing

Traces can be saved (download icon) as a JSON file and loaded later or by a teammate. Recent Chrome versions let you add **annotations** — labels, links between two events, and highlighted time ranges — that are saved with the trace. You can also add your own markers from code with the User Timing API; they appear in the **Timings** track:

```js title="marks.js"
performance.mark('filter:start');
const data = Array.from({ length: 200_000 }, (_, i) => i).filter((n) => n % 7 === 0);
performance.mark('filter:end');
const m = performance.measure('filter', 'filter:start', 'filter:end');
console.log(m.name, data.length, typeof m.duration);
```

```output
filter 28572 number
```

The duration depends on the machine, so it is not printed; in the trace the `filter` measure appears as a labelled bar exactly spanning the work. Recent Chrome versions also support the **extensibility API**, which lets libraries add custom tracks to traces through `performance.measure` with a `detail.devtools` object.

## Performance Insights {#b3-devtools-performance-insights}

**Performance insights** are the Performance panel's automated analysis: live Core Web Vitals for the page you are on, and an **Insights** sidebar that reads a recorded trace and points at specific problems — the LCP element and its phases, the slowest interaction and why, the causes of layout shifts, render-blocking requests. They turn a dense trace into a short list of findings with links back to the exact events.

Chrome previously had a separate experimental **Performance insights** panel. Its features were folded into the main Performance panel starting around Chrome 129–131, and the separate panel was later removed. If you read older tutorials that mention it, the equivalent features now live in the Performance panel.

### Live metrics

Opening the Performance panel without recording shows a **live metrics** view: **LCP**, **CLS** and **INP** measured locally as you use the page, updated in real time. Each shows the element or interaction responsible: the LCP element (hover to highlight it), the layout shifts that contributed to CLS, and a log of interactions with their latency. If you connect it to the **Chrome User Experience Report (CrUX)** in its settings, it shows field data from real Chrome users beside your local numbers, so you can see whether your local experience matches real users'. It also suggests matching CPU and network throttling to what typical users have.

Live metrics are the quickest way to answer "is INP bad on this page, and which interaction causes it?" before recording anything: interact, find the slow interaction in the log, then record that interaction.

### The Insights sidebar

After a recording, the left sidebar lists **insights** for the trace (or for a selected navigation when it contains several). Each insight expands into an explanation and highlights the relevant events in the timeline. Commonly shown insights include:

| Insight | What it reports |
|---|---|
| **LCP by phase** | LCP split into time to first byte, resource load delay, resource load duration and element render delay |
| **LCP request discovery** | Whether the LCP image was discoverable in HTML, lazy-loaded, and had `fetchpriority="high"` |
| **INP by phase** | The slowest interaction split into input delay, processing duration and presentation delay |
| **Layout shift culprits** | Shifts grouped into clusters, with likely causes: unsized images, injected content, web fonts |
| **Render-blocking requests** | CSS and scripts that delayed first render |
| **Document request latency** | Redirects, slow server response, missing compression on the HTML |
| **Forced reflow** | Functions that triggered synchronous layout |
| **Third parties** | Main-thread time and transfer size per third-party entity |
| **Font display**, **Image delivery**, **Cache** and others | Specific resource-level savings |

The exact list changes between Chrome versions; the reasoning behind each is stable.

### Reading LCP by phase

LCP is the time until the largest image or text block is painted ([[b3-lcp]]). Splitting it into phases tells you which team owns the fix:

1. **Time to first byte** — server and network. Fix with caching, CDNs, fewer redirects.
2. **Resource load delay** — the gap between first byte and when the LCP resource *starts* loading. Large values mean late discovery: the image is injected by JavaScript, lazy-loaded, or a CSS background. This connects directly to the initiator chain ([[b3-network-initiator]]).
3. **Resource load duration** — the download itself. Fix with smaller images, modern formats, a CDN.
4. **Element render delay** — the image has arrived but is not painted, because rendering is blocked by CSS, a long task or client-side rendering.

For a text LCP element, there is no resource; the time is TTFB plus render delay, often driven by web fonts and render-blocking CSS.

### Reading INP by phase

INP reports one of the slowest interactions on the page ([[b3-inp]]). Each interaction splits into:

- **Input delay** — the event waited because the main thread was busy with another task. Fix by breaking up other long tasks.
- **Processing duration** — your event handlers running. Fix by doing less, deferring non-urgent work (for example with `setTimeout` or `scheduler.yield()` where supported), or moving work to a worker.
- **Presentation delay** — from the end of handlers to the next frame being painted: style, layout and paint caused by the update, which grows with DOM size.

The insight links to the interaction in the **Interactions** track, where the bar's whiskers show the three phases, and from there to the handlers in the Main track.

### From insight to fix: a worked example

A product listing has local INP of 420 ms on the "Sort by price" button with 4× CPU throttling. The INP insight shows input delay 10 ms, processing 360 ms, presentation delay 50 ms. Processing dominates, so the handler is the problem. Clicking through to the Main track shows the click task: `sortProducts` takes 40 ms, but the framework's re-render of 2,000 product cards takes 300 ms. The fixes, in order of impact: virtualise the list so only visible cards render, and yield to the browser so the button can show a pressed state immediately. A second recording confirms processing drops to 70 ms. The insight did not fix anything; it told you which of three very different problems you had.

### Insights versus Lighthouse

Lighthouse ([[b3-devtools-lighthouse]]) runs a scripted page load and produces a score and audits; it cannot measure INP because it does not interact with the page (its "timespan" mode can, with your manual interactions). Performance insights work on *your* recording, including interactions, and link findings to the trace. Use Lighthouse for a broad checklist and regression tracking, and the Performance panel to diagnose a specific slow experience.

## How it works internally

A recording enables Chrome's tracing system, which collects timestamped events from many instrumentation points in the renderer, the V8 JavaScript engine, the compositor and the GPU process. JavaScript function detail comes from V8's **sampling profiler**, which records the current call stack roughly every 0.1–1 ms rather than timing every function. Consequences: very short functions may be missing from the flame chart, and timings of individual small functions are estimates. Instrumentation and sampling add overhead, so traces are a little slower than reality, more so with advanced paint instrumentation. Over the protocol this is the `Tracing` domain; the trace format is the same JSON that Puppeteer's `page.tracing` and Lighthouse produce, which is why those files open in the panel.

## In real systems

Teams use traces in performance budgets and bug reports, attaching a saved trace with annotations to the ticket. Framework authors add User Timing marks so app developers see framework phases (React's profiler builds add `performance.measure` tracks in recent versions). RUM tools report the slowest interactions in the field; engineers reproduce those interactions locally under CPU throttling and record them. Third-party scripts are audited by grouping Bottom-Up by domain.

## Trade-offs and limits

The panel measures one run on one machine, so results vary; record several times and compare. CPU throttling scales main-thread speed but does not reproduce a phone's thermal throttling, memory pressure or GPU. Live metrics are local, so a page can look fine for you and poor in CrUX. And profiling overhead can distort very small timings; trust patterns (a 300 ms task) more than precise milliseconds.

## Common mistakes

- **Recording too long.** A 30-second recording is hard to read; capture one scenario in a few seconds.
- **No CPU throttling.** Desktop speed hides the long tasks your users experience.
- **Recording with extensions enabled.** Extension scripts appear in the trace and add work.
- **Confusing total time with self time.** Optimise the function with large self time, found via Bottom-Up.
- **Optimising before reading the phase breakdown.** A slow LCP caused by TTFB will not improve by shrinking JavaScript.
- **Relying on old "Performance insights panel" tutorials.** Those features now live in the Performance panel.

## Interview perspective

**"How would you investigate a sluggish button?"** Check live metrics to confirm the interaction's INP; record it with CPU throttling; split it into input delay, processing and presentation; inspect the Main track for long tasks and forced reflows; use Bottom-Up for expensive functions; fix and re-record to confirm.

**"What is a long task and why does it matter?"** A main-thread task over 50 ms; while it runs, input cannot be handled and frames cannot be produced, so it directly worsens INP and perceived smoothness.

**"What causes element render delay in LCP?"** The resource has loaded but painting is blocked: render-blocking CSS or scripts, long main-thread tasks, or client-side rendering that has not yet inserted the element.

```quiz
Q: In a flame chart, a function has total time 400 ms but self time 2 ms. What does that tell you?
- [ ] The function itself is the bottleneck
- [x] Almost all the time is spent in functions it calls; look deeper in the stack
- [ ] The measurement is wrong because self time must exceed total time
- [ ] The function was idle waiting for the network
> Total time includes callees; self time is the function's own work. A big gap means the cost is further down the stack. Bottom-Up, sorted by self time, finds it directly.
```

```quiz
Q: The LCP-by-phase insight shows a large "resource load delay". What is the most likely cause?
- [ ] The server is slow to send the HTML
- [ ] The image file is too large
- [x] The LCP image is discovered late, for example injected by JavaScript or lazy-loaded
- [ ] A long task is delaying paint after the image arrives
> Load delay is the gap between first byte and the resource starting to load, which measures discovery and prioritisation. Server slowness is TTFB, a large file is load duration, and blocked painting is render delay.
```

```quiz
Q: A trace shows a click task with many small purple Layout bars, each flagged with a forced-reflow warning. Which code pattern most likely causes it?
- [ ] Using CSS transforms for animation
- [x] Reading layout properties like `offsetHeight` after writing styles, inside a loop
- [ ] Calling `fetch` inside the click handler
- [ ] Adding `passive: true` to the event listener
> Each read after a write forces the browser to run layout synchronously. Batching all reads before all writes lets the browser lay out once. Transforms avoid layout, and fetch runs asynchronously.
```

## Practice

1. Record a page load of a news site with 4× CPU throttling. Find the longest task and use Bottom-Up grouped by domain to see whether it is first- or third-party code.
2. Build a page with the layout-thrashing loop above over 1,000 elements. Record a click, find the forced-reflow warnings, apply the batched version and compare.
3. Open live metrics on a site you use, interact with filters or menus, and identify the slowest interaction. Record it and split it into INP phases.
4. Add `performance.mark` and `performance.measure` calls around a function in your app and find them in the Timings track.

## Quick revision {#quick-revision}

- Record and reload for load; Record for interactions; keep recordings short.
- Use CPU throttling (4×–6× or calibrated), network throttling, Incognito without extensions.
- Main track = flame chart; yellow scripting, purple rendering, green painting.
- Long task > 50 ms, red triangle; forced reflow shows as Layout under script with a warning.
- Bottom-Up = self time; Call Tree = total time from roots; Event Log = chronological.
- Save traces and annotations; User Timing marks appear in Timings.
- Live metrics: local LCP, CLS, INP, optionally compared with CrUX field data.
- Insights sidebar: LCP by phase (TTFB, load delay, load duration, render delay), INP by phase (input delay, processing, presentation delay), layout shift culprits, render-blocking, forced reflow, third parties.
- The old separate Performance insights panel was merged into the Performance panel.
- JavaScript detail comes from a sampling profiler, so very short functions can be missed.

## Key takeaways {#key-takeaways}

- The Performance panel shows what the main thread did, which is where most slowness after load lives.
- Record one scenario, under realistic CPU throttling, and read long tasks first.
- Self time locates expensive code; total time locates the entry point that led to it.
- Phase breakdowns for LCP and INP tell you which kind of problem you have before you try to fix it.
- Live metrics and insights point the way; the flame chart provides the proof; a second recording confirms the fix.
