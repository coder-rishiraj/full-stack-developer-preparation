---
summary: A working mental model of where time goes in a React app — renders, commits and browser work — so you can explain exactly why a component re-rendered and decide, with evidence, whether that render was a problem worth fixing.
difficulty: intermediate
minutes: 45
objectives:
  - Explain the difference between a render, a commit and browser paint, and which one is usually expensive
  - List the four triggers that make a component re-render and trace a re-render back to its trigger
  - Distinguish a necessary render from an unnecessary one and decide when an unnecessary one matters
  - Fix unnecessary renders with structural changes (moving state down, passing children) before reaching for memoization
  - Detect unnecessary renders with logging, React DevTools highlighting and the Profiler
---

## Introduction

A user types into a search box and each keystroke appears a fraction of a second late. Another user opens a dashboard and the page freezes for half a second whenever a filter changes. Neither problem shows up as an error. The code is correct; it is simply doing more work than the screen needs.

React makes UI code easy to write because you describe *what* the screen should look like for the current state, and React works out what to change. The price of that convenience is that React does work you did not explicitly ask for: when state changes, it calls your component functions again to find out what the new UI should be. Most of the time that work is cheap and you never notice it. Performance problems appear when that work becomes large — a component that is slow to render, a list with thousands of rows, or a state change near the top of the tree that makes hundreds of components run again.

This lesson gives you the **performance mental model**: what React actually does on an update, which parts cost time, why a component re-renders, and how to tell a harmless re-render from a wasteful one. Every later performance tool — [[b4-profiler|the Profiler]], [[b4-memoization-perf|memoization]], [[b4-virtualization|virtualization]], [[b4-code-splitting|code splitting]] and [[b4-transitions|transitions]] — is an answer to one of the costs described here. Without the model, those tools get applied by guesswork.

## Before you start

- **State and re-rendering** — `useState`, and the fact that setting state schedules a new render. See [[b4-state]].
- **Rendering lifecycle** — render phase versus commit phase. See [[b4-rendering-lifecycle]] and [[b4-render-phase]].
- **Reconciliation** — how React compares the new element tree to the old one. See [[b4-reconciliation]].
- **Context** — `createContext` and `useContext`. See [[b4-context-api]].

## The intuition

Think of a newspaper that reprints the whole paper whenever any article changes. Reprinting is expensive, so a sensible newspaper does it in two steps. First, an editor reads through every page in the new draft and compares it to yesterday's edition, marking the lines that differ. Second, the printer replaces only the marked lines. The editor's read-through is quick per page, but if the paper has ten thousand pages, or one page contains a table the editor must recalculate by hand, the read-through itself becomes the bottleneck.

React works the same way. The **render phase** is the editor: React calls your components to produce a description of the UI and compares it with the previous description. The **commit phase** is the printer: React applies only the differences to the real DOM. The browser then recalculates layout and paints pixels. A component "re-rendering" means the editor read its page again. It does *not* mean the DOM changed — if the output is identical, the commit for that component does nothing.

The analogy stops working in one place: React does not reread *every* page on each update. It starts from the component whose state changed and walks down from there. Components above it, and in unrelated branches, are skipped. That detail is the key to most of the fixes in this lesson.

## What happens on an update

When you call a state setter, React runs a sequence of steps. Knowing them lets you point at the step that is slow.

1. **Schedule.** `setCount(1)` does not render immediately. It queues an update on that component and asks the scheduler to process it. Several updates in the same event are **batched** into one render (automatic batching, React 18 and later).
2. **Render phase.** React calls the component that owns the state, then — by default — every component it renders, recursively down that subtree. Each call returns new React elements. React reconciles them against the previous elements to decide what changed.
3. **Commit phase.** React applies DOM insertions, updates and removals, attaches refs, then runs layout effects (`useLayoutEffect`) synchronously.
4. **Browser work.** The browser recalculates styles, performs layout, and paints. Passive effects (`useEffect`) run after paint.

```mermaid title="One state update, start to finish"
flowchart LR
  A["setState"] --> B["Render phase: call components, diff elements"]
  B --> C["Commit phase: patch DOM, layout effects"]
  C --> D["Browser: style, layout, paint"]
  D --> E["Passive effects: useEffect"]
```

