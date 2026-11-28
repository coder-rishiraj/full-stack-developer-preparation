---
summary: The `display` property decides what kind of box an element generates and how its children are laid out. You will learn the outer and inner parts of display, how block, inline and inline-block boxes behave, and the precise differences between hiding an element with `display: none`, `visibility: hidden` and `opacity: 0`.
difficulty: beginner
minutes: 35
objectives:
  - Explain display as an outer type (how the box participates in its parent) and an inner type (how it lays out its children)
  - Compare block and inline boxes in terms of line breaks, width, height, padding and margins
  - Use inline-block correctly and fix its whitespace gap and baseline alignment surprises
  - Choose between display none, visibility hidden and opacity 0 based on layout, events, focus and accessibility
---

## Introduction

Write a `<div>` and a `<span>` with the same text, and they behave completely differently: the `<div>` takes the full width and starts on a new line, the `<span>` sits inside a sentence and ignores the `width` you give it. Nothing about the tags themselves causes this. The browser's default stylesheet gives `<div>` `display: block` and leaves `<span>` with the initial value `display: inline`, and the `display` property is what decides how a box behaves.

`display` is arguably the most important property in CSS layout. It answers two questions about every element: how does this box sit among its siblings, and how does it arrange its own children? Turning on flexbox or grid, removing an element from the page, and making a link behave like a button are all `display` changes. This lesson covers the model behind the property, the classic block and inline boxes, `inline-block`, and the three common ways to hide something, which differ in ways that matter for layout, interaction and accessibility.

## Before you start

- **The box model** — content, padding, border and margin. See [[b5-box-model]].
- **The cascade** — browser default styles are just low-priority declarations you can override. See [[b5-cascade]].

## The intuition: outside and inside

Every `display` value is really two answers combined.

The **outer display type** says how the box takes part in its parent's layout. A **block-level** box behaves like a paragraph: it starts on a new line and claims the available width. An **inline-level** box behaves like a word: it sits on the current line next to other text.

The **inner display type** says how the box lays out its *children*. **Flow** means normal block-and-inline layout; **flow-root** is flow inside a new block formatting context; **flex** and **grid** are the flexbox and grid algorithms; `table` is table layout.

Modern CSS lets you write both parts explicitly, and the familiar keywords are shorthands:

| Single keyword | Two-value form | Outside | Inside |
|---|---|---|---|
| `block` | `block flow` | block | flow |
| `inline` | `inline flow` | inline | flow |
| `inline-block` | `inline flow-root` | inline | flow-root |
| `flow-root` | `block flow-root` | block | flow-root |
| `flex` | `block flex` | block | flex |
| `inline-flex` | `inline flex` | inline | flex |
| `grid` | `block grid` | block | grid |
| `inline-grid` | `inline grid` | inline | grid |

The two-value syntax works in all major browsers (Firefox 70, Safari 15, Chrome 115 and later), but the single keywords are still what most code uses. The value of the model is understanding: `display: flex` does not change how the element sits among its siblings (it is still a block), it changes how its *children* are laid out. That is why a flex container still starts on a new line, and why `inline-flex` exists.

A few values do not fit the pattern. `none` generates no box at all. `contents` generates no box for the element itself but keeps its children, as if they were children of the element's parent; it is useful for letting grandchildren take part in a parent's grid, but some browsers historically dropped such elements from the accessibility tree, so avoid it on interactive or semantic elements like `<button>` or `<ul>` unless you have tested it. `list-item` is a block that also generates a marker, which is what `<li>` uses.

## block vs inline {#b5-block-inline}

**Block** and **inline** are the two outer display types of normal flow. A block box stacks vertically and takes the full available width; an inline box flows horizontally inside lines of text. Elements like `<div>`, `<p>`, `<section>`, `<h1>`–`<h6>`, `<ul>` and `<form>` are block by default; `<span>`, `<a>`, `<strong>`, `<em>`, `<code>` and `<label>` are inline.

### How a block box behaves

A block box:

- starts on a new line and pushes the next sibling onto a new line;
- with `width: auto`, fills the full width of its containing block (minus its own margins);
- respects `width`, `height`, `min-`/`max-` sizes, padding and margins on all four sides;
- with `height: auto`, is as tall as its content;
- can have vertical margins that collapse with neighbours ([[b5-margin-collapse]]).

### How an inline box behaves

An inline box is a piece of a line. Its content flows like words and can break across lines, in which case the element generates several **line box fragments**: one per line it touches. Padding and borders are applied at the start of the first fragment and the end of the last, which you can see when a highlighted link wraps. (`box-decoration-break: clone` changes this to repeat them on every fragment.)

For non-replaced inline elements such as `<span>`:

- `width` and `height` are ignored; the size comes from the content;
- horizontal padding, borders and margins push neighbouring content apart;
- vertical margins have no effect at all;
- vertical padding and borders are painted, but they do not make the line taller, so they overlap the lines above and below.

```html title="index.html"
<p>
  Read the <a class="pill" href="/terms">terms of service</a> before
  you continue, then scroll down to accept them.
</p>
```

```css title="styles.css"
.pill {
  padding: 8px 12px;
  background: #ffe08a;
  margin: 20px;
  width: 200px;   /* ignored: inline box */
}
```

The link gets 12px of horizontal padding and a 20px horizontal margin, so the words around it move apart. Its yellow background extends 8px above and below the text, overlapping neighbouring lines, but the lines do not move. The 20px vertical margin and the `width` do nothing.

### Replaced elements

`<img>`, `<video>`, `<iframe>`, and form controls such as `<input>` are **replaced elements**: their content comes from outside CSS, and they have intrinsic dimensions. They are inline by default but *do* respect `width`, `height` and vertical margins, which is why an `<img>` can be sized while sitting in a line of text.

Because an image is inline, it sits on the text **baseline**, and the space below the baseline reserved for letters with descenders (g, p, y) appears as a small gap under the image inside its container. Fix it with `display: block` on the image (it no longer sits on a line) or `vertical-align: middle`/`top`/`bottom`. Most CSS resets include `img { display: block; }` for this reason.

### Changing the type

`display` changes how a box is laid out, not what the element means. Making a `<div>` `display: inline` does not make it a phrasing element in HTML terms, and making an `<a>` `display: block` is perfectly valid. Since HTML5, `<a>` is even allowed to wrap block content such as a whole card, which is a common pattern for clickable cards.

> [!MISTAKE] Setting width on a span
> If `width` or vertical `margin` seems to be ignored, check the computed `display` in DevTools. An inline element needs `inline-block`, `block` or to be a flex or grid item before those properties apply.

## inline-block {#b5-inline-block}

**`inline-block`** produces a box that sits on a line like a word on the outside, and behaves like a block on the inside. In the two-value model it is `inline flow-root`. It was the standard way to put boxes side by side before flexbox, and it is still the right choice for small elements that must flow with text but need real dimensions: a badge in a heading, a button-styled link inside a paragraph, an icon with padding.

Compared with plain inline, an inline-block box:

- respects `width`, `height`, padding and margins on all sides, and vertical padding and margins *do* push lines apart;
- never breaks across lines; the whole box moves to the next line if it does not fit;
- establishes a new block formatting context for its contents ([[b5-bfc]]), so its children's margins do not escape and floats inside are contained.

Compared with block, it does not force a line break, and with `width: auto` it **shrink-wraps**: it is as wide as its content (up to the available width) rather than as wide as its container.

```html title="index.html"
<h2>Inbox <span class="badge">12</span></h2>
```

```css title="styles.css"
.badge {
  display: inline-block;
  min-width: 24px;
  padding: 2px 8px;
  border-radius: 12px;
  background: crimson;
  color: white;
  text-align: center;
}
```

The badge stays in the heading's line, but it has a real minimum width and its vertical padding increases the line's height rather than overlapping it.

### The whitespace gap

