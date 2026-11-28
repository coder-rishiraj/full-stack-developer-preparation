---
summary: React 19 is the release that turned async mutations, forms, document metadata and stylesheets into first-class React features, and removed a decade of legacy APIs. You will learn what changed, why each change exists, and how the pieces fit together so you can read and write modern React code with confidence.
difficulty: intermediate
minutes: 40
objectives:
  - Explain the problems React 19 set out to solve and name the feature that addresses each
  - Describe how Actions, the new hooks and form integration work together in one data flow
  - Identify the smaller API improvements, such as ref as a prop and Context as a provider
  - List the APIs removed in React 19 and choose the modern replacement for each
  - Plan an upgrade from React 18, including the role of StrictMode and the 18.3 warning release
---

## Introduction

React 19.0 was released as stable on 5 December 2024. It is the first major version since React 18 (March 2022), and it is different in character from its predecessor. React 18 was about the *rendering engine*: concurrent rendering, transitions and streaming server rendering. React 19 is about the *application patterns built on top of that engine* — the everyday things every app does, such as submitting a form, showing a spinner while a save runs, updating the page title, and loading a stylesheet, which until now each team solved with its own hand-written code or a third-party library.

To see why that matters, picture the code a typical React 18 "edit profile" form needed. You kept a `name` state, an `isSaving` state, an `error` state, and maybe an `optimisticName` state. The submit handler called `event.preventDefault()`, set `isSaving` to `true`, awaited a `fetch`, caught errors, set `isSaving` back to `false`, and hoped nobody clicked twice. The page title came from a `useEffect` writing to `document.title`, or from a library such as `react-helmet`. None of that is hard, but every team wrote it slightly differently, and the bugs (stale errors, double submits, flickering spinners, race conditions) were the same everywhere.

React 19 moves those patterns into React itself. This overview lesson gives you the map; the details live in the lessons it links to:

- [[b4-actions]] — async functions run inside transitions, with pending state, errors and optimistic updates handled for you.
- [[b4-form-actions]] — passing a function to `<form action>` so forms submit without manual `preventDefault` plumbing.
- [[b4-react-19-platform]] — rendering `<title>`, `<meta>`, `<link>` and `<script>` from any component, with React placing and de-duplicating them.
- [[b4-react-compiler]] — the build-time compiler that ships alongside React 19 and memoizes components automatically.
- [[b4-modern-react-rules]] — the rules React now relies on, and the legacy APIs that were removed.

## Before you start

You should already be comfortable with:

- **Components, props and state** — see [[b4-usestate]] and [[b4-props]]. Every new hook builds on ordinary state.
- **Transitions** — see [[b4-transitions]] and [[b4-use-transition]]. Actions are transitions that may be `async`, so you need to know what "non-blocking update" and `isPending` mean.
- **Suspense** — see [[b4-suspense]]. The `use` API suspends exactly like `lazy` components do.
- **Forms in React 18 style** — see [[b4-form-submission]]. The new form features are easiest to appreciate against the old approach.

## The intuition

Think of React 18 as giving you an excellent engine and gearbox, and asking you to build the steering wheel, pedals and dashboard yourself. Everyone could do it, but everyone's dashboard looked different and some forgot the fuel gauge. React 19 ships the dashboard: a standard way to say "this is a mutation" (an Action), a standard gauge for "it is running" (`isPending`, `useFormStatus`), a standard way to show the expected result before the server confirms it (`useOptimistic`), and a standard way to read the server's answer (`useActionState`).

The analogy has a limit. React 19 does not replace your data layer. It does not cache server data, retry requests or invalidate queries the way TanStack Query does (see [[b4-query-libraries]]). It gives you primitives for *mutations and their UI states*; reading and caching data is still a separate concern.

## The problems React 19 addresses

The release is easier to remember as a list of problems than as a list of APIs.

