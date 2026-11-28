---
summary: Memoization lets React reuse work — skipping a component's render, a calculation, or a new function — when the inputs have not changed. You will learn how `React.memo`, `useMemo` and `useCallback` decide "unchanged" through shallow comparison and referential equality, and how to tell the cases where they speed an app up from the ones where they only add cost.
difficulty: intermediate
minutes: 60
objectives:
  - Explain how `React.memo` decides to skip a render, and why context and state changes bypass it
  - Implement shallow comparison and predict its result for primitives, objects, arrays and functions
  - Explain referential equality and identify props that receive a new identity on every render
  - Combine `React.memo` with `useMemo` and `useCallback` so a memoized child actually skips renders
  - Decide, from Profiler evidence, when memoization helps and when it is wasted or harmful
---

## Introduction

[[b4-performance-model|The performance model]] showed that when a component renders, React renders its entire subtree by default. For most components that is fine. For a chart that takes 40 ms, or a table of 1,000 rows, repeating that work on every keystroke makes an app feel slow.

**Memoization** is caching the result of a computation so it can be reused when the same inputs come back. React offers it at three levels. `React.memo` caches a *component's rendered output* and skips the render when the props are the same. `useMemo` caches a *value* computed during render. `useCallback` caches a *function* so its identity stays the same between renders. All three rest on one question — "are the inputs the same as last time?" — and React answers it with **referential equality** applied by **shallow comparison**. Understanding those two ideas is what separates memoization that works from memoization that silently does nothing.

This lesson covers each tool, the comparison rules underneath, and the judgement call that interviewers and code reviewers care about: when memoization helps and when it hurts. The hooks themselves are introduced in [[b4-usememo]] and [[b4-usecallback]]; this lesson is about using them for performance.

## Before you start

- **Why components re-render** — the four triggers, especially "parent rendered". See [[b4-why-rerenders]].
- **`useMemo` and `useCallback` basics** — their signatures and dependency arrays. See [[b4-usememo]] and [[b4-usecallback]].
- **JavaScript equality** — `===` and how objects are compared by reference. See [[b1-strict-equality]].
- **The Profiler** — to measure whether memoization helped. See [[b4-profiler]].

## The intuition

Imagine an accountant who prepares a report from a folder of receipts. A careful accountant keeps a copy of the last report and, before redoing the work, checks whether the folder is the same one as last time. If it is, they hand back the old report in seconds. That check is memoization.

The important detail is *how* the accountant checks. Reading every receipt to see whether any changed would take nearly as long as redoing the report. So the accountant checks something cheap: is this the very same folder object they saw before? That is fast, but it has a consequence. If someone photocopies the receipts into a new folder, the contents are identical but the folder is different, and the accountant redoes the work. If someone secretly edits a receipt inside the old folder, the accountant does not notice and hands back an out-of-date report. React's memoization has exactly these two behaviours, and most memoization bugs are one of them.

## React.memo {#b4-react-memo}

**`React.memo`** is a function that wraps a component and returns a new component that skips re-rendering when its props have not changed. Normally a child re-renders whenever its parent does; a memoized child first compares its new props with its previous props and, if they are equal, reuses its previous output. It is the component-level form of memoization.

```jsx title="MemoBasics.jsx"
import { useState, memo } from 'react';

const Greeting = memo(function Greeting({ name }) {
  console.log(`render Greeting(${name})`);
  return <h3>Hello, {name}</h3>;
});

function App() {
  const [count, setCount] = useState(0);
  const [name, setName] = useState('Ada');
  return (
    <>
      <button onClick={() => setCount(c => c + 1)}>Count: {count}</button>
      <button onClick={() => setName(n => (n === 'Ada' ? 'Grace' : 'Ada'))}>Swap name</button>
      <Greeting name={name} />
    </>
  );
}
```

On mount the console shows `render Greeting(Ada)`. Clicking "Count" re-renders `App`, but `Greeting` receives `name="Ada"` again, so `memo` skips it and nothing is logged. Clicking "Swap name" changes the prop, and the console shows `render Greeting(Grace)`. Remove `memo` and every click logs a render.

