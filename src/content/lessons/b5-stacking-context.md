---
summary: A stacking context is a group of elements that the browser layers as one unit along the z-axis. You will learn how z-index really works, the order in which the browser paints overlapping content, and which CSS properties create a new stacking context, so you can fix "z-index 9999 does nothing" bugs by reasoning instead of guessing.
difficulty: intermediate
minutes: 35
objectives:
  - Explain what a stacking context is and why z-index values only compete within one
  - Trace the browser's painting order for overlapping elements in a stacking context
  - Identify the properties that create a stacking context, including opacity, transform and isolation
  - Debug and prevent z-index conflicts using isolation and a z-index scale
---

## Introduction

Web pages are flat, but their content overlaps all the time. A dropdown opens over the paragraph below it. A sticky header slides over the content as you scroll. A modal covers the whole page with a dimmed backdrop. Whenever two boxes occupy the same pixels, the browser must decide which one is drawn on top. That decision is about the **z-axis**, the imaginary axis pointing out of the screen toward the viewer.

Most developers meet this through `z-index`, and most meet the same frustrating bug: a dropdown with `z-index: 9999` still appears *underneath* a header with `z-index: 10`. Raising the number does nothing. The reason is that z-index values are not global. They only compete with other elements inside the same **stacking context**, and a stacking context is created — often unintentionally — by many properties that have nothing obviously to do with layering, such as `opacity` and `transform`.

This lesson explains the model the browser actually uses, so that layering bugs become something you can reason about.

## Before you start

- **Positioning** — what makes an element positioned, and how `fixed` and `sticky` behave. See [[b5-positioning]].
- **The rendering pipeline** — the idea that the browser computes layout, then paints, then composites layers. See [[b3-paint-layers]]; a rough picture is enough.

## The intuition

Think of a stacking context as a **sheet of acetate** (a transparent sheet used on old overhead projectors). Everything drawn on one sheet is layered within that sheet. Then the sheets themselves are stacked on top of each other.

If your dropdown is drawn on sheet A, and the header is drawn on sheet B, and sheet B lies on top of sheet A, then nothing you do *on sheet A* can lift the dropdown above the header. You can give the dropdown `z-index: 9999`; that only reorders it among the other things on sheet A. To change the result you must move sheet A above sheet B, or draw the dropdown on a different sheet.

The analogy stops working in one place: sheets can be nested. A stacking context can contain other stacking contexts, which are layered *as single units* inside it. The whole page is a tree of these contexts, with the root element's context at the top.

## z-index {#b5-z-index}

`z-index` is the CSS property that sets an element's position on the z-axis relative to its siblings in the same stacking context. A higher value is painted in front of a lower one. It takes an integer — negative, zero or positive — or the keyword `auto`, which is the default.

### Which elements it applies to

`z-index` affects only:

- **positioned elements** — those with `position` set to `relative`, `absolute`, `fixed` or `sticky`;
- **flex items** — children of a `display: flex` container;
- **grid items** — children of a `display: grid` container.

On an ordinary static block, `z-index` is ignored. This is why "add `position: relative`" is the classic first step when a `z-index` seems to do nothing. Flex and grid items are the exception that surprises people in the other direction: a grid item with `z-index: 1` *does* layer above its siblings, with no `position` needed.

### Values compete only within a stacking context

An element with a `z-index` other than `auto` does two things at once. It gets a position in its parent's stacking context, and (with very few exceptions) it **creates a new stacking context** for its own descendants. Descendants' `z-index` values are then local to that new context.

```html title="trapped.html"
<header style="position: relative; z-index: 2">Header</header>
<main style="position: relative; z-index: 1">
  <div class="dropdown" style="position: absolute; z-index: 9999">Menu</div>
</main>
```

Here the root context contains two children: the header at `2` and `<main>` at `1`. `<main>` creates its own context, and the dropdown's `9999` is compared only with other elements inside `<main>`. When the browser paints the root context, it paints `<main>` (with everything inside it, dropdown included) as one unit at level `1`, then the header at level `2`. The header wins where they overlap, regardless of the dropdown's value.

There are three ways to fix it, and choosing well is the skill:

