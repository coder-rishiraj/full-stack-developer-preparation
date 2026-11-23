---
summary: The way a script is included in a page decides when it downloads, when it runs, and whether the page waits for it. You will learn the exact behaviour of classic, async, defer and module scripts and of dynamic import(), and how to choose between them for real pages.
difficulty: intermediate
minutes: 50
objectives:
  - Compare classic, async, defer and module scripts by download timing, execution timing and ordering
  - Predict the execution order of a page that mixes script types
  - Explain what changes when a script is a module: scope, strict mode, CORS, deferral and the module map
  - Use dynamic import() to split code and load it on demand, with error handling
  - Choose the right loading strategy for application code, independent third-party code and polyfills
---

## Introduction

A `<script>` tag answers three questions, and most people only think about the first:

1. **When does the browser download the file?**
2. **When does the code run?**
3. **Does the HTML parser wait for it, and does it run in order with other scripts?**

A plain `<script src="app.js">` gives the oldest possible answers: download now, run as soon as downloaded, and stop parsing the page until both are done. Those answers made sense in 1996, when scripts were small and might call `document.write`. Today they are usually the slowest choice, and the platform gives you four alternatives: the `async` attribute, the `defer` attribute, `type="module"`, and the `import()` expression.

Picking between them is not cosmetic. It decides whether users see content before your JavaScript arrives, whether your code can safely touch the DOM, and whether library A is guaranteed to exist when library B runs. This lesson explains each option precisely, then shows how to combine them.

## Before you start

- **HTML parsing and parser blocking** — why a classic script stops the parser. See [[b3-html-parsing]] and [[b3-parser-blocking]].
- **Promises and `await`** — dynamic `import()` returns a promise. See [[b1-promises]].
- **ES modules** — `import`/`export` syntax. See [[b1-modules]].
- **Page load events** — what `DOMContentLoaded` means. See [[b3-domcontentloaded]].

## The intuition

Think of the parser as a reader going through a recipe book page by page, and scripts as ingredients delivered by courier.

- A **classic script** says "stop reading; wait for the courier; cook this immediately; then keep reading."
- An **async script** says "order this now and keep reading; whenever it arrives, interrupt yourself briefly to cook it."
- A **defer script** says "order this now and keep reading; when you finish the book, cook all deferred items in the order they were listed."
- A **module script** behaves like defer by default, and also brings its own sealed kitchen: its variables do not leak into the shared one, and it can order its own sub-ingredients with `import`.
- **Dynamic `import()`** is "order this later, only if someone asks for it."

The analogy breaks in one spot: "interrupt yourself briefly" for async is not free. A big async script still blocks the main thread while it executes; it simply does not block during download.

## The classic baseline

```html title="classic.html"
<head>
  <script src="/js/app.js"></script>
</head>
```

The parser reaches the tag, fetches `app.js`, waits, executes it, then continues. Everything below is invisible until then. Scripts written this way run strictly in document order, and each can see the DOM above it but not below. Placing classic scripts at the end of `<body>` was the traditional workaround: the content parses first, then the scripts block. It works, but the download only starts when the parser reaches the bottom (unless the [[b3-preload-scanner]] found it earlier), so `defer` in `<head>` is generally better.

The table below summarises the main options; each is explained in the sections that follow.

| Script type | Download | Parser waits? | Runs when | Order kept? |
|---|---|---|---|---|
| Classic | When the parser reaches it | Yes, for download and run | Immediately after download | Yes |
| `async` | In parallel with parsing | Only while it runs | As soon as downloaded | No |
| `defer` | In parallel with parsing | No | After parsing, before `DOMContentLoaded` | Yes |
| `type="module"` | In parallel, with its imports | No | Like `defer` (or like `async` if marked) | Yes (unless `async`) |

## async Scripts {#b3-script-async}

An **async script** is an external classic script with the `async` attribute: `<script async src="analytics.js"></script>`. The browser downloads it **in parallel with parsing**, and executes it **as soon as the download finishes**, whatever the parser is doing at that moment. Execution pauses the parser for as long as the code runs, then parsing resumes.

### What async guarantees, and what it does not

Async removes the download from the critical path. A 300 ms analytics file no longer delays the page by 300 ms. But async scripts give **no ordering guarantee**, neither among themselves nor relative to the rest of the page:

- Two async scripts run in the order their downloads finish, which depends on file size, caching and the network. On one visit `a.js` runs first; on the next, `b.js` does.
- An async script can run **before** the parser has reached the bottom of the page, so the element it looks for might not exist yet. It can also run **after** `DOMContentLoaded`. The `DOMContentLoaded` event does not wait for async scripts.
- It still runs before the window `load` event, because `load` waits for all scripts.

That makes async ideal for **independent** scripts — code that depends on nothing else on the page and that nothing else depends on. Analytics, error reporting, and many advertising tags fit that description.

> [!WARNING] Async and dependencies do not mix
> `<script async src="jquery.js">` followed by `<script async src="plugin.js">` works on your fast development machine and fails for some users, because `plugin.js` sometimes runs first and finds no `jQuery`. If scripts depend on each other, use `defer` or modules.

### Rules and edge cases

- `async` only applies to scripts with a `src`. On an inline classic script it is ignored, and the script runs immediately as usual.
- On **module** scripts, `async` is allowed even inline: the module runs as soon as it and its imports are ready, instead of waiting for parsing to finish.
- If both `async` and `defer` are present on a classic script, `async` wins. Old code sometimes writes both so that very old browsers that only knew `defer` would fall back to it.
- **Scripts inserted by JavaScript are async by default.** `document.createElement('script')` produces an element whose `async` property is `true`. To make a set of injected scripts run in insertion order, set `script.async = false` on each before inserting; they still download in parallel but execute in order.

```js title="inject.js"
// Load two dependent files from code, in order, without blocking the parser.
for (const src of ['/js/lib.js', '/js/uses-lib.js']) {
  const s = document.createElement('script');
  s.src = src;
  s.async = false; // keep insertion order; download still happens in parallel
  document.head.append(s);
}
```

This snippet needs a page and real files, so it is shown without output.

## defer Scripts {#b3-script-defer}

A **defer script** is an external classic script with the `defer` attribute: `<script defer src="app.js"></script>`. The browser downloads it **in parallel with parsing**, and executes it **after the document has been fully parsed**, just before the `DOMContentLoaded` event. Multiple defer scripts run **in the order they appear in the document**, regardless of which download finished first.

### Why defer is the default choice for application code

Defer gives you the three properties application code usually needs:

1. **The page is not blocked.** The parser never waits for a defer script, so content becomes visible as soon as CSS allows.
2. **The whole DOM exists.** By the time a deferred script runs, parsing is complete, so `document.getElementById('app')` finds the element no matter where it is in the markup. No `DOMContentLoaded` wrapper is needed.
3. **Order is preserved.** `vendor.js` then `app.js` run in that order even if `app.js` downloads first.

Because downloads start when the tag is seen, putting defer scripts in `<head>` is better than at the end of `<body>`: the request begins earlier.

### The exact timing

When parsing finishes, the browser sets `document.readyState` to `"interactive"`, runs the deferred scripts in order (each waiting for its own download if needed), and then fires `DOMContentLoaded`. So:

- `DOMContentLoaded` **waits for** defer scripts. A slow deferred script delays it.
- Inside a defer script, `document.readyState` is `"interactive"`.
- A `DOMContentLoaded` listener added inside a defer script still fires, because the event has not been dispatched yet.

### Rules and edge cases

- `defer` is ignored on inline classic scripts (no `src`). They run immediately.
- `defer` has no effect on module scripts — they are already deferred.
- Deferred scripts still run on the main thread. A 2-second deferred bundle delays interactivity by 2 seconds; it only stops delaying the first render.

### Worked example: predicting the order

This program models a page whose parser needs 100 ms to read the HTML, with all four scripts discovered at time 0. It applies the rules above: async runs when downloaded; defer runs in document order once parsing is done and its own download has finished.

