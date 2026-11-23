---
summary: Code splitting breaks one large JavaScript bundle into chunks the browser loads only when they are needed. You will learn how dynamic `import()` creates split points, how bundlers turn them into chunks, how to split by route and by component, and how to avoid the request waterfalls and loading delays that naive splitting causes.
difficulty: intermediate
minutes: 45
objectives:
  - Explain why shipping one bundle slows down the first load and what splitting changes
  - Use dynamic `import()` to create split points and handle its promise correctly
  - Choose between route-based, component-based and vendor splitting for a given app
  - Prevent chunk waterfalls with preloading and prefetching
  - Explain how content-hashed chunk names improve caching across deploys
---

## Introduction

A single-page application written as hundreds of modules is usually shipped as one or a few **bundles** — files produced by a bundler such as Vite (Rollup), webpack or esbuild that combine those modules. If everything goes into one bundle, a visitor who opens the login page downloads, parses and compiles the code for the admin dashboard, the charting library, the rich-text editor and the settings pages too, even though they may never visit them.

JavaScript is expensive: after it downloads, the browser must parse, compile and execute it on the main thread before the page becomes interactive (see [[b3-bundle-size]]). **Code splitting** divides the application into **chunks** so that the first page load contains only the code that page needs, and other chunks are loaded later, on demand.

The browser primitive behind all code splitting is **dynamic `import()`**. Frameworks wrap it — `React.lazy`, route-level `lazy` in React Router, `defineAsyncComponent` in Vue, Angular's `loadComponent` — but they all compile down to the same thing: a function call that fetches a module at runtime and returns a promise.

## Before you start

- [[b1-modules]] — static `import`/`export` and how ES modules link.
- [[b1-dynamic-import]] — the language feature in detail; this lesson focuses on its browser loading behaviour.
- [[b3-script-loading]] — how `<script>`, `defer`, `async` and `type="module"` load.
- [[b3-resource-hints]] — preload, prefetch and modulepreload, used to hide chunk latency.

## The intuition

Think of a large manual shipped with a product. Shipping all twenty chapters in the box makes the box heavy and slow to open; most people read only the quick-start guide. Code splitting ships the quick-start guide in the box and puts the other chapters online, fetched when you turn to them. The analogy holds in its risk too: if the reader needs chapter 7 immediately and it is only fetched then, they wait. Good splitting fetches the next chapter while the reader is still on the current one.

## Static versus dynamic imports

A **static import** is a declaration at the top of a module:

```js
import { formatPrice } from './money.js';
```

Static imports are resolved before any of the module's code runs. To the bundler, they mean "this module cannot run without that one", so both end up in the same chunk (or in chunks that must load together).

A **dynamic import** is an expression that can appear anywhere and returns a promise of the module's namespace object:

```js
button.addEventListener('click', async () => {
  const { openEditor } = await import('./editor.js');
  openEditor();
});
```

