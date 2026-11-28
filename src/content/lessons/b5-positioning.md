---
summary: The position property decides whether an element stays in normal flow and what its offsets are measured from. You will learn how containing blocks work, and how relative, absolute, fixed and sticky positioning behave, so you can build badges, dropdowns, overlays and sticky headers and debug them when they land in the wrong place.
difficulty: intermediate
minutes: 45
objectives:
  - Explain what a containing block is and determine it for any positioned element
  - Compare relative and absolute positioning, including their effect on surrounding layout
  - Predict when position fixed is relative to the viewport and when an ancestor breaks it
  - Debug position sticky by checking its threshold, its containing block and its scroll container
---

## Introduction

In **normal flow**, the browser places boxes one after another: block boxes stack vertically, inline content runs along lines. That model handles most of a page, but interfaces constantly need things that sit *outside* that flow. A notification badge overlaps the corner of an icon. A dropdown menu floats over the content below it. A cookie banner stays at the bottom of the screen while the page scrolls. A table header stays visible as you scroll through hundreds of rows.

The `position` property is how CSS expresses these. It has five values — `static`, `relative`, `absolute`, `fixed` and `sticky` — and each answers two questions differently: *does the element still take up space in normal flow?* and *what are its `top`, `right`, `bottom` and `left` offsets measured from?* The second question has a precise answer, the **containing block**, and most positioning bugs come from not knowing which box that is.

## Before you start

- **The box model** — content, padding and border boxes. See [[b5-box-model]].
- **Block and inline layout** — how normal flow places boxes. See [[b5-block-inline]].
- **Overflow** — what `overflow: hidden`, `auto` and `scroll` do. See [[b5-overflow]]; it matters for sticky positioning.

## The intuition

Imagine each element carries a set of instructions: "put me 10px from the top and 10px from the right *of something*". The `position` value decides what that something is and whether the element leaves a hole behind in the layout.

| Value | Stays in flow (leaves its space)? | Offsets measured from |
|---|---|---|
| `static` (default) | Yes | Offsets are ignored |
| `relative` | Yes | Its own normal position |
| `absolute` | No | Padding box of the nearest positioned ancestor |
| `fixed` | No | The viewport (usually) |
| `sticky` | Yes | Its scroll container's edges, within its containing block |

An element whose `position` is anything other than `static` is called a **positioned element**. Positioned elements can be offset with the **inset properties** — `top`, `right`, `bottom`, `left`, or the shorthand `inset` — and they can take a `z-index`. How overlapping positioned elements are ordered is a separate subject, covered in [[b5-stacking-context]].

## Containing block {#b5-containing-block}

The **containing block** of an element is the rectangle its size and position are calculated against. Percentage widths, percentage heights and inset values all resolve against it. It is often, but not always, the parent element's box — and the cases where it is not are exactly the ones that cause confusion.

### Why it matters

Three things are computed from the containing block:

- **Percentages for size.** `width: 50%` is half the containing block's width. `height: 50%` is half its height — but only if that height is definite; otherwise the percentage height behaves like `auto`.
- **Percentages for margin and padding.** All four sides, including top and bottom, resolve against the containing block's *width* (in horizontal writing modes). `padding-top: 56.25%` therefore gives a 16:9 box, a trick used before the `aspect-ratio` property existed.
- **Inset values for positioned elements.** `top: 0; right: 0` places the element at the top-right corner of its containing block.

### How the containing block is chosen

It depends on the element's own `position`:

1. **`static`, `relative` or `sticky`:** the containing block is the **content box** of the nearest ancestor that is a block container (such as a `div` with `display: block`, a grid or flex container, or a table cell). This is the intuitive "parent" case.
2. **`absolute`:** the containing block is the **padding box** of the nearest ancestor whose `position` is not `static`. Padding box means the inset values ignore the ancestor's padding but stay inside its border: `top: 0` touches the inner edge of the border.
3. **`fixed`:** the containing block is the **viewport** (in paged media such as print, the page area).
4. If no ancestor qualifies for an absolute element, the containing block is the **initial containing block**: a rectangle the size of the viewport anchored at the top of the document. It is *not* the viewport itself — it scrolls with the document — so an absolutely positioned element with no positioned ancestor scrolls away with the page.

### The exception list

Some properties make an ancestor the containing block for both absolute *and* fixed descendants, even when that ancestor is not positioned. The commonly met ones are:

- `transform`, `translate`, `rotate`, `scale` or `perspective` with a value other than `none`
- `filter` or `backdrop-filter` other than `none`
- `contain: layout`, `contain: paint`, `contain: strict` or `contain: content`
- `container-type: size` or `inline-size` (these apply containment)
- `will-change` naming any of the properties above

