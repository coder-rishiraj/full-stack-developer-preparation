---
summary: Every screen that waits on the network passes through states — nothing yet, loading, loaded, empty, failed, refreshing — and good UI designs each one deliberately. You will learn to model these states explicitly, design loading and error UI that users trust, understand how streaming sends a page in pieces, and build a mental model of how React renders while data is still arriving.
difficulty: intermediate
minutes: 50
objectives:
  - Model an async request as an explicit set of states with a discriminated union and explain why separate booleans fail
  - Choose between spinners, skeletons, stale content with a pending indicator, and no indicator for a given wait
  - Design error states that distinguish failure kinds, offer recovery, and keep working parts of the page usable
  - Explain how streaming server rendering sends a shell first and fills in Suspense boundaries later
  - Reason about async rendering in React as snapshots, interruptible transitions and boundaries rather than in-place mutation
---

## Introduction

A search page sends a request and waits half a second. During that half second the interface has to show *something*, and what it shows determines whether the app feels fast and trustworthy or broken. When the response arrives it might contain results, contain zero results, be an error, or be the answer to an *older* query that the user already replaced. A finished app handles all of those cases on purpose.

An **async UI state** is what the interface shows while it depends on work that has not finished — and after that work ends in success, emptiness or failure. Naming these states explicitly is the first step: an unhandled state is where most real user-visible bugs live (the infinite spinner, the blank panel after a 500, the flash of "No results" before results arrive).

This lesson covers four concepts. **Loading states** are what users see while waiting. **Error states** are what they see when the wait fails. **Streaming** is how a server sends a page progressively so that loading states can appear in the first bytes. The **async rendering mental model** ties it together: how React thinks about a UI whose data arrives over time.

The previous lesson, [[b4-suspense]], taught the main React mechanism for loading regions. This one is broader: it applies whether you use Suspense, a query library, or a hand-written `useEffect`.

## Before you start

- **Promises and async/await** — every async state starts with a pending promise. See [[b1-promises]] and [[b1-async-await]].
- **Fetch and its failure modes** — network errors versus HTTP error statuses. See [[b3-fetch-error-handling]].
- **Suspense** — boundaries and fallbacks. See [[b4-suspense]].
- **Error boundaries** — catching render-time errors. See [[b4-error-boundaries]].
- **Fetching in effects** — the manual pattern. See [[b4-fetching-in-effects]].

## The intuition

Think of an airport departure board. A flight is never just "here" or "not here": it is scheduled, boarding, delayed, departed, or cancelled, and each state has its own wording and its own next action for the passenger. Nobody would accept a board that showed a blank row while the airline decides.

A UI request is similar: **idle → loading → success | empty | error**, with **refreshing** (loading again while old data is still valid) as a common extra state. Drawing these states before writing code is the most useful habit in this whole topic.

```mermaid title="States of one request"
stateDiagram-v2
  [*] --> Idle
  Idle --> Loading: request
  Loading --> Success: data
  Loading --> Empty: no items
  Loading --> Error: failure
  Success --> Refreshing: refetch
  Refreshing --> Success: data
  Refreshing --> Error: failure
  Error --> Loading: retry
```

## Modelling states explicitly

The common first attempt uses separate booleans:

```tsx
const [isLoading, setIsLoading] = useState(false);
const [error, setError] = useState<Error | null>(null);
const [data, setData] = useState<User[] | null>(null);
```

Three independent values give eight combinations, and most of them are nonsense: loading *and* errored *and* holding data. Forget one `setIsLoading(false)` in a catch block and the spinner never stops. The fix is to make **impossible states unrepresentable** with a **discriminated union** — a TypeScript type where a `status` field decides which other fields exist.

```ts title="request-state.ts"
type RequestState<T> =
  | { status: 'idle' }
  | { status: 'loading'; previous?: T }
  | { status: 'success'; data: T }
  | { status: 'error'; error: Error; previous?: T };

function describe(state: RequestState<string[]>): string {
  switch (state.status) {
    case 'idle':
      return 'Nothing requested yet';
    case 'loading':
      return state.previous ? `Refreshing (${state.previous.length} shown)` : 'Loading...';
    case 'success':
      return state.data.length === 0 ? 'No results' : state.data.join(', ');
    case 'error':
      return `Failed: ${state.error.message}`;
  }
}

console.log(describe({ status: 'idle' }));
console.log(describe({ status: 'loading' }));
console.log(describe({ status: 'success', data: [] }));
console.log(describe({ status: 'success', data: ['Ada', 'Linus'] }));
console.log(describe({ status: 'loading', previous: ['Ada', 'Linus'] }));
console.log(describe({ status: 'error', error: new Error('HTTP 503') }));
```

