---
summary: The cascade is the algorithm a browser uses to pick one value for every property of every element when several CSS declarations disagree. You will learn the order of its steps, how inheritance fills in properties nobody set, and why `!important` behaves the way it does.
difficulty: beginner
minutes: 40
objectives:
  - Explain the steps of the cascade in order and predict which declaration wins a conflict
  - Compare the user-agent, user and author origins and how `!important` reverses their order
  - Distinguish a cascaded value from an inherited value and choose `inherit`, `initial`, `unset` or `revert`
  - Debug a "my rule is not applying" problem by working through the cascade step by step
  - Decide when `!important` is justified and when it signals a design problem
---

## Introduction

Open the developer tools on any real page and select a button. You will usually find five, ten or twenty rules that all try to set its `color`: the browser's built-in styles, a CSS reset, a design-system stylesheet, a component's own rules and perhaps a `style` attribute. The button can only have one colour. Something has to decide.

That something is the **cascade**: the algorithm, defined in the CSS Cascading and Inheritance specification, that takes every declaration that applies to an element and property and produces a single winning value. It is the "C" in CSS, and it is the reason a stylesheet can be split across many files and still produce a predictable result.

Almost every "why is my CSS not working?" question is a cascade question. The rule might be losing to a more specific selector, to a later rule, to a different layer, to the browser's own stylesheet, or it might never have matched at all and the value you see is inherited from a parent. Once you know the order of the cascade's steps, you can answer these questions by reasoning instead of by adding `!important` until something changes.

This lesson teaches the whole algorithm at a working level, then looks closely at three parts of it: origins and source order, inheritance, and `!important`. Specificity and cascade layers are big enough to have their own lessons, [[b5-specificity]] and [[b5-cascade-layers]]; here you will see where they sit in the order.

## Before you start

- **Basic CSS syntax** — a rule is a selector followed by declarations such as `color: red;`. That is all you need from earlier material.
- **The DOM tree** — elements have parents and children; inheritance walks that tree. See [[b3-dom-tree-model]].
- **How CSS reaches the page** — the browser parses stylesheets into the CSSOM and combines it with the DOM. See [[b3-cssom]] if you want the pipeline view.

## The intuition

Think of the cascade as a tournament with several rounds. Every declaration that targets the property enters. Each round compares the remaining entrants on one criterion, and only the entrants that are best on that criterion go on to the next round. The first rounds are coarse (who wrote this rule, is it important), the later rounds are fine-grained (how specific is the selector, which came last). As soon as a single entrant is left, it wins, and later rounds are never consulted.

This explains a fact that surprises beginners: a selector with enormous specificity can lose to a selector with tiny specificity. If the two are separated in an earlier round — for example, one is in a cascade layer and the other is not — specificity is never compared.

If nobody enters the tournament at all, the property has no cascaded value. The browser then uses inheritance (for properties such as `color` and `font-size`) or the property's initial value (for properties such as `margin` and `border`).

## The steps of the cascade

For one element and one property, the browser first collects the **declared values**: every declaration whose selector matches the element, inside any media query or `@supports` condition that currently applies. Declarations that are invalid (an unknown property, a value the browser cannot parse) are dropped at parse time and never enter. Then it sorts them by these criteria, in this order (CSS Cascading Level 5, implemented in all current browsers):

1. **Origin and importance** — who wrote the declaration (browser, user, page author) and whether it is marked `!important`.
2. **Context** — for Shadow DOM, whether the declaration comes from the outer page or from inside a shadow tree. You can ignore this until you build web components.
3. **Element-attached styles** — declarations in a `style="…"` attribute beat declarations that reach the element through a selector.
4. **Cascade layers** — declarations in later-declared `@layer`s beat earlier ones, and unlayered styles beat layered ones (reversed for `!important`). See [[b5-cascade-layers]].
5. **Specificity** — the selector with the higher specificity wins. See [[b5-specificity]].
6. **Order of appearance** — if everything else ties, the declaration that appears last wins.

```mermaid title="Each step only breaks ties left by the step before it"
flowchart TD
  A["All matching declarations"] --> B{"Origin and importance"}
  B -->|tie| C{"Context: shadow tree?"}
  C -->|tie| D{"style attribute?"}
  D -->|tie| E{"Cascade layer"}
  E -->|tie| F{"Specificity"}
  F -->|tie| G["Last in source order wins"]
```

