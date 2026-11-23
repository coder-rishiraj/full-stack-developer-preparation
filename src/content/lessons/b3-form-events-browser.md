---
summary: Forms tell your code what the user is doing through a handful of events — input, change, submit, reset and a few helpers. You will learn exactly when each one fires, which ones bubble or can be cancelled, and how to pick the right one for live validation, saving and submission.
difficulty: intermediate
minutes: 40
objectives:
  - Explain the difference between input and change for text fields, checkboxes, selects and files
  - Handle submission with the submit event, preventDefault and SubmitEvent.submitter
  - Predict which events fire when values are changed by script, by reset() or by autofill
  - Use event delegation on a form, accounting for events that do not bubble
  - Choose between input, change, beforeinput and composition events for a given feature
---

## Introduction

A form is interactive in two directions. The user changes values, and your code wants to react: show a character count, validate an email as it is typed, save a draft, enable a button, or send the data when the user is done. The browser reports all of this through **form events**. Four are central — `input`, `change`, `submit` and `reset` — and a few more (`beforeinput`, `invalid`, `formdata`, focus and composition events) fill the gaps.

Each event answers a different question. `input` says "the value just changed". `change` says "the user has committed to a new value". `submit` says "the user wants to send this form". `reset` says "the form is going back to its initial state". Picking the wrong one causes real bugs: validation messages that appear while the user is still typing, drafts saved on every keystroke, analytics that miss submissions, or a filter that fires a network request for each letter.

This lesson explains when each event fires, its propagation and cancellation rules, and the cases where *no* event fires — which surprise people more than anything else. It builds on the event model from [[b3-dom-events]] and [[b3-event-bubbling]], and on how forms submit from [[b3-forms-browser]].

## Before you start

- **DOM events** — `addEventListener`, `event.target`, `preventDefault()`. See [[b3-dom-events]] and [[b3-event-object]].
- **Bubbling and delegation** — one listener on an ancestor handling events from many children. See [[b3-event-bubbling]] and [[b3-event-delegation]].
- **Form submission** — what the browser does after a submit. See [[b3-form-submission]].

The DOM snippets below are written to run in a page; their printed output was checked with a DOM implementation (jsdom) rather than in a browser, so keyboard-driven details are described from the HTML and UI Events specifications.

## The intuition: typing versus deciding

Imagine filling in your name on paper with a pencil. Every stroke changes what is written — that is `input`. When you put the pencil down and move to the next box, you have committed to an answer — that is `change`. When you hand the sheet over, that is `submit`; tearing it up and starting with a fresh copy is `reset`.

For a text field, `input` fires on every edit and `change` fires once, when the field loses focus with a value different from the one it had when it gained focus. For controls where a single action is the decision — ticking a checkbox, choosing an option, picking a file — there is no "typing" phase, so `input` and `change` fire together, immediately.

```mermaid title="Events while editing a text field"
sequenceDiagram
  participant U as User
  participant F as input field
  U->>F: focus
  U->>F: types "A"
  F-->>U: beforeinput, input
  U->>F: types "n"
  F-->>U: beforeinput, input
  U->>F: presses Tab
  F-->>U: change (value differs from focus time)
  F-->>U: blur, focusout
```

## input: every change to the value

The **`input` event** fires at a control every time its value changes because of the user: each key press that inserts or deletes text, a paste, a cut, drag-and-drop of text, choosing an autofill suggestion, moving a slider, or ticking a box. It fires *after* the value has changed, so `event.target.value` already holds the new text. It **bubbles** and **cannot be cancelled** — the change has already happened.

Use `input` for anything that should track the value live: character counters, live search with a debounce, mirroring a value into a preview, clearing an error as soon as the user fixes it.

```js title="counter.js"
document.body.innerHTML = `
  <textarea id="bio" maxlength="160"></textarea>
  <p id="left"></p>`;
const bio = document.querySelector('#bio');
const left = document.querySelector('#left');

const update = () => { left.textContent = `${160 - bio.value.length} characters left`; };
bio.addEventListener('input', update);
update();

// Simulate a user edit: change the value, then dispatch what the browser would
bio.value = 'Frontend engineer';
bio.dispatchEvent(new Event('input', { bubbles: true }));
console.log(left.textContent);
```

```output
143 characters left
```

The snippet dispatches the event by hand because, as the next section explains, assigning `value` from script does not fire it.

In browsers, `input` on text fields is an `InputEvent`. Its `inputType` says what kind of edit it was (`"insertText"`, `"deleteContentBackward"`, `"insertFromPaste"`, `"historyUndo"`, …), and `data` holds inserted text where that makes sense. Its `isComposing` flag is `true` while an **Input Method Editor (IME)** — used for Chinese, Japanese, Korean and many other languages — is still composing a character. Code that reacts to each keystroke (for example, a search that runs on Enter) should ignore events while composing, or listen for `compositionend`, otherwise it acts on half-formed text.

