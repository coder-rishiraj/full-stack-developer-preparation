---
summary: Web Workers let a page run JavaScript on a background thread, so heavy work no longer freezes scrolling, typing and rendering. You will learn how dedicated and shared workers are created, how data crosses between threads by copying or transferring, and how to shut workers down cleanly.
difficulty: intermediate
minutes: 55
objectives:
  - Explain why long JavaScript tasks on the main thread freeze a page and how a worker avoids that
  - Create a dedicated worker, exchange messages with it and handle its errors
  - Compare dedicated workers, shared workers and service workers and choose the right one
  - Predict what structured clone copies, what it refuses, and when to transfer an ArrayBuffer instead
  - Terminate workers correctly from either side and avoid leaking threads
---

## Introduction

A browser tab runs your JavaScript, computes layout, paints pixels and handles clicks and key
presses on one thread: the **main thread** (see [[b3-main-thread]]). Only one of those jobs can
happen at a time. If a click handler spends 800 ms hashing a file, the browser cannot paint a
frame or react to the next key press until the handler returns. The page looks frozen, even
though nothing is wrong with it.

**Web Workers** are the browser's answer. A worker is a separate JavaScript environment, running
on its own thread, that you start from a page. You hand it work by sending a message; it does
the work in parallel with the main thread and sends a message back with the result. While the
worker computes, the main thread is free to keep the interface smooth.

The price of that freedom is isolation. A worker has its own global object, its own memory and
its own event loop. It cannot touch the DOM, and it cannot read your page's variables. The only
way in or out is **message passing**. Most of this lesson is about living with that rule well:
which kinds of worker exist, what a message really costs, how to move large binary data without
copying it, and how to stop a worker you no longer need.

Workers show up wherever a web app does real computation: image and video filters, parsing large
JSON or CSV files, building search indexes, syntax highlighting in code editors, cryptography,
spreadsheet recalculation and running WebAssembly libraries.

## Before you start

- [[b3-main-thread]] and [[b3-main-thread-blocking]] — why one busy thread blocks input and
  rendering.
- [[b3-browser-event-loop]] — tasks, the task queue, and when the browser gets a chance to paint.
  Each worker has an event loop of its own built from the same parts.
- [[b1-promises]] — the message-based APIs in this lesson are easiest to use wrapped in promises.
- [[b3-same-origin]] — worker scripts are loaded under same-origin rules.

## The intuition

Picture a restaurant with one chef who also takes orders at the counter. When a customer orders
a dish that takes twenty minutes of chopping, the queue at the counter stops moving. Hiring a
second cook in the back kitchen fixes it: the counter chef writes the order on a ticket, passes it
through a hatch, and goes back to serving customers. When the dish is ready it comes back through
the same hatch.

The hatch is `postMessage`. The back cook cannot walk into the dining room (no DOM), cannot read
the counter chef's notebook (separate memory), and only sees what is written on the ticket (the
message). Where the analogy stops working: tickets are *copies*. If the counter chef changes his
notebook after passing a ticket, the back cook's ticket does not change. And for large crates of
ingredients there is a second option, **transferring** the crate, after which the counter chef no
longer has it at all.

```mermaid title="Main thread and worker exchange messages; neither shares the other's memory"
sequenceDiagram
  participant M as Main thread
  participant W as Worker thread
  M->>W: postMessage(job)
  Note over M: keeps handling input and painting
  W->>W: heavy computation
  W->>M: postMessage(result)
  M->>M: update the DOM with the result
```

## What a worker is and is not

A worker is created with a URL of a script. The browser starts a new thread (an implementation
detail, but true in every major engine), creates a fresh JavaScript realm in it with a global
object such as `DedicatedWorkerGlobalScope`, fetches the script and runs it. Inside, the global
is called `self`. It has many familiar APIs — `fetch`, `setTimeout`, `console`, `crypto`,
`IndexedDB`, `WebSocket`, `OffscreenCanvas` — and lacks the ones tied to a document: `window`,
`document`, `alert`, `localStorage`. The full list and the reasons are in
[[b3-worker-limitations]].

There are three kinds of worker you will meet:

