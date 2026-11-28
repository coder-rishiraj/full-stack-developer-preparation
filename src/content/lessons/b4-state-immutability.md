---
summary: React notices a state change by comparing the old and new values by reference, so objects and arrays in state must be replaced, never edited in place. You will learn why mutation silently breaks updates, and the exact copy-and-change patterns for objects, nested objects and every common array operation.
difficulty: intermediate
minutes: 45
objectives:
  - Explain why React needs a new object or array to detect a state change, using Object.is
  - Debug a component whose state was mutated and identify every symptom it causes
  - Update flat and nested objects in state with spread syntax without losing fields
  - Add, remove, replace, insert, reorder and update items in array state using non-mutating methods
  - Choose between spread copies, structuredClone and a helper such as Immer for deep updates
---

## Introduction

Here is a form that looks correct but does nothing when you type:

```jsx title="BrokenForm.jsx"
function BrokenForm() {
  const [person, setPerson] = useState({ first: 'Ada', last: 'Lovelace' });

  function handleFirst(e) {
    person.first = e.target.value; // edit the existing object
    setPerson(person);             // hand React the same object back
  }

  return (
    <>
      <input value={person.first} onChange={handleFirst} />
      <p>{person.first} {person.last}</p>
    </>
  );
}

function App() {
  return <BrokenForm />;
}
```

The input refuses to change. The object really was edited — `person.first` holds the new letter — but React never re-renders, so the screen keeps showing "Ada".

The reason is how React decides whether state changed. It does not look inside your object. It compares the old value and the new value with `Object.is`, which for objects means "is this the very same object in memory?". `setPerson(person)` passes the same object, `Object.is(person, person)` is `true`, and React concludes nothing changed.

**State immutability** is the rule that follows: treat every object and array in state as read-only, and to change it, **create a new one** with the change applied and pass that to the setter. This lesson shows how to do that for every shape of data you will meet, and why the rule pays for itself beyond making updates work.

## Before you start

- **State and setters** — `useState`, re-renders and the snapshot model. See [[b4-state]].
- **References** — two variables can point at one object; `===` compares identity. See [[b1-primitive-vs-reference]].
- **Spread syntax** — `{ ...obj }` and `[...arr]`. See [[b1-spread-rest]], [[b1-copying-objects]] and [[b1-copying-arrays]].

## The intuition

Think of state as a photograph rather than a whiteboard. React keeps the last photo it rendered from. To show something new, you hand React a *new* photo; React compares it with the old one, sees they are different prints, and updates the screen.

Mutation is drawing on the old photo with a pen and handing the same print back. React holds it next to "the old photo" — which is the very same print — and sees no difference. Worse, the history is gone: the previous version you might want for undo, or for comparing in an effect, has been overwritten.

Numbers, strings and booleans are already immutable in JavaScript; you cannot change `5` into `6`, only replace it. That is why `setCount(count + 1)` never had this problem. Objects and arrays are the only values you can edit in place, so they are the ones that need discipline.

## Why mutation breaks things

The broken form fails in the most visible way. Mutation also causes quieter bugs, which is why "it happened to re-render anyway" is not an excuse:

1. **Missed updates.** Passing the same reference to a setter is a no-op, as shown above.
2. **Updates that appear by accident.** If something *else* triggers a render — a different state change — the mutated value suddenly shows up. The bug then looks random.
3. **Broken memoisation.** `memo`, `useMemo` and effect dependency arrays compare by reference ([[b4-referential-equality]]). A mutated object keeps its reference, so memoised children do not re-render and effects do not re-run.
4. **Corrupted snapshots.** Every render's closures hold the state from that render ([[b4-state-snapshots]]). Mutation reaches back and edits old snapshots, so handlers that should see the previous value see the new one.
5. **Shared data edited from afar.** An object in state is often also passed as a prop. Mutating it edits the child's view, the parent's state, and any other holder of the reference at once ([[b4-props-immutability]]).

Immutability fixes all five because each version of the state is a separate value that never changes after it is created. "Did it change?" becomes a single, cheap reference comparison, and old versions stay intact for undo, time-travel debugging and transitions.

