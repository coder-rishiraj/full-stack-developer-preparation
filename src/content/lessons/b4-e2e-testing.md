---
summary: End-to-end tests drive your real application in a real browser the way a user would. You will learn how Playwright and Cypress work, how to write stable E2E tests with user-facing locators and automatic waiting, how to control data and the network, and how to keep a small E2E suite fast and trustworthy in CI.
difficulty: intermediate
minutes: 45
objectives:
  - Explain what an E2E test proves that jsdom-based tests cannot, and what it costs
  - Compare the architectures of Playwright and Cypress and choose between them
  - Write E2E tests with role-based locators, web-first assertions and no fixed sleeps
  - Control test data, authentication and the network to make E2E tests deterministic
  - Diagnose flaky E2E tests and decide which journeys deserve E2E coverage
---

## Introduction

Component tests with React Testing Library run in Node against jsdom. They are fast and catch most UI bugs, but they never load your real bundle, never run real CSS or layout, never hit your real routes on a real server, and never talk to your real backend. A build misconfiguration, a broken environment variable, a CORS error, a CSS rule that hides the "Pay" button, or an API contract change can all ship with a green component suite.

An **end-to-end (E2E) test** closes that gap. A tool starts a real browser — Chromium, Firefox or WebKit — opens your running application at a URL, and performs a user journey: sign in, add an item to the cart, check out. It asserts on what appears on the page. Because everything is real, a passing E2E test is the strongest evidence that the feature works for users.

The cost is speed and reliability. E2E tests take seconds each, need servers and data, and can fail for reasons unrelated to your change. That is why [[b4-test-levels]] recommends a small number of E2E tests for critical journeys, on top of many integration tests. This lesson teaches how to write that small suite well using the two dominant tools: **Playwright** (by Microsoft) and **Cypress**. The examples target Playwright 1.5x and Cypress 13–14 APIs; neither tool is installed in this project, so the code was not run here.

## Before you start

- [[b4-testing-philosophy]] — where E2E fits among test levels.
- [[b4-testing-library]] — role-based queries; both E2E tools use the same idea.
- [[b4-async-testing]] — why waiting must be condition-based, and request mocking with MSW.
- Basic HTTP and cookies — E2E authentication relies on them.

## The intuition

An integration test is a rehearsal on a mock stage: the actors are real, the props are cardboard. An E2E test is opening night with an audience: real stage, real lights, real ticket office. It is the only way to know the whole show works, and the most expensive one to run — so you rehearse most scenes on the mock stage and run full performances only for the scenes that must not fail.

## How E2E tools work

### Playwright

Playwright's test runner (`@playwright/test`) runs in **Node**. It launches browsers it has downloaded (patched builds of Chromium, Firefox and WebKit) and controls them over a protocol connection — the Chrome DevTools Protocol for Chromium and equivalent protocols for the others. Your test code is outside the browser and sends commands such as "click the element matching this locator"; the browser executes them and reports back.

Consequences of this design: one test can control several pages, tabs, browser contexts (isolated sessions, like separate incognito windows) and even different origins; tests run in parallel across worker processes by default; and the same test can run on all three engines.

### Cypress

Cypress runs your test code **inside the browser**, in the same run loop as your application, with a Node server process alongside for tasks the browser cannot do (files, databases, network proxying). The test and app share a browser window: Cypress loads your app in an iframe next to its command log.

Consequences: direct access to the app's `window` and objects; an excellent interactive runner with **time-travel debugging** (hover a command to see a DOM snapshot from that moment); but historically limits around multiple tabs and cross-origin navigation (`cy.origin` now handles the latter), and parallelisation across machines is a paid Cypress Cloud feature or needs third-party tooling.

| | Playwright | Cypress |
|---|---|---|
| Where tests run | Node, controlling the browser remotely | Inside the browser, plus a Node server |
| Browsers | Chromium, Firefox, WebKit (Safari engine) | Chrome-family, Firefox, Electron; WebKit experimental |
| Language | JS/TS, plus Python, Java, .NET | JS/TS |
| Async style | `async`/`await` | Chained commands with a queue (no `await`) |
| Multiple tabs / origins | Native | Limited; `cy.origin` for cross-origin |
| Parallelism | Built in, free | Cypress Cloud or third-party |
| Debugging | Trace viewer, UI mode, codegen | Interactive runner with time travel |
| Component testing | Experimental | Mature |

Both are good choices. Playwright has become the more common default for new projects because of multi-browser support, free parallelism and its trace viewer; Cypress remains popular for its developer experience and is widely deployed.

## Writing a Playwright test

