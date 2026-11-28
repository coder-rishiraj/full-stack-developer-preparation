---
summary: A React Router "router" is the component that connects your routes to a source of locations — the browser's address bar, the URL hash, or an in-memory list. You will learn how BrowserRouter, HashRouter and MemoryRouter each store the location, what that means for URLs, servers and tests, and how to choose between them.
difficulty: intermediate
minutes: 35
objectives:
  - Explain what a router component owns and why exactly one must wrap the routed part of an app
  - Compare BrowserRouter, HashRouter and MemoryRouter by where they keep the location and what the server sees
  - Configure BrowserRouter for deployment, including the server fallback and `basename`
  - Choose HashRouter or MemoryRouter for the situations where they are the right tool, such as static hosts, embedded widgets and tests
  - Map each declarative router to its data-mode equivalent (`createBrowserRouter`, `createHashRouter`, `createMemoryRouter`)
---

## Introduction

Every routing library has to answer one question before it can match a single route: **where does the current location live?** In a normal browser tab the obvious answer is the address bar. But an app might be hosted somewhere that cannot serve deep links, embedded inside another page that owns the address bar, or running in a test where there is no address bar at all.

React Router answers the question with a **router component**. The router is the outermost piece of React Router in your tree. It holds the current location, listens for changes to it, provides it to every `<Routes>`, `<Link>` and hook below through React context, and knows how to write a new location when you navigate. Your route definitions stay the same whichever router you use; only the source of locations changes.

React Router 7 ships three routers for the browser: `BrowserRouter` (location in the real URL path), `HashRouter` (location after the `#`) and `MemoryRouter` (location in a JavaScript array). There is also `StaticRouter` for server rendering, which renders a single fixed location. This lesson explains each, then compares them.

## Before you start

- **What a router does** — matching URLs to components and intercepting navigation. See [[b4-react-router]].
- **The History API** — `pushState`, `replaceState` and `popstate`. See [[b3-history-api]] and [[b3-history-stack]].
- **URL parts** — path, query, and fragment (hash), and which of them reach the server. See [[b3-url-components]].
- **Context** — how a provider makes a value available to everything below it. See [[b4-context-api]].

## The intuition

Think of a bookmark ribbon in a book. The router is the ribbon: it marks where you are. `BrowserRouter` writes the page number on the book's spine where anyone looking at the shelf (the server) can read it. `HashRouter` writes it on a sticky note inside the cover, which travels with the book but is never shown to the librarian. `MemoryRouter` keeps the page number in your head: nobody else can see it, which is perfect when you are reading a book inside another book, or rehearsing a reading in a quiet room (a test).

The routes are the book's contents. They do not care where the page number is written.

## What a router component owns

Whichever router you pick, it does the same four things:

1. Holds a **history** — a list of locations and a pointer to the current one.
2. Exposes the current **location** object: `pathname`, `search`, `hash`, `state` and a unique `key`.
3. Provides a `navigate` function that pushes or replaces entries, used by `<Link>` and `useNavigate`.
4. Re-renders its children when the location changes, including changes the user makes with Back and Forward.

Two rules follow. **Router hooks only work below a router**: calling `useLocation()` outside one throws, which is why the router normally wraps the whole app in the entry file. And **you use exactly one router** for a given tree; React Router throws an error if you render a router inside another one, because two sources of location truth would contradict each other.

```jsx title="main.jsx"
import { createRoot } from "react-dom/client";
import { BrowserRouter } from "react-router";
import App from "./App";

// The router goes at the very top so every component can use router hooks.
createRoot(document.getElementById("root")).render(
  <BrowserRouter>
    <App />
  </BrowserRouter>
);
```

## BrowserRouter {#b4-browser-router}

**`BrowserRouter`** stores the current location in the browser's real URL — the path, query string and hash — and uses the HTML5 History API to change it. URLs look like ordinary website URLs: `https://shop.example.com/products/3?color=red`. It is the default choice for web applications.

### How it works

On start-up `BrowserRouter` reads `window.location`. When your code navigates, it calls `window.history.pushState(state, "", url)` (or `replaceState` for a replace navigation), then updates its own React state so the app re-renders. It also listens for the window's `popstate` event, which the browser fires when the user presses Back or Forward; on that event it reads the new `window.location` and re-renders. The `state` you pass to a navigation is stored in the browser's history entry, so it survives Back and Forward and even a page refresh in the same tab, but not a copied link.

