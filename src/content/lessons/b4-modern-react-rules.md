---
summary: Modern React relies on a small set of rules — components and hooks are pure, React calls them, and hooks follow the Rules of Hooks — and React 19 removed the legacy APIs that worked against those rules. You will learn each rule, why concurrent rendering and the compiler depend on it, how to detect violations, and how to migrate every removed legacy API to its modern replacement.
difficulty: intermediate
minutes: 50
objectives:
  - State the Rules of React and explain why concurrent rendering, StrictMode and the compiler depend on them
  - Identify impure rendering, mutation and misuse of hooks in real code and rewrite it correctly
  - Use StrictMode and the React Hooks ESLint rules to detect rule violations early
  - Map each legacy API removed or deprecated in React 19 to its modern replacement and migrate it
  - Plan a safe migration of a legacy codebase to React 19
---

## Introduction

A React component looks like an ordinary JavaScript function, and you can write almost anything inside it. But React is not an ordinary caller. It may call your component many times for one update, call it and throw the result away, pause halfway through a tree and resume later, render on a server where there is no DOM, or — with [[b4-react-compiler]] — skip calling parts of it entirely because a cached result is still valid. All of that is only correct if your component behaves in predictable ways.

The **Rules of React** are the contract that makes this possible. They are not style preferences: code that breaks them may appear to work today and then fail under concurrent rendering, under StrictMode, after enabling the compiler, or on the server. React's own documentation groups them into three parts:

1. **Components and hooks must be pure.**
2. **React calls components and hooks** — you do not.
3. **The Rules of Hooks.**

Over the years React accumulated APIs designed before these rules were understood: string refs, legacy context, `findDOMNode`, unsafe lifecycle methods, `ReactDOM.render`. They allowed patterns that work against concurrent rendering, and React 19 removed most of them. The second half of this lesson, [[b4-legacy-modern-replacements|Legacy APIs vs Modern Replacements]], maps each one to what you should use today.

## Before you start

- **Pure rendering** — [[b4-pure-rendering]] introduces the idea that rendering should only calculate output.
- **The hooks model** — [[b4-hooks-model]] and [[b4-rules-of-hooks]], for how React stores hook state.
- **Effects** — [[b4-useeffect]], because side effects that do not belong in render belong in events or effects.
- **StrictMode** — [[b4-strict-mode]], the development tool that surfaces rule violations.
- **Class components** — [[b4-class-lifecycle]], to understand the legacy APIs being replaced.

## The intuition

Think of a component as a recipe and React as a busy kitchen. A recipe says "given these ingredients, produce this dish". The kitchen may prepare a dish twice to taste-test it, start a dish and abandon it when a more urgent order comes in, or reuse a dish it already made for an identical order. All of that is safe only if following the recipe *does nothing except produce the dish*. A recipe that also says "and phone the supplier to order more flour" would order flour every time the kitchen tries it, abandons it, or tests it. The Rules of React amount to: recipes only describe dishes; phoning suppliers happens elsewhere — in event handlers and effects.

## Rule 1: components and hooks must be pure

A function is **pure** when it has two properties: it is **idempotent** — the same inputs always give the same output — and it has **no side effects** during its execution. For a component, the inputs are props, state and context; the output is JSX.

### Idempotent rendering

Here is a component that breaks the rule, and the same component written purely, rendered twice on the server:

```js title="purity.mjs"
import { createElement as h } from 'react';
import { renderToString } from 'react-dom/server';

let guestCount = 0;
function ImpureGuest() {
  guestCount += 1; // mutates a variable outside the component during render
  return h('p', null, `Guest #${guestCount}`);
}
function PureGuest({ number }) {
  return h('p', null, `Guest #${number}`);
}

// Rendering the same tree twice should give the same HTML.
const impure = () => renderToString(h('div', null, h(ImpureGuest), h(ImpureGuest)));
console.log(impure());
console.log(impure());

const pure = () => renderToString(
  h('div', null, h(PureGuest, { number: 1 }), h(PureGuest, { number: 2 })));
