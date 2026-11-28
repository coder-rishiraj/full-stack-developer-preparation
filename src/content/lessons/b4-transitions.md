---
summary: A transition marks a state update as non-urgent so React can render it in the background, keep the current screen interactive, and abandon it if newer input arrives. You will learn the two transition APIs, how pending state works, how React 19 extends transitions to async Actions, and the rules that make transitions behave predictably.
difficulty: advanced
minutes: 45
objectives:
  - Explain what a transition is and how it changes the priority of a state update
  - Use startTransition and useTransition correctly, including with async functions in React 19
  - Show pending feedback with isPending without hiding the current screen
  - Debug transitions that do not work because of timing, controlled inputs or updates after await
  - Choose between a transition, a Suspense fallback and an optimistic update for a given interaction
---

## Introduction

When a user clicks a tab, two things should happen. The tab button should highlight immediately, because the user's finger just pressed it. The tab's content, which may take a while to render or load, should appear when it is ready — and until then the user should still be able to click a different tab, scroll or type.

Without help, React treats both updates the same way. If rendering the new tab takes 300 milliseconds, the whole page freezes for 300 milliseconds, and a second click during that time waits in line. If the new tab suspends while loading data, the nearest Suspense boundary replaces the old, perfectly good content with a spinner.

A **transition** is React's name for an update that moves the UI from one view to another and is allowed to take time. Marking an update as a transition tells React three things: render it at low priority so urgent updates can cut in front; if newer input makes it stale, throw it away; and if it suspends, keep showing the current screen instead of a fallback. The two APIs for marking transitions — `startTransition` and the `useTransition` hook — are the main way application code uses [[b4-concurrent-rendering]].

## Before you start

- **Concurrent rendering** — interruptible renders, lanes and urgent versus non-urgent updates. See [[b4-concurrent-rendering]]; this lesson assumes it.
- **State updates and batching** — how `setState` schedules a render and how several updates combine. See [[b4-updating-state]] and [[b4-state-update-batching]].
- **Suspense** — what a boundary and a fallback are. See [[b4-suspense]].
- **Promises and async/await** — needed for async transitions. See [[b4-async-rendering-model]].

## The intuition

A transition is like a stage crew changing the set behind a closed curtain. The audience keeps watching the current scene (the old UI stays on screen and interactive). The crew builds the next set out of sight (React renders the new tree in memory). If the director changes plans halfway, the crew dismantles the half-built set without the audience noticing (React discards a stale render). When the set is ready, the curtain lifts in one movement (React commits the whole new screen at once). A small light by the stage can tell the audience a change is coming — that is the **pending state**.

The analogy has a limit: a real stage crew works in parallel with the actors. React's "crew" shares one thread with everything else, so it works in short slices between urgent updates.

## What a transition changes

A transition changes nothing about *what* is rendered; the final screen is identical to the one you would get without it. It changes *when* and *how* React gets there:

| Without a transition | With a transition |
|---|---|
| Update gets a sync or default lane | Update gets a transition lane |
| Render blocks until finished | Render yields every few milliseconds |
| A newer update waits behind it | A newer update interrupts it; the stale render is discarded |
| If a component suspends, a revealed boundary shows its fallback again | React keeps the old content on screen and waits |
| No built-in pending signal | `useTransition` reports `isPending` |

Two consequences are worth stating plainly. First, a transition does not make rendering faster; it makes the *rest of the page* stay responsive while the render happens. Second, transitions are about *state updates*. You mark the `setState` calls, not components, not effects and not fetches.

## startTransition {#b4-start-transition}

`startTransition` is a function that runs a callback and marks every state update scheduled synchronously inside that callback as a transition.

```js
import { startTransition } from "react";

startTransition(() => {
  setPage("/settings");
});
```

There are two versions with the same behaviour: the standalone `startTransition` exported from `react`, and the `startTransition` returned by the `useTransition` hook. The standalone version exists for places where hooks cannot be used — module-level code, router libraries, data-library callbacks — and it gives you no pending flag. Inside components, prefer the hook (next section) unless you truly do not need pending feedback.

### How it works

React keeps a module-level "current transition" variable. `startTransition(fn)` sets it, calls `fn` **immediately and synchronously**, and restores the previous value when `fn` returns. Any `setState` that runs while the variable is set is queued in a transition lane instead of the lane the surrounding event would give it. That is the whole mechanism, and it explains the main rules:

- The callback is not delayed. `startTransition` is not like `setTimeout`; code inside runs straight away. Only the *render* caused by the updates is deferred.
- Only updates that happen *during* the call are marked. A `setState` inside a `setTimeout` callback or after an `await` runs later, when the variable is no longer set, so it gets a normal lane.
- The callback must not be used to "defer" expensive non-React work. Sorting a 100,000-element array inside `startTransition` still sorts it synchronously.

```jsx title="TimingRules.jsx"
function App() {
  const [a, setA] = useState(0);
  const [b, setB] = useState(0);

  function handleClick() {
    startTransition(() => {
      setA((n) => n + 1);           // transition: runs during the callback
      setTimeout(() => {
        setB((n) => n + 1);         // NOT a transition: runs later, scope is gone
      }, 0);
    });
  }

  return <button onClick={handleClick}>a={a} b={b}</button>;
}
```

To make the timeout's update a transition, put the `startTransition` call inside the timeout: `setTimeout(() => startTransition(() => setB(...)), 0)`.

### Rules and limits

- **Do not wrap controlled input values.** `setText(e.target.value)` for an `<input value={text}>` must stay urgent; otherwise the input lags behind what the browser holds. Transition the downstream state instead.
- **The callback should be quick and free of side effects other than state updates** (and, in React 19, awaiting async work — see below). Treat it as you would an event handler: decide what to update, then update it.
- **Several transitions in flight are currently batched together.** In React 19, if you start a second transition while the first is still rendering, React may combine them into one commit. Do not rely on them committing separately.
- **A transition cannot be cancelled by you.** It is cancelled automatically when a newer update to the same state supersedes it.

### Async functions: Actions in React 19

React 19 lets the callback be an `async` function. React calls such a function an **Action**. The transition then stays active until the returned promise settles, so the pending state covers the whole async operation, not just the render.

```jsx title="SaveButton.jsx"
function fakeSave(name) {
  return new Promise((resolve) => setTimeout(() => resolve(name.trim()), 800));
}

function App() {
  const [name, setName] = useState("Ada");
  const [saved, setSaved] = useState("");
  const [isPending, startTransition] = useTransition();

  function handleSave() {
    startTransition(async () => {
      const result = await fakeSave(name);
      // After await, the transition scope is lost: wrap the update again.
      startTransition(() => {
        setSaved(result);
      });
    });
  }

  return (
    <>
      <input value={name} onChange={(e) => setName(e.target.value)} />
      <button onClick={handleSave} disabled={isPending}>
        {isPending ? "Saving..." : "Save"}
      </button>
      <p>Last saved: {saved || "nothing yet"}</p>
    </>
  );
}
```

Clicking **Save** shows "Saving..." for about 800 milliseconds, then the saved name. Note the inner `startTransition` around `setSaved`. JavaScript does not yet have a standard way to carry React's "current transition" across an `await` (a proposal called AsyncContext would provide it), so React 19 cannot know that code after the `await` belongs to the same transition. Without the inner wrapper, `setSaved` gets the default lane. The pending state is still correct, because React tracks the outer promise, but the final update loses transition semantics — notably, if it suspends, a fallback can appear. The React documentation lists this as a known limitation.

If an Action throws (or its promise rejects), React 19 rethrows the error during rendering so the nearest error boundary can catch it, and `isPending` returns to `false`. See [[b4-error-boundaries]].

## useTransition {#b4-use-transition}

`useTransition` is a hook that returns a pair: a boolean saying whether a transition from this component is pending, and a `startTransition` function bound to that flag.

```js
const [isPending, startTransition] = useTransition();
```

It takes no arguments. Like all hooks it follows [[b4-rules-of-hooks]]. The returned `startTransition` function has a stable identity, so it can be left out of effect dependency arrays — the same guarantee `setState` functions have.

### Why it exists alongside the standalone function

The standalone `startTransition` marks updates but cannot tell your component anything about them. In real interfaces you almost always want to show that something is happening — dim the old content, disable a button, show a small spinner in a tab — while keeping the old screen. The hook connects the transition to component state so it can trigger that re-render.

### A complete example: tabs that stay responsive