```output
Nothing requested yet
Loading...
No results
Ada, Linus
Refreshing (2 shown)
Failed: HTTP 503
```

The type checker now enforces that `data` only exists in `success`, and because the `switch` covers every `status`, adding a fifth state makes `tsc --strict` report the function as possibly returning `undefined` until you handle it. The `previous` field captures the refreshing case without a separate flag. Query libraries expose the same idea (`status: 'pending' | 'error' | 'success'` plus `isFetching` in TanStack Query); see [[b4-data-loading-error-states]].

## Loading States {#b4-loading-states}

A **loading state** is what the UI shows between starting async work and having its result. The goal is not to "show a spinner" but to answer the user's implicit questions: *did my action register? how long will this take? what will appear here?*

### Kinds of loading UI

| Pattern | Use it when | Example |
|---|---|---|
| Nothing | The wait is usually under ~100 ms, or the content is minor | Avatar badge, prefetch on hover |
| Inline spinner or disabled button | A user action is in flight | "Saving..." on a submit button |
| Skeleton | Content-shaped regions on first load | Feed cards, table rows |
| Stale content with pending indicator | Refreshing or navigating when old data is still meaningful | Search results dimmed while new query runs |
| Progress bar with real progress | Long, measurable work | File upload percentage |

**Skeletons** reserve the content's space with grey shapes in its layout, so nothing jumps when data arrives (avoiding Cumulative Layout Shift (CLS)) and the user can already see the page's structure. A **spinner** says only "something is happening", which fits actions better than regions.

### Initial load versus refetch

The two most important loading states are different and need different UI. On **initial load** there is nothing to show, so a skeleton is right. On **refetch** — the user changed a filter, the data is being refreshed — the old data is still on screen, and replacing it with a skeleton throws away useful content and makes the page flicker. Better: keep the old content, dim it or show a small indicator, and swap when the new data arrives.

React gives you this directly. Wrapping the state update in a transition keeps the previous UI on screen while the new one renders, and `isPending` tells you to show the indicator:

```tsx title="Search.tsx"
function Search() {
  const [query, setQuery] = useState('');
  const [submitted, setSubmitted] = useState('');
  const [isPending, startTransition] = useTransition();

  return (
    <>
      <input value={query} onChange={(e) => setQuery(e.target.value)} />
      <button onClick={() => startTransition(() => setSubmitted(query))}>Search</button>
      <div style={{ opacity: isPending ? 0.5 : 1 }}>
        <Suspense fallback={<ResultsSkeleton />}>
          <Results query={submitted} />
        </Suspense>
      </div>
    </>
  );
}
```

The first search shows the skeleton (the boundary has no content yet); every later search keeps old results at half opacity until the new ones are ready. For typed input that should update without a button, `useDeferredValue` gives the same "stale while new renders" effect (see [[b4-transition-vs-deferred]]).

### Avoiding flashes

A spinner that appears for 80 ms and disappears is worse than none: it reads as a glitch. Two techniques help. **Delay showing the indicator** — render it with a CSS animation delay so it only becomes visible after ~200–300 ms. **Hold it briefly once shown** — some designs keep a spinner for a minimum of ~500 ms so it does not blink. React's own Suspense reveal throttling (React 19) groups nearby reveals for the same reason.

### Optimistic loading

For actions whose outcome is predictable (liking a post, renaming an item), the best loading state is none: update the UI immediately and reconcile with the server's answer, rolling back on failure. This is **optimistic UI**; React 19's `useOptimistic` supports it. See [[b4-optimistic-ui]].

## Error States {#b4-error-states}

An **error state** is what the UI shows when async work fails. A good one tells the user what went wrong in their terms, what they can do about it, and leaves everything that still works usable.