| Problem in React 18 apps | React 19 answer | Lesson |
|---|---|---|
| Every mutation needs hand-rolled pending, error and double-submit handling | **Actions**: async functions inside `startTransition` | [[b4-actions]] |
| Reading the last result of a form submission needs extra state | `useActionState` | [[b4-use-action-state]] |
| Showing the expected result before the server replies is fiddly to roll back | `useOptimistic` | [[b4-use-optimistic]] |
| A submit button deep in a form cannot see whether the form is submitting without prop drilling | `useFormStatus` from `react-dom` | [[b4-use-form-status]] |
| Reading a promise or a context conditionally is impossible with hooks | `use` | [[b4-use-hook]] |
| Forms need `onSubmit` + `preventDefault` + manual reset | `<form action={fn}>` and `formAction` | [[b4-form-actions]] |
| Title and meta tags need effects or a library | Metadata tags render anywhere and are hoisted to `<head>` | [[b4-document-metadata]] |
| Stylesheets and scripts load in the wrong order or twice | `precedence` on stylesheets, async script de-duplication, `preload`/`preinit` | [[b4-resource-handling]] |
| Passing a ref to a function component needs `forwardRef` | `ref` is an ordinary prop | [[b4-ref-as-prop]] |
| Manual `useMemo`/`useCallback` everywhere | React Compiler (separate package, works with 19) | [[b4-react-compiler]] |

## Actions and the new hooks

The centrepiece of React 19 is the **Action**: by convention, any function that triggers a transition. In React 18, the function passed to `startTransition` had to be synchronous. In React 19 it can be `async`. While the async function runs, the transition stays pending, so `isPending` from `useTransition` stays `true` across the `await` — exactly what you want for a "Saving…" label.

```jsx title="SaveName.jsx"
function SaveName() {
  const [name, setName] = useState('');
  const [saved, setSaved] = useState('');
  const [isPending, startTransition] = useTransition();

  function handleSave() {
    startTransition(async () => {
      // Pretend network call: the transition stays pending during the await.
      await new Promise((r) => setTimeout(r, 800));
      // Updates after an await must be wrapped again to stay in the transition.
      startTransition(() => setSaved(name));
    });
  }

  return (
    <div>
      <input value={name} onChange={(e) => setName(e.target.value)} />
      <button onClick={handleSave} disabled={isPending}>
        {isPending ? 'Saving…' : 'Save'}
      </button>
      <p>Saved: {saved || '(nothing yet)'}</p>
    </div>
  );
}
```

Click **Save** and the button shows "Saving…" and is disabled for 800 ms, then the saved name appears. No `isSaving` state was declared: the pending flag came from the transition. The second `startTransition` inside the async function is a current limitation in React 19: JavaScript has no way for React to know that code after an `await` still belongs to the same transition (there is no async context in the language yet), so state updates after an `await` must be wrapped again. [[b4-async-actions]] explains this in detail.

Around this core, React 19 adds four APIs, each solving one slice of the problem:

- `useActionState(fn, initialState)` wraps an action and gives you its **latest result** plus an `isPending` flag. It is the natural home for "the server said the email is taken".
- `useOptimistic(value, updateFn)` gives you a temporary version of some state that shows the *expected* outcome while an action is running, and snaps back to the real value when the action finishes.
- `useFormStatus()` (from `react-dom`) lets any component inside a `<form>` read whether that form is submitting, and with which data.
- `use(resource)` reads a promise (suspending until it resolves) or a context. Unlike hooks, it can be called inside `if` statements and loops.

[[b4-actions]] teaches all of these with complete examples.

## Forms

React DOM 19 lets you pass a function to a `<form>` element's `action` prop (and to a button's `formAction`). When the form is submitted, React calls your function with a `FormData` object, inside a transition. After the action finishes successfully, React resets uncontrolled fields of the form. This removes the `onSubmit` + `preventDefault` + manual reset boilerplate and composes with `useActionState` and `useFormStatus`. [[b4-form-actions]] covers it, including how it degrades when JavaScript has not loaded yet in server-rendered apps.

## Platform changes: metadata, stylesheets, scripts

React 19 lets any component render `<title>`, `<meta>` and `<link>` tags; React moves them into the document `<head>`. Stylesheets with a `precedence` prop are ordered and de-duplicated, and Suspense waits for them to load before revealing content that depends on them. `<script async>` tags are de-duplicated. New functions in `react-dom` — `preload`, `preinit`, `preconnect`, `prefetchDNS` — let you tell the browser about resources early. [[b4-react-19-platform]] explains each of these.

You can see hoisting with plain server rendering. The `<title>` is written inside `<article>` in the component, but React emits it in `<head>`:

```js title="hoist.mjs"
import { createElement as h } from 'react';
import { renderToString } from 'react-dom/server';

function Post() {
  return h('article', null,
    h('title', null, 'My post'),
    h('p', null, 'Hi'));
}

console.log(renderToString(
  h('html', null, h('head'), h('body', null, h(Post)))));
```

```output
<html><head><title>My post</title></head><body><article><p>Hi</p></article></body></html>
```

## Smaller improvements you will meet every day

Several React 19 changes remove friction rather than add features.

