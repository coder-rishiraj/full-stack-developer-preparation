---
summary: Custom hooks can only run inside a component, so testing them needs a host. You will learn when to test a hook through a real component and when to test it directly with renderHook, how result.current, rerender and wrapper work, and what act does — why React needs it, when RTL already calls it for you, and how to read act warnings.
difficulty: intermediate
minutes: 45
objectives:
  - Decide whether a custom hook should be tested through a component or directly with renderHook
  - Use renderHook with initialProps, rerender, unmount and wrapper, and read result.current correctly
  - Explain what act does and why state updates outside it are not applied before assertions
  - Recognise when RTL wraps code in act automatically and when a test must call act itself
  - Diagnose and fix "not wrapped in act" warnings by awaiting the right async work
---

## Introduction

A **custom hook** is a function whose name starts with `use` and that calls other hooks — `useState`, `useEffect`, `useContext` — to package reusable stateful logic ([[b4-custom-hooks]]). Hooks follow the [[b4-rules-of-hooks|rules of hooks]]: they may only be called while React is rendering a function component. Call `useCounter()` from a test directly and React throws an "Invalid hook call" error, because no component is rendering.

So every hook test needs a **host component** that calls the hook. You can write one yourself — a small component that uses the hook and renders its output — or let React Testing Library's `renderHook` create a hidden one for you. This lesson teaches both, explains when each is the better choice, and then explains `act`, the React testing utility that both depend on.

Versions used: React 19.2, `@testing-library/react` 16.3 (where `renderHook` lives; the separate `@testing-library/react-hooks` package is deprecated and does not support React 18+), and Vitest 4.1 with jsdom. All examples were run.

## Before you start

- [[b4-custom-hooks]] — what custom hooks are and how they are written.
- [[b4-testing-library]] — `render`, `screen` and the `wrapper` option.
- [[b4-useeffect]] — effects and their cleanup, used by the timer and fetch examples.
- [[b4-state-update-batching]] — helpful for understanding why React applies updates later.

## The intuition

A hook is like an engine that only runs inside a car. To test the engine you can drive the real car (test through a component that uses it) or put the engine on a test stand that supplies fuel and reads the output (`renderHook`). The car test proves the engine works for its real purpose; the test stand is easier when the engine is a shared part used by many different cars.

`act` is the moment the mechanic waits for the engine to settle after pressing the accelerator, before reading the gauge. React does not apply state changes the instant you request them; `act` tells it "finish everything this caused, now".

## Choosing how to test a hook

Before reaching for `renderHook`, ask who uses the hook.

| The hook is… | Test it… | Why |
|---|---|---|
| Used by one component | Through that component, with `render` | The component's behaviour is what matters; the hook is an implementation detail of it |
| A reusable library hook (`useDebounce`, `useLocalStorage`, `usePagination`) used by many components | Directly with `renderHook` | Its return value and arguments are a public API for other developers |
| Complex logic with many edge cases | Extract the logic into a pure function or reducer and unit-test that; keep a few hook tests | Pure functions are simplest to test exhaustively |

The first row follows from [[b4-avoid-implementation-tests]]: if you later merge the hook back into the component or split it into two hooks, component tests survive and hook tests do not. The second row is the case `renderHook` exists for: the hook's return value *is* the behaviour, because developers are its users.

## renderHook {#b4-render-hook}

`renderHook` is a function from `@testing-library/react` that renders a tiny test component whose only job is to call your hook, and gives you the hook's latest return value. It lets you test a hook's public API — its arguments and what it returns — without writing a host component by hand.

