---
summary: Stylesheets decide when a page can first appear, because browsers will not paint until the CSS that applies to the page has arrived. You will learn why CSS is render-blocking, how it also delays scripts, and how the media attribute and loading patterns let you ship only the CSS a page needs up front.
difficulty: intermediate
minutes: 40
objectives:
  - Explain why browsers block rendering on stylesheets and what a flash of unstyled content is
  - Distinguish render-blocking from parser-blocking, and trace how CSS delays classic scripts
  - Use the media attribute to make stylesheets non-blocking when they do not apply
  - Compare loading patterns — link, @import, inline critical CSS, preload, print-media swap — and choose one
  - Diagnose a slow first paint caused by CSS
---

## Introduction

You can put a fast server, a small HTML file and lazily loaded JavaScript in front of a user and still show them a white screen for two seconds. The usual culprit is CSS. When a browser finds `<link rel="stylesheet">` in the `<head>`, it will not paint the page until that stylesheet has downloaded and been parsed. That behaviour is called **render-blocking**, and it is deliberate.

This lesson explains what the browser does with a stylesheet from the moment it sees the tag, why it refuses to paint early, how CSS reaches into script execution, and the tools you have to control all of this: the `media` attribute, critical CSS, preloading and a few attributes newer than most tutorials. The two nested ideas — [[b3-render-blocking-css|render-blocking CSS]] and [[b3-css-media-queries-loading|the media attribute]] — are where most practical wins come from.

## Before you start

- **HTML parsing** and how classic scripts block it. See [[b3-html-parsing]].
- **The CSSOM** — the browser's object model of parsed style rules. See [[b3-cssom]].
- **The critical rendering path** — DOM + CSSOM → render tree → layout → paint. See [[b3-critical-rendering-path]].
- **Media queries** in CSS (`@media (min-width: 800px)`) at a basic level.

## The intuition

A stage crew is building a set while the audience waits behind a curtain. The crew can start placing furniture (building the DOM) as soon as the trucks arrive, but the director refuses to open the curtain until the lighting plan (the CSS) is in hand. Opening early would show the set in harsh work lights and then abruptly change everything — confusing and ugly. So the curtain stays closed until lighting is ready, even though furniture is already in place.

The analogy has a limit: the director does not wait for *every* lighting plan, only the ones that apply to tonight's show. A plan marked "for print" or "for screens wider than 2000 pixels" does not hold the curtain. That is exactly what the `media` attribute expresses.

## What happens to a stylesheet

1. The parser (or the [[b3-preload-scanner]], usually earlier) sees `<link rel="stylesheet" href="app.css">` and starts a request. Matching stylesheets in `<head>` get the highest network priority.
2. The parser **continues** building the DOM. A stylesheet is not parser-blocking.
3. When the file arrives, the CSS parser turns it into rules and adds them to the CSSOM. Any `@import` inside it triggers further requests, discovered only now.
4. Once all render-blocking stylesheets are in, the browser can compute styles, lay out and paint.
5. Meanwhile, any classic script after the stylesheet waits to execute until the stylesheet has loaded.

```mermaid title="A stylesheet's two blocking effects"
flowchart TD
  L["link rel=stylesheet in head"] --> R["First render waits (render-blocking)"]
  L --> S["Later classic scripts wait to execute"]
  S --> P["Parser waits for those scripts"]
  R --> F["First paint after CSSOM is ready"]
```

## Render-Blocking CSS {#b3-render-blocking-css}

**Render-blocking CSS** is a stylesheet that the browser must download and parse before it will render the page for the first time. By default, every stylesheet linked in the `<head>` whose media matches the current environment is render-blocking. The browser keeps building the DOM in the meantime, but nothing is painted.

### Why browsers block on CSS

The alternative is called a **flash of unstyled content (FOUC)**: the browser paints raw HTML with default styles, then repaints when the CSS arrives. Text jumps from Times New Roman to the brand font, navigation lists change from bullet points to horizontal bars, content shifts down by hundreds of pixels. Old browsers did this, and it looked broken. Painting work that will be thrown away also wastes CPU and causes layout shifts that hurt [[b3-cls|Cumulative Layout Shift]].

