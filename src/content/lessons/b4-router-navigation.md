---
summary: Navigation is how users and code move between routes. You will learn when to use Link, NavLink, useNavigate and Navigate, how push and replace shape the Back button, how to read the current location, and how to redirect correctly after logins, form submissions and renamed URLs.
difficulty: intermediate
minutes: 45
objectives:
  - Use `Link` for in-app links and explain how it keeps real anchor behaviour while avoiding page reloads
  - Style the current section with `NavLink`, including the `end` prop and the `isActive` render function
  - Navigate from event handlers with `useNavigate`, choosing between push, replace, relative paths and history deltas
  - Read the current URL and navigation state with `useLocation` and react to location changes
  - Choose between `Navigate`, `navigate()` and loader `redirect()` for redirects, and avoid redirect loops and broken Back buttons
---

## Introduction

Once routes are configured ([[b4-route-configuration]]), users need ways to move between them. Some movement starts with a click on a link in a menu. Some starts in code: after a form saves, the app should open the new record; after logging in, it should return to the page the user wanted; an old URL should forward to its new address.

React Router gives you one tool for each case. `Link` and `NavLink` are for things the user clicks that *are* links. `useNavigate` is for navigation that happens as the result of an event, such as a form submission. `Navigate` (a component) and `redirect` (a loader helper) are for redirects decided while deciding what to render. `useLocation` lets any component read where the user is now. Choosing the right one matters for accessibility, for the Back button, and for avoiding subtle bugs such as redirect loops.

This lesson uses React Router 7 (checked against 7.18), where these APIs are the same as in version 6.

## Before you start

- **Routes and nested routes** — navigation targets are route paths. See [[b4-route-configuration]].
- **The history stack** — push adds an entry, replace overwrites the current one, Back moves the pointer. See [[b3-history-stack]].
- **Event handlers and effects** — where code runs in React, and why side effects do not belong in render. See [[b4-react-events]] and [[b4-useeffect]].

## The intuition

The browser's history is a stack of cards, one per visited location, with a finger on the current card. A **push** navigation puts a new card on top and moves the finger to it; Back moves the finger down one card. A **replace** navigation rubs out the current card and writes the new location on it, so Back skips straight past it. Almost every navigation question — "why does Back take the user to the login page again?" — is a question about whether a card was pushed or replaced.

## Link {#b4-link}

**`<Link>`** renders an anchor element (`<a href>`) that navigates within the app without reloading the page. It is the default way to let users move between routes.

```jsx title="Nav.jsx"
import { Link } from "react-router";

export function Nav() {
  return (
    <nav>
      <Link to="/">Home</Link>
      <Link to="/projects">Projects</Link>
      <Link to="/projects/7/tasks?status=open">Open tasks in project 7</Link>
    </nav>
  );
}
```

### Why it renders a real anchor

`Link` outputs `<a href="/projects">`. When the user plain-left-clicks, React Router calls `preventDefault()` on the click and performs a client-side navigation (`history.pushState` plus a re-render). Every other interaction is left to the browser: Ctrl/Cmd-click and middle-click open a new tab, right-click offers "Copy link address", hovering shows the URL in the status bar, and screen readers announce it as a link. A `<button onClick={() => navigate(...)}>` loses all of that, which is why links that *go somewhere* should be `Link`s.

### The `to` prop: absolute and relative

`to` can be a string or an object: `to={{ pathname: "/projects", search: "?status=open", hash: "#list" }}`.

A path starting with `/` is **absolute**. A path without a leading slash is **relative to the route that renders the link** — not to the current URL. Inside a route `projects/:projectId`, `<Link to="tasks">` goes to `/projects/7/tasks`, and `<Link to="..">` goes to the *parent route's* path. This route-relative behaviour is usually what you want, because it keeps working when the section moves. If you want `..` to remove one URL segment instead, pass `relative="path"`. Verified with 7.18: rendered by a route with path `/a/b` that is not nested under an `/a` route, `<Link to="..">` produces `href="/"` (the parent route is the root), while `<Link to=".." relative="path">` produces `href="/a"`.

### Other props

