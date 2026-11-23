---
summary: "`display: none`, `visibility: hidden` and `opacity: 0` all make an element invisible, but they differ in whether it takes up space, whether it can be clicked or focused, whether screen readers announce it, and how much rendering work it costs. You will learn exactly what each one does to the rendering pipeline so you can pick the right one."
difficulty: beginner
minutes: 30
objectives:
  - Explain how display none, visibility hidden and opacity 0 differ in layout, painting, interaction and accessibility
  - Predict whether a hidden element's children can make themselves visible again
  - Choose the right hiding technique for modals, tabs, animations and screen-reader-only text
  - Explain what each technique costs when it is toggled on and off
  - Animate an element in and out without losing the hidden-state behaviour you need
---

## Introduction

"Hide this element" sounds like a single request, but a browser can honour it in several different ways. It can pretend the element does not exist at all, so the page closes up around it. It can keep a hole of exactly the right size where the element was. Or it can draw the element fully transparent, so it is still there — clickable, focusable, announced by screen readers — but nobody can see it.

Those are the effects of `display: none`, `visibility: hidden` and `opacity: 0`. Picking the wrong one causes real bugs: a layout that jumps when a panel opens, an invisible button that still swallows clicks, a "hidden" menu that keyboard users tab into, or a screen reader that reads out content the designer thought was gone. This lesson explains each property in terms of the rendering pipeline from [[b3-critical-rendering-path]], so you can predict the behaviour instead of memorising a table.

## Before you start

- **The render tree** — that the browser builds a tree of rendered boxes from the DOM and computed styles, and skips some nodes. See [[b3-render-tree]].
- **Layout and paint** — layout decides positions and sizes, paint fills in pixels. See [[b3-layout]] and [[b3-paint]].
- **The accessibility tree** — the structure assistive technology reads. See [[b3-accessibility-tree]].

## The intuition

Imagine a row of seats in a theatre. `display: none` is removing a seat from the floor plan: the seats on either side slide together and nobody would know it was there. `visibility: hidden` is leaving the seat in place but empty: the gap is visible, and nobody can sit in it. `opacity: 0` is a seat made of perfectly clear glass: it is there, it takes up room, and if you walk into it you will bump into it — you just cannot see it.

## What each property does

### `display: none`

An element with `display: none` **generates no box**. It is not in the render tree, so layout ignores it, nothing is painted for it, and the elements around it are positioned as if it were not in the document. The DOM node is still there — JavaScript can find it, read its attributes and change its contents — but nothing about it is rendered.

The effect applies to the **whole subtree**. Because the browser never creates boxes below a `display: none` element, a child cannot opt back in: setting `display: block` on a child of a hidden parent does nothing visible.

There are consequences beyond appearance. The element cannot be clicked, cannot receive focus, and is removed from the accessibility tree, so screen readers do not announce it. Layout queries return empty results: `getBoundingClientRect()` gives a rectangle of zeros, `offsetWidth` and `offsetHeight` are `0`, and `offsetParent` is `null`.

### `visibility: hidden`

An element with `visibility: hidden` **keeps its box**. It is in the render tree and is laid out normally, so it occupies exactly the space it would if it were visible. The browser just skips painting it. It cannot be clicked (pointer events pass through to whatever is behind), cannot be focused, and is removed from the accessibility tree.

Unlike `display`, `visibility` is an **inherited** property. A child of a hidden element inherits `hidden`, but it can override that with `visibility: visible` and appear inside its invisible parent. That is sometimes useful — showing one item from an otherwise hidden row — and sometimes a surprise.

`visibility: collapse` exists as well. On table rows, columns and their groups it removes the row or column without recalculating the rest of the table's column widths; on most other elements it behaves like `hidden`.

### `opacity: 0`

`opacity: 0` hides nothing in the browser's model. The element is laid out, painted (in effect, at zero alpha), receives clicks, can be focused, and stays in the accessibility tree. Only the compositing step makes it invisible. This is why fading elements out with `opacity` alone leaves invisible buttons on the page.

### Side by side

| Behaviour | `display: none` | `visibility: hidden` | `opacity: 0` |
|---|---|---|---|
| In render tree / laid out | No | Yes | Yes |
| Takes up space | No | Yes | Yes |
| Painted | No | No | Yes (transparent) |
| Receives clicks | No | No | **Yes** |
| Keyboard focusable | No | No | **Yes** |
| In accessibility tree | No | No | Yes |
| Child can reappear | No | Yes (`visibility: visible`) | No (opacity multiplies down) |
| Toggling it causes | Layout + paint | Paint only | Composite only (often) |
| Animatable | Discretely, with `transition-behavior: allow-discrete` | Discretely | Smoothly |

## How it works internally

The difference in cost follows from which pipeline stage each property touches.

Toggling `display` between `none` and `block` changes which boxes exist. The browser must recalculate styles for the subtree, create or destroy render objects, and run **layout** for the affected region — and because the element's size appears or disappears, its siblings and ancestors may move too. Then it repaints. For a large subtree, showing it can be the most expensive thing that happens in a frame.

