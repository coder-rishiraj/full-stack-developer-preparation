---
summary: useDebugValue adds a readable label to a custom hook in React DevTools, so you can see what a hook is doing without adding console logs. You will learn where the label appears, how the optional formatter defers expensive formatting, and why it belongs only in shared custom hooks.
difficulty: beginner
minutes: 15
objectives:
  - Explain what useDebugValue does and where its output appears
  - Add a debug label to a custom hook and read it in the React DevTools Components panel
  - Use the formatter argument to avoid formatting work when DevTools is not inspecting
  - Decide which hooks deserve a debug value and which do not
---

## Introduction

When you select a component in the **React DevTools** Components panel ([[b4-react-devtools]]), the right-hand pane lists its hooks: `State`, `Ref`, `Effect` and so on, with their current values. Custom hooks appear there too, by name — a call to `useOnlineStatus()` shows as `OnlineStatus` with the built-in hooks it uses nested beneath it. That nesting is accurate but often hard to read: to see whether the user is online, you have to expand the hook and find the right `State` entry among several.

**`useDebugValue`** lets a custom hook put a summary next to its name:

```tsx title="Signature"
useDebugValue(value, format?);
```

`value` is whatever you want DevTools to display. The optional `format` function receives `value` and returns the display form. The hook returns nothing and has no effect on rendering, behaviour or production output: it only feeds DevTools.

## Before you start

- **Custom hooks** — functions starting with `use` that call other hooks. See [[b4-custom-hooks]], which this lesson leads into.
- **React DevTools** — the browser extension with Components and Profiler tabs. See [[b4-react-devtools]].

## A first debug value

```jsx title="OnlineStatus.jsx"
function useOnlineStatus() {
  const [isOnline, setIsOnline] = useState(navigator.onLine);

  useEffect(() => {
    const update = () => setIsOnline(navigator.onLine);
    window.addEventListener('online', update);
    window.addEventListener('offline', update);
    return () => {
      window.removeEventListener('online', update);
      window.removeEventListener('offline', update);
    };
  }, []);

  // Shown next to "OnlineStatus" in React DevTools.
  useDebugValue(isOnline ? 'Online' : 'Offline');

  return isOnline;
}

function StatusBar() {
  const isOnline = useOnlineStatus();
  return <p>{isOnline ? 'Connected' : 'Reconnecting...'}</p>;
}

function App() {
  return <StatusBar />;
}
```

Selecting `StatusBar` in the Components panel now shows a line like `OnlineStatus: "Online"` instead of a bare `OnlineStatus` that you must expand. The page itself renders exactly as it would without the call. (This lesson describes DevTools behaviour from the React documentation; the extension does not run inside the lesson preview, so the label cannot be seen there.)

Notice that the label is a summary, not the raw state. A hook may hold several pieces of state — a status, a retry count, a timestamp — and the debug value is your chance to say what a developer actually wants to know at a glance.

## Deferring expensive formatting

`useDebugValue` is called on every render, like any hook. If producing the label is costly — formatting a date, serialising a large object — that cost is paid on every render even when nobody has DevTools open. The second argument fixes that:

```jsx title="DeferredFormat.jsx"
function useLastSaved(savedAt) {
  // The formatter runs only when DevTools inspects this component.
  useDebugValue(savedAt, (date) => `saved ${date.toISOString()}`);
  return savedAt;
}

function Editor() {
  const [savedAt, setSavedAt] = useState(() => new Date());
  const last = useLastSaved(savedAt);
  return (
    <>
      <button onClick={() => setSavedAt(new Date())}>Save</button>
      <p>Last saved at {last.toLocaleTimeString()}</p>
    </>
  );
}

function App() {
  return <Editor />;
}
```

React stores the raw `savedAt` value cheaply, and only calls the formatter when the DevTools extension actually inspects the hooks of this component. Passing a cheap value and a formatter is the right shape whenever the label needs any real work; for a string or boolean you already have, the one-argument form is fine.

## How it works internally

In a normal render, `useDebugValue` is close to a no-op: React's hook dispatcher records nothing useful and moves on. It does not occupy a state slot that affects rendering, so adding or removing it does not change behaviour. When you inspect a component, DevTools re-runs the component's hooks with a special inspecting dispatcher that records each hook call; when it meets a `useDebugValue` call, it attaches the value (passed through the formatter, if any) to the custom hook that contains it. That is also why the formatter costs nothing until inspection: it is only invoked by that inspection pass.

Because DevTools groups hooks by the custom hook they were called from, `useDebugValue` labels the **custom hook it is called in**. Calling it directly in a component body has no custom hook to attach to, and the documentation recommends against it.

## When to use it

The React documentation is explicit that most custom hooks do not need a debug value. It earns its place in hooks that are:

| Good candidates | Usually not worth it |
|---|---|
| Shared library hooks used across many components (`useMediaQuery`, `useAuth`) | One-off hooks used by a single component |
| Hooks whose internal state is complex or derived | Hooks wrapping a single `useState` whose value already shows |
| Hooks whose useful summary differs from their raw state | Component bodies (no custom hook to label) |

Library authors often use it to show the key a cache hook is tracking, or the status of a subscription (`"connected"`, `"retrying in 4s"`).

## Common mistakes

**Expecting console or UI output.** `useDebugValue` writes nowhere except DevTools. For temporary debugging, a `console.log` is quicker; for permanent insight into a shared hook, `useDebugValue` is cleaner.

**Expensive work in the first argument.** `useDebugValue(JSON.stringify(bigObject))` serialises on every render in every environment. Pass `bigObject` and a formatter instead.

**Calling it conditionally.** It is a hook, so the rules of hooks apply ([[b4-rules-of-hooks]]): call it at the top level of the custom hook, every time.

**Putting it in every hook.** Labels on trivial hooks add noise to the DevTools pane and to the code.

## Interview perspective

This hook is rarely asked about directly, but it shows up in questions about building reusable hooks. A good answer says that `useDebugValue` labels a custom hook in React DevTools, has no runtime effect, accepts a formatter so the label is computed only when inspected, and is worth adding mainly in shared or library hooks.

## Practice

1. Add a debug value to a `useWindowSize` hook that shows `"1280x720"` rather than an object.
2. Write a `useFetchStatus(url)` hook that tracks `idle | loading | success | error` and labels itself with the status and URL using the formatter form.

```quiz
Q: What is the purpose of the second argument to useDebugValue?
- [ ] It sets the hook's name in DevTools
- [x] It formats the value only when DevTools inspects the component, avoiding work on normal renders
- [ ] It decides whether the value is logged to the console
- [ ] It makes the label appear in production builds
> The formatter is called lazily by DevTools' inspection pass. Without it, any formatting expression in the first argument runs on every render, whether or not anyone is looking.
```

## Quick revision {#quick-revision}

- `useDebugValue(value, format?)` adds a label to a custom hook in React DevTools; no effect on rendering.
- Appears next to the custom hook's name in the Components panel, e.g. `OnlineStatus: "Online"`.
- `format` runs only during DevTools inspection — use it for anything costly to compute.
- Call it at the top level of a custom hook; not useful in component bodies.
- Worth it for shared/library hooks with complex state; skip for trivial or one-off hooks.

## Key takeaways {#key-takeaways}

- useDebugValue is a developer-experience tool: it makes custom hooks readable in React DevTools.
- It never changes behaviour, so it is safe to add and remove.
- Pass raw data plus a formatter when the label is expensive to produce.
- Reserve it for hooks other developers will inspect often.
