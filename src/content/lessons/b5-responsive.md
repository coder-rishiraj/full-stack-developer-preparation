---
summary: Responsive design means one page that works on a 320-pixel phone and a 2560-pixel monitor. You will learn why the viewport meta tag exists, how to write mobile-first CSS with media queries, how to make type and spacing scale smoothly with `clamp()`, and how to keep layouts usable on touch screens.
difficulty: beginner
minutes: 50
objectives:
  - Explain what the viewport meta tag does and what breaks without it
  - Write mobile-first CSS with `min-width` media queries and justify the order of rules
  - Choose breakpoints from content rather than device lists, and use em-based or range-syntax queries correctly
  - Use media features such as `hover`, `pointer` and `prefers-reduced-motion` to adapt to input and user settings
  - Build fluid type and spacing with `clamp()` and calculate the slope and intercept of a fluid value
---

## Introduction

People open the same web page on a phone held upright, a tablet turned sideways, a laptop, and a monitor wider than two laptops side by side. In the early smartphone years many companies solved this by building two sites: `www.example.com` for desktops and `m.example.com` for phones. Every feature had to be built twice, links shared from one device broke on the other, and anything in between, like tablets, got whichever version was least wrong.

**Responsive design** is the alternative: one HTML document, one set of URLs, and CSS that adapts the layout to the space available. The term comes from Ethan Marcotte's 2010 article, which named three ingredients: **fluid grids** (widths in relative units instead of fixed pixels), **flexible images** (images that shrink with their container), and **media queries** (CSS rules that apply only when the screen meets a condition). Those three ideas are still the core, and modern CSS adds better tools on top: flexbox and grid that adapt without any query, `clamp()` for values that scale smoothly, and [[b5-container-queries]] for components that respond to their own container.

This lesson covers the page-level toolkit. It teaches three nested concepts in detail: the **mobile-first** way of ordering CSS, **media queries** themselves, and **fluid type and spacing**.

## Before you start

- [[b5-units]] — you need to know what `px`, `rem`, `em`, `%` and `vw` mean. The lesson recaps the parts that matter.
- [[b5-flexbox]] and [[b5-grid]] — the layouts you will be rearranging at different sizes. Knowing that grid can say `repeat(3, 1fr)` is enough.
- [[b5-cascade]] — media queries add no specificity, so source order decides which rule wins. That is the reason mobile-first ordering works.

## The intuition

Think of water poured into different containers. Water does not need a separate recipe for a glass and a bucket; it takes the shape of whatever holds it. A responsive layout aims for the same thing: most of the adaptation should come from fluid behaviour (percentages, `fr` units, wrapping flex rows, `clamp()`), and only a few deliberate **breakpoints** should change the structure, for example moving a sidebar from below the content to beside it.

The analogy stops working in one place: water has no opinion about its shape, but a layout does. A paragraph stretched across a 2000-pixel monitor is technically fluid and practically unreadable, because lines longer than about 75 characters are hard to follow. Responsive design is fluid behaviour *with limits*, which is why `max-width` and `clamp()` appear everywhere in this lesson.

## The viewport meta tag

Before any media query can work on a phone, the page must opt out of a compatibility trick. When the iPhone launched in 2007, almost no site was built for a narrow screen. So mobile browsers pretend the screen is about 980 CSS pixels wide, lay the page out at that width, and zoom out to fit. Desktop-only sites looked tiny but intact.

A responsive page has to tell the browser it does not need that trick:

```html title="index.html"
<meta name="viewport" content="width=device-width, initial-scale=1">
```

`width=device-width` sets the **layout viewport** (the width CSS lays out against) to the device's width in CSS pixels, typically 360–430 on current phones. `initial-scale=1` starts the page unzoomed. Without this tag, `@media (min-width: 768px)` matches on a phone because the browser believes the screen is 980 pixels wide, and your carefully designed mobile layout never appears.

Do not add `maximum-scale=1` or `user-scalable=no`. They stop users from pinch-zooming, which fails people with low vision, and modern iOS Safari ignores them for that reason.

## Fluid foundations

Three habits make most layouts adapt before you write a single query.

**Flexible images.** An image's intrinsic width can exceed its container, causing horizontal scroll. One rule fixes it everywhere:

```css title="base.css"
img, video {
  max-width: 100%;
  height: auto;
}
```

