---
summary: Layout (also called reflow) is the rendering stage where the browser turns CSS rules into exact positions and sizes for every box on the page. You will learn how the box model, normal flow, positioning, flexbox and grid feed that calculation, what makes layout expensive, and how to keep it cheap.
difficulty: intermediate
minutes: 50
objectives:
  - Explain what the layout stage takes as input, what it produces, and where it sits in the rendering pipeline
  - Trace how width constraints flow down the tree and content heights flow back up
  - Compare how block, inline, positioned, flex and grid boxes are sized and placed
  - Predict how far a single style change spreads through layout and choose cheaper alternatives
  - Debug layout cost using DevTools and reduce it with containment and batching
---

## Introduction

CSS is a language of intentions. You write `width: 50%`, `display: flex`, `margin: auto` or `grid-template-columns: 1fr 2fr`, and none of those is a number of pixels. Before the browser can draw anything, and before it can even tell which element you clicked, it has to answer a concrete question for every visible box: **where exactly is it, and how big is it?**

The stage that answers that question is **layout**. Gecko (Firefox) historically calls it **reflow**; Chromium and WebKit call it layout; the two words mean the same work. Layout takes the **render tree** (the visible elements with their computed styles, built from the DOM and CSSOM) and produces a tree of boxes, each with an x, a y, a width and a height. Everything later in the pipeline depends on that geometry: paint needs it to know where to draw text, the compositor needs it to size layers, and hit testing needs it to map a mouse click to an element.

Layout matters to an engineer for two reasons. First, it explains how CSS behaves: why a percentage height sometimes does nothing, why one long word widens a flex item, why an absolutely positioned element no longer pushes its siblings. Second, it is one of the most expensive things a page does after load. A change to one element's width can force the browser to recompute the geometry of its siblings, its parent and everything that depends on them, and JavaScript that reads geometry at the wrong moment can force that work many times per frame. That second problem is covered in [[b3-reflow-repaint]] and [[b3-layout-thrashing]]; this lesson gives you the model they rely on.

## Before you start

- **The render tree** — which nodes take part in rendering and how computed style attaches to them. See [[b3-render-tree]] and [[b3-cssom]].
- **The pipeline order** — style, layout, paint, composite. See [[b3-critical-rendering-path]] and [[b3-style-layout-paint-order]].
- **Basic CSS** — selectors, `display`, `width`, `margin`. The CSS track covers the authoring side in [[b5-box-model]], [[b5-positioning]], [[b5-flexbox]] and [[b5-grid]]; this lesson focuses on what the engine does with those rules.

## The intuition

Think of laying out a newspaper page. The editor fixes the page width first. Each column gets a share of that width. Inside a column, articles are stacked top to bottom, and an article's height is not decided by the editor at all: it is however tall its text turns out to be once the text is wrapped to the column's width. Only after every article is measured does the editor know how tall the column is.

