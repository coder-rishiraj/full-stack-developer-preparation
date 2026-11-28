---
summary: useDeferredValue gives you a copy of a value that is allowed to lag behind, so an expensive part of the screen can update in an interruptible background render while the rest stays responsive. You will learn how its two-pass rendering works, why it needs memoisation, how it interacts with Suspense, and when to choose it over useTransition.
difficulty: advanced
minutes: 40
objectives:
  - Explain the two renders useDeferredValue causes and what each one sees
  - Use useDeferredValue with memo to keep an input responsive while a slow list updates
  - Show stale-content feedback by comparing a value with its deferred copy
  - Use the React 19 initialValue argument and explain when it helps
  - Choose between useTransition and useDeferredValue for a given component design
---

## Introduction

Some components receive a value they cannot control. A `ResultsList` gets `query` as a prop; it did not call `setQuery` and cannot wrap that call in a transition. Yet rendering the list for every keystroke is expensive, and the parent's input stutters as a result.

`useDeferredValue` solves this from the receiving side. You pass it a value, and it returns a version of that value that may **lag behind**. When the value changes, React first re-renders with the *old* deferred value — so anything that depends on the deferred copy can be skipped and the urgent update stays cheap — and then starts a background render with the new value. That background render is interruptible exactly like a transition: if the value changes again before it finishes, React abandons it and starts again with the newest value.

```js
const deferredQuery = useDeferredValue(query);
```

Where [[b4-transitions]] marks an *update* as non-urgent at the place it is made, `useDeferredValue` marks a *value* as allowed to be stale at the place it is used. Both rely on [[b4-concurrent-rendering]].

## Before you start

- **Concurrent rendering and lanes** — urgent versus non-urgent updates and interruptible renders. See [[b4-concurrent-rendering]].
- **Transitions** — what a transition render is, since the deferred render behaves like one. See [[b4-transitions]].
- **`memo`** — skipping a component's render when its props are unchanged. See [[b4-react-memo]].
- **Suspense** — boundaries and fallbacks, for the data-loading section. See [[b4-suspense]].

## The intuition

Think of a live sports scoreboard and a detailed statistics page. The scoreboard updates the instant a goal is scored. The statistics page is recalculated in the back office, and while that happens it keeps showing the previous figures, perhaps greyed out. If another goal is scored mid-calculation, the back office starts over with the newer score instead of publishing figures that are already out of date. `query` is the scoreboard; `deferredQuery` is what the statistics page is currently based on.

Where the analogy stops working: there is no fixed delay. If the device is fast and nothing else is happening, the background render finishes within the same frame and the "lag" is invisible.

## How it works: two renders per change

Suppose `query` changes from `"a"` to `"ab"`. React does two passes:

1. **Urgent render.** The component renders with `query === "ab"` but `useDeferredValue` still returns `"a"`. Children that receive `deferredQuery` see the same prop as before; if they are memoised, React skips them. This render commits quickly.
2. **Background render.** React schedules a render in a transition lane in which `useDeferredValue` returns `"ab"`. Now the memoised children re-render with the new value. This render yields to the browser, and if `query` changes again it is discarded.

Running a component that logs both values, under React 19.2 in Node with jsdom, shows the sequence:

```output
D render q=x deferred=x
D render q=xy deferred=x
D render q=xy deferred=xy
```

The first line is the initial mount: there is no previous value, so the deferred copy equals the value. The second line is the urgent pass after the prop changed to `"xy"`; the deferred copy still holds `"x"`. The third line is the background pass.

React compares values with `Object.is`. If the value has not changed, nothing is deferred. This is why the value should be a primitive or an object created outside rendering: passing `useDeferredValue({ q })` creates a new object every render, so React thinks the value changed every time and schedules needless background renders.

### Why memo is essential

The urgent pass only saves work if the expensive child is *skipped* during it. Without `memo`, the parent re-rendering causes the child to re-render too — with the old deferred value, but at full cost, in the urgent lane — and you have made things worse by rendering it twice. With `memo`, the child's props are unchanged in the urgent pass (`deferredQuery` still holds the old value), so React skips it entirely.

### A complete example

```jsx title="DeferredSearch.jsx"
const SlowList = memo(function SlowList({ text }) {
  const items = [];
  for (let i = 0; i < 250; i++) {
    const start = performance.now();
    while (performance.now() - start < 0.5) {} // ~125 ms for the whole list
    items.push(<li key={i}>{text} - item {i}</li>);
  }
  return <ul>{items}</ul>;
});

function App() {
  const [text, setText] = useState("");
  const deferredText = useDeferredValue(text);
  const isStale = text !== deferredText;

  return (
    <>
      <input value={text} onChange={(e) => setText(e.target.value)} />
      <div style={{ opacity: isStale ? 0.5 : 1 }}>
        <SlowList text={deferredText} />
      </div>
    </>
  );
}
```

Type quickly. Each keystroke commits the urgent pass at once, so the input never lags. The list catches up when you pause, and while it lags behind, `isStale` dims it. If you remove `memo`, typing becomes slower than with no deferral at all, because the list renders in both passes. If you pass `text` instead of `deferredText` to the list, there is nothing to defer and the input blocks for the full list render on every key.

