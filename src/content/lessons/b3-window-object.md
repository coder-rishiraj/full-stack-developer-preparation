---
summary: In a browser, window is two things at once — the object that represents a tab or frame, and JavaScript's global object. You will learn how global variables become (or do not become) window properties, which window properties and methods you actually use, and how window.open, close and focus behave under popup blockers and security rules.
difficulty: intermediate
minutes: 45
objectives:
  - Explain why window is both the browsing-context object and the global object, and what WindowProxy adds
  - Predict which top-level declarations become window properties in classic scripts and modules
  - Choose the right window property for viewport size, scrolling, media queries and frame relationships
  - Open popups that survive popup blockers and protect the opener with noopener
  - Debug window.close and window.focus calls that browsers silently ignore
---

## Introduction

Open a DevTools console on any page and type `window`. You get back one enormous object with hundreds of properties: `innerWidth`, `location`, `document`, `setTimeout`, `fetch`, `localStorage`, and also any global variable the page's scripts created. That mix is the subject of this lesson.

`window` has **two jobs**. It represents a **browsing context** — a tab, a popup or an iframe — with a size, a scroll position, a name and links to other windows. And it is the **global object** of the JavaScript running in that context: the object at the end of every scope chain, whose properties are readable as bare identifiers. That is why you can write `setTimeout(...)` instead of `window.setTimeout(...)`, and why `var count = 0` at the top of a script quietly creates `window.count`.

Understanding both jobs explains a long list of everyday puzzles: why a global called `name` turns numbers into strings, why `let` globals are not on `window`, why `window.open` returns `null`, and why `window.close()` does nothing.

## Before you start

- **The BOM map** — what `window`, `location`, `history` and `navigator` are for. See [[b3-bom]].
- **Scope and the global execution context** — how identifiers are resolved. See [[b1-scope-chain]] and [[b1-global-execution-context]].
- **`var`, `let` and `const`** — their scoping differences. See [[b1-var-let-const]].
- **Same-origin policy** — what counts as one origin. See [[b3-same-origin]].

## The intuition

Think of `window` as a building's reception desk. It knows facts about the building (size, address, which other buildings it talks to), and it is also the noticeboard where anything pinned without a specific room ends up. Facts and noticeboard share one desk, so an unlucky notice can cover up a fact — that is the `var name` bug you will meet below.

The analogy stops at security: some of the building's facts (its `location`, its `document`) are protected and cannot be replaced, and visitors from another origin can see only a handful of them.

## Window, WindowProxy and browsing contexts

Each browsing context has a **`Window`** object for the document currently loaded in it. When the context navigates to a new page, the browser creates a new `Window` with fresh globals — your old variables are gone.

But scripts never hold the `Window` directly. They hold a **`WindowProxy`**, a thin wrapper that always forwards to whatever `Window` is *current* for that browsing context. That is why `const popup = window.open(...)` keeps working after the popup navigates: the proxy follows the context, not the document. `window`, `self`, `globalThis`, `frames` and `window.window` all return the same proxy, so `window === window.window` is `true`.

Every frame has its own `Window`. An `<iframe>` element's `contentWindow`, the parent's `window.parent` and the outermost `window.top` are all `WindowProxy` objects; [[b3-iframes]] covers them in depth.

## Global Scope & window {#b3-window-global-scope}

In a browser, the **global scope** of a classic script is backed by the `window` object. When the JavaScript engine looks up an identifier and reaches the end of the scope chain, it checks the global environment; part of that environment *is* `window`. This is why `alert`, `document` and `fetch` work as bare names: they are properties of `window`.

The global environment has two halves, and which half a declaration lands in depends on the keyword:

| Declaration at the top level of a classic script | Becomes a `window` property? | Visible to other classic scripts? |
|---|---|---|
| `var x = 1` | Yes, non-deletable | Yes |
| `function f() {}` | Yes, non-deletable | Yes |
| `let x = 1`, `const x = 1`, `class C {}` | No — stored in the global lexical environment | Yes |
| `x = 1` with no declaration (sloppy mode) | Yes, deletable | Yes |
| `x = 1` with no declaration (strict mode) | No — throws `ReferenceError` | — |
| Anything at the top of a module (`type="module"`) | No | No — module scope |

