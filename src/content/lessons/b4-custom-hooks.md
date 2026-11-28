---
summary: A custom hook is a function whose name starts with `use` and that calls other hooks, letting several components share the same stateful logic without sharing state. You will learn how to extract one, why each caller gets its own state, how to design a hook's inputs and return value, and how to build larger hooks out of smaller ones.
difficulty: intermediate
minutes: 55
objectives:
  - Explain what a custom hook is and why each component that calls it gets independent state
  - Extract duplicated state-and-effect logic from components into a correctly named custom hook
  - Design a hook's inputs, return shape and effect dependencies so callers cannot easily misuse it
  - Compose small hooks into larger ones by passing one hook's output into another's input
  - Choose between a custom hook, a plain function, context and an external store for a piece of logic
---

## Introduction

Imagine two components in the same app: a status bar that shows "Offline" when the network drops, and a "Save" button that disables itself while offline. Both need the same thing — a boolean that tracks `navigator.onLine` and updates when the browser fires `online` or `offline` events. Written directly inside each component, that is a `useState`, a `useEffect`, two event listeners and a cleanup function, copied twice. When someone later fixes a bug in one copy, the other keeps it.

With ordinary JavaScript you would pull duplicated code into a function. The difficulty is that this code *calls hooks*, and hooks may only be called while React is rendering a component. A **custom hook** is the answer React gives: a JavaScript function whose name starts with `use` and which calls other hooks. Because a component calls it during render, the hooks inside it run as if they had been written in the component directly.

```jsx title="OnlineStatus.jsx"
function useOnlineStatus() {
  const [isOnline, setIsOnline] = useState(() => navigator.onLine);

  useEffect(() => {
    const goOnline = () => setIsOnline(true);
    const goOffline = () => setIsOnline(false);
    window.addEventListener('online', goOnline);
    window.addEventListener('offline', goOffline);
    // Remove the listeners when the component unmounts, or they leak.
    return () => {
      window.removeEventListener('online', goOnline);
      window.removeEventListener('offline', goOffline);
    };
  }, []);

  return isOnline;
}

function StatusBar() {
  const isOnline = useOnlineStatus();
  return <p>{isOnline ? 'Online' : 'Offline'}</p>;
}

function SaveButton() {
  const isOnline = useOnlineStatus();
  return <button disabled={!isOnline}>{isOnline ? 'Save' : 'Reconnecting…'}</button>;
}

function App() {
  return (
    <>
      <StatusBar />
      <SaveButton />
    </>
  );
}
```

Both components now read like a description of *what* they need ("the online status") rather than *how* it is obtained. The listener logic lives in one place, has one cleanup, and can be tested once. Custom hooks are how almost all reusable React logic is shipped today: `useQuery` from TanStack Query, `useForm` from React Hook Form, `useNavigate` from React Router and `useSelector` from React Redux are all custom hooks built from the same built-in hooks you use.

> [!NOTE] Running this example
> The preview runs in a browser, so `navigator.onLine` is real. To see the label change, use your browser's developer tools to switch the network to "Offline". That interaction was not run while writing this lesson; the behaviour follows the HTML specification for the `online` and `offline` events.

## Before you start

- **The Rules of Hooks** — hooks are called at the top level of a component, in the same order on every render. See [[b4-rules-of-hooks]] and [[b4-hook-call-order]].
- **`useState`** — how a component stores a value between renders. See [[b4-usestate]].
- **`useEffect` and cleanup** — synchronising with something outside React and undoing it. See [[b4-useeffect]] and [[b4-effect-cleanup]].
- **Closures** — a function keeps access to the variables of the call that created it, which is why callbacks can go stale. See [[b1-closures]] and [[b4-stale-closures]].

## The intuition: sharing a recipe, not a pot

Think of a custom hook as a **recipe**. Two cooks following the same recipe each make their own pot of soup; tasting one pot tells you nothing about the other. A custom hook shares *instructions* for creating state and effects. Every component that calls it follows those instructions and ends up with its own state, its own effects and its own cleanup.

This is the single most misunderstood point about custom hooks. Calling `useOnlineStatus()` in `StatusBar` and in `SaveButton` does **not** create one shared boolean. It creates two `useState` slots, one in each component, and registers two pairs of event listeners. They agree only because they listen to the same browser events. If you want two components to see *the same* piece of state — one changes it, the other sees the change — a custom hook alone cannot do it. You need the state to live somewhere both can reach: a common parent ([[b4-lifting-state]]), context ([[b4-context-api]]) or an external store. A custom hook is often the *interface* to that shared place, but it is not the place itself.