In a typical React app the render phase is where avoidable cost hides. Commits are already minimal because React only patches what changed. Browser work becomes the bottleneck when the commit touches many DOM nodes — which is why huge lists need [[b4-virtualization|virtualization]] rather than faster rendering.

A useful budget: at 60 frames per second the browser has about **16.7 ms per frame** for JavaScript, layout and paint together. An update whose render plus commit takes 50 ms skips three frames, and the user notices. The [[b3-core-web-vitals|Interaction to Next Paint (INP)]] metric measures exactly this delay between input and the next painted frame.

## Why Components Re-render {#b4-why-rerenders}

A **re-render** is React calling a component function again after its first render (its *mount*) to compute an updated description of its UI. Re-rendering is not a failure; it is how React finds out what changed. To reason about performance, you need to know precisely what causes one. There are four triggers.

### Trigger 1: the component's own state changed

Calling a state setter (from `useState` or `useReducer`) with a new value schedules a re-render of that component. "New" is decided with `Object.is`: if you set the same value the state already holds, React bails out and usually does not re-render the children. This is why mutating an object and then setting it does nothing — `Object.is(obj, obj)` is `true`, so React sees no change (see [[b4-state-immutability]]).

### Trigger 2: the parent re-rendered

This is the trigger that surprises people. **When a component renders, React renders all of its children by default — whether or not their props changed.** React does not compare props unless you opt in with `React.memo`. The reasoning is that comparing props costs time too, and for most small components it is cheaper to call the function than to compare.

The example below makes this visible. Click the button and watch the console.

```jsx title="ParentRerender.jsx"
import { useState, memo } from 'react';

function Child({ label }) {
  console.log(`render Child(${label})`);
  return <p>{label}</p>;
}

const MemoChild = memo(Child);

function App() {
  const [count, setCount] = useState(0);
  console.log(`render App count=${count}`);
  return (
    <div>
      <button onClick={() => setCount(c => c + 1)}>Clicked {count} times</button>
      <Child label="plain" />
      <MemoChild label="memo" />
    </div>
  );
}
```

On mount the console shows `render App count=0`, `render Child(plain)` and `render Child(memo)`. After one click it shows only `render App count=1` and `render Child(plain)` (verified with React 19.2; in development under [[b4-strict-mode]] each render is called twice and DevTools dims the second log). The plain `Child` re-rendered even though its `label` prop was the same string. The memoized child was skipped because `memo` compared its props and found them equal. Neither commit touched the `<p>` elements, because their output did not change.

### Trigger 3: a context it reads changed

A component that calls `useContext(SomeContext)` re-renders when the nearest provider's `value` changes (again compared with `Object.is`). This happens even if the component is wrapped in `memo` and none of its props changed — context updates go straight to the consumers. A provider written as `value={{ user, theme }}` creates a new object on every render of the provider, so *every* consumer re-renders whenever the provider's component renders. [[b4-context-performance]] covers the fixes in depth.

### Trigger 4: a hook it uses forced an update

Custom hooks are part of the component that calls them, so any state inside a custom hook triggers trigger 1 for the caller. The same applies to `useSyncExternalStore` (used by state libraries such as Redux and Zustand): when the external store changes and the selected snapshot differs, the component re-renders.

### What does *not* cause a re-render

Props changing does not cause a re-render on its own. Props can only change because the parent rendered — so "my props changed" is really trigger 2. Mutating a variable, a ref (`ref.current = x`) or an object held in state also does not cause a re-render, because React is never told. This is why the statement "a component re-renders when its props or state change" is a simplification: it re-renders when its state, its context, or its parent's render says so.

| Trigger | Who re-renders | Skipped by `memo`? |
|---|---|---|
| Own state set to a new value | The component and its subtree | Not applicable — it is the source |
| Parent rendered | Every child, recursively | Yes, if props are shallow-equal |
| Context value changed | Every consumer of that context | No |
| External store / custom hook state | The subscribing component and its subtree | Not applicable |

```quiz
Q: A parent component re-renders. Its child receives exactly the same props as before and is not wrapped in `memo`. What happens?
- [ ] React skips the child because its props did not change
- [x] React calls the child function again, but commits no DOM changes if its output is the same
- [ ] React unmounts and remounts the child
- [ ] React throws a warning about wasted renders
> Without `memo`, React does not compare props; rendering a parent renders its children. Re-rendering is not remounting — state is kept, and if the returned elements match, the DOM is untouched. The tempting first answer describes what `memo` adds, not the default.
```