console.log(pure() === pure());
```

```output
<div><p>Guest #1</p><p>Guest #2</p></div>
<div><p>Guest #3</p><p>Guest #4</p></div>
true
```

The same tree produced different HTML the second time. In a browser the effect is worse than it looks here: the server renders `Guest #1`, the client hydrates and renders `Guest #3`, and React reports a hydration mismatch. Under StrictMode, React deliberately renders each component twice in development so that this kind of bug shows up as visibly wrong numbers. The pure version takes its number as a prop, so every render agrees.

Non-idempotent values are not only counters. `new Date()`, `Math.random()` and `crypto.randomUUID()` called during render all give different results on each call. If you need them, compute them once in state (`useState(() => Math.random())`), in an effect, in an event handler, or — for ids that must match between server and client — with [[b4-useid]].

### Side effects belong outside render

A **side effect** is anything a function does besides computing its return value: changing the DOM, sending a request, writing to a variable outside the function, starting a timer, logging analytics. Side effects are fine — apps exist to have them — but they belong in **event handlers** (in response to a user action) or **effects** (synchronising with something outside React after render). Neither runs during rendering. A common anti-pattern is fetching or subscribing at the top of the component body; React may call that body several times per screen update, or start a render it never commits. See [[b4-render-side-effects]] and [[b4-events-vs-effects]].

**Local mutation is allowed.** Creating a new array inside render and pushing to it is fine, because nobody else can observe it:

```jsx
function List({ items }) {
  const rows = [];                 // created during this render
  for (const item of items) rows.push(<li key={item.id}>{item.name}</li>);
  return <ul>{rows}</ul>;
}
```

The rule is about mutating values that existed *before* the render started.

### Props and state are immutable

Props and state are snapshots for one render. Mutating them causes bugs that are hard to trace:

```jsx
// Wrong: sort() mutates the parent's array in place.
function SortedList({ items }) {
  items.sort((a, b) => a.name.localeCompare(b.name));
  // ...
}

// Right: produce a new array.
function SortedList({ items }) {
  const sorted = items.toSorted((a, b) => a.name.localeCompare(b.name));
  // ...
}
```

The mutating version changes data the parent owns, without the parent re-rendering, so another component reading the same array sees it sorted unexpectedly. Mutating state, as in `state.items.push(x); setState(state)`, is worse: React compares the old and new state by identity, sees the same object, and may skip the re-render altogether. See [[b4-state-immutability]].

The same applies to hook arguments and return values: do not mutate an object you passed to a hook or one it returned to you. And once a value has been passed to JSX, do not mutate it afterwards in the same render, because React may already have used it.

### Why purity matters so much now

Purity was always recommended. Modern React *depends* on it:

- **Concurrent rendering** ([[b4-concurrent-rendering]]) may start rendering, pause for urgent input, and restart or discard the work. Side effects in render would run for work that is never shown.
- **StrictMode** double-invokes renders in development to expose impurity.
- **React Compiler** caches results based on inputs; impure code would return stale cached output.
- **Server Components and SSR** run components where there is no DOM and no browser API.
- **`<Activity>`** (React 19.2) and Suspense may render hidden content ahead of time.

## Rule 2: React calls components and hooks

You use a component by rendering it in JSX, not by calling it:

```jsx
// Wrong: Profile runs as a plain function inside Page's render.
function Page() {
  return <main>{Profile({ userId: 1 })}</main>;
}

// Right: React decides when to call Profile.
function Page() {
  return <main><Profile userId={1} /></main>;
}
```

When you call `Profile(...)` directly, React never sees a `Profile` component. Its hooks are attached to `Page` instead, so `Profile`'s state lives and dies with `Page`'s, and adding a condition around the call breaks hook order. React also cannot render `Profile` lazily, memoize it, or show it in DevTools.

The same principle applies to hooks: **never pass hooks around as ordinary values**. Do not pass a hook as a prop, store it in a variable that changes, or wrap it in a higher-order function that changes it dynamically (`const useData = debug ? useDebugData : useRealData` chosen at runtime). React and the compiler assume that the hooks a component calls are fixed in the source code. If you need configurable behaviour, write a custom hook that takes a parameter.

