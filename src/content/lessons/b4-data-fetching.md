---
summary: React has no built-in "load this data" primitive, so every app chooses a pattern for fetching remote data. You will learn the classic effect-based pattern, the bugs it invites (races, missing cancellation, tangled loading flags), how to fix each one, and why most production apps move to a dedicated server-state layer.
difficulty: intermediate
minutes: 50
objectives:
  - Implement data fetching in a `useEffect` with correct dependencies, cleanup and state handling
  - Explain why effect-based fetching produces races, waterfalls and duplicate requests
  - Model loading, error and success as explicit states and render each one deliberately
  - Cancel in-flight requests with `AbortController` and tell an abort apart from a real error
  - Debug and prevent out-of-order responses with an ignore flag or request id
---

## Introduction

Almost every real React screen shows data that lives somewhere else: a user profile in a database, search results from an API, a list of orders behind authentication. The component cannot compute this data; it has to ask a server and wait. That wait is the source of most of the complexity in frontend data handling. While the request is in flight, the screen must show *something*. The request may fail. The user may navigate away, or change the input, before the answer arrives. Two requests may come back in the wrong order.

React itself deliberately says little about this. A component is a function from props and state to UI, and rendering must be pure (see [[b4-render-side-effects]]), so a network request cannot happen *during* render. React gives you places where side effects are allowed — event handlers and effects — and, since React 19, the `use` hook for reading promises inside [[b4-suspense|Suspense]]. How you combine them is a **data-fetching pattern**.

This lesson teaches the pattern most developers meet first, fetching inside `useEffect`, and takes it seriously: how to write it correctly, every way it goes wrong, and how each problem is fixed. By the end you will see why the fixes add up to a small cache library, which is exactly what [[b4-server-cache]] and [[b4-query-libraries]] cover next.

## Before you start

- **`useEffect`** — when effects run, what the dependency array does and when cleanup runs. See [[b4-useeffect]] and [[b4-effect-cleanup]].
- **Promises and `async`/`await`** — a fetch returns a promise that settles later. See [[b1-promises]] and [[b1-async-await]].
- **The Fetch API** — `fetch`, `response.ok`, `response.json()`. See [[b3-fetch]] and [[b3-fetch-ok-status]].
- **`AbortController`** — useful but taught again here. See [[b3-abort-controller]].

## The intuition

Imagine asking a colleague a question by email, then changing your mind and asking a different question a minute later. If the answer to the first question arrives *after* the answer to the second, and you act on whichever email arrived last, you act on the wrong answer. The fix is either to tell your colleague "ignore my first email" (cancellation) or to check which question each reply answers before acting on it (ignoring stale replies).

Fetching in a component is the same situation, except the "questions" are triggered by renders. Every time the inputs to a request change, the component asks again. Your code has to keep track of which question is current, what to show while waiting, and what to do when an answer is no longer wanted.

## Fetching in Effects {#b4-fetching-in-effects}

**Fetching in an effect** means starting a network request inside `useEffect`, storing the result in state with `useState`, and letting the state update re-render the component with the data. It is the most direct way to load data in plain React with no library, and it is what React's own documentation shows when explaining effects that synchronise with an external system.

The reason it lives in an effect is that rendering must be pure. If you wrote `fetch(...)` directly in the component body, it would run on *every* render, and setting state from its result would cause another render, which would fetch again — an infinite loop. An effect runs **after** React has committed the render to the screen, and only when its dependencies change, which is the right moment to "synchronise this component with data on a server".

Here is a complete, self-contained example. The `fakeApi` function stands in for `fetch` so the code runs anywhere; swapping it for a real request changes nothing about the pattern.

