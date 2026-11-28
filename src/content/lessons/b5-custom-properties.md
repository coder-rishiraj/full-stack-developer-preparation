---
summary: Custom properties (CSS variables) are values you define once and reuse, which the browser resolves at runtime through the cascade and inheritance. You will learn how `--name` and `var()` really work, the invalid-at-computed-value-time trap, how `@property` adds types and animation, how to build light and dark themes on them, and how they differ from Sass variables and design tokens.
difficulty: intermediate
minutes: 50
objectives:
  - Declare and use custom properties with `var()` and fallbacks, and predict their values through inheritance
  - Explain invalid-at-computed-value-time and debug a declaration that silently falls back to `unset`
  - Register a typed custom property with `@property` and explain why that makes it animatable
  - Design a layered token system (primitive, semantic, component) and implement light and dark themes with it
  - Compare custom properties with Sass variables and choose which to use for a given value
---

## Introduction

A brand colour appears in 140 places in a stylesheet: buttons, links, focus rings, borders, chart lines. Then the brand changes. With hard-coded values you search and replace `#2563eb`, miss the three places someone wrote `rgb(37, 99, 235)`, and accidentally change an unrelated blue that happened to match. Add a dark theme and every one of those 140 places now needs a second value.

**Custom properties**, usually called **CSS variables**, solve this inside CSS itself. You define a value once, `--brand: #2563eb`, and refer to it everywhere with `var(--brand)`. Unlike variables in a preprocessor, custom properties are live: they participate in the cascade, they inherit down the DOM tree, they can change inside a media query or under a class, and JavaScript can read and set them. That last group of features is what makes them the foundation of theming, design systems, and component APIs in modern CSS.

This lesson teaches the mechanism first, because most custom-property bugs come from not knowing when a `var()` is resolved. It then covers two nested concepts: **theming with CSS variables** and **tokens versus preprocessor variables**.

## Before you start

- [[b5-cascade]] — custom properties are ordinary properties as far as the cascade is concerned; specificity and order decide which value an element gets.
- [[b5-inheritance]] — custom properties inherit by default, which is how a value set on `:root` reaches every element.
- [[b5-color]] — the theming examples use colour functions.

## The intuition

Think of a custom property as a label on a box that travels down a family tree. The grandparent writes "`--accent`: blue" on the label. Every descendant inherits that label unless someone along the way writes a new value on their own label, and from then on their descendants see the new value. A `var(--accent)` is a family member reading the label they currently hold.

Where the analogy stops working: the label holds *text*, not meaning. An unregistered custom property stores a sequence of tokens and the browser does not check them until some real property uses them. That is both a strength (you can store anything) and the source of the strangest bugs, covered below.

## Declaring and using custom properties

A custom property is any property whose name starts with two dashes:

```css title="basics.css"
:root {
  --brand: #2563eb;
  --space: 1rem;
  --shadow: 0 1px 2px rgb(0 0 0 / 0.1), 0 4px 12px rgb(0 0 0 / 0.08);
}

.button {
  background: var(--brand);
  padding: calc(var(--space) * 0.5) var(--space);
  box-shadow: var(--shadow);
}
```

`:root` is the `<html>` element with the specificity of a class; it is the conventional place for global values because everything inherits from it. Names are **case-sensitive**: `--Brand` and `--brand` are different properties. The value can be almost anything: a colour, a length, a list of shadows, even a fragment of a value like `0 1px 2px`.

`var(--name, fallback)` substitutes the value. The **fallback** is used when the property is not defined on the element (or is the initial "guaranteed-invalid" value). Everything after the first comma is the fallback, so `var(--font, Inter, sans-serif)` has the fallback `Inter, sans-serif`. Fallbacks can nest: `var(--button-bg, var(--brand, blue))`.

### Inheritance and scope

Because custom properties inherit, you can override them for a subtree:

```css title="scope.css"
:root { --accent: #2563eb; }
.danger-zone { --accent: #dc2626; }

.button { border-color: var(--accent); }
```

Every `.button` is blue except those inside `.danger-zone`, which are red. The `.button` rule did not change. This is how a component exposes a styling API: it reads `--button-bg` internally, and callers set `--button-bg` on the component or any ancestor, without needing to know the component's selectors.

### When `var()` is resolved

This is the key to understanding custom properties. A `var()` is substituted **at computed-value time, on each element**. Then the element's computed value is what its children inherit. That has a surprising consequence:

```css title="resolve.css"
:root {
  --base: 1rem;
  --double: calc(var(--base) * 2);
}

.compact { --base: 0.5rem; }
.compact p { margin: var(--double); }
```

You might expect paragraphs inside `.compact` to get a 1rem margin. They get 2rem. `--double` was computed on `:root`, where `--base` was 1rem, so its value became `calc(1rem * 2)`, and that already-substituted value is what descendants inherit. Redefining `--base` lower down does not recompute `--double`. To make it work, redeclare `--double` in the same place (`.compact { --base: 0.5rem; --double: calc(var(--base) * 2); }`) or compute the final value where it is used: `margin: calc(var(--base) * 2)`.

### Invalid at computed-value time

The browser cannot check a declaration like `color: var(--brand)` when it parses the stylesheet, because it does not know yet what `--brand` will hold. So it accepts it. If, at computed-value time, the substituted value turns out to be invalid for that property, the declaration becomes **invalid at computed-value time**, and the property behaves as `unset`: its inherited value if it inherits (like `color`), otherwise its initial value (like `background-color`, which becomes `transparent`).

```css title="iacvt.css"
:root { --size: red; }

.title {
  font-size: 2rem;
  font-size: var(--size);   /* parses fine, invalid once substituted */
}
```

The title does not get 2rem. The second declaration won the cascade, then failed, so `font-size` falls back to its inherited value. The earlier `2rem` does not come back, because the cascade already discarded it. This differs from an ordinary invalid declaration such as `font-size: red`, which is dropped at parse time and lets `2rem` apply. DevTools shows the declaration as valid, which makes this hard to spot; check the Computed panel.

### Setting and reading from JavaScript

Custom properties are the cleanest bridge between JavaScript and CSS. Set the value; let CSS decide how to use it.

```js title="pointer.js"
// Runs in a page: let CSS draw a spotlight where the pointer is.
const card = document.querySelector('.card');
card.addEventListener('pointermove', (e) => {
  const r = card.getBoundingClientRect();
  card.style.setProperty('--x', `${e.clientX - r.left}px`);
  card.style.setProperty('--y', `${e.clientY - r.top}px`);
});

// Reading: the computed value as a string, e.g. " #2563eb" in some engines (trim it)
const brand = getComputedStyle(document.documentElement).getPropertyValue('--brand').trim();
```

The CSS might use `background: radial-gradient(circle at var(--x) var(--y), …)`. JavaScript only writes two numbers; all visual decisions stay in the stylesheet. You must use `setProperty` and `getPropertyValue`; the camel-case shorthand `el.style.brand` does not exist for custom properties. Changing a custom property triggers a style recalculation for the element and the descendants that inherit it, so set it on the smallest element that needs it when it changes every frame. This snippet needs a page and was not run here.

## Registered properties with `@property`

An unregistered custom property is just tokens: the browser does not know `--angle: 45deg` is an angle. That means it cannot interpolate it, so transitions and animations on it jump from the start value to the end value instead of animating smoothly.

`@property` registers a custom property with a type:

```css title="register.css"
@property --angle {
  syntax: '<angle>';
  inherits: false;
  initial-value: 0deg;
}

.spinner {
  background: conic-gradient(from var(--angle), #2563eb, transparent);
  transition: --angle 600ms ease;
}
.spinner:hover { --angle: 180deg; }
```

Now `--angle` animates smoothly, which is otherwise impossible for a gradient. Registration brings three other benefits: a declaration like `--angle: red` is rejected at parse time, so an earlier valid value still applies, and a `var()` that resolves to the wrong type falls back to the `initial-value`; `inherits: false` stops the value leaking into descendants, which also makes changes cheaper; and the computed value is typed, so a registered `<length>` like `2em` computes to pixels before it inherits, which fixes the "inherited `em`" surprise. `@property` is supported in all major browsers since July 2024 (Firefox 128 was last). `CSS.registerProperty()` is the JavaScript equivalent.

## Theming with CSS Variables {#b5-theming}

**Theming** means letting the same components appear in different visual styles, most commonly light and dark mode, but also brand themes for white-label products or high-contrast variants. Custom properties are the standard tool, because a theme becomes nothing more than a different set of values for the same names, and the cascade switches between them.

### Layer your variables

A theme that works long term has layers.

1. **Primitive tokens** name raw values: `--blue-600: #2563eb; --gray-50: #f9fafb; --gray-900: #111827`. They describe *what* a value is.
2. **Semantic tokens** name a purpose: `--color-bg`, `--color-text`, `--color-accent`, `--color-border`. They point to primitives. This is the layer a theme changes.
3. **Component tokens** (optional) name a slot in one component: `--button-bg: var(--color-accent)`. They let one component be adjusted without touching the theme.

