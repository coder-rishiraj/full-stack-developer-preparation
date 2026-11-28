---
summary: React Compiler is a build-time tool that rewrites your components and hooks so React reuses values, functions and JSX whose inputs have not changed. You will learn what the compiler is, how it decides what to memoize, how to set it up and adopt it gradually, and what your code must do for it to work.
difficulty: advanced
minutes: 45
objectives:
  - Explain what problem React Compiler solves and why it works at build time rather than at runtime
  - Describe how automatic memoization caches values per component instance and when it recomputes
  - Set up the compiler with a bundler and the ESLint rules, and adopt it incrementally with directives
  - Identify code patterns that make the compiler skip a component or produce surprising behaviour
  - Decide when manual memo, useMemo and useCallback are still worth writing
---

## Introduction

When a React component's state changes, React calls the component function again, and by default it also re-renders every child the component renders. That is usually fast. It becomes slow when a component recomputes something expensive on every render, or when it re-renders a large subtree whose props did not really change. The traditional fix is **manual memoization**: `useMemo` to cache a computed value, `useCallback` to keep a function's identity stable, and `React.memo` to skip re-rendering a child whose props are unchanged. [[b4-memoization-perf]] covers these tools.

Manual memoization works, but it is a tax. Every `useMemo` needs a correct dependency array; one missing dependency is a stale-value bug, one unnecessary dependency makes the cache useless. A single inline object or arrow function passed to a `memo` child silently defeats it. Teams either memoize everything defensively, cluttering the code, or memoize nothing until something is slow.

**React Compiler** removes most of that tax. It is a build-time tool — a Babel plugin, `babel-plugin-react-compiler` — that reads your components and hooks, works out which values depend on which inputs, and rewrites the code so that each value is recomputed only when its inputs change. Version 1.0 was released as stable in October 2025, after running in production at Meta (including Instagram and the Quest Store) for over a year. It is a separate package from React itself; it works best with React 19 and also supports React 17 and 18.

This lesson focuses on what the compiler is, how its memoization works, and how to adopt it. The companion lesson [[b4-react-compiler-performance]] goes deeper on measuring its performance effect with the Profiler.

## Before you start

- **Rendering and re-rendering** — [[b4-rendering-lifecycle]] and [[b4-performance-model]]. You need to know why a parent re-render re-runs its children.
- **Manual memoization** — [[b4-usememo]], [[b4-usecallback]] and [[b4-react-memo]], because the compiler automates exactly these.
- **Referential equality** — [[b4-referential-equality]]. `{}` is never `===` to another `{}`, which is why new objects and functions break memoization.
- **Pure rendering** — [[b4-pure-rendering]]. The compiler assumes components are pure; the Rules of React are covered in [[b4-modern-react-rules]].

## The intuition

Imagine a spreadsheet. Cell `C1` contains `=A1 * B1`. When you edit `A1`, the spreadsheet recalculates `C1`, but it does not recalculate cells that do not depend on `A1`. You never wrote "only recompute C1 if A1 or B1 changed"; the spreadsheet derived that from the formula.

React without memoization is a spreadsheet that recalculates every cell on every edit. Manual memoization is you writing the dependency list for each cell by hand. React Compiler is the spreadsheet engine: it reads the formulas (your component code), derives the dependencies, and recalculates only what is affected.

The analogy has a limit: the compiler compares inputs by identity (`Object.is`), not by contents. An array that is rebuilt with the same items counts as changed. A spreadsheet compares values.

## What the compiler is

The compiler runs during your build, before the code reaches the browser. It looks only at functions it identifies as **components** (named with a capital letter, returning JSX) and **hooks** (named `use…`). For each one, it:

1. Parses the function into an intermediate representation and analyses data flow: which values are derived from which props, state and other values.
2. Checks that the code follows the **Rules of React** — no mutation of props or state, no reading refs during render, hooks called unconditionally, and so on.
3. If it can prove the function is safe, it inserts caching code; if not, it **skips** that function and leaves it unchanged. Skipping is safe: the component behaves exactly as before, just without automatic memoization.

