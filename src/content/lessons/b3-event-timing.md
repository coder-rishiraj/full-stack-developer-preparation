---
summary: When a user clicks, a whole sequence of events is queued, dispatched through the DOM and followed by default actions, with microtasks and rendering fitted in between. You will learn exactly when listeners run, in what order, how that differs for events fired from script, and how to measure the delay users feel.
difficulty: intermediate
minutes: 55
objectives:
  - Trace the order of listeners across the capture, target and bubble phases, including registration order at the target
  - Explain why user-generated events are asynchronous tasks while dispatchEvent and click() run listeners synchronously
  - Predict when promise callbacks run between listeners for a real click versus a scripted click
  - List the event sequences for a mouse click, a tap, a key press and a focus change, and where default actions happen
  - Explain how continuous events like scroll, resize and pointermove are aligned with frames
  - Measure input delay and processing time with the Event Timing API
---

## Introduction

A single click on a button is not one event. It is `pointerdown`, `mousedown`, perhaps a `blur` and a `focus`, `pointerup`, `mouseup` and finally `click` — and each of those travels from `window` down to the button and back up, calling listeners on the way. After the last listener returns, the browser may follow a link, toggle a checkbox or submit a form. Somewhere in between, promise callbacks run and the screen is repainted.

Most of the time you do not need to think about this. But a lot of real bugs are timing bugs: a `blur` handler that hides a dropdown before the `click` on one of its items arrives; a test that calls `button.click()` and sees a different order of logs than a real user would; a checkbox listener that reads `checked` and gets the "wrong" value; a page that feels sluggish because a click handler runs for 300 milliseconds and the browser cannot paint. Each one is explained by the rules in this lesson.

We will build the picture in layers: how an event gets from the operating system into a task on the main thread; the order of listeners during one dispatch; what is synchronous and what is not; how promise callbacks interleave; the order of events in common interactions; how continuous events are tied to frames; and finally how the browser measures the time all this takes, which is what Interaction to Next Paint (INP) reports.

## Before you start

- **The browser event loop** — tasks, microtasks and the rendering step. See [[b3-browser-event-loop]] and [[b3-task-queue-microtask]].
- **Bubbling and capturing** — the phases of event propagation. See [[b3-event-bubbling]] and [[b3-event-capturing]].
- **`addEventListener` and the event object** — how listeners are registered and what `target`, `currentTarget` and `eventPhase` mean. See [[b3-add-event-listener]] and [[b3-event-object]].
- **Microtasks in JavaScript** — what `Promise.then` and `queueMicrotask` schedule. See [[b1-microtasks]].

## The intuition

Picture a restaurant kitchen with one cook (the main thread). Orders (events) arrive at the window from waiters (the browser process, which receives input from the operating system). The cook finishes whatever dish is in progress, then takes the next ticket. Handling a ticket means walking it through a fixed route of stations — from the door of the building down to the right counter and back out again — and at each station, everyone who asked to be told about this kind of order is told, in the order they signed up. Small follow-up notes (microtasks) are dealt with as soon as the cook's hands are free between people. Only when the ticket is fully done does the cook do the default thing for it, like actually serving the dish, and every so often the cook stops to update the display board (rendering).

Two consequences of this picture carry the whole lesson. First, a real user event never interrupts running JavaScript; it waits until the current task is done. Second, if your own code dispatches an event, there is no ticket and no queue: you hand it to the stations directly and wait while they run.

## From hardware to a task

When the user presses the mouse button, the operating system tells the browser process. The browser works out which tab and which frame should receive it (hit testing for frames happens outside the page; see [[b3-browser-processes]]) and forwards it to that page's renderer process. The renderer's main thread does not stop what it is doing. The input is placed in a queue and handled as a **task** on the event loop, using the user-interaction task source.

This explains the most familiar symptom of slow JavaScript:

```js title="blocked-click.js"
const btn = document.createElement('button');
btn.textContent = 'Click me during the freeze';
document.body.append(btn);
btn.addEventListener('click', () => console.log('clicked'));

const start = performance.now();
while (performance.now() - start < 3000) {
  // busy-wait 3 seconds: the main thread can do nothing else
}
console.log('loop finished');
```

