---
summary: Most real components wait for something — a network response, a timer, a lazy chunk. You will learn how React Testing Library waits for asynchronous UI with findBy and waitFor, how to test loading, error and empty states, and how to fake the network either by stubbing fetch or by intercepting requests with Mock Service Worker.
difficulty: intermediate
minutes: 55
objectives:
  - Explain why assertions on async UI fail without waiting and how findBy and waitFor retry
  - Use waitFor and waitForElementToBeRemoved correctly, including what belongs inside the callback
  - Write tests for loading, success, empty and error states of a data-fetching component
  - Mock API requests with a fetch stub and judge its limits
  - Describe how Mock Service Worker intercepts requests and set it up for a test suite
---

## Introduction

A component that fetches data renders at least twice: first with a loading indicator, then — some time later — with the data or an error. A test that renders it and immediately asserts on the data fails, because the response has not arrived yet. A test that asserts nothing about the later state passes while the real feature is broken.

Testing asynchronous UI needs three things. You need a way to **wait** until the UI reaches the state you expect, without guessing durations with `setTimeout`. You need a **fake network** so tests are fast, deterministic and never touch a real server. And you need to cover every **state** the user can see — loading, success, empty, error — because the unhappy paths are where production bugs hide.

This lesson covers all three, building on [[b4-testing-library]]. Examples were run with `@testing-library/react` 16.3, `@testing-library/user-event` 14.6, React 19.2 and Vitest 4.1 (jsdom environment, `globals: true`, jest-dom matchers loaded in a setup file). Mock Service Worker examples target MSW 2.x and were not run here because the package is not installed in this project.

## Before you start

- [[b4-testing-library]] — `render`, `screen`, query variants and `userEvent`.
- [[b4-fetching-in-effects]] and [[b4-data-loading-error-states]] — how components fetch data and represent loading and errors.
- The JavaScript event loop and promises, from [[b3-event-timing]] — helpful for understanding why a response arrives "later" even when the fake resolves instantly.

## The intuition

Think of waiting for a parcel. You could sit by the door for exactly ten minutes and then check — too short and you miss it, too long and you waste time. Or you could glance out of the window every few seconds and stop the moment it arrives, giving up after a deadline. RTL's async utilities do the second thing: they **poll** the DOM until a condition holds or a timeout passes. Tests run as fast as the UI allows and fail with a clear message when it never gets there.

Even a fake response that resolves immediately arrives "later" from the test's point of view: promise callbacks run as microtasks after the current code, and React then has to re-render. So you wait even when nothing is slow.

## waitFor {#b4-wait-for}

`waitFor(callback, options)` repeatedly calls `callback` until it **stops throwing**, then resolves with its return value. If the callback still throws when the timeout expires, `waitFor` rejects with the last error. It is the general-purpose waiting tool; `findBy` queries are `waitFor` wrapped around a `getBy` query.

```jsx title="waitFor.test.jsx"
import { useState } from 'react';
import { render, screen, waitFor, waitForElementToBeRemoved } from '@testing-library/react';
import userEvent from '@testing-library/user-event';

function SaveButton({ save }) {
  const [status, setStatus] = useState('idle');
  async function handleClick() {
    setStatus('saving');
    await save();
    setStatus('saved');
  }
  return (
    <>
      <button onClick={handleClick}>Save</button>
      {status === 'saving' && <p>Saving…</p>}
      {status === 'saved' && <p role="status">All changes saved</p>}
    </>
  );
}

test('waitFor retries until the assertion passes', async () => {
  const save = vi.fn(() => new Promise((resolve) => setTimeout(resolve, 100)));
  const user = userEvent.setup();
  render(<SaveButton save={save} />);

  await user.click(screen.getByRole('button', { name: 'Save' }));
  expect(screen.getByText('Saving…')).toBeInTheDocument();

  await waitForElementToBeRemoved(() => screen.queryByText('Saving…'));
  await waitFor(() => expect(save).toHaveBeenCalledTimes(1));
  expect(screen.getByRole('status')).toHaveTextContent('All changes saved');
});
```

