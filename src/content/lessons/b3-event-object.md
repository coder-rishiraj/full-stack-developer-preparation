---
summary: Every listener receives an Event object that says what happened, where, and at which stage of its journey. You will learn the properties and methods that matter — target and currentTarget, preventDefault, stopPropagation, eventPhase, bubbles and cancelable — and when to use each without breaking other code.
difficulty: beginner
minutes: 45
objectives:
  - Explain the difference between event.target and event.currentTarget and choose the right one in a handler
  - Use preventDefault to cancel a browser default action, and explain when it has no effect
  - Compare stopPropagation and stopImmediatePropagation and explain the risks of stopping propagation
  - Read type, eventPhase, bubbles, cancelable, defaultPrevented and isTrusted to debug event behaviour
  - Trace which listeners run, in which phase, for a click on a nested element
---

## Introduction

When the browser calls one of your listeners, it passes one argument: an **event object**. That object is the listener's only source of facts about what happened. Which element was clicked? Which key was pressed? Can the browser's normal response still be cancelled? Has another listener already handled it? All the answers are properties on the event object.

Every event object is an instance of the **`Event`** interface, or of a more specific subclass that adds fields for its family: `MouseEvent` adds coordinates and buttons, `KeyboardEvent` adds `key` and `code`, `InputEvent` adds `inputType`, and so on (see [[b3-event-categories]]). This lesson covers the part every event shares, because it is what you use in almost every handler and what interviews probe most: the two "target" properties, the methods that cancel default actions and stop propagation, and the flags that describe the event's type and current phase.

Understanding the event object also explains a lot of framework behaviour. React passes you a wrapper around the native event, but `e.target`, `e.currentTarget`, `e.preventDefault()` and `e.stopPropagation()` mean the same things there — see [[b4-synthetic-events]].

## Before you start

- **Registering listeners** — `addEventListener` and its options. See [[b3-dom-events]].
- **The DOM tree** — parents, children and ancestors. See [[b3-dom-tree-model]].
- **Propagation in one sentence** — an event on a nested element is delivered to the element *and* its ancestors. This lesson introduces the phases briefly; [[b3-event-bubbling]] teaches them in full.

## The intuition

Think of an event object as a delivery slip that travels with a parcel. It records the original addressee (the **target**), the desk currently holding the parcel (the **current target**), which leg of the trip it is on (the **phase**), and two checkboxes anyone handling it may tick: "do not perform the usual action on arrival" (**preventDefault**) and "do not pass this further along" (**stopPropagation**).

The same slip travels the whole route. Every listener that receives the event — on the button, then on the form, then on the body — gets the *same* object. That is why one listener can tick a box that a later listener, or the browser itself, will notice.

## A quick look at the journey

An event that happens on a nested element travels in three phases. During the **capture phase** it goes down from `window` through each ancestor to the target. During the **target phase** it is at the element where it happened. During the **bubble phase** it goes back up from the target's parent to `window`. Listeners are added to the bubble phase by default, and to the capture phase with `{ capture: true }`. Some events, such as `focus`, skip the bubble phase.

That one paragraph is enough for this lesson. The diagrams and the rules for ordering are in [[b3-event-bubbling]] and [[b3-event-capturing]].

## target vs currentTarget {#b3-event-target-currenttarget}

`event.target` and `event.currentTarget` are two properties that both hold an element, and confusing them is the most common event-handling bug. **`event.target`** is the node where the event originated — the deepest element that was actually clicked, typed into or focused. It never changes during dispatch. **`event.currentTarget`** is the node whose listener is running *right now*. It changes as the event moves from node to node.

They are equal only when the listener is attached to the element where the event happened. In every other case — and that is the usual case for clicks — they differ.

```js title="target-vs-current.js"
document.body.innerHTML = `
  <ul id="list">
    <li><button><span>Delete</span></button></li>
  </ul>`;
const list = document.querySelector('#list');
const span = document.querySelector('span');

list.addEventListener('click', function (event) {
  console.log('target:', event.target.tagName);
  console.log('currentTarget:', event.currentTarget.id);
  console.log('this === currentTarget:', this === event.currentTarget);
  setTimeout(() => console.log('later currentTarget:', event.currentTarget));
});
span.click();
```

```output
target: SPAN
currentTarget: list
this === currentTarget: true
later currentTarget: null
```

