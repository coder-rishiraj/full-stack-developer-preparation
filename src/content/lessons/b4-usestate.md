---
summary: "`useState` is the hook that gives a function component its own memory: a value React keeps between renders and a setter that replaces it and schedules a new render. This lesson is the reference for the hook itself — its signature, how the setter compares values, lazy initialisers, updater functions, typing and the common shapes of state."
difficulty: intermediate
minutes: 45
objectives:
  - Explain what `useState` returns, which parts are stable between renders, and when React skips a render
  - Choose between a plain initial value and a lazy initialiser, and explain the cost of getting it wrong
  - Decide when a setter call must use an updater function and write one that is pure
  - Model object and array state with immutable updates and choose between one or several state variables
  - Type `useState` correctly in TypeScript, including nullable and union state
---

## Introduction

Every interactive screen needs to remember something: whether a dropdown is open, what has been typed into a field, which tab is selected. In a function component that memory comes from **`useState`**, the most-used hook in React.

```jsx title="Counter.jsx"
function Counter() {
  const [count, setCount] = useState(0);
  return <button onClick={() => setCount(count + 1)}>Clicked {count} times</button>;
}
```

That single line hides several decisions worth understanding properly. Where is `count` stored if the function's locals vanish after each call? Why does `useState(0)` not reset the counter to `0` every render? What exactly happens when `setCount` is called, and why does `count` still hold the old number afterwards? When must you write `setCount(c => c + 1)` instead?

The broader idea of state — what belongs in it, how it differs from props, snapshots and batching — is taught in [[b4-state]]. This lesson focuses on the hook as an API: what it accepts, what it returns, how its setter behaves, and the two techniques that every React developer needs, **lazy initialisation** and **functional updates**.

## Before you start

- **The hooks model** — hooks are matched to stored data by call order, so `useState` must be called at the top level. See [[b4-hooks-model]].
- **State as a snapshot** — a render sees fixed values, and setting state requests a new render rather than changing the current one. See [[b4-state-snapshots]].
- **Immutability** — why you replace objects and arrays rather than mutate them. See [[b4-state-immutability]].

## The signature

```ts
const [state, setState] = useState(initialState);
```

`useState` takes one argument and returns an array of exactly two items, which you destructure and name however you like. The convention `[thing, setThing]` is universal and worth following.

| Part | What it is | Stable between renders? |
|---|---|---|
| `initialState` | The value to use on the **first** render only. Any type, or a function (see lazy initialisation) | Ignored after the first render |
| `state` | The value for *this* render | A new snapshot each render |
| `setState` | A function that queues a new value and schedules a render | **Yes** — the same function every render |

Three facts in that table explain most of `useState`'s behaviour.

**The initial value is read once.** On the first render React creates a slot on the component's fiber and stores `initialState` in it. On every later render React reads the slot and ignores the argument. Writing `useState(props.value)` does *not* make state follow the prop; if the prop changes later, the state does not ([[b4-initial-state]]).

**`setState` has a stable identity.** React creates the setter once and returns the same function every render. You can pass it to children or use it inside effects without listing it as a dependency, and the `exhaustive-deps` lint rule knows this.

**`setState` does not change `state`.** It queues an update and asks React to render again. The variable in the current render keeps its value, because it is a `const` captured in this render's closures:

```jsx title="SetterDoesNotMutate.jsx"
function App() {
  const [count, setCount] = useState(0);

  function handleClick() {
    setCount(count + 1);
    console.log('right after setCount:', count);
  }

  console.log('rendering with', count);
  return <button onClick={handleClick}>{count}</button>;
}
```

```output
rendering with 0
right after setCount: 0
rendering with 1
```

The log after `setCount` still prints `0`. The new value appears only in the *next* call of `App`, where a new `count` constant is created from the updated slot.

### What happens when you call the setter

1. React adds an update to the hook's **update queue**. The update is either a value or an updater function.
2. React schedules a render of the component. Calls made in the same event are **batched** into one render (in React 18 and later this includes timeouts, promises and native event handlers; see [[b4-state-update-batching]]).
3. During the next render, `useState` processes the queue in order to compute the new value and returns it.
4. If the result is the same as the current value according to **`Object.is`**, React can skip rendering the children and skip committing. (It may still call your component function once before bailing out, so do not rely on the component *not* being called.)

The `Object.is` comparison is why mutating an object and passing it back does nothing:

