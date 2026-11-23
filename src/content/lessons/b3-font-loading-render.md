---
summary: Web fonts are discovered late, downloaded separately, and can leave text invisible (FOIT) or make it change appearance when they arrive (FOUT). You will learn how the browser decides when to fetch a font and what to draw meanwhile, how font-display controls that decision, and how to load fonts quickly without hiding text or shifting the layout.
difficulty: intermediate
minutes: 40
objectives:
  - Explain when the browser discovers and downloads a web font and why that is late in the critical rendering path
  - Distinguish FOIT from FOUT and describe what the user sees in each
  - Choose a font-display value by reasoning about its block and swap periods
  - Speed up font loading with preload, subsetting, unicode-range and self-hosting
  - Reduce font-swap layout shift with metric overrides and the CSS Font Loading API
---

## Introduction

Text is usually the first useful thing on a page. But if that text uses a **web font** — a font file declared with `@font-face` and downloaded from a server — the browser cannot draw it in that font until the file arrives. Fonts are often 20 to 100 KB each, a page may use three or four, and they are discovered later than almost any other resource. Meanwhile, the browser has to decide what to show.

It has two options. It can hide the text until the font arrives — the **Flash of Invisible Text (FOIT)**. Or it can draw the text in a fallback font that is already installed, then redraw it when the web font arrives — the **Flash of Unstyled Text (FOUT)**. Neither is free: FOIT delays the moment users can read; FOUT makes text jump as the font changes, which can shift the layout.

This lesson explains when fonts load, what each browser does by default, and how the `font-display` descriptor, preloading and fallback tuning let you choose the behaviour.

## Before you start

- **The critical rendering path** — DOM, CSSOM, render tree. See [[b3-critical-rendering-path]].
- **Blocking versus non-blocking resources** — fonts do not block the first frame, but can hide its text. See [[b3-blocking-vs-nonblocking]].
- **Layout shift** — why content that changes size after rendering is a problem. See [[b3-cls]].

## The intuition

A presenter's slides are late. The presenter can wait in silence for the slides (FOIT), or start talking from notes and switch to the slides when they arrive (FOUT). Waiting a few seconds is acceptable; waiting a minute is not. Most good presenters set themselves a limit: "If the slides are not here in a moment, I start without them." That limit is what `font-display` configures.

## When fonts are downloaded

A font declared in CSS is **not** downloaded when the browser parses the `@font-face` rule. It is downloaded only when the browser knows some rendered text actually uses it. That knowledge comes from the render tree: the browser must have the DOM, the CSSOM, and computed styles that resolve some visible element's `font-family` to that face. Only then does the request start.

```css title="fonts.css"
@font-face {
  font-family: "Inter";
  src: url("/fonts/inter-latin.woff2") format("woff2");
  font-weight: 100 900; /* one variable font file covers every weight */
  font-display: swap;
}
body { font-family: "Inter", system-ui, sans-serif; }
```

So the chain is: download HTML → discover and download the CSS → build the CSSOM and render tree → discover that `body` text uses Inter → download the font. That is at least three sequential round trips. This is efficient in one way — a font nobody uses is never downloaded — but it puts fonts at the very end of the critical path.

The fix for late discovery is to tell the browser earlier:

```html title="head.html"
<link rel="preload" href="/fonts/inter-latin.woff2" as="font"
      type="font/woff2" crossorigin>
```

The `crossorigin` attribute is required even for same-origin fonts. Fonts are always fetched in CORS mode, and a preload without `crossorigin` uses a different request mode, so the browser cannot reuse it — it downloads the font twice and warns in the console. Preload only the one or two fonts the first screen uses; every preload competes with the CSS and the LCP image for bandwidth.

## FOIT and FOUT

When text needs a font that has not arrived, the browser follows a timeline with three periods, defined in the CSS Fonts specification:

1. **Block period.** The text is laid out using fallback font metrics but drawn **invisibly**. If the font arrives during this period, the text appears in the web font. This is FOIT.
2. **Swap period.** The text is drawn in the **fallback font**. If the web font arrives, the text is redrawn in it. This is FOUT.
3. **Failure period.** The browser gives up on the web font for this page view and keeps the fallback.