`max-width: 100%` lets the image be smaller than its natural size but never wider than its container; `height: auto` keeps the aspect ratio. Serving a smaller *file* to small screens is a separate concern handled by `srcset` and `sizes` ([[b3-srcset-sizes]]).

**Relative widths with limits.** Instead of `width: 960px`, write `width: min(100% - 2rem, 70rem)` or `max-width: 70rem; margin-inline: auto`. The container fills small screens (minus a gutter) and stops growing on large ones.

**Intrinsic layouts.** Grid can choose its own column count: `grid-template-columns: repeat(auto-fit, minmax(16rem, 1fr))` produces one column on a phone and four on a wide monitor with no media query at all ([[b5-auto-fit-fill]]). Flex rows with `flex-wrap: wrap` behave similarly.

Media queries are for the changes these cannot express: moving navigation into a menu, changing reading order, showing a second panel.

## Mobile-First {#b5-mobile-first}

**Mobile-first** is a way of writing responsive CSS: the base styles, outside any media query, describe the smallest screen, and `min-width` media queries *add* layout as more space becomes available. The opposite, **desktop-first**, writes the wide layout as the base and uses `max-width` queries to undo parts of it for smaller screens.

Here is the same card grid written both ways.

```css title="mobile-first.css"
.cards {
  display: grid;
  gap: 1rem;                       /* one column by default */
}

@media (min-width: 40em) {
  .cards { grid-template-columns: repeat(2, 1fr); }
}

@media (min-width: 64em) {
  .cards { grid-template-columns: repeat(3, 1fr); }
}
```

```css title="desktop-first.css"
.cards {
  display: grid;
  gap: 1rem;
  grid-template-columns: repeat(3, 1fr);
}

@media (max-width: 63.99em) {
  .cards { grid-template-columns: repeat(2, 1fr); }
}

@media (max-width: 39.99em) {
  .cards { grid-template-columns: 1fr; }
}
```

Both produce one column below 40em (640px at the default 16px font size), two columns up to 64em, and three above. The difference is in how the rules relate to each other.

### Why the order works

Media queries add no specificity. `.cards` inside `@media` has the same specificity as `.cards` outside it, so when both apply, the one later in the file wins. In the mobile-first file at a 1200-pixel viewport, all three rules match and the last one, three columns, wins. At 800 pixels the third rule does not match, so the second wins. Each query only has to say what changes from the size below it.

If you reversed the source order, putting the `64em` block before the `40em` block, a 1200-pixel screen would match both and the later `40em` rule would win: two columns on a wide screen. Mobile-first `min-width` queries must go from smallest to largest.

### Why mobile-first is usually preferred

**Small screens get the simplest CSS.** A phone needs only the base rules. In desktop-first code the phone parses the full desktop layout and then a stack of overrides, and every override has to reset properties precisely (`float: none`, `width: auto`, `grid-template-columns: 1fr`). Forgetting one reset leaves a desktop property leaking into the mobile layout, and that is the most common desktop-first bug.

**The base case is the most constrained.** Designing for 360 pixels first forces decisions about what content matters. Adding a sidebar when space allows is easier than deciding what to remove later.

**Stacked is the natural default.** Block elements already stack vertically in normal flow. Mobile-first CSS leans on that default; desktop-first CSS fights it and then undoes the fight.

**Graceful failure.** If a browser does not understand a media query, it skips the block. In mobile-first CSS that leaves a usable single-column layout.

Mobile-first does not mean "phones only" or "design the phone first and neglect the desktop". It is about which layout is the *default in the code*. Desktop-first is still reasonable when retrofitting responsiveness onto an existing desktop site, where rewriting the base is too expensive.

> [!TIP] Notice the `.99` in the desktop-first file
> `max-width: 63.99em` avoids an overlap with `min-width: 64em`, since both bounds are inclusive. The range syntax in the next section, `(width < 64em)`, removes the need for that trick.

## Media Queries {#b5-media-queries}

A **media query** is a condition about the device or environment. CSS inside `@media <condition> { ... }` applies only while the condition is true, and the browser re-evaluates it whenever the condition might change, such as when the window is resized or a phone rotates. No JavaScript or page reload is involved.

### Anatomy

```css title="queries.css"
@media screen and (min-width: 48em) and (orientation: landscape) {
  .sidebar { display: block; }
}
```

