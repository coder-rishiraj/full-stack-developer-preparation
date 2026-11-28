---
summary: State is a component's memory — the data it owns that changes while the app runs, such as a counter, an open menu or the text in a search box. You will learn how `useState` stores it between renders, why calling a setter does not change the variable you are looking at, how React batches and queues updates, and when to use an updater function.
difficulty: intermediate
minutes: 60
objectives:
  - Explain what state is, how it differs from props, and why ordinary variables cannot replace it
  - Choose an initial state value correctly, including lazy initialisation and initialising from props
  - Trace what happens between calling a setter and the screen changing, including batching
  - Predict the value a handler sees after calling a setter by applying the snapshot model
  - Decide when a functional updater is required and write one correctly
---

## Introduction

Click a "Like" button and the label changes to "Unlike". Type into a search box and the results narrow. Open a menu and it stays open until you close it. Each of these needs a component to *remember* something between renders and to show a different UI when that memory changes.

That memory is **state**: data owned by a component that can change over time, where every change causes React to render the component again with the new value. Props ([[b4-props]]) are what a component is given; state is what it keeps for itself.

You might expect an ordinary variable to do the job. It does not, and seeing why is the best introduction to how React works:

```jsx title="BrokenCounter.jsx"
function BrokenCounter() {
  let count = 0;
  return (
    <button onClick={() => { count = count + 1; console.log('count is', count); }}>
      Clicked {count} times
    </button>
  );
}

function App() {
  return <BrokenCounter />;
}
```

Click three times and the console prints `count is 1`, `count is 2`, `count is 3`, but the button still says "Clicked 0 times". Two things are missing. First, **changing a local variable does not tell React anything**, so React has no reason to render again. Second, even if it did render, the function would start from the top and run `let count = 0` again — local variables do not survive between calls.

State fixes both. `useState` gives you a value that React stores *outside* your function, so it survives between renders, and a setter function that both updates the stored value and asks React to render again:

```jsx title="Counter.jsx"
function Counter() {
  const [count, setCount] = useState(0);
  return (
    <button onClick={() => setCount(count + 1)}>
      Clicked {count} times
    </button>
  );
}

function App() {
  return <Counter />;
}
```

This lesson explains what happens between `setCount(count + 1)` and the screen changing — and why that process makes `count` behave in ways that surprise almost everyone the first time.

## Before you start

- **Props and components** — components are functions that return UI from their inputs. See [[b4-props]] and [[b4-component-model]].
- **Closures** — a function created inside another keeps access to that call's variables. See [[b1-closures]].
- **Event handlers in JSX** — `onClick={handler}`. See [[b4-event-handlers]].
- Helpful but not required: the rendering cycle in [[b4-rendering-lifecycle]].

## The intuition

Think of a flip-book. Each page is a complete drawing; to animate, you do not erase a page, you draw the next one. A React component's output works the same way. Each render is one page, drawn from the values of state and props *at that moment*. Calling a setter does not repaint the current page; it asks React to draw a new page with a new value.

Keep three facts from this picture:

1. **State lives in React, not in your function.** Your function reads it at the start of each render.
2. **Setters request a new render; they do not change the current one.** Inside the page you are on, `count` stays what it was.
3. **Each render is a separate snapshot.** Event handlers created during a render see that render's values forever.

## How `useState` works

`useState(initialValue)` returns a pair: the current value and a **setter** function. You name them with array destructuring, conventionally `[thing, setThing]`.

On the first render, React stores `initialValue` and returns it. On later renders, React ignores the argument and returns whatever value it has stored. How does React know which stored value belongs to which `useState` call? By **call order**. React keeps a list of hooks for each component instance and walks it in order each render: the first `useState` call gets slot one, the second gets slot two. That is why hooks must not be called inside conditions or loops ([[b4-hook-call-order]]): skipping a call on one render would shift every slot after it.

State is also **per instance**. Render `<Counter />` twice and each copy has its own `count`. The state is attached to the component's position in the tree, not to the function, so removing a component from the tree discards its state, and rendering it again starts fresh ([[b4-preserving-state]]).

