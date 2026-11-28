---
summary: The React Profiler measures how long each component takes to render and why it rendered, both in DevTools and in code through the `<Profiler>` component. You will learn to read its charts, use its timing values correctly, and follow a measure-fix-remeasure workflow that finds the real bottleneck.
difficulty: intermediate
minutes: 45
objectives:
  - Record an interaction in the DevTools Profiler and read the commit bar, flame graph and ranked chart
  - Explain what `actualDuration` and `baseDuration` measure and what their difference tells you
  - Use the `<Profiler>` component's `onRender` callback to collect render timings in code
  - Profile render performance with a repeatable workflow and verify that a fix helped
  - Recognise the Profiler's limits — development overhead, missing layout and paint time — and when to use the browser's Performance panel instead
---

## Introduction

[[b4-performance-model|The performance model]] tells you *what* can be slow in a React app: rendering too many components, rendering expensive ones, or touching too much DOM. It does not tell you which of these is happening in *your* app right now. For that you need measurements, and guessing is unreliable: the component everyone suspects is often fast, while a small child repeated two hundred times is the real cost.

The **React Profiler** is React's measuring tool. It exists in two forms. The **Profiler panel** in [[b4-react-devtools|React DevTools]] records an interaction and shows every commit, every component that rendered in it, how long each took and why it rendered. The **`<Profiler>` component** is an API in the `react` package that reports the same timings to a callback in your code, so you can log them, assert on them in tests, or send them to monitoring. This lesson teaches both, then the workflow for using them.

The DevTools user interface is described here from React's documentation and not run while writing; the `<Profiler>` code was run with React 19.2.

## Before you start

- **Render and commit phases** — what React does on each update. See [[b4-performance-model]] and [[b4-rendering-lifecycle]].
- **Re-render triggers** — state, parent, context and hooks. See [[b4-why-rerenders]].
- **React DevTools** — installing it and using the Components panel. See [[b4-react-devtools]].

## The intuition

A Profiler recording is like a slow-motion video of a race with a stopwatch on each runner. Each **commit** is one frame of the video: one moment where React applied a batch of changes to the screen. Inside each frame you can see every component that took part and how long it ran. You do not look at all frames equally; you scroll to the frame where the stall happened and find the runner that took longest.

## Commits: the unit of measurement

React measures per **commit**. A commit is the moment React applies one finished render to the DOM. One click usually produces one commit, because updates in the same event are batched. An update that suspends, an effect that sets state, or a transition may produce several. The Profiler groups all timing by commit, so the first thing you see after recording is a list of commits.

## Recording in DevTools

Open the Profiler tab, click the record button (a circle), perform the slow interaction once, and click stop. Keep recordings short — one interaction — so the data is easy to read. Before recording, open the settings gear and enable **"Record why each component rendered while profiling"**. Without it, you see that a component rendered but not why.

The panel then shows four things.

**The commit bar chart** (top right). One bar per commit, left to right in time order. Taller and more yellow bars took longer. Clicking a bar selects that commit. A filter in settings hides commits below a threshold you choose, which removes noise such as tiny commits from a ticking clock.

**The flame graph.** The component tree for the selected commit. Each bar is a component; its **width** is how long that component *and its children* took to render in this commit; its **colour** shows how long the component *itself* took relative to others in the commit, from cool blue-green (fast) to warm yellow (slow). **Grey** bars did not render in this commit. Hovering a bar shows its own render time; clicking zooms into it. A wide bar that is grey in most places but yellow in one child tells you the cost lives in that child.

**The ranked chart.** The same commit as a list, sorted by each component's own render time, slowest first. It answers "which single component cost the most?" faster than the flame graph when the tree is deep.

**The component sidebar.** Selecting a component shows why it rendered in this commit — *"The parent component rendered"*, *"Props changed: (onSelect)"*, *"Hook 2 changed"*, *"Context changed"* or *"This is the first time the component rendered"* — and the list of commits in which it rendered, with durations. That list reveals components that render far more often than they should.

For apps on React 18 or later, the Profiler also offers a **Timeline** view, which places React's work on a time axis together with scheduled updates, Suspense events and the priority of each update; it is useful when [[b4-transitions|transitions]] or Suspense are involved.

