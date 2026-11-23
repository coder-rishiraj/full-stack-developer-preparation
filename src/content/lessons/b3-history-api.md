---
summary: The History API lets a page change its URL and add Back-button entries without loading a new document, and tells the page when the user moves between those entries. You will learn pushState and replaceState, the popstate and hashchange events, and how they combine into a working client-side router.
difficulty: intermediate
minutes: 45
objectives:
  - Use pushState and replaceState and explain exactly what each changes and what it does not
  - Explain when popstate fires, when it does not, and what event.state contains
  - Compare hashchange-based and pushState-based routing and choose between them
  - Implement a minimal client-side router that supports links, Back and Forward
  - Debug common router bugs such as missing popstate handling and 404s on refresh
---

## Introduction

A traditional website loads a new HTML document for every page. A single-page application (SPA) loads one document and swaps content with JavaScript. That creates a problem: if the content changes but the URL does not, the user cannot bookmark the view, share a link to it, or use the Back button to undo a step. The app would feel broken.

The **History API** solves this. It is the part of the [[b3-history|history object]] that lets script:

1. create a new session history entry with a new URL, without loading anything (`pushState`);
2. rewrite the current entry's URL and data (`replaceState`);
3. find out when the user moves between such entries with Back or Forward (the `popstate` event).

Before `pushState` existed (it arrived with HTML5, around 2010–2012), SPAs used the only part of the URL that could change without a reload: the fragment after `#`. The `hashchange` event announced those changes. Both techniques are still in use, so this lesson covers both, then puts them together into a small router of the kind React Router's `BrowserRouter` and `HashRouter` implement.

The browser examples in this lesson need a real page with a URL bar, so they were not run for the lesson; the described results follow the HTML specification and current browser behaviour.

## Before you start

- [[b3-history]] — the session history list, `history.state`, and why `back()` is asynchronous. This lesson assumes that model.
- [[b3-url-components]] — path, query and fragment, since the API changes some parts and not others.
- [[b3-dom-events]] — registering listeners with `addEventListener`.
- [[b3-location]] — `location` is the other way to change the URL, and it *does* load pages.

## The intuition

Recall the model from [[b3-history-stack]]: a list of entries and a cursor. A normal link click both adds an entry and loads a document for it. `pushState` does only the first half: it adds an entry whose URL is new but whose "document" is the same page that is already showing. It is like writing a new index card that says "same page, but showing product 42".

Because no new document loads, the page is responsible for making the screen match the URL — both when it calls `pushState` and when the user later moves to that entry with Back or Forward. The browser's part of the deal is to keep the URL bar, the list and `history.state` in step, and to fire `popstate` so the page knows it must re-render.

## pushState / replaceState {#b3-pushstate-replacestate}

`history.pushState()` adds a new entry to the session history for the current document; `history.replaceState()` overwrites the current entry. Neither one loads a page, fetches anything or fires any event. They have the same signature:

```js title="signatures.js"
history.pushState(state, unused, url);    // add an entry after the current one
history.replaceState(state, unused, url); // overwrite the current entry
```

- **`state`** is any value the structured clone algorithm can copy: objects, arrays, `Map`, `Set`, `Date`, typed arrays, and so on. It is stored on the entry and returned by `history.state` and `event.state` later. Pass `null` if you have nothing to store.
- **`unused`** was originally a title. No browser uses it; pass an empty string. (Safari once did, so old code sometimes passes a real title. It does nothing today.)
- **`url`** is optional. It may be absolute or relative to the current URL. If omitted, the entry keeps the current URL.

After `history.pushState({ id: 42 }, '', '/products/42')` on `https://shop.example/products`:

- The address bar shows `https://shop.example/products/42`, and `location.pathname` is `/products/42` immediately (unlike `history.back()`, these methods take effect synchronously).
- `history.length` grows by one (minus any forward entries that were discarded — `pushState` truncates forward history like any navigation).
- `history.state` returns a copy of `{ id: 42 }`.
- Nothing else happens. The page content is unchanged, no request is sent, and **no `popstate` fires**. Your code must render product 42 itself.

`replaceState` has the same effects except that `history.length` does not change and no entry is added: the current entry is updated in place.

### The same-origin rule

The new URL must have the same origin (scheme, host and port) as the current document. `pushState(null, '', 'https://evil.example/login')` throws a `SecurityError` `DOMException`. Without this rule, any page could make the address bar display another site's URL while showing its own content — a perfect phishing tool. Within your origin you may change the path, query and fragment freely.

### State is copied, and must be cloneable

The browser serialises `state` when you call the method, so later changes to your object do not affect the entry, and values that cannot be cloned throw. `structuredClone` uses the same algorithm, so this Node program shows what survives:

