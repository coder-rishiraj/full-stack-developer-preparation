---
summary: Every component that reads a context re-renders when the provider's value changes, so how you shape and provide that value decides how much of your app re-renders. You will learn exactly what triggers context re-renders, and how splitting contexts, memoizing values and the children pattern keep updates targeted.
difficulty: advanced
minutes: 40
objectives:
  - Explain precisely when a context change re-renders a component and why `memo` does not stop it
  - Diagnose unnecessary re-renders caused by an object or function created inline as a provider value
  - Memoize a provider value with `useMemo` and `useCallback` and justify each dependency
  - Split a context by update frequency or by state versus actions
  - Decide when a context has outgrown its design and a store with selectors fits better
---

## Introduction

Context is cheap to read but can be expensive to change. When a provider's value changes, React re-renders **every component that reads that context**, anywhere below the provider. In a small app with a theme toggle that is nothing. In a large app where one context holds the user, the cart, the notification count and a dozen functions, a single keystroke that updates one field can re-render hundreds of components that only cared about another field.

None of this is a flaw to work around blindly. It follows from three simple rules, and once you know them you can predict exactly what re-renders and shape your contexts so that updates reach only the components that need them. This lesson covers those rules, then the three main techniques: memoizing the value, splitting contexts, and keeping the provider's state away from children that do not read it. It ends with the pitfalls that catch even experienced teams.

## Before you start

- **Context basics** — creating, providing and consuming context. See [[b4-context-api]].
- **Why components re-render** — state changes, parent re-renders, context changes. See [[b4-why-rerenders]].
- **Referential equality** — `Object.is` compares objects by identity, not contents. See [[b4-referential-equality]].
- **`memo`, `useMemo`, `useCallback`** — the tools for skipping renders and keeping identities stable. See [[b4-react-memo]], [[b4-usememo]] and [[b4-usecallback]].

## The intuition

Think of a provider as a radio station and each reading component as a radio tuned to it. Whenever the station broadcasts a "new value" signal, every tuned radio turns on and re-renders, whether or not the part of the message it cares about changed. Two things decide how noisy the app is: **how often the station broadcasts** (does the value change only when it really should?) and **how many radios are tuned to it** (does one station carry everything, or are there separate stations for separate topics?). The techniques in this lesson tune exactly those two dials.

The analogy stops at one point: React does not broadcast on a timer. It compares the new value with the old one on each provider render, and only broadcasts if they differ by identity.

## Context Re-render Behavior {#b4-context-rerenders}

Context re-render behaviour comes down to three rules.

**Rule 1: a reader re-renders when the nearest provider's `value` changes, compared with `Object.is`.** On each render of the provider, React compares the new `value` with the previous one. Primitives (`'dark'`, `3`) compare by value. Objects, arrays and functions compare by **identity**: two objects with identical contents are different values if they are different objects.

**Rule 2: the update reaches readers even through `memo`.** React finds every component below the provider that read this context and re-renders it, even when a parent in between was skipped by `memo`. `memo` compares props; context is not a prop, so `memo` cannot block it.

**Rule 3: there is no partial subscription.** A component that reads `{ user, cart }` but only uses `user` still re-renders when `cart` changes, because the whole value is a new object. React's built-in `useContext` has no selector.

There is a fourth fact that is not about context but explains most surprises: **when a component re-renders, its children re-render too** unless they are memoized or passed in from outside (see the children pattern below). A provider usually lives inside a component with state, so a state change re-renders that component, its JSX children re-render as normal children, *and* context readers re-render through propagation.

The next program demonstrates Rule 1 and the inline-object problem. `Avatar` is wrapped in `memo`, reads a `UserContext`, and only uses `user`. The provider holds a second, unrelated piece of state, `ticks`. We change `ticks` and then the user, once with a plain object literal as `value` and once with a memoized value:

```jsx title="inline-vs-memo.jsx"
import { createContext, useContext, useState, useMemo, memo } from 'react';

const UserContext = createContext(null);

const Avatar = memo(function Avatar() {
  const { user } = useContext(UserContext);
  console.log('Avatar render', user.name);
  return <p>{user.name}</p>;
});

function UserProvider({ memoize, children }) {
  const [user, setUser] = useState({ name: 'Ada' });
  const [ticks, setTicks] = useState(0);
  const plain = { user, setUser };
  const memoed = useMemo(() => ({ user, setUser }), [user]);
  return (
    <UserContext value={memoize ? memoed : plain}>
      {children}
      <button onClick={() => setTicks(ticks + 1)}>Tick ({ticks})</button>
      <button onClick={() => setUser({ name: 'Grace' })}>Rename</button>
    </UserContext>
  );
}

export default function App() {
  const [memoize, setMemoize] = useState(false);
  return (
    <>
      <label>
        <input type="checkbox" checked={memoize}
          onChange={(e) => setMemoize(e.target.checked)} />
        Memoize value
      </label>
      <UserProvider key={String(memoize)} memoize={memoize}>
        <Avatar />
      </UserProvider>
    </>
  );
}
```

Run it with the checkbox off, click "Tick" once and "Rename" once. Then tick the checkbox (the `key` remounts the provider so it starts fresh) and repeat. The console shows this (checked with React 19.2; Strict Mode in development may double each line):

```output
Avatar render Ada
Avatar render Ada
Avatar render Grace
Avatar render Ada
Avatar render Grace
```

The first three lines are the unmemoized run. The second line is the wasted render: clicking "Tick" re-rendered `UserProvider`, which built a new `{ user, setUser }` object; `Object.is` saw a new value, so `Avatar` re-rendered even though `user` had not changed. The last two lines are the memoized run: "Tick" produced the *same* object from `useMemo`, so nothing propagated, and only "Rename" re-rendered `Avatar`.

Notice also that `Avatar` is passed as `children` from `App`. When `UserProvider` re-renders, the `children` element is the same object it received from `App`, so React does not re-render `Avatar` as a normal child. The only way it could re-render was through context, which isolates the effect we are measuring.

### What "re-render" costs

A re-render runs the component function and diffs its output; if the output is the same, the DOM is not touched. For a few small components this is microseconds. It becomes a real problem when a frequently-changing value (typing, scrolling, a timer, a WebSocket feed) sits in a context read by many components, or by a few expensive ones such as large lists or charts. Measure with the React DevTools Profiler before optimising (see [[b4-profiling-render-performance]]): its "Why did this render?" option reports "Context changed" for context-triggered renders.

## Memoizing Context Values {#b4-memo-context-values}

**Memoizing a context value** means making the provider pass the *same object* across renders unless the data inside it really changed. It fixes the most common context performance bug: an object or function literal written directly in `value`.

```jsx
// New object and new function on every render of the provider.
<CartContext value={{ items, addItem: (item) => setItems([...items, item]) }}>
```

Every render of the component that owns this provider, for whatever reason, creates a new object, so every reader re-renders. The fix has two parts:

```jsx title="CartProvider.jsx"
import { createContext, useCallback, useMemo, useState } from 'react';

export const CartContext = createContext(null);

export function CartProvider({ children }) {
  const [items, setItems] = useState([]);

  // Functional update: addItem does not need `items` in its closure,
  // so it can keep the same identity forever.
  const addItem = useCallback((item) => {
    setItems((prev) => [...prev, item]);
  }, []);

  const value = useMemo(() => ({ items, addItem }), [items, addItem]);

  return <CartContext value={value}>{children}</CartContext>;
}
```

`useCallback` gives `addItem` a stable identity. Writing the update as `setItems((prev) => ...)` matters: if `addItem` read `items` directly, it would need `items` as a dependency and would change on every addition. `useMemo` then builds the value object and returns the same object until `items` or `addItem` changes. State setters from `useState` and `dispatch` from `useReducer` are already stable, so they never need wrapping and can be listed as dependencies without effect.

What memoization does **not** do is equally important. It prevents re-renders caused by the provider's *owner* re-rendering for an unrelated reason. It does nothing when the data really changes: when `items` changes, every reader of `CartContext` re-renders, including components that only call `addItem`. That second problem needs splitting.

### When memoizing the value is worth it