### Classify the failure first

"Error" covers very different situations, and treating them the same produces bad UI:

| Failure | Typical cause | Right response |
|---|---|---|
| Network error | Offline, DNS, CORS; `fetch` rejects | "You appear to be offline" plus retry; retry automatically when back online |
| Server error (5xx) | Bug or outage | Apologise, offer retry, report to monitoring |
| Not found (404) | Deleted or wrong id | A not-found page, not a generic error; no retry |
| Forbidden or unauthenticated (401/403) | Session expired, no permission | Redirect to sign-in or explain access |
| Validation error (400/422) | User input rejected | Show field-level messages next to inputs |
| Empty result | Request succeeded with zero items | An **empty state**, not an error: "No orders yet" with a next step |

Remember that `fetch` only rejects on network failure; a 500 response *resolves* with `response.ok === false`. Code that only has a `catch` treats a server error as success. Check `ok` and convert to an error yourself ([[b3-fetch-ok-status]]).

### Where the error UI goes

**Inline errors** sit where the content would have been: the comments panel says "Couldn't load comments. Retry" while the article stays readable. **Boundary-level errors** use an [[b4-error-boundaries|error boundary]] around a region to catch errors thrown during render, including rejected promises read with `use()` and failed lazy chunks. **Page-level errors** are for failures that make the page meaningless (the product itself is 404). **Toasts** suit failed background actions ("Couldn't save — retrying") but are a poor fit for content that failed to load, because they disappear while the hole in the page remains.

The design rule is **contain the failure to the smallest region that depends on it**, mirroring Suspense boundary placement. A typical data region wraps both:

```tsx
<ErrorBoundary FallbackComponent={CommentsError} resetKeys={[postId]}>
  <Suspense fallback={<CommentsSkeleton />}>
    <Comments postId={postId} />
  </Suspense>
</ErrorBoundary>
```

### Recovery

Every error state needs a way out. **Retry** must actually retry: with Suspense, that means clearing the cached failed promise (query libraries do this via `reset` functions) and resetting the error boundary; re-rendering with the same rejected promise shows the same error. **Automatic retry** with exponential backoff suits transient network and 5xx errors, but never for 4xx — retrying a 404 cannot succeed. **Preserve user input**: a failed form submission must not clear the form.

Finally, errors in event handlers and timers do not reach error boundaries at all; those need `try/catch` and state. See [[b4-async-error-handling]].

### Race conditions are an error state too

If the user searches "a" then "ab" and the "a" response arrives last, the UI shows results for a query that is no longer on screen. This simulated version shows the bug and the fix:

```js title="race.mjs"
const wait = (ms, v) => new Promise((r) => setTimeout(() => r(v), ms));
// "a" is slow, "ab" is fast: the older answer arrives last.
const search = (q) => wait(q === 'a' ? 200 : 50, `results for "${q}"`);

let shown = '';
function naive(q) { search(q).then((r) => { shown = r; }); }

let latest = 0;
function guarded(q) {
  const id = ++latest;
  search(q).then((r) => { if (id === latest) shown = r; });
}

naive('a'); naive('ab');
await wait(300); console.log('naive:  ', shown);
guarded('a'); guarded('ab');
await wait(300); console.log('guarded:', shown);
```

```output
naive:   results for "a"
guarded: results for "ab"
```

The guarded version ignores responses that are not from the latest request. In effects, the same idea is an `ignore` flag in the cleanup or an `AbortController`; see [[b4-effect-race-conditions]] and [[b4-request-race-conditions]]. Query libraries and Suspense with keyed caches avoid it by design, because the rendered component always reads the entry for the *current* key.

## Streaming Concepts {#b4-streaming-concepts}

**Streaming** means sending a response in pieces as each piece becomes ready, instead of waiting for the whole thing. For a web page, it means the server sends the HTML for the parts it has immediately, with loading states in place of slow parts, and sends the slow parts later over the same HTTP response.

### The problem it solves

Classic **server-side rendering (SSR)** has an all-or-nothing shape: the server must fetch *all* data, render *all* HTML, then send it; the browser must download *all* JavaScript before hydrating any of it. One slow query (recommendations taking 2 seconds) delays the first byte of the whole page by 2 seconds. Streaming breaks the page into independent pieces along Suspense boundaries, so the slow piece only delays itself.

