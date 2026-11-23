---
summary: Event delegation handles events for many child elements with a single listener on a shared ancestor, using bubbling and event.target to work out which child was involved. You will learn how to write a correct delegated handler, why it suits dynamic lists, and where it breaks.
difficulty: intermediate
minutes: 35
objectives:
  - Explain how event delegation relies on bubbling and event.target
  - Implement a delegated handler with closest() and a containment check that works for nested markup
  - Handle elements added after the listener was registered without rebinding
  - Identify events and situations where delegation fails, and choose a workaround
  - Compare delegation with per-element listeners in terms of memory, setup cost and complexity
---

## Introduction

Picture a to-do list with a "remove" button on each row. The direct approach attaches a click listener to every button. That works for three rows. With five thousand rows, it means five thousand listener entries and five thousand closures created at startup. Worse, rows come and go: every new row needs a listener attached when it is created, and every removed row's listener must not leak. The bookkeeping is easy to get wrong.

**Event delegation** solves this by attaching **one** listener to an ancestor that contains all the rows — the `<ul>`, for example. Because clicks bubble ([[b3-event-bubbling]]), every click on any row eventually reaches the `<ul>`. Inside the handler, `event.target` says where the click started, so the handler can work out which row and which button were involved and act accordingly.

Delegation is one of the most widely used patterns in front-end code. jQuery's `$(list).on('click', '.remove', fn)` is delegation. React 17+ registers one listener per event type at the root of the app and delegates to components internally. Tables, menus, toolbars, tree views, chat logs and infinite feeds all use it, because it makes event handling independent of how many children there are and when they were created.

## Before you start

- **Bubbling** — events travel from the target up through ancestors. See [[b3-event-bubbling]].
- **`target` vs `currentTarget`** — the origin of the event versus the element with the listener. See [[b3-event-target-currenttarget]].
- **Selecting elements** — CSS selectors and `querySelector`. See [[b3-dom-selecting]].

## The intuition

Instead of hiring a receptionist for every office in a building, you hire one at the front desk. Every visitor passes the front desk anyway. The receptionist looks at whom each visitor is asking for and directs them. When a new office opens, nobody needs to be hired; the front desk already handles it.

The analogy has a limit worth noticing: the receptionist only sees visitors who come through the front door. An event that does not bubble, or one that some office stops before it reaches the desk, is invisible to the delegated handler. Most of the pitfalls in this lesson come from that.

## Writing a delegated handler

A correct delegated handler does three things: find the element you care about starting from `event.target`, check it really belongs to this container, and act on it.

```js title="todo-delegation.js"
document.body.innerHTML = `
  <ul id="todos">
    <li data-id="1">Buy milk <button class="remove" aria-label="Remove">
      <svg><path d="M0 0"></path></svg></button></li>
    <li data-id="2">Call Sam <button class="remove" aria-label="Remove">x</button></li>
  </ul>
  <button id="add">Add</button>`;
const todos = document.querySelector('#todos');
let nextId = 3;

todos.addEventListener('click', (event) => {
  const button = event.target.closest('button.remove');
  if (!button || !todos.contains(button)) return;
  const li = button.closest('li');
  console.log('removing', li.dataset.id);
  li.remove();
});

document.querySelector('#add').addEventListener('click', () => {
  todos.insertAdjacentHTML('beforeend',
    `<li data-id="${nextId++}">New task <button class="remove">x</button></li>`);
});

document.querySelector('path').dispatchEvent(new MouseEvent('click', { bubbles: true }));
document.querySelector('#add').click();
document.querySelector('[data-id="3"] .remove').click();
todos.firstElementChild.click(); // click on the li text, not a button
console.log('left:', [...todos.children].map((li) => li.dataset.id).join(','));
```

```output
removing 1
removing 3
left: 2
```

Walk through the three simulated interactions.

The first click starts on the SVG `<path>` inside the first button — exactly what happens when a user clicks an icon. `event.target` is the `<path>`, not the button. If the handler had checked `event.target.matches('button.remove')`, it would have failed. **`closest(selector)`** walks from the target upwards (including the target itself) and returns the first ancestor that matches, or `null`. It finds the button, and from there `closest('li')` finds the row.

