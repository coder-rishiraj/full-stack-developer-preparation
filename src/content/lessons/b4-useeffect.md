---
summary: "`useEffect` lets a component keep something outside React — a connection, a timer, a browser API, a non-React widget — in sync with its props and state. You will learn exactly when effects run and clean up, how dependency arrays decide re-runs, how to avoid stale closures, infinite loops and fetch race conditions, and, just as important, when an effect is the wrong tool."
difficulty: intermediate
minutes: 90
objectives:
  - Trace the order of render, commit, cleanup and setup for mount, update and unmount, including Strict Mode's extra cycle
  - Write correct dependency arrays and fix effects that re-run too often or read stale values
  - Write cleanup functions for subscriptions, timers, listeners and requests, and prevent fetch race conditions
  - Diagnose and fix infinite effect loops
  - Decide whether logic belongs in an effect, an event handler, or plain render code, and use `useEffectEvent` for non-reactive logic
---

## Introduction

A React component's job is to turn props and state into UI, and React insists that this work be **pure**: given the same inputs, a render returns the same JSX and changes nothing else ([[b4-pure-rendering]]). But real components need to touch things outside React. A chat room must open a connection to a server. A clock must start a timer. A map component must create a map with a third-party library and move it when the coordinates change. None of that can happen *during* rendering — React may render a component several times, throw a render away, or render it without ever showing it.

**`useEffect`** is the hook for this. It lets you describe a side effect that should run **after** React has updated the screen, and how to undo it:

```jsx title="DocumentTitle.jsx"
function App() {
  const [count, setCount] = useState(0);

  useEffect(() => {
    document.title = `You clicked ${count} times`;
  }, [count]);

  return <button onClick={() => setCount(count + 1)}>Click ({count})</button>;
}
```

After each render in which `count` changed, React runs the function and the browser tab's title follows the counter. The component describes *what the outside world should look like* for the current state, and React does the bookkeeping of when to apply it.

Effects are also the most misused feature in React. Many effects in real codebases should not exist: they copy props into state, chain one state update into another, or react to a click that a click handler could have handled directly. Those effects make code slower and buggier. This lesson therefore teaches both halves: how effects work precisely, and when not to write one.

## Before you start

- **State and snapshots** — each render sees fixed values of props and state. See [[b4-state]] and [[b4-state-snapshots]].
- **Render and commit** — React first calls components (render), then updates the DOM (commit). See [[b4-rendering-lifecycle]].
- **Closures** — a function remembers the variables of the scope it was created in. See [[b1-closures]].
- **The hooks model** — hooks are called at the top level, in the same order every render. See [[b4-hooks-model]].
- **Promises and `fetch`** — used in the data examples. See [[b3-fetch]] and [[b3-abort-controller]].

## The intuition: synchronise, do not schedule

Class components taught developers to think in **lifecycle events**: "when the component mounts, do X; when it updates, do Y; when it unmounts, do Z". Effects ask a different question: **what external thing should be true while this component shows these props and state?**

Take a chat room component. Its effect says: "while I am showing room `roomId`, be connected to room `roomId`." That single sentence covers every case. When the component appears, connect. When `roomId` changes from `general` to `random`, disconnect from `general` and connect to `random`. When the component disappears, disconnect. You write the *connect* (setup) and the *disconnect* (cleanup), plus the list of values the connection depends on; React works out when to call them.

A useful picture is a thermostat rather than an alarm clock. An alarm clock fires at a moment. A thermostat continuously keeps the room at the target; when the target changes, it adjusts. Effects are thermostats: each time the relevant inputs change, React stops the old synchronisation and starts a new one for the new inputs.

## The anatomy of an effect

```js
useEffect(setup, dependencies?)
```

- **`setup`** is a function containing the effect's logic. It may return a **cleanup** function. It must not be `async` itself (an async function returns a promise, and React expects either nothing or a cleanup function).
- **`dependencies`** is an optional array of every reactive value the setup reads. React compares it with the previous render's array to decide whether to re-run.

```jsx title="ChatRoom.jsx"
function createConnection(roomId) {
  // A stand-in for a real WebSocket client.
  return {
    connect: () => console.log(`connected to ${roomId}`),
    disconnect: () => console.log(`disconnected from ${roomId}`),
  };
}

function ChatRoom({ roomId }) {
  useEffect(() => {
    const connection = createConnection(roomId);
    connection.connect();
    return () => connection.disconnect();
  }, [roomId]);

  return <h2>Welcome to {roomId}</h2>;
}

function App() {
  const [roomId, setRoomId] = useState('general');
  const [show, setShow] = useState(true);
  return (
    <>
      <button onClick={() => setRoomId(roomId === 'general' ? 'random' : 'general')}>
        Switch room
      </button>
      <button onClick={() => setShow(!show)}>{show ? 'Close chat' : 'Open chat'}</button>
      {show && <ChatRoom roomId={roomId} />}
    </>
  );
}
```

```output
connected to general
```

Click "Switch room" and the console adds `disconnected from general` then `connected to random`. Click "Close chat" and it adds `disconnected from random`. Each later section of this lesson examines one part of that behaviour.

## Effect Lifecycle {#b4-effect-lifecycle}

The **effect lifecycle** is the sequence in which React runs an effect's setup and cleanup relative to rendering: setup after the component first appears on screen, cleanup-then-setup whenever a dependency changes, and a final cleanup when the component is removed. An effect does not have "mount" and "update" phases of its own; it has one repeated cycle — *start synchronising, stop synchronising*.

### The order of events

For every update, React works in phases:

1. **Render** — React calls your component functions to get the new JSX. No DOM changes yet.
2. **Commit** — React applies the changes to the DOM.
3. **Paint** — the browser draws the updated page (usually; see below).
4. **Effects** — for every effect whose dependencies changed, React runs the *previous* cleanup (with the *previous* values), then the new setup (with the new values).

