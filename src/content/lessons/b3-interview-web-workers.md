---
summary: Web Workers and Service Workers both run JavaScript off the page's main thread, but they solve different problems — one keeps heavy computation from freezing the UI, the other sits between your app and the network. You will learn what each can and cannot do, how data moves between threads, and how to choose in an interview design question.
difficulty: intermediate
minutes: 40
objectives:
  - Explain why long computations on the main thread freeze the UI and how a Web Worker avoids it
  - Compare dedicated workers, shared workers and service workers by lifetime, scope and capabilities
  - Explain how postMessage copies data with structured clone and when to transfer instead
  - Describe the service worker lifecycle and how fetch interception enables offline support and caching
  - Choose the right worker type for scenarios such as image processing, offline apps and push notifications
---

## Introduction

A browser tab runs your JavaScript, style calculation, layout, paint scheduling and input handling on one **main thread**. If your code parses a 50 MB CSV file or filters a million rows for two seconds, nothing else can happen on that thread: clicks are not handled, animations stop, and the page feels frozen. Splitting work into chunks helps a little; moving it to another thread helps far more.

A **Web Worker** is a script that runs on a separate thread, with its own event loop and global scope, and talks to the page only by passing messages. It exists to keep heavy computation away from the UI.

A **Service Worker** is also a script running outside the page, but its job is different. It is registered for an origin and a URL scope, sits between your pages and the network as a programmable proxy, and can answer requests from a cache, run when no page is open (for push notifications and background sync), and make the app work offline.

They share a name and some APIs, so interviewers ask you to tell them apart. The short answer: **Web Workers are for CPU work tied to a page; Service Workers are for network control tied to an origin.**

## Before you start

- **The event loop** — why a long task blocks rendering and input. See [[b3-browser-event-loop]] and [[b1-event-loop]].
- **Promises and async code** — workers communicate asynchronously. See [[b1-promises]].
- **HTTP caching** — service workers add a programmable cache layer on top. See [[b3-interview-http-caching]].
- Deeper material: [[b3-web-workers]], [[b3-dedicated-workers]], [[b3-shared-workers]] and [[b3-service-workers]].

## The intuition

Picture a restaurant. The main thread is the waiter: takes orders, brings food, answers customers. If the waiter also kneads bread for ten minutes, customers wait. A **Web Worker** is a baker in the back room: the waiter hands over a note ("bake this"), keeps serving, and gets a note back when the bread is ready. The baker cannot walk into the dining room (no DOM access).

A **Service Worker** is the restaurant's front-door host who intercepts every delivery and every customer request. If the kitchen is closed (the network is down), the host can serve something from the pantry (cache). The host belongs to the restaurant, not to one table, and may be called in even when no customer is seated (push messages) — but is sent home when idle.

## Web Workers: computation off the main thread

You create a dedicated worker from a script URL. The page and the worker each get a `postMessage` method and a `message` event.

```js title="main.js"
const worker = new Worker(new URL('./stats-worker.js', import.meta.url), { type: 'module' });

worker.onmessage = (event) => {
  console.log('mean is', event.data.mean);
};
worker.onerror = (event) => console.error('worker failed', event.message);

worker.postMessage({ values: Array.from({ length: 1_000_000 }, (_, i) => i) });
```

```js title="stats-worker.js"
self.onmessage = (event) => {
  const { values } = event.data;
  let sum = 0;
  for (const v of values) sum += v;
  self.postMessage({ mean: sum / values.length });
};
```

These two files need a browser page, so they are not run here; the page would log `mean is 499999.5`. The page stays responsive while the loop runs, because the loop is on the worker's thread. `{ type: 'module' }` lets the worker use `import` ([[b3-worker-modules]]); the `new URL(…, import.meta.url)` form lets bundlers such as Vite and webpack find and bundle the worker file.

### What a worker can and cannot do

A worker's global object is `self` (a `DedicatedWorkerGlobalScope`), not `window`. It has `fetch`, WebSockets, timers, `IndexedDB`, the Cache API, `crypto`, `OffscreenCanvas` and `importScripts` (classic workers only). It does **not** have the DOM: no `document`, no `window`, no `localStorage`, and it cannot touch elements. Results must be sent back and applied by the page. See [[b3-worker-limitations]].

