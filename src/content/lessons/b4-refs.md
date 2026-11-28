---
summary: A ref is a small box React keeps for a component, holding a value that survives re-renders without causing them — most often a DOM node. You will learn exactly when React fills and clears that box, how callback refs give you a hook into attach and detach (including React 19 cleanup functions), and why useRef replaced createRef in function components.
difficulty: intermediate
minutes: 40
objectives:
  - Explain what a ref object is and why changing it does not re-render
  - Trace when React attaches and detaches a DOM ref relative to render, layout effects and effects
  - Implement callback refs, including the React 19 cleanup-function form
  - Compare useRef and createRef and choose the right one for function and class components
  - Debug the common ref bugs - reading during render, unstable callback refs and null on unmount
---

## Introduction

Most of the time React asks you to think declaratively: you describe the UI for the current state, and React works out which DOM changes to make. You never hold on to a DOM node yourself. That works until you need something the declarative model cannot express — putting the cursor in a search box, measuring how tall a panel turned out to be, handing a `<canvas>` to a charting library, or remembering a timer id between renders without showing it on screen.

For all of these, React gives you an escape hatch called a **ref**. A ref is a plain object with one property, `current`, that React keeps alive for as long as the component is mounted. You can put anything in it. When you pass a ref to a JSX element through the special `ref` attribute, React itself puts the real DOM node into `current` once the node exists, and takes it out again when the node goes away.

Two properties make refs different from state ([[b4-ref-vs-state]]):

- **Writing to `ref.current` does not re-render.** React does not track the box; it only hands it to you.
- **The same box survives every render.** Each render of a component sees the same ref object, so a value written in one event handler is still there in the next.

This lesson covers what refs are, the precise moments React fills and empties them, the two ways of creating them (`useRef` and `createRef`), and **callback refs** — functions React calls with the node, which in React 19 can return a cleanup function. Passing refs *through* your own components is covered in [[b4-ref-forwarding]], and designing methods that parents call through a ref is covered in [[b4-imperative-apis]].

## Before you start

- **Rendering and committing** — React first calls your components (render phase), then applies DOM changes (commit phase). See [[b4-render-phase]] and [[b4-commit-phase]].
- **Effects** — `useEffect` and `useLayoutEffect` run after the commit. See [[b4-useeffect]] and [[b4-uselayouteffect]].
- **`useRef` basics** — the hook's signature and mutable values. See [[b4-useref]]; this lesson goes deeper on DOM refs and their lifecycle.
- **Declarative vs imperative code** — see [[b4-declarative-vs-imperative]].

## The intuition

Think of a component as a person who is redrawn from scratch every time something changes: every render, all local variables are thrown away and recomputed. A ref is a pocket that is *not* redrawn. Whatever you put in the pocket is still there next time, and nobody notices when you change what is in it — there is no re-render, just as nobody repaints a portrait because the subject moved a coin between pockets.

A DOM ref is a pocket that React fills for you. You hand React the pocket via `<input ref={pocket} />`; after React has created the `<input>` element in the real document, it slips that element into the pocket. When the element is removed, React takes it back out and leaves `null`.

The analogy stops working in one place: React does not fill the pocket immediately when it calls your component. It fills it during the commit, after rendering has finished. That timing is the source of most ref bugs, so it gets its own section.

## What a ref object is

`useRef(initialValue)` returns `{ current: initialValue }` on the first render and *the same object* on every later render:

```jsx title="Stopwatch.jsx"
function Stopwatch() {
  const [running, setRunning] = useState(false);
  const intervalRef = useRef(null);   // holds the timer id between renders
  const [ticks, setTicks] = useState(0);

  function start() {
    if (intervalRef.current !== null) return;
    intervalRef.current = setInterval(() => setTicks((t) => t + 1), 1000);
    setRunning(true);
  }

  function stop() {
    clearInterval(intervalRef.current);
    intervalRef.current = null;
    setRunning(false);
  }

  return (
    <div>
      <p>{ticks} s</p>
      <button onClick={running ? stop : start}>{running ? 'Stop' : 'Start'}</button>
    </div>
  );
}
```

