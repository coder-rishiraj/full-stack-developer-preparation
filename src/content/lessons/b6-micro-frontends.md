---
summary: Micro-frontends split one web product into parts that different teams build, test and deploy independently, then compose in the browser or on the server. You will learn how they are integrated, how shared dependencies and design systems are handled, and, just as important, when a well-structured single app is the better choice.
difficulty: advanced
minutes: 50
objectives:
  - Explain the organisational problem micro-frontends solve and the costs they introduce
  - Decide when a modular monolith is better than micro-frontends, using team and release criteria
  - Compare build-time, server-side and runtime integration, including Module Federation and route-based composition
  - Design the contract between a shell and a remote, covering mounting, routing, communication and failure
  - Plan shared dependencies and a design system so users see one consistent product
---

## Introduction

Imagine an online bank whose web app is built by eight teams: accounts, payments, cards, loans, investments, onboarding, support and a platform team. All of them commit to one repository and ship one bundle. A bug in the loans page blocks the release of a payments fix. A dependency upgrade needs sign-off from every team. The build takes forty minutes. Nobody is sure who owns the shared header.

**Micro-frontends** apply the idea behind microservices to the frontend: split the product into vertical slices, usually by business domain, each owned end to end by one team that can build, test and **deploy it independently**. A **shell** (also called the host or container application) loads these slices, called **remotes** or micro-apps, and composes them into what the user experiences as one product.

The important word is *independently*. Micro-frontends are mainly an answer to an organisational problem: many teams blocked by one release train. They are not a performance technique and not a code-quality technique; in most respects they make performance and consistency harder. This lesson teaches how they work and, in the first nested section, when not to use them.

## Before you start

- [[b6-large-app-architecture]] — how a single large app is structured into feature modules; the alternative you compare against.
- [[b6-folder-feature]] — feature-based folders and import boundaries inside one repository.
- [[b4-code-splitting]] and [[b3-code-splitting-browser]] — loading JavaScript on demand with dynamic `import()`, the mechanism runtime integration builds on.
- [[b6-design-systems-sd]] — how a shared component library and design tokens are governed.
- [[b6-performance]] — bundle budgets and Core Web Vitals, which micro-frontends put under pressure.

## The intuition

A shopping mall is a useful picture. The mall (the shell) owns the building, entrances, signage, security and corridors. Each shop (a micro-frontend) is run by its own tenant, who can redecorate or change stock without asking the other shops. Customers still expect one mall: consistent signs, one set of opening hours, the ability to walk between shops without leaving the building.

The analogy shows the two jobs: give tenants autonomy, and keep a coherent experience. It stops working at the walls. Shops are physically isolated, but micro-frontends all run in the same browser tab, sharing one JavaScript global scope, one DOM, one CSS cascade, one URL and the same network connection. Much of micro-frontend engineering is about creating isolation that the browser does not give you for free.

## The core ideas

**Split by business domain, not by technical layer.** A good slice is "Checkout" or "Account settings", owning its UI, its data fetching and often its own backend-for-frontend ([[b6-bff]]). A bad slice is "the header team" and "the forms team", because every feature then needs changes from several teams, which is the coordination micro-frontends were meant to remove.

**The shell owns cross-cutting concerns.** Top-level routing, authentication and the session, global layout and navigation, error containment, telemetry setup and loading of remotes belong to the shell. Remotes own everything inside their area.

**Contracts are public APIs.** What a remote expects from the shell (props, events, a URL prefix, an auth facade) and what it exposes (a `mount` function, a component) is a versioned interface, treated with the same care as a public REST API. Breaking it breaks production without anyone in the remote team noticing until users do.

**Independent deployment needs runtime composition.** If the shell imports remotes as npm packages at build time, a remote change still requires rebuilding and redeploying the shell. True independence means the shell discovers and loads the current version of each remote at runtime, typically from a manifest.

## When Not to Use Microfrontends {#b6-mfe-when-not}

Choosing not to use micro-frontends is often the senior answer. A micro-frontend architecture splits one frontend application into separately deployed parts; this section is about recognising when that split costs more than it returns, and what to do instead.

**The costs are real and immediate.** Each of the following appears on day one, while the benefits only appear once several teams are actually blocked by each other:

- **Performance.** Each remote may ship its own copy of a framework or library unless sharing is carefully configured, and each loads at runtime, adding network round trips before content appears. Loading a remote's manifest, then its entry script, then its chunks can add hundreds of milliseconds on a mobile connection.
- **Consistency.** Separate teams drift: slightly different buttons, spacing, error messages and loading patterns. Users perceive one product and notice.
- **Operational complexity.** More pipelines, more deployable artefacts, version matrices between shell and remotes, and failures that only appear when a particular combination of versions meets in production.
- **Cross-cutting changes become harder.** A change that touches several domains (a new navigation pattern, a framework upgrade, an accessibility fix in shared components) now needs coordinated releases across teams, the exact problem the architecture was meant to remove, only less visible.
- **Debugging.** A stack trace may cross code from three teams deployed at three different times.

**Signals that micro-frontends are the wrong tool:**

| Situation | Better choice |
|---|---|
| One or two teams, or under roughly 20–30 frontend engineers | A single app with feature modules and lint-enforced import boundaries |
| Slow builds are the main complaint | Incremental builds and caching in a monorepo tool (Nx, Turborepo), faster bundlers |
| Teams want different frameworks for preference | Agree on one framework; multiple frameworks multiply bundle size and hiring needs |
| Features share a lot of state and constantly interact | Keep them in one app; splitting creates chatty, fragile cross-app messaging |
| Strict performance budgets, for example a public landing page | Monolith with code splitting per route |
| The goal is "cleaner code" | Modular architecture; deployment topology does not fix code quality |

**The modular monolith.** Most of the benefits people want (clear ownership, separated code, parallel work) come from structuring one application into feature modules with explicit public interfaces, a CODEOWNERS file assigning directories to teams, and lint rules forbidding imports across module internals ([[b6-large-app-architecture]]). Route-level code splitting already means users only download the code for the page they visit. What a modular monolith does not give you is independent *deployment*: everyone still ships together.

**When micro-frontends do fit.** They make sense when several autonomous teams, each owning a clear business domain with limited interaction, are measurably slowed by a shared release process; when a legacy application must be migrated incrementally (the **strangler fig** pattern, where new routes are built in the new stack and served alongside the old app until it can be retired); or when separate products owned by different organisations must appear inside one portal.

> [!INTERVIEW] A good answer to "Should we use micro-frontends?"
> Ask how many teams there are, how often they block each other's releases, and how much their features interact. If the problem is code organisation or build speed, propose a modular monolith first and explain that micro-frontends trade runtime performance and consistency for deployment independence.

## Integration: Build, Runtime & Routing {#b6-mfe-integration}

Integration is how separately built micro-frontends are combined into one page the user sees. The choice of integration method decides whether teams really deploy independently, how fast the page loads and how failures spread. There are three broad families.

### Build-time integration

Each micro-frontend is published as a package (for example to a private npm registry) and the shell lists them as dependencies. At build time the bundler combines everything into one application.

This is the simplest option and gives the best performance: one build, shared dependencies deduplicated by the bundler, full type checking across boundaries. Its fatal weakness for micro-frontends is that **every remote change requires a shell rebuild and release**. Teams are independent in code but coupled in deployment, so this is closer to a modular monolith with extra packaging steps.

### Server-side integration

The page is assembled on the server or at the edge before it reaches the browser. Older techniques include Server-Side Includes and Edge-Side Includes, where the HTML contains placeholders that a server or CDN replaces with fragments fetched from other services. Modern versions use a composition layer or framework features that stitch HTML fragments from several services.

Server composition is good for content-heavy, SEO-sensitive pages because users and crawlers receive complete HTML quickly. Fragments can be cached independently. The costs: each fragment still needs its JavaScript to become interactive, slow fragments delay the page unless the composer streams or times out, and interactive pieces must coordinate after hydration.

### Runtime (client-side) integration

The shell loads each remote's JavaScript in the browser when needed. This is what most people mean by micro-frontends today, because it gives the most deployment independence: a remote team deploys new files and updates a manifest, and the next page load picks them up with no shell release.

Three common mechanisms:

- **JavaScript entry with a mount contract.** Each remote exposes functions such as `mount(element, props)` and `unmount(element)`. The shell loads the script, then calls `mount` into a container element. Frameworks such as single-spa formalise this lifecycle. Because the contract is plain functions, each remote can use any framework internally.
- **Module Federation.** Introduced in webpack 5 and now available for Rspack, Vite (via plugins) and other bundlers. A remote build produces a small `remoteEntry.js` that exposes chosen modules; the shell declares remotes and imports their modules with dynamic `import()` as if they were local. Its key feature is **shared dependency negotiation**, covered in the next section.
- **Web Components.** Each remote registers a custom element (`<billing-app>`), and the shell renders the tag. Custom elements are a browser standard, so they work across frameworks; Shadow DOM can isolate styles. Passing complex data via attributes is awkward, so properties and events form the contract.