The analogy stops in one spot: a recipe is followed once, but a custom hook runs again on every render of its component. Each run reads the state React stored for that component and returns fresh values, the same way the component's own body does.

## What makes a function a custom hook

A custom hook has exactly two defining properties.

First, **it calls at least one hook** — a built-in like `useState`, `useEffect`, `useContext` or `useRef`, or another custom hook. If a function calls no hooks, it is an ordinary helper and should be named like one (`formatPrice`, not `useFormatPrice`). Giving it a `use` name would impose the Rules of Hooks on its callers for nothing: they could no longer call it inside a loop or a condition.

Second, **its name starts with `use` followed by a capital letter**: `useOnlineStatus`, `useFetch`, `useWindowSize`. React itself does not check the name at runtime. The name is a contract read by people and by tooling. The `eslint-plugin-react-hooks` rules treat any `use`-prefixed function as a hook, so they check that it is only called at the top level of components and other hooks, and they check its own body for conditional hook calls and missing effect dependencies. The React Compiler ([[b4-react-compiler]]) relies on the same convention. A function named `getOnlineStatus` that secretly calls `useState` would escape all of those checks.

Because a custom hook is called during render, it inherits every rule that applies to hooks:

| Allowed | Not allowed |
|---|---|
| Call it at the top level of a function component | Call it inside `if`, a loop, or after an early `return` |
| Call it at the top level of another custom hook | Call it inside an event handler, `useEffect` callback or `useMemo` callback |
| Return anything: a value, a tuple, an object, functions | Call it from a class component or a plain helper function |

The reason is the mechanism described next.

## How it works internally

React does not know custom hooks exist. When your component calls `useOnlineStatus()`, JavaScript simply calls a function, and that function calls `useState` and `useEffect`. From React's point of view, the component called `useState` and then `useEffect`, exactly as if they were written inline.

React stores a component's hook data on its **fiber** — the internal object that represents one mounted instance of a component ([[b4-fiber]]). The hooks are kept as an ordered list. On the first render, each hook call appends an entry; on later renders, each call reads the next entry in order. React identifies a hook by its **position in that list**, not by its name or by which function called it. This is the whole reason for the Rules of Hooks ([[b4-hooks-model]]).

```mermaid title="Hook slots on one component's fiber"
flowchart LR
  C["SearchPage render"] --> H1["slot 0: useState query"]
  H1 --> H2["slot 1: useState isOnline (from useOnlineStatus)"]
  H2 --> H3["slot 2: useEffect listeners (from useOnlineStatus)"]
  H3 --> H4["slot 3: useRef inputRef"]
```

Three consequences follow directly.

- **State is per component instance.** Each mounted component has its own fiber and therefore its own list. Two components calling the same hook get two lists, so two independent states. The same component rendered twice (two `<StatusBar />` elements) also gets two.
- **A custom hook's internal calls are part of the caller's order.** If `useOnlineStatus` sometimes called `useEffect` and sometimes did not, every slot after it in the component would shift and read the wrong data. That is why the rule "no conditional hook calls" applies inside custom hooks too.
- **There is no extra cost for the abstraction.** Extracting a hook adds a function call, not a new React concept, component or re-render. A component using a custom hook renders exactly when it would have with the code inlined: when its own state (including state created inside the hook) or its props or a context it reads change.

The independence of state is easy to check with a counter hook used in two places:

```jsx title="IndependentCounters.jsx"
function useCounter(initial = 0) {
  const [count, setCount] = useState(initial);
  const increment = () => setCount(c => c + 1);
  return { count, increment };
}

function Counter({ label }) {
  const { count, increment } = useCounter();
  console.log(`${label} rendered with ${count}`);
  return <button onClick={increment}>{label}: {count}</button>;
}

function App() {
  return (
    <>
      <Counter label="A" />
      <Counter label="B" />
    </>
  );
}
```

```output
A rendered with 0
B rendered with 0
```

Click "A" once and only A renders again:

```output
A rendered with 1
```