### How React streams

React's streaming renderers (`renderToPipeableStream` for Node streams, `renderToReadableStream` for web streams; React 18+) render the tree and, at every Suspense boundary whose content is not ready, emit the **fallback** HTML with a marker. The HTML outside all pending boundaries is the **shell**. When a boundary's data resolves, React sends that boundary's HTML in a hidden element plus a tiny inline script that moves it into place, replacing the fallback — before any React JavaScript has loaded.

This program uses React 19.2's server renderer in Node 22 to show the two chunks (inline scripts are abbreviated for readability; times are approximate and depend on the machine):

```js title="stream.mjs"
import { createElement as h, Suspense, use } from 'react';
import { renderToReadableStream } from 'react-dom/server';

const comments = new Promise((r) => setTimeout(() => r(['Nice post', 'Thanks']), 100));
function Comments() {
  return h('ul', null, use(comments).map((c) => h('li', { key: c }, c)));
}
function Page() {
  return h('main', null, h('h1', null, 'My post'),
    h(Suspense, { fallback: h('p', null, 'Loading comments...') }, h(Comments)));
}

const start = Date.now();
const stream = await renderToReadableStream(h(Page));
const decoder = new TextDecoder();
let n = 0;
for await (const chunk of stream) {
  const html = decoder.decode(chunk).replace(/<script>[\s\S]*?<\/script>/g, '<script>…</script>');
  console.log(`chunk ${++n} at ~${Math.round((Date.now() - start) / 100) * 100} ms`);
  console.log(html);
}
```

```output
chunk 1 at ~0 ms
<main><h1>My post</h1><!--$?--><template id="B:0"></template><p>Loading comments...</p><!--/$--></main><script>…</script>
chunk 2 at ~100 ms
<div hidden id="S:0"><ul><li>Nice post</li><li>Thanks</li></ul></div><script>…</script>
```

Chunk 1 is the shell: the heading is real HTML, and the comments boundary (`<!--$?-->` marks a pending boundary, `B:0` its placeholder) shows the fallback. Chunk 2 arrives 100 ms later with the comments in a hidden `S:0` element; the inline script swaps it into `B:0`. The user could read the heading 100 ms before the comments existed.

### Shell, onShellReady and onAllReady

The streaming APIs let you choose *when* to start sending. With `renderToPipeableStream`, `onShellReady` fires when the shell is ready — start piping for browsers. `onAllReady` fires when everything is ready — useful for crawlers and static generation, which want complete HTML. An error in the shell (outside any boundary) means there is nothing sensible to stream, so `onShellError` lets you send a fallback error page. An error inside a boundary makes React send that boundary's fallback and retry it on the client.

### Streaming and hydration

**Hydration** attaches React's event handlers to server HTML. With streaming, React 18+ also hydrates **selectively**: each Suspense boundary hydrates independently, and if the user clicks inside a not-yet-hydrated boundary, React hydrates that one first. See [[b4-selective-hydration]] and [[b4-hydration]].

### Streaming data, not only HTML

React Server Components extend the idea: the server streams a serialised component tree, and a Server Component can pass an unresolved promise to a Client Component, which reads it with `use()` inside a Suspense boundary. The data arrives on the same stream when ready. Frameworks such as Next.js App Router stream by default, with `loading.tsx` as a route segment's boundary. See [[b4-streaming-ssr]] and [[b4-rsc-suspense-streaming]].

Streaming has costs: once the response has started, the HTTP status code and headers are already sent, so a 404 discovered inside a boundary cannot change the status to 404. Data that determines the status (does this product exist?) belongs in the shell. Some proxies and CDNs buffer responses and defeat streaming unless configured not to.

## Async Rendering Mental Model {#b4-async-rendering-model}

The **async rendering mental model** is the way to think about a React UI whose inputs arrive over time. In one sentence: **each render is a snapshot of the UI for the data available now; React may prepare a future snapshot in the background, and boundaries decide what the user sees while a snapshot is incomplete.**

### Renders are snapshots