CSS is also unusual in that **any rule can affect any element**. A rule at the end of the file can hide the header or change every font size. Unlike HTML, where the first kilobytes produce the first elements, there is no "first part" of a stylesheet that can be safely applied alone. So the browser waits for the whole file.

### CSS also blocks scripts

As covered in [[b3-parser-blocking]], a classic script can read computed styles (`getComputedStyle`, `offsetHeight`), so the browser delays executing it until earlier stylesheets have loaded. This is **script-blocking**, and it is why a slow stylesheet can freeze the HTML parser even though stylesheets alone never block parsing. Defer and module scripts run after parsing, and by then the stylesheet has normally loaded; async scripts are not delayed by stylesheets.

### Stylesheets in the body

A `<link rel="stylesheet">` placed inside `<body>` behaves differently in modern Chromium (since around version 69, 2018): it blocks rendering of the content *after* it, but content before it can already be painted. Other engines handle in-body stylesheets in broadly similar ways, but the details differ, so test rather than assume. This enables a progressive pattern — each section's CSS placed right before the section — though it is rarely used outside of streaming server-rendered pages, and it can cause layout shifts if later CSS affects earlier content.

### Measuring the cost

A stylesheet's cost to first render is roughly: time to discover it + network round trip(s) + download + parse. With a 100 ms round trip, a stylesheet on a third-party domain costs DNS + TCP + TLS (often three round trips) before the first byte. `@import` adds at least one more round trip per level, because the imported file is only discovered after the importing file has been downloaded and parsed:

| Pattern | Requests before first paint is possible |
|---|---|
| One `<link>` | 1 round trip (in parallel with other discovered resources) |
| `<link>` to `a.css`, which `@import`s `b.css` | 2 sequential round trips |
| `<link>` + inline critical CSS, rest loaded non-blocking | 0 extra; paint as soon as HTML arrives |

In DevTools, the Network panel's waterfall shows render-blocking requests; Chromium's Performance panel marks them as render-blocking in the request details, and Lighthouse lists them under "Eliminate render-blocking resources". These tools were not run for this lesson.

### Reducing render-blocking CSS

- **Ship less CSS.** Remove unused rules (coverage tools show them); split per route so each page links what it uses.
- **Inline critical CSS.** Put the rules for above-the-fold content in a `<style>` in the `<head>`, so the first paint needs no extra request, and load the full stylesheet non-blocking. See [[b3-critical-css]].
- **Avoid `@import`** in stylesheets on the critical path; use multiple `<link>` tags, which download in parallel.
- **Self-host or preconnect** for third-party CSS such as font services, to remove connection setup from the critical path. See [[b3-preconnect]].
- **Use `media`** so that stylesheets which do not apply now stop blocking (next section).

Chromium (version 105 and later) also supports an explicit `blocking="render"` attribute on `<link>`, `<script>` and `<style>`, which makes an element render-blocking on purpose — for example, a script that must run before first paint to avoid flicker. Other browsers had not shipped it at the time of writing, so treat it as progressive enhancement.

## media Attribute & Conditional CSS {#b3-css-media-queries-loading}

The **`media` attribute** on `<link rel="stylesheet">` holds a media query that says when the stylesheet applies. The browser **still downloads every stylesheet**, but only stylesheets whose media query matches *right now* are render-blocking. Non-matching ones are fetched at a low priority and applied if the query later starts to match (for example, when the user rotates a phone or prints the page).

```html title="conditional.html"
<link rel="stylesheet" href="base.css">                               <!-- blocks -->
<link rel="stylesheet" href="print.css" media="print">                <!-- does not -->
<link rel="stylesheet" href="wide.css" media="(min-width: 1200px)">   <!-- blocks on wide screens only -->
<link rel="stylesheet" href="dark.css" media="(prefers-color-scheme: dark)">
```

