---
summary: An HTML form is a small program the browser already knows how to run — it collects named values, checks them, encodes them and sends them as an HTTP request. You will learn exactly how submission, built-in validation and the Constraint Validation API work, so you can rely on the platform instead of re-implementing it badly.
difficulty: intermediate
minutes: 55
objectives:
  - Trace what the browser does between a click on a submit button and the HTTP request it sends
  - Choose between GET and POST and between the three form encodings for a given form
  - Use HTML validation attributes and explain which ValidityState flag each one sets
  - Implement custom validation rules with setCustomValidity and the invalid event
  - Compare checkValidity, reportValidity, submit and requestSubmit and pick the right one
---

## Introduction

Almost every web application asks users for data: a search box, a login screen, a checkout page, a settings panel. Long before JavaScript frameworks existed, HTML already had a complete answer for this — the `<form>` element. A form gathers values from its controls, checks them against rules you declare in markup, turns them into an HTTP request and navigates to the server's response. All of that happens with zero lines of JavaScript.

Modern applications often wrap forms in React or another framework, and it is easy to forget that the browser is still doing most of the work underneath. That matters because the browser's built-in behaviour is where most form bugs live: a field that is not submitted because it has no `name`, a button that submits when it was meant to open a menu, a validation message that never clears, an upload that arrives empty because someone set the `Content-Type` header by hand. Knowing the platform rules lets you diagnose those in minutes.

This lesson teaches the core of the platform's form model in four parts. First, **submission**: what gets sent, in which format, with which HTTP method. Second, **HTML5 validation**: the attributes that let the browser reject bad input before it leaves the page. Third, the **Constraint Validation API**: the JavaScript interface behind those attributes, which you use for custom rules and custom error UI. Fourth, the two methods that trigger validation on demand, **`checkValidity()` and `reportValidity()`**. The individual input types are covered in [[b3-input-types]], the events forms fire in [[b3-form-events-browser]], and turning a form into data for `fetch` in [[b3-form-serialization]].

## Before you start

- **The DOM** — selecting elements and reading properties such as `element.value`. See [[b3-dom-events]] for how events reach your handlers.
- **HTTP basics** — methods, headers, request bodies and status codes. See [[b3-browser-http]].
- **URLs and query strings** — how `?a=1&b=2` is structured. See [[b3-url-parsing]].

Browser behaviour described in this lesson follows the HTML Living Standard and MDN. The DOM examples are meant to run in a page; they were not run in a browser while writing this lesson, and the Node examples were.

## The intuition

