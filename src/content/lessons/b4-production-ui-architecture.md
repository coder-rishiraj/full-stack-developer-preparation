---
summary: Production UI architecture is the set of cross-cutting systems every real React app needs beyond its components — a data layer, a consistent way to handle errors and loading, authentication, feature flags, configuration and a design system. You will learn what each system is for, how to build a simple version, and the decisions that keep it maintainable as the app grows.
difficulty: advanced
minutes: 75
objectives:
  - Design an API layer that centralises requests, typing, caching and error normalisation
  - Plan where errors are caught, shown, retried and reported across a React app
  - Choose loading-state patterns — skeletons, Suspense boundaries, optimistic updates — that avoid flicker and layout shift
  - Integrate authentication and authorization in the UI without treating the client as a security boundary
  - Use feature flags and environment configuration safely, including what must never reach the browser
  - Explain how a design system plugs into an app through tokens, components and governance
---

## Introduction

Tutorials teach React by building components. Production apps are mostly built from something else: the **systems that every component relies on**. When a product page loads, it calls an API through a shared client that adds an auth token, parses the response and turns failures into typed errors. While it waits, a skeleton from the design system holds the layout. If the request fails, an error boundary shows a retry button and a monitoring tool records the failure. A feature flag decides whether the new reviews panel appears, and environment configuration tells the client which API host to use.

None of these pieces is a "component" in the usual sense, yet together they decide whether the app is reliable, consistent and safe. This lesson calls them **production UI architecture**: the cross-cutting layers that sit between your components and the outside world. It covers seven of them:

- the **API and data layer** — how requests are made, typed, cached and shared;
- **error architecture** — where errors are caught, shown, recovered from and reported;
- **loading-state architecture** — how waiting looks, and where;
- **authentication and authorization integration** — who the user is and what the UI lets them do;
- **feature flags** — turning features on and off without deploying;
- **configuration and environments** — the values that differ between development, staging and production;
- **design-system integration** — the shared visual and component foundation.

Each section explains the problem, shows a minimal version you could build, and describes what mature teams add. The previous lesson, [[b4-component-boundaries]], covered how to divide the app into features; this lesson covers the shared plumbing those features plug into.

## Before you start

- **Component boundaries and feature folders** — see [[b4-component-boundaries]].
- **Promises and `async`/`await`** — the API examples use them. See [[b1-async-await]] if needed, or [[b4-data-fetching]].
- **Error boundaries and Suspense** — the basic mechanics. See [[b4-error-boundaries]] and [[b4-suspense]].
- **Context** — several layers are provided through context. See [[b4-context-api]].

## The intuition

Think of a restaurant. Diners see waiters and plates — the components. Behind the kitchen door there is a supplier system that orders ingredients (data layer), a procedure for when a dish goes wrong (error handling), a standard way of telling diners their food is coming (loading states), a host who checks reservations (auth), a manager who can take a dish off the menu tonight (feature flags), and recipes that change slightly between branches (configuration). Every dish uses the same plates and cutlery (design system).

A restaurant without those systems can still serve one meal. It cannot serve a thousand consistently. The same is true of a React app: each system exists because doing the job ad hoc in every component produces inconsistency, duplicated bugs and security holes.

## API & Data Layer {#b4-api-data-layer}

The **API and data layer** is the part of the app that talks to servers. It decides how requests are built (base URL, headers, auth), how responses are parsed and typed, how failures become errors the UI understands, and how fetched data is cached and shared between components. Its purpose is that **no component calls `fetch` directly**.

### Why not `fetch` in every component

Calling `fetch` inside components works for a demo. At scale it produces the same bugs everywhere: one component forgets to check `response.ok` (`fetch` resolves even for a 500 status), another forgets the auth header, a third parses dates differently, and two components showing the same user both fetch it. Race conditions appear when a fast response is overtaken by a slow one ([[b4-request-race-conditions]]). Each fix has to be applied in dozens of places.

A data layer fixes these once. It usually has three levels:

```mermaid title="Layers of a data layer"
flowchart TB
  C["Component"] --> H["Feature hook: useProduct(id)"]
  H --> Q["Server cache: TanStack Query / SWR"]
  Q --> F["Feature API: getProduct(id)"]
  F --> X["HTTP client: base URL, auth, errors, parsing"]
  X --> S["Server"]
```

### Level 1: the HTTP client

The client is a small wrapper around `fetch` that every request goes through. Here is a runnable version with a fake `fetch` so you can see its behaviour:

```js title="http.js — a minimal HTTP client"
class ApiError extends Error {
  constructor(status, code, message) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.code = code;
  }
}

function createClient({ baseUrl, getToken, fetchImpl = fetch }) {
  return async function request(path, { method = 'GET', body, signal } = {}) {
    const headers = { Accept: 'application/json' };
    const token = getToken();
    if (token) headers.Authorization = `Bearer ${token}`;
    if (body !== undefined) headers['Content-Type'] = 'application/json';

    const res = await fetchImpl(baseUrl + path, {
      method, headers, signal,
      body: body === undefined ? undefined : JSON.stringify(body),
    });
    const data = res.status === 204 ? null : await res.json();
    if (!res.ok) {
      // Normalise every server error into one shape the UI understands.
      throw new ApiError(res.status, data?.code ?? 'UNKNOWN', data?.message ?? res.statusText);
    }
    return data;
  };
}

// A fake server so the example runs anywhere.
async function fakeFetch(url, init) {
  console.log(init.method, url, 'auth:', init.headers.Authorization ?? 'none');
  if (url.endsWith('/products/1')) {
    return { ok: true, status: 200, json: async () => ({ id: 1, name: 'Lamp' }) };
  }
  return {
    ok: false, status: 404, statusText: 'Not Found',
    json: async () => ({ code: 'NOT_FOUND', message: 'No such product' }),
  };
}

const request = createClient({
  baseUrl: 'https://api.example.com',
  getToken: () => 'abc123',
  fetchImpl: fakeFetch,
});

console.log(await request('/products/1'));
try {
  await request('/products/2');
} catch (e) {
  console.log(e.name, e.status, e.code, e.message);
}
```

```output
GET https://api.example.com/products/1 auth: Bearer abc123
{ id: 1, name: 'Lamp' }
GET https://api.example.com/products/2 auth: Bearer abc123
ApiError 404 NOT_FOUND No such product
```

Four decisions live here and nowhere else: the base URL comes from configuration, the token is attached automatically, non-2xx responses always throw, and every thrown error has the same shape (`status`, `code`, `message`). Components and hooks can now rely on those facts. Accepting a `signal` lets callers cancel requests with an `AbortController` ([[b4-request-cancellation]]).

### Level 2: typed feature API functions

Each feature defines functions that describe its endpoints in domain terms:

```ts title="features/products/api.ts"
import { z } from 'zod';
import { request } from '@/shared/lib/http';

const Product = z.object({ id: z.number(), name: z.string(), price: z.number() });
export type Product = z.infer<typeof Product>;

export async function getProduct(id: number, signal?: AbortSignal): Promise<Product> {
  return Product.parse(await request(`/products/${id}`, { signal }));
}
```

TypeScript types alone cannot check what a server actually sends; they are erased at runtime. Parsing with a schema library such as Zod (shown) at the boundary turns "the API changed shape" from a mysterious `undefined` deep in a component into a clear error at the point of entry. Many teams instead generate types and clients from an OpenAPI or GraphQL schema, which keeps client and server in sync automatically.

### Level 3: the server cache

The last level decides **when** to fetch and **who shares** the result. Libraries such as [[b4-tanstack-query]] and [[b4-swr]] keep a cache keyed by request (for example `['product', 1]`). Two components asking for the same key share one request and one cached value ([[b4-request-deduplication]]); data is refetched when stale, on window focus or after a mutation invalidates it ([[b4-data-caching]]).

```tsx title="features/products/hooks/useProduct.ts"
export function useProduct(id: number) {
  return useQuery({
    queryKey: ['product', id],
    queryFn: ({ signal }) => getProduct(id, signal),
    staleTime: 60_000, // treat as fresh for a minute
  });
}
```

Components call `useProduct(id)` and receive `data`, `error` and status flags. They do not know about URLs, tokens, schemas or caching — the data layer owns all of that. In frameworks with [[b4-server-components]], the cache may instead live on the server (Next.js `fetch` caching, or a database query in an async component), but the layering — client, typed API, cache, component — is the same.

### Mutations

Writes (`POST`, `PUT`, `DELETE`) go through the same client. After a write succeeds, the data layer **invalidates** affected cache keys so readers refetch, or updates the cache directly. For instant feedback, an **optimistic update** writes the expected result into the cache before the server answers and rolls back on failure ([[b4-optimistic-updates]]). Keeping these rules in feature hooks such as `useAddToCart()` means components never need to know which cache keys a write affects.

## Error Architecture {#b4-error-architecture}

**Error architecture** is a deliberate plan for what happens when something fails: which layer catches each kind of error, what the user sees, how they recover, and how the team finds out. Without a plan, some failures show a blank screen, others are silently swallowed and the rest show raw messages like `TypeError: Cannot read properties of undefined`.

### Classify the failures

Different failures need different handling. A useful classification:

| Failure | Example | Who handles it | User sees |
|---|---|---|---|
| Expected, recoverable | 404 product, validation error | The feature, as normal UI | Inline message, "not found" page |
| Transient | Network timeout, 503 | Data layer retries, then the feature | "Try again" button |
| Authentication | 401 expired session | Global handler | Redirect to sign-in |
| Programming bug | Reading a field of `undefined` during render | Error boundary | Fallback panel, report sent |
| Fatal | App shell itself crashes | Root error boundary | Full-page "something went wrong" |

The most important distinction is between **expected errors** and **unexpected errors**. A product that does not exist is not a crash — it is a normal outcome with its own design. Treating it as an exception that bubbles to an error boundary produces a generic "something went wrong" where the user should see "this product is no longer available". Expected errors are *data* the component renders; unexpected errors are *exceptions* a boundary catches.

### Normalise at the edge

Errors arrive in many shapes: `ApiError` from the client, `TypeError` from `fetch` on a network failure, `AbortError` on cancellation, Zod errors from parsing. A single function that maps them to a small set of UI-relevant kinds keeps every component simple:

```js title="toUiError.js — normalise any thrown value"
function toUiError(err) {
  if (err?.name === 'AbortError') return { kind: 'cancelled' };
  if (err?.name === 'ApiError') {
    if (err.status === 401) return { kind: 'unauthenticated' };
    if (err.status === 403) return { kind: 'forbidden' };
    if (err.status === 404) return { kind: 'not-found' };
    if (err.status >= 500) return { kind: 'server', retryable: true };
    return { kind: 'request', message: err.message };
  }
  if (err instanceof TypeError) return { kind: 'network', retryable: true };
  return { kind: 'unknown' };
}

const api = (status) => Object.assign(new Error('x'), { name: 'ApiError', status });
const abort = Object.assign(new Error('aborted'), { name: 'AbortError' });

console.log(toUiError(api(404)));
console.log(toUiError(api(503)));
console.log(toUiError(new TypeError('Failed to fetch')));
console.log(toUiError(abort));
console.log(toUiError('a string was thrown'));
```

```output
{ kind: 'not-found' }
{ kind: 'server', retryable: true }
{ kind: 'network', retryable: true }
{ kind: 'cancelled' }
{ kind: 'unknown' }
```

Note the last case: JavaScript lets code throw any value, not only `Error` objects, so the function must not assume `err.message` exists. Cancelled requests map to their own kind because they are not failures at all — a component that unmounted should show nothing.

### Layers of catching

Errors are caught at three levels, each with a different job.

**In the data layer.** Retries for transient failures (TanStack Query retries failed queries three times by default with exponential backoff), global handling of `401` (clear the session, redirect to sign-in) and attaching request IDs for debugging.

**In the feature.** The component reads the error from the hook and renders a designed state: "not found", "you don't have access", a retry button. This is ordinary rendering, not exception handling. See [[b4-error-states]].

**In error boundaries.** Anything thrown during rendering that nobody handled reaches the nearest [[b4-error-boundaries|error boundary]]. Boundaries are placed at several levels: one at the root as the last resort, one per route so a broken page leaves navigation working, and one around each independent widget (a chart, a third-party embed) so one failure does not blank the page.

```tsx title="Boundaries at three levels"
<RootErrorBoundary fallback={<FullPageError />}>        {/* last resort */}
  <AppShell>
    <RouteErrorBoundary>                                  {/* per route */}
      <ProductPage>
        <ErrorBoundary fallback={<WidgetError />}>        {/* per widget */}
          <ReviewsPanel />
        </ErrorBoundary>
      </ProductPage>
    </RouteErrorBoundary>
  </AppShell>
</RootErrorBoundary>
```

As of React 19, error boundaries are still written as class components (with `static getDerivedStateFromError` and `componentDidCatch`); most teams use the `react-error-boundary` package, which wraps that class in a function-friendly API with `resetKeys` and `onReset` for recovery ([[b4-error-recovery]]).

### What boundaries miss

Error boundaries only catch errors thrown while React renders, runs lifecycle methods or constructs class components. They do **not** catch errors in event handlers, in `setTimeout` callbacks, in promises you do not await in render, or during server-side rendering ([[b4-error-boundary-misses]]). An `onClick` that calls a failing API must catch the error itself and set error state. A common trick for sending an async error to the nearest boundary is to rethrow it inside a state updater:

```tsx title="Sending an async error to the nearest boundary"
const [, setState] = useState();
async function handleSave() {
  try {
    await save();
  } catch (e) {
    setState(() => { throw e; }); // throws during the next render
  }
}
```

`react-error-boundary` packages the same idea as the `showBoundary` function from its `useErrorBoundary` hook. Use it only for truly unexpected failures; an expected save failure deserves an inline message.

### Reporting

Every caught unexpected error should reach a monitoring service with enough context to fix it. React 19 added root-level callbacks to `createRoot` for this: `onCaughtError` (caught by a boundary), `onUncaughtError` (not caught) and `onRecoverableError` (React recovered automatically, for example from a hydration mismatch). Reporting details are covered in [[b4-react-observability]].

## Loading-State Architecture {#b4-loading-architecture}

**Loading-state architecture** is the plan for what users see while data or code is on its way: where spinners or skeletons appear, which parts of the page wait together, and how to avoid flicker and layout jumps. Without a plan, each component shows its own spinner, the page pops in piece by piece, and content shifts as each part arrives.

### Model status explicitly

A component fetching data is always in one of a few states. Modelling them as a **discriminated union** rather than separate booleans makes impossible states impossible:

```ts title="Status as a union, not booleans"
// Bad: isLoading && error && data can all be set at once.
type Bad = { isLoading: boolean; error?: Error; data?: Product };

// Good: exactly one state at a time.
type Status =
  | { state: 'idle' }
  | { state: 'loading' }
  | { state: 'success'; data: Product }
  | { state: 'error'; error: Error };
```

Server-cache libraries already return a status of this kind. One subtlety they expose is the difference between **the first load** (no data yet — show a skeleton) and **a background refetch** (old data is on screen — keep showing it, perhaps with a subtle indicator). TanStack Query calls these `isPending` and `isFetching`. Replacing visible content with a spinner on every refetch is a common source of flicker.