Here is that table running on a real page (browser behaviour, not run here):

```html title="globals.html"
<script>
  var viaVar = 1;
  let viaLet = 2;
  function viaFunction() {}
  implicitGlobal = 3; // sloppy mode: creates a window property

  console.log(window.viaVar, window.viaLet, typeof window.viaFunction);
  console.log(window.implicitGlobal, this === window);
</script>
<script type="module">
  var insideModule = 4;
  console.log(window.insideModule, this);
  console.log(viaLet); // let globals are shared across scripts
</script>
```

```output
1 undefined function
3 true
undefined undefined
2
```

Walk through it. `var viaVar` and the function declaration are added to `window`, as the first log shows. `let viaLet` is a true global — the module script can read it on the last line — but it lives in a separate declarative record, so `window.viaLet` is `undefined`. The assignment without a declaration silently creates `window.implicitGlobal`; this is the bug-prone behaviour strict mode removes. At the top level of a classic script, `this` is `window`. In the module, nothing is attached to `window` and top-level `this` is `undefined`, because modules have their own scope and are always strict ([[b1-module-scope]]).

### Collisions with built-in properties

Because `var` globals and `window`'s own properties share one object, a global can collide with a built-in. The famous case is `name`. `window.name` is a built-in string property of the browsing context, with a setter that converts any value to a string:

```html title="name-collision.html"
<script>
  var name = 42;
  console.log(typeof name, name === '42');
</script>
```

```output
string true
```

`var name` does not create a new variable here — `window.name` already exists, so the assignment calls its setter, which stores `"42"`. Even more surprising, `window.name` survives navigation within the same tab, so the value can leak to the next page. A `let name = 42` declaration would not have this problem because it does not touch `window`.

A quieter collision source is **named access**: an element with `id="header"` makes `window.header` (and the bare identifier `header`) refer to that element, unless a real global with that name exists. Never rely on it — a later script that declares `header` silently changes what the name means. Use `document.getElementById`.

### Why globals are a problem

Every script on a page — yours, a third-party analytics tag, a browser extension's injected script — shares this one global object. Two scripts that both write `var config` overwrite each other. The defences are, in order of strength: use ES modules, which have no shared top-level scope; in classic scripts, wrap code in a function or block and use `let`/`const`; and when something truly must be global, put a single namespaced object on it (`window.MyApp = { ... }`).

Workers have a different global object (`WorkerGlobalScope`, reached as `self`) with no `window` at all. Code that must run in a page, a worker and Node should use `globalThis`, covered in [[b3-globalthis]].

## Window Properties & Methods {#b3-window-properties}

The `window` object exposes the browsing context's geometry, its relationships to other windows, and a set of global functions. You will not use most of its hundreds of properties, but a core group appears in almost every frontend codebase. This section groups them by job.

### Viewport size and pixels

| Property | Meaning |
|---|---|
| `innerWidth`, `innerHeight` | Layout viewport in CSS pixels, **including** any vertical/horizontal scrollbar |
| `document.documentElement.clientWidth` | Viewport width **excluding** the scrollbar — matches what CSS layout uses for content |
| `outerWidth`, `outerHeight` | The whole browser window including toolbars |
| `devicePixelRatio` | Physical pixels per CSS pixel: `2` on most phones and Retina screens |
| `visualViewport` | The visible area after pinch-zoom or an on-screen keyboard |

The scrollbar difference matters on desktop: with a 15-pixel scrollbar, `innerWidth` is 15 larger than `clientWidth`. For breakpoint logic, do not compare numbers at all — use `matchMedia`, which evaluates exactly the media query CSS evaluates:

```js title="match-media.js"
const wide = window.matchMedia('(min-width: 768px)');

function applyLayout(isWide) {
  document.body.dataset.layout = isWide ? 'wide' : 'narrow';
}

applyLayout(wide.matches);
// Fires only when the query result flips, not on every resize event.
wide.addEventListener('change', (event) => applyLayout(event.matches));
```

This is cheaper than a `resize` listener as well: the `change` event fires only when crossing the breakpoint.

`devicePixelRatio` is how canvas code renders sharply: size the canvas's backing store to `cssWidth * devicePixelRatio` and scale the drawing context by the same factor.

### Scrolling

`scrollX` and `scrollY` give the document's scroll offset. `scrollTo(x, y)` jumps to a position and `scrollBy(dx, dy)` moves relative to the current one; both accept an options object, `window.scrollTo({ top: 0, behavior: 'smooth' })`. The `scroll` event fires often during scrolling — read positions in it cheaply, and for "is this element visible" questions prefer `IntersectionObserver`, which does not run on the main thread every frame.

### Relationships to other windows

| Property | Refers to |
|---|---|
| `window.parent` | The containing frame's window (itself if top-level) |
| `window.top` | The outermost window in the frame tree |
| `window.opener` | The window that opened this one with `window.open`, or `null` |
| `window.frames`, `window.length` | Child frames (the same proxy as `window`; `length` counts iframes) |
| `window.name` | The browsing context's name, used as a link or `open` target |
| `window.closed` | `true` once a window has been closed |

`window.self === window.top` is the usual "am I in an iframe?" check. Across origins, these references work but are opaque: you can call `postMessage`, `close`, `focus` and set `location`, and little else ([[b3-postmessage]]).

### Global functions and security context

Many functions you treat as language built-ins are `window` methods: `setTimeout`, `setInterval`, `requestAnimationFrame`, `queueMicrotask`, `structuredClone`, `atob`/`btoa`, `fetch`, `getComputedStyle`, `getSelection`, `print`, `postMessage`, and the blocking dialogs `alert`, `confirm` and `prompt`.

Two read-only flags matter for powerful APIs. `window.isSecureContext` is `true` on HTTPS pages and on `http://localhost`; many APIs (clipboard, geolocation, service workers) exist only when it is `true`. `window.crossOriginIsolated` is `true` only when the page sends the COOP and COEP headers, and gates `SharedArrayBuffer` and high-resolution timers. `window.origin` gives the page's origin as a string.

### Events on window

`window` is an event target for events about the whole page: `resize`, `scroll`, `load`, `pageshow`/`pagehide`, `beforeunload`, `popstate`, `hashchange`, `online`/`offline`, `storage` (another tab changed `localStorage`), `message`, `error` and `unhandledrejection`. Their timing is covered in [[b3-page-lifecycle]].

## window.open / close / focus {#b3-window-open-close}

`window.open` creates or reuses another browsing context — a new tab, a popup, or a named frame — and returns a `WindowProxy` for it. `window.close` closes a window, and `window.focus` asks the browser to bring one to the front. All three are heavily restricted, because in the early web they were abused for pop-up advertising and phishing, and the restrictions are where the bugs come from.

### The signature

```js title="open-signature.js"
const handle = window.open(url, target, windowFeatures);
```

- `url` — the page to load. An empty string opens `about:blank`.
- `target` — a browsing context name. `'_blank'` (the default) means a new one; `'_self'`, `'_parent'`, `'_top'` reuse existing ones; any other name reuses a window with that name if it exists, which is how repeated clicks can reuse one help window.
- `windowFeatures` — a comma-separated string. `'popup'` (or a `width`/`height`) asks for a minimal popup window instead of a tab; `'noopener'` and `'noreferrer'` cut the link back to the opener. Modern browsers ignore most of the old toolbar flags.

The return value is a `WindowProxy`, or **`null`** in two cases: the popup was blocked, or you passed `noopener` (by design there is then no link to return).

### Popup blockers and user activation

