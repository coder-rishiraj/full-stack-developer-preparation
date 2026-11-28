---
summary: Hooks are functions such as `useState` and `useEffect` that let a function component keep memory and connect to the outside world. You will learn why React added them, the two rules every hook call must follow, and the reason behind those rules — React identifies each hook by the order in which it is called.
difficulty: intermediate
minutes: 40
objectives:
  - Explain the problems with class components and mixins that hooks were designed to solve
  - State the Rules of Hooks and identify code that breaks them
  - Trace how React matches hook calls to stored state by call order, and predict what goes wrong when the order changes
  - Restructure conditional or looped hook calls into code that follows the rules
  - Extract repeated stateful logic into a custom hook
---

## Introduction

A React function component is an ordinary JavaScript function. React calls it, it returns some JSX, and the function ends. Every local variable inside it is gone the moment it returns, and the next render starts from nothing. That raises an obvious question: how can such a function *remember* that a menu is open, or keep a WebSocket connection alive between renders?

The answer is **hooks**: special functions, whose names start with `use`, that a component calls during rendering to ask React for something React keeps on its behalf. `useState` asks for a piece of memory that survives between renders. `useEffect` asks React to run some code after the screen updates, for example to open that WebSocket. `useContext` asks for a value provided by a component higher in the tree. The component stays a plain function; React holds the memory.

This lesson is about the model behind all hooks rather than any single one. It covers three things that every later hook lesson depends on: why hooks exist at all, the two **Rules of Hooks**, and **call order** — the mechanism that explains why those rules exist. Once you understand that React identifies each hook by *the position of the call*, rules that look arbitrary ("never call a hook inside an `if`") become obvious.

## Before you start

- **Components and rendering** — a component is a function React calls to produce elements, and it may be called many times. See [[b4-component-model]] and [[b4-rendering-lifecycle]].
- **State as a concept** — what it means for a component to remember a value. [[b4-state]] covers `useState` in depth; here you only need to know it returns a value and a setter.
- **Closures** — a function keeps access to the variables of the scope it was created in. See [[b1-closures]].

## The intuition

Imagine a cloakroom that does not use names. When you arrive, the attendant hands back items strictly by position: the first thing you ask for comes from hook 1, the second from hook 2, and so on. As long as you ask for your coat, then your umbrella, then your bag, in the same order every visit, you get the right things back. If one day you skip the coat and ask for the umbrella first, the attendant hands you the coat — it was in slot 1.

React works the same way. A component does not say "give me the state called `name`" — the variable name `name` is invisible to React. It says "give me the next piece of state", and React answers from the next slot in that component's list. The analogy is faithful on the key point (position, not name, is the identity) but stops at one detail: React does notice when the *number* of hooks changes and throws an error, whereas a mismatch in *which* hook is called at a slot is only caught in development by a warning.

## Why Hooks Exist {#b4-why-hooks}

Hooks were introduced in **React 16.8** (February 2019). Before then, a function component could only take props and return JSX. Anything that needed memory or side effects had to be written as a **class component**, with state in `this.state` and side effects in **lifecycle methods** such as `componentDidMount`, `componentDidUpdate` and `componentWillUnmount`. Hooks gave function components those same abilities, and they fixed three problems that classes had.

### Problem 1: related logic was split across lifecycle methods

Lifecycle methods are organised by *when* code runs, not by *what* it is for. Consider a chat component that subscribes to a room and also keeps the page title in sync. In a class, the subscription logic is spread over three methods, and each method mixes in unrelated title logic:

```jsx title="ChatRoomClass.jsx"
class ChatRoom extends React.Component {
  componentDidMount() {
    console.log('subscribe to', this.props.roomId);
    document.title = `Chat: ${this.props.roomId}`;
  }

  componentDidUpdate(prevProps) {
    // Forgetting this method is a classic bug: the room changes but the subscription does not.
    if (prevProps.roomId !== this.props.roomId) {
      console.log('unsubscribe from', prevProps.roomId);
      console.log('subscribe to', this.props.roomId);
      document.title = `Chat: ${this.props.roomId}`;
    }
  }

  componentWillUnmount() {
    console.log('unsubscribe from', this.props.roomId);
  }

  render() {
    return <h1>Room {this.props.roomId}</h1>;
  }
}

function App() {
  const [roomId, setRoomId] = useState('general');
  return (
    <>
      <button onClick={() => setRoomId('random')}>Switch room</button>
      <ChatRoom roomId={roomId} />
    </>
  );
}
```

