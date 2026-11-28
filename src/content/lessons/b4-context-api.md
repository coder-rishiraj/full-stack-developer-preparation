---
summary: Context lets a component make a value available to every component below it without passing props through each layer. You will learn how to create a context, provide a value, read it, how React finds the nearest provider, and when context is the right tool compared with props or a state-management library.
difficulty: intermediate
minutes: 40
objectives:
  - Explain the problem context solves and how React resolves a context value from the nearest provider
  - Create a context with a sensible default and provide values with `<Context value>` in React 19
  - Read context with `useContext` or `use`, and wrap it in a custom hook that fails loudly without a provider
  - Choose between props, context and a state-management library for a given piece of data
  - Debug the common context bugs such as a missing provider and a provider placed in the wrong place
---

## Introduction

In React, data normally flows down through **props**: a parent passes a value to its child, which passes it to its own child, and so on. That is explicit and easy to trace, and for most data it is exactly right. It becomes painful when a value is needed by many components at very different depths. A colour theme, the signed-in user, the current language or a feature-flag set is read by a button six levels down, by a header two levels down and by a modal somewhere else. Passing it by hand means every component in between accepts a prop it does not use and forwards it. This is called **prop drilling** (see [[b4-prop-drilling]]).

**Context** is React's built-in answer. A component high in the tree *provides* a value, and any component below it, at any depth, can *read* it directly. The intermediate components do not mention it at all.

Context has three moving parts, each taught in its own section below:

1. `createContext` creates the context object, the "channel" the value travels on.
2. A **provider** puts a value into the channel for one part of the tree.
3. A **consumer** reads the value, usually with the `useContext` hook.

You meet context constantly in real React code. Routers expose the current location through it, form libraries share form state through it, component libraries share themes through it, and data-fetching libraries share their client object through it. Knowing how it works, and where it stops being the right tool, is a core React skill.

## Before you start

- **Props and one-way data flow** — context is an alternative channel to props. See [[b4-props-vs-state]].
- **Prop drilling** — the problem context solves. See [[b4-prop-drilling]].
- **State and re-renders** — a provider's value usually comes from state, and changing it re-renders readers. See [[b4-usestate]] and [[b4-why-rerenders]].
- **Hooks rules** — `useContext` is a hook and follows the same rules. See [[b4-hooks-model]].

## The intuition

Picture an office building where every floor has a notice board. A component reading context walks up the stairs from its own floor and reads the **first notice board it finds** that has a notice on that channel. If a floor in between has posted its own notice, that one wins: it *shadows* the ones above. If the component reaches the roof without finding any notice, it uses the **default value** printed on the channel itself.

That picture captures the three rules that matter: lookup goes *up* the component tree (never sideways or down), the *nearest* provider wins, and the default is used only when no provider exists above. The analogy breaks in one place: React does not literally walk up the tree on every read. It tracks the current provider value while rendering, so reading context is cheap. The cost of context lies in *re-rendering* readers when the value changes, which is the subject of [[b4-context-performance]].

## createContext {#b4-create-context}

`createContext` creates a **context object**: an identity that providers and consumers agree on. It takes one argument, the **default value**, and returns the context.

```jsx title="theme-context.jsx"
import { createContext } from 'react';

export const ThemeContext = createContext('light');
```

The context object holds no state and does not change. Think of it as a named channel. Two calls to `createContext` create two unrelated channels even if they have the same default, which is why the context is created once, at the top level of a module, and exported. Calling `createContext` inside a component would create a fresh channel on every render, and no consumer could ever find the provider.

### The default value

The default value is used **only when a component reads the context and there is no matching provider anywhere above it**. It is *not* a fallback for a provider that passes `undefined`: if a provider says `value={undefined}`, readers get `undefined`.

That gives two sensible styles for choosing a default:

- **A real, usable default**, such as `'light'` for a theme. Components work in tests and storybooks without wrapping them in a provider.
- **`null` as a sentinel**, for values that make no sense without a provider, such as "the current user and a function to log out". A custom hook then checks for `null` and throws a clear error (shown in [[b4-consuming-context|Consuming Context]]).

The default value never changes. Updating it later has no effect, because React reads it only as the value of last resort. To make a value change over time, put it in state and pass it through a provider.

### Typing a context in TypeScript

With TypeScript, the type argument says what readers receive. When the default is `null`, include it in the type and narrow it in a custom hook:

```tsx title="auth-context.tsx"
import { createContext } from 'react';

type Auth = { userName: string; logOut: () => void };

export const AuthContext = createContext<Auth | null>(null);
```