The browser does this because these properties turn the ancestor into a self-contained rendering unit — a transformed element, for example, is drawn as one layer and then transformed as a whole, so its descendants must be laid out relative to it. The practical consequence is a classic bug: a modal with `position: fixed` that is rendered inside a card with `transform: translateY(0)` (perhaps left by an animation library) is positioned relative to the card and scrolls with it instead of covering the screen.

```css title="broken-modal.css"
.card { transform: translateZ(0); }   /* often added "for performance" */
.card .modal {
  position: fixed;
  inset: 0;                           /* now fills the card, not the screen */
}
```

The usual fix in React is to render the modal elsewhere in the DOM with a portal (see [[b4-portals]]), or to use the native `<dialog>` element shown with `showModal()`, which places it in the browser's top layer, outside all ancestors' containing blocks and stacking contexts.

> [!TIP] Finding the containing block in DevTools
> In Chrome and Edge DevTools, an element's offset parent is shown in the Properties panel as `offsetParent`, and you can type `$0.offsetParent` in the console after selecting an element. For absolute elements this is usually the containing block's element, though `offsetParent` does not account for the transform and containment exceptions, so check ancestors for those too.

## relative and absolute {#b5-relative-absolute}

`position: relative` and `position: absolute` are the two most used positioning values, and they are usually used together: a **relative** parent establishes the containing block, and an **absolute** child is placed precisely inside it. The key difference is that a relative element keeps its place in normal flow, while an absolute element is removed from flow entirely.

### position: relative

A relatively positioned element is laid out exactly as if it were static, and *then* shifted visually by its inset values. The space it originally occupied stays reserved; neighbours do not move.

```html title="relative.html"
<p>One <span class="nudge">two</span> three</p>
<style>
  .nudge { position: relative; top: -4px; left: 8px; }
</style>
```

"two" is drawn 4px higher and 8px to the right, overlapping "three" slightly, but "three" stays where it would have been. That is the defining trait of relative positioning: it changes where the box is *painted*, not where it is *laid out*.

If you set both `top` and `bottom` on a relative element, `top` wins; if you set both `left` and `right`, `left` wins in left-to-right text and `right` in right-to-left text. A relative element does not stretch between opposite insets.

Most of the time, relative positioning is used with no offsets at all. `position: relative` on its own does nothing visible, but it makes the element a positioned ancestor, so it becomes the containing block for absolute descendants and can take a `z-index`.

### position: absolute

An absolutely positioned element is **taken out of normal flow**. Its siblings lay out as if it did not exist, so it leaves no gap, and its parent no longer grows to contain it. It is then placed relative to its containing block, the padding box of the nearest positioned ancestor.

```css title="badge.css"
.icon-button { position: relative; }   /* the anchor */
.badge {
  position: absolute;
  top: -6px;
  right: -6px;                         /* overhang the corner */
  min-width: 18px;
  height: 18px;
  border-radius: 9px;
}
```

The badge sits at the button's top-right corner, overlapping its edge, whatever the button's size, and the button's layout is unaffected because the badge takes no space.

### How size and position resolve

Absolute elements follow rules that differ from normal flow, and they explain most "why is it that size?" questions:

- **Width `auto` shrinks to fit.** An absolute block is as wide as its content needs (up to the containing block's width), not full-width like a normal block.
- **Opposite insets stretch.** With `left: 0; right: 0` and `width: auto`, the element stretches to fill the containing block's width. `inset: 0` stretches it over the whole containing block, which is the standard way to make an overlay.
- **Opposite insets plus a size centre it.** `inset: 0; margin: auto; width: 300px; height: 200px` centres the box, because the browser shares the remaining space equally between the auto margins.
- **No insets keeps the static position.** If all insets are `auto`, the element sits where it would have been in normal flow (its **static position**) but still takes no space. That is occasionally useful and often a surprise.
- **Margins do not collapse** with any other margins.

### Choosing between them

Use **relative** to nudge something slightly without disturbing its neighbours, or — far more often — to create an anchor for absolute children. Use **absolute** for things that overlay other content and should not affect layout: badges, close buttons, tooltips, custom dropdown panels, decorative shapes. If the thing should push other content around, it belongs in normal flow, flexbox or grid, not absolute positioning; a layout built from absolute boxes breaks the moment content changes length.

## position: fixed {#b5-fixed}

`position: fixed` removes an element from normal flow and positions it relative to the **viewport** — the visible area of the browser window. Because the viewport does not move when the page scrolls, a fixed element stays at the same place on screen. It is used for floating action buttons, persistent banners, toasts and full-screen overlays.

```css title="toast.css"
.toast {
  position: fixed;
  right: 16px;
  bottom: 16px;
  max-width: min(400px, calc(100vw - 32px));
}
```

The toast sits 16px from the bottom-right corner of the window and stays there while the content scrolls underneath.

### Behaviour to know

**Fixed elements always create a stacking context.** Their children's `z-index` values are compared only among themselves, inside the fixed element. See [[b5-stacking-triggers]].

**Fixed is not always relative to the viewport.** As explained in [the containing block section](#b5-containing-block), an ancestor with `transform`, `filter`, `perspective`, `backdrop-filter`, certain `contain` values or a matching `will-change` becomes the containing block. The fixed element then behaves like an absolute element anchored to that ancestor and scrolls with it. When a fixed header "stops being fixed", search its ancestors for one of these properties first.

**It takes no space**, so a fixed header covers the top of the content. Add padding to the page equal to the header's height, and use `scroll-padding-top` on the scroll container so in-page anchor links do not land underneath the header:

```css title="header.css"
html { scroll-padding-top: 64px; }
.site-header { position: fixed; top: 0; inset-inline: 0; height: 64px; }
main { padding-top: 64px; }
```

**Mobile viewports change size.** On mobile browsers, the address bar and toolbars slide in and out as the user scrolls, which changes the visible area. A full-screen overlay sized with `height: 100vh` can extend under the toolbar, because `100vh` is defined as the *largest* possible viewport. Use `inset: 0` for fixed overlays, which follows the real viewport, or the dynamic viewport unit `100dvh` (supported in all major browsers since 2023). See [[b5-viewport-units]].

**Scroll locking is a separate job.** Showing a fixed modal does not stop the page underneath from scrolling. Teams set `overflow: hidden` on `<body>` while the modal is open, or use `<dialog>` with `showModal()` together with `overscroll-behavior: contain` on the dialog's scrollable content.

For modals specifically, the native `<dialog>` element and the `popover` attribute place content in the **top layer**, which sits above every stacking context on the page and ignores ancestors' transforms. They also handle focus and the Escape key, which a hand-built `position: fixed` modal must implement itself; see [[b4-accessible-modals]].

## position: sticky {#b5-sticky}

`position: sticky` is a hybrid. A sticky element is laid out in normal flow, like a relative element, until the user scrolls it to a threshold you specify, such as `top: 0`. From then on it sticks at that offset inside its scroll container, as if fixed — but only while its own containing block is still on screen. When the containing block scrolls away, the sticky element goes with it.

```css title="table.css"
.table-wrapper { max-height: 400px; overflow: auto; }
thead th {
  position: sticky;
  top: 0;            /* the threshold: stick at the wrapper's top edge */
  background: white; /* otherwise rows show through */
}
```

As the rows scroll inside `.table-wrapper`, the header cells stop at its top edge and stay visible.

### The three things sticky needs

When sticky "does nothing", one of these is almost always the reason:

1. **A threshold.** At least one of `top`, `right`, `bottom` or `left` must be set to something other than `auto`. Without it the element behaves exactly like `position: relative`.
2. **The right scroll container.** A sticky element sticks relative to its **nearest scrolling ancestor** — the nearest ancestor whose `overflow` is `hidden`, `auto` or `scroll` (in either axis). If you wanted it to stick to the window, but some wrapper has `overflow: hidden` (often added to clip a shadow or prevent horizontal scroll), the element now sticks inside that wrapper. If the wrapper never scrolls, the element never appears to stick. `overflow: clip` clips without creating a scroll container, so it does not have this effect and is the usual fix when the overflow was only there for clipping.
3. **Room to move.** A sticky element can only travel within its containing block, normally its parent. If the parent is exactly as tall as the sticky element — a common outcome when the sticky element is the only child, or when a flex or grid parent stretches it — there is nowhere to go. In a two-column grid with a sticky sidebar, items default to `align-self: stretch`, so the sidebar is as tall as the row and cannot stick; set `align-self: start` on it.

### Sticky in a list of sections

Because a sticky element is constrained to its containing block, several of them create the effect of section headers pushing each other off screen:

```html title="contacts.html"
<section><h2 class="letter">A</h2> <!-- names starting with A --> </section>
<section><h2 class="letter">B</h2> <!-- names starting with B --> </section>
<style>
  .letter { position: sticky; top: 0; background: white; }
</style>
```

The "A" header sticks while the A section scrolls past. When the end of the A section reaches it, it is carried away and "B" takes its place.

Sticky elements also always create a stacking context, and they keep their original space in flow, so nothing jumps when they start sticking — an advantage over older JavaScript solutions that switched an element to `fixed` on scroll and had to insert a placeholder to stop the content jumping.

## How it works internally

Positioning is resolved during the browser's **layout** step. For each element, the browser works out its containing block, lays out in-flow content first, then places out-of-flow boxes (absolute and fixed) against their containing blocks. Relative offsets are applied after normal layout as a visual shift. Sticky offsets depend on the scroll position, so the browser recalculates them on scroll; in Chromium, Firefox and WebKit, sticky and fixed elements are generally handled by the compositor, so they move smoothly without re-running layout on every frame. See [[b3-layout]] and [[b3-compositing]] for those pipeline stages.

```mermaid title="Finding the containing block of an absolute element"
flowchart TD
  A["Element has position: absolute"] --> B["Look at parent"]
  B --> C{"position not static, or transform / filter / contain set?"}
  C -- yes --> D["Containing block = that ancestor's padding box"]
  C -- no --> E{"Reached the root?"}
  E -- no --> F["Move to next ancestor"] --> C
  E -- yes --> G["Initial containing block (scrolls with document)"]
```

## In real systems

A design system's components lean on positioning in predictable ways. Badges, avatars with status dots and card corner ribbons use a relative wrapper with an absolute child. Sticky positioning drives table headers, sidebar tables of contents and section headings. Fixed positioning appears in toasts, chat launchers and app bars.

Dropdowns, tooltips and popovers are the hard case. An absolutely positioned menu inside a container with `overflow: hidden` is clipped, and inside a stacking context with a low `z-index` it can sit under a neighbouring element. That is why libraries such as Floating UI render these into a portal at the end of `<body>` and compute coordinates with JavaScript. Newer platform features reduce the need for this: the `popover` attribute puts content in the top layer, and CSS anchor positioning (`anchor-name`, `position-anchor`, `position-area`) lets CSS tether one element to another — shipped in Chrome and Edge 125 in 2024, but check current support in Firefox and Safari before relying on it without a fallback.

## Trade-offs and alternatives

Out-of-flow positioning is powerful but brittle: the browser no longer reserves space for the element, so if content changes size, nothing adapts around it. Before reaching for `absolute`, ask whether grid can do it — placing two items in the same grid area (`grid-area: 1 / 1`) overlays them while both still contribute to the container's size, which is often a better way to put text over an image.

| Need | Good choice |
|---|---|
| Overlay that should not affect layout | `absolute` inside a `relative` anchor |
| Overlay where both layers size the container | Grid items in the same area |
| Screen-level UI (toast, launcher) | `fixed` |
| Modal or menu that must escape every ancestor | `<dialog>` / `popover` (top layer), or a portal |
| Header that sticks while its section scrolls | `sticky` |

## Common mistakes

**Absolute child, no positioned parent.** The child positions against a distant ancestor or the initial containing block and appears in a corner of the page. Add `position: relative` to the intended anchor.

**Fixed element inside a transformed ancestor.** A `transform`, `filter` or `will-change: transform` anywhere above it turns "fixed" into "absolute to that ancestor". Move the element out with a portal or remove the property.

**Sticky with no threshold.** `position: sticky` without `top` (or another inset) behaves like `relative`.

**Sticky inside `overflow: hidden`.** The wrapper becomes the scroll container. Use `overflow: clip` if you only needed clipping, or move the sticky element outside.

**Sticky in a stretched flex or grid item.** The item is as tall as its container, so it has no room. Use `align-self: start`.

**Building layouts from absolute boxes.** Hard-coded offsets break when text wraps, translations are longer, or users increase font size. Use flow, flexbox or grid for layout and positioning for overlays.

## Interview perspective

**"What is an absolutely positioned element positioned relative to?"** The padding box of its nearest ancestor with a `position` other than `static`; also any ancestor with `transform`, `filter`, `perspective` or layout/paint containment. With none, the initial containing block, which scrolls with the page. Saying "the viewport" is a common inaccuracy interviewers notice.

**"Why isn't my sticky header sticking?"** Walk through the checklist: an inset value set; no ancestor with `overflow: hidden`/`auto` between it and the intended scroller; enough room in its containing block; and not stretched by a flex or grid parent.

**"How would you build a modal?"** Strong answers mention `<dialog>` with `showModal()` for the top layer, focus handling and Escape; or a portal plus `position: fixed; inset: 0` and why a transformed ancestor would break fixed positioning in place.

**"Relative vs absolute?"** Relative keeps its space and shifts visually; absolute leaves flow and is placed against its containing block. Relative is mostly used to create the anchor.

## Practice

1. Build an icon button with a notification badge that overhangs its top-right corner by 4px. Confirm the button's size does not change when the badge appears.
2. Centre a 300 × 200 box inside a relative parent using `position: absolute`, `inset: 0` and `margin: auto`, then explain why it works.
3. Create a fixed toast, then wrap the page in `<div style="transform: translateZ(0)">` and observe the change. Explain it using the containing block rules.
4. Make a scrollable table with a sticky header, then add `overflow: hidden` to an outer wrapper and observe what changes.
5. Build a contacts list with sticky letter headings that push each other off screen.

```quiz
Q: A `.tooltip` with `position: absolute; top: 0; left: 0` appears at the top-left of the page instead of next to its button. What is the most likely cause?
- [ ] `top` and `left` only work with `position: fixed`
- [x] No ancestor is positioned, so it uses the initial containing block
- [ ] Absolute elements are always positioned against `<body>`
- [ ] The tooltip needs `display: block`
> An absolute element is positioned against the nearest ancestor that is positioned (or transformed, filtered or contained). With none, it falls back to the initial containing block at the top of the document. Adding `position: relative` to the button's wrapper makes it the anchor.
```

```quiz
Q: A modal uses `position: fixed; inset: 0`, but it only covers one card and scrolls with it. Which ancestor property explains this?
- [ ] `position: relative` on the card
- [ ] `overflow: hidden` on the card
- [x] `transform: translateZ(0)` on the card
- [ ] `display: flex` on the card
> A transform (also filter, perspective, backdrop-filter, contain: paint and similar) makes the ancestor the containing block for fixed descendants. `position: relative` affects absolute descendants only, and overflow would clip the modal but not change what its offsets are measured from.
```

```quiz
Q: `.sidebar { position: sticky; top: 0; }` is a grid item next to a long main column, and it never sticks. What is the best fix?
- [ ] Change it to `position: fixed`
- [ ] Add `z-index: 10`
- [x] Add `align-self: start` so the sidebar is no taller than its content
- [ ] Remove `top: 0`
> Grid items stretch to the row height by default, so the sidebar is as tall as its containing block and has no room to move. With `align-self: start` it keeps its content height and can stick while the row scrolls. Fixed would remove it from the grid, and removing `top` disables sticking entirely.
```

```quiz
Q: What happens to surrounding content when an element gets `position: relative; top: 20px`?
- [x] Nothing moves; the element is drawn 20px lower and its original space stays reserved
- [ ] Content below moves down by 20px
- [ ] The element leaves the flow and content below moves up
- [ ] The element's height increases by 20px
> Relative positioning shifts where the box is painted after layout, so the hole it leaves stays where it was and neighbours are untouched. Leaving the flow is what absolute positioning does.
```

## Quick revision {#quick-revision}

- Positioned element = `position` other than `static`; can use `top/right/bottom/left/inset` and `z-index`.
- Containing block: static/relative/sticky → content box of nearest block container; absolute → padding box of nearest positioned ancestor; fixed → viewport.
- No positioned ancestor → initial containing block (viewport-sized, scrolls with the document).
- `transform`, `perspective`, `filter`, `backdrop-filter`, `contain: layout/paint`, `container-type`, matching `will-change` make an ancestor the containing block for absolute **and** fixed descendants.
- Percent margins and padding (all sides) resolve against the containing block's width.
- `relative`: keeps space, shifts visually; `top` beats `bottom`.
- `absolute`: out of flow, shrink-to-fit width, `inset: 0` stretches, `inset: 0; margin: auto` + size centres, no insets → static position.
- `fixed`: viewport, stacking context, takes no space; use `inset: 0` or `dvh` on mobile; top layer (`<dialog>`, `popover`) escapes everything.
- `sticky`: needs an inset; sticks in nearest ancestor with overflow hidden/auto/scroll; limited to its containing block; stretched flex/grid items cannot stick; `overflow: clip` does not break it.

## Key takeaways {#key-takeaways}

- Every positioning question reduces to two answers: does the element keep its space, and what is its containing block.
- Relative positioning is mainly used to create an anchor; absolute positioning places overlays against that anchor without affecting layout.
- Transforms, filters and containment on an ancestor silently change the containing block of absolute and fixed descendants, a frequent cause of broken modals.
- Fixed elements follow the viewport, take no space and need care on mobile; the top layer is the robust home for modals and popovers.
- Sticky elements need a threshold, the intended scroll container and room inside their containing block.
- Use flow, flexbox and grid for layout, and positioning only for things that genuinely overlay.
