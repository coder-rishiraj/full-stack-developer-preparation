---
summary: Route-level lazy loading downloads the code for a page only when the user is about to visit it. You will learn how dynamic import, React.lazy and React Router's route `lazy` property split an app by route, how to avoid the code-then-data waterfall, and how to handle preloading, loading states and chunk failures after a deploy.
difficulty: intermediate
minutes: 50
objectives:
  - Explain how a dynamic import becomes a separate chunk and why routes are the natural split points
  - Implement route splitting with React.lazy and Suspense, and with React Router's route lazy property
  - Compare the code-then-data waterfall with parallel loading and choose the approach that avoids it
  - Design preloading, pending UI and retry behaviour for lazily loaded routes
  - Debug chunk-load failures that appear after a new deployment
---

## Introduction

A single-page application ships its JavaScript to the browser before it can show anything interactive. If every page of the app lives in one bundle, a visitor who only wants the login screen still downloads the admin dashboard, the charting library used on the reports page and the rich-text editor used on the settings page. On a fast laptop that is a short delay. On a mid-range phone over a mobile connection, the browser must download, parse and compile all of it before the first page responds, and that cost lands directly on metrics such as Largest Contentful Paint and Interaction to Next Paint ([[b3-core-web-vitals]]).

**Route-level lazy loading** fixes this by cutting the bundle along the app's routes. Each page's code goes into its own file, called a **chunk**, and the browser downloads a chunk only when the user navigates to (or is about to navigate to) that route. The first visit pays for the shell and the current page; everything else is fetched on demand.

Routes are the right place to cut because they match how people use an app: a session touches a few pages, rarely all of them, and a navigation is a moment when the user already expects a short wait. Splitting inside a page is possible too ([[b4-code-splitting]], [[b4-lazy-loading]]), but route splitting gives the largest saving for the least design effort, which is why it is usually the first optimisation applied to a growing React app.

This lesson covers the whole path: how the bundler creates chunks, the two ways to wire them into React Router, why naive lazy loading creates a request waterfall, and the production problems — pending states, preloading and deploy-time chunk failures — that decide whether lazy loading feels fast or broken.

## Before you start

- **Dynamic `import()`** — the language feature every technique here is built on. See [[b1-dynamic-import]].
- **Client-side routing** — what a route is and how the URL maps to components. See [[b4-spa-routing]] and [[b4-react-router]].
- **Suspense** — how React shows a fallback while something is loading. See [[b4-suspense]] and [[b4-suspense-lazy]].
- **Bundles and chunks** — helpful background on what a bundler outputs. See [[b4-bundle-splitting]] and [[b3-bundle-size]].
- **Transitions** — used to keep the old page on screen while the new one loads. See [[b4-transitions]].

## The intuition

Think of a museum that keeps most of its collection in storage. The entrance hall is always set up, because everyone walks through it. A gallery is set up when a visitor heads towards it. If the museum is clever, it starts preparing a gallery as soon as someone reads its sign in the corridor, so by the time they arrive the lights are already on.

The entrance hall is the **app shell**: the layout, navigation and router that every page needs. Each gallery is a **route chunk**. Reading the sign is **preloading** on hover or focus. And the moment between the visitor arriving and the gallery being ready is the **pending state**, which you must design rather than leave to chance.

The analogy stops working in one place. A gallery that has been set up stays set up: once a chunk is downloaded, the browser keeps the module in memory for the rest of the session, so returning to that route costs nothing. But if the museum is rebuilt overnight (a new deployment), the old gallery plans may point at rooms that no longer exist. That case has its own section below.

## From dynamic import to chunk

A static import at the top of a file is resolved at build time. The bundler follows it and puts the imported module in the same output as the importer:

```js
import { ReportsPage } from './pages/ReportsPage.js'; // always in the main bundle
```

A **dynamic import** is an expression that runs at run time and returns a promise for the module's namespace object:

```js
const mod = await import('./pages/ReportsPage.js'); // mod.ReportsPage, mod.default ...
```

Bundlers such as Vite (which uses Rollup for production builds) and webpack treat each dynamic `import()` with a literal path as a **split point**. The imported module, and everything it imports that the main bundle does not already contain, is written to a separate file with a content hash in its name, such as `ReportsPage-4f1c2a.js`. The call site is rewritten to fetch that file. Modules shared by several chunks are moved into a common chunk so they are downloaded once.

