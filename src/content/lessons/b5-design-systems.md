---
summary: A design system is the shared set of tokens, components, patterns and guidance that lets many teams build consistent, accessible interfaces quickly. You will learn what goes into one, how design tokens carry decisions from design files to code, how components and their APIs are designed, and how versioning and governance keep the system alive.
difficulty: intermediate
minutes: 45
objectives:
  - Explain what a design system contains beyond a component library
  - Design a token structure with primitive, semantic and component tiers
  - Implement tokens as CSS custom properties, including theming and dark mode
  - Design component APIs with variants that are hard to misuse and accessible by default
  - Plan versioning, documentation and governance so teams adopt the system instead of forking it
---

## Introduction

Look across a large product without a design system and you find seven slightly different blue buttons, three modal implementations (one of which traps keyboard focus correctly), spacing values of 14, 15 and 16 pixels used interchangeably, and a dark mode that half the screens forgot. Each team made reasonable local choices. Together they produce an interface that feels inconsistent, repeats accessibility bugs, and costs every team time rebuilding the same pieces.

A **design system** is the shared foundation that prevents this. It is a set of decisions (colours, type, spacing, motion), the reusable components that apply those decisions, documentation on how to combine them, and the process that keeps all of it maintained. Material Design (Google), Carbon (IBM), Polaris (Shopify), Primer (GitHub) and Fluent (Microsoft) are well-known public examples.