A common shortcut, `createContext<Auth>({} as Auth)`, silences the compiler but lies to it: a component rendered without a provider gets an empty object and crashes later with a confusing `undefined is not a function`. The `null` plus custom-hook pattern fails at the right place with a clear message.

## Context Provider {#b4-context-provider}

A **provider** makes a value available to everything rendered inside it. In **React 19** you render the context object itself as a component and pass `value`:

```jsx
<ThemeContext value="dark">
  <Page />
</ThemeContext>
```

Before React 19 you wrote `<ThemeContext.Provider value="dark">`. That form still works in React 19 and you will see it in most existing code; React has said it plans to deprecate it in a future version. Both forms behave identically.

The next program shows the lookup rules in action. It renders the same `Label` component in four places:

```jsx title="provider-lookup.jsx"
import { createContext, useContext } from 'react';

const ThemeContext = createContext('light');

function Label({ where }) {
  const theme = useContext(ThemeContext);
  console.log(where, theme);
  return <p>{where} {theme}</p>;
}

export default function App() {
  return (
    <>
      <Label where="outside:" />
      <ThemeContext value="dark">
        <Label where="inside dark:" />
        <ThemeContext value="sepia">
          <Label where="nested sepia:" />
        </ThemeContext>
      </ThemeContext>
      <ThemeContext.Provider value="blue">
        <Label where="legacy Provider:" />
      </ThemeContext.Provider>
    </>
  );
}
```

```output
outside: light
inside dark: dark
nested sepia: sepia
legacy Provider: blue
```

Walk through each line. The first `Label` has no provider above it, so it gets the default `'light'`. The second is inside the `dark` provider. The third is inside *both* providers; the nearer one, `sepia`, wins, and the outer `dark` is shadowed only for that subtree. The last shows the pre-19 `.Provider` syntax doing the same job.

### Providing state, not constants

A provider whose value never changes is useful (for configuration, say), but most providers pass **state** so that the value can change and readers update:

```jsx title="theme-toggle.jsx"
import { createContext, useContext, useState } from 'react';

const ThemeContext = createContext('light');

function ThemedButton() {
  const theme = useContext(ThemeContext);
  return <button className={theme}>Current theme: {theme}</button>;
}

function Toolbar() {
  // Toolbar does not mention the theme at all.
  return <ThemedButton />;
}

export default function App() {
  const [theme, setTheme] = useState('light');
  return (
    <ThemeContext value={theme}>
      <Toolbar />
      <label>
        <input
          type="checkbox"
          checked={theme === 'dark'}
          onChange={(e) => setTheme(e.target.checked ? 'dark' : 'light')}
        />
        Dark mode
      </label>
    </ThemeContext>
  );
}
```

When the checkbox changes, `App` re-renders with a new `theme`, the provider receives a new `value`, and React re-renders every component that reads `ThemeContext` below it. `Toolbar` is never told about the theme, yet `ThemedButton` updates.

### Where to put the provider

A provider affects only its own subtree. Place it **as low as possible while still covering every reader**. App-wide concerns (theme, auth, locale) go near the root. A value that only a settings page uses belongs around that page. Placing providers lower limits how much of the tree re-renders on a change and keeps the value's owner close to its users, the same reasoning as [[b4-state-colocation]].

It is normal and fine to nest several providers. Real applications often have a short stack of them in a root component (theme, auth, query client, router). If the stack grows long, a small `AppProviders` component that composes them keeps the root readable.

### A provider component with its own state

Wrapping the state and the provider in one component is the most common real-world shape:

```jsx title="ThemeProvider.jsx"
import { createContext, useState } from 'react';

export const ThemeContext = createContext(null);

export function ThemeProvider({ children }) {
  const [theme, setTheme] = useState('light');
  const toggle = () => setTheme((t) => (t === 'light' ? 'dark' : 'light'));
  return <ThemeContext value={{ theme, toggle }}>{children}</ThemeContext>;
}
```

The caller writes `<ThemeProvider><App /></ThemeProvider>`. Note the object literal in `value`: it is a new object on every render of `ThemeProvider`, which can cause extra re-renders of readers. That is harmless here but matters in larger trees; [[b4-context-performance]] shows how to fix it with `useMemo`.

## Consuming Context {#b4-consuming-context}

**Consuming** context means reading the value of the nearest provider. The standard way is the **`useContext`** hook, which takes the context object (not a value) and returns the current value:

```jsx
const theme = useContext(ThemeContext);
```