On a phone in light mode, only `base.css` blocks the first render. On a large desktop monitor in dark mode, `base.css`, `wide.css` and `dark.css` block. `print.css` never blocks on screen. All four are downloaded either way.

### Why download non-matching stylesheets at all?

Because the environment can change at any moment. If the browser skipped `print.css`, pressing Ctrl+P would have to wait for a network request before the print preview appears; if it skipped `wide.css`, resizing a window would show unstyled content. Fetching at low priority keeps them ready without delaying what the user needs now.

### Is it better than `@media` inside one file?

Writing `@media print { … }` inside `app.css` is equivalent for styling, but the whole file — print rules included — is render-blocking, because the browser must download all of it to get the screen rules. Splitting large, rarely applicable sections into separate files with `media` makes them non-blocking. Splitting small sections is usually not worth the extra request; measure before doing it.

### The print-media swap pattern

A widely used technique loads a full stylesheet without blocking render, by declaring it for `print` and switching it to `all` once loaded:

```html title="async-css.html"
<style>
  /* Critical, above-the-fold rules inlined here */
  header { display: flex; height: 64px; }
</style>
<link rel="stylesheet" href="/css/full.css" media="print" onload="this.media='all'">
<noscript><link rel="stylesheet" href="/css/full.css"></noscript>
```

`media="print"` makes the request non-blocking and low priority. When it finishes, the `onload` handler changes `media` to `all`, so the rules apply to the screen. The `<noscript>` fallback covers users without JavaScript. The trade-off: low priority means the full CSS can arrive later than with a normal link, and content not covered by the inlined rules can flash unstyled. An alternative is `<link rel="preload" as="style" href="full.css" onload="this.rel='stylesheet'">`, which fetches at high priority but still does not block rendering. Both rely on an inline event handler, which a strict Content Security Policy may forbid.

### Media queries and `matchMedia`

The same queries are available to JavaScript through `window.matchMedia('(min-width: 1200px)')`, which returns an object with `matches` and a `change` event. That is the tool for code that must react when a conditional stylesheet starts or stops applying. Note that a `<link>`'s media is evaluated against the viewport, so in a page that sets `<meta name="viewport" content="width=device-width">` a phone's width is its CSS width (for example 390px), not its physical pixel count.

## Other loading details

- **`disabled`**: `<link rel="stylesheet" disabled>` is not applied. In current browsers it is also not fetched until enabled, which makes it useful for alternate themes.
- **`<style>` elements** are parsed immediately with no network cost, but they bloat the HTML and are not cached separately.
- **`@import` inside `<style>`** still triggers a network request and blocks like a linked stylesheet.
- **Fonts** referenced from CSS are a separate story: they are only requested once CSS is parsed and text needs them, and they can delay text painting. See [[b3-font-loading-render]].
- **JavaScript-inserted stylesheets** (`document.head.append(link)`) do not block the initial render if they are added after it, which means the page may flash unstyled when they apply.

## In real systems

Build tools handle much of this. Vite and webpack extract CSS into files linked in the `<head>`, one per entry or route. Frameworks such as Next.js inline or link route-level CSS in server-rendered HTML. Critical-CSS tools (Critters, Penthouse) compute above-the-fold rules at build time and inline them. Design systems with large stylesheets often split them by media (print, high-contrast) or by feature, and CSS-in-JS libraries that inject styles at runtime trade render-blocking for main-thread work and must be server-rendered to avoid a flash of unstyled content.

## Trade-offs and alternatives

| Approach | First render | Risk |
|---|---|---|
| One linked stylesheet | Waits for the whole file | Simple; slow if the file is big |
| Inline critical + async rest | Fast | Build complexity; flashes if critical set is wrong |
| `media` split | Fast for non-matching parts | More requests; only helps for genuinely conditional CSS |
| Runtime CSS-in-JS | Waits for JavaScript | Main-thread cost; FOUC without SSR |

Blocking is not the enemy; showing unstyled content is worse. The goal is to block on as little CSS as possible, not on none.

## Common mistakes

