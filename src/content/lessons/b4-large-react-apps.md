---
summary: A large React application is one where many people, many features and many years of change meet real users on real devices. You will learn the practices that keep such an app fast, observable and changeable — performance budgets, error monitoring, analytics and disciplined refactoring — and how they fit together into a feedback loop.
difficulty: advanced
minutes: 65
objectives:
  - Explain what changes when a React app grows in code size, team size and user count
  - Set and enforce performance budgets for bundle size and Core Web Vitals in CI and in production
  - Design error monitoring and observability for a React app, including source maps, context and React 19 root error callbacks
  - Integrate analytics with a typed event layer that respects privacy and does not slow the app
  - Plan incremental refactoring of a large codebase using tests, codemods and the strangler pattern
---

## Introduction

A React app with five screens and one developer can be held in one person's head. When something is slow, they notice. When something breaks, a user emails them. When they want to change the folder structure, they do it in an afternoon.

Now multiply. Two hundred screens, forty engineers in six teams, a million users on phones ranging from flagships to five-year-old budget Android devices, and code that has been changing for four years. No one can hold the app in their head. Performance degrades a few kilobytes at a time, each addition reasonable on its own. Errors happen on device and browser combinations no developer uses. Product managers want to know whether the new onboarding flow works, and nobody can answer. And the codebase contains three generations of state management, because every rewrite stopped halfway.

**Large-scale React application structure** is about the practices that keep such an app healthy. The structural foundations — feature folders, boundaries, dependency rules — are in [[b4-component-boundaries]], and the shared systems such as the data layer and error architecture are in [[b4-production-ui-architecture]]. This lesson adds the four practices that only become necessary at scale:

- **Performance budgets** — agreed limits that stop performance from eroding.
- **Observability and error monitoring** — knowing what is happening on users' devices.
- **Analytics integration** — measuring how the product is used, without harming performance or privacy.
- **Maintainability and refactoring** — changing a large codebase safely, a piece at a time.

What ties them together is a **feedback loop**: you cannot keep a large app fast, correct and useful by inspection, so you measure it continuously and let the measurements drive decisions.

## Before you start

- **Component boundaries and feature organisation** — see [[b4-component-boundaries]].
- **Error boundaries** — see [[b4-error-boundaries]].
- **Code splitting and lazy loading** — see [[b4-code-splitting]] and [[b4-lazy-loading]].
- **Core Web Vitals** — what LCP, INP and CLS measure. See [[b3-core-web-vitals]].
- **Testing basics** — see [[b4-testing-philosophy]].

## The intuition

Think of a city rather than a house. A house can be maintained by its owner walking around and fixing what they see. A city needs systems: building codes that limit what can be built (budgets), sensors and emergency reporting (monitoring), census data on how people use streets and services (analytics), and a way to replace water pipes neighbourhood by neighbourhood while people keep living there (incremental refactoring). No one plans to demolish the city and rebuild it overnight.

The analogy has one limit worth noting: a city's problems are visible to inspectors walking the streets. Many of a web app's problems are only visible on users' devices — slow phones, flaky networks, browser extensions. That is why measurement from real users, not just from developer machines, is central to everything below.

## What changes at scale

Three kinds of growth create different problems:

| Growth | Problem it creates | Practice that answers it |
|---|---|---|
| Code size | Bundles grow; builds slow; nobody knows all the code | Budgets, code splitting, boundaries |
| Team size | Conflicting changes; inconsistent patterns; unclear ownership | Feature ownership, lint rules, design system, refactoring discipline |
| User base | Rare bugs become frequent; device diversity; decisions need data | Monitoring, Real User Monitoring, analytics |

A useful fact to remember: with a million sessions a day, a bug that affects one session in ten thousand happens a hundred times a day. At scale, "rare" problems are daily problems, and only systematic measurement finds them.

## Performance Budgets {#b4-performance-budgets}

A **performance budget** is an agreed, measurable limit on something that affects speed — such as "the JavaScript for the home route is at most 170 KB compressed" or "Largest Contentful Paint is under 2.5 seconds for 75% of real users" — that the team checks automatically and treats as a failure when exceeded. Budgets exist because performance rarely collapses in one change; it **erodes** in many small ones, each of which looks harmless.

### Why erosion happens

