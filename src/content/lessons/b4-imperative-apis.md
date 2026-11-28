---
summary: Some UI work cannot be described as state — moving focus, reading an element's size, starting a video — and React lets components expose small imperative APIs for it. You will learn when such an API is the right design, how to measure DOM nodes without layout flicker, and how to manage focus so keyboard and screen-reader users are never lost.
difficulty: intermediate
minutes: 40
objectives:
  - Decide whether a requirement should be modelled as props/state or as an imperative call
  - Design a narrow imperative component API with useImperativeHandle
  - Measure DOM nodes at the right moment with useLayoutEffect, callback refs and ResizeObserver
  - Implement focus management for dialogs and dynamic content, including focus restoration
  - Explain the accessibility reasons behind each focus rule
---

## Introduction

React's central promise is that you describe *what* the UI should be for the current state, and React figures out *how* to get there. A checkbox is checked because `checked={true}`; a panel is open because `open` is `true`. This **declarative** style ([[b4-declarative-vs-imperative]]) is what makes React code predictable: given the same state, you get the same screen.

A small set of browser operations do not fit. They are not facts about the screen but **actions in time**: "move keyboard focus to this field now", "scroll this message into view", "play from the beginning", "tell me how wide this box turned out". You cannot write `focused={true}` on an `<input>`; the browser has a single focused element and changes it through the `focus()` method. You cannot know an element's height until the browser has laid it out. For these, React code has to step outside the declarative model and call DOM methods directly — **imperative** code.

This lesson is about doing that well. It answers three questions, one per section: when an imperative API is the right design at all, how to measure DOM nodes reliably, and how to manage focus. It builds directly on refs ([[b4-refs]]) and ref forwarding ([[b4-ref-forwarding]]).

## Before you start

- **Refs, callback refs and the ref lifecycle** — see [[b4-refs]], [[b4-callback-refs]] and [[b4-ref-lifecycle]].
- **Passing refs to child components** — see [[b4-ref-as-prop]].
- **useLayoutEffect** — runs after DOM changes but before paint. See [[b4-uselayouteffect]].
- **useImperativeHandle** — the hook that customises what a ref exposes. See [[b4-useimperativehandle]].
- Helpful: **accessible modals** — see [[b4-accessible-modals]].

## The intuition

Imagine a theatre. The script (your state and JSX) says who is on stage and what they wear; the stage crew (React) makes the stage match the script. That covers nearly everything. But some things are cues, not scenery: "spotlight on the actor *now*", "measure the stage before placing the props". Cues are given at a moment and then they are over. An imperative API is a cue: a small, named instruction the director can give at the right time, while the script still owns everything that is a lasting fact.

The skill is keeping cues few and specific. A theatre run entirely by shouted cues is chaos; one with a handful of well-named cues runs smoothly.

## When Imperative APIs Are Appropriate {#b4-appropriate-imperative-apis}

An **imperative API** is a set of methods one piece of code calls on another to make something happen immediately — `inputRef.current.focus()`, `player.restart()`. In React it is appropriate only for operations that cannot be expressed as a value the UI renders from.

The test is a single question: **can this be described as state?** If the request is "the dialog is open", that is a fact that stays true until it changes, so it is state, passed down as `open`. If the request is "put focus in the dialog's first field when it opens", that is an event at a moment, so it is imperative. The same feature often has both parts: the dialog's visibility is a prop; moving focus into it is a ref call.

Operations that legitimately need imperative code:

| Need | Why it is imperative | Typical API |
|---|---|---|
| Focus, blur, select text | The browser owns the single focused element | `focus()`, `select()` |
| Scrolling | Scroll position is browser state; "scroll to X" is an action | `scrollIntoView()`, `scrollTo()` |
| Media playback | Playing is a process started at a moment | `play()`, `pause()`, `currentTime` |
| Measuring layout | Sizes exist only after the browser lays out | `getBoundingClientRect()` |
| Third-party widgets | Libraries like maps and editors are controlled by method calls | `map.flyTo()`, `editor.insert()` |
| Animations triggered by events | "shake the form now" is momentary | Web Animations `element.animate()` |

Things that should **not** be imperative are anything a parent could describe as a value: whether a modal is open, which tab is selected, whether a panel is expanded, what text an input shows. Writing `modalRef.current.open()` instead of `<Modal open={isOpen} />` splits the truth into two places — the parent no longer knows whether the modal is open, cannot render a different button label based on it, and cannot restore it after a reload. React's documentation puts it plainly: if you can express something as a prop, you should not use a ref.