If you click while the loop runs, nothing appears until it ends:

```output
loop finished
clicked
```

The click was not lost and did not interrupt the loop. It sat in the queue and ran as its own task afterwards. The time it waited is the **input delay**, the first of the three parts of interaction latency we measure at the end of the lesson ([[b3-input-delay]]).

Every event object records when the event happened in `event.timeStamp`: a high-resolution time in milliseconds relative to the page's time origin, comparable with `performance.now()`. For user input, browsers set it to the time the input was received by the browser, not the time your listener started, so `performance.now() - event.timeStamp` at the top of a listener is roughly how long the event waited.

## The order of listeners in one dispatch

Once the task runs, the event is **dispatched**. The algorithm is the same for every event, user-generated or not, and is defined by the DOM standard.

First the browser computes the **propagation path**: the target, its parent, and so on up to the `document` and then `window`. This path is fixed at the start. If a listener moves or removes an element during dispatch, the event still visits the nodes that were on the original path.

Then the event travels the path in three phases:

1. **Capture**: from `window` down to the target's parent, running listeners registered with `capture: true`.
2. **At target**: on the target itself, running all its listeners — capturing ones first, then non-capturing ones.
3. **Bubble**: from the target's parent back up to `window`, running non-capturing listeners. Only events with `bubbles: true` have this phase; `focus`, `blur`, `load` and `mouseenter` do not bubble.

Within one node and one phase, listeners run in the **order they were registered**.

```js title="dispatch-order.js"
const outer = document.createElement('div');
const btn = document.createElement('button');
outer.append(btn);
document.body.append(outer);

const log = (msg) => () => console.log(msg);
outer.addEventListener('click', log('outer bubble'));
outer.addEventListener('click', log('outer capture'), { capture: true });
btn.addEventListener('click', log('btn bubble'));
btn.addEventListener('click', log('btn capture'), true);
document.addEventListener('click', log('document capture'), true);

btn.click();
```

```output
document capture
outer capture
btn capture
btn bubble
outer bubble
```

Notice the target: `btn bubble` was registered before `btn capture`, yet `btn capture` ran first. That is a relatively recent rule. Until 2021 the DOM standard ran listeners at the target purely in registration order, regardless of the capture flag. The standard was changed to run capturing listeners first at the target too, and Chrome 89 shipped the change; current Firefox and Safari behave the same way. Old articles that say "capture is ignored at the target" describe the previous behaviour.

```mermaid title="Propagation path for a click on a button inside a div"
flowchart LR
  W["window"] -->|capture| D["document"] -->|capture| O["div"] -->|capture| B["button (target)"]
  B -->|bubble| O2["div"] -->|bubble| D2["document"] -->|bubble| W2["window"]
```

### Changing listeners during dispatch

Before running listeners on a node, the browser takes a snapshot of that node's listener list. Two rules follow, and both are frequently tested:

- A listener **added** to the current node during dispatch does not run for this event. It will run for the next one.
- A listener **removed** during dispatch does not run, even if it was in the snapshot, because removal marks it as removed.

```js title="mutating-listeners.js"
const btn = document.createElement('button');
document.body.append(btn);

const late = () => console.log('removed listener');
btn.addEventListener('click', () => {
  console.log('listener 1');
  btn.addEventListener('click', () => console.log('added during dispatch'), { once: true });
  btn.removeEventListener('click', late);
});
btn.addEventListener('click', () => console.log('listener 2'));
btn.addEventListener('click', late);

btn.click();
console.log('--- second click');
btn.click();
```

```output
listener 1
listener 2
--- second click
listener 1
listener 2
added during dispatch
```

On the first click, the new listener is not in the snapshot and `late` has been removed, so only listeners 1 and 2 run. On the second click, the listener added during the first click runs last because it was registered last. (Listener 1 adds another `once` listener every time, which is why this is a demonstration and not a pattern to copy.)

### Stopping propagation