```output
subscribe to general
```

Clicking "Switch room" then prints `unsubscribe from general` and `subscribe to random`. The same behaviour with hooks groups each concern into one place:

```jsx title="ChatRoomHooks.jsx"
function ChatRoom({ roomId }) {
  useEffect(() => {
    console.log('subscribe to', roomId);
    return () => console.log('unsubscribe from', roomId);
  }, [roomId]);

  useEffect(() => {
    document.title = `Chat: ${roomId}`;
  }, [roomId]);

  return <h1>Room {roomId}</h1>;
}

function App() {
  const [roomId, setRoomId] = useState('general');
  return (
    <>
      <button onClick={() => setRoomId('random')}>Switch room</button>
      <ChatRoom roomId={roomId} />
    </>
  );
}
```

```output
subscribe to general
```

The subscription now lives in one effect that says "while this component shows `roomId`, be subscribed to it". React handles the mount, update and unmount cases from that single description, so the `componentDidUpdate` bug cannot happen. (In development under Strict Mode React also runs an extra subscribe–unsubscribe cycle on mount; see [[b4-strict-mode]].) How `useEffect` decides when to re-run is the subject of [[b4-useeffect]].

### Problem 2: stateful logic was hard to reuse

Suppose three components all need "is the browser online?". With classes, the only ways to share that logic were patterns that wrapped components in other components: **higher-order components** ([[b4-higher-order-components]]) and **render props** ([[b4-render-props]]). Both work, but they add layers to the component tree ("wrapper hell" in DevTools), make it unclear which wrapper supplied which prop, and can collide when two wrappers inject a prop with the same name. Earlier still, React offered **mixins**, which were removed for classes because of exactly those name clashes and hidden dependencies.

Hooks make the shared logic an ordinary function. A **custom hook** is any function whose name starts with `use` and that calls other hooks:

```jsx title="useOnlineStatus.jsx"
function useOnlineStatus() {
  const [isOnline, setIsOnline] = useState(navigator.onLine);

  useEffect(() => {
    const update = () => setIsOnline(navigator.onLine);
    window.addEventListener('online', update);
    window.addEventListener('offline', update);
    return () => {
      window.removeEventListener('online', update);
      window.removeEventListener('offline', update);
    };
  }, []);

  return isOnline;
}

function StatusBar() {
  const isOnline = useOnlineStatus();
  return <p>{isOnline ? 'Online' : 'Disconnected'}</p>;
}

function SaveButton() {
  const isOnline = useOnlineStatus();
  return <button disabled={!isOnline}>{isOnline ? 'Save' : 'Reconnecting...'}</button>;
}

function App() {
  return (
    <>
      <StatusBar />
      <SaveButton />
    </>
  );
}
```

Each component that calls `useOnlineStatus` gets **its own independent state** — a custom hook shares *logic*, not *data*. Calling it in two components is like calling `useState` twice: two separate slots. If you want components to share the same value, you lift state up ([[b4-state-placement]]) or use context ([[b4-usecontext]]). Designing good custom hooks is covered in [[b4-custom-hooks]].

### Problem 3: classes were hard for people and tools

Classes bring `this`, which in JavaScript depends on how a function is called. Forgetting to bind an event handler (`this.handleClick = this.handleClick.bind(this)`) was one of the most common React bugs. Class instances also make some compiler optimisations harder; function components with hooks are plain functions of props and state, which is what lets the React Compiler ([[b4-react-compiler]]) analyse and memoise them automatically.

Classes are still supported in React 19, and you will meet them in older code ([[b4-legacy-classes]]). But since 2019 the React team has recommended function components with hooks for new code, and some newer features — such as `useTransition`, `useActionState` and `useOptimistic` — exist only as hooks.

> [!NOTE] Hooks did not add a new kind of component
> A component with hooks is still a function that returns JSX. Hooks are not magic syntax: `useState` is an ordinary function imported from `react`. What makes it special is that it reads from the component React is *currently rendering*, which is why it can only be called during a render.

## Rules of Hooks {#b4-rules-of-hooks}

The **Rules of Hooks** are two constraints on *where* you may call a hook. They are not style advice: break them and your component reads the wrong state.