Three facts about `useContext` explain most of its behaviour:

1. **It looks above the calling component, never in it.** A provider rendered *by* a component does not affect `useContext` calls in that same component; it affects only the children. If you need a value in the same component that provides it, you already have it in a local variable.
2. **The component subscribes.** When the nearest provider's `value` changes (compared with `Object.is`), React re-renders every component that read it, even if a parent in between is wrapped in `memo` and skipped rendering. This is what makes context updates reach deep components.
3. **It follows the rules of hooks.** Call it at the top level of a component or custom hook, not inside a condition or loop.

The second point is worth seeing. In this program a `memo`-wrapped `Middle` sits between the provider and the reader:

```jsx title="skips-memo.jsx"
import { createContext, useContext, useState, memo } from 'react';

const ThemeContext = createContext('light');

function Label() {
  const theme = useContext(ThemeContext);
  console.log('Label render:', theme);
  return <p>{theme}</p>;
}

const Middle = memo(function Middle() {
  console.log('Middle render');
  return <Label />;
});

export default function App() {
  const [theme, setTheme] = useState('light');
  return (
    <ThemeContext value={theme}>
      <Middle />
      <button onClick={() => setTheme('dark')}>Go dark</button>
    </ThemeContext>
  );
}
```

```output
Middle render
Label render: light
```

After clicking "Go dark", the console adds only one line:

```output
Label render: dark
```

`Middle` has no props that changed, so `memo` skips it. React still re-renders `Label`, because it subscribed to `ThemeContext`. (In development with Strict Mode, components render twice, so you may see each line doubled; see [[b4-strict-mode]].)

### Reading context with `use` (React 19)

React 19 adds the **`use`** API, which can read a context too: `const theme = use(ThemeContext)`. It returns the same value as `useContext`. The difference is that `use` may be called **inside conditions and loops**, which `useContext` may not:

```jsx title="conditional-use.jsx"
import { createContext, use } from 'react';

const ThemeContext = createContext('light');

function Hint({ show }) {
  if (!show) return null;
  // Allowed with use, not with useContext.
  const theme = use(ThemeContext);
  return <p>Theme is {theme}</p>;
}

export default function App() {
  return (
    <ThemeContext value="dark">
      <Hint show={true} />
    </ThemeContext>
  );
}
```

`use` must still be called during render, from a component or hook, and not inside a `try`/`catch` block. Most code keeps using `useContext`; reach for `use` when an early return would otherwise force an awkward structure. The hook itself is covered in [[b4-usecontext]].

### The custom-hook pattern

Production code rarely calls `useContext(SomeContext)` directly in every component. Instead a module exports a **custom hook** that reads the context and checks for a missing provider:

```jsx title="auth.jsx"
import { createContext, useContext, useState } from 'react';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [userName, setUserName] = useState('Ada');
  const logOut = () => setUserName(null);
  return <AuthContext value={{ userName, logOut }}>{children}</AuthContext>;
}

export function useAuth() {
  const auth = useContext(AuthContext);
  if (auth === null) {
    throw new Error('useAuth must be used inside <AuthProvider>');
  }
  return auth;
}

function Greeting() {
  const { userName, logOut } = useAuth();
  if (!userName) return <p>Signed out</p>;
  return <button onClick={logOut}>Log out {userName}</button>;
}

export default function App() {
  return (
    <AuthProvider>
      <Greeting />
    </AuthProvider>
  );
}
```

The hook has three benefits. A missing provider fails immediately with a message that names the fix, instead of a vague crash elsewhere. Components depend on `useAuth()`, not on the context object, so the module can later change how the value is stored (split it, move it to a store) without touching every caller. And with TypeScript, the hook's return type is `Auth`, not `Auth | null`, so callers need no null checks. The pattern is a direct use of [[b4-custom-hooks]].

## Context vs Props {#b4-context-vs-props}

Context and props both move data from a parent to its descendants. **Props** are explicit: you can see in the JSX exactly what each component receives, and a component's inputs are listed in its signature. **Context** is implicit: a component's output depends on something not visible at the call site, only on which provider happens to be above it.

That trade-off decides when to use each. Props should be your default. They make components reusable (you can render the same component with different values side by side), testable (pass props, check output) and easy to follow. Context earns its place when all of these hold:

- The value is needed by **many components at different depths**, not one child.
- Passing it would make **several intermediate components** accept and forward a prop they do not use.
- The value is **ambient**: it describes the environment a subtree runs in (theme, locale, current user, a client object), rather than data one component hands to another.