## Profiling Render Performance {#b4-profiling-render-performance}

**Profiling render performance** is the disciplined process of using the Profiler to find which components make an interaction slow, understanding why they render, changing the code, and confirming with a second measurement that the change helped. The Profiler is the instrument; this section is the method. Without a method, it is easy to fix something real but irrelevant and leave the actual stall untouched.

### Step 1: reproduce a specific slow interaction

Pick one interaction and describe it precisely: "typing in the product filter on a list of 2,000 items", not "the page is slow". Note whether it is slow on first load (mount cost) or on updates (re-render cost), because they have different fixes. If possible, test on the slower class of device your users have, or throttle the CPU in the browser's Performance panel (4x or 6x slowdown is common), so problems that are borderline on a fast laptop become visible.

### Step 2: record exactly that interaction

Start recording, perform the interaction once or a few times, and stop. Long recordings with unrelated clicks make the commit list hard to read.

### Step 3: find the expensive commit, then the expensive component

In the commit bar chart, select the tallest bar. In the ranked chart, read the top few components. Then ask two questions for each: *is it expensive each time* (a long own-render time), or *is it cheap but rendered many times* (many entries in its "rendered at" list, or many instances such as list rows)? A 0.1 ms row rendered 2,000 times costs 200 ms; it will not appear expensive individually, but the parent's bar will be wide.

### Step 4: read why it rendered

The reason decides the fix, using the table from [[b4-unnecessary-renders]].

| Profiler says | What it usually means | Fix to try first |
|---|---|---|
| The parent component rendered | Child is in the subtree of a state change it does not use | Move state down, or pass the child as `children` |
| Props changed: `style`, `onClick` | Parent creates a new object or function every render | Hoist the constant or memoize it, then `React.memo` the child |
| Context changed | Provider value changed, possibly for unrelated data | Split the context or memoize the value |
| Hook N changed | The component's own state or a store selection changed | Check that the update is needed, or select less state |
| First time rendered, slow | Large mount | Render less up front: [[b4-virtualization]], [[b4-code-splitting]] |
| Necessary render, still slow | The work is real | Make the render cheaper, or defer it with [[b4-transitions]] |

### Step 5: change one thing, then record again

Apply one fix and record the same interaction. Compare the same commit's duration before and after. If the number did not move, the change addressed something that was not the bottleneck; revert it, because unneeded memoization is maintenance cost. Repeat from step 3 with the next widest bar until the interaction meets your budget — for input, the work for one commit should fit well under the ~16 ms frame budget, leaving room for the browser to lay out and paint.

### A worked example

The program below has a filter input and a list of 2,000 rows. Each row is cheap, but the parent re-renders all of them on every keystroke.

```jsx title="SlowFilter.jsx"
import { useState } from 'react';

const items = Array.from({ length: 2000 }, (_, i) => ({ id: i, name: `Item ${i}` }));

function Row({ item, selected, onSelect }) {
  return (
    <li style={{ fontWeight: selected ? 'bold' : 'normal' }} onClick={() => onSelect(item.id)}>
      {item.name}
    </li>
  );
}

function App() {
  const [text, setText] = useState('');
  const [selectedId, setSelectedId] = useState(null);
  return (
    <>
      <input value={text} onChange={e => setText(e.target.value)} placeholder="Note" />
      <ul>
        {items.map(item => (
          <Row
            key={item.id}
            item={item}
            selected={item.id === selectedId}
            onSelect={setSelectedId}
          />
        ))}
      </ul>
    </>
  );
}
```

A recording of typing one character shows a single commit in which `App` is the widest bar and 2,000 `Row` bars sit beneath it, each with the reason "The parent component rendered". The fix follows from that reason: the `text` state is not used by the list, so move the input and its state into its own component. A second recording shows a commit containing only the input component, and the `Row` bars are gone. Had the list needed `text` (for filtering), the fix would instead be `React.memo` on `Row` — its props are already stable, because `setSelectedId` is a state setter whose identity never changes — or deferring the list with [[b4-use-deferred-value|`useDeferredValue`]]. The exact millisecond values depend on your machine, which is why you compare before and after on the same one.

