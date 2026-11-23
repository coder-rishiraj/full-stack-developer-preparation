---
summary: The document object is your script's handle on the loaded page — the root of the DOM tree plus page-level facts such as the title, URL, cookies, focus and loading state. You will learn its most useful properties and methods, which collections are live, and how document.readyState tells you when it is safe to touch the page.
difficulty: beginner
minutes: 40
objectives:
  - Explain what the document object represents and how it relates to window and the DOM tree
  - Use the core document properties for page metadata, focus, visibility and element collections
  - Choose between document methods for finding and creating nodes, and predict live versus static results
  - Trace document.readyState through loading, interactive and complete, and relate it to DOMContentLoaded and load
  - Write initialisation code that runs correctly whether the script loads early or late
---

## Introduction

Every page a browser loads becomes a tree of objects: one object per element, text run and comment. Something has to hold that tree and let scripts reach it. That something is `document`, the object behind the global `document` identifier (it is `window.document`).

`document` is more than the tree's root. It also answers page-level questions that no single element can: what is the page's title, which URL was it loaded from, which element has keyboard focus, is the tab visible, has parsing finished? And it is a **factory** — the only standard way to create new elements is `document.createElement`.

This lesson covers the three layers: what `document` is, the properties and methods you will use daily, and the loading states that decide *when* those properties are trustworthy. The DOM tree itself — nodes, traversal, manipulation — continues in [[b3-dom]].

## Before you start

- **The BOM and window** — `document` hangs off `window`. See [[b3-bom]] and [[b3-window-object]].
- **HTML basics** — elements, attributes and nesting.
- **How the browser parses and loads a page** — useful for the readiness section. See [[b3-url-navigation]].

## The intuition

If the page is a book, `document` is the book as an object you can hold: it has a cover (`title`), a catalogue number (`URL`), a table of contents (`head`, `body`, `forms`, `images`) and a bookmark showing where the reader is (`activeElement`). While the book is still being printed, page by page, `readyState` tells you how far the press has got. A script that tries to read chapter ten while the press is on chapter two gets nothing — the most common beginner DOM bug.

## What the document object is

`document` is an instance of `Document` (for HTML pages, specifically `HTMLDocument`, an alias kept for compatibility). It is itself a node — the root node of the tree — with exactly one element child, `<html>`, available as `document.documentElement`. Its parent is nothing; its `defaultView` is the `window` that displays it.

```mermaid title="Where document sits"
flowchart TD
  W["window (global object)"] --> D["window.document"]
  D --> DT["doctype"]
  D --> H["documentElement: html"]
  H --> HEAD["head"]
  H --> BODY["body"]
  D -.->|defaultView| W
```

Each browsing context has one document at a time. When the tab navigates, a new document (and a new `window`) replaces the old ones, so a reference to the old `document` points at a page that is no longer shown. An `<iframe>` has its own separate document, reached through `iframe.contentDocument` when it is same-origin.

## document Properties {#b3-document-properties}

**Document properties** describe the page as a whole: its structure entry points, its metadata, its interaction state and its element collections. They are read through the `document` object, for example `document.title`. Grouped by purpose, these are the ones worth knowing.

### Structure entry points

`document.documentElement` is the `<html>` element; `document.head` and `document.body` are the obvious shortcuts; `document.doctype` is the `<!DOCTYPE>` node (or `null`). `document.body` is `null` in a script in `<head>` that runs while the body has not been parsed yet — that detail returns in the readiness section.

### Metadata

| Property | What it holds | Writable? |
|---|---|---|
| `title` | Text of `<title>` | Yes — updates the tab label |
| `URL` | The document's address as a string | No (navigate with `location`) |
| `referrer` | URL of the page that linked here, subject to the Referrer-Policy | No |
| `characterSet` | Encoding, almost always `"UTF-8"` | No |
| `contentType` | `"text/html"` for HTML pages | No |
| `compatMode` | `"CSS1Compat"` (standards mode) or `"BackCompat"` (quirks mode) | No |
| `lastModified` | Server's last-modified date, or the current time if unknown | No |
| `dir`, `documentElement.lang` | Text direction and language | Yes |
| `cookie` | Cookies visible to scripts, as one `"a=1; b=2"` string | Yes — one cookie per assignment |

`compatMode` is the quick check for a missing doctype: `"BackCompat"` means the page renders in quirks mode, where CSS box sizing and some layout rules differ. `document.cookie` is an unusual property — reading returns all non-`HttpOnly` cookies, but assigning `document.cookie = 'theme=dark; Path=/'` *adds or updates one cookie* rather than replacing the string. Cookies are covered fully in [[b3-cookie-storage-api]].

