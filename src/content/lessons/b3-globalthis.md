---
summary: globalThis is the standard, environment-independent name for JavaScript's global object, added in ES2020. You will learn why it was needed, what it points to in a page, a worker and Node, how it relates to window and modules, and when using it is — and is not — a good idea.
difficulty: beginner
minutes: 25
objectives:
  - Explain what the global object is and why each environment used to name it differently
  - Predict what globalThis refers to in a page, an iframe, a worker and Node.js
  - Write environment-safe feature detection with typeof and globalThis
  - Use globalThis deliberately for shared singletons, and explain why it is not a sandbox or a substitute for modules
---

## Introduction

Every JavaScript environment has one **global object**: the object whose properties are available everywhere as bare identifiers. In a browser page, `setTimeout`, `document` and `fetch` are properties of it. The trouble was that every environment gave it a different *name*. A page called it `window`. A web worker has no `window` and calls it `self`. Node.js called it `global`. Library authors who wanted one file to work everywhere had to guess which name existed.

ES2020 fixed this with **`globalThis`**: one identifier that refers to the global object in every environment. In a browser page, `globalThis === window` is `true`; in a worker, `globalThis === self`; in Node, `globalThis === global`.

That sounds small, and it is, but it matters a great deal for code that runs in more than one place — libraries, server-side rendered components, tests running in Node, and shared code between a page and its service worker.

## Before you start

- **The window object** — and how classic-script globals become its properties. See [[b3-window-object]].
- **Scope and global variables** — the global execution context. See [[b1-global-scope-vars]] and [[b1-global-execution-context]].
- **Modules** — that a module's top-level variables are not global. See [[b1-modules]].

## The intuition

Imagine a company whose offices each have a shared noticeboard, but each office calls it something different: "the board", "the wall", "the corkboard". A memo that says "pin this to the board" fails in two of the three offices. `globalThis` is the company deciding that, everywhere, the noticeboard is called "the noticeboard" — while the old local names keep working too.

## Why a single name was hard

Before ES2020 there was no standard way to reach the global object that worked everywhere. Libraries used probes like this:

```js title="legacy-get-global.js"
// Each environment used to need its own name for the global object.
function legacyGetGlobal() {
  if (typeof self !== 'undefined') return self;     // browsers and workers
  if (typeof window !== 'undefined') return window; // older browsers
  if (typeof global !== 'undefined') return global; // Node.js
  throw new Error('Unable to locate the global object');
}

console.log(legacyGetGlobal() === globalThis);

// Strict-mode functions get undefined for `this`, so this old trick fails.
function strictThis() {
  'use strict';
  return this;
}
console.log(strictThis());
```

```output
true
undefined
```

The probe works, but it is a list that must be kept up to date as new environments appear. The other classic trick — calling a function and reading its `this` — gives the global object only in sloppy mode; in strict code and in modules, `this` in a plain function call is `undefined`, as the second line shows. `Function('return this')()` escaped strict mode but is a form of `eval`, so a page with a Content Security Policy (CSP) that forbids `unsafe-eval` blocks it. `globalThis` needs none of these tricks.

## What globalThis refers to

| Environment | `globalThis` is | Also known as |
|---|---|---|
| Browser page (main thread) | The page's `WindowProxy` | `window`, `self`, `frames` |
| `<iframe>` | That frame's own `WindowProxy` | the frame's `window` |
| Dedicated, shared or service worker | The `WorkerGlobalScope` | `self` |
| Node.js (12+) | The Node global object | `global` |
| Deno, Bun | Their global object | — |

Two consequences follow from the table.

**Each frame is its own realm.** An iframe has a different `globalThis`, with its own `Array`, `Object` and `Error` constructors. An array created inside the iframe fails `instanceof Array` in the parent, because it is checked against the parent's `Array`. Use `Array.isArray` and similar realm-independent checks for values that may cross frames.

**In a page, `globalThis` is the `WindowProxy`, not the inner `Window`.** For everyday code that difference is invisible: it means `globalThis` keeps referring to "the current global of this tab", just like `window` does.

## globalThis, modules and declarations

`globalThis` is the global object even inside an ES module. That is worth stressing, because inside a module the top-level `this` is `undefined` and top-level declarations are module-scoped:

| At the top level of… | `this` | `var x = 1` creates `globalThis.x`? |
|---|---|---|
| Classic browser script | `window` | Yes |
| ES module (browser or Node) | `undefined` | No |
| Node CommonJS file | `module.exports` | No (module-wrapped) |
| Anywhere | — | `globalThis.x = 1` always does |