The timer id is a perfect ref value: the event handlers need it, but nothing on screen depends on it. Storing it in state would cause a pointless re-render each time it changed; storing it in a plain local variable would lose it, because `stop` runs in a later render whose local variables were recreated. The ref is the one place that is both persistent and invisible to rendering.

The rule that follows is short: **if a value affects what is drawn, it belongs in state; if only event handlers and effects need it, a ref is fine.**

## Ref Lifecycle {#b4-ref-lifecycle}

The **ref lifecycle** is the sequence of moments at which React writes a DOM node into a ref and later removes it. Knowing it tells you when `ref.current` is safe to read.

A component update in React happens in two phases. In the **render phase** React calls your component functions to find out what the UI should look like; nothing has touched the DOM yet. In the **commit phase** React applies the changes to the DOM, and only then does it touch refs. The full order for a component mounting is:

1. **Render.** Your component runs. `ref.current` still holds its initial value (`null` for a DOM ref), because the element does not exist yet.
2. **DOM mutation.** React creates and inserts the DOM node.
3. **Ref attach.** React sets `ref.current = node` (or calls a callback ref with the node).
4. **Layout effects** (`useLayoutEffect`) run. The ref is already set, and the browser has not painted.
5. **Paint**, then **effects** (`useEffect`) run. The ref is still set.

This program logs each moment:

```jsx title="RefLifecycle.jsx"
function Box() {
  const ref = useRef(null);
  console.log('render: current =', ref.current);

  useLayoutEffect(() => {
    console.log('layout effect:', ref.current.tagName);
  }, []);

  useEffect(() => {
    console.log('effect:', ref.current.tagName);
  }, []);

  return <div ref={ref}>hello</div>;
}

function App() {
  return <Box />;
}
```

```output
render: current = null
layout effect: DIV
effect: DIV
```

The first line is the important one. During render the ref is still empty, so any code that reads `ref.current` in the component body sees `null` on the first render and the *previous* commit's node on later renders. Reading it during render is therefore never reliable, and React's documentation says not to read or write `ref.current` during rendering at all (except for lazy initialisation, shown in the createRef section). Read it in event handlers and effects, which only run after a commit.

### Detaching

When the element leaves the screen — because the component unmounts, or because a condition stops rendering that element — React **detaches** the ref during the commit that removes it: it sets `ref.current = null` (or calls the callback ref with `null`, or runs its cleanup). Any event handler or timer that later reads the ref sees `null`, which is why code that runs asynchronously should check:

```jsx title="SafeFocus.jsx"
function DelayedFocus() {
  const inputRef = useRef(null);

  useEffect(() => {
    const id = setTimeout(() => {
      // The input may have been removed in the meantime.
      inputRef.current?.focus();
    }, 500);
    return () => clearTimeout(id);
  }, []);

  return <input ref={inputRef} placeholder="Focus arrives after 500 ms" />;
}
```

Clearing the timeout in the effect cleanup already prevents the late call in this case; the optional chaining is a second line of defence for callbacks you cannot cancel, such as a resolved promise.

### Ref changes during updates

If a re-render passes a *different* ref to the same element, or moves the ref to a different element, React detaches the old target and attaches the new one in the same commit. If the ref and the element are unchanged, React leaves the ref alone — an ordinary re-render does not touch `ref.current`. Callback refs are the exception that catches people out, and the next section explains why.

```mermaid title="Where ref attach and detach happen"
flowchart LR
  A["Render: component runs, ref unchanged"] --> B["Commit: DOM mutations"]
  B --> C["Detach old refs (null / cleanup)"]
  C --> D["Attach new refs (node)"]
  D --> E["useLayoutEffect"]
  E --> F["Browser paints"]
  F --> G["useEffect"]
```

### Strict Mode

In development, [[b4-strict-mode]] in React 19 simulates an unmount and remount after the first mount, so callback refs are called an extra time: attach, detach, attach. This happens only in development and exists to reveal refs that do not clean up after themselves. Production calls them once.

## Callback Refs {#b4-callback-refs}

A **callback ref** is a function you pass to the `ref` attribute instead of a ref object. React calls it with the DOM node when the node is attached, and lets you run code at exactly that moment — no effect required.

