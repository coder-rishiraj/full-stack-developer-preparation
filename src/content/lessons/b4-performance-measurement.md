---
summary: Performance work starts with measurement, because intuition about what is slow is usually wrong. You will learn the difference between lab and field data, which metrics describe loading and responsiveness, how to measure React rendering with the Profiler, and how to turn raw samples into percentiles you can act on.
difficulty: intermediate
minutes: 40
objectives:
  - Distinguish lab measurement from field (real-user) measurement and say when each is the right tool
  - Explain what LCP, INP and CLS measure and their "good" thresholds
  - Measure React render cost with the DevTools Profiler and the `<Profiler>` component
  - Instrument custom timings with the User Timing API and PerformanceObserver
  - Summarise performance data with percentiles rather than averages
---

## Introduction

Engineers are bad at guessing where time goes. A page that "feels slow" may be waiting on a server, downloading a large image, running a long script, or re-rendering a list a hundred times — and each needs a different fix. **Performance measurement** is the practice of collecting numbers that say *what* is slow, *for whom*, and *by how much*, before changing anything and again afterwards to prove the change helped.

This lesson covers the measurement loop for React apps: pick user-centred metrics, measure them in the lab to diagnose and in the field to know the truth, drill into React rendering with the Profiler, add custom timings for things the standard metrics miss, and report distributions as percentiles. The next lesson, [[b4-react-compiler-performance]], shows one way of fixing the render problems these tools reveal.

## Before you start

- **Core Web Vitals** — the browser metrics introduced in [[b3-core-web-vitals]].
- **DevTools Performance panel** — recording a trace, see [[b3-devtools-performance]].
- **React rendering** — what makes a component re-render, see [[b4-why-rerenders]].
- **React DevTools** — the Components and Profiler tabs, see [[b4-react-devtools]].

## The intuition

