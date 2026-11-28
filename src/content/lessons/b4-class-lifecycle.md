---
summary: Class components react to being mounted, updated and removed through lifecycle methods that React calls at fixed moments. You will learn what each method is for, the exact order React calls them in, how to skip renders with shouldComponentUpdate and PureComponent, and how error boundaries catch crashes — the knowledge needed to maintain and migrate legacy React code.
difficulty: intermediate
minutes: 55
objectives:
  - Trace the order in which React calls class lifecycle methods during mount, update and unmount
  - Implement subscriptions correctly with componentDidMount, componentDidUpdate and componentWillUnmount
  - Explain how shouldComponentUpdate and PureComponent skip renders and debug the stale UI they can cause
  - Build an error boundary with getDerivedStateFromError and componentDidCatch and state what it cannot catch
  - Translate each lifecycle method into its Hooks equivalent
---

## Introduction

A component on screen goes through a life: it appears (**mounts**), changes as its props or state change (**updates**), and eventually disappears (**unmounts**). Real components need to do work at those moments. A chat window must connect to a server when it appears, reconnect when the user switches rooms, and disconnect when it closes — otherwise it leaks connections and keeps receiving messages for a room no one is looking at.

In function components that work is written with `useEffect` and its cleanup function ([[b4-useeffect]]). Class components use **lifecycle methods**: methods with reserved names that React calls on the instance at specific points. `componentDidMount` runs after the component first appears on screen, `componentDidUpdate` after each update, `componentWillUnmount` just before it is removed. A few more let a class skip unnecessary renders, capture information from the DOM before it changes, and catch errors thrown by its children.

You need this vocabulary for three practical reasons. Legacy codebases are full of these methods, and most class-component bugs — leaks, stale data, infinite loops, screens that do not update — live in them. Migrations to Hooks require translating each method correctly, and the translation is not one-to-one. And **error boundaries** still have to be written as classes in React 19, so even a modern codebase contains at least one.

This lesson assumes you can already read a class component — `this.props`, `this.state`, `setState`, the constructor — as taught in [[b4-legacy-classes]].

## Before you start

- **Reading class components** — `this.props`, `this.state` and `setState`. See [[b4-legacy-classes]].
- **The render and commit phases** — React first calls render to compute the UI, then commits changes to the DOM. See [[b4-render-phase]] and [[b4-rendering-lifecycle]].
- **Effects and cleanup** — what `useEffect` and its cleanup do, so the Hooks translations make sense. See [[b4-useeffect]] and [[b4-effect-cleanup]].

## The intuition

Think of the lifecycle methods as hooks (lowercase) that React leaves at fixed points in a timeline. React owns the timeline; your class fills in whichever slots it needs and ignores the rest.

The timeline has two phases with very different rules. In the **render phase**, React calls `render` (and a few methods around it) to work out what the UI should look like. This phase must be pure — no network calls, no subscriptions, no DOM changes — because React may run it more than once, pause it, or throw the result away. In the **commit phase**, React applies the changes to the DOM and then calls the `componentDid…` methods. By then the DOM is real and stable, so this is where side effects go.

```mermaid title="Class lifecycle: which methods run in which phase"
flowchart TB
  subgraph Mount
    M1["constructor"] --> M2["static getDerivedStateFromProps"] --> M3["render"] --> M4["componentDidMount"]
  end
  subgraph Update
    U1["static getDerivedStateFromProps"] --> U2["shouldComponentUpdate"] --> U3["render"] --> U4["getSnapshotBeforeUpdate"] --> U5["componentDidUpdate"]
  end
  subgraph Unmount
    X1["componentWillUnmount"]
  end
```

Everything up to and including `render` is render phase. `getSnapshotBeforeUpdate` runs during commit, just before the DOM is changed. The `componentDid…` methods and `componentWillUnmount` run in the commit phase.

## The full order, observed

Here is a component that logs from every method, so you can see the order rather than memorise it.

