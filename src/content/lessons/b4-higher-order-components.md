---
summary: A higher-order component is a function that takes a component and returns a new component with extra behaviour. You will learn how to write one correctly, the conventions that keep it safe (passing props through, display names, refs, statics), why HOCs fell out of favour after hooks, and where you still meet them.
difficulty: intermediate
minutes: 35
objectives:
  - Explain what a higher-order component is and how it relates to higher-order functions
  - Implement a HOC that injects props and passes unrelated props through unchanged
  - Debug the remount bug caused by creating a HOC inside render
  - Handle display names, refs and static members when wrapping a component
  - Compare HOCs with custom hooks and render props and choose between them
---

## Introduction

Suppose five pages in an app must show a spinner while data loads, and three of them must also redirect to the login page when no user is signed in. You could copy the spinner logic and the redirect logic into each page, but then a change to either means editing every copy. What you want is to write each behaviour once and *apply* it to whichever components need it.

Before React had hooks (React 16.8, 2019), the most popular way to do that was the **higher-order component (HOC)**: a function that takes a component and returns a new component that renders the original one with extra behaviour around it. `withAuth(ProfilePage)` returns a component that checks the user and either redirects or renders `ProfilePage`. React Redux's `connect`, React Router's old `withRouter` and many styling libraries' `withStyles` are HOCs.

Today most new code shares logic with [[b4-custom-hooks|custom hooks]] instead, for reasons this lesson explains. But HOCs are still everywhere in existing codebases and libraries, they are still the right tool for a few jobs, and interviewers ask about them because they test whether you understand components as values.

## Before you start

- **Components as values** — a component is a function you can pass around, and `<Comp />` creates an element of that type. See [[b4-react-values]] and [[b4-components-as-props]].
- **Props and spreading** — `{...props}` forwards every prop. See [[b4-props]].
- **Component identity** — React keeps state only while a component of the same type stays at the same position. See [[b4-state-identity]].
- **Refs** — how a ref reaches a DOM node. See [[b4-refs]].

## The intuition

A higher-order *function* takes or returns a function: `Array.prototype.map` takes one, and `const add = (a) => (b) => a + b` returns one. A higher-order component applies the same idea to components, which are functions too. It is like a gift-wrapping service: you hand over a box (your component), and you get back a wrapped box. The contents are untouched; the wrapping adds something around them, such as a label or padding. You can wrap a wrapped box again, which is how HOCs compose, and like real wrapping, several layers make it harder to see what is inside.

## Writing a HOC

A HOC has a fixed shape: an outer function that receives the component to wrap, and an inner component that renders it.

```jsx title="withLoading.jsx"
function withLoading(Wrapped) {
  function WithLoading({ isLoading, ...rest }) {
    if (isLoading) return <p>Loading...</p>;
    return <Wrapped {...rest} />;
  }
  WithLoading.displayName = `withLoading(${Wrapped.displayName || Wrapped.name})`;
  return WithLoading;
}

function UserList({ users }) {
  return <ul>{users.map((u) => <li key={u}>{u}</li>)}</ul>;
}

const UserListWithLoading = withLoading(UserList);

export default function App() {
  return (
    <>
      <UserListWithLoading isLoading={true} users={[]} />
      <UserListWithLoading isLoading={false} users={['Ada', 'Linus']} />
    </>
  );
}
```

Read it from the bottom. `withLoading(UserList)` runs once, when the module loads, and returns the component `WithLoading`, which closes over `Wrapped = UserList`. `App` renders that new component twice. On each render, `WithLoading` pulls out the one prop it owns, `isLoading`, and either renders its own UI or renders `UserList` with **every other prop passed through** via `{...rest}`. The first instance shows "Loading..."; the second shows the list.

Three details in this small function are the conventions every HOC should follow:

1. **Consume only your own props and pass the rest through.** `WithLoading` removes `isLoading` so that `UserList` does not receive a prop it does not understand, and forwards everything else so that the wrapped component works exactly as it would unwrapped.
2. **Do not modify the wrapped component.** A HOC that patches `Wrapped.prototype` or mutates its properties changes every other use of that component too, and two such HOCs can overwrite each other's changes. Wrap; do not mutate.
3. **Set a display name.** React DevTools and error messages show `displayName` (or the function name). Without it, every wrapped component appears as `WithLoading`; with it, you see `withLoading(UserList)`.

### Injecting props

The other main job of a HOC is to **inject** props that the wrapped component needs but should not have to fetch itself. Here a HOC supplies the current user from context:

```jsx title="withUser.jsx"
import { createContext, useContext } from 'react';

const UserContext = createContext(null);

function withUser(Wrapped) {
  function WithUser(props) {
    const user = useContext(UserContext);
    return <Wrapped {...props} user={user} />;
  }
  WithUser.displayName = `withUser(${Wrapped.displayName || Wrapped.name})`;
  return WithUser;
}

function Greeting({ user, punctuation }) {
  return <p>Hello, {user.name}{punctuation}</p>;
}

const GreetingWithUser = withUser(Greeting);

export default function App() {
  return (
    <UserContext value={{ name: 'Grace' }}>
      <GreetingWithUser punctuation="." />
    </UserContext>
  );
}
```

`Greeting` is now a plain component that takes `user` as a prop. It can be tested by passing a fake user, with no context or provider involved. That separation, where a HOC handles "where does the data come from" and the wrapped component handles "how does it look", is the same split as the [[b4-container-presentational|container/presentational pattern]]. Note that the injected `user` is placed *after* `{...props}`, so it wins if a caller also passes `user`; placing it before would let callers override it. Choose deliberately, and document which.

HOCs often take configuration too. The usual form is a function that returns a HOC: `connect(mapState)(Component)` or `withPermission('admin')(Settings)`. The first call fixes the configuration; the second wraps the component.

## Apply HOCs outside render

A HOC call creates a *new component type* every time it runs. React decides whether to keep a component's state by comparing the element type at each position with the previous render; a different function means a different type, and React unmounts the old subtree and mounts a new one (see [[b4-reconciliation]]). So if you call a HOC inside a component's body, every render produces a new type and the wrapped component loses its state and re-runs its effects.

This program shows both versions side by side. It clicks each counter once, re-renders the parent, and prints the page text and the mount logs.

```jsx title="hoc-in-render.jsx"
import { useState, useEffect, act } from 'react';
import { createRoot } from 'react-dom/client';

function Counter({ label }) {
  const [count, setCount] = useState(0);
  useEffect(() => {
    console.log(`${label} mounted`);
    return () => console.log(`${label} unmounted`);
  }, [label]);
  return <button onClick={() => setCount((c) => c + 1)}>{label}: {count}</button>;
}

function withBorder(Wrapped) {
  return function WithBorder(props) {
    return <div style={{ border: '1px solid' }}><Wrapped {...props} /></div>;
  };
}

const StableCounter = withBorder(Counter); // created once, at module level

function App() {
  const [tick, setTick] = useState(0);
  const UnstableCounter = withBorder(Counter); // new component type every render
  return (
    <>
      <StableCounter label="stable" />
      <UnstableCounter label="unstable" />
      <button id="rerender" onClick={() => setTick(tick + 1)}>Re-render</button>
    </>
  );
}

const root = createRoot(document.getElementById('root'));
await act(() => root.render(<App />));
const buttons = document.querySelectorAll('button');
await act(() => { buttons[0].click(); buttons[1].click(); });
console.log('before:', document.body.textContent);
await act(() => document.getElementById('rerender').click());
console.log('after:', document.body.textContent);
```

```output
stable mounted
unstable mounted
before: stable: 1unstable: 1Re-render
unstable unmounted
unstable mounted
after: stable: 1unstable: 0Re-render
```

After the parent re-renders, the stable counter keeps its count of 1, while the unstable one was unmounted, mounted again, and reset to 0. In a real app that looks like a form that clears itself or an input that loses focus on every keystroke. The rule: **call HOCs at module level** (or memoize the result if the configuration is only known at runtime, accepting that a configuration change still remounts).

## Refs, statics and other wrapping details

### Refs

A ref passed to the outer component must reach the inner one. How that works depends on the React version.

In **React 19**, function components receive `ref` as an ordinary prop (see [[b4-ref-as-prop]]). A HOC that spreads `{...props}` onto the wrapped component therefore forwards the ref with no extra work. If `Wrapped` is `function Input(props) { return <input {...props} /> }`, then `<WrappedInput ref={inputRef} />` ends with `inputRef.current` pointing at the `<input>` element.

In **React 18 and earlier**, `ref` was stripped from props, so a HOC silently swallowed it: the ref attached to the wrapper (which, as a function component, could not hold one) and the inner component never saw it. The fix was [[b4-forwardref|`forwardRef`]]:

```jsx title="withLogging-react18.jsx"
import { forwardRef } from 'react';

function withLogging(Wrapped) {
  const WithLogging = forwardRef(function WithLogging(props, ref) {
    console.log('render', Wrapped.name);
    return <Wrapped {...props} ref={ref} />;
  });
  WithLogging.displayName = `withLogging(${Wrapped.displayName || Wrapped.name})`;
  return WithLogging;
}
```

