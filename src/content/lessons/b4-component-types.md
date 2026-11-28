---
summary: React components come in two forms - plain functions, which are the modern standard, and ES classes, which you will still meet in older code and in error boundaries. You will learn how each kind receives props, holds state and handles lifecycle, how they map to each other, and how to choose and convert between them.
difficulty: beginner
minutes: 40
objectives:
  - Write function components that take props, hold state with hooks and return JSX
  - Read and explain a class component, including `this.props`, `this.state`, `setState` and lifecycle methods
  - Map class lifecycle methods to their hook equivalents and explain where the mapping is not exact
  - Compare function and class components on state, `this`, logic reuse and closures, and choose correctly
  - Convert a simple class component to a function component
---

## Introduction

Search any large React codebase that is more than a few years old and you will find two kinds of component side by side:

```jsx
function Greeting({ name }) {
  return <h1>Hello, {name}</h1>;
}

class Greeting extends React.Component {
  render() {
    return <h1>Hello, {this.props.name}</h1>;
  }
}
```

Both produce the same output. The function form is how React code is written today. The class form was the only way to have state before **hooks** arrived in React 16.8 (February 2019), so a great deal of existing code, libraries and interview questions still use it. You need to write the first fluently and read the second confidently.

This lesson covers function components first, then class components as legacy knowledge, then a direct comparison, including why the React team moved away from classes.

## Before you start

- **The component model**: components take props and return a description of UI. See [[b4-component-model]].
- **JavaScript classes** and constructors. See [[b1-classes]] and [[b1-class-constructor]].
- **How `this` works**, especially how it gets lost when a method is passed as a callback. See [[b1-this]] and [[b1-this-lost]].
- **Closures**, which function components rely on. See [[b1-closures]].

## The intuition

A function component is like a recipe card: give it ingredients (props) and it tells you what the dish looks like. Each time the ingredients change, React reads the card again from the top. Anything it must remember between readings, such as how many times a button was clicked, it keeps in labelled jars on a shelf that React looks after; hooks like `useState` are how the recipe asks for its jars.

A class component is more like a small machine that React builds once and keeps running. The machine holds its own state in a field, and React presses its buttons — `render`, `componentDidMount`, `componentDidUpdate` — at set moments. The machine persists; the recipe is re-read. That difference explains most of what follows.

## Function components {#b4-function-components}

A **function component** is a JavaScript function that receives one argument, the **props** object, and returns what to display: JSX, a string, a number, `null`, or an array of these ([[b4-react-node]]). React calls the function every time it needs that component's output.

### The shape

```jsx title="UserCard.jsx"
function Avatar({ src, size = 48 }) {
  return <img src={src} width={size} height={size} alt="" />;
}

function UserCard({ user, compact }) {
  if (!user) return null; // render nothing
  return (
    <div className="user-card">
      <Avatar src={user.avatarUrl} size={compact ? 24 : 48} />
      {!compact && <h3>{user.name}</h3>}
    </div>
  );
}

export default function App() {
  const user = { name: 'Ada Lovelace', avatarUrl: 'https://placehold.co/48' };
  return (
    <>
      <UserCard user={user} />
      <UserCard user={user} compact />
      <UserCard user={null} />
    </>
  );
}
```

Points to notice:

- **Props arrive as one object.** Destructuring it in the parameter list (`{ user, compact }`) is the usual style. A missing prop is `undefined`, so `size = 48` is a default value ([[b4-prop-default-values]]). A bare attribute such as `compact` passes `true`.
- **The name must start with a capital letter.** JSX compiles `<UserCard />` to a reference to the `UserCard` variable, but `<userCard />` to the string `"userCard"`, an HTML tag ([[b4-jsx-vs-html]]).
- **Returning `null`** renders nothing, which is how a component hides itself.
- **Any function form works**: a function declaration, `const UserCard = (props) => …`, or a default export. Declarations give clearer names in error stacks and DevTools.

### State and effects come from hooks

A plain function forgets everything when it returns. **Hooks** are functions whose names start with `use` that let a component ask React to remember values between calls and to run code after rendering.

