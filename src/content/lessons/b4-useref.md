---
summary: "`useRef` gives a component a box that survives between renders but does not cause a render when its contents change. You will learn how that differs from state, how to use refs to reach DOM elements for focus, scrolling and measurement, and how to keep mutable values such as timer ids and latest callbacks without stale closures."
difficulty: intermediate
minutes: 50
objectives:
  - Explain what `useRef` returns and why changing `ref.current` does not re-render
  - Choose between a ref and state for a given value, using what the value is used for
  - Attach refs to DOM elements and use them for focus, scrolling, measuring and third-party widgets
  - Store timer ids, previous values and latest callbacks in refs without reading them during render
  - Pass refs to custom components in React 19 and use ref callbacks with cleanup
---

## Introduction

Some things a component needs to remember are not part of what it shows. A stopwatch must remember the id returned by `setInterval` so it can stop it later, but the id never appears on screen. A search box must hold the actual `<input>` DOM node so that pressing `/` can focus it. A chat effect wants to call the *latest* version of an `onMessage` prop without reconnecting every time that prop changes.

State is the wrong tool for these: every update would re-render the component for no visible reason, and state's snapshot behaviour means you read old values. A plain variable is also wrong: it resets on every render. **`useRef`** fills the gap. It returns a **ref object** — a plain object `{ current: initialValue }` — that React keeps for the whole life of the component. You can read and write `ref.current` freely, and React does not notice or re-render.

```jsx title="FocusInput.jsx"
function App() {
  const inputRef = useRef(null);
  return (
    <>
      <input ref={inputRef} placeholder="Name" />
      <button onClick={() => inputRef.current.focus()}>Focus the input</button>
    </>
  );
}
```

React puts the `<input>` DOM node into `inputRef.current` when it creates the element. The button's handler reads it and calls the browser's own `focus()` method. That is the second big use of refs: reaching outside React's declarative model to the actual DOM, which React calls an **escape hatch**.

## Before you start

- **State** and why setting it re-renders. See [[b4-state]] and [[b4-usestate]].
- **Effects** — refs are often read and written in effects and event handlers. See [[b4-useeffect]].
- **Render purity** — rendering must not have side effects, which constrains when refs may be touched. See [[b4-pure-rendering]].

## The intuition

Think of a ref as a **pocket** on the component. State is like the component's display board: whenever you change what is written there, React redraws the screen. The pocket is private. You can put things in it and take things out at any time, and nobody redraws anything. The pocket also stays the same pocket from render to render — the object returned by `useRef` is identical every time — which is why something you put in during one render is still there in the next.

The analogy stops at one point: refs are not secret from React entirely. When you pass a ref to a JSX element's `ref` attribute, React *itself* writes into the pocket, putting the DOM node there after commit and `null` there on removal.

## How `useRef` works

```js
const ref = useRef(initialValue);
```

- On the first render React creates `{ current: initialValue }` and stores it in the component's hook list.
- On every later render, `useRef` returns **the same object**. The argument is ignored after the first render, just like `useState`'s.
- Writing `ref.current = x` mutates that object. React does not compare it, queue anything or render.

You could build `useRef` from `useState`: `const [ref] = useState(() => ({ current: initialValue }))`. It is a state slot whose value is a mutable object you never replace. Seeing it that way explains both properties at once: it persists (it is in a hook slot) and it does not re-render (you never call a setter).

This program shows that ref changes are invisible to the screen until something else renders:

```jsx title="RefDoesNotRender.jsx"
function App() {
  const clicksRef = useRef(0);
  const [, forceRender] = useState(0);

  return (
    <>
      <p>Ref says {clicksRef.current}</p>
      <button onClick={() => { clicksRef.current += 1; console.log('ref is', clicksRef.current); }}>
        Increment ref
      </button>
      <button onClick={() => forceRender((n) => n + 1)}>Re-render</button>
    </>
  );
}
```

```output
ref is 1
ref is 2
ref is 3
```

After three clicks on "Increment ref" the paragraph still says `Ref says 0`. Click "Re-render" and it jumps to `3`. The value was in the ref all along; the screen only updated because something unrelated rendered. (Reading `clicksRef.current` during render, as this demo does, is the thing you should normally avoid — see below.)

## Ref vs State {#b4-ref-vs-state}

