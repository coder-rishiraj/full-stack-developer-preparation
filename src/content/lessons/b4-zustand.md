---
summary: Zustand is a small store library that gives React components selector-based subscriptions to shared state without providers, actions objects or reducers. You will learn how a Zustand store is built, how set and selectors decide what re-renders, how to avoid the selector pitfalls of version 5, and how middleware adds persistence and DevTools.
difficulty: intermediate
minutes: 40
objectives:
  - Create a Zustand store with state and actions and read it from components with selectors
  - Explain how set merges state and how selectors decide which components re-render
  - Avoid unstable selectors in Zustand 5 with separate selectors or useShallow
  - Use a store outside React with getState, setState and subscribe
  - Add persist and devtools middleware and choose when Zustand fits better than context or Redux Toolkit
---

## Introduction

Suppose a cart must be visible in the header badge, editable on product pages and summarised in a drawer. Context would work, but every cart change would re-render every component reading it. Redux Toolkit would work too, but you would write a slice, configure a store, add a provider and typed hooks before showing one number.

**Zustand** (German for "state") is a small library that sits between those options. You create a store with one function call; the call returns a React hook. Components call that hook with a **selector** to read exactly the piece of state they need, and re-render only when that piece changes. Actions are ordinary functions stored alongside the state. There is no provider, no action objects and no reducers unless you want them. The core is around a kilobyte gzipped.

This lesson covers Zustand 5, the current major version, which requires React 18 or later. It assumes you know why shared state sometimes needs a store at all — see [[b4-state-kinds]] and [[b4-state-management-tradeoffs]] — and it compares Zustand with [[b4-redux-toolkit]] at the end.

> [!NOTE] About running these examples
> Zustand is not among the packages the in-page runner provides, so blocks that import it are for reading. The plain-JavaScript program in "How it works internally" was verified with Node and Zustand 5.0 locally; its output is shown.

## Before you start

- **Kinds of state** — Zustand is for shared or global client state, not server data. See [[b4-state-kinds]].
- **Immutable updates** — `set` expects new objects, like `useState`. See [[b4-state-immutability]].
- **Closures** — actions in the store close over `set` and `get`. See [[b1-closures]].
- **Context re-render behaviour** — to see what Zustand improves on. See [[b4-context-rerenders]].

## The intuition

Picture a shared spreadsheet that lives outside any one person's computer. Anyone can read it, and the sheet also contains buttons ("add item", "clear") that change it according to fixed formulas. Each person tells the sheet which cells they care about, and is notified only when *those* cells change. Nobody needs to pass the sheet around; everyone opens it directly.

The spreadsheet is the **store**, the buttons are **actions**, "the cells I care about" is a **selector**, and opening it directly is calling the hook without a provider. Where the analogy stops: a Zustand store lives in your JavaScript module, so it is shared by everything in one browser tab (and, on a server, by every request unless you scope it — see "In real systems").

## Creating a store

A store is created with `create`. You pass a function that receives `set` (and `get`) and returns the initial state, including actions:

```tsx title="cartStore.ts (needs zustand)"
import { create } from 'zustand';

type Item = { id: number; name: string; quantity: number };

type CartState = {
  items: Item[];
  coupon: string | null;
  addItem: (id: number, name: string) => void;
  removeItem: (id: number) => void;
  applyCoupon: (code: string) => void;
  clear: () => void;
};

// In TypeScript, the extra () lets the generic be given while types are inferred.
export const useCartStore = create<CartState>()((set) => ({
  items: [],
  coupon: null,
  addItem: (id, name) =>
    set((state) => {
      const existing = state.items.find((i) => i.id === id);
      return {
        items: existing
          ? state.items.map((i) => (i.id === id ? { ...i, quantity: i.quantity + 1 } : i))
          : [...state.items, { id, name, quantity: 1 }],
      };
    }),
  removeItem: (id) => set((state) => ({ items: state.items.filter((i) => i.id !== id) })),
  applyCoupon: (code) => set({ coupon: code }),
  clear: () => set({ items: [], coupon: null }),
}));
```

`create` returns `useCartStore`, which is both a **hook** for components and an object with store methods (`getState`, `setState`, `subscribe`) for code outside React.

The actions live *in the state*. They are created once, when the store is created, so they are stable references for the life of the store — a component that only reads `addItem` never re-renders because of cart changes.

### How set works

`set` updates the store. It accepts either a partial object or a function from the current state to a partial object, just like the functional form of `setState` in React:

- `set({ coupon: code })` — merge `coupon` into the state.
- `set((state) => ({ items: [...] }))` — compute the update from the current state. Use this whenever the new value depends on the old one.

Two details matter. First, `set` **merges shallowly at the top level**: `set({ coupon: 'X' })` keeps `items` and the actions. It does not merge nested objects, so updating `state.user.address.city` means spreading each level yourself (or using the `immer` middleware below). Second, `set` must receive **new objects** for changed data, never a mutated original — Zustand detects changes by reference, exactly like React and Redux. `state.items.push(item); return { items: state.items }` returns the same array, and components selecting `items` will not update.

`set` also has a second argument, `replace`. `set(newState, true)` replaces the whole state instead of merging. Be careful: because actions live in the state, replacing it with `{ count: 0 }` deletes the actions too. The verified program at the end of this lesson shows exactly that.

## Reading state with selectors

A component calls the hook with a selector:

```tsx title="Cart components (needs zustand)"
function CartBadge() {
  // Re-renders only when the total quantity changes.
  const count = useCartStore((state) => state.items.reduce((n, i) => n + i.quantity, 0));
  return <span>{count}</span>;
}

function AddButton({ id, name }: { id: number; name: string }) {
  // Actions are stable, so this component never re-renders for cart changes.
  const addItem = useCartStore((state) => state.addItem);
  return <button onClick={() => addItem(id, name)}>Add</button>;
}

function CouponLabel() {
  const coupon = useCartStore((state) => state.coupon);
  return coupon ? <p>Coupon: {coupon}</p> : null;
}
```

When an action calls `set`, Zustand notifies every subscribed component. Each one runs its selector on the new state and compares the result with its previous result using `Object.is`. Only components whose result changed re-render. Adding an item re-renders `CartBadge` (the count changed) but not `CouponLabel` (still the same string) or `AddButton` (still the same function).

Calling the hook with **no selector** — `const cart = useCartStore()` — returns the whole state object, which is a new object after every `set`, so the component re-renders on every change. That is fine for a tiny store and a waste for a larger one.

### The new-reference pitfall in Zustand 5

Because comparison is by reference, a selector that **creates a new object or array on every call** always looks changed:

```tsx title="Unstable selectors (needs zustand)"
// Problem: a new object every time the selector runs.
const { items, coupon } = useCartStore((s) => ({ items: s.items, coupon: s.coupon }));

// Problem: filter returns a new array every time.
const big = useCartStore((s) => s.items.filter((i) => i.quantity > 5));
```

In Zustand 4 this caused extra re-renders. In Zustand 5, which builds on React's `useSyncExternalStore` without a custom equality function, it can cause an **infinite render loop** and the error "Maximum update depth exceeded", because React sees a different snapshot each time it reads the store. The fixes:

```tsx title="Stable alternatives (needs zustand)"
import { useShallow } from 'zustand/react/shallow';

// 1. One selector per value: each returns an existing reference.
const items = useCartStore((s) => s.items);
const coupon = useCartStore((s) => s.coupon);

// 2. useShallow: compares the object's keys shallowly and returns the previous
//    object when nothing inside changed.
const picked = useCartStore(useShallow((s) => ({ items: s.items, coupon: s.coupon })));

// 3. Derive outside the selector: select the stable source, compute in render.
const allItems = useCartStore((s) => s.items);
const bigItems = useMemo(() => allItems.filter((i) => i.quantity > 5), [allItems]);
```

These are three alternatives shown together. `useShallow` works for arrays too: `useShallow((s) => s.items.map((i) => i.id))` is stable as long as the ids are the same. The rule is the same as for Redux's `useSelector` ([[b4-use-selector]]): a selector should return either an existing value from the state or something compared shallowly or memoised.

## Using get, async actions and derived values

The creator function's second argument, `get`, reads the current state inside an action. Async actions are ordinary async functions that call `set` when they are ready:

```ts title="authStore.ts (needs zustand)"
import { create } from 'zustand';

type User = { id: string; name: string };
type AuthState = {
  user: User | null;
  status: 'idle' | 'loading' | 'error';
  login: (email: string, password: string) => Promise<void>;
  logout: () => void;
  isAdmin: () => boolean;
};

export const useAuthStore = create<AuthState>()((set, get) => ({
  user: null,
  status: 'idle',
  login: async (email, password) => {
    set({ status: 'loading' });
    try {
      const res = await fetch('/api/login', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ email, password }),
      });
      if (!res.ok) throw new Error(`Login failed: ${res.status}`);
      set({ user: (await res.json()) as User, status: 'idle' });
    } catch {
      set({ status: 'error' });
    }
  },
  logout: () => set({ user: null }),
  // Reads current state without subscribing anything.
  isAdmin: () => get().user?.id === 'admin',
}));
```

