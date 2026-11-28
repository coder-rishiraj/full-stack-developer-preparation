---
summary: A single click can trigger handlers on the clicked element and on every ancestor around it. You will learn how React events travel down in the capture phase and up in the bubble phase, how to stop that travel or cancel the browser's default action, and why events from a portal reach React ancestors that are nowhere near them in the DOM.
difficulty: intermediate
minutes: 60
objectives:
  - Trace the order in which capture and bubble handlers run for a nested click
  - Use onXCapture handlers and explain when capturing is the right tool
  - Distinguish preventDefault from stopPropagation and apply each correctly
  - Explain why stopPropagation in React cannot stop some native listeners
  - Predict how events from a portal propagate through the React tree
---

## Introduction

A card in a list is clickable and opens a detail page. Inside the card is a "Delete" button. A user clicks "Delete", the item is deleted, and then the detail page opens for the item that no longer exists. Nothing is wrong with either handler on its own. The bug is that one click reached both.

That is **event propagation**: after an event happens on an element, it travels through the element's ancestors, giving each one a chance to handle it. The DOM defines it ([[b3-event-bubbling]], [[b3-event-capturing]]) and React reproduces it for its own handlers, with one important twist: React propagates through the **component tree**, not the DOM tree.

This lesson teaches the two directions of travel, bubbling and capturing, the two different ways of interfering (preventing the browser's default action versus stopping propagation), and what happens with portals. Handlers themselves are covered in [[b4-react-events]], and the event object in [[b4-synthetic-events]].

## Before you start

- [[b4-react-events]] — attaching handlers with `onClick` and friends.
- [[b4-synthetic-events]] — the event object and React's root-level listener.
- [[b3-event-type-phase]] — the three DOM phases (capture, target, bubble), useful background.
- [[b4-portals]] — rendering children into a different DOM node, needed for the last section.

## The intuition

Picture the element tree as a set of nested boxes. A click is a stone dropped into the innermost box. First it falls *down* through every enclosing box to reach the target (capturing). Then a ripple travels *back up* through each box to the outermost one (bubbling). Every box can attach a listener to either direction. Any box can say "stop, the ripple goes no further" (stopPropagation). Separately, the browser has a built-in reaction to some stones (a link navigates, a form submits); any box can cancel that reaction (preventDefault) without affecting the ripple at all.

## The order of handlers

Run this component and click the button:

```jsx title="Order.jsx"
function Order() {
  return (
    <div
      onClickCapture={() => console.log('1. div capture')}
      onClick={() => console.log('4. div bubble')}
    >
      <section
        onClickCapture={() => console.log('2. section capture')}
        onClick={() => console.log('3. section bubble')}
      >
        <button>Click</button>
      </section>
    </div>
  );
}
```

```output
1. div capture
2. section capture
3. section bubble
4. div bubble
```

Capture handlers run from the outermost ancestor inward; bubble handlers (the normal `onClick`) run from the target outward. Most code only uses bubble handlers, which is why the next section comes first.

```mermaid title="One click on the button"
flowchart TB
  A["div onClickCapture"] --> B["section onClickCapture"]
  B --> C["button (target)"]
  C --> D["section onClick"]
  D --> E["div onClick"]
```

## Event Bubbling {#b4-event-bubbling}

**Event bubbling** is the rule that an event, after reaching its target element, is delivered to each ancestor in turn, from the nearest parent up to the root. In React, an ordinary handler such as `onClick` on a parent therefore runs when any descendant is clicked, after the descendant's own `onClick`.

Bubbling is what makes this work without extra wiring:

```jsx title="Toolbar.jsx"
function Toolbar() {
  return (
    <div className="toolbar" onClick={() => console.log('toolbar clicked')}>
      <button onClick={() => console.log('play')}>Play</button>
      <button onClick={() => console.log('stop')}>Stop</button>
    </div>
  );
}
```

Clicking "Play" prints:

```output
play
toolbar clicked
```

Both handlers run, innermost first. That is often useful: a parent can observe every interaction inside it, for analytics or for closing a popover when anything in it is chosen. It is also the source of the card bug in the introduction, where the parent's `onClick` should *not* run.

### How React bubbles

React does not rely on the browser to call each handler. As [[b4-synthetic-events]] explains, React listens once at the root container. When the native event arrives there, React walks from the target's fiber up through its React ancestors and calls each `onClick` it finds, passing one synthetic event whose `currentTarget` changes at each step. The result matches DOM bubbling for normal trees; the difference appears with portals (below).

Within the handler, use `e.currentTarget` to know which element's handler is running and `e.target` to know where the click started. A parent that bubbles events from many children can decide what to do from `e.target`, which is event delegation ([[b3-event-delegation]]); in React you rarely need it because attaching handlers to each child is already cheap.

### Events that do not bubble

Not every React event bubbles. `onMouseEnter` and `onMouseLeave` fire only on the element entered or left, matching the DOM. `onScroll` stopped bubbling in React 17. `onFocus` and `onBlur`, which do not bubble in the DOM, *do* bubble in React. [[b4-synthetic-events]] has the full table.

### Choosing what should happen

When a child and its ancestor both handle a click, you have three choices. Let both run, which is correct when the parent is only observing. Stop propagation in the child, which is the usual fix for nested clickable areas (see the stopPropagation section below). Or check in the parent whether the click came from an interactive child, for example `if (e.target.closest('button')) return;`, which keeps the decision in the parent. The first option should be your default; reach for the others when the behaviours genuinely conflict.

## Event Capturing {#b4-event-capturing}

**Event capturing** is the first phase of propagation, in which the event travels from the root down to the target before bubbling back up. In React you handle it by adding `Capture` to the prop name: `onClickCapture`, `onKeyDownCapture`, `onFocusCapture`. Capture handlers run before any bubble handler, starting with the outermost ancestor.

Since React 17, capture handlers are attached to the browser's real capture phase at the root container. That means they run before any native bubble-phase listener on descendants, as well:

```jsx title="CaptureFirst.jsx"
function CaptureFirst() {
  const ref = useRef(null);
  useEffect(() => {
    const el = ref.current;
    const native = () => console.log('native listener on button');
    el.addEventListener('click', native);
    return () => el.removeEventListener('click', native);
  }, []);
  return (
    <div onClickCapture={() => console.log('div capture')}
         onClick={() => console.log('div bubble')}>
      <button ref={ref}>Click</button>
    </div>
  );
}
```

```output
div capture
native listener on button
div bubble
```

### When capturing is the right tool

Capturing is rarely needed, but when it is, nothing else does the job. Its value is that the ancestor sees the event *first*, before any child can react or stop it.

**Blocking interaction in a region.** A "read-only" wrapper or a disabled step in a wizard can call `e.stopPropagation()` in `onClickCapture`, so no handler inside it runs, regardless of how the children are written.

**Logging every interaction.** An analytics wrapper with `onClickCapture` records clicks even when a child stops propagation in its bubble handler.

**Keyboard shortcuts with priority.** A modal can use `onKeyDownCapture` to handle `Escape` before an inner text editor consumes the key.

Stopping propagation in a capture handler stops everything after it, including the target's own `onClick`. Use it deliberately, and prefer making a region `inert` or disabled when the goal is accessibility-correct blocking.

## preventDefault {#b4-prevent-default}

**`preventDefault()`** cancels the browser's built-in action for an event, such as following a link, submitting a form, toggling a checkbox or inserting a typed character. It does **not** stop the event from propagating; ancestors' handlers still run. In React you call it on the synthetic event, which forwards the call to the native event.

The classic case is a form handled by JavaScript:

```jsx title="SearchForm.jsx"
function SearchForm() {
  function handleSubmit(e) {
    e.preventDefault(); // stop the full-page navigation to the form's action URL
    const query = new FormData(e.currentTarget).get('q');
    console.log('searching for', query);
  }
  return (
    <form onSubmit={handleSubmit}>
      <input name="q" defaultValue="react" />
      <button type="submit">Search</button>
    </form>
  );
}
```

Pressing "Search" prints `searching for react` and the page stays where it is. Without `preventDefault()`, the browser would submit the form and load a new page, discarding your React state. (With React 19 form actions, passing a function to `<form action={fn}>` makes React handle submission for you; see [[b4-form-actions]].)

### Return false does not work

In HTML inline handlers, `return false` cancels the default. React ignores handler return values:

```jsx title="LinkReturnFalse.jsx"
function LinkReturnFalse() {
  return (
    <a href="#section-2" onClick={(e) => { console.log('clicked'); return false; }}>
      Go
    </a>
  );
}
```

The click logs `clicked` and the browser still follows the link. Verified with React 19 in jsdom: after dispatch, the native event's `defaultPrevented` was `false`. Call `e.preventDefault()` instead.

### Checking whether it was prevented

`e.defaultPrevented` (or React's `e.isDefaultPrevented()`) tells later handlers that an earlier one cancelled the default. A parent can respect a child's decision this way without the child stopping propagation, which is a cooperative pattern libraries use.

### Where it has no effect

Some events are not cancelable (`e.cancelable` is `false`), such as `focus` or `scroll`; calling `preventDefault()` does nothing. In React's `onWheel`, `onTouchStart` and `onTouchMove` it also has no effect, because React registers those listeners as passive ([[b4-synthetic-events]]). Use a native listener with `{ passive: false }` there.

## stopPropagation {#b4-stop-propagation}

**`stopPropagation()`** stops an event from reaching any further handlers in its propagation path. Called in a bubble handler, ancestors' handlers do not run. Called in a capture handler, the descendants' capture handlers and all bubble handlers do not run. It does **not** cancel the browser's default action; that is `preventDefault()`.

Here is the fix for the card bug from the introduction:

```jsx title="Card.jsx"
function Card({ title, onOpen, onDelete }) {
  return (
    <div className="card" onClick={onOpen}>
      <h3>{title}</h3>
      <button
        onClick={(e) => {
          e.stopPropagation(); // deleting must not also open the card
          onDelete();
        }}
      >
        Delete
      </button>
    </div>
  );
}

function App() {
  return (
    <Card
      title="Draft"
      onOpen={() => console.log('open')}
      onDelete={() => console.log('delete')}
    />
  );
}
```

Clicking "Delete" prints only `delete`; clicking the title prints `open`.

### What it does and does not stop

The two calls are independent, and the table is worth memorising:

| Call | Ancestors' handlers | Browser default action |
|---|---|---|
| neither | run | happens |
| `preventDefault()` | run | cancelled |
| `stopPropagation()` | skipped | happens |
| both | skipped | cancelled |

Because React's listener is on the root container, `e.stopPropagation()` in a React handler has specific reach. It stops other React handlers. It also calls the native `stopPropagation()` while the native event is at the root, so native listeners on `document` and `window` do not run. It cannot stop native listeners on elements *below* the root, because those already ran before the event reached React, nor other native listeners registered on the root itself. A test with React 19 in jsdom confirmed this: after a React handler stopped propagation, a native listener on the root container still ran and one on `document` did not.

### Why to use it sparingly

Every `stopPropagation()` makes an event invisible to code you did not write: analytics wrappers, "click outside to close" logic in dropdowns, and keyboard shortcut managers. A popover listening on `document` will not close when a user clicks an element that stops propagation, which is a common bug report. Prefer alternatives when they fit: check `e.target` in the parent, check `e.defaultPrevented`, or restructure so the clickable areas are not nested (a card link and a sibling delete button inside a non-clickable container). When you do stop propagation, do it at the narrowest element and with a comment saying why.

Libraries that need to observe all clicks defend themselves by listening on `document` in the **capture** phase, which runs before React's bubble handlers and therefore before any `stopPropagation()` in them.

## Events Through Portals {#b4-portal-events}

**Events through portals** describes how an event that happens inside a portal propagates. A portal ([[b4-portals]]) renders children into a different DOM node, such as a modal rendered into `document.body`, while keeping them in the same place in the React tree. React propagates synthetic events through the **React tree**, so an event inside the portal bubbles to the portal's React ancestors even though they are not its DOM ancestors.

```jsx title="PortalBubbling.jsx"
import { createPortal } from 'react-dom';

function App() {
  return (
    <div onClick={(e) => console.log('App div saw click from', e.target.textContent)}>
      <p>Main content</p>
      {createPortal(<button>Inside modal</button>, document.body)}
    </div>
  );
}
```

Clicking "Inside modal" prints:

```output
App div saw click from Inside modal
```

In the DOM, the button is a child of `body`, nowhere inside the `div`. A native listener on that `div` would never see the click. React's handler does, because in the component tree the button is the `div`'s child. A test with React 19 in jsdom confirmed both halves: the React `onClick` on the wrapper ran, and a native listener on the app's root container did not.

### Why React chose this

The component tree expresses ownership. A `Modal` rendered by `ProductPage` is logically part of the product page: its context values come from there, and so should its events. This makes it possible for a parent to observe events from a dropdown or tooltip it rendered, and keeps behaviour stable when a component is moved into a portal for styling reasons (escaping `overflow: hidden` or `z-index` stacking).

### The surprise and how to handle it

The flip side is that ancestors may react to events they did not expect. A clickable table row that renders a context menu through a portal will receive clicks from inside that menu, and may navigate. Typical fixes:

- Stop propagation at the portal boundary: wrap the portal content in an element with `onClick={(e) => e.stopPropagation()}` (and the same for other events you care about). This makes the portal behave like a separate DOM island for React handlers.
- In the ancestor, ignore events whose target is not inside its own DOM node: `if (!e.currentTarget.contains(e.target)) return;`. `contains` uses the DOM, so portal content fails the check.

"Click outside to close" logic needs the opposite care: a native `document` listener that checks `menuRef.current.contains(e.target)` treats clicks inside a portal-rendered submenu as outside, because DOM containment ignores the React tree. Keep refs to every portal part, or let the library handle it. [[b4-portal-event-propagation]] goes further into these patterns.

## How it works internally

Since React 17 React registers, for most event types, a capture listener and a bubble listener on each root container and on each portal container. When a native event fires, the browser calls React's root capture listener during the capture phase; React then collects all `onXCapture` handlers on the React path from root to target and calls them outermost first. Later, in the bubble phase, React's bubble listener collects all `onX` handlers from target to root and calls them innermost first. `stopPropagation()` sets a flag that stops React's loop and also calls the native method. `preventDefault()` calls the native method and sets `defaultPrevented`. All state updates from both passes are batched.

Before React 17, both phases were simulated from a single listener on `document`, so `onClickCapture` ran during the native *bubble* phase and `e.stopPropagation()` could not stop native `document` listeners that were registered earlier. Code written for React 16 sometimes depends on that and breaks on upgrade.

## In real systems

Component libraries use these rules constantly. Menus stop propagation of clicks on items so a surrounding clickable row does not activate. Dialogs use `onKeyDownCapture` to handle `Escape` first. Forms call `preventDefault()` in `onSubmit` unless they use React 19 form actions. Analytics and session-replay tools listen on `document` in the capture phase so they cannot be blocked. Design systems that render popovers through portals either stop event propagation at the portal root or document clearly that events bubble to the trigger's ancestors.

## Common mistakes

**Confusing `preventDefault` with `stopPropagation`.** One cancels the browser's action, the other stops other handlers. A link inside a clickable card needs `stopPropagation()`; a form handled in JavaScript needs `preventDefault()`.

**Returning `false` to cancel a default.** React ignores it.

**Stopping propagation everywhere "to be safe".** It breaks outside-click detection and analytics. Stop only where two handlers conflict.

**Expecting `stopPropagation()` in React to block a native listener on a child element.** That listener has already run.

**Forgetting portals bubble through the React tree.** Clicks in a modal reach the component that rendered it.

**Using `contains()` to decide whether a click is "inside" a portal-based component.** DOM containment does not follow the React tree.

## Interview perspective

**"Explain event bubbling and capturing in React."** Capture handlers (`onClickCapture`) run root-to-target first, then bubble handlers (`onClick`) target-to-root. React dispatches both from listeners on the root container (React 17+), along the React tree.

**"What is the difference between `preventDefault` and `stopPropagation`?"** Use the four-row table. Interviewers often follow with "how do you stop a form submission?" (preventDefault) and "how do you stop a parent's click handler?" (stopPropagation).

**"Do events from a portal bubble to its parent component?"** Yes, through the React tree, even though the DOM parent is elsewhere. Mention the consequences for `contains()` checks.

**Follow-up: "Why might an outside-click listener stop working?"** A component calls `stopPropagation()`, which prevents bubbling to `document`; listen in the capture phase to avoid it.

```quiz
Q: A div has `onClickCapture={A}` and `onClick={B}`; its child button has `onClick={C}`. Clicking the button runs handlers in which order?
- [ ] C, B, A
- [ ] A, B, C
- [x] A, C, B
- [ ] C, A, B
> Capture handlers run first, from the outermost ancestor inward, so A runs before anything else. Then bubbling starts at the target (C) and moves outward to the div (B).
```

```quiz
Q: A "Delete" link inside a clickable card navigates to `#` and also opens the card. Which fix stops both problems?
- [ ] `return false` from the link's handler
- [ ] `e.stopPropagation()` only
- [ ] `e.preventDefault()` only
- [x] `e.preventDefault()` and `e.stopPropagation()`
> Navigation is the browser's default action, cancelled only by `preventDefault()`. Opening the card is the ancestor's handler, skipped only by `stopPropagation()`. React ignores `return false`. Better still, use a `<button>` for an action that is not navigation.
```

```quiz
Q: A modal is rendered with `createPortal` into `document.body` from inside `<div onClick={log}>`. A button in the modal is clicked. Does `log` run?
- [x] Yes, because React propagates events through the component tree
- [ ] No, because the button is not inside the div in the DOM
- [ ] Only if the modal uses `onClickCapture`
- [ ] Only in React 16
> React handlers follow the React tree, where the modal is the div's child. A native listener on the div would not see the click, since in the DOM the button lives under `body`.
```

## Practice

1. Nest three elements with capture and bubble handlers on each and predict the log for clicks on each level before running it.
2. Build a clickable product card containing a "Favourite" button and a "More" link. Make each control do only its own job.
3. Render a dropdown menu through a portal inside a clickable table row. Make menu clicks not trigger the row, using two different techniques.
4. Write a `ReadOnly` wrapper that blocks all clicks inside it with `onClickCapture`, then explain why `inert` may be the better choice for keyboard users.

## Quick revision {#quick-revision}

- Order: capture handlers outermost to target, then bubble handlers target to outermost.
- `onX` handles bubbling; `onXCapture` handles capturing (real capture phase since React 17).
- Bubbling lets parents observe children; it causes nested clickable-area bugs.
- `onMouseEnter`/`onMouseLeave` and (since 17) `onScroll` do not bubble; `onFocus`/`onBlur` do in React.
- `preventDefault()` cancels the browser's action but not propagation; `return false` is ignored.
- `stopPropagation()` skips later handlers but not the default action.
- React's `stopPropagation()` stops React handlers and native listeners above the root, not native listeners below or on the root.
- Portal events bubble through the React tree, not the DOM tree; `contains()` follows the DOM.
- Use `stopPropagation()` narrowly; outside-click and analytics code depend on events reaching `document`.

## Key takeaways {#key-takeaways}

- An event visits every ancestor twice: once on the way down (capture), once on the way up (bubble).
- Cancelling the browser's action and stopping propagation are separate tools for separate problems.
- React dispatches from the root container along the React component tree, which explains ordering and portal behaviour.
- Capture handlers are for ancestors that must act first, such as blockers, loggers and shortcuts.
- Stopping propagation has costs for code you cannot see; prefer targeted checks when possible.