Workers are real operating-system threads with their own JavaScript engine instance, so each costs memory and start-up time (roughly milliseconds to tens of milliseconds, depending on the device and script size). Create one and reuse it, or keep a small pool, rather than one per task. Stop one with `worker.terminate()` from the page or `self.close()` from inside ([[b3-worker-termination]]).

### How data moves: copy or transfer

`postMessage` does not share objects. It copies them with the **structured clone algorithm**, which supports plain objects, arrays, `Date`, `Map`, `Set`, typed arrays, `Blob`, cycles, and more — but not functions, DOM nodes, or class prototypes. `structuredClone()` runs the same algorithm, so we can watch its rules in Node.js:

```js title="structured-clone.js"
// postMessage copies data with the structured clone algorithm.
// structuredClone() runs the same algorithm, so we can watch it here.
const original = {
  when: new Date(0),
  tags: new Set(['a', 'b']),
  nested: { n: 1 },
};
original.self = original; // cycles are fine

const copy = structuredClone(original);
console.log(copy.when instanceof Date, copy.tags.has('b'), copy.self === copy);
console.log('same object?', copy.nested === original.nested);

try {
  structuredClone({ onDone: () => {} });
} catch (err) {
  console.log(err.name);
}

class Point { constructor(x) { this.x = x; } }
const p = structuredClone(new Point(3));
console.log(p.x, p instanceof Point);

// Transfer: the buffer moves instead of being copied
const buf = new ArrayBuffer(8);
const moved = structuredClone(buf, { transfer: [buf] });
console.log(buf.byteLength, moved.byteLength);
```

```output
true true true
same object? false
DataCloneError
3 false
0 8
```

Line by line: dates, sets and cycles survive; the copy is a new object, so changes in the worker do not affect the page; a function makes cloning throw `DataCloneError`; a class instance arrives as a plain object (its data is kept, its prototype and methods are lost); and **transferring** an `ArrayBuffer` moves ownership, leaving the sender's buffer empty (`byteLength` 0). Copying a 100 MB buffer takes time on both threads, while transferring is close to free. Use `worker.postMessage(msg, [buffer])` for large binary data such as images and audio; see [[b3-postmessage-structured-clone]] and [[b3-worker-transferables]].

For truly shared memory, `SharedArrayBuffer` with `Atomics` lets threads read and write the same bytes, but browsers only enable it on **cross-origin isolated** pages (served with `Cross-Origin-Opener-Policy: same-origin` and `Cross-Origin-Embedder-Policy: require-corp`), as a defence against Spectre-style timing attacks. See [[b3-cross-origin-isolation]].

### Good uses

Parsing and transforming large data (CSV, JSON, Markdown, syntax highlighting), image and video processing, compression and hashing, search indexes, physics or game simulation, running WebAssembly modules, and rendering with `OffscreenCanvas`. See [[b3-worker-use-cases]] and [[b3-worker-heavy-computation]]. Do not use a worker for small tasks: the message copy and thread hop can cost more than the work itself.

### Shared Workers

A **SharedWorker** is one worker instance shared by every same-origin page (tabs, iframes) that constructs it with the same URL and name. Pages talk to it through a `MessagePort`. It is useful for one WebSocket connection shared across tabs, or a shared in-memory cache. Support has historically been uneven (Chrome for Android lacked it for many years), so many apps use `BroadcastChannel` ([[b3-broadcast-channel]]) or a service worker instead.

## Service Workers: a proxy between your app and the network

A service worker is registered by a page, then installed and controlled by the browser:

```js title="register.js"
if ('serviceWorker' in navigator) {
  navigator.serviceWorker.register('/sw.js', { scope: '/' });
}
```

Its **scope** is the URL path it controls (by default, the directory of the script). Once active, every request from a controlled page in that scope — navigations, scripts, images, `fetch` calls — triggers a `fetch` event in the service worker, which may answer it any way it likes ([[b3-sw-fetch-intercept]]).

```js title="sw.js"
const CACHE = 'shell-v3';
const SHELL = ['/', '/app.3f9a1c.js', '/styles.8b2d.css'];

self.addEventListener('install', (event) => {
  // Do not finish installing until the shell is cached
  event.waitUntil(caches.open(CACHE).then((c) => c.addAll(SHELL)));
});

self.addEventListener('activate', (event) => {
  // Delete caches from older versions
  event.waitUntil(
    caches.keys().then((keys) =>
      Promise.all(keys.filter((k) => k !== CACHE).map((k) => caches.delete(k))))
  );
});

self.addEventListener('fetch', (event) => {
  if (event.request.method !== 'GET') return; // let the network handle it
  event.respondWith(
    caches.match(event.request).then((hit) => hit ?? fetch(event.request))
  );
});
```

