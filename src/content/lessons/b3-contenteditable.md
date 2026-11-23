---
summary: The `contenteditable` attribute turns any element into an editable region where the browser handles typing, the caret and selection for you. You will learn what the browser does automatically, why its output is inconsistent, and how `beforeinput`, paste handling and sanitisation let you build a safe, predictable editor on top of it.
difficulty: intermediate
minutes: 40
objectives:
  - Explain the values of `contenteditable` and how editability is inherited
  - Trace the `beforeinput` and `input` events for a keystroke and use `inputType` to control edits
  - Handle paste safely, including sanitising HTML to prevent XSS
  - Explain why rich-text editors keep their own document model instead of trusting the DOM
  - Choose between a textarea, `plaintext-only`, a hand-built editor and an editor library
---

## Introduction

A `<textarea>` gives users a box for plain text. As soon as a product needs bold text, links, mentions, embedded images or comments anchored to words — Notion, Gmail's composer, Slack's message box, Google Docs — a textarea is not enough. The browser's built-in answer is **`contenteditable`**: an attribute that makes any element's content editable in place, with the browser drawing the caret, moving it with arrow keys, inserting typed characters into the DOM, and handling undo.

That sounds like a free editor, and for small cases it nearly is. For serious editors it is a foundation, not a product: different browsers produce different HTML for the same keystrokes, pasted content arrives full of foreign styles and sometimes dangerous markup, and frameworks like React fight with a DOM that the browser is changing underneath them. This lesson explains what the browser gives you and where you must take control.

## Before you start

- **DOM manipulation** — creating and moving nodes. See [[b3-dom-manipulation]].
- **The Selection API and ranges** — the caret inside an editable element is a collapsed selection; editors constantly read and set it. See [[b3-selection-api]].
- **Clipboard events** — pasting into an editor goes through the `paste` event. See [[b3-clipboard-events]] and [[b3-clipboard-api]].
- **XSS** — pasted HTML is untrusted input. See [[b3-xss]] and [[b3-xss-dom-based]].

## The intuition

Think of a `contenteditable` element as handing the user a pen and the actual page. With a textarea the user writes on a separate sheet (a string value) that you read later. With `contenteditable` they write directly into your DOM: every keystroke can create text nodes, `<div>`s, `<br>`s or `<b>` elements. That is powerful — the result is real, styled markup — but it also means the browser, not your code, decides what the DOM looks like unless you intervene. Modern editors intervene at one point: just *before* the browser makes each change, through the `beforeinput` event, so they can apply the change to their own model instead.

## The attribute and its values

`contenteditable` is an enumerated attribute:

| Value | Meaning |
|---|---|
| `"true"` or `""` (empty) | rich editing: text and formatting, browser formatting shortcuts like Ctrl+B |
| `"plaintext-only"` | text only; pasted formatting is dropped; formatting shortcuts do nothing |
| `"false"` | not editable, even inside an editable parent |
| absent | inherit from the parent |

```html title="editable.html"
<div contenteditable="true" aria-label="Message" role="textbox" aria-multiline="true">
  Hello <b>world</b>
  <span contenteditable="false" class="mention">@sam</span>
</div>
```

Editability is **inherited**: every descendant of the `div` is editable, except where `contenteditable="false"` makes an island. That island pattern is how editors build atomic "chips" — mentions, embedded cards — that the caret jumps over and that delete as one unit. `plaintext-only` has been supported in Chromium and Safari for years and arrived in Firefox in version 136 (2025), so it is now usable across current browsers.

From JavaScript, `element.contentEditable` reflects the attribute as a string, and `element.isContentEditable` reports the computed result after inheritance:

```js title="is-editable.js"
// Using the markup above.
const box = document.querySelector('[contenteditable="true"]');
const mention = box.querySelector('.mention');
console.log(box.isContentEditable);      // true
console.log(mention.isContentEditable);  // false
console.log(box.querySelector('b').isContentEditable); // true (inherited)
```

An editable element is focusable and appears in the tab order. It is not a form control, so it has no `value`, no `name`, and is not submitted with a form; your code reads `innerHTML` or `textContent` (or, better, its own model) and sends that. Because it is not a native textbox, give it `role="textbox"`, `aria-multiline="true"` and an accessible name so screen readers announce it correctly.

## What the browser does for you