### What counts as state

Not every value needs state. Ask three questions about a piece of data:

- Does it stay the same forever? Then it is a constant, not state.
- Is it passed in by a parent? Then it is a prop.
- Can it be computed from existing state or props? Then compute it during render ([[b4-derived-state]]).

Only what is left — data that changes over time and cannot be computed — belongs in state. A search box's text is state; the filtered list of results is not, because it can be computed from the text and the full list.

## Props vs State {#b4-props-vs-state}

**Props and state** are the two kinds of data that drive what a component renders. **Props** come from the parent and are read-only to the component. **State** is created and owned by the component itself and changed with its setter. Both feed the same render function, and a change to either produces a new render.

| | Props | State |
|---|---|---|
| Who creates it | The parent, in JSX | The component, with `useState` / `useReducer` |
| Who can change it | Only the parent (by rendering with new values) | Only the component, through its setter |
| Survives re-renders | A new props object arrives each render | React keeps it between renders |
| Visible to | The child it is passed to | The owning component (and whoever it passes it to) |
| Typical contents | Configuration, data to display, callbacks | User input, toggles, current step, selected item |

The two are connected, not separate worlds. **One component's state is very often another component's props.** A form keeps `email` in state and passes it to an `<input value={email}>` as a prop. A list keeps `selectedId` in state and passes `isSelected={item.id === selectedId}` to each row. When the owner's state changes, it re-renders and its children receive new props. Following that chain — state at the top, props flowing down — is how you trace any value in a React app.

```jsx title="PropsAndState.jsx"
function Row({ label, isSelected, onSelect }) {
  // label, isSelected and onSelect are props: Row cannot change them
  return (
    <li onClick={onSelect} style={{ fontWeight: isSelected ? 'bold' : 'normal' }}>
      {label}
    </li>
  );
}

function List() {
  // selectedId is state: List owns it and changes it
  const [selectedId, setSelectedId] = useState(null);
  const items = [{ id: 1, label: 'Inbox' }, { id: 2, label: 'Sent' }];
  return (
    <ul>
      {items.map((item) => (
        <Row
          key={item.id}
          label={item.label}
          isSelected={item.id === selectedId}
          onSelect={() => setSelectedId(item.id)}
        />
      ))}
    </ul>
  );
}

function App() {
  return <List />;
}
```

Clicking "Sent" calls `onSelect`, which is `List`'s function, so `List` updates its own state. `List` re-renders, and both rows receive new `isSelected` props. `Row` never holds selection itself, which is why only one row can ever be bold.

A common question is whether to copy a prop into state. Usually no — use the prop directly. Copying is right only when the component needs its own *editable* version that should deliberately stop following the parent, such as a draft in an edit form; the next section shows how that works and its catch.

## Initial State {#b4-initial-state}

**Initial state** is the value you pass to `useState` — the value the state has on the component's first render. After that first render, React ignores the argument completely.

Choose the initial value to match the shape the state will always have. A list starts as `[]`, not `null`, so the render code can call `.map` without checking. A form starts as `{ email: '', password: '' }`, not `{}`, so inputs are controlled from the first render ([[b4-controlled]]). When "no value yet" is a real state — no user selected — `null` is fine, as long as the render handles it.

### Lazy initialisation

Because the argument is evaluated every render even though it is used only once, an expensive expression is wasted work:

```jsx
// readDraft() runs on EVERY render; only the first result is used
const [draft, setDraft] = useState(readDraft());
```

Pass a function instead and React calls it **only on the first render**:

```jsx title="LazyInit.jsx"
function makeRows() {
  console.log('makeRows called');
  return [1, 2, 3];
}

function Table() {
  const [rows] = useState(() => makeRows()); // or useState(makeRows)
  const [clicks, setClicks] = useState(0);
  return (
    <button onClick={() => setClicks(clicks + 1)}>
      {rows.length} rows, {clicks} clicks
    </button>
  );
}

function App() {
  return <Table />;
}
```

