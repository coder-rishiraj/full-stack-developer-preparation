---
summary: The asynchronous Clipboard API lets a page copy and paste text and images through `navigator.clipboard`, under rules that stop a page from silently reading what you copied elsewhere. You will learn how reading and writing work, why they need a secure context and a user gesture, and how browsers differ in the permission model.
difficulty: intermediate
minutes: 40
objectives:
  - Explain why clipboard access is asynchronous, gated and limited to secure contexts
  - Implement a reliable "copy to clipboard" button with `writeText` and handle its failure
  - Read text and rich data with `readText` and `read`, and explain when each prompts the user
  - Compare the Chromium and Firefox/Safari permission models for clipboard reading
  - Choose between `navigator.clipboard` and the `copy`/`paste` events for a given feature
---

## Introduction

Almost every developer-facing site has a small button next to a code block that says "Copy". Password managers copy a generated password, chat apps paste screenshots, spreadsheets paste tables from other programs. All of these need the page to talk to the operating system's **clipboard**: the shared buffer that holds whatever the user last copied, in any application.

That buffer is sensitive. In the last minute a user may have copied a password, a one-time code, a private message or a bank account number. If any open tab could read the clipboard whenever it liked, every advert iframe would be a keylogger for copied text. If any tab could *write* to it freely, a page could swap the account number you just copied for its own before you paste it into your bank.

The **Clipboard API** is the browser's answer: an asynchronous interface on `navigator.clipboard` with four methods — `writeText`, `readText`, `write` and `read` — that the browser only honours when the page is trustworthy enough and the user has clearly asked for the action. This lesson explains the methods, then the rules around them, because in practice almost every clipboard bug is a rules bug, not an API bug.

## Before you start

- **Promises and `async`/`await`** — every clipboard method returns a promise that can reject. See [[b1-promises]] and [[b1-async-await]].
- **DOM events** — the older clipboard model is event-based (`copy`, `cut`, `paste`). See [[b3-dom-events]]; the events themselves are covered in [[b3-clipboard-events]].
- **The Permissions API** — useful for understanding how browsers track "allowed / denied / ask". See [[b3-permissions-api]].
- **Blob** — images and rich content travel as `Blob` objects. See [[b3-blob-file]].

## The intuition

Think of the clipboard as a shared tray on a desk that several people use. Putting something *into* the tray is fairly harmless if you do it because the owner asked you to ("copy this for me"). Taking something *out* of the tray is much more sensitive, because the tray may hold something someone else put there. So the browser treats the two directions differently: writing needs a recent click or key press from the user, while reading needs either a click *and* explicit consent, or a browser-drawn "Paste" button the user has to press.

There is a second, older way to reach the tray: when the user presses Ctrl+C or Ctrl+V, the browser fires `copy` or `paste` events, and your handler can see or change the data *for that one operation*. That route needs no permission, because the user has already performed the action. The async API exists for the cases where you want to start the operation yourself, from a button, without depending on a keyboard shortcut.

## Two generations of clipboard access

Before the async API, pages copied text with `document.execCommand('copy')`. You had to put the text into a hidden `<textarea>`, select it, call `execCommand`, then remove the element. It was synchronous, it blocked the page while the operating system was contacted, it could only copy the current selection, and it gave no reliable way to read. `execCommand` is now marked deprecated in the HTML editing specification, although browsers still support it.

The async API fixes each problem:

| | `document.execCommand('copy')` | `navigator.clipboard` |
|---|---|---|
| Style | Synchronous, returns `true`/`false` | Promise-based |
| What it copies | Whatever is currently selected | Any string or `ClipboardItem` you pass |
| Reading | `execCommand('paste')` is disabled for web pages | `readText()` and `read()` with consent |
| Errors | A boolean with no reason | A rejected promise with a `DOMException` |
| Status | Deprecated, kept for compatibility | Current standard |

It is asynchronous because the clipboard is owned by the operating system. Fetching a large image from it, converting formats, or waiting for the user to answer a permission prompt can all take time, and a synchronous call would freeze the main thread for that whole wait (see [[b3-browser-event-loop]]).

## navigator.clipboard.readText / writeText {#b3-clipboard-read-write}