Imagine the bundle is 200 KB. A developer adds a date library (+20 KB) for one formatting call. Another adds an animation package (+30 KB). A third imports a whole icon set instead of individual icons (+50 KB). Each change passes code review because each reviewer sees one small addition. Six months later the bundle is 400 KB, and on a mid-range phone the page takes twice as long to become interactive. Nobody made a bad decision; nobody was checking the total.

A budget turns the total into a check that runs on every change. The question in review shifts from "is this addition reasonable?" to "this addition exceeds the budget — what do we remove, split or lazy-load to pay for it?"

### Kinds of budget

Budgets come in three kinds, from most direct to most user-centred:

| Kind | Example | Measured |
|---|---|---|
| Quantity | JS per route ≤ 170 KB gzip; ≤ 3 web fonts | At build time, in CI |
| Lab timing | Lighthouse performance score ≥ 90; Total Blocking Time ≤ 200 ms | In CI on a simulated device |
| Field (user-centric) | LCP ≤ 2.5 s, INP ≤ 200 ms, CLS ≤ 0.1 at the 75th percentile | From real users in production |

The field thresholds in the last row are Google's published "good" thresholds for the **Core Web Vitals**: **Largest Contentful Paint (LCP)** measures when the main content appears, **Interaction to Next Paint (INP)** measures how quickly the page responds to input (it replaced First Input Delay as a Core Web Vital in March 2024), and **Cumulative Layout Shift (CLS)** measures unexpected movement. They are assessed at the 75th percentile of page loads, so a budget on them means three quarters of real visits must meet the threshold.

Quantity budgets are the easiest to enforce because they are deterministic: the same code produces the same bundle size every time. Field budgets are the ones that actually matter to users, but they can only be observed after release. Teams use both: quantity budgets as the gate in CI, field budgets as the alarm in production.

The `170 KB` figure is a commonly cited starting point from web performance guidance for JavaScript on a mid-range mobile device, not a rule; choose numbers from your own current measurements and your users' devices. A practical method is to measure today's size, set the budget slightly above it so it stops growth immediately, and lower it as improvements land.

### Enforcing a quantity budget

Tools such as **size-limit**, **bundlesize** and **bundlewatch** compare built files with limits, and Lighthouse CI accepts a budget file. The underlying idea is small enough to write yourself:

```js title="check-budget.js — fail the build when a route exceeds its budget"
import { gzipSync } from 'node:zlib';

// In CI these would be read from the build output directory.
const builtFiles = {
  'home.js': 'x'.repeat(120_000),
  'checkout.js': Array.from({ length: 60_000 }, (_, i) => i.toString(36)).join(','),
};

const budgetsKb = { 'home.js': 20, 'checkout.js': 100 };

let failed = false;
for (const [file, limitKb] of Object.entries(budgetsKb)) {
  const kb = gzipSync(builtFiles[file]).length / 1024;
  const ok = kb <= limitKb;
  if (!ok) failed = true;
  console.log(`${ok ? 'PASS' : 'FAIL'} ${file}: ${kb.toFixed(1)} KB gzip (budget ${limitKb} KB)`);
}
process.exitCode = failed ? 1 : 0;
console.log(failed ? 'Budget exceeded' : 'All budgets met');
```

```output
PASS home.js: 0.1 KB gzip (budget 20 KB)
FAIL checkout.js: 128.0 KB gzip (budget 100 KB)
Budget exceeded
```

Three details make this realistic. Sizes are measured **compressed**, because that is what crosses the network (Brotli is common in production; gzip is a standard proxy). The check is **per route or entry**, because users download the code for the page they visit, not the whole app. And it sets a **non-zero exit code**, so the CI job fails and the pull request cannot merge without either fixing the size or deliberately raising the budget — a decision that should need a reviewer's sign-off. (The fake `home.js` compresses to almost nothing because it is one repeated character; real JavaScript typically compresses to roughly a quarter or a third of its size.)

### Paying for additions

When a change would exceed the budget, the usual remedies, roughly in order of effort, are:

- **Choose a lighter dependency** or use the platform: `Intl.DateTimeFormat` instead of a date library for formatting, native `<dialog>` instead of a modal package.
- **Import narrowly**: individual icons, `lodash-es` per-function imports, so the bundler can tree-shake.
- **Lazy-load** what is not needed for the first render: dialogs, charts, editors and below-the-fold widgets via `React.lazy` and dynamic `import()` ([[b4-dynamic-imports]]).
- **Split by route** so each page only ships its own code ([[b4-route-lazy-loading]]).
- **Move work to the server**: [[b4-server-components]] send rendered output instead of the component code and its dependencies ([[b4-rsc-bundle-size]]).

