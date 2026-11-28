---
summary: "`useContext` lets a component read a value provided by an ancestor anywhere above it, without every component in between passing it down as a prop. You will learn how React finds the nearest provider, what happens without one, when consumers re-render, and how to build a safe, typed context with a custom hook."
difficulty: intermediate
minutes: 45
objectives:
  - Explain the prop-drilling problem and how context solves it
  - Create a context, provide a value with React 19 syntax, and read it with `useContext`
  - Predict which provider a component reads from, including nested providers and the default value
  - Explain when context consumers re-render and stabilise a provider's value to avoid needless renders
  - Wrap a context in a custom hook that fails loudly when used outside its provider
---

## Introduction

Data in React flows down through props: a parent passes values to its children, which pass them to theirs ([[b4-one-way-data-flow]]). That is simple and explicit, but it gets tiresome when a value is needed deep in the tree. Suppose the signed-in user is known at the top of the app and is needed by an avatar inside a menu inside a header inside a layout. Every component on the way must accept a `user` prop and forward it, even though none of them uses it. This is **prop drilling** ([[b4-prop-drilling]]): intermediate components become couriers, and adding a new deep consumer means editing every component above it.

**Context** is React's way for a component to make a value available to its whole subtree, and **`useContext`** is the hook that reads it. Any component below the provider can read the value directly, however deep it is:

```jsx title="ThemeContext.jsx"
const ThemeContext = createContext('light');

function Button({ children }) {
  const theme = useContext(ThemeContext);
  const style = theme === 'dark'
    ? { background: '#222', color: '#eee' }
    : { background: '#eee', color: '#222' };
  return <button style={style}>{children} ({theme})</button>;
}

function Toolbar() {
  return <Button>Save</Button>;   // no theme prop passed through here
}

function App() {
  const [theme, setTheme] = useState('light');
  return (
    <ThemeContext value={theme}>
      <Toolbar />
      <label>
        <input type="checkbox" checked={theme === 'dark'}
          onChange={(e) => setTheme(e.target.checked ? 'dark' : 'light')} />
        Dark mode
      </label>
    </ThemeContext>
  );
}
```

`Toolbar` knows nothing about themes. `Button` asks for the theme and gets whatever the nearest `ThemeContext` provider above it supplies. When the checkbox changes the state in `App`, every component that reads `ThemeContext` re-renders with the new value.

Typical uses: the current theme, the signed-in user, the active locale, a router's location, a form's state shared by its fields, or a compound component's shared state such as which tab is selected. This lesson covers the hook and the essentials of providing values. The broader design questions — how to split contexts, when to use a state library instead, and performance at scale — continue in [[b4-context-api]] and [[b4-context-performance]].

## Before you start

- **Props and one-way data flow** — context is an alternative channel for passing data down. See [[b4-props]].
- **State and re-rendering** — a provider's value usually comes from state. See [[b4-usestate]].
- **Component tree** — context lookups follow the tree of components, not the files they are in. See [[b4-component-model]].

## The intuition

Think of context as a **broadcast inside a building**. A provider is a speaker installed on one floor; it plays its value to that floor and every floor below it. A consumer is anyone with a radio tuned to that station (a specific context object): they hear the *nearest* speaker above them. People on floors above the speaker, or tuned to a different station, hear nothing from it. If nobody installed a speaker at all, the radio plays the station's default jingle — the context's default value.

The analogy is accurate about two important points: you hear the *nearest* provider above you, and you only hear stations you tune into. It does not convey cost: every time the speaker's message changes, every listener below re-renders, which is discussed below.

## The three pieces

### 1. Create the context

```js
const ThemeContext = createContext(defaultValue);
```

`createContext` is called **once, outside any component**, usually in its own module that both the provider and the consumers import. It returns a context object. The **default value** is used only when a component reads the context and there is *no* matching provider above it. It never changes.

### 2. Provide a value

