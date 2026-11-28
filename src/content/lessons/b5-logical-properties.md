---
summary: Logical properties describe spacing, sizing and position in terms of the direction text flows (start and end, inline and block) instead of left, right, top and bottom. You will learn how writing modes define those directions, how logical properties map to physical ones, and why using them makes layouts work in right-to-left and vertical languages without extra CSS.
difficulty: beginner
minutes: 35
objectives:
  - Explain the inline and block axes and how `writing-mode` and `direction` determine them
  - Translate physical properties such as `margin-left` and `width` into their logical equivalents
  - Predict how a logical layout renders in left-to-right, right-to-left and vertical writing modes
  - Identify the CSS features that are still physical and handle them when supporting right-to-left text
  - Decide when converting a codebase to logical properties is worth it
---

## Introduction

You build a comment component: an avatar on the left, `margin-left: 0.75rem` on the text to separate it from the avatar, and a small badge pinned with `right: 0`. Then the product launches in Arabic. Arabic is written right to left, so the whole layout should mirror: avatar on the right, gap on the right of the text, badge on the left. Adding `dir="rtl"` to the page flips the flex row automatically, but your `margin-left` and `right: 0` stay exactly where they were, so the gap is now on the wrong side and the badge sits on top of the avatar. The usual fix used to be a second stylesheet full of overrides such as `[dir="rtl"] .comment-text { margin-left: 0; margin-right: 0.75rem; }`.

**Logical properties** remove that duplication. Instead of saying "left", you say "the side where a line of text starts": `margin-inline-start: 0.75rem`. In English that is the left; in Arabic and Hebrew it is the right; in vertical Japanese it is the top. You write the CSS once and the browser maps it to the correct physical side for the current text direction.

Even if your product is English-only, logical properties are now the standard vocabulary of modern CSS. Flexbox and grid have always worked this way (`justify-content: start`, not `left`), container queries use `inline-size` and `cqi` ([[b5-container-queries]]), and shorthands like `margin-inline` and `padding-block` are shorter than their physical pairs.

## Before you start

- [[b5-box-model]] — margins, borders, padding and `width`/`height`. Logical properties rename these, they do not change how they work.
- [[b5-flexbox]] — a flex row already follows text direction, which is the same idea extended to all properties.

## The intuition

Think of directions in a car: "the driver's side" versus "the left side". In the UK the driver's side is the right; in Germany it is the left. An instruction like "put the parking ticket on the driver's side" is correct in both countries, while "put it on the left" is correct in only one. Logical properties are driver's-side instructions: they name a side by its *role* relative to the text, not by its fixed position on the screen.

The analogy stops short in one way: a car has one fixed driver's side, while a single page can mix directions. An English page can contain an Arabic quotation, and each element resolves "start" from its own `direction` and `writing-mode`.

## Inline and block axes

Every element has two axes defined by how its text flows.

- The **inline axis** is the direction a line of text runs. In English it is horizontal, left to right.
- The **block axis** is the direction new lines and blocks stack. In English it is vertical, top to bottom.

Each axis has a **start** and an **end**. In English the inline start is the left and the block start is the top.

Two properties define the axes:

- **`direction`** (`ltr` or `rtl`) sets which way the inline axis runs. In practice you set it with the HTML `dir` attribute (`<html dir="rtl">`), because direction is a property of the content, not presentation, and the attribute also tells screen readers and the text-shaping engine.
- **`writing-mode`** sets whether lines are horizontal or vertical. `horizontal-tb` is the default (lines run horizontally, blocks stack top to bottom). `vertical-rl` makes lines run top to bottom with new lines added to the left, as in traditional Japanese and Chinese. `vertical-lr` adds new lines to the right, as in Mongolian.

