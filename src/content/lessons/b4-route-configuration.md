---
summary: Route configuration is where you tell React Router which component to render for which URL. You will learn how Routes picks the best match, what each Route prop does, how nested routes and Outlet build shared layouts, how dynamic and splat segments capture values from the URL, and how to give unknown URLs a proper not-found page.
difficulty: intermediate
minutes: 50
objectives:
  - Explain how `Routes` ranks route paths and why the order you write routes in does not decide the match
  - Configure `Route` with `path`, `element`, `index` and child routes, and recognise layout (pathless) routes
  - Design nested routes with `Outlet` so shared layouts stay mounted while child screens change
  - Read dynamic, optional and splat segments from the URL and predict which route wins for a given path
  - Add catch-all 404 routes at the right level and explain what status code the user actually receives
---

## Introduction

A router needs a table: "for this URL, show this screen". In React Router you write that table as **route configuration** — a tree of routes, each pairing a path pattern with what to render. Given the URL `/projects/7/tasks/3`, the configuration determines that the app layout, the project 7 page and task 3 should all be on screen at once, nested inside each other, and that `projectId` is `"7"` and `taskId` is `"3"`.

Getting the configuration right has a large effect on the rest of the app. Well-nested routes keep sidebars and headers mounted while only the content area changes, give every screen a shareable URL, and make 404 handling automatic. Badly structured routes duplicate layout code in every page, remount everything on every click, and leave unknown URLs rendering a blank screen.

This lesson covers the five building blocks: [[b4-routes-component|Routes]] (the matcher), [[b4-route-component|Route]] (one entry in the table), [[b4-nested-routes|nested routes and Outlet]] (layouts), [[b4-dynamic-routes|dynamic routes]] (values in the URL) and [[b4-catch-all-route|catch-all routes]] (not found). The examples use React Router 7 (checked against 7.18); the same JSX API exists in version 6.

## Before you start

- **What client-side routing does** — see [[b4-react-router]].
- **A router component above your routes** — `BrowserRouter` or similar. See [[b4-router-types]].
- **JSX and component composition** — routes render elements, and layouts render children. See [[b4-jsx]] and [[b4-composition]].
- **URL paths** — segments separated by `/`. See [[b3-url-components]].

## The intuition

Picture the URL `/projects/7/tasks/3` as an address: country, city, street, house. Each level of nested routes handles one part of the address and renders its own frame: the app layout is the country (header and sidebar), the project page is the city (project title and tabs), and the task page is the house (the task details). Each frame has a hole in the middle — the `<Outlet />` — where the next level renders. Moving from task 3 to task 4 replaces only the house; the country and city frames stay where they are.

Matching is like a postal sorter that looks at the *whole* address and picks the most specific delivery route, rather than the first one that loosely fits.

## Routes {#b4-routes-component}

**`<Routes>`** is the component that looks at the current location, chooses the best-matching route from the `<Route>` children you give it, and renders that route's element (and its parents' elements, for nested routes). Wherever you place `<Routes>` in your tree, that is where the matched screen appears.

```jsx title="App.jsx"
import { Routes, Route } from "react-router";

export default function App() {
  return (
    <>
      <Header />
      <Routes>
        <Route path="/" element={<Home />} />
        <Route path="/about" element={<About />} />
        <Route path="/users/:id" element={<UserProfile />} />
      </Routes>
      <Footer />
    </>
  );
}
```

`Header` and `Footer` are outside `<Routes>`, so they render on every URL. Inside, exactly one branch of routes renders: at `/about` only `<About />`. If nothing matches, `<Routes>` renders nothing (and logs a warning in development) — which is why every app needs a [[b4-catch-all-route|catch-all route]].

### Ranking: the best match wins, not the first