### Designing a small imperative API

When a component does need to accept commands, expose a handle rather than the raw DOM node. With [[b4-useimperativehandle]] the component decides exactly which methods a parent's ref receives:

```jsx title="VideoPlayer.jsx"
function VideoPlayer({ src, ref }) {
  const videoRef = useRef(null);

  useImperativeHandle(
    ref,
    () => ({
      restart() {
        videoRef.current.currentTime = 0;
        videoRef.current.play();
      },
    }),
    [],
  );

  return <video ref={videoRef} src={src} controls width={320} />;
}

function Lesson() {
  const playerRef = useRef(null);
  useEffect(() => {
    console.log('handle exposes:', Object.keys(playerRef.current));
    console.log('raw DOM node exposed?', 'tagName' in playerRef.current);
  }, []);
  return (
    <>
      <VideoPlayer src="/intro.mp4" ref={playerRef} />
      <button onClick={() => playerRef.current.restart()}>Watch again</button>
    </>
  );
}

function App() {
  return <Lesson />;
}
```

```output
handle exposes: [ 'restart' ]
raw DOM node exposed? false
```

The parent sees one method, `restart`, and nothing else. It cannot set the video's styles, remove its `controls` or read its private state, so `VideoPlayer` is free to switch to a different player library later without breaking callers. (The output above was checked in a simulated DOM; whether `play()` succeeds in a real browser depends on its autoplay policy, which usually allows it after a click.)

Good imperative APIs share a few properties:

- **Few methods, named as verbs:** `focus`, `scrollToBottom`, `restart`. If you find yourself adding `setValue` or `setOpen`, that is state in disguise.
- **No return values that duplicate state.** A method that returns "is it open?" means the parent should own that value.
- **Safe to call at any time after mount.** Guard against missing nodes rather than throwing.
- **Stable.** Give `useImperativeHandle` a dependency array so the handle is not rebuilt on every render.

## Measuring DOM Nodes {#b4-measuring-dom}

**Measuring a DOM node** means reading its size or position — width, height, offset from the viewport — after the browser has laid it out. You need it for tooltips placed next to an anchor, popovers that flip when there is no room, auto-growing text areas, "show more" buttons that appear only when text overflows, and virtualised lists that need row heights ([[b4-virtualization]]).

The main browser APIs are:

- `element.getBoundingClientRect()` — position and size relative to the viewport, including transforms, as fractional pixels.
- `offsetWidth` / `offsetHeight` — the layout size in whole pixels, including borders.
- `scrollHeight` / `clientHeight` — content height versus visible height, used to detect overflow.

Reading any of these forces the browser to calculate layout if it is out of date, so read them deliberately, not in a loop that also writes styles (that pattern, alternating writes and reads, is called **layout thrashing**).

### When to measure: before paint

You can only measure after React has committed the element to the DOM. The question is whether you measure before or after the browser paints. If you measure in `useEffect` and then update state based on the size, the user may briefly see the first, unadjusted layout before the corrected one — a visible flicker. `useLayoutEffect` runs after the DOM is updated but **before the browser paints**, and a state update inside it is processed synchronously before paint, so the user only sees the final position.

```jsx title="Tooltip.jsx"
function Tooltip({ anchorRect, children }) {
  const ref = useRef(null);
  const [height, setHeight] = useState(0);

  useLayoutEffect(() => {
    setHeight(ref.current.getBoundingClientRect().height);
  }, [children]);

  // Prefer above the anchor; flip below it if there is no room.
  const fitsAbove = anchorRect.top - height >= 0;
  const top = fitsAbove ? anchorRect.top - height : anchorRect.bottom;

  return (
    <div ref={ref} style={{ position: 'fixed', left: anchorRect.left, top, background: '#ffd' }}>
      {children}
    </div>
  );
}

function App() {
  const [rect, setRect] = useState(null);
  return (
    <div style={{ padding: 8 }}>
      <button
        onMouseEnter={(e) => setRect(e.currentTarget.getBoundingClientRect())}
        onMouseLeave={() => setRect(null)}
      >
        Hover me
      </button>
      {rect && <Tooltip anchorRect={rect}>Tooltips need measuring</Tooltip>}
    </div>
  );
}
```

On first render `height` is `0`, so the tooltip is placed as if it had no height. The layout effect measures the real height and sets state; React re-renders and commits the corrected position before the browser paints, so the wrong position is never shown. This needs a real browser (a simulated DOM reports every size as zero), so no output is shown. Note that layout effects block painting, so keep them to quick reads and a single state update; during server rendering they do not run at all ([[b4-uselayouteffect]]).

