---
summary: Specificity is the score the cascade uses to choose between conflicting rules from the same origin and layer. You will learn to calculate it exactly, use `:is()` and `:where()` to raise or zero it on purpose, and understand what the relational `:has()` selector adds.
difficulty: beginner
minutes: 40
objectives:
  - Calculate the specificity of any selector as an (A, B, C) triple and compare two selectors
  - Explain where specificity sits in the cascade and why inherited values never take part
  - Choose between `:is()` and `:where()` to control the specificity of grouped selectors
  - Use `:has()` to style an element based on its descendants or siblings, and state its specificity
  - Design low-specificity component CSS that stays easy to override
---

## Introduction

Two rules both match a button. One says `.btn { color: blue; }`, the other says `.nav .btn { color: white; }`. Both come from your own stylesheet, neither is `!important`, and neither is in a cascade layer. The browser picks white, and it would pick white even if the blue rule came later in the file. The reason is **specificity**: a score computed from the selector alone that measures how precisely it targets an element. More precise selectors win.

Specificity exists because the cascade needs a deterministic way to resolve conflicts, and "the more targeted rule probably expresses the more specific intention" is a reasonable default. It lets you write broad defaults (`a { color: … }`) and narrower exceptions (`.footer a { color: … }`) without caring which is written first.

Specificity is also the main source of CSS pain in large codebases. A selector that is more specific than it needs to be is hard to override, which leads to even more specific selectors, IDs and `!important`. Understanding exactly how the score is calculated is the first step to keeping it low on purpose. This lesson covers the calculation, the two functional pseudo-classes designed to control it — `:is()` and `:where()` — and the relational pseudo-class `:has()`.

## Before you start

- [[b5-cascade]] — specificity is one step of the cascade. You need to know that origin, importance, inline styles and layers are compared before it, and source order after it.
- Basic selectors — type (`p`), class (`.card`), ID (`#main`), attribute (`[type="email"]`), pseudo-classes (`:hover`) and combinators (space, `>`, `+`, `~`). See [[b3-dom-selecting]] for the same selectors used from JavaScript.

## The intuition

Think of specificity as a three-digit score where each digit is a separate column that never carries into the next: hundreds for IDs, tens for classes, units for element names. A selector with one ID beats a selector with fifty classes, the way 1-0-0 is greater than 0-50-0 when you compare column by column from the left. You only look at the second column if the first ties, and the third only if the first two tie.

The analogy stops working in one place: there is no carrying. Eleven classes do not "become" an ID. Old blog posts that describe specificity as a base-10 number added together (ID = 100, class = 10) are wrong for exactly this reason.

## Where specificity sits in the cascade

Specificity only compares declarations that are already tied on every earlier cascade step: the same origin and importance, the same shadow-tree context, neither from a `style` attribute, and the same cascade layer. If two rules are in different layers, the layer order decides and specificity is never consulted; see [[b5-cascade-layers]]. If specificity ties too, the later declaration wins.

Specificity also only compares rules that **match the element**. A value inherited from a parent is not in the comparison at all, so `#app .page p { color: navy }` does nothing to stop `a { color: red }` from colouring a link inside that paragraph. The [[b5-inheritance]] section of the cascade lesson explains why.

## Specificity calculation {#b5-specificity-math}

**Specificity** is a triple of counts, usually written (A, B, C), computed from a selector:

- **A** — the number of **ID selectors** (`#main`).
- **B** — the number of **class selectors** (`.card`), **attribute selectors** (`[href]`, `[type="text"]`) and **pseudo-classes** (`:hover`, `:focus-visible`, `:nth-child(2)`, `:checked`).
- **C** — the number of **type selectors** (`div`, `button`) and **pseudo-elements** (`::before`, `::placeholder`).

Some parts of a selector count for nothing: the universal selector `*`, combinators (space, `>`, `+`, `~`), and the nesting selector `&` itself. `:where()` always counts zero, and `:is()`, `:not()` and `:has()` count as their most specific argument, as explained in the next two sections.

To compare two selectors, compare A first; the larger A wins. If A ties, compare B, then C. If all three tie, the cascade falls through to source order.

### Working through examples

| Selector | A | B | C | Written |
|---|---|---|---|---|
| `p` | 0 | 0 | 1 | (0,0,1) |
| `ul li` | 0 | 0 | 2 | (0,0,2) |
| `.btn` | 0 | 1 | 0 | (0,1,0) |
| `a:hover` | 0 | 1 | 1 | (0,1,1) |
| `input[type="email"]:focus` | 0 | 2 | 1 | (0,2,1) |
| `.nav > li.active a` | 0 | 2 | 2 | (0,2,2) |
| `p::first-line` | 0 | 0 | 2 | (0,0,2) |
| `#cart .item` | 1 | 1 | 0 | (1,1,0) |
| `* + *` | 0 | 0 | 0 | (0,0,0) |