Because the URLs are real paths, they behave like any other URL: they appear in browser history, work with bookmarks, show cleanly in link previews and analytics, and can be server-rendered later without changing a single link.

### What it requires from the server

The cost of real paths is that the server sees them. When a user refreshes `/products/3` or opens it from a bookmark, the browser requests that path from the server before any JavaScript runs. The server must answer with your app's `index.html` for every path that is not a real file or API endpoint; otherwise users get a 404. Vite's development server does this automatically. In production you configure it: `try_files $uri /index.html;` in Nginx, a rewrite rule on a static host, or a final catch-all route in an Express server:

```js title="server.js (Express 5)"
import express from "express";
import path from "node:path";

const app = express();
const dist = path.resolve("dist");

app.use("/api", apiRouter);           // real API routes first
app.use(express.static(dist));        // then real files: JS, CSS, images
// Every other GET gets the SPA shell; React Router reads the path from there.
app.get("/{*splat}", (req, res) => res.sendFile(path.join(dist, "index.html")));

app.listen(3000);
```

The order matters: API routes and static files must be tried first, or the fallback would answer requests for `/assets/index.js` with HTML. (`apiRouter` stands for your API's own router; the `/{*splat}` wildcard syntax is Express 5's; Express 4 used `"*"`.)

### `basename`: mounting the app under a sub-path

If the single-page application lives under a sub-path — `example.com/app/` while the rest of the site is server-rendered — pass `basename`. Routes and links are then written without the prefix, and the router adds it to every URL:

```jsx title="Mounted under /app"
<BrowserRouter basename="/app">
  <Routes>
    <Route path="/users/:id" element={<User />} />
  </Routes>
  {/* Renders <a href="/app/users/1"> */}
  <Link to="/users/1">User 1</Link>
</BrowserRouter>
```

Checked with React Router 7.18 in jsdom: with `basename="/app"`, `<Link to="/users/1">` renders `href="/app/users/1"`. The build tool's public base path (for example Vite's `base`) must match, so the JavaScript files are requested from the right place.

### Data-mode equivalent

In data mode you create the router outside React with `createBrowserRouter(routes, { basename })` and render `<RouterProvider router={router} />`. It stores the location the same way and requires the same server fallback; what changes is that routes can have loaders, actions and error elements.

## HashRouter {#b4-hash-router}

**`HashRouter`** stores the location in the **fragment** of the URL — the part after `#`. The app's address looks like `https://example.com/#/products/3?color=red`. Everything after the `#` is the route; the real path is always the same.

### Why the hash helps

Browsers never send the fragment to the server. A request for `https://example.com/#/products/3` arrives at the server as `GET /`. So whatever route the user refreshes or bookmarks, the server only ever needs to serve one file: `index.html`. No fallback configuration is needed. That made hash routing the standard technique before the History API was widely supported, and it is still the pragmatic choice when you **cannot control the server**: some static hosting setups, an app opened from the file system with a `file://` URL, or a legacy environment that serves files only by exact path.

Changing the fragment also never triggers a page load, so hash navigation is naturally client-side. `HashRouter` writes URLs like `#/users/1` (verified: `<Link to="/users/1">` renders `href="#/users/1"` under `HashRouter`) and listens for history changes in the same way `BrowserRouter` does.

### What it costs

The `#/` URLs look unusual, and some tools treat them as second-class: server logs and server-side analytics see only `/`, so you cannot tell from server logs which screens are popular. A server can never render the right page for the first request, because it does not know the route, so hash routing rules out server-side rendering. And the fragment can no longer be used for its original job — jumping to an element with a matching `id` on the page — because the router owns it.

The React Router documentation recommends `BrowserRouter` whenever you can configure the server, and treats `HashRouter` as the fallback for when you cannot. Its data-mode equivalent is `createHashRouter`.

> [!TIP] Changing routers later
> Because route definitions and links do not depend on the router type, moving from `HashRouter` to `BrowserRouter` is a one-line change in the entry file plus a server fallback. Users' old `#/` bookmarks will then open the home page, so if those links matter, add a small redirect that reads `location.hash` on start-up.

## MemoryRouter {#b4-memory-router}

**`MemoryRouter`** keeps its history in a JavaScript array instead of in the browser's URL. It never reads or writes the address bar, and the user's Back button knows nothing about it. You give it a starting list of entries, and navigation adds to or moves within that list.