The key point is that a design system is **not just a component library**. A library of React components without shared tokens, guidance and ownership drifts as quickly as no library at all. This lesson covers the parts, then teaches the foundation, [[b5-design-systems#b5-design-tokens|design tokens]], in depth.

## Before you start

- [[b5-custom-properties]] — tokens are usually delivered to the browser as CSS custom properties.
- [[b5-css-architecture]] — scoping and layering approaches that a system's components use internally.
- [[b4-component-architecture]] and [[b4-composition]] — component API design in React.
- [[b5-accessibility]] — a design system is where accessibility is fixed once for everyone.

## The intuition

Think of a design system as a well-run kitchen. The **tokens** are the pantry staples with fixed labels: everyone uses "brand blue" from the same jar instead of mixing their own. The **components** are prepared bases (stocks, sauces) made to a tested recipe, so each cook starts from something correct. The **documentation and patterns** are the recipe book that says how bases combine into dishes. The **governance** is the head chef deciding what goes on the shelves and when a recipe changes. A cook can still make a special dish, but the default path is fast and consistent.

## What a design system contains

| Layer | What it is | Example |
|---|---|---|
| Foundations / tokens | Named design decisions | `color.action.primary`, `space.4`, `radius.md` |
| Components | Reusable, accessible UI building blocks | `Button`, `TextField`, `Dialog`, `Tabs` |
| Patterns | Documented combinations for common tasks | Form layout and validation, empty states, navigation |
| Guidelines | When and how to use things, content and tone | "Use one primary button per view" |
| Design assets | The same pieces in the design tool | Figma library with variables and components |
| Tooling and process | Delivery and maintenance | Packages, Storybook, visual tests, versioning, contribution model |

Most failed design systems invested in one row (usually components) and neglected the rest.

## Design Tokens {#b5-design-tokens}

**Design tokens** are named values that store visual design decisions — colours, spacing, font sizes, radii, shadows, durations — in one platform-neutral source, from which the values for every platform (CSS, iOS, Android, design tools) are generated. Instead of `#0066cc` appearing in hundreds of files, code refers to a name like `color-action-primary`, and the value lives in exactly one place.

### Why name a value

A raw value says *what*; a token says *why*. `#0066cc` could be a link colour, a primary button, or a chart series; if the brand colour changes, you cannot safely find-and-replace it because some uses should change and others should not. `color-action-primary` says this is the colour of primary actions, so a rebrand changes the token and every primary action updates, while the chart colour (a different token with the same value today) stays. Tokens also make the allowed set explicit: if spacing tokens are 4, 8, 12, 16, 24 and 32 pixels, a 15-pixel gap becomes visibly wrong in review.

### Tiers

Mature systems organise tokens in tiers, each referring to the tier below:

| Tier | Also called | Describes | Example |
|---|---|---|---|
| Primitive | Global, base, reference | The raw palette and scales | `blue-600: #0066cc`, `space-4: 16px` |
| Semantic | Alias, system | A purpose | `color-action-primary: {blue-600}`, `color-text-muted: {gray-600}` |
| Component | Specific | One component's use | `button-primary-bg: {color-action-primary}` |

Components should use semantic (or component) tokens, never primitives directly. That indirection is what makes theming possible: a dark theme or a second brand only remaps semantic tokens to different primitives, and no component code changes. Component tokens are optional; many systems stop at semantic tokens to keep the number manageable.

### Tokens in CSS

On the web, tokens are usually delivered as CSS custom properties:

```css title="tokens.css"
:root {
  /* primitives */
  --blue-600: #0066cc;
  --blue-300: #6aa9f0;
  --gray-50: #f9fafb;
  --gray-900: #111827;
  --space-2: 8px;
  --space-4: 16px;
  --radius-md: 6px;

  /* semantic */
  --color-bg: var(--gray-50);
  --color-text: var(--gray-900);
  --color-action-primary: var(--blue-600);
}

[data-theme="dark"] {
  --color-bg: var(--gray-900);
  --color-text: var(--gray-50);
  --color-action-primary: var(--blue-300);
}

.button-primary {
  padding: var(--space-2) var(--space-4);
  border-radius: var(--radius-md);
  background: var(--color-action-primary);
  color: var(--color-bg);
}
```

Switching `data-theme="dark"` on the `<html>` element changes the semantic tokens, and because custom properties are inherited and resolved at computed-value time, every component updates without new CSS. The same mechanism supports a user-chosen theme, a `prefers-color-scheme` default (re-declaring the semantic tokens inside `@media (prefers-color-scheme: dark)`), or a sub-brand on part of a page. Custom properties also make tokens available to JavaScript and to scoped components in any styling approach (CSS Modules, Tailwind v4's `@theme`, CSS-in-JS). Details of inheritance and fallbacks are in [[b5-custom-properties]].

### A single source of truth

Writing tokens by hand in CSS works for one platform. Systems that serve web and native apps store tokens in a neutral format, usually JSON, and generate outputs. The W3C Design Tokens Community Group format is the emerging standard for this: each token has a `$value` and a `$type`, and references use curly braces.

```json title="tokens.json"
{
  "color": {
    "blue-600": { "$type": "color", "$value": "#0066cc" },
    "action": {
      "primary": { "$type": "color", "$value": "{color.blue-600}" }
    }
  },
  "space": {
    "4": { "$type": "dimension", "$value": "16px" }
  }
}
```

A build tool such as Style Dictionary reads this and emits CSS custom properties, a TypeScript constants file, Swift and Kotlin values, and so on. Design tools close the loop: Figma variables can mirror the same tokens (synchronised through plugins or Figma's API), so designers and engineers use the same names. The pipeline is: token source in version control → build → platform packages → applications, with design files reading the same source.

```mermaid title="Token pipeline"
flowchart LR
  A["tokens.json in git"] --> B["Build tool (Style Dictionary)"]
  B --> C["CSS custom properties"]
  B --> D["TypeScript constants"]
  B --> E["iOS / Android values"]
  A <--> F["Figma variables"]
  C --> G["Web components and apps"]
```

### Naming and pitfalls

Good token names follow a consistent order, such as category-concept-property-variant-state (`color-action-primary-hover`). Names describe purpose, not appearance: `color-danger`, not `color-red`, because the danger colour might not always be red. Common pitfalls are **too many tokens** (every one-off value tokenised, which recreates the chaos with longer names), **components using primitives** (which breaks theming), **drift between design and code** when the design tool and the code each keep their own copy, and **tokens nobody enforces** (a stylelint rule can reject raw colour values in component code).

## Components

Components are where the system becomes useful day to day. Good system components share three properties.

**Accessible by default.** A `Dialog` traps and restores focus, closes on Escape, labels itself and makes the background inert. A `Button` is a real `<button>`. When every team uses these, an accessibility fix lands everywhere with one release, which is one of the strongest arguments for a system. See [[b5-accessibility]] and [[b5-aria]].

**APIs that encode the design rules.** Props expose the allowed choices, not raw styles:

```tsx title="Button.tsx"
import { useState, type ReactNode } from 'react';

type ButtonProps = {
  variant?: 'primary' | 'secondary' | 'danger';
  size?: 'sm' | 'md';
  loading?: boolean;
  onClick?: () => void;
  children: ReactNode;
};

const styles = {
  primary: { background: '#0066cc', color: 'white' },
  secondary: { background: 'white', color: '#0066cc' },
  danger: { background: '#b91c1c', color: 'white' },
} as const;

function Button({ variant = 'primary', size = 'md', loading = false, onClick, children }: ButtonProps) {
  return (
    <button
      type="button"
      onClick={onClick}
      disabled={loading}
      aria-busy={loading}
      style={{
        ...styles[variant],
        border: '1px solid #0066cc',
        borderRadius: 6,
        padding: size === 'sm' ? '4px 8px' : '8px 16px',
      }}
    >
      {loading ? 'Saving…' : children}
    </button>
  );
}

export default function App() {
  const [saving, setSaving] = useState(false);
  return (
    <div style={{ display: 'flex', gap: 8 }}>
      <Button loading={saving} onClick={() => setSaving(true)}>Save</Button>
      <Button variant="secondary" size="sm">Cancel</Button>
      <Button variant="danger">Delete</Button>
    </div>
  );
}
```

The preview renders three buttons; clicking Save disables it and shows "Saving…". The inline styles stand in for token-based CSS so the example runs on its own. The design point is the props: `variant` is a union of three names, so a fourth colour is a type error, not a silent inconsistency. Consumers say what a button *is* (`danger`), and the system decides what that looks like.

**Composable rather than configurable.** A component with forty props for every layout case becomes impossible to maintain. Systems prefer composition: compound components (`<Tabs><Tabs.List>…</Tabs.List><Tabs.Panel>…</Tabs.Panel></Tabs>`), slots for children, and headless primitives (behaviour and accessibility without styles) for teams that need custom visuals; see [[b4-compound-components]] and [[b4-headless-components]]. An escape hatch such as `className` is usually allowed, but its use is worth tracking because it signals missing variants.

## Documentation, testing and delivery

A component that is not documented is not used. **Storybook** is the common tool: each component has stories (rendered examples of each variant and state), props tables, usage guidelines and accessibility notes. Stories double as tests: visual regression services (Chromatic, Percy, or Playwright screenshot comparisons) compare screenshots of every story on every pull request, catching unintended visual changes, and accessibility checkers such as axe can run against each story.

The system is published as versioned packages (for example `@acme/tokens` and `@acme/react`) following **semantic versioning**: patch for fixes, minor for new backwards-compatible features, major for breaking changes. A breaking change, such as renaming `variant="danger"` to `tone="critical"`, should come with a deprecation period in which both work and the old one warns, a migration guide, and ideally a **codemod** (an automated code transformation, written with tools like jscodeshift) that updates consumers' code.

## Governance and adoption

Governance answers "who decides what goes into the system, and how do teams contribute?". Common models are a **centralised** team that builds everything, a **federated** model where product teams contribute under review, and hybrids. A typical contribution flow: a team proposes a component or change (often a lightweight Request for Comments (RFC)), the system team checks whether an existing component covers it, the component is built to the system's standards with stories and tests, and it is released.

Adoption is the real measure of success. Teams fork or bypass a system when it is slow to change, missing what they need, or hard to use. Healthy systems track adoption (which package versions each app uses, how many raw `<button>` elements or hard-coded colours remain, lint warnings), keep a public roadmap, and treat product teams as customers.

## Trade-offs: build, buy or adapt

| Option | Good when | Costs |
|---|---|---|
| Build your own | Strong brand needs, many products, budget for a team | Large upfront and ongoing investment |
| Adopt a public library (MUI, Chakra, Mantine) | Speed matters more than unique look | Customising deeply fights the library; upgrades follow their schedule |
| Headless primitives + own styles (Radix, React Aria) | Want custom visuals with proven accessibility | Still must build tokens, styling and docs |
| Copy-in components (shadcn/ui style) | Want ownership of code with a head start | Upstream fixes do not arrive automatically |

A single prototype or landing page does not need a design system; a handful of tokens is enough. The investment pays off when several teams or products share an interface.

## Common mistakes

**Treating it as a component library only**, with no tokens, guidance or ownership.

**Components consuming primitive tokens**, which breaks theming and dark mode.

**Breaking changes without migration paths**, which teaches teams to pin old versions forever.

**Over-abstracted APIs** that try to cover every case with props.

**Leaving accessibility to consumers**, which repeats the same bugs in every app.

**Design and code drifting** because the Figma library and the code keep separate values.

## Interview perspective

"What is a design system?" expects tokens, components, patterns, documentation and governance, not just "a component library". "How do you prevent drift?" expects a single token source generating code and design variables, lint rules against raw values and raw elements, visual regression testing and adoption metrics. "How would you ship a breaking change to `Button`?" expects a major version, deprecation warnings during a transition period, a migration guide and a codemod. "Build or buy?" expects trade-offs tied to team size, brand needs and accessibility requirements.

```quiz
Q: Why should components use semantic tokens such as `--color-action-primary` rather than primitives such as `--blue-600`?
- [ ] Semantic tokens render faster in the browser
- [x] Themes and rebrands remap semantic tokens to different primitives without changing component code
- [ ] Primitive tokens cannot be stored as CSS custom properties
- [ ] Browsers do not support nested `var()` references
> The indirection is the point: dark mode can set `--color-action-primary` to a lighter blue and
> every component follows. A component that used `--blue-600` directly would stay dark blue in dark
> mode. Performance is not the reason, and both tiers work as custom properties.
```

```quiz
Q: A design system needs to rename `variant="danger"` to `tone="critical"` on `Button`. Which release plan is best?
- [ ] Rename it in a patch release so everyone gets it quickly
- [ ] Rename it in a minor release and note it in the changelog
- [x] Support both with a deprecation warning, then remove the old prop in a major release with a migration guide and codemod
- [ ] Keep both props forever to avoid breaking anyone
> Removing a prop breaks consumers, so semantic versioning requires a major version. A transition
> period and a codemod make upgrading cheap. Patch and minor releases promise compatibility, and
> keeping both forever makes the API confusing and the code harder to maintain.
```

## Practice

1. Define primitive and semantic colour tokens for light and dark themes as custom properties, and build a card that switches themes with a `data-theme` attribute.
2. Write a `tokens.json` in the Design Tokens Community Group format and list what outputs a build would need for a web app and an iOS app.
3. Design the TypeScript props for a `TextField` (label, help text, error, sizes) that make an unlabelled field impossible.

## Quick revision {#quick-revision}

- Design system = tokens + components + patterns + guidelines + design assets + process; not just a component library.
- Tokens: named design decisions in one source; names describe purpose (`color-danger`, not `color-red`).
- Tiers: primitive (palette) → semantic (purpose) → component (optional); components use semantic tokens.
- Web delivery: CSS custom properties; themes remap semantic tokens under `[data-theme]` or `prefers-color-scheme`.
- Source format: JSON (W3C Design Tokens Community Group, `$value`/`$type`, `{references}`); Style Dictionary generates platform outputs; Figma variables mirror them.
- Components: accessible by default, variant props that encode rules, composition over configuration.
- Storybook for docs; visual regression and axe on stories; semver; deprecations, migration guides, codemods.
- Governance: centralised or federated contribution, RFCs, adoption metrics.

## Key takeaways {#key-takeaways}

- A design system shares decisions, not only code: tokens, components, guidance and ownership together.
- Design tokens turn raw values into named, purposeful decisions with one source of truth.
- The primitive-to-semantic indirection is what makes theming and rebrands cheap.
- System components should make the right thing easy: accessible, constrained by variants, composable.
- Versioning with migration support and good governance decide whether teams adopt the system or fork it.