Take `.nav > li.active a` step by step. Split it into its simple parts: `.nav`, `li`, `.active`, `a`, plus a `>` and a space. Two classes give B = 2. Two type selectors give C = 2. Combinators add nothing. The result is (0,2,2).

Now compare `.nav .btn` (0,2,0) with `.btn` (0,1,0). A ties at 0, B is 2 against 1, so `.nav .btn` wins — which is why the button in the introduction is white regardless of order. Compare `#cart .item` (1,1,0) with `.page .cart .list .item` (0,4,0): A is 1 against 0, so the ID wins immediately, however many classes the other has.

Two classic interview pairs:

- `.nav a` versus `a.nav`: both are one class and one type, (0,1,1). They tie, so the later rule wins. (They also usually match different elements: the first is a link inside `.nav`, the second is a link that has the class.)
- `a:hover` versus `a.active`: both (0,1,1). If an active link is hovered, the one that appears later wins. This is why the classic link rule order is `:link`, `:visited`, `:hover`, `:active` — each later state is meant to win over the earlier ones.

### Beyond A, B and C

Two things beat any selector specificity within the author origin, but neither is part of the triple. A `style="…"` attribute beats any selector because the cascade checks element-attached styles before specificity; older material called this a fourth, leftmost column of specificity, and the effect is the same for normal declarations. `!important` is compared earlier still, in the origin-and-importance step; see [[b5-important]].

### Pseudo-classes that take selectors

A few pseudo-classes contain selectors, and their specificity is defined by their contents:

- `:not(X)`, `:is(X)` and `:has(X)` count as the **most specific selector** in their argument list. `:not(#id)` is (1,0,0); `:not(p)` is (0,0,1).
- `:nth-child(An+B of S)` counts as one pseudo-class plus the most specific selector in `S`. `li:nth-child(2 of .done)` is (0,2,1).
- `:where(X)` always counts (0,0,0).

A common misconception is that `:not()` itself is "free" or that `:hover` "doesn't count". `:not()` contributes nothing *of its own*, but its argument does; `:hover` is an ordinary pseudo-class and adds one to B.

### Nesting

Native CSS nesting (supported in all major browsers since 2023) computes the specificity of a nested rule as if the parent selector were wrapped in `:is()`:

```css title="nesting.css"
#header, .banner {
  & a { color: white; }   /* same as :is(#header, .banner) a — (1,0,1) */
}
```

Every link inside `.banner` gets (1,0,1), not (0,1,1), because `:is()` takes its most specific argument. Preprocessors such as Sass expand nesting into separate selectors instead, so the same source can produce different specificity in Sass and native CSS.

### Keeping specificity low

Specificity is a budget: every point you spend makes the rule harder to override later. Component libraries and methodologies such as BEM (see [[b5-bem]]) keep almost every selector at a single class, (0,1,0), so any later single-class rule can override it and order (or layers) controls the rest. Practical guidelines:

- Avoid ID selectors for styling; use classes. An ID makes a rule effectively unbeatable by class-based overrides.
- Do not mirror the DOM structure in selectors (`.page .sidebar .menu ul li a`). It adds specificity and breaks when the markup changes.
- Use `:where()` in resets and base styles so they cost nothing.
- Put broad groups of styles in cascade layers instead of out-specifying them.
- Enforce a limit in CI with a linter rule such as Stylelint's `selector-max-specificity`.

## :is() and :where() {#b5-is-where}

`:is()` and `:where()` are functional pseudo-classes that take a **selector list** and match any element that matches at least one selector in it. They exist to shorten long selector lists, and they differ only in specificity.

Without them, styling headings inside several containers needs the cross product written out:

```css title="before.css"
article h2, article h3, section h2, section h3, aside h2, aside h3 {
  margin-block: 1.5em 0.5em;
}
```

With `:is()`:

```css title="after.css"
:is(article, section, aside) :is(h2, h3) {
  margin-block: 1.5em 0.5em;
}
```

Both select exactly the same elements.

### The specificity difference

- **`:is()` takes the specificity of its most specific argument.** `:is(article, section, aside) :is(h2, h3)` is (0,0,2): each `:is()` counts as one type selector. But `:is(#intro, p)` counts as (1,0,0) **for every element it matches**, including plain paragraphs that match only `p`. Mixing an ID into an `:is()` list silently raises the specificity of all the other branches.
- **`:where()` always has specificity zero**, whatever is inside. `:where(#intro, .card, p)` is (0,0,0).