### Where to wait: Suspense boundaries

[[b4-suspense|Suspense]] lets a component declare "I am not ready" by suspending, and the nearest `<Suspense>` ancestor shows its fallback. The *placement* of boundaries is the architectural decision. One boundary around the whole page means everything appears at once after the slowest request. One boundary per small widget means many spinners popping in independently. A good design groups content that should appear together:

```tsx title="Grouping by what should appear together"
<ProductPage>
  <Suspense fallback={<ProductHeaderSkeleton />}>
    <ProductHeader />          {/* name, price, image: show together */}
  </Suspense>
  <Suspense fallback={<ReviewsSkeleton />}>
    <ReviewsPanel />           {/* secondary content, may arrive later */}
  </Suspense>
</ProductPage>
```

Nested boundaries reveal content progressively from the outside in ([[b4-nested-suspense]]). With streaming server rendering, each boundary's HTML can be sent as soon as its data is ready ([[b4-streaming-ssr]]).

### Avoiding flicker and layout shift

- **Skeletons over spinners** for primary content. A skeleton with the same dimensions as the real content prevents **Cumulative Layout Shift (CLS)**, the Core Web Vital that measures unexpected movement ([[b3-core-web-vitals]]).
- **Delay spinners briefly.** A spinner that appears for 80 ms looks like a glitch. Showing it only after roughly 150–300 ms (a design choice, not a standard) avoids flashes on fast responses.
- **Keep old content during transitions.** When navigating between tabs, wrapping the update in `startTransition` tells React to keep showing the current UI instead of falling back to a Suspense fallback that has already been revealed ([[b4-transitions]]). `useTransition`'s `isPending` flag can dim the old content instead.
- **Prefetch.** Starting a request on link hover, or in a route loader, often removes the loading state entirely.

### Optimistic and pending UI for writes

For actions, the best loading state is often none: show the result immediately and reconcile when the server replies. React 19's `useOptimistic` ([[b4-use-optimistic]]) and server-cache optimistic updates support this. For forms, `useFormStatus` exposes whether the enclosing form is submitting, so the submit button can disable itself ([[b4-use-form-status]]). Choose optimistic updates only for actions that almost always succeed and are easy to undo visually — liking a post, not paying for an order.

### Avoid waterfalls

A **request waterfall** happens when a child starts fetching only after its parent's data arrives, so requests run one after another. Loading UI cannot fix that; data architecture can — by starting independent requests in parallel, hoisting fetching into route loaders or Server Components, or prefetching ([[b4-avoid-request-waterfalls]]).

## Authentication & Authorization Integration {#b4-auth-integration}

**Authentication** answers "who is this user?"; **authorization** answers "what may this user do?". **Auth integration** in a React app means making the user's identity and permissions available to the UI, protecting routes, attaching credentials to API requests and handling expiry — while remembering one rule above all others: **the browser is not a security boundary**.

### The rule: the server enforces, the UI reflects

Any code shipped to the browser can be read and changed by the user. Hiding the "Delete" button from non-admins is a convenience; the server must still refuse the delete request from a non-admin. If an API returns data the user may not see, hiding it in the UI does not protect it — the user can open the network panel. UI authorization exists to give a sensible experience, never to keep secrets.

### Where the session lives

Two common approaches:

| Approach | How it works | Main risk | Mitigation |
|---|---|---|---|
| HttpOnly session cookie | Server sets a cookie JavaScript cannot read; browser sends it automatically | Cross-Site Request Forgery (CSRF) | `SameSite` cookies, CSRF tokens |
| Token in JavaScript memory | App holds an access token and sends `Authorization: Bearer …` | Cross-Site Scripting (XSS) can steal it | Short-lived tokens, refresh via HttpOnly cookie |

Storing long-lived tokens in `localStorage` is widely discouraged because any XSS bug can read them. The general direction in current guidance (for example the IETF draft "OAuth 2.0 for Browser-Based Applications") is to keep tokens out of JavaScript where possible — HttpOnly cookies, or a **Backend-for-Frontend (BFF)** that holds tokens on the server and gives the browser only a session cookie. Frameworks like Next.js make the BFF pattern natural because server code runs next to the UI ([[b4-next-auth]]).

### Exposing auth to the UI

An auth provider at the app root loads the current user once and exposes it through context:

```tsx title="app/AuthProvider.tsx"
type Session =
  | { status: 'loading' }
  | { status: 'anonymous' }
  | { status: 'authenticated'; user: User; permissions: Set<string> };

const AuthContext = createContext<Session>({ status: 'loading' });

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const { data, isPending } = useQuery({ queryKey: ['me'], queryFn: getMe });
  const session: Session = isPending
    ? { status: 'loading' }
    : data
      ? { status: 'authenticated', user: data.user, permissions: new Set(data.permissions) }
      : { status: 'anonymous' };
  return <AuthContext value={session}>{children}</AuthContext>;
}

export const useSession = () => use(AuthContext);
```

The three-state union matters: `loading` is not the same as `anonymous`. Redirecting to sign-in while the session is still loading sends signed-in users to the login page on every refresh. (Rendering `<AuthContext>` directly as a provider and reading it with `use` are React 19 features; in React 18 use `<AuthContext.Provider>` and `useContext`.)

