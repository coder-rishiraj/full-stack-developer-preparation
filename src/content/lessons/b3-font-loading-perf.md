---
summary: Web fonts are late-discovered, render-affecting resources, so a careless setup causes invisible text, layout shift or slow first paint. You will learn how the browser loads a font, what each `font-display` value does, and the techniques — preloading, subsetting, WOFF2, metric overrides and self-hosting — that make custom fonts fast.
difficulty: intermediate
minutes: 40
objectives:
  - Explain why web fonts are discovered late and how that causes FOIT and FOUT
  - Choose a `font-display` value based on how important the font is to the design
  - Reduce font bytes with WOFF2, subsetting, `unicode-range` and variable fonts
  - Prevent font-swap layout shift with `size-adjust` and the other metric overrides
  - Decide between self-hosting and a third-party font service
---

## Introduction

A custom typeface is a file, usually 20–150 KB per weight and style, that the browser has to download before it can draw text in that face. Text is the main content of most pages, so the way the browser behaves while that file is in flight is directly visible to users. It can hide the text (users stare at a blank page), show it in a fallback face and then swap (the page jumps when the swap happens), or give up on the custom font.

**Font loading performance** is about making that waiting period short and harmless. It combines network techniques (find the font early, make it small) with rendering techniques (decide what to show while waiting, and make the swap invisible). This lesson focuses on performance; how `@font-face` maps to rendering is covered from the rendering side in [[b3-font-loading-render]], and the CSS authoring of web fonts in [[b5-web-fonts]].

## Before you start

- [[b3-critical-rendering-path]] — fonts are needed for text painting, after the render tree is built.
- [[b3-preload]] — the hint used to discover fonts early.
- [[b3-cls]] and [[b3-lcp]] — the metrics a font swap can hurt.

## Why fonts load late

A font is a resource the browser only requests when it is sure the font is needed:

1. The HTML is parsed and the stylesheet is requested.
2. The stylesheet arrives; `@font-face` rules declare fonts but **do not download them**.
3. The browser builds the render tree, matches elements to styles, and finds that some visible text uses `font-family: "Inter"` with weight 400.
4. Only now does it request the matching `@font-face` source.

This laziness is deliberate: a stylesheet may declare a dozen weights and styles, and downloading all of them would waste bytes. The cost is that fonts are typically discovered at least two round trips after navigation starts, and later still if the CSS comes from another origin (for example Google Fonts, where the CSS and font files are on two different hosts, each needing its own connection).

## FOIT, FOUT and the font-display timeline

While the font is downloading, the browser must decide what to show. Two outcomes have names:

- **FOIT — Flash Of Invisible Text**: text is laid out but painted invisible until the font arrives.
- **FOUT — Flash Of Unstyled Text**: text is drawn immediately in a fallback font, then redrawn when the web font arrives.

The `font-display` descriptor in `@font-face` controls this by dividing the wait into three periods:

- **Block period**: text using the font is invisible (a fallback is used for layout but not painted). If the font arrives, it is used.
- **Swap period**: text is shown in the fallback. If the font arrives, the browser swaps to it.
- **Failure period**: the browser stops waiting and keeps the fallback for this page view.

| `font-display` | Block period | Swap period | Result |
|---|---|---|---|
| `auto` | Browser default (in practice like `block`) | — | Usually up to 3 s invisible text |
| `block` | Short, typically 3 s | Infinite | FOIT, then swap whenever it arrives |
| `swap` | Extremely small (≈0) | Infinite | Immediate fallback, swap whenever it arrives (FOUT) |
| `fallback` | Extremely small (≈100 ms) | Short (≈3 s) | Swap only if it arrives fast; otherwise keep fallback |
| `optional` | Extremely small (≈100 ms) | None | Use the font only if it is ready almost immediately (e.g. cached) |

The CSS Fonts specification gives the durations as recommendations ("3 seconds", "100 ms"), and browsers follow them closely. Under `optional`, the browser may also decide not to download a font on a slow connection at all, or download it in the background for the next page view.

```css
@font-face {
  font-family: "Inter";
  src: url("/fonts/inter-latin-400.woff2") format("woff2");
  font-weight: 400;
  font-style: normal;
  font-display: swap;
}
body { font-family: "Inter", system-ui, sans-serif; }
```

### Which value to choose