`navigator.clipboard.writeText(text)` puts a plain string on the system clipboard, replacing whatever was there. `navigator.clipboard.readText()` returns the clipboard's plain-text contents. Both return promises: `writeText` resolves with `undefined` once the text is on the clipboard, and `readText` resolves with a string. Either one rejects with a `DOMException` — usually `NotAllowedError` — if the browser refuses the request.

### Writing text: the copy button

The most common use is a copy button. Here is a complete version, written as a page you could open in a browser:

```html title="copy-button.html"
<pre id="snippet">npm install zod</pre>
<button id="copy" type="button">Copy</button>
<span id="status" role="status"></span>

<script type="module">
  const button = document.querySelector('#copy');
  const status = document.querySelector('#status');

  button.addEventListener('click', async () => {
    const text = document.querySelector('#snippet').textContent;
    try {
      await navigator.clipboard.writeText(text);
      status.textContent = 'Copied';
    } catch (err) {
      // NotAllowedError: insecure page, no user gesture, or blocked by policy.
      status.textContent = 'Press Ctrl+C to copy';
      console.error(err.name, err.message);
    }
  });
</script>
```

Three details matter here. The call happens **inside the click handler**, so it carries the user's gesture (explained in the next section). The code **awaits** the promise before saying "Copied", because the write can still fail after the call returns. And the `catch` gives the user a fallback rather than a silent no-op; a status element with `role="status"` also tells screen-reader users what happened.

`writeText` only ever writes the `text/plain` format. If you copy a string containing HTML tags, the user pastes those tags as literal characters. To copy formatted content, use `write()` with a `ClipboardItem`, shown below.

### Reading text

`readText()` is symmetrical, but much more restricted:

```js title="paste-button.js"
// Assumes <button id="paste"> and <textarea id="target"> exist on the page.
document.querySelector('#paste').addEventListener('click', async () => {
  try {
    const text = await navigator.clipboard.readText();
    document.querySelector('#target').value = text;
  } catch (err) {
    console.warn('Clipboard read refused:', err.name);
  }
});
```

What happens when the user clicks depends on the browser, and this was described from the specifications and vendor documentation rather than run here:

- **Chromium** (Chrome, Edge, Opera) asks for the `clipboard-read` permission the first time, showing a prompt. Once granted for the origin, later reads succeed without a prompt as long as the tab is focused.
- **Firefox** (from version 125) and **Safari** do not use a stored permission. Each read that was not triggered by a paste shortcut shows a small native "Paste" menu next to the pointer; the promise resolves only if the user clicks it, and rejects if they click elsewhere.

In every browser, reading requires the document to be **focused**: calling `readText()` from DevTools while the console has focus typically rejects with `NotAllowedError: Document is not focused`. That error surprises many people testing in the console.

`readText()` returns an empty string when the clipboard holds no text (for example, only an image). It does not reject for that case, so check for `''` if your feature needs content.

### Rich content: write() and read()

For anything beyond plain text, the API uses **`ClipboardItem`**: an object mapping MIME types to data (a `Blob`, a string, or a promise of either). One item can carry several representations of the same content, and the pasting application picks the best one it understands.

```js title="copy-rich.js"
// Copies the same content as HTML (for rich editors) and plain text (for everything else).
async function copyRich(html, plain) {
  const item = new ClipboardItem({
    'text/html': new Blob([html], { type: 'text/html' }),
    'text/plain': new Blob([plain], { type: 'text/plain' }),
  });
  await navigator.clipboard.write([item]);
}
```

Pasting into a word processor would then keep the bold text; pasting into a terminal would get the plain version. Browsers only guarantee three types for writing: `text/plain`, `text/html` and `image/png`. Other types throw unless they use the `web ` prefix ("web custom formats", supported in Chromium since version 104), which only other web pages and apps that opt in can read. When reading HTML back, browsers sanitise it, removing scripts and event handlers, so a page cannot smuggle executable markup through the clipboard.

Reading rich data uses `read()`, which resolves with an array of `ClipboardItem`s. Each item lists its `types`, and `getType(type)` returns a promise of a `Blob`:

```js title="paste-image.js"
async function pasteFirstImage() {
  const items = await navigator.clipboard.read();
  for (const item of items) {
    const type = item.types.find((t) => t.startsWith('image/'));
    if (type) {
      const blob = await item.getType(type);
      return URL.createObjectURL(blob); // usable as an <img src>
    }
  }
  return null;
}
```

