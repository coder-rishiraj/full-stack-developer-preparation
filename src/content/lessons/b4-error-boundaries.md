---
summary: An error boundary is a component that catches errors thrown while React renders its children and shows a fallback instead of blanking the whole page. You will learn exactly which errors it catches and which it cannot see, how to design fallbacks and recovery, and how to report errors to a monitoring service.
difficulty: intermediate
minutes: 50
objectives:
  - Explain why an uncaught rendering error removes the whole React tree and how an error boundary contains it
  - Implement a class error boundary with getDerivedStateFromError and componentDidCatch
  - Classify an error as caught or not caught by a boundary, and choose the right tool for the ones it misses
  - Design fallback UI and reset strategies (retry, resetKeys, key changes) for routes and widgets
  - Report errors with component stacks using componentDidCatch and the React 19 root error callbacks
---

## Introduction

Imagine a dashboard with a sidebar, a chart, a list of orders and a chat widget written by another team. One day the chat widget receives a message whose `author` field is `null`, and its render function reads `message.author.name`. That line throws a `TypeError`.

What should happen? Most people would say "the chat widget should break and the rest of the dashboard should keep working". Without any extra code, React does something much harsher: since React 16, **an error thrown during rendering that nothing catches unmounts the entire React root**. The user sees a blank page. The orders they were looking at, the half-filled form in the sidebar — all gone.

React behaves this way on purpose. If a component throws halfway through rendering, React cannot know whether the UI it has is consistent. Leaving a corrupted UI on screen (a payment page showing the wrong amount, say) is worse than showing nothing. So React removes the tree — unless you have told it what to show instead.

An **error boundary** is how you tell it. It is a component that wraps part of the tree; if anything inside throws while React is rendering or committing it, React stops at the nearest boundary above the failing component and renders the boundary's **fallback UI** in place of that subtree. Everything outside the boundary stays mounted and interactive. In the dashboard, wrapping the chat widget in a boundary turns "blank page" into "Chat is unavailable right now — Retry", with the orders untouched.

This lesson covers how boundaries are written, precisely which errors they catch, what they miss and what to use instead, how to design fallbacks, how to recover, and how to report errors in production.

## Before you start

- **Class components** — boundaries are still written as classes, using `state`, `render` and lifecycle methods. See [[b4-class-components-foundations]] and [[b4-class-lifecycle]].
- **Render and commit phases** — boundaries catch errors in both, so you need to know what happens in each. See [[b4-render-phase]] and [[b4-commit-phase]].
- **`throw` and `try`/`catch`** in plain JavaScript. See [[b1-throw-try-catch]].
- **Effects** — what `useEffect` runs and when. See [[b4-useeffect]].

## The intuition

A `try`/`catch` block protects the statements written inside it. An error boundary is the same idea applied to a **region of the component tree** instead of a region of source code: "if rendering anything below me fails, render this instead".

The analogy is useful but stops working in one important place. A `try`/`catch` catches anything that happens while its block is executing, on the call stack. A boundary does not sit on a call stack at all — it is a node in a tree. React's renderer is the code that catches the error (inside its own work loop), then walks *up the component tree* from the failing component to find a boundary. That is why a boundary only sees errors that happen while React itself is running your component code: rendering, lifecycle methods and effects. When your code runs later from a browser event or a timer, React is not on the stack and has no idea which tree node the error "belongs to".

```mermaid title="Where React sends a rendering error"
flowchart TD
  App --> Layout
  Layout --> Sidebar
  Layout --> EB["ErrorBoundary (Chat)"]
  EB --> Chat
  Chat --> Message["Message throws"]
  Message -. "error walks up" .-> EB
  EB -. "renders fallback" .-> FB["Chat unavailable + Retry"]
```

`Sidebar` and everything else outside `EB` keeps rendering normally; only the subtree under `EB` is replaced.

## Writing an error boundary

React has no Hook for catching errors in children, so a boundary must be a **class component** that defines at least one of two static/instance methods:

- **`static getDerivedStateFromError(error)`** — called during rendering after a descendant throws. It returns a state update; React uses it to re-render the boundary with the fallback. Because it runs in the render phase it must be pure: no logging, no network calls.
- **`componentDidCatch(error, info)`** — called during the commit phase, after the fallback is on screen. This is the place for side effects such as logging. `info.componentStack` is a string listing the components between the boundary and the failing component.

