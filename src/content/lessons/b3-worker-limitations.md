---
summary: A Web Worker can run almost any computation, but it cannot touch the page. You will learn exactly which APIs a worker has and lacks, why the browser draws the line there, and the patterns for getting work done across that line.
difficulty: intermediate
minutes: 35
objectives:
  - Explain why workers have no access to the DOM, window or synchronous page state
  - List which common APIs are available in a worker and which are not
  - Detect at run time whether code is running in a worker
  - Design a split where the worker computes and the main thread renders
  - Work around missing APIs such as localStorage and canvas drawing
---

## Introduction

When developers first move code into a [[b3-web-workers|Web Worker]], the most common error they
see is `ReferenceError: document is not defined`. Workers run JavaScript on a separate thread, and
that thread has no page. There is no `document`, no `window`, no elements to query or style. This
lesson explains what is missing, why it has to be missing, what *is* available, and how real apps
structure work so that the limitation stops being a problem.

## Before you start

- [[b3-web-workers]] — creating a worker and exchanging messages with `postMessage`.
- [[b3-main-thread]] — what the main thread does besides running your code.
- [[b3-rendering-engine]] — how style, layout and paint turn the DOM into pixels.

## Why there is no DOM

The DOM is a large, mutable tree of objects that the browser's rendering engine reads constantly:
to compute styles, to lay out boxes, to paint, to hit-test where a click landed. The engine's
DOM implementation is **not thread-safe**. It was built on the assumption that only the main thread
changes it, so it has no locks. If a worker could set `element.style.width` while the main thread
was in the middle of laying out that element, the engine would read half-updated state and could
crash or draw garbage.

Browser makers had two choices: add locking throughout the DOM and rendering engine (slow, and a
deadlock risk that every web developer would have to understand), or keep the DOM on one thread
and give other threads no way to reach it. They chose the second. A worker gets its own JavaScript
realm with its own global object (`DedicatedWorkerGlobalScope`, `SharedWorkerGlobalScope` or
`ServiceWorkerGlobalScope`), and that global simply has no `document` property. Separate memory is
the same decision applied to your own data: since nothing is shared, nothing needs a lock.

The consequence is a clear division of labour. **The worker computes; the main thread renders.**

## What a worker has and lacks

| Available in a worker | Not available |
|---|---|
| `self`, `globalThis`, `postMessage`, `close()` | `window`, `document`, `parent`, `opener` |
| `fetch`, `XMLHttpRequest`, `WebSocket`, `EventSource` | Any DOM element, `DOMParser` |
| `IndexedDB`, Cache API, `crypto.subtle`, `crypto.getRandomValues` | `localStorage`, `sessionStorage` |
| `setTimeout`, `setInterval`, `queueMicrotask`, promises | `requestAnimationFrame` in older browsers (dedicated workers have it in current Chrome, Firefox and Safari) |
| `importScripts()` (classic) or `import` (module workers) | `alert`, `confirm`, `prompt` |
| `OffscreenCanvas`, `ImageBitmap`, `createImageBitmap` | Drawing on an on-page `<canvas>` directly |
| `TextEncoder`, `TextDecoder`, `URL`, `Blob`, `FileReader`, `FileReaderSync` | `history`, page `location` (a read-only `WorkerLocation` exists) |
| `navigator` (subset: `hardwareConcurrency`, `onLine`, `userAgent`, `storage`) | `navigator.clipboard`, geolocation and other permission prompts |
| `WebAssembly`, `structuredClone`, `performance.now()` | Event listeners on page elements |

A few rows need a reason:

- **`localStorage` is synchronous.** Reading it blocks until the value is available, and the
  storage is shared with the page's thread. Making that safe across threads would need locks,
  so workers get the asynchronous `IndexedDB` instead ([[b3-indexeddb]]).
- **No prompts or permission dialogs.** Anything that shows UI belongs to a document.
- **`FileReaderSync` exists only in workers.** Blocking reads are acceptable there because a
  blocked worker freezes nothing on screen.
- **`DOMParser` is a DOM API**, so parsing HTML or XML in a worker needs a JavaScript parser
  library, or the main thread.

> [!NOTE] Service workers have fewer APIs still
> A service worker has no synchronous APIs at all (no `XMLHttpRequest`, no `FileReaderSync`, no
> `importScripts` after installation), because the browser may stop it whenever it is idle. See
> [[b3-service-workers]].

## Detecting where code runs

Shared utility code sometimes runs on both sides. Test for the global, not the browser:

```js title="where.js"
const inWorker =
  typeof WorkerGlobalScope !== 'undefined' && self instanceof WorkerGlobalScope;
const hasDom = typeof document !== 'undefined';
console.log({ inWorker, hasDom });
```

```output
{ inWorker: false, hasDom: false }
```

That output is from Node, which has neither a page nor a worker global. On a page it prints
`{ inWorker: false, hasDom: true }` and inside a dedicated worker `{ inWorker: true, hasDom: false }`.
Use `globalThis` rather than `window` in shared code so it runs everywhere.