```output
makeRows called
```

Click the button as often as you like; `makeRows called` appears once. This is **lazy initialisation**, covered more in [[b4-lazy-state-initialization]]. Pass the function itself (`useState(makeRows)`), not its result (`useState(makeRows())`). In development Strict Mode, React calls the initialiser twice to help you spot impure initialisers, so it must not have side effects ([[b4-strict-mode]]).

One consequence follows from "functions are called": to store a function *as* state, wrap it — `useState(() => myHandler)`. Writing `useState(myHandler)` would call `myHandler` and store its return value.

### Initialising from props, and its catch

You can seed state from a prop. Just remember that the prop is read once:

```jsx title="InitialFromProps.jsx"
function NameEditor({ initialName }) {
  const [name, setName] = useState(initialName);
  return <p>Editing: {name} (prop is {initialName})</p>;
}

function App() {
  const [user, setUser] = useState('Ada');
  return (
    <>
      <button onClick={() => setUser('Grace')}>Switch user</button>
      <NameEditor initialName={user} />
      <NameEditor key={user} initialName={user} />
    </>
  );
}
```

After clicking "Switch user", the first editor shows `Editing: Ada (prop is Grace)`. Its state was initialised with "Ada" and the later prop change was ignored — that is what "initial" means. The second editor shows `Editing: Grace (prop is Grace)` because it has `key={user}`. A different key makes React treat it as a different component: the old one is discarded and a new one is created, initialising state from the new prop ([[b4-keys-state-reset]]). Naming the prop `initialName` rather than `name` tells callers that later changes are ignored; that convention is worth copying.

## Updating State {#b4-updating-state}

**Updating state** means calling the setter with the next value. The setter does two things: it records the new value for React to use on the next render, and it **queues a re-render** of the component. It does not change the variable in the code that is currently running, and it does not touch the DOM directly.

The full sequence for `setCount(count + 1)` in a click handler is:

1. The handler calls the setter. React records "set `count` to 1" in the component's update queue and marks the component as needing a render.
2. The rest of the handler runs. `count` is still `0` here.
3. When the event handler finishes, React processes the queue and calls `Counter` again. This time `useState` returns `1`.
4. React compares the new output with the previous one and updates only the changed DOM: the button text ([[b4-reconciliation]]).

### Same value, no update

If the new value is the same as the current one, judged by `Object.is`, React **bails out**: it does not re-render the children, and after the first such call it usually skips calling your component altogether. React's documentation says it *may* still need to call your component once before deciding to skip, so do not depend on the component never running. What matters is the rule underneath: React detects a change by comparing **references**, not by inspecting contents.

That rule is why you must never mutate state. Pushing into an array or editing an object field and then calling the setter with the same object is a no-op to React:

```jsx
const [todos, setTodos] = useState([]);

function addBroken(text) {
  todos.push(text);  // mutates the existing array
  setTodos(todos);   // same reference: Object.is(todos, todos) is true, no update
}

function addCorrect(text) {
  setTodos([...todos, text]); // new array: React sees a change
}
```

Creating new objects and arrays instead of editing them is the whole subject of [[b4-state-immutability]].

### Setting state during render

Calling a setter unconditionally while rendering — in the component body, not in a handler — creates a loop: the setter queues a render, which calls the setter, which queues a render. React stops it with the error "Too many re-renders". Setters belong in event handlers and effects. (There is one deliberate exception, adjusting state when a prop changes, which uses a guard condition so it runs once; most of the time a `key` or a derived value is the cleaner solution — see [[b4-derived-state]].)

## State as a Snapshot {#b4-state-snapshots}

**State as a snapshot** is the rule that, within a single render, a state variable has one fixed value — the value React provided when that render started. Setting state asks for a *future* render with a new value; it never changes the variable in the current render, nor in any function created during it.

This is the single most important idea for reasoning about state. Look at a handler that calls the setter three times:

```jsx title="Snapshot.jsx"
function App() {
  const [count, setCount] = useState(0);
  console.log('render, count =', count);

  function handleClick() {
    setCount(count + 1);
    setCount(count + 1);
    setCount(count + 1);
    console.log('after setters, count =', count);
  }

  return <button onClick={handleClick}>+3?</button>;
}
```

```output
render, count = 0
```

That line comes from the first render. Click once and the console adds:

```output
after setters, count = 0
render, count = 1
```

All three calls ran with `count` equal to `0`, so each said "set it to 1". The log line after them still prints `0`, because `count` is a `const` in this render's closure — nothing can reassign it. The next render receives `1`.

The snapshot also holds across time. A function created during a render keeps that render's values even if it runs much later:

```jsx title="SnapshotTimeout.jsx"
function App() {
  const [count, setCount] = useState(0);
  console.log('render', count);

  function handleClick() {
    setCount(count + 1);
    setTimeout(() => {
      console.log('timeout sees count =', count);
    }, 100);
  }

  return <button onClick={handleClick}>go</button>;
}
```

After one click, the output is:

```output
render 0
render 1
timeout sees count = 0
```

By the time the timeout fires, the screen shows 1 and React has already rendered again. The timeout still logs `0`: it was created by the render in which `count` was `0` and it closed over that value ([[b1-closures]]). The exact delay between the lines depends on timers, but the order and values do not.

Why design it this way? Because it makes every render self-consistent. A handler that sends a message and then shows "Sent to *recipient*" will name the recipient that was selected when the user clicked, even if they changed the selection while the request was in flight. The cost is the **stale closure**: a long-lived callback (an interval, a subscription) that keeps reading an old value. The fix for stale reads of the *previous* value is the updater function, next.

## Functional / Updater State Updates {#b4-functional-state-updates}

A **functional update** (or **updater function**) passes the setter a function instead of a value: `setCount(c => c + 1)`. React calls that function with the most recent pending state — including updates queued earlier in the same event — and uses its return value as the new state.

Change the three-setter example to use updaters:

```jsx title="Updater.jsx"
function App() {
  const [count, setCount] = useState(0);
  console.log('render, count =', count);

  function handleClick() {
    setCount((c) => c + 1);
    setCount((c) => c + 1);
    setCount((c) => c + 1);
  }

  return <button onClick={handleClick}>+3</button>;
}
```

```output
render, count = 0
```

After one click the console adds `render, count = 3`. React queued three functions. While rendering, it ran them in order: `0 → 1`, `1 → 2`, `2 → 3`. Each updater received the result of the one before, not the snapshot value.

### How the queue mixes values and updaters

The setter queue accepts both forms. A plain value means "replace with this"; a function means "compute from the previous". React processes the queue in order:

| Queued update | Input | Result |
|---|---|---|
| `setCount(count + 5)` with `count = 0` | (ignored) | 5 |
| `setCount(c => c + 1)` | 5 | 6 |
| `setCount(42)` | (ignored) | 42 |

The final state is `42`: a plain value overwrites whatever came before it.

### When you need an updater

Use the updater form whenever **the next state depends on the previous state** and the code might not see the latest value:

- Several updates to the same state in one event, as above.
- Callbacks that outlive the render that created them: `setInterval`, timeouts, WebSocket handlers, `await` in an async function. These close over an old snapshot; `setCount(count + 1)` inside an interval keeps writing the same number, while `setCount(c => c + 1)` always increments.
- Callbacks you want to keep stable (for `useCallback` or effect dependencies). An updater does not read `count`, so `count` need not be a dependency.

When the next state does not depend on the previous one — `setName(e.target.value)`, `setOpen(false)` — pass the value. Using an updater everywhere is harmless but adds noise.

Updaters must be **pure**: take the previous value, return the next one, nothing else. Do not call APIs or set other state inside them. In Strict Mode, React calls updaters twice in development to expose impure ones. Name the parameter after the state (`prev`, `c`, `todos => …`) so it is clear what it holds. [[b4-usestate-functional-updates]] has more patterns.

## State Update Batching {#b4-state-update-batching}

