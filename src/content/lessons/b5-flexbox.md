---
summary: Flexbox lays items out in one direction and decides how to share the leftover space between them and how to align them across that direction. You will learn the main and cross axes, wrapping, how flex-grow, flex-shrink and flex-basis compute each item's size, the alignment properties, and when grid is the better tool.
difficulty: intermediate
minutes: 50
objectives:
  - Explain the main and cross axes and how flex-direction and writing mode determine them
  - Compute item sizes from flex-basis, flex-grow and flex-shrink, including weighted shrinking
  - Choose the right alignment property (justify-content, align-items, align-self, align-content, auto margins) for a layout
  - Use flex-wrap and gap to build responsive rows and explain how wrapped lines are sized
  - Decide between flexbox and grid for a given layout and justify the choice
---

## Introduction

Before flexbox, the most common layout tasks in CSS were surprisingly hard. Centring a box vertically needed table-cell tricks or absolute positioning with negative margins. Making three columns the same height needed fake background images. A toolbar with a logo on the left and buttons on the right meant floats and a clearfix. All of these come down to one question normal flow cannot answer well: *given a row of items, how should the space be shared and how should they line up?*

**Flexbox** (the CSS Flexible Box Layout module) is a layout mode built to answer exactly that question for items in **one dimension**: a row or a column. You turn it on with `display: flex` on a parent, which becomes the **flex container**; its direct children become **flex items**. The container then decides each item's size along the row by distributing free space, and positions items across the row according to alignment rules.

Flexbox is supported in every browser in use and is the default tool for components: navigation bars, toolbars, button groups, cards' internal layout, form rows, media objects, and centring. Its two-dimensional sibling is CSS grid; the last section of this lesson is about choosing between them.

## Before you start

- **The display property** — `display: flex` changes how an element lays out its children, while the element itself stays a block. See [[b5-display]].
- **The box model** — widths, padding and `box-sizing`. See [[b5-box-model]].
- **Automatic minimum sizes** — why flex items refuse to shrink below their content. Covered in [[b5-min-width-zero]]; recapped here where it matters.

## The intuition

Picture people sitting on a long bench. The bench is the container; the people are items. Each person has a comfortable width they would like (their **basis**). If the bench is longer than everyone's comfortable widths combined, there is spare space, and you can decide who spreads out to use it, and in what proportion (**grow**). If the bench is too short, someone has to squeeze, and you can decide who squeezes more (**shrink**), though nobody will squeeze narrower than their own shoulders (their **minimum size**). Separately, you decide where along the bench the group sits (start, centre, spread out) and how each person sits vertically: upright to the full backrest height, or slouched to the top or bottom.

The analogy matches the algorithm well. It stops at one point: shrinking in flexbox is weighted by each item's basis as well as its shrink factor, so wide items give up more space than narrow ones. That detail is covered below.

## A first example

```html title="index.html"
<header class="toolbar">
  <a class="logo" href="/">Acme</a>
  <input class="search" type="search" placeholder="Search">
  <button>Sign in</button>
</header>
```

```css title="styles.css"
.toolbar {
  display: flex;
  align-items: center;   /* centre items vertically in the bar */
  gap: 12px;             /* space between items, never at the edges */
  padding: 8px 16px;
}
.search {
  flex: 1;               /* take all remaining width */
  min-width: 0;          /* allow shrinking below its intrinsic width */
}
```

The logo and button keep their natural widths. The search box grows to fill whatever is left, and on a narrow screen shrinks first. All three are vertically centred no matter their heights. Each line does one job, and the rest of this lesson explains the parts.

## Main Axis vs Cross Axis {#b5-flex-axis}

Every flex container has two axes. The **main axis** is the direction items are placed in, one after another. The **cross axis** is perpendicular to it. Almost every flexbox property is defined in terms of these axes rather than "horizontal" and "vertical", which is why understanding them first makes everything else fall into place.

`flex-direction` sets the main axis:

| `flex-direction` | Main axis (in English text) | Main start | Cross axis |
|---|---|---|---|
| `row` (default) | Horizontal | Left | Vertical |
| `row-reverse` | Horizontal | Right | Vertical |
| `column` | Vertical | Top | Horizontal |
| `column-reverse` | Vertical | Bottom | Horizontal |

