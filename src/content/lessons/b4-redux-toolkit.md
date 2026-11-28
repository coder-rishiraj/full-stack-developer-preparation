---
summary: Redux Toolkit is the official, modern way to write Redux. You will learn how slices generate actions and reducers, how configureStore sets up a store with safe defaults, how components read and update it with useSelector and useDispatch, how createAsyncThunk and middleware handle async work, and how Redux DevTools lets you inspect every change.
difficulty: intermediate
minutes: 60
objectives:
  - Write a slice with createSlice and explain how Immer turns "mutating" code into immutable updates
  - Configure a store with configureStore and describe the middleware and checks it adds by default
  - Connect components with useSelector and useDispatch, including typed hooks in TypeScript
  - Implement async requests with createAsyncThunk and handle pending, fulfilled and rejected actions
  - Explain how Redux middleware wraps dispatch and write a simple logging middleware
  - Debug state changes with Redux DevTools using the action log, diffs and time travel
---

## Introduction

Classic Redux has a reputation for boilerplate. To add one feature you wrote action type constants, action creator functions, a `switch` reducer full of spread operators, a store setup that combined reducers and applied middleware by hand, and then wired components up with `connect`. Every step was simple, but there were many of them, and each was a place for typos and accidental mutations.

**Redux Toolkit** (RTK, package `@reduxjs/toolkit`) is the Redux team's answer. It keeps every rule from [[b4-redux]] — one store, plain actions, pure reducers, selectors — and automates the repetitive parts. `createSlice` writes actions and reducers from one object. `configureStore` builds the store with sensible middleware and development checks. `createAsyncThunk` standardises the request lifecycle. The Redux docs describe RTK as the standard way to write Redux logic today, and the plain `createStore` is marked deprecated to point people to it.

Together with the React bindings in `react-redux` (`Provider`, `useSelector`, `useDispatch`), RTK is what you will meet in modern Redux codebases. This lesson covers RTK 2.x and react-redux 9.x, which target React 18 and 19.

> [!NOTE] About running these examples
> Redux Toolkit and react-redux are not among the packages the in-page runner provides, so code that imports them is shown for reading. The plain-JavaScript examples (like the middleware demo) run as shown. To try the RTK code, install `@reduxjs/toolkit` and `react-redux` in a local project.

## Before you start

- **Redux fundamentals** — actions, reducers, store, dispatch and selectors. See [[b4-redux]]; this lesson builds directly on it.
- **Immutable updates** — why reducers must not mutate. See [[b4-state-immutability]].
- **Promises and async/await** — for async thunks. See [[b4-async-rendering-model]].
- **When to use a global store** — see [[b4-state-management-tradeoffs]].

## The intuition

If classic Redux is filling in paperwork by hand, Redux Toolkit is a well-designed form with the boilerplate pre-printed. You still submit the same kind of request (an action), it is still processed by the same rules (a reducer), and it still goes in the same ledger (the store). The form just fills in the type code, checks your arithmetic, and warns you when you write in the wrong box. You keep all of Redux's guarantees, with far less to write and fewer ways to get it wrong.

## The pieces at a glance

| RTK / react-redux API | Replaces in classic Redux | Section |
|---|---|---|
| `createSlice` | Action types, action creators, `switch` reducer | [[b4-redux-slices]] |
| `configureStore` | `createStore` + `combineReducers` + `applyMiddleware` + DevTools setup | [[b4-configure-store]] |
| `useSelector` | `connect(mapStateToProps)` | [[b4-use-selector]] |
| `useDispatch` | `connect(mapDispatchToProps)` | [[b4-use-dispatch]] |
| `createAsyncThunk` | Hand-written thunks with three action types each | [[b4-create-async-thunk]] |
| Middleware (thunk built in) | Manual `applyMiddleware` | [[b4-redux-middleware]] |
| DevTools (on by default) | Manual `composeEnhancers` | [[b4-redux-devtools]] |

## Slices {#b4-redux-slices}

A **slice** is the Redux logic for one feature or domain of your state — its initial state, its reducers and its actions — defined together in one place. RTK's `createSlice` takes a name, an initial state and an object of reducer functions, and generates the matching action creators and a single reducer for you.

Here is a complete cart slice:

```ts title="cartSlice.ts (needs @reduxjs/toolkit)"
import { createSlice, type PayloadAction } from '@reduxjs/toolkit';

type CartItem = { id: number; name: string; quantity: number };
type CartState = { items: CartItem[]; coupon: string | null };

const initialState: CartState = { items: [], coupon: null };

const cartSlice = createSlice({
  name: 'cart',
  initialState,
  reducers: {
    itemAdded(state, action: PayloadAction<{ id: number; name: string }>) {
      const existing = state.items.find((i) => i.id === action.payload.id);
      // Looks like mutation; Immer turns it into an immutable update.
      if (existing) existing.quantity += 1;
      else state.items.push({ ...action.payload, quantity: 1 });
    },
    itemRemoved(state, action: PayloadAction<number>) {
      state.items = state.items.filter((i) => i.id !== action.payload);
    },
    couponApplied(state, action: PayloadAction<string>) {
      state.coupon = action.payload;
    },
    cartCleared() {
      // Returning a value replaces the state entirely.
      return initialState;
    },
  },
  selectors: {
    selectItemCount: (cart) => cart.items.reduce((n, i) => n + i.quantity, 0),
  },
});

export const { itemAdded, itemRemoved, couponApplied, cartCleared } = cartSlice.actions;
export const { selectItemCount } = cartSlice.selectors;
export default cartSlice.reducer;
```

