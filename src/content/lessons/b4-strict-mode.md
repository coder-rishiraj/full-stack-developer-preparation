---
summary: Strict Mode is a development-only wrapper that makes React deliberately re-run your components, effects and ref callbacks so that impure rendering and missing cleanup show up immediately. You will learn exactly what it double-invokes in React 19, why each check exists, and how to fix the bugs it reveals instead of switching it off.
difficulty: intermediate
minutes: 40
objectives:
  - Explain what Strict Mode checks and why it has no effect in production builds
  - Predict the console output of a component, state updater and effect under Strict Mode
  - Explain why React runs an extra setup and cleanup cycle for effects on mount
  - Fix effects that break under the extra cycle by writing symmetric cleanup
  - Decide when, if ever, a Strict Mode behaviour signals a real bug versus expected noise
---

## Introduction

New React developers often hit the same puzzle in their first week: a `console.log` in a component prints twice, and a `useEffect` that "runs once" fires a request twice. The cause is almost always one line in `main.jsx`:

```jsx title="main.jsx"
import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import App from './App';

createRoot(document.getElementById('root')).render(
  <StrictMode>
    <App />
  </StrictMode>
);
```

**Strict Mode** is a component, `<StrictMode>`, that turns on extra checks for everything inside it — in **development only**. It renders no DOM of its own and does nothing in a production build. Its job is to stress your components the way real usage eventually will: by calling render functions more than once, and by mounting, unmounting and remounting effects. Code that is correct survives this with no visible change. Code that relies on "render happens once" or "effects never clean up" breaks loudly, on your machine, instead of quietly in production.

Vite's React template and `create-react-app` wrap the app in `<StrictMode>` by default, and Next.js enables it by default for the App Router. So you will meet it on nearly every modern project, and you need to read its behaviour as information rather than as a bug in React.

## Before you start

- **Pure rendering** — why components must not have side effects during render. See [[b4-pure-rendering]].
- **Effects and cleanup** — what `useEffect` does and what its returned function is for. See [[b4-useeffect]] and [[b4-effect-cleanup]].
- **State updates** — `useState` and functional updates. See [[b4-usestate]].

## The intuition

Think of Strict Mode as a **fire drill**. A building that is safe during a drill — doors open, people leave, people come back — is safe during a real fire. A drill does not cause fires; it reveals blocked exits.

React will, in real use, render a component more than once without committing (interrupted transitions, Suspense retries) and unmount and remount components (navigating away and back, and in future features that preserve state while hiding UI). Strict Mode simulates those situations immediately, every time you load the page in development. If your component behaves the same after the drill, it will behave correctly when the real situation happens.

## What Strict Mode does

In React 19, Strict Mode enables these development-only behaviours for every component inside it:

| Check | What React does | Bug it surfaces |
|---|---|---|
| Double render | Calls component functions twice and uses one result | Impure rendering (mutation, side effects in render) |
| Double initialisers and updaters | Calls `useState`/`useReducer`/`useMemo` initialisers, updater functions and reducers twice | Impure updaters (mutating previous state) |
| Extra effect cycle | On mount, runs every effect's setup, then its cleanup, then setup again | Missing or incomplete cleanup |
| Extra ref callback cycle (React 19) | Calls ref callbacks, then their cleanup, then again | Ref callbacks that leak listeners or observers |
| Deprecated API warnings | Warns about legacy APIs such as `UNSAFE_` class lifecycles and legacy context | Code that will not survive upgrades |

Strict Mode can wrap any part of the tree, not only the root. Wrapping a subtree is a practical way to adopt it gradually in a large legacy app: put it around new features first, fix what it reports, then move it outward. There is no way to turn it off for a component nested inside a Strict Mode tree.

Two details trip people up:

- **It is development-only.** Production builds of React ignore `<StrictMode>` completely, so there is no performance cost to leaving it in.
- **It is not "strict mode" from JavaScript.** JavaScript's `'use strict'` changes language semantics (see [[b1-strict-mode]]). React's Strict Mode is unrelated; it changes how often React calls your code.

## Development Double Render / Effect Cycle {#b4-strict-mode-double-run}