Strictly, `row` follows the **inline direction** of the writing mode, the direction text runs. In a right-to-left language such as Arabic (`dir="rtl"`), `row` starts at the right, and `flex-start` means right. In vertical writing modes, `row` runs top to bottom. This is why flexbox uses `start` and `end` vocabulary instead of `left` and `right`: layouts written with it adapt to other writing directions automatically ([[b5-logical-properties]], [[b4-rtl-layouts]]).

The axis decides which properties do what:

- **Sizing along the main axis** is controlled by `flex-grow`, `flex-shrink` and `flex-basis`. In a row, they size widths; in a column, heights.
- **Distribution along the main axis** is `justify-content`.
- **Alignment along the cross axis** is `align-items` and `align-self`.

So "how do I centre vertically?" has no single answer; it depends on the direction. In a row, vertical is the cross axis, so `align-items: center`. In a column, vertical is the main axis, so `justify-content: center`.

```mermaid title="Which property acts on which axis (flex-direction: row)"
flowchart LR
  M["Main axis: horizontal"] --> J["justify-content distributes items"]
  M --> G["flex-grow / shrink / basis size items"]
  C["Cross axis: vertical"] --> A["align-items / align-self position items"]
  C --> AC["align-content positions wrapped lines"]
```

### Reversing and reordering

`row-reverse` and `column-reverse` lay items out from the end. The `order` property (default 0) lets you move individual items: lower values come first. Both change only the *visual* order. Keyboard focus order, screen-reader reading order and text selection still follow the DOM order, so a reversed list read aloud does not match what is on screen. The Web Content Accessibility Guidelines (WCAG) require a meaningful sequence, so reorder content in the HTML when the order carries meaning, and keep `order` and `-reverse` for purely decorative rearrangements.

### Column direction and heights

In `flex-direction: column` the main axis is vertical, so `flex: 1` on an item makes it fill remaining *height*. That only works if the container has a definite height to share. A common app-shell pattern is a full-height column with a header, a flexible main area and a footer:

```css title="styles.css"
.app {
  display: flex;
  flex-direction: column;
  min-height: 100dvh;   /* the container has height to distribute */
}
.app main {
  flex: 1;              /* main area takes all leftover height */
}
```

If the main area should scroll internally instead of growing the page, give `.app` a fixed `height` and the main area `overflow: auto` and `min-height: 0` (the column version of the shrink rule).

## Wrapping {#b5-flex-wrap}

By default a flex container is **single-line**: `flex-wrap: nowrap` keeps every item on one line, and if they do not fit they shrink, and if they cannot shrink enough they overflow. **Wrapping** lets items break onto additional lines instead. With `flex-wrap: wrap`, when the next item does not fit on the current line, it starts a new **flex line** below (in a row container). `wrap-reverse` stacks new lines in the opposite cross direction.

The shorthand `flex-flow` sets both: `flex-flow: row wrap`.

### How wrapped lines are built

The browser fills each line in order, using each item's **hypothetical main size** (its `flex-basis`, clamped by `min-width` and `max-width`). When adding the next item would exceed the container's inner width (counting `gap`), the line breaks. Then **each line is sized independently**: grow and shrink run per line, so the free space of one line is shared only among the items on that line.

```css title="styles.css"
.tags {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
.tag { flex: 0 0 auto; }   /* each tag keeps its natural width */
```

This is a perfect use: tags of varying width flow like words, wrapping when needed, each as wide as its text.

### Responsive cards without media queries

```css title="styles.css"
.cards {
  display: flex;
  flex-wrap: wrap;
  gap: 16px;
}
.card {
  flex: 1 1 240px;   /* prefer 240px, grow to share space, may shrink */
}
```

In a 1,000px container, four cards would need 4 × 240 + 3 × 16 = 1,008px, which is too much, so three fit on a line (3 × 240 + 2 × 16 = 752px), and each of the three grows by a third of the remaining 248px, becoming about 322.7px wide. Narrow the container and fewer fit per line, with no media query.