> [!NOTE] Mutating fresh objects is fine
> The rule is about objects that are *already in state*. Building a brand-new object and modifying it before you pass it to the setter is harmless: `const next = { ...person }; next.first = 'Grace'; setPerson(next);` Nothing else holds `next` yet.

## Updating Objects in State {#b4-update-state-objects}

**Updating an object in state** means creating a new object that has all the old fields plus your change, and passing that new object to the setter. The tool for it is **object spread**: `{ ...old, field: newValue }` copies every property of `old` into a new object, then the properties written after it override the copied ones.

Fixed, the form from the introduction becomes:

```jsx title="PersonForm.jsx"
function PersonForm() {
  const [person, setPerson] = useState({ first: 'Ada', last: 'Lovelace' });

  function handleChange(e) {
    // e.target.name is "first" or "last": one handler for every field
    setPerson({ ...person, [e.target.name]: e.target.value });
  }

  return (
    <>
      <input name="first" value={person.first} onChange={handleChange} />
      <input name="last" value={person.last} onChange={handleChange} />
      <p>{person.first} {person.last}</p>
    </>
  );
}

function App() {
  return <PersonForm />;
}
```

Each keystroke builds a new object. `...person` copies `first` and `last`; `[e.target.name]: e.target.value` is a **computed property name** that overrides whichever field the input is named after. The new object is a different reference, so React re-renders.

Order matters. `{ ...person, first: 'Grace' }` sets `first`; `{ first: 'Grace', ...person }` copies the old `first` over your new value and changes nothing. Forgetting the spread is the other classic slip: `setPerson({ first: 'Grace' })` replaces the whole object and loses `last`. Unlike class components' `this.setState`, the `useState` setter **does not merge**; it replaces.

### Nested objects

Spread copies **one level**. The copy's nested objects are the same references as the original's. That is called a **shallow copy**, and it shapes how you update nested data:

```js title="shallow.js"
const person = { name: 'Ada', address: { city: 'London', zip: 'N1' } };
const copy = { ...person };

console.log(copy === person);                 // a new outer object
console.log(copy.address === person.address); // but the same inner object
```

```output
false
true
```

So `copy.address.city = 'Paris'` would mutate the address that the old state also points to. To change a nested field you must copy **every level on the path** from the root down to it, and nothing else:

```js title="nested-update.js"
const person = { name: 'Ada', address: { city: 'London', zip: 'N1' }, tags: ['math'] };

const next = {
  ...person,                    // copy level 1
  address: {
    ...person.address,          // copy level 2
    city: 'Paris',              // the actual change
  },
};

console.log(next.address.city, person.address.city);
console.log(next.tags === person.tags); // untouched branches are shared
```

```output
Paris London
true
```

The old state is intact, which is the point. Notice `tags` is shared between the versions. That is not a problem — neither version will ever mutate it — and it is efficient: an update costs a copy of the path, not of the whole tree. This sharing is called **structural sharing**, and it is how immutable updates stay cheap.

In a component, the same update is `setPerson({ ...person, address: { ...person.address, city } })`, or with an updater if it depends on previous state: `setPerson(p => ({ ...p, address: { ...p.address, city } }))`. Note the parentheses around the object literal; without them the braces would be read as a function body.

### When nesting gets deep

Three or four levels of spread become hard to read and easy to get wrong. You have three options:

- **Flatten the state.** Deep nesting is often a sign the state should be normalised — for example, storing items in an object keyed by id and referencing them by id. Flat state is easier to update and usually easier to keep consistent ([[b4-avoid-redundant-state]]).
- **Use Immer.** The Immer library gives you a draft you can "mutate" with ordinary assignments; it records the changes and produces a correctly copied new object with structural sharing. `useImmer` from `use-immer` wraps it as a hook, and Redux Toolkit uses it internally ([[b4-redux-toolkit]]).
- **`structuredClone(obj)`.** A built-in deep copy. It works, but it copies *everything*, which is slower and destroys structural sharing, so memoised children see every nested object as new. It also cannot copy functions. Prefer it for one-off copies, not for routine state updates.

