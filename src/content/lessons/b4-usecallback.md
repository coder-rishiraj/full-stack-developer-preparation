---
summary: useCallback keeps the same function object across renders until its dependencies change. You will learn why a component creates new functions on every render, when that actually matters (memoized children and effect dependencies), how stale closures arise, and why wrapping every handler is a waste.
difficulty: intermediate
minutes: 30
objectives:
  - Explain why function identity changes on every render and when that has a visible cost
  - Use useCallback together with memo so a child skips unnecessary renders
  - Shrink dependency arrays with functional state updates to avoid stale closures
  - Explain the exact relationship between useCallback and useMemo
  - Decide when useCallback is unnecessary, including under the React Compiler
---

## Introduction

Every time a function component runs, every arrow function written inside it is created again. `const handleClick = () => { ... }` produces a brand-new function object on each render. Usually nobody notices: the new function behaves exactly like the old one, React attaches it as the handler, and the old one is garbage-collected.

The new identity starts to matter in two situations. When the function is passed to a child wrapped in [[b4-react-memo|`memo`]], the child compares props by reference, sees a "different" function, and re-renders anyway. And when the function is listed in a `useEffect` dependency array, the effect sees a changed dependency on every render and re-runs every time.

**`useCallback`** solves this by returning the *same* function object across renders until one of its dependencies changes:

```tsx title="Signature"
const cachedFn = useCallback(fn, dependencies);
```

It does not call `fn`, does not make `fn` faster, and does not cache what `fn` returns. It caches the function itself. That single idea answers most interview questions about it.

## Before you start

- **useMemo** — `useCallback` is a special case of it; the dependency rules are identical. See [[b4-usememo]].
- **Closures** — a function remembers the variables of the render that created it. See [[b4-stale-closures]].
- **Referential equality** — why two identical-looking functions are not equal. See [[b4-referential-equality]].
- **Passing handlers to children** — see [[b4-passing-handlers]].

## The intuition

Two functions with the same source text are different objects, just like two `{}` literals:

```js title="identity.js"
// Every call of a component body creates new function objects.
function renderComponent(count) {
  const handleClick = () => console.log('count is', count);
  return handleClick;
}

const first = renderComponent(1);
const second = renderComponent(1);
console.log('same function?', first === second);

// A cached function keeps the closure from the render that created it.
let cached = null;
function renderWithEmptyDeps(count) {
  if (cached === null) cached = () => console.log('cached sees', count);
  return cached;
}
renderWithEmptyDeps(1);
const stale = renderWithEmptyDeps(5);
stale();
```

```output
same function? false
cached sees 1
```

The first half shows the problem `useCallback` solves: the same component body, run twice with the same input, produces two unequal functions. The second half shows the price: a cached function keeps the **closure** of the render that created it. If you cache too aggressively — here, forever — the function keeps reading `count` from the first render and is **stale**. `useCallback`'s dependency array is how you tell React when the cached function has become out of date.

## Using useCallback with memo

This is the case `useCallback` exists for. `TodoList` is expensive to render and wrapped in `memo`; the parent also holds unrelated state.

```jsx title="MemoChild.jsx"
const TodoList = memo(function TodoList({ todos, onToggle }) {
  console.log('TodoList rendered');
  return (
    <ul>
      {todos.map((t) => (
        <li key={t.id} onClick={() => onToggle(t.id)}>
          {t.done ? '[x]' : '[ ]'} {t.text}
        </li>
      ))}
    </ul>
  );
});

function App() {
  const [todos, setTodos] = useState([
    { id: 1, text: 'Write lesson', done: false },
    { id: 2, text: 'Review lesson', done: false },
  ]);
  const [draft, setDraft] = useState('');

  // Same function object until... never: the functional update
  // means it does not need `todos` as a dependency.
  const handleToggle = useCallback((id) => {
    setTodos((prev) =>
      prev.map((t) => (t.id === id ? { ...t, done: !t.done } : t)),
    );
  }, []);

  return (
    <>
      <input value={draft} onChange={(e) => setDraft(e.target.value)} />
      <TodoList todos={todos} onToggle={handleToggle} />
    </>
  );
}
```

Typing in the input re-renders `App` on every keystroke. Because `todos` is the same array and `handleToggle` is the same function, `memo` lets `TodoList` skip, and `TodoList rendered` is not logged. Clicking an item creates a new `todos` array, so `TodoList` renders once, as it should.

