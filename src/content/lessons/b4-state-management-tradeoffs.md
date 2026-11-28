---
summary: There is no best state-management library, only the simplest tool that fits the data. You will learn how context with a reducer, Redux Toolkit and Zustand differ in re-render behaviour, boilerplate and tooling, and how to keep global state small enough that you rarely need any of them.
difficulty: intermediate
minutes: 50
objectives:
  - Implement the context-plus-reducer pattern with separate state and dispatch contexts
  - Compare context, Redux Toolkit and Zustand on re-render behaviour, boilerplate, tooling and team fit
  - Explain why selector-based stores re-render less than context for frequently changing data
  - Choose a state-management approach for a given app using a decision ladder
  - Identify state that should not be global and move it to a better home
---

## Introduction

Every React team eventually argues about state management. Should we use Redux? Is context enough? What about Zustand, Jotai, MobX, XState? The argument is usually framed as a question about libraries, but the useful question is about **data**: who reads it, who writes it, how often it changes, and how much you need to see what happened when it goes wrong.

This lesson builds a decision framework. It assumes you can already sort state into kinds — local, lifted, shared, global, URL, form — from [[b4-state-kinds]]. Here we take the one kind that needs a real decision, **shared and global client state**, and compare the three most common answers: React's built-in **context with a reducer**, **Redux Toolkit**, and **Zustand**. Then we turn the question around and look at how to avoid needing global state in the first place, which is often the biggest win.

## Before you start

- **Kinds of state** — local, lifted, shared, global, URL and form state. See [[b4-state-kinds]].
- **`useReducer`** — a reducer function `(state, action) => newState` and `dispatch`. See [[b4-usereducer]].
- **Context** — providers, `useContext`, and why consumers re-render. See [[b4-context-api]] and [[b4-context-rerenders]].
- **Immutable updates** — returning new objects instead of mutating. See [[b4-state-immutability]].

## The intuition

Think about three ways an office shares information. A **notice board in each department** (context) is free and simple: whoever walks past sees it. But every time anything on the board changes, everyone in the department has to stop and re-read the whole board. A **central records office with forms and a logbook** (Redux) is formal: every change is a written request, filed in order, so you can always answer "who changed this and when?". It costs paperwork. A **shared spreadsheet where each person watches only their own cells** (Zustand) is quick and light: you get notified only when your cells change, without forms or a logbook unless you add them.

None is universally better. A small team with a few announcements does not need a records office. A bank does. The rest of this lesson makes that intuition precise.

## The decision ladder

Before comparing tools, recall the ladder from [[b4-state-kinds]]. Each rung is cheaper than the one below it, so stop at the first that works:

1. **Local state** — `useState` in the component.
2. **Lift** to the closest common parent and pass props.
3. **URL** — if the state should survive refresh or be shareable.
4. **Server-state library** — if the data comes from an API (TanStack Query, RTK Query). See [[b4-query-libraries]].
5. **Context** — for a feature subtree, or app-wide values that change rarely.
6. **External store** — Zustand, Redux Toolkit — for frequently changing client state read across the app, or when you need middleware and time-travel debugging.

Most of the "which library?" debate is about rung 6, and many apps never reach it. With server data in a query library and filters in the URL, what remains global is usually small: the current user, preferences, perhaps a cart.

## Context + Reducer {#b4-context-reducer}

**Context plus reducer** is a pattern that combines two built-in React features: `useReducer` holds a piece of state and the rules for changing it, and context makes that state and its `dispatch` function available to a whole subtree. It is React's own answer to "I need a small store for this feature" and requires no library.

Why combine them? Context alone only transports a value; the update logic still has to live somewhere. If you pass `setState` functions through context, every consumer can write any value, and the rules for valid updates are scattered across components. A **reducer** centralises those rules in one pure function: components describe *what happened* (`{ type: 'added', text }`) and the reducer decides *how state changes*. Context then delivers both the state and `dispatch` to whoever needs them.

Here is a complete task list using the pattern:

```jsx title="TasksContext.jsx"
const TasksStateContext = createContext(null);
const TasksDispatchContext = createContext(null);

let nextId = 3;
const initialTasks = [
  { id: 1, text: 'Read the lesson', done: true },
  { id: 2, text: 'Build the example', done: false },
];

function tasksReducer(tasks, action) {
  switch (action.type) {
    case 'added':
      return [...tasks, { id: action.id, text: action.text, done: false }];
    case 'toggled':
      return tasks.map((t) => (t.id === action.id ? { ...t, done: !t.done } : t));
    case 'deleted':
      return tasks.filter((t) => t.id !== action.id);
    default:
      throw new Error('Unknown action: ' + action.type);
  }
}

function TasksProvider({ children }) {
  const [tasks, dispatch] = useReducer(tasksReducer, initialTasks);
  return (
    <TasksStateContext.Provider value={tasks}>
      <TasksDispatchContext.Provider value={dispatch}>{children}</TasksDispatchContext.Provider>
    </TasksStateContext.Provider>
  );
}

function useTasks() {
  const tasks = useContext(TasksStateContext);
  if (tasks === null) throw new Error('useTasks must be used inside TasksProvider');
  return tasks;
}

function useTasksDispatch() {
  const dispatch = useContext(TasksDispatchContext);
  if (dispatch === null) throw new Error('useTasksDispatch must be used inside TasksProvider');
  return dispatch;
}

function AddTask() {
  const dispatch = useTasksDispatch();
  const [text, setText] = useState('');
  return (
    <form
      onSubmit={(e) => {
        e.preventDefault();
        if (!text.trim()) return;
        dispatch({ type: 'added', id: nextId++, text });
        setText('');
      }}
    >
      <input value={text} onChange={(e) => setText(e.target.value)} />
      <button>Add</button>
    </form>
  );
}

function TaskList() {
  const tasks = useTasks();
  const dispatch = useTasksDispatch();
  return (
    <ul>
      {tasks.map((t) => (
        <li key={t.id}>
          <label>
            <input
              type="checkbox"
              checked={t.done}
              onChange={() => dispatch({ type: 'toggled', id: t.id })}
            />
            {t.text}
          </label>{' '}
          <button onClick={() => dispatch({ type: 'deleted', id: t.id })}>Delete</button>
        </li>
      ))}
    </ul>
  );
}

function App() {
  return (
    <TasksProvider>
      <AddTask />
      <TaskList />
    </TasksProvider>
  );
}
```

Trace one interaction. The user types "Ship it" and submits. `AddTask` calls `dispatch({ type: 'added', id: 3, text: 'Ship it' })`. React calls `tasksReducer(currentTasks, action)`, which returns a *new* array with the task appended. The provider re-renders with the new array as the state context value; `TaskList` reads that context, so it re-renders and shows three tasks.

Several design choices here are deliberate, and each prevents a real problem:

**Two contexts, not one.** `dispatch` from `useReducer` is guaranteed to be the same function for the lifetime of the component. Putting it in its own context means components that only dispatch — like a toolbar button — never re-render when tasks change, because their context value never changes. If you put `{ tasks, dispatch }` in one context object, a new object is created on every render and *every* consumer re-renders on every change. Here, `AddTask` reads both contexts only because it is simplest; it re-renders when tasks change. A pure "Clear all" button using only `useTasksDispatch` would not.

**Custom hooks wrap the contexts.** Components call `useTasks()` instead of `useContext(TasksStateContext)`. That hides the implementation (you could swap in a store later without touching components) and throws a clear error if a component is rendered outside the provider.

**The reducer is pure and throws on unknown actions.** Because the reducer has no side effects, you can test it by calling it with plain objects. Throwing on an unknown type catches typos like `'toogled'` immediately instead of silently doing nothing.

**The provider is placed around the feature.** Wrap only the subtree that uses the tasks. The state then lives and dies with that feature.

The main limitation is the context re-render rule: every component that reads `TasksStateContext` re-renders whenever the array changes, even if it only displays the count. For a task list this is irrelevant. For a large, frequently changing state read by hundreds of components — a spreadsheet, a live trading view — it becomes the bottleneck, and you either split the state into many contexts or move to a store with selectors. See [[b4-context-performance]] and [[b4-reducer-patterns]].

> [!NOTE] Context is not a state manager
> Context is a transport: it carries a value down the tree. The state is held by `useState` or `useReducer` in the provider. That is why "context versus Redux" is slightly the wrong comparison: the real comparison is "`useReducer` delivered by context" versus "an external store delivered by subscriptions".

## Context vs Redux vs Zustand {#b4-context-redux-zustand}

This section compares the three most common ways to hold shared client state in React: **context** (usually with `useReducer`), **Redux Toolkit** (the official, modern way to write Redux), and **Zustand** (a small hook-based store). They differ less in what they can store than in *how components subscribe*, how much structure they impose, and what tooling comes with them.

