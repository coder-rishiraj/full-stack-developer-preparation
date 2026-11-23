---
summary: Custom events let your own code announce things — "item added to cart", "editor about to close" — through the same dispatch system the browser uses for clicks. You will learn to create them with the CustomEvent constructor, fire them with dispatchEvent, choose bubbles, cancelable and composed correctly, and decide when they are a better fit than callbacks or a state store.
difficulty: intermediate
minutes: 35
objectives:
  - Create custom events with CustomEvent and pass data through detail
  - Choose the bubbles, cancelable and composed options and predict how each changes delivery
  - Dispatch events with dispatchEvent and use its return value to support cancellable actions
  - Explain why dispatchEvent is synchronous and how errors in listeners are handled
  - Decide when DOM custom events are the right communication tool compared with callbacks or a store
---

## Introduction

Built-in events tell you what the *browser* noticed: a click, a key, a finished load. Applications also have their own occurrences that other parts of the page care about. A product card wants to say "add this item to the cart". A date picker wants to say "the user chose a date". A rich-text editor wants to ask "is anyone against me closing?".

You could connect those parts directly — the card calls `cart.add()` — but then the card must know the cart exists. A **custom event** lets the card announce what happened without knowing who is listening. It uses exactly the same machinery as built-in events: `addEventListener` to subscribe, bubbling to reach ancestors, `preventDefault()` to object. The two pieces you need are the **`CustomEvent` constructor**, which creates the event object with your data attached, and **`dispatchEvent`**, which sends it.

Custom events are the standard way for **web components** to report changes to the page, which is why the HTML specification's own guidance for component authors recommends them. They are also handy in plain JavaScript widgets, in tests that need to simulate browser events, and anywhere you want loose coupling through the DOM.

## Before you start

- **Listeners** — `addEventListener` and listener ordering. See [[b3-dom-events]].
- **The event object** — `preventDefault()`, `defaultPrevented`, `bubbles`, `cancelable`. See [[b3-event-object]].
- **Propagation** — capture and bubble phases. See [[b3-event-bubbling]].
- Helpful but optional: the publish/subscribe idea from [[b1-impl-event-emitter]].

## The intuition

A custom event is a public announcement made from a particular spot in the building. The card stands in its own room and says "item added". By default, only people in that room hear it. If you ask for the announcement to be carried through the hallways (`bubbles: true`), every enclosing room hears it on the way out. If you make it a question others may veto (`cancelable: true`), you can find out afterwards whether anyone objected.

The analogy fits well because custom events are not a separate system: they travel the DOM tree exactly like a click. The difference is that *you* decide the name, the payload, and the flags.

## CustomEvent Constructor {#b3-customevent-constructor}

The **`CustomEvent` constructor** creates an event object for your own event type, with an extra **`detail`** property carrying any data you like. Its signature is:

```ts title="customevent-signature.ts"
interface CustomEventInit<T> {
  bubbles?: boolean;    // default false
  cancelable?: boolean; // default false
  composed?: boolean;   // default false
  detail?: T;           // default null
}

const ev = new CustomEvent<{ sku: string }>('cart:add', { detail: { sku: 'A1' } });
console.log(ev.type, ev.detail.sku, ev.bubbles);
```

```output
cart:add A1 false
```

The first argument is the event **type**, any string. Names are case-sensitive and, unlike built-in events, may contain colons, dashes and capitals. A namespaced, lowercase convention such as `cart:add` or `date-change` avoids clashing with present or future built-in event names. The second argument is an options object.

**`detail`** is the payload. It can be any value — an object, a number, a DOM node — and listeners read it as `event.detail`. It is passed by reference, not copied, so a listener that mutates `event.detail` changes it for every later listener. Treat it as read-only, or freeze it if that matters.

The three flags inherit from `Event` and all default to **`false`**, which is the single most important fact about custom events:

- **`bubbles`** — whether the event has a bubble phase. With the default `false`, only listeners on the dispatching element (and capture listeners on ancestors) see it.
- **`cancelable`** — whether `preventDefault()` has any effect. With the default `false`, a listener's objection is silently ignored.
- **`composed`** — whether the event may escape a shadow root into the surrounding document.

