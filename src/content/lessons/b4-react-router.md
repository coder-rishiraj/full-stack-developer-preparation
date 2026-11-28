---
summary: React Router is the standard library for mapping URLs to React components in a single-page application. You will learn what client-side routing actually does in the browser, how it differs from traditional server routing, and how React Router turns a URL into a tree of rendered components.
difficulty: intermediate
minutes: 40
objectives:
  - Explain what a single-page application changes about navigation and why it needs a router
  - Trace what happens in the browser when a user clicks a client-side link versus a normal link
  - Compare client-side and server-side routing and choose between them for a given product
  - Describe React Router's job — matching the URL, rendering the matched components, updating history — and its three modes
  - Configure a server so deep links into a single-page application do not return 404
---

## Introduction

Open any web application you use daily — a mail client, a project tracker, a banking dashboard — and watch the address bar while you click around. The URL changes with every screen: `/inbox`, `/inbox/1832`, `/settings/notifications`. You can bookmark any of those, paste them to a colleague, refresh the page, or press the Back button, and you land where you expect.

On a traditional website this happens for free, because every URL is a separate document the server sends. But many React applications are **single-page applications (SPAs)**: the server sends one HTML page and one JavaScript bundle, and from then on JavaScript draws every screen. Nothing in that setup makes the URL change when the screen changes, and nothing makes the screen change when the URL changes. Without extra work, the whole app lives at `/`, Back leaves the app entirely, and nobody can share a link to a specific record.

A **router** is the piece of code that keeps the URL and the screen in sync. **React Router** is the most widely used router for React. It reads the current URL, decides which components should be on screen, renders them, and intercepts link clicks so that moving between screens updates the URL without reloading the page.

This lesson builds the mental model. Later lessons in this module cover the details: [[b4-router-types]] (how the router talks to the browser), [[b4-route-configuration]] (declaring routes), [[b4-router-navigation]] (links and redirects), [[b4-router-params]] (reading values from the URL) and [[b4-protected-routes]] (guarding screens behind login).

> [!NOTE] Versions
> This module describes **React Router 7** (the code was checked against 7.18) with React 19. In version 7 the package `react-router` contains everything; the older `react-router-dom` package still exists and re-exports the same API, so `import { Link } from "react-router-dom"` keeps working. Most of the component API (`Routes`, `Route`, `Link`, `useNavigate`) is unchanged from version 6. Version 5 and earlier used a different API (`Switch`, `component=`, `useHistory`) that you will still meet in older codebases.

## Before you start

- **Components and JSX** — React Router's routes are components that render other components. See [[b4-component-model]] and [[b4-jsx]].
- **The History API** — `history.pushState` and the `popstate` event are what client-side routing is built on. See [[b3-history-api]].
- **URLs** — the parts of a URL (path, query string, hash). See [[b3-url-components]].
- **State and re-rendering** — a navigation is, underneath, a state change that re-renders the app. See [[b4-state]].

## The intuition

Think of a large museum with a printed floor plan at the entrance. In a traditional website, every room is a separate building: to see a new exhibit you walk outside, cross the street and enter another building (a full page load). In a single-page application, the museum is one building with movable walls. When you ask for "the Egyptian room", staff rearrange the walls around you — fast, and you never leave — and they also update the "You are here" marker on your floor plan, so if you walk out and come back with the plan, you can be taken straight to the same room.

The router is those staff. Its two jobs are to **rearrange the walls** (render the right components for the URL) and to **keep the marker accurate** (update the URL and history when the screen changes, so Back, refresh and bookmarks work).

The analogy stops working at refresh: when you reload a single-page application, the browser asks the *server* for that URL again. The staff only work inside the building, so the server must be set up to send the same building for every room address. That point comes up again under [[b4-client-vs-server-routing]].

## SPA Routing {#b4-spa-routing}

**SPA routing** (also called client-side routing) is the technique of changing which screen a single-page application shows, and what the address bar says, entirely in JavaScript, without asking the server for a new HTML document.

### Why a single-page application needs it

When the browser loads a normal page, the URL *is* the screen: the server reads `/pricing` and returns the pricing document. A single-page application breaks that link. The server returns the same `index.html` for the whole app, and React decides what to draw. If React always draws the same thing, three expectations that users have of the web stop working:

1. **The URL describes where you are.** Users bookmark it, share it, and open it in a new tab.
2. **Back and Forward move between screens**, not out of the application.
3. **Refreshing keeps you on the same screen.**