### Its options

`initialEntries` is the starting history stack (defaults to `["/"]`), and `initialIndex` says which entry is current (defaults to the last one). An entry can be a string or a partial location object with `pathname`, `search` and `state`.

### Where it is used

**Tests.** Unit and component tests run in Node with jsdom or similar, where there is no meaningful address bar and tests must not share one. `MemoryRouter` lets each test start the app at any URL it wants:

```jsx title="render-at.jsx"
import { renderToString } from "react-dom/server";
import { MemoryRouter, Routes, Route, useLocation } from "react-router";

function WhereAmI() {
  const { pathname, search } = useLocation();
  return <p>{`at ${pathname}${search}`}</p>;
}

function renderAt(url) {
  return renderToString(
    <MemoryRouter initialEntries={[url]}>
      <Routes>
        <Route path="/cart" element={<WhereAmI />} />
        <Route path="*" element={<p>not found</p>} />
      </Routes>
    </MemoryRouter>
  );
}

console.log(renderAt("/cart?coupon=SAVE10"));
console.log(renderAt("/checkout"));
```

```output
<p>at /cart?coupon=SAVE10</p>
<p>not found</p>
```

This output was produced with Node 22 and React Router 7.18; the in-browser runner does not provide `react-router`, so the block cannot run on this page. Each call creates an independent history, so the two renders cannot interfere — exactly the isolation a test suite needs. With React Testing Library you would `render(<MemoryRouter initialEntries={["/cart"]}>…)` and then query the screen.

**Embedded and non-browser surfaces.** A multi-step widget embedded in someone else's page (a chat widget, a checkout overlay, a browser extension popup) may want routing between its own screens without touching the host page's URL. React Native apps and Storybook stories use memory-based routing for the same reason: there is no URL to own, or it belongs to someone else.

### What you give up

Because nothing reaches the address bar, the user cannot bookmark or share a screen, refresh resets the app to `initialEntries`, and the browser's Back button leaves the page instead of going back one screen. Verified in jsdom: after navigating a `MemoryRouter` from `/products` to `/cart`, `window.location.href` was still `http://localhost/`. For a full-page web app those are exactly the features routing is meant to provide, so `MemoryRouter` is wrong there. The data-mode equivalent, `createMemoryRouter(routes, { initialEntries, initialIndex })`, is the usual way to test routes that have loaders and actions.

## Comparing the routers

| | `BrowserRouter` | `HashRouter` | `MemoryRouter` |
|---|---|---|---|
| Where the location lives | URL path, query, hash | URL fragment after `#` | JavaScript array |
| Example URL | `/products/3?c=red` | `/#/products/3?c=red` | address bar unchanged |
| What the server sees on refresh | `GET /products/3` | `GET /` | not applicable |
| Server fallback needed | Yes | No | No |
| Bookmark, share, Back button | Yes | Yes | No |
| Server-side rendering possible | Yes | No | Not applicable |
| Typical use | Web apps | Hosts you cannot configure, `file://` | Tests, embedded widgets, React Native |
| Data-mode function | `createBrowserRouter` | `createHashRouter` | `createMemoryRouter` |

```mermaid title="Choosing a router"
flowchart TD
  A{"Does the app own the browser address bar?"} -- No --> M["MemoryRouter: tests, widgets, native"]
  A -- Yes --> B{"Can the server return index.html for unknown paths?"}
  B -- Yes --> C["BrowserRouter"]
  B -- No --> D["HashRouter"]
```

For server rendering there is a fourth piece, `StaticRouter` (and `createStaticHandler`/`createStaticRouter` in data mode). It renders one location given by the server's request and never navigates; after the HTML reaches the browser, a `BrowserRouter`-style router takes over. React Router's framework mode sets this up for you.

## In real systems

- Production web apps almost always use `BrowserRouter` or `createBrowserRouter`, with the history fallback as part of the hosting configuration.
- Teams that deploy to storage buckets with no rewrite rules, or ship apps inside desktop shells that load from the file system, often use `HashRouter`.
- Test suites wrap components in `MemoryRouter` (or `createMemoryRouter` for data routes) so each test controls its starting URL.
- A sub-path deployment (`/app`, `/admin`) uses `basename` and a matching bundler base path.

## Common mistakes

