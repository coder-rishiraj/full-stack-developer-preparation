---
summary: Passing `{ type: 'module' }` to the Worker constructor turns a worker script into an ES module, so it can use `import`, share code with the rest of your app and be bundled like any other module. You will learn how module workers differ from classic workers, how they load, and how bundlers build them.
difficulty: intermediate
minutes: 35
objectives:
  - Create a module worker and explain what `type: 'module'` changes
  - Compare module and classic workers on imports, strict mode, top-level await and loading rules
  - Explain why `importScripts` is unavailable in module workers and what replaces it
  - Set up module workers with Vite or webpack using `new URL(..., import.meta.url)`
  - Diagnose common loading failures such as cross-origin scripts and MIME type errors
---

## Introduction

The original [[b3-web-workers|Web Worker]] design predates JavaScript modules. A worker script was
a plain script, and to load other code it called `importScripts('a.js', 'b.js')`, which fetched
and ran those files synchronously in the worker's global scope. That meant no `import`, no way to
share ES-module code with the page, and a separate, older build setup for worker code.

**Module workers** fix that. Pass `{ type: 'module' }` when creating the worker and the browser
loads its script as an **ES module**: it can `import` and `export`, runs in strict mode, can use
top-level `await`, and is treated by bundlers like the rest of your codebase. Module workers are
supported in Chrome and Edge 80+, Safari 15+ and Firefox 114+, so every current browser has them.
For new code they are the default choice.

## Before you start

- [[b3-web-workers]] — creating workers and messaging.
- [[b1-modules]] — ES module syntax: `import`, `export`, module scope, `import.meta`.
- [[b3-same-origin]] and [[b3-cors]] — how cross-origin script loading is checked.

## Classic versus module workers

```js title="main.js"
const classic = new Worker('/legacy.worker.js');                    // type: 'classic'
const modular = new Worker('/math.worker.js', { type: 'module' });
```

```js title="math.worker.js"
import { mean, median } from './stats.js';
const config = await fetch('/config.json').then((r) => r.json()); // top-level await

self.onmessage = ({ data }) => {
  self.postMessage({ mean: mean(data), median: median(data), precision: config.precision });
};
```

```js title="stats.js"
export const mean = (xs) => xs.reduce((a, b) => a + b, 0) / xs.length;
export const median = (xs) => [...xs].sort((a, b) => a - b)[Math.floor(xs.length / 2)];
```

`stats.js` is an ordinary module that the page can import too, so the same tested functions run
on both threads. (The worker files are browser-only and were not run here.)