SPA routing restores all three while keeping the advantage of a single-page application: moving between screens does not tear down the page, so shared state (the logged-in user, a half-filled form in a sidebar, an open audio player) survives, and only the parts of the screen that changed are re-rendered.

### What a client-side router has to do

Every client-side router, React Router included, does four things:

1. **Read the URL.** On start-up it reads `window.location`.
2. **Match it against route definitions.** A route is a pattern such as `/users/:id` paired with what to render.
3. **Render the matching screen**, passing it any values extracted from the URL (here, `id`).
4. **Intercept navigation.** When the user clicks an in-app link, the router cancels the browser's default page load, writes the new URL with `history.pushState`, and re-renders. When the user presses Back or Forward, the browser fires a `popstate` event; the router listens for it and re-renders for the new URL.

Step 2 is the heart of it, and it is less magical than it looks. Here is a tiny matcher that does what a router does when it matches a path:

```js title="tiny-matcher.js"
// A tiny route matcher: the core job every client-side router does.
const routes = [
  { path: "/", name: "Home" },
  { path: "/users/new", name: "NewUser" },
  { path: "/users/:id", name: "UserProfile" },
  { path: "*", name: "NotFound" },
];

function match(pattern, pathname) {
  if (pattern === "*") return {};
  const p = pattern.split("/").filter(Boolean);
  const u = pathname.split("/").filter(Boolean);
  if (p.length !== u.length) return null;
  const params = {};
  for (let i = 0; i < p.length; i++) {
    if (p[i].startsWith(":")) params[p[i].slice(1)] = decodeURIComponent(u[i]);
    else if (p[i] !== u[i]) return null;
  }
  return params;
}

function resolve(pathname) {
  for (const route of routes) {
    const params = match(route.path, pathname);
    if (params) return { screen: route.name, params };
  }
}

for (const url of ["/", "/users/42", "/users/new", "/users/ada%20l", "/pricing"]) {
  console.log(url.padEnd(14), JSON.stringify(resolve(url)));
}
```

```output
/              {"screen":"Home","params":{}}
/users/42      {"screen":"UserProfile","params":{"id":"42"}}
/users/new     {"screen":"NewUser","params":{}}
/users/ada%20l {"screen":"UserProfile","params":{"id":"ada l"}}
/pricing       {"screen":"NotFound","params":{}}
```

The matcher splits both the pattern and the path into **segments** (the pieces between slashes). A static segment such as `users` must match exactly; a segment that starts with `:` is a **dynamic segment** that matches anything and records the value under that name. The URL-encoded `%20` is decoded to a space, as real routers do.

This toy version depends on order: `/users/new` is listed before `/users/:id`, otherwise "new" would be treated as a user id. React Router does better — it **ranks** routes by specificity, so a static segment beats a dynamic one regardless of the order you write them in. That and the rest of the matching rules are covered in [[b4-route-configuration]].

### What a navigation looks like in the browser

```mermaid title="Clicking a client-side link"
sequenceDiagram
  participant U as User
  participant L as Link (anchor element)
  participant R as React Router
  participant H as Browser history
  participant V as React tree
  U->>L: click
  L->>L: preventDefault (no page load)
  L->>R: navigate("/users/42")
  R->>H: history.pushState(...)
  R->>V: re-render with new location
  V-->>U: UserProfile shown, URL updated
  U->>H: presses Back
  H->>R: popstate event
  R->>V: re-render for previous URL
```

Two details matter. First, the link is still a real `<a href="/users/42">` element. That keeps the web working: the user can middle-click to open it in a new tab, copy the address, or see it on hover, and search engines can follow it. React Router only intercepts a plain left-click without modifier keys. Second, `pushState` does **not** fire `popstate` and does not load anything; it only changes the address bar and adds a history entry. That is why the router must re-render itself after calling it.

### What SPA routing costs

Client-side routing moves work from the server to the browser, and that has consequences you should know about. The first visit downloads the JavaScript for the router and (unless you split it) for every screen, so it can be slower than a server-rendered page. A page that only exists after JavaScript runs is harder for some crawlers and for link previews in chat apps. The browser no longer manages scroll position, focus or the "page loading" indicator for you: React Router's `ScrollRestoration` component handles scroll position, and focus management for screen-reader users is your responsibility. These trade-offs are why the choice between client and server routing deserves thought, which is the next section.

## Client vs Server Routing {#b4-client-vs-server-routing}

**Server routing** means the server decides what to send for each URL: every navigation is an HTTP request, and the response is a complete HTML document. **Client routing** means JavaScript in the browser decides what to render for each URL, and navigations after the first one do not request a new document. Most real applications combine the two, so the useful question is what each one does well.

