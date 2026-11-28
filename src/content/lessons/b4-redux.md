---
summary: Redux keeps application state in one store that changes only when you dispatch an action through a pure reducer. You will build the whole loop in plain JavaScript — actions, reducers, store, dispatch, subscribe and selectors — so the library's rules and Redux Toolkit's shortcuts make sense.
difficulty: intermediate
minutes: 50
objectives:
  - Explain Redux's one-way data flow and the three principles behind it
  - Write action objects and action creators with clear, event-style type names
  - Implement pure reducers that update nested state immutably and combine them
  - Build a minimal store with getState, dispatch and subscribe and trace a dispatch through it
  - Write plain and memoised selectors and explain why selector output stability matters
---

## Introduction

Imagine an app where twenty components can change the shopping cart: product cards, the cart drawer, a "buy again" widget, a coupon form, a websocket that syncs another tab. One day a customer reports that the cart total is wrong. Which of the twenty changed it, in what order, and with what data? If each component mutates a shared object directly, there is no way to know.

**Redux** is a pattern and a small library that answers that question by construction. All shared state lives in one object, the **store**. The only way to change it is to **dispatch** an **action** — a plain object describing what happened, such as `{ type: 'cart/itemAdded', payload: { id: 7 } }`. A pure function called a **reducer** takes the current state and the action and returns the next state. Because every change passes through this one funnel, you can log it, replay it, inspect it in DevTools, and test it with plain function calls.

This lesson teaches Redux's core in plain JavaScript, by building a working store from scratch. You will rarely write Redux this way in production — modern code uses [[b4-redux-toolkit]], which generates most of this for you — but Toolkit's APIs only make sense once you understand the loop they automate. Whether you should use Redux at all is a separate question covered in [[b4-state-management-tradeoffs]].

## Before you start

- **Pure functions** — same inputs give the same output, with no side effects. See [[b1-pure-functions]].
- **Immutable updates** — copying objects and arrays with spread instead of mutating them. See [[b4-state-immutability]] and [[b4-update-state-objects]].
- **`useReducer`** — reducers and `dispatch` inside one component; Redux applies the same idea app-wide. See [[b4-usereducer]].
- **Kinds of state** — Redux is for global client state. See [[b4-state-kinds]].

## The intuition

Think of a bank account. You never walk into the vault and change the number in the ledger yourself. You fill in a slip — "deposit 50", "withdraw 20" — and hand it to a clerk. The clerk applies the bank's rules to the current balance and writes the new balance in the ledger. Every slip is kept, so an auditor can replay the day and see exactly how the balance got where it is.

In Redux the slip is the **action**, the clerk with the rules is the **reducer**, the ledger is the **store**, and handing in the slip is **dispatch**. Components that display the balance are notified after each change and read the part they care about with a **selector**. The analogy holds well, with one caveat: a real clerk might phone someone or wait for approval, while a reducer must do nothing but compute the new balance. Anything slow or side-effectful happens outside the reducer, in middleware (see [[b4-redux-middleware]]).

## Redux Architecture {#b4-redux-architecture}

**Redux architecture** is the arrangement of a single store, actions, reducers and subscribers into a strict one-way loop. Data always flows the same direction: the UI dispatches an action, the store runs the reducer, the store notifies subscribers, and the UI re-reads state and re-renders.

```mermaid title="The Redux data flow"
flowchart LR
  UI["UI event: user clicks Add"] --> D["dispatch(action)"]
  D --> R["reducer(state, action)"]
  R --> S["store saves new state"]
  S --> N["notify subscribers"]
  N --> V["components run selectors and re-render"]
  V --> UI
```

Redux's documentation describes three principles that make this loop trustworthy.

**1. A single source of truth.** All global state for the app is one object tree inside one store. There is no question about where the cart lives or which copy is current. Serialising the whole app state — to debug, to save, or to hydrate a server-rendered page — is one `JSON.stringify` away.

**2. State is read-only.** Nothing writes to the state directly. The only way to request a change is to dispatch an action. Because actions are plain objects, they can be logged, sent over a network, stored and replayed. Changes are centralised and happen one at a time in a strict order, so there are no subtle races between two components editing the same object.

**3. Changes are made with pure functions.** Reducers take the previous state and an action and return the next state, without mutating the previous one and without side effects. Purity is what makes replay and time-travel debugging possible: running the same actions from the same starting state always produces the same result.