| Writing mode and direction | Inline start | Inline end | Block start | Block end |
|---|---|---|---|---|
| `horizontal-tb`, `ltr` (English) | left | right | top | bottom |
| `horizontal-tb`, `rtl` (Arabic, Hebrew) | right | left | top | bottom |
| `vertical-rl`, `ltr` (vertical Japanese) | top | bottom | right | left |
| `vertical-lr`, `ltr` (Mongolian) | top | bottom | left | right |

Vertical modes are also used in English designs for things like rotated table headers or a spine label, so the axes are not only an internationalisation concern.

## The mapping

Every physical box property has a logical equivalent. The naming pattern is `property-axis-side`.

| Physical | Logical | Note |
|---|---|---|
| `width` / `height` | `inline-size` / `block-size` | Also `min-` and `max-` versions |
| `margin-left` / `margin-right` | `margin-inline-start` / `margin-inline-end` | In LTR horizontal text |
| `margin-top` / `margin-bottom` | `margin-block-start` / `margin-block-end` | |
| `margin-left` + `margin-right` | `margin-inline` | Shorthand: one value for both, or `start end` |
| `padding-*`, `border-*` | `padding-inline-start`, `border-block-end`, … | Same pattern |
| `top` / `right` / `bottom` / `left` | `inset-block-start` / `inset-inline-end` / … | `inset` is the four-side shorthand (physical order) |
| `border-top-left-radius` | `border-start-start-radius` | Block side first, then inline side |
| `text-align: left` | `text-align: start` | |
| `float: left`, `clear: left` | `float: inline-start`, `clear: inline-start` | |
| `100vw` | `100vi` | Viewport units for the inline and block axes |

The two-value shorthands read naturally: `margin-inline: auto` centres a block horizontally in horizontal text; `padding-block: 1rem 2rem` sets block-start to 1rem and block-end to 2rem.

Support is broad. The core properties (`margin-inline`, `padding-block`, `inset-inline`, `inline-size` and the rest) have worked in all major browsers since 2021. Logical values for `float` and `clear` arrived later in Chromium (version 118, 2023), and a few properties such as `overflow-inline` are not widely supported.

## A worked example: the comment component

```html title="comment.html"
<article class="comment">
  <img class="avatar" src="a.png" alt="">
  <div class="text">
    <p>Great article, thanks.</p>
  </div>
  <span class="badge">New</span>
</article>
```

```css title="comment.css"
.comment {
  position: relative;
  display: flex;
  align-items: flex-start;
  padding-block: 0.75rem;
  padding-inline: 1rem 2.5rem;   /* extra room at the end for the badge */
  border-inline-start: 3px solid var(--accent);
}

.text {
  margin-inline-start: 0.75rem;
  max-inline-size: 60ch;
  text-align: start;
}

.badge {
  position: absolute;
  inset-block-start: 0.5rem;
  inset-inline-end: 0.5rem;
}
```

Render it in English (`<html lang="en" dir="ltr">`): the flex row runs left to right, so the avatar is on the left. The accent border is on the left, the gap is on the left of the text, the badge is at the top right, and the extra 2.5rem of padding is on the right where the badge sits.

Now set `<html lang="ar" dir="rtl">`. The flex row reverses on its own. Every logical property now resolves the inline start to the right: the border moves to the right edge, the gap moves to the right side of the text (between it and the avatar, which is correct), the badge moves to the top left, and the padding for it moves to the left. Not one line of CSS changed. With the physical version you would need four overrides, and you would need to remember to add more every time the component changed.

In `writing-mode: vertical-rl` the same CSS also holds: the border would appear on the top edge and `max-inline-size: 60ch` would limit the column's height. That is rarely needed for a comment, but it shows that the code expresses intent rather than coordinates. These outcomes were reasoned from the specification, not run in a browser here.

## How logical and physical properties interact

A logical property and its physical counterpart set the **same underlying value**. In LTR horizontal text, `margin-inline-start` and `margin-left` are two names for one margin. When both are declared on an element, the normal cascade applies to the pair: whichever comes later (or wins by specificity) is used.