```jsx title="LifecycleLogger.jsx"
class Logger extends React.Component {
  constructor(props) {
    super(props);
    console.log('constructor');
    this.state = { n: 0 };
  }
  static getDerivedStateFromProps() {
    console.log('getDerivedStateFromProps');
    return null; // null means "no state change"
  }
  componentDidMount() {
    console.log('componentDidMount');
  }
  shouldComponentUpdate() {
    console.log('shouldComponentUpdate');
    return true;
  }
  getSnapshotBeforeUpdate() {
    console.log('getSnapshotBeforeUpdate');
    return 42;
  }
  componentDidUpdate(prevProps, prevState, snapshot) {
    console.log('componentDidUpdate', prevState.n, '->', this.state.n, 'snapshot', snapshot);
  }
  componentWillUnmount() {
    console.log('componentWillUnmount');
  }
  render() {
    console.log('render', this.state.n);
    return <button onClick={() => this.setState({ n: this.state.n + 1 })}>{this.state.n}</button>;
  }
}

function App() {
  return <Logger />;
}
```

Mounting, clicking once, then removing the component prints:

```output
constructor
getDerivedStateFromProps
render 0
componentDidMount
getDerivedStateFromProps
shouldComponentUpdate
render 1
getSnapshotBeforeUpdate
componentDidUpdate 0 -> 1 snapshot 42
componentWillUnmount
```

Two methods here are rarely needed. **`static getDerivedStateFromProps(props, state)`** runs before every render and returns an object to merge into state (or `null`). It is static, so it has no `this` and cannot cause side effects; it exists for the rare state that must track props, and React's own documentation advises avoiding it ([[b4-derived-state]]). **`getSnapshotBeforeUpdate(prevProps, prevState)`** runs after render but before the DOM is updated; whatever it returns is passed to `componentDidUpdate` as the third argument. Its classic use is reading a chat list's scroll height before new messages are inserted, so `componentDidUpdate` can restore the scroll position afterwards.

> [!NOTE] Strict mode in development
> Inside `<StrictMode>`, React 18 and 19 call the constructor, `render`, `getDerivedStateFromProps` and `shouldComponentUpdate` twice in development, and after mounting they simulate an unmount and remount: `componentDidMount`, `componentWillUnmount`, `componentDidMount`. This is deliberate. It exposes impure render code and missing cleanup ([[b4-strict-mode-double-run]]). Production runs each method once.

## componentDidMount {#b4-component-did-mount}

**`componentDidMount()`** is called once, immediately after the component has been rendered and its DOM nodes have been inserted into the page. It is the class component's place for **setup side effects**: fetching data, subscribing to a store or WebSocket, starting a timer, measuring a DOM node, or initialising a non-React library on a DOM element.

It exists because none of those can safely happen earlier. The constructor and `render` run in the render phase, which must stay pure and may be repeated or discarded. By the time `componentDidMount` runs, the component has really appeared, its DOM nodes exist (so refs are attached), and it is safe to start work that needs undoing later.

```jsx title="Clock.jsx"
class Clock extends React.Component {
  state = { now: new Date() };

  componentDidMount() {
    // Store the ID on the instance: it does not affect rendering
    this.intervalId = setInterval(() => {
      this.setState({ now: new Date() });
    }, 1000);
  }

  componentWillUnmount() {
    clearInterval(this.intervalId);
  }

  render() {
    return <p>{this.state.now.toLocaleTimeString()}</p>;
  }
}
```

When `Clock` mounts, the interval starts and the time ticks every second. The interval ID is an **instance field**, not state, because changing it should not cause a render. The matching cleanup in `componentWillUnmount` is not optional; without it, the interval keeps calling `setState` on a removed component forever.

### Data fetching

The traditional pattern for loading data is to start the request in `componentDidMount` and store the result in state:

```jsx title="UserProfile.jsx"
class UserProfile extends React.Component {
  state = { user: null, error: null };

  componentDidMount() {
    this.controller = new AbortController();
    fetch(`/api/users/${this.props.userId}`, { signal: this.controller.signal })
      .then(res => res.json())
      .then(user => this.setState({ user }))
      .catch(error => {
        if (error.name !== 'AbortError') this.setState({ error });
      });
  }

  componentWillUnmount() {
    this.controller.abort(); // stop the request if the user navigates away
  }

  render() {
    if (this.state.error) return <p>Could not load the profile.</p>;
    if (!this.state.user) return <p>Loading…</p>;
    return <h2>{this.state.user.name}</h2>;
  }
}
```

