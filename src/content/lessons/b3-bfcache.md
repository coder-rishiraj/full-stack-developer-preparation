---
summary: The back/forward cache keeps a whole page alive in memory after you leave it, so Back and Forward can show it again instantly instead of reloading. You will learn how it works, how pages detect a restore, which features make a page ineligible, and how to test and fix eligibility.
difficulty: intermediate
minutes: 45
objectives:
  - Explain what the back/forward cache stores and how it differs from the HTTP cache
  - Detect bfcache restores with pageshow and event.persisted and update stale UI and analytics
  - Identify common bfcache blockers and replace them with eligible alternatives
  - Test eligibility with DevTools and measure it in the field with notRestoredReasons
---

## Introduction

Press Back on a typical website and watch what happens. Often the browser re-requests the page, re-parses
the HTML, re-runs every script, refetches data and redraws — a second or more of work to show something the
user saw a moment ago. Back and Forward are among the most common navigations on the web, so this cost adds
up.

The **back/forward cache (bfcache)** removes it. When the user navigates away, the browser can keep the
entire page — its DOM, its JavaScript heap, its scroll position, the state of every form field — in memory,
**frozen**. If the user comes back via Back or Forward, the browser unfreezes that same page and shows it.
No request, no parsing, no script execution: the restore is effectively instant.

Firefox and Safari have had a bfcache for many years; Chrome enabled it on desktop and Android in version 96.
The browser decides per navigation whether a page *may* be cached, and some features of a page make it
ineligible. A developer's job is to keep pages eligible and to handle the restore correctly.

## Before you start

- **Session history** — what Back and Forward traverse. See [[b3-history-stack]] and [[b3-spa-navigation]].
- **Page lifecycle events** — `pagehide`, `pageshow`, `freeze`, `resume`, and why `unload` is a problem. See
  [[b3-page-lifecycle]].
- **HTTP caching** — the network-level cache this is often confused with. See [[b3-http-caching]].

## The intuition

The **HTTP cache** is a filing cabinet of downloaded files: on Back, the browser can skip the network by
pulling the HTML and scripts out of the cabinet, but it still has to assemble the page again and run the
scripts. The **bfcache** is more like pausing a video: the page is stopped mid-frame and, on return,
continues from exactly where it was. Nothing is rebuilt.

The model below contrasts the two outcomes. It runs in Node and treats a page as one object:

```js title="restore-vs-reload.js"
// What a bfcache restore keeps versus what a reload rebuilds, modelled as plain objects.
let loads = 0;
function loadPage() {
  return {
    heap: { cartCount: 0, openedAt: `load #${++loads}` },
    scrollY: 0,
    listeners: ['pageshow'],
  };
}

let page = loadPage();
page.heap.cartCount = 3; // user interacted
page.scrollY = 1200;

// Navigating away with bfcache: the very same object is set aside, untouched.
const bfcache = page;
page = null;

// Back: the browser revives the stored object; scripts do not run again.
page = bfcache;
console.log('bfcache restore:', page.heap, 'scroll', page.scrollY);

// Back without bfcache: a fresh load, scripts start from scratch.
page = loadPage();
console.log('normal reload:  ', page.heap, 'scroll', page.scrollY);
```

```output
bfcache restore: { cartCount: 3, openedAt: 'load #1' } scroll 1200
normal reload:   { cartCount: 0, openedAt: 'load #2' } scroll 0
```

The restored page is the *same* page: the cart count of 3 and the 1,200-pixel scroll survive, and the
startup code did not run again. That is the source of both the speed and the bugs — anything that was true
when the user left is still on screen, even if it is no longer true.

## How it works

When a cross-document navigation starts, the browser checks whether the outgoing page is eligible. If it is:

1. It fires `pagehide` with `event.persisted === true` (and `visibilitychange` to hidden).
2. It **freezes** the page: no timers, no promise callbacks from network responses, no event handlers.
   Chromium fires `freeze` here.
3. It stores the page in memory, associated with its history entry, and loads the new page.

When the user traverses back to that entry and the page is still in the cache:

1. Chromium fires `resume`; the page's task queues start running again, so overdue timers fire.
2. The browser makes the page visible and fires `pageshow` with `event.persisted === true`.

```mermaid title="Leaving and returning with bfcache"
sequenceDiagram
  participant U as User
  participant B as Browser
  participant P as Page A
  U->>B: Click link to page B
  B->>P: pagehide (persisted true), freeze
  B->>B: Store page A in memory, load page B
  U->>B: Press Back
  B->>P: resume, then pageshow (persisted true)
  Note over P: Same DOM, heap and scroll as before