The catch is the last line. If seven cards wrap as three, three and one, the last card grows to fill its entire line, because lines are independent. Cards on different lines therefore end up different widths and do not form columns. If you want a real grid of equal columns where the last row keeps the same column widths, that is a two-dimensional requirement, and grid's `repeat(auto-fill, minmax(240px, 1fr))` handles it ([[b5-auto-fit-fill]]).

### gap

`gap` (and `row-gap`, `column-gap`) adds space between items and between lines, never on the outer edges. It has been supported in flexbox since Chrome 84, Firefox 63 and Safari 14.1. It replaced the older pattern of margins on items plus a negative margin on the container to cancel the outer edges.

### align-content: positioning the lines

When there are several lines and the container is taller than the lines need, `align-content` decides how the lines are distributed along the cross axis, with the same values as `justify-content` plus `stretch` (the initial behaviour, which shares the extra space among lines). It has no effect on a single-line (`nowrap`) container. It is the property people most often confuse with `align-items`, which positions items *within* each line.

## flex-grow, flex-shrink & flex-basis {#b5-flex-grow-shrink}

These three properties decide each item's size along the main axis. **`flex-basis`** is the item's starting size before free space is shared. **`flex-grow`** is how big a share of positive free space the item takes. **`flex-shrink`** is how much the item gives up when there is not enough space. Together they form the `flex` shorthand, and understanding the algorithm behind them removes most of the mystery from flexbox.

### flex-basis

`flex-basis` is the hypothetical main size of the item before growing or shrinking. Its initial value is `auto`, meaning "use my `width` (in a row) or `height` (in a column) if set, otherwise size me by my content". A length such as `200px` or `30%` sets it directly and takes priority over `width`. `flex-basis: 0` means "pretend I have no size; give me space purely by my grow factor".

Basis is still subject to `min-width`/`max-width`: an item will never end up smaller than its minimum size or larger than its maximum, whatever the algorithm computes.

### Growing

The algorithm in a row container:

1. Compute each item's basis (plus its margins, padding and border, which are never flexed).
2. **Free space** = container's inner width − sum of those outer sizes − total `gap`.
3. If free space is positive, give each item `free space × its grow ÷ total grow`.

Example: a 600px container with three items of basis 100px, 200px and 100px, grow factors 1, 2 and 1, no gap, no padding.

| Item | Basis | Grow | Share of 200px | Final width |
|---|---|---|---|---|
| A | 100 | 1 | 200 × 1/4 = 50 | 150 |
| B | 200 | 2 | 200 × 2/4 = 100 | 300 |
| C | 100 | 1 | 200 × 1/4 = 50 | 150 |

Note that B did not end up twice as wide as A; it received twice as much *extra* space. If you want widths in a strict 1:2:1 ratio, start them all from zero: `flex-basis: 0` with grow 1, 2, 1 gives 150, 300, 150 here as well, but now the ratio holds for any content, since every pixel is distributed by the grow factors.

If the grow factors sum to less than 1, the items take only that fraction of the free space: a single item with `flex-grow: 0.5` takes half the free space and leaves the rest empty.

### Shrinking

If free space is negative (items overflow), the overflow is removed from items in proportion to **shrink factor × basis**, not shrink factor alone. This weighting is deliberate: removing 50px from a 100px item halves it, while removing 50px from a 1,000px item is barely noticeable, so wider items give up more.

Example: a 300px container with two items, both `flex-shrink: 1`, bases 100px and 300px. The overflow is 100 + 300 − 300 = 100px.

| Item | Basis | Shrink × basis | Share of 100px removed | Final width |
|---|---|---|---|---|
| A | 100 | 100 | 100 × 100/400 = 25 | 75 |
| B | 300 | 300 | 100 × 300/400 = 75 | 225 |

Both items end up at 75% of their basis. With `flex-shrink: 0` an item refuses to shrink at all, which is what you want for icons, avatars and buttons whose size must not change.