B's count is still 0 and B does not render. Each `Counter` owns its own `useState` slot; `useCounter` is only the code that created it. (In development under Strict Mode, React renders each component twice on mount, so you may see each initial line twice; see [[b4-strict-mode-double-run]].)

## Extracting a hook step by step

The safest way to write a custom hook is to start from working code inside a component and move it out. Here is a component that loads a user's profile:

```jsx title="Before.jsx"
function Profile({ userId }) {
  const [user, setUser] = useState(null);
  const [error, setError] = useState(null);

  useEffect(() => {
    let ignore = false;
    setUser(null);
    setError(null);
    fetch(`/api/users/${userId}`)
      .then(res => {
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return res.json();
      })
      .then(data => { if (!ignore) setUser(data); })
      .catch(err => { if (!ignore) setError(err); });
    return () => { ignore = true; };
  }, [userId]);

  if (error) return <p>Could not load profile.</p>;
  if (!user) return <p>Loading…</p>;
  return <h2>{user.name}</h2>;
}
```

The extraction follows four steps.

1. **Find the boundary.** The state (`user`, `error`) and the effect form one unit: the effect writes the state and nothing else does. The JSX only reads them. That unit is the hook.
2. **Identify the inputs.** The block reads `userId` from outside. Anything the block reads from the component becomes a parameter. Making the URL the parameter, rather than `userId`, makes the hook reusable for any JSON endpoint.
3. **Identify the outputs.** The JSX needs `user` and `error`. Return them. Here an object is clearer than a tuple because there are two unrelated values.
4. **Keep the dependencies honest.** Inside the hook, the effect now reads `url`, so `url` goes in its dependency array.

```jsx title="useJson.jsx"
function useJson(url) {
  const [data, setData] = useState(null);
  const [error, setError] = useState(null);

  useEffect(() => {
    let ignore = false;
    setData(null);
    setError(null);
    fetch(url)
      .then(res => {
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return res.json();
      })
      .then(json => { if (!ignore) setData(json); })
      .catch(err => { if (!ignore) setError(err); });
    // A response for an old url must not overwrite the current one.
    return () => { ignore = true; };
  }, [url]);

  return { data, error, isLoading: data === null && error === null };
}

function Profile({ userId }) {
  const { data: user, error, isLoading } = useJson(`/api/users/${userId}`);
  if (error) return <p>Could not load profile.</p>;
  if (isLoading) return <p>Loading…</p>;
  return <h2>{user.name}</h2>;
}
```

`Profile` is now four lines of logic. Notice what the hook does *not* do: it does not render anything, and it does not decide what "Loading…" looks like. Keeping presentation in components and behaviour in hooks is what lets the same hook serve a page, a sidebar and a test.

The `ignore` flag deserves a word. If `userId` changes from 1 to 2 quickly, the request for user 1 might finish *after* the request for user 2. Without the flag, the stale response would overwrite the correct one. React runs the cleanup of the old effect before starting the new one, so the old request's callbacks see `ignore === true` and do nothing ([[b4-effect-race-conditions]]). An `AbortController` achieves the same and also cancels the network request; if you use one, treat the resulting `AbortError` as "ignore", not as an error, or the hook will briefly show an error state every time the URL changes.

> [!TIP] Hook or plain function?
> Ask whether the code needs React to remember something or to run something after render. If it calls `useState`, `useEffect`, `useContext`, `useRef` or another hook, it is a hook. If it only computes a value from its arguments — formatting a date, filtering a list — it is a plain function, and it is easier to use and test as one.

## Designing good custom hooks {#b4-designing-custom-hooks}

Designing a custom hook means deciding its **name, inputs, return value and behaviour over time** so that callers can use it correctly without reading its body. A hook is an Application Programming Interface (API) like any other function, with one extra dimension: it runs on every render, so how its outputs change between renders is part of its contract. A well-designed hook reads like a sentence at the call site — `const isOnline = useOnlineStatus()` — and is hard to misuse.

### Name it after what it gives you

A hook's name should describe its purpose or result, not its implementation or when it runs. `useOnlineStatus`, `useChatRoom(roomId)`, `useDebouncedValue(text, 300)` and `useMediaQuery('(min-width: 768px)')` each tell the reader what they get. Names like `useMount`, `useEffectOnce` or `useUpdateEffect` describe *lifecycle timing* instead. The React team advises against such wrappers, because they hide the dependency array from the linter and push code back towards "run this on mount" thinking, which breaks when props change. A `useMount(() => connect(roomId))` never reconnects when `roomId` changes, and the lint rule cannot warn you because the dependency array is buried inside `useMount`. Prefer a hook that names the synchronisation — `useChatRoom(roomId)` — with an honest `useEffect` and `[roomId]` inside.