```jsx title="CallbackRef.jsx"
function AutoFocusInput() {
  return (
    <input
      ref={(node) => {
        node.focus();
      }}
      placeholder="I focus as soon as I exist"
    />
  );
}
```

Why would you want this instead of `useRef` plus `useEffect`? Because a ref object only tells you *where* the node is; it does not tell you *when* it changed. An effect with `[]` dependencies runs once after mount — if the node is rendered conditionally later, or swapped for another node, the effect never hears about it. A callback ref is called every time the node is attached or detached, so it is the right tool when you need to react to the node itself appearing: measuring it, attaching a `ResizeObserver`, or handing it to a non-React library.

### Cleanup functions (React 19)

Since **React 19**, a callback ref can return a **cleanup function**. React calls the cleanup when the ref is detached, in the same way it calls an effect's cleanup:

```jsx title="ObserveSize.jsx"
function SizeLogger() {
  return (
    <textarea
      ref={(node) => {
        const observer = new ResizeObserver(([entry]) => {
          console.log('width', Math.round(entry.contentRect.width));
        });
        observer.observe(node);
        return () => observer.disconnect();
      }}
    />
  );
}
```

Drag the textarea's corner and the width is logged; when the component unmounts, the observer is disconnected. Before React 19, you had to detect detachment by checking for `null`:

```jsx title="LegacyCallbackRef.jsx"
function LegacySizeLogger() {
  const observerRef = useRef(null);
  return (
    <textarea
      ref={(node) => {
        if (node) {
          observerRef.current = new ResizeObserver(() => {});
          observerRef.current.observe(node);
        } else {
          observerRef.current?.disconnect();
        }
      }}
    />
  );
}
```

The two forms are mutually exclusive per call: **if your callback returns a function, React calls that function on detach and does not call your callback with `null`**. If it returns nothing, React keeps the old behaviour and calls it with `null`.

This has a TypeScript consequence. An arrow function with an expression body returns its value: `ref={(node) => (inputEl = node)}` returns the node. React 19's types reject any return value other than a cleanup function, so write a block body: `ref={(node) => { inputEl = node; }}`.

### Why inline callback refs run on every render

An inline arrow function is a *new function object* on every render. React compares the `ref` prop between renders; when it sees a different function, it treats the ref as changed: it detaches the old callback and attaches the new one. This was verified with React 19.2 by rendering two inputs — one with a cleanup-returning callback, one with a legacy callback — and then re-rendering with a new prop:

```jsx title="InlineRefChurn.jsx"
function WithCleanup({ n }) {
  return (
    <input
      ref={(node) => {
        console.log('attach', node.tagName, n);
        return () => console.log('detach', n);
      }}
    />
  );
}

function Legacy({ n }) {
  return <input ref={(node) => console.log('legacy called with', node?.tagName ?? null, n)} />;
}

function App() {
  const [n, setN] = useState(1);
  return (
    <>
      <WithCleanup n={n} />
      <Legacy n={n} />
      <button onClick={() => setN(n + 1)}>Re-render</button>
    </>
  );
}
```

On mount, and then after one click:

```output
attach INPUT 1
legacy called with INPUT 1
detach 1
legacy called with null 1
attach INPUT 2
legacy called with INPUT 2
```

The same input element is still on screen — nothing was removed — but every render tears the ref down and sets it up again. For a `focus()` call that means the input steals focus on every re-render; for a `ResizeObserver` it means disconnecting and reconnecting each time. (In development Strict Mode you would also see an extra detach/attach pair on mount.)

The fix is to give React the same function each render. Wrap it in [[b4-usecallback]] with the values it uses as dependencies:

```jsx title="StableCallbackRef.jsx"
function MeasuredPanel({ onHeight }) {
  const measure = useCallback(
    (node) => {
      onHeight(node.getBoundingClientRect().height);
    },
    [onHeight],
  );
  return <section ref={measure}>Panel content</section>;
}
```

Now the callback only runs again when `onHeight` changes — which is exactly when you *want* it to re-run. A function defined outside the component works too when it uses nothing from props or state.

### Refs to lists of elements

Hooks cannot be called in a loop, so you cannot create one `useRef` per item of a list whose length changes. A callback ref solves this: keep one ref holding a `Map`, and let each item's callback add and remove itself.

