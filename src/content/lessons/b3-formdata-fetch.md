---
summary: FormData collects form fields and files into a body that fetch sends as multipart/form-data. You will learn how to build FormData from a form or by hand, how the browser encodes it, why you must not set Content-Type yourself, and when JSON or URLSearchParams is the better body.
difficulty: intermediate
minutes: 35
objectives:
  - Build a FormData object from a form element and by hand with append, set and delete
  - Explain how multipart/form-data encodes fields and files and why the boundary matters
  - Send FormData with fetch without breaking the Content-Type header
  - Choose between multipart, URL-encoded and JSON bodies for a given endpoint
  - Debug missing fields, unchecked checkboxes and empty file inputs in submitted forms
---

## Introduction

A classic HTML form submits itself: the browser reads every field, encodes the values, sends a POST and navigates to whatever page the server returns. Modern applications usually want the submission without the navigation, so they can show a spinner, keep the user's place and display validation errors inline. That means JavaScript must collect the form's values and send them with `fetch`.

Collecting values by hand (`input.value` for each field) is tedious and easy to get wrong, and it cannot carry files at all. **`FormData`** solves both problems. It is a browser-provided collection of name–value pairs, where a value is either a string or a `File`, and it can be filled from a `<form>` element in one line. Passed as a fetch `body`, it is encoded as **`multipart/form-data`**, the same format a browser uses when a form with a file input is submitted, which every server framework knows how to parse.

## Before you start

- **fetch and request bodies**, including how `Content-Type` is chosen. See [[b3-fetch]].
- **HTML forms and submission**: `name` attributes, the `submit` event, `preventDefault()`. See [[b3-forms-browser]] and [[b3-form-submission]].
- **Blobs and files**: a `File` is a `Blob` with a name. See [[b3-blob-file]].
- The `FormData` interface itself is covered in more depth in [[b3-formdata-api]]; this lesson focuses on sending it.

## The intuition

Think of FormData as a **filing envelope with labelled slots**. Each slot has a label (the field name) and holds either a note (a string) or an attached document (a file). Several slots may share a label, just as a form can have several checkboxes named `tag`. When you hand the envelope to fetch, the browser packs it into a parcel where each slot becomes a separately wrapped section, separated by a unique divider line so the server can tell where one section stops and the next begins. That divider is the **boundary**, and the server can only unpack the parcel if it knows exactly what the divider looks like.

## Building FormData

There are two ways to fill a `FormData`.

**From a form element**, `new FormData(form)` reads the form's current values using the same rules as a real submission. Fields are included only if they have a `name`, are not `disabled`, and are "successful": text inputs, textareas and selects always; checkboxes and radio buttons only when checked; file inputs as `File` objects. Buttons are excluded unless you pass the button that submitted the form as a second argument, `new FormData(form, event.submitter)`, which modern browsers support (2022 onward).

```js
form.addEventListener('submit', async (event) => {
  event.preventDefault();                    // stop the page navigation
  const data = new FormData(form, event.submitter);
  const res = await fetch(form.action, { method: 'POST', body: data });
  if (!res.ok) showErrors(await res.json());
});
```

This is a browser fragment: it needs a page containing `form` and a `showErrors` function. Using `form.action` keeps the URL in the HTML, so the same form still works without JavaScript, a technique called **progressive enhancement**.

**By hand**, you create an empty `FormData` and call its methods. The behaviour of those methods is worth seeing exactly:

```js title="formdata-basics.js"
const fd = new FormData();
fd.append('title', 'Holiday photos');
fd.append('tag', 'beach');
fd.append('tag', 'sunset');                       // same name twice
fd.append('photo', new Blob(['fake-png-bytes'], { type: 'image/png' }), 'sea.png');

console.log(fd.get('tag'), fd.getAll('tag'));
const file = fd.get('photo');
console.log(file.constructor.name, file.name, file.type, file.size);

fd.set('tag', 'travel');                          // replaces all "tag" entries
console.log(fd.getAll('tag'), fd.has('title'));

for (const [name, value] of fd) {
  console.log(name, typeof value === 'string' ? value : `[File ${value.name}]`);
}
```

```output
beach [ 'beach', 'sunset' ]
File sea.png image/png 14
[ 'travel' ] true
title Holiday photos
tag travel
photo [File sea.png]
```

This runs in Node 22, which implements `FormData`, `Blob` and `File` like browsers do. `append` adds an entry and keeps existing ones with the same name; `get` returns the first value and `getAll` all of them. `set` replaces every entry with that name by a single one, kept at the position of the first. When you append a `Blob` with a third argument, it is stored as a `File` with that filename; without the third argument it gets the name `"blob"`. Values that are neither strings nor blobs are converted to strings, so `fd.append('count', 3)` stores `"3"` and `fd.append('meta', { a: 1 })` stores `"[object Object]"`; serialise objects with `JSON.stringify` yourself.

Iteration yields entries in insertion order, which is also the order they are sent. To inspect a `FormData` while debugging, iterate it or use `Object.fromEntries(fd)` (which keeps only the last value of repeated names); `console.log(fd)` in a browser shows an unhelpful empty-looking object.

