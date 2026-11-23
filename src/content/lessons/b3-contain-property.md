---
summary: The CSS `contain` property lets you promise the browser that an element's subtree is independent of the rest of the page, so layout, paint and style work can stay inside that box. You will learn what each containment type promises, what it changes visually, and when it actually saves rendering time.
difficulty: intermediate
minutes: 35
objectives:
  - Explain what problem containment solves in the style, layout and paint stages
  - Compare size, inline-size, layout, paint and style containment and the side effects of each
  - Choose between contain: content, contain: strict and individual values for a component
  - Debug the visual changes containment causes, such as collapsed boxes and clipped popovers
  - Relate contain to content-visibility and container queries
---

## Introduction

When something changes on a page, the browser has to work out how far the consequences reach. Change the text inside one comment in a long thread and, in principle, the comment can get taller, which pushes every comment below it down, which can change the height of the page, which can make a scrollbar appear, which narrows the viewport and changes the width of *everything*. Browsers are good at limiting that work, but they can only skip what they can prove is unaffected, and CSS makes that proof hard: a deeply nested element can be absolutely positioned against an ancestor, overflow its box and paint over neighbours, or bump a counter that numbers headings elsewhere.

The `contain` property is a way for you to give the browser that proof. By writing `contain: content` on a widget you promise that its insides do not influence layout or painting outside its box. The browser can then treat the widget as a sealed unit: a change inside it re-lays out and repaints only the widget, and when the widget is off-screen its contents can be skipped entirely during paint.

The promise is not free. Each kind of containment *changes how the element renders* so that the promise is actually true: paint containment clips overflowing children, size containment makes the element ignore its children when sizing itself, and so on. Using `contain` well means knowing those side effects. This lesson covers each containment type, what it buys, what it costs, and how it underpins newer features such as `content-visibility` and container queries.

## Before you start

- **The rendering pipeline** — style, layout, paint and composite as separate stages. See [[b3-critical-rendering-path]] and [[b3-style-layout-paint-order]].
- **Layout and reflow** — what layout computes and why one change can force a large re-layout. See [[b3-layout]] and [[b3-reflow-repaint]].
- **Paint** — how the browser records drawing operations. See [[b3-paint]].
- **CSS positioning and stacking contexts** — enough to know what `position: absolute` is positioned against.

## The intuition

Think of a building with fire doors. Without them, a fire on one floor can in principle spread anywhere, so the fire service has to check the whole building. Fire doors are a guarantee: whatever happens behind this door stays behind it. That guarantee lets inspectors check one compartment at a time.

`contain` installs fire doors around an element. There are separate doors for separate kinds of spread:

- **Layout** spread — children affecting the position or size of things outside.
- **Paint** spread — children drawing outside the element's box.
- **Size** spread — children determining how big the element is.
- **Style** spread — counters and quotes leaking out of the subtree.

The analogy has a limit worth stating: real fire doors do not change the room, but CSS containment does. To make the guarantee hold, the browser changes rendering rules for the contained element, which is why containment is opt-in rather than something browsers apply automatically.

## The containment types

`contain` accepts `none`, the individual keywords `size`, `inline-size`, `layout`, `paint` and `style` (combinable, e.g. `contain: layout paint`), and two shorthands:

| Value | Equivalent to | Typical use |
|---|---|---|
| `contain: content` | `layout paint style` | Self-contained widgets whose height should still follow their content |
| `contain: strict` | `size layout paint style` | Boxes with a known size set from outside, such as a fixed-height panel |

`contain` is supported in all current engines (Chrome 52, Firefox 69, Safari 15.4); `inline-size` arrived later (Chrome 105, Firefox 101, Safari 16) alongside container queries. Containment has no effect on some boxes, such as elements with `display: contents` or internal table parts like table rows, because they do not generate a normal box to contain.

### Layout containment

`contain: layout` promises that nothing inside the element affects layout outside it, and vice versa except through the element's own size. To keep the promise, the element:

- establishes an **independent formatting context**, so floats inside cannot wrap text outside and margins inside cannot collapse through its edges;
- becomes the **containing block** for absolutely and fixed positioned descendants, so a `position: fixed` child is positioned against the element, not the viewport;
- creates a **stacking context**, so descendant `z-index` values only compete with each other;
- does not export a baseline, so it does not align by its text when placed in a flex row aligned to baselines.

The payoff: when something inside changes, layout can begin at this element instead of the document root, as long as the element's own size did not change. Note the condition. Layout containment alone does not stop a growing child from making the element taller, and if the element gets taller its siblings still move. Combining it with size containment (or a fixed size) closes that gap.

### Paint containment

`contain: paint` promises that descendants never draw outside the element's box. The browser enforces it by **clipping** descendants to the element's padding box, much like `overflow: clip`. It also makes the element a containing block for positioned descendants and a stacking context, as layout containment does.