```tsx title="ErrorBoundary.tsx"
import { Component, type ErrorInfo, type ReactNode } from 'react';

type Props = { fallback: ReactNode; children: ReactNode };
type State = { error: Error | null };

class ErrorBoundary extends Component<Props, State> {
  state: State = { error: null };

  static getDerivedStateFromError(error: Error): State {
    // Render phase: only describe the new state.
    return { error };
  }

  componentDidCatch(error: Error, info: ErrorInfo) {
    // Commit phase: side effects are allowed here.
    console.log('Caught:', error.message);
    console.log('Component stack starts with:', info.componentStack?.trim().split('\n')[0]);
  }

  render() {
    return this.state.error ? this.props.fallback : this.props.children;
  }
}

function ChatMessage({ author }: { author: { name: string } | null }) {
  // The bug: author can be null.
  return <p>{author!.name}: hello</p>;
}

export default function App() {
  return (
    <main>
      <h2>Orders</h2>
      <p>Order #1042 — shipped</p>
      <ErrorBoundary fallback={<p role="alert">Chat is unavailable right now.</p>}>
        <ChatMessage author={null} />
      </ErrorBoundary>
    </main>
  );
}
```

Run this and the page shows the orders plus "Chat is unavailable right now.", and the console logs the error message and the first line of the component stack (which names `ChatMessage`). Delete the `<ErrorBoundary>` wrapper and the whole `<main>` disappears — that is the uncaught-error behaviour from the introduction.

Three details are worth reasoning through:

1. **Why two methods?** React needs the fallback decision *during* rendering, so it can render the fallback in the same pass; that must be pure. Logging is a side effect, so it belongs in the commit phase. Splitting them keeps rendering pure, the same rule every component follows ([[b4-pure-rendering]]).
2. **Why store the error rather than a boolean?** Storing the `Error` lets the fallback show a tailored message (for example, a "not found" error versus a network error). A boolean `hasError` works too if you never need the details.
3. **Why a class in 2026?** Hooks cannot express "intercept a failure in my children" today; React 19 still requires a class for this. In practice most teams write one boundary class once, or use the small `react-error-boundary` package, which wraps the same class API in a component with `FallbackComponent`, `onError` and `resetKeys` props. Frameworks often provide their own wrappers too — the Next.js App Router turns an `error.tsx` file into a boundary around a route segment ([[b4-next-loading-errors]]).

## What error boundaries catch {#b4-error-boundary-catches}

An error boundary catches errors that are thrown **while React is running component code for its descendants** — during rendering, or during the commit work React does after rendering. Concretely, in React 19 that means an error thrown from any of these places in a component *below* the boundary:

| Where the error is thrown | Example |
|---|---|
| A function component's body (render) | `return <p>{user.name}</p>` when `user` is `undefined` |
| A class component's `render` or `constructor` | `constructor` reading a missing prop |
| Class lifecycle methods | `componentDidMount`, `componentDidUpdate`, `componentWillUnmount` |
| Effects and their cleanups | `useEffect`, `useLayoutEffect`, `useInsertionEffect` bodies and cleanup functions |
| Ref callbacks | a `ref={node => …}` callback that throws |
| `use(promise)` with a rejected promise | the rejection is thrown into render ([[b4-use-hook]]) |
| A `startTransition` / `useTransition` Action that throws or rejects (React 19) | an `async` function passed to `startTransition` |
| A failed `lazy()` import | the chunk fails to download, so rendering the lazy component throws |

The pattern behind the table is one idea: React is the caller. When React calls your component function, your lifecycle method, your effect or your ref callback, it wraps that call, catches what escapes, and knows which fiber (tree node, see [[b4-fiber]]) was running. From there it walks up to the nearest boundary.

Effects deserve emphasis because older notes often get them wrong. An exception thrown synchronously **inside a `useEffect` callback is caught** by the nearest boundary. This was verified with React 19.2 in jsdom: a component whose effect throws `new Error('effect')` is replaced by the boundary's fallback, and `componentDidCatch` receives that error. What a boundary does *not* catch is an error from code the effect schedules for later — a `setTimeout` callback, a `.then` handler, the part of an `async` function after an `await`. The next section explains why.

