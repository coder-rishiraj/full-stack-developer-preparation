---
summary: Every kilobyte of JavaScript costs more than a kilobyte of image, because the browser must download, parse, compile and run it on the main thread. You will learn how to measure that cost, how tree shaking removes unused code and why it often fails, and the practical techniques teams use to keep bundles small.
difficulty: intermediate
minutes: 45
objectives:
  - Explain the full cost of JavaScript beyond download time, and why compressed size understates it
  - Explain how tree shaking works and identify code patterns that defeat it
  - Use the `sideEffects` field, ES module builds and pure annotations to make libraries shakeable
  - Analyse a bundle to find the largest dependencies and choose fixes
  - Set and enforce a performance budget for JavaScript
---

## Introduction

When a web application feels slow on a mid-range phone, the cause is very often JavaScript. Not because the files take long to download — on a fast connection they may arrive quickly — but because the browser must then **parse** the code, **compile** it, and **execute** it, all on the same main thread that handles user input and rendering. While that happens, taps do nothing and the page may look ready while being frozen.

**Bundle size** is the amount of JavaScript the application ships to the browser, and it is the most reliable predictor of that cost. **Tree shaking** is the build-time technique that removes code you imported but never used. This lesson explains what bundle size really costs, how tree shaking works and why it so often silently fails, and what else you can do when shaking is not enough.

## Before you start

- [[b1-modules]] — ES module `import`/`export`, which tree shaking depends on.
- [[b1-tree-shaking]] — the language-level view; this lesson focuses on the browser cost and on practice.
- [[b3-code-splitting-browser]] — the complementary technique: splitting changes *when* code loads, this lesson is about *how much* code exists.
- [[b3-core-web-vitals]] — Interaction to Next Paint (INP) and LCP are where JavaScript cost shows up.

## The real cost of JavaScript

Compare two 200 KB files arriving at a phone: a JPEG and a JavaScript bundle. The JPEG is decoded (often off the main thread) and painted. The JavaScript goes through:

1. **Download** — governed by the **compressed** (gzip or Brotli) size.
2. **Decompress** — back to the full size, often 3–5× larger for minified JS.
3. **Parse** — turn the text into a syntax tree; cost scales with the **uncompressed** size.
4. **Compile** — V8, SpiderMonkey and JavaScriptCore compile lazily: functions are fully compiled only when first called, but every byte must still be at least pre-parsed.
5. **Execute** — run top-level module code, register components, build initial state; this blocks the main thread.

The last three steps are CPU-bound, so they depend on the device. A high-end laptop may process a bundle several times faster than a budget Android phone, so a bundle that feels instant on a developer's machine can block a typical user's main thread for well over a second. That is why bundle size is a performance concern even for users on fast networks.

Two consequences follow:

- **Measure the right number.** Download time depends on compressed size; CPU cost depends on uncompressed (minified) size. Tools typically show both — "stat", "parsed" and "gzip" sizes in webpack-bundle-analyzer. A library that is "only 20 KB gzipped" may be 80 KB to parse.
- **Startup execution matters most.** Code that runs at module evaluation — top-level side effects, eager initialisation, large static data — is paid on every page load. Code in functions that are never called is cheap after parsing.

