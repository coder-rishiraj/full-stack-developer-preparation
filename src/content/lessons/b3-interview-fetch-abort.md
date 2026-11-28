---
summary: When several requests are in flight, their responses can arrive in any order, and the UI can end up showing an answer to a question the user no longer asked. You will learn how AbortController cancels fetches, how to prevent out-of-order responses from overwriting newer state, and how to combine timeouts and cancellation cleanly.
difficulty: intermediate
minutes: 40
objectives:
  - Explain why out-of-order responses cause race conditions in search boxes, tabs and React effects
  - Cancel a fetch with AbortController and handle the resulting AbortError correctly
  - Combine user cancellation and timeouts with AbortSignal.timeout and AbortSignal.any
  - Choose between aborting, ignoring stale responses and request deduplication for a given UI
  - Debug mistakes such as reusing an aborted controller or treating aborts as real errors
---

## Introduction

A user types "re" into a search box, then quickly types "react". The app sends two requests: one for "re", one for "react". Networks do not promise order. If the "re" request is slow — perhaps it matched more rows — its response arrives *after* the "react" response, and the app overwrites the correct results with results for "re". The input says "react"; the list shows something else.

That is a **race condition**: the outcome depends on the timing of events you do not control. It appears everywhere a UI starts asynchronous work in response to changing input — search-as-you-type, switching between tabs or detail pages, pagination, filters, and data loading in React effects.

There are two complementary tools. **Cancellation** with `AbortController` stops work you no longer need, freeing the network and the server. **Stale-response guards** make sure that, even if an old response does arrive, it cannot overwrite newer state. An interviewer asking about this topic wants to see that you know both, and when each is enough.

## Before you start

- **Promises and `async`/`await`** — how a rejected promise surfaces as a thrown error. See [[b1-promises]] and [[b1-async-await]].
- **The event loop** — why callbacks for responses run later and in arrival order. See [[b1-event-loop]].
- **`fetch` basics** — requests, responses and error handling. See [[b3-fetch]] and [[b3-fetch-error-handling]].

## The intuition

Imagine you call two restaurants for delivery, then change your mind and want only the second order. If you never cancel the first, two drivers come, and whoever arrives last is the meal on your table. Calling the first restaurant to cancel (**abort**) saves their effort and yours. But if they have already left, you also need a rule at the door: "I only accept order #2" (**ignore stale responses**). Cancellation saves work; the door rule guarantees correctness.

## Reproducing the race

The program below replaces `fetch` with a fake whose response time we control, so the race happens every time. It runs the naive version first, then a version that aborts the previous request.

```js title="search-race.js"
// A fake "fetch" whose responses arrive after different delays
function fakeSearch(query, delayMs, signal) {
  return new Promise((resolve, reject) => {
    const timer = setTimeout(() => resolve(`results for "${query}"`), delayMs);
    signal?.addEventListener('abort', () => {
      clearTimeout(timer);
      reject(signal.reason);
    });
  });
}

let shown = '';

async function naiveSearch(query, delay) {
  const result = await fakeSearch(query, delay);
  shown = result; // whichever response finishes LAST wins
  console.log('naive shows:', shown);
}

let controller = null;
async function safeSearch(query, delay) {
  controller?.abort();               // cancel the previous request
  controller = new AbortController();
  try {
    const result = await fakeSearch(query, delay, controller.signal);
    console.log('safe shows:', result);
  } catch (err) {
    if (err.name === 'AbortError') console.log(`aborted "${query}"`);
    else throw err;
  }
}

// The user types "re", then "react". The "re" request is slower.
naiveSearch('re', 300);
naiveSearch('react', 100);
setTimeout(() => {
  safeSearch('re', 300);
  safeSearch('react', 100);
}, 500);
```

```output
naive shows: results for "react"
naive shows: results for "re"
aborted "re"
safe shows: results for "react"
```

The first two lines show the bug: "react" arrives at 100 ms and is displayed, then "re" arrives at 300 ms and replaces it. In the safe version, starting the "react" search calls `abort()` on the previous controller. The fake request clears its timer and rejects with `signal.reason`, which is a `DOMException` named `AbortError`. The `catch` recognises that name and treats it as normal, not as a failure. Only "react" reaches the screen.

Real `fetch` behaves the same way: pass `{ signal }`, and aborting rejects the promise with an `AbortError`, whether the request is still connecting, waiting for headers, or streaming the body.

## AbortController and AbortSignal

An **`AbortController`** is an object with one job: to say "stop" to whoever is listening. It has a `signal` property (an **`AbortSignal`**) and an `abort(reason?)` method. You give the signal to the operation and keep the controller yourself.

```js title="fetch-with-abort.js"
const controller = new AbortController();

fetch('/api/search?q=react', { signal: controller.signal })
  .then((res) => res.json())
  .then((data) => console.log(data))
  .catch((err) => {
    if (err.name === 'AbortError') return; // we cancelled it on purpose
    console.error('real failure', err);
  });

// Later, when the result is no longer wanted:
controller.abort();
```

This fragment needs a page and a server, so it is shown without output. Several details matter:

- **One controller, one abort.** After `abort()`, `signal.aborted` is `true` forever. Calling `abort()` again does nothing, and passing an already-aborted signal to `fetch` rejects immediately. Create a new controller for each request.
- **The reason.** `abort()` without arguments sets `signal.reason` to an `AbortError` `DOMException`. `abort(someValue)` makes `fetch` reject with `someValue` instead, so `err.name === 'AbortError'` checks then fail. Check `signal.aborted` if you pass custom reasons.
- **Many listeners.** One signal can be passed to several fetches and to your own code (`signal.addEventListener('abort', …)`, `signal.throwIfAborted()`), cancelling a whole group at once.
- **What it cancels.** Aborting stops the browser from waiting for and reading the response. If the request already reached the server, the server may still complete the work. **Aborting is not a rollback**: a cancelled `POST /orders` may still have created the order. Make mutating endpoints idempotent if they may be retried or cancelled.

The same signal works with other APIs: `addEventListener(type, fn, { signal })` removes the listener on abort, and streams and many libraries accept signals. See [[b3-abort-signal]] and [[b3-abort-other-apis]].

## Timeouts and combining signals

`fetch` has no timeout option. Since 2022–2023, browsers and Node.js provide `AbortSignal.timeout(ms)`, which aborts with a `DOMException` named `TimeoutError` (not `AbortError`), so you can tell a timeout from a user cancel. `AbortSignal.any([...])` (Chrome 116, Firefox 124, Safari 17.4, Node.js 20.3) creates a signal that aborts when any input does, with that input's reason.

```js title="timeout-and-any.js"
async function slow(signal) {
  return new Promise((resolve, reject) => {
    const t = setTimeout(() => resolve('done'), 1000);
    signal.addEventListener('abort', () => { clearTimeout(t); reject(signal.reason); });
  });
}

const user = new AbortController();
const signal = AbortSignal.any([user.signal, AbortSignal.timeout(200)]);

async function main() {
  try {
    await slow(signal);
  } catch (err) {
    console.log(err.name, '-', err.message);
  }
}

const c = new AbortController();
c.abort();
console.log(c.signal.aborted, c.signal.reason.name);
c.abort(); // calling again does nothing
console.log('second abort is a no-op');

main();
```

```output
true AbortError
second abort is a no-op
TimeoutError - The operation was aborted due to timeout
```

The synchronous lines print first. The combined signal fires after 200 ms because the timeout wins, and the error is a `TimeoutError`. The exact message text is Node.js's; browsers word it differently, so branch on `err.name`, never on the message. See [[b3-abort-timeout]].

## Ignoring stale responses

Aborting is not always possible or enough. Some libraries do not accept a signal; some work happens after the fetch resolves (parsing, a second request); and if a response has already arrived and is queued, aborting is too late to matter. The universal guard is to check, *after* every `await`, that the result still belongs to the latest request. See [[b3-ignore-stale-responses]] and [[b3-stale-requests]].

```js title="latest-only.js"
let latestId = 0;

async function loadUser(id) {
  const requestId = ++latestId;
  const res = await fetch(`/api/users/${id}`);
  const user = await res.json();
  if (requestId !== latestId) return; // a newer request started; drop this one
  render(user);
}
```

Each call takes a ticket number. When its response arrives, it renders only if no newer call has started. This prevents wrong UI but does not save the network work, so production code combines it with aborting.

## Fetch cancellation in React

React effects are the most common place for this bug. When `userId` changes, the effect runs again, but the previous fetch is still in flight. The cleanup function is the natural place to abort:

```jsx title="UserProfile.jsx"
function UserProfile({ userId }) {
  const [user, setUser] = useState(null);
  const [error, setError] = useState(null);

  useEffect(() => {
    const controller = new AbortController();
    setUser(null);
    fetch(`/api/users/${userId}`, { signal: controller.signal })
      .then((res) => {
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return res.json();
      })
      .then(setUser)
      .catch((err) => {
        if (err.name !== 'AbortError') setError(err);
      });
    return () => controller.abort(); // runs before the next effect and on unmount
  }, [userId]);

  if (error) return <p>Failed: {error.message}</p>;
  return user ? <h2>{user.name}</h2> : <p>Loading…</p>;
}
```

This component needs a real `/api/users` endpoint, so it is not run here. React runs the cleanup before re-running the effect with the new `userId` and when the component unmounts, so each response is either the current one or aborted. In development, React 18 and 19 Strict Mode mount, clean up and re-mount every component once, so you will see one aborted request in the Network panel. That is expected and shows the cleanup works.

Data libraries such as TanStack Query and SWR solve the same problem for you: they key requests by parameters, pass an `AbortSignal` to your fetch function, deduplicate identical in-flight requests, and ignore results for keys that are no longer active.

## Choosing a strategy

| Situation | Technique | Why |
|---|---|---|
| Search as you type | Debounce + abort previous | Fewer requests; only the last matters |
| Switching tabs or detail pages | Abort in effect cleanup | Old page's data is useless |
| Many components need the same data | Deduplicate in a cache layer | One request, shared promise |
| Library without signal support | Request-ID / latest-only guard | Correctness without cancellation |
| Mutations (save, pay) | Disable while pending; idempotency key | Abort cannot undo server work |
| Slow or hung endpoint | `AbortSignal.timeout` with retry policy | Bounded wait |

