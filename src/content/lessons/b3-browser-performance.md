---
summary: Browser performance is about how quickly a page becomes visible, how quickly it responds to input, and how stable it stays while it loads. You will learn the two kinds of slowness (loading and runtime), the resources that cause them, how engineers measure them, and the workflow for fixing them.
difficulty: intermediate
minutes: 40
objectives:
  - Explain the difference between loading performance and runtime performance, with a cause of each
  - Identify the four scarce resources a page competes for (network, main thread, GPU and memory)
  - Compare lab data and field data and choose which one to trust for a given question
  - Calculate Total Blocking Time from a list of main-thread tasks
  - Describe a measure-diagnose-fix-verify workflow and the tool used at each step
---

## Introduction

Two users open the same product page. The first sees a blank screen for three seconds, then the page appears all at once. The second sees the header immediately, but when they tap "Add to cart" nothing happens for half a second, and while they wait the button jumps down because an advert loaded above it. Both users would say "the site is slow", but they are describing different problems with different causes and different fixes.

**Browser performance** is the study of those problems: how long it takes for useful content to appear, how long the page takes to respond when someone interacts with it, and whether the content stays where the user expects it. It matters for three practical reasons. Users leave pages that feel slow, so it affects revenue and engagement. Google uses some performance metrics as a ranking signal for search. And performance problems are usually *architectural* — a 2 MB JavaScript bundle or a synchronous script in the `<head>` is much harder to remove late than to avoid early.

This lesson is the map for the module. It gives you the vocabulary, the mental model and the workflow; the lessons that follow go deep on each piece: [[b3-core-web-vitals]] (what to measure), [[b3-performance-api]] (how to measure it in code), [[b3-perf-devtools]] (how to diagnose it), and [[b3-runtime-performance]] and [[b3-loading-performance]] (how to fix it).

## Before you start

- **The critical rendering path** — how HTML, CSS and JavaScript become pixels. See [[b3-critical-rendering-path]].
- **The browser event loop** — the main thread runs one task at a time, and rendering happens between tasks. See [[b3-browser-event-loop]].
- **Layout and paint** — what the browser does when the page geometry or appearance changes. See [[b3-reflow-repaint]].

You do not need to know any profiling tools yet.

## The intuition

Think of a restaurant. Loading performance is how long you wait between sitting down and getting food: it depends on how far the kitchen is (network latency), how much food is ordered (bytes), and whether the waiter refuses to bring anything until the whole order is ready (render-blocking resources). Runtime performance is how quickly the waiter responds once you are eating and ask for water: if the one waiter is busy carrying a forty-plate order, your request waits, however simple it is.

That single waiter is the important part of the analogy. A web page has **one main thread** that runs JavaScript, handles input events, calculates styles, performs layout and prepares painting. Anything that keeps it busy for a long time delays everything else, including the response to a click. The analogy stops working in one place: browsers do have helpers — the network stack, the compositor thread and the GPU process run in parallel — but your JavaScript and the work it triggers run on the main thread unless you move it to a [[b3-web-workers|Web Worker]].

## Two kinds of slowness

### Loading performance

**Loading performance** covers everything from the moment the user starts a navigation until the page is visible and usable. The browser has to resolve the domain name, open a connection, wait for the server to produce HTML, download it, discover the CSS, scripts, fonts and images it references, download those, and then render. Each step can be slow:

- the server takes a long time to generate HTML (slow Time to First Byte),
- CSS and synchronous scripts in the `<head>` block rendering until they arrive and run,
- the main image is discovered late because only JavaScript inserts it,
- too many bytes are sent — uncompressed text, oversized images, unused JavaScript.

The questions loading performance answers are "when did the user first see something?" and "when did they see the main content?".

### Runtime performance

**Runtime performance** covers what happens after the page has loaded: responding to clicks and typing, scrolling smoothly, running animations at the display's frame rate. Its main enemy is the **long task**, any main-thread task longer than 50 milliseconds (see [[b3-long-tasks-browser]]). While a long task runs, input events queue up and no new frame can be produced. The 50 ms threshold comes from the RAIL model: if a task can finish within 50 ms, there is still room inside a 100 ms budget to respond to input that arrived during it, and about 100 ms is where people start to notice a delay.

The other runtime problems are **jank** — animations or scrolling that miss frames because each frame takes longer than its budget (about 16.7 ms at 60 Hz, see [[b3-frame-budget]]) — and **memory growth**, where leaked objects make garbage collection pauses longer and eventually crash a tab.

### Visual stability

A third dimension sits across both: content that moves after it appears. An image without dimensions, an advert injected above the text, or a web font that changes text width all cause **layout shifts**. They are not "slow" in the timing sense, but they are part of perceived performance because they cause misclicks and lost reading position.

## The scarce resources