**Iframes** are the extreme case: complete isolation of JavaScript, CSS and globals, which is valuable for untrusted or third-party content. The price is poor integration: separate memory and framework copies, awkward sizing, no shared routing, and accessibility problems around focus and screen readers. Communication goes through `postMessage`.

The following program models a shell that loads remotes by route and contains failures. Real code would use dynamic `import()` and DOM elements; here the remotes are async functions and the element is a plain object so the program runs anywhere.

```js title="shell.js"
// Each remote exposes mount/unmount; the shell owns routing and fallbacks.
const remotes = {
  '/billing': async () => ({
    mount: (el, props) => { el.html = `Billing for ${props.user}`; },
    unmount: (el) => { el.html = ''; },
  }),
  '/reports': async () => { throw new Error('manifest 404'); },
};

let current = null;
async function navigate(path, el) {
  if (current) current.unmount(el);
  current = null;
  try {
    const app = await remotes[path]();
    app.mount(el, { user: 'ana' });
    current = app;
  } catch (err) {
    el.html = `Reports is unavailable (${err.message}). Other pages still work.`;
  }
  console.log(path, '->', el.html);
}

const el = { html: '' };
await navigate('/billing', el);
await navigate('/reports', el);
```

```output
/billing -> Billing for ana
/reports -> Reports is unavailable (manifest 404). Other pages still work.
```

Three details carry over to production. The shell always calls `unmount` before mounting another remote, otherwise the old remote's event listeners, timers and subscriptions leak. The props passed in (`user` here) are the only data the remote receives from the shell, which keeps the contract small and explicit. And a failed load produces a contained fallback for that area instead of a blank application; in React the same idea is an error boundary around each remote ([[b6-error-boundaries-sd]]). The fallback message in the example is hard-coded for brevity; a real shell would name whichever remote failed.

### Routing

Routing is where integration most often goes wrong, because there is one URL bar and several applications that want to control it.

The common and robust pattern is **two-level routing**: the shell owns the top-level segment and maps it to a remote (`/billing/*` to Billing, `/cards/*` to Cards); each remote owns the routes below its prefix. The shell passes the base path to the remote so its router generates correct links. Only one history implementation should listen to the browser's `popstate` events at the top level; if two routers both react to back-button presses, they fight and the app flickers or loops.

Navigating *between* remotes must go through the shell (a `navigate` function in the contract or a standard event), not by one remote importing another's routes. Deep links must work: loading `/billing/invoices/42` directly should make the shell load Billing and Billing render invoice 42.

```mermaid title="Runtime composition with route-based loading"
sequenceDiagram
  participant U as User
  participant S as Shell
  participant M as Manifest service
  participant B as Billing remote
  U->>S: Open /billing/invoices/42
  S->>M: Get current remote URLs
  M-->>S: billing -> /billing/v42/remoteEntry.js
  S->>B: Load remoteEntry.js
  S->>B: mount(container, basePath, authFacade)
  B-->>U: Render invoice 42
```

### Communication between parts

Keep cross-remote communication rare and explicit. Preferred options, in order: the **URL** (filters and ids in query strings are shareable and need no shared code); **props and callbacks** from the shell; a small **event bus** using browser `CustomEvent`s with documented, versioned payloads (`cart:item-added`, `{ sku, qty }`). Avoid a single shared global store across remotes; it recreates tight coupling and forces coordinated releases whenever its shape changes. Authentication is provided by the shell as a facade (`getToken()`, `onSignOut`) rather than each remote reading tokens from storage.

### Versioning and deployment

Remotes deploy to immutable, versioned URLs (`/billing/v42/remoteEntry.js`), and a **manifest** maps each remote name to its current version. Releasing means uploading new files, then updating the manifest; rolling back means pointing the manifest at the old version. Set long cache lifetimes for versioned files and a short one for the manifest. Contract tests in CI and runtime checks (validating props the remote receives) catch mismatches between shell and remote versions before users do.

## Shared Dependencies & Design System {#b6-mfe-shared-deps}

