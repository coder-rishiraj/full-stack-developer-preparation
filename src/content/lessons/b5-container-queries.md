---
summary: Container queries let a component change its layout based on the size of the box it sits in, not the size of the whole screen. You will learn how to declare a query container, write `@container` rules and container units, why containment is required, and when to use container queries instead of media queries.
difficulty: intermediate
minutes: 40
objectives:
  - Explain why media queries cannot make a reusable component responsive and what container queries change
  - Declare query containers with `container-type` and `container-name` and write matching `@container` rules
  - Explain why size containment is required and debug a container that collapses to zero width
  - Use container query units such as `cqi` for fluid sizing inside a component
  - Choose between container queries and media queries for a given layout decision
---

## Introduction

Imagine a product card designed in two shapes: a narrow version with the image stacked above the text, and a wide version with the image beside the text. The same card appears in three places on the page: a wide main column, a narrow sidebar, and a three-column grid. With media queries alone you can only ask "how wide is the screen?". On a 1400-pixel screen the media query says "wide", so every card switches to the side-by-side layout, including the one squeezed into a 280-pixel sidebar.

The card does not care about the screen. It cares about how much room *it* has. A **container query** asks exactly that: "how wide is the box I am inside?". The card can then choose its own layout wherever it is placed, and the page around it does not need to know anything about the card's internals.

Container queries shipped in all major engines in 2023 (Chrome and Edge 105, Safari 16, Firefox 110). They are the biggest change to responsive CSS since media queries, because they move responsiveness from the page to the **component**, which matches how modern front ends are built with React, Vue and design-system libraries.

## Before you start

- [[b5-responsive]] — media queries and mobile-first ordering. Container queries use the same ideas at component level.
- [[b5-grid]] and [[b5-flexbox]] — the layouts inside the examples.
- [[b5-box-model]] — "inline size" here means the content-box width in horizontal writing.

## The intuition

A media query is like deciding what to wear by checking the national weather forecast. A container query is looking out of the window of the room you are actually in. The forecast is right for the country on average, and wrong for the person in a basement.

There is one rule the analogy hides: to look out of the window, the room's walls must not depend on what you wear. If the card's layout depended on the container's width, and the container's width depended on the card's layout, the browser could loop forever: wide container, so the card goes side by side, so the content shrinks the container, so the card stacks, so the container grows again. CSS breaks this loop by requiring the container's size to be decided without looking at its contents. That requirement, **containment**, is the one thing you must understand to use container queries without surprises.

## Declaring a container

An element becomes a **query container** when you give it a `container-type`:

```css title="card.css"
.card-slot {
  container-type: inline-size;
}
```

| Value | Queries allowed | What it costs |
|---|---|---|
| `normal` (default) | None for size; still usable for style queries | Nothing |
| `inline-size` | Width (inline axis) | The element's width can no longer depend on its contents |
| `size` | Width and height | Neither width nor height may depend on contents, so it needs an explicit height |

Use `inline-size` almost always. `size` is rarely what you want: a block whose height cannot depend on its contents collapses to zero height unless you give it one.

You can name a container so that rules can target it specifically, and there is a shorthand:

```css title="names.css"
.sidebar { container-type: inline-size; container-name: sidebar; }

/* Same thing with the shorthand: name / type */
.main { container: main / inline-size; }
```

## Writing `@container` rules

The rule looks like a media query, but it tests a container:

```html title="index.html"
<div class="card-slot">
  <article class="card">
    <img src="shoe.jpg" alt="Running shoe">
    <div class="card-body">
      <h3>Trail runner</h3>
      <p>Light, grippy, and waterproof.</p>
    </div>
  </article>
</div>
```

```css title="card.css"
.card-slot { container-type: inline-size; }

.card {
  display: grid;
  gap: 1rem;               /* narrow by default: image above text */
}

@container (width >= 30rem) {
  .card { grid-template-columns: 12rem 1fr; }   /* image beside text */
}

@container sidebar (width < 20rem) {
  .card-body p { display: none; }               /* only in a named sidebar */
}
```

Three rules govern which container a query looks at:

1. **An element never queries itself.** The query is resolved against the nearest *ancestor* that is a query container. That is why the example puts `container-type` on a wrapper, `.card-slot`, and styles `.card` inside it. If you need the outer element itself to restyle, add a wrapper.
2. **Unnamed queries use the nearest suitable ancestor.** A width query skips ancestors with `container-type: normal` and stops at the first `inline-size` or `size` container.
3. **Named queries use the nearest ancestor with that name.** `@container sidebar (…)` skips other containers, which is useful when containers nest.

If no suitable container exists, the condition is false and the rules do not apply. The component falls back to its default (narrow) styles, which is another reason to write components "small-first", the same way you write pages mobile-first.

The feature list is mostly size-related: `width`, `height`, `inline-size`, `block-size`, `aspect-ratio` and `orientation`, with the same range syntax as Media Queries Level 4 (`width >= 30rem`, `20rem < width < 40rem`). You can combine conditions with `and`, `or` and `not`.

## Why containment is required

`container-type: inline-size` applies **inline-size containment**: the browser computes the element's width as if it had no contents. In normal block layout that changes nothing, because a block's width already comes from its parent, not its children. It matters in places where width normally comes from content, which CSS calls **shrink-to-fit** or intrinsic sizing:

- a floated element or `display: inline-block` with no width,
- a flex item with `flex: 0 0 auto` or an auto-width item in a `justify-content: start` row,
- a grid item in an `auto` or `max-content` track,
- an absolutely positioned element with no `width`.

In these situations a container measures its contents as empty and **collapses to zero width**. Everything inside overflows or wraps one word per line. This is the most common container-query bug.

```css title="collapse.css"
.toolbar { display: flex; }

/* Bug: this flex item sizes from its content, which containment hides */
.toolbar .search { container-type: inline-size; }

/* Fix: give it a size that does not depend on content */
.toolbar .search { container-type: inline-size; flex: 1; }
```

The fix is always the same: make sure the container's width comes from outside, for example with `flex: 1`, `width: 100%`, a grid track like `1fr`, or by placing the container on a normal block element. In practice, put `container-type` on layout slots (the main column, the sidebar, a grid cell) rather than on the component's own content-sized wrapper.

Containment also enables **style containment**, which scopes CSS counters and quotes to the container. You rarely notice this.

## Container query units

Inside a container you can size things relative to it, the way `vw` is relative to the viewport.

| Unit | 1 unit equals |
|---|---|
| `cqi` | 1% of the container's inline size (width in horizontal text) |
| `cqb` | 1% of the container's block size |
| `cqw` / `cqh` | 1% of the container's width / height |
| `cqmin` / `cqmax` | The smaller / larger of `cqi` and `cqb` |

The units refer to the nearest ancestor container that has the right type, so `cqb` needs a `size` container to be meaningful. When there is no container, they fall back to the small viewport units (`svw`, `svh` and their relatives).

They are ideal for fluid type inside a component, combined with `clamp()` just as [[b5-fluid-type]] combines `vw` with `rem`:

```css title="units.css"
.card h3 {
  font-size: clamp(1.125rem, 0.9rem + 2cqi, 1.75rem);
}
```

The heading now grows with the card's slot, not with the screen: large in the main column, small in the sidebar, on the same page at the same time.

Prefer `cqi` to `cqw`. It means "inline axis", so it stays correct in vertical writing modes ([[b5-logical-properties]] explains why that matters).

## Style queries and other query types

Size queries are only one kind. **Style queries** test the computed value of a custom property on the container:

```css title="style-query.css"
.card-slot { --variant: featured; }

@container style(--variant: featured) {
  .card { border: 2px solid gold; }
}
```

Every element is a style container by default, so no `container-type` is needed. Current browsers only support custom properties in `style()`, not normal properties like `color`. Support for custom-property style queries arrived in Chromium 111 and Safari 18; check current Firefox support before relying on them. **Scroll-state queries** (`container-type: scroll-state`), which react to things like a sticky header being stuck, are Chromium-only at the time of writing. Treat both as progressive enhancements.