Think of a form as a paper application you hand to a clerk. Each box on the paper has a label printed next to it (the control's `name`), and you write an answer in it (the `value`). Some boxes say "required" or "digits only", and a careful clerk refuses the paper before filing it if a box breaks its rule. Once it passes, the clerk copies every filled box onto an envelope in a fixed format, writes the destination address on the front (`action`) and chooses how to post it (`method`).

The analogy holds in one important way: **only labelled, filled-in boxes get copied**. A control without a `name`, a disabled control or an unticked checkbox is like a box the clerk skips. It breaks down in another: the browser's clerk can be bypassed completely. Anybody can send an HTTP request to your server without using your form at all, so browser validation improves the experience but never replaces checks on the server.

```mermaid title="From click to request"
flowchart TD
  A["User clicks submit / presses Enter"] --> B{"novalidate or formnovalidate?"}
  B -- no --> C{"All controls valid?"}
  C -- no --> D["Fire invalid events, show first error, stop"]
  C -- yes --> E["Fire submit event"]
  B -- yes --> E
  E --> F{"preventDefault() called?"}
  F -- yes --> G["Stop: script handles it"]
  F -- no --> H["Build entry list, fire formdata event"]
  H --> I["Encode per method and enctype"]
  I --> J["Navigate: GET or POST request"]
```

## Form submission (GET / POST) {#b3-form-submission}

**Form submission** is the process by which the browser turns the current state of a form's controls into an HTTP request and navigates to the result. You trigger it by clicking a submit button, by pressing Enter in a text field, or by calling `form.requestSubmit()` from script. Three attributes on the `<form>` decide what request is sent: `action` (the URL), `method` (the HTTP method) and `enctype` (how the body is encoded).

```html title="search.html"
<form action="/search" method="get">
  <label>Query <input name="q" value="red shoes"></label>
  <label>
    <input type="checkbox" name="inStock" value="yes" checked> In stock only
  </label>
  <label>Notes <input value="not sent: no name"></label>
  <button>Search</button>
</form>
```

Submitting this form navigates to `/search?q=red+shoes&inStock=yes`. Notice what is missing: the "Notes" field has no `name`, so it is not part of the request at all.

### Which controls are submitted

The browser builds an **entry list** — an ordered list of name/value pairs — by walking the form's controls in tree order. A control contributes an entry only if all of these hold:

- it has a non-empty `name` attribute;
- it is not `disabled` (and not inside a disabled `<fieldset>`);
- for checkboxes and radio buttons, it is checked;
- for buttons, it is the button that triggered the submission (the **submitter**);
- for `<select>`, one entry is added for each selected `<option>`.

Two details catch people out. A checkbox without a `value` attribute submits the string `"on"`. And an unchecked checkbox sends *nothing*, not `false`, so the server must treat a missing key as "unchecked". Note also the difference between `disabled` and `readonly`: a `readonly` field is submitted but the user cannot edit it, while a `disabled` field is neither editable nor submitted.

Controls do not need to be inside the `<form>` tag. An input anywhere in the document can join a form with `form="checkout"`, where `checkout` is the form's `id`. This is useful when page layout splits one logical form across a table or a dialog.

### GET versus POST

With `method="get"` (the default), the browser encodes the entry list as a query string and **replaces** whatever query string the `action` URL had. A form with `action="/search?page=2"` sends `/search?q=shoes`, not `/search?page=2&q=shoes`; pass extra parameters as hidden inputs instead. There is no request body.

With `method="post"`, the encoded entries go in the request body and the URL is left as written. The choice follows HTTP semantics rather than taste:

| | GET | POST |
|---|---|---|
| Data travels in | URL query string | Request body |
| Meant for | Reading: search, filters, pagination | Changing state: sign-up, payment, upload |
| Bookmarkable / shareable | Yes — the URL is the whole request | No |
| Safe to repeat | Yes — browsers and crawlers may re-request | No — browser warns before resending |
| Size | Limited by practical URL length limits | Large bodies allowed |
| File upload | Impossible (only file names would fit) | With `multipart/form-data` |
| Ends up in history and server logs | Yes — never put passwords here | Body is not logged by default |

A third value, `method="dialog"`, only makes sense for a form inside a `<dialog>`: submitting closes the dialog and sets its `returnValue` to the submitter's `value`, without any network request.

### The three encodings

For POST, `enctype` picks the body format:

- `application/x-www-form-urlencoded` (default) — the same `name=value&name=value` format as a query string. Spaces become `+`, and other unsafe characters become percent-encoded UTF-8 bytes.
- `multipart/form-data` — each entry becomes a separate part separated by a random **boundary** string. This is the only encoding that carries file contents. Without it, a file input sends only the file's name.
- `text/plain` — `name=value` lines with no escaping. It is ambiguous (a value containing `=` or a newline cannot be parsed back reliably) and exists mainly for legacy reasons; avoid it.

You can see the urlencoded rules with `URLSearchParams`, which implements the same serializer:

```js title="urlencoded.js"
// URLSearchParams uses the application/x-www-form-urlencoded serializer
const body = new URLSearchParams([
  ['q', 'red shoes & socks'],
  ['city', 'São Paulo'],
  ['tag', 'sale'],
  ['tag', 'new'],
]);
console.log(body.toString());
```

```output
q=red+shoes+%26+socks&city=S%C3%A3o+Paulo&tag=sale&tag=new
```

The `&` inside the value is escaped so it cannot be confused with the separator, `ã` becomes its two UTF-8 bytes, and the repeated name `tag` appears twice — that is how multi-select values and checkbox groups travel. Server frameworks expose repeated keys as arrays (for example `request.getParameterValues("tag")` in Java servlets).

### The submitter and its overrides

The button that triggers submission matters. It is added to the entry list if it has a `name`, and it can override the form's settings for this one submission with `formaction`, `formmethod`, `formenctype`, `formtarget` and `formnovalidate`. A typical use is a "Save draft" button that skips validation:

```html title="draft.html"
<form action="/posts" method="post">
  <input name="title" required>
  <button name="intent" value="publish">Publish</button>
  <button name="intent" value="draft" formnovalidate>Save draft</button>
</form>
```

Clicking "Save draft" sends `title=...&intent=draft` even if the title is empty; clicking "Publish" refuses to submit until the title is filled.

A `<button>` inside a form has `type="submit"` **by default**. A button meant to open a menu or toggle a password field must say `type="button"`, otherwise clicking it submits the form.

### Implicit submission

Pressing Enter in a single-line text field triggers **implicit submission**: the browser acts as if the form's first submit button was clicked, so that button becomes the submitter and its `formaction` and other overrides apply. If the form has no submit button, Enter still submits — but only when the form has exactly one field that blocks implicit submission (a single-line text-like input). Enter in a `<textarea>` inserts a newline instead.

### After the request: Post/Redirect/Get

A POST navigation leaves the browser on a page that was the response to a POST. If the user presses Reload, the browser asks whether to resend the data — a common source of duplicate orders. The standard fix is **Post/Redirect/Get (PRG)**: the server handles the POST, then responds `303 See Other` with a `Location` header, and the browser follows with a GET. Reloading now repeats only the harmless GET.

Submission is also a security boundary. Because any site can make a browser submit a form to your server with the user's cookies attached, state-changing POST endpoints need protection against [[b3-csrf|cross-site request forgery]], usually with `SameSite` cookies plus a CSRF token in a hidden input.

## HTML5 form validation {#b3-form-validation}

**HTML5 form validation** (officially *constraint validation*) is the browser's built-in ability to check field values against rules declared as attributes, and to block submission with an error message when a rule fails. You write `required` or `type="email"`, and the browser refuses to submit an empty or malformed field, focuses it and shows a localized message — with no script.

### The constraint attributes

Each attribute expresses one rule, and each failure has a name you will meet again in the next section:

| Attribute | Applies to | Fails when | Flag |
|---|---|---|---|
| `required` | Most inputs, `select`, `textarea` | Empty (or no radio in the group checked) | `valueMissing` |
| `type="email"` / `"url"` | Those types | Value is not syntactically an email / absolute URL | `typeMismatch` |
| `pattern` | Text-like inputs | Value does not match the regex as a whole | `patternMismatch` |
| `minlength` / `maxlength` | Text-like inputs, `textarea` | Length outside the range after a user edit | `tooShort` / `tooLong` |
| `min` / `max` | number, range, date/time types | Value below / above the limit | `rangeUnderflow` / `rangeOverflow` |
| `step` | number, range, date/time types | Value not `min + k * step` | `stepMismatch` |
| (none) | number, date, etc. | Browser cannot parse what the user typed | `badInput` |

```html title="signup.html"
<form action="/signup" method="post">
  <input name="email" type="email" required>
  <input name="username" required minlength="3" maxlength="20"
         pattern="[a-z0-9_]+" title="Lowercase letters, digits and _ only">
  <input name="age" type="number" min="13" max="120">
  <button>Create account</button>
</form>
```

Several rules here are less obvious than they look.

**`pattern` matches the whole value.** The browser wraps it as `^(?:pattern)$`, so `[a-z0-9_]+` rejects `"Bob"` even though `"ob"` matches part of it. Since 2023 browsers compile the pattern with the RegExp `v` flag (Chrome 112, Firefox 116, Safari 17), which makes some characters such as an unescaped `-` or `|` inside a character class a syntax error; an invalid pattern is silently ignored. The `title` attribute is appended to the browser's message in some browsers, so use it to say what format is expected.

**Empty optional fields are valid.** `pattern`, `type="email"`, `min` and `minlength` only check non-empty values. If a field must be filled *and* well-formed, it needs `required` too. That is why `age` above is valid when left blank.

**`minlength` and `maxlength` only judge user edits.** A value set by script or by the `value` attribute that is too long does not raise `tooLong`; the rule is about stopping the user typing too much. `maxlength` also prevents typing past the limit, so `tooLong` is rare in practice.

**`type="email"` is deliberately loose.** It accepts `a@b` (no dot is required in the domain) because intranet addresses exist. It checks syntax, not whether the mailbox exists. Add `multiple` to accept a comma-separated list.

**Some controls are never validated.** Controls that are `disabled`, `readonly`, hidden (`type="hidden"`), buttons and elements inside a `<datalist>` are *barred from constraint validation*: they are always considered valid. Putting `required` on a `readonly` field does nothing.

### When validation runs, and styling it

Validation of the whole form happens at submission time. The browser checks every control; if any is invalid it fires an `invalid` event at each invalid control, shows a message bubble on the first one, focuses it and cancels the submission. The `submit` event never fires.

Validity is also live: each control's state updates on every change, and CSS can see it through pseudo-classes. `:invalid` and `:valid` match immediately, which is why a blank `required` field is red the moment the page loads if you style `:invalid`. **`:user-invalid`** (and `:user-valid`) only match after the user has interacted with the field or tried to submit, which is almost always what you want for error styling. It is Baseline since late 2023 (Chrome 119, Firefox 88, Safari 16.5).

```css title="form.css"
/* Red only after the user has had a chance to fill the field */
input:user-invalid { border-color: #c62828; }
input:user-valid   { border-color: #2e7d32; }
```

### Turning it off: novalidate

`<form novalidate>` disables the automatic check at submission time, and `formnovalidate` on a button does it for one submission. The attributes still compute validity, so `:invalid` and the JavaScript API keep working. Many design systems use `novalidate` to suppress the browser's message bubbles and show their own messages, while still using the browser's rules underneath — the approach in the next section.

> [!IMPORTANT] Client-side validation is a convenience
> Browser validation stops honest mistakes early. It stops nothing else: a user can remove `required` in DevTools, and scripts can POST directly to your endpoint. Repeat every rule on the server and treat the server's answer as final.

## The Constraint Validation API {#b3-constraint-validation}

The **Constraint Validation API** is the JavaScript interface to the same validation the attributes drive. Every form control (`<input>`, `<select>`, `<textarea>`, `<button>`, `<fieldset>`, `<output>`, `<object>`) exposes it. You use it for three things the attributes cannot do alone: reading *why* a field is invalid, adding rules that depend on code (for example "password confirmation must match"), and building custom error messages.

### The members

| Member | What it gives you |
|---|---|
| `el.validity` | A live `ValidityState` object with one boolean per failure kind, plus `valid` |
| `el.validationMessage` | The message the browser would show now, or `""` if valid |
| `el.willValidate` | `false` if the control is barred from validation (disabled, readonly, hidden, button) |
| `el.setCustomValidity(msg)` | Marks the control invalid with `msg`; an empty string clears it |
| `el.checkValidity()` / `el.reportValidity()` | Run validation now — see the next section |
| `invalid` event | Fires at a control when a validity check finds it invalid |

`ValidityState` has eleven properties: `valueMissing`, `typeMismatch`, `patternMismatch`, `tooLong`, `tooShort`, `rangeUnderflow`, `rangeOverflow`, `stepMismatch`, `badInput`, `customError` and `valid`. `valid` is `true` exactly when all the others are `false`. Several flags can be `true` at once — a value can be both too short and fail the pattern.

The object is **live**: it always reflects the current value, so you can keep a reference and read it later. It updates synchronously when the value changes, whether the user typed or a script assigned `el.value`.

### Custom rules with setCustomValidity

`setCustomValidity(message)` is how you plug your own rule into the browser's system. A non-empty message sets `validity.customError` to `true`, makes `validity.valid` `false`, makes `:invalid` match, and makes form submission fail with your message. The flag is **sticky**: it stays until you call `setCustomValidity('')`. Forgetting to clear it is the classic bug — the field stays invalid forever even after the user fixes it.

The correct pattern re-evaluates on every `input` event:

```js title="confirm-password.js"
document.body.innerHTML = `
  <form>
    <input id="pw" type="password" required minlength="8">
    <input id="pw2" type="password" required>
    <button>Save</button>
  </form>`;
const pw = document.querySelector('#pw');
const pw2 = document.querySelector('#pw2');

function checkMatch() {
  // Always set the message — empty string is what clears the error
  pw2.setCustomValidity(pw2.value === pw.value ? '' : 'Passwords do not match');
}
pw.addEventListener('input', checkMatch);
pw2.addEventListener('input', checkMatch);

pw.value = 'correct horse';
pw2.value = 'correct hose';
checkMatch();
console.log(pw2.validity.customError, pw2.validationMessage);
pw2.value = 'correct horse';
checkMatch();
console.log(pw2.validity.valid, JSON.stringify(pw2.validationMessage));
```

```output
true Passwords do not match
true ""
```

Both fields listen, because editing *either* one can change whether they match. Setting the message on every check, including the empty case, means there is no path that leaves a stale error behind.

### Custom messages for built-in rules

The browser's built-in messages are localized and reasonable, but you may want product-specific wording. Read the flags and translate them to your own messages. Because `setCustomValidity` itself makes the field invalid, first clear it, then inspect the built-in flags:

```js title="messages.js"
document.body.innerHTML = '<input id="email" type="email" required>';
const email = document.querySelector('#email');

function messageFor(el) {
  el.setCustomValidity(''); // drop any previous custom error first
  const v = el.validity;
  if (v.valueMissing) return 'We need your email to send the receipt.';
  if (v.typeMismatch) return 'That does not look like an email address.';
  return '';
}

for (const value of ['', 'ana', 'ana@example.com']) {
  email.value = value;
  console.log(JSON.stringify(value), '->', JSON.stringify(messageFor(email)));
}
```

```output
"" -> "We need your email to send the receipt."
"ana" -> "That does not look like an email address."
"ana@example.com" -> ""
```

In a real form you would then call `el.setCustomValidity(message)` (to make the browser bubble show your text) or render `message` into an element next to the field (when you use `novalidate` and your own UI).

### The invalid event and custom error UI

When a check finds a control invalid, the browser fires `invalid` at it. The event **does not bubble**, so a single listener on the form only catches it in the capture phase. It is cancelable: calling `preventDefault()` suppresses the browser's message bubble for that control, which is how you keep native rules but show your own UI.

```js title="custom-ui.js"
document.body.innerHTML = `
  <form id="f">
    <input name="email" type="email" required aria-describedby="email-err">
    <p id="email-err"></p>
    <button>Send</button>
  </form>`;
const form = document.querySelector('#f');

// Capture phase (third argument true) because invalid does not bubble
form.addEventListener('invalid', (event) => {
  event.preventDefault(); // no native bubble; we render the message ourselves
  const field = event.target;
  document.getElementById(field.getAttribute('aria-describedby'))
    .textContent = field.validationMessage;
  field.setAttribute('aria-invalid', 'true');
}, true);

form.addEventListener('input', (event) => {
  const field = event.target;
  if (field.validity.valid) {
    document.getElementById(field.getAttribute('aria-describedby')).textContent = '';
    field.removeAttribute('aria-invalid');
  }
});
```

Linking the message with `aria-describedby` and setting `aria-invalid` means screen-reader users hear the error when they focus the field, which the native bubble does for free and a custom UI must restore by hand.

### How it works internally

Each control keeps a set of *validity states* that the browser recomputes whenever its value, its attributes or its `type` change. `validity` exposes that set; `:valid`/`:invalid` match against it; and the "statically validate the constraints" step of the submission algorithm reads it for every control in the form. `setCustomValidity` simply adds one more state (the custom error) to the same set. That is why all three views — CSS, the `validity` object and submission — always agree. Custom elements can join the same system through `ElementInternals.setValidity()`, available to form-associated custom elements.

## checkValidity and reportValidity {#b3-checkvalidity-reportvalidity}

**`checkValidity()`** and **`reportValidity()`** run constraint validation on demand, outside of a normal submission. They exist on every form control and on `<form>` itself (on `<fieldset>` they exist but always return `true`, because a fieldset is not validated). Both return `true` if everything is valid and `false` otherwise, and both fire `invalid` events at every invalid control. They differ in one thing: **`reportValidity()` also shows the problem to the user** — the browser displays its message for the first invalid control (unless its `invalid` event was cancelled) and focuses it, scrolling it into view.

| | Returns boolean | Fires `invalid` | Shows message and focuses | Submits |
|---|---|---|---|---|
| `el.checkValidity()` | Yes | Yes, on `el` | No | No |
| `form.checkValidity()` | Yes | Yes, on each invalid control | No | No |
| `el.reportValidity()` | Yes | Yes | Yes | No |
| `form.reportValidity()` | Yes | Yes, on each | Yes, for the first | No |
| `form.requestSubmit()` | — | If validation fails | Yes | If valid and not cancelled |
| `form.submit()` | — | No | No | Always — skips validation and the `submit` event |

### When to use which

Use **`checkValidity()`** when you need the answer silently: enabling or disabling a "Next" button as the user types, deciding whether a wizard step is complete, or gating an autosave. Since it fires `invalid` events, a custom error UI listening for `invalid` will light up — if you only want to *read* the state with no side effects at all, read `el.validity.valid` instead.

Use **`reportValidity()`** when the user has just asked to move on and you want the browser to explain what is wrong: the "Next" click in a multi-step form, or a submission you are handling in JavaScript with `novalidate` set.

```js title="wizard-step.js"
document.body.innerHTML = `
  <form id="checkout" novalidate>
    <fieldset id="step1">
      <input name="name" required>
      <input name="zip" required pattern="[0-9]{5}">
    </fieldset>
    <button type="button" id="next">Next</button>
  </form>`;
const step1 = document.querySelector('#step1');
const next = document.querySelector('#next');

next.addEventListener('click', () => {
  // Report on each control of this step and stop at the first invalid one
  for (const control of step1.elements) {
    if (!control.reportValidity()) return;
  }
  console.log('step 1 complete');
});

// fieldset.checkValidity() always returns true, so check the controls inside it
const stepValid = () => [...step1.elements].every((c) => c.checkValidity());
const [name, zip] = step1.elements;
name.value = 'Ana';
zip.value = '123';
console.log('valid?', stepValid());
zip.value = '12345';
console.log('valid?', stepValid());
```

```output
valid? false
valid? true
```

The fieldset groups one step's controls, and `step1.elements` lists only those, so the step can be checked even though the whole form contains more. There is a trap here: `<fieldset>` has a `checkValidity()` method, but a fieldset is never itself a candidate for validation, so **`fieldset.checkValidity()` always returns `true`** — you must check its controls. (CSS is different: `fieldset:invalid` does match when a descendant is invalid.) The click handler uses `reportValidity()` per control because it wants the browser to focus the first problem.

### submit() versus requestSubmit()

A common surprise: calling `form.submit()` from script skips validation entirely *and* does not fire the `submit` event, so your submit handler (and any analytics or `preventDefault()` logic in it) never runs. It is a raw "send it now". **`form.requestSubmit(submitter?)`** behaves exactly like a user clicking a submit button: it validates, fires `submit` with the right `submitter`, and respects `preventDefault()`. Use `requestSubmit()` whenever you trigger submission from code, for example submitting a filter form when a `<select>` changes. It is supported in all current browsers (Safari since 16).

## Worked example: a sign-up form handled in JavaScript

This example combines the four parts: declarative rules, a custom rule, custom messages through the `invalid` event, and a `fetch` submission that keeps the browser's encoding.

```js title="signup.js"
document.body.innerHTML = `
  <form id="signup" action="/api/signup" method="post" novalidate>
    <input name="email" type="email" required>
    <input name="password" type="password" required minlength="8">
    <input name="confirm" type="password" required>
    <button>Create account</button>
  </form>`;
const form = document.querySelector('#signup');
const { password, confirm } = form.elements;

const syncConfirm = () =>
  confirm.setCustomValidity(confirm.value === password.value ? '' : 'Must match');
password.addEventListener('input', syncConfirm);
confirm.addEventListener('input', syncConfirm);

form.addEventListener('submit', async (event) => {
  event.preventDefault();            // we send it with fetch instead of navigating
  if (!form.reportValidity()) return; // novalidate means we must ask explicitly
  const body = new FormData(form);   // same entry list the browser would send
  console.log([...body.keys()]);
  // await fetch(form.action, { method: 'POST', body });
});

form.elements.email.value = 'ana@example.com';
password.value = 'longenough';
confirm.value = 'longenough';
syncConfirm();
form.requestSubmit();
```

```output
[ 'email', 'password', 'confirm' ]
```

Walk through the order of events. `requestSubmit()` sees `novalidate`, so it skips the automatic check and fires `submit` immediately. The handler cancels the navigation, then calls `reportValidity()` itself — that call returns `true` here, but with a mismatched confirmation it would show "Must match" on the confirm field and return `false`. Only then is the form turned into a `FormData`, which applies the same "which controls are submitted" rules as a native submission. The `fetch` line is commented out because the example has no server; [[b3-form-serialization]] covers sending it.

## In real systems

- **Progressive enhancement.** Frameworks such as Remix and Next.js server actions render real `<form method="post">` elements, so the form works before JavaScript loads and the script only upgrades it to a `fetch`. That only works if the HTML itself is a correct form — named fields, a real submit button, a real `action`.
- **Design systems** usually set `novalidate`, keep the HTML constraint attributes, and render messages from `validity` flags. That keeps rules in one place (the markup), gets free `badInput` detection that script cannot replicate, and gives consistent styling.
- **Schema libraries** (Zod, Yup) validate on the client and the server with the same schema. They often feed results back into the platform with `setCustomValidity` so `:user-invalid` styling and focus behaviour still work.
- **Search and filter UIs** use GET forms so every result page has a shareable, cacheable URL.
- **Checkout flows** rely on PRG and server-side idempotency keys so a double click or reload never charges twice.

## Trade-offs and alternatives

Native validation is free, accessible by default, localized and impossible to get out of sync with what the browser submits. Its limits are presentation and expressiveness: the message bubble cannot be styled, it appears for one field at a time, and attributes cannot express rules across fields or rules needing a server (is this username taken?). The usual answer is a hybrid — native constraints for the rules they can express, `setCustomValidity` for cross-field rules, async server checks shown as field messages, and the server as final authority.

Fully script-driven validation (ignoring the platform) gives total control but loses `badInput` (script sees an empty `value` when a number field contains `"12abc"`), duplicates rules, and often forgets focus management and screen-reader announcements.

## Common mistakes

- **Field missing from the request.** It has an `id` but no `name`, or it is `disabled`. Use `readonly` if it must be sent but not edited.
- **Buttons that submit unexpectedly.** `<button>` defaults to `type="submit"`. Give non-submitting buttons `type="button"`.
- **Sticky custom errors.** `setCustomValidity('x')` without a later `setCustomValidity('')` leaves the field invalid forever. Recompute on every `input`.
- **Using `form.submit()` and wondering why validation and the submit handler did not run.** Use `requestSubmit()`.
- **Listening for `invalid` on the form in the bubble phase.** It never arrives; pass `true` for capture or listen on each control.
- **Styling `:invalid` and showing red fields on page load.** Use `:user-invalid`.
- **Expecting `pattern` to match a substring** or expecting an empty optional field to fail `pattern`. The pattern is anchored, and empty values skip it unless `required`.
- **Passwords in a GET form.** They end up in the URL, history and server logs.
- **Trusting client validation.** Validate again on the server.

## Interview perspective

Common questions and what a strong answer contains:

1. *"Why might a field not arrive on the server?"* — No `name`, disabled (or in a disabled fieldset), unchecked checkbox/radio, a button that was not the submitter, or a file input under urlencoded encoding (only its name is sent).
2. *"GET or POST for a search form? For a login?"* — Search: GET, because it is safe and the URL should be shareable. Login: POST, because it changes state and credentials must not be in the URL.
3. *"How do you implement 'confirm password' with native validation?"* — `setCustomValidity` on input events of both fields, always clearing with an empty string.
4. *"Difference between checkValidity and reportValidity?"* — Both validate and fire `invalid`; only `reportValidity` shows the message and focuses. Follow-up: `submit()` vs `requestSubmit()`.
5. *"Is client-side validation enough?"* — No: it is a user-experience feature; the server is the security boundary.

```quiz
Q: A form has `<input name="nick" disabled value="ana">` and `<input name="city" readonly value="Oslo">`. What does a GET submission include?
- [ ] `nick=ana&city=Oslo`
- [x] `city=Oslo`
- [ ] `nick=ana`
- [ ] Nothing — both are non-editable
> Disabled controls are excluded from the entry list; readonly controls are submitted. Both are non-editable by the user, which is why the difference is easy to forget.
```

```quiz
Q: Your submit handler logs analytics, but nothing is logged when code calls `form.submit()`. Why?
- [ ] `submit()` is asynchronous and the log happens later
- [x] `submit()` skips both validation and the `submit` event; `requestSubmit()` fires them
- [ ] Analytics are blocked during navigation
- [ ] The handler must be registered with `{ capture: true }`
> `form.submit()` is the raw "send now" operation. `requestSubmit()` behaves like a click on a submit button: it validates, fires `submit` and can be cancelled.
```

```quiz
Q: A field has `pattern="[0-9]{5}"` and no `required`. The user leaves it empty. What is `validity.valid`?
- [x] `true` — empty optional values are not checked against `pattern`
- [ ] `false` with `patternMismatch`
- [ ] `false` with `valueMissing`
- [ ] It depends on the browser
> Pattern, type and length rules apply only to non-empty values. Add `required` if the field must be filled. `valueMissing` comes only from `required`.
```

```quiz
Q: After calling `field.setCustomValidity('Taken')`, the user changes the value to something available, but the field stays invalid. What is missing?
- [ ] A call to `field.reportValidity()`
- [ ] Removing the `pattern` attribute
- [x] A call to `field.setCustomValidity('')` to clear the custom error
- [ ] Re-rendering the form
> The custom error is sticky: the browser cannot know your rule, so it only clears when you set an empty message. `reportValidity()` would just report the stale error again.
```

## Practice

1. Build a GET search form with a text field, a category `<select multiple>` and an "in stock" checkbox. Submit with different selections and predict the query string before reading the address bar.
2. Add "Save draft" and "Publish" buttons to a post form so only "Publish" validates, and so the server can tell which was clicked.
3. Write a username field with `required`, `minlength="3"` and a pattern. Show your own messages beneath it using the `invalid` event and `validity` flags, with `:user-invalid` styling.
4. Build a three-step wizard with one `<fieldset>` per step, where "Next" uses `reportValidity()` on the current step only.
5. Explain, in two sentences each, what goes wrong if a checkout form uses `form.submit()`, omits PRG, or relies only on client validation.

## Quick revision {#quick-revision}

- Submission builds an **entry list** from controls with a `name` that are not disabled; checkboxes/radios only if checked; only the submitter button; one entry per selected option.
- Unchecked checkbox sends nothing; a checkbox with no `value` sends `"on"`. `readonly` is submitted, `disabled` is not.
- GET: entries become the query string (replacing the action's query). POST: entries in the body. `method="dialog"` closes a `<dialog>`.
- Encodings: urlencoded (default, spaces as `+`), `multipart/form-data` (needed for files), `text/plain` (avoid).
- Submit buttons can override with `formaction`, `formmethod`, `formenctype`, `formtarget`, `formnovalidate`. `<button>` defaults to `type="submit"`.
- Enter in a text field submits via the first submit button (implicit submission). Use PRG (303 redirect) after POST.
- Validation attributes → flags: `required`→`valueMissing`, `type`→`typeMismatch`, `pattern`→`patternMismatch` (anchored, `v` flag), `minlength`/`maxlength`→`tooShort`/`tooLong` (user edits only), `min`/`max`→`rangeUnderflow`/`rangeOverflow`, `step`→`stepMismatch`, unparsable input→`badInput`.
- Empty optional fields pass every rule except `required`. Disabled, readonly, hidden and buttons are barred from validation.
- `:user-invalid` waits for interaction; `:invalid` matches immediately. `novalidate` turns off the automatic check, not the rules.
- API: `validity` (live), `validationMessage`, `willValidate`, `setCustomValidity(msg)` (sticky until `''`), `invalid` event (cancelable, does not bubble).
- `checkValidity()` returns a boolean and fires `invalid`; `reportValidity()` also shows the message and focuses. `submit()` skips validation and the submit event; `requestSubmit()` does not.
- Client validation is user experience; the server must re-validate.

## Key takeaways {#key-takeaways}

- A form is a declarative request builder: `name` decides what is sent, `method` and `enctype` decide how, and the submitter can override both.
- Choose GET for safe, shareable reads and POST for state changes; use `multipart/form-data` for files and PRG after a POST.
- HTML attributes give you validation, messages, focus and CSS states for free; each failure maps to one `ValidityState` flag.
- `setCustomValidity` plugs custom rules into the same system, but you must clear it with an empty string.
- `reportValidity()` shows errors, `checkValidity()` does not, and `requestSubmit()` is the scripted equivalent of a user submission.
- Browser validation never replaces server validation.
