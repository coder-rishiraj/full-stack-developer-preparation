---
summary: AbortSignal is not only for fetch. Event listeners, streams, Web Locks and many Node.js APIs accept a signal, and you can make your own functions accept one too. You will learn how to use one signal to tear down everything a feature started.
difficulty: intermediate
minutes: 35
objectives:
  - Remove groups of event listeners with the signal option of addEventListener
  - Cancel stream pipes and other platform operations that accept a signal
  - Write an abortable function that checks, subscribes and cleans up correctly
  - Design a single cleanup signal for a feature, component or request handler
---

## Introduction

[[b3-abort-controller]] introduced AbortController through `fetch`. But the DOM Standard defines AbortSignal as a general mechanism, and the platform has steadily adopted it: by now, "accept a `signal` option" is the conventional way for any asynchronous web or Node.js API to be cancellable.

That makes a powerful pattern possible. A feature (a modal, a drag operation, a page, a server request) creates **one controller**, passes its signal to everything it starts (listeners, requests, streams, timers), and calls `abort()` once when it ends. All of it is torn down together, with no list of handles to remember.

## Before you start

- **AbortController and AbortSignal** — see [[b3-abort-controller]].
- **`addEventListener` and its options** — see [[b3-add-event-listener]] and [[b3-event-listener-options]].
- **Streams** — see [[b3-fetch-streaming]] and [[b3-readablestream-body]].

## Event listeners

Since 2021 (Chrome 90, Firefox 86, Safari 15) `addEventListener` accepts `{ signal }`. When the signal aborts, the listener is removed, exactly as if you had called `removeEventListener` with the same function and options.

```js title="listener-signal.js"
const target = new EventTarget();
const controller = new AbortController();

target.addEventListener('ping', () => console.log('ping A'), { signal: controller.signal });
target.addEventListener('ping', () => console.log('ping B'), { signal: controller.signal });
target.dispatchEvent(new Event('ping'));

controller.abort();
target.dispatchEvent(new Event('ping'));
console.log('after abort: no listeners ran');

target.addEventListener('ping', () => console.log('never'), { signal: AbortSignal.abort() });
target.dispatchEvent(new Event('ping'));
```

```output
ping A
ping B
after abort: no listeners ran
```

The example uses a plain `EventTarget` so it runs anywhere; `window`, `document` and elements behave the same. Two points stand out. One `abort()` removed both listeners, including anonymous arrow functions that `removeEventListener` could never have removed, because you need the same function reference for that. And adding a listener with an already-aborted signal does nothing at all.

A typical use is a drag interaction: on `pointerdown`, create a controller and add `pointermove` and `pointerup` listeners on `window` with its signal; on `pointerup`, call `abort()`. Every listener for that drag disappears at once.

## Streams

The Streams Standard uses signals in two places:

- `readable.pipeTo(writable, { signal })` stops the pipe when the signal aborts: by default it cancels the readable and aborts the writable, and the returned promise rejects with the reason. `preventCancel` and `preventAbort` options keep either side open.
- A `WritableStream`'s underlying sink receives `controller.signal`, which aborts when someone calls `writable.abort()`, so a sink can cancel an in-progress write.

```js title="pipe-signal.js"
function sleep(ms) { return new Promise((r) => setTimeout(r, ms)); }
let n = 0;
const source = new ReadableStream({
  pull(ctl) { return sleep(10).then(() => ctl.enqueue(++n)); },
});
const sink = new WritableStream({ write(chunk) { console.log('wrote', chunk); } });

const controller = new AbortController();
setTimeout(() => controller.abort(), 35);
try {
  await source.pipeTo(sink, { signal: controller.signal });
} catch (e) {
  console.log('pipeTo:', e.name);
}
```

```output
wrote 1
wrote 2
pipeTo: AbortError
```

How many chunks are written before the abort depends on timer scheduling, so you may see two or three `wrote` lines; the final line is always `pipeTo: AbortError`. Because a `fetch` response body is a ReadableStream that is itself tied to the fetch's signal, one controller can stop a download and the pipe consuming it.

## Other web APIs

| API | How the signal is passed | Notes |
|---|---|---|
| `fetch` | `fetch(url, { signal })` | See [[b3-abort-fetch]] |
| `addEventListener` | `{ signal }` option | Removes the listener |
| `ReadableStream.pipeTo` / `pipeThrough` | `{ signal }` option | Cancels/aborts both ends |
| Web Locks: `navigator.locks.request` | `{ signal }` option | Aborts *waiting* for a lock, not a held lock |
| Credential Management / WebAuthn: `navigator.credentials.get` / `create` | `{ signal }` option | Cancels the browser prompt |
| `scheduler.postTask` | `{ signal }` option (a `TaskSignal`) | Chromium-only at the time of writing |

Some APIs that sound cancellable are not: `setTimeout`, `requestAnimationFrame`, `IndexedDB` requests and `navigator.geolocation` have their own handles (`clearTimeout`, `cancelAnimationFrame`, transaction `abort()`, `clearWatch`) and do not take a signal. Wrap them, as shown below.

## Node.js APIs

Node.js adopted the same object. In Node 16+ you can pass `{ signal }` to `fetch`, `setTimeout`/`setInterval` from `node:timers/promises`, `events.once` and `events.on`, `fs.readFile`/`writeFile` and `fs.promises` equivalents, `child_process.spawn`/`exec` (which kills the child), `http.request`, `stream.pipeline` and `readline`. A server can create a controller per incoming request, abort it on `req.on('close')`, and pass the signal down so that a client disconnect stops database calls and downstream fetches that support it.