Memoizing a context value is cheap and the benefit is broad, because one unstable value can re-render many distant readers. That makes it one of the clearer cases for manual memoization; the React documentation itself recommends it for providers that pass objects or functions. It is not needed when the value is a primitive (`value={theme}` with a string compares by value), or when the provider's owner re-renders only when the value changes anyway.

### The React Compiler

The **React Compiler** (stable since October 2025, version 1.0) memoizes values and callbacks automatically at build time, including objects written inline in JSX. In a project that uses it, the inline `{ items, addItem }` gets the same stable identity without hand-written `useMemo`. It does not change Rule 3: when `items` really changes, every reader still re-renders. See [[b4-react-compiler]].

## Splitting Contexts {#b4-splitting-contexts}

**Splitting a context** means replacing one context that carries several values with several contexts that each carry values which change together. Because readers re-render whenever *their* context changes, a component that reads only a slow-changing context is unaffected by updates to a fast-changing one.

There are two standard ways to split.

### Split by concern or update frequency

If one `AppContext` holds `{ user, theme, notifications }`, a new notification re-renders every component that reads the theme. Separate contexts (`UserContext`, `ThemeContext`, `NotificationsContext`) mean each reader re-renders only for its own concern. Values that change at very different rates, such as a rarely-changing user and a once-a-second clock, should never share a context.

### Split state from actions

Many components only *change* state and never display it: an "Add" button, a "Clear" link, a toolbar. If they read a context that also holds the state, they re-render on every state change. Putting the updater functions in their own context fixes that, because the functions never change.

The next program uses `useReducer`, whose `dispatch` is stable, with two contexts. Click "Increment" twice:

```jsx title="split-state-dispatch.jsx"
import { createContext, useContext, useReducer, memo } from 'react';

const CountContext = createContext(0);
const DispatchContext = createContext(null);

function reducer(count, action) {
  return action === 'inc' ? count + 1 : count;
}

function CounterProvider({ children }) {
  const [count, dispatch] = useReducer(reducer, 0);
  return (
    <DispatchContext value={dispatch}>
      <CountContext value={count}>{children}</CountContext>
    </DispatchContext>
  );
}

const Display = memo(function Display() {
  const count = useContext(CountContext);
  console.log('Display render', count);
  return <p>Count: {count}</p>;
});

const IncrementButton = memo(function IncrementButton() {
  const dispatch = useContext(DispatchContext);
  console.log('Button render');
  return <button onClick={() => dispatch('inc')}>Increment</button>;
});

export default function App() {
  return (
    <CounterProvider>
      <Display />
      <IncrementButton />
    </CounterProvider>
  );
}
```

```output
Display render 0
Button render
Display render 1
Display render 2
```

`IncrementButton` rendered once, at mount, and never again: its context value, `dispatch`, is the same function on every render, so changes to the count never reach it. `Display` re-renders on each increment, as it should. Had both lived in one context with `{ count, dispatch }`, the button would have re-rendered every time.

A good provider module hides the split behind two custom hooks, `useCount()` and `useCounterActions()`, so callers do not need to know there are two contexts. The same split works with `useState`: put the state in one context and an object of stable functions (memoized with `useMemo` and an empty dependency array, using functional updates) in another.

### How far to split

Split along lines of **independent change**, not by individual field. Ten one-field contexts mean ten providers and ten hooks for little gain if those fields change together. A useful check: if two values always change in the same update, they can share a context. If one changes much more often, or is read by a different set of components, separate them.

```mermaid title="One context vs split contexts"
flowchart LR
  subgraph One["Single context"]
    P1["Provider: count + dispatch"] --> D1["Display"]
    P1 --> B1["Button (re-renders on every count change)"]
  end
  subgraph Split["Split contexts"]
    PC["CountContext"] --> D2["Display"]
    PD["DispatchContext (stable)"] --> B2["Button (renders once)"]
  end
```

## The children pattern

One more technique is about the provider's *owner*, not the value. If the state lives in the same component that writes out the whole subtree inline, every state change re-renders that entire subtree as ordinary children, whether or not they read the context:

```jsx
function App() {
  const [count, setCount] = useState(0);
  return (
    <CountContext value={count}>
      <Static />   {/* re-renders on every count change */}
      <Reader />
    </CountContext>
  );
}
```

