---
summary: Event handlers can be written as HTML attributes (onclick="...") or assigned as properties (el.onclick = fn). You will learn what the browser really builds from that attribute text, why its scope and return value behave strangely, how it interacts with addEventListener, and why modern code and Content Security Policy avoid it.
difficulty: intermediate
minutes: 40
objectives:
  - Explain what function the browser compiles from an onclick attribute, including its parameter, this and scope chain
  - Predict how attribute handlers, property handlers and addEventListener listeners share and order one event
  - Debug name-resolution surprises such as onclick="open()" calling document.open
  - Explain why a Content Security Policy blocks inline handlers and how to migrate them
  - Choose between event handler properties and addEventListener for a given job
---

## Introduction

The oldest way to react to a click is to write JavaScript straight into the HTML:

```html title="inline.html"
<button onclick="alert('Saved')">Save</button>
```

This is an **inline event handler**: an HTML attribute whose name is `on` plus an event type, and whose value is JavaScript source code. It looks like a tiny script stuck to an element, and for a demo page it works. But the browser does not treat that text as a script. It turns it into a *function* with an unusual parameter list, an unusual `this`, and a scope chain that no ordinary JavaScript function has. Those details explain a set of bugs that still show up in real code: a button that wipes the page when it calls `open()`, a handler that cannot find a function defined in a module, a page that breaks the day a security team adds a Content Security Policy.

Inline handlers also have a close relative, the **event handler property** (`button.onclick = fn`). Both write to the same hidden slot on the element, which is why mixing them overwrites code silently. This lesson covers both forms, shows exactly how they relate to `addEventListener` ([[b3-add-event-listener]]), and ends with when — rarely — each is still the right choice.

## Before you start

- **The DOM tree and elements** — what an element object is and how attributes map to it. See [[b3-dom]] and [[b3-attribute-vs-property]].
- **`addEventListener` and the event object** — the modern listener API this lesson compares against. See [[b3-add-event-listener]] and [[b3-event-object]].
- **`this` in JavaScript** — how a function's `this` is decided by the call. See [[b1-this]].
- **Global scope and `window`** — why some names are globals and others are not. See [[b3-window-global-scope]].

## The intuition

Think of every element as having a row of labelled hooks, one per event type: an `onclick` hook, an `oninput` hook, an `onkeydown` hook. Each hook can hold **at most one** function. The HTML attribute and the JavaScript property are two different ways of hanging something on the same hook — and hanging something new knocks off what was there.

`addEventListener` is different: it is a list on which any number of listeners can be queued. The hook itself is also attached to that list. When the hook first gets a function, the browser adds one entry to the element's listener list that means "call whatever is on the hook now". That entry is how handler properties and normal listeners end up running in one well-defined order.

The analogy stops working in one place: the attribute does not hang a function directly. It hangs *source text*, and the browser compiles that text into a function lazily, the first time it is needed.

## Three ways to attach a handler

The same click can be handled in three ways:

```html title="three-ways.html"
<button id="save" onclick="console.log('1: attribute')">Save</button>
<script>
  const save = document.getElementById('save');

  // 2: property — replaces the attribute's handler on the same slot
  // save.onclick = () => console.log('2: property');

  // 3: addEventListener — adds to a list, never replaces
  save.addEventListener('click', () => console.log('3: listener'));
</script>
```

Clicking the button prints:

```output
1: attribute
3: listener
```

If you uncomment the property line, the output becomes `2: property` followed by `3: listener`. The attribute's code is gone, because the property assignment replaced it in the shared slot.

| Form | How many per event per element | Removal | Code lives in |
|---|---|---|---|
| `onclick="..."` attribute | One | `removeAttribute('onclick')` | HTML source (a string) |
| `el.onclick = fn` property | One (same slot as the attribute) | `el.onclick = null` | JavaScript |
| `el.addEventListener('click', fn)` | Any number | `removeEventListener` or an `AbortSignal` | JavaScript |

## What the browser builds from the attribute

When the parser sees `onclick="console.log('1: attribute')"`, the HTML standard says the slot is given an **uncompiled handler**: just the string and where it came from. Nothing is parsed as JavaScript yet. Compilation happens the first time the handler's value is needed — when a click is dispatched, or when script reads `save.onclick`.