### Protecting routes and controls

A **route guard** waits for the session, then either renders the route or redirects ([[b4-protected-routes]], [[b4-auth-routing]]):

```tsx title="A route guard"
function RequireAuth({ children }: { children: React.ReactNode }) {
  const session = useSession();
  const location = useLocation();
  if (session.status === 'loading') return <FullPageSpinner />;
  if (session.status === 'anonymous') {
    return <Navigate to="/login" state={{ from: location }} replace />;
  }
  return children;
}
```

For controls inside a page, check **permissions, not roles**. `can('orders:refund')` keeps working when a new "support lead" role is added; `user.role === 'admin'` scattered across components must be found and edited. A small `<Can permission="orders:refund">` component or `useCan()` hook keeps the checks consistent.

Client-side guards still ship the protected route's code to everyone. Code is not secret, but if a page reveals internal structure you would rather not expose, guard it on the server — framework middleware ([[b4-next-middleware]]) or server components that check the session before rendering.

### Expiry and refresh

Sessions expire. The data layer should handle `401` centrally: try one silent refresh if the app uses refresh tokens, retry the original request, and if that fails, clear cached user data and send the user to sign-in with a return URL. Clearing the server cache on sign-out is essential — otherwise the next user on a shared machine may briefly see the previous user's data.

## Feature Flags {#b4-feature-flags}

A **feature flag** (also called a feature toggle) is a runtime switch that turns a piece of functionality on or off — for everyone, for certain users or for a percentage of traffic — without deploying new code. Flags separate **deploying** code (putting it on servers) from **releasing** it (letting users see it).

### Why teams use them

- **Trunk-based development.** Unfinished features merge to the main branch behind a flag that is off, avoiding long-lived branches.
- **Gradual rollout.** Turn the new checkout on for 1% of users, watch error rates, then 10%, then 100%.
- **Kill switches.** If a feature misbehaves in production, turn it off in seconds instead of rolling back a deploy.
- **Experiments.** Show variant A to half the users and B to the other half and compare metrics (A/B testing).
- **Entitlements.** Enable features per plan or per customer.

These are different kinds of flag with different lifetimes. Release flags should live for days or weeks; kill switches and entitlements may be permanent. Mixing them up is how codebases accumulate hundreds of stale flags.

### Deterministic percentage rollout

A percentage rollout must give each user the **same answer every time**, or a user would see the feature appear and disappear between page loads. The standard technique hashes the flag name with a stable user ID into a bucket from 0 to 99:

```js title="flags.js — stable percentage bucketing"
// FNV-1a: a small, fast, non-cryptographic hash. Fine for bucketing.
function fnv1a(str) {
  let h = 0x811c9dc5;
  for (let i = 0; i < str.length; i++) {
    h ^= str.charCodeAt(i);
    h = Math.imul(h, 0x01000193) >>> 0;
  }
  return h;
}

function isEnabled(flag, userId) {
  if (!flag.enabled) return false;
  if (flag.allowList?.includes(userId)) return true;
  const bucket = fnv1a(`${flag.key}:${userId}`) % 100;
  return bucket < flag.rolloutPercent;
}

const newCheckout = { key: 'new-checkout', enabled: true, rolloutPercent: 25, allowList: ['qa-1'] };

const users = Array.from({ length: 10_000 }, (_, i) => `user-${i}`);
const on = users.filter((u) => isEnabled(newCheckout, u)).length;
console.log('enabled for', on, 'of', users.length);
console.log('same answer twice:', isEnabled(newCheckout, 'user-42') === isEnabled(newCheckout, 'user-42'));
console.log('allow-listed:', isEnabled(newCheckout, 'qa-1'));
```

```output
enabled for 2495 of 10000
same answer twice: true
allow-listed: true
```

Including the flag key in the hash means different flags pick different 25% slices, so the same unlucky users are not in every experiment. Raising `rolloutPercent` from 25 to 50 keeps everyone who already had the feature, because their bucket numbers do not change.

### Integrating flags into React

Flags are usually evaluated by a vendor SDK (LaunchDarkly, Statsig, Unleash, GrowthBook and others) or an in-house service, and exposed through a provider. **OpenFeature** is a vendor-neutral CNCF standard API for this, with a React SDK, which lets teams switch providers without rewriting call sites.

```tsx title="Reading a flag in a component"
function CheckoutPage() {
  const newCheckout = useFlag('new-checkout');
  return newCheckout ? <NewCheckout /> : <LegacyCheckout />;
}
```

Three integration details decide whether flags feel solid or glitchy:

- **Avoid the flash.** If flags load asynchronously after the first render, users briefly see the old UI and then the new one. Bootstrap flag values with the initial HTML (evaluated on the server) or wait for them before rendering affected areas.
- **Branch at a high level.** Branching on a flag inside twenty components makes removal painful. Branch once, near the feature's entry point, and keep the two versions in separate components.
- **Combine with code splitting.** `React.lazy(() => import('./NewCheckout'))` behind the flag means users without the feature do not download its code ([[b4-lazy-loading]]).