In **React 19**, the context object itself is a component:

```jsx
<ThemeContext value={theme}>
  {children}
</ThemeContext>
```

In React 18 and earlier you write `<ThemeContext.Provider value={theme}>`. That form still works in React 19 and appears in most existing code; the React team plans to deprecate it in a future version.

### 3. Read the value

```js
const theme = useContext(ThemeContext);
```

`useContext` is called at the top level of a component or custom hook, like any hook ([[b4-rules-of-hooks]]). It returns the `value` of the nearest provider for *that context object* above the calling component, or the default value if there is none. React 19 also offers `use(ThemeContext)`, which does the same but may be called inside conditions and loops ([[b4-use-hook]]).

## How React finds the value

React searches **upwards from the component that calls `useContext`**, through its parent, grandparent and so on, and stops at the first provider of the same context object. Three consequences follow, all shown in this example:

```jsx title="NearestProvider.jsx"
const LevelContext = createContext(0);

function Label({ name }) {
  const level = useContext(LevelContext);
  return <p>{name} sees level {level}</p>;
}

function App() {
  return (
    <>
      <Label name="Outside any provider" />
      <LevelContext value={1}>
        <Label name="Inside provider 1" />
        <LevelContext value={2}>
          <Label name="Inside nested provider 2" />
        </LevelContext>
        <Label name="Back in provider 1" />
      </LevelContext>
    </>
  );
}
```

```output
Outside any provider sees level 0
Inside provider 1 sees level 1
Inside nested provider 2 sees level 2
Back in provider 1 sees level 1
```

- **No provider means the default.** The first label is outside every provider, so it gets `0`, the value passed to `createContext`.
- **The nearest provider wins.** A provider can override an outer one for its own subtree, which is useful for a dark sidebar inside a light page, or a section that increases a heading level.
- **Providers do not affect siblings or ancestors.** The last label is a sibling of the nested provider, not inside it.

A subtle point: `useContext` looks *above* the calling component. A component that renders a provider and calls `useContext` for the same context **in its own body** reads from the provider above itself, not the one it renders.

### When the default value bites

A forgotten provider is not an error. The consumer silently gets the default, which is a classic source of "why is the user always `null`?" bugs. Two habits prevent it: choose a default that is visibly wrong or `null`, and read the context through a custom hook that checks for it (see the worked example). A second cause of mysterious defaults is having **two copies** of the context object — for instance, `createContext` called inside a component (a new context each render), or two builds of the same library bundled — so the provider and consumer use different objects.

## When consumers re-render

When a provider's `value` changes, React re-renders **every component that reads that context** below it, even if a parent in between is wrapped in `memo` and skipped rendering. React compares the old and new `value` with `Object.is`. That has a direct consequence for objects:

```jsx title="UnstableValue.jsx"
const AuthContext = createContext(null);

let reads = 0;
const UserBadge = memo(function UserBadge() {
  const auth = useContext(AuthContext);
  reads += 1;
  console.log(`UserBadge render #${reads} for ${auth.user}`);
  return <p>{auth.user}</p>;
});

function App() {
  const [user] = useState('Ada');
  const [clicks, setClicks] = useState(0);
  const value = { user, logout: () => {} };     // new object every render of App

  return (
    <AuthContext value={value}>
      <button onClick={() => setClicks(clicks + 1)}>Unrelated click {clicks}</button>
      <UserBadge />
    </AuthContext>
  );
}
```

```output
UserBadge render #1 for Ada
```

Each click on the unrelated button logs another `UserBadge render`, even though the user did not change and `UserBadge` is wrapped in `memo`. `App` re-rendered, created a new `value` object, `Object.is` reported a change, and every consumer re-rendered. The fix is to keep the value's identity stable while its contents are unchanged:

```jsx title="StableValue.jsx"
const AuthContext = createContext(null);