### Measuring elements that change size

A layout effect measures when *React* re-renders. Elements also change size for reasons React does not see: the window resizes, a font loads, an image finishes downloading, a parent's CSS changes. For these, use **`ResizeObserver`**, a browser API that calls you whenever an observed element's size changes. Attaching it with a callback ref that returns a cleanup ([[b4-callback-refs]], React 19) ties the observer exactly to the node's lifetime:

```jsx title="useSize.jsx"
function useSize() {
  const [size, setSize] = useState(null);
  const ref = useCallback((node) => {
    const observer = new ResizeObserver(([entry]) => {
      const { width, height } = entry.contentRect;
      setSize({ width: Math.round(width), height: Math.round(height) });
    });
    observer.observe(node);
    return () => observer.disconnect();
  }, []);
  return [ref, size];
}

function App() {
  const [ref, size] = useSize();
  return (
    <>
      <textarea ref={ref} defaultValue="Drag my corner" />
      <p>{size ? `${size.width} x ${size.height}` : 'measuring...'}</p>
    </>
  );
}
```

The callback is wrapped in `useCallback` with no dependencies so it is created once; an inline function would disconnect and reconnect the observer on every render. `contentRect` measures the content box (without padding and border); use `entry.borderBoxSize` if you need the outer size. `ResizeObserver` callbacks run after layout and before paint, but setting React state from them schedules a normal render, so a one-frame lag is possible.

### Measuring without state

Not every measurement needs to be rendered. If a scroll handler needs to know whether the user is near the bottom of a chat, read `scrollHeight`, `scrollTop` and `clientHeight` from a ref inside the handler and act on it there. Putting the numbers in state would re-render on every scroll event for no benefit.

## Focus Management {#b4-focus-management}

**Focus management** is deliberately moving keyboard focus — the element that receives key presses — when the UI changes, so that keyboard and screen-reader users stay oriented. A mouse user sees a dialog appear and clicks inside it. A keyboard user's focus, unless you move it, stays on the button behind the dialog; pressing Tab walks through the page underneath, and a screen reader announces nothing about the dialog at all. Managing focus is how you make dynamic UI usable without a mouse, and it is required by accessibility guidelines (WCAG 2.4.3, Focus Order).

Most focus management follows four rules:

1. **When new content takes over, move focus into it.** Opening a dialog focuses an element inside it.
2. **When that content goes away, put focus back where it came from.** Closing the dialog returns focus to the button that opened it.
3. **Keep focus inside modal content while it is open** (a **focus trap**), so Tab does not reach the page behind.
4. **Never leave focus on an element that was removed.** If the focused element disappears, the browser moves focus to `<body>` and the user starts over from the top.

### Moving focus in and restoring it

This dialog applies rules 1 and 2. It records which element had focus when it opened, focuses its own Cancel button, and restores the earlier focus in the effect cleanup when it closes:

```jsx title="ConfirmDialog.jsx"
function ConfirmDialog({ onClose }) {
  const cancelRef = useRef(null);

  useEffect(() => {
    const previouslyFocused = document.activeElement;
    cancelRef.current.focus();
    console.log('dialog open, focus on:', document.activeElement.textContent);
    return () => {
      previouslyFocused?.focus();
      console.log('dialog closed, focus on:', document.activeElement.textContent);
    };
  }, []);

  return (
    <div role="dialog" aria-modal="true" aria-labelledby="confirm-title">
      <h2 id="confirm-title">Delete this file?</h2>
      <button ref={cancelRef} onClick={onClose}>Cancel</button>
      <button onClick={onClose}>Delete</button>
    </div>
  );
}

function App() {
  const [open, setOpen] = useState(false);
  return (
    <>
      <button onClick={() => setOpen(true)}>Delete file</button>
      {open && <ConfirmDialog onClose={() => setOpen(false)} />}
    </>
  );
}
```

After clicking "Delete file" and then "Cancel":

```output
dialog open, focus on: Cancel
dialog closed, focus on: Delete file
```

Three choices deserve explanation. The previously focused element is captured inside the effect, before focus moves; captured any later, it would already be the Cancel button. Focus goes to **Cancel**, not Delete, because for a destructive action the safe choice should be the one an accidental Enter press triggers. And restoration happens in the cleanup, which runs whichever way the dialog closes — a button, the Escape key, or the parent unmounting it.

