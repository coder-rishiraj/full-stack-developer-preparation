---
summary: DOM events are how the browser tells your code that something happened — a click, a key press, a finished image load. You will learn how listeners are registered and removed, what the listener options do, and how event dispatch fits into the event loop, so you can wire up interfaces that respond correctly and clean up after themselves.
difficulty: beginner
minutes: 45
objectives:
  - Explain what an event, an event target and a listener are, and how the browser dispatches an event to listeners
  - Register listeners with addEventListener and predict the order in which they run
  - Remove listeners correctly, explaining why the same function reference and capture flag are required
  - Choose between the once, passive, capture and signal options for a given situation
  - Debug common listener bugs such as anonymous functions that cannot be removed and leaked listeners
---

## Introduction

A web page sits idle most of the time. Then the user clicks a button, types a character, scrolls, or drags a file onto the window, and the page has to react. The browser could, in principle, make your code ask "has anything happened yet?" a thousand times a second. That approach — **polling** — wastes power and still reacts late. Instead, the browser does the watching for you and *notifies* your code when something happens. That notification is a **DOM event**.

An **event** is an object that describes one occurrence: its type (`"click"`, `"keydown"`, `"submit"`), where it happened, and extra details such as the mouse coordinates or the key pressed. The node the event is about — a button, an input, the document, the window — is the **event target**. A function you ask the browser to call when that event happens is a **listener** (also called a handler). Registering a listener is called *subscribing*, and the browser calling all matching listeners is called **dispatching** the event.

Almost every interactive feature on the web is built from this mechanism: form validation, keyboard shortcuts, infinite scroll, drag-and-drop, menus that close when you click outside them. Frameworks such as React wrap it in their own syntax (`onClick={...}`), but underneath they still call the same browser API this lesson teaches — see [[b4-native-vs-synthetic-events]] for how React layers on top. When a framework-level bug appears ("why does my handler fire twice?", "why can't I stop this scroll?"), the answer is usually in the platform rules below.

This lesson covers the core API: how to attach listeners with `addEventListener`, how to detach them with `removeEventListener`, and what the listener options (`once`, `passive`, `capture`, `signal`) change. The lessons that follow cover the event object itself ([[b3-event-object]]), how events travel through the tree ([[b3-event-bubbling]]), and the different families of events ([[b3-event-categories]]).

## Before you start

- **The DOM tree** — you should know that a page is a tree of nodes and how to select an element with `querySelector`. See [[b3-dom]] and [[b3-dom-selecting]].
- **Functions and closures** — listeners are ordinary functions, often closures that capture variables. See [[b1-closures]].
- **The event loop, roughly** — knowing that the browser runs one task at a time on the main thread helps the last part of the lesson. See [[b1-event-loop]].

## The intuition

Think of a building's reception desk. Visitors (events) arrive all day. Instead of every employee standing at the door asking "is anyone here for me?", employees leave a note at reception: "When a parcel arrives for room 12, call me." Reception keeps a list of these notes per room and, when a parcel arrives, calls each person on the list in the order the notes were left.

That is close to how the browser works. Each event target keeps an internal **event listener list**. Calling `addEventListener` appends an entry to that list. When an event is dispatched, the browser walks the list and calls each matching listener, one after another, synchronously, on the main thread.

The analogy stops working in one important way: an event is not delivered only to the node it happened on. A click on a button inside a form is also delivered to the form, the body, the document and the window. That journey — capturing down and bubbling up — is the subject of [[b3-event-bubbling]]. For this lesson, focus on a single target.

## Your first listener

```js title="first-listener.js"
document.body.innerHTML = '<button id="save">Save</button>';
const button = document.querySelector('#save');

function onClick(event) {
  console.log(`${event.type} on #${event.currentTarget.id}`);
}

button.addEventListener('click', onClick);
button.addEventListener('click', onClick); // same function twice: ignored
button.addEventListener('click', () => console.log('second listener'));