## Worked example: one card, three slots

```html title="page.html"
<main class="layout">
  <section class="feature"><div class="slot">…card…</div></section>
  <aside class="sidebar"><div class="slot">…card…</div></aside>
  <section class="grid">
    <div class="slot">…card…</div>
    <div class="slot">…card…</div>
    <div class="slot">…card…</div>
  </section>
</main>
```

```css title="page.css"
.slot { container-type: inline-size; }

.card { display: grid; gap: 0.75rem; }
.card img { aspect-ratio: 4 / 3; width: 100%; object-fit: cover; }

@container (width >= 28rem) {
  .card { grid-template-columns: 40% 1fr; align-items: start; }
}

@container (width >= 48rem) {
  .card { grid-template-columns: 1fr 1fr; }
  .card h3 { font-size: clamp(1.5rem, 1rem + 2cqi, 2.5rem); }
}

.layout { display: grid; gap: 2rem; }
@media (width >= 64em) {
  .layout { grid-template-columns: minmax(0, 1fr) 18rem; }
}
.grid { display: grid; gap: 1rem; grid-template-columns: repeat(auto-fit, minmax(14rem, 1fr)); }
```

Walk through a 1400-pixel screen. The media query puts the sidebar beside the main column. The feature slot is about 1000 pixels wide, so its card matches both container queries: two equal columns with a large heading. Each grid slot is about 320 pixels, under 28rem, so those cards stay stacked. The sidebar slot is 288 pixels (18rem), so its card stacks too. On a phone, the media query does not match, every slot is roughly screen width, and all cards are stacked or side by side depending only on that width.

Notice the division of labour: the **media query** decides the page skeleton (is there room for a sidebar?), and the **container queries** let each card adapt to whatever slot the skeleton gives it. The card's CSS never mentions the sidebar or the screen. This was reasoned from the specifications, not run in a browser here.

## In real systems

Component libraries use container queries so that one component works in dashboards, modals and side panels without "compact" props. A React `<ProductCard>` no longer needs a `layout="horizontal"` prop passed from every parent; the parent provides a slot and the card decides. Design systems pair container queries with tokens for container breakpoints, and Tailwind v4 includes them as `@container` and `@md:`-style variants in its core ([[b5-tailwind]]).

Before 2023, teams emulated this with `ResizeObserver` in JavaScript ([[b3-resize-observer]]), adding classes when an element crossed a width. That still works and is useful for behaviour changes (rendering a different component, not just styling), but for pure styling the CSS version avoids layout-then-JavaScript-then-layout round trips and flashes of the wrong layout.

## Trade-offs and alternatives

| Need | Best tool |
|---|---|
| Page skeleton: sidebar, nav, overall columns | Media queries |
| Reusable component that appears in slots of different widths | Container queries |
| Column count that adapts with no explicit breakpoint | Grid `auto-fit` + `minmax()` |
| Respond to user preferences or input (`hover`, reduced motion) | Media queries; containers do not know about devices |
| Change behaviour or which component renders | `ResizeObserver` or `matchMedia` in JavaScript |

Costs: containment can collapse content-sized containers, an element needs a wrapper to respond to its own slot, and very deep nesting of containers makes it harder to see which container a query hits. Performance is not a practical concern for normal use; the browser already computes these sizes during layout.

## Common mistakes

> [!MISTAKE] Putting `container-type` on the element you want to restyle
> `.card { container-type: inline-size }` with `@container (…) { .card { … } }` does nothing, because an element cannot query itself. Put the container on the parent or a wrapper.

**Container collapses to zero width.** The container is in a shrink-to-fit context (inline-block, auto-width flex item, absolutely positioned). Give it an externally determined width.

**Using `container-type: size` by default.** Without an explicit height the container collapses vertically. Use `inline-size` unless you really need height queries.

**Expecting container queries to see the viewport.** With no container ancestor the rules never apply. Provide a container, or write the default styles so they work without any query matching.

**Using `vw` inside components.** A `4vw` heading in a sidebar card is sized by the screen, not the card. Use `cqi`.