You will see this shape in most existing HOC code. `forwardRef` still works in React 19 but is no longer needed for function components.

### Static members

Components sometimes carry static properties, for example `Page.loadData = ...` read by a router, or `Menu.Item` as a sub-component. The component a HOC returns is a different function, so it does not have those properties: `withUser(Page).loadData` is `undefined`. Libraries copied them with the `hoist-non-react-statics` package; the simpler approach is to copy the specific statics you need by hand, or to export them separately from the module instead of attaching them to the component.

### Prop collisions

Two HOCs that inject a prop with the same name overwrite each other silently, and the order of wrapping decides which wins. With `withUser(withTheme(Page))`, if both inject `data`, `withTheme` sits closer to `Page` and its value wins. Nothing warns you. Prefer specific prop names (`user`, `theme`) over generic ones (`data`, `value`).

## Composing HOCs

HOCs compose by nesting calls. Because the nesting reads inside-out, codebases often use a `compose` helper, which applies functions right to left:

```js title="compose.js"
const compose = (...fns) => (x) => fns.reduceRight((acc, fn) => fn(acc), x);

const withA = (C) => `withA(${C})`;
const withB = (C) => `withB(${C})`;
const withC = (C) => `withC(${C})`;

console.log(compose(withA, withB, withC)('Page'));
console.log(withA(withB(withC('Page'))));
```

```output
withA(withB(withC(Page)))
withA(withB(withC(Page)))
```

Strings stand in for components so the order is visible: `compose(withA, withB, withC)(Page)` is exactly `withA(withB(withC(Page)))`, so `withC` is closest to `Page`. In React DevTools, a component wrapped by four HOCs appears four levels deep in the tree, a problem known as **wrapper hell**.

```mermaid title="Each HOC adds a layer around the component"
flowchart TD
  A["withRouter(...)"] --> B["withTheme(...)"]
  B --> C["withUser(...)"]
  C --> D["ProfilePage"]
```

## How it works internally

There is nothing special about HOCs from React's point of view. React never sees "a HOC"; it sees a component (`WithUser`) whose render output contains another component (`Greeting`). Each HOC layer is a real component with its own fiber, its own hooks, and its own render. That is why HOCs can use hooks and context inside the wrapper, why each layer costs a little memory and render time, and why the remount bug above happens: identity is checked per fiber, by comparing element types with `===`.

## In real systems

You will meet HOCs in four places:

- **Older state libraries.** React Redux's `connect(mapStateToProps, mapDispatchToProps)(Component)` injects store state and dispatchers. React Redux now recommends `useSelector` and `useDispatch`, but `connect` is still supported and common in older apps.
- **Library APIs that wrap a component.** `React.memo(Component)` and `React.lazy(() => import(...))` are functions that take or return components and behave like HOCs in how you apply them, although they are implemented inside React. Relay's `createFragmentContainer`, Next.js's older `withRouter`, and many analytics or feature-flag SDKs export HOCs.
- **Cross-cutting concerns at page level.** Authentication guards (`withAuth(Page)`), error-boundary wrappers (`withErrorBoundary(Widget)`, needed because error boundaries must be class components, see [[b4-error-boundaries]]), and instrumentation (`withProfiler`) remain natural as wrappers, because they decide *whether* or *how* the whole component renders.
- **Class components.** Class components cannot call hooks. A HOC that calls a hook and injects its result is the standard bridge: `withTranslation()(LegacyClass)` or a hand-written `withNavigate` lets a class component use hook-based APIs.

## Trade-offs and alternatives

| | Higher-order component | Custom hook | Render prop |
|---|---|---|---|
| What it shares | Behaviour plus wrapping UI | Stateful logic only | Logic, with caller-controlled UI |
| Where data appears | As props of the wrapped component (implicit) | As a return value you name (explicit) | As arguments of a function you write |
| Extra tree depth | One component per HOC | None | One component |
| Collisions | Prop names can clash silently | None, you name the variables | None |
| Static typing | Awkward (generic over props, omitting injected props) | Straightforward | Straightforward |
| Works with class components | Yes | No | Yes |

The decisive differences are **explicitness** and **layering**. With a hook, `const user = useUser()` shows in the component where `user` comes from. With a HOC, `user` arrives as a prop, and the reader must find the wrapping call, possibly in another file, to know why. Hooks also add no wrapper components. That is why the React documentation calls HOCs (along with render props) patterns that "are not needed as much" once you have custom hooks.

Choose a HOC when the behaviour is about *wrapping*: deciding whether to render at all, wrapping the output in something (an error boundary, a provider, a layout), or adapting a component you cannot edit, including class components. Choose a hook when you are sharing stateful logic and the component should decide what to render with it. See [[b4-render-props]] for the third option.