A doctor does not prescribe medicine because a patient "looks tired"; they take a temperature, run blood tests and compare against normal ranges. Lab tests in a controlled setting diagnose; a fitness tracker worn for a month shows what life is really like. Performance measurement has both kinds: **lab data** (a controlled run on your machine) to find causes, and **field data** (measurements from real users' devices) to know whether users actually suffer. Neither replaces the other.

## Lab versus field

**Lab data** comes from running the page in a controlled environment: Lighthouse, the DevTools Performance panel, WebPageTest, or a scripted test in CI. It is repeatable, so you can compare before and after a change and get a full trace of every task. But it measures one device, one network profile and one scripted path — usually a fast developer laptop.

**Field data**, or **Real User Monitoring (RUM)**, is collected by a script on the page that reports metrics from every real visit. It reflects real devices, networks, caches, extensions and the interactions users actually make. Chrome also publishes aggregated field data for popular sites in the **Chrome User Experience Report (CrUX)**, which is what Google Search uses. Field data tells you *that* something is slow for 20% of users; it rarely tells you *why*.

The workflow: field data picks the problem (for example "INP on the search page is poor on Android"), lab tools reproduce and diagnose it (throttle the CPU 4×, record a trace, find the long task), and field data confirms the fix.

## User-centred metrics

Good metrics describe what users experience, not what the machine did. The three **Core Web Vitals**, with Google's "good" thresholds measured at the 75th percentile of page loads:

| Metric | Measures | Good |
|---|---|---|
| **Largest Contentful Paint (LCP)** | When the largest image or text block in the viewport rendered | ≤ 2.5 s |
| **Interaction to Next Paint (INP)** | Delay from a click, tap or key press to the next frame painted, roughly the worst interaction of the visit | ≤ 200 ms |
| **Cumulative Layout Shift (CLS)** | How much visible content moves unexpectedly | ≤ 0.1 |

INP replaced First Input Delay (FID) as a Core Web Vital in March 2024. Supporting metrics help diagnose: **Time To First Byte (TTFB)** isolates server and network time, and **First Contentful Paint (FCP)** shows when anything appeared. In React apps, LCP is often hurt by data and bundle waterfalls ([[b4-network-waterfalls]]), and INP by expensive re-renders and long tasks after interactions.

INP breaks into three parts, which point at different fixes: **input delay** (the main thread was busy with something else when the user clicked), **processing time** (your event handlers and the React render they trigger), and **presentation delay** (style, layout and paint of the resulting frame).

## Lab tools

**Lighthouse** loads the page with simulated throttling and reports LCP, CLS, Total Blocking Time (a lab stand-in for responsiveness, since there is no real user to interact) and specific diagnostics. Use it as a quick check, not a target to chase: scores vary between runs, so compare medians of several runs.

The **Performance panel** records a trace: network requests, every main-thread task as a flame chart, layout and paint, and markers for LCP and interactions. **Long tasks** (over 50 ms) are flagged with red corners. Enable 4× or 6× CPU throttling to approximate a mid-range phone; a developer laptop hides most problems. Record the interaction you care about, then find the long task under it and read which functions took the time.

## Measuring React rendering

React work shows up in a Performance trace as script time, but the trace speaks in function names, not components. The **React DevTools Profiler** ([[b4-profiler]]) records **commits** — each time React applied updates to the DOM — and for every commit shows which components rendered, how long each took, and (with "Record why each component rendered" enabled) *why*: props changed, state changed, hooks changed, or parent rendered. The flame graph shows the tree for one commit; the ranked chart sorts by self time. A component that re-renders on every keystroke with unchanged props is a candidate for memoization; one that takes 40 ms on its own needs its work reduced.

Profile a **production-profiling build** when the numbers matter: development builds run extra checks (and React's Strict Mode double-invokes renders in development), so absolute times are inflated. React DOM ships a profiling build (`react-dom/profiling`) that keeps timings enabled with production optimisations. React 19.2 also adds custom tracks to the Chrome Performance panel showing scheduler and component work.

For measuring in code, the `<Profiler>` component reports each commit of its subtree:

```tsx title="ProfiledApp.tsx"
import { Profiler, type ProfilerOnRenderCallback } from 'react';

const onRender: ProfilerOnRenderCallback = (id, phase, actualDuration, baseDuration) => {
  // actualDuration: time spent rendering this commit (benefits from memoization).
  // baseDuration: estimated time to render the whole subtree without memoization.
  console.log(id, phase, actualDuration.toFixed(1), baseDuration.toFixed(1));
};

export function App() {
  return (
    <Profiler id="SearchResults" onRender={onRender}>
      <SearchResults />
    </Profiler>
  );
}
```

`phase` is `"mount"`, `"update"` or `"nested-update"`. Comparing `actualDuration` with `baseDuration` shows how much memoization is saving. Profiling adds overhead, so it is disabled in the normal production build; the `<Profiler>` callback is not called there unless you use the profiling build.

## Custom timings

Standard metrics do not know what "search results visible" means for your app. The **User Timing API** lets you mark moments and measure between them; a **PerformanceObserver** ([[b3-performance-observer]]) receives those entries and the browser's own (LCP, layout shifts, long tasks, event timing):

```ts title="search-timing.ts"
export function onSearchSubmit() {
  performance.mark('search:start');
}

export function onResultsPainted() {
  performance.mark('search:end');
  performance.measure('search', 'search:start', 'search:end');
}

new PerformanceObserver((list) => {
  for (const entry of list.getEntries()) {
    sendToAnalytics({ name: entry.name, ms: Math.round(entry.duration) });
  }
}).observe({ type: 'measure', buffered: true });
```

This is a browser fragment; `sendToAnalytics` stands for your RUM endpoint, typically sent with `navigator.sendBeacon` so it survives page unload. For the Core Web Vitals themselves, Google's small `web-vitals` library (`onLCP`, `onINP`, `onCLS`) handles the edge cases — background tabs, bfcache restores, final values on page hide — and attribution builds report which element or interaction was responsible.

Use `performance.now()` for durations, not `Date.now()`: it is monotonic and higher resolution (browsers coarsen it slightly for security).

## Summarising with percentiles

Performance data is skewed: most visits are fine, and a long tail of slow devices and networks is where the pain lives. The **mean** mixes those together and is pulled around by outliers; it describes no real user. **Percentiles** describe the distribution: the 50th percentile (median, p50) is the typical visit, p75 is what Core Web Vitals use, and p95 or p99 show the tail.

```js title="percentiles.js"
function percentile(samples, p) {
  const sorted = [...samples].sort((a, b) => a - b);
  const rank = Math.ceil((p / 100) * sorted.length) - 1; // nearest-rank method
  return sorted[Math.max(0, rank)];
}

const lcpMs = [1200, 1350, 1400, 1500, 1600, 1700, 1900, 2300, 3100, 6400];
const mean = lcpMs.reduce((a, b) => a + b, 0) / lcpMs.length;
console.log('mean', mean);
console.log('p50 ', percentile(lcpMs, 50));
console.log('p75 ', percentile(lcpMs, 75));
console.log('p95 ', percentile(lcpMs, 95));
```

```output
mean 2245
p50  1600
p75  2300
p95  6400
```

The mean, 2245 ms, is higher than seven of the ten visits because one 6.4-second visit drags it up. The median says a typical visit takes 1.6 s; p75 says a quarter of visits take 2.3 s or longer — just inside the 2.5 s threshold; p95 exposes the tail. With real data, segment the percentiles by device class, country, page type and connection, because an aggregate can hide a group of users with a bad experience. Ten samples is far too few for real decisions; this is only an illustration of the arithmetic.

> [!IMPORTANT] Measure, change one thing, measure again
> Record a baseline under fixed conditions (same build mode, throttling, data), change one thing, and compare several runs. Lab results vary by 10% or more between runs, so a single run cannot show a small improvement.

## In real systems

Mature teams run the loop continuously. RUM (the `web-vitals` library feeding an analytics backend, or a vendor product) tracks p75 LCP, INP and CLS per route, with alerts on regressions. Lighthouse CI runs on each pull request against budgets. When a regression appears, an engineer reproduces it with a throttled trace and the React Profiler. Custom marks cover product-specific moments such as "checkout ready" or "editor interactive".

## Trade-offs and alternatives

Lab data is cheap, repeatable and detailed but unrepresentative. Field data is representative but noisy, delayed and lacking cause. Synthetic monitoring (scheduled lab runs from fixed locations) sits between them, catching regressions before real users report them. RUM scripts cost bytes and send user data, so keep them small, sample traffic if needed, and respect privacy rules. Profiling React adds overhead, so its absolute numbers are for comparison, not reporting.

## Common mistakes

- **Optimising without a baseline.** Without a number before the change, you cannot show it helped.
- **Profiling a development build** and reporting the times, which include development-only checks.
- **Testing only on a fast laptop.** Throttle CPU and network, and check field data for real devices.
- **Reporting averages.** Use percentiles and segment them.
- **Chasing the Lighthouse score.** It is a lab proxy; user metrics in the field are the goal.
- **Using `Date.now()` for short durations** instead of `performance.now()`.

## Interview perspective

"How would you find out why a React page is slow?" Strong answers start with field data to scope the problem, name LCP, INP and CLS with thresholds, reproduce in the lab with throttling, use the Performance panel for long tasks and the React Profiler for component renders, then verify with before-and-after measurements at p75. Follow-ups: "Why p75 rather than mean?", "What replaced FID?", "What is the difference between `actualDuration` and `baseDuration`?".

```quiz
Q: Your RUM shows mean LCP of 2.2 s, but p75 is 3.4 s. What should you conclude?
- [ ] The page is fine because the mean is under 2.5 s
- [x] At least a quarter of visits have poor LCP, so the page fails the Core Web Vitals threshold
- [ ] The data is wrong because p75 must be below the mean
- [ ] Lab data should replace the field data
> Core Web Vitals are assessed at p75; 3.4 s exceeds 2.5 s. Skewed distributions can have a p75 above the mean when a substantial slow group exists. Lab data diagnoses causes but does not describe real users.
```

```quiz
Q: In the React Profiler, a component renders on every keystroke with "parent rendered" as the reason and no prop changes. What does that suggest?
- [ ] The component has a memory leak
- [x] It re-renders only because its parent did, so memoization (or moving state down) could skip that work
- [ ] It must be using `useEffect` incorrectly
- [ ] The Profiler is measuring a development build, so the reason is unreliable
> "Parent rendered" with unchanged props means the render was not needed for correctness. `memo`, the React Compiler, or restructuring state can skip it. Build mode affects timings, not the reason reported.
```

## Practice

1. Add the `web-vitals` library to an app, log LCP, INP and CLS, and compare them with Lighthouse for the same page.
2. Record a typing interaction in the Performance panel with 4× CPU throttling and identify the longest task and its main component.
3. Wrap a list in `<Profiler>`, log `actualDuration` over 20 updates, and compute p50 and p95.

## Quick revision {#quick-revision}

- Lab (Lighthouse, Performance panel) diagnoses; field (RUM, CrUX) tells the truth about users.
- Core Web Vitals at p75: LCP ≤ 2.5 s, INP ≤ 200 ms, CLS ≤ 0.1. INP replaced FID in March 2024.
- INP = input delay + processing + presentation delay.
- Throttle CPU 4–6× and the network when testing in the lab.
- React DevTools Profiler: commits, per-component time, why it rendered; use a profiling build for real numbers.
- `<Profiler onRender>`: `actualDuration` vs `baseDuration`.
- User Timing (`mark`/`measure`) + `PerformanceObserver` for custom metrics; `web-vitals` for CWV.
- Report percentiles, segment them; never averages alone.

## Key takeaways {#key-takeaways}

- Measure before and after every optimisation; intuition is unreliable.
- Use field data to choose problems and lab tools to explain them.
- Pick user-centred metrics: loading (LCP), responsiveness (INP), stability (CLS).
- The React Profiler explains which components render, how long, and why.
- Percentiles describe real users; means hide the slow tail.