This program logs each step for a parent and a child:

```jsx title="LifecycleOrder.jsx"
function Child({ label }) {
  console.log(`render Child(${label})`);
  useEffect(() => {
    console.log(`effect Child(${label})`);
    return () => console.log(`cleanup Child(${label})`);
  }, [label]);
  return <p>{label}</p>;
}

function App() {
  const [label, setLabel] = useState('A');
  const [visible, setVisible] = useState(true);
  console.log('render App');
  useEffect(() => {
    console.log('effect App');
  }, []);
  return (
    <>
      <button onClick={() => setLabel('B')}>Change label</button>
      <button onClick={() => setVisible(false)}>Hide</button>
      {visible && <Child label={label} />}
    </>
  );
}
```

```output
render App
render Child(A)
effect Child(A)
effect App
```

That is the mount. Clicking "Change label" then "Hide" prints:

```output
render App
render Child(B)
cleanup Child(A)
effect Child(B)
render App
cleanup Child(B)
```

Four details are worth reading off this output.

- **Effects run after rendering the whole tree**, not in the middle of it. Both components rendered before either effect ran.
- **Child effects run before parent effects.** React walks the committed tree depth-first, so a parent's effect can rely on its children's effects having run.
- **Cleanup uses the old values.** `cleanup Child(A)` ran after `render Child(B)`, but it printed `A`, because the cleanup function is a closure created during the render where `label` was `'A'`. That is exactly what you want: you disconnect from the room you connected to.
- **`App`'s effect did not re-run** on the label change, because its dependency array `[]` did not change.

```mermaid title="One effect across a component's life"
stateDiagram-v2
  [*] --> Synced: "mount: setup(A)"
  Synced --> Synced: "deps change: cleanup(A), setup(B)"
  Synced --> Synced: "re-render, same deps: nothing"
  Synced --> [*]: "unmount: cleanup(B)"
```

### When exactly do effects run?

`useEffect` effects are called **passive effects**. React normally lets the browser paint first and runs them shortly after, so a slow effect does not delay what the user sees. The React documentation qualifies this: when an update was caused by a discrete user interaction such as a click, React may run the effects *before* the browser paints, so that their results are visible together. Do not write code that depends on the effect running before or after paint.

If you need to measure or change the layout *before* the user can see it — for example, positioning a tooltip based on its measured height — use **`useLayoutEffect`**, which runs synchronously after the DOM is updated and before the browser paints. It blocks painting, so use it only when a visible flicker would otherwise occur ([[b4-uselayouteffect]]).

Effects never run during server rendering. On the server there is no browser to synchronise with; effects run only after the component hydrates in the browser ([[b4-hydration]]).

### Strict Mode: the extra cycle in development

When your app is wrapped in `<StrictMode>`, React 18 and later **mount every component, unmount it, and mount it again** right after the first mount — in development only. For the chat room you would see:

```output
connected to general
disconnected from general
connected to general
```

This is a deliberate stress test. A user navigating away and back produces the same sequence, and so will future React features that keep components' state while hiding them. If your effect has no cleanup, the double run makes the bug visible immediately (two connections, two intervals) instead of after hours of use. The fix is never to "prevent the effect from running twice" with a ref flag; it is to write the cleanup so that setup → cleanup → setup behaves like a single setup. State is preserved during this simulated remount; only effects are re-run ([[b4-strict-mode-double-run]]).

## Dependency Arrays {#b4-effect-dependencies}

The **dependency array** is the second argument to `useEffect`: a list of every value from the component that the effect reads and that can change between renders. React compares each entry with the previous render's entry using `Object.is`; if any differs, it cleans up and re-runs the effect. The array is not a way to choose *when* your effect runs. It is a statement of *what your effect depends on*, and it must be complete.

### The three forms