**Ref vs state** is the choice between two kinds of component memory. Both persist across renders. **State** is for values that affect what is rendered: changing it schedules a render and the new value appears as a fresh snapshot. A **ref** is for values that do not affect the output: changing it is immediate and silent.

| | `useState` | `useRef` |
|---|---|---|
| Returns | `[value, setValue]` | `{ current: value }` |
| Change it by | Calling the setter | Assigning `ref.current` |
| Triggers a render | Yes (unless `Object.is` equal) | No |
| When the new value is visible | Next render's snapshot | Immediately, everywhere |
| Read during render | Yes, that is its purpose | Avoid (except lazy initialisation) |
| Mutable | No — replace, never mutate | Yes — `current` is meant to be mutated |
| Typical contents | Text, flags, lists shown in UI | Timer ids, DOM nodes, latest callbacks, instances of non-React objects |

### The decision rule

Ask: **does the JSX use this value?** If changing it should change what the user sees, it is state. If it is only used inside event handlers and effects, it can be a ref.

Using the wrong one produces recognisable bugs. A value that should be state but is in a ref leaves the UI out of date, as in the demo above. A value that should be a ref but is in state causes unnecessary renders and, worse, stale reads. The stopwatch below shows the second case done right:

```jsx title="Stopwatch.jsx"
function App() {
  const [startTime, setStartTime] = useState(null);
  const [now, setNow] = useState(null);
  const intervalRef = useRef(null);       // the id is never shown, so it is a ref

  function handleStart() {
    setStartTime(Date.now());
    setNow(Date.now());
    clearInterval(intervalRef.current);   // safe even when it is null
    intervalRef.current = setInterval(() => setNow(Date.now()), 10);
  }

  function handleStop() {
    clearInterval(intervalRef.current);
  }

  const seconds = startTime !== null && now !== null ? (now - startTime) / 1000 : 0;

  return (
    <>
      <h2>Time passed: {seconds.toFixed(2)}</h2>
      <button onClick={handleStart}>Start</button>
      <button onClick={handleStop}>Stop</button>
    </>
  );
}
```

`startTime` and `now` are shown, so they are state. The interval id is needed by two handlers but never displayed. If it were state, `handleStart` would cause an extra render to store it, and a `handleStop` closure created before that render could read `null` and fail to stop the timer. A ref is written immediately and read by whichever handler runs next.

### Refs are not snapshots

State in a handler is a snapshot of its render; a ref is a live object shared by all renders. That makes refs the standard fix for stale reads in long-lived callbacks — and also a source of bugs if you expected a snapshot. If you `await` something and then read `ref.current`, you see whatever is there *now*, which may have been changed by a later render.

> [!MISTAKE] Reading or writing `ref.current` during render
> Rendering must be pure, and React may render a component more than once or abandon a render. If you write `ref.current = props.value` in the component body, an abandoned render can leave the ref pointing at a value that never reached the screen. If you read `ref.current` to decide what to render, the output does not update when the ref changes. Read and write refs in **event handlers and effects**. The one accepted exception is lazy initialisation: `if (ref.current === null) ref.current = new ExpensiveThing();` produces the same result on every render.

## DOM Refs {#b4-dom-refs-hook}

A **DOM ref** is a ref passed to a built-in element's `ref` attribute, so that React stores the browser's DOM node in it. It is how a component calls imperative DOM APIs that have no JSX equivalent: `focus()`, `scrollIntoView()`, `getBoundingClientRect()`, `showModal()`, `play()`, or handing a node to a non-React library.

### When React fills the ref

React sets `ref.current` during the **commit phase**, after it has created or updated the DOM node and before effects run. So:

- During the **first render**, `ref.current` is still `null` — the node does not exist yet.
- In **effects and event handlers**, it holds the node.
- When the element is **removed**, React sets it back to `null`.

```jsx title="WhenRefIsSet.jsx"
function App() {
  const boxRef = useRef(null);
  console.log('during render:', boxRef.current);

  useEffect(() => {
    console.log('in effect:', boxRef.current.tagName);
  }, []);

  return <div ref={boxRef}>Box</div>;
}
```

```output
during render: null
in effect: DIV
```

### Common DOM tasks

**Focus** when something appears:

```jsx title="AutoFocusOnOpen.jsx"
function App() {
  const [editing, setEditing] = useState(false);
  const inputRef = useRef(null);

  useEffect(() => {
    if (editing) inputRef.current.focus();
  }, [editing]);

  return editing
    ? <input ref={inputRef} defaultValue="Draft" onBlur={() => setEditing(false)} />
    : <button onClick={() => setEditing(true)}>Edit</button>;
}
```