```jsx title="Tabs.jsx"
function SlowPosts() {
  const items = [];
  for (let i = 0; i < 300; i++) {
    const start = performance.now();
    while (performance.now() - start < 1) {} // ~1 ms per post, ~300 ms total
    items.push(<li key={i}>Post #{i}</li>);
  }
  return <ul>{items}</ul>;
}

function TabButton({ isActive, onClick, children }) {
  return (
    <button onClick={onClick} style={{ fontWeight: isActive ? "bold" : "normal" }}>
      {children}
    </button>
  );
}

function App() {
  const [tab, setTab] = useState("about");
  const [isPending, startTransition] = useTransition();

  function selectTab(next) {
    startTransition(() => {
      setTab(next);
    });
  }

  return (
    <>
      <TabButton isActive={tab === "about"} onClick={() => selectTab("about")}>
        About
      </TabButton>
      <TabButton isActive={tab === "posts"} onClick={() => selectTab("posts")}>
        Posts (slow)
      </TabButton>
      <TabButton isActive={tab === "contact"} onClick={() => selectTab("contact")}>
        Contact
      </TabButton>
      <div style={{ opacity: isPending ? 0.6 : 1 }}>
        {tab === "about" && <p>Welcome to my profile.</p>}
        {tab === "posts" && <SlowPosts />}
        {tab === "contact" && <p>Email: me@example.com</p>}
      </div>
    </>
  );
}
```

Click **Posts (slow)** and immediately click **Contact**. React starts rendering the 300 posts in the background and dims the current content. The second click is a sync update; it interrupts the posts render, React discards it, and Contact appears without ever paying the full 300 milliseconds. Now remove `startTransition` from `selectTab` and repeat: the page freezes for the posts render, and the Contact click is processed only after the posts have been committed.

Walk through what each line contributes. `setTab` inside `startTransition` puts the tab change in a transition lane. `isPending` lets the content area dim, which tells the user their click registered. The old tab stays visible during the render because nothing has been committed yet.

### When to call useTransition in a parent instead

If a child component triggers navigation but a parent should show the spinner, call `useTransition` in the parent and pass `startTransition` (or a wrapped handler) down. The pending flag belongs to the component that called the hook.

## Pending Transition State {#b4-transition-pending}

**Pending transition state** is the period between starting a transition and committing its result, exposed as the `isPending` boolean from `useTransition`. It lets you show that work is in progress while the previous screen remains on display.

### How isPending is produced

When you call the hook's `startTransition`, React schedules two updates at once:

1. An **urgent** update setting `isPending` to `true`, rendered with the *old* state.
2. A **transition** update containing your state changes, with `isPending` back to `false`.

So the component renders first with the old state and `isPending === true`, then — after the transition finishes — with the new state and `isPending === false`. Running the tabs pattern under React 19.2 in Node (with jsdom, logging each render) shows exactly this sequence:

```output
A render tab=a pending=false
A render tab=a pending=true
A render tab=b pending=false
```

The middle render is the urgent one. It has to be cheap, because it blocks like any urgent update. If the component that calls `useTransition` is itself expensive, the pending render pays that cost too; keep the hook in a light component or memoise expensive children so they skip the pending render.

For an async Action, `isPending` stays `true` across every render until the promise settles and the final transition commits. The number of intermediate renders depends on timing, so do not write code that counts them.

### Designing good pending feedback

The point of a transition is to *avoid* replacing the screen with a spinner. Pending feedback should therefore be subtle and local:

- Dim or desaturate the old content (`opacity: 0.6`) so the user knows it is about to change.
- Show a small inline spinner next to the control that started the transition.
- Disable a submit button so it cannot be double-clicked.
- In navigation, show a thin progress bar at the top of the page.

Avoid flashing feedback for fast transitions. If most transitions finish in 50 milliseconds, an indicator that appears and disappears instantly looks like flicker. A common pattern is to delay the indicator with CSS, for example a `transition-delay` of 200 milliseconds on the opacity change, so it only shows when the wait is noticeable.

### isPending and Suspense

When a transition causes a component to suspend inside a boundary that is already showing content, React does not show the fallback. It keeps the old content and the transition stays pending until the data is ready. `isPending` is how you tell the user something is loading in that case. A boundary that has never shown content (a newly mounted one) still shows its fallback, because there is no old content to keep. This interaction is covered in depth in [[b4-concurrent-suspense]].