This is a cache-first strategy for the app shell: matching requests are answered from the Cache API ([[b3-sw-cache-api]]) and everything else goes to the network. Real apps choose per route — cache-first for versioned assets, network-first for HTML and API data, stale-while-revalidate for content that can be slightly old ([[b3-service-worker-cache]]). Libraries such as Workbox generate this code.

### The lifecycle

The lifecycle is what makes service workers tricky. A new version does not take over immediately, because pages already open are controlled by the old one and might break if it changed underneath them.

```mermaid title="Service worker lifecycle"
stateDiagram-v2
  [*] --> Installing: register or byte-changed sw.js
  Installing --> Installed: install handler succeeds
  Installing --> Redundant: install fails
  Installed --> Activating: no pages use old version, or skipWaiting()
  Activating --> Activated: activate handler finishes
  Activated --> Redundant: replaced by newer version
```

1. **Install** — runs once per version; usually pre-caches files. If it fails, this version is discarded.
2. **Waiting** — the new version waits while any tab still uses the old one. Closing all tabs (a refresh is not enough when only one tab is open, because the old page stays until the new one commits) lets it proceed. `self.skipWaiting()` skips this wait.
3. **Activate** — the place to delete old caches. `clients.claim()` makes it control already-open pages immediately.

The browser checks for updates on navigation (and at least every 24 hours), comparing the script byte-for-byte. Serve `sw.js` itself with `Cache-Control: no-cache` so updates are seen.

### Other properties

- **Event-driven and short-lived.** The browser starts the worker for an event and stops it when idle, often after tens of seconds. Global variables do not survive; keep state in IndexedDB or the Cache API.
- **HTTPS only** (plus `localhost` for development), because a proxy that can rewrite every response is powerful.
- **No DOM, no synchronous storage**, like Web Workers.
- **Background features**: Push API with notifications, Background Sync (Chromium), and periodic sync, which run with no page open, subject to browser permissions and limits.
- **Not for heavy computation.** It is shared by all pages in its scope and is on the critical path of every request; slow code there slows every load.

## Comparison

| | Dedicated Web Worker | Shared Worker | Service Worker |
|---|---|---|---|
| Purpose | Offload CPU work | Shared state between same-origin pages | Network proxy, offline, push |
| Created by | `new Worker(url)` | `new SharedWorker(url)` | `navigator.serviceWorker.register(url)` |
| Bound to | One page | All pages using it | Origin + scope |
| Lifetime | Until page closes or `terminate()` | Until last page disconnects | Started per event; browser-managed |
| Runs with no page open | No | No | Yes, for push / sync events |
| Intercepts `fetch` | No | No | Yes |
| DOM access | No | No | No |
| Requires HTTPS | No | No | Yes |
| Communication | `postMessage` | `MessagePort` | `postMessage`, `clients` API, events |

## In real systems

Web Workers run the language services of browser-based editors such as VS Code for the web and Monaco, the document parsing in PDF.js, WebAssembly-heavy tools such as image editors, and spreadsheet engines that recalculate formulas off the main thread. Libraries such as Comlink wrap `postMessage` in a promise-based RPC so calling a worker looks like calling an async function. Service Workers power Progressive Web Apps (PWAs): offline-capable apps cache the app shell and recent data, and many sites use them to receive push notifications. Teams debug them in the Application panel's Service Workers section ([[b3-devtools-service-workers]]), where you can see waiting versions, force updates and bypass the worker.

## Trade-offs and alternatives

Workers add complexity: separate files and bundling, asynchronous messaging, copying costs, and harder debugging. For work under ~50 ms, splitting it with `scheduler.yield()` (Chromium) or `setTimeout` chunks on the main thread may be enough. For server-heavy apps, moving the computation to the server can be simpler.

Service workers add a cache you must version and a lifecycle that can strand users on old code if mishandled. If you only need asset caching, HTTP caching with fingerprinted URLs already gives most of the benefit. Add a service worker when you need offline support, custom caching per route, push, or background sync.

## Common mistakes