Calling `focus()` in the click handler would not work here: at that moment the input does not exist yet, because the state change has not been rendered. The effect runs after commit, when it does. For focus on initial page load, the `autoFocus` prop also works.

**Scrolling** a list item into view:

```jsx title="ScrollToItem.jsx"
function App() {
  const itemRefs = useRef(new Map());       // one ref object holding many nodes
  const items = Array.from({ length: 30 }, (_, i) => `Item ${i + 1}`);

  function scrollTo(name) {
    itemRefs.current.get(name)?.scrollIntoView({ behavior: 'smooth', block: 'center' });
  }

  return (
    <>
      <button onClick={() => scrollTo('Item 25')}>Jump to item 25</button>
      <ul style={{ height: 120, overflow: 'auto' }}>
        {items.map((name) => (
          <li
            key={name}
            ref={(node) => {
              itemRefs.current.set(name, node);
              return () => itemRefs.current.delete(name);   // React 19 ref cleanup
            }}
          >
            {name}
          </li>
        ))}
      </ul>
    </>
  );
}
```

You cannot call `useRef` inside `map` (it would break the Rules of Hooks), so a list of nodes uses one ref holding a `Map`, filled by **ref callbacks**.

### Ref callbacks

Instead of a ref object, the `ref` attribute accepts a function. React calls it with the DOM node after attaching it. In **React 19**, the callback may return a **cleanup function**, which React calls when the element is removed (or the callback changes); before React 19, React instead called the callback again with `null`. Ref callbacks are useful for lists, for measuring a node as soon as it appears, and for attaching observers. If you pass an inline arrow function, React treats it as a new callback each render and re-runs cleanup and setup; that is harmless for cheap work but worth memoising with `useCallback` for expensive setup ([[b4-callback-refs]]).

**Measuring** layout uses `useLayoutEffect` when the measurement affects what is drawn, so the user never sees the unmeasured frame ([[b4-measuring-dom]]).

**Third-party widgets** receive the node once in an effect: `useEffect(() => { const map = new MapLib(divRef.current); return () => map.destroy(); }, [])`.

### Refs to your own components

A ref on a built-in element gives a DOM node. A ref on *your* component gives whatever that component chooses to attach it to. In **React 19**, `ref` is an ordinary prop for function components, so a component can pass it on:

```jsx title="RefAsProp.jsx"
function TextField({ label, ref }) {
  return (
    <label>
      {label} <input ref={ref} />
    </label>
  );
}

function App() {
  const ref = useRef(null);
  return (
    <>
      <TextField label="Email" ref={ref} />
      <button onClick={() => ref.current.focus()}>Focus email</button>
    </>
  );
}
```

In React 18 and earlier, `ref` was not passed as a prop, and you had to wrap the component in `forwardRef` ([[b4-forwardref]], [[b4-ref-as-prop]]). To expose a limited API (`focus` and `clear`, but not the whole node), combine the ref with `useImperativeHandle` ([[b4-useimperativehandle]]).

### Do not fight React over the DOM

Use DOM refs for things React does not manage: focus, scroll position, measurements, media playback, third-party DOM. Do not use them to change things React renders — setting `textContent`, adding or removing children, changing `className` that JSX also controls. React's next render overwrites your change or, worse, crashes when the DOM no longer matches what it expects. If the change is visible UI, express it as state.

## Mutable Values with Refs {#b4-mutable-ref-values}

A **mutable ref value** is any non-DOM value stored in `ref.current` so that it persists across renders and can be read or changed at any time without causing a render. The value can be anything: a number, a timer id, an object from another library, a function.

### Pattern 1: handles to things you must release

Timer ids, subscription objects, `AbortController`s and instances of non-React classes go in refs when they are created in one handler and released in another, as in the stopwatch above. When the resource belongs to *what is displayed* rather than to a handler, keep it local to an effect and release it in that effect's cleanup instead; a ref is not needed.

### Pattern 2: the latest value, read from a long-lived callback

A callback registered once (an interval, a socket listener, a global keyboard handler) is a closure over the render that created it ([[b4-stale-closures]]). A ref that is updated after every commit gives it access to the newest value without re-registering:

```jsx title="LatestValueRef.jsx"
function App() {
  const [text, setText] = useState('');
  const latestText = useRef(text);

  useEffect(() => {
    latestText.current = text;              // update after commit, not during render
  });

  useEffect(() => {
    const id = setInterval(() => {
      console.log('autosave:', JSON.stringify(latestText.current));
    }, 2000);
    return () => clearInterval(id);
  }, []);                                   // registered once; reads the ref

  return <input value={text} onChange={(e) => setText(e.target.value)} placeholder="Type" />;
}
```

Type `hi` and the next autosave logs `autosave: "hi"`, even though the interval was created when `text` was empty. The update is done in an effect without a dependency array, so it runs after every commit; writing `latestText.current = text` directly in the component body would be a write during render. In React 19.2 and later, `useEffectEvent` is the purpose-built replacement for the "latest callback" version of this pattern ([[b4-events-vs-effects]]).

### Pattern 3: the previous value

```jsx title="PreviousValue.jsx"
function App() {
  const [count, setCount] = useState(0);
  const previous = useRef(null);

  useEffect(() => {
    if (previous.current !== null) {
      console.log(`count changed from ${previous.current} to ${count}`);
    }
    previous.current = count;
  }, [count]);

  return <button onClick={() => setCount(count + 1)}>{count}</button>;
}
```

```output
count changed from 0 to 1
count changed from 1 to 2
```

(That is the output after two clicks.) The effect reads the ref, which still holds the value from the last effect run, then stores the new value. If you need the previous value *in the JSX*, store it in state instead, because rendering must not read a ref.

### Pattern 4: lazy creation of an expensive object

```jsx title="LazyRef.jsx"
class VideoEncoderStub {
  constructor() { console.log('encoder created'); }
}

function App() {
  const encoderRef = useRef(null);
  if (encoderRef.current === null) {
    encoderRef.current = new VideoEncoderStub();   // allowed: same result on every render
  }
  const [n, setN] = useState(0);
  return <button onClick={() => setN(n + 1)}>Rendered {n + 1} times</button>;
}
```

```output
encoder created
```

`useRef(new VideoEncoderStub())` would construct a throwaway object on every render, for the same reason as `useState(expensive())`; `useRef` has no lazy-function form, so the `null` check provides one.

### Pattern 5: flags that do not affect output

"Has the user interacted yet?", "is a request in flight?" for de-duplicating clicks, or "how many times did this render?" for debugging. If the flag ever needs to change the UI — disabling the button while the request is in flight, for instance — it is state.

## How it works internally

`useRef` stores the ref object in the fiber's hook list like any other hook ([[b4-hook-call-order]]); on update it returns the stored object without looking at its argument. For DOM refs, React records during render that the element has a ref, and during the commit phase, after DOM mutations and before layout effects, it detaches old refs (setting `null` or calling cleanup) and attaches new ones. That timing is why `useLayoutEffect` and `useEffect` can both rely on DOM refs being set ([[b4-ref-lifecycle]]).

`useRef` (a hook, one object per component instance for its whole life) is different from `createRef` (a plain function that makes a new object every time it is called). `createRef` belongs in class components, where it is called once in the constructor; calling it in a function component creates a fresh, empty ref every render ([[b4-useref-vs-createref]]).

## In real systems

- **Form libraries** such as React Hook Form keep field values in refs and the DOM, not state, so typing does not re-render the whole form ([[b4-uncontrolled-forms]]).
- **Design-system components** accept `ref` so consumers can focus or measure them, and use refs internally for focus traps in modals ([[b4-focus-management]]).
- **Integrations** with maps, charts, editors and video players hold the library instance in a ref or an effect local.
- **Custom hooks** like `useInterval`, `useLatest`, `usePrevious` and `useEventListener` are thin wrappers around the mutable-value patterns above.

## Common mistakes

- **Expecting a ref change to update the UI.** It does not render. If the value is displayed, use state.
- **Reading a DOM ref during render.** It is `null` on the first render. Read it in effects or handlers.
- **Writing `ref.current = value` in the component body.** Do it in an effect; only lazy initialisation is safe in render.
- **Calling `useRef` in a loop for a list of elements.** Use one ref holding a `Map`, filled by ref callbacks.
- **Focusing an element in the same handler that makes it appear.** It does not exist yet; focus in an effect or ref callback.
- **Mutating DOM that React controls.** React's next render overwrites it.
- **Using `createRef` in a function component.** It creates a new ref every render; use `useRef`.
- **`useRef(expensive())`.** Evaluated every render; use the `null` check pattern.

