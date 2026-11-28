---
summary: A portal lets a React component render part of its output into a different DOM node, such as a modal mounted on `document.body`, while staying in the same place in the React tree. You will learn why modals and tooltips need this, how `createPortal` works, and why context, state and events still follow the React tree rather than the DOM.
difficulty: intermediate
minutes: 40
objectives:
  - Explain which CSS problems (overflow clipping, stacking contexts, transformed ancestors) portals solve
  - Render a modal or tooltip into a separate DOM node with `createPortal`
  - Predict how context, state and React events behave for content rendered through a portal
  - Debug "click outside" and parent-handler bugs caused by events bubbling out of a portal
  - Choose between a portal, the native `<dialog>` element and the Popover API
---

## Introduction

A component decides *what* to render, and React normally puts that output inside the component's parent DOM node. That rule is what makes React predictable: the DOM tree mirrors the component tree. Most of the time it is exactly what you want.

It stops being what you want when a piece of UI must visually escape its surroundings. A dropdown menu inside a card with `overflow: hidden` gets cut off at the card's edge. A modal opened from a deeply nested button ends up underneath a sticky header, however large its `z-index`, because the button's ancestors created a separate stacking context. A tooltip with `position: fixed` stops being fixed to the viewport because some ancestor has a CSS `transform`. None of these are React bugs; they are CSS rules about how a box is laid out relative to its DOM ancestors.

A **portal** solves this. It lets a component render some of its children into a *different* DOM node, usually one placed directly under `<body>`, while the component that rendered them keeps owning them. In the DOM, the modal sits at the top level, where no ancestor can clip it. In React, the modal is still a child of the component that opened it: it reads the same context, its state lives in the same place, and its events bubble to the same React parents.

That double identity is the whole topic. The first half of this lesson covers the rendering side; the section on [[b4-portal-event-propagation|portal event propagation]] covers the event side, which is where most portal bugs come from.

## Before you start

- **React DOM and roots** — how `createRoot` attaches a React tree to a DOM container. See [[b4-react-dom]].
- **Context** — providing a value high in the tree and reading it below. See [[b4-context-api]].
- **React events** — synthetic events and how they bubble. See [[b4-react-events]] and [[b4-event-propagation]].
- **Effects** — running code after render, which you need for mounting portal containers. See [[b4-useeffect]].

## The intuition

Think of a theatre. The actor (your component) is on stage, part of a scene with other actors (the React tree). For one moment the script calls for a voice from the balcony, so the actor speaks through a speaker mounted up there. The audience hears the voice from the balcony (the DOM position), but the line still belongs to the actor in the scene: the scene's director (context) still applies, and when the audience applauds the line, the applause goes to that actor's scene (event bubbling through the React tree).

The analogy stops working in one place: the balcony is a real location, and anything physically attached to it (native DOM listeners on `body` or `document`) also notices the voice. A portal changes where the DOM nodes live, so DOM-level behaviour follows the DOM, and React-level behaviour follows the React tree.

## Why UI needs to escape its parent

Three CSS mechanisms cause the problems portals fix. It is worth knowing them precisely, because a portal is only the right tool when one of them is in play.

**Overflow clipping.** An element with `overflow: hidden`, `auto` or `scroll` clips descendants that extend past its padding box. A dropdown positioned below a button inside such a container is cut off.

**Stacking contexts.** `z-index` only compares elements within the same **stacking context**. An element creates a new stacking context when it has, among other things, a positioned layout with a `z-index`, `opacity` below 1, a `transform`, a `filter`, or `isolation: isolate`. A modal with `z-index: 9999` nested inside a card with `z-index: 1` and `position: relative` can never rise above a sibling of that card with `z-index: 2`; its 9999 only competes inside the card.

**Containing blocks for fixed positioning.** `position: fixed` normally positions relative to the viewport. If an ancestor has a `transform`, `filter` or `perspective`, that ancestor becomes the containing block instead, and the "fixed" element scrolls with it.

Moving the element's DOM node to a top-level container under `<body>` removes all three problems at once, because the problematic ancestors are no longer ancestors.

