---
summary: Class components were how React apps held state for most of its history, and millions of lines of them are still in production. You will learn to read one confidently — `this.props`, `this.state`, `setState` and the constructor — and to predict what it does, so you can maintain, debug and migrate legacy code.
difficulty: intermediate
minutes: 45
objectives:
  - Explain how a class component maps onto the function-component model you already know
  - Read `this.props` and explain why reading it late can show newer values than a function component would
  - Predict the result of `setState` calls, including shallow merging, batching and updater functions
  - Debug the classic "`this` is undefined" error and choose a correct binding style
  - Explain what a constructor must do, what it must not do, and when it can be omitted
---

## Introduction

Open almost any React codebase older than about 2020 and you will meet code like this:

```jsx title="Legacy.jsx"
class Welcome extends React.Component {
  render() {
    return <h1>Hello, {this.props.name}</h1>;
  }
}
```

This is a **class component**: a JavaScript class that extends `React.Component` and has a `render` method returning JSX. Before Hooks arrived in React 16.8 (February 2019), classes were the only way for a component to have state or react to mounting and unmounting. Function components existed, but they could only turn props into JSX.

Today new React code is written with functions and Hooks, and the React team recommends that. Classes are not deprecated, though. React 19 still supports `React.Component` fully, and a large share of production code — admin panels, design systems, long-lived products — is still written with them. A frontend engineer is regularly asked to fix a bug in one, add a feature to one, or migrate one to Hooks. All three require reading the class fluently.

This lesson teaches reading. It covers the three things every class component is built from: props reached through `this.props`, state held in `this.state` and changed with `setState`, and the constructor that sets things up. The methods React calls at particular moments — mounting, updating, unmounting — are taught in [[b4-class-lifecycle]], and APIs that have since been removed are covered in [[b4-legacy-apis]].

## Before you start

- **Components and props** — that a component is a function of its props returning UI. See [[b4-class-components-foundations]] and [[b4-function-vs-class]].
- **State and re-rendering** — what `useState` does and why setting state causes a re-render. See [[b4-usestate]] and [[b4-state-update-batching]].
- **JavaScript classes and `this`** — `class`, `extends`, `super`, and how `this` is decided by how a function is called. The lesson recaps the part of `this` that matters.

## The intuition

A function component is called again on every render. Each call gets fresh local variables, and React hands back state through `useState`. Nothing lives "inside" the component between renders except what React stores for it.

A class component turns that around. React creates **one instance** of the class when the component first appears, and keeps that same object for as long as the component stays on screen. Every render is a call to `instance.render()`. Because the object persists, it can carry things on itself: `this.props` (React overwrites it with the latest props before each render), `this.state` (React overwrites it with the latest state), and any other fields you attach.

A useful translation table to keep in your head while reading legacy code:

| Function component | Class component |
|---|---|
| `function Welcome(props)` | `class Welcome extends React.Component` |
| The function body | `render()` |
| `props.name` | `this.props.name` |
| `const [count, setCount] = useState(0)` | `this.state = { count: 0 }` and `this.setState({ count: 1 })` |
| `useRef` for a mutable value | an instance field, `this.timerId = …` |
| `useEffect(…, [])` | `componentDidMount` and `componentWillUnmount` |

The analogy stops working in one important place: a function component's props and state are **fixed for that render** (a snapshot), while `this.props` and `this.state` are properties of a long-lived mutable object, read *at the moment the code runs*. That difference causes most of the surprising bugs in class code, and it appears in each section below.

## this.props {#b4-this-props}

**`this.props`** is how a class component reads the props its parent passed in. When a parent renders `<Welcome name="Ada" />`, React sets `this.props` on the `Welcome` instance to `{ name: 'Ada' }` before calling `render`, and the component reads `this.props.name`. It is the class equivalent of the `props` parameter of a function component.

```jsx title="Welcome.jsx"
class Welcome extends React.Component {
  render() {
    const { name, unread } = this.props; // destructuring is common in legacy code
    return (
      <p>
        Hello, {name}. You have {unread} unread messages.
      </p>
    );
  }
}

function App() {
  return <Welcome name="Ada" unread={3} />;
}
```