let reads = 0;
const UserBadge = memo(function UserBadge() {
  const auth = useContext(AuthContext);
  reads += 1;
  console.log(`UserBadge render #${reads} for ${auth.user}`);
  return <p>{auth.user}</p>;
});

function App() {
  const [user, setUser] = useState('Ada');
  const [clicks, setClicks] = useState(0);
  const logout = useCallback(() => setUser(null), []);
  const value = useMemo(() => ({ user, logout }), [user, logout]);

  return (
    <AuthContext value={value}>
      <button onClick={() => setClicks(clicks + 1)}>Unrelated click {clicks}</button>
      <UserBadge />
    </AuthContext>
  );
}
```

Now unrelated clicks do not re-render `UserBadge`; changing `user` does. (`memo` is needed on `UserBadge` here only because it is a direct child of the re-rendering `App`; normally the provider's children are passed in as `children` and do not re-render with it.) The React Compiler, when enabled, performs this memoisation automatically ([[b4-react-compiler]]). Further techniques — splitting state and dispatch into separate contexts, selecting slices — are in [[b4-memo-context-values]] and [[b4-context-performance]].

Also note what does *not* happen: React does not compare individual fields. A component that only uses `auth.logout` still re-renders when `auth.user` changes, because the whole value object changed. If parts of a value change at very different rates, put them in separate contexts ([[b4-splitting-contexts]]).

## Updating context from below

Context passes values down; it has no built-in way for consumers to send changes up. The standard pattern is to put **state and its updater** into the value, so any consumer can call the updater, which changes the state at the provider, which provides a new value to everyone:

```jsx title="CartContext.jsx"
const CartContext = createContext(null);

function CartProvider({ children }) {
  const [items, setItems] = useState([]);
  const addItem = useCallback((name) => setItems((prev) => [...prev, name]), []);
  const value = useMemo(() => ({ items, addItem }), [items, addItem]);
  return <CartContext value={value}>{children}</CartContext>;
}

function useCart() {
  const cart = useContext(CartContext);
  if (cart === null) {
    throw new Error('useCart must be used inside <CartProvider>');
  }
  return cart;
}

function ProductCard({ name }) {
  const { addItem } = useCart();
  return <button onClick={() => addItem(name)}>Add {name}</button>;
}

function CartBadge() {
  const { items } = useCart();
  return <p>Cart: {items.length} item(s) {items.join(', ')}</p>;
}

function App() {
  return (
    <CartProvider>
      <CartBadge />
      <ProductCard name="Keyboard" />
      <ProductCard name="Mouse" />
    </CartProvider>
  );
}
```

Clicking "Add Keyboard" then "Add Mouse" shows `Cart: 2 item(s) Keyboard, Mouse`. The provider owns the state; `ProductCard` and `CartBadge` are siblings that never pass props to each other. For larger state with many actions, the provider usually holds a reducer and exposes `dispatch` ([[b4-usereducer]], [[b4-context-reducer]]).

## Worked example: the custom-hook pattern

`CartContext.jsx` above already shows the shape most production contexts use. Its parts, and why each exists:

1. **`createContext(null)`** — `null` is a deliberate "no provider" marker. A realistic-looking default (an empty cart with a no-op `addItem`) would let a missing provider go unnoticed: buttons would do nothing and nothing would report an error.
2. **A provider component** (`CartProvider`) that owns the state and builds a memoised value. Consumers never see `useState` or `CartContext` directly.
3. **A custom hook** (`useCart`) that reads the context and throws a clear error when it is `null`. Every consumer gets the check for free, and the context object itself need not even be exported.

In TypeScript the hook also narrows the type, so consumers never deal with `null`:

```tsx title="TypedContext.tsx"
import { createContext, useCallback, useContext, useMemo, useState, type ReactNode } from 'react';

type Theme = 'light' | 'dark';
type ThemeContextValue = { theme: Theme; toggle: () => void };