Toggling `visibility` changes nothing about geometry. Styles are recalculated and the region is **repainted**, but layout does not need to run.

Changing `opacity` usually does not even need a repaint. If the element is on its own compositor layer (browsers promote elements with active opacity animations), the compositor changes the layer's alpha on the GPU, often on the compositor thread so it stays smooth even while the main thread is busy. See [[b3-transform-opacity-compositing]].

The `hidden` HTML attribute is not a separate mechanism: the user-agent stylesheet maps `[hidden]` to `display: none`. That has a catch. Any author rule that sets `display` on the element — `.card { display: flex }` — beats the user-agent rule, and the "hidden" element appears. Many CSS resets add `[hidden] { display: none !important; }` for this reason. The newer `hidden="until-found"` keeps content hidden but lets the browser's find-in-page and fragment links reveal it; it is implemented with `content-visibility: hidden` rather than `display: none` ([[b3-content-visibility]]).

## Worked example

Here is a page with three boxes in a row, each hidden in a different way. Open it in the preview and try clicking where each box was, and pressing Tab.

```html title="hide.html"
<style>
  .row { display: flex; gap: 8px; }
  .box { width: 80px; height: 40px; background: steelblue; color: white; }
  .gone { display: none; }
  .empty { visibility: hidden; }
  .clear { opacity: 0; }
</style>
<div class="row">
  <button class="box gone" onclick="log('gone')">A</button>
  <button class="box empty" onclick="log('empty')">B</button>
  <button class="box clear" onclick="log('clear')">C</button>
  <button class="box">D</button>
</div>
<script>
  function log(name) { console.log('clicked', name); }
  for (const b of document.querySelectorAll('.box')) {
    const r = b.getBoundingClientRect();
    console.log(b.textContent, Math.round(r.width), Math.round(r.x));
  }
</script>
```

```output
A 0 0
B 80 8
C 80 96
D 80 184
```

This is browser behaviour and was not run here; the numbers assume the default 8-pixel body margin. Button A has no box, so it measures zero and the row starts with B. B and C each keep their 80-pixel slot, which is why D sits at x = 184. Clicking where B was does nothing; clicking where C was logs `clicked clear`. Pressing Tab skips A and B but stops on the invisible C — a real accessibility bug if C were a menu item nobody can see.

## Animating in and out

`opacity` animates smoothly, `visibility` and `display` do not have in-between values. For years the standard pattern combined them: fade `opacity` to `0`, and switch `visibility` to `hidden` only at the end, so the element stops receiving clicks and focus once it is invisible. A `visibility` transition flips at the end of the duration when going to `hidden`, and at the start when going to `visible`, which is exactly what this needs.

```css title="fade.css"
.menu {
  opacity: 1;
  visibility: visible;
  transition: opacity 200ms, visibility 200ms;
}
.menu.closed {
  opacity: 0;
  visibility: hidden; /* applied after the fade, so the menu cannot be clicked */
}
```

Newer browsers can animate `display` itself. With `transition-behavior: allow-discrete` (Chrome 117, Safari 17.4, Firefox 129), the switch to `display: none` is delayed until the end of the transition, and the `@starting-style` rule supplies the starting values for an element that has just been shown. That makes it possible to fade an element out and remove it from layout without JavaScript timers.

## In real systems

Component libraries choose deliberately. Closed modals and inactive tab panels usually use `display: none` (or the `hidden` attribute), because their content should not be focusable or announced. Dropdown menus that animate use `opacity` plus `visibility`. Tooltips that must be measured before they are shown use `visibility: hidden` briefly, because `display: none` elements have no size to measure.

Screen-reader-only text — a "Skip to content" link, an icon button's label — needs the opposite of all three: invisible to sighted users but present in the accessibility tree. None of these properties does that. The standard "visually hidden" pattern clips the element to a 1-pixel box instead:

```css title="sr-only.css"
.sr-only {
  position: absolute;
  width: 1px;
  height: 1px;
  padding: 0;
  margin: -1px;
  overflow: hidden;
  clip-path: inset(50%);
  white-space: nowrap;
  border: 0;
}
```

## Trade-offs and alternatives

`display: none` is the cheapest while hidden — no layout, no paint — but the most expensive to show, because the whole subtree must be styled and laid out. `visibility: hidden` costs layout space and layout work while hidden, but showing it is only a repaint, and it can be measured. `opacity: 0` is the cheapest to animate but the most dangerous to leave on, because the element is still interactive. For very large sections that are off screen rather than hidden, [[b3-content-visibility]] skips rendering work while keeping the content findable and accessible.

Removing the element from the DOM is a fourth option. It frees memory and event listeners, but loses state (scroll position, form input) and costs DOM creation when it returns. Frameworks expose both choices — React's conditional rendering removes nodes, while toggling a `hidden` prop keeps them.