**Batching** is React's practice of collecting all state updates made during one event and processing them together in a single re-render, rather than re-rendering after each setter call.

You have already seen it: three `setCount` calls produced one render, not three. It also applies across different state variables. A handler that calls `setFirstName`, `setLastName` and `setSaving` renders once, so the screen never shows a half-updated combination such as a new first name with an old last name.

Like a waiter who takes the whole table's order before going to the kitchen, React waits until the event handler has finished running. Only then does it render. This is also why the snapshot rule holds: during the handler, no render has happened yet.

### Automatic batching in React 18 and later

Before React 18, batching happened only inside React event handlers. Updates in a `setTimeout`, a promise callback or a native event listener each caused their own render. **Since React 18, with `createRoot`, all updates are batched automatically**, wherever they come from:

```jsx title="AutoBatching.jsx"
function App() {
  const [count, setCount] = useState(0);
  const [done, setDone] = useState(false);
  console.log('render', count, done);

  function handleClick() {
    setTimeout(() => {
      setCount((c) => c + 10);
      setDone(true); // batched with the line above: one render
    }, 100);
  }

  return <button onClick={handleClick}>go</button>;
}
```

After a click, the timeout produces a single `render 10 true` line, not a `render 10 false` followed by `render 10 true`. Code that still uses the legacy `ReactDOM.render` API keeps the old behaviour.

Batching is per *task*, not across time. Two clicks are two separate events and produce two renders; React will not merge a click with a later one. Intentional user events such as clicks are also never merged with one another — each is processed before the next.

### Opting out

Very rarely you need the DOM updated *immediately*, for example to scroll to an element that a state change just added. `flushSync` from `react-dom` forces the updates inside its callback to render synchronously:

```jsx
import { flushSync } from 'react-dom';

flushSync(() => {
  setMessages([...messages, newMessage]);
});
// The DOM now contains the new message
listRef.current.lastChild.scrollIntoView();
```

`flushSync` defeats batching and can hurt performance, so it is a last resort.

## Scheduled State Updates {#b4-scheduled-state-updates}

A **scheduled state update** is the idea that a setter does not perform the update; it **enqueues** it, and React decides *when* to render. Calling `setX` adds an entry to the component's update queue and asks React's scheduler to process it. The render happens later — after the current event handler for a click, or possibly later still for low-priority work.

So far "later" has meant "after the handler". With concurrent features, React can also give updates different priorities ([[b4-update-priorities]]):

- Updates from discrete user input such as clicks and key presses are urgent and processed promptly, before the next event.
- Updates wrapped in `startTransition` are marked as non-urgent. React may render them in the background, interrupt that work if something urgent arrives, and show the result when it is ready ([[b4-transitions]]).

```jsx
function SearchPage() {
  const [text, setText] = useState('');
  const [query, setQuery] = useState('');
  const [isPending, startTransition] = useTransition();

  function handleChange(e) {
    setText(e.target.value);           // urgent: the input must echo the key press
    startTransition(() => {
      setQuery(e.target.value);        // can wait: re-filtering a big list
    });
  }
  // ...
}
```

Both setters enqueue updates; the scheduler processes them with different priorities. Typing stays responsive because the expensive render for `query` can be interrupted by the next key press.

Scheduling has practical consequences you should design for:

- **You cannot read the new value right after setting it.** If you need the next value in the same handler, compute it into a local variable first: `const next = count + 1; setCount(next); send(next);`.
- **A render may not be committed.** In concurrent rendering, React can start rendering, throw the work away and start again. That is why render code must be pure ([[b4-pure-rendering]]): only the committed result is real.
- **Setting state on an unmounted component does nothing.** React 18 removed the old warning about it, because it was mostly noise. Effects still need cleanup to avoid wasted work and race conditions ([[b4-effect-cleanup]]).

## How it works internally

Each component instance on screen is backed by a **fiber** ([[b4-fiber]]), React's internal record for that instance. The fiber holds a linked list of hooks in call order. Each `useState` hook stores its current value and a **queue** of pending updates.