## Rule 3: the Rules of Hooks

React stores the state of each hook in a list attached to the component instance, and finds "the second `useState`" by its position in that list. That is why:

- **Call hooks only at the top level** of a component or custom hook — never inside conditions, loops, nested functions, after an early return, or inside `try`/`catch`.
- **Call hooks only from React functions** — components and custom hooks, not regular functions, event handlers or class components.

If a hook is skipped on one render, every later hook reads the wrong slot. The full explanation, with traces, is in [[b4-rules-of-hooks]] and [[b4-hook-call-order]]. The one React 19 exception is `use`, which reads a context or promise without storing per-call state and may therefore be called conditionally (see [[b4-use-hook]]). It must still be called during render.

## Detecting violations

You do not need to find these bugs by reading code.

**StrictMode.** Wrap the app in `<StrictMode>` (most templates do). In development it renders components twice, runs effects setup-cleanup-setup on mount, and in React 19 also calls callback refs twice on mount and reuses memoized results from the first render during the second. Visible double effects or inconsistent output point at impurity. Production behaviour is unchanged. See [[b4-strict-mode-double-run]].

**ESLint.** `eslint-plugin-react-hooks` checks the Rules of Hooks and effect dependencies, and from version 6 its `recommended` preset includes compiler-derived rules that flag mutation of props and state, reading refs during render, calling `setState` during render, and more.

**React Compiler.** When it skips a component, that is often a sign of a rule violation; its reports point you at them.

## Legacy APIs vs Modern Replacements {#b4-legacy-modern-replacements}

**Legacy APIs** are React features that predate the modern rules and that React has deprecated or removed. Many of them let code reach outside React's control — finding DOM nodes by searching, mutating instances, running side effects during render phases — which is exactly what concurrent rendering cannot tolerate. React 18.3 warns about every API removed in React 19, so a codebase with no 18.3 warnings is ready for the removals.

### Summary table

| Legacy API | Status | Modern replacement |
|---|---|---|
| `ReactDOM.render(el, container)` | Removed in 19 | `createRoot(container).render(el)` |
| `ReactDOM.hydrate` | Removed in 19 | `hydrateRoot(container, el)` |
| `unmountComponentAtNode(container)` | Removed in 19 | `root.unmount()` |
| `ReactDOM.findDOMNode(this)` | Removed in 19 | A ref on the DOM element |
| String refs `ref="input"` / `this.refs` | Removed in 19 | `useRef`, `createRef` or callback refs |
| Legacy context (`contextTypes`, `childContextTypes`, `getChildContext`) | Removed in 19 | `createContext` + `useContext`/`use`/`static contextType` |
| `propTypes` on components | Silently ignored in 19 | TypeScript, or runtime validation such as Zod at boundaries |
| `defaultProps` on function components | Removed in 19 (classes still supported) | Default values in parameter destructuring |
| `React.createFactory`, module pattern factories | Removed in 19 | JSX / `createElement`; ordinary function components |
| `act` from `react-dom/test-utils` | Removed in 19 | `act` from `react` |
| `react-test-renderer/shallow` | Removed in 19 | React Testing Library |
| `forwardRef` | Still works; future deprecation planned | `ref` as a regular prop |
| `<Context.Provider>` | Still works; future deprecation planned | `<Context value>` |
| `componentWillMount`, `componentWillReceiveProps`, `componentWillUpdate` | Still work only with `UNSAFE_` prefix; warn | `componentDidMount`, `getDerivedStateFromProps`, `componentDidUpdate`, `getSnapshotBeforeUpdate` — or hooks |
| Class components in general | Supported, not recommended for new code | Function components with hooks |

### Root APIs

React 18 introduced `createRoot` to enable concurrent features; `ReactDOM.render` kept apps on the old synchronous mode. React 19 removed the old API.