The payoff is that the browser knows the element's painted area equals its box. If the box is off-screen, none of its descendants can be visible, so the browser can skip painting them. It also limits how much area must be repainted when something inside changes.

The cost is the clip itself. A dropdown menu, tooltip or focus ring that extends past the edge of a paint-contained card is cut off. This is the most common surprise with `contain: content`.

### Size containment

`contain: size` promises that the element's size does not depend on its children. The browser enforces it by **sizing the element as if it were empty**. A `div` with `contain: size` and no explicit height collapses to zero height, with its children overflowing.

That sounds useless until you see what it enables: if children cannot change the element's size, then changing children can never move anything outside it. Size containment is meant for boxes whose size comes from outside, such as a grid cell, a panel with `height: 400px`, or a fixed-size chart canvas container.

When you want size containment but a non-zero placeholder size, use `contain-intrinsic-size`, which says how big the element should be treated as when its contents are ignored:

```css title="placeholder-size.css"
.chart {
  contain: size layout paint;
  /* Laid out as 600 x 320 whatever the chart draws inside */
  contain-intrinsic-size: 600px 320px;
}
```

### Inline-size containment

`contain: inline-size` applies size containment in the **inline axis** only (width, in horizontal writing modes). The element's width ignores its contents, but its height still follows them. This is exactly what container queries need: a component can change its layout based on the container's width without that change feeding back into the width. `container-type: inline-size` applies inline-size, layout and style containment for you, which is why a query container cannot be sized by its children horizontally.

### Style containment

`contain: style` scopes **CSS counters and quotes** to the subtree: a `counter-increment` inside the element does not change counter values seen outside it. Despite the name, it does not isolate selectors, inheritance or custom properties; for that, see shadow DOM in [[b3-dom-shadow-dom-intro]]. Style containment is rarely the reason to use `contain`; it is included in `content` and `strict` because it completes the "independent subtree" promise.

## How it works internally

The rendering pipeline normally invalidates work conservatively. When a node changes, the engine marks it dirty for layout, and the dirty flag walks up the ancestor chain, because in general an ancestor's layout may depend on its child. The next layout pass starts from the highest dirty node.

With layout and size containment on an ancestor, the engine knows the dirtiness cannot escape: the contained element is a **layout boundary** (Chromium has called this a relayout boundary). Re-layout can start there and stop there. With paint containment, the engine knows the element's ink is limited to its box, so it can cull the entire subtree when the box is outside the visible region, and keep paint invalidation inside the box.

```mermaid title="A change inside a contained card"
flowchart TD
  A["Text changes in .comment-body"] --> B{"Ancestor .comment has contain: strict?"}
  B -- "No" --> C["Mark ancestors dirty up to the root"]
  C --> D["Re-layout from root; siblings may move"]
  B -- "Yes" --> E["Stop at .comment (layout boundary)"]
  E --> F["Re-layout and repaint only .comment"]
```

Two clarifications keep this accurate. First, containment is a **permission**, not an instruction: engines are allowed to use it to skip work, and modern engines already find many such boundaries on their own, so the measured gain varies by engine and page. Second, containment does not create a compositor layer by itself. Paint containment makes an element a stacking context, but promotion to its own GPU layer is a separate decision, covered in [[b3-layer-promotion]].

## Worked example: an activity feed

A dashboard shows a feed of 500 cards. Each card has a "time ago" label that updates every minute and an expandable details area. Without containment, each label update marks layout dirty above the card.

```html title="feed.html"
<ul class="feed">
  <li class="card">
    <h3>Deploy finished</h3>
    <p class="ago">3 minutes ago</p>
    <div class="details">...</div>
  </li>
  <!-- 499 more cards -->
</ul>
```

```css title="feed.css"
.card {
  /* Insides cannot affect outside layout or paint; height still follows content */
  contain: content;
}
.card .menu {
  /* Would be clipped by paint containment, so render it outside the card */
  position: fixed;
}
```

Walk through what each choice does. `contain: content` gives layout, paint and style containment, so a label update re-lays out one card. Because size containment is not included, a card whose details expand still grows, and cards below still move, which is what the design wants. `contain: strict` would be wrong here: with no fixed height, every card would collapse to zero height.

The `.menu` rule handles the side effect. Paint containment clips anything that overflows the card, so a dropdown positioned inside it would be cut off. Note that layout containment also makes the card the containing block for `position: fixed` descendants, so `position: fixed` alone does not escape. The robust fix is to render the menu outside the card in the DOM, for example in a portal at the end of `body`, or in the top layer via the `popover` attribute, which is not clipped by ancestors.

Behaviour here is from the CSS Containment specification; it was not run in a browser for this lesson. To check gains on your own page, record a trace in the DevTools Performance panel before and after and compare the Layout events' duration and "nodes that need layout".

## In real systems

