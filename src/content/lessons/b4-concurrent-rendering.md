---
summary: Concurrent rendering lets React prepare a new version of the UI in the background, pause it, and throw it away if something more urgent happens. You will learn what "concurrent" really means in React 18 and 19, how interruptible rendering and update priorities work, and how to decide which of your updates are urgent.
difficulty: advanced
minutes: 45
objectives:
  - Explain what concurrent rendering is and why a blocking render makes an interface feel frozen
  - Trace how an interruptible render pauses, yields to the browser and restarts
  - Describe how React assigns priorities (lanes) to updates and which event types get which priority
  - Classify updates in a real interface as urgent or non-urgent and justify the choice
  - Explain why concurrent rendering requires pure render functions
---

## Introduction

Picture a search page with a text box and a list of 5,000 products underneath it. Every keystroke filters the list. If rendering the filtered list takes 150 milliseconds, then for 150 milliseconds after each keystroke the browser can do nothing else: it cannot paint the letter you just typed, cannot react to the next key, cannot run an animation. The page feels sticky. The typing lags behind the fingers.

Before React 18, this was unavoidable. Once React started rendering an update, it rendered the whole tree to the end in one uninterrupted pass, and JavaScript on the main thread cannot be pre-empted. A slow render blocked everything.

**Concurrent rendering** removes that limitation. It lets React start rendering an update, stop in the middle to let the browser handle something more urgent, and later continue — or abandon the half-finished work entirely if newer data has made it stale. Nothing runs in parallel; there is still one main thread. "Concurrent" means that React can have more than one version of the UI *in progress* at the same time and choose which one to work on.

This lesson explains the model underneath the concurrent APIs. The APIs themselves — [[b4-transitions]], [[b4-use-deferred-value]] and [[b4-concurrent-suspense]] — are taught in their own lessons; each of them is a way of telling React "this update can wait". To use them well you need to know what React does with that information.

## Before you start

- **How React renders** — that a state update triggers a render, React compares the result with the previous tree and then commits DOM changes. See [[b4-render-phase]] and [[b4-reconciliation]].
- **The Fiber architecture** — React represents the tree as linked units of work, which is what makes pausing possible. See [[b4-fiber]] and [[b4-fiber-work-loop]].
- **Pure rendering** — components must not cause side effects while rendering. See [[b4-pure-rendering]].
- **The event loop** — tasks, microtasks, and why long JavaScript blocks painting. See [[b4-async-rendering-model]].

## The intuition

Think of a chef cooking a slow stew who is interrupted by a waiter asking for a glass of water. A chef who must finish the stew before doing anything else leaves the customer thirsty for an hour. A sensible chef puts the spoon down, pours the water, and goes back to the stew. If, meanwhile, the customer changes the order to soup, the chef throws the half-made stew away rather than finishing it.

React in concurrent mode is the sensible chef. The stew is a **non-urgent render**, such as re-filtering a big list. The glass of water is an **urgent update**, such as showing the character the user just typed. Changing the order is a **newer update** that makes the in-progress render obsolete.

The analogy stops working in one place: the chef's half-made stew is visible on the stove, but React's half-finished render is never visible. React only shows the user complete, consistent screens. Work in progress lives in memory until React commits it all at once.

## Two phases: only one of them can be interrupted

Every React update goes through two phases.

The **render phase** calls your components, produces a new tree of elements and works out what changed. It does not touch the DOM. Its output is a list of pending changes.

The **commit phase** applies those changes to the DOM, attaches refs and runs layout effects (`useLayoutEffect`). Passive effects (`useEffect`) run shortly after.

Concurrent rendering makes only the render phase interruptible. The commit phase is always synchronous and always runs to completion, because a half-applied DOM update would show the user a broken screen. This split is what makes interruption safe: as long as the render phase has no side effects, React can run it, stop it, discard it and rerun it, and the user will never know.

| Phase | Touches the DOM? | Can be paused or discarded? | May run more than once per update? |
|---|---|---|---|
| Render | No | Yes, for non-urgent updates | Yes |
| Commit | Yes | No | No |

## Interruptible Rendering {#b4-interruptible-rendering}