From this one call, RTK generates:

- **Action creators** named after each reducer: `itemAdded({ id: 7, name: 'Mug' })` returns `{ type: 'cart/itemAdded', payload: { id: 7, name: 'Mug' } }`. The type string is `name` + `/` + reducer key, which matches the `domain/eventName` convention from [[b4-redux-actions]].
- **A reducer** (`cartSlice.reducer`) that looks at `action.type` and calls the matching case function — the `switch` statement you no longer write.
- **Selectors** (RTK 2.0 and later) from the optional `selectors` field. They receive the slice's own state; when used through `cartSlice.selectors` they are wrapped to accept the root state, assuming the slice is mounted under its `name` (`state.cart`).

Every action creator also has a `.type` property and a `.match(action)` method, which middleware and tests use to recognise actions without string comparisons.

### Immer: "mutating" code that is actually immutable

The reducer bodies above look like they break Redux's most important rule. `existing.quantity += 1` and `state.items.push(...)` are mutations. They are safe because `createSlice` runs every case reducer through **Immer**.

Immer passes your function a **draft**: a proxy that records every change you make to it. When your function finishes, Immer builds a new, immutable state from the original plus the recorded changes, copying only the objects along changed paths and reusing everything else (structural sharing). The result is exactly what you would have written by hand with spreads:

```js title="what-immer-produces.js"
// Hand-written equivalent of `existing.quantity += 1` for item id 2.
const state = {
  items: [{ id: 1, quantity: 1 }, { id: 2, quantity: 3 }],
  coupon: null,
};

const next = {
  ...state,
  items: state.items.map((i) => (i.id === 2 ? { ...i, quantity: i.quantity + 1 } : i)),
};

console.log(next.items[1].quantity, state.items[1].quantity);
console.log('unchanged item reused:', next.items[0] === state.items[0]);
console.log('changed item copied:', next.items[1] !== state.items[1]);
```

```output
4 3
unchanged item reused: true
changed item copied: true
```

Immer generates the same result — new root, new `items` array, new object for item 2, the original item 1 reused — from one line of draft code. For deeply nested state this removes most of the spread noise and the bugs that come with it.

Immer imposes two rules you must follow:

1. **Either mutate the draft or return a new value, never both.** Returning the draft itself after mutating it is allowed, but `state.coupon = 'X'; return { ...state }` mixes the two and Immer throws. To replace state wholesale, as in `cartCleared`, return a new value without touching the draft.
2. **Arrow functions that return an assignment return a value.** `couponApplied: (state, action) => state.coupon = action.payload` returns the string, which Immer treats as a replacement state. Use braces: `(state, action) => { state.coupon = action.payload; }`.

The mutation syntax works only inside `createSlice` and `createReducer`. Anywhere else — a component, a plain selector — mutating Redux state is still a bug.

### Responding to other actions: extraReducers

A slice's `reducers` define the actions it *owns*. A slice often also needs to respond to actions defined elsewhere — another slice's `auth/loggedOut`, or the lifecycle actions of an async thunk. Those go in `extraReducers`, which uses a **builder callback**:

```ts title="extraReducers.ts (needs @reduxjs/toolkit)"
import { createSlice } from '@reduxjs/toolkit';
import { loggedOut } from './authSlice';

const cartSlice = createSlice({
  name: 'cart',
  initialState: { items: [] as { id: number }[] },
  reducers: {},
  extraReducers: (builder) => {
    // Logging out empties the cart; the auth slice does not need to know.
    builder.addCase(loggedOut, () => ({ items: [] }));
  },
});
```

`extraReducers` does not generate action creators, because the actions already exist. In RTK 2.0 the builder callback is the only accepted form; the older object syntax (`extraReducers: { [loggedOut]: ... }`) was removed.

## configureStore {#b4-configure-store}

**`configureStore`** creates a Redux store with good defaults in one call. It combines your slice reducers, adds the thunk middleware, adds development-only checks that catch common mistakes, and connects the Redux DevTools browser extension — four things classic Redux required you to set up by hand.

