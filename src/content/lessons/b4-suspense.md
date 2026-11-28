---
summary: Suspense lets a part of the React tree say "I am not ready yet" so that React shows a fallback for that region instead of making every component track its own loading flag. You will learn what suspending means, how boundaries and fallbacks are chosen, how nesting shapes the reveal order, and how Suspense works with React.lazy and with data through use() and Suspense-aware libraries.
difficulty: intermediate
minutes: 55
objectives:
  - Explain what it means for a component to suspend and how React picks the nearest Suspense boundary
  - Design boundary placement and fallbacks that match the page layout and avoid spinner flashes
  - Trace the reveal order of nested and sibling Suspense boundaries, including what happens on later updates
  - Implement code splitting with React.lazy and Suspense, and data reading with use() and a cached promise
  - Distinguish Suspense from error boundaries and from a data-fetching library
---

## Introduction

Think of a product page with a header, a product description, a reviews list and a "people also bought" carousel. Each part needs something that is not available the moment the page starts rendering: a JavaScript chunk that has not been downloaded, or data that has not come back from the server.

The traditional way to handle this is a boolean per component: `const [isLoading, setIsLoading] = useState(true)`, an effect that fetches, and an `if (isLoading) return <Spinner />` at the top. It works, but it spreads loading logic into every component, gives the page four unrelated spinners that pop in and out in random order, and tends to create **waterfalls**: a child cannot start fetching until its parent has finished loading and rendered it.

**Suspense** is React's built-in way to coordinate this. A component that cannot render yet **suspends**, and React shows the `fallback` of the nearest `<Suspense>` component above it. When whatever it was waiting for is ready, React renders the real content in place of the fallback. The loading UI becomes a property of the *tree layout* — "this region shows this skeleton until everything in it is ready" — rather than something every component reimplements.

```tsx
<Suspense fallback={<ReviewsSkeleton />}>
  <Reviews productId={id} />
</Suspense>
```

Suspense matters well beyond one component. It is what makes `React.lazy` code splitting work, what the React 19 `use()` hook relies on to read promises, what libraries such as TanStack Query and Relay plug into, and what streaming server rendering and React Server Components use to send a page in pieces. This lesson teaches the mechanism and the five concepts that hang off it: boundaries, fallbacks, nesting, lazy loading and data.

## Before you start

- **Promises** — suspending is always about waiting for a promise to settle. See [[b1-promises]] and [[b1-promise-states]].
- **Render and commit phases** — Suspense happens during rendering, before anything is committed to the DOM. See [[b4-render-phase]] and [[b4-commit-phase]].
- **Error boundaries** — Suspense handles *waiting*; error boundaries handle *failure*. You will pair them constantly. See [[b4-error-boundaries]].
- **Fetching in effects** — the pattern Suspense improves on, and its pitfalls. See [[b4-fetching-in-effects]].
- **Transitions** — useful for understanding how Suspense behaves on updates. See [[b4-transitions]] (introduced briefly here).

## The intuition

Picture a restaurant kitchen sending a set menu to a table. The waiter does not wait until every dish is ready before serving anything, and does not serve half a plate either. Each course is a unit: when the soup is ready, the soup goes out; while the main course is cooking, the table sees an empty place setting. A Suspense boundary is a course: a unit of UI that appears whole, with a placeholder until then.

The analogy stops working in one place. A kitchen cooks each dish once. React may **render a suspended component several times**: it tries, discovers the component is waiting, shows the fallback, and *retries the render from scratch* when the promise settles. Nothing is resumed halfway through a function. That is why everything a suspending component reads must be cached outside the component — a new promise created on every render would never be "the one that finished".

## What suspending means

A component **suspends** when it cannot produce its output yet because something it reads is pending. In React 19 there are three supported ways this happens in client code:

| Source | What it waits for |
|---|---|
| `React.lazy(() => import('./Chart'))` | The JavaScript chunk containing the component |
| `use(promise)` (React 19) | A promise, typically cached by a framework or library |
| A Suspense-enabled data library (Relay, TanStack Query's `useSuspenseQuery`, framework loaders) | That library's cache entry |

On the server, an `async` Server Component that awaits data also suspends the nearest boundary during streaming.

Under the hood, older React versions implemented suspending by having the component **throw a promise**; React caught it the way it catches errors, walked up to the nearest boundary and subscribed to the promise. React 19 still uses an internal throw-like mechanism inside `use`, but the throw is an implementation detail. You should never write `throw somePromise` in application code; the supported entry points are `lazy`, `use`, and libraries built on them. React's documentation is explicit that suspending on data without one of those is not supported.

When a component suspends, React:

1. Stops rendering that component (its output is discarded).
2. Walks up the tree to the closest `<Suspense>` ancestor.
3. Renders that boundary's `fallback` in place of the boundary's *whole* children.
4. Subscribes to the pending promise. When it settles, React retries rendering the boundary's children.
5. If the retry succeeds, the real content replaces the fallback in one commit. If the promise rejected, the error is thrown to the nearest error boundary instead.

## Suspense Boundaries {#b4-suspense-boundaries}

A **Suspense boundary** is a `<Suspense>` element in the tree. It defines a region that is shown or hidden *as a unit*: while anything inside it is suspended, the entire region is replaced by its fallback; when everything inside is ready, the entire region appears at once. It is the loading-state equivalent of an error boundary, which defines a region that fails as a unit.

```tsx title="ProductPage.tsx"
import { Suspense } from 'react';

export function ProductPage({ id }: { id: string }) {
  return (
    <>
      <Header />
      <ProductDetails id={id} />
      <Suspense fallback={<ReviewsSkeleton />}>
        <ReviewSummary id={id} />
        <ReviewList id={id} />
      </Suspense>
    </>
  );
}
```

`ReviewSummary` and `ReviewList` are inside the same boundary, so if either suspends, both are hidden behind one `ReviewsSkeleton`; they appear together when both are ready. That is usually what you want for things that belong together visually: a review score shown without the reviews it summarises looks broken.

### How React finds the boundary

React walks *up the component tree* from the suspended component and stops at the first `<Suspense>` it meets. Two consequences follow.

First, components **outside** the boundary are not affected. `Header` and `ProductDetails` above render normally even while the reviews are loading. But if `ProductDetails` itself suspended, the nearest boundary would be whatever wraps the whole page (a layout boundary, or a framework's route-level boundary), and the whole page would show that fallback.

Second, if there is **no boundary at all** above a component that suspends during the first render, React 19 does not throw an error — it simply does not commit anything for that root until the data is ready. Running this with `react-dom/client` 19.2 in a simulated DOM (jsdom) shows the effect: the container keeps its old content until the lazy chunk arrives.

```js title="no-boundary.mjs"
// Run with Node 22 and jsdom; shows the DOM text before and after a lazy load.
import { JSDOM } from 'jsdom';
const dom = new JSDOM('<div id="root">old</div>');
globalThis.window = dom.window;
globalThis.document = dom.window.document;
const { createElement: h, lazy } = await import('react');
const { createRoot } = await import('react-dom/client');

const wait = (ms) => new Promise((r) => setTimeout(r, ms));
const Chart = lazy(() => wait(100).then(() => ({ default: () => h('p', null, 'chart') })));

const el = document.getElementById('root');
createRoot(el).render(h('div', null, h('h1', null, 'Title'), h(Chart)));
await wait(20);
console.log('20ms:', JSON.stringify(el.textContent));
await wait(200);
console.log('220ms:', JSON.stringify(el.textContent));
```

```output
20ms: "old"
220ms: "Titlechart"
```

Even the `Title` heading, which did not need to wait, is held back. Without a boundary, the whole root is one big unit. (In a browser the "old" content would be an empty page or your server-rendered HTML.)

### Placement: too high, too low, just right

Boundary placement is a design decision, not a technical one. Ask: **what parts of the page should appear together?**

- **Too high** — one `<Suspense>` around the whole app means the slowest widget decides when the user sees anything. A slow recommendations API blanks the entire product page.
- **Too low** — a boundary around every small component produces a "popcorn" page: dozens of spinners appearing and disappearing independently, and layout jumping as each one resolves.
- **Just right** — boundaries around regions a designer would draw as separate cards: the main content, the sidebar, the comments section. Inside a region, items wait for each other.

A useful heuristic is to put boundaries where you would put **skeletons in a design mock**, and to put critical content (what the user came for) either outside any boundary or in the highest one, so it is never hidden behind secondary content.

### Boundaries during updates

Everything above describes the first time a boundary's content loads. Later updates are different. Suppose the reviews have loaded and the user switches to another product. If `ReviewList` suspends again for the new id, should React replace the visible reviews with the skeleton?

React's answer depends on how the update was scheduled. For an ordinary (urgent) `setState`, it does show the fallback again, because otherwise the screen would show reviews for the wrong product. If the update is wrapped in `startTransition` (or comes from a router that uses transitions), React instead **keeps the old content on screen** and renders the new content in the background, committing it only when ready. This is covered in [[b4-transitions]] and demonstrated in the worked example below. The rule to remember: **transitions never hide content that is already visible** behind a fallback; they only allow fallbacks for boundaries that are newly appearing.

A related tool: giving a boundary's subtree a different `key` (for example `key={productId}`) tells React it is a new boundary, so it *will* show the fallback, even inside a transition. Use that when showing stale data for a different entity would be misleading.

## Fallback UI {#b4-suspense-fallback}

The **fallback** is the React element a Suspense boundary shows while its children are suspended. It can be anything renderable: `null`, a spinner, a skeleton that mimics the final layout, or a short message. It is a placeholder for the region, so it should look like the region.

```tsx
<Suspense fallback={<CommentsSkeleton rows={3} />}>
  <Comments postId={postId} />
</Suspense>
```

### What makes a good fallback

**Match the final layout.** A skeleton with the same height and rough shape as the content prevents **layout shift** — content jumping as it loads, measured by the Cumulative Layout Shift (CLS) web vital. A 20-pixel spinner that becomes a 600-pixel list pushes everything below it down.

**Keep it lightweight.** The fallback is shown precisely because something is not ready. A fallback that itself suspends (for example, a lazy-loaded skeleton component) would make React look for a boundary *above* this one. Fallbacks should be plain, already-loaded components with no data dependencies.

**Say what is loading when it helps.** A skeleton is enough for content-shaped regions. For an action the user started ("Generating report..."), a sentence is clearer.

**Consider `null`.** For small, non-essential pieces (an avatar badge, a "trending" chip), rendering nothing until ready is often better than a placeholder that draws attention.

### Fallback state is not preserved

When a boundary switches to its fallback, React **hides** the children that had already been shown rather than destroying them: on later suspensions of already-visible content, React keeps the existing DOM but hides it with `display: none` and cleans up their layout effects, then shows it again later. On the first load, though, the children never mounted, so there is no state to keep. Do not rely on anything inside a suspended subtree having run: effects of components inside a suspended boundary do not run until the boundary's content is committed.

### Timing and flashes

Two timing details explain behaviour that surprises people. First, React does not flash a fallback for content that resolves almost instantly *during a transition*, because transitions keep the old UI. Second, React 19 deliberately **throttles reveals**: when content in nested boundaries resolves at slightly different times, React may wait a short moment (around 300 ms in the current implementation) so that boundaries finishing close together appear together rather than one after another. In a test run of the worked example below, a chunk that loaded in 50 ms was still behind its fallback at 130 ms. Treat this as an implementation detail that may change; do not write code that depends on exact reveal timing.

If a spinner flashing for a few hundred milliseconds bothers you on fast connections, the fix is a transition or a delayed fallback inside the fallback component (start invisible and fade in with a CSS animation delay), not a timer around Suspense.

## Nested Suspense {#b4-nested-suspense}

**Nested Suspense** means placing `<Suspense>` boundaries inside other boundaries so that a page is revealed in stages: the outer boundary decides when the page shell appears; inner boundaries let slower sections keep loading after that.

```tsx title="PostPage.tsx"
function PostPage({ id }: { id: string }) {
  return (
    <Suspense fallback={<PageSkeleton />}>
      <Post id={id} />
      <Suspense fallback={<CommentsSkeleton />}>
        <Comments postId={id} />
        <Suspense fallback={<RelatedSkeleton />}>
          <RelatedPosts postId={id} />
        </Suspense>
      </Suspense>
    </Suspense>
  );
}
```

### The reveal order

The rule is: **a boundary shows its content only when every component inside it, excluding the contents of inner boundaries, is ready.** An inner boundary counts as "ready" from the outer boundary's point of view as soon as its *fallback* can be shown.

Trace the page above:

| Time | Ready so far | What the user sees |
|---|---|---|
| 0 | nothing | `PageSkeleton` |
| `Post` loads | `Post` | Post, then `CommentsSkeleton` in place of comments |
| `RelatedPosts` loads first | `Post`, `RelatedPosts` | unchanged: `RelatedPosts` sits inside the comments boundary, which still waits for `Comments` |
| `Comments` loads | all | Post, comments, related posts |

The third row is the important one. Inner content can never appear before its outer boundary's content, even if its data arrives first. This is what makes nested boundaries a way to **design a loading sequence**: you decide that comments never appear above an empty post, and that related posts never appear before comments.

```mermaid title="Nested boundaries reveal from the outside in"
flowchart TD
  P["Suspense: PageSkeleton"] --> Post
  P --> C["Suspense: CommentsSkeleton"]
  C --> Comments
  C --> R["Suspense: RelatedSkeleton"]
  R --> Related["RelatedPosts"]
```

### Siblings versus nesting

Boundaries that are **siblings** (side by side, neither inside the other) are independent: each reveals as soon as its own content is ready, in whatever order the data arrives. Use siblings for regions with no visual dependency (a sidebar and a main column). Use nesting when one region would look wrong without the other.

React has an experimental `<SuspenseList>` component for controlling the reveal order of siblings ("top to bottom", "together"). As of React 19.2 it is only in experimental and canary builds, not in the stable release, so do not depend on it in production code.

### Nesting does not mean sequential fetching

A common misunderstanding is that nested boundaries cause nested *requests*. They do not — boundaries only control what is *shown*. What causes a **waterfall** is a component that starts its own fetch only when it renders, combined with a parent that suspends first: `Comments` cannot begin fetching until `Post` has resolved and rendered it. The fix is to start all requests early — in a route loader, in a parent that passes promises down, or with a library prefetch — and let the components merely *read* them. See [[b4-avoid-request-waterfalls]].

## Suspense + Lazy Loading {#b4-suspense-lazy}

**Lazy loading** a component means not downloading its code until it is first rendered. `React.lazy` turns a dynamic `import()` into a component that suspends while its chunk downloads, which is why every lazy component needs a Suspense boundary somewhere above it.

```tsx title="Dashboard.tsx"
import { lazy, Suspense, useState } from 'react';

// Declared at module level: one lazy component, created once.
const SalesChart = lazy(() => import('./SalesChart'));

export function Dashboard() {
  const [showChart, setShowChart] = useState(false);
  return (
    <section>
      <button onClick={() => setShowChart(true)}>Show chart</button>
      {showChart && (
        <Suspense fallback={<div className="chart-placeholder" />}>
          <SalesChart />
        </Suspense>
      )}
    </section>
  );
}
```

### How it works

`lazy(load)` returns a special component. The first time React renders it, React calls `load()`, which returns the promise from `import('./SalesChart')`. Bundlers such as Vite and webpack see the dynamic `import()` and put `SalesChart.tsx` and its exclusive dependencies in a separate file (a **chunk**), fetched over the network only when that promise is created. While the promise is pending, the lazy component suspends. When it resolves, React reads the module's `default` export and renders it. React caches the result inside the lazy object, so later renders are instant.

Three details follow from that design:

- **The module must have a default export** that is a component. For a named export, adapt it: `lazy(() => import('./Charts').then((m) => ({ default: m.SalesChart })))`.
- **Declare lazy components at module level**, never inside another component. `lazy()` inside a render creates a new lazy object every render; its cache starts empty, so the component suspends forever and loses its state.
- **A failed download is an error, not a pending state.** If the chunk request fails (offline, or a deploy removed the old chunk), the promise rejects and the nearest *error boundary* receives it. Put an error boundary with a "Reload" option around lazy routes.

### Avoiding the "loading on click" delay

In the dashboard above the download only starts when the user clicks, so they always wait. Because the cache lives in the module's promise, you can **preload** by calling the same `import()` early, for example on hover:

```tsx
const loadChart = () => import('./SalesChart');
const SalesChart = lazy(loadChart);

<button onMouseEnter={loadChart} onClick={() => setShowChart(true)}>Show chart</button>
```

The browser's module loader returns the same module for both calls, so the hover starts the download and the later render finds it ready (or already in flight).

Route-level splitting — one lazy component per page — is where lazy loading pays off most and is covered in [[b4-route-lazy-loading]] and [[b4-code-splitting]]. Splitting every small component usually costs more in extra requests than it saves.

## Suspense + Data {#b4-suspense-data}

**Suspense for data** means a component reads data as if it were already there, and suspends when it is not. The component's code has no `isLoading` branch: the boundary above it shows the loading state.

```tsx
function Comments({ commentsPromise }: { commentsPromise: Promise<Comment[]> }) {
  const comments = use(commentsPromise); // suspends until the promise resolves
  return <ul>{comments.map((c) => <li key={c.id}>{c.text}</li>)}</ul>;
}
```

### Suspense does not fetch

Suspense is a **coordination mechanism**, not a data library. It knows how to wait for a promise; it does not know how to fetch, cache, deduplicate, refetch or invalidate data. Those jobs belong to:

- **A framework** — Next.js App Router, React Router loaders, or React Server Components passing promises to client components. See [[b4-rsc-suspense-streaming]].
- **A Suspense-enabled library** — Relay, or TanStack Query's `useSuspenseQuery`. See [[b4-tanstack-query]].
- **Your own cache**, for learning or for narrow cases, as in the worked example below.

### `use()` and the cached-promise rule

`use(promise)` was added in React 19 (see [[b4-use-hook]]). If the promise is fulfilled, it returns the value; if pending, it suspends; if rejected, it throws the reason to the nearest error boundary. Unlike other Hooks, `use` may be called inside conditions and loops.

The catch is **where the promise comes from**. This looks reasonable and is wrong:

```tsx
function Profile({ id }: { id: string }) {
  const user = use(fetch(`/api/users/${id}`).then((r) => r.json())); // new promise every render
  return <p>{user.name}</p>;
}
```

Every render creates a fresh promise. The component suspends; when that promise resolves React retries the render — which creates *another* new, pending promise and suspends again. React warns about "an uncached promise". The promise must be **stable across renders**: created by a cache keyed on the request (`fetchUser(id)` returns the same promise for the same id), created in a Server Component and passed down as a prop, or created in a parent's state or a loader. A promise created during render *in a Client Component* is the thing to avoid.

### Why this beats fetching in effects

With `useEffect` fetching, a component renders empty, commits, *then* starts the request, then renders again. Every component in a chain repeats this, creating waterfalls, and each needs its own loading and race-condition handling ([[b4-effect-race-conditions]]). With Suspense data, the request can start before rendering (in a loader or parent), components just read, loading UI lives in boundaries, and errors go to error boundaries. The model scales to **streaming**: on the server, React can send the HTML for ready boundaries first and stream the rest (see [[b4-async-ui-states]] and [[b4-streaming-ssr]]).

### Pair every Suspense with an error boundary

A rejected promise does not show the Suspense fallback; it is an error. The standard pattern wraps a data region in both:

```tsx
<ErrorBoundary fallback={<p>Could not load comments.</p>}>
  <Suspense fallback={<CommentsSkeleton />}>
    <Comments commentsPromise={commentsPromise} />
  </Suspense>
</ErrorBoundary>
```

Putting the error boundary *outside* the Suspense boundary means a failure replaces both the skeleton and the content with the error message. See [[b4-suspense-errors]].

## How it works internally

When React renders a component on its **Fiber** tree (React's internal tree of work units, see [[b4-fiber]]) and that component suspends, React unwinds from the suspended fiber up to the nearest Suspense fiber and marks it as needing to show its fallback. It then renders the fallback subtree instead of the children. The promise gets a **ping** listener: when it settles, React schedules a retry render of the boundary.

On a first load, the suspended children are not committed at all. On a re-suspend of already-visible content (urgent update), React keeps their fibers and DOM but hides them, unmounting their layout effects, and shows the fallback beside them. That is why state inside a boundary survives a re-suspend.

React 19 changed one behaviour that affects performance: when a component suspends, React **immediately commits the nearest fallback** and only afterwards "pre-warms" the sibling components in the suspended boundary, rendering them to start their lazy loads and data requests. In React 18 React rendered all siblings before showing the fallback. The visible result is a faster fallback; the cost is that sibling components which start their own fetches during render may do so later, which is another reason to start requests outside the render.

During transitions, React will not commit a fallback for a boundary that is already showing content. It keeps the previous tree on screen, renders the new tree in memory, and commits when the new tree is ready — that is what `isPending` from `useTransition` reports.

## Worked example

This program uses React 19.2's client renderer in Node with jsdom so that its output is real. It has two sibling boundaries: a profile read with `use()` from a small cache, and a lazy chart. It then updates the profile twice: once urgently, once in a transition.

```js title="suspense-demo.mjs"
// Run with Node 22, react 19.2, react-dom 19.2 and jsdom installed.
import { JSDOM } from 'jsdom';
const dom = new JSDOM('<div id="root"></div>');
globalThis.window = dom.window;
globalThis.document = dom.window.document;
const { createElement: h, Suspense, use, lazy, useState, startTransition } =
  await import('react');
const { createRoot } = await import('react-dom/client');

const wait = (ms) => new Promise((r) => setTimeout(r, ms));

// The cache makes the promise stable: same id, same promise, every render.
const cache = new Map();
function fetchUser(id) {
  if (!cache.has(id)) cache.set(id, wait(100).then(() => ({ id, name: 'User ' + id })));
  return cache.get(id);
}

function Profile({ id }) {
  return h('p', null, use(fetchUser(id)).name);
}
const Chart = lazy(() => wait(50).then(() => ({ default: () => h('p', null, 'chart') })));

let setId;
function App() {
  const [id, s] = useState(1);
  setId = s;
  return h('div', null,
    h(Suspense, { fallback: h('p', null, 'Loading profile...') }, h(Profile, { id })),
    h(Suspense, { fallback: h('p', null, 'Loading chart...') }, h(Chart)));
}

const root = createRoot(document.getElementById('root'));
const show = (t) => console.log(t.padEnd(10), document.getElementById('root').textContent);

root.render(h(App));
await wait(10); show('10ms');
await wait(400); show('410ms');
setId(2); await wait(10); show('urgent');
await wait(600); show('later');
startTransition(() => setId(3)); await wait(10); show('transition');
await wait(600); show('later');
```

```output
10ms       Loading profile...Loading chart...
410ms      User 1chart
urgent     User 1Loading profile...chart
later      User 2chart
transition User 2chart
later      User 3chart
```

Walk through it:

- **10 ms** — both components suspended on the first render, so both sibling boundaries show their fallbacks. Neither waits for the other.
- **410 ms** — both resolved and React retried the renders. Exact reveal moments depend on React's reveal throttling, which is why the program waits generously.
- **urgent** — `setId(2)` is an ordinary update. `Profile` suspends on a new, uncached id, so its boundary shows the fallback *again*. The DOM for "User 1" is hidden, not deleted (`textContent` still includes hidden text, which is why "User 1" appears in the output alongside the fallback). The chart boundary is untouched.
- **transition** — `setId(3)` inside `startTransition` also suspends, but React keeps "User 2" on screen instead of showing the fallback, then swaps to "User 3" when it is ready.

Edge cases to try: remove the cache and call `wait(100).then(...)` directly inside `Profile` (it never finishes loading); make the user promise reject (the error escapes to the root, or to an error boundary if you add one).

## In real systems

- **Route-level boundaries.** Frameworks put a Suspense boundary around each route segment. In Next.js App Router a `loading.tsx` file is a Suspense fallback for that segment. React Router's lazy routes and `Await` component use Suspense too.
- **Streaming server rendering.** `renderToPipeableStream` (Node) and `renderToReadableStream` (web streams) send each boundary's fallback in the first HTML and stream the real content later. Hydration also proceeds boundary by boundary (selective hydration). See [[b4-streaming-ssr]] and [[b4-selective-hydration]].
- **Server Components.** An `async` Server Component that awaits a database query suspends its boundary on the server; React streams the result when it is ready. A Server Component can also pass an unresolved promise to a Client Component that calls `use()` on it.
- **Data libraries.** `useSuspenseQuery` in TanStack Query and every Relay query suspend through the same mechanism, so a single boundary handles loading for code and data.

## Trade-offs and alternatives

| | Suspense | `isLoading` flags per component |
|---|---|---|
| Where loading UI lives | In boundaries chosen by layout | In each component |
| Coordinating several loads | Built in (one boundary waits for all) | Manual |
| Works with streaming SSR | Yes | No |
| Requires | `lazy`, `use` with a stable promise, or a Suspense-enabled library | Nothing special |
| Stale-while-refreshing UI | Via transitions | Via keeping old data in state |

Suspense is the right default for code splitting and for apps on a framework or library that supports it. A hand-rolled fetch in a small app with one or two requests can reasonably use a loading flag; adopting Suspense for data without a cache leads to the uncached-promise bug. Boundary granularity is the main cost: poorly placed boundaries give worse UX than simple flags.

## Common mistakes

- **Lazy component with no boundary.** In React 19 this does not crash, but the whole root waits (or, on updates, the nearest boundary higher up shows its fallback and hides much more than intended). Put a boundary near every lazy component.
- **Creating `lazy()` or the promise inside a component.** Both reset on every render. Create lazy components at module level and get promises from a cache, loader or Server Component.
- **Expecting Suspense to catch errors.** A rejected promise or failed chunk goes to an error boundary. Without one, the root unmounts.
- **One boundary around the whole app.** The slowest request hides everything. Split boundaries by visual region.
- **A boundary around everything.** Many tiny boundaries produce popcorn loading and layout shift. Group things that belong together.
- **Thinking nesting removes waterfalls.** Boundaries change display, not request timing. Start requests early.
- **Being surprised that old content disappears on navigation.** Wrap navigation updates in `startTransition` (most routers do) so visible content stays until new content is ready.

## Interview perspective

**"What does Suspense do?"** A strong answer: it lets a component signal that it is not ready (by suspending on a lazy chunk, `use()` of a promise, or a Suspense-enabled library), and React shows the nearest boundary's fallback for that region, retrying the render when the promise settles. It moves loading UI from components into the tree structure.

**"Suspense versus error boundaries?"** Suspense handles *pending*; error boundaries handle *thrown errors*, including rejected promises and failed chunks. The trap is saying Suspense catches errors. Mention pairing them, with the error boundary outside.

**"Does Suspense fetch data?"** No. It coordinates waiting; a framework or library provides fetching and caching. Mention the cached-promise requirement of `use()`.

**Follow-ups:** what happens on an update that suspends (fallback for urgent updates, old UI kept for transitions); how streaming SSR uses boundaries (shell with fallbacks first, content streamed later); how nested boundaries define reveal order.

## Practice

1. Take a page with header, article, comments and related posts. Draw where you would place boundaries, and write the reveal table for comments arriving before the article.
2. Convert a modal that imports a large rich-text editor into a lazy component, with a preload on button hover and an error boundary offering "Reload".
3. In the worked example, add a `key={id}` to the profile boundary and predict what the transition update now shows. Then run it.
4. Write a `createResourceCache(fetcher)` function that returns the same promise per key, and use it with `use()`. Add a way to invalidate one key.

```quiz
Q: A boundary wraps `<Summary />` and `<List />`. `Summary` resolves at 100 ms and `List` at 900 ms. What does the user see at 500 ms?
- [ ] The summary, with a spinner where the list goes
- [x] The boundary's fallback in place of both
- [ ] Nothing at all, because the root waits for everything
> A boundary reveals as a unit: it shows content only when every component inside it (outside inner boundaries) is ready. To show the summary first, put `List` in its own inner boundary. The root-wide wait only happens when there is no boundary.
```

```quiz
Q: Why does `use(fetch(url).then(r => r.json()))` inside a Client Component never finish loading?
- [ ] `use` only accepts promises from Server Components
- [ ] `fetch` cannot be called during render
- [x] Every retry render creates a new pending promise, so the one React waits for is never the one read next time
> React retries the render after the promise settles. A component that makes a new promise on each render suspends again on the new one. The promise must come from a cache, a loader, or a Server Component prop so it is stable across renders.
```

```quiz
Q: Visible comments for post 1 are on screen. The user navigates to post 2 inside `startTransition`, and `Comments` suspends. What does React do?
- [ ] Shows the comments fallback immediately
- [x] Keeps post 1's comments on screen until post 2's are ready
- [ ] Throws an error because transitions cannot suspend
> Transitions never hide already-visible content behind a fallback. React renders the new tree in the background and `isPending` is true until it commits. An urgent update would show the fallback instead.
```

## Quick revision {#quick-revision}

- Suspending = a component cannot render yet (lazy chunk, `use(promise)`, Suspense-enabled library). Never `throw` promises yourself.
- React shows the **nearest** `<Suspense>` fallback for the whole boundary, then retries rendering when the promise settles.
- No boundary on first render (React 19): nothing commits for that root until ready.
- Boundary = unit of reveal. Place by visual region: not one for the app, not one per component.
- Fallback: lightweight, no data, matches layout to avoid CLS; `null` for minor pieces.
- Nested: inner content never appears before outer content. Siblings reveal independently. `SuspenseList` is experimental only (19.2).
- Urgent update that suspends → fallback again (old content hidden, state kept). Transition → old content stays; `key` change forces fallback.
- `lazy`: module-level, default export, chunk failure → error boundary, preload by calling `import()` early.
- `use(promise)` (React 19): promise must be stable (cache, loader, Server Component prop).
- Suspense ≠ data fetching, ≠ error handling. Pair with an error boundary outside it.
- React 19 commits fallbacks immediately, then pre-warms siblings; reveals may be throttled (~300 ms).

## Key takeaways {#key-takeaways}

- Suspense moves loading UI out of individual components and into boundaries placed in the tree, so regions appear as complete units.
- A boundary waits for everything inside it except inner boundaries; nesting designs the reveal order, siblings reveal independently.
- Suspense is fed by `React.lazy`, `use()` with a stable promise, Suspense-enabled libraries and async Server Components; it never fetches on its own.
- Failures go to error boundaries, so every data boundary needs one around it.
- Transitions keep visible content while new content loads; urgent updates bring back the fallback.
- Good boundary placement and layout-shaped fallbacks are the difference between a smooth progressive page and popcorn spinners.
