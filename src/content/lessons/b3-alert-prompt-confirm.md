---
summary: alert, confirm and prompt open the browser's built-in modal dialogs and pause the page's script until the user answers. You will learn what each returns, why they block, where browsers suppress them, and how to build a non-blocking replacement with the native dialog element.
difficulty: beginner
minutes: 25
objectives:
  - Use alert, confirm and prompt and state exactly what each returns, including on cancel
  - Explain how these dialogs pause script and what that means for timers, rendering and other events
  - Identify contexts where browsers suppress the dialogs and what the calls return then
  - Replace them with an accessible, promise-based dialog built on the HTML dialog element
---

## Introduction

The quickest way to show a message, ask "Are you sure?" or request a line of text is one of three functions on `window`: `alert()`, `confirm()` and `prompt()`. Each opens a **modal dialog** drawn by the browser — the page behind it cannot be used until the user responds — and each **blocks**: the line of JavaScript that called it does not return until the dialog closes. That makes them extremely easy to use, because the answer comes back as an ordinary return value with no callbacks or promises.

That same blocking behaviour, together with the fact that the page cannot style them, is why production applications almost never use them. This lesson explains how they behave, why blocking is a problem, the restrictions browsers have added, and the modern replacement.

The examples need a browser and a person to click, so they were not run for this lesson; return values described are those defined by the HTML Standard.

## Before you start

- [[b3-window-object]] — these are methods of `window`.
- [[b3-browser-event-loop]] — needed to understand what "pausing" a task means.
- [[b3-timers-browser]] — used below to show what happens to timers while a dialog is open.
- [[b1-promises]] — the replacement dialog returns a promise.

## The three functions

| Call | Shows | Returns |
|---|---|---|
| `alert(message)` | Message and an OK button | `undefined` |
| `confirm(message)` | Message, OK and Cancel | `true` for OK, `false` for Cancel or Escape |
| `prompt(message, default)` | Message, a text field pre-filled with `default`, OK and Cancel | The entered string for OK (possibly `''`), `null` for Cancel or Escape |

```js title="dialogs.js"
alert('Your session will expire in 2 minutes.');

if (confirm('Delete 3 selected files?')) {
  deleteSelectedFiles();
}

const name = prompt('Name this playlist', 'Untitled');
if (name === null) {
  console.log('cancelled');
} else if (name.trim() === '') {
  console.log('empty name rejected');
} else {
  createPlaylist(name.trim());
}
```

The message is converted to a string and shown as **plain text**: HTML is not interpreted, and line breaks come from `\n`. Objects show as `[object Object]`, so format messages yourself. `prompt` always returns a string or `null`; to get a number, convert and validate it (`Number(answer)` may be `NaN`). The prompt example distinguishes `null` (the user cancelled) from `''` (the user pressed OK with an empty field), which code that only checks `if (!name)` fails to do.

The dialog's appearance — title, buttons, fonts, button labels — is controlled entirely by the browser and operating system, and the title usually names the page's origin ("example.com says"). That is a security feature: the user can always tell which site is asking, and a page cannot make a dialog look like part of the browser or the operating system.

## How blocking works

When `confirm()` is called, the browser shows the dialog and **pauses** the current task. The HTML Standard describes this as the event loop being paused: no other task of that page runs — no timers, no event handlers, no network callbacks, no microtasks — and the page does not re-render. When the user answers, the paused script continues from exactly where it stopped, with the return value.

```js title="pause-demo.js"
const started = Date.now();
setTimeout(() => {
  console.log('timer ran after', Date.now() - started, 'ms');
}, 100);
alert('Wait a few seconds, then click OK');
console.log('alert closed after', Date.now() - started, 'ms');
```

If the user waits five seconds, the console shows "alert closed after about 5000 ms" and then "timer ran after about 5000 ms". The timer was due at 100 ms, but its task could not run while the page's script was paused. Clocks keep moving, though: `Date.now()` reflects the real time that passed.

Several consequences follow:

- **Earlier DOM changes may not be visible.** If you change the DOM and immediately call `alert`, the browser may not have painted that change yet, because rendering happens between tasks. Some browsers paint before showing the dialog, others do not; do not rely on either.
- **Everything else in that page waits.** Animations driven by script stop, WebSocket messages queue up, and UI work in the page freezes.
- **The user is interrupted.** A modal dialog takes focus from whatever the user was doing and must be dismissed before anything else, which is why it is reserved, in good design, for rare and important decisions.

> [!NOTE] Async code cannot block like this
> No JavaScript function can pause execution and wait for user input except these built-in dialogs. A custom dialog must give its answer later, through a callback or a promise, and the calling code must `await` it.

## Where browsers suppress or restrict them

Because pages abused these dialogs — endless `alert` loops, fake "virus detected" warnings — browsers have restricted them:

- **Repeated dialogs.** After a page shows several dialogs, browsers add a checkbox such as "Don't allow this site to prompt you again". If the user ticks it, later calls return immediately without showing anything: `alert` returns `undefined`, `confirm` returns `false`, and `prompt` returns `null`. Code must treat those as real answers.
- **Sandboxed iframes.** An `<iframe sandbox>` blocks the dialogs unless the `sandbox` attribute includes `allow-modals`. The calls then return immediately with the same values.
- **Hidden tabs.** Browsers do not let a background tab take over the screen. Chrome, for example, does not show a dialog from a hidden tab until the user switches to it.
- **Unloading pages.** Dialogs called during `beforeunload`, `unload` or `pagehide` are ignored. The "Leave site?" prompt shown for `beforeunload` is a separate, generic browser message; custom text is no longer displayed.
- **Cross-origin iframes.** Chrome has experimented with disabling these dialogs in cross-origin iframes. Embedded third-party content should not rely on them.

## The replacement: the dialog element

The HTML `<dialog>` element, supported in all major browsers since 2022, gives you a styleable, accessible modal. `dialog.showModal()` opens it on the top layer, makes the rest of the page inert, moves focus into it, and closes it on Escape. A form with `method="dialog"` closes it and sets `dialog.returnValue` to the `value` of the button that submitted it. Wrapping that in a promise gives a non-blocking `confirm`:

```html title="confirm-dialog.html"
<dialog id="confirm">
  <form method="dialog">
    <p id="confirm-message"></p>
    <button value="cancel">Cancel</button>
    <button value="ok" autofocus>Delete</button>
  </form>
</dialog>

<button id="delete">Delete files</button>

<script>
  const dialog = document.querySelector('#confirm');

  function confirmAsync(message) {
    document.querySelector('#confirm-message').textContent = message;
    dialog.returnValue = '';          // Escape leaves this empty, meaning "no"
    dialog.showModal();
    return new Promise((resolve) => {
      dialog.addEventListener('close', () => resolve(dialog.returnValue === 'ok'),
        { once: true });
    });
  }

  document.querySelector('#delete').addEventListener('click', async () => {
    if (await confirmAsync('Delete 3 selected files?')) {
      console.log('deleting');
    } else {
      console.log('kept');
    }
  });
</script>
```

Clicking "Delete files" opens the dialog. Clicking the Delete button submits the form, which closes the dialog with `returnValue` `'ok'`; the `close` event resolves the promise with `true` and the handler logs "deleting". Cancel or Escape resolve with `false`. Meanwhile, the page keeps running: timers fire, data loads and animations continue, which is the key difference from `confirm()`. Using `textContent` (not `innerHTML`) for the message keeps user-provided text from being interpreted as HTML.

| | `alert` / `confirm` / `prompt` | `<dialog>` with `showModal()` |
|---|---|---|
| Blocks script | Yes | No; answer arrives via event or promise |
| Styling | None | Full CSS, including `::backdrop` |
| Content | Plain text | Any HTML: forms, validation, images |
| Can be suppressed by the browser | Yes | No |
| Accessibility | Native | Native focus handling and Escape; you provide labels |

UI libraries (Radix, Headless UI, MUI) offer dialog components that add focus restoration, animations and portals; recent versions build on the same principles. See [[b3-focus-trap]] and [[b3-focus-management]] for the accessibility rules a dialog must follow.