A component is a function from current props and state to UI ([[b4-render-phase]]). It does not "wait" inside itself; it never pauses halfway and continues. When data is not ready, one of two things happens: the component renders a loading branch from its state (`status === 'loading'`), or it suspends and React shows a boundary's fallback, *re-running the component from the top* later. Either way, every render is complete and consistent with the data it saw. This is why mutations during render and promises created during render cause bugs: render may run several times, or be thrown away.

### Urgent and non-urgent updates

Since React 18, rendering is **concurrent**: React can work on a render, pause it to handle something more urgent, and discard it ([[b4-concurrent-rendering]]). Updates fall into two classes:

- **Urgent** — typing, clicking, pressing. The user expects immediate feedback, so React renders these right away. If an urgent update suspends a visible boundary, React shows the fallback.
- **Transitions** — navigation, filtering, tab switches, marked with `startTransition` or `useDeferredValue`. React prepares the new UI in the background, keeps the current UI interactive, and commits only when the new UI is ready (or shows fallbacks only for newly appearing boundaries).

So the mental question for any async interaction is: *should the old screen stay while the new one loads?* If yes, it is a transition. React 19 extends this to **Actions**: async functions passed to `startTransition`, `<form action>` or `useActionState`, whose pending and error states React tracks for you ([[b4-actions]]).

### Three places async state can live

| Where | How loading shows | Example |
|---|---|---|
| Component state | Explicit `status` branch | `useEffect` fetch with `RequestState` |
| A cache outside React | Library flags or Suspense | TanStack Query, Relay |
| The render tree | Suspense boundaries, streaming | `use()`, Server Components, `lazy` |

Moving rightwards, components contain less loading code and the tree structure contains more. Most production apps mix them: a query library with Suspense for page data, transitions for navigation, local `status` state for one-off mutations.

### The timeline of a navigation

```mermaid title="A transition that loads new data"
sequenceDiagram
  participant U as User
  participant R as React
  participant S as Server
  U->>R: click "Page 2" (startTransition)
  R->>S: request page 2 (via cache or loader)
  R-->>U: keep page 1 visible, isPending true
  S-->>R: page 2 data
  R->>R: render page 2 in background
  R-->>U: commit page 2, isPending false
```

Contrast with an urgent update for the same click: page 1 would be replaced by a skeleton immediately. Neither is wrong; the choice depends on whether page 1 is still useful to look at.

## In real systems

- **Design systems** ship a skeleton per major component, an `EmptyState` component and a standard `ErrorState` with retry, so every team handles the states the same way.
- **Query libraries** encode the state machine (pending, error, success, fetching in background), handle retries with backoff, and keep previous data while refetching.
- **Frameworks** map async states to files: Next.js `loading.tsx` (Suspense), `error.tsx` (error boundary), `not-found.tsx` (404) per route segment, streaming by default.
- **Monitoring** tracks how often users see error states and how long they see loading states, because both are user-visible quality metrics.

## Trade-offs and alternatives

Explicit `status` state is simple and works anywhere, but every component repeats it and coordination across components is manual. Suspense and streaming coordinate regions and let the server send loading states in the first bytes, but require a framework or library and careful boundary placement. Showing stale data during refreshes feels fast but can mislead if the old data is for a different entity — use a `key` to force a fresh loading state there. Optimistic updates remove waiting entirely but need rollback logic and are only safe when the server usually agrees.

## Common mistakes

- **Boolean soup** (`isLoading`, `error`, `data` as separate state) — leads to impossible combinations and stuck spinners. Use a discriminated union or a library.
- **Showing "No results" while loading** — an empty array as initial state is indistinguishable from an empty response. Start in `idle`/`loading`, not `success` with `[]`.
- **Treating `fetch` resolution as success** — check `response.ok`.
- **Skeleton on every refetch** — throws away useful content; keep previous data with a pending indicator.
- **One error message for every failure** — 404, offline and 500 need different text and actions.
- **Retry that cannot work** — retrying with the same cached rejected promise, or retrying 4xx responses.
- **Ignoring out-of-order responses** — guard with request ids, abort signals or keyed caches.
- **Deciding the HTTP status inside a streamed boundary** — headers have already been sent.

## Interview perspective