### Stale feedback

`text !== deferredText` is the idiomatic "is the background render pending" check. It plays the role that `isPending` plays for `useTransition`. As with transitions, keep the feedback subtle — dim the old content rather than replacing it — and consider a short CSS delay so it does not flicker on fast devices.

### The initialValue argument (React 19)

React 19 added an optional second argument:

```js
const deferredQuery = useDeferredValue(query, "");
```

On the **first render** the hook returns `initialValue` and then schedules a background render with the real value. Verified under React 19.2, a component mounted with `query = "hi"` and `initialValue = ""` renders twice:

```output
I render q=hi deferred=
I render q=hi deferred=hi
```

This helps when the initial content is expensive: the first paint can show something cheap (an empty list or a skeleton) and fill in the heavy content in the background. Without `initialValue`, the first render uses the real value directly because there is no older value to fall back to. On later updates the argument is ignored.

### Deferred values and Suspense

If the background render suspends — for example, a list that fetches results for the new query with `use(promise)` — React does not show the Suspense fallback. The background render simply does not commit, and the user keeps seeing the old results (stale but useful) until the new data is ready. Combined with the `isStale` dimming this gives a search experience that never flashes a spinner after the first load. A boundary that has never shown content still shows its fallback. See [[b4-concurrent-suspense]] for the full rules.

### Two details that surprise people

- If the update that changed the value was *already* a transition, `useDeferredValue` returns the new value immediately and does not schedule a second, deferred render: the update is already non-urgent, so there is nothing to gain.
- Effects inside the background render run only when it commits. A discarded background render runs no effects.

## In real systems

- **Search-as-you-type** in design systems and admin tools: the input is urgent, the results list reads the deferred query.
- **Components fed by a store or a parent's prop** where you cannot change how the update is made, such as a chart component in a shared library that receives `data` from many callers.
- **Previewing**: a Markdown editor where the textarea is urgent and the rendered preview reads the deferred text.
- **Data-fetching lists with Suspense**: keep previous results visible while the next page or query loads.

## Trade-offs and alternatives

`useDeferredValue` is not a debounce. A debounce waits a fixed time (say 300 ms) even on a fast machine and then does the work once; `useDeferredValue` starts immediately and yields only if the device is busy, so fast devices see results almost instantly and slow ones stay responsive. Neither replaces the other for network calls: `useDeferredValue` does not reduce how many requests your code fires. If each value triggers a fetch, you still need debouncing, caching or request cancellation. See [[b4-effect-race-conditions]].

Costs: a second render for each change, and the need for `memo` on the slow part. If the slow component can be made cheap (virtualisation, removing work), that is better than deferring it.

## useTransition vs useDeferredValue {#b4-transition-vs-deferred}

`useTransition` and `useDeferredValue` produce the same kind of render — a low-priority, interruptible render that keeps old content on screen and can be discarded — but they attach to different points in your code. **useTransition wraps the update; useDeferredValue wraps the value.** The choice depends on which one you have access to and what feedback you want.

### The same problem, solved both ways

With `useTransition`, the component that owns the state splits it into urgent and non-urgent pieces:

```jsx title="WithTransition.jsx"
const Results = memo(function Results({ query }) {
  return <p>Results for "{query}"</p>;
});

function App() {
  const [text, setText] = useState("");    // urgent copy for the input
  const [query, setQuery] = useState("");  // transition copy for the results
  const [isPending, startTransition] = useTransition();

  return (
    <>
      <input
        value={text}
        onChange={(e) => {
          setText(e.target.value);
          startTransition(() => setQuery(e.target.value));
        }}
      />
      {isPending && <span> updating...</span>}
      <Results query={query} />
    </>
  );
}
```

With `useDeferredValue`, there is one state variable and the consumer derives the lagging copy:

```jsx title="WithDeferred.jsx"
const Results = memo(function Results({ query }) {
  return <p>Results for "{query}"</p>;
});

function App() {
  const [text, setText] = useState("");
  const query = useDeferredValue(text);

  return (
    <>
      <input value={text} onChange={(e) => setText(e.target.value)} />
      {text !== query && <span> updating...</span>}
      <Results query={query} />
    </>
  );
}
```

Both keep the input responsive and render `Results` in the background. The transition version needs two state variables and access to the setter. The deferred version needs only the value, which is why it fits a child that receives props.

### Comparison

| | `useTransition` | `useDeferredValue` |
|---|---|---|
| What you wrap | The `setState` call | A value you read |
| Needs access to the setter | Yes | No; works on props and context |
| Pending signal | `isPending` | Compare `value !== deferredValue` |
| Handles async work (React 19 Actions) | Yes, pending covers the whole promise | No; it defers rendering only |
| Extra render on change | Urgent `isPending` render | Urgent pass with old value |
| Requires `memo` on the slow part | Not for the transition itself, but helps the pending render | Yes, or there is no benefit |
| Typical owner | The component handling the event, or a router | The component consuming the value |

### Deciding