The first render shows "Loading…" because the request has not started yet when `render` runs. This snippet needs a server at `/api/users/…`, so it is not run here. Notice what it does *not* handle: if `userId` changes while the component stays mounted, nothing refetches. That is the job of `componentDidUpdate`, and forgetting it is one of the most common class bugs. Modern code usually leaves fetching to a data library or framework ([[b4-fetching-in-effects]]).

### Calling `setState` in `componentDidMount`

Calling `setState` synchronously in `componentDidMount` is allowed. It triggers an extra render, but React performs it before the browser paints, so the user never sees the intermediate state. That makes it useful for layout measurement — render, measure a DOM node, then re-render with the measured size, like a tooltip that positions itself. It costs an extra render, so do not use it for values you could compute in the constructor.

**Hooks equivalent:** `useEffect(() => { …setup…; return () => …cleanup… }, [])` covers mount plus unmount, and `useLayoutEffect` for synchronous measurement ([[b4-uselayouteffect]]). Note the important difference: an effect with dependencies also re-runs when they change, so one effect replaces `componentDidMount`, the relevant part of `componentDidUpdate`, *and* `componentWillUnmount` together.

## componentDidUpdate {#b4-component-did-update}

**`componentDidUpdate(prevProps, prevState, snapshot)`** is called after every update has been committed to the DOM — that is, after each re-render except the first. It receives the props and state from *before* the update, so the method can compare old and new and react only to what changed. Its main uses are keeping a side effect in sync with props (refetching when an ID changes, reconnecting when a room changes) and DOM work that depends on the new output.

The comparison is the heart of it. A component re-renders for many reasons — its parent re-rendered, an unrelated state field changed, context changed — and `componentDidUpdate` runs after every one of them. Without a check, the side effect would repeat on every render.

```jsx title="ChatRoom.jsx"
function connect(roomId) {
  console.log('connect', roomId);
  return { disconnect: () => console.log('disconnect', roomId) };
}

class ChatRoom extends React.Component {
  componentDidMount() {
    this.connection = connect(this.props.roomId);
  }

  componentDidUpdate(prevProps) {
    // Only reconnect when the room actually changed, not on every re-render
    if (prevProps.roomId !== this.props.roomId) {
      this.connection.disconnect();
      this.connection = connect(this.props.roomId);
    }
  }

  componentWillUnmount() {
    this.connection.disconnect();
  }

  render() {
    return <h2>Room: {this.props.roomId}</h2>;
  }
}
```

Suppose the parent renders `<ChatRoom roomId="general" theme="dark" />`, then changes only `theme` to `"light"`, then changes `roomId` to `"music"`, then removes the component. The log is:

```output
connect general
disconnect general
connect music
disconnect music
```

The theme change re-rendered `ChatRoom` and called `componentDidUpdate`, but the check found the room unchanged, so nothing reconnected. This component shows the classic class shape: **the same logic split across three methods**. Connect appears in mount and update; disconnect appears in update and unmount. Forget the update half and the component stays connected to the wrong room when the prop changes. That scattering is one of the main reasons Hooks were introduced; the Hooks version is one effect:

```jsx title="ChatRoomHooks.jsx"
function ChatRoom({ roomId }) {
  useEffect(() => {
    const connection = connect(roomId);
    return () => connection.disconnect();
  }, [roomId]); // re-run only when roomId changes
  return <h2>Room: {roomId}</h2>;
}
```

### The infinite-loop trap

Calling `setState` in `componentDidUpdate` without a condition causes an update, which calls `componentDidUpdate` again, which calls `setState` again. React stops the loop after a fixed depth and throws "Maximum update depth exceeded". Every `setState` here must sit behind a comparison that becomes false once the state has caught up ([[b4-infinite-effect-loops]]).

### Race conditions when refetching