Moving the state into a dedicated provider component that receives the subtree as `children` stops that. The `children` elements were created by the parent, which did not re-render, so React reuses them; only context readers update. Checked with React 19.2, the inline version logs `Static render` on every update, while the `children` version logs it only at mount. This is why libraries ship `SomethingProvider` components rather than asking you to put state and provider in your root component.

## Context Pitfalls {#b4-context-pitfalls}

**Context pitfalls** are the recurring ways context hurts performance or correctness. Each one is easy to fall into and easy to fix once recognised.

**1. An inline object or function as `value`.** The most common one, covered above: `value={{ user, logout }}` is new on every render of the owner. Fix with `useMemo`/`useCallback`, or rely on the React Compiler.

**2. One "god context" for the whole app.** A single `AppContext` with every piece of global state means any change anywhere re-renders every reader. Split by concern and frequency. If many components each need a different slice of a large, often-changing object, that is the signal to move that state to a store with selectors, such as [[b4-zustand]] or [[b4-redux]], which re-render a component only when its selected slice changes.

**3. High-frequency values in context.** Mouse position, scroll offset, input text on every keystroke, animation frames or live prices broadcast through context re-render all readers many times per second. Keep such values local, pass them to the one component that needs them, or use a store or a ref-based subscription. For truly external sources, React's `useSyncExternalStore` lets a component subscribe with a selector-like snapshot.

**4. Expecting `memo` to block context updates.** `memo` compares props only. A memoized component that reads a context re-renders whenever that context changes. To stop it, change what it reads (split the context), not how it is wrapped.

**5. Destructuring to "subscribe to one field".** `const { user } = useContext(AppContext)` still subscribes to the whole value. Destructuring happens after React has decided to re-render. A common workaround is to read the context in a thin wrapper and pass the one field into a `memo` child as a prop; the wrapper still re-renders, but the expensive child is skipped when its field is unchanged:

```jsx title="selector-wrapper.jsx"
import { createContext, useContext, memo } from 'react';

const AppContext = createContext({ user: { name: 'Ada' }, cartCount: 0 });

const ExpensiveProfile = memo(function ExpensiveProfile({ user }) {
  return <p>Profile of {user.name}</p>;
});

function ProfileContainer() {
  const { user } = useContext(AppContext); // re-renders on any change
  return <ExpensiveProfile user={user} />;  // skipped unless `user` changed
}

export default function App() {
  return <ProfileContainer />;
}
```

**6. Unstable values that break effects downstream.** If a context provides a function that is recreated every render, consumers that list it in an effect's dependencies re-run the effect every render, sometimes causing request loops. Stable callbacks in the provider fix this at the source.

**7. A provider placed too high.** A provider at the app root for state that one page uses makes the whole app share its updates and keeps the state alive across navigation. Place providers just above the components that need them, as with [[b4-state-colocation]].

**8. Optimising without measuring.** Many contexts change rarely (theme, locale, auth). Splitting and memoizing them gives no visible gain. Use the Profiler to find contexts that really cause slow commits, then fix those.

## In real systems

Libraries designed around context follow these rules closely. React Router and TanStack Query put a stable object (the router, the query client) in context and let components subscribe to the changing parts separately, so the context itself rarely changes. Zustand and Redux's `react-redux` pass a stable store through context and use `useSyncExternalStore` with selectors, so a change re-renders only components whose selected slice changed. Design systems split theme tokens from per-component state. In application code, the common shape is a small number of providers, each memoized, with state and actions split where buttons and forms would otherwise re-render on every change.

## Trade-offs and alternatives

| Technique | Fixes | Cost |
|---|---|---|
| `useMemo`/`useCallback` on the value | Re-renders when the owner re-renders for unrelated reasons | A few lines; dependencies to maintain (or use the React Compiler) |
| Children pattern (provider component) | Non-reading children re-rendering with the provider's state | Almost none |
| Split state and actions | Action-only components re-rendering on data changes | Two contexts and two hooks |
| Split by concern | Readers of one concern re-rendering for another | More providers |
| Store with selectors | Many readers each needing different slices of fast-changing state | A dependency and a new pattern |

## Common mistakes