Every performance problem comes down to a page competing for something limited. Naming the resource tells you which tool to reach for.

| Resource | What consumes it | Typical symptom | Where to look |
|---|---|---|---|
| Network | Request count, bytes, round trips, server time | Blank or half-built page during load | DevTools Network panel, Resource Timing |
| Main thread | JavaScript, style recalculation, layout, event handlers | Unresponsive clicks, frozen typing | DevTools Performance panel, Long Tasks |
| GPU / compositor | Large or numerous layers, expensive paints | Choppy scrolling and animations | Layers and Rendering tools |
| Memory | Retained objects, detached DOM, caches | Growing GC pauses, tab crashes | Memory panel, heap snapshots |

Most real-world issues are in the first two rows. A useful habit is to ask "is the user waiting for bytes or waiting for the CPU?" before changing anything.

## Measuring: metrics, lab data and field data

You cannot improve what you have not measured, and you can easily "improve" the wrong thing if you measure badly.

### User-centric metrics

Older metrics such as the `load` event measure what the *browser* has finished, not what the *user* sees. A page can fire `load` after everything has downloaded while the visible content was ready long before — or long after, if JavaScript renders it later. Modern metrics are **user-centric**: each one answers a question a user would ask.

| User question | Metric |
|---|---|
| Is it happening? | First Contentful Paint (FCP), Time to First Byte (TTFB) |
| Is the main content there? | Largest Contentful Paint (LCP) |
| Does it respond when I use it? | Interaction to Next Paint (INP) |
| Does it stay still? | Cumulative Layout Shift (CLS) |

LCP, INP and CLS are Google's **Core Web Vitals**; the thresholds and exact definitions are in [[b3-core-web-vitals]].

### Lab data versus field data

**Lab data** is collected by running the page in a controlled environment: Lighthouse, the DevTools Performance panel, or a test machine with throttled CPU and network. It is repeatable and gives you a full trace to diagnose, which makes it ideal for debugging and for catching regressions in Continuous Integration (CI).

**Field data**, also called Real User Monitoring (RUM), is collected from real visitors through the [[b3-performance-api]] and sent to an analytics endpoint. The Chrome User Experience Report (CrUX) is Google's public field data set for Chrome users. Field data is what users actually experience, on their devices, networks and with their behaviour — and it often disagrees with the lab. A lab run on a fast laptop may show a 1.2 s LCP while the 75th-percentile mobile user sees 3.8 s.

The rule engineers follow: **field data tells you whether there is a problem; lab data tells you why.** Some metrics exist only in one place. INP needs real interactions, so the lab uses **Total Blocking Time (TBT)** as a proxy: the sum, over every long task between FCP and the page becoming interactive, of the part beyond 50 ms.

```js title="tbt.js"
// Total Blocking Time: the part of each long task beyond 50 ms.
const tasks = [30, 120, 55, 250, 49]; // main-thread task durations in ms
const tbt = tasks.reduce((sum, d) => sum + Math.max(0, d - 50), 0);
console.log(`long tasks: ${tasks.filter((d) => d > 50).length}, TBT: ${tbt} ms`);
```

```output
long tasks: 3, TBT: 275 ms
```

The 30 ms and 49 ms tasks contribute nothing — they cannot delay a response past the 100 ms budget on their own. The 250 ms task contributes 200 ms, because input arriving at its start would wait that much longer than acceptable. TBT therefore punishes one huge task far more than many small ones, which matches how users perceive it.

### Percentiles, not averages

Performance data is skewed: most visits are fine and a long tail is very slow. An average hides that tail. Field metrics are reported at a **percentile**, usually the 75th (p75): "75% of visits were at least this fast". Core Web Vitals use p75, split by mobile and desktop.

## The improvement workflow

```mermaid title="The performance loop"
flowchart LR
  A["Measure in the field (RUM, CrUX)"] --> B{"Which metric is poor?"}
  B --> C["Reproduce in the lab (DevTools, Lighthouse)"]
  C --> D["Diagnose: network or main thread?"]
  D --> E["Fix one thing"]
  E --> F["Verify in lab, then in field"]
  F --> A
```

1. **Measure in the field** to find which metric is poor and on which pages and devices.
2. **Reproduce in the lab**, with CPU and network throttling that resemble the slow users (DevTools offers 4x and 6x CPU slowdown and network presets).
3. **Diagnose** with the Performance panel ([[b3-perf-devtools]]): is the delay network-bound (waiting for a request) or CPU-bound (a long task)?
4. **Fix one thing at a time**, so you know which change helped.
5. **Verify** in the lab immediately, and in field data over the following days, because field metrics aggregate a rolling window of visits (CrUX uses the previous 28 days).

Teams then guard the gains with a **performance budget**: a limit such as "JavaScript under 170 KB compressed on the home page" or "LCP under 2.5 s in Lighthouse CI", checked on every pull request.

