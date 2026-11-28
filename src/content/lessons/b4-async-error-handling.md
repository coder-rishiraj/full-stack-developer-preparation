---
summary: Errors from event handlers, timers and network requests happen outside React's rendering, so error boundaries never see them. You will learn how to catch them correctly, turn them into UI state, route them to a boundary when that is the better experience, and how Suspense, use() and transitions change the picture in React 19.
difficulty: intermediate
minutes: 45
objectives:
  - Explain why try/catch around a call that starts async work does not catch its failure
  - Implement event-handler and data-fetching error handling that stores errors in state and renders them
  - Distinguish network failures, HTTP error responses and aborted requests, and handle each correctly
  - Choose between local error state and rethrowing into an error boundary
  - Explain how errors flow through Suspense, use() and transitions in React 19
---

## Introduction

[[b4-error-boundaries]] protect your UI from errors thrown while React renders and commits components. A large share of real-world errors never happen there. The user clicks **Pay** and the request fails. A search request times out. A `setTimeout` callback reads a property of `undefined`. A JSON body is malformed. All of these happen in code that runs *after* React has finished rendering — in an **event handler** or an **asynchronous callback** — and an error boundary is blind to them.

If you do nothing, these errors become entries in the browser console (`Uncaught Error` or `Uncaught (in promise)`) and the UI quietly stays as it was: the spinner spins forever, the button stays disabled, the form looks submitted when it was not. That is often worse than a crash, because the user does not know anything failed.

This lesson teaches the discipline that fixes it: **catch the error where the async work completes, turn it into state, and render that state** — and, when a failure should replace a whole region, hand the error to React in a form a boundary can catch.

## Before you start

- **Promises and `async`/`await`**, including that an `async` function returns a promise. See [[b1-promises]], [[b1-async-await]] and [[b1-await-try-catch]].
- **The event loop** — tasks and microtasks run after the current code finishes. See [[b1-event-loop]].
- **Error boundaries** — what they catch and miss. See [[b4-error-boundaries]], especially [[b4-error-boundary-misses]].
- **`useEffect` and race conditions** in data fetching. See [[b4-fetching-in-effects]] and [[b4-effect-race-conditions]].

## The intuition

A `try`/`catch` only guards the code that runs *while the `try` block is on the call stack*. Starting asynchronous work is like posting a letter: the `try` block guards the act of posting, not whatever happens to the letter later. If the letter is lost, you only find out if you arranged to be told — by awaiting the promise inside the `try`, or by attaching a `.catch` to it.

React rendering works the same way. React is "on the call stack" while it renders your components and runs their effects; that is why boundaries can catch those errors. Once your handler or callback runs on a later turn of the event loop, nobody up the stack is listening unless you are.

## Why try/catch misses async errors

This program shows the rule in plain JavaScript:

```js title="async-try.js"
async function loadUser() {
  await null;
  throw new Error('network down');
}

function handlerWithoutAwait() {
  let pending;
  try {
    pending = loadUser(); // returns a promise; the throw happens later
    console.log('try block finished, nothing caught');
  } catch (e) {
    console.log('caught by try:', e.message); // never runs
  }
  return pending;
}

async function handlerWithAwait() {
  try {
    await loadUser();
  } catch (e) {
    console.log('caught with await:', e.message);
  }
}

const pending = handlerWithoutAwait();
handlerWithAwait();
pending.catch((e) => console.log('only a .catch on the promise sees it:', e.message));
```

```output
try block finished, nothing caught
only a .catch on the promise sees it: network down
caught with await: network down
```

`loadUser()` returns a promise immediately; the `throw` after `await null` runs in a microtask, by which time `handlerWithoutAwait`'s `try` block has finished. The error becomes a **rejection** of the promise. Only code that observes the promise — `await` inside a `try`, or `.catch` — can handle it. If nothing does, the browser fires an `unhandledrejection` event on `window`. (The relative order of the last two lines comes from how many microtask hops each path takes; do not rely on it.)

The same applies to `setTimeout`: a `try` around `setTimeout(fn)` does not catch errors thrown by `fn`, because `fn` runs in a later task. The `try` has to be *inside* the callback.

## Event-handler errors