Transitions are the newest entry. In React 19, if the function you pass to `startTransition` throws or returns a rejected promise, React rethrows that error during the next render of the component that started the transition, so the nearest boundary shows its fallback. In the jsdom check, an action that ran `await null; throw new Error('action')` produced the fallback with message `action`. This is what makes form Actions and `useActionState` integrate with boundaries ([[b4-actions]]).

Two rules decide *which* boundary catches:

- **Nearest ancestor wins.** React walks up from the failing component and stops at the first boundary. A boundary deep in the tree shields its ancestors entirely.
- **A boundary does not catch its own errors.** If the boundary's `render` (or its fallback) throws, the error propagates to the *next* boundary above. This is the same reason a `catch` block that throws is not caught by its own `try`. Keep fallbacks dead simple so they cannot fail.

> [!NOTE] Development versus production
> React may retry rendering a failing subtree once before showing the fallback, so render code can run more than once. In development, the overlay of tools such as Vite or Next.js can show the error on top of your fallback. That overlay is a development aid; in a production build the user sees only your fallback.

## What error boundaries do not catch {#b4-error-boundary-misses}

An error boundary does not catch errors thrown by code that React is not currently executing. That rules out four large groups, and each needs a different tool.

**1. Event handlers.** When the user clicks, the browser dispatches the event and React's root listener calls your `onClick`. If it throws, nothing in the tree is being rendered and React does not need to throw away any UI — the screen is still consistent. React lets the error reach the browser, which reports it as an uncaught error (`window` `error` event). In the jsdom check, a button whose `onClick` threw left the boundary showing its children unchanged while a `window` error listener received the error. Handle these with `try`/`catch` inside the handler and, if the UI should change, put the error into state:

```jsx title="SaveButton.jsx"
function SaveButton() {
  const [error, setError] = useState(null);

  function handleClick() {
    try {
      JSON.parse('{ broken json');
      setError(null);
    } catch (e) {
      setError(e.message);
    }
  }

  return (
    <div>
      <button onClick={handleClick}>Save</button>
      {error && <p role="alert">Could not save: {error}</p>}
    </div>
  );
}

export default function App() {
  return <SaveButton />;
}
```

Clicking **Save** shows "Could not save:" followed by the engine's `JSON.parse` message (the exact wording differs between browsers). If you would rather have the boundary show its fallback, you can set state that makes the *next render* throw — `if (error) throw error;` in the component body — which moves the error into a place boundaries can see. That is exactly the trick React 19 uses internally for transitions.

**2. Asynchronous code.** `setTimeout`, `requestAnimationFrame`, promise callbacks and anything after an `await` run in a later task or microtask ([[b1-event-loop]]). By then React has long finished the render or effect that scheduled them. A rejection that nobody handles becomes an `unhandledrejection` event on `window`. The fix is to catch the error where the async work completes and store it in state — the subject of [[b4-async-error-handling]] — or to hand the promise to React through `use()` or a transition so React rethrows it during render.

**3. Errors in the boundary itself.** As covered above, a boundary's own `render`, `getDerivedStateFromError` or fallback errors go to the boundary above it.

**4. Server-side rendering.** During `renderToString` or streaming SSR there is no commit and `componentDidCatch` does not run on the server. React's streaming APIs handle errors differently: an error inside a `<Suspense>` boundary makes the server send that boundary's loading fallback and retry rendering on the client, where a client error boundary can then catch it; errors outside any Suspense boundary are reported through the `onShellError`/`onError` options of the server render call. Frameworks wrap this for you ([[b4-ssr]]).

There is also a category that is not an "error" at all from React's point of view: a `fetch` that resolves with HTTP 500. `fetch` only rejects for network failures; a 500 response is a successful promise with `response.ok === false` ([[b3-fetch-error-handling]]). Unless your code turns that into a thrown error *during render* (or through `use`), no boundary will ever know about it.

| Not caught | Why React cannot see it | Use instead |
|---|---|---|
| `onClick`, `onSubmit`, other handlers | React is not rendering; UI is still consistent | `try`/`catch` + error state |
| `setTimeout`, promise callbacks, code after `await` | Runs in a later task, outside React's call | `.catch`/`try` + state, or `use()` / transitions |
| The boundary's own render or fallback | Nearest boundary is above, not itself | An outer boundary |
| Server rendering | No commit phase on the server | `onError` of the SSR API, framework error files |
| HTTP error responses | Not an exception at all | Check `response.ok`, throw or set state |
| Errors outside React (other scripts) | Not in any React tree | `window` `error` / `unhandledrejection` listeners |