1. **Raise the parent context.** Give `<main>` a higher `z-index` than the header, if that is correct for the whole of `<main>`. Usually it is not — you want the menu above the header, not all of main.
2. **Remove the unnecessary context.** If `<main>` does not need `z-index: 1`, set it to `auto`. The dropdown then joins the root context and its `9999` is compared with the header's `2`.
3. **Move the element.** Render the dropdown outside `<main>` — at the end of `<body>` with a portal ([[b4-portals]]), or in the top layer with the `popover` attribute.

### auto versus 0

`z-index: auto` and `z-index: 0` paint at the same level, but they are not the same. `0` on a positioned element creates a stacking context; `auto` does not. With `auto`, the element's positioned descendants keep participating in the *parent's* context, so their own `z-index` values can lift them above things outside the element. With `0`, they are trapped inside.

### Ties and negative values

When two elements in the same context have the same `z-index`, the later one in DOM order is painted on top. A **negative** `z-index` places an element behind its context's non-positioned content — but not behind the context's own background. A child with `z-index: -1` inside a parent that forms a stacking context appears behind the parent's text yet in front of the parent's background; if the parent does *not* form a context, the child can fall behind the parent entirely, and behind the page background of an ancestor that does.

### The painting order inside one stacking context

`z-index` is only part of the rule. The CSS 2.1 specification (Appendix E) defines the order in which a stacking context paints its contents, from back to front:

1. The background and borders of the element forming the context.
2. Child stacking contexts with **negative** `z-index`, most negative first.
3. In-flow, non-positioned **block** descendants (backgrounds and borders).
4. Non-positioned **floats**.
5. In-flow, non-positioned **inline** content — text and inline boxes.
6. Positioned descendants with `z-index: auto` or `0`, and child stacking contexts at `0`, in DOM order.
7. Child stacking contexts with **positive** `z-index`, lowest first.

This list explains several everyday facts. A positioned element with no `z-index` is drawn above all non-positioned siblings even if it comes earlier in the DOM (step 6 is after steps 3 to 5). Text is painted above block backgrounds, which is why text from one block can show over the background of an overlapping block. And an element with `opacity: 0.99` — which creates a context at level `0` — suddenly jumps above its non-positioned neighbours.

```mermaid title="Back-to-front painting order of one stacking context"
flowchart LR
  A["Context background and borders"] --> B["Negative z-index contexts"]
  B --> C["Block boxes in flow"]
  C --> D["Floats"]
  D --> E["Inline content and text"]
  E --> F["Positioned, z-index auto or 0"]
  F --> G["Positive z-index contexts"]
```

## What creates a stacking context {#b5-stacking-triggers}

A **stacking context** is formed by an element whose descendants are layered as one group, then placed into the parent context as a single unit. The root element (`<html>`) always forms one. Many other properties form one too, and knowing the list is how you find the invisible boundary that traps a `z-index`.

### The list