```js title="state-cloning.js"
// history.pushState stores state with the same algorithm as structuredClone.
const state = { page: 2, filters: new Set(['red']), savedAt: new Date(0) };
const copy = structuredClone(state);
console.log(copy.filters.has('red'), copy.savedAt instanceof Date);
console.log(copy === state);

try {
  structuredClone({ onSave: () => {} });
} catch (err) {
  console.log(err.name);
}
```

```output
true true
false
DataCloneError
```

A `Set` and a `Date` come back as real `Set` and `Date` objects, but as a different object from the original. A function cannot be cloned, so `pushState` with a function inside `state` throws `DataCloneError` in the browser too. Browsers also limit the serialised size (Firefox documents a limit of 16 MiB), so store identifiers and small UI state — a selected tab, a scroll offset, a form draft key — and keep large data in memory or storage keyed by them.

State also survives things you might not expect: it is saved with the session, so it is still there after a reload of that entry and often after the browser restores a crashed session. That makes it a good home for "where was I" information, but never for secrets.

### Choosing between them

Use `pushState` when the user did something they would expect Back to undo: opened a product, moved to step 2, switched to another top-level tab of the UI. Use `replaceState` when the URL should reflect the screen but Back should *not* stop at each change: typing in a search box that updates `?q=`, adjusting a filter slider, normalising a URL on load (adding a missing trailing slash, removing a tracking parameter), or saving scroll position into the current entry before leaving it.

```js title="search-box.js"
// Keep ?q= in sync while typing, without creating one entry per keystroke.
const input = document.querySelector('#search');
input.addEventListener('input', () => {
  const url = new URL(location.href);
  url.searchParams.set('q', input.value);
  history.replaceState(history.state, '', url);
});
```

Passing `history.state` keeps whatever was already stored on the entry; passing `null` would erase it. Calling the methods many times per second is discouraged — browsers rate-limit them (Safari, for example, throws a `SecurityError` after about 100 calls in 30 seconds, while others ignore excess calls), so debounce updates driven by scrolling or dragging.

## popstate Event {#b3-popstate-event}

`popstate` is the event the browser fires on `window` when the current session history entry changes because of a **traversal** between two entries that belong to the **same document**. It is the signal a single-page app uses to respond to the Back and Forward buttons.

```js title="popstate-listener.js"
window.addEventListener('popstate', (event) => {
  // The URL and history.state already describe the entry we arrived at.
  console.log('now at', location.pathname, 'with state', event.state);
  render(location.pathname); // the app's own function that draws the view
});
```

`event.state` is a copy of the arrived-at entry's state, the same value as `history.state` at that moment. For an entry the page did not create with `pushState` (for example the original page load), it is `null`, so handlers must cope with `null`.

### When it fires and when it does not

This is the part interviewers and bug reports focus on.

| Action | `popstate` fires? |
|---|---|
| `history.pushState()` or `history.replaceState()` | No |
| User presses Back/Forward between two `pushState` entries of this page | Yes |
| `history.back()`, `forward()`, `go(n)` to a same-document entry | Yes (asynchronously, after the traversal) |
| Clicking `<a href="#faq">` or setting `location.hash` | Yes, and `hashchange` fires after it |
| Back/Forward to a different document (a real page load) | No; the new page loads instead |
| Initial page load | No in current browsers (older Chrome and Safari fired one on load) |

The first row is the source of the most common router bug. Since `pushState` fires nothing, a router must render immediately after calling it *and* render in its `popstate` handler. Code that only renders in `popstate` shows a stale screen after every link click.

The last row matters for old code: Chrome before version 34 and older Safari fired `popstate` on every page load, so code from that era often contains guards such as "ignore the first popstate". Those guards are unnecessary now, and can swallow a real event.

### Restoring more than the URL

Because `event.state` comes back with the entry, it is the place to keep what the URL cannot hold. A product list might store the scroll offset and the number of loaded pages, so Back restores the exact position:

```js title="restore-list.js"
history.scrollRestoration = 'manual'; // the list renders async; restore ourselves

function leaveList() {
  // Save where we are on the *current* entry before pushing the next one.
  history.replaceState({ scrollY: window.scrollY, pages: loadedPages }, '');
}

window.addEventListener('popstate', async (event) => {
  if (location.pathname === '/products' && event.state) {
    await loadPages(event.state.pages);  // re-fetch the same amount of data
    window.scrollTo(0, event.state.scrollY);
  }
});
```

## hashchange Event {#b3-hashchange-event}

`hashchange` is the event fired on `window` when the **fragment** of the URL (the part from `#` onwards) changes through a fragment navigation. It predates the History API and is what hash-based routers such as React Router's `HashRouter` ([[b4-hash-router]]) rely on.

Changing only the fragment never loads a new document, because the fragment is not sent to the server; it identifies a place *within* the page. Originally it was used to scroll to an element with a matching `id`. Developers realised it was also a URL change that adds a history entry and needs no server support, so `#/products/42` became an early way to give SPA views their own URLs.

