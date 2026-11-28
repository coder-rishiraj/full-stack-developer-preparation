---
summary: Every React event handler receives a synthetic event, a React-made wrapper around the browser's native event. You will learn what the wrapper contains, why React creates it, how it is dispatched from a single listener at the root, and exactly where it behaves differently from the native event you would get from addEventListener.
difficulty: intermediate
minutes: 45
objectives:
  - Explain what a synthetic event is and why React wraps native events
  - Use target, currentTarget and nativeEvent correctly inside a handler
  - Trace how a click travels from the DOM to a React handler through root-level delegation
  - Compare synthetic and native events, including onChange, onScroll, focus events and passive listeners
  - Debug code that relies on removed behaviour such as event pooling or `return false`
---

## Introduction

When you write `onClick={(e) => ...}`, what is `e`? It looks like a browser `MouseEvent`: it has `clientX`, `target`, `preventDefault()`. But log its constructor and you see something else:

```jsx title="WhatIsE.jsx"
function WhatIsE() {
  function handleClick(e) {
    console.log(e.constructor.name);
    console.log(e.nativeEvent.constructor.name);
    console.log(e.type, e.nativeEvent.type);
  }
  return <button onClick={handleClick}>Inspect</button>;
}
```

One click prints (React 19, in a browser):

```output
SyntheticBaseEvent
MouseEvent
click click
```

`e` is a **synthetic event**: an object React creates for each dispatch, which wraps the browser's native event and exposes the same core interface. The native event is still there, on `e.nativeEvent`. This lesson explains why React adds this layer, how it is built, and where it differs from the native event; the differences are collected in their own section below.

Knowing this matters in practice. Most of the time a synthetic event behaves exactly like a native one, so you can use what you know about DOM events ([[b3-event-object]]). The rare differences (`onChange` firing on every keystroke, `onScroll` not bubbling, `preventDefault` failing in a wheel handler) are exactly the bugs that are hard to diagnose without knowing the layer exists.

## Before you start

- [[b4-react-events]] — how handlers are attached in JSX.
- [[b3-event-object]] — the native event's properties and methods.
- [[b3-event-delegation]] — one ancestor listener handling events for many children, which React does for you.
- [[b3-event-target-currenttarget]] — the difference between the element that was hit and the element whose handler is running.

## The intuition

Imagine an embassy that receives letters in many languages and hands each official a translated copy with the original stapled to the back. The officials (your handlers) work with one consistent format; anyone who needs the original can turn the page. The embassy also has one mailroom (the root listener) instead of a letterbox on every desk.

The analogy stops in one place: the translated copy is not detached from the original. Calling `e.preventDefault()` on the synthetic event acts on the real native event; it is not a request on paper.

## What a synthetic event contains

A synthetic event has the standard fields and methods you know from the DOM, copied or forwarded from the native event:

| Member | Meaning |
|---|---|
| `type` | React's event name in lowercase, such as `"click"` or `"change"` |
| `target` | The DOM node where the event originated |
| `currentTarget` | The DOM node whose React handler is currently running |
| `nativeEvent` | The underlying browser event |
| `bubbles`, `cancelable`, `eventPhase`, `isTrusted`, `timeStamp` | Copied from the native event |
| `defaultPrevented` | Whether the default action has been prevented |
| `preventDefault()` | Calls the native `preventDefault()` and records it |
| `stopPropagation()` | Stops React propagation and calls the native `stopPropagation()` |
| `isDefaultPrevented()`, `isPropagationStopped()` | React-specific boolean checks |
| `persist()` | Does nothing since React 17; kept for compatibility |

Each event category adds its own fields through a specific interface: mouse events have `clientX`, `button` and `relatedTarget`; keyboard events have `key`, `code` and `repeat`; focus events have `relatedTarget`; and so on. React uses these interfaces to normalise a few properties across browsers (for example computing `key` values for older browsers), which mattered much more when React was created than it does with today's evergreen browsers.

### target versus currentTarget

The distinction works as it does in the DOM, but it is worth seeing once in React, because `currentTarget` is the one you usually want:

```jsx title="Targets.jsx"
function Targets() {
  function handleClick(e) {
    console.log('target:', e.target.tagName);
    console.log('currentTarget:', e.currentTarget.tagName);
  }
  return (
    <button onClick={handleClick}>
      <strong>Bold</strong> text
    </button>
  );
}
```

