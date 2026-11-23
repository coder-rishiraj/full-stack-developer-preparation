---
summary: Serialization turns what a user entered into a form into data you can send — a query string, a multipart body or JSON. You will learn the browser's own serialization rules, how the FormData API exposes them, and how to convert form data into URLSearchParams or JSON without losing repeated fields or files.
difficulty: intermediate
minutes: 40
objectives:
  - Explain which controls a serialized form contains and in what order
  - Use the FormData API to read, modify and send form data with fetch
  - Convert FormData to URLSearchParams or JSON and name what each conversion loses
  - Choose between multipart, urlencoded and JSON bodies for a request
  - Debug uploads that arrive empty or malformed because of a wrong Content-Type
---

## Introduction

When a browser submits a form natively, it performs a precise sequence of steps: collect the controls that count, read each name and value, and encode the result as a query string or request body. As soon as you handle a form with JavaScript — `event.preventDefault()` and a `fetch` call — that work becomes yours. **Form serialization** is the name for it: turning a form's current state into a transferable format.

You could write it by hand — loop over inputs, read `value`, skip unchecked checkboxes — and many older codebases did. That approach is a source of subtle bugs: forgetting disabled fields should be skipped, losing the second value of a multi-select, sending `"on"` for unticked boxes, dropping the submitter button. The platform already implements the exact rules the browser uses for native submission, and exposes them through the **`FormData`** API. Learning that API, and how to convert its output into other formats, is what this lesson is about.

It builds directly on the submission rules in [[b3-form-submission]] and leads into sending requests with [[b3-fetch]] and uploading files in [[b3-blob-upload]].

## Before you start

- **Form submission** — which controls are submitted and the three encodings. See [[b3-form-submission]].
- **fetch** — making HTTP requests from script. See [[b3-fetch]].
- **URL and URLSearchParams** — query-string handling. See [[b3-url-api]].
- **Blob and File** — for uploads. See [[b3-blob-file]].

Snippets that only use `FormData`, `URLSearchParams` and `Request` were run in Node 22, which implements the same standard APIs; snippets that need a `<form>` were checked with a DOM implementation (jsdom), not in a browser. The `formdata` event example follows the HTML standard; jsdom does not implement that event.

## The intuition

Think of the browser's entry list as a **list of labelled envelopes**, in page order. Each envelope has a name on the front and one thing inside: a string, or a file. The list allows two envelopes with the same name — that is how a group of checkboxes or a multi-select sends several values.

Every serialization format is a way of packing that list for transport:

| Format | Packing | Keeps duplicates | Carries files | Typical use |
|---|---|---|---|---|
| `multipart/form-data` | Each envelope as a separate part | Yes | Yes | Uploads, mixed data |
| `application/x-www-form-urlencoded` | `name=value&name=value` | Yes | No (file → name only) | Small text forms, GET queries |
| `application/json` | An object you build | Only if you build arrays | No (needs base64 or separate upload) | APIs expecting JSON |

The first two are lossless for text because they keep the list shape. JSON is a different shape — an object keyed by name — so converting to it is where data gets lost if you are careless.

## The FormData API {#b3-formdata-api}

**`FormData`** is a built-in object that holds an ordered list of name/value entries, where each value is a string or a `File`. You can create it empty and fill it yourself, or create it from a `<form>` element, in which case the browser fills it using exactly the rules of native submission. It is the standard way to read a form from script and to send `multipart/form-data` with `fetch`. It is available in all browsers, in Web Workers, and in Node 18+.

### Creating it from a form

```js title="from-form.js"
document.body.innerHTML = `
  <form id="f">
    <input name="title" value="Trip notes">
    <input name="tag" type="checkbox" value="travel" checked>
    <input name="tag" type="checkbox" value="food" checked>
    <input name="tag" type="checkbox" value="work">
    <input name="draft" type="checkbox">
    <input name="secret" value="x" disabled>
    <select name="lang"><option>en</option><option selected>fr</option></select>
    <button name="intent" value="publish">Publish</button>
  </form>`;
const form = document.querySelector('#f');

const data = new FormData(form);
console.log([...data]);
```

```output
[
  [ 'title', 'Trip notes' ],
  [ 'tag', 'travel' ],
  [ 'tag', 'food' ],
  [ 'lang', 'fr' ]
]
```

Everything the submission algorithm skips is skipped here too: the unticked `work` and `draft` checkboxes, the disabled `secret` field, and the button — buttons are only included when they are the submitter. To include the submitter, pass it as the second argument: `new FormData(form, event.submitter)` (Chrome 112, Firefox 111, Safari 16.4 and later). Inside a `submit` handler that one line reproduces a native submission's entry list exactly.