Shared dependencies are the libraries several micro-frontends use, such as React, a router, date utilities or the company's component library. The design system is the shared set of components, design tokens and guidelines that makes separately built parts look like one product. Getting both right decides whether a micro-frontend app is fast and coherent or bloated and patchy.

### The duplication problem

If Billing and Cards each bundle their own React, the user downloads React twice. Worse, some libraries break when two copies exist in one page: React hooks fail with an "Invalid hook call" error if a component rendered by one copy of React calls hooks from another, and context providers from one copy are invisible to consumers using the other. Libraries that keep global singletons (a router, a state store, a styling runtime) have the same problem.

### Strategies

- **Module Federation `shared`.** Each build declares shared packages with a semver range, for example React `^19.0.0` with `singleton: true`. At runtime the federation layer picks one version that satisfies the ranges and every remote uses it. With `singleton: true`, if a remote's required range cannot be met, Module Federation still uses the single loaded copy and logs a warning; `strictVersion: true` turns the mismatch into a runtime error instead. Shared modules are loaded asynchronously, which is why federated apps commonly start from an async boundary (`import('./bootstrap')`).
- **Import maps.** A browser standard (`<script type="importmap">`) mapping bare specifiers such as `react` to URLs, so all remotes built as native ES modules import the same file. The platform team controls the map and upgrades in one place.
- **Externals with globals.** Older setups load shared libraries as script tags exposing globals and mark them as externals in each remote's build. It works but is fragile and hard to version.

**Which libraries to share.** Share the framework and anything that must be a singleton (React, React DOM, router, a design-system runtime, the auth client). Do not try to share every utility: sharing a library couples all remotes to one version, and upgrading it becomes a coordinated release. For small libraries, letting each remote bundle its own copy is often the lower-coupling choice.

**Upgrades.** A major version of a singleton (React 18 to 19) is the hardest moment in a micro-frontend system, because every remote must be compatible with the version the shell provides. Plan these as programmes: remotes first support both versions, then the shell switches.

### Design system across remotes

Users should not be able to tell where one team's code ends and another's begins. That requires a shared design system ([[b6-design-systems-sd]]):

- **Design tokens** (colours, spacing, typography, radii) published as CSS custom properties from the shell. Because custom properties inherit through the DOM, remotes pick up theme changes, including dark mode, without a rebuild.
- **A component library** published as a versioned package, used by all remotes, ideally shared at runtime as a singleton when it holds state (for example a toast or modal manager).
- **Shared patterns**: loading skeletons, empty and error states, form validation messages, so that behaviour is consistent, not only visuals ([[b6-ds-adoption]]).

**CSS isolation.** All remotes share one cascade, so a global rule like `button { padding: 0 }` in one remote changes buttons everywhere. Use scoped styles: CSS Modules, a naming prefix per remote, CSS-in-JS with generated class names, or Shadow DOM for web-component remotes. Global resets and base styles belong only to the shell.

**Version drift.** If remotes pin different design-system versions, users see two button styles on one screen. Mitigations include a supported-version window enforced in CI, tokens that come from the shell at runtime, and visual regression tests across the composed app.

> [!WARNING] Accessibility does not compose automatically
> Each remote can pass its own accessibility checks and the whole page can still fail: duplicate `h1` elements, conflicting landmarks, focus lost when a remote mounts or unmounts, or two remotes each listening for the same keyboard shortcut. The shell should own landmarks, the page title and focus management on navigation.

## In real systems

Large organisations with many frontend teams, such as e-commerce companies, banks and enterprise SaaS portals, have published accounts of using micro-frontends, often to migrate a legacy app gradually. Typical production setups combine a shell with two-level routing, Module Federation or import maps for runtime loading, a manifest service with versioned remote URLs, a platform team owning the shell and design system, and per-remote observability tagging errors and performance metrics with the remote name and version ([[b6-observability]]).

## Common mistakes

**Splitting by component rather than by domain.** A "header micro-frontend" changed by every feature means every feature needs two teams. Slice vertically.

**Sharing a global store.** It feels convenient, but every change to its shape becomes a cross-team breaking change. Use the URL, props and versioned events.

**Duplicated React.** Forgetting to share React as a singleton causes "Invalid hook call" errors and doubles payload. Configure shared singletons and test the composed app.

**No failure containment.** One remote failing to load blanks the page. Wrap each remote in an error boundary with a fallback and a retry.