Clicking the bold word prints:

```output
target: STRONG
currentTarget: BUTTON
```

`target` is the innermost element under the pointer, which may be any descendant. `currentTarget` is the element the handler was attached to. Code such as `e.target.dataset.id` breaks as soon as someone wraps the label in a `<span>`; `e.currentTarget.dataset.id` does not. In TypeScript, `React.MouseEvent<HTMLButtonElement>` types `currentTarget` as the button, while `target` is only `EventTarget`, which reflects the same truth.

`currentTarget` is only meaningful while the handler runs. React sets it to `null` after dispatch, so reading it later (in a `setTimeout` or after an `await`) gives `null`. Copy what you need into a variable first.

## How it works internally

React 17 and later attach their listeners to the **root container**, the DOM node you passed to `createRoot`. React 16 and earlier attached them to `document`. For almost every supported event type React registers two native listeners on the root: one for the capture phase and one for the bubble phase.

```mermaid title="From native click to React handlers"
sequenceDiagram
  participant B as Browser
  participant R as Root container listener
  participant F as React fiber tree
  participant H as Your handlers
  B->>R: native click reaches root
  R->>F: find fiber for event.target
  F->>R: collect onClick handlers from target up to root
  R->>R: create one SyntheticEvent wrapping the native event
  R->>H: call each handler, updating currentTarget
  H-->>R: state updates are batched
  R->>B: one re-render after dispatch
```

When a click happens on a button, the native event propagates through the DOM as usual. When it reaches the root container, React's listener runs. It finds the fiber (React's internal node, see [[b4-fiber]]) that corresponds to `event.target`, walks up the fiber tree collecting every `onClick` handler along the path, creates one synthetic event, and calls the handlers from innermost to outermost, setting `currentTarget` before each call. If a handler calls `stopPropagation()`, the loop stops. State updates during the loop are batched into one render.

Because React walks the **fiber tree**, not the DOM tree, events from inside a portal reach handlers on React ancestors even when the portal's DOM nodes live elsewhere. [[b4-event-propagation]] covers that and the capture phase in detail.

This design has three benefits. React manages a fixed, small number of listeners no matter how many elements have handlers. Swapping a handler between renders costs nothing in the DOM. And React can give every handler the same object shape and the same propagation rules, including for events it simulates (such as `onMouseEnter`, below).

### Event pooling is gone

React 16 and earlier reused synthetic event objects from a pool: after your handler returned, every property was reset to `null`. Reading `e.target` inside a `setTimeout` or after an `await` returned `null`, and the fix was `e.persist()`. **React 17 removed pooling.** Synthetic events are ordinary objects that keep their properties, and `persist()` is a no-op. The one exception is `currentTarget`, which is reset after dispatch as shown above, because it describes a moment in propagation rather than the event itself. Old tutorials and Stack Overflow answers still recommend `persist()`; in React 17 and later it is unnecessary.

## Native vs Synthetic Events {#b4-native-vs-synthetic-events}

A **native event** is the object the browser creates and passes to listeners registered with `addEventListener`. A **synthetic event** is the wrapper React creates and passes to handlers registered through JSX props such as `onClick`. They share the same core interface, and a synthetic event always holds its native event in `e.nativeEvent`. This section lists the places where they differ, with what each difference means for code you write. Behaviour described here is React 19 (and React 17+ unless stated otherwise).

### Where the listener lives

`button.addEventListener('click', fn)` puts the listener on the button. `<button onClick={fn}>` registers nothing on the button; React's listener is on the root container. The practical effect is **ordering**: during the bubble phase a native listener on the button runs *before* React's `onClick` handlers, because the event reaches the button before it reaches the root. Running the following in a browser shows it:

```jsx title="Order.jsx"
function Order() {
  const ref = useRef(null);
  useEffect(() => {
    const el = ref.current;
    const native = () => console.log('native listener on button');
    el.addEventListener('click', native);
    return () => el.removeEventListener('click', native);
  }, []);
  return (
    <button ref={ref} onClick={() => console.log('React onClick')}>
      Click
    </button>
  );
}
```

```output
native listener on button
React onClick
```

It follows that calling `e.stopPropagation()` in a React handler cannot stop a native listener that sits *below* the root, because that listener has already run. It can stop native listeners above the root, on `document` or `window`, since React calls the native `stopPropagation()` while the event is at the root. This is why "my outside-click listener on `document` stopped firing" bugs appear when a component stops propagation.