`event.stopPropagation()` lets the remaining listeners **on the current node** finish, then stops the event from reaching any further node. `event.stopImmediatePropagation()` stops immediately, skipping the remaining listeners on the current node too. Neither affects the default action; that is `preventDefault()`'s job. Details are in [[b3-event-stoppropagation]].

## Synchronous versus asynchronous events

This is the distinction that causes the most confusion. A user's click is asynchronous: it is queued and runs as a separate task. But **dispatching an event from script is synchronous**. `element.dispatchEvent(event)` runs every listener on the path before it returns, exactly like a function call.

```js title="sync-dispatch.js"
const target = document.createElement('div');
target.addEventListener('ping', () => console.log('listener'));

console.log('before');
const notCancelled = target.dispatchEvent(new Event('ping', { cancelable: true }));
console.log('after, returned', notCancelled);
```

```output
before
listener
after, returned true
```

`dispatchEvent` returns `false` only if the event was cancelable and some listener called `preventDefault()`. This is how custom events let listeners veto an action ([[b3-dispatch-event]], [[b3-custom-events]]).

Several DOM methods also fire events synchronously as part of what they do:

| Call | Events fired synchronously, before the call returns |
|---|---|
| `el.click()` | `click` (and the element's activation behaviour: a checkbox toggles, a link navigates, a submit button submits) |
| `el.focus()` | `blur`/`focusout` on the old element, `focus`/`focusin` on the new one (if focus actually moves) |
| `form.requestSubmit()` | `submit` (after validation) |
| `el.dispatchEvent(e)` | `e` |

And several obvious-looking changes fire **no events at all**. Setting `input.value = 'x'` from script does not fire `input` or `change`. Setting `checkbox.checked = true` does not fire `change`. `form.submit()` does not fire `submit` and skips validation. If other code depends on those events, dispatch them yourself after the change.

Events created by script have `event.isTrusted === false`. Browsers use this to refuse some privileges to synthetic events: a dispatched `click` on a `<button>` is fine, but a synthetic event does not count as **user activation**, so it cannot open a popup or start full-screen mode. Interestingly, `el.click()` does run the element's default action; a synthetic `new MouseEvent('click')` passed to `dispatchEvent` on a link also does, because `click` is special-cased in the activation behaviour rules. Other synthetic events, like a dispatched `keydown`, never type characters.

## Microtasks between listeners

Here is a puzzle that separates people who know the event loop from people who have memorised "microtasks run after the current task".

```js title="microtask-puzzle.js"
const btn = document.createElement('button');
btn.textContent = 'Click me';
document.body.append(btn);

btn.addEventListener('click', () => {
  console.log('listener 1');
  Promise.resolve().then(() => console.log('microtask 1'));
});
btn.addEventListener('click', () => {
  console.log('listener 2');
  Promise.resolve().then(() => console.log('microtask 2'));
});

btn.click();
console.log('click() returned');
```

When the script calls `btn.click()`:

```output
listener 1
listener 2
click() returned
microtask 1
microtask 2
```

When a **user** clicks the button (not run here; this is the behaviour the HTML standard specifies and current browsers follow):

```output
listener 1
microtask 1
listener 2
microtask 2
```

Why the difference? The rule is that the browser performs a **microtask checkpoint** whenever a callback it invoked returns and the JavaScript call stack is **empty**. During a real click, the browser itself calls each listener; when listener 1 returns, nothing else is on the stack, so the microtask queue is drained before listener 2 starts. During `btn.click()`, the stack still contains the script that called `click()`. When listener 1 returns, the stack is not empty, so microtasks wait — until the whole script finishes.

This is not trivia. It changes behaviour in practice:

- **Tests that use `element.click()` or `dispatchEvent` can see a different order than users.** If listener 2 depends on state that listener 1 updates in a `.then`, it works for users and fails in the test, or the reverse.
- **`await` inside a listener splits it.** Everything after the first `await` runs as a microtask. For a real click, that continuation runs before the next listener; for a scripted click, after the whole calling script.
- **`preventDefault()` after an `await` is too late in both cases.** The browser checks `defaultPrevented` when dispatch ends, and an `async` listener has already returned its promise by then. Decide about the default action synchronously, at the top of the listener.

```mermaid title="One user click as a task"
sequenceDiagram
  participant Q as Task queue
  participant M as Main thread
  participant MQ as Microtask queue
  Q->>M: click task
  M->>M: listener 1 runs
  M->>MQ: drain (stack empty)
  M->>M: listener 2 runs
  M->>MQ: drain (stack empty)
  M->>M: default action (follow link, toggle, submit)
  M->>M: later: rendering opportunity
```

## Default actions come after dispatch

A **default action** (the spec calls most of them activation behaviour) is what the browser does because of an event: follow a link, submit a form, toggle a checkbox, insert a typed character, scroll on wheel. Listeners run first, so they get a chance to call `preventDefault()`; then the browser checks the flag and acts or not ([[b3-event-preventdefault]]).

Checkboxes and radio buttons have a twist called **legacy pre-activation behaviour**. The checkbox is toggled *before* the click listeners run, so a listener sees the new value. If a listener cancels the event, the toggle is undone after dispatch. Only if the click was not cancelled are `input` and `change` fired.

```js title="checkbox-timing.js"
const box = document.createElement('input');
box.type = 'checkbox';
document.body.append(box);

box.addEventListener('click', (event) => {
  console.log('click listener sees checked =', box.checked);
  event.preventDefault();
});
box.addEventListener('change', () => console.log('change'));

box.click();
console.log('after dispatch checked =', box.checked);
```

```output
click listener sees checked = true
after dispatch checked = false
```

The listener saw `true` because the toggle happened first; cancelling reverted it, and `change` never fired. If you want to know the value the user ended up with, listen to `change`, not `click`.

## Event sequences in common interactions

Real interactions fire several events in a fixed order. The browser-only sequences below follow the UI Events, Pointer Events and HTML standards; they were not run here, and minor details (especially around touch and focus) have varied between browsers over the years. You can watch them on any page by logging every event type with a capturing listener on `window`, or with DevTools' `monitorEvents(element)` in Chrome.

### Mouse click

```output
pointerdown → mousedown → (focus moves) → pointerup → mouseup → click
```

The focus change is the default action of `mousedown`, so it sits between `mousedown` and `mouseup`. A second click within the system's double-click interval repeats the sequence and then adds `dblclick`. A right-click ends with `contextmenu` instead of `click` (on most platforms it fires on `mousedown` or `mouseup` depending on the OS). The `auxclick` event fires for non-primary buttons.

`click` only fires if `mousedown` and `mouseup` happened on the same element (or, more precisely, it is dispatched to their nearest common ancestor). Dragging a text selection from one paragraph into another fires a `click` on their shared container.

### Focus change

When focus moves from element A to element B, the order in all current browsers is:

```output
blur (A) → focusout (A) → focus (B) → focusin (B)
```

`blur` and `focus` do not bubble; `focusout` and `focusin` do, which is why delegation uses the latter ([[b3-focus-events]]). During `blur` and `focusout`, `document.activeElement` is already `body` (not yet B), but `event.relatedTarget` tells you where focus is going.

This order produces a famous bug. A search box shows a suggestion list and hides it on `blur`. The user clicks a suggestion. `mousedown` on the suggestion moves focus away from the input, so `blur` fires and hides the list — before `mouseup` and `click` reach the suggestion, which is no longer there. Fixes, from best to worst: handle the selection on `pointerdown`/`mousedown` instead of `click`; call `preventDefault()` on the list's `mousedown` so focus does not move; or check `event.relatedTarget` in the blur handler and keep the list open if focus is moving into it. Delaying the hide with `setTimeout` also works but is fragile.

### Touch tap

On a touchscreen, a tap fires pointer and touch events first, then emulated mouse events for compatibility, then `click`:

```output
pointerdown → touchstart → pointerup → touchend → mousemove → mousedown → mouseup → click
```

Calling `preventDefault()` on `touchstart` or `touchend` suppresses the emulated mouse events and the `click`. Mobile browsers used to delay `click` by about 300 ms to wait for a possible double-tap zoom; a page with `<meta name="viewport" content="width=device-width">` does not get that delay in current mobile browsers ([[b3-touch-events]]).

### Typing a character

For a printable key in a text field:

```output
keydown → beforeinput → input → keyup
```

`keydown` is where you can cancel the key (for shortcuts). `beforeinput` is cancelable and describes the edit about to happen; `input` fires after the value has changed. The old `keypress` event still fires for character keys between `keydown` and `beforeinput`, but it is deprecated — do not use it in new code. Holding a key repeats `keydown` (with `event.repeat === true`), `beforeinput` and `input`. With an Input Method Editor (for Chinese, Japanese and Korean input, for example) `compositionstart`/`compositionupdate`/`compositionend` surround the edits and `event.isComposing` is `true` on keyboard events during composition — check it before treating Enter as "submit" ([[b3-keyboard-events]]).

`change` on a text field is different from `input`: it fires when the user **commits** the value, which for text fields means when the field loses focus (or Enter in some cases) after a change. For checkboxes, radios, `<select>` and file inputs, `change` fires immediately after the selection.

### Pressing Enter in a form

Pressing Enter in a single-line text field triggers **implicit submission**. The browser fires a synthetic `click` on the form's first submit button (so the button's click listeners run), then validation, then `submit` on the form, then navigation — each step only if the previous one was not cancelled ([[b3-form-submission]]).

