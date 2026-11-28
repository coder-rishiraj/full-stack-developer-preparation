---
summary: Since React 18, rendering is no longer one uninterruptible pass. React batches updates automatically, ranks them by urgency, can pause and abandon low-priority renders, and coordinates loading with Suspense and streaming server rendering. You will learn how this model works, which APIs opt into it, and what it requires from your components.
difficulty: advanced
minutes: 55
objectives:
  - Compare React's legacy synchronous rendering with concurrent rendering and explain what problem the change solves
  - Predict how many renders automatic batching produces, and when flushSync opts out of it
  - Use useTransition and useDeferredValue to keep input responsive during expensive updates
  - Explain how Suspense, streaming SSR and selective hydration fit into the same model
  - Identify code that breaks under concurrent rendering, such as impure renders and tearing external stores
---

## Introduction

Imagine a search box above a list of 20,000 products. Each keystroke filters the list, and rendering the filtered list takes 150 ms. In React 17 and earlier, every keystroke started a render that ran to completion before the browser could do anything else. The user typed "sh", saw the "s" appear late, and the "h" later still. The input felt broken, even though the code was correct.

The problem was not that rendering was slow — some renders are inherently expensive — but that React treated every update as **equally urgent and uninterruptible**. Typing a character and refreshing a 20,000-row list were scheduled the same way.

React 18 introduced a different model, carried forward in React 19. Its main ideas:

- **Automatic batching**: several state updates in the same tick produce one render, wherever they happen.
- **Priorities**: updates are urgent (typing, clicking) or non-urgent (transitions), and React does urgent work first.
- **Interruptible rendering**: a non-urgent render can be paused, and abandoned if newer data makes it obsolete.
- **Suspense**: a component can say "I'm not ready yet", and React shows a fallback while it waits, on the client and when streaming HTML from the server.

These features are often grouped under the name **concurrent rendering**. "Concurrent" here means React can keep several versions of the UI in progress and choose which to finish — it does **not** mean React uses multiple threads. Everything still runs on the browser's single main thread.

## Before you start

- **Pure rendering** — concurrent React may render without committing. See [[b4-pure-rendering]].
- **Reconciliation and Fiber** — how React compares trees and represents units of work. See [[b4-reconciliation]] and [[b4-fiber]].
- **The event loop** — why long JavaScript tasks block input. See [[b1-event-loop]] and [[b1-long-tasks]].
- **State and effects** — `useState` and `useEffect`. See [[b4-usestate]] and [[b4-useeffect]].

## The intuition

Think of a kitchen with one chef (the main thread). In the old model, an order for a 40-dish banquet meant the chef cooked all 40 dishes before looking up — even when a customer at the counter only wanted a glass of water. In the new model the chef cooks the banquet **one dish at a time**, glancing at the counter between dishes. A water order gets served immediately. If the banquet host changes the menu halfway, the chef throws away the half-cooked version and starts on the new one rather than finishing food no one wants.

The analogy has a limit worth stating: the chef never cooks two things at the same instant. React yields between small units of work; it does not run them in parallel.

## Legacy versus concurrent rendering

In **synchronous** (legacy) rendering, once React starts rendering an update it calls every affected component, reconciles, and commits in one uninterrupted JavaScript task. That task blocks the main thread: no input events, no painting, until it finishes.

In **concurrent** rendering, React splits a render into units of work, one per fiber (roughly, per component). Between units it checks whether it has used up its time slice (about 5 ms) or whether higher-priority work has arrived. If so, it **yields** back to the browser, which can handle the keystroke and paint. Later React resumes — or, if the state it was rendering is now stale, discards the work-in-progress and starts again from the latest state.

Two things did not change:

- **Commit is still synchronous.** Once React decides what to show, it applies all DOM changes in one go, so the user never sees a half-updated screen.
- **The component model is the same.** You still write functions that return JSX. What changed is *when and how often* React calls them.

Concurrent rendering is used for updates you mark as non-urgent (transitions, deferred values) and for Suspense. Ordinary updates from a click are still rendered urgently, without yielding. Every React 18+ app created with `createRoot` can use these features; apps still on the removed `ReactDOM.render` (gone in React 19) could not.