## Sending FormData with fetch

Pass the object as `body` and do nothing else:

```js
await fetch('/api/albums', { method: 'POST', body: formData });
```

The browser sets the header to something like `Content-Type: multipart/form-data; boundary=----WebKitFormBoundary7MA4YWxkTrZu0gW` and encodes the body to match. You can see that without a network by putting FormData in a `Request` and reading the result back:

```js title="multipart-encoding.js"
async function main() {
  const fd = new FormData();
  fd.append('title', 'Holiday photos');
  fd.append('photo', new Blob(['PNGDATA'], { type: 'image/png' }), 'sea.png');

  const req = new Request('https://example.com/upload', { method: 'POST', body: fd });
  const type = req.headers.get('content-type');
  console.log(type.split(';')[0], '| has boundary:', type.includes('boundary='));

  const boundary = type.split('boundary=')[1];
  const body = (await req.text()).replaceAll(boundary, 'BOUNDARY');
  console.log(body.replaceAll('\r\n', '\n').trimEnd());   // show CRLF as plain lines
}
main();
```

```output
multipart/form-data | has boundary: true
--BOUNDARY
Content-Disposition: form-data; name="title"

Holiday photos
--BOUNDARY
Content-Disposition: form-data; name="photo"; filename="sea.png"
Content-Type: image/png

PNGDATA
--BOUNDARY--
```

The random boundary is replaced with `BOUNDARY` so the output is stable; the real one is generated per request, and its exact format differs between browsers and Node. Each **part** starts with `--` plus the boundary, has its own small headers (`Content-Disposition` naming the field and, for files, the filename; a `Content-Type` for files), a blank line, then the raw value. The body ends with the boundary followed by `--`. Lines end with CRLF (`\r\n`). File contents are included as raw bytes, not base64, so multipart is efficient for binary uploads.

This is why you **must not set `Content-Type` yourself** when sending FormData. If you write `headers: { 'Content-Type': 'multipart/form-data' }`, your header replaces the browser's, the `boundary=` parameter is missing, and the server cannot find where parts begin. Typical symptoms are an empty `req.body` or a "Multipart: Boundary not found" error. Remove the header and let the browser set it.

Other headers are fine. Adding `Authorization` or a CSRF token header alongside a FormData body works normally; cross-origin, those custom headers trigger a CORS preflight, while multipart itself is a CORS-safelisted content type and does not.

## Choosing a body format

FormData is one of three common formats for structured request bodies:

| Body | Content-Type | Good for | Limits |
|---|---|---|---|
| `FormData` | `multipart/form-data; boundary=…` | Files, forms with uploads, progressive enhancement | Flat name–value pairs; all non-file values are strings |
| `URLSearchParams` | `application/x-www-form-urlencoded;charset=UTF-8` | Small forms without files, OAuth token endpoints | No files; percent-encoding inflates binary or non-ASCII text |
| `JSON.stringify(obj)` | `application/json` (set it yourself) | APIs with nested data, numbers, booleans, arrays | No files without base64; cross-origin needs preflight |

You can convert between them. `new URLSearchParams(formData)` produces a URL-encoded body from a form that has no files, and `Object.fromEntries(formData)` gives a plain object you can send as JSON:

```js title="convert.js"
async function main() {
  const fd = new FormData();
  fd.append('email', 'ada@example.com');
  fd.append('plan', 'pro');

  console.log(Object.fromEntries(fd));
  const urlEncoded = new URLSearchParams(fd);
  console.log(urlEncoded.toString());

  const req = new Request('https://example.com', { method: 'POST', body: urlEncoded });
  console.log(req.headers.get('content-type'));
  console.log((await req.formData()).get('email'));
}
main();
```

```output
{ email: 'ada@example.com', plan: 'pro' }
email=ada%40example.com&plan=pro
application/x-www-form-urlencoded;charset=UTF-8
ada@example.com
```

The last line shows `formData()` parsing a URL-encoded body back into a `FormData`; the same method parses multipart bodies, which is how a Service Worker or server-side handler using the Fetch API reads uploads. Note that `Object.fromEntries` loses repeated names, and both conversions throw away type information: every value is a string. If your API needs `{ "seats": 3, "tags": ["a", "b"] }`, build that object explicitly from the form rather than converting blindly.

## How it works internally

When `fetch` receives a `FormData` body, it runs the multipart encoding algorithm from the HTML Standard: generate a boundary unlikely to appear in the content, write each entry as a part in order, escape quotes and newlines in field names and filenames, and attach the `Content-Type` with that boundary. For `File` entries the bytes are streamed from the file on disk as the request is sent rather than copied into memory first, which is why uploading a 1 GB file does not need 1 GB of JavaScript heap.

`new FormData(form)` runs the HTML **"constructing the entry list"** algorithm, the same one a native submit uses. It also fires a `formdata` event on the form, which lets other code (for example a custom element) add entries at the last moment.

## In real systems

