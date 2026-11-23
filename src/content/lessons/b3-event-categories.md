---
summary: Browsers fire dozens of event types, but they fall into a handful of families — mouse, keyboard, focus, form and input, touch and pointer, scroll, clipboard and drag. You will learn what each family is for, the order its events fire in, the properties that matter, and the accessibility and performance traps of each.
difficulty: intermediate
minutes: 60
objectives:
  - Classify common event types into families and choose the right event for a UI requirement
  - Predict the firing order of mouse, pointer, focus and form events for a user action
  - Read the key properties of each event family, such as key versus code, button versus buttons, and relatedTarget
  - Handle scroll, pointer and drag events efficiently and without blocking the main thread
  - Build interactions that work with keyboard, mouse, touch and assistive technology alike
---

## Introduction

The DOM defines one dispatch mechanism ([[b3-dom-events]]) and one base object ([[b3-event-object]]), but it fires many different *kinds* of events. A click, a key press, a field losing focus, a finger sliding across the screen, a paste and a file dropped onto the page are all events, yet each carries different information and fires in its own sequence.

Knowing the families matters for two reasons. First, choosing the right event is often the whole fix: listening for `change` instead of `input`, `pointerdown` instead of `mousedown`, `focusout` instead of `blur`, or `beforeinput` instead of `keydown` removes entire classes of bugs. Second, each family has its own traps — keyboard events that differ between layouts, focus events that do not bubble, scroll events that fire sixty times a second, drop zones that refuse drops until you cancel `dragover`.

Each event family has its own interface that extends `Event` with family-specific fields:

| Family | Interface | Typical events |
|---|---|---|
| Mouse | `MouseEvent` | `click`, `dblclick`, `mousedown`, `mouseup`, `mousemove`, `mouseover`, `mouseenter`, `contextmenu` |
| Keyboard | `KeyboardEvent` | `keydown`, `keyup` |
| Focus | `FocusEvent` | `focus`, `blur`, `focusin`, `focusout` |
| Form and input | `Event`, `InputEvent`, `SubmitEvent` | `input`, `beforeinput`, `change`, `submit`, `reset`, `invalid` |
| Touch and pointer | `TouchEvent`, `PointerEvent` | `touchstart`, `pointerdown`, `pointermove`, `pointerup`, `pointercancel` |
| Scroll and wheel | `Event`, `WheelEvent` | `scroll`, `scrollend`, `wheel` |
| Clipboard | `ClipboardEvent` | `copy`, `cut`, `paste` |
| Drag and drop | `DragEvent` | `dragstart`, `dragover`, `drop`, `dragend` |

Other families exist — page lifecycle (`load`, `DOMContentLoaded`, `visibilitychange`; see [[b3-page-load-events]]), media, animation and transition, storage, network — and they follow the same rules. This lesson covers the user-interaction families in depth.

Many examples here need a real page and a real user. Code blocks that print output were run with a DOM implementation; the ones that wait for real clicks, scrolls or drags describe browser behaviour from the specifications and were not run here.

## Before you start

- **Listeners and options**, including `passive` — [[b3-dom-events]].
- **`target`, `currentTarget`, `preventDefault()`** — [[b3-event-object]].
- **Bubbling and capture**, and which events do not bubble — [[b3-event-bubbling]].
- **Delegation** — [[b3-event-delegation]].

## The intuition

Think of the browser as an interpreter between the user's hardware and your page. A physical action produces a *raw* signal — a button press on a mouse, a key going down — and the browser translates it into several events at different levels of meaning. Pressing and releasing a mouse button gives low-level `pointerdown`/`mousedown` and `pointerup`/`mouseup`, plus the higher-level `click`. Typing "é" on a keyboard gives low-level `keydown`/`keyup` for each physical key, plus the higher-level `beforeinput` and `input` describing the text that actually changed.

A good rule follows from this: **listen at the highest level that expresses what you care about.** If you care that a button was activated, listen for `click` — it also fires for Enter and Space on a focused button and for assistive technologies. If you care that text changed, listen for `input` — it also covers paste, autocomplete, dictation and IME composition. Drop to low-level events only when you need what they uniquely offer, such as the exact key or pointer position.

## Mouse Events {#b3-mouse-events}

**Mouse events** are the `MouseEvent`-based events the browser fires for a mouse or other pointing device: pressing and releasing buttons, clicking, moving, and entering or leaving elements. They are the oldest interaction events on the web, and on touch screens browsers also generate *compatibility* mouse events after a tap so that mouse-only pages keep working.

### The click sequence

A single left-button press and release over an element fires, in order:

