---
summary: CSS lengths come in absolute and relative flavours, and the unit you pick decides what a size follows when the user zooms, changes their default font size, or resizes the window. You will learn what px, em, rem, %, the viewport units and clamp() really resolve to, and how to choose between them.
difficulty: beginner
minutes: 40
objectives:
  - Explain what px, em and rem resolve to and why em compounds through nesting
  - Choose rem, em or px for font sizes, spacing, borders and media queries and justify the choice
  - Compare vw/vh with the small, large and dynamic viewport units and pick the right one for full-height layouts
  - Write a clamp() expression for fluid type and calculate the size it produces at a given viewport width
  - Debug sizing bugs caused by compounding em, 100vh on mobile and font sizes that ignore user settings
---

## Introduction

Every size in CSS is a number plus a **unit**: `16px`, `1.5rem`, `50%`, `100vh`. The number is the easy part. The unit is the decision that matters, because it says *what the size is measured against*. A `16px` margin stays 16 CSS pixels no matter what. A `1rem` margin follows the user's preferred font size. A `1em` margin follows the font size of the element it sits on. A `5vw` margin follows the width of the browser window.

Those choices have real consequences. A user who sets their browser's default font size to 20px because they have low vision expects text to grow; font sizes written in `px` ignore that setting. A hero section given `height: 100vh` looks perfect on a laptop and gets its bottom cut off behind the address bar on a phone. A nested list styled with `font-size: 0.8em` gets smaller at every level until the fourth level is unreadable. None of these are browser bugs; each is a unit doing exactly what it was defined to do.

This lesson covers the units you will use daily, grouped by what they measure against, then the three areas the curriculum singles out: choosing between `px`, `rem` and `em`; the viewport units including the newer `svh`, `lvh` and `dvh`; and `clamp()`, which lets one value scale smoothly between a minimum and a maximum.

## Before you start

- [[b5-box-model]] — widths, padding and margins are what most lengths are applied to.
- [[b5-inheritance]] — `font-size` is inherited, which is the root of how `em` and `rem` behave.
- [[b5-cascade]] — helpful for understanding which `font-size` declaration an element ends up with.

## The intuition

Think of units as answering the question "relative to what?".

- An **absolute** unit is like a ruler: 10 centimetres is 10 centimetres whatever you measure.
- A **font-relative** unit is like saying "two hand-widths": the result depends on whose hand. `em` uses the current element's hand, `rem` always uses the hand of the root element (`<html>`).
- A **viewport-relative** unit is like "a tenth of the room": move to a bigger room and the size grows.
- A **percentage** is "half of the box I'm in", where *which property of which box* depends on the property you are setting.

The analogy breaks in one place: CSS "absolute" units are not physical. A CSS `px` is not a device pixel and `1cm` on screen is rarely a real centimetre, as the next section explains.

## Absolute units and the CSS pixel

The absolute units are `px`, `cm`, `mm`, `Q`, `in`, `pt` and `pc`, and they are all fixed ratios of each other: `1in = 96px = 72pt = 2.54cm`. On screens, `px` is the anchor; the physical units are derived from it, so `1cm` is exactly `37.8px` whatever the monitor's real size. Only in print does the browser try to make `1cm` a real centimetre.

The **CSS pixel** (also called the reference pixel) is an abstract unit. On a phone with a device pixel ratio of 3, one CSS pixel covers a 3×3 block of physical pixels. Browser zoom changes the ratio too: at 200% zoom, a `100px` box covers twice as many device pixels. This is why `px` is not as "fixed" as it looks — it scales with zoom — but it does **not** scale with the user's *default font size* preference, which is a separate setting. That distinction is the whole argument for `rem` below.

## Font-relative units

| Unit | Relative to |
|---|---|
| `em` | The element's own computed `font-size` (for `font-size` itself: the parent's) |
| `rem` | The root element's (`<html>`) computed `font-size` |
| `ch` | Width of the "0" glyph in the element's font |
| `ex` | x-height of the element's font |
| `lh` / `rlh` | Computed `line-height` of the element / of the root (Baseline 2023) |
| `cap` | Cap height of the element's font (newer; check support) |

