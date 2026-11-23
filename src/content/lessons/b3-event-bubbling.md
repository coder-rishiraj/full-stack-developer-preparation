---
summary: An event on a nested element is not delivered to that element alone — it travels down the DOM tree to its target and then back up. You will learn the capture, target and bubble phases, the exact order in which listeners run, which events skip bubbling, and how to use each phase on purpose.
difficulty: intermediate
minutes: 40
objectives:
  - Trace the full propagation path of an event through the capture, target and bubble phases
  - Predict the order of capture and bubble listeners on the target and its ancestors
  - Identify events that do not bubble and choose a working alternative such as focusin or capture
  - Choose between capture-phase and bubble-phase listeners for interception, logging and outside-click handling
  - Explain how shadow DOM retargeting and composed events change what ancestors see
---

## Introduction

Click a "Save" button that sits inside a form, inside a card, inside the page body. Which element was clicked? The honest answer is "all of them": the button is inside the form, the form is inside the card, and the pointer was over every one of those boxes at once. The DOM reflects that by delivering the click not only to the button but to each of its ancestors, in a fixed order. That journey is called **event propagation**.

Propagation has two directions. On the way down, from `window` to the target, the event is **capturing**. On the way back up, from the target to `window`, it is **bubbling**. Listeners added with plain `addEventListener` run on the way up, which is why bubbling is the half most developers know; capturing is the half they discover when they need to intercept something.

This behaviour is not trivia. It is why one listener on a list can handle clicks on a thousand rows ([[b3-event-delegation]]), why a dropdown can close when you click anywhere else, why React can attach a single listener to its root, and why a careless `stopPropagation()` in one widget breaks another widget across the page.

## Before you start

- **Listeners and options** — `addEventListener`, the `capture` option and how removal matches. See [[b3-dom-events]].
- **The event object** — `target`, `currentTarget`, `eventPhase`, `stopPropagation()`. See [[b3-event-object]].
- **The DOM tree** — parent and ancestor relationships. See [[b3-dom-tree-model]].

## The intuition

Imagine a set of nested boxes, each with a guard: the house, the room, the cupboard, the drawer. A letter is addressed to the drawer. The postal rule is that it must be carried through every outer box to get in, and every guard it passes may read it on the way in. Once the drawer has read it, it is carried back out through the same guards, who may read it again on the way out.

Guards choose whether to read on the way in (capture) or on the way out (bubble). Most only care on the way out, after the addressee has had its say. A guard who wants to inspect or block letters *before* the addressee sees them reads on the way in.

Where the analogy stops: the letter is not physically moved, and nothing is copied. It is one object, and "being at a guard" just means that guard's listeners are being called with `currentTarget` set to it.

## The three phases

When an event is dispatched, the browser first computes the **propagation path**: the target, then its parent, grandparent and so on up to `<html>`, then the `document`, then `window`. That path is fixed before any listener runs. The event then visits it in three phases.

```mermaid title="Propagation path for a click on a button inside a form"
flowchart TB
  W["window"] -->|"1 capture"| D["document"]
  D -->|"1 capture"| B["body"]
  B -->|"1 capture"| F["form"]
  F -->|"1 capture"| T["button (target)"]
  T -.->|"3 bubble"| F
  F -.->|"3 bubble"| B
  B -.->|"3 bubble"| D
  D -.->|"3 bubble"| W
```

1. **Capture phase** (`eventPhase` 1): from `window` down to the target's parent, calling capture listeners.
2. **Target phase** (`eventPhase` 2): at the target, calling its capture listeners and then its non-capture listeners.
3. **Bubble phase** (`eventPhase` 3): from the target's parent back up to `window`, calling non-capture listeners — but only if the event's `bubbles` flag is `true`.

You can see the whole round trip by putting a listener in each phase on every node:

```js title="round-trip.js"
document.body.innerHTML = `
  <form id="form">
    <div id="row">
      <button id="btn" type="button">OK</button>
    </div>
  </form>`;
const nodes = [window, document, document.body,
  document.querySelector('#form'), document.querySelector('#row'),
  document.querySelector('#btn')];
const name = (n) => n === window ? 'window' : n === document ? 'document'
  : n.id || n.tagName.toLowerCase();

for (const node of nodes) {
  node.addEventListener('click', () => console.log('capture', name(node)), true);
  node.addEventListener('click', () => console.log('bubble ', name(node)));
}
document.querySelector('#btn').click();
```

```output
capture window
capture document
capture body
capture form
capture row
capture btn
bubble  btn
bubble  row
bubble  form
bubble  body
bubble  document
bubble  window
```