If `componentDidUpdate` refetches when `userId` changes, a slow response for the old ID can arrive after the fast response for the new one and overwrite it. Abort the previous request before starting the next, or check on arrival that the response still matches `this.props.userId` ([[b4-effect-race-conditions]]). Here reading `this.props` late is exactly what you want: it gives the *current* ID to compare against.

> [!TIP] Comparing objects
> `prevProps.filters !== this.props.filters` compares references. If the parent creates a new `filters` object on every render, the check is always true. Compare the specific primitive fields you depend on, such as `prevProps.filters.page !== this.props.filters.page`.

## componentWillUnmount {#b4-component-will-unmount}

**`componentWillUnmount()`** is called once, just before React removes the component's DOM and discards the instance. It is where the class undoes whatever it set up: clearing intervals and timeouts, removing event listeners added to `window` or `document`, unsubscribing from stores and sockets, aborting in-flight requests, and destroying third-party widgets attached to its DOM nodes.

Its importance comes from what happens without it. React frees the component, but anything the component handed to the outside world keeps a reference to it. A `window` listener keeps calling a method of a dead instance. An interval keeps calling `setState`, which React ignores — React 18 removed the old "setState on an unmounted component" warning because it was usually a false alarm — but the timer itself keeps running and keeps the instance in memory. In a single-page application where users open and close views for hours, those leaks accumulate.

```jsx title="WindowWidth.jsx"
class WindowWidth extends React.Component {
  state = { width: window.innerWidth };

  // Arrow field: the same function object is used to add and remove the listener
  handleResize = () => this.setState({ width: window.innerWidth });

  componentDidMount() {
    window.addEventListener('resize', this.handleResize);
  }

  componentWillUnmount() {
    window.removeEventListener('resize', this.handleResize);
  }

  render() {
    return <p>Window width: {this.state.width}px</p>;
  }
}
```

The arrow class field matters. `removeEventListener` only removes a listener if it receives **the same function object** that was added. Writing `window.addEventListener('resize', () => this.handleResize())` in mount and repeating the arrow in unmount creates two different functions, so the removal silently does nothing. Storing the function once on the instance avoids that.

A good habit for reading or reviewing class code is to **pair every setup with its teardown**: for each subscribe in `componentDidMount` (and `componentDidUpdate`), find the matching unsubscribe in `componentWillUnmount`. A missing pair is a leak. Strict mode's simulated unmount-and-remount in development is designed to make missing cleanups visible, for example as two active connections.

Two rules: `componentWillUnmount` should not call `setState`, because the component will never render again, and it must not assume the DOM is still interactive — it runs during the commit that removes it.

**Hooks equivalent:** the function returned from `useEffect` ([[b4-effect-cleanup]]). An effect's cleanup also runs before the effect re-runs when dependencies change, which covers the "tear down the old room" half of `componentDidUpdate` as well.

## shouldComponentUpdate {#b4-should-component-update}

**`shouldComponentUpdate(nextProps, nextState)`** lets a class component tell React whether it needs to re-render. React calls it before each re-render (not the first), passing the incoming props and state, while `this.props` and `this.state` still hold the current ones. Returning `false` skips `render`, `getSnapshotBeforeUpdate` and `componentDidUpdate` for this update, and React reuses the previous output. Returning `true` (the default) renders as usual.

It exists because a React component re-renders whenever its parent does, even if its own props are unchanged ([[b4-why-rerenders]]). Usually that is cheap. For an expensive subtree — a chart with thousands of points, a large table row list — skipping work whose result would be identical can make a visible difference.

```jsx title="Price.jsx"
class Price extends React.Component {
  shouldComponentUpdate(nextProps) {
    return nextProps.amount !== this.props.amount;
  }

  render() {
    console.log('render Price', this.props.amount, this.props.currency);
    return (
      <span>
        {this.props.amount} {this.props.currency}
      </span>
    );
  }
}
```

The parent renders `<Price amount={10} currency="USD" />`, then `<Price amount={10} currency="EUR" />`, then `<Price amount={12} currency="EUR" />`. The log:

```output
render Price 10 USD
render Price 12 EUR
```