## createPortal

**`createPortal(children, domNode, key?)`** is exported from `react-dom`. It returns a special React node that you return from a component (or embed in its JSX) like any other child. When React commits it, the `children` are placed inside `domNode` instead of inside the component's parent DOM node.

```jsx title="Notice.jsx"
import { createPortal } from 'react-dom';

function Notice() {
  return (
    <div style={{ overflow: 'hidden', height: 40, border: '1px solid gray' }}>
      <p>This text lives inside the clipped box.</p>
      {createPortal(
        <p style={{ background: 'gold' }}>This text is rendered directly into body.</p>,
        document.body
      )}
    </div>
  );
}

export default function App() {
  return <Notice />;
}
```

Walk through what React does. During render, `Notice` returns a `div` whose children are a `p` and a portal node. During the commit phase, React creates the `div` and the first `p` under the root container as usual. For the portal node it creates the second `p` and appends it to `document.body`. The second paragraph is not inside the bordered box in the DOM, so the box's `overflow: hidden` cannot clip it.

The arguments:

| Argument | Meaning |
|---|---|
| `children` | Anything React can render: JSX, strings, fragments, arrays |
| `domNode` | An existing DOM element. It must exist at the moment you call `createPortal`, which is during render |
| `key` (optional) | A key for the portal node itself, useful when rendering a list of portals |

The portal does not replace the contents of `domNode`. React appends its children alongside whatever is already there, which is why several portals can share `document.body` or one `#modal-root`.

### A modal with its own container

A common production setup gives modals a dedicated container instead of writing into `body` directly. Writing directly into `body` works, but a named container makes it easy to style the layer, to find portal content in tests, and to mark the rest of the app inert while a modal is open.

```jsx title="Modal.jsx"
import { useState } from 'react';
import { createPortal } from 'react-dom';

function Modal({ onClose, children }) {
  return createPortal(
    <div
      style={{
        position: 'fixed', inset: 0, display: 'grid', placeItems: 'center',
        background: 'rgb(0 0 0 / 0.4)',
      }}
    >
      <div role="dialog" aria-modal="true" aria-labelledby="modal-title"
        style={{ background: 'white', padding: 16, borderRadius: 8 }}>
        {children}
        <button onClick={onClose}>Close</button>
      </div>
    </div>,
    document.body
  );
}

export default function App() {
  const [open, setOpen] = useState(false);
  return (
    <div style={{ transform: 'translateZ(0)', overflow: 'hidden', height: 60 }}>
      <button onClick={() => setOpen(true)}>Open modal</button>
      {open && (
        <Modal onClose={() => setOpen(false)}>
          <h2 id="modal-title">Saved</h2>
          <p>Your changes are stored.</p>
        </Modal>
      )}
    </div>
  );
}
```

The wrapper in `App` deliberately has both a `transform` and `overflow: hidden`. Without the portal, the "fixed" backdrop would be positioned relative to that 60-pixel box and clipped by it. With the portal, the backdrop is a child of `body` and covers the viewport.

Note what did *not* change: the `open` state lives in `App`, `Modal` receives `onClose` as an ordinary prop, and closing the modal unmounts the portal content because `{open && ...}` stops rendering it. When a component that renders a portal unmounts, React removes the portal's DOM nodes from the target container.

## The portal stays in the React tree

The most important property of a portal is that **it changes only where the DOM nodes go**. Everything that React tracks through the component tree behaves as if the portal content were rendered in place:

- **Context** flows into portal content from providers above the component that created the portal.
- **State** of components inside the portal is owned by their position in the React tree, so it survives re-renders of the parent like any other child state.
- **React events** bubble from portal content up through the React ancestors, not the DOM ancestors.
- **Lifecycle**: portal content mounts and unmounts with the component that renders it.

The following program checks the first point. It renders a context consumer through a portal into a separate container and prints that container's HTML. It also passes a ref through a wrapper, which you will use in the worked example.