| Kind | Created with | Who can talk to it | Typical use |
|---|---|---|---|
| Dedicated worker | `new Worker(url)` | Only the page (or worker) that created it | Offloading computation |
| Shared worker | `new SharedWorker(url)` | Every same-origin page that opens the same script and name | One connection or cache shared by tabs |
| Service worker | `navigator.serviceWorker.register(url)` | The browser, on behalf of pages in its scope | Intercepting network requests, offline, push |

A service worker is not "a worker for heavy computation with a different name". It has its own
lifecycle (install, activate, terminated when idle), sits between pages and the network, and can
be stopped by the browser at any moment. It is taught in [[b3-service-workers]]. This lesson
covers the first two.

## Dedicated Workers {#b3-dedicated-workers}

A **dedicated worker** is a background thread owned by exactly one creator, usually a page. It is
the default and by far the most common kind of worker. You use it whenever a piece of work would
otherwise keep the main thread busy for long enough to drop frames or delay input — as a rough
guide, anything over about 50 ms, which is where browsers start calling a task a long task
([[b3-long-tasks-browser]]).

### Creating one

The page creates the worker with the `Worker` constructor and talks to it through the returned
object. The worker script talks back through its global `self`.

```js title="main.js"
const worker = new Worker(new URL('./primes.worker.js', import.meta.url), {
  type: 'module',
});

worker.onmessage = (event) => {
  console.log('primes below limit:', event.data.count);
};
worker.onerror = (event) => {
  console.error('worker failed:', event.message);
};

worker.postMessage({ limit: 5_000_000 });
console.log('message sent; the page stays responsive');
```

```js title="primes.worker.js"
self.onmessage = (event) => {
  const { limit } = event.data;
  // Sieve of Eratosthenes: takes hundreds of ms for millions of numbers
  const composite = new Uint8Array(limit);
  let count = 0;
  for (let i = 2; i < limit; i++) {
    if (composite[i]) continue;
    count++;
    for (let j = i * i; j < limit; j += i) composite[j] = 1;
  }
  self.postMessage({ count });
};
```

```output
message sent; the page stays responsive
primes below limit: 348513
```

These two files need a browser page and were not run in this lesson's build; the output is what
they print there (348,513 is the number of primes below five million). Note the order: the
"message sent" line always appears first, because `postMessage` only queues the message and
returns. The answer arrives later as a task on the main thread's event loop.

A few details in that code matter:

- **`new URL('./primes.worker.js', import.meta.url)`** resolves the worker path relative to the
  current module rather than the page. Bundlers such as Vite and webpack 5 recognise this exact
  pattern and emit the worker as a separate file. A plain string such as `'/primes.worker.js'`
  also works, resolved against the page's URL.
- **`type: 'module'`** makes the worker an ES module so it can use `import`. Without it you get a
  *classic* worker. The differences are covered in [[b3-worker-modules]].
- **`onerror`** fires on the `Worker` object when the worker throws an uncaught error. The event
  carries `message`, `filename` and `lineno`. Calling `event.preventDefault()` in the handler
  stops the error being reported to the console as unhandled. Separately, `onmessageerror` fires
  when an incoming message cannot be deserialised.

### Lifetime and cost

A dedicated worker lives until it is terminated or until its owner goes away: when the page that
created it is closed or navigated, its workers are shut down too. Starting a worker is not free:
the browser creates a thread and a JavaScript realm, then fetches, parses and runs the script.
That typically costs a few milliseconds to tens of milliseconds and some megabytes of memory,
depending on the engine and script size. For that reason, create a worker once and reuse it for
many jobs instead of creating one per click. Apps with lots of independent jobs keep a small
**pool** sized around `navigator.hardwareConcurrency` (the number of logical CPU cores the browser
reports).

### Matching replies to requests

`onmessage` receives every message the worker sends, so when several jobs are in flight you need
to know which reply belongs to which request. The usual fix is a small request-id protocol wrapped
in a promise, which is what libraries like Comlink do for you:

```js title="worker-client.js"
let nextId = 0;
const pending = new Map();

worker.onmessage = ({ data }) => {
  const entry = pending.get(data.id);
  if (!entry) return;
  pending.delete(data.id);
  data.error ? entry.reject(new Error(data.error)) : entry.resolve(data.result);
};

export function call(type, payload) {
  const id = nextId++;
  return new Promise((resolve, reject) => {
    pending.set(id, { resolve, reject });
    worker.postMessage({ id, type, payload });
  });
}
// usage: const count = await call('countPrimes', { limit: 1_000_000 });
```

The worker echoes the `id` back with either `result` or `error`, catching its own exceptions so
that one failed job rejects one promise instead of killing the whole worker. With that in place,
a call to the worker reads like any other `await`.

## Shared Workers {#b3-shared-workers}

A **shared worker** is a single worker instance that several browsing contexts — tabs, windows,
iframes, even other workers — of the same origin can connect to at once. Where a dedicated worker
belongs to one page, a shared worker belongs to everyone who asks for it by the same script URL
(and optional `name`). The browser starts it on the first connection and keeps it alive while at
least one connected context is open.

Why want that? Suppose a chat app is open in five tabs. With dedicated workers or plain page
code, each tab opens its own WebSocket to the server: five connections, five copies of the
unread-message cache, and five tabs fighting over who shows a notification. A shared worker can
hold one connection and one cache, and fan updates out to every tab.

Because there are many callers, a shared worker does not have one `onmessage`. Each connection
gets its own **`MessagePort`**, delivered through a `connect` event:

```js title="counter.shared.js"
const ports = new Set();
let clicks = 0;

self.onconnect = (event) => {
  const port = event.ports[0];
  ports.add(port);
  port.onmessage = ({ data }) => {
    if (data === 'click') clicks++;
    if (data === 'bye') { ports.delete(port); return; }
    for (const p of ports) p.postMessage({ clicks });
  };
  port.postMessage({ clicks }); // tell the new tab the current state
};
```

```js title="page.js"
const shared = new SharedWorker('/counter.shared.js', { name: 'counter' });
shared.port.onmessage = ({ data }) => {
  document.querySelector('#count').textContent = data.clicks;
};
document.querySelector('#btn').onclick = () => shared.port.postMessage('click');
addEventListener('pagehide', () => shared.port.postMessage('bye'));
```

Open the page in two tabs and click in one: both tabs show the same count, because both are
talking to one worker holding one `clicks` variable. (Browser-only; not run here.) Setting
`port.onmessage` implicitly starts the port; if you use `addEventListener('message', …)` instead
you must call `port.start()`.

Things to know before choosing one:

- **Support.** Shared workers are available in Chrome and Edge on desktop, Firefox and Safari
  (Safari re-added them in version 16). Chrome for Android does not support them, so a mobile
  web app cannot rely on them. Check `typeof SharedWorker !== 'undefined'` and fall back.
- **No disconnect event.** The worker is not told when a tab closes. Tabs should send a goodbye
  message on `pagehide`, as above, and the worker should tolerate ports that silently go dead.
- **Debugging** happens in a separate inspector (`chrome://inspect/#workers` in Chrome), and
  `console.log` from the worker does not appear in the page's console.
- **Alternatives.** If tabs only need to *notify* each other, a `BroadcastChannel` is simpler. If
  the shared state must persist, IndexedDB ([[b3-indexeddb]]) is shared across tabs anyway. If
  you need network interception, use a service worker. A shared worker is the right tool when the
  tabs genuinely need one live, in-memory thing, such as one socket or one database connection.

## postMessage & Message Passing {#b3-worker-postmessage}

**Message passing** is the only way a page and a worker communicate: one side calls
`postMessage(value)`, and the other side receives a `message` event whose `data` property holds a
copy of `value`. There is no shared variable to read and no function to call directly. This is
the same mechanism used between windows and iframes and by `MessageChannel`, so learning it once
pays off in several places.

### What happens to the value

The browser serialises the value with the **structured clone algorithm**, queues it, and
deserialises it on the receiving thread into brand-new objects. Structured clone is richer than
JSON: it keeps `Date`, `Map`, `Set`, `RegExp`, `ArrayBuffer` and typed arrays, `Blob`, `File`,
`ImageData`, `BigInt`, `undefined`, and even circular references. It refuses functions, DOM
nodes and some host objects, throwing a `DataCloneError`. Class instances arrive as plain objects:
own data properties survive, but the prototype and its methods do not.