A bundle analyser (for example `rollup-plugin-visualizer` for Vite or `@next/bundle-analyzer`) shows which modules take the space, which is usually the first step ([[b4-bundle-optimization]]).

### Field budgets and React-specific costs

Bundle size mainly affects loading. Runtime performance — what INP measures — depends on how much work React does per interaction. Large apps protect INP by keeping re-renders local ([[b4-state-ownership]]), virtualising long lists ([[b4-virtualization]]), marking heavy updates as non-urgent with `startTransition` ([[b4-transitions]]) and enabling the [[b4-react-compiler]] to remove unnecessary re-renders. Field monitoring, covered next, tells you whether those measures are working for real users.

## Observability & Error Monitoring {#b4-react-observability}

**Observability** is the ability to understand what is happening inside a running system from the data it emits. For a React app that system is thousands of browsers you do not control, so observability means **collecting errors, performance measurements and context from real users' devices** and making them searchable. **Error monitoring** is its most important part: capturing every unexpected exception, grouping identical ones and alerting the team.

### Why you cannot rely on users

Most users who hit an error do not report it; they leave. The ones who do report say "the page went blank", which is not enough to fix anything. And many errors only occur in conditions developers never reproduce: an old Safari version, a translation extension modifying the DOM, a flaky mobile network, a user who left a tab open for three days while the API changed. The only reliable source of truth is the browser itself.

### What to capture

A useful error report contains:

- the **error** and its **stack trace**, mapped back to the original source;
- the **React component stack** — which components were rendering;
- **context**: route, release version, browser, device, feature flags active, anonymised user ID;
- **breadcrumbs**: the recent events before the error (navigations, clicks, failed requests).

Tools such as Sentry, Datadog RUM, New Relic, Bugsnag and Rollbar collect all of these with an SDK; OpenTelemetry offers a vendor-neutral standard for traces and is increasingly used in browsers too. Whatever the tool, the hooks into React are the same.

### Hooking into React

React reports errors through three paths, and a complete setup uses all of them.

**Root callbacks (React 19).** `createRoot` and `hydrateRoot` accept callbacks that see every error React handles:

```tsx title="main.tsx — React 19 root error callbacks"
const root = createRoot(document.getElementById('root')!, {
  onCaughtError(error, errorInfo) {
    // Caught by an error boundary; the user saw a fallback.
    report(error, { level: 'error', componentStack: errorInfo.componentStack });
  },
  onUncaughtError(error, errorInfo) {
    // No boundary caught it; React unmounted the whole root.
    report(error, { level: 'fatal', componentStack: errorInfo.componentStack });
  },
  onRecoverableError(error, errorInfo) {
    // React recovered on its own, e.g. by client-rendering after a hydration mismatch.
    report(error, { level: 'warning', componentStack: errorInfo.componentStack });
  },
});
root.render(<App />);
```

Before React 19, the equivalent was `componentDidCatch` in each error boundary, and uncaught errors had to be picked up from the global handler.

**Global handlers.** Errors in event handlers, timers and unawaited promises never reach React. `window.addEventListener('error', …)` and `window.addEventListener('unhandledrejection', …)` catch those; monitoring SDKs install both automatically.

**Explicit reports.** Code that catches an error and handles it — for example a failed save shown as an inline message — should still report it if it was unexpected, with a call such as `captureException(error)`.

### Source maps

Production JavaScript is minified: the stack trace says `at a.b (main-3f9c.js:1:48213)`. A **source map** is a file that maps positions in the minified output back to the original files and lines ([[b3-devtools-source-maps]]). Build tools generate them (`build.sourcemap` in Vite); the monitoring service uses them to show `at CheckoutForm (src/features/checkout/CheckoutForm.tsx:42:13)`.