Working at build time matters. A runtime approach would have to compare every value on every render, which costs time, and cannot see the structure of your code. A compiler sees the whole function and can memoize at a finer grain than you would write by hand, including after early returns and inside conditions, where hooks such as `useMemo` are not allowed.

## Automatic Memoization {#b4-automatic-memoization}

**Automatic memoization** is the compiler's core transformation: it groups the computations inside a component or hook into **reactive scopes**, stores each scope's results in a per-instance cache, and on the next render reuses the cached results when the scope's inputs are the same (by `Object.is`).

### A component before and after

Consider this component:

```jsx title="TodoList.jsx"
function TodoList({ todos, filter, onToggle }) {
  const visible = todos.filter(
    (t) => filter === 'all' || t.done === (filter === 'done'),
  );
  const handleClear = () => onToggle(null);

  return (
    <section>
      <Header count={visible.length} onClear={handleClear} />
      <ul>
        {visible.map((t) => <Item key={t.text} todo={t} onToggle={onToggle} />)}
      </ul>
    </section>
  );
}
```

Without the compiler, every render recomputes `visible`, creates a new `handleClear` function, and creates new JSX for `<Header>` and the list, so `Header` re-renders even if `memo`-wrapped (its `onClear` prop is a new function each time).

The compiler's output is conceptually like this simplified sketch (the real output uses a hook named `_c` from `react/compiler-runtime` and finer-grained scopes):

```jsx title="TodoList (compiled, simplified)"
function TodoList({ todos, filter, onToggle }) {
  const $ = _c(7); // a cache array with 7 slots, kept per component instance

  let visible;
  if ($[0] !== todos || $[1] !== filter) {
    visible = todos.filter((t) => filter === 'all' || t.done === (filter === 'done'));
    $[0] = todos; $[1] = filter; $[2] = visible;
  } else {
    visible = $[2];
  }

  let header;
  if ($[3] !== visible.length || $[4] !== onToggle) {
    header = <Header count={visible.length} onClear={() => onToggle(null)} />;
    $[3] = visible.length; $[4] = onToggle; $[5] = header;
  } else {
    header = $[5];
  }
  // ...the list JSX is cached the same way, keyed on visible and onToggle
}
```

Three things to notice. First, each cached value has **exactly the dependencies it uses**: `visible` depends on `todos` and `filter`, nothing else. The compiler derived this; nobody wrote a dependency array. Second, the **JSX itself is cached**: if the inputs are unchanged, `header` is the same element object as last time, and React skips re-rendering `Header` entirely, because an identical element means identical props. That is the effect of `React.memo` without writing `memo`. Third, the inline arrow `() => onToggle(null)` is fine: it is created inside the cached scope, so it is recreated only when `onToggle` changes.

### What "same inputs" means

The comparison is `!==`, which is identity, not deep equality. You can see the consequence with a hand-written imitation of one cache scope in plain JavaScript:

```js title="cache-scope.mjs"
// A hand-written imitation of what the compiler does for one component.
const slots = new Array(4).fill(Symbol.for('empty'));
let computeCount = 0;

function TodoList({ todos, filter }) {
  let visible;
  if (slots[0] !== todos || slots[1] !== filter) {
    computeCount++;
    visible = todos.filter((t) => filter === 'all' || t.done === (filter === 'done'));
    slots[0] = todos; slots[1] = filter; slots[2] = visible;
  } else {
    visible = slots[2];
  }
  return visible;
}

const todos = [{ text: 'a', done: true }, { text: 'b', done: false }];
const r1 = TodoList({ todos, filter: 'done' });
const r2 = TodoList({ todos, filter: 'done' });            // same inputs
const r3 = TodoList({ todos: [...todos], filter: 'done' }); // new array, same contents
console.log(r1 === r2, r2 === r3, 'computed', computeCount, 'times');
```