## Common mistakes

**Creating the HOC inside render.** Every render makes a new type and remounts the subtree. Apply HOCs at module level.

**Not passing props through.** A HOC that renders `<Wrapped user={user} />` without `{...props}` drops every other prop. The bug shows up as "my `onClick` stopped working after I added `withUser`".

**Mutating the wrapped component.** Setting properties on `Wrapped` or overriding its methods affects all its uses. Return a new component instead.

**Losing refs in React 18 code.** If a ref is `null` through a HOC in a React 18 codebase, the HOC needs `forwardRef`.

**Forgetting the display name.** DevTools full of `Anonymous` or identical `Wrapper` names makes debugging slow.

**Using a HOC where a hook is clearer.** If the HOC only computes a value and injects it, a hook gives the same reuse with less indirection.

## Interview perspective

**"What is a higher-order component?"** A function that takes a component and returns a new component. Mention that it is a pattern built from plain functions, not a React API, and give an example such as `connect` or `withAuth`.

**"What rules should a HOC follow?"** Pass through unrelated props, do not mutate the input component, set a display name, apply it outside render, and forward refs (with `forwardRef` before React 19). Explaining *why* the render rule exists, through element type identity, distinguishes strong answers.

**"Why did hooks replace most HOCs?"** Implicit props, name collisions, wrapper hell in DevTools, difficult typing. Then say when a HOC is still the better choice: wrapping behaviour and class components.

**Follow-up: "Write `withAuth`."** Expect to read the user from context, return a redirect or `null` when there is no user, and render `<Wrapped {...props} user={user} />` otherwise.

## Practice

1. Write `withErrorMessage(Wrapped)` that renders `<p role="alert">` when an `error` prop is set and otherwise renders `Wrapped` without the `error` prop.
2. Write `withWindowWidth` and then a `useWindowWidth` hook that do the same job. Use each in a component and compare how readable the two components are.
3. Take the HOC-in-render example, move the HOC call to module level, and confirm the count survives re-renders.
4. Wrap a component with two HOCs that both inject `data`. Predict which value wins, then check.

```quiz
Q: Why does `const Enhanced = withLogging(Form);` inside a component's body cause `Form` to lose its state on every re-render?
- [ ] `withLogging` clears state as part of its logging
- [x] Each call returns a new component type, so React unmounts the old subtree and mounts a new one
- [ ] Hooks are not allowed inside components returned by HOCs
- [ ] React warns and refuses to render `Enhanced` a second time
> React keeps state only when the element type at a position is the same (`===`) as last render. A
> fresh function each render is a different type, so the subtree is replaced. Calling the HOC
> once at module level keeps the type stable.
```

```quiz
Q: In React 19, a HOC renders `<Wrapped {...props} />`. A caller writes `<Enhanced ref={r} />`, and `Wrapped` spreads its props onto an `<input>`. What does `r.current` point to after mount?
- [ ] `null`, because refs are never passed through HOCs
- [ ] The `Enhanced` component instance
- [x] The `<input>` element, because `ref` is an ordinary prop for function components in React 19
- [ ] It depends on whether the HOC set a `displayName`
> React 19 passes `ref` to function components as a prop, so spreading forwards it. In React 18,
> `ref` was removed from props, and the HOC needed `forwardRef` to pass it on.
```

## Quick revision {#quick-revision}

- HOC: `(Component) => NewComponent`. A pattern made of plain functions, not a React API.
- Uses: inject props (`connect`, `withUser`), guard rendering (`withAuth`), wrap output (`withErrorBoundary`), bridge hooks into class components.
- Conventions: pass through unrelated props with `{...rest}`, never mutate the input, set `displayName = withX(Name)`, apply at module level.
- Refs: React 19 forwards `ref` via props automatically; React 18 needs `forwardRef`.
- Statics are not copied: copy them manually or export them separately.
- Composition: `compose(a, b, c)(C) === a(b(c(C)))`; many layers cause wrapper hell and prop collisions.
- Prefer custom hooks for sharing stateful logic; keep HOCs for wrapping behaviour.

## Key takeaways {#key-takeaways}

- A higher-order component is a function that returns a component which renders the original one with extra behaviour around it.
- Each HOC layer is a real component, so applying a HOC inside render creates a new type and remounts everything below it.
- A correct HOC is transparent: unrelated props, refs and the component's identity in DevTools all pass through.
- Hooks replaced HOCs for sharing logic because they make data flow explicit and add no layers; HOCs remain useful for wrapping and for class components.