An element creates a stacking context if any of these is true (based on MDN's reference and the CSS specifications as implemented in current browsers):

| Trigger | Notes |
|---|---|
| The root element | Always |
| `position: absolute` or `relative` with `z-index` not `auto` | A bare `position: relative` does not |
| `position: fixed` or `sticky` | Always, even with `z-index: auto` |
| Flex or grid item with `z-index` not `auto` | No `position` required |
| `opacity` less than `1` | Even `0.99` |
| `transform`, `translate`, `rotate`, `scale`, `perspective` not `none` | Includes `translateZ(0)` hacks |
| `filter`, `backdrop-filter`, `clip-path`, `mask` (and related mask properties) not `none` | |
| `mix-blend-mode` not `normal` | |
| `isolation: isolate` | Exists only to create a context |
| `will-change` naming any property that would create one | Even before the property changes |
| `contain: layout`, `paint`, `strict` or `content` | |
| `container-type: size` or `inline-size` | Common since container queries arrived |
| Elements in the **top layer** | `<dialog>` via `showModal()`, popovers, fullscreen elements |

### Why these properties create one

The properties are not arbitrary. Each describes an effect that must apply to an element *together with* all its descendants. To draw an element at 50% opacity correctly, the browser must first draw the element and its whole subtree into a separate buffer, then blend that buffer onto the page at 50%. If an unrelated element could be interleaved between the element's children, there would be no single image to fade. The same reasoning applies to `transform` (the subtree moves as one), `filter` (the filter runs on the composited subtree), `mix-blend-mode` and masks. Forming a stacking context is how the specification guarantees that the subtree is painted as one unit.

This is also why stacking contexts are tied to performance tricks. `will-change: transform` or `transform: translateZ(0)` is sometimes added to promote an element to its own compositor layer for smoother animation (see [[b3-compositor-layers]]). It also creates a stacking context — and a containing block for fixed descendants, as described in [[b5-containing-block]] — so a "performance" change can break layering elsewhere.

### A real bug, traced

```html title="card.html"
<header class="site-header">...</header>          <!-- position: sticky; z-index: 10 -->
<main>
  <article class="card">                          <!-- opacity: 0.95 on hover -->
    <div class="menu">...</div>                   <!-- position: absolute; z-index: 100 -->
  </article>
</main>
```

When the card is not hovered, the menu belongs to the root context, and `100` beats the header's `10`. On hover, the card's opacity drops to 0.95, which creates a stacking context at level `0`. The menu is now trapped inside it, and the card as a whole paints below the header's `10`. The menu suddenly slides under the header only while hovered. Removing the opacity effect, applying it to a child that does not contain the menu, or rendering the menu in a portal fixes it.

### isolation: isolate

`isolation: isolate` creates a stacking context and does nothing else: no visual effect, no change to the containing block for fixed elements, no positioning required. It is the clean tool for *intentionally* containing a component's layering.

```css title="card.css"
.card { isolation: isolate; }
.card .decoration { position: absolute; z-index: -1; }  /* behind card content */
.card .badge      { position: absolute; z-index: 2; }   /* above card content */
```

Inside the card, `-1` and `2` work as expected, and the negative value cannot escape behind the page, because the card's context paints its own background first. Outside, the card is one unit at level `auto`/0, so its internal numbers never fight with the rest of the page. Component libraries use this so that a card's internal z-indexes cannot collide with a page header's.

### Debugging

Chromium DevTools' **Layers** panel shows compositor layers, and recent Chrome and Edge versions explain in the Elements panel when an element forms a stacking context. A quick manual approach: select the element that appears too low and walk up its ancestors in the Computed panel, looking for any trigger from the table. The first ancestor with one is the context that traps it; compare *that* ancestor's z-index with the element it is losing to.

## In real systems

Large codebases suffer from **z-index inflation**: each fix adds a bigger number, and values like `99999` appear. The sustainable approach has three parts. First, define a small **z-index scale** as design tokens and use only those values:

```css title="tokens.css"
:root {
  --z-dropdown: 100;
  --z-sticky: 200;
  --z-overlay: 300;
  --z-modal: 400;
  --z-toast: 500;
}
```

Second, give components `isolation: isolate` so their internal layering stays local. Third, render overlays that must cover everything — modals, toasts, menus that can overflow their containers — either in a portal at the end of `<body>` or in the **top layer** using `<dialog>` with `showModal()` or the `popover` attribute. The top layer is painted above every stacking context in the document, regardless of `z-index`, so it ends the conflict instead of escalating it.

## Common mistakes

**Raising z-index without checking contexts.** If the element is inside a stacking context that is lower than its rival, no value will help. Find the trapping ancestor first.

**Expecting z-index to work on static elements.** It is ignored unless the element is positioned, or is a flex or grid item.

**Adding `transform` or `opacity` for an effect, breaking layering.** A hover animation using `transform` or a fade using `opacity` creates a context exactly while it runs. Apply the effect to an element that does not contain overlays.

**Using `z-index: 0` when `auto` was meant.** `0` creates a context and traps descendants; `auto` does not.

**Negative z-index disappearing.** If no ancestor forms a stacking context, a `z-index: -1` element falls behind its parent's background and possibly the page's. Give the parent `isolation: isolate`.

## Interview perspective

**"Why doesn't my `z-index: 9999` work?"** Explain stacking contexts: values only compete with siblings in the same context, and an ancestor with `z-index`, `opacity`, `transform`, `filter` and similar forms a boundary. Then describe the fix options — remove the unneeded context, raise the ancestor, or portal/top layer.

**"What creates a stacking context?"** Name the root; positioned elements with `z-index`; fixed and sticky; flex/grid items with `z-index`; `opacity < 1`; transforms, filters, masks, clip-path; blend modes; `isolation: isolate`; `will-change`; containment; top-layer elements. Strong candidates explain *why* (the subtree must be painted as one unit).

**"How would you manage z-index in a large app?"** Token scale, `isolation` on components, top layer or portals for global overlays, and no arbitrary large numbers.

## Practice

1. Reproduce the trapped dropdown example and fix it three ways: remove the parent's `z-index`, raise the parent, and move the menu to the end of `<body>`.
2. Add `opacity: 0.99` to a static element that sits under an absolutely positioned sibling with no `z-index`. Predict, then check, whether its stacking order changes and why.
3. Build a card with a decorative background shape using `z-index: -1`. Show the shape disappearing behind the page, then fix it with `isolation: isolate`.
4. Write a z-index token scale for an app with dropdowns, a sticky header, a drawer, modals and toasts, and justify the order.

```quiz
Q: A menu with `z-index: 9999` sits inside a `<main>` with `position: relative; z-index: 1`. A header elsewhere has `position: relative; z-index: 2`. Where the two overlap, what is on top?
- [ ] The menu, because 9999 is larger than 2
- [x] The header, because the menu's value only competes inside `<main>`'s stacking context
- [ ] Whichever comes later in the DOM
- [ ] The result depends on the browser
> `<main>` forms a stacking context at level 1, and everything inside it, the menu included, is painted as one unit at that level. The header at level 2 is above that unit. DOM order only breaks ties between equal values in the same context.
```

```quiz
Q: Which declaration creates a stacking context without any visual side effect?
- [ ] `position: relative`
- [ ] `opacity: 0.99`
- [x] `isolation: isolate`
- [ ] `z-index: 10` on a static block
> `isolation: isolate` exists solely to create a stacking context. `position: relative` alone does not create one, `opacity` changes appearance, and `z-index` is ignored on a static non-flex, non-grid element.
```

```quiz
Q: What is the practical difference between `z-index: auto` and `z-index: 0` on a positioned element?
- [ ] `0` paints behind non-positioned content; `auto` paints in front
- [x] `0` creates a stacking context that traps descendants; `auto` does not
- [ ] They are identical
- [ ] `auto` is invalid for positioned elements
> Both paint at the same level among positioned siblings, but only `0` makes the element a stacking context, so its descendants' z-index values become local to it. With `auto`, descendants keep competing in the parent's context.
```

## Quick revision {#quick-revision}

- Stacking context = subtree layered as one unit inside its parent context; the page is a tree of them, rooted at `<html>`.
- `z-index` applies to positioned elements and flex/grid items; ignored on static blocks.
- z-index values compete only among siblings in the same stacking context; a high value cannot escape a low parent context.
- `auto` vs `0`: same level, but `0` creates a context; `auto` does not.
- Equal values → later in DOM is on top.
- Painting order: context background → negative z → blocks → floats → inline/text → positioned auto/0 → positive z.
- Triggers: root; positioned + z-index; fixed/sticky; flex/grid item + z-index; opacity < 1; transform/translate/rotate/scale/perspective; filter, backdrop-filter, clip-path, mask; mix-blend-mode; `isolation: isolate`; `will-change`; `contain` layout/paint; `container-type`; top layer.
- They exist because the subtree must be rendered as one image (fade, transform, filter).
- Fix order: remove unneeded context → raise the ancestor → portal or top layer.
- At scale: z-index tokens, `isolation: isolate` on components, top layer for modals and popovers.

## Key takeaways {#key-takeaways}

- Overlap is decided by stacking contexts first and `z-index` second; a value is meaningful only inside its own context.
- Many non-layering properties, especially `opacity`, `transform` and `filter`, create stacking contexts and can trap overlays unexpectedly.
- The painting order explains why positioned elements rise above static ones and why text shows over neighbouring backgrounds.
- `isolation: isolate` is the intentional, side-effect-free way to contain a component's layering.
- The top layer (`<dialog>` and `popover`) sits above every stacking context and is the robust home for modals and menus.
