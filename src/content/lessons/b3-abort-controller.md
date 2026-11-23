---
summary: AbortController is the web platform's standard way to cancel asynchronous work. You will learn how a controller and its AbortSignal fit together, how to cancel fetch requests, how to put a timeout on any operation, and the mistakes that make cancellation silently fail.
difficulty: intermediate
minutes: 60
objectives:
  - Explain the split between AbortController (the side that cancels) and AbortSignal (the side that listens)
  - Cancel a fetch request and handle the resulting AbortError separately from real failures
  - Add a timeout to a request with AbortSignal.timeout and combine it with user cancellation using AbortSignal.any
  - Write your own function that accepts a signal and cleans up correctly when aborted
  - Debug common cancellation bugs such as reusing a spent controller or treating an abort as an error
---

## Introduction

Asynchronous work often outlives the reason it was started. A user types "rea" into a search box, and three requests are now in flight for "r", "re" and "rea"; only the last one matters. A user opens a product page, then clicks Back before it loads; the request for that page is now useless. An upload hangs because the network dropped; nobody will ever see it finish.

In each case you want to say "stop this, I no longer need it". Promises cannot say that on their own. A promise is only a placeholder for a future result: it has no method to stop the work behind it, and whoever holds the promise has no handle on the operation that produces it.

**`AbortController`** is the web platform's answer. It is a small, standard object, defined in the WHATWG DOM Standard, that represents "the right to cancel something". You create one, hand its **signal** to any operation that supports cancellation (`fetch`, event listeners, streams, many Node.js APIs, your own functions), and later call `controller.abort()`. Every operation holding that signal is told to stop.

```js
const controller = new AbortController();
fetch('/api/search?q=rea', { signal: controller.signal });
// later, when the result is no longer wanted:
controller.abort();
```

That is the whole idea. The rest of this lesson covers the details that decide whether it works in practice: what the signal object is, what an aborted `fetch` actually does to the network and to your promise, how to express timeouts, and how to write code that cooperates with cancellation. AbortController is available in every modern browser (since 2018–2019), in Web Workers, and as a global in Node.js 15 and later.

## Before you start

- **Promises and `async`/`await`** — cancellation shows up as a rejected promise. See [[b1-promises]] and [[b1-async-await]].
- **The Fetch API** — what `fetch()` returns and when it rejects. See [[b3-fetch]] and [[b3-fetch-error-handling]].
- **Events and `addEventListener`** — an AbortSignal is an event target that fires an `abort` event. See [[b3-add-event-listener]].
- **The event loop** — timers and promise callbacks run later, which is why abort is not instant. See [[b1-event-loop]].

## The intuition

Think of a **stop button wired to several machines**. The controller is the button; the signal is the wire. You run the wire to every machine that should stop together. Pressing the button does not reach into the machines and rip out their parts. It sends one message down the wire, "stop now", and each machine is built to react to that message by shutting itself down cleanly.

Two consequences follow, and they are the core of how AbortController behaves:

1. **One controller, many listeners.** The same signal can be passed to a `fetch`, three event listeners and a stream. One `abort()` stops them all.
2. **Cancellation is cooperative.** The controller only *announces* the abort. An operation stops only if it was written to watch the signal. `fetch` is; a plain `setTimeout` or a `for` loop in your code is not, unless you make it so.

Where the analogy stops working: a physical button can be pressed again after a reset. An AbortController cannot be reset. Once aborted, its signal stays aborted forever, so you create a new controller for each new piece of work.

## The two objects: controller and signal

The design splits cancellation into two objects on purpose:

| Object | Who holds it | What it can do |
|---|---|---|
| `AbortController` | The code that *decides* to cancel | `abort(reason?)`, and expose `.signal` |
| `AbortSignal` | The code that *does the work* | Report `aborted` and `reason`, fire an `abort` event, `throwIfAborted()` |

The split is a capability boundary. If you pass a signal into a library, the library can observe cancellation but cannot trigger it; only the holder of the controller can. That keeps "who may cancel" under your control.

