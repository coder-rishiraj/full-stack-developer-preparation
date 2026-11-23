---
summary: A hard navigation loads a new document; a soft navigation changes the URL and content inside the document you already have. You will learn exactly what each one does and costs, how they affect memory, performance metrics, analytics and accessibility, and how to choose between them.
difficulty: intermediate
minutes: 40
objectives:
  - Explain step by step what the browser does in a hard navigation and what a soft navigation skips
  - Compare the two on speed, memory, state, measurement and resilience
  - Diagnose memory leaks and stale state that build up across soft navigations
  - Explain why Core Web Vitals and Navigation Timing mostly see hard navigations
  - Choose a navigation model for a page or app and know when a framework falls back to a hard navigation
---

## Introduction

Every time a user moves from one screen of a website to another, one of two very different things happens.

In a **hard navigation**, the browser loads a new document. It requests the URL, receives HTML, discards
the old page (or freezes it into the back/forward cache), and builds the new page from nothing. This is what
a plain `<a href>` does on a classic multi-page site, what typing in the address bar does, and what
`location.assign()` does.

In a **soft navigation**, the page's own JavaScript changes the URL with the History API and replaces part
of the DOM. The document, its JavaScript heap and its open connections all stay. This is what clicking a
`<Link>` in a React, Vue or Angular app normally does.

Neither is better in all cases. Soft navigations are faster once the app is loaded, but they hand the app
responsibilities the browser used to have, and they make the app's memory and correctness depend on how well
every screen cleans up after itself. Engineers who understand the difference can explain why an app's
metrics look odd, why it slows down after an hour, and why a framework sometimes "randomly" does a full reload.

## Before you start

- **SPA navigation** — `pushState`, `popstate` and client-side routing. See [[b3-spa-navigation]].
- **Page lifecycle** — `pagehide`, `pageshow` and the back/forward cache. See [[b3-page-lifecycle]] and
  [[b3-bfcache]].
- **Core Web Vitals** — LCP, CLS and INP at a high level. See [[b3-core-web-vitals]].

## The intuition

A hard navigation is moving to a new house: you pack nothing, the new house is fully furnished by the server,
and whatever mess was in the old house is gone. A soft navigation is rearranging the furniture in the house
you are in: much quicker, but if you forget to throw things out, rubbish accumulates room by room, and the
removal men (the browser) are never called.

## What each navigation does

| Step | Hard navigation | Soft navigation |
|---|---|---|
| URL change | Browser, after response commits | App, via `pushState` |
| Network | Request for the HTML document (maybe served from HTTP cache) | Only the data or code the app asks for |
| Old page | Discarded, or frozen in bfcache | Stays; the app removes old DOM |
| JavaScript | New heap; all scripts parse and run again | Same heap; module state, caches, sockets persist |
| Rendering | Blank-to-painted, with the browser deciding when to show the new page | App swaps DOM; can animate or keep showing old content |
| Scroll, focus, title announcement | Browser resets them | App must do them |
| Loading indicator | Browser's | App's own |
| Navigation Timing entry, Largest Contentful Paint | New ones for the new page | None |
| Back/Forward | Cross-document traversal (possibly bfcache) | `popstate` handled by the app |

Reading the table as two stories makes the trade clear. A hard navigation repeats work — the HTML, the
framework bootstrap, the data — but gets a clean slate for free. A soft navigation repeats nothing it does
not need, but nothing is ever reset unless the app resets it.

## Where the speed difference comes from

On a soft navigation, the code for the whole app (or at least the next route, if code-split) is already
parsed and compiled, shared layout such as headers and sidebars stays mounted, and data that is already in a
client cache needs no request. Only the changed part of the page renders. That is why an in-app
transition can be a few dozen milliseconds while a cold hard navigation to the same screen takes seconds on a
slow phone.

But hard navigations are not fixed at "slow". HTTP caching makes repeat HTML and assets cheap
([[b3-http-caching]]); the bfcache makes Back and Forward instant; streaming server rendering gets useful
pixels on screen before the whole document arrives; and in Chromium, **speculation rules** let a page ask
the browser to prefetch or fully **prerender** likely next pages, so a hard navigation can activate a page
that was already built in the background. A well-built multi-page site can feel close to an SPA without
carrying its runtime.

## What builds up across soft navigations

Because the document lives for the whole visit, anything a screen registers globally outlives the screen
unless it is removed. The following model runs in Node and shows the most common case — a subscription to an
app-wide event bus:

```js title="leak-across-navs.js"
// A long-lived app-wide event bus: it survives every soft navigation.
const bus = { handlers: new Set(), emit(msg) { for (const h of this.handlers) h(msg); } };

function mountCartView({ cleanup }) {
  const onUpdate = () => {}; // would re-render the cart badge
  bus.handlers.add(onUpdate);
  // Returning a teardown is the whole fix; the leaky version forgets to call it.
  return cleanup ? () => bus.handlers.delete(onUpdate) : () => {};
}

for (const cleanup of [false, true]) {
  bus.handlers.clear();
  let unmount = () => {};
  for (let nav = 0; nav < 50; nav++) {
    unmount(); // leaving the previous route
    unmount = mountCartView({ cleanup });
  }
  console.log(`cleanup=${cleanup}: handlers registered = ${bus.handlers.size}`);
}
```

```output
cleanup=false: handlers registered = 50
cleanup=true: handlers registered = 1
```

Without teardown, fifty visits to the cart leave fifty handlers, each keeping its closure — and whatever DOM
and data that closure references — alive. Every future `emit` calls all fifty. In a multi-page site the
same bug would be harmless, because each hard navigation throws the heap away. The same applies to
`window` listeners, `setInterval` timers, `ResizeObserver`/`IntersectionObserver` instances, open
WebSockets and module-level caches that grow without a limit. Framework effects with cleanup functions
(React's `useEffect` return value, for example) exist precisely for this.

Stale state is the other build-up. A value computed at startup — the user's permissions, the feature flags,
the deployed app version — is never recomputed in an SPA unless the app does it. That leads to **version
skew**: a tab opened yesterday runs yesterday's JavaScript against today's server. Frameworks handle this
by detecting a new deployment (for instance, a missing code chunk or a version header) and turning the next
navigation into a hard one.

## How measurement sees each one

Browser performance APIs were designed around documents:

- **Navigation Timing** (`performance.getEntriesByType('navigation')`) has exactly one entry per document.
  Soft navigations create none.
- **Largest Contentful Paint (LCP)** is measured once, for the initial load. A soft navigation does not
  produce a new LCP, however slow the new screen was.
- **Cumulative Layout Shift (CLS)** and **Interaction to Next Paint (INP)** are measured over the whole
  lifetime of the document. In an SPA, shifts and slow interactions from every screen are attributed to the
  URL the session started on.

So a team that moves from a multi-page site to an SPA often sees LCP "improve" (fewer loads are measured)
while CLS and INP get attributed to the landing page. Neither number describes the in-app transitions users
actually wait for. To measure those, apps record their own timings: mark the click, wait until the new
screen's content has painted, and report the difference with `performance.mark()` and
`performance.measure()` ([[b3-performance-api]]). Chrome has been experimenting with a **Soft Navigations
API** that detects soft navigations heuristically — a user interaction that leads to a URL change and a
DOM change that paints — and reports per-navigation paint timings; at the time of writing it is
experimental and not on by default.

Analytics have the same issue. A tag that sends a page view when the document loads sees one page view per
SPA session. Routers therefore fire a page view on every route change, and must also handle bfcache
restores (`pageshow` with `persisted`), which create no new load.

## Correctness and accessibility

The browser's built-in duties on a hard navigation — reset scroll, move focus to the document start,
announce the new title to screen readers, show progress — are all skipped on a soft navigation. If the app
does not replace them, keyboard and screen-reader users experience a click that "does nothing". Moving focus
to the new page heading and updating `document.title` are the minimum; see [[b3-focus-management]] and
[[b3-scroll-restoration]].

Hard navigations also give **resilience**. If an error leaves the SPA in a broken state, the next hard
navigation recovers; a soft navigation carries the broken state forward. That is why error boundaries in
frameworks often offer "reload" as the recovery action.

## Visual transitions

Soft navigations made animated transitions between screens possible, because the old and new DOM exist at the
same moment. The **View Transitions API** now standardises them: `document.startViewTransition()` for
same-document (soft) navigations, available in Chromium since version 111 and since added to other
engines, and a CSS opt-in (`@view-transition { navigation: auto; }`) for same-origin cross-document (hard)
navigations, available in Chromium since version 126. Cross-document view transitions remove one of the
historical reasons to build an SPA.

## When frameworks choose a hard navigation

Even in SPA frameworks, some navigations are deliberately hard:

- links to other origins, or to pages outside the app (a plain `<a>` the router does not own);
- navigations a framework cannot perform softly, such as moving between parts of an app with different root
  layouts in the Next.js App Router;
- recovering from a version mismatch or a fatal error;
- form posts or logins where the server must set cookies and redirect, and a clean slate is wanted.

Knowing these rules turns "why did it reload?" from a mystery into a lookup.

## Choosing

| Situation | Leaning |
|---|---|
| Content sites, documentation, e-commerce product pages, landing pages | Hard navigations with good caching, bfcache eligibility and prerendering |
| Long-lived, highly interactive tools (editors, dashboards, mail, chat) | Soft navigations |
| Mixed apps | Server-rendered pages with soft navigations inside an app section, hard navigations between sections |
| Must work without JavaScript | Hard navigations; soft as progressive enhancement |

Many modern frameworks blur the line: they render on the server for the first, hard navigation and then
switch to soft navigations that fetch server-rendered payloads for the next route.

## Common mistakes

- **Assuming soft is always faster.** The first visit pays for the whole app runtime; a lean hard
  navigation with prerendering can beat it.
- **No cleanup on route change.** Listeners, timers and observers leak, and the app slows over a long session.
- **Trusting LCP after an SPA migration.** It measures only the first load; instrument route transitions.
- **One page view per session.** Fire analytics on each route change and on bfcache restores.
- **Forgetting focus and title.** Screen-reader users do not learn that anything happened.
- **Using `location.href = ...` for in-app links.** That is a hard navigation and throws away app state.

## Interview perspective

**"What is the difference between a hard and a soft navigation?"** A new document versus a URL and DOM
change inside the existing one. Follow with what each costs and what the soft one must re-implement.

**"Our SPA gets slower the longer it is open. Why?"** State and listeners persist across soft navigations;
explain leaks from missing cleanup and how to find them with heap snapshots taken after repeated navigation.

**"Why do our Core Web Vitals not reflect in-app transitions?"** LCP and Navigation Timing are per document;
CLS and INP accumulate across the document's life. Describe custom marks and the experimental soft
navigation measurement.

```quiz
Q: An SPA team notices LCP improved after the migration but users complain screens feel slow. What is the most likely explanation?
- [ ] LCP is measured on every route change and the routes are fast
- [x] LCP is measured only for the initial document load, so slow in-app transitions are not in that number
- [ ] Soft navigations always have a better LCP than hard navigations
- [ ] The browser cached LCP from the old multi-page site
> LCP belongs to a document. Soft navigations create no new LCP entry, so the slow transitions users feel
> are invisible to it. Measure them with your own marks between the click and the new content's paint.
```

```quiz
Q: Why does a missing `removeEventListener` matter more in an SPA than in a multi-page site?
- [ ] Multi-page sites cannot use event listeners on `window`
- [ ] The browser removes listeners automatically on `pushState`
- [x] The document survives soft navigations, so every leaked listener and its closure accumulate
- [ ] SPAs run listeners on a separate thread
> A hard navigation discards the old heap, cleaning up everything. A soft navigation keeps the heap, so a
> listener added on each visit to a screen piles up until the tab is closed.
```

## Practice

1. Modify `leak-across-navs.js` so that `onUpdate` captures a 1 MB array, run the leaky version, and
   use `process.memoryUsage().heapUsed` to observe the growth.
2. Write the instrumentation for one route transition with `performance.mark()` at click and after the new
   content renders, and report the measure.
3. For a site you know, classify each main section as better served by hard or soft navigation and justify it.

## Quick revision {#quick-revision}

- Hard: new document, new heap, browser handles scroll, focus, title and progress; may use bfcache.
- Soft: `pushState` plus DOM swap; same heap, sockets and caches; the app handles everything.
- Soft is faster after the app has loaded; hard can be made fast with HTTP cache, bfcache, streaming and
  speculation-rules prerendering (Chromium).
- Soft navigations accumulate leaks and stale state (listeners, timers, observers, version skew).
- Navigation Timing and LCP are per document; CLS and INP accumulate over the document's life; soft
  navigation measurement is experimental in Chrome.
- Analytics must fire per route change and on bfcache restore.
- View Transitions: same-document (Chromium 111+) and cross-document (Chromium 126+).
- Frameworks fall back to hard navigations for external links, incompatible layouts, version skew and errors.

## Key takeaways {#key-takeaways}

- The real difference is whether the document — and everything in its heap — survives.
- Soft navigation trades browser-provided cleanup and accessibility for speed; the app must pay that back.
- Most browser metrics see documents, not routes; instrument soft transitions yourself.
- Pick the model per section of a product, and know the cases where frameworks switch to hard navigation.