```quiz
Q: In the ranked chart no single component takes more than 0.2 ms, yet the commit takes 120 ms. What is the most likely explanation?
- [ ] The Profiler is broken; total time should equal the slowest component
- [x] A cheap component is rendered many times, such as hundreds of list rows
- [ ] The time is spent in `useEffect`, which the ranked chart hides
- [ ] React is waiting for the network
> Commit render time is the sum over every component that rendered. Many fast components add up — 600 rows at 0.2 ms is 120 ms. The fix is to render fewer of them: move state, memoize rows, or virtualize. Passive effects run after the commit and are not counted in render durations.
```

## The `<Profiler>` component

The `<Profiler>` component measures a subtree in code. Wrap the subtree, give it an `id`, and pass an `onRender` callback. React calls `onRender` after every commit in which something inside the subtree rendered.

```jsx title="ProfilerCallback.jsx"
import { Profiler, useState } from 'react';

function onRender(id, phase, actualDuration, baseDuration, startTime, commitTime) {
  console.log(
    `${id} ${phase}: actual ${actualDuration.toFixed(2)} ms, ` +
      `base ${baseDuration.toFixed(2)} ms`,
  );
}

function Counter() {
  const [n, setN] = useState(0);
  return <button onClick={() => setN(n + 1)}>Clicked {n} times</button>;
}

function App() {
  return (
    <Profiler id="Counter" onRender={onRender}>
      <Counter />
    </Profiler>
  );
}
```

On mount this logs a line beginning `Counter mount:`; each click logs `Counter update:`. The durations vary by machine and run, so no fixed output is shown. The arguments are:

| Argument | Meaning |
|---|---|
| `id` | The `id` prop, so one callback can serve several profilers |
| `phase` | `"mount"`, `"update"`, or `"nested-update"` (an update scheduled from a layout effect during the commit) |
| `actualDuration` | Milliseconds spent rendering this subtree for this commit |
| `baseDuration` | Estimated milliseconds to re-render the whole subtree with no memoization: the sum of each component's most recent render time |
| `startTime` | When React began rendering this update (same clock as `performance.now()`) |
| `commitTime` | When React committed this update; shared by all profilers in the commit |

The pair `actualDuration` and `baseDuration` is the most useful part. `baseDuration` is the worst case — what this commit would cost if every component rendered. `actualDuration` is what it really cost. If memoization and good state placement are working, `actualDuration` on updates is much smaller than `baseDuration`. If they are nearly equal, everything is re-rendering. Both measure only the **render phase** of components inside the profiler — not the DOM commit, not effects, not browser layout and paint.

Profilers can be nested to measure parts of a subtree separately, and several can sit side by side. Each adds a little overhead, so add them where you are investigating rather than everywhere.

> [!IMPORTANT] Profiling is off in production builds
> The standard production build of React strips profiling instrumentation: `<Profiler>` renders its children but `onRender` is not called, and the DevTools Profiler cannot record. To measure production-like code, build with React's **profiling build**: alias `react-dom/client` to `react-dom/profiling` in your bundler. Profiling builds run close to production speed with timing enabled.

## How it works internally

When profiling is enabled, React records a start timestamp before calling each component's function during the render phase and an end timestamp after it returns, storing the difference on that component's [[b4-fiber|fiber]] as its self duration. As the render walks back up the tree, each fiber's total adds its children's durations; this produces `actualDuration`. A fiber that bailed out (not re-rendered) keeps its previous measured time in its `treeBaseDuration`, which is how React can report `baseDuration` without re-rendering anything. At commit, React passes these numbers to each `<Profiler>`'s `onRender` and, if DevTools is recording, sends them to the DevTools backend through the global hook described in [[b4-react-devtools]].

This explains the overhead: every component render now involves extra timer calls and bookkeeping. It also explains the blind spots: the timers wrap component functions, so work outside them — DOM mutation, style recalculation, layout, paint, garbage collection — is not included.

## In real systems

Engineers use the DevTools Profiler during development for the workflow above. The `<Profiler>` component is used more selectively: wrapping a critical area such as a checkout flow and sending `actualDuration` above a threshold to analytics from a profiling build used in internal testing, or asserting in a performance test that a re-render of a list stays below a budget. For real user monitoring in production, teams usually rely on browser metrics instead — [[b3-core-web-vitals|Interaction to Next Paint]], long-task observation via `PerformanceObserver` ([[b3-performance-observer]]) and `performance.mark` around interactions — because they are available in normal production builds and include layout and paint. Third-party tools such as React Scan and why-did-you-render add on-page render overlays and console reports of avoidable renders; they are conveniences on top of the same idea.