At that moment the browser wraps the attribute text in a function. For almost every event the result is equivalent to:

```js title="what-onclick-becomes.js"
function onclick(event) {
  console.log('1: attribute');
}
```

You can see this yourself: reading the property returns the compiled function.

```html title="read-the-property.html"
<button id="b" onclick="console.log(event.type, this.id)">Go</button>
<script>
  const b = document.getElementById('b');
  console.log(String(b.onclick));
  b.click();
</script>
```

```output
function onclick(event) {
console.log(event.type, this.id)
}
click b
```

Three facts follow from this wrapping:

1. **The event is available as `event`**, because that is the parameter name. It is not the deprecated global `window.event`, although in browsers both happen to point at the current event during dispatch.
2. **`this` is the element the handler is attached to** (the event's `currentTarget`), because the browser calls the function with the element as `this`. That is why `onclick="this.disabled = true"` works. An arrow function written *inside* the attribute would capture that same `this`.
3. **The body is a function body, so `return` is allowed** — and the return value means something, as the next section shows.

One event is different. The `error` handler on `window` (written as `<body onerror>` or `window.onerror = ...`) is compiled with five parameters: `event, source, lineno, colno, error`. This lets the old-style global error handler receive the message, file and position as arguments.

Because compilation is lazy, a **syntax error** in the attribute does not appear when the page loads. It is reported the first time the handler is needed, and the slot then behaves as if it were empty. A typo in `onclick="save("` is silent until someone clicks.

## The return value: `return false`

For event handlers (but not for `addEventListener` listeners), the return value is inspected after the call. If a handler returns exactly `false`, the browser calls `preventDefault()` on the event:

```html title="return-false.html"
<a href="/delete" onclick="return confirm('Really delete?')">Delete</a>
```

If the user cancels the dialog, `confirm` returns `false`, the handler returns `false`, and the link is not followed. This pattern is everywhere in older code. Two details catch people out:

- The `return` keyword is required. `onclick="confirm('Sure?')"` calls `confirm` but throws the answer away, so the link is always followed.
- `return false` in an attribute handler only cancels the default action. It does **not** stop propagation. (In jQuery, `return false` from a handler did both, which is where the confusion comes from.)

There are two exceptions to the rule. For `window`'s `error` handler the meaning is reversed: returning `true` cancels the event, which suppresses the default "Uncaught error" console report. And for `beforeunload`, returning a non-empty string historically asked the browser to show the "Leave site?" dialog; modern code calls `event.preventDefault()` instead (see [[b3-beforeunload-unload]]).

Returning `false` from a listener added with `addEventListener` does nothing at all. There you must call `event.preventDefault()` explicitly ([[b3-event-preventdefault]]).

## The strange scope chain

This is the part of inline handlers that has no equivalent elsewhere in JavaScript. When the attribute text is compiled, the function's scope chain is built specially. When the body uses a bare name, the browser looks it up in this order:

1. The **element** itself (its properties and methods).
2. The element's **form owner**, if the element belongs to a form (or is the form).
3. The **document**.
4. The global object, `window`.

It behaves as if the body were wrapped in nested `with (window) { with (document) { with (form) { with (element) { ... } } } }` blocks. Any property on the element, the form or the document **shadows** a global of the same name. That leads to real bugs:

```html title="shadowing.html"
<form>
  <input name="query" value="cats">
  <button type="button" onclick="console.log(type, query.value)">Log</button>
  <button type="button" onclick="open('/help')">Help</button>
</form>
```

Clicking **Log** prints:

```output
button cats
```

`type` was never declared, but the button has a `type` property, so it resolves to `"button"`. `query` is not a global variable either; the form has a named property `query` (its input named `query`), so `query.value` is `"cats"`. Handy for a two-line demo, confusing for anyone reading the code later.

Clicking **Help** is worse. The author meant `window.open('/help')`, but `open` is found on the **document** first, so the browser calls `document.open('/help')`. That clears the current document and the page goes blank. The same trap applies to names like `close`, `write`, `title`, `action`, `reset`, `submit`, `name` and `id`. A function called `submit()` that you wrote yourself will never run from a handler inside a form, because `form.submit` is found first.

The extended scope chain exists only for handlers compiled from attributes. A function assigned with `el.onclick = fn` uses the normal lexical scope of the place it was written, like any other JavaScript function.

> [!WARNING] Modules do not create globals
> A function declared in `<script type="module">` is not a property of `window`. An attribute like `onclick="save()"` searches element, form, document and `window`, does not find `save`, and throws `ReferenceError: save is not defined` on click. The same happens with bundled code. Either attach the listener from the module, or export the function to `window` on purpose (`window.save = save`).

## Attribute, property and listener in one list

Here is the precise rule for how the forms interact. Each element keeps an ordered **event listener list** per event type. The first time an event handler slot for `click` gets a non-null value — from the attribute or from the property — the browser appends one special listener to that list. That listener calls whatever function is currently in the slot.

From that rule:

- **Replacing the handler keeps its position.** Assigning `el.onclick` again only changes what is in the slot; the special listener stays where it was in the list.
- **Setting the handler to `null` removes the listener.** If you set a new handler later, a new special listener is appended at the **end** of the list.
- **`removeEventListener` cannot remove a handler property**, because you never had a reference to the special listener. Use `el.onclick = null` or `removeAttribute('onclick')`.
- **Assigning a non-function, such as a string, stores `null`.** `el.onclick = "doThing()"` does not compile anything; it clears the slot. Only `setAttribute('onclick', 'doThing()')` compiles text.

```js title="ordering.js"
const btn = document.createElement('button');
document.body.append(btn);

btn.onclick = () => console.log('handler v1');
btn.addEventListener('click', () => console.log('listener'));
btn.onclick = () => console.log('handler v2'); // same slot, same position

btn.click();
```

```output
handler v2
listener
```

The handler was registered first, so it runs first, even though the function in its slot was replaced after the listener was added. If you added `btn.onclick = null` before the last assignment, the handler would be removed and re-added at the end, and the output would be `listener` then `handler v2`.

Inline handlers take part in the normal event flow: they run during the bubbling phase (they cannot be capturing), at the target and on every ancestor that has one ([[b3-event-bubbling]]). An exception thrown inside one handler is reported to the console but does not stop the other listeners for the same event.

### Handlers on `<body>` that belong to `window`

A few attributes on `<body>` (and `<frameset>`) do not attach to the body element at all. `onload`, `onerror`, `onresize`, `onscroll`, `onfocus`, `onblur`, `onpopstate`, `onhashchange`, `onbeforeunload` and the other window events are forwarded to `window`. So `<body onload="init()">` is the same slot as `window.onload`, and a later `window.onload = other` in a script silently replaces `init`. This is the classic way two scripts on a legacy page break each other.

## Security: why CSP blocks inline handlers

Inline handlers turn strings into code. That makes them the favourite delivery vehicle for **cross-site scripting** (XSS, see [[b3-xss]]). Setting `innerHTML` with untrusted text will not execute `<script>` tags, but it will happily create:

```html title="xss-payload.html"
<img src="does-not-exist" onerror="stealCookies()">
```

The image fails to load, the `error` event fires, and the attacker's handler runs. This is why sanitizers strip every `on*` attribute, and why a strict **Content Security Policy** (CSP, see [[b3-csp]]) treats inline handlers like inline scripts.

With a policy such as `Content-Security-Policy: script-src 'self'`, the browser refuses to compile any inline handler. The click does nothing and the console shows a CSP violation. Allowing them again needs `'unsafe-inline'`, which also re-enables injected handlers and so throws away most of the protection. **Nonces do not help**: a nonce is an attribute on a `<script>` element, and there is nowhere to put one on an `onclick`. CSP Level 3 added `'unsafe-hashes'`, which, together with a hash of the exact handler text, allows specific known handlers; it exists to ease migration, not as a long-term design ([[b3-csp-inline-scripts]]).

Migrating is mechanical. Move the code into a script and attach it with `addEventListener`, using a `data-*` attribute if the HTML needs to pass a value:

```html title="migrated.html"
<button data-action="delete" data-id="42">Delete</button>
<script type="module">
  document.addEventListener('click', (event) => {
    const button = event.target.closest('[data-action="delete"]');
    if (!button) return;
    if (!confirm('Really delete?')) return;
    console.log('deleting', button.dataset.id);
  });
</script>
```

One delegated listener ([[b3-event-delegation]]) replaces any number of inline attributes, works for buttons added later, and passes a strict CSP.

## In real systems

**Framework props are not inline handlers.** In React, `<button onClick={save}>` looks like an attribute but never reaches the HTML as one. React stores the function and, since React 17, handles events through listeners it attaches at the root container ([[b4-synthetic-events]]). Server-rendered React output contains no `onclick` attributes, so it is CSP-friendly. Vue's `@click` and Angular's `(click)` likewise compile to `addEventListener` calls. In plain HTML, `onclick` must be lowercase; `onClick` in a string of HTML is the same attribute only because HTML attribute names are case-insensitive.

**Handler properties are still common for one-owner objects.** For objects that only one piece of code controls, the "one slot" rule is a convenience, not a risk: `xhr.onload`, `ws.onmessage`, `worker.onmessage`, `img.onload` on an image you created, `request.onsuccess` in IndexedDB. Reassigning replaces the old function, so you never accumulate duplicate listeners.

**Legacy and email HTML.** Server-rendered templates from the 2000s, admin panels and CMS output often contain `onclick`, `onchange` and `onsubmit` attributes. When adding a CSP to such an app, these are the first things to find and migrate; a report-only policy ([[b3-csp-report-only]]) lists every one that would be blocked.

## Trade-offs and alternatives

| | Inline attribute | Handler property | `addEventListener` |
|---|---|---|---|
| Multiple handlers per event | No | No | Yes |
| Capturing phase | No | No | Yes (`capture: true`) |
| `once`, `passive`, `signal` options | No | No | Yes ([[b3-event-listener-options]]) |
| Works under strict CSP | No | Yes | Yes |
| Scope | Element → form → document → window | Normal lexical | Normal lexical |
| Separation of HTML and behaviour | No | Yes | Yes |

The single real advantage of the attribute is that it needs no script to find the element: the behaviour is right there in the markup, and it works before any external script has loaded. For quick prototypes, teaching and some static pages that is acceptable. For application code, the one-slot rule, the surprising scope and the CSP conflict make `addEventListener` the default. Use a handler property when you deliberately want "exactly one handler, replace the old one", typically on objects you created yourself.

## Common mistakes

**Calling a module function from an attribute.** `onclick="save()"` with `save` defined in a module or a bundle throws a `ReferenceError` on click. Attach the listener from the module instead.

**Calling a function whose name collides.** `open()`, `close()`, `submit()`, `reset()` or a variable called `name` inside a handler resolves to the document's or form's member first. Rename your function, or call it explicitly as `window.myFunction()`.

**Forgetting `return`.** `onclick="confirm('Sure?')"` never cancels anything; write `onclick="return confirm('Sure?')"`, or better, a listener that calls `event.preventDefault()`.

**Expecting `return false` to work in `addEventListener`.** It is ignored there. Call `event.preventDefault()`, and `event.stopPropagation()` if that is also what you meant.

**Assigning a string to a property.** `el.onclick = "go()"` sets the handler to `null`. Assign a function.

**Two scripts both setting `window.onload`.** The second silently replaces the first. Use `window.addEventListener('load', ...)`, or better, `DOMContentLoaded` or a `defer` script ([[b3-page-load-events]]).

**Trying `removeEventListener` on a handler.** It cannot match the internal listener. Set the property to `null`.

## Interview perspective

**"What is the difference between `onclick` and `addEventListener`?"** A strong answer goes beyond "one versus many": the property is a single slot shared with the HTML attribute; it registers one internal listener whose position is fixed when first set; it cannot capture or take options; and its return value of `false` cancels the default action, whereas `addEventListener` ignores return values.

**"What is `this` inside `onclick="..."`?"** The element the handler is on (`event.currentTarget`), because the browser calls the compiled function with that element as `this`. Follow-up: an arrow function assigned as `el.onclick = () => this` does *not* get the element; arrow functions keep the `this` of where they were defined ([[b1-this-arrow]]).

**"Why would `onclick="open()"` blank the page?"** Because attribute handlers resolve names through the element, its form and the document before `window`, so `open` is `document.open`. Interviewers like this because it tests whether you know the handler is compiled with a special scope.

**"Why do security teams ban inline handlers?"** Because any HTML injection can then execute code, and a CSP can only stop it if it forbids all inline handlers; nonces cannot be attached to attributes.

## Practice

1. Write a page with `<button onclick="console.log(this.tagName, typeof event)">`. Predict the output, then check it in DevTools. Then set `button.onclick = () => console.log(this)` from a classic script and explain the different result.
2. Add an attribute handler, then an `addEventListener` listener, then set the property to `null` and assign a new function. Predict the order of the two logs on the next click.
3. Take a form with `onsubmit="return validate()"` and an input with `onchange="update(value)"`. Migrate both to listeners attached from a module, keeping the behaviour identical.
4. Serve a page with the header `Content-Security-Policy: script-src 'self'` and an inline handler. Read the console message, then fix the page without loosening the policy.

```quiz
Q: A button has `onclick="console.log('A')"` in the HTML. A script then runs `btn.addEventListener('click', () => console.log('B'))` followed by `btn.onclick = () => console.log('C')`. What does a click print?
- [ ] A, B, C
- [ ] B, C
- [x] C, B
- [ ] A, C, B
> The attribute and the property share one slot. The slot's internal listener was registered when the attribute was parsed, before `B`, and replacing the function in the slot does not move that listener. So `C` replaces `A` and still runs first. `A, B, C` is wrong because a slot holds only one function.
```

```quiz
Q: Inside `<form><button type="button" onclick="reset()">Clear</button></form>`, the page also defines a global function `reset()`. What runs on click?
- [ ] The global `reset` function
- [x] The form's built-in `reset()` method
- [ ] Nothing; a `ReferenceError` is thrown
- [ ] Both, form first
> Attribute handlers look up names on the element, then its form owner, then the document, then `window`. The form's `reset` method is found before the global, so the form's fields are cleared and your function never runs.
```

```quiz
Q: Why does a nonce-based Content Security Policy still block `<button onclick="go()">`?
- [ ] Nonces only apply to stylesheets
- [ ] The browser cannot hash attribute values
- [x] A nonce is carried by a `<script>` element; an event handler attribute has no place to carry one
- [ ] Inline handlers are compiled before the CSP header is read
> CSP allows inline code that proves it is trusted. A script element proves this with its `nonce` attribute; an `onclick` attribute has nothing equivalent, so a policy without `'unsafe-inline'` (or `'unsafe-hashes'` with a matching hash) blocks it.
```

## Quick revision {#quick-revision}

- Inline handler = `on<event>="code"` attribute. Handler property = `el.on<event> = fn`. Both share **one slot** per event per element.
- The attribute text is compiled lazily into `function on<event>(event) { code }`; `window.onerror` gets `(event, source, lineno, colno, error)`.
- `this` = the element (currentTarget). Syntax errors appear only on first use.
- Returning `false` from a handler calls `preventDefault()`; it does not stop propagation. `window` `error`: return `true` to cancel. `addEventListener` ignores return values.
- Attribute handler scope: element → form owner → document → window. `open()` is `document.open()`; `submit()`/`reset()` in a form are the form's methods.
- Module and bundled functions are not globals, so inline handlers cannot see them.
- First non-null value registers one internal listener in the listener list; replacing keeps its position; `null` removes it; re-setting appends at the end. `removeEventListener` cannot remove it. Assigning a string sets `null`.
- Bubbling phase only; no options. `<body onload>` etc. are `window` handlers.
- CSP without `'unsafe-inline'` blocks inline handlers; nonces cannot apply; `'unsafe-hashes'` + hash for migration. `innerHTML` with `onerror` is a classic XSS vector.
- Prefer `addEventListener` (with delegation); use handler properties for single-owner objects like `ws.onmessage`.

## Key takeaways {#key-takeaways}

- An `onclick` attribute is source text that the browser compiles into a function with an `event` parameter, the element as `this`, and an unusual scope chain.
- The attribute and the property write to the same single slot, which owns one fixed position in the element's listener list.
- Names inside an attribute handler resolve on the element, form and document before globals, which causes silent collisions.
- `return false` cancels the default action only for handlers, never for `addEventListener` listeners.
- Inline handlers conflict with Content Security Policy and are an XSS vector; migrate them to listeners attached from scripts.
- Framework props like React's `onClick` are not inline handlers; they compile to listeners.