## Necessary and unnecessary renders

A render is **necessary** if its output differs from the previous output — something on screen has to change. A render is **unnecessary** (also called a *wasted* render) if the component ran but produced the same output, so the commit did nothing for it. In the example above, `Child(plain)` re-rendering on every click is unnecessary.

Two facts keep this in proportion. First, unnecessary renders are normal and usually harmless: a component that renders in 0.05 ms can re-render a thousand times a second without anyone noticing. Second, they matter only when they add up — when the component is expensive, when there are many of them (a list of 2,000 rows), or when they happen on a hot path such as every keystroke or every scroll event. Performance work means finding the unnecessary renders that *cost something*, not eliminating all of them.

## Detecting Unnecessary Renders {#b4-unnecessary-renders}

**Detecting unnecessary renders** means finding components that run without changing their output, and tracing each one to the trigger that caused it. The goal is not a count of zero; it is to locate the few wasted renders that make an interaction slow and understand why they happen, because the fix depends on the cause.

### Step 1: reproduce and measure

Start from a concrete complaint — "typing in the filter box lags" — and reproduce it. Guessing which component is slow is unreliable, because the slow part is often a deep child no one thought about. Measure with the React DevTools [[b4-profiler|Profiler]]: record the interaction, then look at which components rendered in each commit and how long each took. Test with a production build where possible, because development builds include extra checks that make everything slower (the Profiler lesson explains how).

### Step 2: see which components render

Three techniques show you what rendered, from crude to precise:

- **Console logging.** A `console.log` at the top of a component body prints on each render. It is quick for one or two components and useless for a large tree. Remember that [[b4-strict-mode]] double-invokes renders in development.
- **Highlight updates.** In [[b4-react-devtools|React DevTools]], the setting "Highlight updates when components render" draws a coloured border around each component as it renders. Typing into a field and seeing the whole page flash is an immediate sign that state lives too high.
- **Profiler with "why did this render?".** With the DevTools setting "Record why each component rendered while profiling" enabled, selecting a component in a recorded commit shows the reason: *the parent component rendered*, *props changed* (with the prop names), *hooks changed* (with the hook index), or *context changed*.

### Step 3: identify the cause and choose the fix

Each cause has a characteristic fix. Prefer the structural fixes first, because they remove the work rather than adding comparison code to skip it.

| Signal from the Profiler | Underlying cause | Fix to try first |
|---|---|---|
| Many siblings render when one input changes | State lives too high in the tree | Move the state down into the component that uses it |
| Expensive child renders when a wrapper's state changes | Child is created by the component that owns the state | Pass the child in as `children` |
| A `memo` component renders with "props changed: style" or "onClick" | A new object or function is created each render | Hoist constants, or `useMemo`/`useCallback` the prop |
| Every consumer renders on any change | Context value is a new object, or one context holds unrelated data | Memoize the value, or split the context |
| A long list re-renders on each keystroke | Whole list owned by the input's parent | Move input state down; memoize rows; virtualize |

### Fix 1: move state down

When state is used by one small part of a component, every change re-renders everything else that component renders. Moving the state into a smaller component limits the re-render to that part. This is ordinary [[b4-state-placement|state placement]] used as a performance tool.

```jsx title="MoveStateDown.jsx"
import { useState } from 'react';

function SlowChart() {
  const start = performance.now();
  while (performance.now() - start < 30) {} // simulate a 30 ms render
  console.log('render SlowChart');
  return <div>chart</div>;
}

// Before: typing re-renders SlowChart on every keystroke.
function PageBefore() {
  const [query, setQuery] = useState('');
  return (
    <>
      <input value={query} onChange={e => setQuery(e.target.value)} />
      <SlowChart />
    </>
  );
}

// After: the input owns its state, so SlowChart is not in the re-rendered subtree.
function SearchBox() {
  const [query, setQuery] = useState('');
  return <input value={query} onChange={e => setQuery(e.target.value)} />;
}

function App() {
  return (
    <>
      <SearchBox />
      <SlowChart />
    </>
  );
}
```