Put several inline-block items next to each other in HTML, with line breaks between the tags, and a gap of a few pixels appears between them:

```html title="index.html"
<nav>
  <a class="tab" href="/a">One</a>
  <a class="tab" href="/b">Two</a>
</nav>
```

The gap is not margin; it is the **whitespace character** between the tags. Inline-level boxes are laid out like words, and the newline and indentation between two words collapse to one space, whose width depends on the parent's font (roughly a quarter of the font size in many fonts). Old fixes were removing whitespace from the HTML, `font-size: 0` on the parent, or negative margins. All of them are fragile. The real fix is to use flexbox with `gap` for rows of boxes ([[b5-flexbox]]), because flex items are not inline-level and whitespace between them is ignored.

### Baseline alignment

Inline-block boxes in a line are aligned by `vertical-align`, whose initial value is `baseline`. The baseline of an inline-block is the baseline of its *last* line of text. So two boxes with different amounts of text line up along the bottom line of text, not along their tops, which looks like random vertical offset. A box with no text, or with `overflow` other than `visible`, uses its bottom margin edge as its baseline instead, which produces yet another offset. Set `vertical-align: top` (or `middle`) on the boxes to align them predictably.

> [!TIP] When to choose inline-block today
> Use inline-block for elements that live inside text. For a row of cards, tabs or buttons, use flexbox: you get gap control, no whitespace gaps and simpler alignment.

## none vs visibility vs opacity {#b5-none-hidden-opacity}

There are three common ways to make an element invisible, and they are not interchangeable. **`display: none`** removes the element's box entirely. **`visibility: hidden`** keeps the box and its space but does not draw it. **`opacity: 0`** draws the element fully transparent: it is still there in every way except what you see. The differences show up in layout, mouse and keyboard interaction, screen readers and animation.

| | `display: none` | `visibility: hidden` | `opacity: 0` |
|---|---|---|---|
| Takes up space | No | Yes | Yes |
| Receives clicks and hover | No | No | **Yes** |
| Focusable with Tab | No | No | **Yes** |
| Read by screen readers | No | No | **Yes** |
| Descendants can be shown | No | Yes, with `visibility: visible` | No (opacity multiplies) |
| Can be transitioned | Only with `allow-discrete` (newer browsers) | Yes (switches at the end or start) | Yes, smoothly |
| Creates a stacking context | — | No | Yes (any opacity below 1) |
| Layout recalculated on toggle | Yes | No | No |

### display: none

The element and all its descendants generate no boxes. Layout behaves as if it were not in the document, so toggling it makes surrounding content jump and triggers a new layout. It is removed from the accessibility tree, cannot be focused, and receives no events. The element is still in the Document Object Model (DOM), so JavaScript can read and change it, but measuring it returns zero (`offsetWidth` is 0, `getBoundingClientRect()` is all zeros).

The HTML `hidden` attribute is implemented by a browser default rule `[hidden] { display: none }`. Because it is a low-priority default, any author rule that sets `display` (for example `.card { display: flex }`) overrides it and the "hidden" element appears. Many resets add `[hidden] { display: none !important; }` to make the attribute reliable. (`hidden="until-found"` is different: it hides with `content-visibility` so find-in-page can reveal the content, in browsers that support it.)

### visibility: hidden

The element keeps its box and its space, so nothing moves, but it is not painted. It does not receive pointer events, cannot be focused, and is removed from the accessibility tree. Unusually, `visibility` is inherited and a descendant can override it: a child with `visibility: visible` inside a hidden parent is shown. This makes it handy for reserving space, such as keeping a loading spinner's slot so the button width does not change when the spinner appears.

`visibility` is animatable in a discrete way: in a transition from `visible` to `hidden`, it stays visible for the whole duration and switches at the end. That is why the classic fade-out pattern transitions both properties together:

```css title="styles.css"
.toast {
  opacity: 1;
  visibility: visible;
  transition: opacity 200ms, visibility 200ms;
}
.toast.is-hidden {
  opacity: 0;
  visibility: hidden;  /* after the fade, also stop clicks and focus */
}
```