```ts title="store.ts (needs @reduxjs/toolkit)"
import { configureStore } from '@reduxjs/toolkit';
import cartReducer from './cartSlice';
import authReducer from './authSlice';

export const store = configureStore({
  reducer: {
    cart: cartReducer, // state.cart
    auth: authReducer, // state.auth
  },
});

// Types inferred from the store itself, so they never drift from the reducers.
export type RootState = ReturnType<typeof store.getState>;
export type AppDispatch = typeof store.dispatch;
```

Passing an object as `reducer` makes `configureStore` call `combineReducers` for you; the keys become the top-level state keys. You can also pass a single root reducer function.

### What you get by default

`configureStore` calls `getDefaultMiddleware()` unless you override it. In RTK 2.x that gives:

| Default | Environment | What it does |
|---|---|---|
| Thunk middleware | Always | Lets you dispatch functions for async logic (see [[b4-create-async-thunk]]) |
| Immutability check | Development only | Detects state mutated outside a reducer, or between dispatches, and throws |
| Serializability check | Development only | Warns when non-serialisable values (Promises, class instances, functions) appear in state or actions |
| Action creator check | Development only | Warns if you dispatch an action creator itself (`dispatch(itemAdded)`) instead of calling it |
| DevTools connection | When the extension is installed (`devTools: true` by default) | Sends every action and state to Redux DevTools |

The development checks are the quiet win. The immutability check turns the classic "UI does not update" bug into an immediate error pointing at the mutation. The serializability check catches the `Date` object or Promise you accidentally stored, which would break DevTools and persistence. Both are skipped in production builds for speed.

### Customising

Every default can be adjusted. Adding a middleware uses the callback form, which receives `getDefaultMiddleware` so you keep the defaults:

```ts title="store-custom.ts (needs @reduxjs/toolkit)"
import { configureStore } from '@reduxjs/toolkit';
import rootReducer from './rootReducer';
import { analyticsMiddleware } from './analytics';

export const store = configureStore({
  reducer: rootReducer,
  middleware: (getDefaultMiddleware) =>
    getDefaultMiddleware({
      // Allow a known non-serialisable action without disabling the check.
      serializableCheck: { ignoredActions: ['upload/fileSelected'] },
    }).concat(analyticsMiddleware),
  devTools: process.env.NODE_ENV !== 'production',
  preloadedState: undefined, // e.g. state serialised by the server
});
```

In RTK 2.x the `middleware` option must be a callback; passing a plain array replaces the defaults and is rejected by the types. Avoid turning the checks off entirely: if a value trips the serializability check, the better fix is usually to store a plain representation (an id, an ISO date string).

Finally, give the store to React once, at the root:

```tsx title="main.tsx (needs react-redux)"
import { createRoot } from 'react-dom/client';
import { Provider } from 'react-redux';
import { store } from './store';
import App from './App';

createRoot(document.getElementById('root')!).render(
  <Provider store={store}>
    <App />
  </Provider>,
);
```

`Provider` puts the store in a React context. Unlike passing state through context, it passes the *store object*, which never changes; components subscribe to it with `useSelector`, so a state change does not re-render the whole tree.

> [!WARNING] Create the store once
> Call `configureStore` at module level or once per request on the server — never inside a component body, where every render would create a fresh, empty store.

## useSelector {#b4-use-selector}

**`useSelector`** is the react-redux hook that reads data from the store and subscribes the component to updates. You pass it a selector function, `state => something`; it returns the selector's result and re-renders the component when that result changes.

```tsx title="CartBadge.tsx (needs react-redux)"
import { useSelector } from 'react-redux';
import type { RootState } from './store';

export function CartBadge() {
  const count = useSelector((state: RootState) =>
    state.cart.items.reduce((n, i) => n + i.quantity, 0),
  );
  return <span aria-label="Items in cart">{count}</span>;
}
```

### When it re-renders

The rules are precise, and they explain almost every `useSelector` performance question:

1. The selector runs when the component renders, and **after every dispatched action**, whatever the action was.
2. After a dispatch, react-redux compares the new result with the previous one using **strict reference equality** (`===`).
3. If they are equal, the component is not re-rendered. If they differ, it is.

So `CartBadge` above re-renders only when the count changes — adding a coupon does not touch it, because the selector still returns the same number. This is how a store with hundreds of subscribed components stays fast: each component only re-renders for the data it shows.

The same rules create the main pitfall. A selector that returns a new object or array on every run looks "changed" after every dispatch:

```tsx title="Pitfall.tsx (needs react-redux)"
// Re-renders after EVERY action in the app: a new object each time.
const { items, coupon } = useSelector((state: RootState) => ({
  items: state.cart.items,
  coupon: state.cart.coupon,
}));

// Fix 1: one useSelector per value. Each returns an existing reference.
const items = useSelector((state: RootState) => state.cart.items);
const coupon = useSelector((state: RootState) => state.cart.coupon);

// Fix 2: compare shallowly (import { shallowEqual } from 'react-redux').
const picked = useSelector(
  (state: RootState) => ({ items: state.cart.items, coupon: state.cart.coupon }),
  shallowEqual,
);
```