The result of this sort is the **cascaded value**. The browser then turns it into a computed value (resolving `em` to pixels, keywords such as `inherit`, and so on), which is what `getComputedStyle()` reports and what children inherit.

A short example shows several steps at once:

```html title="index.html"
<style>
  p { color: gray; }
  .note { color: green; }
  p { color: purple; }
</style>
<p class="note">Hello</p>
<p>World</p>
```

Both paragraphs are matched by `p { color: gray }` and `p { color: purple }`. Those two tie on origin, layer and specificity (one element selector each), so source order decides and purple wins over gray. The first paragraph is also matched by `.note`, whose class selector has higher specificity than `p`, so it is green even though the purple rule comes later. "Hello" is green, "World" is purple. This was not run in a browser here; it follows directly from steps 5 and 6.

## Origin, importance and source order {#b5-cascade-origin-order}

**Origin** is the source a declaration comes from. The cascade knows three origins that you will meet in practice:

- The **user-agent origin** is the browser's built-in stylesheet. It is why an `<h1>` is large and bold, a `<ul>` has bullets and padding, and a `<button>` looks like a button before you write any CSS.
- The **user origin** holds styles the reader configured: a browser's minimum font size, a custom stylesheet from an accessibility extension, or forced high-contrast colours on some systems.
- The **author origin** is everything the page provides: `<link>` stylesheets, `<style>` elements, `style` attributes, and styles injected by JavaScript.

There are two more pseudo-origins: declarations produced by running CSS **animations** (`@keyframes`) and by running **transitions**.

For normal declarations the order is the intuitive one: author beats user, user beats user agent. That is why your `h1 { font-size: 2rem; }` overrides the browser default without any special effort — author origin wins in step 1, before specificity is even looked at. Your selector `h1` and the browser's selector `h1` have equal specificity, but that never matters.

**Importance** splits each origin in two. Adding `!important` to a declaration moves it into the "important" half of its origin, and the important halves are stacked in the *opposite* order. The full precedence, from highest to lowest, is:

| Rank | Origin and importance |
|---|---|
| 1 | Transitions |
| 2 | Important user-agent |
| 3 | Important user |
| 4 | Important author |
| 5 | Animations |
| 6 | Normal author |
| 7 | Normal user |
| 8 | Normal user-agent |

The reversal exists for a reason that has to do with users, not with developers. A person with low vision who sets `body { font-size: 24px !important; }` in their user stylesheet must be able to beat whatever the page author wrote, even if the author also used `!important`. Normal author styles beat user styles because the page should look as designed by default; important user styles beat important author styles because the user's needs take priority when they insist. Important user-agent declarations sit above both because browsers use them for a few things a page must never break, such as some form-control behaviour.

Animations sit between important and normal author styles. A running `@keyframes` animation therefore overrides your normal rules for the animated property (that is the point of animating it), but an `!important` author declaration beats it. `!important` written *inside* a keyframe is invalid and ignored. Transitions are at the very top so that a transition can animate between whatever values the rest of the cascade produces.

### Source order

When two declarations survive every earlier step, the one that appears **later** wins. "Later" means later in the final, flattened order of all stylesheets: a `<link>` or `<style>` that comes later in the document is later, a rule further down a file is later, and an `@import`ed sheet counts as if its contents were pasted where the `@import` sits (which must be at the top of the importing sheet). A second declaration for the same property in one rule is later than the first:

```css title="fallback.css"
.box {
  /* Older browsers ignore the second line as invalid and keep the first. */
  width: 90%;
  width: min(90%, 60rem);
}
```

This is the traditional way to write progressive enhancement: a browser that does not understand `min()` drops that declaration at parse time, so the first one is the only entrant. A browser that understands it sees two entrants that tie on everything except order, and the later one wins.

Source order is also where most "it works locally but not in production" bugs live. Bundlers may concatenate CSS files in a different order from your development server, and code-split CSS in single-page apps is often inserted in the order chunks load. If two rules of equal specificity in different files fight, the winner can change with load order. The robust fixes are to make the intended winner win on an earlier step (a higher layer, a deliberately more specific selector) or to stop the two rules from targeting the same element.