The output is symmetric: down through the capture listeners, then up through the bubble listeners. (The `<html>` element is on the path too; it is left out only to keep the output short.) Notice the target line: `capture btn` runs before `bubble  btn` even though, at the target, both are technically in the target phase. Since 2021 (Chrome 89, Firefox and Safari around the same time) browsers follow the updated DOM specification and run the target's capture listeners first. Older browsers ran target listeners purely in registration order, so old articles may say otherwise.

## Event bubbling in detail

**Bubbling** is the phase in which an event travels from the target up through its ancestors to `window`. It is the default phase for listeners, so `parent.addEventListener('click', fn)` means "call `fn` when a click reaches me on its way up from any descendant".

Bubbling exists so that ancestors can respond to what happens inside them without knowing about every child. A form can listen for `input` once and see edits from every field. A toolbar can listen for `click` once and handle every button. A table can handle clicks on rows that will only be added later. Without bubbling, every leaf element would need its own listener, and every dynamically added element would need wiring.

The ordering rule that matters most: **the target's own listeners run before any ancestor's bubble listeners, and nearer ancestors run before farther ones.** A specific handler on a button therefore always gets its chance before a general handler on the page. That is what makes the general handler safe to write: it can check `event.defaultPrevented` to see whether a more specific handler already dealt with the event.

### Events that do not bubble

Every event has a `bubbles` flag. Most user-input events bubble: `click`, `dblclick`, `mousedown`, `pointerdown`, `keydown`, `input`, `change`, `submit`. Several important ones do not:

| Does not bubble | Bubbling alternative or workaround |
|---|---|
| `focus`, `blur` | `focusin`, `focusout` (they bubble), or capture listeners |
| `mouseenter`, `mouseleave` | `mouseover`, `mouseout` (they bubble but also fire when moving between children) |
| `load`, `error` on `<img>`, `<script>` | Capture listener on `document` or `window` |
| `scroll` on an element | Capture listener on an ancestor (scroll on the document *does* reach `window`) |
| `pointerenter`, `pointerleave` | `pointerover`, `pointerout` |

Non-bubbling events still go through the **capture** phase. That is the trick behind the right-hand column: an ancestor's capture listener sees the event on the way down, even though no bubble phase follows.

```js title="focus-does-not-bubble.js"
document.body.innerHTML = '<form id="f"><input id="name"></form>';
const form = document.querySelector('#f');
form.addEventListener('focus', () => console.log('focus (bubble listener)'));
form.addEventListener('focus', () => console.log('focus (capture listener)'), true);
form.addEventListener('focusin', () => console.log('focusin (bubble listener)'));
document.querySelector('#name').focus();
```

```output
focus (capture listener)
focusin (bubble listener)
```

The ordinary `focus` listener on the form never runs, the capture listener does, and `focusin` reaches the form by bubbling. [[b3-focus-events]] explains the full focus sequence.

### Stopping bubbling

`event.stopPropagation()` in any listener stops the event from reaching further nodes; `stopImmediatePropagation()` also stops the remaining listeners on the current node. Both are covered in [[b3-event-stoppropagation]]. The practical advice is to avoid them in general-purpose code, because they hide events from ancestors you do not control — including [[b3-event-delegation|delegated handlers]] and framework roots.

Stopping propagation also does not cancel the browser's default action. Default actions happen *after* the whole dispatch, which is why a `document`-level bubble listener can still call `preventDefault()` on a link click.

## Event Capturing {#b3-event-capturing}

**Event capturing** is the first phase of propagation, in which an event travels from `window` down through each ancestor towards the target, before the target or any bubble listener sees it. You opt into it per listener with `addEventListener(type, fn, { capture: true })`, or with the older boolean form `addEventListener(type, fn, true)`. The phase is sometimes called *trickling*.

The reason capture exists is **priority**. A bubble listener on an ancestor always runs after the target has handled the event, so it can only react. A capture listener on an ancestor runs *before* the target, so it can observe, prepare for, or block the event before any nested component sees it.

```js title="capture-blocks.js"
document.body.innerHTML = '<div id="menu"><button id="item">Item</button></div>';
const menu = document.querySelector('#menu');
const item = document.querySelector('#item');

item.addEventListener('click', () => console.log('item'));
menu.addEventListener('click', (e) => {
  console.log('menu capture: blocking');
  e.stopPropagation();
}, { capture: true });
menu.addEventListener('click', () => console.log('menu bubble'));
item.click();
```

```output
menu capture: blocking
```