```ts title="tests/checkout.spec.ts"
import { test, expect } from '@playwright/test';

test('a shopper can add an item and check out', async ({ page }) => {
  await page.goto('/products');

  await page.getByRole('link', { name: 'Blue mug' }).click();
  await expect(page.getByRole('heading', { name: 'Blue mug' })).toBeVisible();

  await page.getByRole('button', { name: 'Add to cart' }).click();
  await expect(page.getByRole('status')).toHaveText('1 item in cart');

  await page.getByRole('link', { name: 'Cart' }).click();
  await page.getByLabel('Email').fill('ada@example.com');
  await page.getByRole('button', { name: 'Place order' }).click();

  await expect(page).toHaveURL(/\/orders\/\d+$/);
  await expect(page.getByRole('heading', { name: 'Thank you for your order' })).toBeVisible();
});
```

Each test receives **fixtures** — `page` is a fresh page in a fresh browser context, so cookies and storage never leak between tests. `page.goto('/products')` resolves against `baseURL` from the config.

### Locators and auto-waiting

`page.getByRole(...)` returns a **locator**: a description of how to find an element, not the element itself. It is resolved fresh every time it is used, so it never goes stale when React re-renders. Playwright's locator methods deliberately mirror Testing Library: `getByRole`, `getByLabel`, `getByText`, `getByPlaceholder`, `getByAltText`, `getByTestId` — with the same priority advice.

Before an action such as `click()`, Playwright performs **actionability checks**: the element must be attached, visible, stable (not animating), able to receive events (not covered by another element) and enabled. It retries until they pass or the action timeout expires. This auto-waiting removes most of the need for manual waits.

### Web-first assertions

`await expect(locator).toBeVisible()` is a **web-first assertion**: it retries until the condition holds or the assertion timeout (5 seconds by default) expires. Compare:

```ts title="assertions.ts"
// Retries until the text appears: robust.
await expect(page.getByRole('status')).toHaveText('1 item in cart');

// Reads the text once, immediately: flaky if the update is still in flight.
expect(await page.getByRole('status').textContent()).toBe('1 item in cart');
```

The second form takes a single reading and asserts on it with no retry, which is the E2E version of asserting before the UI has updated. Always use the `await expect(locator)` form for page state.

### Configuration

```ts title="playwright.config.ts"
import { defineConfig, devices } from '@playwright/test';

export default defineConfig({
  testDir: './tests',
  fullyParallel: true,
  retries: process.env.CI ? 2 : 0,
  use: {
    baseURL: 'http://localhost:3000',
    trace: 'on-first-retry', // record a trace when a test is retried
  },
  projects: [
    { name: 'chromium', use: { ...devices['Desktop Chrome'] } },
    { name: 'webkit', use: { ...devices['Desktop Safari'] } },
  ],
  webServer: {
    command: 'npm run build && npm run start',
    url: 'http://localhost:3000',
    reuseExistingServer: !process.env.CI,
  },
});
```

`webServer` starts the app before tests and waits for the URL to respond. `projects` runs the suite on multiple browsers or device profiles. A **trace** records every action, DOM snapshot, console message and network request; `npx playwright show-trace` opens it, which is usually enough to diagnose a CI failure without reproducing it locally.

## Writing the same test in Cypress

```js title="cypress/e2e/checkout.cy.js"
describe('checkout', () => {
  it('a shopper can add an item and check out', () => {
    cy.visit('/products');

    cy.findByRole('link', { name: 'Blue mug' }).click();
    cy.findByRole('heading', { name: 'Blue mug' }).should('be.visible');

    cy.findByRole('button', { name: 'Add to cart' }).click();
    cy.findByRole('status').should('have.text', '1 item in cart');

    cy.findByRole('link', { name: 'Cart' }).click();
    cy.findByLabelText('Email').type('ada@example.com');
    cy.findByRole('button', { name: 'Place order' }).click();

    cy.location('pathname').should('match', /\/orders\/\d+$/);
    cy.contains('h1', 'Thank you for your order').should('be.visible');
  });
});
```

`findByRole` comes from `@testing-library/cypress`, which adds Testing Library queries to Cypress; without it you use `cy.get(selector)` and `cy.contains(text)`.

Cypress commands are **not promises**. Each `cy.*` call adds a command to a queue and returns immediately; Cypress runs the queue after the test function returns. That is why there is no `await`, and why you cannot write `const text = cy.get('h1').text()` — use `.then((el) => ...)` or `.should(...)`. Queries and `.should()` assertions **retry** until they pass or the default 4-second timeout expires, which gives the same auto-waiting benefit as Playwright's web-first assertions.

## Making E2E tests deterministic

Most E2E pain is non-determinism: the same test passes or fails depending on data, timing or the network. Each source has a standard fix.

### Data