```js title="controller-basics.js"
const controller = new AbortController();
const { signal } = controller;

console.log(signal.aborted, signal.reason);

signal.addEventListener('abort', () => {
  console.log('abort event, reason:', signal.reason.name);
});

controller.abort();
console.log(signal.aborted, signal.reason instanceof DOMException, signal.reason.name);

controller.abort('again'); // no effect: already aborted
console.log(signal.reason.name);
```

```output
false undefined
abort event, reason: AbortError
true true AbortError
AbortError
```

Read the output line by line. Before the abort, `aborted` is `false` and `reason` is `undefined`. Calling `abort()` with no argument does three things synchronously: sets `aborted` to `true`, sets `reason` to a new `DOMException` whose `name` is `"AbortError"`, and dispatches the `abort` event, which is why the listener's line prints *before* the next `console.log`. The second `abort('again')` is ignored: the first reason sticks and the event never fires twice.

### AbortSignal {#b3-abort-signal}

An **AbortSignal** is the read-only half of cancellation: an object that operations watch to learn whether, and why, they should stop. You almost never construct one directly; you get it from `controller.signal` or from one of the static factory methods below. Because it is what you pass around, it is the object that most APIs actually take as a parameter, usually as an option called `signal`.

An AbortSignal is an **`EventTarget`**, the same base type as DOM elements, so it supports `addEventListener('abort', ...)` and also an `onabort` property. On top of that it has a small set of members:

| Member | What it gives you |
|---|---|
| `signal.aborted` | `true` once aborted, never goes back to `false` |
| `signal.reason` | The value passed to `abort(reason)`, or an `AbortError` `DOMException` by default; `undefined` before abort |
| `signal.throwIfAborted()` | Throws `signal.reason` if aborted; otherwise does nothing |
| `'abort'` event | Fired exactly once, synchronously, when abort happens |
| `AbortSignal.abort(reason?)` | Returns a signal that is *already* aborted |
| `AbortSignal.timeout(ms)` | Returns a signal that aborts itself after `ms` with a `TimeoutError` |
| `AbortSignal.any(signals)` | Returns a signal that aborts when any of the given signals aborts |

**The reason.** Originally a signal could only say "aborted"; since 2022 (Chrome 98, Firefox 97, Safari 15.4, Node 17.2) `abort(reason)` accepts any value, and the operation rejects with that value. This lets the canceller explain *why*: a route change, a timeout, a user click. If you pass nothing, the reason is a `DOMException` named `AbortError`, which is what most existing code checks for.

```js title="signal-members.js"
try {
  AbortSignal.abort().throwIfAborted();
} catch (e) {
  console.log('thrown:', e.name);
}

const left = AbortSignal.abort(new Error('user left'));
console.log(left.aborted, left.reason.message);
```

```output
thrown: AbortError
true user left
```

`throwIfAborted()` (Chrome 100, Firefox 97, Safari 15.4) is the tool for **checkpoints** in your own code: call it between steps of a long job and the job stops at the next checkpoint after an abort. `AbortSignal.abort()` gives you a signal that is aborted from the start, which is handy in tests and for "this operation should not run at all" paths.

**Two ways to react.** Code that does work can either *poll* (check `signal.aborted` or call `throwIfAborted()` at safe points) or *subscribe* (add an `abort` listener that tears down a timer, socket or stream). Polling suits CPU loops you control; subscribing suits operations that are waiting on something external, because a waiting operation is not running any code that could poll. Robust functions do both: check once at the start (the signal may already be aborted, and an already-aborted signal will never fire `abort` again) and then subscribe.

> [!WARNING] A late listener never fires
> The `abort` event fires once. If you add a listener after the signal is already aborted, the listener is never called. Always check `signal.aborted` first, then subscribe.

**Lifetime.** A signal holds references to its listeners. A long-lived signal, for example one per page, that collects a new listener on every request will hold all of them until the signal is garbage-collected. Remove listeners when the operation finishes normally, or pass `{ once: true }`, which removes the listener after the first call.