> [!MISTAKE] Believing media="print" stops the download
> It only stops the stylesheet from blocking rendering. The file is still fetched, at low priority. To avoid downloading, do not include the link or use `disabled`.

- **Chaining `@import`.** Each level adds a sequential round trip before the first paint.
- **Putting a large inline script after the stylesheet.** It waits for the stylesheet and holds the parser.
- **Async-loading all CSS.** Without inlined critical rules, the page renders unstyled and then jumps.
- **Using `media` for queries that almost always match**, such as `screen`. It changes nothing.

## Interview perspective

**"Is CSS render-blocking or parser-blocking?"** Render-blocking. It is not parser-blocking, but it blocks execution of later classic scripts, which do block the parser. Mention FOUC as the reason for blocking.

**"How would you speed up first paint for a CSS-heavy site?"** Inline critical CSS, load the rest non-blocking, remove unused CSS, avoid `@import`, use `media` for conditional sheets, preconnect or self-host third-party CSS, and verify with the Performance panel and First Contentful Paint (see [[b3-first-paint-timing]]).

**"Does the browser download a stylesheet whose media does not match?"** Yes, at low priority, so it is ready if the media starts matching.

## Practice

1. For a phone in portrait mode, list which of these block rendering: `media="all"`, `media="print"`, `media="(orientation: landscape)"`, `media="(max-width: 600px)"`.
2. Convert a page that uses `@import` for three files into parallel `<link>` tags, and explain the saving.
3. Implement the print-media swap for a non-critical stylesheet and explain what the user sees on a slow connection.

```quiz
Q: A page in a desktop browser links `<link rel="stylesheet" href="p.css" media="print">`. What does the browser do with p.css?
- [ ] Ignores it until the user prints
- [x] Downloads it at low priority without blocking rendering
- [ ] Downloads it and blocks rendering until it arrives
- [ ] Downloads it but never applies it on screen or in print
> Non-matching stylesheets are still fetched so they are ready if the media changes, but they do not block the first render. Skipping the download would make printing wait on the network.
```

```quiz
Q: Why can a stylesheet delay DOM construction even though it is not parser-blocking?
- [ ] The CSS parser and HTML parser share a single thread lock
- [ ] Browsers parse CSS before HTML
- [x] A classic script after it waits for it, and the parser waits for that script
- [ ] The preload scanner stops when it sees a stylesheet
> Scripts may read computed styles, so they must not run until earlier CSS is in. Because classic scripts block the parser, the stylesheet ends up blocking parsing indirectly.
```

```quiz
Q: What is the main reason browsers block rendering on CSS?
- [ ] CSS files are always larger than HTML
- [x] To avoid painting unstyled content and then re-painting, which looks broken and shifts layout
- [ ] Because the CSS parser runs on the network thread
- [ ] Because JavaScript cannot run until all CSS has loaded
> The goal is to avoid a flash of unstyled content and wasted rendering work. Any rule can change any element, so there is no safe partial stylesheet to apply early.
```

## Quick revision {#quick-revision}

- Stylesheets in `<head>` with matching media are render-blocking, not parser-blocking.
- Reason: avoid FOUC; any rule can affect any element.
- CSS blocks execution of later classic scripts → indirectly blocks the parser.
- `@import` adds sequential round trips; prefer parallel `<link>`s.
- `media` that does not match → still downloaded, low priority, not render-blocking.
- Patterns: inline critical CSS, print-media swap with `onload`, `preload` + `onload`, `<noscript>` fallback.
- In-body `<link>` blocks only content after it in modern browsers.
- `blocking="render"` (Chromium 105+) makes something render-blocking on purpose.

## Key takeaways {#key-takeaways}

- The browser will not paint until the matching CSS has arrived, by design.
- CSS's cost is discovery plus round trips plus download, multiplied by `@import` chains.
- The `media` attribute turns conditional stylesheets into non-blocking downloads.
- Inline the CSS the first screen needs and load the rest without blocking.
- Keep scripts that do not need styles above stylesheets, or make them defer.