Ask two questions. **Do I control the update?** If yes and you also want a pending flag that covers async work (saving, navigating), use `useTransition`. If you only have the value — a prop, a context value, a value from a store hook — use `useDeferredValue`. **Is the slow part a single subtree that reads one value?** Then `useDeferredValue` plus `memo` is usually the least code.

Avoid using both for the same value. If the update is already a transition, `useDeferredValue` does nothing extra, as described above.

> [!INTERVIEW] A crisp answer
> "Both schedule an interruptible, low-priority render. `useTransition` marks the state update and gives `isPending`; use it when you own the setter or run an async Action. `useDeferredValue` gives a lagging copy of a value; use it when you only receive the value, and memoise the slow consumer."

## Common mistakes

**Forgetting `memo`.** The slow child renders in both passes and the page gets slower. Wrap it in `memo` and pass it the deferred value.

**Passing the original value to the slow child.** Only children that read the deferred copy are deferred.

**Deferring a fresh object.** `useDeferredValue({ a, b })` changes identity every render and keeps scheduling background renders. Defer primitives, or a memoised object.

**Treating it as a debounce for requests.** It does not reduce fetches; it only reschedules rendering.

**Expecting a fixed delay.** There is none. On a fast device the lag can be imperceptible, which is the intended behaviour.

## Interview perspective

**"How does `useDeferredValue` work?"** On change, React renders first with the previous value so memoised consumers are skipped, then renders in a transition lane with the new value; that render is interruptible and is restarted if the value changes again. Mention `Object.is` comparison and React 19's `initialValue`.

**"Is it a debounce?"** No: no fixed delay, starts immediately, adapts to device speed, does not reduce network calls.

**"Why does it need `memo`?"** Because the benefit comes from skipping the slow child in the urgent pass; without memoisation it re-renders anyway.

## Practice

1. In `DeferredSearch`, log inside `SlowList` and count renders per keystroke with and without `memo`. Explain the numbers.
2. Change the slow list to suspend while "loading" results (create a cached promise per query and read it with `use`). Wrap it in `<Suspense>` and observe that after the first load no fallback appears while typing.
3. A `Chart` component in a shared library receives `points` as a prop and is slow. Callers sometimes update `points` on every mouse move. Decide where to put `useDeferredValue` and what to memoise.
4. Convert `WithTransition` to `WithDeferred` and list exactly what you deleted and what you added.

```quiz
Q: `query` changes from "a" to "ab". During the first (urgent) re-render, what does `useDeferredValue(query)` return?
- [x] "a"
- [ ] "ab"
- [ ] `undefined`
- [ ] The `initialValue` argument
> The urgent pass keeps the previous deferred value so memoised children reading it are skipped and
> the update commits quickly. "ab" arrives in the following background render. `initialValue` only
> applies to the very first render of the component.
```

```quiz
Q: You add `useDeferredValue` but typing is now slower than before. What is the most likely cause?
- [ ] The device is too slow for concurrent rendering
- [x] The slow child is not memoised, so it renders in both the urgent and the background pass
- [ ] `useDeferredValue` adds a 300 ms delay
- [ ] The deferred value must be wrapped in `useMemo`
> Without `memo`, the parent's urgent re-render re-renders the child at full cost (with the old value),
> and the background pass renders it again. There is no fixed delay; the fix is `memo` on the child that
> receives the deferred value.
```

```quiz
Q: A child component receives `filters` from context and renders a slow table. Which API fits best?
- [ ] `useTransition` in the child
- [x] `useDeferredValue` in the child, with the table memoised
- [ ] The standalone `startTransition` in the child
- [ ] Neither; context values cannot be deferred
> The child does not own the setter, so it cannot wrap the update in a transition. `useDeferredValue`
> works on any value, including context, and gives the table a lagging copy it can render in the
> background.
```

## Quick revision {#quick-revision}

- `useDeferredValue(value, initialValue?)` returns a copy of `value` that may lag behind.
- On change: urgent pass with old deferred value, then interruptible transition-lane pass with the new value; discarded if the value changes again.
- Compared with `Object.is`; defer primitives or stable objects.
- Must pair with `memo` on the slow consumer, which receives the deferred value.
- Stale check: `value !== deferredValue`.
- React 19 `initialValue`: first render uses it, then background render with the real value.
- Suspending background render keeps old content (no fallback for already-shown boundaries).
- Inside a transition update, returns the new value immediately.
- Not a debounce: no fixed delay, does not reduce requests.
- `useTransition` wraps the update (needs setter, gives `isPending`, handles async Actions); `useDeferredValue` wraps the value (works on props/context).

## Key takeaways {#key-takeaways}

- `useDeferredValue` lets a value lag so expensive consumers update in the background while the rest of the UI responds immediately.
- Its benefit depends on memoisation: the slow child must be skipped in the urgent pass.
- It shares transition semantics — interruptible, discardable, keeps old content during Suspense — without needing access to the setter.
- Choose `useTransition` when you own the update or need pending state for async work; choose `useDeferredValue` when you only receive the value.
- It adapts to device speed and is not a substitute for debouncing network requests.