**Assuming independence while coupling deployments.** Build-time integration, a shared state shape, or shell code that imports remote internals all reintroduce lockstep releases.

## Interview perspective

**"How would you migrate a large legacy app to a new framework?"** Describe the strangler fig: put a shell or routing layer in front, move one route at a time to the new stack as a remote, share authentication through the shell, and retire the legacy app when no routes remain.

**"How do remotes talk to each other?"** URL first, then shell-provided props and callbacks, then a documented event bus; no shared mutable store.

**"What about performance?"** Share framework singletons, load remotes per route, preload the likely next remote, set per-remote bundle budgets ([[b6-perf-budgets]]) and measure Core Web Vitals on the composed app, not on each remote alone.

```quiz
Q: A company has one frontend team of eight engineers and complains about slow builds. What should you recommend?
- [ ] Split the app into micro-frontends so each part builds faster
- [x] Keep a single app with feature modules and add incremental build caching
- [ ] Move each page into an iframe
- [ ] Rewrite in a faster framework
> Micro-frontends solve independent deployment for many teams; with one team they add runtime cost and complexity without removing a coordination problem. Build speed is better solved by incremental builds and caching. Iframes add isolation the team does not need.
```

```quiz
Q: Why does build-time integration fail to give true micro-frontend independence?
- [ ] It cannot use more than one framework
- [ ] It does not support code splitting
- [x] Any remote change still requires rebuilding and redeploying the shell
- [ ] It prevents type checking across packages
> Build-time integration bundles remotes into the shell, so deploying a remote's change means releasing the shell. It actually allows type checking and code splitting; its weakness is deployment coupling.
```

```quiz
Q: Two remotes each bundle their own copy of React, and a shared provider from the shell is not visible inside one remote. What is the cause and fix?
- [ ] The provider is rendered too late; move it higher in the tree
- [x] Two React copies have separate contexts; share React as a singleton
- [ ] The remote needs a newer React version
- [ ] Context does not work across routes
> Context, hooks and other React internals belong to one copy of the library. A component rendered by a second copy cannot see providers from the first. Declaring React as a shared singleton makes every remote use the same instance.
```

## Practice

1. For a banking portal with teams for accounts, payments and cards, write the shell-to-remote contract: props, events, base path, auth facade and the fallback behaviour.
2. Extend the shell program above with a second successful remote and check that switching between them calls `unmount` each time.
3. Write the `shared` configuration you would use for React, React DOM, the router and a date library, and justify which ones you made singletons.
4. Write a one-page argument for or against micro-frontends for a 12-engineer startup with one product.

## Quick revision {#quick-revision}

- Micro-frontends: domain-owned slices built and deployed independently, composed by a shell. They solve team coordination, not performance.
- Shell owns routing top level, auth, layout, error containment, telemetry, remote loading; remotes own their domain.
- When not: few teams, heavy shared state, tight performance budgets, build-speed or code-quality goals. Prefer a modular monolith with boundaries and CODEOWNERS.
- When yes: many autonomous domain teams blocked by one release; strangler-fig migration; multi-organisation portals.
- Integration: build-time (simple, fast, deployment-coupled); server-side (SSI/ESI, fragment composition, good for SEO); runtime (mount contract, Module Federation, web components, iframes for strong isolation).
- Routing: shell owns the prefix, remote owns sub-routes; one top-level history listener; cross-remote navigation through the shell; deep links must work.
- Communication: URL, props and callbacks, versioned `CustomEvent`s; no shared global store.
- Deploy remotes to immutable versioned URLs with a manifest; roll back by repointing.
- Shared deps: React and other singletons shared once (Module Federation `shared`, import maps); duplicate React breaks hooks and context. Do not share every utility.
- Design system: tokens as CSS custom properties from the shell, versioned component library, scoped CSS, shell owns landmarks and focus.

## Key takeaways {#key-takeaways}

- Micro-frontends trade runtime performance, consistency and operational simplicity for independent deployment; adopt them only when team coordination is the bottleneck.
- A modular monolith gives most of the ownership and code-separation benefits without the runtime costs.
- Runtime integration is what makes deployment independent; build-time integration does not.
- The shell-to-remote contract (mount lifecycle, base path, props, events, auth facade) is a public API that must be versioned and tested.
- Singleton libraries such as React must be shared exactly once, while small utilities are often better duplicated to avoid coupling.
- A shared design system, scoped CSS and shell-owned accessibility concerns are what make separately built parts feel like one product.