- **Body text**: `swap` or `optional`. Users should be able to read immediately. `swap` guarantees the brand font eventually appears but causes a visible re-layout; `optional` avoids late swaps and layout shift entirely, at the cost of first-time visitors on slow networks sometimes seeing only the fallback.
- **Headings and brand typography**: `swap` or `fallback`; a late swap is less disruptive in a few large lines.
- **Icon fonts**: `block`. A fallback would show meaningless letters (an icon font maps glyphs to ordinary characters). Better still, replace icon fonts with SVG icons, which have none of these problems.

The default (`auto`) hides text for up to three seconds on a slow network, which is why setting `font-display` explicitly is one of the first font fixes to make. Google Fonts URLs accept `&display=swap` to set it in the generated CSS.

## Finding the font earlier

The preload scanner cannot see a font referenced only in CSS, so a preload hint moves the request up to run in parallel with the stylesheet:

```html
<link rel="preload" href="/fonts/inter-latin-400.woff2" as="font" type="font/woff2" crossorigin>
```

Three details decide whether this works:

- **`crossorigin` is required**, even for same-origin fonts, because font requests use CORS mode; without it the font is fetched twice.
- **The URL must match the `@font-face` `src` exactly** — including the query string — or the preload is wasted.
- **Preload only what the first screen uses.** Usually one or two files: the body weight, perhaps the bold or heading weight. Each preload competes with the CSS that blocks first paint.

For fonts on a third-party origin, `<link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>` saves the connection setup when you cannot preload the exact URL (Google Fonts file URLs change between versions). With 103 Early Hints, the server can send the font preload before the HTML is ready (see [[b3-resource-hints]]).

## Making the font smaller

### WOFF2

**WOFF2** is a font container using Brotli compression designed for font data; it is typically about 30% smaller than WOFF 1 and much smaller than raw TTF/OTF. Every current browser supports it, so a modern `@font-face` needs only one source:

```css
src: url("/fonts/inter-latin-400.woff2") format("woff2");
```

Listing `.ttf` or `.eot` fallbacks only matters for browsers that are no longer in use.

### Subsetting and unicode-range

A complete font can contain thousands of glyphs: Latin, Latin Extended, Cyrillic, Greek, Vietnamese, symbols. A page in English uses perhaps 100–200 of them. **Subsetting** means generating a font file that contains only the glyphs you need (tools: `pyftsubset` from fonttools, `glyphhanger`). A Latin-only subset of a large font is often a fraction of the original size.

When different pages need different scripts, split the font into several subset files and let **`unicode-range`** tell the browser which characters each one covers. The browser downloads a subset only if the page contains a character in its range:

```css
@font-face {
  font-family: "Inter";
  src: url("/fonts/inter-latin.woff2") format("woff2");
  unicode-range: U+0000-00FF, U+0131, U+0152-0153, U+2018-201D, U+20AC;
  font-display: swap;
}
@font-face {
  font-family: "Inter";
  src: url("/fonts/inter-cyrillic.woff2") format("woff2");
  unicode-range: U+0400-045F, U+0490-0491;
  font-display: swap;
}
```

An English page downloads only `inter-latin.woff2`. This is exactly what Google Fonts' generated CSS does. Be careful when subsetting by hand: if user-generated content contains a character outside your subset (a name with "ł", a "€" sign), the browser falls back for that character, which can look broken.

### Variable fonts

A **variable font** stores a continuous range of a property — weight from 100 to 900, width, slant — in one file. If a design uses three or more weights of a family, one variable file is often smaller than the separate static files, and it needs one request instead of several. If you use only one weight, a static file is smaller.

```css
@font-face {
  font-family: "Inter";
  src: url("/fonts/inter-var-latin.woff2") format("woff2");
  font-weight: 100 900; /* the range this file supports */
  font-display: swap;
}
```

### Fewer fonts

The cheapest font is the one you do not load. Each family × weight × style is potentially a separate file. Auditing a design for "we use 400, 500, 600 and 700 plus italics" and reducing to two weights saves more than any compression trick. A **system font stack** (`system-ui, -apple-system, "Segoe UI", Roboto, sans-serif`) costs zero bytes and is a legitimate choice for application UI.

## Removing the layout shift from the swap

With `swap` or `fallback`, text is first laid out in the fallback font. Fonts differ in average character width, x-height and line height, so when the web font arrives, lines rewrap, paragraphs change height and everything below them moves. That movement counts toward [[b3-cls]].