| Prop | Effect |
|---|---|
| `replace` | Replace the current history entry instead of pushing a new one |
| `state` | Attach invisible data to the new location, readable with `useLocation().state` |
| `preventScrollReset` | With `ScrollRestoration`, keep the scroll position (for example when switching tabs) |
| `reloadDocument` | Do a normal full-page navigation (for links to non-React pages on the same domain) |
| `viewTransition` | Wrap the update in `document.startViewTransition` for animated transitions |
| `discover` / `prefetch` | Route discovery and prefetching options; `prefetch` works in framework mode |

For links to other websites, use a plain `<a href="https://…">`; `Link` is only for routes in this app.

## NavLink {#b4-nav-link}

**`<NavLink>`** is a `Link` that knows whether it points to the current location, so navigation menus can highlight the section the user is in. When it matches, it adds the class `active` and the attribute `aria-current="page"`, which screen readers announce ("current page").

### Customising the active style

`className`, `style` and `children` accept a function receiving `{ isActive, isPending, isTransitioning }`:

```jsx title="navlink-states.jsx"
import { renderToString } from "react-dom/server";
import { MemoryRouter, NavLink } from "react-router";

function Nav() {
  const cls = ({ isActive }) => (isActive ? "active" : "idle");
  return (
    <nav>
      <NavLink to="/" className={cls}>Home</NavLink>
      <NavLink to="/projects" className={cls}>Projects</NavLink>
      <NavLink to="/projects" end className={cls}>All projects</NavLink>
    </nav>
  );
}

for (const url of ["/", "/projects", "/projects/7"]) {
  const html = renderToString(<MemoryRouter initialEntries={[url]}><Nav /></MemoryRouter>);
  const links = [...html.matchAll(/class="(\w+)"[^>]*>([^<]+)</g)].map((m) => `${m[2]}=${m[1]}`);
  console.log(url.padEnd(12), links.join("  "));
}
```

```output
/            Home=active  Projects=idle  All projects=idle
/projects    Home=idle  Projects=active  All projects=active
/projects/7  Home=idle  Projects=active  All projects=idle
```

This was run with Node 22 and React Router 7.18 (the in-browser runner does not provide `react-router`). The program renders the menu at three URLs and prints which links were active.

### Matching rules and `end`

By default a `NavLink` is active when the current path **starts with** its `to` path at a segment boundary: "Projects" is active on `/projects` and on `/projects/7`, so the menu keeps the section highlighted on its detail pages. (`/projects` does not match `/projectsarchive`; matching is by whole segments.)

The `end` prop makes it active only on an **exact** match. "All projects" with `end` is active on `/projects` but not `/projects/7` — use it for a link to a list page that should not stay highlighted on detail pages.

The root link is a special case. A `NavLink` to `/` would match every path under the prefix rule, so React Router only treats it as active at exactly `/`. The output above shows Home idle on `/projects` even without `end`.

`isPending` is true while a data router is loading the link's target (loaders running), so you can show a spinner on the item the user clicked. In declarative mode there are no loaders, so it stays false.

> [!TIP] Style with the attribute
> Because `NavLink` sets `aria-current="page"`, you can style `a[aria-current="page"]` in CSS. The selector then describes the accessible state directly, and you cannot style an item as current without also telling assistive technology.

## useNavigate {#b4-use-navigate}

**`useNavigate()`** returns a `navigate` function that changes the location from code. Use it when navigation is the *result* of something other than clicking a link: a form was saved, a dialog was confirmed, a timer expired.

```jsx title="NewProjectForm.jsx"
import { useState } from "react";
import { useNavigate } from "react-router";

export function NewProjectForm() {
  const navigate = useNavigate();
  const [name, setName] = useState("");

  async function handleSubmit(event) {
    event.preventDefault();
    const res = await fetch("/api/projects", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ name }),
    });
    const project = await res.json();
    // Replace: Back from the new project should not reopen the filled-in form.
    navigate(`/projects/${project.id}`, { replace: true });
  }

  return (
    <form onSubmit={handleSubmit}>
      <input value={name} onChange={(e) => setName(e.target.value)} />
      <button>Create</button>
    </form>
  );
}
```

### Its signature