Two details make this work. First, `memo` and `useCallback` are a pair: without `memo` on the child, the child re-renders whenever the parent does, regardless of prop identity, and `useCallback` achieves nothing. Second, the empty dependency array is correct *only* because of the **functional update** `setTodos(prev => ...)`. The callback never reads `todos` from its closure, so it can never be stale. Had it been written as `setTodos(todos.map(...))`, `todos` would be a dependency, the callback would change whenever `todos` changes, and stability would be reduced. Functional updates are the standard way to keep callback dependency arrays small; see [[b4-usestate-functional-updates]].

## Using useCallback for effect dependencies

The second use is a function called from inside an effect:

```jsx title="EffectDep.jsx"
function SearchResults({ query }) {
  const [log, setLog] = useState([]);

  const buildUrl = useCallback(
    () => `/api/search?q=${encodeURIComponent(query)}`,
    [query],
  );

  useEffect(() => {
    // Re-runs only when buildUrl changes, which is only when query changes.
    setLog((l) => [...l, `would fetch ${buildUrl()}`]);
  }, [buildUrl]);

  return <pre>{log.join('\n')}</pre>;
}

function App() {
  const [query, setQuery] = useState('react');
  const [ticks, setTicks] = useState(0);
  return (
    <>
      <button onClick={() => setTicks((t) => t + 1)}>Re-render ({ticks})</button>
      <button onClick={() => setQuery((q) => q + '!')}>Change query</button>
      <SearchResults query={query} />
    </>
  );
}
```

Clicking **Re-render** does not add a line; clicking **Change query** does. (In development, Strict Mode runs the effect twice on mount, so you may see the first line twice.) Without `useCallback`, every re-render would create a new `buildUrl` and append a line.

Often there is a simpler fix: move the function *inside* the effect and depend on `query` directly. A function used only by one effect does not need to exist outside it. Reach for `useCallback` when the function is also used elsewhere — passed to a child, or shared by two effects.

## How it works internally

`useCallback` stores the same pair that `useMemo` stores on the component's fiber ([[b4-fiber]]): a value and its dependency array. The difference is only in what the value is. `useMemo(() => fn, deps)` calls the outer arrow and stores `fn`; `useCallback(fn, deps)` stores `fn` directly. On each render React compares the dependencies with `Object.is`; on a match it returns the stored function and discards the one you just created, and on a mismatch it stores and returns the new one.

That last sentence explains a common confusion. **The inline function is still created on every render.** `useCallback` cannot prevent JavaScript from evaluating the arrow expression you passed as its argument. It simply throws the new function away and hands you the old one. So `useCallback` saves nothing on function creation; its only benefit is downstream, in whatever compares the function by identity.

## Stale closures and how to avoid them

A cached callback captures the props and state of the render where it was last created. If it reads a value that is not in its dependency array, it reads an old copy:

```jsx title="StaleCallback.jsx"
function App() {
  const [count, setCount] = useState(0);

  // Bug: count is read but not listed, so this always logs 0.
  const report = useCallback(() => {
    console.log('count is', count);
  }, []);

  return (
    <>
      <button onClick={() => setCount((c) => c + 1)}>Increment ({count})</button>
      <button onClick={report}>Report</button>
    </>
  );
}
```

Increment three times, then click **Report**: the console prints `count is 0`. The fixes, in order of preference, are: list `count` as a dependency; or, if the callback only *updates* state, use a functional update so it does not need to read it; or, when a callback must be stable and also read the latest value (a common need for effects), keep the latest value in a ref. React has a dedicated hook for that last case, `useEffectEvent`, stable since React 19.2, which creates a function for use inside effects that always sees the latest props and state without being a dependency. See [[b4-stale-closures]].

> [!WARNING] Silencing the lint rule hides the bug
> Adding `// eslint-disable-next-line react-hooks/exhaustive-deps` to make a callback "stable" is the usual way stale closures reach production. If the dependency changes too often, restructure (functional updates, moving logic, `useEffectEvent`) instead of hiding it.

## The React Compiler

With the **React Compiler** (1.0, October 2025), functions and JSX are memoized automatically at build time, so manual `useCallback` is rarely needed in new code that uses it. You will still meet `useCallback` constantly in existing codebases and libraries, and it remains useful where you need explicit control. See [[b4-react-compiler]].

## Trade-offs and alternatives