## Interview perspective

**"What is the difference between `useRef` and `useState`?"** Both persist across renders; only state triggers a render and is a per-render snapshot. A ref is a mutable box whose identity never changes. Use the "does the JSX need it?" rule, and mention that refs are read and written in handlers and effects, not during render.

**"How would you focus an input when a modal opens?"** DOM ref on the input, focus in an effect that depends on `isOpen` (or a ref callback), not in the click handler. Mention returning focus to the trigger on close for accessibility.

**"How do you pass a ref to a child component?"** React 19: as a normal `ref` prop. Before 19: `forwardRef`. To restrict access: `useImperativeHandle`.

**Follow-ups:** "Why does an interval need a ref for the latest callback?" (stale closures). "When is `ref.current` set?" (commit phase, before effects). "Can you use a ref as a dependency?" (the ref object is stable; changes to `current` are not tracked, so listing `ref.current` is misleading).

## Practice

1. Build a `usePrevious(value)` hook and use it to show "up" or "down" arrows next to a changing number. Decide whether the arrow needs state.
2. Build a video player with Play/Pause buttons that call `play()` and `pause()` through a ref, and a progress label updated from the `timeupdate` event.
3. Write a `useInterval(callback, delay)` hook that stores the latest `callback` in a ref so that changing it does not restart the interval.
4. Build a chat window that scrolls to the newest message when one arrives, but not when the user has scrolled up to read history.

```quiz
Q: A component stores a click count in `countRef.current` and renders `{countRef.current}`. The user clicks five times. What does the screen show?
- [ ] 5, because the ref was updated
- [x] The value from the last time the component rendered for another reason, possibly 0
- [ ] An error, because refs cannot be rendered
- [ ] It alternates between the old and new values
> Changing `ref.current` does not schedule a render, so the JSX is not recomputed. The screen updates only when something else (state, props, a parent) causes a render, and reading a ref during render is discouraged precisely because of this mismatch.
```

```quiz
Q: In a component's first render, what does `inputRef.current` hold for `<input ref={inputRef} />`?
- [x] `null`, because React attaches the node during commit, after rendering
- [ ] The input's DOM node
- [ ] The React element for the input
- [ ] `undefined`, because refs are lazy
> Rendering produces a description of the UI; the DOM node is created and assigned to the ref during the commit phase. Effects and event handlers run after commit, which is why they are the place to use DOM refs.
```

```quiz
Q: Which value is the best fit for a ref rather than state?
- [ ] The text currently shown in a controlled input
- [ ] Whether a dropdown is open
- [x] The id returned by `setInterval`, used to clear it in a Stop handler
- [ ] The list of items rendered in a table
> The interval id is never displayed and must be available immediately to other handlers, so a ref is ideal. The others determine what is rendered and must be state so that changing them updates the screen.
```

## Quick revision {#quick-revision}

- `useRef(initial)` returns the **same** `{ current }` object every render; the argument is used only once.
- Changing `ref.current` is immediate and **does not render**. Refs are not snapshots.
- Ref vs state: if the JSX uses it, state; if only handlers/effects use it, ref.
- Do not read or write `ref.current` during render, except lazy init (`if (ref.current === null) ref.current = ...`).
- DOM refs: `<input ref={ref} />`; set during commit, `null` in the first render and after removal.
- Use DOM refs for focus, scroll, measure, media, third-party widgets — not for changing React-rendered content.
- Focus newly shown elements in an effect or ref callback, not the handler that shows them.
- Lists of nodes: one ref holding a `Map` + ref callbacks. React 19 ref callbacks may return a cleanup.
- React 19: `ref` is a normal prop on function components; earlier versions need `forwardRef`. `useImperativeHandle` limits what is exposed.
- Mutable values: timer ids, controllers, library instances, latest value/callback (updated in an effect), previous value, non-visual flags.
- `createRef` makes a new object each call; use `useRef` in function components.

## Key takeaways {#key-takeaways}

- A ref is component memory that React does not watch: it persists like state but never triggers a render.
- Choose state for anything that appears on screen and refs for everything that only handlers and effects need.
- DOM refs are the escape hatch to imperative browser APIs, available after commit, never during the first render.
- Refs are live, shared objects, which makes them the classic cure for stale closures in long-lived callbacks.
- Keep refs out of rendering logic; touch them in effects and event handlers.
