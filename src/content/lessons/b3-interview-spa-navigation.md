---
summary: A single-page app replaces the browser's own navigation with JavaScript, which means it must re-create everything the browser used to do for free — URLs, history, scroll, focus, cancellation. The back/forward cache is the opposite trick, where the browser keeps a whole page alive in memory. You will learn how both work and how to make them cooperate.
difficulty: intermediate
minutes: 40
objectives:
  - Explain the difference between a document navigation and a same-document (SPA) navigation
  - Implement client-side routing with the History API and handle popstate correctly
  - List the jobs an SPA router must take over from the browser — scroll, focus, title, cancellation, server fallback
  - Explain what the back/forward cache stores, how pageshow/pagehide reveal it, and what makes a page ineligible
  - Debug a stale-state or "back button broke" bug in an interview scenario
---

## Introduction

When you click a normal link, the browser does a lot of work for you. It fetches a new HTML document, tears down the old page (its JavaScript heap, timers and listeners), builds a fresh DOM, puts the new URL in the address bar and the history list, restores or resets the scroll position, moves focus to the top of the document, and lets screen readers announce the new page title. This is a **document navigation** (also called a hard navigation).

A **single-page application (SPA)** skips all of that. It loads one HTML document, then intercepts link clicks, fetches data with JavaScript, rewrites part of the DOM and changes the URL with the History API. This is a **same-document navigation** (a soft navigation). It is faster, because the app shell, the JavaScript and its state survive. But every job the browser used to do is now the router's job, and forgetting any of them produces the classic SPA bugs: the back button does nothing, the new page opens scrolled to the middle, screen readers stay silent, or a slow old request overwrites the page the user moved to.

The **back/forward cache (bfcache)** is a separate browser feature that works in the other direction. When the user leaves a page with a document navigation, the browser may keep the *entire live page* — DOM, JavaScript heap, pending timers paused — in memory. If they press Back, the page is restored instantly instead of reloaded. It makes multi-page sites feel as fast as SPAs, but it surprises code that assumed "leaving the page" means "the page is destroyed".

## Before you start

- **The History API** — `history.pushState`, `replaceState`, `history.state`. See [[b3-history-api]].
- **The page lifecycle** — `visibilitychange`, `pagehide`, `pageshow`, freezing. See [[b3-page-lifecycle]].
- **Promises and `async`/`await`** — the routing example cancels requests with `AbortController`. See [[b1-event-loop]] for how async callbacks are scheduled.

## The intuition

Picture a book. A document navigation is closing one book and opening another: everything is fresh. An SPA is a loose-leaf binder where you swap pages in and out yourself — quick, but you must also update the table of contents (URL), remember where your bookmark was (scroll), and tell the person reading aloud that the chapter changed (focus and announcement). The bfcache is the librarian who, instead of reshelving the book you just put down, keeps it open on the desk in case you come back to it in a minute.

## Same-document navigation with the History API

`history.pushState(state, '', url)` adds a new entry to the session history and changes the URL **without** loading anything. `history.replaceState` does the same but replaces the current entry. Neither fires any event; your code that called them is expected to render the new view itself.

When the user presses Back or Forward between two entries that belong to the same document, the browser fires **`popstate`** on `window`, with `event.state` set to the state object you stored. The browser does not render anything; your router must read `location` and re-render.

```js title="router.js (browser, not run here)"
function render(path) {
  document.querySelector('main').innerHTML = views[path] ?? views['/404'];
  document.title = titles[path] ?? 'Not found';
}

// 1. Intercept same-origin link clicks
document.addEventListener('click', (event) => {
  const link = event.target.closest('a[href]');
  if (!link || link.origin !== location.origin) return;   // let external links work
  if (event.metaKey || event.ctrlKey || event.shiftKey) return; // new-tab clicks
  event.preventDefault();
  history.pushState({ scrollY: 0 }, '', link.pathname);
  render(link.pathname);
});

// 2. Back/forward between our own entries
window.addEventListener('popstate', () => render(location.pathname));

render(location.pathname);
```

The checks before `preventDefault` matter. Without the origin check, external links stop working; without the modifier-key check, Ctrl/Cmd-click no longer opens a new tab, which users notice immediately.