## Continuous events are tied to frames

Some events can occur far more often than the screen refreshes: `scroll`, `resize`, `mousemove`, `pointermove`, `touchmove`, `wheel`. Running listeners for each hardware sample would waste work no one sees.

For `scroll` and `resize`, the HTML standard puts the dispatch inside the **update the rendering** step of the event loop. Each frame, the browser runs, in order: resize steps (fire `resize` if the viewport changed), scroll steps (fire `scroll` for elements that scrolled since the last frame), media query and animation updates, then `requestAnimationFrame` callbacks, then style, layout and paint ([[b3-render-steps]], [[b3-raf]]). So at most one `scroll` event per scrolled element fires per frame, and it fires just before rAF callbacks.

For pointer and mouse movement, browsers **coalesce** samples: Chromium and Firefox deliver at most one `pointermove`/`mousemove` per frame and align it with the frame (often called rAF-aligned input). The skipped samples are not lost: `event.getCoalescedEvents()` returns them, which drawing apps use for smooth strokes. Discrete events like `pointerdown`, `keydown` and `click` are never coalesced and flush any pending moves first, so order is preserved.

Two practical consequences:

- Throttling a `scroll` listener with `requestAnimationFrame` gains little, since it already runs at most once a frame; what matters is keeping the listener cheap and avoiding forced layout in it ([[b3-layout-thrashing]]).
- `scroll` is asynchronous with respect to the scroll itself. In modern browsers scrolling is usually handled by the compositor thread, so the page has already moved when `scroll` fires; you cannot cancel a scroll from a `scroll` listener. To prevent scrolling you need a non-passive `wheel` or `touchmove` listener, which forces the compositor to wait for the main thread — that is exactly why such listeners default to `passive: true` on `window`, `document` and `body` ([[b3-event-listener-options]], [[b3-scroll-events]]).