const ThemeContext = createContext<ThemeContextValue | null>(null);

function ThemeProvider({ children }: { children: ReactNode }) {
  const [theme, setTheme] = useState<Theme>('light');
  const toggle = useCallback(() => setTheme((t) => (t === 'light' ? 'dark' : 'light')), []);
  const value = useMemo(() => ({ theme, toggle }), [theme, toggle]);
  return <ThemeContext value={value}>{children}</ThemeContext>;
}

function useTheme(): ThemeContextValue {
  const ctx = useContext(ThemeContext);
  if (!ctx) throw new Error('useTheme must be used inside <ThemeProvider>');
  return ctx;                       // narrowed from ThemeContextValue | null
}

function ThemeToggle() {
  const { theme, toggle } = useTheme();
  return <button onClick={toggle}>Theme: {theme}</button>;
}

function App() {
  return (
    <ThemeProvider>
      <ThemeToggle />
    </ThemeProvider>
  );
}
```

## How it works internally

When React renders a provider, it pushes the provider's value onto an internal stack for that context and pops it when it finishes rendering the provider's subtree. `useContext` reads the current top of that stack, which is why it gets the nearest provider above it in the tree. React also records, on the consuming fiber, a dependency on that context.

When a provider re-renders with a value that is not `Object.is`-equal to the previous one, React walks the provider's subtree looking for fibers with a dependency on that context and schedules them to re-render. This propagation is why consumers update even when an intermediate component bailed out of rendering with `memo`. It is also why context is not free: a value that changes on every keystroke, provided high in the tree, makes every consumer re-render on every keystroke.

## In real systems

- **Libraries are built on context.** React Router provides the current location and navigation; React-Redux provides the store (then uses `useSyncExternalStore` for subscriptions); TanStack Query provides its `QueryClient`; design systems provide themes. Each exposes a custom hook (`useLocation`, `useStore`, `useQueryClient`).
- **Context carries dependencies, not just data.** Passing an API client, feature-flag service or analytics tracker through context makes it easy to swap in fakes for tests ([[b4-testing-context]]).
- **Compound components** (`<Tabs>`, `<Tabs.List>`, `<Tabs.Panel>`) share their internal state through a private context ([[b4-compound-components]]).
- **Frequently changing global state** (large client stores, real-time data) usually moves to a store library with selective subscriptions, because plain context re-renders all consumers ([[b4-context-vs-state-management]]).

## Trade-offs and alternatives

Context removes prop drilling and makes a value available anywhere below the provider. The costs are that data flow becomes less visible (a component's inputs are no longer all in its props), components become harder to reuse outside their provider, and every consumer re-renders on every value change.

Before reaching for context, consider the alternatives. If the drilling is only two or three levels, props are clearer. If intermediate components only forward props to a child, **composition** often removes the drilling: pass the finished child as `children` or a prop, so the top component renders `<Layout header={<Header user={user} />} />` and `Layout` never sees `user` ([[b4-composition]]). For high-frequency shared state, a store such as Zustand or Redux lets components subscribe to slices.

## Common mistakes

- **Forgetting the provider.** The consumer gets the default silently. Use a `null` default and a custom hook that throws.
- **Creating the context inside a component.** Each render makes a new context; consumers never match the provider. Call `createContext` at module level.
- **Passing a new object or function as `value` on every render.** Every consumer re-renders. Memoise the value and its functions.
- **Putting everything in one context.** Unrelated changes re-render all consumers. Split by how often values change.
- **Reading a context in the same component that provides it** and expecting the new value. `useContext` looks above the caller.
- **Using context for state that only two nearby components share.** Lift state to their common parent instead ([[b4-lifting-state]]).
- **Expecting a consumer to update when you mutate the value object.** Mutation does not change identity, so nothing re-renders. Replace the value through state.

## Interview perspective

**"What problem does context solve, and what does it cost?"** Prop drilling; the cost is implicit dependencies and re-renders of every consumer when the value changes. A good answer also mentions composition as an alternative.

**"When does a context consumer re-render?"** When the nearest provider's `value` changes by `Object.is`, regardless of `memo` on intermediate components. Follow with the new-object-every-render pitfall and `useMemo`.

**"Is context a state management solution?"** Context is a *transport* mechanism. The state still lives in `useState` or `useReducer` in the provider. For complex or high-frequency global state, a store library offers selective subscriptions that context lacks.

**Follow-ups:** "What happens without a provider?" (default value). "React 19 changes?" (`<Context>` as provider, `use(Context)` callable conditionally). "How do you test a component that uses context?" (render it inside a provider with test values).

## Practice

1. Build a `LocaleProvider` with `locale` and `setLocale`, and a `useLocale` hook that throws outside its provider. Show two components on different branches reading it.
2. Build `Section` and `Heading` components where each `Section` increases a `LevelContext` by one and `Heading` renders `h1` to `h6` based on it.
3. Take a context whose value is `{ user, theme, notifications }` and refactor it into separate contexts. Measure renders before and after with console logs.

```quiz
Q: A component calls `useContext(UserContext)`, but no `UserContext` provider exists above it. What does it get?
- [ ] An error thrown by React
- [ ] `undefined`
- [x] The default value passed to `createContext`
- [ ] The value of the nearest provider of any context
> React walks up the tree looking for a provider of this specific context object; finding none, it returns the default. No error is raised, which is why a `null` default plus a checking custom hook is the recommended pattern.
```

```quiz
Q: A provider renders `<AuthContext value={{ user, logout }}>`. A parent re-render that does not change `user` happens. What happens to consumers?
- [ ] Nothing; React compares `user` and `logout` field by field
- [x] All consumers re-render, because a new object is created and compared by reference
- [ ] Only consumers that read `user` re-render
- [ ] Consumers wrapped in `memo` skip the update
> The value is compared with `Object.is`, so a fresh object literal always counts as a change, and context updates reach consumers even through `memo`. Wrap the value in `useMemo` (and `logout` in `useCallback`) to keep its identity stable.
```

```quiz
Q: Two nested providers of the same context give values 1 (outer) and 2 (inner). A component is rendered as a sibling of the inner provider, inside the outer one. What does it read?
- [x] 1
- [ ] 2
- [ ] The default value
- [ ] Both, as an array
> The lookup goes upwards from the consumer through its ancestors. The inner provider is a sibling, not an ancestor, so the nearest provider above is the outer one.
```

## Quick revision {#quick-revision}

- Context passes a value to an entire subtree, removing prop drilling.
- `createContext(default)` once at module level; the default is used only when no provider is above.
- Provide: React 19 `<Ctx value={v}>`; older `<Ctx.Provider value={v}>` still works.
- Read: `useContext(Ctx)` at top level; `use(Ctx)` (React 19) may be conditional.
- Lookup goes **up** from the caller to the nearest provider of the same context object; nested providers override.
- A provider's value change (by `Object.is`) re-renders **every** consumer below, even through `memo`.
- New object/function `value` each render → all consumers re-render; memoise with `useMemo`/`useCallback`.
- To update from below, provide state plus updater (or `dispatch`).
- Pattern: `null` default + provider component + custom hook that throws outside the provider (also narrows TS types).
- Alternatives: props for shallow trees, composition (`children`), store libraries for high-frequency global state.

## Key takeaways {#key-takeaways}

- Context is a delivery mechanism: the state lives in a provider, and `useContext` reads it from anywhere below.
- The nearest provider of the same context object above the caller wins; with none, you get the default silently.
- Every consumer re-renders when the provided value's identity changes, so keep that identity stable.
- Wrap each context in a provider component and a custom hook that fails loudly when the provider is missing.
- Use context for values many distant components need and that change rarely; prefer props, composition or a store otherwise.
