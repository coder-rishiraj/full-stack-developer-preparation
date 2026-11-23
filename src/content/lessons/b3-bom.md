---
summary: The Browser Object Model (BOM) is the family of objects a browser gives your script beyond the page's document tree — window, location, history, navigator, screen, timers and dialogs. You will learn what each one is for, how they hang together under window, and why they behave less uniformly than the DOM.
difficulty: beginner
minutes: 30
objectives:
  - Explain the difference between the DOM and the BOM and name the main BOM objects
  - Choose the right BOM object for a task such as reading the URL, changing history or sizing a layout
  - Describe which BOM features are specified by the HTML standard and which are browser-specific
  - Use history.pushState and popstate together for client-side routing
  - Avoid common BOM mistakes such as reading window during server-side rendering or using blocking dialogs
---

## Introduction

A web page is more than the HTML it contains. It lives inside a browser tab that has an address bar, a back button, a window size, a language setting and a clock. When your script needs any of that — "what URL am I on?", "how wide is the viewport?", "go back one page", "run this in 200 milliseconds" — it cannot ask the document. The document only knows about headings, paragraphs and buttons.

The **Browser Object Model (BOM)** is the name for the objects that answer those questions. It is a family of objects that the browser creates for every page and exposes to JavaScript: `window`, `location`, `history`, `navigator`, `screen`, the timer functions and the dialog functions. The page's content tree — the **Document Object Model (DOM)** — is reached through one of them, `window.document`.

Every frontend engineer uses the BOM daily, usually without the name. A router reads `location.pathname` and calls `history.pushState`. A responsive component reads `window.innerWidth`. Analytics code reads `navigator.language`. Knowing which object owns which job, and where the sharp edges are, is what lets you debug a broken back button or a crash during server-side rendering instead of guessing.

## Before you start

- **The browser's architecture** — that each tab runs a renderer with a JavaScript engine and a main thread. See [[b3-browser-overview]].
- **How navigation happens** — what the browser does when the URL changes. See [[b3-url-navigation]].
- **JavaScript scope basics** — what a global variable is. See [[b1-global-scope-vars]].

## The intuition

Picture a browser tab as a picture frame on a wall. The **picture** is the document: the content someone authored. The **frame** is everything around it: the label with the address, the hook it hangs on, the size of the frame, the record of which pictures hung there before. The DOM is the picture; the BOM is the frame.

The analogy stops in one place. In a browser, the frame object, `window`, is also JavaScript's **global object** — the object whose properties are your global variables. So `window` is both "the tab around the page" and "the place globals live". That double role is covered in [[b3-window-object]].

## The objects in the BOM

Nearly everything in the BOM hangs off `window`. Because `window` is the global object, you can write `location` instead of `window.location`; both refer to the same object.

| Object | What it represents | Typical use |
|---|---|---|
| `window` | The tab (or frame) and the global object | Viewport size, scrolling, opening windows, events like `resize` |
| `window.document` | The loaded page — the entry point to the DOM | Finding and changing elements |
| `window.location` | The current URL, with navigation methods | Reading the query string, redirecting |
| `window.history` | The tab's session history | Client-side routing, back and forward |
| `window.navigator` | The browser and device | Language, online status, clipboard, permissions |
| `window.screen` | The physical display | Screen size, colour depth (rarely needed) |
| `setTimeout`, `setInterval`, `requestAnimationFrame` | Scheduling work on the main thread | Debouncing, animation |
| `alert`, `confirm`, `prompt` | Blocking dialogs | Debugging only in modern apps |

The next lessons go deep on [[b3-window-object]], [[b3-document-object]], [[b3-navigator]] and [[b3-location]]. History has its own lessons starting at [[b3-history-api]]. Here the goal is the map, and the way the pieces cooperate.

### Is the BOM a standard?

For a long time it was not. "BOM" was an informal name for whatever Netscape and Internet Explorer happened to expose, and the two disagreed. Today almost every BOM object is specified in the **HTML Living Standard** maintained by WHATWG: `Window`, `Location`, `History`, `Navigator` and the timers are all defined there, and modern browsers follow it closely. `screen` comes from the CSSOM View specification.

What remains less uniform are the edges: which `navigator` properties exist (many are Chromium-only, such as `navigator.connection`), what `window.open` does when a popup blocker intervenes, and how much information a browser is willing to reveal for privacy reasons. So "the BOM is non-standard" is outdated, but "check support before you rely on a BOM feature" is still good advice.