```jsx title="portal-context.jsx"
import { createContext, useContext, act } from 'react';
import { createPortal } from 'react-dom';
import { createRoot } from 'react-dom/client';

const Theme = createContext('light');
const layer = document.createElement('div');
document.body.appendChild(layer);

function Label() {
  return <span>theme: {useContext(Theme)}</span>;
}

function App() {
  return (
    <Theme value="dark">
      {createPortal(<Label />, layer)}
    </Theme>
  );
}

const root = createRoot(document.getElementById('root'));
await act(() => root.render(<App />));
console.log(layer.innerHTML);
```

```output
<span>theme: dark</span>
```

`Label` is a DOM child of `layer`, which has nothing to do with the provider's DOM position. It still reads `"dark"`, because context lookup walks the **fiber tree** (React's internal tree of components, see [[b4-fiber]]), and in that tree `Label` sits under the provider. Rendering `<Theme value="dark">` directly as a provider is React 19 syntax; in React 18 you write `<Theme.Provider value="dark">`.

> [!NOTE] Why this matters in practice
> Because context flows through portals, a modal can use your router, your theme, your i18n and your data-fetching client without any extra wiring. If portals broke context, every modal would need its own copy of every provider.

## How it works internally

When React renders `createPortal(children, node)`, it creates a fiber with the tag `HostPortal` whose state includes the target container. Children of that fiber are reconciled like any other children: same diffing, same keys, same hooks. The only difference is in the commit phase. When React inserts a host node (a real DOM element), it walks up the fiber tree to find the nearest host parent, and a `HostPortal` fiber counts as a host parent whose DOM node is the portal's container. So DOM insertions for portal children go into the container, while every other walk over the fiber tree (context lookup, error boundaries, Suspense boundaries, event propagation) passes straight through the portal fiber.

```mermaid title="Same React tree, different DOM parents"
flowchart LR
  subgraph ReactTree["React tree"]
    A[App] --> P[Page]
    P --> B[Button]
    P --> M["Portal (HostPortal fiber)"]
    M --> D[Dialog]
  end
  subgraph DOMTree["DOM tree"]
    R["div#root"] --> PD["div.page"]
    PD --> BD["button"]
    BODY["body"] --> R
    BODY --> MR["div#modal-root"]
    MR --> DD["div role=dialog"]
  end
```

Since React 17, React does not attach event listeners to `document`. It attaches them to the root container passed to `createRoot`, and it also attaches them to each portal container the first time a portal renders into it. That is how a click on a node inside `#modal-root`, which is outside `#root` in the DOM, still reaches React's event system.

Error and Suspense boundaries follow the React tree too. If a component inside a portal throws during rendering, the nearest error boundary *above the portal in the React tree* catches it (see [[b4-error-boundaries]]). If it suspends, the nearest `Suspense` boundary above it in the React tree shows its fallback, even though that fallback appears in a completely different DOM location from the suspended content.

## Portal Event Propagation {#b4-portal-event-propagation}

**Portal event propagation** is the rule that a React event fired inside a portal bubbles to the portal's *React* ancestors, not its DOM ancestors. A click on a button inside a modal that is rendered into `document.body` still triggers an `onClick` on the component that rendered the modal, even though, in the DOM, that component's `div` does not contain the button.

React's documentation states this directly: an event fired from inside a portal propagates according to the React tree, not the DOM tree. It follows from the design described above. React builds its synthetic event's propagation path by walking from the target's fiber up through `return` pointers, and a portal fiber is just one more step on that walk. Native DOM events, in contrast, are dispatched by the browser along the DOM tree, so native listeners see the DOM path.

### Seeing both paths at once

This program renders a button through a portal into `#modal-root`, attaches a React `onClick` to the button's React parent, and also attaches native listeners to `#root` and to `body`. Then it clicks the button.