File uploads are the main use: profile pictures, document attachments, CSV imports. Server frameworks parse multipart with dedicated tools (Multer or Busboy in Node, Spring's `MultipartFile`, Python's `request.files`), and most impose size limits you need to know about. Framework form features rely on FormData directly: React 19 form actions receive a `FormData` argument (`<form action={async (formData) => ...}>`), and Remix and Next.js server actions read uploads the same way.

For large files, applications often avoid sending bytes through their own server: the backend issues a pre-signed URL for object storage such as Amazon S3, and the browser uploads straight to it with fetch, either as a raw `PUT` of the `File` or as a multipart POST with the storage provider's required fields in a `FormData`. If users need an upload percentage, the upload uses XHR, because fetch cannot report upload progress (see [[b3-fetch-vs-xhr]]).

## Common mistakes

**Setting `Content-Type: multipart/form-data` manually.** The boundary is lost and the server cannot parse the body. Omit the header.

**Fields missing from `new FormData(form)`.** The input has no `name`, or it is `disabled`. Use `readonly` if the value should be submitted but not edited.

**Unchecked checkboxes disappear.** They are not submitted at all, rather than sent as `false`. The server must treat a missing name as false, or you add an explicit value.

**Empty file inputs still send an entry.** An empty `<input type="file" name="avatar">` contributes a `File` with name `""` and size 0. Check `file.size > 0` before treating it as an upload.

**Expecting numbers or booleans.** FormData values are strings or files. Convert on the server, or send JSON.

**`console.log(formData)` looks empty.** Iterate the entries instead.

## Interview perspective

**"How do you upload a file with fetch?"** Put the `File` from an input into a `FormData` and POST it as the body without setting `Content-Type`. Explain the boundary. Mention that progress requires XHR, and that large uploads often go straight to object storage with a pre-signed URL.

**"FormData or JSON?"** Multipart when files are involved or the endpoint is a classic form handler; JSON for typed, nested API payloads.

**"Why did the server receive an empty body?"** Most often a manually set multipart `Content-Type` without the boundary, or fields without `name` attributes.

## Practice

1. Build a signup form with a name, an optional avatar and a "subscribe" checkbox. Submit it with fetch and FormData, and on the server side (or with `await new Request(url, { method: 'POST', body }).formData()`) print every entry.
2. Write `formToJson(form)` that returns an object where repeated names become arrays and the "subscribe" checkbox becomes a real boolean.
3. Explain, from the multipart output above, how a server would find the end of the `photo` part if the file itself contained the text `--BOUNDARY`.

```quiz
Q: Why should you not write `headers: { 'Content-Type': 'multipart/form-data' }` when the body is a FormData?
- [ ] Browsers reject the request
- [x] It replaces the browser's header, which includes the boundary the server needs to split the parts
- [ ] Multipart must be sent as a GET
- [ ] It turns off file uploads
> The body's parts are separated by a generated boundary that only the browser knows. The browser announces it in `Content-Type: multipart/form-data; boundary=…`; your header overwrites that and the server cannot parse the body.
```

```quiz
Q: A form has `<input type="checkbox" name="terms">` left unchecked. What does `new FormData(form).get('terms')` return?
- [ ] `"off"`
- [ ] `"false"`
- [x] `null`, because unchecked checkboxes are not included at all
- [ ] `""`
> Only checked checkboxes are part of a form's submitted entries; when checked and without a `value` attribute they send `"on"`. Unchecked ones produce no entry, so `get` returns `null`.
```

```quiz
Q: Which body is the best fit for sending `{ "seats": 3, "options": { "window": true } }` to a JSON API with no files?
- [ ] FormData
- [ ] URLSearchParams
- [x] `JSON.stringify(...)` with `Content-Type: application/json`
- [ ] A Blob of type text/plain
> FormData and URL-encoded bodies are flat and stringly typed, so the nesting, number and boolean would need custom encoding. JSON carries them directly; multipart is the right choice when files are involved.
```

## Quick revision {#quick-revision}

- `FormData`: ordered name–value entries; values are strings or `File`s; names may repeat.
- `new FormData(form, submitter?)`: named, enabled, successful controls only; unchecked boxes omitted; empty file input gives a 0-byte `File` named `""`.
- `append` adds, `set` replaces all with one, `get` first, `getAll` all, `has`, `delete`, iterate for entries.
- `append(name, blob, filename)` stores a `File`; non-string values are stringified.
- As a fetch body: `multipart/form-data; boundary=…` set by the browser. Never set it manually.
- Multipart parts: `--boundary`, `Content-Disposition` (name, filename), optional `Content-Type`, blank line, raw bytes; ends with `--boundary--`.
- Alternatives: `URLSearchParams` (no files, URL-encoded), JSON (typed, nested, no files).
- `request.formData()` / `response.formData()` parse multipart and URL-encoded bodies.
- Upload progress needs XHR.

## Key takeaways {#key-takeaways}

- FormData is the bridge between HTML forms and fetch, and the standard way to upload files.
- The browser owns the multipart boundary, so it must own the `Content-Type` header too.
- `new FormData(form)` applies the real submission rules, including the ones that surprise people: no name, disabled and unchecked fields are left out.
- Use multipart for files and form-style endpoints, JSON for typed API data, URL-encoded for small legacy or OAuth forms.
