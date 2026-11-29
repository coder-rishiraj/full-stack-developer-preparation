---
summary: A design system is shared infrastructure for many frontend teams, with tokens as its stable API, components as implementations, and releases, governance and adoption as the hard parts. You will learn how to architect, version, distribute and govern a design system, and how to support overrides and multiple brands without losing consistency.
difficulty: advanced
minutes: 50
objectives:
  - Explain the layers of a design system and why tokens act as its public API
  - Design a token pipeline with primitive, semantic and component tiers and multi-brand output
  - Choose a versioning, deprecation and release strategy for shared components
  - Compare governance models and design a contribution process
  - Design override and theming mechanisms that allow flexibility without breaking consistency
---

## Introduction

When a company has one product and one team, a shared `Button` component is a convenience. When it has eight products, forty teams and three brands, the shared `Button` is **infrastructure**. A change to its padding ships to hundreds of screens. A bug in its focus ring is a bug in every product. A team that cannot get the variant it needs copies the component and starts a fork. And when the brand team changes the primary colour, someone has to find every hard-coded `#1e63d6` across thirty repositories.

A **design system** is the answer to that scale problem: a governed set of **design tokens** (named design decisions such as colours, spacing and type), **accessible primitives** (buttons, inputs, dialogs), **patterns** (forms, empty states, data tables), documentation, and **release contracts** shared by many frontend surfaces. Earlier lessons covered building one ([[b5-design-systems]], [[b5-design-tokens]], [[b4-design-system-integration]]). This lesson looks at it as a **system design** problem: what the public API is, how changes propagate safely, who decides, and how teams adopt it.

The core mental model: **tokens are the stable API; components are implementations that consume tokens and encode interaction semantics.** Keep that in mind and most decisions follow. The nested concepts go deeper: [[b6-token-governance]] covers token architecture, versioning and governance, and [[b6-ds-adoption]] covers adoption, overrides and multi-brand theming.

## Before you start

- **Design tokens and CSS custom properties** — named values and how they reach the browser. See [[b5-design-tokens]], [[b5-custom-properties]] and [[b5-tokens-vs-sass]].
- **Component API design** — props, composition and compound components. See [[b4-reusable-api-design]], [[b4-compound-components]] and [[b4-headless-components]].
- **Cascade layers** — controlling which styles win. See [[b5-cascade-layers]].
- **Frontend component architecture** — boundaries between shared and feature code. See [[b6-component-architecture]].

## The intuition

Think of a city's building code and its standard parts. The code says what a safe stair is (rise, run, handrail height); suppliers sell standard stairs that meet it; architects combine standard parts into buildings that look different. If the city raises the handrail height, the code changes once, suppliers update their parts, and new buildings comply. Nobody measures every staircase by hand.

Tokens are the code's numbers, components are the standard parts, products are the buildings. The analogy stops at upgrades: a city cannot recall built staircases, but software can push a new component version to every product, which is both the power and the danger of a design system.

## The layers

| Layer | What it contains | Changes how often | Who consumes it |
|---|---|---|---|
| **Foundations / tokens** | Colour, spacing, type scale, radius, elevation, motion, breakpoints | Rarely; semantic aliases change more than values | Components, and products directly for layout |
| **Primitives** | Button, Input, Checkbox, Dialog, Tooltip | Occasionally | All products |
| **Patterns** | Form layout, Data table, Empty state, Page header | More often | Products, sometimes as recipes rather than code |
| **Documentation and tooling** | Storybook or docs site, usage guidance, lint rules, codemods, design library (Figma) | Continuously | Designers and engineers |

Lower layers must be the most stable because more depends on them. A token rename touches everything; a pattern tweak touches only the screens that use it.

## Tokens as the public API

A **design token** is a named design decision. The name is the contract; the value is an implementation detail. A product that writes `var(--color-danger)` instead of `#c62828` is saying "use the danger colour, whatever it is", which lets the system change the value, provide a dark-mode value, or swap it per brand.

This is why token **names** carry semantic meaning rather than appearance: `color-danger`, not `color-red`. If danger becomes orange, `color-red: orange` is a lie, and every consumer still has to be audited. Semantic names make the value safely replaceable.

## Components encode behaviour, not only looks