## Updating Arrays in State {#b4-update-state-arrays}

**Updating an array in state** means producing a new array with the change and passing that to the setter. Arrays are objects, so everything above applies: `todos.push(x); setTodos(todos)` is ignored for the same reason the broken form was.

The practical skill is knowing which array methods return a new array and which change the existing one:

| Operation | Avoid (mutates) | Use (returns new array) |
|---|---|---|
| Add | `push`, `unshift` | `[...arr, item]`, `[item, ...arr]` |
| Remove | `splice`, `pop`, `shift` | `filter`, `toSpliced` |
| Replace / update | `arr[i] = x`, `splice` | `map`, `with(i, x)` |
| Insert in the middle | `splice` | `[...arr.slice(0, i), x, ...arr.slice(i)]`, `toSpliced(i, 0, x)` |
| Sort / reverse | `sort`, `reverse` | `toSorted`, `toReversed`, or `[...arr].sort()` |

`toSorted`, `toReversed`, `toSpliced` and `with` were added in ES2023 and are supported in current versions of all major browsers and Node.js 20+. If you must support older environments, copy first with `[...arr]` and then use the mutating method on the copy.

Here is each operation on a todo list, run as plain JavaScript so you can see the original is never changed:

```js title="array-updates.js"
const todos = [
  { id: 1, text: 'Write', done: false },
  { id: 2, text: 'Test', done: false },
  { id: 3, text: 'Ship', done: false },
];

const added = [...todos, { id: 4, text: 'Celebrate', done: false }];
const removed = todos.filter((t) => t.id !== 2);
const toggled = todos.map((t) => (t.id === 1 ? { ...t, done: !t.done } : t));
const inserted = todos.toSpliced(1, 0, { id: 9, text: 'Review', done: false });
const sorted = todos.toSorted((a, b) => a.text.localeCompare(b.text));

const show = (list) => list.map((t) => t.text + (t.done ? '*' : '')).join(',');
console.log('original', show(todos));
console.log('added   ', show(added));
console.log('removed ', show(removed));
console.log('toggled ', show(toggled));
console.log('inserted', show(inserted));
console.log('sorted  ', show(sorted));
console.log(toggled[1] === todos[1], toggled[0] === todos[0]);
```

```output
original Write,Test,Ship
added    Write,Test,Ship,Celebrate
removed  Write,Ship
toggled  Write*,Test,Ship
inserted Write,Review,Test,Ship
sorted   Ship,Test,Write
true false
```

The last line is the important one. `map` produced a new array, but the items that did not change (`Test`) are the **same objects** as before, while the toggled item is a new object. That is structural sharing again, and it is what lets a memoised row component skip re-rendering for every row except the one that changed.

### The trap: copying the array but mutating an item

A new array is not enough when the change is *inside* an item. This looks immutable and is not:

```js title="item-mutation.js"
const todos = [{ id: 1, text: 'Write', done: false }];

const next = [...todos];  // new array...
next[0].done = true;      // ...but next[0] IS todos[0]

console.log(todos[0].done);
```

```output
true
```

The spread copied the array of references, not the objects. Setting `next[0].done` changed the object both arrays share, so the "old" state was mutated. The fix is the `map` pattern above: replace the item with `{ ...t, done: true }` instead of editing it.

### A complete todo list

```jsx title="TodoList.jsx"
let nextId = 3;

function TodoList() {
  const [todos, setTodos] = useState([
    { id: 1, text: 'Write lesson', done: false },
    { id: 2, text: 'Review lesson', done: true },
  ]);
  const [text, setText] = useState('');

  function add() {
    if (!text.trim()) return;
    setTodos((prev) => [...prev, { id: nextId++, text, done: false }]);
    setText('');
  }

  function toggle(id) {
    setTodos((prev) => prev.map((t) => (t.id === id ? { ...t, done: !t.done } : t)));
  }

  function remove(id) {
    setTodos((prev) => prev.filter((t) => t.id !== id));
  }

  return (
    <>
      <input value={text} onChange={(e) => setText(e.target.value)} />
      <button onClick={add}>Add</button>
      <ul>
        {todos.map((t) => (
          <li key={t.id}>
            <label>
              <input type="checkbox" checked={t.done} onChange={() => toggle(t.id)} />
              {t.text}
            </label>
            <button onClick={() => remove(t.id)}>Delete</button>
          </li>
        ))}
      </ul>
    </>
  );
}

function App() {
  return <TodoList />;
}
```

