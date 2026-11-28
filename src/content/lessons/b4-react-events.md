---
summary: React lets you respond to clicks, typing and other user actions by attaching handler functions to JSX elements. You will learn how to write event handlers correctly, why you pass a function instead of calling one, how handlers read state and props, and how to pass handlers down as props so child components can report what happened to their parents.
difficulty: beginner
minutes: 45
objectives:
  - Attach an event handler to a JSX element and explain why `onClick={fn}` differs from `onClick={fn()}`
  - Pass arguments to a handler without calling it during render
  - Explain why event handlers, not rendering, are the place for side effects
  - Design a component that accepts a handler prop and calls it with useful data
  - Debug handlers that see stale state or fire on every render
---

## Introduction

A user interface that never responds to the user is a poster. Every interactive feature, from a "Like" button to a multi-step checkout, starts with the same question: *when the user does something, what code runs?*

In the plain browser you answer that with `addEventListener` ([[b3-add-event-listener]]): find an element, then register a function to call when an event such as `click` happens on it. React keeps the idea but changes where you write it. Instead of finding elements after they exist, you declare the response next to the markup, as a prop:

```jsx title="LikeButton.jsx"
function LikeButton() {
  function handleClick() {
    console.log('liked');
  }
  return <button onClick={handleClick}>Like</button>;
}
```

Clicking the button once prints:

```output
liked
```

That function, `handleClick`, is an **event handler**: a function you give to React that React calls when a particular event happens on a particular element. This lesson covers how to write handlers (Event Handlers) and how to pass them between components (Passing Handlers as Props). The object React hands to the handler is the subject of [[b4-synthetic-events]], and how an event travels through nested elements is covered in [[b4-event-propagation]].

## Before you start

- [[b4-jsx]] — handlers are written as JSX attributes in curly braces.
- [[b4-props]] — passing a handler to a child is passing a prop.
- [[b4-state]] — most handlers end by calling a state setter, and the "snapshot" behaviour of state explains what a handler sees.
- [[b1-closures]] — a handler is a closure over the render that created it.
- [[b3-dom-events]] — helpful background on what a browser event is.

## The intuition

Think of rendering as writing instructions, and handlers as the instructions for "what to do later". When React renders `<button onClick={handleClick}>`, nothing is clicked yet. You are handing React a function and saying: *keep this; if the button is clicked, call it*. React stores it and calls it, possibly many seconds later, when the user acts.

That framing explains the most common beginner bug before you meet it. If you write `onClick={handleClick()}`, you are not handing over a function. You are calling it right now, during rendering, and handing over whatever it returns.

## Event Handlers {#b4-event-handlers}

An **event handler** in React is a function you pass to a built-in element (such as `<button>`, `<input>` or `<form>`) through a prop whose name starts with `on`, like `onClick`, `onChange` or `onSubmit`. React calls the function when that event happens on that element, passing it an event object that describes what happened.

### Three ways to write one

You can define the handler as a named function inside the component, as an inline function, or as an inline arrow function. All three produce the same result:

```jsx title="ThreeStyles.jsx"
function ThreeStyles() {
  function handleNamed() {
    console.log('named');
  }
  return (
    <div>
      <button onClick={handleNamed}>Named</button>
      <button onClick={function () { console.log('inline function'); }}>Inline</button>
      <button onClick={() => console.log('arrow')}>Arrow</button>
    </div>
  );
}
```

Clicking the three buttons in order prints:

```output
named
inline function
arrow
```

Named functions are easier to read once a handler grows past one line, and they give the function a name in stack traces. Inline arrows are convenient for short handlers and for passing arguments (shown below). There is no correctness difference.

### Naming conventions

Two conventions are almost universal in React code. **Handler functions are named `handle` + event** (`handleClick`, `handleSubmit`, `handleEmailChange`). **Props that receive handlers are named `on` + event** (`onClick`, `onSelect`, `onDelete`). The `on` prefix mirrors the built-in props; the `handle` prefix makes it obvious which local functions exist to respond to events. Neither is enforced, but readers rely on them.

The built-in prop names are **camelCase**: `onClick`, not `onclick` as in HTML, and `onMouseEnter`, not `onmouseenter`. Writing the lowercase HTML form produces a React warning and the handler is not attached as an event listener.

### Pass the function, do not call it

This is the mistake every React developer makes at least once:

```jsx title="CalledDuringRender.jsx"
function CalledDuringRender() {
  function handleClick() {
    console.log('clicked');
  }
  // Bug: handleClick() runs while rendering; onClick receives undefined.
  return <button onClick={handleClick()}>Click me</button>;
}
```

Rendering this component prints `clicked` immediately, before anyone touches the button, and clicking afterwards prints nothing. The parentheses call the function while React evaluates the JSX, and `onClick` receives its return value, `undefined`. If the handler sets state, the result is worse: setting state during render triggers another render, which calls the handler again, and React stops with a "Too many re-renders" error.

| You write | What React receives | When the code runs |
|---|---|---|
| `onClick={handleClick}` | the function | on each click |
| `onClick={handleClick()}` | the function's return value | during every render |
| `onClick={() => handleClick()}` | a new function that calls `handleClick` | on each click |

### Passing arguments

Often the handler needs to know *which* item was clicked. You cannot write `onClick={remove(id)}` for the reason above. Wrap the call in an arrow function so that the call happens on click:

```jsx title="TodoList.jsx"
function TodoList() {
  const [todos, setTodos] = useState([
    { id: 1, text: 'Write lesson' },
    { id: 2, text: 'Review lesson' },
  ]);

  function remove(id) {
    setTodos(todos.filter((t) => t.id !== id));
    console.log('removed', id);
  }

  return (
    <ul>
      {todos.map((t) => (
        <li key={t.id}>
          {t.text} <button onClick={() => remove(t.id)}>Delete</button>
        </li>
      ))}
    </ul>
  );
}
```

Clicking the second "Delete" button prints:

```output
removed 2
```

Each arrow function closes over its own `t`, so each button remembers its own `id`. This is ordinary JavaScript closure behaviour ([[b1-closures]]), not a React feature. If you also need the event object, accept it and forward it: `onClick={(e) => remove(t.id, e)}`.

### Handlers read the render they came from

A handler is created during a render, so it sees the props and state *of that render*. Calling a setter does not change the variable inside the running handler; it asks React for a new render with a new value:

```jsx title="Snapshot.jsx"
function Snapshot() {
  const [count, setCount] = useState(0);
  function handleClick() {
    setCount(count + 1);
    console.log('inside handler:', count);
  }
  return <button onClick={handleClick}>Count: {count}</button>;
}
```

Clicking twice prints:

```output
inside handler: 0
inside handler: 1
```

The first click's handler belongs to the render where `count` was 0, so it logs 0 even after calling the setter; the button then shows 1. [[b4-state]] explains this snapshot model in depth, and [[b4-stale-closures]] covers what goes wrong when a handler outlives its render, for example inside a `setTimeout`.

### Handlers are where side effects belong

Rendering must be pure ([[b4-pure-rendering]]): given the same props and state it returns the same JSX and changes nothing outside itself. Event handlers have no such rule. They run *because* the user did something, so they are the natural place to change state, send a request, write to `localStorage`, focus an input or start an animation. If you find yourself wanting an Effect to react to a click, the code usually belongs in the handler instead; [[b4-events-vs-effects]] covers that decision.

Handlers can be `async`. React does not wait for the returned promise, so any error after an `await` is your responsibility to catch, and state updates after the `await` run in a later task.

### Which elements accept handlers

Only built-in elements turn `onClick` into a real event listener. On your own component, `onClick` is an ordinary prop with no special meaning: `<Card onClick={...} />` does nothing unless `Card` passes the function to a built-in element inside it. That is the subject of the next section.

## Passing Handlers as Props {#b4-passing-handlers}

**Passing handlers as props** means a parent component gives a child a function, and the child calls that function when something happens. It is how a child tells its parent about an event without knowing what the parent will do with it. Data flows down through props; notifications flow up through handler props.

### A reusable button

Start with the simplest case. A styled `Button` should not decide what a click means; each use of it decides:

```jsx title="Toolbar.jsx"
function Button({ onClick, children }) {
  return (
    <button className="btn" onClick={onClick}>
      {children}
    </button>
  );
}

function Toolbar() {
  return (
    <div>
      <Button onClick={() => console.log('playing')}>Play</Button>
      <Button onClick={() => console.log('uploading')}>Upload</Button>
    </div>
  );
}

function App() {
  return <Toolbar />;
}
```

Clicking "Play" then "Upload" prints:

```output
playing
uploading
```

`Button` forwards the `onClick` prop to the real `<button>`. The same component now serves two purposes, and neither use had to change `Button`.

