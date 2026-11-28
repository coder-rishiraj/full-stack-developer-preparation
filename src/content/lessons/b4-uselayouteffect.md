---
summary: useLayoutEffect runs after React has updated the DOM but before the browser paints, so a component can measure layout and adjust what it renders without the user ever seeing the intermediate state. You will learn exactly where it sits in the commit sequence, the measuring pattern it exists for, and why it is the exception rather than the default.
difficulty: intermediate
minutes: 30
objectives:
  - Trace the order of render, DOM update, layout effects, paint and passive effects
  - Explain why measuring and re-positioning in useEffect can flicker and how useLayoutEffect prevents it
  - Implement a tooltip that measures itself before it becomes visible
  - Explain the performance cost of blocking paint and the server-rendering limitation
  - Choose between useEffect, useLayoutEffect, ref callbacks and CSS for a layout problem
---

## Introduction

Most effects in React do work that the user does not need to see *immediately*: subscribing to a store, sending analytics, starting a fetch. `useEffect` is designed for that. React updates the DOM, lets the browser paint the new frame, and runs your effect afterwards, so slow effect code never delays what appears on screen.

Some work, however, must happen *before* the user sees anything. Imagine a tooltip that should appear above a button — unless there is no room above, in which case it should appear below. You cannot know whether there is room until the tooltip is in the DOM and you can measure its height. If you measure in `useEffect`, the browser has already painted the tooltip in its first position; you then move it, and the user sees it jump. That jump is a **flicker**.

**`useLayoutEffect`** has the same signature as `useEffect`, but React runs it at a different moment: after the DOM has been updated and **before the browser paints**. Any state update you make inside it is processed synchronously, and the browser paints only the final result. The user sees the tooltip in the correct place on the first frame.

```tsx title="Signature"
useLayoutEffect(setup, dependencies?);
```

## Before you start

- **useEffect** — setup, cleanup and dependency arrays work identically here. See [[b4-useeffect]] and [[b4-effect-cleanup]].
- **Refs to DOM nodes** — you need a ref to measure an element. See [[b4-dom-refs-hook]].
- **Render and commit phases** — see [[b4-render-phase]] and [[b4-commit-phase]].
- **The browser rendering pipeline** — style, layout, paint. Measuring an element forces the browser to compute layout.

## The intuition

Think of a stage play. Rendering is the director deciding where everything should go. The commit is the stagehands moving the scenery. Painting is the curtain going up. A `useEffect` runs after the curtain is up: the audience sees the scenery, and if you then move a prop, they see it move. A `useLayoutEffect` runs while the curtain is still down: the stagehands have placed everything, you can walk the stage with a tape measure, rearrange whatever is wrong, and only then does the curtain rise.

The cost is obvious from the analogy: while you are measuring, the audience waits. Everything in `useLayoutEffect` delays the frame.

## Where it runs in the commit

The order of events for one update is fixed. Here it is from a real run of a component that logs from its body, a layout effect and a passive effect (rendered in jsdom with React 19.2; the browser order is the same, with painting between the two effect groups):

```jsx title="Order.jsx"
function Probe() {
  console.log('render');
  useLayoutEffect(() => {
    console.log('layout effect');
    return () => console.log('layout cleanup');
  });
  useEffect(() => {
    console.log('effect');
    return () => console.log('effect cleanup');
  });
  return <p>hi</p>;
}
```

Mounting `Probe`, re-rendering it with the same props, and then unmounting it logged:

```text title="Console, mount then update then unmount"
render
layout effect
effect
-- update
render
layout cleanup
layout effect
effect cleanup
effect
-- unmount
layout cleanup
effect cleanup
```

(The `--` lines mark where the test harness triggered the re-render and the unmount. The preview shows only the mount, and in development [[b4-strict-mode]] adds an extra cleanup-and-setup cycle.)

```mermaid title="One update, from render to passive effects"
flowchart LR
  A["Render: call components"] --> B["Commit: update the DOM"]
  B --> C["Run layout effect cleanups and setups"]
  C --> D["Browser computes layout and paints"]
  D --> E["Run passive effect cleanups and setups"]
  C -- "setState inside" --> A
```

The important arrow is the loop. If a layout effect calls `setState`, React re-renders and commits again *synchronously*, before step D. The browser never paints the intermediate DOM. A state update inside `useEffect` also triggers a new render, but by then the first version may already be on screen.