## Aborting fetch requests {#b3-abort-fetch}

**Aborting a fetch** means passing an AbortSignal in the request options so that calling `abort()` stops the request and makes the `fetch` promise reject. It is the most common use of AbortController and the reason the API was created.

```js
const controller = new AbortController();
const promise = fetch('/api/report', { signal: controller.signal });
controller.abort();
```

### What abort does to the request

The Fetch Standard defines the effect precisely, and it depends on how far the request has got:

| Moment of `abort()` | What happens |
|---|---|
| Before `fetch` is called (signal already aborted) | No request is sent; the promise rejects immediately with `signal.reason` |
| While waiting for the response headers | The browser closes the connection (or cancels the HTTP/2 stream); the `fetch` promise rejects with `signal.reason` |
| After headers, while the body is being read | The body stream errors; the pending `response.json()`/`text()` call rejects |
| After the body has been fully read | Nothing; the work is already finished |

The rejection value is `signal.reason`. With a plain `abort()` that is a `DOMException` named `AbortError`; with `abort(new Error('route changed'))` it is that `Error`. Older browsers (before the reason support listed above) always reject with an `AbortError`, so code that checks `err.name === 'AbortError'` works everywhere when you call `abort()` without a reason.

The following program runs against a real local HTTP server in Node.js 22, whose `fetch` follows the same standard. The server takes 200 ms to answer; the client gives up after 50 ms.

```js title="abort-fetch.mjs"
import http from 'node:http';

const server = http.createServer((req, res) => {
  req.on('close', () => console.log('server: client went away, finished =', res.writableEnded));
  setTimeout(() => { if (!res.destroyed) res.end('{"n":1}'); }, 200);
}).listen(0);
const url = `http://localhost:${server.address().port}/slow`;