The native `<dialog>` element opened with `showModal()` does rules 1 and 3 for you and, in current browsers, restores focus on close; it is itself an imperative API, so it is a good place to practise what this lesson teaches. Libraries such as Radix UI and React Aria implement all four rules, including the focus trap and Escape handling, and are the usual choice in production.

### Focusing new or changed content

Focus also matters outside dialogs:

- **Client-side navigation.** After a route change ([[b4-route-accessibility]]), move focus to the new page's main heading (give it `tabIndex={-1}` so it can receive focus without entering the Tab order). Otherwise a screen reader stays silent about the new page.
- **Form errors.** After a failed submit, focus the first invalid field, and connect the error text with `aria-describedby` so it is announced ([[b4-accessible-forms]]).
- **Deleting a list item.** Focus the next item, or the list's heading if it was the last one; otherwise focus falls to `<body>` (rule 4).
- **Inline editing.** When "Edit" swaps text for an input, focus the input, and when editing ends, focus the "Edit" button again.

For focus that must happen when an element first appears, a callback ref is often simplest — `ref={(node) => node?.focus()}` — but remember that an inline callback re-runs on every render ([[b4-callback-refs]]), so it would pull focus back on each re-render. Use a stable callback or an effect. The `autoFocus` prop also works: React calls `focus()` on the element when it is inserted, instead of relying on the HTML attribute, which browsers only honour on page load.

> [!IMPORTANT] Focus must be visible
> Moving focus is pointless if the user cannot see where it went. Do not remove focus outlines with `outline: none` unless you replace them; `:focus-visible` lets you show the ring for keyboard users without showing it on mouse clicks.

### Testing focus

Focus behaviour is testable without a browser. With React Testing Library, simulate the keyboard with `user-event` and assert on `document.activeElement` or with `expect(button).toHaveFocus()` ([[b4-testing-interactions]]). Write a test for each rule your component promises, especially focus restoration, which is the easiest to break during refactors.

## How it works internally

Every pattern in this lesson rests on the commit timing from [[b4-ref-lifecycle]]. React attaches refs after updating the DOM and before running layout effects, so in a layout effect the element exists, has its final attributes and styles, and can be measured — and because the browser has not painted yet, any state set there produces a synchronous re-render whose result is what the user first sees. Regular effects run after paint, which is why they are fine for focus (focus does not change layout) but can flicker for measurement.

`useImperativeHandle` hooks into the same point: during the commit's layout phase React calls your `createHandle` function and assigns the result to the parent's ref (or passes it to a callback ref), and on unmount it clears it. That is why a parent's effect can call `ref.current.restart()` safely: child layout work completes before parent effects run.

## In real systems

Component libraries are the main producers of imperative APIs. Text inputs forward their DOM ref so forms can focus fields. Virtualised lists expose `scrollToIndex(i)`. Rich-text editors expose `insertText`, `focus` and `getHTML`. Carousels expose `next()` and `goTo(i)` while also accepting a controlled `index` prop for callers that prefer state. Positioning libraries such as Floating UI measure the anchor and floating elements in layout effects and with `ResizeObserver`. Dialog, menu and popover components in Radix UI and React Aria implement focus moving, trapping and restoration so application code does not have to.

## Trade-offs and alternatives

Imperative APIs make sense for momentary actions but make data flow harder to follow, because a parent can change a child's behaviour without changing its props. They are also harder to test in isolation and invisible to tools like React DevTools.

| Option | Strength | Weakness |
|---|---|---|
| Props/state only | Predictable, serialisable, easy to test | Cannot express moments (focus, scroll, play) |
| Expose DOM node via forwarded ref | Flexible; works with third-party tools | Couples callers to internal markup |
| Custom handle via `useImperativeHandle` | Narrow, stable, encapsulated | More code; still imperative |
| Event-like prop (`focusRequest={counter}`) | Stays declarative | Awkward; easy to misuse |

For measurement, `useLayoutEffect` gives flicker-free results when React causes the change; `ResizeObserver` handles changes from outside React; CSS (flexbox, grid, container queries, `field-sizing: content` for auto-growing textareas in supporting browsers) can often remove the need to measure at all, and is the cheapest option when it works.

## Common mistakes

**Using imperative methods for state.** `modalRef.current.open()` hides the modal's state from its parent. Pass `open` as a prop.

**Measuring in `useEffect` and then repositioning.** Users see the first, wrong position for a frame. Measure in `useLayoutEffect`.

**Measuring in render.** The ref is not attached yet, and even on re-renders the node reflects the previous commit.

**Stealing focus on every render.** An inline `ref={(n) => n?.focus()}` or an effect without dependencies re-focuses whenever the component re-renders, fighting the user. Run focus code on the transition you care about.

