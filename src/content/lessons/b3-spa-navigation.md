---
summary: A single-page application (SPA) changes what is on screen and what is in the address bar without asking the server for a new document. You will learn how the browser's session history, the History API and the URL fragment make that possible, how a client-side router is built on top of them, and which browser duties the app takes over when it does.
difficulty: intermediate
minutes: 55
objectives:
  - Explain what the browser does on a normal link click and what an SPA replaces
  - Build a minimal client-side router from link interception, pushState and popstate
  - Trace how pushState, replaceState and back/forward change the session history stack
  - Compare hash-based routing with History API routing, including the server configuration each needs
  - List the browser behaviours (scroll, focus, title, announcements) an SPA must re-implement
---

## Introduction

When you click an ordinary link, the browser does a lot of work for you. It sends a request for the new
URL, throws away the current page — its DOM, its JavaScript heap, its timers — parses the HTML that comes
back, runs the new page's scripts from scratch and paints it. It also adds an entry to the tab's history so
the Back button works, puts the new URL in the address bar, scrolls to the top, moves focus to the start of
the document and has the screen reader announce the new page title.

A **single-page application (SPA)** keeps one document alive for the whole visit. When the user moves from
"Products" to "Cart", JavaScript swaps part of the DOM and fetches only the data it needs, often as JSON.
That avoids re-downloading and re-running the app's code on every click and lets state (a playing video, a
half-filled form, a WebSocket) survive between screens.

The difficulty is that users still expect the browser's behaviour: a URL they can copy, bookmark and
reload, a working Back button, and links that open in a new tab. This lesson is about how SPAs get those
things from the platform. Three pieces do the work:

- the **session history** of the tab, which the browser keeps for you;
- the **History API** (`history.pushState`, `history.replaceState`, the `popstate` event), which lets
  script add and change history entries without loading a document;
- the **URL fragment** (the part after `#`), an older mechanism that never triggers a document load.

React Router, Vue Router, Angular's router and the client side of Next.js are all built from these
pieces. Understanding them is what lets you debug "Back goes to the wrong place", "reload gives a 404" and
"the page opens scrolled halfway down" without guessing.

## Before you start

- **The `history` object and the history stack** — what an entry is and what `history.back()` does. See
  [[b3-history]] and [[b3-history-stack]].
- **URLs** — pathname, search and hash, parsed with the `URL` class. See [[b3-url-components]] and
  [[b3-url-api]].
- **DOM events and delegation** — one listener on a parent handling clicks on many children. See
  [[b3-browser-event-loop]] for when event handlers run.

## The intuition

Think of the tab's history as a stack of index cards. Each card holds a URL, plus a note the page may have
attached. A normal navigation writes a new card and loads the document it names. Pressing Back moves a
pointer to the previous card and loads *that* document.

An SPA asks the browser for a special kind of card: one that has a URL but is marked **"same document"**.
The browser writes it, updates the address bar, and loads nothing. When the user later presses Back onto
such a card, the browser again loads nothing — it tells the page, through an event, "the current card is
now this one; draw whatever belongs here." The page becomes responsible for turning a URL into a screen.

That responsibility is the whole job of a **router**: map the current URL to a view, and keep the URL and
the view in sync in both directions.

## Client-Side Routing {#b3-client-side-routing}

**Client-side routing** means that JavaScript running in the page — not the server — decides which screen
to show for a URL, and that moving between screens inside the app does not load a new document. The server
sends the same HTML shell (or a server-rendered first view) for every app URL; after that, the router takes
over.

A client-side router has four responsibilities:

1. **Match** a URL to a view, extracting parameters such as `42` from `/users/42`.
2. **Intercept** in-app link clicks so the browser does not perform a full navigation.
3. **Update history** so the address bar shows the new URL and Back/Forward work.
4. **Listen** for Back/Forward and re-render the view for the URL the user returned to.

### Matching URLs to views

Matching is plain string processing, so it runs anywhere. A route pattern such as `/users/:id` can be
compiled into a regular expression with one capture group per parameter:

```js title="route-match.js"
// A tiny route table: each pattern becomes a regular expression.
function compile(pattern) {
  const names = [];
  const source = pattern.replace(/:([a-zA-Z]+)/g, (_, name) => {
    names.push(name);
    return '([^/]+)';
  });
  return { regex: new RegExp(`^${source}/?$`), names };
}

const routes = [
  { pattern: '/', view: 'Home' },
  { pattern: '/users', view: 'UserList' },
  { pattern: '/users/:id', view: 'UserProfile' },
  { pattern: '/users/:id/posts/:postId', view: 'Post' },
].map((r) => ({ ...r, ...compile(r.pattern) }));

function match(pathname) {
  for (const route of routes) {
    const m = route.regex.exec(pathname);
    if (m) {
      const params = Object.fromEntries(
        route.names.map((n, i) => [n, decodeURIComponent(m[i + 1])]),
      );
      return { view: route.view, params };
    }
  }
  return { view: 'NotFound', params: {} };
}

for (const url of ['/', '/users/42', '/users/42/', '/users/a%20b/posts/7', '/settings']) {
  console.log(url, '->', match(url));
}
```

```output
/ -> { view: 'Home', params: {} }
/users/42 -> { view: 'UserProfile', params: { id: '42' } }
/users/42/ -> { view: 'UserProfile', params: { id: '42' } }
/users/a%20b/posts/7 -> { view: 'Post', params: { id: 'a b', postId: '7' } }
/settings -> { view: 'NotFound', params: {} }
```

Three details are worth noticing. The `^…$` anchors stop `/users` from matching `/users/42`. The optional
`/?` makes a trailing slash harmless, which matters because users and other sites will link both forms.
And parameters are **decoded**: the URL carries `a%20b`, the view wants `a b`. Real routers add ranking
(a static segment like `/users/new` beats `/users/:id`), nested layouts and wildcard routes, but the core is
this lookup. The `URLPattern` class standardises the same idea in browsers; check support before relying
on it.

### Intercepting links and updating history

The other three responsibilities need a browser, because they use `document`, `history` and `location`.
The code below is a complete minimal router. It was written against the HTML specification and is not run
here, because it needs a page:

```js title="mini-router.js"
const views = {
  Home: () => '<h1>Home</h1><a href="/users/42">User 42</a>',
  UserProfile: ({ id }) => `<h1>User ${id}</h1><a href="/">Home</a>`,
  NotFound: () => '<h1>Not found</h1>',
};

function render() {
  const { view, params } = match(location.pathname); // match() from above
  document.querySelector('#app').innerHTML = views[view]?.(params) ?? views.NotFound();
}

document.addEventListener('click', (event) => {
  const link = event.target.closest('a[href]');
  if (!link) return;
  // Let the browser handle anything that is not a plain, same-tab, same-origin click.
  if (event.defaultPrevented || event.button !== 0) return;
  if (event.metaKey || event.ctrlKey || event.shiftKey || event.altKey) return;
  if (link.target && link.target !== '_self') return;
  if (link.hasAttribute('download') || link.origin !== location.origin) return;

  event.preventDefault();
  history.pushState(null, '', link.href); // new entry, no document load
  render();
});

window.addEventListener('popstate', render); // Back / Forward
render(); // first load
```

The click handler is the part people get wrong. A router must **only** take over plain left-clicks on
same-origin links. Ctrl- or Cmd-click means "open in a new tab", Shift-click "new window", Alt-click
"download" on some platforms, `target="_blank"` asks for another browsing context and `download` asks for a
file. If the router swallows those, the app breaks muscle memory users have had for decades. Using real
`<a href>` elements — rather than `<div onClick>` — is what makes all of this, plus right-click "Copy link"
and keyboard activation, work for free.

After `preventDefault()`, `pushState` records the new URL and `render()` draws it. Note that `pushState`
does **not** call `render` for you, and it does **not** fire `popstate`. Only traversal — Back, Forward,
`history.go()` — fires `popstate`. So the router renders explicitly after pushing, and renders from the
`popstate` listener after traversal. Forgetting either half gives the two classic bugs: "clicking changes
the URL but not the page" and "Back changes the URL but not the page".

### Server side of client-side routing