One refinement: React may run `useEffect` callbacks before paint when the update came from a discrete user event such as a click. That is a scheduling detail you cannot rely on; only `useLayoutEffect` *guarantees* running before paint.

## Worked example: a tooltip that measures itself

```jsx title="Tooltip.jsx"
function Tooltip({ targetRect, children }) {
  const ref = useRef(null);
  const [height, setHeight] = useState(0);

  useLayoutEffect(() => {
    // The tooltip is in the DOM but not yet painted: measure it.
    const { height } = ref.current.getBoundingClientRect();
    setHeight(height);
  }, []);

  // First pass: height is 0, so we render above with a guess.
  // Second pass (still before paint): we know the real height.
  let top = targetRect.top - height - 6;
  if (top < 0) top = targetRect.bottom + 6; // no room above: flip below

  return (
    <div
      ref={ref}
      style={{
        position: 'absolute',
        top,
        left: targetRect.left,
        padding: 8,
        background: '#333',
        color: '#fff',
        borderRadius: 4,
      }}
    >
      {children}
    </div>
  );
}

function App() {
  const buttonRef = useRef(null);
  const [rect, setRect] = useState(null);

  return (
    <div style={{ padding: 10 }}>
      <button
        ref={buttonRef}
        onPointerEnter={() => setRect(buttonRef.current.getBoundingClientRect())}
        onPointerLeave={() => setRect(null)}
      >
        Hover me
      </button>
      {rect && (
        <Tooltip targetRect={rect}>
          This tooltip is near the top of the page, so it flips below the button.
        </Tooltip>
      )}
    </div>
  );
}
```

Walk through a hover. The first render of `Tooltip` has `height` 0, so `top` is computed as if the tooltip had no height. React commits that DOM. Before the browser paints, the layout effect reads the real height from `getBoundingClientRect()` and calls `setHeight`. React immediately re-renders `Tooltip`; now `top` is negative (there is no room above a button near the top of the page), so the tooltip flips below. React commits again, and only then does the browser paint. The user sees exactly one frame: the tooltip below the button.

Change `useLayoutEffect` to `useEffect` and, on a slow device or with CPU throttling, you may see the tooltip flash in the wrong position for one frame before jumping. On a fast machine the flash can be too short to notice, which is why this bug often surfaces only on real users' phones. (This behaviour comes from the browser's paint timing and was not observed here; the preview lets you try it.)

## How it works internally

During the commit, React walks the fiber tree ([[b4-fiber-tree]]) and applies DOM mutations. Immediately after the mutation step — while still inside the same synchronous JavaScript task — it runs layout effects: first the cleanups of layout effects whose dependencies changed, then their setups. Ref attachment happens in the same phase, which is why `ref.current` is already set when a layout effect runs. Class component `componentDidMount` and `componentDidUpdate` run at this point too, which makes `useLayoutEffect` the closest hook equivalent to them.

Passive effects (`useEffect`) are scheduled for later, normally after the browser has had a chance to paint. Because the browser cannot paint while JavaScript is running, everything inside a layout effect — and any re-render it triggers — extends the current frame.

Reading geometry (`getBoundingClientRect`, `offsetHeight`, `scrollHeight`) forces the browser to compute **layout** for the current DOM. Doing so right after a mutation is a forced synchronous layout. That cost is acceptable once per interaction, but reading and writing layout repeatedly in a loop (read, write, read, write) causes **layout thrashing**. Read everything you need first, then update state once.

## Server rendering

Layout effects do not run on the server: there is no layout to measure. In React 18, rendering a component with `useLayoutEffect` on the server printed a warning; React 19 removed that warning, but the effect still runs only on the client after hydration. If the server HTML depends on a measurement, the first paint uses the server guess and then corrects itself, which is the flicker you were trying to avoid. Common fixes are: render the measured element only on the client (for example, show it after a mount flag is set), choose a sensible server default, or avoid measurement with CSS. See [[b4-hydration]].

## Alternatives

| Need | Better tool |
|---|---|
| Position an element relative to another | CSS (`position`, flexbox, grid, `position-anchor` where supported) or a positioning library |
| Measure once when a node appears | A ref callback ([[b4-callback-refs]]), which runs in the same commit phase |
| React to size changes over time | `ResizeObserver`, set up in an effect |
| Anything not visual (fetching, logging, subscriptions) | `useEffect` |
| Read layout before a DOM update (e.g. scroll position) | Class `getSnapshotBeforeUpdate`; there is no hook equivalent |