```css title="pair.css"
.box {
  margin-left: 2rem;
  margin-inline-start: 1rem;   /* later, so the left margin is 1rem in LTR */
}
```

In RTL the same rule would give `margin-inline-start: 1rem` on the right and `margin-left: 2rem` on the left, because the two no longer refer to the same side. This is why mixing physical and logical properties for the same box is confusing: their relationship changes with direction. Pick one system per component.

The computed values of physical properties are always available. If JavaScript reads `getComputedStyle(el).marginLeft`, it gets the resolved value whichever property set it.

## What is still physical

Not everything has a logical form yet, and these are the places RTL bugs survive a logical-properties migration:

- **Transforms**: `translateX(10px)` always moves right. For a direction-aware slide-in, flip the sign under `:dir(rtl)` or `[dir="rtl"]`, or use a custom property like `--dir: 1` that you set to `-1` in RTL and multiply by.
- **Background position and gradients**: `background-position: left` and `linear-gradient(to right, …)` are physical.
- **Shadows**: `box-shadow` offsets are physical.
- **Icons with direction**: a "back" arrow should point right in RTL. Mirror it with `transform: scaleX(-1)` under an RTL selector, but do not mirror icons that represent real objects or text, such as a clock or a play button.
- **The `inset` shorthand** and the four-value `margin`/`padding` shorthands still use physical top, right, bottom, left order.

The `:dir(rtl)` pseudo-class matches elements whose computed direction is right to left, including those that inherit it, and is supported in all major browsers since 2023. It is more accurate than `[dir="rtl"]`, which only matches the element carrying the attribute (so you write `[dir="rtl"] .x` to cover descendants).

## In real systems