That makes `:where()` the tool for styles that must be easy to override:

```css title="reset.css"
/* Only the [role] part counts: (0,1,0). */
:where(ul, ol)[role="list"] {
  list-style: none;
  padding: 0;
}
```

Note that the attribute selector sits outside `:where()`, so this selector is (0,1,0), not zero. To make the whole thing free, put everything inside: `:where(ul[role="list"], ol[role="list"])` is (0,0,0). Being deliberate about what sits inside and outside is the point of these pseudo-classes. A design-system author typically writes base styles as `:where(.btn) { … }` so that a product team's plain `.btn { … }` (0,1,0) overrides them without a fight.

`:is()` is the right choice when you want the grouped rule to behave exactly like the long list would have behaved for its common branches, for example `:is(h1, h2, h3):hover`.

### Forgiving selector lists

A normal selector list is **unforgiving**: if one selector in `a, b, c` is invalid or unsupported, the browser drops the whole rule. `:is()` and `:where()` take a **forgiving selector list**: invalid selectors inside are ignored and the rest still work.

```css title="forgiving.css"
/* If a browser does not know :future-thing, the whole rule is dropped. */
input:focus-visible, input:future-thing { outline: 2px solid; }

/* Here only the unknown branch is ignored. */
input:is(:focus-visible, :future-thing) { outline: 2px solid; }
```

`:not()` and `:has()` do not take forgiving lists in current specifications; an invalid argument invalidates them.

### Limitations

Pseudo-elements cannot appear inside `:is()` or `:where()`: `:is(::before, ::after)` matches nothing. Write `.icon::before, .icon::after` or `.icon:is(:hover, :focus)::before` instead. Both pseudo-classes have been supported in every major browser since early 2021.

## :has() {#b5-has-selector}

`:has()` is a relational pseudo-class: `A:has(B)` matches an element `A` if the relative selector `B`, evaluated **from** `A`, matches at least one element. For decades CSS could only select based on ancestors and preceding siblings; `:has()` lets you select an element based on what it contains or what follows it. It is often called the "parent selector", but it is more general than that.

```css title="has.css"
/* A card that contains an image gets a different layout. */
.card:has(img) { display: grid; grid-template-columns: 8rem 1fr; }

/* Only direct children: a list item that has a nested list. */
li:has(> ul) { font-weight: 600; }

/* A heading immediately followed by a paragraph. */
h2:has(+ p) { margin-block-end: 0.25em; }

/* A form field wrapper whose input is invalid after editing. */
.field:has(input:user-invalid) { border-color: crimson; }
```

The argument is a **relative selector**: it starts from the element being tested. With no combinator, it means "a descendant"; `> ` means child, `+` means next sibling and `~` means any later sibling. `:has()` can appear anywhere in a selector, so `body:has(dialog[open])` styles the whole page while a dialog is open — a job that used to require JavaScript toggling a class on `<body>`.

### Specificity

Like `:is()` and `:not()`, `:has()` takes the specificity of the **most specific selector in its argument**. `.card:has(img)` is (0,1,1): one class plus `img`. `.card:has(#hero, img)` is (1,1,0) for every card it matches, even those that match only through `img`. If you want relational matching without the extra weight, wrap it: `.card:where(:has(img))` is (0,1,0).

### How browsers make it work

`:has()` was avoided for years because it makes style invalidation harder. With ordinary selectors, when an element changes the browser only needs to re-check that element and its descendants and later siblings. With `:has()`, a change deep inside a subtree can change whether an ancestor matches, so the engine must walk upwards. Engines solved this with filters that record which elements could be affected by which `:has()` arguments, so typical uses are fast. Very broad selectors such as `:has(*)` on `body` or `:root` can still force more work on every DOM change, so keep the subject (the part before `:has`) narrow.

### Limits and support

`:has()` cannot be nested inside another `:has()`, and pseudo-elements are not allowed in its argument. It is supported in Safari 15.4, Chrome and Edge 105, and Firefox 121 (December 2023), so it is safe for current browsers; wrap critical uses in `@supports selector(:has(a))` if you must support older ones.

## Worked example: an override that will not apply

A product team writes `.cta { background: green; }` but the design-system button stays blue. The design system ships:

```css title="design-system.css"
.ds-root button.btn { background: blue; }
```