Shrinking stops at the item's minimum size. For flex items, `min-width: auto` means the content's min-content width (the longest word or unbreakable piece), so items with long words or `white-space: nowrap` stop shrinking early, and the line overflows. If an item hits its minimum (or a maximum while growing), it is frozen at that size and the remaining free space is redistributed among the other items; the specification calls this "resolving flexible lengths". The fix for items that refuse to shrink is `min-width: 0` ([[b5-min-width-zero]]).

### The flex shorthand

Always prefer `flex` over setting the three properties separately: the shorthand sets sensible defaults for the parts you omit.

| You write | Means | Behaviour |
|---|---|---|
| (nothing) | `0 1 auto` | Initial: content size, does not grow, may shrink |
| `flex: auto` | `1 1 auto` | Start from content size, grow and shrink |
| `flex: none` | `0 0 auto` | Rigid: exactly content (or width) size |
| `flex: 1` | `1 1 0%` | Start from zero, share space equally with other `flex: 1` items |
| `flex: 2` | `2 1 0%` | Twice the share of a `flex: 1` sibling |
| `flex: 200px` | `1 1 200px` | Prefer 200px, grow and shrink |
| `flex: 0 0 200px` | — | Exactly 200px (subject to min/max) |

The difference between `flex: 1` and `flex: auto` matters. Three `flex: 1` items get equal widths regardless of content (as long as no item hits its minimum), because they all start from 0. Three `flex: auto` items start from their content widths and share the *remaining* space equally, so an item with more text ends up wider.

> [!WARNING] flex: 1 equal columns can still be unequal
> `flex: 1` columns are equal only while every item can shrink to its share. A column with a long unbreakable string has a large automatic minimum width and grows past its share. Add `min-width: 0` to each item for strictly equal columns.

## Alignment & Centering {#b5-flex-alignment}

Once sizes are known, **alignment** decides where items sit. Flexbox aligns in two directions: **distribution along the main axis** with `justify-content`, and **alignment across the cross axis** with `align-items` (all items) and `align-self` (one item). For multi-line containers, `align-content` positions the lines. Auto margins provide a fourth, very useful tool.

### justify-content (main axis)

`justify-content` decides what to do with leftover main-axis space after items have been sized. If any item has a non-zero `flex-grow`, there is no leftover space, and `justify-content` has no visible effect.

| Value | Effect (row, left-to-right) |
|---|---|
| `flex-start` / `start` (default `normal` behaves as start) | Items packed at the left |
| `flex-end` / `end` | Items packed at the right |
| `center` | Items packed in the middle |
| `space-between` | First item at the left, last at the right, equal space between |
| `space-around` | Equal space around each item (edges get half-size gaps) |
| `space-evenly` | Equal space between items and at both edges |

`flex-start` and `start` differ only for reversed directions: `flex-start` follows the flex direction (the right edge in `row-reverse`), while `start` always means the writing mode's start.

### align-items and align-self (cross axis)

`align-items` on the container sets how each item is placed within its line along the cross axis; `align-self` on an item overrides it.

| Value | Effect (row container) |
|---|---|
| `stretch` (what the default `normal` does) | Item fills the line's height, if its cross size is `auto` |
| `flex-start` / `start` | Top of the line |
| `flex-end` / `end` | Bottom of the line |
| `center` | Vertically centred |
| `baseline` | First lines of text share a baseline |

`stretch` is why flex items in a row are equal height by default, the "equal-height columns" problem solved for free. It only applies when the item's cross size is `auto`: an item with an explicit `height` keeps it. A frequent surprise follows from the same default: an `<img>` inside a row flex container is stretched vertically and distorted; give it `align-self: flex-start` (or `center`) to keep its aspect ratio.

`baseline` aligns items by their first line of text, which looks right for a row of labels and buttons with different font sizes.

There is no `justify-items` or `justify-self` in flexbox: they are ignored on flex containers and items, because the main axis is shared space that items are distributed in, not a cell each item sits in. To move one item along the main axis, use an auto margin.

### Auto margins

In flexbox, a margin set to `auto` absorbs all the free space in its direction, before `justify-content` runs. This is the cleanest way to push one item away from the others:

```css title="styles.css"
.nav { display: flex; gap: 16px; align-items: center; }
.nav .account { margin-left: auto; }   /* push this item and the ones after it right */
```