> [!MISTAKE] "The last file always wins"
> Source order is the final tie-breaker, not the main rule. A later `.btn { color: red }` loses to an earlier `.toolbar .btn { color: blue }` because specificity is compared first.

## Inheritance {#b5-inheritance}

**Inheritance** is how an element gets a value for a property when no declaration in the cascade targets that property on that element. For an **inherited property**, the element takes its parent's computed value. For a **non-inherited property**, it takes the property's **initial value**, defined by the specification.

That is why you can write one rule on `body` and have the whole page change font:

```css title="base.css"
body {
  font-family: system-ui, sans-serif;
  color: #222;
  line-height: 1.5;
}
```

None of the paragraphs, headings or list items below `body` have their own `font-family` declaration (apart from those in the browser's stylesheet, discussed below), so each takes its parent's value, which took its parent's value, up to `body`.

Each property's definition says whether it inherits. Broadly, properties about **text** inherit and properties about **boxes** do not:

| Usually inherited | Not inherited |
|---|---|
| `color`, `font-family`, `font-size`, `font-weight`, `line-height` | `margin`, `padding`, `border` |
| `text-align`, `letter-spacing`, `word-spacing`, `white-space` | `width`, `height`, `display`, `position` |
| `visibility`, `cursor`, `list-style`, `direction` | `background`, `box-shadow`, `overflow`, `opacity` |
| custom properties (`--brand`) | `transform`, `z-index`, `flex`, `grid-*` |

The split is a design decision, not an accident. If `border` inherited, giving a `<div>` a border would draw a border around every paragraph and span inside it. If `color` did not inherit, you would need to colour every inline element separately.

### Inherited values have no specificity

The most important rule about inheritance is that it **only applies when the cascade produced nothing** for that element. An inherited value is not a weak entrant in the cascade; it is not an entrant at all. Any declaration that matches the element itself, however low its specificity, beats any value inherited from a parent, however specific the parent's rule was.

```html title="links.html"
<style>
  #content .article p { color: navy; }
  a { color: crimson; }
</style>
<div id="content">
  <div class="article">
    <p>Read the <a href="/docs">documentation</a> first.</p>
  </div>
</div>
```

The paragraph is navy. The link is crimson, even though the navy rule has an ID and the link rule is a single element selector. The navy rule does not match the `<a>`; it only matches the `<p>`, so the `<a>` could only inherit navy if nothing set its `color`. The rule `a { color: crimson }` matches the link directly, so the cascade produces a value and inheritance never happens. (Without that rule, the browser's own stylesheet would still give the link its default link colour for the same reason.)

This is also why some elements seem to "refuse" to inherit. Form controls such as `<button>`, `<input>` and `<select>` get their `font` from the user-agent stylesheet, so a `font-family` on `body` does not reach them. The usual fix is an explicit opt-in:

```css title="reset.css"
button, input, select, textarea {
  font: inherit;
  color: inherit;
}
```

### What exactly is inherited

A child inherits the parent's **computed value**, not the text you wrote. For lengths in `em` this matters:

```css title="line-height.css"
.card { font-size: 16px; line-height: 1.5em; }
.card h2 { font-size: 32px; }
```

`1.5em` is computed on `.card` to `24px`, and the `<h2>` inherits `24px` — too tight for 32px text, so lines overlap. A unitless `line-height: 1.5` is inherited as the number `1.5` and each element multiplies it by its own font size, giving the heading 48px lines. This is the main reason style guides recommend unitless line heights.

### Controlling inheritance with keywords

Every property accepts four global keywords that let you step outside the defaults:

| Keyword | Effect |
|---|---|
| `inherit` | Take the parent's computed value, even for a non-inherited property |
| `initial` | Use the specification's initial value (for `display`, that is `inline`) |
| `unset` | Behave like `inherit` for inherited properties, `initial` for the rest |
| `revert` | Roll back to the value the previous origin would give (usually the browser default) |

`initial` is often misunderstood. `display: initial` on a `<div>` gives `inline`, not `block`, because `block` comes from the browser stylesheet, not from the property's definition. If you mean "undo my styles and go back to what the browser would do", `revert` is the right keyword. `all: revert` (or `all: unset`) applies the keyword to every property at once, which is useful for resetting a component that must not pick up surrounding styles. A fifth keyword, `revert-layer`, rolls back to the previous cascade layer; see [[b5-cascade-layers]].

## !important {#b5-important}

`!important` is a flag you can add to the end of any declaration: `color: red !important;`. It moves that declaration into the "important" group of its origin, which changes how it competes in the very first step of the cascade. It does not raise specificity; it changes the round in which the declaration is compared.

Inside the author origin, the practical effect is simple: an important author declaration beats every normal author declaration, whatever their selectors, layers or order. Among several important declarations, the remaining steps apply as usual, so specificity and then source order still decide between two `!important` rules.

```css title="important.css"
#sidebar .link { color: blue; }
a { color: orange !important; }
.link { color: green !important; }
```

A link with class `link` inside `#sidebar` is green. The blue rule has the highest specificity but is normal, so it loses in step 1. The orange and green rules are both important author declarations, so they go on to the later rounds, where `.link` (one class) out-specifies `a` (one element).

### How it interacts with the rest of the cascade

Because importance reverses the origin order, an author `!important` beats normal user styles but loses to important user styles, which is exactly what accessibility tools rely on. It also beats running animations, so `!important` on an animated property freezes it at the important value.

Importance also reverses two later steps. For inline styles, a normal `style` attribute beats any normal stylesheet rule, but an `!important` stylesheet rule beats a normal `style` attribute; `style="color: red !important"` beats everything else in the author origin. For cascade layers, important declarations in *earlier* layers beat those in later layers, and important layered styles beat important unlayered ones — the reverse of normal declarations. That lets a low-level reset layer mark a few properties as truly non-negotiable. [[b5-cascade-layers]] explains this in detail.

### When it is justified

`!important` is not wrong in itself; it is a tool whose cost is that the only way to override it is another `!important` with equal or higher specificity, or a higher origin. Used casually, it starts an escalation where every fix needs a stronger selector plus `!important`. Legitimate uses are narrow:

- **Utility classes** whose whole contract is "this always applies", such as `.visually-hidden` or `.hidden { display: none !important; }`. Many utility frameworks can be configured to mark every utility important.
- **User and accessibility stylesheets**, which is the use the reversal was designed for.
- **Overriding third-party CSS or inline styles you cannot edit**, such as a widget that sets `style="width: 400px"`. Treat this as a documented workaround.
- **Reduced-motion overrides**, where a global rule inside `@media (prefers-reduced-motion: reduce)` must beat every component's animation settings.

If you reach for `!important` because a rule "won't apply", first open the browser's developer tools, find the declaration that is winning, and identify which cascade step it is winning on. Usually the right fix is to lower the specificity of the rule that is too strong, to place the rule in the right layer, or to fix the order in which files load.

> [!WARNING] Not in keyframes, not in JavaScript strings by accident
> `!important` inside `@keyframes` is ignored. With the CSS Object Model, `el.style.color = 'red !important'` is invalid and does nothing; use `el.style.setProperty('color', 'red', 'important')`.

## How it works internally

When the browser computes styles, it runs selector matching for each element, collecting the declarations that match into a list. Engines precompute each selector's specificity and record each declaration's origin, layer and position, so sorting is cheap. For each property, the highest-ranked declaration is the cascaded value. Properties that end up with no cascaded value are filled by inheritance or initial values, and then relative values are resolved into computed values. Style is recomputed when the DOM, classes, or stylesheets change; the developer tools' "Styles" pane is essentially a view of that sorted list, with losing declarations struck through, and the "Computed" pane shows the final value and which rule produced it.

## Worked example: debugging a button

A team reports that `.btn-primary { background: rebeccapurple; }` does not apply in their header. The relevant CSS is:

```css title="app.css"
@layer components {
  .btn-primary { background: rebeccapurple; }
}
header button { background: transparent; }
```

Work through the steps. Both declarations are normal author declarations, so step 1 ties. Neither is inline. In step 4, `header button` is unlayered and `.btn-primary` is inside the `components` layer; unlayered styles beat layered ones, so `transparent` wins and specificity — where `.btn-primary` (0,1,0) would have beaten `header button` (0,0,2) — is never compared. The fix is to move the header rule into a layer declared before `components`, not to add `!important`.

## Common mistakes

- **Treating inheritance as part of specificity.** A parent's specific rule never beats a direct rule on the child. Check whether the rule matches the element itself.
- **Using `initial` to mean "browser default".** It means the specification's initial value; use `revert`.
- **Relying on file order between equally specific rules in different files.** Bundlers and lazy loading can change it.
- **Adding `!important` to fix a conflict you have not diagnosed.** It wins this battle and makes the next one harder.
- **Forgetting the rule might not match at all.** A typo in a selector or an inactive media query looks the same as losing the cascade; developer tools show matched rules only.

## Interview perspective

A common opener is "two rules set the same property on an element — which wins?" A strong answer names the steps in order rather than saying "specificity": origin and importance, inline styles, layers, specificity, then order. Follow-ups usually probe the reversal: "Why do important user styles beat important author styles?" (accessibility: the reader must have the final say). Another favourite is "why is this link not inheriting the paragraph's colour?" — the answer is that the browser's stylesheet sets link colour directly, and any direct match beats inheritance. Mentioning `revert` versus `initial`, and `@layer` as the modern alternative to `!important` wars, signals current knowledge.

```quiz
Q: A paragraph is matched by `#main p { color: blue; }`. A `<span>` inside it is matched only by `span { color: red; }`. What colour is the span's text?
- [ ] Blue, because the ID selector has higher specificity
- [x] Red, because a declaration that matches the span beats any inherited value
- [ ] Blue, because inherited values are compared after specificity
> Specificity only compares declarations that match the same element. `#main p` does not match the span, so blue could reach it only by inheritance, which happens only when the cascade gives the span no value. `span { color: red }` does match, so it wins.
```

```quiz
Q: A user stylesheet sets `p { font-size: 20px !important; }` and the page sets `p { font-size: 14px !important; }`. Which applies?
- [x] 20px, because important user declarations outrank important author declarations
- [ ] 14px, because author styles beat user styles
- [ ] Whichever loaded last
> For normal declarations author beats user, but importance reverses the origin order so that readers can enforce their needs. Source order is never reached because origin settles it.
```

```quiz
Q: What does `display: initial` give a `<div>`?
- [ ] `block`
- [x] `inline`
- [ ] `none`
> `initial` is the property's initial value from the specification, which for `display` is `inline`. The `block` you normally see comes from the user-agent stylesheet; `revert` would restore it.
```

## Practice

1. Write three rules that target the same `<li>` so that the winner is decided by origin, then by specificity, then by source order. Predict the result before checking it in developer tools.
2. Style a card with `font-size: 18px; line-height: 1.4em;` and a 36px heading. Explain the overlap, then fix it with a unitless value.
3. A third-party chat widget sets `style="z-index: 10"`. Write the smallest override that puts your modal above it, and explain which cascade step makes it work.

## Quick revision {#quick-revision}

- Cascade order: origin and importance → context (shadow DOM) → `style` attribute → layers → specificity → source order.
- Origins: user agent, user, author; plus animations and transitions.
- Normal: author > user > UA. Important: UA > user > author. Transitions top, animations between important and normal author.
- Later declaration wins only when every earlier step ties; `@import` counts as pasted in place.
- Inheritance applies only when no declaration matches the element; it passes computed values.
- Text properties inherit; box properties do not. Form controls need `font: inherit`.
- `inherit`, `initial` (spec value), `unset`, `revert` (previous origin), `revert-layer`.
- `!important` changes the cascade round, not specificity; ties among important rules use specificity then order; reversed for layers.

## Key takeaways {#key-takeaways}

- The cascade is a sequence of tie-breakers; a later step is consulted only if earlier ones tie.
- Author styles beat browser defaults because of origin, not specificity.
- Important user styles beat important author styles so readers can override pages for accessibility.
- Inherited values lose to any rule that matches the element directly, however weak.
- Use `revert` to go back to browser defaults; `initial` means the specification's value.
- Reserve `!important` for utilities, accessibility and third-party overrides; fix other conflicts at the step where they occur.
