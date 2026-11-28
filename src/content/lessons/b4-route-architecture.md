---
summary: Route architecture is how you organise an app's URLs, layouts, data loading, errors and access rules as a tree of routes. You will learn how nested, layout, index and pathless routes map to the UI, where to put loaders, guards and error boundaries, and how to structure route files so a growing app stays easy to change.
difficulty: intermediate
minutes: 50
objectives:
  - Explain how a URL matches a chain of nested routes and how each route renders through an outlet
  - Design a route tree with layout, index, pathless and catch-all routes for a realistic app
  - Choose where loaders, actions, error boundaries and access checks belong in the tree
  - Compare configuration-based, file-based and feature-folder route organisation
  - Decide which UI state belongs in the URL and model it with path and search parameters
---

## Introduction

When an app has five pages, routing is a list: this path shows that component. When it has fifty, with a dashboard layout, a marketing site, an authenticated area, per-project tabs, modals that should survive a refresh and pages that only admins can see, a flat list stops working. Layouts get duplicated in every page, data fetching for shared parts runs twice, one failing widget blanks the whole screen, and nobody can say where a new page should go.

**Route architecture** is the set of decisions that prevent this. It treats routes not as a lookup table but as a **tree** that mirrors the nesting of the user interface, and it gives each node in that tree clear responsibilities: which part of the screen it renders, what data it loads, what errors it catches and who may see it. It also covers how route code is organised on disk, and what state is kept in the URL.

The ideas here come from React Router (version 7 is assumed throughout) but they are not specific to it. Next.js's App Router ([[b4-next-app-router]]), TanStack Router and Remix all use the same model of nested routes with per-route data and error handling, so learning it once transfers.

## Before you start

- **React Router basics** — `Route`, `Link`, `Outlet` and params. See [[b4-react-router]], [[b4-nested-routes]] and [[b4-dynamic-routes]].
- **How SPAs change the URL** — the History API underneath client-side routing. See [[b3-history-api-spa]].
- **Route-level lazy loading** — the previous lesson, which this one builds on for splitting. See [[b4-route-lazy-loading]].
- **Error boundaries** — what they catch and what they miss. See [[b4-error-boundaries]].
- **Data fetching patterns** — why fetching before render matters. See [[b4-data-fetching]].

## The intuition

Look at any real app screen and you can see boxes inside boxes. The outer box has the logo, top bar and sign-out button. Inside it, a project area has a project header and a row of tabs. Inside that, the selected tab — say "Issues" — shows a list. Change the URL from `/projects/42/issues` to `/projects/42/settings` and only the innermost box changes; the outer two stay put.

A route tree is a description of those boxes. Each route owns one box, knows which piece of the URL selects it, and leaves a hole — the **outlet** — where its child's box goes. Matching a URL means walking from the outermost box inwards and choosing, at each level, which child fills the hole.

The analogy is exact for layout, which is why it is useful. It stretches when you add data and errors, but the same rule applies: each box loads the data only it needs and catches the errors only it can explain.

## The route tree

Here is a representative app expressed as a React Router data-router configuration:

```jsx title="router.jsx"
import { createBrowserRouter } from 'react-router';

export const router = createBrowserRouter([
  {
    path: '/',
    Component: RootLayout,          // header, footer, global providers
    ErrorBoundary: RootError,       // last line of defence
    children: [
      { index: true, Component: Home },
      { path: 'login', Component: Login },
      {
        id: 'app',
        loader: requireUser,        // pathless: guards everything below
        Component: AppShell,        // sidebar + outlet
        children: [
          {
            path: 'projects',
            children: [
              { index: true, Component: ProjectList, loader: projectListLoader },
              {
                path: ':projectId',
                Component: ProjectLayout,   // project header + tabs
                loader: projectLoader,
                ErrorBoundary: ProjectError,
                children: [
                  { index: true, loader: ({ params }) => redirect(`/projects/${params.projectId}/issues`) },
                  { path: 'issues', Component: Issues, loader: issuesLoader },
                  { path: 'settings', lazy: () => import('./routes/settings.jsx') },
                ],
              },
            ],
          },
        ],
      },
      { path: '*', Component: NotFound },
    ],
  },
]);
```

This configuration is a fragment: the components and loaders it names would live in their own files.

Several kinds of route appear here, and each solves a specific problem:

- A **layout route** has a component and children. `RootLayout`, `AppShell` and `ProjectLayout` render shared chrome and an `<Outlet />` where the matched child appears. Without layout routes, every page would render its own header and sidebar, and navigating between pages would remount them.
- An **index route** (`index: true`) is what renders in the parent's outlet when the URL matches the parent exactly. `/projects` shows `ProjectList`; without an index route, the outlet would be empty.
- A **pathless route** (the one with `id: 'app'`) has no `path`, so it adds no URL segment, but it still participates in matching. It is the place for something that applies to a *group* of URLs: here, an authentication check and the app shell, applied to every authenticated page without putting `/app` in the URL.
- A **path-only route** (`path: 'projects'` with no component) groups URLs under a prefix without adding a layout. Its outlet behaviour is automatic: a route without a component renders its child directly.
- A **dynamic segment** (`:projectId`) captures part of the URL as a parameter, read with `useParams()` or the loader's `params` argument ([[b4-router-params]]).
- A **catch-all** (`path: '*'`) matches anything no other route claims ([[b4-catch-all-route]]).

## How matching works

When the URL changes, the router finds the **branch** of the tree that matches: the list of routes from the root to a leaf whose paths, joined together, match the URL. Every route in that branch renders, each inside its parent's outlet. Below is a simplified matcher that shows the idea on a smaller tree:

```js title="match.js"
const routes = [
  {
    path: '/', id: 'root',
    children: [
      { index: true, id: 'home' },
      {
        path: 'projects', id: 'projects-layout',
        children: [
          { index: true, id: 'project-list' },
          { path: ':projectId', id: 'project' },
        ],
      },
      { path: '*', id: 'not-found' },
    ],
  },
];

// Returns the chain of routes from root to leaf, or null.
function match(routes, segments, params = {}) {
  for (const route of routes) {
    if (route.index) {
      if (segments.length === 0) return [{ id: route.id, params }];
      continue;
    }
    const parts = route.path === '/' ? [] : route.path.split('/');
    if (parts[0] === '*') return [{ id: route.id, params }];
    if (parts.length > segments.length) continue;
    const next = { ...params };
    const ok = parts.every((p, i) => p.startsWith(':')
      ? ((next[p.slice(1)] = segments[i]), true)
      : p === segments[i]);
    if (!ok) continue;
    const rest = segments.slice(parts.length);
    if (!route.children) {
      if (rest.length === 0) return [{ id: route.id, params: next }];
      continue;
    }
    const child = match(route.children, rest, next);
    if (child) return [{ id: route.id, params: next }, ...child];
  }
  return null;
}

for (const url of ['/', '/projects', '/projects/42', '/nope/x']) {
  const segs = url.split('/').filter(Boolean);
  const chain = match(routes, segs);
  console.log(url.padEnd(13), chain.map((m) => m.id).join(' > '),
    JSON.stringify(chain.at(-1).params));
}
```

```output
/             root > home {}
/projects     root > projects-layout > project-list {}
/projects/42  root > projects-layout > project {"projectId":"42"}
/nope/x       root > not-found {}
```

Notice that `/projects/42` produces three matches, not one, and the parameter is visible to every route at or below the level that captured it. That is the core of nested routing: one URL activates a whole branch.

This toy tries routes in order and takes the first match. React Router instead **ranks** all candidate branches and picks the most specific, so `/projects/new` beats `/projects/:projectId` regardless of the order you wrote them in, and a catch-all always loses to a real match. Do not rely on ordering for correctness in a real router.

## Giving each route its responsibilities

The power of the tree is that every concern can be attached at the level where it belongs.

### Data: one loader per box

A **loader** is a function the router calls before rendering a route, with the route's `params` and the `request`. Its result is read in the component with `useLoaderData()`. In the example, `projectLoader` fetches the project's name and permissions, used by the header and tabs; `issuesLoader` fetches only the issues. When the user navigates from issues to settings within the same project, the router re-runs only the loaders whose routes are new or whose params changed (plus all of them after an action), so the project data is not fetched again.

Because loaders for all matched routes run **in parallel**, nesting does not create a waterfall the way components that fetch in effects do ([[b4-effect-fetching-pitfalls]]). A child that needs its parent's data can read it with `useRouteLoaderData('app')` instead of fetching it again; this is why stable route `id`s are useful.

**Actions** are the write-side counterpart: a route's `action` runs when a `<Form>` in it is submitted or `useSubmit` is called, and the router then revalidates the loaders on the page. Put an action on the route that owns the data being changed, so the form, mutation and revalidation live together.

### Errors: boundaries at meaningful levels