The same algorithm is exposed as `structuredClone()`, which lets us see exactly what a message
would look like on the other side:

```js title="clone-rules.js"
const original = { name: 'report', when: new Date(0), tags: new Set(['a', 'b']),
  nested: { n: 1 } };
original.self = original;
const copy = structuredClone(original);
console.log(copy === original, copy.self === copy);
console.log(copy.when instanceof Date, copy.tags.has('b'));
copy.nested.n = 99;
console.log(original.nested.n);
try { structuredClone({ fn: () => 1 }); } catch (e) { console.log(e.name); }
class Point { constructor(x) { this.x = x; } norm() { return this.x; } }
const p = structuredClone(new Point(3));
console.log(p instanceof Point, p.x, typeof p.norm);
```

```output
false true
true true
1
DataCloneError
false 3 undefined
```

Read the lines in order. The copy is a different object, but its circular `self` reference was
rebuilt to point at the copy. The `Date` and `Set` came through as real `Date` and `Set`. Changing
the copy did not change the original: they share nothing. The function was rejected. The `Point`
lost its class, so on the worker side you would rebuild it (`new Point(data.x)`) if you need its
methods.

### Ordering and timing

Messages sent on one channel arrive **in the order they were sent**, and each one is delivered as
a separate task on the receiver's event loop. Because the value is copied *at the moment of the
call*, changing it afterwards has no effect on what is received. `MessageChannel` follows the same
rules and runs in Node as well, so we can show both properties:

```js title="message-order.js"
const { port1, port2 } = new MessageChannel();
port2.onmessage = (e) => {
  console.log('port2 got', e.data);
  if (e.data.n === 2) port2.close(), port1.close();
};
const msg = { n: 1, items: [1, 2] };
port1.postMessage(msg);
msg.items.push(3); // changed after posting
port1.postMessage({ n: 2 });
console.log('posted both');
```

```output
posted both
port2 got { n: 1, items: [ 1, 2 ] }
port2 got { n: 2 }
```

`posted both` prints first because delivery is asynchronous, and the received `items` is `[1, 2]`
because the snapshot was taken before the `push`.

### The cost of a message

Cloning walks the entire object graph on the sending thread and rebuilds it on the receiving
thread, so its cost grows with the size of the data. Sending a few kilobytes is negligible;
sending a 200 MB nested object can block the *main* thread for a noticeable time during
serialisation, which defeats the purpose of using a worker. Three habits keep messages cheap:

1. Send what the other side needs, not your whole state object.
2. Prefer flat, binary data (typed arrays) for large payloads, and **transfer** it instead of
   copying (next section).
3. Avoid posting on every animation frame or keystroke; batch or debounce.

### Designing the protocol

Since messages are untyped, give them a shape: a `type` field to dispatch on, an `id` to match
replies (shown in the dedicated-worker section), and an explicit error reply. In TypeScript a
discriminated union of message types catches mismatches at compile time. Libraries like
**Comlink** go further and make a worker look like an object with async methods, using
`postMessage` underneath.

> [!WARNING] Window messaging is different
> `window.postMessage` between a page and an iframe or popup can come from *any* origin, so the
> receiver must check `event.origin`. Worker messages can only come from the code that holds the
> `Worker` object, so no origin check is needed there.

## Transferable Objects {#b3-worker-transferables}

A **transferable object** is a value whose underlying resource can be *moved* to another thread
instead of copied. After the transfer the receiver owns it and the sender's handle becomes
unusable. The most important transferable is `ArrayBuffer`, the raw block of memory behind every
typed array; others include `MessagePort`, `ImageBitmap`, `OffscreenCanvas`, `ReadableStream`,
`WritableStream`, `TransformStream`, `AudioData` and `VideoFrame`.

You list what to transfer in the second argument of `postMessage`:

```js title="send-pixels.js"
const pixels = new Uint8ClampedArray(4000 * 3000 * 4); // ~48 MB RGBA image
worker.postMessage({ width: 4000, height: 3000, pixels }, [pixels.buffer]);
console.log(pixels.length); // 0 — this thread no longer owns the memory
```

The message object itself is still cloned (it is tiny), but the 48 MB buffer is handed over
instead of copied. Transferring is effectively constant-time: the engine moves ownership of the
memory rather than walking and duplicating 48 million bytes. Cloning the same buffer would
allocate a second 48 MB block and copy every byte.

### What "detached" means

After a transfer, the original `ArrayBuffer` is **detached**: its `byteLength` becomes 0 and every
typed array viewing it reports length 0. You can watch this with `structuredClone`, which accepts
the same transfer list:

```js title="detach.js"
const buf = new ArrayBuffer(8 * 1024 * 1024);
console.log('before:', buf.byteLength);
const moved = structuredClone(buf, { transfer: [buf] });
console.log('after:', buf.byteLength, 'moved:', moved.byteLength);
console.log('detached:', buf.detached);
try { new Uint8Array(buf)[0] = 1; console.log('wrote'); } catch (e) { console.log(e.name); }
const view = new Uint8Array(4);
const copy = structuredClone(view, { transfer: [view.buffer] });
console.log(view.length, copy.length);
```

```output
before: 8388608
after: 0 moved: 8388608
detached: true
TypeError
0 4
```

The memory moved to `moved`, the old buffer is empty, and creating a view on it throws a
`TypeError`. The `ArrayBuffer.prototype.detached` getter was added in ES2024 (Node 22 and current
browsers). The last line shows the common pattern: pass the *view* in the message and its
`.buffer` in the transfer list.

### Round trips and alternatives

A typical image pipeline transfers the buffer to the worker, processes it in place, and transfers
it back, so the same memory ping-pongs between threads with no copying. The rule is that only one
thread owns the buffer at a time, which also means there can be no data race on it.

If you need two threads to read and write the *same* memory at the same time, the tool is
`SharedArrayBuffer` with `Atomics`, not transfer. Browsers only allow `SharedArrayBuffer` on pages
that are **cross-origin isolated**, which requires the response headers
`Cross-Origin-Opener-Policy: same-origin` and `Cross-Origin-Embedder-Policy: require-corp` (or
`credentialless`). Check `self.crossOriginIsolated` at run time. It is powerful and much harder
to get right; prefer transfer unless profiling shows you need shared memory.

> [!MISTAKE] Using a buffer after sending it
> Code that transfers `data.buffer` and then reads `data[0]` gets `undefined` and a zero-length
> array, not an error at the `postMessage` call. If the sender still needs the data, either clone
> it (omit the transfer list) or keep a copy with `data.slice()` before transferring.

## Worker Termination {#b3-worker-termination}

**Worker termination** means stopping a worker's thread and releasing its memory. A running
worker holds a thread, a JavaScript heap and anything it allocated, and it keeps doing so even if
nothing is talking to it. Workers you forget to stop are a real memory leak, especially in
single-page apps where components that create workers mount and unmount many times.

There are two ways to stop a dedicated worker:

| | `worker.terminate()` | `self.close()` |
|---|---|---|
| Called from | The owner (page) | Inside the worker |
| Effect | Stops the worker immediately, even mid-loop | Discards queued tasks and stops once the current task finishes |
| Use when | Cancelling work, unmounting UI | The worker knows its job is done |

`terminate()` is abrupt. It does not wait for the current function to return, runs no `finally`
blocks and fires no event, and any message the worker was about to send is lost. That is exactly
what makes it useful as **cancellation**: JavaScript has no way to interrupt a long synchronous
loop on the same thread, but the owner can kill the thread running it.

```js title="cancellable-search.js"
let worker = null;

export function search(query) {
  worker?.terminate(); // cancel the previous search mid-computation
  worker = new Worker(new URL('./search.worker.js', import.meta.url), { type: 'module' });
  return new Promise((resolve, reject) => {
    worker.onmessage = (e) => resolve(e.data);
    worker.onerror = (e) => reject(new Error(e.message));
    worker.postMessage(query);
  });
}
```