1. `pointerdown`, then `mousedown`
2. (focus moves to the element if it is focusable — `focus` and `focusin`)
3. `pointerup`, then `mouseup`
4. `click`

A second quick press adds another `mousedown`, `mouseup`, `click`, then `dblclick`. A right-button press fires `mousedown`, `mouseup` and `contextmenu` (whose default action opens the context menu), and `auxclick` for non-primary buttons. `click` fires only if the press and release happen on the same element (or within it); press on one button and release on another, and neither gets a `click`.

`click` is special: it is the **activation** event. It also fires when a focused button is activated with Enter or Space, when a `<label>` is clicked (the associated input receives a click too), and when assistive technology activates an element. That is why `click` is the right event for "the user activated this", and `mousedown` is not.

### Properties that matter

| Property | Meaning |
|---|---|
| `button` | Which button changed state for this event: `0` primary (usually left), `1` middle, `2` secondary (usually right) |
| `buttons` | Bitmask of buttons held *now*: `1` primary, `2` secondary, `4` middle; useful in `mousemove` |
| `clientX`, `clientY` | Position relative to the viewport |
| `pageX`, `pageY` | Position relative to the whole document (includes scroll) |
| `offsetX`, `offsetY` | Position relative to the target's padding edge |
| `screenX`, `screenY` | Position relative to the screen |
| `altKey`, `ctrlKey`, `metaKey`, `shiftKey` | Modifier keys held during the event |
| `detail` | Click count for `click`/`mousedown`/`mouseup` (`2` on the second click of a double click) |
| `relatedTarget` | For `mouseover`/`mouseout`/`mouseenter`/`mouseleave`: the element the pointer came from or went to |

`button` and `buttons` use different numbering for middle and right — a frequent source of bugs. Use `button` in `mousedown`/`mouseup`, and `buttons` when you need to know what is held during a move.

### over/out versus enter/leave

`mouseover` and `mouseout` **bubble** and fire every time the pointer crosses into or out of *any* element, including children. Moving from a card to a button inside it fires `mouseout` on the card and `mouseover` on the button, which bubbles back to the card — confusing if you wanted "pointer is over the card". `mouseenter` and `mouseleave` **do not bubble** and fire only when the pointer enters or leaves the element's whole area, ignoring moves between its children. For hover effects on one element, use `mouseenter`/`mouseleave` (or CSS `:hover`). For delegated hover handling on a container, use `mouseover`/`mouseout` and compare `relatedTarget`.

```js title="click-logger.js"
document.body.innerHTML = '<button id="b">Press me</button><pre id="log"></pre>';
const log = document.querySelector('#log');
const types = ['pointerdown', 'mousedown', 'pointerup', 'mouseup', 'click', 'dblclick',
  'contextmenu'];
for (const type of types) {
  document.querySelector('#b').addEventListener(type, (e) => {
    log.textContent += `${type} button=${e.button} detail=${e.detail}\n`;
  });
}
```

Run this in the preview and click, double-click and right-click the button. A double click logs two full sequences, with `detail=1` then `detail=2`, followed by `dblclick`. (This needs a real pointer, so no output is shown here.)

> [!TIP] Do not use `click` on a `<div>`
> A `<div>` with a click handler cannot be focused or activated from the keyboard, and screen readers do not announce it as a button. Use a `<button>`; it brings focusability, Enter/Space activation and the right role for free ([[b3-a11y-roles]]).

`mousemove` fires many times per second while the pointer moves. If the handler does layout reads or DOM writes, batch the work into `requestAnimationFrame` (see the scroll section below).

## Keyboard Events {#b3-keyboard-events}

**Keyboard events** are `keydown` and `keyup`, which the browser fires on the focused element (or `document.body` if nothing is focused) when a physical key is pressed and released. They tell you *which key* was involved, which modifiers were held, and whether the key is auto-repeating. The old `keypress` event is deprecated and should not be used.

### `key` versus `code`

The two most important properties answer different questions:

- **`key`** — the *meaning* of the key under the current keyboard layout and modifiers: `"a"`, `"A"`, `"Enter"`, `"ArrowLeft"`, `"é"`, `" "` for Space.
- **`code`** — the *physical position* of the key, named after a US QWERTY layout, ignoring layout and modifiers: `"KeyA"`, `"Enter"`, `"ArrowLeft"`, `"Space"`.

On a German keyboard, the key in the QWERTY "Y" position types "z", so `key` is `"z"` and `code` is `"KeyY"`. Use `key` for shortcuts that refer to letters ("Ctrl+Z to undo" should work on every layout) and for named keys like `Escape` and `Enter`. Use `code` when position matters more than letter, such as WASD movement in a game.

