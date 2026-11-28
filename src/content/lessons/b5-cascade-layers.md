---
summary: Cascade layers (`@layer`) let you group CSS into named layers whose order you declare explicitly, so that resets, frameworks, components and overrides stop fighting through specificity. You will learn how layer order is set, how it interacts with specificity and `!important`, and how to structure a real stylesheet with it.
difficulty: intermediate
minutes: 30
objectives:
  - Explain where cascade layers sit in the cascade and why they beat specificity
  - Declare layer order with a statement and predict how unlayered styles compare
  - Predict the reversed order of `!important` declarations across layers
  - Use nested layers, `@import … layer()` and `revert-layer`
  - Design a layer stack for an app that uses a reset, a third-party library and components
---

## Introduction

Large stylesheets mix CSS with very different purposes: a reset that normalises browser defaults, a third-party component library, design-system tokens and base styles, your own components, and one-off utilities. Before 2022 the only ways to make one group reliably beat another were source order (fragile once bundlers and lazy loading get involved), specificity (which escalates) and `!important` (which escalates faster). A library that shipped `.lib-root .button` forced every override to be at least as specific.

**Cascade layers** solve this by adding a step to the cascade that is compared *before* specificity. You put rules into named layers with `@layer`, declare the order of the layers once, and a rule in a later layer beats a rule in an earlier layer regardless of how specific either selector is. Specificity still works as usual, but only between rules in the same layer.

Layers are defined in CSS Cascading and Inheritance Level 5 and have been supported in Chrome and Edge 99, Firefox 97 and Safari 15.4 since early 2022.

## Before you start

- [[b5-cascade]] — the order of cascade steps; layers are step 4, after origin, importance, context and inline styles.
- [[b5-specificity]] — what layers let you stop worrying about.

## Creating layers

There are three ways to put styles in a layer:

```css title="layers.css"
/* 1. A layer block */
@layer components {
  .btn { padding: 0.5rem 1rem; }
}

/* 2. Importing a whole file into a layer (must come before other rules) */
@import url("vendor/library.css") layer(vendor);

/* 3. An anonymous layer: it has no name, so nothing can be added to it later */
@layer {
  .debug * { outline: 1px solid red; }
}
```

Writing a second `@layer components { … }` block later adds more rules to the same layer; it does not create a new one. Rules that are not inside any layer are called **unlayered** styles.

## Layer order

Layers are ordered by when their **name first appears**. Because that can be anywhere, the recommended practice is a **layer statement** at the very top of your CSS that declares all the names in order:

```css title="main.css"
@layer reset, vendor, base, components, utilities;
```

From now on `utilities` beats `components`, which beats `base`, and so on, wherever the blocks themselves appear and in whatever order files load. A later block for `reset` does not move `reset`; its position was fixed by the statement.

For normal (not important) declarations the full order, from lowest to highest priority, is:

1. The first-declared layer (`reset`)
2. … each later layer …
3. The last-declared layer (`utilities`)
4. **Unlayered styles**

Unlayered styles win over all layers. This is deliberate: it lets you adopt layers gradually, and any existing CSS that you have not moved into a layer keeps beating the layered code.

### Layers beat specificity

```css title="beat.css"
@layer base, components;

@layer base {
  #app nav a.link { color: gray; }   /* (1,1,2) */
}
@layer components {
  a { color: teal; }                 /* (0,0,1) */
}
```

A link matching both is teal. The cascade compares layers before specificity, `components` is later than `base`, and the selectors are never compared. This is the core value of layers: a third-party library's over-specific selectors can be placed in an early layer and overridden by your plain class selectors.

## Nested layers

Layers can contain layers. A library can organise itself internally, and you can still put the whole library into one of your layers:

```css title="nested.css"
@layer framework {
  @layer base { h1 { margin: 0; } }
  @layer theme { h1 { color: navy; } }
}

/* The same nested layer can be referenced with a dotted name. */
@layer framework.theme {
  h2 { color: navy; }
}
```

Nested layers are ordered within their parent, and the whole parent sits at its own position in the outer order. Styles directly in `framework` (not in a sub-layer) count as unlayered *relative to* `framework.base` and `framework.theme`, so they beat both — the same rule as at the top level. Importing a file that already uses layers into `layer(vendor)` turns its layers into `vendor.*` sub-layers, which is how layers compose across packages.

## !important reverses the order

Importance reverses layer order, mirroring how it reverses origins. For `!important` declarations, from lowest to highest priority:

1. Unlayered `!important`
2. The last-declared layer's `!important`
3. … earlier layers …
4. The first-declared layer's `!important`

```css title="important-layers.css"
@layer reset, components;

@layer reset {
  [hidden] { display: none !important; }
}
@layer components {
  .card { display: flex !important; }
}
```

A `<div class="card" hidden>` is hidden. Both declarations are important, so the reversed order applies and the earlier `reset` layer wins. The reasoning: an early, foundational layer that marks something important is stating an invariant that later, more specific layers must not break. With normal declarations, later layers override earlier ones; with important ones, earlier layers protect themselves from later ones.

This also means `!important` in an unlayered rule is the *weakest* important declaration, which surprises people migrating existing code.

## Where layers sit in the full cascade

Layers are compared only within one origin and importance level, and after `style` attributes. So:

- A browser default can never beat an author layer, and an author layer can never beat an important user style; origin is decided first.
- A normal `style="…"` attribute beats every normal author rule in any layer.
- Specificity breaks ties only between rules in the same layer, and source order breaks the remaining ties.

## revert-layer

The global keyword `revert-layer` rolls a property back to the value it would have had **from the previous layers**, as if the current layer's declaration did not exist. It is useful when a layer wants to opt out of its own rule for some elements:

```css title="revert-layer.css"
@layer base, components;

@layer base {
  a { color: royalblue; }
}
@layer components {
  a { color: hotpink; }
  .nav a { color: revert-layer; }   /* nav links fall back to royalblue */
}
```

Used in unlayered styles, `revert-layer` behaves like going back to the last layer. Compare it with `revert`, which goes back to the previous *origin* (usually the browser default).

## In real systems

A typical application stylesheet starts like this:

```css title="app.css"
@layer reset, vendor, tokens, base, components, utilities, overrides;

@import url("modern-normalize.css") layer(reset);
@import url("date-picker.css") layer(vendor);
```

The reset is weakest. Vendor CSS sits above it but below your own base and components, so plain class selectors override the library without matching its specificity. Utilities sit near the top so a utility class beats component defaults, matching how utility-first frameworks are meant to work. Tailwind CSS v4 emits its own `theme`, `base`, `components` and `utilities` layers for this reason.

In component frameworks, CSS Modules or CSS-in-JS output can be wrapped in a layer too, giving a clear rule: design-system CSS in one layer, product CSS in a later one.

## Trade-offs

Layers replace specificity hacks with an explicit, documented order, and they make third-party CSS easy to subordinate. Their costs: unlayered CSS beats everything, so one stray unlayered rule (often from a library you forgot to import into a layer) overrides your whole system; the reversed `!important` order is unintuitive; and order is set by first appearance, so a single `@layer components { }` loaded before your statement can silently fix the wrong order. Layers also cannot help with conflicts inside one layer — specificity discipline is still needed there.

## Common mistakes

- **Expecting a layered rule to beat an unlayered one.** It never does for normal declarations.
- **Declaring order by accident.** Put the layer statement first, before any `@import` that names a layer and before any CSS that might use a layer name.
- **Assuming `!important` in a later layer wins.** It loses to `!important` in earlier layers.
- **Forgetting that `@import … layer()` must be at the top.** Like any `@import`, it must come before other rules (only `@charset` and layer statements may precede it).

## Interview perspective

Interviewers ask "how would you stop a third-party library's CSS from fighting yours?" A strong answer: import it into an early layer, keep your own CSS in later layers, and explain that layers are compared before specificity. Follow-ups test the edges: "what about unlayered styles?" (they beat all layers), "what about `!important`?" (reversed, earlier layers win), "how does `revert-layer` differ from `revert`?" (previous layer versus previous origin).

```quiz
Q: With `@layer base, components;`, a rule `#main .title { color: red }` is in `base` and `h1 { color: blue }` is in `components`. What colour is `<h1 class="title">` inside `#main`?
- [ ] Red, because (1,1,0) beats (0,0,1)
- [x] Blue, because the later layer wins before specificity is compared
- [ ] Red, because `base` was declared first
> Layer order is a cascade step that comes before specificity. `components` is later, so its declaration wins and the selectors are never compared.
```

```quiz
Q: An unlayered rule sets `color: green` and a rule in the last-declared layer sets `color: purple`, both normal declarations with equal specificity. Which applies?
- [x] Green
- [ ] Purple
- [ ] Whichever appears later in the file
> For normal declarations, unlayered styles have higher priority than any layer. Source order is not consulted because the layer step already separates them.
```

```quiz
Q: Both `reset` (declared first) and `utilities` (declared last) set `display` with `!important`. Which wins?
- [x] `reset`
- [ ] `utilities`
- [ ] The more specific selector
> Importance reverses layer order, so the earliest layer's important declarations win. Specificity only matters between declarations in the same layer.
```

## Practice

1. Take a stylesheet with a reset, a library and components, write the layer statement, and move each part into its layer. Find any rule whose specificity you can now reduce.
2. Construct an example where an unlayered `!important` loses to a layered `!important`, and explain it.
3. Use `revert-layer` to let links in a footer keep the base link colour while other links use a component colour.

## Quick revision {#quick-revision}

- `@layer name { }`, `@import url() layer(name)`, anonymous `@layer { }`; repeat blocks append.
- Order is by first appearance; declare it with `@layer a, b, c;` at the top.
- Normal: later layer beats earlier; unlayered beats all layers.
- Important: reversed — earlier layer beats later; unlayered important is weakest.
- Layers come after origin, importance and `style` attributes, before specificity and order.
- Nested layers: `parent.child`; direct parent styles beat its sub-layers.
- `revert-layer` → value from previous layers; `revert` → previous origin.
- Supported since 2022 (Chrome 99, Firefox 97, Safari 15.4).

## Key takeaways {#key-takeaways}

- Cascade layers make the priority of whole groups of CSS explicit and independent of specificity.
- Declare the full order once, at the top, so file load order cannot change it.
- Unlayered styles beat layered ones, which helps gradual adoption and causes surprises.
- `!important` reverses layer order so foundational layers can protect invariants.
- Put third-party CSS in an early layer instead of out-specifying it.