> [!MISTAKE] Expecting popstate after pushState
> `pushState` and `replaceState` never fire `popstate`. Code that renders only inside a `popstate` listener appears to "work on Back but not on click". Render explicitly after `pushState`.

### The Navigation API

The newer **Navigation API** (`window.navigation`) replaces the click-interception and `popstate` pair with one `navigate` event that fires for link clicks, form submissions, `back()`/`forward()` and programmatic navigations alike. You call `event.intercept({ handler })` to turn it into a same-document navigation, and the browser handles the URL update and, by default, scroll restoration and focus reset after your handler's promise settles. It shipped in Chromium 102; other engines added it later, so check current support before relying on it without a History API fallback. See [[b3-spa-navigation]] for its full surface.

## What the router must do that the browser used to

| Job | Hard navigation | What an SPA must do |
|---|---|---|
| URL and history | Automatic | `pushState` on navigate, render on `popstate` |
| Cancel the old page's work | Old page destroyed | Abort in-flight `fetch`es, clear timers, remove listeners |
| Scroll | Top for new pages, restored on Back | Scroll to top on push; restore saved position on pop |
| Focus and announcement | Focus resets, title announced | Move focus to the new `<h1>` or main region; update `document.title` |
| Deep links and reload | Server serves each URL | Server must return the app shell for every client route |
| Error pages | Server sends 404 | Render a not-found view; return a real 404 status from the server where possible |

### Cancellation: the latest navigation wins

The most common subtle SPA bug is a race. The user clicks *Products*, which is slow, then *Cart*, which is fast. The cart renders, then the products response arrives and overwrites it — the URL says `/cart` but the screen shows products. A document navigation could never do this, because the old page's requests died with it. In an SPA you must cancel them yourself:

```js title="latest-wins.js"
// Each navigation cancels the previous one, so a slow old response
// can never overwrite the page the user has already moved to.
let current = null;

function fakeFetch(path, ms, signal) {
  return new Promise((resolve, reject) => {
    const timer = setTimeout(() => resolve(`<h1>${path}</h1>`), ms);
    signal.addEventListener('abort', () => {
      clearTimeout(timer);
      reject(signal.reason);
    });
  });
}

async function navigate(path, ms) {
  current?.abort(new Error(`cancelled for ${path}`));
  const controller = new AbortController();
  current = controller;
  console.log('start', path);
  try {
    const html = await fakeFetch(path, ms, controller.signal);
    console.log('render', html);
  } catch (err) {
    console.log('skip', path, '-', err.message);
  }
}

navigate('/products', 300);   // slow
navigate('/cart', 100);       // user clicks again before it finishes
```

```output
start /products
start /cart
skip /products - cancelled for /cart
render <h1>/cart</h1>
```

`fakeFetch` stands in for `fetch(url, { signal })`, which rejects with an `AbortError` in the same way when its signal aborts. Starting `/cart` aborts the `/products` controller, so its promise rejects and the stale view is never rendered. React Router, Next.js and the Navigation API all implement this rule internally; the Navigation API even hands you `event.signal` for it.

### Scroll and focus

Browsers try to restore scroll on history traversal (`history.scrollRestoration` defaults to `'auto'`), but in an SPA the content often is not rendered yet when the browser restores, so the page jumps to the wrong place. Routers usually set `history.scrollRestoration = 'manual'`, save `scrollY` into the current entry with `replaceState` before navigating, and restore it after rendering on `popstate`.

For accessibility, move focus after each route change — typically to the new page's `<h1>` with `tabindex="-1"` — and update `document.title`. Without this, keyboard users stay focused on a link that may no longer exist and screen-reader users hear nothing.

## The back/forward cache

When a document navigation leaves a page, the browser may freeze it instead of destroying it: JavaScript execution stops, timers pause, and the full page stays in memory. On Back or Forward to that entry, the browser unfreezes it and shows it immediately — no network request, no parsing, no JavaScript re-execution. Chrome, Firefox and Safari all implement a bfcache. It applies to *document* navigations; SPA route changes inside one document do not use it, but the SPA as a whole can be bfcached when the user navigates to another site and comes back.