**`ref` as a prop.** Function components can now receive `ref` as a normal prop: `function Input({ ref, ...props }) { return <input ref={ref} {...props} />; }`. `forwardRef` still works but is no longer needed and is expected to be deprecated in a future version. See [[b4-ref-as-prop]].

**Ref cleanup functions.** A callback ref may now return a cleanup function, which React calls when the element is removed — symmetrical with effect cleanup. Because of this, returning anything other than a function from a callback ref is now a TypeScript error, which catches implicit returns such as `ref={(el) => (instance = el)}`. See [[b4-callback-refs]].

**Context as a provider.** You can render `<ThemeContext value="dark">` directly instead of `<ThemeContext.Provider value="dark">`. The `.Provider` form still works and is expected to be deprecated later. See [[b4-context-provider]].

**`useDeferredValue` initial value.** `useDeferredValue(value, initialValue)` returns `initialValue` on the first render and then schedules a background re-render with `value`. See [[b4-use-deferred-value]].

**Better error reporting.** React 19 no longer logs each caught error twice, and `createRoot` and `hydrateRoot` accept `onCaughtError` and `onUncaughtError` options (alongside `onRecoverableError`) so you can send errors to a reporting service from one place. See [[b4-error-reporting]].

**Hydration mismatch messages.** A hydration mismatch now produces one error with a diff of what the server sent versus what the client rendered, instead of several vague warnings. React also tolerates unexpected tags that browser extensions insert into `<head>` and `<body>`. See [[b4-hydration-mismatches]].

**Custom elements.** React 19 passes props to custom elements (web components) as properties when the element defines a matching property, and as attributes otherwise, which closes a long-standing gap in the Custom Elements Everywhere tests.

## Removed and deprecated APIs

React 19 removed APIs that had been deprecated for years. The **React 18.3** release (April 2024) is identical to 18.2 but adds warnings for every one of them, so the recommended upgrade path is: move to 18.3, fix all warnings, then move to 19.

| Removed in React 19 | Replacement |
|---|---|
| `ReactDOM.render`, `ReactDOM.hydrate` | `createRoot(el).render(...)`, `hydrateRoot(el, ...)` |
| `unmountComponentAtNode` | `root.unmount()` |
| `ReactDOM.findDOMNode` | A DOM ref |
| `propTypes` checks, `defaultProps` on function components | TypeScript; default parameters in destructuring |
| Legacy context (`contextTypes`, `getChildContext`) | `createContext` |
| String refs (`ref="input"`) | Callback refs or `useRef`/`createRef` |
| Module pattern factories, `React.createFactory` | JSX or `createElement` |
| `react-dom/test-utils` `act` | `act` exported from `react` |
| `react-test-renderer/shallow` | React Testing Library (or the `react-shallow-renderer` package) |
| UMD builds | ES modules, for example from esm.sh |

`defaultProps` is still supported for class components. `react-test-renderer` as a whole is deprecated. [[b4-legacy-modern-replacements]] walks through each migration with code.

One behaviour change is worth knowing because it affects tests: errors thrown during render are no longer re-thrown. Uncaught errors are reported to `window.reportError`, and errors caught by an Error Boundary go to `console.error`. Tests that relied on render errors propagating to the caller need updating.

## How it works internally

None of the new features required a new rendering engine. They are layered on machinery that already existed in React 18:

```mermaid title="How React 19 features sit on React 18 machinery"
flowchart TD
  A["Concurrent renderer and transitions (React 18)"] --> B["Async transitions = Actions"]
  B --> C["useActionState"]
  B --> D["useOptimistic"]
  B --> E["form action / formAction"]
  E --> F["useFormStatus"]
  G["Suspense (React 16.6+)"] --> H["use(promise)"]
  G --> I["Stylesheet precedence: suspend until CSS loads"]
  J["Fizz streaming server renderer"] --> K["Metadata hoisting to head"]
```

Transitions already had a "pending" state and could be interrupted. Allowing the callback to return a promise meant React just had to keep the transition pending until the promise settled. Optimistic state is a special kind of state that React discards when the surrounding transition ends. `use` throws the promise to the nearest Suspense boundary, the same mechanism `lazy` used. Stylesheet loading plugs into Suspense too: a boundary whose content needs a stylesheet is treated as not ready until the sheet has loaded.

React 19 also changed one Suspense detail: when a component suspends, React now commits the nearest fallback immediately instead of first trying to render the suspended component's siblings. It then "pre-warms" the siblings in the background. This shows fallbacks sooner; the initial 19.0 release candidate briefly skipped pre-warming entirely, which caused waterfalls for some data-fetching patterns, and pre-warming was restored before the stable release.