A query has an optional **media type** (`screen`, `print`, or `all`, the default) and one or more **media features** in parentheses. `and` combines conditions, a comma means "or", and `not` negates a whole query. The media types `tv`, `handheld` and others from older specs are deprecated and match nothing in modern browsers. `print` is still useful: `@media print { nav { display: none; } }` hides navigation when the user prints.

### Width features and the range syntax

`min-width` and `max-width` test the viewport width, which includes the vertical scrollbar if there is one. Media Queries Level 4 added a **range syntax** that reads like maths:

```css title="range.css"
@media (width >= 40em) { /* same as min-width: 40em */ }
@media (width < 64em) { /* strictly below 64em; no .99 trick needed */ }
@media (40em <= width < 64em) { /* tablet band */ }
```

The range syntax is supported in Chrome and Edge 104+, Firefox 63+ and Safari 16.4+ (March 2023). If you must support older Safari, stay with `min-width`/`max-width`.

### Why em for breakpoints

A media query is evaluated before any element exists, so relative units in it cannot refer to an element's font size. `em` and `rem` in media queries both resolve against the **initial font size**, which is the user's browser default (16px unless they changed it), not against a `font-size` you set on `html`.

That makes em breakpoints follow the user's text-size preference. Someone who sets their browser default to 24px has text 1.5 times larger, so a 40em breakpoint moves from 640px to 960px. The layout switches to a single column earlier, exactly when large text would have made two columns cramped. A `640px` breakpoint ignores that preference. Pixel breakpoints are not wrong, and browser zoom (as opposed to the default font size setting) scales pixel breakpoints too, but em breakpoints handle both.

### Choosing breakpoints

Do not copy a list of device widths. There are thousands of devices and the list changes every year. Instead, start at a narrow width, widen the window slowly, and add a breakpoint where the design starts to look wrong: lines get too long, cards get too wide, a navigation bar has room for all its links. These are **content breakpoints**. Most sites need two to four. Adding more makes the CSS harder to reason about without improving the result, because fluid units handle the space between breakpoints.

### Beyond width: input and preferences

Some of the most useful features are not about size.

| Feature | Matches when | Typical use |
|---|---|---|
| `(hover: hover)` | The primary input can hover (a mouse) | Show hover-only effects only here |
| `(pointer: coarse)` | The primary pointer is imprecise (a finger) | Larger hit targets |
| `(any-pointer: fine)` | *Any* input is precise | A tablet with a stylus or trackpad |
| `(prefers-reduced-motion: reduce)` | The user asked the OS for less motion | Disable large animations ([[b5-prefers-reduced-motion]]) |
| `(prefers-color-scheme: dark)` | The OS is in dark mode | Dark theme ([[b5-theming]]) |
| `(orientation: portrait)` | Viewport height ≥ width | Rarely needed; width queries are clearer |

Width is a poor proxy for input type. A narrow window on a desktop has a mouse; a large tablet has a finger. So "touch-friendly" styles belong under `(pointer: coarse)`, not under a small `max-width`:

```css title="input.css"
.menu-item:hover { background: var(--hover); }

@media (hover: none) {
  /* No hover on this device: submenus must open on tap instead */
  .submenu-toggle { display: inline-flex; }
}

@media (pointer: coarse) {
  .menu-item { min-height: 44px; }
}
```

Never hide essential content or actions behind hover alone. On a touch screen there is no hover state; mobile browsers emulate one on tap, inconsistently.

### Media queries in other places

The same conditions appear outside CSS files: on `<link media="print" href="print.css">` (the browser still downloads the file, at low priority, without blocking rendering; see [[b3-css-media-queries-loading]]), in `<source media="...">` inside `<picture>`, and in JavaScript through `window.matchMedia('(width >= 40em)')`, which returns an object with a `matches` boolean and a `change` event. Use `matchMedia` only when behaviour, not styling, must change; styling belongs in CSS.

## Fluid Type & Spacing {#b5-fluid-type}

**Fluid type** means font sizes that grow smoothly with the viewport between a minimum and a maximum, instead of jumping at breakpoints. **Fluid spacing** applies the same idea to padding, margins and gaps. The tool for both is `clamp(MIN, PREFERRED, MAX)`, which returns the preferred value but never less than MIN or more than MAX ([[b5-clamp]] covers the function itself).

### Why not breakpoints for type

With breakpoints, a heading might be 1.75rem up to 768 pixels and 2.5rem above. At 767 pixels it is small; one pixel wider it jumps by 43%. Every width between breakpoints gets a size chosen for some other width. A fluid size gives every width an appropriate value with one declaration.