### The Safari image-copy pattern

Safari ends the user's gesture as soon as your handler awaits anything. If you `await fetch(...)` an image and *then* call `write`, the gesture has expired and the write is refused. The portable fix is to pass a **promise** into `ClipboardItem` so `write` is called synchronously within the click, while the data arrives later:

```js title="copy-chart.js"
button.addEventListener('click', () => {
  const pngPromise = fetch('/chart.png').then((r) => r.blob());
  // write() is called immediately, inside the gesture; the browser waits for the Blob.
  navigator.clipboard.write([new ClipboardItem({ 'image/png': pngPromise })]);
});
```

Chromium also accepts promises in `ClipboardItem` (since version 98), so this pattern works across current browsers.

## Clipboard Permissions {#b3-clipboard-permissions}

Clipboard permissions are the rules a browser checks before it performs a clipboard operation. They exist because the clipboard crosses a trust boundary: its contents come from every application on the machine, and whatever a page writes will be pasted into those applications. There are four layers of rules, and a request must pass all of them.

### 1. Secure context

`navigator.clipboard` exists only in a **secure context**: a page served over HTTPS, or from `localhost`/`127.0.0.1`, or a `file:` URL in some browsers. On a plain `http://` page on a real host, `navigator.clipboard` is `undefined`, so `navigator.clipboard.writeText(...)` throws a `TypeError` before any permission check. This is the reason a copy button that works on a developer's laptop (`http://localhost`) breaks on an internal staging server reached over plain HTTP. Check `window.isSecureContext` when debugging.

### 2. User activation

Browsers track **user activation**: whether the user has recently clicked, tapped or pressed a key on the page. HTML defines *transient activation*, which starts at such an input and lasts for a short time (browsers use a few seconds). Writing to the clipboard requires transient activation in Firefox and Safari, and Chromium also refuses writes from background tabs. So `writeText` inside a click handler works; the same call in a `setTimeout` long after page load, or straight after a slow network request, may not. Safari is the strictest: as noted above, the activation does not survive an `await`.

### 3. Focus

The document must have focus. A read or write from an unfocused tab or from code running while DevTools has focus is refused. This mostly matters in testing and in iframes.

### 4. Permission state

On top of those checks, Chromium integrates the clipboard with the Permissions API using two names: `clipboard-read` and `clipboard-write`. You can query them:

```js title="query-clipboard-permission.js"
// Chromium only: Firefox and Safari throw a TypeError for these names.
async function clipboardReadState() {
  try {
    const status = await navigator.permissions.query({ name: 'clipboard-read' });
    return status.state; // 'granted' | 'denied' | 'prompt'
  } catch {
    return 'unsupported';
  }
}
```

In Chromium, `clipboard-write` is granted automatically to active, focused pages, so a copy button never shows a prompt. `clipboard-read` starts as `prompt`; the first `readText()` or `read()` shows a permission dialog, and the user's choice is remembered for the origin. Firefox and Safari do not expose these permission names and instead rely on the per-read "Paste" menu described earlier. Code must therefore never *require* `permissions.query` to succeed — treat it as a hint and always handle the rejected promise of the actual clipboard call.

The table below summarises the model (current stable browsers, late 2026; behaviour has changed across versions, so test on your target browsers).

| Operation | Chromium | Firefox | Safari |
|---|---|---|---|
| `writeText` / `write` | Allowed in focused page; no prompt | Needs user activation | Needs user activation, lost after `await` |
| `readText` / `read` | `clipboard-read` permission prompt, remembered | "Paste" menu per read (Firefox 125+) | "Paste" menu per read |
| Permissions API names | `clipboard-read`, `clipboard-write` | Not supported | Not supported |

### Iframes and Permissions Policy

A cross-origin iframe — an embedded widget, a code playground — does not get clipboard access by default. The parent page has to delegate it with the `allow` attribute, which sets the frame's **Permissions Policy** (see [[b3-permissions-policy]]):

```html title="embed.html"
<iframe src="https://playground.example.com" allow="clipboard-read; clipboard-write"></iframe>
```

Without `clipboard-write` in the `allow` list, the widget's copy button fails with `NotAllowedError` even though the same code works when the widget is opened directly. A site can also forbid clipboard access for all its frames with a `Permissions-Policy` response header.