| Form | When the effect runs | Typical use |
|---|---|---|
| No array: `useEffect(fn)` | After **every** commit of the component | Rare; syncing something that depends on everything |
| Empty array: `useEffect(fn, [])` | After the first commit only (plus Strict Mode's dev re-run); cleanup on unmount | Effect that reads no props or state |
| With values: `useEffect(fn, [a, b])` | After the first commit, and after any commit where `a` or `b` changed | The normal case |

The difference between "no array" and "empty array" trips up beginners: omitting the array does **not** mean "no dependencies"; it means "re-run every time".

### What counts as a dependency

A **reactive value** is anything declared inside the component body that can differ between renders: props, state, context values, and any variable or function computed from them. Every reactive value the effect reads must be listed. Values that never change between renders do not need to be:

- **State setters** from `useState` and `dispatch` from `useReducer` (stable identity).
- **Ref objects** from `useRef` (the `ref` object is stable; reading `ref.current` is not tracked at all).
- **Module-level constants and functions** declared outside the component.

The `react-hooks/exhaustive-deps` lint rule computes this list for you. Treat its warnings as compile errors: an effect that reads `userId` but omits it from the array will keep showing the first user's data after the route changes.

```jsx title="FetchOnIdChange.jsx"
const users = { 1: 'Ada', 2: 'Grace' };

function fetchUser(id) {
  return new Promise((resolve) => setTimeout(() => resolve(users[id]), 100));
}

function UserName({ userId }) {
  const [name, setName] = useState(null);

  useEffect(() => {
    let ignore = false;
    fetchUser(userId).then((n) => { if (!ignore) setName(n); });
    return () => { ignore = true; };
  }, [userId]);       // reads userId, so lists userId

  return <p>User {userId}: {name ?? 'Loading...'}</p>;
}

function App() {
  const [userId, setUserId] = useState(1);
  return (
    <>
      <button onClick={() => setUserId(userId === 1 ? 2 : 1)}>Next user</button>
      <UserName userId={userId} />
    </>
  );
}
```

(The `ignore` flag is explained under race conditions below.)

### Objects and functions as dependencies

`Object.is` compares objects and functions by reference. An object literal or function declared in the component body is a **new value on every render**, so an effect that depends on it re-runs on every render — even if its contents are identical:

```jsx title="UnstableDependency.jsx"
function SearchResults({ query }) {
  const options = { query, limit: 10 };   // new object every render

  useEffect(() => {
    console.log('fetching with', JSON.stringify(options));
  }, [options]);                          // always "changed"

  return <p>Results for {query}</p>;
}
```

The fixes, in order of preference:

1. **Move the object or function inside the effect.** Then it is not a dependency; its inputs are. `useEffect(() => { const options = { query, limit: 10 }; ... }, [query])`.
2. **Move it outside the component** if it does not use props or state.
3. **Depend on primitives.** If a parent passes an `options` object, destructure `const { query, limit } = options` before the effect and depend on `[query, limit]`.
4. **Memoise it** with `useMemo` or `useCallback` when it must be created in the component and shared ([[b4-usememo]], [[b4-usecallback]]). With the React Compiler enabled, much of this memoisation is automatic ([[b4-react-compiler]]).

### Do not lie to the array

When the linter asks for a dependency you do not want, the answer is to change the *code* so the effect no longer reads that value, not to delete it from the array or add an `eslint-disable` comment. The common tools:

- The effect only uses the value to compute the next state → use an **updater** (`setCount(c => c + 1)`) and drop `count`.
- The effect reads the value but should not *re-run* when it changes → move that read into an **effect event** ([[b4-events-vs-effects]]).
- The value is an object recreated every render → see the list above.

An empty array is correct only when the effect genuinely reads no reactive values. Writing `[]` because you "want it to run once" while the effect reads props is the most common source of stale data in React apps.

## Effect Cleanup {#b4-effect-cleanup}

**Effect cleanup** is the function an effect's setup returns. React calls it to undo the setup: before the effect runs again with new dependencies, and when the component unmounts. If setup *starts* something, cleanup should *stop* it, so that the pair leaves the outside world as it found it.

### What needs cleaning up

| Setup | Cleanup |
|---|---|
| `connection.connect()` | `connection.disconnect()` |
| `const id = setInterval(...)` | `clearInterval(id)` |
| `window.addEventListener('resize', onResize)` | `window.removeEventListener('resize', onResize)` |
| `const unsubscribe = store.subscribe(...)` | `unsubscribe()` |
| `fetch(url, { signal: controller.signal })` | `controller.abort()` or set an `ignore` flag |
| `const chart = new Chart(node, ...)` | `chart.destroy()` |
| `dialog.showModal()` | `dialog.close()` |

Effects with nothing to undo — setting `document.title`, logging an analytics event — need no cleanup.

### A missing cleanup, observed

```jsx title="LeakingInterval.jsx"
function Ticker() {
  useEffect(() => {
    const id = setInterval(() => console.log('tick'), 1000);
    return () => clearInterval(id);    // delete this line to see the leak
  }, []);
  return <p>Ticking (see console)</p>;
}

function App() {
  const [show, setShow] = useState(true);
  return (
    <>
      <button onClick={() => setShow(!show)}>{show ? 'Unmount' : 'Mount'}</button>
      {show && <Ticker />}
    </>
  );
}
```

With the cleanup, "Unmount" stops the ticks. Without it, ticks continue after the component is gone, and each "Mount" adds another interval: after three mounts the console prints three ticks per second. In Strict Mode development you would see two ticks per second from the very first mount, which is how React points at the missing cleanup. The same leak with event listeners or sockets produces duplicate handlers and messages.

### Rules for cleanup

- **Cleanup sees the values from its own render.** It is a closure, so `roomId` inside it is the room that setup connected to. Do not read "the latest" value in cleanup.
- **Cleanup runs before the next setup**, never alongside it. There is at most one active synchronisation per effect.
- **The listener you remove must be the same function you added.** `removeEventListener('resize', () => ...)` with a new arrow function removes nothing. Keep a reference, as in the table.
- **Do not make the effect function `async`.** `useEffect(async () => { ... })` returns a promise; React cannot use it as cleanup and warns. Define an async function inside and call it:

```jsx title="AsyncInsideEffect.jsx"
function App() {
  const [data, setData] = useState(null);

  useEffect(() => {
    let ignore = false;
    async function load() {
      const value = await new Promise((r) => setTimeout(() => r('loaded'), 100));
      if (!ignore) setData(value);
    }
    load();
    return () => { ignore = true; };
  }, []);

  return <p>{data ?? 'Loading...'}</p>;
}
```

## Stale Closures {#b4-stale-closures}

A **stale closure** is a function that still reads values from an old render because it was created during that render and has not been replaced. Every render creates new functions that capture that render's props and state ([[b4-state-snapshots]]); if some code keeps calling a function from an earlier render — an interval, a subscription callback, a promise handler — it sees the earlier values. The general JavaScript mechanism is covered in [[b1-stale-closures]]; this section is about how it shows up in effects.

### The classic example

```jsx title="StaleInterval.jsx"
function App() {
  const [count, setCount] = useState(0);

  useEffect(() => {
    const id = setInterval(() => {
      console.log('interval sees count =', count);
      setCount(count + 1);
    }, 1000);
    return () => clearInterval(id);
  }, []);   // the lint rule warns: count is missing

  return <p>{count}</p>;
}
```

```output
interval sees count = 0
interval sees count = 0
interval sees count = 0
```

The screen shows `1` and stays there. The effect ran once, during the first render, so the interval's callback captured `count = 0` and keeps computing `0 + 1`. Later renders create new closures with new `count` values, but the interval never sees them because the effect was told it depends on nothing.

```mermaid title="The interval keeps render 1's closure"
sequenceDiagram
  participant R1 as Render 1 (count 0)
  participant I as Interval callback
  participant R2 as Render 2 (count 1)
  R1->>I: creates callback capturing count 0
  I->>R2: setCount(0 + 1)
  I->>R2: setCount(0 + 1) again, no change
  Note over R2: render 2's count is never seen by the callback
```

### Four fixes, and when to use each

1. **List the dependency.** `[count]` makes React clear and re-create the interval after every change, so each callback sees a current `count`. Correct, but it restarts the timer every tick, which can drift.
2. **Use an updater.** `setCount(c => c + 1)` no longer reads `count`, so `[]` becomes honest. This is the best fix when the only use of the value is computing the next state.
3. **Read the latest value from a ref.** Store the value in `ref.current` on each render (in an effect) and read the ref in the callback ([[b4-mutable-ref-values]]). Use this when the callback needs the latest value but should not restart the effect.
4. **Use an effect event** (React 19.2): wrap the non-reactive logic in `useEffectEvent`, which always sees the latest props and state ([[b4-events-vs-effects]]).

```jsx title="FixedInterval.jsx"
function App() {
  const [count, setCount] = useState(0);
  const [step, setStep] = useState(1);

  useEffect(() => {
    const id = setInterval(() => setCount((c) => c + step), 1000);
    return () => clearInterval(id);
  }, [step]);   // honest: the callback reads step, and setCount is stable

  return (
    <>
      <p>{count}</p>
      <button onClick={() => setStep(step + 1)}>Step: {step}</button>
    </>
  );
}
```

Here the updater removes `count`, and `step` stays a dependency because changing the step *should* restart the interval with the new step.

### Stale closures outside timers

The same bug appears in any long-lived callback: a WebSocket `onmessage` handler that reads `filter` from the render that subscribed, a `.then` that reads `items` from before an `await`, or a debounced function created once with `useMemo`. The diagnosis is always the same question — *which render created this function, and is it still the one being called?*

## Infinite Effect Loops {#b4-infinite-effect-loops}

An **infinite effect loop** happens when an effect sets state, the state change causes a render, and that render causes the same effect to run again, which sets state again, forever. The page freezes or the console fills with warnings, and network-calling effects can hammer a server.

### The three usual causes

**1. No dependency array, and the effect sets state.**

```jsx title="LoopNoDeps.jsx"
let renders = 0;

function App() {
  const [count, setCount] = useState(0);
  renders += 1;
  useEffect(() => {
    if (renders < 5) setCount(count + 1);   // guard so this demo stops; real bugs have none
  });
  return <p>{count}</p>;
}
```

Without the guard the effect runs after every render and every run causes a render. React 19 detects deep chains and logs `Maximum update depth exceeded. This can happen when a component calls setState inside useEffect, but useEffect either doesn't have a dependency array, or one of the dependencies changes on every render.` — but it is a console error, not a stop: the updates keep coming.

**2. A dependency that changes every render.** An object, array or function created in the component body is new each render ([[b4-effect-dependencies]]), so the effect always re-runs. If the effect sets state to a *new* object or array (for example `setRows(data.items)` where each response is a new array), each run renders, which creates a new dependency, which re-runs the effect.

**3. The effect sets a state variable it depends on.** `useEffect(() => setTotal(total + price), [total, price])` changes `total`, which re-runs the effect. Setting state *to the same primitive* stops the loop (`Object.is` bails out), so these loops often involve objects or arithmetic.

### How to fix them

- Ask first whether the effect should exist. Most loops come from effects that compute **derived state**: `useEffect(() => setFullName(first + ' ' + last), [first, last])` should be `const fullName = first + ' ' + last` during render ([[b4-when-not-effects]]).
- Add the missing dependency array, or move unstable objects and functions inside the effect.
- Use an updater so the effect does not depend on the state it updates.
- If the effect must store fetched data, depend on the request's inputs (an id, a query string), not on the data.

## Race Conditions in Effects {#b4-effect-race-conditions}

A **race condition in an effect** happens when an effect starts asynchronous work, its dependencies change before the work finishes, and the older work finishes *after* the newer work — so the screen ends up showing the result for an old input. Network responses do not arrive in the order requests were sent.

### Watching it happen

The fake `fetchBio` below takes 2 seconds for Alice and 0.5 seconds for Bob:

```jsx title="RaceBug.jsx"
const delays = { Alice: 2000, Bob: 500 };

function fetchBio(person) {
  return new Promise((resolve) => {
    setTimeout(() => resolve(`${person}'s bio`), delays[person]);
  });
}