## How the browser measures event timing

Because all event handling shares one thread with rendering, users feel the sum of three delays between their input and the next frame:

| Part | From | To | Caused by |
|---|---|---|---|
| Input delay | Input received (`startTime`) | First listener starts (`processingStart`) | Other tasks running on the main thread |
| Processing time | `processingStart` | Last listener ends (`processingEnd`) | Your listeners |
| Presentation delay | `processingEnd` | Next frame is presented | Style, layout, paint, compositing; work queued by listeners |

The **Event Timing API** exposes these numbers as `PerformanceEventTiming` entries. Each entry's `duration` covers the whole span from `startTime` to the next paint, rounded to 8 ms. By default only events taking at least 104 ms are reported; `durationThreshold` lowers that (minimum 16 ms). It is supported in Chromium-based browsers and Firefox; check before relying on it in Safari ([[b3-performance-observer]]).

```js title="event-timing.js"
const observer = new PerformanceObserver((list) => {
  for (const entry of list.getEntries()) {
    const inputDelay = entry.processingStart - entry.startTime;
    const processing = entry.processingEnd - entry.processingStart;
    console.log(entry.name, {
      inputDelay: Math.round(inputDelay),
      processing: Math.round(processing),
      total: entry.duration,
      target: entry.target?.tagName,
    });
  }
});
observer.observe({ type: 'event', durationThreshold: 16, buffered: true });
```

