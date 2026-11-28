---
summary: "`useReducer` moves a component's state-update logic into a single pure function, the reducer, which takes the current state and an action describing what happened and returns the next state. You will learn how it works, when it beats `useState`, how to type and test reducers, and the patterns — state machines, normalised data, undo history — that keep complex state manageable."
difficulty: intermediate
minutes: 55
objectives:
  - Explain what a reducer is and trace how `dispatch` turns an action into the next state
  - Convert scattered `useState` updates into a reducer with well-named actions
  - Choose between `useState` and `useReducer` for a given piece of state and justify the choice
  - Write pure, immutable, fully typed reducers and test them without rendering
  - Apply reducer patterns such as explicit status machines, normalised entities, reset actions and undo history
---

## Introduction

As a component grows, its state updates spread out. A to-do list starts with an `onAdd` handler; then come `onToggle`, `onEdit`, `onDelete`, `onClearCompleted` and `onReorder`, each with its own `setTodos(...)` logic written inline. To understand how the list can change you have to read every handler, and two handlers that must keep two pieces of state consistent (the items and a "selected id", say) can easily disagree.

**`useReducer`** collects all of that logic into one function, the **reducer**, that lives outside the component. Event handlers stop saying *how* to change state and start saying *what happened*: "the user added a task with this text". The reducer decides what that means for the state.

```jsx title="CounterReducer.jsx"
function counterReducer(state, action) {
  switch (action.type) {
    case 'increment':
      return { count: state.count + 1 };
    case 'decrement':
      return { count: state.count - 1 };
    case 'reset':
      return { count: 0 };
    default:
      throw new Error(`Unknown action: ${action.type}`);
  }
}

function App() {
  const [state, dispatch] = useReducer(counterReducer, { count: 0 });
  return (
    <>
      <p>Count: {state.count}</p>
      <button onClick={() => dispatch({ type: 'increment' })}>+</button>
      <button onClick={() => dispatch({ type: 'decrement' })}>-</button>
      <button onClick={() => dispatch({ type: 'reset' })}>Reset</button>
    </>
  );
}
```

For a counter this is more code than `useState`, and that is a fair objection — reducers pay off when there are several related values and many ways to change them. But the shape is the same at any size: a pure function `(state, action) => nextState`, and a `dispatch` function that sends actions to it. The same idea is the core of Redux ([[b4-redux-reducers]]), so learning it here carries over.

## Before you start

- **`useState`** and the update queue — `useReducer` generalises it. See [[b4-usestate]].
- **Immutable updates** of objects and arrays. See [[b4-state-immutability]], [[b4-update-state-objects]] and [[b4-update-state-arrays]].
- **Pure functions** — same input, same output, no side effects. See [[b4-pure-rendering]].

## The intuition

The name comes from `Array.prototype.reduce`, which folds a list of values into one result by applying a function repeatedly:

```js title="reduce-analogy.js"
function counterReducer(state, action) {
  switch (action.type) {
    case 'increment': return { count: state.count + 1 };
    case 'decrement': return { count: state.count - 1 };
    case 'reset': return { count: 0 };
    default: throw new Error(`Unknown action: ${action.type}`);
  }
}

const actions = [
  { type: 'increment' },
  { type: 'increment' },
  { type: 'decrement' },
  { type: 'increment' },
];

console.log(actions.reduce(counterReducer, { count: 0 }));
```

```output
{ count: 2 }
```

A component's state over time is exactly this: the initial state, folded over every action that has happened. `useReducer` runs the fold incrementally — each time you dispatch an action, React applies the reducer once more and renders the result.

A second picture is a **bank teller**. You do not reach into the vault and change your balance; you hand the teller a slip saying "deposit 50". The teller follows the bank's rules, records the transaction and gives you the new balance. The slip is the action, the rules are the reducer, and the vault is the state React holds. All changes go through one window, which makes them easy to audit, log and test.

## How `useReducer` works

```js
const [state, dispatch] = useReducer(reducer, initialArg, init?);
```