function Profile({ person }) {
  const [bio, setBio] = useState(null);

  useEffect(() => {
    setBio(null);
    fetchBio(person).then((result) => {
      console.log('arrived:', result);
      setBio(result);
    });
  }, [person]);

  return <p>{person}: {bio ?? 'Loading...'}</p>;
}

function App() {
  const [person, setPerson] = useState('Alice');
  return (
    <>
      <button onClick={() => setPerson('Alice')}>Alice</button>
      <button onClick={() => setPerson('Bob')}>Bob</button>
      <Profile person={person} />
    </>
  );
}
```

The page starts loading Alice. Click "Bob" straight away:

```output
arrived: Bob's bio
arrived: Alice's bio
```

After half a second the screen shows "Bob: Bob's bio". Then Alice's slower response arrives, and the screen shows **"Bob: Alice's bio"** — the wrong person's data, with nothing to indicate an error.

| Time | Event | Screen |
|---|---|---|
| 0 ms | effect(Alice) starts request A | Alice: Loading... |
| ~10 ms | click Bob; effect(Bob) starts request B | Bob: Loading... |
| ~510 ms | B resolves, `setBio("Bob's bio")` | Bob: Bob's bio |
| 2000 ms | A resolves, `setBio("Alice's bio")` | Bob: Alice's bio (wrong) |

### Fix 1: ignore stale results

The cleanup of the Alice effect runs when `person` changes to Bob. Use it to mark that run's result as unwanted:

```jsx title="RaceFixed.jsx"
const delays = { Alice: 2000, Bob: 500 };