Each new query kills the old worker. One catch: the promise of a terminated search never settles,
because no message or error will ever arrive. Real code rejects it explicitly with an
`AbortError` when it terminates. Also notice the trade-off: recreating a worker per query pays the
startup cost every time. When the work is a loop you control, a cheaper cancellation is to have
the worker check a flag between chunks, or check a `SharedArrayBuffer` value written by the page.

In a React component, create the worker in an effect and terminate it in the cleanup, so that
unmounting (and the double mount of `StrictMode` in development) does not leave threads behind:

```jsx title="useWorker.jsx"
function usePrimeWorker() {
  const ref = useRef(null);
  useEffect(() => {
    const w = new Worker(new URL('./primes.worker.js', import.meta.url), { type: 'module' });
    ref.current = w;
    return () => w.terminate();
  }, []);
  return ref;
}
```

Other ways a worker ends: a dedicated worker dies with its owning document; a shared worker ends
when its last connected context closes; and an uncaught error does **not** terminate a worker — it
reports an `error` event and keeps running its event loop, ready for the next message. Calling
`postMessage` on a terminated worker throws nothing; the message is silently dropped. That silence
is why it pays to null out the reference after terminating.

## How it works internally

When you call `new Worker(url)`, the browser checks that the URL is same-origin (or a `blob:`/
`data:` URL), applies the page's Content Security Policy `worker-src` directive (see
[[b3-csp]]), creates an agent with its own heap and event loop on a new OS thread, and fetches the
script. Messages posted before the script has loaded are queued, so you can call `postMessage`
straight after the constructor.

Each `postMessage` serialises the value on the sending thread into an engine-internal format,
moves transferred resources' ownership, and enqueues a task on the receiver's port message queue.
The receiver deserialises when it runs that task. Nothing about the main thread's rendering waits
for the worker, and the worker cannot cause a layout or paint. When results come back, the main
thread runs your `onmessage` handler as an ordinary task and only then updates the DOM, which the
browser paints in its next rendering opportunity.

## In real systems