## In real systems

An online shop finds in its RUM dashboard that LCP on product pages is 3.9 s at p75 on mobile. A lab trace shows the hero image is requested only after a 400 KB JavaScript bundle runs, because a client-side carousel inserts it. Server-rendering the first image with `fetchpriority="high"` brings LCP to 2.3 s. A month later INP regresses to 350 ms; a trace shows the "filter" checkbox handler re-renders a 2,000-item list synchronously. Virtualising the list and yielding between work chunks brings it back under 200 ms.

Those two stories are typical: loading fixes are usually about *getting the important bytes earlier*, and runtime fixes are about *doing less work on the main thread, or doing it in smaller pieces*. The specific techniques are in [[b3-loading-performance]] and [[b3-runtime-performance]].

## Trade-offs and alternatives

Performance work competes with other goals. Server-side rendering improves LCP but can increase TTFB and server cost. Aggressive code splitting reduces initial JavaScript but can add request waterfalls on navigation. Inlining critical CSS speeds the first paint but stops that CSS from being cached. Third-party scripts (analytics, adverts, chat widgets) often bring business value and the largest performance cost. The skill is not "make every number smaller" but knowing which metric matters for this page and paying for it deliberately.

## Common mistakes

- **Optimising from a fast laptop.** A developer machine is often several times faster than a mid-range phone. Reproduce with CPU throttling and verify with field data.
- **Trusting the `load` event.** It fires when the resources present at parse time have loaded, which says little about when the user saw content or could use it.
- **Reporting averages.** A mean of 1.8 s can hide a quarter of users at 5 s. Use p75 and look at the distribution.
- **Fixing before diagnosing.** Adding `loading="lazy"` everywhere, for example, can make LCP *worse* if it delays the main image. Find the bottleneck first.
- **Ignoring third parties.** Tag managers and widgets often own most of the main-thread time; measure them like your own code.

## Interview perspective

"How would you approach a slow web page?" is a common open question. A strong answer separates loading from runtime, names the metrics (LCP, INP, CLS), says where the data comes from (field for whether, lab for why), and walks through one concrete diagnosis: "LCP is poor, so I check whether the LCP resource is discovered late, downloads slowly, or is blocked from rendering." A follow-up is often "why 50 ms for a long task?" — the answer is the 100 ms perception budget from RAIL, leaving half for handling the input that arrived during the task.

```quiz
Q: A lab trace shows five main-thread tasks of 40, 70, 45, 160 and 51 ms. What is the Total Blocking Time?
- [ ] 366 ms
- [ ] 281 ms
- [x] 131 ms
- [ ] 3 ms
> Only the part of each task beyond 50 ms counts: 20 + 110 + 1 = 131 ms. 366 ms is the total duration of all tasks, and 281 ms is the full duration of the three long tasks, which counts the first 50 ms of each even though that part does not block a timely response.
```

```quiz
Q: Field data shows a poor LCP but Lighthouse on your laptop reports a good one. What is the best next step?
- [ ] Trust Lighthouse, since lab data is more precise
- [x] Re-run the lab test with throttling and a device profile that matches the slow field segment, then diagnose
- [ ] Average the two numbers
> Field data reflects real users and is the authority on whether a problem exists. The lab is for finding the cause, so it must be configured to resemble those users before its trace is useful.
```

## Practice

1. Open any large site, record a Performance trace with 4x CPU throttling, and classify the biggest delay you see as network-bound or main-thread-bound.
2. For your own project, write a performance budget with one loading limit and one runtime limit, and explain why you chose each value.
3. Given task durations `[20, 300, 60, 60, 10]`, compute TBT and say which single change would reduce it most.

## Quick revision {#quick-revision}

- Loading performance: time until content is visible; bottlenecks are network, server time, render-blocking resources, late discovery.
- Runtime performance: responsiveness and smoothness after load; bottleneck is the single main thread.
- Long task: over 50 ms on the main thread; TBT sums the excess beyond 50 ms.
- Frame budget about 16.7 ms at 60 Hz; missing it causes jank.
- User-centric metrics: TTFB, FCP, LCP, INP, CLS; Core Web Vitals are LCP, INP, CLS.
- Field (RUM, CrUX) says whether; lab (DevTools, Lighthouse) says why. Report p75, not averages.
- Workflow: measure, reproduce with throttling, diagnose, fix one thing, verify.

## Key takeaways {#key-takeaways}

- "Slow" has distinct meanings — slow to appear, slow to respond, unstable — and each has different causes.
- The main thread does almost all page work one task at a time, so long tasks are the root of most runtime problems.
- Measure user-centric metrics at the 75th percentile, from real users.
- Use the lab to explain field problems, with throttling that matches real devices.
- Change one thing at a time and protect the result with a performance budget.
