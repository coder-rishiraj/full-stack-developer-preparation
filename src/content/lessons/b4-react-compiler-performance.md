---
summary: React Compiler is a build-time tool that adds memoization to components and hooks automatically, so unchanged values and JSX are reused instead of recomputed. You will learn what it caches, how it decides, what it needs from your code, and how to measure whether it helped.
difficulty: advanced
minutes: 40
objectives:
  - Explain the re-render problem that manual memoization solves and why manual memoization is error-prone
  - Describe how React Compiler caches values and JSX per component instance
  - Identify code that breaks the Rules of React and is skipped or mis-optimised by the compiler
  - Adopt the compiler incrementally and measure its effect with the Profiler
  - Decide when manual `memo`, `useMemo` and `useCallback` are still needed
---

## Introduction

When a React component's state changes, React calls that component again, and by default every child it renders is called again too, whether or not its props changed. Usually that is cheap. Sometimes it is not: a list of a thousand rows re-rendering on each keystroke, or an expensive filter running on every render, makes interactions feel slow and hurts Interaction to Next Paint.

The traditional fix is **manual memoization**: `React.memo` to skip a child whose props are unchanged, `useMemo` to cache a computed value, and `useCallback` to keep a function's identity stable so a memoized child does not see a "new" prop ([[b4-memoization-perf]]). It works, but it is tedious and fragile: one missing dependency gives stale values, one inline object prop silently defeats a `memo`, and codebases end up with memoization everywhere or nowhere.

**React Compiler** automates this. It is a build-time plugin (Babel, with integrations for Vite, Next.js, Expo and others) that analyses each component and hook and rewrites it to cache values and JSX, recomputing only what depends on inputs that changed. Version 1.0 was released as stable in October 2025. This lesson explains how it works, what it requires, and how to verify its effect with the measurement tools from [[b4-performance-measurement]]. The general introduction to the compiler lives in [[b4-react-compiler]] and [[b4-automatic-memoization]]; this lesson focuses on performance.

## Before you start

- **Why components re-render** — state, props, context and parent renders. See [[b4-why-rerenders]].
- **`memo`, `useMemo`, `useCallback`** — see [[b4-react-memo]], [[b4-usememo]] and [[b4-usecallback]].
- **Pure rendering** — why render functions must not have side effects. See [[b4-pure-rendering]].
- **The React Profiler** — see [[b4-profiler]].

## The intuition

Imagine a chef who rewrites the whole menu board every time any single dish's price changes. Manual memoization is the chef keeping sticky notes: "only rewrite the pasta line if the pasta price changed". It works if every note is right, but the chef must remember to write and update each one. The compiler is an assistant who reads the recipe once, before service, works out exactly which line depends on which price, and puts a check in front of each line automatically. The assistant can only do this because the recipes are predictable — if a dish's description secretly depended on the time of day, the check would be wrong. That predictability is what the **Rules of React** guarantee.

## What re-rendering costs

A re-render has two parts: calling the component function (and its children) to produce a new element tree, and **reconciliation** — comparing that tree with the previous one to find DOM changes. If nothing changed, the DOM is untouched, but the function calls and comparison still happened. The waste grows with the number of components re-rendered and the work inside each. Memoization lets React skip both for a subtree: if a component's props are the same objects as last time, React reuses its previous output.

"The same objects" is the catch. React compares props with `Object.is`. An inline `style={{ color: 'red' }}` or `onClick={() => save(id)}` creates a new object or function on every render, so a memoized child sees a changed prop each time. Manual memoization therefore needs a chain: `useMemo` for objects, `useCallback` for functions, `memo` for the child — and every link must have correct dependencies.

## How the compiler works

The compiler runs at build time over each function it recognises as a component or hook (by naming convention and use of JSX or hooks). It converts the code into an intermediate representation, works out for every value — each derived variable, each callback, each JSX element — which inputs (props, state, context, other values) it depends on, and groups computations into **reactive scopes** that can be cached together. It then emits code that keeps a small per-instance cache array (via a hook from `react/compiler-runtime`) and, for each scope, checks whether its inputs changed since the last render; if not, it reuses the cached value.

The program below hand-writes the shape of that output for a filtered list, using a plain closure instead of React so it runs on its own:

```js title="compiler-cache-shape.js"
// Hand-written version of what the compiler's per-component cache does.
let filterRuns = 0;
function makeComponent() {
  const $ = [undefined, undefined]; // cache slots: inputs, then output
  return function TodoList({ todos, tab }) {
    let visible;
    if ($[0] !== todos || $[1] !== tab) {
      filterRuns++;
      visible = todos.filter((t) => (tab === 'done' ? t.done : !t.done));
      $[0] = todos; $[1] = tab; $[2] = visible;
    } else {
      visible = $[2];
    }
    return visible.map((t) => t.text).join(', ');
  };
}

const TodoList = makeComponent();
const todos = [{ text: 'write', done: false }, { text: 'ship', done: true }];
console.log(TodoList({ todos, tab: 'open' }));
console.log(TodoList({ todos, tab: 'open' }));        // same inputs: cached
console.log(TodoList({ todos, tab: 'done' }));        // tab changed
console.log(TodoList({ todos: [...todos], tab: 'done' })); // new array identity
console.log('filter ran', filterRuns, 'times for 4 renders');
```

```output
write
write
ship
ship
filter ran 3 times for 4 renders
```

The second call reuses the cached result because both inputs are identical. The third recomputes because `tab` changed. The fourth recomputes even though the array has the same contents, because the cache compares by identity, exactly as `useMemo` dependencies do. Real compiler output uses the same idea with more slots: it also caches callbacks and JSX elements, and a cached JSX element is the same object as last render, so React skips re-rendering that child — the effect of `memo` without wrapping anything.

Two consequences follow. First, the compiler memoizes at a **finer grain** than people usually do by hand: individual JSX subtrees inside one component, not just whole components. Second, it can memoize after conditional code and early returns, where hooks such as `useMemo` cannot be called.

```tsx title="ProductPage.tsx"
// Written plainly; with the compiler enabled, `visible`, `onSelect`
// and the <List> element are cached and recomputed only when their inputs change.
function ProductPage({ products, query }: { products: Product[]; query: string }) {
  const [selected, setSelected] = useState<string | null>(null);
  const visible = products.filter((p) => p.name.includes(query));
  const onSelect = (id: string) => setSelected(id);
  return (
    <>
      <Details id={selected} />
      <List items={visible} onSelect={onSelect} />
    </>
  );
}
```

This fragment assumes `Product`, `Details` and `List` exist. Without the compiler, selecting a product re-renders `List` and re-runs the filter. With it, changing `selected` recomputes only the `<Details>` element; `visible`, `onSelect` and the `<List>` element are reused.

## What the compiler needs from you

The compiler's analysis is only valid if your components follow the **Rules of React**: render is pure (same props, state and context give the same output, with no side effects during render), props and state are treated as immutable, hooks are called unconditionally at the top level, and values passed to hooks or JSX are not mutated afterwards. If code mutates a prop, writes to a ref during render, or reads a mutable global, caching could return stale results.

The compiler tries to detect such violations and, when it finds one it cannot handle, **skips that component** rather than risk a wrong optimisation — the code still works, it is just not optimised. Detection is not perfect, so code that hides mutation (for example through an external mutable object) can still misbehave. The ESLint rules in `eslint-plugin-react-hooks` (the compiler-powered rules ship in its recommended config from version 6) report the same violations in the editor; fixing them is the main work of adopting the compiler.

## Adopting it

Install `babel-plugin-react-compiler` and add it to the build — first in the Babel plugin list, or through the framework's option (Next.js `reactCompiler: true`, the Vite React plugin's Babel config). It targets React 19 by default; React 17 and 18 work with the `react-compiler-runtime` package and the `target` option. Adoption can be incremental: the `compilationMode: 'annotation'` option compiles only functions marked with a `"use memo"` directive, and a `"use no memo"` directive opts a single component out while you investigate a problem. React DevTools marks compiled components with a "Memo ✨" badge.

Run your test suite after enabling it: the compiler is designed not to change behaviour for correct code, so failures usually reveal existing Rules of React violations — for example an effect that only "worked" because a dependency happened to change identity on every render.

## Measuring the effect

