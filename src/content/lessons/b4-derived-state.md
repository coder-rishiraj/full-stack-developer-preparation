---
summary: Much of what a component shows can be calculated from data it already has — a filtered list, a total, a "can submit" flag. You will learn to compute those values during render instead of storing them, how to spot state that is redundant or contradictory, and how to restructure it so the UI cannot get out of sync.
difficulty: intermediate
minutes: 40
objectives:
  - Explain the difference between source state and derived values, and why derived values should not be stored
  - Compute derived values during render and decide when useMemo is worth adding
  - Identify redundant, duplicated, contradictory and mirrored state in an existing component
  - Refactor state to a minimal shape, such as storing an id instead of a copied object or a status instead of several booleans
  - Explain why syncing state with useEffect causes extra renders and stale frames
---

## Introduction

A shopping cart shows a list of items, a count of items and a total price. How many of those need to be state?

Only one. The list of items changes when the user adds or removes things; that is real information that cannot be recovered any other way. The count is `items.length`. The total is the sum of `price × quantity`. Both are **determined** by the list. If you store them in state as well, you now have three values that must always agree, and every piece of code that changes the cart has to remember to update all three. Sooner or later one path forgets, and the cart says "3 items" next to a list of two.

**Derived state** is any value that can be computed from existing state or props. The guideline this lesson teaches is short: **store the minimum, compute the rest during render**. A value you compute every render cannot be out of date, because it is recalculated from the current source data each time.

The idea has two halves, matching the two sections below. **Computed state** is the positive half: how and where to calculate derived values. **Avoiding redundant state** is the defensive half: how to recognise state that should not exist and how to remove it.

## Before you start

- **State and its snapshot model** — values per render, setters schedule renders. See [[b4-state]].
- **Props** — inputs from the parent. See [[b4-props]].
- **Effects, at a basic level** — `useEffect` runs after the render is committed. See [[b4-useeffect]].

## The intuition

A spreadsheet is the best model. You type numbers into a few cells — those are the **source** values. Other cells contain formulas like `=SUM(B2:B9)`. Nobody types the total by hand; if they did, it would be wrong the moment someone edited a price.

A React component is a spreadsheet that recalculates every time it renders. State and props are the typed cells. Everything else in the render body is a formula. Storing a derived value in state is like typing over a formula cell with a number: it looks right today and silently goes wrong later.

## Computed State {#b4-computed-state}

**Computed state** is a value calculated from state and props inside the component body on every render, rather than kept with `useState`. It is not a React feature; it is an ordinary `const` in your function. Because the component function runs again whenever its state or props change, the computed value is always derived from the current data.

```jsx title="Cart.jsx"
function Cart() {
  const [items, setItems] = useState([
    { id: 1, name: 'Keyboard', price: 50, qty: 1 },
    { id: 2, name: 'Mouse', price: 20, qty: 2 },
  ]);

  // Computed during render: always consistent with items
  const count = items.reduce((n, i) => n + i.qty, 0);
  const total = items.reduce((sum, i) => sum + i.price * i.qty, 0);
  const isEmpty = items.length === 0;

  function removeFirst() {
    setItems((prev) => prev.slice(1));
  }

  return (
    <div>
      <p>{isEmpty ? 'Cart is empty' : `${count} items, total $${total}`}</p>
      <button onClick={removeFirst} disabled={isEmpty}>Remove first</button>
    </div>
  );
}

function App() {
  return <Cart />;
}
```

It first shows "3 items, total $90". Click once and it shows "2 items, total $40"; click again and "Cart is empty" with a disabled button. `removeFirst` only touches `items`. It does not know that `count`, `total` or `isEmpty` exist, and it does not need to — they are recalculated from the new `items` on the next render. Add a "change quantity" button later and the totals are correct automatically.

### Derived values from props and state together

Computed values often combine a prop with local state. A filterable list is the standard case: the full list comes from props, the search text is state, and the visible list is a formula of both:

```jsx title="FilterableList.jsx"
function FilterableList({ items }) {
  const [query, setQuery] = useState('');
  const visible = items.filter((item) =>
    item.toLowerCase().includes(query.toLowerCase()),
  );

  return (
    <>
      <input value={query} onChange={(e) => setQuery(e.target.value)} placeholder="Filter" />
      <ul>{visible.map((item) => <li key={item}>{item}</li>)}</ul>
      <p>{visible.length} of {items.length} shown</p>
    </>
  );
}

function App() {
  return <FilterableList items={['Apple', 'Banana', 'Cherry', 'Blueberry']} />;
}
```

If the parent passes a new `items` list, or the user types, the component renders and `visible` is recomputed from whichever changed. There is no code path that updates one and forgets the other.

### Why not compute it in an effect?

Developers coming from other frameworks often write this instead:

```jsx
// Avoid: derived value stored in state and synced by an effect
const [visible, setVisible] = useState(items);
useEffect(() => {
  setVisible(items.filter((i) => i.includes(query)));
}, [items, query]);
```

It produces the right result eventually, but it is worse in every way. This program puts both versions side by side and logs each render:

```jsx title="EffectVsDerived.jsx"
const ITEMS = ['apple', 'banana', 'cherry'];

function EffectFiltered({ query }) {
  const [visible, setVisible] = useState(ITEMS);
  useEffect(() => {
    setVisible(ITEMS.filter((i) => i.includes(query)));
  }, [query]);
  console.log('effect version renders with', visible.length, 'items for', JSON.stringify(query));
  return null;
}

function DerivedFiltered({ query }) {
  const visible = ITEMS.filter((i) => i.includes(query));
  console.log('derived version renders with', visible.length, 'items for', JSON.stringify(query));
  return null;
}

function App() {
  const [query, setQuery] = useState('');
  return (
    <>
      <button onClick={() => setQuery('an')}>search "an"</button>
      <EffectFiltered query={query} />
      <DerivedFiltered query={query} />
    </>
  );
}
```

```output
effect version renders with 3 items for ""
derived version renders with 3 items for ""
effect version renders with 3 items for ""
```

Already on mount the effect version renders twice, because its effect sets state to a new (equal-looking) array. Click the button and three more lines appear:

```output
effect version renders with 3 items for "an"
derived version renders with 1 items for "an"
effect version renders with 1 items for "an"
```

The effect version renders **twice** again: first with the new query and the *old* list — a render in which the component disagrees with itself — and then once more after the effect sets state. The derived version renders once, correct the first time. Effects run *after* the render is committed, so any state they set means another pass. React's own guidance puts it plainly: if a value can be calculated from props or state, it does not need an effect ([[b4-effect-misuse]]).

### When the calculation is expensive: `useMemo`

Recomputing on every render is almost always fine. Filtering a few hundred items or summing a cart takes microseconds. Only when profiling shows a real cost — sorting tens of thousands of rows, an expensive parse — should you cache it with `useMemo` ([[b4-usememo]]):

```jsx
const visible = useMemo(
  () => items.filter((i) => matches(i, query)),
  [items, query], // recompute only when these change (compared with Object.is)
);
```

`useMemo` is still computed state. It does not store a separate source of truth; it caches the formula's result and throws it away when the inputs change. Two notes keep it honest. First, it is a performance optimisation: the code must work correctly without it. Second, it relies on reference equality of its dependencies, so it is only effective if `items` keeps the same reference between renders ([[b4-state-immutability]]). With the React Compiler enabled ([[b4-react-compiler]]), this memoisation is inserted automatically and manual `useMemo` is rarely needed.

## Avoiding Redundant State {#b4-avoid-redundant-state}

**Redundant state** is state that duplicates information already available elsewhere — in other state, in props, or derivable from them. **Avoiding redundant state** means designing the smallest set of state variables that fully describes the UI, so that every fact is stored exactly once. Each redundant variable is a promise you must keep by hand: every update must change it in lockstep with its source.

Redundancy comes in a few recognisable shapes. Learning to spot each one is most of the skill.

### 1. Values that can be calculated

The cart's `count` and `total` are the example above. A tell-tale sign is a setter that is always called right after another setter:

```jsx
// Redundant: fullName must be updated every time first or last changes
const [first, setFirst] = useState('');
const [last, setLast] = useState('');
const [fullName, setFullName] = useState('');

// Minimal: compute it
const fullNameComputed = `${first} ${last}`.trim();
```

### 2. Duplicated objects: store the id, not a copy

A list with a selected item tempts you to store the selected item itself:

```jsx title="DuplicatedSelection.jsx"
function Menu() {
  const [items, setItems] = useState([
    { id: 1, title: 'Pretzels' },
    { id: 2, title: 'Seaweed' },
  ]);
  const [selectedItem, setSelectedItem] = useState(items[0]); // a copy of a reference

  function rename(id, title) {
    setItems(items.map((it) => (it.id === id ? { ...it, title } : it)));
  }

  return (
    <>
      <button onClick={() => rename(1, 'Salted pretzels')}>Rename first</button>
      <p>List: {items.map((i) => i.title).join(', ')}</p>
      <p>Selected: {selectedItem.title}</p>
    </>
  );
}

function App() {
  return <Menu />;
}
```

After clicking "Rename first", the list says "Salted pretzels, Seaweed" but the selection still says "Pretzels". The rename correctly produced a new object for item 1, and `selectedItem` still points at the old one. The same fact — item 1's title — now lives in two places that disagree.

The fix is to store the **id** of the selection and look the item up during render:

```jsx
const [selectedId, setSelectedId] = useState(1);
const selectedItem = items.find((it) => it.id === selectedId); // computed
```