**Debouncing** (waiting until typing pauses for, say, 250 ms) reduces how many requests start; it does not by itself fix ordering, because two requests can still overlap. Combine it with aborting.

## How it works internally

When you call `abort()`, the signal's `aborted` flag is set, its `reason` is stored, and its `abort` event fires synchronously to listeners. `fetch` registered such a listener when it started. Its handler terminates the underlying network fetch (closing the connection or HTTP/2 stream where possible), rejects the pending `fetch` promise, and errors the response body stream if the headers had already arrived — so an in-progress `res.json()` also rejects with `AbortError`. Your `catch` callback then runs as a microtask, like any promise rejection.

## Common mistakes

- **Treating aborts as errors.** Showing "Something went wrong" whenever the user types quickly. Check `err.name === 'AbortError'` (and `'TimeoutError'` separately).
- **Reusing one controller.** After the first `abort()`, every later fetch with that signal fails immediately. Create a new controller per request.
- **Aborting a mutation and assuming it did not happen.** The server may have committed it. Use idempotency keys and refetch state.
- **Debounce only.** Overlapping slow responses still race.
- **Guard placed before the last `await`.** The check must happen right before you update state, after all asynchronous steps.
- **Forgetting the body.** Aborting after headers arrive still rejects `res.json()`; wrap the whole chain in the same `try`.

## Interview perspective

**"Implement search-as-you-type without showing stale results."** Debounce input, keep the current `AbortController`, abort it before starting the next request, ignore `AbortError`, and optionally guard with a request ID. Mention that libraries like TanStack Query do this.

**"What does aborting a fetch actually stop?"** The client's wait and the transfer; not necessarily server-side work.

**"How do you add a timeout to `fetch`?"** `AbortSignal.timeout(ms)`, combined with a user signal via `AbortSignal.any`, and distinguish `TimeoutError` from `AbortError`.

> [!INTERVIEW] Name both layers
> Say "abort to save work, guard to guarantee correctness". Interviewers often follow up with a case where aborting is impossible, and the request-ID guard is the answer.

## Practice

1. Extend `search-race.js` so that `safeSearch` also ignores a response if `controller` has changed, and explain when that extra check would matter.
2. Write `fetchWithTimeout(url, { timeoutMs, signal })` that supports both caller cancellation and a timeout, and reports which one happened.
3. A "Save" button sends `POST /profile`. The user clicks it twice. Describe what can go wrong and how to prevent it without `AbortController`.

```quiz
Q: In a search box, the "re" request is slower than the "react" request. Without cancellation or guards, what does the UI show after both finish?
- [ ] Results for "react", because it was sent last
- [x] Results for "re", because its response arrived last and overwrote the state
- [ ] An error, because two requests overlapped
- [ ] Both result lists merged
> Responses are processed in arrival order, not send order. The last one to arrive writes the state, so the slower, older request wins.
```

```quiz
Q: You call `controller.abort()` on a `fetch` that already sent `POST /orders`. What is guaranteed?
- [ ] The server rolls back the order
- [ ] The request never reached the server
- [x] The client's `fetch` promise rejects with an AbortError; the server may or may not have processed the request
- [ ] The browser retries the request later
> Abort stops the client from waiting and reading. Whether the server already committed the work is unknown, so mutations need idempotency or a follow-up check.
```

```quiz
Q: Why should a React effect create a new AbortController inside the effect rather than once at module level?
- [ ] AbortController can only be created inside hooks
- [x] Once aborted, a signal stays aborted, so a shared controller would make every later fetch fail immediately
- [ ] Module-level code runs on the server
- [ ] A module-level controller cannot be passed to fetch
> Each request needs its own controller because aborting is permanent. The effect cleanup aborts that request's controller only.
```

## Quick revision {#quick-revision}

- Race condition: responses arrive out of order; the last to arrive overwrites newer state.
- `AbortController` → `signal` to `fetch`; `abort()` rejects with `AbortError` (also for in-progress body reads).
- New controller per request; abort is permanent and idempotent.
- `AbortSignal.timeout(ms)` → `TimeoutError`; `AbortSignal.any([...])` combines signals.
- Stale guard: request ID / latest-only check right before updating state.
- React: create controller in effect, abort in cleanup; Strict Mode shows one aborted request in development.
- Abort does not undo server work; protect mutations with idempotency.
- Debounce reduces requests but does not fix ordering.

## Key takeaways {#key-takeaways}

- Asynchronous responses can arrive in any order, so any UI that issues requests from changing input needs a race strategy.
- Cancel with `AbortController` to save network and server work, and treat `AbortError` as a normal outcome.
- Guard state updates with a latest-request check for correctness when cancellation is impossible or too late.
- Use `AbortSignal.timeout` and `AbortSignal.any` for timeouts instead of hand-rolled timers.
- Cancellation is client-side; mutating requests still need server-side safety.