**Interruptible rendering** means React can stop rendering partway through a tree, give the main thread back to the browser, and later resume or restart. It is the mechanism that all concurrent features are built on.

### The problem it solves

JavaScript runs on the browser's main thread, the same thread that handles input events, runs layout and paints pixels. While a function is executing, none of those can happen. A render that calls ten thousand components inside one function call keeps the thread busy for the whole duration. Browsers aim to produce a frame roughly every 16 milliseconds on a 60 Hz display, so a 150-millisecond render drops about nine frames and delays input handling by the same amount.

The old React reconciler was recursive: rendering a component called into its children, which called into theirs, and the call stack itself held the progress. You cannot pause a recursive call stack in JavaScript and come back to it later. So the old reconciler could not stop.

### How React makes rendering pausable

React 16 replaced the recursive reconciler with **Fiber**. Each component instance has a fiber object, and fibers are linked to their child, sibling and parent. Instead of recursing, React walks this linked structure in a loop, processing one fiber per iteration. Because progress is stored in a variable (`workInProgress`, the next fiber to process) rather than on the call stack, the loop can stop after any fiber and continue later from exactly the same place.

In a concurrent render the loop looks like this (simplified from React's source):

```js title="workLoopConcurrent (simplified)"
function workLoopConcurrent() {
  // Process one fiber at a time, but check the clock between fibers.
  while (workInProgress !== null && !shouldYield()) {
    performUnitOfWork(workInProgress);
  }
}
```

`shouldYield()` asks React's scheduler whether the current time slice has run out. In current React versions a slice is about 5 milliseconds. When it returns `true`, the loop exits, React schedules a continuation as a new macrotask, and the browser gets a chance to process input and paint. When the continuation runs, React checks whether anything more urgent has arrived. If not, it resumes from `workInProgress`. A synchronous render uses the same loop without the `shouldYield()` check, which is why it cannot be interrupted.

Yielding happens only *between* components. If one component's own render function takes 100 milliseconds, React cannot stop inside it. Concurrent rendering helps with trees made of many reasonably fast components; it does not fix one pathologically slow component.

### Interrupting means restarting, not resuming

When an urgent update arrives while a non-urgent render is in progress, React does not try to merge the two. It **throws the in-progress work away**, renders and commits the urgent update, and then starts the non-urgent render again from the top, now including the urgent change. The partial tree was computed from state that is no longer current, so finishing it would be wasted effort.

You can see the shape of this with a toy scheduler. It is not React's code; it models the rule "between units of work, check whether something more urgent is waiting, and if so discard the current work":

```js title="interrupt-model.js"
// A toy model of interruptible rendering: work is split into units,
// and the loop checks for higher-priority work between units.
const queue = []; // pending updates, highest priority first
let current = null; // the render in progress

function schedule(update) {
  queue.push(update);
  queue.sort((a, b) => a.priority - b.priority); // 0 = most urgent
}

function workLoop(events) {
  let tick = 0;
  while (queue.length || current) {
    const arriving = events.filter((e) => e.at === tick);
    arriving.forEach((e) => schedule(e.update));
    if (!current || (queue[0] && queue[0].priority < current.priority)) {
      if (current) {
        console.log(`t=${tick} interrupt "${current.name}" at unit ${current.done}`);
        schedule({ ...current, done: 0 }); // discard partial work, restart later
      }
      current = queue.shift();
    }
    current.done++;
    if (current.done === current.units) {
      console.log(`t=${tick} commit "${current.name}"`);
      current = null;
    }
    tick++;
  }
}

schedule({ name: "filter 5,000 rows", priority: 1, units: 5, done: 0 });
workLoop([{ at: 2, update: { name: "keystroke", priority: 0, units: 1, done: 0 } }]);
```

```output
t=2 interrupt "filter 5,000 rows" at unit 2
t=2 commit "keystroke"
t=7 commit "filter 5,000 rows"
```

The filter render had finished two of its five units when the keystroke arrived. The model discards those two units (`done: 0`), commits the keystroke immediately, and redoes the filter from scratch. The user saw their keystroke at tick 2 instead of waiting until tick 5. The price is extra total work: seven ticks instead of six. That trade — more total CPU for better responsiveness — is the essence of concurrent rendering.

```mermaid title="An urgent update interrupts a transition render"
sequenceDiagram
    participant U as User
    participant R as React
    participant B as Browser
    R->>R: render list (transition), 5 ms slice
    R->>B: yield
    U->>B: keypress
    B->>R: urgent update
    R->>R: discard partial list render
    R->>B: render and commit input text
    B->>U: paint new character
    R->>R: restart list render with new text
    R->>B: commit list
```

### What this demands from your components

Because React may call a component's render function, discard the result and call it again, render functions must be **pure**: same props and state in, same output out, no side effects. A component that increments a global counter, sends an analytics event or mutates a prop during render will do so an unpredictable number of times under concurrent rendering. This is the main reason React's Strict Mode calls components twice in development: it surfaces impure renders before concurrency exposes them in production. Side effects belong in event handlers or effects, which only run for committed renders.

> [!IMPORTANT] Only commits are real
> A render that React throws away never runs its effects, never updates refs and never changes the DOM. Code that must happen "once per update" therefore belongs in the commit side: effects and event handlers, not the component body.

## Update Priorities {#b4-update-priorities}

**Update priorities** are how React decides which pending update to work on first. Every state update is tagged with a priority when it is created, and React always renders the highest-priority pending work before lower-priority work.

### Lanes

Internally React represents priorities as **lanes**: bits in a 31-bit integer. Each update is assigned one lane, and a fiber records which lanes have pending work in it. Bitmasks make it cheap to ask "does this subtree have anything at priority X?" and to process several updates of the same priority together in one render. You never write lanes yourself, but knowing the main groups explains React's behaviour:

| Lane group | What gets it | How React treats it |
|---|---|---|
| Sync | Updates inside discrete events: `click`, `keydown`, `input`, `submit`, `focus` | Rendered synchronously, not interruptible, flushed before the browser handles the next event |
| Input continuous | Updates inside continuous events: `mousemove`, `pointermove`, `scroll`, `wheel`, `drag` | High priority, but consecutive events can be batched |
| Default | Updates outside any event: `setTimeout`, a resolved `fetch`, initial `root.render` | Normal priority, time-sliced |
| Transition | Updates inside `startTransition` or `useTransition`, and `useDeferredValue`'s background render | Low priority, interruptible, can be abandoned |
| Retry | Re-rendering a Suspense boundary after the data it waited for arrives | Low priority |
| Idle / Offscreen | Hidden or idle work | Lowest |

The exact names and the number of lanes are internal details that change between versions. The useful facts are stable: what the user directly did gets the highest priority, what you mark as a transition gets low priority, and everything else sits in between.

### How React picks a priority for your update

When you call `setState`, React decides the lane from the context of the call, not from the state itself:

1. If the call happens inside `startTransition` (or the setter is invoked while a transition scope is active), the update gets a **transition lane**.
2. Otherwise, if the browser is currently dispatching an event, React uses the priority of that event type: sync for discrete events, continuous for continuous events.
3. Otherwise, it gets the **default lane**.

So the same `setQuery(text)` call is urgent when it runs directly in an `onChange` handler and non-urgent when it runs inside `startTransition`. That is why the concurrent APIs are wrappers around calls, not options on state.

### Batching and entanglement

Updates with the same lane are **batched**: React 18 and later batch state updates from the same priority into one render regardless of where they happen — event handlers, timeouts, promises or native listeners. See [[b4-state-update-batching]].

When a higher-priority render runs, React processes only the updates in the lanes it is rendering and leaves lower-priority updates in the queue. It does, however, keep the order of updates on the same piece of state consistent. If a transition update `setCount(c => c + 1)` is pending and an urgent `setCount(c => c * 2)` arrives, the urgent render shows the result of the urgent update applied to the last *committed* value, and the later transition render replays both in the original order. The final state is the same as if both had run synchronously; only the intermediate screen differs. This is called **rebasing**, and it is why updater functions must be pure too.

### Starvation protection

Low priority does not mean "maybe never". If a non-urgent update is interrupted again and again, React marks it as expired after a timeout and then renders it synchronously so it cannot be starved forever. For transitions the timeout is around 5 seconds in current versions; you should not depend on the exact number.

## Urgent vs Non-Urgent Updates {#b4-urgent-vs-nonurgent}

**Urgent updates** reflect direct physical interaction — typing, clicking, pressing, dragging — and the user expects to see them immediately. **Non-urgent updates** (React calls them *transitions*) change the view from one screen to another, and the user accepts a short delay because the real world works that way: pages take a moment to load.

### Why the distinction is a product decision

React cannot tell from code alone whether an update is urgent. `setTab('comments')` could be either. The question is about the user's expectation: if the update did not show up for 200 milliseconds, would the interface feel broken, or merely busy?

- A character not appearing in a text box for 200 milliseconds feels broken. Urgent.
- A checkbox not ticking when clicked feels broken. Urgent.
- A list of results updating 200 milliseconds after the query changes feels normal. Non-urgent.
- A new tab's content arriving 200 milliseconds after the tab was clicked feels normal, as long as the tab button itself responds. The tab highlight is urgent; the tab content can be non-urgent.

The last example is the common pattern: **one user action often produces both kinds of update**. The input's own value is urgent; the expensive consequence of it is not. Concurrent React lets you split them.

### Splitting an action into urgent and non-urgent parts

```jsx title="SearchPage.jsx"
const SlowList = memo(function SlowList({ query }) {
  // Deliberately slow: each row burns ~0.3 ms, so 400 rows take ~120 ms.
  const rows = [];
  for (let i = 0; i < 400; i++) {
    const start = performance.now();
    while (performance.now() - start < 0.3) {}
    rows.push(<li key={i}>{query} result {i}</li>);
  }
  return <ul>{rows}</ul>;
});

function App() {
  const [text, setText] = useState("");     // urgent: what the input shows
  const [query, setQuery] = useState("");   // non-urgent: what the list uses
  const [isPending, startTransition] = useTransition();

  function handleChange(e) {
    setText(e.target.value);                // sync lane: paint the keystroke now
    startTransition(() => {
      setQuery(e.target.value);             // transition lane: can be interrupted
    });
  }

  return (
    <>
      <input value={text} onChange={handleChange} placeholder="Type quickly" />
      <p style={{ opacity: isPending ? 0.5 : 1 }}>Showing results for "{query}"</p>
      <SlowList query={query} />
    </>
  );
}
```

Type quickly into the preview. The input keeps up with every key because `setText` renders in the sync lane, and that render is cheap: `SlowList` is wrapped in `memo` and its `query` prop has not changed yet, so React skips it. The list update is a transition: if you type the next character before it finishes, React discards that render and starts a new one with the latest query. You never see intermediate results for queries you have already typed past. Remove the `startTransition` wrapper and each keystroke blocks for the full list render.

> [!TIP] Make the slow part skippable
> In the example, `SlowList` is wrapped in `memo` so that urgent renders (which only change `text`) skip it entirely. Concurrency makes the slow render interruptible; memoisation keeps it out of the urgent render in the first place. They work best together. See [[b4-react-memo]].

### What must stay urgent

Controlled inputs must be updated urgently. If you put `setText` inside a transition, the input's displayed value lags behind the browser's real value, and React will warn that a controlled input was updated asynchronously; the cursor can jump. The rule is: **the state that the control displays is urgent; derived or downstream state can be a transition**.

### Choosing in practice

| Update | Classification | Reason |
|---|---|---|
| Text input value, checkbox, slider position | Urgent | Direct feedback for a physical action |
| Hover highlight, drag position | Urgent (continuous) | Lags are immediately visible |
| Filtering or sorting a large list | Non-urgent | A result arriving slightly later is expected |
| Switching tab or route content | Non-urgent | Keep the old screen until the new one is ready |
| Re-rendering a chart after a range change | Non-urgent | Expensive and not tied to the cursor |
| Showing a validation error after submit | Urgent | It is the direct response to the click |

## How it works internally

Putting the pieces together, here is what happens when a user types "a" in the example above:

1. The browser dispatches an `input` event. React's root listener runs your `onChange`.
2. `setText("a")` is queued in the sync lane because a discrete event is in progress.
3. `startTransition` sets a transition scope; `setQuery("a")` is queued in a transition lane.
4. When the handler returns, React renders the sync lane immediately, without yielding. Only `text` changed, so the render is small. React commits it, and the browser paints "a".
5. React schedules the transition lane with its scheduler. The scheduler runs it as a macrotask, in roughly 5-millisecond slices, yielding to the browser between slices.
6. If the user types "b" during step 5, step 1–4 repeat for "b". The transition render for "a" is now stale; React discards it and begins a transition render for "ab".
7. When a transition render completes without interruption, React commits it in one synchronous step. The list appears, consistent with the latest query.

Concurrent rendering is opt-in per update. With `createRoot` (React 18+; the legacy `ReactDOM.render` was removed in React 19), all the machinery is available, but an update only renders concurrently if it is in a non-sync lane. Code that never uses transitions, deferred values or Suspense behaves much as it did before, apart from automatic batching.

### Consistency: why you never see a torn screen

Because a transition render can span many frames, external data could change between slices. If one component read a store value before a yield and another read it after, the committed screen could show two different values at once. This is called **tearing**. React state, props and context cannot tear because React controls when they change. External stores can, which is why libraries read them through `useSyncExternalStore`: when React detects the store changed during a concurrent render, it re-renders synchronously so the committed screen is consistent.

## In real systems

- **Search and filtering** over thousands of rows (admin dashboards, product catalogues) is the textbook case: the input stays responsive while the results update in a transition.
- **Routers** wrap navigations in transitions. React Router (v6.4+ data routers and v7) and the Next.js App Router mark navigations as transitions so the old page stays interactive while the next one renders or loads.
- **Data visualisation**: changing a date range on a heavy chart is a transition, so the range slider stays smooth.
- **Server Components and streaming** rely on the same lanes: content streamed into Suspense boundaries is revealed at retry priority. See [[b4-streaming-ssr]].

## Trade-offs and alternatives

Concurrent rendering improves responsiveness, not throughput. Interrupted work is thrown away, so a page under constant input does more total work than a blocking one. On fast components this cost is negligible; on very expensive ones the better fix is often to make rendering cheaper.

Alternatives and complements:

- **Memoisation** ([[b4-memoization-perf]]) removes unnecessary renders. Concurrency only reschedules renders.
- **Virtualisation** ([[b4-virtualization]]) renders only visible rows, often reducing a 5,000-row render to 30 rows. When it applies, it usually beats concurrency.
- **Debouncing** delays the update by a fixed time even on a fast machine. Transitions start immediately and only yield when needed, so fast devices see results sooner.
- **Web Workers** move computation off the main thread entirely. They help with pure computation (parsing, sorting), but rendering React components must stay on the main thread.

## Common mistakes

**Expecting concurrency to fix one slow component.** React yields only between components. A single component that loops for 200 milliseconds blocks the thread no matter what lane it is in. Split the work into many components, reduce it, or move the computation to a worker.

**Putting the input's own state in a transition.** The input lags and the caret can jump. Keep the displayed value urgent and transition only the derived state.

**Side effects in render.** Logging, mutating outer variables or fetching in the component body runs once per *attempted* render, which under concurrency may be several times, including renders that are discarded. Move them to effects or handlers.

**Assuming "concurrent" means "parallel" or multithreaded.** All rendering still happens on the main thread. The benefit comes from interleaving, not parallelism.

**Thinking concurrent mode is a global switch.** In React 18 and 19 there is no "concurrent mode" flag. `createRoot` enables the features; each update opts in through the APIs.

## Interview perspective

**"What is concurrent rendering in React?"** A strong answer: it is React's ability to prepare a new UI in the background without blocking the main thread, by splitting rendering into small units, yielding to the browser between them, and abandoning work that becomes stale. Mention that the render phase is interruptible but the commit phase is not, and that it is enabled by `createRoot` and opted into per update via transitions, deferred values and Suspense.

**"Why must components be pure?"** Because React may call them several times for one committed update and discard results. Strict Mode's double render exists to catch this.

**"How does React know which update is urgent?"** It assigns a lane from the call context: discrete events are sync, continuous events are high priority, transitions are low. Follow-up: an update inside `setTimeout` gets the default lane, not sync.

**"Does it make your app faster?"** Not in total CPU time; it makes it more responsive. Good candidates then mention memoisation and virtualisation as the tools that reduce work.

## Practice

1. Run the `interrupt-model.js` snippet, then change the keystroke to arrive at tick 4. Predict the output before running it. Then add a second keystroke at tick 6 and explain how many times the filter restarts.
2. In the `SearchPage` example, remove `memo` from `SlowList`, then remove `startTransition`, and compare how typing feels with and without `startTransition`. Explain each difference using the lanes table.
3. For a chat app, classify each update as urgent or non-urgent: typing in the message box, sending a message, rendering the 2,000-message history after switching conversations, showing the "typing..." indicator, highlighting search matches in the history.
4. A component increments `window.renderCount` in its body. Explain why the number it reports is not the number of commits, and fix it.

```quiz
Q: A transition render is halfway through a large tree when the user clicks a button that updates state. What does React do?
- [ ] Finishes the transition render, then handles the click
- [ ] Commits the half-finished transition tree, then handles the click
- [x] Discards the partial transition work, renders and commits the click update, then restarts the transition
- [ ] Runs both renders in parallel on separate threads
> The click is a discrete event and gets the sync lane, which outranks transition lanes. The partial work
> was computed from state that is now outdated, so React throws it away rather than finishing it, and
> never commits a half-rendered tree. There is only one thread, so nothing runs in parallel.
```

```quiz
Q: Which phase of a React update can be interrupted by concurrent rendering?
- [x] The render phase
- [ ] The commit phase
- [ ] Both phases
- [ ] Neither; concurrency only reorders whole updates
> The render phase has no side effects, so React can pause, discard and repeat it safely. The commit
> phase mutates the DOM and must run to completion, otherwise the user would see a partially updated
> screen.
```

```quiz
Q: `setResults(data)` runs inside a `fetch(...).then(...)` callback, not inside `startTransition`. What priority does the update get?
- [ ] Sync, because all `setState` calls are urgent
- [ ] Transition, because it comes from network data
- [x] Default, because no event and no transition is active when it runs
- [ ] Idle
> React picks the lane from the context of the call. A promise callback runs outside any browser
> event and outside a transition scope, so the update gets the default lane. Being "about network
> data" does not make it a transition; only `startTransition` or `useDeferredValue` does that.
```

## Quick revision {#quick-revision}

- Concurrent rendering = React can keep several UI versions in progress, pause rendering, yield to the browser, and discard stale work. Single thread; interleaving, not parallelism.
- Render phase: pure, interruptible, may run several times. Commit phase: DOM writes, synchronous, never interrupted.
- Fiber turns recursion into a loop over linked fibers; `shouldYield()` checks a ~5 ms time slice between components, never inside one.
- Interruption restarts the low-priority render from scratch with the newer state.
- Lanes: sync (discrete events), continuous (mousemove, scroll), default (outside events), transition, retry, idle. Priority comes from call context.
- Same-lane updates batch; expired low-priority work eventually renders synchronously (no starvation).
- Urgent = direct feedback for a physical action (input value, checkbox). Non-urgent = changing what is shown (results, tab content, charts).
- Enabled by `createRoot`; opt in per update with `startTransition`, `useTransition`, `useDeferredValue`, Suspense.
- External stores need `useSyncExternalStore` to avoid tearing.

## Key takeaways {#key-takeaways}

- Concurrent rendering makes React responsive under heavy rendering by making the render phase pausable and abandonable; the commit phase stays atomic.
- It is a scheduling improvement, not a speed-up: interrupted work is thrown away, so reduce work with memoisation or virtualisation as well.
- React assigns each update a priority lane based on where the update was triggered; you lower an update's priority by wrapping it in a transition.
- Split each user action into the urgent part (what the control shows) and the non-urgent consequence (what it causes).
- Purity is a hard requirement: anything in a component body may run several times or for renders that never commit.
