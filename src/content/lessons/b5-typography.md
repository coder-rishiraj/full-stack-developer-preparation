---
summary: Most of a web page is text, and how readable it is depends on a handful of CSS decisions — font stack, size, line height, line length and how fonts are loaded. You will learn how the browser lays out lines of text, how to set line height and measure for comfortable reading, and how to load web fonts without invisible text or layout shifts.
difficulty: beginner
minutes: 40
objectives:
  - Explain how font-size, line-height and the font's metrics combine into the height of a line box
  - Choose unitless line-height values and a readable measure, and justify them for body text and headings
  - Write a font-family stack with an appropriate generic fallback
  - Load a web font with @font-face, choose a font-display value and explain FOIT, FOUT and layout shift
  - Reduce font loading cost with WOFF2, subsetting, preloading and variable fonts
---

## Introduction

Users come to most pages to read. If lines are too long, eyes lose their place jumping back to the start of the next line. If lines are packed too tightly, the text looks like a grey wall; too loosely, and the lines stop reading as a paragraph. If the font arrives late, users stare at blank space where text should be, or watch the page jump when the real font swaps in. **Typography** in CSS is the set of properties that control these things, and most of them are simple once you know what the browser does with them.

This lesson covers the core properties (`font-family`, `font-size`, `font-weight`, `font-style`), then the two areas that cause most problems in practice: **line height and measure**, which decide how readable a block of text is, and **web fonts**, which decide how quickly and stably it appears.

## Before you start

- [[b5-units]] — font sizes are usually in `rem`, and `ch` is used for line length.
- [[b5-inheritance]] — every font property is inherited, so you set them high in the tree.
- [[b5-box-model]] — helpful for understanding how line boxes stack inside a block.

## The intuition

Picture ruled notebook paper. The **font size** is how big you write. The **line height** is the spacing between the ruled lines. The **measure** is how wide the page is. Big handwriting on narrowly ruled paper collides with the lines above and below; tiny handwriting on a very wide page makes each line a long trip for the eye. Good typography is choosing the three together.

The notebook picture is accurate for spacing. It stops working for fonts themselves: on paper your handwriting is always available, but on the web the font may have to be downloaded, and the page has to decide what to show while it waits.

## The core font properties

`font-family` takes a **font stack**: a comma-separated list the browser tries in order, per character, until one is available and has a glyph for that character. Always end with a **generic family** so there is a sensible last resort.

```css title="stacks.css"
body {
  font-family: "Inter", system-ui, -apple-system, "Segoe UI", Roboto, sans-serif;
}
code {
  font-family: ui-monospace, "SF Mono", Menlo, Consolas, monospace;
}
```

`system-ui` uses the operating system's interface font, which needs no download and matches native apps. Quote names that contain spaces; never quote generic keywords (`"sans-serif"` in quotes means a font literally named "sans-serif").

`font-size` sets the size of the em square the glyphs are designed in, not the height of any particular letter, which is why two fonts at the same `font-size` can look different in size. `font-weight` takes 100–900 (`400` normal, `700` bold); if the font has no file for the requested weight, the browser picks the nearest available one, and may **synthesise** bold or italic by smearing or slanting the regular face, which looks poor. `font-synthesis: none` turns that off. The `font` shorthand resets every font property it covers, including `line-height`, which surprises people who use it after setting `line-height` separately.

## Line Height & Measure {#b5-line-height}

**Line height** is the vertical distance from one line of text to the next. **Measure** is the length of a line, usually counted in characters. Together they decide whether a paragraph is comfortable to read. CSS controls the first with `line-height` and the second with a width limit such as `max-width: 65ch`.

### How a line box is built

When the browser lays out text in a block, it breaks the text into lines and creates a **line box** for each. Every inline box in that line — each run of text, each `<span>`, each inline image — gets a height from `line-height`. The difference between `line-height` and the font's own content height is called **half-leading** and is split equally above and below the glyphs. The line box is then tall enough to contain every inline box in it, aligned on their baselines.

Two consequences follow. First, extra line height is added *above and below* each line, not only between lines, so the first line of a paragraph has space above it that a margin did not create; this is why text never quite lines up with the top of a neighbouring image. Second, an inline element with a larger font or a larger `line-height` in the middle of a line makes that one line taller, which produces uneven spacing (a common cause is a large inline icon or a `<sup>`).

```mermaid title="Parts of a line box"
flowchart TB
  A["Half-leading (above)"] --> B["Font content area: ascent + descent"]
  B --> C["Half-leading (below)"]
  C --> D["Next line box starts"]
```

