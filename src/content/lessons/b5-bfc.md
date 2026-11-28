---
summary: A block formatting context is an isolated region in which block boxes are laid out, floats are kept, and margins collapse. You will learn what creates one, the three behaviours it changes, and how to use `display: flow-root` to contain floats and stop margins leaking out of a component.
difficulty: intermediate
minutes: 30
objectives:
  - Explain what a block formatting context is and what normal block layout does inside one
  - List the common ways to create a new block formatting context, including display flow-root
  - Predict the three effects of a new context on floats, float overlap and margin collapse
  - Contain floats with flow-root, a clearfix or overflow and compare their side effects
---

## Introduction

Some CSS fixes look like magic spells. A parent with only floated children has zero height, so you add `overflow: hidden` and it suddenly wraps them. A heading's margin escapes its section, and the same `overflow: hidden` pulls it back in. A paragraph's text wraps around a floated image, but a box with `overflow: auto` placed next to the image sits neatly beside it instead of sliding underneath. These are the same fix with the same cause: each time, you created a new **block formatting context (BFC)**.

A formatting context is a region of the page in which a particular set of layout rules applies. A block formatting context is the one for ordinary block layout: boxes stacked vertically one after another, each as wide as its container, with floats taken out of the flow and text wrapping around them. The whole document is one BFC to begin with. Certain elements start a *new*, nested one, and the boundary of that nested context isolates what happens inside from what happens outside.

Knowing about BFCs turns those spells into a predictable tool, and it lets you pick a fix without unwanted side effects. Modern layouts use flexbox and grid more than floats, but the BFC still governs every piece of normal flow content: articles, forms, and the inside of most components.

## Before you start

- **The box model and margin collapse** — the four layers and the rules for merging vertical margins. See [[b5-box-model]] and [[b5-margin-collapse]].
- **The display property** — block versus inline boxes. See [[b5-display]].
- **Floats** — `float: left` moves a box to the side of its container and lets following text wrap around it. This lesson recaps what matters.

## The intuition

Think of a BFC as a sealed room. Inside, furniture (block boxes) is arranged by the usual rules: stacked from the top, each piece pushed against the left wall. Some objects (floats) are pushed against a wall and other things flow around them. The important thing is the walls. Nothing inside the room can poke out through them: floats stay inside, and a child's margin cannot merge with something on the other side. And the room as a whole is solid: a float in the hallway outside can sit beside the room, but cannot reach into it.

Where the analogy stops: the room's walls are invisible and do not take up space. A new BFC does not add padding or borders. It only changes how layout treats the boundary.

## What happens inside a BFC

Inside a block formatting context:

1. Block-level boxes are laid out one after another vertically, starting at the top of the container.
2. Each box's left outer edge touches the container's left edge (in left-to-right writing), even when floats are present; line boxes inside it shorten to avoid floats.
3. Vertical margins between adjacent block boxes in the same BFC collapse.
4. Floats are positioned within the context and affect the line boxes of content in the same context.

The key word is *same*. Margin collapse and float interaction only happen between things in the same BFC, which is why starting a new one changes them.

## What creates a new BFC

You will not need the whole list day to day, but you should recognise the common triggers:

| Trigger | Typical use | Side effect |
|---|---|---|
| The root element (`<html>`) | Always | — |
| `display: flow-root` | Purpose-built: create a BFC and nothing else | None |
| `overflow` other than `visible` or `clip` | Older clearfix technique | Clipping, scroll container, breaks sticky descendants |
| `float` other than `none` | Floated boxes are their own BFC | Box is floated |
| `position: absolute` or `fixed` | Overlays | Out of flow |
| `display: inline-block` | Inline boxes with dimensions | Inline-level, baseline alignment |
| `display: table-cell`, `table-caption` | Tables | Table layout |
| Flex items and grid items | Every block child of a flex/grid container | — |
| `contain: layout`, `content` or `paint` | Performance isolation | Containment restrictions |
| Multi-column containers, `column-span: all` | Columns | — |

`display: flow-root` was added specifically so that developers would stop abusing `overflow` for this. It means "generate a block box whose inside is a new flow root" and is supported in all current browsers (Chrome 58, Firefox 53, Safari 13 and later). The two-value form is `display: block flow-root`.

Note that a flex or grid *container* establishes a flex or grid formatting context, not a BFC; its block-level children, on the other hand, each establish a new BFC for their own contents.

## The three effects

### 1. A BFC contains its floats

A float is taken out of normal flow. When a parent computes its `height: auto`, it normally looks only at in-flow children, so floats are ignored. But a BFC root's automatic height is extended to include the bottom of any floats inside it. This is how you contain floats, covered in detail below.

### 2. A BFC does not overlap floats

A normal block box next to a float is laid out as if the float were not there: the box's background extends underneath the float, and only its text wraps around. A box that establishes a new BFC is not allowed to overlap floats in the outer context. It shrinks to fit the space beside the float instead.