| Situation | Use useCallback? |
|---|---|
| Handler passed to a `memo` child | Yes, otherwise `memo` is defeated |
| Function in a `useEffect` dependency array | Yes, or move the function into the effect |
| Function returned from a custom hook | Usually yes, so callers can depend on it ([[b4-custom-hooks]]) |
| Handler on a plain DOM element (`<button onClick>`) | No, DOM elements do not compare props |
| Handler passed to a child that is not memoized | No benefit |
| Project uses the React Compiler | Rarely needed |

The cost is small but real: an allocated dependency array per render, a comparison, retained memory for the old closure, and — the bigger cost — a dependency list to maintain. Wrapping every handler "just in case" adds noise without making anything faster.

## Common mistakes

**Believing useCallback makes the function faster.** It does not touch the function body. For an expensive *result*, use `useMemo`.

**Using it without memo.** If the child re-renders anyway, a stable callback changes nothing.

**Depending on the very state the callback updates.** `useCallback(() => setItems([...items, x]), [items])` changes every time `items` changes — the moment it is used. Write `setItems(prev => [...prev, x])` and drop the dependency.

**Empty dependencies with props read inside.** The callback keeps the first render's props forever. Let the lint rule list them.

**Memoizing a callback but not the other props.** `memo` compares *all* props; one inline object (`style={{...}}`) next to a stable callback still forces a re-render.

## Interview perspective

**"What does useCallback do?"** It returns the same function reference across renders until a dependency changes. It exists for consumers that compare functions by identity: `memo` children, effect dependencies, and other hooks' dependency arrays.

**"Does it make the function faster?"** No — it does not even avoid creating the inline function. This is the most common trap.

**"How do useCallback and useMemo relate?"** `useCallback(fn, deps)` is `useMemo(() => fn, deps)`.

**Follow-ups.** "How do you avoid a stale closure in a stable callback?" Functional updates, correct dependencies, a ref holding the latest value, or `useEffectEvent` for effect logic. "Should every handler be wrapped?" No; only where identity is observed, and the React Compiler removes most of the need.

## Practice

1. Remove `memo` from `TodoList` in the first example and confirm `TodoList rendered` logs on every keystroke even with `useCallback`.
2. Rewrite `handleToggle` to read `todos` directly instead of using a functional update. Which dependency must you add, and what happens to stability?
3. Fix `StaleCallback.jsx` two ways: by adding the dependency, and by making the component print the count without reading a closure.

```quiz
Q: A parent passes `onSave={useCallback(() => save(form), [form])}` to a child that is not wrapped in memo. What does useCallback achieve?
- [ ] The child skips re-rendering when `form` is unchanged
- [ ] `save` runs faster because its result is cached
- [x] Nothing visible: the child re-renders with its parent regardless of prop identity
- [ ] It prevents the inline arrow function from being created
> Without `memo`, a child re-renders whenever its parent does, so a stable function reference is never compared. useCallback never caches results and cannot stop JavaScript from creating the inline arrow; it only returns the previous one.
```

```quiz
Q: Why can `useCallback((id) => setTodos(prev => prev.filter(t => t.id !== id)), [])` safely have an empty dependency array?
- [x] It reads no props or state from its closure; the current list arrives as `prev`
- [ ] State setters are recreated each render, so React tracks them automatically
- [ ] useCallback ignores the dependency array for state updates
- [ ] Empty arrays make React recompute the callback every render
> The functional update receives the latest state as an argument, so the callback never needs `todos` from the render that created it. State setters are stable (not recreated), which is why they do not need listing either.
```

## Quick revision {#quick-revision}

- Inline functions are new objects every render; `useCallback(fn, deps)` returns the previous one until a dep changes (`Object.is`).
- Caches the function, not its result; does not speed it up or avoid creating the inline arrow.
- `useCallback(fn, d)` ≡ `useMemo(() => fn, d)`.
- Useful only where identity is observed: `memo` children, effect/hook dependency arrays, custom-hook return values.
- Pair with `memo`; without it there is no benefit.
- Functional updates shrink dependencies and prevent stale closures; state setters are stable.
- Missing deps → stale closure; do not silence `exhaustive-deps`. `useEffectEvent` (React 19.2) for latest values inside effects.
- React Compiler memoizes callbacks automatically.

## Key takeaways {#key-takeaways}

- useCallback keeps a function's identity stable; that is its only effect.
- It pays off only when something compares the function by reference, mainly `memo` children and dependency arrays.
- A cached function sees the values from the render that created it, so dependencies must be complete.
- Functional state updates are the cleanest way to keep a callback stable and correct.
- Do not wrap handlers by default; measure, and let the React Compiler handle it where available.