```jsx title="main.jsx"
// Before (React 17 and earlier)
import ReactDOM from 'react-dom';
ReactDOM.render(<App />, document.getElementById('root'));
ReactDOM.unmountComponentAtNode(document.getElementById('root'));

// After
import { createRoot } from 'react-dom/client';
const root = createRoot(document.getElementById('root'));
root.render(<App />);
root.unmount();
```

For server-rendered HTML, `hydrateRoot(container, <App />)` replaces `hydrate`. A root is created once; later updates call `root.render` again.

### findDOMNode and string refs → refs

`findDOMNode(this)` searched a class component's rendered output for its first DOM node. It broke abstraction (a parent reached into a child's DOM), returned only the first child, and could not work with concurrent rendering because the tree might not be committed. String refs (`ref="input"`, then `this.refs.input`) relied on the component that "owned" the JSX at render time, which is fragile and prevented optimisations. Both are replaced by explicit refs:

```jsx title="SearchBox.jsx"
function SearchBox() {
  const inputRef = useRef(null);
  return (
    <>
      <input ref={inputRef} />
      <button onClick={() => inputRef.current.focus()}>Focus</button>
    </>
  );
}
```

To give a parent access to a child's DOM node, pass a ref down. In React 19 a function component receives it as an ordinary prop, so `forwardRef` is no longer needed:

```jsx title="TextInput.jsx"
// Before: forwardRef wrapper
const TextInput = forwardRef(function TextInput(props, ref) {
  return <input ref={ref} {...props} />;
});

// After (React 19): ref is a prop
function TextInput({ ref, ...props }) {
  return <input ref={ref} {...props} />;
}
```

React 19 callback refs may also return a cleanup function, which replaces the old pattern of the callback being called with `null` on unmount. See [[b4-ref-as-prop]] and [[b4-callback-refs]].

### Legacy context → createContext

Legacy context declared `childContextTypes` and `getChildContext()` on a provider class and `contextTypes` on consumers. Updates could be blocked by any `shouldComponentUpdate` in between, so consumers silently showed stale values. `createContext` fixed that by propagating changes regardless of intermediate components.

```jsx title="Theme.jsx"
const ThemeContext = createContext('light');

function App() {
  return (
    <ThemeContext value="dark">      {/* React 19 shorthand for .Provider */}
      <Toolbar />
    </ThemeContext>
  );
}

function Toolbar() {
  const theme = use(ThemeContext);   // or useContext(ThemeContext)
  return <div className={theme}>Toolbar</div>;
}
```

Class components read modern context with `static contextType = ThemeContext` and `this.context`. See [[b4-legacy-context]] and [[b4-context-api]].

### propTypes and defaultProps → TypeScript and default parameters

`propTypes` validated props at runtime in development. React 19 no longer checks them (they are silently ignored), and `defaultProps` is removed for function components:

```tsx title="Button.tsx"
// Before
function Button({ size, label }) { /* ... */ }
Button.propTypes = { size: PropTypes.oneOf(['sm', 'lg']), label: PropTypes.string.isRequired };
Button.defaultProps = { size: 'sm' };

// After
type ButtonProps = { size?: 'sm' | 'lg'; label: string };
function Button({ size = 'sm', label }: ButtonProps) {
  return <button className={size}>{label}</button>;
}
```

TypeScript checks props at compile time for every call site, which is stronger than development-only runtime warnings. Where data really arrives at runtime from outside (an API response, a URL), validate it at that boundary with a schema library rather than in every component. Default parameters are standard JavaScript and are understood by tools; `defaultProps` needed special handling everywhere. Class components still support `defaultProps`.

### Unsafe lifecycles → modern lifecycles or hooks

`componentWillMount`, `componentWillReceiveProps` and `componentWillUpdate` run during the **render phase**. Under concurrent rendering, the render phase can run several times before a commit, so side effects there (subscriptions, requests) could run repeatedly or leak. React 16.3 renamed them with an `UNSAFE_` prefix, and the unprefixed names warn. Replacements:

| Old | What it was used for | Replacement |
|---|---|---|
| `componentWillMount` | Fetching, subscribing | `componentDidMount`, or `useEffect` |
| `componentWillReceiveProps` | Resetting state when props change | Derive during render, use a `key` to reset, or `getDerivedStateFromProps` |
| `componentWillUpdate` | Reading DOM before an update | `getSnapshotBeforeUpdate` |