The second interaction adds row 3 *after* the listener was registered, then clicks its button. The handler removes it without any extra wiring. This is the main practical benefit of delegation: **elements added later are handled automatically**, because the listener lives on the container, which never changes.

The third click lands on the `<li>` itself. `closest('button.remove')` returns `null`, and the handler returns early. Every delegated handler needs that guard; clicks on padding, text and gaps between children all reach the container too.

### Why the containment check?

`closest` keeps walking past the container if nothing inside matches. If the whole list were itself inside some outer `<button class="remove">` (unlikely here, but common with nested lists, tables inside tables, or generic selectors like `[data-action]`), `closest` would return that outer element. `todos.contains(button)` confirms the match is inside this container. With a specific selector and simple markup you can sometimes skip it, but it costs nothing and prevents an entire class of bugs in nested components.

### Routing by data attributes

A common pattern maps a `data-action` attribute to a function, so one listener drives a whole toolbar:

```js title="toolbar.js"
document.body.innerHTML = `
  <div id="toolbar">
    <button data-action="bold">B</button>
    <button data-action="italic">I</button>
    <button data-action="clear">Clear</button>
  </div>`;
const actions = {
  bold: () => console.log('make bold'),
  italic: () => console.log('make italic'),
  clear: () => console.log('clear formatting'),
};
document.querySelector('#toolbar').addEventListener('click', (event) => {
  const button = event.target.closest('[data-action]');
  if (!button) return;
  actions[button.dataset.action]?.();
});
for (const b of document.querySelectorAll('button')) b.click();
```

```output
make bold
make italic
clear formatting
```

Adding a feature means adding a button in HTML and an entry in `actions`. The optional call `?.()` ignores unknown actions instead of throwing.

## How it works internally

Delegation adds nothing new to the browser; it is a consequence of the dispatch algorithm. When a user clicks the icon, the browser builds the path `path → svg → button → li → ul → body → html → document → window` and walks it. There are no listeners on the first four nodes, so nothing happens there. At the `<ul>`, `currentTarget` is the list and `target` is still the `<path>`, and the delegated listener runs.

The cost model is straightforward. **Per-element listeners** cost memory and setup time proportional to the number of elements (one listener entry and usually one closure each), and nothing extra per event. **A delegated listener** costs one entry, but every event anywhere in the container runs the handler, which does a `closest` walk proportional to the depth of the target. For clicks, which happen a few times per second at most, that per-event cost is negligible. For high-frequency events like `pointermove` over a large area, it can matter: the handler runs for every movement, even over irrelevant children.

## In real systems

**Dynamic lists and tables.** Feeds, chat logs, data grids and search results render and remove rows constantly. A delegated listener on the stable container survives every re-render.

**Server-rendered HTML.** Pages that swap fragments of HTML from the server (as with htmx, Turbo or plain `innerHTML`) lose any listeners attached to the old fragment. Listeners on a stable container keep working.

**Frameworks.** React 17+ attaches one native listener per event type to the root container and dispatches to component handlers itself, which is why React's event system is described as delegated. Before React 17, it attached them to `document`, which caused conflicts when several React versions shared a page ([[b4-native-vs-synthetic-events]]).

**Keyboard support.** A custom widget, such as a listbox or menu, can delegate `keydown` on the container and move focus between items with arrow keys. Delegating clicks without also delegating keyboard events produces widgets that work only with a mouse ([[b3-keyboard-navigation]]).

## Trade-offs and alternatives

| | Per-element listeners | Delegated listener |
|---|---|---|
| Listener count | One per element | One per container |
| Elements added later | Must be wired up | Handled automatically |
| Cleanup | Each listener (or element removal) | One listener |
| Handler complexity | Simple: `currentTarget` is the element | Must find the element with `closest` and guard |
| Non-bubbling events | Work | Need capture or a bubbling alternative |
| Affected by `stopPropagation()` in children | No | Yes |

Use per-element listeners for a few static elements with distinct behaviour — a page header's menu button, a single form. Use delegation for collections, for anything rendered dynamically, and for widgets made of many similar parts.

## Common mistakes