- **Long lists and feeds**: `contain: content` on each item, often with `content-visibility: auto` so off-screen items skip rendering entirely. `content-visibility: auto` applies layout, style and paint containment to the element, plus size containment while it is off-screen, and is usually paired with `contain-intrinsic-size: auto 300px` so the scrollbar does not jump. See [[b3-content-visibility]].
- **Third-party widgets and embeds**: a chat bubble or ad slot wrapped in `contain: strict` with a fixed size cannot shift the host page's layout.
- **Container queries**: every `container-type: inline-size` element is inline-size contained, which is how component libraries make cards respond to their slot width.
- **Virtualised grids**: fixed-size cells with `contain: strict` make re-layout on cell updates local.

## Trade-offs and alternatives

| Option | Gains | Costs |
|---|---|---|
| `contain: content` | Local re-layout and paint; safe default for widgets | Clips overflow; creates containing block and stacking context |
| `contain: strict` | Strongest isolation | Element needs a size from outside or collapses |
| `content-visibility: auto` | Skips rendering of off-screen subtrees | Needs a size estimate, or the scrollbar jumps as items render |
| `overflow: hidden` | Clips like paint containment | No layout guarantee; still scrollable programmatically |
| Nothing | No surprises | Engine relies on its own heuristics |

Use containment when profiling shows layout or paint time scaling with page size, or for components that are naturally boxed. Do not sprinkle it everywhere: on small pages the engine's own optimisations already cover it, and the side effects cost more in debugging than they save.

## Common mistakes

> [!MISTAKE] `contain: strict` on auto-height content
> The element is sized as if empty and collapses to 0px height. Use `contain: content`, or give it an explicit size or `contain-intrinsic-size`.

- **Clipped dropdowns and tooltips.** Paint containment clips at the padding box. Render popups outside the contained element or use the top layer.
- **`position: fixed` that no longer sticks to the viewport.** Layout and paint containment make the element its containing block. Move the fixed element out of the contained subtree.
- **Expecting style containment to isolate CSS.** It only scopes counters and quotes.
- **Assuming a speed-up without measuring.** Containment allows optimisations; it does not guarantee them. Compare traces.

## Interview perspective

> [!INTERVIEW] What does `contain: content` do and when would you avoid it?
> A strong answer says it applies layout, paint and style containment so a widget's changes stay local, names the side effects (overflow clipping, new containing block and stacking context, independent formatting context), and says to avoid it on elements whose children must visibly overflow, such as menus.

Common follow-ups: why `strict` collapses auto-height elements (size containment ignores children), how `content-visibility: auto` builds on containment, and why container queries require inline-size containment (to stop the circularity of a child's style changing the size it queried).

```quiz
Q: A card has `contain: content` and contains a dropdown that extends 40px below the card. What happens?
- [ ] The dropdown renders normally because `content` does not include size containment
- [x] The dropdown is clipped at the card's padding box because `content` includes paint containment
- [ ] The card grows by 40px to fit the dropdown
- [ ] The dropdown is promoted to its own GPU layer
> `content` is `layout paint style`. Paint containment clips descendants to the padding box. Missing size containment only means the card's height still follows in-flow content; an absolutely positioned dropdown does not grow the card.
```

```quiz
Q: Why does `container-type: inline-size` need inline-size containment?
- [ ] To clip overflowing children
- [ ] To scope CSS counters
- [x] So the container's width cannot depend on children whose styles depend on that width
- [ ] To create a GPU layer for the container
> A query asks "how wide is the container?" If the children could change the width, the answer could flip the query, which changes the children, which changes the width: a loop. Ignoring children in the inline axis breaks the loop.
```

## Practice

1. Put `contain: strict` on a `div` with three paragraphs and no height. Predict the rendered height, then fix it two different ways.
2. Build a card with a tooltip that overflows its right edge. Add `contain: paint` and observe the clipping; then move the tooltip to a `popover` element.
3. Number headings with CSS counters inside and outside a `contain: style` section and explain the numbering you see.

## Quick revision {#quick-revision}

- `contain` promises that a subtree is independent so the engine can limit style, layout and paint work.
- `content` = `layout paint style`; `strict` = `size layout paint style`.
- Layout: independent formatting context, containing block for absolute and fixed descendants, stacking context, no baseline.
- Paint: clips to padding box, enables skipping off-screen subtrees; also containing block and stacking context.
- Size: sized as if empty; pair with explicit size or `contain-intrinsic-size`.
- Inline-size: size containment in the inline axis only; used by `container-type: inline-size`.
- Style: scopes counters and quotes only.
- Containment permits optimisations; measure in DevTools to confirm.

## Key takeaways {#key-takeaways}

- Containment trades rendering flexibility for a guarantee the browser can exploit.
- Every containment type changes rendering so its promise holds; know the side effects before applying it.
- `contain: content` is the safe default for widgets; `strict` needs a size from outside.
- `content-visibility` and container queries are built on containment.
- Containment does not create compositor layers; that is a separate mechanism.