Why is one-way flow worth the ceremony? Compare it with **two-way binding**, where views can write to models and models can update views. With two components and one model that is fine. With fifty components and a dozen models, a change in one place can cascade unpredictably. Redux trades some directness for **predictability**: to understand any state, you read the reducer; to understand any change, you look at the action log.

Here is how the pieces map to code, previewing the sections that follow:

| Piece | What it is | Example |
|---|---|---|
| State | Plain object tree | `{ todos: [...], filter: 'all' }` |
| Action | Plain object with a `type` | `{ type: 'todos/added', payload: {...} }` |
| Action creator | Function that returns an action | `todoAdded(text)` |
| Reducer | `(state, action) => newState`, pure | `todosReducer` |
| Store | Holds state; `getState`, `dispatch`, `subscribe` | `createStore(rootReducer)` |
| Selector | `(state) => derived value` | `selectVisibleTodos(state)` |
| Middleware | Wraps `dispatch` for side effects | logger, thunk |

The React binding, `react-redux`, connects this loop to components: `<Provider store>` makes the store available, `useSelector` subscribes a component to part of the state, and `useDispatch` returns `dispatch`. Those hooks are covered in [[b4-use-selector]] and [[b4-use-dispatch]].

## Actions {#b4-redux-actions}

An **action** is a plain JavaScript object that describes something that happened in the app. It must have a `type` field, a string naming the event. Any other data the reducer needs goes in additional fields, conventionally a single field called `payload`.

```js title="actions.js"
const added = { type: 'todos/added', payload: { id: 1, text: 'Learn Redux' } };
const toggled = { type: 'todos/toggled', payload: 1 };
const filterChanged = { type: 'filters/statusChanged', payload: 'completed' };

console.log(added.type, added.payload.text);
console.log(JSON.stringify([toggled, filterChanged]));
```

```output
todos/added Learn Redux
[{"type":"todos/toggled","payload":1},{"type":"filters/statusChanged","payload":"completed"}]
```

The second line shows why actions must be plain, serialisable data: they can be turned into JSON, logged, stored and replayed. That is what lets Redux DevTools show a history of every action ([[b4-redux-devtools]]). Putting functions, class instances, Promises or DOM events inside an action breaks that.

### Naming: events, not setters

The Redux style guide recommends naming actions as **events that happened**, in the form `domain/eventName`: `todos/added`, `cart/checkoutStarted`, `auth/loggedOut`. Compare that with setter-style names like `SET_TODOS` or `SET_LOADING_TRUE`.

The difference is more than style. An event name describes *what the user or system did*, and lets the reducer — or several reducers — decide what that means. When the user logs out, an `auth/loggedOut` action can be handled by the auth reducer (clear the user), the cart reducer (empty the cart) and the preferences reducer (reset to defaults). With setters, the logout button would have to dispatch `SET_USER(null)`, `SET_CART([])` and `SET_PREFS(defaults)`, and every new feature that cares about logout would mean editing the button. Event-style actions keep the knowledge of consequences in the reducers, where state logic belongs, and give a far more readable action log.

### Action creators

An **action creator** is a function that builds an action. It avoids repeating object literals and keeps the action's shape in one place:

```js title="action-creators.js"
let nextTodoId = 1;

function todoAdded(text) {
  // The creator, not the reducer, generates the id: reducers must stay pure.
  return { type: 'todos/added', payload: { id: nextTodoId++, text } };
}

const todoToggled = (id) => ({ type: 'todos/toggled', payload: id });

console.log(todoAdded('Write tests'));
console.log(todoAdded('Ship'));
console.log(todoToggled(2));
```

```output
{ type: 'todos/added', payload: { id: 1, text: 'Write tests' } }
{ type: 'todos/added', payload: { id: 2, text: 'Ship' } }
{ type: 'todos/toggled', payload: 2 }
```

Notice where the id is generated. A reducer must not produce random or incrementing values, because replaying the same actions must give the same state. So anything non-deterministic — ids, timestamps — is computed when the action is created and carried in the payload.

In Redux Toolkit, `createSlice` generates action creators and type strings automatically from your reducer names, so you will rarely write these by hand. See [[b4-redux-slices]].