button.click();
console.log('after click()');
```

```output
click on #save
second listener
after click()
```

Walk through it. The first line builds a tiny page so the example is self-contained. `addEventListener('click', onClick)` stores an entry on the button's listener list: the type `"click"`, the function `onClick`, and the default options. The second, identical call adds nothing, because the browser refuses to store a duplicate of the same type, function and capture flag. The arrow function is a *different* function object, so it is added as a second entry.

`button.click()` simulates a click from script. The browser creates a `MouseEvent` object, dispatches it to the button, and calls the listeners in the order they were registered. Notice that `after click()` is printed *last*: dispatch is **synchronous**. The listeners run to completion before `click()` returns. That surprises people who expect events to be "asynchronous"; the event *arrives* at an unpredictable time, but once dispatch starts, every listener runs right away, one after the other.

Each listener receives the event object as its only argument. `event.type` is the event's name and `event.currentTarget` is the element whose listener is running. [[b3-event-object]] covers every property in detail.

## addEventListener {#b3-add-event-listener}

`addEventListener` is the method that registers a listener on an event target. Every object that can receive events — elements, the `document`, the `window`, but also `XMLHttpRequest`, `WebSocket`, `AbortSignal` and many others — implements the **`EventTarget`** interface, and `addEventListener` is defined there. That is why the same method works on a button, on `window` and on a WebSocket.

Its full signature is:

```ts title="signature.ts"
interface AddEventListenerOptions {
  capture?: boolean;
  once?: boolean;
  passive?: boolean;
  signal?: AbortSignal;
}

declare function addEventListener(
  type: string,
  listener: EventListener | { handleEvent(event: Event): void } | null,
  options?: boolean | AddEventListenerOptions,
): void;
```

**`type`** is the event name, a case-sensitive string with no `on` prefix: `'click'`, not `'onclick'` and not `'Click'`. A misspelled type does not throw; the listener is stored and simply never called, which makes typos a classic silent bug.

**`listener`** is usually a function. It can also be an object with a `handleEvent` method; the browser then calls `object.handleEvent(event)` with `this` set to the object. That form is handy for class-based widgets because one object can handle several event types and keeps its `this`. When the listener is a regular `function`, `this` inside it is the element the listener is attached to (the same as `event.currentTarget`). An arrow function has no `this` of its own, so inside an arrow `this` is whatever it was where the arrow was written — see [[b1-this-arrow]].

**`options`** is either a boolean (the old form, meaning "use capture") or an options object, covered in [[b3-event-listener-options|the options section]] below.

### What the browser stores

Internally each target has a list of entries of the form *(type, callback, capture, once, passive, signal)*. When you call `addEventListener`, the browser first checks whether an entry with the **same type, same callback and same capture flag** already exists. If so, the call does nothing — even if the other options differ. Otherwise the entry is appended. Two consequences follow:

1. Listeners on the same target and phase run in **registration order**. This is guaranteed by the specification, so you may rely on it.
2. Adding the same named function twice is harmless, but adding an inline arrow twice creates two entries, because each evaluation of `() => {}` produces a new function object.

### Why not `onclick`?

There is an older way to listen: the **event handler property**, `button.onclick = fn`, or the HTML attribute `<button onclick="...">`. A property holds exactly one function, so a second assignment silently replaces the first. Two scripts that both set `window.onload` will fight each other. `addEventListener` lets any number of independent pieces of code subscribe without knowing about each other, and it supports options. The property form is still valid and occasionally convenient for quick experiments, but production code should use `addEventListener`. The HTML attribute form also requires inline script, which a strict Content Security Policy blocks.

### Listeners and the event loop

For events the browser generates — a real mouse click, a key press — dispatch happens inside a **task** taken from the event loop's task queue (see [[b3-browser-event-loop]]). Each listener is called as a separate callback, and after each listener returns, the browser performs a **microtask checkpoint** if the JavaScript stack is empty. So a promise resolved in the first listener settles *before* the second listener runs for a real user click.

When script calls `button.click()` or `dispatchEvent()`, the calling script is still on the stack, so the microtask checkpoint cannot happen between listeners. The microtasks run after the whole calling script finishes:

```js title="microtask-order.js"
document.body.innerHTML = '<button id="b">Go</button>';
const button = document.querySelector('#b');
button.addEventListener('click', () => {
  console.log('listener 1');
  Promise.resolve().then(() => console.log('microtask from 1'));
});
button.addEventListener('click', () => console.log('listener 2'));
button.click();
console.log('after click()');
```

```output
listener 1
listener 2
after click()
microtask from 1
```

If a person clicks the button instead, the specification's order is `listener 1`, `microtask from 1`, `listener 2`. This difference is a real source of tests that pass while the live page misbehaves; [[b1-event-loop-puzzles]] has more examples. (The real-click order follows the HTML specification and was not run here.)

A long-running listener blocks the main thread: no rendering, no other events, until it returns. Keep listeners short, and move heavy work elsewhere — see [[b1-long-tasks]].

## removeEventListener {#b3-remove-event-listener}

`removeEventListener` is the method that unregisters a listener so it is no longer called. It takes the same arguments as `addEventListener`, and it removes the entry whose **type, callback and capture flag** all match. Nothing else is compared: `once`, `passive` and `signal` are ignored when matching.

That matching rule explains almost every "my listener won't go away" bug.

```js title="remove-rules.js"
document.body.innerHTML = '<button id="b">Go</button>';
const button = document.querySelector('#b');