Now there is one copy of every item. Renames, deletions and reloads all flow through `items`, and `selectedItem` is always the current version. If the selected item is deleted, `find` returns `undefined`, which the render can handle explicitly.

### 3. Contradictory state: several booleans for one status

Booleans that describe mutually exclusive situations can be set into combinations that should never happen:

```jsx
// Contradictory: isSending and isSent can both be true after a bug
const [isSending, setIsSending] = useState(false);
const [isSent, setIsSent] = useState(false);
const [error, setError] = useState(null);
```

Three variables allow eight combinations, and only four are meaningful. Replace them with one variable that can only hold a valid value:

```jsx
// 'typing' | 'sending' | 'sent' | 'error'
const [status, setStatus] = useState('typing');
const isSending = status === 'sending'; // computed for readability
```

This is sometimes summarised as **make impossible states impossible**. In TypeScript, a union type such as `type Status = 'typing' | 'sending' | 'sent' | 'error'` lets the compiler enforce it, and a discriminated union can carry extra data per status, such as the error message only when `status` is `'error'`. Larger versions of this idea lead to reducers and state machines ([[b4-reducer-patterns]]).

### 4. Mirrored props

**Mirroring** means copying a prop into state:

```jsx
function Message({ color }) {
  const [shownColor, setShownColor] = useState(color); // stops following `color`
  return <p style={{ color: shownColor }}>Hello</p>;
}
```

`useState` reads its argument only on the first render ([[b4-initial-state]]), so when the parent passes a new `color`, `shownColor` keeps the old one. Unless that is what you want, use the prop directly: `style={{ color }}`. When it *is* what you want — an editable draft seeded from the prop — make it explicit by naming the prop `initialColor`, and reset the copy with a `key` when the source entity changes ([[b4-keys-state-reset]]).

### 5. The same data in two components

Two sibling components each keeping their own copy of a value that should match is redundancy across the tree. The fix there is not computation but moving the state to one owner — **lifting state up** — covered in [[b4-state-placement]].

### A checklist for designing state

When you add a state variable, check:

| Question | If yes |
|---|---|
| Can it be computed from props or other state? | Compute it during render |
| Is it a copy of an object already in another state variable? | Store its id instead |
| Do two or more variables describe one situation, with invalid combinations? | Merge into one status value |
| Is it a prop copied on mount? | Use the prop; or name it `initialX` and reset with `key` |
| Do two components hold the same value? | Lift it to their common parent |
| Is it deeply nested? | Consider flattening (normalising) it |
| Do two variables always change together? | Consider grouping them in one object |

### Adjusting state when a prop changes

Occasionally a piece of state really must be reset or adjusted when a prop changes, and a `key` reset would throw away too much. React supports a narrow pattern for this: store the previous prop value in state and compare during render.

```jsx
function List({ items }) {
  const [selectedId, setSelectedId] = useState(null);
  const [prevItems, setPrevItems] = useState(items);

  if (items !== prevItems) {
    // Runs during render, guarded so it happens once per change
    setPrevItems(items);
    setSelectedId(null);
  }
  // ...
}
```

React handles a setter called during render by discarding that output and re-rendering immediately, before children render or the DOM updates, so no stale frame is shown. It is still harder to follow than the alternatives. Prefer, in order: computing the value, resetting with a `key`, and only then this pattern. Often the cleanest fix is to derive the problem away — keep `selectedId` and compute `const selected = items.find(...)`, which naturally becomes `undefined` when the item disappears.

## How it works internally

Nothing special happens inside React for computed values. When state or props change, React calls your component function again, and every `const` in it is evaluated from scratch from that render's snapshot. That is why computed values cannot be stale: they have no memory. `useMemo` adds a cache slot on the component's fiber holding the last dependencies and result; on each render React compares the dependency array element by element with `Object.is` and reuses the cached result if all match.

Redundant state, by contrast, has memory. React stores it on the fiber and returns the stored value every render until a setter replaces it. React cannot know that `total` was supposed to follow `items`; only your code can keep that promise.

```mermaid title="Source state vs derived values"
flowchart LR
  P["props: items"] --> R["render function"]
  S["state: query"] --> R
  R --> V["visible = filter(items, query)"]
  R --> C["count = visible.length"]
  V --> UI["JSX"]
  C --> UI
```

## In real systems

- **Selectors** in Redux and Zustand are derived state: functions that compute values from the store, often memoised with `createSelector` ([[b4-redux-selectors]]).
- **Server data** fetched with a query library is the source; filtered, sorted and grouped views are computed in render or in a `select` option, never stored separately.
- **Forms** compute `isValid`, `isDirty` and error messages from field values rather than storing them alongside.
- **URL state** — filters in `?status=open&sort=date` — is a source; the filtered list shown on the page is derived from it.