### How each one notifies components

The most important technical difference is the subscription model.

**Context** pushes one value down the tree. When the provider's value changes (by `Object.is`), React re-renders every component that called `useContext` for it. A component reading only `user.name` re-renders when `user.lastSeen` changes. You fight this by splitting contexts and memoising values.

**Redux** and **Zustand** keep state in an object outside React. A component subscribes with a **selector**, a function from the whole state to the piece it needs:

```js title="selectors.js"
// The same idea in both libraries: pick what you need, re-render only when it changes.
// Redux Toolkit (react-redux)
const reduxCount = useSelector((state) => state.cart.items.length);
// Zustand
const zustandCount = useCartStore((state) => state.items.length);
```

This fragment shows the call shape only; it needs the libraries and a store, which the in-page runner does not provide. After every update, the library runs each subscribed component's selector and compares the new result with the old one using `Object.is`. Only components whose selected value changed re-render. A component showing the cart count ignores a change to an item's gift note. This is what "selectors limit re-renders" means.

That comparison has a sharp edge. If a selector builds a new object or array each time — `state => ({ a: state.a, b: state.b })` or `state => state.items.filter(...)` — the result is never `Object.is`-equal to the previous one, so the component re-renders after every update. In Zustand 5 a selector that returns a new reference on every call can even cause an infinite render loop. The fixes are to select primitives separately, use a shallow-equality helper (`shallowEqual` in react-redux, `useShallow` in Zustand) or memoised selectors. See [[b4-redux-selectors]].

### Side-by-side

| Concern | Context + `useReducer` | Redux Toolkit | Zustand |
|---|---|---|---|
| Install | Built in | `@reduxjs/toolkit` + `react-redux` | `zustand` (about 1 kB gzipped) |
| Where state lives | In a React component (the provider) | One external store | One or more external stores |
| Provider needed | Yes | Yes (`<Provider store>`) | No |
| Subscription | Whole value; all consumers re-render | Selectors; re-render on selected change | Selectors; re-render on selected change |
| Update style | `dispatch(action)` to a reducer | `dispatch(action)`; slices generate actions; Immer allows "mutating" syntax | Call functions stored in the state; `set` merges |
| Structure imposed | Whatever you build | Strong: slices, actions, reducers, middleware | Minimal |
| DevTools | React DevTools only | Redux DevTools built in: action log, diffs, time travel | Optional `devtools` middleware connects to Redux DevTools |
| Async logic | In components or custom hooks | Thunks, `createAsyncThunk`, listener middleware, RTK Query | Async functions in the store |
| Use outside React | No | Yes (`store.getState()`, `store.dispatch`) | Yes (`store.getState()`, `setState`) |
| Best fit | Feature-scoped state, rarely changing app values | Large apps, many developers, complex flows, auditability | Small to medium global state with minimal ceremony |

### What each costs you

**Context** costs nothing to install and is the right first choice for theme, locale, auth, and feature-scoped state such as a wizard or editor. Its cost appears with fast-changing data read widely: everything re-renders, and splitting into many providers becomes awkward. It also gives you no logbook of what changed.

**Redux Toolkit** costs concepts and some code: actions, reducers, slices, a store, a provider, selectors. In exchange you get a strict, predictable architecture — every change is a plain-object action processed by a pure reducer — which brings real benefits at scale. The Redux DevTools show every action with the state before and after, so "why is this value wrong?" becomes "scroll the log". Middleware gives a single place for logging, analytics and side effects. Large teams benefit from the enforced conventions: a new developer knows exactly where cart logic lives. RTK's `createSlice` and Immer removed most of the boilerplate that gave classic Redux its reputation. See [[b4-redux]] and [[b4-redux-toolkit]].

**Zustand** costs very little: one function call creates a store hook, actions are plain functions in the state, and there is no provider. You get selector-based subscriptions — the same render efficiency as Redux — with far less structure. The price of freedom is that conventions are up to you: nothing stops a team from scattering `setState` calls everywhere. Middleware (`devtools`, `persist`, `immer`) adds features à la carte. See [[b4-zustand]].

### Choosing

Ask these questions in order:

1. **Is it server data?** Use a query library, not any of these.
2. **Does it change rarely and get read widely** (theme, locale, user)? Context.
3. **Is it scoped to one feature's subtree?** Context + reducer around that subtree.
4. **Does it change often, get read across the app, and you want minimal setup?** Zustand.
5. **Is the app large, with many developers, complex update rules, a need for an audit trail of actions, or existing Redux code?** Redux Toolkit.