const controller = new AbortController();
setTimeout(() => controller.abort(), 50);
try {
  await fetch(url, { signal: controller.signal });
} catch (e) {
  console.log('client:', e.name, e instanceof DOMException);
}
setTimeout(() => server.close(), 300);
```

```output
client: AbortError true
server: client went away, finished = false
```

This program needs a Node.js HTTP server, so it does not run in the in-page runner; the output above is from Node 22. Notice the second line: the server *noticed* that the client disconnected. That is the network effect of aborting. It is also the limit of it.

> [!IMPORTANT] Abort cancels the wait, not the server's work
> Aborting closes the connection from the client's side. A server that has already received a `POST /orders` may still create the order; it simply has nobody to send the answer to. Never use abort as an "undo". For state-changing requests, design the server to be idempotent (for example with an idempotency key) and re-read the state after a cancelled write.

### Handling the rejection

An aborted request is usually not an error from the user's point of view: you cancelled it on purpose. So the standard pattern separates the two:

```js title="load-report.js"
async function loadReport(id, signal) {
  try {
    const res = await fetch(`/api/reports/${id}`, { signal });
    if (!res.ok) throw new Error(`HTTP ${res.status}`);
    return await res.json(); // can also reject with AbortError
  } catch (err) {
    if (err.name === 'AbortError') return null; // cancelled on purpose: stay quiet
    throw err; // real failure: let the caller show an error
  }
}
```

This is a fragment for a page with a `/api/reports` endpoint. Two details matter. First, the `await res.json()` sits *inside* the `try`, because an abort while the body is downloading rejects there, not at `fetch`. Second, the check is by `name`, not `instanceof DOMException`, because a custom reason passed to `abort(reason)` will not be a `DOMException`; if you pass custom reasons, check for them explicitly (`signal.aborted` is the most general test: "did this fail because we cancelled?").

### One controller per request

A spent controller cannot be reused. If you create one controller when a component mounts and pass its signal to every request, then after the first `abort()` every future `fetch` with that signal rejects instantly without being sent. The fix is to create a fresh controller for each request (or each "generation" of requests that should die together), and to keep a reference to the current one so the next request can abort it. That pattern is taught in full in [[b3-race-conditions-fetch]].

In React, the controller belongs inside the effect, and the cleanup function aborts it. That ties the request's life to the effect's life, as [[b4-effect-cleanup]] explains:

```jsx
function Report({ id }) {
  const [data, setData] = useState(null);
  useEffect(() => {
    const controller = new AbortController();
    fetch(`/api/reports/${id}`, { signal: controller.signal })
      .then((r) => r.json())
      .then(setData)
      .catch((e) => { if (e.name !== 'AbortError') console.error(e); });
    return () => controller.abort(); // id changed or component unmounted
  }, [id]);
  return <pre>{JSON.stringify(data)}</pre>;
}
```

In development, React's Strict Mode mounts, unmounts and remounts every component once, so you will see the first request appear as "cancelled" in the DevTools Network panel. That is the cleanup working, not a bug.

## Timeouts via AbortController {#b3-abort-timeout}

A **timeout** is a deadline after which you stop waiting for an operation. `fetch` has no `timeout` option of its own; a request can wait as long as the browser's internal limits allow (often minutes). AbortController supplies the missing piece: a signal that aborts after a delay.

### The modern way: `AbortSignal.timeout(ms)`

```js
const res = await fetch('/api/slow', { signal: AbortSignal.timeout(5000) });
```

`AbortSignal.timeout(ms)` (Chrome 103, Firefox 100, Safari 16, Node 17.3) returns a signal that aborts itself after `ms` milliseconds. Its reason is a `DOMException` named **`TimeoutError`**, not `AbortError`, so your error handling can tell "we gave up waiting" apart from "the user cancelled". That difference matters for the UI: a timeout usually deserves a "the server is slow, try again" message, while a user cancel deserves nothing.

The spec also says the timer counts *active* time: it is effectively paused while the document is in the back/forward cache or the worker is suspended, so a page restored from history does not instantly time out.

### The manual way

Before `AbortSignal.timeout` existed, and when you need to cancel the timer yourself, the pattern is a controller plus `setTimeout`:

```js
async function fetchWithTimeout(url, ms) {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(new DOMException('Timed out', 'TimeoutError')), ms);
  try {
    return await fetch(url, { signal: controller.signal });
  } finally {
    clearTimeout(timer); // do not leave a timer running after success
  }
}
```

The `finally` is the important line: without it, every successful request leaves a pending timer that later aborts a controller nobody is listening to. That is harmless for correctness but wastes work and keeps closures alive.

Note what the timeout covers: here, `fetch` resolves when *headers* arrive, and the timer is cleared then, so a slow body download is not covered. If you want the deadline to include the body, read the body inside the `try` before clearing the timer, or use `AbortSignal.timeout`, which keeps running until it fires.

### Combining a timeout with user cancellation: `AbortSignal.any`

Often you want both: stop after 10 seconds *or* when the user clicks Cancel, whichever comes first. A request takes one signal, so you combine them. `AbortSignal.any([a, b])` (Chrome 116, Firefox 124, Safari 17.4, Node 20.3) returns a signal that aborts as soon as any input aborts, with that input's reason.

The program below uses a stand-in for `fetch` that honours a signal the same way the real one does, so it runs anywhere:

```js title="timeout-and-cancel.js"
function fakeFetch(url, { signal } = {}, ms = 100) {
  return new Promise((resolve, reject) => {
    signal?.throwIfAborted();
    const t = setTimeout(() => resolve({ ok: true, url }), ms);
    signal?.addEventListener('abort', () => { clearTimeout(t); reject(signal.reason); },
      { once: true });
  });
}

const user = new AbortController();
setTimeout(() => user.abort(), 20);
try { await fakeFetch('/api/a', { signal: user.signal }); }
catch (e) { console.log(e.name); }

try { await fakeFetch('/api/b', { signal: AbortSignal.timeout(30) }); }
catch (e) { console.log(e.name); }