### Detecting a restore

Because the page is not reloaded, `DOMContentLoaded` and `load` do **not** fire again. The events that do fire are the lifecycle events:

```js title="bfcache-events.js (browser, not run here)"
window.addEventListener('pagehide', (event) => {
  // persisted: true means the browser is trying to keep this page in the bfcache
  console.log('pagehide, persisted =', event.persisted);
});

window.addEventListener('pageshow', (event) => {
  if (event.persisted) {
    // Restored from bfcache: the DOM is exactly as the user left it
    refreshCartCount();       // data may be stale
    analytics.pageView();     // count the "new" view yourself
  }
});
```

`pageshow` with `event.persisted === true` is your only signal that the user came back. Anything time-sensitive — a cart badge, a "logged in as" label, a countdown — may be minutes or hours old and should be refreshed there.

```mermaid title="Leaving and returning with the bfcache"
sequenceDiagram
  participant U as User
  participant B as Browser
  participant P as Page A
  U->>B: click link to page B
  B->>P: pagehide (persisted = true), freeze
  U->>B: press Back
  B->>P: unfreeze, pageshow (persisted = true)
  Note over P: no load event, no network request
```

### What blocks the bfcache

Browsers refuse to cache pages whose state could not safely be frozen or that asked not to be stored. Common reasons, with the details varying by browser:

- **`unload` event listeners.** The browser cannot run `unload` and then later revive the page, so Firefox and Chrome treat them as blockers (Chrome is also phasing out `unload` itself). Use `pagehide` or `visibilitychange` instead.
- **`Cache-Control: no-store`** on the main document has long blocked caching; Chrome has been relaxing this in limited cases, but treat it as a blocker.
- **Open connections** such as an active WebSocket or WebRTC connection, or an in-progress `fetch`/IndexedDB transaction at the moment of leaving.
- **`window.opener` references** — a page opened by another page that still holds a reference to it.

Chrome DevTools has an Application → Back/forward cache panel that runs a test navigation and lists the reasons a page was not restored ([[b3-devtools-application]]). In production, Chrome exposes `notRestoredReasons` on the navigation timing entry so RUM can collect them. See [[b3-bfcache]] for the full eligibility rules.

> [!TIP] Close connections on pagehide
> Close WebSockets in `pagehide` and reopen them in `pageshow` when `persisted` is true. The page becomes eligible and the user gets live data on return.

## How it works internally

A browser tab owns a session history: a list of entries, each with a URL, a state object, and a reference to a document. Several entries can share one document — that is exactly what `pushState` creates. Traversing between entries that share a document fires `popstate`; traversing to an entry with a different document triggers a document navigation, which the bfcache can short-circuit if it still holds that document.

The bfcache is bounded: browsers evict entries after a time limit or under memory pressure, and only keep a few pages per tab. A frozen page's tasks do not run, so a `setInterval` resumes from where it was when unfrozen; any `Date.now()` arithmetic will jump.

## Worked scenario: "Back button shows an empty cart"

An interviewer describes a multi-page shop: the user adds an item on the product page, goes to the cart, presses Back, and the product page's header badge still shows `0`.

Reasoning: the page did not reload — no network request in the Network panel, no `load` event — so it was restored from the bfcache with its old DOM. The fix is not to disable the bfcache (that makes every Back slower) but to listen for `pageshow` with `persisted` and re-read the cart, or use a `BroadcastChannel`/`storage` event to keep pages in sync. If the interviewer then says "it's an SPA", the analysis changes: a route change does not involve the bfcache at all, and the stale badge is a state-management bug — the component did not re-subscribe or re-fetch on `popstate`.

## Trade-offs and alternatives

SPAs give fast transitions and persistent state, at the cost of re-implementing navigation and shipping more JavaScript up front. Multi-page apps (MPAs) get correct history, scroll, focus and bfcache for free, and modern browsers narrow the speed gap with bfcache, prerendering via the Speculation Rules API (Chromium), and cross-document View Transitions. Many frameworks now mix both: server-rendered pages with client-side transitions where it matters.

## Common mistakes