Here is the bubbling default catching someone out:

```js title="bubbles-default.js"
document.body.innerHTML = '<div id="app"><div id="cart"></div></div>';
const app = document.querySelector('#app');
const cart = document.querySelector('#cart');

app.addEventListener('cart:add', (event) => {
  console.log('app heard', event.type, event.detail);
});

cart.dispatchEvent(new CustomEvent('cart:add', { detail: { sku: 'A1', qty: 2 } }));
console.log('--- with bubbles: true');
cart.dispatchEvent(new CustomEvent('cart:add', {
  bubbles: true,
  detail: { sku: 'A1', qty: 2 },
}));
```

```output
--- with bubbles: true
app heard cart:add { sku: 'A1', qty: 2 }
```

The first dispatch reaches nobody, because the listener is on an ancestor and the event does not bubble. Adding `bubbles: true` fixes it. If you want ancestors, including a delegated listener ([[b3-event-delegation]]), to hear your event, set `bubbles: true` every time.

### `composed` and web components

Inside a web component, elements live in a **shadow tree** ([[b3-dom-shadow-dom-intro]]). An event dispatched there, even with `bubbles: true`, stops at the shadow root unless it is also `composed: true`:

```js title="composed.js"
const host = document.createElement('div');
document.body.append(host);
const root = host.attachShadow({ mode: 'open' });
root.innerHTML = '<button>Rate</button>';
const button = root.querySelector('button');

document.body.addEventListener('rated', (e) =>
  console.log('body heard', e.detail.stars, 'target is host:', e.target === host));

button.dispatchEvent(new CustomEvent('rated', { bubbles: true, detail: { stars: 4 } }));
console.log('--- composed: true');
button.dispatchEvent(new CustomEvent('rated', {
  bubbles: true, composed: true, detail: { stars: 5 },
}));
```

```output
--- composed: true
body heard 5 target is host: true
```

With `composed: true` the event crosses the boundary, and the outside listener sees `target` as the host element, not the internal button — that is **retargeting**, which keeps the component's internals private. A common alternative is to dispatch the event on the host element itself (`this.dispatchEvent(...)` inside the component class), which needs only `bubbles: true`.

### `CustomEvent` versus `new Event` and subclasses

If you do not need a payload, `new Event('type', options)` is enough. You can also subclass `Event` to give the payload proper named fields:

```ts title="typed-event.ts"
class RatedEvent extends Event {
  constructor(readonly stars: number) {
    super('rated', { bubbles: true, composed: true });
  }
}
const ev = new RatedEvent(4);
console.log(ev.type, ev.stars, ev instanceof Event);
```

```output
rated 4 true
```

Subclassing gives better type-checking and avoids the untyped `detail` bag. `CustomEvent` remains the most common choice because it needs no class and every developer recognises it. `CustomEvent` has been available as a global in Node.js since version 19, so the same code works in server-side tests.

## dispatchEvent {#b3-dispatch-event}

**`dispatchEvent(event)`** is the `EventTarget` method that sends an event to a target, running the full capture → target → bubble dispatch and calling every matching listener. It works with any event object — built-in types such as `new MouseEvent('click')` as well as custom ones — and on any `EventTarget`, not only elements.

It has three behaviours worth knowing well.

**It is synchronous.** All listeners have run by the time `dispatchEvent` returns. Code after the call can rely on listeners having reacted. This also means a slow listener delays the code that dispatched the event.

**It returns a boolean.** The return value is `false` if the event was cancelable and some listener called `preventDefault()`, and `true` otherwise. That turns a custom event into a question the dispatcher can ask:

```js title="cancellable-close.js"
document.body.innerHTML = '<div id="editor"></div>';
const editor = document.querySelector('#editor');
let unsaved = true;

editor.addEventListener('editor:beforeclose', (event) => {
  if (unsaved) {
    console.log('listener: blocking close, unsaved changes');
    event.preventDefault();
  }
});

function close() {
  const allowed = editor.dispatchEvent(
    new CustomEvent('editor:beforeclose', { cancelable: true, bubbles: true }),
  );
  console.log(allowed ? 'closing' : 'close cancelled');
}
close();
unsaved = false;
close();
```

