---
summary: How a script tag is written decides whether it stops the HTML parser, when it downloads, when it runs and in what order. You will learn exactly what plain, async, defer and module scripts do, how they interact with DOMContentLoaded and stylesheets, and how to choose a loading strategy for a real page.
difficulty: intermediate
minutes: 35
objectives:
  - Explain why a plain script blocks the HTML parser and what the preload scanner does about it
  - Compare async, defer and type="module" on download timing, execution timing and order
  - Predict the execution order of a mix of scripts relative to DOMContentLoaded
  - Explain how stylesheets delay scripts and how dynamically inserted scripts behave
  - Choose a loading strategy for app code, third-party tags and legacy fallbacks
---

## Introduction

The browser builds the DOM by parsing HTML from top to bottom. When it meets a plain `<script src="app.js">`, it has a problem: the script might call `document.write`, which inserts HTML at the parser's current position, or it might read the DOM built so far. To be safe, the parser **stops**, fetches the script, runs it, and only then continues. Nothing after that tag can be parsed — and nothing can be shown — until the script has downloaded and executed.

That is why where and how you include scripts changes how fast a page appears. The attributes `async` and `defer`, and the `type="module"` script type, exist to tell the browser "this script does not need to block the parser", each with different promises about when it will run and in what order.

Interviewers ask about this because it combines several pieces of browser knowledge — parsing, networking, the event loop, `DOMContentLoaded` — and because getting it wrong causes real bugs: "`$ is not defined`" when a dependency runs after its consumer, or a slow third-party tag holding back the whole page.

## Before you start

- **The critical rendering path** — HTML → DOM, CSS → CSSOM, render tree, first paint. See [[b3-critical-rendering-path]].
- **DOM events** — `DOMContentLoaded` vs `load`. See [[b3-first-paint-timing]].
- **ES modules** — `import`/`export`. The JavaScript-side view of loading is in [[b1-script-loading]]; the reference version of this topic is [[b3-script-loading]].

## The intuition

Think of a chef (the parser) reading a recipe aloud while the kitchen staff cook. A **plain script** is a step that says "stop reading, go to the shop, buy this, use it, then continue" — the whole kitchen waits. An **async** script is "someone go to the shop; whenever you get back, interrupt me and use it" — no waiting for the trip, but the interruption comes at an unpredictable moment, and two shoppers can come back in any order. A **defer** script is "someone go to the shop; when I have finished reading the whole recipe, use the purchases in the order I listed them". A **module** script behaves like defer by default, plus it brings its own shopping list of further ingredients (its imports).

## The four behaviours

```html title="index.html"
<script src="legacy.js"></script>              <!-- blocks parsing -->
<script async src="analytics.js"></script>     <!-- runs when downloaded -->
<script defer src="app.js"></script>           <!-- runs after parsing, in order -->
<script type="module" src="main.mjs"></script> <!-- deferred by default -->
```

| | Blocks parser while downloading? | When it runs | Order between scripts | Before `DOMContentLoaded`? |
|---|---|---|---|---|
| Plain `<script src>` | Yes | Immediately after download | Document order | Yes |
| `async` | No | As soon as downloaded (pauses parser briefly to run) | Whichever finishes first | Not guaranteed |
| `defer` | No | After parsing finishes | Document order | Yes, all deferred scripts run before it |
| `type="module"` | No | After parsing finishes (like defer) | Document order | Yes |
| `type="module" async` | No | As soon as it and its imports are ready | Whichever finishes first | Not guaranteed |

A few precise details:

- `defer` only applies to scripts with a `src`. On an inline classic script it is ignored, and the script runs immediately.
- `async` works on external classic scripts and on modules, including inline modules (which then run as soon as their imports load).
- Module scripts are fetched with CORS, run in **strict mode**, have their own top-level scope (top-level `const` does not become a global), and execute only once per URL even if included twice.
- When an `async` script finishes downloading during parsing, the parser pauses while it *executes* — downloads are parallel, execution is not.

```mermaid title="Parser timeline for each attribute"
gantt
  dateFormat X
  axisFormat %L
  section plain
  parse         :a1, 0, 100
  download      :a2, 100, 250
  execute       :a3, 250, 300
  parse rest    :a4, 300, 450
  section async
  parse         :b1, 0, 200
  download      :b2, 0, 150
  execute       :b3, 200, 250
  parse rest    :b4, 250, 400
  section defer
  parse all     :c1, 0, 300
  download      :c2, 0, 150
  execute       :c3, 300, 350
```

The diagram's numbers are illustrative milliseconds. Only the plain script makes parsing wait for the network.

### The preload scanner softens the blocking

Even with a parser-blocking script, modern browsers run a **preload scanner**: a lightweight pass that reads ahead in the raw HTML while the main parser is stopped and starts downloading later scripts, stylesheets and images. So blocking scripts do not serialise *downloads* as badly as the model suggests — but they still serialise *parsing and rendering*. The scanner cannot see resources that are only referenced from JavaScript or inserted dynamically, which is one reason injected scripts load later than tags in the HTML.