The event is a `HashChangeEvent` with two string properties, `oldURL` and `newURL`, both full URLs:

```js title="hash-router.js"
function renderFromHash() {
  const route = location.hash.slice(1) || '/'; // '#/cart' -> '/cart'
  document.querySelector('#app').textContent = `Route: ${route}`;
}

window.addEventListener('hashchange', (event) => {
  console.log('from', event.oldURL, 'to', event.newURL);
  renderFromHash();
});
renderFromHash(); // hashchange does not fire on the initial load
```

It fires when the user clicks `<a href="#/cart">`, when script sets `location.hash = '/cart'` or `location.href` to a URL differing only in the fragment, when the user edits just the fragment in the address bar, and when Back or Forward moves between entries that differ only in their fragment. In those traversals, `popstate` fires first, then `hashchange`.

It does **not** fire when `pushState` or `replaceState` changes the fragment, because those methods never fire events. It does not fire when the new fragment equals the current one either: setting `location.hash` to its current value is not a fragment change and adds no entry.

| | Hash routing | `pushState` routing |
|---|---|---|
| URL look | `/#/products/42` | `/products/42` |
| Server setup | None: the server only ever sees `/` | Server must return the app's HTML for every app path |
| Event to listen to | `hashchange` | `popstate` (plus render after your own `pushState`) |
| Fragment for in-page anchors | Taken by the router | Still available |
| Server-side rendering and SEO | Server cannot see the route | Server sees the full path |

Hash routing remains useful where you cannot configure the server: files opened from disk, some static hosts, embedded webviews. For public websites, `pushState` routing gives clean URLs and works with server rendering.

## Worked example: a minimal router

The program below is a complete single page that routes with `pushState`. Save it as an HTML file and serve it from a local server whose fallback returns this file for every path (opening it with `file://` makes `pushState` fail in some browsers because the origin is opaque). It was not run for this lesson.

```html title="index.html"
<!doctype html>
<nav>
  <a href="/" data-link>Home</a>
  <a href="/products" data-link>Products</a>
  <a href="/about" data-link>About</a>
</nav>
<main id="app"></main>
<script>
  const routes = {
    '/': () => '<h1>Home</h1>',
    '/products': () => '<h1>Products</h1>',
    '/about': () => '<h1>About</h1>',
  };

  function render() {
    const view = routes[location.pathname] ?? (() => '<h1>Not found</h1>');
    document.querySelector('#app').innerHTML = view();
  }

  function navigate(path) {
    if (path === location.pathname) return;   // avoid duplicate entries
    history.pushState({ path }, '', path);
    render();                                 // pushState fires no event
  }

  document.addEventListener('click', (event) => {
    const link = event.target.closest('a[data-link]');
    // Let the browser handle modified clicks (new tab, new window).
    if (!link || event.metaKey || event.ctrlKey || event.shiftKey) return;
    event.preventDefault();
    navigate(new URL(link.href).pathname);
  });

  window.addEventListener('popstate', render); // Back and Forward
  render();                                    // initial URL
</script>
```

Walk through a session. On load, `render()` draws the view for whatever path the server returned the page at. Clicking "Products" is intercepted: `preventDefault()` stops the real navigation, `pushState` adds `/products` to the history, and `render()` draws it. Clicking "About" does the same. Pressing Back now makes the browser move the cursor to the `/products` entry, update the URL bar, and fire `popstate`; the handler reads `location.pathname` and draws Products. No request was made at any point after the first load.

```mermaid title="Who does what in a pushState router"
sequenceDiagram
  participant U as User
  participant P as Page script
  participant B as Browser
  U->>P: click /products
  P->>B: pushState(state, '', '/products')
  P->>P: render()
  U->>B: press Back
  B->>B: move to previous entry, update URL
  B->>P: popstate (event.state)
  P->>P: render()
```

Two edge cases matter in production. If the user refreshes on `/about`, the browser requests `/about` from the server; without the fallback rule it gets a 404. And the modifier-key check keeps Ctrl+click and Cmd+click opening new tabs, which users expect from links.

## In real systems

React Router's `BrowserRouter` ([[b4-browser-router]]) is a polished version of the example: it wraps `pushState`/`replaceState` in `navigate()`, re-renders on `popstate`, blocks navigation for unsaved forms, and manages scroll restoration. The Next.js App Router ([[b4-next-app-router]]) also uses `pushState` for its soft navigations. Analytics tools record SPA page views by listening for `popstate` and wrapping `history.pushState`, since no page load happens.

The newer **Navigation API** (`window.navigation`) replaces this pattern with a single `navigate` event that fires for link clicks, form submissions, `pushState`-style navigations and traversals alike, which a router can intercept. It shipped first in Chromium (version 102) and has since been adopted by other engines; check current support before depending on it. The History API remains the universally available base.