Browsers cache compiled code for scripts they have seen before (V8's code cache), which helps repeat visitors, but the first visit and every deploy that changes a file pay the full price.

## Estimating the cost

The following model makes these relationships concrete. The ratios used are rough but typical; real numbers depend on the code, the compressor and the device.

```js title="js-cost.js"
// rough model: minified size in KB, how much it shrinks, and device speed
const bundles = { 'app (minified)': 900, 'after tree shaking': 520, 'after splitting': 210 };
const COMPRESSION_RATIO = 0.3;      // Brotli output is roughly 30% of minified JS
const NETWORK_KB_PER_MS = 0.2;      // about 1.6 Mbit/s, a slow 4G connection
const PARSE_RUN_MS_PER_KB = {       // parse + compile + top-level execution
  'fast laptop': 0.4,
  'mid-range phone': 1.6,
};

for (const [label, kb] of Object.entries(bundles)) {
  const transfer = kb * COMPRESSION_RATIO;
  const download = transfer / NETWORK_KB_PER_MS;
  const parts = Object.entries(PARSE_RUN_MS_PER_KB)
    .map(([device, ms]) => `${device} ${Math.round(kb * ms)} ms`)
    .join(', ');
  console.log(`${label}: ${kb} KB, ${Math.round(transfer)} KB over the wire,`
    + ` ~${Math.round(download)} ms download; CPU: ${parts}`);
}
```

```output
app (minified): 900 KB, 270 KB over the wire, ~1350 ms download; CPU: fast laptop 360 ms, mid-range phone 1440 ms
after tree shaking: 520 KB, 156 KB over the wire, ~780 ms download; CPU: fast laptop 208 ms, mid-range phone 832 ms
after splitting: 210 KB, 63 KB over the wire, ~315 ms download; CPU: fast laptop 84 ms, mid-range phone 336 ms
```

Notice that on the phone the CPU cost is larger than the download, and that removing bytes helps both. Use real measurements for decisions — the Performance panel with CPU throttling shows actual *Evaluate Script* and *Compile* times — but the shape of the result holds: smaller bundles help most on the devices that need it most.

## Tree shaking

**Tree shaking** is dead-code elimination based on the module graph. The name comes from imagining the code as a tree of dependencies and shaking it so the dead leaves — exports nobody imports — fall off.

```js title="math.js"
export function add(a, b) { return a + b; }
export function multiply(a, b) { return a * b; }
export function fibonacci(n) { return n < 2 ? n : fibonacci(n - 1) + fibonacci(n - 2); }
```

```js title="main.js"
import { add } from './math.js';
console.log(add(2, 3));
```

A bundler building `main.js` for production includes `add` and drops `multiply` and `fibonacci`, because nothing imports them.

### Why it needs ES modules

Tree shaking works because ES module `import` and `export` are **static**: they appear only at the top level, with literal names, and cannot change at run time. The bundler can therefore read the whole module graph without running anything and know exactly which exports are used.

CommonJS (`require` and `module.exports`) is dynamic:

```js title="math.cjs"
module.exports = {};
for (const name of ['add', 'multiply']) {
  module.exports[name] = name === 'add' ? (a, b) => a + b : (a, b) => a * b;
}
```

Which exports exist is only known by running the code, and `require` can be called conditionally with a computed path. Bundlers therefore treat CommonJS modules mostly as all-or-nothing. (webpack 5 and some Rollup plugins can shake simple CommonJS patterns, but far less reliably.) **A library that ships only CommonJS is usually included whole.**

### How bundlers do it

Rollup (used by Vite for production builds), webpack and esbuild implement shaking in two cooperating steps:

1. **Mark used exports.** Starting from the entry, follow imports and record which exports of each module are referenced.
2. **Remove unused code.** Drop unused exports and any code that only they reach. In webpack, step 1 marks unused exports and the minifier (Terser) actually deletes them; Rollup removes them itself.

The hard part is the word "only". A bundler may remove a statement only if it can prove that removing it changes nothing — that it has **no side effects**.

### Side effects: why shaking fails

A **side effect** is anything a module does at evaluation time besides defining exports: modifying a global, registering a polyfill, adding a CSS file, writing to `window`, calling a function whose effects the bundler cannot see.

```js title="analytics.js"
export function track(event) { /* ... */ }
window.__analyticsLoaded = true; // side effect at import time
```

Even if nobody uses `track`, the bundler must keep the module, because importing it changes `window`. A subtler case is a top-level function call:

```js
export const theme = createTheme({ primary: 'blue' });
```

If `theme` is unused, can the call be dropped? Only if `createTheme` is known to be pure. Bundlers usually cannot prove that across modules, so they keep it — and with it, `createTheme` and everything it uses.

Two annotations let library authors tell the bundler what it cannot prove:

**`/*#__PURE__*/` comments** mark a single call as side-effect free, so it can be dropped if its result is unused:

```js
export const theme = /*#__PURE__*/ createTheme({ primary: 'blue' });
```

Compilers emit these automatically for things like JSX element creation and class transforms.

**The `sideEffects` field in `package.json`** declares, for a whole package, which files have side effects:

```json title="package.json"
{
  "name": "my-ui-lib",
  "type": "module",
  "sideEffects": ["*.css", "./src/polyfills.js"]
}
```

`"sideEffects": false` says no file in the package has side effects: if none of a file's exports are used, the whole file can be skipped without even analysing it. An array lists the exceptions — CSS imports must be listed, or the bundler will drop `import './button.css'` because it has no used exports. This flag is a webpack convention that Rollup/Vite and esbuild also honour. Setting it incorrectly breaks things silently, so it is the library author's responsibility.

### Barrel files

A **barrel file** re-exports many modules from one entry:

```js title="components/index.js"
export * from './Button.js';
export * from './DataGrid.js';
export * from './RichTextEditor.js';
```

`import { Button } from './components'` is convenient, but if any of the re-exported modules has side effects (or the package lacks `sideEffects: false`), the bundler must evaluate all of them, and the editor and data grid come along with the button. Barrels also slow down development servers and test runners, which must load every re-exported module. Fixes: import from the specific file, configure `sideEffects`, or use framework tooling that rewrites barrel imports (Next.js's `optimizePackageImports`).

### Things shaking cannot remove

- **Code used at run time through dynamic access**: `utils[name]()` uses every export the object might hold.
- **Unused methods on a class or object**: shaking works on module exports, not on properties. If you import a class, all its methods come along.
- **Dynamic `import()` with a variable path**: the bundler must include every file that could match.
- **Code you actually call**, however rarely. Shaking removes dead code; it cannot make live code smaller — that is what code splitting is for.

## Finding what is in your bundle

You cannot shrink what you have not measured. Common tools:

- **Bundle visualisers** — `rollup-plugin-visualizer` (Vite), `webpack-bundle-analyzer`, `source-map-explorer` (works with any bundler's source maps) — draw a treemap of every module by size.
- **Package cost checkers** — Bundlephobia and `pkg-size.dev` show a package's minified and compressed size and whether it is tree-shakeable, before you install it.
- **DevTools Coverage** — shows, per file, how many bytes were executed during a session; large unused percentages point at splitting opportunities.
- **Lighthouse** — "Reduce unused JavaScript" and "Avoid enormous network payloads".

A typical first analysis finds a few dependencies that make up most of the bundle: a date library with all locales, a full utility library, an icon set imported whole, a charting or editor library on every page, and polyfills for features every supported browser already has.

## Fixes, from cheapest to most involved

**Import narrowly and choose ESM builds.** `import debounce from 'lodash/debounce'` or `import { debounce } from 'lodash-es'` instead of `import _ from 'lodash'` (the CommonJS `lodash` package is pulled in whole, around 70 KB minified). The same applies to icon sets: import individual icons.

**Replace heavy dependencies.** Moment.js with all locales is large and not tree-shakeable; `date-fns` (shakeable functions) or the built-in `Intl.DateTimeFormat` and `Intl.RelativeTimeFormat` often replace it. Many utility functions are now one-liners in modern JavaScript (`structuredClone`, `Array.prototype.at`, `Object.groupBy`).

**Stop shipping unneeded polyfills and transforms.** Set the build target to the browsers you support (`build.target` in Vite, a `browserslist` file for Babel). Transpiling modern syntax to ES5 and adding core-js polyfills for everything can add tens of kilobytes that modern browsers do not need.

**Split what is not needed at startup** with dynamic imports ([[b3-code-splitting-browser]]).

**Move work to the server.** Server rendering, React Server Components ([[b4-rsc-bundle-size]]) and static generation keep some components' code out of the browser entirely.

**Check duplicates.** Two versions of the same library (for example two major versions of a dependency pulled in by different packages) both ship. `npm ls <package>` and bundle visualisers reveal them; dependency deduplication or aligned versions fix them.

## Performance budgets

A **performance budget** is a limit the team agrees on and enforces automatically — for example "initial JavaScript under 170 KB compressed" (a commonly cited target for mid-range phones on slow 4G), or "no route chunk over 100 KB". Budgets work because bundles grow one small dependency at a time; nobody notices 8 KB, but fifty such additions are a different application.

Enforce them in CI with tools such as `size-limit`, `bundlesize`, webpack's `performance.maxEntrypointSize` and `maxAssetSize` hints, or Lighthouse CI assertions. A pull request that breaks the budget fails, which forces the conversation ("is this library worth 40 KB?") before the code ships.

## How it works internally

```mermaid title="From source to shipped bundle"
flowchart LR
  A["entry module"] --> B["build module graph from static imports"]
  B --> C["mark used exports"]
  C --> D{"module or statement has side effects?"}
  D -- "no, and unused" --> E["drop"]
  D -- "yes or used" --> F["keep"]
  F --> G["split at dynamic imports into chunks"]
  G --> H["minify (rename, remove dead branches)"]
  H --> I["compress (gzip / Brotli) on server or CDN"]
```

Minification (Terser, esbuild, SWC) shortens names and removes whitespace and unreachable branches — for example `if (process.env.NODE_ENV !== 'production')` blocks once the bundler replaces the expression with a constant. Compression happens when the file is served; Brotli usually beats gzip by around 15–20% on JavaScript.

## In real systems

Large applications treat bundle size like any other regression: every pull request reports the size difference per chunk, budgets fail the build, and dependency additions are reviewed for their weight. Teams periodically run a visualiser on the production build and file tickets for the largest offenders. Libraries publish ES module builds with `"sideEffects"` set and test their own shakeability (for example by building a fixture that imports one export and checking the output size).

## Trade-offs and alternatives

- **Smaller is not free.** Replacing a well-tested library with hand-written code saves bytes but adds maintenance and bug risk. Weigh the bytes against how often the code runs and on which devices.
- **Tree shaking vs splitting.** Shaking removes code no one uses; splitting delays code some people use. You need both.
- **Bundle size vs requests.** Very fine-grained splitting increases request count and reduces compression efficiency; aim for meaningful chunks.
- **Inline vs cached.** Inlining small scripts saves a request but loses separate caching.

## Common mistakes

**Measuring only gzipped size.** Parse and execution cost follow the uncompressed size. Track both.

**Assuming tree shaking happened.** A CommonJS dependency, a missing `sideEffects` field or a barrel with side effects keeps everything. Check the visualiser output, not the import statement.

**`import * as _ from 'lodash'` or a default import of a whole library.** Prefer named imports from an ESM build or per-function paths.

**`"sideEffects": false` on a package that imports CSS.** The CSS imports are removed and styles disappear in production. List CSS files in the array.

**Transpiling for browsers you do not support.** Configure the build target and browserslist.

**Testing performance only on a fast machine.** Throttle CPU in DevTools (4× or 6× slowdown) or test on a real mid-range phone.

## Interview perspective

**"Why is 200 KB of JavaScript worse than a 200 KB image?"** JavaScript must be parsed, compiled and executed on the main thread, so it costs CPU in proportion to its uncompressed size and blocks interaction; an image is mostly decoded off the main thread and painted.

**"How does tree shaking work and why might it fail?"** Static ES module imports let the bundler see which exports are used and drop the rest, but only if it can prove the dropped code has no side effects. CommonJS, side-effectful modules, missing `sideEffects` metadata and barrels with side effects defeat it.

**"How would you reduce a 1 MB bundle?"** Measure with a visualiser; fix the biggest items first — replace or narrow heavy dependencies, remove unneeded polyfills, split routes and heavy features; then add a CI budget so it does not grow back.

**Follow-up: "What does `/*#__PURE__*/` do?"** It tells the minifier or bundler that a call has no side effects, so its result can be removed when unused.

## Practice

1. Run a bundle visualiser on a project and list the five largest modules. For each, decide whether to replace, narrow, split or keep it.
2. Create a small library with a barrel file and one module that imports a CSS file. Build an app that imports one export, then compare output with and without `"sideEffects"` set correctly.
3. Use the DevTools Coverage panel on a page and find the file with the most unused bytes.
4. Extend `js-cost.js` with a "low-end phone" at 3 ms per KB and decide what initial bundle size keeps CPU cost under 500 ms there.

```quiz
Q: Why can bundlers tree-shake ES modules much more reliably than CommonJS modules?
- [ ] ES modules are always smaller
- [x] ES module imports and exports are static, so the bundler can see what is used without running the code
- [ ] CommonJS modules cannot be minified
- [ ] Browsers execute ES modules faster
> Static `import`/`export` declarations reveal the module graph and the used exports at build time. CommonJS exports are built at run time and `require` can be called dynamically, so the bundler usually has to include the whole module.
```

```quiz
Q: A UI library sets `"sideEffects": false`, and an app's styles disappear in production. What happened?
- [ ] Minification removed the CSS rules
- [x] The library's `import './button.css'` statements were treated as removable because they export nothing
- [ ] `sideEffects` disables CSS modules
- [ ] The CSS was split into a lazy chunk
> `false` promises that every file is side-effect free, so imports used only for their effect, like CSS, are dropped. CSS files must be listed in the `sideEffects` array.
```

```quiz
Q: Which number best predicts the main-thread parse and compile cost of a bundle?
- [ ] Its gzip size
- [x] Its uncompressed (minified) size
- [ ] The number of npm dependencies
- [ ] The number of chunks
> Compression only affects transfer. The engine parses and compiles the decompressed text, so CPU cost scales with the minified size, which is often three to five times the compressed size.
```

## Quick revision {#quick-revision}

- JS cost = download (compressed size) + decompress + parse + compile + execute (uncompressed size, main thread, device-dependent).
- Mid-range phones can take several times longer than laptops; test with CPU throttling.
- Tree shaking: mark used exports from static ESM imports, drop unused code proven side-effect free.
- Defeated by: CommonJS, top-level side effects, missing `sideEffects`, barrels with side effects, dynamic property access, class methods.
- `/*#__PURE__*/` marks one call removable; `"sideEffects": false | [files]` marks whole files; list CSS.
- Measure with visualisers, Bundlephobia, Coverage, Lighthouse.
- Fixes: narrow imports, ESM builds, replace heavy libs, modern build targets, split, server-render, dedupe.
- Budgets enforced in CI keep size from creeping back.

## Key takeaways {#key-takeaways}

- JavaScript is the most expensive byte on the web because it costs main-thread CPU, not only bandwidth.
- Tree shaking is automatic only when code is ESM and provably side-effect free; verify it with a visualiser.
- Library metadata (`sideEffects`, pure annotations, ESM builds) decides how much of a dependency you ship.
- The biggest wins usually come from a handful of heavy dependencies and unnecessary polyfills.
- Shaking, splitting and budgets work together: remove dead code, delay rarely used code, and stop growth.