```js title="keydown.js"
document.body.innerHTML = '<input id="q">';
const q = document.querySelector('#q');
q.addEventListener('keydown', (e) => {
  console.log(`key=${e.key} code=${e.code} shift=${e.shiftKey} repeat=${e.repeat}`);
  if (e.key === 'Enter' && !e.isComposing) console.log('submit search');
});
q.dispatchEvent(new KeyboardEvent('keydown', { key: 'A', code: 'KeyA', shiftKey: true }));
q.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter', code: 'Enter' }));
q.dispatchEvent(new KeyboardEvent('keydown', { key: 'z', code: 'KeyY', repeat: true }));
```

```output
key=A code=KeyA shift=true repeat=false
key=Enter code=Enter shift=false repeat=false
submit search
key=z code=KeyY shift=false repeat=true
```

The third event imitates a held "z" key on a German layout: the physical `code` is `KeyY`, and `repeat: true` marks auto-repeat. Holding a key fires `keydown` repeatedly with `repeat` set; ignore repeats for actions that should happen once per press.

### Composition and `isComposing`

Users typing Chinese, Japanese or Korean use an **Input Method Editor (IME)**: several key presses build up a candidate, and Enter *confirms the candidate* rather than submitting. During that time `keydown` events have `isComposing: true` (and some browsers report `key` as `"Process"`). A search box that submits on every Enter would submit half-typed words. Checking `!e.isComposing`, as above, fixes it. For text changes, prefer `beforeinput`/`input` (next sections), which handle IME correctly.

### Default actions and shortcuts

`keydown` is cancelable: `preventDefault()` stops the character being inserted, Space from scrolling, or Tab from moving focus. Use this sparingly and only on the element that owns the shortcut. Some combinations are reserved by the browser or operating system (such as Ctrl+W or Cmd+Q) and cannot be intercepted. Global shortcuts are usually a `keydown` listener on `document`, ignoring events whose target is an editable field so typing is not hijacked. Arrow-key navigation inside menus and grids is covered in [[b3-keyboard-navigation]].

## Focus Events {#b3-focus-events}

**Focus events** tell you when an element gains or loses keyboard focus — the state that decides which element receives key presses. Focus moves when the user clicks a focusable element, presses Tab, or when code calls `element.focus()`. There are four events, in two pairs that differ only in whether they bubble:

| Event | Fires on | Bubbles |
|---|---|---|
| `focus` | Element gaining focus | No |
| `blur` | Element losing focus | No |
| `focusin` | Element gaining focus | Yes |
| `focusout` | Element losing focus | Yes |

All four are `FocusEvent`s with a **`relatedTarget`**: for `blur`/`focusout`, the element *receiving* focus; for `focus`/`focusin`, the element *losing* it; `null` when focus comes from or goes to outside the page.

When focus moves from one input to another, the order (per the UI Events specification, followed by current browsers) is:

```js title="focus-order.js"
document.body.innerHTML = '<input id="a"><input id="b">';
const [a, b] = document.querySelectorAll('input');
for (const type of ['focus', 'blur', 'focusin', 'focusout']) {
  document.addEventListener(type, (e) => {
    const other = e.relatedTarget ? e.relatedTarget.id : 'null';
    console.log(type.padEnd(8), 'on', e.target.id, 'relatedTarget:', other);
  }, true);
}
a.focus();
console.log('--- move to b');
b.focus();
```

```output
focus    on a relatedTarget: null
focusin  on a relatedTarget: null
--- move to b
blur     on a relatedTarget: b
focusout on a relatedTarget: b
focus    on b relatedTarget: a
focusin  on b relatedTarget: a
```

The listeners are on `document` with `capture: true`, which is why even the non-bubbling `focus` and `blur` reach it ([[b3-event-capturing]]).

### Using `focusout` and `relatedTarget`

A classic problem: close a dropdown when focus leaves it, but not when focus moves between items *inside* it. Listen for `focusout` on the dropdown container (it bubbles from every item) and check whether the new focus target is still inside:

```js title="focus-within.js"
document.body.innerHTML = `
  <div id="menu"><button id="one">One</button><button id="two">Two</button></div>
  <button id="outside">Outside</button>`;
const menu = document.querySelector('#menu');
menu.addEventListener('focusout', (e) => {
  if (!menu.contains(e.relatedTarget)) console.log('focus left the menu: close it');
});
document.querySelector('#one').focus();
document.querySelector('#two').focus();     // moves within the menu
document.querySelector('#outside').focus(); // leaves the menu
```