### beforeinput: the cancellable sibling

**`beforeinput`** fires just *before* the browser changes a text field or `contenteditable` region, with the same `inputType` and `data`. It is cancellable, so `preventDefault()` stops the edit. It is the right tool for blocking specific kinds of input — for example rejecting non-digit characters while still allowing deletion, paste of digits and undo — far more reliably than filtering `keydown`, which misses paste, autocorrect, dictation and IME input. Note that some `inputType` values, notably IME composition updates, are not cancellable.

## change: the committed value

The **`change` event** fires when the user commits a new value. When "commit" happens depends on the control:

| Control | `change` fires when |
|---|---|
| Text-like `<input>`, `<textarea>` | The field loses focus and its value differs from when it gained focus; or Enter is pressed in a single-line input (browser-dependent) |
| Checkbox, radio | Immediately on toggle (only the radio that became checked fires) |
| `<select>` | Immediately when a different option is chosen |
| File input | When the selected files change |
| Range | When the user releases the thumb (`input` fires during dragging) |
| Date, color | When the user picks a value in the picker; details vary by browser |

`change` **bubbles** and is **not cancellable**. If the user types "abc" and then deletes back to the original text before leaving, no `change` fires, because the committed value did not change.

Use `change` when reacting to every edit would be wasteful or annoying: saving a field to the server, recomputing an expensive summary, logging an analytics event, or showing a validation error only once the user has finished with a field.

> [!NOTE] React's onChange is not change
> In React, `onChange` on a text input fires on every keystroke — it is wired to the native `input` event. Native `change` behaves as described here. When moving between React and the DOM, translate carefully.

## Values changed by script fire no events

Assigning `input.value = 'x'`, `checkbox.checked = true` or `select.value = 'b'` from JavaScript **does not fire `input` or `change`**. Events report user actions; if script made the change, the script already knows. This is deliberate — firing events would cause infinite loops whenever a listener normalized a value — but it surprises people who expect a listener to run after code updates a field.

```js title="script-change.js"
document.body.innerHTML = '<input id="name"><input id="agree" type="checkbox">';
const name = document.querySelector('#name');
const agree = document.querySelector('#agree');
const log = (e) => console.log(e.type, 'on', e.target.id);
for (const el of [name, agree]) {
  el.addEventListener('input', log);
  el.addEventListener('change', log);
}

name.value = 'Ana';   // silent
agree.checked = true; // silent
console.log('after assignments');

agree.click();        // a simulated click goes through activation behaviour
```

```output
after assignments
input on agree
change on agree
```

`agree.click()` is different from assigning `checked`: it runs the checkbox's activation behaviour, as a real click does, so the checkbox toggles back to unchecked and both events fire. If your code changes a value and other code must hear about it, dispatch the event explicitly — `el.dispatchEvent(new Event('input', { bubbles: true }))` — or, better, call the shared update function directly.

Browser **autofill** is a user action and does fire `input` and `change`, so listeners stay in sync with autofilled values (see [[b3-autocomplete]]).

## submit: the user wants to send the form

The **`submit` event** fires at the `<form>` when submission is requested — by clicking a submit button, pressing Enter in a field (implicit submission), or calling `form.requestSubmit()`. It fires **after** constraint validation has passed (unless `novalidate` is set), so a `submit` handler only runs for valid forms. It **bubbles** and is **cancellable**: `event.preventDefault()` stops the browser from building the request and navigating, which is how every script-driven form starts.

The event is a `SubmitEvent`, and its **`submitter`** property is the button (or input) that triggered it, or `null` when no button was involved — for example `requestSubmit()` called without a submitter argument. That lets one handler behave differently for "Save" and "Delete":

```js title="submitter.js"
document.body.innerHTML = `
  <form id="post">
    <input name="title" value="Hello">
    <button name="intent" value="save">Save</button>
    <button name="intent" value="delete">Delete</button>
  </form>`;
const form = document.querySelector('#post');

form.addEventListener('submit', (event) => {
  event.preventDefault(); // handle it in script instead of navigating
  const intent = event.submitter?.value ?? 'save';
  console.log('intent:', intent);
});

form.requestSubmit(form.querySelector('[value="delete"]'));
form.requestSubmit();
```

```output
intent: delete
intent: save
```

Listen for `submit` on the form rather than `click` on the button. A click handler misses implicit submission via Enter, runs even when validation is about to fail, and fires for clicks that do not submit. And remember the exception from [[b3-checkvalidity-reportvalidity]]: `form.submit()` sends the form *without* firing `submit`.

If the handler is asynchronous, call `preventDefault()` **synchronously, before the first `await`**. Once the handler yields, the browser has already decided to proceed with the native submission.

## reset: back to the defaults

