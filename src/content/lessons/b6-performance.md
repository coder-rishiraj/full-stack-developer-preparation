---
summary: Frontend performance is the discipline of controlling how much work — bytes, requests, CPU and rendering — stands between a user and a useful, responsive screen. You will learn to treat Core Web Vitals as design constraints, pick rendering patterns per route, make network and build choices deliberately, keep the main thread free for interactions, and hold the line with budgets and real-user monitoring.
difficulty: advanced
minutes: 65
objectives:
  - Explain LCP, INP and CLS, their thresholds, and which architectural choices move each one
  - Choose a rendering pattern (static, SSR, streaming, CSR, islands) per route and justify it
  - Compare network and build optimisations such as code splitting, preloading, compression and image formats
  - Diagnose interaction latency caused by long tasks and fix it by removing, deferring or chunking work
  - Design performance budgets and a monitoring loop that combines lab and field data
---

## Introduction

A backend team can make an API respond in 40 ms and users can still find the product slow. The page may download 1.5 MB of JavaScript before anything works; the main image may wait behind a chain of script requests; a click on "Add to cart" may sit unanswered for 400 ms because the browser is busy running an analytics script. Users do not experience server time. They experience **how long until the page is useful, whether it jumps around, and how fast it reacts**.

**Frontend performance** is the engineering of that experience. It is mostly about work: how many bytes are sent, in what order, how much CPU the device spends parsing and running code, how much layout and painting the browser does, and whether the main thread is free when the user acts. A useful mental model is a queue. Everything the browser must do waits its turn; performance work either removes items from the queue, moves non-urgent items later, or reorders the queue so the user-visible work goes first.

In a system design interview, performance is rarely a separate question. It appears as "how would you make this feed fast on a mid-range phone?" or "the dashboard feels sluggish — how would you find out why?". This lesson gives the design-level view; the browser mechanics behind it are taught in [[b3-critical-rendering-path]], [[b3-core-web-vitals]] and [[b1-event-loop]].

## Before you start

- [[b3-critical-rendering-path]] — how HTML, CSS and JavaScript turn into pixels.
- [[b3-core-web-vitals]] — the browser-level definitions of the metrics used here.
- [[b1-event-loop]] — why one long JavaScript task blocks clicks.
- [[b4-ssr]] and [[b4-hydration]] — what server rendering and hydration do in React.
- [[b6-radio-framework]] — where an "optimizations" step sits in an interview answer.

## The intuition

Picture a restaurant kitchen with a single chef — the browser's main thread. Orders arrive: parse this HTML, run this script, recalculate this layout, respond to this click. The chef works on one order at a time and never interrupts a dish halfway. If a huge order arrives (a 300 ms script), a diner who asks for water waits the full 300 ms. The kitchen also depends on deliveries: the chef cannot cook the hero image until it arrives from the market (the network), and deliveries are slow if the order for them goes out late.

Every performance technique fits this picture. Send fewer ingredients (smaller bundles). Order the important ingredients first (preload the hero image). Prepare some dishes in another kitchen (server rendering, web workers). Split big orders into small ones so a diner's request can be served in between (yielding). The analogy breaks in one respect: the browser has helpers — a separate compositor thread, network threads, image decoders — so not everything waits for the chef. But JavaScript, style, layout and event handlers mostly do, and that is where most problems live.

## Core Web Vitals as Design Constraints {#b6-core-web-vitals-sd}

**Core Web Vitals** are three user-centred metrics defined by Google and measured in real browsers: **Largest Contentful Paint (LCP)**, how long until the main content appears; **Interaction to Next Paint (INP)**, how long the page takes to visibly respond to user input; and **Cumulative Layout Shift (CLS)**, how much visible content unexpectedly moves. They matter for two reasons. They correlate with what users actually feel, and Google uses them as a search ranking signal. In design work their real value is that they turn "make it fast" into three concrete constraints that each point at different architectural decisions.

### The thresholds

| Metric | Good | Needs improvement | Poor | Measures |
|---|---|---|---|---|
| LCP | ≤ 2.5 s | ≤ 4.0 s | > 4.0 s | Loading: when the largest image or text block in the viewport rendered |
| INP | ≤ 200 ms | ≤ 500 ms | > 500 ms | Responsiveness: latency of interactions, roughly the worst one on the page |
| CLS | ≤ 0.1 | ≤ 0.25 | > 0.25 | Visual stability: a unitless score of unexpected layout movement |

