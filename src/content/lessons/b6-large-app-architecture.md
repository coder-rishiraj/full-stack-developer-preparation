---
summary: Large frontend applications stay changeable only when they are cut along business capabilities, render each route with the strategy its users need, and keep dependencies pointing one way. You will learn how to choose between SPA and MPA, between CSR, SSR, SSG and streaming, how to draw feature boundaries in the folder structure, and when describing screens as data pays off.
difficulty: advanced
minutes: 60
objectives:
  - Compare SPA and MPA architectures in terms of first load, navigation, SEO, state and operational cost
  - Choose a rendering strategy (CSR, SSR, SSG, ISR, streaming) per route and justify it with data freshness and personalisation
  - Design a feature-based folder structure with public entry points and an inward dependency rule
  - Decide when config-driven UI is worth its cost and design a safe schema and renderer for it
  - Explain a large-application architecture in a frontend system design interview
---

## Introduction

A frontend that one developer builds in a month can be organised almost any way. The problems start when ten teams work on it for three years. A change to the checkout page breaks the search results because both imported the same "utils" file. The home page ships two megabytes of JavaScript because the admin charts are in the same bundle. Every pull request touches the global store, so every pull request conflicts. Nobody can say who owns the order history page.

**Large-application architecture** is the set of decisions that prevents this: what kind of application it is (one long-lived page, or many server-rendered documents), how each route is rendered, how the code is cut into modules with owners, which way dependencies may point, and which parts of the UI are code versus data. None of these decisions is about a particular component. They decide how expensive every future change will be.

This lesson works through the four big decisions in the order you meet them when designing a product: the application model ([[b6-spa-vs-mpa]]), the rendering strategy ([[b6-rendering-strategy]]), the module boundaries ([[b6-folder-feature]]), and whether parts of the UI should be described as configuration ([[b6-config-driven-ui]]). In a frontend system design interview, these are the decisions an interviewer expects you to make explicitly in the "Architecture" step of the RADIO framework ([[b6-radio-framework]]).

## Before you start

- **Client-side routing** — how the History API lets a page change the URL without a reload. See [[b3-client-side-routing]].
- **SSR and hydration in React** — what it means to render HTML on the server and attach event handlers in the browser. See [[b4-ssr]] and [[b4-hydration]].
- **Code splitting** — loading JavaScript per route with dynamic `import()`. See [[b4-code-splitting]].
- **Core Web Vitals** — LCP, INP and CLS, the metrics that rendering decisions move. See [[b3-core-web-vitals]].

## The intuition

Think of a large application as a city rather than a building. A building has one architect who decides where every room goes. A city has districts (features) owned by different people, shared infrastructure (roads, power: the design system, the HTTP client, authentication), and zoning rules that say what may be built where (the dependency rules). Nobody plans every house. The city works because the rules make each district independently changeable while the infrastructure stays shared.

The analogy has a limit: city districts rarely share data, while features do. The order history feature needs to show product names owned by the catalog. Much of the architecture work is deciding *how* one district may ask another for something, without the two becoming one tangled district.

## SPA vs MPA Trade-offs {#b6-spa-vs-mpa}

The first architectural question is how the browser moves between pages. A **Multi-Page Application (MPA)** treats every page as a separate HTML document: clicking a link makes the browser request a new document from the server, discard the current page, and render the new one. A **Single-Page Application (SPA)** loads one HTML document and a JavaScript application once; after that, clicking a link runs JavaScript that fetches data, updates the URL with `history.pushState`, and re-renders part of the page without a document reload.

### What each model is good at

The MPA's strengths come from the browser doing the work. The first response is complete HTML, so the first contentful paint does not wait for a JavaScript bundle. Crawlers see the content directly. Each navigation starts from a clean slate, so a memory leak on one page cannot accumulate for an hour. The back button, scroll restoration, and link previews work without any code. The cost is that every navigation pays a full round trip and re-parses the shared layout, and state that should survive navigation (an audio player, a half-written comment, a filter panel) has to be stored in the URL, cookies or storage.