Browsers allow a new popup only during **transient user activation**: shortly after a real click, key press or tap. Calling `window.open` in a click handler works. Calling it after an `await` often does not, because the activation window has expired by the time the network call returns — its length is browser-defined (around five seconds in Chromium) and a slow request exceeds it.

The reliable pattern for "open a window that needs data first" is to open synchronously, then fill it in:

```js title="open-after-fetch.js"
button.addEventListener('click', async () => {
  // Open during the click, while user activation is still valid.
  const win = window.open('', '_blank');
  if (!win) {
    showMessage('Please allow pop-ups for this site.');
    return;
  }
  const { reportUrl } = await fetch('/api/report').then((r) => r.json());
  win.location.href = reportUrl;
});
```

Always handle the `null` case; there is no exception when a popup is blocked.

### The opener link and tabnabbing

A window opened by `window.open` gets `window.opener` pointing back at your page. Even across origins, the opened page may set `opener.location`. A malicious page can therefore redirect *your* tab to a look-alike login page while the user is looking at the new tab — **reverse tabnabbing**.

Defences:

- Pass `'noopener'` in `windowFeatures` when you do not need to talk to the new window. The return value becomes `null` and `opener` is `null` on the other side.
- For links, `<a target="_blank">` now implies `rel="noopener"` by default in all major browsers (since about 2021: Chrome 88, Firefox 79, Safari 12.1). `window.open` does **not** get this default.
- The `Cross-Origin-Opener-Policy` (COOP) response header lets a page refuse to share a browsing context group with cross-origin openers, which also severs the link.

### OAuth-style popups

Sign-in flows often open the identity provider in a popup and wait for the result. The safe shape is: open the popup in the click handler, let the provider redirect back to a page on *your* origin, and have that page send the result with `window.opener.postMessage(result, 'https://your-app.example')`. The opener listens for `message` events and checks `event.origin` before trusting the data. Polling `popup.closed` with a timer detects a user who closes the popup without finishing. If your page sends a strict COOP header, the opener link can be cut and `postMessage` stops arriving; `same-origin-allow-popups` is the usual compromise.

### window.close

`window.close()` closes the window only if it is **script-closable**: a window that was opened by script, or a top-level tab whose session history has a single entry. Calling it on a tab the user opened and navigated in does nothing except a console warning. So "Close this tab" buttons on ordinary pages do not work, and that is intended. `popup.close()` on a window you opened works, including cross-origin.

### window.focus and blur

`popupHandle.focus()` asks to bring a window forward. Browsers may refuse — tab-based browsers generally will not switch the user's active tab for you — and `window.blur()` (pushing a window behind others, a pop-under technique) is ignored by modern browsers. Treat both as hints. If focus matters for usability, tell the user where the new content opened.

## In real systems

- **Payment and sign-in popups** (OAuth, 3-D Secure) use `window.open` plus `postMessage`, with origin checks on both sides.
- **Design systems** expose a `useMediaQuery` hook built on `matchMedia` rather than reading `innerWidth`.
- **Third-party scripts** guard their globals under a single namespace (`window.dataLayer` for Google Tag Manager) to avoid collisions.
- **SSR frameworks** forbid touching `window` outside effects because server rendering has no `window`.

## Common mistakes

- **Expecting `let`/`const` globals on `window`.** Only `var` and function declarations in classic scripts become properties.
- **Declaring a `var` that collides with a built-in** such as `name`, `status` or `top`. Use modules or `let`, or a different name.
- **Calling `window.open` after an `await`**, so the popup blocker swallows it. Open first, navigate later, and handle `null`.
- **Opening untrusted pages without `noopener`**, enabling reverse tabnabbing.
- **Comparing `innerWidth` to breakpoints**, which disagrees with CSS by the scrollbar width. Use `matchMedia`.
- **Writing "close tab" buttons** for tabs the script did not open; the browser ignores them.

## Interview perspective