```jsx title="ScrollToCat.jsx"
const cats = ['Tom', 'Maru', 'Grumpy', 'Nala'];

function CatList() {
  const itemsRef = useRef(new Map());

  function scrollTo(name) {
    itemsRef.current.get(name)?.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
  }

  return (
    <>
      {cats.map((c) => (
        <button key={c} onClick={() => scrollTo(c)}>{c}</button>
      ))}
      <ul style={{ height: 80, overflow: 'auto' }}>
        {cats.map((c) => (
          <li
            key={c}
            style={{ height: 60 }}
            ref={(node) => {
              itemsRef.current.set(c, node);
              return () => itemsRef.current.delete(c);
            }}
          >
            {c}
          </li>
        ))}
      </ul>
    </>
  );
}
```

Each `<li>` registers itself in the map on attach and removes itself on detach, so the map always matches the elements on screen. Because these callbacks are inline, they also re-run on each re-render of `CatList`; that is harmless here, since deleting and re-setting a map entry is cheap. `useRef(new Map())` creates a throwaway `Map` on every render — acceptable for something this small; the lazy-initialisation pattern below avoids it.

## createRef {#b4-create-ref}

**`createRef()`** is the older, non-hook way to make a ref. It returns a brand-new `{ current: null }` object each time you call it. It exists for **class components**, which have no hooks: a class creates the ref once, in its constructor or as a class field, and the instance keeps it for its whole lifetime.

```jsx title="ClassFocus.jsx"
class SearchBox extends React.Component {
  inputRef = React.createRef(); // created once per instance

  componentDidMount() {
    this.inputRef.current.focus();
  }

  render() {
    return <input ref={this.inputRef} placeholder="Search" />;
  }
}

function App() {
  return <SearchBox />;
}
```

The ref lifecycle is the same as for `useRef`: `this.inputRef.current` is `null` until the commit, set before `componentDidMount` runs (that method runs at the same point as a layout effect), and reset to `null` on unmount. Persistence comes from the class instance, which React keeps for the component's lifetime ([[b4-class-lifecycle]]).

Before hooks (React 16.3 to 16.8), `createRef` was the recommended API, replacing **string refs** (`ref="input"` with `this.refs.input`). String refs were deprecated for years and **removed in React 19**, so any code still using them must be migrated to `createRef` or callback refs before upgrading.

You will see `createRef` mainly in class-component codebases and in older tutorials. React's documentation lists it among legacy APIs and recommends `useRef` in new code ([[b4-legacy-apis]]).

## useRef vs createRef {#b4-useref-vs-createref}

`useRef` and `createRef` both return an object shaped `{ current }`, which is why they are easy to confuse. The difference is **who keeps the object alive**. `createRef` is an ordinary function: every call makes a new object, and nothing remembers it. `useRef` is a hook: React stores the object in the component's hook list ([[b4-hook-call-order]]) on the first render and returns that same object on every later render.

In a class, that difference does not matter, because the instance holds the ref. In a function component it matters a lot, because the function body runs on every render. This experiment stores a value in each kind of ref only if the ref is empty, then re-renders twice:

```jsx title="RefPersistence.jsx"
function Compare() {
  const [count, setCount] = useState(0);
  const hookRef = useRef(null);
  const plainRef = createRef();

  if (hookRef.current === null) hookRef.current = 'kept';
  if (plainRef.current === null) plainRef.current = 'set at render ' + count;

  console.log('render', count, 'useRef:', hookRef.current, '| createRef:', plainRef.current);

  return <button onClick={() => setCount(count + 1)}>Re-render</button>;
}

function App() {
  return <Compare />;
}
```

After the first render and two clicks:

```output
render 0 useRef: kept | createRef: set at render 0
render 1 useRef: kept | createRef: set at render 1
render 2 useRef: kept | createRef: set at render 2
```

The `useRef` value was written once and survived; the `createRef` object was new each time, so it was always empty and got re-filled. Attached to a DOM element, a `createRef` in a function component *appears* to work — React fills the new object during each commit — but any value stored in it between renders, such as a timer id, is lost, and the element's ref changes identity every render, so React detaches and re-attaches it each time.