```output
listener: blocking close, unsaved changes
close cancelled
closing
```

This is how you build your own "default actions": dispatch a cancelable event *before* doing something, and do it only if `dispatchEvent` returned `true`. Forgetting `cancelable: true` makes every `preventDefault()` a no-op and the function always proceeds.

**Listener errors do not reach the dispatcher.** If a listener throws, the browser reports the error (to the console and to `window`'s `error` event) and carries on with the next listener; `dispatchEvent` itself does not throw and still returns normally. One broken subscriber cannot stop the others, but it also means `try`/`catch` around `dispatchEvent` will not catch listener failures.

### Rules and limits

- An event object can be dispatched again after its dispatch finishes, but dispatching it while it is still being dispatched throws an `InvalidStateError`. Create a new event for each dispatch; it is clearer.
- Events created by script have `isTrusted: false`. The browser does not perform most default actions for untrusted events — dispatching a synthetic `keydown` does not type a character, and a synthetic `submit` event does not submit the form. (`element.click()` is the notable exception: it runs the click's activation behaviour, such as following a link.) Use `form.requestSubmit()` to submit a form from code with validation.
- `dispatchEvent` works on non-DOM objects too. Any class can `extend EventTarget` and become an event source:

```js title="event-target-class.js"
class Counter extends EventTarget {
  #value = 0;
  increment() {
    this.#value += 1;
    this.dispatchEvent(new CustomEvent('change', { detail: this.#value }));
  }
}
const counter = new Counter();
counter.addEventListener('change', (e) => console.log('value is now', e.detail));
counter.increment();
counter.increment();
```

```output
value is now 1
value is now 2
```

Because it has no parent, there is no propagation; only the counter's own listeners run. This runs in Node.js as well as browsers, since both provide `EventTarget`.

## How it works internally

`new CustomEvent(...)` creates an event with its *initialized* flag set and its flags copied from the options. `dispatchEvent` sets the *dispatch* flag, marks the event untrusted, and runs the same DOM dispatch algorithm as for a click: it builds the path from the target (trimming it at shadow roots for non-composed events), calls capture listeners top-down, target listeners, and — if `bubbles` — bubble listeners bottom-up. When it finishes, it clears the dispatch flag and returns `!event.defaultPrevented`.

Since no browser default action exists for a custom type, "default action" means whatever the dispatching code does after checking the return value.

## In real systems

**Web components** report state changes with custom events: a `<date-picker>` fires `date-change` with the date in `detail`, and the page listens on the element. Frameworks bind to them: Vue and Svelte templates listen with their normal `@date-change` / `on:date-change` syntax, and React 19 added support for attaching custom-event listeners to custom elements through props.

**Cross-widget communication** on server-rendered or multi-framework pages: an island that cannot import another island's code can still dispatch a bubbling event that a listener on `document` handles.

**Testing.** Test libraries create and dispatch events (`new MouseEvent('click', { bubbles: true })`, `new InputEvent('input')`) to simulate user actions in jsdom or a real browser.

## Trade-offs and alternatives

| Mechanism | Strengths | Weaknesses |
|---|---|---|
| Custom DOM events | Loosely coupled, travel the tree, cancelable, work across frameworks and web components | String names are not checked; `detail` is untyped unless you subclass; tied to DOM position |
| Direct callbacks / props | Explicit, typed, easy to trace | Caller must know the receiver; prop drilling in deep trees |
| An event emitter object | No DOM required, can be typed | No propagation; you manage subscriptions |
| A state store (Redux, Zustand, signals) | Shared state with derived views, devtools | More infrastructure; overkill for "notify my parent" |

Custom events suit "this component reports something to whoever contains it". For application-wide state, a store is usually clearer. Within a single framework, its own callback mechanism is usually more idiomatic.

## Common mistakes

> [!MISTAKE] Forgetting `bubbles: true`
> The default is `false`, so listeners on ancestors never fire. This is the most common custom-event bug.

**Forgetting `cancelable: true`.** `preventDefault()` silently does nothing and `dispatchEvent` always returns `true`.

**Expecting a shadow-DOM event to reach the page.** It needs `composed: true`, or dispatch it on the host.

**Generic names.** `change`, `update` or `select` can collide with built-in events of the same name on that element. Namespace them (`cart:update`).

**Assuming dispatch is asynchronous.** Listeners have already run when `dispatchEvent` returns; code that sets up state *after* dispatching may be too late for the listeners.

**Expecting synthetic events to trigger browser behaviour.** A dispatched `keydown` does not type text and a dispatched `submit` does not send the form.

**Mutating `detail` in a listener.** Every later listener sees the change.

## Interview perspective

**"How do you create and fire a custom event?"** `new CustomEvent('name', { detail, bubbles: true })` and `target.dispatchEvent(ev)`. Point out the `false` defaults.

**"How can a custom event be cancelled, and how does the dispatcher know?"** `cancelable: true`, listener calls `preventDefault()`, `dispatchEvent` returns `false`.

**"Is `dispatchEvent` sync or async?"** Synchronous; listener errors are reported but not thrown to the caller.

**Follow-up: "How should a web component expose events?"** Dispatch from the host with `bubbles: true` (and `composed: true` if dispatching from inside the shadow tree); document the event names and `detail` shape.

## Practice

1. Build a `<star-rating>` element (or a plain `div` widget) that dispatches `rating-change` with `{ stars }` when a star is clicked, and log it from a listener on `document`.
2. Add a cancelable `tab:beforechange` event to a tab widget; switch tabs only if `dispatchEvent` returns `true`. Make one listener block switching away from a form with unsaved input.
3. Rewrite the `Counter` class with a typed `Event` subclass in TypeScript and compare the listener code.

```quiz
Q: `child.dispatchEvent(new CustomEvent('saved', { detail: 1 }))` runs, but `parent.addEventListener('saved', fn)` never calls `fn`. Why?
- [ ] Custom events cannot be heard on other elements
- [x] `bubbles` defaults to `false`, so the event never reaches the parent in the bubble phase
- [ ] `detail` must be an object
- [ ] The event name must be in uppercase
> Script-created events do not bubble unless you pass `bubbles: true`. A capture listener on the parent would hear it, because capture still visits ancestors.
```

```quiz
Q: A listener calls `event.preventDefault()` on `new CustomEvent('before-delete', { bubbles: true })`. What does `dispatchEvent` return?
- [x] `true`, because the event was not created with `cancelable: true`
- [ ] `false`, because a listener called `preventDefault()`
- [ ] `undefined`
- [ ] It throws, because the event is not cancelable
> `preventDefault()` on a non-cancelable event is ignored silently, so the event is not marked as cancelled and `dispatchEvent` returns `true`.
```

## Quick revision {#quick-revision}

- `new CustomEvent(type, { detail, bubbles, cancelable, composed })`; all flags default to `false`, `detail` to `null`.
- Read the payload as `event.detail`; it is shared by reference.
- Namespace names (`cart:add`) to avoid clashes with built-in events.
- `composed: true` lets an event leave a shadow root; outside, `target` is retargeted to the host.
- `target.dispatchEvent(ev)` is synchronous and returns `false` only if the event was cancelable and a listener called `preventDefault()`.
- Listener errors are reported, not thrown to the dispatcher; other listeners still run.
- Script events are untrusted: no typing, no form submission; use `requestSubmit()` for forms.
- Any class can `extend EventTarget` to become an event source (also in Node.js).

## Key takeaways {#key-takeaways}

- Custom events reuse the browser's event system for your own notifications, so they bubble, capture and cancel like clicks.
- The defaults (`bubbles`, `cancelable`, `composed` all `false`) cause most bugs; set them deliberately.
- `dispatchEvent`'s return value turns an event into a vetoable request.
- They are the natural output channel for web components and loosely coupled widgets; use callbacks or a store when coupling or shared state make those clearer.