```output
true false computed 2 times
```

The second call reused the cached array (`r1 === r2`). The third passed a *copy* of the same items, which is a different array, so the filter ran again and returned a new array. This is why immutable updates matter: when data really changes you create new objects, and when it does not you keep the old ones, so identity tracks change. See [[b4-state-immutability]].

### What it memoizes, and what it does not

The compiler memoizes values computed during render (derived data, objects, arrays, functions) and JSX. It does **not**:

- memoize across component instances — each instance has its own cache, as with `useMemo`;
- cache the results of calls to functions defined outside components (for example `computeTax(cart)` is recomputed when `cart` changes, as you would expect, but two components calling it with the same `cart` do not share a result);
- make a slow component fast when its inputs really change — if `todos` changes on every keystroke, the filter runs on every keystroke;
- change effect behaviour — it does not add or remove effect dependencies.

Because a cache is per instance and keyed on identity, the compiler's memoization is a **performance optimisation, not a guarantee**. Do not rely on a value being memoized for correctness, any more than you should with `useMemo`.

### Finer than manual memoization

Manual hooks cannot be called after an early return or inside an `if`. The compiler has no such restriction, because the cache slots are fixed at build time. A component that returns early when `isLoading` is true can still have its later computations memoized. The compiler also memoizes things developers rarely bother with, such as the style object `{ padding: 8 }` or a JSX subtree that never changes, which is hoisted out of re-renders entirely.

## Setting it up

The compiler is a Babel plugin. It must run **first** among your Babel plugins, because other transforms can hide the structure it analyses.

```bash
npm install -D babel-plugin-react-compiler@latest
```

How you enable it depends on the tool:

| Tool | How |
|---|---|
| Babel | `plugins: ['babel-plugin-react-compiler']` in `babel.config.js`, listed first |
| Vite (`@vitejs/plugin-react`) | `react({ babel: { plugins: ['babel-plugin-react-compiler'] } })` in `vite.config.js` |
| Next.js | `reactCompiler: true` in `next.config` (stable in Next.js 16; experimental in 15) |
| Expo | Enabled by default for new apps from SDK 54 |

For React 17 or 18, also install `react-compiler-runtime` and set the plugin option `target: '17'` or `'18'`, because the cache hook the compiled code calls is built into React 19 but not earlier versions.

### The ESLint rules

The compiler's analysis is also available as lint rules. From version 6, `eslint-plugin-react-hooks` includes them in its `recommended` preset (the earlier separate `eslint-plugin-react-compiler` package is no longer needed). The rules report code that breaks the Rules of React — mutating props, reading `ref.current` during render, setting state during render, and similar — which are exactly the patterns that make the compiler skip a component. Teams usually enable the lint rules first, fix violations, and then turn on the compiler. The rules are useful even if you never enable the compiler, because they catch real bugs.

### Confirming it worked

React DevTools shows a "Memo ✨" badge next to components the compiler optimised. You can also read the build output: compiled components start with a `_c(...)` call.

## Adopting it gradually

A large codebase need not switch all at once.

**Directives.** A function whose body begins with the string `'use no memo'` is skipped by the compiler. Use it as a temporary escape hatch when a component misbehaves after compilation, and leave a comment saying why. The opposite directive, `'use memo'`, opts a function in.

**Compilation modes.** The `compilationMode` option controls what is compiled. The default, `'infer'`, compiles functions that look like components or hooks. `'annotation'` compiles only functions marked `'use memo'`, which is a cautious way to start: opt in a few components, verify, expand.

**Directories.** You can restrict the Babel plugin to certain paths with your bundler's include/exclude configuration and widen the set as you gain confidence.

**Bail-out reporting.** By default the compiler quietly skips functions it cannot prove safe. Its `panicThreshold` option and logger can make it report or fail on those, which helps you find code to fix.

A sensible rollout: enable the lint rules, fix the reported violations, enable the compiler for one directory, run tests and click through the app, compare Profiler recordings, then expand.