**"How do you handle loading and error states?"** Strong answers start with the state model (idle, loading, success, empty, error, refreshing), mention a discriminated union or a query library, distinguish first load from refetch, and describe error containment with error boundaries and retry. Weak answers describe one spinner and one `catch`.

**"What is streaming SSR and why does it help?"** The server sends the shell with Suspense fallbacks immediately and streams each boundary's HTML when its data resolves, so the slowest query no longer delays the first byte; combined with selective hydration, interactivity also arrives per boundary. Follow-up: what cannot be done after streaming starts (status codes, headers).

**"How does React render while data is loading?"** Renders are snapshots; components suspend or branch on state; urgent updates show fallbacks; transitions keep the old UI and expose `isPending`.

## Practice

1. Draw the state diagram for a "Save profile" button, including validation errors and a network failure, then implement it with a discriminated union.
2. Build a search page that shows a skeleton on first load, dims old results on later searches with `useTransition`, and shows a distinct empty state.
3. Extend `race.mjs` to use an `AbortController` so the stale request is cancelled rather than ignored.
4. Modify `stream.mjs` to add a second boundary that resolves at 50 ms and predict the chunk order before running it.

```quiz
Q: A list component initialises its data as `[]` and fetches in an effect. Users briefly see "You have no orders" before their orders appear. What is the root cause?
- [ ] The effect runs too late and should be `useLayoutEffect`
- [x] The initial state cannot be distinguished from a successful empty response
- [ ] React renders twice in Strict Mode
> `[]` means "loaded, zero items", so the first render shows the empty state. Start in an explicit loading (or idle) status. `useLayoutEffect` still runs after the first render, and Strict Mode double rendering does not create the empty message.
```

```quiz
Q: In streaming SSR, what does the first chunk sent to the browser contain?
- [ ] Only a script that fetches the page with JavaScript
- [ ] The complete HTML once every boundary has resolved
- [x] The shell's HTML with fallbacks for boundaries that are still pending
> React sends everything outside pending Suspense boundaries plus their fallbacks, then streams each boundary's content later with a small script that swaps it in. Waiting for everything is what `onAllReady` is for, for crawlers and static output.
```

```quiz
Q: Which failure should NOT get an automatic retry with backoff?
- [ ] The request rejected because the device was briefly offline
- [ ] The server answered 503 Service Unavailable
- [x] The server answered 404 Not Found
> A 404 is a definite answer: the resource does not exist, so retrying cannot succeed and only wastes requests. Network errors and 503 are often transient, which is exactly what backoff retries are for.
```

## Quick revision {#quick-revision}

- States: idle, loading, success, empty, error, refreshing. Draw them before coding.
- Model with a discriminated union (`status` field), not independent booleans.
- Loading UI: nothing (fast/minor), button spinner (actions), skeleton (first load of regions), stale + indicator (refetch), progress bar (measurable).
- First load ≠ refetch: keep old content during refetch (`useTransition` / `useDeferredValue`, `isPending`).
- Avoid flashes: delayed indicators; React 19 throttles Suspense reveals.
- Errors: classify (network, 5xx, 404, 401/403, validation, empty is not an error). `fetch` rejects only on network failure; check `ok`.
- Contain errors to the smallest region; error boundary outside Suspense; retry must clear cached failures; never auto-retry 4xx.
- Guard against out-of-order responses (request id, abort, keyed cache).
- Streaming: shell + fallbacks first, boundary HTML later with inline swap script; `onShellReady` vs `onAllReady`; status/headers fixed once streaming starts.
- Mental model: renders are snapshots; urgent updates show fallbacks; transitions keep old UI; Actions track async pending/error.

## Key takeaways {#key-takeaways}

- Every async interaction has several states, and bugs live in the ones nobody designed; make them explicit in types.
- Loading UI should match the situation: skeletons for first loads, stale content with a pending indicator for refreshes, nothing for very fast or minor work.
- Error UI should distinguish failure kinds, stay contained to the failing region, and always offer a recovery path that really works.
- Streaming lets the server send loading states in the first bytes and fill boundaries as data resolves, so one slow query no longer delays the page.
- In React, think in snapshots: components never wait in the middle of a render; boundaries and transitions decide what the user sees while data is on its way.