A page "passes" when the **75th percentile** of real visits is in the good range — so three in four users must have a good experience, including those on slow phones and networks. INP replaced First Input Delay (FID) as a Core Web Vital in March 2024; FID measured only the delay before the *first* interaction's handler started, while INP covers the whole latency (input delay, handler time and the time to paint the next frame) of interactions throughout the visit.

### LCP: a chain of dependencies

LCP is usually an image (a hero banner, a product photo) or a large heading. Its time breaks into four parts: time to first byte of HTML, the delay before the browser discovers and requests the LCP resource, the time to download it, and the delay before it renders. Design choices map onto each part:

- **Server and HTML.** A slow server render or a long redirect chain delays everything. Static or edge-cached HTML and streaming SSR help.
- **Discovery.** If the hero image is set by JavaScript after a data fetch, the browser cannot start downloading it until the script runs. Putting the `<img>` in the server HTML, adding `fetchpriority="high"`, or a `<link rel="preload">` lets it start immediately. Lazy-loading the LCP image (`loading="lazy"`) is a common self-inflicted delay.
- **Download.** Right-size images with `srcset`, use AVIF or WebP, and serve from a CDN.
- **Render delay.** Render-blocking CSS and fonts, or client-side rendering that must hydrate before showing content, hold the paint back.

A client-side rendered single-page app has a structurally poor LCP chain: HTML → JavaScript bundle → API request → render → image request. Each arrow is a round trip. That is why the rendering pattern (next section) is the single largest LCP decision.

### INP: a main-thread budget

INP is dominated by JavaScript. An interaction's latency includes waiting for whatever task is already running (input delay), running the event handlers, and rendering the resulting frame. To stay under 200 ms at the 75th percentile on mid-range Android phones, the design must keep long tasks off the main thread, keep handlers small, and avoid re-rendering large component trees on every keystroke. The detailed techniques are in [[b6-js-main-thread]].

### CLS: reserve space

Layout shift happens when something appears or resizes above content the user is looking at: an image without dimensions, an ad slot, a late web font with different metrics, a cookie banner inserted at the top. The design rule is to **reserve space for everything before it arrives**: `width` and `height` attributes (or `aspect-ratio`) on media, fixed-size skeletons for async content, placeholders for ads and embeds, overlays rather than inserted banners, and font fallbacks tuned with `size-adjust`. Shifts within 500 ms after a user input are excluded, so expanding an accordion on click does not count; content arriving by itself does.

### Using the metrics in a design

In an interview, name the metric that matters most for the product and let it drive choices. A news article or product page is LCP- and CLS-critical, which pushes towards server rendering, optimised images and reserved ad slots. A spreadsheet or design tool lives or dies by INP, which pushes towards workers, virtualisation and careful state updates. Metrics also have gaps: they do not measure how fast a route change feels in a single-page app (soft navigations are only partly covered), or whether data is fresh. Add product metrics such as "time to first result" where vitals do not reach.

> [!WARNING] Lab scores are not the target
> A Lighthouse score from a fast laptop is a debugging aid. Core Web Vitals are assessed from real users' devices at the 75th percentile, and INP cannot be measured at all without real interactions.

## Rendering Patterns at Product Scale {#b6-rendering-patterns-sd}

A **rendering pattern** is the decision about where and when HTML is produced: at build time, on the server per request, in the browser, or a mix. It is the largest single performance decision in a frontend architecture because it fixes the shape of the loading chain. At product scale the important insight is that **different routes deserve different patterns**: a marketing page, a logged-in dashboard and a checkout have different needs, and modern frameworks let you choose per route.

### The patterns

**Static site generation (SSG)** renders HTML at build time and serves it from a CDN. Time to first byte is minimal and the server does no work per request. It suits content that is the same for everyone and changes rarely — documentation, marketing, blog posts. **Incremental static regeneration** (a Next.js term; other frameworks have equivalents) re-renders static pages in the background after a time or on demand, extending SSG to large catalogues that change occasionally.

**Server-side rendering (SSR)** produces HTML per request. Users see content as soon as the HTML arrives, and search engines get full content, but the server spends CPU on every request and time to first byte includes data fetching. Afterwards the page must **hydrate**: the framework downloads the component JavaScript and attaches event handlers, and until then the page looks ready but may not respond. **Streaming SSR** sends the page shell immediately and streams slower sections as their data resolves (React 18+ with Suspense), so a slow recommendations query does not delay the header and main content.

