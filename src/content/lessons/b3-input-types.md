---
summary: The `type` attribute turns one `<input>` element into more than twenty different controls, each with its own keyboard, picker, value format and validation. You will learn what each type really stores, how dates, files and numbers behave, and when a plain text field with the right hints is the better choice.
difficulty: intermediate
minutes: 50
objectives:
  - Choose the input type, inputmode and attributes that fit a given piece of data
  - Explain the wire format of date, time and datetime-local values and convert them safely
  - Read selected files from a file input and explain its security restrictions
  - Use number and range inputs with valueAsNumber, min, max and step, and recognise when not to use number
  - Predict how an unsupported or invalid type degrades
---

## Introduction

`<input>` is the most overloaded element in HTML. Changing its `type` changes almost everything about it: what the user sees (a text box, a checkbox, a calendar, a slider, a file chooser), which on-screen keyboard a phone shows, what values the element accepts, how its `value` property is formatted and which validation rules apply. The same five characters in the markup — `type=` — decide whether you get a free, accessible date picker or have to build one.

Choosing the right type is a real engineering decision. The correct type gives users a better keyboard and autofill, gives you validation for free, and gives assistive technology the right semantics. The wrong one causes bugs that are hard to see in testing: credit-card numbers losing leading zeros because they were put in `type="number"`, a date shifting by a day because it was parsed in the wrong time zone, a scroll wheel silently changing a quantity.

This lesson covers the whole family briefly and then goes deep on the three groups that cause most trouble: **date and time inputs**, the **file input**, and **number and range**. How values from these controls are submitted and validated is covered in [[b3-forms-browser]]; the events they fire are in [[b3-form-events-browser]].

## Before you start

- **Forms and validation** — names, values and `ValidityState` flags. See [[b3-forms-browser]].
- **The DOM** — reading and setting element properties. See [[b3-dom-events]].
- **Blob and File** — for the file input section. See [[b3-blob-file]].

Browser-only behaviour (pickers, keyboards) is described from the HTML standard and MDN and was not run; the value-conversion snippets were run.

## The intuition: one element, many value formats

The key mental model is that **every input type stores a string in a fixed, machine-readable format, and shows the user something else**. A date input may display "15/03/2026" to a British user and "3/15/2026" to an American one, but its `value` is always `"2026-03-15"`. A colour input displays a swatch; its value is `"#ff0000"`. A number input may display "1,5" in a German locale; its value is `"1.5"`.

The displayed form belongs to the user's locale and the browser's UI. The `value` format belongs to the HTML standard and is the same everywhere — that is what gets submitted and what your code reads. Keeping those two apart explains most "it works on my machine" bugs with these inputs.

A second rule follows from it: **the browser sanitizes values**. If you assign a string that is not valid for the type, the browser replaces it — usually with the empty string. Assigning `"15/03/2026"` to a date input leaves `value === ""`.

## The family of input types

| Group | Types | What the type adds |
|---|---|---|
| Text-like | `text`, `search`, `email`, `url`, `tel`, `password` | Keyboard hints, autofill, `email`/`url` syntax validation, masked password |
| Numeric | `number`, `range` | Spinner or slider, numeric validation, `valueAsNumber` |
| Date and time | `date`, `time`, `datetime-local`, `month`, `week` | Pickers, fixed formats, `valueAsDate`/`valueAsNumber` |
| Choice | `checkbox`, `radio` | `checked` state; radios with the same `name` are exclusive |
| Other | `color`, `file`, `hidden` | Colour picker, file chooser, invisible submitted value |
| Buttons | `submit`, `reset`, `button`, `image` | Behave like buttons (`image` also submits click coordinates) |

A few points about the text-like types. `tel` performs **no validation** at all — phone formats vary too much — it only asks for a phone keypad and enables phone autofill. `search` may show a clear button and is announced as a search field. `password` hides the characters and lets password managers recognise the field. `email` and `url` are validated as described in [[b3-form-validation]].