Any route can have an `ErrorBoundary`. If a loader, action or render in that route throws, or in a child without its own boundary, the error boundary replaces that route's component *and everything below it*, while the routes above keep rendering. Read the error with `useRouteError()`; `isRouteErrorResponse(error)` tells you whether it was a thrown `Response` (such as a 404 from a loader) or an unexpected exception.

Place boundaries where an error has a sensible blast radius. The root boundary catches anything, but it replaces the whole screen. A boundary on `ProjectLayout` means a failing project request shows "Project not found" inside the app shell, with the sidebar still working. A boundary on a widget-heavy leaf route keeps the project header and tabs alive. Too many boundaries scatter error UI everywhere; too few turn small failures into blank pages.

### Access: guards in loaders, not in components

The pathless `app` route runs `requireUser` as its loader:

```js title="auth.js"
import { redirect } from 'react-router';

export async function requireUser({ request }) {
  const user = await getCurrentUser();
  if (!user) {
    const from = new URL(request.url).pathname;
    throw redirect(`/login?from=${encodeURIComponent(from)}`);
  }
  return user;
}
```

This is a fragment: `getCurrentUser` stands for your session lookup.

Running the check in a loader, before anything renders, means protected pages never flash for a signed-out user, and the child loaders never fire requests that would fail with 401. Throwing `redirect` stops the navigation and goes to the login page with a `from` parameter so the user can be returned afterwards. Putting the guard on a pathless parent applies it to every route below with one line, and adding a new protected page requires no extra code. This pattern is covered in more depth in [[b4-protected-routes]] and [[b4-auth-routing]].

> [!IMPORTANT] Client guards are not security
> A route guard decides what the UI shows. Anyone can call your API directly, so the server must still check authentication and authorisation on every request. Treat client guards as user experience, not protection.

One caveat: loaders do not re-run on every render, so a guard in a parent loader is not re-checked when navigating between its children unless revalidation is triggered. If permissions change during a session, revalidate after the change or check again in the affected child's loader.

### Metadata: the `handle` property

Routes can carry arbitrary static data in `handle`, and `useMatches()` returns every matched route with its handle and loader data. This is how breadcrumbs, page titles and "which nav item is active" are usually built: each route declares `handle: { crumb: (data) => data.project.name }`, and one component in the root layout maps over the matches. The tree, rather than each page, becomes the source of truth for navigation metadata.

## What belongs in the URL

A route architecture also decides which UI state lives in the URL. The test is: **should this survive a refresh, be shareable as a link, and work with the back button?** If yes, it belongs in the URL.

- **Path parameters** identify *which resource* is shown: `/projects/42/issues/7`. They define the page.
- **Search parameters** hold *how* it is shown: filters, sort order, page number, the selected tab of a non-routed tab bar, an open search query. `/projects/42/issues?status=open&sort=updated`. Read and update them with `useSearchParams()`; changing them is a navigation, so loaders that read `request.url` re-run and the back button undoes the change ([[b3-urlsearchparams]]).
- **Component state** holds what is ephemeral: whether a dropdown is open, text typed into an unsaved field, hover state.

A common judgement call is modals. A "new issue" dialog that should open from a link and survive a refresh deserves a route (`/projects/42/issues/new`, rendered as a child of `Issues` in its outlet so the list stays behind it). A confirmation dialog does not.

Keeping filter state in search parameters rather than in a store also removes a whole class of synchronisation bugs: there is one source of truth, and it is the URL ([[b4-state-kinds]]).

## Organising route code

The tree above was written as one configuration object. As the app grows, the question becomes where the code for each route lives. There are three common answers.

**Configuration-based routing** keeps the tree in one or a few files and imports route modules from elsewhere. The shape of the whole app is visible in one place, which makes it easy to review and to reason about nesting. The risk is a giant file; the usual remedy is for each feature to export its own subtree (`projectRoutes`) that the root configuration composes.

**File-based routing** derives the tree from the folder structure. React Router framework mode supports this through `@react-router/fs-routes`, and Next.js's App Router uses folders as route segments. Adding a page is adding a file, and every route is automatically a code-split module. The cost is that conventions (special file names, folder prefixes for pathless layouts) must be learned, and the full tree is less visible.

React Router framework mode's default is a middle ground: a small `app/routes.ts` file declares the tree with helper functions, and each entry points at a route module file:

```ts title="app/routes.ts"
import { type RouteConfig, index, layout, prefix, route } from '@react-router/dev/routes';

export default [
  index('routes/home.tsx'),
  route('login', 'routes/login.tsx'),
  layout('routes/app-shell.tsx', [
    ...prefix('projects', [
      index('routes/projects/list.tsx'),
      route(':projectId', 'routes/projects/layout.tsx', [
        route('issues', 'routes/projects/issues.tsx'),
        route('settings', 'routes/projects/settings.tsx'),
      ]),
    ]),
  ]),
  route('*', 'routes/not-found.tsx'),
] satisfies RouteConfig;
```

This needs the React Router framework build and is not runnable here. Each route module exports `default` (the component), and optionally `loader`, `action`, `ErrorBoundary`, `meta` and so on, and the build generates types for each module's params and loader data.

Whichever style you pick, a **route module** should stay thin: read params and loader data, compose feature components, and handle the route's errors. Business logic and reusable UI belong in feature folders ([[b4-component-boundaries]]) that routes import. This keeps routes replaceable — moving a page to a new URL changes one line in the tree, not the feature code.

## How it works internally

On each navigation a data router performs roughly these steps. It matches the new location to a branch and compares it with the current branch to work out which routes are new, which stayed but whose params changed, and which are unchanged. It resolves any `lazy` routes in the new branch, then calls the loaders that need to run, all in parallel, passing an `AbortSignal` so that a newer navigation cancels obsolete requests. If any loader throws a redirect, it starts a new navigation to that location. If one throws an error, it records the error against the nearest route with an `ErrorBoundary`. When everything settles, it commits the new state in a transition, and React renders the branch: each layout's `<Outlet />` renders the next match, unchanged layouts keep their state, and new routes mount.

```mermaid title="One navigation through a nested route tree"
flowchart TD
    A["URL changes"] --> B["Match branch"]
    B --> C["Resolve lazy routes"]
    C --> D["Run loaders in parallel"]
    D --> E{"Redirect thrown?"}
    E -- yes --> A
    E -- no --> F{"Error thrown?"}
    F -- yes --> G["Render nearest ErrorBoundary"]
    F -- no --> H["Commit and render outlets"]
```

The comparison step is why architecture affects performance. Data loaded high in the tree survives navigation between its children; data loaded low is refetched as the user moves around. Put each piece of data on the deepest route that needs it, but no deeper than the level at which it stays the same across child navigations.

## In real systems

A typical production React app has three or four layout levels: a root with providers and the global error boundary; separate public and authenticated shells, implemented as pathless layout routes; and feature layouts such as a project or account area with tabs. Each feature exports its own route subtree, owns its loaders and actions, and is code-split at its top route. Breadcrumbs and titles come from `handle` and `useMatches()`. Search parameters carry list filters and pagination, so links into filtered views can be shared in chat and bookmarked.

Teams also write tests at the router level ([[b4-testing-router]]), rendering a memory router with the real route tree to check that guards redirect, that 404s render the not-found page, and that error boundaries contain failures. Accessibility concerns such as moving focus and announcing the new page after navigation are handled once, in the root layout ([[b4-route-accessibility]]).

## Trade-offs and alternatives

| Choice | Benefit | Cost |
|---|---|---|
| Deep nesting | Shared layouts and data stay mounted; precise error containment | More files and indirection; harder to see the whole page |
| Flat routes | Simple to read | Duplicated layouts and refetching; one error blanks the page |
| Loaders | Parallel fetching before render; no flash of empty UI | Coupled to the router; components less reusable on their own |
| Component fetching with a query library | Components self-contained; good caching | Waterfalls unless you prefetch from loaders |
| Config file routing | Whole tree visible; explicit | Large file to maintain |
| File-based routing | Convention, automatic splitting | Conventions to learn; tree implicit |

Many teams combine loaders with a server cache ([[b4-server-cache]], [[b4-tanstack-query]]): the loader calls `queryClient.ensureQueryData(...)` so fetching starts at navigation time, and components read the same data through the query library, getting caching and background refresh as well.

## Common mistakes

**Rendering layout chrome in every page.** Each page imports `<Header />` and `<Sidebar />`, so they remount on every navigation and lose their state. Move shared chrome into a layout route with an `<Outlet />`.

**Forgetting the index route.** Visiting `/projects` renders the layout with an empty content area. Add an index route, or a redirect index route that sends users to a default tab.

**Guarding in a component with `useEffect`.** The protected page renders first, fires its own requests and then redirects, causing a flash and 401 errors. Guard in a loader on a pathless parent.

