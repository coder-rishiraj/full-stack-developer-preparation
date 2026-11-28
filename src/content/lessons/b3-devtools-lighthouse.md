---
summary: Lighthouse is an automated auditor built into Chrome DevTools that loads a page under controlled conditions and scores its performance, accessibility, best practices and SEO. You will learn how it measures, how the performance score is calculated, why scores vary between runs, and how to turn a report into fixes.
difficulty: intermediate
minutes: 45
objectives:
  - Run Lighthouse in navigation, timespan and snapshot modes and choose the right one for a question
  - Explain how the performance score is computed from weighted metric scores
  - Compute Total Blocking Time from a list of tasks and explain why it stands in for INP in the lab
  - Distinguish lab data from field data and explain why Lighthouse and real-user metrics can disagree
  - Reduce run-to-run variance and use Lighthouse CI to catch regressions
---

## Introduction

When someone asks "is this page fast and well built?", you need more than a feeling. **Lighthouse** is an open-source tool from Google that answers the question in a repeatable way. It loads your page in a controlled environment, records what happens, runs a few hundred checks called **audits**, and produces a report with scores from 0 to 100 in four **categories**: Performance, Accessibility, Best Practices and SEO. Each failing audit says what is wrong, which elements or resources are responsible, and often how much time a fix could save.