## How it works internally

When your code calls `writeText`, the browser does not touch the operating system immediately. The call runs on the main thread and performs the cheap checks synchronously: does a secure context exist, is the document focused, is there activation where needed, does the Permissions Policy allow it. If any check fails, the promise is rejected. Otherwise the browser returns a pending promise and hands the data to its browser process, which is the only process allowed to talk to the operating system clipboard (renderer processes are sandboxed). The browser process writes the data, possibly converting formats, and posts a task back to your page that resolves the promise.

```mermaid title="Lifecycle of a clipboard write"
sequenceDiagram
    participant P as Page script
    participant R as Renderer checks
    participant B as Browser process
    participant OS as OS clipboard
    P->>R: writeText("npm install zod")
    R->>R: secure context, focus, activation, policy
    R-->>P: pending promise
    R->>B: request write
    B->>OS: set text/plain
    OS-->>B: ok
    B-->>P: task resolves the promise
```

Reading follows the same path in reverse, with one extra step: if a permission prompt or a "Paste" menu is needed, the promise stays pending until the user answers. That wait can last indefinitely, which is a concrete reason the API had to be asynchronous.

## Choosing between the async API and clipboard events

The async API is for operations *your UI* starts: a Copy button, a "Paste from clipboard" menu item. The `copy`, `cut` and `paste` events are for operations *the user* starts with shortcuts or the context menu. If you want to change what Ctrl+C puts on the clipboard (for example, appending an attribution line), or to accept images pasted into a chat box, handle the event and use `event.clipboardData`; no permission is needed, because the user already chose to copy or paste. Those events are taught in [[b3-clipboard-events]].

A good chat input often uses both: a `paste` listener for Ctrl+V, and an optional button that calls `navigator.clipboard.read()` for users who prefer clicking.

## In real systems

Documentation sites and GitHub use `writeText` for code-block copy buttons, with a temporary "Copied" label. Design tools such as Figma use `write()` with several representations — an internal format under a `web ` type or encoded inside HTML, plus `text/html` and `image/png` — so pasting back into the tool preserves the full object while pasting into a document gives an image. Password managers copy secrets with `writeText` and some clear them after a delay by writing an empty string, which only works while the user still has the page focused. Remote-desktop and cloud-IDE products use `readText` to sync the local clipboard into the remote session and explain the permission prompt in their onboarding, because a denied `clipboard-read` permission in Chromium is remembered and has to be reset from site settings.

## Trade-offs and alternatives

The async API is the right default for new code. Its cost is variability: whether a call prompts, succeeds or fails depends on the browser, the page's security, focus, and how long ago the user clicked. That makes it harder to test automatically; browser automation tools usually grant `clipboard-read` explicitly in Chromium and avoid reading in other engines.

`execCommand('copy')` still works in all major browsers and is sometimes kept as a fallback for non-secure pages, but it is deprecated and cannot read. For pasting, the `paste` event is often better than `readText()` because it needs no permission and works identically everywhere; its limit is that the user must initiate it.

## Common mistakes

> [!MISTAKE] Copying after an unrelated `await`
> Fetching data and then calling `writeText` loses the user gesture in Safari and sometimes in other browsers after a long delay. Either fetch the text before the click, or pass a promise into `ClipboardItem` so `write` runs inside the gesture.

- **Testing in the console.** `readText()` from DevTools fails with "Document is not focused". Trigger it from a button on the page instead.
- **Assuming `navigator.clipboard` exists.** It is `undefined` on plain HTTP. Feature-detect with `if (navigator.clipboard)` and show a fallback.
- **Reporting success before the promise resolves.** Showing "Copied" synchronously hides failures. Await the call.
- **Requiring `permissions.query({ name: 'clipboard-read' })`.** It throws in Firefox and Safari; treat it as optional.
- **Copying HTML with `writeText`.** The user pastes literal tags. Use `write()` with `text/html` and a `text/plain` fallback.
- **Forgetting the iframe `allow` attribute.** Embedded widgets need `allow="clipboard-write"` from the parent.

## Interview perspective