Source maps contain your original source code, so teams usually **upload them to the monitoring service** during the build and do not serve them publicly (Vite's `'hidden'` setting generates maps without the `//# sourceMappingURL` comment). Each upload is tied to a **release identifier** — usually the commit SHA — and the same identifier is attached to every error, so the service picks the right map for the code the user was running.

### Context without leaking personal data

Context makes errors fixable, but error reports leave your infrastructure and are stored by a third party. Personal data — emails, names, addresses, tokens in URLs — must not go with them unless your privacy policy and law (for example the GDPR in the EU) allow it. Scrub before sending:

```js title="scrub.js — remove sensitive data before reporting"
const SENSITIVE_KEYS = /pass(word)?|token|secret|authorization|email|card/i;

function scrub(value) {
  if (Array.isArray(value)) return value.map(scrub);
  if (value && typeof value === 'object') {
    return Object.fromEntries(
      Object.entries(value).map(([k, v]) => [k, SENSITIVE_KEYS.test(k) ? '[redacted]' : scrub(v)]),
    );
  }
  if (typeof value === 'string') {
    return value
      .replace(/[\w.+-]+@[\w-]+\.[\w.]+/g, '[email]')
      .replace(/([?&](token|code)=)[^&]+/g, '$1[redacted]');
  }
  return value;
}

const event = {
  message: 'Payment failed for jo@example.com',
  url: '/checkout?step=2&token=eyJhbGciOi',
  extra: { cart: { items: 3 }, user: { id: 'u_91', email: 'jo@example.com' } },
  headers: { Authorization: 'Bearer abc' },
};
console.log(JSON.stringify(scrub(event), null, 2));
```

```output
{
  "message": "Payment failed for [email]",
  "url": "/checkout?step=2&token=[redacted]",
  "extra": {
    "cart": {
      "items": 3
    },
    "user": {
      "id": "u_91",
      "email": "[redacted]"
    }
  },
  "headers": {
    "Authorization": "[redacted]"
  }
}
```

Monitoring SDKs provide a `beforeSend` hook where a function like this runs on every event. An opaque user ID (`u_91`) is usually enough to correlate errors with support tickets without sending the user's identity.

### Performance monitoring (RUM)

**Real User Monitoring (RUM)** collects performance measurements from real sessions. Google's `web-vitals` library reports LCP, INP and CLS using the browser's `PerformanceObserver` API ([[b3-performance-observer]]):

```ts title="Reporting Core Web Vitals"
import { onCLS, onINP, onLCP } from 'web-vitals';

function sendToAnalytics(metric: { name: string; value: number; id: string }) {
  const body = JSON.stringify({ name: metric.name, value: metric.value, id: metric.id, route: location.pathname });
  navigator.sendBeacon('/rum', body);
}

onCLS(sendToAnalytics);
onINP(sendToAnalytics);
onLCP(sendToAnalytics);
```

These values are the field budgets from the previous section. Segmenting them by route, device class and release shows *where* performance is poor and *which* release made it worse. React's `<Profiler>` component can also measure render durations of specific subtrees in production builds when profiling is enabled, though most teams rely on browser-level metrics and use the DevTools Profiler locally ([[b4-profiler]]).

### From data to action

Collecting data is half the job. The other half is making it actionable:

- **Group and deduplicate** errors so one bug is one issue, not ten thousand events.
- **Alert on change**, not on every error: a new error type, or a spike after a release.
- **Tie errors to releases** so a bad deploy is obvious within minutes, and roll back or flip a feature flag ([[b4-feature-flags]]).
- **Sample** high-volume data (for example 10% of performance traces) to control cost, while keeping all errors.
- **Assign ownership**: route each error to the team that owns the feature folder where it occurred.

## Analytics Integration {#b4-analytics-integration}

**Analytics** measures how people use the product — which pages they visit, which features they use, where they abandon a flow. **Analytics integration** is how the React app records those events: a consistent event model, a single place that sends events, and safeguards so tracking neither slows the app nor collects data it should not.

Analytics and observability overlap in mechanics (both send events from the browser) but answer different questions. Observability asks "is the app working?"; analytics asks "is the product working?" They usually go to different tools — Google Analytics, Amplitude, Mixpanel, PostHog, Segment — owned by different people.

### The problem with ad hoc tracking

In many large apps, tracking grows by accretion: one team calls `gtag('event', 'clickBuy')`, another calls `analytics.track('Buy Clicked')`, a third tracks `buy_click` with different properties. Six months later, the product team cannot answer "how many people bought something from search results?" because the events disagree. Vendor calls are scattered across hundreds of components, so switching vendor is a project of its own.

### A typed event layer

The fix is the same as for the data layer: **one module owns tracking**, and components call it with typed events.

```ts title="shared/analytics/events.ts"
export type AnalyticsEvent =
  | { name: 'product_viewed'; productId: string; source: 'search' | 'home' | 'direct' }
  | { name: 'added_to_cart'; productId: string; quantity: number }
  | { name: 'checkout_completed'; orderValueCents: number; itemCount: number };

export function track(event: AnalyticsEvent) {
  queue.push({ ...event, ts: Date.now(), route: location.pathname });
}
```

The discriminated union is a **tracking plan** in code: an event cannot be misspelled, and each event's properties are checked by TypeScript. Adding an event requires adding it to the union, which is a natural review point for "do we really need this, and does it contain personal data?". Many teams keep the tracking plan in a shared document or schema registry and generate the types from it.

### Batching and sending

Sending an HTTP request per event wastes battery and network, and competes with the app's own requests. A small queue batches events and flushes them periodically, and when the page is being hidden:

```js title="queue.js — batch analytics events"
function createQueue({ send, maxBatch = 10 }) {
  let buffer = [];
  function flush(reason) {
    if (buffer.length === 0) return;
    const batch = buffer;
    buffer = [];
    send(batch, reason);
  }
  return {
    push(event) {
      buffer.push(event);
      if (buffer.length >= maxBatch) flush('full');
    },
    flush,
  };
}

const q = createQueue({
  maxBatch: 3,
  send: (batch, reason) => console.log(`send ${batch.length} (${reason}):`, batch.map((e) => e.name).join(', ')),
});

['page_view', 'product_viewed', 'added_to_cart', 'page_view'].forEach((name) => q.push({ name }));
// In the browser this runs on 'visibilitychange' when document.visibilityState === 'hidden'.
q.flush('hidden');
```

```output
send 3 (full): page_view, product_viewed, added_to_cart
send 1 (hidden): page_view
```

In the browser, the `send` function should use `navigator.sendBeacon(url, body)` or `fetch(url, { method: 'POST', body, keepalive: true })`. Both let the request complete even if the page is closing, which an ordinary `fetch` does not guarantee. Flushing on `visibilitychange` to `hidden` is more reliable than `unload` or `beforeunload`, which often do not fire on mobile when the user switches apps.

### Integrating with React

- **Page views in SPAs.** A single-page app does not reload on navigation, so the browser's page load fires only once. Track page views on route changes, for example in an effect that depends on the router's location ([[b4-use-location]]).
- **Track in event handlers, not effects.** "User clicked buy" is caused by a click, so the `track` call belongs in the `onClick` handler. Tracking in effects causes duplicates — effects run twice in development under [[b4-strict-mode]], and re-run when dependencies change.
- **Impressions.** "Product card was seen" needs visibility, not mounting: an `IntersectionObserver` ([[b3-intersection-observer]]) wrapped in a hook such as `useTrackImpression(ref, event)` fires once when the element is actually on screen.
- **Load vendor scripts late.** Third-party analytics scripts compete with the app for the main thread. Load them after the page is interactive, or route them through a server-side or worker-based proxy.

### Privacy and consent

Analytics often involves personal data, and in many jurisdictions (the EU's GDPR and ePrivacy rules, California's CCPA/CPRA, and others) non-essential tracking requires user consent before it runs. The architecture consequence is that the event layer must know the consent state: queue or drop events until consent is given, never send events from users who declined, and avoid putting identifiers such as emails into event properties. Keeping all tracking behind one `track` function makes consent enforceable in one place.

## Maintainability & Refactoring {#b4-react-maintainability}

**Maintainability** is how cheaply and safely a codebase can be changed. **Refactoring** is changing the structure of code without changing its behaviour. In a large React app the question is rarely "should we refactor?" — every codebase accumulates outdated patterns — but "how do we change a codebase that forty people are changing at the same time, without stopping feature work and without breaking production?"

### Why big rewrites fail

The tempting answer is a rewrite: freeze the old app, build a new one with modern patterns, switch over. Rewrites of large apps have a poor record. The old app keeps receiving urgent fixes and features, so the new one chases a moving target; the new app lacks years of edge-case handling the old one accumulated; and nothing reaches users until the end, so the risk is concentrated in one switch-over. Most successful modernisations are **incremental**: many small, safe, shippable steps.

### Safety net first

Refactoring requires knowing whether behaviour changed. That means **tests that describe behaviour, not implementation**: render a component, interact as a user would, assert on what the user sees ([[b4-testing-library]], [[b4-avoid-implementation-tests]]). A test that checks "the cart shows the total after adding an item" survives moving from Redux to Zustand; a test that checks "the reducer was called with action X" does not. Before refactoring an area with weak coverage, add a few such tests around it first — **characterisation tests** that record current behaviour, even if that behaviour is odd.

TypeScript is the other half of the net. In strict mode, many refactors — renaming a prop, changing a hook's return type — become "follow the compiler errors until there are none".

### The strangler pattern

The **strangler fig pattern** (named by Martin Fowler after a vine that gradually grows around a tree) replaces a system piece by piece: new code is introduced alongside the old, traffic or usage moves to the new code gradually, and the old code is deleted when nothing uses it.

In a React codebase this looks like:

1. **Define the target** — for example "server state moves from Redux to TanStack Query".
2. **Stop the bleeding** — add a lint rule that forbids the old pattern in *new* code (for example `no-restricted-imports` on `createAsyncThunk` outside a legacy allow-list).
3. **Bridge** — make old and new coexist: a hook with the same interface that reads from the new source.
4. **Migrate feature by feature**, each in its own small pull request, shipping each one.
5. **Track progress** — count remaining usages in CI so the migration is visible.
6. **Delete** the old code and the bridge.

```mermaid title="Strangler migration of one concern"
flowchart LR
  A["Old pattern everywhere"] --> B["Lint: no new usages"]
  B --> C["Bridge: same interface, new source"]
  C --> D["Migrate feature by feature"]
  D --> E["Delete old code"]
```

The same steps work for class-to-function component migrations ([[b4-legacy-classes]]), moving from one router to another, or adopting a design system. Feature flags ([[b4-feature-flags]]) can switch a migrated area back if a problem appears in production.

### Codemods: refactoring at machine scale

When a change is mechanical — renaming an import, changing an API call's arguments — doing it by hand across 2,000 files is slow and error-prone. A **codemod** is a program that rewrites source code by transforming its **Abstract Syntax Tree (AST)**, the structured representation a parser produces. Tools include **jscodeshift**, **ts-morph** and **ast-grep**. The React team publishes official codemods for upgrades (for example, React 19's migration recipes remove `propTypes`, replace string refs and update `act` imports).