```

The cache is bounded. Browsers keep only a few pages per tab and evict them after a limited time (minutes,
not hours) or under memory pressure. Pages can also be **evicted** while cached — for example, Chromium
evicts a cached page if something tries to run script in it or if a feature it uses requires it. An evicted
page simply loads normally on Back.

Same-document navigations in a single-page application (SPA) never involve the bfcache: there is no
document change. The bfcache matters for an SPA when the user leaves it for another site and returns, and
for every navigation in a multi-page site.

## Detecting a restore

Because the page's startup code does not rerun, code that must run "every time the user sees this page"
cannot live only in startup. `pageshow` is the hook:

```js title="pageshow.js"
window.addEventListener('pageshow', (event) => {
  if (event.persisted) {
    // Restored from bfcache: the page was frozen; time has passed.
    sendPageView({ restoredFromBfcache: true });
    refreshCartBadge(); // the cart may have changed on another page
    if (sessionExpired()) location.reload();
  }
});

window.addEventListener('pagehide', (event) => {
  if (event.persisted) {
    // Entering bfcache: do not tear down state you will need on return.
  } else {
    // Really leaving: final cleanup.
  }
});
```

It needs a page and the app's helper functions, so it is not run here. `pageshow` fires on the first load
too, with `persisted` false, so check the flag. Three jobs are typical:

- **Analytics.** A restore does not reload the page, so a "page view" sent at startup is never sent for it.
  Send one on `persisted` pageshow, or your traffic numbers under-count Back navigations.
- **Stale data.** A cart badge, a "logged in as" header, a stock price: refresh anything that another
  page could have changed.
- **Security-sensitive pages.** If the user logged out on page B, Back must not show page A's private
  content from memory. Check the session on restore and reload or redirect. This is the safe alternative to
  making the page uncacheable.

You can also tell from Navigation Timing how a page arrived. For a normal back/forward load,
`performance.getEntriesByType('navigation')[0].type` is `'back_forward'`. A bfcache restore creates no
new navigation entry, which is why `pageshow` is the reliable signal.

## Back/forward cache blockers {#b3-bfcache-blockers}

A **bfcache blocker** is anything about a page that makes the browser refuse to put it in the back/forward
cache, or evict it later. Blockers exist because freezing and later resuming a page must not break
something: an open connection that another party expects to stay live, a script that expects to run on
exit, or a cross-window relationship that a frozen page cannot honour. The exact list differs between
browsers and changes between versions, so treat the following as the common ones and use the testing tools
below for the truth on your pages.

### The common blockers

**`unload` event listeners.** An `unload` handler promises "this code runs when the page is destroyed". A
cached page is not destroyed, so the promise cannot be kept. Chromium on desktop and Firefox treat any
`unload` listener — including one added by a third-party script — as a reason not to cache. Chrome is
phasing out `unload` entirely. Replace it with `pagehide` (which fires both when caching and when really
leaving) or with `visibilitychange`.

**`Cache-Control: no-store` on the main document.** `no-store` says "do not keep this response". Browsers
historically extended that to the whole page and refused to cache it in the bfcache; Chrome has been
relaxing this for some pages, but you should not count on it. Many sites send `no-store` by default on all
HTML out of caution. Use it only where the content must never be redisplayed from memory (banking
statements, for example), and use `private, no-cache` plus a session check on `pageshow` elsewhere.

**Open connections and locks.** Pages with an open `WebSocket` or WebRTC connection, or holding a Web Lock,
typically are not cached (or are evicted), because the other side expects a live peer. Close them on
`pagehide` and reopen on `pageshow`, as with the `freeze`/`resume` pattern in [[b3-freeze-resume]].

**Unfinished IndexedDB work.** A page in the middle of an IndexedDB transaction, or one whose open
connection blocks another tab's schema upgrade, can be blocked or evicted. Closing the connection on
`pagehide` avoids both.

**Opener relationships.** A page opened by `window.open()` from another page, or one that still holds a
reference to a window it opened, can be blocked in Chromium, because the other window may try to script it
while it is frozen. Using `rel="noopener"` for links to other tabs (the default for `target="_blank"` in
modern browsers) avoids the relationship. See [[b3-window-opener]].

**In-flight network requests and other features.** Outstanding `fetch` requests at the moment of
navigation, certain permissions-based APIs, and pages embedded in iframes that are themselves ineligible
can also block. Chromium lists dozens of reasons.

### A worked audit

The kinds of reasons above are exactly what an audit produces. This toy auditor runs in Node and reports
reasons in the style browsers do:

```js title="bfcache-audit.js"
// A toy audit that mirrors the kinds of reasons notRestoredReasons reports.
const checks = [
  ['unload-listener', (p) => p.listeners.includes('unload')],
  ['cache-control:no-store', (p) => /no-store/.test(p.headers['cache-control'] ?? '')],
  ['websocket', (p) => p.openConnections.includes('WebSocket')],
  ['opener-reference', (p) => p.hasOpener],
];