```jsx title="useCounter.test.jsx"
import { useCallback, useState } from 'react';
import { renderHook, act } from '@testing-library/react';

function useCounter(initial = 0, { min = -Infinity } = {}) {
  const [count, setCount] = useState(initial);
  const increment = useCallback(() => setCount((c) => c + 1), []);
  const decrement = useCallback(() => setCount((c) => Math.max(min, c - 1)), [min]);
  return { count, increment, decrement };
}

test('starts at the initial value and increments', () => {
  const { result } = renderHook(() => useCounter(5));
  expect(result.current.count).toBe(5);

  act(() => result.current.increment());
  expect(result.current.count).toBe(6);
});

test('respects the minimum', () => {
  const { result } = renderHook(() => useCounter(1, { min: 0 }));
  act(() => {
    result.current.decrement();
    result.current.decrement();
  });
  expect(result.current.count).toBe(0);
});
```

```output
✓ useCounter.test.jsx > starts at the initial value and increments
✓ useCounter.test.jsx > respects the minimum
```

### What `renderHook` returns

`renderHook(callback, options)` calls `callback` during every render of its hidden component and returns:

- `result` — an object whose **`current`** property holds the callback's return value from the **most recent** render.
- `rerender(newProps)` — renders again, optionally passing new props to the callback.
- `unmount()` — unmounts the hidden component, running effect cleanups.

The key detail is `result.current`. After `act(() => result.current.increment())` triggers a re-render, `result.current` points to the *new* return value. If you had destructured early — `const { count } = result.current` — you would hold the old snapshot forever, exactly like a stale closure in a component ([[b4-stale-closures]]).

```jsx title="staleSnapshot.test.jsx"
import { useState } from 'react';
import { renderHook, act } from '@testing-library/react';

function useToggle() {
  const [on, setOn] = useState(false);
  return { on, toggle: () => setOn((v) => !v) };
}

test('destructuring result.current captures one render', () => {
  const { result } = renderHook(() => useToggle());
  const { on, toggle } = result.current; // snapshot of the first render

  act(() => toggle());

  expect(on).toBe(false);               // old snapshot, never updates
  expect(result.current.on).toBe(true); // latest render
});
```

```output
✓ staleSnapshot.test.jsx > destructuring result.current captures one render
```

Calling `toggle` from the old snapshot is fine here because it uses a functional update; read *values* from `result.current` after each action.

### Changing arguments with `initialProps` and `rerender`

Hooks react to their arguments. To test that, pass `initialProps` and read them in the callback; `rerender(newProps)` then renders with new arguments while keeping the hook's state — just as a parent re-rendering with new props would.

```jsx title="useDebouncedValue.test.jsx"
import { useEffect, useState } from 'react';
import { renderHook, act } from '@testing-library/react';

function useDebouncedValue(value, delay) {
  const [debounced, setDebounced] = useState(value);
  useEffect(() => {
    const id = setTimeout(() => setDebounced(value), delay);
    return () => clearTimeout(id);
  }, [value, delay]);
  return debounced;
}

afterEach(() => vi.useRealTimers());

test('updates only after the value stops changing for `delay` ms', () => {
  vi.useFakeTimers();
  const { result, rerender } = renderHook(
    ({ value }) => useDebouncedValue(value, 300),
    { initialProps: { value: 'a' } },
  );
  expect(result.current).toBe('a');

  rerender({ value: 'ab' });
  act(() => vi.advanceTimersByTime(200));
  rerender({ value: 'abc' });            // restarts the timer
  act(() => vi.advanceTimersByTime(200));
  expect(result.current).toBe('a');      // 300 ms of quiet has not passed yet

  act(() => vi.advanceTimersByTime(100));
  expect(result.current).toBe('abc');    // the intermediate 'ab' was skipped
});
```

```output
✓ useDebouncedValue.test.jsx > updates only after the value stops changing for `delay` ms
```

Follow the clock: the first `rerender` schedules a timer for 300 ms. After 200 ms the second `rerender` changes `value`, so the effect's cleanup clears that timer and schedules a new one. 200 ms later (400 ms total) the new timer still has 100 ms left, so the value is still `'a'`. Another 100 ms fires it with `'abc'`. Fake timers make this exact and instant; `vi.advanceTimersByTime` is inside `act` because the timer callback sets state.