The click starts on the `<span>` inside the button, so `target` is the span — not the button, even though the user would say they "clicked the button". The listener lives on the `<ul>`, so `currentTarget` is the list. Inside a regular `function` listener, `this` is the same as `currentTarget`; inside an arrow function it is not, so prefer `event.currentTarget` and the code works either way.

The last line shows a trap. `currentTarget` is only meaningful *during* dispatch; once all listeners have run, the browser resets it to `null`. If you need the element in a `setTimeout`, an `await`, or a React state update, copy it to a variable first: `const el = event.currentTarget;`. `target` keeps its value after dispatch.

### Which one should you use?

Use **`currentTarget`** when you mean "the element I attached this listener to" — for example, toggling a class on the card whose listener fired. It is stable no matter which child was clicked.

Use **`target`** when you need to know *what inside* the element was hit, which is the basis of [[b3-event-delegation]]. Because `target` may be a nested icon, `<span>` or SVG `<path>`, you almost never use it raw. Instead, walk up to the element you care about:

```js title="closest.js"
document.body.innerHTML = `
  <ul id="list"><li data-id="7"><button class="delete"><span>x</span></button></li></ul>`;
const list = document.querySelector('#list');

list.addEventListener('click', (event) => {
  const button = event.target.closest('button.delete');
  if (!button || !list.contains(button)) return; // click was not on a delete button
  console.log('delete item', button.closest('li').dataset.id);
});
document.querySelector('span').click();
```

```output
delete item 7
```

`closest(selector)` starts at the element itself and walks up through ancestors until one matches. The `list.contains` check guards against matching an element *outside* the list when lists are nested inside other matching elements.

> [!NOTE] Text nodes and shadow DOM
> For mouse events the target is always an element; if you click text, the target is the element containing that text. Inside a shadow root, events that escape the shadow boundary are **retargeted**: listeners outside see the shadow host as `target`, not the internal node. `event.composedPath()` returns the full list of nodes, including the hidden ones in open shadow roots — see [[b3-dom-shadow-dom-intro]].

## preventDefault() {#b3-event-preventdefault}

`preventDefault()` is the method that cancels the browser's **default action** for an event — the thing the browser would otherwise do by itself once dispatch finishes. Clicking a link navigates; submitting a form sends a request and loads a new page; pressing Space on a page scrolls it; pressing a key in a text field inserts a character; right-clicking opens a context menu. Each of these is a default action, and `preventDefault()` tells the browser "do not do it; my code is handling this".

The classic example is a form handled by JavaScript:

```js title="prevent-submit.js"
document.body.innerHTML = `
  <form id="signup">
    <input name="email" value="not-an-email">
    <button>Sign up</button>
  </form>`;
const form = document.querySelector('#signup');

form.addEventListener('submit', (event) => {
  event.preventDefault();
  const email = new FormData(form).get('email');
  console.log('cancelable:', event.cancelable);
  console.log('defaultPrevented:', event.defaultPrevented);
  console.log(email.includes('@') ? 'send' : 'show error');
});
form.querySelector('button').click();
```

```output
cancelable: true
defaultPrevented: true
show error
```

Clicking the button fires `submit` on the form. Without `preventDefault()` the browser would navigate away and the page — including any error message you show — would be replaced. With it, the page stays, and you can validate and send the data with `fetch` ([[b3-formdata-fetch]]).

### How it works

Dispatch always completes first. While listeners run, `preventDefault()` only sets an internal **canceled flag** on the event. After the last listener returns, the browser checks the flag; if it is set, it skips the default action. This means:

- Any listener on the path can cancel the action, including one on an ancestor during the bubble phase. A click listener on `document` can stop a link from navigating.
- Calling it late in dispatch is fine, but calling it *after* dispatch — in a `setTimeout` or after an `await` — is too late; the browser has already acted.
- `event.defaultPrevented` reads the flag, so later listeners can see that someone else handled the event.

### When it has no effect

`preventDefault()` only works when **`event.cancelable`** is `true`. Many events have no default action to cancel (`input`, `focus`, `load`), and some notify you *after* the fact: `scroll` fires when the page has already scrolled, so it cannot be cancelled. Calling `preventDefault()` on a non-cancelable event silently does nothing.

It is also ignored inside a listener registered with `passive: true` (see [[b3-event-listener-options]]).

For events you dispatch yourself, `dispatchEvent` returns `false` if a listener cancelled the event, which lets the code that fired the event honour the cancellation:

```js title="cancel-result.js"
const ev = new Event('ping'); // not cancelable by default
ev.preventDefault();
console.log(ev.cancelable, ev.defaultPrevented);
const ev2 = new Event('ping', { cancelable: true });
console.log(document.dispatchEvent(ev2));
document.addEventListener('ping', (e) => e.preventDefault());
console.log(document.dispatchEvent(new Event('ping', { cancelable: true })));
```

```output
false false
true
false
```

[[b3-custom-events]] uses that return value to build "before" events that listeners can veto.

> [!MISTAKE] `return false`
> In jQuery, returning `false` from a handler both prevents the default and stops propagation. With `addEventListener`, the return value is ignored. In an `onclick` *property* handler, `return false` does cancel the default, which is where the confusion comes from. Call `event.preventDefault()` explicitly.

`preventDefault()` is not the same as stopping propagation. A cancelled click still bubbles to every ancestor; a click whose propagation is stopped still follows the link. They solve different problems.

## stopPropagation / stopImmediatePropagation {#b3-event-stoppropagation}

**`stopPropagation()`** is the method that stops an event from travelling to any further *nodes* on its path. Listeners on the current node still run; listeners on ancestors (in the bubble phase) or descendants (in the capture phase) do not. **`stopImmediatePropagation()`** goes further: it also prevents the remaining listeners *on the current node* from running.

```js title="stop.js"
document.body.innerHTML = '<div id="outer"><button id="inner">Hi</button></div>';
const outer = document.querySelector('#outer');
const inner = document.querySelector('#inner');

inner.addEventListener('click', (e) => {
  console.log('inner 1');
  e.stopPropagation();
});
inner.addEventListener('click', () => console.log('inner 2'));
outer.addEventListener('click', () => console.log('outer'));
inner.click();

console.log('---');
const inner2 = inner.cloneNode(true); // clones do not copy listeners
outer.replaceChildren(inner2);
inner2.addEventListener('click', (e) => {
  console.log('inner 1');
  e.stopImmediatePropagation();
});
inner2.addEventListener('click', () => console.log('inner 2'));
inner2.click();
```

```output
inner 1
inner 2
---
inner 1
```

In the first run, `stopPropagation()` keeps the click from reaching `outer`, but the second listener on the same button still runs. In the second run, `stopImmediatePropagation()` stops even that. Neither method affects the default action: a link would still navigate.

### Why stopping propagation is usually the wrong fix

A typical reason to reach for `stopPropagation()` is "clicking the button inside the card also triggers the card's click handler". Stopping propagation fixes that one case, but it also hides the click from *every* ancestor, including ones you did not write: a dropdown that closes on outside clicks, an analytics script listening on `document`, or React's root listener. Those parts break silently and far from the cause.

Better options usually exist. The card handler can ignore clicks that came from an interactive child (`if (event.target.closest('button')) return;`). Or a listener can check `event.defaultPrevented` to see that someone already handled the event. Reserve `stopPropagation()` for genuinely self-contained widgets, and `stopImmediatePropagation()` for the rare case where you must stop other listeners on the same element — for example, a capture-phase guard that blocks clicks while a form is submitting.

> [!WARNING] Propagation and React
> React 17+ listens at the root container. A native listener that calls `stopPropagation()` on an element inside the React tree prevents the event from reaching the root, so React's `onClick` handlers above it never run. See [[b4-native-vs-synthetic-events]].

There is also a legacy property, `event.cancelBubble = true`, equivalent to `stopPropagation()`. You will see it in old code; do not use it in new code.

## type / eventPhase / bubbles / cancelable {#b3-event-type-phase}

These four read-only properties describe *what kind* of event this is and *where* it is in its journey. They are mostly used for debugging, for generic handlers that deal with several event types, and in interviews.

| Property | Meaning | Example values |
|---|---|---|
| `type` | The event name, as passed to `addEventListener` | `'click'`, `'keydown'`, `'submit'` |
| `eventPhase` | Which phase dispatch is in for the current listener | `0` NONE, `1` CAPTURING_PHASE, `2` AT_TARGET, `3` BUBBLING_PHASE |
| `bubbles` | Whether the event has a bubble phase at all | `true` for `click`, `false` for `focus` |
| `cancelable` | Whether `preventDefault()` can cancel it | `true` for `click` and `submit`, `false` for `focus` and `load` |

