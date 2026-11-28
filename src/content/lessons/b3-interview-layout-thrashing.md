---
summary: Layout thrashing happens when JavaScript alternates between changing the page and reading its geometry, forcing the browser to recalculate layout again and again inside one task. You will learn why the browser has to do this, how to spot it in the Performance panel, and the patterns — batching, rAF, transforms, observers — that remove it.
difficulty: intermediate
minutes: 35
objectives:
  - Explain forced synchronous layout and why reading geometry after a style write triggers it
  - Identify the DOM properties and methods that force layout
  - Detect layout thrashing in the DevTools Performance panel
  - Fix thrashing by separating reads from writes, using requestAnimationFrame, transforms and observers
  - Explain the remaining cost of layout even without thrashing, and how containment reduces it
---

## Introduction

A product grid needs every card to be as tall as the tallest card in its row. A developer writes a loop: for each card, read its height, compare, set a new height. With twelve cards it is fine. With six hundred cards on a low-end phone the page freezes for a second when filters change.

The loop is not doing much JavaScript. The time goes to **layout** — the browser step that computes the size and position of every box — and the loop forces the browser to run layout hundreds of times instead of once. That pattern is called **layout thrashing**, and its building block is a **forced synchronous layout** (also called a forced reflow).

It is one of the most common causes of slow interactions and janky animations, it is easy to introduce in framework code without noticing, and it is a favourite interview topic because explaining it requires knowing how the rendering pipeline actually works.

## Before you start

- **The rendering pipeline** — style → layout → paint → composite. See [[b3-layout]], [[b3-paint]] and [[b3-compositing]].
- **Reflow and repaint** — what triggers each. See [[b3-reflow-repaint]] and [[b3-interview-reflow-repaint]].
- **requestAnimationFrame** — runs right before the rendering step. See [[b3-raf]] and [[b3-interview-debounce-raf]].

## The intuition

Imagine an architect who redraws the whole floor plan only when someone asks a question about it. You can move ten walls and ask nothing — one redraw, at the end. But if you move a wall and ask "how wide is the kitchen now?", then move another wall and ask again, the architect must redraw before every answer, because an answer based on the old plan would be wrong. Layout thrashing is asking after every change.

## Why the browser lays out lazily

When your code changes a style — `el.style.width = '200px'`, adding a class, inserting a node — the browser does not recompute layout immediately. It marks the affected part of the layout tree as **dirty** and carries on. Normally the next rendering step (after the current task, before painting a frame) computes style and layout once for all accumulated changes. This laziness is what makes many DOM writes in a row cheap.

The laziness has to end when your code *asks* for a geometric fact. Properties such as `offsetHeight` or methods such as `getBoundingClientRect()` must return the correct, up-to-date value, so if layout is dirty the browser stops your JavaScript, recalculates style and layout **synchronously**, and then returns. That is a **forced synchronous layout**.

One forced layout per task is usually harmless — you needed the number. The problem is a loop that does *write, read, write, read*: every write dirties layout and every read forces a fresh calculation.

```mermaid title="Interleaved reads and writes in one task"
sequenceDiagram
  participant JS as Your loop
  participant L as Layout engine
  JS->>L: write: card1.style.height
  JS->>L: read: card2.offsetHeight
  L-->>JS: forced layout, then value
  JS->>L: write: card2.style.height
  JS->>L: read: card3.offsetHeight
  L-->>JS: forced layout again
  Note over JS,L: one full layout per iteration
```

### What forces layout

Anything that needs computed geometry or computed styles. The common ones:

| Category | Examples |
|---|---|
| Element box metrics | `offsetTop/Left/Width/Height`, `clientWidth/Height`, `scrollWidth/Height`, `scrollTop` (read) |
| Methods | `getBoundingClientRect()`, `getClientRects()`, `scrollIntoView()`, `focus()` (may scroll) |
| Window | `innerWidth/innerHeight` in some cases, `scrollX/scrollY`, `getComputedStyle()` values that depend on layout |
| Text | `innerText` (depends on rendering), `Range.getBoundingClientRect()` |

`getComputedStyle()` forces at least a style recalculation, and a layout too if you read a layout-dependent value such as `width`. Writing `scrollTop` also flushes layout to know where to scroll to. The exact list varies by engine; the safe rule is "any read that returns pixels or depends on rendering may force layout".

## A measurable model

You cannot count layouts in Node, but you can model the rule — writes mark layout dirty, reads while dirty force a layout — and see how the order of operations changes the count:

```js title="thrash-model.js"
// A toy model of the browser's layout cache: writes mark layout dirty,
// and reading a geometry property while dirty forces a synchronous layout.
class FakeDocument {
  layouts = 0;
  dirty = false;
  createBox() {
    const doc = this;
    let width = 100;
    return {
      get offsetWidth() {
        if (doc.dirty) { doc.layouts++; doc.dirty = false; } // forced layout
        return width;
      },
      setWidth(px) { width = px; doc.dirty = true; },
    };
  }
}

function thrash(doc, boxes) {
  for (const box of boxes) {
    const w = box.offsetWidth;        // read
    box.setWidth(w + 10);             // write -> next read must re-layout
  }
}

function batched(doc, boxes) {
  const widths = boxes.map((b) => b.offsetWidth);  // all reads first
  boxes.forEach((b, i) => b.setWidth(widths[i] + 10)); // then all writes
}

for (const [name, fn] of [['interleaved', thrash], ['batched', batched]]) {
  const doc = new FakeDocument();
  const boxes = Array.from({ length: 100 }, () => doc.createBox());
  doc.dirty = true;                   // something changed before we started
  fn(doc, boxes);
  console.log(`${name}: ${doc.layouts} forced layout(s) for 100 boxes`);
}
```

```output
interleaved: 100 forced layout(s) for 100 boxes
batched: 1 forced layout(s) for 100 boxes
```

Both functions do the same work and leave every box 10 px wider. The interleaved loop triggers one layout per box. The batched version reads everything first — one layout, then the cache is clean — and then writes everything; the final writes are laid out once in the normal rendering step. In a real browser each forced layout may cost from microseconds to tens of milliseconds depending on how much of the page is dirty, so the difference between 1 and 100 can be the difference between smooth and frozen.

## Detecting it

The DevTools **Performance** panel ([[b3-devtools-performance]]) shows it directly. Record the slow interaction and look at the main-thread flame chart:

- Purple **Layout** blocks *inside* a JavaScript call stack, rather than after it, are forced layouts. Repeated thin purple slivers under one function are thrashing.
- DevTools marks them with a red triangle and a warning such as "Forced reflow is a likely performance bottleneck", with a link to the line of JavaScript that read the property.
- The summary for the task shows how much time went to "Rendering" versus "Scripting".

Long tasks caused this way hurt Interaction to Next Paint (INP) when they run in event handlers, and cause dropped frames when they run during scroll or animation ([[b3-interview-core-web-vitals]]).

## Fixing it

### 1. Separate reads from writes

The first fix is the one the model shows: do all reads, then all writes. For the equal-height grid:

```js title="equal-heights.js (browser, not run here)"
function equaliseRow(cards) {
  for (const card of cards) card.style.height = '';           // writes: reset
  const heights = cards.map((card) => card.offsetHeight);     // reads: one layout
  const max = Math.max(...heights);
  for (const card of cards) card.style.height = `${max}px`;   // writes: no reads after
}
```

There is still exactly one forced layout — the reads need the reset heights — but not one per card. (In this particular case CSS Grid or Flexbox with `align-items: stretch` removes the JavaScript entirely, which is the best fix of all.)

### 2. Schedule writes into requestAnimationFrame

When reads and writes come from different parts of the code — different components, different event handlers — you cannot easily reorder them by hand. A common discipline is: **read in the event handler, write in rAF**. rAF callbacks run just before the browser's own style and layout, so writes there are laid out once, with no forced layout. Libraries like `fastdom` formalise this as a queue of reads that run first and a queue of writes that run after them in the same frame.

Be careful with reads *inside* rAF: if an earlier rAF callback wrote, a read in a later one forces layout again. Keep rAF callbacks write-only where possible.

### 3. Animate properties that skip layout

`transform` and `opacity` changes do not affect layout; on most elements the compositor can apply them without re-running layout or even paint ([[b3-compositing]]). Moving an element with `transform: translateX()` instead of `left` removes the layout cost from every frame of an animation. Reading `getBoundingClientRect()` after a transform change still has to be correct, so it is not free, but it avoids reflowing the rest of the page.

### 4. Let observers measure for you

Many reads exist only to react to size or visibility. **`ResizeObserver`** ([[b3-resize-observer]]) delivers element sizes after layout has already happened, as part of the rendering step, so reading them does not force an extra layout. **`IntersectionObserver`** ([[b3-intersection-observer]]) reports visibility without scroll handlers calling `getBoundingClientRect()` on every event.

### 5. Make layout cheaper when it does run