The choices are not exclusive. A common modern stack is TanStack Query for server data, the router for URL state, context for auth and theme, and *maybe* one small Zustand store. A large enterprise app might use Redux Toolkit with RTK Query for everything global. What matters is that each piece of data has one clear home.

> [!INTERVIEW] "Why not use Redux for everything?"
> A good answer: because most state is local, URL or server state, and putting it in a global store adds coupling, wider re-renders and code without benefit. Redux earns its cost when many distant components read and write the same client state and the team values a traceable action log.

### Other models worth knowing

Two other families appear in real codebases. **Atomic** libraries (Jotai, and the now-unmaintained Recoil) store state as many small independent atoms; components subscribe to exactly the atoms they use, which gives fine-grained updates without writing selectors. **State machines** (XState) model a flow as explicit states and transitions — `idle → submitting → success | error` — which makes impossible states unrepresentable and suits complex multi-step processes. **MobX** uses observable objects and tracks which properties a component reads, re-rendering automatically. Each solves the same subscription problem with a different mental model.

## Avoiding Unnecessary Global State {#b4-avoid-global-state}

**Avoiding unnecessary global state** means keeping app-wide stores small by giving each piece of data a narrower, more appropriate home. It matters because global state is the most expensive kind: it couples distant components, outlives the screens that use it, and makes changes harder to trace. Often the best state-management decision is not which store to choose but what to keep out of it.

### Why global state is expensive

Consider what happens when a value is global:

- **Anything can change it.** Finding why `selectedProductId` is wrong means searching the whole codebase for writers.
- **It outlives its screen.** Leave the edit page and come back to a different record: the old draft is still in the store unless someone remembered to clear it. These "stale leftovers" are among the most common global-state bugs.
- **It couples components.** Changing the shape of a global object touches every reader, often in unrelated features.
- **It is harder to test.** A component that reads a global store needs that store set up in tests; a component with props needs only props.
- **It can widen re-renders.** With context, every reader re-renders on any change; even with selectors, careless ones re-render too often.

None of this means global state is bad. It means each piece must pay for its cost.

### Where the state usually belongs instead

Audits of over-globalised apps find the same categories again and again:

| Found in the global store | Better home | Why |
|---|---|---|
| API responses (products, users, orders) | Server-state library | Caching, refetching, deduplication, loading/error states built in |
| Filters, sort, page, selected tab | URL | Shareable, refresh-proof, Back works |
| `isModalOpen`, `isDropdownOpen` | Local state | Only one component cares; should reset |
| Form drafts and validation errors | Local form state | Discarded on cancel; per-keystroke updates stay local |
| Values computable from other state | Computed during render | No sync bugs |
| Wizard answers | Context around the wizard | Lives and dies with the flow |

After this cleanup, a typical global store holds the authenticated user, user preferences, a few app-wide entities like a cart or open documents, and cross-cutting UI like a toast queue.

### Techniques

**Colocate.** Move state down to the lowest component that uses it ([[b4-state-colocation]]). If moving it down breaks nothing, it was never global.

**Derive instead of store.** If the store holds `items` and `itemCount`, delete `itemCount` and compute it. Every derived value you store is a bug waiting for one code path to forget to update it.

**Use composition to avoid drilling.** Much global state exists only because someone wanted to avoid passing props through layers. Passing elements as `children` or slot props often removes the layers instead:

```jsx title="Composition.jsx"
function Layout({ sidebar, children }) {
  // Layout neither knows nor cares about the user.
  return (
    <div style={{ display: 'flex', gap: 16 }}>
      <aside>{sidebar}</aside>
      <main>{children}</main>
    </div>
  );
}

function UserBadge({ user }) {
  return <strong>{user.name}</strong>;
}

function App() {
  const user = { name: 'Ada' }; // would come from auth in a real app
  // The page builds the badge itself; nothing is drilled through Layout.
  return (
    <Layout sidebar={<UserBadge user={user} />}>
      <p>Dashboard content</p>
    </Layout>
  );
}
```

`Layout` receives a ready-made element and places it. The `user` value travels directly from `App` to `UserBadge`, with no context and no store.

**Scope providers.** When you do need context, put the provider around the feature, not the app. State scoped to a route is automatically reset when the user leaves it.