Each handler returns a new array from the previous one. Updaters are used because each change depends on the previous list, and it keeps two quick clicks from overwriting each other. Items are identified by `id` rather than index, both for the `key` ([[b4-keys]]) and for `toggle`/`remove`, so the right item changes even after deletions reorder the list. `nextId` lives outside the component because it is not something the UI shows; in a real app the server usually issues ids, or you use `crypto.randomUUID()`.

## How it works internally

When a setter is called, React compares the new value to the current one with `Object.is`. For objects and arrays, that is identity: two different objects are never equal, even if their contents match. If the values differ, React schedules a render. Nothing in React walks your object looking for changed fields; that would cost time proportional to the size of the state on every update.

```mermaid title="Mutation vs replacement"
flowchart LR
  A["state: obj A"] --> M["mutate A, setState(A)"]
  M --> C1{"Object.is(A, A)?"}
  C1 -->|"true"| N["no re-render"]
  A --> R["setState({ ...A, x })"]
  R --> C2{"Object.is(A, B)?"}
  C2 -->|"false"| Y["re-render with B"]
```

The same reference check runs inside `memo` (per prop), `useMemo` and `useEffect` dependencies, which is why immutability and memoisation work together. The React Compiler ([[b4-react-compiler]]) also assumes you follow these rules; it memoises based on references and will produce stale UI if you mutate.

## In real systems

- **Redux reducers** must return new state; Redux Toolkit uses Immer so reducers can be written with assignments while still producing immutable updates ([[b4-redux-reducers]]).
- **Undo/redo** is a list of past state values. It only works because old versions are never mutated.
- **Normalised state** — `{ byId: { 1: {...} }, allIds: [1, 2] }` — keeps updates shallow: changing one item copies one entry and the `byId` object, not a deep tree.
- **Large lists** rely on structural sharing so that `memo`-wrapped rows skip work for every unchanged item.

## Trade-offs and alternatives

Immutable updates cost a copy of each object on the changed path. For typical UI state this is negligible compared with rendering. The real costs are verbosity for deep nesting and the discipline needed to never slip. Immer removes most of the verbosity at the price of a small dependency. `useReducer` ([[b4-usereducer]]) gathers update logic into one place, making it easier to review. Avoid `structuredClone` or `JSON.parse(JSON.stringify(x))` for routine updates: they copy everything, lose structural sharing, and the JSON version also drops `undefined`, functions and `Date` objects.

## Common mistakes

- **`push`/`splice`/`sort` on state, then setting the same array.** Ignored by React. Use the right-hand column of the table.
- **Forgetting the spread.** `setUser({ name })` drops every other field because `useState` replaces instead of merging.
- **Spread in the wrong order.** `{ name, ...user }` overwrites your change with the old value.
- **Copying the outer level only.** `{ ...user }` then `copy.address.city = x` mutates shared nested state. Copy every level on the path.
- **New array, mutated item.** `[...todos]` then `next[0].done = true`. Replace the item with a new object via `map`.
- **`sort()` in render.** `items.sort()` while rendering mutates a prop or state every render. Use `toSorted()`.

## Interview perspective

**"Why must state be immutable in React?"** Because React detects changes by reference with `Object.is`, not by deep comparison. A mutated object is the same reference, so the setter bails out, memoised children skip, and effects do not re-run. Good answers add the second benefit: old snapshots stay intact, which enables undo, consistent closures and concurrent rendering.

**"Update a nested field."** Write the spread for each level on the path, and point out that untouched branches are shared (structural sharing), so the cost is proportional to depth, not size.

