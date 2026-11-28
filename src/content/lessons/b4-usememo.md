---
summary: useMemo caches the result of a calculation between renders and recomputes it only when its dependencies change. You will learn how React decides whether to reuse the cached value, the two real reasons to use it — skipping expensive work and keeping object references stable — and why most code does not need it.
difficulty: intermediate
minutes: 35
objectives:
  - Explain what useMemo caches, when the calculation runs, and how React compares dependencies
  - Choose between useMemo, plain computation during render, and moving work elsewhere
  - Use useMemo to give a memoized child or an effect a stable object reference
  - Debug stale cached values caused by missing dependencies or in-place mutation
  - Explain how the React Compiler changes the need for manual memoization
---

## Introduction

A React function component runs from top to bottom on every render. Anything you calculate inside it — a filtered list, a sorted table, a configuration object — is calculated again each time, even when nothing it depends on has changed. For most calculations that costs microseconds and does not matter. For a few it does: sorting ten thousand rows on every keystroke in an unrelated input makes typing feel sluggish.

**`useMemo`** is the hook that lets a component remember the result of a calculation between renders:

```tsx title="Signature"
const cachedValue = useMemo(calculateValue, dependencies);
```

On the first render React calls `calculateValue` and stores what it returns together with the `dependencies` array. On later renders React compares the new dependencies with the stored ones. If every entry is the same, React hands back the stored result without calling the function. If any entry differs, React calls the function again and stores the new result.

Engineers reach for `useMemo` for two different reasons, and it helps to keep them apart. The first is **skipping expensive work**. The second is **keeping a value's identity stable**, so that a child wrapped in `memo` or an effect that depends on the value does not see a "new" object every render. Both come from the same mechanism; the second is the more common one in real code.

## Before you start

- **Renders and re-renders** — a component function runs again whenever its state, its parent or a context it reads changes. See [[b4-why-rerenders]].
- **Referential equality** — two objects with the same contents are still different values to `Object.is`. See [[b4-referential-equality]].
- **Pure rendering** — render code must not have side effects. See [[b4-pure-rendering]].
- **Effect dependencies** — `useMemo` uses the same dependency-array rules as `useEffect`. See [[b4-effect-dependencies]].

## The intuition

Think of a spreadsheet cell with a formula such as `=SORT(A1:A10000)`. The spreadsheet does not re-sort every time you type into some unrelated cell; it recomputes only when a cell the formula reads from changes. `useMemo` gives a component the same behaviour: you write the formula (the function) and list the cells it reads (the dependencies).

The analogy stops in one place. A spreadsheet tracks which cells a formula reads automatically. React does not: it trusts the dependency array you write. If you forget a dependency, React keeps returning the old answer, and nothing warns you at runtime. That is why the `react-hooks/exhaustive-deps` lint rule matters as much here as it does for effects.

## How React compares dependencies

React compares each dependency with its previous value using **`Object.is`**, one position at a time. `Object.is` behaves like `===` except for two edge cases, and — crucially — it compares objects and arrays by reference, not by contents:

```js title="object-is.js"
const prev = [1, 2];
const sameRef = prev;
const copy = [1, 2];
console.log(Object.is(prev, sameRef));
console.log(Object.is(prev, copy));
console.log(Object.is(NaN, NaN), NaN === NaN);
console.log(Object.is(0, -0), 0 === -0);
```

```output
true
false
true false
false true
```

The second line is the one that matters in practice. A dependency that is a freshly created array or object — `{ theme, locale }` written inline in the component, or `props.items.filter(...)` — is different on every render, so a `useMemo` that depends on it recomputes every time and gives you nothing.

The following model reproduces the decision React makes. It is not React's code, but it follows the same rules: compare positionally with `Object.is`, reuse on a full match, otherwise run the function and store the result.