## Common mistakes

> [!MISTAKE] Fading out with opacity and forgetting interaction
> An `opacity: 0` overlay still covers the page and captures clicks, and its links are still in the Tab order. Add `visibility: hidden` (or `pointer-events: none` plus `inert`) once it is invisible.

**Expecting a child to escape `display: none`.** No descendant can render inside a parent that has no box. Use `visibility` on the parent if a child must stay visible, or restructure.

**Measuring a `display: none` element.** `getBoundingClientRect()` returns zeros. To measure before showing, use `visibility: hidden` (or position it off screen), measure, then show.

**Relying on `hidden` while a class sets `display`.** An author `display` rule overrides the user-agent `[hidden]` rule. Add `[hidden] { display: none !important; }` to your base styles.

**Hiding off-screen content with `display: none` to "speed up the page".** The page does less layout, but the content disappears from find-in-page, accessibility tools and search-engine rendering. Use `content-visibility: auto` for that goal.

**Assuming hidden images are not downloaded.** An `<img>` inside a `display: none` container is still fetched by default. Use `loading="lazy"` if it should wait — lazy images that are not rendered are not loaded ([[b3-lazy-loading-images]]).

## Interview perspective

**"What is the difference between `display: none` and `visibility: hidden`?"** The core answer is about the render tree and layout: `display: none` creates no box and takes no space; `visibility: hidden` is laid out and takes space but is not painted. Strong answers add the inheritance difference (children can override `visibility`), the accessibility effect (both remove the element from the accessibility tree), and the cost of toggling (layout versus repaint).

**"Where does `opacity: 0` fit?"** It is still painted, clickable, focusable and announced. It is the right tool for animation but must be paired with something that removes interaction.

> [!INTERVIEW] Follow-up: how would you hide text visually but keep it for screen readers?
> None of the three properties does that. Describe the visually-hidden clipping pattern, and explain why `display: none` and `visibility: hidden` fail (both remove it from the accessibility tree).

## Practice

1. A dropdown fades out with `opacity` only. Users report that clicking just below the closed menu opens a random page. Explain why and fix it with CSS alone.
2. Write a small page where a row is `visibility: hidden` but one cell in it stays visible. Then try the same with `display: none` and explain the difference.
3. For a tab component with five large panels, argue for `display: none`, `visibility: hidden` or removing inactive panels from the DOM, considering performance, form state and accessibility.

```quiz
Q: An element has `visibility: hidden`. Its child sets `visibility: visible`. What does the user see?
- [ ] Nothing; the parent hides the whole subtree
- [x] The child, in the position it would normally occupy inside the invisible parent
- [ ] The child, moved to where the parent's siblings are
- [ ] The parent and the child
> `visibility` is inherited, but a child can override it, and because the parent is still laid out the child keeps its normal position. The first answer describes `display: none`, whose subtree generates no boxes at all.
```

```quiz
Q: Which hiding technique leaves an element able to receive clicks and keyboard focus?
- [ ] `display: none`
- [ ] `visibility: hidden`
- [x] `opacity: 0`
- [ ] The `hidden` attribute
> `opacity` only affects compositing, so the element is still hit-tested and focusable. `display: none` and the `hidden` attribute (which maps to it) remove the box; `visibility: hidden` keeps the box but makes it non-interactive.
```

```quiz
Q: Which change is usually cheapest for the browser to apply every frame of an animation?
- [ ] Toggling `display`
- [ ] Toggling `visibility`
- [x] Changing `opacity`
- [ ] Changing `width`
> An opacity change can often be applied by the compositor without layout or paint. `visibility` needs a repaint; `display` and `width` change geometry and need layout.
```

## Quick revision {#quick-revision}

- `display: none`: no box, not in render tree, no space, no paint, not clickable/focusable, removed from accessibility tree; whole subtree, children cannot override; measures as zero.
- `visibility: hidden`: box kept and laid out, takes space, not painted, not clickable/focusable, removed from accessibility tree; inherited, children can set `visible`.
- `opacity: 0`: laid out and painted transparent; still clickable, focusable, announced.
- Toggle cost: `display` → style + layout + paint; `visibility` → paint; `opacity` → often composite only.
- `[hidden]` = UA `display: none`; author `display` rules override it.
- Animate out: `opacity` + `visibility` transition, or `transition-behavior: allow-discrete` + `@starting-style` for `display`.
- Screen-reader-only text: clipping pattern, not any of the three.

## Key takeaways {#key-takeaways}

- The three properties affect different pipeline stages: render tree, paint, and compositing.
- `display: none` removes space and the entire subtree; `visibility: hidden` keeps space and can be overridden by children.
- `opacity: 0` hides only visually; pair it with something that removes interaction.
- Both `display: none` and `visibility: hidden` hide content from assistive technology.
- Choose by need: no space and no interaction (`display`), keep space or measure (`visibility`), animate (`opacity`).