## What came after 19.0

React kept shipping in the 19.x line. **React 19.1** (March 2025) added Owner Stacks for debugging (where a component was rendered *from*, not only its parent chain) and improved Suspense in several places. **React 19.2** (October 2025) added `<Activity>` (hide part of the UI while keeping its state, with `mode="hidden"`/`"visible"`), `useEffectEvent` (read the latest props in an effect callback without making them dependencies), `cacheSignal` for Server Components, Performance Tracks in Chrome DevTools, and partial pre-rendering APIs. In October 2025 the **React Compiler 1.0** stable release shipped, and `eslint-plugin-react-hooks` version 6 began including its rules. This curriculum uses React 19 features throughout; where an API needs 19.1 or 19.2, the lesson says so.

## In real systems

**Frameworks adopted React 19 first.** Next.js App Router, React Router 7 (framework mode) and Waku run on React 19 and use Server Components, Server Functions and Actions heavily. A Next.js Server Function (marked `'use server'`) can be passed straight to `<form action>`, and the form works before the JavaScript bundle loads. See [[b4-server-actions]].

**Client-only apps benefit too.** A Vite single-page app gets Actions, `useOptimistic`, `use`, metadata tags and the compiler without any server. The only features that need a framework are Server Components and Server Functions.

**Libraries are simplifying.** Form libraries and head-management libraries can now delegate to React. Many teams drop `react-helmet` in favour of plain `<title>` tags, and replace small custom `useMutation`-style hooks with `useActionState`. Query libraries remain useful for caching server data.

**Upgrades are mostly mechanical.** The breaking changes are removals of long-deprecated APIs. Codemods (`npx codemod@latest react/19/migration-recipe`, and `types-react-codemod` for TypeScript types) handle most of them. The TypeScript changes are notable: `useRef` now requires an argument, `ref` callbacks must not return non-functions implicitly, and the global `JSX` namespace moved to `React.JSX`.

## Trade-offs and alternatives