The **double run** is the heart of Strict Mode: in development React deliberately calls your render logic twice and runs an extra mount–unmount–mount cycle for effects and ref callbacks. Nothing extra is committed to the screen and no extra components appear. Each repeat exists to make one class of bug visible immediately.

### Double render

React calls each component function twice per render and keeps one result. The same applies to functions React calls during render on your behalf: state initialisers, updater functions passed to `setState`, reducers, and `useMemo` calculations.

```jsx title="DoubleRender.jsx"
import { StrictMode, useState } from 'react';
import { createRoot } from 'react-dom/client';

let increment;

function Counter() {
  const [n, setN] = useState(() => {
    console.log('init');
    return 0;
  });
  increment = () =>
    setN(c => {
      console.log('updater', c);
      return c + 1;
    });
  return <p>{n}</p>;
}

createRoot(document.createElement('div')).render(
  <StrictMode>
    <Counter />
  </StrictMode>
);
setTimeout(() => increment(), 20);
```

```output
init
init
updater 0
updater 0
```

Both calls of the updater receive `0` and both return `1`; React uses one result, so the count becomes `1`, not `2`. A pure updater can be called any number of times with the same answer. An impure one — say `c => { list.push(x); return c + 1; }` — would push twice, which is exactly the bug Strict Mode is trying to show you.

Why render twice at all? Because concurrent React may render a component, throw the result away, and render again before committing (see [[b4-modern-rendering]]). If calling your component twice changes something, it is impure, and that impurity will one day show up as a production bug. The double call is the cheapest way to find it. The full catalogue of impure patterns, and where their side effects should go instead, is in [[b4-render-side-effects]].

In React 19 there is one refinement: during the second render, `useMemo` and `useCallback` reuse the result from the first call rather than recomputing, so memoised values keep the same identity across the double render.

About logs: React 19 prints `console.log` calls from both renders. In a browser with React DevTools installed, the second call's logs are shown dimmed (DevTools also has an option to hide them). Seeing every log twice is expected; it is not a sign that your component rendered twice *in production*.

### The extra effect cycle

When a component mounts inside Strict Mode, React runs this sequence for each effect:

1. **setup** (your effect function)
2. **cleanup** (the function your effect returned)
3. **setup** again

```jsx title="ChatRoom.jsx"
import { StrictMode, useEffect } from 'react';
import { createRoot } from 'react-dom/client';

const openConnections = new Set();

function createConnection(room) {
  return {
    connect() {
      openConnections.add(room);
      console.log(`connect ${room} (open: ${openConnections.size})`);
    },
    disconnect() {
      openConnections.delete(room);
      console.log(`disconnect ${room} (open: ${openConnections.size})`);
    },
  };
}

function ChatRoom({ roomId }) {
  useEffect(() => {
    const connection = createConnection(roomId);
    connection.connect();
    return () => connection.disconnect();
  }, [roomId]);
  return <p>Room {roomId}</p>;
}

createRoot(document.createElement('div')).render(
  <StrictMode>
    <ChatRoom roomId="general" />
  </StrictMode>
);
```

```output
connect general (open: 1)
disconnect general (open: 0)
connect general (open: 1)
```

The final state — one open connection — is exactly what it would be without Strict Mode. That is the test: **setup → cleanup → setup should be indistinguishable from a single setup**. When it is, your effect also handles every real situation where React tears an effect down: the component unmounting, or `roomId` changing (cleanup for the old room, setup for the new one).

Now remove the cleanup:

```jsx title="Leaky.jsx"
import { StrictMode, useEffect } from 'react';
import { createRoot } from 'react-dom/client';

let subscriptions = 0;

function Leaky() {
  useEffect(() => {
    subscriptions++; // subscribe, but never unsubscribe
    console.log(`subscriptions: ${subscriptions}`);
  }, []);
  return null;
}

createRoot(document.createElement('div')).render(
  <StrictMode>
    <Leaky />
  </StrictMode>
);
```

```output
subscriptions: 1
subscriptions: 2
```

Two subscriptions for one component. In production you would see the same leak more slowly — once every time the user navigates away and back. Strict Mode shows it on the first page load.

> [!IMPORTANT] Do not "fix" the double effect with a ref flag
> A common workaround is `const didRun = useRef(false); if (didRun.current) return; didRun.current = true;`. It silences the symptom but leaves the effect without cleanup, so the real unmount and remount cases still leak. Write the cleanup instead.