### How each one handles a click

With **server routing**, clicking `<a href="/orders/7">` makes the browser send `GET /orders/7`. The server (Express, Spring, Django, Rails, PHP) matches the path against its own route table, fetches data, renders HTML and returns it. The browser throws away the current page — its JavaScript state, scroll position, everything — and renders the new one. This is how the web worked before JavaScript applications, and it is still how most content sites work.

With **client routing**, the same click is intercepted. The router updates the URL with `pushState`, React renders the order screen, and the screen fetches only the data it needs, usually as JSON from an API. The page itself never unloads.

| | Server routing | Client routing |
|---|---|---|
| Who matches the URL | Server, on every navigation | JavaScript, after the first load |
| What travels per navigation | A full HTML document | Usually JSON for the new screen's data |
| First page load | Fast: HTML arrives ready to display | Slower: download and run JavaScript first |
| Later navigations | Full reload, state lost | Fast, state preserved |
| Works without JavaScript | Yes | No (unless also server-rendered) |
| Search engines and link previews | Straightforward | Need extra care, or server rendering |
| Typical fit | Content sites, documentation, shops | Dashboards, editors, tools used for long sessions |

### The deep-link problem: client routing still needs the server

A **deep link** is a URL that points to a screen other than the entry page, such as `https://app.example.com/orders/7`. When the user pastes it into the address bar or refreshes the page, there is no JavaScript running yet, so the browser sends `GET /orders/7` to the server. If the server only knows about `index.html`, it answers **404 Not Found**, and the single-page application never starts.

The fix is a **fallback** (often called a catch-all or history fallback): for any request that is not a real file (JavaScript, CSS, images) or an API route, the server returns `index.html`. The app boots, React Router reads `/orders/7` from `window.location`, and renders the order screen. For example, an Nginx configuration uses `try_files`:

```nginx title="nginx.conf (fragment)"
location / {
  # Serve the file if it exists, otherwise hand the URL to the SPA.
  try_files $uri /index.html;
}
```

Development servers such as Vite do this automatically, which is why the bug often appears only after deployment. Static hosts have their own setting for it (a rewrite rule to `/index.html`). If you cannot configure the server at all, [[b4-hash-router|HashRouter]] avoids the problem by keeping the route in the `#` part of the URL, which browsers never send to the server.

> [!WARNING] The fallback changes what "not found" means
> Once every unknown path returns `index.html` with status 200, the server no longer tells crawlers that `/no-such-page` does not exist. Your app should render a proper not-found screen ([[b4-catch-all-route]]). If correct status codes matter, render on the server, where the route table can produce a real 404.

### The modern answer: both

Server rendering and client routing are not exclusive. **Server-side rendering (SSR)** sends real HTML for the first request, then **hydrates** it (attaches React to it) so later navigations are client-side. The user gets a fast first screen and fast transitions. React Router 7's framework mode and Next.js ([[b4-next-routing]]) both work this way, and [[b4-ssr]] explains the mechanism. Another common hybrid is a server-rendered marketing site at `example.com` with a single-page application mounted under `/app`, where only `/app/*` uses client routing; React Router supports that with the `basename` option.

### Choosing

Lean towards **server routing (or server rendering)** when the content must be indexed, when most visitors arrive once from a search result, or when the site must work without JavaScript. Lean towards **client routing** when users stay for a long session, move between many screens, and keep state across them — an email client or an admin dashboard. The broader architectural comparison is in [[b6-spa-vs-mpa]].

## How React Router works

React Router implements the four router jobs as React components and hooks.

**A router component** sits at the top of the tree — for example `<BrowserRouter>` — and owns the current **location** (an object with `pathname`, `search`, `hash`, `state` and `key`). It subscribes to history changes and stores the location in React context, so a navigation is just a context update that re-renders the routes.

**Route definitions** describe which component to render for which path. They can be written as JSX (`<Routes>` with `<Route>` children) or as a plain array of objects. Routes nest: a parent route renders a shared layout and an `<Outlet />` where the matching child appears.

**Matching** happens on each render. React Router ranks all routes, picks the best match for the current pathname, and produces a list of matched routes from the outermost layout down to the innermost page. Each one renders its element, and each `<Outlet>` renders the next one in the list.

**Navigation** is done with `<Link>` and `<NavLink>` for user clicks, `useNavigate()` for code, and `<Navigate>` for redirects during render. Hooks like `useParams`, `useSearchParams` and `useLocation` read from the current match.

Here is a complete small application in that style:

```jsx title="App.jsx"
import { BrowserRouter, Routes, Route, Link, Outlet, useParams } from "react-router";

function Layout() {
  return (
    <>
      <nav>
        <Link to="/">Home</Link> | <Link to="/users/42">User 42</Link>
      </nav>
      <main>
        <Outlet />
      </main>
    </>
  );
}

function UserProfile() {
  const { id } = useParams();
  return <h1>User {id}</h1>;
}

export default function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route element={<Layout />}>
          <Route index element={<h1>Home</h1>} />
          <Route path="users/:id" element={<UserProfile />} />
          <Route path="*" element={<h1>Page not found</h1>} />
        </Route>
      </Routes>
    </BrowserRouter>
  );
}
```

`react-router` is not one of the packages the in-browser runner provides, so this block cannot be run on this page; in a Vite project with `react-router` installed it behaves as described. Visiting `/users/42` renders the navigation bar and "User 42". Clicking "Home" changes the URL to `/` and swaps only the `<main>` content; the `<nav>` stays mounted, because the `Layout` route matched both URLs. Visiting `/anything-else` renders the navigation bar and "Page not found".

### Three modes

React Router 7 can be used in three ways, and each adds features on top of the previous one:

| Mode | Set up with | What you get |
|---|---|---|
| **Declarative** | `<BrowserRouter>` + `<Routes>` | URL matching, links, hooks. You fetch data yourself (in effects or with a data library). |
| **Data** | `createBrowserRouter([...])` + `<RouterProvider>` | Adds route `loader` and `action` functions, pending states, error elements, lazy routes. |
| **Framework** | The React Router Vite plugin and file-based routes | Adds server rendering, code splitting and type generation; this is the successor to Remix. |

In data mode a route can declare a **loader**, a function that fetches the route's data before the screen renders, so data loading starts as soon as navigation starts instead of after the component mounts. That avoids the request waterfalls described in [[b4-network-waterfalls]]:

```jsx title="data-router.jsx"
import { createBrowserRouter, RouterProvider, useLoaderData } from "react-router";

function UserProfile() {
  const user = useLoaderData();
  return <h1>{user.name}</h1>;
}

const router = createBrowserRouter([
  {
    path: "/users/:id",
    // Runs before UserProfile renders; params come from the URL.
    loader: async ({ params }) => {
      const res = await fetch(`/api/users/${params.id}`);
      return res.json();
    },
    Component: UserProfile,
  },
]);

export default function App() {
  return <RouterProvider router={router} />;
}
```

This module teaches the declarative API first because every mode shares it, and points out data-mode equivalents where they matter.

## In real systems

- **Admin dashboards and internal tools** are the classic React Router application: dozens of screens, a shared layout with a sidebar, and URLs like `/customers/831/invoices?status=overdue` that support staff paste into tickets.
- **Teams put state in the URL** deliberately — filters, the selected tab, the open record — so that links reproduce exactly what someone saw. [[b4-url-state]] covers that design.
- **Route-level code splitting** loads each screen's JavaScript only when the user navigates to it, which addresses the biggest cost of client routing. See [[b4-route-lazy-loading]].
- **Deployment checklists** include the history fallback. "Refresh gives 404 in production" is one of the most common bug reports for a newly deployed single-page application.
- **Server-rendered React** (React Router framework mode, Next.js) is the default for public sites, where first-load speed and search indexing matter.

## Trade-offs and alternatives

React Router is the default choice for client-routed React apps that are not built on a framework. Its alternatives are worth knowing. **TanStack Router** offers fully type-safe routes and search parameters. **Next.js** brings its own file-based router integrated with server components; in a Next.js app you do not add React Router. **Wouter** is a very small router with a similar hooks API for projects that need only matching and links.

Not every React project needs a router at all. A widget embedded in another page, a single form, or an app with two screens that never need their own URLs can switch views with plain state. Add a router once screens need to be linkable, bookmarkable, or reachable with the Back button.

## Common mistakes

**Using `<a href>` for in-app links.** It works, but every click reloads the whole application, losing state and re-downloading data. Use `<Link to>`, which renders the same `<a>` element but intercepts the click.

**Forgetting the server fallback.** Everything works in development, then refreshing on `/settings` in production returns 404. Configure the host to serve `index.html` for unknown non-file paths.

**Calling router hooks outside the router.** `useNavigate()` or `useLocation()` in a component rendered above `<BrowserRouter>` throws an error saying the hook may be used only in the context of a router component. Move the router higher, usually wrapping the whole app in `main.jsx`.