### What `memo` does and does not skip

`memo` only intercepts one trigger: the parent rendering. It does not stop:

- **The component's own state updates.** If `Greeting` had its own `useState` and set it, it would re-render normally.
- **Context changes.** If `Greeting` calls `useContext(Theme)` and the theme provider's value changes, it re-renders even though its props are equal. This was verified with React 19.2: a `memo` component reading context re-rendered on every provider value change.
- **Updates from an external store** that the component subscribes to.

`memo` is also a *performance hint*, not a guarantee. React's documentation reserves the right to re-render a memoized component anyway in some situations, so code must never depend on `memo` to be correct — only to be faster.

### The comparison and the custom comparator

By default `memo` compares every prop with `Object.is`, one level deep — a **shallow comparison**, covered in the next section. You can pass a second argument, `arePropsEqual(prevProps, nextProps)`, that returns `true` when the render should be skipped:

```jsx title="CustomCompare.jsx"
import { memo } from 'react';

function Chart({ points, title }) {
  console.log('render Chart');
  return <p>{title}: {points.length} points</p>;
}

// Re-render only when the data version or title changes.
const MemoChart = memo(Chart, (prev, next) =>
  prev.points.version === next.points.version && prev.title === next.title,
);

function App() {
  return <MemoChart points={Object.assign([1, 2, 3], { version: 1 })} title="Sales" />;
}
```

A custom comparator is rarely the right fix. It must compare *every* prop the component uses, including functions; if it ignores a callback prop, the component keeps the stale callback and calls an outdated closure (see [[b4-stale-closures]]). Deep equality comparators can cost more than the render they avoid. Usually the better fix is to keep props stable so the default comparison works.

### Writing it

`memo` takes a component and returns a component; give the inner function a name so DevTools and error messages show it. It works with any function component and with components using `forwardRef`. In DevTools the wrapped component shows a `Memo` badge.

> [!NOTE] React Compiler
> [[b4-react-compiler-performance|React Compiler]] (version 1.0, released in 2025, opt-in) rewrites components at build time to cache JSX and values automatically, which achieves the effect of `memo`, `useMemo` and `useCallback` without writing them. Code bases without the compiler — still the majority — need the manual tools in this lesson, and understanding them is how you reason about what the compiler does.

## Shallow Comparison {#b4-shallow-comparison}

**Shallow comparison** checks whether two objects have the same set of keys and whether each pair of values at those keys is identical, without looking inside nested objects. It is how `React.memo` compares props by default, and the same one-level idea is how `useMemo`, `useCallback` and `useEffect` compare their dependency arrays (item by item with `Object.is`). It is fast because it does one identity check per key, no matter how large the values are.

The algorithm is short enough to write out. This version follows the same rules as React's internal `shallowEqual`:

```js title="shallowEqual.js"
function shallowEqual(a, b) {
  if (Object.is(a, b)) return true;
  if (typeof a !== 'object' || a === null || typeof b !== 'object' || b === null) {
    return false;
  }
  const keysA = Object.keys(a);
  const keysB = Object.keys(b);
  if (keysA.length !== keysB.length) return false;
  for (const key of keysA) {
    if (!Object.hasOwn(b, key) || !Object.is(a[key], b[key])) return false;
  }
  return true;
}

const tags = ['react'];
console.log(shallowEqual({ id: 1, tags }, { id: 1, tags }));
console.log(shallowEqual({ id: 1, tags }, { id: 1, tags: ['react'] }));
console.log(shallowEqual({ id: 1, style: { color: 'red' } }, { id: 1, style: { color: 'red' } }));
console.log(shallowEqual({ n: NaN }, { n: NaN }));
console.log(shallowEqual({ a: 1 }, { a: 1, b: undefined }));
tags.push('perf');
console.log(shallowEqual({ id: 1, tags }, { id: 1, tags }));
```

```output
true
false
false
true
false
true
```

Walk through each line:

1. Both objects hold the *same* `tags` array, so every value is identical: equal.
2. `tags: ['react']` is a new array with the same contents. Shallow comparison does not look inside it, so it sees a different array: not equal.
3. The same happens with an inline `style` object. This is the most common reason a memoized component re-renders.
4. `Object.is(NaN, NaN)` is `true`, unlike `NaN === NaN`, so the objects are equal.
5. A different number of keys means not equal, even though `b` is `undefined`.
6. After `tags.push`, the array's *contents* changed but its identity did not, so the comparison still says equal. A memoized component receiving this array would not re-render and would show stale data. This is why React state must be updated immutably ([[b4-state-immutability]]).

### Why shallow and not deep

A deep comparison would walk into nested objects and arrays. It would make cases 2 and 3 equal, but it costs time proportional to the size of the data on *every* render — comparing a 10,000-item array to decide whether to skip rendering it could take as long as rendering. Deep comparison also cannot reasonably compare functions. Shallow comparison is constant work per prop, and it works perfectly with immutable updates: if data is never mutated, a changed value always has a new identity and an unchanged value keeps its old one. React chose shallow comparison because it fits the immutable data model React already asks you to follow.

```quiz
Q: A memoized component receives `items={todos}`. The parent runs `todos.push(newTodo)` and then re-renders. What does the memoized component do?
- [ ] Re-renders, because the array has a new element
- [x] Skips the render, because `todos` is still the same array reference
- [ ] Throws an error about mutated props
- [ ] Re-renders only if the array is longer than before
> Shallow comparison checks identity, and `push` mutates the same array. The component keeps showing the old list. Creating a new array (`[...todos, newTodo]`) gives a new identity, which both triggers the parent's state update and makes `memo` see a change.
```

## Referential Equality {#b4-referential-equality}

**Referential equality** means two values are the same *reference* — the same object in memory — rather than two objects that happen to look alike. In JavaScript, primitives (numbers, strings, booleans, `null`, `undefined`, symbols, bigints) are compared by value, but objects, arrays and functions are compared by reference. Every object literal, array literal and function expression creates a new reference when it runs. Since a component's body runs on every render, anything created there is a new reference on every render.

```js title="referentialEquality.js"
console.log(1 === 1, 'a' === 'a');
console.log({} === {}, [] === []);
const f1 = () => {};
const f2 = () => {};
console.log(f1 === f2, f1 === f1);
console.log(NaN === NaN, Object.is(NaN, NaN));
console.log(0 === -0, Object.is(0, -0));

const user = { name: 'Ada' };
const same = user;
same.name = 'Grace';
console.log(user === same, user.name);

const copy = { ...user, name: 'Linus' };
console.log(user === copy);

function makeHandler() {
  return () => console.log('clicked');
}
console.log(makeHandler() === makeHandler());
```

```output
true true
false false
false true
false true
true false
true Grace
false
false
```

The last line is the important one for React. `makeHandler` stands in for a component: calling it twice creates two different functions with identical code. In the same way, `onClick={() => select(id)}` in a component's JSX is a different function on each render. React uses `Object.is` for all its comparisons, which behaves like `===` except for the `NaN` and `-0` cases shown.

### Where new references come from in a component

Each of these creates a new reference every time the component renders:

- Object literals: `style={{ margin: 8 }}`, `options={{ sort: 'asc' }}`
- Array literals and array methods: `columns={['name', 'price']}`, `items={list.filter(isVisible)}`
- Functions: `onSave={() => save(id)}`, `function handleClick() {}` declared in the body
- JSX elements passed as props: `icon={<StarIcon />}`

Passed to a non-memoized child, these cost nothing extra: the child re-renders anyway. Passed to a `memo` child, any one of them makes the shallow comparison fail and the memoization useless. Passed as an effect dependency, they make the effect run after every render.

### Keeping references stable

There are four ways to give a value a stable identity, in rough order of preference:

1. **Move it out of the component.** A constant that does not depend on props or state belongs at module level: `const columns = ['name', 'price'];`. It is created once.
2. **Use a primitive instead.** Pass `color="red"` rather than `style={{ color: 'red' }}`, or `userId={user.id}` rather than the whole `user` object when that is all the child needs.
3. **`useMemo` for objects and arrays derived from props or state.** `const visible = useMemo(() => list.filter(isVisible), [list]);` returns the same array until `list` changes.
4. **`useCallback` for functions.** `const onSelect = useCallback(id => setSelected(id), []);` returns the same function on every render. State setters from `useState` and `dispatch` from `useReducer` are already stable and never need wrapping.

```jsx title="StableProps.jsx"
import { useState, useCallback, memo } from 'react';

const Row = memo(function Row({ name, style, onPick }) {
  console.log(`render Row(${name})`);
  return <li style={style} onClick={onPick}>{name}</li>;
});

const highlight = { color: 'teal' }; // module level: one object, forever

function App() {
  const [count, setCount] = useState(0);
  const stablePick = useCallback(() => console.log('picked'), []);
  return (
    <>
      <button onClick={() => setCount(c => c + 1)}>Re-render App ({count})</button>
      <ul>
        <Row name="inline-style" style={{ color: 'teal' }} onPick={stablePick} />
        <Row name="inline-fn" style={highlight} onPick={() => console.log('picked')} />
        <Row name="stable" style={highlight} onPick={stablePick} />
      </ul>
    </>
  );
}
```

After a click on the button, the console shows `render Row(inline-style)` and `render Row(inline-fn)`, but not `render Row(stable)` (verified with React 19.2). All three rows are memoized; only the one whose props are all stable benefits.

```quiz
Q: Which prop keeps the same identity across renders of the component that passes it?
- [ ] `onClick={() => setOpen(true)}`
- [ ] `filters={{ status: 'active' }}`
- [x] `onChange={setText}`, where `setText` comes from `useState`
- [ ] `items={data.map(toRow)}`
> React guarantees that state setter functions are stable for the life of the component. The other three are created during render: an arrow function, an object literal and a new array from `map`, so each is a new reference every time.
```

## Putting the three tools together

`React.memo`, `useMemo` and `useCallback` are designed to be used together. `memo` on the child creates the opportunity to skip renders; `useMemo` and `useCallback` in the parent make the props stable so the opportunity is taken. The example below is a realistic table: an expensive sort, rows that are expensive enough to matter, and a parent with an unrelated piece of state.

```jsx title="MemoTable.jsx"
import { useState, useMemo, useCallback, memo } from 'react';

const products = Array.from({ length: 300 }, (_, i) => ({
  id: i,
  name: `Product ${(i * 7919) % 300}`,
  price: (i * 37) % 100,
}));

const ProductRow = memo(function ProductRow({ product, selected, onSelect }) {
  return (
    <tr style={{ background: selected ? '#def' : undefined }} onClick={() => onSelect(product.id)}>
      <td>{product.name}</td>
      <td>{product.price}</td>
    </tr>
  );
});

function App() {
  const [sortKey, setSortKey] = useState('name');
  const [selectedId, setSelectedId] = useState(null);
  const [note, setNote] = useState('');

  const sorted = useMemo(
    () => [...products].sort((a, b) => (a[sortKey] < b[sortKey] ? -1 : 1)),
    [sortKey],
  );
  const handleSelect = useCallback(id => setSelectedId(id), []);

  return (
    <>
      <input value={note} onChange={e => setNote(e.target.value)} placeholder="Note" />
      <button onClick={() => setSortKey(k => (k === 'name' ? 'price' : 'name'))}>
        Sort by {sortKey === 'name' ? 'price' : 'name'}
      </button>
      <table>
        <tbody>
          {sorted.map(p => (
            <ProductRow
              key={p.id}
              product={p}
              selected={p.id === selectedId}
              onSelect={handleSelect}
            />
          ))}
        </tbody>
      </table>
    </>
  );
}
```

Trace each interaction:

- **Typing a note.** `App` re-renders. `useMemo` returns the same `sorted` array because `sortKey` did not change. Each row gets the same `product` object, the same `selected` boolean and the same `handleSelect`, so all 300 rows skip rendering.
- **Selecting a row.** `App` re-renders. Only the previously selected row and the newly selected row receive a different `selected` value, so two rows render and 298 skip.
- **Changing the sort.** The sort runs again and the rows reorder. Because keys are stable ids, React moves rows instead of recreating them, and each row's props are unchanged, so rows do not re-render; React only reorders DOM nodes.

Remove any single piece and the benefit disappears: without `memo`, all rows render on every keystroke; without `useCallback`, `handleSelect` is new each render and all rows render; without `useMemo`, the sort runs on each keystroke and creates new arrays. Here, though, the `product` objects themselves are the same references even after re-sorting, so rows would still skip — `useMemo` mainly saves the sort.

## When Memoization Helps {#b4-when-memoization-helps}

**Memoization helps** when the work it skips is significantly more expensive than the comparison it adds, and when the inputs are actually stable often enough for the cache to be used. Both conditions must hold. A cache that is always missed only adds cost; a cache in front of cheap work saves nothing measurable.

Four situations reliably meet both conditions.

**1. An expensive component re-renders because of unrelated parent state.** A chart, a rich-text preview, a map or a syntax-highlighted code block that takes several milliseconds to render, sitting under a parent whose state changes often — a form, a timer, a hover state. If moving the state down is not possible, `memo` on the expensive child with stable props removes the cost on every unrelated update.

**2. A long list whose parent updates often.** Each row is cheap, but hundreds of them add up, as the Profiler lesson showed. `memo` on the row component, with a stable callback and per-row data that keeps its identity, turns an O(n) re-render into O(changed rows). This is the textbook case for `useCallback`: the function exists to be passed to many memoized rows.

**3. An expensive calculation in render.** Sorting or filtering thousands of items, building a search index, computing layout for a chart, or parsing a large document. `useMemo` caches the result between renders that do not change its inputs. The React documentation suggests a rough threshold: if a calculation logs 1 ms or more (measured with `console.time`, ideally with CPU throttling), it is worth memoizing.

```js title="measureCalculation.js"
const data = Array.from({ length: 200_000 }, (_, i) => (i * 7919) % 200_000);

console.time('sort');
const sorted = [...data].sort((a, b) => a - b);
console.timeEnd('sort');
console.log(sorted[0], sorted[sorted.length - 1]);
```

The printed time depends on the machine — on a typical laptop sorting 200,000 numbers takes tens of milliseconds — while the last line always prints `0 199999`. Repeating that on every keystroke would visibly lag typing; behind `useMemo` it runs only when `data` changes.

**4. A value used as a dependency elsewhere.** An object or function used in a `useEffect` dependency array, or passed into a context provider's `value`, should be memoized so it changes only when its contents do. Otherwise an effect re-subscribes on every render, or every context consumer re-renders whenever the provider's component renders ([[b4-memo-context-values]]). Here memoization is about correctness of *when things run* as much as speed.

### How to confirm it helped

Use the [[b4-profiler|Profiler]]: record the interaction before and after, and check that the memoized component turns grey ("did not render") in the commits where it should, and that the commit duration fell. In the `<Profiler>` callback, effective memoization shows as `actualDuration` well below `baseDuration`.

## When Memoization Hurts {#b4-when-not-memoize}

**Memoization hurts** when it adds cost, complexity or bugs without removing measurable work. It is not free: `memo` runs a props comparison on every parent render, `useMemo` and `useCallback` compare their dependency arrays and keep the previous values in memory, and every dependency array is code someone must keep correct. Applied by default to everything, it makes code harder to read and change while rarely making an app noticeably faster. The default in React is no memoization; add it where a measurement shows it pays.

These are the common ways it goes wrong.

**The props are never stable.** `memo` on a child that receives an inline object, array, JSX element or arrow function compares props, finds a difference every time, and renders anyway. You pay for the comparison and gain nothing. Before adding `memo`, check what the parent passes; if you cannot make the props stable, `memo` will not help.