The **`reset` event** fires at a form when it is about to be reset — by a `<button type="reset">` or by calling `form.reset()`. It is **cancellable** (preventing it keeps the current values) and bubbles. Resetting restores each control's **default** state, which is what the HTML said, not what the field held when the page loaded or the last time you saved:

- text fields return to their `value` attribute (the `defaultValue` property);
- checkboxes and radios return to their `checked` attribute (`defaultChecked`);
- `<select>` returns to the options with the `selected` attribute;
- file inputs are cleared.

Reset fires no `input` or `change` events on the individual fields, so UI that mirrors values (counters, previews, error messages) must listen for `reset` and refresh itself. Because the browser restores values *after* the `reset` event's listeners run, read values in a `setTimeout` or microtask if you need the restored ones.

```js title="reset.js"
document.body.innerHTML = `
  <form id="f">
    <input name="city" value="Oslo">
    <input name="news" type="checkbox" checked>
  </form>`;
const form = document.querySelector('#f');
form.addEventListener('reset', () => {
  // Listeners run before the browser restores the defaults
  console.log('during reset:', form.elements.city.value);
  queueMicrotask(() => console.log('after reset:', form.elements.city.value));
});

form.elements.city.value = 'Lima';
form.elements.news.checked = false;
form.reset();
console.log('checkbox restored:', form.elements.news.checked);
```

```output
during reset: Lima
checkbox restored: true
after reset: Oslo
```

A practical consequence: after saving a form with `fetch`, `reset()` would bring back the *original* values, not the saved ones. If the saved state should become the new baseline, update the defaults (`input.defaultValue = input.value`) or re-render the form.

Reset buttons are rarely good UX — users click them by accident and lose their work — so most forms omit them.

## The supporting cast

- **`invalid`** fires at each invalid control when validation runs. It does not bubble (use capture on the form) and is cancellable to suppress the native message. See [[b3-constraint-validation]].
- **`formdata`** fires at the form when its entry list is built — during a native submission and whenever script calls `new FormData(form)`. `event.formData` can be modified to add computed fields. See [[b3-formdata-api]].
- **`focus`/`blur`** do not bubble; **`focusin`/`focusout`** do, so delegated "validate on leaving a field" logic uses `focusout`. See [[b3-event-categories]].
- **`compositionstart`/`compositionupdate`/`compositionend`** bracket IME composition.
- **`select`** fires when the user selects text in an input; **`selectionchange`** is the newer, wider event for selection.

### Propagation summary

| Event | Target | Bubbles | Cancellable |
|---|---|---|---|
| `input` | control | Yes | No |
| `beforeinput` | control | Yes | Mostly |
| `change` | control | Yes | No |
| `submit` | form | Yes | Yes |
| `reset` | form | Yes | Yes |
| `invalid` | control | No | Yes |
| `formdata` | form | Yes | No |
| `focus` / `blur` | control | No | No |
| `focusin` / `focusout` | control | Yes | No |

## Worked example: one delegated listener per form

Because `input`, `change`, `submit` and `focusout` bubble, a form can handle all of its fields with a few listeners on the `<form>` element, even fields added later.

```js title="delegated.js"
document.body.innerHTML = `
  <form id="profile" novalidate>
    <input name="email" type="email" required>
    <input name="city">
    <button>Save</button>
  </form>`;
const form = document.querySelector('#profile');
let dirty = false;

form.addEventListener('input', (e) => {
  dirty = true;                       // any edit makes the form dirty
  if (e.target.validity?.valid) e.target.removeAttribute('aria-invalid');
});
form.addEventListener('focusout', (e) => {
  // Judge a field only once the user leaves it
  if (e.target.willValidate && !e.target.checkValidity()) {
    e.target.setAttribute('aria-invalid', 'true');
  }
});
form.addEventListener('submit', (e) => {
  e.preventDefault();
  if (!form.reportValidity()) return;
  dirty = false;
  console.log('saved', Object.fromEntries(new FormData(form)));
});

const email = form.elements.email;
email.value = 'ana@example.com';
email.dispatchEvent(new Event('input', { bubbles: true }));
console.log('dirty:', dirty);
form.requestSubmit();
console.log('dirty:', dirty);
```

```output
dirty: true
saved { email: 'ana@example.com', city: '' }
dirty: false
```

The `input` listener tracks unsaved changes (you could warn with `beforeunload` while `dirty` is true) and clears errors the moment a field becomes valid. `focusout` — not `blur`, which does not bubble — flags errors when a field is left, so users are not scolded mid-typing. The `submit` listener handles every route into submission (button, Enter, `requestSubmit`). Note that `new FormData(form)` inside the handler reflects the values at that moment.

## In real systems