**Matching `event.target` directly.** `if (event.target.matches('.remove'))` fails when the user clicks the icon or text inside the button. Use `closest`.

**Forgetting the early return.** Without `if (!button) return;`, clicks on gaps call `button.closest(...)` on `null` and throw.

**Delegating non-bubbling events.** `focus`, `blur`, `mouseenter` and `mouseleave` never reach the container in the bubble phase. Use `focusin`/`focusout`, `mouseover`/`mouseout` (checking `relatedTarget`), or register with `capture: true` ([[b3-event-capturing]]).

**A child that stops propagation.** If a widget inside the container calls `stopPropagation()`, the delegated handler never sees those events. Prefer not to stop propagation in children; if you must coexist with such code, a capture-phase delegated listener still receives the event.

**Choosing too broad a container.** Delegating everything to `document` works, but every click on the page runs every delegated handler, and debugging which handler owns which element becomes harder. Delegate to the nearest stable container that holds all the items.

**Disabled buttons.** A click on a `disabled` `<button>` does not dispatch a `click` event at all in current browsers, so a delegated handler is not called. That is usually what you want, but do not rely on checking `button.disabled` in the handler to block it — the event simply does not arrive.

## Interview perspective

**"What is event delegation and why use it?"** One listener on a common ancestor; relies on bubbling; inspect `event.target` with `closest`. Benefits: fewer listeners, automatic handling of future children, simple cleanup.

**"Implement delegation for a list of items with delete buttons."** Write the handler with `closest`, a null check and a `contains` check. Interviewers often follow up with "what if the button contains an icon?" — which `closest` already answers.

**"When does delegation not work?"** Non-bubbling events, children that stop propagation, and very high-frequency events over large containers.

**"How does React use delegation?"** Root-level listeners per event type since React 17; previously on `document`.

## Practice

1. Write a reusable helper `delegate(container, type, selector, handler)` that calls `handler(event, matchedElement)` only for matches inside `container`, and returns a function that removes the listener.
2. Build a table where clicking any cell selects its row, and pressing Delete removes the selected row. Use one `click` and one `keydown` listener.
3. Add a nested list inside one of the to-do items and show a case where omitting the `contains` check makes the outer handler act on the wrong element.

```quiz
Q: A delegated click listener on a `<ul>` uses `event.target.matches('button.remove')`. Clicking the trash icon inside a remove button does nothing. Why?
- [ ] Icons do not dispatch click events
- [x] `event.target` is the icon element, which does not match `button.remove`
- [ ] The listener should be on the button instead of the list
- [ ] SVG elements stop propagation by default
> The target is the deepest element under the pointer, here the icon. `event.target.closest('button.remove')` walks up from the icon and finds the button.
```

```quiz
Q: Which of these events can be delegated to a parent with an ordinary (bubble-phase) listener?
- [ ] `focus`
- [ ] `mouseenter`
- [x] `input`
- [ ] `blur`
> `input` bubbles, so a form can listen once for edits in all fields. `focus`, `blur` and `mouseenter` do not bubble; use `focusin`/`focusout`, `mouseover`, or a capture listener.
```

## Quick revision {#quick-revision}

- Delegation: one listener on a stable ancestor handles events from many (and future) children via bubbling.
- Find the element with `event.target.closest(selector)`; return early if `null`; check `container.contains(match)`.
- `currentTarget` is the container; `target` is the deepest node, often an icon or text wrapper.
- Benefits: fewer listeners, no rebinding for new elements, one place to clean up.
- Costs: handler runs for every event in the container; slightly more code per handler.
- Fails for non-bubbling events (use `focusin`/`focusout` or capture) and when children call `stopPropagation()`.
- Route actions with `data-action` attributes and a lookup table.
- Delegate keyboard events too, for accessible custom widgets.

## Key takeaways {#key-takeaways}

- Delegation is bubbling put to work: handle events where the children are, not on each child.
- `closest` plus a null check plus a containment check is the reliable core of every delegated handler.
- It shines for dynamic and large collections, and frameworks such as React use it at their root.
- It depends on events reaching the container, so it breaks with non-bubbling events and with `stopPropagation()` in children.
