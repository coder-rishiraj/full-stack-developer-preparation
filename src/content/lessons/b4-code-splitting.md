---
summary: Code splitting breaks one large JavaScript bundle into chunks that load when needed, so the first page downloads and runs only the code it uses. You will learn how dynamic `import()` creates chunks, how `React.lazy` and `Suspense` load components on demand, and how bundlers decide what goes in each chunk.
difficulty: intermediate
minutes: 50
objectives:
  - Explain why a single large bundle slows first load and which metrics it affects
  - Use dynamic `import()` and explain how bundlers turn it into a separate chunk
  - Lazy-load components with `React.lazy` and `Suspense`, including named exports, preloading and load errors
  - Choose split points — routes, heavy features, vendor code — and avoid splitting too finely
  - Inspect bundle output and configure chunking in Vite or webpack
---

## Introduction

A user opens your app's login page on a mid-range phone. The page needs a form and a button, but the browser first downloads, parses and executes 2 MB of JavaScript: the admin dashboard, a charting library, a rich-text editor and a date-picker the user will never touch on this visit. Until that script runs, the page is not interactive. On a fast laptop the delay is small; on a phone with a slow CPU, parsing and compiling JavaScript alone can take seconds.

By default, a bundler such as Vite or webpack follows every static `import` from your entry file and packs everything reachable into one bundle (or a few). **Code splitting** changes that: it breaks the application into several **chunks** — separate JavaScript files — and loads some of them only when they are needed. The login page downloads the login code; the dashboard chunk loads when the user navigates to the dashboard.

This lesson covers the three pieces involved: [[b4-dynamic-imports|dynamic imports]], the JavaScript feature that marks a split point; [[b4-lazy-loading|`React.lazy`]], which turns a split point into a component that loads on first render; and [[b4-bundle-splitting|bundle splitting]], the bundler's job of deciding what goes into each chunk.

## Before you start

- **ES modules** — `import` and `export`. See [[b1-modules]] and [[b1-export-import]].
- **Promises** — `then`, `await` and rejection. See [[b1-promises]].
- **Suspense** — boundaries and fallbacks. See [[b4-suspense]].
- **Error boundaries** — catching render errors. See [[b4-error-boundaries]].
- **Loading performance** — how JavaScript affects page load. See [[b3-loading-performance]] and [[b3-core-web-vitals]].

## The intuition

A large app is like a hardware store. A customer who comes in for a screwdriver should not have to wait at the door while every aisle is delivered to them. The sensible store hands over the screwdriver aisle first and fetches other aisles when the customer walks towards them. Code splitting is deciding where the aisles begin and end; lazy loading is fetching an aisle when the customer heads for it; preloading is noticing the customer looking towards the garden section and starting to fetch it before they arrive.

## Why bundle size matters

JavaScript costs more than its download size suggests. After downloading, the browser must **parse** and **compile** it, then **execute** the module code — and on the main thread nothing else, including responding to input, can happen meanwhile. The cost lands on several metrics. **Largest Contentful Paint (LCP)** suffers when a client-rendered app cannot show content until its bundle runs. **Interaction to Next Paint (INP)** suffers when long script tasks block input. Time to interactive in general grows with the JavaScript that must run first. Images of the same byte size are cheaper, because decoding happens off the main thread. Shipping less JavaScript on the critical path is one of the most effective frontend optimisations ([[b3-bundle-size]]).

## Dynamic Imports {#b4-dynamic-imports}

A **dynamic import** is the expression `import(specifier)`, which loads a module at runtime and returns a promise for its module namespace object. A static `import x from './x.js'` at the top of a file is resolved before any code runs, so the imported module is always loaded. `import('./x.js')` is an ordinary expression that can appear anywhere — inside a function, an event handler, a condition — and the module is loaded only when that line executes. It is standard JavaScript (ES2020) and supported in all modern browsers and Node.js.

```js title="dynamicImport.js"
async function exportReport(rows) {
  // The CSV library is loaded the first time someone exports, not at page load.
  const { toCsv } = await import('./csv-utils.js');
  return toCsv(rows);
}
```

The promise resolves to the **module namespace object**: an object whose properties are the module's exports, with the default export under the key `default`. So `const mod = await import('./Chart.js')` gives `mod.default` for a default export and `mod.someName` for named exports. If the network request fails or the module throws while evaluating, the promise rejects.