## Where the built-in dialogs are still fine

The built-in functions remain reasonable in quick prototypes, internal tools, debugging sessions and teaching examples, where convenience matters more than appearance. `confirm()` before a destructive action in an admin page is perfectly functional. In customer-facing products, prefer a custom dialog for consistent design, translations of button labels, and because blocking can delay other work in the page.

## Common mistakes

- **Treating `prompt`'s `null` and `''` the same.** One is "cancelled", the other "submitted empty".
- **Forgetting `prompt` returns a string.** `prompt('Age') + 1` concatenates: `'30' + 1` is `'301'`.
- **Assuming the dialog was shown.** Suppressed dialogs return immediately; `confirm` returning `false` may mean the user never saw it.
- **Passing HTML or objects as the message.** It is shown as text; format it first.
- **Expecting a custom dialog function to return synchronously.** Only the built-ins can block; custom ones must be awaited.
- **Using `alert` for debugging timing issues.** Pausing changes the timing you are trying to observe; use `console.log` or breakpoints.

## Interview perspective

A common question is "Why shouldn't we use `confirm()` in our app?" Cover blocking (the paused event loop), lack of styling and localisation, suppression by the browser, and offer `<dialog>` with a promise wrapper. Another is "How could you implement a function that waits for the user like `confirm` does?" — the correct answer is that you cannot block in user code; return a promise and `await` it, which changes calling code to be asynchronous.

```quiz
Q: What does `prompt('Coupon code')` return when the user clicks Cancel?
- [ ] An empty string
- [ ] `undefined`
- [x] `null`
- [ ] `false`
> Cancel and Escape give `null`. Clicking OK with an empty field gives `''`, which is why code should check `=== null` to detect cancellation. `false` is what `confirm` returns on Cancel.
```

```quiz
Q: A 100 ms timeout is scheduled, then `alert()` is called and the user waits 3 s before clicking OK. When does the timer callback run?
- [ ] At 100 ms, while the alert is still open
- [x] After the alert closes and the paused script finishes, about 3 s after it was scheduled
- [ ] Never, because the alert cancelled it
- [ ] At 3.1 s, because the timer restarts when the alert closes
> While a built-in dialog is open, the page's event loop is paused, so the due timer task cannot run. It runs as soon as the current script completes after the dialog closes; time kept passing, so it is late rather than restarted or cancelled.
```

## Practice

1. Write `askAge()` using `prompt` that keeps asking until it gets a whole number between 1 and 120, and returns `null` if the user cancels.
2. Extend `confirmAsync` into `promptAsync(message, defaultValue)` using a `<dialog>` with a text input, resolving to the string or `null`, matching `prompt`'s contract.
3. Put a page that calls `alert` inside `<iframe sandbox="allow-scripts">`, observe that no dialog appears, then add `allow-modals` and observe the difference.

## Quick revision {#quick-revision}

- `alert(msg)` → `undefined`. `confirm(msg)` → `true`/`false`. `prompt(msg, default)` → string (maybe `''`) or `null` on cancel.
- Messages are plain text; `\n` for new lines; origin shown in the title; no styling.
- Calling one pauses the page's event loop: no timers, events, microtasks or rendering until closed; clocks keep running.
- Suppressed (immediate return with `undefined`/`false`/`null`): user opted out after repeated dialogs, sandboxed iframes without `allow-modals`, during unload. Hidden tabs defer them.
- `beforeunload` shows a generic browser message; custom text is ignored.
- Replacement: `<dialog>` + `showModal()`, `form method="dialog"`, `returnValue`, `close` event, wrapped in a promise. Non-blocking, styleable, cannot be suppressed.
- No user-written function can block like `confirm`; use promises and `await`.

## Key takeaways {#key-takeaways}

- The built-in dialogs are the only way to wait synchronously for user input in JavaScript, and that blocking is their main drawback.
- Know the exact return values, especially `null` versus `''` from `prompt`.
- Browsers can suppress the dialogs, so code must handle the "not shown" return values as real answers.
- For production interfaces, use the `<dialog>` element with a promise-based wrapper; it keeps the page responsive and fits the design.
