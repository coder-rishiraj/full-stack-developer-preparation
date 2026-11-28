---
summary: React is split into two packages - `react`, which knows about components, and `react-dom`, which puts them on a web page. You will learn why the split exists, how `createRoot` connects React to the DOM, what a root's lifecycle looks like, and how a typical React project is laid out from `index.html` to `App`.
difficulty: beginner
minutes: 35
objectives:
  - Explain what the `react` package and the `react-dom` renderer are each responsible for, and why they are separate
  - Mount, update and unmount a React app with `createRoot`, `root.render` and `root.unmount`
  - Choose between `createRoot` and `hydrateRoot` and explain what each expects to find in the container
  - Describe the files of a typical React project and the path from `index.html` to the `App` component
---

## Introduction

Every React app starts with two imports that look like they could be one:

```js
import { useState } from 'react';
import { createRoot } from 'react-dom/client';
```

Why two packages? Because React itself does not know what a web page is. The `react` package defines components, elements, hooks and the rules for when a component re-renders. A separate package, a **renderer**, turns that abstract tree into real output. `react-dom` is the renderer for browsers. React Native is a renderer for iOS and Android. Other renderers draw to a terminal (Ink), to 3D scenes (react-three-fiber), or to PDFs.

This lesson explains that split, then the one function every web app calls exactly once — `createRoot` — and finally how a real project's files connect so that `App` ends up on screen.

## Before you start

- **The component model**: components return descriptions of UI, and React updates the screen when state changes. See [[b4-component-model]].
- **ES modules** and `import`/`export`. See [[b1-modules]].
- **The DOM tree** and how a page's HTML becomes nodes. See [[b3-dom-tree-model]].

## The intuition

Think of a composer and an orchestra. The composer writes a score: which notes, in what order, how loud. The score is not sound. An orchestra reads it and produces sound; a piano arrangement of the same score produces different sound from the same notes. React (the `react` package) is the composer's notation and the logic for working out what changed between two versions of the score. The renderer is the orchestra: `react-dom` performs on DOM nodes, React Native performs on native views.

## React vs ReactDOM

### What `react` contains

The `react` package is platform-independent. It contains:

- Functions to create elements: `createElement`, and the JSX runtime `react/jsx-runtime` that compiled JSX calls ([[b4-jsx-transformation]]).
- Hooks: `useState`, `useEffect`, `useContext`, `useRef` and the rest.
- Component helpers: `Fragment`, `memo`, `lazy`, `Suspense`, `StrictMode`, `createContext`, and the `Component` base class.

None of these mention `document`, `div` or the browser. A component that only uses `react` can, in principle, be rendered by any renderer.

### What `react-dom` contains

`react-dom` connects React to the browser DOM. Its pieces live under separate entry points:

| Import | What it gives you |
|---|---|
| `react-dom/client` | `createRoot` and `hydrateRoot`, for running React in the browser |
| `react-dom/server` | `renderToString`, `renderToPipeableStream`, `renderToReadableStream` and others, for producing HTML on a server |
| `react-dom` | `createPortal` ([[b4-portals]]), `flushSync`, resource hints such as `preload` and `preconnect`, form hooks like `useFormStatus` |

`react-dom` is also where browser-specific behaviour lives: turning `className` into the `class` attribute, attaching one event listener at the root and dispatching React's synthetic events ([[b4-synthetic-events]]), and knowing which attributes are booleans.

### Why the split matters

The split is what makes the core reusable. The **reconciler** — the algorithm that compares the new element tree with the old one ([[b4-reconciliation]]) — is shared. Each renderer supplies a small set of "host" operations: create a node, append a child, set a property, remove a node. For `react-dom` these are DOM calls; for React Native they are calls into native view code.

For you, the practical consequences are:

- **Keep the versions equal.** `react` and `react-dom` must be the same version (both 19.2.x, for example). A mismatch fails at startup with an error about incompatible versions.
- **Host components belong to the renderer.** Lowercase JSX tags like `<div>` and `<input>` are **host components**: the renderer knows how to create them. `<div>` means something to `react-dom` and nothing to React Native, which uses `<View>` instead. Your own capitalised components work anywhere as long as they only render things the current renderer understands.
- **APIs have moved over time.** Before React 18 you started an app with `ReactDOM.render(<App />, container)`. React 18 introduced `createRoot` and React 19 removed `ReactDOM.render`, `ReactDOM.hydrate` and `unmountComponentAtNode`. Old tutorials using them will not run on React 19.

## createRoot and the application root {#b4-react-root}

A **root** is the connection point between React and one DOM element on the page. You create it with `createRoot(container)` from `react-dom/client`, then call `root.render(...)` to show a React tree inside that element. From then on, React owns everything inside the container.

### The minimal setup

```html title="index.html"
<!doctype html>
<html lang="en">
  <body>
    <div id="root"></div>
    <script type="module" src="/src/main.jsx"></script>
  </body>
</html>
```

```jsx title="src/main.jsx"
import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import App from './App.jsx';

const container = document.getElementById('root');
const root = createRoot(container);
root.render(
  <StrictMode>
    <App />
  </StrictMode>,
);
```

Step by step:

1. The browser loads `index.html` and finds an empty `<div id="root">`.
2. The module script runs. `createRoot(container)` creates React's internal structures for that element. Nothing visible changes yet.
3. `root.render(<App />)` tells React what to display. React calls `App`, then every component inside it, builds the DOM nodes and inserts them into the container.
4. From now on, state changes inside the tree update the DOM automatically. You never call `root.render` again for ordinary updates.

`StrictMode` renders nothing visible. In development it runs extra checks, such as calling components twice to expose impure rendering ([[b4-strict-mode]]). It has no effect in production builds.

### The root's lifecycle

A root has three operations. The script below runs them against a simulated DOM (jsdom) in Node, so it prints what the container holds after each step; in a browser the same calls behave the same way.

```jsx title="root-lifecycle.jsx"
import { JSDOM } from 'jsdom';
const dom = new JSDOM('<!doctype html><div id="root"><p>Loading…</p></div>');
globalThis.window = dom.window;
globalThis.document = dom.window.document;
globalThis.IS_REACT_ACT_ENVIRONMENT = true;

const { useState, act } = await import('react');
const { createRoot } = await import('react-dom/client');

function Counter({ label }) {
  const [count, setCount] = useState(0);
  return <button onClick={() => setCount((c) => c + 1)}>{label}: {count}</button>;
}

const container = document.getElementById('root');
const root = createRoot(container);
console.log('created:', container.innerHTML);

await act(() => root.render(<Counter label="Clicks" />));
console.log('rendered:', container.innerHTML);

const button = container.querySelector('button');
await act(() => button.dispatchEvent(new dom.window.MouseEvent('click', { bubbles: true })));
console.log('clicked:', container.innerHTML);

await act(() => root.render(<Counter label="Taps" />));
console.log('re-rendered:', container.innerHTML);
console.log('same button node:', button === container.querySelector('button'));

await act(() => root.unmount());
console.log('unmounted:', JSON.stringify(container.innerHTML));
```

```output
created: <p>Loading…</p>
rendered: <button>Clicks: 0</button>
clicked: <button>Clicks: 1</button>
re-rendered: <button>Taps: 1</button>
same button node: true
unmounted: ""
```

`act` (from `react`) is a testing helper that waits until React has finished processing an update; a real page does not need it. The output shows four facts worth remembering:

- **`createRoot` does not touch the container.** The placeholder `<p>Loading…</p>` stays until the first `render`, which replaces it. That makes a plain-HTML loading message a cheap way to show something before the JavaScript arrives.
- **Calling `root.render` again updates, it does not restart.** The second call passed new props to the same `Counter`. React reconciled the two trees, kept the component's state (count stays 1) and even kept the same `<button>` DOM node. Only the text changed.
- **`root.unmount()` tears everything down.** React runs cleanup for every component, removes its DOM nodes and leaves the container empty. After that, the root is dead: calling `root.render` on it throws `Cannot update an unmounted root.`
- **State changes do not need the root.** The click updated the screen through `setCount`, not through `root.render`.