function fetchBio(person) {
  return new Promise((resolve) => {
    setTimeout(() => resolve(`${person}'s bio`), delays[person]);
  });
}

function Profile({ person }) {
  const [bio, setBio] = useState(null);

  useEffect(() => {
    let ignore = false;
    setBio(null);
    fetchBio(person).then((result) => {
      if (!ignore) setBio(result);
      else console.log('ignored stale result:', result);
    });
    return () => { ignore = true; };
  }, [person]);

  return <p>{person}: {bio ?? 'Loading...'}</p>;
}

function App() {
  const [person, setPerson] = useState('Alice');
  return (
    <>
      <button onClick={() => setPerson('Alice')}>Alice</button>
      <button onClick={() => setPerson('Bob')}>Bob</button>
      <Profile person={person} />
    </>
  );
}
```

```output
ignored stale result: Alice's bio
```

Each effect run has its own `ignore` variable, captured by its own `.then` and its own cleanup. Cleaning up the Alice run flips only Alice's flag. This also handles unmounting: if the component disappears mid-request, the final cleanup sets the flag and no state update happens.

### Fix 2: cancel the request

With a real `fetch`, an **`AbortController`** cancels the network request itself, saving bandwidth and server work ([[b3-abort-fetch]]):

```jsx title="AbortFetch.jsx"
function Profile({ person }) {
  const [bio, setBio] = useState(null);
  const [error, setError] = useState(null);

  useEffect(() => {
    const controller = new AbortController();
    setBio(null);
    setError(null);
    fetch(`/api/people/${encodeURIComponent(person)}`, { signal: controller.signal })
      .then((res) => {
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return res.json();
      })
      .then((data) => setBio(data.bio))
      .catch((err) => {
        if (err.name !== 'AbortError') setError(err.message);   // aborts are expected
      });
    return () => controller.abort();
  }, [person]);

  if (error) return <p>Could not load: {error}</p>;
  return <p>{bio ?? 'Loading...'}</p>;
}
```

This needs a real `/api/people` endpoint, so it is not runnable here. Aborting makes the pending `fetch` promise reject with an `AbortError`, which must be filtered out rather than shown as a failure. Abort is the better fix for real requests; the `ignore` flag works for any promise, including APIs that cannot be cancelled. Both are sometimes combined.

Hand-written fetch effects also lack caching, deduplication and retry. Production apps usually use a framework's data loading or a library such as TanStack Query, which handles races by keying results on their inputs ([[b4-effect-fetching-pitfalls]], [[b4-fetching-in-effects]]).

## When Effects Are Needed {#b4-when-effects-needed}

An effect is needed when a component must **synchronise with a system outside React** because of *what is on the screen* rather than because of a specific user action. If the reason for the code is "this component is visible with these values", it is an effect. If the reason is "the user just did X", it belongs in X's event handler.

Typical legitimate effects:

- **Subscriptions to external sources**: WebSockets, server-sent events, a store outside React, `matchMedia`, the `online`/`offline` events. (For a store with a subscribe/getSnapshot API, `useSyncExternalStore` is a more precise tool than an effect.)
- **Timers** that should run while something is displayed: a clock, polling, an auto-dismissing toast.
- **Browser APIs that are not declarative**: `document.title`, focusing an element when it appears, `IntersectionObserver`, `ResizeObserver`, playing or pausing a `<video>` to match an `isPlaying` prop.
- **Non-React widgets**: initialising a map, chart or rich-text editor on a DOM node from a ref, and updating it when props change.
- **Fetching data for what is displayed**: if a component shows user 42, it needs user 42's data whatever caused it to appear. Effects can do this with race handling, though frameworks and query libraries usually do it better.
- **Analytics for what was shown**: logging a "page viewed" event when a page is displayed is caused by display, not by a click.

```jsx title="VideoPlayer.jsx"
function VideoPlayer({ src, isPlaying }) {
  const ref = useRef(null);

  useEffect(() => {
    // The <video> element has no isPlaying attribute; play() and pause() are imperative.
    if (isPlaying) {
      ref.current.play().catch(() => {});   // play() can reject, e.g. if autoplay is blocked
    } else {
      ref.current.pause();
    }
  }, [isPlaying]);

  return <video ref={ref} src={src} loop playsInline width={240} />;
}