```jsx title="portal-events.jsx"
import { act } from 'react';
import { createPortal } from 'react-dom';
import { createRoot } from 'react-dom/client';

const modalRoot = document.createElement('div');
modalRoot.id = 'modal-root';
document.body.appendChild(modalRoot);

function Parent() {
  return (
    <div onClick={() => console.log('React parent onClick')}>
      {createPortal(<button id="inside">Inside portal</button>, modalRoot)}
    </div>
  );
}

const rootNode = document.getElementById('root');
rootNode.addEventListener('click', () => console.log('native listener on #root'));
document.body.addEventListener('click', () => console.log('native listener on body'));

const root = createRoot(rootNode);
await act(() => root.render(<Parent />));
const button = document.getElementById('inside');
console.log('DOM parent of button:', button.parentElement.id);
button.click();
```

```output
DOM parent of button: modal-root
React parent onClick
native listener on body
```

Read the output line by line:

1. The button's DOM parent is `#modal-root`. The portal moved it out of `#root`.
2. The React `onClick` on `Parent`'s `div` ran. In the React tree the button is its descendant, so the synthetic click bubbled to it.
3. The native listener on `#root` did **not** run. In the DOM the button is not inside `#root`, so the browser's bubbling never passes through it.
4. The native listener on `body` ran, because `#modal-root` is inside `body`.

So there are two independent propagation paths. React handlers follow the component tree; native listeners (including the ones libraries add with `addEventListener` on `document` or `window`) follow the DOM.

### The bugs this causes

Portal propagation is usually what you want: a form can put a date picker in a portal and still receive its `onChange`-style events through normal callbacks and bubbling. It causes surprises in three recurring situations.

**A parent's handler reacts to clicks inside the modal.** A list row has `onClick={openDetails}` and also renders a "Delete" confirmation modal through a portal. Clicking "Cancel" in the modal bubbles through the React tree to the row and opens the details page. The user never clicked the row; visually the modal is nowhere near it.

The fix is to stop propagation at the portal's boundary, or to move the portal out of the clickable element in the React tree:

```jsx title="StopAtPortal.jsx"
import { useState } from 'react';
import { createPortal } from 'react-dom';

function ConfirmDialog({ onCancel }) {
  return createPortal(
    // Stopping here keeps modal clicks from reaching React ancestors such as the row.
    <div role="dialog" onClick={(e) => e.stopPropagation()}>
      <p>Delete this item?</p>
      <button onClick={onCancel}>Cancel</button>
    </div>,
    document.body
  );
}

export default function App() {
  const [confirming, setConfirming] = useState(false);
  const [rowClicks, setRowClicks] = useState(0);
  return (
    <div onClick={() => setRowClicks((n) => n + 1)} style={{ border: '1px solid' }}>
      <p>Row clicked {rowClicks} times</p>
      <button onClick={(e) => { e.stopPropagation(); setConfirming(true); }}>Delete</button>
      {confirming && <ConfirmDialog onCancel={() => setConfirming(false)} />}
    </div>
  );
}
```

Clicking "Cancel" closes the dialog and the row counter stays the same. Remove the `stopPropagation()` in `ConfirmDialog` and each click inside the dialog also increments the row counter. Stopping at the dialog's outermost element is better than adding `stopPropagation` to every button in it, because it covers clicks on the padding and text too.

The structural fix is often cleaner: render `ConfirmDialog` as a sibling of the row (for example from the list component), so the row is not its React ancestor at all.