**Keeping filters in component state.** Refreshing or sharing the link loses the view, and back does not undo a filter change. Put them in search parameters.

**One error boundary at the root only.** A broken widget replaces the whole app. Add boundaries at the layout levels where a partial failure still leaves a usable screen.

**Business logic in route files.** Routes become hard to move and features hard to reuse. Keep routes thin and import from feature folders.

## Interview perspective

**"How would you structure routing for a large dashboard app?"** Describe a tree: root layout with providers and the global error boundary; a pathless authenticated layout with a guard loader; feature layouts with their own loaders and error boundaries; leaf routes for pages, lazy-loaded. Mention that URLs hold resource identity and view state, and that features export their own subtrees.

**"Where would you put an authentication check, and why?"** In the loader of a pathless parent route, so it runs before any protected code renders or fetches, applies to all children automatically, and can throw a redirect with a return URL. Then add that the server still enforces access.

**Follow-up: "Why do nested routes not cause fetch waterfalls?"** Because the router matches the full branch first and runs all matched loaders in parallel, rather than each component discovering its data when it mounts.

## Practice

1. Draw the route tree for an email client with folders, a message view, compose as a route-backed modal, and settings with three tabs. Mark which routes are layouts, index, pathless and dynamic.
2. Implement the tree from this lesson with a memory router and dummy loaders. Navigate between `issues` and `settings` and log which loaders run each time.
3. Make the project loader throw a 404 `Response` for an unknown id, and show "Project not found" inside the app shell while the sidebar keeps working.
4. Move a list's filter and sort state from `useState` into search parameters, and check that refresh, sharing and the back button all preserve it.
5. Build breadcrumbs from `handle` and `useMatches()` for the project area.

```quiz
Q: What does a pathless layout route add to the app?
- [ ] A new URL segment that groups its children
- [x] Shared UI, data or guards for a group of routes without changing their URLs
- [ ] A fallback that renders when no other route matches
> A pathless route has no `path`, so it adds nothing to the URL, but it still sits in the matched branch, so its component, loader and error boundary apply to every child. A catch-all `*` route is what handles unmatched URLs.
```

```quiz
Q: The user navigates from `/projects/42/issues` to `/projects/42/settings`. Which loaders does a React Router data router normally run (assuming no action was submitted)?
- [ ] Every loader in the matched branch, from the root down
- [x] Only the loader for the newly matched `settings` route
- [ ] None, because loaders run only on the first page load
> Parent routes stayed matched with the same params, so their data is reused. Only routes that are new to the branch, or whose params changed, run their loaders; after an action, the router revalidates all of them.
```

```quiz
Q: Which piece of state should most likely live in search parameters?
- [ ] Whether a dropdown menu is open
- [ ] The text in an unsaved comment box
- [x] The active filter and sort order of a list
> Filters and sort order define a view the user may refresh, bookmark or share, and changing them should be undoable with back. A dropdown's open state and unsaved input are ephemeral and belong in component state.
```

## Quick revision {#quick-revision}

- A route tree mirrors nested UI; each route renders one box and an `<Outlet />` for its child.
- A URL matches a whole branch (root to leaf); every route in it renders; params are visible at and below the capturing level.
- Route kinds: layout (component + children), index (parent's exact URL), pathless (no segment; group guards/layouts), dynamic `:param`, catch-all `*`.
- React Router ranks matches by specificity; order does not decide the winner.
- Loaders run before render, in parallel across the branch; only new or param-changed routes reload on navigation; all revalidate after an action.
- `ErrorBoundary` on a route replaces that route and below; place them at meaningful levels.
- Guard in a pathless parent's loader with `throw redirect(...)`; the server must still enforce access.
- `handle` + `useMatches()` build breadcrumbs and titles.
- URL test: survive refresh, shareable, back-button friendly → path (which resource) or search params (how it is shown).
- Organise as config, file-based or `routes.ts` with route modules; keep route modules thin.

## Key takeaways {#key-takeaways}

- Route architecture treats routes as a tree that mirrors the nested boxes of the UI.
- Each route owns its slice of layout, data, errors and access rules, attached at the level where they belong.
- Nested data routers avoid fetch waterfalls by matching the full branch first and loading in parallel.
- Guards belong in loaders before render, and they improve experience rather than provide security.
- The URL is the source of truth for anything a user would expect to refresh, share or go back to.
- Thin route modules over feature folders keep pages easy to move as the app grows.