Browser layout works the same way, and the rule is worth memorising: **widths flow down, heights flow up**. A parent tells each child how much horizontal space it has (the **available width**, or the parent's content box). The child lays out its own children within that width, wraps its text, adds up the results, and reports its height back. The parent then places the next child below it.

The analogy stops working in two places. Flexbox and grid can let children influence their parent's width (a "shrink-to-fit" or content-sized track asks children how wide they would like to be before deciding), and some layouts need more than one pass. Those cases are why flex and grid layouts can cost more, as you will see below.

## What layout takes in and gives out

The input to layout is the render tree with **computed styles**: every `em` already resolved to pixels where possible, every `inherit` resolved, but percentages and `auto` still left open because they depend on geometry that does not exist yet. The output is a **layout tree** (Chromium's LayoutNG produces immutable "fragments"; older descriptions say "box tree"), where each box knows its position relative to its containing block and its size.

```mermaid title="Where layout sits in the rendering pipeline"
flowchart LR
  A["DOM + CSSOM"] --> B["Style: computed values"]
  B --> C["Layout: x, y, width, height"]
  C --> D["Paint: draw commands"]
  D --> E["Composite: layers to screen"]
  C --> H["Hit testing and geometry APIs"]
```

Two consequences follow. Elements with `display: none` have no box at all, so they cost nothing in layout and report zero sizes; elements with `visibility: hidden` still have a box and still take space (see [[b3-display-none-visibility]]). And every geometry API in JavaScript, such as `offsetWidth`, `clientHeight` and `getBoundingClientRect()`, reads from the layout tree, which is why calling them can force layout to run immediately when it is out of date.

Layout is also **incremental**. The engine does not recompute the whole page after each change. When a style changes, it marks the affected box as needing layout and marks its ancestors as having a dirty descendant. The next layout pass walks only the dirty paths. How far the dirt spreads depends on the layout mode, which is the subject of the next three sections.

## Box Model in Layout {#b3-layout-box-model}

The **box model** is the rule for how one element's size is built from four nested rectangles: the **content box** (where text and children go), surrounded by **padding**, then **border**, then **margin**. Layout's first job for every element is to turn CSS values for those four layers into pixel numbers.

Consider a `div` inside a container whose content box is 600 pixels wide:

```css title="card.css"
.card {
  width: 50%;
  padding: 16px;
  border: 2px solid #ccc;
  margin: 0 auto;
}
```

With the default `box-sizing: content-box`, `width` describes only the content box. Layout resolves `50%` against the containing block's width, giving 300 pixels of content. Then it adds padding and border on each side: 300 + 2 × 16 + 2 × 2 = 336 pixels from outer border edge to outer border edge. The remaining 264 pixels of the 600-pixel line are split by `margin: 0 auto`, 132 on each side, which is how auto margins centre a block.

Change one line to `box-sizing: border-box` and `width: 50%` now describes the border box. The border box is 300 pixels; the content box shrinks to 300 − 32 − 4 = 264 pixels. That is why most stylesheets set `border-box` globally: a declared width then matches what you see, and adding padding does not make a component overflow its column.

Height works the other way round, following "heights flow up". A block with `height: auto` is as tall as its content after its children are laid out. A percentage height, such as `height: 50%`, only resolves if the containing block's height is **definite**, meaning known without laying out the children. If the parent itself has `height: auto`, the percentage behaves like `auto`. This is the source of the common "my `height: 100%` does nothing" complaint: the percentage has nothing definite to be a percentage of.

Two more box-model details affect layout results:

- **Margin collapsing.** In normal block flow, the vertical margins of adjacent blocks combine into a single margin equal to the larger one, not the sum. Two paragraphs with `margin: 20px 0` sit 20 pixels apart, not 40. A parent's top margin can also collapse with its first child's top margin. Collapsing does not happen inside flex or grid containers, or when padding, a border, or a new block formatting context separates the margins.
- **Intrinsic sizes.** Some boxes have a natural size: an image has its pixel dimensions, a text run has a **min-content** width (its longest unbreakable word) and a **max-content** width (the whole text on one line). Layout asks for these when a width is not given by the parent, for example for floats, inline-blocks, `width: fit-content`, and flex or grid items.

The box model matters for performance because any property that changes one of those four rectangles changes geometry. `padding`, `border-width`, `margin`, `width`, `height`, `box-sizing`, and font properties that change content size all invalidate layout. A `border-color` change does not: it changes pixels but not size, so it skips layout and only needs paint. Knowing which properties touch the box is the basis of [[b3-reflow-triggers]].

## Normal Flow & Positioning Impact {#b3-layout-flow}

**Normal flow** is the default way boxes are placed when you have not asked for anything else. It has two directions. **Block-level** boxes (`div`, `p`, `section`, anything with `display: block`) stack vertically, each starting below the previous one and, by default, stretching to the full width of the container. **Inline-level** content (text, `span`, `a`, `img`, `inline-block`) runs horizontally inside **line boxes**; when a line is full, the content wraps onto a new line box below.

The engine handles these through **formatting contexts**. A **block formatting context (BFC)** is a region where blocks stack and margins collapse as described above. An **inline formatting context** is a region where line boxes are built. New BFCs are created by the root element, floats, absolutely positioned elements, `display: flow-root`, `overflow` other than `visible`, and flex or grid items, among others. A new BFC is a boundary: margins do not collapse across it, and floats outside it do not intrude into it.

Line layout is where text cost lives. To build line boxes the engine shapes the text (turning characters into positioned glyphs from the font), finds legal break points, and fills lines up to the available width. Change the container's width by one pixel and a word may move to the next line, which changes the paragraph's height, which moves every block below it. That chain is the clearest illustration of why layout invalidation spreads.

**Positioning** changes which boxes participate in flow:

| `position` | In normal flow? | Offsets relative to | Layout impact of changing it |
|---|---|---|---|
| `static` (default) | Yes | — | Size changes shift following siblings |
| `relative` | Yes, space kept at original spot | Its own normal position | `top`/`left` move it visually without moving siblings, but still require layout |
| `absolute` | No | Nearest positioned ancestor (its containing block) | Siblings are unaffected; the element is laid out in its own pass |
| `fixed` | No | The viewport (unless an ancestor has a `transform`, `filter` or similar) | Same as absolute, re-placed when the viewport changes |
| `sticky` | Yes | Behaves as relative until a scroll threshold, then as stuck | Scroll position updates its offset, typically handled by the compositor |

The performance lesson in this table is that **taking an element out of flow limits how far its changes spread**. If a tooltip is `position: absolute`, growing it does not push any paragraph down; only the tooltip's own subtree needs layout. If the same tooltip were a static block, every following sibling would have to be re-placed.

Floats sit in between: a float is taken out of block flow, but line boxes in the same formatting context shorten to wrap around it, so changing a float's size can rewrap text next to it.

Notice that moving an element with `top`/`left` still runs layout, even for an absolutely positioned element, because those are geometry properties. Moving it with `transform: translate(...)` does not, because transforms are applied after layout, at the compositing stage. That difference drives the advice in [[b3-transform-opacity-compositing]].

## Flexbox & Grid Layout {#b3-layout-flex-grid}

**Flexbox** and **grid** are layout modes where the container actively distributes space among its children instead of stacking them. Flexbox works along one axis at a time (a row or a column); grid works in two dimensions with rows and columns that items are placed into. Both are more powerful than normal flow, and both need more work from the layout engine.

A flex container sizes its items roughly in this order:

1. Determine each item's **flex base size** from `flex-basis` (or `width` when `flex-basis` is `auto`, or the item's max-content width when that is also `auto`). This step may require laying out the item's content to measure it.
2. Add the base sizes and compare with the container's main size. If there is free space, distribute it in proportion to `flex-grow`; if the items overflow, remove space in proportion to `flex-shrink` × base size, without going below each item's minimum size (by default `min-width: auto`, which for flex items means roughly their min-content width).
3. Lay out each item at its final main size. Now its cross size (height, in a row) is known.
4. Align items along the cross axis (`align-items`), which with the default `stretch` may lay items out a second time at the line's height.

Step 1 and step 4 explain why flex layout can lay out a child more than once. Chromium's LayoutNG caches measurements so the second pass is often cheap, but deep nesting of flex containers with content-sized items can still multiply work.

The algorithm also explains several behaviours that surprise people:

```css title="toolbar.css"
.toolbar { display: flex; gap: 8px; }
.toolbar .title { flex: 1; }          /* takes all free space */
.toolbar .title { min-width: 0; }     /* lets long text shrink and ellipsize */
```

Without `min-width: 0`, a long unbroken title refuses to shrink below its min-content width and pushes the buttons off the edge. The minimum size rule in step 2 is the reason.

Grid sizing has its own track-sizing algorithm. Fixed tracks (`200px`) are cheap. Content-sized tracks (`auto`, `min-content`, `max-content`, `fit-content()`) require measuring every item in the track. `fr` tracks share whatever space remains after the others. A grid of 100 rows with `auto`-sized columns asks every cell in each column for its size before any cell can be placed.

For invalidation, the key fact about both modes is that **siblings are coupled**. In normal flow, growing one block moves its later siblings but does not resize them. In a flex row, growing one item can shrink every other item, which rewraps their text, which may change the row's height. In a grid with content-sized tracks, one cell's content change can resize a whole column. So a flex or grid container is often a unit of relayout: change one child and expect the engine to revisit all of them.

That does not mean you should avoid flexbox or grid; on today's engines they are fast enough for nearly all interfaces, and replacing them with hand-written absolute positioning usually costs more in JavaScript than it saves. It does mean two practical things: prefer fixed or `fr` tracks over content-sized ones for large repeated structures such as data tables, and do not animate a property that changes a flex item's size (for example `flex-basis` or `width`) when a `transform: scale()` would give the visual effect without relayout.

## How layout runs: dirty bits and forced layout

The engine keeps layout lazy. Writing `el.style.width = '300px'` does not lay anything out. It records the new style and sets a "needs style recalc" flag. The browser normally performs style and layout once per frame, just before painting, inside the rendering step of the event loop (see [[b3-browser-event-loop]]). Ten style writes in a row therefore cost one layout, not ten.

The exception is a **forced synchronous layout**. If JavaScript asks for geometry while layout is dirty, the browser cannot answer from stale data, so it runs style and layout right then, in the middle of your script:

```js title="forced-layout.js"
// Runs in a browser page; Node has no DOM.
const box = document.createElement('div');
document.body.append(box);

box.style.width = '300px';       // marks layout dirty, does no layout yet
const w = box.offsetWidth;       // forces style + layout now to answer
console.log(w);
```

```output
300
```

(The output assumes the page's default styles add no padding or border to the `div`.) One forced layout is harmless; it is the work the browser would have done anyway, moved earlier. The trouble starts when writes and reads alternate in a loop, which forces a layout on every iteration. That pattern is [[b3-layout-thrashing]].

Which properties and APIs force layout is listed in [[b3-reflow-triggers]]. The common ones are `offsetTop/Left/Width/Height`, `clientTop/Left/Width/Height`, `scrollTop/Left/Width/Height`, `getBoundingClientRect()`, `getClientRects()`, `getComputedStyle()` for geometry-dependent values, `innerText`, `focus()`, and `scrollIntoView()`.

## In real systems

Production teams manage layout cost in a few repeatable ways. Long lists and tables are **virtualised** so only the visible rows exist in the DOM, which bounds layout work no matter how much data there is (see [[b4-virtualization]]). Independent widgets such as cards, comments and ads are given `contain: layout` or `contain: content`, which tells the engine that nothing inside can affect geometry outside, so a change inside stops at the widget's boundary (see [[b3-contain-property]]). Offscreen sections use `content-visibility: auto` to skip their layout entirely until they approach the viewport (see [[b3-content-visibility]]). Components that must react to size use `ResizeObserver`, which reports sizes after layout has run instead of polling `offsetWidth` (see [[b3-resize-observer]]).

To see layout in DevTools, record a trace in the Performance panel. Purple "Layout" blocks show how long each layout took and how many nodes it touched; a layout with a red triangle and a "Forced reflow" warning points at the line of JavaScript that forced it.

## Trade-offs and alternatives

Layout modes are not interchangeable on cost. Normal flow with fixed widths is the cheapest. Absolute positioning isolates changes but makes responsive design and text resizing harder. Flex and grid give the best authoring experience and are fast in modern engines, but couple siblings, so a change touches the whole container. Tables with `table-layout: auto` must see every cell before deciding column widths; `table-layout: fixed` uses the first row and declared widths only, which is far cheaper for large tables.

The alternative to running layout at all is to do visual changes after it: `transform` and `opacity` are applied at compositing time, so moving, scaling or fading an element with them avoids layout entirely. Use geometry properties when the change should really affect surrounding content (an accordion opening should push content down) and transforms when it is purely visual (a slide-in animation).

## Common mistakes

> [!MISTAKE] Animating `top`, `left`, `width` or `height`
> Each frame changes geometry and runs layout, often for the parent and siblings too. Animate `transform: translate()` or `scale()` instead, which skips layout.

- **Expecting `height: 100%` to fill a parent whose height is `auto`.** The percentage has no definite base and acts as `auto`. Give the parent a definite height, or use flex or grid, where stretched items fill the container.
- **Forgetting `min-width: 0` on flex items with long text.** The automatic minimum size stops the item shrinking below its content, causing overflow.
- **Reading geometry inside a loop that also writes styles.** This forces layout per iteration. Read everything first, then write.
- **Assuming an off-screen element costs nothing.** Elements below the fold are still laid out unless they use `content-visibility: auto` or are not rendered.

## Interview perspective

A typical question is "what happens between changing an element's width in JavaScript and seeing it on screen?" A strong answer names the stages: the style write marks style dirty; at the next rendering opportunity the browser recalculates style, runs layout on the dirty part of the tree (likely the element, its siblings and ancestors), repaints the affected area and composites. Add that reading `offsetWidth` in between would force style and layout immediately.

A common follow-up is "why is `transform` cheaper than `left` for animation?" Answer with the pipeline: `left` is a layout input, `transform` is applied after layout and paint, so the compositor can apply it without re-running either. Interviewers also like "what is a block formatting context and why would you create one?", where good answers mention containing floats, stopping margin collapse, and isolating layout.

```quiz
Q: A parent `div` has `height: auto`. Its child has `height: 50%`. What height does the child get?
- [ ] Half of the viewport height
- [ ] Half of the parent's final height
- [x] It behaves as `height: auto`, sized by its own content
- [ ] Zero
> A percentage height needs a definite containing-block height. The parent's height depends on its
> children, so it is not definite when the child is sized; the percentage falls back to `auto`.
> It is not resolved against the viewport, which would require `vh` units.
```

```quiz
Q: Which change can affect the size of sibling elements, not only the element itself?
- [ ] Changing `border-color` on a static block
- [x] Changing `width` on one item in a flex row where items have `flex: 1`
- [ ] Changing `transform: translateX()` on an absolutely positioned element
- [ ] Changing `opacity` on a list item
> Flex items share the container's free space, so one item's base size changes how much the
> others grow or shrink. `border-color` and `opacity` do not change geometry at all, and transforms
> are applied after layout.
```

## Practice

1. Compute the border-box width of `width: 40%; padding: 10px; border: 1px solid` inside a 500-pixel container, once with `content-box` and once with `border-box`.
2. Build a flex toolbar with a long title and two buttons. Remove and restore `min-width: 0` on the title and explain the difference using the flex algorithm.
3. In a test page, record a Performance trace while toggling a class that changes `padding` on one card in a grid of 50 cards. Then add `contain: layout` to the cards and compare the number of nodes in the Layout event.

## Quick revision {#quick-revision}

- Layout (reflow) turns computed styles into x, y, width and height for every rendered box; paint, compositing and hit testing depend on it.
- Widths flow down from containing blocks; heights flow up from content.
- Box model: content, padding, border, margin; `box-sizing: border-box` makes `width` include padding and border.
- Percentage heights need a definite parent height; vertical margins collapse in block flow only.
- Normal flow: blocks stack, inline content fills line boxes; formatting contexts isolate margins and floats.
- Absolute and fixed elements leave flow, so their changes do not move siblings; `top`/`left` still run layout, `transform` does not.
- Flex distributes free space by grow/shrink factors and may measure items twice; grid sizes tracks, and content-sized tracks measure every item.
- Layout is lazy and incremental (dirty bits); reading geometry while dirty forces synchronous layout.
- Tools: virtualisation, `contain`, `content-visibility`, `ResizeObserver`, fixed table layout, transforms for visual motion.

## Key takeaways {#key-takeaways}

- Layout is the step that turns CSS intent into concrete geometry, and every geometry read in JavaScript depends on it.
- The cost of a change depends on how far invalidation spreads: out-of-flow elements and contained subtrees spread little, flex and grid siblings spread more.
- The box model explains sizes; normal flow and positioning explain placement; flex and grid explain distribution of space.
- Layout normally runs once per frame; your code decides whether it is forced to run more often.
- Use transforms for visual movement and keep geometry changes for changes that should really move other content.