Every item before `.account` stays at the left; `.account` and anything after it move to the right edge. In a column, `margin-top: auto` on a card's button pins it to the bottom of the card however much text is above it, which is how you align "Buy" buttons across cards of different lengths.

### Centring

The classic centring problem becomes two lines:

```css title="styles.css"
.center {
  display: flex;
  justify-content: center;  /* main axis */
  align-items: center;      /* cross axis */
  min-height: 100dvh;
}
```

An equivalent is `margin: auto` on the single child: auto margins on all sides share the free space equally in both directions. Grid offers a one-liner, `display: grid; place-items: center`, which is a good alternative when there is exactly one child.

### Centring and overflow

When a centred item is larger than its container, it overflows equally on both sides, and the part that overflows past the start edge cannot be reached by scrolling, since scroll containers do not scroll into negative space. This is real data loss for a tall modal centred in a short viewport. The `safe` keyword fixes it: `align-items: safe center` centres when there is room and falls back to `start` when the item would overflow (supported in Chrome 115, Firefox 63 and Safari 17.6 and later). Auto-margin centring already behaves safely, which is why `margin: auto` is a common choice for modals.

## Worked example: a responsive product card row

Requirements: a row of product cards that wrap on small screens; each card has an image, a title that is truncated to one line, a description of varying length, and a "Buy" button aligned along the bottom of every card in the row.

```html title="index.html"
<ul class="products">
  <li class="product">
    <img src="lamp.jpg" alt="Brass desk lamp" width="400" height="300">
    <h3 class="product-title">Brass desk lamp with adjustable arm and dimmer</h3>
    <p>Warm light for late-night reading.</p>
    <button>Buy</button>
  </li>
  <!-- more products -->
</ul>
```

```css title="styles.css"
.products {
  display: flex;
  flex-wrap: wrap;
  gap: 24px;
  list-style: none;
  padding: 0;
}
.product {
  flex: 1 1 260px;          /* prefer 260px, share leftover space */
  min-width: 0;             /* let the truncated title shrink */
  display: flex;            /* a card is itself a column flex container */
  flex-direction: column;
  gap: 8px;
}
.product img {
  width: 100%;
  height: auto;
}
.product-title {
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.product button {
  margin-top: auto;         /* pin to the bottom of the card */
  align-self: flex-start;   /* do not stretch to full card width */
}
```

Walk through it. The outer list is a wrapping row: each card prefers 260px and grows to share its line, so a wide screen shows several cards per line and a phone shows one. Because the default `align-items` is `stretch`, every card on a line is as tall as the tallest one. Inside each card, a column flex container stacks the content; the button's `margin-top: auto` absorbs the leftover height, so all buttons on a line align with the bottom edge. `align-self: flex-start` stops the button stretching across the card's width (in a column, the cross axis is horizontal). The title truncates because the card has `min-width: 0` and the title has the three ellipsis properties.

Known limitation: the last line's cards grow wider than those above, as explained under wrapping. If equal columns matter, switch the outer list to grid and keep everything inside the cards unchanged; that combination (grid for the page, flexbox inside components) is the usual production split.

## When Flexbox vs Grid {#b5-flex-vs-grid}

Flexbox and grid both distribute space and align items, and many layouts can be built with either. The core difference is dimensionality and who is in charge. **Flexbox is one-dimensional and content-out**: you lay items along one axis, items' content influences their sizes, and wrapped lines do not know about each other. **Grid is two-dimensional and layout-in**: you define rows and columns on the container, and items are placed into cells that line up in both directions. See [[b5-grid]] for grid itself.

### Choose flexbox when

- **Items flow along a single axis**: toolbars, navigation bars, button groups, breadcrumbs, tag lists, a row of form controls.
- **Item sizes should come from their content**: tabs as wide as their labels, a search box that takes whatever is left after the logo and buttons.
- **The number of items is unknown and they should wrap like words**, without forming columns.
- **You need one thing pushed to the edge** (auto margins) or simple centring.
- **Inside components**: stacking a card's image, text and actions in a column.

### Choose grid when