```jsx title="MutationIgnored.jsx"
function App() {
  const [user, setUser] = useState({ name: 'Ada', visits: 0 });

  function mutate() {
    user.visits += 1;
    setUser(user);            // same object: Object.is(user, user) is true, no render
  }

  function replace() {
    setUser({ ...user, visits: user.visits + 1 });   // new object: renders
  }

  return (
    <>
      <p>{user.name} visited {user.visits} times</p>
      <button onClick={mutate}>Mutate</button>
      <button onClick={replace}>Replace</button>
    </>
  );
}
```

Clicking "Mutate" three times leaves the screen at "visited 0 times", even though the object now holds `3`. Clicking "Replace" once shows "visited 4 times" — the mutations were in the object all along, the screen was not told. This mix of hidden and visible changes is exactly why mutation causes confusing bugs.

## Lazy State Initialization {#b4-lazy-state-initialization}

**Lazy state initialisation** means passing a *function* to `useState` instead of a value. React calls that function once, on the first render, and uses its return value as the initial state. On every later render the function is not called at all.

### The problem it solves

JavaScript evaluates function arguments before the call. In `useState(expensive())`, `expensive()` runs every time the component renders, even though `useState` ignores the result after the first render:

```jsx title="EagerInit.jsx"
function createInitialTodos() {
  console.log('createInitialTodos called');
  return Array.from({ length: 1000 }, (_, i) => ({ id: i, text: `Todo ${i + 1}` }));
}

function App() {
  const [todos] = useState(createInitialTodos());   // runs on every render
  const [text, setText] = useState('');
  return (
    <>
      <input value={text} onChange={(e) => setText(e.target.value)} />
      <p>{todos.length} todos</p>
    </>
  );
}
```

```output
createInitialTodos called
```

Type two characters into the input and the log appears two more times: one call per render, each building a thousand objects only to throw them away. For cheap values like `0` or `''` this does not matter. For something that parses a large JSON string, reads `localStorage`, or builds a big data structure, it adds that cost to every keystroke.

### The fix: pass the function, do not call it

```jsx title="LazyInit.jsx"
function createInitialTodos() {
  console.log('createInitialTodos called');
  return Array.from({ length: 1000 }, (_, i) => ({ id: i, text: `Todo ${i + 1}` }));
}

function App() {
  const [todos] = useState(createInitialTodos);     // a function: called once
  const [text, setText] = useState('');
  return (
    <>
      <input value={text} onChange={(e) => setText(e.target.value)} />
      <p>{todos.length} todos</p>
    </>
  );
}
```

```output
createInitialTodos called
```

Now typing prints nothing more. The difference is one pair of parentheses: `createInitialTodos` is the function itself, `createInitialTodos()` is its result. When the initialiser needs arguments, wrap it in an arrow function: `useState(() => parseDraft(props.savedJson))`.

### Rules for the initialiser

- **It takes no arguments.** React calls it as `init()`.
- **It must be pure.** In Strict Mode development builds React calls it twice and keeps one result, to surface impurity ([[b4-strict-mode-double-run]]). Reading `localStorage` is fine (reading is repeatable); writing to it, or starting a request, is not.
- **It runs during render**, so it cannot touch the DOM produced by this render. To measure layout, use a ref and an effect.

A common real use is restoring saved UI state:

```jsx title="PersistedTheme.jsx"
function readSavedTheme() {
  try {
    return localStorage.getItem('theme') ?? 'light';
  } catch {
    return 'light';   // storage can be unavailable, e.g. blocked by privacy settings
  }
}

function App() {
  const [theme, setTheme] = useState(readSavedTheme);
  return (
    <button onClick={() => setTheme(theme === 'light' ? 'dark' : 'light')}>
      Theme: {theme}
    </button>
  );
}
```

Saving the theme when it changes belongs in an event handler or an effect, not in the initialiser.

> [!WARNING] Storing a function in state
> Because a function argument means "lazy initialiser", `useState(handleSave)` stores the *result* of calling `handleSave`, not the function. To store a function as the value, wrap it: `useState(() => handleSave)`. The setter has the same quirk: `setFn(newFn)` is treated as an updater, so write `setFn(() => newFn)`.

### When to reach for it

Use a lazy initialiser when computing the initial value is noticeably expensive or reads from an external source such as storage or the URL. For literals and cheap expressions it adds noise without benefit. It is not a cache: it does not re-run when props change. If the value must follow a prop, compute it during render, or reset the component with a `key` ([[b4-keys-state-reset]]).