Lighthouse is available in several places: the **Lighthouse panel** in Chrome DevTools, the command line (`npx lighthouse <url>`), a Node module, PageSpeed Insights (which runs Lighthouse on Google's servers), and Lighthouse CI for automated checks. This lesson focuses on the DevTools panel and explains the measurement model behind all of them. Version numbers matter here: the scoring described is Lighthouse 10 and later (2023 onward); Lighthouse 12 (2024) removed the old Progressive Web App category.

## Before you start

- **Core Web Vitals** — LCP, INP and CLS are what Lighthouse's metrics approximate. See [[b3-core-web-vitals]], [[b3-lcp]], [[b3-inp]] and [[b3-cls]].
- **First paint metrics** — FCP and TTFB. See [[b3-fcp-ttfb]].
- **Long tasks** — Total Blocking Time is built from them. See [[b3-long-tasks-browser]].
- **The Performance panel** — where you go after Lighthouse points at a problem. See [[b3-devtools-performance]].

## The intuition

Lighthouse is like a vehicle inspection. The garage puts every car on the same rolling road, with the same load, and runs the same checklist, so results are comparable between cars and between visits. That is its strength. It is also its limit: a car that passes on the rolling road can still struggle on a steep, wet hill with five passengers. Lighthouse tests one page load, on one simulated device and network, with no real user. Real users, on real phones, are measured separately by **field data**. The two answer different questions and both are useful.

## Running a report

Open DevTools, choose the **Lighthouse** panel (it may be under the `>>` overflow menu), and pick:

- **Mode**: Navigation, Timespan or Snapshot (below).
- **Device**: Mobile (default) or Desktop. Mobile emulates a mid-range phone screen and applies slower network and CPU settings.
- **Categories**: untick the ones you do not need to make the run faster.

Then click **Analyze page load**. The page reloads, the run takes 10–30 seconds, and the report appears in the panel.

Run it in an **incognito/guest window** or a clean profile. Browser extensions inject scripts into every page, and Lighthouse will measure and blame them. The report warns when it detects extensions affecting results.

### The three modes

| Mode | What it measures | Use it for |
|---|---|---|
| **Navigation** | A full page load from scratch | Load performance, the classic Lighthouse score |
| **Timespan** | Whatever happens during a period you control (you click around, then stop) | Interaction responsiveness, layout shifts after load, single-page-app navigations |
| **Snapshot** | The page as it is right now, no timing | Accessibility and best-practice audits on a state reached by interaction (an open modal, a filled form) |

Only navigation mode produces the 0–100 performance score. Timespan mode reports Interaction to Next Paint (INP), Total Blocking Time and Cumulative Layout Shift for the recorded period, which is the only way Lighthouse can see interaction problems.

## How Lighthouse measures performance

### Throttling

By default, a mobile navigation run uses **simulated throttling**. Lighthouse loads the page at your machine's real speed, records every network request and main-thread task, and then uses a model (called Lantern) to *estimate* how the load would have unfolded on a slow device: about 150 ms round-trip time, about 1.6 Mbps download, and a CPU 4 times slower than yours. The DevTools panel also offers **DevTools throttling** (applied, not simulated, so slower to run) in its settings.

Simulated throttling is fast and fairly consistent, but it is an estimate. A 4x slowdown on a fast laptop is not the same as a 4x slowdown on an older laptop, so the "same" mobile profile behaves differently on different hardware. Lighthouse reports a **CPU/Memory Power** benchmark at the bottom of the report for this reason; compare runs only from similar machines.

### The metrics

| Metric | What it measures | Weight (v10+) |
|---|---|---|
| First Contentful Paint (FCP) | First text or image painted | 10% |
| Speed Index (SI) | How quickly visible content fills in, from a filmstrip | 10% |
| Largest Contentful Paint (LCP) | When the largest visible element painted | 25% |
| Total Blocking Time (TBT) | How long the main thread was blocked between FCP and the page becoming interactive | 30% |
| Cumulative Layout Shift (CLS) | How much visible content moved unexpectedly | 25% |

INP needs a real user interaction, and a navigation run has none. **Total Blocking Time** is its lab stand-in: both get worse when long JavaScript tasks occupy the main thread, so a page with a high TBT usually has poor INP for real users.

### Computing TBT

A **long task** is any main-thread task longer than 50 ms. Only the part beyond 50 ms counts as "blocking", because a task under 50 ms is short enough that an input arriving during it still feels immediate. TBT is the sum of those excess parts between FCP and Time to Interactive.

### From metrics to a score

Each metric value is turned into a 0–1 **metric score** using a log-normal curve derived from real website data in the HTTP Archive. The curve is set so that a value at about the 25th percentile of real sites scores 0.5 and one at about the 8th percentile scores 0.9 (the exact control points differ per metric and per device). The performance score is the weighted average of the metric scores.

The program below does both calculations. The metric scores are example values, since the real curves need the metric's control points.

```js title="lighthouse-math.js"
// Lighthouse 10+ performance weights (sum to 1.0)
const weights = { FCP: 0.10, SI: 0.10, LCP: 0.25, TBT: 0.30, CLS: 0.25 };
// Each metric is first converted to a 0-1 score; these are example values.
const metricScores = { FCP: 0.92, SI: 0.85, LCP: 0.61, TBT: 0.40, CLS: 1.00 };

let total = 0;
for (const [metric, w] of Object.entries(weights)) {
  const contribution = w * metricScores[metric];
  total += contribution;
  console.log(metric.padEnd(4), (contribution * 100).toFixed(1));
}
console.log('Performance score:', Math.round(total * 100));

// Total Blocking Time: the part of each long task beyond 50 ms
const taskDurationsMs = [30, 120, 49, 250, 51, 80];
const tbt = taskDurationsMs
  .filter(d => d > 50)
  .reduce((sum, d) => sum + (d - 50), 0);
console.log('TBT:', tbt, 'ms');
```

```output
FCP  9.2
SI   8.5
LCP  15.3
TBT  12.0
CLS  25.0
Performance score: 70
TBT: 301 ms
```

Two things stand out. First, TBT and LCP together are 55% of the score, so this page's 70 is held back mainly by the main thread (TBT contributes 12 of a possible 30 points) and LCP (15.3 of 25). Fixing FCP perfectly would gain under 1 point. Second, in the TBT calculation the 30 ms and 49 ms tasks contribute nothing, the 51 ms task contributes 1 ms, and the 250 ms task alone contributes 200 ms. Breaking one huge task into pieces under 50 ms (see [[b3-long-tasks-browser]]) is the most effective TBT fix.

The score colours are **0–49 red**, **50–89 orange** and **90–100 green**. Because the curve flattens near the top, going from 95 to 100 takes much more work than from 50 to 60. The report includes a link to the **score calculator** that shows each metric's contribution for a real report.

## Reading the report

The performance section is laid out top to bottom:

1. **Metrics** with their values and colours.
2. A **filmstrip** of screenshots during the load and, optionally, a **treemap** of JavaScript bundles showing which modules are largest and how much of each was unused.
3. **Insights** and **diagnostics**: audits that explain the metrics, such as render-blocking requests, LCP element and its phases (time to first byte, resource load delay, load time, render delay), unused JavaScript, image delivery, long main-thread tasks, third-party code, and excessive DOM size. Recent Lighthouse versions (12.x to 13) align these with the insights shown in the DevTools Performance panel, so the names you see in both tools match.
4. **Passed audits**, collapsed.

The **Show audits relevant to** filter (FCP, LCP, TBT, CLS) narrows the list to audits that affect one metric. When LCP is the problem, start there: Lighthouse names the LCP element, and the LCP-phase breakdown tells you whether the delay is the server, discovering the image, downloading it, or rendering it. Each kind needs a different fix (see [[b3-lcp]] and [[b3-image-optimization]]).

"Estimated savings" are estimates from the same simulation; they tell you which fix matters most, not exactly how many milliseconds you will gain.

### The other categories

**Accessibility** runs checks from the axe-core engine: missing `alt` text, low colour contrast, form fields without labels, buttons without accessible names, incorrect ARIA attributes and so on. Each audit is weighted, and the score is the weighted share that passed. A score of 100 means none of the *automatically detectable* problems were found; automated checks find perhaps a third of real accessibility issues, so keyboard and screen-reader testing are still required (see [[b3-accessibility-tree]] and [[b3-keyboard-navigation]]). The report lists "Additional items to manually check" for this reason.

**Best Practices** covers HTTPS, browser errors logged to the console, deprecated APIs, images with incorrect aspect ratios, missing source maps for large first-party JavaScript, and security headers such as a Content Security Policy (see [[b3-csp]]).

**SEO** checks basic crawlability: a `<title>` and meta description, a valid `robots.txt`, status codes, `hreflang`, links with descriptive text, and a viewport meta tag. It does not measure ranking.

## Lab data versus field data

The report header of PageSpeed Insights shows two sections: "Discover what your real users are experiencing" (field data from the Chrome User Experience Report, CrUX, collected from opted-in Chrome users over 28 days) and "Diagnose performance issues" (a Lighthouse lab run). They often disagree, and both can be right:

| | Lab (Lighthouse) | Field (CrUX, RUM) |
|---|---|---|
| Who | One simulated device | Real users, real devices and networks |
| What | One load, cold cache, no interaction | Every visit, warm caches, real clicks |
| INP | Not measured (TBT instead), except timespan mode | Measured |
| Strength | Repeatable, gives causes, works before launch | Truth about user experience |
| Weakness | May not match your users | Slow to update, no detailed causes |

Google Search uses field Core Web Vitals, not the Lighthouse score. A sensible workflow uses field data to decide *whether* there is a problem and which pages have it, and Lighthouse and the Performance panel to find *why*. Your own Real User Monitoring (RUM), for example with the `web-vitals` library, gives field data per page and release; see [[b3-po-web-vitals-observe]].

## Variance and how to control it

Run Lighthouse twice and the score may differ by several points. Causes include network jitter, server response time, A/B tests and ads serving different content, background processes on your machine, and extensions. To get trustworthy numbers:

- Use an incognito window with no extensions and close other heavy tabs.
- Run three to five times and take the **median**, not the best run.
- Compare before/after on the same machine, same network and same Lighthouse version.
- Watch the metric values (LCP in seconds, TBT in milliseconds), not only the score.

## In real systems

Teams use Lighthouse at three points. During development, an engineer runs the DevTools panel on a changed page to catch obvious regressions such as a new render-blocking script. In continuous integration, **Lighthouse CI** (`@lhci/cli`) runs several times per commit against a preview deployment and fails the build when assertions break, for example:

```json title="lighthouserc.json"
{
  "ci": {
    "collect": { "numberOfRuns": 3, "url": ["http://localhost:4173/"] },
    "assert": {
      "assertions": {
        "categories:performance": ["error", { "minScore": 0.9 }],
        "largest-contentful-paint": ["warn", { "maxNumericValue": 2500 }],
        "categories:accessibility": ["error", { "minScore": 1 }]
      }
    }
  }
}
```

Assertions on metric values are more stable than on the overall score. Teams also set **performance budgets** (maximum script size, maximum request count) so a regression is caught at its cause; see [[b3-bundle-size]]. Finally, in production, field data from RUM confirms whether the lab improvements reached users.

## Trade-offs and alternatives

Lighthouse is the quickest broad check, but it is not the only tool. The **Performance panel** gives a full trace with every task and is the place to diagnose a specific slow interaction ([[b3-devtools-performance]]). **WebPageTest** runs on real devices in many locations with detailed waterfalls and filmstrips. **PageSpeed Insights** combines a Lighthouse run with CrUX field data for public URLs. For accessibility, dedicated tools (axe DevTools, screen readers) go deeper. Lighthouse's limits are its single simulated load, no logged-in state by default (use the CLI or Puppeteer scripts for authenticated flows), and a score that hides which metric moved.

## Common mistakes

- **Chasing 100.** The score is a summary, not the goal. Moving LCP from 4 s to 2 s matters to users; moving from 97 to 100 rarely does.
- **Testing with extensions or in a busy browser.** Results measure your setup, not the page.
- **Comparing desktop and mobile scores.** They use different throttling and different scoring curves.
- **Treating one run as truth.** Use medians of several runs.
- **Assuming a green Lighthouse score means good Core Web Vitals.** Field data can still be poor, especially INP, which a navigation run cannot measure.
- **Assuming 100 accessibility means accessible.** Automated checks cover only part of the problem.

## Interview perspective

**"Lighthouse says 95 but CrUX says LCP is poor. Why?"** Lab conditions differ from real users: real devices are slower or networks worse, real pages show personalised or ad content, CDNs and caches behave differently, and CrUX covers 28 days of visits. Explain lab versus field, then describe investigating with RUM segmented by device and page, and reproducing with matching throttling.

**"How is the performance score calculated?"** Five metrics, each mapped to a 0–1 score by a log-normal curve from real-world data, then weighted: TBT 30%, LCP 25%, CLS 25%, FCP 10%, SI 10%.

**"Why does Lighthouse use TBT instead of INP?"** A navigation run has no user interactions, so INP cannot be measured; TBT measures the main-thread blocking that causes poor INP. Timespan mode can measure INP for interactions you perform.

```quiz
Q: A page has main-thread tasks of 40 ms, 90 ms and 200 ms after FCP. What is its Total Blocking Time?
- [ ] 330 ms
- [ ] 290 ms
- [x] 190 ms
- [ ] 150 ms
> Only the part of each task beyond 50 ms counts: the 40 ms task contributes 0, the 90 ms task 40 ms, and the 200 ms task 150 ms, for 190 ms. 290 ms is the sum of the two long tasks' full durations, which counts the unblocked first 50 ms of each.
```

```quiz
Q: Which metric has the largest weight in the Lighthouse 10+ performance score?
- [ ] Largest Contentful Paint
- [x] Total Blocking Time
- [ ] First Contentful Paint
- [ ] Cumulative Layout Shift
> TBT is weighted 30%; LCP and CLS are 25% each, FCP and Speed Index 10% each. That is why long JavaScript tasks often dominate a poor score.
```

```quiz
Q: You need Lighthouse's accessibility audits on a dialog that opens only after a click. Which mode fits?
- [ ] Navigation
- [ ] Timespan
- [x] Snapshot
- [ ] None; Lighthouse cannot audit dialogs
> Snapshot mode audits the page in its current state, so you open the dialog first and then run it. Navigation reloads the page and would close the dialog; timespan is for measuring what happens over time, such as interactions and layout shifts.
```

## Practice

1. Run Lighthouse on a page in a normal window with extensions, then in incognito. Record the difference in TBT.
2. Run five navigation reports on the same page and compute the median and range of LCP.
3. Use the **Show audits relevant to: LCP** filter and write down the LCP element and which LCP phase is longest. Propose one fix for that phase.
4. Record a timespan while using a page's search box and compare its INP and TBT.
5. Add a `lighthouserc.json` with a metric-based assertion to a small project and make it fail by adding a 300 ms synchronous loop to the startup code.

## Quick revision {#quick-revision}

- Lighthouse = automated lab audit; categories Performance, Accessibility, Best Practices, SEO (PWA removed in v12).
- Modes: Navigation (page load, gives perf score), Timespan (interactions, INP, CLS over time), Snapshot (current state, no timing).
- Default mobile run: simulated throttling (Lantern), ~150 ms RTT, ~1.6 Mbps, 4x CPU slowdown.
- Weights (v10+): TBT 30, LCP 25, CLS 25, FCP 10, SI 10.
- Metric value → 0–1 via log-normal curve from HTTP Archive data → weighted average.
- TBT = sum of (task − 50 ms) for tasks over 50 ms between FCP and TTI; lab stand-in for INP.
- Colours: 0–49 red, 50–89 orange, 90–100 green.
- Lab ≠ field: CrUX/RUM measure real users; Google Search uses field data.
- Reduce variance: incognito, no extensions, median of 3–5 runs, same machine and version.
- Lighthouse CI asserts scores or metric values per commit.

## Key takeaways {#key-takeaways}

- Lighthouse gives repeatable lab measurements and concrete audits, which makes it ideal for finding causes and catching regressions.
- The performance score is a weighted average of five metric scores, with TBT and LCP carrying most weight.
- TBT counts only the blocking part of long tasks, so splitting one long task is often the biggest win.
- Lab results describe one simulated load; field data describes real users, and the two can legitimately disagree.
- Run in a clean browser, take medians, and watch metric values rather than the single score.
- A perfect accessibility score means no automatically detectable issues, not an accessible page.