```js title="memo-model.js"
// A tiny model of how useMemo decides whether to recompute.
function depsEqual(prev, next) {
  if (prev === null) return false;
  for (let i = 0; i < prev.length; i++) {
    if (!Object.is(prev[i], next[i])) return false;
  }
  return true;
}

function makeMemo() {
  let cache = null; // { value, deps }
  return function useMemoModel(factory, deps) {
    if (cache && depsEqual(cache.deps, deps)) return cache.value;
    const value = factory();
    cache = { value, deps };
    return value;
  };
}

const useMemoModel = makeMemo();
let runs = 0;
const products = [{ name: 'pear' }, { name: 'apple' }];

function render(list, key) {
  return useMemoModel(() => {
    runs++;
    return [...list].sort((a, b) => a[key].localeCompare(b[key]));
  }, [list, key]);
}

const r1 = render(products, 'name');
console.log(r1.map((p) => p.name).join(','), '| runs:', runs);

const r2 = render(products, 'name'); // same array, same key
console.log('second render | runs:', runs, '| same object:', r1 === r2);

const r3 = render([...products], 'name'); // equal contents, new array
console.log('new array     | runs:', runs, '| same object:', r2 === r3);
```

```output
apple,pear | runs: 1
second render | runs: 1 | same object: true
new array     | runs: 2 | same object: false
```

Three things are visible here. The calculation ran once for the first two renders, and the second render got back *the very same array object* — not just an equal one. That identity is what makes `useMemo` useful for stability. And passing a copy with identical contents forced a recomputation, because `Object.is` saw a new array.

Notice also that the sort copies the list (`[...list]`) before sorting. `Array.prototype.sort` sorts in place, and mutating a prop or state array during render breaks React's assumptions. ES2023's `list.toSorted(compare)` does the same job without the spread.

## Use 1: skipping an expensive calculation

Here is the classic case: a list that is filtered by a search box, inside a component that also re-renders for unrelated reasons (a theme toggle).

```jsx title="FilteredList.jsx"
const allTodos = Array.from({ length: 20000 }, (_, i) => ({
  id: i,
  text: `Task number ${i}`,
}));

function filterTodos(todos, query) {
  let calls = 0;
  const result = todos.filter((t) => {
    calls++;
    return t.text.includes(query);
  });
  console.log(`filtered ${calls} todos`);
  return result;
}

function App() {
  const [query, setQuery] = useState('99');
  const [dark, setDark] = useState(false);

  // Recompute only when the query changes, not when the theme changes.
  const visible = useMemo(() => filterTodos(allTodos, query), [query]);

  return (
    <div style={{ background: dark ? '#222' : '#fff', color: dark ? '#eee' : '#111' }}>
      <button onClick={() => setDark((d) => !d)}>Toggle theme</button>
      <input value={query} onChange={(e) => setQuery(e.target.value)} />
      <p>{visible.length} matches</p>
    </div>
  );
}
```

When the preview first renders, the console prints `filtered 20000 todos`. Clicking **Toggle theme** re-renders `App`, but `query` has not changed, so React returns the cached array and nothing new is logged. Typing in the input changes `query`, and the filter runs again. In development with [[b4-strict-mode]] you may see the log twice on mount or on a change, because Strict Mode calls the calculation twice to surface impure code; React keeps one of the results.

How expensive is "expensive"? React's documentation suggests a rough rule: wrap `console.time` / `console.timeEnd` around the calculation, and if it adds up to a significant amount — around 1 ms or more — memoizing may be worthwhile. Measure in a production build with CPU throttling, since development builds are slower and your machine is probably faster than your users'. The [[b4-profiler]] is the tool for finding which renders are actually slow.

## Use 2: keeping a reference stable

The second use has nothing to do with cost. A child wrapped in [[b4-react-memo|`memo`]] skips re-rendering only when every prop is `Object.is`-equal to last time. An object created inline is new on every render, which silently defeats `memo`:

```jsx title="StableConfig.jsx"
const Chart = memo(function Chart({ options }) {
  console.log('Chart rendered with', options.color);
  return <div style={{ color: options.color }}>chart</div>;
});

function App() {
  const [count, setCount] = useState(0);
  const [color, setColor] = useState('teal');

  // Without useMemo this would be a new object every render,
  // and Chart would re-render on every click of the counter.
  const options = useMemo(() => ({ color }), [color]);

  return (
    <>
      <button onClick={() => setCount((c) => c + 1)}>Clicked {count}</button>
      <button onClick={() => setColor((c) => (c === 'teal' ? 'tomato' : 'teal'))}>
        Swap colour
      </button>
      <Chart options={options} />
    </>
  );
}
```