The SPA's strengths come from keeping the page alive. After the first load, a navigation only fetches the data that changed, often as a small JSON response, and can show the new screen instantly with cached data. Transitions can animate. Long-lived UI such as a chat panel or a media player survives route changes. The costs are the reverse: the first visit downloads and executes a large bundle before anything useful appears (unless the SPA is also server-rendered), routing, focus management and scroll restoration become the application's responsibility, and memory leaks accumulate in long sessions.

| Concern | MPA | SPA (client-rendered) |
|---|---|---|
| First load | Fast: HTML arrives ready | Slower: download, parse, execute JS, then fetch data |
| Later navigations | Full document round trip | Data fetch only, can be instant from cache |
| SEO | Works by default | Needs SSR/prerendering for reliable indexing |
| Cross-page state | URL, cookies, storage only | Lives in memory across routes |
| Accessibility on navigation | Browser announces new page, resets focus | App must move focus and announce route changes |
| Failure isolation | One page's bug ends at the next navigation | Leaks and broken state persist for the session |
| Deployment | New version on next request | Old bundles keep running in open tabs |

The last row is easy to forget. When you deploy an SPA, users with an open tab still run the old JavaScript. If the old code requests a chunk file that the deployment deleted, the dynamic `import()` fails. Production SPAs keep old hashed assets available for a while and handle chunk-load errors by reloading the page (see [[b3-cache-busting]]).

### The line has blurred

Modern frameworks rarely force a pure choice. Next.js, Remix/React Router and Nuxt render each route on the server for the first request (MPA-like first load and SEO) and then take over navigation in the browser (SPA-like transitions). Browsers have also moved toward MPAs: the **back/forward cache** restores whole pages instantly ([[b3-bfcache]]), Speculation Rules can prerender a likely next page, and cross-document View Transitions (supported in Chromium-based browsers since version 126) animate between documents. So the real question is usually not "SPA or MPA" but **which routes need a persistent client application and which are documents**.

A practical way to decide is to look at the session shape:

- Content-heavy, mostly anonymous traffic arriving from search (a blog, a store's product pages, documentation): document-first, MPA or server-rendered routes, with small islands of interactivity.
- Long, interactive sessions after login (an email client, a design tool, an analytics dashboard): SPA, because navigation speed and preserved state dominate, and SEO does not matter behind a login.
- Mixed products (an e-commerce site with a rich checkout and account area): server-rendered public routes, client-side navigation within the app shell.

> [!INTERVIEW] Say what the session looks like
> "SPA because it is modern" is a weak answer. A strong answer names the traffic: "Most visits are one or two pages from search, so first-load LCP and crawlability dominate; I would server-render product pages and keep client-side navigation for the account area, where sessions are long."

## CSR, SSR, SSG & Streaming Choice {#b6-rendering-strategy}

The **rendering strategy** decides where and when the HTML for a route is produced. It is a per-route decision: one application commonly uses three strategies. The four basic options differ only in *when* the HTML is made and *by whom*.

**Client-Side Rendering (CSR)**: the server sends a nearly empty HTML shell and a JavaScript bundle; the browser runs the bundle, fetches data, and builds the DOM. Nothing meaningful is visible until all three steps finish, so LCP is late on slow devices. CSR is cheap to host (static files on a CDN) and fine for authenticated, highly interactive screens.

**Server-Side Rendering (SSR)**: on each request, the server fetches data and renders the HTML, which the browser displays immediately; the JavaScript bundle then **hydrates** it, attaching event handlers to the existing DOM. Content is visible early and is crawlable, and it can be personalised per user. The costs are server compute per request, a **Time To First Byte (TTFB)** that includes the slowest data fetch, and a window where the page looks interactive but is not yet hydrated.

**Static Site Generation (SSG)**: the HTML is rendered once at build time and served from a CDN. It is the fastest and cheapest option at request time, but the content is as old as the last build and cannot be personalised in the HTML. **Incremental Static Regeneration (ISR)**, a Next.js feature, regenerates a static page in the background after a revalidation period or on demand, so a catalog of a million products does not need a million-page build ([[b4-next-cache-revalidation]]).

**Streaming SSR**: the server sends the HTML in chunks as it becomes ready. The page shell and fast parts arrive first; slow sections render as fallbacks and are replaced when their data arrives, in the same response. In React 18+ this is `renderToPipeableStream` (Node) or `renderToReadableStream` (web streams) combined with `<Suspense>` boundaries, and **selective hydration** lets React hydrate the parts that have arrived, prioritising the part the user interacts with ([[b4-streaming-ssr]], [[b4-selective-hydration]]). Streaming fixes SSR's main weakness: TTFB no longer waits for the slowest query.

### Choosing per route

Two questions decide most cases. **How fresh must the data be?** And **is the HTML the same for every visitor?**

```mermaid title="Choosing a rendering strategy for one route"
flowchart TD
  A{"Same HTML for every visitor?"} -->|yes| B{"How often does content change?"}
  A -->|"no, personalised"| C{"Needs SEO or fast first paint?"}
  B -->|"rarely, at deploy"| D["SSG"]
  B -->|"minutes to hours"| E["ISR / SSG + revalidate"]
  B -->|"every request"| F["SSR, cached at CDN briefly"]
  C -->|yes| G["SSR, stream slow parts"]
  C -->|"no, behind login"| H["CSR in an app shell"]
```

Applied to an online store:

| Route | Freshness | Personalised? | Strategy | Why |
|---|---|---|---|---|
| Marketing home | Changes at deploy | No | SSG | Fastest LCP, CDN only |
| Product page | Price/stock change hourly | No (except cart badge) | ISR + client fetch for stock | Crawlable and cheap; live stock fetched separately |
| Search results | Every query | Partly | SSR with streaming | Shareable URLs need content; slow facets stream in |
| Cart and checkout | Real time | Yes | SSR shell + CSR | Must be correct; no SEO value |
| Order dashboard | Real time | Yes | CSR in app shell | Long sessions, behind login |

Notice the product page row: the static HTML shows the product, and a small client fetch fills in the live stock count. Mixing strategies *within* a page this way is normal. The rule is to make the cacheable part cacheable and fetch only the volatile part per user.

### React Server Components

**React Server Components (RSC)**, stable in React 19 and used by the Next.js App Router, add a dimension: components that run only on the server, read data directly, and send a serialised result rather than their code to the browser. They are not a fifth rendering strategy so much as a way to keep non-interactive code out of the client bundle; a server component tree can be rendered statically, dynamically or streamed ([[b4-server-components]]). For architecture, the consequence is that "server or client" becomes a per-component boundary marked by `"use client"`, and you should keep interactive leaves small so most of the tree ships no JavaScript.

### Costs that are easy to miss

SSR moves work onto servers that must scale with traffic, and a slow backend becomes slow HTML for everyone. Hydration costs CPU on the client roughly in proportion to the amount of rendered UI, which hurts INP on low-end phones; a fully server-rendered page can still have poor interactivity. **Hydration mismatches** (server and client rendering different output, for instance because of `Date.now()` or the user's locale) cause React to discard and re-render the mismatched part ([[b4-hydration-mismatches]]). And personalised SSR responses must never be cached in a shared CDN cache, or one user's page is served to another: mark them `Cache-Control: private` ([[b6-http-cache-strategy]]).

```quiz
Q: A news site's article pages get most of their traffic from search, and articles are edited occasionally after publishing. Which strategy fits best?
- [ ] CSR, because articles are simple
- [ ] SSR on every request, because edits must appear
- [x] SSG with on-demand or periodic revalidation (ISR)
- [ ] Streaming SSR, because it is the newest option
> The HTML is identical for every visitor and changes rarely, so pre-rendering and serving from a CDN gives the best LCP at the lowest cost; revalidation picks up edits without a rebuild. SSR per request would recompute identical HTML for every reader, and CSR would hurt both LCP and crawling.
```

## Feature Boundaries & Folder Structure {#b6-folder-feature}

A **feature boundary** is a line in the code around everything that implements one business capability: its routes, components, data queries, state, and tests. The folder structure is how those boundaries become visible, and the import rules are how they are enforced. The aim is that a team can change "orders" without reading, or breaking, "catalog".

### Layer-first versus feature-first

Small projects usually start **layer-first**: `components/`, `hooks/`, `services/`, `store/`. This groups files by *technical kind*. It feels tidy at 20 files and fails at 2,000, because one product change (say, "add gift wrapping to orders") touches five folders, and nothing stops `components/OrderSummary` from importing `services/catalogInternals`. Everything can depend on everything.

**Feature-first** structure groups files by *capability*:

```text
src/
  app/                  # shell: routing, providers, layout, error boundary
    routes.tsx
  features/
    orders/
      index.ts          # public API: the only file other features may import
      routes/OrderListPage.tsx
      components/OrderRow.tsx
      api/orders.queries.ts
      model/orderStatus.ts
      orders.test.tsx
    payments/
      index.ts
      internal/stripeClient.ts
    catalog/
      index.ts
  shared/
    ui/                 # design-system components, no business logic
    api/                # HTTP client, error envelope, auth header
    lib/                # pure helpers: dates, money formatting
```

Three rules make this work, and the folder names alone do not:

1. **Dependencies point inward.** `app` may import `features`; `features` may import `shared`; `shared` imports nothing above it. If `shared/ui/Header` imports `features/catalog`, every feature now transitively depends on catalog, and the shared layer is no longer shared.
2. **Features talk through public entry points.** Each feature exposes an `index.ts` with the components, hooks and types others may use. Everything else is private. This is encapsulation at the module level, the same idea as `private` fields in a class.
3. **Features do not import each other's internals, and ideally not each other at all.** When orders needs to show a product card, prefer composition in the route (`app` passes a catalog component into an orders slot), an event, or a shared contract type, over orders importing catalog directly. Some direct public-API imports are acceptable; cycles never are.

### Enforcing the rules

Conventions decay unless a tool checks them. The real tools are ESLint rules (`import/no-restricted-paths`, `eslint-plugin-boundaries`), dependency-cruiser, or Nx module-boundary tags in a monorepo. The program below shows the logic such a rule applies, as a self-contained checker you can run:

```js title="boundary-check.js"
function checkImport(fromFile, importPath) {
  const fromFeature = fromFile.match(/^features\/([^/]+)\//)?.[1];
  const target = importPath.match(/^features\/([^/]+)(\/.*)?$/);
  if (!target) return "ok"; // shared/ or third-party
  const [, toFeature, rest] = target;
  if (fromFile.startsWith("shared/")) return `error: shared code imports ${toFeature}`;
  if (toFeature === fromFeature) return "ok";
  if (rest === undefined || rest === "/index") return "ok (public API)";
  return `error: ${fromFeature} reaches into ${toFeature}${rest}`;
}

const cases = [
  ["features/orders/OrderList.tsx", "shared/ui/Button"],
  ["features/orders/OrderList.tsx", "features/orders/api/getOrders"],
  ["features/orders/Checkout.tsx", "features/payments"],
  ["features/orders/Checkout.tsx", "features/payments/internal/stripeClient"],
  ["shared/ui/Header.tsx", "features/catalog"],
];
for (const [from, to] of cases) console.log(`${from} -> ${to}: ${checkImport(from, to)}`);
```

```output
features/orders/OrderList.tsx -> shared/ui/Button: ok
features/orders/OrderList.tsx -> features/orders/api/getOrders: ok
features/orders/Checkout.tsx -> features/payments: ok (public API)
features/orders/Checkout.tsx -> features/payments/internal/stripeClient: error: orders reaches into payments/internal/stripeClient
shared/ui/Header.tsx -> features/catalog: error: shared code imports catalog
```

The fourth case is the one that matters most in practice. Orders importing the Stripe client directly means the payments team cannot replace their provider without breaking orders. Through the public API, payments can expose `startPayment(order)` and change everything behind it.

### State and data ownership follow the same lines

A single global store that every feature writes into recreates the coupling the folders removed. Server data belongs to a query cache keyed per feature (`["orders", filters]`), owned by the feature that defines the query ([[b4-tanstack-query]]). Interaction state stays local to the component that needs it ([[b4-state-colocation]]). Only genuinely cross-cutting state, such as the signed-in user, theme or feature flags, lives in the app shell. See [[b6-state-architecture]] for the full treatment.

### Bigger seams: monorepos and micro-frontends

When teams need to release independently, feature folders can become packages in a monorepo (shared tooling, atomic changes across packages, enforced boundaries by tags), and only at very large scale separately deployed **micro-frontends** composed at runtime ([[b6-micro-frontends]]). Each step up buys team autonomy and costs consistency, bundle duplication and integration testing. Most products never need micro-frontends; good feature boundaries inside one deployable get most of the benefit, and they make a later split possible because the seams already exist.

> [!MISTAKE] A `shared/` folder that becomes a junk drawer
> When moving code into `shared` is the easy way to satisfy the boundary linter, `shared` fills with business logic used by two features. Keep `shared` for code with no product knowledge. Logic that two features need usually belongs to one owning feature, exposed through its public API.

## Config-Driven UI {#b6-config-driven-ui}

**Config-driven UI** means describing a screen, or part of one, as data (JSON from a server or a typed object) and having a generic renderer turn that data into components. Instead of writing a new React component for each onboarding form, you write a renderer once and ship forms as configurations: which fields, in what order, with what validation and visibility rules.

### Why teams do it

The motivation is usually one of three. **Speed of change without a release**: a server-delivered layout can be changed for every user immediately, which matters most for mobile apps where app-store releases are slow, and for marketing pages edited by non-engineers in a headless CMS. **Many similar screens**: an insurance company with 200 quote forms, or an admin tool with 80 entity editors, would otherwise write the same component 200 times. **Experiments and per-market variants**: a/b tests and country-specific fields become config differences rather than branches in code.

The pattern goes by several names depending on scale: schema-driven forms (JSON Schema plus a form renderer), CMS block rendering, and at the far end **Server-Driven UI (SDUI)**, where the backend returns the whole screen as a tree of component descriptions, as Airbnb and Lyft have described for their mobile apps.

### A minimal renderer

The essential parts are a schema, a registry of known field types, conditional visibility, and validation that the renderer owns. This version renders to text so the behaviour is visible in the console; in React each line would be a component chosen from the same registry.

```js title="config-renderer.js"
// A screen described as data; the renderer owns layout, validation and a11y.
const signupConfig = {
  id: "signup-v3",
  fields: [
    { name: "email", type: "email", label: "Email", required: true },
    { name: "plan", type: "select", label: "Plan", options: ["free", "pro"] },
    { name: "company", type: "text", label: "Company",
      visibleWhen: { field: "plan", equals: "pro" }, required: true },
  ],
};

const validators = {
  email: (v) => (/^[^@\s]+@[^@\s]+$/.test(v) ? null : "Enter a valid email"),
  text: () => null,
  select: () => null,
};

function isVisible(field, values) {
  const rule = field.visibleWhen;
  return !rule || values[rule.field] === rule.equals;
}

function render(config, values) {
  const errors = {};
  const lines = [];
  for (const field of config.fields) {
    if (!validators[field.type]) throw new Error(`Unknown field type: ${field.type}`);
    if (!isVisible(field, values)) continue;
    const value = values[field.name] ?? "";
    let error = field.required && value === "" ? `${field.label} is required` : null;
    error ??= value === "" ? null : validators[field.type](value);
    if (error) errors[field.name] = error;
    lines.push(`[${field.type}] ${field.label}: "${value}"${error ? "  <- " + error : ""}`);
  }
  return { lines, valid: Object.keys(errors).length === 0 };
}

for (const values of [
  { email: "ana@example.com", plan: "free" },
  { email: "ana@", plan: "pro" },
]) {
  const { lines, valid } = render(signupConfig, values);
  console.log(lines.join("\n"));
  console.log("valid:", valid, "\n");
}

try {
  render({ fields: [{ name: "dob", type: "date", label: "Birthday" }] }, {});
} catch (e) {
  console.log(e.message);
}
```

```output
[email] Email: "ana@example.com"
[select] Plan: "free"
valid: true 

[email] Email: "ana@"  <- Enter a valid email
[select] Plan: "pro"
[text] Company: ""  <- Company is required
valid: false 

Unknown field type: date
```

Walk through what happened. With `plan: "free"`, the `company` field's `visibleWhen` rule fails, so it is neither shown nor validated; a hidden required field must never block submission. Switching to `pro` makes it appear and become required. The last call uses a type the renderer does not know. Here it throws, which is right during development; in production, an old app version receiving config for a new component type should skip it or render a safe fallback, which is why SDUI schemas carry a version and the client declares which component types it supports.

### Where config-driven UI goes wrong

The danger is that the config grows into a programming language. First comes `visibleWhen`, then `and`/`or`, then computed defaults, then loops, and soon business logic is written in untyped JSON with no debugger, no tests and no code review from engineers. A good rule: **config chooses and arranges; code decides**. Keep the vocabulary small (a fixed set of components and a few declarative rules) and put anything requiring logic into a named, coded component that the config can reference.

Other costs to weigh honestly:

- **Type safety ends at the boundary.** Validate incoming config at runtime with a schema (for example `zod`) and reject or degrade on failure, rather than trusting it.
- **Security.** Never allow config to contain raw HTML or script, or to name arbitrary URLs for actions; a compromised CMS account would become an XSS vector.
- **Accessibility and performance** must live in the renderer. Each field type needs correct labels and error association once, which is an advantage: fix it in the renderer and 200 forms improve.
- **Testing** shifts to the renderer (every component type, every rule) plus contract tests that real configs parse.
- **Server-side validation remains authoritative.** Client rules derived from config are for user experience only.

Choose config-driven UI when the screens are genuinely similar and change more often than the components do. For a handful of bespoke screens, plain components are clearer.

```quiz
Q: A team's form config has gained `if`, `forEach` and arithmetic expressions. What is the main risk?
- [ ] JSON files become too large to download
- [x] Business logic now lives in an untyped mini-language with no tests, tooling or review
- [ ] React cannot render configuration objects
- [ ] Validation can no longer run on the server
> Size is rarely the problem. The real cost is that logic written in config escapes the type checker, debugger, test suite and code review that protect ordinary code. Keep config declarative and move logic into named components the config can reference.
```

## How it fits together

The four decisions interact. The application model decides whether there is a persistent shell. The rendering strategy decides, per route, where HTML comes from, which constrains what each feature may do during render (a server-rendered route cannot read `window`). Feature boundaries decide who owns each route and its data. Config-driven UI is a tool applied inside some features, not an architecture for the whole app.

```mermaid title="A typical large-app shape"
flowchart LR
  subgraph App["app shell (routing, auth, providers, error boundary)"]
  end
  App --> O["features/orders"]
  App --> C["features/catalog"]
  App --> P["features/payments"]
  O -->|"public API only"| P
  O --> S["shared (ui, api, lib)"]
  C --> S
  P --> S
```

## In real systems

Large codebases converge on similar shapes. Shopify's admin, GitHub, and many banking apps use server-rendered or hybrid routes with client navigation inside authenticated areas. Monorepo tooling (Nx, Turborepo) exists largely to enforce feature boundaries and build only what changed. Teams set **route-level performance budgets** (for instance, at most 170 KB of compressed JavaScript for a product page) and fail CI when a feature pushes a route over budget ([[b4-performance-budgets]]). Observability is tagged by route and feature, so an error spike can be routed to the owning team ([[b6-observability]]).

## Trade-offs and alternatives

Every boundary you add has a cost: more files, more indirection, public APIs to maintain. For a small app with one team, a flat structure and one rendering mode are the right choice, and framework conventions (Next.js `app/` routes, for example) may provide enough structure. The architecture should grow when pain appears: cross-team merge conflicts, slow builds, unclear ownership, routes with poor LCP. Introduce boundaries by migrating one feature at a time behind its new public API rather than a big-bang reorganisation.

## Common mistakes

- **Choosing one rendering strategy for the whole app.** Rendering the order dashboard on the server adds cost with no benefit, and rendering the product page on the client loses search traffic. Decide per route.
- **Caching personalised SSR output at the CDN.** One user's name or cart appears for another. Mark personalised responses private, and keep personalisation out of statically generated HTML.
- **Folders without enforcement.** A feature-first tree with no import rules degrades back to a tangle within months. Add a lint rule on day one.
- **Shared global store for server data.** Copying API responses into a global store means hand-written invalidation everywhere; use a query cache owned by the feature.
- **Ignoring old tabs after deployment.** Deleting old chunks breaks open SPA sessions; keep previous assets and handle chunk-load failures with a reload.

## Interview perspective

In a frontend system design interview for something like "design an e-commerce site" or "design a project management tool", the architecture step should cover: the application model with a reason tied to the traffic; a rendering strategy per main route, using freshness and personalisation as the axes; the top-level module breakdown and who owns what; where server state lives and how it is invalidated; and how the system degrades (see [[b6-error-handling]]).

Common follow-ups and what a good answer contains:

- *"How would ten teams work on this?"* Feature ownership, public entry points, lint-enforced boundaries, per-route budgets, possibly a monorepo. Micro-frontends only if teams must deploy independently, with the costs stated.
- *"The product page is slow on mobile. What do you change?"* Measure first (LCP element, TTFB, JS size); move to SSG/ISR, stream slow sections, cut hydration cost by shipping less client code.
- *"Marketing wants to change the home page without deploys."* CMS-backed config-driven blocks with a fixed component vocabulary, schema validation, and a fallback for unknown blocks.

## Practice

1. Take an app you know (a food-delivery app, say) and fill in the route table from the rendering section: freshness, personalisation, strategy and reason for at least five routes.
2. Extend `boundary-check.js` so that features may import only from an allow-list, for example orders may use payments but catalog may not.
3. Add a `minLength` rule and a `number` field type to the config renderer. Then add an `options` URL that the renderer fetches, and list what could go wrong with that design.
4. Sketch the folder structure for a project management tool with boards, tasks, comments and notifications. Which feature owns the "assignee avatar" component, and why?

## Quick revision {#quick-revision}

- MPA: each navigation is a new document. Fast first load, SEO and isolation by default; slower navigations, no in-memory state across pages.
- SPA: one document, JS routing. Fast later navigations, persistent state; heavy first load, app owns focus/scroll/announcements, old tabs run old code.
- Most modern apps are hybrid: server-render first request, client-navigate afterwards. Decide per route.
- CSR: HTML built in the browser. Cheap hosting, late LCP, poor default SEO.
- SSR: HTML per request, then hydration. Early content, personalisation, server cost, TTFB bound by slowest fetch.
- SSG: HTML at build time on a CDN. Fastest; stale until rebuild. ISR revalidates in the background.
- Streaming SSR: send shell first, stream Suspense sections as data arrives; selective hydration.
- Choose with two axes: freshness and whether HTML is the same for all visitors. Never cache personalised HTML publicly.
- Feature-first folders, inward dependencies (app → features → shared), public `index.ts` per feature, lint-enforced.
- Server data in feature-owned query caches; local UI state colocated; only cross-cutting state global.
- Config-driven UI: config chooses and arranges, code decides. Validate config, version it, fallback for unknown types, no raw HTML.

## Key takeaways {#key-takeaways}

- Architecture is about how expensive future changes are, not about any single component.
- SPA versus MPA is a question about session shape; most products are hybrids that decide per route.
- Rendering strategy follows data freshness and personalisation; mixing static HTML with small client fetches is normal.
- Feature boundaries only work when dependency direction and public entry points are enforced by tooling.
- Config-driven UI pays off for many similar, frequently changing screens, provided the config stays declarative.
- Start simple and add seams when real pain appears, migrating one feature at a time.