```jsx title="Timer.jsx"
function Timer() {
  const [seconds, setSeconds] = useState(0);
  const [running, setRunning] = useState(true);

  useEffect(() => {
    if (!running) return;
    const id = setInterval(() => setSeconds((s) => s + 1), 1000);
    return () => clearInterval(id); // cleanup when running changes or on unmount
  }, [running]);

  return (
    <p>
      {seconds}s{' '}
      <button onClick={() => setRunning(!running)}>{running ? 'Pause' : 'Resume'}</button>
    </p>
  );
}

export default function App() {
  return <Timer />;
}
```

`useState(0)` returns the current value and a setter. On the first render it returns 0; on later renders it returns whatever was last set. The values live in React's record of this component instance (its fiber, [[b4-fiber-tree]]), not in the function, which is why calling the function again does not reset them. `useEffect` runs after React has updated the screen; its cleanup runs before the effect runs again and when the component is removed. Hooks must be called in the same order on every render — never inside a condition or loop — because React matches them to their stored values by call order ([[b4-rules-of-hooks]]).

### Each render is a snapshot

Because the function runs again for every render, each run has its own `props` and state constants. Event handlers created during a render "see" the values from that render:

```jsx title="Snapshot.jsx"
function Snapshot() {
  const [count, setCount] = useState(0);
  function handleClick() {
    setCount(count + 1);
    setCount(count + 1); // count is still the value from this render
    console.log('count in this render:', count);
  }
  return <button onClick={handleClick}>Count: {count}</button>;
}

export default function App() {
  return <Snapshot />;
}
```

One click logs `count in this render: 0` and the button shows 1, not 2: both calls asked for `0 + 1`. This is the **snapshot** behaviour of state ([[b4-state-snapshots]]); to build on the latest value use the updater form `setCount((c) => c + 1)` ([[b4-functional-state-updates]]). Snapshots make function components predictable, but they also cause **stale closures** when a long-lived callback, such as an interval, keeps reading values from an old render ([[b1-stale-closures]]).

### Purity

React expects a function component to behave like a pure function of its props, state and context during render: same inputs, same JSX, and no changes to anything outside it. Fetching data, writing to `localStorage` or changing a global variable belongs in event handlers or effects, not in the function body ([[b4-pure-rendering]]).

## Class components — legacy understanding {#b4-class-components-foundations}

A **class component** is an ES class that extends `React.Component` (or `React.PureComponent`) and defines a `render()` method returning what to display. React creates one instance of the class when the component first appears and keeps that instance until the component is removed. Props are on `this.props`, state on `this.state`, and React calls named **lifecycle methods** at fixed moments.

New code should use function components. You still need to read classes because they fill older codebases and libraries, they appear in interviews, and one feature — error boundaries — still requires a class.

### A complete class component

```jsx title="ClassTimer.jsx"
import { Component } from 'react';

class ClassTimer extends Component {
  static defaultProps = { step: 1 };

  // Class field: initial state. The older style set this.state in a constructor.
  state = { seconds: 0, running: true };

  componentDidMount() {
    this.start(); // the component's DOM now exists
  }

  componentDidUpdate(prevProps, prevState) {
    if (prevState.running !== this.state.running) {
      this.state.running ? this.start() : this.stop();
    }
  }

  componentWillUnmount() {
    this.stop(); // remove anything that outlives the component
  }

  start() {
    this.id = setInterval(() => {
      this.setState((s) => ({ seconds: s.seconds + this.props.step }));
    }, 1000);
  }

  stop() {
    clearInterval(this.id);
  }

  // Arrow function field: `this` is fixed to the instance.
  toggle = () => {
    this.setState((s) => ({ running: !s.running }));
  };

  render() {
    return (
      <p>
        {this.state.seconds}s{' '}
        <button onClick={this.toggle}>{this.state.running ? 'Pause' : 'Resume'}</button>
      </p>
    );
  }
}

export default function App() {
  return <ClassTimer />;
}
```

This is the same timer as the function version, written as a class. Walking through it:

- **`state`** is a single object on the instance. `this.setState(partial)` *merges* the partial object into it (shallowly) and schedules a re-render. Writing `this.state.seconds = 5` directly does not re-render. The updater form `setState((s) => …)` reads the latest state, for the same reason `setCount((c) => …)` does.
- **`defaultProps`** supplies values for missing props. React 19 still supports it on classes but removed it for function components; use parameter defaults there.
- **Instance fields** such as `this.id` hold values that persist but do not cause re-renders — the job `useRef` does in functions ([[b4-useref]]).
- **Lifecycle methods** run at fixed points: `componentDidMount` after the first render is on screen, `componentDidUpdate(prevProps, prevState)` after every later update, `componentWillUnmount` just before removal. Notice the timer logic is split across three methods plus two helpers.
- **`render()`** must be pure, exactly like a function component body.

### The `this` problem

Class methods are not bound to the instance. Passing `onClick={this.handleClick}` hands React the bare function; when React calls it, `this` is `undefined` (class bodies are strict mode), and `this.setState` throws `TypeError: Cannot read properties of undefined`. There are three fixes, all common in old code:

```jsx
class A extends Component {
  constructor(props) {
    super(props); // must come first, or this.props is undefined in the constructor
    this.handleClick = this.handleClick.bind(this); // 1. bind once in the constructor
  }
  handleClick() { /* … */ }
}

class B extends Component {
  handleClick = () => { /* … */ }; // 2. arrow function class field (most common)
}

// 3. inline arrow: onClick={() => this.handleClick()} — works, creates a new function each render
```

Function components avoid the problem entirely: there is no `this`.

### Other lifecycle methods you will meet

| Method | Runs | Typical use |
|---|---|---|
| `constructor(props)` | Once, before the first render | Initial state, binding methods |
| `render()` | Every render | Return the UI |
| `componentDidMount()` | After first render is committed | Fetch data, subscribe, measure DOM |
| `shouldComponentUpdate(nextProps, nextState)` | Before a re-render | Return `false` to skip it (performance) |
| `getSnapshotBeforeUpdate(prevProps, prevState)` | Just before DOM changes are applied | Read scroll position before an update |
| `componentDidUpdate(prevProps, prevState, snapshot)` | After every update | React to prop or state changes |
| `componentWillUnmount()` | Before removal | Clear timers, unsubscribe |
| `static getDerivedStateFromProps(props, state)` | Before every render | Rarely needed: derive state from props |
| `static getDerivedStateFromError(error)` and `componentDidCatch(error, info)` | When a child throws during render | Error boundaries |

`PureComponent` is a `Component` whose `shouldComponentUpdate` does a shallow comparison of props and state, the class counterpart of `React.memo` ([[b4-react-memo]]). The old `componentWillMount`, `componentWillReceiveProps` and `componentWillUpdate` were renamed with an `UNSAFE_` prefix in React 16.3 because they are unsafe with concurrent rendering; avoid them. React 19 also removed string refs (`ref="input"`) and the legacy `contextTypes` context API.

### The one thing still needing a class

An **error boundary** catches errors thrown while rendering its children and shows a fallback instead of crashing the whole tree. It needs `getDerivedStateFromError` or `componentDidCatch`, and React 19 has no hook equivalent. In practice most teams write one boundary class, or use the `react-error-boundary` package, and use function components everywhere else ([[b4-error-boundaries]]).

## Function vs class components {#b4-function-vs-class}

**Function vs class components** compares the two ways to write a component. Both render the same way and can do the same things except for one: only classes can be error boundaries. For everything else, function components with hooks are the recommended choice, and the comparison below explains why.

### Side by side

| Concern | Function component | Class component |
|---|---|---|
| Definition | `function Name(props) { return … }` | `class Name extends Component { render() { … } }` |
| Props | Function parameter | `this.props` |
| State | `useState` / `useReducer`, one value per call | One `this.state` object, `setState` merges |
| Side effects | `useEffect`, grouped by concern | Lifecycle methods, grouped by time |
| Non-render values | `useRef` | Instance fields |
| `this` | None | Must be bound for callbacks |
| Reusing stateful logic | Custom hooks | Higher-order components, render props |
| Values in handlers | Snapshot of that render | Always the latest `this.props`/`this.state` |
| Error boundary | Not possible | Yes |
| New React features | Hooks only: `useTransition`, `use`, `useActionState`, Server Components | Not available |

