---
summary: Critical CSS extraction finds the small set of styles needed to render the first screen of a page, inlines them in the HTML, and loads the rest of the stylesheet without blocking. You will learn why it speeds up first paint, how to do it by hand and with tools, and the costs that make it the wrong choice for some sites.
difficulty: intermediate
minutes: 35
objectives:
  - Explain how inlining critical CSS removes a round trip from the critical rendering path
  - Identify which rules belong in critical CSS for a given page and viewport
  - Load the remaining stylesheet without blocking rendering and without a flash of unstyled content
  - Configure an automated extraction step in a build and verify its output
  - Decide when critical CSS is worth its caching and maintenance costs
---

## Introduction

A typical site ships one stylesheet of 50 to 200 KB covering every page, every component and every breakpoint. On any one page load, the first screen uses a small fraction of it — the header, the hero, the first few cards. But because stylesheets are render-blocking ([[b3-blocking-vs-nonblocking]]), the browser waits for *all* of it before painting *anything*.

**Critical CSS** is the subset of rules needed to render the content visible in the first viewport. **Critical CSS extraction** is the process of finding that subset, putting it in a `<style>` block in the HTML, and loading the full stylesheet in a way that does not block rendering. The result: the browser can paint the first screen as soon as the HTML arrives, without a second round trip for CSS.

It is one of the oldest loading optimisations, and still one of the most effective on slow connections. It also has real costs, and modern alternatives such as per-route CSS splitting sometimes give most of the benefit with less complexity.

## Before you start

- **The CSSOM and render-blocking CSS** — why the browser waits for stylesheets before painting. See [[b3-cssom]].
- **Blocking versus non-blocking resources** — and how `media` and `preload` change that. See [[b3-blocking-vs-nonblocking]].
- **Above-the-fold rendering** — the idea of prioritising the first viewport. See [[b3-above-fold-rendering]].

## The intuition

Before a shop opens, staff stock the front display with a few of the best-selling items from the warehouse, so customers can start shopping the moment the doors open. The rest of the stock arrives from the warehouse later. Critical CSS is the front display: a small amount carried in with the HTML. The full stylesheet is the warehouse delivery. The analogy has one important limit: if the front display is missing something a customer walks past in the first seconds, the page shows that element unstyled until the delivery arrives.

## Why it helps: round trips

Without critical CSS, loading the first screen needs at least two sequential network round trips: one for the HTML, then one for the stylesheet the HTML references. On a mobile connection with 150 ms of latency, that second round trip alone adds 150 ms or more, plus the download time of the full file.