- **Items must line up in both rows and columns**: card galleries with equal column widths, dashboards, form layouts with aligned labels, page layouts with header, sidebar, main and footer.
- **The layout is defined independently of the content**: fixed column templates, named areas, items spanning several tracks.
- **The last row must keep the column widths** of the rows above.
- **You want to overlap items** in the same cell without absolute positioning.

### Side-by-side

| Question | Flexbox | Grid |
|---|---|---|
| Dimensions | One (row or column) | Two (rows and columns) |
| Who sets sizes | Items' content and flex factors | Track definitions on the container |
| Wrapped lines align with each other | No | Yes |
| Spacing | `gap` | `gap` |
| Placing an item in a specific spot | `order`, auto margins | Line numbers, named areas |
| Typical use | Components, toolbars, centring | Page layout, galleries, dashboards |

They combine naturally: a grid places the page regions and cards; each card and toolbar uses flexbox internally. When a flex layout starts needing hacks to make wrapped items line up with each other, such as calculated `max-width` on items or invisible placeholder elements to fill the last row, that is the signal to switch to grid. When a grid layout needs columns that are as wide as their content and no more, and nothing must line up with another row, flexbox is likely simpler. Neither is faster in any way that matters for typical pages.

> [!INTERVIEW] A good answer
> "Flexbox for one-dimensional, content-driven layouts like nav bars and toolbars; grid for two-dimensional layouts where things must line up in rows and columns. I usually use grid for page structure and card galleries, and flexbox inside components." Then give a concrete example of a layout that breaks with flexbox, such as the last row of wrapped cards.

## In real systems

Most component libraries expose flexbox through layout primitives: a `Stack` (column with gap), an `Inline` or `Cluster` (wrapping row with gap), and a `Spacer` or auto-margin helper. Tailwind's `flex`, `items-center`, `justify-between`, `gap-4` and `flex-1` utilities map one-to-one to the properties in this lesson, and `min-w-0` exists because the shrink bug is so common. Application shells use a full-height column flex container with a flexible scrolling main area. Browser DevTools have a flexbox overlay that draws each item's basis, free space and final size, which is the fastest way to debug sizing ([[b3-layout-flex-grid]]).

## Common mistakes

**Using `justify-content` while an item has `flex-grow`.** There is no leftover space to distribute, so nothing changes. Remove the grow or use auto margins.

**Confusing `align-items` and `align-content`.** `align-items` positions items within each line; `align-content` positions the lines themselves and only works with wrapping.

**Expecting `flex: 1` items to be equal with long content.** Their automatic minimum width can exceed their share; add `min-width: 0`.

**Stretched images.** The default `stretch` alignment distorts an image in a row; set `align-self` or wrap it.

**Reordering meaningful content with `order` or `row-reverse`.** Keyboard and screen-reader order still follow the DOM.

**Using `justify-self` on a flex item.** It is ignored in flexbox; use an auto margin.

**Forcing a grid with flexbox.** Calculated widths and placeholder items to fix the last row mean you wanted grid.

## Interview perspective

**"justify-content versus align-items?"** Main axis versus cross axis, and the axes depend on `flex-direction`. A strong answer explains why vertical centring uses a different property in a column.

**"What does `flex: 1` mean?"** `1 1 0%`: grow, shrink, start from zero. Compare it with `flex: auto` and `flex: none`.

**"Two items with basis 100px and 300px, shrink 1, in a 300px container. Final widths?"** 75 and 225, because shrink is weighted by basis. Getting the weighting right is a strong signal.

**"How do you push one nav item to the right?"** `margin-left: auto`, and why `justify-self` does not work.

**"Flexbox or grid for a product gallery?"** Grid if columns must line up; explain the last-row problem with wrapping flex.

```quiz
Q: A 600px row container has two items with `flex: 1 1 0%` and `flex: 3 1 0%`, no gap. What are their widths, assuming no minimum sizes interfere?
- [ ] 300px and 300px
- [x] 150px and 450px
- [ ] 200px and 400px
- [ ] 100px and 500px
> Both bases are 0, so all 600px is free space, divided 1:3 by the grow factors: 150px and 450px. Equal widths would ignore the grow factors. If the bases were content sizes (`flex: auto`), only the leftover space would be split 1:3 and the ratio of final widths would not be exactly 1:3.
```