Before `font-display` existed, browsers chose the periods themselves. Chrome and Firefox used about a 3-second block period followed by an unlimited swap period; older Safari versions blocked indefinitely, so a slow font could leave a page with no visible text at all. That default is still what `font-display: auto` usually means.

## font-display {#b3-font-display}

`font-display` is a descriptor inside an `@font-face` rule that tells the browser how long the block and swap periods should be for that face. It is the main tool for choosing between invisible text, a fallback flash, and skipping the web font entirely. It is supported in all current browsers.

There are five values. The specification gives recommendations rather than exact timings, so the numbers below are typical rather than guaranteed:

| Value | Block period | Swap period | What the user sees on a slow font |
|---|---|---|---|
| `auto` | Browser default (usually like `block`) | Browser default | Usually invisible text for up to ~3 s |
| `block` | Short, about 3 s | Infinite | Invisible text, then the web font whenever it arrives |
| `swap` | Extremely small (0 to 100 ms) | Infinite | Fallback text at once, swapped to the web font whenever it arrives |
| `fallback` | Extremely small (about 100 ms) | Short, about 3 s | Fallback at once; swapped only if the font arrives within ~3 s, otherwise kept |
| `optional` | Extremely small (about 100 ms) | None | Web font only if it is already available almost immediately (for example, cached); otherwise fallback for this page view |

The model below makes those periods concrete. It reports what the text looks like at several moments after rendering starts, for three font arrival times.

```js title="font-display.js"
// Periods per font-display value, in ms. The spec leaves exact lengths to the
// browser; these are typical values (the spec gives recommendations only).
const PERIODS = {
  block: { block: 3000, swap: Infinity },
  swap: { block: 0, swap: Infinity }, // spec: "extremely small" block, at most 100 ms
  fallback: { block: 100, swap: 3000 },
  optional: { block: 100, swap: 0 },
};

// What does the text look like at time t if the web font arrives at `arrives`?
function textAt(t, arrives, value) {
  const { block, swap } = PERIODS[value];
  if (arrives <= t && arrives <= block + swap) return 'web font';
  if (t < block) return 'invisible';
  return 'fallback';
}

for (const arrives of [50, 800, 5000]) {
  console.log(`font arrives at ${arrives} ms`);
  for (const value of Object.keys(PERIODS)) {
    const frames = [0, 500, 2000, 6000].map((t) => textAt(t, arrives, value));
    console.log(`  ${value.padEnd(8)} ${frames.join(' -> ')}`);
  }
}
```

```output
font arrives at 50 ms
  block    invisible -> web font -> web font -> web font
  swap     fallback -> web font -> web font -> web font
  fallback invisible -> web font -> web font -> web font
  optional invisible -> web font -> web font -> web font
font arrives at 800 ms
  block    invisible -> invisible -> web font -> web font
  swap     fallback -> fallback -> web font -> web font
  fallback invisible -> fallback -> web font -> web font
  optional invisible -> fallback -> fallback -> fallback
font arrives at 5000 ms
  block    invisible -> invisible -> invisible -> web font
  swap     fallback -> fallback -> fallback -> web font
  fallback invisible -> fallback -> fallback -> fallback
  optional invisible -> fallback -> fallback -> fallback
```

Read the table row by row. With a fast font (50 ms), every value ends up showing the web font almost at once; the values only differ when the network is slow. At 800 ms, `block` hides the text for most of a second, `swap` and `fallback` show the fallback and then swap, and `optional` gives up on the web font for this page view. At 5 seconds, `block` hid text for 3 seconds and then swapped late; `swap` still swapped, even though the user had been reading for 5 seconds; `fallback` and `optional` never swapped. (`invisible` at time 0 for `fallback` and `optional` is the brief ~100 ms block period.)

### Choosing a value

- **`swap`** suits body text and headings when the brand font matters and readable text must appear immediately. Its cost is a visible swap that can shift layout, at any time — even many seconds later.
- **`fallback`** suits body text where a late swap would be more disruptive than helpful: the user sees one font for the whole page view if the network is slow.
- **`optional`** suits sites that prioritise stability. Repeat visitors (with the font cached) get it; slow first visits do not swap at all. In Chromium, `optional` combined with a preloaded font may also wait briefly for the font before the first render, so a fast font is used without any swap.
- **`block`** suits icon fonts and similar cases where the fallback glyphs would be meaningless (a fallback character instead of a shopping-cart icon). Prefer SVG icons instead where possible.