```mermaid title="From setter call to screen"
sequenceDiagram
  participant H as Event handler
  participant Q as Hook update queue
  participant S as Scheduler
  participant R as Render
  participant D as DOM
  H->>Q: setCount(c => c + 1) appends update
  H->>S: request render of this fiber
  H->>Q: more setters append more updates
  Note over H: handler returns
  S->>R: process work (batched)
  R->>Q: apply queued updates in order
  R->>R: call component with new state
  R->>D: commit only what changed
```

When the component renders, `useState` applies the queued updates in order to the stored value and returns the result. Values replace; updater functions are called with the running result. Then React compares the new output with the old and commits the differences. A bailout happens when the computed state is `Object.is`-equal to the current one.

## Worked example: a stopwatch

A stopwatch exercises snapshots, updaters and long-lived callbacks together.

```jsx title="Stopwatch.jsx"
function Stopwatch() {
  const [running, setRunning] = useState(false);
  const [seconds, setSeconds] = useState(0);

  useEffect(() => {
    if (!running) return;
    const id = setInterval(() => {
      // An updater: this callback was created once, so `seconds`
      // in its closure would stay at the value from that render.
      setSeconds((s) => s + 1);
    }, 1000);
    return () => clearInterval(id);
  }, [running]);

  return (
    <div>
      <p>{seconds}s</p>
      <button onClick={() => setRunning(!running)}>{running ? 'Stop' : 'Start'}</button>
      <button onClick={() => { setRunning(false); setSeconds(0); }}>Reset</button>
    </div>
  );
}

function App() {
  return <Stopwatch />;
}
```

The effect ([[b4-useeffect]]) starts an interval when `running` becomes true and clears it when it becomes false. The interval callback is created once per start, so if it wrote `setSeconds(seconds + 1)` it would read the `seconds` from the render that started it — say `0` — and set `1` every second forever. The updater reads the latest queued value instead, so the display counts up. Reset calls two setters; batching means they produce one render, so you never see "stopped but still showing 12s" for a frame.

## In real systems

- **Local UI state** — open menus, selected tabs, form drafts — lives in `useState` near where it is used ([[b4-state-placement]]).
- **Complex transitions** with many related fields move to `useReducer` ([[b4-usereducer]]), which uses the same queue and batching.
- **Server data** — lists fetched from an API — is usually held in a query cache such as TanStack Query rather than `useState`, because caching, refetching and invalidation are different problems ([[b4-server-vs-client-state]]).
- **Shareable UI state** such as filters often lives in the URL so users can bookmark it ([[b4-use-search-params]]).

## Common mistakes

- **Reading state right after setting it.** The variable is the snapshot; compute the next value into a local variable if you need it.
- **`setCount(count + 1)` in an interval or after `await`.** It reads a stale snapshot; use `setCount(c => c + 1)`.
- **Mutating then setting the same object.** React compares references and skips the update. Create a new object or array.
- **Expecting a prop change to update state initialised from it.** Initial state is read once; use the prop directly, or reset with a `key`.
- **`useState(expensive())`.** Runs every render; pass `useState(expensive)`.
- **Storing values that can be computed.** Extra state must be kept in sync by hand and eventually drifts; compute during render.
- **Calling a setter in the component body.** Causes "Too many re-renders"; move it into a handler or effect.

## Interview perspective

**"Is `setState` synchronous?"** Neither "yes" nor "no" is the full answer. The call returns immediately after enqueuing an update; the re-render happens later, batched with other updates from the same event. Inside the handler, the state variable keeps its snapshot value. Mention that React 18 made batching automatic outside event handlers too, and that `flushSync` exists for the rare case that needs an immediate DOM update.

**"What does this print?"** — the three `setCount(count + 1)` puzzle. Explain the snapshot (all three read `0`), then the fix with updaters, then how mixed queues resolve. Interviewers often follow up with a `setTimeout` reading state; the answer is the value from the render that created the callback.