button.addEventListener('click', () => console.log('arrow A'));
button.removeEventListener('click', () => console.log('arrow A')); // different function
button.click();

function named() { console.log('named'); }
button.addEventListener('click', named, { capture: true });
button.removeEventListener('click', named); // capture flag differs: no effect
button.click();
button.removeEventListener('click', named, { capture: true });
button.click();
```

```output
arrow A
named
arrow A
arrow A
```

The first removal fails because the two arrow functions look identical but are two separate objects; JavaScript compares functions by identity, not by source text. The arrow listener therefore stays forever — there is no reference left to remove it with.

The second removal fails because `named` was registered with `capture: true` and the removal call uses the default `capture: false`. To the browser those are different entries. (The second click prints `named` *before* `arrow A` even though it was registered later: at the target itself, capture listeners run before non-capture ones in current browsers. [[b3-event-capturing]] explains why.) Only the third call, with matching capture, removes it.

Removing a listener that was never added, or was already removed, does nothing and does not throw. Removing a listener *during* dispatch takes effect immediately: if listener 1 removes listener 2 on the same target, listener 2 does not run for the current event.

### Why removal matters

A listener keeps its function alive, and the function keeps alive every variable its closure captured. A listener on a long-lived target such as `window` or `document`, added by a component that has since been removed from the page, keeps that component's data in memory and keeps running on every event. In a single-page application that mounts and unmounts views all day, this is one of the most common memory leaks — see [[b1-memory-leaks]].

Listeners on an *element* that is removed from the DOM and no longer referenced anywhere are collected along with the element, so you do not need to remove every listener by hand. The rule of thumb: **if the target outlives the code that added the listener, remove the listener when that code is torn down.**

To make removal possible, keep a reference to the function. A named function, a function stored in a variable, or a class field all work. For several listeners at once, the `signal` option below is cleaner than many `removeEventListener` calls.

## Listener options (once, passive, capture) {#b3-event-listener-options}

The third argument of `addEventListener` can be an options object that changes how the listener behaves. There are four options. Each one exists because a common pattern was awkward or slow without it.

| Option | Default | What it does |
|---|---|---|
| `capture` | `false` | Run during the capture phase (on the way down the tree) instead of the bubble phase |
| `once` | `false` | Remove the listener automatically just before its first call |
| `passive` | `false` (see note) | Promise the browser that the listener will not call `preventDefault()` |
| `signal` | none | Remove the listener when the given `AbortSignal` is aborted |

Before options objects existed, the third argument was a boolean meaning `capture`. `addEventListener('click', fn, true)` still means "capture", and you will see it in older code.

### `once`

`once: true` removes the listener right before it is called the first time. It suits one-shot work: wait for the first `transitionend`, the first user interaction that unlocks audio, or a single confirmation click. Without it, you would write a named function that removes itself, which is easy to get wrong.

### `signal`

`signal` takes an `AbortSignal` from an `AbortController` (see [[b1-abort-controller-js]]). Calling `controller.abort()` removes every listener registered with that signal, on any target. This is the cleanest way to tear down a component: give all its listeners one signal, then abort once on unmount. It was added in 2021 (Chrome 90, Firefox 86, Safari 15).

```js title="once-and-signal.js"
document.body.innerHTML = '<button id="b">Go</button>';
const button = document.querySelector('#b');
const controller = new AbortController();