### Rules and pitfalls

**Create each root once.** Calling `createRoot` a second time on the same container logs an error in development: React says the container "has already been passed to createRoot() before" and tells you to call `root.render()` on the existing root. Keep the root in a variable if you need it later.

**Let React own the container.** Do not change the container's contents with DOM calls while React manages it; React's record of what is there will be wrong and the next update can fail or produce a mixed-up page. If some non-React code must put nodes in the page, give it a separate element.

**One root per app is normal; several are allowed.** A fully React page has one root at the top. When adding React to an existing server-rendered site, you can create a root for each "island" — a comment widget here, a search box there. Each root is independent: they do not share state or context unless you connect them yourself. Many roots in one page is a sign to consider one root plus portals ([[b4-portals]]).

**Options.** `createRoot(container, options)` accepts, in React 19, `onUncaughtError` (errors not caught by an error boundary), `onCaughtError` (errors an error boundary caught, see [[b4-error-boundaries]]), `onRecoverableError` (errors React recovered from automatically), and `identifierPrefix` (a prefix for IDs generated by `useId`, needed when several roots share a page). Production apps commonly use the error callbacks to send errors to a monitoring service.

### createRoot vs hydrateRoot

When the server has already rendered the HTML for the page — with Next.js, React Router in framework mode, or your own `renderToString` server — the container is not empty. It holds markup React produced on the server. Throwing it away and building it again would waste work and make the page flash. For that case use `hydrateRoot`:

```jsx title="src/main.jsx (server-rendered app)"
import { hydrateRoot } from 'react-dom/client';
import App from './App.jsx';

// The container already holds HTML from renderToString(<App />) on the server.
hydrateRoot(document.getElementById('root'), <App />);
```

**Hydration** means React walks the existing DOM, matches it against what `App` would render, and attaches event handlers and state to the nodes already there instead of creating new ones. The client must render exactly what the server sent; differences cause **hydration mismatch** errors ([[b4-hydration-mismatches]]). Note the different call shape: `hydrateRoot` takes the tree as its second argument rather than through a later `render` call.

| | `createRoot` | `hydrateRoot` |
|---|---|---|
| Container starts as | Empty, or a placeholder React will replace | Server-rendered HTML for the same tree |
| First render | Builds all DOM nodes | Reuses existing nodes and attaches handlers |
| Tree passed | Later, via `root.render(tree)` | Immediately, as the second argument |
| Used by | Client-only apps (Vite, plain SPAs) | Server-rendered apps (Next.js, Remix, custom SSR) |

[[b4-hydration]] covers hydration in depth.

## React application structure {#b4-react-app-structure}

**React application structure** means how the files of a React project are organised and how they connect: which file the browser loads first, where the root is created, where `App` lives, and how components, styles and assets are grouped. React does not enforce any structure, so this is convention, but the start of the chain is almost always the same.

### A typical Vite project

Most new client-side React projects are created with Vite (`npm create vite@latest`, choosing the React template), which produces roughly this:

```text
my-app/
├── index.html          # the page the browser loads; contains <div id="root">
├── package.json        # dependencies (react, react-dom) and scripts (dev, build)
├── vite.config.js      # build tool config, including the React plugin
├── public/             # files copied as-is (favicon, robots.txt)
└── src/
    ├── main.jsx        # entry point: createRoot(...).render(<App />)
    ├── App.jsx         # the top component of your own tree
    ├── App.css
    └── assets/         # images and other files imported from code
```

The startup path is a chain, each link pointing at the next:

```mermaid title="From index.html to your components"
flowchart LR
  A["index.html"] -->|"script type=module"| B["src/main.jsx"]
  B -->|"createRoot + render"| C["App.jsx"]
  C --> D["Layout, pages, features"]
  D --> E["shared components"]
```

- **`index.html`** is plain HTML. It holds the container element and a `<script type="module">` pointing at the entry file. In development Vite serves the source files and transforms JSX on request; in a production build (`npm run build`) it bundles everything into a few optimised files in `dist/` and rewrites the script tag.
- **`main.jsx`** is the **entry point**. It should stay tiny: import global CSS, create the root, render `App` wrapped in app-wide providers (`StrictMode`, a router, a data-fetching client, a theme context).
- **`App.jsx`** is the top of *your* tree. It usually sets up the page layout and routes. It is an ordinary component; the name `App` is a convention, not a requirement.

Frameworks change the top of the chain. In Next.js you do not write `main.jsx` or call `createRoot` at all; the framework creates the root and hydrates it, and your entry is a `layout` and `page` file per route. Everything below `App` looks the same.

### Organising `src/` as it grows

For a small app, a flat `components/` folder is fine. As it grows, two approaches dominate:

- **By type**: `components/`, `hooks/`, `pages/`, `utils/`, `services/`. Easy to start with; but one feature's code ends up spread over five folders.
- **By feature**: `features/cart/` holds `CartPage.jsx`, `CartItem.jsx`, `useCart.js`, `cart.api.js` and their tests; `shared/` (or `components/ui/`) holds generic pieces like `Button` and `Modal`. Changes to a feature stay in one folder, and deleting a feature means deleting a folder.

Larger codebases usually move to feature folders, often with a rule that features import from `shared/` but not from each other. A few conventions hold in either style: one component per file, named the same as the file (`CartItem.jsx` exports `CartItem`); tests and styles next to the component they belong to; and a component's file name capitalised to match the JSX rule that components start with a capital letter.

## Worked example: adding React to an existing page

A content site rendered by a backend wants an interactive "like" button inside an article. The page is not a React app, so we create a small root for just that widget.

```html title="article.html (excerpt)"
<article>
  <h1>Why roots matter</h1>
  <p>Server-rendered text that React never touches…</p>
  <div id="like-widget" data-article-id="42"></div>
</article>
<script type="module" src="/like-widget.jsx"></script>
```

```jsx title="like-widget.jsx"
import { useState } from 'react';
import { createRoot } from 'react-dom/client';

function LikeButton({ articleId }) {
  const [liked, setLiked] = useState(false);
  return (
    <button onClick={() => setLiked(!liked)}>
      {liked ? 'Liked' : 'Like'} article {articleId}
    </button>
  );
}

const container = document.getElementById('like-widget');
if (container) {
  createRoot(container).render(<LikeButton articleId={container.dataset.articleId} />);
}
```

React owns only `#like-widget`; the article text stays server-rendered HTML. The `if (container)` guard matters: on pages without the widget, `getElementById` returns `null`, and `createRoot(null)` throws `Target container is not a DOM element.`

## Common mistakes

- **Using `ReactDOM.render` from an old tutorial.** It was removed in React 19. Use `createRoot(container).render(tree)`.
- **Calling `createRoot` inside a component or on every update.** Create the root once at startup; updates come from state, or from calling `render` on the existing root.
- **Running the entry script before the container exists.** A classic `<script>` in `<head>` runs before `<body>` is parsed, so `getElementById` returns `null`. Module scripts are deferred by default, which is why the Vite template works ([[b3-script-module]]).
- **Mismatched `react` and `react-dom` versions** after upgrading only one. Upgrade them together.
- **Using `createRoot` on server-rendered HTML.** It discards the server markup and rebuilds it. Use `hydrateRoot`.
- **Editing the container with DOM calls** while React manages it. Give non-React code its own element.

## Interview perspective

**"Why are React and ReactDOM separate packages?"** The core (components, hooks, reconciler logic) is platform-independent; renderers implement host operations for a platform. That is how React Native and `react-dom` share the same component model. Mention that host components like `div` belong to the renderer.