A codemod differs from find-and-replace because it understands structure: it can rename `Button` only when it is imported from `@/shared/ui`, not when it is a local variable of the same name. Here is the idea in miniature, transforming a tiny AST:

```js title="codemod-idea.js — transform structure, not text"
// A simplified AST for:  import { Btn } from 'old-ui'; <Btn kind="primary" />
const ast = {
  imports: [{ source: 'old-ui', names: ['Btn'] }, { source: 'charts', names: ['Btn'] }],
  jsx: [{ name: 'Btn', from: 'old-ui', props: { kind: 'primary' } }, { name: 'Btn', from: 'charts', props: {} }],
};

function migrate(tree) {
  return {
    imports: tree.imports.map((imp) =>
      imp.source === 'old-ui' ? { source: '@/shared/ui', names: ['Button'] } : imp),
    jsx: tree.jsx.map((el) => {
      if (el.from !== 'old-ui') return el; // same name, different module: untouched
      const { kind, ...rest } = el.props;
      return { name: 'Button', from: '@/shared/ui', props: { ...rest, variant: kind } };
    }),
  };
}

console.log(JSON.stringify(migrate(ast)));
```

```output
{"imports":[{"source":"@/shared/ui","names":["Button"]},{"source":"charts","names":["Btn"]}],"jsx":[{"name":"Button","from":"@/shared/ui","props":{"variant":"primary"}},{"name":"Btn","from":"charts","props":{}}]}
```