function audit(page) {
  const reasons = checks.filter(([, test]) => test(page)).map(([name]) => name);
  return reasons.length ? { eligible: false, reasons } : { eligible: true, reasons };
}

const before = {
  listeners: ['click', 'unload'],
  headers: { 'cache-control': 'private, no-store' },
  openConnections: ['WebSocket'],
  hasOpener: false,
};
const after = {
  listeners: ['click', 'pagehide'],
  headers: { 'cache-control': 'private, no-cache' },
  openConnections: [],
  hasOpener: false,
};
console.log('before:', audit(before));
console.log('after: ', audit(after));
```

```output
before: {
  eligible: false,
  reasons: [ 'unload-listener', 'cache-control:no-store', 'websocket' ]
}
after:  { eligible: true, reasons: [] }
```

The "after" page made three changes: it moved its exit code from `unload` to `pagehide`, swapped
`no-store` for `no-cache` (still revalidated on a normal load, but not forbidden from the bfcache), and
closes its WebSocket when hidden. Each fix keeps the behaviour the original code wanted while removing the
blocker. Note that a page often has several blockers at once; fixing one may reveal no improvement until
all are fixed.

### Testing and measuring

**In the lab**, Chrome DevTools has a panel under *Application → Back/forward cache*. Its "Test" button
navigates away and back and lists the reasons a page was not restored, split into ones you can fix, ones
pending browser support, and ones not actionable.

**In the field**, Chrome (since version 123) exposes `notRestoredReasons` on the navigation timing entry:

```js title="not-restored-reasons.js"
const [nav] = performance.getEntriesByType('navigation');
if (nav.type === 'back_forward' && nav.notRestoredReasons) {
  // Reasons the previous visit of this page was not kept in the bfcache.
  report(nav.notRestoredReasons.reasons.map((r) => r.reason));
}
```

This needs a browser, so it is not run here. It reports reasons for the page and its same-origin iframes;
reasons inside cross-origin iframes are deliberately masked. Logging these from real users shows which
blockers cost you the most restores, often a third-party script you did not know added an `unload` handler.

> [!TIP] Hit rate is a metric
> Track the share of back/forward navigations that were bfcache restores. Because restores are near-instant,
> raising that rate improves real-user loading metrics more cheaply than most optimisations.

## In real systems

Chrome's field data counts bfcache restores as page visits, so improving eligibility directly improves
the Core Web Vitals reported for a site ([[b3-core-web-vitals]]). Common real-world blockers are analytics
or A/B-testing snippets that register `unload`, server frameworks that send `Cache-Control: no-store` on
every HTML response, and chat widgets that hold a WebSocket. Fixing them is often configuration, not code.

## Trade-offs and alternatives

Keeping pages in memory costs RAM, which is why browsers limit the cache and evict aggressively on
low-memory devices. For pages that must never be shown from memory, `no-store` remains a valid choice; accept
the slower Back. For pages that only need fresh data, prefer eligibility plus a `pageshow` refresh.
Speculation rules and prerendering speed up *forward* navigations; the bfcache is the matching tool for
*backward* ones.

## Common mistakes

- **Sending page views only at startup.** Restores are missed. Send on `pageshow` with `persisted`.
- **Showing private data after logout.** Check the session on restore instead of relying on `no-store`
  everywhere.
- **Leaving `unload` handlers in place.** Including in third-party code; audit with DevTools.
- **Assuming `pageshow` means first load.** It fires on both; read `event.persisted`.
- **Tearing down state on `pagehide` unconditionally.** If `persisted` is true, the page may come back; keep
  what you need, release only connections.

## Interview perspective

**"What is the bfcache and how does it differ from the HTTP cache?"** The HTTP cache stores responses; the
bfcache stores a whole frozen page — DOM, heap, scroll — so restore skips parsing and script execution.

**"How would you make a page bfcache-friendly?"** Remove `unload`, avoid `no-store` on HTML unless required,
close connections on `pagehide`, use `noopener`, handle `pageshow` with `persisted` for analytics and stale
data, and verify with DevTools and `notRestoredReasons`.

```quiz
Q: A page counts page views with code at the top of its main script. Users often press Back to it. What does the bfcache do to the counts?
- [ ] Counts double, because the script runs on freeze and resume
- [x] Restores are not counted, because the script does not run again
- [ ] Nothing; the browser replays the startup script on restore
- [ ] The browser blocks the page from the bfcache because it has analytics
> A restored page is the same frozen page; its startup code already ran. Count restores in a `pageshow`
> listener when `event.persisted` is true.
```

```quiz
Q: Which change keeps a page's exit logic but removes a bfcache blocker in Chromium and Firefox?
- [ ] Moving the code from `unload` to `beforeunload`
- [x] Moving the code from `unload` to `pagehide`
- [ ] Adding `Cache-Control: no-store`
- [ ] Wrapping the `unload` listener in `try`/`catch`
> `pagehide` fires both when the page is cached and when it is truly discarded, and it does not block
> caching. `beforeunload` is meant for unsaved-changes prompts, and `no-store` adds a blocker.
```

## Practice

1. Add a `web-lock` check and an `opener-reference` page to `bfcache-audit.js`, then fix it.
2. Write a `pageshow` handler for an account page that reloads if the user has logged out since it was
   cached.
3. Open a site you work on, run the DevTools bfcache test, and classify each reason as fixable or not.

## Quick revision {#quick-revision}

- bfcache keeps a whole frozen page (DOM, heap, scroll) for instant Back/Forward; HTTP cache only keeps
  responses.
- Leaving: `pagehide` (persisted true), then `freeze` in Chromium. Returning: `resume`, then `pageshow`
  (persisted true).
- Startup code does not rerun on restore: use `pageshow` + `persisted` for analytics, stale data, session
  checks.
- Common blockers: `unload` listeners, `Cache-Control: no-store` HTML, open WebSocket/WebRTC/Web Locks,
  unfinished IndexedDB work, opener relationships. Lists vary by browser.
- Fix: `pagehide` instead of `unload`, `no-cache` instead of `no-store`, close connections on hide,
  `noopener`.
- Test with DevTools *Back/forward cache*; measure with `notRestoredReasons` (Chrome 123+).
- Cache is small and short-lived; evicted pages load normally.

## Key takeaways {#key-takeaways}

- The bfcache turns Back and Forward into near-instant restores of the exact page the user left.
- A restored page is stale by design: refresh what may have changed in `pageshow`.
- Eligibility is fragile and often broken by third-party code; audit it and measure it in the field.
- Replace `unload` and blanket `no-store` with lifecycle-friendly equivalents.