**"Why is `window.foo` undefined after `let foo = 1`?"** Global `let`, `const` and `class` live in the global environment's declarative record, not on the global object; only `var` and function declarations (and sloppy implicit assignments) create `window` properties. In a module nothing does.

**"Why did my popup not open?"** It was not opened during transient user activation — usually because of an `await` before `window.open` — so the blocker returned `null`. Fix: open synchronously, set the URL later.

**Follow-up: "What is `window.opener` and why is it dangerous?"** It is the reference from an opened window back to its opener; the opened page can navigate the opener even cross-origin. Use `noopener`, and COOP for defence in depth.

```quiz
Q: In a classic (non-module) script, which declaration creates a property on `window`?
- [ ] `const apiUrl = '/api'`
- [ ] `let count = 0`
- [x] `var count = 0`
- [ ] `class Store {}`
> Top-level `var` and function declarations in classic scripts are stored as properties of the global object. `let`, `const` and `class` are still global and visible to other scripts, but they live in a separate declarative record, so `window.count` would be `undefined` for them.

Q: A click handler does `await fetch(...)` and then calls `window.open(url)`. The new window often does not appear. Why?
- [ ] `window.open` cannot be called inside async functions
- [x] The transient user activation from the click has expired, so the popup blocker returns `null`
- [ ] `fetch` resets `window.opener`
- [ ] `window.open` needs the `popup` feature to work
> Popups are only allowed during transient user activation shortly after a real input event. A slow network call outlasts it. Opening the window synchronously in the handler and setting its location after the fetch keeps the activation.

Q: What does `window.close()` do on a tab the user opened manually and has browsed through several pages in?
- [ ] Closes the tab
- [ ] Throws a `SecurityError`
- [x] Nothing, apart from a console warning, because the window is not script-closable
- [ ] Navigates to `about:blank`
> Only windows opened by script, or top-level tabs with a single history entry, are script-closable. Otherwise the call is ignored, which protects users from pages closing their tabs.
```

## Practice

1. In a test page, declare `var status = 5` and log `typeof status`. Explain the result using the `name` collision as a model.
2. Write a `useMediaQuery(query)` function (plain JS, returning a subscribe/get pair) on top of `matchMedia`.
3. Build a popup sign-in mock: page A opens page B with `window.open`, B sends `{ token }` via `opener.postMessage`, and A rejects messages from any other origin.
4. Explain, in three sentences, when `window.open` returns `null`.

## Quick revision {#quick-revision}

- `window` = browsing-context object + global object; scripts hold a `WindowProxy` that follows the current document.
- Navigation creates a new `Window` with fresh globals.
- Classic script: `var` and function declarations become `window` properties; `let`/`const`/`class` are global but not properties.
- Sloppy-mode undeclared assignment creates a property; strict mode throws `ReferenceError`.
- Modules: no top-level bindings on `window`; top-level `this` is `undefined`.
- `var name` collides with `window.name` (string setter, persists across navigation).
- `innerWidth` includes the scrollbar; `clientWidth` does not; use `matchMedia` for breakpoints.
- `parent`, `top`, `opener`, `frames`, `closed`; cross-origin windows are opaque except `postMessage`, `close`, `focus`, `location`.
- `window.open(url, target, features)` → `WindowProxy` or `null` (blocked, or `noopener`); needs transient user activation.
- `noopener` / COOP prevent reverse tabnabbing; `<a target="_blank">` implies `noopener` by default, `window.open` does not.
- `close()` works only on script-closable windows; `focus()` is a hint; `blur()` is ignored.

## Key takeaways {#key-takeaways}

- `window` is the tab and the global scope at once, so global variables and browser features share one object.
- Only `var` and function declarations in classic scripts land on `window`; modules keep the global object clean.
- Prefer `matchMedia` over raw viewport numbers when matching CSS breakpoints.
- `window.open` must be called during a user gesture, can return `null`, and should use `noopener` unless you need the link.
- `window.close` and `window.focus` are restricted by design; build flows that do not depend on them.