`navigate(to, options)` accepts the same `to` as `Link` (string or object, absolute or relative to the current route) and options `replace`, `state`, `relative`, `preventScrollReset` and `viewTransition`. `navigate(delta)` with a number moves through history like the Back and Forward buttons: `navigate(-1)` goes back one entry, `navigate(1)` forward one.

### Push versus replace, concretely

Checked with a `MemoryRouter` starting at `/cart`: pushing `/checkout` and then replacing with `/confirmation` leaves the stack as `/cart`, `/confirmation`. `navigate(-1)` from the confirmation then lands on `/cart`, not on the checkout form. That is the behaviour you want after a successful submission. Use **replace** when the current entry should not be revisited (a submitted form, a login page, a redirect), and **push** (the default) for normal forward movement.

### Rules for using it

**Call `navigate` in event handlers or effects, never during render.** Rendering must be pure ([[b4-pure-rendering]]); React may render a component several times or throw a render away. React Router warns "You should call navigate() in a React.useEffect(), not when your component is first rendered." If the decision is made while rendering, use the [[b4-programmatic-navigation|`Navigate` component]].

**`navigate(-1)` can leave your app.** If the user opened the page from a bookmark, there is no earlier entry inside the app, and going back leaves the site. For "Cancel" buttons, prefer an explicit destination (`navigate("..")`), or check `location.key === "default"`, which React Router uses for the initial entry.

**Do not use it for plain links.** If the element would look and behave like a link, render `<Link>`: it keeps new-tab, copy-link and accessibility.

## useLocation {#b4-use-location}

**`useLocation()`** returns the current **location object**, and re-renders the component whenever it changes. It is how a component asks "where is the user right now?"

The location has five fields:

| Field | Example | Meaning |
|---|---|---|
| `pathname` | `"/projects/7"` | The path, without query or hash |
| `search` | `"?status=open"` | The query string, including `?` (empty string if none) |
| `hash` | `"#comments"` | The fragment, including `#` |
| `state` | `{ from: … }` or `null` | Data attached by the navigation that created this entry |
| `key` | `"no2tgkcc"` | A unique id for this history entry; `"default"` for the initial one |

Verified with 7.18: rendering at `/about?x=1#top` gives `pathname` `/about`, `search` `?x=1` and `hash` `#top`.

### What it is used for

**Reading navigation state.** State is how one screen passes information to the next without putting it in the URL. The canonical case is "return to where you were after login": the guard passes the attempted location, and the login page reads it — see [[b4-auth-routing]]. Another is a modal route that remembers which page opened it. Remember that state is invisible and not shareable: if a user opens the URL from a bookmark, `state` is `null`, so code must always handle that case.

**Reacting to navigation.** Analytics page views, resetting focus for screen-reader users, or closing a mobile menu after every navigation are effects keyed on the location:

```jsx title="usePageViews.js"
import { useEffect } from "react";
import { useLocation } from "react-router";

export function usePageViews() {
  const location = useLocation();
  useEffect(() => {
    // Runs after every navigation, including Back/Forward.
    analytics.track("page_view", { path: location.pathname + location.search });
  }, [location]);
}
```

(`analytics` stands for whatever tracking client the app uses.) Depend on `location` (or `location.key`) rather than only `pathname` if a navigation to the same path with a different query should count too.

**Building links that preserve context**, such as a sign-in link that includes the current path in its query string.

For reading the query string as structured data, prefer `useSearchParams` ([[b4-use-search-params]]); for dynamic segments, `useParams` ([[b4-use-params]]). `useLocation` is the raw view underneath both.

## Programmatic Navigation & Redirects {#b4-programmatic-navigation}

**Programmatic navigation** means changing the route from code instead of from a link click; a **redirect** is a programmatic navigation that sends the user somewhere other than the location they asked for, usually replacing that location in history. React Router offers three tools, and the right one depends on *when* the decision is made.

### 1. In response to an event: `navigate()`

When the trigger is an event — submit, click, a WebSocket message saying the record was deleted — call `navigate` from `useNavigate` inside the handler, as in [[b4-use-navigate]]. Use `replace: true` if the user should not come back to the current screen with Back.

### 2. While rendering: `<Navigate>`