The rendered page shows "Hello, Ada. You have 3 unread messages." The rules you know from function components still hold: props flow down from parent to child, the child must treat them as **read-only**, and `children` arrives as `this.props.children`. Assigning `this.props.name = 'x'` does not re-render anything and breaks React's assumptions; in development React freezes the props object, so the assignment throws in strict-mode code.

### Default props

Classes can declare fallbacks with a static `defaultProps` field:

```jsx title="Button.jsx"
class Button extends React.Component {
  static defaultProps = { variant: 'primary' };

  render() {
    return <button className={this.props.variant}>{this.props.children}</button>;
  }
}
```

`<Button>Save</Button>` renders with `className="primary"`. In React 19, `defaultProps` was removed for function components (use default parameter values instead), but it **still works for classes**, so you will keep seeing it. You may also see `static propTypes = {…}` next to it. React 19 removed `propTypes` checking entirely: the field is silently ignored, so it documents intent but validates nothing. Type checking now belongs to TypeScript.

### Why `this.props` is read at call time

React updates `this.props` on the same instance every time the parent re-renders with new props. Code inside `render` reads the current props, which is what you want. Code that runs *later* — in a `setTimeout`, after an `await`, in a subscription callback — reads `this.props` when it finally runs, and by then the props may have changed.

```jsx title="StaleOrFresh.jsx"
class Greeting extends React.Component {
  handleClick = () => {
    const { user } = this.props; // captured now
    setTimeout(() => {
      console.log('captured:', user, '| this.props:', this.props.user);
    }, 1000);
  };

  render() {
    return <button onClick={this.handleClick}>Follow {this.props.user}</button>;
  }
}
```

If the user clicks while the parent passes `user="Ada"`, and the parent switches to `user="Grace"` before the timer fires, the timer prints:

```output
captured: Ada | this.props: Grace
```

This is a classic legacy bug. Imagine a "Follow" button that confirms after a delay: reading `this.props.user` inside the callback confirms the wrong person. A function component would print `Ada` for both, because each render's `props` is its own constant. The fix in a class is what the first line does: **copy the props you need into local variables when the event happens**, then use the locals later.

Neither behaviour is "wrong" in general — sometimes you *want* the latest value, such as reading the current sort order inside a long-running poll. The point is to recognise which one the code does. When you migrate a class to Hooks, check every asynchronous read of `this.props`: the function version will see the snapshot instead, and if the old code relied on the latest value you need a ref ([[b4-mutable-ref-values]]).

> [!MISTAKE] Copying props into state
> Legacy code often does `this.state = { email: props.email }` in the constructor. The state is set once, so when the parent later passes a different `email`, the component keeps showing the old one. Read the prop directly in `render`, or, if the component really must own an editable copy, reset it by giving it a `key` that changes ([[b4-keys-state-reset]]).

## this.state & setState {#b4-this-state}

**`this.state`** is the class component's state: a single object holding every piece of data the component owns and that affects what it renders. **`this.setState(update)`** is the only correct way to change it. Calling `setState` asks React to merge the update into the state and re-render the component, much as calling a `useState` setter does in a function.

```jsx title="Counter.jsx"
class Counter extends React.Component {
  state = { count: 0, step: 1 };

  increment = () => {
    this.setState({ count: this.state.count + this.state.step });
  };

  render() {
    return (
      <button onClick={this.increment}>
        Count: {this.state.count}
      </button>
    );
  }
}
```

Three differences from `useState` explain almost every state bug you will find in a class component.

### Difference 1: updates are shallow-merged

A class has one state object, not one variable per value. `this.setState({ count: 5 })` **merges** `count` into the existing object and leaves `step` untouched. That is unlike a `useState` setter, which replaces its value entirely.

The merge is **shallow**: only top-level keys are merged. If state is `{ user: { name: 'Ada', email: 'a@x.io' } }` and you call `this.setState({ user: { name: 'Grace' } })`, the whole `user` object is replaced and `email` is gone. Nested objects must be copied by hand, `this.setState({ user: { ...this.state.user, name: 'Grace' } })`, exactly as you would with `useState` ([[b4-update-state-objects]]).