Two details matter later. First, the path must be statically analysable. `import('./pages/' + name + '.js')` forces the bundler to guess which files could match, and many setups either include them all or warn. Write one literal `import()` per route. Second, the **hash in the file name** changes whenever the chunk's content changes. That is what makes long-term caching safe ([[b3-cache-busting]]), and it is also what causes deployment failures, as you will see.

The browser fetches a chunk with an ordinary request. Vite also injects `<link rel="modulepreload">` hints, or their equivalent at run time, for a chunk's own dependencies, so that the chunk and the modules it needs are requested together instead of one after another ([[b3-modulepreload]]).

## Splitting routes with React.lazy

The simplest way to split a route is React's built-in **`React.lazy`**. You give it a function that returns a dynamic import, and it returns a component that React can render once the import finishes:

```jsx title="routes.jsx"
import { lazy, Suspense } from 'react';
import { BrowserRouter, Routes, Route } from 'react-router';
import Layout from './Layout.jsx';
import Home from './pages/Home.jsx'; // the landing page stays in the main bundle

const Reports = lazy(() => import('./pages/Reports.jsx'));
const Settings = lazy(() => import('./pages/Settings.jsx'));

export default function App() {
  return (
    <BrowserRouter>
      <Suspense fallback={<p>Loading page…</p>}>
        <Routes>
          <Route element={<Layout />}>
            <Route index element={<Home />} />
            <Route path="reports" element={<Reports />} />
            <Route path="settings" element={<Settings />} />
          </Route>
        </Routes>
      </Suspense>
    </BrowserRouter>
  );
}
```

This block is a fragment of a real project: it imports page files and `react-router`, which the in-page runner does not provide.

Walk through what happens when the user clicks a link to `/reports`. The router renders `<Reports />`. The first time React renders a lazy component, it calls the function you passed, which starts the download. The component is not ready, so it **suspends**: React stops rendering that subtree and shows the fallback of the nearest `<Suspense>` boundary above it. When the promise resolves, React renders again and this time the module is there. React stores the resolved module inside the lazy component, so every later render, and every later visit to `/reports`, uses it with no request.

Three rules come with `React.lazy`:

1. **The promise must resolve to an object with a `default` property** holding a component. If a page uses a named export, adapt it: `lazy(() => import('./Reports.jsx').then((m) => ({ default: m.Reports })))`.
2. **Declare lazy components at module top level**, never inside another component. Calling `lazy()` during render creates a new component type on every render, so React unmounts and remounts it and loses its state.
3. **There must be a `<Suspense>` boundary above it.** Where you put the boundary decides what the user sees. In the example above the boundary wraps the whole `<Routes>`, so the layout and navigation disappear behind "Loading page…" during the first visit to each lazy route. Moving the boundary inside `Layout`, around its `<Outlet />`, keeps the header and sidebar on screen and replaces only the page area. That is almost always what you want.

### Keeping the old page visible

Even with the boundary in the right place, showing a fallback on every navigation produces a flash: the user clicks, the page area blanks to a spinner for 150 ms, then the new page appears. React has a rule that addresses this. If an update that causes a suspension is marked as a **transition** ([[b4-start-transition]]), React keeps showing the existing content instead of switching to an already-visible boundary's fallback, and renders the new screen once it is ready.

React Router's navigations are wrapped in `startTransition` (React Router v7 does this by default for its own state updates), so in practice a lazy route usually leaves the previous page on screen while its chunk downloads. You then show progress with a subtle indicator, such as a top progress bar driven by the router's navigation state, rather than a full fallback. The first ever load of the app is different: there is no previous page, so the fallback shows.

## The waterfall problem

`React.lazy` has a structural weakness. The router does not know the route is lazy; it only knows it rendered an element. So the sequence for a page that also needs data looks like this:

1. The user clicks the link.
2. React renders the route, the lazy component suspends, and the chunk download starts.
3. The chunk arrives, the component renders for the first time, and its effect (or its data hook) starts the API request.
4. The data arrives and the page renders with content.

Steps 2 and 3 run one after the other even though nothing about the API request depends on the code. This is a **request waterfall**, and you can measure its cost with a small simulation of a 200 ms chunk and a 300 ms API call:

```js title="waterfall.js"
const wait = (ms, v) => new Promise((r) => setTimeout(() => r(v), ms));
const loadCode = () => wait(200, 'code');   // route chunk
const loadData = () => wait(300, 'data');   // API request

async function waterfall() {          // component fetches its data after it mounts
  const t = Date.now();
  await loadCode();
  await loadData();
  return Date.now() - t;
}
async function parallel() {           // router starts both on navigation
  const t = Date.now();
  await Promise.all([loadCode(), loadData()]);
  return Date.now() - t;
}

(async () => {
  const w = await waterfall();
  const p = await parallel();
  console.log('waterfall ~', Math.round(w / 100) * 100, 'ms');
  console.log('parallel  ~', Math.round(p / 100) * 100, 'ms');
})();
```

