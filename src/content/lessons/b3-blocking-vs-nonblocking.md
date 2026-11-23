---
summary: Some resources stop the browser from painting or from parsing HTML until they arrive; others load in the background. You will learn exactly which resources are render-blocking or parser-blocking, why the browser treats them that way, and the attributes that move a resource from one group to the other.
difficulty: intermediate
minutes: 40
objectives:
  - Distinguish render-blocking from parser-blocking resources and explain why each kind of blocking exists
  - Classify stylesheets, scripts, fonts, images and iframes by how they affect first paint
  - Use media, async, defer, type="module" and blocking="render" to control blocking
  - Predict the first-paint time of a page from its resources and their blocking behaviour
  - Diagnose render-blocking requests with DevTools and Lighthouse
---

## Introduction

A browser loading a page is downloading many files at once, but it does not treat them equally. For some files it says, "I will not show the user anything until this arrives." For others it says, "I will carry on and use this whenever it turns up." The first group are **blocking resources**; the second are **non-blocking**. Which group a file falls into decides how long the user stares at a blank screen.

There are two different kinds of blocking, and confusing them is the root of many bad optimisations. A **render-blocking** resource stops the browser from *painting*. A **parser-blocking** resource stops the browser from *building the DOM*. Stylesheets are the classic render-blocking resource; classic scripts are the classic parser-blocking one. This lesson explains both, lists how each resource type behaves, and shows how a handful of HTML attributes let you choose the behaviour you want.

## Before you start

- **The critical rendering path** — the stages from HTML to pixels, and why CSS must be complete before paint. See [[b3-critical-rendering-path]].
- **HTML parsing** — that the parser builds the DOM incrementally. See [[b3-html-parsing]].
- **Script loading basics** — what a `<script>` element does when the parser reaches it. See [[b3-script-loading]].

## The intuition

A restaurant kitchen sends a plate out only when everything on it is ready. The sauce is "render-blocking": without it, the dish is wrong, so the plate waits. The garnish is not: if it is late, the plate goes out and the garnish is added at the table. A different problem is a chef who stops chopping vegetables every time the phone rings, because the caller might change the order. That is "parser-blocking": not the plate waiting, but the preparation itself stopping.

## Render-blocking resources

A **render-blocking** resource is one the browser must have before it paints the first frame. The HTML specification lets the document be "render-blocked" by certain elements, and while any of them is pending the browser does not update the rendering.

By default, these are render-blocking:

- **Stylesheets** in `<head>` — `<link rel="stylesheet">` and `<style>` elements — whose `media` matches the current environment. The reason, covered in [[b3-cssom]], is that a later CSS rule can change anything, and painting early would show a wrong frame that then jumps.
- **Classic scripts in `<head>`**, indirectly: they block the parser (below), and the parser has not reached `<body>`, so there is nothing to render yet.
- **Elements marked `blocking="render"`.** This attribute, supported in Chromium since version 105, lets a `<script>`, `<style>` or `<link rel="stylesheet">` declare itself render-blocking even when it would not otherwise be — for example, an `async` script that sets up an A/B test, where showing the unmodified page first would cause a flash.

Stylesheets inside `<body>` behave in a middle way in current browsers: content *after* the `<link>` is not rendered until the stylesheet loads, while content before it can be. This lets you attach a component's stylesheet just before the component.

## Parser-blocking resources

A **parser-blocking** resource stops the HTML parser itself. The DOM stops growing at that point until the resource has been handled.

The only common parser-blocking resource is a **classic script without `async` or `defer`** — `<script src="app.js"></script>` or an inline `<script>`. The parser must stop because the script might call `document.write()`, which inserts new HTML into the stream at the parser's current position. The parser cannot know what comes next until the script has run.

A parser-blocking script is also affected by CSS. Since a script might ask for computed styles or layout sizes, the browser makes it wait until every stylesheet *before* it has loaded. So a slow stylesheet followed by an inline script stops the parser too, even though stylesheets themselves do not block parsing. See [[b3-parser-blocking]].

## Non-blocking resources

Most resources do not block anything:

| Resource | Blocks render? | Blocks parser? | Notes |
|---|---|---|---|
| `<link rel="stylesheet">` with non-matching `media` | No | No | Still downloaded, at low priority |
| `<script async>` | No | No (runs whenever it arrives, pausing parsing briefly while it executes) | Order not guaranteed |
| `<script defer>` | No | No | Runs after parsing, in document order, before `DOMContentLoaded` |
| `<script type="module">` | No | No | Deferred by default; `async` also allowed |
| `<img>`, `<video>`, `<iframe>` | No | No | Fill in when ready; may cause layout shift without dimensions |
| Web fonts (`@font-face`) | No (but text may be invisible) | No | See [[b3-font-loading-render]] |
| `fetch()` and other script-initiated requests | No | No | Only as slow as the code waiting on them |
| `<link rel="preload">` | No | No | Downloads early; does not apply anything by itself |

Fonts deserve a note. A web font does not block the first frame, but while it loads the browser may draw the text invisibly. To a user, a page with invisible headings looks just as unfinished as a blank one, so fonts behave like a soft form of render blocking.

