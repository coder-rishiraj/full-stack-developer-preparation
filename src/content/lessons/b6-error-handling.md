---
summary: Frontend error handling decides, for every failure, how far the damage spreads, what the user can do next, and what engineers learn about it. You will learn to classify errors, place error boundaries at product edges, retry safely with timeouts and backoff, and design empty, partial and degraded states that keep the product usable.
difficulty: advanced
minutes: 55
objectives:
  - Classify frontend failures by cause and scope, and map each class to a recovery action
  - Place error boundaries at product edges so one failing widget does not blank the page
  - Implement retries with per-attempt timeouts, capped exponential backoff and jitter, and explain when retrying is unsafe
  - Design distinct empty, error, partial and degraded states for a data-driven screen
  - Explain an error-handling strategy in a frontend system design interview
---

## Introduction

Every frontend fails constantly. Phones lose signal in lifts, an API deploy returns `502` for thirty seconds, a third-party script throws, a user's session expires mid-form, a component receives `null` where it expected an array. The question is never whether failures happen; it is what the user sees when they do.

A naive app handles all of these the same way: a red toast saying "Something went wrong", or worse, a white screen because one uncaught render error unmounted the whole React tree. Both hide information the user needs (did my payment go through? is it my connection or your server?) and both lose work.

**Frontend error handling** is the design of that behaviour. It has three parts. **Classification**: what kind of failure is this, and can it be retried? **Containment**: how much of the UI should this failure take down? **Recovery and reporting**: what action does the user get, and what does the team learn? This lesson covers the architecture of all three, then the three nested concepts in depth: [[b6-error-boundaries-sd]], [[b6-retry-fallback]] and [[b6-empty-error-states]].

## Before you start

- **JavaScript errors and promises** — `throw`, `try/catch`, rejected promises. See [[b1-error-propagation]] and [[b1-promise-states]].
- **fetch failure modes** — `fetch` rejects only on network failure, not on HTTP errors. See [[b3-fetch-error-handling]] and [[b3-fetch-ok-status]].
- **AbortController** — cancelling requests. See [[b3-abort-controller]].
- **React error boundaries** — the mechanism; this lesson is about where to put them. See [[b4-error-boundaries]].

## The intuition

Think of the electrical panel in a house. Each circuit has its own breaker. When the toaster shorts, the kitchen circuit trips and the lights in the rest of the house stay on. The breaker's position is a design decision: one breaker for the whole house means any fault blacks out everything; a breaker per socket means hundreds of switches to manage. Good wiring places breakers around rooms that should fail together.

Error boundaries are breakers; their placement decides the blast radius. Retries are like a breaker that resets itself after a pause, which is sensible for a brief surge and dangerous for a real short. Where the analogy stops: a breaker only cuts power, while a good error state also tells the user what happened and offers a next step.

## Classifying failures

Before choosing a UI, classify the failure. Two axes matter: **cause** (what went wrong) and **scope** (how much of the page depends on it).

| Cause | Examples | Retry? | User-facing response |
|---|---|---|---|
| Network | offline, DNS, connection reset (`fetch` rejects with `TypeError`) | Yes, especially on `online` event | "You're offline", keep cached data visible |
| Timeout | slow backend, `AbortSignal.timeout` fires | Yes, bounded | "Taking longer than usual", retry button |
| Server | `500`, `502`, `503`, `429` | Yes with backoff; honour `Retry-After` | Section-level error with retry |
| Authentication | `401` | No; refresh session or sign in | Redirect to sign-in, preserve draft |
| Authorisation | `403` | No | "You don't have access", request-access action |
| Not found | `404` | No | Not-found page or "This item was removed" |
| Validation/conflict | `400`, `409`, `422` | No; user must change input | Inline field errors, conflict resolution |
| Cancellation | `AbortError` from navigation | No, and show nothing | Silent |
| Bug | `TypeError` in render, bad data shape | No | Boundary fallback, report with stack |

Turning this table into code gives the whole app one vocabulary. Every data layer converts raw failures into a small set of kinds, and the UI switches on kind rather than inspecting status codes everywhere:

```js title="classify.js"
class HttpError extends Error {
  constructor(status, body) {
    super(`HTTP ${status}`);
    this.name = "HttpError";
    this.status = status;
    this.body = body;
  }
}

// Map any failure to the decision the UI has to make.
function classify(err) {
  if (err.name === "AbortError") return { kind: "cancelled", retry: false };
  if (err.name === "TimeoutError") return { kind: "timeout", retry: true };
  if (err instanceof TypeError) return { kind: "network", retry: true };
  if (err instanceof HttpError) {
    if (err.status === 401) return { kind: "unauthenticated", retry: false };
    if (err.status === 403) return { kind: "forbidden", retry: false };
    if (err.status === 404) return { kind: "not-found", retry: false };
    if (err.status === 409 || err.status === 422) return { kind: "invalid", retry: false };
    if (err.status === 429 || err.status >= 500) return { kind: "server", retry: true };
  }
  return { kind: "bug", retry: false };
}

const samples = [
  new TypeError("Failed to fetch"),
  new DOMException("signal timed out", "TimeoutError"),
  new DOMException("aborted", "AbortError"),
  new HttpError(403),
  new HttpError(422, { field: "email" }),
  new HttpError(503),
  new RangeError("Invalid array length"),
];
for (const e of samples) console.log(e.name.padEnd(12), JSON.stringify(classify(e)));
```

```output
TypeError    {"kind":"network","retry":true}
TimeoutError {"kind":"timeout","retry":true}
AbortError   {"kind":"cancelled","retry":false}
HttpError    {"kind":"forbidden","retry":false}
HttpError    {"kind":"invalid","retry":false}
HttpError    {"kind":"server","retry":true}
RangeError   {"kind":"bug","retry":false}
```

Two details deserve attention. First, `fetch` resolves normally for a `503`; the `HttpError` exists because the data layer must check `response.ok` and throw ([[b3-fetch-ok-status]]). Second, treating `TypeError` as "network" is only safe for errors thrown by `fetch` itself. A `TypeError` from your own code (reading a property of `undefined`) is a bug, so in a real client wrap the `fetch` call alone and convert its rejection into a dedicated `NetworkError` rather than classifying every `TypeError` the same way. A consistent server **error envelope** (a stable JSON shape with a code, message and correlation ID) makes the server half of this table reliable ([[b6-error-envelopes]]).

The second axis, scope, is answered by where the failing data is used. A failed recommendations widget affects one panel; a failed session check affects the whole app. Scope decides which boundary catches the error, which is the subject of the next section.

## Error Boundaries at Product Edges {#b6-error-boundaries-sd}

An **error boundary** is a React component that catches errors thrown while rendering its children, shows a fallback UI instead, and keeps the rest of the application mounted. In React 19 it is still written as a class component with `static getDerivedStateFromError` (to switch to the fallback) and `componentDidCatch` (to report), or with a library such as `react-error-boundary`. Without any boundary, an error during rendering unmounts the entire root and the user sees a blank page. The mechanics are covered in [[b4-error-boundaries]]; this section is about the system design question: **where do the boundaries go?**

### What boundaries catch, and what they don't