### Hooks that need providers: `wrapper`

A hook that calls `useContext`, `useSelector` or `useNavigate` needs its provider. Pass `wrapper`, exactly as with `render`:

```jsx title="useCart.test.jsx"
import { createContext, useContext, useState } from 'react';
import { renderHook, act } from '@testing-library/react';

const CartContext = createContext(null);

function CartProvider({ children }) {
  const [items, setItems] = useState([]);
  const add = (item) => setItems((list) => [...list, item]);
  return <CartContext.Provider value={{ items, add }}>{children}</CartContext.Provider>;
}

function useCart() {
  const cart = useContext(CartContext);
  if (!cart) throw new Error('useCart must be used inside CartProvider');
  return { ...cart, count: cart.items.length };
}

test('useCart reads and updates the provider', () => {
  const { result } = renderHook(() => useCart(), { wrapper: CartProvider });
  act(() => result.current.add({ id: 1 }));
  expect(result.current.count).toBe(1);
});
```

```output
✓ useCart.test.jsx > useCart reads and updates the provider
```

### Async hooks

For hooks that fetch or wait, combine `renderHook` with `waitFor` from RTL:

```jsx title="useUser.test.jsx"
import { useEffect, useState } from 'react';
import { renderHook, waitFor } from '@testing-library/react';

function useUser(id) {
  const [state, setState] = useState({ loading: true, user: null });
  useEffect(() => {
    let ignore = false;
    fetch(`/api/users/${id}`)
      .then((res) => res.json())
      .then((user) => !ignore && setState({ loading: false, user }));
    return () => { ignore = true; };
  }, [id]);
  return state;
}

afterEach(() => vi.restoreAllMocks());

test('loads the user', async () => {
  vi.spyOn(globalThis, 'fetch').mockResolvedValue(Response.json({ id: 7, name: 'Ada' }));
  const { result } = renderHook(() => useUser(7));

  expect(result.current.loading).toBe(true);
  await waitFor(() => expect(result.current.loading).toBe(false));
  expect(result.current.user).toEqual({ id: 7, name: 'Ada' });
  expect(fetch).toHaveBeenCalledWith('/api/users/7');
});
```

```output
✓ useUser.test.jsx > loads the user
```

`waitFor` retries until the assertion passes and wraps each attempt in `act`, so React applies the state update from the resolved fetch. Mocking the network for hooks follows [[b4-mocking-api]].

### Limits of `renderHook`

`renderHook` renders nothing visible, so it cannot test anything that depends on DOM output — a ref attached to an element, focus management, a hook returning props to spread on an input. For those, write a small test component that uses the hook as real components do, render it, and test through the DOM.

## act {#b4-act}

`act` is a function provided by React (`import { act } from 'react'`, re-exported by RTL) that makes sure all the work caused by a piece of code — state updates, re-renders, effects — has been processed before your test continues. It is how tests see the same result a user would see after an interaction finishes.

### Why it is needed

In an app, React does not re-render synchronously when you call `setState`. It **schedules** the update and processes batches of updates later — after the current event handler, or on a later task — so that many updates become one render ([[b4-state-update-batching]]). Effects run after the browser paints. That is good for apps and confusing for tests: a test that calls `setState` and immediately checks the DOM would see the old output.

`act(callback)` changes that. While the callback runs, React queues the work; when the callback finishes, `act` flushes the queue — renders, commits to the DOM, and runs effects (including effects scheduled by those effects) — before returning. After `act` returns, the DOM and every hook value reflect the update.