**`useCallback` with no memoized consumer.** Wrapping a handler in `useCallback` and passing it to a plain `<button>` or a non-memoized component changes nothing: the receiving component re-renders anyway, and the DOM does not care about function identity. The callback still runs its dependency comparison on each render. `useCallback` pays off only when the function goes to a `memo` component or into a dependency array.

**Cheap work.** `useMemo(() => `${first} ${last}`, [first, last])` caches a string concatenation that costs less than the dependency check. Likewise, `memo` on a component that returns one `<span>` saves well under a millisecond. Memoize what the Profiler shows is expensive.

**Wrong or missing dependencies.** A dependency array that omits a value used inside makes the cached result or function use stale values — a correctness bug, not a performance one. Adding everything correctly (the `react-hooks/exhaustive-deps` lint rule helps) often reveals that a dependency changes on every render, so the memoization never hits anyway.

**Hiding an architectural problem.** If a context holds everything and every component consumes it, or a top-level component owns state used by one leaf, memoizing hundreds of components treats the symptom. Moving state down, passing children, splitting contexts and [[b4-virtualization|virtualizing]] long lists remove the work outright. A thousand memoized rows still have a thousand comparisons and a thousand DOM nodes; a virtualized list renders thirty.

**Memory and stale caches.** `useMemo` keeps the last result alive. Caching a large derived structure in many component instances raises memory use, and `useMemo` keeps only the *latest* result per component — it is not a general cache, so alternating inputs recompute every time.

| Situation | Better action |
|---|---|
| Child render is cheap (well under 1 ms) | Do not memoize |
| Parent state is used by only one child | Move the state into that child |
| Child receives inline objects or functions | Stabilise the props first, or do not memoize |
| `useCallback` passed to a non-memo component | Remove the `useCallback` |
| Context with unrelated data re-renders everything | Split the context; do not memo every consumer |
| 10,000-row list is slow | Virtualize; memoizing rows is secondary |
| Sorting 50,000 items on each keystroke | `useMemo`, verified with the Profiler |
| Necessary but slow render while typing | [[b4-use-deferred-value]] or [[b4-transitions]] |

> [!MISTAKE] Memoizing to fix an effect that runs too often
> If an effect re-runs because an object dependency is new each render, wrapping that object in `useMemo` works but can hide the simpler fix: depend on the primitive fields you use (`[user.id]` instead of `[user]`), or create the object inside the effect.

```quiz
Q: A team wraps every event handler in `useCallback`, but no child components use `memo`. What is the effect on rendering performance?
- [ ] Large improvement, because functions are no longer recreated
- [x] No improvement and a small extra cost, because the children re-render anyway and each `useCallback` compares dependencies
- [ ] Renders are skipped for children receiving the handlers
- [ ] The handlers stop working after the first render
> A stable function only matters to something that compares it — a `memo` component or a dependency array. Without one, the children re-render because their parent did. The inline function is still created on each render either way, because it is the argument passed to `useCallback`.
```

## How it works internally

`React.memo` creates a special element type. When React reaches a memo fiber during the render phase, it checks whether the fiber has pending state or context updates; if not, it runs the comparison function (shallow comparison by default) on old and new props. If they are equal, React clones the previous child fibers instead of calling the component — a **bailout** — and skips the whole subtree unless something deeper has pending work.

`useMemo` and `useCallback` store an entry in the component's hook list: the cached value and its dependency array. On each render React compares each dependency with `Object.is` against the stored array. If all match, it returns the stored value; otherwise it calls the factory (for `useMemo`) or stores the new function (for `useCallback`) and saves the new dependencies. `useCallback(fn, deps)` is equivalent to `useMemo(() => fn, deps)`. In development under [[b4-strict-mode]], React calls `useMemo` factories twice to help reveal impure calculations, and the cache can be discarded in some cases (for example, when a component suspends during its first mount), which is why the documentation says to treat `useMemo` as a performance optimization only.

## In real systems