So `globalThis` is the only expression that reaches the global object everywhere, including modules. Assigning to it is an explicit, searchable way to create a global; relying on `var` to do it works only in classic scripts.

Reading also differs between a bare identifier and a property:

```js title="global-lookups.js"
const g = globalThis;
console.log(g === globalThis.globalThis);
console.log(typeof g.setTimeout, typeof g.queueMicrotask);

// Properties of the global object are readable as bare identifiers.
g.appConfig = { debug: true };
console.log(appConfig.debug);

const { writable, enumerable, configurable } =
  Object.getOwnPropertyDescriptor(g, 'globalThis');
console.log({ writable, enumerable, configurable });

// Bare lookups of missing globals throw; property lookups do not.
console.log(typeof notDefinedAnywhere);
console.log(g.notDefinedAnywhere);
try {
  notDefinedAnywhere;
} catch (err) {
  console.log(err.name + ': ' + err.message);
}
```

```output
true
function function
true
{ writable: true, enumerable: false, configurable: true }
undefined
undefined
ReferenceError: notDefinedAnywhere is not defined
```

Walk through it. `globalThis` has a property named `globalThis` that points to itself, like `window.window`. Setting `g.appConfig` makes `appConfig` resolvable as a bare name, because bare-name lookup ends at the global object. The descriptor shows `globalThis` is **writable and configurable**: code can overwrite or delete it, so it is a convention, not a protected reference. Finally, a missing global read with `typeof` or as a property gives `undefined`, but a bare read throws `ReferenceError` — the reason feature detection uses those two forms.

## Environment detection done right

`globalThis` existing everywhere does not tell you *which* environment you are in, and it does not mean every global exists. Detect capabilities, not environments:

```js title="safe-detection.js"
// Feature detection that is safe in any environment.
const hasWindow = typeof window !== 'undefined';
const hasDocument = typeof document !== 'undefined';
const isWorker =
  typeof WorkerGlobalScope !== 'undefined' && globalThis instanceof WorkerGlobalScope;

console.log({ hasWindow, hasDocument, isWorker });

function readViewportWidth() {
  // Guard instead of crashing during server-side rendering.
  return typeof window === 'undefined' ? null : window.innerWidth;
}
console.log(readViewportWidth());
```

```output
{ hasWindow: false, hasDocument: false, isWorker: false }
null
```

The output above is from Node, the environment server-side rendering uses; in a browser page the first line reports `hasWindow: true, hasDocument: true` and the function returns the viewport width. Note that `globalThis.window` and `typeof window` are both safe; writing `window` alone is not, because it throws in Node.

> [!WARNING] Node.js now has some browser globals
> Since version 21, Node defines `globalThis.navigator` (its `hardwareConcurrency`, `language` and `userAgent` properties arrived across the 21.x releases), and it has long had `fetch`, `URL` and `EventTarget`. Checking `typeof navigator !== 'undefined'` to mean "running in a browser" is therefore wrong on modern Node. Check for the specific feature you need, or for `document`.

## Using globalThis deliberately

Most application code should not use the global object at all: modules give every file its own scope, and imports make dependencies explicit. A few legitimate uses remain.

**Singletons that must survive duplication.** If a library ends up bundled twice (two versions in `node_modules`, or a micro-frontend loading its own copy), module-level state is duplicated. Storing the instance on `globalThis` under a registered symbol makes all copies share it:

```js title="shared-singleton.js"
// A shared singleton that survives being bundled twice.
const KEY = Symbol.for('my-app.eventBus');

function getEventBus() {
  globalThis[KEY] ??= new EventTarget();
  return globalThis[KEY];
}

const a = getEventBus();
const b = getEventBus();
console.log(a === b);
console.log(Object.getOwnPropertySymbols(globalThis).includes(KEY));
```

```output
true
true
```

`Symbol.for` returns the same symbol for the same key across every copy of the code in that realm, and a symbol key cannot collide with an ordinary global name. Hot-reloading development servers use the same trick to keep one database client alive across reloads.

**Polyfills** install missing features on the global object: `globalThis.structuredClone ??= myImplementation`.

**Typed globals in TypeScript.** To declare a global property that is readable through `globalThis`, use `var` inside `declare global`; `let` and `const` declarations there do not appear as properties of `globalThis` in the type system, mirroring the runtime rule from [[b3-window-object]]:

```ts title="globals.d.ts"
export {};

declare global {
  var __APP_VERSION__: string;
}
```

## Support and polyfilling

`globalThis` is supported in every current browser (Chrome 71, Firefox 65, Safari 12.1 and later), Node 12+, Deno and Bun. Only Internet Explorer lacks it. Polyfilling it is surprisingly hard because there is no reliable way to *find* the global object in all old environments — which was the original problem. Polyfills such as core-js combine the legacy probes shown earlier.

## Common mistakes

- **Treating `globalThis` as a sandbox or namespace.** It is the one shared object every script can read and overwrite. Put state in modules.
- **Assuming `globalThis` means "the browser".** It exists in Node, workers and Deno; detect the feature you need.
- **Reading `window` directly in code that also runs in Node or a worker.** Use `typeof window` or `globalThis.window`.
- **Expecting a module's `var` to appear on `globalThis`.** Module declarations are module-scoped; assign to `globalThis` explicitly if you really mean global.
- **Comparing objects across iframes with `instanceof`.** Each frame has its own global and constructors.

## Interview perspective

**"What is `globalThis` and why was it added?"** It is the standard reference to the global object (ES2020). Before it, code had to choose between `window`, `self` and `global`, or use tricks that break in strict mode or under CSP.

**"Is `globalThis` the same as `window`?"** In a browser page's main thread, yes — both return the same `WindowProxy`. In a worker there is no `window`, and `globalThis` equals `self`.

**Follow-up: "How would you share one instance between two bundled copies of a library?"** Store it on `globalThis` under a `Symbol.for` key, created lazily with `??=`.

```quiz
Q: Inside a dedicated web worker, what does `globalThis === self` evaluate to?
- [x] `true`
- [ ] `false`, because `globalThis` is `window`
- [ ] It throws, because workers have no global object
- [ ] `undefined`
> A worker's global object is its `WorkerGlobalScope`, which is reachable as both `self` and `globalThis`. Workers have no `window`, which is exactly why `globalThis` was useful.

Q: In an ES module, `var total = 0;` runs at the top level. What is `globalThis.total`?
- [ ] `0`, because `var` always creates a global property
- [x] `undefined`, because module top-level declarations are module-scoped
- [ ] It throws a `ReferenceError`
- [ ] `0`, but only in browsers
> Only classic scripts attach top-level `var` declarations to the global object. Modules have their own scope; to create a global from a module you must assign to `globalThis.total` explicitly.

Q: Why is `typeof navigator !== 'undefined'` no longer a reliable "am I in a browser?" check?
- [ ] Browsers removed `navigator`
- [ ] `typeof` cannot be used on globals
- [x] Node.js 21+ defines a global `navigator`
- [ ] Workers do not have `navigator`
> Modern Node exposes `globalThis.navigator` with a subset of browser properties. Detect the specific capability you need — for example `typeof document !== 'undefined'` for DOM access.
```

## Practice

1. Run `console.log(globalThis === window, globalThis === self)` in a page console and in a worker started from a Blob URL. Explain both results.
2. Write `isBrowserMainThread()` without using `navigator`.
3. Create an iframe, make an array inside it, and show that `instanceof Array` fails in the parent while `Array.isArray` succeeds.

## Quick revision {#quick-revision}

- `globalThis` (ES2020) = the global object in every environment.
- Page: `=== window === self`; worker: `=== self`; Node: `=== global`.
- Old ways: `window`/`self`/`global` probes; `this` in sloppy functions (fails in strict); `Function('return this')()` (blocked by CSP).
- Works in modules, where top-level `this` is `undefined`.
- Writable and configurable — not protected, not a sandbox.
- Missing global: bare read throws `ReferenceError`; `typeof x` and `globalThis.x` give `undefined`.
- Each iframe/realm has its own `globalThis` and constructors.
- Legit uses: polyfills, `Symbol.for`-keyed singletons, typed globals via `declare global { var ... }`.
- Node 21+ has `navigator`; do not use it as a browser check.

## Key takeaways {#key-takeaways}

- `globalThis` gives one name to the global object everywhere, replacing environment-specific guesses.
- In a browser page it is `window`; in workers it is `self`; in Node it is `global`.
- Detect capabilities, not environments, and guard every direct `window` access in shared code.
- Prefer modules for state; reach for `globalThis` only for polyfills and deliberately shared singletons.
