---
summary: The critical rendering path is the chain of work a browser must finish before it can show the first pixels of a page — HTML to DOM, CSS to CSSOM, render tree, layout, paint and composite. You will learn to explain each step, say exactly what blocks it, and answer the interview question with a structured, accurate story.
difficulty: intermediate
minutes: 40
objectives:
  - Explain each stage of the critical rendering path and what it produces
  - Identify which resources are parser-blocking or render-blocking, and why
  - Compare classic, `defer`, `async` and `type="module"` scripts by when they run
  - Design changes that shorten the path for a slow first paint
  - Deliver a structured interview answer that goes from bytes to pixels
---

## Introduction

When you type a URL and press Enter, the browser receives a stream of bytes. Some time later you see a styled page. Everything that has to happen between "first byte of HTML arrives" and "first pixels on screen" is called the **critical rendering path (CRP)**. "Critical" means the work that *must* finish before the browser can render anything useful; work that can happen later (an image below the fold, an analytics script) is not on the path.

The question "Explain the critical rendering path" is one of the most common frontend interview prompts, because it tests whether you understand the browser as a machine rather than as a black box that React draws into. It is also practical: when a page shows a blank white screen for two seconds on a phone, the cause is almost always something sitting on this path — a large stylesheet, a synchronous script in the `<head>`, a web font, or a long chain of requests that each wait for the previous one.

This lesson walks the path from bytes to pixels, explains which resources block which stage and why the browser chose those rules, and ends with an interview answer you can give in about two minutes. The deeper mechanics of each stage live in [[b3-critical-rendering-path]], [[b3-render-tree]], [[b3-layout]] and [[b3-paint]]; this lesson pulls them into one coherent explanation.

## Before you start

- **HTML and CSS basics** — what elements, selectors and the `<head>` are.
- **The DOM** — the tree of objects JavaScript sees through `document`. See [[b3-dom-cssom-merge]] for how it meets CSS.
- **HTTP requests** — that every stylesheet, script and font is a separate fetch with its own latency. See [[b3-devtools-network]] for how to see them.

## The intuition

Think of a print shop that receives a manuscript one page at a time, plus a separate style guide. The shop can start reading the manuscript as soon as the first page arrives — it does not wait for the whole book. But it refuses to print anything until it has the complete style guide, because printing with half the rules would produce pages it would immediately have to reprint. And if the manuscript contains a note saying "stop and run this instruction before continuing", the reader has to stop, because the instruction might rewrite the following pages.

That is the critical rendering path in miniature. HTML is the manuscript, read **incrementally**. CSS is the style guide, needed **in full** before rendering. Synchronous JavaScript is the "stop and run this" note, which **pauses reading**. The analogy breaks in one place: a real browser keeps a second reader (the preload scanner) that skims ahead to order supplies early, which you will meet below.

## The stages from bytes to pixels

```mermaid title="The critical rendering path"
flowchart LR
  A["HTML bytes"] --> B["DOM"]
  C["CSS bytes"] --> D["CSSOM"]
  B --> E["Render tree"]
  D --> E
  E --> F["Layout"]
  F --> G["Paint"]
  G --> H["Composite"]
```

**1. Building the DOM.** The HTML parser turns bytes into characters (using the declared encoding), characters into tokens such as "start tag `div`", and tokens into nodes, which it links into the **Document Object Model (DOM)** tree. Parsing is incremental: the browser builds DOM from the first chunk of HTML while the rest is still downloading. This is why streaming HTML from the server (sending the `<head>` before the slow database query finishes) speeds up the first paint.

**2. Building the CSSOM.** Every stylesheet — `<link rel="stylesheet">`, `<style>` blocks, and the browser's own default styles — is parsed into the **CSS Object Model (CSSOM)**. Unlike HTML, CSS is not useful partially. A rule near the end of a file can override one near the start (the cascade), so the browser cannot know an element's final style until it has every stylesheet that applies. See [[b3-cssom]].

**3. Building the render tree.** The browser combines the DOM and CSSOM into the **render tree** (Chromium calls it the layout tree): one entry for each node that will actually be drawn, with its computed style. Nodes that produce no boxes are left out — `<head>`, `<script>`, and anything with `display: none`. An element with `visibility: hidden` *is* included, because it still takes up space. Pseudo-elements such as `::before` are included even though they are not in the DOM. This step is often called **style** or **recalculate style** in DevTools. See [[b3-render-tree]].

**4. Layout.** Now the browser knows what to draw and how it should look, but not where. **Layout** (called **reflow** in Firefox) computes the exact position and size of every box, starting from the viewport width and working through the tree: percentages become pixels, text is broken into lines, flex and grid tracks are sized. Change the viewport width and layout has to run again. See [[b3-layout]].