### Interaction and visibility state

`document.activeElement` is the element that currently has focus (or `body` when nothing does). `document.hasFocus()` says whether the page itself has focus. `document.visibilityState` is `"visible"` or `"hidden"` (the tab is in the background or minimised), with `document.hidden` as a boolean shortcut and a `visibilitychange` event when it flips. This is how video players pause and dashboards stop polling in background tabs:

```js title="pause-when-hidden.js"
document.addEventListener('visibilitychange', () => {
  if (document.visibilityState === 'hidden') {
    stopPolling();
  } else {
    startPolling();
  }
});
```

`document.readyState` reports loading progress and has its own section below. `document.fullscreenElement` and `document.pictureInPictureElement` report those modes.

### Collections

`document.forms`, `document.images`, `document.links` and `document.scripts` return **`HTMLCollection`** objects. These are **live**: they are views onto the tree, not snapshots, so their `length` changes as elements are added or removed. `document.forms` also allows lookup by name, so `document.forms.login.elements.email` reaches the email input of `<form name="login">`.

`document.currentScript` is the `<script>` element whose code is running right now. It lets a classic script read its own `data-` attributes for configuration. It is `null` inside module scripts and inside callbacks that run later.

`document.styleSheets` lists the page's stylesheets, and `document.defaultView` returns the `window`.

### Legacy properties to avoid

`document.domain` could once be set to a parent domain to relax the same-origin policy between subdomains. Setting it is deprecated and disabled by default in Chromium (since version 115) unless the page opts in; use `postMessage` instead. `document.all` is a legacy collection that is deliberately "falsy" — `typeof document.all` is `"undefined"` — kept only so very old browser-detection code keeps working.

## document Methods {#b3-document-methods}

**Document methods** are the functions you call on `document` to find existing nodes, create new ones and react to page-wide events. Each finding method searches the whole document; the same methods (except `getElementById`) also exist on every element to search just its subtree.

### Finding elements

| Method | Returns | Live? |
|---|---|---|
| `getElementById('cart')` | One element or `null` | — |
| `querySelector('.item.active')` | First match or `null` | — |
| `querySelectorAll('.item')` | `NodeList` of all matches | **No — static snapshot** |
| `getElementsByClassName('item')` | `HTMLCollection` | **Yes** |
| `getElementsByTagName('li')` | `HTMLCollection` | **Yes** |
| `getElementsByName('email')` | `NodeList` | Yes |

The live/static distinction is the part that bites. Here it is on a real page (it renders in the preview; the output is what the console prints):

```js title="live-vs-static.js"
document.body.innerHTML = '<p class="item">a</p><p class="item">b</p>';

const live = document.getElementsByClassName('item');
const snapshot = document.querySelectorAll('.item');

const extra = document.createElement('p');
extra.className = 'item';
extra.textContent = 'c';
document.body.append(extra);

console.log(live.length, snapshot.length);
```

```output
3 2
```

The live collection was created before the new paragraph existed, yet it reports 3, because every access re-reads the tree. The `NodeList` from `querySelectorAll` was fixed at the moment of the call. Live collections are handy, but looping over one while removing its members skips elements — when in doubt, use `querySelectorAll`, or copy with `Array.from`. More detail in [[b3-dom-live-collections]].

`querySelector` accepts any CSS selector and throws a `SyntaxError` for an invalid one, such as an id that starts with a digit (`#1st` must be written `#\\31 st`, or use `getElementById('1st')`).

### Creating nodes

`document.createElement('li')` creates an element that belongs to this document but is not yet in the tree. `createTextNode`, `createComment` and `createDocumentFragment` do the same for other node types. A **document fragment** is a lightweight container: append many nodes to it, then insert the fragment once, and the browser does one insertion instead of many.

```js title="fragment.js"
const list = document.createElement('ul');
document.body.append(list);

const fragment = document.createDocumentFragment();
for (const name of ['Ada', 'Grace', 'Linus']) {
  const li = document.createElement('li');
  li.textContent = name; // textContent never parses HTML, so it is XSS-safe
  fragment.append(li);
}
list.append(fragment); // the fragment empties itself into the list

console.log(list.children.length, fragment.childNodes.length);
```

```output
3 0
```

Note the second number: appending a fragment moves its children, leaving it empty.