`ch` is the useful one beyond `em` and `rem`: `max-width: 65ch` limits a paragraph to roughly 65 characters per line, which [[b5-typography]] uses for readable line lengths. It is approximate because most fonts are proportional and not every character is as wide as "0".

## Percentages

`%` is not a single rule; each property defines what it is a percentage *of*:

| Property | `%` refers to |
|---|---|
| `width`, `padding`, `margin` (all four sides) | Width of the containing block |
| `height` | Height of the containing block, only if that height is definite; otherwise behaves like `auto` |
| `font-size` | Parent's font size |
| `line-height` | Element's own font size (computed once, then inherited as a length) |
| `transform: translate()` | The element's own border box |

Two rows surprise people. Vertical `padding` and `margin` percentages use the containing block's **width**, which is why the old `padding-top: 56.25%` trick produced 16:9 boxes (today, use `aspect-ratio: 16 / 9`). And `height: 50%` does nothing inside a parent whose height is `auto`, because there is no definite height to take half of.

## px vs rem vs em {#b5-px-rem-em}

`px`, `rem` and `em` are the three units you will choose between most often. **`px`** is a fixed CSS pixel. **`rem`** ("root em") is a multiple of the root element's font size. **`em`** is a multiple of the current element's font size. They look interchangeable on a default setup, where the root font size is 16px and `1rem = 16px`, but they behave differently the moment something changes.

### How each one resolves

The browser resolves relative lengths to pixels during style computation. For `rem`, it looks at the computed `font-size` of `<html>`. If you have not set one, that is the user's default font size, which is 16px in every major browser out of the box but can be changed in browser settings. For `em`, it looks at the element's own computed `font-size` — with one exception: when `em` is used *in the `font-size` property itself*, it refers to the **parent's** font size (otherwise the definition would be circular).

```css title="resolve.css"
html    { font-size: 100%; }        /* = user default, 16px unless changed */
.card   { font-size: 1.25rem;       /* 20px */
          padding: 1em; }           /* 1 × the card's own 20px = 20px */
.card p { font-size: 0.9em;         /* 0.9 × parent's 20px = 18px */
          margin-bottom: 1em; }     /* 1 × the p's own 18px = 18px */
.badge  { padding: 0.5rem; }        /* 0.5 × 16px = 8px, wherever it sits */
```

Walk through it: the card's font size comes from the root (20px). Its padding is in `em`, so it uses the card's own 20px. The paragraph's font size is in `em`, so it uses the parent's 20px and becomes 18px; the paragraph's margin then uses the paragraph's own 18px. The badge uses `rem`, so it is 8px of padding no matter how deeply it is nested.

### em compounds

Because `font-size` is inherited and `em` in `font-size` multiplies the parent's size, nested `em` font sizes multiply:

```css title="compound.css"
li { font-size: 0.8em; }
```

A top-level `li` is `0.8 × 16 = 12.8px`. An `li` inside it is `0.8 × 12.8 = 10.24px`, the next `8.19px`, then `6.55px`. Every level shrinks. Writing `font-size: 0.8rem` instead gives every `li` 12.8px regardless of depth. This compounding is the main reason **font sizes are usually written in `rem`**.

### Why not px for text

If the user changes their default font size from 16px to 24px, every `rem` value grows by 50%. A `font-size: 16px` stays 16px. Browser zoom would still enlarge it, but zoom enlarges *everything* and can force horizontal scrolling, while a larger default font size lets text grow inside a layout that still fits. Web Content Accessibility Guidelines (WCAG) 2.x success criterion 1.4.4 requires text to be resizable to 200% without loss of content; `rem`-based type is the straightforward way to respect the font-size preference as well as zoom.

A related trap: setting `html { font-size: 62.5%; }` so that `1rem = 10px` makes arithmetic easy and still respects user settings (it is a percentage of their default). Setting `html { font-size: 10px; }` throws the preference away for the whole site.

### When em is the right choice

`em` is right when a size should **scale with the component's own text**. Button padding in `em` keeps a small button and a large button proportionally padded when only their `font-size` differs. An icon sized `1em × 1em` matches the text next to it. A gap between a heading and its paragraph in `em` grows with the heading.

