---
summary: React assumes your components are pure functions of their props, state and context, so it can call them whenever, as often, and in whatever order it likes. You will learn exactly what "pure" means for a component, why React depends on it, and how to move side effects out of render into event handlers and effects.
difficulty: intermediate
minutes: 40
objectives:
  - Explain what makes a React component pure and why React relies on purity
  - Identify side effects hidden inside a render function, including mutation of props and shared variables
  - Distinguish local mutation (allowed) from mutation of pre-existing values (not allowed)
  - Move a side effect from render into an event handler or an effect, and justify the choice
  - Predict how an impure component misbehaves under Strict Mode and concurrent rendering
---

## Introduction

Suppose a component prints "Tea cup for guest #1", "#2", "#3" by incrementing a counter every time it renders. On your machine it looks fine. Then a teammate wraps the app in `<StrictMode>` and the same page prints "#2", "#4", "#6". Nothing about the data changed. The only thing that changed is **how many times React called your function**.

That surprise is the subject of this lesson. React's whole design rests on one assumption: a component, given the same inputs, returns the same output and changes nothing outside itself while doing so. In other words, **rendering is pure**. When that assumption holds, React is free to render a component twice, throw a render away halfway, render a low-priority update later, or skip rendering entirely and reuse a previous result. When it does not hold, every one of those optimisations becomes a source of bugs.

You meet this idea constantly in real React code: in the rule "don't call `setState` during render", in the Strict Mode double render, in the React Compiler's assumptions, and in every interview question about concurrent rendering. The goal here is to understand the rule well enough that you never need to memorise its consequences.

## Before you start

- **Components and JSX** — what a function component is and what it returns. See [[b4-component-model]] and [[b4-jsx]].
- **Props and state** — the inputs a component receives. See [[b4-props]] and [[b4-state]].
- **Pure functions in JavaScript** — the general definition. See [[b1-pure-functions]] and [[b1-side-effects]].
- **The render and commit phases** — helpful but not required; this lesson recaps what it needs. See [[b4-rendering-lifecycle]].

## The intuition

Think of a component as a **recipe**, and rendering as reading the recipe to tell React what the dish should look like. Reading a recipe twice should not bake two cakes. Reading it and then being interrupted should not leave half a cake in the oven. The actual cooking (changing the page, talking to a server, starting a timer) happens later, in a separate step React controls.

React splits every update into two phases:

1. **Render phase** — React calls your components to compute *what the UI should be*. This produces a description (React elements), not DOM changes.
2. **Commit phase** — React applies the difference to the DOM, then runs effects.

Only the commit phase is allowed to change the world. The render phase is a calculation. A calculation can be repeated or abandoned at no cost — but only if it has no side effects. That is why React needs purity.

## What "pure" means for a component

A function is **pure** when it has two properties:

1. **Same inputs, same output.** Given the same arguments, it always returns the same result. `double(3)` is always `6`.
2. **No side effects.** It does not change anything that existed before it was called: no writing to outer variables, no mutating its arguments, no network calls, no DOM changes.

For a React component, the "inputs" are its **props**, its **state** and any **context** it reads. The "output" is the JSX it returns. So a pure component is one where:

- the JSX depends only on props, state and context, and
- calling it changes nothing that React, the browser or other components can observe.

Here is the smallest pure component:

```jsx title="Greeting.jsx"
function Greeting({ name }) {
  return <h1>Hello, {name}</h1>;
}

export default function App() {
  return <Greeting name="Ada" />;
}
```

Call `Greeting({ name: 'Ada' })` a thousand times and you get a thousand identical descriptions of an `<h1>`. Nothing else in the program notices. This is the shape every component should have, however large it grows.

### Local mutation is fine

Purity is about *pre-existing* values. A component is free to create a fresh array or object during render and mutate it as much as it likes, because nobody else can see it yet. This is called **local mutation**.

```jsx title="TeaGathering.jsx"
function Cup({ guest }) {
  return <li>Tea cup for guest #{guest}</li>;
}

export default function TeaGathering() {
  const cups = []; // created during this render, owned only by it
  for (let i = 1; i <= 3; i++) {
    cups.push(<Cup key={i} guest={i} />);
  }
  return <ul>{cups}</ul>;
}
```

`cups.push` is a mutation, but `cups` was born inside this call. If React calls `TeaGathering` again, it creates a new `cups` array; the old one is garbage. No observer can tell the function ran twice. Contrast that with pushing into an array declared *outside* the component — that array survives between renders, so a second call leaves visible traces.

### What counts as an input

Reading values that are not props, state or context makes output depend on something React does not track. The common offenders:

| Read during render | Why it breaks purity |
|---|---|
| A module-level `let` that something mutates | Output changes without React knowing it should re-render |
| `Date.now()`, `Math.random()` | Different output on every call, including Strict Mode's second call and server vs client in hydration |
| `ref.current` | Refs are mutable boxes; React does not re-render when they change, so the UI can show stale values |
| `window.innerWidth`, `localStorage` | External, mutable, and absent on the server |

Reading these is not always a crash, but it means the same props and state can produce different UI. The fixes are covered in the next section: put changing values in state, read external stores with `useSyncExternalStore`, and compute random or time-based values in an event or effect, or once with a lazy initialiser (`useState(() => Math.random())`).

## Why React depends on purity

Purity is not a style preference. Several concrete features would be impossible without it.

**Strict Mode double rendering.** In development, `<StrictMode>` calls each component function twice and keeps one result. If your component is pure, the two results are identical and you notice nothing. If it is impure, the extra call exposes the bug immediately rather than months later. See [[b4-strict-mode]].

**Interruptible rendering.** Since React 18, a render triggered by a transition can be paused when something more urgent (a keystroke) arrives, and the partial work is thrown away. React may then start the component again from scratch. A component that already sent an analytics event or mutated a shared cache during the abandoned attempt has done so for a UI the user never saw. See [[b4-modern-rendering]] and [[b4-interruptible-rendering]].

**Skipping work.** `React.memo`, `useMemo` and the React Compiler reuse a previous result when inputs have not changed. That is only correct if the result depends *only* on those inputs. If a component secretly reads a global, a cached result will be stale. See [[b4-react-memo]] and [[b4-react-compiler]].

**Server rendering and hydration.** The same component runs on the server to produce HTML and in the browser to attach to it. If render reads `Math.random()` or `window`, the two outputs differ and React reports a hydration mismatch. See [[b4-hydration-mismatches]].

The pattern behind all four is the same: React wants to treat a render as a disposable calculation. Purity is what makes it disposable.

## Side Effects During Render {#b4-render-side-effects}

A **side effect** is anything a function does besides returning a value: changing a variable that outlives the call, mutating an argument, writing to the DOM, logging analytics, starting a timer, sending a request, or setting state. In React, side effects are necessary — an app that changes nothing is useless — but they must not happen *while the component is rendering*. They belong in **event handlers** (which run because the user did something) or in **effects** (which run after React commits to the screen).

This section shows what goes wrong when side effects leak into render, and where each kind should live instead.

### Example: mutating a variable outside the component

```jsx title="ImpureCups.jsx"
import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';

let guest = 0; // lives outside every render

function Cup() {
  guest = guest + 1; // side effect: changes a pre-existing variable
  return <h2>Tea cup for guest #{guest}</h2>;
}

function App() {
  return (
    <>
      <Cup />
      <Cup />
      <Cup />
    </>
  );
}

const container = document.createElement('div');
createRoot(container).render(
  <StrictMode>
    <App />
  </StrictMode>
);
setTimeout(() => console.log(container.textContent), 20);
```

```output
Tea cup for guest #2Tea cup for guest #4Tea cup for guest #6
```

Without `<StrictMode>` the same code prints `#1`, `#2`, `#3`, which is exactly why the bug is dangerous: it looks correct until React calls the function a different number of times. Strict Mode calls each `Cup` twice in development; each call increments `guest`, and the second call's output is the one kept. In production the same drift appears whenever React re-renders a `Cup` for any reason — after a parent update the numbers would keep climbing.

The fix is to make the number an input:

```jsx title="PureCups.jsx"
function Cup({ guest }) {
  return <h2>Tea cup for guest #{guest}</h2>;
}

export default function App() {
  return (
    <>
      <Cup guest={1} />
      <Cup guest={2} />
      <Cup guest={3} />
    </>
  );
}
```

```output
Tea cup for guest #1Tea cup for guest #2Tea cup for guest #3
```

That output is the rendered text under Strict Mode as well: the component now depends only on its props, so the second call returns the same thing.

### Example: mutating props or state

Props and state are **snapshots** that React and the parent still hold. Mutating them changes data other code is relying on.

```jsx title="SortedList.jsx"
function SortedList({ items }) {
  items.sort(); // BUG: sorts the parent's array in place
  return <ul>{items.map(i => <li key={i}>{i}</li>)}</ul>;
}
```

`Array.prototype.sort` mutates the array it is called on. The parent's array is now reordered behind its back, and if the parent later compares old and new arrays (for `memo`, or to decide whether something changed) it sees the same reference with different contents. Copy first — `[...items].sort()` — or use the non-mutating `items.toSorted()` (ES2023). The same rule applies to state: never `state.push(x)`; create a new array. See [[b4-state-immutability]].

### Example: setting state during render

