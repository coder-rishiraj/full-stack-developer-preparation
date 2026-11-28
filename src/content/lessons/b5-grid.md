---
summary: CSS Grid lays out content in rows and columns at the same time. You will learn how tracks, the fr unit, minmax(), named areas, auto-fit/auto-fill and subgrid work, so you can build page shells, card galleries and dashboards that adapt to their space without fighting the browser.
difficulty: intermediate
minutes: 50
objectives:
  - Explain how the browser sizes grid tracks, including how fr shares free space after fixed tracks and gaps
  - Use minmax() and minmax(0, 1fr) to control how far tracks can grow and shrink
  - Design page layouts with grid-template-areas and place items by line numbers and spans
  - Compare auto-fit and auto-fill and choose the right one for a responsive card grid
  - Use subgrid to align nested content across sibling components
---

## Introduction

Most interface layouts are two-dimensional. A page shell has a header across the top, a sidebar on the left, the main content beside it and a footer underneath. A dashboard has widgets that line up both horizontally and vertically. A gallery of product cards needs the cards in each row to share column widths, and the rows to share heights.

Before Grid, CSS had no tool that controlled rows and columns together. Developers used floats, tables, inline-block tricks and, later, nested [[b5-flexbox|flexbox]] containers. Flexbox is excellent at distributing items along *one* line, but each flex line is sized independently: a flex row does not know what the row below it is doing, so columns drift out of alignment unless you fix every width by hand.

**CSS Grid** solves this by letting a container define a set of rows and columns — a grid — and then placing its children into the cells of that grid. Sizing happens in both directions at once: every item in a column shares that column's width, and every item in a row shares that row's height. Grid has been supported in all major browsers since 2017; `subgrid` arrived later and became available everywhere in 2023.

## Before you start

- **The box model** — content, padding, border and margin, and how `box-sizing` changes what `width` means. See [[b5-box-model]].
- **Flexbox basics** — main axis, `flex-grow` and wrapping, so you can compare the two systems. See [[b5-flexbox]].
- **CSS units** — `px`, `rem`, `%` and viewport units. See [[b5-units]].

## The intuition

Think of a grid as a sheet of graph paper you draw on the container. You decide where the vertical and horizontal lines go. The strips between two adjacent lines are **tracks** — column tracks run top to bottom, row tracks run left to right. Where a row track crosses a column track you get a **grid cell**. A rectangle of one or more cells is a **grid area**, and each child of the container (a **grid item**) occupies one area.

The important shift from flexbox is *who decides the sizes*. In flexbox, the items push and negotiate along a line. In Grid, the container declares the tracks, and items are placed into them. Items can still influence track sizes — an `auto` track grows to fit its content — but the structure belongs to the container.

```css title="layout.css"
.page {
  display: grid;
  grid-template-columns: 240px 1fr;   /* two column tracks */
  grid-template-rows: auto 1fr auto;  /* three row tracks */
  min-height: 100vh;
}
```

This draws three vertical lines (numbered 1, 2, 3) and four horizontal lines (1 to 4). Children are placed into cells in source order, filling the first row left to right, then the next row, unless you tell them otherwise.

## Tracks, fr and gap {#b5-grid-tracks}

A **track** is a single row or column of a grid: the space between two neighbouring grid lines. You define column tracks with `grid-template-columns` and row tracks with `grid-template-rows`, listing one size per track. The space between tracks is set with `gap`.

### Track sizes

Each value in the list is a track size, and the common ones behave quite differently:

| Value | What the track does |
|---|---|
| `200px`, `12rem` | Fixed size, regardless of content or container |
| `25%` | Percentage of the grid container's content box |
| `auto` | Sized to its content, and stretches to absorb leftover space if no `fr` tracks exist |
| `min-content` | As narrow as the content can get (the longest unbreakable word) |
| `max-content` | As wide as the content wants with no wrapping |
| `1fr`, `2fr` | A share of the *free space* left after everything else is sized |
| `fit-content(300px)` | Like `auto`, but never larger than the given limit |