**Separate server and client state.** The single most effective move. Once a query library handles fetched data, global stores often shrink to a handful of fields, and some teams find they no longer need a store at all. See [[b4-server-vs-client-state]].

### A test for each global field

For every field in a global store, ask:

1. How many unrelated features read or write it? If one, move it into that feature.
2. Should it survive leaving the screen? If not, it should not be global.
3. Is it fetched from a server? Then it belongs in the server cache.
4. Should a link reproduce it? Then it belongs in the URL.
5. Can it be computed from other state? Then compute it.

A field that survives all five questions has earned its place. The related lesson [[b4-excessive-global-state]] looks at the symptoms of over-globalised apps in more depth.

## How it works internally

The re-render difference between context and stores comes down to *where comparison happens*.

With **context**, React compares the provider's previous and next `value` with `Object.is`. If they differ, React finds every fiber that read this context (each fiber keeps a list of the contexts it depends on) and schedules it for update. The comparison is on the whole value; React does not know which field each consumer used.

With **external stores**, comparison happens per component. `react-redux`'s `useSelector` and Zustand's hook both build on React's `useSyncExternalStore`. On each store change the library calls every subscribed component's selector with the new state and compares the result with the last one. Only components whose selected result changed are scheduled to re-render. The cost moves from re-rendering to running selectors, which are usually tiny functions, so it is much cheaper. That is why selectors that allocate new objects defeat the optimisation: the comparison always reports "changed".

`useReducer`'s `dispatch` is stable because React creates it once per hook instance and keeps it on the fiber. Redux's `store.dispatch` and Zustand's action functions (created once in the store creator) are stable for the same reason, which is why dispatch-only components never need to re-render.

## In real systems

A realistic e-commerce front end might split state like this: TanStack Query for products, orders and the user profile; React Router search params for catalogue filters; a root `AuthContext` holding the session and a `ThemeContext`; a Zustand store for the cart, because the header badge, the product page and the cart drawer all read and update it frequently; and local state for everything else. A large internal tool with dozens of developers might instead standardise on Redux Toolkit with RTK Query, accepting more structure for consistency, DevTools tracing and shared middleware for analytics.

Migrations happen in both directions. Teams move from classic Redux to Redux Toolkit to cut boilerplate, from Redux to TanStack Query plus a little Zustand once they notice most of their store was cached API data, and from scattered context to a store when context re-renders show up in profiles.

## Trade-offs and alternatives

| Approach | Advantages | Disadvantages |
|---|---|---|
| Context + reducer | No dependency, centralised update rules, testable reducer, scoped lifetime | All consumers re-render on any change, no action log, manual splitting |
| Redux Toolkit | Predictable flow, excellent DevTools, middleware, conventions for large teams, RTK Query | More concepts and files, provider required, overkill for small apps |
| Zustand | Tiny, no provider, selectors, actions in the store, easy outside React | Few conventions, DevTools and persistence are opt-in middleware |
| Server-state library + local state | Removes most global state entirely | Needs a separate tool for the little true client state that remains |

**When to use** a global store: frequently changing client state shared by many unrelated components, or a need for action history, middleware or time travel. **When not to**: server data, URL-worthy state, single-feature state, form drafts, or anything you can derive.

## Common mistakes

**One giant context.** Putting user, theme, cart and notifications in one `AppContext` value means a new notification re-renders every component that reads the theme. Split by concern and by update frequency.

**Passing `{ state, dispatch }` as a fresh object.** A new object each render defeats `dispatch`'s stability. Use two contexts, or memoise the value.

**Choosing Redux by default.** Reaching for Redux before you have state that needs it adds ceremony everywhere. Start with the ladder; adopt a store when a concrete problem appears.

**Selectors that return new objects.** `useStore(s => ({ a: s.a, b: s.b }))` re-renders on every store change (and in Zustand 5 can loop). Select separately or use a shallow-equality helper.

**Caching API data in a client store by hand.** You end up re-implementing loading flags, staleness and refetching. Use a server-state library.

**Never cleaning up global state.** Leaving per-screen data in a store causes the next screen to show stale values. Scope it, or reset it on exit.

## Interview perspective

**"When would you choose Redux over context?"** Talk about update frequency and scope: context re-renders all consumers, so it suits rarely changing values; Redux's selectors re-render only affected components. Add the non-performance reasons: DevTools action history, middleware, and conventions for large teams. Mention RTK, not hand-written Redux.