When the decision is part of deciding what to show — "this user is not logged in", "this URL was renamed" — render the **`<Navigate>`** component. It navigates as soon as it renders (internally in an effect, so render stays pure) and accepts `to`, `replace`, `state` and `relative`:

```jsx title="Renamed URL"
<Routes>
  {/* Old marketing links point at /signup; the page now lives at /register. */}
  <Route path="/signup" element={<Navigate to="/register" replace />} />
  <Route path="/register" element={<Register />} />
</Routes>
```

Checked in a `MemoryRouter`: navigating from `/cart` to a route that renders `<Navigate to="/new" replace />` lands on `/new`, and Back returns to `/cart`. The intermediate URL never stays in history, so Back does not bounce the user forward again. Without `replace`, Back would return to the redirecting URL, which immediately redirects forward again — the "Back button does nothing" bug.

Guard routes use the same component: `if (!user) return <Navigate to="/login" replace state={{ from: location }} />`. [[b4-protected-routes]] develops that pattern in full.

### 3. Before rendering: loader `redirect()` (data mode)

With a data router, a loader runs before the route renders. It can return or throw `redirect("/login")`, and the router goes there without ever rendering the original screen — no flash of the protected page, and no wasted render:

```jsx title="Loader redirect"
import { redirect } from "react-router";

const routes = [
  {
    path: "/dashboard",
    loader: async () => {
      const user = await getCurrentUser();   // your session check
      if (!user) throw redirect("/login");
      return { user };
    },
    Component: Dashboard,
  },
];
```

Actions use the same helper after a mutation: ``return redirect(`/projects/${project.id}`)``. In framework mode the redirect can even happen on the server as a real HTTP 302.

### Choosing

| Decision made... | Use | Example |
|---|---|---|
| In an event handler | `navigate(to, { replace? })` | After saving a form |
| While rendering | `<Navigate to replace />` | Not logged in, renamed URL |
| Before rendering, data mode | `redirect(to)` in a loader or action | Auth check, post-mutation redirect |
| On the server | HTTP 301/302 | Permanent URL changes that search engines should learn |

A client-side `<Navigate>` is not a substitute for a server redirect when search engines matter: crawlers that see `index.html` get status 200, not 301. For permanently moved public pages, configure the redirect on the server too.

### Avoiding redirect loops

A loop happens when route A redirects to B and B redirects back to A — for example, a guard on every route, including `/login`, sends logged-out users to `/login`, which is itself guarded. React re-renders until it gives up, or the browser shows a blank page. Keep public routes (login, sign-up, password reset, the 404 page) **outside** guarded layout routes, and make each redirect condition the exact opposite of the destination's condition.

## In real systems

- Navigation menus use `NavLink` with CSS keyed on `aria-current`, so the visual and accessible states cannot disagree.
- After create and delete operations, apps navigate with `replace: true`, so Back does not reopen stale forms or deleted records.
- Analytics and focus management hang off a `useLocation` effect in the root layout.
- URL renames ship with `<Navigate replace>` routes for in-app links and a server-side 301 for external ones.
- Data-router apps move auth redirects into loaders to avoid rendering protected screens at all.

## Common mistakes

**`<button onClick={() => navigate("/x")}>` for ordinary links.** It breaks open-in-new-tab and is announced as a button. Use `Link`.

**Calling `navigate()` during render.** It triggers a warning and unreliable behaviour. Use `<Navigate>` in render, `navigate` in handlers and effects.

**Redirects without `replace`.** Back returns to the redirecting route, which redirects forward again, trapping the user.

**`NavLink` to a list page staying active on detail pages.** Add `end` when only an exact match should be highlighted.

**Trusting `location.state` to exist.** It is `null` when the URL is typed, bookmarked, shared or opened in a new tab. Always provide a fallback (`location.state?.from ?? "/"`).

**Using `..` and expecting it to remove a URL segment.** By default `..` goes to the parent *route*. Use `relative="path"` for segment-based behaviour.

## Interview perspective

**"Link or useNavigate?"** Link when the element is a link the user clicks; it keeps anchor semantics. `useNavigate` when navigation follows an action, such as a successful submit. Good answers mention accessibility and open-in-new-tab.