A text replacement of `Btn` with `Button` would also have broken the unrelated `Btn` from `charts`. Real codemods work on full ASTs from a parser such as Babel or the TypeScript compiler, but the principle is the same: match on structure and meaning, change only what matches, and leave formatting to Prettier afterwards.

### Keeping it maintainable day to day

Most maintainability comes from small habits enforced by tools rather than heroic refactors:

- **Lint rules encode decisions.** `eslint-plugin-react-hooks` catches hook-rule and dependency bugs; boundary rules keep imports flowing one way ([[b4-dependency-direction]]); custom rules forbid deprecated patterns.
- **Delete dead code.** Tools such as **knip** find unused files, exports and dependencies. Unused code still costs reading time and upgrade effort.
- **Keep dependencies current.** Small, regular upgrades (with Renovate or Dependabot) are far cheaper than a major-version jump after three years.
- **Write decisions down.** **Architecture Decision Records (ADRs)** — short documents saying what was decided, why and what alternatives were rejected — let new engineers understand why the code looks the way it does.
- **Name owners.** `CODEOWNERS` per feature folder ensures someone cares about each area.
- **Budget for maintenance.** Many teams reserve a fixed share of each cycle for refactoring and upgrades, so it does not depend on finding spare time.

## How it works internally

The four practices share one mechanism: **instrument, collect, compare, act**.