**"How does Zustand differ from Redux?"** Both are external stores with selector subscriptions. Zustand has no provider, no action objects or reducers by default (actions are functions in the store), and minimal structure. Redux imposes a unidirectional action → reducer flow that makes changes traceable.

**"Our app has 200 fields in Redux and it is slow and hard to change. What do you do?"** Audit with the five questions above: move server data to a query library, filters to the URL, UI flags to local state, remove derived fields, and fix selectors that allocate. A strong answer shows that shrinking the store beats switching libraries.

**"How would you implement a small store without a library?"** Context with `useReducer` and separate state and dispatch contexts, or a module-level store plus `useSyncExternalStore`.

## Practice

1. Extend the tasks example with a "Clear completed" button that uses only `useTasksDispatch`. Add a `console.log` in each component and confirm the button does not re-render when you toggle a task.
2. Merge the two contexts into one `{ tasks, dispatch }` value without `useMemo` and observe which components now re-render. Then fix it with `useMemo` and explain why two contexts are still better for dispatch-only components.
3. List every piece of state in an app you know. For each, apply the five-question test and write where it should live.
4. Write a one-paragraph recommendation for a 3-person team building a dashboard with live prices shown in many widgets. Justify the choice.

```quiz
Q: In the context-plus-reducer pattern, why put `dispatch` in its own context?
- [ ] Because `dispatch` cannot be stored in an object
- [x] `dispatch` never changes, so components that only dispatch never re-render when state changes
- [ ] Because React forbids reading two values from one context
- [ ] So that the reducer can run inside the dispatch context
> `useReducer` returns the same `dispatch` function on every render. A context holding only `dispatch` therefore never changes value, and its consumers are not re-rendered by state updates. If `dispatch` shares an object with the state, every state change creates a new object and re-renders every consumer.
```

```quiz
Q: A component reads a cart count. With which approach does it avoid re-rendering when an unrelated cart field changes?
- [ ] Context holding the whole cart object
- [x] A Redux or Zustand selector that returns `state.cart.items.length`
- [ ] Context holding the whole cart, wrapped in `useMemo`
- [ ] Any approach, because React skips unchanged components automatically
> Store selectors compare the selected result with `Object.is`; the count is unchanged, so the component is skipped. Context compares the whole value, and `useMemo` only stops a new object being created when nothing changed — when a cart field changes, a new value is created and all consumers re-render.
```

```quiz
Q: Which item most clearly does NOT belong in a global store?
- [ ] The signed-in user's id and roles
- [ ] The user's chosen colour theme
- [x] Whether the "Edit profile" modal is open
- [ ] A notification queue shown by a toast component
> A modal's open flag is used by one component and should reset when the screen changes, so it is local state. The user, theme and toast queue are read by many unrelated parts of the app, which is what global state is for.
```

## Quick revision {#quick-revision}

- Decision ladder: local → lift → URL → server-state library → context → external store. Stop at the first rung that fits.
- **Context + reducer:** `useReducer` for update rules, context for delivery; separate state and dispatch contexts (dispatch is stable); custom hooks with a missing-provider error; provider scoped to the feature.
- **Context re-render rule:** any change to the provider value re-renders all consumers; no per-field subscription.
- **Stores (Redux, Zustand):** state outside React; selectors compared with `Object.is`; only changed selections re-render; selectors returning new objects defeat this (use shallow helpers or memoised selectors).
- **Redux Toolkit:** structure, action log, DevTools time travel, middleware, team conventions; more concepts.
- **Zustand:** tiny, no provider, actions as functions, opt-in middleware (`devtools`, `persist`, `immer`); few conventions.
- **Avoid global state:** server data → query library; filters → URL; UI flags and form drafts → local; derived values → compute; wizard data → scoped context.
- Five questions per global field: how many features use it, should it survive navigation, is it server data, should a link reproduce it, can it be derived.

## Key takeaways {#key-takeaways}

- Choose state tools by the data's readers, writers and update frequency, not by fashion.
- Context with a reducer is a capable built-in store for feature-scoped or rarely changing state; split state and dispatch contexts.
- Redux Toolkit and Zustand both use selector subscriptions, so they re-render less than context for frequently changing data; they differ mainly in structure and tooling.
- Redux Toolkit pays off in large apps and teams that value traceable actions and middleware; Zustand suits small to medium global state with little ceremony.
- The most effective optimisation is usually shrinking global state: move server, URL, local and derived data to their proper homes.