With critical CSS inlined, the first round trip carries everything the first frame needs. A common rule of thumb is to keep the HTML plus inlined CSS within about **14 KB** compressed: a new TCP connection typically sends ten packets (about 14.6 KB) in its first round trip before waiting for acknowledgement (TCP slow start's initial congestion window, RFC 6928). Content beyond that needs another round trip anyway. Treat the number as a guide, not a law — HTTP/3, connection reuse and server settings change it — but it explains why critical CSS must be small to be worth it.

## How to load the rest

Inlining the critical rules is half the job. The full stylesheet still has to load, and it must not block rendering. Two patterns are widely used.

```html title="index.html"
<head>
  <style>
    /* critical: header, hero, first row of cards */
    body { margin: 0; font-family: system-ui, sans-serif; }
    .header { display: flex; height: 64px; align-items: center; padding: 0 16px; }
    .hero { min-height: 60vh; background: #0b3d91; color: white; }
  </style>

  <!-- Pattern 1: preload, then switch to stylesheet when loaded -->
  <link rel="preload" href="/site.css" as="style"
        onload="this.onload = null; this.rel = 'stylesheet'">

  <!-- Pattern 2 (alternative): non-matching media, then switch -->
  <!-- <link rel="stylesheet" href="/site.css" media="print"
             onload="this.media = 'all'"> -->

  <noscript><link rel="stylesheet" href="/site.css"></noscript>
</head>
```

In the **preload pattern**, `rel="preload"` starts a high-priority download without applying the file. When it finishes, the `onload` handler changes `rel` to `stylesheet`, which applies it. Clearing `onload` first prevents some browsers from firing it again after the `rel` change.

In the **media pattern**, a stylesheet with `media="print"` is downloaded at low priority and does not block rendering on screens. Its `onload` switches `media` to `all`. It is simpler but downloads at lower priority.

Both patterns need JavaScript, so the `<noscript>` fallback gives users without it the normal blocking stylesheet. Note that if your Content Security Policy forbids inline event handlers, `onload` attributes are blocked; use a small external script or a nonce ([[b3-csp-style-src]]).

## How extraction works

Doing this by hand is error-prone, so tools automate it. The common approach, used by Critical and Penthouse, is to load the page in a headless browser at one or more viewport sizes, find every element that intersects the viewport, and keep every rule whose selector matches one of those elements (plus rules they depend on, such as `@font-face` and custom properties). Everything else is left in the full stylesheet.

A second family, including **Beasties** (the maintained fork of Google's archived Critters, used by Angular and Nuxt), takes a faster approach: it parses the generated HTML without a browser and keeps every rule whose selector matches *any* element in the HTML, regardless of viewport. This includes more CSS than strictly necessary but needs no headless browser and works at build time for statically generated pages.

```mermaid title="Viewport-based extraction"
flowchart LR
  A["Built HTML + CSS"] --> B["Headless browser at 1300x900 and 375x812"]
  B --> C["Elements in viewport"]
  C --> D["Matching rules"]
  D --> E["Inline style block"]
  A --> F["Full stylesheet, loaded async"]
```

Rules that need special handling: media queries (keep the ones that apply at the tested viewports), `@font-face` (keep it if visible text uses the font), and pseudo-classes such as `:hover` (usually left out; they matter only after interaction).

## Worked example: what goes in

Consider a product page whose first screen shows a header with navigation, a hero image and title, and the top of the product list. Below the fold are reviews, a footer, and a modal for the cart.

| Rule | Critical? | Reason |
|---|---|---|
| `body`, `html` resets | Yes | Affect everything on screen |
| `.header`, `.nav a` | Yes | Visible in the first viewport |
| `.hero`, `.hero h1` | Yes | Visible |
| `.product-card` | Yes | First row is visible |
| `.reviews`, `.footer` | No | Below the fold |
| `.cart-modal` | No | Hidden until opened |
| `.nav a:hover` | No | Only needed after interaction |
| `@media (min-width: 1024px) .hero` | Yes, if you test a desktop viewport | Applies on desktop at load |

A useful check is to load the page with the full stylesheet blocked (DevTools lets you block a request URL). What you see is what users on a slow connection see for the first moments. If the header or hero looks broken, a critical rule is missing.

## In real systems

Static-site and server-rendered frameworks are where critical CSS fits best, because the HTML for each route is known at build time. Angular can inline critical CSS in production builds (`inlineCritical`, using Beasties), and Nuxt and several Vite plugins offer similar options. Sites with many templates run extraction per template, not per page.

Large sites often reach the same goal differently. CSS-in-JS libraries that render on the server, CSS Modules with per-route bundles, and atomic CSS frameworks such as Tailwind keep each page's CSS small enough that the whole of it can be inlined or loaded quickly. HTTP/2 and HTTP/3 make several small stylesheets cheap, so splitting CSS by route reduces the render-blocking bytes without a separate extraction step.

## Trade-offs and alternatives

The costs are real:

- **Caching.** Inlined CSS travels with every HTML response and is never cached separately. On a second page view, an external stylesheet would already be in the cache; inlined CSS is downloaded again. Some sites inline only for first-time visitors (using a cookie) for this reason.
- **Duplication.** The critical rules are downloaded twice: inline, and again in the full file.
- **Maintenance.** Critical CSS must be regenerated when templates or styles change, or it drifts and the first screen breaks. It must be part of the build, not a one-off.
- **Layout shift.** If the critical CSS misses rules that affect size, elements change size when the full stylesheet applies, which counts towards Cumulative Layout Shift ([[b3-cls]]).
- **Viewport guesswork.** "Above the fold" differs between devices. Extract for a small phone and a typical laptop at least.

It is most worthwhile for content sites with large shared stylesheets, many first-time visitors and slow networks. It is least worthwhile for logged-in applications with mostly repeat visits, where the cached stylesheet is already free.

## Common mistakes

> [!MISTAKE] Inlining the whole stylesheet
> If the inline block is 80 KB, the HTML becomes too large to arrive in the first round trip, and the cache is lost too. Critical CSS only helps when it is small.

**Loading the rest with `rel="preload"` and forgetting to apply it.** Preload only downloads. Without the `onload` switch (or a later `<link rel="stylesheet">`), the full styles never apply.

**Generating critical CSS once and never again.** A redesign changes which rules are critical. Run extraction in CI with the same build that produces the CSS.

**Testing only on a desktop viewport.** Mobile layouts often use different rules at load. Extract at several viewport sizes.

**Forgetting `@font-face`.** If the critical text uses a web font but the font declaration is only in the async stylesheet, the browser cannot even start downloading the font until that file arrives.

## Interview perspective

**"What is critical CSS and why does it help?"** It is the CSS needed for the first viewport, inlined so first paint does not wait for a separate stylesheet request. The key word is *round trip*: it removes one from the critical path.

**"What are its downsides?"** Lost caching, duplicated bytes, maintenance in the build, and possible layout shift if the extraction is incomplete. Mentioning when you would *not* use it is a strong signal.

> [!INTERVIEW] Follow-up: how do you load the non-critical CSS?
> Preload it and switch `rel` to `stylesheet` on load, or use the `media="print"` trick, with a `<noscript>` fallback. Explain why a plain `<link rel="stylesheet">` would undo the benefit.

## Practice

1. Take a page you know and list which of its CSS rules are needed for the first mobile viewport. Estimate their size as a fraction of the full stylesheet.
2. Explain what a user on a 3G connection would see, moment by moment, if the critical CSS forgot the rules for the hero section.
3. A logged-in dashboard is visited 30 times a day by the same users. Argue for or against critical CSS.

```quiz
Q: What is the main reason inlining critical CSS speeds up first paint?
- [ ] Inline CSS is parsed faster than external CSS
- [x] The first frame no longer waits for a separate stylesheet request after the HTML arrives
- [ ] Inline CSS is not render-blocking
- [ ] It makes the stylesheet smaller
> The saving is a network round trip. Inline `<style>` is still render-blocking, but it is already in the HTML, so there is nothing to wait for. Parsing speed and total size are not the point; the total CSS shipped actually grows slightly.
```

```quiz
Q: In `<link rel="preload" href="/site.css" as="style" onload="this.rel='stylesheet'">`, what does `rel="preload"` do by itself?
- [x] Downloads the file early without applying it
- [ ] Applies the file without blocking rendering
- [ ] Applies the file and blocks rendering
- [ ] Nothing until the page has loaded
> Preload fetches and caches the resource. It is the `onload` switch to `rel="stylesheet"` that applies it, so the download happens without blocking and the styles apply as soon as it finishes.
```

```quiz
Q: For which site is critical CSS least likely to be worth it?
- [ ] A news site with mostly first-time visitors from search
- [ ] A marketing landing page on mobile networks
- [x] An internal dashboard used many times a day by the same people
- [ ] A blog with a large shared stylesheet
> Repeat visitors already have the external stylesheet cached, so it costs no round trip; inlining would only add bytes to every response. The other sites have many cold-cache visits, where the saved round trip matters most.
```

## Quick revision {#quick-revision}

- Critical CSS = rules for the first viewport; inline in `<style>`, load the rest non-blocking.
- Saves a round trip; keep HTML + inline CSS small (rule of thumb ≈14 KB compressed, from TCP's initial congestion window of 10 packets).
- Load rest: `rel="preload" as="style"` + `onload` → `rel="stylesheet"`, or `media="print"` + `onload` → `media="all"`; add `<noscript>` fallback; CSP may block inline handlers.
- Tools: Critical/Penthouse (headless browser, per viewport); Beasties (successor to Critters; HTML-based, no browser).
- Include resets, visible components, desktop and mobile breakpoints at load, `@font-face` for visible text; exclude hover states, modals, below-fold.
- Costs: no caching, duplicate bytes, must regenerate in build, CLS if incomplete.
- Alternatives: per-route CSS, atomic CSS, server-rendered CSS-in-JS.

## Key takeaways {#key-takeaways}

- Critical CSS works by removing the stylesheet round trip from the critical rendering path.
- It only helps when the inlined CSS is small; the rest must load without blocking.
- Extraction should be automated in the build and tested at several viewports.
- Lost caching makes it a poor fit for repeat-visit applications.
- Missing critical rules cause unstyled flashes and layout shift, so verify by blocking the full stylesheet.