Typing into `PageBefore` would stall each keystroke by about 30 ms. In `App`, only `SearchBox` re-renders, and `SlowChart` renders once on mount. No memoization was needed.

### Fix 2: pass the expensive part as `children`

Sometimes the state must live in a wrapper that surrounds the expensive content — a panel that tracks its own hover colour or scroll position, for instance. If the wrapper *creates* the content (`<Expensive />` inside its own JSX), each wrapper render creates new elements and re-renders it. If the content is created by the wrapper's parent and passed as `children`, the wrapper re-renders with the *same* `children` element object, and React skips that subtree because the element is identical to last time.

```jsx title="ChildrenAsProps.jsx"
import { useState } from 'react';

function Expensive() {
  console.log('render Expensive');
  return <p>expensive content</p>;
}

function ColorBox({ children }) {
  const [hue, setHue] = useState(0);
  console.log(`render ColorBox hue=${hue}`);
  return (
    <div style={{ borderLeft: `8px solid hsl(${hue} 70% 50%)`, paddingLeft: 8 }}>
      <button onClick={() => setHue(h => (h + 40) % 360)}>Change colour</button>
      {children}
    </div>
  );
}

function App() {
  return (
    <ColorBox>
      <Expensive />
    </ColorBox>
  );
}
```

Clicking the button logs only `render ColorBox hue=40`; `Expensive` does not render again (verified with React 19.2). The reason is reconciliation, not magic: `App` did not render, so the `children` prop holds the same element object as before, and React skips work for an element it has already rendered with identical props. If `App` itself re-rendered, it would create a new `<Expensive />` element and `Expensive` would render — the trick limits re-renders to the scope of the state, which is the point.

### Fix 3: stabilise props, then memoize

When the structure cannot change — a parent really does own state that a large list depends on — the remaining tool is to skip children whose props did not change, using `React.memo`, with `useMemo` and `useCallback` to keep object and function props stable. That is the subject of [[b4-memoization-perf]]. It comes third because it adds code that must be maintained and is easy to break by passing one inline object.

> [!MISTAKE] Fixing renders that were never slow
> Wrapping every component in `memo` because "it re-rendered" adds comparison cost to every render and dependency arrays to maintain, and changes nothing a user can feel. Act on renders the Profiler shows to be expensive or frequent on an interaction users complain about.

### Step 4: verify

Record the same interaction again and compare. The fix worked if the commit got shorter or the component disappeared from it. If the numbers did not move, the render you removed was not the bottleneck; undo the change and look again.

```quiz
Q: A `ColorBox` with its own state renders `{children}`. Its parent passes `<Expensive />` as children. Clicking inside `ColorBox` changes its state. Does `Expensive` re-render?
- [ ] Yes, because the parent of `Expensive` in the DOM re-rendered
- [x] No, because `children` is the same element object created by a component that did not re-render
- [ ] Only if `Expensive` is wrapped in `memo`
- [ ] Only in development builds
> The element `<Expensive />` was created by `ColorBox`'s parent, which did not render, so `ColorBox` receives the identical object and React skips it. Where a component sits in the DOM does not matter; who *created* its element does. `memo` is not needed for this optimization.
```

## How it works internally

React keeps its component tree as a tree of **fibers** — one object per component instance, holding its props, state (the hook list) and links to its parent, child and sibling (see [[b4-fiber]]). When an update is scheduled, React marks the fiber that owns the state and every ancestor up to the root as having pending work. During the render phase, React walks down from the root. For each fiber it asks: does this fiber or anything below it have pending work? If neither, the whole subtree is skipped. That is why components above and beside the changed state do not render.

When React reaches a fiber that must be considered, it checks whether it can **bail out**: if the new element is the identical object to the old one (the `children` case), and there is no pending state or context change for that fiber, React reuses the previous result. For a `memo` component it additionally runs the props comparison. If no bailout applies, React calls the component function, reconciles its returned elements with the old child fibers, and continues downward. Effects and DOM mutations found along the way are collected and applied together in the commit.

The point to take away: React's default is "re-render the subtree of the change". Your levers are making the subtree smaller (moving state down), keeping element identity stable (children), adding a comparison (memo), or making individual renders cheaper. [[b4-react-compiler-performance|React Compiler]] (stable since late 2025, opt-in) applies the third lever automatically at build time.