`repeat()` saves typing: `repeat(4, 1fr)` is four equal tracks, and `repeat(2, 100px 1fr)` expands to `100px 1fr 100px 1fr`.

### How fr shares free space

The **fr unit** (fraction) represents a share of the free space in the grid container. The browser works it out in a fixed order:

1. Start with the container's inner width.
2. Subtract all gaps.
3. Subtract every non-flexible track (`px`, `%`, `auto`, `min-content`…), sized first.
4. Divide what remains among the `fr` tracks in proportion to their numbers.

Take a 1000px-wide container with `grid-template-columns: 200px 1fr 2fr` and `gap: 20px`. Two gaps cost 40px, the fixed track costs 200px, so 760px is free. There are 3 fr in total, so 1fr = 253.33px: the second column is 253.33px and the third 506.67px. Change the container to 700px and the free space becomes 460px — the fixed column stays 200px while the flexible columns shrink to 153.33px and 306.67px.

That ordering is why `fr` is safer than percentages when you also use gaps. With `grid-template-columns: repeat(4, 25%)` and `gap: 20px`, the four tracks already consume 100% of the width, and the three gaps add 60px more, so the grid overflows its container. `repeat(4, 1fr)` subtracts the gaps first and fits exactly.

> [!WARNING] `1fr` has a hidden minimum
> `1fr` is shorthand for `minmax(auto, 1fr)`. The `auto` minimum means a track will not shrink below the minimum content size of its items. A long URL, a wide `<pre>` block or an image with a fixed width inside a `1fr` column forces that column wider, and the other columns lose space. When you need columns that stay equal no matter what, write `minmax(0, 1fr)` — covered in the [minmax() section](#b5-minmax).

### gap

`gap` (formerly `grid-gap`) sets the gutter between tracks: `gap: 16px` for both directions, or `gap: 24px 16px` for row gap then column gap. Gaps only appear *between* tracks, never at the outer edges, which is exactly what card layouts usually want — previously you had to add margins to every item and then cancel the extra margin on the outer ones.

### The explicit and implicit grid

The tracks you list form the **explicit grid**. If there are more items than cells, or you place an item outside the explicit grid, the browser creates extra tracks automatically. These form the **implicit grid**, and their size comes from `grid-auto-rows` and `grid-auto-columns` (default `auto`).

```css title="feed.css"
.feed {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  grid-auto-rows: minmax(120px, auto); /* every new row: at least 120px */
  gap: 16px;
}
```

With 10 items and three columns, the explicit grid has no row tracks defined, so all four rows are implicit and each gets `minmax(120px, auto)`. Forgetting `grid-auto-rows` is a common source of "why are my rows different heights?" — implicit `auto` rows each size to their own tallest item.

`grid-auto-flow` controls the direction automatic placement fills: `row` (the default), `column`, or with `dense`, which lets later small items fill holes left by earlier large ones. `dense` changes visual order without changing DOM order, so keyboard focus and screen readers follow a different sequence from what sighted users see; use it for decorative galleries, not for content whose order matters.

### Placing items by line

Items can be placed explicitly with line numbers. Lines are counted from 1; negative numbers count from the end of the *explicit* grid, so `-1` is the last line.

```css title="placement.css"
.hero    { grid-column: 1 / -1; }     /* span every explicit column */
.feature { grid-column: span 2; }     /* two columns, wherever auto-placement puts it */
.aside   { grid-column: 3; grid-row: 2 / 4; }
```

`grid-column: 1 / -1` is the idiomatic "full width" placement. `span 2` asks for two tracks without fixing which ones.

## minmax() {#b5-minmax}

`minmax(min, max)` defines a track size as a *range*: the track will never be smaller than `min` and never larger than `max`. It is how you tell a grid "be flexible, but within limits", and it is the building block behind responsive grids that need no media queries.

### How it behaves

```css title="minmax.css"
.layout {
  display: grid;
  grid-template-columns: minmax(200px, 300px) 1fr;
}
```

The first column starts at 200px. When the container has spare room, the column grows, but it stops at 300px; the rest goes to the `1fr` column. When the container is narrow, the first column holds at 200px and the `1fr` column shrinks.

The rules worth memorising:

- `min` and `max` can be lengths, percentages, `auto`, `min-content` or `max-content`. `max` can also be an `fr` value. `min` **cannot** be an `fr` value — the declaration is invalid and ignored.
- If `max` is smaller than `min`, `max` is ignored and the track is treated as `min`.
- `minmax(100px, 1fr)` means "at least 100px; above that, take a share of free space".
- `minmax(auto, …)` as a minimum uses the items' automatic minimum size, which for most content is its min-content size.

### Why `minmax(0, 1fr)` matters

As the previous section warned, `1fr` really means `minmax(auto, 1fr)`. Here is what that does in practice. Suppose a three-column grid shows article previews, and one preview contains the URL `https://example.com/a-very-long-path-without-any-spaces-at-all`. The minimum content size of that cell is the full URL width, because the browser cannot break it. The `auto` minimum refuses to shrink the track below that width, so the column grows, the other two columns narrow, and on a phone the grid overflows sideways.

Changing the template to `repeat(3, minmax(0, 1fr))` sets the minimum to zero. Now all three columns are exactly equal, and the long URL overflows *its cell* instead of distorting the grid. You then handle the cell locally with `overflow-wrap: anywhere` or `overflow: hidden`. This is the grid equivalent of the flexbox `min-width: 0` fix described in [[b5-min-width-zero]].

### Clamping with min()

`minmax()` uses fixed bounds, so `minmax(300px, 1fr)` still demands 300px even inside a 280px container. Combining it with the CSS `min()` function fixes that:

```css title="cards.css"
.cards {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 300px), 1fr));
  gap: 1rem;
}
```

`min(100%, 300px)` resolves to whichever is smaller, so on a narrow container the minimum becomes the container width and nothing overflows. The `auto-fit` part is explained in [the auto-fit vs auto-fill section](#b5-auto-fit-fill).

## Grid template areas {#b5-template-areas}

`grid-template-areas` lets you name regions of a grid and draw the layout as text, so the CSS looks like the page it produces. Each string is one row; each word in a string is one cell; repeating a name across cells makes that area span them.

```css title="shell.css"
.shell {
  display: grid;
  grid-template-columns: 240px 1fr;
  grid-template-rows: auto 1fr auto;
  grid-template-areas:
    "header  header"
    "sidebar main"
    "footer  footer";
  min-height: 100vh;
}
.shell > header { grid-area: header; }
.shell > nav    { grid-area: sidebar; }
.shell > main   { grid-area: main; }
.shell > footer { grid-area: footer; }
```

Each child gets a name with `grid-area`, and the browser puts it wherever that name appears in the template. The header and footer span both columns because their names fill both cells of their rows.

### The rules of the template

The syntax is strict, and if any rule is broken the whole declaration is invalid and ignored:

- **Every row must have the same number of cells.** `"header header"` followed by `"main"` is invalid.
- **Every named area must be a rectangle.** An L-shape such as `"a a" "a b"` is invalid; areas cannot wrap around each other.
- **A `.` marks an empty cell.** Several dots in a row (`...`) still count as one cell; separate cells with spaces.

### Responsive layouts by redrawing the map

The real payoff is responsiveness. Because the structure lives in one property, a breakpoint can redraw it without touching HTML or any item's rules:

```css title="shell.css"
.shell {
  grid-template-columns: 1fr;
  grid-template-areas: "header" "main" "sidebar" "footer";
}
@media (min-width: 768px) {
  .shell {
    grid-template-columns: 240px 1fr;
    grid-template-areas:
      "header  header"
      "sidebar main"
      "footer  footer";
  }
}
```

On mobile the sidebar falls below the main content; on wider screens it moves left. The HTML order stays the same, and that matters: keep the source order logical (header, nav, main, footer, or whatever matches reading order), because keyboard focus and screen readers follow the DOM, not the visual grid. Moving things far from their DOM position with areas creates a confusing tab order.

### Named lines come for free

Naming an area `main` also creates implicit lines called `main-start` and `main-end` in both directions. So `grid-column: main-start / main-end` works, as does placing a new item with `grid-column: main`. You can also name lines yourself inside track lists: `grid-template-columns: [full-start] 1fr [content-start] 60ch [content-end] 1fr [full-end]` is a popular way to build an article layout where most content sits in the centre column and images can break out to `full`.

## auto-fit vs auto-fill {#b5-auto-fit-fill}

`auto-fill` and `auto-fit` are keywords you put in `repeat()` instead of a fixed count. They tell the browser "create as many tracks as will fit in the container". The two differ only in what happens to tracks that end up *empty*: `auto-fill` keeps them, and `auto-fit` collapses them so the filled tracks can grow into their space.

### The responsive card grid

```css title="gallery.css"
.gallery {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(200px, 1fr));
  gap: 16px;
}
```

The browser computes how many 200px-minimum tracks fit. In a 1000px container with 16px gaps, five tracks need 5 × 200 + 4 × 16 = 1064px, which is too much, so four fit (864px). The leftover is shared because the max is `1fr`, so each column becomes (1000 − 48) / 4 = 238px. Shrink the container to 600px and only two fit; widen it to 1400px and six fit. The column count adapts with no media queries.

The repetition count is always calculated from the *minimum* size of the track (here 200px), and the browser repeats as many times as possible without overflowing. If the container is narrower than even one track, one track is created.

### Where the difference shows

When there are enough items to fill every track, `auto-fill` and `auto-fit` produce identical layouts. The difference appears when there are fewer items than tracks that fit — say two cards in that 1000px container:

| | Tracks created | Two cards end up |
|---|---|---|
| `auto-fill` | 4 tracks of 238px; two stay empty | 238px each, aligned left, empty space on the right |
| `auto-fit` | 4 tracks, then the two empty ones collapse to 0 | 500px each (minus the gap), filling the row |

With `auto-fit`, collapsed tracks have zero size, and the gaps around them collapse too, so the `1fr` maximum of the remaining tracks absorbs all the space.

### Choosing between them

Use **`auto-fill`** when cards should keep a consistent size regardless of how many there are — a product grid where one search result should not become a giant card, or a layout where cards must line up with a full grid on another part of the page.

Use **`auto-fit`** when the items should always fill the row — a set of three feature boxes that should stretch across a wide hero, or a toolbar of action tiles.

> [!TIP] The production version
> `repeat(auto-fill, minmax(min(100%, 200px), 1fr))` is the robust form. The inner `min()` stops the 200px minimum from overflowing when the container itself is narrower than 200px, such as inside a narrow sidebar.

Note that `auto-fit` and `auto-fill` only create explicit tracks; whether an item is placed in them still follows normal auto-placement. One limitation: a `repeat()` with `auto-fill` or `auto-fit` needs a definite minimum size, so `repeat(auto-fit, 1fr)` and `repeat(auto-fit, minmax(auto, 1fr))` are invalid.

## Subgrid {#b5-subgrid}

**Subgrid** lets a grid item that is itself a grid reuse its parent's tracks instead of defining its own. You write `grid-template-columns: subgrid` or `grid-template-rows: subgrid` on the nested grid, and its children are placed on the parent's lines. Subgrid has been supported in Firefox since version 71, Safari since 16, and Chrome and Edge since 117 (September 2023), so it is usable in current browsers.

### The problem it solves

Picture a row of three product cards. Each card has an image, a title, a description and a price button. The titles have different lengths, so one card's title wraps to two lines and the others take one. With each card laid out independently (flexbox or its own grid), the descriptions and buttons start at different heights in each card, and the row looks ragged. The cards cannot align with each other because each one's internal rows know nothing about its neighbours.

Subgrid makes the parent own those rows:

```css title="cards.css"
.cards {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 24px;
}
.card {
  display: grid;
  grid-row: span 4;              /* each card covers four parent rows */
  grid-template-rows: subgrid;   /* ...and uses them for its children */
  gap: 8px;                      /* override the inherited row gap */
}
```

```html title="cards.html"
<div class="cards">
  <article class="card">
    <img src="lamp.jpg" alt="Desk lamp">
    <h3>Desk lamp with adjustable arm and warm LED</h3>
    <p>Three brightness levels.</p>
    <button>Add to cart</button>
  </article>
  <!-- two more cards with the same structure -->
</div>
```

Each card spans four row tracks of `.cards`, and the four children of each card sit in those shared rows. The title row is now as tall as the tallest title across all cards in that row, so every description and every button lines up.

### Details that matter

- A subgridded dimension **uses the parent's track sizes and line names**; the item contributes its content back to the parent's sizing, so a long title in one card grows the shared row.
- The subgrid **inherits the parent's `gap`** in that dimension, but you can override it, as the example does.
- Subgrid can apply to one axis only. `grid-template-columns: subgrid` with an ordinary `grid-template-rows` list is valid.
- A subgridded dimension has **no implicit tracks**. If a card had five children but spanned four rows, the extra child would be placed into the last track rather than creating a new one. Span enough tracks for the content.
- The item must span the tracks it wants to use: forgetting `grid-row: span 4` leaves it one track tall.

Before subgrid, the workarounds were fixed heights (which break with real content), JavaScript that measured and equalised heights, or `display: contents` on the card — which flattens its children into the parent grid but removes the card's own box, so you lose its border, background and, in some older browsers, its accessibility semantics.

## How grid sizing works internally

When the browser lays out a grid container, it does so in a defined order (the CSS Grid Layout Module Level 2 specification describes it as the grid sizing algorithm):

1. **Place items.** Explicitly placed items go first, then auto-placed items fill remaining cells using `grid-auto-flow`. Any needed implicit tracks are created here.
2. **Size columns.** Each column track starts at its base size (from its minimum), then grows to fit content contributions of the items spanning it, up to its maximum. Items spanning several tracks are considered after single-track items.
3. **Distribute free space** to `fr` tracks, then stretch `auto` tracks if space remains and `justify-content` is `normal` or `stretch`.
4. **Size rows** the same way, now that column widths are known (text wraps differently at different widths, so row heights depend on columns).
5. **Align** items within their areas with `justify-items`/`align-items` (default `stretch`), and align the whole grid within the container with `justify-content`/`align-content`.

Two consequences explain many surprises. Because rows are sized after columns, changing a column width can change every row's height. And because `auto` minimums look at content, content can grow tracks — which is what `minmax(0, 1fr)` turns off. In the rendering pipeline, all of this happens in the layout step; see [[b3-layout-flex-grid]] for how layout fits with style and paint.

## In real systems

Grid usually appears in three places in a production front end. The **application shell** — header, navigation, content, footer — is a template-areas grid, redrawn at one or two breakpoints. **Collections** of cards, images or search results use `repeat(auto-fill, minmax(min(100%, Npx), 1fr))`, often with the minimum taken from a design token. **Content layouts** for articles use named lines to keep text at a readable measure while letting media break out to full width.

Inside components, flexbox still dominates: a button with an icon and a label, a toolbar, a row of tags. The usual rule of thumb is that Grid handles layouts where you think in rows *and* columns, and flexbox handles one-dimensional runs of content; [[b5-flex-vs-grid]] covers the decision in depth. Component-level responsiveness increasingly uses [[b5-container-queries]] together with grid, so a card grid responds to its container's width rather than the viewport's.

Browser developer tools in Chrome, Firefox and Safari include a grid overlay that draws line numbers, track sizes and area names on the page, which is the fastest way to debug placement.

## Trade-offs and alternatives

| Need | Better tool |
|---|---|
| Rows and columns aligned together | Grid |
| A single row or column of items that size to content | Flexbox |
| Items that wrap but each line sizes independently (tags, chips) | Flexbox with `flex-wrap` |
| Overlapping layers in one area | Grid: place several items in the same area |
| Masonry (items of varying height packed tightly) | Not yet standard in all browsers; use columns or JavaScript |

Grid's strengths are that the layout is declared in one place, it stays aligned in both directions, and responsive behaviour often needs no media queries. Its costs are a larger vocabulary, and a structure that sits on the container: if each item's size should be driven purely by its own content along one line, flexbox expresses that more directly. Using Grid for a row of three buttons works, but it adds track definitions that flexbox's `gap` and `justify-content` give you for free.

## Common mistakes

**Percentage columns plus gap.** `repeat(3, 33.33%)` with `gap: 20px` overflows by 40px. Use `fr`, which is computed after gaps are subtracted.

**Assuming `1fr` columns are always equal.** A long word, a table or an image with intrinsic width enlarges its column because `1fr` has an `auto` minimum. Use `minmax(0, 1fr)`.

**Fixed minimums that overflow on phones.** `minmax(300px, 1fr)` overflows a 320px screen with padding. Wrap the minimum: `minmax(min(100%, 300px), 1fr)`.

**Invalid template areas.** Rows with different cell counts, or non-rectangular areas, make the browser discard the entire `grid-template-areas` declaration; nothing is placed by name, and items fall back to auto-placement. Check the DevTools Styles panel, which marks invalid declarations.

**Forgetting implicit rows.** Items beyond the explicit grid go into `auto`-sized implicit rows. Set `grid-auto-rows` if you need consistent heights.

**Reordering content visually.** Areas, line placement and `dense` packing can move items far from their DOM position. Focus order follows the DOM, so keyboard users jump around the screen. Keep visual order and source order close.

## Interview perspective

**"When do you use Grid instead of Flexbox?"** A strong answer is about dimensions and ownership: Grid when you need alignment in rows and columns together and the container should define the structure; flexbox when items flow along one axis and their own content should determine size. Mention that they combine well — a grid page shell whose cells contain flex toolbars.

**"How do you make responsive columns without media queries?"** `repeat(auto-fill, minmax(min(100%, 250px), 1fr))`. Explain how the count is derived from the minimum, why the `1fr` maximum fills leftover space, and the auto-fit/auto-fill difference when there are few items.

**"What is the difference between `fr` and `%`?"** Percentages are relative to the container and ignore gaps, so they can overflow; `fr` divides free space after gaps and fixed tracks. Follow-up: why `1fr` columns become unequal, and `minmax(0, 1fr)`.

**"What problem does subgrid solve?"** Aligning content inside sibling components (card titles, form labels) to shared tracks. Strong candidates mention the older workarounds and their costs, and the current browser support.

## Practice

1. Build a page shell with header, sidebar, main and footer using `grid-template-areas`. At narrow widths, stack them in one column with the sidebar after main.
2. Create a gallery of 7 cards with `auto-fill`. Then reduce it to 2 cards, switch to `auto-fit`, and describe the difference you see.
3. Put a 60-character URL with no spaces into one column of `repeat(3, 1fr)` and observe the distortion. Fix it with `minmax(0, 1fr)` and `overflow-wrap: anywhere`.
4. Make three cards whose titles have different lengths, and use `subgrid` so their buttons line up.
5. Calculate by hand the column widths of `100px 1fr 3fr` with `gap: 10px` in an 820px container, then confirm with the DevTools grid overlay.

```quiz
Q: A 1000px container has `grid-template-columns: 200px 1fr 1fr` and `gap: 20px`. How wide is each `1fr` column, assuming short content?
- [ ] 400px
- [x] 380px
- [ ] 333.33px
- [ ] 393.33px
> Free space is 1000 − 200 (fixed track) − 40 (two gaps) = 760px, split into 2 fr, so 380px each. 400px forgets the gaps; 333.33px treats the fixed column as a fraction too.
```

```quiz
Q: A card grid uses `repeat(auto-fit, minmax(200px, 1fr))` in a wide container but currently contains only two cards. What happens?
- [ ] The two cards stay 200px wide and the rest of the row is empty
- [x] The empty tracks collapse and the two cards stretch to fill the row
- [ ] The browser creates exactly two tracks of 200px and centres them
- [ ] The declaration is invalid because there are fewer items than tracks
> `auto-fit` creates as many tracks as fit, then collapses the empty ones to zero, so the `1fr` maximum of the two filled tracks absorbs the space. Keeping cards at their tracked width with empty space beside them is `auto-fill` behaviour.
```

```quiz
Q: Why can `repeat(3, 1fr)` produce unequal columns?
- [ ] `fr` is rounded to whole pixels
- [ ] Gaps are applied only to the first column
- [x] `1fr` means `minmax(auto, 1fr)`, so a column will not shrink below its content's minimum size
- [ ] Grid always sizes columns to `max-content`
> The `auto` minimum lets unbreakable content, such as a long URL, force a column wider; the others share less space. `minmax(0, 1fr)` removes that minimum so the columns stay equal.
```

```quiz
Q: Which `grid-template-areas` value is valid?
- [ ] `"a a" "a b" "c c"` with `a` forming an L-shape
- [ ] `"head head" "main"`
- [x] `"head head" "nav main" ". foot"`
- [ ] `"head" "nav main"`
> Every row needs the same number of cells and every named area must be a rectangle. The valid option has two cells per row and uses `.` for an empty cell; the others have mismatched row lengths or a non-rectangular area.
```

## Quick revision {#quick-revision}

- Grid = two-dimensional layout; the container defines tracks, items are placed into areas.
- Track = row or column between two lines; lines numbered from 1, negative from the end of the explicit grid.
- `fr` shares free space left after gaps and non-flexible tracks; `%` ignores gaps and can overflow.
- `1fr` = `minmax(auto, 1fr)`; use `minmax(0, 1fr)` for truly equal columns.
- Implicit tracks are sized by `grid-auto-rows`/`grid-auto-columns`; `grid-auto-flow: dense` fills holes but reorders visually.
- `minmax(min, max)`: `min` cannot be `fr`; if `max < min`, `max` is ignored.
- `grid-template-areas`: equal cells per row, rectangular areas, `.` for empty; creates `name-start`/`name-end` lines.
- `auto-fill` keeps empty tracks; `auto-fit` collapses them so filled tracks stretch.
- Robust card grid: `repeat(auto-fill, minmax(min(100%, 250px), 1fr))`.
- `subgrid` reuses the parent's tracks so nested content aligns across siblings; supported in all major browsers since 2023; no implicit tracks in the subgridded axis.
- Visual order from placement does not change DOM, focus or screen-reader order.

## Key takeaways {#key-takeaways}

- Use Grid when the layout has rows and columns that must align; use flexbox for one-dimensional runs of items.
- The `fr` unit divides space after gaps and fixed tracks, which makes it the right default for flexible columns.
- `minmax()` gives tracks a size range; `minmax(0, 1fr)` stops content from distorting equal columns, and `min(100%, N)` prevents overflow on small screens.
- `grid-template-areas` makes page structure readable and lets breakpoints redraw the layout without touching HTML.
- `auto-fill` and `auto-fit` create responsive column counts; they differ only when there are fewer items than tracks.
- `subgrid` aligns the inside of sibling components to shared tracks, replacing fixed heights and JavaScript measuring.