**"What does `createRoot` do, and how is it different from `ReactDOM.render`?"** It creates a root object for a container; `root.render` displays a tree and `root.unmount` removes it. It enabled React 18's concurrent features (automatic batching, transitions). `ReactDOM.render` was the legacy API and is gone in React 19.

**Follow-up: "When would you use `hydrateRoot`?"** When the server already produced the HTML; React attaches to existing nodes instead of re-creating them, and the client output must match.

**Follow-up: "Can a page have two roots?"** Yes — common for widgets in non-React pages — but they are independent trees with separate state and context.

```quiz
Q: An app calls `root.render(<Counter label="Taps" />)` on a root that is already showing `<Counter label="Clicks" />` with a count of 1. What happens?
- [ ] React unmounts the old Counter and mounts a new one with count 0
- [x] React updates the existing Counter with the new props; its count stays 1 and the DOM button is reused
- [ ] React throws, because a root can only be rendered once
- [ ] React appends a second button to the container
> A repeated `render` on the same root is reconciled like any other update. Same component type at the same position means the instance, its state and its DOM node are kept; only the changed text is updated. Calling `createRoot` twice on the container is the mistake, not calling `render` twice.
```

```quiz
Q: Which statement about `react` and `react-dom` is correct?
- [ ] `react` contains `createRoot`, and `react-dom` contains the hooks
- [ ] `react-dom` is only needed for server rendering
- [x] `react` defines components, elements and hooks without any knowledge of the DOM; `react-dom` renders them into the browser DOM or to HTML on a server
- [ ] They can safely be on different major versions
> Hooks and elements live in the platform-independent core. `react-dom/client` provides `createRoot` and `hydrateRoot`, and `react-dom/server` produces HTML. The two packages must be on the same version.
```

## Practice

1. Create a Vite React project, open `main.jsx`, and remove `StrictMode`. Add a `console.log` in `App` and compare how many times it logs in development with and without `StrictMode`.
2. Put `<p>Loading…</p>` inside `#root` in `index.html`. Throttle the network in DevTools and watch it get replaced when `render` runs.
3. Write a page with two independent roots, each showing a counter. Explain why clicking one does not affect the other, and what you would need to share a value between them.
4. Sketch a feature-folder structure for an app with login, product listing, cart and checkout. Decide which components go in `shared/`.

## Quick revision {#quick-revision}

- `react`: components, elements, hooks, `Fragment`, `StrictMode` — no DOM knowledge. `react-dom`: the browser renderer; `react-dom/client` for `createRoot`/`hydrateRoot`, `react-dom/server` for HTML, `react-dom` for portals and `flushSync`.
- The reconciler is shared; renderers supply host operations. Lowercase JSX tags are host components of the current renderer.
- Keep `react` and `react-dom` versions identical.
- `createRoot(container)` once; `root.render(tree)` shows or updates; `root.unmount()` removes everything; a dead root throws on render.
- First `render` replaces the container's existing content; repeated `render` reconciles and keeps state.
- `hydrateRoot(container, tree)` attaches to server-rendered HTML; output must match.
- React 19 removed `ReactDOM.render`, `hydrate`, `unmountComponentAtNode`.
- Typical chain: `index.html` → `main.jsx` (root, providers) → `App.jsx` → feature and shared components. Organise by feature as apps grow.

## Key takeaways {#key-takeaways}

- React's core describes UI; a renderer such as `react-dom` turns the description into DOM nodes. That split lets one component model target web, mobile and more.
- A root is React's attachment point to one DOM element; create it once and let React own everything inside it.
- Calling `render` again on a root is an update, not a restart — reconciliation keeps matching components and their state.
- Use `hydrateRoot` when the HTML already came from the server, `createRoot` otherwise.
- A React project is a chain from `index.html` to an entry file that creates the root, to `App` and the component tree; keep the entry tiny and group code by feature as it grows.