```js title="script-order.js"
// Simulates when each script runs. The parser needs 100 ms to read the
// whole page; every script starts downloading as soon as the parser (or the
// preload scanner) sees it, here at time 0.
const scripts = [
  { name: 'analytics.js', mode: 'async', download: 30 },
  { name: 'vendor.js', mode: 'defer', download: 120 },
  { name: 'app.js', mode: 'defer', download: 40 },
  { name: 'widget.js', mode: 'async', download: 150 },
];
const PARSE_DONE = 100;

const runs = [];
for (const s of scripts.filter((s) => s.mode === 'async')) {
  runs.push({ at: s.download, name: s.name }); // runs as soon as it arrives
}
let clock = PARSE_DONE;
for (const s of scripts.filter((s) => s.mode === 'defer')) {
  // In document order, each one waiting for parsing and for its own download.
  clock = Math.max(clock, s.download);
  runs.push({ at: clock, name: s.name });
}
runs.push({ at: clock, name: '(DOMContentLoaded)' });

runs.sort((a, b) => a.at - b.at);
for (const r of runs) console.log(String(r.at).padStart(4), 'ms', r.name);
```

```output
  30 ms analytics.js
 120 ms vendor.js
 120 ms app.js
 120 ms (DOMContentLoaded)
 150 ms widget.js
```

Three things stand out. `analytics.js` runs at 30 ms, in the middle of parsing — if it had looked for an element near the bottom of the page, it would not have found it. `app.js` was downloaded at 40 ms but waited until 120 ms, because `vendor.js` comes first in the document; that wait is the price of ordering. And `widget.js`, an async script, ran *after* `DOMContentLoaded`, which is why async code must not rely on that event having not fired yet. The simulation ignores execution time; in reality each run takes time and shifts later entries.

## type="module" Scripts {#b3-script-module}

A **module script** is a script with `type="module"`. Its code is an ECMAScript module: it can use `import` and `export`, it runs in **strict mode**, and its top-level variables belong to the module, not to the global object. For loading, a module script behaves like `defer` by default, and supports `async`.

```html title="index.html"
<script type="module" src="/js/main.js"></script>
<script type="module">
  import { greet } from '/js/greet.js';
  greet(document.querySelector('h1'));
</script>
```

### Loading behaviour

- **Deferred by default.** Both external and inline module scripts wait until parsing is complete, and run in document order together with ordinary defer scripts. `DOMContentLoaded` waits for them.
- **`async` works, even inline.** `<script type="module" async>` runs as soon as the module and its whole import graph are ready.
- **The import graph is fetched before anything runs.** The browser fetches `main.js`, parses it to find its `import` declarations, fetches those, and so on. Only when the whole graph is loaded and linked does evaluation start, depth-first. A deep chain of imports can create a "waterfall" of round trips, because each level is discovered only after the previous level is parsed. `<link rel="modulepreload">` lets you declare deep dependencies up front (see [[b3-modulepreload]]).
- **Each URL is evaluated once.** Modules are stored in a **module map** keyed by URL. Importing `/js/greet.js` from ten places, or including the same module script twice, evaluates it once.

### Semantic differences from classic scripts

| | Classic script | Module script |
|---|---|---|
| Top-level `var` / `function` | Becomes a global (`window.x`) | Local to the module |
| Strict mode | Only with `'use strict'` | Always |
| Top-level `this` | `window` | `undefined` |
| `import` / `export` | Syntax error | Allowed |
| Top-level `await` | Syntax error | Allowed |
| Cross-origin fetch | No CORS needed | Fetched in CORS mode; the server must send `Access-Control-Allow-Origin` |
| Opened from `file://` | Works | Blocked by most browsers; use a local server |

The CORS row surprises people: a module on a CDN without CORS headers fails to load, while the same file as a classic script works. Credentials (cookies) are sent for same-origin module requests by default; for cross-origin, add `crossorigin="use-credentials"` if needed.

**Top-level `await`** lets a module pause during evaluation, for example to load configuration. Modules that import it wait too, so use it carefully on the critical path.

### Bare specifiers and import maps

Browsers do not resolve bare specifiers like `import React from 'react'` by themselves; they need a URL. An **import map** provides the mapping:

```html title="importmap.html"
<script type="importmap">
  { "imports": { "lodash/": "https://cdn.jsdelivr.net/npm/lodash-es@4.17.21/" } }
</script>
<script type="module">
  import debounce from 'lodash/debounce.js';
</script>
```

Import maps are supported in all major browsers since 2023 (Safari 16.4 was the last). Most production sites still use a bundler (Vite, webpack, esbuild) that rewrites imports and combines files, but the browser's own module loader is what runs the result when the bundler outputs ES modules.