Large multilingual products (Wikipedia, Google, Microsoft's Fluent UI, many design systems) write logical properties by default so that RTL is not a separate project. Older codebases used build tools such as RTLCSS, which generate a mirrored stylesheet by swapping `left` and `right`; logical properties make that step unnecessary for new code, though the tools remain useful for legacy CSS. Linters such as `stylelint-use-logical` can flag physical properties in new code. Tailwind offers logical utilities like `ms-4` (margin-inline-start) and `ps-2` alongside `ml-4` and `pl-2` ([[b5-tailwind]]).

## Trade-offs and alternatives

**Benefits**: one stylesheet for all text directions, fewer overrides, shorter axis shorthands (`margin-inline`), and alignment with how flexbox, grid and container queries already think.

**Costs**: the names are longer and unfamiliar at first; mixing them with physical properties during a migration causes surprising cascade interactions; some properties have no logical form, so RTL still needs testing.

**When to use**: in new code, always for horizontal spacing and positioning, since it costs nothing. For an existing LTR-only codebase, convert when RTL support is planned or when touching a component anyway. Vertical-only spacing (`margin-top`) is the same in all horizontal languages, so converting it matters only for vertical writing modes; many teams convert it anyway for consistency.

## Common mistakes

> [!MISTAKE] Setting `direction: rtl` in CSS instead of `dir="rtl"` in HTML
> Direction is meaning, not style. The `dir` attribute affects text shaping, punctuation placement, form inputs and accessibility tools, and the spec recommends it over the CSS property. Use `<html dir="rtl">` or `dir` on the element whose content is RTL, and `dir="auto"` for user-generated text of unknown language.

**Assuming `inline-size` always means width.** In vertical writing modes it means height. That is the point, but it surprises people who convert `width` mechanically in a component that is deliberately vertical.

**Mixing physical and logical for the same side.** `margin-left` in one rule and `margin-inline-start` in another works in LTR and breaks in RTL. Use one system.

**Forgetting transforms and icons.** A drawer that slides in with `translateX(-100%)` comes from the wrong side in RTL. Audit transforms, gradients and directional icons separately.

**Border-radius order confusion.** `border-start-end-radius` is block-start then inline-end, which is the top-right corner in English, not "start to end".

## Interview perspective

**"What are logical properties and why use them?"** They name box sides by the flow of text (inline and block, start and end) instead of screen directions, so layouts adapt to RTL and vertical writing modes without overrides. Mention the axes and that `dir` drives the mapping.

**"How would you add Arabic support to an existing app?"** Set `dir="rtl"` and `lang` on `<html>`, convert horizontal physical properties to logical ones, rely on flexbox and grid which already follow direction, then fix the remaining physical features: transforms, background positions, shadows and directional icons. Test with real RTL content, including mixed-direction text such as numbers and English product names.

**Strong signal**: knowing that `:dir()` matches inherited direction while `[dir]` does not, and that `inline-size` underlies container queries.

## Practice

1. Convert a card component's CSS to logical properties and verify it by toggling `dir="rtl"` in DevTools.
2. Build a drawer that slides in from the inline-start edge in both LTR and RTL, using a custom property to flip the transform.
3. Put a table header in `writing-mode: vertical-rl` and check which logical properties change meaning.
4. Find three physical properties in a codebase you know that would break in RTL.

```quiz
Q: In a page with `dir="rtl"` and the default horizontal writing mode, which side does `padding-inline-start` apply to?
- [ ] Left
- [x] Right
- [ ] Top
> The inline axis runs right to left in RTL, so the start of a line is the right edge. Top would be block-start in horizontal writing; it is inline-start only in vertical modes.
```

```quiz
Q: A component uses only logical properties for spacing and positioning. Which part still breaks when the page switches to RTL?
- [ ] `margin-inline: auto` centring
- [ ] A flex row's item order
- [x] A slide-in animation using `transform: translateX(-100%)`
> Transforms are physical: `translateX(-100%)` always moves left. Flex rows and logical margins follow the text direction automatically. Flip the transform under `:dir(rtl)` or with a custom property.
```

```quiz
Q: `.box { margin-left: 2rem; margin-inline-start: 1rem; }` in LTR text. What is the left margin?
- [x] 1rem, because both set the same margin and the later declaration wins
- [ ] 2rem, because physical properties take priority
- [ ] 3rem, because the margins add
> In LTR horizontal text they are two names for the same margin, so the cascade picks the later one. In RTL they would refer to different sides, which is why mixing the two systems is confusing.
```

## Quick revision {#quick-revision}

- Inline axis = direction text runs; block axis = direction lines stack. Each has a start and an end.
- `dir` attribute (prefer over CSS `direction`) sets LTR/RTL; `writing-mode` sets horizontal or vertical.
- `width`/`height` → `inline-size`/`block-size`; `margin-left` → `margin-inline-start`; `top` → `inset-block-start`; `text-align: start`; `float: inline-start`.
- Shorthands: `margin-inline`, `padding-block`, `inset-inline` take one value or `start end`.
- Radius: `border-<block>-<inline>-radius`, e.g. `border-start-end-radius` = top-right in English.
- Logical and physical properties that resolve to the same side share one value; the cascade decides. Do not mix them per component.
- Still physical: transforms, `background-position`, gradients, shadows, four-value shorthands, directional icons.
- `:dir(rtl)` matches inherited direction; `[dir="rtl"]` only the attribute's element.
- Core support across browsers since 2021; logical `float`/`clear` in Chromium since 118.

## Key takeaways {#key-takeaways}

- Logical properties describe a box relative to the flow of text, so one stylesheet serves left-to-right, right-to-left and vertical languages.
- Direction belongs in HTML (`dir`, `lang`); CSS then resolves start and end from it.
- Flexbox, grid and container queries are already logical, so logical box properties make the whole stylesheet consistent.
- Pick one system per component; mixing physical and logical names for the same side behaves differently in RTL.
- Audit the features that remain physical, especially transforms and directional icons, when adding RTL support.