**Client-side rendering (CSR)** sends a near-empty HTML file and builds the UI in JavaScript. First load is slowest and SEO is weaker, but after load, navigation is fast and the server is simple. It suits authenticated, highly interactive apps where the first visit is less important than long sessions: an email client, an admin tool, a design editor.

**Islands and server components** reduce hydration cost. In an islands architecture (Astro, for example), most of the page is static HTML and only interactive widgets ship JavaScript. React Server Components (stable in React 19 with frameworks such as Next.js App Router) render on the server and send no component code to the browser; only components marked `'use client'` hydrate.

| Pattern | First content | Interactivity | Server cost | Fits |
|---|---|---|---|---|
| SSG / ISR | Fastest (CDN) | After hydration | Build time only | Marketing, docs, catalogue pages |
| SSR | Fast, after server render | After hydration | Per request | Personalised pages that need SEO |
| Streaming SSR | Shell immediately, sections stream | Progressive (selective hydration) | Per request | Pages with slow and fast data |
| CSR | Slow first load | When JS runs | Minimal | Logged-in, long-session apps |
| Islands / RSC | Fast | Only interactive parts hydrate | Per request or build | Content-heavy pages with few widgets |

### Choosing per route

Take an e-commerce site. The home and category pages are the same for most users and must rank in search: static or ISR with CDN caching, with personalised pieces (cart count, recommendations) loaded on the client or streamed. Product pages need SEO and fresh stock: SSR or ISR with short revalidation, with the product image as a server-rendered `<img>` for LCP. The account area is behind login and highly interactive: CSR or SSR without heavy SEO concern. Checkout must be fast and reliable: SSR with minimal JavaScript and no third-party scripts beyond payment.

The trade-off to state aloud is the **hydration cost**. Server rendering moves the first paint earlier but does not remove JavaScript; the browser still downloads and executes the components to make them interactive. A page that paints at 1.2 s but hydrates until 4 s can feel broken — buttons that do nothing. Reducing the JavaScript that needs hydrating (server components, islands, lazy-hydrated below-the-fold widgets) is often a bigger win than switching patterns. More detail on SSR and SEO is in [[b6-ssr-seo]] and [[b6-rendering-strategy]].

> [!INTERVIEW] Decide per route, then name the cost
> "Product pages are SSR for SEO and LCP; the cost is server CPU and hydration, which I'll reduce by making the reviews section a lazily hydrated island" is the kind of answer interviewers can quote.

## Network & Build Optimization Choices {#b6-network-build-opt}

Before the browser can render anything, it must download it. **Network and build optimisations** decide how many bytes are sent, how many requests are made, and in what order. They are mostly configuration and build-tool choices, but they have design consequences: the way an application is split into routes and components determines what can be loaded lazily, and the way assets are named determines how they can be cached.

### Send less JavaScript

JavaScript is the most expensive byte on the web. An image of 200 KB is decoded off the main thread; 200 KB of compressed JavaScript expands to perhaps 600–800 KB of source that must be parsed, compiled and executed on the main thread, which on a mid-range phone can take hundreds of milliseconds. The main tools are:

- **Code splitting.** Split the bundle by route so the checkout code is not downloaded on the home page, and split heavy components (charts, editors, maps) behind dynamic `import()` so they load when needed ([[b4-code-splitting]]).
- **Tree shaking.** Bundlers drop unused exports from ES modules. It fails when a library is CommonJS or has side effects at import time, so `import { debounce } from 'lodash'` may still pull in the whole library while `lodash-es` or a per-function import does not.
- **Dependency review.** One date library or icon package can outweigh your own code. Bundle analysers make this visible; a budget (next section) keeps it from coming back.
- **Third-party scripts.** Tag managers, chat widgets and A/B testing tools often cost more main-thread time than the application. Load them after the page is interactive, sandbox them where possible, and give each an owner.

### Load in the right order

The browser discovers resources as it parses HTML and CSS. Anything discovered late starts downloading late. **Resource hints** let the page tell the browser earlier:

| Hint | What it does | Use for |
|---|---|---|
| `<link rel="preload">` | Fetch this resource now, at high priority | The LCP image, a critical font, a late-discovered script |
| `fetchpriority="high"` / `"low"` | Adjusts priority of an image, script or fetch | Raise the hero image, lower carousel images |
| `<link rel="preconnect">` | Opens DNS, TCP and TLS to an origin early | A CDN or API origin used on first render |
| `<link rel="prefetch">` | Fetch at low priority for a likely next navigation | The next step of a checkout |
| `<script defer>` / `type="module"` | Download in parallel, run after parsing | Almost all application scripts |

Preloading is a zero-sum tool: everything preloaded competes for bandwidth with everything else, so preloading many resources can delay the one that matters. Servers can also send a **103 Early Hints** response with preload or preconnect links before the main response is ready, which helps when the server render is slow.

### Make bytes smaller and cache them forever

Text assets should be compressed with Brotli (or gzip as a fallback); Brotli typically produces somewhat smaller files than gzip for JavaScript and CSS. Images should use modern formats (AVIF, WebP), responsive `srcset` sizes so a phone does not download a desktop image, and lazy loading for those below the fold ([[b3-image-optimization]]). Fonts should be subset to the characters used, served as WOFF2, and loaded with a `font-display` strategy that avoids invisible text.

Build tools emit files with a **content hash** in the name (`app.3f9a1c.js`). Because the name changes whenever the content changes, these files can be cached with `Cache-Control: public, max-age=31536000, immutable`, and only the small HTML document needs revalidating. This is covered in depth in [[b6-http-cache-strategy]]. Splitting stable vendor code from frequently changing application code means a deploy invalidates only the changed chunks.

### Protocol and delivery

HTTP/2 and HTTP/3 multiplex many requests over one connection, so the old advice to concatenate everything into one file matters less; many medium chunks are fine, though hundreds of tiny ones still add overhead. A CDN close to users shortens every round trip, which matters most for the HTML document and the LCP resource. For repeat visits, a service worker can serve the app shell from cache ([[b6-offline-pwa]]).

```mermaid title="A good loading order for a product page"
flowchart LR
  H["HTML (CDN, streamed)"] --> C["Critical CSS (inlined or preloaded)"]
  H --> I["Hero image (fetchpriority=high)"]
  H --> J["Route JS (defer, split)"]
  J --> L["Below-fold widgets (lazy import)"]
  J --> T["Third-party scripts (after load)"]
```

## Performance Budgets & Monitoring {#b6-perf-budgets}

A **performance budget** is a limit the team agrees not to exceed — "the home route ships at most 170 kB of compressed JavaScript", "LCP at the 75th percentile stays under 2.5 s". **Monitoring** is how you find out whether you are within it, both before code ships (lab tests in CI) and after (field data from real users). Budgets exist because performance decays by default: every feature, dependency and marketing tag adds a little, no single change looks harmful, and a year later the app is twice as slow with no one responsible.

### Kinds of budget

**Quantity budgets** limit things you control directly: kilobytes of JavaScript per route, number of requests, image weight, number of third-party origins. They are easy to check in CI and give fast feedback in a pull request, but they are proxies. **Timing budgets** limit lab metrics such as LCP or Total Blocking Time in a controlled test (for example Lighthouse on a throttled profile). **Field budgets** limit real-user metrics at the 75th percentile. Field budgets are the truth, but they arrive days after a deploy and are noisy; quantity budgets catch regressions before merge. A good setup uses both.

```js title="budget-check.js"
// A CI-style budget check: fail the build when a route's compressed JS exceeds its budget.
const budgetsKb = { '/': 170, '/search': 200, '/checkout': 150 };

const buildReportKb = {             // gzip sizes per route, as a bundler report might list them
  '/': 162.4,
  '/search': 214.9,
  '/checkout': 149.1,
};

let failed = false;
for (const [route, budget] of Object.entries(budgetsKb)) {
  const size = buildReportKb[route];
  const pct = ((size / budget) * 100).toFixed(0);
  const verdict = size > budget ? 'OVER' : 'ok';
  if (size > budget) failed = true;
  console.log(`${route.padEnd(10)} ${size.toFixed(1).padStart(6)} kB / ${budget} kB (${pct}%) ${verdict}`);
}
console.log(failed ? 'Budget check failed' : 'All routes within budget');
```

