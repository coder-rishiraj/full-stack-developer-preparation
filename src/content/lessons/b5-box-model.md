---
summary: Every element the browser lays out is a rectangle made of content, padding, border and margin. You will learn how those layers add up to the size you see, why `box-sizing` changes that arithmetic, when vertical margins merge, what happens to content that does not fit, and why flex and grid children refuse to shrink until you set `min-width: 0`.
difficulty: beginner
minutes: 45
objectives:
  - Calculate the rendered width and height of a box from its content, padding, border and margin
  - Choose between content-box and border-box and explain why most projects reset to border-box
  - Predict when vertical margins collapse and apply the rules for positive and negative margins
  - Compare the overflow values and explain their side effects on scrolling, sticky positioning and formatting contexts
  - Debug flex and grid items that overflow their container by understanding automatic minimum sizes
---

## Introduction

You give a card `width: 300px`, add some padding and a border, and the card comes out 334 pixels wide. You put two paragraphs with `margin: 20px` one above the other and the gap between them is 20 pixels, not 40. You put a long URL inside a flex item and the whole row pushes off the right edge of the screen even though every item was supposed to shrink. None of these are browser bugs. They all follow from one model that the browser applies to every element it lays out: the **box model**.

The box model says that each element generates a rectangular **box**, and that box is built from four nested layers. Once you know how the layers are measured, which ones `width` and `height` refer to, and how neighbouring boxes interact, CSS sizing stops being trial and error. This lesson builds that model from the ground up and then covers the four situations where it most often surprises people: the `box-sizing` switch, margin collapse, overflow, and the automatic minimum size of flex and grid items.

You will use this every day. Every component's spacing, every scroll area, every "why is there a horizontal scrollbar" investigation starts here. In the browser's rendering pipeline the box model is what the layout step computes; [[b3-layout]] covers that step from the engine's side.

## Before you start

- **Basic CSS syntax** — selectors, properties and values. The cascade decides which declarations win; see [[b5-cascade]] if that is new.
- **Block and inline elements** — the difference between a `<div>` that starts on a new line and a `<span>` that flows inside text. This lesson recaps what matters; the full story is in [[b5-display]].

## The intuition

Picture a framed photograph hanging on a wall. The photo itself is the **content**. The white mat around the photo, inside the frame, is the **padding**: it gives the photo breathing room and shares its background. The wooden frame is the **border**. The empty wall space you leave between this frame and the next one is the **margin**: it belongs to nobody, is always transparent, and only exists to push other things away.

The analogy holds well for the layers. It stops working at margins between two frames: on a wall, two frames each wanting 20 cm of space end up 40 cm apart, but in CSS, two vertical block margins can merge into one. That exception has its own section below.

## The four layers

Each box has four edges, from the inside out:

| Layer | What it holds | Background painted? | Affects layout size? |
|---|---|---|---|
| Content | Text, images, child boxes | Yes | Yes |
| Padding | Space between content and border | Yes (element's background) | Yes |
| Border | The visible line (may be width 0) | Its own colour/style | Yes |
| Margin | Space outside the border | Never — always transparent | Yes, for neighbours |

The areas they enclose are called the **content box**, **padding box**, **border box** and **margin box**. These names matter, because many CSS features say which box they refer to: `background-clip: padding-box`, `box-sizing: border-box`, and so on.

Here is a box with every layer set:

```html title="index.html"
<div class="card">Hello</div>
```

```css title="styles.css"
.card {
  width: 300px;
  height: 100px;
  padding: 16px;
  border: 1px solid #999;
  margin: 24px;
}
```

With the browser's default sizing rule, `width` and `height` describe the **content box** only. So the border box, the rectangle you actually see, is:

- width: 300 + 16 + 16 + 1 + 1 = **334px**
- height: 100 + 16 + 16 + 1 + 1 = **134px**

The margin adds 24px on every side outside that, so the element *occupies* 382 × 182 pixels of space in the layout, but you see a 334 × 134 card. Browser DevTools show exactly this as a nested diagram in the Computed panel (see [[b3-devtools-computed-layout]]), and it is the fastest way to check your arithmetic.

### A few rules about the layers

**Padding cannot be negative; margins can.** A negative margin pulls the box (or its neighbour) towards it, which is a legitimate technique for overlapping elements.

**Percentages for padding and margin resolve against the width of the containing block, on all four sides.** `padding-top: 50%` is half the *width* of the parent, not half its height. This is surprising, but it is the basis of the old "aspect-ratio box" trick (`padding-top: 56.25%` for 16:9). Today, use the `aspect-ratio` property instead.

**`outline` and `box-shadow` are not part of the box model.** They are drawn outside or over the border box and never move other elements, which is why focus rings use `outline`: adding one on focus does not shift the page.

**`margin: 0 auto` centres a block horizontally** when it has a width smaller than its container: the browser splits the leftover space equally between the two `auto` margins. Vertical `auto` margins on a normal block resolve to 0, so this trick does not centre vertically in normal flow (it does inside flexbox, see [[b5-flexbox]]).

**Inline boxes follow different rules.** On a non-replaced inline element such as `<span>` or `<a>`, `width` and `height` are ignored, and vertical margins have no effect. Vertical padding and borders are painted but do not push the lines above and below apart, so they can overlap neighbouring text. If you need an inline element with real dimensions, make it `inline-block` ([[b5-inline-block]]).

## box-sizing {#b5-box-sizing}

`box-sizing` is the property that decides what `width` and `height` measure. It has two values that browsers support:

- **`content-box`** (the initial value): `width` and `height` set the content box. Padding and border are added on top.
- **`border-box`**: `width` and `height` set the border box. Padding and border are carved out of that size, and the content box is whatever remains.

Take the same card and switch the rule:

```css title="styles.css"
.card {
  box-sizing: border-box;
  width: 300px;
  padding: 16px;
  border: 1px solid #999;
}
```

Now the card is exactly 300px wide on screen. The content box shrinks to 300 − 32 − 2 = **266px**. You changed the padding without changing the visible size, which is almost always what a designer means by "the card is 300 wide".

### Why content-box causes overflow

The problem with `content-box` shows up the moment you mix percentages with fixed padding:

```css title="styles.css"
.search-input {
  width: 100%;
  padding: 8px 12px;
  border: 1px solid #ccc;
}
```

Under `content-box`, the input's *content* is 100% of its parent, and then 24px of padding plus 2px of border are added. The input is 26px wider than its container and sticks out the right side. There is no plain `width` value that fixes this; you would need `width: calc(100% - 26px)` and keep it in sync with the padding. Under `border-box`, `width: 100%` already includes the padding and border, and the input fits.

### The standard reset

Because `border-box` makes component sizes predictable, nearly every modern codebase applies it globally:

```css title="reset.css"
*,
*::before,
*::after {
  box-sizing: border-box;
}
```

Pseudo-elements are listed explicitly because the universal selector `*` does not match `::before` and `::after`. A variant you will also see sets `html { box-sizing: border-box; }` and `*, *::before, *::after { box-sizing: inherit; }`. Its advantage is that a third-party widget written for `content-box` can be fixed by setting `box-sizing: content-box` on its root, and every descendant inherits the old behaviour.

### Edge cases worth knowing

**A border box cannot be smaller than its padding plus border.** If you set `width: 20px` with `padding: 16px` under `border-box`, the content box would need to be −12px. It is clamped to 0, and the box renders 32px wide (plus border), larger than you asked.

**`box-sizing` also changes `min-width`, `max-width`, `min-height` and `max-height`.** They measure the same box that `width` and `height` do.

**There is no `padding-box` value in today's browsers.** Firefox once supported it; it was removed and is not in the current specification.

**Some form controls already use border-box by default.** Browser user-agent stylesheets give certain controls (for example checkboxes and radio buttons) `border-box` sizing, which is one reason form controls used to be hard to align with other elements. A global reset makes them consistent.

> [!NOTE] It does not change the space the box occupies
> `box-sizing` only changes what `width` means. Margins are always outside the border box, whichever value you use, so a `border-box` element with `margin: 24px` still pushes its neighbours 24px away.

## Margin collapse {#b5-margin-collapse}

**Margin collapse** is the rule that, in some situations, two or more vertical margins that touch each other merge into a single margin instead of adding up. It applies to block-level boxes in normal flow, and only along the block direction (top and bottom margins in horizontal writing). Horizontal margins never collapse.

The rule exists because of how documents were styled. Headings and paragraphs carry default top and bottom margins. If those margins added up, a heading followed by a paragraph would get a double-size gap, and the first paragraph in a section would get its own margin plus the section's. Collapsing means "keep at least this much space between me and the next thing", which matches how typographers think about spacing.

### Case 1: adjacent siblings

```html title="index.html"
<p class="a">First</p>
<p class="b">Second</p>
```

```css title="styles.css"
.a { margin-bottom: 30px; }
.b { margin-top: 20px; }
```

The gap between the paragraphs is **30px**, not 50px. When both margins are positive, the collapsed margin is the larger of the two.

### Case 2: parent and first or last child

```html title="index.html"
<section class="hero">
  <h1>Welcome</h1>
</section>
```

```css title="styles.css"
.hero { background: navy; }
h1 { margin-top: 40px; }
```

You might expect a 40px band of navy above the heading. Instead, the navy background starts right at the heading's top edge and the 40px gap appears *above the section*. The heading's top margin collapsed through its parent's top edge and combined with the section's own top margin (0 here).

This happens because nothing separates the parent's top margin from the child's top margin. The same applies to the bottom margin of a last child and its parent, provided the parent has no fixed `height` or `min-height` holding them apart. Collapse through the parent is prevented by any of the following:

- a non-zero `padding-top` or `border-top` on the parent (for the bottom edge, bottom padding or border);
- inline content or a line box before the child;
- the parent establishing a new block formatting context, for example with `display: flow-root` (see [[b5-bfc]]);
- clearance between them (a cleared float).

The usual fix is the smallest of these: give the parent `padding-top`, or `display: flow-root`.

### Case 3: empty blocks

A block with no content, padding, border or height has its own top and bottom margins touching each other, so they collapse together, and then with whatever is around them. An empty `<div style="margin: 20px 0">` between two paragraphs with 10px margins produces one 20px gap, not 40px.

### Negative margins

The collapsed margin is computed from all the margins taking part:

- all positive: the **largest** wins;
- all negative: the **most negative** wins;
- mixed: the **largest positive plus the most negative** (that is, their sum).

So `margin-bottom: 30px` meeting `margin-top: -10px` gives a 20px gap.

### When margins do not collapse

Margins collapse only between in-flow block-level boxes inside the same block formatting context. They do **not** collapse for:

- **flex items and grid items** — inside a flex or grid container every margin is honoured, which is one reason spacing feels simpler there;
- **floats** and **absolutely positioned** elements;
- **inline-block** elements;
- a box and its children when that box establishes a new block formatting context (its own margins can still collapse with its siblings).

> [!TIP] Avoid collapse by design
> Many teams sidestep the whole topic by spacing children with `gap` on a flex or grid parent, or by applying margin in one direction only (for example only `margin-bottom`). Fewer touching margins means fewer surprises.

## Overflow {#b5-overflow}

**Overflow** is what happens when a box's content is bigger than the box: a fixed-height panel with too much text, a long unbroken URL in a narrow column, a wide table inside a phone layout. The `overflow` property decides what the browser does with the part that does not fit. It is a shorthand for `overflow-x` and `overflow-y`, and it applies to block containers, flex containers and grid containers.

| Value | Content outside the box | Scrollbars | Scrollable by code? | Creates a scroll container |
|---|---|---|---|---|
| `visible` (initial) | Drawn outside the box | No | No | No |
| `hidden` | Clipped | No | Yes (`scrollTop`, focus, anchors) | Yes |
| `clip` | Clipped | No | No | No |
| `scroll` | Clipped | Always shown | Yes | Yes |
| `auto` | Clipped | Only when needed | Yes | Yes |

Note that `visible` does not make the box grow. With a fixed `height` the content simply spills out and paints over whatever comes next, while the layout still thinks the box is its declared height. Without a fixed height there is usually no vertical overflow at all, because a block grows to fit its content; that is why the cleanest fix for many overflow bugs is to remove a hard-coded `height` and use `min-height`.

### hidden versus clip

`overflow: hidden` clips the content visually, but the box is still a **scroll container**: JavaScript can set `scrollTop`, a focused element inside can scroll into view, and a `#fragment` link can scroll it. `overflow: clip` (supported in Chrome 90, Firefox 81 and Safari 16 onward) clips and forbids all scrolling. It also does not create a block formatting context, while `hidden` does. `overflow-clip-margin` lets clipped content extend a little past the edge with `clip`, useful for shadows.

### The axis rule

You can set the axes separately, but there is a catch: if one axis is `visible` (or `clip`) and the other is a scrolling value, `visible` is computed as `auto`. You cannot have content spill out horizontally from a box that scrolls vertically. `overflow-x: visible; overflow-y: auto;` behaves as `auto` on both axes. The pair `clip` with `visible` is allowed.

### Side effects

Choosing a value other than `visible` or `clip` changes more than painting:

- **It creates a block formatting context.** The box contains its floats and its children's margins no longer collapse through it. People used `overflow: hidden` as a clearfix for this reason ([[b5-containing-floats]]).
- **It breaks `position: sticky` for descendants.** A sticky element sticks within its nearest scroll container. If an ancestor has `overflow: hidden`, that ancestor becomes the scroll container, it never scrolls, and the sticky element appears not to work. This is one of the most common sticky bugs ([[b5-sticky]]).
- **It clips descendants positioned against it.** An absolutely positioned dropdown inside a card with `overflow: hidden` is cut off at the card's edge if the card is its containing block or sits between the dropdown and its containing block.
- **It changes the minimum size of flex and grid items** (next section).

### Truncating text with an ellipsis

Single-line truncation needs three properties working together:

```css title="styles.css"
.file-name {
  white-space: nowrap;      /* keep it on one line so it can overflow */
  overflow: hidden;         /* clip the overflow */
  text-overflow: ellipsis;  /* draw ... at the clip edge */
}
```

`text-overflow` only describes how clipped inline content is marked; on its own it does nothing, because without `overflow: hidden` nothing is clipped, and without `nowrap` the text wraps instead of overflowing. For multi-line truncation, use `line-clamp` (`-webkit-line-clamp` with `display: -webkit-box` and `-webkit-box-orient: vertical`, supported in all major browsers). For long words that should wrap instead, use `overflow-wrap: anywhere`.

### The 100vw scrollbar

`width: 100vw` is a classic source of horizontal scrollbars. The `vw` unit measures the viewport *including* the vertical scrollbar on systems where scrollbars take up space (Windows, and macOS with "always show scrollbars"). A `100vw` element is then wider than the page by the scrollbar's width. Use `width: 100%` for full-width blocks; see [[b5-viewport-units]].

## min-width: 0 & Flex/Grid Shrink Bugs {#b5-min-width-zero}

This is the bug: you build a row with an icon, a title and a button. The title is a flex item with `flex: 1`, and you add `text-overflow: ellipsis` so long titles are truncated. With a short title it is fine. With a long file name, the title does not truncate, the row grows wider than its container, and the button is pushed off-screen. Adding `min-width: 0` to the title fixes it. Here is why.

### The automatic minimum size

For most elements the initial value of `min-width` acts as 0. For **flex items**, `min-width: auto` has a special meaning: the item's **automatic minimum size**, which is roughly its **min-content width** — the width of the longest word or unbreakable piece of content it holds (capped by its specified `width`, if it has one). The flex algorithm will shrink an item, but never below that minimum.

The rule exists to protect content. Without it, `flex-shrink` would happily squash a button to 10px wide and its label would overlap its neighbours. The browser assumes you would rather overflow the container than destroy the item.

For the title with a long unbroken file name, the min-content width *is* the full file name, because `white-space: nowrap` makes the whole line one unbreakable run. The item refuses to be narrower than the name, so it is never clipped, so the ellipsis never appears, and the row overflows.

```html title="index.html"
<div class="row">
  <img class="icon" src="file.svg" alt="" width="24" height="24">
  <span class="title">quarterly-report-final-v12-approved-by-legal.pdf</span>
  <button>Download</button>
</div>
```

```css title="styles.css"
.row {
  display: flex;
  gap: 8px;
  align-items: center;
  width: 320px;
}
.title {
  flex: 1;
  min-width: 0;            /* allow shrinking below the text's width */
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
```

Setting `min-width: 0` replaces the automatic minimum with an explicit zero, so the flex algorithm can shrink the title to whatever space is left, and `overflow: hidden` plus `text-overflow` then truncate it.

There is a second way out: the automatic minimum only applies to flex items whose `overflow` is `visible` (strictly, items that are not scroll containers). A flex item with `overflow: hidden` or `auto` already has a minimum of 0. In the example above, `overflow: hidden` alone would have been enough; writing `min-width: 0` as well makes the intent obvious to the next reader and keeps working if someone removes the overflow.

### Nested flex containers

The bug often appears one level up. If the row above sits inside another flex item, say a sidebar layout where the main column is `flex: 1`, then the main column has its own automatic minimum equal to *its* content's min-content width, which includes the long file name. The inner fix does nothing until the outer column also gets `min-width: 0`. When an ellipsis refuses to appear, walk up the tree and check every flex item between the text and the container that has a definite width.

In a `flex-direction: column` container the same rule applies to `min-height`: a column item will not shrink below its content height, which is why a scrollable panel inside a column layout often needs `min-height: 0` before its `overflow: auto` will scroll.

### The grid version

Grid items have the same automatic minimum. The more common grid trap is the `fr` unit: a track sized `1fr` means `minmax(auto, 1fr)`, and that `auto` minimum is the content's min-content size. A grid of `repeat(3, 1fr)` columns therefore stops being equal as soon as one cell holds a long word, a wide `<pre>` code block, or an image with a large intrinsic width; that column grows and the grid overflows.

```css title="styles.css"
.grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr)); /* truly equal columns */
  gap: 16px;
}
```

`minmax(0, 1fr)` sets the minimum to zero, so each track gets exactly a third of the free space, and the overflowing content is then handled inside the cell (with `overflow: auto` on a code block, say). See [[b5-minmax]] and [[b5-grid]].

> [!INTERVIEW] What interviewers look for
> "My flex child with `text-overflow: ellipsis` won't truncate" is a favourite practical question. A strong answer names the automatic minimum size of flex items, explains that it defaults to min-content to protect content, and gives both fixes (`min-width: 0` or a non-visible `overflow`), plus the nested-container case.

## Worked example: debugging a card

A teammate reports that a card grid shows a horizontal scrollbar on phones. The relevant CSS:

```css title="styles.css"
.cards {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 16px;
}
.card {
  width: 100%;
  padding: 16px;
  border: 1px solid #ddd;
  margin-top: 24px;
}
.card pre { white-space: pre; }
```

Work through it layer by layer.

1. **No `box-sizing` reset.** Each `.card` is 100% of its grid cell *plus* 34px of padding and border, so every card overflows its cell by 34px. Add the global `border-box` reset (or remove `width: 100%`, since grid items stretch to fill their cell by default).
2. **`1fr` with unbreakable content.** A card containing a `<pre>` with a long line has a min-content width equal to that line. The `1fr` track's automatic minimum grows to fit it, and the grid becomes wider than the screen. Change to `repeat(2, minmax(0, 1fr))` and give `pre` an `overflow-x: auto` so the code scrolls inside its card.
3. **The margin does not collapse.** The `margin-top: 24px` on grid items is fully honoured (grid items never collapse margins), and it adds to the 16px row gap, giving 40px between rows. That may be intended, but `gap` alone is the cleaner tool.

After the fixes, each card is exactly half the row minus half the gap, wide code scrolls in place, and nothing overflows the viewport.

## In real systems

Design systems define spacing in tokens (4px, 8px, 16px...) and apply them as padding inside components and `gap` between them, precisely because padding never collapses and `gap` never double-counts. Margins are reserved for flow content such as article prose, where collapse is helpful: a CSS "prose" style for rendered Markdown leans on headings and paragraphs having collapsing vertical margins.

Every popular CSS reset (modern-normalize, Tailwind's Preflight, Josh Comeau's reset) starts with the global `border-box` rule. Component libraries that render long user content (file names, email subjects, table cells) bake `min-width: 0` into their flex and grid primitives so product engineers do not rediscover the shrink bug in every screen.

Overflow decisions shape scrolling architecture: an app shell typically makes `html` and `body` non-scrolling and gives one main region `overflow: auto`, which then becomes the scroll container that sticky headers and "scroll into view" calls are relative to.

## Trade-offs and alternatives

| Choice | Use it when | Cost |
|---|---|---|
| `border-box` everywhere | Component and app layout (almost always) | Third-party CSS written for `content-box` may need a local override |
| `content-box` | Matching legacy widgets, or when content size is the real constraint | Width arithmetic must account for padding and border |
| Margins between blocks | Long-form text where collapse gives typographic spacing | Collapse rules surprise people in UI layout |
| `gap` on flex/grid | Spacing between UI items | Only works inside a flex, grid or multi-column container |
| `overflow: hidden` | Clip decoration or contain floats | Breaks sticky descendants, clips dropdowns and focus rings |
| `overflow: clip` | Pure visual clipping without a scroll container | Needs a 2022-era browser (Safari 16+) |

## Common mistakes

**`width: 100%` plus padding under `content-box`.** The element overflows its parent by its horizontal padding and border. Fix with the global `border-box` reset; often you can also delete `width: 100%`, since blocks already fill their container.

**Assuming `height` includes margin.** Margin is never part of the element's size; it only affects how far neighbours are pushed.

**Expecting padding to collapse.** Only margins collapse. If you need spacing that never merges, use padding or `gap`.

**Fighting the parent-child margin collapse with `overflow: hidden`.** It works, but it also clips shadows, dropdowns and focus rings. Prefer `padding-top` on the parent or `display: flow-root`.

**Adding `text-overflow: ellipsis` alone.** It needs `overflow: hidden` and `white-space: nowrap`, and inside flex or grid it also needs the item to be allowed to shrink (`min-width: 0`).

**Using `1fr` columns for content you do not control.** One long word makes the columns unequal and can overflow the page; use `minmax(0, 1fr)`.

**Wrapping a sticky header's ancestor in `overflow: hidden`.** The header stops sticking because it now sticks inside a box that never scrolls.

## Interview perspective

**"Explain the box model."** Draw the four nested rectangles, say which ones `width` refers to under each `box-sizing` value, and mention that margins are transparent and may collapse. Strong candidates add that `outline` and `box-shadow` do not affect layout.

**"What is margin collapse, and how do you prevent it?"** Give the three cases (siblings, parent and child, empty blocks), the max/min/sum rule for negative margins, and the contexts where it never happens (flex, grid, floats, absolute positioning, BFC boundaries).

**"A flex child will not truncate with an ellipsis. Why?"** Automatic minimum size; fix with `min-width: 0` or `overflow: hidden`; check outer flex items too.

**"Why does `width: 100vw` cause a horizontal scrollbar?"** Viewport units include the classic scrollbar's width; use `100%`.

A good follow-up answer to "why does `overflow: hidden` fix a collapsed parent?" connects it to block formatting contexts, which shows you understand the mechanism rather than a list of tricks.

```quiz
Q: Under `box-sizing: content-box`, an element has `width: 200px; padding: 10px; border: 2px solid; margin: 20px`. How wide is its visible border box?
- [ ] 200px
- [x] 224px
- [ ] 264px
- [ ] 176px
> Under content-box, `width` is the content only, so the border box adds both paddings (20px) and both borders (4px): 224px. 264px wrongly includes the margins, which are outside the border box and never part of its size. 176px is what you would get by subtracting padding and border, which is closer to how border-box works in reverse.
```

```quiz
Q: A paragraph with `margin-bottom: 40px` is followed by a paragraph with `margin-top: -15px`. Both are normal blocks in the same container. What is the gap between them?
- [ ] 40px
- [ ] 55px
- [x] 25px
- [ ] 15px
> When positive and negative margins collapse, the result is the largest positive margin plus the most negative one: 40 + (−15) = 25px. Margins never simply add when they collapse, which rules out 55px, and the negative margin is not ignored, which rules out 40px.
```

```quiz
Q: A flex item has `flex: 1; overflow: visible; white-space: nowrap` and contains a long file name. It overflows the container instead of shrinking. Which change alone lets it shrink?
- [ ] `flex-shrink: 10`
- [x] `min-width: 0`
- [ ] `box-sizing: border-box`
- [ ] `max-width: 100%` on the container
> Flex items have an automatic minimum width equal to their min-content size, which here is the whole file name. No shrink factor can go below a minimum, so raising `flex-shrink` changes nothing. `min-width: 0` removes the floor. `box-sizing` only changes how padding and border are counted.
```

## Practice

1. Without DevTools, compute the border-box size of `width: 50%; padding: 5%; border: 4px` inside a 600px-wide parent under both `box-sizing` values. Then check it in DevTools.
2. Build a section with a coloured background whose first child is an `<h2>`. Observe the margin escaping the section, then fix it three different ways and list each fix's side effects.
3. Create a scrollable panel with a sticky header inside it, then wrap the panel in a `div` with `overflow: hidden` and explain what changes and why.
4. Build a two-column flex layout (fixed sidebar, flexible main column) whose main column contains a row with a truncating title. Find the minimum set of `min-width: 0` declarations that makes the ellipsis work.

## Quick revision {#quick-revision}

- Box = content, padding, border, margin; margin is transparent and outside the size.
- `content-box` (default): `width` = content; padding and border added. `border-box`: `width` = content + padding + border.
- Reset: `*, *::before, *::after { box-sizing: border-box; }`.
- Percent padding and margin use the containing block's width on all sides.
- `outline` and `box-shadow` never affect layout; inline boxes ignore `width`, `height` and vertical margins.
- Vertical margins of in-flow blocks collapse: siblings, parent with first/last child, empty blocks.
- Collapse result: max positive + most negative. None in flex, grid, floats, absolute, inline-block, or across a BFC boundary.
- `overflow`: visible, hidden (scroll container, clips), clip (no scrolling, no BFC), scroll, auto.
- Non-visible overflow creates a BFC, breaks sticky descendants, clips positioned children.
- Ellipsis needs `white-space: nowrap; overflow: hidden; text-overflow: ellipsis`.
- Flex/grid items: `min-width: auto` = min-content floor. Fix with `min-width: 0` (or `min-height: 0` in columns) or non-visible overflow.
- `1fr` = `minmax(auto, 1fr)`; use `minmax(0, 1fr)` for equal columns.

## Key takeaways {#key-takeaways}

- Every element is four nested rectangles, and knowing which rectangle a property measures explains most sizing surprises.
- Use `border-box` globally so that `width` means the size you see.
- Vertical margins between normal blocks merge instead of adding; flex and grid layouts avoid this, and `gap` is the safer spacing tool for UI.
- Overflow values do more than clip: they create scroll containers and formatting contexts, which affects sticky positioning, floats and dropdowns.
- Flex and grid items will not shrink below their content unless you set `min-width: 0` (or `minmax(0, 1fr)` for tracks), and the fix may be needed on every nested level.