Never assign to `this.state` outside the constructor. `this.state.count = 5` changes the object but React is never told, so nothing re-renders, and the change can be overwritten by the next `setState`.

### Difference 2: `this.state` does not change immediately

`setState` does not update `this.state` on the spot. React queues the update and applies all queued updates before the next render. Since React 18 this **batching** happens everywhere — event handlers, timeouts, promises — not only in React event handlers as in React 17 and earlier.

```jsx title="Batching.jsx"
class Profile extends React.Component {
  state = { name: 'Ada', clicks: 0 };

  handleClick = () => {
    this.setState({ clicks: this.state.clicks + 1 });
    this.setState({ clicks: this.state.clicks + 1 });
    console.log('right after setState:', this.state.clicks);
    this.setState(
      prev => ({ clicks: prev.clicks + 1 }),
      () => console.log('callback sees:', this.state)
    );
  };

  render() {
    console.log('render', this.state.name, this.state.clicks);
    return <button onClick={this.handleClick}>+</button>;
  }
}

function App() {
  return <Profile />;
}
```

Mounting and then clicking once prints:

```output
render Ada 0
right after setState: 0
render Ada 2
callback sees: { name: 'Ada', clicks: 2 }
```

Walk through it. Both object updates read `this.state.clicks` while it is still `0`, so both queue `{ clicks: 1 }`. The `console.log` confirms `this.state` has not moved. The third call passes a function instead.

### Difference 3: the updater form and the callback

When the new state depends on the old, pass an **updater function**: `this.setState(prev => ({ clicks: prev.clicks + 1 }))`. React calls it with the state *as it will be after the earlier queued updates*, so it receives `{ clicks: 1 }` and produces `2`. The updater also receives the current props as a second argument, `(prevState, props) => …`. It is the class equivalent of `setCount(c => c + 1)` ([[b4-functional-state-updates]]), and the rule is the same: an updater must be pure, because React may call it more than once in development.

The optional second argument to `setState` is a **callback** that runs after the update has been applied and the component re-rendered. Our callback sees the final state. Modern code usually puts that kind of follow-up in `componentDidUpdate` instead, which sees every update rather than one ([[b4-class-lifecycle]]).

Only one render happens for all three calls: the batch is processed together, so the log shows `render Ada 2` once. `name` survives because of the shallow merge.

### What belongs in state

State should hold only data that affects rendering and cannot be computed from props or other state. A timer ID, a subscription handle, or a "has this run already" flag does not affect the output, so in a class it lives on the instance (`this.timerId = setInterval(…)`) — the class equivalent of `useRef`. Putting such values in state would cause pointless re-renders. Values computable from props, such as a filtered list, should be computed in `render` rather than stored ([[b4-derived-state]]).

## constructor {#b4-class-constructor}

The **constructor** is the standard JavaScript method that runs once when the class is instantiated. In a React class component, React calls it once when the component mounts, before the first `render`. It has two traditional jobs: initialising `this.state`, and binding event-handler methods to the instance.

```jsx title="SearchBox.jsx"
class SearchBox extends React.Component {
  constructor(props) {
    super(props); // must come first: sets this.props and allows use of `this`
    this.state = { query: props.initialQuery ?? '' };
    this.handleChange = this.handleChange.bind(this);
  }

  handleChange(event) {
    this.setState({ query: event.target.value });
  }

  render() {
    return <input value={this.state.query} onChange={this.handleChange} />;
  }
}
```

### `super(props)` first

A subclass constructor must call `super(…)` before touching `this`; that is a JavaScript rule, not a React one, and breaking it throws a `ReferenceError`. Passing `props` matters for a React-specific reason: `super(props)` makes `this.props` available inside the rest of the constructor. React sets `this.props` again after the constructor anyway, so `super()` without arguments works everywhere except the constructor body itself, where `this.props` would be `undefined`. Always write `super(props)`.

### Assign state, never call `setState`