> [!NOTE] BOM versus "Web APIs"
> `fetch`, `localStorage`, `IndexedDB` and `Worker` are also reached through `window`, but they are usually called Web APIs rather than BOM. In interviews, "BOM" normally means `window`, `location`, `history`, `navigator` and `screen`.

## How the pieces cooperate: a routing example

The clearest way to see the BOM working as a system is client-side routing, the technique every single-page application (SPA) router uses. The goal: when the user clicks a link inside the app, change the URL and the content without asking the server for a new page, and keep the back button working.

```js title="router.js"
const routes = {
  '/': () => '<h1>Home</h1>',
  '/about': () => '<h1>About</h1>',
};

function render(path) {
  const view = routes[path] ?? (() => '<h1>Not found</h1>');
  document.querySelector('#app').innerHTML = view();
}

function navigate(path) {
  // Adds a history entry and changes the address bar. No request is sent.
  history.pushState({ path }, '', path);
  render(path);
}

// Back and forward buttons do not call navigate(); they fire popstate.
window.addEventListener('popstate', () => render(location.pathname));

document.addEventListener('click', (event) => {
  const link = event.target.closest('a[data-internal]');
  if (!link) return;
  event.preventDefault();
  navigate(new URL(link.href).pathname);
});

render(location.pathname);
```

Four BOM pieces work together here. `location.pathname` tells the app which view to show on first load. `history.pushState` changes the URL and adds an entry to the tab's history **without** loading a new document — it does not fire `load`, `popstate` or any request. When the user presses Back, the browser moves along that history and fires `popstate` on `window`; our listener re-renders from the URL. And `document` is where the result is drawn.

Two consequences follow from how `pushState` works. First, if you forget the `popstate` listener, Back changes the URL but the content stays the same — the classic broken SPA back button. Second, if the user reloads `/about`, the browser now *does* send a request for `/about` to the server, so the server must answer deep links with the app's HTML. `pushState` only changed the client's idea of the URL.

## Timers and the viewport

Timers are part of the BOM too: `setTimeout`, `setInterval` and `requestAnimationFrame` are methods of `window`. They do not run code in parallel. They put a task (or, for `requestAnimationFrame`, a callback before the next paint) onto the main thread's queues, which the [[b3-browser-event-loop]] runs when the thread is free.

A common pattern combines a timer with the viewport size. The `resize` event can fire dozens of times per second while a user drags a window edge, so expensive layout code is **debounced**: wait until resizing pauses.

```js title="debounced-resize.js"
let resizeTimer;

window.addEventListener('resize', () => {
  clearTimeout(resizeTimer);
  // Only the last resize in a 150 ms burst does real work.
  resizeTimer = setTimeout(() => {
    console.log(`viewport ${window.innerWidth}x${window.innerHeight}`);
  }, 150);
});
```

For visual updates — moving an element every frame — prefer `requestAnimationFrame`. The browser calls it once per frame, right before rendering, and pauses it in background tabs; a `setTimeout(fn, 16)` loop guesses at the frame rate and keeps running when nobody can see it.

## Frames and other windows

A page can contain other browsing contexts: an `<iframe>` has its own `window`, its own `document` and its own `location`. The BOM gives you links between them — `window.parent`, `window.top`, `iframe.contentWindow`, and `window.opener` for a window opened with `window.open`.

Those links are limited by the **same-origin policy**: if the other window has a different origin (scheme, host and port), you can hold a reference to it but cannot read its `document` or most of its properties. The supported way to talk across origins is `postMessage`. See [[b3-same-origin]] and [[b3-postmessage]].

## In real systems

- **Routers** such as React Router and the Next.js App Router wrap `history` and `location`; under the hood they do what the example above does.
- **Responsive code** reads `window.innerWidth` or, better, uses `window.matchMedia('(min-width: 768px)')` so it agrees with CSS media queries.
- **Internationalisation** reads `navigator.languages` to pick a default locale.
- **Server-side rendering (SSR)** runs the same components in Node, where `window` does not exist. Frameworks therefore restrict BOM access to effects and event handlers, which only run in the browser.

## Trade-offs and alternatives