### Why not plain `vw`

`font-size: 4vw` is fluid, but it has two problems. It has no limits: 13px on a 320px phone and 77px on a 1920px monitor. Worse, it ignores the user. Browser zoom changes the viewport width in CSS pixels, so zooming a `vw`-sized heading barely changes it, and changing the default font size does nothing at all. Success criterion 1.4.4 of the Web Content Accessibility Guidelines (WCAG) requires text to be resizable to 200%, and pure `vw` type can fail it.

The fix is to combine a `rem` part, which follows user settings, with a `vw` part, which follows the viewport, and clamp the result:

```css title="type.css"
h1 {
  font-size: clamp(1.75rem, 1.2rem + 2.5vw, 3rem);
}
```

### Deriving the preferred value

A fluid value is a straight line: size = intercept + slope × viewport width. Suppose body text should be 16px at a 320px viewport and 24px at 1280px.

1. **Slope** = (24 − 16) / (1280 − 320) = 8 / 960 = 0.00833 pixels of font per pixel of viewport. Since `1vw` is 1% of the viewport, that is 0.833vw.
2. **Intercept** = 16 − 0.00833 × 320 = 13.33px = 0.8333rem.
3. **Result**: `clamp(1rem, 0.8333rem + 0.8333vw, 1.5rem)`.

You can check the arithmetic with a small script that does what the browser does at several widths:

```js title="fluid.js"
// Build a clamp() that grows linearly from minPx at minVw to maxPx at maxVw.
function fluidClamp(minPx, maxPx, minVw, maxVw, rootPx = 16) {
  const slope = (maxPx - minPx) / (maxVw - minVw);
  const interceptPx = minPx - slope * minVw;
  const r = (n) => Number(n.toFixed(4));
  return `clamp(${r(minPx / rootPx)}rem, ${r(interceptPx / rootPx)}rem + ${r(slope * 100)}vw, ` +
    `${r(maxPx / rootPx)}rem)`;
}

// What the browser resolves that clamp() to at a given viewport width.
function resolve(minPx, maxPx, minVw, maxVw, viewport) {
  const slope = (maxPx - minPx) / (maxVw - minVw);
  const preferred = minPx - slope * minVw + slope * viewport;
  return Math.min(Math.max(preferred, minPx), maxPx);
}

console.log(fluidClamp(16, 24, 320, 1280));
for (const vw of [320, 800, 1280, 1920]) {
  console.log(`${vw}px viewport -> ${resolve(16, 24, 320, 1280, vw).toFixed(2)}px`);
}
```

```output
clamp(1rem, 0.8333rem + 0.8333vw, 1.5rem)
320px viewport -> 16.00px
800px viewport -> 20.00px
1280px viewport -> 24.00px
1920px viewport -> 24.00px
```

At 800 pixels, halfway between the two anchors, the size is halfway between 16 and 24. Above 1280 pixels the maximum holds it at 24. Tools such as Utopia generate whole scales this way.

One caveat on zoom: because the `vw` part does not grow with zoom, a value whose maximum is much more than 2.5 times its minimum can still fail the 200% test at some widths. Keeping the ratio of MAX to MIN modest, as above (1.5×), keeps fluid type accessible.

### Fluid spacing

Spacing that stays fixed while type grows makes large screens feel cramped and small screens feel padded. Define a few fluid spacing steps as custom properties ([[b5-custom-properties]]) and use them everywhere:

```css title="space.css"
:root {
  --space-s: clamp(0.75rem, 0.65rem + 0.5vw, 1rem);
  --space-m: clamp(1rem, 0.8rem + 1vw, 1.5rem);
  --space-l: clamp(1.5rem, 1rem + 2.5vw, 3rem);
}

.section { padding-block: var(--space-l); }
.card { padding: var(--space-m); gap: var(--space-s); }
```

Section padding now grows from 24px to 48px across the range with no media query, and every component using the scale stays in proportion.

## Worked example: a responsive article layout

Requirements: a single column on phones; on wide screens, a sidebar beside the article; the article's line length never exceeds about 70 characters; type scales smoothly.

```html title="index.html"
<meta name="viewport" content="width=device-width, initial-scale=1">
<div class="layout">
  <article class="post">…</article>
  <aside class="sidebar">…</aside>
</div>
```