Client-side routing still has a server half. If the user reloads on `/users/42`, or opens a bookmark, the
browser sends a real request for `/users/42`. A static host that only has `index.html` answers 404. The
fix is a **fallback rule**: serve the app shell for any path that is not a real file (Nginx `try_files
$uri /index.html`, or the "SPA fallback" option most static hosts provide). The router then reads
`location.pathname` on startup and draws the right view. Frameworks with server rendering solve the same
problem by rendering the matching route on the server for the first request.

> [!WARNING] A fallback hides real 404s
> With a blanket fallback, `/nonexistent` returns status 200 with the app shell. Your router must show a
> Not Found view, and if search engines matter you should render a real 404 status on the server for
> unknown routes.

## History API in SPAs {#b3-history-api-spa}

The **History API** is the set of methods on `window.history` that let a page read and change its tab's
session history. For SPAs, three members matter:

| Member | What it does | Loads a document? | Fires `popstate`? |
|---|---|---|---|
| `history.pushState(state, unused, url)` | Adds a new entry after the current one and makes it current | No | No |
| `history.replaceState(state, unused, url)` | Rewrites the current entry's URL and state | No | No |
| `popstate` event on `window` | Tells the page that traversal moved to another same-document entry | — | — |

The second parameter is historically named `title`; browsers ignore it, so pass `''`. The `url` argument
may be relative and is resolved against the current URL. It must have the **same origin** as the current
document, otherwise the call throws a `SecurityError` `DOMException`: a page cannot put another site's
address in the address bar.

### How entries behave

The rules of the stack are easiest to see in a model. The class below mimics a tab's history closely enough
to show the behaviour; it runs in Node because it does not touch the real `history` object:

```js title="history-model.js"
// A model of one tab's session history, enough to see how entries behave.
class SessionHistory {
  constructor(url) {
    this.entries = [{ url, state: null }];
    this.index = 0;
  }
  push(state, url) {
    // Pushing drops every entry after the current one: the forward stack is gone.
    this.entries = this.entries.slice(0, this.index + 1);
    this.entries.push({ url, state });
    this.index++;
  }
  replace(state, url) {
    this.entries[this.index] = { url, state };
  }
  go(delta) {
    const next = this.index + delta;
    if (next < 0 || next >= this.entries.length) return null;
    this.index = next;
    return this.entries[next]; // a real browser fires popstate with this state
  }
  toString() {
    return this.entries
      .map((e, i) => (i === this.index ? `[${e.url}]` : e.url))
      .join(' ');
  }
}

const h = new SessionHistory('/');
h.push({ page: 1 }, '/products');
h.push({ page: 1 }, '/products/9');
console.log('after two pushes:  ', String(h));
console.log('back gives state:  ', h.go(-1).state);
console.log('after back:        ', String(h));
h.replace({ page: 2 }, '/products?page=2');
console.log('after replace:     ', String(h));
h.push(null, '/cart');
console.log('push after back:   ', String(h));
console.log('forward possible?  ', h.go(1));
```

```output
after two pushes:   / /products [/products/9]
back gives state:   { page: 1 }
after back:         / [/products] /products/9
after replace:      / [/products?page=2] /products/9
push after back:    / /products?page=2 [/cart]
forward possible?   null
```

Reading the trace line by line: two pushes give three entries with the pointer on the last. Back moves the
pointer without deleting anything, which is why Forward is possible. `replace` changes the current entry in
place — the length is unchanged. A push while not at the end **truncates** the forward entries, exactly as
following a new link after pressing Back does in any browser. One difference from the real API: in a
browser, traversal is asynchronous. `history.back()` returns immediately and `popstate` fires later, so code
that reads `location` on the next line still sees the old URL.

### Push or replace?

Choose by asking "should Back return here?"

- **Push** for moves the user thinks of as going somewhere: opening a product, switching a main tab, moving
  to step 2 of a checkout.
- **Replace** for changes that refine the current place: typing into a search box that mirrors its text into
  `?q=`, normalising `/Users/42/` to `/users/42`, or redirecting from a guarded route to `/login` (so Back
  does not bounce the user into the guard again).

Pushing on every keystroke is a common bug: twenty characters of typing become twenty Back presses.