The opacity fades over 200ms; visibility flips to `hidden` only when the fade finishes, after which the toast stops catching clicks and is skipped by keyboard and screen readers. When fading back in, visibility becomes `visible` at the start.

### opacity: 0

The element is laid out, painted (transparently), hit-tested and present in the accessibility tree exactly as before. An invisible button with `opacity: 0` can still be clicked and tabbed to, and a screen reader will announce it. That makes `opacity: 0` alone dangerous for hiding interactive content: users can trigger controls they cannot see, and keyboard users lose their focus indicator on an invisible element. Pair it with `visibility: hidden` or `pointer-events: none` plus `inert` when the element should be truly unavailable.

Opacity is cheap to animate, because browsers can usually change it on the compositor without new layout or paint ([[b5-compositor-safe-motion]]). Any value below 1 creates a stacking context, which can change how `z-index` behaves for its descendants ([[b5-stacking-context]]).

### Animating display: none

Historically `display` could not be transitioned, so elements that animate out had to be removed with JavaScript after the animation ended. Newer browsers allow it with `transition-behavior: allow-discrete` and `@starting-style` for the entry state (Chrome 117, Safari 17.4, Firefox 129 and later); `display` then flips at the end of an exit transition, much like `visibility`. In older browsers the transition is ignored and the element hides instantly.

### Hiding visually but not from screen readers

Sometimes text should be read by assistive technology but not shown, such as a "Close" label on an icon-only button. None of the three properties does that. The standard **visually-hidden** utility clips the element to a 1px box instead:

```css title="styles.css"
.visually-hidden {
  position: absolute;
  width: 1px;
  height: 1px;
  margin: -1px;
  padding: 0;
  overflow: hidden;
  clip-path: inset(50%);
  white-space: nowrap;
  border: 0;
}
```

The reverse, visible but hidden from screen readers, is `aria-hidden="true"` (for decorative content only, never focusable elements). See [[b5-accessibility]].

## In real systems

Component libraries choose hiding methods deliberately. Tabs and accordions usually use `display: none` (or `hidden`) on inactive panels so they are out of the tab order and accessibility tree. Dropdowns and tooltips that fade use the opacity-plus-visibility pair. Skeleton loaders and buttons with spinners use `visibility: hidden` to keep their dimensions stable and avoid layout shift.

Design systems almost never use `inline-block` for layout any more; it appears in typography-adjacent pieces like badges, keyboard-key styles and inline icons. Resets set `img, svg, video { display: block; }` to remove baseline gaps.

## Common mistakes

**Setting `width` or vertical margins on an inline element.** They are ignored. Change `display`.

**Using inline-block for a row of cards.** The whitespace gaps and baseline alignment cause uneven spacing; use flexbox or grid.

**Hiding with `opacity: 0` alone.** The element still takes clicks and focus and is announced. Add `visibility: hidden` or use `display: none`.

**Using `hidden` on an element whose class sets `display`.** The class wins over the browser default and the element stays visible.

**Hiding content you want announced with `display: none`.** Screen readers skip it too; use the visually-hidden pattern.

**Measuring an element that has `display: none`.** Its size reads as zero; measure after showing it, or use `visibility: hidden` while measuring.

## Interview perspective

**"Block versus inline?"** New line and full width versus flowing in text; inline ignores `width`, `height` and vertical margins; replaced elements are the exception.

**"What does inline-block give you?"** Inline placement with block sizing and a new BFC; mention the whitespace gap and baseline alignment, and that flexbox replaced it for layout.

**"display none versus visibility hidden versus opacity 0?"** Walk the table: space, events, focus, accessibility, animation. The strong signal is mentioning that `opacity: 0` elements remain clickable and focusable and are still announced, and knowing the visually-hidden pattern.

**"What does `display: flex` change?"** The inner display type: the element is still a block on the outside; its children become flex items.