Prefer `useEffect` by default. Reach for `useLayoutEffect` only when you can describe the flicker it prevents. See [[b4-measuring-dom]] for more measuring patterns.

## Common mistakes

> [!MISTAKE] Using useLayoutEffect for everything "to be safe"
> Every layout effect blocks paint. Data fetching or analytics in `useLayoutEffect` makes every update slower to appear and gains nothing, because none of that work changes the first frame.

**Measuring without re-rendering.** Reading a size into a plain variable or a ref does not update the screen. If the measurement must affect output, put it in state so React re-renders before paint.

**Forgetting dependencies.** A layout effect with no dependency array runs after every render; if it always calls `setState` with a new object, it loops. Use a dependency array, or only set state when the value has changed.

**Expecting it on the server.** Code that reads `window` or measures inside a layout effect is fine (it never runs on the server), but HTML that depends on the measurement will not match the first client paint.

**Heavy work inside.** Long computations in a layout effect freeze the frame. Keep it to measuring and a single state update.

## Interview perspective

**"What is the difference between useEffect and useLayoutEffect?"** Same API, different timing. `useLayoutEffect` runs synchronously after DOM mutations and before paint; `useEffect` normally runs after paint. State updates in a layout effect are flushed before the browser paints, so the user never sees the intermediate state.

**"When would you use it?"** Measuring DOM layout to position or size something (tooltips, popovers, auto-growing text areas, keeping scroll position) where using `useEffect` would cause a visible jump.

**Follow-ups.** "What is the cost?" It blocks painting, so it hurts responsiveness if overused. "What happens during SSR?" It does not run on the server. "Which class lifecycle does it match?" `componentDidMount` / `componentDidUpdate` timing.

## Practice

1. Change the tooltip's text so it is three lines tall and move the button to the bottom of the preview. Adjust the flip logic so the tooltip appears above when there is no room below.
2. Rewrite the tooltip measurement with a ref callback instead of `useLayoutEffect`. What does the callback receive, and when is it called?
3. Build an auto-growing `<textarea>` that sets its height to its `scrollHeight` on every change. Explain why the height update belongs in a layout effect.

```quiz
Q: A layout effect calls `setState`. When does the browser paint?
- [ ] Before the layout effect runs, then again after the update
- [x] Only after React re-renders and commits the update, so the intermediate state is never painted
- [ ] After all passive effects have run
- [ ] It depends on whether the dependency array is empty
> React processes state updates from layout effects synchronously in the same task, and the browser cannot paint while JavaScript runs. Only the final DOM is painted. The same update from `useEffect` may come after a paint, which is the source of flicker.
```

```quiz
Q: Which task belongs in useLayoutEffect rather than useEffect?
- [ ] Fetching the data a component displays
- [ ] Sending a page-view analytics event
- [x] Reading an element's height to decide whether a popover opens upward or downward
- [ ] Subscribing to a WebSocket
> Only the measurement changes what the first frame should look like. Fetching, analytics and subscriptions do not affect the first paint, so putting them in a layout effect would only delay it.
```

## Quick revision {#quick-revision}

- Order: render → DOM mutation (refs attached) → layout cleanups/setups → paint → passive (`useEffect`) cleanups/setups.
- `useLayoutEffect` = `useEffect` API, runs synchronously before paint; `setState` inside re-renders before paint.
- Use for measuring layout and adjusting output without flicker: tooltips, popovers, auto-sizing, scroll restoration.
- Blocks painting: keep it small; read all geometry first, then update once (avoid layout thrashing).
- Does not run on the server; React 19 dropped the SSR warning. Avoid server HTML that depends on measurement.
- Timing matches `componentDidMount`/`componentDidUpdate`.
- Default to `useEffect`; consider CSS, ref callbacks or `ResizeObserver` first.

## Key takeaways {#key-takeaways}

- useLayoutEffect exists to let a component measure the DOM and fix its output before the user sees anything.
- It runs after DOM updates and before paint, and updates made in it are flushed synchronously.
- That guarantee costs frame time, so it is the exception, used only where a flicker would otherwise be visible.
- It does nothing during server rendering, so measured layouts need a client-only or CSS strategy.