- **Wrapping every consumer in `memo` to fix context re-renders.** It does nothing for the context-triggered render. Fix the value or split the context.
- **Memoizing the value but not the functions inside it.** `useMemo(() => ({ items, add }), [items, add])` with an unstable `add` recomputes every render. Stabilise `add` with `useCallback` and functional updates.
- **Forgetting a dependency in the value's `useMemo`.** Readers then see stale data. Keep the `react-hooks/exhaustive-deps` lint rule on.
- **Splitting into one context per field.** Adds boilerplate with no gain when fields change together.

## Interview perspective

A classic question: "Why does my memoized component re-render when I change unrelated state in the provider?" The answer is the inline object: a new `value` every render fails `Object.is`, and context bypasses `memo`. Then give the fix, `useMemo` for the value and `useCallback` for functions, and mention the React Compiler.

The follow-up is usually "and when the data really changes?" Explain that context has no selectors, so every reader re-renders, and that splitting (state versus dispatch, or by concern) limits the blast radius. A strong candidate knows when to stop: for large, frequently-changing state with many slice readers, a store such as Zustand or Redux with selectors is the better design, because it subscribes components to slices.

You may also be asked why a library provider takes `children`. Answer with the children pattern: elements created by the parent are reused, so only context readers re-render.

## Practice

1. Run the inline-versus-memo program. Remove `setUser` from the value and replace it with an inline `rename` function in the memoized version. What must you add so that "Tick" still causes no `Avatar` render?
2. Convert a single `TodosContext` with `{ todos, addTodo, toggleTodo }` into a state context and an actions context, with `useTodos()` and `useTodoActions()` hooks. Log renders of an "Add" button before and after.
3. A dashboard shows a live clock and a user menu, both read from one `AppContext`. Profile it, then propose the smallest change that stops the menu re-rendering every second.

```quiz
Q: A provider passes `value={{ user, logout }}` and its owner re-renders because of an unrelated state change. `user` and `logout` are unchanged. What happens to a `memo`-wrapped component that reads the context?
- [ ] Nothing; `memo` sees no prop change and skips it
- [x] It re-renders, because the value is a new object and context updates bypass `memo`
- [ ] It re-renders only if it destructures `logout`
- [ ] React warns and reuses the previous value
> The object literal is a new object each render, so `Object.is` reports a change. Context propagation re-renders every reader regardless of `memo`, which only compares props. Destructuring happens after the decision to render.
```

```quiz
Q: Which change stops a button that only dispatches actions from re-rendering when the count changes?
- [ ] Wrap the button in `memo`
- [ ] Wrap the provider value in `useMemo` with `[count]`
- [x] Put `dispatch` in its own context, separate from `count`
- [ ] Read the context with `use` instead of `useContext`
> The button re-renders because it reads a context whose value includes `count`. `dispatch` is stable, so a context holding only `dispatch` never changes and the button is never re-rendered by it. `memo` cannot block context updates, and `useMemo` with `[count]` still changes whenever `count` does.
```

## Quick revision {#quick-revision}

- A reader re-renders when the nearest provider's `value` changes by `Object.is`; objects compare by identity.
- Context updates reach readers even through `memo` parents; `memo` compares props only.
- No partial subscription: reading one field still subscribes to the whole value.
- Inline `value={{ ... }}` creates a new object every render: memoize with `useMemo`, and stabilise functions with `useCallback` plus functional updates.
- `useState` setters and `useReducer`'s `dispatch` are already stable.
- Split contexts by independent change: state versus actions, and fast versus slow values.
- Provider components that take `children` stop non-reading children from re-rendering with the provider's state.
- High-frequency or slice-read global state belongs in a store with selectors (Zustand, Redux) or `useSyncExternalStore`.
- The React Compiler (1.0) auto-memoizes inline values but cannot add selectors.
- Measure with the React DevTools Profiler before optimising.

## Key takeaways {#key-takeaways}

- Context re-renders every reader whenever the value's identity changes, and nothing in between can block it.
- Most wasted context renders come from an unstable value object; memoizing it is cheap and effective.
- Real data changes still reach every reader, so split contexts along lines of independent change.
- Keep a provider's state in a provider component that renders `children`.
- When many components need different slices of fast-changing state, a store with selectors is the right tool.