```output
✓ waitFor.test.jsx > waitFor retries until the assertion passes
```

After the click, the handler has set `saving` and is awaiting `save()`. "Saving…" is on screen synchronously, so `getByText` is right. `waitForElementToBeRemoved` waits for the element to disappear — it requires the element to exist when called, otherwise it throws, which protects against tests that wait for something that was never there. Once it is gone, the status message is already rendered, so a plain `getByRole` works.

### How `waitFor` checks

`waitFor` runs the callback immediately, then again every `interval` (default **50 ms**) and also whenever a `MutationObserver` sees the DOM change, until `timeout` (default **1000 ms**). Each check is wrapped so React state updates flush between attempts. Both defaults can be changed per call — `waitFor(cb, { timeout: 3000 })` — or globally with `configure({ asyncUtilTimeout: 3000 })`.

### Rules for the callback

The callback may run dozens of times, so what you put inside matters.

1. **Put one assertion in it.** If you write two and the first passes while the second fails, the timeout error shows only the second; worse, the first may have passed for a moment and then become false. Assert the thing that signals "ready" inside `waitFor`, then make the remaining assertions after it.
2. **No side effects.** Never click, type or call functions with effects inside `waitFor` — they would run repeatedly. Interactions belong before it.
3. **It must be able to throw.** `waitFor(() => screen.queryByText('Done'))` resolves immediately, because `queryBy` returns `null` instead of throwing. Use an `expect` or a `getBy`.
4. **Prefer `findBy` for "wait for an element".** `await screen.findByRole('status')` says the same as `await waitFor(() => screen.getByRole('status'))` and reads better. Keep `waitFor` for non-element conditions: a mock was called, an element's attribute changed, a count reached a value.

> [!MISTAKE] An empty waitFor
> `await waitFor(() => {})` passes on the first check and waits for nothing. People write it to silence `act` warnings. Instead, wait for the specific UI change that ends the async work.

### Fake timers

When code waits on long timers — a 5-second toast, a 300 ms debounce — real waiting slows tests. **Fake timers** replace `setTimeout`, `setInterval` and `Date` with versions you advance manually.

```jsx title="debounce.test.jsx"
import { useEffect, useState } from 'react';
import { render, screen, act } from '@testing-library/react';
import userEvent from '@testing-library/user-event';

function Search({ onSearch }) {
  const [text, setText] = useState('');
  useEffect(() => {
    if (!text) return;
    const id = setTimeout(() => onSearch(text), 300);
    return () => clearTimeout(id);
  }, [text, onSearch]);
  return <input aria-label="Search" value={text} onChange={(e) => setText(e.target.value)} />;
}

afterEach(() => vi.useRealTimers());

test('searches once, 300 ms after typing stops', async () => {
  vi.useFakeTimers({ shouldAdvanceTime: true });
  const onSearch = vi.fn();
  const user = userEvent.setup({ advanceTimers: vi.advanceTimersByTime });
  render(<Search onSearch={onSearch} />);

  await user.type(screen.getByRole('textbox', { name: 'Search' }), 'react');
  expect(onSearch).not.toHaveBeenCalled();

  act(() => vi.advanceTimersByTime(300));
  expect(onSearch).toHaveBeenCalledTimes(1);
  expect(onSearch).toHaveBeenCalledWith('react');
});
```

```output
✓ debounce.test.jsx > searches once, 300 ms after typing stops
```