These are alternatives shown together, not one program. For derived arrays (`filter`, `map`), use a memoised selector from `createSelector` so the same input returns the same array ([[b4-redux-selectors]]). In development, react-redux 9 runs your selector twice on the first call and warns if the two results differ for the same state, and warns if a selector returns the entire state, catching both mistakes early.

### Guidelines

- **Select the smallest value the component needs.** `state => state.cart.items.length` instead of `state => state.cart` and then `.items.length` in the component.
- **Call `useSelector` several times** rather than returning an object.
- **Define reusable selectors outside the component** (or in the slice's `selectors`) so they are shared and testable.
- **Do not select the whole state** (`state => state`): the component re-renders on every change.

### Typed hooks

In TypeScript, annotating `state: RootState` in every selector is tedious. react-redux 9.1 added `.withTypes()` to create pre-typed hooks once:

```ts title="hooks.ts (needs react-redux)"
import { useDispatch, useSelector } from 'react-redux';
import type { AppDispatch, RootState } from './store';

export const useAppSelector = useSelector.withTypes<RootState>();
export const useAppDispatch = useDispatch.withTypes<AppDispatch>();
```

Components then import `useAppSelector` and get `state` typed automatically. (Older code does the same with `const useAppSelector: TypedUseSelectorHook<RootState> = useSelector`.)

## useDispatch {#b4-use-dispatch}

**`useDispatch`** returns the store's `dispatch` function so a component can send actions. It is the write half of the react-redux pair: `useSelector` reads, `useDispatch` writes.

```tsx title="AddToCartButton.tsx (needs react-redux)"
import { useAppDispatch } from './hooks';
import { itemAdded } from './cartSlice';

export function AddToCartButton({ id, name }: { id: number; name: string }) {
  const dispatch = useAppDispatch();
  return <button onClick={() => dispatch(itemAdded({ id, name }))}>Add to cart</button>;
}
```

The component calls the generated action creator to build the action and passes it to `dispatch`. Notice what the component does *not* do: it does not read cart state, does not compute the new cart, and does not know which reducers react. It reports an event; the slice decides the consequence.

Three properties are worth knowing:

**`dispatch` is stable.** It is the same function as `store.dispatch` and does not change between renders while the store is the same. You can safely list it in effect dependencies or pass it to memoised children without causing re-renders. A component that only uses `useDispatch` (and no `useSelector`) never re-renders because of store changes.

**`dispatch` is synchronous for plain actions.** By the time `dispatch(itemAdded(...))` returns, the reducer has run and subscribers have been notified. (React may still batch the resulting re-renders.)

**With middleware, `dispatch` can return other things.** When you dispatch a thunk, `dispatch` returns whatever the thunk returns — for `createAsyncThunk`, a Promise. That is why `AppDispatch` must be typed from the store (`typeof store.dispatch`): the plain `Dispatch` type does not know about thunks and would reject `dispatch(fetchProducts())`.

A common anti-pattern is dispatching several setter-style actions from one handler (`dispatch(setLoading(true)); dispatch(setUser(u)); dispatch(setLoading(false))`). Each is a separate reducer pass and DevTools entry, and the component encodes logic the reducers should own. Prefer one event-style action that several reducers handle.

## createAsyncThunk {#b4-create-async-thunk}

**`createAsyncThunk`** generates the action types, action creators and thunk function for one asynchronous operation, such as fetching data. You give it a type prefix and an async function; it dispatches a **pending** action when the work starts, then a **fulfilled** action with the result or a **rejected** action with the error.

First, what a **thunk** is. Reducers must be pure and synchronous, and actions must be plain objects, so neither can fetch data. The thunk middleware (included by `configureStore`) adds an exception: if you dispatch a *function*, the middleware calls it with `dispatch` and `getState` instead of sending it to the reducers. That function can do async work and dispatch plain actions as things happen. Writing such a function for every request — with three action types and the same try/catch — is repetitive. `createAsyncThunk` writes it for you.

```ts title="productsSlice.ts (needs @reduxjs/toolkit)"
import { createAsyncThunk, createSlice } from '@reduxjs/toolkit';

type Product = { id: number; title: string };
type ProductsState = {
  items: Product[];
  status: 'idle' | 'loading' | 'succeeded' | 'failed';
  error: string | null;
};

export const fetchProducts = createAsyncThunk(
  'products/fetch',
  async (category: string, { signal, rejectWithValue }) => {
    const res = await fetch(`/api/products?category=${encodeURIComponent(category)}`, { signal });
    if (!res.ok) return rejectWithValue(`Server responded ${res.status}`);
    return (await res.json()) as Product[];
  },
  {
    // Skip the request if one is already in flight.
    condition: (_category, { getState }) =>
      (getState() as { products: ProductsState }).products.status !== 'loading',
  },
);

const initialState: ProductsState = { items: [], status: 'idle', error: null };

const productsSlice = createSlice({
  name: 'products',
  initialState,
  reducers: {},
  extraReducers: (builder) => {
    builder
      .addCase(fetchProducts.pending, (state) => {
        state.status = 'loading';
        state.error = null;
      })
      .addCase(fetchProducts.fulfilled, (state, action) => {
        state.status = 'succeeded';
        state.items = action.payload;
      })
      .addCase(fetchProducts.rejected, (state, action) => {
        state.status = 'failed';
        // rejectWithValue puts our message in payload; thrown errors land in error.
        state.error = (action.payload as string | undefined) ?? action.error.message ?? 'Failed';
      });
  },
});

export default productsSlice.reducer;
```

### The lifecycle

Dispatching `fetchProducts('shoes')` produces this sequence:

```mermaid title="createAsyncThunk lifecycle"
sequenceDiagram
  participant C as Component
  participant T as Thunk
  participant S as Store
  C->>T: dispatch(fetchProducts("shoes"))
  T->>T: condition() returns true
  T->>S: products/fetch/pending
  T->>T: await payloadCreator("shoes")
  alt resolved
    T->>S: products/fetch/fulfilled (payload = products)
  else rejected or rejectWithValue
    T->>S: products/fetch/rejected (error or payload)
  end
  T-->>C: Promise resolves with the final action
```

Each lifecycle action carries `meta.arg` (the argument, `'shoes'`) and `meta.requestId` (a unique id per call), which reducers can use to ignore responses from outdated requests. Your async function — the **payload creator** — receives the argument and a `thunkAPI` object with `dispatch`, `getState`, `signal`, `rejectWithValue` and more.

### Errors: thrown versus rejectWithValue

If the payload creator **throws** (or its Promise rejects), RTK dispatches `rejected` with a serialised version of the error in `action.error` (`message`, `name`, `stack`, `code`). Because errors are serialised to keep actions plain, custom fields are lost. If you need a specific error shape — a validation message from the server — **return `rejectWithValue(value)`**; the rejected action then carries your value in `action.payload`. The slice above handles both.

Note that `fetch` does not reject on HTTP errors like 404 or 500; it resolves with `res.ok === false`. Checking `res.ok` and rejecting explicitly is required, otherwise a server error is recorded as success.

### Using the result in a component

`dispatch(thunk)` returns a Promise that **always resolves** — with the fulfilled or rejected action — so a failed request never causes an unhandled rejection. To use try/catch, call `.unwrap()`, which resolves with the payload or throws the error:

```tsx title="ProductList.tsx (needs react-redux)"
function ProductList({ category }: { category: string }) {
  const dispatch = useAppDispatch();
  const { items, status, error } = useAppSelector((s) => s.products);

  useEffect(() => {
    const promise = dispatch(fetchProducts(category));
    // Abort the request if the category changes or the component unmounts.
    return () => promise.abort();
  }, [category, dispatch]);

  if (status === 'loading') return <p>Loading…</p>;
  if (status === 'failed') return <p role="alert">{error}</p>;
  return <ul>{items.map((p) => <li key={p.id}>{p.title}</li>)}</ul>;
}
```

The returned Promise also has an `abort()` method. Calling it aborts the `signal` passed to the payload creator (which `fetch` honours) and dispatches `rejected` with `meta.aborted: true`. (This component destructures `s.products` as one object; that returns the existing slice reference, so it re-renders only when the products slice changes.)

> [!TIP] Consider RTK Query for fetching
> `createAsyncThunk` gives you the lifecycle but not caching, deduplication, refetching or invalidation. For most server data, RTK Query (included in RTK) or TanStack Query does all of that. Keep `createAsyncThunk` for async workflows that are not plain data fetching. See [[b4-query-libraries]].

## Middleware Concepts {#b4-redux-middleware}

**Middleware** is code that sits between dispatching an action and the action reaching the reducer. Each middleware can inspect the action, change it, stop it, dispatch other actions, run side effects, or pass it on. It is Redux's extension point for everything reducers are not allowed to do: logging, async logic, analytics, crash reporting, talking to websockets.

A middleware has a curried signature that looks strange at first:

```js title="middleware-shape.js"
const middleware = (storeApi) => (next) => (action) => {
  // storeApi: { getState, dispatch }
  // next: the next middleware's dispatch (or the real store dispatch at the end)
  // action: what was dispatched
  return next(action);
};
console.log(typeof middleware({})(() => {}));
```

```output
function
```

Each layer exists for a reason. The outer function receives `{ getState, dispatch }` once, when the store is created. The middle function receives `next`, the dispatch of the *next* middleware in the chain, so middlewares compose like layers of an onion. The inner function runs for every action. Calling `next(action)` passes it on; not calling it swallows the action; calling `storeApi.dispatch` sends a new action from the very start of the chain.

The whole mechanism can be built in plain JavaScript. This program builds a tiny store, a logger and the thunk middleware, and chains them:

```js title="middleware-chain.js"
function applyMiddleware(store, ...middlewares) {
  let dispatch = () => {
    throw new Error('Dispatching while constructing middleware is not allowed');
  };
  const api = { getState: store.getState, dispatch: (action) => dispatch(action) };
  const chain = middlewares.map((mw) => mw(api));
  // Wrap from the right so the first middleware runs first.
  dispatch = chain.reduceRight((next, mw) => mw(next), store.dispatch);
  return { ...store, dispatch };
}

const logger = (api) => (next) => (action) => {
  console.log('dispatching', action.type);
  const result = next(action);
  console.log('next state', api.getState());
  return result;
};

const thunk = (api) => (next) => (action) =>
  typeof action === 'function' ? action(api.dispatch, api.getState) : next(action);

let state = 0;
const base = {
  getState: () => state,
  dispatch: (action) => {
    if (action.type === 'add') state += action.payload;
    return action;
  },
};

const store = applyMiddleware(base, thunk, logger);
store.dispatch({ type: 'add', payload: 2 });
store.dispatch(async (dispatch) => {
  const amount = await Promise.resolve(10);
  dispatch({ type: 'add', payload: amount });
});
console.log('after sync code, state =', store.getState());
```

```output
dispatching add
next state 2
after sync code, state = 2
dispatching add
next state 12
```

Follow the two dispatches through the chain `thunk → logger → store`:

1. The plain action `{ type: 'add', payload: 2 }` enters `thunk`. It is not a function, so `thunk` calls `next`, which is `logger`. `logger` prints, calls `next` (the real dispatch, which updates state to 2) and prints the new state.
2. The async function enters `thunk`, which *calls it* instead of passing it on. The function awaits, so control returns immediately and the line `after sync code, state = 2` prints next.
3. When the awaited Promise resolves (a microtask later), the function dispatches a plain action through `api.dispatch` — the full chain — so `logger` sees and prints it.

Note the order of the last three lines: the async work finishes after the synchronous code, which is ordinary event-loop behaviour (see [[b1-event-loop]]). Note also that `thunk` comes before `logger`, so functions never reach the logger, which would otherwise try to print `action.type` of a function.

This is essentially how `redux-thunk`, which `configureStore` includes, works. RTK's own development checks are middleware too.

### Writing middleware with RTK

In RTK you add middleware through the `middleware` callback shown in [[b4-configure-store]]. A typed analytics middleware looks like this:

```ts title="analytics.ts (needs @reduxjs/toolkit)"
import type { Middleware } from '@reduxjs/toolkit';
import { itemAdded } from './cartSlice';

export const analyticsMiddleware: Middleware = () => (next) => (action) => {
  const result = next(action);
  // .match() narrows the action type without string comparison.
  if (itemAdded.match(action)) {
    navigator.sendBeacon('/analytics', JSON.stringify({ event: 'add_to_cart', id: action.payload.id }));
  }
  return result;
};
```

For reacting to actions with async logic, RTK also provides the **listener middleware** (`createListenerMiddleware`), which lets you register effects like "when `cart/itemAdded` happens, wait 500 ms and save the cart" without writing middleware by hand. Older apps use libraries such as redux-saga (generator-based) or redux-observable (RxJS-based) for the same purpose.

## Redux DevTools {#b4-redux-devtools}

**Redux DevTools** is a browser extension (for Chrome, Firefox and Edge) that shows every action dispatched to a Redux store, the state before and after each one, and lets you jump back to any earlier state. It is the practical payoff of Redux's rules: because actions are plain data and reducers are pure, the extension can record and replay everything.

`configureStore` connects to the extension automatically (`devTools: true` by default). With the extension installed, open the browser's developer tools and select the Redux panel. (This lesson describes the extension from its documentation; it was not run here.)

### What you can see

| Panel or feature | What it shows | Typical use |
|---|---|---|
| Action list | Every dispatched action in order, with time | See what happened and in what order |
| Action tab | The action object (`type`, `payload`, `meta`) | Check that a payload is what you expected |
| State tab | The full state after the selected action | Inspect any slice at any point |
| Diff tab | Only what changed in that action | Find exactly which fields an action touched |
| Trace tab | The call stack that dispatched the action (when `trace` is enabled) | Find *which component* dispatched it |
| Time travel | Jump to or step through earlier states; the UI re-renders to match | Reproduce a bug at the exact moment it appears |
| Skip / dispatch | Toggle actions off and replay without them; dispatch a hand-written action | Test "what if this had not happened?" |
| Import / export | Save the action history as JSON and load it elsewhere | Attach a reproduction to a bug report |

A typical debugging session for "the cart total is wrong" is: open the Redux panel, find the last `cart/...` action, open the Diff tab to see what changed, step backward until the total is correct, and look at the action that broke it. If you need to know who dispatched it, the Trace tab (enable with `devTools: { trace: true }`) shows the stack.

### How time travel works, and what breaks it

Time travel works by recomputing state from the recorded action list, or restoring saved states, and pushing that state to the store; components re-render because their selectors return different values. This is only correct if:

- **Reducers are pure.** A reducer that reads `Date.now()` gives different results on replay.
- **State and actions are serialisable.** The extension sends data to the panel as serialised messages; a class instance, a Map or a Promise appears mangled or not at all. That is the main reason for RTK's serializability check.
- **All relevant state is in Redux.** Time travel rewinds the store, not local component state or the server, so a screen that mixes both may look inconsistent when you rewind.

### Production and privacy

DevTools works in production builds unless you turn it off, which means anyone with the extension can read your store. Disable it there (`devTools: process.env.NODE_ENV !== 'production'`), or use `actionSanitizer` and `stateSanitizer` options to strip tokens and personal data. Very large states (long lists, big payloads) slow the panel down; the sanitizers can replace them with summaries.

Zustand can also connect to this extension through its `devtools` middleware, so the same panel works with either library (see [[b4-zustand]]).

## How it works internally

Put together, a dispatch in an RTK app flows like this. A component calls `dispatch(itemAdded({ id: 7, name: 'Mug' }))`. The action creator generated by `createSlice` builds `{ type: 'cart/itemAdded', payload: {...} }`. The action passes through the middleware chain: thunk (ignores plain objects), the development immutability and serializability checks, any custom middleware, and the DevTools enhancer, which records it. The root reducer built by `configureStore` passes it to each slice reducer; the cart slice's generated reducer finds the `itemAdded` case and runs it inside Immer's `produce`, which returns a new state with structural sharing. The store saves the result and notifies react-redux's subscription. Each `useSelector` re-runs its selector through `useSyncExternalStore`; only components whose selected value changed by `===` re-render.

Every rule from [[b4-redux]] still holds. RTK only writes the code.

## In real systems

A typical RTK project is organised by feature: `features/cart/cartSlice.ts`, `features/cart/CartDrawer.tsx`, and so on, with one `store.ts` and one `hooks.ts` for typed hooks. Server data usually goes through RTK Query endpoints rather than hand-written thunks. `createAsyncThunk` and the listener middleware handle workflows such as checkout or file uploads. The development checks run in every developer's browser, catching mutations before they reach code review, and DevTools is disabled or sanitised in production.

When migrating from classic Redux, teams usually switch the store to `configureStore` first (existing reducers keep working), then convert one reducer at a time to `createSlice`, and replace `connect` with hooks as they touch components.

## Trade-offs and alternatives

| Advantage | Cost |
|---|---|
| Much less code than classic Redux | Immer's draft model is one more concept; mixing mutate and return throws |
| Development checks catch mutation and serialisation bugs | Checks add overhead in development on very large states |
| Strong conventions and great TypeScript inference | Still more structure than Zustand or context |
| DevTools, middleware and RTK Query in one package | Larger dependency than minimal stores |

Choose RTK when you have decided Redux fits ([[b4-state-management-tradeoffs]]). For small global state, Zustand gives selector subscriptions with less ceremony; for feature-scoped state, context with a reducer needs no dependency.

## Common mistakes

**Mutating and returning in the same reducer.** `state.x = 1; return { ...state };` throws in Immer. Do one or the other.

**Arrow reducers that accidentally return.** `(state, a) => state.flag = a.payload` returns the payload as the new state. Use a block body.

**Selecting a new object.** `useSelector(s => ({ ...s.cart }))` re-renders after every action. Select values separately, use `shallowEqual`, or memoise.

**Untyped dispatch.** Using `useDispatch()` without the store's `AppDispatch` type makes TypeScript reject dispatching thunks. Create typed hooks once.

**Treating `fetch` 500s as success.** Check `res.ok` in the payload creator and reject.

**Disabling the serializability check to silence a warning.** The warning means DevTools and persistence will break. Store plain data instead, or ignore one specific action path.

**Leaving DevTools on in production with sensitive state.** Disable or sanitise it.

## Interview perspective

**"What does Redux Toolkit add to Redux?"** `createSlice` (generated actions and reducers with Immer), `configureStore` (combined reducers, thunk, development checks, DevTools), `createAsyncThunk`, `createSelector`, listener middleware and RTK Query. It removes boilerplate without changing Redux's model.

**"How can a slice reducer mutate state?"** It mutates an Immer draft, a proxy that records changes; Immer produces a new immutable state with structural sharing.

**"When does `useSelector` re-render?"** After every dispatch the selector runs; if the result is not `===` to the last one, the component re-renders. Follow-up: why returning objects is a problem and how to fix it.

**"Walk me through `createAsyncThunk`."** Pending, fulfilled, rejected; `rejectWithValue` versus thrown errors; `unwrap`; `condition`; `abort`. Mention that RTK Query is usually better for plain fetching.

**"What is middleware and how is it structured?"** `store => next => action`; sits between dispatch and the reducer; used for side effects. Be ready to write a logger.

## Practice

1. Write a `todosSlice` with `added`, `toggled` and `removed` reducers using Immer syntax, then write the same reducers by hand with spreads and compare.
2. Add a `cartCleared` handler that responds to an `auth/loggedOut` action from another slice using `extraReducers`.
3. Write a `createAsyncThunk` that loads a user by id, rejects with the server's error message on a non-OK response, and skips the request if that user is already loaded.
4. Write a middleware that measures how long each reducer pass takes and logs actions slower than 5 ms.
5. With Redux DevTools in a local project, use the Diff tab to find which action changed a given field, then jump back to the state before it.

```quiz
Q: In a `createSlice` reducer, why is `state.items.push(item)` allowed?
- [ ] Redux Toolkit disables the immutability rule
- [x] The reducer receives an Immer draft; Immer records the change and produces a new immutable state
- [ ] `push` on Redux state is automatically converted to `concat` by JavaScript
- [ ] It is allowed only in development mode
> Immer gives the reducer a proxy draft and builds a new state from the recorded changes, reusing unchanged parts. The rule that state must not be mutated still holds everywhere outside `createSlice` and `createReducer`.
```

```quiz
Q: A component uses `useSelector(s => ({ count: s.cart.count, total: s.cart.total }))`. What happens?
- [ ] It re-renders only when count or total changes
- [x] It re-renders after every dispatched action, because a new object is returned each time
- [ ] It never re-renders, because objects are compared deeply
- [ ] It throws, because selectors must return primitives
> `useSelector` compares results with `===`. A new object literal is never equal to the previous one, so every action anywhere in the app re-renders the component. Use two `useSelector` calls, pass `shallowEqual`, or memoise.
```

```quiz
Q: A `createAsyncThunk` payload creator calls `return rejectWithValue('Email taken')`. Where does the message appear?
- [ ] In `action.error.message` of the fulfilled action
- [x] In `action.payload` of the rejected action
- [ ] It is thrown as an unhandled Promise rejection
- [ ] In `action.meta.arg`
> `rejectWithValue` dispatches the rejected action with your value as `payload`. A thrown error would instead be serialised into `action.error`. The Promise returned by `dispatch` resolves either way unless you call `unwrap()`. `meta.arg` holds the original argument.
```

```quiz
Q: In the middleware chain `thunk → logger → store`, what does the thunk middleware do with a dispatched function?
- [ ] Passes it to `next` so the logger can print it
- [x] Calls it with `dispatch` and `getState` and does not pass it on
- [ ] Converts it into a plain action with `type: 'function'`
- [ ] Sends it straight to the reducer
> The thunk middleware intercepts functions and runs them, so they never reach later middleware or reducers. Plain objects are passed to `next`. That is also why thunk is placed first: a logger before it would receive functions it cannot describe.
```

## Quick revision {#quick-revision}

- **RTK** = official modern Redux: same model, far less code. Pair with `react-redux` hooks.
- **createSlice:** `name`, `initialState`, `reducers` → `slice.actions` (types `name/key`), `slice.reducer`, optional `selectors`. Immer drafts: mutate *or* return a new value, never both. `extraReducers` with builder callback for external actions (object form removed in RTK 2).
- **configureStore:** combines reducers, adds thunk, dev-only immutability/serializability/action-creator checks, DevTools. Customise with `middleware: (gDM) => gDM().concat(...)`. Infer `RootState` and `AppDispatch` from the store. Wrap the app in `<Provider store>`.
- **useSelector:** runs after every dispatch; `===` comparison; select small values; avoid new objects (use several calls, `shallowEqual` or `createSelector`). Typed via `useSelector.withTypes<RootState>()`.
- **useDispatch:** returns stable `store.dispatch`; dispatch event-style actions; type with `AppDispatch` so thunks are allowed.
- **createAsyncThunk:** `pending` / `fulfilled` / `rejected`; `meta.arg`, `meta.requestId`; thrown → `action.error`, `rejectWithValue` → `action.payload`; returned Promise always resolves, `.unwrap()` throws; `condition`, `signal`, `abort()`. Prefer RTK Query for caching.
- **Middleware:** `api => next => action`; between dispatch and reducer; logging, async, analytics; thunk calls functions; listener middleware for reactive effects.
- **DevTools:** action list, state, diff, trace, time travel, skip, import/export. Requires pure reducers and serialisable data; disable or sanitise in production.

## Key takeaways {#key-takeaways}

- Redux Toolkit keeps Redux's rules and removes the boilerplate; new Redux code should use it.
- Slices generate actions and reducers, and Immer lets reducers use mutating syntax while producing immutable state.
- `configureStore` adds thunk, development checks and DevTools by default; the checks catch the most common Redux bugs early.
- `useSelector` re-renders only when its selected value changes by reference, so selectors must be small and stable.
- `createAsyncThunk` standardises request lifecycles, while middleware is the general extension point for side effects.
- Redux DevTools turns pure reducers and serialisable actions into a full, replayable history of every state change.