```output
waterfall ~ 500 ms
parallel  ~ 300 ms
```

The sequential version costs the *sum* of the two delays; the parallel version costs the *maximum*. With slower networks and nested routes, each of which might lazily load its own code and then its own data, the sum grows level by level. The fix is to let something that runs *before* rendering — the router — know about both the code and the data, so it can start them together. That is what the next approach does. (Timings in the simulation are rounded because timers are not exact.)

## The route `lazy` property in React Router

React Router's data routers (`createBrowserRouter` and friends, introduced in v6.4 and the standard way to configure routes in v7) accept a **`lazy`** property on each route object. Instead of lazy-loading a component, you lazy-load *the route definition itself*: its component, loader, action, error boundary and anything else.

```jsx title="router.jsx"
import { createBrowserRouter, RouterProvider } from 'react-router';
import Layout from './Layout.jsx';
import Home from './pages/Home.jsx';

const router = createBrowserRouter([
  {
    path: '/',
    Component: Layout,
    children: [
      { index: true, Component: Home },
      {
        path: 'reports',
        // Downloaded on first navigation to /reports.
        lazy: async () => {
          const { loader, Component, ErrorBoundary } = await import('./pages/reports.jsx');
          return { loader, Component, ErrorBoundary };
        },
      },
    ],
  },
]);

export default function App() {
  return <RouterProvider router={router} />;
}
```

And the route module it points at:

```jsx title="pages/reports.jsx"
export async function loader() {
  const res = await fetch('/api/reports');
  if (!res.ok) throw new Response('Reports unavailable', { status: res.status });
  return res.json();
}

export function Component() {
  const reports = useLoaderData();
  return <ReportTable rows={reports} />;
}

export function ErrorBoundary() {
  return <p>Could not load reports.</p>;
}
```

Both blocks are fragments of a project that uses `react-router`; they are not runnable in the page runner.

Here is the important difference. When the user navigates to `/reports`, the router matches the URL against the route tree *before rendering anything*. It sees that the matched route has a `lazy` function, calls it, merges the returned properties into the route, and then runs the loader. For all matched routes it does this in parallel, so a parent route's loader and a child route's lazy import run at the same time. Rendering happens only once the code and data are both ready, and because navigations are transitions, the old page stays on screen meanwhile.

You might notice that in this example the loader lives *inside* the lazy module, so the data request still waits for the chunk. That is a real, smaller waterfall: one chunk, then one fetch, instead of chunk, render, effect, fetch, and it no longer stacks across nested levels because all matched routes start at once. When even that matters, you have two options:

- Keep the **loader in the main bundle** (it is usually small) and lazy-load only the component. The loader then starts immediately while the chunk downloads.
- Use the **object form of `lazy`**, added in React Router 7.5, where each property gets its own loader function: `lazy: { loader: async () => (await import('./reports.loader.js')).loader, Component: async () => (await import('./reports.jsx')).Component }`. The router calls these independently, so the loader's small chunk can arrive and start fetching while the larger component chunk is still downloading.