```output
/           162.4 kB / 170 kB (96%) ok
/search     214.9 kB / 200 kB (107%) OVER
/checkout   149.1 kB / 150 kB (99%) ok
Budget check failed
```

In a real pipeline the sizes come from the bundler's stats output and a failing check blocks the merge (tools such as size-limit or bundlesize do exactly this). The `/search` route is over by 15 kB, so the pull request author must remove something, lazy-load it, or have the budget raised deliberately with a reason. That conversation is the point: the budget turns an invisible cost into a decision.

### Setting the numbers

Start from a target experience — LCP under 2.5 s on a mid-range phone over a 4G-like connection — and work backwards: subtract round trips for HTML and the hero image, leaving roughly how much time, and therefore how many bytes of JavaScript, the device can afford before the page is interactive. Alternatively, measure today's values and set the budget slightly below them so things only get better. Budgets should be per route, because a dashboard and a landing page legitimately differ.

### Lab and field monitoring

**Lab data** comes from synthetic tests under fixed conditions: Lighthouse, WebPageTest, Chrome DevTools traces. It is repeatable and good for debugging and catching regressions, but it does not represent real devices, caches or interactions. **Field data**, or Real User Monitoring (RUM), comes from real visits. The `web-vitals` library reports LCP, INP and CLS from the browser using the `PerformanceObserver` API ([[b3-performance-observer]]); the Chrome User Experience Report (CrUX) publishes aggregated field data for popular origins. Field data must be segmented — by route, device class, country, connection type — because an average hides the slow phones where problems live. INP reports should include *which element and interaction* caused the slow event, so engineers can act on them.

Turn monitoring into a loop: dashboards per route at the 75th percentile, alerts when a metric crosses its budget, a regression traced to the deploy that introduced it, and an owner who fixes it. Without an owner, dashboards are decoration.

## Main-Thread Work & Interaction Latency {#b6-js-main-thread}

The **main thread** is the single browser thread that runs your JavaScript, calculates styles and layout, and handles user input events. Because it does one thing at a time, any piece of work that runs for a long time delays everything else — including the response to a click or keypress. A **long task** is any task that occupies the main thread for more than 50 ms. Interaction latency, measured by INP, is mostly the story of long tasks.

### Anatomy of a slow interaction

When the user clicks, the browser queues an event. If a task is already running — a 180 ms hydration, a JSON parse, an analytics flush — the event waits until it ends (**input delay**). Then the event handlers run (**processing time**), including any synchronous React render they trigger. Then the browser recalculates style and layout and paints the next frame (**presentation delay**). INP is the sum. A 50 ms handler sounds fine, but behind a 200 ms task and followed by 80 ms of layout for a huge DOM, the interaction takes 330 ms.

### The three fixes: remove, defer, split

The demo below simulates a click arriving 10 ms into 200 ms of work. In one version the work is a single task; in the other it is ten 20 ms chunks that yield to the event loop between chunks.

```js title="yield-demo.js"
// Simulates a click arriving while a big job runs. Compare one long task with a chunked job.
function busyWork(ms) {
  const end = performance.now() + ms;
  while (performance.now() < end) {} // stand-in for real CPU work
}

const yieldToMain = () => new Promise((resolve) => setTimeout(resolve, 0));

async function run(label, chunked) {
  const start = performance.now();
  let clickHandledAt = null;
  setTimeout(() => { clickHandledAt = performance.now() - start; }, 10); // the "click"

  for (let i = 0; i < 10; i++) {
    busyWork(20); // 10 x 20 ms = 200 ms of work in total
    if (chunked) await yieldToMain();
  }
  if (!chunked) await yieldToMain(); // let the pending click run so we can report it
  // Rounded to 20 ms because exact timings vary from run to run.
  console.log(`${label}: click handled after ~${Math.round(clickHandledAt / 20) * 20} ms`);
}

run('one long task', false).then(() => run('chunked      ', true));
```

```output
one long task: click handled after ~200 ms
chunked      : click handled after ~20 ms
```

This was run in Node, where a timer stands in for the click; in a browser the principle is the same, though exact timings depend on the device and on how the browser schedules tasks. The single long task makes the "click" wait for all 200 ms of work. The chunked version handles it after the first chunk, because each `await yieldToMain()` ends the current task and lets queued tasks run before the next chunk. The total job takes slightly longer, which is the price of responsiveness.

That gives three strategies, in order of preference:

1. **Remove work.** Do not ship the library; do not re-render the whole list when one row changes (memoisation, splitting state, [[b4-unnecessary-renders]]); render only visible rows of a long list ([[b6-virtualization-sd]]); keep the DOM small so layout is cheap.
2. **Defer work.** Respond to the input first, then do the rest. Update the visible state (the button turns "Added") in the handler and push analytics, logging and non-visible updates to a later task. In React, `startTransition` and `useDeferredValue` mark updates as non-urgent so React 18+ can interrupt them to handle input. Hydration of below-the-fold content can wait until idle or until visible.
3. **Split or move work.** Break unavoidable long work into chunks that yield, as above. Chromium browsers (Chrome 129 and later) support `scheduler.yield()`, which yields but resumes ahead of other queued tasks; feature-detect it and fall back to `setTimeout`. Truly heavy computation — parsing a large file, image processing, search indexing — belongs in a Web Worker ([[b3-web-workers]]), which runs on a separate thread and leaves the main thread free.

### Common sources of main-thread pressure

Large framework hydration on startup; big synchronous state updates that re-render hundreds of components; layout thrashing, where code alternately writes styles and reads layout properties such as `offsetHeight`, forcing repeated synchronous layout; huge DOMs (tens of thousands of nodes) that make every style recalculation slow; synchronous `JSON.parse` of multi-megabyte responses; and third-party scripts doing their own work. The DevTools Performance panel shows long tasks as red-flagged blocks and attributes their time to functions, which is the starting point for every investigation ([[b3-devtools-performance]]).

> [!TIP] Give feedback before work
> If an action really must take 500 ms, show a visual response within one frame — a pressed state, a spinner — and then do the work in a later task. INP measures time to the *next paint*, so an immediate visual update is both better UX and a better metric.

## Worked example: a sluggish dashboard

A team reports that their analytics dashboard "feels slow". Field data shows LCP of 3.8 s and INP of 450 ms at the 75th percentile on mobile. The investigation and fixes illustrate how the five areas combine.

The LCP chain shows CSR: HTML, then a 900 kB bundle, then three API calls, then render. The team server-renders the summary cards (streaming SSR) and code-splits the chart library, which is only needed below the fold. LCP drops because the summary text is now in the HTML. A trace of slow interactions shows that changing the date filter re-renders a 10,000-row table synchronously, a 380 ms task. The table is virtualised so only ~40 rows render, and the filter update is wrapped in `startTransition` so the input stays responsive. A third-party session recording script is found to cost 120 ms at startup; it is moved to load after the page is idle. Finally, a CI budget of 250 kB of JavaScript for the route is added, and a RUM dashboard alerts if INP rises above 200 ms.

## In real systems

Large product teams typically set per-route budgets enforced in CI, collect field metrics with the `web-vitals` library into their analytics or observability platform, and review regressions weekly. E-commerce and media sites prioritise LCP and CLS because conversions and ad revenue depend on them; productivity apps prioritise INP and use workers and virtualisation heavily. Frameworks increasingly encode good defaults — automatic route splitting, image components that set dimensions and priority, streaming SSR — but defaults do not stop a team from adding a 300 kB dependency or a slow third-party tag; budgets and ownership do.

## Trade-offs and alternatives

Server rendering improves LCP but costs server CPU and still pays hydration. Aggressive code splitting reduces initial bytes but can create request waterfalls on navigation; prefetching likely next routes offsets that. Preloading helps one resource at the expense of others. Chunking work keeps input responsive but makes jobs finish later. Web workers free the main thread but cannot touch the DOM and add messaging overhead. Budgets add friction to every pull request, which is the intended effect but needs a clear exception process. Optimising for lab scores alone can miss what real users experience.

## Common mistakes

- **Optimising without measuring.** Teams minify further when the real problem is a late-discovered hero image. Trace the LCP chain and slow interactions first.
- **Lazy-loading the LCP image.** It delays the very metric you are trying to improve. Load it eagerly with high priority.
- **Images without dimensions.** They cause layout shift when they load. Always set `width`/`height` or `aspect-ratio`.
- **Treating SSR as free.** Paint gets earlier, but hydration can leave the page unresponsive. Measure INP and time to interactive after switching.
- **One giant bundle, or hundreds of tiny ones.** Both waste time. Split by route and by heavy feature.
- **Doing everything in the event handler.** Respond visually first; defer the rest.
- **Averages instead of percentiles.** The 75th percentile and device segments reveal the users who suffer.