| | `useRef` | `createRef` |
|---|---|---|
| Kind | Hook | Plain function |
| Where it can be called | Top level of a function component or custom hook | Anywhere; used in class constructors/fields |
| Same object across renders | Yes, React stores it | No, new object per call |
| Initial value | Argument you pass (`useRef(0)`) | Always `null` |
| Use it for | Function components (all new code) | Class components |

### Lazy initialisation

`useRef(expensive())` evaluates `expensive()` on every render, even though React ignores the result after the first. When creating the initial value is costly, initialise it on demand — this is the one case where writing a ref during render is acceptable, because the result is the same every time:

```jsx title="LazyRef.jsx"
function Player() {
  const playerRef = useRef(null);
  if (playerRef.current === null) {
    playerRef.current = { createdAt: Date.now() }; // stand-in for a costly object
  }
  return <p>Player created at {new Date(playerRef.current.createdAt).toISOString()}</p>;
}
```

## How it works internally

Inside React, every element that has a `ref` prop marks its fiber ([[b4-fiber]]) with a `Ref` flag when the ref is new or has changed identity. During the commit's layout pass, React walks the flagged fibers and attaches: for an object ref it assigns `ref.current = instance`, and for a function ref it calls the function and stores any returned cleanup on the fiber. The "instance" is the DOM node for host elements like `<div>`, and the component instance for class components. Function components have no instance, which is why putting a ref on one does nothing unless the component passes it on ([[b4-ref-forwarding]]).

Detaching happens earlier in the same commit, during the mutation pass: for a removed or changed ref React either calls the stored cleanup, or — if there is none — calls a function ref with `null` or sets an object ref's `current` to `null`. Because the old ref is always detached before the new one is attached, a ref never points at two nodes at once.

`useRef` itself is one of the simplest hooks: on mount it creates `{ current: initialValue }` and stores it in the hook's memoised state; on update it returns the stored object. There is no subscription and no comparison, which is why mutating it cannot schedule a render.

## In real systems

Refs appear wherever React meets something that is not React. Design-system inputs expose their DOM node so forms can focus the first invalid field. Charting, maps and rich-text editors (Chart.js, Mapbox, CodeMirror) are created in an effect or callback ref from a container `<div>` and destroyed in the cleanup. Virtualised lists measure row heights with callback refs and `ResizeObserver`. Analytics code uses an `IntersectionObserver` attached through a callback ref to log when a card becomes visible. And many components keep non-visual bookkeeping — the previous value of a prop, an `AbortController`, a "has this mounted" flag — in a ref.

## Trade-offs and alternatives

Refs are an escape hatch, and the cost of using them is that React no longer knows about the value. Nothing re-renders when it changes, it is not visible in the component's output, and data flow becomes harder to follow. Before reaching for one, ask whether the thing can be expressed as state or props. "Show the error message" is state; "move focus to the error message" is a ref. "Open the modal" is state passed as `open`; "play the video from 0:00" may reasonably be a ref call.

Between the ref forms: prefer a **ref object** when you only need to read the node later (in handlers or effects); prefer a **callback ref** when you need to run code when the node appears or disappears, or when the number of nodes varies. Use `createRef` only in classes.

## Common mistakes

**Reading `ref.current` during render.** On the first render it is `null`; on later renders it is the previous commit's value. Move the read into an effect or event handler, or keep the value in state if rendering depends on it.

**Expecting a ref change to update the screen.** `ref.current = 5` changes the object but schedules nothing. If the UI must reflect it, use state.

**Inline callback refs that do expensive work.** They re-run on every render, as shown above. Memoise them with `useCallback` or move them out of the component.

**Returning a value accidentally from a callback ref.** `ref={(n) => (this.el = n)}` returns the node; React 19 treats non-function returns as a mistake and TypeScript rejects them. Use braces.

**Putting a ref on your own function component and expecting a DOM node.** `<MyInput ref={r} />` only works if `MyInput` passes the `ref` prop to an element. See [[b4-ref-as-prop]].

**Using `createRef` in a function component.** It creates a new object each render and loses any stored value. Use `useRef`.