Three details make this work. `shouldAdvanceTime: true` lets the fake clock also tick with real time; without it this test hangs, because RTL's wrapper around each user-event action waits on a zero-delay `setTimeout`, and it only knows how to advance Jest's fake timers, not Vitest's. Typing takes a few real milliseconds, far below 300, so the debounce has not fired when the first assertion runs. `userEvent.setup({ advanceTimers })` lets user-event's own small delays advance the fake clock instead of hanging. And `vi.advanceTimersByTime` is wrapped in `act` because the timer callback runs component code; `act` makes sure any resulting state update is applied before the assertion. Resetting to real timers in `afterEach` stops fake time leaking into the next test. RTL's `waitFor` and `findBy` detect Jest's fake timers and advance them while polling; with Vitest they do not, so advance the clock explicitly as shown.

## Testing Loading & Error States {#b4-test-loading-errors}

Every data-fetching component has several user-visible states, and each one deserves a test: the **loading** state while the request is in flight, the **success** state with data, the **empty** state when the request succeeds with no results, and the **error** state when it fails — including network failures and HTTP error statuses, which `fetch` does not treat as failures by itself.

Here is a component that loads a user list, and a test per state. The network is stubbed by replacing `globalThis.fetch` with a mock; the next section discusses that technique.

```jsx title="UserList.test.jsx"
import { useEffect, useState } from 'react';
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';

function UserList() {
  const [state, setState] = useState({ status: 'loading' });
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    let ignore = false;
    setState({ status: 'loading' });
    fetch('/api/users')
      .then((res) => {
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return res.json();
      })
      .then((users) => !ignore && setState({ status: 'success', users }))
      .catch((error) => !ignore && setState({ status: 'error', error }));
    return () => { ignore = true; };
  }, [attempt]);

  if (state.status === 'loading') return <p role="status">Loading users…</p>;
  if (state.status === 'error') {
    return (
      <div role="alert">
        Could not load users.
        <button onClick={() => setAttempt((a) => a + 1)}>Retry</button>
      </div>
    );
  }
  if (state.users.length === 0) return <p>No users yet.</p>;
  return <ul>{state.users.map((u) => <li key={u.id}>{u.name}</li>)}</ul>;
}

const json = (body, status = 200) =>
  new Response(JSON.stringify(body), {
    status, headers: { 'Content-Type': 'application/json' },
  });

afterEach(() => vi.restoreAllMocks());

test('shows loading, then the users', async () => {
  vi.spyOn(globalThis, 'fetch').mockResolvedValue(json([{ id: 1, name: 'Ada' }]));
  render(<UserList />);

  expect(screen.getByRole('status')).toHaveTextContent('Loading users…');
  expect(await screen.findByRole('listitem')).toHaveTextContent('Ada');
  expect(screen.queryByRole('status')).not.toBeInTheDocument();
  expect(fetch).toHaveBeenCalledWith('/api/users');
});

test('shows the empty state', async () => {
  vi.spyOn(globalThis, 'fetch').mockResolvedValue(json([]));
  render(<UserList />);
  expect(await screen.findByText('No users yet.')).toBeInTheDocument();
});

test('shows an error for a 500 and recovers on retry', async () => {
  vi.spyOn(globalThis, 'fetch')
    .mockResolvedValueOnce(json({ message: 'boom' }, 500))
    .mockResolvedValueOnce(json([{ id: 2, name: 'Grace' }]));
  const user = userEvent.setup();
  render(<UserList />);

  expect(await screen.findByRole('alert')).toHaveTextContent('Could not load users.');
  await user.click(screen.getByRole('button', { name: 'Retry' }));
  expect(await screen.findByText('Grace')).toBeInTheDocument();
  expect(fetch).toHaveBeenCalledTimes(2);
});

test('shows an error when the network fails', async () => {
  vi.spyOn(globalThis, 'fetch').mockRejectedValue(new TypeError('Failed to fetch'));
  render(<UserList />);
  expect(await screen.findByRole('alert')).toBeInTheDocument();
});
```

```output
✓ UserList.test.jsx > shows loading, then the users
✓ UserList.test.jsx > shows the empty state
✓ UserList.test.jsx > shows an error for a 500 and recovers on retry
✓ UserList.test.jsx > shows an error when the network fails
```