Here is one click and one focus, logged at every listener:

```js title="phases.js"
document.body.innerHTML = '<div id="parent"><button id="child">Go</button></div>';
const parent = document.querySelector('#parent');
const child = document.querySelector('#child');
const names = ['NONE', 'CAPTURING', 'AT_TARGET', 'BUBBLING'];
const log = (label) => (e) =>
  console.log(label, names[e.eventPhase], 'bubbles=' + e.bubbles,
    'cancelable=' + e.cancelable);

parent.addEventListener('click', log('parent capture'), true);
child.addEventListener('click', log('child'));
parent.addEventListener('click', log('parent bubble'));
child.click();

parent.addEventListener('focus', log('parent focus'));
child.addEventListener('focus', log('child focus'));
child.focus();
```

```output
parent capture CAPTURING bubbles=true cancelable=true
child AT_TARGET bubbles=true cancelable=true
parent bubble BUBBLING bubbles=true cancelable=true
child focus AT_TARGET bubbles=false cancelable=false
```

The click visits the parent on the way down (phase 1), reaches the button (phase 2), then the parent again on the way up (phase 3). The focus event never reaches `parent focus`, because `bubbles` is `false` for `focus`. To hear focus changes from an ancestor, listen for `focusin`, which does bubble, or use a capture listener — see [[b3-focus-events]].

The constants are also available as `Event.CAPTURING_PHASE` (1), `Event.AT_TARGET` (2) and `Event.BUBBLING_PHASE` (3). At the target, `eventPhase` is `AT_TARGET` for both capture and non-capture listeners. After dispatch has finished, `eventPhase` is `0` (`NONE`).

### Other properties worth knowing

- **`defaultPrevented`** — `true` once a listener has called `preventDefault()` on a cancelable event.
- **`isTrusted`** — `true` if the browser created the event from a real user action or browser activity, `false` if script created it with `new Event()` or `dispatchEvent`. `element.click()` is the exception that produces `isTrusted: false` but still runs default actions for clicks. Browsers allow some sensitive actions, such as opening a popup or entering fullscreen, only in response to trusted user activation.
- **`timeStamp`** — milliseconds since the page's time origin, in the same clock as `performance.now()`. Useful for measuring input delay.
- **`composed`** — whether the event can cross a shadow DOM boundary; see [[b3-customevent-constructor]].
- **`composedPath()`** — the array of nodes the event visits, from target to `window`.

For events you create yourself, `bubbles`, `cancelable` and `composed` all default to `false`. That default trips up almost everyone who writes their first custom event: a listener on a parent never fires because the event never bubbles. [[b3-custom-events]] covers this.

## How it works internally

When a user clicks, the browser's input handling finds the element under the pointer (hit testing), creates a `PointerEvent` for `pointerdown`/`pointerup` and then a `MouseEvent` for `click`, sets `isTrusted`, and queues a task. When the task runs, the DOM **dispatch algorithm** does this:

1. Set `target` and compute the **event path**: the target, each ancestor, the `Document`, and the `Window`.
2. For each node from `window` down to the target's parent, set `currentTarget` and `eventPhase = CAPTURING_PHASE` and call that node's capture listeners.
3. At the target, set `eventPhase = AT_TARGET` and call its capture listeners, then its non-capture listeners.
4. If `bubbles` is true, walk back up from the parent to `window` with `eventPhase = BUBBLING_PHASE`, calling non-capture listeners.
5. After each node, check the *stop propagation* flag; after each listener, check the *stop immediate propagation* flag.
6. Reset `currentTarget` to `null` and `eventPhase` to `NONE`, then run the default action unless the canceled flag is set.

The path is computed **once, before any listener runs**. If a listener moves or removes an element during dispatch, the event still visits the nodes on the original path.

## Common mistakes

**Using `target` when you meant `currentTarget`.** `event.target.classList.add('active')` on a card works until the user clicks the card's title text, and then the title gets the class. Use `currentTarget` for "the element with the listener".

**Using raw `target` for delegation.** The target may be an icon inside the button. Use `event.target.closest(selector)`.

**Reading `currentTarget` after an `await`.** It is `null` by then. Copy it first.

**Calling `preventDefault()` too late.** After an `await`, a `fetch`, or in a timer, the default action has already happened. Decide synchronously, or always prevent and then act.

