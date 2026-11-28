---
summary: CSS architecture is the set of conventions and tools that keep styles predictable as a codebase and team grow. You will learn why global CSS breaks down, how layering (ITCSS and cascade layers) controls specificity, and how the four main approaches — BEM, CSS Modules, utility-first Tailwind and CSS-in-JS — solve scoping, with their real trade-offs.
difficulty: intermediate
minutes: 55
objectives:
  - Explain the failure modes of unstructured global CSS: leakage, specificity wars and dead code
  - Organise styles into layers with ITCSS ideas and native `@layer`
  - Write BEM class names and explain how the convention keeps specificity flat
  - Compare CSS Modules, utility-first CSS and CSS-in-JS on scoping, runtime cost and server rendering
  - Choose an approach for a given team and product, and enforce it with tooling
---

## Introduction

CSS was designed for documents: a handful of stylesheets that apply globally to every matching element. That model is a strength on a small site and a liability in an application with hundreds of components and dozens of developers. Every selector you write can match elements in parts of the app you have never seen. Every rule competes with every other rule through the cascade. Nothing tells you when a rule is no longer used, so nobody dares delete it.

**CSS architecture** is the answer to "how do we keep styling predictable at scale?". It is not one tool. It is a combination of decisions: how rules are ordered and layered, how class names are chosen, how styles are scoped to the component that owns them, how shared values like colours are defined, and how the team enforces all of that. This lesson covers the layering ideas first, because they apply to every approach, then the four scoping approaches as nested concepts: [[b5-css-architecture#b5-bem|BEM]], [[b5-css-architecture#b5-css-modules|CSS Modules]], [[b5-css-architecture#b5-tailwind|utility-first CSS and Tailwind]], and [[b5-css-architecture#b5-css-in-js|CSS-in-JS]].

## Before you start

- [[b5-cascade]] and specificity — architecture is mostly about controlling which rule wins, so you need to know how the browser decides.
- [[b5-cascade-layers]] — native `@layer`, used below.
- [[b5-custom-properties]] — shared values are usually exposed as custom properties.
- Basic React components ([[b4-react-component]]) for the CSS Modules and CSS-in-JS sections.

## Why global CSS breaks down

Three problems appear as a codebase grows.

**Leakage.** A developer styles a sidebar with `.sidebar .title { font-size: 14px; }`. Months later, someone puts a card component inside the sidebar, and the card's `.title` shrinks. The rule was written for one context but matches any descendant with that class. Generic class names (`.title`, `.active`, `.button`) collide across features.

**Specificity wars.** To fix the card, the second developer writes `.sidebar .card .title { font-size: 18px; }`. That beats the first rule, until a third context needs another override, which needs a longer selector or an ID or `!important`. Each fix raises the bar for the next one. The result is selectors like `#app .page .sidebar .card .title` and stylesheets where `!important` is common.

**Fear of deletion.** Because any rule might match something somewhere, nobody can tell whether `.promo-banner-old` is still used. CSS only ever grows.

Every architecture below attacks these by doing two things: keeping **specificity low and flat** (ideally a single class per selector, so the order of rules decides conflicts), and **tying each rule to one owner** (a component), so you know where it applies and when it can be deleted.

## Layering styles

Even with scoped components, some styles are genuinely global: a reset, base typography, design-token variables, utility classes. Layering decides their order so that general rules come first and specific ones later.

### ITCSS

**ITCSS (Inverted Triangle CSS)**, introduced by Harry Roberts, orders a stylesheet from the most generic and far-reaching rules to the most specific and narrow ones:

| Layer | Contains | Example |
|---|---|---|
| Settings | Variables and configuration, no output | `--color-primary: #0066cc` |
| Tools | Mixins and functions (in preprocessors), no output | A Sass `media-query` mixin |
| Generic | Resets and normalisation | `*, *::before { box-sizing: border-box; }` |
| Elements | Bare HTML elements | `h1 { font-size: 2rem; }` |
| Objects | Layout patterns without cosmetics | `.o-stack > * + * { margin-top: 1rem; }` |
| Components | Specific UI pieces | `.c-card { ... }` |
| Utilities | Single-purpose overrides | `.u-hidden { display: none !important; }` |

The triangle is "inverted" because reach goes down (each layer affects fewer elements) while specificity and explicitness go up. If you write rules in this order, later rules naturally win over earlier ones without needing heavier selectors. Utilities come last and are allowed `!important` because their entire purpose is to override.

### Native cascade layers

Before 2022 ITCSS relied on file order and discipline. Now CSS has `@layer`, supported in all current major browsers. Rules in a later layer beat rules in an earlier layer **regardless of specificity**:

```css title="layers.css"
@layer reset, base, components, utilities;

@layer base {
  a { color: var(--color-link); }
}

@layer components {
  .nav-link { color: white; }
}

@layer utilities {
  .text-muted { color: gray; }
}

/* Unlayered styles beat all layers: useful for one-off overrides */
```

Because the `components` layer comes after `base`, `.nav-link` wins over `a` even if `base` contained a much more specific selector. This also tames third-party CSS: import a library into an early layer (`@import url(lib.css) layer(vendor);`) and your component styles beat it without specificity hacks. One subtlety: for `!important` declarations the layer order is reversed, so an important rule in an early layer beats one in a later layer. Full detail is in [[b5-cascade-layers]].

## BEM {#b5-bem}

**BEM (Block, Element, Modifier)** is a naming convention for CSS classes, created at Yandex. It encodes the structure of a component in its class names so that every selector is a single class, specificity stays flat, and names do not collide between components. It needs no tooling; it is a discipline.

### The three parts

- A **block** is a standalone, reusable component: `card`, `menu`, `search-form`.
- An **element** is a part of a block that has no meaning on its own, written `block__element`: `card__title`, `card__image`, `menu__item`.
- A **modifier** is a variant or state of a block or element, written `block--modifier` or `block__element--modifier`: `card--featured`, `menu__item--active`.

```html title="card.html"
<article class="card card--featured">
  <img class="card__image" src="/app/photo.jpg" alt="Sunset over the harbour">
  <h2 class="card__title">Harbour walk</h2>
  <p class="card__body">A two-hour route along the old docks.</p>
  <a class="card__link card__link--primary" href="/walks/harbour">Read more</a>
</article>
```

```css title="card.css"
.card { border: 1px solid #ddd; border-radius: 8px; padding: 16px; }
.card--featured { border-color: gold; }
.card__title { font-size: 1.25rem; margin: 0 0 8px; }
.card__link { color: steelblue; }
.card__link--primary { font-weight: 600; }
```

Every selector is one class, specificity (0,1,0). Conflicts are decided by source order, so a modifier written after its base class reliably wins. `card__title` cannot accidentally match anything outside a card, because nobody else would invent that name. When the card component is deleted, every class starting with `card` can be deleted with it.

### Rules that keep BEM working

**Elements are flat, not nested.** A link inside the card's footer is `card__link`, not `card__footer__link`. The class names describe membership of the block, not the DOM tree, so restructuring HTML inside the block does not rename classes.

**A modifier is used alongside its base class.** Write `class="card card--featured"`, not `class="card--featured"` alone. The modifier only contains the differences.

**Do not style blocks by context.** Instead of `.sidebar .card { ... }`, add a modifier (`card--compact`) or let the parent control layout (the sidebar sets the card's width through its own element class, such as `sidebar__item`). This is the rule that prevents leakage.

**Blocks can nest; their names do not.** A `button` block inside a `card` block keeps its own `button` classes. If the card needs to position it, give the same element a second class from the card: `class="button card__action"`. This is called a **mix**.

### Strengths and costs

BEM's strengths are that it works anywhere (plain HTML, server templates, any framework), it is readable (the class tells you which component owns the style), and it is a natural fit for layering. Its costs are verbose names, the need for discipline (nothing stops someone writing `.card .title`), and that it does not solve collisions between two teams who both invent a `card` block. Linters can enforce the naming pattern; stylelint's `selector-class-pattern` rule accepts a regular expression. Variants include prefixes such as ITCSS's `c-` for components and `u-` for utilities, and state classes like `is-open` (SMACSS style) used alongside BEM.

## CSS Modules {#b5-css-modules}

**CSS Modules** are ordinary CSS files whose class names are made locally scoped by a build tool. You write short, natural names like `.title`; the bundler rewrites them to unique names such as `Card_title__x7Gq2` and gives your JavaScript an object that maps the original names to the generated ones. Vite, webpack (via `css-loader`), Next.js, Parcel and others support files named `*.module.css` out of the box.

### How it works

```css title="Card.module.css"
.card { border: 1px solid #ddd; padding: 16px; }
.featured { border-color: gold; }
.title { font-size: 1.25rem; }
```

```jsx title="Card.jsx"
import styles from './Card.module.css';

export function Card({ title, featured }) {
  const className = featured ? `${styles.card} ${styles.featured}` : styles.card;
  return (
    <article className={className}>
      <h2 className={styles.title}>{title}</h2>
    </article>
  );
}
```

This block needs a bundler and the CSS file, so it does not run in the lesson runner. At build time the bundler does three things. It parses the CSS and renames each class (the pattern is configurable; a hash of the file path and class name is typical). It emits the rewritten CSS into the page's stylesheet like any other CSS. And it replaces the import with an object such as `{ card: 'Card_card__a1B2c', featured: 'Card_featured__d3E4f', title: 'Card_title__x7Gq2' }`.

The result is **scoping by construction**: another file's `.title` gets a different generated name, so the two can never collide. There is no runtime cost, because the output is static CSS and a plain object. Specificity stays at one class.

### Features worth knowing

- **`:global(...)`** opts a selector out of renaming, for styling third-party markup or `body` classes: `.wrapper :global(.flatpickr-day) { ... }`.
- **`composes`** reuses another class: `.primary { composes: button; background: blue; }` makes `styles.primary` contain both generated names. It can compose from another file: `composes: button from './Button.module.css';`.
- **Keyframe names and (with some tools) custom property names are scoped too**, avoiding the global keyframe collisions covered in [[b5-keyframes]].
- **Type safety.** Tools can generate TypeScript declarations so `styles.titel` is a compile error; otherwise an unknown key is `undefined` and the element is unstyled.

### Trade-offs

CSS Modules keep the full power of CSS (media queries, pseudo-classes, container queries) with no new syntax to learn and no runtime, which is why they are a common default in React codebases. The costs: styles live in a separate file from the component; dynamic values must go through custom properties or inline styles (`style={{ '--progress': `${pct}%` }}`); and they need a build step, so they do not help plain server-rendered HTML. They solve scoping but not consistency: two components can still use slightly different greys unless shared values come from [[b5-design-systems#b5-design-tokens|design tokens]].

## Utility-First / Tailwind {#b5-tailwind}

**Utility-first CSS** builds interfaces from many small, single-purpose classes, each setting one or two properties, applied directly in the markup: `p-4` for padding, `text-lg` for font size, `rounded-lg` for border radius. **Tailwind CSS** is the most popular utility-first framework. Instead of writing a `.card` rule, you compose the card's look in its class attribute.

```html title="card-tailwind.html"
<article class="rounded-lg border border-gray-200 p-4 shadow-sm hover:shadow-md md:p-6">
  <h2 class="mb-2 text-lg font-semibold text-gray-900">Harbour walk</h2>
  <p class="text-sm text-gray-600">A two-hour route along the old docks.</p>
</article>
```

Variants are prefixes: `hover:` applies on hover, `md:` at the medium breakpoint and up, `dark:` in dark mode, `focus-visible:` on keyboard focus. Arbitrary values in brackets (`w-[37px]`) escape the scale when needed.

### How it works

Tailwind scans your source files for class names and generates CSS only for the ones it finds, so the stylesheet contains just what you use. Each utility is a single class with flat specificity, so conflicts are rare and order is controlled by Tailwind's own layering. Values come from a configured **scale** (spacing steps, a colour palette, type sizes), so `p-4` is always the same spacing everywhere. In Tailwind v4 (released January 2025) the scale is defined in CSS with an `@theme` block and exposed as CSS custom properties, and the build uses a new engine; in v3 it was a JavaScript `tailwind.config.js` file.

Because the scanner looks for complete class names as text, classes built by string concatenation are not found: `` `text-${color}-600` `` produces no CSS. Write full class names, for example by mapping `{ red: 'text-red-600', green: 'text-green-600' }`.

### Why people like it, and what it costs

Utility-first solves the architecture problems differently. **There is nothing to leak**, because no rule targets a component by name. **CSS stops growing** with the codebase, because new components reuse existing utilities. **Deleting a component deletes its styles**, since they live in its markup. And the scale gives **consistency** by default, which is the job design tokens do in other approaches.

The costs are real. Markup becomes long and harder to scan. Repeated combinations must be extracted somewhere, and the recommended place is a component (a React `Button`), not a CSS rule with `@apply`, which re-creates the naming problem. Reading a class list requires learning Tailwind's vocabulary. Complex selectors (styling based on a parent's state, sibling combinators) need variants such as `group-hover:` or arbitrary variants, which are less readable than CSS. Conditional classes need helpers (`clsx`, and `tailwind-merge` to resolve conflicts like `p-2` versus `p-4` when a prop overrides a default).

> [!NOTE] Tailwind does not replace architecture
> A common misconception is that adopting Tailwind means you no longer need to think about CSS structure. You still need decisions about tokens (the theme), component boundaries (where repeated utility combinations live), global layers (base styles, third-party CSS) and conventions for variants. Tailwind moves those decisions; it does not remove them.

## CSS-in-JS Trade-offs {#b5-css-in-js}

**CSS-in-JS** means writing styles inside JavaScript or TypeScript files, usually next to the component, with a library that turns them into real CSS and generates unique class names. Popular libraries include styled-components and Emotion (which generate styles at runtime in the browser) and vanilla-extract, Linaria, Panda CSS and StyleX (which extract static CSS at build time, often called **zero-runtime**).

```jsx title="Button.jsx"
import styled from 'styled-components';

const Button = styled.button`
  padding: 8px 16px;
  border-radius: 6px;
  background: ${(props) => (props.$primary ? 'steelblue' : 'white')};
  color: ${(props) => (props.$primary ? 'white' : 'steelblue')};
`;

export function App() {
  return <Button $primary>Save</Button>;
}
```

This example needs the styled-components package, which the lesson runner does not provide. The library creates a React component. When it renders, it evaluates the template with the current props, hashes the resulting CSS into a class name, inserts a rule for that class into a `<style>` element if it is not there yet, and renders a `<button>` with that class.

### What it gives you

- **Colocation.** The styles live with the component; deleting the component deletes the styles.
- **Scoping.** Generated class names cannot collide, like CSS Modules.
- **Dynamic styles from props and theme**, with the full power of JavaScript, and type checking of style objects in TypeScript-first libraries.

### What runtime CSS-in-JS costs

**Runtime work.** The browser must download the library, and on every render that changes styles it serialises CSS, hashes it and may insert rules. Inserting rules forces the browser to recalculate styles for the page. In a large tree that renders often, this shows up in profiles. The React team's guidance for React 18 introduced `useInsertionEffect` specifically for these libraries, and recommends against injecting styles during render.

**Server rendering complexity.** Styles generated during render must be collected on the server and injected into the HTML, or the first paint is unstyled. Each library needs its own server setup.

**React Server Components.** Runtime CSS-in-JS libraries depend on React context and client-side injection, so they cannot run in Server Components ([[b4-server-components]]); components using them must be client components. This is a major reason many teams moved to build-time solutions or CSS Modules and Tailwind in Next.js App Router projects. Emotion and styled-components still work in client components with extra setup.

**Zero-runtime libraries** keep colocation and type safety but compile styles to static CSS files at build time. The trade-off is that styles must be statically analysable: dynamic values depend on props only through predefined variants or CSS custom properties, not arbitrary runtime expressions.

### When it fits

Runtime CSS-in-JS is still reasonable in client-rendered apps with an existing investment, where heavy theming by props is valuable and performance is acceptable. For new projects, especially server-rendered React, the industry default has shifted to CSS Modules, Tailwind or a zero-runtime library.

## Comparing the approaches

| | BEM | CSS Modules | Tailwind | Runtime CSS-in-JS | Zero-runtime CSS-in-JS |
|---|---|---|---|---|---|
| Scoping | Convention | Build-time renaming | No component selectors | Generated classes | Generated classes |
| Runtime cost | None | None | None | Library + style injection | None |
| Build step | No | Yes | Yes | Library only | Yes |
| Dynamic values | Modifiers, custom properties | Custom properties | Variants, custom properties | Any JS | Variants, custom properties |
| Server Components | Yes | Yes | Yes | Client components only | Yes |
| Main cost | Discipline, verbosity | Separate file | Long class lists | Performance, SSR setup | Static constraints |

All of them combine with layering and design tokens; none of them is complete on its own.

## In real systems

Large codebases usually mix approaches deliberately: a small global layer (reset, base elements, token variables) organised with `@layer`; component styles scoped by one of the methods above; and a design system providing shared components and tokens ([[b5-design-systems]]). Tooling enforces the choice: stylelint rules for naming patterns and banned selectors (IDs, `!important` outside utilities, element selectors inside component files), code review checklists, and visual regression tests that catch unintended changes. Performance work includes inlining critical CSS for the first screen, removing unused CSS, and splitting CSS per route.

## Common mistakes

**Context selectors.** `.sidebar .title` style overrides cause leakage; use a modifier or a dedicated element class.

**Raising specificity to win.** Adding IDs or `!important` to beat another rule starts a war. Fix the order (layers) or the ownership instead.

**Mixing scoping strategies within one component** (half BEM, half Tailwind, plus inline styles) makes it unclear which rule controls what.

**Hard-coded values everywhere.** `#0066cc` in fifty files drifts into five slightly different blues. Use tokens.

**Dynamic Tailwind class names** that the scanner cannot see.

**Choosing runtime CSS-in-JS for a server-rendered React app** without accounting for Server Components and injection costs.

## Interview perspective

"How would you structure CSS for a large app?" is the core question. A strong answer names the problems (leakage, specificity, dead code), then a layered global foundation with `@layer`, a scoping strategy for components with reasons, design tokens as custom properties, and enforcement with linting. Follow-ups include "CSS Modules versus styled-components" (build-time versus runtime, Server Components support, dynamic styling) and "does Tailwind replace architecture?" (no; it moves decisions into the theme and components). Interviewers often show a selector like `.page .card .title a` and ask what is wrong with it: high specificity, coupling to DOM structure, and leakage.

```quiz
Q: In BEM, how should you style a link inside the footer of a `card` block?
- [ ] `.card .footer .link`
- [ ] `.card__footer__link`
- [x] `.card__link`, with a modifier like `.card__link--muted` if it needs a variant
- [ ] `#card-footer a`
> BEM elements belong to the block, not to their DOM parent, so names stay flat and selectors stay
> at one class. Descendant selectors and IDs raise specificity and couple styles to structure;
> nesting element names breaks as soon as the HTML is rearranged.
```

```quiz
Q: Why can a component styled with a runtime CSS-in-JS library such as styled-components not be a React Server Component?
- [ ] Server Components cannot render any CSS
- [x] The library relies on React context and client-side style injection, which Server Components do not support
- [ ] Generated class names are too long for HTML
- [ ] CSS-in-JS only works with class components
> Server Components run only on the server, without state, effects or client context. Runtime
> CSS-in-JS uses context for theming and injects styles while rendering on the client. Server
> Components can use static CSS (Modules, Tailwind, zero-runtime CSS-in-JS) without issue.
```

```quiz
Q: Two rules target the same element: `@layer base { #main a { color: red; } }` and `@layer components { .nav-link { color: blue; } }`, with layers declared as `@layer base, components;`. What colour is the link?
- [ ] Red, because an ID selector has higher specificity
- [x] Blue, because the later layer wins regardless of specificity
- [ ] It depends on which rule appears last in the file
- [ ] Neither, the conflict makes the declaration invalid
> Layer order is compared before specificity in the cascade. Specificity only breaks ties within
> the same layer, so the ID in the earlier `base` layer loses to one class in `components`.
```

## Practice

1. Take a stylesheet with deep descendant selectors and refactor it into BEM, then list which rules could be deleted with each component.
2. Set up `@layer reset, base, vendor, components, utilities;`, import a third-party stylesheet into `vendor`, and override one of its rules with a single class.
3. Build the same card three ways (CSS Module, Tailwind, a zero-runtime or runtime CSS-in-JS library) and compare the emitted CSS size and the developer experience of adding a variant.

## Quick revision {#quick-revision}

- Global CSS problems: leakage, specificity wars, undeletable rules. Fix: flat specificity + one owner per rule.
- ITCSS: settings, tools, generic, elements, objects, components, utilities; reach down, specificity up.
- `@layer`: later layers beat earlier ones regardless of specificity; unlayered beats layered; reversed for `!important`.
- BEM: `block__element--modifier`; one class per selector; flat element names; modifiers with base class; no context selectors; mixes for positioning.
- CSS Modules: `*.module.css`, build-time renamed classes, `:global`, `composes`, zero runtime, dynamic values via custom properties.
- Tailwind: utility classes from a scale, variants (`hover:`, `md:`), generated from scanned full class names; v4 configures with `@theme` in CSS; extract repetition into components.
- CSS-in-JS: colocated, scoped, dynamic; runtime libraries cost JS, style injection and SSR setup and need client components; zero-runtime extracts static CSS.

## Key takeaways {#key-takeaways}

- CSS architecture exists to keep specificity flat and every rule owned, so styles stay predictable and deletable.
- Layer global styles with `@layer` so order, not selector weight, decides conflicts.
- BEM is a zero-tooling convention; CSS Modules make scoping automatic at build time.
- Utility-first CSS removes component selectors and gives consistency through a scale, at the cost of verbose markup.
- Runtime CSS-in-JS trades performance and Server Component compatibility for dynamic, colocated styles; zero-runtime tools narrow that gap.
- Every approach still needs tokens, conventions and enforcement.