Inside an editable region, the browser handles caret movement (arrows, Home/End, word jumps with Ctrl/Option), selection with mouse and Shift, text insertion including **IME composition** (the multi-keystroke input used for Chinese, Japanese, Korean and many other languages), spell-checking (`spellcheck` attribute), the on-screen keyboard on mobile, drag-and-drop of selected text, and an undo stack for its own edits. Reproducing these from scratch on a `<canvas>` is a multi-year project — Google Docs did it — which is why nearly every web editor starts from `contenteditable`.

## Where it goes wrong

The editing behaviour of `contenteditable` is only partly specified, and engines disagree:

- **Pressing Enter** creates a new `<div>` in Chromium and Safari and also a `<div>` in Firefox since version 60, but you can change it with `document.execCommand('defaultParagraphSeparator', false, 'p')`; empty lines get a `<br>` placeholder so they have height.
- **Bold** via Ctrl+B may produce `<b>`, or `<span style="font-weight: bold">` after certain operations, depending on browser and context.
- **Deleting** across a block boundary merges elements in browser-specific ways, sometimes leaving stray `<span style>` wrappers that copy computed styles.
- **Empty content** is not empty: after deleting everything, the element often contains `<br>` or `<div><br></div>`.

The legacy formatting API, `document.execCommand('bold')` and friends, is deprecated and inherits these inconsistencies. It is still the only way to make a formatting change that the browser's native undo stack knows about, which is why some simple editors keep using it.

The practical lesson is that **the DOM produced by `contenteditable` is not a reliable data format**. Treat it as a view.

## beforeinput and input

Two events let you observe and control editing. **`beforeinput`** fires *before* the browser changes the DOM, and is cancelable for most edit types. **`input`** fires *after* the change. Both carry an `inputType` string that says what kind of edit it is, defined by the Input Events Level 2 specification. `beforeinput` has been supported in all major browsers since 2021 (Firefox 87).

| `inputType` | Triggered by |
|---|---|
| `insertText` | typing a character (`event.data` holds it) |
| `insertParagraph` | Enter |
| `insertLineBreak` | Shift+Enter |
| `deleteContentBackward` / `deleteContentForward` | Backspace / Delete |
| `deleteWordBackward` | Ctrl/Option+Backspace |
| `insertFromPaste` / `insertFromDrop` | paste / drop |
| `formatBold`, `formatItalic` | Ctrl+B, Ctrl+I in rich mode |
| `historyUndo` / `historyRedo` | Ctrl+Z / Ctrl+Shift+Z |
| `insertCompositionText` | IME composition in progress (not cancelable) |

`event.getTargetRanges()` returns `StaticRange`s for the content the edit will affect, such as the word about to be deleted.

```js title="controlled-editor.js"
const editor = document.querySelector('#editor');

editor.addEventListener('beforeinput', (event) => {
  switch (event.inputType) {
    case 'formatBold':
    case 'formatItalic':
    case 'formatUnderline':
      event.preventDefault();     // this editor allows no formatting
      break;
    case 'insertParagraph':
      event.preventDefault();     // Enter sends the message instead of adding a line
      editor.dispatchEvent(new CustomEvent('submit-message', { bubbles: true }));
      break;
  }
});

editor.addEventListener('input', () => {
  // The DOM has changed; sync a counter or the app's state from it.
  console.log('length', editor.textContent.length);
});
```

This chat-style editor blocks formatting shortcuts and turns Enter into "send" before the browser touches the DOM, so there is no `<div>` to clean up afterwards. Shift+Enter (`insertLineBreak`) still inserts a line break. Everything else is left to the browser. (Browser-only code; not run here.)

### IME composition

During IME input the user builds a character over several keystrokes, and the browser shows an underlined, provisional string. `compositionstart`, `compositionupdate` and `compositionend` events mark that period, and `insertCompositionText` cannot be cancelled. If your code rewrites the DOM in the middle of a composition — for example, re-rendering on every `input` — it breaks the composition and users of those languages cannot type. Check `event.isComposing` (on `input` and keyboard events) and postpone model updates until `compositionend`. This is one of the most frequent bugs in hand-built editors.

## Paste: the security boundary

Pasted content is **untrusted HTML** from another site or application. In rich mode the browser inserts it after its own sanitisation, which removes scripts but keeps a lot: inline styles, classes, foreign fonts, Microsoft Office markup. And if your code reads `event.clipboardData.getData('text/html')` and inserts it with `innerHTML`, any `<img src=x onerror=...>` inside it runs. That is a DOM-based XSS vulnerability (see [[b3-xss-dom-based]]).

The safe default is to paste plain text:

```js title="paste-plain.js"
editor.addEventListener('paste', (event) => {
  event.preventDefault();
  const text = event.clipboardData.getData('text/plain');
  const sel = window.getSelection();
  if (!sel.rangeCount) return;
  const range = sel.getRangeAt(0);
  range.deleteContents();
  const node = document.createTextNode(text);
  range.insertNode(node);
  sel.collapse(node, node.length); // caret after the pasted text
});
```

The handler cancels the default paste, reads only `text/plain`, replaces the current selection with a text node — which cannot contain markup — and moves the caret to its end. A text node cannot execute anything, so this is XSS-safe by construction. Note that it bypasses the browser's undo stack; editors with their own model add the change to their own history instead. Where `plaintext-only` is enough, it gives you the same result with no code.

Before inserting, it often helps to normalise the text into paragraphs. That logic is plain JavaScript and can be tested on its own:

```js title="paragraphs.js"
function toPlainParagraphs(text) {
  return text
    .replace(/\r\n?/g, '\n')        // Windows and old Mac line endings
    .split(/\n{2,}/)                // blank line = new paragraph
    .map((p) => p.replace(/\s+/g, ' ').trim())
    .filter(Boolean);
}

console.log(toPlainParagraphs('First line\r\ncontinues here.\r\n\r\n\r\nSecond   para.\n'));
console.log(toPlainParagraphs('   \n\n  '));
```

```output
[ 'First line continues here.', 'Second para.' ]
[]
```

Each returned string can become a `<p>` built with `textContent`, so formatting comes from your code, never from the clipboard.

If you need to keep rich formatting from pastes, parse the HTML into an inert document (`new DOMParser().parseFromString(html, 'text/html')` does not run scripts), walk it, and rebuild only the elements and attributes you allow — or pass it through a maintained sanitiser such as DOMPurify. The emerging `Element.setHTML()` method (HTML Sanitizer API) does this natively; support is still arriving across browsers, so check it before relying on it. A strict **Content Security Policy** (see [[b3-csp]]) is a second line of defence.

## How it works internally

When an element is editable, the browser's editing engine hooks into input handling. A keystroke becomes a `keydown`, then (if not cancelled) the engine computes an edit operation from the key and the current selection, fires `beforeinput` with the matching `inputType`, and — unless cancelled — mutates the DOM through its editing commands, records the change in its undo stack, updates the selection, and fires `input`. Rendering then repaints the changed text and caret in the next frame.

```mermaid title="A keystroke in a contenteditable"
flowchart LR
    K["keydown"] --> B["beforeinput (cancelable)"]
    B -->|"not cancelled"| M["browser mutates DOM"]
    M --> U["undo stack + selection updated"]
    U --> I["input"]
    B -->|"preventDefault"| X["your code applies the change"]
```

Editors such as ProseMirror, Lexical, Slate and Tiptap use the right-hand branch: they keep a structured document model (a tree of paragraphs, marks and nodes), translate each `beforeinput` into a model transaction, and re-render the affected DOM themselves. Where cancellation is impossible (IME composition, some Android keyboards that do not fire reliable `beforeinput`), they let the browser change the DOM and then read the change back with a `MutationObserver` (see [[b3-mutation-observer]]) and reconcile it into the model.

## In real systems

Slack's and Discord's message boxes use editable regions with mention chips as `contenteditable="false"` islands. Notion, Medium, Atlassian and the New York Times build on ProseMirror-based editors; Meta's Lexical powers Facebook and WhatsApp web composers. Gmail's composer stores HTML because email is HTML, and sanitises on the server. Each of these treats the DOM as an output of its model and sanitises every paste.

React adds one more complication: if React renders the children of an editable element, the browser's edits make the real DOM differ from React's virtual tree, and React warns (`suppressContentEditableWarning` silences the warning but not the problem). Either let React render only an empty container and manage its content imperatively, or use an editor library with React bindings.

## Trade-offs and alternatives

| Need | Choose |
|---|---|
| Plain multi-line text | `<textarea>` — form-native, accessible, simplest |
| Plain text that must grow with content or host inline chips | `contenteditable="plaintext-only"` |
| Light formatting in a small feature | `contenteditable` plus `beforeinput` filtering and sanitised paste |
| A full document editor, collaboration, structured content | An editor library (ProseMirror/Tiptap, Lexical, Slate) |

The cost of `contenteditable` grows quickly with requirements: cross-browser DOM differences, IME, mobile keyboards, undo and accessibility all become your responsibility once you cancel the default behaviour.