### Why React moved to functions

The React team gave three reasons when hooks were introduced, and each shows up in the timer example above.

**Logic was split by time, not by purpose.** In `ClassTimer`, the interval is started in `componentDidMount`, restarted in `componentDidUpdate`, and stopped in `componentWillUnmount`. Add a data subscription and those same three methods each gain unrelated code too. In the function version, one `useEffect` holds everything about the interval, including its cleanup; a subscription would be a second, separate `useEffect`.

**Stateful logic was hard to share.** To reuse "track the window width" across class components you had to wrap them in a **higher-order component** ([[b4-higher-order-components]]) or a render-prop component ([[b4-render-props]]), which added layers to the tree and made prop origins unclear. With hooks it is a function, `useWindowWidth()`, that any component calls ([[b4-custom-hooks]]).

**Classes confuse people and tools.** `this` binding, remembering `super(props)`, and the difference between `state` merging and replacing are common mistakes. Classes are also harder for compilers to optimise; the React Compiler ([[b4-automatic-memoization]]) works on function components and hooks.

### Where they really behave differently: captured values

The comparison is not only about syntax. Suppose a profile page has a "Follow" button that waits three seconds before confirming, and the user switches to a different profile during the wait.

```jsx
// Class: reads this.props when the timer fires
class FollowClass extends Component {
  handleClick = () => {
    setTimeout(() => alert('Followed ' + this.props.user), 3000);
  };
  render() { return <button onClick={this.handleClick}>Follow</button>; }
}

// Function: the handler closes over the user of the render that created it
function FollowFunction({ user }) {
  const handleClick = () => {
    setTimeout(() => alert('Followed ' + user), 3000);
  };
  return <button onClick={handleClick}>Follow</button>;
}
```

If the user clicks Follow on "Ada" and switches the profile to "Grace" within three seconds, the class version alerts "Followed Grace" — `this` is the same mutable instance, and React has updated `this.props`. The function version alerts "Followed Ada", because `user` is a constant captured by the closure from the render where the click happened. Usually the function behaviour is what you want. When you really need the latest value inside a long-lived callback, a ref gives you a mutable box, the same thing the class had by default.

### Converting a class to a function

A mechanical recipe for simple classes:

1. Turn `class X extends Component` into `function X(props)` (or destructure the props) and the `render` body into the function body.
2. Replace each field of `this.state` with its own `useState`. Remember that setters *replace* rather than merge.
3. Move `componentDidMount`/`componentDidUpdate`/`componentWillUnmount` logic into `useEffect`s grouped by purpose, with dependency arrays listing the props and state they read and cleanup returned from the effect.
4. Replace instance fields with `useRef`, and methods with plain inner functions; delete all `bind` calls.
5. Replace `shouldComponentUpdate`/`PureComponent` with `React.memo` if it was really needed.

The mapping is close but not exact. `useEffect` runs after the browser paints, while `componentDidMount` runs before; when you must measure or change layout before paint, use `useLayoutEffect`. And an effect re-synchronises whenever its dependencies change instead of separating "mount" and "update", which is a different way of thinking: describe what must stay in sync, not when to run.

### When to use which

- **New components:** always functions.
- **Error boundaries:** a class (or a library that wraps one).
- **Existing classes:** leave working classes alone unless you are changing them substantially. There is no runtime benefit to converting code nobody touches, and conversions can introduce effect-dependency bugs. Mixing both kinds in one tree is fully supported.

## Common mistakes

- **Lowercase component names** — `function card()` used as `<card />` renders an unknown HTML element and React warns about incorrect casing.
- **Passing an unbound class method** as a handler. `this` is `undefined` when it runs. Use an arrow field.
- **Mutating `this.state`** instead of calling `setState`. Nothing re-renders, and the next `setState` may overwrite the change.
- **Expecting `useState` setters to merge** like `setState`. `setForm({ name })` drops every other field; spread the old object ([[b4-update-state-objects]]).
- **Calling hooks conditionally** in a function component. React pairs hooks by call order; a skipped call shifts every later one.
- **Defining a component inside another component.** Each render creates a new function, React sees a new type and discards the inner component's state. Define components at module level.