This is browser-only and was not run here. On a page where a click handler busy-waits for 200 ms, you would see a `pointerdown`, `pointerup` and `click` entry, with the `click` entry's `processing` near 200 and a `duration` slightly above it. Entries that belong to one user action share an `interactionId`; Interaction to Next Paint (**INP**) groups them by that id, takes the longest duration per interaction, and reports (roughly) the worst interaction on the page ([[b3-inp]]). A `first-input` entry type records the first interaction separately.

The fixes map to the three parts. Reduce **input delay** by breaking up long tasks so input can be handled sooner ([[b3-long-tasks-browser]], [[b3-scheduler-posttask]]). Reduce **processing time** by doing the minimum in the listener — update the visible state, then defer the rest. Reduce **presentation delay** by avoiding large DOM changes and forced layouts in the listener.

The "update first, defer the rest" pattern looks like this:

```js title="yield-after-feedback.js"
const btn = document.createElement('button');
btn.textContent = 'Save';
document.body.append(btn);

btn.addEventListener('click', () => {
  btn.textContent = 'Saving…'; // visible feedback in the next frame
  btn.disabled = true;

  // Let the browser paint the feedback before the heavy work starts.
  setTimeout(() => {
    expensiveWork();
    btn.textContent = 'Saved';
  }, 0);
});

function expensiveWork() {
  let total = 0;
  for (let i = 0; i < 5e7; i++) total += i;
  return total;
}
```

Because `setTimeout` schedules a new task, the browser has a rendering opportunity in between, so the click's next paint shows "Saving…" instead of waiting for the loop. A microtask (`Promise.resolve().then`) would **not** help: microtasks run before rendering, so the paint would still wait. Note that a zero-delay timeout is not guaranteed to come after a paint — the browser decides when to render — which is why `scheduler.yield()` (where supported) or `requestAnimationFrame` followed by `setTimeout` are sometimes used for stronger guarantees ([[b3-raf-vs-settimeout]]).

## In real systems

**Frameworks rely on these rules.** React 17+ attaches one listener per event type at the root container and then simulates capture and bubble through its component tree ([[b4-synthetic-events]]). React treats discrete events like `click` and `keydown` as urgent and processes their state updates synchronously before the browser paints, while continuous events like `mousemove` get a lower priority. Understanding the native order helps when a React handler and a native `document` listener disagree about who runs first: a native listener on `document` runs after React's root listener in the bubble phase, because the root container is below `document`.

**Testing libraries simulate sequences.** `fireEvent.click` in Testing Library dispatches a single `click`. `@testing-library/user-event` instead fires the full pointer, mouse, focus and click sequence, which is why it catches the blur-before-click bug and `fireEvent` does not ([[b4-user-event]]). Even so, both dispatch synchronously from script, so the microtask interleaving of a real click is not reproduced.

**Analytics and navigation.** A link-click tracker that sends a `fetch` in a `click` listener races with the navigation that follows the dispatch. `navigator.sendBeacon` or `fetch(..., { keepalive: true })` let the request survive the page unloading.

**Performance monitoring.** Real-user monitoring libraries such as web-vitals observe `event` entries to report INP along with the element and event type that caused it, so teams can find the specific slow handler.

## Trade-offs and alternatives

Listening to the right event is mostly a timing decision. `pointerdown` reacts earliest (good for drag starts and menus that must open fast) but fires even if the user then slides away and cancels; `click` waits until the gesture completes and also fires for keyboard activation (Enter or Space on a button), so it is the accessible default for actions. `input` reacts on every keystroke; `change` waits for commit, which is cheaper but too late for live validation. `keydown` is the only place to cancel a key; `beforeinput` is the better place to change what an edit does.