Components only use semantic or component tokens, never primitives. Then a dark theme is a remapping of the semantic layer, and no component CSS changes.

```css title="theme.css"
:root {
  /* primitives */
  --gray-50: #f9fafb;
  --gray-900: #111827;
  --blue-400: #60a5fa;
  --blue-600: #2563eb;

  /* semantic: light theme */
  --color-bg: var(--gray-50);
  --color-text: var(--gray-900);
  --color-accent: var(--blue-600);
  color-scheme: light;
}

[data-theme="dark"] {
  --color-bg: var(--gray-900);
  --color-text: var(--gray-50);
  --color-accent: var(--blue-400);   /* lighter blue keeps contrast on dark */
  color-scheme: dark;
}

body { background: var(--color-bg); color: var(--color-text); }
a { color: var(--color-accent); }
```

Switching the theme is one attribute: `document.documentElement.dataset.theme = 'dark'`. Every element re-resolves its `var()` references and the whole page changes in one style recalculation.

Notice that dark mode is not an inversion. The accent gets lighter, not darker, because it must stay readable against a dark background. Each semantic token needs a deliberate value per theme, checked for contrast ([[b5-color]]).

### Following the system setting

Users can choose dark mode in their operating system, and `prefers-color-scheme` exposes it. A robust setup respects the system by default and lets an explicit choice override it:

```css title="system.css"
@media (prefers-color-scheme: dark) {
  :root:not([data-theme="light"]) {
    --color-bg: var(--gray-900);
    --color-text: var(--gray-50);
    --color-accent: var(--blue-400);
    color-scheme: dark;
  }
}
```

With no attribute, the page follows the system. `data-theme="dark"` forces dark, and `data-theme="light"` forces light even on a dark system because of the `:not()`.

The **`color-scheme`** property ([[b5-color-scheme]]) tells the browser which schemes the page supports so it renders its own parts to match: form controls, scrollbars and the default canvas background. Without it, a dark page can still have bright white native checkboxes and scrollbars.

The newer **`light-dark()`** function picks between two colours based on the used `color-scheme`: `--color-bg: light-dark(#f9fafb, #111827)`. It removes the duplicated block and is supported in all major browsers since May 2024 (Chrome 123, Firefox 120, Safari 17.5). It only works for colours, and only when `color-scheme` is set.

### Avoiding the flash of the wrong theme

If the saved choice is read from `localStorage` by a script that runs after the page renders, a dark-mode user sees a white flash first. Set the attribute before the first paint with a tiny blocking script in `<head>`:

```html title="index.html"
<script>
  try {
    const t = localStorage.getItem('theme');
    if (t === 'light' || t === 'dark') document.documentElement.dataset.theme = t;
  } catch {}
</script>
```

It runs before the body is parsed, so the first paint already uses the right variables. Server-rendered apps can instead read a cookie and render the attribute in the HTML.

### Theming beyond colour

The same pattern works for spacing density (`--space-unit` smaller in a "compact" theme), radius (`--radius: 0` for a sharp brand), and typography. A white-label product ships one component library and a small file of semantic values per customer. Because the values are runtime CSS, a theme can even be applied to one region of a page, such as a dark sidebar in a light app, by setting the variables on that container.

## Tokens vs Preprocessor Variables {#b5-tokens-vs-sass}

Before custom properties shipped in browsers (2016–2017), teams used variables from preprocessors such as **Sass** or Less: `$brand: #2563eb;`. They look similar to custom properties but work in a completely different place, and confusing the two leads to wrong architecture decisions. A **design token**, the third term in this space, is not a language feature at all but a platform-neutral name for a design decision.

### Sass variables are compile-time

A Sass variable exists only while the Sass compiler runs. The compiler replaces every use with the value and the variable disappears from the CSS the browser receives:

```scss title="button.scss"
$brand: #2563eb;
$radius: 6px;

.button {
  background: $brand;
  border-radius: $radius * 2;
  &:hover { background: darken($brand, 10%); }
}
```

The compiled CSS contains literal values (`background: #2563eb; border-radius: 12px;` and a precomputed darker hex). That has consequences:

- **No runtime change.** You cannot switch `$brand` with a class, a media query or JavaScript. A dark theme means compiling a second stylesheet or emitting every rule twice.
- **Lexical scope, not the DOM.** A Sass variable is scoped to the block of source code it is declared in. It knows nothing about which element is inside which.
- **Full programming power at build time.** Maths with units, colour functions, loops (`@each`), maps and conditionals generate CSS that would be verbose by hand.
- **Usable where CSS variables are not.** `var()` cannot be used in a media query condition, because media queries are evaluated without an element to inherit from. `@media (min-width: $bp-md)` works in Sass; `@media (min-width: var(--bp-md))` does not.

### Custom properties are runtime

Custom properties travel to the browser, inherit through the DOM, and can be changed by the cascade or JavaScript at any moment. They cannot loop or generate rules, but `calc()`, relative colour syntax and `color-mix()` now cover most of the maths people used Sass for, at runtime:

```css title="button.css"
.button {
  background: var(--color-accent);
  border-radius: calc(var(--radius) * 2);
}
.button:hover {
  background: color-mix(in oklch, var(--color-accent), black 10%);
}
```

Here the hover colour is derived from whatever accent the current theme defines, which Sass's `darken()` cannot do because it ran once, at build time, against one value. `color-mix()` is supported in all major browsers since 2023.

| | Sass variable | Custom property |
|---|---|---|
| Exists | At build time only | In the browser |
| Scope | Source block (lexical) | DOM subtree (inheritance) |
| Changes with media query, class, JavaScript | No | Yes |
| Usable in media query conditions and selectors | Yes | No |
| Loops, maps, functions that generate CSS | Yes | No |
| Inspectable in DevTools | No (only its output) | Yes |

### Using both

They are not competitors. A common split: Sass (or PostCSS) for build-time structure such as breakpoints, mixins, and generating utility classes; custom properties for every value that themes, components or users may change. A Sass map can even emit the custom properties:

```scss title="tokens.scss"
$colors: (bg: #f9fafb, text: #111827, accent: #2563eb);

:root {
  @each $name, $value in $colors {
    --color-#{$name}: #{$value};
  }
}
```

This compiles to three custom properties, so the source of truth is in Sass while the runtime behaviour comes from CSS. The `#{}` interpolation is required, because Sass otherwise treats custom-property values as plain text and does not substitute variables inside them.

### Where design tokens fit

**Design tokens** are named design decisions (`color.accent`, `space.md`, `radius.card`) stored in a format that is not tied to any language, usually JSON. The W3C Design Tokens Community Group publishes a standard file format for them. Tools such as Style Dictionary read the token files and generate platform outputs: CSS custom properties for the web, Sass variables for legacy code, Swift constants for iOS, XML resources for Android. Figma variables can sync to the same files.

So the relationship is: tokens are the **source of truth**; custom properties are the most common **web delivery format**, chosen because they keep theming possible at runtime; Sass variables are an alternative delivery format for values that only matter at build time. [[b5-design-tokens]] covers token pipelines in depth.

## In real systems

Design systems such as GitHub's Primer, Adobe's Spectrum and the shadcn/ui component collection express every colour, radius and spacing value as a semantic custom property, with themes as alternative value sets. Tailwind v4 generates its theme as CSS custom properties, so utilities like `bg-blue-600` read from `var(--color-blue-600)` and a theme can override them in CSS ([[b5-tailwind]]). CSS-in-JS libraries increasingly emit custom properties for dynamic values instead of generating new class names per value, which is cheaper at runtime ([[b5-css-in-js]]). Web components use custom properties as their main styling hook, because inheritance crosses the shadow DOM boundary where ordinary selectors cannot.

## Common mistakes

> [!MISTAKE] Expecting a derived variable to update in a subtree
> `--double: calc(var(--base) * 2)` defined on `:root` is computed there. Overriding `--base` lower down does not change `--double`. Redeclare the derived variable where you override the base, or compute it at the point of use.

**Relying on an earlier declaration as a fallback.** An invalid `var()` substitution makes the property `unset`, not the previous value. Use the `var()` fallback argument or register the property with `@property`.

**Using variables in media queries.** `@media (min-width: var(--bp))` is ignored. Use literal values, Sass variables, or the custom media spec when browsers support it.

**Components reading primitives.** `background: var(--blue-600)` in a button means dark mode needs a component change. Read semantic tokens.

**Spaces in values from JavaScript.** `getPropertyValue` returns the declared tokens, which can include leading whitespace in some engines. Trim before comparing.

**Setting fast-changing variables on `:root`.** Updating a pointer position on `:root` every frame invalidates styles for the whole document. Set it on the element that uses it, and register it with `inherits: false` if descendants do not need it.