```html title="index.html"
<img class="avatar" src="avatar.png" alt="" width="64" height="64">
<div class="bio">
  Long biography text that would otherwise wrap underneath the avatar
  once it is taller than the image...
</div>
```

```css title="styles.css"
.avatar { float: left; margin-right: 12px; }
.bio    { display: flow-root; background: #f4f4f4; }
```

Without `flow-root`, the grey background of `.bio` runs under the avatar and, once the text is taller than the image, the text wraps back under it to the left edge. With `flow-root`, `.bio` becomes a rectangle beside the avatar and its text keeps a straight left edge. This is the "media object" layout, which today is more often written with flexbox, but the behaviour still matters when you meet floats in rich text.

### 3. Margins do not collapse across the boundary

Margins of boxes in different BFCs never collapse. So a parent that is a BFC root does not let its first child's top margin escape:

```css title="styles.css"
.section { display: flow-root; background: navy; }
.section h2 { margin-top: 32px; }
```

The 32px now sits *inside* the navy section, above the heading, instead of above the section. Two siblings that each establish their own BFC still collapse their margins with each other, because they are siblings in the outer context; the boundary only separates a box's insides from its outside.

```mermaid title="What a new BFC isolates"
flowchart TB
  A["Outer BFC"] --> B["Box with display: flow-root"]
  B --> C["Floats inside: height grows to include them"]
  B --> D["Child margins: stay inside, no collapse with parent"]
  A --> E["Float outside: box sits beside it, no overlap"]
```

## Containing Floats {#b5-containing-floats}

**Containing floats** means making a parent element grow tall enough to wrap its floated children. It is needed because floats are removed from normal flow: a parent whose children are all floated has nothing in flow to measure, so its height collapses to zero. Its background and border shrink to a thin line, and the content after it moves up next to the floats.

```html title="index.html"
<div class="gallery">
  <img class="thumb" src="1.jpg" alt="Harbour" width="120" height="90">
  <img class="thumb" src="2.jpg" alt="Lighthouse" width="120" height="90">
</div>
<p>Caption text that should start below the gallery.</p>
```

```css title="styles.css"
.gallery { border: 2px solid #333; }
.thumb   { float: left; margin: 4px; }
```

Here the gallery's border collapses to a 4px line (just the top and bottom borders) at the top, the images hang below it, and the caption paragraph starts beside them, its text wrapping around the floats. There are three established ways to fix it.

### Fix 1: display: flow-root (preferred)

```css title="styles.css"
.gallery { display: flow-root; border: 2px solid #333; }
```

The gallery becomes a BFC root, and a BFC root's height includes its floats. It has no other side effects: nothing is clipped, nothing scrolls, and the element is still a normal block. This is the modern answer.

### Fix 2: the clearfix

Before `flow-root` existed, the standard technique was a pseudo-element that **clears** the floats. `clear: both` on an element means "move down until you are below every earlier float", and a cleared in-flow element at the end of the parent forces the parent's height to extend past the floats.

```css title="styles.css"
.clearfix::after {
  content: "";
  display: table;
  clear: both;
}
```