> [!MISTAKE] Forgetting refs are null after unmount
> Promise callbacks and timers often outlive the component. `ref.current.focus()` inside a `.then()` throws "Cannot read properties of null" if the user navigated away. Cancel the work in a cleanup, or guard with `ref.current?.`.

## Interview perspective

A common question is **"What is the difference between a ref and state?"** A strong answer names both properties — refs persist across renders like state, but mutating them does not trigger a render — and gives the decision rule: values that affect output belong in state.

**"When is `ref.current` set?"** Answer with the phases: not during render; during the commit, after DOM mutation and before layout effects; cleared during the commit that removes the element. Mention that this is why effects can read it safely.

**"Why might a callback ref be called with `null`?"** Because the element unmounted, or because the callback's identity changed and React detached the old one. Follow-up: how do you stop it firing every render? `useCallback`. Bonus: React 19 cleanup functions replace the `null` call.

**"useRef vs createRef?"** Identity across renders: hook-stored versus new on every call.

```quiz
Q: A function component logs `ref.current` in its body, and the ref is attached to a `<div>` it renders. What is logged on the first render?
- [ ] The `<div>` element, because the JSX creates it
- [x] `null`, because React attaches refs during the commit, after rendering
- [ ] `undefined`, because the ref object does not exist yet
> Rendering only describes the UI; React creates the DOM node and assigns it to `ref.current` during the commit. `useRef(null)` returns an object immediately, so it is `null`, not `undefined`.
```

```quiz
Q: In React 19, a callback ref returns a cleanup function. What happens when the element unmounts?
- [ ] React calls the callback with `null`, then calls the cleanup
- [x] React calls the cleanup and does not call the callback with `null`
- [ ] Nothing; cleanup functions only run in Strict Mode
> Returning a cleanup opts that ref into the new behaviour: React calls the cleanup on detach instead of the legacy `null` call. Calling both would make old code that handles `null` run twice.
```

```quiz
Q: Why does `createRef()` inside a function component lose a timer id stored in it?
- [ ] `createRef` objects are frozen
- [ ] React clears `current` on every render
- [x] Each render calls `createRef()` again and gets a new, empty object
> `createRef` is a plain factory with no memory. `useRef` keeps its object in the component's hook state, which is why it persists.
```

## Practice

1. Build a "Copy to clipboard" input that selects its text when a button is clicked. Use a ref object and an event handler.
2. Write a `useElementWidth()` hook that returns `[ref, width]`, where `ref` is a stable callback ref that sets up a `ResizeObserver` and returns a cleanup. Check that the observer is created only once.
3. Render a list of 20 paragraphs and a "jump to" dropdown. Store refs in a `Map` via callback refs and scroll to the selected paragraph.
4. Take the `InlineRefChurn` example, wrap the callbacks in `useCallback`, and confirm the detach/attach lines no longer appear on re-render.
5. Convert a class component that uses `this.refs.input` (a string ref) to `createRef`, then to a function component with `useRef`.

## Quick revision {#quick-revision}

- Ref = `{ current }` object kept by React; persists across renders; mutating it never re-renders.
- `<div ref={r}>`: React sets `r.current` to the node during commit, before layout effects; sets `null` when the node is removed.
- Do not read or write `ref.current` during render (except lazy initialisation).
- Callback ref: `ref={node => …}`; called with the node on attach. React 19: may return a cleanup, which runs on detach instead of a `null` call.
- Inline callback refs are new functions each render, so React detaches and re-attaches every render; stabilise with `useCallback`.
- Strict Mode (dev) attaches, detaches, attaches callback refs on mount.
- `createRef()` returns a new `{ current: null }` each call; use in classes only. `useRef` returns the same object every render.
- String refs were removed in React 19.

## Key takeaways {#key-takeaways}

- A ref is persistent, mutable and invisible to rendering; use it for values that only handlers and effects need, and for DOM nodes.
- React fills DOM refs during the commit, so read them in effects and event handlers, never in the render body.
- Callback refs let you run code when a node appears or disappears; in React 19 they can return a cleanup function.
- Keep callback refs stable, or they will detach and re-attach on every render.
- `useRef` keeps one object for the component's lifetime; `createRef` makes a new one each call and belongs in class components.