CSS lets you adjust the **fallback** to match the web font's metrics, so the swap changes the glyph shapes but not the layout. These `@font-face` descriptors are supported in Chromium and Firefox; Safari supports `size-adjust` (17+) but not all of the override descriptors, so results there may differ:

```css
@font-face {
  font-family: "Inter Fallback";
  src: local("Arial");
  size-adjust: 107%;        /* scale Arial so its average width matches Inter */
  ascent-override: 90%;     /* match Inter's ascent */
  descent-override: 22%;
  line-gap-override: 0%;
}
body { font-family: "Inter", "Inter Fallback", sans-serif; }
```

The numbers come from comparing the two fonts' metrics (the values above are illustrative, not Inter's exact figures); tools such as Fontaine, Capsize or the Next.js `next/font` module compute them automatically. With a well-tuned fallback, a `swap` font produces close to zero layout shift.

## How it works internally

```mermaid title="From @font-face to painted text"
sequenceDiagram
  participant P as Parser
  participant S as Style engine
  participant N as Network
  participant R as Renderer
  P->>N: GET app.css
  N-->>S: CSS with @font-face (declared, not fetched)
  S->>S: build render tree, text needs Inter 400
  S->>N: GET inter-latin-400.woff2
  Note over R: block period: text invisible (or fallback for swap)
  N-->>R: font bytes, decoded
  R->>R: re-shape text, re-layout, repaint
```

A preload moves the font request to the time the HTML head is parsed, overlapping it with the CSS download. Once fetched, the font is decoded and registered in the document's font set; every text run using it is re-shaped (glyphs chosen, widths measured), which may trigger layout and paint. This is also why many weights arriving at different times can cause several successive reflows.

### The CSS Font Loading API

JavaScript can observe and control fonts through `document.fonts`, a `FontFaceSet`:

```js title="fonts.js (browser)"
// Fetch the bold weight before showing a dialog that uses it
await document.fonts.load('700 16px Inter');
console.log(document.fonts.check('700 16px Inter')); // true once it is loaded

document.fonts.ready.then(() => {
  // every font requested so far has loaded or failed
  document.documentElement.classList.add('fonts-loaded');
});
```

This runs only in a browser page (it was not run for this lesson). `document.fonts.ready` is useful for measuring text accurately (for canvas or virtualised lists) after fonts are in. Loading fonts in JavaScript and adding a class was a common way to control swaps before `font-display` existed; today `font-display` covers most needs without script.

## In real systems

**Self-host or use a font service?** Browsers used to share their HTTP cache across sites, so a popular Google Font might already be cached. Since 2020, Chrome, Safari and Firefox partition the cache by top-level site ([[b3-cache-partitioning]]), so that benefit is gone. A third-party font service now costs an extra DNS lookup, TCP and TLS connection — often two, because the CSS and font files are on different hosts — and render-blocking CSS from another origin. Self-hosting the WOFF2 files on your own origin (same connection, long-lived `immutable` caching with hashed filenames) is usually faster and also avoids sending visitor IP addresses to a third party, which has been a privacy concern in the EU.

Frameworks automate this: Next.js `next/font` downloads Google Fonts at build time, self-hosts them, subsets them, sets `font-display` and generates the metric-adjusted fallback.

To audit fonts: in the Network panel filter by *Font* and check start times and sizes; in Lighthouse look for "Ensure text remains visible during webfont load" and layout-shift culprits; in the Performance panel look for layout events right after font responses.

## Trade-offs and alternatives

| Choice | Benefit | Cost |
|---|---|---|
| `font-display: swap` | Text readable immediately, brand font always shown | Visible swap and CLS unless fallback is tuned |
| `font-display: optional` | No late swap, no CLS | First visit on slow network may never show the brand font |
| Preloading | Font arrives with the CSS | Competes with critical CSS; wasted if mismatched |
| Variable font | One file for many weights | Larger than a single static weight |
| System fonts | Zero bytes, zero delay | No brand typography |

Inlining a font as base64 in CSS removes a request but makes the CSS (which blocks rendering) much larger and uncacheable separately; it is rarely worth it.

## Common mistakes

**No `font-display`.** Text is invisible for up to three seconds on slow networks. Set `swap`, `fallback` or `optional`.

**Preload without `crossorigin`.** The font downloads twice. Always include it.

**Preloading every weight.** Only the fonts used in the first viewport should be preloaded.