### Related pending APIs

React 19 adds APIs built on the same pending idea:

- `useActionState` returns `[state, formAction, isPending]` for an Action whose result becomes state. See [[b4-use-action-state]].
- `useFormStatus` (from `react-dom`) gives a child of a `<form>` the pending status of the form's Action. See [[b4-use-form-status]].
- `useOptimistic` shows the expected result immediately while the Action is pending, then reverts or replaces it. See [[b4-use-optimistic]].

## How it works internally

1. Calling `startTransition(fn)` sets React's internal transition variable (`ReactSharedInternals.T` in React 19) to a transition object, calls `fn`, then restores the previous value.
2. Each `setState` call checks that variable when it computes its lane. If set, it claims one of the transition lanes (React rotates through several so independent transitions can be tracked).
3. With the hook version, React also queues an urgent `isPending = true` update before running `fn`, and an `isPending = false` update in the transition lane.
4. If `fn` returns a promise (React 19), React attaches to it and keeps the transition lane "entangled" with that promise until it settles, which keeps `isPending` true.
5. The scheduler renders transition lanes in time slices. An urgent update interrupts, the partial render is discarded, and the transition restarts later with the latest state.
6. If a component in the transition render suspends inside an already-visible boundary, React suspends the commit instead of showing the fallback, and retries when the promise resolves.
7. When the render completes, React commits it atomically.

```mermaid title="Lifecycle of a useTransition update"
stateDiagram-v2
    [*] --> Idle
    Idle --> Pending: startTransition (urgent render, isPending true)
    Pending --> Rendering: scheduler runs transition lane
    Rendering --> Pending: urgent update interrupts, work discarded
    Rendering --> Waiting: component suspends in visible boundary
    Waiting --> Rendering: data resolves, retry
    Rendering --> Idle: commit, isPending false
```

## In real systems

- **Routers.** React Router's data routers and the Next.js App Router wrap navigation in transitions. Clicking a link keeps the current page interactive and visible while the next route renders or loads, and their navigation-state hooks (`useNavigation` in React Router, `useLinkStatus` in recent Next.js) expose the pending period.
- **Forms with Actions.** In React 19, `<form action={fn}>` runs `fn` inside a transition automatically, so `useFormStatus` and `useActionState` see the pending period without you calling `startTransition`.
- **Filters and dashboards.** Changing filters on a large table is wrapped in a transition so filter controls stay snappy and stale results are dimmed rather than removed.
- **Data libraries.** TanStack Query and Relay integrate with transitions and Suspense so a refetch triggered in a transition keeps previous data on screen.

## Trade-offs and alternatives

| Need | Better tool | Why |
|---|---|---|
| Keep the old screen while the new one renders or loads | Transition | Designed exactly for this |
| Show a placeholder for content that has never been shown | Suspense fallback | Nothing old to keep |
| Show the expected result instantly during a server request | `useOptimistic` | A transition only shows "pending", not the result |
| Defer a value you receive as a prop and do not control the setter of | `useDeferredValue` | You cannot wrap someone else's `setState`; see [[b4-use-deferred-value]] |
| Limit the number of network requests while typing | Debounce | Transitions reduce renders, not requests |

Costs: transitions add a pending render, and keeping old content on screen can confuse users if feedback is missing. For an update that is always fast, a transition adds complexity without benefit.

## Common mistakes

**Wrapping the input's own value.** The text box lags and the caret jumps. Keep `setText` urgent and move only the expensive downstream update into the transition.

**Expecting `startTransition` to delay the callback.** It calls the function immediately. Heavy computation inside it still blocks.

**Updates after `await` or inside `setTimeout`.** They escape the transition scope. Wrap them in another `startTransition` call.

**Showing a full-page spinner during `isPending`.** That throws away the benefit of keeping the old screen. Use subtle, local feedback.

**Putting `useTransition` in a very expensive component.** The urgent `isPending` render re-renders it synchronously. Move the hook into a smaller component or memoise heavy children.

**Using a transition to "fix" a slow fetch.** Transitions do not make the network faster. They control what the user sees while waiting.

## Interview perspective