There is no thunk middleware or lifecycle action types: the action sets `loading`, awaits, and sets the result. That simplicity is Zustand's appeal; the cost is that you design the loading and error conventions yourself. For fetched data that should be cached and refetched, a server-state library is still the better tool ([[b4-query-libraries]]); a store like this suits session state such as the logged-in user.

For **derived values**, prefer computing them in selectors (`(s) => s.items.length`) over storing them. A stored `count` field must be kept in sync by every action that changes `items`.

## Using the store outside React

The hook object exposes the underlying store API, so non-React code — an API client, a websocket handler, a test — can read and update the same state:

```ts title="Outside React (needs zustand)"
// Read the current value without subscribing.
const token = useAuthStore.getState().user?.id;

// Update from anywhere; subscribed components re-render as usual.
useCartStore.getState().clear();
useCartStore.setState({ coupon: 'WELCOME10' });

// React to changes outside the render cycle; returns an unsubscribe function.
const unsubscribe = useCartStore.subscribe((state, previous) => {
  if (state.items !== previous.items) localStorage.setItem('cart-count', String(state.items.length));
});
```

`subscribe` is also how you handle **transient updates** — values that change very often (a pointer position, a scroll offset) and that a component wants to apply directly to the DOM through a ref instead of re-rendering for each change. Subscribe in an effect, write to the ref in the listener, and unsubscribe in the cleanup.

If you need a store without React at all, `createStore` from `zustand/vanilla` returns just the API (`getState`, `setState`, `subscribe`, `getInitialState`), and the `useStore(store, selector)` hook from `zustand` connects it to components later.

## Middleware

Zustand middleware wraps the creator function to add behaviour. The common ones ship with the library:

```ts title="Middleware (needs zustand)"
import { create } from 'zustand';
import { devtools, persist, createJSONStorage } from 'zustand/middleware';

type Prefs = { theme: 'light' | 'dark'; setTheme: (t: 'light' | 'dark') => void };

export const usePrefsStore = create<Prefs>()(
  devtools(
    persist(
      (set) => ({
        theme: 'light',
        setTheme: (theme) => set({ theme }, undefined, 'prefs/setTheme'),
      }),
      {
        name: 'prefs', // storage key
        storage: createJSONStorage(() => localStorage),
        partialize: (state) => ({ theme: state.theme }), // persist data, not actions
      },
    ),
    { name: 'PrefsStore' },
  ),
);
```

**`persist`** saves the state to storage (localStorage by default) after each change and restores it when the store is created. `name` is the storage key; `partialize` chooses which fields to save; `version` and `migrate` handle changes to the saved shape between releases. Restoring from asynchronous storage happens after the first render, so code that must wait for restored values can check the `persist` API's `hasHydrated()`. When rendering on a server, where there is no localStorage, the first render uses the initial state and the client then hydrates from storage, which can cause a mismatch to plan for.

**`devtools`** connects the store to the Redux DevTools browser extension, so you get an action log, state diffs and time travel ([[b4-redux-devtools]]). The third argument to `set` names the action in the log; without it entries appear as "anonymous".

**`immer`** (from `zustand/middleware/immer`, requires the `immer` package) lets actions mutate a draft — `set((state) => { state.user.address.city = 'Oslo' })` — the same way Redux Toolkit's slices do.

Middleware order matters when you nest them: `devtools` is usually outermost so it sees the final `set` calls from the others.

## Organising larger stores

There are two common ways to grow beyond one small store.

**Several small stores**, one per domain (`useCartStore`, `useAuthStore`, `usePrefsStore`). This is the most common approach: each store is independent, simple, and easy to delete. Cross-store logic calls the other store's `getState()`.

**One store built from slices**: each slice is a function that receives `set` and `get` and returns part of the state; the store spreads them together. This keeps cross-slice access easy (`get().cart.items` from the auth slice) at the cost of one larger store.

Either way, the advice from [[b4-avoid-global-state]] applies: a Zustand store is still global state. Keep server data, URL-worthy filters, form drafts and single-component UI flags out of it.

## How it works internally

Zustand's store is a closure holding a state variable and a set of listeners. `setState` computes the next state (merging unless `replace` is true), and if it differs from the current state by `Object.is`, it saves it and calls every listener with the new and previous state. The React hook connects a component through `useSyncExternalStore`, with the selector applied to the snapshot, so React re-renders the component only when the selected value changes.