React calls your `onClick` from its root event listener, outside rendering. If the handler throws synchronously, React does not catch it for a boundary: the UI is still consistent, and React lets the error reach the browser as an uncaught error. So every handler that can fail needs its own handling, and the result has to become **state**, because state is the only thing that changes what the user sees.

A realistic submit handler has four outcomes to represent: idle, pending, success and error.

```jsx title="SubscribeForm.jsx"
function fakeSubscribe(email) {
  return new Promise((resolve, reject) =>
    setTimeout(() => {
      if (email.endsWith('@example.com')) resolve({ id: 42 });
      else reject(new Error('This address cannot be subscribed.'));
    }, 300),
  );
}

function SubscribeForm() {
  const [email, setEmail] = useState('');
  const [status, setStatus] = useState('idle'); // idle | pending | done | error
  const [error, setError] = useState(null);

  async function handleSubmit(event) {
    event.preventDefault();
    setStatus('pending');
    setError(null);
    try {
      await fakeSubscribe(email);
      setStatus('done');
    } catch (e) {
      setError(e.message);
      setStatus('error');
    }
  }

  return (
    <form onSubmit={handleSubmit}>
      <input value={email} onChange={(e) => setEmail(e.target.value)} />
      <button disabled={status === 'pending'}>
        {status === 'pending' ? 'Subscribing…' : 'Subscribe'}
      </button>
      {status === 'done' && <p>Subscribed.</p>}
      {status === 'error' && <p role="alert">{error}</p>}
    </form>
  );
}

export default function App() {
  return <SubscribeForm />;
}
```

Type `ana@example.com` and submit: after about 300 ms the page says "Subscribed." Type anything else and the alert shows the rejection message, and the button is enabled again so the user can retry. The `try` wraps the `await`, so the rejection is caught here; `setStatus('pending')` before the request and a status update on *both* paths guarantee the button can never stay disabled forever.

Two refinements matter in production. First, the message shown should be written for users; map technical errors to friendly text and report the original (see [[b4-error-reporting]]). Second, prefer a single status value (or a discriminated union in TypeScript) over several booleans such as `isLoading` and `hasError`, which can drift into impossible combinations. React 19's form Actions and `useActionState` package this same pattern for forms ([[b4-use-action-state]]).

## Errors in data fetching

Loading data in an effect adds three complications: the request may fail in different ways, the response may arrive after the component has moved on, and errors from `fetch` are not all exceptions.

**Three kinds of failure.** `fetch` rejects only when the request could not complete — offline, DNS failure, a CORS block, or an abort. An HTTP 404 or 500 is a *successful* promise whose `response.ok` is `false` ([[b3-fetch-error-handling]]). A malformed body makes `response.json()` reject. A robust helper checks all three, and treats an **abort** — a cancellation you asked for — as "not an error".

```js title="fetch-errors.js"
async function fetchJson(url, { signal } = {}) {
  const res = await fakeFetch(url, signal);
  if (!res.ok) throw new Error(`HTTP ${res.status} for ${url}`);
  return res.json();
}

// Stand-in for fetch so the example runs anywhere.
function fakeFetch(url, signal) {
  return new Promise((resolve, reject) => {
    const t = setTimeout(() => resolve(url.includes('missing')
      ? { ok: false, status: 404 }
      : { ok: true, status: 200, json: async () => ({ url }) }), 10);
    signal?.addEventListener('abort', () => {
      clearTimeout(t);
      reject(new DOMException('Aborted', 'AbortError'));
    });
  });
}

async function load(url, signal) {
  try {
    const data = await fetchJson(url, { signal });
    console.log('success:', data.url);
  } catch (e) {
    if (e.name === 'AbortError') return console.log('aborted, ignored:', url);
    console.log('error state:', e.message);
  }
}

load('/api/users');
load('/api/missing');
const c = new AbortController();
load('/api/slow', c.signal);
c.abort();
```

```output
aborted, ignored: /api/slow
success: /api/users
error state: HTTP 404 for /api/missing
```

The abort is reported first because it rejects immediately, while the two others wait for their 10 ms timers. The 404 never rejected `fakeFetch`; it became an error only because `fetchJson` checked `res.ok` and threw.

**In an effect**, the same pattern becomes state plus cleanup. The `AbortController` in the cleanup cancels the old request when `userId` changes or the component unmounts, which also prevents a slow old response from overwriting a newer one ([[b4-request-cancellation]]):