## Automatic batching

**Batching** means React groups several state updates into one re-render. React 17 batched only inside React event handlers; updates inside `setTimeout`, promises or native event listeners each caused their own render. Since React 18, with `createRoot`, **all** updates in the same task are batched.

```jsx title="Batching.jsx"
import { useState } from 'react';
import { createRoot } from 'react-dom/client';
import { flushSync } from 'react-dom';

let renders = 0;
let api;

function Counter() {
  const [a, setA] = useState(0);
  const [b, setB] = useState(0);
  renders++;
  console.log(`render #${renders}: a=${a} b=${b}`);
  api = { setA, setB };
  return null;
}

createRoot(document.createElement('div')).render(<Counter />);

setTimeout(() => {
  api.setA(1);
  api.setB(1);
  console.log('handler done');
}, 10);

setTimeout(() => {
  flushSync(() => api.setA(2)); // forces a render right now
  console.log('after flushSync');
  api.setB(2);
}, 20);
```

```output
render #1: a=0 b=0
handler done
render #2: a=1 b=1
render #3: a=2 b=1
after flushSync
render #4: a=2 b=2
```

Walk through it. In the first timeout, two updates are queued; neither renders immediately, so `handler done` prints first, then **one** render shows both new values. In React 17 that timeout would have caused two renders, one of them with the inconsistent state `a=1 b=0`. In the second timeout, `flushSync` tells React to render and commit synchronously before returning, which is why `render #3` appears before `after flushSync`. Use `flushSync` rarely — for example, when you must measure the DOM right after an update — because it defeats batching.

The practical consequence: after calling `setState`, the variable in your current function still holds the old value. State is a snapshot per render; see [[b4-state-snapshots]] and [[b4-state-update-batching]].

## Urgent and non-urgent updates

React assigns every update a priority, internally called a **lane**. Updates from discrete user input (click, keypress) are urgent. You can mark an update as non-urgent by wrapping it in a **transition**.

### useTransition

`useTransition` returns `[isPending, startTransition]`. State updates made inside the `startTransition` callback are transitions: React renders them in the background, can interrupt them for urgent updates, and keeps showing the old UI until the new one is ready.

```jsx title="Tabs.jsx"
import { useState, useTransition } from 'react';
import { createRoot } from 'react-dom/client';

let openReports;

function Tabs() {
  const [tab, setTab] = useState('home');
  const [isPending, startTransition] = useTransition();
  console.log(`render tab=${tab} isPending=${isPending}`);
  openReports = () => startTransition(() => setTab('reports'));
  return <p style={{ opacity: isPending ? 0.6 : 1 }}>{tab}</p>;
}

createRoot(document.createElement('div')).render(<Tabs />);
setTimeout(() => openReports(), 10);
```

```output
render tab=home isPending=false
render tab=home isPending=true
render tab=reports isPending=false
```

The second line is the key: React first commits an **urgent** render that only flips `isPending` to `true`, still showing the old tab, so you can dim it or show a spinner. Then it renders the new tab as a transition and commits it with `isPending` back to `false`. If the user clicked another tab while the reports tab was still rendering, React would abandon the reports render and start on the newest choice.

The search example from the introduction becomes:

```jsx title="Search.jsx"
function Search({ items }) {
  const [query, setQuery] = useState('');
  const [results, setResults] = useState(items);
  const [isPending, startTransition] = useTransition();

  function handleChange(e) {
    const q = e.target.value;
    setQuery(q); // urgent: the input must show the keystroke now
    startTransition(() => {
      setResults(items.filter(item => item.includes(q))); // can wait
    });
  }

  return (
    <>
      <input value={query} onChange={handleChange} />
      {isPending && <span>Updating…</span>}
      <ul>{results.map(r => <li key={r}>{r}</li>)}</ul>
    </>
  );
}
```

