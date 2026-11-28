---
summary: React DevTools shows your app as React sees it — a tree of components with their props, state, hooks and owners — and lets you edit that state live, highlight renders and record performance. You will learn what each panel shows, how it gets that information, and a practical debugging workflow.
difficulty: beginner
minutes: 30
objectives:
  - Inspect a component's props, state, hooks and owner chain in the Components panel
  - Edit props and state live and use the Suspense and error-boundary toggles to test UI states
  - Use "Highlight updates" and the console helper `$r` to investigate rendering behaviour
  - Explain how DevTools connects to React and why some information is missing in production builds
  - Choose between React DevTools, the browser's own DevTools and the standalone app for a given problem
---

## Introduction

The browser's Elements panel shows the DOM: `div`, `button`, `ul`. It does not show that the `ul` was produced by a `ProductList` component, which received `filters` as a prop from `SearchPage`, which holds `query` in state. When a React bug appears — the wrong item is highlighted, a form keeps a stale value, a component renders far too often — the question you need to answer is about *components*, and the DOM cannot answer it.

**React DevTools** is a browser extension (for Chrome, Firefox and Edge) and a standalone app that shows the React tree instead of the DOM tree. It adds two panels to the browser's developer tools: **Components**, for inspecting and editing the tree, and **Profiler**, for measuring rendering performance. This lesson covers the Components panel, the settings that support performance work, and how DevTools works. The Profiler has its own lesson, [[b4-profiler]], which builds directly on this one.

This lesson describes the extension's behaviour from React's documentation and the DevTools source; the browser UI was not run while writing it. Button placement changes between DevTools versions, so look for the features by name.

## Before you start

- **Components, props and state** — what each is and how data flows down. See [[b4-component-model]], [[b4-props]] and [[b4-state]].
- **Hooks** — that each hook call occupies a position in a list. See [[b4-hooks-model]].
- **Browser DevTools basics** — opening developer tools and using the console. See [[b3-perf-devtools]].
- **Why components re-render** — helpful for the highlighting section. See [[b4-why-rerenders]].

## The intuition

Think of the DOM as the finished building and the React tree as the architect's plans with every decision annotated. Looking at a wall tells you it exists; the plans tell you which room it belongs to, who specified it and why it is that height. React DevTools opens the plans. Every node in its tree is a component instance, and selecting one shows the inputs that produced it (props), the memory it carries between renders (state and hooks), and the chain of components that created it (owners).

## Installing and opening

Install the "React Developer Tools" extension from your browser's extension store. On a page that uses React, the extension icon becomes coloured; its colour also tells you the build: a development build and a production build are shown differently, and pages using an old or unrecognised renderer show a warning. Open the browser developer tools and you will find two new tabs, **Components** and **Profiler** (prefixed with a React icon).

For environments where an extension cannot run — React Native, Safari, an embedded webview, or a page inside an iframe the extension cannot reach — install the standalone app with `npm install -g react-devtools` and run `react-devtools`. It prints a `<script>` tag to add to your page before React loads; the page then connects to the app over a WebSocket.

## The Components panel

The left side shows the component tree. By default **host components** (DOM elements such as `div`) are hidden, so you see only your own components and those from libraries. Each node shows the component's name and **badges** for wrappers: `Memo` for components wrapped with `React.memo`, `ForwardRef`, `Context.Provider` and so on. Components optimised by [[b4-react-compiler-performance|React Compiler]] show a compiler badge ("Memo ✨") in recent DevTools versions, which is the quickest way to confirm the compiler actually processed a component.

Selecting a component fills the right side with four kinds of information.

**Props.** Every prop and its current value. Objects and arrays expand. Functions show their names. This answers "what did the parent actually pass?" — often the root cause of a bug, such as a `userId` that is a string where a number was expected.

**Hooks.** Each hook in call order, labelled by type: `State`, `Reducer`, `Ref`, `Memo`, `Callback`, `Effect`, `Context` and so on. Custom hooks appear as named groups containing their inner hooks, so a `useCart()` hook shows as `Cart` with its own `State` and `Effect` entries inside. A custom hook can add a readable label with [[b4-usedebugvalue|`useDebugValue`]]. The setting "Parse hook names" (a magnifier button) maps each hook to the variable name in your source, such as `State: count`; it needs source maps and costs some time on large files.

**Rendered by.** The **owner** chain: which component created this element, and which created that one, up to the root. The owner is not always the DOM parent. In `<Layout><Sidebar /></Layout>`, `Sidebar`'s DOM parent is inside `Layout`, but its owner is whichever component wrote that JSX. When you need to know "where do these props come from?", follow the owners, not the tree indentation.