- **Code editors** such as Monaco (VS Code's editor) run language services — parsing,
  completions, diagnostics — in workers so typing never waits on analysis.
- **Figma and photo editors** decode images and run filters off the main thread, transferring
  pixel buffers back and forth.
- **Spreadsheets and dashboards** recalculate formulas or aggregate large data sets in a worker.
- **PDF.js**, the PDF viewer in Firefox, parses documents in a worker and only renders on the
  main thread.
- **Libraries** like Comlink (RPC wrapper) and Partytown (moves third-party scripts into a worker)
  are built on the primitives in this lesson.

## Trade-offs and alternatives

Workers buy responsiveness and true parallelism across CPU cores. They cost startup time, memory
per worker, the overhead of copying messages, the loss of the DOM, and harder debugging. They do
not make work faster on their own: a 2-second computation still takes 2 seconds, it just stops
freezing the page.

Alternatives when a worker is too heavy: split the work into small chunks on the main thread and
yield between them (`setTimeout`, `scheduler.yield()` in Chromium 129+), use
`requestIdleCallback` for low-priority work, or reduce the work itself with a better algorithm or
WebAssembly. Use a worker when a single unit of work is long and cannot easily be chunked, or when
you want it running in parallel with everything else. When to reach for one in practice is
covered in [[b3-worker-use-cases]].

## Common mistakes

- **Expecting shared variables.** A global set in `main.js` is not visible in the worker. Send it
  in a message.
- **Trying to update the DOM from a worker.** Post the result to the page and update the DOM
  there.
- **Posting huge objects repeatedly.** Clone cost lands on the main thread. Transfer buffers and
  send only deltas.
- **One worker per tiny task.** Startup can exceed the work. Reuse a worker or pool.
- **Never terminating.** Long-lived single-page apps leak threads. Terminate on unmount.
- **Reading a transferred buffer.** It is detached and empty.
- **Using a service worker for computation.** It can be killed when idle and is meant for
  networking.

## Interview perspective

"What are Web Workers and when would you use them?" A strong answer names the main-thread problem
first, then says workers run JavaScript on separate threads with no DOM and communicate by
`postMessage`, and gives a concrete use like parsing a 50 MB CSV. Mention the costs (startup,
cloning) to show judgement.

"Transferable versus structured clone?" Clone copies the data and both sides keep a version;
transfer moves ownership of an `ArrayBuffer` in constant time and detaches the sender's copy.
Follow-up: "What if both threads need to write the same memory?" — `SharedArrayBuffer` and
`Atomics`, which require cross-origin isolation headers.

"Web Worker versus Service Worker?" Different purposes and lifecycles: compute versus network
proxy; owned by a page versus registered for a scope and stopped by the browser when idle.

"How do you cancel a running computation?" `worker.terminate()`, because a synchronous loop
cannot be interrupted from the same thread, or a cooperative flag checked between chunks.

## Practice

1. Move a function that sorts 2 million random numbers into a worker. Add a CSS animation to the
   page and compare how smooth it is with and without the worker.
2. Build the promise-based `call(type, payload)` client and make the worker reply with errors for
   unknown message types.
3. Send a 100 MB `Uint8Array` to a worker twice, once cloned and once transferred, and measure the
   time of each `postMessage` call with `performance.now()`.
4. Write a shared worker that holds a list of open tabs and shows the count in each tab.

```quiz
Q: A page posts `{ items }` to a worker and then pushes a new element onto `items`. What does the worker see?
- [ ] The array including the new element, because both threads share the object
- [x] The array as it was when `postMessage` was called
- [ ] An error, because the array was modified while in flight
> The value is serialised with structured clone at the moment of the call, so the worker receives
> an independent snapshot. Threads never share ordinary objects, which is why later changes are
> invisible and why no error is possible.
```

```quiz
Q: After `worker.postMessage(view, [view.buffer])`, what is `view.length` on the main thread?
- [ ] The original length, because only a copy was sent
- [x] 0, because the underlying buffer was transferred and is now detached
- [ ] It throws a `TypeError` immediately
> Transferring moves ownership of the memory to the worker. The sender's buffer is detached, so
> its byte length and every view's length become 0. Reading the length does not throw; creating a
> new view on the detached buffer does.
```

```quiz
Q: Which statement about `worker.terminate()` is true?
- [ ] It waits for the current message handler to finish
- [ ] It fires a `close` event inside the worker so cleanup code can run
- [x] It stops the worker immediately, which makes it usable for cancelling a long loop
> Termination is abrupt: no handler finishing, no `finally`, no event. That is what lets the owner
> cancel synchronous work that could not otherwise be interrupted. `self.close()` is the gentler
> option, letting the current task finish.
```

## Quick revision {#quick-revision}

- Main thread does JS, layout, paint and input; long tasks freeze the page.
- Worker = separate thread, own global (`self`), own heap and event loop, no DOM.
- Dedicated: `new Worker(url, { type: 'module' })`, one owner. Shared: `new SharedWorker(url)`,
  many same-origin tabs, one `MessagePort` per connection, no Chrome Android support.
- Service worker is a network proxy with its own lifecycle, not a compute worker.
- `postMessage` uses structured clone: keeps Date/Map/Set/typed arrays/cycles; rejects functions
  and DOM nodes (`DataCloneError`); drops prototypes. In-order, asynchronous, snapshot at call time.
- Transfer list `postMessage(msg, [buf])`: constant-time move, sender's buffer detached (length 0).
- `SharedArrayBuffer` needs COOP + COEP (cross-origin isolation).
- `terminate()` from outside is immediate; `self.close()` from inside after the current task.
  Uncaught errors fire `error` but do not stop the worker.
- Reuse or pool workers; terminate on unmount.

## Key takeaways {#key-takeaways}

- Workers keep the interface responsive by running heavy JavaScript on another thread; they do
  not make the work itself faster.
- Isolation is the design: no DOM, no shared variables, only messages.
- Every message is a copy unless you transfer it, so the size and frequency of messages decide
  whether a worker helps.
- Dedicated workers are the everyday tool; shared workers solve cross-tab sharing; service workers
  solve networking.
- Start workers once, reuse them, and terminate them when their owner goes away.