The second render was skipped. That saved work, but it also shows the danger. **The screen still said "USD" after the currency changed to EUR**, because the check forgot a prop that `render` uses. That is the defining bug of `shouldComponentUpdate`: the method and `render` must agree on every input, and they drift apart as people add props without updating the check. The result is UI that silently fails to update.

A few more rules govern its use:

- It must be **fast**. A deep comparison of large objects can cost more than the render it avoids.
- It is a **performance hint, not a guarantee**. React's documentation reserves the right to treat a `false` as a suggestion in future, so never rely on it for correctness, such as preventing a side effect.
- It only skips this component's render when React is propagating a parent's update. Context changes still reach descendants that read the context, and the component's own `setState` still calls the method, so it can block those updates too.
- `forceUpdate()` bypasses it entirely.

**Hooks equivalent:** wrap a function component in `React.memo` ([[b4-react-memo]]). Note that `memo`'s optional comparison function returns `true` when props are *equal* (skip), the opposite of `shouldComponentUpdate`, which returns `true` to *render*. In React 19 projects using the React Compiler, much of this memoisation is automatic ([[b4-automatic-memoization]]).

## PureComponent {#b4-pure-component}

**`React.PureComponent`** is a base class identical to `React.Component` except that it comes with a built-in `shouldComponentUpdate` that does a **shallow comparison** of props and state. If every prop and every state field is the same by `Object.is` as before, the component skips re-rendering. You opt in by extending it instead of `Component`:

```jsx title="PureRows.jsx"
class Row extends React.Component {
  render() {
    console.log('render Row', this.props.label);
    return <li>{this.props.label}</li>;
  }
}

class PureRow extends React.PureComponent {
  render() {
    console.log('render PureRow', this.props.label);
    return <li>{this.props.label}</li>;
  }
}

class List extends React.Component {
  state = { ticks: 0 };

  render() {
    return (
      <ul onClick={() => this.setState({ ticks: this.state.ticks + 1 })}>
        <Row label="a" />
        <PureRow label="b" />
        <PureRow label="c" style={{}} />
      </ul>
    );
  }
}

function App() {
  return <List />;
}
```

The first render logs all three rows. After clicking the list (which re-renders `List`), the log adds:

```output
render Row a
render PureRow c
```

`Row` is a plain component, so it re-renders with its parent. `PureRow b` receives props equal to last time, so it is skipped. `PureRow c` re-renders even though nothing meaningful changed: `style={{}}` creates a **new object** on every render, and a shallow comparison sees a different reference. The same happens with inline arrow functions (`onClick={() => …}`) and inline arrays. That is why class code written for `PureComponent` binds handlers once as instance fields and hoists constant objects out of `render`.

### Shallow means references

"Shallow" means React compares each top-level prop and state value by reference, not their contents. That has a sharp consequence when state is mutated:

```jsx title="MutationBug.jsx"
class Items extends React.PureComponent {
  render() {
    return <p>{this.props.items.length} items</p>;
  }
}

class Owner extends React.Component {
  state = { items: ['x'] };

  addWrong = () => {
    this.state.items.push('y'); // same array, mutated
    this.setState({ items: this.state.items });
  };

  addRight = () => {
    this.setState(prev => ({ items: [...prev.items, 'y'] })); // new array
  };

  render() {
    return (
      <>
        <Items items={this.state.items} />
        <button onClick={this.addWrong}>Add (wrong)</button>
        <button onClick={this.addRight}>Add (right)</button>
      </>
    );
  }
}

function App() {
  return <Owner />;
}
```

Clicking "Add (wrong)" leaves the text at "1 items": `Owner` re-renders, but `Items` receives the same array reference and skips. Clicking "Add (right)" then shows "3 items", because the new array is a new reference and the earlier push is now visible too. Mutation plus `PureComponent` is a classic source of "the screen did not update" bugs; the cure is immutable updates ([[b4-state-immutability]]).

Use `PureComponent` for components that render often with the same props, whose props are primitives or stable references. Do not define your own `shouldComponentUpdate` on a `PureComponent`; React warns, because the two conflict. The function-component counterpart is `React.memo`, which applies the same shallow comparison to props.

## Error-Boundary Lifecycle Methods {#b4-error-lifecycle}