Clicking the counter re-renders `App` but logs nothing from `Chart`; swapping the colour logs a new line. Replace the `useMemo` line with `const options = { color };` and every counter click logs again. The same reasoning applies when an object is a dependency of `useEffect`: a fresh object makes the effect re-run on every render, and memoizing it (or, better, depending on its primitive fields) stops that. See [[b4-memo-context-values]] for the same problem with context provider values.

## How it works internally

Each component instance is represented by a **fiber** ([[b4-fiber]]), and each hook call stores its data in a linked list on that fiber, in call order — which is why hooks must be called in the same order every render ([[b4-rules-of-hooks]]). For `useMemo`, the stored entry holds a pair: the last result and the last dependency array.

On mount, React calls the function, stores `[value, deps]` and returns `value`. On update, React reads the stored pair, compares dependencies positionally with `Object.is`, and either returns the stored value or calls the function and replaces the pair. The work happens **during render**, synchronously, before the component returns its JSX — unlike `useEffect`, which runs after the commit. That is why the function must be pure: it may run during a render that is later thrown away, and in Strict Mode it runs twice.

Three consequences follow. The cache belongs to one component instance, so two `<FilteredList>` elements each have their own. The cache is dropped when the component unmounts, or when its state is reset with a new `key`. And React treats the cache as a performance hint, not a guarantee: the documentation reserves the right to discard cached values (for example, for components that suspend during their first mount), so code must still be correct if the calculation runs again. Never use `useMemo` to keep something alive that must not be recreated — a WebSocket, a store — use `useRef` or `useState` with an initializer for that.

## useMemo, useCallback and the React Compiler

`useCallback(fn, deps)` is exactly `useMemo(() => fn, deps)`: it caches a function reference instead of a computed value. It is covered in [[b4-usecallback]].

The **React Compiler** (stable since October 2025, version 1.0) analyses components at build time and inserts equivalent memoization automatically, at a finer grain than people write by hand. In a codebase that uses it, most manual `useMemo` calls for stability become unnecessary; they remain an escape hatch when you need precise control, for instance over an effect's dependencies. See [[b4-react-compiler]] and [[b4-automatic-memoization]].

## Trade-offs and alternatives

Memoization is not free. Every `useMemo` allocates a dependency array each render, compares it, and keeps the old result alive in memory. It also adds a dependency list that must be kept correct as the code changes. For a `.map` over twenty items or a string concatenation, the bookkeeping costs about as much as the work.

Before reaching for `useMemo`, the React documentation suggests cheaper fixes that remove the problem instead of caching around it:

| Alternative | When it beats useMemo |
|---|---|
| Compute in the event handler and store the result | The value changes only when the user acts, not on every render |
| Move state down into a smaller component | Unrelated state was causing the expensive parent to re-render |
| Pass JSX as `children` | The wrapper's state changes, but the children do not depend on it |
| Depend on primitives instead of objects | An effect only needs `options.color`, not `options` |
| Move work to the server or a Web Worker | The calculation is genuinely heavy (hundreds of milliseconds) |

| Use useMemo | Skip it |
|---|---|
| Profiling shows a slow pure calculation re-running needlessly | The calculation is trivial |
| An object or array is passed to a `memo` child or used as a dependency | The receiving child is not memoized and nothing depends on identity |
| The React Compiler is not in use and you need stable identities | The React Compiler already handles it |

See [[b4-when-memoization-helps]] and [[b4-when-not-memoize]] for a longer treatment.

## Common mistakes

> [!MISTAKE] Missing a dependency
> `useMemo(() => sortBy(items, key), [items])` ignores `key`. Changing the sort key leaves the old order on screen. Every value from the component scope that the function reads — props, state, other derived values — must be listed. Let the exhaustive-deps lint rule check this.

**Mutating data in place.** If you `push` into a state array and then set the same array back, `Object.is` sees the same reference, so `useMemo` returns the stale cached result (and React may skip the render entirely). Create new arrays and objects when updating state; see [[b4-state-immutability]].