### Dynamic imports load once

Modules are cached by resolved URL. The first `import('./csv-utils.js')` starts the request and evaluates the module; later calls for the same specifier return a promise for the same namespace object without another download. This is what makes **preloading** possible: calling `import()` early — on hover, on idle — starts the download, and the later real call finds it already loaded. The program below imitates that behaviour with a fake loader so it runs anywhere:

```js title="loadOnce.js"
let calls = 0;
function fakeImport() {
  calls++;
  console.log('network: fetching chart chunk');
  return new Promise(resolve =>
    setTimeout(() => resolve({ default: function Chart() { return 'chart'; } }), 50));
}

function once(loader) {
  let promise;
  return () => (promise ??= loader());
}

const loadChart = once(fakeImport);
const a = loadChart(); // on hover: start loading early
const b = loadChart(); // on click: real use
console.log('same promise:', a === b);
b.then(mod => console.log('loaded:', mod.default.name, 'fetches:', calls));
```

```output
network: fetching chart chunk
same promise: true
loaded: Chart fetches: 1
```

The second call reuses the first promise, so only one fetch happens. The browser's module loader gives real `import()` calls the same guarantee for a given URL.

### How bundlers treat `import()`

When a bundler meets `import('./Chart.js')` with a string literal, it makes `Chart.js` and the modules only it depends on into a separate **chunk** file — for example `Chart-3f9a1c.js`, with a content hash in the name so it can be cached forever and replaced when it changes. In the main bundle, the `import()` call is rewritten to load that file. This is why a dynamic import is a **split point**: you choose where the boundary goes by writing `import()`.

The specifier should be a static string (or a template with a fixed prefix, such as `` import(`./locales/${lang}.js`) ``, which Vite and webpack turn into one chunk per matching file). A fully dynamic value like `import(userInput)` cannot be analysed at build time, so the bundler cannot create a chunk for it. In webpack, **magic comments** inside the call control chunk names and hints, for example `import(/* webpackChunkName: "chart" */ './Chart')`.

```quiz
Q: What does `await import('./math.js')` evaluate to when `math.js` has `export default add` and `export const PI = 3.14`?
- [ ] The function `add`
- [x] A module namespace object with properties `default` (the `add` function) and `PI`
- [ ] A string with the module's source code
- [ ] An array of the module's exports
> `import()` always resolves to the namespace object. The default export lives under `default`, which is why `React.lazy` requires the promise to resolve to an object with a `default` property holding a component.
```

## React.lazy & Lazy Loading {#b4-lazy-loading}

**Lazy loading** in React means deferring the download of a component's code until the component is first rendered. **`React.lazy`** takes a function that returns a dynamic-import promise and returns a component you can render like any other. The first time it renders, its code is not there yet, so it **suspends**: the nearest [[b4-suspense|`Suspense`]] boundary shows its fallback while the chunk loads, then React renders the real component in its place.

```jsx title="LazyAdmin.jsx"
import { lazy, Suspense, useState } from 'react';

// Declared at module level: one lazy component for the life of the app.
const AdminPanel = lazy(() => import('./AdminPanel.jsx'));

export default function App() {
  const [showAdmin, setShowAdmin] = useState(false);
  return (
    <>
      <button onClick={() => setShowAdmin(true)}>Open admin</button>
      {showAdmin && (
        <Suspense fallback={<p>Loading admin…</p>}>
          <AdminPanel />
        </Suspense>
      )}
    </>
  );
}
```

This needs a second file, `AdminPanel.jsx`, with a default export, so it is shown as a two-file project rather than run here. The behaviour, step by step: before the click, the admin chunk has not been requested. On click, React renders `AdminPanel`; `lazy` calls the loader function, which starts `import()`, and throws the pending promise; `Suspense` catches it and renders "Loading admin…". When the promise resolves, React re-renders and shows the panel. Clicking again later, or rendering `AdminPanel` elsewhere, uses the cached result — the loader function is called at most once per `lazy` component.

The same sequence was verified with React 19.2 using an in-memory promise instead of a file: the container first held the fallback, and after the promise resolved, the loaded component.

### Rules and details