- **Live search** listens for `input`, debounces by ~200–300 ms, and aborts stale requests with an `AbortController`, so typing "react" sends one request, not five.
- **Autosave** listens for `change` (or debounced `input`) per field, and the form's `submit` for an explicit save.
- **Analytics** tracks field-level drop-off with `change` and `focusout`, and form completion with `submit` — never with a button `click`.
- **Framework libraries** (React Hook Form, Formik) are built on these events: register fields, listen for `input`/`blur`, and intercept `submit`.

## Trade-offs and alternatives

`input` gives the freshest data but fires often; do cheap work there and debounce anything costly. `change` is calm but late — a user who types an invalid value and immediately clicks Submit gets the error from validation, not from your `change` handler. Validating on `focusout` and clearing on `input` is the common compromise. Keyboard events (`keydown`) are the wrong layer for value logic: they do not fire for paste, autofill, dictation or IME input, and they fire for keys that do not change the value.

## Common mistakes

- **Expecting events after `el.value = …`.** Script changes are silent; call your handler or dispatch the event.
- **Using `change` for live feedback on text fields** and wondering why nothing happens until blur.
- **Handling submission with a button `click`.** Use the form's `submit`.
- **Calling `preventDefault()` after an `await`** in an async submit handler — too late.
- **Delegating `blur` or `invalid` from the form without capture.** They do not bubble; use `focusout`, or capture for `invalid`.
- **Assuming `reset()` restores the loaded or saved values.** It restores HTML defaults.
- **Filtering input with `keydown`.** Use `beforeinput` or validate the value.

## Interview perspective

- *"input vs change?"* — Every edit vs committed value; same moment for checkboxes and selects; React's `onChange` maps to `input`.
- *"Why doesn't my change listener run when I set the value in code?"* — Script changes fire no events; explain why that design avoids loops.
- *"How do you know which button submitted the form?"* — `SubmitEvent.submitter`, or name/value on the buttons so the server sees it.
- *"How would you build live search?"* — `input` + debounce + abort + handle IME composition.

```quiz
Q: A user types in a text field, then presses Tab. Which sequence of events, in order, includes the right ones?
- [ ] change on each key, then input on Tab
- [x] input on each key, then change when focus leaves
- [ ] input and change on each key
- [ ] Only change on Tab
> For text fields `input` tracks every edit and `change` fires once, when the field is left with a value different from its value at focus time.
```

```quiz
Q: Code runs `checkbox.checked = true`. Which events fire?
- [x] None
- [ ] `input` only
- [ ] `change` only
- [ ] `input` then `change`
> Assigning properties from script is silent; only user actions (or `click()`, which runs activation behaviour) fire `input` and `change`.
```

```quiz
Q: In a `reset` event listener you read a field's value. What do you see?
- [ ] The default value, because reset has already happened
- [x] The current value, because defaults are restored after the listeners run
- [ ] An empty string
- [ ] It throws, because the form is being reset
> The reset event fires first so it can be cancelled; restoring defaults happens afterwards. Read in a microtask or timeout to see the restored values.
```

## Practice

1. Build a username field that shows "checking…" while typing (debounced `input`), and a final availability result on `change`.
2. Write a digits-only field using `beforeinput` that still allows deletion, undo and pasting digits; test with paste of `"12a3"`.
3. Add an "unsaved changes" warning to a settings form, cleared on successful submit and on reset.
4. Log every event (`focus`, `beforeinput`, `input`, `change`, `blur`, `focusout`, `submit`) on a small form, then explain the order you see for a checkbox, a select and a text field.

## Quick revision {#quick-revision}

- `input`: after each user edit; bubbles; not cancellable; `InputEvent` with `inputType`, `data`, `isComposing`.
- `beforeinput`: before the edit; cancellable (mostly); best place to block kinds of input.
- `change`: committed value — on blur for text (only if different), immediately for checkbox/radio/select/file, on release for range. Bubbles, not cancellable. React `onChange` = native `input`.
- Script assignments (`value`, `checked`) fire **no** events; `click()` does; autofill does.
- `submit`: on the form, after validation, bubbles, cancellable; `event.submitter`; triggered by buttons, Enter, `requestSubmit()` — not `form.submit()`. `preventDefault()` before any `await`.
- `reset`: cancellable, runs before defaults are restored; restores `defaultValue`/`defaultChecked`/`selected`; fires no field events.
- Non-bubbling: `invalid`, `focus`, `blur` — use capture or `focusin`/`focusout`.
- `formdata` fires when an entry list is built, including `new FormData(form)`.

## Key takeaways {#key-takeaways}

- `input` is for following the value; `change` is for reacting to a decision; `submit` is for sending.
- Script-made changes are silent by design, so share update logic instead of relying on events.
- Handle submission at the form level with `submit`, and use `submitter` to tell buttons apart.
- `reset()` returns to the HTML defaults, not to the last saved state.
- Delegation on the form works for bubbling events; use `focusout` and capture-phase `invalid` for the rest.