In function components, the "reset state when a prop changes" case is best handled by giving the component a `key` that changes with the prop, or by computing the value during render. See [[b4-deprecated-lifecycles]] and [[b4-derived-state]].

### Testing APIs

`act` moved from `react-dom/test-utils` to `react`: `import { act } from 'react'`. Shallow rendering (`react-test-renderer/shallow`) is removed; the React team recommends React Testing Library, which renders real components and queries the output the way a user would. `react-test-renderer` itself is deprecated. Also note React 19 no longer re-throws render errors to the caller: uncaught errors go to `window.reportError` and caught ones to `console.error`, which can change what tests observe.

### Class components

Class components are **not** removed and are fully supported in React 19, including Error Boundaries, which still require a class (or a library wrapping one). But all new features — hooks, Actions, `use` — are for function components, and the compiler optimises only function components and hooks. New code should use functions; existing classes can be migrated when they are being changed anyway. See [[b4-function-vs-class]].

### Migration strategy

1. Upgrade to **React 18.3** and fix every deprecation warning in development.
2. Enable **StrictMode** and the **ESLint** hooks plugin; fix violations.
3. Run the official codemods: `npx codemod@latest react/19/migration-recipe` covers `ReactDOM.render`, string refs, `act` imports and more; `npx types-react-codemod@latest preset-19 ./src` updates TypeScript types.
4. Upgrade to React 19 and run the test suite, paying attention to tests that relied on render errors re-throwing.
5. Migrate `forwardRef` and `.Provider` at leisure; they still work.

## In real systems

Large codebases rarely violate the rules on purpose. Violations creep in as a `Math.random()` key, an analytics call in the component body, an `items.sort()` on props, or a helper that calls a component as a function. Teams that adopt the compiler typically discover these through the lint rules first. Migrating legacy APIs is usually incremental: libraries that used `findDOMNode` (older animation and tooltip libraries) had to release new versions, so the upgrade often starts with updating dependencies. Codebases with many class components keep them and migrate opportunistically.

## Trade-offs and alternatives

The rules constrain how you write components, which occasionally feels restrictive: you cannot log every render from the component body without seeing duplicates in StrictMode, and you must route all side effects through events and effects. In exchange, React can render concurrently, the compiler can memoize automatically, and server rendering is safe. Removing legacy APIs costs migration time for old code but removes entire bug classes (stale legacy context, `findDOMNode` reaching into unmounted trees, side effects in unsafe lifecycles).

## Common mistakes

**Generating keys or ids with `Math.random()` during render.** Each render produces new keys, so React remounts every item. Use stable ids from data, or `useId` for accessibility ids.

**Mutating props with `sort`, `reverse` or `splice`.** Use `toSorted`, `toReversed`, `toSpliced` (ES2023) or copy first.

**Calling a component as a function.** Render it with JSX so it gets its own identity and hook state.

**Treating StrictMode double renders as a React bug.** They are deliberate, development-only, and point at impure code.

**Leaving `propTypes` as the only validation after upgrading.** React 19 ignores them, so the "validation" silently disappears. Use TypeScript and boundary validation.

**Assuming class components are removed.** Only legacy APIs are; classes still work.

## Interview perspective

**"What are the Rules of React?"** Components and hooks must be pure (idempotent, no side effects in render, props/state/hook values immutable); React calls components and hooks (render with JSX, do not pass hooks as values); and the Rules of Hooks (top level, React functions only). Explain *why*: concurrent rendering, StrictMode, the compiler and SSR assume them.

**"Why was `findDOMNode` removed?"** It broke component abstraction, returned only the first node, and was incompatible with concurrent rendering. Refs make DOM access explicit.

**"Why were `componentWillMount` and friends marked unsafe?"** They run in the render phase, which may run multiple times or be abandoned under concurrent rendering, so side effects there are unreliable.