## Interview perspective

**"Function or class components — what is the difference?"** Cover state (hooks vs `this.state`), lifecycle (effects grouped by concern vs methods grouped by time), logic reuse (custom hooks vs HOCs), `this`, and the one remaining class-only feature, error boundaries. Strong candidates add the captured-values difference with an example.

**"Map lifecycle methods to hooks."** `componentDidMount` ≈ `useEffect(fn, [])`; `componentDidUpdate` ≈ `useEffect` with dependencies; `componentWillUnmount` ≈ the cleanup function; `shouldComponentUpdate` ≈ `React.memo`. Then say the mapping is approximate: effects run after paint and are about synchronisation rather than moments.

**"Why can't error boundaries be function components?"** Because React only provides the error-catching lifecycle (`getDerivedStateFromError`, `componentDidCatch`) to classes; there is no hook equivalent as of React 19.

```quiz
Q: A class component passes `onClick={this.handleClick}`, where `handleClick` is a normal method that calls `this.setState`. What happens on click?
- [ ] It works, because React binds class methods automatically
- [x] It throws, because `this` is `undefined` when React calls the detached method
- [ ] It works only if the component extends `PureComponent`
- [ ] Nothing happens until the next render
> Passing `this.handleClick` passes the function without its object. Class bodies run in strict mode, so `this` is `undefined` when React calls it. Binding in the constructor or using an arrow function field fixes it. React stopped auto-binding when it moved from `createClass` to ES classes.
```

```quiz
Q: The user clicks Follow on Ada's profile, then switches to Grace's profile before a 3-second timeout fires. Which alert does the function component version show?
- [x] "Followed Ada", because the handler closed over the `user` prop from the render where it was created
- [ ] "Followed Grace", because props always hold the latest value
- [ ] Nothing, because the component re-rendered
- [ ] It depends on whether Strict Mode is on
> Each render of a function component has its own constant props. The timeout callback captured `user` from the Ada render. A class reads `this.props` when the timer fires, by which time React has replaced it with Grace's props.
```

## Practice

1. Convert `ClassTimer` above into a function component without looking at `Timer`. Then compare: where did the interval logic end up?
2. Write a class component with an unbound method, observe the error, then fix it two different ways.
3. Write a custom hook `useToggle(initial)` returning `[on, toggle]`, and use it in two components. Describe how you would have shared the same logic between two class components.
4. Write a minimal error boundary class that shows "Something went wrong" when a child throws during render.

## Quick revision {#quick-revision}

- Function component: `function Name(props) { return JSX }`; capitalised; may return `null`; must be pure.
- Hooks add state (`useState`), effects (`useEffect`), refs (`useRef`); call them at the top level in the same order every render.
- Each render is a snapshot: handlers see that render's props and state; use updater functions for the latest value.
- Class component: `extends Component`, `render()`, `this.props`, `this.state`, `setState` merges shallowly and schedules a render.
- Lifecycles: `componentDidMount`, `componentDidUpdate(prevProps, prevState)`, `componentWillUnmount`, `shouldComponentUpdate`; `UNSAFE_*` methods are legacy.
- Class callbacks need binding (arrow field or `bind` in the constructor).
- Only classes can be error boundaries (`getDerivedStateFromError`, `componentDidCatch`).
- Functions win on grouping logic by concern, sharing logic via custom hooks, no `this`, and access to new features. Classes read the latest `this.props`; functions capture values per render.
- React 19: `defaultProps` removed for functions (kept for classes); string refs and legacy context removed.

## Key takeaways {#key-takeaways}

- Write new components as functions; read classes fluently because legacy code and error boundaries still use them.
- A function component is re-run on every render and keeps memory through hooks; a class component is one long-lived instance with fields and lifecycle methods.
- Hooks group code by what it does, while lifecycle methods scatter one concern across several methods.
- Function components capture values per render, which avoids a class of race bugs but means long-lived callbacks need updater functions or refs.
- Converting class to function is mostly mechanical, but effects are about synchronisation, not lifecycle moments.