Tests that depend on whatever is in a shared staging database break when someone edits that data. Instead, **each test creates the data it needs**, ideally through an API or a seeding script rather than the UI, and uses unique values (`order-${Date.now()}`) so parallel tests do not collide. Playwright's `request` fixture makes API calls directly; Cypress has `cy.request` and `cy.task` for running Node code such as database seeding.

### Authentication

Logging in through the UI in every test is slow and makes every test fail when the login page has a bug. Log in **once**, save the session, and reuse it:

```ts title="tests/auth.setup.ts"
import { test as setup, expect } from '@playwright/test';

setup('sign in once', async ({ page }) => {
  await page.goto('/login');
  await page.getByLabel('Email').fill(process.env.E2E_USER!);
  await page.getByLabel('Password').fill(process.env.E2E_PASSWORD!);
  await page.getByRole('button', { name: 'Sign in' }).click();
  await expect(page.getByRole('button', { name: 'Account' })).toBeVisible();
  // Saves cookies and localStorage; other projects load it with `storageState`.
  await page.context().storageState({ path: 'playwright/.auth/user.json' });
});
```

Other tests then start already signed in by setting `use: { storageState: 'playwright/.auth/user.json' }` and depending on the setup project. Cypress's equivalent is `cy.session()`, which caches and restores a session across tests. Keep one dedicated test of the login UI itself. Test credentials come from CI secrets, never from the repository.

### The network

E2E tests can run against a real backend (most confidence, slowest, depends on another system) or with some requests **mocked** in the browser (faster, deterministic, but no longer fully end to end). Both tools intercept requests:

```ts title="tests/errors.spec.ts"
import { test, expect } from '@playwright/test';

test('shows an error when the products API fails', async ({ page }) => {
  await page.route('**/api/products', (route) =>
    route.fulfill({ status: 500, json: { message: 'boom' } }),
  );
  await page.goto('/products');
  await expect(page.getByRole('alert')).toContainText('Could not load products');
});
```

In Cypress the same is `cy.intercept('GET', '/api/products', { statusCode: 500, body: { message: 'boom' } })`. A common split: happy-path journeys against a real (test) backend, error states with intercepted responses — error states are usually better covered by component tests with MSW anyway ([[b4-msw]]).

### Time and animation

Never use fixed sleeps — `page.waitForTimeout(2000)` or `cy.wait(2000)`. Wait for a condition: a locator to become visible, a URL to change, a specific response (`page.waitForResponse('**/api/orders')`, or `cy.wait('@alias')` for an intercepted request). Playwright's `page.clock` and Cypress's `cy.clock()` control `Date` and timers for time-dependent UI.

## Flaky tests

A **flaky test** passes and fails on the same code. Flakiness destroys trust faster than missing tests: once people believe red builds are random, they rerun until green and stop reading failures.

Common causes and fixes:

| Cause | Fix |
|---|---|
| Fixed sleeps that are sometimes too short | Wait for conditions; use web-first assertions |
| Reading state once (`textContent()`) | Use retrying assertions |
| Shared or leftover data | Create unique data per test; clean up or isolate |
| Test order dependence | Fresh browser context per test; no shared state |
| Animations moving elements | Rely on actionability checks; disable animations in test builds |
| Third-party scripts (analytics, chat widgets) | Block them with `page.route` / `cy.intercept` |
| Slow CI machines | Keep timeouts sensible; fix slowness rather than raising timeouts everywhere |

Retries (`retries: 2` in CI) keep a single flaky run from blocking a merge, but a test that needs a retry should be reported and fixed, not ignored. Playwright marks such tests as "flaky" in its report.

## Choosing what to cover