A controlled input's value must never be set inside a transition — the input would lag, which is the problem we started with. Split the update into an urgent part and a transition part. Since React 19, the function passed to `startTransition` may be `async`; such transitions are called **Actions**, and `isPending` stays true until the async work finishes (see [[b4-actions]]). Note also that a transition defers *rendering*, not the filtering call itself — `items.filter` above still runs synchronously in the event handler. If the filtering is the slow part, compute it during render (in the transition render) instead of in the handler.

### useDeferredValue

Sometimes you do not own the state update — the value arrives as a prop. `useDeferredValue(value)` returns a copy of the value that "lags behind": on an urgent render it returns the old value, then React schedules a background render with the new one.

```jsx title="Deferred.jsx"
import { useState, useDeferredValue } from 'react';
import { createRoot } from 'react-dom/client';

let type;

function Search() {
  const [query, setQuery] = useState('');
  const deferred = useDeferredValue(query);
  console.log(`render query="${query}" deferred="${deferred}"`);
  type = setQuery;
  return null;
}

createRoot(document.createElement('div')).render(<Search />);
setTimeout(() => type('re'), 10);
```

```output
render query="" deferred=""
render query="re" deferred=""
render query="re" deferred="re"
```

Pass `deferred` to an expensive child wrapped in `memo`; the input updates on the urgent render while the child keeps its old output until the background render catches up. Without `memo` the child re-renders on the urgent pass anyway, and nothing is gained. The choice between the two hooks is covered in [[b4-transition-vs-deferred]].

### Transitions versus debouncing

A **debounce** waits a fixed time after the last keystroke before doing work. A transition starts work immediately but lets urgent updates interrupt it. On a fast device, transitions show results sooner; on a slow one, they still keep typing smooth. Debouncing remains the right tool when the cost is outside React — a network request per keystroke — because transitions do not reduce how many requests you send.

## Suspense

**Suspense** lets a component declare that it cannot render yet because something it needs — code or data — is still loading. The nearest `<Suspense>` boundary above it shows its `fallback` until the content is ready.

```jsx title="ProfilePage.jsx"
import { Suspense, lazy } from 'react';

const Comments = lazy(() => import('./Comments.jsx'));

export default function ProfilePage() {
  return (
    <>
      <h1>Profile</h1>
      <Suspense fallback={<p>Loading comments…</p>}>
        <Comments />
      </Suspense>
    </>
  );
}
```

(This fragment needs a `Comments.jsx` file, so it cannot run on its own here.) Code loaded with `lazy`, promises read with React 19's `use` hook, and data from Suspense-enabled frameworks and libraries can all suspend. Ad-hoc fetching in `useEffect` does not.

Suspense interacts with transitions. If content that is already visible suspends again during an urgent update, React replaces it with the fallback. If the update is a transition, React instead **keeps the old content on screen** while the new content loads, avoiding a jarring flash of a spinner. That is why routers wrap navigations in transitions. Details are in [[b4-suspense]] and [[b4-concurrent-suspense]].

## Streaming server rendering and selective hydration

The same ideas extend to the server. With **streaming SSR** (`renderToPipeableStream` in Node, `renderToReadableStream` for web streams), the server sends the HTML shell immediately and leaves holes where `<Suspense>` boundaries are still waiting for data. As each boundary's data arrives, the server streams its HTML with a small inline script that swaps it into place. The user sees useful content sooner instead of waiting for the slowest query. See [[b4-streaming-ssr]].

**Hydration** is the step where React in the browser attaches event handlers and state to server-rendered HTML. With **selective hydration**, each Suspense boundary hydrates independently, and if the user clicks inside a boundary that has not hydrated yet, React raises that boundary's priority and hydrates it first. See [[b4-hydration]] and [[b4-selective-hydration]].

Hydration requires the client's first render to produce the same markup as the server. Reading `Date.now()`, `Math.random()` or `window` during render causes a **hydration mismatch**; React 19 reports it with a diff of the differing content. Fix the cause; `suppressHydrationWarning` is only for unavoidable single-element differences such as a timestamp. See [[b4-hydration-mismatches]].

## How it works internally