If the browser does not recognise a `type` (a typo, or a type it does not support), the element **falls back to `type="text"`** and `input.type` reads `"text"`. That fallback is the basis of progressive enhancement: a browser without a date picker still gives users a text box.

When you want a specific keyboard without the semantics of a type, use **`inputmode`**: `inputmode="numeric"` for a digit keypad, `"decimal"`, `"tel"`, `"email"`, `"url"` or `"search"`. It changes only the virtual keyboard, never validation or the value. `enterkeyhint="next"` or `"send"` changes the label on the keyboard's Enter key.

## date / time / datetime-local {#b3-input-date-time}

The **date and time input types** give users a native picker for calendar dates and clock times and store the result in a fixed ISO-8601-like string. There are five: `date` (a day), `time` (a time of day), `datetime-local` (a day plus a time, *without* a time zone), `month` and `week`. They exist because typing dates into text boxes is error-prone — users disagree about day/month order — and a native picker is accessible and localized for free.

### The value formats

| Type | `value` example | `valueAsNumber` means | `valueAsDate` |
|---|---|---|---|
| `date` | `"2026-03-15"` | ms since epoch at UTC midnight of that day | `Date` at UTC midnight |
| `time` | `"14:30"` or `"14:30:15"` | ms since midnight | `Date` on 1970-01-01 UTC |
| `datetime-local` | `"2026-03-15T14:30"` | ms since epoch, treating the wall time *as if* it were UTC | not supported (`null`) |
| `month` | `"2026-03"` | months since January 1970 | `Date` at UTC midnight of the 1st |
| `week` | `"2026-W11"` | ms since epoch at the week's Monday, UTC | `Date` at that Monday |

The formats never depend on the user's locale. A user in Germany sees "15.03.2026" in the field; your code reads `"2026-03-15"`; the server receives `date=2026-03-15`. If the field is incomplete or empty, `value` is `""` and `valueAsNumber` is `NaN`.

```js title="date-values.js"
document.body.innerHTML = '<input id="d" type="date"><input id="t" type="time">';
const d = document.querySelector('#d');
const t = document.querySelector('#t');

d.value = '2026-03-15';
console.log(d.valueAsDate.toISOString()); // always UTC midnight
console.log(d.valueAsNumber);

d.value = '15/03/2026'; // not the wire format: sanitized away
console.log(JSON.stringify(d.value));

t.value = '14:30';
console.log(t.valueAsNumber / 60000, 'minutes after midnight');
```

```output
2026-03-15T00:00:00.000Z
1773532800000
""
870 minutes after midnight
```

### The time-zone trap

`valueAsDate` on a date input returns a `Date` at **UTC** midnight. If you then format it with local-time methods — `getDate()`, `toLocaleDateString()` — a user west of Greenwich sees the *previous day*, because UTC midnight on 15 March is still 14 March in New York. The same bug appears if you write `new Date('2026-03-15')`: a date-only ISO string is parsed as UTC.

Two safe approaches. If you only need a calendar date (a birthday, a due date), **keep the string** and send it to the server as is; there is nothing to convert. If you need a `Date`, either read it with the UTC getters (`getUTCDate()`), or build a local date from the parts:

```js title="local-date.js"
const value = '2026-03-15'; // what a date input gives you
const [y, m, day] = value.split('-').map(Number);
const local = new Date(y, m - 1, day); // months are 0-based in Date
console.log(local.getFullYear(), local.getMonth() + 1, local.getDate());
```

```output
2026 3 15
```

### datetime-local is not an instant