## Interview perspective

**"CSS variables versus Sass variables?"** Runtime versus compile time. Custom properties cascade, inherit, respond to media queries and classes, and can be changed by JavaScript; Sass variables vanish at build time but can be used in media queries and generate code. Strong answers say both have a place.

**"How would you implement dark mode?"** Semantic tokens remapped under `[data-theme="dark"]` and `prefers-color-scheme`, `color-scheme` for native controls, an inline head script or server cookie to avoid the flash, and contrast checks for each token in each theme.

**"Why didn't my custom property transition animate?"** It was unregistered, so the browser cannot interpolate it. Register it with `@property` and a `syntax`.

**Follow-up**: "What happens if a `var()` resolves to an invalid value?" Invalid at computed-value time: the property becomes `unset`.

## Practice

1. Build a three-layer token set (primitive, semantic, component) for a button and add a dark theme that changes only the semantic layer.
2. Reproduce the `--double` inheritance trap, then fix it two ways.
3. Animate a conic-gradient border with a registered `--angle` property.
4. Convert a Sass partial with `$` colour variables and `darken()` into custom properties with `color-mix()`, keeping Sass only for breakpoints.

```quiz
Q: `:root { --gap: 1rem; --gap-lg: calc(var(--gap) * 2); }` and `.tight { --gap: 0.5rem; }`. What is `var(--gap-lg)` inside `.tight`?
- [ ] 1rem, because `--gap` is 0.5rem there
- [x] 2rem, because `--gap-lg` was computed on `:root` and its result is inherited
- [ ] Invalid, because custom properties cannot reference each other
> `var()` is substituted on the element where the declaration applies. `--gap-lg` is declared on `:root`, so it becomes `calc(1rem * 2)` there and `.tight` inherits that computed value. Custom properties can reference each other; they are just resolved at the declaring element.
```

```quiz
Q: `.box { background: blue; background: var(--bg); }` where `--bg` is `10px`. What background does `.box` get?
- [ ] Blue, because the invalid declaration is ignored
- [x] Transparent, because the property becomes `unset` and `background-color` does not inherit
- [ ] `10px` is converted to a grey
> The `var()` declaration wins the cascade at parse time, then is invalid at computed-value time. The property behaves as `unset`, which for a non-inherited property is its initial value, `transparent`. The earlier `blue` was already discarded.
```

```quiz
Q: Which value is the best fit for a Sass variable rather than a custom property?
- [ ] The accent colour that changes in dark mode
- [x] A breakpoint width used in `@media` conditions
- [ ] A spacing value that a component's callers should be able to override
> `var()` cannot be used in media query conditions, so breakpoints need a literal or build-time value. Theme colours and overridable component values need runtime cascade and inheritance, which only custom properties provide.
```

## Quick revision {#quick-revision}

- `--name: value` declares (case-sensitive, any tokens); `var(--name, fallback)` uses; fallback is everything after the first comma.
- Custom properties inherit by default; override on a subtree to restyle it. Components expose APIs this way.
- `var()` is substituted at computed-value time on each element; descendants inherit the substituted result, so derived variables do not update when a base is overridden lower down.
- Invalid at computed-value time: property becomes `unset` (inherited or initial value), not the earlier declaration.
- JavaScript: `el.style.setProperty('--x', v)`, `getComputedStyle(el).getPropertyValue('--x').trim()`.
- `@property --x { syntax; inherits; initial-value }` gives types, smooth animation, typed fallback. All browsers since 2024.
- Theming: primitive → semantic → component tokens; themes remap semantic tokens under `[data-theme]` and `prefers-color-scheme`; set `color-scheme`; `light-dark()` since 2024; inline head script prevents flash.
- Sass variables: compile-time, lexical, no runtime change, work in media queries, can loop. Custom properties: runtime, DOM inheritance, JavaScript access, not in media queries.
- Design tokens are the platform-neutral source of truth; custom properties are the usual web output.

## Key takeaways {#key-takeaways}

- Custom properties are real properties: they cascade and inherit, which is what makes them more powerful than preprocessor variables.
- Knowing that `var()` resolves per element at computed-value time explains both the derived-variable trap and the `unset` fallback.
- Register a property with `@property` when it needs a type, an animation, or a safe default.
- Build themes by remapping a semantic layer of variables; components should never read raw colour values.
- Use Sass for build-time structure and custom properties for anything that changes at runtime; design tokens feed both.