`content: ""` makes the pseudo-element exist; `display: table` turns it into a block-level box (the popular "micro clearfix" also added a `::before` with `display: table`, which additionally stopped the first child's top margin collapsing through the parent). The clearfix does not create a BFC, so it contains floats but does not stop the parent from overlapping an outside float. You will see it all over older codebases and CSS frameworks; there is no reason to add new ones.

### Fix 3: overflow

```css title="styles.css"
.gallery { overflow: hidden; }   /* or auto */
```

This works because a non-visible `overflow` creates a BFC. It was popular because it is one line, but it brings every side effect of overflow: shadows and focus outlines that extend past the box are clipped, absolutely positioned dropdowns are cut off, the element becomes a scroll container, and sticky descendants stop sticking. `overflow: auto` may also show scrollbars if a child is a pixel too wide. Use it only when you want clipping anyway.

### Comparison

| Technique | Creates a BFC | Side effects | When to use |
|---|---|---|---|
| `display: flow-root` | Yes | None | New code |
| Clearfix `::after` | No | Uses the pseudo-element | Existing codebases that already use it |
| `overflow: hidden` / `auto` | Yes | Clipping, scroll container, sticky breaks | Only if you want clipping too |
| Float the parent too | Yes | Parent becomes a float; problem moves up | Avoid |

### Clearing versus containing

These are related but distinct. **Clearing** is about a *following* element: `clear: both` on the caption paragraph would move it below the floats, but the gallery would still have no height and its border would still collapse. **Containing** is about the *parent*: making it wrap its floats. Often you want containing, because then everything after the parent naturally starts below it.

> [!NOTE] Where you still meet floats
> Floats are no longer a layout tool for page structure; flexbox and grid replaced them. They remain the right tool for their original purpose: letting text wrap around an image or pull quote in an article. Containing floats matters in rich-text and Content Management System (CMS) content, emails, and legacy CSS.

## In real systems

Component libraries sometimes put `display: flow-root` on wrappers that render arbitrary user content (Markdown, CMS HTML) so that floated images inside cannot leak out and so that the first heading's margin stays inside the component. Older frameworks shipped a `.clearfix` utility (Bootstrap 3 used it on every row of its float-based grid); Bootstrap 4 moved to flexbox. Tailwind exposes `flow-root` as a utility class.

The BFC also explains why spacing feels easier in flexbox and grid: every flex or grid item establishes its own BFC for its contents, and items' margins never collapse with each other, so a component's internal margins do not interact with the layout around it.

## Common mistakes

**Reaching for `overflow: hidden` to fix collapsing heights.** It works, and later the dropdown menu or focus ring is mysteriously clipped. Use `display: flow-root`.

**Clearing the next element and thinking the parent is fixed.** The next element moves down, but the parent's background and border still collapse.

**Expecting a BFC to stop sibling margins collapsing.** A BFC isolates a box's children from the outside. Two adjacent BFC roots are still siblings in the outer context, and their own margins collapse with each other.

**Assuming flex containers are BFCs.** A flex container creates a flex formatting context. The practical effects are similar (floats do not apply to flex items, margins do not collapse), but the rules come from flexbox, not block layout.

## Interview perspective

**"What is a BFC?"** An independent region of block layout. Name a few triggers (`flow-root`, non-visible `overflow`, floats, absolute positioning, inline-block, flex and grid items) and the three effects (contains floats, does not overlap outside floats, prevents margin collapse across its boundary).

**"Why does `overflow: hidden` fix a parent with zero height?"** Because it creates a BFC, and a BFC root's height includes its floats. Then say that `display: flow-root` does the same without clipping. That second sentence is the strong signal: it shows you know the mechanism and its cost.

**"How do you contain floats?"** `flow-root`, clearfix, overflow, with trade-offs. A follow-up may ask how a clearfix differs: it clears rather than creating a BFC.

```quiz
Q: A parent contains only floated children and has zero height. Which fix contains the floats with no clipping or scrolling side effects?
- [ ] `overflow: hidden` on the parent
- [ ] `clear: both` on the element after the parent
- [x] `display: flow-root` on the parent
- [ ] `float: left` on the parent
> `flow-root` creates a block formatting context, whose height includes floats, and does nothing else. `overflow: hidden` also creates one but clips content and makes a scroll container. Clearing the next element moves that element down but leaves the parent at zero height. Floating the parent just moves the problem to the grandparent.
```

```quiz
Q: A section with a background has an `h2` first child with `margin-top: 30px`. The gap appears above the section instead of inside it. Why does `display: flow-root` on the section fix this?
- [ ] It adds 30px of padding to the section
- [x] Margins do not collapse across a block formatting context boundary, so the child's margin stays inside
- [ ] It turns the section into a flex container
- [ ] It sets the heading's margin to zero
> The heading's top margin was collapsing through the section's top edge because nothing separated them. A new BFC root keeps its children's margins inside it. No padding is added and the heading keeps its margin, which is exactly why the space now appears inside the section.
```

## Practice

1. Recreate the zero-height gallery, then fix it with each of the three techniques. Add a `box-shadow` to an image that extends past the gallery's edge and observe which fix clips it.
2. Float an image left in an article and put a box with a background after it. Compare the box with and without `display: flow-root`.
3. Make two sibling `div`s each with `display: flow-root` and vertical margins of 20px and 30px. Predict the gap, then measure it.

## Quick revision {#quick-revision}

- BFC = independent region of normal block layout; root element is the first one.
- Triggers: `display: flow-root`, `overflow` not visible/clip, floats, absolute/fixed, inline-block, table cells, flex/grid items, `contain: layout|content|paint`, multicol.
- Effects: contains floats; does not overlap outside floats; children's margins do not collapse with outside.
- Adjacent BFC roots still collapse margins with each other.
- Contain floats: `flow-root` (best), clearfix `::after { content: ""; display: table; clear: both }`, or `overflow: hidden` (clips).
- Clearing moves a later element below floats; containing makes the parent wrap them.

## Key takeaways {#key-takeaways}

- A block formatting context is a sealed region of block layout; floats and margin collapse do not cross its boundary.
- Many old CSS fixes (`overflow: hidden` on a parent) work only because they create a BFC as a side effect.
- `display: flow-root` creates a BFC with no other effects and is the modern way to contain floats or stop margins escaping a component.
- A clearfix contains floats by clearing them, not by creating a BFC.
- Floats now belong in text wrapping, not page layout, but you still need to contain them in rich content.