**Rule 1: Call hooks only at the top level.** Do not call a hook inside a condition, a loop, a nested function, after an early `return`, or inside `try`/`catch`. Every render of a component must call the same hooks in the same order.

**Rule 2: Call hooks only from React functions.** That means from a function component, or from a custom hook (which is itself only called from a component or another custom hook). Not from an event handler, not from a regular helper function, not from a class component, and not from code outside React such as a module's top level.

Here are the common violations and their fixes.

| Violation | Why it breaks | Fix |
|---|---|---|
| `if (isAdmin) { useState(...) }` | Number of hook calls changes between renders | Call the hook unconditionally; put the condition inside or use the value conditionally |
| `items.map(item => useState(...))` | Number of calls depends on the length of the list | Move each item into its own child component that calls the hook |
| `if (!user) return null;` *before* a hook | Renders with no user call fewer hooks | Move every hook above the early return |
| `onClick={() => useState(...)}` | Runs outside rendering; React has no current component | Call the hook during render; use its setter in the handler |
| `useEffect(...)` inside a regular `formatDate()` helper | A helper can be called from anywhere, including handlers | Rename it `useFormattedDate` and call it only from components, or remove the hook |
| `try { useContext(X) } catch {}` | An error mid-way can skip later hook calls | Call hooks outside `try`; handle errors with error boundaries |

The most frequent real-world case is the early return. This code looks harmless:

```jsx title="EarlyReturnBug.jsx"
function Greeting({ user }) {
  if (!user) {
    return <p>Please sign in</p>;
  }
  // When user is null this hook is not called at all.
  const [expanded, setExpanded] = useState(false);
  return <p onClick={() => setExpanded(!expanded)}>Hello, {user.name}</p>;
}
```

The fix is to call every hook first and branch afterwards:

```jsx title="EarlyReturnFixed.jsx"
function Greeting({ user }) {
  const [expanded, setExpanded] = useState(false);
  if (!user) {
    return <p>Please sign in</p>;
  }
  return (
    <p onClick={() => setExpanded(!expanded)}>
      Hello, {user.name} {expanded ? '(details shown)' : ''}
    </p>
  );
}

function App() {
  const [user, setUser] = useState(null);
  return (
    <>
      <button onClick={() => setUser(user ? null : { name: 'Ada' })}>Toggle sign-in</button>
      <Greeting user={user} />
    </>
  );
}
```

For the loop case, the fix is to give each item its own component. Each `Row` is a separate component instance with its own hook list, so the number of `useState` calls per component is always exactly one:

```jsx title="PerItemState.jsx"
function Row({ label }) {
  const [done, setDone] = useState(false);
  return (
    <li onClick={() => setDone(!done)}>
      {done ? '[x]' : '[ ]'} {label}
    </li>
  );
}

function App() {
  const tasks = ['Write tests', 'Fix bug', 'Deploy'];
  return <ul>{tasks.map((t) => <Row key={t} label={t} />)}</ul>;
}
```

### The `use` exception (React 19)

React 19 added an API called `use`, which reads a promise or a context. Unlike other hooks, **`use` may be called inside conditions and loops**, because React does not store it in a slot. It must still be called during rendering of a component or hook, not in an event handler. See [[b4-use-hook]].

### Enforcing the rules

You do not have to check the rules by eye. The official ESLint plugin, `eslint-plugin-react-hooks`, has a `rules-of-hooks` rule that reports every violation above, using the `use` prefix to know what is a hook. This is why the naming convention matters: if you call a custom hook `getOnlineStatus`, the linter cannot see that it contains hooks, and it cannot protect its callers. The same plugin's `exhaustive-deps` rule checks effect dependencies ([[b4-effect-dependencies]]). Conditional hooks as a pattern to avoid are also discussed in [[b4-conditional-hooks]].

## Hook Call Ordering {#b4-hook-call-order}

**Hook call ordering** is the mechanism by which React connects each hook call in your component to the data it stored for that call on previous renders: the first hook call gets the first stored item, the second gets the second, and so on. Nothing else identifies a hook — not its variable name, not its initial value.

### A toy model you can run

The cleanest way to see this is to build a tiny version. This plain JavaScript program models one component with an array of slots and a cursor that resets at the start of each render:

```js title="toy-hooks.js"
// A toy model of how React stores hook state: one array per component, one slot per call.
let slots = [];
let cursor = 0;

function useState(initial) {
  const i = cursor++;                 // this call's slot is decided by call order
  if (slots.length <= i) slots.push(initial);
  const setState = (next) => { slots[i] = next; };
  return [slots[i], setState];
}

function render(component) {
  cursor = 0;                         // every render starts reading from slot 0 again
  return component();
}

let setFirst;
function Form() {
  const [first, sf] = useState('Ada');
  const [last] = useState('Lovelace');
  setFirst = sf;
  return `${first} ${last}`;
}

console.log(render(Form));
setFirst('Grace');
console.log(render(Form));
console.log(slots);
```

```output
Ada Lovelace
Grace Lovelace
[ 'Grace', 'Lovelace' ]
```

On the first render the slots are empty, so each `useState` call pushes its initial value. `setFirst` closes over index `0`. On the second render the cursor restarts at `0`; the first call reads slot 0 (`'Grace'`) and *ignores* its argument `'Ada'`, which is why the initial value only matters once. The second call reads slot 1.

Now make one call conditional:

```js title="toy-hooks-broken.js"
let slots = [];
let cursor = 0;

function useState(initial) {
  const i = cursor++;
  if (slots.length <= i) slots.push(initial);
  return [slots[i], (next) => { slots[i] = next; }];
}

function render(component, props) {
  cursor = 0;
  return component(props);
}

function Form({ showNickname }) {
  if (showNickname) {
    const [nick] = useState('Countess');
  }
  const [first] = useState('Ada');
  const [last] = useState('Lovelace');
  return `${first} ${last}`;
}

console.log(render(Form, { showNickname: false }));
console.log(render(Form, { showNickname: true }));
console.log(slots);
```

```output
Ada Lovelace
Lovelace Lovelace
[ 'Ada', 'Lovelace', 'Lovelace' ]
```

On the second render the nickname call takes slot 0 and receives `'Ada'`. Every later call is shifted by one: `first` reads slot 1 (`'Lovelace'`), and `last` finds no slot 2, so it creates one. No error, just silently wrong data. That is the failure the first rule prevents.

| Call | Render 1 slot → value | Render 2 slot → value |
|---|---|---|
| `useState('Countess')` | not called | 0 → `'Ada'` (wrong) |
| `useState('Ada')` | 0 → `'Ada'` | 1 → `'Lovelace'` (wrong) |
| `useState('Lovelace')` | 1 → `'Lovelace'` | 2 → new slot `'Lovelace'` |

### What real React does

Real React is more careful than the toy. Each component instance in the tree is represented by a **fiber** ([[b4-fiber]]), and the fiber's `memoizedState` field points to a **linked list of hook objects**, one per hook call, in call order. A `useState` hook object holds the current value and a queue of pending updates; a `useEffect` hook object holds the effect function, its dependency array and its cleanup.

```mermaid title="One fiber, its hook list in call order"
flowchart LR
  F["Fiber for Form"] --> H1["Hook 1: useState, value 'Ada'"]
  H1 --> H2["Hook 2: useState, value 'Lovelace'"]
  H2 --> H3["Hook 3: useEffect, deps and cleanup"]
```

On the first render (mount), each hook call appends a new node. On later renders (updates), React walks the existing list: each call moves one node forward and reads it. React also keeps two internal sets of hook implementations — one for mount, one for update — and swaps them in before calling your component. That is also how it detects Rule 2 violations: outside a render, the current implementation is a "throw an error" version, which produces the message about an *invalid hook call*.

In development, React records the *type* of each hook (`useState`, `useEffect` and so on) in order, and compares the lists between renders. Running the conditional example above in React 19.2 prints a warning table and then an error:

```output
React has detected a change in the order of Hooks called by Profile. This will lead to bugs and errors if not fixed. For more information, read the Rules of Hooks: https://react.dev/link/rules-of-hooks

   Previous render            Next render
   ------------------------------------------------------
1. useState                   useState
2. useState                   useState
3. undefined                  useState
   ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^

Error: Rendered more hooks than during the previous render.
```

If fewer hooks run than last time, the error is `Rendered fewer hooks than expected`. When the count stays the same but the types differ, production builds have no check at all — another reason to rely on the lint rule rather than runtime errors.

### Why order and not names