Before reaching for context to fix drilling, try two cheaper fixes. First, ask whether the components in the middle really need to be separate; drilling through two layers is fine and is often clearer than context. Second, use **composition**: pass JSX as `children` so the component that has the data renders the component that needs it directly.

```jsx title="composition.jsx"
function Layout({ sidebar, children }) {
  // Layout no longer needs to know about `user`.
  return (
    <div className="layout">
      <aside>{sidebar}</aside>
      <main>{children}</main>
    </div>
  );
}

function Avatar({ user }) {
  return <span>{user.name}</span>;
}

export default function App() {
  const user = { name: 'Ada' };
  return (
    <Layout sidebar={<Avatar user={user} />}>
      <p>Welcome back, {user.name}</p>
    </Layout>
  );
}
```

Here `App` owns `user` and places `Avatar` directly into `Layout`'s slot. `Layout` forwards nothing. Many "I need context" situations dissolve once the layout components accept `children` or other element props.

| Question | Props | Context |
|---|---|---|
| Visible at the call site? | Yes | No, depends on the tree above |
| Can siblings get different values? | Yes, trivially | Only with separate providers |
| Reusable in a different tree? | Yes | Needs a provider there (or the default) |
| Re-render scope on change | The component and its children | Every reader under the provider |
| Good for | Data a parent hands to a child | Ambient values many distant components read |

> [!MISTAKE] Context for everything
> Putting every piece of state in context "so it is available" makes components depend on providers they should not need, hides data flow, and makes each change re-render many readers. Keep state local until two distant components need it, then lift it ([[b4-lifting-state]]); use context when lifting leads to deep drilling.

## Context vs State Management {#b4-context-vs-state-management}

A frequent confusion is to treat context as a **state-management** library. It is not one. Context is a **transport mechanism**: it delivers a value down the tree. It does not store anything. The state lives in a component (`useState` or `useReducer`), and context only makes that state reachable. "Context plus `useReducer`" is a legitimate lightweight pattern, but the management is done by `useReducer`; context is the delivery.

A dedicated client state library such as [[b4-redux]] (with Redux Toolkit) or [[b4-zustand]] does two things context does not:

1. **Fine-grained subscriptions.** With context, every component that reads the context re-renders when the provider's value changes, even if it uses one field that did not change. React has no built-in way to subscribe to *part* of a context value. Stores let a component select a slice (`useStore((s) => s.cart.count)`) and re-render only when that slice changes.
2. **Structure and tooling.** Stores give a single place for update logic, middleware for side effects, time-travel debugging with devtools, and patterns for large teams. Context gives you none of that; you build what you need.

Server data is a separate category again. Data fetched from an API (lists, details, search results) is best handled by a server-state library such as TanStack Query, which caches, deduplicates and refetches. Putting fetched data in context means hand-writing all of that. See [[b4-server-vs-client-state]].

| Need | Good fit |
|---|---|
| Rarely-changing ambient values (theme, locale, auth user, config) | Context |
| Dependency injection (an API client, analytics, a feature-flag service) | Context |
| Shared UI state in one feature, few readers | Context + `useState`/`useReducer` |
| Frequently-changing global state with many readers that each use a slice | Zustand, Redux Toolkit |
| Data from the server | TanStack Query or a framework loader |

The rule of thumb: **context changes how a value is passed, not how it is stored or how often readers update**. If your context value changes often and has many readers that each need a small part of it, you will either split it carefully (see [[b4-context-performance]]) or move to a store. A deeper comparison is in [[b4-context-redux-zustand]].

## How it works internally

When React renders a provider, it pushes the provider's `value` onto an internal stack for that context and pops it after rendering the provider's subtree. A `useContext` call during render reads the top of that stack, which is why the nearest provider wins and why lookup costs nothing. The reading component is also recorded as a dependent of that context.

When a provider re-renders with a value that is not `Object.is`-equal to the previous one, React walks the provider's subtree looking for components that depend on that context and schedules them to re-render. This **propagation** is why a reader re-renders even when a `memo` parent bailed out. If the value is equal, nothing is propagated.

```mermaid title="Context value change"
flowchart TD
  A["Provider re-renders"] --> B{"Object.is(old, new)?"}
  B -- "equal" --> C["No propagation"]
  B -- "different" --> D["Find components that read this context"]
  D --> E["Re-render each reader and its children"]
```

## Common mistakes

**Reading a context in the component that provides it.** `useContext` looks *above* the component. If `App` renders `<ThemeContext value="dark">` and also calls `useContext(ThemeContext)`, it gets the default. Use the local variable instead, or move the reading into a child.