## How it works internally

The parser and the network work in parallel. As the parser walks the HTML, every stylesheet, script and image it meets is requested immediately. When the parser stops at a blocking script, the **preload scanner** keeps reading ahead through the raw HTML and requests the resources it finds there ([[b3-preload-scanner]]), so a blocking script does not serialise every download behind it.

Browsers also assign **fetch priorities**. In Chromium, render-blocking stylesheets get the highest priority, scripts in `<head>` get high priority, images start low (with images found to be in the viewport raised later), and `async` scripts get low priority. You can adjust this with the `fetchpriority` attribute ([[b3-resource-priority]]).

The browser paints the first frame as soon as two conditions hold: no render-blocking resource is pending, and there is DOM to render. So the time to first paint is roughly the **later** of "enough HTML parsed" and "the slowest render-blocking resource finished". The model below expresses exactly that rule.

```js title="first-paint.js"
// When can the first frame be painted? Each resource has a download time (ms)
// and a flag saying whether it blocks rendering.
function firstPaint(resources, htmlParsedAt) {
  const blockers = resources.filter((r) => r.blocksRender);
  const waitFor = Math.max(htmlParsedAt, ...blockers.map((r) => r.doneAt));
  const culprit = blockers.find((r) => r.doneAt === waitFor);
  return `${waitFor} ms (${culprit ? 'waiting on ' + culprit.name : 'HTML only'})`;
}

const page = [
  { name: 'app.css', doneAt: 420, blocksRender: true },
  { name: 'print.css', doneAt: 900, blocksRender: false }, // media="print"
  { name: 'hero.webp', doneAt: 700, blocksRender: false },
  { name: 'analytics.js (async)', doneAt: 1200, blocksRender: false },
];
console.log('as shipped:      ', firstPaint(page, 150));

// Inline the critical CSS and load app.css without blocking.
const tuned = page.map((r) => (r.name === 'app.css' ? { ...r, blocksRender: false } : r));
console.log('critical inlined:', firstPaint(tuned, 160));

// A forgotten media query: print.css now applies to screen too.
const broken = page.map((r) => (r.name === 'print.css' ? { ...r, blocksRender: true } : r));
console.log('media removed:   ', firstPaint(broken, 150));
```

```output
as shipped:       420 ms (waiting on app.css)
critical inlined: 160 ms (HTML only)
media removed:    900 ms (waiting on print.css)
```

The numbers are invented, but the lesson is real. The hero image and the analytics script, though slower than everything else, have no effect on first paint, because they do not block. Inlining critical CSS (and making the HTML 10 ms slower to parse) moves first paint to the HTML alone. And removing one `media` attribute makes the print stylesheet — which never affects a screen — the slowest thing on the critical path.

## Controlling blocking with attributes

The attributes that move a resource between groups:

```html title="head.html"
<head>
  <!-- Render-blocking: needed for the first frame -->
  <link rel="stylesheet" href="/core.css">

  <!-- Not blocking: applies only when printing or on wide screens -->
  <link rel="stylesheet" href="/print.css" media="print">
  <link rel="stylesheet" href="/wide.css" media="(min-width: 1200px)">

  <!-- Not parser-blocking: runs after parsing, in order -->
  <script src="/app.js" defer></script>
  <script type="module" src="/widgets.js"></script>

  <!-- Not blocking, runs as soon as it arrives, order not guaranteed -->
  <script src="https://example.com/analytics.js" async></script>

  <!-- Opt in to render-blocking (Chromium 105+): avoid a flash of the
       unmodified page while the experiment script loads -->
  <script src="/experiment.js" async blocking="render"></script>
</head>
```

`media` is evaluated against the current environment, and the browser re-evaluates it: if the window is resized to 1200 pixels wide, `wide.css` starts to apply. A stylesheet with non-matching `media` is downloaded at low priority so it is ready if needed.

Choose between `defer` and `async` by dependencies. Scripts that depend on each other or on the DOM — your app bundle — use `defer` (or `type="module"`). Independent scripts that should run as soon as possible and touch nothing else — analytics, error reporting — use `async`. The details are in [[b3-script-defer]] and [[b3-script-async]].

## In real systems

Lighthouse and Chrome DevTools both list render-blocking requests. In the DevTools Performance panel, hovering a request in the network track shows whether it was render-blocking, and Lighthouse's render-blocking insight estimates the time saved by removing each one. The usual fixes, in order of impact, are: add `defer` to head scripts, add `media` to stylesheets that do not apply to the initial screen, move non-critical CSS out of the critical path with [[b3-critical-css]], and remove third-party scripts that are loaded synchronously.

Third-party tags are a common culprit. A synchronous tag-manager or A/B-testing script in `<head>` makes every page's first paint depend on another company's server. Many vendors provide an async snippet; when they do not, weigh the flash of unmodified content against the delay for every user.

## Trade-offs and alternatives

Making everything non-blocking is not automatically better. Removing a stylesheet from the critical path without inlining what it styles produces a **Flash of Unstyled Content**: the browser paints raw HTML and then restyles it, which is jarring and causes layout shift ([[b3-cls]]). Making a script `async` when it depends on another script introduces race conditions that only show up on fast or slow networks. The goal is to block on exactly what the first frame needs — no more, no less.