**Expecting `preventDefault()` to stop propagation, or the reverse.** They are independent. Use each for its own purpose.

**Stopping propagation to fix a local problem.** It breaks unrelated ancestors and libraries. Prefer checking `target` or `defaultPrevented`.

## Interview perspective

**"What is the difference between `target` and `currentTarget`?"** Origin versus the node whose listener is running. Give an example with a button containing an icon and a listener on a parent. A strong answer mentions `this` in non-arrow listeners and that `currentTarget` becomes `null` after dispatch.

**"`preventDefault` vs `stopPropagation`?"** One cancels the browser's own action, the other stops other nodes' listeners. They are orthogonal; show one case for each. Follow-up: why a passive listener cannot prevent default.

**"In what order do listeners run for a click on a nested button?"** Capture listeners from `window` down, target listeners (capture first, then non-capture, in registration order), then bubble listeners up to `window`.

**"Why might `preventDefault` do nothing?"** Event not cancelable, listener is passive, or called after dispatch.

## Practice

1. Build a card that navigates when clicked, containing a "favourite" button that must not navigate. Solve it once with `stopPropagation()` and once without; list what breaks in the first version if a dropdown on the page closes on `document` clicks.
2. Write a `document` click listener that logs `type`, `eventPhase`, `target.tagName`, `currentTarget` and `defaultPrevented` for every click, and use it to observe a link whose own handler calls `preventDefault()`.
3. Predict the output, then run it: three listeners on a button (capture on `body`, normal on the button that calls `stopImmediatePropagation()`, another normal on the button), plus a bubble listener on `body`.

```quiz
Q: A listener on a `<ul>` runs after a user clicks an `<svg>` icon inside a `<button>` inside an `<li>`. What is `event.currentTarget`?
- [ ] The `<svg>` icon
- [ ] The `<button>`
- [x] The `<ul>`
- [ ] The `<li>`
> `currentTarget` is the element whose listener is running, which is the `<ul>`. `target` is the deepest element clicked, here the `<svg>` (or a child of it). The button is neither; you would reach it with `event.target.closest('button')`.
```

```quiz
Q: A click handler on a link calls `event.stopPropagation()` but not `preventDefault()`. What happens?
- [ ] The link does not navigate and ancestors do not see the click
- [x] Ancestors do not see the click, but the link still navigates
- [ ] The link does not navigate, but ancestors still see the click
- [ ] Nothing changes, because stopPropagation only works in the capture phase
> Stopping propagation only stops other nodes' listeners. The default action (navigation) is controlled separately by `preventDefault()`.
```

```quiz
Q: Why does a `focus` listener on a form never fire when an input inside it is focused?
- [ ] Forms cannot receive events
- [x] `focus` has `bubbles: false`, so it is not delivered to ancestors in the bubble phase
- [ ] Focus events are passive
- [ ] The input must call `stopPropagation()` first
> `focus` does not bubble. Listen for `focusin` (which bubbles) or register the form's `focus` listener with `capture: true`, since capture still visits ancestors.
```

## Quick revision {#quick-revision}

- `target` = where the event started (deepest node); never changes during dispatch.
- `currentTarget` = node whose listener is running; equals `this` in non-arrow listeners; `null` after dispatch.
- Use `currentTarget` for "my element"; use `target.closest(selector)` for "what inside was hit".
- `preventDefault()` sets a flag; the browser skips its default action after dispatch. Needs `cancelable: true`, not passive, and must be called during dispatch.
- `defaultPrevented` reads that flag. `dispatchEvent` returns `false` if cancelled.
- `stopPropagation()` — no more nodes; same-node listeners still run. `stopImmediatePropagation()` — no more listeners at all.
- Neither stop method cancels the default action; `preventDefault()` does not stop propagation.
- `eventPhase`: 1 capture, 2 at target, 3 bubble, 0 none. `bubbles` and `cancelable` vary by event; `focus` does neither.
- `isTrusted` is `false` for script-created events.
- The event path is fixed before listeners run.

## Key takeaways {#key-takeaways}

- The same event object is passed to every listener on its path, so flags set by one listener are visible to the next and to the browser.
- `target` answers "where did it happen"; `currentTarget` answers "whose listener is this".
- Default actions and propagation are separate controls; mixing them up causes most event bugs.
- Stopping propagation affects code you do not own; reach for it last.
- Script-created events default to non-bubbling, non-cancelable and untrusted.