- **Trying to touch the DOM in a worker.** `document` is undefined. Send data back and update the DOM on the page.
- **Posting huge objects repeatedly.** Each message is a deep copy. Transfer `ArrayBuffer`s, or keep data in the worker and send queries.
- **Expecting class instances to survive `postMessage`.** They arrive as plain objects without methods.
- **Doing CPU work in a service worker.** It delays every request in scope. Use a Web Worker.
- **Keeping state in service worker globals.** The worker is stopped when idle; use IndexedDB.
- **Caching `sw.js` for a long time** or calling `skipWaiting()` without a plan, so open pages mix old HTML with new cached assets. Prompt the user to reload when a new version is waiting.
- **Forgetting to delete old caches** in `activate`, letting storage grow until the browser evicts everything.

## Interview perspective

**"Web Worker vs Service Worker?"** Purpose (CPU offload vs network proxy), binding (page vs origin and scope), lifetime (page-lived vs event-driven), capabilities (only service workers intercept fetch, run with no page open, and need HTTPS). Both lack the DOM.

**"A page freezes while filtering 500,000 rows. What do you do?"** Measure first in the Performance panel; then move filtering to a worker with the data kept in the worker, send only queries and the visible results back, and virtualise the list. Mention transfer for binary data.

**"Make this app work offline."** Service worker with pre-cached shell on install, network-first for HTML and API with cache fallback, IndexedDB for user data and a queue of pending writes, cache versioning in `activate`, and an update prompt.

> [!INTERVIEW] The one-line distinction
> "A Web Worker is a background thread for my page's computation; a Service Worker is a background proxy for my origin's network traffic."

## Practice

1. Move the `stats-worker.js` example to transfer a `Float64Array` instead of copying an array, and explain what happens to the page's copy after sending.
2. Write the `fetch` handler for a network-first strategy for HTML navigations with a cached offline page as fallback.
3. A user reports that after a deploy, the app shows the old UI until they close all tabs. Explain why, and design an update flow.

```quiz
Q: Which task belongs in a dedicated Web Worker rather than a Service Worker?
- [ ] Serving the app shell when the network is down
- [ ] Showing a push notification when no tab is open
- [x] Resizing and compressing a large photo before upload
- [ ] Intercepting API requests to add caching
> Image processing is CPU work for one page. Offline serving, push and request interception are network-proxy and origin-level jobs that only a Service Worker can do.
```

```quiz
Q: A page sends a 200 MB `ArrayBuffer` to a worker with `worker.postMessage(buf, [buf])`. What is `buf.byteLength` on the page afterwards?
- [ ] 200 MB, because postMessage always copies
- [x] 0, because the buffer was transferred and the page no longer owns it
- [ ] Undefined, because the variable is deleted
- [ ] It throws DataCloneError
> Listing the buffer in the transfer list moves ownership to the worker. The page's buffer becomes detached with length 0, and no copy is made.
```

```quiz
Q: A new version of `sw.js` installs successfully, but open pages still use the old version. Why?
- [ ] The browser failed to download the new file
- [x] The new worker waits until no page is controlled by the old one, unless `skipWaiting()` is called
- [ ] Service workers only update every 24 hours
- [ ] The new version must be registered with a different scope
> The waiting phase protects open pages from a worker change mid-session. Closing all controlled tabs, or `skipWaiting()` plus `clients.claim()`, lets the new version take over.
```

## Quick revision {#quick-revision}

- Main thread runs JS, layout, paint, input; long tasks freeze the UI.
- **Web Worker**: separate thread for CPU work; no DOM; `postMessage`; one per page; reuse or pool.
- `postMessage` = structured clone (no functions, no prototypes, cycles OK); transfer `ArrayBuffer`s to avoid copying; `SharedArrayBuffer` needs cross-origin isolation.
- **Shared Worker**: one instance for same-origin pages via `MessagePort`; uneven support.
- **Service Worker**: origin + scope proxy; `fetch` interception; Cache API; push and sync with no page open; HTTPS; event-driven, short-lived.
- Lifecycle: install (precache) → waiting → activate (clean old caches); `skipWaiting`, `clients.claim`; serve `sw.js` with `no-cache`.
- CPU work never in a service worker; network control never in a Web Worker.

## Key takeaways {#key-takeaways}

- Both worker types run off the main thread without DOM access, but they solve different problems.
- Use a Web Worker to keep expensive computation from blocking input and rendering.
- Messages are copied by structured clone; transfer large binary data instead.
- Use a Service Worker to control network requests, work offline and receive push messages.
- The service worker lifecycle exists to avoid breaking open pages; plan versioning and updates deliberately.