The constructor is the one place where you assign `this.state = {…}` directly. Calling `this.setState` there does nothing useful: the component is not mounted yet, and React warns about it. Side effects — fetching data, starting timers, subscribing — also do not belong in the constructor. In development under `<StrictMode>`, React calls the constructor twice to expose impure code, and in concurrent rendering a constructor can run for a component that never mounts. Side effects belong in `componentDidMount` ([[b4-component-did-mount]]).

### Why binding exists

The binding line exists because of how JavaScript decides `this`. Inside a normal method, `this` is whatever object the method was called *on*. React stores `this.handleChange` as the `onChange` handler and later calls it as a plain function, not as `instance.handleChange()`. Class bodies are strict-mode code, so `this` is then `undefined`.

```jsx title="Unbound.jsx"
class Broken extends React.Component {
  state = { count: 0 };

  handleClick() {
    this.setState({ count: this.state.count + 1 });
  }

  render() {
    return <button onClick={this.handleClick}>{this.state.count}</button>;
  }
}
```

Clicking throws:

```output
TypeError: Cannot read properties of undefined (reading 'setState')
```

There are three fixes, and you will see all of them in legacy code:

| Style | Code | Notes |
|---|---|---|
| Bind in constructor | `this.handleClick = this.handleClick.bind(this)` | The original idiom. Creates one bound function per instance. |
| Arrow-function class field | `handleClick = () => { … }` | Most common in code from 2017 onward. The arrow captures `this` from the instance. |
| Arrow in JSX | `onClick={() => this.handleClick()}` | Works, but creates a new function every render, which defeats `PureComponent` checks on children. |

### When the constructor can be omitted

Public class fields (standard since ES2022, and compiled by Babel long before) let you write `state = {…}` and arrow-method fields directly in the class body. With both, the constructor has nothing left to do, so most later legacy code has none at all, like `Profile` above. You only need one when initial state is computed from props in a way that needs several statements, or for other one-time instance setup.

> [!WARNING] Initial state from props is set once
> `this.state = { query: props.initialQuery }` reads the prop only at construction. Naming the prop `initialQuery` (or `defaultQuery`) signals that later changes are deliberately ignored. If the prop is called `query`, the component is probably buggy in the way described in [[b4-this-props]].

## How it works internally

When React meets `<Counter />` for the first time, it checks whether `Counter.prototype.isReactComponent` exists — that is how it tells a class from a function, since both are functions in JavaScript. For a class it calls `new Counter(props)`, stores the instance on the component's **fiber** (React's internal record for that position in the tree, described in [[b4-reconciliation]]), and sets the instance's `props`, `state` and an internal `updater` object.

`setState` is defined on `React.Component.prototype` and does almost nothing itself: it hands the partial state to that updater, which adds an update to the fiber's queue and schedules a render. During the render, React walks the queue in order, merging each object or calling each updater function against the running result, then assigns the result to `instance.state` and calls `instance.render()`. That is why reading `this.state` straight after `setState` shows the old value: the queue has not been processed yet.

```mermaid title="From setState to the screen"
flowchart LR
  A["this.setState(partial)"] --> B["Update added to fiber queue"]
  B --> C["React schedules a render (batched)"]
  C --> D["Process queue: merge objects, call updaters"]
  D --> E["instance.state = result"]
  E --> F["instance.render()"]
  F --> G["Commit DOM changes, then setState callbacks"]
```

## Worked example: reading a real legacy component

Here is the kind of component you might inherit. Read it before the explanation.

```jsx title="TodoList.jsx"
class TodoList extends React.Component {
  static defaultProps = { title: 'Todos' };

  state = { items: [], draft: '' };

  handleDraft = event => {
    this.setState({ draft: event.target.value });
  };

  handleAdd = () => {
    if (!this.state.draft.trim()) return;
    this.setState(prev => ({
      items: [...prev.items, prev.draft.trim()],
      draft: '',
    }));
  };

  render() {
    const { title } = this.props;
    const { items, draft } = this.state;
    return (
      <section>
        <h2>
          {title} ({items.length})
        </h2>
        <input value={draft} onChange={this.handleDraft} />
        <button onClick={this.handleAdd}>Add</button>
        <ul>
          {items.map((item, i) => (
            <li key={i}>{item}</li>
          ))}
        </ul>
      </section>
    );
  }
}

function App() {
  return <TodoList />;
}
```