**Forgetting the provider.** Without a provider, readers get the default silently. With a `null` default and no custom hook, the error appears far away (`Cannot read properties of null`). The custom-hook check turns it into a clear message.

**Two copies of the same context.** Creating the context inside a component, or importing it from two different module paths that bundle twice, gives provider and consumer different context objects. The consumer then sees the default. Create the context once at module top level and import it from one place.

**Expecting the default to update.** The argument to `createContext` is read once and only used when no provider exists. Changing a variable you passed to it does nothing.

**Using context to skip lifting state for one child.** If only one child needs the value, a prop is simpler and clearer.

## Interview perspective

Expect "what problem does context solve?" A strong answer names prop drilling and adds when *not* to use context: props stay the default; composition often removes drilling; and context is not state management. Interviewers like candidates who say "context is a transport, the state lives in a component".

A follow-up is usually about performance: "what re-renders when the context value changes?" Answer that every component reading that context below the provider re-renders, even through `memo` parents, and that an object literal as `value` changes every render. Then mention memoizing the value and splitting contexts ([[b4-context-performance]]).

You may be asked to write a provider plus a custom hook. Show the `null` default, the throwing hook, and in React 19 the `<Context value>` syntax, noting `.Provider` still works.

## Practice

1. Build a `LocaleProvider` that holds `'en'` or `'fr'` and a `useLocale` hook that throws without a provider. Render a `Greeting` that prints "Hello" or "Bonjour", and a button that switches.
2. Render two `Label` components that read a theme context, one under `value="dark"` and one under a nested `value="light"`. Predict each output before running it.
3. Take a component tree where `user` is drilled through `Page → Layout → Sidebar → Avatar`. Remove the drilling twice: once with composition, once with context. Which one leaves `Layout` more reusable?

```quiz
Q: A component calls `useContext(ThemeContext)` and there is no `ThemeContext` provider above it. The context was created with `createContext('light')`. What does it get?
- [ ] `undefined`
- [x] `'light'`
- [ ] It throws an error
- [ ] The value of the nearest provider anywhere in the app
> The default passed to `createContext` is used only when no provider exists above the reader. React does not throw for a missing provider; that is why a custom hook that checks for a `null` default is useful. Providers elsewhere in the app (not ancestors) never apply.
```

```quiz
Q: Which statement about context and state management is correct?
- [ ] Context stores state, so `useState` is unnecessary in a provider
- [ ] Context lets a component re-render only when the field it reads changes
- [x] Context delivers a value down the tree; the state itself lives in a component's `useState` or `useReducer`
- [ ] Context replaces server-state libraries for fetched data
> Context is a transport. It has no storage and no per-field subscriptions: every reader re-renders when the value changes. Libraries such as Zustand and Redux add selectors for slices, and TanStack Query adds caching for server data.
```

```quiz
Q: `Middle` is wrapped in `memo` and receives no props. It renders `Label`, which reads `ThemeContext`. The provider above `Middle` changes its value. What re-renders?
- [ ] Nothing, because `memo` stops the update
- [ ] `Middle` and `Label`
- [x] `Label` only
- [ ] The whole app
> `memo` lets React skip `Middle` because its props did not change. Context changes propagate directly to subscribed readers, so `Label` still re-renders.
```

## Quick revision {#quick-revision}

- `createContext(default)` creates a context object once, at module top level; the default is used only when no provider is above the reader.
- React 19: provide with `<Ctx value={v}>`; older `<Ctx.Provider value={v}>` still works.
- Lookup goes up the tree; the nearest provider wins and shadows outer ones.
- `useContext(Ctx)` reads and subscribes; it does not see a provider rendered by the same component.
- `use(Ctx)` (React 19) reads context and may be called conditionally.
- Wrap each context in a custom hook that throws on a missing provider.
- When the provider's value changes (`Object.is`), every reader below re-renders, even through `memo` parents.
- Props are the default; try composition before context; use context for ambient values many distant components read.
- Context is transport, not state management; use stores for frequently-changing, slice-read state and query libraries for server data.

## Key takeaways {#key-takeaways}

- Context solves prop drilling by letting a provider make a value available to its whole subtree.
- A reader gets the nearest provider's value, or the default if there is none.
- Every reader re-renders when the provided value changes, regardless of `memo` in between.
- A provider component plus a throwing custom hook is the production pattern.
- Keep props as the default and treat context as a delivery mechanism, not a store.