React could have asked for a key, `useState('name', 'Ada')`. The React team chose order because keys bring their own problems: two custom hooks that both use the key `'name'` internally would collide, which is the same flaw that sank mixins. With order, each call has a unique position automatically, custom hooks compose without coordination, and the cost of a lookup is a pointer step. The price is the two rules — a constraint that a linter can check mechanically.

### Order is per component instance

The hook list belongs to a single fiber. Two `<Row />` elements have two lists; a parent and a child have separate lists. That is why the "move it into a child component" fix works, and why state is tied to a component's *position in the tree*: if React decides a position now holds a different component, or the `key` changes, the old fiber and its hook list are thrown away ([[b4-state-identity]], [[b4-keys-state-reset]]).

## Worked example: turning conditional logic into rule-following code

A product page shows reviews only for signed-in users and tracks which review is expanded. A first attempt breaks both rules:

```jsx title="ReviewsBroken.jsx"
function Reviews({ user, reviews }) {
  if (!user) return <p>Sign in to see reviews</p>;
  const [openId, setOpenId] = useState(null);           // after an early return
  return reviews.map((r) => {
    const [liked, setLiked] = useState(false);          // inside a loop
    return <p key={r.id}>{r.text}</p>;
  });
}
```

The fixed version moves `openId` above the branch and gives each review its own component, so `liked` is one hook per `Review`:

```jsx title="ReviewsFixed.jsx"
function Review({ review, open, onToggle }) {
  const [liked, setLiked] = useState(false);
  return (
    <li>
      <button onClick={onToggle}>{review.title}</button>
      <button onClick={() => setLiked(!liked)}>{liked ? 'Liked' : 'Like'}</button>
      {open && <p>{review.text}</p>}
    </li>
  );
}

function Reviews({ user, reviews }) {
  const [openId, setOpenId] = useState(null);
  if (!user) return <p>Sign in to see reviews</p>;
  return (
    <ul>
      {reviews.map((r) => (
        <Review
          key={r.id}
          review={r}
          open={openId === r.id}
          onToggle={() => setOpenId(openId === r.id ? null : r.id)}
        />
      ))}
    </ul>
  );
}

function App() {
  const reviews = [
    { id: 1, title: 'Great', text: 'Works as described.' },
    { id: 2, title: 'Too loud', text: 'The fan is noisy.' },
  ];
  return <Reviews user={{ name: 'Ada' }} reviews={reviews} />;
}
```

Notice where each piece of state went. `openId` is about *which* review is open, a fact about the list, so it stays in `Reviews`. `liked` is about one review, so it lives in `Review`. Following the rules usually pushes you towards this cleaner placement, not away from it.

## In real systems

- **Libraries are built from hooks.** React Router exposes `useNavigate` and `useParams`, TanStack Query exposes `useQuery`, Redux exposes `useSelector`. Each is a custom hook over `useState`, `useEffect`, `useContext` or `useSyncExternalStore`, and each obeys the same rules — which is why you cannot call `useQuery` conditionally either.
- **Teams turn on the lint rules as errors.** `react-hooks/rules-of-hooks` is almost always set to `error` in CI; violations are bugs, not style.
- **Codebases organise logic into custom hooks** such as `useAuth`, `useDebouncedValue` or `useFeatureFlag`, keeping components focused on rendering.
- **Migrations from classes** are usually done component by component; classes and hook components interoperate freely in the same tree.

## Trade-offs and alternatives

Hooks group logic by purpose and make reuse a function call, but they bring their own costs. Closures capture the values of the render they were created in, which leads to **stale closures** when an effect or timer outlives its render ([[b4-stale-closures]]). Dependency arrays must be kept correct by hand or by lint. And the call-order rule forbids some natural code shapes, so occasionally you must restructure into child components.

Class components remain the only way to write an **error boundary** in React 19 (there is no hook for `componentDidCatch`), so most apps still contain at least one class or use a library like `react-error-boundary` that wraps one ([[b4-error-boundaries]]).

## Common mistakes

- **Calling a hook after an early `return`.** The number of hooks changes when the condition flips. Move hooks above every return.
- **Calling a hook inside `map`.** Extract a child component per item.
- **Naming a hook-using helper without `use`.** The linter cannot see it as a hook, so its callers are unchecked. Rename it.
- **Calling a hook in an event handler.** Hooks run during rendering; handlers run later. Call the hook at the top level and use its result in the handler.
- **Expecting a custom hook to share state between components.** Each call creates separate state; share data by lifting state or using context.
- **Disabling the lint rule to silence an error.** The error describes a real bug; fix the structure instead.