## Functional State Updates {#b4-usestate-functional-updates}

A **functional state update** (also called an **updater function**) means passing a function to the setter: `setCount(c => c + 1)`. Instead of saying "set the state to this value", it says "compute the next state from whatever the state is by the time this update is processed".

### Why a value is not always enough

`setCount(count + 1)` uses `count` from the current render's snapshot. If several updates are queued in one event, each reads the same snapshot:

```jsx title="ValueVsUpdater.jsx"
function App() {
  const [count, setCount] = useState(0);

  function addThreeWithValues() {
    setCount(count + 1);
    setCount(count + 1);
    setCount(count + 1);
  }

  function addThreeWithUpdaters() {
    setCount((c) => c + 1);
    setCount((c) => c + 1);
    setCount((c) => c + 1);
  }

  return (
    <>
      <p>{count}</p>
      <button onClick={addThreeWithValues}>+3 with values</button>
      <button onClick={addThreeWithUpdaters}>+3 with updaters</button>
    </>
  );
}
```

From `0`, the first button shows `1`: all three calls say "set to `0 + 1`". From there the second button shows `4`: React runs the updaters in order, passing each the result of the previous one.

| Queued update | Input | Result |
|---|---|---|
| `c => c + 1` | 1 | 2 |
| `c => c + 1` | 2 | 3 |
| `c => c + 1` | 3 | 4 |

You can mix the two forms. A plain value in the queue replaces whatever came before it, and later updaters start from it: `setCount(10); setCount(c => c * 2)` produces `20`. The detailed queue rules are in [[b4-functional-state-updates]].

### Where it matters in practice

Three calls in a row are rare in real code. The cases that do occur are all forms of **code that runs later than the render it was created in**:

- **Timers and intervals.** An interval created on mount holds the mount-time `count` forever. `setCount(count + 1)` inside it keeps setting `1`; `setCount(c => c + 1)` counts correctly. This is the classic stale closure ([[b4-stale-closures]]).
- **After `await`.** In `async function save() { await api.save(); setItems([...items, x]); }`, `items` is from before the request. If the user added something meanwhile, it is lost. `setItems(prev => [...prev, x])` keeps it.
- **Callbacks passed down and memoised.** A child holding an old `onAdd` callback still adds correctly if the parent used an updater.
- **Effects that should not depend on state.** An effect that only *increments* a value can use an updater and leave the value out of its dependency array.

```jsx title="IntervalWithUpdater.jsx"
function App() {
  const [seconds, setSeconds] = useState(0);

  useEffect(() => {
    const id = setInterval(() => {
      setSeconds((s) => s + 1);   // reads the latest value, so no dependency on `seconds`
    }, 1000);
    return () => clearInterval(id);
  }, []);

  return <p>{seconds} s</p>;
}
```

With `setSeconds(seconds + 1)` this would stick at `1`, because the interval's callback was created during the first render, when `seconds` was `0`.

### Rules for updaters

- **Return the next state; do not mutate `prev`.** `prev => { prev.push(x); return prev; }` returns the same array, so `Object.is` sees no change. Write `prev => [...prev, x]`.
- **Keep them pure.** React may call an updater more than once: in Strict Mode development it calls each one twice, and under concurrent rendering a render can be discarded and redone. No logging to analytics, no requests, no other `setState` calls inside.
- **Name the parameter clearly.** `c`, `prev`, or the state's first letter are all common. What matters is that it is not the outer variable, so you do not read the stale one by accident.

### Do I always need it?

No. When the next value does not depend on the previous one — `setName(e.target.value)`, `setOpen(false)` — a value is clearer. When it does depend and the update happens in a plain click handler with a single call, the value form also works, because the snapshot is current. Many teams use the updater form whenever the new value is computed from the old one, so that later refactors (adding a second call, moving it into a timeout) do not introduce a bug. Both are defensible; being able to explain the difference is what matters.

## Shapes of state

### Several variables or one object?

Use separate `useState` calls for values that change independently: `const [query, setQuery]` and `const [page, setPage]`. Group values into one object when they always change together, such as `{ x, y }` for a pointer position. If you find yourself writing many related setters that must stay consistent, that is a signal for [[b4-usereducer]].

Unlike a class component's `this.setState`, the hook's setter **does not merge**. `setForm({ email })` replaces the whole object and drops the other fields. Spread the previous value:

```jsx title="FormObject.jsx"
function App() {
  const [form, setForm] = useState({ name: '', email: '' });

  function update(field, value) {
    setForm((prev) => ({ ...prev, [field]: value }));
  }

  return (
    <>
      <input placeholder="Name" value={form.name} onChange={(e) => update('name', e.target.value)} />
      <input placeholder="Email" value={form.email} onChange={(e) => update('email', e.target.value)} />
      <p>{JSON.stringify(form)}</p>
    </>
  );
}
```

### Arrays

Use non-mutating operations: `[...prev, item]` to add, `prev.filter(x => x.id !== id)` to remove, `prev.map(x => x.id === id ? { ...x, done: true } : x)` to change one item. ES2023 added `toSorted`, `toReversed` and `with`, which return new arrays and are safe in state updates; `sort` and `reverse` mutate and are not. Details: [[b4-update-state-arrays]] and [[b4-update-state-objects]].

### Do not store what you can compute

If a value can be derived from props or other state — a filtered list, a total, a full name — compute it during render instead of storing it. Stored copies have to be kept in sync by hand and eventually drift ([[b4-derived-state]]).

## Typing useState in TypeScript

TypeScript infers the type from the initial value, which is enough for most cases:

```tsx title="Typed.tsx"
type User = { id: number; name: string };
type Status = 'idle' | 'loading' | 'error';

function App() {
  const [count, setCount] = useState(0);                     // number
  const [user, setUser] = useState<User | null>(null);       // null alone would infer `null`
  const [status, setStatus] = useState<Status>('idle');      // '' would widen to string
  const [tags, setTags] = useState<string[]>([]);            // [] would infer never[]

  return (
    <button onClick={() => { setCount((c) => c + 1); setUser({ id: 1, name: 'Ada' });
      setStatus('loading'); setTags((t) => [...t, 'new']); }}>
      {count} {user?.name ?? 'nobody'} {status} {tags.length}
    </button>
  );
}
```

Give an explicit type argument when the initial value is narrower than the values you will store later: `null` or `undefined` for "not loaded yet", an empty array, or one member of a union. The setter's type is `Dispatch<SetStateAction<T>>`, where `SetStateAction<T>` is `T | ((prev: T) => T)` — the type system itself records that a setter accepts a value or an updater.

## How it works internally

`useState` is implemented as a special case of `useReducer` with a built-in reducer: `(state, action) => typeof action === 'function' ? action(state) : action`. That one line is the whole difference between a value and an updater. The hook object on the fiber holds the current state and a circular queue of pending updates; the setter is created once with the fiber and queue bound to it, which is why its identity is stable.

When the queue is empty and you call the setter, React can sometimes compute the new state immediately (an "eager" computation) and, if `Object.is` says it is unchanged, skip scheduling a render entirely. When the queue is not empty, or the eager check is not possible, React schedules a render and decides during it. That is why the documentation promises only that React *may* skip work for an unchanged value.

State belongs to the component's position in the tree. Removing the component, or changing its `key` or its type at that position, discards the hook list and its state ([[b4-state-identity]]). Strict Mode's development remount simulation does not reset state: React reuses the state from the first mount, which is what lets it test effect cleanup without losing data.

## In real systems

- **UI state** — open/closed, selected tab, hovered row, input text — is almost always `useState`, colocated in the component that uses it ([[b4-state-colocation]]).
- **Server data** is usually not kept in `useState` in production apps. Libraries such as TanStack Query cache it, deduplicate requests and handle refetching ([[b4-tanstack-query]]); `useState` holding fetched data is common only in small apps.
- **Forms** with a few fields use `useState`; large forms move to a reducer or a form library ([[b4-form-libraries]]).
- **State shared by many components** is lifted up, put in context, or moved to a store such as Zustand or Redux.

## Common mistakes

- **`useState(expensive())`** — runs on every render. Pass the function: `useState(expensive)`.
- **Reading state right after setting it** — you get the old snapshot. Compute the next value in a local variable if you need it now.
- **`setX(x + 1)` inside an interval, timeout or after `await`** — uses a stale value. Use `setX(prev => prev + 1)`.
- **Mutating then setting the same object or array** — `Object.is` sees no change. Create a new one.
- **Expecting the setter to merge objects** — it replaces. Spread `prev`.
- **Expecting state to follow a prop it was initialised from** — initial state is read once. Use the prop directly, or reset with `key`.
- **Side effects in an initialiser or updater** — they may run twice. Keep them pure.
- **`useState<T>()` with no initial value** — the type becomes `T | undefined`; handle `undefined` or give a real initial value.