- **Rendering only in `popstate`.** Pushes never fire it; render after `pushState` too.
- **No server fallback.** Reloading `/settings/profile` returns 404 because the server only knows `/index.html`. Configure the server or CDN to serve the shell for client routes.
- **Leaking work across routes.** Intervals, subscriptions and fetches started by an old view keep running. Tie them to an `AbortController` per route.
- **Using `unload` for analytics or cleanup.** It is unreliable on mobile and blocks the bfcache. Use `visibilitychange` (hidden) with `navigator.sendBeacon`.
- **Assuming `load` runs on every visit.** After a bfcache restore it does not; use `pageshow`.

## Interview perspective

**"What does `pushState` do and not do?"** It adds a history entry and changes the URL without a request or any event. The app must render; the server must be able to serve that URL on reload.

**"How do you know a page came from the bfcache?"** `pageshow` with `event.persisted === true`. `load` does not fire.

**"Why might your site not be using the bfcache?"** `unload` listeners (often from third-party scripts), `Cache-Control: no-store`, open connections at navigation time. Check DevTools' bfcache test and `notRestoredReasons`.

**Follow-up: "Does the bfcache help SPA route changes?"** No — those stay inside one document. It helps when the user leaves the SPA and comes back.

## Practice

1. Extend the latest-wins example so `navigate` also calls `history.pushState` (stub it in Node with a plain object) and logs the final URL.
2. Write the `pagehide`/`pageshow` pair for a page with a WebSocket so the page stays bfcache-eligible.
3. List three things your current project's router does on navigation, and one it does not do from the table above.

```quiz
Q: A user clicks an SPA link that calls `history.pushState`. Which event fires as a result?
- [ ] `popstate`
- [ ] `hashchange`
- [x] None — the app must render the new view itself
- [ ] `pageshow`
> `pushState` changes the URL and history silently. `popstate` fires only on traversal (Back/Forward) between same-document entries, `hashchange` only when the fragment changes by navigation, and `pageshow` belongs to document loads and bfcache restores.
```

```quiz
Q: After pressing Back, a page shows stale data and the Network panel shows no request for it. What happened and what is the right fix?
- [ ] The service worker served a cached copy; unregister it
- [x] The page was restored from the bfcache; refresh the data in a `pageshow` handler when `event.persisted` is true
- [ ] The `load` event failed; add a retry
- [ ] Add an `unload` listener to clear the data
> A bfcache restore revives the frozen page without any request and without `load`. Refreshing in `pageshow` keeps the instant restore. Adding `unload` would disable the bfcache entirely, making every Back slower.
```

## Quick revision {#quick-revision}

- Document navigation: new document, browser handles URL, scroll, focus, cleanup. Same-document (SPA): the router does all of it.
- `pushState`/`replaceState` change URL + history, fire no event; `popstate` fires on Back/Forward between same-document entries with `event.state`.
- Router duties: intercept same-origin clicks (respect modifier keys), render, cancel stale work (`AbortController`, latest wins), scroll (`scrollRestoration = 'manual'` + saved position), focus and title, server fallback for deep links.
- Navigation API: one `navigate` event, `event.intercept()`, `event.signal`; Chromium 102+, newer elsewhere.
- bfcache: frozen live page kept in memory on document navigation; restore fires `pageshow` with `persisted: true`, no `load`.
- Blockers: `unload` listeners, `Cache-Control: no-store`, open WebSocket/WebRTC/in-flight work, opener references; debug via DevTools Application panel and `notRestoredReasons`.
- Use `pagehide`/`visibilitychange` + `sendBeacon`, never `unload`.

## Key takeaways {#key-takeaways}

- An SPA trades the browser's built-in navigation for speed and must rebuild history, scroll, focus and cancellation itself.
- `pushState` never fires `popstate`; render explicitly after pushing.
- Stale responses overwriting new routes is a race; abort the previous navigation's work.
- The bfcache freezes and revives whole pages, so "leaving" does not mean "destroyed".
- `pageshow` with `persisted` is where restored pages refresh time-sensitive data.
- Avoiding `unload` is the single biggest step to bfcache eligibility.