### Walking through the states

**Loading.** Right after `render`, the effect has started the request but the mocked promise has not delivered its result to the component, so the loading text is present. Asserting it synchronously with `getByRole` is correct — and important: if a refactor removed the loading indicator, this line would catch it. Then `findByRole('listitem')` waits for the data.

**Empty.** A successful response with an empty array is a different screen. Teams often forget it, and users then see a blank area.

**HTTP error.** `fetch` resolves (does not reject) for a 500 response; only `res.ok` tells you it failed. The test returns a real `Response` with status 500 so the component's `res.ok` check is exercised. `mockResolvedValueOnce` queues one response per call, so the retry gets the success.

**Network error.** When the network is down, `fetch` rejects with a `TypeError`. `mockRejectedValue` simulates that.

### Testing a loading state that disappears too fast

If you need the loading state to stay visible while you make several assertions, give the fake a promise you resolve yourself:

```js title="deferred.js"
let resolveFetch;
const pending = new Promise((resolve) => { resolveFetch = resolve; });
// In the test: vi.spyOn(globalThis, 'fetch').mockReturnValue(pending);
// ...assert on the loading UI...
// then: resolveFetch(new Response('[]')); and await the next state.
console.log(typeof resolveFetch);
```

```output
function
```

### Error boundaries and Suspense

Components that throw during render are caught by an error boundary ([[b4-error-boundaries]]); test by rendering the component inside the boundary and asserting the fallback UI appears. React logs caught errors to `console.error`, so tests often silence it with `vi.spyOn(console, 'error').mockImplementation(() => {})` for that one test. Components that suspend — `lazy`, `use(promise)`, Suspense-enabled data libraries — show the nearest `<Suspense>` fallback first; assert the fallback with `getBy`, then `findBy` the content.

## Mocking API Requests {#b4-mocking-api}

Mocking an API request means replacing the real network call in a test with a fake that returns a response you control. Tests need this because real requests are slow, depend on servers and data that change, cannot easily produce edge cases (a 503, an empty list, a malformed body), and may have side effects such as creating records.

There are three common places to cut the connection, from furthest to closest to your component:

| Where you mock | How | What still runs | Trade-off |
|---|---|---|---|
| The network | MSW intercepts requests | Your fetch code, URL building, headers, parsing, error handling | Most realistic; needs setup |
| `fetch` itself | `vi.spyOn(globalThis, 'fetch')` | Everything above `fetch` | Easy; tied to `fetch` — breaks if you switch to axios |
| Your API module | `vi.mock('./api')` returning fake functions | Only the component | Fastest; skips URL, parsing and error logic entirely |

### Stubbing `fetch`

The previous section used this approach. `vi.spyOn(globalThis, 'fetch')` replaces the global function with a mock that records calls, and `mockResolvedValue` makes every call resolve with the given value. Returning a real `Response` object (available globally in Node 18+) is better than a hand-made `{ json: () => ... }` object, because your code then calls the real `ok`, `status` and `json()` implementations. `vi.restoreAllMocks()` in `afterEach` puts the real `fetch` back.

Its weakness is that it **matches nothing**: every call gets the same answer regardless of URL or method, unless you write `mockImplementation((url) => ...)` routing logic yourself. A test can pass while the component requests the wrong URL. Asserting `expect(fetch).toHaveBeenCalledWith('/api/users')` helps, but the assertion is about the call, not the behaviour the user sees, and it breaks if you add a harmless query parameter.

### Mocking your own API module

`vi.mock('./api', () => ({ getUsers: vi.fn() }))` replaces a whole module. It is quick and makes the component test independent of HTTP — but the code that builds the request, checks `res.ok` and parses JSON is never exercised by any component test. Use it when the module is genuinely a boundary you test separately, or when the component under test is far from the data layer.

### Principles