### `nomodule` for legacy fallbacks

`<script nomodule src="legacy.js">` is ignored by any browser that understands modules, and executed by older browsers that do not. It was used to ship a modern bundle to new browsers and a transpiled one to old ones. With every current browser supporting modules, it is rarely needed now.

## Dynamic import() in Browser {#b3-script-dynamic-import}

**Dynamic `import()`** is an expression, written like a function call, that loads a module at runtime and returns a **promise** for its namespace object. Unlike a static `import` declaration, it can appear anywhere — inside a function, an `if`, an event handler — and its specifier can be computed. It works in both module scripts and classic scripts.

```js title="lazy-chart.js"
document.querySelector('#show-chart').addEventListener('click', async () => {
  try {
    const { renderChart } = await import('./chart.js');
    renderChart(document.querySelector('#chart'));
  } catch (err) {
    // Network failure or a syntax error in chart.js both reject the promise.
    console.error('Chart failed to load', err);
  }
});
```

That snippet needs a page and a `chart.js` file. The program below runs anywhere modules do and shows the behaviour; a `data:` URL stands in for a real file.

```js title="dynamic-import.mjs"
// A data: URL stands in for a real file such as ./chart.js.
const source = `
  console.log('chart module evaluated');
  export default function bar(n) { return '#'.repeat(n); }
`;
const url = 'data:text/javascript,' + encodeURIComponent(source);

console.log('before import');
const first = await import(url);
const second = await import(url); // same URL: reused from the module map
console.log(first.default(5));
console.log('same module object?', first === second);
```

```output
before import
chart module evaluated
#####
same module object? true
```

The output shows the two properties that matter. The module's top-level code ran only when `import()` was awaited, not at page load — that is the point of lazy loading. And the second import returned the **same namespace object** without running the code again, because of the module map. Run in Node 22, this printed exactly the output above.

### What dynamic import is for

- **Code splitting.** Bundlers treat each `import()` as a split point and emit a separate chunk. Route-level splitting (`React.lazy(() => import('./Settings'))`), heavy editors, charting libraries and rarely used dialogs are typical candidates. The initial bundle shrinks, so the page becomes interactive sooner.
- **Conditional loading.** Load a polyfill only if a feature is missing: `if (!('IntersectionObserver' in window)) await import('./io-polyfill.js')`.
- **Loading modules from classic scripts.** A legacy classic script can still pull in an ES module.

### Costs and pitfalls

Dynamic import moves work later; it does not remove it. The user who clicks "Show chart" now waits for a network round trip. Mitigate it by prefetching on intent (on hover or when the browser is idle) or with `<link rel="modulepreload">` for chunks you know will be needed. Relative specifiers resolve against the **importing module's URL**, not the page URL. A failed import rejects the promise, for example on a flaky network or after a deployment removed an old chunk; handle the rejection with a user-visible fallback such as a retry button or a page reload. Finally, a fully computed specifier such as `import(userInput)` cannot be analysed by bundlers and is a security risk if the value is untrusted.

## In real systems

A typical modern page combines the techniques:

```html title="production-head.html"
<head>
  <meta charset="utf-8">
  <link rel="stylesheet" href="/css/app.css">
  <!-- Application: modules are deferred and ordered -->
  <script type="module" src="/assets/main-3f2a.js"></script>
  <link rel="modulepreload" href="/assets/vendor-91bc.js">
  <!-- Independent third party: async -->
  <script async src="https://example-analytics.test/tag.js"></script>
</head>
```

Frameworks generate most of this. Next.js, Vite and Remix output module scripts with preloads for the first route and dynamic imports for the rest. Tag managers inject third-party scripts dynamically, which makes them async by default.

## Trade-offs and alternatives

| Need | Choose | Why |
|---|---|---|
| App code that touches the DOM, with dependencies | `defer` or `type="module"` | Non-blocking, ordered, full DOM |
| Independent code (analytics, monitoring) | `async` | Runs early without blocking, order irrelevant |
| Code needed only after an interaction | `import()` | Not downloaded until needed |
| Must run before first paint (theme flash prevention) | Small inline classic script in `<head>` | Runs immediately; keep it tiny |
| Very large legacy script with `document.write` | Classic, but refactor | Only classic scripts support it |