### The state object

The `state` argument is stored with the entry and handed back as `event.state` in `popstate` (and readable
any time as `history.state`). It is copied with the **structured clone algorithm**, the same one
`postMessage` uses, so plain objects, arrays, `Date` and `Map` survive, while functions and DOM nodes throw
a `DataCloneError`. Browsers also cap its serialised size. Because the copy is persisted with the entry, it
survives a reload of that entry and even a browser restart in browsers that restore sessions.

Use state for things that belong to *this visit* of the entry and need not be in a shareable URL: a scroll
position, which accordion was open, a "came from the search page" flag. Anything a user should be able to
bookmark — filters, page number, selected tab — belongs in the URL itself, because state is not copied
when someone shares a link.

> [!NOTE] The Navigation API
> Chromium-based browsers (since version 102), and more recently other engines, ship the **Navigation
> API** (`window.navigation`). Its `navigate` event fires for link clicks, form submissions and
> back/forward alike, and `event.intercept({ handler })` turns any of them into a same-document
> navigation. It removes the hand-written click filter above. Check current support before depending on
> it; the History API remains the portable baseline.

## Hash-Based Routing {#b3-hash-routing}

**Hash-based routing** stores the app's route in the URL **fragment** — the part after `#` — as in
`https://shop.example/app/#/users/7?tab=orders`. It predates the History API and still has one strong
property: changing only the fragment never loads a document and the fragment is never sent to the server.

That second fact is what makes hash routing attractive. The server only ever sees a request for
`/app/`, whatever route the user is on, so the app works on any static file host with no fallback rule. The
URL class shows how the pieces split:

```js title="hash-route.js"
const url = new URL('https://shop.example/app/#/users/7?tab=orders');
console.log('pathname:', url.pathname);
console.log('search:  ', JSON.stringify(url.search));
console.log('hash:    ', url.hash);

// A hash router reads everything after '#' and parses it as its own path + query.
const inner = new URL(url.hash.slice(1), 'https://placeholder.invalid');
console.log('route:   ', inner.pathname);
console.log('tab:     ', inner.searchParams.get('tab'));
```

```output
pathname: /app/
search:   ""
hash:     #/users/7?tab=orders
route:    /users/7
tab:      orders
```

The `?tab=orders` here is *inside* the fragment, so `url.search` is empty: to the browser it is just
fragment text. The router must parse its own pseudo-path and pseudo-query, which is what the second
`URL` call does against a throwaway base.

In the browser, a hash router needs no click interception at all. Links are written as `<a href="#/users/7">`;
clicking one changes `location.hash`, the browser creates a history entry, and fires `hashchange`:

```js title="hash-router.js"
function renderFromHash() {
  const route = location.hash.slice(1) || '/';
  const { view, params } = match(new URL(route, location.origin).pathname);
  document.querySelector('#app').innerHTML = views[view]?.(params) ?? views.NotFound();
}

window.addEventListener('hashchange', renderFromHash); // clicks, location.hash = …, back/forward
renderFromHash();
```

This snippet reuses `match` and `views` from the client-side routing section and needs a page, so it is not
run here. `hashchange` fires whenever the fragment changes through navigation: a link click, assigning
`location.hash`, or Back/Forward between entries that differ only in fragment. It does **not** fire when
`pushState` or `replaceState` changes the fragment, because those never "navigate". (Back/Forward between
fragment entries fires `popstate` too, so do not listen to both in one router or you will render twice.)

### Costs of hash routing

The fragment was designed to point at a place *within* a document, and using it for routing has costs:

- **Servers never see the route.** Server-side rendering, per-route redirects and server logs by route
  are impossible without client help.
- **Link previews and crawlers.** Social-media unfurlers and some crawlers fetch the URL without running
  script; they all see the same `/app/` page.
- **In-page anchors clash.** `#pricing` can no longer mean "scroll to the pricing section", because the
  fragment is the route. Routers work around it with a second, inner fragment or with scroll calls.
- **Uglier URLs**, which matters for marketing pages but less for internal tools.