`title` comes from `defaultProps` because `App` passes none. State has two keys. `handleDraft` sets only `draft`; the shallow merge keeps `items`. `handleAdd` uses an updater because the new list depends on the previous one, builds a **new** array rather than pushing into the old one (mutating it would not trigger a re-render and would break comparison-based optimisations), and clears `draft` in the same update. Both handlers are arrow fields, so `this` is correct without a constructor. Typing "milk" and clicking Add shows "Todos (1)" with one list item.

One thing to flag in review: `key={i}` uses the index, which misbehaves once items can be removed or reordered ([[b4-rendering-lists]]). That bug is independent of classes.

The equivalent function component, for comparison:

```jsx title="TodoListHooks.jsx"
function TodoList({ title = 'Todos' }) {
  const [items, setItems] = useState([]);
  const [draft, setDraft] = useState('');

  function handleAdd() {
    if (!draft.trim()) return;
    setItems(prev => [...prev, draft.trim()]);
    setDraft('');
  }

  return (
    <section>
      <h2>
        {title} ({items.length})
      </h2>
      <input value={draft} onChange={e => setDraft(e.target.value)} />
      <button onClick={handleAdd}>Add</button>
      <ul>
        {items.map((item, i) => (
          <li key={i}>{item}</li>
        ))}
      </ul>
    </section>
  );
}
```

The single state object becomes two `useState` calls, `defaultProps` becomes a default parameter, and binding disappears.

## In real systems

Legacy class code shows up in a few predictable places. **Error boundaries** must still be classes in React 19, because there is no Hook for catching render errors ([[b4-error-lifecycle]]). **Older design systems and component libraries** often ship class components with `defaultProps`. **Large products** migrate gradually: classes and functions coexist in one tree indefinitely, because they interoperate fully — a class can render function children and vice versa, and both can consume context.

Teams usually migrate a class when they need to change it substantially, not all at once. A safe migration checks the three traps covered here: asynchronous reads of `this.props` and `this.state` (snapshot versus latest), state that was one merged object (split it, or use `useReducer`), and instance fields (turn them into refs).

## Trade-offs and alternatives

Classes group logic by **lifecycle moment**: all mount work in one method, all cleanup in another. Hooks group logic by **concern**: one effect sets up and tears down one subscription. As components grow, the class style scatters related code across methods and makes reuse awkward, which historically led to wrapper patterns such as higher-order components and render props ([[b4-render-props]]). Classes also force you to manage `this`. Those are the main reasons Hooks replaced them ([[b4-why-hooks]]).

Classes still have honest strengths: an explicit lifecycle that is easy to explain, and the only API for error boundaries. Rewriting working, tested class code purely for style is rarely worth the risk.

## Common mistakes

**Calling an unbound method.** `onClick={this.handleClick}` with a plain method throws when clicked. Use an arrow class field or bind in the constructor.

**Reading `this.state` right after `setState`.** It still holds the old value. Use an updater function for calculations, and `componentDidUpdate` or the `setState` callback for follow-up work.

**Deriving the next state from `this.state` in a sequence.** Two `this.setState({ n: this.state.n + 1 })` calls add one, not two. Use `prev => …`.

**Losing nested fields.** `setState` merges only the top level; spread nested objects yourself.

**Mutating state.** `this.state.items.push(x); this.setState({ items: this.state.items })` passes the same array, so `PureComponent` and memoised children see no change. Create a new array.

**Side effects in the constructor.** Fetching or subscribing there runs twice under strict mode and may run for a component that never mounts. Use `componentDidMount`.

## Interview perspective

"What is the difference between class and function components?" A strong answer goes beyond syntax: a class has one long-lived instance whose `this.props` and `this.state` are read at call time, while a function render captures a snapshot. Mention the consequences — stale-versus-latest values in async callbacks, shallow-merged state, the binding problem — and that error boundaries still require classes.