**Nesting routers.** Wrapping a page component in its own `<BrowserRouter>` when `main.jsx` already has one throws "You cannot render a `<Router>` inside another `<Router>`". Use one router at the top; child components only use `<Routes>`.

**Testing a component that uses `Link` without a router.** The test throws because `Link` needs router context. Wrap it in `MemoryRouter`.

**Choosing `HashRouter` to "fix" production 404s when the server is configurable.** It works, but gives up clean URLs and server rendering for a problem a one-line server rule solves.

**Using `MemoryRouter` in a full-page app.** The app appears to route correctly, but the URL never changes, so refresh resets it and nothing can be shared.

**Forgetting `basename` (or the bundler base) on a sub-path deployment.** Links point to `/users/1` instead of `/app/users/1`, and scripts may load from the wrong path.

## Interview perspective

**"What is the difference between BrowserRouter and HashRouter?"** Where the location is stored and therefore what the server sees. Browser routing uses real paths via the History API and needs the server to serve `index.html` for deep links; hash routing keeps the route in the fragment, which never reaches the server, so no configuration is needed, at the cost of uglier URLs and no server rendering.

**"How do you test a component that uses router hooks?"** Render it inside `MemoryRouter` with `initialEntries` set to the URL under test, plus the `Routes` needed so params resolve. For loaders and actions, use `createMemoryRouter`.

**Follow-up: "Why not just use `MemoryRouter` everywhere?"** Because a web app's URL is a feature: sharing, bookmarking, Back and refresh all rely on the location being in the address bar.

## Practice

1. Build a two-route app, run it with each of the three routers in turn, and note what the address bar shows and what happens on refresh and on Back.
2. Write a test that renders a `UserProfile` component at `/users/7` with `MemoryRouter` and asserts that it shows "User 7".
3. Serve a production build with a static server that has no fallback, confirm a refresh on a deep link fails with `BrowserRouter` and works with `HashRouter`, then add the fallback.

```quiz
Q: Why does `HashRouter` not need the server to be configured for deep links?
- [ ] It caches every route in local storage
- [x] Browsers do not send the part of the URL after `#` to the server, so every request is for the same path
- [ ] It redirects unknown paths to `index.html` on the client
- [ ] It uses `MemoryRouter` internally
> For `https://example.com/#/orders/7` the server receives `GET /`, which always returns `index.html`. The router then reads `#/orders/7` in the browser. Nothing can redirect on the client before the server responds, which is why `BrowserRouter` does need a fallback.
```

```quiz
Q: A component test renders `<Nav />`, which contains `<Link to="/about">`, and fails with an error about router context. What is the right fix?
- [ ] Replace `Link` with `<a href>` in the component
- [ ] Wrap the test in `BrowserRouter` and set `window.location`
- [x] Wrap the component in `MemoryRouter`, optionally with `initialEntries`
- [ ] Mock `react-router` so `Link` renders nothing
> `Link` needs a router above it. `MemoryRouter` provides one with its own isolated history, so tests do not depend on, or leak into, a shared address bar. Changing the component or mocking the library would test something other than real behaviour.
```

## Quick revision {#quick-revision}

- The **router component** owns history and location, provides them by context, and re-renders on change; use **one** at the top of the tree.
- **BrowserRouter**: real paths via `pushState`/`popstate`; clean URLs, server rendering possible; needs an **`index.html` fallback** on the server; `basename` for sub-paths.
- **HashRouter**: route after `#`; fragment never reaches the server, so no configuration; cost: `#/` URLs, no server rendering, no in-page anchors, server logs see only `/`.
- **MemoryRouter**: history in an array (`initialEntries`, `initialIndex`); never touches the address bar; for tests, embedded widgets, React Native.
- Data-mode equivalents: `createBrowserRouter`, `createHashRouter`, `createMemoryRouter` + `<RouterProvider>`; `StaticRouter` for server rendering.
- Route definitions and links are identical across routers, so switching is a one-line change.

## Key takeaways {#key-takeaways}

- Choosing a router means choosing where the current location lives; everything else in React Router is the same.
- `BrowserRouter` is the default for web apps, and its only requirement is a server fallback for deep links.
- `HashRouter` trades clean URLs and server rendering for zero server configuration.
- `MemoryRouter` is for places where the app does not own the address bar, above all tests.
- Router hooks need a router above them, and only one router should exist per tree.