| | Classic worker | Module worker |
|---|---|---|
| Created with | `new Worker(url)` | `new Worker(url, { type: 'module' })` |
| Loading other code | `importScripts(...)`, synchronous | Static `import` and dynamic `import()` |
| `importScripts` | Available | Throws a `TypeError` |
| Strict mode | Only if the script says `'use strict'` | Always |
| Top-level `this` | The global scope (`self`) | `undefined` |
| Top-level `await` | Not allowed | Allowed |
| Top-level variables | Become globals visible to imported scripts | Scoped to the module |
| Cross-origin script | Not allowed | Not allowed (no CORS exception for the worker's own script); imported modules may be cross-origin with CORS |
| `import.meta.url` | Not available | The module's URL |

Two rows explain most migration surprises. First, `importScripts` throws in a module worker, so
legacy libraries that rely on it must be converted or loaded with `import`. Second, module scope
means a variable declared at the top of one file is not a global, so old code that set
`var helper = …` in one script and read it in another stops working; export and import it instead.

### Top-level await and the first message

Messages posted before a worker has finished starting up are queued, not lost, so the page may
call `postMessage` straight after the constructor. Exactly when queued messages are delivered
relative to a pending top-level `await` has differed between browser versions, so do not depend
on it: register `self.onmessage` at the top of the module, before any `await`, and if a handler
needs data loaded at start-up, have it `await` a promise for that data instead of assuming it is
ready.

## How a module worker loads

The browser fetches the worker's script, then parses it and follows its `import` statements,
fetching each dependency (in parallel where possible) and building the module graph, exactly as it
does for `<script type="module">` on a page. Each module is evaluated once per worker; two workers
importing `stats.js` each get their own instance, because they are separate realms.

Loading rules worth knowing:

- **Same-origin entry point.** The URL passed to `new Worker` must be same-origin with the page
  (or a `blob:`/`data:` URL). A CDN-hosted worker script fails with a `SecurityError`. The usual
  workaround is a tiny same-origin file, or a `Blob` URL, containing
  `import 'https://cdn.example/worker.js'` — that import *is* allowed if the CDN sends CORS headers.
- **Correct MIME type.** Module scripts must be served with a JavaScript MIME type such as
  `text/javascript`. A server that returns `text/plain` or an HTML 404 page causes a load
  failure reported through the worker's `error` event.
- **Content Security Policy.** The `worker-src` directive (falling back to `child-src` and then
  `script-src`) controls where worker scripts may come from; imported modules are checked against
  `script-src`. See [[b3-csp]].
- **Errors.** A syntax error or failed import in the module graph fires `error` on the `Worker`
  object, and the worker never starts handling messages.

## Module workers with bundlers

In development the browser can load module workers directly. In production a bundler needs to see
the worker file, give it a hashed file name and bundle its imports. Vite and webpack 5 both
recognise this exact pattern:

```js title="main.js"
const worker = new Worker(new URL('./math.worker.js', import.meta.url), {
  type: 'module',
});
```

`new URL('./math.worker.js', import.meta.url)` resolves the path relative to the current file, so
it keeps working when the page lives at a different URL. The bundler rewrites it to the emitted
file's URL. Write it inline as shown; if the URL is computed in a variable elsewhere, the bundler
cannot detect the worker. Vite also offers `import MathWorker from './math.worker.js?worker'`,
which returns a constructor, and Vite's `worker.format` option chooses whether the emitted worker
is `es` (default) or `iife`.

In TypeScript, add `"lib": ["WebWorker"]` in a separate `tsconfig` for worker files so that `self`
is typed as `DedicatedWorkerGlobalScope` instead of `Window`; mixing the `DOM` and `WebWorker`
libraries in one project produces conflicting global types.

## Dynamic import inside a worker

Module workers can load code lazily with `import()`, which is useful when a worker supports many
tools but each session uses only one:

```js title="tools.worker.js"
self.onmessage = async ({ data }) => {
  const tool = await import(`./tools/${data.tool}.js`); // e.g. ./tools/resize.js
  self.postMessage(await tool.run(data.input));
};
```

The first request for a tool pays its download; later ones reuse the cached module. Bundlers can
split these into separate chunks if the template-literal pattern points at a known directory.

> [!NOTE] Shared workers too
> `new SharedWorker(url, { type: 'module' })` works the same way, and service workers accept
> `navigator.serviceWorker.register(url, { type: 'module' })` in Chromium and Safari; check current
> Firefox support before relying on it. Service workers do not allow dynamic `import()` at all.

## Common mistakes

- **Calling `importScripts` in a module worker.** It throws. Use `import`.
- **Relying on cross-file globals** from classic scripts. Module scope hides them; export them.
- **Loading the worker from a CDN.** The entry must be same-origin; use a same-origin shim.
- **Building the worker URL in a variable** so the bundler never emits the file, then getting a
  404 in production.
- **Importing a UI library into the worker** that touches `window` on load; see
  [[b3-worker-limitations]].
- **Wrong MIME type** from a misconfigured server, which fails silently unless you listen for
  `error`.

## Interview perspective

"What does `type: 'module'` do for a worker?" Lets it use ES module `import`, strict mode and
top-level `await`, removes `importScripts`, and lets bundlers treat the worker as part of the
module graph so code can be shared with the page. A good follow-up answer explains the
`new URL('./x.js', import.meta.url)` pattern and why it must be written literally for bundlers.

```quiz
Q: What happens if a module worker calls `importScripts('lib.js')`?
- [ ] It loads `lib.js` as a module
- [x] It throws a `TypeError`; module workers load code with `import`
- [ ] It works, but only for same-origin files
> `importScripts` belongs to classic workers, where it runs scripts synchronously in the global
> scope. Module workers use the ES module graph instead, and calling `importScripts` throws.
```

```quiz
Q: Why does `new Worker(new URL('./w.js', import.meta.url), { type: 'module' })` matter for Vite and webpack?
- [x] Bundlers detect this literal pattern, emit the worker as its own bundled file and rewrite the URL
- [ ] It makes the worker share memory with the page
- [ ] It allows loading the worker from any origin
> The pattern resolves the path relative to the current module, and bundlers statically recognise
> it to build and hash the worker. It does not change memory sharing or the same-origin rule for
> the worker's entry script.
```

## Quick revision {#quick-revision}

- `new Worker(url, { type: 'module' })` → ES module worker; supported in all current browsers
  (Chrome 80, Safari 15, Firefox 114).
- Gains: `import`/`export`, dynamic `import()`, top-level `await`, strict mode, module scope,
  shared code with the page.
- Loses: `importScripts` (throws).
- Entry script must be same-origin; imported modules may be cross-origin with CORS.
- Serve with a JavaScript MIME type; CSP `worker-src` applies.
- Bundlers: write `new URL('./x.worker.js', import.meta.url)` inline; Vite also has `?worker`.
- TypeScript: separate config with `lib: ["WebWorker"]`.

## Key takeaways {#key-takeaways}

- Module workers bring workers into the modern module system; prefer them for new code.
- The worker's code becomes ordinary modules you can test and share with the page.
- Classic-worker habits — `importScripts`, globals across files — break and need converting.
- Loading follows module rules: same-origin entry, correct MIME type, CSP and CORS for imports.
- The `new URL(..., import.meta.url)` pattern is what lets bundlers build workers correctly.