**"How would you upgrade a React 16 app with string refs and legacy context to React 19?"** Step through 18.3, fix warnings, convert string refs to `createRef`/`useRef`, convert legacy context to `createContext`, replace `ReactDOM.render` with `createRoot`, run codemods, then upgrade.

## Practice

1. Find three impure patterns in this snippet and fix them: a component that calls `items.reverse()`, renders `key={Math.random()}`, and posts an analytics event in its body.
2. Convert a class component that uses `ref="input"` and `this.refs.input.focus()` to a function component with `useRef`.
3. Replace `Button.defaultProps` and `Button.propTypes` with TypeScript types and default parameters.
4. Explain why `Profile({ id })` inside JSX breaks if wrapped in `{show && Profile({ id })}`.

```quiz
Q: Why does React render components twice in development under StrictMode?
- [ ] To warm up the cache for production
- [x] To expose impure rendering, since a pure component gives the same result both times
- [ ] Because React 19 always renders twice
- [ ] To test that effects clean up correctly in production
> A pure component's second render is identical to its first, so double rendering is harmless for correct code and visibly wrong for code that mutates outside variables or depends on random values. It happens only in development.
```

```quiz
Q: Which line breaks the Rules of React?
- [ ] `const rows = []; rows.push(<li key="a">A</li>);` inside render
- [ ] `const sorted = props.items.toSorted(compare);`
- [x] `props.items.sort(compare);`
- [ ] `const [id] = useState(() => crypto.randomUUID());`
> `sort` mutates the array the parent owns. Pushing to a local array is allowed because nobody else can observe it, `toSorted` returns a new array, and the lazy `useState` initialiser runs once, so the id is stable.
```

```quiz
Q: What replaces `ReactDOM.findDOMNode(this)` in React 19?
- [ ] `document.querySelector` inside render
- [ ] `ReactDOM.getNode(this)`
- [x] A ref attached to the DOM element you need
- [ ] `this.refs` with a string ref
> `findDOMNode` and string refs were both removed. Attach a ref (`useRef`, `createRef` or a callback ref) to the specific element; pass refs to children as props in React 19.
```

## Quick revision {#quick-revision}

- **Rules of React**: (1) components and hooks are pure; (2) React calls components and hooks; (3) Rules of Hooks.
- Pure = idempotent + no side effects during render. Avoid `Math.random()`, `new Date()`, outside mutation in render.
- Side effects → event handlers or effects. Local mutation of values created in this render is fine.
- Props, state, hook args/returns, values passed to JSX are immutable; use `toSorted`, spread, etc.
- Render components with JSX, never call them; never pass hooks as values or choose them dynamically.
- Hooks at top level, only in components/custom hooks; `use` is the conditional exception.
- Detection: StrictMode (double render, double effects, double ref callbacks in 19), `eslint-plugin-react-hooks` v6 `recommended`, compiler bail-outs.
- Removed in 19: `render`/`hydrate`/`unmountComponentAtNode` → `createRoot`/`hydrateRoot`/`root.unmount`; `findDOMNode`, string refs → refs; legacy context → `createContext`; `propTypes` ignored; function `defaultProps` → default params; `createFactory`; test-utils `act` → `react`; shallow renderer.
- Future deprecation: `forwardRef` → `ref` prop; `.Provider` → `<Context value>`.
- `UNSAFE_` lifecycles → `componentDidMount`, `getDerivedStateFromProps`, `getSnapshotBeforeUpdate`, or hooks.
- Classes still supported; Error Boundaries still need a class.
- Migrate: 18.3 → fix warnings → StrictMode + lint → codemods → 19.

## Key takeaways {#key-takeaways}

- The Rules of React are what let React render concurrently, double-check in StrictMode, render on servers and memoize automatically.
- Rendering should only compute JSX from props, state and context; everything else belongs in events or effects.
- Let React call your components and hooks, and keep hook calls in a fixed order.
- StrictMode and the React Hooks ESLint plugin find rule violations for you.
- React 19 removed legacy APIs that allowed reaching outside React's control; each has a clear modern replacement.
- Upgrade through 18.3 and the codemods to make the migration mechanical.