### Why line-height should be unitless

`line-height` accepts four kinds of value, and they inherit differently:

| Value | Example | What children inherit |
|---|---|---|
| Number (unitless) | `1.5` | The **number**; each child multiplies its own font size |
| Length | `24px`, `1.5rem` | The fixed length |
| Percentage | `150%` | The **computed length** (150% of the parent's font size) |
| `normal` | `normal` | `normal`; roughly 1.0–1.2 depending on the font's metrics |

The difference matters as soon as a child has a different font size:

```css title="line-height.css"
.article    { font-size: 1rem; line-height: 150%; }   /* computes to 24px */
.article h2 { font-size: 2rem; }                       /* inherits 24px! */
```

The `h2` is 32px tall text with 24px lines, so a heading that wraps onto two lines overlaps itself. With `line-height: 1.5`, the `h2` inherits the factor and gets 48px lines. **Use unitless numbers** for `line-height` unless you have a specific reason to fix the length.

### Choosing values

Body text typically reads well at a line height of about **1.4–1.6**. WCAG 2.x success criterion 1.4.12 (Text Spacing) does not require a specific default, but it requires that content still works when a user overrides line height to 1.5 and paragraph spacing to 2 times the font size, so your layout must not clip text with fixed heights. Headings need *less* line height (around 1.1–1.25): they are large, so the same ratio leaves a big absolute gap, and they are usually short. Long measures need a little more line height so the eye can find the next line; short measures (narrow columns, mobile) can use less.

### Measure

A common guideline for comfortable body text is roughly **45–75 characters per line**, with about 66 often cited as ideal. In CSS:

```css title="measure.css"
.prose {
  max-width: 65ch;     /* about 65 "0" characters wide */
  margin-inline: auto; /* centre the column */
  line-height: 1.6;
}
.prose h1, .prose h2 { line-height: 1.2; }
```

`ch` is the width of the "0" glyph in the element's font. Average characters in proportional fonts are a bit narrower than "0", so `65ch` usually holds somewhat more than 65 characters — fine for the purpose. Because `ch` depends on the element's own font, a heading with a larger font gets a wider `ch`; put `max-width` on the container, not on each element, if you want a single column edge.

### Related spacing controls

`letter-spacing` adjusts space between characters; tightening large headings slightly (negative values in `em`) often looks better, while spacing out lowercase body text hurts readability. `text-wrap: balance` (Baseline 2024) evens out line lengths in short multi-line text like headings, and `text-wrap: pretty` avoids a single orphaned word on the last line of paragraphs; browsers that do not support them ignore the declaration. The `lh` unit (Baseline 2023) equals the element's computed line height, so `margin-block: 1lh` keeps spacing on the text's rhythm.

## Web Fonts {#b5-web-fonts}

A **web font** is a font file the browser downloads with the page, declared in CSS with an `@font-face` rule. Web fonts let a site use its brand typeface on any device instead of whatever happens to be installed. The cost is a network request on the critical path for text, and the main engineering problem is what the page shows while that request is in flight.

### Declaring a font

```css title="fonts.css"
@font-face {
  font-family: "Inter";
  src: url("/fonts/inter-var.woff2") format("woff2");
  font-weight: 100 900;      /* one variable file covers the whole range */
  font-style: normal;
  font-display: swap;
  unicode-range: U+0000-00FF, U+0131, U+0152-0153, U+2000-206F;
}

body { font-family: "Inter", system-ui, sans-serif; }
```

`@font-face` only *describes* a font; it downloads nothing by itself. The browser fetches the file when it lays out text that needs that family, weight and style, and whose characters fall inside `unicode-range`. That lazy behaviour is useful (a page with no Greek text never downloads the Greek subset) but it also means the download starts late: the browser must fetch the HTML, then the CSS, build styles, find text that uses the font, and only then request the file.

**WOFF2** is the format to serve; it is compressed with Brotli and supported by every current browser. Older formats (TTF, EOT, SVG fonts) are no longer needed for modern browsers. Font files fetched from another origin require CORS headers, and `<link rel="preload">` for fonts needs the `crossorigin` attribute even on the same origin, because fonts are always fetched in CORS mode.

### FOIT, FOUT and font-display

While a font is downloading, the browser can either hide the text or show it in a fallback font. Hiding it gives a **Flash of Invisible Text (FOIT)**; showing a fallback and then switching gives a **Flash of Unstyled Text (FOUT)**. `font-display` chooses, using three periods: a **block period** (text is invisible, waiting for the font), a **swap period** (fallback shown, real font swapped in when it arrives) and after that a **failure period** (fallback stays).

| `font-display` | Block period | Swap period | Typical use |
|---|---|---|---|
| `auto` | Browser decides (usually like `block`) | | Avoid relying on it |
| `block` | Short (about 3s) | Infinite | Icon fonts, where fallback glyphs are meaningless |
| `swap` | Extremely short (about 100ms or less) | Infinite | Brand fonts that must eventually show |
| `fallback` | Extremely short | Short (about 3s) | Body text: swap only if it arrives soon |
| `optional` | Extremely short | None | Performance first; the browser may skip the font on slow connections |

The timings are the specification's recommendations; browsers implement them approximately. Details on how this interacts with rendering are in [[b3-font-display]].

### Layout shift from swapping

FOUT has a second cost. The fallback font and the web font have different metrics — different widths, ascents and descents — so when the swap happens, lines rewrap and everything below moves. That counts toward **Cumulative Layout Shift (CLS)**, a Core Web Vitals metric. The fix is to make the fallback the same size as the web font with `@font-face` descriptors:

```css title="fallback-metrics.css"
@font-face {
  font-family: "Inter Fallback";
  src: local("Arial");
  size-adjust: 107%;         /* scale Arial's glyphs to match Inter's widths */
  ascent-override: 90%;
  descent-override: 22%;
  line-gap-override: 0%;
}
body { font-family: "Inter", "Inter Fallback", sans-serif; }
```

The percentages here are illustrative; the right values come from comparing the two fonts' metrics, which tools such as Next.js's `next/font` and the Fontaine library compute automatically. `size-adjust` is supported in all current major browsers; the `*-override` descriptors arrived in Safari later than in Chromium and Firefox, so check support for your audience.

### Making fonts arrive sooner

- **Preload** the one or two files needed for above-the-fold text, so the request starts as soon as the HTML is parsed rather than after the CSS:
  `<link rel="preload" href="/fonts/inter-var.woff2" as="font" type="font/woff2" crossorigin>`.
  Preloading every weight competes with more important resources; preload only what the first screen uses.
- **Self-host** rather than loading from a third-party font service. Browsers partition their HTTP cache by site, so the old argument that a shared CDN font is "already cached" no longer holds, and a third-party origin costs an extra connection.
- **Subset** the font to the characters you need (`unicode-range` plus a subsetting tool), which often shrinks a file by more than half.
- **Use a variable font** when you need several weights. One variable file holds a continuous weight axis (`font-weight: 100 900` in `@font-face`), replacing several static files; it is larger than one static weight, so it pays off at roughly three or more weights.
- **Consider no web font.** A `system-ui` stack costs nothing to load and is the right answer for many applications.

The JavaScript **CSS Font Loading API** (`document.fonts.load()`, `document.fonts.ready`) lets you wait for fonts before measuring text, for example in canvas drawing or a text-fitting component. [[b3-font-loading-perf]] covers the performance side in more depth.

## How it works internally

Font matching happens per character during layout. For each run of text the browser walks the `font-family` list, picks the best face for the requested weight, style and stretch (the CSS font-matching algorithm), and checks whether that face has a glyph for each character; if not, it moves to the next family, then to system fallback fonts. This is why an emoji or a Chinese character can render in a different font from the surrounding text. The shaping engine (HarfBuzz in Chromium and Firefox) then turns characters into positioned glyphs, applying kerning and ligatures. Line breaking runs on the shaped glyphs, and the line boxes described earlier are built from the result. When a web font finishes loading, every text run that uses it is reshaped and relaid out, which is the mechanical reason a font swap can move content.

## In real systems

Design systems define a **type scale** — a small set of sizes with paired line heights — as tokens (`--text-sm`, `--text-base`, `--leading-tight`), often with fluid sizes from `clamp()` ([[b5-fluid-type]]). Long-form content gets a `.prose` style with a measure limit, as in Tailwind's typography plugin. Frameworks like Next.js self-host Google Fonts at build time, add `font-display: swap` and generate metric-matched fallbacks to avoid CLS. Many product UIs (GitHub, for example) use a system font stack for interface text and reserve web fonts for branding.

## Trade-offs and alternatives

Web fonts give brand consistency at the cost of bytes, a late request and either invisible text or a visible swap. `swap` guarantees the brand font appears but may shift layout; `optional` guarantees no shift and no wait but may never show the brand font on a first visit. System fonts are free and native-looking but differ across platforms. Unitless line height is almost always right; fixed lengths give exact vertical rhythm but break when font sizes change.

## Common mistakes

> [!MISTAKE] `line-height` with units on a container
> `line-height: 24px` or `150%` on `body` becomes a fixed length that every heading inherits, so large headings overlap when they wrap. Use a unitless value such as `1.5`.

- **No generic family at the end of the stack.** If no listed font is available, the browser falls back to its default, often a serif. End with `sans-serif`, `serif` or `monospace`.
- **Full-width paragraphs on wide screens.** 150-character lines are tiring to read. Limit the container with `max-width` in `ch` or `rem`.
- **Preloading fonts without `crossorigin`.** The preload is fetched in a different mode from the real request, so the browser downloads the font twice.
- **Requesting weights you do not have.** Asking for `font-weight: 600` with only 400 and 700 files picks 700; asking for italic without an italic file gets a synthetic slant. Load the faces you use, or set `font-synthesis: none` to notice.
- **Fixed heights on text containers.** When users increase text spacing (WCAG 1.4.12), text overflows and is clipped. Let height grow with content.

## Interview perspective

**"Why should line-height be unitless?"** A unitless value is inherited as a factor and recomputed against each element's font size; a length or percentage is computed once on the parent and inherited as a fixed length, so larger children get cramped lines.

**"How do you load a custom font without hurting performance?"** Serve self-hosted, subsetted WOFF2; preload only the critical file with `crossorigin`; choose `font-display` (`swap` or `optional`) deliberately; match fallback metrics with `size-adjust` and the override descriptors to reduce CLS; consider a variable font when several weights are used.

**Follow-up: "What are FOIT and FOUT?"** Invisible text while waiting for a font versus fallback text that swaps; `font-display` chooses between them via block and swap periods.

```quiz
Q: `body { font-size: 16px; line-height: 125%; }` and `h1 { font-size: 40px; }`. What line height does the h1 get?
- [ ] 50px, because 125% is recomputed for the h1
- [x] 20px, because the percentage computes to a length on body and that length is inherited
- [ ] `normal`, because headings reset line-height
> A percentage `line-height` computes to a length (125% of 16px = 20px) on `body`, and children inherit the computed length. Only a unitless `1.25` would be inherited as a factor and give the h1 50px lines.
```

```quiz
Q: A marketing site must never shift layout when its web font loads, and showing the system font on a slow first visit is acceptable. Which `font-display` fits best?
- [ ] `block`
- [ ] `swap`
- [x] `optional`
> `optional` has an extremely short block period and no swap period: if the font is not ready almost immediately, the fallback stays for that page view, so no late swap moves the layout. `swap` always swaps late fonts in, causing a shift; `block` hides text for up to about 3 seconds.
```

## Practice

1. Take an unstyled article and set a font stack, a unitless line height, a `65ch` measure and tighter heading line heights. Compare readability before and after at desktop and phone widths.
2. Add a self-hosted WOFF2 font with `font-display: swap`. Throttle the network in DevTools and watch the swap; then add a metric-matched fallback and compare the layout shift in the Performance panel.
3. Preload the font with and without `crossorigin` and check the Network panel for a duplicate request.

## Quick revision {#quick-revision}

- Font stack: tried per character, in order; end with a generic family; quote names with spaces, never generics.
- Missing weights/styles: nearest weight is used; bold/italic may be synthesised (`font-synthesis: none` disables).
- `font` shorthand resets `line-height`.
- Line box: line-height minus content height = leading, split half above, half below each line.
- Unitless `line-height` inherits as a factor; `%` and lengths inherit as a fixed computed length.
- Body ≈ 1.4–1.6, headings ≈ 1.1–1.25; measure ≈ 45–75 characters (`max-width: 65ch`).
- WCAG 1.4.12: layout must survive user text-spacing overrides; avoid fixed text heights.
- `@font-face` downloads lazily when matching text is laid out; serve WOFF2; fonts are CORS fetches.
- `font-display`: block (invisible) → swap (fallback, then swap) → failure. `swap` for brand, `optional` for zero shift, `block` for icon fonts.
- Reduce CLS with `size-adjust`, `ascent-override`, `descent-override`, `line-gap-override` on a local fallback.
- Preload critical fonts with `crossorigin`; self-host; subset; variable fonts for several weights.

## Key takeaways {#key-takeaways}

- Readability comes from size, line height and measure chosen together.
- Use unitless line heights so every element gets spacing proportional to its own font size.
- Limit body text to roughly 45–75 characters per line.
- A web font is a late, render-affecting network request: decide with `font-display` what users see while it loads.
- Metric-matched fallbacks, preloading and subsetting make web fonts fast and stable; a system font stack avoids the problem entirely.