**"Is `[...arr]` a deep copy?"** No — it is shallow. The items are the same objects. A frequent follow-up asks you to spot the `next[0].done = true` bug.

**"When would you use Immer?"** For deeply nested updates or large reducers where spread chains are error-prone; it produces the same immutable result with structural sharing.

```quiz
Q: State is `{ user: { name: 'Ada', age: 36 }, theme: 'dark' }`. Which call correctly changes only the age to 37?
- [ ] `setState({ ...state, age: 37 })`
- [ ] `setState({ user: { age: 37 } })`
- [x] `setState({ ...state, user: { ...state.user, age: 37 } })`
- [ ] `state.user.age = 37; setState({ ...state })`
> Every level on the path to `age` must be copied: the outer object and `user`. The first option adds a top-level `age` field. The second drops `theme` and `name`. The last creates a new outer object, but it mutated the shared `user` object first, so the old snapshot was changed too.
```

```quiz
Q: Which line removes the item with id 3 from `items` state without mutation?
- [ ] `items.splice(items.findIndex(i => i.id === 3), 1); setItems(items)`
- [x] `setItems(items.filter(i => i.id !== 3))`
- [ ] `setItems(items.pop())`
- [ ] `delete items[2]; setItems([...items])`
> `filter` returns a new array containing only the items that pass the test. `splice` and `pop` change the existing array (and `pop` returns the removed item, not the array). `delete` mutates and leaves a hole at index 2.
```

```quiz
Q: After `const next = todos.map(t => t.id === 2 ? { ...t, done: true } : t)`, which statement is true?
- [ ] Every item in `next` is a new object
- [ ] `next === todos`
- [x] Only the item with id 2 is a new object; the rest are shared with `todos`
- [ ] The item with id 2 in `todos` now has `done: true`
> `map` builds a new array. The callback returns the same object for unchanged items and a fresh copy for id 2. The original item is untouched, and sharing the rest lets memoised rows skip re-rendering.
```

## Practice

1. Fix `BrokenForm` and explain why the input appeared "frozen".
2. Write an updater that moves the todo at index `i` one place up in the list without mutating it. Test it with plain JavaScript and print both arrays.
3. State is `{ settings: { notifications: { email: true, sms: false } } }`. Write the update that turns `sms` on. Then rewrite the state shape so the update needs only one spread.
4. Store a list of selected ids in state and toggle an id in and out of it with `includes`, `filter` and spread.
5. Rewrite the todo list's `toggle` using `structuredClone`. Explain what you lose compared with `map` + spread.

## Quick revision {#quick-revision}

- React compares state by reference (`Object.is`); a mutated object is the same reference, so the update is skipped.
- Mutation also breaks `memo`, `useMemo`, effect deps and old snapshots.
- Rule: never change an object or array that is already in state; build a new one.
- Objects: `{ ...old, field: value }`; spread first, changes after. `useState` setters replace, they do not merge.
- Spread is shallow: copy every level on the path to a nested change; untouched branches are shared (structural sharing).
- Arrays: add with `[...arr, x]`; remove with `filter`; update with `map` returning `{ ...item, … }`; insert with `toSpliced`/slices; sort with `toSorted` or `[...arr].sort()`.
- Avoid on state: `push`, `pop`, `shift`, `unshift`, `splice`, `sort`, `reverse`, `arr[i] = x`.
- `[...arr]` copies references; editing `next[i].field` still mutates shared items.
- Deep or messy updates: flatten/normalise the state, or use Immer. `structuredClone` loses sharing.

## Key takeaways {#key-takeaways}

- React notices change by identity, so every state update must hand it a new object or array.
- Copy the path to the change, share everything else; that keeps updates cheap and memoisation effective.
- Know which array methods mutate; the ES2023 `toSorted`, `toReversed`, `toSpliced` and `with` are safe alternatives.
- A new outer container does not protect nested items — update items by replacing them.
- When spreads get deep, change the state shape or use Immer rather than writing fragile copy chains.