```jsx title="UserCard.jsx"
const users = { 1: 'Ada Lovelace', 2: 'Grace Hopper' };

// Stand-in for fetch(`/api/users/${id}`): answers after 500 ms.
function fakeApi(id) {
  return new Promise((resolve, reject) =>
    setTimeout(() => {
      if (users[id]) resolve({ id, name: users[id] });
      else reject(new Error(`User ${id} not found`));
    }, 500)
  );
}

function UserCard({ userId }) {
  const [user, setUser] = useState(null);
  const [error, setError] = useState(null);

  useEffect(() => {
    let ignore = false;           // flipped by cleanup when this request is outdated
    setUser(null);
    setError(null);
    fakeApi(userId)
      .then((data) => { if (!ignore) setUser(data); })
      .catch((err) => { if (!ignore) setError(err); });
    return () => { ignore = true; };
  }, [userId]);                   // re-fetch whenever the input changes

  if (error) return <p role="alert">Error: {error.message}</p>;
  if (!user) return <p>Loading…</p>;
  return <h2>{user.name}</h2>;
}

function App() {
  const [id, setId] = useState(1);
  return (
    <div>
      {[1, 2, 3].map((n) => (
        <button key={n} onClick={() => setId(n)}>User {n}</button>
      ))}
      <UserCard userId={id} />
    </div>
  );
}
```