## Interview perspective

**"Why can't you call hooks conditionally?"** A strong answer explains the mechanism, not the rule: React stores hook data as an ordered list on the component's fiber and matches calls to entries by position. If a call is skipped, every later call reads the entry meant for its predecessor. Mention that development builds detect a changed hook count or type order, and that the ESLint rule catches it statically.

**"What problems did hooks solve?"** Logic scattered over lifecycle methods, reuse that required HOCs or render props (wrapper nesting, prop collisions), and `this` binding confusion. Bonus: plain functions are easier for compilers to optimise.

**Follow-up: "Is there any hook you can call conditionally?"** Yes, `use` in React 19, because it does not occupy a slot.

**Follow-up: "Do two components using the same custom hook share state?"** No; each call has its own slots.

## Practice

1. Rewrite a class component with `componentDidMount`, `componentDidUpdate` and `componentWillUnmount` that sets an interval based on a `delay` prop, as a function component with one `useEffect`.
2. Extend the toy model above with a `useRef(initial)` that returns the same object `{ current }` on every render. Verify that it survives between `render` calls.
3. Find the rule violation: `function useUser(id) { if (!id) return null; return useContext(UserContext).get(id); }`. Fix it.

```quiz
Q: A component calls `useState` twice on its first render. On the second render a condition causes an extra `useState` call before both of them. What happens in React 19 development mode?
- [ ] React matches the calls by variable name, so everything works
- [ ] The extra call is ignored because it was not present on the first render
- [x] React warns that the hook order changed and throws "Rendered more hooks than during the previous render"
- [ ] React silently resets all state to the initial values
> React has no access to variable names; it matches calls by position. The extra call shifts every later call by one slot, and because there are now three calls where there were two, React logs the order warning and throws. It does not reset or ignore anything — that would hide the bug.
```

```quiz
Q: Two components both call `useOnlineStatus()`, a custom hook containing `useState`. Which is true?
- [ ] They share one state value because they call the same function
- [x] Each component gets its own independent state
- [ ] Only the first component to render gets state
- [ ] It breaks the Rules of Hooks
> A custom hook is a function that calls hooks; each call runs inside a different component and therefore uses that component's own hook list. Custom hooks share logic, not data.
```

```quiz
Q: Which call is allowed by the Rules of Hooks?
- [ ] `onClick={() => { const [x] = useState(0); }}`
- [ ] `if (ready) useEffect(() => {}, []);`
- [x] `const theme = use(ThemeContext);` inside an `if` block in a component (React 19)
- [ ] `items.map(() => useRef(null))`
> `use` is the one React API that may be called conditionally, because React does not store it in a hook slot. The others call hooks outside rendering, conditionally, or a variable number of times.
```

## Quick revision {#quick-revision}

- Hooks (React 16.8+) let function components hold state (`useState`), run side effects (`useEffect`), read context (`useContext`) and more.
- Why hooks: logic grouped by purpose instead of lifecycle, reuse via **custom hooks** instead of HOCs/render props/mixins, no `this`, easier to compile.
- Custom hook = function named `use…` that calls hooks; shares logic, not state.
- **Rule 1**: top level only — no conditions, loops, nested functions, code after early returns, or `try`/`catch`.
- **Rule 2**: only from components or custom hooks — not handlers, helpers, classes or module scope.
- Hooks are identified by **call order**: the fiber's `memoizedState` is a linked list, one node per call.
- Skipped call → later calls read the wrong slot; dev builds warn and throw "Rendered more/fewer hooks".
- Fix conditionals by calling the hook unconditionally; fix loops by extracting a child component.
- `use` (React 19) is the exception and may be called conditionally.
- Enforce with `eslint-plugin-react-hooks` (`rules-of-hooks`, `exhaustive-deps`).

## Key takeaways {#key-takeaways}

- A component is a function that forgets everything between calls; hooks ask React to remember on its behalf.
- React knows a hook only by the position of its call, so every render must make the same calls in the same order.
- The two Rules of Hooks follow directly from that: top level only, and only during a React render.
- Custom hooks are the reuse mechanism of modern React; they share behaviour, not state.
- When a rule gets in your way, the fix is almost always to move state into a child component or hoist the hook above the branch.