- **Mock as far from the component as practical.** The more of your real code runs, the more bugs the test can catch. That is the argument for MSW.
- **Fake responses should look like real ones.** Use the real response shape — ideally typed or generated from the API schema — so a backend change shows up as a type error or failing test.
- **Fail loudly on unexpected requests.** A request with no handler should fail the test, not hang or silently return `undefined`.
- **Reset between tests.** Mocks that leak from one test to another create order-dependent failures.

## MSW Concepts {#b4-msw}

**Mock Service Worker (MSW)** is a library that intercepts network requests at the network layer and answers them with responses you define in **request handlers**. Your application code calls `fetch` or axios exactly as in production; MSW catches the outgoing request before it leaves the process and returns your mocked response. Because the interception is below your code, the same handlers work in unit tests, in Storybook and in the browser during development.

The examples below use the MSW 2.x API (`http`, `HttpResponse`). Version 1 used `rest` and `res(ctx.json(...))`, which you will still see in older articles. They were not run in this project.

### How interception works

In the **browser**, MSW registers a real **Service Worker** — a script the browser runs between the page and the network. Every `fetch` from the page passes through it; the worker forwards the request to MSW's code in the page, which checks the handlers and returns a mocked response or lets the request continue to the real network. Requests show up in the DevTools Network tab as normal.

In **Node** (Vitest, Jest), there are no service workers. `setupServer` from `msw/node` instead patches Node's request modules — `http`, `https` and the global `fetch` — using the `@mswjs/interceptors` package, so requests made in tests are intercepted inside the same process.

```mermaid title="Where MSW intercepts a request in tests"
sequenceDiagram
  participant C as Component
  participant F as fetch / axios
  participant M as MSW interceptor
  participant H as Request handlers
  C->>F: fetch("/api/users")
  F->>M: outgoing request
  M->>H: find handler for GET /api/users
  H-->>M: HttpResponse.json([...])
  M-->>F: mocked Response
  F-->>C: res.json() resolves
```

### Handlers

A handler pairs a method and URL pattern with a **resolver** function that returns a response:

```js title="src/mocks/handlers.js"
import { http, HttpResponse } from 'msw';

export const handlers = [
  http.get('/api/users', () => {
    return HttpResponse.json([{ id: 1, name: 'Ada' }]);
  }),

  http.get('/api/users/:id', ({ params }) => {
    if (params.id === '404') {
      return HttpResponse.json({ message: 'Not found' }, { status: 404 });
    }
    return HttpResponse.json({ id: Number(params.id), name: 'Ada' });
  }),

  http.post('/api/users', async ({ request }) => {
    const body = await request.json();
    return HttpResponse.json({ id: 3, ...body }, { status: 201 });
  }),
];
```

The resolver receives the real `Request` object (`request`), URL path parameters (`params`) and cookies. It returns a standard `Response`; `HttpResponse` is a subclass with helpers such as `.json()` and `.text()`. `HttpResponse.error()` simulates a network failure, so `fetch` rejects.

In Node, relative URLs like `/api/users` match because jsdom gives requests a base URL (`http://localhost` by default); in a plain Node environment use absolute URLs.

### Wiring it into a test suite

```js title="test/setup.js"
import '@testing-library/jest-dom/vitest';
import { setupServer } from 'msw/node';
import { handlers } from '../src/mocks/handlers';

export const server = setupServer(...handlers);

// Fail the test if code requests a URL with no handler.
beforeAll(() => server.listen({ onUnhandledRequest: 'error' }));
// Remove per-test overrides so tests stay independent.
afterEach(() => server.resetHandlers());
afterAll(() => server.close());
```

The three lifecycle calls matter. `listen` starts interception; `onUnhandledRequest: 'error'` turns a forgotten handler into a test failure instead of a real network call. `resetHandlers` removes handlers added during a test, restoring the defaults. `close` stops interception.

### Overriding per test