Using the BOM directly costs nothing in bundle size and needs no framework, and for small pages it is the right tool. The costs appear as an application grows: BOM calls scattered through components are global side effects, hard to test (tests run in Node or jsdom, which simulates only part of the BOM) and impossible to run on the server. The usual answer is to put BOM access behind a small module — a router, a `useMediaQuery` hook — so the rest of the code depends on that module instead.

Blocking dialogs (`alert`, `confirm`, `prompt`) are the one part of the BOM that is rarely acceptable in a product. They freeze the page's main thread, cannot be styled, and browsers suppress them in some cross-origin iframes. Build an in-page dialog (the `<dialog>` element) instead.

## Common mistakes

- **Treating `pushState` as navigation.** It changes the URL only. Render the new view yourself and handle `popstate` for Back and Forward.
- **Reading `window` at module top level in SSR code.** In Node, `window` is undefined and the import throws a `ReferenceError`. Guard with `typeof window !== 'undefined'` or move the code into an effect.
- **Undebounced `resize` and `scroll` handlers** that do layout work on every event, causing jank.
- **Assigning user input to `location.href`.** A `?next=` parameter copied straight into `location.href` is an open redirect, or worse, a `javascript:` URL. Validate it first; [[b3-location]] shows how.
- **Assuming every `navigator` feature exists.** Feature-detect (`'clipboard' in navigator`) and handle denial.

## Interview perspective

**"What is the difference between the DOM and the BOM?"** The DOM models the document — elements, text, attributes — and is reached through `document`. The BOM models the browser environment around it: the window, URL, history, browser information and timers. A strong answer adds that `window` is the global object and the root of both, since `document` is `window.document`.

**"How does client-side routing work without reloading?"** `history.pushState` updates the URL and session history without a request; the app renders the matching view; a `popstate` listener re-renders when the user goes back or forward; the server returns the app shell for any deep link.

**Follow-up: "`requestAnimationFrame` or `setTimeout` for an animation?"** `requestAnimationFrame`, because it is synchronised with the display's refresh, runs just before paint, and is throttled in hidden tabs.

```quiz
Q: A single-page app calls `history.pushState({}, '', '/settings')`. What does the browser do?
- [ ] Requests `/settings` from the server and replaces the document
- [x] Changes the address bar and adds a history entry, without any request or `popstate` event
- [ ] Fires `popstate` so the router can render the new page
- [ ] Nothing visible until the page is reloaded
> `pushState` only edits the session history and URL. It sends no request and does not fire `popstate`; that event fires when the user moves through history with Back or Forward. The app must render the new view itself.

Q: Which object would you use to read the user's preferred languages?
- [ ] `window.location`
- [ ] `window.screen`
- [x] `window.navigator`
- [ ] `document`
> `navigator` describes the browser and device, including `navigator.languages`. `location` is the URL, `screen` the display, and `document` the page content.
```

## Practice

1. Open any site, then in the DevTools console log `location.href`, `history.length`, `navigator.language` and `window.innerWidth`. Say which BOM object each comes from and what it describes.
2. Extend the router above with a `/users/:id` route that reads the id from `location.pathname`.
3. Remove the `popstate` listener, navigate twice, press Back, and describe exactly what breaks and why.

## Quick revision {#quick-revision}

- BOM = objects for the browser environment: `window`, `location`, `history`, `navigator`, `screen`, timers, dialogs.
- DOM = the document's content tree, reached through `window.document`.
- `window` is both the tab object and the global object, so `location` means `window.location`.
- Most BOM objects are now specified by the HTML Living Standard; edges (extra `navigator` fields, popup rules) still vary.
- `history.pushState` changes URL and history without a request; `popstate` fires on Back/Forward.
- Timers schedule tasks on the main thread; `requestAnimationFrame` runs before the next paint.
- Cross-origin windows are reachable but opaque; use `postMessage`.
- `window` does not exist during SSR; guard or defer BOM access.

## Key takeaways {#key-takeaways}

- The BOM is how a script reaches everything around the page: URL, history, browser, viewport and scheduling.
- `window` is the root of the BOM and the browser's global object; `document` hangs off it.
- Client-side routing is `pushState` plus a `popstate` listener plus a server that serves deep links.
- BOM access is a global side effect; isolate it behind small modules so code stays testable and SSR-safe.
- Feature-detect less common BOM features and never trust user input as a navigation target.