## Common mistakes

- **Rendering only in `popstate`.** `pushState` fires nothing, so the first navigation never updates the screen. Render after calling it.
- **Expecting `popstate` on page load.** Modern browsers do not fire it; render the initial URL directly.
- **Storing non-cloneable or large values in state.** Functions, DOM nodes and class instances with behaviour either throw or lose their prototype. Store plain data or IDs.
- **No server fallback.** Deep links and refreshes return 404 unless every app path serves the SPA's HTML.
- **`replaceState(null, …)` wiping data.** Pass `history.state` when you only want to change the URL.
- **Listening for `hashchange` after `pushState` changed the hash.** It does not fire; the methods never dispatch events.

## Interview perspective

**"Does `pushState` trigger `popstate`?"** No. Neither method fires any event; `popstate` comes only from traversals between same-document entries. A good answer then explains the consequence for routers.

**"Why must the URL passed to `pushState` be same-origin?"** To stop pages spoofing the address bar.

**"Hash routing or history routing?"** Compare server requirements, URL appearance, SSR and in-page anchors, and name where each fits.

**"After deploying an SPA, refreshing any page except the home page returns 404. Why?"** The server has no file at that path; configure a fallback to `index.html`.

```quiz
Q: A router calls `history.pushState({}, '', '/cart')` and expects its `popstate` listener to render the cart. What happens?
- [ ] The listener runs immediately and the cart renders
- [ ] The listener runs after the current task finishes
- [x] The URL changes to /cart but the listener never runs, so the old view stays on screen
- [ ] The browser loads /cart from the server
> `pushState` changes the URL and adds an entry but dispatches no event, so the router must render itself. `popstate` only fires later if the user traverses to or from this entry. No request is made because no navigation happens.
```

```quiz
Q: The user is on `/docs#intro` and clicks `<a href="#setup">`. Which events fire on window, in which order?
- [ ] hashchange only
- [x] popstate, then hashchange
- [ ] hashchange, then popstate
- [ ] Neither, because no page loads
> A fragment navigation creates a same-document entry and is treated as a history change, so `popstate` fires first and `hashchange` follows. Not loading a page is exactly why events are needed to tell the script.
```

```quiz
Q: Which call throws a SecurityError on a page at `https://app.example/home`?
- [ ] `history.pushState(null, '', '/settings?tab=2')`
- [ ] `history.replaceState(null, '', '#top')`
- [x] `history.pushState(null, '', 'https://other.example/home')`
- [ ] `history.pushState(null, '')`
> Only URLs with the same origin as the document are allowed. Changing path, query or fragment is fine, and omitting the URL keeps the current one.
```

## Practice

1. Add a `/products/:id` route to the worked example that reads the ID from the path, and store the ID in `state` so the `popstate` handler can use `event.state.id`.
2. Convert the worked example to hash routing using only `hashchange`. List every line you deleted and explain why it was no longer needed.
3. Implement a modal that closes when the user presses Back: push an entry when it opens, close it in `popstate`, and make sure closing it with an "X" button does not leave an extra entry behind (hint: call `history.back()`).
4. Write a search page that keeps `?q=` in the URL with `replaceState`, debounced to 300 ms, and restores the input value from the URL on load.

## Quick revision {#quick-revision}

- `pushState(state, '', url?)`: add an entry (truncating forward history), change URL synchronously, no load, no event. `replaceState`: same, but overwrite the current entry.
- URL must be same-origin, else `SecurityError`. Second argument is unused; pass `''`.
- `state` is structured-cloned: copies only, functions throw `DataCloneError`, size limited. Read via `history.state` / `event.state`.
- `popstate`: fires on traversal between same-document entries (Back/Forward/`go`, fragment navigations). Never from `pushState`/`replaceState`, not on load in modern browsers. `event.state` may be `null`.
- `hashchange`: fires on fragment navigations (links, `location.hash`, traversals). `oldURL`/`newURL`. Not from `pushState`; not when the hash is unchanged. Order: `popstate` then `hashchange`.
- Router recipe: intercept links → `pushState` → render; `popstate` → render; render once on load; server fallback to the SPA HTML.
- Hash routing needs no server config; history routing gives clean URLs and SSR.

## Key takeaways {#key-takeaways}

- The History API separates "change the URL and history" from "load a document", which is what client-side routing needs.
- `pushState` and `replaceState` are silent: they never fire events, so the code that calls them must also update the screen.
- `popstate` is how a page learns that the user moved between its own entries; `event.state` carries data you saved on that entry.
- `hashchange` is the older, server-free routing mechanism and still fires for fragment changes made by links and `location`.
- Same-origin URLs, cloneable state and a server fallback are the constraints that make real routers work.