To a bundler, `import('./editor.js')` is a **split point**: `editor.js` and everything only it depends on go into a separate chunk, and the call becomes code that loads that chunk (by inserting a `<script type="module">`, or through the browser's native `import()`), then resolves to the module. The first time the button is clicked, the browser fetches the chunk; later clicks reuse the module, because modules are evaluated once and cached in the module map.

The promise behaviour can be shown without a network. In the snippet below `loadChunk` stands in for a chunk download (a 50 ms timer) and a cache plays the role of the module map:

```js title="lazy-module.js"
const moduleMap = new Map();
let downloads = 0;

function loadChunk(name) {
  if (!moduleMap.has(name)) {
    downloads++;
    // the promise is stored immediately, so concurrent callers share one download
    moduleMap.set(name, new Promise((resolve) => {
      setTimeout(() => resolve({ open: () => `${name} opened` }), 50);
    }));
  }
  return moduleMap.get(name);
}

async function onClick(label) {
  const mod = await loadChunk('editor');
  console.log(label, '->', mod.open());
}

console.log('page interactive, editor not loaded');
await Promise.all([onClick('click 1'), onClick('click 2')]);
await onClick('click 3');
console.log('downloads:', downloads);
```

```output
page interactive, editor not loaded
click 1 -> editor opened
click 2 -> editor opened
click 3 -> editor opened
downloads: 1
```

Two clicks in quick succession and a third later all share one download, because the *promise* — not the finished module — is cached. Browsers do the same for real `import()` calls of the same URL: concurrent calls share one fetch and one evaluation.

### Errors

A dynamic import can fail: the network drops, or — very commonly — a new deployment removed the old chunk file the running page refers to. The promise rejects, so wrap user-triggered imports in error handling and offer a retry or a reload. Frameworks expose this as an error boundary (React) or an `onError` option. After a deploy, a "chunk load failed" error usually means the page should reload to get the new chunk manifest.

## Where to split

### Route-based splitting

The most effective first split is **by route**: each page of the app becomes its own chunk, and only the current route's chunk loads at startup. Users rarely visit all routes in one session, and route changes are a natural moment for a short wait.

```jsx title="routes.jsx"
import { lazy, Suspense } from 'react';
import { createBrowserRouter } from 'react-router-dom';

const Dashboard = lazy(() => import('./pages/Dashboard.jsx'));
const Settings = lazy(() => import('./pages/Settings.jsx'));

export const router = createBrowserRouter([
  { path: '/', element: <Suspense fallback={<p>Loading…</p>}><Dashboard /></Suspense> },
  { path: '/settings', element: <Suspense fallback={<p>Loading…</p>}><Settings /></Suspense> },
]);
```

This fragment needs the page modules and `react-router-dom`, which are not available in the lesson runner; it shows the shape. `React.lazy` takes a function returning the `import()` promise; the module must have a default export that is a component. While it loads, the nearest `<Suspense>` shows its fallback ([[b4-suspense-lazy]], [[b4-route-lazy-loading]]). Meta-frameworks such as Next.js, Remix and SvelteKit split by route automatically.

### Component-based splitting

Within a page, split **heavy components that are not needed for the first render**: a modal, a rich-text editor, a chart library, a map, a date picker opened from a button. The rule of thumb is size × probability: a 300 KB editor used by 5% of visitors is a strong candidate; a 2 KB button is not worth a network request.

```jsx title="Report.jsx"
const Chart = lazy(() => import('./Chart.jsx')); // pulls in a large charting library

function Report({ showChart }) {
  return (
    <section>
      <h2>Quarterly report</h2>
      {showChart && (
        <Suspense fallback={<div style={{ height: 300 }}>Loading chart…</div>}>
          <Chart />
        </Suspense>
      )}
    </section>
  );
}
```

The fallback has a fixed height so that the chart arriving does not shift the page ([[b3-cls]]). Splitting content that *is* in the first viewport is a mistake: it adds a request before the user sees it.

### Vendor and shared chunks

Bundlers also split along a different axis: **how often code changes**. Third-party libraries (`react`, `react-dom`) change rarely, while your app code changes on every deploy. Putting them in a separate **vendor chunk** means returning visitors keep the vendor chunk from cache after a deploy and download only the changed app chunk. Bundlers also extract **shared chunks** — modules imported by several route chunks — so they are downloaded once rather than duplicated. Vite/Rollup does this automatically; webpack's `SplitChunksPlugin` has defaults and configurable `cacheGroups`; Rollup's `output.manualChunks` lets you group modules yourself.

## Caching chunks across deploys

Bundlers name chunks with a **content hash**, such as `Settings-4f9a2c1b.js`. The name changes only when the chunk's content changes. That lets the server send `Cache-Control: max-age=31536000, immutable` for every chunk: a file at a given URL never changes, so the browser never needs to revalidate it, and a deploy that changes one route downloads only that route's chunk ([[b3-cache-busting]]).

One subtlety: if chunk A imports chunk B by its hashed filename, changing B changes A's content too, and the change cascades up to the entry. Bundlers reduce this by keeping the chunk-name mapping in a small runtime or manifest (webpack's runtime chunk, Vite's import maps for preloading), so that unrelated chunks keep their hashes.

## Avoiding waterfalls

Splitting moves work later, and done carelessly it creates **request waterfalls**: one chunk that, once loaded and executed, discovers it needs another, which discovers it needs another.

```mermaid title="A chunk waterfall versus a parallel load"
sequenceDiagram
  participant B as Browser
  participant S as Server
  Note over B,S: Waterfall
  B->>S: main.js
  S-->>B: main.js (runs, imports Settings)
  B->>S: Settings.js
  S-->>B: Settings.js (runs, imports DatePicker)
  B->>S: DatePicker.js
  Note over B,S: With preload of dependencies
  B->>S: Settings.js + DatePicker.js + shared.js
  S-->>B: all three in parallel
```

Three tools remove waterfalls:

1. **Bundler-generated preloads.** When a dynamic import runs, Vite inserts `modulepreload` links for the chunk *and its static dependencies*, so they download in parallel. Webpack does the same for chunks within one split point. This is why you should rarely nest dynamic imports inside lazily loaded modules unless the inner code is truly optional.
2. **Prefetch on intent.** Start the import before it is needed — on hover, on focus, when a link enters the viewport, or when the browser is idle:

   ```js
   const loadSettings = () => import('./pages/Settings.jsx');
   settingsLink.addEventListener('pointerenter', loadSettings, { once: true });
   ```

   Because the module promise is cached, the later real `import()` (or `React.lazy`) resolves immediately. Webpack's `import(/* webpackPrefetch: true */ './Settings.jsx')` emits a `<link rel="prefetch">` for the chunk after the parent loads; Next.js prefetches route code for links in the viewport.
3. **Load data in parallel with code.** If a route needs both its chunk and an API response, start both together (route loaders in React Router and Remix do this) instead of fetching data from an effect inside the lazily loaded component, which waits for the chunk first.

## How it works internally

At build time, the bundler builds a module graph from the entry point, following static imports. Each dynamic `import()` starts a new chunk. Modules reachable from several chunks are deduplicated into shared chunks according to the bundler's rules. The bundler emits a manifest that maps each chunk to its file name and dependencies.

At run time, when `import('./Settings.jsx')` runs:

1. The bundler's runtime (or the native module loader) looks up the chunk's URL and dependencies.
2. It checks whether those chunks are already loaded or in flight; in-flight requests are reused.
3. It fetches missing chunks, in parallel, at normal priority.
4. The browser parses, compiles and evaluates the module, then resolves the promise with its namespace.

In native ESM output (Vite's production default), step 1 is the browser itself: the chunk is a real ES module and `import()` is the browser's native dynamic import, which also uses the document's module map to avoid duplicate fetches.

## In real systems

- **Dashboards and admin tools** split each section by route and split heavy widgets (charts, editors, maps) by component.
- **Marketing sites** keep the landing page's JavaScript minimal and lazy-load interactive widgets.
- **Meta-frameworks** (Next.js, Nuxt, SvelteKit, Remix) give per-route chunks and link prefetching without configuration.
- **Monitoring** tracks chunk load errors in production, because they spike after each deploy if old HTML references removed chunks; keeping previous deploys' chunks available for a while avoids most of them.

Measure the result: the Network panel (filter *JS*) shows which chunks load on startup; bundle analyzers (`rollup-plugin-visualizer`, `webpack-bundle-analyzer`) show what each chunk contains; DevTools' *Coverage* panel shows how much of the loaded JavaScript actually ran.

## Trade-offs and alternatives

| Splitting more | Splitting less |
|---|---|
| Smaller initial download and faster startup | Fewer requests, no loading states |
| Better long-term caching per chunk | Simpler build, fewer failure modes |
| More loading states and potential waterfalls | Unused code shipped and executed |

With HTTP/2 and HTTP/3, many parallel requests on one connection are cheap ([[b3-http2]]), so a few dozen chunks is fine. Hundreds of tiny chunks still cost: each has per-request overhead, compresses worse on its own than as part of a larger file, and must be scheduled. Aim for meaningful chunks — routes, large features, stable vendors — not one per module.

Alternatives that reduce JavaScript without splitting: server rendering with selective hydration, React Server Components (component code that never ships to the browser — see [[b4-rsc-bundle-size]]), and simply removing or replacing large dependencies ([[b3-bundle-size]]).

## Common mistakes

**Lazy-loading above-the-fold content.** It adds a round trip before the user sees the main content. Split what is not needed for the first render.

**Splitting tiny modules.** The request overhead exceeds the savings. Split by size and likelihood of use.

**Nested lazy chains.** A lazy route that lazy-loads a component that lazy-loads a library makes a three-step waterfall. Flatten, or prefetch the inner chunks.

**Statically importing a module elsewhere.** If any eagerly loaded module imports `editor.js` statically, the bundler must include it in the main chunk, and the dynamic import saves nothing. Bundlers warn about this ("dynamically imported but also statically imported").

**Ignoring chunk load failures.** After a deploy, old pages fail to load removed chunks. Handle the rejection and reload, and keep old assets available for a while.

**Layout shift from fallbacks.** Give `Suspense` fallbacks the same dimensions as the content they replace.

## Interview perspective

**"What is code splitting and how does it work?"** Dividing the bundle into chunks loaded on demand; dynamic `import()` marks split points, the bundler emits a chunk for each and runtime code fetches it and resolves a promise with the module.

**"Route-based or component-based?"** Route-based first — it gives the largest saving with natural loading moments. Then component-based for heavy, rarely used, below-the-fold or interaction-triggered features.

**"Splitting made navigation slower. Why, and how would you fix it?"** Chunks now load on navigation, possibly in a waterfall. Prefetch on hover or viewport, rely on bundler preloads for dependencies, and load route data in parallel with the chunk.

**Follow-up: "How do content hashes help?"** They make chunk URLs immutable, so they can be cached forever and a deploy only invalidates changed chunks.

## Practice

1. Build a small app with three routes using `React.lazy`, run a production build, and list the chunks and their sizes.
2. Add a dynamic import of a large library behind a button and confirm in the Network panel that it loads only on click.
3. Add hover prefetching to a navigation link and measure the difference in time to show the next route on a throttled network.
4. Modify `lazy-module.js` so the first download fails, and add retry logic that succeeds on the second attempt.

```quiz
Q: A module is loaded with `import('./editor.js')` on click, but the editor code still appears in the main bundle. What is the most likely cause?
- [ ] Dynamic imports never split code
- [x] Another eagerly loaded module imports `editor.js` statically, so the bundler must include it in the main chunk
- [ ] The editor is too small to split
- [ ] The browser does not support `import()`
> A split only removes code from the main chunk if nothing on the eager path imports it statically. If one static import exists, the module is needed at startup anyway.
```

```quiz
Q: Why does caching the *promise* of a chunk load, rather than the loaded module, matter?
- [ ] Promises use less memory than modules
- [x] Calls made while the chunk is still downloading share the same request instead of starting duplicates
- [ ] It makes the module evaluate twice
- [ ] Browsers can only cache promises
> If only the finished module were cached, two calls during the download would both see "not loaded" and both fetch. Storing the promise immediately makes concurrent callers wait on one download, which is how browsers handle repeated `import()` of a URL.
```

```quiz
Q: Which change best removes a chunk waterfall on navigation to `/settings`?
- [ ] Combining all routes back into one bundle
- [ ] Wrapping the route in two `Suspense` boundaries
- [x] Prefetching the Settings chunk when the user hovers or sees the link, and loading its data in parallel with the chunk
- [ ] Adding `loading="lazy"` to the script tag
> Prefetching starts the download before the click, and parallel data loading stops the data request from waiting for the code. Undoing the split works but gives back the startup cost; `loading="lazy"` does not apply to scripts.
```

## Quick revision {#quick-revision}

- Dynamic `import()` returns a promise of the module namespace; bundlers treat it as a split point.
- Modules are evaluated once; concurrent and later imports share the cached result.
- Split by route first; then heavy, non-critical components; bundlers add vendor and shared chunks.
- Lazy components need `Suspense` fallbacks sized like the content.
- Content-hashed chunk names + `immutable` caching: deploys only invalidate changed chunks.
- Waterfalls: avoid nested lazy chains; bundler preloads dependencies; prefetch on hover/viewport/idle; load data with code.
- A static import anywhere on the eager path cancels a split.
- Handle chunk load errors (retry/reload); keep old chunks after deploys.
- HTTP/2 makes tens of chunks cheap, but hundreds of tiny ones still cost.

## Key takeaways {#key-takeaways}

- Code splitting trades a smaller first load for loading work later; it pays when users skip most of the code.
- Dynamic `import()` is the single mechanism under every framework's lazy loading.
- Route-level splitting gives the biggest win; component splitting is for large, rarely needed features.
- Every split adds a possible wait, so pair splitting with prefetching and parallel loading.
- Hashed, immutable chunks make splitting a caching win as well as a startup win.
