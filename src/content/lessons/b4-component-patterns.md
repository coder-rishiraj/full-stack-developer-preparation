---
summary: Reusable components are shaped by a small set of patterns, each answering a different question about who owns state, where data comes from and how callers customise output. You will learn the controlled component pattern, the provider pattern, the container/presentational split, composition over inheritance, and the principles that make a component API pleasant to reuse.
difficulty: intermediate
minutes: 55
objectives:
  - Implement components that work both controlled and uncontrolled, and explain the contract each mode implies
  - Design a provider with a custom hook, a stable value and a clear error for missing providers
  - Separate data-fetching logic from presentation and explain what hooks changed about that split
  - Explain why React favours composition over inheritance and replace an inheritance design with composition
  - Design a component API with consistent naming, sensible defaults, prop forwarding and escape hatches
---

## Introduction

A component that is used once can have any shape. A component used in forty places, by people who did not write it, is a small library, and its design decides how much time other developers will spend fighting it. Can they control its state from outside? Can they style it? Will adding a new feature break existing screens? Can they pass `aria-label` or `data-testid` without asking you to add a prop?

Over the last decade the React community has settled on a handful of patterns that answer these questions. None of them is a React API; they are conventions built from props, state, context and composition. Each one answers one specific question:

| Question | Pattern |
|---|---|
| Who owns this component's state, the component or its parent? | [Controlled component pattern](#b4-controlled-component-pattern) |
| How do many components share data without passing it through every level? | [Provider pattern](#b4-provider-pattern) |
| How do I keep data fetching out of components that only display things? | [Container / presentational](#b4-container-presentational) |
| How do I make a specialised version of a component? | [Composition over inheritance](#b4-composition-over-inheritance) |
| How should props be named, defaulted and forwarded? | [Reusable API design](#b4-reusable-api-design) |

The previous lessons in this module covered patterns for sharing behaviour: [[b4-higher-order-components]], [[b4-render-props]], [[b4-compound-components]] and [[b4-headless-components]]. This lesson covers the patterns that shape almost every component you write, and ends with the design principles that tie them together.

## Before you start

- **Props, state and lifting state up.** See [[b4-props]], [[b4-state]] and [[b4-lifting-state]].
- **Controlled and uncontrolled inputs** in forms. See [[b4-controlled]] and [[b4-uncontrolled]].
- **Context.** See [[b4-context-api]].
- **Composition and `children`.** See [[b4-composition]].
- **Custom hooks.** See [[b4-custom-hooks]].

## The intuition

Think of the components as appliances in a house. A good appliance has a clear contract about who is in charge: a thermostat can run on its own schedule or be controlled by a smart-home hub, but never both at once (controlled vs uncontrolled). Electricity is supplied once at the wall and every appliance plugs in where it stands, rather than each one running its own cable to the power station (provider). The wiring behind the wall is kept separate from the switch plates people touch (container vs presentational). A new kind of lamp is made by putting a different shade on a standard base, not by redesigning the base (composition). And every appliance uses the same plug shape so you never need an adapter (API consistency).

## Controlled Component Pattern {#b4-controlled-component-pattern}

The **controlled component pattern** is a way of designing a component so that its parent can take ownership of its state. A component is **controlled** when the current value comes from a prop and every change is reported to the parent through a callback; the parent decides whether to accept the change. It is **uncontrolled** when the component keeps the value in its own state and the parent only sets the starting value. The pattern generalises what you know from form inputs, where `<input value={x} onChange={...}>` is controlled and `<input defaultValue="x">` is uncontrolled (see [[b4-controlled]]), to any component with state: tabs, accordions, date pickers, modals, steppers.

### Why support both

Uncontrolled is convenient: drop in `<Accordion defaultOpen="faq-1">` and it works with no state in the parent. But sooner or later a caller needs control. They want the open section in the URL, or to close a modal after a request succeeds, or to stop a stepper above the stock limit. If the component only owns its state internally, the caller cannot do any of that. If it is only controlled, every simple use must add `useState` boilerplate. Supporting both, with a clear rule for which applies, gives both groups what they need.

The established naming convention, used by React DOM and by libraries such as Radix and React Aria, is:

| Mode | Props | Who owns the value |
|---|---|---|
| Uncontrolled | `defaultValue` (or `defaultOpen`, `defaultChecked`) | The component |
| Controlled | `value` (or `open`, `checked`) plus `onValueChange` / `onChange` | The parent |

### Implementing it

The logic fits in one hook. The component is controlled exactly when the controlled prop is not `undefined`:

```jsx title="useControllableState.jsx"
import { useState, act } from 'react';
import { createRoot } from 'react-dom/client';

function useControllableState({ value, defaultValue, onChange }) {
  const isControlled = value !== undefined;
  const [internal, setInternal] = useState(defaultValue);
  const current = isControlled ? value : internal;
  const setValue = (next) => {
    if (!isControlled) setInternal(next);
    onChange?.(next);
  };
  return [current, setValue];
}

function Stepper({ value, defaultValue = 0, onChange, max = 3 }) {
  const [count, setCount] = useControllableState({ value, defaultValue, onChange });
  return <button onClick={() => setCount(Math.min(count + 1, max))}>{count}</button>;
}

function App() {
  const [qty, setQty] = useState(1);
  return (
    <>
      <Stepper defaultValue={0} />
      <Stepper value={qty} onChange={(n) => { console.log('parent asked to set', n); setQty(n); }} />
      <Stepper value={2} onChange={(n) => console.log('ignored request for', n)} />
    </>
  );
}

const root = createRoot(document.getElementById('root'));
await act(() => root.render(<App />));
const buttons = document.querySelectorAll('button');
await act(() => buttons.forEach((b) => b.click()));
console.log([...buttons].map((b) => b.textContent).join(' '));
```

```output
parent asked to set 2
ignored request for 3
1 2 2
```

The script clicks each of the three steppers once and prints their labels. The **first** is uncontrolled: it updates its own state from 0 to 1 and tells nobody. The **second** is controlled by `qty`: the click calls `onChange(2)`, the parent logs and stores it, and the stepper shows 2 because its `value` prop changed. The **third** is controlled by a constant: the click calls `onChange(3)`, the parent ignores it, and the stepper keeps showing 2. That third case is the essence of control. The component *proposes* a change; the parent *decides*. It is how you implement limits, validation and confirmation from outside without the component knowing about them.

### Rules that keep the contract clear

**Decide the mode once.** Switching from `value={undefined}` to a defined value mid-life is ambiguous: should the component discard its internal state? React warns about this for inputs ("A component is changing an uncontrolled input to be controlled"), and a good component should do the same in development, for example by remembering the initial mode in a ref and logging a warning when it changes. A common cause is initialising controlled state with `undefined` (`useState()`) instead of an empty value.

**Use `undefined`, not falsiness, to detect control.** `value={0}`, `value=""` and `open={false}` are all controlled values. A check such as `if (value)` would treat them as uncontrolled.

**Report every change through the callback, in both modes.** Callers often want `onChange` for analytics even when they let the component own its state.

**Keep `defaultValue` as the initial value only.** Changing `defaultValue` after mount does nothing, just like on `<input>`. To reset an uncontrolled component, change its `key` (see [[b4-keys-state-reset]]).

**Fully controlled is sometimes the right answer.** If an uncontrolled mode would be meaningless (a `Pagination` whose page must match the data the parent fetched), require `value` and `onChange` and skip the internal state.

## Provider Pattern {#b4-provider-pattern}

The **provider pattern** packages shared state and the functions that change it into a single component, the provider, which makes them available to every component below it through context, together with a custom hook for reading them. Instead of every component importing a store or receiving a `user` prop through five levels of layout, they call `useAuth()` and get what they need. The pattern builds on [[b4-context-api|context]]; what it adds is a disciplined structure around it.

### The structure

A provider module has three parts: a private context object, a provider component that owns the state, and a public hook.

```jsx title="AuthProvider.jsx"
import { createContext, useContext, useMemo, useState, useCallback, act } from 'react';
import { createRoot } from 'react-dom/client';

const AuthContext = createContext(null);

function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const login = useCallback((name) => setUser({ name }), []);
  const logout = useCallback(() => setUser(null), []);
  const value = useMemo(() => ({ user, login, logout }), [user, login, logout]);
  return <AuthContext value={value}>{children}</AuthContext>;
}

function useAuth() {
  const ctx = useContext(AuthContext);
  if (ctx === null) throw new Error('useAuth must be used inside <AuthProvider>');
  return ctx;
}

function Header() {
  const { user, logout } = useAuth();
  return user
    ? <p>Signed in as {user.name} <button onClick={logout}>Sign out</button></p>
    : <p>Not signed in</p>;
}

function LoginForm() {
  const { user, login } = useAuth();
  if (user) return null;
  return <button onClick={() => login('Ada')}>Sign in as Ada</button>;
}

function App() {
  return (
    <AuthProvider>
      <Header />
      <main><LoginForm /></main>
    </AuthProvider>
  );
}

const root = createRoot(document.getElementById('root'));
await act(() => root.render(<App />));
console.log(document.getElementById('root').textContent);
await act(() => document.querySelector('button').click());
console.log(document.getElementById('root').textContent);
await act(() => document.querySelector('button').click());
console.log(document.getElementById('root').textContent);
```

```output
Not signed inSign in as Ada
Signed in as Ada Sign out
Not signed inSign in as Ada
```

`Header` and `LoginForm` never receive props about authentication, yet both stay in sync: clicking "Sign in" in the form updates the header, and "Sign out" in the header brings the form back. Each part of the module has a reason:

- **The context object is not exported.** Callers can only reach it through `useAuth`, so the module controls how it is read and can change its shape without breaking anyone.
- **The provider owns state and actions together.** Consumers get `login` and `logout`, not `setUser`. The provider decides what a login means; consumers cannot put the state into an invalid shape.
- **The value is memoized.** Without `useMemo`, the object would be new on every render of `AuthProvider`, and every consumer would re-render whenever the provider's parent re-renders, even if the user did not change. `useCallback` keeps the actions stable so the memo holds (see [[b4-memo-context-values]]). With the [[b4-react-compiler|React Compiler]] enabled, this memoization is done for you.
- **The hook fails loudly.** The default context value is `null`, so a component rendered outside the provider gets a clear message instead of "cannot read properties of null".

### Composing providers

Real apps stack several providers near the root: authentication, theme, router, data-fetching client, feature flags, internationalisation. A single `AppProviders` component keeps `main.jsx` readable and gives tests one wrapper to render with:

```jsx title="AppProviders.jsx"
export function AppProviders({ children }) {
  return (
    <QueryClientProvider client={queryClient}>
      <AuthProvider>
        <ThemeProvider>{children}</ThemeProvider>
      </AuthProvider>
    </QueryClientProvider>
  );
}
```

(This fragment uses providers defined elsewhere.) Order matters when one provider uses another: `AuthProvider` may use the query client, so it must be inside `QueryClientProvider`.

### When not to use it

A provider is the wrong tool for state that one subtree uses; keep it local and pass props (see [[b4-state-colocation]]). It is also the wrong tool for values that change many times a second and are read by many components, because every consumer re-renders on every change. Split frequently changing parts into their own context, or use a store with selectors such as Zustand or Redux (see [[b4-context-vs-state-management]]). And remember that a provider placed lower in the tree creates a *separate* state: two `<CartProvider>`s mean two carts.

## Container / Presentational Pattern {#b4-container-presentational}

The **container/presentational pattern** splits a feature into two kinds of component. A **presentational** component decides how things look: it receives data and callbacks as props, renders markup, and has no knowledge of where the data came from. A **container** component decides how things work: it fetches data, subscribes to stores, handles side effects, and passes the results to presentational components. Dan Abramov popularised the split in 2015; it was the standard way to organise Redux apps.

### An example

```jsx title="UserListContainer.jsx"
import { useEffect, useState, act } from 'react';
import { createRoot } from 'react-dom/client';
import { renderToStaticMarkup } from 'react-dom/server';

function UserList({ users, isLoading, error, onRetry }) {
  if (isLoading) return <p>Loading users...</p>;
  if (error) return <p role="alert">{error} <button onClick={onRetry}>Retry</button></p>;
  if (users.length === 0) return <p>No users yet.</p>;
  return <ul>{users.map((u) => <li key={u.id}>{u.name}</li>)}</ul>;
}

function UserListContainer({ fetchUsers }) {
  const [state, setState] = useState({ users: [], isLoading: true, error: null });
  const [attempt, setAttempt] = useState(0);
  useEffect(() => {
    let ignore = false;
    setState((s) => ({ ...s, isLoading: true, error: null }));
    fetchUsers().then(
      (users) => { if (!ignore) setState({ users, isLoading: false, error: null }); },
      (e) => { if (!ignore) setState({ users: [], isLoading: false, error: e.message }); },
    );
    return () => { ignore = true; };
  }, [fetchUsers, attempt]);
  return <UserList {...state} onRetry={() => setAttempt((a) => a + 1)} />;
}

// Presentational component: every state can be rendered with plain props.
console.log(renderToStaticMarkup(<UserList users={[]} isLoading />));
console.log(renderToStaticMarkup(<UserList users={[]} error="Network down" />));
console.log(renderToStaticMarkup(<UserList users={[{ id: 1, name: 'Ada' }]} />));

// Container: a fake API that fails once, then succeeds.
let calls = 0;
const fakeFetchUsers = () => ++calls === 1
  ? Promise.reject(new Error('Network down'))
  : Promise.resolve([{ id: 1, name: 'Ada' }, { id: 2, name: 'Linus' }]);

const root = createRoot(document.getElementById('root'));
await act(async () => root.render(<UserListContainer fetchUsers={fakeFetchUsers} />));
console.log(document.getElementById('root').innerHTML);
await act(async () => document.querySelector('button').click());
console.log(document.getElementById('root').innerHTML);
```

```output
<p>Loading users...</p>
<p role="alert">Network down <button>Retry</button></p>
<ul><li>Ada</li></ul>
<p role="alert">Network down <button>Retry</button></p>
<ul><li>Ada</li><li>Linus</li></ul>
```

The first three lines show the main benefit: `UserList` can be rendered in **every state** (loading, error, data, and empty) by passing props, with no network, no mocks and no timing. That makes it easy to test, to show in a component catalogue such as Storybook, and to reuse with a different data source. The last two lines show the container: the first fetch fails, so the presentational component shows the error; clicking Retry increments `attempt`, the effect runs again, and the second fetch succeeds. The `ignore` flag prevents an old request from overwriting newer state if `fetchUsers` changes mid-flight (see [[b4-effect-race-conditions]]).

### What hooks changed

The pattern's original author later wrote that he no longer recommends splitting components this way *by default*. The reason is hooks. In 2015, a component that wanted state or a store subscription had to be a class or be wrapped by `connect`, so separating logic meant creating a second component. With hooks, the logic can move into a custom hook instead, and one component can call it:

```jsx title="UserListWithHook.jsx"
function UserListPage() {
  const { users, isLoading, error, retry } = useUsers(); // all the fetching logic lives here
  return <UserList users={users} isLoading={isLoading} error={error} onRetry={retry} />;
}
```

(This fragment assumes a `useUsers` hook containing the effect from the container above.) The *idea* survives: keep components that render UI free of data-fetching details so they stay easy to test and reuse. What changed is the *mechanism*: a hook is often enough, and a dedicated container component is worth it mainly at feature or route boundaries. In apps that use React Server Components, the split returns in a new form: a server component fetches data and passes it as props to a client component that handles interaction (see [[b4-server-vs-client-components]]).

### Applying it with judgement

Do not split every component in two. A `Button` has no data to fetch. A small settings panel whose fetching and rendering are both short gains little from two files. Apply the split where the payoff is real: components shown in several data contexts, components with many visual states worth testing in isolation, and design-system components, which should always be presentational.

## Composition over Inheritance {#b4-composition-over-inheritance}

**Composition over inheritance** is the principle that new components should be built by combining existing components, through props and `children`, rather than by extending a base component class. In class-based object-oriented code, a `PrimaryButton` might `extend Button` and override methods. In React, a `PrimaryButton` renders a `<Button variant="primary">`. The React team has recommended composition since React's early days and reports that, across thousands of components at Meta, they found no use cases where they would recommend component inheritance hierarchies.

### Why inheritance fits components badly

Inheritance couples a subclass to the *internals* of its parent: which methods exist, when they are called, and what they return. That coupling is invisible and breaks silently. This plain JavaScript program shows the classic failure, often called the **fragile base class problem**:

```js title="fragile-base.js"
// Version 1 of a base class from a shared library
class BaseField {
  render() { return `<label>${this.label()}</label><input>`; }
  label() { return 'Field'; }
}
class EmailField extends BaseField {
  label() { return 'Email'; }
}
console.log(new EmailField().render());

// Version 2: the library renames label() to getLabel(). Nothing fails loudly.
class BaseField2 {
  render() { return `<label>${this.getLabel()}</label><input>`; }
  getLabel() { return 'Field'; }
}
class EmailField2 extends BaseField2 {
  label() { return 'Email'; } // still "overrides" a method that no longer exists
}
console.log(new EmailField2().render());
```

```output
<label>Email</label><input>
<label>Field</label><input>
```

The subclass depended on a method name that was never part of a public contract. After a refactor in the base class, the email field quietly shows "Field". There is no error, no type failure in plain JavaScript, and nothing in `EmailField2` looks wrong. With props, the contract is explicit: `<Field label="Email" />` either matches the component's props or does not, and TypeScript checks it.

Inheritance also offers a single axis of reuse. A `Dialog` that is both "confirmable" and "draggable" needs either multiple inheritance (which JavaScript does not have) or a chain where one feature must extend the other. Composition has no such limit: a component can render any number of other components and accept any number of slots.

### Specialisation through composition

The composition answer to "a more specific version of a component" is a component that renders the general one with some props fixed:

```jsx title="ConfirmDialog.jsx"
import { renderToStaticMarkup } from 'react-dom/server';

function Dialog({ title, footer, children }) {
  return (
    <section className="dialog">
      <h2>{title}</h2>
      <div className="dialog-body">{children}</div>
      {footer && <footer>{footer}</footer>}
    </section>
  );
}

// Specialisation by composition: a more specific component renders a general one.
function ConfirmDialog({ message, onConfirm }) {
  return (
    <Dialog title="Are you sure?" footer={<button onClick={onConfirm}>Confirm</button>}>
      <p>{message}</p>
    </Dialog>
  );
}

console.log(renderToStaticMarkup(<ConfirmDialog message="Delete 3 files?" />));
```

```output
<section class="dialog"><h2>Are you sure?</h2><div class="dialog-body"><p>Delete 3 files?</p></div><footer><button>Confirm</button></footer></section>
```

`ConfirmDialog` knows only `Dialog`'s public props: `title`, `footer` and `children`. `Dialog` can restructure its markup, add animations or change its internal state, and `ConfirmDialog` keeps working as long as those props mean the same thing. The general component exposes **slots** (named regions filled by props, here `title`, `footer` and `children`); the specific one fills them.

### Sharing non-visual behaviour

Inheritance was also used to share behaviour, for example a `BaseForm` class with validation methods. In React that job belongs to [[b4-custom-hooks|custom hooks]] (logic) and the patterns earlier in this module ([[b4-higher-order-components]], [[b4-render-props]]). Class components themselves extend `React.Component`, which is fine: that is the framework's base class, not a hierarchy of your own components. The rule concerns *your* components extending *each other*. See [[b4-composition]] for slots, `children` and passing components as props in depth.

## Reusable Component API Design {#b4-reusable-api-design}

**Reusable component API design** is the craft of choosing a component's props (their names, types, defaults and behaviour) so that other developers can use it correctly without reading its source. A component's props are its public API, as much as a function's parameters are. Good ones are predictable, hard to misuse and flexible at the edges; bad ones force every new use case to become a new prop.

### Follow the platform's conventions

The most predictable API is one that behaves like HTML and like other React components. Name event callbacks `onSomething` (`onChange`, `onOpenChange`, `onSelect`). Use `value`/`defaultValue` and `open`/`defaultOpen` for state, as in the [controlled component pattern](#b4-controlled-component-pattern). Use `disabled`, `required`, `name` and `id` with their HTML meanings. Accept `className` and `children`. A developer who has used a `<button>` and one well-designed library can then guess most of your API.

### Forward the rest

A component that wraps a DOM element should pass unknown props through to it. Otherwise every attribute a caller needs (`aria-label`, `data-testid`, `title`, `form`, `onMouseEnter`) becomes a feature request.

```jsx title="Button.jsx"
import { renderToStaticMarkup } from 'react-dom/server';

const variants = { primary: 'btn-primary', secondary: 'btn-secondary', danger: 'btn-danger' };
const sizes = { sm: 'btn-sm', md: 'btn-md' };

function Button({ as: Component = 'button', variant = 'primary', size = 'md',
  className = '', type, ...rest }) {
  const classes = ['btn', variants[variant], sizes[size], className].filter(Boolean).join(' ');
  // Only real buttons get a default type; an <a> must not receive type="button".
  const typeProps = Component === 'button' ? { type: type ?? 'button' } : {};
  return <Component className={classes} {...typeProps} {...rest} />;
}

console.log(renderToStaticMarkup(<Button>Save</Button>));
console.log(renderToStaticMarkup(
  <Button variant="danger" size="sm" className="ml-2" aria-label="Delete row" disabled>
    Delete
  </Button>
));
console.log(renderToStaticMarkup(<Button as="a" variant="secondary" href="/docs">Docs</Button>));
console.log(renderToStaticMarkup(<Button type="submit">Send</Button>));
```

```output
<button class="btn btn-primary btn-md" type="button">Save</button>
<button class="btn btn-danger btn-sm ml-2" type="button" aria-label="Delete row" disabled="">Delete</button>
<a class="btn btn-secondary btn-md" href="/docs">Docs</a>
<button class="btn btn-primary btn-md" type="submit">Send</button>
```

Each decision in this component is a reusable-API principle:

- **Sensible defaults.** `<Button>Save</Button>` with no props gives a primary, medium button with `type="button"`. The default `type` matters: an HTML button inside a form defaults to `type="submit"`, which surprises people who add a "Cancel" button to a form. The common case needs no configuration; the caller can still pass `type="submit"`.
- **One prop per dimension, with named values.** `variant` and `size` take one of a known set of strings. Compare the boolean alternative: `primary`, `danger` and `small` as separate booleans allow `<Button primary danger>`, which has no sensible meaning. An enum makes invalid combinations impossible to express; with TypeScript, `variant: 'primary' | 'secondary' | 'danger'` also gives autocompletion.
- **Merge, do not replace, `className`.** The caller's class is appended to the component's classes, so `ml-2` adds spacing without losing the button styles. Callers should be able to add, not just override.
- **Forward everything else.** `aria-label`, `disabled` and `href` reach the DOM element through `...rest` with no explicit support. In React 19, `ref` is also an ordinary prop and is forwarded by the same spread (see [[b4-ref-as-prop]]); in React 18 the component would need `forwardRef`.
- **Polymorphism through `as`.** The same visual button can render as an `<a>` for navigation, which is semantically correct for links, instead of a `<button>` with an `onClick` that changes `location`. Libraries offer either `as` (choose the element) or `asChild` (merge props onto the single child element, used by Radix).

Order matters in the final JSX: `className` is computed before `{...rest}`, and `rest` cannot contain `className` because it was destructured out. If a component must guarantee some props (such as ARIA wiring), spread `rest` first and put the guaranteed props after it.

### Prefer composition to configuration

When a component grows props such as `headerTitle`, `headerIcon`, `headerAction` and `showHeaderDivider`, it is describing structure with configuration. Replace them with a slot (`header={<CardHeader ... />}`) or with [[b4-compound-components]]. A useful warning sign is a prop that exists for a single caller, or two boolean props that cannot both be true.

### Keep the surface small and consistent

Every prop is a promise to support it forever, because removing it breaks callers. Add props when several callers need them, not speculatively. Keep names consistent across the library: if `Select` uses `onValueChange`, so should `Tabs` and `RadioGroup`. Make impossible states impossible: instead of `isLoading` and `error` and `data` as independent props that can contradict each other, accept one `status` or render the states through separate components.

### Design for accessibility and escape hatches

Accessible behaviour should be the default, not an option: a `Dialog` that traps focus without being asked, an `IconButton` whose `aria-label` (or `label`) is a required prop, so it cannot be rendered without an accessible name. And every reusable component needs escape hatches for the case you did not foresee: `className` and `style` for appearance, rest props for attributes, `ref` for imperative access, render props or slots for content. A component without escape hatches gets forked; a fork stops receiving fixes.

### Document with types and examples

In TypeScript, the props type is the documentation callers see first. Extend the native element's props so rest-forwarding is typed (`interface ButtonProps extends React.ComponentPropsWithoutRef<'button'> { variant?: ... }`), and mark required props as required. See [[b4-component-architecture]] for how these components fit into a larger codebase.

## How it works internally

None of these patterns uses special React machinery, which is why they combine freely. The controlled pattern is a choice about where `useState` lives. The provider pattern is context plus a hook. Container/presentational is a choice about which component calls hooks. Composition is elements passed as props. API design is about props alone. What React contributes is the rule that makes them all work: a component is a function from props (plus its own state and context) to UI, and data flows down while change requests flow up through callbacks (see [[b4-one-way-data-flow]]). Every pattern here is a way of deciding *which* component owns a piece of data and *how* the others ask it for changes.

```mermaid title="Ownership in the patterns"
flowchart TD
  P["Provider: owns shared state"] --> C["Container or page: owns feature data"]
  C --> V["Presentational: owns nothing, renders props"]
  C --> K["Controllable widget: owns state only if parent does not"]
  K -. "onChange (request)" .-> C
  V -. "onRetry (request)" .-> C
```

## In real systems

Design systems are where these patterns meet. A typical company `Select` is a [[b4-headless-components|headless]] primitive wrapped in a styled, presentational component with `value`/`defaultValue`/`onValueChange`, a `size` and `variant` enum, rest props forwarded to the trigger, and composition slots for icons. Applications wrap the root in an `AppProviders` component for auth, theme, router and the data client; tests render with the same wrapper. Feature folders often contain a page component that calls data hooks and a set of presentational components shown in Storybook in every state. Inheritance between components is essentially absent from modern React codebases.

## Trade-offs and alternatives

| Pattern | Gains | Costs | Skip it when |
|---|---|---|---|
| Controlled / uncontrolled | Callers choose who owns state | Two code paths to test; ambiguity if mode switches | Uncontrolled mode would be meaningless |
| Provider | No prop drilling; one owner for shared state | Every consumer re-renders on change; hidden dependency | State is used by one subtree |
| Container / presentational | Easy tests and catalogues; reusable views | More files; indirection | The component is small or has no data |
| Composition | Explicit contracts; unlimited combinations | Slightly more JSX at call sites | Never; inheritance is not the alternative |
| Small, consistent API | Predictable, stable library | Saying no to some convenience props | One-off components that are not reused |

## Common mistakes

**Detecting controlled mode with a falsy check.** `value={0}` is controlled. Compare with `undefined`.

**Switching between controlled and uncontrolled.** `useState()` with no initial value passes `undefined` first and a string later. Initialise with an empty value.

**Unmemoized provider values.** A new object each render re-renders all consumers. Memoize or use the React Compiler.

**Splitting every component into container and view.** Use hooks for logic and split at boundaries where the payoff is real.

**Extending your own components.** Replace `class Special extends Base` with a component that renders `Base` with props.

**Boolean prop explosions.** `primary`, `secondary`, `large`, `small` as booleans allow contradictions. Use enums.

**Not forwarding rest props.** Callers cannot add `aria-*` or `data-*` attributes and start asking for one prop each.

**Replacing `className`.** `className={props.className}` alone drops the component's own classes; merge them.

## Interview perspective

**"How would you design a component that can be both controlled and uncontrolled?"** Explain `value`/`defaultValue`/`onChange`, detection via `value !== undefined`, always calling `onChange`, and warning on mode switches. Mention that the parent can veto changes in controlled mode.

**"What is the provider pattern and what are its pitfalls?"** Context plus a provider component plus a hook; pitfalls are re-renders of all consumers, unmemoized values and overuse for local state. Strong answers mention splitting contexts or moving to a selector-based store.

**"Is container/presentational still relevant?"** The idea (separate data from display) is; the mechanism moved into custom hooks and, in Server Component apps, into the server/client split.

**"Why does React prefer composition over inheritance?"** Explicit prop contracts instead of coupling to internals, multiple axes of reuse, and the fragile base class problem.

**"Review this component's API."** Look for missing rest forwarding, boolean explosions, inconsistent names, replaced `className`, missing defaults, missing accessible names, and one-off props that should be slots.

## Practice

1. Make an `Accordion` support `value`/`defaultValue`/`onValueChange`, and log a development warning when a caller switches modes.
2. Write a `ThemeProvider` with `useTheme()`, a memoized value and a `toggleTheme` action. Render a consumer outside it and confirm the error message.
3. Take a component that fetches and renders in one place, move the fetching into a `useX` hook, and render the presentational part in loading, error, empty and data states.
4. Rewrite a `class AdminTable extends Table` design so that `AdminTable` composes `Table` with extra columns and a toolbar slot.
5. Design the props for an `Avatar` component (image, fallback initials, size, status dot, link) and list which ones are enums, which are slots and which are forwarded.

```quiz
Q: A `Stepper` uses `value !== undefined` to detect controlled mode. The parent renders `<Stepper value={2} onChange={() => {}} />` and the user clicks "+". What does the stepper show?
- [ ] 3, because the stepper updates its internal state
- [x] 2, because in controlled mode the displayed value comes from the prop and the parent ignored the change
- [ ] 0, because the internal state was never initialised
- [ ] It throws, because `onChange` returned nothing
> In controlled mode the component only proposes changes through `onChange`. The parent did not
> update `value`, so the next render still receives 2. This is how parents enforce limits.
```

```quiz
Q: Why should a provider memoize the object it passes as the context value?
- [ ] Context values must be immutable or React throws
- [x] A new object on every provider render makes every consumer re-render, even when the data did not change
- [ ] Without memoization the context value is lost between renders
- [ ] Memoization is required for `useContext` to work in React 19
> React compares context values with `Object.is`. An object literal created during render is a new
> object each time, so all consumers are treated as changed. `useMemo` keeps the same object until
> its inputs change.
```

```quiz
Q: Which `Button` API is hardest to misuse?
- [ ] Boolean props `primary`, `secondary` and `danger`
- [x] A `variant` prop that accepts `'primary' | 'secondary' | 'danger'`
- [ ] A `style` object that callers fill in for each use
- [ ] A `config` prop holding an object with every option
> One prop per dimension with a closed set of values cannot express contradictions such as
> `primary` plus `danger`, and TypeScript can check and autocomplete it.
```

```quiz
Q: What is the main reason React prefers composition over component inheritance?
- [ ] Class components are slower than function components
- [ ] JavaScript does not support `extends` for components
- [x] Composition depends only on public props, while inheritance couples a subclass to the parent's internals
- [ ] Inheritance prevents components from using state
> A subclass relies on method names and call order inside its parent, which can change without
> any error. A component that renders another through props only depends on the props contract.
```

## Quick revision {#quick-revision}

- Controlled pattern: `value` + `onValueChange` (parent owns) or `defaultValue` (component owns). Detect with `value !== undefined`; always call `onChange`; never switch modes; reset uncontrolled state with `key`.
- Provider pattern: private context, provider owning state and actions, memoized value, `useX()` hook that throws outside the provider. Compose providers in `AppProviders`. Split or use a store for fast-changing data.
- Container/presentational: views render props only; containers or hooks fetch and manage effects. Hooks replaced most container components; Server Components revive the split.
- Composition over inheritance: specialise by rendering the general component with props and slots; share logic with hooks. Inheritance creates fragile, implicit contracts.
- API design: follow HTML and React naming, sensible defaults (`type="button"`), enum props over booleans, merge `className`, forward rest props and `ref`, offer `as`/`asChild`, slots over configuration, accessible by default, escape hatches, small and consistent surface.

## Key takeaways {#key-takeaways}

- Every pattern here answers an ownership question: who owns the state, who fetches the data, and how others request changes.
- Supporting both controlled and uncontrolled use lets simple callers stay simple and demanding callers take control.
- Providers remove prop drilling at the cost of re-rendering consumers, so give them stable values and keep them for genuinely shared state.
- Keep display separate from data, but use hooks rather than extra components unless the boundary pays for itself.
- Build specialised components by composition, and treat props as a public API: conventional names, safe defaults, forwarded attributes and escape hatches.