## Trade-offs and alternatives

Computing on every render costs CPU each time; storing costs correctness risk forever. For ordinary UI sizes the CPU cost is invisible, so computing wins. When it is not invisible, `useMemo` keeps the formula while caching the result. Storing a derived value is justified only when it cannot be computed from current data — for example, a "last saved" snapshot that deliberately stops following the live form.

## Common mistakes

- **Storing a filtered or sorted list in state.** Compute it from the full list and the filter.
- **Syncing state with `useEffect`.** Causes double renders and a stale frame; compute instead.
- **Storing the selected object.** Store the id and look it up.
- **Several booleans for one status.** Replace with one status value.
- **Mirroring a prop into state by accident.** Use the prop, or name it `initialX` and reset with a `key`.
- **Adding `useMemo` everywhere "for performance".** It adds overhead and noise; measure first.

## Interview perspective

**"How do you decide what goes in state?"** Strong answers state the minimal-state principle and the tests: is it constant, is it a prop, can it be computed? Only what remains is state. Then give an example such as a filtered list.

**"What is wrong with using `useEffect` to update a derived value?"** It renders twice — once stale, once corrected — and spreads logic across render and effect. Computing during render is correct on the first pass. Mention `useMemo` for expensive calculations.

**"Why store a selected id instead of the selected item?"** The item would be a second copy that does not follow edits to the list. The id plus a lookup keeps one source of truth.

**Follow-up: "When is it fine to copy a prop into state?"** When the copy is an intentional starting point for independent editing, such as a draft; name it `initialX` and reset with `key`.

```quiz
Q: A component has `const [items, setItems] = useState(data)` and `const [count, setCount] = useState(data.length)`. What is the best change?
- [ ] Update `count` in a `useEffect` that depends on `items`
- [x] Remove `count` from state and compute `items.length` during render
- [ ] Wrap `setItems` and `setCount` in one helper function
- [ ] Store `count` in a ref instead
> `count` is derived from `items`. Computing it removes a value that must be kept in sync. An effect would add an extra render with a wrong count; a helper keeps the duplication and only hides it.
```

```quiz
Q: A component stores `const [selected, setSelected] = useState(items[0])` and later updates `items` immutably to rename that item. What does the UI show for the selected item?
- [ ] The new name, because objects are shared by reference
- [x] The old name, because `selected` still points at the old object
- [ ] Nothing, because the selection is cleared
- [ ] An error, because state objects are frozen
> The immutable update produced a new object for the renamed item; `selected` still holds the previous one. Storing `selectedId` and computing `items.find(...)` during render keeps a single copy of each item.
```

```quiz
Q: Which state design makes the invalid combination "sending and already sent" impossible?
- [ ] `isSending` and `isSent` booleans with careful setter calls
- [ ] An object `{ isSending, isSent }` updated with spread
- [x] One `status` value that is `'typing'`, `'sending'`, `'sent'` or `'error'`
- [ ] A ref that tracks whether a send is in progress
> A single status can only hold one value at a time, so contradictory combinations cannot be represented. Booleans — loose or grouped in an object — still allow both to be true.
```

## Practice

1. Take a component that stores `firstName`, `lastName` and `fullName`, and remove the redundant variable.
2. Build a list with search, sort direction and a "show completed" checkbox. Keep only three state variables plus the source list; compute the rest.
3. Refactor a form that uses `isLoading`, `isSuccess` and `isError` into a single `status` with a TypeScript union type.
4. Write the "store the selected object" bug, observe it after a rename, then fix it with `selectedId`.
5. Add `console.log` to a component that syncs a filtered list with `useEffect`, count its renders, then replace the effect with computation and count again.

## Quick revision {#quick-revision}

- Derived value = computable from state/props. Store the minimum; compute the rest during render.
- Computed values are plain `const`s in the component body; they are recalculated every render and cannot go stale.
- Do not sync derived values with `useEffect`: it causes an extra render and a stale intermediate frame.
- `useMemo(fn, deps)` caches an expensive computation; it is an optimisation, not a source of truth. React Compiler can add it automatically.
- Redundant state shapes: calculable values, duplicated objects (store the id), contradictory booleans (use one status), mirrored props (use the prop or `initialX` + `key`), same data in two components (lift it).
- "Make impossible states impossible": union types and single status values.
- Adjusting state on prop change during render is possible with a previous-value guard; prefer computing or `key` resets.

## Key takeaways {#key-takeaways}

- Every fact should be stored once; everything that follows from it is computed when rendering.
- Computed values are always consistent because they have no memory between renders.
- Effects that set derived state are a common anti-pattern: they render twice and briefly show wrong data.
- Store ids rather than copies of objects, and single status values rather than sets of booleans.
- Reach for `useMemo` only when a calculation is measurably expensive.