Flags are not security either: anything evaluated in the browser can be flipped by the user. A flag that unlocks a paid feature must also be checked on the server.

### Flag debt

Every flag doubles the number of code paths through the part of the app it guards; ten independent flags allow 1,024 combinations, most never tested. Treat release flags as temporary: record an owner and an expiry date when creating them, and remove the flag and the losing branch once the rollout finishes.

## Configuration & Environments {#b4-environment-config}

**Environment configuration** is the set of values that differ between the places your app runs — local development, test, staging and production — such as API base URLs, analytics keys and feature defaults. Managing it well means each environment gets the right values, missing values fail loudly, and **secrets never reach the browser**.

### Build-time variables are public

In a client-side React app, configuration is usually injected **at build time**: the bundler replaces references with literal values in the JavaScript it produces. Two rules follow.

First, **everything injected into client code is public**. Anyone can open the bundle and read it. Bundlers protect against accidents by only exposing variables with a prefix: Vite exposes `import.meta.env.VITE_*`, Next.js inlines `process.env.NEXT_PUBLIC_*` into client bundles, and Create React App used `REACT_APP_*`. Database passwords, private API keys and signing secrets must never carry those prefixes; they belong on servers.

Second, **values are fixed when you build**. A Vite bundle built with `VITE_API_URL=https://staging.example.com` points at staging forever. To deploy one artifact to several environments, teams either build once per environment, or load runtime configuration — for example by fetching `/config.json` at startup or having the server inject a `window.__CONFIG__` script into the HTML.

### Validate once, at the edge

Reading `import.meta.env.VITE_API_URL` directly in fifty files spreads the risk of typos and missing values everywhere. A single config module validates everything at startup and exports a typed object:

```js title="config.js — validate configuration at startup"
import { z } from 'zod';

const Schema = z.object({
  VITE_API_URL: z.url(),
  VITE_SENTRY_DSN: z.string().optional(),
  VITE_ENABLE_MOCKS: z.enum(['true', 'false']).default('false').transform((v) => v === 'true'),
});

function loadConfig(env) {
  const result = Schema.safeParse(env);
  if (!result.success) {
    const fields = result.error.issues.map((i) => i.path.join('.')).join(', ');
    throw new Error(`Invalid configuration: ${fields}`);
  }
  const c = result.data;
  return { apiUrl: c.VITE_API_URL, sentryDsn: c.VITE_SENTRY_DSN, enableMocks: c.VITE_ENABLE_MOCKS };
}

// In a Vite app you would pass import.meta.env.
console.log(loadConfig({ VITE_API_URL: 'https://api.example.com' }));
try {
  loadConfig({ VITE_API_URL: 'not a url' });
} catch (e) {
  console.log(e.message);
}
```

```output
{
  apiUrl: 'https://api.example.com',
  sentryDsn: undefined,
  enableMocks: false
}
Invalid configuration: VITE_API_URL
```

(`z.url()` is the Zod 4 form; Zod 3 writes `z.string().url()`.) A missing API URL now fails at startup with a clear message instead of producing requests to `undefined/products`. The rest of the app imports `config.apiUrl` and never touches `import.meta.env`.

### Environments and their differences

| Environment | Purpose | Typical differences |
|---|---|---|
| Development | Local work | Mock APIs (for example [[b4-msw]]), verbose logging, React development build |
| Test / CI | Automated tests | Fixed fake data, no analytics |
| Staging / preview | Production-like checks | Real services with test data, same build mode as production |
| Production | Real users | Minified production build, monitoring and analytics on |

**`NODE_ENV` is not the same as the deployment environment.** `NODE_ENV=production` means "build optimised code" and is what removes React's development warnings; staging should also be built with it. Use a separate variable (for example `VITE_APP_ENV=staging`) to say *where* the app runs.

## Design-System Integration {#b4-design-system-integration}

A **design system** is a shared set of design decisions and the code that implements them: **design tokens** (named values for colour, spacing, typography, radii, motion), **components** (buttons, inputs, dialogs) and **guidelines** for using them. **Design-system integration** is how an app consumes that system so that every feature looks and behaves consistently and accessible behaviour is built once.

### Tokens: the foundation

A token gives a design decision a name. Instead of `#2563eb` in forty files, the code uses `--color-action-primary`. Tokens are usually layered:

- **Primitive tokens** name raw values: `--blue-600: #2563eb`.
- **Semantic tokens** name purposes: `--color-action-primary: var(--blue-600)`.
- **Component tokens** (optional) name specific uses: `--button-bg: var(--color-action-primary)`.

Components use semantic tokens. Dark mode or a rebrand then changes semantic tokens in one place:

```css title="tokens.css"
:root {
  --blue-600: #2563eb;
  --gray-900: #111827;
  --color-action-primary: var(--blue-600);
  --color-text: var(--gray-900);
  --space-2: 0.5rem;
  --space-4: 1rem;
}
[data-theme='dark'] {
  --color-text: #f9fafb;
}
```

CSS custom properties are a good default delivery mechanism because they cascade, can change at runtime without re-rendering React and work with any styling approach. Tokens are often authored once (for example in the W3C Design Tokens Community Group JSON format) and generated into CSS, TypeScript and native-platform formats with tools such as Style Dictionary.