The default handlers describe the happy path. A test that needs an error prepends a handler with `server.use`, which takes priority until `resetHandlers` runs:

```jsx title="UserList.msw.test.jsx"
// not run: MSW is not installed in this project
import { http, HttpResponse } from 'msw';
import { render, screen } from '@testing-library/react';
import { server } from '../test/setup';
import { UserList } from './UserList';

test('shows users from the default handler', async () => {
  render(<UserList />);
  expect(await screen.findByText('Ada')).toBeInTheDocument();
});

test('shows an error when the server fails', async () => {
  server.use(
    http.get('/api/users', () => HttpResponse.json({ message: 'boom' }, { status: 500 })),
  );
  render(<UserList />);
  expect(await screen.findByRole('alert')).toHaveTextContent('Could not load users.');
});

test('shows an error when the network is down', async () => {
  server.use(http.get('/api/users', () => HttpResponse.error()));
  render(<UserList />);
  expect(await screen.findByRole('alert')).toBeInTheDocument();
});
```

Compare this with the `fetch` stub: the component's real URL is matched (a typo in the URL now fails with an unhandled-request error), and switching from `fetch` to axios changes nothing in the tests.

### Asserting on what was sent

Prefer asserting the **result** of a request (the UI after a successful POST) over the request itself. When the request body matters — a form must send the right payload — capture it in the handler:

```js title="capture.js"
// Fragment for a test body; `server`, `http` and `HttpResponse` come from the setup above.
let sent;
server.use(
  http.post('/api/users', async ({ request }) => {
    sent = await request.json();
    return HttpResponse.json({ id: 3, ...sent }, { status: 201 });
  }),
);
// ...fill and submit the form, wait for the success message...
// expect(sent).toEqual({ name: 'Grace', role: 'admin' });
```

Other MSW features worth knowing: `delay()` adds latency to test loading states, `http.all` matches any method, `{ once: true }` makes a handler answer only one request, and `graphql.query('GetUser', ...)` handles GraphQL operations by name.

## In real systems

Teams typically keep one `handlers` file per API area, generated or typed from an OpenAPI schema, and reuse it in three places: Vitest/Jest component tests, Storybook stories (so loading and error stories render without a backend), and local development before the backend endpoint exists. Data libraries such as TanStack Query need one extra step in tests: create a fresh `QueryClient` per test with `retry: false`, otherwise error tests wait through three automatic retries and cached data leaks between tests.

## Trade-offs and alternatives

MSW gives the most realistic component tests and reuse across tools, at the cost of setup and a dependency. Stubbing `fetch` is fine for a small project or a single test. Mocking your API module is fastest but tests the least. For end-to-end tests, Playwright's `page.route` and Cypress's `cy.intercept` offer similar interception inside a real browser ([[b4-e2e-testing]]).

Real-time sleeps (`await new Promise(r => setTimeout(r, 500))`) are never the answer: they make tests slow when the guess is too long and flaky when it is too short.

## Common mistakes

- **Asserting immediately after render.** The data is not there yet. Use `findBy` for appearing content.
- **`waitFor` with a `queryBy` callback.** It never throws, so it never waits.
- **Side effects inside `waitFor`.** A click inside it may run many times.
- **Mocking `fetch` with a plain object.** `{ json: () => data }` has no `ok` or `status`, so error handling is untested. Return `new Response(...)` or use MSW.
- **Forgetting to reset mocks.** Leaked `mockResolvedValueOnce` queues or `server.use` overrides make tests depend on order.
- **Not testing errors.** If no test returns a 500, nobody knows what users see during an outage.
- **Leaving query-library retries on.** Error tests time out because the library retries before showing the error.

## Interview perspective

"How do you test a component that fetches data?" — Mock the network (MSW preferred, explaining why: real fetch code runs, URLs are matched), render, assert the loading state synchronously, `await findBy` for the data, and write separate tests for empty, HTTP error and network failure.