Even one layout can be expensive on a huge DOM. **CSS containment** (`contain: layout` or `contain: content`) tells the browser that changes inside an element cannot affect layout outside it, so a dirty subtree does not force the whole page to be laid out. `content-visibility: auto` ([[b3-content-visibility]]) skips layout and paint for off-screen sections entirely.

## In real systems

Framework code thrashes in less obvious ways. A React component that reads `ref.current.getBoundingClientRect()` in `useLayoutEffect` after its siblings have written styles in theirs forces layout once per component; a list of 500 such components thrashes even though each component's code looks innocent. Tooltip and popover libraries (Floating UI, Popper) measure the anchor and the floating element, so they batch measurements and position with `transform`. Virtualised lists cache measured row heights so scrolling does not re-measure every row. Third-party scripts — ad slots measuring visibility, analytics reading `scrollTop` — are another frequent source.

## Common mistakes

- **Reading inside a write loop.** Even `i < list.offsetHeight / rowHeight` in a loop condition reads on every iteration.
- **Assuming `getComputedStyle` is free.** It flushes style, and layout for geometric values.
- **Fixing with `setTimeout`.** Splitting the loop across timers spreads the cost but still does N layouts, now across N tasks with N frames of visual churn.
- **Animating `top`, `left`, `width` or `height` in JavaScript.** Each frame relayouts; use `transform`.
- **Blaming JavaScript time.** The flame chart shows the function as slow, but the purple Layout blocks inside it are where the time actually went.

## Interview perspective

**"What is layout thrashing?"** Alternating DOM writes and geometry reads within one task, so every read forces a synchronous layout of the dirty tree. Explain *why*: the browser lays out lazily, but reads must return correct values.

**"How would you find it?"** Performance panel: Layout blocks inside script stacks, the forced-reflow warning, and the linked source line.

**"How do you fix it?"** Batch reads before writes; read in handlers and write in rAF; animate `transform`/`opacity`; replace manual measuring with `ResizeObserver`/`IntersectionObserver`; use CSS layout instead of JS measurement; reduce layout scope with containment.

**Follow-up: "Does reading `offsetHeight` always cause a layout?"** No — only when layout is dirty. Two reads in a row with no write between them cost one layout at most. That is exactly why batching works.

## Practice

1. Change `thrash-model.js` so the interleaved loop writes every *other* box. Predict the layout count before running it.
2. Find a component in a project you know that calls `getBoundingClientRect` in a loop or in many sibling effects; sketch how to batch it.
3. Rewrite a `left`-based slide-in animation with `transform` and explain which pipeline stages each version runs per frame.

```quiz
Q: Why does reading `el.offsetHeight` right after setting `el.style.padding` cost more than reading it twice in a row?
- [ ] offsetHeight always triggers a network request
- [x] The padding write marks layout dirty, so the read must run layout synchronously to return a correct value
- [ ] Writes are queued as microtasks
- [ ] offsetHeight rounds to integers
> Reads must return up-to-date geometry. With no pending write, the second read uses the existing layout. After a write the browser has no correct value until it recalculates, so it does it immediately, blocking JavaScript.
```

```quiz
Q: Which change removes per-frame layout from a JavaScript-driven slide animation?
- [ ] Changing `left` in a setTimeout loop instead of rAF
- [ ] Reading getBoundingClientRect before each write
- [x] Animating `transform: translateX()` instead of `left`
- [ ] Adding `will-change: left`
> `transform` does not affect layout, so frames can skip layout (and often paint). Changing the timer does not change what each frame costs, extra reads add forced layouts, and `will-change: left` still relayouts when `left` changes.
```

## Quick revision {#quick-revision}

- Browser lays out lazily: writes mark layout dirty; the rendering step lays out once.
- Reading geometry (`offset*`, `client*`, `scroll*`, `getBoundingClientRect`, layout values of `getComputedStyle`, `innerText`) while dirty forces **synchronous layout**.
- Thrashing = write/read/write/read in one task → one layout per iteration.
- Detect: Performance panel, purple Layout inside JS stacks, "Forced reflow" warning with source link.
- Fix: batch reads then writes; read in handlers, write in rAF (fastdom pattern); animate `transform`/`opacity`; `ResizeObserver`/`IntersectionObserver`; CSS layout instead of measuring; `contain` and `content-visibility` to shrink layout scope.
- A read with no pending write is cheap.

## Key takeaways {#key-takeaways}

- Layout thrashing is caused by the order of DOM operations, not by how many there are.
- The browser must lay out before answering a geometry question, because a stale answer would be wrong.
- Grouping reads before writes turns N layouts into one.
- rAF is the natural place for writes because the browser lays out right after it.
- Observers and CSS often remove the need to measure at all.