E2E tests are the most expensive tests you own, so choose journeys by business risk: sign-up and sign-in, the core create/edit/save flow, checkout and payment (against the provider's test mode), and anything that has broken in production before. Add a **smoke test** that every major page loads without errors after deploy. Leave validation messages, edge-case states and component variations to integration tests, which are faster and easier to debug.

Where tests run matters too. Many teams run the E2E suite against a **preview deployment** for each pull request (built exactly as production), and a smaller smoke suite against production after release.

## In real systems

A typical modern React project has hundreds or thousands of Vitest + RTL tests running in under a minute, and a few dozen Playwright tests running in a few minutes in parallel against a preview build, with traces uploaded as CI artefacts. Accessibility checks can be added to E2E runs with `@axe-core/playwright` ([[b4-accessibility-testing]]), and Playwright's `toHaveScreenshot()` adds visual regression for key pages ([[b4-snapshot-testing]]).

## Trade-offs and alternatives

E2E gives the highest confidence per test and the lowest speed and stability. Component testing modes (Cypress Component Testing, Playwright's experimental component testing, Vitest Browser Mode) render individual components in a real browser: real CSS and layout, without a full app and backend — a middle ground for components where layout matters. Manual exploratory testing still finds problems no script anticipates; automation frees time for it rather than replacing it.

## Common mistakes

- **Testing everything end to end.** The suite becomes slow and flaky. Push behaviour checks down to integration tests.
- **CSS or XPath selectors.** `.btn-primary > span:nth-child(2)` breaks on any markup change. Use role, label and text locators; `data-testid` as a fallback.
- **Fixed waits.** They are too long when fast and too short when slow. Wait for conditions.
- **Logging in through the UI in every test.** Reuse a saved session.
- **Depending on shared mutable data.** Seed per test with unique values.
- **Awaiting Cypress commands or storing their return values.** Commands are queued, not promises; use `.then()` and `.should()`.
- **Ignoring flaky tests.** Each one teaches the team to distrust failures. Quarantine and fix.

## Interview perspective

"What is the difference between Playwright and Cypress?" — Playwright drives browsers from Node over a protocol, supports Chromium, Firefox and WebKit, multiple tabs and origins, and free parallelism; Cypress runs tests in the browser alongside the app with a command queue and excellent interactive debugging. Both auto-wait and support user-facing locators.

"How do you make E2E tests reliable?" — User-facing locators, retrying assertions, no sleeps, per-test data, saved authentication, isolated browser contexts, intercepting unstable third parties, traces for diagnosis, and treating flakiness as a bug.

"What would you cover with E2E?" — A handful of critical journeys and smoke checks; everything else lower in the trophy.

## Practice

1. Write a Playwright test for "a user can create, rename and delete a note" using only role and label locators and web-first assertions.
2. Convert that test to Cypress with `@testing-library/cypress`, and explain why it contains no `await`.
3. A test fails one run in ten with "element is not visible". List three likely causes and how you would confirm each with a trace.

```quiz
Q: Why is `expect(await locator.textContent()).toBe('Saved')` flakier than `await expect(locator).toHaveText('Saved')` in Playwright?
- [ ] `textContent` is slower
- [x] The first reads the text once with no retry; the second retries until the text matches or times out
- [ ] `toHaveText` ignores whitespace
- [ ] The first does not work with React
> A single read can happen before the UI finishes updating. Web-first assertions poll the page until the condition holds, which matches how UIs update asynchronously.
```

```quiz
Q: Why can't you write `const title = cy.get('h1').invoke('text')` and then use `title` as a string?
- [ ] Cypress does not support `invoke`
- [ ] `cy.get` only works with test IDs
- [x] Cypress commands are queued and run later; they return chainables, not values
- [ ] The value is a promise that must be awaited
> Each `cy.*` call enqueues a command and returns immediately. Values are available only inside `.then()` callbacks or through `.should()` assertions. They are not promises, so `await` does not work either.
```

```quiz
Q: Which is the best candidate for an E2E test rather than an RTL integration test?
- [ ] The email field shows "Invalid email" for "abc"
- [ ] A list renders an empty state when the API returns []
- [x] A user can sign up, confirm, and reach the dashboard on the deployed app
- [ ] A button is disabled until a checkbox is ticked
> The sign-up journey crosses routing, real cookies, the backend and the real build, which only a real browser against a running app can prove. The other three are UI behaviours that integration tests cover faster and more reliably.
```

## Quick revision {#quick-revision}

- E2E: real app, real browser, real (or partly mocked) backend; strongest confidence, slowest, flakiest.
- Playwright: Node controls browsers over a protocol; Chromium/Firefox/WebKit; async/await; fixtures; free parallelism; traces.
- Cypress: tests run in the browser with the app; queued commands, no await; time-travel runner; `cy.intercept`, `cy.session`.
- Locators by role/label/text; Playwright auto-waits with actionability checks; web-first `await expect(locator)` assertions retry (5 s default; Cypress 4 s).
- Determinism: per-test data via API, saved auth (`storageState` / `cy.session`), route interception for unstable or error cases, no fixed sleeps, controlled clocks.
- Flaky tests: find the cause (timing, data, order, animations, third parties); retries only as a safety net.
- Cover critical journeys and smoke tests; run on preview deployments; leave detail to integration tests.

## Key takeaways {#key-takeaways}

- E2E tests prove what component tests cannot — build, routing, CSS, backend and browser behaviour working together — at a high cost per test.
- Playwright and Cypress differ in architecture, but both reward the same habits: user-facing locators and condition-based waiting.
- Determinism is designed in: isolated sessions, per-test data, reused authentication and controlled network and time.
- A flaky test is a bug in the test suite and should be fixed, not retried forever.
- Keep the E2E suite small and focused on the journeys that would hurt most if they broke.