### Keep one responsibility

A hook should do one job. `useUserDashboard()` that fetches the user, subscribes to notifications, tracks window size and manages a modal's open state is a component's whole body moved into another file. Every caller pays for all four behaviours, and changing one risks the others. Split it into `useUser`, `useNotifications`, `useWindowSize` and a local `useState` for the modal, then combine only what each component needs (the next section shows how). A practical test: if you cannot describe the hook in one short sentence without "and", it is probably two hooks.

### Choose the return shape for the caller

There is no required return type. Pick the shape that makes the call site clearest.

| Shape | Use when | Example |
|---|---|---|
| Single value | There is one result | `const isOnline = useOnlineStatus()` |
| Tuple `[value, setter]` | Two closely paired values, often used several times per component with different names | `const [isOpen, toggleOpen] = useToggle()` |
| Object | Three or more values, or values the caller may want only some of | `const { data, error, isLoading } = useJson(url)` |

Tuples mirror `useState` and are easy to rename (`const [a, setA] = …; const [b, setB] = …`), but positions carry no meaning, so they become confusing beyond two items. Objects are self-describing and let you add fields later without breaking callers. In TypeScript, return a tuple `as const` so its type is `readonly [boolean, () => void]` rather than `(boolean | (() => void))[]`.

### Make inputs reactive, and expect them to change

Every argument a hook receives can be different on the next render. A well-designed hook treats arguments as **reactive values**: if an effect inside reads one, it is in that effect's dependency array, and the hook re-synchronises when it changes. `useJson(url)` refetches when `url` changes; `useChatRoom(roomId)` disconnects from the old room and connects to the new one. A hook that reads an argument only on the first render (for example, by leaving it out of the dependencies) silently ignores later changes, which is a bug that looks like it works until the prop changes.

When an argument is meant to be used only once, say so in its name, as React does with `useState(initialValue)`: `useCounter(initialCount)` documents that later values of `initialCount` are ignored.

### Be careful with object and function arguments

Objects and functions created during render are new on every render ([[b4-referential-equality]]). Suppose a variant of `useJson`, here called `useJson2`, takes an options object instead of a URL. If a hook puts such an argument in an effect's dependency array, the effect re-runs on every render:

```jsx title="Unstable.jsx"
// Caller creates a new options object on every render.
const { data } = useJson2({ url: '/api/items', page });
```

Two fixes are common. Accept primitives where possible (`useJson2(url, page)`), so dependencies compare by value. Or, inside the hook, depend on the primitive fields (`[options.url, options.page]`) rather than on the object.

Callback arguments are a special case. Consider `useInterval(callback, delay)`. The caller passes a new arrow function every render. If the effect depends on `callback`, the interval is torn down and recreated each render; if it leaves `callback` out, the interval keeps calling the *first* callback, which sees stale state. React 19.2 added `useEffectEvent` for this: it wraps a function so an effect can call the latest version without listing it as a dependency.

```jsx title="useInterval.jsx"
function useInterval(callback, delay) {
  // Always calls the most recent callback, but is not a reactive dependency.
  const onTick = useEffectEvent(callback);

  useEffect(() => {
    if (delay === null) return; // null pauses the interval
    const id = setInterval(() => onTick(), delay);
    return () => clearInterval(id);
  }, [delay]);
}

function Clock() {
  const [seconds, setSeconds] = useState(0);
  const [running, setRunning] = useState(true);
  useInterval(() => setSeconds(seconds + 1), running ? 1000 : null);
  return (
    <button onClick={() => setRunning(r => !r)}>
      {seconds}s — {running ? 'pause' : 'resume'}
    </button>
  );
}

function App() {
  return <Clock />;
}
```

The interval is created once per `delay` value, yet each tick runs the callback from the latest render, so `seconds + 1` is never stale. Pausing changes `delay` to `null`, which re-runs the effect and clears the timer. Functions returned by `useEffectEvent` may only be called from inside effects, never during render or passed to other components. On React versions before 19.2, the same pattern is written by storing the callback in a ref that an effect updates after each render ([[b4-useref]]).