```jsx title="useUser (fragment)"
useEffect(() => {
  const controller = new AbortController();
  setState({ status: 'loading' });
  fetchJson(`/api/users/${userId}`, { signal: controller.signal })
    .then((user) => setState({ status: 'success', user }))
    .catch((e) => {
      if (e.name !== 'AbortError') setState({ status: 'error', error: e });
    });
  return () => controller.abort();
}, [userId]);
```

This fragment sits inside a component or custom Hook that owns `setState` and imports `fetchJson` from above. The component then renders a loading indicator, the data, or an error message with a **Retry** button that re-runs the request (for example by bumping a counter in the effect's dependencies). In real applications a data library such as TanStack Query ([[b4-tanstack-query]]) does this bookkeeping, plus retries and caching, and exposes `isError`/`error` for you to render.

## Choosing local error state or a boundary

Not every async failure should look the same. There are two shapes:

- **Recoverable, local failures** — a form submission rejected, a "like" that did not save, one search request that timed out. The rest of the component is still meaningful. Keep the error in **local state** and render it inline next to the thing that failed.
- **Failures that make a whole region meaningless** — the data the page is built from could not load. Showing an empty page with a small message is no better than a crash. Here it is reasonable to let the region's **error boundary** show its fallback, so that one consistent fallback, reset strategy and reporting path handles it.

To send an async error to a boundary, you have to get it *into rendering*. Two common ways:

```jsx title="ThrowToBoundary.jsx"
class Boundary extends React.Component {
  state = { error: null };
  static getDerivedStateFromError(error) {
    return { error };
  }
  render() {
    return this.state.error
      ? <p role="alert">Boundary fallback: {this.state.error.message}</p>
      : this.props.children;
  }
}

function useThrowAsyncError() {
  const [, setState] = useState();
  // Calling the setter with a function that throws makes React run it
  // while rendering, so the nearest boundary catches the error.
  return useCallback((error) => setState(() => { throw error; }), []);
}

function Report() {
  const throwAsync = useThrowAsyncError();
  function handleClick() {
    setTimeout(() => throwAsync(new Error('report service unavailable')), 100);
  }
  return <button onClick={handleClick}>Load report</button>;
}

export default function App() {
  return (
    <Boundary>
      <Report />
    </Boundary>
  );
}
```

Clicking **Load report** shows the boundary fallback after about 100 ms. The updater function passed to `setState` runs during the next render of `Report`, so its `throw` is a rendering error. The simpler alternative is to keep the error in state and write `if (error) throw error;` at the top of the component body. Both are explicit opt-ins; nothing else in React forwards async errors to boundaries automatically.

React 19 adds two first-class ways that do this for you: **transitions** and **`use()`**, which bring us to Suspense.

## Errors with Suspense {#b4-suspense-errors}

**Suspense** lets a component wait for something — code or data — while React shows a loading fallback ([[b4-suspense]]). **Errors with Suspense** is the question of what happens when that thing fails: when the lazy chunk does not download, or the promise a component is waiting for rejects. The short answer is that **Suspense handles waiting, error boundaries handle failing**, and a Suspense boundary alone never shows anything for an error.

A component suspends by reading a promise that is not settled yet — with `use(promise)` in React 19, through `React.lazy`, or through a Suspense-enabled library. React shows the nearest `<Suspense>` fallback and waits. When the promise settles there are two outcomes:

- It **fulfils**: React renders the component again and `use` returns the value.
- It **rejects**: React renders the component again and `use` **throws the rejection reason during rendering**. Because it is thrown while rendering, the nearest *error boundary* catches it — not the Suspense boundary.

```mermaid title="One region, two boundaries"
stateDiagram-v2
  [*] --> Loading: "promise pending → Suspense fallback"
  Loading --> Content: "promise fulfilled"
  Loading --> Failed: "promise rejected → error boundary fallback"
  Failed --> Loading: "reset with a new promise"
```

That is why the standard pairing puts the error boundary **outside** the Suspense boundary for the same region:

```jsx title="SuspenseErrors.jsx"
class Boundary extends React.Component {
  state = { error: null };
  static getDerivedStateFromError(error) {
    return { error };
  }
  render() {
    if (this.state.error) {
      return (
        <div role="alert">
          <p>Could not load the profile: {this.state.error.message}</p>
          <button onClick={() => { this.props.onReset(); this.setState({ error: null }); }}>
            Try again
          </button>
        </div>
      );
    }
    return this.props.children;
  }
}

let attempt = 0;
function fetchProfile() {
  attempt += 1;
  const n = attempt;
  return new Promise((resolve, reject) =>
    setTimeout(() => (n === 1
      ? reject(new Error('timeout'))
      : resolve({ name: 'Ana' })), 500),
  );
}

function Profile({ profilePromise }) {
  const profile = use(profilePromise);
  return <p>Hello, {profile.name}</p>;
}

export default function App() {
  // The promise is created outside rendering so it is not recreated on every render.
  const [profilePromise, setProfilePromise] = useState(() => fetchProfile());
  return (
    <Boundary onReset={() => setProfilePromise(fetchProfile())}>
      <Suspense fallback={<p>Loading profile…</p>}>
        <Profile profilePromise={profilePromise} />
      </Suspense>
    </Boundary>
  );
}
```

The page shows "Loading profile…" for 500 ms, then the first request rejects and the error boundary shows "Could not load the profile: timeout". Clicking **Try again** creates a **new promise** and clears the boundary; the Suspense fallback appears again and then "Hello, Ana". Resetting the boundary without a new promise would rethrow immediately, because a rejected promise stays rejected — `use` would read the same rejection again. The same applies to `React.lazy`: it remembers a failed import, so recovering from a failed chunk means reloading the page or using a loader that retries `import()` before giving up.

The order of the two boundaries changes behaviour. With the error boundary outside, an error replaces the whole region (spinner included) with the error fallback. If you put an error boundary *inside* the Suspense boundary, around only part of the content, an error replaces just that part while the rest of the Suspense region renders. If there is no error boundary at all, the rejection is an uncaught render error and the whole root unmounts.

**Transitions** route async errors in the same way. In React 19, a function passed to `startTransition` (from `useTransition`) may be `async`; if it throws or its promise rejects, React rethrows the error while rendering the component that started it, so the nearest error boundary shows its fallback ([[b4-use-transition]]). This was checked with React 19.2 in jsdom: an action that ran `await null; throw new Error('action')` produced the boundary fallback. If you want an inline message instead, catch inside the action and set state:

```jsx title="transition action (fragment)"
startTransition(async () => {
  try {
    await saveDraft(text);
  } catch (e) {
    setError(e.message); // handled here, so no boundary is involved
  }
});
```

**On the server**, streaming SSR treats an error inside a Suspense boundary specially: the server sends that boundary's loading fallback in the HTML and leaves the content to be rendered on the client, where a client error boundary can catch the error if it happens again. Errors outside every Suspense boundary fail the shell and are reported through the server API's error callbacks ([[b4-streaming-ssr]]).

> [!IMPORTANT] Waiting versus failing
> A `<Suspense>` fallback is for "not ready yet". An error boundary fallback is for "will not be ready". Every Suspense region that loads data or code over the network needs an error boundary above it, or a single failed request can blank the page.

## Global safety nets

Even with careful handling, some errors will escape — a third-party script, a forgotten `.catch`. Register two listeners once, usually through your monitoring SDK:

- `window.addEventListener('error', …)` receives uncaught synchronous errors, including those thrown from event handlers and timer callbacks.
- `window.addEventListener('unhandledrejection', …)` receives promise rejections that nothing handled.

These are for **reporting**, not for UI. By the time they fire, you no longer know which component should show a message. Combined with React 19's `onUncaughtError` and `onCaughtError` root options ([[b4-error-reporting]]), they give you complete visibility.

## Common mistakes

- **`try` around a call without `await`.** The promise rejects after the `try` finished. Await inside the `try`, or attach `.catch`.
- **Forgetting the error path resets loading state.** A spinner that never stops is the most common symptom; set status on both success and failure (or in `finally`).
- **Treating `response.ok === false` as success.** Check it and throw or set error state.
- **Showing an error for aborted requests.** An `AbortError` you caused on purpose is not a failure.
- **Setting state after the component changed its input.** Abort or ignore stale responses in the effect cleanup.
- **Suspense without an error boundary.** A rejected `use()` promise or failed `lazy` import then unmounts the whole root.
- **Resetting a boundary without a new promise.** The same rejected promise throws again.

## Interview perspective

"Why doesn't an error boundary catch an error in `onClick` or after `await`?" — boundaries catch what is thrown while React renders or commits; handlers and async callbacks run later, outside that, and the UI is still consistent. Strong answers then describe the fix: `try`/`catch` around the awaited call, store the error in state, render it.

"How do you show a fetch failure?" — distinguish network failures, non-OK responses and aborts; store a status in state; offer retry; cancel stale requests.

"How do Suspense and error boundaries work together?" — Suspense shows the loading fallback while a promise is pending; a rejection is thrown during render and caught by the nearest error boundary, so put an error boundary around each Suspense region and reset it with a fresh promise. Follow-ups: React 19 transitions rethrowing action errors, and SSR's client-retry behaviour for errors inside Suspense.

```quiz
Q: `try { saveProfile(); } catch (e) { setError(e.message); }` runs in an `onClick`. `saveProfile` is `async` and rejects. What does the user see?
- [ ] The error message, because the `catch` runs
- [ ] The nearest error boundary's fallback
- [x] Nothing changes; the rejection is unhandled
> Without `await`, `saveProfile()` returns a pending promise and the `try` block finishes successfully. The later rejection is not observed by the `catch`, and error boundaries do not see event-handler or async errors, so it surfaces only as an `unhandledrejection`.
```

```quiz
Q: A component reads `use(promise)` inside `<Suspense>`, and the promise rejects. There is an error boundary outside the Suspense boundary. What is shown?
- [ ] The Suspense fallback, indefinitely
- [x] The error boundary's fallback
- [ ] The component renders with `undefined` data
> When the promise rejects, React re-renders the component and `use` throws the rejection reason during rendering. Suspense only handles pending promises; the thrown error goes to the nearest error boundary.
```

```quiz
Q: A user clicks "Try again" on that error fallback, which only clears the boundary's error state. The error appears again immediately. Why?
- [ ] Error boundaries cannot be reset once they catch
- [x] The component reads the same rejected promise, so `use` throws again
- [ ] Suspense caches errors for 30 seconds
> A settled promise never changes state. Recovery needs a new promise — for example, the reset handler starts a new request and passes the new promise down — and only then should the boundary clear its error.
```

## Practice

1. Build a comment form that handles network failure, a 422 validation response and success, each with distinct UI, and keeps the button usable after a failure.
2. Write a `useFetch(url)` Hook that returns `{ status, data, error, retry }`, aborts stale requests and ignores `AbortError`.
3. Convert that Hook's consumer to `use()` with Suspense and an error boundary, and implement retry with a new promise.
4. Add `error` and `unhandledrejection` listeners that log to the console, then find one error in your app that only they catch.

## Quick revision {#quick-revision}

- Boundaries see only render/commit errors; handlers, timers, promise callbacks and post-`await` code are invisible to them.
- `try` must surround the `await` (or use `.catch`); a `try` around an un-awaited call catches nothing async.
- Turn failures into state: one `status` value (`idle | pending | success | error`) plus `error`; set it on every path.
- `fetch` rejects only for network failures and aborts; check `res.ok`; `res.json()` can reject; ignore `AbortError`.
- Abort in effect cleanup to cancel stale requests.
- Local failures → inline error state; region-wide failures → rethrow into render (`setState(() => { throw e })` or `if (error) throw error`) so a boundary handles it.
- Suspense = waiting; error boundary = failing. Rejected `use()` promise or failed `lazy` throws during render → nearest error boundary. Put the error boundary around the Suspense region.
- Retry with a new promise; rejected promises and failed `lazy` imports stay failed.
- React 19: an async `startTransition` action that throws is rethrown to the nearest boundary; catch inside the action for inline errors.
- Global `error`/`unhandledrejection` listeners are for reporting, not UI.

## Key takeaways {#key-takeaways}

- An error that happens after React finished rendering is your responsibility: catch it where the async work completes.
- Store failures in state and render them, with a way to retry, so the UI never silently stalls.
- Distinguish network errors, HTTP error responses and deliberate aborts.
- Send an async error to a boundary only when the whole region is unusable, by rethrowing it during render.
- Suspense never shows errors; pair every Suspense region with an error boundary and retry with a fresh promise.