Stopping propagation during capture means the event never reaches the target or any bubble listener — not even the menu's own bubble listener. That is how a "disabled while saving" overlay can swallow every click in a region without touching the code of the buttons inside it.

### Ordering rules

1. All capture listeners on ancestors run before anything at the target, from the outermost (`window`) inwards.
2. At the target, capture listeners run first, then non-capture listeners, each group in registration order.
3. Bubble listeners on ancestors run after the target, from the innermost outwards.
4. On the same element, a listener registered for capture and one for bubble are separate entries. The same function can be registered in both phases, and must be removed from each with the matching `capture` flag.

### When to use capture

- **Outside-click detection.** A popup closes when the user clicks anywhere outside it. A `document` capture listener sees every click first, even if some widget inside the page calls `stopPropagation()` in the bubble phase.
- **Global logging and analytics.** A capture listener on `document` records all interactions before any component can stop them.
- **Non-bubbling events.** Listening for `focus`, `blur`, `load`/`error` on images, or element `scroll` at an ancestor needs capture.
- **Interception.** Blocking input during a modal transition, or implementing a "click shield" for a disabled region.

For ordinary handling, prefer bubble listeners. They let the most specific code run first, which matches how people reason about UI.

> [!NOTE] Frameworks
> React exposes capture with `onClickCapture` and similar props. Since React 17, React attaches both a capture and a bubble listener for each event type to the root container, so React capture handlers run during the native capture phase at the root — after any native capture listeners on `window` and `document`.

## How it works internally

The DOM dispatch algorithm is short enough to state in full for the common case:

1. Build the path: target, ancestors, `document`, `window`. (With shadow DOM, the path also includes shadow roots and their hosts, and is trimmed for non-composed events.)
2. Walk the path in reverse — `window` first — calling capture listeners. At the target, also call its capture listeners.
3. Walk the path forward — target first — calling non-capture listeners at the target, then, if `bubbles`, non-capture listeners on each ancestor.
4. Before moving to the next node, stop if `stopPropagation()` was called. Before each listener, stop if `stopImmediatePropagation()` was called.
5. Reset `currentTarget`, then perform the default action unless cancelled.

Because the path is computed first, changing the DOM during dispatch does not change who receives the current event:

```js title="path-is-fixed.js"
document.body.innerHTML = '<div id="a"><div id="b"></div></div>';
const a = document.querySelector('#a');
const b = document.querySelector('#b');
b.addEventListener('click', () => { console.log('b'); document.body.append(b); });
a.addEventListener('click', () => console.log('a still runs'));
b.click();
console.log(b.parentNode === document.body);
b.click();
```

```output
b
a still runs
true
b
```

During the first click, `b` is moved out of `a`, but `a` still receives the event because it was on the path when dispatch began. The second click has a new path without `a`.

### Shadow DOM and retargeting

Inside a web component, the DOM has a hidden **shadow tree** attached to a host element ([[b3-dom-shadow-dom-intro]]). When an event from inside crosses the shadow boundary, the browser **retargets** it: listeners outside see `event.target` as the host element, not the internal node, so the component's internals stay private. Events cross the boundary only if they are **composed**; built-in user-input events such as `click`, `keydown` and `input` are composed, while most other events and all custom events (unless you pass `composed: true`) stay inside the shadow root. `event.composedPath()` returns the real path, including nodes in open shadow roots.

## In real systems

**Dropdowns and modals** close on outside clicks with a `document` listener that checks `!popup.contains(event.target)`. Using capture makes them robust against other widgets that stop propagation; using `pointerdown` instead of `click` makes them close before focus moves.

**Framework roots.** React 17+ attaches listeners at the root container, Vue and Svelte attach per element, and many design systems add `document`-level listeners for shortcuts and focus management. All of them rely on events bubbling to them unhindered.

**Debugging.** In Chrome DevTools, the Elements panel's *Event Listeners* tab can show "Ancestors" listeners for a selected node, so you can see every listener that a click on it will trigger, in both phases ([[b3-devtools-event-listeners]]).

## Trade-offs and alternatives

| Choice | Use it when | Watch out for |
|---|---|---|
| Bubble listener on the element | The element alone cares about the event | Many elements means many listeners |
| Bubble listener on an ancestor | Handling many children, including future ones | Must identify the child via `target.closest` |
| Capture listener on an ancestor | Must see the event first, or the event does not bubble | Runs before specific handlers; easy to block too much |
| `stopPropagation()` | A self-contained widget must hide an event | Breaks delegation, outside-click logic and analytics |