Do not assume the compiler made things faster; measure. Record the same interaction in the React Profiler before and after enabling it, using a profiling build, and compare the number of components rendered per commit and the commit durations. Then check the field: INP at p75 for the affected pages. Teams that published results for the compiler (Meta's Quest Store, among others) reported faster interactions and initial loads, but gains depend heavily on how much unnecessary re-rendering the app had. An app that was already carefully memoized, or whose slowness comes from network waterfalls or a large bundle, will see little change.

The compiler also has costs: compiled code is somewhat larger (cache slots and comparisons), and each check is a small amount of work. For most components that overhead is far below the savings.

## When manual memoization still matters

The compiler makes most `useMemo`, `useCallback` and `memo` calls unnecessary in new code; React's guidance is to rely on it and keep manual memoization as an escape hatch. Cases where you still reach for manual tools:

- **Effect dependencies you need precise control over.** If an effect must run only when a specific value changes, make that value's identity explicit rather than relying on what the compiler chose to cache.
- **Code the compiler skips** because of a violation you cannot fix yet.
- **Third-party libraries** that are not compiled and rely on stable identities.
- **Work that is expensive regardless of re-renders.** Memoization avoids repeated work; it does not make one computation faster. Large lists still need virtualisation, and urgent updates can be separated from slow ones with transitions ([[b4-transitions]]).

Existing manual memoization is safe to leave in place; the compiler works with it. Removing it should be done carefully, because it can change when effects fire.

## In real systems

A typical adoption: enable the ESLint rules first and fix violations; enable the compiler on one route with annotation mode or a directory filter; profile key interactions; then turn it on across the app and stop writing new manual memoization. Performance reviews then focus on what the compiler cannot fix: data waterfalls, bundle size, long synchronous work, and very large DOM trees.

## Trade-offs and alternatives

| Approach | Strength | Weakness |
|---|---|---|
| No memoization | Simplest code | Wasted renders in large trees |
| Manual `memo`/`useMemo`/`useCallback` | Precise control | Error-prone dependencies, verbose, easy to defeat |
| React Compiler | Automatic, fine-grained, after early returns | Needs Rules-of-React-compliant code; build step; slightly larger output |
| State colocation / moving state down | Fewer components affected at all | Requires restructuring |
| Fine-grained reactive libraries (signals) | Update only exact DOM nodes | Different programming model from React |

## Common mistakes

- **Expecting the compiler to fix every slowness.** It removes unnecessary re-renders, not slow network or heavy computation.
- **Mutating props or state** and then seeing stale UI once compiled.
- **Ignoring skipped components.** Check DevTools badges and lint output; a skipped hot component gets no benefit.
- **Deleting all manual memoization at once,** changing effect timing in subtle ways.
- **Not measuring.** Compare Profiler commits and field INP before and after.

## Interview perspective

"What does React Compiler do?" A good answer: it is a build-time tool that analyses components and hooks and inserts fine-grained memoization of values, callbacks and JSX, so unchanged subtrees are reused without manual `useMemo`/`useCallback`/`memo`. Follow-ups: "What must code satisfy?" (Rules of React — pure render, immutability, top-level hooks). "What happens if it breaks the rules?" (the compiler skips the component when it detects a violation; undetected ones can cause stale output). "Do we still need `useMemo`?" (rarely, as an escape hatch, especially for effect dependencies). "How would you prove it helped?" (Profiler before and after, INP in the field).

```quiz
Q: A compiled component receives `items` from a parent that does `items={rawItems.slice()}` on every render. What happens to the compiler's cached filter inside the child?
- [ ] It is reused because the array contents are the same
- [x] It recomputes every render, because the cache compares inputs by identity and `slice()` makes a new array
- [ ] The compiler throws an error at build time
- [ ] The compiler deep-compares arrays automatically
> The compiler's checks are identity comparisons like `useMemo` dependencies. A new array each render is a changed input. If the parent is also compiled and `rawItems` is unchanged, the compiler may cache the `slice()` result there, which fixes the problem at its source.
```

```quiz
Q: Which component is the compiler most likely to skip?
- [ ] One with an early return before its JSX
- [ ] One that calls `useState` and `useEffect`
- [x] One that mutates an object it received as a prop during render
- [ ] One that renders a list with `map`
> Mutating props during render breaks the Rules of React, so caching could return stale results; when the compiler detects this it leaves the component unoptimised. Early returns, hooks at the top level and list rendering are all supported.
```

## Practice

1. Enable the compiler on a small app and use React DevTools to list which components are compiled.
2. Profile typing in a search box with a long result list before and after enabling the compiler, and compare components rendered per commit.
3. Write a component that mutates a prop during render, run the ESLint rules, and fix the violation.

## Quick revision {#quick-revision}

- Re-render = call component + reconcile; memoization skips both for unchanged subtrees.
- Manual memoization: `memo` + `useMemo` + `useCallback`, fragile dependencies, defeated by inline objects.
- React Compiler (stable 1.0, October 2025): build-time Babel plugin, per-instance cache, identity checks per reactive scope; caches values, callbacks and JSX.
- Requires Rules of React; detected violations → component skipped; ESLint (`eslint-plugin-react-hooks`) reports them.
- Targets React 19 by default; 17/18 via `react-compiler-runtime`. `"use memo"` / `"use no memo"` directives; annotation mode for incremental rollout.
- Measure with Profiler and field INP; no gain for network or bundle problems.
- Manual memoization remains an escape hatch, mainly for effect dependencies.

## Key takeaways {#key-takeaways}

- The compiler automates fine-grained memoization that is easy to get wrong by hand.
- It caches by identity, so immutable data flow is what makes it effective.
- Code must follow the Rules of React; the compiler skips components where it detects violations.
- Adopt it incrementally, lint first, and verify with before-and-after profiling.
- It removes wasted renders, not waterfalls, large bundles or slow algorithms.