### Reporting data, not just "something happened"

The more useful pattern is a child that calls the handler *with information*. The parent owns the state; the child knows what the user picked:

```jsx title="ColorPicker.jsx"
const COLORS = ['red', 'green', 'blue'];

function Swatches({ onSelect }) {
  return (
    <div>
      {COLORS.map((c) => (
        <button key={c} onClick={() => onSelect(c)}>{c}</button>
      ))}
    </div>
  );
}

function App() {
  const [color, setColor] = useState('none');
  function handleSelect(c) {
    setColor(c);
    console.log('selected', c);
  }
  return (
    <div>
      <p>Selected: {color}</p>
      <Swatches onSelect={handleSelect} />
    </div>
  );
}
```

Clicking "green" prints `selected green` and the paragraph updates. Notice the division of work. `Swatches` translates a low-level browser event (a click on a specific button) into a meaningful, application-level event (`onSelect('green')`). `App` decides what selecting a colour means. This is the mechanism behind lifting state up ([[b4-lifting-state]]): the state lives in the common parent, and children change it only by calling handlers they were given.

Name such props after what they mean in your domain (`onSelect`, `onAddToCart`, `onPlayMovie`), not after the browser event that triggers them. If `Swatches` later supports keyboard selection, `onSelect` still makes sense; `onClick` would not.

### Passing a handler through several levels

Handlers can be passed down any number of levels, but each intermediate component must accept and forward the prop even if it does not use it. Two or three levels is normal. When many layers only forward a handler, consider composition (passing the inner element as `children`) or context ([[b4-shared-state]]) instead.

### Handler identity and re-renders

A function defined inside a component is a new function object on every render. For most components this does not matter: React compares nothing about it, attaches the new function, and moves on. It matters only when a child is wrapped in `memo`, because `memo` skips re-rendering when props are equal by `Object.is`, and a new function is never equal to the previous one. In that case `useCallback` keeps the same function between renders while its dependencies are unchanged. With the React Compiler (React 19 ecosystem), this memoisation is often inserted automatically. Do not add `useCallback` everywhere by reflex; add it where a measured re-render problem or a dependency array needs a stable function ([[b4-referential-equality]]).

### Optional handlers

A component may accept a handler that the parent does not always pass. Call it safely with optional chaining, `onClose?.()`, or give the prop a default. Calling an `undefined` prop throws `TypeError: onClose is not a function` at click time, which is easy to miss in testing.

## How it works internally

When React renders `<button onClick={handleClick}>`, it does **not** call `button.addEventListener('click', handleClick)`. Since React 17 it attaches one listener per event type to the **root container** (the DOM node passed to `createRoot`), and stores your handler on the internal fiber for the button. When a native click reaches the root, React looks at the event's target, walks up its own component tree collecting `onClick` handlers, wraps the native event in a synthetic event object, and calls each handler in order. This is event delegation ([[b3-event-delegation]]) done for you.

Two consequences are worth knowing now. Changing a handler between renders is cheap, because no DOM listener is removed or added. And React can attach behaviour consistently across browsers, which is why the handler receives a React event object rather than the raw browser event. Both are explored in [[b4-synthetic-events]] and [[b4-event-propagation]].

Updates made inside a handler are **batched**: if a handler calls three setters, React re-renders once after the handler returns, not three times. Since React 18 this batching also applies inside promises, timeouts and native listeners.

## In real systems

Design-system components (buttons, menus, dialogs, data tables) accept handler props such as `onOpenChange`, `onSortChange` or `onRowClick`, and call them with structured data rather than raw events. This keeps the component reusable across products and makes it testable: a test renders the component with a mock function and asserts it was called with the right arguments, often using a library such as Testing Library's `user-event` ([[b4-user-event]]).

Large forms pass `onChange` handlers to many fields; teams either use one handler that reads `e.target.name` or a form library that generates handlers ([[b4-forms]]). Analytics code is usually added inside handlers, next to the state change, because that is where the meaning of the action is known.

## Trade-offs and alternatives

Declaring handlers in JSX keeps behaviour next to the markup it belongs to, which is easier to read than separately registered listeners. The cost is that React controls the listener: you cannot pass listener options such as `{ passive: false }` or `{ once: true }` through JSX. When you need those, or need to listen to `window`, `document` or a third-party DOM node, use `addEventListener` inside an Effect with a cleanup function, and remember to remove the listener.