React keeps two fiber trees: the **current** tree, matching what is on screen, and a **work-in-progress** tree being built for the next update. The **work loop** processes one fiber at a time. In concurrent mode it calls `shouldYield()` between fibers, which returns true when the time slice (about 5 ms by default) is used up. React then schedules a continuation through its scheduler (implemented with `MessageChannel` in browsers) and returns, letting the browser handle input and paint.

Each update carries a lane, a bit in a bitmask. When React picks work, it chooses the highest-priority lanes pending. If an urgent update arrives while a transition render is in progress, React stops, renders and commits the urgent update, then restarts the transition from the updated state — the earlier work-in-progress is discarded. Only when a render finishes does React run the **commit phase**, synchronously.

```mermaid title="One transition interrupted by a keystroke"
sequenceDiagram
  participant U as User
  participant R as React
  participant D as DOM
  U->>R: click tab (transition)
  R->>R: render fibers 1..40 (yielding)
  U->>R: keypress (urgent)
  R->>R: discard transition work
  R->>D: render and commit keypress
  R->>R: restart transition render
  R->>D: commit new tab
```

This is why concurrent rendering demands **pure components**: the render of fibers 1..40 above ran and was thrown away. Any side effect in those renders happened for a UI that never existed. Strict Mode's double render simulates exactly this; see [[b4-strict-mode]]. Deeper internals live in [[b4-fiber-work-loop]] and [[b4-update-priorities]].

### Tearing and external stores

Because a concurrent render can pause, a component that reads a mutable external store (a global object, a Redux store read directly) could read value A in one part of the tree, yield, have the store change, and read value B in another part — showing two inconsistent values in one frame. This is called **tearing**. `useSyncExternalStore(subscribe, getSnapshot)` prevents it: React checks the snapshot before committing and, if it changed, re-renders synchronously. State libraries such as Redux and Zustand use it internally.

## In real systems

- **Routers** (React Router, Next.js App Router) run navigations as transitions so the current page stays interactive and visible while the next one loads.
- **Next.js App Router** builds on streaming SSR: `loading.js` files become Suspense boundaries, and Server Components stream in as their data resolves. See [[b4-next-app-router]].
- **Large tables and dashboards** use `useDeferredValue` for filter inputs and virtualisation for row counts; transitions keep input smooth but do not make rendering 20,000 rows cheap. See [[b4-virtualization]].
- **Measuring**: use the Performance panel's long-task markers and Interaction to Next Paint (INP). Transitions should reduce input delay; if they do not, the slow part is probably outside React's render (an expensive event handler or layout).

## Trade-offs and alternatives

Concurrent features improve responsiveness without changing your component code, but they add things to understand: renders that never commit, `isPending` states, and the difference between the old and new UI shown during a transition. Transitions do not make work cheaper — total CPU time is the same or slightly higher, since abandoned renders are wasted. For CPU-heavy work that is not rendering (parsing a large file, image processing), a **Web Worker** moves it off the main thread entirely, which React's scheduling cannot do. Debouncing reduces work count, transitions reduce blocking; they combine well.

| Tool | What it changes | Best for |
|---|---|---|
| `useTransition` | Marks updates you trigger as interruptible | Tab switches, filters, navigations |
| `useDeferredValue` | Lags a value you receive | Expensive child of a fast input |
| Debounce | Delays and reduces work | Network calls per keystroke |
| Web Worker | Moves computation off the main thread | Non-UI CPU work |
| Virtualisation | Renders fewer elements | Very long lists |

## Common mistakes

1. **Believing concurrent React is multi-threaded.** It interleaves work on one thread; long synchronous code in an event handler still blocks.
2. **Putting a controlled input's value inside `startTransition`.** The input lags. Keep the input urgent and transition the derived update.
3. **Using `useDeferredValue` without `memo` on the expensive child.** The child re-renders on the urgent pass anyway.
4. **Side effects in render.** They run for discarded renders. Move them to handlers or effects.
5. **Reading mutable globals during render.** Causes tearing; use `useSyncExternalStore` or state.
6. **Expecting `useEffect` fetching to trigger Suspense.** Only Suspense-enabled sources (lazy, `use` with a cached promise, framework data) suspend.
7. **Silencing hydration mismatches** with `suppressHydrationWarning` instead of fixing non-deterministic render output.