Dispatching events from script trades realism for control. It is synchronous, deterministic and easy to test, but it skips the task boundary, the microtask checkpoints between listeners, trusted-event privileges and the surrounding sequence of related events. When code must behave identically for users and scripts, avoid depending on microtasks between listeners and on `isTrusted`.

## Common mistakes

**Reading checkbox state in `click` and expecting the old value.** The toggle happens before listeners run. Use `change`, or remember that cancelling reverts the toggle afterwards.

**Calling `preventDefault()` after `await`.** The default action is decided when dispatch ends, and the part after `await` runs later. Cancel synchronously.

**Hiding a dropdown on `blur`, then wondering why item clicks are lost.** `blur` happens during `mousedown`, before `click`. Select on `pointerdown`, prevent focus loss on `mousedown`, or check `relatedTarget`.

**Setting `input.value` and expecting `input`/`change` listeners to run.** Programmatic changes fire no events. Dispatch `new Event('input', { bubbles: true })` yourself if other code needs it.

**Assuming `dispatchEvent` is asynchronous.** It returns only after all listeners have run, and an exception thrown in a listener is reported but does not propagate to the caller.

**Doing heavy work in a `scroll` or `pointermove` listener.** These run once per frame, inside the frame budget. Anything slow there drops frames directly ([[b3-frame-budget]]).

**Relying on "capture ignored at the target".** Modern browsers run capturing listeners first at the target too.

## Interview perspective

**"In what order do listeners run?"** Capture listeners from `window` down to the target's parent, then at the target capture listeners then bubble listeners, then bubble listeners back up to `window`; within one node and phase, in registration order. Strong candidates mention that the path is fixed at dispatch start and that listeners added during dispatch to the current node do not run.

**"Is `dispatchEvent` synchronous?"** Yes — listeners run before it returns, and it returns `false` if a cancelable event was cancelled. User events are asynchronous because they are queued as tasks.

**The microtask puzzle.** Two listeners that each queue a promise callback: real click prints L1, M1, L2, M2; `el.click()` prints L1, L2, then the microtasks after the calling script. The reason is the microtask checkpoint after a callback when the stack is empty. This is one of the most common senior frontend interview questions on the event loop ([[b3-interview-event-loop]]).

**"A click handler is slow. How do you find and fix it?"** Measure with the Event Timing API or the DevTools Performance panel, split the latency into input delay, processing and presentation delay, then fix the dominant part: break up long tasks, give immediate visual feedback and yield before heavy work, avoid layout thrashing.

**Follow-up: "Why does the `blur` handler fire before the `click`?"** Because focus moves as the default action of `mousedown`, and `click` only fires after `mouseup`.

## Practice

1. Add capturing and bubbling listeners for `click` to `window`, `document`, `body` and a nested button, registering the button's bubble listener before its capture listener. Predict the full order, then check it in the browser.
2. Reproduce the microtask puzzle in a page. Click the button with the mouse, then call `button.click()` from the console, and explain the two outputs.
3. Build a search box with a suggestion list that hides on blur. Reproduce the lost-click bug, then fix it two different ways.
4. Add a click handler that busy-waits 300 ms. Observe it with a `PerformanceObserver` for `event` entries, then change the handler to update the UI first and do the work after `setTimeout`, and compare `processing` and `duration`.
5. Log every `pointer*`, `mouse*`, `touch*` and `click` event on a phone or with DevTools touch emulation, and write down the tap sequence you see.

```quiz
Q: A button has two click listeners, each of which logs a message and then queues a promise callback that logs another message. A user clicks the button with the mouse. What is the order?
- [ ] L1, L2, M1, M2
- [x] L1, M1, L2, M2
- [ ] M1, M2, L1, L2
- [ ] L1, L2, then M1 and M2 in either order
> For a real click, the browser invokes each listener itself, so the JavaScript stack is empty when a listener returns and a microtask checkpoint runs then. `L1, L2, M1, M2` is what you get from `button.click()` in a script, where the calling script keeps the stack non-empty until it finishes.
```