```css title="button.css"
.btn       { font-size: 1rem; padding: 0.5em 1em; border-radius: 0.25em; }
.btn--lg   { font-size: 1.25rem; }  /* padding and radius scale automatically */
```

### When px is still right

Use `px` for things that should not grow with text: `1px` borders and hairlines, box shadows, small fixed offsets. A 1px border scaled to 1.5px on a bigger default font just looks blurry.

### Media queries

Inside a media query, `em` and `rem` both refer to the **initial** font size (the user's default), not to anything you set on `html`, because media queries are evaluated outside the cascade. Writing breakpoints in `em` (for example `@media (min-width: 48em)`) makes layouts switch earlier when a user enlarges their default font, so text never gets squeezed into a narrow column. Historically Safari handled `px` breakpoints inconsistently with zoom; modern browsers treat them consistently, so the remaining argument for `em` breakpoints is the font-size preference.

| Use | Default unit | Why |
|---|---|---|
| Font sizes | `rem` | Follows user preference, no compounding |
| Component padding tied to its text | `em` | Scales with the component's font size |
| Layout spacing (gaps, section padding) | `rem` | Consistent rhythm that grows with preference |
| Borders, shadows, hairlines | `px` | Should stay crisp and thin |
| Breakpoints | `em` (or `rem`) | Responds to the font-size preference |
| Readable line length | `ch` | Tied to character width |

## Viewport units (vw, svh) {#b5-viewport-units}

**Viewport units** size things relative to the browser's viewport — the visible area the page is laid out in. `1vw` is 1% of the viewport's width and `1vh` is 1% of its height. They let a hero section fill the screen or a heading scale with the window without any JavaScript. On mobile, though, "the height of the viewport" is not one number, and that is why the newer `svh`, `lvh` and `dvh` units exist.

### The classic units

| Unit | Meaning |
|---|---|
| `vw` / `vh` | 1% of viewport width / height |
| `vmin` / `vmax` | 1% of the smaller / larger of the two |
| `vi` / `vb` | 1% of the viewport in the inline / block direction (follows `writing-mode`) |

One desktop gotcha: `100vw` includes the width of a classic vertical scrollbar. A `width: 100vw` element on a page that scrolls is therefore wider than the space available and causes a small horizontal scrollbar. `width: 100%` on a block element is usually what you want.

### The mobile height problem

Mobile browsers show a toolbar and address bar that collapse as you scroll down and reappear as you scroll up. The viewport height changes as that happens. If `vh` tracked it live, every element sized in `vh` would resize mid-scroll, causing layout jumps. So browsers defined `100vh` as the **largest** possible viewport: the height with the toolbars retracted. When the page first loads and the toolbars are showing, a `height: 100vh` hero is taller than the visible area and its bottom — often the call-to-action button — sits under the browser chrome.

For years developers worked around this with JavaScript that measured `window.innerHeight` and wrote it into a custom property. CSS Values and Units Level 4 added three sets of units instead, Baseline across major browsers since 2023:

| Unit | Viewport it uses | Behaviour |
|---|---|---|
| `svh` / `svw` | **Small** viewport: toolbars fully shown | Never hidden behind chrome; may leave a gap when toolbars retract |
| `lvh` / `lvw` | **Large** viewport: toolbars retracted | Same as classic `vh` in practice |
| `dvh` / `dvw` | **Dynamic** viewport: whatever is visible now | Tracks the toolbars as they move |

There are matching `svmin`, `dvmax` and so on. On desktop, where the viewport does not change with scrolling, all three equal `vh`.

### Choosing between them

```css title="hero.css"
.hero {
  min-height: 100vh;   /* fallback for old browsers */
  min-height: 100svh;  /* always fully visible on first paint */
}
.app-shell {
  height: 100dvh;      /* chat-style app that must exactly fill the screen */
}
```

The two declarations in `.hero` rely on the cascade: a browser that does not understand `svh` drops the second declaration as invalid and keeps the first.

`svh` is the safe default for "fill the first screen": content is never hidden, at the cost of a little extra space when the toolbars collapse. `dvh` matches the visible area exactly, which suits fixed app shells, but it means the element resizes as the toolbars move, which triggers layout and can look jumpy if large parts of the page depend on it. `lvh` is rarely what you want for content that must be visible. Using `min-height` rather than `height` for content sections avoids clipping when content is taller than the screen.

The on-screen keyboard is a separate matter: by default most mobile browsers do not shrink these units when the keyboard opens. The `interactive-widget` key in the viewport `<meta>` tag and the VirtualKeyboard API control that behaviour; support varies by browser, so test on devices.

### Viewport units for type

`font-size: 5vw` scales text with the window, but on its own it is a bad idea: on a 320px phone it is 16px, on a 2560px monitor it is 128px, and — more seriously — text sized purely in `vw` barely grows when the user zooms on desktop: zooming to 200% halves the viewport's width in CSS pixels, so `5vw` halves in CSS pixels while each CSS pixel doubles, and the text stays about the same physical size. It also ignores the default font-size preference entirely. The fix is to combine viewport units with `rem` and bound them, which is the job of `clamp()`.

## clamp() & Fluid Values {#b5-clamp}

`clamp(MIN, PREFERRED, MAX)` is a CSS function that returns the preferred value, but never less than the minimum and never more than the maximum. It is exactly `max(MIN, min(PREFERRED, MAX))`. Its main use is **fluid values**: sizes that grow smoothly with the viewport between two limits, instead of jumping at media-query breakpoints.

### The building blocks: calc(), min(), max()

`calc()` does arithmetic across units: `calc(100% - 2rem)`, `calc(1rem + 2vw)`. `min(a, b)` picks the smaller value and `max(a, b)` the larger, resolved at layout time once each value is known in pixels. `width: min(100%, 60rem)` reads as "full width, but never more than 60rem" — one line instead of `width: 100%; max-width: 60rem`. Inside `min()`, `max()` and `clamp()` you can write math without wrapping it in `calc()`.

### Fluid type with clamp()

```css title="fluid.css"
h1 {
  font-size: clamp(1.75rem, 1.2rem + 2.5vw, 3rem);
}
```

On a narrow phone, `1.2rem + 2.5vw` is below `1.75rem`, so the heading is `1.75rem`. As the window widens, the preferred value grows until it passes `3rem`, where it stops. In between, the size changes continuously with width.

The preferred value deliberately mixes `rem` and `vw`. The `rem` part means the size still responds to the user's default font size; a preferred value of pure `vw` would not. WCAG 1.4.4 is the concern here: if the maximum is more than about 2.5 times the minimum, zooming to 200% may not double the text, because the `vw` part shrinks relative to the zoomed layout. Keeping the min-to-max ratio modest and always including a `rem` term avoids the problem.

### Deriving the middle value

You usually know the endpoints you want: "18px at a 360px viewport, 24px at 1280px". The preferred value is the straight line through those two points. The slope is `(24 − 18) / (1280 − 360)` pixels of font per pixel of viewport; multiplying by 100 gives it in `vw`. The intercept is what that line gives at a 0px viewport. This script does the arithmetic and then checks what a browser would compute at several widths:

```js title="fluid-clamp.js"
// Build a clamp() that grows linearly from minPx at minVw to maxPx at maxVw.
function fluid(minPx, maxPx, minVw, maxVw, root = 16) {
  const slope = (maxPx - minPx) / (maxVw - minVw);      // px per px of viewport
  const intercept = minPx - slope * minVw;              // px at a 0px viewport
  const r = (n) => Number(n.toFixed(4));
  return `clamp(${r(minPx / root)}rem, ${r(intercept / root)}rem + ${r(slope * 100)}vw, ` +
    `${r(maxPx / root)}rem)`;
}

// What the browser would compute for that clamp() at a given viewport width.
function resolve(minPx, maxPx, minVw, maxVw, vw) {
  const slope = (maxPx - minPx) / (maxVw - minVw);
  const preferred = minPx - slope * minVw + slope * vw;
  return Math.min(Math.max(preferred, minPx), maxPx);
}

console.log(fluid(18, 24, 360, 1280));
for (const vw of [320, 360, 820, 1280, 1600]) {
  console.log(`${vw}px viewport -> ${resolve(18, 24, 360, 1280, vw).toFixed(2)}px`);
}
```

```output
clamp(1.125rem, 0.9783rem + 0.6522vw, 1.5rem)
320px viewport -> 18.00px
360px viewport -> 18.00px
820px viewport -> 21.00px
1280px viewport -> 24.00px
1600px viewport -> 24.00px
```

Below 360px the minimum holds, above 1280px the maximum holds, and halfway (820px) gives exactly the midpoint, 21px. The script assumes a 16px root; if the user's default is larger, the `rem` parts grow and the whole curve shifts up, which is the behaviour you want. Fluid type scales for a whole design system are covered in [[b5-fluid-type]].

### Beyond font sizes

The same pattern works for any length: `padding: clamp(1rem, 4vw, 3rem)` for section padding, `gap: clamp(0.5rem, 2vw, 1.5rem)` for grid gaps, `width: clamp(16rem, 50%, 40rem)` for a sidebar. Percentages inside `clamp()` resolve against whatever that property normally uses, and inside a size container you can use container query units (`cqi`) instead of `vw` so the value follows the component's width rather than the window's — see [[b5-container-queries]].

If `MIN` is larger than `MAX`, `MIN` wins; `clamp()` never throws an error. That makes a typo like `clamp(3rem, 5vw, 2rem)` silently produce a constant 3rem.

## How it works internally

During style computation the browser turns each declared value into a **computed value**. Font-relative units are resolved here: `2em` on an element with a 20px font becomes `40px`, and that absolute length is what children inherit. This is why `em` in a child does not "see" the parent's `em` declaration, only the parent's resulting pixel size. Percentages that depend on layout (`width: 50%`) and viewport units are kept until **layout**, when the containing block and viewport sizes are known. `min()`, `max()` and `clamp()` that involve such values are also resolved at layout. DevTools' Computed panel shows the final pixel value, which is the fastest way to check what a unit actually produced; [[b3-layout]] covers the layout step itself.

## In real systems

Design systems usually define a spacing and type scale as custom properties in `rem` (`--space-2: 0.5rem; --text-lg: 1.125rem;`), with a few fluid values built from `clamp()`. Component libraries size icons in `em` so they match surrounding text. Tailwind's spacing and font-size utilities are `rem`-based for the same accessibility reason. Full-screen mobile layouts moved from JavaScript `innerHeight` hacks to `svh`/`dvh`. Breakpoints in mature systems are often written in `em` or `rem`. See [[b5-design-tokens]] for how these scales are organised.

## Trade-offs and alternatives

`rem` gives consistency and accessibility but means component spacing does not track a locally larger font. `em` gives proportional components but compounds and can be hard to reason about deep in a tree. `px` is predictable and right for hairlines but ignores the font-size preference. Fluid `clamp()` values remove most type breakpoints but are harder to read than a fixed scale and need a `rem` term to stay zoom-friendly. `dvh` is exact but resizes during scroll; `svh` is stable but may leave a gap.

## Common mistakes

> [!MISTAKE] Setting `html { font-size: 10px }`
> It overrides the user's default font size for the whole site. Use `62.5%` if you want the easy arithmetic, or leave the root alone and think in `rem` multiples of 16.

- **Nested `em` font sizes.** Lists, comments and menus shrink at each level. Use `rem` for font size; keep `em` for padding and icon sizes that should track the element's own font.
- **`height: 100vh` for a mobile hero.** The bottom hides under the browser toolbar. Use `min-height: 100svh` with a `100vh` fallback.
- **`width: 100vw` on a full-bleed section.** On desktop with a visible scrollbar it overflows by the scrollbar width. Use `width: 100%`, or negative margins on a centred container.
- **Pure `vw` font sizes.** They ignore user font settings and zoom poorly. Wrap them in `clamp()` with `rem` bounds and a `rem` term.
- **`height: 50%` inside an `auto`-height parent.** It has nothing to resolve against. Give the parent a definite height, or use flex or grid to share space.

## Interview perspective

**"What is the difference between em and rem?"** `rem` is relative to the root font size; `em` is relative to the element's own font size, and to the parent's when used for `font-size`. Then say why it matters: `em` compounds through nesting, `rem` does not, and both follow the user's default font size while `px` does not.

**"Why did browsers add svh and dvh?"** Because `vh` is defined against the largest mobile viewport so it does not change during scroll, which makes `100vh` taller than the visible area when toolbars are shown. `svh` is the smallest viewport, `dvh` follows the current one. A strong answer mentions the layout cost of `dvh` changing during scroll.

**"How would you make a heading scale between 28px and 48px?"** `clamp(1.75rem, <intercept>rem + <slope>vw, 3rem)`, explaining the linear interpolation and why the preferred value includes `rem`.

**Follow-up: "What does `em` mean inside a media query?"** The initial (browser default) font size, not the root's styled size.

```quiz
Q: A `ul li` rule sets `font-size: 0.75em`. The root font size is 16px. What is the font size of an `li` nested three levels deep (inside two other `li`s)?
- [ ] 12px, because em always refers to the root
- [x] About 6.75px, because each level multiplies the parent's size by 0.75
- [ ] 16px, because em only applies to padding
> `em` in `font-size` refers to the parent's computed size, so sizes compound: 16 × 0.75 = 12, then 9, then 6.75. The first option describes `rem`, which would give 12px at every level.
```

```quiz
Q: A hero uses `min-height: 100vh` and its button is hidden behind the toolbar when an iPhone first loads the page. Which change fixes this without JavaScript?
- [ ] `min-height: 100lvh`
- [ ] `min-height: 100vw`
- [x] `min-height: 100svh`
> `svh` uses the small viewport, where the browser toolbars are fully shown, so the hero never exceeds what is visible. `lvh` is the large viewport, which behaves like the original `vh` and has the same problem; `vw` measures width, not height.
```

```quiz
Q: What does `clamp(1rem, 0.5rem + 2vw, 2rem)` compute on a 400px-wide viewport with a 16px root?
- [x] 16px
- [ ] 16.5px
- [ ] 8px
> The preferred value is 8px + 8px = 16px (2vw of 400px is 8px). The minimum is also 16px, so the result is 16px. 8px would be the `rem` term alone, which clamp() does not return when it is below the minimum.
```

## Practice

1. Convert a stylesheet that uses `px` font sizes to `rem`, keeping `px` for borders. Change your browser's default font size to 24px and compare before and after.
2. Build a button component whose padding and icon size scale with `font-size` alone; create small, medium and large variants that only change `font-size`.
3. Use the fluid-clamp script to produce a heading size from 24px at 375px to 40px at 1440px, then check it in DevTools at three widths.
4. Build a mobile hero with `100svh` and a chat layout with `100dvh`; open both on a phone and scroll to see the difference.

## Quick revision {#quick-revision}

- `px`: fixed CSS pixel; scales with zoom, ignores the default font-size preference. Use for borders and shadows.
- `rem`: multiple of the root font size (default 16px, user-changeable). Default for font sizes and spacing.
- `em`: multiple of the element's own font size; for `font-size` itself, the parent's. Compounds through nesting.
- In media queries, `em`/`rem` = the browser's initial font size.
- `%`: depends on the property; vertical padding/margin use containing-block **width**; `height: %` needs a definite parent height.
- `ch` ≈ width of "0"; `max-width: 65ch` for readable text.
- `vw`/`vh`: 1% of viewport; `100vw` includes a classic scrollbar.
- Mobile: `vh` = large viewport (toolbars hidden). `svh` small, `lvh` large, `dvh` dynamic. `svh` for heroes, `dvh` for exact app shells.
- `clamp(min, preferred, max)` = `max(min, min(preferred, max))`; min wins if min > max.
- Fluid preferred value = intercept in `rem` + slope in `vw`; keep a `rem` term for zoom and user settings.

## Key takeaways {#key-takeaways}

- The unit decides what a size follows: nothing (`px`), the root font (`rem`), the local font (`em`), the container (`%`) or the viewport (`vw`, `svh`).
- Write font sizes in `rem` so they respect user preferences and do not compound; use `em` where a component should scale with its own text.
- On mobile, `100vh` is the largest viewport; use `svh` for content that must be visible and `dvh` only when an exact, changing fit is worth the relayouts.
- `clamp()` with a `rem` + `vw` preferred value gives smooth, bounded, accessible fluid sizes.
- When in doubt, check the Computed panel: every unit ends up as pixels there.