### Reading entries

| Method | Returns |
|---|---|
| `get(name)` | The **first** value for `name`, or `null` |
| `getAll(name)` | An array of **all** values for `name` (empty if none) |
| `has(name)` | Whether any entry has that name |
| `entries()`, `keys()`, `values()` | Iterators in insertion order; `FormData` is itself iterable |

`get('tag')` above returns only `'travel'`. Whenever a name can repeat — checkbox groups, `<select multiple>`, `<input type="file" multiple>` — use `getAll`.

### Modifying entries

```js title="formdata-edit.js"
const fd = new FormData();
fd.append('a', '1');
fd.append('b', '2');
fd.append('a', '3');     // append adds; duplicates allowed
console.log(fd.getAll('a'));

fd.set('a', '9');        // set replaces all entries with that name
console.log([...fd]);

fd.append('count', 42);  // non-Blob values become strings
console.log(typeof fd.get('count'));

fd.append('upload', new Blob(['hello'], { type: 'text/plain' }), 'notes.txt');
const file = fd.get('upload');
console.log(file instanceof File, file.name, file.size);

fd.delete('b');
console.log([...fd.keys()]);
```

```output
[ '1', '3' ]
[ [ 'a', '9' ], [ 'b', '2' ] ]
string
true notes.txt 5
[ 'a', 'count', 'upload' ]
```

Three rules show up here. `set` removes every existing entry with the name and puts the new value where the first one was, whereas `append` always adds at the end. Values that are not `Blob`s are converted with `String()`, so `42` becomes `"42"` and `null` becomes `"null"` — convert deliberately. And a `Blob` is wrapped into a `File`; the optional third argument is its file name (a plain `Blob` without one is named `"blob"`).

A `FormData` made from a form is a **snapshot**: later edits to the form do not change it, and changes to it do not change the form.

### The formdata event

Every time a form's entry list is built — a native submission, or `new FormData(form)` — the browser fires a **`formdata`** event at the form with `event.formData`. Adding entries there includes them in *every* serialization of that form, which is useful for values that do not live in an input: a rich-text editor's HTML, a timezone, a custom element's state.

```js title="formdata-event.js"
document.body.innerHTML = '<form id="f"><input name="title" value="Hi"></form>';
const form = document.querySelector('#f');
form.addEventListener('formdata', (event) => {
  event.formData.append('tz', 'Europe/Oslo'); // computed, not typed by the user
});
console.log([...new FormData(form)]);
```

```output
[ [ 'title', 'Hi' ], [ 'tz', 'Europe/Oslo' ] ]
```

### Sending it with fetch

Passing a `FormData` as the `body` of `fetch` sends it as `multipart/form-data`, files included. The browser generates a random boundary and sets `Content-Type: multipart/form-data; boundary=…` for you:

```js title="send-multipart.js"
const fd = new FormData();
fd.append('title', 'Holiday');
fd.append('photo', new Blob(['...bytes...'], { type: 'image/jpeg' }), 'beach.jpg');

const request = new Request('https://example.com/upload', { method: 'POST', body: fd });
const type = request.headers.get('content-type');
console.log(type.split(';')[0], type.includes('boundary='));
```

```output
multipart/form-data true
```

> [!WARNING] Do not set Content-Type for FormData
> Writing `headers: { 'Content-Type': 'multipart/form-data' }` yourself replaces the browser's header, and the boundary disappears. The server can no longer find where parts begin and end, and typically reports an empty body or a parse error. Leave the header unset.

## Converting to URLSearchParams

Some endpoints expect `application/x-www-form-urlencoded`, and GET requests need a query string. `URLSearchParams` accepts any iterable of pairs, including a `FormData`:

```js title="to-urlencoded.js"
const fd = new FormData();
fd.append('q', 'red shoes');
fd.append('tag', 'sale');
fd.append('tag', 'new');
fd.append('file', new Blob(['x']), 'a.txt');

console.log(new URLSearchParams(fd).toString());
```

```output
q=red+shoes&tag=sale&tag=new&file=%5Bobject+File%5D
```

Repeated names survive. Files do not: each value is turned into a string, so a `File` becomes the text `[object File]`. Only convert forms without file inputs, or remove them first. As a `fetch` body, a `URLSearchParams` gets `Content-Type: application/x-www-form-urlencoded;charset=UTF-8` automatically. For a GET form handled in script, build the URL with `url.search = new URLSearchParams(fd)` (see [[b3-url-api]]).

## Converting to JSON