### Fetching under Strict Mode

Data fetching in an effect shows two requests in the Network tab under Strict Mode. That is not a bug if the effect ignores responses that arrive after cleanup:

```jsx title="Profile.jsx"
import { StrictMode, useEffect, useState } from 'react';
import { createRoot } from 'react-dom/client';

function fetchUser(id) {
  // Stand-in for a network call
  return new Promise(resolve =>
    setTimeout(() => resolve({ id, name: `User ${id}` }), 10)
  );
}

function Profile({ userId }) {
  const [user, setUser] = useState(null);
  useEffect(() => {
    let ignore = false;
    console.log(`request user ${userId}`);
    fetchUser(userId).then(result => {
      if (ignore) {
        console.log(`ignored stale response ${result.id}`);
        return;
      }
      console.log(`show ${result.name}`);
      setUser(result);
    });
    return () => {
      ignore = true; // this effect run is over; drop its answer
    };
  }, [userId]);
  return <p>{user ? user.name : 'Loading...'}</p>;
}

const container = document.createElement('div');
createRoot(container).render(
  <StrictMode>
    <Profile userId={1} />
  </StrictMode>
);
setTimeout(() => console.log(container.textContent), 50);
```

```output
request user 1
request user 1
ignored stale response 1
show User 1
User 1
```

The first effect run is cleaned up before its response arrives, so its result is dropped. The same `ignore` flag protects against a real race: if `userId` changes from 1 to 2 and user 1's response arrives last, the screen still shows user 2. To avoid the duplicate request itself, cancel it in cleanup with an `AbortController`, or use a data library that caches and deduplicates requests. See [[b4-effect-race-conditions]] and [[b4-request-cancellation]].

### Ref callbacks (React 19)

React 19 lets a ref callback return a cleanup function, and Strict Mode exercises it the same way as effects: attach, cleanup, attach. A ref callback that adds an event listener or a `ResizeObserver` must remove it in its cleanup, or the drill reveals a duplicate.

### What to do when the double run breaks something

Ask which repeat exposed the problem:

- **Wrong output after double render** → render, an initialiser or an updater is impure. Move the side effect out, or stop mutating shared data.
- **Duplicate subscription, timer, listener or connection** → the effect or ref callback lacks cleanup, or its cleanup does not fully undo setup.
- **Duplicate one-time action** (e.g. "send welcome email on mount") → it probably was never an effect. Tie it to the event that caused it, or guard it at app level (a module-level flag outside components for true one-time app initialisation).

## How it works internally

In development builds, React checks whether a fiber is inside a Strict Mode subtree (a mode flag set on the fiber). For such fibers, the render code path invokes the component function a second time with the same props and state; for class components it double-invokes the constructor, `render` and other render-phase lifecycles. After the initial commit, React walks the newly mounted fibers and runs their passive and layout effects' destroy functions, then their create functions again, before continuing. Production builds strip these code paths, so they add no cost there.

```mermaid title="Mount sequence for one component under Strict Mode"
sequenceDiagram
  participant R as React
  participant C as Component
  participant E as Effect
  R->>C: render (call 1)
  R->>C: render (call 2, result kept)
  R->>R: commit DOM
  R->>E: setup
  R->>E: cleanup
  R->>E: setup
```

## In real systems

- Most teams keep Strict Mode on permanently at the root. Its value is catching regressions as code is written, not a one-time audit.
- When adopting it in a large app, wrap subtrees one at a time and fix effects that lack cleanup; many turn out to be real leaks in navigation flows.
- Third-party widgets (maps, charts, editors) are the most common breakage. The fix is the same pattern: create the instance in setup, destroy it in cleanup.
- Libraries such as TanStack Query and React Router are written to be Strict-Mode-safe; duplicated requests are deduplicated by their caches.

## Trade-offs and alternatives

Strict Mode costs some confusion and noise in development: doubled logs, doubled requests in the Network tab, and occasional double-fired breakpoints. It does not cost anything in production.