**Source.** The file and line where the component is defined, when source information is available. A button opens it in the browser's Sources panel.

### Editing live

Props, state and many hook values are editable in place: click a value, type a new one, press Enter, and the component re-renders with it. This is the fastest way to test edge cases such as an empty list, a 200-character name or an error flag, without changing code or the backend. Edits are temporary; the next real update can overwrite them, and a reload discards them.

Two toggles test states that are otherwise hard to reach. Selecting a component inside a [[b4-suspense|`Suspense`]] boundary offers a button to **suspend** it, showing the fallback so you can check the loading UI. Selecting a component under an [[b4-error-boundaries|error boundary]] offers a button to **force an error state**, rendering the boundary's fallback.

### Finding components

The search box filters by component name and supports regular expressions. The picker button (an arrow icon) lets you click an element on the page to select the component that rendered it. In the other direction, the "eye" button scrolls the page to the selected component's DOM, and hovering a component in the tree highlights its DOM area on the page. Component filters in the settings let you hide components by name, type or file location, which helps in apps where library wrappers bury your own components.

### The console helper `$r`

After you select a component, the browser console exposes it as `$r`. For a class component this is the instance, so `$r.state` and `$r.props` work. For a function component there is no instance; `$r` gives access to its props and hooks data rather than an object you can call methods on. For DOM elements, the browser's own `$0` refers to the element selected in the Elements panel. Treat `$r` as a read-only convenience for inspecting values.

## Settings that matter for performance

Open the gear icon in either panel. Three settings are worth knowing.

- **Highlight updates when components render** (General tab). DevTools draws a coloured outline around each component as it renders. Use it as a first look: type into an input and watch how much of the page flashes. A whole-page flash on each keystroke suggests state that lives too high, as [[b4-unnecessary-renders]] explains. Outlines show renders, not DOM changes, so a component can flash without anything on screen changing.
- **Record why each component rendered while profiling** (Profiler tab). Makes the Profiler report the reason for each render — parent rendered, props changed, hooks changed or context changed.
- **Hide logs during second render in Strict Mode** (Debugging tab). In development, [[b4-strict-mode]] calls each component twice to surface impure rendering. DevTools dims the second call's console output by default; this setting hides it entirely.

## How it works internally

React itself contains no DevTools user interface. Instead, when React loads, it looks for a global object, `__REACT_DEVTOOLS_GLOBAL_HOOK__`, which the extension injects into the page before any page script runs. React registers each renderer (such as `react-dom`) with that hook and, after every commit, calls it with the root of the fiber tree. A component called the **backend** runs inside the page, walks the [[b4-fiber|fiber]] tree, and sends a compact description of changes to the **frontend** — the panels you see — which runs in the extension's own context. The two communicate through message passing; in the standalone app the bridge is a WebSocket.

Two consequences follow. First, DevTools must be loaded before React initialises: if React loads first and finds no hook, the page will not connect until it is reloaded. Second, DevTools sees only what React keeps at runtime. In **production builds** component names are often minified (`t`, `Yn`) unless your bundler preserves function names, source locations are unavailable, and profiling timing data is not collected at all, because the production build strips that instrumentation. That is why the Profiler is used on development or special profiling builds, as [[b4-profiler]] describes.

The backend also adds a small cost to each commit while DevTools is open, and more when highlighting or profiling is on. Measure with DevTools closed when absolute timings matter, or use the browser's Performance panel.

```mermaid title="How DevTools sees your app"
flowchart LR
  A["react-dom commits"] --> B["__REACT_DEVTOOLS_GLOBAL_HOOK__"]
  B --> C["Backend in page: walks fiber tree"]
  C -->|"messages"| D["Frontend: Components and Profiler panels"]
```

## A worked debugging session

Consider a cart page where the "Total" sometimes shows the previous total after an item is removed. Here is a short code version of the problem.

```jsx title="StaleTotal.jsx"
import { useState } from 'react';

function Total({ items }) {
  // Bug: total is copied into state once, so later prop changes are ignored.
  const [total] = useState(() => items.reduce((sum, i) => sum + i.price, 0));
  return <p>Total: {total}</p>;
}

function App() {
  const [items, setItems] = useState([
    { id: 1, name: 'Book', price: 12 },
    { id: 2, name: 'Pen', price: 3 },
  ]);
  return (
    <>
      <button onClick={() => setItems(items.slice(1))}>Remove first</button>
      <ul>{items.map(i => <li key={i.id}>{i.name}</li>)}</ul>
      <Total items={items} />
    </>
  );
}
```