```quiz
Q: Two items with `flex-shrink: 1` have bases of 200px and 600px in a 600px container. How much does each shrink?
- [ ] 100px each
- [x] 50px and 150px
- [ ] 150px and 50px
- [ ] Neither shrinks; they overflow
> The overflow is 200px. Shrinking is weighted by shrink factor times basis (200 and 600), so the first gives up 200 × 200/800 = 50px and the second 200 × 600/800 = 150px, leaving 150px and 450px. Equal shrinking would ignore the basis weighting, which exists so large items give up proportionally more.
```

```quiz
Q: In a `flex-direction: column` container with a definite height, which property centres the items vertically?
- [ ] `align-items: center`
- [x] `justify-content: center`
- [ ] `align-content: center`
- [ ] `vertical-align: middle`
> In a column, the main axis is vertical, and `justify-content` distributes items along the main axis. `align-items: center` would centre them horizontally, the cross axis. `align-content` positions wrapped lines, and `vertical-align` does not apply to flex items.
```

```quiz
Q: Seven cards with `flex: 1 1 240px` wrap into lines of three, three and one. Why is the last card much wider than the others?
- [ ] `flex-wrap` gives the last item extra grow
- [x] Each flex line distributes its own free space, so the lone card grows to fill its whole line
- [ ] The card's `min-width` is larger
- [ ] `gap` is not applied to the last line
> Flex lines are sized independently; the single item on the last line receives all of that line's free space. Flexbox has no concept of columns shared between lines. A grid with `repeat(auto-fill, minmax(240px, 1fr))` keeps the column widths across rows.
```

## Practice

1. Build the toolbar from the first example. Make the window narrow and explain, using the shrink rules, which item shrinks first and why the search box needs `min-width: 0`.
2. Compute by hand the widths of three items with bases 150px, 150px and 300px and grow 1, 1, 2 in an 800px container with a 20px gap. Verify with the DevTools flexbox overlay.
3. Build a card whose button always sits at the bottom using only auto margins.
4. Build the same product gallery once with wrapping flexbox and once with grid, and write two sentences about which you would ship and why.
5. Centre a modal taller than the viewport with `align-items: center`, observe the unreachable top, then fix it two ways.

## Quick revision {#quick-revision}

- `display: flex` makes a container; direct children are flex items.
- Main axis = `flex-direction` (row follows the text direction); cross axis is perpendicular.
- `order` and `-reverse` change visual order only; DOM order drives focus and screen readers.
- `flex-wrap: wrap` creates independent lines; grow/shrink run per line; last line items grow to fill it.
- `gap` spaces items and lines, never edges. `align-content` positions lines (multi-line only).
- `flex-basis` = starting size (`auto` uses width/content). Free space = container − outer bases − gaps.
- Grow: share free space by grow factor. Shrink: share overflow by shrink × basis.
- Items freeze at min/max sizes; flex items' `min-width: auto` = min-content, so add `min-width: 0`.
- `flex: 1` = `1 1 0%`; `flex: auto` = `1 1 auto`; `flex: none` = `0 0 auto`; initial = `0 1 auto`.
- `justify-content` main axis (no effect if items grow); `align-items`/`align-self` cross axis; default stretch.
- No `justify-self` in flexbox; use `margin: auto` to push items. `safe center` avoids unreachable overflow.
- Flexbox: one-dimensional, content-driven. Grid: two-dimensional, container-defined. Grid for pages and galleries, flex inside components.

## Key takeaways {#key-takeaways}

- Every flexbox property acts on either the main axis or the cross axis, and `flex-direction` decides which is which.
- Sizes come from a basis plus a share of free space: grow by grow factor, shrink by shrink factor weighted by basis, never below the minimum size.
- `flex: 1` starts items from zero for equal shares; `flex: auto` starts from content size.
- `justify-content` distributes leftover main-axis space, `align-items` positions items across it, and auto margins push individual items.
- Wrapped flex lines do not align with each other; when items must form columns, use grid.
- Pair the two: grid for two-dimensional structure, flexbox for one-dimensional components inside it.