## How it works internally

```mermaid title="From source to memoized output"
flowchart LR
  A["Component source"] --> B["Parse to HIR (control-flow graph)"]
  B --> C["SSA and type inference"]
  C --> D["Validate Rules of React"]
  D -- "violation found" --> E["Skip: emit original code"]
  D -- "safe" --> F["Infer reactive scopes and dependencies"]
  F --> G["Emit code with _c cache slots"]
```

The compiler lowers each function into a **High-level Intermediate Representation (HIR)**, a control-flow graph that represents every branch and loop explicitly. It converts that into **Static Single Assignment (SSA)** form, where each variable is assigned exactly once, which makes "which values flow into which" easy to compute. It then infers which values are **reactive** (derived from props, state or context, and so able to change between renders) and groups instructions that change together into **reactive scopes**. Each scope becomes one `if (inputs changed) { recompute; store } else { reuse }` block, with slots in a cache array that React stores on the component's fiber, as it stores hook state. Values that are not reactive at all — constant JSX, constant objects — are computed once.

The analysis relies on purity. If a component mutated a prop, caching a value derived from that prop would return stale data, so the validation step exists to find such code and skip it.

## In real systems

At Meta, the compiler was rolled out across major apps; the React team reported initial loads and cross-page navigations improving by up to 12% and some interactions becoming more than 2.5 times faster in the Quest Store, with neutral memory usage. Results depend heavily on the app: one with few unnecessary re-renders gains little, while one that passes new objects and callbacks through big trees gains a lot.

In practice, teams that adopt it delete little code at first. Existing `useMemo` and `useCallback` calls are compatible — the compiler analyses them as ordinary code — and the React team advises against removing them in bulk, because some guard effect dependencies and removing them can change when effects fire. New code is written without manual memoization unless profiling says otherwise.

## Trade-offs and alternatives

| | Manual memoization | React Compiler |
|---|---|---|
| Dependencies | Written by hand; can be wrong | Derived by analysis |
| Granularity | One hook per value; not after early returns | Fine-grained, including conditional paths |
| Code noise | High | None in source |
| Build setup | None | Babel plugin; must run first |
| Code that breaks the rules | Still memoized, perhaps wrongly | Skipped (safe, but unoptimised) |
| Control | Exact | Mostly automatic; directives as escape hatch |

The costs are a build dependency, slightly larger output (cache code), and debugging compiled code, though source maps point back to your source. Manual memoization still has a place: when a value is an effect dependency and you need a precise guarantee about when it changes, when a library compares props by identity and you want explicit control, or when the compiler skips a component you cannot yet refactor. Other ways to avoid unnecessary renders — moving state down, passing children instead of rendering them ([[b4-composition]]), splitting contexts — remain good design and help with or without the compiler.

## Common mistakes

**Expecting the compiler to fix slow code.** It removes *unnecessary* recomputation. If inputs truly change on every render, work still happens. Measure with the [[b4-profiler]].

**Mutating during render.** `props.items.sort()` mutates a prop. The compiler skips the component (or, if it cannot detect the mutation through an unusual path, caching may show stale data). Copy first: `[...props.items].sort()` or `toSorted()`.

**Reading `ref.current` during render.** Refs are not reactive inputs; a value derived from them could be cached when it should not be. Read refs in effects and event handlers.

**Removing all `useMemo` calls on day one.** Some protect effect dependencies. Remove them gradually, with tests.

**Leaving `'use no memo'` permanently.** It is a temporary escape hatch. Fix the underlying rule violation and remove it.

**Putting the plugin after other Babel transforms.** It must run first to see the original structure.

## Interview perspective

**"What does React Compiler do?"** It is a build-time Babel plugin that analyses components and hooks, infers the dependencies of every value and JSX element, and inserts per-instance caching so values are recomputed only when their inputs change by identity. It skips code that breaks the Rules of React.