The new primitives are deliberately small. `useActionState` gives you the last result, not a history or a cache. `useOptimistic` gives you a temporary value, not automatic rollback of a server cache. For an app with complex server state — pagination, background refetching, cache invalidation across screens — a query library is still the better tool, and it can be combined with Actions (call the library's mutation inside an action).

Actions also commit you to transition semantics. Updates inside a transition are non-urgent and can be interrupted, which is right for saving a form and wrong for a controlled text input. Typing into an `<input>` must stay an ordinary urgent `setState`. [[b4-async-actions]] covers this.

Finally, upgrading has a cost for codebases that still use class-era APIs: string refs, legacy context, `findDOMNode` or `propTypes`. Those must be rewritten before the upgrade.

## Common mistakes

**Thinking React 19 requires a server.** Only Server Components and Server Functions need a framework. Everything else in this lesson works in a client-only app.

**Forgetting to wrap updates after `await`.** Inside an async action, `setState` calls after an `await` are not part of the transition unless wrapped in another `startTransition`. They still run, but as urgent updates, which can show intermediate states (for example an optimistic item and the real item at the same time). Wrap them.

**Using an Action for every state change.** Actions are for mutations and slow work. Wrapping keystrokes in a transition makes the input lag behind typing, because transition updates yield to urgent work.

**Skipping 18.3.** Jumping straight from 18.2 to 19 turns warnings you never saw into runtime errors. Upgrade to 18.3 first and fix every warning in development.

**Assuming `<title>` replaces a framework's metadata API.** In frameworks such as Next.js, prefer the framework's metadata API: it can compute metadata on the server before rendering. Plain tags are ideal for client apps and simple cases.

## Interview perspective

**"What is new in React 19?"** A strong answer is organised by problem, not a list of names: async mutations (Actions, `useActionState`, `useOptimistic`), forms (`<form action>`, `useFormStatus`), reading resources (`use`), document head (metadata hoisting, stylesheet precedence, resource preloading), ergonomics (`ref` as a prop, Context as provider, ref cleanups), and removals. Mention that the compiler is a separate package that pairs with it.

**"How is an Action different from an event handler?"** An event handler runs synchronously in response to an event. An Action is a function run inside a transition: React tracks its pending state, it can be async, it composes with optimistic state, and it is the function type `<form action>` expects. Errors thrown in an Action passed to `startTransition` propagate to the nearest Error Boundary.

**"Why does React need `use` when we have `useContext`?"** Because hooks cannot be called conditionally, while `use` can. It also reads promises, which `useContext` cannot. Follow-up: `use` still must be called during render, inside a component or hook, not in an event handler.

**"How would you upgrade a large app?"** Upgrade to 18.3, enable StrictMode, fix warnings, run the codemods, update types, then upgrade to 19 and run tests, paying attention to tests that expected render errors to re-throw.

## Practice

1. Take a React 18 form that tracks `isSaving` and `error` manually. Rewrite it with `useActionState`, and list which state variables disappeared.
2. Write a component that renders `<title>{count} unread</title>` and updates when `count` changes. Confirm in the browser tab that the title follows the state, without any effect.
3. Find every `forwardRef` in a small project and rewrite one component to take `ref` as a prop. What must change in its TypeScript props type?
4. Explain, in two sentences, why `setState` after an `await` in an action needs its own `startTransition`.

```quiz
Q: Which statement about React 19 Actions is correct?
- [ ] They require a server framework because they run on the server
- [x] They are functions run inside a transition, and in React 19 that function may be async
- [ ] They replace event handlers for all state updates, including typing in inputs
- [ ] They cache server responses so repeated submissions are not sent
> An Action is a function that triggers a transition; React 19 allows it to be async and keeps the transition pending until it settles. Actions work in client-only apps (Server Functions are a separate feature), they are a poor fit for urgent updates like typing, and they do not cache anything.
```

```quiz
Q: What is the recommended first step when upgrading a React 18.2 app to React 19?
- [ ] Install React 19 and fix runtime errors as they appear
- [ ] Remove StrictMode to avoid double rendering during the upgrade
- [x] Upgrade to React 18.3, which warns about every API React 19 removes, and fix the warnings
- [ ] Rewrite all class components as function components
> React 18.3 is 18.2 plus deprecation warnings for exactly the APIs removed in 19, so fixing its warnings makes the jump safe. Class components are still supported in 19, and StrictMode helps find problems rather than causing them.
```

```quiz
Q: A component renders `<title>Inbox</title>` inside a `<div>`. What does React DOM 19 do?
- [ ] Renders a `<title>` element inside the `<div>`, which browsers ignore
- [ ] Throws an error because `<title>` is only valid in `<head>`
- [x] Places the `<title>` in the document `<head>`, during both server and client rendering
- [ ] Ignores it unless `react-helmet` is installed
> React 19 recognises `<title>`, `<meta>` and `<link>` and hoists them into `<head>`. No library is needed, and it works with both server rendering and client rendering.
```

## Quick revision {#quick-revision}

- React 19.0 stable: 5 Dec 2024. 19.1: Mar 2025 (Owner Stacks). 19.2: Oct 2025 (`<Activity>`, `useEffectEvent`). Compiler 1.0: Oct 2025.
- **Action** = function run in a transition; may be `async` in 19; `isPending` stays true across `await`.
- Updates after `await` inside an action need another `startTransition`.
- `useActionState(fn, init)` → `[state, action, isPending]`; `useOptimistic(value, update)` → temporary value during an action.
- `useFormStatus()` from `react-dom`: `pending`, `data`, `method`, `action` of the parent form.
- `use(promise | context)`: may be called conditionally; suspends on promises.
- `<form action={fn}>`: called with `FormData` in a transition; uncontrolled fields reset afterwards.
- `<title>`, `<meta>`, `<link>` hoisted to `<head>`; stylesheets with `precedence` ordered and de-duplicated; `preload`/`preinit`.
- `ref` is a prop; callback refs may return cleanup; `<Context value>` is a provider.
- Removed: `render`, `hydrate`, `findDOMNode`, `unmountComponentAtNode`, string refs, legacy context, `propTypes`, function-component `defaultProps`, test-utils `act`, UMD builds.
- Upgrade path: 18.3 → fix warnings → codemods → 19.

## Key takeaways {#key-takeaways}

- React 19 standardises the application patterns that React 18 left to each team: mutations, pending states, optimistic UI, forms, document head and resource loading.
- Actions are async transitions, and almost every new hook is built around them.
- `use` reads promises and context during render and, unlike hooks, can be called conditionally.
- Metadata and stylesheets can be declared next to the component that needs them; React places, orders and de-duplicates them.
- Small ergonomic changes, such as `ref` as a prop and `<Context value>`, remove boilerplate that existed for historical reasons.
- The upgrade is mainly about deleting long-deprecated APIs; React 18.3 and the codemods make it predictable.