- **Default exports only.** The promise must resolve to an object whose `default` is a component. For a named export, remap it: `lazy(() => import('./charts.js').then(m => ({ default: m.LineChart })))`.
- **Declare lazy components at module level.** Calling `lazy` inside a component creates a new component type on every render; React then treats it as different, unmounts the old one and loses its state, and may suspend again.
- **Every lazy component needs a `Suspense` above it.** Place boundaries where a loading state makes sense to the user: around a route's content, around a panel. One boundary can cover several lazy components.
- **Avoid flashing a fallback for content already on screen.** If navigation causes an already-visible boundary to suspend, React would replace the old page with the fallback. Wrapping the navigation update in [[b4-start-transition|`startTransition`]] tells React to keep showing the current UI until the new code is ready, which is how modern routers avoid spinners on fast loads.

### Route-based splitting

Routes are the natural split points: a user is on one route at a time, and each route is often a large piece of code. Lazy-loading each page component is usually the highest-value first step.

```jsx title="routes.jsx"
import { lazy, Suspense } from 'react';
import { BrowserRouter, Routes, Route } from 'react-router';

const Home = lazy(() => import('./pages/Home.jsx'));
const Dashboard = lazy(() => import('./pages/Dashboard.jsx'));
const Settings = lazy(() => import('./pages/Settings.jsx'));

export function App() {
  return (
    <BrowserRouter>
      <Suspense fallback={<div className="page-skeleton" />}>
        <Routes>
          <Route path="/" element={<Home />} />
          <Route path="/dashboard" element={<Dashboard />} />
          <Route path="/settings" element={<Settings />} />
        </Routes>
      </Suspense>
    </BrowserRouter>
  );
}
```

This uses React Router (v7 package name `react-router`) and is not runnable in this page's sandbox. Frameworks such as Next.js and React Router's framework mode split by route automatically, so explicit `lazy` there is mainly for heavy components within a page.

### Preloading on intent

Waiting until render to start the download adds the full network round trip to the user's wait. Start it earlier when the user signals intent. Because the loader is cached, keep the import function separate and call it from both places:

```jsx title="Preload.jsx"
import { lazy, Suspense, useState } from 'react';

const loadEditor = () => import('./RichEditor.jsx');
const RichEditor = lazy(loadEditor);

export default function App() {
  const [editing, setEditing] = useState(false);
  return (
    <>
      <button onMouseEnter={loadEditor} onFocus={loadEditor} onClick={() => setEditing(true)}>
        Write a post
      </button>
      {editing && (
        <Suspense fallback={<p>Loading editor…</p>}>
          <RichEditor />
        </Suspense>
      )}
    </>
  );
}
```

Hovering or focusing the button starts the request; by the time the click lands — often 100–300 ms later — the chunk may already be downloaded, and the module system returns the same module to `lazy`. Other good moments to preload are after the first page becomes idle, or when a link scrolls into view. Bundlers also support declarative hints: webpack's `/* webpackPrefetch: true */` comment adds a `<link rel="prefetch">` so the browser downloads the chunk at idle priority.

### When the chunk fails to load

A dynamic import can fail: the user's connection drops, or — very commonly — you deployed a new version and the old chunk file the user's page refers to no longer exists. A rejected import makes the lazy component throw an error during render, which the nearest [[b4-error-boundaries|error boundary]] catches. Wrap lazy areas in an error boundary that offers a retry. Note that `lazy` caches a rejected result too, so retrying the same lazy component re-throws; a real retry needs a fresh `lazy` call or a full page reload. Many apps handle the deployment case by reloading the page once when a chunk-load error occurs, and by keeping old chunk files available on the CDN for a while after each deployment.

> [!MISTAKE] Lazy-loading everything
> Splitting every small component creates many tiny requests and a waterfall: a lazy page that renders a lazy panel that renders a lazy widget loads three chunks one after another. Split at routes and heavy, rarely used features. A component of a few kilobytes that appears on the first screen should stay in the main bundle.

## Bundle Splitting {#b4-bundle-splitting}

**Bundle splitting** is the bundler's work of dividing the application's modules into output files — the entry chunk, chunks for each dynamic import, and shared chunks for code several of them use. Dynamic imports tell the bundler *where* splits may happen; bundle splitting decides *which modules go into which file* so that code is not duplicated, shared libraries are cached well, and no request downloads much more than it needs.