## Working with the limitation

### Compute in the worker, render on the main thread

The standard pattern is that the worker returns *data* and the main thread turns data into UI:

```js title="search.worker.js"
let index = [];
self.onmessage = ({ data }) => {
  if (data.type === 'load') index = data.items;
  if (data.type === 'query') {
    const q = data.q.toLowerCase();
    const hits = index.filter((item) => item.title.toLowerCase().includes(q)).slice(0, 20);
    self.postMessage({ type: 'results', hits });
  }
};
```

```js title="main.js"
worker.onmessage = ({ data }) => {
  const list = document.querySelector('#results');
  list.replaceChildren(
    ...data.hits.map((hit) => Object.assign(document.createElement('li'), {
      textContent: hit.title,
    })),
  );
};
input.addEventListener('input', () => worker.postMessage({ type: 'query', q: input.value }));
```

(Browser-only; not run here.) The filtering over a large index happens off the main thread; the
twenty DOM insertions are cheap and happen where they must. In React the same split holds: the
worker's message handler calls `setState`, and React renders.

A tempting alternative is for the worker to build an HTML string and the page to assign it with
`innerHTML`. That works, but it re-introduces cross-site scripting risk if any data came from
users ([[b3-xss]]), and it throws away the DOM the page already has. Send data, not markup.

### Drawing with OffscreenCanvas

Canvas drawing is the one rendering job a worker can do. The page calls
`canvas.transferControlToOffscreen()` and transfers the resulting `OffscreenCanvas` to the worker,
which draws with a normal 2D or WebGL context; the browser shows the frames in the on-page canvas.
`OffscreenCanvas` is supported in Chrome 69+, Firefox 105+ and Safari 16.4+ (2D contexts; WebGL
in Safari from 17).

```js title="main.js"
const offscreen = document.querySelector('canvas').transferControlToOffscreen();
worker.postMessage({ canvas: offscreen }, [offscreen]);
```

### Replacing missing storage and events

Use IndexedDB or the Cache API for storage. For input events, listen on the main thread and post
the relevant numbers (pointer coordinates, key codes), never the event object, which is not
cloneable.

## Common mistakes

- **Importing a library that touches `window` at load time.** Many UI libraries do. The worker
  throws a `ReferenceError` on start-up; keep such imports out of worker bundles.
- **Posting DOM nodes or events.** They throw `DataCloneError`. Post plain values.
- **Using `localStorage` for worker settings.** It is not there; pass settings in a message or use
  IndexedDB.
- **Assuming no DOM means no network or timers.** Workers have `fetch`, WebSockets and timers.

## Interview perspective

"Why can't a worker touch the DOM?" Good answers mention that the DOM and rendering engine are
single-threaded and unsynchronised, so allowing a second thread would require locks everywhere.
Isolation keeps both threads fast and data races impossible. A strong follow-up is naming the two
sanctioned exceptions to "workers cannot render": `OffscreenCanvas` and sending data back for the
main thread to apply.

```quiz
Q: Why does `localStorage` not exist in a worker while `IndexedDB` does?
- [ ] Workers cannot access any storage for security reasons
- [x] `localStorage` is a synchronous API shared with the page's thread, which would need cross-thread locking
- [ ] `IndexedDB` is a DOM API and workers have a special DOM for it
> `localStorage` blocks its caller until the value is read or written. Exposing that to another
> thread safely would require locks. `IndexedDB` is asynchronous and designed for concurrent
> access, so it is available in workers. It is not a DOM API.
```

```quiz
Q: A worker needs to draw a 60 fps chart. What is the right approach?
- [ ] Post a `<canvas>` element to the worker
- [ ] Have the worker set `canvas.style` properties through `self.document`
- [x] Transfer an `OffscreenCanvas` from `transferControlToOffscreen()` and draw on it in the worker
> DOM elements cannot be cloned or transferred, and a worker has no document. `OffscreenCanvas`
> is the transferable object designed for this: the worker draws, and the browser presents the
> frames in the on-page canvas.
```

## Quick revision {#quick-revision}

- No `window`, `document`, elements, `localStorage`, `alert`, clipboard or permission prompts.
- Available: `fetch`, WebSocket, IndexedDB, Cache API, timers, crypto, `OffscreenCanvas`,
  WebAssembly, `TextEncoder`, `FileReaderSync`.
- Reason: the DOM and renderer are single-threaded without locks; isolation avoids data races.
- Pattern: worker returns data, main thread updates the DOM (or React state).
- Canvas exception: `transferControlToOffscreen()` + transfer.
- Detect: `self instanceof WorkerGlobalScope`; use `globalThis` in shared code.

## Key takeaways {#key-takeaways}

- A worker is a computer without a screen: it can calculate, fetch and store, but not display.
- The missing DOM is a deliberate design that keeps the rendering engine lock-free.
- Synchronous page APIs such as `localStorage` are missing for the same reason; use IndexedDB.
- Structure worker code as "data in, data out", and keep DOM updates on the main thread.
- `OffscreenCanvas` is the way to render graphics from a worker.