### Make returned functions stable when callers will depend on them

The reverse problem applies to functions a hook *returns*. If a hook returns `const toggle = () => setOn(o => !o)`, `toggle` is a new function each render. That is harmless for an `onClick`, but a caller who puts `toggle` in an effect's dependency array or passes it to a `memo` component ([[b4-react-memo]]) will see it change every render. Wrapping returned functions in `useCallback` ([[b4-usecallback]]) — or deriving them from `useReducer`'s `dispatch`, which React keeps stable — gives callers a value they can safely depend on. With the React Compiler enabled, this memoisation is inserted automatically, but writing it by hand in a shared hook is still a reasonable courtesy to callers who do not use the compiler.

### Own your cleanup and document your behaviour

Anything a hook starts — a subscription, timer, listener, socket or request — it must stop in an effect cleanup. The caller cannot do it, because the caller cannot see the resource. In development, Strict Mode mounts, unmounts and remounts each component once to expose missing cleanup ([[b4-strict-mode-double-run]]); a hook that leaks will show duplicated listeners there.

For hooks shared across a team or published as a library, `useDebugValue(label)` shows a label next to the hook in React DevTools ([[b4-usedebugvalue]]), and a short comment stating which arguments are reactive and which outputs are stable saves every caller from reading the implementation.

> [!MISTAKE] Extracting too early
> A hook used in exactly one component, wrapping two lines, adds a file and a jump-to-definition for no reuse. Extract when the logic repeats, when it has a clear name, or when separating it makes the component meaningfully easier to read — not by reflex.

## Hook composition {#b4-hook-composition}

**Hook composition** means building a custom hook by calling other hooks — built-in or custom — and connecting them, usually by passing one hook's output into the next hook's input. It is the reason custom hooks replaced older reuse patterns: hooks combine with ordinary function calls and variables, with no extra components in the tree.

Because every hook runs on every render, composition works like a small data pipeline that re-evaluates top to bottom each time. Here is a search box that should wait until the user stops typing before it fetches. It is built from two small hooks, each useful on its own.

```jsx title="useDebouncedValue.jsx"
function useDebouncedValue(value, delayMs) {
  const [debounced, setDebounced] = useState(value);

  useEffect(() => {
    // Each new value restarts the timer; only a pause lets it fire.
    const id = setTimeout(() => setDebounced(value), delayMs);
    return () => clearTimeout(id);
  }, [value, delayMs]);

  return debounced;
}
```

```jsx title="useSearchResults.jsx"
function useSearchResults(query) {
  const debouncedQuery = useDebouncedValue(query.trim(), 300);
  const url = debouncedQuery
    ? `/api/search?q=${encodeURIComponent(debouncedQuery)}`
    : null;
  const result = useJsonOrIdle(url);
  return { ...result, isStale: query.trim() !== debouncedQuery };
}
```

Trace what happens when the user types "re" quickly and then pauses:

| Render | `query` | `debouncedQuery` | `url` | What runs |
|---|---|---|---|---|
| 1 | `""` | `""` | `null` | No fetch |
| 2 | `"r"` | `""` | `null` | Timer for `"r"` starts |
| 3 | `"re"` | `""` | `null` | Timer for `"r"` cleared, timer for `"re"` starts |
| 4 (300 ms later) | `"re"` | `"re"` | `/api/search?q=re` | Fetch starts |

Each hook sees only its input: `useDebouncedValue` knows nothing about URLs, and the fetching hook knows nothing about typing. `useSearchResults` adds the one piece of glue that belongs to this feature — building the URL and the `isStale` flag. The component using it is a single line.

One detail in this design matters: `useJsonOrIdle` must accept `null` and do nothing. You cannot write `if (debouncedQuery) useJson(url)`, because that would make the number of hook calls depend on the input and break the slot order. **Composition handles "sometimes" by passing a value that tells the inner hook to idle**, never by calling the inner hook conditionally. This is the same reason `useInterval` above takes `delay === null` to pause. The idle-aware fetching hook is `useJson` with an early return in the effect:

```jsx title="useJsonOrIdle.jsx"
function useJsonOrIdle(url) {
  const [data, setData] = useState(null);
  const [error, setError] = useState(null);

  useEffect(() => {
    setData(null);
    setError(null);
    if (url === null) return; // idle: hook is still called, effect does nothing
    let ignore = false;
    fetch(url)
      .then(res => {
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return res.json();
      })
      .then(json => { if (!ignore) setData(json); })
      .catch(err => { if (!ignore) setError(err); });
    return () => { ignore = true; };
  }, [url]);

  return { data, error, isLoading: url !== null && data === null && error === null };
}
```

### Composing with context: the provider-and-hook pair

Composition is also how a hook gives several components access to *shared* state. The state lives in a provider component; a custom hook wraps `useContext` and adds a helpful error:

```jsx title="ThemeContext.jsx"
const ThemeContext = createContext(null);

function ThemeProvider({ children }) {
  const [theme, setTheme] = useState('light');
  return (
    <ThemeContext value={{ theme, setTheme }}>
      {children}
    </ThemeContext>
  );
}

function useTheme() {
  const value = useContext(ThemeContext);
  if (value === null) {
    throw new Error('useTheme must be used inside <ThemeProvider>');
  }
  return value;
}

function ThemeToggle() {
  const { theme, setTheme } = useTheme();
  return (
    <button onClick={() => setTheme(theme === 'light' ? 'dark' : 'light')}>
      Theme: {theme}
    </button>
  );
}

function ThemeLabel() {
  return <p>Current theme is {useTheme().theme}</p>;
}

function App() {
  return (
    <ThemeProvider>
      <ThemeToggle />
      <ThemeLabel />
    </ThemeProvider>
  );
}
```

Clicking the button updates both components, because both read the one `useState` that lives in `ThemeProvider`. The hook did not make the state shared — the provider did. The hook makes the shared state easy and safe to reach, and hides the context object so callers never import it directly. (Rendering `<ThemeContext value=…>` directly as a provider requires React 19; earlier versions use `<ThemeContext.Provider value=…>`. See [[b4-context-api]].)

### Why composition replaced HOCs and render props

Before hooks (React 16.8, 2019), shared logic was packaged as higher-order components ([[b4-higher-order-components]]) or render props ([[b4-render-props]]). Both add components to the tree, so combining three behaviours meant three wrappers — the "wrapper hell" visible in old DevTools trees. HOCs also inject props by name, so two HOCs that both provide `data` collide silently, and it is unclear which wrapper a prop came from. Composed hooks avoid all three problems: no extra components, values arrive in variables you name yourself (`const { data: user } = useUser()`), and the data flow is visible in plain code. HOCs and render props are still used where you genuinely need to wrap rendering — for example, an error boundary must be a component — but for sharing *logic*, hooks are the default.

### Limits of composition

Composition has costs. Deep stacks (`useA` calls `useB` calls `useC` calls `useD`) make it hard to see which effect causes a re-render or a request, so keep the layers few and each one meaningful. Every hook in the chain re-runs on every render of the caller, so expensive computation inside them still needs `useMemo` where it is measurably slow. And composed hooks share their caller's render: a state update anywhere in the stack re-renders the whole component, not just the part that used the hook.

## Testing custom hooks

Because a hook must be called during render, you cannot call `useCounter()` in a test directly — React throws an "Invalid hook call" error. React Testing Library provides `renderHook`, which renders a tiny test component that calls your hook and exposes its latest return value ([[b4-render-hook]], [[b4-testing-hooks]]):

```tsx title="useCounter.test.tsx"
import { renderHook, act } from '@testing-library/react';

test('increments', () => {
  const { result } = renderHook(() => useCounter(5));
  expect(result.current.count).toBe(5);

  // State updates must be wrapped in act so React applies them before we assert.
  act(() => result.current.increment());
  expect(result.current.count).toBe(6);
});
```

`result.current` always holds the value from the most recent render, which is why it is read again after `act`. To test reactive inputs, pass `initialProps` and call `rerender({ ... })` with new arguments. Often the better test is a normal component test that uses the hook the way the app does, because that checks behaviour users see rather than the hook's internal API.

## In real systems

In production React code, custom hooks fall into a handful of families.