```jsx title="Loop.jsx"
function Counter() {
  const [count, setCount] = useState(0);
  setCount(count + 1); // schedules another render, which schedules another...
  return <p>{count}</p>;
}
```

Every render schedules a new render. React stops this after a limit and throws "Too many re-renders". There is one narrow, deliberate exception: a component may set *its own* state during render behind a condition that stops repeating, to adjust state when a prop changes. Even then, the better answer is usually to compute the value directly during render instead of storing it — see [[b4-derived-state]].

### Example: logging and analytics

```jsx title="Tracked.jsx"
function ProductPage({ id }) {
  sendAnalytics('product_view', id); // runs on every render attempt
  return <h1>Product {id}</h1>;
}
```

This fires twice per render in Strict Mode, again for every parent re-render, and also for renders React discards. The event should fire once per *time the page is shown*, which is what an effect expresses:

```jsx title="TrackedFixed.jsx"
function ProductPage({ id }) {
  useEffect(() => {
    sendAnalytics('product_view', id);
  }, [id]); // after commit, and again only when id changes
  return <h1>Product {id}</h1>;
}
```

Plain `console.log` during render is a harmless special case — useful for debugging, and expected to appear twice under Strict Mode. React 19 dims the second call's logs in the browser console when React DevTools is installed; in other consoles (including Node) both lines print normally.

### Where side effects belong

Ask *what caused* the side effect.

| Cause | Where the code goes | Example |
|---|---|---|
| A specific user action | Event handler | Submit a form, add to cart, send a chat message |
| The component being on screen, or a value changing while it is | `useEffect` (with cleanup) | Subscribe to a socket, sync a third-party widget, log a page view |
| Needs DOM measurement before paint | `useLayoutEffect` | Position a tooltip |
| Nothing — it is a computation | Render (it is not a side effect) | Filter a list, format a date passed as a prop |

Event handlers do not need to be pure: they run once per action, never during render. Prefer them whenever the effect is tied to an action, because then you know exactly when it runs. Reach for `useEffect` only when there is no event — when the code must run *because the component is displayed*. See [[b4-events-vs-effects]] and [[b4-when-effects-needed]].

> [!MISTAKE] "It works in production, so the Strict Mode double call is the problem"
> Turning Strict Mode off hides the symptom, not the bug. The same component will misbehave when a parent re-renders it, when a transition is interrupted, or when the React Compiler caches it. Fix the side effect instead.

## How it works internally

When state changes, React marks the component's fiber (its internal bookkeeping node; see [[b4-fiber]]) as needing work and schedules a render. During the render phase it walks the tree, calls each component that needs updating, and builds a **work-in-progress tree** next to the current one. Nothing in the DOM changes yet.

If a higher-priority update arrives during a transition render, React can **discard** the work-in-progress tree and start again later. If the render completes, React enters the **commit phase**: it applies DOM mutations in one synchronous pass, attaches refs, then runs layout effects and, shortly after, passive effects (`useEffect`).

```mermaid title="Where side effects are allowed"
flowchart LR
  T["Trigger: setState, props, context"] --> R["Render phase: call components"]
  R -->|"may repeat or be discarded"| R
  R --> C["Commit phase: update DOM"]
  C --> E["Effects run"]
  H["Event handlers"] --> T
```

The loop on the render node is the key picture: everything inside it may run any number of times, so it must be pure. Commit and effects run once per committed update, and event handlers run once per event — side effects are safe there.

## In real systems

- **Lint rules.** `eslint-plugin-react-hooks` (v6+, with the React Compiler rules) flags common purity violations such as reading or writing `ref.current` during render, calling `setState` unconditionally in render and mutating values that came from props.
- **The React Compiler** assumes components and hooks follow the "Rules of React", purity first among them. It automatically memoises based on inputs; an impure component can show stale UI once compiled. See [[b4-react-compiler]].
- **Data libraries** such as TanStack Query keep fetching out of render by triggering requests from effects or from a cache layer, and expose the result as values you read during render. See [[b4-tanstack-query]].
- **Server rendering** frameworks (Next.js) run your components on the server, where `window` and `localStorage` do not exist. Pure components run unchanged in both places.

## Trade-offs and alternatives

Purity costs some convenience. You cannot "just" fire a request where the data is needed or bump a counter in place; you must route the side effect through a handler or an effect, and you must copy data instead of mutating it. Copying has a small allocation cost, which is negligible for typical UI data but can matter for very large arrays (there, structural-sharing libraries such as Immer help).

In return, React gets to render speculatively, repeat renders to find bugs, cache results, and run the same code on the server. The alternative models — mutable objects observed by a reactivity system, as in MobX or Vue — let you mutate freely but put tracking machinery between you and the data. React deliberately chose the simpler contract: compute from inputs, apply changes later.