## Common mistakes

> [!MISTAKE] Treating render-blocking and parser-blocking as the same thing
> A stylesheet does not stop the parser; a classic script does not stop painting what is already parsed. Fixes differ: `media` and critical CSS for the first, `defer` and `async` for the second.

**Putting `async` on scripts that depend on each other.** `async` scripts run in whatever order they arrive. Use `defer` to keep document order.

**Moving all scripts to the end of `<body>`.** This was the standard advice before `defer` was reliable. It stops the scripts blocking the parser, but the browser cannot start downloading them until the parser reaches them (the preload scanner helps, but not always). `defer` in `<head>` starts the download immediately.

**Loading a stylesheet with JavaScript to make it non-blocking.** It works, but the preload scanner cannot see it, so the download starts late, and the page flashes unstyled. Prefer critical CSS with a preloaded full stylesheet.

**Assuming `preload` makes something render-blocking or applies it.** `<link rel="preload" as="style">` only downloads the file; it is not applied until a matching `<link rel="stylesheet">` uses it.

## Interview perspective

**"Which resources block rendering?"** Stylesheets that apply to the current media, and anything that holds up parsing before `<body>` (classic scripts in `<head>`). Images, async and deferred scripts, and non-matching stylesheets do not.

**"What is the difference between `async` and `defer`?"** Both download in parallel without blocking the parser. `async` runs as soon as the file arrives, in any order; `defer` runs after parsing finishes, in document order, before `DOMContentLoaded`.

> [!INTERVIEW] Follow-up: can CSS delay `DOMContentLoaded`?
> Yes, indirectly. If a parser-blocking or deferred script follows a slow stylesheet, the script waits for the stylesheet, and `DOMContentLoaded` waits for the script. A page with no scripts fires `DOMContentLoaded` without waiting for CSS.

## Practice

1. Classify each resource as render-blocking, parser-blocking, both or neither: `<link rel="stylesheet" href="a.css">`, `<link rel="stylesheet" href="b.css" media="(orientation: portrait)">` on a landscape laptop, `<script src="c.js">` in `<head>`, `<script src="d.js" defer>`, `<img src="e.png">`.
2. Change the model above so that `analytics.js` is loaded synchronously in `<head>`. What new rule must the model express?
3. A page uses a client-side A/B testing script. Explain the trade-off between loading it `async` and adding `blocking="render"`.

```quiz
Q: Which resource stops the HTML parser until it has been fetched and run?
- [ ] `<link rel="stylesheet" href="main.css">`
- [x] `<script src="main.js"></script>` in `<head>`
- [ ] `<script src="main.js" defer></script>`
- [ ] `<img src="hero.jpg">`
> A classic script without `async` or `defer` might call `document.write`, so the parser must wait for it. Stylesheets block rendering, not parsing; `defer` scripts download in parallel and run after parsing; images block nothing.
```

```quiz
Q: A `<link rel="stylesheet" href="print.css" media="print">` sits in `<head>`. What does the browser do with it on a normal screen?
- [ ] Ignores it and never downloads it
- [ ] Downloads it and delays first paint until it arrives
- [x] Downloads it at low priority without blocking rendering
- [ ] Downloads it only when the user prints
> The browser fetches non-matching stylesheets so they are ready if the media changes, but it does not block rendering on them. Never downloading would make printing (or a resize into a matching query) wait on the network.
```

```quiz
Q: Two scripts must run in order, and neither should block parsing. Which attribute should both use?
- [ ] `async`
- [x] `defer`
- [ ] `blocking="render"`
- [ ] No attribute
> `defer` keeps document order and runs after parsing. `async` runs scripts as they arrive, in any order. `blocking="render"` adds blocking rather than removing it, and no attribute makes both scripts parser-blocking.
```

## Quick revision {#quick-revision}

- **Render-blocking**: browser will not paint until it arrives. Default: stylesheets with matching `media`; anything with `blocking="render"` (Chromium 105+).
- **Parser-blocking**: DOM construction stops. Default: classic scripts without `async`/`defer` (because of `document.write`). They also wait for earlier stylesheets.
- Non-blocking: non-matching `media` CSS (low priority), `async`, `defer`, `type="module"`, images, iframes, fonts (but text may be invisible), `fetch`, `preload`.
- First paint ≈ max(HTML parsed enough, slowest render-blocking resource).
- `defer` = parallel download, run after parse in order; `async` = run on arrival, any order.
- Body stylesheets block rendering of content after them.
- Over-unblocking CSS causes FOUC and layout shift.

## Key takeaways {#key-takeaways}

- Render-blocking delays painting; parser-blocking delays DOM construction. They have different fixes.
- Stylesheets are render-blocking because a partial CSSOM would paint a wrong frame.
- Classic scripts are parser-blocking because they might write into the document.
- `media`, `defer`, `async`, `type="module"` and `blocking="render"` move resources between groups.
- Block on exactly what the first frame needs; anything less causes flashes, anything more costs time.