Older routers (React Router 5's `<Switch>`, Express) pick the **first** route that matches, so you had to order routes carefully. React Router 6 and 7 instead **rank** every candidate and pick the most specific one. Roughly, each path segment earns points: a static segment such as `new` scores highest, a dynamic segment such as `:id` scores less, and a splat `*` scores least; an index route earns a small bonus. So for `/users/new`, `/users/new` beats `/users/:id` even if you write it second. You can therefore order routes in the way that reads best.

### `Routes` can appear more than once

You can render `<Routes>` in several places, for example a top-level one for pages and another inside a settings page for its sub-screens. A nested `<Routes>` matches paths **relative to the route that rendered it**, which only works if the parent's path ends with `/*` so that it accepts the extra segments:

```jsx title="Descendant routes"
<Routes>
  <Route path="/settings/*" element={<Settings />} />
</Routes>

function Settings() {
  return (
    <Routes>
      <Route path="profile" element={<Profile />} />   {/* /settings/profile */}
      <Route path="billing" element={<Billing />} />   {/* /settings/billing */}
    </Routes>
  );
}
```

These are called **descendant routes**. They are handy for splitting a large app by feature, but React Router cannot see them until `Settings` renders, so data-mode features such as loaders do not work for them. Prefer [[b4-nested-routes|nested `<Route>` children]] in one configuration when you can.

### The object form: `useRoutes` and data routers

The JSX `<Route>` tree is a convenient way to write an array of route objects. You can write the objects directly with `useRoutes`, which returns the matched element:

```jsx title="useRoutes"
import { useRoutes } from "react-router";

function App() {
  return useRoutes([
    { path: "/", element: <Home /> },
    { path: "users/:id", element: <UserProfile /> },
    { path: "*", element: <NotFound /> },
  ]);
}
```

The same object shape (with `Component`, `loader`, `action`, `errorElement`, `children` and `lazy`) is what `createBrowserRouter` takes in data mode, so route objects are the form to learn if you plan to use loaders.

## Route {#b4-route-component}

**`<Route>`** declares one entry in the route table: a path pattern, the element to render when it matches, and optionally child routes. A `<Route>` renders nothing on its own; it is configuration that `<Routes>` reads.

### Its main props

| Prop | Meaning |
|---|---|
| `path` | The pattern to match, e.g. `"about"`, `"users/:id"`, `"files/*"`. Relative to the parent route unless it starts with `/` |
| `element` | The React element to render when matched, e.g. `element={<About />}` |
| `Component` | Alternative to `element`: the component itself, `Component={About}` |
| `index` | Marks an **index route**: the child that renders at the parent's exact URL. Has no `path` and no children |
| `children` | Nested `<Route>`s, rendered in the parent's `<Outlet>` |
| `caseSensitive` | Match the path case-sensitively (the default is case-insensitive) |
| `loader`, `action`, `errorElement`, `lazy` | Data-mode features, used with `createBrowserRouter` |

`element` takes an element (`<About />`) so you can pass props: `element={<ProductList category="books" />}`. That replaced version 5's `component={About}`, which could not pass props without a workaround.

### Three kinds of route

**A path route** has a `path` and renders its element when the path matches: `<Route path="about" element={<About />} />`.

**An index route** has `index` instead of a path. It renders in the parent's outlet when the URL matches the parent exactly — the "default child". Under `<Route path="projects/:projectId">`, an index route renders at `/projects/7` and the `tasks/:taskId` sibling renders at `/projects/7/tasks/3`. Without an index route, the parent's outlet would be empty at `/projects/7`.

**A layout route** has an element but **no path**. It does not add anything to the URL; it only wraps its children in shared UI. This is how you give a group of routes the same layout without inventing a URL prefix:

```jsx title="Layout routes"
<Routes>
  <Route element={<MarketingLayout />}>
    <Route path="/" element={<Landing />} />
    <Route path="/pricing" element={<Pricing />} />
  </Route>
  <Route element={<AppLayout />}>
    <Route path="/dashboard" element={<Dashboard />} />
  </Route>
</Routes>
```

`/pricing` renders `MarketingLayout` with `Pricing` in its outlet; `/dashboard` renders `AppLayout` with `Dashboard`. Layout routes are also how [[b4-protected-routes]] guard a group of screens in one place.

### Relative paths

A child's path is joined onto its parent's: under `path="projects/:projectId"`, a child `path="tasks/:taskId"` matches `/projects/:projectId/tasks/:taskId`. Write child paths without a leading slash. (An absolute child path is allowed only if it starts with the full parent path; otherwise React Router throws an error during matching.) Relative paths keep the configuration readable and let you move a whole section to a new prefix by changing one parent.

### Route paths are not regular expressions

React Router 6 and 7 removed regular-expression paths. A path consists of static segments, `:dynamic` segments, optional segments ending in `?`, and a trailing `*`. If you need to validate a segment's format (only digits, say), match it as a dynamic segment and validate inside the component, rendering a not-found screen if it fails.

## Nested Routes & Outlet {#b4-nested-routes}

**Nested routes** are routes declared inside other routes, so that one URL renders a chain of components, each inside the previous one. **`<Outlet />`** is the component a parent route renders to mark where its matched child should appear. Together they implement shared layouts: the parent's UI stays mounted while the child changes.

### Why nesting matters

Look at a typical project-management screen. The top bar and sidebar appear on every page. Inside a project, the project title and its tabs (Overview, Tasks, Settings) appear on every project page. Inside that, the selected task is shown. Without nesting, every page component would have to render the top bar, sidebar, title and tabs itself — duplicating code and, worse, unmounting and remounting all of it on every navigation, which resets scroll positions, loses component state and re-runs effects. With nesting, each layer is rendered once by its own route, and navigation only replaces the innermost layer that changed.

### A complete example

```jsx title="nested-routes.jsx"
import { renderToString } from "react-dom/server";
import { MemoryRouter, Routes, Route, Outlet, useParams } from "react-router";

function AppLayout() {
  return <div>[layout <Outlet />]</div>;
}

function Project() {
  const { projectId } = useParams();
  return <span>{`project ${projectId} `}<Outlet /></span>;
}

function Task() {
  const { projectId, taskId } = useParams();
  return <b>{`task ${taskId} of ${projectId}`}</b>;
}

function Files() {
  const params = useParams();
  return <span>{`file path: ${params["*"]}`}</span>;
}

const routes = (
  <Routes>
    <Route path="/" element={<AppLayout />}>
      <Route index element={<span>dashboard</span>} />
      <Route path="projects/new" element={<span>new project form</span>} />
      <Route path="projects/:projectId" element={<Project />}>
        <Route index element={<i>overview</i>} />
        <Route path="tasks/:taskId" element={<Task />} />
      </Route>
      <Route path="files/*" element={<Files />} />
      <Route path="*" element={<span>404</span>} />
    </Route>
  </Routes>
);

const urls = ["/", "/projects/new", "/projects/7", "/projects/7/tasks/3",
  "/files/docs/a.pdf", "/projects/7/nope"];
for (const url of urls) {
  const html = renderToString(<MemoryRouter initialEntries={[url]}>{routes}</MemoryRouter>);
  console.log(url.padEnd(20), html.replace(/<[^>]+>/g, ""));
}
```

```output
/                    [layout dashboard]
/projects/new        [layout new project form]
/projects/7          [layout project 7 overview]
/projects/7/tasks/3  [layout project 7 task 3 of 7]
/files/docs/a.pdf    [layout file path: docs/a.pdf]
/projects/7/nope     [layout 404]
```

The output was produced by running this file with Node 22 and React Router 7.18 (the in-browser runner does not include `react-router`). The last line of the program strips HTML tags so only the text is printed. Walk through each URL:

- `/` matches the layout and its **index** child, so the outlet shows "dashboard".
- `/projects/new` could match `projects/new` or `projects/:projectId`. The static segment ranks higher, so "new project form" wins even though the dynamic route could have matched.
- `/projects/7` matches the layout, then `Project` with `projectId = "7"`, then `Project`'s index child, "overview".
- `/projects/7/tasks/3` matches three levels. `Task` reads **both** `projectId` and `taskId` — a child sees the params of all its parents.
- `/files/docs/a.pdf` matches the splat route; everything after `files/` is in `params["*"]`.
- `/projects/7/nope` matches no route under `Project`, so the top-level `*` route wins and renders inside the app layout.

```mermaid title="Matched chain for /projects/7/tasks/3"
flowchart LR
  A["AppLayout (path /)"] -->|"Outlet"| B["Project (projects/:projectId)"]
  B -->|"Outlet"| C["Task (tasks/:taskId)"]
```

### What stays mounted

When the user navigates from `/projects/7/tasks/3` to `/projects/7/tasks/4`, React compares the new tree with the old one. `AppLayout` and `Project` are the same elements in the same positions, so React keeps them mounted and their state intact. `Task` stays mounted as well, with new params: React does not remount a component only because a URL param changed. That is efficient, but it means **a component must react to param changes**, for example by including the param in effect dependencies. Navigating to `/projects/8` likewise keeps `Project` mounted with a new `projectId`. If you want a fresh component for each id (to reset all its state), give it a key: `<ProjectPage key={projectId} />` inside a small wrapper, as explained in [[b4-keys-state-reset]].

### Passing data to the child: `useOutletContext`

A parent layout often has data the child needs — the loaded project, say. `<Outlet context={value} />` passes it down, and the child reads it with `useOutletContext()`:

```jsx title="Outlet context"
import { Outlet, useOutletContext } from "react-router";

function Project() {
  const project = useProject();          // your data hook
  return (
    <section>
      <h1>{project.name}</h1>
      <Outlet context={project} />
    </section>
  );
}

function ProjectSettings() {
  const project = useOutletContext();
  return <p>Settings for {project.name}</p>;
}
```

This avoids fetching the same project twice, and is more explicit than a general-purpose context for data that belongs to one route section.

## Dynamic Routes {#b4-dynamic-routes}

A **dynamic route** is a route whose path contains a placeholder that matches any value in that position of the URL, such as `/users/:userId`. The placeholder is a **dynamic segment** (or URL parameter); the matched value is made available to the rendered components as a string, read with `useParams` ([[b4-use-params]]). One route can then serve every user, product or order instead of one route per record.

### The segment types

| Pattern | Matches | Does not match | Params |
|---|---|---|---|
| `users/:userId` | `/users/42`, `/users/ada` | `/users`, `/users/42/posts` | `{ userId: "42" }` |
| `users/:userId/posts/:postId` | `/users/42/posts/9` | `/users/42/posts` | `{ userId: "42", postId: "9" }` |
| `:lang?/docs` | `/docs`, `/en/docs` | `/en/fr/docs` | `{}` or `{ lang: "en" }` |
| `files/*` | `/files`, `/files/a/b.pdf` | `/file/a` | `{ "*": "a/b.pdf" }` |

A dynamic segment matches exactly **one** segment: no slashes. Values arrive URL-decoded and always as **strings** — `"42"`, not `42` — so convert and validate them before use.

An **optional segment** ends with `?` and may be absent; it is useful for language prefixes. Checked with React Router 7.18: `:lang?/docs` gives `{}` for `/docs` and `{"lang":"en"}` for `/en/docs`. Static segments can be optional too: `"users/edit?"`.

A **splat** (`*`) can only appear at the end of a path. It matches the rest of the URL, any number of segments, and stores the remainder under the key `"*"`. It is the tool for file browsers, documentation trees, and for passing a whole sub-URL to [[b4-routes-component|descendant routes]].

### When static and dynamic overlap

Ranking settles overlaps. `/users/new` and `/users/:userId` can coexist: `/users/new` goes to the static route, everything else to the dynamic one. Without ranking, a "new user" button would open a profile page for a user called "new" — a real bug in hand-written routers that check routes in order, like the tiny matcher in [[b4-spa-routing]].

### Validating what the URL gives you

The URL is user input. A user can type `/users/banana` or `/orders/-1`. The route matches anyway, because `:orderId` accepts anything, so the screen must validate the value and show a not-found state when it is wrong:

```jsx title="OrderPage.jsx"
import { useParams } from "react-router";

function OrderPage() {
  const { orderId } = useParams();
  const id = Number(orderId);
  if (!Number.isInteger(id) || id <= 0) {
    return <NotFound />;
  }
  return <OrderDetails id={id} />;
}
```

The same applies when the format is valid but the record does not exist: the API returns 404 and the page should show "order not found" instead of a broken screen. In data mode, a loader can `throw new Response("Not Found", { status: 404 })`, and the route's `errorElement` renders it.

## 404 / Catch-All Routes {#b4-catch-all-route}

A **catch-all route** is a route with `path="*"`. Because a bare splat matches any path but ranks lowest, it renders only when no other route matches, which makes it the place for a "page not found" screen.

```jsx title="Top-level catch-all"
<Routes>
  <Route path="/" element={<AppLayout />}>
    <Route index element={<Home />} />
    <Route path="projects/:projectId" element={<Project />} />
    <Route path="*" element={<NotFound />} />
  </Route>
</Routes>
```

Without it, an unknown URL makes `<Routes>` render nothing, so users see a blank area and assume the app is broken.

### Where to put it

Placing the catch-all **inside the layout route** (as above) renders the 404 page with the normal header and navigation, so the user can find their way back. Placing it at the top level, outside any layout, renders a bare page. You can also add catch-alls at deeper levels: a `*` child under `projects/:projectId` would render a "this project has no such tab" message inside the project layout, because the deepest matching splat wins over a shallower one. The example under [[b4-nested-routes]] showed the top-level splat catching `/projects/7/nope` when the project route had none.

### Not found has two causes

A catch-all handles **unknown URLs**. It does not handle **unknown records**: `/projects/999` matches `projects/:projectId` perfectly, so the catch-all never runs. The project page must show its own not-found state when the data lookup fails, as described under [[b4-dynamic-routes]]. Reuse the same `NotFound` component for both so the experience is consistent.

### What status code the user gets

In a client-rendered app the server answered the original request with `index.html` and status **200**, so the 404 page is only a 404 to human eyes. Search engines may index it as a real page (Google calls these "soft 404s"). If that matters, render on the server (React Router framework mode or Next.js can return a real 404 status), or at least add `<meta name="robots" content="noindex">` on the not-found screen. In React 19 you can render that `<meta>` tag directly inside the `NotFound` component; React hoists it into `<head>`.

> [!MISTAKE] Redirecting every unknown URL to the home page
> `<Route path="*" element={<Navigate to="/" />} />` hides broken links instead of telling the user something is wrong, and makes debugging bad links impossible. Show a not-found page with a link home instead.

## In real systems

- Large apps put the route tree in one file (or one array) so the entire URL structure can be read at a glance and reviewed in pull requests.
- Each top-level section usually has a layout route; authenticated sections share a guard route, see [[b4-protected-routes]].
- Route-level code splitting loads each page's code on demand with `React.lazy` or the data-router `lazy` property — see [[b4-route-lazy-loading]].
- URL design is treated as an API: changing a path breaks bookmarks and external links, so teams add redirect routes when they rename URLs, see [[b4-programmatic-navigation]].

## Common mistakes

**Forgetting `<Outlet />` in a parent route.** The URL changes, the parent renders, but the child never appears. Every route with children must render an outlet where they should go.

**Leading slashes in child paths.** `<Route path="/tasks/:taskId">` under `<Route path="/projects/:projectId">` throws an error beginning `Absolute route path "/tasks/:taskId" nested under path "/projects/:projectId" is not valid`. Write `tasks/:taskId`.

**Expecting a component to remount when a param changes.** Moving from `/users/1` to `/users/2` reuses the same component instance; effects that fetch data must list the id in their dependencies, or the screen shows user 1's data at user 2's URL.

**Treating params as numbers.** `useParams().id === 42` is always false; params are strings.

**Missing the `/*` on a parent of descendant routes.** `<Route path="/settings" element={<Settings />} />` with `<Routes>` inside `Settings` never matches `/settings/profile`. Use `path="/settings/*"` or, better, nested `<Route>` children.

## Interview perspective

**"How does React Router decide which route matches?"** It ranks routes by specificity — static segments over dynamic over splat, with a bonus for index routes — rather than taking the first match. Mention that this lets `/users/new` coexist with `/users/:id` regardless of order.

**"What are nested routes and why use them?"** One URL renders a chain of components connected by `<Outlet>`. Shared layouts stay mounted across navigations, avoiding duplicated code, lost state and refetching. Good answers mention index routes and pathless layout routes.

**"How do you handle 404s in a single-page application?"** A `*` route for unknown URLs, a not-found state in pages for unknown records, and an honest note about status codes: client-side 404 pages are served with 200 unless rendered on the server.

**Follow-up: "Two routes `/users/:id` and `/users/:name` — what happens?"** They are the same pattern with different names; both match the same URLs and rank equally, so one is unreachable. Distinguish them with a static segment, e.g. `/users/by-name/:name`.

## Practice

1. Design the route tree for a blog with a public area (`/`, `/posts/:slug`, `/tags/:tag`) and an admin area (`/admin`, `/admin/posts/new`, `/admin/posts/:id/edit`), each with its own layout and a 404 page that keeps the layout.
2. Predict which route renders for `/admin/posts/new`, `/admin/posts/5/edit`, `/admin/x` and `/posts`, then check by running the tree under `MemoryRouter`.
3. Add a `*` route inside the project section of the nested example so that `/projects/7/nope` shows "no such project tab" inside the project layout.

```quiz
Q: A config contains `<Route path="users/:id" ...>` written before `<Route path="users/new" ...>`. Which renders at `/users/new`?
- [ ] `users/:id`, with `id` set to `"new"`, because it is listed first
- [x] `users/new`, because static segments outrank dynamic ones regardless of order
- [ ] Both, one after the other
- [ ] Neither; React Router throws an error for ambiguous routes
> React Router 6 and 7 rank routes by specificity instead of taking the first match. A static segment scores higher than a dynamic one, so `users/new` wins. Taking the first match was React Router 5's `Switch` behaviour.
```

```quiz
Q: A parent route renders a header but the child page never appears, although the URL changes correctly. What is the most likely cause?
- [ ] The child route needs a leading `/`
- [ ] The router type must be `HashRouter` for nested routes
- [x] The parent's element does not render an `<Outlet />`
- [ ] Nested routes only work with `createBrowserRouter`
> Matching produced both the parent and the child, but the parent decides where the child goes by rendering `<Outlet />`. Without it, nothing renders the child. A leading slash on the child would cause an error, not a silent omission.
```

```quiz
Q: Which URL is matched by `files/*` and what is `params["*"]`?
- [ ] `/files/a/b.pdf`, with `params["*"]` equal to `"a"`
- [x] `/files/a/b.pdf`, with `params["*"]` equal to `"a/b.pdf"`
- [ ] Only `/files/a`, because `*` matches one segment
- [ ] No URL; `*` is only valid on its own
> A trailing splat matches any number of remaining segments and stores all of them, slashes included, under `"*"`. A dynamic segment such as `:name` would match just one segment.
```

## Quick revision {#quick-revision}

- **`<Routes>`** picks the best match among its `<Route>` children and renders it where `<Routes>` sits; no match renders nothing.
- Matching is **ranked** (static > dynamic > splat), not first-match; route order does not decide.
- **`<Route>`**: `path`, `element` (or `Component`), `index`, children, `caseSensitive`; data-mode: `loader`, `action`, `errorElement`, `lazy`.
- **Index route**: default child at the parent's exact URL. **Layout route**: no path, wraps children in shared UI.
- Child paths are **relative** (no leading `/`); no regex paths in v6/v7.
- **Nested routes + `<Outlet />`**: parents stay mounted; children see all parents' params; pass data with `<Outlet context>` / `useOutletContext()`.
- A param change re-renders the same component (no remount); include params in effect dependencies or key the component.
- Segments: `:id` (one segment, string, decoded), `:lang?` (optional), trailing `*` (rest of path in `params["*"]`).
- **`path="*"`** = catch-all 404; put it inside the layout; unknown records need their own not-found state; client 404s are HTTP 200 unless server-rendered.
- Descendant `<Routes>` need the parent path to end in `/*` and do not work with loaders.

## Key takeaways {#key-takeaways}

- Route configuration is a tree; each matched level renders a frame and an outlet for the next level.
- Ranking by specificity removes ordering bugs and lets static and dynamic routes coexist.
- Layout and index routes let the URL structure and the UI structure line up without duplicated code.
- URL params are untrusted strings: convert, validate, and show not-found when they are wrong.
- Every app needs a catch-all route, and every record page needs its own not-found state; neither produces a real 404 status without server rendering.