### `onChange` means "on every edit"

In the DOM, the `change` event on a text input fires when the input loses focus after its value changed, and the `input` event fires on every edit. React's `onChange` on text inputs and textareas listens to the native **`input`** event (plus a few others), so it fires on every keystroke. The synthetic event's `type` is still `"change"` while `e.nativeEvent.type` is `"input"`. This is deliberate: controlled inputs ([[b4-controlled-forms]]) need every edit to update state. If you need the "commit on blur" behaviour, use `onBlur`.

### Bubbling differences

Some events are made to behave differently from their native counterparts:

| React prop | Native behaviour | React behaviour |
|---|---|---|
| `onFocus`, `onBlur` | `focus`/`blur` do not bubble | Bubble; React uses `focusin`/`focusout` (since React 17) |
| `onMouseEnter`, `onMouseLeave` | Do not bubble | Do not bubble; React computes them from `mouseover`/`mouseout` |
| `onScroll` | Does not bubble | Does not bubble since React 17 (React 16 emulated bubbling) |
| `onChange` on text inputs | Fires on blur after change | Fires on every edit, via `input` |

The `onFocus` row is useful: a parent `<div onFocus>` sees focus entering any descendant field, which is handy for forms and menus. To tell whether focus moved *within* the container, compare `e.relatedTarget` with `e.currentTarget.contains(...)`.

### Passive listeners for touch and wheel

Browsers can scroll smoothly only if they know a touch or wheel listener will not call `preventDefault()`; such listeners are called **passive** ([[b3-event-listener-options]]). React 17+ registers its root listeners for `touchstart`, `touchmove` and `wheel` as passive. As a result, `e.preventDefault()` inside `onWheel`, `onTouchStart` or `onTouchMove` has no effect, and the browser logs a warning about a passive listener. To block scrolling for a custom zoom or a drawing canvas, attach a native listener with `{ passive: false }` in an Effect:

```jsx title="ZoomCanvas.jsx"
function ZoomCanvas() {
  const ref = useRef(null);
  useEffect(() => {
    const el = ref.current;
    function onWheel(e) {
      e.preventDefault(); // works: this listener is not passive
      console.log('zoom by', Math.sign(e.deltaY));
    }
    el.addEventListener('wheel', onWheel, { passive: false });
    return () => el.removeEventListener('wheel', onWheel);
  }, []);
  return <div ref={ref} style={{ height: 200, background: '#ddd' }}>Scroll to zoom</div>;
}
```

This was not run in a real browser here; scrolling the wheel over the box logs `zoom by 1` or `zoom by -1` and the page does not scroll.

### `return false` does nothing

In inline HTML handlers (`<a onclick="return false">`), returning `false` cancels the default action. React ignores the return value. You must call `e.preventDefault()` explicitly; [[b4-event-propagation]] shows the details.

### Event types React does not cover

React supports a fixed list of event props. For events outside it, or targets outside your tree (`window` resize, `document` visibility change, `matchMedia`, a WebSocket), use `addEventListener` in an Effect with cleanup. Custom events dispatched with `dispatchEvent(new CustomEvent('my-event'))` ([[b3-custom-events]]) are not delivered to JSX props on ordinary elements; listen to them natively too.

### Summary table

| Aspect | Native (`addEventListener`) | Synthetic (JSX prop) |
|---|---|---|
| Registered on | The element you choose | The root container (React 17+) |
| Object | `MouseEvent`, `KeyboardEvent`, ... | `SyntheticBaseEvent` wrapping the native one |
| Listener options | `capture`, `passive`, `once`, `signal` | Capture via `onXCapture` only |
| Cleanup | Your job | Automatic on unmount or prop change |
| Propagation path | DOM tree | React tree (matters for portals) |
| `return false` | Cancels default only in inline HTML handlers | Ignored |

## In real systems

Most application code never touches `nativeEvent`. It appears in libraries: drag-and-drop libraries read pointer coordinates and pointer ids, rich-text editors read `nativeEvent.isComposing` to avoid handling keys during IME composition (typing Chinese or Japanese), and analytics wrappers read `isTrusted` to ignore scripted clicks.

Micro-frontends and widgets embedded in non-React pages benefit directly from root-level listeners: since React 17, two React versions on one page attach to their own roots and no longer fight over `document`. Component libraries that close menus on outside clicks typically listen on `document` in the capture phase, so a `stopPropagation()` inside the application cannot break them.