```css title="layout.css"
body {
  font-size: clamp(1rem, 0.8333rem + 0.8333vw, 1.5rem);
  line-height: 1.6;
}

.layout {
  display: grid;
  gap: clamp(1rem, 0.5rem + 2.5vw, 3rem);
  width: min(100% - 2rem, 80rem);  /* 1rem gutter each side on small screens */
  margin-inline: auto;
}

.post { max-width: 70ch; }

@media (width >= 60em) {
  .layout { grid-template-columns: minmax(0, 1fr) 18rem; }
}
```

At 375 pixels: one grid column, body text about 16.5px, 1rem gutters. At 1100 pixels (above 60em at default settings): the sidebar takes 18rem and the article takes the rest, capped at 70 characters. `minmax(0, 1fr)` instead of `1fr` stops a long URL in the article from forcing the column wider than the screen ([[b5-min-width-zero]]). A user with a 24px default font size crosses the breakpoint at 1440 pixels instead, so their larger text never gets squeezed beside a sidebar. This was reasoned from the specifications, not run in a browser here.

## In real systems

- **Design systems** define breakpoints and fluid spacing as tokens ([[b5-design-tokens]]), so every team uses the same few values. Tailwind's `sm:`, `md:`, `lg:` prefixes are mobile-first `min-width` queries ([[b5-tailwind]]).
- **Component libraries** increasingly use container queries for cards and widgets and keep media queries for page shell decisions such as navigation and sidebars.
- **Performance**: responsive images (`srcset`, `<picture>`) matter more than CSS for mobile speed, because images are usually most of the bytes. Hiding a large element with `display: none` on mobile does not stop its image from downloading if it is an `<img>`.
- **Testing**: device emulation in DevTools covers width and touch, but real phones show things emulation misses: the virtual keyboard shrinking the viewport, browser toolbars changing `100vh` ([[b5-viewport-units]]), and real tap accuracy.

## Trade-offs and alternatives

| Approach | Strength | Cost |
|---|---|---|
| Responsive (this lesson) | One codebase and URL set | CSS complexity; every device downloads the same HTML |
| Adaptive / dynamic serving (server sends different HTML per user agent) | Can send much less to phones | User-agent detection is fragile; caches need `Vary` headers |
| Separate mobile site (`m.`) | Fully tailored | Duplicate work, broken shared links, SEO complications |
| Native apps | Full device integration | Separate codebases per platform |

Responsive design is the default for websites and web apps. Its main limit is that it adapts presentation, not content: if mobile users truly need a different product, CSS cannot provide that.

## Common mistakes

> [!MISTAKE] Forgetting the viewport meta tag
> Every `min-width` query seems to match on a phone and text is tiny. The browser is laying out at about 980 pixels. Add `<meta name="viewport" content="width=device-width, initial-scale=1">`.

**Fixed widths causing horizontal scroll.** A `width: 400px` element on a 360-pixel screen overflows. Use `max-width`, `min()`, or percentages. In DevTools, find the culprit by checking which element is wider than the viewport.

**Mobile-first queries in the wrong order.** `min-width` blocks must go from small to large, or a smaller breakpoint's rule overrides a larger one on wide screens.

**Using width as a proxy for touch.** Putting tap-friendly sizes under `max-width: 768px` leaves touch laptops and large tablets with small targets. Use `(pointer: coarse)` and `(hover: none)`.

**Tiny touch targets.** WCAG 2.2 criterion 2.5.8 (level AA) asks for targets of at least 24×24 CSS pixels or enough spacing around them; 2.5.5 (level AAA) and Apple's guidelines recommend 44×44. Padding counts toward the target, so you can enlarge the hit area without enlarging the icon.

**Fluid type with plain `vw`.** Unbounded and unzoomable. Always combine with `rem` inside `clamp()`.

**Too many breakpoints.** Five breakpoints for named devices produce CSS no one can predict. Let fluid units do the work and add breakpoints only where content breaks.

## Interview perspective

**"Mobile-first or desktop-first, and why?"** A strong answer explains the mechanism: base styles are the simplest layout, `min-width` queries layer on additions, source order plus equal specificity makes it work, and small devices avoid parsing and undoing desktop rules. Mention when desktop-first is pragmatic (retrofitting).

**"How would you turn a three-column layout into one column on phones?"** Mobile-first grid with `repeat(auto-fit, minmax(…, 1fr))` and no query, or explicit `min-width` breakpoints. Bonus points for `minmax(0, 1fr)` and container queries if the component is reused in narrow places.