Many APIs want JSON. `JSON.stringify(formData)` does **not** work — `FormData` has no enumerable own properties, so the result is `"{}"`. The common one-liner is `Object.fromEntries`:

```js title="to-json.js"
const fd = new FormData();
fd.append('name', 'Ana');
fd.append('tag', 'travel');
fd.append('tag', 'food');
fd.append('age', '31');

console.log(JSON.stringify(fd));
console.log(Object.fromEntries(fd));
```

```output
{}
{ name: 'Ana', tag: 'food', age: '31' }
```

`Object.fromEntries` keeps the **last** value for each name, so `travel` silently disappeared. And every value is still a string — `age` is `'31'`, not `31`. A correct conversion decides, per field, what shape and type it should have. A small general helper handles repeated names:

```js title="form-to-object.js"
function formToObject(fd) {
  const out = {};
  for (const key of new Set(fd.keys())) {
    const values = fd.getAll(key);
    out[key] = values.length > 1 ? values : values[0];
  }
  return out;
}

const fd = new FormData();
fd.append('name', 'Ana');
fd.append('tag', 'travel');
fd.append('tag', 'food');
console.log(formToObject(fd));
```

```output
{ name: 'Ana', tag: [ 'travel', 'food' ] }
```

This still has a flaw: a checkbox group with exactly one ticked box produces a string rather than a one-element array, and with none ticked the key is missing. Generic helpers cannot know which fields are lists, which are numbers, and which unchecked boxes mean `false`. Production code usually parses the object with a **schema** (for example Zod, `z.coerce.number()` for numbers and an explicit array for tags), which fixes types and shapes in one place and validates at the same time. Conventions like `name="address[city]"` for nested objects are a server-framework convention (PHP, Rails, `qs`), not something the browser understands; you must parse them yourself.

## Worked example: one submit handler, three formats

```js title="submit-handler.js"
document.body.innerHTML = `
  <form id="f" action="/api/notes" method="post">
    <input name="title" value="Plan">
    <input name="tag" type="checkbox" value="a" checked>
    <input name="tag" type="checkbox" value="b" checked>
    <button name="intent" value="save">Save</button>
  </form>`;
const form = document.querySelector('#f');

form.addEventListener('submit', (event) => {
  event.preventDefault();
  const fd = new FormData(form, event.submitter); // include the clicked button

  const multipartBody = fd;                         // keeps files
  const urlencodedBody = new URLSearchParams(fd);   // text only
  const jsonBody = JSON.stringify({
    title: fd.get('title'),
    tags: fd.getAll('tag'),                         // always an array
    intent: fd.get('intent'),
  });
  console.log(urlencodedBody.toString());
  console.log(jsonBody);
  // fetch(form.action, { method: 'POST', body: multipartBody });
  // fetch(form.action, { method: 'POST', body: jsonBody,
  //   headers: { 'Content-Type': 'application/json' } });
});

form.querySelector('button').click();
```

```output
title=Plan&tag=a&tag=b&intent=save
{"title":"Plan","tags":["a","b"],"intent":"save"}
```

The handler builds the entry list once with the submitter, then packs it three ways. Note which version sets a header: JSON needs `Content-Type: application/json` because a string body would otherwise be sent as `text/plain;charset=UTF-8`; `FormData` and `URLSearchParams` bodies set their own type. The JSON is built field by field, which is more code than `Object.fromEntries` but makes the shape explicit — `tags` is always an array, whatever the user ticked.

## How it works internally

The HTML standard defines a single algorithm, **"constructing the entry list"**, used by native submission and by `new FormData(form)`. It walks the form's associated controls in tree order, skips those that are disabled, unchecked, nameless or non-submitter buttons, appends entries (a file input with no file contributes an empty file named `""` with type `application/octet-stream`), fires the `formdata` event, and returns the list. Encoding is a separate step: urlencoded serialization (the same one `URLSearchParams` uses), multipart encoding with a generated boundary, or text/plain. Because both paths share the first step, `new FormData(form)` is the most faithful way to reproduce what the browser would have sent.

## In real systems

- **Uploads** send `FormData` straight to an endpoint or to a pre-signed storage URL, sometimes adding progress reporting with `XMLHttpRequest`, since `fetch` has no upload progress events (see [[b3-fetch-vs-xhr]]).
- **Progressive enhancement** frameworks (Remix, React Router actions, Next.js server actions) receive a `FormData` on the server, so the same handler works for native and scripted submissions.
- **Search and filter UIs** turn `FormData` into `URLSearchParams` and push it into the URL with the History API, making the page state shareable.
- **JSON APIs** map `FormData` through a schema to get typed, validated objects before sending.

## Trade-offs and alternatives