## Interview perspective

Interviewers listen for whether performance is designed in rather than added. In the optimisations part of an answer, tie each technique to a metric: "SSR and a preloaded hero image for LCP, reserved slots for CLS, virtualisation and transitions for INP". Expect follow-ups such as "the page passes Lighthouse but users complain — why?" (field vs lab: slow devices, third parties, real interactions), "how do you stop it getting slow again?" (budgets in CI plus RUM with owners), and "a click takes 400 ms — walk me through finding the cause" (field INP attribution to find the interaction, a DevTools trace to find the long task, then remove, defer or split).

```quiz
Q: An interaction's handler runs for only 40 ms, yet INP for that interaction is 300 ms. What is the most likely explanation?
- [ ] INP measures network time for the click
- [x] The event waited behind another long task and/or the following style, layout and paint took a long time
- [ ] INP always adds a fixed 250 ms penalty
> INP is input delay + processing time + presentation delay. If a 200 ms task was running when the user clicked, the event waited for it, and a large DOM can make the next frame slow to render. Network time is not part of INP, and there is no fixed penalty.
```

```quiz
Q: A product page's LCP element is a hero image inserted by client-side JavaScript after an API call. Which change most directly improves LCP?
- [ ] Add `loading="lazy"` to the image
- [ ] Minify the CSS further
- [x] Render the `<img>` in the server HTML with `fetchpriority="high"` so the browser discovers it immediately
> The image is discovered late because it waits for the bundle and the API call. Putting it in the HTML with high priority removes those round trips. Lazy loading would delay it further, and minifying CSS barely touches the dependency chain.
```

```quiz
Q: Why do teams use both quantity budgets (kB per route) and field budgets (75th-percentile LCP/INP)?
- [ ] Quantity budgets are more accurate than field data
- [x] Quantity budgets give fast feedback in CI before merge, while field budgets confirm the real user experience after release
- [ ] Field budgets cannot be measured in production
> Kilobyte limits can be checked on every pull request but are only proxies. Field metrics are what users experience but arrive days later and are noisy. Combining them catches regressions early and verifies outcomes.
```

## Practice

1. For a news site, list each route and choose a rendering pattern, stating the metric each choice protects.
2. Take a page you know and write its LCP chain as a list of round trips. Which hint or rendering change removes the most?
3. Rewrite the `yield-demo.js` loop to use `scheduler.yield()` when available and fall back to `setTimeout`.
4. Design a budget table for a three-route app (home, search, checkout) with quantity, lab and field budgets, and decide who is alerted when each is broken.

## Quick revision {#quick-revision}

- Performance = controlling work: bytes, requests, CPU, layout, paint, and when the main thread is free.
- LCP ≤ 2.5 s, INP ≤ 200 ms, CLS ≤ 0.1, at the 75th percentile of real visits. INP replaced FID in March 2024.
- LCP chain: TTFB → discovery → download → render. Put the hero `<img>` in HTML, `fetchpriority="high"`, never lazy-load it.
- CLS: reserve space — dimensions, skeletons, ad slots, font fallbacks; shifts within 500 ms of input are excluded.
- Rendering per route: SSG/ISR for shared content, SSR/streaming for personalised SEO pages, CSR for logged-in apps, islands/RSC to cut hydration.
- Network: code split by route and heavy feature, tree shake, audit dependencies and third parties, preload sparingly, preconnect, Brotli, AVIF/WebP with `srcset`, hashed filenames cached immutable.
- Budgets: quantity (CI), lab timing, field (RUM); per route; owned; alerted.
- Main thread: long task > 50 ms; INP = input delay + processing + presentation. Fix by removing, deferring (`startTransition`), splitting (yield, `scheduler.yield()` in Chrome 129+) or moving (Web Workers).

## Key takeaways {#key-takeaways}

- Users experience loading, stability and responsiveness, not server time; LCP, CLS and INP turn those into constraints you can design against.
- The rendering pattern fixes the loading chain, so choose it per route and account for hydration cost.
- Send less JavaScript, discover critical resources early, and cache hashed assets forever.
- Interaction latency is mainly long tasks on the main thread: remove, defer, split or move the work.
- Budgets in CI plus field monitoring with owners keep performance from decaying.