```mermaid title="The feedback loop"
flowchart LR
  Code["Code change"] --> CI["CI: tests, lint, budgets"]
  CI --> Release["Release with version id"]
  Release --> Users["Real users"]
  Users --> Data["Errors, vitals, analytics"]
  Data --> Decisions["Alerts, dashboards, priorities"]
  Decisions --> Code
```

CI checks what can be checked before release — types, tests, lint rules, bundle budgets. The release carries a version identifier. Browsers report errors, vitals and product events tagged with that version. Dashboards and alerts compare versions and cohorts, which turns into rollbacks, flag flips, bug fixes and refactoring priorities. Every practice in this lesson is a piece of that loop; a missing piece means decisions are made by guesswork.

## In real systems

- Large sites commonly fail pull requests that grow a route's JavaScript beyond its budget, with a bot comment showing the size difference.
- Error monitoring dashboards are watched after each deploy; a spike tagged with the new release triggers a rollback or a flag flip within minutes.
- Core Web Vitals from real users are tracked per route, and regressions become tickets for the owning team.
- Migrations — class components to hooks, Redux to a server cache, one design system to another — run for months as strangler migrations with progress counters in CI, while feature work continues.

## Trade-offs and alternatives

| Practice | Benefit | Cost or risk |
|---|---|---|
| Quantity budgets in CI | Stops erosion; deterministic | Proxy for user experience; needs judgement on limits |
| Field metrics (RUM) | Measures real experience | Only after release; noisy; sampling needed |
| Error monitoring | Finds bugs users never report | Vendor cost; privacy obligations |
| Typed analytics layer | Consistent, consent-aware data | Upfront tracking plan work |
| Incremental refactoring | Low risk, continuous delivery | Two patterns coexist for a while |
| Big-bang rewrite | Clean slate | High risk; long period with no user value |

Smaller apps can adopt lighter versions: a single bundle-size check, a free monitoring tier, a handful of typed events. The cost of adding these practices late is mostly in the data you never collected and the erosion you did not notice.

## Common mistakes

**Setting budgets nobody enforces.** A budget in a document is a wish. Put it in CI with a failing exit code.

**Measuring only on developer machines.** A fast laptop on office Wi-Fi hides most problems. Use throttled lab tests in CI and field data from real users.

**Shipping public source maps by accident.** They expose original source. Upload them to the monitoring service and keep them off the public server, or accept the exposure deliberately.

**Sending personal data to monitoring or analytics.** Scrub emails, tokens and names in `beforeSend`; use opaque IDs.

**Tracking in effects.** Effects re-run and double-run in development, producing duplicate events. Track user actions in event handlers.

**Starting a rewrite instead of a migration.** Prefer the strangler pattern: lint against new usages, bridge, migrate piece by piece, delete.

**Refactoring without behavioural tests.** Implementation-coupled tests break on every refactor and prove nothing. Test what users see.

## Interview perspective

**"Our app has become slow over a year. How would you approach it?"** Measure first: field Core Web Vitals per route to find where it is slow, a bundle analyser to see what grew, and the Profiler for expensive renders. Fix the biggest contributors (lazy-load, lighter dependencies, local state). Then add budgets in CI so it cannot erode again.

**"How do you monitor errors in a React app?"** Error boundaries for render errors, React 19 root callbacks (`onCaughtError`, `onUncaughtError`, `onRecoverableError`), global `error` and `unhandledrejection` handlers for the rest, source maps uploaded per release, context and breadcrumbs, scrubbing personal data, alerts on new issues and release spikes.