- **Data access.** `useQuery` (TanStack Query, [[b4-tanstack-query]]) and `useSWR` add caching, deduplication, retries and revalidation on top of the pattern in `useJson`. Hand-written fetch hooks are fine for learning and small apps; production apps usually adopt one of these libraries rather than reinventing cache invalidation.
- **Browser APIs.** `useMediaQuery`, `useWindowSize`, `useIntersectionObserver`, `useLocalStorage`, `useOnlineStatus`. For values that come from an external source with a subscribe function, `useSyncExternalStore` is the built-in hook designed for this; it avoids tearing during concurrent rendering, so it is a better foundation than `useState` plus `useEffect` for `useOnlineStatus` in a large app.
- **Context consumers.** `useAuth`, `useTheme`, `useCart` — thin wrappers over `useContext` that throw when the provider is missing.
- **Library APIs.** Router hooks (`useNavigate`, `useParams`), state libraries (`useSelector`, Zustand's `useStore`), form libraries (`useForm`). Each is the library's public interface, expressed as a custom hook.

Teams typically keep feature-specific hooks next to the feature (`features/search/useSearchResults.ts`) and only promote genuinely generic ones to a shared `hooks/` folder. [[b4-custom-hook-architecture]] covers that organisation in more depth.

## Trade-offs and alternatives

Custom hooks colocate related state and effects, remove duplicated logic, can be tested in isolation, and add no components to the tree. Their costs are indirection — a reader has to open another file to see what a component does — and hidden dependencies: a hook that reads a context or creates an effect is invisible at the call site except through its name. Over-extraction makes both worse.

| Need | Better tool |
|---|---|
| Pure computation from inputs | A plain function |
| Same logic, independent state per component | A custom hook |
| Same state seen by several components | Lifted state or context, exposed through a custom hook |
| App-wide state with frequent updates or many consumers | An external store (Redux, Zustand), again usually behind hooks |
| Reusing markup and behaviour together | A component |
| Catching render errors | An error boundary component — hooks cannot do it |

## Common mistakes

**Believing the hook's state is global.** Two components calling `useCart()` built on `useState` each have their own empty cart. Fix: hold the cart in a provider or store and make `useCart` read from it.

**Calling a hook conditionally.** `if (isLoggedIn) { const user = useUser(); }` shifts every later hook slot when `isLoggedIn` changes, producing wrong state or a React error. Fix: call the hook unconditionally and pass an argument that tells it to idle (`useUser(isLoggedIn ? id : null)`).

**Calling a hook from an event handler or effect.** `onClick={() => { const data = useJson(url); }}` is not during render, so React throws "Invalid hook call". Fix: call the hook at the top level and use its values or functions inside the handler.

**Omitting cleanup.** A hook that adds a listener or starts a timer without removing it leaks one per mount and, in Strict Mode development, visibly doubles behaviour. Fix: return a cleanup from every effect that starts something.

**Stale closures in returned or received callbacks.** A hook that captures an argument in an effect with `[]` keeps using the first render's value. Fix: list reactive values as dependencies, and use `useEffectEvent` (React 19.2+) or a ref for callbacks that should not restart the effect.

**Naming a non-hook `useSomething`, or a hook `getSomething`.** The first forces needless rules on callers; the second hides real hook calls from the linter. Fix: name by whether the function calls hooks.

**Lifecycle-style hooks.** `useMount`, `useOnUpdate` and similar wrappers hide dependencies and encourage effects that ignore prop changes. Fix: name the hook after what it synchronises with and keep a real dependency array inside.

## Interview perspective

**"What is a custom hook?"** A strong answer: a function named `use…` that calls other hooks to package reusable stateful logic. Then the key point unprompted: it shares logic, not state — every calling component gets its own state because hook data lives on each component's fiber, indexed by call order.

**"Can hooks call hooks?"** Yes; that is all a custom hook is. Mention that the inner calls become part of the caller's hook order, so the Rules of Hooks apply inside the custom hook too.

**"Custom hook versus HOC?"** Hooks compose with plain function calls, add nothing to the component tree, avoid prop-name collisions and make data flow explicit. HOCs remain useful when you must wrap rendering itself.

**"How would you share state between components with a hook?"** Put the state in a provider or external store and expose it through a hook; the hook is the interface, not the storage.

**Follow-ups to prepare for:** how to test a hook (`renderHook` plus `act`), how to avoid stale callbacks inside a hook (dependencies, `useEffectEvent`, refs), and how to handle a request that resolves after the input changed (an ignore flag or `AbortController` in the cleanup). Interviewers notice when a candidate's example hook includes cleanup without being asked.

```quiz
Q: `StatusBar` and `SaveButton` both call `useCounter()`, which uses `useState(0)` internally. `StatusBar` increments its count to 3. What does `SaveButton` see?
- [ ] 3, because both components call the same hook function
- [x] 0, because each component has its own state slot created by the hook
- [ ] 3 after its next re-render, once React syncs the hooks
> Hook state is stored on each component instance's fiber, in the order the component calls hooks. The custom hook only supplies the code that creates the state; it is not a shared container. Sharing needs lifted state, context or a store.
```

```quiz
Q: A search hook should not fetch while the query is empty. Which implementation is correct?
- [ ] `if (query) { return useJson(url); } return { data: null };`
- [ ] Call `useJson(url)` inside a `useEffect` that checks `query`
- [x] Always call `useJsonOrIdle(query ? url : null)`, which skips the request when given `null`
> Hooks must be called the same number of times in the same order every render, so the condition has to move into the hook's input. The first option changes the hook count between renders; the second calls a hook outside render, which React rejects.
```

```quiz
Q: `useInterval(callback, delay)` lists only `[delay]` in its effect and calls `callback` directly. A caller passes `() => setSeconds(seconds + 1)`. What goes wrong?
- [ ] The interval is recreated every render
- [x] The interval keeps calling the first render's callback, so `seconds` stays stuck at 1
- [ ] Nothing, because `setSeconds` is stable
> The effect ran once and captured the first callback, whose closure has `seconds === 0`, so every tick sets 1. Adding `callback` to the dependencies fixes staleness but recreates the timer each render; `useEffectEvent` gives the effect the latest callback without making it a dependency.
```

## Practice

1. Write `useToggle(initial = false)` returning `[value, toggle]` where `toggle` keeps the same identity across renders. Explain why `useReducer` or `useCallback` achieves this.
2. Write `useLocalStorage(key, initialValue)` that reads lazily on first render, writes on change, and responds correctly when `key` changes. What happens if two components use the same key — are they in sync? Why not, and how would the `storage` event or `useSyncExternalStore` change that?
3. Take a component in an app you know that has two `useEffect` blocks for unrelated jobs. Extract each into a named hook and compare how the component reads.
4. Rewrite `useOnlineStatus` with `useSyncExternalStore` and explain what problem that hook solves that `useState` plus `useEffect` does not.
5. Compose `useDebouncedValue` and `useJsonOrIdle` into `useUserLookup(email)` that only fetches once the email contains `@`. Do not call any hook conditionally.

## Quick revision {#quick-revision}

- Custom hook: a function named `useXxx` that calls at least one other hook.
- It shares **logic, not state**; each calling component instance gets its own state and effects.
- Hook data lives on the component's fiber as an ordered list; a custom hook's internal calls are part of the caller's order.
- Rules of Hooks apply inside and around custom hooks: top level only, never conditional, never in handlers or effects, never in classes.
- The `use` prefix is a contract for the linter and the React Compiler, not a runtime check.
- Design: name by purpose, one responsibility, return a value, tuple (two items) or object (three or more).
- Arguments are reactive: include them in effect dependencies; name one-time inputs `initialX`.
- Stale callbacks: `useEffectEvent` (React 19.2+) or a ref; returned functions: `useCallback` or `dispatch` for stable identity.
- Every resource a hook starts must be cleaned up in its effect; fetch hooks ignore or abort stale responses.
- Composition: pass one hook's output into another; express "sometimes" with an idle input such as `null`.
- Shared state: provider or store plus a consumer hook that throws without its provider.
- Test with `renderHook` and `act`; `result.current` is the latest return value.

## Key takeaways {#key-takeaways}

- A custom hook is ordinary JavaScript that calls hooks; React sees only the built-in hooks it reaches, in order, as part of the calling component.
- Every component that calls a custom hook gets its own independent state; sharing state requires a common owner such as a provider or store.
- A good hook is named for what it provides, does one job, treats its arguments as reactive and cleans up everything it starts.
- Composition — feeding one hook's output into another — builds features from small reusable parts without adding components to the tree.
- Conditions belong in a hook's inputs, never around the hook call.
- Extract a hook when logic repeats or deserves a name; keep pure computations as plain functions.