> [!INTERVIEW] What interviewers listen for
> That you can explain the circular-dependency problem and how containment solves it, and that you place media queries and container queries at different levels (page versus component) rather than treating one as a replacement for the other.

## Interview perspective

**"Container queries versus media queries?"** Media queries test the viewport and user environment; container queries test an ancestor element's size. Use media queries for the page shell and preferences, container queries for reusable components.

**"Why can't an element query its own width?"** Its layout could change its width, which would change the query result, creating a loop. CSS requires the container's size to be computed without its contents (size containment), and queries resolve against ancestors.

**"A container shows everything squashed to nothing. Why?"** It is in an intrinsically sized context and inline-size containment made its contents count as empty. Give it a definite or stretch width.

**Follow-up**: "How did you do this before container queries?" `ResizeObserver` adding classes, or passing layout props down from parents. Both couple the component to its surroundings or to JavaScript.

## Practice

1. Build a card with three container breakpoints and place it in a 250px, 500px and 900px slot on one page.
2. Reproduce the zero-width bug with an inline-block container, then fix it two different ways.
3. Replace a `vw`-based heading in a component with a `cqi`-based `clamp()` and compare it in a narrow and a wide slot.
4. Rewrite a component that takes a `compact` prop so the prop is no longer needed.

```quiz
Q: You write `.card { container-type: inline-size; }` and `@container (width > 30rem) { .card { display: flex; } }`. The card never becomes flex. Why?
- [ ] `@container` only works with `container-type: size`
- [x] An element cannot query itself; the query looks for a container among `.card`'s ancestors
- [ ] `display` cannot be changed inside `@container`
> Queries resolve against the nearest ancestor container, never the element itself, which avoids a circular dependency. Move `container-type` to a wrapper. `inline-size` is the correct type for width queries, and any property can be set inside the rule.
```

```quiz
Q: A flex item with auto width is given `container-type: inline-size` and suddenly shrinks to zero width. What is happening?
- [ ] Flex items cannot be query containers
- [ ] The browser hides containers until a query matches
- [x] Inline-size containment makes its contents count as empty, so its content-based width becomes zero
> The item's width came from its content. Containment tells the browser to size it as if it were empty. Give it a width that comes from outside, such as `flex: 1`. Flex items can be containers.
```

```quiz
Q: Which unit should size a heading inside a card so it scales with the card's slot?
- [ ] `vw`
- [ ] `em`
- [x] `cqi`
> `cqi` is 1% of the nearest container's inline size. `vw` follows the viewport, so the same card would have the same heading size in a sidebar and in the main column. `em` follows font size, not available space.
```

## Quick revision {#quick-revision}

- Container queries test an ancestor element's size; media queries test the viewport. Baseline in all engines since 2023 (Chrome 105, Safari 16, Firefox 110).
- Declare: `container-type: inline-size` (width) or `size` (both axes; needs explicit height). Name with `container-name` or `container: name / inline-size`.
- `@container [name] (width >= 30rem) { … }`; same range syntax as media queries.
- An element never queries itself; queries resolve to the nearest suitable ancestor (or nearest with that name). No container means the rule does not apply.
- Containment: the container is sized as if empty, so containers in shrink-to-fit contexts collapse to zero. Fix with an external width.
- Units: `cqi`, `cqb`, `cqw`, `cqh`, `cqmin`, `cqmax`; fall back to small viewport units without a container. Prefer `cqi`.
- Style queries `@container style(--x: y)` work on custom properties only (Chromium 111+, Safari 18+); scroll-state queries are Chromium-only.
- Media queries for the page skeleton and preferences, container queries for components.

## Key takeaways {#key-takeaways}

- A reusable component should respond to the space it is given, which only a container query can measure.
- Put `container-type: inline-size` on a layout slot or wrapper, and style the component inside it.
- Containment breaks the circular dependency between a container's size and its contents, and is why content-sized containers collapse.
- Write component styles narrow-first so they still work when no query matches.
- Use `cqi` inside components where you would use `vw` at page level.
- Container queries complement media queries; they do not replace them.