## Trade-offs and alternatives

The synthetic layer buys consistency and cheap handler updates. It costs a small amount of indirection, a fixed set of supported events, and listener options you cannot set from JSX. When you hit those limits, a native listener in an Effect is the standard escape hatch, at the price of managing cleanup and remembering that it runs in a different order from React handlers.

## Common mistakes

**Calling `e.persist()` or copying the event "because of pooling".** Harmless but unnecessary in React 17+. Do copy `currentTarget` before an `await`.

**Using `e.target` where you meant `e.currentTarget`.** It works until a child element is clicked.

**Expecting `onChange` to fire on blur.** It fires per keystroke; use `onBlur` for commit-on-leave.

**Calling `preventDefault()` in `onWheel` or `onTouchMove`.** The React listener is passive; use a native listener with `{ passive: false }`.

**Expecting `stopPropagation()` to block a native listener on a child or on the same root.** It only affects React handlers and native listeners above the root.

## Interview perspective

**"What is a synthetic event and why does React use it?"** A cross-browser wrapper with the native interface, created by React's root-level delegated listener. Strong answers mention that delegation is at the root container since React 17, that pooling was removed in 17, and that `nativeEvent` is available.

**"Why does `onChange` fire on every keystroke?"** React maps it to the native `input` event so controlled inputs can stay in sync.

**Follow-up: "Why might `preventDefault` not work in a wheel handler?"** React registers wheel and touch listeners as passive; attach a non-passive native listener.

```quiz
Q: In React 19, a handler does `await save(); console.log(e.currentTarget);`. What is logged?
- [ ] The button, because pooling was removed in React 17
- [x] `null`, because React clears `currentTarget` after dispatch
- [ ] An error, because synthetic events are destroyed after the handler
- [ ] The root container
> Pooling is gone, so most fields such as `type` and `target` survive. `currentTarget` describes the element whose handler is running and React resets it once dispatch finishes, so read it before the `await`.
```

```quiz
Q: A native `click` listener is added to a button with `addEventListener`, and the same button has a React `onClick`. Which runs first in the bubble phase?
- [x] The native listener, because React's listener is on the root container
- [ ] React's `onClick`, because React registers first
- [ ] They run in random order
- [ ] Only one of them runs
> The native event reaches the button before it reaches the root container, where React dispatches synthetic events. React's capture-phase handlers (`onClickCapture`) are different: they run during the capture phase, before both.
```

## Practice

1. Log `e`, `e.nativeEvent`, `e.type` and `e.nativeEvent.type` from `onChange` on an input, and explain the two types.
2. Build a menu that closes when focus leaves it, using `onBlur` on the container and `e.relatedTarget`.
3. Write a component with a native `document` click listener and a React handler that stops propagation. Predict which logs appear, then run it.
4. Implement wheel zoom on a canvas with a non-passive native `wheel` listener and proper cleanup.

## Quick revision {#quick-revision}

- Handlers receive a `SyntheticBaseEvent` wrapping the native event, available as `e.nativeEvent`.
- React 17+ listens at the root container (React 16: `document`), for both capture and bubble phases.
- React finds the target's fiber, collects handlers up the React tree and calls them with one synthetic event; updates are batched.
- Pooling was removed in React 17; `persist()` is a no-op; `currentTarget` is still reset to `null` after dispatch.
- Native listeners below the root run before React bubble handlers; `stopPropagation()` cannot stop them.
- `onChange` on text inputs uses the native `input` event; `onFocus`/`onBlur` bubble via `focusin`/`focusout`; `onScroll` does not bubble; `onMouseEnter`/`onMouseLeave` do not bubble.
- `touchstart`, `touchmove`, `wheel` React listeners are passive; `preventDefault()` there has no effect.
- `return false` is ignored; call `preventDefault()`.

## Key takeaways {#key-takeaways}

- A synthetic event is a consistent wrapper; the native event is always reachable.
- Root-level delegation explains handler ordering, `stopPropagation` limits and portal behaviour.
- Pooling is history; only `currentTarget` disappears after the handler.
- Learn the handful of deliberate differences: `onChange`, focus bubbling, `onScroll`, passive wheel and touch.
- Use native listeners in Effects when you need options, targets or events React does not provide.