### The module graph and chunk graph

A bundler starts from each entry point and follows imports to build the **module graph**. Static imports keep modules in the same chunk; each dynamic import starts a new async chunk. A module imported by two async chunks would be duplicated if each chunk carried its own copy, so the bundler extracts it into a **shared chunk** that both load. For example, if `Dashboard` and `Reports` both import a chart library, the output is something like `index.js` (entry), `Dashboard.js`, `Reports.js` and a shared `chart-lib.js` loaded by either page.

```mermaid title="From module graph to chunks"
flowchart LR
  E["main.jsx (entry chunk)"] -->|"import()"| D["Dashboard chunk"]
  E -->|"import()"| R["Reports chunk"]
  D --> S["Shared chunk: chart library"]
  R --> S
```

### Vendor chunks and caching

Application code changes on every deployment; libraries such as `react` and `react-dom` change rarely. If both live in the same file, each deployment changes that file's hash and every user downloads the libraries again. Splitting stable dependencies into a **vendor chunk** lets browsers keep it cached across deployments. Splitting too finely has its own cost — more requests and less effective compression — so most apps aim for a few vendor groups rather than one file per package.

In **Vite** (which uses Rollup's chunking rules for production builds), async chunks and shared chunks are created automatically. Manual grouping uses `manualChunks`:

```ts title="vite.config.ts"
import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig({
  plugins: [react()],
  build: {
    rollupOptions: {
      output: {
        manualChunks: {
          react: ['react', 'react-dom'],
          charts: ['recharts'],
        },
      },
    },
  },
});
```

Vite also adds `<link rel="modulepreload">` tags for the entry's dependencies and, when an async chunk is loaded, preloads that chunk's own dependencies in parallel instead of discovering them one by one, which removes part of the waterfall ([[b3-modulepreload]]). In **webpack**, the `SplitChunksPlugin` (`optimization.splitChunks`) creates shared and vendor chunks using size and usage thresholds, and `chunks: 'all'` applies it to both initial and async chunks.

### Tree shaking and what splitting cannot fix

Splitting decides *when* code loads; **tree shaking** removes exports nobody imports, so the code never ships at all. It works with ES module syntax and packages marked free of side effects. Importing a whole library through a barrel file or a CommonJS package can defeat it, and a split chunk containing an unshaken 300 KB library is still slow when it loads. Check both: what is in each chunk, and whether each chunk carries only what it uses ([[b4-bundle-optimization]]).

### Inspecting the output

Never guess what a bundle contains. `vite build` prints each output file with its size and gzip size. Visualisers such as `rollup-plugin-visualizer` (Vite) or `webpack-bundle-analyzer` draw a treemap of every module in every chunk, which quickly shows a date library pulled into the entry chunk, or the same package bundled twice in two versions. The browser's Network panel, filtered to JS, shows which chunks a page actually requests and when. Teams often enforce a [[b4-performance-budgets|performance budget]] — for example, a maximum size for the entry chunk — in continuous integration.

```quiz
Q: Two lazy routes both import the same 200 KB charting library. What does a modern bundler do by default?
- [ ] Copies the library into both route chunks
- [ ] Puts the library in the entry chunk so it loads on every page
- [x] Extracts the library into a shared chunk that either route loads when needed
- [ ] Refuses to build until the duplication is removed
> Bundlers detect modules used by several async chunks and move them into a shared chunk, avoiding duplicate downloads while still keeping the library off the initial page. Putting it in the entry chunk would defeat the split.
```

## How it works internally

At build time, each dynamic import becomes a call to a small runtime loader with the chunk's hashed URL. Native-ESM output (Vite) keeps it as `import('/assets/Dashboard-3f9a1c.js')`, sometimes wrapped in a helper that first preloads the chunk's dependencies; webpack's runtime inserts a `<script>` tag and resolves the promise when the chunk registers its modules. In the browser, the first call fetches, parses and evaluates the chunk; the module map caches it by URL.

`React.lazy` wraps this promise in a small state machine with states *uninitialized*, *pending*, *resolved* and *rejected*. On render in the *uninitialized* state it calls your loader and moves to *pending*. In *pending* it throws the promise, which React's render loop treats as "suspended": it shows the nearest `Suspense` fallback and subscribes to the promise. On resolution the state becomes *resolved* with `module.default` stored, and React retries the render, which now returns the real component. On rejection the state becomes *rejected* and every render throws the error to the nearest error boundary.

```mermaid title="First render of a lazy component"
sequenceDiagram
  participant R as React
  participant L as lazy wrapper
  participant B as Browser
  R->>L: render AdminPanel
  L->>B: import chunk
  L-->>R: throw pending promise
  R->>R: show Suspense fallback
  B-->>L: module loaded
  L-->>R: promise resolves
  R->>L: retry render
  L-->>R: real component output
```

## In real systems

Production apps split by route first (often automatically through the framework), then lazy-load heavy, rarely used features: rich-text editors, charting, PDF viewers, maps, admin tools, and modals behind a click. They preload on hover or after the first page is idle, keep old chunks on the CDN through deployments, wrap lazy areas in error boundaries with a reload option, and check bundle reports in CI. With [[b4-rsc-bundle-size|React Server Components]], components that run only on the server send no JavaScript at all, which reduces client bundles further than splitting can.

## Trade-offs and alternatives

| Approach | Benefit | Cost |
|---|---|---|
| Single bundle | One request; no loading states after start | Slow first load as the app grows |
| Route-based splitting | Large win, simple to add | Wait on each first navigation unless preloaded |
| Component-level lazy | Removes heavy rarely used code | Extra loading states; waterfalls if nested |
| Vendor chunk | Libraries stay cached across deploys | Too many groups hurt compression and add requests |
| Server Components / SSR | Less or no client JavaScript for static parts | Server infrastructure; different mental model |

## Common mistakes

- **Calling `lazy` inside a component.** A new type each render remounts the subtree. Declare at module level.
- **Lazy-loading a named export directly.** Remap to `{ default: ... }`.
- **No error boundary around lazy content.** A failed chunk load crashes the tree.
- **Splitting tiny components or nesting lazy components.** Adds requests and waterfalls.
- **Statically importing a module elsewhere.** If any eager file imports `Chart.js` statically, it lands in the main bundle and the `import()` saves nothing; bundlers usually warn about this.
- **Not measuring.** Check the build output and Network panel before and after.

## Interview perspective

Common questions: "How would you reduce a large bundle?", "What is the difference between code splitting and lazy loading?", "What happens when a lazy component renders for the first time?". Good answers distinguish the three layers — `import()` creates a split point, the bundler creates chunks, `React.lazy` loads a chunk when rendered — then walk through suspend, fallback, resolve and retry. Strong candidates mention route-first splitting, preloading on intent, transitions to avoid fallback flashes, error boundaries for chunk failures after deployments, and measuring with a bundle analyser.

## Practice

1. Convert a small app's routes to `React.lazy` and compare `vite build` output before and after.
2. Add hover preloading to one route link and observe in the Network panel when the chunk is requested.
3. Lazy-load a named export `LineChart` from `charts.js`.
4. Build an error boundary for lazy content that reloads the page once on chunk-load failure.

## Quick revision {#quick-revision}

- Bundle cost: download + parse + compile + execute on the main thread; hurts LCP, INP, time to interactive.
- `import(specifier)` → promise of the module namespace (`default` + named exports); loaded once per URL; static string specifiers become chunks.
- `React.lazy(() => import('./X'))`: default export required (remap named); declare at module level; needs `Suspense`; loader called once; rejection cached and thrown to an error boundary.
- Route-level splitting first; preload on hover/focus/idle; `startTransition` avoids replacing visible UI with a fallback.
- Bundler: module graph → entry chunk, async chunks, shared chunks; vendor chunks for caching; Vite `manualChunks`, webpack `splitChunks`.
- Tree shaking removes unused exports; splitting only delays loading.
- Measure: build output, bundle visualiser, Network panel, CI budgets.

## Key takeaways {#key-takeaways}

- Code splitting delivers only the code the current screen needs, which matters most on slow devices.
- Dynamic `import()` marks the split point; the bundler creates the chunk; `React.lazy` loads it on first render.
- A lazy component suspends while its chunk loads, so it needs a `Suspense` boundary and, for failures, an error boundary.
- Split by route first and by heavy features second; over-splitting creates waterfalls.
- Bundlers extract shared and vendor code automatically; inspect the output to confirm what each chunk contains.