## Common mistakes

**Assuming every event bubbles.** `focus`, `blur`, `mouseenter`, `mouseleave` and image `load` do not. Use the bubbling alternative or capture.

**A parent handler firing for a child's action.** A card with a click handler also receives clicks on its buttons. Filter with `event.target.closest('button, a')` instead of stopping propagation in every child.

**Expecting `stopPropagation()` to stop navigation or submission.** Default actions are separate; use `preventDefault()`.

**Removing a capture listener without the flag.** `removeEventListener('click', fn)` does not remove `addEventListener('click', fn, true)`.

**Relying on old target-phase ordering.** Code that registered a bubble listener before a capture listener on the same target and expected it to run first behaves differently in post-2021 browsers.

## Interview perspective

**"Explain event bubbling and capturing."** Describe the three phases with directions, the default phase, and the `capture` option. Then give one use for each: delegation for bubbling, outside-click or interception for capture.

**"Given listeners on these elements, what is printed?"** Write the path, list capture listeners top-down, target listeners (capture first), then bubble listeners bottom-up. Note where `stopPropagation()` cuts it off.

**"Which events do not bubble, and how do you handle them on a parent?"** `focus`/`blur` → `focusin`/`focusout`; others via capture.

**Follow-up: "How does shadow DOM affect `event.target`?"** Retargeting to the host; `composed` decides whether the event leaves the shadow root.

## Practice

1. Add capture and bubble listeners to `window`, `body`, a `<section>` and a `<button>` inside it. Before clicking, write down the order. Then make the section's capture listener call `stopPropagation()` and predict again.
2. Implement a dropdown that closes on outside clicks. Then add a sibling widget whose click handler calls `stopPropagation()`. Show that a bubble-phase `document` listener misses those clicks and a capture-phase one does not.
3. Build a form that highlights whichever field contains focus, using one listener on the form. Write it once with `focusin`/`focusout` and once with capture `focus`/`blur`.

```quiz
Q: A `<button>` sits inside a `<div>`. The div has a capture listener and a bubble listener; the button has one ordinary listener. In what order do they run on click?
- [ ] Button, div capture, div bubble
- [x] Div capture, button, div bubble
- [ ] Div bubble, button, div capture
- [ ] Div capture, div bubble, button
> Capture runs from the outside in before the target, the target's own listeners run next, and bubble listeners run from the inside out after the target.
```

```quiz
Q: Why does `form.addEventListener('blur', validate)` never run when a field inside the form loses focus?
- [ ] Forms cannot listen to focus-related events
- [ ] `blur` is only dispatched on `window`
- [x] `blur` does not bubble, so it never reaches the form in the bubble phase
- [ ] The listener must be passive
> `blur` has `bubbles: false`. Use `focusout`, which bubbles, or pass `{ capture: true }`, because the capture phase still visits ancestors.
```

```quiz
Q: A listener on element B moves B to a different parent during a click. Does B's old parent still receive this click in the bubble phase?
- [x] Yes, because the propagation path was computed before any listener ran
- [ ] No, the browser recalculates the path after each listener
- [ ] Only if it has a capture listener
- [ ] The browser throws an error
> The dispatch algorithm builds the path once at the start. DOM changes affect the next event, not the current one.
```

## Quick revision {#quick-revision}

- Propagation path: target → ancestors → `<html>` → `document` → `window`, computed before listeners run.
- Phases: capture (`window` → parent, phase 1), target (phase 2), bubble (parent → `window`, phase 3).
- Default listeners are bubble; `{ capture: true }` or `true` for capture.
- At the target: capture listeners first, then non-capture (browsers since 2021).
- Nearer ancestors bubble before farther ones; target always before ancestors' bubble listeners.
- Non-bubbling: `focus`, `blur`, `mouseenter`, `mouseleave`, image/script `load`/`error`, element `scroll`. They still capture.
- Workarounds: `focusin`/`focusout`, `mouseover`/`mouseout`, or capture listeners.
- `stopPropagation()` in capture blocks the target and all bubble listeners.
- Shadow DOM: events retargeted to the host; only `composed` events leave the shadow root.

## Key takeaways {#key-takeaways}

- An event is delivered to every node on its path, first downwards (capture), then upwards (bubble).
- Bubbling lets ancestors handle events from any descendant, which is what delegation and framework roots build on.
- Capturing gives ancestors first look, for interception, robust outside-click logic and non-bubbling events.
- Not every event bubbles; know the common exceptions and their alternatives.
- Stopping propagation affects every ancestor, so use it rarely and deliberately.