Some properties cannot be lazy, because the router needs them to match a URL before any code is loaded: `path`, `index`, `children` and `id` (and the route's case-sensitivity) must be defined statically. This is also why a route tree is usually declared up front even when every page is lazy: matching needs the whole shape.

In React Router's framework mode (the successor to Remix), you do not write `lazy` at all. Each entry in `app/routes.ts` points at a route module file, and the build splits every route module into its own chunk automatically.

## Preloading

Lazy loading moves the download from "on first load" to "on navigation". **Preloading** moves it to slightly *before* navigation, using signals that the user is about to go somewhere: hovering a link, focusing it with the keyboard, the link scrolling into view, or the app being idle after the first page has rendered.

The key requirement is that preloading and rendering share **one** download. Dynamic `import()` already helps here: the browser's module map caches a module by URL, so two `import()` calls for the same chunk produce one network request. But if you wrap lazy loading in your own helper, keep that guarantee explicit by storing the promise:

```js title="preload.js"
// Simulates a bundler chunk: loading takes time and is counted.
let downloads = 0;
function fakeImport(name, ms) {
  return () => new Promise((resolve) => {
    downloads++;
    console.log(`download start: ${name}`);
    setTimeout(() => resolve({ default: `<${name} page>` }), ms);
  });
}

// One promise per route: preload and render share it.
function lazyRoute(load) {
  let promise = null;
  return {
    preload() {
      promise ??= load();
      return promise;
    },
  };
}

const reports = lazyRoute(fakeImport('Reports', 100));

reports.preload();                        // user hovers the link
setTimeout(async () => {                  // user clicks 30 ms later
  const mod = await reports.preload();    // reuses the in-flight download
  console.log('rendered', mod.default, '| downloads:', downloads);
}, 30);
```

```output
download start: Reports
rendered <Reports page> | downloads: 1
```

The hover starts the 100 ms download; the click 30 ms later attaches to the same promise, so the user waits only the remaining 70 ms and only one request is made. With `React.lazy`, the same pattern works by passing `() => reports.preload()` as the lazy loader and calling `reports.preload()` from the link's `onMouseEnter` and `onFocus` handlers.

React Router has this built in for framework mode: `<Link prefetch="intent">` preloads the route's modules (and, in framework mode, its data) on hover or focus, `prefetch="viewport"` when the link is visible, and `prefetch="render"` as soon as the link renders. In plain data mode you can call your own preload helper from the same events.

Preloading is a bet. Each preloaded chunk costs bandwidth and some main-thread time to parse. Preload on intent (hover and focus) freely; preload on viewport or on render only for links that most users actually follow, and respect the user's data-saving preference where the browser exposes it.

## Choosing what to split

Not every route should be lazy. A route's code belongs in the main bundle when nearly every visitor needs it: the landing page, the login page, the layout and the error page that shows when something else fails. Making those lazy adds a request to the critical path for no saving.

Good candidates are routes that are **large** (a chart library, a code editor, a map), **rarely visited** (admin, billing, account deletion) or **only for some users** (role-specific areas). A useful first pass is to look at the bundle analyser output ([[b4-bundle-optimization]]) and split any route whose own code and unique dependencies are a meaningful fraction of the total.

Splitting too finely has its own cost. Each chunk is a request, with header overhead and, on HTTP/1.1, a connection limit. Tiny chunks also compress worse than one larger file. A sensible default is one chunk per top-level feature or page, not one per component.

## When chunks fail to load

A dynamic import is a network request, so it can fail. There are two very different reasons.

The first is an ordinary network failure: a dropped connection, a timeout, a captive portal. Retrying a moment later usually works. The browser's module map remembers a failed import for that URL in some engines, so a retry of the exact same `import()` may fail again without a new request; retrying with a fresh query string avoids that but bypasses the bundler's rewriting, so many teams prefer a full page reload as the final fallback. A small retry wrapper with backoff handles the transient case:

```js title="retry.js"
let attempts = 0;
// Fails twice (a flaky network), then succeeds.
const flakyImport = () => {
  attempts++;
  return attempts < 3
    ? Promise.reject(new TypeError('Failed to fetch dynamically imported module'))
    : Promise.resolve({ default: 'Settings' });
};

async function importWithRetry(load, retries = 2, delayMs = 50) {
  try {
    return await load();
  } catch (err) {
    if (retries === 0) throw err;
    console.log(`attempt failed (${err.message}); retrying`);
    await new Promise((r) => setTimeout(r, delayMs));
    return importWithRetry(load, retries - 1, delayMs * 2);
  }
}

importWithRetry(flakyImport).then((m) => console.log('loaded', m.default,
  'after', attempts, 'attempts'));
```

```output
attempt failed (Failed to fetch dynamically imported module); retrying
attempt failed (Failed to fetch dynamically imported module); retrying
loaded Settings after 3 attempts
```

The error message shown is the one Chromium-based browsers use; Firefox and Safari word it differently, so never detect chunk errors by matching exact text across browsers.

The second reason is a **deployment skew**. A user opens the app at 9:00 and receives `index-a1.js`, which knows that the reports page lives in `Reports-4f1c.js`. At 9:30 you deploy; the new build's reports chunk is `Reports-9b7e.js`, and if your hosting replaces the old files, `Reports-4f1c.js` now returns 404. At 9:45 the user clicks "Reports". Their running app asks for the old file, which no longer exists. Retrying cannot fix this: the only cure is to load the new version of the app.

Practical defences, usually combined:

- **Keep old assets for a while.** Deploy hashed files alongside the previous build's files instead of deleting them, so a tab opened before the deploy can still fetch its chunks. This removes most failures.
- **Reload on chunk failure.** Catch the error (in the route's error boundary, or in Vite through the `vite:preloadError` event on `window`, available since Vite 4.4) and do a single full reload, guarded by a flag in `sessionStorage` so a genuinely broken deploy does not cause a reload loop.
- **Show an honest error.** If the reload also fails, the route's error boundary ([[b4-error-boundaries]]) should say that the page could not be loaded and offer a retry button, not show a blank screen.

> [!WARNING] A lazy route without an error boundary
> If a lazy import rejects and no error boundary handles it, React Router shows its default error screen, and with `React.lazy` outside a router the error propagates to the root and unmounts the app. Every lazy route should sit under an error boundary.

## How it works internally

It helps to see where each piece lives. At build time the bundler turns each `import()` into a reference to a hashed chunk URL and records which shared chunks each one needs. At run time, calling the import inserts a module script request (plus preload hints for its dependencies); the browser fetches, parses and evaluates the module, and the promise resolves with the module's exports. The browser's module map caches the evaluated module by URL, which is why a second import is instant.

`React.lazy` stores a small state machine on the lazy component: *uninitialised*, *pending* (holding the promise), *resolved* (holding the module) or *rejected* (holding the error). Rendering an uninitialised or pending lazy component throws the promise, which is how Suspense learns it must wait. Rendering a rejected one throws the error to the nearest error boundary. Once resolved, the lazy component simply renders the default export.

A data router does the work earlier. On navigation it matches the URL to a list of routes, and for each matched route with an unresolved `lazy` it calls the function, then merges the result into the route object and marks it resolved so the function is never called again. Loaders run once their route's lazy work is done. The router updates its navigation state to `"loading"` while this happens, which is what you read with `useNavigation()` to drive a pending indicator, and commits the new matches only when everything is ready.

```mermaid title="Navigating to a lazy route in a data router"
sequenceDiagram
    participant U as User
    participant R as Router
    participant B as Browser
    participant A as API
    U->>R: click /reports
    R->>R: match URL to routes
    par parent loader
        R->>A: GET parent data
    and child lazy
        R->>B: import reports chunk
        B-->>R: loader + Component
        R->>A: GET /api/reports
    end
    A-->>R: data
    R->>U: render new page (old page shown until now)
```

## In real systems

Most production React apps follow the same pattern: the shell, landing page and authentication pages are eager; each feature area is a lazy route; heavy third-party libraries used by one page end up inside that page's chunk automatically because only that chunk imports them. Teams watch the main bundle size in CI and treat a jump as a regression.

On top of that, product apps add intent preloading to primary navigation links, a global progress bar tied to the router's navigation state, a chunk-failure reload handler, and a deployment setup that keeps the previous build's assets available for at least a day. Frameworks such as React Router framework mode and Next.js ([[b4-next-routing]]) do the per-route splitting for you, so the remaining decisions are which links to prefetch and how to handle failures.

## Trade-offs and alternatives

| Approach | Strengths | Costs |
|---|---|---|
| Everything in one bundle | No loading states between pages; simplest | Slow first load that grows with the app |
| `React.lazy` per route | Works with any router; tiny API | Router cannot start data early; code-then-data waterfall |
| Router `lazy` property | Router loads code and data before render, in parallel across levels | Needs a data router; route shape must stay static |
| Framework route modules | Automatic splitting and prefetching | Adopting the framework's conventions and build |

Lazy loading trades first-load speed for a small delay on first visit to each other route. Preloading recovers most of that delay at the cost of some bandwidth. Server-side rendering ([[b4-client-vs-server-routing]]) attacks the first-load problem differently, by sending HTML before JavaScript, and is usually combined with route splitting rather than replacing it.

## Common mistakes

**Calling `lazy()` inside a component.** The lazy component is recreated each render, so the page remounts and loses its state, sometimes in a loop. Declare it once at module level.

**One Suspense boundary at the root.** The whole app, including navigation, vanishes to a spinner on every first visit. Put the boundary around the outlet in the layout, and rely on transitions to keep the old page during navigation.

**Lazy-loading the landing page.** It is needed on almost every visit, so splitting it only adds a round trip before the first render.

**Fetching data in the lazy component's effect.** This recreates the waterfall. Use a loader, or start the fetch at the same time as the import.

**Building import paths from variables.** `import(\`./pages/${name}.jsx\`)` makes the bundler include every file that could match or fail to split. Use one literal import per route.

**Ignoring deploy skew.** Chunk 404s after a release look like random production errors. Keep old assets, and reload once on chunk failure.

## Interview perspective

**"How would you reduce the initial bundle size of a large React SPA?"** Start with route-level splitting because it gives the largest saving for the least risk: analyse the bundle, keep the shell and landing page eager, make other routes lazy. Then mention preloading on intent so navigation stays fast, and error handling for chunk failures. Interviewers look for the trade-off, not only the technique.

**"What is the difference between `React.lazy` and React Router's `lazy` route property?"** `React.lazy` defers a component and is discovered only when React renders it, so data fetched by that component starts after the code arrives. The route `lazy` property defers the route definition, and the router resolves it during matching, before rendering, alongside other matched routes' loaders, which removes most of the waterfall.

**Follow-up: "Users report a blank page after you deploy. What happened?"** Probably deployment skew: an old tab requested a chunk hash that the new deploy removed. Fixes are retaining old assets, reloading once on chunk-load errors, and error boundaries around lazy routes.

## Practice

1. Take an app with three routes in one bundle. Make two of them lazy with `React.lazy`, move the Suspense boundary into the layout, and confirm in the network panel that each chunk downloads only on first visit.
2. Convert the same routes to a data router with the `lazy` property and a loader. Use the network panel's waterfall view to compare when the API request starts in each version.
3. Add hover and focus preloading to the navigation links using a shared-promise helper like the one above. Verify that a hover followed by a click produces one request.
4. Simulate deploy skew: build, open the app, rebuild with a changed page, delete the old chunk, then navigate. Implement a one-time reload guarded by `sessionStorage` and confirm it does not loop when the new build is also broken.

```quiz
Q: Why does lazy-loading a route component with `React.lazy` and fetching its data in a `useEffect` create a waterfall?
- [ ] Because `React.lazy` disables parallel network requests
- [x] Because the data request can only start after the chunk has downloaded and the component has rendered
- [ ] Because Suspense waits for all effects to finish before showing the fallback
> The router does not know about the lazy component; React discovers it during render, suspends, and only after the chunk arrives does the component mount and its effect start the fetch. Nothing blocks parallel requests in general — the code simply runs in the wrong order.
```

```quiz
Q: Which route property must stay static (not inside `lazy`) in a React Router data router?
- [ ] `loader`
- [ ] `ErrorBoundary`
- [x] `path`
> The router needs `path`, `index` and `children` to match a URL before it has loaded any route code, so these cannot be lazy. Loaders, actions, components and error boundaries are exactly the things `lazy` is meant to defer.
```

```quiz
Q: After a deployment, some users get "Failed to fetch dynamically imported module" when opening a page. What is the most likely cause?
- [ ] The browser's HTTP cache is full
- [ ] `React.lazy` was declared at module level
- [x] Their open tab requests a chunk file name from the previous build that the deploy removed
> Chunk names carry a content hash. A tab loaded before the deploy still references old hashes; if the old files were deleted, those requests fail. Retaining old assets and reloading once on chunk errors fix it. Declaring `lazy` at module level is the correct practice, not a cause.
```

## Quick revision {#quick-revision}

- A dynamic `import()` with a literal path is a bundler split point; the module goes into its own hashed chunk.
- Route-level splitting: keep shell, landing and auth pages eager; lazy-load large, rare or role-specific routes.
- `React.lazy(() => import(...))` needs a `default` export, module-level declaration and a Suspense boundary above it.
- Put the Suspense boundary around the layout's outlet; transitions keep the old page visible during navigation.
- `React.lazy` + effect fetching = code-then-data waterfall (sum of delays, not maximum).
- React Router data routers: route `lazy` returns `loader`, `Component`, `ErrorBoundary`, etc.; resolved during matching, in parallel across matched routes. `path`, `index`, `children` must stay static.
- React Router 7.5+ object form of `lazy` loads each property separately; or keep loaders eager.
- Preload on hover/focus; share one promise so preload and navigation make one request.
- Chunk failures: transient network (retry with backoff) vs deploy skew (keep old assets, reload once, error boundary).

## Key takeaways {#key-takeaways}

- Route-level lazy loading makes the first load pay only for the shell and the current page.
- Routes are the natural split points because sessions visit few pages and users accept a short wait on navigation.
- Where code is discovered decides performance: a router that knows about lazy code and data can load them together; a component discovered during render cannot.
- Preloading on intent hides most of the cost of lazy loading for very little bandwidth.
- Every lazy route is a network request that can fail, so plan for retries, deployment skew and error boundaries from the start.