```quiz
Q: A button has a bubble listener registered first and a capture listener registered second. In a current browser, which runs first when the button itself is clicked?
- [ ] The bubble listener, because it was registered first
- [x] The capture listener, because capturing listeners run first at the target
- [ ] It depends on whether the event bubbles
- [ ] Neither; capture listeners do not run on the target
> Since the 2021 DOM standard change (Chrome 89, and current Firefox and Safari), the target runs capturing listeners first, then non-capturing ones. The old rule of pure registration order at the target is what the first option describes.
```

```quiz
Q: A click listener on a checkbox logs `box.checked` and then calls `event.preventDefault()`. The checkbox started unchecked. What is logged, and what is the final state?
- [ ] Logs `false`; ends unchecked
- [x] Logs `true`; ends unchecked
- [ ] Logs `true`; ends checked
- [ ] Logs `false`; ends checked
> Checkboxes toggle before click listeners run (legacy pre-activation behaviour), so the listener sees `true`. Because the event was cancelled, the toggle is reverted after dispatch and `change` is not fired.
```

```quiz
Q: To make "Saving…" appear before a 500 ms computation in a click handler, which deferral works?
- [ ] `Promise.resolve().then(compute)`
- [ ] `queueMicrotask(compute)`
- [x] `setTimeout(compute, 0)`
- [ ] Calling `compute()` after setting the text, in the same listener
> Microtasks run before the browser gets a chance to render, so the paint would still wait for the computation. `setTimeout` schedules a new task, which gives the event loop a rendering opportunity in between (though the browser is not strictly obliged to render there).
```

## Quick revision {#quick-revision}

- User input → browser process → renderer queue → **task** on the main thread. It waits for the running task; the wait is **input delay**. `event.timeStamp` = when input arrived.
- Dispatch: fixed propagation path; capture (window → parent), target (capture listeners, then others), bubble (parent → window, only if `bubbles`). Registration order within node and phase.
- Listener list is snapshotted per node: added listeners skip this dispatch; removed ones do not run.
- `stopPropagation` finishes current node; `stopImmediatePropagation` stops now; neither cancels the default action.
- `dispatchEvent`, `el.click()`, `el.focus()`, `requestSubmit()` fire listeners **synchronously**. `input.value = x`, `checked = true`, `form.submit()` fire nothing.
- Microtask checkpoint after each callback when the stack is empty: real click → L1 M1 L2 M2; `el.click()` → L1 L2 … M1 M2.
- Default actions run after dispatch if not cancelled; decide `preventDefault()` before any `await`. Checkboxes toggle before click listeners and revert if cancelled.
- Click: pointerdown, mousedown, focus change, pointerup, mouseup, click (dblclick after second). Focus: blur, focusout, focus, focusin. Tap: pointer/touch events, then emulated mouse events, then click. Key: keydown, beforeinput, input, keyup. `change` fires on commit.
- `scroll`/`resize` fire in the rendering step, once per frame, before rAF. Moves are coalesced (`getCoalescedEvents()`).
- Event Timing API: `startTime`, `processingStart`, `processingEnd`, `duration` (to next paint, 8 ms rounding, default threshold 104 ms). INP uses it, grouped by `interactionId`.
- Give feedback, then yield with a task (`setTimeout`, `scheduler.yield()`), not a microtask.

## Key takeaways {#key-takeaways}

- A user event is a queued task; a dispatched event is a synchronous function call — most timing surprises come from mixing the two.
- Listener order is capture down, target (capture first), bubble up, with registration order inside each step and a snapshot of listeners per node.
- Microtasks run between listeners for real user events but not for scripted ones, because a checkpoint needs an empty stack.
- Default actions happen after all listeners, so cancellation must be synchronous; checkboxes are the notable exception that toggles first.
- Interactions are sequences of events with a fixed order, and many UI bugs (like blur before click) are ordering bugs.
- Continuous events are delivered once per frame, and interaction latency splits into input delay, processing time and presentation delay, which the Event Timing API measures.