Google Fonts lets you choose the value with a `display=` URL parameter (for example `&display=swap`), which sets it in the generated `@font-face` rules.

## Reducing the cost of a swap

A swap moves text because the fallback and the web font have different **metrics**: character widths, ascent, descent and line gap. A paragraph that wraps to five lines in Arial may wrap to six in the web font, and everything below moves. Two techniques shrink that difference.

**Metric overrides.** `@font-face` descriptors `size-adjust`, `ascent-override`, `descent-override` and `line-gap-override` let you define a fallback face whose metrics match the web font. You declare a local font under a new name, adjust it, and put it second in the stack:

```css title="fallback-metrics.css"
@font-face {
  font-family: "Inter Fallback";
  src: local("Arial");
  size-adjust: 107%;       /* make Arial's glyphs as wide as Inter's */
  ascent-override: 90%;
  descent-override: 22%;
  line-gap-override: 0%;
}
body { font-family: "Inter", "Inter Fallback", sans-serif; }
```

The percentages here are illustrative; tools such as Fontaine and Capsize, and frameworks such as Next.js (`next/font`), compute them from the real font files. These descriptors are supported in Chromium and Firefox, and Safari supports `size-adjust`; check the others against current support tables.

**Fewer, smaller files.** Serve WOFF2 (the best-compressed format), subset fonts to the characters you need, and split them by `unicode-range` so a page with only Latin text never downloads the Cyrillic file. Variable fonts can replace several weight files with one. Self-hosting fonts avoids an extra connection to a font provider's domain; since browsers partition their HTTP caches by site, a font from a shared CDN is no longer reused across different sites anyway.

## The CSS Font Loading API

JavaScript can observe and control font loading through `document.fonts` and the `FontFace` class:

```js title="font-api.js"
// Run in a page: wait for fonts before measuring text layout.
await document.fonts.ready;
console.log('fonts settled:', document.fonts.status);

// Load a specific face on demand, e.g. for a chart that measures text.
const face = new FontFace('Chart Mono', 'url(/fonts/chart-mono.woff2)');
document.fonts.add(await face.load());
console.log(document.fonts.check('12px "Chart Mono"'));
```

```output
fonts settled: loaded
true
```

This needs a browser and the font file, so the output shown is what a successful load prints; it was not run here. `document.fonts.ready` resolves once pending font loads finish — useful before measuring text, drawing on a canvas, or taking screenshots in tests. `check()` reports whether text in that font could render now without loading anything.

## In real systems

Most production sites combine: one or two preloaded WOFF2 files for the first screen, `font-display: swap` or `optional`, a metric-adjusted fallback, and self-hosting. Next.js's `next/font` automates all four — it downloads Google fonts at build time, self-hosts them, generates the fallback overrides and sets `font-display`. Performance audits flag "ensure text remains visible during webfont load" when a face uses the default block behaviour.

## Trade-offs and alternatives

**System font stacks** (`system-ui, -apple-system, "Segoe UI", Roboto, sans-serif`) need no download at all, so they have no FOIT, FOUT or layout shift. Many products (GitHub, for instance) use them for body text. The trade-off is brand consistency: the text looks different on each platform.

Between the `font-display` values, the trade-off is time-to-readable text versus stability versus brand fidelity. `block` favours fidelity, `swap` favours immediate text and fidelity at the cost of stability, `optional` favours stability, and `fallback` sits between.

## Common mistakes

> [!MISTAKE] Preloading a font without `crossorigin`
> The preload is made in a different request mode from the real font request, so the browser cannot use it and downloads the font a second time. Always add `crossorigin` to font preloads.

**Preloading every weight and style.** Preloads are high priority. Preloading six font files can delay the CSS and the LCP image. Preload only what the first screen uses.

**Using `swap` and ignoring layout shift.** A late swap can move content the user is reading. Pair `swap` with a metric-matched fallback, or use `optional`.