## Predicting execution order

The rules above are enough to predict any mix. The program below applies them to five scripts with different download times, assuming the rest of the HTML takes 300 ms to parse and that executing a script takes no time:

```js title="script-order.js"
// Simulates when each script executes, following the HTML spec rules.
// readyAt = ms after the request starts when the download finishes.
const PARSE_DONE = 300; // parsing the rest of the HTML takes 300 ms
const scripts = [
  { name: 'analytics.js', kind: 'async', readyAt: 120 },
  { name: 'vendor.js', kind: 'defer', readyAt: 400 },
  { name: 'app.js', kind: 'defer', readyAt: 150 },
  { name: 'widget.js', kind: 'async', readyAt: 50 },
  { name: 'main.mjs', kind: 'module', readyAt: 200 },
];

const events = [];
// async scripts run as soon as each one is ready, in finish order
for (const s of scripts.filter((s) => s.kind === 'async')) {
  events.push({ at: s.readyAt, what: `run ${s.name} (async)` });
}
// defer and module scripts run after parsing, in document order,
// each waiting for its own download and for the one before it
let t = PARSE_DONE;
for (const s of scripts.filter((s) => s.kind !== 'async')) {
  t = Math.max(t, s.readyAt);
  events.push({ at: t, what: `run ${s.name} (${s.kind})` });
}
events.push({ at: t, what: 'DOMContentLoaded' });

events
  .sort((a, b) => a.at - b.at)
  .forEach((e) => console.log(String(e.at).padStart(4), 'ms', e.what));
```

```output
  50 ms run widget.js (async)
 120 ms run analytics.js (async)
 400 ms run vendor.js (defer)
 400 ms run app.js (defer)
 400 ms run main.mjs (module)
 400 ms DOMContentLoaded
```

Read the result carefully, because it shows the two most-tested facts:

- `widget.js` appears *after* `analytics.js` in the HTML but runs *first*, because it downloaded first. Async scripts have no ordering guarantee.
- `app.js` was downloaded at 150 ms, but it must wait for `vendor.js` (listed before it) to download at 400 ms. Deferred and module scripts keep document order, so one slow early script delays all later ones — and delays `DOMContentLoaded`, which waits for every deferred script.

In a real browser, execution takes time and async scripts can also land before or after `DOMContentLoaded` depending on network timing; the model shows the ordering rules, not exact timings.

## Interactions people forget

### Stylesheets block scripts

A classic script may read computed styles (`getComputedStyle`), so the browser will not *execute* a script while an earlier stylesheet is still loading. A slow CSS file in the `<head>` therefore delays a following plain script, which in turn delays parsing. Deferred scripts are affected too: they wait for pending stylesheets before running. This is one reason to keep critical CSS small ([[b3-critical-css]]).

### Dynamically inserted scripts

```js title="inject.js (browser, not run here)"
const s = document.createElement('script');
s.src = 'https://cdn.example.com/chat-widget.js';
document.head.append(s);   // behaves like async: does not block, no order guarantee
```

Scripts created with `createElement` are `async` by default. Set `s.async = false` before inserting to make a set of injected scripts execute in insertion order (still without blocking the parser). Because injected scripts are invisible to the preload scanner, pair important ones with `<link rel="preload" as="script">` in the HTML.

### Modules load their dependency graph

A module script cannot run until all of its static imports are fetched and parsed, and imports are discovered only after each file is downloaded — a waterfall `main.mjs → router.mjs → utils.mjs`. In production, bundlers flatten this; for unbundled modules, `<link rel="modulepreload" href="router.mjs">` lets the browser fetch dependencies in parallel ([[b3-resource-hints]]).

### Legacy fallback with nomodule

```html title="legacy-fallback.html"
<script type="module" src="app.modern.js"></script>
<script nomodule defer src="app.legacy.js"></script>
```

Browsers that understand modules skip `nomodule` scripts; very old browsers ignore the unknown `type="module"` and run the legacy bundle. All current browsers support modules, so this pattern only matters if you must support very old ones.

## Choosing a strategy

| Script | Recommendation | Reason |
|---|---|---|
| Your application bundle | `type="module"` or `defer`, in `<head>` | Download starts early, runs after the DOM exists, keeps order |
| Independent third-party tags (analytics, ads) | `async`, or inject after load | Must not block or depend on your code |
| Small script that must run before first paint (theme class to avoid a flash) | Tiny inline script in `<head>` | Inline means no network wait; keep it a few lines |
| Code that depends on another script | Both `defer`, or both modules with imports | `async` cannot guarantee the dependency ran first |
| Non-essential widgets (chat, feedback) | Load on interaction or idle | Keeps main-thread time free during load |