In production code bases memoization clusters in a few places: list and grid rows, heavy visualisation components, context provider values, and the hooks of shared libraries (a library cannot know how its consumers use its outputs, so it keeps returned objects and callbacks stable). Teams adopting [[b4-react-compiler-performance|React Compiler]] remove most hand-written `useMemo` and `useCallback` calls, but keep the same architecture: colocated state, split contexts and virtualized lists, because the compiler skips re-renders and cannot make a necessary render of 10,000 rows cheap.

## Trade-offs and alternatives

| Technique | Removes | Cost |
|---|---|---|
| Move state down / pass `children` | Whole subtrees from the re-render | Restructuring; none at runtime |
| `React.memo` + stable props | Renders of unchanged children | Comparison per render; easy to break |
| `useMemo` | Repeated expensive calculations | Dependency maintenance; memory |
| Virtualization | Off-screen items entirely | Library or code; scroll edge cases |
| Transitions / deferred values | Nothing — reorders work to stay responsive | Briefly stale UI |
| React Compiler | Most manual memoization | Build step; must follow the Rules of React |

## Common mistakes

- **Inline object or function props to a `memo` child.** The comparison always fails. Hoist, memoize or pass primitives.
- **Mutating data held in props or state.** Shallow comparison misses the change and the memoized child shows stale data.
- **Custom comparators that ignore callbacks.** The child calls outdated closures.
- **Relying on `memo` or `useMemo` for correctness.** React may discard caches; code must work without them.
- **Memoizing before measuring.** Use the Profiler first and after.

## Interview perspective

Expect "What does `React.memo` do and when would you use it?", "What is the difference between `useMemo` and `useCallback`?", and "Why is my memoized component still re-rendering?". A strong answer explains shallow comparison and referential equality, names inline objects and functions as the usual culprit, notes that context bypasses `memo`, and treats memoization as a measured optimisation after structural fixes. Mentioning React Compiler as the direction React is taking, while explaining why manual understanding still matters, shows current knowledge.

## Practice

1. In `StableProps.jsx`, make the `inline-style` and `inline-fn` rows skip re-renders without removing `memo`.
2. In `MemoTable.jsx`, remove `useCallback` and record a keystroke in the Profiler. Then put it back and remove `memo` from `ProductRow`. Compare both recordings with the original.
3. Write `arePropsEqual` for a component that takes `user` (object) and `onSave` (function) and only needs to re-render when `user.id` or `user.name` changes. Explain the risk your comparator creates for `onSave`.
4. Find three `useCallback` or `useMemo` calls in a project you know and decide, with reasons, whether each should stay.

## Quick revision {#quick-revision}

- `React.memo(Component, arePropsEqual?)`: skips re-render when props are shallow-equal; does not block own state, context or store updates; a hint, not a guarantee.
- Shallow comparison: same key count, each value `Object.is`-equal, no recursion. New nested object = not equal; mutated object = still equal.
- Referential equality: objects, arrays, functions compared by reference; literals and arrow functions in render are new every render. State setters and `dispatch` are stable.
- Stabilise: module constants → primitives → `useMemo` for objects/arrays → `useCallback` for functions.
- `useCallback(fn, deps)` ≡ `useMemo(() => fn, deps)`; useful only for `memo` children or dependency arrays.
- Helps: expensive child + unrelated parent updates; long lists with stable row props; calculations ≥ ~1 ms; context values and effect dependencies.
- Hurts: unstable props, cheap work, `useCallback` with no memo consumer, wrong deps, hiding bad state placement.
- Verify with the Profiler: memoized components grey in commits; `actualDuration` ≪ `baseDuration`.

## Key takeaways {#key-takeaways}

- Memoization trades a cheap equality check for skipped work, so it pays only when the work is expensive and the inputs are stable.
- React decides "unchanged" by reference, one level deep; immutable updates make that check correct.
- `memo` on a child works only together with stable props from the parent.
- Context, own state and store updates still re-render a memoized component.
- Prefer structural fixes and virtualization; memoize what the Profiler shows is expensive.
- React Compiler automates memoization, but the same rules explain what it does.