## Interview perspective

**"What is concurrent rendering?"** React can prepare UI updates in the background, yield to the browser between units of work, prioritise urgent updates, and abandon stale renders. Commit is still atomic. It is single-threaded.

**"useTransition versus debounce?"** Debounce delays starting work and reduces how often it runs; a transition starts immediately but is interruptible. Transitions adapt to device speed; debouncing is still right for limiting network calls.

**"What changed about batching in React 18?"** Batching now applies to updates in timeouts, promises and native handlers too, not only React event handlers. `flushSync` opts out.

**"What is selective hydration?"** Suspense boundaries hydrate independently, and user interaction prioritises the boundary the user touched.

**Follow-up: "Why must render be pure in this model?"** Renders can be repeated or discarded before commit, so side effects in render would happen for UI that was never shown.

```quiz
Q: Two `setState` calls run inside a `setTimeout` callback in a React 19 app created with `createRoot`. How many renders follow?
- [ ] Two, because timeouts are outside React event handlers
- [x] One, because React batches all updates in the same task
- [ ] Zero until the next user event
- [ ] It depends on whether Strict Mode is on
> Automatic batching (React 18+) groups updates wherever they occur. Two renders was React 17 behaviour for timeouts. Strict Mode doubles component calls in development, but it does not change how updates are batched into commits.
```

```quiz
Q: What does "concurrent" mean in React's concurrent rendering?
- [ ] Components render in parallel on separate threads
- [ ] Each component gets its own Web Worker
- [x] React can work on more than one version of the UI and interrupt, resume or discard a render on the single main thread
- [ ] Effects run at the same time as rendering
> React interleaves units of work and yields to the browser; it never runs JavaScript in parallel. The multi-threaded answers are the classic interview trap.
```

```quiz
Q: A tab switch is wrapped in `startTransition`. The new tab's content suspends while loading. What does the user see?
- [ ] The nearest Suspense fallback immediately replaces the current tab
- [x] The current tab stays visible (with `isPending` true) until the new content is ready
- [ ] A blank screen
- [ ] An error, because transitions cannot suspend
> In a transition React avoids hiding already-visible content behind a fallback; it keeps the old UI and reports pending. An urgent update would instead show the fallback.
```

## Practice

1. Build the 20,000-item search with and without `useTransition`, add an artificial slowdown in each list item, and compare typing responsiveness in the Performance panel.
2. Rewrite the search using `useDeferredValue` and a `memo`-wrapped list. Then remove `memo` and explain the difference you observe.
3. Write a tiny global store (`let state; const listeners = new Set()`) and read it with `useSyncExternalStore`. Explain what could go wrong if you read `state` directly during render.

## Quick revision {#quick-revision}

- React 18+ (`createRoot`): automatic batching everywhere; `flushSync` forces a synchronous render.
- Updates have priorities (lanes): input is urgent, transitions are not.
- Concurrent render: works fiber by fiber, yields about every 5 ms, can discard stale work; commit stays synchronous.
- Single-threaded — not parallel.
- `useTransition`: `[isPending, startTransition]`; urgent render flips `isPending`, then background render. React 19 allows async transitions (Actions).
- `useDeferredValue`: lagging copy of a value; pair with `memo`.
- Suspense: fallback while code/data loads; transitions keep old content instead of showing fallback.
- Streaming SSR sends shell first; selective hydration hydrates boundaries independently, prioritising interaction.
- Requirements: pure renders; `useSyncExternalStore` for external stores to avoid tearing; deterministic render for hydration.

## Key takeaways {#key-takeaways}

- The modern model changes when React renders, not how you write components.
- Urgent updates are handled first; transitions and deferred values run in the background and can be abandoned.
- Automatic batching means one render per task, regardless of where updates come from.
- Suspense unifies loading states for lazy code, async data and streamed server HTML.
- Because renders can be repeated or discarded, purity and correct external-store reads are requirements, not style.
- Concurrent rendering reduces blocking; it does not reduce total work, so very heavy UIs still need virtualisation or workers.