**Loading full character sets.** Subset to the scripts you serve, and use `unicode-range` when you need several.

**Ignoring swap layout shift.** Tune a fallback with `size-adjust` and the override descriptors, or use `optional`.

**Using an icon font with `swap`.** Users see stray letters. Use SVG icons, or `block` for icon fonts.

## Interview perspective

**"Why do web fonts delay text rendering?"** They are discovered only after CSS is parsed and the render tree shows they are needed; during download the browser hides text (block period) or shows a fallback depending on `font-display`.

**"Compare swap and optional."** `swap` shows the fallback at once and swaps whenever the font arrives — good for brand consistency, risks CLS. `optional` only uses the font if it is ready within about 100 ms — no late shift, but first visits may not show it.

**"How do you make a font swap cause no layout shift?"** Define a fallback `@font-face` using `local()` with `size-adjust`, `ascent-override`, `descent-override` and `line-gap-override` tuned to the web font.

**Follow-up: "Is Google Fonts' CDN still faster because of shared caching?"** No; caches are partitioned per site, so self-hosting is usually faster.

## Practice

1. Take a page loading four weights of a Google Font. Reduce it to a self-hosted, subset, variable WOFF2 with one preload, and compare the Network panel before and after.
2. Set `font-display` to each of the five values, throttle the network to "Slow 4G" in DevTools, and note when text first appears and whether it swaps.
3. Use a metric-override fallback and measure CLS with and without it in the Performance panel.
4. Write `unicode-range` rules that serve Latin and Greek subsets of the same family.

```quiz
Q: A site uses `font-display: optional` for its body font. A first-time visitor on a slow connection loads the page. What is most likely?
- [ ] Text is invisible until the font arrives
- [ ] Text shows in the fallback, then swaps when the font arrives
- [x] Text shows in the fallback and stays in the fallback for this page view
- [ ] The page waits for the font before first paint
> `optional` has a block period of about 100 ms and no swap period. If the font is not ready almost immediately, the fallback is used for the rest of the page view, which avoids late layout shift. The font may still be cached for the next visit.
```

```quiz
Q: Why is self-hosting fonts usually faster than loading them from a third-party font CDN today?
- [x] Browsers partition the HTTP cache by site, so the font is not shared between sites, and self-hosting avoids extra connections
- [ ] Third-party font CDNs do not support WOFF2
- [ ] `font-display` does not work on third-party fonts
- [ ] Self-hosted fonts do not need `crossorigin`
> Cache partitioning removed the old cross-site cache benefit, so the third-party option only adds DNS, TCP and TLS for one or two extra origins. Self-hosted font preloads still need `crossorigin`.
```

```quiz
Q: What do `size-adjust` and `ascent-override` on a fallback `@font-face` achieve?
- [ ] They make the web font download faster
- [x] They make the fallback occupy the same space as the web font, so the swap does not shift layout
- [ ] They resize the web font to match the fallback
- [ ] They subset the font
> The descriptors scale and adjust the fallback's metrics to match the web font. When the swap happens, glyph shapes change but line breaks and heights stay the same, reducing CLS.
```

## Quick revision {#quick-revision}

- Fonts are requested only after CSS is parsed and the render tree shows text needs them — two or more round trips late.
- FOIT = invisible text; FOUT = fallback then swap.
- `font-display`: `block` (≈3 s invisible, then swap), `swap` (≈0 block, infinite swap), `fallback` (≈100 ms block, ≈3 s swap), `optional` (≈100 ms block, no swap), `auto` ≈ block.
- Preload first-screen fonts only: `as="font" type="font/woff2" crossorigin`, URL identical to `src`.
- WOFF2 only; subset; `unicode-range` for per-script files; variable fonts when using 3+ weights.
- Metric overrides (`size-adjust`, `ascent-/descent-/line-gap-override`) on a `local()` fallback remove swap CLS.
- Cache partitioning means self-hosting usually beats third-party font CDNs.
- `document.fonts.load()`, `.check()`, `.ready` for JavaScript control.

## Key takeaways {#key-takeaways}

- Fonts are late by design; preload the one or two that the first screen needs.
- Always set `font-display` — the default can hide text for seconds.
- The biggest savings come from loading fewer, smaller files: fewer weights, WOFF2, subsets.
- A swap does not have to shift layout if the fallback's metrics are tuned to match.
- Self-host fonts; the shared-cache argument for font CDNs no longer holds.