**Depending on a value that is new every render.** `useMemo(() => compute(opts), [opts])` where `opts = { a, b }` is built inline above it recomputes on every render. Either memoize `opts` too, build it inside the `useMemo`, or depend on `a` and `b` directly.

**Side effects in the calculation.** Fetching data, calling `setState` or writing to the DOM inside `useMemo` runs during render, may run twice in Strict Mode, and may run for renders that never commit. Side effects belong in event handlers or `useEffect`.

**Believing useMemo stops re-renders.** `useMemo` never prevents the component that calls it from rendering. It only makes one value inside that render reuse its previous result. Skipping a child's render needs `memo` on the child *plus* stable props.

**Omitting the array.** `useMemo(fn)` with no second argument recomputes every render — the cache is never used.

## Interview perspective

**"What does useMemo do?"** A strong answer: it caches the *return value* of a pure function between renders of one component instance, recomputing only when a dependency changes by `Object.is`. Mention both uses — avoiding expensive recomputation and preserving reference identity for `memo` children or effect dependencies.

**"useMemo versus useCallback?"** `useMemo` caches the result of calling a function; `useCallback` caches the function itself. `useCallback(fn, d)` equals `useMemo(() => fn, d)`.

**"When would you not use it?"** Cheap calculations, values not passed to anything identity-sensitive, and codebases using the React Compiler. Say that you would profile first.

**Follow-ups.** "Can useMemo replace useEffect?" No — it runs during render and must be pure; effects synchronise with external systems after commit. "Is the cache guaranteed?" No; React may discard it, so it must only be an optimisation. "Does useMemo run on the server?" Yes, the calculation runs during server rendering too, but there is no later render to reuse it.

## Practice

1. Take the `FilteredList` example and add a second piece of state, `showDone`, that also affects filtering. Update the dependencies and confirm in the console that toggling the theme still logs nothing.
2. In the `StableConfig` example, remove `useMemo` and count how many times `Chart` renders after five counter clicks. Then fix it without `useMemo` by passing `color` as a primitive prop.
3. Find a `useMemo` in a project you know whose dependency is an object created during render. Explain why it never hits the cache, and fix it.

```quiz
Q: A component computes `const opts = { size };` and then `const layout = useMemo(() => measure(opts), [opts]);`. How often does `measure` run?
- [ ] Only when `size` changes
- [x] On every render
- [ ] Only on the first render
- [ ] Never, because objects cannot be dependencies
> `opts` is a new object each render, and `Object.is` compares objects by reference, so the dependency always differs and the cache is never used. Depending on `size` directly, or building the object inside the `useMemo`, fixes it.
```

```quiz
Q: Which statement about useMemo is correct?
- [ ] It runs its function after the component commits, like an effect
- [ ] It prevents the component that calls it from re-rendering
- [x] Its function runs during render, so it must be pure
- [ ] React guarantees the cached value is never discarded
> The calculation runs synchronously during render, before JSX is returned, so it must not have side effects. It never stops the calling component from rendering, and React documents the cache as an optimisation that it may drop.
```

## Quick revision {#quick-revision}

- `useMemo(fn, deps)` caches `fn()`'s result per component instance; recomputes when any dep changes by `Object.is`.
- Runs during render, synchronously; `fn` must be pure. Strict Mode calls it twice in development.
- Two uses: skip expensive work (measure first, roughly 1 ms+), and keep object/array identity stable for `memo` children and effect dependencies.
- Objects and arrays created during render are new each time — as dependencies they defeat the cache.
- Cache is lost on unmount or `key` change; React may discard it, so correctness must not depend on it.
- `useCallback(fn, d)` ≡ `useMemo(() => fn, d)`.
- Prefer removing the cause: move state down, compute in handlers, pass `children`, depend on primitives.
- The React Compiler (1.0, 2025) memoizes automatically; manual `useMemo` becomes an escape hatch.

## Key takeaways {#key-takeaways}

- `useMemo` remembers a calculated value and recalculates only when its dependencies change.
- Dependencies are compared by reference, so the array must list every value read and must not contain objects rebuilt every render.
- It is a performance optimisation, never a correctness tool; the code must work if the calculation reruns.
- Most of its real value is reference stability for memoized children and effects, not raw speed.
- Profile before adding it, and prefer restructuring code when that removes the need.