### Components: built once, used everywhere

Design-system components encode decisions that would otherwise be repeated and drift: focus rings, disabled states, keyboard behaviour, ARIA attributes. Teams typically build on **headless** primitives — Radix UI, React Aria, Headless UI — which provide accessible behaviour without styling ([[b4-headless-components]]), and add their own tokens on top. Building an accessible combobox or dialog from scratch is substantial work ([[b4-accessible-modals]]); doing it once in the design system means every feature gets it right.

```tsx title="A design-system Button with a constrained API"
type ButtonProps = React.ComponentPropsWithoutRef<'button'> & {
  variant?: 'primary' | 'secondary' | 'danger';
  size?: 'sm' | 'md';
};

export function Button({ variant = 'primary', size = 'md', className, ...rest }: ButtonProps) {
  return <button className={cx('ds-button', `ds-button--${variant}`, `ds-button--${size}`, className)} {...rest} />;
}
```

The `variant` union is the point: a feature cannot invent a purple button, because the API only offers designed choices. Passing through the native `button` props keeps it flexible (`type`, `disabled`, `onClick`, `aria-*`), and accepting a `ref` (a normal prop in React 19, [[b4-ref-as-prop]]) lets callers focus it.

### Integration decisions

- **Package or folder?** A design system shared by several apps is usually a versioned package (an internal npm package or a monorepo workspace). One used by a single app can live in `shared/ui`. A versioned package lets apps upgrade on their own schedule but means a fix needs a release.
- **Wrap third-party libraries.** If the app uses MUI or Chakra, wrapping their components in your own `Button`, `Dialog` and so on keeps the rest of the code independent of the vendor.
- **Escape hatches.** Allow `className` or a `style` prop, but track usage; heavy overriding means the system is missing a variant.
- **Documentation and testing.** Storybook (or a similar tool) documents every component and state; visual regression tests catch unintended changes; accessibility checks run on every story.
- **Governance.** Someone owns the system, reviews additions and publishes a changelog. Without ownership, every team forks components and consistency erodes.

## How it works internally

These systems are mostly provided through **context and module singletons**. The HTTP client is a module that every feature imports; the query cache, auth session, flag client and theme are created once at the app root and passed down through providers:

```tsx title="app/Providers.tsx"
export function Providers({ children }: { children: React.ReactNode }) {
  return (
    <QueryClientProvider client={queryClient}>
      <AuthProvider>
        <FlagProvider>
          <ThemeProvider>{children}</ThemeProvider>
        </FlagProvider>
      </AuthProvider>
    </QueryClientProvider>
  );
}
```

Order matters because each provider can only use providers above it: `AuthProvider` uses the query client, and `FlagProvider` may need the user to evaluate per-user flags. Each provider's value should be stable — memoized, or held in a ref or store — because a new object every render re-renders every consumer ([[b4-memo-context-values]]). Libraries such as TanStack Query avoid that by putting a stable client object in context and letting components subscribe to the specific keys they read.

## In real systems

- A typical production React app has a `shared/lib/http.ts`, a query client, an `AuthProvider`, a flag SDK, a validated `config.ts` and a design-system package — set up in the first weeks and then used by every feature.
- **Kill switches have saved many incidents**: a misbehaving feature is turned off in the flag dashboard while engineers investigate, with no deploy.
- **BFFs** are common in larger companies: the browser talks only to a server owned by the frontend team, which holds tokens, aggregates backend calls and shapes responses for the UI.
- Mature design systems ship with lint rules (for example forbidding raw hex colours) so token usage is enforced, not hoped for.

## Trade-offs and alternatives

| System | Main benefit | Main cost |
|---|---|---|
| Central data layer | One place for auth, errors, caching | Learning curve; abstraction can hide HTTP details |
| Layered error handling | Right message for each failure | Requires classifying errors up front |
| Planned loading states | No flicker or layout shift | Designing skeletons and boundary placement |
| Client auth integration | Smooth UX for permissions | Must still be enforced on the server |
| Feature flags | Safe rollout, kill switches | Flag debt, untested combinations |
| Validated config | Fails loudly, typed | Extra startup step; build-time values are public |
| Design system | Consistency, accessibility built once | Ownership and release overhead |

For small apps, lighter versions are fine: `fetch` wrapped in one function, a root error boundary plus inline errors, environment variables read in one file. The architecture should grow with the app; what matters is that each concern has *one* home from the start.

## Common mistakes

**Not checking `response.ok`.** `fetch` only rejects on network failure; a 404 or 500 resolves normally. Check `ok` in the shared client so no caller can forget.

**Turning expected errors into crashes.** A missing product should render a "not found" state, not throw to an error boundary showing "something went wrong".

**Expecting error boundaries to catch event-handler errors.** They only catch errors during rendering. Catch in the handler and set state, or forward with `showBoundary`.

**Spinner on every refetch.** Show skeletons only when there is no data; keep stale data visible during background refetches.

**Treating hidden buttons as security.** The server must enforce every permission. The UI only reflects it.

**Redirecting while the session is loading.** Distinguish `loading` from `anonymous`, or signed-in users bounce to the login page on refresh.