const cancel = new AbortController();
const either = AbortSignal.any([cancel.signal, AbortSignal.timeout(1000)]);
setTimeout(() => cancel.abort(new Error('cancelled by user')), 10);
try { await fakeFetch('/api/c', { signal: either }); }
catch (e) { console.log(e.name, e.message); }
```

```output
AbortError
TimeoutError
Error cancelled by user
```

The three runs show the three reasons a request can stop: an explicit abort (`AbortError`), the deadline (`TimeoutError`), and, through `any`, whichever source fired first, carrying its own reason. `fakeFetch` is also a template for writing your own abortable function: check first, subscribe, and clear the timer on abort.

If you must support browsers older than those listed, build `any` yourself: create a controller, add an `abort` listener to each input that calls `controller.abort(input.reason)`, and remove those listeners when the work finishes.

## How it works internally

Inside the DOM Standard, each AbortSignal keeps a list of **abort algorithms**: internal steps that platform features register when they accept the signal. `fetch` registers "terminate this fetch and reject the promise with the reason"; `addEventListener` registers "remove this listener"; a stream pipe registers "cancel the source and abort the destination".

When you call `controller.abort(reason)`, the "signal abort" steps run synchronously:

```mermaid title="What controller.abort(reason) does"
flowchart TD
  A["controller.abort(reason)"] --> B{"signal already aborted?"}
  B -- yes --> Z["do nothing"]
  B -- no --> C["set signal.reason (default AbortError)"]
  C --> D["run each registered abort algorithm"]
  D --> E["fire 'abort' event on the signal"]
  E --> F["dependent signals from any() abort too"]