**5. Paint.** **Paint** records the drawing commands for each box — backgrounds, borders, text, shadows, images — in the right stacking order. In modern engines this produces display lists rather than pixels directly; turning them into pixels (rasterisation) often happens on other threads or the GPU. See [[b3-paint]].

**6. Composite.** Parts of the page may be painted into separate **layers** — for example an element with a running `transform` animation, a `<video>`, or a fixed header. The **compositor** stacks these layers in the right order and sends the final frame to the screen. Because compositing works on already-painted layers, it can move or fade a layer without repeating layout or paint, which is why `transform` and `opacity` animations are cheap. See [[b3-compositing]].

The first time this whole chain completes with visible content, the browser records metrics such as **First Contentful Paint (FCP)** — the first time any text or image is painted — and later **Largest Contentful Paint (LCP)**. See [[b3-first-paint-timing]].

> [!NOTE] The same pipeline runs after load
> These stages are not a one-off. Every time JavaScript changes the DOM or styles, the browser re-runs the parts of the pipeline the change affects. That is the subject of the next lesson, [[b3-interview-reflow-repaint]].

## What blocks the path, and why

Two different kinds of blocking matter, and interviewers like candidates who keep them apart.

**Render-blocking** means the browser will not paint the page until the resource is done. **Parser-blocking** means the HTML parser stops building the DOM until the resource is done.

### CSS is render-blocking

A stylesheet in the `<head>` blocks rendering until it has downloaded and been parsed. The reason is to avoid a **Flash of Unstyled Content (FOUC)**: if the browser painted the raw HTML and then the CSS arrived, the user would see the page jump from plain text to its real design. Browsers chose a short blank screen over a jarring flash.

CSS is *not* parser-blocking by itself — the parser keeps building DOM while the stylesheet downloads. But it interacts with scripts, as you will see next.

A stylesheet only blocks rendering if it can apply. `<link rel="stylesheet" href="print.css" media="print">` is downloaded at low priority and does not block the screen render, because the browser can tell from the media query that it does not apply now. See [[b3-render-blocking-css]].

### Classic scripts are parser-blocking

A plain `<script src="app.js">` without attributes stops the HTML parser. The browser must download and execute it before reading any more HTML. The reason is `document.write` and, more generally, that the script may change the DOM the parser is about to build. The browser cannot safely continue past code that might rewrite what comes next.

There is a second, less obvious rule: **a script waits for earlier stylesheets**. If a script follows a `<link rel="stylesheet">`, the browser does not run the script until that CSS is loaded, because the script might read styles (`getComputedStyle(el).width`) and must get correct answers. So a slow stylesheet followed by a script blocks parsing as well as rendering.

### The script attributes

| How the script is included | Blocks the parser? | When it runs | Order kept? |
|---|---|---|---|
| `<script src>` (classic) | Yes, while downloading and running | As soon as it is downloaded | Yes |
| `<script defer src>` | No | After parsing finishes, before `DOMContentLoaded` | Yes, in document order |
| `<script async src>` | No while downloading; parsing pauses while it runs | As soon as it is downloaded | No |
| `<script type="module" src>` | No | Like `defer` by default | Yes |
| `<script type="module" async src>` | No while downloading | As soon as it and its imports are ready | No |

`defer` is the right default for application code that needs the DOM: it downloads in parallel and runs in order once the document is parsed. `async` suits independent scripts such as analytics, where order does not matter. Inline classic scripts (`<script>…</script>` with no `src`) ignore `defer` and `async` and always run immediately.

### Fonts

Web fonts are discovered late: the browser only knows it needs `brand.woff2` after it has built the render tree and found text that uses that font. While the font downloads, browsers may hide the text (a **Flash of Invisible Text**, typically up to about three seconds by default). `font-display: swap` tells the browser to show a fallback font immediately and swap later. See [[b3-font-loading-render]].

## How it works internally: the preload scanner

If the parser stops at every classic script, how does a page with five scripts in the `<head>` not take five round trips? Browsers run a **preload scanner** (also called the speculative parser): while the main parser is blocked, a lightweight scanner reads ahead through the raw HTML and starts downloading the stylesheets, scripts and images it finds. The main parser is still blocked, but by the time it reaches the next script, that file has often already arrived.

The scanner can only find resources written in the HTML markup. A stylesheet added by JavaScript, an image set in CSS (`background-image`), a font referenced from CSS, or a module imported by another module are invisible to it. That is why `<link rel="preload" href="brand.woff2" as="font" crossorigin>` exists: it tells the browser about a critical resource it would otherwise discover late.