`datetime-local` stores a **wall-clock time without a time zone**: "14:30 on 15 March" — but 14:30 where? That is fine for something that is genuinely local (an alarm, a shop's opening time) and wrong for an absolute instant (a meeting with people in other countries). To turn it into an instant, decide which zone it means. For "the user's own zone", `new Date(value)` parses a date-time string without an offset as local time:

```js title="datetime-local.js"
const value = '2026-03-15T14:30'; // from <input type="datetime-local">
const instant = new Date(value);  // date + time without offset = local time
console.log(instant.getHours(), instant.getMinutes());
// What to store: the UTC instant, plus the zone name if you need it later
const payload = {
  at: instant.toISOString(),
  zone: Intl.DateTimeFormat().resolvedOptions().timeZone,
};
```

```output
14 30
```

`payload.at` is the UTC instant to store; its exact text depends on the zone the code runs in, which is why it is not printed here. Note `valueAsDate` is not available for `datetime-local` (it returns `null`), and `valueAsNumber` treats the wall time as if it were UTC, so it is not the real instant either.

There is no input type for a date-time *with* a zone. The old `type="datetime"` was removed from the standard and now falls back to text.

### min, max, step and the picker

`min` and `max` take values in the same wire format (`min="2026-01-01"`), and the picker greys out dates outside the range; violations set `rangeUnderflow`/`rangeOverflow`. `step` is in **days** for `date`, **seconds** for `time` and `datetime-local` (default `60`, so seconds are hidden; `step="1"` shows them), months for `month` and weeks for `week`.

`input.showPicker()` opens the native picker from script — for instance from a calendar icon button. It requires **transient user activation** (call it inside a click handler) and throws `NotAllowedError` otherwise. It is supported in current Chrome, Edge, Firefox and Safari.

### Support and when not to use them

`date`, `time` and `datetime-local` work in all current browsers. `month` and `week` are not supported in desktop Firefox or Safari, where they fall back to text inputs, so only use them with a fallback. The native picker's appearance cannot be styled, and some products replace it for that reason; if you do, keep the `value` contract (ISO strings) and full keyboard support, which are the hard parts. For a birth date, three separate fields (day, month, year) or a plain text field with `autocomplete="bday"` is often faster than scrolling a calendar back decades — the UK Government Digital Service design system recommends exactly that.

## The file input {#b3-input-file}

The **file input**, `<input type="file">`, lets the user pick one or more files from their device and hands your page read access to exactly those files. It is the only way a page can read a user's local file without drag-and-drop, and the browser surrounds it with strict security rules: the page cannot choose a file itself, cannot see the real path, and cannot pre-fill the field.

### Reading the selection

After the user picks, `input.files` is a `FileList` of `File` objects. Each `File` is a [[b3-blob-file|Blob]] with a `name`, `size` (bytes), `type` (MIME type, guessed from the extension — may be `""`) and `lastModified`. The `change` event fires when the selection changes.

```js title="file-list.js"
document.body.innerHTML = `
  <input id="photos" type="file" accept="image/*" multiple>
  <ul id="list"></ul>`;
const input = document.querySelector('#photos');

input.addEventListener('change', () => {
  const list = document.querySelector('#list');
  list.replaceChildren(...[...input.files].map((file) => {
    const li = document.createElement('li');
    li.textContent = `${file.name} — ${(file.size / 1024).toFixed(1)} KB, ${file.type || 'unknown type'}`;
    return li;
  }));
});
```

`FileList` is array-like, not an array, so spread it before using `map`. Reading the *contents* is asynchronous: `await file.text()`, `await file.arrayBuffer()`, or `URL.createObjectURL(file)` for an image preview (revoke it later with `URL.revokeObjectURL`).

### The attributes

- **`multiple`** allows several files; without it `files` holds at most one.
- **`accept`** filters the chooser: MIME types (`image/png`), wildcards (`image/*`, `video/*`) or extensions (`.pdf,.docx`). It is **only a hint**. Users can switch the dialog to "All files", and nothing stops a renamed `.exe`. Check type and size in script for quick feedback, and validate the actual bytes on the server.
- **`capture`** (`"user"` or `"environment"`) asks mobile browsers to open the front or back camera directly. Desktop browsers ignore it.
- **`webkitdirectory`** lets the user pick a whole folder; each `File` then has a `webkitRelativePath`. Despite the prefix it works in Chrome, Firefox and Safari.
- **`required`** sets `valueMissing` when nothing is selected.

### Security restrictions

The `value` property returns `"C:\fakepath\photo.jpg"` — always that literal prefix, on every operating system — so pages never learn the user's folder structure. You **cannot set `value` to anything but `""`**; assigning a path throws an `InvalidStateError`. Setting it to `""` clears the selection.

You *can* assign `input.files` a `FileList` you got elsewhere, typically from a drag-and-drop event's `dataTransfer.files` or one built with `new DataTransfer()`. That only moves files the user already gave the page; it cannot reach new files on disk.

### Re-selecting the same file

`change` fires only when the selection *changes*. If a user picks `report.pdf`, your upload fails, and they pick `report.pdf` again, many browsers fire no event. The usual fix is to reset the input after handling it: `input.value = ''`.

### Uploading

Inside a normal form, a file input needs `method="post"` **and** `enctype="multipart/form-data"`; otherwise only the file name is submitted. From script, put the input's form into a `FormData` and `fetch` it — see [[b3-formdata-api]] and [[b3-blob-upload]]. Do not set the `Content-Type` header yourself; the browser must add the multipart boundary.

Styling a file input is notoriously limited. The accessible pattern is to keep the real input and style its button with the `::file-selector-button` pseudo-element, or to visually hide the input and use a `<label for="...">` as the visible trigger — the label forwards clicks to the input and keeps keyboard access.

## number / range {#b3-input-number-range}

The **number** and **range** inputs accept numeric values. `type="number"` is a text box that accepts only a number, usually with spinner arrows; `type="range"` is a slider for picking a value where the exact number matters less than its position between `min` and `max`. Both support `min`, `max` and `step`, both validate numerically, and both expose the value as a number through `valueAsNumber`.

### value is still a string

Like every input, `value` is a string. The classic bug is arithmetic on it:

```js title="number-value.js"
document.body.innerHTML = '<input id="qty" type="number" min="0" step="5">';
const qty = document.querySelector('#qty');

console.log(JSON.stringify(qty.value), qty.valueAsNumber); // empty field
qty.value = '7';
console.log(qty.value + 1);        // string concatenation
console.log(qty.valueAsNumber + 1); // real number
console.log(qty.validity.stepMismatch); // 7 is not 0 + k * 5
qty.stepUp();                       // moves to the next valid step
console.log(qty.value);
```

```output
"" NaN
71
8
true
10
```

`valueAsNumber` returns `NaN` for an empty field, so check `Number.isNaN` before using it. `stepUp(n)` and `stepDown(n)` change the value by `n` steps and respect `min`/`max`, which is useful for custom plus/minus buttons.

### step, min and max

`step` defaults to `1`, so `type="number"` accepts **only integers** by default — typing `2.5` gives a `stepMismatch` error. For decimals use `step="0.01"` (money) or `step="any"` (no step check at all). Steps are counted from `min` (or from `value` if no `min`), so `min="1" step="2"` accepts 1, 3, 5. `min`/`max` set `rangeUnderflow`/`rangeOverflow`. For number inputs these are validation errors the user must fix; the browser does not change what they typed.

### badInput: what the user typed is not a number

Browsers differ in what they let users type into a number field, but if the text cannot be parsed (`"12abc"`, `"1e"`), the element reports **`validity.badInput`**, and `value` returns **`""`** — your script cannot see the text at all. This is why a script-only validator cannot tell an empty number field from a malformed one, and why native validation flags are worth using. Locale also matters for display: some browsers accept `"1,5"` from a user with a comma-decimal locale and turn it into `value === "1.5"`.

### range is never empty

A range input always has a value. Its defaults are `min="0"`, `max="100"`, `step="1"`, and with no `value` it starts at the midpoint (`max < min` cases aside). Out-of-range or off-step values are not errors — the browser **clamps and rounds** them: setting `value = "150"` gives `"100"`, and with `step="10"` setting `"37"` gives `"40"`. Because the user cannot read an exact number off a slider, pair it with an `<output>` element or a visible label, and use `list` with a `<datalist>` to show tick marks.

```html title="volume.html"
<label for="vol">Volume</label>
<input id="vol" name="vol" type="range" min="0" max="10" value="5"
       oninput="this.nextElementSibling.value = this.value">
<output for="vol">5</output>
```

### When not to use type="number"

`type="number"` is for **quantities** — things you could add or compare. Many "numbers" are really identifiers made of digits: credit-card numbers, postal codes, phone numbers, one-time codes, account numbers. For those, number is wrong: it may drop leading zeros or format long values in exponent notation, shows spinners that make no sense, accepts `e` and `-`, and in many browsers **changes the value when the user scrolls the mouse wheel over a focused field**. Use a text input with digit hints instead:

```html title="otp.html"
<input name="code" type="text" inputmode="numeric" pattern="[0-9]{6}"
       autocomplete="one-time-code" maxlength="6">
```

This keeps the digit keyboard on phones, validates the shape with `pattern`, and lets the browser offer the SMS code via `autocomplete`.

## How it works internally

Each input type defines a small set of algorithms in the HTML standard: a **value sanitization algorithm** (run whenever `value` is set or `type` changes, which is why invalid strings become `""` and range values are clamped), algorithms to **convert between strings and numbers or dates** (behind `valueAsNumber`, `valueAsDate`, `stepUp`), and which validation states apply. The control's displayed UI is rendered by the browser, usually in a closed shadow tree, and talks to the element only through that string value. That separation is why the display can be localized while `value` cannot, and why you cannot style the inside of a date picker beyond what pseudo-elements expose.

Changing `input.type` at runtime re-runs sanitization, so switching a date input with a value to `type="text"` keeps the string, but switching text `"hello"` to `number` empties it.

## In real systems

- **Checkout forms** use `autocomplete` tokens with text inputs for card numbers and postal codes, never `type="number"`.
- **Booking sites** keep the date input's ISO string end to end for calendar dates and send instants as UTC plus an IANA zone name for appointments.
- **Upload widgets** wrap a hidden file input in a styled label and a drop zone, show previews from object URLs, check `size` and `type` before uploading, and reset `value` after each upload.
- **Design systems** often replace the date picker for visual consistency but keep the ISO `value` contract, so forms still serialize the same way.

## Trade-offs and alternatives

Native types give accessibility, localization, mobile keyboards and validation at no cost; their limits are styling and some inconsistency between browsers (spinner appearance, what can be typed into number, month/week support). Custom widgets solve the look but must reimplement keyboard handling, screen-reader semantics and locale formatting — work that is easy to get wrong. A reasonable default is native first, then a custom control only where the product genuinely needs it, keeping the same value formats.

## Common mistakes

- **Doing arithmetic on `value`.** It is a string; use `valueAsNumber`.
- **`type="number"` for digit identifiers.** Use `type="text"` with `inputmode="numeric"` and `pattern`.
- **Expecting decimals with the default step.** Set `step="0.01"` or `step="any"`.
- **Formatting `valueAsDate` with local getters** and seeing the previous day. Keep the string or use UTC getters.
- **Treating `datetime-local` as an instant.** Decide the time zone explicitly.
- **Trusting `accept`.** It is a hint; validate on the server.
- **Trying to set a file input's value or read the real path.** Both are blocked by design.
- **No `change` when the same file is chosen again.** Clear `value` after handling.

## Interview perspective

- *"What does a date input's value look like for a French user?"* — Always `yyyy-mm-dd`; only the display is localized. Follow-up: why `new Date(value)` can show the previous day.
- *"Why can't JavaScript set a file input's value?"* — It would let a page upload arbitrary local files without consent; only `""` is allowed, and `files` can only receive files the user already provided.
- *"Would you use type=number for a ZIP code?"* — No; explain leading zeros, spinners, wheel changes, and the `inputmode` alternative.
- *"How does range differ from number in validation?"* — Range clamps and rounds; number reports errors and leaves the user's value.

```quiz
Q: A user in Berlin picks 15 March 2026 in `<input type="date">`. What does `input.value` contain?
- [ ] `"15.03.2026"`
- [x] `"2026-03-15"`
- [ ] A `Date` object
- [ ] `1773532800000`
> The value format is fixed by the HTML standard and independent of locale; only the displayed text is localized. The number is what `valueAsNumber` returns, and a `Date` comes from `valueAsDate`.
```

```quiz
Q: Which input is best for a 6-digit SMS verification code?
- [ ] `<input type="number" min="0" max="999999">`
- [x] `<input type="text" inputmode="numeric" pattern="[0-9]{6}" autocomplete="one-time-code">`
- [ ] `<input type="tel">`
- [ ] `<input type="range" max="999999">`
> A code is an identifier, not a quantity: number would drop leading zeros and respond to scroll wheels. The text input keeps the digit keyboard, validates the shape and enables SMS autofill. `tel` gives the keypad but means "phone number" to autofill.
```

```quiz
Q: Script sets `range.value = "150"` on `<input type="range" min="0" max="100">`. What happens?
- [ ] `validity.rangeOverflow` becomes true
- [x] The value is clamped to `"100"`
- [ ] The assignment throws
- [ ] The value becomes `""`
> Range inputs are never invalid and never empty: their sanitization clamps to `min`/`max` and rounds to the step. Number inputs, by contrast, keep the value and report `rangeOverflow`.
```

## Practice

1. Build a booking form with a `date` input limited to the next 30 days (compute `min`/`max` in script) and display the chosen date with `toLocaleDateString` without the off-by-one bug.
2. Write an image picker that shows thumbnails of selected files, rejects files over 2 MB with a message, and lets the user re-pick the same file.
3. Make a quantity field with custom minus/plus buttons using `stepDown`/`stepUp` and `valueAsNumber`, with `min="1"` and `max="10"`.
4. Audit a form you have written: list every field, the type you used, and whether `inputmode` or `autocomplete` would serve better.

## Quick revision {#quick-revision}

- Every input stores a **string in a fixed format**; the display is localized. Invalid assigned values are sanitized (often to `""`). Unknown types fall back to `text`.
- `tel` does not validate; `inputmode` changes only the keyboard; `enterkeyhint` labels the Enter key.
- Date formats: `date` `2026-03-15`, `time` `14:30`, `datetime-local` `2026-03-15T14:30`, `month` `2026-03`, `week` `2026-W11`.
- `valueAsDate` is UTC midnight — local getters show the previous day west of UTC. `datetime-local` has no zone and no `valueAsDate`. `new Date('yyyy-mm-dd')` is UTC; `new Date('yyyy-mm-ddThh:mm')` is local.
- `step` is days for date, seconds for time (default 60). `showPicker()` needs a user gesture. `month`/`week` lack desktop Firefox/Safari support.
- File: `files` is a `FileList` of `File`s; `accept` is a hint; `value` is `C:\fakepath\…` and can only be set to `""`; reset value to re-detect the same file; upload needs multipart.
- Number: `value` is a string, `valueAsNumber` (NaN if empty), default `step` 1 (integers only), `step="any"`, `badInput` hides unparsable text (`value` is `""`).
- Range: defaults 0–100, never empty, clamps and rounds; pair with `<output>`.
- Use text + `inputmode="numeric"` + `pattern` for codes, card numbers and postal codes.

## Key takeaways {#key-takeaways}

- Pick input types by the meaning of the data: quantities are numbers, identifiers made of digits are text.
- Read and send the wire format; treat the display as the browser's business.
- Calendar dates are strings, instants need a time zone — never let a UTC `Date` stand in for a local day.
- The file input deliberately limits the page: no paths, no pre-filling, only files the user chose.
- `valueAsNumber`, `stepUp` and validity flags exist so you do not have to parse input text yourself.