Boundaries catch errors thrown during rendering, in lifecycle methods, and in constructors of components below them. With Suspense-based data fetching (React 19's `use`, TanStack Query with `throwOnError` or `useSuspenseQuery`), a rejected data promise is rethrown during render, so the nearest boundary catches data failures too. Boundaries do **not** catch errors in event handlers, in plain `setTimeout` callbacks, in un-awaited promises, or in the boundary itself ([[b4-error-boundary-misses]]). For those, handle the error locally (show an inline message after a failed button action) or move it into state so it is rethrown in render. Actions passed to `useActionState` or a form's `action` in React 19 report their errors through returned state, which you render explicitly.

### Placing boundaries at product edges

A **product edge** is a point where the user would accept losing one part of the page while keeping the rest: a route, a sidebar, a widget, a third-party embed. Good placement follows three levels:

1. **Root boundary** around the entire app. The last resort: a full-page message with "Reload" and a support reference. It should almost never be seen; if it is, a lower boundary is missing.
2. **Route boundaries** around each page's content, inside the app shell. If the order page crashes, the navigation, header and sign-out button still work, so the user can go somewhere else. Frameworks build this in: Next.js `error.tsx` per route segment, React Router `errorElement`/`ErrorBoundary` per route ([[b4-next-loading-errors]]).
3. **Widget boundaries** around independent, non-essential sections: recommendations, a reviews panel, a chart, an ad slot, a third-party chat widget. These fail quietly with a compact fallback or, for decorative content, by rendering nothing.

```mermaid title="Boundary placement for a product page"
flowchart TD
  R["Root boundary: full-page fallback"] --> S["App shell: header, nav"]
  S --> RB["Route boundary: product page"]
  RB --> M["Product details (essential)"]
  RB --> W1["Widget boundary: reviews"]
  RB --> W2["Widget boundary: recommendations"]
  RB --> W3["Widget boundary: third-party chat"]
```

The essential product details sit under the route boundary with no boundary of their own, deliberately. If the main content cannot render, showing a page with working reviews but no product is worse than an honest route-level error. **Wrap what can fail independently; let essential content fail with its page.**

### A boundary that recovers

A fallback without a way out is a dead end. A good fallback offers a retry that resets the boundary and re-renders the children, and resets automatically when the inputs change (for example navigating to another product):

```jsx title="WidgetBoundary.jsx"
class WidgetBoundary extends React.Component {
  state = { error: null };

  static getDerivedStateFromError(error) {
    return { error };
  }

  componentDidCatch(error, info) {
    // Real apps send this to an error tracker with route and release tags.
    console.log(`[report] ${this.props.name}: ${error.message}`);
  }

  componentDidUpdate(prev) {
    // A new product id is a new chance: clear the error automatically.
    if (this.state.error && prev.resetKey !== this.props.resetKey) {
      this.setState({ error: null });
    }
  }

  render() {
    if (!this.state.error) return this.props.children;
    return (
      <div role="alert">
        <p>{this.props.name} could not be loaded.</p>
        <button onClick={() => this.setState({ error: null })}>Try again</button>
      </div>
    );
  }
}

let failuresLeft = 1;
function Reviews() {
  if (failuresLeft-- > 0) throw new Error("reviews service returned malformed data");
  return <p>4.6 out of 5 from 312 reviews</p>;
}

function App() {
  return (
    <main>
      <h1>Trail Runner X</h1>
      <WidgetBoundary name="Reviews" resetKey="runner-x">
        <Reviews />
      </WidgetBoundary>
    </main>
  );
}
```

When this renders, `Reviews` throws once, the boundary shows "Reviews could not be loaded." with a button while the heading stays visible, and clicking "Try again" re-renders `Reviews`, which now succeeds. In development React also logs the caught error to the console, so you will see more than the `[report]` line. Retrying only helps if the cause can change: for a data-shape bug, the retry fails again, which is why the report matters more than the button.

### Reporting from boundaries

Each boundary is a natural reporting point because it knows the product context. Tag every report with the boundary name, route, release version, and a correlation ID from the failing request, and strip personal data. Then dashboards can say "reviews widget errors rose after release 412" rather than "errors went up" ([[b4-error-reporting]], [[b6-observability]]). Global handlers (`window.onerror`, `unhandledrejection`) remain necessary for errors outside React's render.

> [!MISTAKE] One boundary at the root and nothing else
> It prevents the white screen but turns every widget failure into a full-page outage. If the root fallback is ever seen in production, ask which lower boundary was missing.

## Retry, Timeout & Fallback UI {#b6-retry-fallback}

Many failures are **transient**: a dropped packet, a server instance restarting, a brief overload. Trying again a moment later succeeds. A **retry policy** decides which failures to retry, how many times, and how long to wait; a **timeout** bounds how long any single attempt may take; a **fallback UI** is what the user sees while this happens and when it finally fails. These three only work together: retries without timeouts can hang forever, and timeouts without a fallback leave the user staring at a spinner.

### What is safe to retry

Retrying is safe only if repeating the request cannot cause a second effect. `GET` requests are **idempotent**: reading the price list twice does no harm. A `POST /orders` is not: if the first attempt reached the server and created the order but the response was lost, a blind retry creates a second order and charges the card twice. The fix is an **idempotency key**, a unique ID generated per user action and sent with the request, so the server can recognise the repeat and return the original result (see [[b6-forms-checkout-ux]] for a runnable version). Without one, never auto-retry a mutation; show an error and let the user check the state.

Also never retry failures the user must fix (`400`, `422`), permissions (`401`, `403`), or cancellations. Retrying `429 Too Many Requests` is correct but must respect the `Retry-After` header when present.

### Backoff and jitter

Waiting a fixed 1 second between retries is a problem at scale. When a server hiccups, a hundred thousand clients fail together, wait exactly one second together, and hit the recovering server together: a **thundering herd** that can knock it down again. Two techniques fix this:

- **Exponential backoff**: double the delay after each failure (200 ms, 400 ms, 800 ms…) up to a cap, so the load falls off quickly.
- **Jitter**: randomise each delay so clients spread out. "Full jitter" picks a delay uniformly between zero and the current backoff cap.

### A complete retry helper

The function below combines a per-attempt timeout using `AbortSignal.timeout` (available in modern browsers and Node 17.3+), capped exponential backoff, full jitter, and a predicate that decides retryability. The `random` option is injected so the output is reproducible; in production it defaults to `Math.random`.

```js title="withRetry.js"
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

async function withRetry(operation, { attempts = 3, baseMs = 200, maxMs = 2000,
  timeoutMs = 1000, random = Math.random, isRetryable } = {}) {
  for (let attempt = 1; ; attempt++) {
    try {
      // A fresh timeout per attempt: one slow try must not eat the whole budget.
      return await operation(AbortSignal.timeout(timeoutMs), attempt);
    } catch (err) {
      if (attempt >= attempts || !isRetryable(err)) throw err;
      const cap = Math.min(maxMs, baseMs * 2 ** (attempt - 1));
      const delay = Math.round(random() * cap);
      console.log(`attempt ${attempt} failed (${err.message}); waiting ${delay} ms`);
      await sleep(delay);
    }
  }
}

// Fake server: fails twice with 503, then succeeds.
let calls = 0;
async function loadPrices(signal, attempt) {
  calls++;
  if (calls <= 2) throw Object.assign(new Error("HTTP 503"), { status: 503 });
  return { prices: [9, 19], attempt };
}

const retryable = (e) => e.status === 503 || e.name === "TimeoutError";
withRetry(loadPrices, { random: () => 0.5, isRetryable: retryable })
  .then((r) => console.log("ok", JSON.stringify(r)));
```

```output
attempt 1 failed (HTTP 503); waiting 100 ms
attempt 2 failed (HTTP 503); waiting 200 ms
ok {"prices":[9,19],"attempt":3}
```

Trace it: attempt 1 fails with a retryable `503`; the cap is `200 * 2^0 = 200`, and half of it is 100 ms. Attempt 2's cap doubles to 400, so the wait is 200 ms. Attempt 3 succeeds. If the third attempt had failed too, `attempt >= attempts` rethrows the last error to the caller, which shows the fallback. In a real `fetch` you pass the signal through: `fetch(url, { signal })`. If the user navigates away, combine the timeout with the component's own abort signal (`AbortSignal.any([timeoutSignal, controller.signal])`, available in current browsers and Node 20.3+) so leaving the page stops the retries too.

The signal only works if the operation listens. `fetch` does; your own async code must check it:

```js title="timeout.js"
async function slow(signal) {
  await new Promise((resolve, reject) => {
    const t = setTimeout(resolve, 500);
    signal.addEventListener("abort", () => { clearTimeout(t); reject(signal.reason); });
  });
  return "done";
}
slow(AbortSignal.timeout(100)).catch((e) => console.log(e.name, "-", e.message));
```

```output
TimeoutError - The operation was aborted due to timeout
```

The rejection reason is a `DOMException` named `TimeoutError`, distinct from the `AbortError` produced by `controller.abort()`. That difference is what lets `classify` treat a timeout as retryable and a user-initiated cancellation as silent. (The exact message text differs between browsers and Node.)

In practice you rarely write this helper yourself: TanStack Query retries failed queries three times with exponential backoff by default (and does not retry mutations by default), and you configure `retry` to skip `4xx` errors ([[b4-tanstack-query]]). Knowing the mechanics lets you set those options deliberately.

### Fallback UI while retrying and after

The user should always know which phase they are in:

- **First load, waiting**: skeleton or spinner. After a threshold (say 3 seconds), add "Still loading…", so slowness is acknowledged.
- **Retrying with data on screen**: keep showing the previous data, possibly with a small "Reconnecting" indicator. Never replace good data with a spinner because a background refresh failed.
- **Final failure**: a section-level message naming what failed and a "Try again" button. If the cause is offline, retry automatically on the browser's `online` event.
- **Stale fallback**: if a cached copy exists (query cache, service worker cache), show it with "Showing data from 10:42". Old data with a timestamp beats no data for most read-only screens; it is wrong for prices at checkout.

Finally, budget the total: three attempts with a 10-second timeout each can keep a user waiting over 30 seconds. Set timeouts from what the user will tolerate on that screen, not from the server's worst case.

```quiz
Q: A "Place order" request times out after 10 seconds. What should the client do?
- [ ] Retry automatically, because timeouts are transient
- [ ] Show "Order failed" and let the user submit again freely
- [x] Retry only if the request carries an idempotency key; otherwise show an uncertain state and check the order status
- [ ] Ignore it, because the order probably succeeded
> A timeout does not tell you whether the server processed the order. Blind retries or a fresh submit can create a duplicate charge. With an idempotency key the retry is safe because the server returns the original result; without one, the honest UI says the outcome is unknown and checks the order status before allowing another attempt.
```

## Empty, Partial & Degraded States {#b6-empty-error-states}

A data-driven screen has more states than "loading" and "loaded". An **empty state** means the request succeeded and there is genuinely nothing to show. An **error state** means the request failed. A **partial state** means some of the data arrived and some did not. A **degraded state** means the product is deliberately running with reduced capability because a dependency is down or slow. Each needs its own design, because each tells the user something different and offers a different next step.

### Why they must be distinct

The commonest bug is rendering an empty list when a request failed. Code like `const items = data?.items ?? []` turns "the orders service is down" into "You have no orders", which is false and alarming for someone who just placed one. The fix is to model states explicitly rather than inferring them from missing values ([[b4-async-ui-states]]):

```ts title="screenState.ts"
type ScreenState<T> =
  | { status: "loading" }
  | { status: "error"; kind: string; retry: () => void }
  | { status: "empty"; reason: "no-data" | "no-matches" | "no-access" }
  | { status: "ready"; data: T; failedSections: string[]; stale: boolean };

function describe(s: ScreenState<string[]>): string {
  switch (s.status) {
    case "loading": return "skeleton";
    case "error": return `error (${s.kind}) with retry`;
    case "empty": return `empty: ${s.reason}`;
    case "ready":
      return `${s.data.length} items` +
        (s.failedSections.length ? `, unavailable: ${s.failedSections.join(", ")}` : "") +
        (s.stale ? ", showing cached data" : "");
  }
}

console.log(describe({ status: "empty", reason: "no-matches" }));
console.log(describe({ status: "error", kind: "network", retry: () => {} }));
console.log(describe({ status: "ready", data: ["a", "b"], failedSections: ["ratings"],
  stale: true }));
```

```output
empty: no-matches
error (network) with retry
2 items, unavailable: ratings, showing cached data
```

With a discriminated union, TypeScript forces every consumer to handle each status, and an `error` cannot be confused with an `empty`. The `switch` is exhaustive, so adding a new status produces a compile error everywhere it is not handled.

### Kinds of empty

Empty states are not all the same, and the reason changes the message and action:

- **First use** ("You have no projects yet"): explain the value and offer the primary action, "Create a project". This is often a new user's first impression.
- **No matches** for a search or filter: show the active filters and offer "Clear filters"; suggest spelling corrections if available. Do not say "No data".
- **Cleared by the user** (inbox zero, all tasks done): a short confirmation is enough.
- **No access**: the list exists but the user cannot see it. Say so and offer to request access, rather than pretending it is empty; but be careful not to reveal the existence of resources the user should not know about.

### Partial states

Pages usually combine several data sources: a dashboard has six widgets, a product page has details, stock, reviews and recommendations. When one source fails, the page should still render the rest, with the failed section showing its own compact error. This is the data-level counterpart of widget error boundaries. It needs two decisions per section: is it **essential** (the page is meaningless without it, so its failure becomes the page error) or **supplementary** (it degrades independently)? For a product page, details are essential, reviews are supplementary. With GraphQL, a response can contain both `data` and `errors`, so partial responses arrive as a normal case and the UI must check field-level errors.

Partial lists need the same care: in infinite scroll, a failure loading page 4 should show a "Couldn't load more. Retry" row at the bottom, not wipe pages 1 to 3.

### Degraded modes

A **degraded mode** is a planned, reduced version of the product that runs when a dependency fails. Examples: a store whose recommendation service is down shows bestsellers from a static list; a search page whose personalised ranking times out falls back to plain relevance; a chat app offline queues outgoing messages and marks them "Sending" until reconnected; a site under heavy load disables live stock counts behind a feature flag (a kill switch). The design work is deciding in advance what the fallback is, making it visible where it matters ("Prices may be out of date"), and recording that the degradation happened so operators can see it.

Not everything should degrade silently. Anything where stale or substituted data could cause harm (balances, prices at checkout, medical or legal content) should fail visibly rather than show a fallback that looks authoritative.

### Accessible state changes

States change without a page load, so screen-reader users need them announced. Put error messages in an element with `role="alert"` (assertive) when they need immediate attention, and use `role="status"` (polite) for "Loading results" and "12 results found". Move focus to the error summary after a failed form submit. Do not rely on colour alone for error states ([[b4-react-accessibility]]).

```quiz
Q: An orders page uses `data?.orders ?? []` and the API is down. What does the user see, and what is the fix?
- [ ] A spinner forever; add a timeout
- [x] "You have no orders", which is false; model error and empty as separate states
- [ ] A blank page; add a root error boundary
- [ ] The error message from the API; nothing to fix
> When the request fails `data` is undefined, the fallback produces an empty array, and the UI renders its empty state. The user is told something untrue. A tagged state (`error` vs `empty`) makes the failure impossible to render as "no data".
```

## How it works internally

Putting the pieces together, a failure travels through layers, and each layer has one job. The **transport layer** (the HTTP client) turns raw failures into typed errors and applies timeouts. The **data layer** (query cache) applies the retry policy, keeps the last good data, and exposes status. The **component** renders the state: skeleton, data, empty, partial or inline error. **Boundaries** catch what escapes render. **Global handlers** catch what escapes everything, and all layers report with the same correlation ID.

```mermaid title="Path of a failed request"
sequenceDiagram
  participant U as User
  participant C as Component
  participant Q as Query cache
  participant H as HTTP client
  participant S as Server
  U->>C: opens page
  C->>Q: useQuery(orders)
  Q->>H: fetch with timeout
  H->>S: GET /orders
  S-->>H: 503
  H-->>Q: HttpError (server, retryable)
  Q->>H: retry after backoff
  S-->>H: 503
  Q-->>C: status error, last data kept
  C-->>U: section error with Try again
```

## In real systems

Mature products treat failure states as designed screens: design systems include empty-state and error components with consistent copy, and product specs list the loading, empty, error and partial states for every screen. Teams track client error rates per route and release, and a release whose error rate rises is rolled back automatically. Session expiry is handled centrally: the HTTP client catches `401`, attempts one token refresh, retries the original request once, and only then redirects to sign-in, preserving unsaved input. Offline-capable apps (email, notes, chat) persist outgoing mutations and replay them when the connection returns.

## Trade-offs and alternatives

More boundaries and states mean more UI to design and test. Too many widget boundaries produce a page full of small error boxes, which is worse than one clear message; group sections that fail together. Aggressive retries improve success rates for users but add server load during incidents; a client-side circuit breaker (stop trying for a while after repeated failures) protects the backend. Stale fallbacks improve availability at the cost of correctness, which is acceptable for a news feed and not for a bank balance.

## Common mistakes

- **Generic toasts for everything.** "Something went wrong" gives no next step. Classify and respond per kind.
- **Showing errors for cancelled requests.** Navigation aborts produce `AbortError`; treat it as silent.
- **Retrying non-idempotent mutations.** Causes duplicates. Use idempotency keys or no automatic retry.
- **Replacing good data with an error on background refresh failure.** Keep the data and show a small stale indicator.
- **Losing user input on error.** A failed submit must keep the form filled; a session expiry must preserve the draft.
- **Logging personal data in error reports.** Scrub tokens, emails and form values before sending.

## Interview perspective

When an interviewer asks "how does your design handle failures?", walk through classification (network, server, auth, validation, bug), containment (root, route, widget boundaries, with the reason for each), recovery (which calls retry, with what backoff and timeout, and why mutations need idempotency keys), user-facing states (loading, empty, error, partial, stale, offline), and observability (correlation IDs, release tags, per-route error rates). Strong candidates name a degraded mode for the most fragile dependency and explain what the user sees.

Typical follow-ups: *"What if the user double-clicks Pay?"* (disable while pending, idempotency key); *"What happens on a flaky mobile network?"* (timeouts sized to the screen, retry on `online`, cached data with timestamps); *"How would you debug an error users report but you cannot reproduce?"* (correlated client and server logs, release and route tags, session context in the error tracker).

## Practice

1. Extend `classify` to read a `Retry-After` header from a `429` and return the delay.
2. Change `withRetry` to accept an external `AbortSignal` and combine it with the timeout using `AbortSignal.any`, so cancelling stops pending retries.
3. For a dashboard with six widgets, decide which are essential and which supplementary, and sketch the page in each failure combination.
4. Write the copy for four empty states of a task app: first use, no matches, all done, no access.

## Quick revision {#quick-revision}

- Classify by cause (network, timeout, server, auth, forbidden, not found, validation, cancelled, bug) and scope.
- `fetch` rejects only on network failure; check `response.ok` and throw typed errors.
- Error boundaries catch render-time errors (including Suspense data errors), not event handlers or stray promises.
- Place boundaries at root (last resort), routes (keep shell alive) and independent widgets. Essential content fails with its page.
- Fallbacks need a way out: retry that resets the boundary, reset on key change, and a report with route, release, correlation ID.
- Retry only idempotent or idempotency-keyed operations and transient failures; honour `Retry-After`.
- Per-attempt timeouts (`AbortSignal.timeout`), capped exponential backoff, full jitter. `TimeoutError` vs `AbortError`.
- Keep previous data on refresh failure; show stale data with a timestamp where safe.
- Model loading, error, empty, partial, ready as a discriminated union; never derive empty from a failure.
- Degraded modes are planned fallbacks, visible where correctness matters. Announce state changes with `role="alert"`/`role="status"`.

## Key takeaways {#key-takeaways}

- Errors are part of the UI state machine, not exceptional paths to hide behind a toast.
- Boundary placement sets the blast radius; wrap what can fail independently.
- Retries need timeouts, backoff with jitter, and idempotency; otherwise they cause outages or duplicates.
- Empty, error, partial and degraded are different facts and need different screens and actions.
- Every failure the user sees should come with a next step, and every failure the team needs should come with context.