```jsx title="actFlush.test.jsx"
import { useEffect, useState } from 'react';
import { createRoot } from 'react-dom/client';
import { act } from 'react';

function Clicker() {
  const [n, setN] = useState(0);
  useEffect(() => {
    document.title = `Clicked ${n}`;
  }, [n]);
  return <button onClick={() => setN(n + 1)}>Clicked {n}</button>;
}

test('act flushes render and effects before returning', async () => {
  globalThis.IS_REACT_ACT_ENVIRONMENT = true; // RTL sets this for you
  const container = document.createElement('div');
  document.body.appendChild(container);

  await act(async () => createRoot(container).render(<Clicker />));
  const button = container.querySelector('button');
  expect(button.textContent).toBe('Clicked 0');

  await act(async () => button.click());
  expect(button.textContent).toBe('Clicked 1');
  expect(document.title).toBe('Clicked 1'); // the effect has run too
});
```

```output
✓ actFlush.test.jsx > act flushes render and effects before returning
```

This test uses React directly, without RTL, to show what RTL hides. `IS_REACT_ACT_ENVIRONMENT` tells React it is running in a test, so it should warn when updates happen outside `act`.

### When RTL already calls `act`

You will rarely write `act` in component tests because RTL wraps its own APIs in it:

| API | Wrapped in `act`? |
|---|---|
| `render`, `rerender`, `unmount`, `renderHook` | Yes |
| `fireEvent.*` | Yes |
| `userEvent` interactions (via RTL's configuration) | Yes |
| `waitFor`, `findBy*`, `waitForElementToBeRemoved` | Yes, each check |
| Calling a function from `result.current` | **No** — wrap it |
| Advancing fake timers | **No** — wrap it |
| `store.dispatch`, emitting on a fake socket, resolving a deferred promise by hand | **No** — wrap it, or `await` a UI change with `findBy`/`waitFor` |

The rule: if the code that triggers a React update comes from your test rather than from an RTL helper, wrap it in `act` — or wait for its visible result with an async RTL utility.

### Sync and async `act`

`act(() => { ... })` handles synchronous work. When the callback is async, `await act(async () => { ... })` also waits for the promise and flushes updates that happen when it resolves. Not awaiting an async `act` produces a warning and leaves updates unapplied. Since React 18.3, `act` is exported from `react`. React 19 removed every other export of `react-dom/test-utils`; `act` remains there only as a deprecated re-export of `React.act`.

### Reading the warning

> Warning: An update to UserList inside a test was not wrapped in act(...).

This warning means a state update happened when React was not inside `act` — almost always **after** your test's last `await`, when a promise or timer the component started finally resolved. The update arrived while the test was not looking, so the test may have asserted against stale output, and the late update may leak into the next test.

The fix is rarely to add `act`. It is to **wait for the thing the component is doing**: if the component fetches and then shows data, `await screen.findByText(...)` for that data. If the test truly does not care about the final state, still wait for it to settle, or the component should cancel its work on unmount. Wrapping random lines in `act` until the warning disappears hides the real problem: the test ended before the UI did.

> [!WARNING] `await act(async () => {})` as a silencer
> An empty async `act` waits one microtask tick and can silence warnings by luck. It makes the test depend on timing. Replace it with a `findBy` or `waitFor` for the specific change.

## In real systems

Library teams (design systems, internal hook packages) test their hooks with `renderHook` because consumers depend on the hook's exact API. Application teams mostly test hooks through feature-level component tests and use `renderHook` for the few general-purpose hooks in a `shared/hooks` folder. Linting with `eslint-plugin-testing-library` flags unnecessary `act` wrapping around RTL calls.

## Trade-offs and alternatives

`renderHook` tests are concise and precise but couple tests to the hook's return shape; renaming `count` to `value` breaks them even when every component still works. Component tests survive such changes but need more setup. For logic-heavy hooks, moving the logic into a reducer function — testable with plain function calls — and keeping the hook thin often gives the best of both.

## Common mistakes

- **Calling a hook outside a component.** "Invalid hook call". Use `renderHook` or a host component.
- **Destructuring `result.current` once.** Values freeze at that render. Read `result.current` after each update.
- **Forgetting `act` around hook functions or timer advances.** The assertion sees the old value and React warns.
- **Wrapping `render` or `userEvent` in `act`.** Redundant; they already use it.
- **Silencing act warnings instead of awaiting the async result.** The test ends before the UI settles and may leak updates.
- **Importing from `@testing-library/react-hooks`.** It is deprecated and incompatible with React 18+; `renderHook` is in `@testing-library/react`.
- **Using `renderHook` for hooks that touch the DOM.** It renders nothing; use a test component.

## Interview perspective

"How do you test a custom hook?" — Prefer testing through the component that uses it; for reusable hooks use `renderHook`, read `result.current` after each `act`, use `initialProps`/`rerender` for changing arguments and `wrapper` for providers.

"What does `act` do?" — It batches and flushes React work — renders, DOM commits, effects — caused by the callback, so assertions see the settled UI. Mention that RTL wraps `render`, events and async utilities in it, and that warnings usually mean an async update arrived after the test stopped waiting.

A follow-up: "Why does React not update synchronously?" — Batching and scheduling for performance; tests need `act` to force the queue to drain at a known point.

## Practice

1. Write `useLocalStorage(key, initial)` and test that it reads an existing value, writes on update, and reacts to a `key` change via `rerender`.
2. Write `useInterval(callback, ms)` and test with fake timers that the callback fires three times in 3 s and stops after `unmount()`.
3. Take a test that prints "not wrapped in act" and fix it by awaiting the right UI change.

```quiz
Q: After `act(() => result.current.increment())`, which line reads the updated count?
- [ ] `count`, if it was destructured from `result.current` before the act
- [x] `result.current.count`
- [ ] `result.count`
- [ ] `rerender().count`
> `result.current` is reassigned on every render, so reading through it after the update gives the latest value. A value destructured earlier is a snapshot of an older render.
```

```quiz
Q: A test passes but prints "An update to Profile inside a test was not wrapped in act(...)". What is the most likely cause?
- [ ] `render` was not wrapped in `act`
- [x] An async update (for example a fetch resolving) happened after the test stopped awaiting
- [ ] `userEvent.click` was used instead of `fireEvent.click`
- [ ] The component uses `useState`
> RTL already wraps `render` and events. The warning signals an update React did not expect — typically a promise resolving after the test's last await. Await the visible result with `findBy` or `waitFor`.
```

```quiz
Q: Which situation needs an explicit `act` call in a test?
- [ ] `await user.click(button)`
- [ ] `render(<App />)`
- [x] `vi.advanceTimersByTime(500)` when a timer will set state
- [ ] `await screen.findByText('Done')`
> RTL wraps rendering, user events and async queries in `act`. Advancing fake timers is your own code triggering React updates, so it must be wrapped for the updates to be applied before the next assertion.
```

## Quick revision {#quick-revision}

- Hooks run only inside components; tests need a host component or `renderHook`.
- Test single-use hooks through their component; reusable hooks with `renderHook`; heavy logic as pure functions.
- `renderHook(cb, { initialProps, wrapper })` returns `result`, `rerender`, `unmount`; read `result.current` after each update.
- `@testing-library/react-hooks` is deprecated; use `@testing-library/react`.
- `act` (from `react`) flushes renders, commits and effects caused by its callback; `await act(async ...)` for async work.
- RTL wraps `render`, `renderHook`, events, userEvent and async utilities; wrap your own triggers (hook functions, timers, dispatches).
- "Not wrapped in act" usually means the test stopped waiting too early: await the visible result instead.

## Key takeaways {#key-takeaways}

- A hook's behaviour is either its component's behaviour (test the component) or its public API (test with `renderHook`).
- `result.current` is a live pointer to the latest render's return value, so never cache it.
- React applies updates asynchronously for performance; `act` forces them to finish at a predictable point in a test.
- RTL already uses `act` for its own helpers, so explicit `act` is for updates your test triggers directly.
- Treat act warnings as a sign that your test missed some async behaviour, not as noise to suppress.