function App() {
  const [isPlaying, setIsPlaying] = useState(false);
  return (
    <>
      <button onClick={() => setIsPlaying(!isPlaying)}>{isPlaying ? 'Pause' : 'Play'}</button>
      <VideoPlayer
        isPlaying={isPlaying}
        src="https://interactive-examples.mdn.mozilla.net/media/cc0-videos/flower.mp4"
      />
    </>
  );
}
```

The pattern is the essence of an effect: React state (`isPlaying`) is the source of truth, and the effect makes an imperative API match it. (This example loads a video over the network and was not run for this lesson.)

## When Not to Use Effects {#b4-when-not-effects}

Many effects are unnecessary. An unnecessary effect costs an extra render (render with stale values, run the effect, set state, render again), adds a moment where the screen shows inconsistent data, and spreads one piece of logic across render and effect. React's own documentation devotes a full page, *You Might Not Need an Effect*, to this. The rule of thumb: **if there is no external system involved, you probably do not need an effect.**

### 1. Computing values from props or state

```jsx title="DerivedNotEffect.jsx"
function App() {
  const [first, setFirst] = useState('Ada');
  const [last, setLast] = useState('Lovelace');

  // Avoid: const [fullName, setFullName] = useState('');
  //        useEffect(() => setFullName(first + ' ' + last), [first, last]);
  const fullName = first + ' ' + last;    // computed during render, always in sync

  return (
    <>
      <input value={first} onChange={(e) => setFirst(e.target.value)} />
      <input value={last} onChange={(e) => setLast(e.target.value)} />
      <p>{fullName}</p>
    </>
  );
}
```

The effect version renders once with the stale `fullName`, then again with the correct one. Computing during render is simpler, faster and never out of date ([[b4-derived-state]]).

### 2. Caching expensive calculations

If the derived value is expensive, such as filtering 10,000 rows, wrap the computation in `useMemo(() => filter(rows, query), [rows, query])` rather than storing it in state from an effect. (Measure first; most filtering is cheap.)

### 3. Resetting all state when a prop changes

To reset a comment box when `userId` changes, do not write an effect that calls `setComment('')`. Give the component a key: `<Profile key={userId} userId={userId} />`. React treats a new key as a new component and starts it with fresh state ([[b4-keys-state-reset]]).

### 4. Adjusting some state when a prop changes

Often the need disappears if you store an id instead of an object (`selectedId` rather than `selection`) and derive the rest. When you truly must adjust state in response to a prop, React allows setting state *during render* guarded by a comparison with the previous prop value, which avoids the extra committed render. It is an advanced, rarely needed pattern.

### 5. Logic caused by a user action

```jsx title="HandlerNotEffect.jsx"
function App() {
  const [submitted, setSubmitted] = useState(false);

  // Avoid: useEffect(() => { if (submitted) sendOrder(); }, [submitted]);
  function handleSubmit() {
    console.log('POST /api/orders');      // the request belongs with the action that caused it
    setSubmitted(true);
  }

  return submitted ? <p>Thanks</p> : <button onClick={handleSubmit}>Place order</button>;
}
```

The effect version fires for the wrong reasons too: if `submitted` were ever restored to `true` from storage, the order would be sent again on load. A notification ("Item added") shown because of a click belongs in the click handler for the same reason.

### 6. Chains of effects

An effect that sets state that triggers another effect that sets state (card → round → game over) re-renders the tree once per link and is hard to follow. Compute what you can during render, and make all the state changes for one action inside that action's handler.

### 7. Notifying a parent about a change

Instead of `useEffect(() => onChange(isOn), [isOn])`, call `onChange` in the same handler that calls `setIsOn`, or lift the state up and make the component controlled ([[b4-lifting-state]]). Both updates are then batched into one render.

### 8. Initialising the application

Code that must run once per app load (checking an auth token, loading configuration) does not belong in a component's `[]` effect, which runs twice in development and again if the component remounts. Put it at module level, or guard it with a module-level `didInit` flag.

### 9. Subscribing to an external store

For stores that expose `subscribe` and a snapshot, `useSyncExternalStore` is the purpose-built hook and handles concurrent rendering correctly.

| Situation | Use instead of an effect |
|---|---|
| Value derived from props/state | Compute during render |
| Expensive derived value | `useMemo` |
| Reset everything when an id changes | `key` |
| Something the user did | Event handler |
| Tell parent about a change | Call the parent's callback in the handler |
| Run once per app load | Module-level code |
| External store | `useSyncExternalStore` |
| Server data in a large app | Framework loaders or TanStack Query |

## Separating Events from Effects {#b4-events-vs-effects}

**Separating events from effects** means deciding, for each piece of logic, whether it should run *because the user did something* (an event) or *because the component needs to stay in sync* (an effect) — and, inside an effect, splitting the parts that should trigger re-synchronisation from the parts that should only read the latest values.

### Reactive and non-reactive logic

Event handlers are **non-reactive**: the code in `handleSend` runs when the user clicks Send, and it reads whatever `message` is at that moment. A change to `message` does not re-run it.

Effects are **reactive**: their code re-runs whenever a value they read changes. That is correct for `roomId` — switch rooms and you must reconnect. But sometimes an effect reads a value that should *not* cause re-synchronisation. Consider showing a notification, styled with the current theme, when the chat connects:

```jsx title="ThemeReconnects.jsx"
function ChatRoom({ roomId, theme }) {
  useEffect(() => {
    console.log(`connect to ${roomId}`);
    const timer = setTimeout(() => console.log(`connected! (${theme} toast)`), 100);
    return () => {
      clearTimeout(timer);
      console.log(`disconnect from ${roomId}`);
    };
  }, [roomId, theme]);   // theme must be listed, so toggling the theme reconnects

  return <h2>Room {roomId}</h2>;
}

function App() {
  const [theme, setTheme] = useState('light');
  return (
    <>
      <button onClick={() => setTheme(theme === 'light' ? 'dark' : 'light')}>Toggle theme</button>
      <ChatRoom roomId="general" theme={theme} />
    </>
  );
}
```

Toggling the theme prints `disconnect from general` and `connect to general` — a pointless reconnection. Removing `theme` from the array would make the toast use a stale theme. Neither is right, because the effect mixes a reactive concern (`roomId`) with a non-reactive one (`theme`, which the toast only *reads*).

### `useEffectEvent`

**`useEffectEvent`** (stable since React 19.2, October 2025) extracts the non-reactive part into an **effect event**: a function you call from inside an effect that always sees the latest props and state, but is not a dependency.

```jsx title="EffectEvent.jsx"
function ChatRoom({ roomId, theme }) {
  const onConnected = useEffectEvent(() => {
    console.log(`connected! (${theme} toast)`);    // always the current theme
  });

  useEffect(() => {
    console.log(`connect to ${roomId}`);
    const timer = setTimeout(() => onConnected(), 100);
    return () => {
      clearTimeout(timer);
      console.log(`disconnect from ${roomId}`);
    };
  }, [roomId]);   // theme is no longer read by the effect itself

  return <h2>Room {roomId}</h2>;
}