Fewer, larger files reduce request overhead; more, smaller modules improve caching and allow finer lazy loading. HTTP/2 made many small files cheaper, but deep import chains still cost round trips.

## Common mistakes

> [!MISTAKE] Wrapping deferred code in DOMContentLoaded "just in case"
> It is harmless but signals a misunderstanding. A defer or module script already runs after parsing. The wrapper matters only for async or classic scripts in `<head>`.

- **Using async for dependent scripts.** Order is not guaranteed; use defer or modules.
- **Assuming `defer` speeds up execution.** It only stops blocking the parser; the code costs the same CPU time.
- **Forgetting CORS for modules from another origin.** The script silently fails to load; check the console.
- **Opening module pages from the file system.** Use a local dev server.
- **Expecting injected scripts to run in order.** Set `async = false` or chain them.

## Interview perspective

**"Explain async vs defer."** Both download in parallel. Async runs on arrival, unordered, possibly before parsing ends; defer runs after parsing, in order, before `DOMContentLoaded`. Then add modules: deferred by default, strict, scoped, CORS. A strong follow-up: "dynamically injected scripts are async by default."

**"How would you reduce JavaScript's impact on load?"** Defer or modularise everything, code-split with `import()`, preload critical chunks, move third parties to async, and measure with the Performance panel.

**"Does `DOMContentLoaded` wait for async scripts?"** No; it waits for defer and module scripts, not async ones. `load` waits for all.

## Practice

1. Change the simulation so `vendor.js` downloads in 20 ms. Predict the new output before running it.
2. Rewrite a page that uses three classic scripts in `<head>` so that it never blocks the parser and keeps their order.
3. Use `import()` to load a "heavy" module only when a checkbox is ticked, and display an error message if loading fails.

```quiz
Q: Two scripts, `<script defer src="a.js">` then `<script defer src="b.js">`. `b.js` downloads first. What runs first?
- [ ] `b.js`, because it arrived first
- [x] `a.js`, because defer scripts execute in document order after parsing
- [ ] It varies between page loads
- [ ] Both run in parallel on different threads
> Defer preserves document order and waits for parsing to finish. "Arrival order" is the rule for async scripts, which is why their order varies. Scripts on the main thread never run in parallel.
```

```quiz
Q: What is true of `<script type="module" src="main.js">` but not of a classic script?
- [ ] It blocks the parser until it downloads
- [x] Its top-level variables do not become properties of `window`
- [ ] It ignores CORS headers on cross-origin requests
- [ ] It runs every time it is included on the page
> Modules have their own top-level scope and run in strict mode. They are deferred (so they do not block), they require CORS for cross-origin URLs, and the module map evaluates each URL only once.
```

```quiz
Q: Which statement about `import('./chart.js')` is correct?
- [ ] It only works inside module scripts
- [ ] It downloads chart.js when the page loads, then evaluates it on call
- [x] It returns a promise and fetches the module only when the expression runs
- [ ] It returns the module synchronously if it is cached
> Dynamic import is lazy and always returns a promise, even for an already loaded module. It also works in classic scripts, which is what makes it useful in legacy code.
```

## Quick revision {#quick-revision}

- Classic: blocks parser for download + run; in order.
- `async`: parallel download, runs on arrival, unordered, may run before or after `DOMContentLoaded`; ignored inline.
- `defer`: parallel download, runs after parsing in document order, before `DOMContentLoaded`; ignored inline.
- Injected scripts are async by default; `script.async = false` restores order.
- `type="module"`: deferred by default, `async` allowed (even inline), strict mode, module scope, top-level `await`, CORS, evaluated once per URL, import graph fetched before running.
- Import maps resolve bare specifiers; `nomodule` targets old browsers.
- `import()`: lazy, returns a promise, works in classic scripts, enables code splitting; handle rejection.

## Key takeaways {#key-takeaways}

- Every script tag decides download time, run time and ordering; choose deliberately.
- Use `defer` or modules for application code, `async` for independent code, and `import()` for code needed later.
- `DOMContentLoaded` waits for defer and module scripts but not async ones.
- Modules change semantics as well as timing: scope, strict mode, CORS and single evaluation.
- Non-blocking loading does not make JavaScript cheap; execution still occupies the main thread.