## Common mistakes

> [!MISTAKE] Inserting pasted HTML with innerHTML
> `clipboardData.getData('text/html')` is attacker-controllable. Inserting it with `innerHTML` executes event-handler attributes. Paste plain text, or sanitise with an allow-list before inserting.

- **Saving `innerHTML` as the document format.** It differs by browser and accumulates junk spans; serialise from a model or normalise first.
- **Re-rendering during IME composition.** Wait for `compositionend` or check `isComposing`.
- **Checking emptiness with `innerHTML === ''`.** A cleared editor often contains `<br>`; check `textContent.trim()`.
- **Expecting a `value` or form submission.** Copy the content into a hidden input or send it yourself.
- **No accessible role or name.** Add `role="textbox"`, `aria-multiline` and a label.
- **Letting React own the editable children.** Leads to lost caret and duplicated text.

## Interview perspective

"Why don't serious editors trust the DOM that `contenteditable` produces?" tests understanding of browser inconsistencies; a strong answer explains model-view separation and `beforeinput`. "How do you make paste safe?" should cover plain text or allow-list sanitisation and XSS via event-handler attributes. Follow-ups include IME composition, why `execCommand` is deprecated yet still used, and how a mention chip is built with `contenteditable="false"`.

```quiz
Q: A chat box should send the message on Enter without inserting a new line. Which handler is best?
- [ ] An `input` listener that removes the new `<div>` after it appears
- [x] A `beforeinput` listener that cancels `inputType === 'insertParagraph'` and sends the message
- [ ] A `paste` listener that strips newlines
- [ ] Setting `contenteditable="false"` while sending
> `beforeinput` runs before the DOM changes and `insertParagraph` is cancelable, so no element
> is created. Cleaning up in `input` works but flickers and must handle each browser's markup.
> `paste` is unrelated to Enter.
```

```quiz
Q: Why is `editor.innerHTML += clipboardData.getData('text/html')` in a paste handler dangerous?
- [ ] It is slow for long content
- [ ] `text/html` is never available on paste
- [x] Pasted HTML can include attributes like `onerror` that execute script when inserted via `innerHTML`
- [ ] It breaks the browser's spell-checker
> Clipboard HTML comes from other pages and applications and is untrusted. `innerHTML` creates
> elements whose event-handler attributes run, which is DOM-based XSS. It also destroys and
> recreates every existing node, losing the caret, but the security issue is the critical one.
```

## Practice

1. Build a single-line "tag" input with `contenteditable="plaintext-only"` that turns text into a chip (a `contenteditable="false"` span) when the user types a comma.
2. Add a `beforeinput` log to an editable div and record `inputType`, `data` and `getTargetRanges()` for typing, Backspace, Enter, paste and a Japanese IME (if available).
3. Write a paste handler that keeps only `<b>`, `<i>`, `<a href>` and paragraphs, using `DOMParser` and an allow-list, and test it with `<img src=x onerror=alert(1)>`.
4. Compare the HTML produced by pressing Enter twice and deleting a line in Chromium and Firefox.

## Quick revision {#quick-revision}

- Values: `true`/`""` (rich), `plaintext-only` (text; Firefox 136+), `false` (island); absent inherits.
- `isContentEditable` gives the computed state; editable elements are focusable but not form controls.
- Browser provides caret, selection, typing, IME, spell-check, mobile keyboard, undo.
- Output DOM differs between browsers (Enter, bold, merges, empty `<br>`); treat the DOM as a view.
- `execCommand` is deprecated but still the only way to edit with native undo.
- `beforeinput` (cancelable, before change) and `input` (after); `inputType` names the edit; `getTargetRanges()`.
- IME: composition events, `isComposing`; never re-render mid-composition.
- Paste: cancel and insert `text/plain` as a text node, or sanitise HTML with an allow-list; never `innerHTML` raw clipboard HTML.
- Editors (ProseMirror, Lexical, Slate) keep a model and use `beforeinput` plus `MutationObserver`.
- Add `role="textbox"`, `aria-multiline` and a label.

## Key takeaways {#key-takeaways}

- `contenteditable` gives you the browser's editing engine for free, but not a consistent output format.
- Control edits before they happen with `beforeinput` and its `inputType`, rather than cleaning up afterwards.
- Pasted HTML is untrusted input; plain-text paste or allow-list sanitisation prevents XSS.
- Respect IME composition, or users of many languages cannot type.
- For anything beyond light formatting, use an editor library that treats the DOM as a rendering of its own model.