## Trade-offs and alternatives

The Profiler is precise about React components and blind to everything else. When a commit is short but the interaction still feels slow, open the browser's [[b3-devtools-performance|Performance panel]]: it shows long tasks, layout thrashing, expensive paint and third-party scripts on one timeline, and from React 19.2 it includes React's own tracks in development and profiling builds. Development-mode timings are inflated by checks and by [[b4-strict-mode]] double rendering, so compare relative numbers in development and confirm absolute numbers in a profiling build.

## Common mistakes

- **Profiling without a specific interaction.** A recording of five minutes of clicking cannot be compared with anything. Record one interaction, twice: before and after.
- **Optimising the slowest single component when the cost is repetition.** Check the parent's width and the number of instances.
- **Forgetting to enable "why did this render".** Without reasons you will guess at the fix.
- **Reading development numbers as production numbers.** Development React is several times slower.
- **Expecting `onRender` in production.** It only fires in development and profiling builds.
- **Treating the Profiler as a full performance profile.** It does not include DOM commit, layout or paint.

## Interview perspective

"How would you diagnose a slow React page?" is a common question. A strong answer describes the workflow — reproduce one interaction, record, find the widest commit, read why components rendered, apply the matching fix, re-record — and mentions CPU throttling and production-like builds. Follow-ups often ask what `actualDuration` and `baseDuration` mean, or why the Profiler might show a fast commit while the page still janks; the answer is that layout, paint and non-React scripts are outside its scope, so the browser Performance panel is the next tool.

```quiz
Q: For a subtree, `actualDuration` on updates is about equal to `baseDuration`. What does that suggest?
- [x] Nearly every component in the subtree re-renders on each update, so memoization or state placement is not saving work
- [ ] The subtree is perfectly optimised
- [ ] The measurement includes layout and paint
- [ ] The Profiler is running in a production build
> `baseDuration` estimates the cost of re-rendering everything. When the real cost matches it, nothing is being skipped. A well-optimised update shows `actualDuration` far below `baseDuration`. Neither value includes layout or paint, and production builds do not report them at all.
```

## Practice

1. Run the `SlowFilter` example, record a keystroke in the DevTools Profiler, and confirm the reason shown for `Row`. Apply the move-state-down fix and record again.
2. Change the example so the list is filtered by `text`. Profile, then compare two fixes: `React.memo` on `Row`, and `useDeferredValue(text)` for the list. Which keeps typing responsive with CPU throttling at 6x?
3. Wrap a subtree in `<Profiler>` and log `actualDuration / baseDuration` on each update. Make changes that raise and lower the ratio.

## Quick revision {#quick-revision}

- Profiler measures per **commit**; record one interaction with "Record why each component rendered" enabled.
- Commit bar chart: one bar per commit. Flame graph: width = self + children time, colour = self time, grey = did not render. Ranked chart: slowest self time first.
- Sidebar: why it rendered (parent, props by name, hook index, context, first render) and the commits it rendered in.
- Workflow: reproduce specific interaction → record → widest commit → expensive or repeated component → read reason → one fix → re-record.
- `<Profiler id onRender>`: `onRender(id, phase, actualDuration, baseDuration, startTime, commitTime)`; phase is mount, update or nested-update.
- `actualDuration` = this commit's render time for the subtree; `baseDuration` = estimated cost with no memoization.
- Measures render phase only: no DOM commit, layout, paint or effects.
- Disabled in production builds; use `react-dom/profiling`. Use browser Performance panel and Web Vitals for the rest.

## Key takeaways {#key-takeaways}

- Measure before optimising; the expensive component is often not the one you suspect.
- Cost is either one slow component or many cheap renders; the Profiler shows both.
- The reason a component rendered decides the fix, so always record render reasons.
- `actualDuration` near `baseDuration` means nothing is being skipped.
- A fix is finished only when a second recording shows the commit got faster.
- The Profiler sees React rendering only; layout and paint need the browser's Performance panel.