**Keeping screen identity in state instead of the URL.** A `const [page, setPage] = useState("orders")` "router" breaks Back, refresh and sharing. If users would want to link to it, it belongs in the URL.

**Mixing version 5 and version 6+ examples.** `<Switch>`, `component={Users}` and `useHistory()` are version 5 APIs and do not exist in versions 6 and 7. Translate them to `<Routes>`, `element={<Users />}` and `useNavigate()`.

## Interview perspective

**"What is client-side routing and how does it work?"** Describe the four jobs: read the URL, match routes, render, intercept navigation. Mention `history.pushState` for forward navigation, the `popstate` event for Back and Forward, and that links remain real anchors with an intercepted click. A strong answer adds the deep-link problem and the server fallback.

**"Why does my SPA show 404 on refresh?"** Because the refresh is a real HTTP request for that path and the server has no such file. Serve `index.html` for non-asset paths, or use hash routing if the server cannot be configured.

**"Client routing or server routing for this product?"** Ask who the users are and how they arrive. Public, search-driven content favours server rendering; long-session tools favour client routing; most production stacks combine them with server rendering plus hydration.

**Follow-up: "What does a router lose compared to full page loads?"** Scroll restoration, focus reset for assistive technologies, the browser's loading indicator, and per-page JavaScript isolation. Good answers mention how each is restored.

## Practice

1. Extend the tiny matcher so that `*` at the end of a pattern (`/files/*`) matches any remaining segments and returns them as `params["*"]`.
2. In a Vite project, build the `App.jsx` above, add a counter `useState` inside `Layout`, and confirm the count survives navigation between Home and User 42 but resets on a full refresh. Explain both results.
3. Deploy a built single-page application to any static server without a fallback, reproduce the refresh 404, then fix it.

```quiz
Q: A user clicks a React Router `<Link to="/orders">`. Which statement describes what happens?
- [ ] The browser sends `GET /orders` and React re-renders the response
- [x] The click's default action is cancelled, the URL is updated with `history.pushState`, and React re-renders the matched route
- [ ] The router sets `window.location.href`, which reloads the page at the new URL
- [ ] Nothing changes in the address bar; only the component tree updates
> The link is a real anchor, but React Router calls `preventDefault` on a plain left-click and uses `pushState`, which changes the URL and history without loading anything. Setting `location.href` or sending a request would be a full page load, losing all in-memory state.
```

```quiz
Q: A deployed SPA works when you navigate from the home page to `/settings`, but refreshing on `/settings` returns 404. What is the cause?
- [ ] React Router does not support refreshing
- [ ] The `/settings` route was declared after the catch-all route
- [x] The refresh asks the server for `/settings`, and the server has no fallback to `index.html`
- [ ] `BrowserRouter` must be replaced by `MemoryRouter` in production
> Before the refresh, navigation was handled in JavaScript and never reached the server. A refresh is a real request; without a rule that serves `index.html` for unknown paths, the server answers 404 and the app never starts. Route order does not matter in React Router because routes are ranked.
```

## Quick revision {#quick-revision}

- A router keeps the **URL and the screen in sync**: read URL → match routes → render → intercept navigation.
- Client-side navigation uses `history.pushState` (no reload, no `popstate`); Back/Forward fire `popstate`, which the router listens for.
- `<Link>` renders a real `<a href>`; only plain left-clicks are intercepted, so new-tab and copy-link still work.
- **Server routing**: every navigation is a document request. **Client routing**: JavaScript renders screens after the first load, preserving state.
- Deep links and refreshes hit the server: configure a **fallback to `index.html`** (or use `HashRouter`).
- Hybrid: server-render the first request, hydrate, then route on the client (React Router framework mode, Next.js).
- React Router 7: import from `react-router`; modes are **declarative**, **data** (`createBrowserRouter`, loaders/actions) and **framework**.
- Routes nest; a parent renders `<Outlet />` where the matched child goes; static segments outrank dynamic ones.

## Key takeaways {#key-takeaways}

- A single-page application must restore what full page loads gave for free: meaningful URLs, Back/Forward, refresh and sharing. That is the router's job.
- Client routing is `pushState` plus re-rendering; it makes later navigations fast and keeps state, at the cost of a heavier first load and extra care for scroll, focus and indexing.
- Client routing still depends on the server for the first request: without an `index.html` fallback, deep links return 404.
- React Router models routing as components and hooks over a location stored in context; the same API underlies its declarative, data and framework modes.
- Choose server rendering, client routing or a hybrid by asking how users arrive and how long they stay.