> [!MISTAKE] "My boundary will catch failed API calls"
> A boundary placed around a component that fetches in `useEffect` does nothing when the request fails — the rejection happens after the effect returned. Keep an explicit `error` state for data loading, or use a data layer that throws into render (Suspense-enabled libraries, `use`).

## Error fallback UI {#b4-error-fallback-ui}

The **fallback UI** is what an error boundary renders in place of its failed subtree. It is the only thing the user experiences of the error, so its design matters as much as the catching.

A good fallback answers three questions for the user: *what* stopped working (in their terms, not the exception's), *whether their data is safe*, and *what they can do now*. "Something went wrong" answers none of them. "We couldn't load your order history. Your orders are not affected. Try again" answers all three.

**Size the fallback to the area it replaces.** A boundary around a small card should render something card-sized, so the layout does not jump and the surrounding page still looks intentional. A route-level boundary replaces the main content area and can afford a full message with navigation. A root boundary — the last line of defence — should be a plain page with a reload button, built with as few dependencies as possible (no context providers that might themselves be broken).

**Do not show raw error messages to users.** `error.message` may contain internal details: SQL fragments, file paths, user identifiers. Show a friendly message, and if support needs a reference, display an error ID generated when you report the error (see the error reporting section below). In development you can show the message and stack behind a check such as `import.meta.env.DEV` in Vite.

**Accessibility.** A fallback appears without user action, so screen-reader users may not notice the change. Give it `role="alert"` (or put it in a live region) so it is announced, and if the fallback replaced the element that had focus, move focus to the fallback's heading or retry button so keyboard users are not left on a removed node ([[b4-focus-management]]).

A reusable boundary usually accepts a **fallback render function** rather than a fixed element, so each call site can tailor the message and receive the error and a reset function:

```tsx title="FallbackRender.tsx"
import { Component, type ReactNode } from 'react';

type FallbackProps = { error: Error; reset: () => void };
type Props = {
  fallbackRender: (p: FallbackProps) => ReactNode;
  children: ReactNode;
};

class ErrorBoundary extends Component<Props, { error: Error | null }> {
  state = { error: null as Error | null };
  static getDerivedStateFromError(error: Error) {
    return { error };
  }
  reset = () => this.setState({ error: null });
  render() {
    const { error } = this.state;
    return error
      ? this.props.fallbackRender({ error, reset: this.reset })
      : this.props.children;
  }
}

function PriceChart({ points }: { points: number[] | undefined }) {
  return <p>Last price: {points!.at(-1)}</p>;
}

export default function App() {
  return (
    <ErrorBoundary
      fallbackRender={({ reset }) => (
        <section role="alert" style={{ border: '1px solid #ccc', padding: 8 }}>
          <strong>The price chart could not be displayed.</strong>
          <p>Other parts of the page still work.</p>
          <button onClick={reset}>Try again</button>
        </section>
      )}
    >
      <PriceChart points={undefined} />
    </ErrorBoundary>
  );
}
```

Here the fallback is a bordered box the size of a widget. Clicking **Try again** clears the error and React renders `PriceChart` again — which throws again, because `points` is still `undefined`. That is the key lesson of the next section: resetting only helps if something has changed.

**Where to place boundaries.** There is a balance. One boundary at the root means any error in any widget loses the whole main content. A boundary around every component produces a page full of small error boxes and hides real bugs. A common layout is:

- a **root boundary** as a last resort, so the app never shows a blank page;
- a **route-level boundary** around each page's content, so navigation and the header survive;
- **feature boundaries** around independently failing parts: lazy-loaded panels, third-party embeds, dashboard tiles, experimental features.

Boundaries pair naturally with Suspense: wrap the `<Suspense>` in a boundary so the same region shows a spinner while loading and a fallback if loading fails.

## Error recovery {#b4-error-recovery}

**Error recovery** means getting a boundary out of its fallback state and rendering the real children again. Once a boundary has caught an error it stays in the fallback until its state is cleared or it is remounted; React will not retry on its own.

There are three standard ways to recover, and they suit different situations.

**1. Reset the boundary's state.** Call `setState({ error: null })`, as the `reset` function above does. React re-renders the children from scratch — the failed subtree was unmounted, so all of its state is fresh. This only works if the cause has gone away. Typical good uses: a temporary network failure inside a `use()`-based component (pair the reset with refetching or clearing the cached promise), or a widget whose input the user can change.

**2. Reset when some input changes (`resetKeys`).** Often the right moment to recover is "the user navigated to a different item" or "the query changed". You can encode that by comparing props in `componentDidUpdate`:

```tsx title="ResetKeys.tsx"
import { Component, useState, type ReactNode } from 'react';

type Props = { resetKey: unknown; children: ReactNode };

class ErrorBoundary extends Component<Props, { error: Error | null }> {
  state = { error: null as Error | null };
  static getDerivedStateFromError(error: Error) {
    return { error };
  }
  componentDidUpdate(prev: Props) {
    // Leave the fallback when the input that caused the error changes.
    if (this.state.error && prev.resetKey !== this.props.resetKey) {
      this.setState({ error: null });
    }
  }
  render() {
    return this.state.error
      ? <p role="alert">Could not show product {String(this.props.resetKey)}.</p>
      : this.props.children;
  }
}

const products: Record<number, { name: string }> = { 1: { name: 'Lamp' }, 3: { name: 'Desk' } };

function Product({ id }: { id: number }) {
  return <p>Product: {products[id]!.name}</p>;
}

export default function App() {
  const [id, setId] = useState(1);
  return (
    <div>
      {[1, 2, 3].map((n) => (
        <button key={n} onClick={() => setId(n)}>Show {n}</button>
      ))}
      <ErrorBoundary resetKey={id}>
        <Product id={id} />
      </ErrorBoundary>
    </div>
  );
}
```

Click **Show 2** and the fallback appears, because product 2 does not exist. Click **Show 3** and `resetKey` changes, `componentDidUpdate` clears the error, and "Product: Desk" renders. Without the reset, the boundary would stay stuck on the fallback even though the new product is valid. The `react-error-boundary` package implements the same idea as a `resetKeys` array prop.

**3. Remount the boundary with a `key`.** Giving a component a new `key` makes React throw away the old instance and create a new one ([[b4-keys-state-reset]]). `<ErrorBoundary key={location.pathname}>` therefore resets automatically on every navigation. This is simpler than `resetKeys` but blunter: it also resets all state inside the boundary even when there was no error.

**What not to do.** Do not automatically reset in a loop ("on error, wait a second and reset"). If the error is deterministic — a bug — the boundary will flicker between content and fallback forever and flood your error reports. Retry automatically only for errors you know are transient, with a limit.

**Lazy-loading failures** need special care. When a code-split chunk fails to download (often because a new deployment deleted the old chunk files), `React.lazy` caches the rejected promise for that component, so resetting the boundary re-throws the same failure. Recovery options are to reload the page (which fetches the new HTML and chunk names) or to create the lazy component with a loader that retries the `import()` itself. A route-level fallback that offers "A new version is available — Reload" is a common production answer ([[b4-lazy-loading]]).

## Error reporting and logging {#b4-error-reporting}

**Error reporting** means sending every error your users hit to a place where engineers can see it, with enough context to fix it. A fallback protects the user; reporting protects the next user. An error caught by a boundary and never reported is a silent bug.

The natural hook is `componentDidCatch(error, info)`. It runs once per caught error, in the commit phase, so side effects are allowed. `info.componentStack` is a string such as `"\n    at ChatMessage (…)\n    at ErrorBoundary (…)\n    at main"`; it shows *which components* led to the failure, which a normal JavaScript stack (which shows *functions*) often cannot.

```tsx title="reporting boundary (fragment)"
componentDidCatch(error: Error, info: ErrorInfo) {
  reportError({
    message: error.message,
    stack: error.stack,
    componentStack: info.componentStack,
    route: window.location.pathname,
    release: import.meta.env.VITE_RELEASE, // which deploy produced the error
  });
}
```

This fragment belongs inside a boundary class like the earlier ones; `reportError` stands for your monitoring client (Sentry's `captureException`, Datadog RUM's `addError`, or your own endpoint).

**React 19 root callbacks.** React 19 added three options to `createRoot` and `hydrateRoot` that see every error in one place:

| Option | Called for |
|---|---|
| `onCaughtError(error, errorInfo)` | Errors caught by an error boundary |
| `onUncaughtError(error, errorInfo)` | Errors no boundary caught (the root is unmounted) |
| `onRecoverableError(error, errorInfo)` | Errors React recovered from by itself, such as hydration mismatches |

Each receives `errorInfo.componentStack`. Using them gives you one reporting path for the whole app instead of relying on every boundary to log. In React 18, caught errors were also rethrown to the window and logged twice in development; React 19 stopped that and logs once, through these callbacks (whose defaults call `console.error` or `reportError`). In the jsdom check, a root created with `onCaughtError` received each of the render, effect, transition and `use()` errors from the earlier section.

```tsx title="main.tsx (fragment)"
import { createRoot } from 'react-dom/client';

const root = createRoot(document.getElementById('root')!, {
  onCaughtError(error, info) {
    reportError({ error, componentStack: info.componentStack, handled: true });
  },
  onUncaughtError(error, info) {
    reportError({ error, componentStack: info.componentStack, handled: false });
  },
});
root.render(<App />);
```

**Errors boundaries never see** must be reported too. Add global listeners for `window` `error` (uncaught synchronous errors, including event handlers) and `unhandledrejection` (unhandled promise rejections). Monitoring SDKs install these for you.

Practical rules that separate useful reporting from noise:

- **Source maps.** Production bundles are minified; upload source maps to the monitoring service (and do not serve them publicly if your code is private) so stacks point at real file and line numbers.
- **Context, not personal data.** Attach route, release, browser and feature flags. Do not attach passwords, tokens, form contents or other personal information; scrub them before sending.
- **Deduplicate and sample.** One bug can fire thousands of times. Group by message and stack, and sample high-volume errors.
- **Correlate.** Generate an error ID when reporting and show it in the fallback so a support ticket can be matched to the report.
- **Ignore what you cannot fix**, such as errors from browser extensions, but do so deliberately with filters, not by swallowing errors in code.

See [[b4-react-observability]] for how error reports fit with performance and user analytics.

## How it works internally

When a component throws during rendering, React's work loop catches the exception for the fiber it was working on. It then walks up the `return` pointers of the fiber tree looking for a class component that defines `getDerivedStateFromError` or `componentDidCatch`. If it finds one, it schedules an update on that fiber with the derived state, discards the work-in-progress subtree under it, and renders the boundary again — now taking the fallback branch. In the commit phase it calls `componentDidCatch` and the root's `onCaughtError`. If it reaches the root without finding a boundary, it unmounts the whole tree and calls `onUncaughtError`.

For errors in the commit phase (lifecycle methods, effects, ref callbacks), React does the same walk starting from the fiber whose commit work threw. Errors during an effect cleanup are handled the same way.

Because the error is caught by React's loop and not by a call stack frame in your code, React can do this even though rendering is interruptible and might run on a different stack from where the update was scheduled ([[b4-fiber-work-loop]]).

## Trade-offs and alternatives

Error boundaries give graceful degradation, localised fallbacks and a central place to report. Their costs are a class-component API (hidden behind a reusable component or library), and the fact that they cover only part of the error surface. A boundary can also *hide* bugs: if the fallback is quiet and nobody reads the reports, a broken feature can stay broken for weeks.

Alternatives cover the gaps rather than replace boundaries: explicit error state for data loading and handlers, global `window` listeners for everything else, `react-error-boundary` for a ready-made API, and framework conventions (`error.tsx` in Next.js, `errorElement` in React Router data routers) that place boundaries per route for you.

## Common mistakes

- **Expecting boundaries to catch `onClick` errors.** They do not; catch inside the handler and set state.
- **Expecting boundaries to catch failed `fetch` calls in effects.** The rejection happens later; keep an error state or throw into render via `use`.
- **One boundary at the root only.** Any widget error wipes the main content. Add route and feature boundaries.
- **No way out of the fallback.** Provide retry, `resetKeys`, or a `key` tied to the route.
- **Logging in `getDerivedStateFromError`.** It runs during render and may run more than once; log in `componentDidCatch` or the root callbacks.
- **A fallback that can throw.** Keep it simple; an error there goes to the next boundary up.
- **Showing `error.message` to users or sending personal data with reports.** Show friendly text; scrub reports.

## Interview perspective

"What is an error boundary?" — a component that catches errors thrown while React renders or commits its descendants and shows a fallback instead of unmounting the whole root. Strong answers add *why* React unmounts by default (a half-rendered UI may be inconsistent).

"Does an error boundary catch an error in `useEffect`?" — yes, an error thrown synchronously in the effect body or cleanup is caught; an error in a `setTimeout` or `.then` started by the effect is not. Saying "effects are not caught" is a common wrong answer.

"Why not in event handlers?" — React is not rendering when a handler runs, the UI is still consistent, and React does not know which tree node the error should be attributed to; use `try`/`catch` and state.

"Can a function component be a boundary?" — not as of React 19; use a class or `react-error-boundary`. Follow-ups: how to reset (state reset, `resetKeys`, `key`), how to handle lazy chunk failures (reload or retrying loader), and how React 19's `onCaughtError`/`onUncaughtError` change reporting.

```quiz
Q: A component's `useEffect` calls `fetch('/api')` and, inside `.then`, throws because the response body is malformed. The component is wrapped in an error boundary. What happens?
- [ ] The boundary shows its fallback, because the error comes from an effect
- [x] The boundary is not involved; the error becomes an unhandled promise rejection
- [ ] React retries the effect once and then unmounts the root
> The effect callback returned long before the `.then` callback ran, so React was not executing component code when the error was thrown. A boundary catches errors thrown synchronously in an effect body, not in work the effect schedules for later. The rejection reaches `window` as `unhandledrejection` unless you catch it and store it in state.
```

```quiz
Q: A boundary's fallback element itself throws while rendering. Who handles that error?
- [ ] The same boundary, which renders the fallback again
- [x] The next error boundary above it, or the root if there is none
- [ ] Nobody; React ignores errors thrown by fallbacks
> A boundary cannot catch its own errors, just as a `catch` block that throws is not caught by its own `try`. React keeps walking up the tree. If there is no boundary above, the whole root unmounts.
```

```quiz
Q: A product page boundary shows a fallback for product 7. The user picks product 8, which is valid, but the fallback stays. What is the cleanest fix?
- [ ] Call `window.location.reload()` whenever the product changes
- [ ] Move the boundary to the root of the app
- [x] Reset the boundary when the product id changes, via `resetKeys` or `key={productId}`
> A boundary stays in its fallback until its state is cleared or it remounts. Tying a reset to the product id recovers exactly when the input that caused the error changes. Reloading works but throws away all client state; moving the boundary up makes the failure wider, not shorter.
```

## Practice

1. Write a reusable `ErrorBoundary` with `fallbackRender`, `onError` and `resetKeys` props. Test it with a component that throws in render, in an effect and in an event handler, and record which cases show the fallback.
2. Sketch boundary placement for a dashboard with a header, a navigation sidebar, a route outlet and six independently developed tiles. Justify each boundary.
3. Create a root with `onCaughtError` and `onUncaughtError` and confirm which callback runs when you remove the boundary.
4. Design the fallback for a failed lazy route chunk after a deploy, including its text and action.

## Quick revision {#quick-revision}

- Uncaught render/commit error since React 16 → whole root unmounted (blank page).
- Boundary = class with `static getDerivedStateFromError` (pure, returns state) and/or `componentDidCatch(error, info)` (side effects, `info.componentStack`).
- No Hook equivalent in React 19; use a class or `react-error-boundary`.
- Catches errors in descendants' render, constructors, lifecycles, effects and cleanups, ref callbacks, `use(rejectedPromise)`, throwing transitions (React 19), failed `lazy` chunks.
- Misses: event handlers, timers/promise callbacks/after `await`, its own errors, SSR, HTTP error responses, non-React scripts.
- Nearest ancestor boundary handles the error; boundary's own errors go up.
- Fallback: sized to the region, friendly text, no raw messages, `role="alert"`, a way to retry.
- Recovery: reset state, `resetKeys` on input change, `key` remount; no infinite auto-retry; lazy chunk failures need reload or retrying loader.
- Reporting: `componentDidCatch`, React 19 `onCaughtError`/`onUncaughtError`/`onRecoverableError`, plus `window` `error`/`unhandledrejection`; source maps, no personal data.

## Key takeaways {#key-takeaways}

- React removes the whole tree on an uncaught rendering error because a half-rendered UI may be wrong; boundaries let you choose a smaller blast radius.
- A boundary catches only what happens while React runs your component code — render, commit, effects — not code that runs later from events or async callbacks.
- Synchronous errors in effects are caught; errors in their timers and promise callbacks are not.
- Place boundaries at the root, per route and around independent features, and give every fallback a way to recover.
- Report every caught and uncaught error with its component stack; a silent fallback hides bugs.