**"Click outside" detection closes the popover when you click inside it.** A typical click-outside hook adds a native `mousedown` listener on `document` and closes the popover if `!containerRef.current.contains(event.target)`. `contains` is a DOM check. If the popover renders a nested menu through a portal, a click in that menu is outside the container in the DOM, so the popover closes. Fixes: give the hook a list of refs to treat as inside (container and portal content), or check inside-ness with React instead, for example by having the portal content mark the event in a React handler (which runs before native listeners on `document` because React's listener is on the container, deeper in the DOM) and having the document listener ignore marked events.

**Keyboard and focus events also bubble through the React tree.** An `onKeyDown` on a page-level component that handles Escape to clear a search box will also receive Escape presses from a modal rendered inside it. That may be a bug (the modal's Escape both closes the modal and clears the search) or a feature. Decide deliberately, and stop propagation in the modal if the parent should not see its keys. Focus events behave the same way: `onFocus` and `onBlur` on a parent receive focus changes inside its portal children.

> [!WARNING] stopPropagation only affects React's path
> Calling `e.stopPropagation()` on a React synthetic event stops other *React* handlers. Native listeners on `document` or `window` that were attached with `addEventListener` may still run, because the native event has already reached or will still reach them along the DOM path. If you need to hide an event from a third-party native listener, you have to deal with it at the native level.

### Mouse enter and leave

`onMouseEnter` and `onMouseLeave` do not bubble, but React computes them by comparing the React ancestors of the element the pointer left and the element it entered. Moving the pointer from a parent into its portal child therefore does not fire `onMouseLeave` on the parent, because in the React tree the pointer is still inside it. This is useful for hover cards: a tooltip rendered in a portal can be hovered without the trigger's `onMouseLeave` closing it. It also means hover logic will not match what you see on screen if the portal content is far from its parent.

## Worked example: a tooltip that escapes a clipped container

A tooltip needs to sit above everything, so it goes in a portal. Because it is no longer positioned relative to its trigger in the DOM, it has to be positioned with coordinates measured from the trigger.

```jsx title="Tooltip.jsx"
import { useLayoutEffect, useRef, useState } from 'react';
import { createPortal } from 'react-dom';

function Tooltip({ text, children }) {
  const triggerRef = useRef(null);
  const [pos, setPos] = useState(null);

  useLayoutEffect(() => {
    if (!pos?.visible) return;
    const r = triggerRef.current.getBoundingClientRect();
    // Measure before paint so the tooltip never flashes at the wrong place.
    setPos({ visible: true, top: r.bottom + 6, left: r.left });
  }, [pos?.visible]);

  return (
    <>
      <span
        ref={triggerRef}
        onMouseEnter={() => setPos({ visible: true, top: -9999, left: -9999 })}
        onMouseLeave={() => setPos(null)}
        style={{ textDecoration: 'underline dotted' }}
      >
        {children}
      </span>
      {pos?.visible &&
        createPortal(
          <div role="tooltip"
            style={{ position: 'fixed', top: pos.top, left: pos.left,
              background: '#222', color: 'white', padding: '4px 8px', borderRadius: 4 }}>
            {text}
          </div>,
          document.body
        )}
    </>
  );
}

export default function App() {
  return (
    <div style={{ overflow: 'hidden', height: 30, border: '1px solid gray' }}>
      Hover <Tooltip text="Escapes the clipped box">this phrase</Tooltip> to see it.
    </div>
  );
}
```

The steps: hovering sets `visible` with an off-screen placeholder position. React renders the portal, then `useLayoutEffect` runs after the DOM update but before the browser paints, measures the trigger with `getBoundingClientRect`, and sets the real coordinates. The second render also happens before paint, so the user only sees the tooltip in its final place (see [[b4-uselayouteffect]]). Because the coordinates come from the viewport and the tooltip is `position: fixed` under `body`, neither the `overflow: hidden` nor any transformed ancestor affects it. A production tooltip also repositions on scroll and resize and flips when it would leave the viewport; libraries such as Floating UI handle that geometry.

## Portals and server rendering

`createPortal` needs a real DOM node, and there is no DOM on the server. React's server renderer does not support portals:

```jsx title="ssr-portal.jsx"
import { createPortal } from 'react-dom';
import { renderToString } from 'react-dom/server';

function Modal() {
  return createPortal(<p>hi</p>, document.body);
}

try {
  console.log(renderToString(<Modal />));
} catch (e) {
  console.log('Error:', e.message);
}
```

```output
Error: Portals are not currently supported by the server renderer. Render them conditionally so that they only appear on the client render.
```

(The script above runs in a test environment where `document` exists; on a real server `document.body` would already throw a `ReferenceError`.) The standard fix is to render the portal only after the component has mounted in the browser, which also keeps the first client render identical to the server HTML and so avoids a hydration mismatch (see [[b4-hydration-mismatches]]):

```jsx title="ClientPortal.jsx"
import { useEffect, useState } from 'react';
import { createPortal } from 'react-dom';

function ClientPortal({ children }) {
  const [mounted, setMounted] = useState(false);
  useEffect(() => setMounted(true), []); // effects never run on the server
  return mounted ? createPortal(children, document.body) : null;
}

export default function App() {
  return <ClientPortal><p>Rendered into body after mount.</p></ClientPortal>;
}
```

Modals are usually closed on first load anyway, in which case the portal only renders after user interaction and the problem never appears.

## In real systems

Almost every component library uses portals for overlays. Radix UI, Headless UI, MUI and Chakra all render dialogs, popovers, menus, select listboxes, tooltips and toasts through a portal component, usually with a `container` prop so the app can choose the target node (for example a node inside a shadow root or an iframe). Toast systems keep a single portal-rendered region near the end of `body`. Third-party embeds that must render into a node owned by another framework also use portals: a React widget mounted inside a legacy page can portal into an existing element instead of creating a second React root, so it shares state and context with the rest of the React app.

Accessible modals need more than a portal. The portal only moves DOM nodes; you still need to move focus into the dialog when it opens, keep Tab inside it, close it on Escape, return focus to the trigger when it closes, and hide the rest of the page from assistive technology (the `inert` attribute on the app root, or `aria-modal="true"` plus a focus trap). See [[b4-accessible-modals]] and [[b4-focus-management]].

## Trade-offs and alternatives

The web platform now solves part of this problem natively. The **top layer** is a browser-managed layer that sits above every stacking context in the document. Elements enter it through `<dialog>` opened with `showModal()`, through the **Popover API** (`popover` attribute, `showPopover()`), and through fullscreen. An element in the top layer escapes `z-index` and `overflow` problems without being moved in the DOM, and `showModal()` also makes the rest of the page inert and handles Escape.

| Option | Escapes overflow and stacking | Moves DOM node | Built-in focus and Escape | Notes |
|---|---|---|---|---|
| Plain nested element | No | No | No | Fine when no ancestor clips or isolates it |
| `createPortal` | Yes (to wherever the container is) | Yes | No | Works everywhere React DOM works; you add accessibility yourself |
| `<dialog>` + `showModal()` | Yes (top layer) | No | Yes | Needs an effect calling `showModal()`; styling `::backdrop` |
| Popover API | Yes (top layer) | No | Light dismiss and Escape | Supported in current Chromium, Firefox and Safari; anchor positioning support still varies |

A portal remains the most portable choice and is what libraries default to. A native `<dialog>` is a strong choice for modals when you control the design. Many teams combine them: a `<dialog>` rendered through a portal. Avoid a portal when nothing is clipping or isolating the element; it adds positioning work (as the tooltip showed) and the event-propagation surprises above.

## Common mistakes

**Calling `createPortal` before the target node exists.** `document.getElementById('modal-root')` returns `null` if the element is not in the HTML or is created later by an effect, and `createPortal(children, null)` throws "Target container is not a DOM element." Put the container in `index.html`, use `document.body`, or create the node in an effect and render the portal only once it exists.

**Expecting DOM-based CSS selectors to reach portal content.** `.card .menu-item { ... }` does not match a menu item rendered through a portal, because in the DOM it is no longer inside `.card`. Style the portal content with its own classes or put a class on the portal's root.

**Forgetting that events bubble to React parents.** See the row-and-dialog example. If a modal causes unexplained parent handler calls, check the React tree, not the DOM.

**Using `contains()` for inside checks.** DOM containment does not see React ownership. Treat portal content as inside explicitly.

**Rendering a portal during server rendering.** Gate it behind a mounted flag or render it only after user interaction.

**Assuming a portal makes a modal accessible.** It does not manage focus, Escape, or screen-reader isolation.

## Interview perspective

**"What is a portal and when would you use one?"** A good answer names the CSS problems first (overflow clipping, stacking contexts, transformed ancestors for fixed positioning), then says `createPortal` moves the DOM nodes while keeping the React position, and gives modals, tooltips, dropdowns and toasts as uses.

**"If a modal is rendered through a portal into `body`, does it still get context from the app?"** Yes. Context, state, error boundaries and Suspense follow the React tree. Bonus: explain that React walks fibers, and the portal is a fiber like any other, only its DOM insertion target differs.

**"A click in a modal triggers an `onClick` on a table row behind it. Why?"** Synthetic events bubble through React ancestors. Fix with `stopPropagation` at the dialog root or by rendering the dialog outside the row in the React tree. A follow-up often asks whether `stopPropagation` stops a `document` listener; the answer is that it controls React's propagation, and native listeners follow the DOM.

**"How would you avoid portals?"** Mention `<dialog>`'s `showModal()` and the Popover API, which use the top layer.

## Practice

1. Build a dropdown menu inside a container with `overflow: hidden`. Show it clipped, then fix it with a portal and position it from the trigger's `getBoundingClientRect()`.
2. Render a modal through a portal from inside a component with an `onClick` counter. Click inside the modal and confirm the counter increases. Fix it two different ways.
3. Write a `useClickOutside(refs, onOutside)` hook that accepts several refs so it works with a popover whose submenu is portalled.
4. Rewrite the modal from this lesson with a `<dialog>` element and `showModal()`, and list what you no longer had to implement.

```quiz
Q: A component renders `<div onClick={log}>{createPortal(<button />, document.body)}</div>`. What happens when the button is clicked?
- [ ] Nothing, because the button is not inside the div in the DOM
- [x] `log` runs, because React events bubble through the React tree
- [ ] `log` runs only if the div is also an ancestor in the DOM
- [ ] React throws because portals cannot have event handlers above them
> Synthetic events propagate along React ancestors, and the div is the button's React parent. DOM
> position is irrelevant for React handlers; it matters only for native listeners.
```

```quiz
Q: A modal rendered with `createPortal` into `document.body` calls `useContext(ThemeContext)`. The provider wraps the component that renders the modal. What value does it get?
- [x] The provider's value, because context follows the React tree
- [ ] The default value, because the modal is outside the provider's DOM node
- [ ] It throws, because context cannot cross a portal
- [ ] Whatever value the nearest provider in the DOM tree has
> Context lookup walks fibers. The portal fiber sits under the provider in the React tree, so its
> children read the provider's value. DOM position never affects context.
```

```quiz
Q: Which CSS situation does NOT require a portal to fix?
- [ ] An ancestor with `overflow: hidden` clips the dropdown
- [ ] A transformed ancestor makes a `position: fixed` modal scroll with it
- [ ] A parent's stacking context keeps the modal below a sibling's header
- [x] The modal's own `z-index` is lower than the header's and both share the root stacking context
> If both elements are in the same stacking context, raising the modal's `z-index` is enough.
> Portals are for cases where an ancestor limits the element, which a property on the element
> itself cannot escape.
```

## Quick revision {#quick-revision}

- `createPortal(children, domNode, key?)` from `react-dom` renders children into another existing DOM node.
- Use it when ancestors clip (`overflow`), isolate (stacking context) or re-anchor fixed positioning (`transform`, `filter`).
- Only DOM placement changes. Context, state, lifecycle, error and Suspense boundaries follow the React tree.
- React events bubble through React ancestors; native listeners follow DOM ancestors.
- `e.stopPropagation()` at the portal root stops React parents from seeing portal events; it does not hide events from native `document` listeners.
- `contains()`-based click-outside logic treats portal content as outside; pass extra refs.
- Portals are not supported in server rendering; render them after mount.
- Portals do not provide focus trapping, Escape handling or inertness; `<dialog>` with `showModal()` and the Popover API use the browser's top layer instead.

## Key takeaways {#key-takeaways}

- A portal separates where a component's DOM lives from where it lives in the React tree.
- Everything React tracks (context, state, events, boundaries) follows the React tree, which is why portalled modals keep working with app-wide providers.
- Event bubbling through the React tree is the main source of portal bugs: parent handlers fire for clicks inside modals, and DOM containment checks disagree with React ownership.
- Use a portal for overlays that must escape their container, and add focus management yourself; consider the native top layer when you can use it.