Where the work happens also matters. In Chromium, HTML parsing, style, layout and paint recording happen on the renderer process's **main thread** — the same thread that runs your JavaScript. Rasterisation and compositing happen on other threads. So a long JavaScript task during load directly delays the first paint. See [[b3-renderer-process]] and [[b3-compositor-thread]].

## Worked example: diagnosing a slow first paint

Here is a simplified `<head>` that loads slowly on mobile. It was not run in a browser for this lesson; the reasoning below follows the HTML specification's loading rules.

```html title="index.html (before)"
<head>
  <link rel="stylesheet" href="/css/everything.css">   <!-- 180 KB, all pages -->
  <script src="/js/vendor.js"></script>                <!-- 300 KB -->
  <script src="/js/app.js"></script>
  <link rel="stylesheet" href="https://fonts.example/css?family=Brand">
</head>
```

Walk through it the way the browser does.

1. The parser meets `everything.css`. Download starts; rendering is blocked until it is parsed.
2. The parser meets `vendor.js`, a classic script. It must stop. Worse, it cannot run the script until `everything.css` has loaded, because the script might query styles. The preload scanner has started downloading `vendor.js` and `app.js` in parallel, which helps.
3. `vendor.js` runs, then `app.js` runs. Only then does the parser continue.
4. The font stylesheet is on another origin, so it needs a new DNS lookup, TCP and TLS connection, and it is itself render-blocking. Once it arrives, the actual font file is requested — a second round trip discovered only now.

The **critical path length** is the number of sequential round trips: here, CSS (one), the font CSS on a new connection (one plus connection setup), and the font file (one more). The **critical bytes** are the 180 KB stylesheet plus the font CSS.

```html title="index.html (after)"
<head>
  <style>/* ~10 KB of critical CSS for above-the-fold content */</style>
  <link rel="preconnect" href="https://fonts.example" crossorigin>
  <link rel="preload" href="/fonts/brand.woff2" as="font" type="font/woff2" crossorigin>
  <link rel="stylesheet" href="/css/home.css">
  <script defer src="/js/vendor.js"></script>
  <script defer src="/js/app.js"></script>
</head>
```

Each change removes something specific from the path. Inlining **critical CSS** removes a round trip for the styles needed for the first screen; `home.css` is split per page so far fewer bytes block rendering. `defer` lets parsing continue while scripts download and keeps their order. `preconnect` starts the connection to the font origin early, and `preload` lets the font file download before the render tree discovers it. Self-hosting the font (as the preload does here) removes the extra origin entirely. See [[b3-critical-css]] and [[b3-above-fold-rendering]].

To measure rather than guess, record a page load in the Performance panel ([[b3-devtools-performance]]) and look for long gaps before FCP, the "Render blocking" flag on requests in the Network panel, and Lighthouse's "Eliminate render-blocking resources" audit.

```quiz
Q: A page has `<link rel="stylesheet" href="a.css">` followed by `<script src="b.js"></script>` in the head. `a.css` takes 2 seconds to download. What happens to HTML parsing?
- [ ] It continues; CSS never blocks the parser
- [x] It is effectively blocked, because `b.js` cannot run until `a.css` has loaded and the parser waits for `b.js`
- [ ] Only rendering is blocked; the script runs immediately
- [ ] The script is skipped
> CSS by itself blocks rendering, not parsing. But a classic script must wait for earlier stylesheets, because it may read computed styles, and the parser waits for the classic script. So the slow CSS indirectly stalls the parser too.

Q: Which element is left out of the render tree?
- [ ] An element with `visibility: hidden`
- [ ] An element with `opacity: 0`
- [x] An element with `display: none`
- [ ] A `::before` pseudo-element with `content: ""`
> `display: none` generates no box, so it is not in the render tree. `visibility: hidden` and `opacity: 0` elements still occupy layout space and are included; pseudo-elements with `content` produce boxes even though they are not DOM nodes.
```

## In real systems