The following program uses the React-free store from `zustand/vanilla` to show that behaviour, including the `replace` trap. It was run with Node and Zustand 5.0:

```js title="vanilla-store.mjs (needs zustand)"
import { createStore } from 'zustand/vanilla';

const counterStore = createStore((set, get) => ({
  count: 0,
  step: 1,
  increment: () => set((state) => ({ count: state.count + state.step })),
  setStep: (step) => set({ step }),
  double: () => set({ count: get().count * 2 }),
}));

counterStore.subscribe((state, prev) => {
  console.log(`count ${prev.count} -> ${state.count}, step ${state.step}`);
});

counterStore.getState().increment();
counterStore.getState().setStep(5);
counterStore.getState().increment();
counterStore.getState().double();
console.log('has actions:', typeof counterStore.getState().increment);
counterStore.setState({ count: 0 }, true);
console.log(Object.keys(counterStore.getState()));
```

```output
count 0 -> 1, step 1
count 1 -> 1, step 5
count 1 -> 6, step 5
count 6 -> 12, step 5
has actions: function
count 12 -> 0, step undefined
[ 'count' ]
```

Read the output line by line. `increment` adds the current step. `setStep(5)` merges only `step`, so `count` stays 1 — the listener still fires, because the state object changed. The next `increment` uses the new step, and `double` reads the current count with `get()`. The last two lines show the trap: `setState({ count: 0 }, true)` *replaced* the state, so `step` and all three actions are gone. To reset a store, set the initial *data* fields with a normal merge, or keep the initial state in a variable (`getInitialState()` returns it) and merge that.

Notice the listener is store-level: it fires on every change. Per-component filtering happens in the React hook, where each selector's result is compared with `Object.is` to decide whether that component re-renders.

## In real systems

Zustand is popular for small-to-medium global client state: carts, UI preferences, editor or canvas state, multi-step wizard data that must survive navigation, and real-time data pushed over websockets (where `setState` from the socket handler and selectors in components work well). It is commonly paired with TanStack Query for server data and React Router for URL state, which keeps the Zustand stores small.

One caution applies to server rendering frameworks such as Next.js. A store created at module level is a singleton for the whole server process, so state from one user's request could be visible to another's. For per-request state, create the store inside a component (with `createStore` from `zustand/vanilla`, held in a ref or state) and pass it down through context, reading it with `useStore(store, selector)`. Purely client-side state used only in client components does not have this problem.

## Trade-offs and alternatives

| | Zustand | Context + reducer | Redux Toolkit |
|---|---|---|---|
| Setup | One `create` call | Provider, contexts, hooks | Slice, store, provider, typed hooks |
| Re-renders | Per selector | All consumers on any change | Per selector |
| Structure | Minimal; you choose conventions | Reducer and actions | Strong conventions |
| Async | Plain async functions | In components or hooks | Thunks, listener middleware, RTK Query |
| DevTools | Opt-in middleware | React DevTools only | Built in |
| Use outside React | Yes | No | Yes |

**Choose Zustand** for frequently changing client state shared across the app when you want selector performance with little ceremony. **Choose context** for feature-scoped state or rarely changing values like theme. **Choose Redux Toolkit** for large teams that benefit from enforced structure, a traceable action log by default and an integrated data-fetching layer. Atomic libraries such as Jotai offer another model, where state is many small atoms rather than one store.

## Common mistakes

**Selectors returning new objects or arrays.** In Zustand 5 this can loop forever. Select values separately, wrap with `useShallow`, or compute from a stable selection with `useMemo`.

**Calling the hook without a selector in large stores.** `useCartStore()` re-renders the component on every change. Select what you use.

**Mutating state inside `set`.** Returning the same array or object means no component updates. Return new objects, or use the `immer` middleware.

**Replacing state and losing actions.** `set(newState, true)` drops anything not in `newState`, including actions. Merge instead.

**Persisting actions or sensitive data.** Use `partialize` to save only data, and never persist tokens you would not put in localStorage.

**Module-level stores holding per-user state on the server.** Scope stores per request with `createStore` and context.

**Putting everything in Zustand because it is easy.** Low ceremony makes over-globalising tempting. Apply the same placement rules as for any global store.

## Interview perspective

**"How does Zustand avoid the context re-render problem?"** State lives outside React; components subscribe with selectors through `useSyncExternalStore`; only components whose selected value changed by `Object.is` re-render.

**"Why does Zustand not need a provider?"** The store is a module-level object; the hook closes over it. The trade-off is that it is a singleton, which matters for server rendering and tests (reset between tests, or use context-scoped stores).