## Making your own functions abortable

Any function that waits can accept a signal. The recipe has four parts: **check** (reject at once if already aborted), **subscribe** (react to future aborts), **clean up** (stop the underlying work), and **unsubscribe** when finishing normally.

```js title="abortable-sleep.js"
function sleep(ms, { signal } = {}) {
  return new Promise((resolve, reject) => {
    if (signal?.aborted) return reject(signal.reason);          // check
    const onAbort = () => { clearTimeout(timer); reject(signal.reason); }; // clean up
    const timer = setTimeout(() => {
      signal?.removeEventListener('abort', onAbort);            // unsubscribe
      resolve(ms);
    }, ms);
    signal?.addEventListener('abort', onAbort, { once: true }); // subscribe
  });
}

async function processAll(items, signal) {
  const done = [];
  for (const item of items) {
    signal.throwIfAborted();          // checkpoint between steps
    await sleep(20, { signal });
    done.push(item);
  }
  return done;
}

console.log(await sleep(10));
const controller = new AbortController();
setTimeout(() => controller.abort(new Error('stopped')), 50);
try {
  await processAll([1, 2, 3, 4, 5], controller.signal);
} catch (e) {
  console.log('processAll:', e.message);
}
```

```output
10
processAll: stopped
```

Each part prevents a specific bug. Without the check, an already-aborted signal would never fire `abort` again and the promise would wait the full time. Without the cleanup, the timer would still fire later. Without the unsubscribe, a long-lived signal would keep a listener (and its closure) for every completed sleep. `processAll` shows the polling side: `throwIfAborted()` at each step stops CPU-bound or multi-step work between steps, and forwarding `signal` to `sleep` stops the step in progress.

> [!NOTE] Reject with the signal's reason
> Reject with `signal.reason` rather than a new error. Callers can then distinguish a timeout (`TimeoutError`) from a user cancel (`AbortError`) or a custom reason, exactly as they can with `fetch`.

## One signal per feature

Putting the pieces together, a component or feature can own one controller:

```js
function openPanel(panel) {
  const controller = new AbortController();
  const { signal } = controller;
  window.addEventListener('keydown', (e) => { if (e.key === 'Escape') close(); }, { signal });
  panel.addEventListener('click', onClick, { signal });
  fetch('/api/panel-data', { signal }).then(render).catch(ignoreAbort);
  function close() { controller.abort(); panel.hidden = true; }
  return close;
}
```

This is a page fragment (`panel`, `onClick`, `render` and `ignoreAbort` come from the surrounding code). Closing the panel removes both listeners and cancels the load in one call; nothing leaks if the panel is closed before the data arrives.

## Common mistakes

**Expecting a signal to work on APIs that ignore it.** Passing `{ signal }` to `setTimeout` or to a library that never reads it is silently ignored. Check the documentation, or wrap the API.

**Forgetting the already-aborted check** in your own functions, so they hang until their natural end.

**Accumulating listeners on a long-lived signal.** Remove them on success or use `{ once: true }`.

**Reusing the feature's controller after it has been aborted.** Opening the panel again needs a new controller.

**Assuming Web Locks abort releases a held lock.** The signal only cancels the wait; a held lock is released when its callback's promise settles.

## Interview perspective

**"How would you remove many anonymous listeners at once?"** Pass one signal to all of them and abort it. Strong answers mention browser support and that it also composes with `fetch` cleanup.

**"Make this callback-based or timer-based function cancellable."** Walk through check, subscribe, clean up, unsubscribe, and reject with `signal.reason`.

## Practice

1. Write `waitForEvent(target, type, { signal })` that resolves with the first event and rejects on abort, without leaking a listener in either case.
2. Wrap `requestAnimationFrame` in an abortable `nextFrame({ signal })`.
3. Implement a drag handler that uses one controller per drag and verify no `pointermove` listeners remain after `pointerup`.

```quiz
Q: Your `sleep(ms, { signal })` subscribes to `abort` but does not check `signal.aborted` first. What happens when called with an already-aborted signal?
- [ ] It rejects immediately
- [x] It waits the full `ms` and resolves, because `abort` never fires again
- [ ] It throws synchronously
- [ ] The browser aborts the timer automatically
> The `abort` event fires exactly once, at the moment of abort. A listener added afterwards is never called, so the function behaves as if no signal were passed. Always check `aborted` before subscribing.
```

## Quick revision {#quick-revision}

- Signal-aware web APIs: `fetch`, `addEventListener({ signal })`, `pipeTo`/`pipeThrough`, Web Locks (waiting only), `navigator.credentials`, `scheduler.postTask` (Chromium).
- Node: `fetch`, `timers/promises`, `events.once`/`on`, `fs`, `child_process`, `http.request`, `stream.pipeline`.
- Not signal-aware: `setTimeout`, `requestAnimationFrame`, IndexedDB, geolocation; wrap them.
- Own functions: check, subscribe (`{ once: true }`), clean up, unsubscribe on success, reject with `signal.reason`.
- One controller per feature tears down listeners, requests and streams together.

## Key takeaways {#key-takeaways}

- AbortSignal is the platform's general cancellation token, not a fetch feature.
- `addEventListener({ signal })` removes any number of listeners, anonymous ones included, with one call.
- Your own async functions become cancellable with a short, repeatable recipe.
- Owning one controller per feature or request makes cleanup complete and hard to forget.