## Interview perspective

**"Is `setState` asynchronous?"** Be precise: the setter returns immediately and the *current render's* variable never changes; the new value is used in a later render that React schedules, and multiple calls are batched. It does not return a promise and you cannot `await` it.

**"When would you use lazy initial state?"** When the initial value is expensive to compute or reads an external source. Explain the bug it prevents: the argument is evaluated on every render even though only the first is used.

**"Why does `setCount(count + 1)` three times add only one?"** All three read the same snapshot. Updaters run in sequence against the queue.

**Follow-ups:** "Why is the setter safe to omit from dependency arrays?" (stable identity). "`useState` or `useReducer`?" (reducer when the next state depends on several values or many related transitions; see [[b4-usereducer]]). "What does `Object.is` mean for objects?" (reference equality, so new object means update).

## Practice

1. Build a `useLocalStorageState(key, defaultValue)` custom hook: lazy-read from storage on the first render, write on change in an effect.
2. Write a stopwatch with start/stop/reset that never shows a stale value. Explain where you used updaters and why.
3. Given `const [items, setItems] = useState([])`, write updaters to add, remove by `id`, toggle `done` by `id`, and sort by `text` without mutating.

```quiz
Q: A component has `const [rows] = useState(buildRows(10000));`. The user types into an unrelated input. What happens?
- [ ] `buildRows` runs once, because `useState` ignores its argument after the first render
- [x] `buildRows` runs on every render and its result is discarded after the first
- [ ] React throws because the argument must be a function
- [ ] `rows` is rebuilt and replaced on every render
> Arguments are evaluated before `useState` is called, so the work happens every render; `useState` then ignores the value. `rows` stays the original array. Passing `() => buildRows(10000)` makes React call it only once.
```

```quiz
Q: Inside `setInterval(() => setTicks(ticks + 1), 1000)` created in an effect with `[]` dependencies, the display stops at 1. Which change fixes it without re-creating the interval?
- [ ] Add `ticks` to the dependency array
- [x] Use `setTicks(t => t + 1)`
- [ ] Use `ticks++` before calling `setTicks`
- [ ] Call `setTicks` twice
> The interval callback closes over `ticks` from the first render (0), so it always sets 1. The updater receives the latest queued value. Adding `ticks` to the dependencies also works but tears down and re-creates the interval every second, which is the extra cost the question rules out.
```

```quiz
Q: `const [user, setUser] = useState({ name: 'Ada', age: 36 })`. What does `setUser({ age: 37 })` produce?
- [ ] `{ name: 'Ada', age: 37 }`
- [x] `{ age: 37 }`
- [ ] An error, because `name` is missing
- [ ] No change, because objects are compared shallowly
> The hook setter replaces the state; it does not merge like class `setState`. Write `setUser(prev => ({ ...prev, age: 37 }))` to keep other fields.
```

## Quick revision {#quick-revision}

- `const [value, setValue] = useState(initial)`; the initial value is used only on the first render.
- The setter is **stable** across renders; it queues an update and schedules a render, and never changes the current variable.
- Same value by `Object.is` → React may skip the render. Mutating and re-setting the same object is ignored.
- **Lazy initialiser**: `useState(fn)` or `useState(() => compute(arg))`; runs once; must be pure (runs twice in Strict Mode dev). `useState(fn())` runs every render.
- **Updater**: `setValue(prev => next)`; runs in queue order against the latest value. Needed for repeated calls, intervals, after `await`, and to avoid state dependencies in effects.
- Updaters must be pure and must return a new object/array rather than mutate `prev`.
- To store a function: `useState(() => fn)` and `setFn(() => fn)`.
- The setter **replaces**, never merges; spread `prev` for objects.
- TypeScript: give a type argument for `null`, `[]` or unions; setter type is `Dispatch<SetStateAction<T>>`.
- Internally `useState` is `useReducer` with a reducer that applies functions and returns values as-is.

## Key takeaways {#key-takeaways}

- `useState` stores a value on the component's fiber, so it survives renders that a local variable would not.
- Calling the setter requests a future render with a new snapshot; the current render's value never changes.
- Pass a function to `useState` when the initial value is expensive, so the work happens once.
- Pass a function to the setter when the next value depends on the previous one and the code may run after its render.
- Replace objects and arrays instead of mutating them, because React detects changes by reference.