```quiz
Q: A `<span>` has `width: 120px; margin: 16px; padding: 8px`. What actually takes effect?
- [ ] All of it, because display does not affect these properties
- [x] Horizontal margin and all padding; the width and vertical margins are ignored, and vertical padding overlaps adjacent lines
- [ ] Nothing, because inline elements ignore the box model
- [ ] Only the width
> A non-replaced inline box ignores `width`, `height` and vertical margins. Horizontal margins and padding push neighbours apart, and vertical padding is painted but does not make the line taller. Inline boxes still have a box model, so "nothing" is wrong.
```

```quiz
Q: A modal's close button is hidden with `opacity: 0` while the modal is closed. What problem remains?
- [ ] The button still takes up no space
- [ ] The button can no longer be animated back in
- [x] Keyboard users can still tab to it and screen readers can still announce it
- [ ] The button is removed from the DOM
> `opacity: 0` only changes how the element is painted. It still takes space, receives clicks, is focusable and is in the accessibility tree. That is why fades pair opacity with `visibility: hidden`, which removes the element from focus and the accessibility tree once the fade ends. Opacity is in fact the easiest property to animate.
```

```quiz
Q: Two `inline-block` buttons written on separate lines in the HTML show a gap of a few pixels between them, with no margin set. What causes it?
- [ ] Default button margin from the browser
- [x] The whitespace between the tags, rendered as a space in the line
- [ ] Margin collapse between the buttons
- [ ] The `gap` property's default value
> Inline-level boxes are laid out like words, so the newline between the tags collapses into a space whose width depends on the parent's font. Margins of inline-level boxes do not collapse, and `gap` applies only to flex, grid and multi-column containers. Using flexbox removes the gap because whitespace between flex items is ignored.
```

## Practice

1. Make a `<span>` with padding and a background inside a paragraph of three lines. Observe how vertical padding overlaps neighbouring lines, then switch it to `inline-block` and compare.
2. Place three inline-block cards with different amounts of text side by side and explain their vertical positions. Fix them with `vertical-align`, then rebuild the row with flexbox.
3. Build a dropdown that fades out. Verify with the Tab key that once hidden it cannot be focused.
4. Give a card both `class="card"` (with `display: grid`) and the `hidden` attribute. Explain what you see and add a rule that fixes it.

## Quick revision {#quick-revision}

- `display` = outer type (block or inline participation) + inner type (flow, flow-root, flex, grid, table).
- `inline-block` = `inline flow-root`; `flex` = `block flex`; `inline-flex` = `inline flex`.
- `none`: no box; `contents`: no box for itself, children kept (accessibility caveats).
- Block: new line, full width, all sizes and margins apply, vertical margins collapse.
- Inline: flows in lines, may fragment; ignores `width`, `height`, vertical margins; vertical padding overlaps lines.
- Replaced elements (img, video, input) are inline but sizeable; images leave a baseline gap, fixed with `display: block`.
- Inline-block: sizeable, no line break, shrink-wraps, new BFC; whitespace gap between items; aligns on last-line baseline.
- `display: none`: no space, no events, no focus, not announced, size reads 0.
- `visibility: hidden`: keeps space, no events or focus, not announced, children can override, discrete transition.
- `opacity: 0`: keeps space, still clickable, focusable and announced; cheap to animate; creates stacking context.
- `[hidden]` is a low-priority `display: none`; author `display` rules override it.

## Key takeaways {#key-takeaways}

- Every `display` value combines how the box sits among its siblings with how it lays out its children.
- Inline boxes are sized by their content and ignore `width`, `height` and vertical margins; inline-block gives them real dimensions.
- Inline-block's whitespace gaps and baseline alignment make it a poor layout tool; flexbox replaced it for rows of boxes.
- `display: none`, `visibility: hidden` and `opacity: 0` differ in space, interaction and accessibility; choose based on all three, not just appearance.
- An `opacity: 0` element is still clickable, focusable and announced, so pair it with `visibility: hidden` when hiding controls.