An **error boundary** is a class component that catches JavaScript errors thrown while rendering its descendants, and shows a fallback UI instead of letting the whole application crash. It is defined by implementing one or both of two lifecycle methods: **`static getDerivedStateFromError(error)`**, which returns state that switches the component into its fallback, and **`componentDidCatch(error, info)`**, which performs side effects such as reporting the error.

Why they are needed: since React 16, an error thrown during rendering that no boundary catches **unmounts the entire root**. React's reasoning is that showing a half-broken UI (a payment page that rendered the wrong amount, say) is worse than showing nothing. A boundary limits the damage to one subtree — a broken sidebar widget shows "Something went wrong" while the rest of the page keeps working. In React 19 there is still no Hook equivalent, so this is the one job that still requires writing a class ([[b4-error-boundaries]]).

```jsx title="ErrorBoundary.jsx"
class ErrorBoundary extends React.Component {
  state = { error: null };

  static getDerivedStateFromError(error) {
    // Render phase: return state only, no side effects
    return { error };
  }

  componentDidCatch(error, info) {
    // Commit phase: safe to log or report
    console.log('caught:', error.message);
    // info.componentStack shows which components were rendering
  }

  render() {
    if (this.state.error) {
      return <p>Something went wrong.</p>;
    }
    return this.props.children;
  }
}

function Profile({ user }) {
  return <p>{user.name}</p>; // throws when user is null
}

function App() {
  return (
    <ErrorBoundary>
      <Profile user={null} />
    </ErrorBoundary>
  );
}
```

The page shows "Something went wrong." and the console prints:

```output
caught: Cannot read properties of null (reading 'name')
```