## Common mistakes

1. **Incrementing or pushing to module-level variables during render.** Move the value into props or state, or compute it from an index.
2. **Sorting or reversing props in place.** Use `toSorted()`, `toReversed()` or copy first.
3. **Fetching data directly in the component body.** It fires on every render attempt. Use an effect with cleanup, or a data library.
4. **Reading `ref.current` to decide what to render.** Changes to a ref do not re-render, so the UI goes stale. Use state for anything that affects output. See [[b4-ref-vs-state]].
5. **Using `Math.random()` or `Date.now()` for keys or content.** Keys change every render, causing remounts; server and client disagree. Generate ids once (`useId`, or when creating the data).
6. **Treating `useMemo` as a place for side effects.** Its callback runs during render and may run twice in Strict Mode; it must be pure too.

## Interview perspective

**"What does it mean for a React component to be pure?"** A strong answer names both halves: output depends only on props, state and context, and render does not mutate anything that existed before the call. Then give the reason — React may call render multiple times or discard it (Strict Mode, concurrent rendering), and caches results (memo, the compiler).

**"Where do side effects go?"** Event handlers first, for things caused by user actions; `useEffect` for synchronising with external systems because the component is on screen. Mention that event handlers need not be pure.

**"Is `console.log` in render a side effect?"** Technically yes, but harmless; it is the standard example of why logs appear twice in Strict Mode.

**Follow-up: "Is local mutation allowed?"** Yes — mutating objects created during the same render is invisible to everyone else. Mutating props, state or outer variables is not.

```quiz
Q: A component does `const list = []; data.forEach(d => list.push(d.name));` during render, where `data` is a prop. Is this pure?
- [ ] No, because `push` is a mutation
- [x] Yes, because `list` is created during this render and `data` is only read
- [ ] No, because `forEach` has side effects
- [ ] Only if wrapped in `useMemo`
> Purity forbids changing values that existed before the call. `list` is new on every render, so mutating it is local and invisible elsewhere; `data` is only read. The tempting answer confuses "contains a mutation" with "mutates shared state".
```

```quiz
Q: Why does an impure counter show #2, #4, #6 under Strict Mode but #1, #2, #3 without it?
- [ ] Strict Mode renders three extra components
- [x] Strict Mode calls each component function twice in development, so the outer counter is incremented twice per component
- [ ] Strict Mode resets module variables between renders
- [ ] Strict Mode batches the three components into one render
> The double call is deliberate: a pure component gives identical results both times, so only impure ones change. Strict Mode does not add components or reset variables, which is why the counter keeps climbing.
```

```quiz
Q: Where should "send an analytics event when the checkout button is clicked" go?
- [ ] In the component body, before the `return`
- [ ] In a `useEffect` with no dependency array
- [x] In the button's `onClick` handler
- [ ] In `useMemo`
> The side effect is caused by a specific user action, so it belongs in that action's event handler, which runs exactly once per click. The component body runs on every render attempt, and an effect would run on mount and after renders rather than on clicks.
```

## Practice

1. Find three places in a codebase you know where a component reads `Date.now()` or `Math.random()` during render. For each, decide whether it should be state initialised once, a prop, or a value computed in an event.
2. Rewrite `SortedList` above twice: once with `toSorted()`, once with `useMemo` around a copied sort. Explain why `useMemo` is an optimisation here and not a correctness fix.
3. Take the `ImpureCups` example, remove `<StrictMode>`, and add a button in `App` that sets some state. Click it twice and predict the numbers before you run it.

## Quick revision {#quick-revision}

- Pure component: output depends only on props, state, context; render changes nothing pre-existing.
- Render phase computes; commit phase changes the DOM; effects run after commit.
- React may call render twice (Strict Mode), abandon it (transitions), or skip it (memo, compiler) — purity makes all of these safe.
- Local mutation of objects created in the same render is allowed.
- Never mutate props or state; use copies (`toSorted`, spread).
- Never `setState` unconditionally in render — infinite loop.
- Side effects caused by actions go in event handlers; side effects caused by being on screen go in `useEffect` with cleanup.
- `Date.now()`, `Math.random()`, `ref.current`, `window` during render make output unpredictable or break hydration.

## Key takeaways {#key-takeaways}

- React treats a render as a disposable calculation; purity is what lets it repeat, interrupt or cache that calculation.
- "Pure" means same inputs give the same JSX, and nothing that existed before the render is changed.
- Mutating values created during the render is fine; mutating props, state or outer variables is not.
- Event handlers are the first home for side effects; effects are for synchronising with the outside world while a component is displayed.
- Strict Mode's double render exists to surface impurity early; fix the component, not the mode.