Inline arrow handlers are clear and fine by default. Pulling handlers into `useCallback` adds dependency arrays to maintain and only pays off with memoised children or Effect dependencies.

## Common mistakes

**Calling the handler during render.** `onClick={save()}` runs `save` on every render. Pass `save` or `() => save()`.

**Lowercase event names.** `onclick` is HTML; React needs `onClick`.

**Expecting `onClick` on a custom component to work automatically.** It is only a prop until the component forwards it to a DOM element.

**Reading state right after setting it.** The handler sees the snapshot from its render. Compute the next value in a variable, use it, then pass it to the setter, or use an updater function.

**Putting interaction logic in an Effect.** "When the button is clicked, send the request" belongs in the click handler, not in an Effect that watches a flag.

**Forgetting `key` or using an index while handlers close over item ids.** The handler itself is fine; incorrect keys make React reuse the wrong row's state ([[b4-keys]]).

## Interview perspective

**"What is the difference between `onClick={handle}` and `onClick={handle()}`?"** The first passes a function for React to call later; the second calls it during render and passes the result. Mention the infinite render loop when the handler sets state.

**"How does a child component communicate with its parent?"** The parent passes a function as a prop; the child calls it with data. Good answers add the naming convention (`onX` props, `handleX` functions) and that this is how lifted state is updated.

**"Does an inline arrow function hurt performance?"** Usually not. It creates a new function each render, which only matters for `memo` children or dependency arrays; then use `useCallback`. Interviewers like hearing that you measure before optimising.

**Follow-up: "Where does React actually attach the listener?"** On the root container, not the element, since React 17 (previously `document`).

```quiz
Q: A component renders `<button onClick={setOpen(true)}>Open</button>`. What happens?
- [ ] The menu opens when the button is clicked
- [ ] Nothing happens, because `setOpen` is not a function
- [x] `setOpen(true)` runs during render, and React reports too many re-renders
- [ ] React warns about lowercase event names but still works
> The parentheses call `setOpen` while rendering. Setting state during render schedules another render, which calls it again, so React throws "Too many re-renders". Write `onClick={() => setOpen(true)}` so the call happens on click.
```

```quiz
Q: Why should a `Swatches` component expose `onSelect(color)` instead of `onClick(event)`?
- [ ] React only allows built-in names on built-in elements
- [x] The parent cares about which colour was chosen, not how; the child translates the browser event into a domain event
- [ ] `onClick` cannot be passed as a prop
- [ ] `onSelect` is faster because it avoids synthetic events
> A domain-level handler hides the interaction detail (click, key press, touch) and passes the useful data. `onClick` can be a prop, but naming it after the browser event leaks implementation detail and fits poorly once other inputs trigger it.
```

## Practice

1. Build a `Counter` with "+1" and "Reset" buttons. Then add a "+3" button whose handler calls the setter three times, and explain the result using the snapshot model and updater functions.
2. Write a `Rating` component that renders five star buttons and calls `onRate(n)` with the star number. Use it from a parent that displays the chosen rating.
3. Make a `ConfirmDialog` with optional `onConfirm` and `onCancel` props. Make sure omitting either does not crash.
4. Find a handler in your own code that is wrapped in `useCallback`. Decide whether anything depends on its identity; if nothing does, explain why removing it is safe.

## Quick revision {#quick-revision}

- An event handler is a function passed to a built-in element via a camelCase `on*` prop; React calls it when the event happens.
- Pass a function (`onClick={fn}` or `onClick={() => fn(id)}`), never the result of calling one (`onClick={fn()}`).
- Convention: `handleX` for handler functions, `onX` for handler props.
- Handlers close over the props and state of the render that created them; setters do not change the current variable.
- Side effects belong in handlers, not in rendering.
- Children report events by calling handler props with data; this is how lifted state is updated.
- `onClick` on a custom component is a plain prop until forwarded to a DOM element.
- React attaches one listener per event type at the root container (React 17+) and batches state updates made inside handlers.
- New handler functions each render only matter for `memo` children or dependency arrays (`useCallback`).

## Key takeaways {#key-takeaways}

- Rendering declares handlers; React calls them later, when the user acts.
- The difference between passing a function and calling one is the single most common handler bug.
- A handler sees a snapshot of state from its render.
- Handler props let children notify parents in domain terms, keeping components reusable.
- Event handlers are the right home for side effects triggered by user actions.