A primitive is not a styled `div`. A `Dialog` component owns focus moving in and returning out, Escape to close, `aria-labelledby`, scroll locking and inert background. A `Combobox` owns keyboard navigation and `aria-activedescendant`. That behaviour is the expensive part to get right, and having it once is the main accessibility benefit of a design system ([[b6-a11y-sd]]). Many systems build primitives on a headless behaviour library and add their own tokens and markup on top.

A small example shows a component consuming semantic tokens through CSS custom properties, with the brand chosen by an attribute on an ancestor:

```jsx title="TokenButton.jsx"
const css = `
  [data-brand="acme"] { --color-action: #1e63d6; --color-on-action: #ffffff; }
  [data-brand="nova"] { --color-action: #b71c1c; --color-on-action: #ffffff; }
  .ds-button {
    background: var(--color-action);
    color: var(--color-on-action);
    border: 0; border-radius: 6px; padding: 8px 16px; font: inherit;
  }
  .ds-button:focus-visible { outline: 3px solid var(--color-action); outline-offset: 2px; }
`;

function Button({ children, ...rest }) {
  // The component knows token names, never brand values.
  return <button className="ds-button" {...rest}>{children}</button>;
}

function App() {
  return (
    <div>
      <style>{css}</style>
      <div data-brand="acme"><Button>Acme action</Button></div>
      <div data-brand="nova" style={{ marginTop: 12 }}><Button>Nova action</Button></div>
    </div>
  );
}
```

The same `Button` renders blue under Acme and red under Nova, because custom properties inherit down the DOM tree and the component only references names. Adding a third brand means adding a token block, not editing the component.

## Tokens, Versioning & Governance {#b6-token-governance}

**Tokens, versioning and governance** are the three mechanisms that keep a shared design system trustworthy as it changes: a token architecture that lets values change safely, a versioning and release process that tells consumers what each change will do to them, and a governance model that decides who can change what and how contributions get in.

### Token tiers

Mature systems organise tokens in three tiers:

1. **Primitive (or global) tokens** — the raw palette and scales: `red-600: #c62828`, `space-4: 16px`. They describe *what values exist*. Products should not use them directly.
2. **Semantic (or alias) tokens** — decisions by purpose: `color-danger: {red-600}`, `color-text-muted`, `space-inset-md`. They describe *what a value is for*. Products and components use these.
3. **Component tokens** (optional) — `button-primary-bg: {color-action}`. They let a single component be tuned without changing the semantic meaning everywhere. Useful for large systems; overkill for small ones.

Themes (dark mode, high contrast) and brands are expressed by **remapping semantic tokens to different primitives**, not by adding new names. The source of truth is usually JSON, often in the W3C Design Tokens Community Group format (objects with `$value` and `$type`), and a build tool such as Style Dictionary transforms it into CSS custom properties, TypeScript constants, iOS and Android resources, and Figma variables, so design and code share one source.

The following script shows the resolution step a token build performs: follow aliases to a final value, apply brand overrides, and fail on mistakes.

```js title="build-tokens.js"
// Three layers: primitive values, semantic aliases, and per-brand overrides.
const primitives = { 'red-600': '#c62828', 'red-700': '#b71c1c', 'blue-600': '#1e63d6',
  'gray-900': '#1a1a1a', white: '#ffffff' };
const semantic = { 'color-danger': '{red-600}', 'color-action': '{blue-600}',
  'color-text': '{gray-900}', 'color-on-action': '{white}' };
const brands = { acme: {}, nova: { 'color-action': '{red-700}' } };

function resolve(name, table, seen = new Set()) {
  if (seen.has(name)) throw new Error(`Alias cycle at ${name}`);
  seen.add(name);
  const value = table[name];
  if (value === undefined) throw new Error(`Unknown token ${name}`);
  const ref = /^\{(.+)\}$/.exec(value);
  return ref ? resolve(ref[1], table, seen) : value;
}

function buildCss(brand) {
  const table = { ...primitives, ...semantic, ...brands[brand] };
  const lines = Object.keys(semantic).map((t) => `  --${t}: ${resolve(t, table)};`);
  return `[data-brand="${brand}"] {\n${lines.join('\n')}\n}`;
}

console.log(buildCss('acme'));
console.log(buildCss('nova'));
try {
  resolve('a', { a: '{b}', b: '{a}' });
} catch (e) {
  console.log(e.message);
}
```

```output
[data-brand="acme"] {
  --color-danger: #c62828;
  --color-action: #1e63d6;
  --color-text: #1a1a1a;
  --color-on-action: #ffffff;
}
[data-brand="nova"] {
  --color-danger: #c62828;
  --color-action: #b71c1c;
  --color-text: #1a1a1a;
  --color-on-action: #ffffff;
}
Alias cycle at a
```

Only semantic tokens are emitted, so products cannot reach primitives. The Nova brand overrides one semantic alias and everything else inherits from the base. The cycle check matters in practice: aliases are edited by many people, and a loop would otherwise hang the build or overflow the stack.

### Automated checks on tokens

Because tokens are the API, the build is where policy is enforced. A typical pipeline validates that every alias resolves, that names follow the convention, and that **required colour pairs meet contrast**. WCAG 2.2 asks for 4.5:1 for normal text and 3:1 for large text and for user-interface components such as input borders and focus indicators:

```js title="contrast-gate.js"
// WCAG 2.x contrast ratio, used as a CI gate on token pairs.
function luminance(hex) {
  const [r, g, b] = [1, 3, 5].map((i) => parseInt(hex.slice(i, i + 2), 16) / 255)
    .map((c) => (c <= 0.04045 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4));
  return 0.2126 * r + 0.7152 * g + 0.0722 * b;
}

function contrast(a, b) {
  const [hi, lo] = [luminance(a), luminance(b)].sort((x, y) => y - x);
  return (hi + 0.05) / (lo + 0.05);
}

const pairs = [
  ['color-on-action', '#ffffff', 'color-action', '#1e63d6'],
  ['color-text', '#1a1a1a', 'surface', '#ffffff'],
  ['color-text-muted', '#9e9e9e', 'surface', '#ffffff'],
];
for (const [fgName, fg, bgName, bg] of pairs) {
  const ratio = contrast(fg, bg);
  const verdict = ratio >= 4.5 ? 'pass' : 'FAIL (needs 4.5:1 for body text)';
  console.log(`${fgName} on ${bgName}: ${ratio.toFixed(2)}:1 ${verdict}`);
}
```

```output
color-on-action on color-action: 5.51:1 pass
color-text on surface: 17.40:1 pass
color-text-muted on surface: 2.68:1 FAIL (needs 4.5:1 for body text)
```

Run per brand and per theme, this stops a rebrand or dark-mode change from shipping unreadable text to every product at once. Fixing `color-text-muted` in one place fixes every screen that uses it.

### Versioning

Design-system packages use **semantic versioning** (semver): `MAJOR.MINOR.PATCH`. The hard part is deciding what counts as breaking, because a design system's API is wider than its TypeScript types:

| Change | Usually | Why |
|---|---|---|
| Fix a bug without changing the API | Patch | Consumers get it safely |
| Add a variant, prop or token | Minor | Additive |
| Remove or rename a prop, component or token | Major | Consumer code stops compiling or styling |
| Change a token's *meaning* (what `color-surface` is for) | Major | Silent visual breakage |
| Change a default (Button now `size="md"` instead of `"sm"`) | Major, or minor behind a flag | Every screen shifts |
| Change DOM structure or class names consumers target | Often major in practice | Overrides that depend on internals break |
| Visual tweak of a value (padding 8px to 10px) | Minor with release notes, or patch | No code breaks, but screenshots change |

The last two rows are why **visual regression testing** (screenshots of every story compared per pull request, with tools such as Chromatic, Percy or Playwright screenshots) is standard: it makes "visually breaking" visible before release. Changelogs generated per change (for example with Changesets in a monorepo) tell consumers what moved.

**Deprecation** keeps majors survivable: mark the old API deprecated in a minor release (a console warning in development, a `@deprecated` JSDoc tag that editors strike through, a lint rule), ship a **codemod** that rewrites usages automatically, publish usage data showing who still depends on it, and remove it in the next major. Supporting the previous major with security and accessibility fixes for a fixed window gives teams time to upgrade.

### Distribution

Common ways a system reaches products:

- **npm packages**: `@acme/tokens`, `@acme/react`, sometimes per-component packages. React is a `peerDependency`, so the product's single copy is used.
- **CSS custom properties** from the tokens package, which also serve non-React surfaces (server-rendered pages, emails with limitations, other frameworks).
- **Web Components** when products use different frameworks; trade-offs include server rendering and form integration.
- **Copy-in source** (the shadcn/ui approach): components are copied into the product's repo and owned there. Maximum flexibility, but upgrades are manual, so central fixes do not propagate.

### Governance

**Governance** answers who decides what goes into the system and how. Three common models:

| Model | How it works | Strength | Risk |
|---|---|---|---|
| **Centralized** | A dedicated team builds and decides everything | Consistency, quality | Becomes a bottleneck; products wait or fork |
| **Federated** | Product teams contribute; a council of representatives decides | Scales with demand, close to real needs | Inconsistency without strong review |
| **Hybrid** | Core team owns foundations and primitives; product teams contribute patterns with core review | Balanced | Needs clear contribution rules |

A practical contribution process: a team proposes a component or change in an RFC with the use case and evidence it is needed in more than one product; the core team reviews API, accessibility and token usage; the contributor builds it with tests, stories and docs; it ships as **experimental** (a separate import path or `unstable_` prefix, outside semver guarantees) until it has proven itself, then graduates to stable. Components needed by only one product stay in that product.

## Adoption, Overrides & Multi-Brand {#b6-ds-adoption}

**Adoption, overrides and multi-brand** cover the consumer side of a design system: getting teams to actually use it, giving them controlled ways to customise it when the standard component does not quite fit, and serving several brands or products from one system. A design system that nobody adopts, or that everyone overrides heavily, delivers none of its promised consistency.

### Adoption is a product problem

Teams adopt a system when it makes them faster than building their own. That means good docs with copyable examples, components that cover real cases (including loading, empty and error states), fast responses to bug reports, and painless upgrades. Mandating the system without those things produces resentful use and quiet forks.

Measure adoption with data rather than surveys. A script that parses product code (for example with a TypeScript or Babel AST) can count imports from the design-system package versus local components with similar names, find raw hex colours and pixel values that bypass tokens, and list which products are on which major version. Tracking these numbers over time shows where migration help is needed, and tells the core team which deprecated APIs are still in use before removing them.

Migration of existing products is usually incremental: new screens use the system; old screens migrate when touched; codemods handle mechanical changes; a lint rule (for example, forbid importing the legacy `Button`) prevents backsliding.

### The override spectrum

Every real product will need something the standard component does not offer. The question is which escape hatches to provide. From most controlled to least:

1. **Props and variants** — `variant="danger"`, `size="sm"`. Fully supported, but every new need becomes a feature request.
2. **Composition and slots** — `<Card><Card.Header>…</Card.Header></Card>`, or an `icon` prop that accepts any element ([[b4-compound-components]]). Flexible without exposing internals.
3. **Token overrides in a scope** — set `--button-primary-bg` on a container to adjust one area. Stays within the token contract.
4. **`className` or `style` pass-through** — products can change anything. Convenient, but any internal DOM change in the system can break those overrides, so treat internals as private and say so.
5. **Headless or "unstyled" primitives** — use the behaviour and accessibility, supply all markup and styling. For truly custom designs.
6. **Fork or copy** — the product owns the code and loses upgrades.

A healthy system offers levels 1 to 3 generously, documents 4 as "at your own risk", provides 5 for edge cases, and treats frequent use of 4 or 6 as a signal that a variant or slot is missing.

**Cascade layers** make level 4 predictable. If the design system ships its CSS inside `@layer ds`, any unlayered product CSS wins over it regardless of selector specificity, so product overrides do not need `!important` or specificity tricks:

```css title="layers.css"
@layer reset, ds, product;

@layer ds {
  .ds-button { padding: 8px 16px; background: var(--color-action); }
}

/* Product code in a later layer wins even with a lower-specificity selector. */
@layer product {
  .checkout-cta { padding: 12px 24px; }
}
```

Layers declared later win over earlier ones, and unlayered styles win over all layers, as covered in [[b5-cascade-layers]].

### Multi-brand and theming

A company with several brands (or white-label customers) wants one component library with different looks. The scalable approach is **token-level theming**: components reference semantic tokens only; each brand and theme is a different mapping from semantic tokens to primitives; the active mapping is selected by an attribute or class on a root element (`data-brand="nova"`, `data-theme="dark"`). The `TokenButton` example earlier shows the mechanism.

Design questions that come up:

- **What may differ per brand?** Colour, typography and radius usually; spacing scale and component behaviour usually not. Limiting brand variation keeps testing tractable: every brand-by-theme combination needs contrast checks and visual tests.
- **How are themes combined?** Brand and mode are orthogonal: `nova + dark` must exist. Generate every combination in the token build rather than hand-writing them.
- **Where is the theme chosen?** For server-rendered apps, set the attribute in the HTML response (from the domain, tenant config or a cookie) to avoid a flash of the wrong theme; reading `prefers-color-scheme` on the server is not possible without a client hint, so a common pattern is an inline script that sets `data-theme` before first paint.
- **Can a subtree use a different theme?** With custom properties, yes: an inverted dark promo band inside a light page is just `data-theme="dark"` on that element.

When brands need genuinely different component structure, not only different tokens, they have stopped being themes; consider separate pattern layers on shared primitives instead of adding brand conditionals inside components.

### Design systems with micro-frontends

When a page is composed from independently deployed parts ([[b6-micro-frontends]]), each part may bundle a different version of the design system. Two versions on one page can mean two copies of React context providers, conflicting global CSS, and slightly different buttons side by side. Mitigations: share the design-system package as a singleton through the module-federation setup, keep tokens as runtime CSS custom properties loaded once by the shell, scope component CSS (class prefixes with the version, or CSS Modules), and set a policy on how many majors may coexist.

## How it works internally

```mermaid title="From token change to product"
flowchart LR
  A["Token JSON change"] --> B["Build: resolve aliases, per brand and theme"]
  B --> C{"Checks: contrast, names, cycles"}
  C -- fail --> X["Block pull request"]
  C -- pass --> D["CSS variables, TS, native, Figma outputs"]
  D --> E["Storybook and visual regression"]
  E --> F["Changeset and semver release"]
  F --> G["Products upgrade, codemods for majors"]
```

At runtime, tokens are CSS custom properties on `:root` or a brand/theme element. Components reference them with `var()`. Because custom properties are inherited and resolved when styles are computed, changing the attribute on the root re-themes the page without re-rendering React components.

## In real systems

Public examples include Material Design, IBM Carbon, Shopify Polaris, Atlassian Design System, GitHub Primer and Adobe Spectrum (with React Aria as its behaviour layer). Common traits: a dedicated core team, token packages generated for several platforms, Storybook or a docs site with live examples, visual regression on every pull request, accessibility testing per component, codemods for majors, and published deprecation timelines. Teams usually keep the system in a monorepo with tokens, components and docs versioned together.

## Trade-offs and alternatives

| Decision | Benefit | Cost |
|---|---|---|
| Strict, centralized system | High consistency | Bottleneck; forks when teams are blocked |
| Federated contributions | Scales, closer to product needs | Needs strong review to avoid drift |
| Component tokens tier | Fine-grained theming | More names to maintain and document |
| `className` escape hatch | Unblocks teams | Couples products to internals |
| Copy-in components | Full control | No central fixes; drift over time |
| Many brands as tokens | One codebase | Test matrix grows with brands times themes |

A design system is not free. For one small product, a few shared components and a tokens file are enough; the full machinery pays off when several teams or products share UI.

## Common mistakes

- **Naming tokens by appearance** (`color-blue`). Use purpose (`color-action`) so values can change.
- **Letting products use primitive tokens.** Then a theme change cannot reach them. Emit and document only semantic tokens.
- **Shipping visual changes as patches without screenshots.** Use visual regression and release notes.
- **Removing APIs without a deprecation window or codemod.** Teams pin old versions and stop upgrading.
- **Building components for one product's need.** Keep them in that product until a second consumer appears.
- **Brand conditionals inside components** (`if (brand === 'nova')`). Express brand differences in tokens.
- **Measuring adoption by opinion.** Scan code for imports, raw values and version spread.

## Interview perspective

**"Design a design system for five products and two brands."** Strong answers cover token tiers and a build that emits per-brand, per-theme CSS variables plus native and design-tool outputs; accessible primitives on a headless layer; packages with semver, changesets, visual regression and codemods; a hybrid governance model with RFCs and experimental status; adoption metrics; an override ladder with cascade layers; and contrast checks per brand and theme in CI.

**"How do you change the primary colour across every product safely?"** Change the semantic token's mapping, run contrast and visual tests for all brand/theme combinations, release as a minor with screenshots in the notes, and let products pick it up through the token package (or at runtime if tokens are loaded centrally).

Follow-ups: what counts as breaking, how to handle a team that needs a variant now, and how micro-frontends affect version skew.

## Practice

1. Define primitive, semantic and component tokens for a button with primary, secondary and danger variants in light and dark themes.
2. Extend the token build script to generate every brand and theme combination and to report unused primitives.
3. Write a deprecation plan for renaming `Button`'s `kind` prop to `variant`, including the codemod's behaviour and timeline.
4. A product team overrides `.ds-card > div:first-child` in 40 places. Propose a system change that removes the need.

```quiz
Q: Why should products consume semantic tokens like `color-danger` rather than primitives like `red-600`?
- [ ] Primitives cannot be CSS custom properties
- [x] Semantic tokens can be remapped per theme or brand, so a change reaches every consumer without code edits
- [ ] Semantic tokens render faster in the browser
> A primitive names a value; a semantic token names a purpose. Remapping `color-danger` for dark mode or another brand updates every use, while code that used `red-600` directly stays red. Performance is the same.
```

```quiz
Q: A release changes the default Button size from small to medium without changing any prop types. How should it be versioned?
- [ ] Patch, because no types changed
- [x] Major, or minor behind an opt-in flag, because every screen using the default changes layout
- [ ] No version change is needed for visual changes
> A design system's API includes defaults and visual contracts, not only types. Changing a default shifts layouts across all consumers, which is a breaking change in practice.
```

```quiz
Q: The design system's CSS is inside `@layer ds`. A product adds an unlayered rule `.cta { padding: 12px; }`. Which padding applies to an element with both `.ds-button` and `.cta`?
- [ ] The design system's, because it was loaded first
- [ ] Whichever selector has higher specificity
- [x] The product's, because unlayered styles win over layered ones regardless of specificity
> Cascade layers are compared before specificity. Unlayered author styles beat every named layer, which gives products a predictable override path without `!important`.
```

## Quick revision {#quick-revision}

- Design system = tokens + accessible primitives + patterns + docs/tooling + release contracts.
- Tokens are the public API; components implement behaviour (focus, keyboard, ARIA) and consume tokens.
- Name tokens by purpose. Tiers: primitive, semantic, optional component. Products use semantic only.
- Themes and brands remap semantic tokens to primitives; select with `data-brand`/`data-theme`.
- Token build (Style Dictionary, DTCG `$value`/`$type` JSON): resolve aliases, detect cycles, emit CSS/TS/native/Figma, check contrast (4.5:1 text, 3:1 large text and UI parts).
- Semver: breaking includes renamed tokens, changed meanings, changed defaults, relied-on DOM. Visual regression on every PR; changesets for notes.
- Deprecate in a minor (warnings, `@deprecated`, lint), codemod, usage data, remove in next major.
- Distribution: npm with React as peer dependency, CSS variables, Web Components, or copy-in source.
- Governance: centralized, federated, hybrid; RFC, review, experimental, stable.
- Adoption: make it faster than DIY; measure by code scanning; migrate incrementally with lint guards.
- Override ladder: props, slots, scoped tokens, `className` (at own risk), headless, fork. `@layer ds` lets product CSS win cleanly.
- Micro-frontends: share DS as singleton, tokens loaded once, scope CSS, limit coexisting majors.

## Key takeaways {#key-takeaways}

- Treat the design system as shared infrastructure with a public API, and design that API around semantic tokens.
- Put policy in the token build: alias resolution, cycle detection and contrast checks for every brand and theme.
- Version against the real contract, which includes defaults and visuals, and support majors with deprecations and codemods.
- Choose a governance model that keeps quality without making the core team a bottleneck.
- Offer graduated escape hatches and treat heavy overriding as feedback about missing variants.
- Express brands and themes as token mappings so one component library serves them all.