| Part | Meaning |
|---|---|
| `reducer(state, action)` | Pure function returning the next state. Defined outside the component, usually. |
| `initialArg` | The initial state, or the input to `init` |
| `init` (optional) | Lazy initialiser: React calls `init(initialArg)` once, on the first render |
| `state` | The current state for this render (a snapshot, like `useState`'s value) |
| `dispatch(action)` | Queues the action and schedules a render. **Stable identity** across renders. |

An **action** is any value, but by strong convention it is an object with a `type` string naming *what happened*, plus whatever data the reducer needs: `{ type: 'added', id: 3, text: 'Buy milk' }`. Name actions as events in the past tense or as user intents (`added`, `toggled`, `submitted`), not as setters (`setTodos`); that keeps the decision about *how* to change state in the reducer.

### What happens on dispatch

1. `dispatch(action)` appends the action to the hook's update queue and schedules a render. Like a state setter, it does **not** change the `state` variable in the current render — that is still this render's snapshot.
2. On the next render, React runs `reducer(state, action)` for each queued action, in order, each receiving the previous result.
3. If the final state is `Object.is`-equal to the current state, React may skip re-rendering children.

Dispatching several actions in one handler is therefore safe — they apply in sequence, unlike repeated `setCount(count + 1)` calls ([[b4-usestate-functional-updates]]). This is no coincidence: internally `useState` *is* `useReducer` with a built-in reducer that returns the value you pass, or calls it if it is a function.

### Rules for reducers

- **Pure.** No API calls, timers, `Math.random()`, `Date.now()` or logging to external services inside the reducer. React may call it twice (Strict Mode does so in development) and may replay it during concurrent rendering. Generate ids and timestamps in the event handler and put them in the action.
- **Immutable.** Return a new object or array for anything that changed; never mutate `state`. A mutated-and-returned state object is `Object.is`-equal to the old one, so the screen does not update.
- **Total.** Handle every action type, and make the `default` branch throw (or, in TypeScript, use exhaustiveness checking). A typo such as `'incremnt'` should fail loudly, not silently return the old state.
- **Return the same state when nothing changes.** Returning `state` itself (not a copy) lets React skip the render.

## From `useState` to `useReducer`: a to-do list

Here is a task list written with `useState`. The update logic lives in three handlers:

```jsx title="TasksWithState.jsx"
let nextId = 3;

function App() {
  const [tasks, setTasks] = useState([
    { id: 1, text: 'Read the reducer lesson', done: true },
    { id: 2, text: 'Refactor the task list', done: false },
  ]);
  const [text, setText] = useState('');

  function handleAdd() {
    setTasks([...tasks, { id: nextId++, text, done: false }]);
    setText('');
  }
  function handleToggle(id) {
    setTasks(tasks.map((t) => (t.id === id ? { ...t, done: !t.done } : t)));
  }
  function handleDelete(id) {
    setTasks(tasks.filter((t) => t.id !== id));
  }

  return (
    <>
      <input value={text} onChange={(e) => setText(e.target.value)} />
      <button onClick={handleAdd}>Add</button>
      <ul>
        {tasks.map((t) => (
          <li key={t.id}>
            <label>
              <input type="checkbox" checked={t.done} onChange={() => handleToggle(t.id)} />
              {t.text}
            </label>
            <button onClick={() => handleDelete(t.id)}>Delete</button>
          </li>
        ))}
      </ul>
    </>
  );
}
```

The refactor has three steps: replace `setTasks` calls with `dispatch` calls describing what happened, write a reducer that handles each action, and use the reducer in the component.

```jsx title="TasksWithReducer.jsx"
function tasksReducer(tasks, action) {
  switch (action.type) {
    case 'added':
      return [...tasks, { id: action.id, text: action.text, done: false }];
    case 'toggled':
      return tasks.map((t) => (t.id === action.id ? { ...t, done: !t.done } : t));
    case 'deleted':
      return tasks.filter((t) => t.id !== action.id);
    default:
      throw new Error(`Unknown action: ${action.type}`);
  }
}

const initialTasks = [
  { id: 1, text: 'Read the reducer lesson', done: true },
  { id: 2, text: 'Refactor the task list', done: false },
];
let nextId = 3;

function App() {
  const [tasks, dispatch] = useReducer(tasksReducer, initialTasks);
  const [text, setText] = useState('');

  function handleAdd() {
    // The id is created here, not in the reducer, so the reducer stays pure.
    dispatch({ type: 'added', id: nextId++, text });
    setText('');
  }

  return (
    <>
      <input value={text} onChange={(e) => setText(e.target.value)} />
      <button onClick={handleAdd}>Add</button>
      <ul>
        {tasks.map((t) => (
          <li key={t.id}>
            <label>
              <input type="checkbox" checked={t.done}
                onChange={() => dispatch({ type: 'toggled', id: t.id })} />
              {t.text}
            </label>
            <button onClick={() => dispatch({ type: 'deleted', id: t.id })}>Delete</button>
          </li>
        ))}
      </ul>
    </>
  );
}
```

Notice what stayed in `useState`: the input's draft `text`. It is local to the input and has one obvious update, so a reducer would add nothing. Mixing both hooks in one component is normal.

What changed is that every possible change to `tasks` is now listed in one place, the reducer is a plain function that can be tested without React, and `dispatch` — stable across renders — can be passed to deeply nested children without `useCallback`.

### Testing a reducer

Because the reducer is a pure function, testing it needs no rendering, no DOM and no mocks:

```js title="tasksReducer.test.js"
function tasksReducer(tasks, action) {
  switch (action.type) {
    case 'added':
      return [...tasks, { id: action.id, text: action.text, done: false }];
    case 'toggled':
      return tasks.map((t) => (t.id === action.id ? { ...t, done: !t.done } : t));
    case 'deleted':
      return tasks.filter((t) => t.id !== action.id);
    default:
      throw new Error(`Unknown action: ${action.type}`);
  }
}

const start = [{ id: 1, text: 'A', done: false }];
const afterAdd = tasksReducer(start, { type: 'added', id: 2, text: 'B' });
const afterToggle = tasksReducer(afterAdd, { type: 'toggled', id: 1 });

console.log(afterToggle);
console.log('original untouched:', start[0].done === false);
console.log('unchanged items keep identity:', afterToggle[1] === afterAdd[1]);
try {
  tasksReducer(start, { type: 'renamed' });
} catch (e) {
  console.log(e.message);
}
```

```output
[ { id: 1, text: 'A', done: true }, { id: 2, text: 'B', done: false } ]
original untouched: true
unchanged items keep identity: true
Unknown action: renamed
```

The second and third checks verify immutability: the old state was not modified, and the task that did not change is the very same object, which lets memoised child components skip rendering.

## Lazy initialisation

The third argument works like `useState`'s lazy initialiser ([[b4-lazy-state-initialization]]). `useReducer(reducer, username, createInitialState)` calls `createInitialState(username)` once. It exists so that you can pass an argument without wrapping it in an arrow function, and so that the same `init` can be reused by a reset action:

```jsx title="LazyReducerInit.jsx"
function createInitialState(username) {
  console.log('building initial state');
  return { username, drafts: Array.from({ length: 3 }, (_, i) => `Draft ${i + 1}`) };
}

function reducer(state, action) {
  switch (action.type) {
    case 'cleared':
      return { ...state, drafts: [] };
    case 'reset':
      return createInitialState(state.username);
    default:
      throw new Error(`Unknown action: ${action.type}`);
  }
}

function App() {
  const [state, dispatch] = useReducer(reducer, 'ada', createInitialState);
  return (
    <>
      <p>{state.username}: {state.drafts.length} drafts</p>
      <button onClick={() => dispatch({ type: 'cleared' })}>Clear</button>
      <button onClick={() => dispatch({ type: 'reset' })}>Reset</button>
    </>
  );
}
```

```output
building initial state
```

The log appears once on mount and once per "Reset" click, never on ordinary re-renders. Writing `useReducer(reducer, createInitialState('ada'))` would rebuild the state on every render and throw it away.

## Choosing between `useState` and `useReducer`

| Consider | `useState` | `useReducer` |
|---|---|---|
| Code size | Less for simple state | More upfront (reducer + actions) |
| Many related values updated together | Several setters that must stay consistent | One action updates them atomically |
| Many ways to change the state | Logic spread across handlers | All transitions in one function |
| Next state depends on other state | Updaters can read only their own slice | Reducer sees the whole state |
| Readability of handlers | Shows *how* state changes | Shows *what happened* |
| Testing | Usually through the component | Reducer tested as a plain function |
| Debugging | Breakpoints in each handler | Log every action and resulting state in one place |
| Passing updates to deep children | Several setters or memoised callbacks | One stable `dispatch` |

A practical rule: start with `useState`. Move to `useReducer` when you find several state variables that change together, when handlers grow long, or when a bug comes from two pieces of state disagreeing. The two can be mixed within a component, and converting is mechanical.

## Reducer Patterns {#b4-reducer-patterns}

**Reducer patterns** are recurring ways of shaping state and actions so that a reducer stays correct as the feature grows. Each one below solves a specific problem that appears once a reducer has more than a handful of cases.

### Pattern 1: an explicit status instead of several booleans

A request has `isLoading`, `isError` and `data` flags — and soon a bug where `isLoading` and `isError` are both `true`. Booleans allow 2ⁿ combinations, most of them nonsense. A single `status` field with named values, where each action moves between allowed statuses, makes impossible states impossible. This turns the reducer into a small **state machine**:

```js title="fetchMachine.js"
const initialState = { status: 'idle', data: null, error: null };

function fetchReducer(state, action) {
  switch (action.type) {
    case 'started':
      if (state.status === 'loading') return state;          // ignore double submits
      return { status: 'loading', data: null, error: null };
    case 'succeeded':
      if (state.status !== 'loading') return state;          // stale response: ignore
      return { status: 'success', data: action.data, error: null };
    case 'failed':
      if (state.status !== 'loading') return state;
      return { status: 'error', data: null, error: action.error };
    default:
      throw new Error(`Unknown action: ${action.type}`);
  }
}

let s = initialState;
for (const a of [
  { type: 'succeeded', data: 'too early' },
  { type: 'started' },
  { type: 'started' },
  { type: 'succeeded', data: ['Ada', 'Grace'] },
]) {
  const next = fetchReducer(s, a);
  console.log(a.type.padEnd(9), '->', next.status, next === s ? '(unchanged)' : '');
  s = next;
}
```

```output
succeeded -> idle (unchanged)
started   -> loading 
started   -> loading (unchanged)
succeeded -> success 
```

The guards encode the rules: a success that arrives while not loading is ignored, and a second `started` while loading is a no-op that returns the same object (so no re-render). The UI then switches on one field: `status === 'loading' ? <Spinner /> : ...` ([[b4-async-ui-states]]).

```mermaid title="Allowed transitions in fetchReducer"
stateDiagram-v2
  [*] --> idle
  idle --> loading: started
  loading --> success: succeeded
  loading --> error: failed
  success --> loading: started
  error --> loading: started
```

### Pattern 2: actions as a discriminated union (TypeScript)

In TypeScript, describe actions as a union of object types sharing a literal `type` field. Inside each `case`, TypeScript narrows the action, so `action.id` exists only where it was declared, and a `never` check makes the compiler report any unhandled action:

```ts title="typedReducer.ts"
type Task = { id: number; text: string; done: boolean };

type TaskAction =
  | { type: 'added'; id: number; text: string }
  | { type: 'toggled'; id: number }
  | { type: 'cleared_done' };

function assertNever(x: never): never {
  throw new Error(`Unhandled action: ${JSON.stringify(x)}`);
}

function tasksReducer(tasks: Task[], action: TaskAction): Task[] {
  switch (action.type) {
    case 'added':
      return [...tasks, { id: action.id, text: action.text, done: false }];
    case 'toggled':
      return tasks.map((t) => (t.id === action.id ? { ...t, done: !t.done } : t));
    case 'cleared_done':
      return tasks.filter((t) => !t.done);
    default:
      return assertNever(action);   // compile error here if a case is missing
  }
}

const result = tasksReducer(
  tasksReducer([], { type: 'added', id: 1, text: 'Write types' }),
  { type: 'toggled', id: 1 },
);
console.log(result);
```

```output
[ { id: 1, text: 'Write types', done: true } ]
```

Add `{ type: 'renamed'; id: number; text: string }` to the union without a `case` and the `assertNever(action)` line fails to compile, because `action` is no longer `never` there. Dispatching `{ type: 'toggled' }` without an `id` is also a compile error. With `useReducer`, React's types infer state and action types from the reducer's signature.

### Pattern 3: normalised state for collections

When items are edited, selected and reordered, an array forces a linear search for every update and makes "the selected item" a copy that can go stale. Store items by id plus an array of ids for order, and store selection as an id:

```js title="normalised.js"
const state = {
  byId: { 1: { id: 1, name: 'Ada' }, 2: { id: 2, name: 'Grace' } },
  allIds: [1, 2],
  selectedId: 2,
};

function usersReducer(state, action) {
  switch (action.type) {
    case 'renamed':
      return {
        ...state,
        byId: { ...state.byId, [action.id]: { ...state.byId[action.id], name: action.name } },
      };
    case 'removed': {
      const { [action.id]: _removed, ...rest } = state.byId;
      return {
        byId: rest,
        allIds: state.allIds.filter((id) => id !== action.id),
        selectedId: state.selectedId === action.id ? null : state.selectedId,
      };
    }
    default:
      throw new Error(`Unknown action: ${action.type}`);
  }
}

const renamed = usersReducer(state, { type: 'renamed', id: 2, name: 'Grace Hopper' });
console.log(renamed.byId[renamed.selectedId].name);   // selection follows the edit
const removed = usersReducer(renamed, { type: 'removed', id: 2 });
console.log(removed.allIds, removed.selectedId);
```

```output
Grace Hopper
[ 1 ] null
```

Because selection is an id, renaming the selected user updates what the selection shows automatically, and removing it clears the selection in the same action — one transition keeps three fields consistent. Derived values such as "the selected user object" or "number of users" are computed during render, not stored ([[b4-avoid-redundant-state]]).

### Pattern 4: a reset action

Forms and wizards need "start over". Keep the initial state in a constant or an `init` function and return it from a `reset` action, as in the lazy-initialisation example. When the reset should happen because *the subject changed* (a different user's form), changing the component's `key` is simpler still ([[b4-keys-state-reset]]).

### Pattern 5: splitting a large reducer

When one reducer handles unrelated parts of state, split it into smaller reducers, each owning one slice, and combine them:

```js title="combine.js"
function itemsReducer(items, action) {
  return action.type === 'added' ? [...items, action.item] : items;
}

function filterReducer(filter, action) {
  return action.type === 'filter_changed' ? action.filter : filter;
}

function rootReducer(state, action) {
  const next = {
    items: itemsReducer(state.items, action),
    filter: filterReducer(state.filter, action),
  };
  // Keep the old object when no slice changed, so React can skip the render.
  return next.items === state.items && next.filter === state.filter ? state : next;
}

const s0 = { items: [], filter: 'all' };
const s1 = rootReducer(s0, { type: 'added', item: 'Milk' });
const s2 = rootReducer(s1, { type: 'unknown' });
console.log(s1, s2 === s1);
```

```output
{ items: [ 'Milk' ], filter: 'all' } true
```

This is what Redux's `combineReducers` does. Each slice reducer ignores actions it does not care about by returning its slice unchanged. (Here unknown actions are deliberately ignored rather than thrown, because in a combined reducer every slice sees every action.)

### Pattern 6: undo history

Because a reducer is a pure function of `(state, action)`, it can be wrapped by another reducer that adds behaviour. An undo wrapper keeps past states:

```js title="undoable.js"
function undoable(reducer) {
  return function (history, action) {
    if (action.type === 'undo') {
      if (history.past.length === 0) return history;
      return {
        past: history.past.slice(0, -1),
        present: history.past[history.past.length - 1],
      };
    }
    const present = reducer(history.present, action);
    if (present === history.present) return history;
    return { past: [...history.past, history.present], present };
  };
}

const counter = (n, action) => (action.type === 'add' ? n + action.by : n);
const reducer = undoable(counter);

let h = { past: [], present: 0 };
for (const a of [{ type: 'add', by: 5 }, { type: 'add', by: 2 }, { type: 'undo' }]) {
  h = reducer(h, a);
  console.log(a.type, '->', h.present);
}
```

```output
add -> 5
add -> 7
undo -> 5
```

The wrapped reducer never knew about undo. This "higher-order reducer" technique also gives logging, persistence or analytics around any reducer, all without touching component code.

### Pattern 7: reducer plus context

For state shared across a subtree, put the reducer in a provider and provide `state` and `dispatch` through context — often as **two contexts**, because `dispatch` never changes and components that only dispatch then never re-render when state changes ([[b4-context-reducer]], [[b4-usecontext]]).

### What reducers should not do

Reducers must not fetch, navigate, show toasts or write to storage. Do side effects in the event handler (before or after dispatching) or in an effect that reacts to the resulting state. For example, the handler calls `dispatch({ type: 'started' })`, awaits the request, then dispatches `succeeded` or `failed`.

## How it works internally

`useReducer` stores a hook node on the fiber holding the current state, the last rendered reducer, and a queue of pending actions; `dispatch` is created once with the fiber and queue bound to it, which is why it is stable. During render, React processes the queue by calling the reducer for each action in order. Under concurrent rendering, some updates can be deferred by priority and replayed later on top of newer state, which is the deeper reason reducers must be pure: React may run the same action through the reducer more than once ([[b4-update-priorities]]).

## In real systems

- **Complex local UI** — multi-step wizards, editors, drag-and-drop boards, data-grid selection — uses `useReducer` to keep many related fields consistent.
- **Redux and Redux Toolkit** generalise the same model to an app-wide store with middleware and DevTools; Redux Toolkit's `createSlice` lets you write "mutating" reducer code that Immer turns into immutable updates ([[b4-redux-toolkit]]).
- **Teams log actions in development** by wrapping the reducer, getting a readable history of everything that happened.
- **Reducer unit tests** are among the cheapest, fastest tests in a frontend codebase.

## Common mistakes

- **Mutating state in the reducer** (`state.items.push(x); return state;`) — same reference, no re-render, corrupted history. Return new objects.
- **Side effects in the reducer** (`fetch`, `localStorage.setItem`, `Date.now()`, `crypto.randomUUID()`) — they run twice in Strict Mode and break replay. Do them in handlers and pass results in the action.
- **A `default` that returns `state` silently** for a component reducer — typos in action types go unnoticed. Throw, or use exhaustiveness checking.
- **Reading `state` right after `dispatch`** — it is still this render's snapshot.
- **Forgetting to spread the rest of the state** — `return { count: 1 }` drops every other field.
- **Setter-style actions** (`{ type: 'setTasks', tasks }`) — moves logic back into handlers and defeats the purpose. Describe what happened.
- **Calling `useReducer(reducer, init(arg))`** — builds the initial state every render; pass `init` as the third argument.

## Interview perspective

**"When would you use `useReducer` over `useState`?"** Multiple related values, many transitions, next state depending on several fields, or logic you want to test in isolation. Mention that `useState` is `useReducer` under the hood, and that mixing both in one component is fine.

**"Why must reducers be pure?"** React may call them more than once (Strict Mode, replays in concurrent rendering), and purity makes them testable and predictable. Ids and timestamps go in the action.

**"How does `useReducer` relate to Redux?"** Same reducer and action model; Redux adds a single external store, middleware, selectors and DevTools. `useReducer` state is local to a component and its subtree.

**Follow-ups:** "Is `dispatch` stable?" (yes; omit it from dependency arrays). "How would you model loading/error states?" (status field state machine). "How do you type actions?" (discriminated unions with exhaustive `switch`).

## Practice

1. Convert a form with `name`, `email`, `password`, `errors` and `status` from five `useState` calls to one reducer with `field_changed`, `submitted`, `succeeded` and `failed` actions.
2. Add `undo` and `redo` to the `undoable` wrapper (hint: keep a `future` array).
3. Model a traffic light as a reducer that only allows `green → yellow → red → green`, ignoring invalid transitions, and write tests for it.
4. Write a typed reducer for a shopping cart with `added`, `quantity_changed` and `removed`, using a normalised `byId` map and `assertNever`.

```quiz
Q: A handler calls `dispatch({ type: 'increment' })` three times in a row with the counter reducer. Starting from `{ count: 0 }`, what is the count after the render?
- [ ] 1, because all three read the same snapshot
- [x] 3, because React applies the queued actions to the reducer in order
- [ ] 0, because dispatch does not change state in an event handler
- [ ] It depends on whether the handler is async
> Each action is passed to the reducer with the result of the previous one, like an updater function. The snapshot problem affects `setCount(count + 1)` because the *value* is computed from the snapshot before queuing; an action is interpreted later, against the latest state.
```

```quiz
Q: Where should a new task's id be generated when using a reducer?
- [ ] Inside the reducer with `crypto.randomUUID()`
- [x] In the event handler, and passed in the action
- [ ] In a `useEffect` that watches the task list
- [ ] Anywhere; reducers can have side effects
> Reducers must be pure: in Strict Mode React calls them twice, so a random id would differ between calls, and replays would produce new ids. Generating the id in the handler keeps the reducer deterministic.
```

```quiz
Q: A reducer handles 'toggled' with `state.items[i].done = !state.items[i].done; return state;`. What happens?
- [ ] The item toggles and the UI updates
- [x] React sees the same state object and may skip the re-render, so the UI does not reliably update
- [ ] React throws because state is frozen
- [ ] The toggle is applied twice
> React compares the returned state with `Object.is`; returning the mutated original looks like "no change". The object really was modified, so later renders can show the change unexpectedly. Return a new array with a new object for the toggled item.
```

## Quick revision {#quick-revision}

- `const [state, dispatch] = useReducer(reducer, initialArg, init?)`; reducer is `(state, action) => nextState`.
- Actions describe **what happened**: `{ type: 'added', id, text }`. Handlers dispatch; the reducer decides.
- `dispatch` is stable; it queues the action and schedules a render; `state` in the current render does not change.
- Queued actions are applied in order; same state by `Object.is` lets React skip the render.
- Reducers: pure (no fetch, timers, random ids, `Date.now()`), immutable, throw on unknown actions, return `state` itself when nothing changes.
- Lazy init: `useReducer(reducer, arg, init)` calls `init(arg)` once; reuse `init` for reset.
- `useState` is `useReducer` with a built-in reducer. Use a reducer for related values, many transitions, cross-field logic, testability.
- Patterns: status state machines with guarded transitions; TypeScript discriminated unions + `assertNever`; normalised `byId`/`allIds` + selected id; reset action; combined slice reducers; higher-order reducers (undo, logging); reducer + context with separate `dispatch` context.
- Side effects go in handlers or effects, never in reducers.

## Key takeaways {#key-takeaways}

- A reducer gathers every way a piece of state can change into one pure, testable function.
- Dispatching actions that describe events keeps components focused on what happened, not on how state is updated.
- Purity and immutability are not style rules: React relies on them to replay reducers and to detect changes.
- Choose `useReducer` when state values move together or transitions multiply; stay with `useState` for simple, independent values.
- Shaping state well — one status field, ids instead of copies, derived values computed — prevents more bugs than any amount of careful handler code.