That selector is (0,2,1); `.cta` is (0,1,0), so the team's rule loses whatever the order. There are three fixes, from worst to best. Writing `.ds-root button.btn.cta` (0,3,1) wins but couples the product to the design system's internals. Adding `!important` wins but starts an escalation. Changing the design system to `:where(.ds-root button.btn) { … }` (0,0,0) or placing it in a lower cascade layer means any team rule wins naturally — the fix belongs at the source of the excess specificity.

## Common mistakes

- **Adding specificity as base-10 numbers.** Columns never carry; one ID beats any number of classes.
- **Thinking `:not()` or `:is()` is free.** Their arguments count; only `:where()` is zero.
- **Putting an ID in an `:is()` list.** Every branch inherits (1,0,0).
- **Expecting a specific parent rule to beat a direct child rule.** Inherited values are not compared by specificity.
- **Using IDs and long descendant chains in components.** They make overrides impossible without more specificity.

## Interview perspective

Expect to calculate a few selectors aloud: say the three columns and count each part, mentioning that combinators and `*` count nothing. A typical follow-up is "inline style versus `!important` in a stylesheet?" — the stylesheet `!important` wins, because importance is compared before inline styles; an inline `!important` beats both. Senior-level questions ask how to stop specificity wars in a large app: single-class conventions such as BEM, `:where()` for base styles, cascade layers for ordering, no IDs, and a lint limit. For `:has()`, be ready to explain why it took so long to arrive (invalidation cost) and to give a use that removes JavaScript.

```quiz
Q: Which selector wins for an element matched by both: `#nav a` or `.menu .item .link a`?
- [x] `#nav a`, because (1,0,1) beats (0,3,1) at the first column
- [ ] `.menu .item .link a`, because 31 is larger than 101 minus the ID
- [ ] Whichever comes later
> Columns are compared left to right with no carrying. One ID beats any number of classes, so source order is never reached.
```

```quiz
Q: What is the specificity of `:is(#hero, .banner) p` when it matches a paragraph inside `.banner`?
- [ ] (0,1,1)
- [x] (1,0,1)
- [ ] (0,0,1)
> `:is()` always takes the specificity of its most specific argument, regardless of which branch matched. The `#hero` branch makes it (1,0,0), plus `p`.
```

```quiz
Q: A reset uses `:where(button) { border: none; }`. A component later writes `button { border: 1px solid; }` but it appears earlier in the bundle. Which border applies?
- [x] The component's, because `button` is (0,0,1) and `:where(button)` is (0,0,0)
- [ ] The reset's, because it appears later
- [ ] Neither; they cancel out
> Specificity is compared before source order. `:where()` contributes zero, so the plain type selector wins wherever it appears.
```

```quiz
Q: What does `li:has(> ul)` select?
- [ ] Every `ul` inside an `li`
- [x] Every `li` that has a `ul` as a direct child
- [ ] Every `li` that is a direct child of a `ul`
> The subject is the element before `:has()`. The relative selector `> ul` is evaluated from that `li`, so it matches list items that directly contain a nested list.
```

## Practice

1. Calculate the specificity of `nav ul > li:not(.disabled) a[aria-current="page"]::after`. (Answer: (0,2,5).)
2. Rewrite `.prose h1, .prose h2, .prose h3, .prose h4` with `:is()` and with `:where()`, then write a single-class rule that overrides one version but not the other.
3. Using only CSS, give a `<label>` a red outline when its checkbox is unchecked, and remove it when checked.
4. Find the highest-specificity selector in a stylesheet you maintain and refactor it to a single class.

## Quick revision {#quick-revision}

- Specificity = (A IDs, B classes/attributes/pseudo-classes, C types/pseudo-elements); compare left to right, no carrying.
- `*`, combinators and `&` count zero; `:where()` is always zero.
- `:is()`, `:not()`, `:has()` = most specific argument, for every match.
- `:nth-child(An+B of S)` = one pseudo-class + most specific in `S`.
- Native nesting wraps the parent in `:is()`.
- Compared only after origin, importance, inline style and layer; before source order.
- Inherited values never compete on specificity.
- `:is()`/`:where()` take forgiving lists; no pseudo-elements inside.
- `:has()` = relational, relative argument; Firefox 121+, Chrome 105+, Safari 15.4+; cannot nest.

## Key takeaways {#key-takeaways}

- Specificity is a three-column score; one ID beats any number of classes.
- It is only one step of the cascade, and layers or importance can make it irrelevant.
- Keep selectors near (0,1,0) so they stay easy to override.
- Use `:where()` for defaults that should lose, `:is()` for grouping that keeps normal weight.
- `:has()` selects based on contents or following siblings and counts as its argument.
- Fix excess specificity where it was introduced, not by escalating.
