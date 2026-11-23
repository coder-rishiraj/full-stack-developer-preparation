---
summary: A browser does not "run JavaScript" by itself — it embeds a JavaScript engine such as V8, SpiderMonkey or JavaScriptCore inside each renderer process and connects it to the DOM, the event loop and the network. You will learn where the engine lives, what it owns and what the browser owns, how code goes from source text to optimised machine code, and why all of this shares one main thread with rendering.
difficulty: intermediate
minutes: 45
objectives:
  - Explain the split between the JavaScript engine and the browser that embeds it, and name which one provides the DOM, timers and the event loop
  - Describe where engine instances live in a multi-process browser, including isolates, realms and workers
  - Trace how a script goes from bytes on the network to interpreted bytecode and then to optimised machine code
  - Explain how JavaScript objects and DOM objects are connected through bindings and garbage-collected together
  - Diagnose why long-running JavaScript blocks rendering and input, and choose a fix
---

## Introduction

When you write `document.querySelector('button').addEventListener('click', ...)` you are using two different pieces of software at once. The language itself — functions, objects, closures, promises — is executed by a **JavaScript engine**. The `document` object, the button, the click event and the queue that eventually delivers that click are provided by the **browser**, which embeds the engine and plugs its own objects into it.

Every major browser ships its own engine: Chrome, Edge, Opera and other Chromium browsers use **V8**; Firefox uses **SpiderMonkey**; Safari uses **JavaScriptCore** (JSC). Node.js and Deno also embed V8, which is why the same `Array.prototype.map` works on a server, while `document` does not exist there.

Understanding where the engine sits in the browser answers a set of practical questions that frameworks hide from you. Why does a heavy loop freeze scrolling and clicks? Why does an array from an iframe fail an `instanceof Array` check? Why is a function fast after it has run a few thousand times and slow when it first runs? Why can a Web Worker not touch the DOM? This lesson answers each of them from the architecture outward.

## Before you start

- **The engine in general** — what parsing, compilation and the call stack are. See [[b1-js-engine]] and [[b1-call-stack]].
- **Engine versus host** — the idea that the language and the environment are separate. [[b1-engine-vs-host]] covers it from the language side; this lesson covers it from the browser side.
- **The event loop** — tasks, microtasks and the rendering step. See [[b1-event-loop]] and [[b3-browser-event-loop]].
- **Browser processes** — what a renderer process is. See [[b3-browser-processes]] and [[b3-renderer-process]].

## The intuition

Think of the engine as a skilled calculator that knows only the JavaScript language. It can create objects, call functions and run promise callbacks, but it has no idea what a web page, a mouse or a network is. The browser is the building the calculator works in. It hands the calculator jobs ("run this script", "run this click handler"), lends it extra tools (`document`, `fetch`, `setTimeout`), and decides when the calculator is allowed to work and when the building needs the same desk to paint the screen.

The analogy holds in one important way: the engine never decides on its own *when* code runs. The browser's event loop picks the next task and asks the engine to run it. Where the analogy breaks down is that the two are not physically separate: the engine runs inside the same process, and usually on the same thread, as the browser's rendering engine. That shared thread is the root of most front-end performance problems.

## Engine versus embedder: who owns what

The ECMAScript specification defines the language and deliberately leaves the outside world to a **host** (also called the **embedder**). In a browser the host is the rendering engine — **Blink** in Chromium, **Gecko** in Firefox, **WebKit** in Safari — governed by the HTML specification.

| Provided by the JavaScript engine | Provided by the browser (host) |
|---|---|
| Syntax, parsing, compilation, execution | `window`, `document`, the DOM and CSSOM |
| Built-ins: `Object`, `Array`, `Map`, `Promise`, `JSON`, `Math` | `setTimeout`, `setInterval`, `requestAnimationFrame` |
| The call stack and execution contexts | `fetch`, `XMLHttpRequest`, WebSocket |
| The microtask (job) queue mechanics | The **event loop**: task queues, rendering, input |
| Garbage collection of the JavaScript heap | Storage, workers, `postMessage`, permissions |

The last row on the right is the one people most often get wrong. The engine knows how to queue and drain promise jobs, but the **event loop itself is specified by HTML and implemented by the browser**. The browser decides which task runs next, runs it on the engine, then performs a **microtask checkpoint** (asking the engine to drain its job queue) and only then considers rendering.

You can see this ordering with a few lines. The output order is guaranteed by the specifications, not by timing:

```js title="ordering.js"
setTimeout(() => console.log('timer callback'), 0);
Promise.resolve().then(() => console.log('microtask'));

// Simulate a heavy synchronous task: nothing else can run on this thread meanwhile.
let sum = 0;
for (let i = 0; i < 50_000_000; i++) sum += i;
console.log('loop finished, sum =', sum);
```

```output
loop finished, sum = 1249999975000000
microtask
timer callback
```

The script itself is one task. While the loop runs, the timer has expired, but its callback sits in a task queue: the engine is busy and nobody can interrupt it. When the script ends, the microtask checkpoint runs the promise callback, and only then does the event loop pick the timer task. In a browser, every frame that should have been painted during that loop is also skipped.

## Where engines live in a multi-process browser

Modern browsers run each site's pages in a **renderer process** (see [[b3-browser-processes]]). The JavaScript engine is a library linked into that process, not a separate service. Inside one renderer process there may be several independent engine environments, and three terms describe them.

### Isolates and heaps

An **isolate** (V8's term; other engines have equivalents) is one complete, independent instance of the engine with its own heap and its own garbage collector. Objects in one isolate cannot reference objects in another. In Chromium, the main thread of a renderer process has one isolate for all the documents it hosts, and **every worker thread gets its own isolate**. That is the real reason a Web Worker cannot touch `document`: the DOM objects live in another isolate on another thread, and the only bridge is message passing with copies (structured clone) or transfers. See [[b3-web-workers]].

### Realms: one set of globals per window

A **realm** is the set of built-in objects and the global object that code runs against. Every window, every iframe, and every worker has its own realm, so every iframe has its own `Array`, its own `Object.prototype` and its own `window`. Two same-origin frames can run in the same isolate and reach into each other's objects, yet their built-ins are different objects.

This is why `instanceof` can fail across frames. The following runs in a page (it needs `document`); the output is what the HTML and ECMAScript specs require:

```js title="realms.js"
const frame = document.createElement('iframe');
document.body.append(frame);

// The iframe's window has its own Array constructor.
const FrameArray = frame.contentWindow.Array;
const list = new FrameArray(1, 2, 3);

console.log(list instanceof Array);      // checks this realm's Array.prototype
console.log(Array.isArray(list));        // checks the internal "is an array" flag
console.log(FrameArray === Array);
```

```output
false
true
false
```

`instanceof` walks the prototype chain looking for *this* window's `Array.prototype`, which the iframe's array does not have. `Array.isArray` checks an internal property every real array carries regardless of realm, so it is the correct test for data that might come from another frame, a `postMessage` handler or an extension.

### Agents and agent clusters

The specification groups realms into **agents** — an agent is one thread of execution with one event loop and one job queue — and agents into **agent clusters**, the set of agents that may share memory through `SharedArrayBuffer`. Same-origin windows that can script each other belong to the same agent and so share a single event loop. That is why a long task in an iframe can freeze its same-origin parent: they are taking turns on the same thread. A cross-site iframe, by contrast, usually runs in a different process under [[b3-site-isolation]], with its own engine and its own main thread.

```mermaid title="Engine environments inside one renderer process"
flowchart TB
  P["Renderer process for https://shop.example"]
  P --> M["Main thread: one isolate and heap"]
  P --> W["Worker thread: its own isolate and heap"]
  M --> R1["Realm: top window"]
  M --> R2["Realm: same-origin iframe"]
  W --> R3["Realm: worker global scope"]
  R1 <--> R2
  M <-.->|"postMessage copies"| W
```

## From source text to machine code

When the HTML parser meets `<script src="app.js">`, the network process fetches the bytes, the renderer decodes them, and the engine takes over. The details below are V8's (as of Chrome 117 and later); SpiderMonkey and JavaScriptCore follow the same overall shape with different names.

1. **Parsing.** The parser turns text into an abstract syntax tree. To save time, V8 **pre-parses** functions that have not been called yet — it checks their syntax but defers building full trees until the first call (**lazy parsing**). Scripts can also be parsed on a background thread while the main thread does other work, which is one reason `defer` and `async` scripts hurt less than blocking ones ([[b3-parser-blocking]]).
2. **Bytecode.** The **Ignition** interpreter compiles the tree into compact bytecode and starts running it immediately. Fast start-up matters more than peak speed for most code on a page, which runs once.
3. **Feedback.** While interpreting, the engine records **type feedback**: which object shapes a property access saw, which types an addition received. This is stored per call site in inline caches.
4. **Tiered compilation.** Code that runs often is promoted. V8 has a fast baseline compiler (**Sparkplug**), a mid-tier optimising compiler (**Maglev**, enabled in Chrome 117), and the top-tier optimising compiler (**TurboFan**). Each tier uses the collected feedback to produce faster machine code that assumes the types it has seen.
5. **Deoptimisation.** If an assumption breaks — a function optimised for integers suddenly receives a string — the optimised code is thrown away and execution falls back to bytecode. The result is always correct; only speed changes.

```js title="feedback.js"
function add(a, b) {
  return a + b;
}

// Warm-up: the engine sees only small integers here.
let total = 0;
for (let i = 0; i < 100_000; i++) total = add(total, 1);
console.log(total);

// Same function, new types: still correct, the engine just has to handle more shapes.
console.log(add('page-', 42));
console.log(add(0.1, 0.2));
```

```output
100000
page-42
0.30000000000000004
```

The loop makes `add` hot, so it is compiled with the assumption "both arguments are small integers". The next two calls break that assumption, which can trigger a deoptimisation. The printed values are unaffected; what you would see in the Performance panel is extra compile and deopt work. The practical lesson is to keep hot functions **monomorphic** — called with consistent types and object shapes — rather than to micro-optimise syntax. [[b1-parsing-jit]] and [[b1-v8-architecture]] go deeper into the tiers.

### Code caching

Parsing and compiling a large bundle can cost tens of milliseconds on a phone. Browsers therefore keep a **code cache**: after a script has run, the compiled bytecode is stored alongside the HTTP cache entry and reused on later visits, skipping most of the parse and compile work. Chromium's heuristics (script size, whether it ran during load, how many visits) decide what is cached. This is one reason a stable file name for an unchanged bundle is valuable: a new hash means a new cache entry and a cold compile.

## Bindings: how JavaScript reaches the DOM

A DOM node is not a JavaScript object. In Chromium it is a C++ object owned by Blink. What your script holds is a **wrapper**: a JavaScript object that points at the C++ node. When you call `element.setAttribute('class', 'open')`, the engine calls generated **binding** code, which converts the JavaScript arguments to C++ types, calls Blink's implementation, and converts the result back. The shape of each interface comes from the **Web Interface Definition Language (WebIDL)** in the specs, which is why `typeof document.body.appendChild` is `'function'` and why passing the wrong type gives a `TypeError` with a message about a parameter "not of type Node".

Two consequences matter in everyday code:

- **Crossing the boundary has a cost.** A single DOM call is cheap, but calls that read layout (`offsetHeight`, `getBoundingClientRect`) may force the rendering engine to compute style and layout synchronously. That is the mechanism behind layout thrashing, covered in [[b3-rendering-engine]].
- **Garbage collection spans both worlds.** A JavaScript closure can keep a DOM node alive, and a DOM node (through an event listener) can keep a closure alive. Chromium traces across the boundary with a unified heap (Blink's **Oilpan** collector cooperating with V8), so cycles between the two are collected correctly. A detached node is still leaked if something reachable — a global array, a cache, an un-removed listener on `window` — refers to it. See [[b1-garbage-collection]].

## The main thread: one desk, many jobs

In a renderer process the **main thread** runs JavaScript, parses HTML, computes style, performs layout and paints, and dispatches input events to your handlers ([[b3-main-thread]]). The engine cannot run JavaScript on that thread while the rendering engine is doing layout, and vice versa. A browser aims to produce a frame roughly every 16.7 ms on a 60 Hz display, so any single task that runs longer than that delays a frame, and any task over 50 ms is reported as a **long task**.

Some work does escape the main thread. Scrolling and certain CSS animations (`transform`, `opacity`) can be handled by the **compositor thread** ([[b3-compositor-thread]]), which is why a page can still scroll smoothly during a long task if no scroll listeners block it. Script parsing can happen on background threads. Garbage collection in V8 is mostly concurrent and parallel, with short pauses on the main thread. But your own JavaScript, apart from code in workers, always runs on the main thread.

```mermaid title="One iteration of the renderer's event loop"
sequenceDiagram
  participant Q as Task queues
  participant E as JS engine
  participant R as Rendering engine
  Q->>E: Run one task (script, click, timer)
  E->>E: Drain microtasks
  Q->>R: Time for a frame?
  R->>E: Run requestAnimationFrame callbacks
  R->>R: Style, layout, paint
  R->>Q: Hand the frame to the compositor
```

## Worked example: a frozen button

A product page has a "Filter" button whose click handler sorts and filters 200,000 items and then rebuilds the list. Users report that the button "does nothing for a second" and the spinner never appears.

```js title="filter-handler.js"
button.addEventListener('click', () => {
  spinner.hidden = false;                 // DOM change is recorded, not painted yet
  const result = items
    .filter((item) => item.price < 50)
    .sort((a, b) => a.name.localeCompare(b.name)); // about 900 ms on a mid-range phone
  renderList(result);
  spinner.hidden = true;                  // the frame painted after this task sees hidden
});
```

This is a fragment: `button`, `spinner`, `items` and `renderList` come from the surrounding page. Walk it through the architecture. The click is a task. The engine runs the whole handler without stopping. Setting `spinner.hidden = false` updates the DOM, but painting only happens between tasks, and by the time the task ends the spinner has been hidden again — so it never appears on screen. Meanwhile, every other click and keystroke waits in a queue.

There are three fixes, chosen by the shape of the work:

| Fix | What it changes | When it fits |
|---|---|---|
| Yield between chunks (`await scheduler.yield()` in Chromium 129+, or `await new Promise(r => setTimeout(r))`) | Splits one long task into many short ones so frames and input can interleave | Work that must touch the DOM, or is moderately heavy |
| Move the computation to a Web Worker | Runs the filter and sort on another thread with its own isolate | Pure data work; the result is posted back and rendered |
| Do less work (virtualised list, server-side filtering, memoisation) | Removes the cost entirely | Usually the best long-term answer |

Note that `await Promise.resolve()` does **not** yield to rendering: it schedules a microtask, and microtasks drain before the browser paints. Only a new task (or `scheduler.yield()`) gives the event loop a chance to render.

## In real systems

- **Performance profiling.** The Chrome DevTools Performance panel shows "Evaluate Script", "Compile Code" and "Function Call" slices on the main thread. Large "Compile" slices at load time point to bundle size; repeated long "Function Call" slices point to hot handlers. Interaction to Next Paint (INP), a Core Web Vital since March 2024, is mostly a measure of how long the main thread was busy after an input.
- **Bundle strategy.** Code splitting and lazy routes exist because parse and compile cost scales with the amount of JavaScript shipped, and that cost is paid on the main thread of the user's device.
- **Cross-frame code.** Libraries that accept data from iframes or other windows use `Array.isArray`, `Symbol.for`, or structural checks instead of `instanceof`, because of separate realms.
- **Engine differences.** The language behaves the same across engines for spec-compliant code, but performance characteristics, supported proposals and error message text differ. Test on Safari (JavaScriptCore) as well as Chromium.

## Trade-offs and alternatives

Embedding one engine per renderer process, on the same thread as rendering, keeps DOM access simple and synchronous: there are no locks on DOM nodes because only one thread ever touches them. The cost is that any heavy JavaScript competes with rendering and input. The platform's answer is not to make the DOM thread-safe but to offer escape hatches: workers for computation, the compositor for scrolling and animation, and scheduling APIs for chunking work.

JIT compilation gives excellent peak speed but costs memory and start-up time, and it is a large attack surface. Some environments disable it: Microsoft Edge offers an "enhanced security" mode that turns off JavaScript JIT compilation, and Apple's Lockdown Mode disables JavaScript JIT in Safari. Pages still work, but heavy scripts run slower.

**WebAssembly** runs on the same engine (V8 compiles it with its own tiers, Liftoff and TurboFan) and on the same thread unless placed in a worker. It gives predictable performance for computation-heavy code, but it does not make DOM work faster, because it still has to call into JavaScript to reach the DOM.

## Common mistakes

> [!MISTAKE] "`setTimeout` is part of JavaScript"
> It is part of the host. The engine has no timers; the browser (or Node) provides them and decides when the callback becomes a task. That is why timer behaviour differs between environments, for example background-tab throttling in browsers.

- **Assuming a promise lets the page breathe.** `await` on an already-resolved promise continues in a microtask, before any rendering. Yield with a task or `scheduler.yield()` instead.
- **Using `instanceof` on data from another frame.** Each frame has its own built-ins. Use `Array.isArray`, or check for the properties you need.
- **Expecting a worker to read the DOM.** A worker has its own isolate and global scope with no `document`. Send it data, get data back.
- **Optimising syntax instead of shapes.** Replacing `forEach` with `for` rarely matters; passing objects with consistent property order and types to hot functions does.
- **Blaming "the engine is slow" for layout cost.** Many long tasks are dominated by forced style and layout from DOM reads inside loops, not by JavaScript execution.

## Interview perspective

> [!INTERVIEW] "What happens between typing a script tag and the code running?"
> A strong answer names the layers: the HTML parser meets the tag; the network process fetches the file; the renderer hands the source to the engine; the engine parses (lazily), compiles to bytecode and interprets, collecting type feedback; hot code is optimised by the JIT tiers; and the whole script runs as one task on the main thread, followed by a microtask checkpoint and possibly a render.

Typical follow-ups and what they test:

- *"Is the event loop part of V8?"* — No. The engine provides the job queue mechanics; the HTML spec defines the event loop, and Blink implements it. Node uses libuv for the same role.
- *"Why can't a Web Worker access the DOM?"* — Separate thread, separate isolate and heap, and the DOM is not thread-safe. Communication is by message passing.
- *"Why might `instanceof Array` be false for an array?"* — It was created in another realm (an iframe or another window).
- *"How would you fix a 600 ms click handler?"* — Measure first, then chunk with yields, move pure computation to a worker, or reduce the work.

## Practice

1. Open any large site, record a page load in the Performance panel, and find the "Compile Code" and "Evaluate Script" slices. Which script costs the most to compile?
2. Modify `ordering.js` so that the loop is split into ten chunks with `await new Promise((r) => setTimeout(r))` between them. Predict, then check, when `timer callback` now prints.
3. Write a helper `isPlainArray(value)` that works for arrays from any realm and explain why it does.
4. Explain to a colleague, in three sentences, why showing a spinner at the start of a synchronous handler does not work.

```quiz
Q: A click handler sets `spinner.hidden = false`, runs 800 ms of synchronous work, then sets `spinner.hidden = true`. What does the user see?
- [ ] The spinner for about 800 ms
- [x] No spinner at all, and a page that ignores input for about 800 ms
- [ ] The spinner flickers briefly at the start
> Rendering happens between tasks, after the microtask checkpoint. The whole handler is one task, so by the time the browser can paint, the spinner is hidden again. The flicker answer assumes the DOM change is painted immediately, which it is not.
```

```quiz
Q: Which component decides when a `setTimeout` callback runs in a browser?
- [ ] The JavaScript engine (for example V8)
- [x] The browser's event loop, defined by the HTML specification
- [ ] The operating system's thread scheduler, directly
> Timers are a host API. The browser tracks the delay, queues a task when it expires, and its event loop picks that task when the thread is free. The engine only runs the callback when asked.
```

```quiz
Q: Why can a long task in a same-origin iframe freeze its parent page, while a cross-site iframe usually cannot?
- [ ] Same-origin iframes share cookies
- [x] Same-origin frames share one agent and main thread; cross-site iframes run in a different renderer process under site isolation
- [ ] The parent page waits for every iframe's load event
> Frames that can script each other synchronously must share an event loop. A cross-site frame is placed in another process with its own main thread, so its long tasks do not block the parent's event loop.
```

## Quick revision {#quick-revision}

- Engines: V8 (Chromium, Node), SpiderMonkey (Firefox), JavaScriptCore (Safari). The browser's rendering engine (Blink, Gecko, WebKit) is the **host**.
- Engine owns: language, built-ins, call stack, JS heap and GC, microtask job mechanics. Host owns: DOM, timers, `fetch`, storage, workers, and the **event loop**.
- Isolate = one engine instance with its own heap; one per renderer main thread, one per worker thread.
- Realm = global object plus built-ins; one per window, iframe and worker. `instanceof` fails across realms; `Array.isArray` does not.
- Same-origin frames that can script each other share one agent (one thread, one event loop).
- Pipeline (V8): parse (lazy) → Ignition bytecode → Sparkplug → Maglev → TurboFan; deoptimise when type assumptions break.
- Code cache reuses compiled bytecode across visits; changing a bundle's URL resets it.
- DOM objects are host objects reached through WebIDL bindings; GC traces across JS and DOM.
- Main thread runs JS, style, layout and paint; tasks over 50 ms are long tasks. Microtasks do not yield to rendering.

## Key takeaways {#key-takeaways}

- The JavaScript engine is a library inside each renderer process; the browser supplies the DOM, web APIs and the event loop that decides when code runs.
- Separate isolates explain why workers cannot touch the DOM; separate realms explain cross-frame `instanceof` failures.
- Code is interpreted first and optimised later based on observed types, so consistent types and shapes in hot code matter more than syntax tricks.
- JavaScript shares the main thread with rendering and input, so a long task delays every frame and every interaction until it finishes.
- To keep a page responsive, break work into separate tasks, move pure computation to workers, or do less work.