> [!TIP] What goes in an action
> Put in the minimum information needed to describe the event — an id rather than the whole object when the reducer can look it up. But do include values that cannot be recomputed later, like a generated id or the time the event happened.

## Reducers {#b4-redux-reducers}

A **reducer** is a function `(state, action) => newState` that decides how the state changes in response to an action. The name comes from `Array.prototype.reduce`: just as `reduce` folds a list of values into one result, a Redux reducer folds a sequence of actions into the current state.

Reducers follow three strict rules:

1. **Compute the new state only from `state` and `action`.** No reading global variables, `Date.now()`, `Math.random()` or the network.
2. **Never mutate the existing state.** Return new objects and arrays for anything that changed. Leave unchanged parts as the same references.
3. **No side effects.** No API calls, timers, logging to servers or dispatching other actions.

Here is a reducer for a todo list, followed by a demonstration that it behaves like `reduce`:

```js title="todos-reducer.js"
const initialState = { items: [], filter: 'all' };

function todosReducer(state = initialState, action) {
  switch (action.type) {
    case 'todos/added':
      return {
        ...state,
        items: [...state.items, { ...action.payload, done: false }],
      };
    case 'todos/toggled':
      return {
        ...state,
        items: state.items.map((t) =>
          t.id === action.payload ? { ...t, done: !t.done } : t,
        ),
      };
    case 'filters/statusChanged':
      return { ...state, filter: action.payload };
    default:
      // Unknown actions must return the current state unchanged.
      return state;
  }
}

const actions = [
  { type: 'todos/added', payload: { id: 1, text: 'Learn Redux' } },
  { type: 'todos/added', payload: { id: 2, text: 'Build app' } },
  { type: 'todos/toggled', payload: 1 },
  { type: 'filters/statusChanged', payload: 'done' },
];

// Folding a list of actions into a state, exactly like Array.reduce.
const finalState = actions.reduce(todosReducer, undefined);
console.log(JSON.stringify(finalState));

const s1 = todosReducer(undefined, { type: '@@init' });
const s2 = todosReducer(s1, { type: 'something/else' });
console.log('unknown action returns same object:', s1 === s2);

const s3 = todosReducer(finalState, { type: 'filters/statusChanged', payload: 'all' });
console.log('items array reused:', s3.items === finalState.items);
console.log('state object replaced:', s3 !== finalState);
```

```output
{"items":[{"id":1,"text":"Learn Redux","done":true},{"id":2,"text":"Build app","done":false}],"filter":"done"}
unknown action returns same object: true
items array reused: true
state object replaced: true
```

Read the output carefully, because it shows the three properties every reducer must have.

The first line shows **replay**: feeding a list of actions to `reduce` reproduces the state. This is literally how DevTools time travel works.

The second line shows that the reducer returns **the same object for an action it does not handle**. Every action is sent to every reducer in the app, so most calls are for actions a given reducer ignores. Returning the same reference tells everyone "nothing changed here", which lets subscribers and selectors skip work.

The last two lines show **structural sharing**. Changing the filter created a new top-level object, but `items` is the same array as before. Only the path to the change is copied. This is what makes immutable updates cheap — you do not deep-clone the whole state — and it is what lets selectors detect changes with a fast `===` check.

### Why not just mutate?

If a reducer did `state.items.push(todo); return state;`, the returned object would be the same reference as before. Every equality check — in `useSelector`, in memoised selectors, in `React.memo` — would conclude nothing changed, and the UI would not update. Time travel would also break, because past states would have been edited in place. Immutability is not a stylistic preference in Redux; the whole change-detection system depends on it. (Redux Toolkit lets you *write* `state.items.push(todo)` inside `createSlice` because Immer turns it into an immutable update for you. See [[b4-redux-slices]].)

### Splitting and combining reducers

One giant reducer for the whole app would be unmanageable. Instead each **slice** of state gets its own reducer, and a root reducer delegates to them. Redux's `combineReducers` does this; the logic is short enough to write yourself:

```js title="combine-reducers.js"
function combineReducers(reducers) {
  return function rootReducer(state = {}, action) {
    const next = {};
    let changed = false;
    for (const key of Object.keys(reducers)) {
      next[key] = reducers[key](state[key], action);
      if (next[key] !== state[key]) changed = true;
    }
    // Keep the old root object if no slice changed.
    return changed ? next : state;
  };
}

const counter = (state = 0, action) => (action.type === 'counter/incremented' ? state + 1 : state);
const user = (state = null, action) => {
  if (action.type === 'auth/loggedIn') return action.payload;
  if (action.type === 'auth/loggedOut') return null;
  return state;
};

const root = combineReducers({ counter, user });
let state = root(undefined, { type: '@@init' });
console.log(state);
state = root(state, { type: 'counter/incremented' });
state = root(state, { type: 'auth/loggedIn', payload: { name: 'Ada' } });
console.log(state);
const same = root(state, { type: 'unrelated' });
console.log(same === state);
```

```output
{ counter: 0, user: null }
{ counter: 1, user: { name: 'Ada' } }
true
```

Each slice reducer only sees and returns its own part of the state (`state.counter` or `state.user`). The root reducer passes every action to every slice, which is how `auth/loggedOut` can be handled by several slices at once.

## Store & Dispatch {#b4-redux-store}

The **store** is the object that holds the current state and runs the loop. It exposes three methods: `getState()` returns the current state, `dispatch(action)` runs the reducer and saves the result, and `subscribe(listener)` registers a function called after every dispatch and returns a function to unsubscribe.

The real Redux `createStore` adds error checks and middleware support, but its core fits in a few lines. Building it removes the mystery:

```js title="mini-redux.js"
function createStore(reducer, preloadedState) {
  let state = preloadedState;
  const listeners = new Set();

  function getState() {
    return state;
  }
  function dispatch(action) {
    state = reducer(state, action);
    listeners.forEach((listener) => listener());
    return action;
  }
  function subscribe(listener) {
    listeners.add(listener);
    return () => listeners.delete(listener);
  }

  // Run the reducer once so each slice can supply its initial state.
  dispatch({ type: '@@init' });
  return { getState, dispatch, subscribe };
}

const initialState = { items: [], filter: 'all' };

function todosReducer(state = initialState, action) {
  switch (action.type) {
    case 'todos/added':
      return {
        ...state,
        items: [...state.items, { id: action.payload.id, text: action.payload.text, done: false }],
      };
    case 'todos/toggled':
      return {
        ...state,
        items: state.items.map((t) => (t.id === action.payload ? { ...t, done: !t.done } : t)),
      };
    case 'filter/changed':
      return { ...state, filter: action.payload };
    default:
      return state;
  }
}

const store = createStore(todosReducer);
const unsubscribe = store.subscribe(() => {
  console.log('state now:', JSON.stringify(store.getState()));
});

const before = store.getState();
store.dispatch({ type: 'todos/added', payload: { id: 1, text: 'Write lesson' } });
store.dispatch({ type: 'todos/toggled', payload: 1 });
store.dispatch({ type: 'unknown/action' });
unsubscribe();
store.dispatch({ type: 'filter/changed', payload: 'done' });
console.log('before unchanged:', JSON.stringify(before));
console.log('final filter:', store.getState().filter);
```

```output
state now: {"items":[{"id":1,"text":"Write lesson","done":false}],"filter":"all"}
state now: {"items":[{"id":1,"text":"Write lesson","done":true}],"filter":"all"}
state now: {"items":[{"id":1,"text":"Write lesson","done":true}],"filter":"all"}
before unchanged: {"items":[],"filter":"all"}
final filter: done
```

Trace the run:

1. `createStore` dispatches an internal `@@init` action. The reducer receives `state = undefined`, so its default parameter supplies `initialState`. No listeners exist yet.
2. The listener is subscribed.
3. `todos/added` runs the reducer, which returns a new state with one item; the store saves it and calls the listener, which prints it.
4. `todos/toggled` does the same, flipping `done`.
5. `unknown/action` returns the same state object, but the store **still calls the listener**. Redux's store does not compare states; it notifies on every dispatch. Deciding whether anything relevant changed is the subscriber's job — which is exactly what selectors and `useSelector` do.
6. After `unsubscribe()`, the filter change happens silently.
7. `before` still shows the empty list, proving nothing was mutated: the reducer always produced new objects.

### Dispatch is synchronous