function App() {
  const [theme, setTheme] = useState('light');
  return (
    <>
      <button onClick={() => setTheme(theme === 'light' ? 'dark' : 'light')}>Toggle theme</button>
      <ChatRoom roomId="general" theme={theme} />
    </>
  );
}
```

```output
connect to general
connected! (light toast)
```

Now toggling the theme logs nothing; the connection stays open, and the next toast would use the new theme. The lint rule knows that effect events are not dependencies.

Effect events have restrictions: call them **only from inside effects** (not during render, not as `onClick` handlers), and do not pass them to other components or hooks. They are not a way to silence the dependency linter; use them only for logic that is genuinely an "event" fired from an effect. Before React 19.2 the same effect was achieved by storing the latest callback in a ref ([[b4-mutable-ref-values]]).

### A decision procedure

1. Is the code caused by a specific interaction? → **event handler**.
2. Is it caused by the component being displayed with certain values, and does it touch an external system? → **effect**, with every reactive value it reads in the dependency array.
3. Does part of that effect read a value whose changes should *not* re-synchronise? → move that part into **`useEffectEvent`**.
4. Is it neither, just a calculation? → **compute during render**.

## How it works internally

During render, `useEffect` does not run anything. It creates (or, on updates, reuses) a hook node on the fiber that stores the setup function, the dependency array and the last cleanup. React compares the new dependency array with the stored one entry by entry using `Object.is`. If they match, the effect is recorded as "no change"; if not, the effect is tagged as needing to run.

After the commit phase applies DOM changes ([[b4-commit-phase]]), React schedules a pass over the committed fiber tree that first runs **all** pending cleanups and then **all** pending setups, children before parents. Because this happens on a committed tree, an effect never sees a render that React later discarded — which is what makes effects safe under concurrent rendering, where renders can be interrupted ([[b4-interruptible-rendering]]). Layout effects (`useLayoutEffect`) are handled in the same commit but synchronously, before the browser can paint.

## Worked example: a search box that fetches as you type

Requirements: show results for the current query, never show results for an old query, do not fire a request for every keystroke, and clean up when unmounted.

```jsx title="Search.jsx"
const catalog = ['react', 'redux', 'remix', 'rollup', 'vite', 'vitest'];

function searchApi(query) {
  // Shorter queries are slower here, to make out-of-order responses likely.
  const delay = 600 - query.length * 100;
  return new Promise((resolve) => {
    setTimeout(() => resolve(catalog.filter((x) => x.startsWith(query))), delay);
  });
}

function Search() {
  const [query, setQuery] = useState('');
  const [results, setResults] = useState([]);
  const trimmed = query.trim();

  useEffect(() => {
    if (trimmed === '') return;           // nothing to synchronise; no cleanup needed
    let ignore = false;
    const timer = setTimeout(() => {      // debounce: wait for a pause in typing
      searchApi(trimmed).then((items) => {
        if (!ignore) {
          console.log(`results for "${trimmed}":`, items.join(', '));
          setResults(items);
        }
      });
    }, 200);
    return () => {
      ignore = true;
      clearTimeout(timer);
    };
  }, [trimmed]);

  const shown = trimmed === '' ? [] : results;   // derived, not set in an effect

  return (
    <>
      <input value={query} onChange={(e) => setQuery(e.target.value)} placeholder="Search" />
      <ul>{shown.map((r) => <li key={r}>{r}</li>)}</ul>
    </>
  );
}