**Using a font only through a CSS file loaded late.** If `@font-face` lives in a non-critical stylesheet, the font cannot be discovered until that file loads. Put `@font-face` for first-screen fonts in the critical CSS.

**Icon fonts with `swap`.** The fallback shows wrong characters. Use `block` for icon fonts, or switch to SVG icons.

## Interview perspective

**"What are FOIT and FOUT?"** FOIT: text invisible while the font loads (block period). FOUT: text shown in a fallback and swapped later (swap period). Then explain `font-display` as the way to choose.

**"Why are fonts discovered late?"** The browser downloads a font only after the render tree shows that visible text uses it, so it needs the HTML, the CSS and style calculation first. `preload` with `crossorigin` breaks that chain.

> [!INTERVIEW] Follow-up: which `font-display` value would you choose for a news site's body text?
> A good answer weighs readability (text must appear at once, so not `block`), stability (late swaps shift articles), and repeat visits (cached fonts). `optional` or `fallback` with a metric-matched fallback is a defensible choice; `swap` is fine if the fallback is tuned.

## Practice

1. Extend the model to add `auto` with Safari's historic behaviour (infinite block period) and print what a user sees at each moment when the font arrives at 5 seconds.
2. For a page using three weights of one font, compare preloading all three, preloading one, and switching to a variable font. Which requests reach the first screen sooner?
3. Write a `@font-face` and fallback setup for a heading font where a late swap must never move the layout.

```quiz
Q: When does the browser normally start downloading a web font declared with `@font-face`?
- [ ] As soon as it parses the `@font-face` rule
- [x] When style calculation shows that rendered text uses that font
- [ ] After the `load` event
- [ ] When the HTML parser reaches `<body>`
> Fonts are fetched lazily, only when some visible text needs them, which requires the DOM, the CSSOM and computed styles. That is why they arrive late and why `preload` helps.
```

```quiz
Q: A font with `font-display: fallback` arrives 5 seconds after rendering starts. What does the user see?
- [ ] Invisible text for 5 seconds, then the web font
- [ ] Fallback text, swapped to the web font at 5 seconds
- [x] Fallback text for the whole page view
- [ ] Invisible text for the whole page view
> `fallback` has a very short block period and a swap period of about 3 seconds. A font that arrives after the swap period ends is not used for this page view. The second answer describes `swap`.
```

```quiz
Q: Why must a font preload include the `crossorigin` attribute?
- [ ] Fonts are always served from another origin
- [ ] Without it the preload is ignored
- [x] Fonts are fetched in CORS mode, so a non-CORS preload does not match and the font is downloaded twice
- [ ] It makes the preload high priority
> The preload cache matches requests by mode. A preload without `crossorigin` is a no-CORS request, while the real font fetch is CORS, so the preloaded response is not reused — even for same-origin fonts.
```

## Quick revision {#quick-revision}

- Fonts download only when the render tree shows visible text uses them: HTML → CSS → style → font (late).
- `<link rel="preload" as="font" type="font/woff2" crossorigin>` for first-screen fonts; `crossorigin` always.
- Periods: block (invisible), swap (fallback, replace if arrives), failure (keep fallback).
- FOIT = block period; FOUT = swap.
- `font-display`: `auto` (≈block), `block` (~3 s block, infinite swap), `swap` (≈0 block, infinite swap), `fallback` (~100 ms block, ~3 s swap), `optional` (~100 ms block, no swap).
- Reduce swap shift: `size-adjust`, `ascent-override`, `descent-override`, `line-gap-override` on a local fallback.
- Smaller fonts: WOFF2, subsetting, `unicode-range`, variable fonts, self-hosting.
- `document.fonts.ready`, `FontFace.load()`, `document.fonts.check()`.

## Key takeaways {#key-takeaways}

- Web fonts are on the critical path's tail: discovered only after style calculation.
- The browser hides text (FOIT) or shows a fallback (FOUT) while a font loads; `font-display` chooses how long each lasts.
- `swap` gives immediate text but late swaps; `optional` gives stability; `block` is for icon fonts.
- Preload only first-screen fonts, always with `crossorigin`.
- Metric-matched fallbacks make swaps nearly invisible and prevent layout shift.