`dispatch` runs the reducer and all listeners before it returns. The line after a dispatch sees the new state. There is no queue and no waiting, which makes Redux easy to reason about. It also means a plain store cannot handle "fetch the data, then update": a reducer cannot await, and an action is a plain object, not a Promise. Async work is added with **middleware**, which wraps `dispatch` — the thunk middleware, for example, lets you dispatch a function that performs the async work and dispatches plain actions when it finishes. See [[b4-redux-middleware]] and [[b4-create-async-thunk]].

### The real API

In the `redux` package, `createStore` still works but is marked deprecated (since Redux 4.2) to steer people toward Redux Toolkit's `configureStore`, which creates the same store with good defaults: combined reducers, thunk middleware, development checks and DevTools. See [[b4-configure-store]]. In a React app, the store is passed once to `<Provider store={store}>`, and components never import it directly; they use `useSelector` and `useDispatch`.

> [!WARNING] Do not dispatch inside a reducer
> A reducer that dispatches would start a new state change in the middle of computing the current one. Redux throws an error ("Reducers may not dispatch actions") if you try. Trigger follow-up actions from middleware or components instead.

## Selectors {#b4-redux-selectors}

A **selector** is a function that takes the whole Redux state and returns a piece of it or a value derived from it: `state => state.todos.items`, or `state => state.todos.items.filter(t => t.done).length`. Selectors are how components read from the store, and they are how Redux avoids storing derived data.

### Why use selectors at all

You could write `store.getState().todos.items` everywhere. Selectors are better for three reasons.

**They encapsulate the state shape.** If `todos.items` later moves to `todos.entities`, you update one selector instead of every component.

**They let you keep state minimal.** Redux state should hold only the essential data; anything computable — counts, filtered lists, totals — should be derived. A selector is where that derivation lives. Storing `doneCount` next to `items` would mean every reducer that changes `items` must remember to update it.

**They decide re-renders.** `useSelector(selector)` runs the selector after every dispatch and re-renders the component only if the result changed by `===`. The selector is therefore your performance boundary: select exactly what the component shows.

### The stability problem

That last point has a trap. Consider:

```js title="unstable-selector.js"
const state = { todos: { items: [{ id: 1, done: true }, { id: 2, done: false }] } };

const selectDone = (s) => s.todos.items.filter((t) => t.done);

console.log(selectDone(state) === selectDone(state));
console.log(selectDone(state));
```

```output
false
[ { id: 1, done: true } ]
```

`filter` always creates a new array, so the selector returns a different reference each call even though the state has not changed. In a component, `useSelector(selectDone)` would re-render after *every* dispatch anywhere in the app, because each run looks like a change. (`react-redux` 9 warns about this in development when the same state gives different results.)

### Memoised selectors

The fix is a **memoised selector**: one that remembers its last input and result, and recomputes only when the input changes. Redux Toolkit re-exports `createSelector` from the Reselect library for this. Its core idea is small enough to build:

```js title="memoised-selector.js"
function createSelector(inputSelector, compute) {
  let lastInput;
  let lastResult;
  let calls = 0;
  const selector = (state) => {
    const input = inputSelector(state);
    if (input !== lastInput) {
      lastInput = input;
      lastResult = compute(input);
      calls += 1;
    }
    return lastResult;
  };
  selector.recomputations = () => calls;
  return selector;
}

const selectItems = (state) => state.items;
const selectDoneCount = createSelector(selectItems, (items) =>
  items.filter((t) => t.done).length,
);

let state = { items: [{ id: 1, done: true }, { id: 2, done: false }], filter: 'all' };
console.log(selectDoneCount(state), selectDoneCount.recomputations());
state = { ...state, filter: 'done' }; // items array is the same reference
console.log(selectDoneCount(state), selectDoneCount.recomputations());
state = { ...state, items: state.items.map((t) => ({ ...t, done: true })) };
console.log(selectDoneCount(state), selectDoneCount.recomputations());
```

```output
1 1
1 1
2 2
```

The first call computes (one recomputation). Changing the filter creates a new state, but `state.items` is the same array — structural sharing from the reducer — so the selector returns its cached result without recomputing. Only when `items` actually changes does it run the filter again. This is the payoff of immutability: a single `!==` check on an input tells the selector whether its expensive work is needed.

The real `createSelector` accepts several input selectors and compares each one:

```js title="reselect-usage.js (needs @reduxjs/toolkit)"
import { createSelector } from '@reduxjs/toolkit';

const selectItems = (state) => state.todos.items;
const selectFilter = (state) => state.todos.filter;

export const selectVisibleTodos = createSelector([selectItems, selectFilter], (items, filter) =>
  filter === 'all' ? items : items.filter((t) => (filter === 'done' ? t.done : !t.done)),
);
```

This block imports a package the in-page runner does not provide. The output function runs only when `items` or `filter` changes; otherwise every component gets the same array reference and skips re-rendering.

### When to memoise

Memoise when a selector **creates new objects or arrays** (`map`, `filter`, object literals) or does **expensive work**. A selector that returns an existing value — `state => state.todos.filter` or `state => state.user.name` — is already stable and needs no memoisation. A memoised selector with a cache size of one also needs care when it takes arguments (such as an id) and is shared by many components: each call with a different id evicts the cache. The usual answer is to create one selector instance per component (for example inside `useMemo`). Naming selectors `selectSomething` and colocating them with their slice is the common convention.

## How it works internally

Put all the pieces together and follow one click in a React app using `react-redux`:

1. The user clicks "Mark done". The handler calls `dispatch(todoToggled(3))`.
2. If middleware is installed, the action passes through each middleware first (logging, thunks).
3. The store calls the root reducer with the current state and the action. The root reducer calls each slice reducer; only the todos reducer returns a new object, the rest return their existing state.
4. The store saves the new root state and calls every subscriber.
5. `react-redux` has subscribed once to the store. On notification, it lets each mounted `useSelector` re-run its selector against the new state (via React's `useSyncExternalStore`). Each result is compared with the previous one.
6. Components whose selected values changed are scheduled to re-render; React batches those renders into one pass.

The cost of a dispatch is therefore: one reducer pass (cheap, mostly returning existing references), one selector run per subscribed component (cheap if selectors are simple or memoised), and re-renders only where data changed.

## In real systems

New Redux code should be written with Redux Toolkit, which wraps every concept in this lesson: `createSlice` generates actions and reducers, `configureStore` builds the store, `createSelector` is re-exported, and RTK Query handles server data. Classic Redux — `switch` reducers, `SCREAMING_CASE` constants, hand-written action creators, `connect()` — still appears in older codebases, and understanding it is necessary to maintain or migrate them.

Teams that use Redux well keep the store for global client state, put server data in RTK Query or another cache, name actions as events, keep reducers pure, and put derivations in memoised selectors. Teams that struggle usually store everything, including form drafts and API responses, and write setter-style actions that turn the store into a global variable with extra steps.

## Trade-offs and alternatives

| Strength | Cost |
|---|---|
| Every change is an explicit, logged action | More code than calling a setter |
| Pure reducers are trivial to test and replay | Async logic must go in middleware |
| Selectors give precise re-render control | Unstable selectors cause wide re-renders |
| One store, one shape, strong conventions | Global by nature; easy to over-use |
| Mature tooling and ecosystem | Concepts to learn before being productive |

Alternatives: `useReducer` with context gives the same action/reducer model scoped to a subtree, without a dependency ([[b4-context-reducer]]). Zustand gives selector-based subscriptions with far less structure ([[b4-zustand]]). Server-state libraries replace the large share of Redux code that used to cache API data.

## Common mistakes

**Mutating state in a reducer.** `state.items.push(x); return state;` returns the same reference, so the UI does not update and time travel breaks. Return new objects (or use Toolkit's Immer-powered reducers).

**Side effects in reducers.** Fetching, `Date.now()` or `Math.random()` in a reducer makes replay non-deterministic. Compute such values in the action creator or middleware.

**Forgetting the default case.** A reducer without `default: return state` returns `undefined` for unknown actions and wipes its slice.

**Storing derived data.** A `total` field next to `items` drifts out of sync. Derive it in a selector.

**Selectors that allocate on every call.** `useSelector(s => s.items.filter(...))` re-renders on every dispatch. Memoise with `createSelector`.

**Non-serialisable values in state or actions.** Promises, class instances, `Date` objects and functions break DevTools and persistence. Store ids, ISO strings and plain data.

## Interview perspective

**"Explain Redux's data flow."** UI dispatches an action; the store runs the root reducer with current state and action; the reducer returns new state; the store notifies subscribers; components re-run selectors and re-render if their selection changed. Stress one-way flow, single store and pure reducers.

**"Why must reducers be pure and immutable?"** Predictability, replay and time-travel debugging, and change detection by reference equality. Show the bug: mutating and returning the same object means `useSelector` sees no change.

**"Why are selectors useful, and when do you memoise them?"** Encapsulate state shape, derive data instead of storing it, and control re-renders. Memoise when they return new objects or do expensive work.

**"Implement a minimal Redux store."** Be ready to write `createStore` with `getState`, `dispatch`, `subscribe` and an init dispatch, as above. A follow-up is `combineReducers` or a logging middleware.

## Practice

1. Add a `todos/removed` case and a `todos/allCompleted` case to the reducer. Verify with `reduce` that replaying actions gives the expected state.
2. Extend the mini store so `subscribe` listeners added during a dispatch are not called until the next dispatch (the real Redux behaves this way).
3. Write `selectRemainingCount` as a memoised selector and prove with a counter that changing the filter does not recompute it.
4. Rewrite three setter-style actions from an app you know (`SET_USER`, `SET_LOADING`, `SET_CART`) as event-style actions, and say which reducers would handle each.

```quiz
Q: A reducer handles `todos/added` with `state.items.push(todo); return state;`. What happens in a React app using `useSelector`?
- [ ] It works, because the array now contains the new todo
- [x] Components may not re-render, because the returned state is the same reference and selectors see no change
- [ ] Redux automatically copies the state, so it works but is slower
- [ ] The store throws an error on every mutating reducer
> Change detection in Redux is by reference. Returning the mutated original means `state.items` is still the same array, so `useSelector` compares equal and skips the re-render. Plain Redux does not copy or reject mutations; Redux Toolkit adds a development check that detects them.
```

```quiz
Q: Why should action types describe events (`auth/loggedOut`) rather than setters (`SET_USER`)?
- [ ] Redux rejects type strings in capital letters
- [x] Several reducers can respond to one event, keeping the consequences of an event in the reducers instead of in the component
- [ ] Event names make reducers run faster
- [ ] Setter actions cannot carry a payload
> One `auth/loggedOut` action can clear the user, empty the cart and reset preferences, each in its own reducer. With setters the component must dispatch every consequence itself and be edited whenever a new consequence is added. Naming has no effect on speed or payloads.
```

```quiz
Q: A memoised selector derives `doneCount` from `state.items`. The user changes the filter, which replaces the root state object but not `items`. What does the selector do?
- [ ] Recomputes, because the state object changed
- [x] Returns the cached count, because its input `state.items` is the same reference
- [ ] Throws, because the input changed shape
- [ ] Returns `undefined` until `items` changes
> A memoised selector compares its *inputs*, not the whole state. Reducers share unchanged branches, so `state.items` is the same array and the cached result is returned without running the filter again.
```

## Quick revision {#quick-revision}

- **Redux:** one store, state changed only by dispatching actions through pure reducers; one-way flow.
- **Three principles:** single source of truth; state is read-only (change via actions); changes by pure functions.
- **Action:** plain serialisable object with `type` (convention `domain/eventName`) and optional `payload`. Name events, not setters. Action creators build actions and hold non-deterministic values (ids, timestamps).
- **Reducer:** `(state, action) => newState`; default parameter gives initial state; return the same state for unknown actions; never mutate; no side effects. Structural sharing copies only the changed path.
- **combineReducers:** each key's reducer gets its own slice; every action goes to every slice.
- **Store:** `getState`, `dispatch` (synchronous; runs reducer then notifies all listeners on every dispatch), `subscribe` (returns unsubscribe). Async needs middleware. Use `configureStore` from RTK in new code.
- **Selectors:** `state => value`; encapsulate shape, derive data, decide re-renders by `===`. Memoise with `createSelector` when returning new arrays/objects or doing heavy work.

## Key takeaways {#key-takeaways}

- Redux makes state changes predictable by forcing every change through a dispatched action and a pure reducer.
- Actions are serialisable descriptions of events; naming them as events lets multiple reducers react.
- Reducers must return new objects for changed data and the same references for unchanged data; Redux's change detection depends on it.
- The store notifies subscribers on every dispatch; selectors decide which components actually re-render.
- Memoised selectors use reference checks on their inputs to skip recomputation, which only works because reducers update immutably.
- Modern Redux code is written with Redux Toolkit, which automates this loop without changing its rules.