**Putting secrets in `VITE_` or `NEXT_PUBLIC_` variables.** Those are inlined into public JavaScript.

**Never removing release flags.** Give each flag an owner and an expiry, and delete it after rollout.

## Interview perspective

**"How would you structure data fetching in a large React app?"** Describe the layers: one HTTP client (auth, base URL, `ok` checks, error normalisation), typed per-feature API functions with runtime validation, a server cache for deduplication and invalidation, and feature hooks that components call. Mention cancellation and waterfalls.

**"What do error boundaries not catch, and how do you handle those errors?"** Event handlers, async code, SSR and errors in the boundary itself. Handle them in place with `try/catch` and state, or forward them to a boundary deliberately. Report everything to monitoring.

**"How do you protect routes in a React SPA?"** A guard component that waits for the session and redirects if anonymous — and immediately add that real protection is on the server, since client code can be bypassed.

**"How would you roll out a risky feature?"** Behind a flag, deterministic percentage rollout keyed by user ID, monitoring error rates and metrics per cohort, a kill switch, and a plan to delete the flag afterwards.

**Follow-up: "Where do you store the auth token?"** Prefer HttpOnly, `Secure`, `SameSite` cookies or a BFF; avoid long-lived tokens in `localStorage` because XSS can read them; if tokens must live in JavaScript, keep them in memory and short-lived.

```quiz
Q: A product page fetches `/api/products/99`, which returns a 404. Using `fetch` directly, what happens if the code only has a `.catch()`?
- [ ] The `.catch()` runs with a 404 error
- [x] The promise resolves; the code receives a response with `ok === false` and `.catch()` never runs
- [ ] The browser throws a `TypeError`
> `fetch` rejects only when the request cannot complete at all (for example a network failure, which produces a `TypeError`). Any HTTP response, including 404 and 500, resolves the promise. That is why a shared client must check `res.ok` and throw a typed error.
```

```quiz
Q: A team rolls out a feature to 20% of users using `Math.random() < 0.2` on every page load. What goes wrong?
- [ ] Nothing; about 20% of page views see the feature
- [x] Each user sees the feature appear and disappear between page loads
- [ ] All users see the feature after five page loads
> Random evaluation per load is not tied to the user, so the same person gets a different answer each time. Hashing a stable user ID with the flag key gives each user a fixed bucket, so their experience is consistent and raising the percentage only adds users.
```

```quiz
Q: Which value is safe to put in a `VITE_`-prefixed environment variable?
- [ ] A database password used by the API
- [ ] A private key for signing payment requests
- [x] The public base URL of the API
> Vite inlines `VITE_` variables into the client bundle, which anyone can download and read. Only values that are already public — such as an API URL or a public analytics key — belong there. Secrets must stay on servers.
```

## Practice

1. Write a `createClient` like the one above and add a timeout: if the response does not arrive within a configured number of milliseconds, abort the request and throw an error your `toUiError` maps to `network`.
2. Take a page with several independent widgets. Draw where you would put error and Suspense boundaries, and justify which content should appear together.
3. Implement `useCan(permission)` and a `<Can>` component on top of a session context. Write the server-side check you would pair it with.
4. Extend the flag bucketing code with a `variants` option (`{ control: 50, a: 25, b: 25 }`) that returns which variant a user sees.
5. Write a config module that validates five environment variables and refuses to start if any secret-looking name (containing `SECRET` or `PASSWORD`) has a public prefix.

## Quick revision {#quick-revision}

- **Data layer**: HTTP client (base URL, auth header, `res.ok` check, typed errors, `signal`) → typed feature API with runtime validation → server cache (dedupe, stale time, invalidation) → feature hooks. No component calls `fetch`.
- **Errors**: expected errors are rendered as data; unexpected ones reach error boundaries at root, route and widget level. Boundaries miss event handlers, async code and SSR. Normalise errors to a few UI kinds; report via monitoring (React 19 root callbacks `onCaughtError`, `onUncaughtError`, `onRecoverableError`).
- **Loading**: status as a union; first load vs background refetch; group content in Suspense boundaries; skeletons sized like content (CLS); transitions keep old UI; optimistic UI for safe writes; fix waterfalls in data design.
- **Auth**: server enforces, UI reflects. Prefer HttpOnly cookies or a BFF; `loading` ≠ `anonymous`; check permissions not roles; handle 401 centrally; clear cache on sign-out.
- **Flags**: separate deploy from release; deterministic hashing of flag key + user ID; bootstrap to avoid flashes; branch high; remove release flags.
- **Config**: client env vars are public and fixed at build time; prefixes (`VITE_`, `NEXT_PUBLIC_`); validate once; `NODE_ENV` ≠ deployment environment.
- **Design system**: primitive → semantic → component tokens; headless accessible primitives plus tokens; constrained component APIs; package vs folder; governance.

## Key takeaways {#key-takeaways}

- Production React apps rely on shared systems around components; each concern needs exactly one home.
- Centralise HTTP, error shape and caching in a data layer so features only call hooks.
- Plan errors and loading states by kind and by placement, not component by component.
- The browser is never a security boundary: auth checks, flags and config in the client are for experience, not protection.
- Flags and design systems pay off only with ownership: remove stale flags, govern shared components.