## In real systems

Teams that ship fast React apps rarely sprinkle `memo` everywhere. Instead, they keep fast-changing state — text inputs, hover, animation progress — in small leaf components; they split contexts by update frequency, so a theme context and a frequently changing "current user presence" context do not share consumers; and they use state libraries with selectors (`useSelector` in Redux, Zustand's selector hooks) so that components subscribe to the slice they read. When a list grows past a few hundred complex rows, they virtualize it. Before a release, a performance check usually means recording the main interactions in the Profiler and comparing commit times to a budget.

## Trade-offs and alternatives

Structural fixes cost nothing at runtime, but they can make data flow less obvious when state is split across many small components. Memoization works without restructuring but costs a comparison on every render and breaks silently when someone passes a new object prop. [[b4-transitions|Transitions]] and [[b4-use-deferred-value|`useDeferredValue`]] do not reduce work at all; they let React keep the input responsive while the expensive render happens at lower priority — the right tool when the work is necessary but slow. [[b4-virtualization|Virtualization]] removes work by not rendering off-screen items. Choosing among them starts with knowing which cost you are paying.

## Common mistakes

- **Equating re-render with DOM update.** A re-render that produces the same output commits nothing. Count expensive renders, not renders.
- **Believing props changes cause re-renders.** A child re-renders because its parent rendered; `memo` is what makes props matter.
- **Defining components inside components.** `function Row() {}` declared inside `List` is a new component type on every render, so React unmounts and remounts every row, losing state and doing far more work than a re-render. Declare components at module level.
- **Profiling development builds and trusting the numbers.** Development React is several times slower. Use relative comparisons in development and confirm on a profiling build.
- **New context values on every render.** `value={{ a, b }}` re-renders every consumer whenever the provider's component renders.

## Interview perspective

"Why does a component re-render?" is a staple question. A strong answer names the four triggers, stresses that parent renders cascade by default, and separates render from commit. A typical follow-up is "how would you find and fix a slow interaction?" — answer with the workflow: reproduce, profile, read why each component rendered, apply the structural fix first, memoize if needed, re-measure. Interviewers often probe with the children-as-props example; explain it in terms of element identity. If asked whether to wrap everything in `memo`, explain the comparison cost and mention that React Compiler now automates this where it is adopted.

## Practice

1. Build a page with a text input and a list of 500 items rendered by the same component. Turn on "Highlight updates" in DevTools and type. Then move the input's state into its own component and observe the difference.
2. Create a context provider whose value is `{ user, setUser }` written inline. Add three consumers that log on render, and a sibling button in the provider's component that changes unrelated state. Fix the extra renders two ways: with `useMemo` on the value, and by moving the unrelated state out of the provider.
3. Take the `ColorBox` example and change `App` so it has its own counter state. Predict, then verify, when `Expensive` renders.

## Quick revision {#quick-revision}

- Update pipeline: schedule (batched) → render phase (call components, diff) → commit (patch DOM, layout effects) → browser paint → `useEffect`.
- Re-render triggers: own state changed (`Object.is`), parent rendered, context value changed, external store/custom hook state.
- Default: a render re-renders the whole subtree; props are not compared without `memo`. Context bypasses `memo`.
- Re-render does not mean DOM change; identical output commits nothing.
- Unnecessary render = output unchanged. Matters only when expensive, numerous or on a hot path.
- Detect: console log, DevTools "Highlight updates", Profiler with "Record why each component rendered".
- Fix order: move state down → pass content as `children` → stabilise props + `memo` → virtualize / transitions.
- Budget: ~16.7 ms per frame at 60 fps; INP measures input-to-paint delay.

## Key takeaways {#key-takeaways}

- React re-renders the subtree below a state change by default; that is by design, not a bug.
- A re-render is the render phase running again; the DOM changes only where output differs.
- Four triggers explain every re-render: state, parent, context and external store or hook state.
- Unnecessary renders matter only when they are expensive or frequent, so measure before fixing.
- Structural fixes — moving state down and passing children — remove work without adding comparison code.
- Memoization is the third tool, not the first, and must be verified with the Profiler.