In development React also logs the caught error itself to the console (in React 19 through the root's `onCaughtError` option, which defaults to `console.error`), so you will see that report as well.

### Why two methods

The split mirrors the two phases. **`getDerivedStateFromError`** runs during the render phase, as soon as a descendant throws. It is static and must be pure: it receives the error and returns a state update, and React immediately re-renders the boundary with the fallback. **`componentDidCatch`** runs later, in the commit phase, so side effects are safe: sending the error and `info.componentStack` to a reporting service such as Sentry ([[b4-error-reporting]]). You can call `setState` in `componentDidCatch` to show a fallback, but that renders the broken tree first and is a legacy pattern; use `getDerivedStateFromError` for the fallback.

`getDerivedStateFromError` may be called more than once for one failure: in React 18 and 19, when rendering throws, React retries the render once synchronously before handing the error to the boundary, so keep it pure.

### What boundaries catch and miss

A boundary catches errors thrown in its **descendants** during rendering, in lifecycle methods, and in constructors ([[b4-error-boundary-catches]]). It does **not** catch errors in:

| Not caught | Why | What to do |
|---|---|---|
| Event handlers | They run outside rendering; React knows nothing failed during render | `try`/`catch` in the handler, put the error in state |
| Asynchronous code (`setTimeout`, promise callbacks) | Runs later, outside React's call stack | Catch it, then `setState` the error; a state update that throws during render is caught |
| Server-side rendering | Boundaries are a client rendering mechanism | Framework-level error handling |
| The boundary itself | It cannot render its own fallback if its render is what broke | Wrap it in another boundary |

Details in [[b4-error-boundary-misses]].

### Recovering

Once a boundary shows its fallback it stays there. To let the user retry, reset the state (`this.setState({ error: null })` from a "Try again" button), or give the boundary a `key` that changes — for example the current route — so React mounts a fresh one ([[b4-error-recovery]]). Many teams use the `react-error-boundary` package, which wraps this class in a function-friendly API; under the hood it is exactly these two methods.

## How it works internally

React keeps a **fiber** for each mounted component ([[b4-reconciliation]]). For a class, the fiber holds the instance. During the render phase React walks the tree: for a class fiber it runs `getDerivedStateFromProps`, then `shouldComponentUpdate` (or the shallow comparison for `PureComponent`); if that allows it, it processes the state queue and calls `render`. It also records flags on the fiber — "this needs `componentDidMount`", "this needs `componentDidUpdate`" — rather than calling those methods immediately.

During the commit phase React applies DOM changes in three passes. Before mutation it calls `getSnapshotBeforeUpdate`. During mutation it inserts, updates and removes DOM nodes, calling `componentWillUnmount` for removed components. After mutation (the "layout" pass) it attaches refs and calls `componentDidMount` and `componentDidUpdate`, **children before parents** — a parent's `componentDidMount` can rely on its children's DOM being ready. These run synchronously before the browser paints, which is why class lifecycle methods behave like `useLayoutEffect`, not `useEffect`. `useEffect` runs after paint.

When rendering throws, React walks up from the failing fiber to the nearest class with `getDerivedStateFromError`, renders it with the new state, and schedules its `componentDidCatch` for the commit.

## In real systems

You will see a few recurring shapes in legacy code. **Data containers** fetch in `componentDidMount`, refetch in `componentDidUpdate` behind an ID comparison, and abort in `componentWillUnmount`. **Integration wrappers** create a chart, map or rich-text editor on a ref in `componentDidMount`, push prop changes into it in `componentDidUpdate`, and destroy it in `componentWillUnmount` — a pattern that is still reasonable today. **Performance layers** extend `PureComponent` for list rows. And almost every app has one or more **error boundaries** at the root and around risky widgets.

When migrating, translate by *concern*, not by method name: gather each setup and its matching update and teardown into one `useEffect`. Translating method by method (one effect "for mount", another "for update") reproduces the scattering Hooks were meant to remove.

| Class | Hooks equivalent |
|---|---|
| `componentDidMount` + `componentWillUnmount` | `useEffect(fn, [])` with cleanup |
| `componentDidUpdate` comparing `prevProps.x` | `useEffect(fn, [x])` |
| `getSnapshotBeforeUpdate` | No direct Hook; `useLayoutEffect` with a ref covers most cases |
| `shouldComponentUpdate` / `PureComponent` | `React.memo`, `useMemo` |
| `getDerivedStateFromError` / `componentDidCatch` | None; keep a class (or use a library wrapper) |

## Trade-offs and alternatives

Lifecycle methods are **explicit** — a reader sees exactly when code runs — and map well onto how React actually commits. Their cost is that one feature's code is spread across several methods and duplicated between mount and update, which invites bugs when only one half is updated. Effects synchronise with props declaratively; you state the dependencies and React decides when to run setup and cleanup.

`shouldComponentUpdate` gives total control over re-rendering but is easy to get wrong; `PureComponent` is safer but only effective with immutable data and stable references. Measure with the React Profiler before adding either ([[b4-profiling-render-performance]]).

## Common mistakes

**Missing the update half.** Setup in `componentDidMount` that depends on a prop, with no `componentDidUpdate`, shows stale data when the prop changes.

**Unconditional `setState` in `componentDidUpdate`.** Causes "Maximum update depth exceeded". Always compare with `prevProps` or `prevState` first.

**No cleanup.** Every listener, timer and subscription created in mount needs a teardown in `componentWillUnmount`, using the same function reference.

**Side effects in `render` or the constructor.** They run twice in strict mode and may run for renders that never commit. Move them to `componentDidMount`.

**A `shouldComponentUpdate` that ignores a prop.** The UI stops updating for that prop. Prefer `PureComponent` or `React.memo`.

**Mutating data passed to a `PureComponent`.** The reference does not change, so the component skips. Create new objects and arrays.

**Expecting a boundary to catch event-handler errors.** It will not; handle them with `try`/`catch`.

## Interview perspective

"Walk me through the class lifecycle." Give the three phases with their methods in order, and mention the render/commit split: render-phase methods must be pure, side effects go in `componentDidMount`/`componentDidUpdate`, cleanup in `componentWillUnmount`.

"How do you translate `componentDidUpdate` into Hooks?" A strong answer says the dependency array replaces the `prevProps` comparison, and that one effect usually replaces a mount/update/unmount trio.

"What is the difference between `Component` and `PureComponent`?" `PureComponent` implements `shouldComponentUpdate` with a shallow comparison. Follow-up: when does it fail? With mutated data (false negatives) and new inline objects or functions (wasted renders).

"Why must error boundaries be classes, and what do they not catch?" There is no Hook for `getDerivedStateFromError`/`componentDidCatch`; they miss event handlers, async code, SSR and their own errors.

```quiz
Q: A class subscribes to `this.props.roomId` in `componentDidMount` and unsubscribes in `componentWillUnmount`, with no `componentDidUpdate`. What happens when the parent changes `roomId`?
- [ ] React remounts the component, so it resubscribes automatically
- [x] The component stays subscribed to the old room
- [ ] React throws a warning and stops rendering
> A prop change is an update, not a remount, so neither `componentDidMount` nor `componentWillUnmount` runs. Only `componentDidUpdate` sees the change, and without it the subscription is stale. React only remounts when the component's type or `key` changes.
```

```quiz
Q: A `PureComponent` child receives `options={{ dense: true }}` written inline in the parent's `render`. What happens when the parent re-renders?
- [ ] The child skips rendering because `dense` is still `true`
- [x] The child re-renders, because the object literal is a new reference each time
- [ ] The child throws because objects cannot be compared
> `PureComponent` compares props shallowly with `Object.is`, which checks references for objects. A literal in `render` creates a new object every render, so the comparison fails even though the contents are equal. Hoist the object out of `render` or store it on the instance.
```

```quiz
Q: Which method should an error boundary use to switch to its fallback UI?
- [x] `static getDerivedStateFromError`, because it runs during rendering and returns state
- [ ] `componentDidCatch`, because it runs first
- [ ] `componentWillUnmount`, because the failing child is removed
> `getDerivedStateFromError` runs in the render phase right after a descendant throws and its returned state renders the fallback immediately. `componentDidCatch` runs later, in the commit phase, and is meant for side effects such as reporting.
```

## Practice

1. Rewrite `ChatRoom` as a function component and confirm the same log for the same sequence of props.
2. Add `getSnapshotBeforeUpdate` to a message list so it keeps the scroll position pinned to the bottom when new messages arrive, but not when the user has scrolled up.
3. Fix `Price` so it updates correctly, then replace it with `PureComponent` and explain which version is safer.
4. Build an error boundary with a "Try again" button, and explain why a button whose `onClick` throws is not caught by it.

## Quick revision {#quick-revision}

- Mount: `constructor` → `getDerivedStateFromProps` → `render` → `componentDidMount`.
- Update: `getDerivedStateFromProps` → `shouldComponentUpdate` → `render` → `getSnapshotBeforeUpdate` → `componentDidUpdate(prevProps, prevState, snapshot)`.
- Unmount: `componentWillUnmount`.
- Render-phase methods must be pure; `componentDid…` methods run in the commit phase, before paint, children first.
- `componentDidMount`: setup (fetch, subscribe, timers, DOM measurement). Pair each setup with teardown in `componentWillUnmount`.
- `componentDidUpdate`: compare with `prevProps`/`prevState` before acting; unconditional `setState` loops forever.
- `componentWillUnmount`: clear timers, remove listeners (same function reference), abort requests, destroy widgets; no `setState`.
- `shouldComponentUpdate(nextProps, nextState)`: return `false` to skip; must cover every input `render` uses; a hint, not a guarantee.
- `PureComponent`: built-in shallow comparison of props and state; broken by mutation, defeated by inline objects and functions.
- Error boundary: `getDerivedStateFromError` (pure, returns fallback state) + `componentDidCatch` (reporting). Misses event handlers, async code, SSR and itself. Still class-only in React 19.
- Strict mode (dev): double render-phase calls and a simulated unmount/remount after mount.

## Key takeaways {#key-takeaways}

- Lifecycle methods are React's fixed slots for class components: pure work before the DOM changes, side effects after.
- A prop-dependent side effect needs three coordinated methods — mount, update with a comparison, and unmount — which one `useEffect` replaces.
- Every setup must have a matching teardown, or the component leaks timers, listeners and connections.
- `shouldComponentUpdate` and `PureComponent` skip renders by comparing inputs; they only work with immutable data and stable references.
- Error boundaries use `getDerivedStateFromError` for the fallback and `componentDidCatch` for reporting, and remain the one feature that requires a class.