The alternative — leaving it off — means relying on code review to find impure renders and missing cleanups. Those bugs appear in production as memory leaks, duplicate subscriptions and inconsistent UI under concurrent features, and they are much harder to reproduce there. Turning Strict Mode off is reasonable only temporarily, for example to isolate whether a bug is caused by the double run while you investigate.

## Common mistakes

1. **Believing Strict Mode affects production.** It does not; doubled renders in development tell you nothing about production render counts.
2. **Using a `useRef` flag to run an effect "only once".** It suppresses the warning sign while keeping the bug; add cleanup instead.
3. **Mutating state inside an updater** (`setItems(items => { items.push(x); return items; })`). Strict Mode pushes twice; return a new array.
4. **Assuming an empty dependency array means "runs once ever".** It means "set up after mount, clean up on unmount". Strict Mode simulates an extra unmount and mount.
5. **Removing `<StrictMode>` to stop duplicate analytics events.** The event belongs in an event handler or needs proper deduplication; production will double it too when the component remounts.

## Interview perspective

**"Why does my effect run twice in development?"** Because Strict Mode runs setup, cleanup, setup on mount to verify the cleanup undoes the setup. It is development-only. The fix is to write correct cleanup, not to suppress the second run.

**"What does Strict Mode double-invoke?"** Component bodies; state initialisers, updaters and reducers; `useMemo` callbacks; class constructors and render-phase lifecycles; plus an extra effect and ref-callback cycle on mount. Mentioning the React 19 ref callback cycle is a strong signal.

**"How does Strict Mode relate to concurrent rendering?"** Concurrent rendering may render without committing and may remount components; Strict Mode simulates both so that code is ready for them.

```quiz
Q: Under Strict Mode, an effect logs "connect", "disconnect", "connect" on mount. What does this tell you?
- [ ] React has a bug and mounted the component twice
- [x] React ran the extra development setup-cleanup-setup cycle, and the effect's cleanup is in place
- [ ] The dependency array is missing
- [ ] The component will also connect twice in production
> The extra cycle runs only in development and only on mount. A balanced connect/disconnect pair shows the cleanup works, so the final state is one connection, as in production. A missing dependency array would cause re-runs after every render, not this specific pattern.
```

```quiz
Q: An updater is written as `setTodos(t => { t.push(newTodo); return [...t]; })`. What happens under Strict Mode?
- [ ] Nothing unusual; it returns a new array
- [x] The updater runs twice and pushes into the previous array twice, mutating old state
- [ ] React throws an error for mutating state
- [ ] The todo is added once because React ignores the first call
> Returning a copy is not enough: `t.push` mutates the previous state before copying. Strict Mode calls the updater twice with the same `t`, so the old array gets two pushes. The pure form is `t => [...t, newTodo]`.
```

## Practice

1. Take a component that adds a `window` `resize` listener in an effect. Remove its cleanup, run it under Strict Mode, and count how many times the handler fires per resize. Restore the cleanup and confirm it fires once.
2. Write a `useInterval(callback, ms)` hook and verify under Strict Mode that only one interval is ever running.
3. Convert the `Profile` example to use `AbortController` so that the first request is cancelled rather than ignored. What happens to the promise of the aborted fetch?

## Quick revision {#quick-revision}

- `<StrictMode>` adds development-only checks; zero effect in production.
- Double-invokes: component bodies, state initialisers, updaters, reducers, `useMemo` callbacks, class constructor/render.
- On mount: effect setup → cleanup → setup; React 19 also does this for ref callbacks.
- Correct code: second run is invisible; final state equals a single mount.
- React 19: `useMemo`/`useCallback` reuse first-render results during the second render; logs from both renders print (dimmed in DevTools).
- Fix by making render and updaters pure and writing symmetric cleanup; never by ref flags or removing Strict Mode.
- Can wrap subtrees for gradual adoption; cannot be turned off for a nested part.

## Key takeaways {#key-takeaways}

- Strict Mode is a development-time fire drill that simulates the repeated renders and remounts React performs in real use.
- Doubled logs and doubled effect runs are expected behaviour, not production render counts.
- An effect is correct when setup, cleanup, setup leaves the same state as one setup.
- Every bug Strict Mode reveals — impure render, mutating updater, missing cleanup — would eventually appear in production.
- Leave it on, and fix what it reports.