"Why might `setState` appear not to work?" Because it is asynchronous and batched: reading `this.state` straight after it shows the old value, and repeated object updates computed from `this.state` collapse into one. Follow-up: "How do you fix it?" The updater form.

"Why do we write `super(props)`?" JavaScript requires `super` before `this` in a subclass constructor; passing `props` makes `this.props` usable inside the constructor itself.

```quiz
Q: State is `{ count: 0, label: 'Clicks' }`. A handler calls `this.setState({ count: this.state.count + 1 })` twice. What is the state after the re-render?
- [ ] `{ count: 2, label: 'Clicks' }`
- [x] `{ count: 1, label: 'Clicks' }`
- [ ] `{ count: 1 }`
> Both calls read `this.state.count` while it is still `0`, because `setState` queues updates instead of applying them, so both queue `{ count: 1 }`. `label` survives because class `setState` shallow-merges into the existing state object rather than replacing it.
```

```quiz
Q: Why does `onClick={this.handleClick}` throw when `handleClick` is a normal method that uses `this`?
- [ ] React clones the component before calling handlers
- [x] React calls the function without an object in front of it, so `this` is `undefined` in strict-mode class code
- [ ] Event handlers run before the constructor
> `this` in a normal method is set by the call site. React stores the function and later calls it plainly, so there is no receiver object. Binding in the constructor or using an arrow class field fixes `this` to the instance. The handler runs long after construction, so the third option is false.
```

```quiz
Q: A class reads `this.props.userId` inside a `setTimeout` started by a click. The parent changes `userId` before the timer fires. What does the callback read?
- [x] The new `userId`, because `this.props` is replaced on the same instance
- [ ] The `userId` from the render where the click happened
- [ ] `undefined`, because the old props are discarded
> The instance lives across renders and React reassigns `this.props` before each render, so a late read sees the latest value. The second answer describes a function component, whose `props` is a per-render constant. To get that behaviour in a class, copy the value into a local variable when the click happens.
```

## Practice

1. Take the `Broken` component and fix it three ways: constructor binding, an arrow class field, and an arrow in JSX. Explain which one you would choose in a list of 1,000 rows and why.
2. Write a class `Stopwatch` with state `{ seconds: 0, running: false }`. Store the interval ID on the instance, not in state, and explain why.
3. Given state `{ filters: { color: 'red', size: 'M' } }`, write the `setState` call that changes only `size`.
4. Migrate the `Greeting` component from [[b4-this-props]] to a function component and state what its timer prints in the same scenario.

## Quick revision {#quick-revision}

- A class component extends `React.Component` and returns JSX from `render()`. React creates one instance per mounted component and reuses it.
- `this.props` holds the latest props, reassigned before each render. Late reads (timers, `await`) see newer props than the render that started them; copy values into locals to capture them.
- Props are read-only. `defaultProps` still works for classes in React 19; `propTypes` is ignored in React 19.
- `this.state` is one object. `setState(partial)` shallow-merges top-level keys; nested objects must be spread manually.
- `setState` is queued and batched (everywhere since React 18); `this.state` is unchanged right after the call.
- Use `setState(prev => next)` when the next state depends on the previous. Second argument: a callback after the update commits.
- Never assign `this.state` outside the constructor; never mutate state objects.
- Constructor: `super(props)` first, then `this.state = …` and method binding. No `setState`, no side effects; strict mode runs it twice in development.
- Unbound methods lose `this`; fix with constructor `.bind(this)` or arrow class fields. Class fields usually make the constructor unnecessary.
- Non-rendering values (timer IDs, subscriptions) live on the instance, like `useRef`.

## Key takeaways {#key-takeaways}

- A class component is a long-lived object; its render reads `this.props` and `this.state` from that object at the moment the code runs.
- That makes async reads return the latest values, unlike the per-render snapshot of a function component — the most important behavioural difference during migration.
- `setState` is queued, batched and shallow-merged; use the updater form whenever the new state depends on the old.
- The constructor calls `super(props)`, initialises state and binds methods; class fields often replace it entirely.
- Classes remain fully supported in React 19 and are still required for error boundaries, so reading them is a core maintenance skill.