A common question is "Why can't a page read the clipboard at any time?" A strong answer names the threat (the clipboard holds data from every application, including secrets) and the mitigations: secure context, user activation, focus, and an explicit permission or per-read paste confirmation. A follow-up is "Why is the API asynchronous?" — because the operating system owns the clipboard, conversion can be slow, and a read may wait for a user's answer to a prompt. Interviewers also like "Your copy button works locally but not in staging" (plain HTTP, so no secure context) and "It works in Chrome but not Safari" (gesture lost after an `await`; fix with a promise inside `ClipboardItem`).

```quiz
Q: A copy button calls `await fetch('/token')` and then `navigator.clipboard.writeText(token)`. It works in Chrome but fails in Safari. Why?
- [ ] Safari does not support `writeText`
- [ ] Safari requires the `clipboard-write` permission to be granted in settings
- [x] Safari's user activation ends at the `await`, so the write no longer counts as user-initiated
- [ ] `fetch` responses cannot be copied to the clipboard
> Safari requires the clipboard call to happen synchronously within the gesture. Passing
> `fetch(...).then(r => r.blob())` into a `ClipboardItem` and calling `write` immediately keeps
> the gesture. Safari does support `writeText`, and it has no `clipboard-write` setting to grant.
```

```quiz
Q: What does `navigator.clipboard.readText()` do in Chromium the first time a site calls it from a click?
- [ ] Returns an empty string silently
- [x] Shows a `clipboard-read` permission prompt and resolves only if the user allows it
- [ ] Shows a native "Paste" menu for every read
- [ ] Throws a `TypeError` because reading is not supported
> Chromium models reading as the `clipboard-read` permission and remembers the answer per
> origin. The per-read "Paste" menu is the Firefox and Safari model. An empty string is returned
> only when the clipboard holds no text.
```

```quiz
Q: A widget inside a cross-origin iframe cannot write to the clipboard, but works when opened directly. What fixes it?
- [ ] Calling `navigator.permissions.request('clipboard-write')`
- [ ] Serving the widget over HTTP instead of HTTPS
- [x] Adding `allow="clipboard-write"` to the `<iframe>` in the parent page
- [ ] Using `readText` before `writeText`
> Cross-origin frames get clipboard access only when the embedding page delegates it through
> Permissions Policy. There is no standard `permissions.request` method, and HTTP would remove
> the secure context entirely.
```

## Practice

1. Build a copy button that falls back to selecting the text and showing "Press Ctrl+C" when `navigator.clipboard` is missing or the write rejects. Test it on `http://localhost` and on a LAN IP over HTTP and explain the difference.
2. Write a function that copies a table both as `text/html` and as tab-separated `text/plain`. Paste it into a spreadsheet and a plain text editor.
3. Add a "Paste image" button to a page that previews the first image on the clipboard, and log what happens in Chromium versus Firefox.
4. Embed the page from exercise 1 in a cross-origin iframe with and without `allow="clipboard-write"` and record the error names.

## Quick revision {#quick-revision}

- `navigator.clipboard`: `writeText(str)`, `readText()`, `write([ClipboardItem])`, `read()`; all return promises.
- Available only in secure contexts (HTTPS, localhost); `undefined` on plain HTTP.
- Errors are `DOMException`s, usually `NotAllowedError`; always `try`/`catch`.
- Writing: needs a focused document and, in Firefox/Safari, transient user activation; Safari loses it after `await`.
- Reading: Chromium uses the remembered `clipboard-read` permission; Firefox 125+ and Safari show a "Paste" menu per read.
- `permissions.query` supports `clipboard-read`/`clipboard-write` in Chromium only.
- `ClipboardItem` maps MIME types to Blobs or promises; guaranteed types are `text/plain`, `text/html`, `image/png`; custom types need the `web ` prefix.
- Cross-origin iframes need `allow="clipboard-read; clipboard-write"`.
- `copy`/`cut`/`paste` events handle user-initiated shortcuts without permission.
- `document.execCommand('copy')` is deprecated; keep it only as a fallback.

## Key takeaways {#key-takeaways}

- The clipboard is shared with every application, so browsers gate it behind secure context, focus, user activation and permission.
- Call clipboard methods directly inside the user's event handler and await them before reporting success.
- Writing is lightly restricted; reading is heavily restricted and the prompt model differs between Chromium and Firefox/Safari.
- Use `ClipboardItem` for rich content and pass promises into it to keep the user gesture.
- Use the async API for UI-initiated actions and clipboard events for keyboard-initiated ones.