button.addEventListener('click', () => console.log('once'), { once: true });
button.addEventListener('click', () => console.log('A'), { signal: controller.signal });
window.addEventListener('keydown', () => console.log('key'), { signal: controller.signal });

button.click();
button.click();
controller.abort();
button.click();
window.dispatchEvent(new KeyboardEvent('keydown'));
console.log('done');
```

```output
once
A
A
done
```

The first click runs both listeners; `once` is then gone. The second click runs only `A`. After `abort()`, both the button listener and the `window` listener are removed, so the third click and the key event print nothing. Notice that the anonymous arrows here *can* be cleaned up, because removal goes through the signal rather than through the function reference. If the signal is already aborted when you call `addEventListener`, the listener is not added at all.

### `passive`

When you scroll on a touch screen or with a mouse wheel, the browser must decide whether to scroll the page *now* or wait, because a `touchstart`, `touchmove` or `wheel` listener might call `preventDefault()` to cancel the scroll. Waiting for JavaScript on a busy main thread makes scrolling stutter. `passive: true` is a promise: "this listener will never cancel the default action". The browser can then scroll immediately on its compositor thread ([[b3-compositor-thread]]) and run your listener in parallel.

If a passive listener calls `preventDefault()` anyway, the call is ignored and Chrome logs a console warning:

```js title="passive.js"
document.body.innerHTML = '<div id="box"></div>';
const box = document.querySelector('#box');
box.addEventListener('wheel', (event) => {
  event.preventDefault(); // ignored: listener is passive
  console.log('defaultPrevented:', event.defaultPrevented);
}, { passive: true });
box.dispatchEvent(new WheelEvent('wheel', { bubbles: true, cancelable: true }));
```

```output
defaultPrevented: false
```

The default for `passive` is `false`, with one important exception: since 2017–2018, Chrome, Firefox and Safari treat `touchstart`, `touchmove`, `wheel` and `mousewheel` listeners on `window`, `document` and `document.body` as **passive by default** when you do not pass the option. If you genuinely need to block scrolling there (a custom map or carousel), pass `{ passive: false }` explicitly — and prefer the CSS `touch-action` property, which tells the browser up front without involving JavaScript.

### `capture`

`capture: true` makes the listener run while the event travels *down* from the window to the target, before the bubble phase. That ordering lets an ancestor see an event before any descendant does, which is useful for logging, global shortcuts, or closing a popup on any outside click. Capture is explained with diagrams in [[b3-event-capturing]]. Remember the removal rule: a capture listener must be removed with `capture: true`.

> [!TIP] Clean-up pattern
> Create one `AbortController` per component, pass `{ signal }` to every listener it adds, and call `abort()` when the component is destroyed. You never need to keep function references, and nothing leaks.

## In real systems

**Component lifecycles.** Every UI framework has a "mounted" and "unmounted" hook. In plain JavaScript and in React effects alike, global listeners are added on mount and removed on unmount. React's `useEffect` cleanup function exists largely for this; a missing cleanup shows up as handlers running twice in development under Strict Mode.

**Scroll and touch performance.** Analytics and "sticky header" scripts that attach non-passive `touchmove` or `wheel` listeners used to be a major cause of janky scrolling on phones. Lighthouse flags non-passive listeners for this reason. Most scroll-reactive logic is better done with [[b3-intersection-observer]], which avoids per-scroll JavaScript entirely.

**DevTools.** Chrome's Elements panel has an *Event Listeners* tab that lists every listener on a node, its phase, whether it is passive, and the source line — the fastest way to find out who is handling an event ([[b3-devtools-event-listeners]]). In the console, `getEventListeners(element)` returns the same information.

**Framework internals.** React 17 and later attach one listener per event type at the root container and route events to components themselves. That is [[b3-event-delegation]] at framework scale, and the reason `stopPropagation` in a native listener can interfere with React handlers.

## Trade-offs and alternatives

| Approach | Strengths | Weaknesses |
|---|---|---|
| `addEventListener` | Many listeners per event, options, works on every `EventTarget` | Needs a function reference (or a signal) to remove |
| `el.onclick = fn` | Short; easy to replace or clear (`= null`) | One handler only; later assignment silently overwrites |
| HTML `onclick="..."` attribute | Visible in markup | Inline script blocked by strict CSP, global scope, mixes concerns |
| One delegated listener on an ancestor | One listener for many children, works for elements added later | Handler must work out which child was hit ([[b3-event-delegation]]) |
| Observer APIs (Intersection, Resize, Mutation) | Browser batches and computes for you | Only for the specific change they observe |

Events are the right tool for discrete occurrences. For "tell me when this element becomes visible" or "when its size changes", an observer is cheaper and more accurate than listening to `scroll` or `resize` and measuring.

## Common mistakes

> [!MISTAKE] Calling the function instead of passing it
> `button.addEventListener('click', save())` calls `save` immediately and registers its *return value* (usually `undefined`). Pass the function itself: `addEventListener('click', save)`, or wrap it: `addEventListener('click', () => save(id))`.

**Removing an inline function.** `removeEventListener('click', () => ...)` never matches anything. Keep the function in a variable or use `signal`.

**Mismatched capture flag.** A listener added with `{ capture: true }` or `true` must be removed with the same flag. `once` and `passive` do not need to match.

**Wrong event name.** `'onclick'`, `'Click'`, `'doubleclick'` (the real name is `'dblclick'`) are silently accepted and never fire. When nothing happens, check the name first.

**Calling `preventDefault()` in a passive listener.** On `window`/`document` touch and wheel listeners this is passive by default, so the call does nothing. Pass `{ passive: false }` or use CSS `touch-action`.

**Forgetting cleanup on global targets.** Listeners on `window`, `document` or a long-lived element added by short-lived code keep running and keep memory alive.

**Stale values in closures.** A listener captures variables when it is created. If it reads a value that later changes by reassignment in another scope, or in React reads state from the render that created it, it may see an old value — see [[b1-stale-closures]].

## Interview perspective

**"What is the difference between `addEventListener` and `onclick`?"** A good answer names the three real differences: multiple listeners versus one slot, options (capture, once, passive, signal), and that `addEventListener` is on every `EventTarget`. Mention that a second `onclick` assignment overwrites the first.

**"Why doesn't my `removeEventListener` work?"** The interviewer wants the matching rule: type, the *same function object*, and the same capture flag. Mention `AbortController` as the modern alternative.

**"What does `passive: true` do and why does it exist?"** Explain that the browser cannot start scrolling until it knows whether a touch or wheel listener will cancel it, so passive listeners let scrolling start on the compositor without waiting for the main thread. Follow-up: which listeners are passive by default (touch/wheel on window, document, body).

**"Is event dispatch synchronous?"** Yes: once dispatch begins, all listeners run before control returns. The *arrival* of user events is driven by the event loop. Strong candidates add the microtask-checkpoint difference between real clicks and `element.click()`.

## Practice

1. Write a `once`-style helper without the `once` option: a function `listenOnce(target, type, fn)` that removes itself after the first call. Then explain why the built-in option is safer if `fn` throws.
2. Build a small "modal" object that, on `open()`, adds a `keydown` listener on `document` to close on Escape and a click listener on the backdrop, and on `close()` removes both using a single `AbortController`.
3. Register three listeners on a button — one with `capture: true`, two without — and predict the order for a click on the button. Check your prediction against [[b3-event-capturing]].
4. Explain why `window.addEventListener('wheel', e => e.preventDefault())` does not stop the page from scrolling in modern browsers, and give two fixes.

```quiz
Q: A listener was added with `el.addEventListener('click', handler, { capture: true, once: true })`. Which call removes it?
- [ ] `el.removeEventListener('click', handler)`
- [x] `el.removeEventListener('click', handler, true)`
- [ ] `el.removeEventListener('click', handler, { once: true })`
- [ ] It cannot be removed before it fires because `once` is set
> Removal matches on type, the same function object and the capture flag only. `true` as the third argument means capture, so it matches. The first and third calls use capture `false` and remove nothing; `once` is not part of the match.
```

```quiz
Q: Why does `passive: true` make scrolling smoother?
- [ ] It runs the listener on a separate thread
- [ ] It delays the listener until after the scroll ends
- [x] The browser no longer has to wait for the listener to finish before scrolling, because the listener promised not to cancel it
- [ ] It makes the listener run only once per frame
> Without the promise, the browser must run touch and wheel listeners first in case one calls `preventDefault()`. A passive listener still runs on the main thread at the normal time; the scroll simply does not wait for it.
```

```quiz
Q: What does this print? `btn.addEventListener('click', () => console.log('a')); btn.click(); console.log('b');`
- [x] `a` then `b`
- [ ] `b` then `a`
- [ ] Only `b`, because synthetic clicks do not reach listeners
- [ ] It depends on the browser
> Dispatch is synchronous: `click()` calls every matching listener before it returns. Events feel asynchronous only because users trigger them at unpredictable times.
```

## Quick revision {#quick-revision}

- Event = object describing an occurrence; target = node it is about; listener = function the browser calls; dispatch = calling the matching listeners.
- `addEventListener(type, listener, options)` exists on every `EventTarget` (elements, `document`, `window`, sockets, signals).
- Type names are lowercase without `on`; typos fail silently.
- Duplicate (type, function, capture) registrations are ignored; listeners on one target and phase run in registration order.
- Dispatch is synchronous. Real user events: microtasks run between listeners. `el.click()` / `dispatchEvent`: microtasks run after the calling script.
- `removeEventListener` matches type + same function object + capture flag; inline arrows cannot be removed.
- `once` — auto-remove before first call. `signal` — remove all listeners tied to an `AbortController` on `abort()`.
- `passive` — promise not to `preventDefault()`; lets scrolling start without waiting. Touch/wheel on window/document/body are passive by default.
- `capture` — run on the way down; the boolean third argument means capture.
- `onclick` property holds only one handler; prefer `addEventListener`.

## Key takeaways {#key-takeaways}

- Events replace polling: the browser watches for occurrences and calls the functions you registered.
- A listener is identified by its type, its exact function object and its capture flag; every add and remove bug comes back to that triple.
- Dispatch runs all listeners synchronously, so slow listeners block rendering and input.
- Use `signal` to tie listener lifetimes to component lifetimes, and remove listeners on any target that outlives your code.
- Use `passive` for scroll-related listeners unless you truly need to cancel scrolling.