Hash routing is still a sound choice for apps served from places where you cannot add a fallback rule —
a file on disk, an embedded webview, some intranet hosts — and for widgets embedded in someone else's page.
React Router calls this `HashRouter` ([[b4-hash-router]]); the History API version is `BrowserRouter`
([[b4-browser-router]]).

| | History API routing | Hash routing |
|---|---|---|
| URL | `/users/7` | `/#/users/7` |
| Server sees route | Yes | No |
| Server config | Fallback to app shell needed | None |
| Event for back/forward | `popstate` | `hashchange` |
| Link interception | Needed | Not needed |
| Server rendering | Possible | Not possible |

## What the app now owns

When the browser loads a new document, it performs a set of duties automatically. A same-document
navigation performs none of them, so a good router re-implements each:

| Browser duty on a full load | What an SPA must do |
|---|---|
| Show a loading indicator | Show its own pending UI while data loads |
| Scroll to the top (or to `#fragment`) | Scroll explicitly; restore on Back — see [[b3-scroll-restoration]] |
| Reset focus to the document start | Move focus to the new main heading — see [[b3-focus-management]] |
| Screen reader announces the new title | Set `document.title` and announce the change via a live region or focus |
| Free the old page's memory | Remove listeners, abort fetches, clear timers for the old view |
| Record a page view and timing | Fire analytics on route change — see [[b3-hard-vs-soft-nav]] |

These are not cosmetic. Without focus handling, a keyboard or screen-reader user who activates a link hears
nothing and stays focused on a link that may no longer exist. Without cleanup, an SPA that runs for hours
leaks memory route by route.

## How it works internally

In the HTML specification, every tab is a **navigable** with a list of **session history entries**. Each
entry records a URL, a serialised state, a scroll position, and a reference to the document that owns it.
Entries created by `pushState`, `replaceState` and fragment navigations point to the **same document** as
the entry before them. Entries created by normal navigations point to a new document.

When the user traverses, the browser compares the documents of the old and new entries:

```mermaid title="What happens on Back"
flowchart TD
  A["User presses Back"] --> B{"Target entry has the same document?"}
  B -- yes --> C["Update URL and history.state"]
  C --> D["Restore scroll if scrollRestoration is auto"]
  D --> E["Fire popstate, and hashchange if only the fragment changed"]
  B -- no --> F{"Document kept in bfcache?"}
  F -- yes --> G["Restore the frozen page and fire pageshow"]
  F -- no --> H["Request the URL and load a new document"]
```

Same-document traversal is cheap and synchronous from the page's point of view: no network, no script
re-execution. Cross-document traversal either revives a cached page ([[b3-bfcache]]) or loads one.

## In real systems

React Router, Vue Router and the Next.js App Router all build on `pushState`/`popstate` and expose
programmatic navigation (`navigate('/cart')`, `router.push`) that ends in a `pushState` call. They add
data loading before render, nested layouts, code-splitting per route ([[b3-code-splitting-browser]]) and
the focus and scroll handling from the table above. The Next.js `<Link>` component also prefetches the
code and data for routes whose links are visible, so the soft navigation feels instant.

Large apps also keep UI state in the URL deliberately — filters, sort order, open panel — so that reload,
share and Back all work. That is a design choice built directly on the push/replace distinction.

## Trade-offs and alternatives

Client-side routing buys fast in-app transitions and persistent client state. It costs a larger initial
JavaScript download, responsibility for all the duties above, and complexity on the server (fallback or
server rendering). Multi-page apps with good HTTP caching, the back/forward cache and, in Chromium,
speculation-rules prerendering get many of the same benefits with less code. The comparison is covered in
[[b3-hard-vs-soft-nav]].

## Common mistakes

- **Rendering only on click.** The view updates on link clicks but not on Back. Fix: render from a
  `popstate` (or `hashchange`) listener too.
- **Expecting `pushState` to fire `popstate`.** It never does. Render after pushing.
- **Intercepting every click.** Breaks Ctrl/Cmd-click, `target="_blank"`, downloads and external links. Use
  the modifier and origin checks shown above.
- **Buttons as links.** `<div onclick="navigate()">` cannot be opened in a new tab, copied or focused.
  Use `<a href>`.