**"Does it make `useMemo` obsolete?"** Mostly for new code. Manual memoization remains an escape hatch, for example to control effect dependencies precisely. Existing calls are compatible.

**"Why build time instead of runtime?"** A compiler sees the whole function, can memoize at fine grain including after early returns, and adds no comparison cost for values that never change. A runtime system would pay to compare everything.

**"What happens with code that mutates props?"** The compiler's validation detects it and skips that component, so it behaves as before without optimisation. The ESLint rules report it.

## Practice

1. Take a component that uses three `useMemo`/`useCallback` calls. Write down the dependency array the compiler would infer for each, and check whether the hand-written arrays were correct.
2. Find a component that mutates a prop or reads `ref.current` in render. Predict what the lint rules report, and fix it.
3. Explain why passing `todos={[...todos]}` from a parent defeats the child's automatic memoization.
4. Plan a rollout for a 200-component app using `compilationMode: 'annotation'`. What would you measure before widening it?

```quiz
Q: How does compiled code decide whether to reuse a cached value?
- [ ] It deep-compares the inputs with the previous render's inputs
- [x] It compares each input with the previous one using identity (`Object.is`-style `!==`)
- [ ] It reuses the value until the component unmounts
- [ ] It asks React DevTools which props changed
> The compiler emits identity comparisons for each scope's inputs. A rebuilt array with the same items counts as changed, which is why immutable updates that keep unchanged objects are important.
```

```quiz
Q: The compiler finds that a component calls `props.items.sort()` during render. What happens?
- [ ] The build fails
- [ ] The compiler rewrites the call to `toSorted()`
- [x] The compiler skips that component, leaving it unoptimised but working as before
- [ ] The compiler memoizes it anyway and the bug is hidden
> Mutating props breaks the Rules of React, so the compiler cannot prove caching is safe. By default it bails out for that function only. The lint rules report the violation so you can fix it.
```

```quiz
Q: Why can the compiler memoize a computation that comes after an early `return`, when `useMemo` cannot be placed there?
- [ ] The compiler converts the component into a class
- [x] Its cache slots are allocated at build time, so they do not depend on the runtime call order that hooks rely on
- [ ] Early returns are removed by the compiler
- [ ] `useMemo` can be placed there too; the rule is only a lint warning
> Hooks are identified by call order, so they must run on every render. The compiler reserves a fixed slot for each scope when it compiles, and the slot is used only when that path runs, which is safe.
```

## Quick revision {#quick-revision}

- React Compiler = `babel-plugin-react-compiler`, build-time; 1.0 stable Oct 2025; React 19 (17/18 via `react-compiler-runtime` + `target`).
- Analyses components (capitalised, return JSX) and hooks (`use…`); validates Rules of React; skips unsafe functions.
- **Automatic memoization**: reactive scopes → per-instance cache (`_c(n)`), recompute when an input `!==` previous.
- Caches derived values, functions, JSX (cached JSX = child skipped, like `memo`); works after early returns/in conditions.
- Does not: deep-compare, share across instances, fix genuinely changing inputs, change effect deps.
- Setup: plugin first in Babel; Vite `babel.plugins`; Next.js `reactCompiler: true`; Expo SDK 54 default.
- Lint: `eslint-plugin-react-hooks` v6+ `recommended` includes compiler rules.
- Adoption: `'use no memo'` (opt out), `'use memo'` (opt in), `compilationMode: 'infer' | 'annotation'`, `panicThreshold`.
- DevTools shows "Memo ✨" on compiled components.
- Keep existing `useMemo`/`useCallback`; remove gradually (effect deps).

## Key takeaways {#key-takeaways}

- React Compiler automates `useMemo`, `useCallback` and `memo` by analysing your code at build time.
- It caches each value with exactly the inputs it uses, comparing them by identity.
- Pure components that follow the Rules of React get optimised; others are skipped safely.
- Adopt it with the lint rules first, then gradually with directives or annotation mode, measuring as you go.
- It removes unnecessary work, not necessary work; good component design and profiling still matter.