Frameworks change *who* writes the HTML, not the path itself. A client-rendered single-page app ships an almost empty `<body>` and a large bundle: the first meaningful paint waits for the JavaScript to download, parse, execute and build the DOM. Server-side rendering and static generation put real HTML in the response so the path can paint content before the bundle runs; streaming SSR (for example React 18+'s `renderToPipeableStream` or Next.js App Router streaming) flushes the `<head>` and early content before slow data arrives. See [[b6-rendering-strategy]].

Build tools automate CRP work: they split CSS per route, add `defer` or `type="module"` to entry scripts, and can inline critical CSS. Content delivery networks reduce the round-trip time of each step, and HTTP/2 and HTTP/3 let many requests share one connection, which reduces (but does not remove) the cost of many small files.

## Trade-offs and alternatives

Inlining critical CSS saves a round trip but cannot be cached separately: every HTML response carries those bytes again. It pays off for first visits and pages served to many new users, less so for an app users open daily. Preloading helps only when the resource is truly needed early; preloading too much competes for bandwidth with what actually blocks rendering. `async` scripts start running as soon as they arrive, so they can interrupt parsing at unpredictable points and must not depend on each other. Removing all render-blocking CSS (for example loading everything asynchronously) usually causes a FOUC — the blocking rule exists for a reason, so the goal is to make the blocking CSS *small*, not absent.

## Common mistakes

> [!MISTAKE] "CSS blocks parsing"
> CSS blocks rendering. It blocks parsing only indirectly, when a classic script follows it. Saying the precise rule shows you understand why each rule exists.

**Putting `defer` on an inline script.** `defer` and `async` only apply to scripts with a `src` (modules are the exception: inline module scripts are deferred). An inline classic script runs immediately regardless.

**Assuming `async` keeps order.** Two `async` scripts run in whichever order they finish downloading. If `app.js` needs `vendor.js`, use `defer` on both.

**Treating `DOMContentLoaded` as "page painted".** `DOMContentLoaded` fires when the HTML is parsed and deferred scripts have run. The first paint may have happened earlier or later; the `load` event waits for images and other subresources as well.

**Forgetting `crossorigin` on font preloads.** Fonts are always fetched in CORS mode. A preload without `crossorigin` does not match the real request, so the font downloads twice.

## Interview perspective

> [!INTERVIEW] A two-minute answer
> "The browser parses HTML incrementally into the DOM and CSS into the CSSOM. CSS is render-blocking because the cascade means partial CSS gives wrong styles. Classic scripts are parser-blocking because they can change the document, and they wait for earlier stylesheets. DOM and CSSOM combine into the render tree of visible nodes; layout computes geometry; paint records draw commands; the compositor combines layers into a frame. To speed up first paint I reduce critical bytes, round trips and blocking resources: inline critical CSS, `defer` scripts, preload late-discovered fonts, and stream server HTML."

Follow-ups to expect:

- **Why is CSS render-blocking but images are not?** An image arriving late only fills in a box; missing CSS would change the whole layout and cause a flash of unstyled content.
- **`defer` vs `async`?** Both download in parallel; `defer` runs in order after parsing, `async` runs on arrival in any order.
- **What does the preload scanner do, and what can it not see?** It fetches resources found in markup while the parser is blocked; it cannot see resources referenced from CSS or injected by JavaScript.
- **How would you measure the CRP?** Performance panel, FCP/LCP, Lighthouse, and the Network panel's waterfall to count sequential round trips.

## Practice

1. Take any page you work on, open the Network panel, and list every request that starts before FCP. Mark each as render-blocking, parser-blocking or neither.
2. Rewrite a `<head>` with three classic scripts that depend on each other so that none blocks the parser and their order is kept.
3. Explain why moving a `<script>` from the `<head>` to the end of `<body>` used to be standard advice, and what `defer` does better.
4. A hero image is set as a CSS `background-image` and LCP is slow. Explain why, and give two fixes.

## Quick revision {#quick-revision}

- CRP: HTML → DOM, CSS → CSSOM, render tree (style), layout, paint, composite.
- HTML is parsed incrementally; CSS must be complete before rendering (cascade).
- CSS is render-blocking; classic scripts are parser-blocking and wait for earlier CSS.
- `defer`: parallel download, runs in order after parsing. `async`: runs on arrival, no order. Modules defer by default.
- `display: none` is not in the render tree; `visibility: hidden` is.
- Preload scanner fetches markup resources early; use `preload` for fonts and CSS-referenced assets.
- Optimise three things: number of critical resources, critical bytes, critical path length (round trips).
- Media-query-mismatched stylesheets (`media="print"`) do not block rendering.

## Key takeaways {#key-takeaways}

- The critical rendering path is everything that must finish before the first useful paint.
- CSS blocks rendering to avoid a flash of unstyled content; synchronous scripts block parsing because they may change the document.
- `defer` is the safe default for application scripts; `async` is for independent ones.
- The preload scanner hides some latency, but anything discovered late — fonts, CSS backgrounds, injected scripts — lengthens the path.
- Speeding up first paint means fewer, smaller blocking resources and fewer sequential round trips, verified with DevTools rather than guessed.