**"What is the difference between push and replace?"** Push adds a history entry, replace overwrites the current one; replace is right for redirects, logins and completed forms so Back behaves sensibly.

**"How do you redirect an unauthenticated user and send them back after login?"** Render `<Navigate to="/login" replace state={{ from: location }} />` (or throw `redirect` in a loader with the path in a query parameter), then after login `navigate(from, { replace: true })`.

**Follow-up: "Why can't I call `navigate` during render?"** Render must be pure and can run more than once or be discarded; navigation is a side effect.

## Practice

1. Build a sidebar with `NavLink`s for Dashboard (`/`), Projects (`/projects`) and Settings (`/settings`), and verify which are highlighted on `/projects/7/tasks`.
2. Write a "Delete project" handler that calls the API and then navigates to `/projects` so that Back does not reopen the deleted project.
3. Add a `usePageViews` effect and confirm, with `console.log`, that it fires for Back/Forward as well as link clicks.
4. Create a redirect loop deliberately (guard the login route), observe the result, then fix it by moving `/login` out of the guarded layout.

```quiz
Q: After a successful "Create project" submission you navigate to the new project page. Which call gives the best Back-button behaviour?
- [ ] `navigate("/projects/42")`
- [x] `navigate("/projects/42", { replace: true })`
- [ ] `window.location.href = "/projects/42"`
- [ ] `navigate(-1)` followed by `navigate("/projects/42")`
> Replacing the form's history entry means Back from the new project goes to wherever the user was before the form, instead of reopening the already-submitted form. Setting `location.href` reloads the whole app.
```

```quiz
Q: A `NavLink to="/projects"` without `end` is rendered while the URL is `/projects/7`. What is its state?
- [x] Active, because the path starts with `/projects` at a segment boundary
- [ ] Inactive, because only exact matches are active
- [ ] Active only if `/projects/7` is a nested route of `/projects`
- [ ] Pending, until the project loads
> By default `NavLink` matches by prefix, segment by segment, so a section stays highlighted on its detail pages. `end` switches to exact matching. The root `/` is the one special case, active only at exactly `/`.
```

```quiz
Q: A component decides during render that the user must go to `/login`. What should it do?
- [ ] Call `navigate("/login")` at the top of the component body
- [x] Return `<Navigate to="/login" replace />`
- [ ] Set `window.location.hash = "/login"`
- [ ] Throw an error so the error boundary redirects
> Navigation is a side effect and must not run during render; `Navigate` performs it after rendering, safely. `replace` keeps the protected URL out of history so Back does not loop.
```

## Quick revision {#quick-revision}

- **`Link`** renders `<a href>`; intercepts plain left-clicks only; `to` absolute (`/x`) or route-relative (`x`, `..`); `relative="path"` for segment-relative; props `replace`, `state`, `reloadDocument`, `viewTransition`.
- **`NavLink`** adds `active` class and `aria-current="page"`; function `className`/`style`/`children` get `{ isActive, isPending }`; prefix matching by segment; **`end`** for exact; root `/` only active at `/`.
- **`useNavigate()`** → `navigate(to, { replace, state, relative })` or `navigate(-1)`; call in handlers/effects, never in render.
- **Push** adds an entry; **replace** overwrites it — use replace after submits, logins and redirects.
- **`useLocation()`** → `{ pathname, search, hash, state, key }`; re-renders on change; `state` can be `null`; initial entry key is `"default"`.
- Redirect tools: `navigate()` in events, **`<Navigate replace>`** in render, **`redirect()`** in loaders/actions, HTTP 301/302 on the server for SEO.
- Avoid loops: keep `/login` and other public routes outside guarded layouts.

## Key takeaways {#key-takeaways}

- Things that look like links should be `Link`s or `NavLink`s; code-driven navigation belongs in handlers via `useNavigate`.
- Every navigation either pushes or replaces, and that single choice determines what Back does.
- `useLocation` is the raw source of truth for where the user is, including state passed between screens.
- Redirect with `<Navigate replace>` during render, `redirect()` before render in data mode, and the server when crawlers must see the change.
- Most navigation bugs — trapped Back buttons, navigate-in-render warnings, redirect loops — come from choosing the wrong tool for when the decision is made.