- **Pushing on every keystroke.** Mirror live input with `replaceState`.
- **Putting shareable state only in `history.state`.** It is lost when the URL is shared.
- **No server fallback.** Deep links and reloads return 404.

## Interview perspective

**"How does an SPA change the URL without reloading?"** Explain `pushState` adding a same-document entry,
then explain the return path: `popstate` on Back/Forward, and that the router must render in both places.
Mention the same-origin restriction.

**"Hash or History routing?"** Compare server visibility and configuration, server rendering and
crawlers, and say when hash routing is still right (static hosts without rewrites, embedded apps).

**"Implement a tiny router."** Show matching, delegated click interception with modifier-key checks,
`pushState`, `popstate` and an initial render. A strong answer then lists scroll, focus and title
management as follow-ups without being asked.

```quiz
Q: A router calls `history.pushState(null, '', '/cart')` but the page still shows the product view. What is missing?
- [ ] `pushState` failed because `state` was `null`
- [x] The router must render the new view itself; `pushState` only updates history and the URL
- [ ] The router should have listened for `popstate`, which fires after `pushState`
- [ ] `/cart` must be an absolute URL
> `pushState` records an entry and changes the address bar, nothing more. It never fires `popstate` —
> that event is only for traversal (Back, Forward, `history.go`). `null` state and relative URLs are both
> valid.
```

```quiz
Q: Why does a hash-routed app work on a static host with no rewrite rules?
- [ ] Browsers cache the index page for every hash
- [ ] The host maps `#` to a directory
- [x] The fragment is never sent to the server, so every route requests the same file
- [ ] `hashchange` loads the right HTML file for each route
> The request line contains only path and query; the fragment stays in the browser. Every route
> therefore asks for the same `/app/` file, and the script reads the route from `location.hash`.
```

```quiz
Q: A search page mirrors each keystroke into `?q=` with `pushState`. What will users notice?
- [ ] Nothing; `pushState` merges entries with the same path
- [x] Back steps through every intermediate query instead of leaving the page
- [ ] The page reloads on every keystroke
- [ ] The browser throws once the history is longer than 50 entries
> Each `pushState` adds an entry, so typing "laptop" adds six. Mirroring live input belongs in
> `replaceState`, which edits the current entry; push once when the user commits a search.
```

## Practice

1. Extend `route-match.js` so that `/users/new` matches a `NewUser` view even though `/users/:id` is listed
   first. Decide how to rank static segments over parameters.
2. Add a `navigate(url, { replace })` function to the mini router and use it for a redirect from
   `/old-users/:id` to `/users/:id` that does not leave the old URL in history.
3. Write down, for each row of the "What the app now owns" table, the one line of code your router would
   run on navigation.
4. Using the `SessionHistory` model, predict the stack after: push `/a`, push `/b`, back, back, push `/c`.
   Then run it.

## Quick revision {#quick-revision}

- An SPA keeps one document; routes change through **same-document** history entries.
- A router: **match** URL → view, **intercept** plain same-origin link clicks, **pushState**, render on
  **popstate**.
- `pushState(state, '', url)` adds an entry; `replaceState` edits the current one; neither loads a document
  or fires `popstate`. The URL must be same-origin, or a `SecurityError` is thrown.
- `popstate` fires on traversal between same-document entries; `event.state` is a structured clone.
- Pushing after Back truncates the forward entries.
- Push for "going somewhere", replace for refining the current place and for redirects.
- Hash routing: route after `#`, never sent to the server, `hashchange` on fragment navigation, no server
  config, no SSR.
- History routing needs a server fallback to the app shell for deep links.
- The app must handle scroll, focus, title, announcements, cleanup and analytics itself.

## Key takeaways {#key-takeaways}

- Client-side routing is the page doing, in JavaScript, the URL-to-content mapping the server used to do.
- The History API writes and reads session history without loading documents; the router must render
  both after pushing and on `popstate`.
- Use real links and intercept only plain left-clicks on same-origin `<a>` elements.
- Hash routing trades server visibility for zero server configuration.
- Every duty the browser performs on a full load — scroll, focus, title, cleanup — becomes the app's job.