**"What is the problem with `useStore(s => ({ a: s.a, b: s.b }))`?"** A new object every call; in v5 this can cause an infinite loop. Fix with `useShallow` or separate selectors.

**"Zustand or Redux Toolkit?"** Both use selector subscriptions. Zustand: minimal API, no boilerplate, opt-in middleware. RTK: enforced structure, action log, built-in async patterns and RTK Query. Choose by team size and the need for conventions.

## Practice

1. Build a `useTodoStore` with `todos`, `add`, `toggle` and `remove`. Render a list, a "remaining" counter and an "Add" form, and confirm with `console.log` that the form does not re-render when a todo is toggled.
2. Write a selector that returns `{ total, count }` and observe the error in Zustand 5. Fix it two ways.
3. Add `persist` so todos survive a refresh, saving only the `todos` field, and add a `version` with a `migrate` function that renames a field.
4. Write a `reset` action that restores the initial data without removing actions.
5. Connect a websocket-style `setInterval` that pushes prices into a store from outside React, and show one price per component with selectors.

```quiz
Q: A Zustand store holds `items`, `coupon` and actions. A component uses `useCartStore((s) => s.coupon)`. What happens when an item is added?
- [x] The selector runs, returns the same coupon string, and the component does not re-render
- [ ] The component re-renders because the store state object changed
- [ ] The component re-renders because it is inside the store's provider
- [ ] Nothing runs at all, because Zustand tracks which fields each component reads automatically
> Every subscribed selector runs after a change, and Zustand compares the selected result with `Object.is`. The coupon is unchanged, so no re-render. Zustand has no provider, and it does not track property access automatically; selectors are what limit re-renders.
```

```quiz
Q: What does `set({ count: 0 }, true)` do in a store whose state also contains `step` and action functions?
- [ ] Sets `count` to 0 and keeps everything else
- [x] Replaces the whole state with `{ count: 0 }`, removing `step` and the actions
- [ ] Throws, because the second argument must be a function
- [ ] Sets `count` to 0 only if it was truthy
> The second argument `true` means replace rather than merge. Because actions are stored in the state, they disappear too. Without `true`, `set` merges at the top level and keeps the other fields.
```

```quiz
Q: Why can `useStore((s) => s.items.filter((i) => i.done))` cause "Maximum update depth exceeded" in Zustand 5?
- [ ] `filter` is not allowed inside selectors
- [ ] Zustand 5 forbids arrays in state
- [x] The selector returns a new array on every call, so React sees a changed snapshot every time it reads the store
- [ ] The component is missing a provider
> Zustand 5 relies on `useSyncExternalStore`, which expects the same snapshot for unchanged state. A new array each call looks like a change on every read, triggering endless re-renders. Select `s.items` and filter in render with `useMemo`, or use `useShallow`.
```

## Quick revision {#quick-revision}

- **Zustand:** small external store; `create((set, get) => ({ ...state, ...actions }))` returns a hook plus `getState`/`setState`/`subscribe`. No provider. Version 5 needs React 18+.
- **Actions** are functions in the state, created once, so they are stable.
- **`set`** takes a partial object or `state => partial`; merges top level only; needs new objects (no mutation). `set(x, true)` replaces everything, including actions.
- **Selectors:** `useStore(s => s.x)`; re-render only when the result changes by `Object.is`. No selector = whole state = re-render on every change.
- **v5 pitfall:** selectors returning new objects/arrays can loop infinitely; use separate selectors, `useShallow` (`zustand/react/shallow`) or `useMemo` on a stable selection.
- **Async:** plain async actions that `set` loading/result/error; use a query library for server data.
- **Outside React:** `getState()`, `setState()`, `subscribe(listener)`; `zustand/vanilla` `createStore` + `useStore(store, selector)`.
- **Middleware:** `persist` (name, storage, partialize, version/migrate), `devtools` (Redux DevTools, name actions via third `set` argument), `immer`.
- **Server rendering:** module stores are process-wide singletons; scope per request with `createStore` + context.

## Key takeaways {#key-takeaways}

- Zustand gives selector-based subscriptions, like Redux, with almost no setup and no provider.
- Components re-render only when their selected value changes by reference, so selectors must return stable values.
- `set` merges shallowly and expects immutable updates; replacing state removes actions too.
- The store works outside React, which suits websockets, API clients and tests.
- Middleware adds persistence, DevTools and Immer as needed.
- Zustand is still global state: keep it small and keep server, URL and form state elsewhere.