function App() {
  return <Search />;
}
```

Typing `r`, `re`, `rem` quickly prints only:

```output
results for "rem": remix
```

Walk through the decisions. The effect depends on `trimmed`, a primitive, so typing a trailing space does not refetch. Each keystroke's cleanup cancels the pending timer, so only a pause of 200 ms sends a request (the debounce). If a request is already in flight when the query changes, its `ignore` flag is set, so a slow old response is dropped. Clearing the results for an empty query is done by deriving `shown` during render rather than calling `setResults([])` in the effect, which would cost an extra render.

## In real systems

- **Most production data fetching is not hand-written in effects.** Next.js and React Router loaders, React Server Components, and TanStack Query or SWR handle caching, deduplication, races and retries ([[b4-data-fetching]]).
- **Effects remain the bridge to imperative code**: analytics SDKs, maps, charts, editors, media elements, WebSockets.
- **Teams enforce `exhaustive-deps`** in CI and review any `eslint-disable` of it.
- **Custom hooks wrap effects** (`useWebSocket`, `useInterval`, `useMediaQuery`) so components do not repeat setup and cleanup logic.
- **Strict Mode is left on in development** precisely to catch missing cleanups early.

## Trade-offs and alternatives

Effects give a single declarative description of synchronisation, which removes whole classes of lifecycle bugs. Their costs are an extra render when they set state, a moment where the screen may show pre-effect values, and the discipline of correct dependencies. For layout measurement, `useLayoutEffect` avoids flicker at the price of blocking paint. For external stores, `useSyncExternalStore` avoids tearing. For server data, loaders and query libraries avoid request waterfalls and race-handling boilerplate. For user actions, event handlers are simpler and run exactly once per action.

## Common mistakes

- **Using an effect to derive data** — compute during render instead.
- **Omitting the dependency array** when you meant `[]` — the effect runs after every render.
- **Writing `[]` while reading props or state** — stale data; list the values or restructure.
- **Object or function dependencies created in render** — re-run every render; move them inside the effect.
- **Missing cleanup** for subscriptions, timers and listeners — leaks and duplicate handlers, made visible by Strict Mode.
- **`useEffect(async () => ...)`** — returns a promise, not a cleanup; define and call an async function inside.
- **Fetching without race handling** — old responses overwrite new ones; use an `ignore` flag or `AbortController`.
- **Using a ref flag to stop Strict Mode's second run** — hides the missing cleanup instead of fixing it.
- **Putting click consequences in an effect** — the logic may fire again on reload or remount; use the handler.

## Interview perspective

**"When does `useEffect` run?"** After React commits the render to the DOM; usually after the browser paints, though effects from discrete interactions may be flushed before paint. Cleanup of the previous run happens first, with the previous values. Children's effects run before parents'.

**"Why does my effect run twice?"** Strict Mode in development mounts, unmounts and remounts to test cleanup. Production runs it once. The fix is a correct cleanup, not a guard.

**"What is a stale closure, and how do you fix one in an interval?"** Explain capture by render, then give the updater fix and the dependency fix, and mention refs or `useEffectEvent` when the callback needs latest values without restarting.

**"How do you prevent fetch race conditions?"** Ignore flag in cleanup or `AbortController`; better, a data library keyed by query.

**Follow-ups:** "`useEffect` vs `useLayoutEffect`?" "Is `[]` the same as `componentDidMount`?" (Close, but effects are about synchronisation; `[]` means 'depends on nothing', and Strict Mode runs it twice in development.) "When should you not use an effect?" — expect the derived-state and event-handler cases.

## Practice

1. Write a `useWindowWidth()` hook that subscribes to `resize` and cleans up. Then rewrite it with `useSyncExternalStore` and compare.
2. Take the `RaceBug.jsx` example and fix it with `AbortController`, using a fake fetch that accepts a `signal` and rejects with an `AbortError` when aborted.
3. Find three effects in a codebase you know that compute derived state or respond to clicks, and rewrite them without effects.
4. Build a `useInterval(callback, delay)` hook in which changing `callback` does not restart the interval but changing `delay` does.

```quiz
Q: An effect has dependency array `[roomId]`. `roomId` changes from "a" to "b". In what order do things happen?
- [ ] Setup runs with "b", then cleanup runs with "a"
- [x] The component renders with "b", the DOM is committed, cleanup runs with "a", then setup runs with "b"
- [ ] Cleanup runs with "b", then setup runs with "b"
- [ ] Cleanup runs before the component renders with "b"
> Effects run after commit. React first runs the previous run's cleanup — a closure from the render where `roomId` was "a" — and then the new setup. Running setup first would briefly create two connections; cleanup with "b" would disconnect from a room that was never joined.
```

```quiz
Q: What is the difference between `useEffect(fn)` and `useEffect(fn, [])`?
- [ ] There is none; both run once
- [ ] The first never runs; the second runs once
- [x] The first runs after every commit; the second runs only after the first (plus Strict Mode's development re-run)
- [ ] The first runs before paint; the second after paint
> Omitting the array means "no information about dependencies", so React re-runs the effect every time. An empty array says the effect depends on nothing, so it never needs to re-synchronise after mount.
```

```quiz
Q: An effect reads `options`, an object literal created in the component body, and lists it as a dependency. What happens?
- [ ] It runs only when the object's contents change
- [x] It runs after every render, because each render creates a new object
- [ ] React warns and ignores the dependency
- [ ] It never runs again after mount
> Dependencies are compared with `Object.is`, which for objects compares references. A new literal each render is never equal to the previous one. Create the object inside the effect and depend on its primitive inputs instead.
```

```quiz
Q: A chat effect shows a toast in the current `theme` when it connects. Including `theme` in the dependencies reconnects on every theme change. What is the correct fix in React 19.2?
- [ ] Remove `theme` from the array and disable the lint rule
- [ ] Store `theme` in state inside the chat component
- [x] Move the toast into a function created with `useEffectEvent` and call it from the effect
- [ ] Use `useLayoutEffect` instead
> `theme` is read by the toast but should not cause re-synchronisation. An effect event always sees the latest `theme` without being a dependency. Simply removing it from the array would make the toast read a stale theme.
```

## Quick revision {#quick-revision}

- `useEffect(setup, deps?)` synchronises a component with something outside React; setup may return a cleanup.
- Order: render → commit → (usually paint) → previous cleanup with old values → new setup. Children's effects before parents'.
- Unmount runs the last cleanup. Strict Mode (dev) runs setup → cleanup → setup on mount; state is kept.
- `useLayoutEffect` runs before paint for measurements; effects never run on the server.
- **Deps**: none → every commit; `[]` → mount only; `[a, b]` → when `a` or `b` changes by `Object.is`.
- List every reactive value read (props, state, context, derived values). Setters, `dispatch`, ref objects and module constants are not needed.
- Objects/functions from render change every time: move inside the effect, outside the component, use primitives, or memoise.
- **Cleanup** undoes setup: disconnect, `clearInterval`, `removeEventListener` with the same function, `abort()`, `destroy()`. No `async` effect function.
- **Stale closure**: callback from an old render reads old values. Fix with deps, updater, ref, or `useEffectEvent`.
- **Infinite loop**: effect sets state that re-triggers it — no deps, unstable deps, or depending on the state it sets.
- **Race**: older slower response overwrites newer. Fix with `ignore` flag in cleanup or `AbortController` (filter `AbortError`).
- **Needed**: subscriptions, timers, imperative browser APIs, non-React widgets, data for what is displayed, view analytics.
- **Not needed**: derived data (render), expensive derived (`useMemo`), reset on id (`key`), user actions (handlers), notify parent (handler), app init (module), external store (`useSyncExternalStore`).
- **Events vs effects**: handlers are non-reactive; effects are reactive. `useEffectEvent` (React 19.2) holds non-reactive logic called from effects.

## Key takeaways {#key-takeaways}

- Think of an effect as "keep this external thing in sync with these values", not "run this on mount".
- The dependency array must describe what the effect reads; change the code, not the array, when it re-runs too often.
- Every setup that starts something needs a cleanup that stops it, and Strict Mode exists to prove you wrote it.
- Async work in effects must guard against out-of-order results.
- Before writing an effect, ask whether there is an external system involved; if not, compute in render or act in an event handler.
- `useEffectEvent` separates "what triggers re-sync" from "what the effect merely reads".