**"How would you migrate a large codebase from Redux to TanStack Query?"** Strangler approach: classify state (server vs client), lint against new server-state Redux code, migrate one feature's server data at a time behind the same hook interface, keep behavioural tests green, delete slices as they empty.

**Follow-up: "Why measure at the 75th percentile?"** It represents most users while not being dominated by extreme outliers; it is the percentile Google uses to assess Core Web Vitals.

```quiz
Q: Why do performance budgets usually measure JavaScript size compressed and per route?
- [ ] Compressed sizes are smaller, so budgets are easier to meet
- [x] Users download compressed files, and only the code for the route they visit
- [ ] Build tools cannot measure uncompressed size
> The network cost users pay is the compressed transfer, and with code splitting a visitor to `/checkout` downloads checkout's chunks, not the whole app. Measuring the total uncompressed size would hide a bloated route behind small ones and would not match what users experience.
```

```quiz
Q: A click handler calls an API that rejects, and nothing catches the rejection. Which mechanism sees it?
- [ ] The nearest error boundary
- [ ] `onCaughtError` on the React root
- [x] The window's `unhandledrejection` event
> Error boundaries and React's root callbacks only see errors thrown during React's rendering work. A rejection in an event handler happens outside rendering, so only the global `unhandledrejection` handler (which monitoring SDKs install) observes it — unless the code catches it and reports it explicitly.
```

```quiz
Q: Why should a codemod be preferred over find-and-replace for renaming `Btn` from `old-ui` to `Button`?
- [ ] Codemods run faster on large codebases
- [x] A codemod can match on the import source, leaving unrelated `Btn` identifiers untouched
- [ ] Find-and-replace cannot edit `.tsx` files
> Text replacement sees only characters, so it renames every `Btn`, including ones imported from other modules or declared locally. A codemod works on the syntax tree and can check what an identifier refers to before changing it.
```

## Practice

1. Run a bundle analyser on a project you know. Identify the three largest dependencies and, for each, decide whether to replace, narrow the import or lazy-load it.
2. Add a size check to CI that fails when a chosen entry exceeds its current compressed size plus 5%.
3. Set up React 19 root error callbacks in a small app that log the error kind and component stack, then trigger one caught, one uncaught and one event-handler error and note which handler sees each.
4. Design a tracking plan of five events for a sign-up flow as a TypeScript union, and mark which properties could contain personal data.
5. Write a migration plan for replacing a homegrown modal component with a design-system `Dialog` across 150 usages: the lint rule, the bridge, the order of migration and how you will measure progress.

## Quick revision {#quick-revision}

- Scale means more code, more people and more users; rare bugs become daily; measure instead of inspecting.
- **Budgets**: quantity (compressed JS per route) in CI, lab timing in CI, field Core Web Vitals (LCP ≤ 2.5 s, INP ≤ 200 ms, CLS ≤ 0.1 at p75) in production. Fail the build; pay for additions by replacing, narrowing, lazy-loading or moving to the server.
- **Observability**: capture errors with stack, component stack, release, context and breadcrumbs. React 19 root callbacks `onCaughtError` / `onUncaughtError` / `onRecoverableError`; global `error` and `unhandledrejection`; hidden source maps uploaded per release; scrub personal data; RUM with `web-vitals`; alert on new issues and release spikes.
- **Analytics**: one typed `track` function and tracking plan; batch and flush on `visibilitychange` with `sendBeacon` or `keepalive`; page views on route change; track in handlers, impressions with `IntersectionObserver`; respect consent.
- **Maintainability**: incremental over rewrite; behavioural tests and strict TypeScript as safety net; strangler pattern (lint, bridge, migrate, delete); codemods on ASTs; knip, dependency updates, ADRs, CODEOWNERS.

## Key takeaways {#key-takeaways}

- Large apps degrade through many small, reasonable changes; only automated checks catch the total.
- Budgets turn performance into a merge condition; field metrics confirm what users actually experience.
- You learn about most errors only through monitoring from real devices, with source maps, context and privacy scrubbing.
- Analytics needs the same discipline as the data layer: one typed entry point, batching and consent.
- Change large codebases incrementally: tests first, stop new usage of old patterns, migrate piece by piece, delete the old.