Click "Remove first": the list shows only "Pen", but the page still says `Total: 15`. In DevTools, select `Total`. Its props show `items` with one element, so the parent passed the right data. Its hooks show `State: 15`. The mismatch between a correct prop and a stale state points straight at the cause: state initialised from props is not updated when props change. The fix is to compute the value during render (`const total = items.reduce(...)`), as [[b4-derived-state]] explains. Without DevTools, the same diagnosis means adding logs to several components.

The general method is: select the component showing wrong output, check its props (is the input wrong?), then its state and hooks (is the memory wrong?), then follow "Rendered by" upward to find where a wrong value entered.

## React DevTools versus the browser's DevTools

React DevTools answers questions about components. The browser's own tools answer questions about the platform: the Elements panel for the DOM and CSS, Network for requests and chunk loading, and the **Performance** panel for everything the main thread did — JavaScript, style, layout, paint and garbage collection. Starting with React 19.2, React also adds custom tracks ("Scheduler" and "Components") to the Chrome Performance panel in development and profiling builds, so React's work appears on the same timeline as layout and paint. Use React DevTools to find *which component* is wrong or slow; use the Performance panel to find out whether the time goes to React rendering or to the browser's layout and paint.

| Question | Tool |
|---|---|
| Which component rendered this element and with what props? | React DevTools Components |
| Why did this component render, and how long did it take? | React DevTools Profiler |
| Is the frame slow because of layout or paint? | Browser Performance panel |
| When was this lazy chunk requested? | Browser Network panel |

## Common mistakes

- **Reading indentation as ownership.** The tree shows where components are placed; "Rendered by" shows who created them. Props come from the owner.
- **Trusting live edits as a fix.** Editing state in DevTools proves a hypothesis; the code still needs changing.
- **Judging performance from highlight flashes.** A flash shows a render, not its cost. Use the Profiler for durations.
- **Opening DevTools after load and seeing nothing.** If the page loaded before the extension was ready, reload it.
- **Expecting names in production.** Minified builds show short names unless the bundler keeps function names; debug on a development build.

## Interview perspective

Interviewers ask how you would debug a component showing wrong data, or how you would investigate a slow page. A good answer walks the Components panel method — props, then state and hooks, then owners — and then moves to the Profiler and the browser Performance panel for speed. Mentioning that DevTools connects through a global hook that React calls on each commit, and that production builds strip profiling, shows you understand why the tool behaves as it does.

```quiz
Q: In `<Layout><Sidebar /></Layout>` written inside `App`, which component is `Sidebar`'s owner as shown in "Rendered by"?
- [ ] `Layout`, because `Sidebar` appears inside it in the tree
- [x] `App`, because `App`'s JSX created the `Sidebar` element
- [ ] The root, because owners are always the top component
- [ ] None — owners are shown only for class components
> The owner is the component whose render created the element. `Layout` only places the `children` it received; it did not create them. This is also why `Sidebar` does not re-render when `Layout`'s own state changes.
```

## Practice

1. Open any React app you have built, select a component with state, and change that state from DevTools. Then find a prop's origin by following "Rendered by".
2. Add a `useDebugValue` label to a custom hook and confirm it appears in the hooks list.
3. Turn on "Highlight updates" and type into an input on your app. Write down which components flash, then compare with what you expected from [[b4-why-rerenders]].

## Quick revision {#quick-revision}

- Two panels: **Components** (tree, props, hooks, owners, source, live edits) and **Profiler** (render timing).
- Host DOM elements hidden by default; badges mark `Memo`, `ForwardRef`, compiler-optimised components.
- Hooks shown in call order; custom hooks grouped; "Parse hook names" uses source maps; `useDebugValue` adds labels.
- "Rendered by" = owner chain (who created the element), not DOM parent.
- Toggles: suspend a `Suspense` boundary; force an error boundary's fallback.
- `$r` in console = selected component; `$0` = selected DOM element.
- Settings: Highlight updates, Record why each component rendered, Hide Strict Mode second-render logs.
- Internals: extension injects `__REACT_DEVTOOLS_GLOBAL_HOOK__`; React reports each commit; backend in page, frontend in extension.
- Production builds: minified names, no profiling data. Standalone `react-devtools` for React Native, Safari, iframes.
- React 19.2+: Chrome Performance panel gets React tracks.

## Key takeaways {#key-takeaways}

- React DevTools shows the component tree React maintains, which the DOM cannot show.
- Debug wrong output by checking props, then state and hooks, then the owner chain.
- Live editing and the Suspense and error toggles let you test states without changing code.
- Highlighting shows that a component rendered; only the Profiler shows how long it took.
- DevTools depends on a hook React calls after each commit, so it must load before React and sees less in production builds.