Multipart is the only browser-native format for files and keeps everything, but it is verbose and some APIs refuse it. Urlencoded is compact and universally parsed, but text-only and flat. JSON matches most APIs and supports nesting and real types, but you must design the mapping and handle files separately (multipart upload, or a separate upload step returning an ID). Reading fields individually (`form.elements.title.value`) is fine for a two-field form; beyond that, `FormData` is shorter and gets the submission rules right.

## Common mistakes

- **`JSON.stringify(formData)`** — gives `"{}"`.
- **`Object.fromEntries` with repeated names** — keeps only the last value.
- **Setting `Content-Type` for a `FormData` body** — breaks the boundary.
- **Forgetting the submitter** — use `new FormData(form, event.submitter)` when buttons carry meaning.
- **Expecting numbers or booleans** — every non-file value is a string, and unchecked checkboxes are absent rather than `false`.
- **Converting a form with files to `URLSearchParams`** — files become `[object File]`.
- **Hand-rolled serializers** that include disabled fields or unticked boxes.

## Interview perspective

- *"How do you send a form with a file using fetch?"* — `new FormData(form)` as the body, no manual Content-Type; explain the boundary.
- *"What is wrong with Object.fromEntries(new FormData(form))?"* — Repeated names collapse, everything is a string, unchecked boxes are missing.
- *"get vs getAll? append vs set?"* — First value vs all values; add vs replace all.
- *"How would you add a computed field to every submission?"* — The `formdata` event, or a hidden input.

```quiz
Q: A form has three checked checkboxes named `tag`. What does `Object.fromEntries(new FormData(form)).tag` contain?
- [ ] An array of the three values
- [ ] The first value
- [x] The last value
- [ ] `undefined`
> `Object.fromEntries` assigns each pair in order, so later values overwrite earlier ones. Use `getAll('tag')` to keep all three.
```

```quiz
Q: An upload sent with `fetch(url, { method: 'POST', body: formData, headers: { 'Content-Type': 'multipart/form-data' } })` arrives empty. Why?
- [ ] FormData cannot be sent with fetch
- [x] The manual header has no boundary, so the server cannot split the parts
- [ ] The method must be PUT for files
- [ ] FormData only works with XMLHttpRequest
> When the body is FormData, the browser generates the boundary and adds it to the Content-Type it sets. Overriding the header removes it. Delete the header line.
```

```quiz
Q: Which call includes the clicked "Publish" button's name and value in the data?
- [ ] `new FormData(form)`
- [x] `new FormData(form, event.submitter)`
- [ ] `new FormData(event.submitter)`
- [ ] `new URLSearchParams(form)`
> Buttons are only included when they are the submitter; the second constructor argument tells FormData which one that was. Without it, the button is skipped.
```

## Practice

1. Write a submit handler that sends a profile form (including an avatar file) with `FormData`, and confirm in the Network panel that the request is multipart with a boundary.
2. Write `formToJson(form, schema)` that converts fields to numbers, booleans (checkboxes) and arrays according to a small schema object you define.
3. Make a filter form that updates the URL query string on every `change`, and restores the form from the URL on page load.
4. Use the `formdata` event to add the content of a `contenteditable` editor to a form's submissions.

## Quick revision {#quick-revision}

- Serialization = turning a form's entry list into multipart, urlencoded or JSON.
- `new FormData(form)` uses the native submission rules: named, enabled, checked, selected; buttons only as submitter — pass `new FormData(form, submitter)`.
- `get` first value, `getAll` all values, `has`, `append` adds, `set` replaces all, `delete`, iterable in order.
- Non-Blob values become strings; Blobs become `File`s (third argument = filename, default `"blob"`). FormData is a snapshot.
- `formdata` event fires on every entry-list construction; append computed fields there.
- `fetch` with FormData → multipart with boundary; never set Content-Type by hand. URLSearchParams body → urlencoded, set automatically. JSON string → set `application/json`.
- `new URLSearchParams(fd)` keeps duplicates, turns files into `[object File]`.
- `JSON.stringify(fd)` → `"{}"`; `Object.fromEntries(fd)` keeps last duplicate, all strings; use `getAll` or a schema.

## Key takeaways {#key-takeaways}

- Let the browser decide what is submitted: `new FormData(form, submitter)` matches native submission.
- `FormData` holds a list, not an object; repeated names are normal and need `getAll`.
- Multipart is the only browser-native way to send files, and its boundary must come from the browser.
- Conversions lose information: URLSearchParams loses files, `Object.fromEntries` loses duplicates and types.
- For JSON APIs, map fields explicitly or through a schema rather than trusting a generic one-liner.