**"What does `startTransition` do?"** It marks state updates scheduled synchronously inside its callback as non-urgent, so React renders them in an interruptible background render, discards them if superseded, and keeps current content instead of showing Suspense fallbacks. Mention that the callback runs immediately.

**"Difference between `startTransition` and `useTransition`?"** Same marking behaviour; the hook also provides `isPending` and can only be used in components. The standalone function works anywhere.

**"Why doesn't my update after `await` behave like a transition?"** Because React's transition scope is a synchronous variable and is lost across `await`; React 19 requires wrapping post-await updates in `startTransition` again until JavaScript gets AsyncContext.

**Follow-up: "How is `isPending` implemented?"** As an urgent state update to `true` scheduled alongside the transition, plus a transition-lane update back to `false`. Expect to explain why the pending render shows old state.

## Practice

1. In the tabs example, add a counter button outside the tab area. Click **Posts (slow)** then hammer the counter. Explain why the counter stays responsive and what happens to the posts render each time.
2. Add a 200 millisecond CSS delay so the dimming only appears for slow tabs. Verify that switching between About and Contact never dims.
3. Rewrite `SaveButton` without the inner `startTransition`. Explain what changes and what does not, referring to lanes.
4. Write a `useNavigate`-style helper `navigate(url)` for a tiny router using the standalone `startTransition`. Explain why the standalone version fits here and what you lose.

```quiz
Q: Inside `startTransition(() => { setA(1); setTimeout(() => setB(2), 0); })`, which updates are transitions?
- [x] Only `setA(1)`
- [ ] Only `setB(2)`
- [ ] Both, because they are both inside the callback's source code
- [ ] Neither, because transitions only apply to async functions
> React marks updates that happen while the callback is executing. `setA` runs then. The timeout's
> callback runs later, after `startTransition` has restored its scope, so `setB` gets a normal lane.
> Being written inside the callback is not enough; what matters is when the call happens.
```

```quiz
Q: A component calls `useTransition` and starts a transition that changes `tab` from "a" to "b". What does its first re-render see?
- [ ] `tab === "b"` and `isPending === true`
- [x] `tab === "a"` and `isPending === true`
- [ ] `tab === "b"` and `isPending === false`
- [ ] Nothing re-renders until the transition commits
> React schedules an urgent update setting `isPending` to true, rendered with the old state, so the
> UI can show pending feedback immediately. The new `tab` arrives only in the later transition
> render, together with `isPending` returning to false.
```

```quiz
Q: In React 19, what is an Action?
- [ ] A Redux-style object with a `type` field
- [ ] A component that runs on the server
- [x] An async function run inside a transition, which keeps the transition pending until its promise settles
- [ ] Any event handler
> React 19 allows `startTransition` (and form `action` props) to receive async functions. React calls
> these Actions and tracks their promise, so `isPending` covers the whole async operation. Redux actions
> and Server Components are unrelated concepts that share vocabulary.
```

## Quick revision {#quick-revision}

- Transition = state update marked non-urgent: interruptible, discardable, keeps visible content instead of re-showing Suspense fallbacks.
- `startTransition(fn)` calls `fn` immediately; marks only `setState` calls made synchronously during `fn`.
- Standalone `startTransition` (from `react`): usable anywhere, no pending flag. `useTransition()` returns `[isPending, startTransition]`, components only; `startTransition` identity is stable.
- React 19 Actions: async callback allowed; `isPending` stays true until the promise settles; wrap updates after `await` in another `startTransition`; thrown errors reach error boundaries.
- Never transition a controlled input's displayed value.
- `isPending` render is urgent and uses old state; then the transition render commits new state with `isPending` false.
- Pending feedback: subtle, local, optionally delayed (dim, inline spinner, disabled button).
- Related: `useActionState`, `useFormStatus`, `useOptimistic`, `useDeferredValue`.

## Key takeaways {#key-takeaways}

- Transitions change when and how React renders an update, never what the final screen is.
- The transition scope is synchronous: anything scheduled later, including after `await`, needs its own `startTransition`.
- `useTransition` adds an urgent pending render with old state, which lets you show feedback while keeping the current UI.
- Keep direct input feedback urgent and put the expensive consequence in the transition.
- Use transitions to keep old content during navigation and loading, Suspense fallbacks for content never shown, and optimistic updates when you know the expected result.