**Forgetting focus restoration.** After closing a dialog, focus lands on `<body>` and keyboard users must tab through the whole page again.

> [!MISTAKE] Focusing an element that is not focusable
> `div.focus()` does nothing unless the element is focusable. Give non-interactive targets such as headings `tabIndex={-1}`, which makes them focusable by script but keeps them out of the Tab order.

## Interview perspective

**"When would you expose an imperative API from a component?"** Give the state test, then examples: focus, scroll, media, measurement, third-party widgets. A strong answer adds that the component should expose a narrow handle, not the raw DOM node, and should still accept state as props where possible.

**"Why `useLayoutEffect` for measurement?"** Because it runs after DOM mutation and before paint, and updates scheduled inside it are applied before the browser paints, so there is no flicker. Follow-up: it blocks painting and does not run on the server.

**"Walk me through accessible dialog focus."** Move focus in on open, trap Tab inside, close on Escape, restore focus to the opener on close, and label the dialog with `aria-labelledby`. Mention the native `<dialog>` element and established libraries.

```quiz
Q: A parent needs to know whether a sidebar is collapsed so it can change its own layout. Which design fits?
- [ ] Expose `collapse()` and `expand()` through `useImperativeHandle`
- [ ] Expose `isCollapsed()` through `useImperativeHandle`
- [x] Make `collapsed` a prop owned by the parent, with an `onToggle` callback
> Collapsed is a lasting fact that affects rendering, so it is state. Imperative methods would hide it from the parent; a getter would not re-render the parent when it changes.
```

```quiz
Q: A tooltip measures its own height and repositions itself. Why use `useLayoutEffect` instead of `useEffect`?
- [ ] `useEffect` runs before the DOM node exists
- [x] `useLayoutEffect` runs before paint, so the corrected position is the first one the user sees
- [ ] `useLayoutEffect` measurements are more accurate
> Both run after the DOM is updated and both can measure. The difference is timing: `useEffect` usually runs after paint, so the user may see the wrong position for a frame.
```

```quiz
Q: A dialog closes and the user's focus ends up on `<body>`. What was missing?
- [ ] A focus trap
- [x] Restoring focus to the element that opened the dialog
- [ ] `aria-modal="true"`
> When the focused element inside the dialog is removed, the browser falls back to `<body>`. Saving `document.activeElement` on open and focusing it on close fixes it. A focus trap matters while the dialog is open, not after it closes.
```

## Practice

1. Build an auto-growing `<textarea>` that sets its height to `scrollHeight` in a layout effect whenever the value changes. Then compare with CSS `field-sizing: content`.
2. Write a `ChatLog` component that exposes `scrollToBottom()` through `useImperativeHandle`, and also scrolls automatically only if the user was already near the bottom.
3. Implement an inline "Edit name" control that focuses the input on edit and returns focus to the Edit button on save or Escape. Test it with React Testing Library and `user-event`.
4. Add a focus trap to `ConfirmDialog`: on Tab from the last button, focus the first; on Shift+Tab from the first, focus the last.
5. Review a component library you use and list which components expose imperative methods. For each, decide whether it could have been a prop.

## Quick revision {#quick-revision}

- Imperative = an action at a moment (focus, scroll, play, measure); declarative = a lasting fact (open, selected, value).
- Test: if it can be expressed as a prop or state, do not use a ref.
- Expose a narrow handle with `useImperativeHandle` instead of the DOM node; verbs, few methods, stable deps.
- Measure after commit: `useLayoutEffect` for flicker-free reads and re-positioning; `ResizeObserver` (via a stable callback ref with cleanup) for size changes React does not cause.
- Reading layout forces layout; avoid interleaved read/write loops (layout thrashing).
- Focus rules: move focus into new content, restore it when content closes, trap it in modals, never let it fall to `<body>`.
- Capture `document.activeElement` before moving focus; restore in the effect cleanup.
- Use `tabIndex={-1}` for programmatic focus on non-interactive elements; keep focus visible.

## Key takeaways {#key-takeaways}

- Use imperative APIs only for momentary actions that state cannot describe, and keep everything else in props and state.
- When a component accepts commands, expose a small, named handle rather than its DOM node.
- Measure DOM nodes in `useLayoutEffect` to avoid flicker, and use `ResizeObserver` for size changes from outside React.
- Good focus management moves focus into new content, keeps it there for modals and returns it when the content closes.
- All of these work because React attaches refs and runs layout effects after DOM updates and before paint.