"What is the difference between `findBy` and `waitFor`?" — `findBy` is `waitFor` plus a `getBy` query; use `findBy` to wait for an element and `waitFor` for other conditions. Mention polling interval, the 1000 ms default timeout, and the one-assertion, no-side-effects rules.

"Why not mock axios or your API module?" — It skips code that can break (URL, headers, parsing, `res.ok` checks) and couples the test to the HTTP client you chose.

## Practice

1. Add a test for `UserList` that keeps the request pending with a deferred promise and asserts that the Retry button is not shown during loading.
2. Write a search component with a 300 ms debounce that fetches results; test with fake timers that typing quickly sends one request.
3. Sketch MSW handlers for `GET /api/todos` and `POST /api/todos`, and a test that adds a todo and sees it in the list.

```quiz
Q: Why does `await waitFor(() => screen.queryByText('Done'))` not wait for "Done" to appear?
- [ ] `waitFor` only works with `findBy`
- [x] `queryBy` returns `null` instead of throwing, so the callback succeeds on the first try
- [ ] `waitFor` needs a timeout option to start polling
- [ ] `queryByText` is asynchronous
> `waitFor` retries only while the callback throws. Returning `null` counts as success. Use `getByText` or an `expect(...)` inside the callback, or `findByText`.
```

```quiz
Q: A component checks `if (!res.ok) throw ...`. Which fake best tests its 500-error path?
- [ ] `fetch.mockRejectedValue(new Error('500'))`
- [x] A fake that resolves with a real `Response` whose status is 500
- [ ] `fetch.mockResolvedValue({ json: () => ({ error: true }) })`
- [ ] Returning `undefined` from the fetch mock
> `fetch` resolves for HTTP errors; only a response with `ok === false` exercises the `res.ok` branch. A rejection simulates a network failure, a different path, and a plain object lacks `ok` entirely.
```

```quiz
Q: What does `onUnhandledRequest: 'error'` in `server.listen` protect against?
- [ ] Handlers that return errors
- [ ] Tests that run too slowly
- [x] Requests the tests did not anticipate silently reaching the real network or going unnoticed
- [ ] Service Worker registration failing in Node
> With this option, any request without a matching handler fails the test, so a wrong URL or a forgotten endpoint is caught. In Node MSW does not use a service worker at all.
```

## Quick revision {#quick-revision}

- Async UI must be awaited; even instant fakes resolve in a later microtask and need a re-render.
- `findBy` = `waitFor` + `getBy`; `waitFor` polls every 50 ms and on DOM mutations, 1000 ms timeout.
- `waitFor` rules: one assertion, no side effects, callback must throw when not ready.
- `waitForElementToBeRemoved` requires the element to exist first.
- Fake timers: `vi.useFakeTimers()`, `userEvent.setup({ advanceTimers: vi.advanceTimersByTime })`, advance inside `act`, restore after.
- Test loading (sync `getBy`), success, empty, HTTP error (`Response` with status) and network error (rejection).
- Mock levels: network (MSW) > `fetch` stub > API module; further out = more real code tested.
- MSW 2: `http.get(url, resolver)`, `HttpResponse.json(body, { status })`, `HttpResponse.error()`; `setupServer` in Node, Service Worker in browser; `listen({ onUnhandledRequest: 'error' })`, `resetHandlers`, `close`; `server.use` per-test overrides.

## Key takeaways {#key-takeaways}

- Never guess durations; let `findBy` and `waitFor` poll for the state you expect.
- Each visible state of an async component — loading, success, empty, error — is a separate behaviour that needs its own test.
- `fetch` treats HTTP errors as successful responses, so fake real `Response` objects to test error handling honestly.
- Mocking at the network level with MSW runs your real request code and matches real URLs, making tests both more realistic and independent of your HTTP client.
- Reset mocks and handlers between tests so every test stands alone.