**"Why does `setCount(c => c + 1)` fix an interval?"** The interval callback closes over the render that created it. An updater receives the latest pending state from React instead of reading the closed-over variable.

**"When would you copy props into state?"** Only for an intentionally independent editable copy, named `initialX`, reset with a `key` when the source entity changes.

```quiz
Q: `count` is 0. A click handler runs `setCount(count + 1); setCount(c => c * 10); setCount(c => c + 2);`. What is `count` on the next render?
- [ ] 3
- [ ] 2
- [x] 12
- [ ] 1
> React processes the queue in order. The first entry is a value: 0 + 1 = 1. The second is an updater given 1, returning 10. The third is given 10, returning 12. Only the first expression read the snapshot.
```

```quiz
Q: Inside an event handler, `setName('Grace')` is called and the next line is `console.log(name)`. The current render has `name === 'Ada'`. What is logged?
- [x] `Ada`, because `name` is this render's snapshot and the setter only schedules a new render
- [ ] `Grace`, because setters are synchronous
- [ ] `undefined`, because state is cleared while an update is pending
- [ ] It depends on whether the handler is async
> `name` is a `const` captured when this render ran. The setter queues an update for the next render; nothing can reassign the current variable, whether the handler is async or not.
```

```quiz
Q: A component is created with `<Editor initialText={doc.text} />` and calls `useState(initialText)`. The parent later passes a different `doc`. What happens to the editor's state?
- [ ] It updates to the new `doc.text` automatically
- [x] It keeps the old text, because the initial value is used only on the first render
- [ ] React throws a warning and resets it
- [ ] It becomes `undefined`
> `useState` ignores its argument after the first render. To start fresh for a new document, render `<Editor key={doc.id} … />` so React creates a new component instance.
```

## Practice

1. Fix `BrokenCounter` from the introduction and explain each of the two problems it had.
2. Predict, then check, what a handler with `setScore(score + 2); setScore(s => s * 2); setScore(score - 1)` produces from `score = 5`.
3. Build a "Send" button that waits two seconds (with `setTimeout`) and then logs the recipient. Change the recipient during the wait and explain which name is logged.
4. Write a `useToggle` hook returning `[on, toggle]` where `toggle` is stable across renders. Why does it need an updater?
5. Add `console.log('render')` to a component that sets two state variables from inside a `fetch(...).then(...)`. Count the renders and relate it to automatic batching.

## Quick revision {#quick-revision}

- State = component-owned data that changes over time; setting it triggers a re-render. Local variables cannot do this.
- `const [x, setX] = useState(initial)`; hooks are matched by call order; state is per component instance and position.
- Props: from parent, read-only. State: owned, changed via setter. One component's state is often another's props.
- Initial state is read on the first render only. `useState(fn)` runs `fn` once (lazy init). Store a function with `useState(() => fn)`.
- State initialised from a prop does not follow later prop changes; reset with `key`.
- Setter = enqueue update + request render. No immediate change, no direct DOM write.
- Same value (`Object.is`) → bailout. Mutating then setting the same reference is ignored.
- Snapshot: within a render, state is constant; callbacks keep the values of the render that created them.
- Updater `setX(prev => next)` gets the latest pending value; use when next depends on previous, in intervals/async, or for stable callbacks. Must be pure.
- Queue resolves in order: values replace, updaters transform.
- Batching: all updates in one event → one render. React 18+ `createRoot` batches timeouts, promises and native events too. `flushSync` opts out.
- Updates are scheduled; transitions mark low-priority work; render code must be pure because renders can be discarded.

## Key takeaways {#key-takeaways}

- State is React-held memory per component instance; changing it through the setter is what causes a re-render.
- A setter schedules a future render — it never changes the variable in the code that is running now.
- Every render is a snapshot, and every function created in that render sees that snapshot's values.
- Use an updater function whenever the next value depends on the previous one and the code might hold an old snapshot.
- React batches updates from one event into one render, everywhere since React 18.
- Keep state minimal: no constants, no copies of props without reason, nothing you can compute.