```output
focus left the menu: close it
```

`menu.contains(null)` is `false`, so switching to another browser tab (which gives `relatedTarget: null`) also closes the menu. For styling, CSS `:focus-within` does the same job without JavaScript.

Focus events are not cancelable: `preventDefault()` in `focus` or `blur` does not stop focus moving. To keep a click from stealing focus, cancel `mousedown`/`pointerdown` instead. Managing focus for dialogs and route changes is covered in [[b3-focus-management]] and [[b3-focus-trap]], and the `:focus-visible` indicator in [[b3-focus-visible]].

## Form & Input Events {#b3-form-events}

**Form and input events** report changes to form controls and the lifecycle of a form: text being edited, a value being committed, a form being submitted, reset or found invalid. They are the right way to react to user data entry, because they fire for *every* way a value changes — typing, pasting, dragging text in, autocomplete, dictation, IME — not only for key presses.

| Event | When it fires | Cancelable |
|---|---|---|
| `beforeinput` | Just before an editable value changes; `inputType` and `data` describe the edit | Mostly yes |
| `input` | After the value of an `<input>`, `<textarea>`, `<select>` or `contenteditable` changes | No |
| `change` | When a change is *committed*: text fields on blur or Enter; checkboxes, radios, selects and file inputs immediately | No |
| `submit` | On the `<form>` when it is submitted by a submit button, Enter in a field, or `requestSubmit()` | Yes |
| `reset` | On the `<form>` when it is reset | Yes |
| `invalid` | On each control that fails constraint validation during submission or `checkValidity()` | Yes (hides the browser's message) |

### `input` versus `change`

`input` fires on every edit; `change` fires once when the user is done. Use `input` for live feedback — character counters, search-as-you-type (debounced; see [[b1-debounce]]) — and `change` for "save when committed".

```js title="input-change-submit.js"
document.body.innerHTML = `
  <form id="f"><input name="city" required><button>Go</button></form>`;
const form = document.querySelector('#f');
const city = form.elements.city;
city.addEventListener('input', () => console.log('input:', city.value));
city.addEventListener('change', () => console.log('change:', city.value));
city.addEventListener('invalid', () => console.log('invalid: field is empty'));
form.addEventListener('submit', (e) => { e.preventDefault(); console.log('submit'); });

form.requestSubmit();            // empty required field
for (const ch of 'Oslo') {       // simulate typing
  city.value += ch;
  city.dispatchEvent(new Event('input', { bubbles: true }));
}
city.dispatchEvent(new Event('change', { bubbles: true })); // on blur / Enter
form.requestSubmit();
```

```output
invalid: field is empty
input: O
input: Os
input: Osl
input: Oslo
change: Oslo
submit
```

Several facts show up here. `requestSubmit()` runs constraint validation, so the first attempt fires `invalid` on the empty `required` field and no `submit` at all. The script dispatches `input` and `change` by hand, because setting `.value` from code **does not fire any events** — only user edits do. That is a common surprise when integrating with other libraries: if code changes a field, it must dispatch `input` itself for listeners to notice. Finally, `submit` fires on the **form**, not on the button; always listen there, because Enter in a text field also submits.

### `beforeinput`

`beforeinput` fires before the browser changes the value and carries **`inputType`** (`"insertText"`, `"deleteContentBackward"`, `"insertFromPaste"`, `"historyUndo"` and others) and **`data`**. Cancelling it blocks the edit. It is the modern replacement for filtering `keydown` events, because it describes the actual edit regardless of how it was produced and works with IME. Rich-text editors are built on it. A small caveat: edits that are part of an IME composition cannot be cancelled.

`input` and `change` bubble, so one listener on the `<form>` can watch every field ([[b3-event-delegation]]). `submit` bubbles too in modern browsers. Full form handling — `FormData`, validation and submission with `fetch` — is in [[b3-forms-browser]], [[b3-form-validation]] and [[b3-form-submission]].

## Touch & Pointer Events {#b3-touch-events}

**Touch events** (`touchstart`, `touchmove`, `touchend`, `touchcancel`) are the original API for fingers on touch screens, introduced with mobile Safari. **Pointer events** (`pointerdown`, `pointermove`, `pointerup`, `pointercancel`, `pointerover`, `pointerenter`, `pointerout`, `pointerleave`, plus `gotpointercapture` and `lostpointercapture`) are the newer, unified API: one set of events for mouse, pen and touch. All modern browsers support pointer events (Safari since version 13), so they are the recommended choice for new code.

### Why pointer events

With separate mouse and touch APIs, a drawing app needs two code paths, and touch events model several fingers as a list (`event.touches`) inside one event. A `PointerEvent` extends `MouseEvent` — so `clientX`, `button` and friends still work — and adds:

| Property | Meaning |
|---|---|
| `pointerId` | Unique id for this pointer while it is active (each finger gets its own) |
| `pointerType` | `"mouse"`, `"pen"` or `"touch"` |
| `isPrimary` | Whether this is the main pointer of its type (the first finger) |
| `pressure`, `tiltX`, `tiltY`, `width`, `height` | Pen pressure and tilt; contact size for touch |

Each finger is a separate stream of events with its own `pointerId`, which is simpler than diffing touch lists.

### Pointer capture

Dragging a slider thumb has a classic bug: move the pointer quickly and it leaves the thumb, so `pointermove` events go to some other element and the drag stops. **Pointer capture** fixes this: after `element.setPointerCapture(event.pointerId)`, all events for that pointer are sent to the element until the pointer is released.

```js title="drag-slider.js"
document.body.innerHTML = `
  <div id="track" style="position:relative;width:300px;height:8px;background:#ccc;margin:40px">
    <div id="thumb" style="position:absolute;top:-8px;width:24px;height:24px;
      border-radius:50%;background:#36c;touch-action:none"></div>
  </div><output id="value">0</output>`;
const track = document.querySelector('#track');
const thumb = document.querySelector('#thumb');
const value = document.querySelector('#value');

thumb.addEventListener('pointerdown', (e) => {
  thumb.setPointerCapture(e.pointerId); // keep receiving moves outside the thumb
});
thumb.addEventListener('pointermove', (e) => {
  if (!thumb.hasPointerCapture(e.pointerId)) return; // not dragging
  const rect = track.getBoundingClientRect();
  const x = Math.min(Math.max(e.clientX - rect.left, 0), rect.width);
  thumb.style.left = `${x - 12}px`;
  value.textContent = String(Math.round((x / rect.width) * 100));
});
```

Try it in the preview with a mouse or a touch screen. Capture is released automatically on `pointerup` and `pointercancel`. The CSS `touch-action: none` on the thumb tells the browser not to treat touches on it as scrolling or zooming; without it, a touch drag on a phone would scroll the page and the browser would fire `pointercancel`.

### `pointercancel` and `touch-action`

The browser fires **`pointercancel`** when it takes over a pointer — usually because the touch turned into a scroll or pinch-zoom. Always handle it like `pointerup`, or a drag will stay "stuck". The CSS **`touch-action`** property is how you tell the browser in advance which gestures it may handle (`pan-y` allows vertical scrolling only, `none` disables all), and it is far better than calling `preventDefault()` in touch listeners, because it does not need to wait for JavaScript.

### When touch events still matter

Touch events are still fired (on touch devices) and remain useful for multi-finger gestures written against existing libraries. Remember from [[b3-event-listener-options]] that `touchstart` and `touchmove` listeners on `window`, `document` and `body` are passive by default. On touch devices the browser also fires compatibility mouse events (`mousedown`, `mouseup`, `click`) after a tap; calling `preventDefault()` on `pointerdown` does not suppress `click`, but cancelling `touchstart` or `touchend` does suppress the compatibility mouse events.

## Scroll Events {#b3-scroll-events}

The **`scroll` event** fires on an element (or on `document`, reaching `window`) after its scroll position has changed. It is a notification after the fact, so it is **not cancelable** — by the time it fires, the content has already moved. Scroll on an element does not bubble; scroll on the document bubbles to `window`. The **`scrollend`** event fires once scrolling, including smooth scrolling and momentum, has finished (Chrome 114 and Firefox 109; check support before relying on it in Safari). The **`wheel`** event, by contrast, fires when the user turns a mouse wheel or swipes a trackpad, *before* any scrolling happens, and is cancelable.

### Frequency and performance

Browsers fire `scroll` at most once per animation frame (about 60 times a second on a 60 Hz display), synchronised with rendering. A handler that reads layout (`getBoundingClientRect`, `offsetTop`) and then writes styles can force a layout on every frame and make scrolling janky ([[b3-event-loop-rendering-sync]]). Keep scroll handlers small, read first and write later, and coalesce work into `requestAnimationFrame`:

```js title="scroll-progress.js"
document.body.innerHTML = `
  <div id="bar" style="position:fixed;top:0;left:0;height:4px;background:#36c"></div>
  <div style="height:3000px"></div>`;
const bar = document.querySelector('#bar');
let scheduled = false;

window.addEventListener('scroll', () => {
  if (scheduled) return;          // one update per frame is enough
  scheduled = true;
  requestAnimationFrame(() => {
    scheduled = false;
    const max = document.documentElement.scrollHeight - window.innerHeight;
    bar.style.width = `${(window.scrollY / max) * 100}%`;
  });
}, { passive: true });
```

Scroll the preview to see the progress bar grow. `passive: true` documents that the listener will not cancel anything; `scroll` cannot be cancelled anyway, but for `wheel`, `touchstart` and `touchmove` passivity directly affects how smooth scrolling is.

### Better tools than `scroll`

Most "do something when the user scrolls" requirements are really about *visibility*: lazy-load images when they approach the viewport, animate sections as they appear, load more items at the end of a list, highlight the current section in a table of contents. **`IntersectionObserver`** handles all of these without running JavaScript on every scroll frame ([[b3-intersection-observer]]). CSS `position: sticky` replaces "sticky header" scripts, and CSS scroll-driven animations (Chrome 115+) replace many scroll-linked effects. Reach for `scroll` itself when you need the exact position continuously, and `scrollend` when you need to act once after scrolling stops (for example, saving the reading position).

## Clipboard Events {#b3-clipboard-events}

**Clipboard events** — `copy`, `cut` and `paste` — fire when the user copies, cuts or pastes, whether by keyboard shortcut or menu. They are `ClipboardEvent`s with a **`clipboardData`** property, a `DataTransfer` object that lets you read what is being pasted or replace what is being copied. They bubble and are cancelable, and they fire on the focused element (or the element containing the selection).

Reading a paste:

```js title="paste.js"
document.body.innerHTML = '<textarea id="t" placeholder="Paste here"></textarea>';
document.querySelector('#t').addEventListener('paste', (e) => {
  const text = e.clipboardData.getData('text/plain');
  const files = [...e.clipboardData.files];
  console.log('pasted text:', text, 'files:', files.map((f) => f.name));
});
```

Paste into the textarea in the preview to see it log. `getData('text/plain')` returns the plain-text version; `'text/html'` returns rich content if the source provided it, and `files` lists pasted images or files (for example, a screenshot pasted into a chat app). Calling `e.preventDefault()` stops the browser inserting the content, so you can insert a cleaned version yourself — common in editors that strip formatting from pasted HTML.

Changing what is copied: in a `copy` listener, call `e.clipboardData.setData('text/plain', value)` and then `e.preventDefault()`; without `preventDefault()`, the browser overwrites your data with the selection. A code-viewer might use this to strip line numbers from copied code.

For security, `clipboardData` is only readable inside the event handler during a real user-initiated paste; you cannot read the clipboard whenever you like through these events. The asynchronous **Clipboard API** (`navigator.clipboard.writeText()` and `readText()`) is the separate, promise-based way to copy from a button click; writing requires a secure context and a user gesture, and reading prompts for permission in some browsers.

## Drag Events {#b3-drag-events}

**Drag events** are the HTML Drag and Drop API: `DragEvent`s fired when the user drags an element or selection within the page, or drags files from the operating system into the page. They carry a **`dataTransfer`** object that holds the dragged data and controls the drop effect. More detail and a full sortable-list example are in [[b3-drag-events-detail]].

Events fire on two sides:

| On the dragged element (source) | On the element under the pointer (target) |
|---|---|
| `dragstart` — drag begins; set data here | `dragenter` — pointer enters a possible drop zone |
| `drag` — repeatedly while dragging | `dragover` — repeatedly while over it (every few hundred ms, and on movement) |
| `dragend` — drag finished, dropped or cancelled | `dragleave` — pointer leaves the zone |
| | `drop` — user releases over a zone that accepted the drop |

To make an element draggable, set `draggable="true"` (links, images and text selections are draggable by default).

### The rule everyone trips on

By default, elements **refuse drops**. The browser treats the `dragover` default action as "not a drop target", so **`drop` never fires unless you call `preventDefault()` in `dragover`** (and, for older browsers, `dragenter`). This is the single most common drag-and-drop bug.

```js title="drop-zone.js"
document.body.innerHTML = `
  <p id="card" draggable="true" style="padding:8px;border:1px solid">Drag me</p>
  <div id="zone" style="height:100px;border:2px dashed;margin-top:16px">Drop here</div>`;
const card = document.querySelector('#card');
const zone = document.querySelector('#zone');

card.addEventListener('dragstart', (e) => {
  e.dataTransfer.setData('text/plain', 'card-42');
  e.dataTransfer.effectAllowed = 'move';
});
zone.addEventListener('dragover', (e) => {
  e.preventDefault();              // accept drops; without this, no drop event fires
  e.dataTransfer.dropEffect = 'move';
});
zone.addEventListener('drop', (e) => {
  e.preventDefault();              // stop the browser opening dropped files or links
  const id = e.dataTransfer.getData('text/plain');
  const files = [...e.dataTransfer.files].map((f) => f.name);
  zone.textContent = `Dropped ${id || files.join(', ')}`;
});
```

Drag the card onto the zone in the preview, or drag a file from your desktop. Data is only readable in `drop` (during `dragover` you can see the `types` but not the values — a deliberate privacy rule). Cancelling `drop` stops the browser's default of navigating to a dropped file or link.

### Limits

The HTML drag-and-drop API does not work with touch on most mobile browsers in the same way, gives limited control over the drag image, and fires `dragleave` when moving between child elements of a zone (use a counter or `relatedTarget` to avoid flicker). For sortable lists, kanban boards and sliders that must work on phones, many libraries build drag interactions from **pointer events** with pointer capture instead, and keep the HTML API for file drops from the desktop.

## How it works internally

Every family follows the same pipeline. The operating system delivers raw input to the browser process; the browser hit-tests to find the target (for pointer input) or uses the focused element (for keyboard input); it creates the appropriate event object and queues a task on the main thread; the DOM dispatch algorithm runs capture, target and bubble listeners; finally the browser performs the default action unless it was cancelled — moving focus, inserting text, scrolling, submitting, starting a drag, inserting pasted content.

Two cross-cutting rules come from that pipeline. **High-frequency events** (`pointermove`, `mousemove`, `touchmove`, `wheel`, `scroll`) are coalesced and aligned to animation frames by modern browsers, so you receive at most one per frame for continuous input; `PointerEvent.getCoalescedEvents()` returns the in-between samples for drawing apps. **Scroll-related input** can be handled on the compositor thread without waiting for the main thread, but only when no non-passive listener might cancel it — hence `passive` and `touch-action` ([[b3-compositor-thread]]).

## In real systems

**Design systems** build buttons, menus and comboboxes on `click`, `keydown` and `focusout`, with arrow-key handling and focus management so components work without a mouse.

**Editors** (code editors, rich-text editors, spreadsheets) build on `beforeinput`, composition events, clipboard events and pointer capture.

**Maps, canvases and games** use pointer events with `touch-action: none`, pointer capture, `getCoalescedEvents()` and `requestAnimationFrame`.

**Analytics** listens in the capture phase on `document` for `click`, `submit` and `visibilitychange`, and measures responsiveness through the Event Timing API that underlies the Interaction to Next Paint (INP) metric.

## Trade-offs and alternatives

| Need | Prefer | Rather than |
|---|---|---|
| User activated a control | `click` on a `<button>` | `mousedown`, `touchend`, `click` on a `<div>` |
| Text changed | `input` / `beforeinput` | `keydown`, `keyup` |
| Value committed | `change` | `blur` |
| Form sent | `submit` on the form | `click` on the submit button |
| Focus left a widget | `focusout` + `relatedTarget` | `blur` on each child |
| Drag, draw, swipe | Pointer events + `setPointerCapture` | Separate mouse and touch code |
| Element became visible | `IntersectionObserver` | `scroll` + `getBoundingClientRect` |
| Copy from a button | `navigator.clipboard.writeText` | `document.execCommand('copy')` (deprecated) |

## Common mistakes

**Handling text with `keydown`.** It misses paste, autocomplete, dictation and IME. Use `input` or `beforeinput`.

**Comparing `keyCode` or `which`.** Both are deprecated and inconsistent; use `key` or `code`.

**Submitting on Enter during IME composition.** Check `event.isComposing`.

**Listening for `focus`/`blur` on a container.** They do not bubble. Use `focusin`/`focusout`.

**Expecting `input` when code sets `.value`.** Programmatic changes fire nothing; dispatch the event yourself.

**Listening for `click` on the submit button.** Enter in a field submits without clicking it. Listen for `submit` on the form.

**Forgetting `pointercancel` or `touch-action`.** Drags get stuck or the page scrolls instead.

**Drop zone that never receives `drop`.** Call `preventDefault()` in `dragover`.

**Heavy work in `scroll` or `mousemove`.** Throttle with `requestAnimationFrame`, or use an observer.

## Interview perspective

**"`input` vs `change`?"** `input` on every edit, `change` on commit; checkboxes and selects fire `change` immediately.

**"`key` vs `code`?"** Meaning under the layout versus physical position; pick per use case, and mention IME and `isComposing`.

**"`mouseenter` vs `mouseover`?"** Non-bubbling and whole-element versus bubbling and per-child; which to use for delegation.

**"Why use pointer events?"** One model for mouse, pen and touch, per-pointer ids, pointer capture; pair with `touch-action`.

**"Why doesn't my drop handler fire?"** `dragover` must be cancelled.

**"How would you implement scroll-based lazy loading?"** Explain why `IntersectionObserver` beats a scroll listener, then show a `requestAnimationFrame`-throttled fallback.

## Practice

1. Log every event fired on a `<button>` for a mouse click, a keyboard activation (Tab to it, press Space) and a touch tap in device emulation. Compare the three sequences.
2. Build an accessible menu button: `click` toggles the menu, arrow keys move focus between items, Escape closes and returns focus, and `focusout` closes it when focus leaves.
3. Write a character counter for a `<textarea>` with `input`, then try paste, undo and drag-and-drop text, and confirm the counter stays right.
4. Build a sortable list twice — once with the HTML drag-and-drop API and once with pointer events and pointer capture — and test both on a phone emulator.

```quiz
Q: A search box submits when `keydown` reports `Enter`. Japanese users report searches firing on half-typed words. What is the fix?
- [ ] Use `keyup` instead of `keydown`
- [x] Ignore the Enter when `event.isComposing` is true, because it is confirming an IME candidate
- [ ] Compare `event.code === 'Enter'` instead of `event.key`
- [ ] Add `passive: true` to the listener
> During IME composition, Enter confirms the candidate text. `isComposing` is true for those key events, so skipping them leaves only the Enter that should submit.
```

```quiz
Q: Which listener on a dropdown container reliably detects that focus has moved outside the whole dropdown?
- [ ] `blur`, because it fires when any child loses focus
- [ ] `mouseleave`, because it fires when the pointer leaves
- [x] `focusout`, checking `!container.contains(event.relatedTarget)`
- [ ] `change`, because focus changes count as changes
> `focusout` bubbles from every child and its `relatedTarget` is the element receiving focus. If that element is outside the container (or `null`), focus has left. `blur` does not bubble, and `mouseleave` ignores keyboard users.
```

```quiz
Q: A drop zone's `drop` listener never runs. What is the most likely cause?
- [ ] The dragged element lacks an `id`
- [x] The zone's `dragover` listener does not call `preventDefault()`
- [ ] `drop` only fires for files from the desktop
- [ ] `drop` must be registered in the capture phase
> The default action of `dragover` is to reject the drop. Cancelling it marks the element as a valid drop target; only then does `drop` fire.
```

## Quick revision {#quick-revision}

- Listen at the highest level that expresses intent: `click` for activation, `input` for text, `submit` for forms.
- Mouse: `pointerdown → mousedown → (focus) → pointerup → mouseup → click`; `dblclick` after the second click. `button` (what changed) vs `buttons` (bitmask held). `mouseenter`/`leave` don't bubble; `mouseover`/`out` do.
- Keyboard: `keydown`/`keyup` only (`keypress` deprecated). `key` = meaning, `code` = physical key. `repeat` for auto-repeat; check `isComposing` for IME.
- Focus: `focus`/`blur` don't bubble; `focusin`/`focusout` do. Order: `blur, focusout, focus, focusin`. `relatedTarget` = the other element. Not cancelable.
- Form: `beforeinput` (cancelable, `inputType`) → `input` (every edit) → `change` (commit). `submit` on the form; `invalid` on failing fields. Setting `.value` fires nothing.
- Pointer: one API for mouse, pen, touch; `pointerId`, `pointerType`; `setPointerCapture` for drags; handle `pointercancel`; set `touch-action`.
- Scroll: not cancelable, at most once per frame; throttle with rAF; `scrollend` when done; prefer `IntersectionObserver`. `wheel` fires before scrolling and is cancelable.
- Clipboard: `copy`/`cut`/`paste` with `clipboardData`; `setData` + `preventDefault()` to change copied content; async `navigator.clipboard` for buttons.
- Drag: `dragstart` sets `dataTransfer`; target must `preventDefault()` in `dragover`; read data in `drop`.

## Key takeaways {#key-takeaways}

- Events come in families, each with its own interface, firing order and defaults; choosing the right event avoids most bugs.
- High-level events (`click`, `input`, `submit`, `change`) cover keyboard, mouse, touch and assistive technology at once.
- Bubbling differences matter: use `focusin`/`focusout` and `mouseover`/`mouseout` when listening on containers.
- Pointer events with pointer capture and `touch-action` are the modern way to build drags and gestures.
- High-frequency events must stay cheap; observers and CSS often replace them entirely.