Walk through what happens. On the first render `user` is `null`, so the component shows "Loading…". After commit, the effect runs and starts the request. Half a second later the promise resolves, `setUser` stores the data, React re-renders and the name appears. When you click "User 2", `userId` changes, so React first runs the **cleanup** of the previous effect (setting that run's `ignore` to `true`) and then runs the effect again with the new id. Clicking "User 3" exercises the error path.

Three details make this correct rather than merely working:

- **The dependency array lists every value the effect reads from the component**, here `userId`. If you left it empty (`[]`), the card would keep showing the first user forever. If you omitted the array entirely, the effect would run after every render. The `react-hooks/exhaustive-deps` lint rule catches both mistakes.
- **The effect function itself is not `async`.** `useEffect` expects the callback to return either nothing or a cleanup function; an `async` function returns a promise, which React cannot use as cleanup. Define an inner `async` function and call it if you prefer `await`.
- **The cleanup protects against outdated responses.** The `ignore` flag is the minimal fix for race conditions, covered fully in [[#b4-request-race-conditions]].

With `async`/`await` the same effect looks like this; the behaviour is identical:

```jsx title="async-effect.jsx"
useEffect(() => {
  let ignore = false;
  async function load() {
    try {
      const data = await fakeApi(userId);
      if (!ignore) setUser(data);
    } catch (err) {
      if (!ignore) setError(err);
    }
  }
  load();
  return () => { ignore = true; };
}, [userId]);
```

A real `fetch` adds one more step that beginners often miss: `fetch` only rejects on *network* failure. An HTTP 404 or 500 still resolves, with `response.ok === false`. You must check it yourself:

```js title="fetchJson.js"
async function fetchJson(url, options) {
  const response = await fetch(url, options);
  if (!response.ok) {
    throw new Error(`HTTP ${response.status} for ${url}`);
  }
  return response.json();
}
```

> [!NOTE] Strict Mode runs effects twice in development
> In development, React 18 and 19 Strict Mode mount every component, run its effects, run their cleanups and run the effects again, to expose missing cleanup. You will see each request fire twice in the Network panel. This does not happen in production builds. Correct cleanup (an ignore flag or an abort) makes the extra run harmless; it is not a reason to remove Strict Mode.

Fetching in effects is a reasonable choice for small apps, prototypes, and data used by exactly one component. It is not what React recommends for larger apps: the React docs point to framework data loading or a client cache, because of the problems in the next section.

## Effect-Based Fetching Pitfalls {#b4-effect-fetching-pitfalls}

**Effect-based fetching pitfalls** are the structural problems that appear when every component fetches its own data inside `useEffect`. The code in the previous section is correct for one component. The trouble begins when the pattern is repeated across a whole application, because effects run late, run per component and forget everything when the component unmounts.

**Network waterfalls.** Effects run only after a component renders. If a `Profile` component fetches the user and then renders `<Posts userId={user.id} />`, which fetches posts in its own effect, the posts request cannot begin until the user request has finished and `Posts` has rendered. Two requests that could have run in parallel run one after the other. With three or four levels of nesting the page loads in a staircase:

```mermaid title="A waterfall caused by nested effects"
sequenceDiagram
  participant P as Profile
  participant S as Server
  participant Q as Posts
  P->>S: GET /user (after Profile renders)
  S-->>P: user
  P->>Q: render Posts
  Q->>S: GET /posts (only now)
  S-->>Q: posts
```

The fix is to start requests as early as possible and together: fetch both in the parent with `Promise.all`, start them in a route loader before the route renders, or let a server component fetch them on the server (see [[b4-rsc-data-fetching]]).

**Duplicate requests.** If a header avatar and a settings panel both need the current user, each one's effect fetches it separately. Nothing connects the two requests because state is local to each component. The fix is [[b4-request-deduplication|request deduplication]] in a shared cache.

**No caching across mounts.** Navigate from a list to a detail page and back, and the list component remounts with empty state and fetches everything again, showing a spinner for data you saw two seconds ago. State dies with the component. A [[b4-data-caching|cache]] that outlives components fixes this.

**Race conditions and missing cancellation.** Without cleanup, a slow old response can overwrite a fast new one, and a request for a component the user has left keeps running. Both have dedicated sections below.

**Boilerplate and inconsistent states.** Each component re-implements `data`, `error` and `loading` state, often inconsistently. One screen forgets to reset the error when retrying; another shows stale data from the previous id while the new one loads. See [[#b4-data-loading-error-states]].

**Fetching in response to events through effects.** A frequent misuse is setting a flag in a click handler and letting an effect notice it and send a POST. That request is caused by the *user's action*, not by the component being visible, so it belongs in the event handler. Effects are for keeping a component in sync with something; one-off actions belong in handlers (see [[b4-events-vs-effects]]).

**Object or function dependencies.** If the dependency array contains an object created during render (`{ page, sort }`) or an inline function, it is a new value every render, the effect re-runs every render, and each run sets state, causing another render — an infinite fetch loop (see [[b4-infinite-effect-loops]]). Depend on primitive values, or memoise the object.

| Pitfall | Symptom | Typical fix |
|---|---|---|
| Waterfall | Staircase in the Network panel | Fetch in parallel, in a loader or on the server |
| Duplicate requests | Same URL requested twice at once | Shared cache with deduplication |
| No cache | Spinner on every back-navigation | Cache keyed by request |
| Race condition | Wrong data after fast input | Ignore flag or abort in cleanup |
| No cancellation | Wasted requests, setState after leave | `AbortController` in cleanup |
| Unstable deps | Endless requests | Primitive deps or `useMemo` |

None of these is a bug in React. They are consequences of tying a request's lifetime to a component's lifetime. That observation is the key idea behind [[b4-server-vs-client-state]]: server data has its own lifetime and deserves its own home.

## Loading / Error / Data States {#b4-data-loading-error-states}

Every remote request is in one of a small number of situations: it has not started, it is waiting, it failed, or it succeeded. **Loading, error and data states** are how a component represents those situations and decides what to render for each. Getting them right is what separates a UI that feels solid from one that flickers, shows stale numbers or gets stuck on a spinner.

The common beginner version uses three independent pieces of state:

```jsx title="three-booleans.jsx"
const [data, setData] = useState(null);
const [error, setError] = useState(null);
const [isLoading, setIsLoading] = useState(false);
```

Three independent values can form eight combinations, but only a few are meaningful. Nothing prevents `isLoading === true` while an old `error` is still set, so the screen shows a spinner *and* an error banner. A better model is a single value whose shape *is* the state — a **discriminated union**:

```ts title="request-state.ts"
type RequestState<T> =
  | { status: 'idle' }
  | { status: 'loading' }
  | { status: 'error'; error: Error }
  | { status: 'success'; data: T };

function describe(state: RequestState<string[]>): string {
  switch (state.status) {
    case 'idle': return 'Type to search';
    case 'loading': return 'Loading…';
    case 'error': return `Failed: ${state.error.message}`;
    case 'success':
      return state.data.length === 0 ? 'No results' : state.data.join(', ');
  }
}

console.log(describe({ status: 'idle' }));
console.log(describe({ status: 'loading' }));
console.log(describe({ status: 'error', error: new Error('timeout') }));
console.log(describe({ status: 'success', data: [] }));
console.log(describe({ status: 'success', data: ['react', 'redux'] }));
```

```output
Type to search
Loading…
Failed: timeout
No results
react, redux
```

Because `data` exists only on the `success` variant, TypeScript refuses to let you read it while loading, and impossible combinations simply cannot be written. Notice also that **empty is a success case**, not an error: an empty search result needs its own message, not a blank area. A `useReducer` with actions such as `start`, `resolve` and `reject` is a natural way to drive this union inside a component.

Real interfaces need one more distinction, which data libraries name explicitly: **first load versus refetch**. When a user switches from page 1 to page 2 of a table, replacing the whole table with a spinner is jarring. Often it is better to keep showing page 1, slightly dimmed, until page 2 arrives. That means "loading" and "have data" are *not* exclusive: you can be refreshing while holding previous data. TanStack Query models this with `isPending` (no data yet) versus `isFetching` (a request is in flight, data may already exist); see [[b4-tanstack-query]].

Practical rules for rendering these states:

- **Show the spinner only when you have nothing to show.** For refetches, keep the old content and add a subtle indicator.
- **Delay spinners for fast responses.** A spinner that flashes for 80 ms looks like a glitch. Many apps wait ~200–300 ms before showing one; React's [[b4-transitions|transitions]] do something similar for Suspense fallbacks.
- **Make errors actionable.** Say what failed and offer a retry that resets the state to loading.
- **Reserve space** for content that is loading (skeletons) so the page does not jump when it arrives.
- **Reset per-input state when the input changes**, or you will briefly show user 1's data under user 2's heading. Setting state to loading at the start of the effect, or giving the component a `key` tied to the id, both work.

With Suspense, the loading state moves out of the component: a component reads data that may not be ready, and the nearest `<Suspense fallback>` boundary shows the fallback, while an error boundary handles failures. That is the declarative version of the same three states, covered in [[b4-suspense-data]] and [[b4-async-ui-states]].

## Request Cancellation {#b4-request-cancellation}

**Request cancellation** means telling an in-flight request to stop because its result is no longer wanted — the user left the page, changed the search text or closed the dialog. In the browser this is done with an **`AbortController`**: you create a controller, pass its `signal` to `fetch`, and later call `controller.abort()`. The fetch promise then rejects with a `DOMException` whose `name` is `"AbortError"`, and the browser stops waiting for the response.

The effect cleanup is the natural place to abort, because React runs cleanup exactly when the request becomes outdated: before the effect re-runs with new dependencies, and when the component unmounts.

```jsx title="abort-in-effect.jsx"
useEffect(() => {
  const controller = new AbortController();
  setState({ status: 'loading' });

  fetch(`/api/search?q=${encodeURIComponent(query)}`, { signal: controller.signal })
    .then((res) => {
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      return res.json();
    })
    .then((data) => setState({ status: 'success', data }))
    .catch((err) => {
      if (err.name === 'AbortError') return;   // we cancelled it: not a failure
      setState({ status: 'error', error: err });
    });

  return () => controller.abort();
}, [query]);
```

The `AbortError` check is essential. An abort is something *you* did on purpose; showing it as "Something went wrong" would be wrong. The mechanics can be seen without a browser. Here a promise-based fake request listens to the signal the same way `fetch` does:

```js title="abort-demo.js"
function fakeFetch(query, { signal } = {}) {
  return new Promise((resolve, reject) => {
    const t = setTimeout(() => resolve(`results for "${query}"`), 200);
    signal?.addEventListener('abort', () => {
      clearTimeout(t);
      reject(signal.reason);
    });
  });
}

const controller = new AbortController();
fakeFetch('react', { signal: controller.signal })
  .then((r) => console.log('resolved:', r))
  .catch((err) => {
    if (err.name === 'AbortError') console.log('aborted, ignoring');
    else console.log('real error:', err.message);
  });
controller.abort();
console.log('aborted?', controller.signal.aborted);
```

```output
aborted? true
aborted, ignoring
```

`controller.abort()` runs synchronously, so `aborted?` prints first; the rejection handler runs afterwards as a microtask. When `abort()` is called with no argument, `signal.reason` is a `DOMException` named `AbortError` (modern browsers and Node 17.2+).

What cancellation does and does not do is worth being precise about:

- It **does** stop the browser from processing the response and frees the connection; if the request had not been sent yet, it is not sent.
- It **does not** undo work the server already started. Aborting a POST after it reached the server does not roll back the order. For mutations, cancellation only means "I no longer care about the answer".
- It also cancels reading the body: aborting during `response.json()` rejects that promise too.

Related signal helpers are useful in fetching code. `AbortSignal.timeout(5000)` produces a signal that aborts itself after five seconds (it rejects with a `TimeoutError` rather than an `AbortError`), and `AbortSignal.any([a, b])` combines signals so either can cancel — for example "the component unmounted *or* the request took too long". See [[b3-abort-timeout]] and [[b3-abort-signal]].

> [!TIP] Libraries hand you the signal
> TanStack Query passes a `signal` to your `queryFn` (`queryFn: ({ signal }) => fetch(url, { signal })`) and aborts it when the query is no longer needed. You get cancellation without writing cleanup yourself.

## Request Race Conditions {#b4-request-race-conditions}

A **request race condition** happens when several requests for the same piece of UI are in flight at once and their responses arrive in a different order from the one in which they were sent. If the component stores whichever response arrives *last*, it can end up showing the answer to an old question.

The classic case is a search box. The user types `r`, then `re`. Two requests go out. The server happens to answer the shorter query more slowly — perhaps because it matches more rows — so the response for `re` arrives first and the response for `r` arrives second, overwriting it. The input says `re`; the results are for `r`. Nothing errors, so the bug is easy to miss in development where the network is fast and consistent.

The following program reproduces it with deterministic delays and then fixes it with a **request id**:

```js title="race-demo.js"
// A fake fetch: each query takes a different time to answer.
const delays = { r: 300, re: 100 };
function fakeFetch(query, { signal } = {}) {
  return new Promise((resolve, reject) => {
    const t = setTimeout(() => resolve(`results for "${query}"`), delays[query]);
    signal?.addEventListener('abort', () => {
      clearTimeout(t);
      reject(new DOMException('Aborted', 'AbortError'));
    });
  });
}

let shown = null;
async function naive(query) {
  shown = await fakeFetch(query);
}

let latest = 0;
async function guarded(query) {
  const id = ++latest;
  const result = await fakeFetch(query);
  if (id === latest) shown = result; // ignore answers to old questions
}

async function main() {
  naive('r'); naive('re');
  await new Promise((r) => setTimeout(r, 400));
  console.log('naive:  ', shown);

  guarded('r'); guarded('re');
  await new Promise((r) => setTimeout(r, 400));
  console.log('guarded:', shown);
}
main();
```

```output
naive:   results for "r"
guarded: results for "re"
```

The naive version shows results for `r` even though the latest query was `re`. The guarded version remembers which request is the latest and drops any response that belongs to an older one.

```mermaid title="Out-of-order responses"
sequenceDiagram
  participant U as UI
  participant S as Server
  U->>S: search "r"
  U->>S: search "re"
  S-->>U: results "re" (fast)
  S-->>U: results "r" (slow, overwrites)
```

In React you rarely need a counter, because each effect run already has its own closure. There are three standard fixes, in increasing strength:

1. **Ignore flag in cleanup.** Each effect run declares `let ignore = false` and its cleanup sets it to `true`. When `query` changes, React cleans up the old run before starting the new one, so the old run's late response sees `ignore === true` and does nothing. This is the pattern in [[#b4-fetching-in-effects]] and the one React's documentation shows.
2. **Abort in cleanup.** Abort the previous request with [[#b4-request-cancellation|`AbortController`]]. The old fetch rejects with `AbortError` and never reaches `setState`. This also saves bandwidth. Many codebases do both, because some data sources cannot be aborted.
3. **Key the result by its input.** Store results in a map keyed by query (`{ r: [...], re: [...] }`) and render `results[currentQuery]`. A late response for `r` fills in the `r` entry, which nobody is looking at. This is exactly how query libraries avoid races: data is stored under its `queryKey`, and a component reads the entry for its current key.

Debouncing the input (waiting until typing pauses) reduces the *number* of requests but does **not** fix the race: two requests can still overlap if the network is slow. Treat debouncing as a load optimisation and the ignore flag or abort as the correctness fix.

Races are not only a search-box problem. They appear in tab switches, pagination, route parameters and any mutation followed by a refetch — for instance a "save" response arriving after a newer background refresh and replacing fresh data with older data. For the browser-level view of the same issue see [[b3-race-conditions-fetch]] and [[b4-effect-race-conditions]].

## How it works internally

When the dependency `userId` changes from `1` to `2`, the sequence inside React is:

1. React renders `UserCard` with `userId = 2`. Rendering only computes JSX; no request starts here.
2. React commits the new UI to the DOM.
3. After commit (usually after the browser paints), React runs the **cleanup** of the effect from the previous commit — the one that closed over `userId = 1`. Its `ignore` becomes `true`, or its controller aborts.
4. React runs the new effect, which closes over `userId = 2` and starts a request.
5. When the response arrives, the promise callback calls `setUser`. React schedules a re-render, batches it with any other updates, and the cycle repeats from step 1 without re-running the effect, because `userId` did not change.

Each effect run is an independent closure with its own `ignore` variable or controller. That is why the ignore flag works: the old closure's flag and the new closure's flag are different variables.

## In real systems

Production React apps rarely fetch in raw effects outside small widgets. Typical choices are:

- A **server-state library** such as TanStack Query, SWR, RTK Query or Apollo/Relay for GraphQL, which provides caching, deduplication, cancellation and race safety ([[b4-query-libraries]]).
- **Route loaders** in React Router or similar, which start fetching when navigation begins rather than when a component mounts, eliminating waterfalls.
- **Server Components** in frameworks such as Next.js App Router, where data is fetched on the server and only the result is sent to the browser ([[b4-next-data-fetching]]).

Even then, the concepts in this lesson remain: libraries implement the same ignore-by-key logic, the same `AbortSignal` plumbing and the same explicit status union. Knowing the manual version is what lets you debug them.

## Trade-offs and alternatives

| Approach | Strengths | Costs |
|---|---|---|
| `useEffect` + `fetch` | No dependencies, easy to understand | Boilerplate, no cache, waterfalls, manual race handling |
| Query library | Cache, dedupe, refetching, devtools | Extra dependency and concepts to learn |
| Route loader | Starts early, parallel per route | Tied to the router; less granular |
| Server Components | No client fetch for initial data | Needs a framework and server runtime |

Use effect-based fetching for a single isolated component, a prototype or learning. Move to a cache as soon as data is shared between screens, needs refreshing, or is mutated.

## Common mistakes

- **Making the effect callback `async`.** It returns a promise that React treats as an invalid cleanup. Use an inner async function.
- **Forgetting `response.ok`.** A 500 response resolves normally; without a check you try to render an error page's JSON as data.
- **Missing dependencies.** The effect closes over the first `userId` and never refetches. Trust the exhaustive-deps lint rule.
- **Treating `AbortError` as a failure.** Users see "Request failed" every time they type fast. Check `err.name` first.
- **Relying on debounce for correctness.** It lowers request count; it does not order responses.
- **Copying fetched data into more state.** Deriving `filteredItems` into another `useState` in a second effect creates sync bugs; compute it during render instead.

## Interview perspective

Interviewers ask "how would you fetch data in React?" to see whether you know the effect pattern *and* its limits. A strong answer writes the effect with dependencies and cleanup, then names the problems — races, cancellation, waterfalls, duplication, no cache — and says how a library or loader addresses them.

Common follow-ups: "What happens if the user types quickly?" (explain the race and the ignore flag or abort). "Why do I see two requests in development?" (Strict Mode double-invocation, harmless with cleanup). "How would you avoid a waterfall between parent and child?" (hoist and parallelise, or route loaders). A trap is claiming that `useEffect` is "the" recommended way to fetch in modern React; the React docs present it as a building block and recommend frameworks or caches for apps.

```quiz
Q: A search component fetches in `useEffect` with `[query]` as dependencies but has no cleanup. The user types "c" then "ca". What can go wrong?
- [ ] React throws a warning and refuses to update state
- [x] The response for "c" can arrive after the one for "ca" and overwrite it
- [ ] The request for "ca" is automatically cancelled by React
- [ ] Nothing, because effects always run in order
> Effects start in order, but network responses can finish in any order. Without an ignore flag or an abort, whichever response arrives last wins. React does not cancel requests for you; it only calls the cleanup you provide.
```

```quiz
Q: Why must a fetch handler check `err.name === 'AbortError'`?
- [ ] Because aborted fetches resolve with `undefined`
- [ ] Because `AbortError` means the server returned 499
- [x] Because aborting rejects the promise, and that rejection is intentional, not a failure to show the user
- [ ] Because otherwise the browser retries the request
> `abort()` makes the pending fetch reject with a `DOMException` named `AbortError`. It is expected whenever the component cleans up, so it should be ignored rather than rendered as an error. Aborted fetches do not resolve, and the browser does not retry them.
```

```quiz
Q: Which change fixes a waterfall where `Posts` waits for `Profile`'s request before starting its own?
- [ ] Debouncing the `Posts` effect
- [ ] Adding `Profile` to `Posts`'s dependency array
- [x] Starting both requests together, for example in a parent or route loader
- [ ] Wrapping `Posts` in `React.memo`
> A waterfall exists because the child's effect cannot run until the parent's data arrives and the child renders. Starting both requests at the same point removes the dependency in time. Memoising or debouncing does not change when the request starts.
```

## Practice

1. Take the `UserCard` example and replace the ignore flag with an `AbortController`. Make `fakeApi` accept a signal, and confirm that clicking quickly between users never shows the wrong name.
2. Rewrite its three state variables as a single `RequestState` union driven by `useReducer`. Add a "Retry" button on the error state.
3. Change the component so switching users keeps the previous name visible but greyed out until the new one arrives.
4. Build a search box that debounces input by 300 ms *and* guards against races. Explain in one sentence why you still need both.

## Quick revision {#quick-revision}

- Fetch in `useEffect` (or an event handler for user-triggered actions), never during render.
- Dependencies = every value the request uses; cleanup runs before re-run and on unmount.
- Do not make the effect callback `async`; check `response.ok` because HTTP errors resolve.
- Model state as `idle | loading | error | success`; empty results are success; distinguish first load from refetch.
- Cancel with `AbortController` in cleanup; ignore `AbortError`; aborting does not undo server work.
- Races: responses arrive out of order. Fix with ignore flag, abort, or storing results by key. Debounce is not a fix.
- Effect fetching pitfalls: waterfalls, duplicates, no cache across mounts, boilerplate, unstable deps.
- Strict Mode in development runs effects twice; correct cleanup makes it harmless.

## Key takeaways {#key-takeaways}

- Fetching in an effect is correct only with full dependencies and a cleanup that ignores or aborts outdated requests.
- Loading, error, empty and data are distinct states; a single discriminated union makes impossible combinations unrepresentable.
- Cancellation saves work and prevents stale updates, but an abort is not an error and does not reverse server-side effects.
- Race conditions come from out-of-order responses; the robust fix is to associate each response with the input that requested it.
- Tying request lifetime to component lifetime causes waterfalls, duplicate requests and lost data — the motivation for a server cache.