**"rem or em?"** `rem` is relative to the root font size and stays consistent; `em` is relative to the element's own font size (the parent's for `font-size`) and compounds when nested. In media queries both use the browser's initial font size.

**Follow-ups** often probe fluid type ("why `clamp()` with a `rem` term?"), `srcset` versus CSS for images, and container versus media queries. A common misconception to avoid: "more breakpoints make a site more responsive".

## Practice

1. Take a desktop-first stylesheet with three `max-width` queries and rewrite it mobile-first. Count how many override declarations disappear.
2. Calculate a `clamp()` for an `h2` that is 24px at 360px and 40px at 1440px. Check it with the script above.
3. Build a navigation bar that shows all links when `(width >= 48em) and (hover: hover)` and a menu button otherwise. Test it with DevTools touch emulation.
4. Set your browser's default font size to 24px and find which breakpoints in a site you built now trigger at the wrong time.

```quiz
Q: A mobile-first stylesheet has `@media (min-width: 64em) { .grid { columns: 3 } }` followed by `@media (min-width: 40em) { .grid { columns: 2 } }`. What does a 1200px-wide screen show (default font size)?
- [ ] 3 columns, because 64em is the closest breakpoint
- [x] 2 columns, because both queries match and the later rule wins
- [ ] 3 columns, because rules inside a larger breakpoint have higher specificity
> At 1200px both conditions are true. Media queries add no specificity, so the later declaration wins. Mobile-first `min-width` blocks must be ordered from smallest to largest.
```

```quiz
Q: Why is `font-size: clamp(1rem, 0.8rem + 1vw, 1.5rem)` better than `font-size: 2.5vw`?
- [ ] `vw` units are not supported on mobile browsers
- [ ] `clamp()` is faster for the browser to compute
- [x] The `rem` parts respect the user's font settings and zoom, and the bounds stop the text getting too small or too large
> `vw` depends only on the viewport, so it ignores the default font size and barely responds to zoom, and it has no limits. Mixing `rem` in and clamping fixes both. `vw` is supported everywhere; speed is not the issue.
```

```quiz
Q: Your page has no viewport meta tag. On a 390px-wide phone, does `@media (min-width: 768px)` match?
- [x] Yes, because the browser lays the page out in a virtual viewport of about 980px
- [ ] No, because the phone is 390px wide
- [ ] Only in landscape orientation
> Without `width=device-width`, mobile browsers use a wide layout viewport (about 980 CSS pixels) and zoom out. Queries test that layout viewport, so desktop rules apply on the phone.
```

## Quick revision {#quick-revision}

- Responsive = fluid grids + flexible images + media queries, one HTML document for all devices.
- `<meta name="viewport" content="width=device-width, initial-scale=1">` is required; without it phones lay out at about 980px. Never disable zoom.
- `img { max-width: 100%; height: auto; }`; containers with `min(100% - 2rem, 70rem)`; grids with `auto-fit` + `minmax()`.
- Mobile-first: base = small screen, `min-width` queries add, ordered small to large. Works because queries add no specificity.
- Range syntax `(40em <= width < 64em)`: Chrome 104+, Firefox 63+, Safari 16.4+.
- `em`/`rem` in media queries use the browser's initial font size, so em breakpoints follow the user's text-size setting.
- Breakpoints come from content, two to four is typical.
- Adapt to input with `hover` and `pointer`, to preferences with `prefers-reduced-motion` and `prefers-color-scheme`.
- Fluid value = intercept + slope × viewport; `clamp(min-rem, intercept-rem + slope-vw, max-rem)`. Never plain `vw`.
- Touch targets: 24×24 minimum (WCAG 2.2 AA), 44×44 recommended.

## Key takeaways {#key-takeaways}

- Most responsiveness should come from fluid layout; breakpoints are for structural changes only.
- The viewport meta tag is the switch that makes media queries meaningful on phones.
- Mobile-first CSS is shorter and safer because each query only adds what changes, and source order resolves conflicts.
- Choose breakpoints where your content breaks, write them in `em`, and test with a larger default font size.
- Width does not tell you whether the user has a mouse or a finger; ask with `hover` and `pointer`.
- `clamp()` with a `rem` + `vw` preferred value gives smooth, bounded, accessible type and spacing.