```

The *effects* of those algorithms are then asynchronous: a rejected promise runs its `catch` handlers as a microtask, and the network teardown happens on the browser's network thread. So `abort()` returns immediately, and your `catch` runs a moment later, after the current synchronous code finishes.

`AbortSignal.timeout` is implemented with a timer owned by the browser; `AbortSignal.any` creates a **dependent signal** that the platform aborts whenever one of its sources aborts. Browsers keep these signals alive only while something could still observe them, so you do not need to dispose of them manually.

## In real systems

- **Search-as-you-type and filters** abort the previous request whenever the input changes, so only the latest query's response can reach the screen ([[b3-race-conditions-fetch]]).
- **Route changes and component unmounts** abort everything the old screen started: one controller per screen, aborted in the cleanup.
- **Data libraries** such as TanStack Query pass a `signal` to your query function and abort it when the query becomes unused; your job is to forward it to `fetch`.
- **API clients** wrap `fetch` with a default `AbortSignal.timeout`, combined via `AbortSignal.any` with any signal the caller provides.
- **Node.js servers** accept a `signal` in `fetch`, `timers/promises`, `fs` and `child_process`, so a request handler can cancel downstream work when the client disconnects ([[b3-abort-other-apis]]).

## Trade-offs and alternatives

| Approach | Stops network work | Tells you why | Notes |
|---|---|---|---|
| AbortController + signal | Yes | Yes (`reason`) | The standard; works across APIs |
| Ignore stale results (request id / flag) | No | n/a | Simple, works with any promise; wastes bandwidth ([[b3-stale-requests]]) |
| `Promise.race` with a timer | No | Partly | The losing request keeps running; see [[b1-promise-race]] |
| XMLHttpRequest `xhr.abort()` / `timeout` | Yes | No | Legacy, one request at a time ([[b3-fetch-vs-xhr]]) |

The costs of AbortController are small but real. Cancellation is cooperative, so code that ignores the signal is not cancelled. Abort does not roll back server-side effects. And every layer between the caller and `fetch` must forward the signal; one forgotten `{ signal }` breaks the chain silently.

## Common mistakes

**Reusing a controller after abort.** The first `abort()` poisons the signal for good; every later request with it fails immediately. Create one controller per request or per generation.

**Reporting aborts as errors.** Showing "Something went wrong" because a request you cancelled rejected. Check `err.name === 'AbortError'` (or `signal.aborted`) and stay silent.

**Putting `await res.json()` outside the `try`.** An abort during body download rejects the body read. Handle it in the same `try`.

**Forgetting to forward the signal.** A helper `getJSON(url)` that calls `fetch(url)` without a signal cannot be cancelled, however many controllers its callers create. Accept `{ signal }` and pass it down.

**Assuming abort is an undo.** The server may have completed a write. Treat a cancelled mutation as "unknown outcome".

**Leaving manual timeout timers running.** Always `clearTimeout` in `finally`, or use `AbortSignal.timeout`.

## Interview perspective

**"How do you cancel a fetch?"** Create an AbortController, pass `controller.signal` in the options, call `abort()`. Then show you know the consequences: the promise rejects with `signal.reason` (an `AbortError` by default), an abort during body reading rejects the body method, and the server may still complete the work.

**"Why two objects instead of one?"** Separation of capabilities: the signal can be handed to any code to observe cancellation without granting the power to cancel.

**"Add a timeout to fetch."** `AbortSignal.timeout(ms)`; mention that it rejects with `TimeoutError`, and that combining with a user signal uses `AbortSignal.any`. Strong answers also mention the manual fallback and clearing the timer.

**Follow-up: "Why isn't `Promise.race` with a timeout enough?"** It settles your promise early, but the request keeps downloading and holding a connection.

## Practice

1. Write `fetchJSON(url, { signal, timeoutMs })` that combines the caller's signal with a timeout and rejects with a clear message for each of: HTTP error, timeout, cancellation.
2. Write `sleep(ms, { signal })` that resolves after `ms`, rejects immediately if the signal is already aborted, and removes its listener when it resolves normally.
3. Using the `fakeFetch` above, show that a reused, already-aborted controller makes every later call reject without starting its timer.

```quiz
Q: You call `controller.abort()` while `await res.json()` is downloading a large body. What happens?
- [ ] Nothing, because `fetch` already resolved
- [x] The body read rejects with the abort reason
- [ ] The `fetch` promise is re-rejected
- [ ] The response is truncated and `json()` resolves with partial data
> Once headers arrive, `fetch` has resolved, but the body is a stream still tied to the signal. Aborting errors that stream, so the pending `json()` rejects. `fetch`'s own promise has already settled and cannot change.
```

```quiz
Q: Which signal should you pass to stop a request after 8 seconds or when the user presses Cancel, whichever is first?
- [ ] `AbortSignal.timeout(8000)` alone
- [ ] `cancelController.signal` with a `setTimeout` that logs a message
- [x] `AbortSignal.any([cancelController.signal, AbortSignal.timeout(8000)])`
- [ ] Two separate `fetch` calls, one per signal
> `any` creates one signal that aborts as soon as either source aborts, carrying that source's reason, so you can tell a timeout from a cancel. A timeout alone ignores the user; two fetches send the request twice.
```

## Quick revision {#quick-revision}

- `AbortController` cancels; its `signal` (an `AbortSignal`) is passed to operations that should stop.
- `abort(reason?)` synchronously sets `aborted`, sets `reason` (default `DOMException` `AbortError`), runs abort algorithms, fires `abort` once. Further calls do nothing.
- A controller cannot be reset: one per request or per generation.
- `fetch` with an aborted signal rejects with `signal.reason`; an abort during body read rejects `json()`/`text()`; after the body is read, abort does nothing.
- Abort closes the connection but does not undo server work.
- `AbortSignal.timeout(ms)` aborts with `TimeoutError`; `AbortSignal.any([...])` aborts when any source does; `AbortSignal.abort()` is pre-aborted.
- Own abortable code: check `aborted`/`throwIfAborted()` first, then subscribe with `{ once: true }`, clean up timers.

## Key takeaways {#key-takeaways}

- Promises cannot cancel; AbortController adds a standard, shared cancel switch.
- Cancellation is cooperative: only code that watches the signal stops.
- Handle `AbortError` as an expected outcome, not a failure, and keep body reads inside the same `try`.
- Use `AbortSignal.timeout` for deadlines and `AbortSignal.any` to combine them with user cancellation.
- Never reuse a spent controller, and never treat abort as a rollback of server-side effects.