Placing a plain script at the end of `<body>` was the traditional fix for blocking. It works, but the download only starts when the parser reaches it (or the preload scanner does), and it still blocks `DOMContentLoaded`. `defer` in `<head>` gives an earlier download with the same "DOM is ready" guarantee.

## In real systems

Frameworks generate these tags for you: Vite emits `<script type="module">` plus `modulepreload` links; Next.js loads its runtime with `defer`/`async` and offers a `Script` component with strategies such as `afterInteractive` and `lazyOnload` for third-party code. Tag managers inject scripts dynamically, which is why they are async and why their tags can race each other. On performance audits, a plain blocking third-party script in the `<head>` is one of the most common findings behind a slow Largest Contentful Paint ([[b3-interview-core-web-vitals]]).

Content Security Policy also interacts with loading: inline scripts need a nonce or hash under a strict CSP, and `strict-dynamic` lets a trusted script load others ([[b3-interview-csp-design]]).

## Common mistakes

- **`async` on scripts that depend on each other.** `plugin.js` may run before `library.js`. Use `defer` or modules.
- **Expecting `defer` on an inline script to wait.** It is ignored; inline classic scripts run immediately.
- **Waiting for `DOMContentLoaded` inside a deferred script.** Usually unnecessary — the DOM is already parsed when deferred scripts run — though harmless because the event has not fired yet.
- **Assuming async scripts run before `DOMContentLoaded`.** They may run after it. They do always run before `load`, because `load` waits for them, but their position relative to `DOMContentLoaded` is not fixed.
- **Treating module top-level variables as globals.** Each module has its own scope; expose things explicitly if other scripts need them.

## Interview perspective

**"Explain async vs defer."** Both download in parallel without blocking parsing. `async` runs as soon as it arrives, in any order, possibly before or after `DOMContentLoaded`. `defer` runs after parsing completes, in document order, before `DOMContentLoaded`.

**"How are module scripts loaded?"** Deferred by default, fetched with CORS, strict mode, own scope, executed once, after their import graph loads; `async` makes them run as soon as the graph is ready.

**"Why is a plain script in the head bad, and what does the preload scanner change?"** It blocks parsing and rendering until downloaded and executed. The preload scanner keeps later downloads going, but the DOM and first paint still wait.

**Follow-up: "Your third-party chat widget makes the page slow to become interactive. What do you do?"** Make it async or inject it after `load`, or better, load it on first interaction with a lightweight placeholder button; measure the effect on main-thread blocking and INP.

## Practice

1. In `script-order.js`, change `vendor.js` to `readyAt: 100`. Predict the new order and `DOMContentLoaded` time, then run it.
2. Add a plain blocking script to the model at the top of the document that delays parsing by its download time. How does it shift everything else?
3. Look at the `<head>` of a site you use and classify each script tag using the strategy table.

```quiz
Q: `lib.js` defines a function that `plugin.js` calls at the top level. Which loading choice is safe?
- [ ] Both with `async`
- [x] Both with `defer`, `lib.js` first in the document
- [ ] `lib.js` with `async`, `plugin.js` with `defer`
- [ ] Both injected with `createElement` and default settings
> Deferred scripts run in document order, so `lib.js` always runs first. Async scripts and default injected scripts run in download-completion order. In the mixed case, an async `lib.js` might run after the deferred `plugin.js` if it downloads slowly.
```

```quiz
Q: Which statement about `<script type="module">` without other attributes is true?
- [ ] It blocks the parser like a plain script
- [ ] It runs as soon as it downloads, in any order
- [x] It is deferred: it runs after parsing, in document order, before DOMContentLoaded
- [ ] Its top-level variables become properties of `window`
> Modules are deferred by default. Adding `async` changes them to run as soon as their import graph is ready. Module scope is separate from the global scope, so top-level declarations do not become `window` properties.
```

## Quick revision {#quick-revision}

- Plain script: stops the parser to download and execute; waits for earlier pending stylesheets.
- Preload scanner fetches later resources while the parser is blocked; cannot see JS-injected resources.
- `async`: parallel download, runs when ready, no order, may be before or after `DOMContentLoaded` (always before `load`).
- `defer`: parallel download, runs after parsing in document order, before `DOMContentLoaded`; ignored on inline scripts.
- `type="module"`: deferred by default, CORS, strict, own scope, once per URL, waits for imports; `async` allowed (also inline).
- Injected scripts are async by default; `async = false` keeps insertion order; preload important ones.
- `modulepreload` flattens import waterfalls; `nomodule` for legacy fallback.
- App code: `defer`/module in `<head>`; independent third parties: `async` or lazy.

## Key takeaways {#key-takeaways}

- Plain scripts block parsing because they might change or read the document mid-parse.
- `async` optimises for running early, `defer` for running in order once the DOM exists.
- Modules behave like `defer` by default and add strict mode, scoping and dependency loading.
- One slow early deferred script delays every later deferred script and `DOMContentLoaded`.
- Stylesheets can delay script execution, and injected scripts are invisible to the preload scanner.