`document.importNode(node, true)` copies a node from another document (for example from a `<template>`'s content), and `document.adoptNode(node)` moves one in.

### Other useful methods

- `document.addEventListener('DOMContentLoaded', ...)` — page-wide events; see the next section.
- `document.elementFromPoint(x, y)` — the topmost element under a viewport coordinate, useful for drag-and-drop.
- `document.getSelection()` — the user's text selection (same as `window.getSelection()`).
- `document.createTreeWalker(root, whatToShow)` — efficient filtered traversal.
- `document.exitFullscreen()` — leaves fullscreen mode.
- `document.startViewTransition(callback)` — animated state changes; supported in Chromium since 111 and Safari since 18, so feature-detect it.

### document.write: why to avoid it

`document.write(html)` inserts markup into the parser's input stream. While the page is still loading, that text is parsed in place. **After the page has loaded**, calling it implicitly calls `document.open()`, which wipes the entire document and replaces it with the written text. It also blocks the parser, and Chromium refuses to run parser-blocking cross-origin scripts inserted with it on slow connections. Use DOM methods instead.

## document.readyState {#b3-document-ready-states}

**`document.readyState`** is a string that tells you how far the browser has got in loading the current document. It has three values, it only ever moves forward, and every change fires a `readystatechange` event on `document`. It exists because scripts can run at many points during loading, and code that touches the page needs a reliable way to know whether the elements it wants exist yet.

| Value | Meaning |
|---|---|
| `"loading"` | The HTML is still being parsed. Elements after the current script may not exist yet |
| `"interactive"` | Parsing is finished and the whole DOM tree exists. Deferred scripts are about to run; images, stylesheets and iframes may still be loading |
| `"complete"` | The document and all its subresources (images, iframes, stylesheets) have loaded. `window`'s `load` event is about to fire |

### The full timeline

The states line up with the two events you have probably used:

```mermaid title="Loading timeline of one document"
flowchart TD
  A["readyState = loading: parser runs, classic scripts block it"] --> B["Parsing finishes"]
  B --> C["readyState = interactive"]
  C --> D["Deferred and module scripts run in order"]
  D --> E["DOMContentLoaded fires on document"]
  E --> F["Images, iframes and other subresources finish"]
  F --> G["readyState = complete"]
  G --> H["load fires on window"]
```

Two points in this picture are often misremembered. First, `"interactive"` arrives **before** `defer` and `type="module"` scripts run, and `DOMContentLoaded` fires **after** them. Second, `async` scripts are not on the line at all: they run whenever they finish downloading, which can be before or after `DOMContentLoaded`. See [[b3-script-defer]] and [[b3-domcontentloaded]].

### Watching it happen

Put this script in a page's `<head>` (browser behaviour, not run here; the order is fixed by the HTML standard):

```html title="ready-states.html"
<script>
  console.log('script:', document.readyState, document.body);
  document.addEventListener('readystatechange', () => {
    console.log('readystatechange:', document.readyState);
  });
  document.addEventListener('DOMContentLoaded', () => {
    console.log('DOMContentLoaded:', document.readyState);
  });
  window.addEventListener('load', () => {
    console.log('load:', document.readyState);
  });
</script>
```

```output
script: loading null
readystatechange: interactive
DOMContentLoaded: interactive
readystatechange: complete
load: complete
```

The first line shows why scripts in `<head>` break: the body has not been parsed, so `document.body` is `null` and `querySelector` finds nothing.

### The robust initialisation pattern

A script can be loaded early, late, with `defer`, with `async`, or injected long after the page loaded. If it only listens for `DOMContentLoaded`, it breaks in the last cases: the event already fired and will not fire again. Checking `readyState` first covers every case:

```js title="on-ready.js"
function onReady(init) {
  if (document.readyState === 'loading') {
    // DOM not built yet: wait for it.
    document.addEventListener('DOMContentLoaded', init, { once: true });
  } else {
    // 'interactive' or 'complete': the DOM already exists.
    init();
  }
}

onReady(() => console.log('DOM ready, body is', document.body.tagName));
```

```output
DOM ready, body is BODY
```

Choose the right moment for the job. Code that only needs elements should wait for the DOM (the pattern above). Code that needs **images to have their dimensions** or a fully laid-out page should wait for `load` (or check `readyState === 'complete'`). Waiting for `load` when you only need the DOM delays your page's interactivity until the slowest image arrives.

## In real systems

- **Widget and analytics snippets** use the `onReady` pattern because they cannot know when they will be injected.
- **Frameworks** such as React mount into one element (`document.getElementById('root')`) and then never touch `document` directly for rendering.
- **Background-tab optimisation** relies on `visibilitychange` to stop polling and animations.
- **Testing libraries** (jsdom, Testing Library) re-implement `document` in Node so component tests can query it.

## Common mistakes

- **Querying elements from a script in `<head>`** without `defer` — they do not exist yet. Use `defer`, `type="module"`, or the `onReady` pattern.
- **Listening only for `DOMContentLoaded` in late-loading code** — the event has already fired. Check `readyState` first.
- **Looping over a live `HTMLCollection` while removing items** — indices shift and elements are skipped. Iterate a static copy.
- **Using `document.write`** after load — it erases the page.
- **Building markup with `innerHTML` from user input** — use `createElement` and `textContent` to avoid cross-site scripting ([[b3-xss]]).
- **Assigning the whole cookie string** expecting to replace all cookies — each assignment sets one cookie.

## Interview perspective

**"What is the difference between `DOMContentLoaded` and `load`?"** `DOMContentLoaded` fires on `document` when parsing is done and deferred scripts have run; `load` fires on `window` when every subresource has loaded too. Relating them to `readyState` (`interactive` then `complete`) is a strong signal.

**"`querySelectorAll` versus `getElementsByClassName`?"** The former takes any CSS selector and returns a static `NodeList`; the latter takes class names and returns a live `HTMLCollection`. Give an example of the live behaviour.

**Follow-up: "How do you run code as soon as the DOM is ready, whenever your script loads?"** The `readyState` check plus `DOMContentLoaded` with `{ once: true }`.

```quiz
Q: A deferred script logs `document.readyState` as it runs. What does it print?
- [ ] `loading`
- [x] `interactive`
- [ ] `complete`
- [ ] It depends on whether images have loaded
> Deferred scripts run after parsing finishes, which is exactly when `readyState` becomes `interactive`, and before `DOMContentLoaded` fires. `complete` only arrives after all subresources load.

Q: `const items = document.getElementsByTagName('li')` runs, then two more `<li>` elements are appended. What is `items.length`?
- [ ] The original count, because the collection is a snapshot
- [x] The original count plus two, because `HTMLCollection` is live
- [ ] Zero, because the collection is invalidated
- [ ] It throws, because the tree changed
> `getElementsBy*` methods return live collections that re-read the tree on each access. `querySelectorAll` is the one that returns a static snapshot.

Q: What happens if a script calls `document.write('<p>Hi</p>')` after the page's `load` event?
- [ ] A paragraph is appended to the end of the body
- [x] The current document is cleared and replaced with the written markup
- [ ] Nothing, because writing is only allowed during parsing
- [ ] It throws a `DOMException`
> After loading, `document.write` implicitly calls `document.open()`, which discards the existing document. This is one reason the method is avoided entirely.
```

## Practice

1. On any site, use the console to print `document.title`, `document.compatMode`, `document.forms.length` and `document.activeElement` after clicking into a text field.
2. Write a function that removes every element with class `ad` using `getElementsByClassName`, see it skip elements, then fix it two different ways.
3. Inject a script into a fully loaded page (`document.head.append(script)`) that uses only `DOMContentLoaded`, observe that it never runs its init, then switch it to `onReady`.

## Quick revision {#quick-revision}

- `document` = root node of the page's tree + page-level facts + node factory; `document.defaultView === window`.
- Structure: `documentElement`, `head`, `body` (null while `<head>` scripts run), `doctype`.
- Metadata: `title` (writable), `URL`, `referrer`, `characterSet`, `compatMode`, `cookie` (assign = set one cookie).
- State: `activeElement`, `hasFocus()`, `visibilityState`/`hidden` + `visibilitychange`, `readyState`.
- `forms`, `images`, `links`, `scripts`, `getElementsBy*` → live; `querySelectorAll` → static.
- Create with `createElement`, `createTextNode`, `createDocumentFragment` (empties itself on insert).
- Avoid `document.write` (wipes page after load) and setting `document.domain`.
- `readyState`: `loading` → `interactive` (parsed; then defer/module scripts; then `DOMContentLoaded`) → `complete` (then `load`).
- `async` scripts run whenever downloaded, unrelated to `DOMContentLoaded`.
- Init pattern: `readyState === 'loading'` ? listen for `DOMContentLoaded` : run now.

## Key takeaways {#key-takeaways}

- `document` is the gateway to the DOM and to page-level information such as title, focus, visibility and cookies.
- Know which collections are live; most iteration bugs come from forgetting it.
- Create content with DOM methods and `textContent`, not `document.write` or untrusted `innerHTML`.
- `readyState` and its two events tell you when the DOM exists and when everything has loaded.
- Initialisation code should check `readyState` so it works no matter when the script runs.
