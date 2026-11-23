---
summary: A Blob is the browser's object for an immutable chunk of raw bytes with a media type, and a File is a Blob with a name and a timestamp. You will learn how to build Blobs, read them with the modern promise methods and the older FileReader, and turn them into URLs that images, links and workers can load.
difficulty: intermediate
minutes: 50
objectives:
  - Explain what a Blob is, why it is immutable, and how it differs from an ArrayBuffer or a string
  - Construct Blobs from strings, typed arrays and other Blobs, and predict their size and type
  - Read the contents of a Blob or File with text(), arrayBuffer(), stream() and FileReader, and choose between them
  - Obtain File objects from inputs and drag-and-drop, and describe which metadata they carry
  - Create and revoke object URLs correctly and explain the memory leak that forgetting revokeObjectURL causes
---

## Introduction

Web applications constantly handle data that is not text in a JavaScript variable: a photo the user picks for their avatar, a CSV export generated in the browser, a PDF returned by an API, a recording from the microphone. All of these are **binary data** — sequences of bytes — and the page needs a way to hold them, describe what kind of data they are, pass them to other APIs, and read them when necessary.

The browser's answer is the **Blob** (Binary Large OBject). A Blob is an immutable, read-only chunk of bytes together with a **media type** (also called a MIME type) such as `image/png` or `text/csv`. A **File** is a Blob that also carries a file name and a last-modified time. Nearly every browser API that deals with "a file" speaks Blob: `<input type="file">` gives you File objects, `fetch` can send a Blob as a request body and give you one back with `response.blob()`, `canvas.toBlob()` produces one, `MediaRecorder` emits them, and IndexedDB can store them.

This lesson covers the whole family: building Blobs, the File object, reading contents (with the modern promise methods and with the older `FileReader`), and object URLs, which let a Blob be used anywhere a URL is expected. The lessons that follow apply these pieces: [[b3-blob-download]] saves a Blob to disk, [[b3-blob-upload]] sends one to a server, and [[b3-blob-streaming]] processes large ones piece by piece.

## Before you start

- **Promises and async/await** — every modern Blob reading method returns a promise. See [[b1-promises]] and [[b1-async-await]].
- **ArrayBuffer and typed arrays** — Blobs are often built from, or read into, `Uint8Array` and `ArrayBuffer`. See [[b1-arraybuffer]] and [[b2-typed-arrays]].
- **The browser event loop** — `FileReader` reports results through events queued as tasks. See [[b3-browser-event-loop]].

## The intuition

Think of a Blob as a **sealed, labelled box** in a warehouse. The label says what is inside (`image/jpeg`) and how big it is (`48 213` bytes). You cannot open the box and change its contents — if you want different contents, you make a new box, possibly by combining existing boxes or cutting a section out of one. Handing a box to someone (`fetch`, an `<img>`, a worker) is cheap, because you pass the box itself rather than unpacking it.

Two details make the analogy accurate. First, the box may not be fully in memory: a File chosen by the user is usually a reference to a file on disk, and the browser reads bytes only when somebody asks for them. Second, looking inside is **asynchronous**. Reading even a small Blob returns a promise, because in general the bytes might have to come from disk.

Where the analogy stops working: a Blob is not a container you can index like an array. To get at individual bytes you must read the Blob into an `ArrayBuffer` first.

## Blob Constructor {#b3-blob-constructor}

The **Blob constructor** creates a new Blob in memory from a list of parts. Its signature is `new Blob(blobParts, options)`. `blobParts` is an array (any iterable, in current browsers) whose items can be strings, `ArrayBuffer`s, typed arrays or `DataView`s, or other Blobs. The new Blob's bytes are the bytes of each part, concatenated in order. `options` is an optional object with `type` (the media type) and `endings`.

Each kind of part is turned into bytes in a specific way, and knowing these rules lets you predict `size` exactly:

| Part | How it becomes bytes |
|---|---|
| String | Encoded as UTF-8. `'é'` becomes 2 bytes, an emoji usually 4 |
| `ArrayBuffer`, typed array, `DataView` | Its bytes are copied as they are |
| Blob (or File) | Its bytes are included as they are |
| Anything else (a number, an object) | Converted to a string first, then UTF-8 encoded. `42` becomes `'42'`, an object becomes `'[object Object]'` |

The last row is a frequent source of surprises: passing a plain object does not serialise it as JSON. If you want JSON in a Blob, call `JSON.stringify` yourself.

```js title="blob-constructor.js"
const bytes = new Uint8Array([72, 105]);            // "Hi" in ASCII
const blob = new Blob(['é', bytes, new Blob(['!']), 42], { type: 'Text/Plain' });

console.log(blob.size, blob.type);
console.log(await blob.text());

const view = new Uint8Array(await blob.arrayBuffer());
console.log(Array.from(view).join(' '));

bytes[0] = 0;                                       // mutate the source array afterwards
console.log(await blob.text());
```

```output
7 text/plain
éHi!42
195 169 72 105 33 52 50
éHi!42
```

Walk through the output. The size is 7 because `'é'` encodes to two UTF-8 bytes (195, 169), the `Uint8Array` contributes 2, the inner Blob 1, and the number `42` becomes the two-character string `'42'`. The type was given as `Text/Plain` but reads back as `text/plain`: the constructor **lowercases** the type. (If the type contains a character outside the printable ASCII range, the spec says the type becomes the empty string.) The type is otherwise not validated — `new Blob([], { type: 'banana' })` is allowed, and the browser takes your word for it.

The final line shows **immutability**. The constructor copied the bytes out of `bytes`, so changing the typed array afterwards does not affect the Blob. That copy is what makes Blobs safe to pass around: no code holding a reference can change the data under another piece of code.

The `endings` option controls line endings in string parts only. The default, `'transparent'`, keeps them unchanged. `'native'` converts every `\n` to the platform's convention (`\r\n` on Windows), which can be useful for text files meant to open in old Windows editors, and otherwise is best avoided because the size then depends on the user's operating system.

### Slicing

`blob.slice(start, end, contentType)` returns a **new Blob** covering a byte range of the original. It works like `Array.prototype.slice`: `end` is exclusive, negative numbers count from the end, and out-of-range values are clamped. Slicing does not modify the original (nothing can), and browsers implement it without copying the bytes — the new Blob refers to a range of the same underlying data. That makes slicing a 2 GB File into 5 MB chunks cheap, which is how chunked uploads work ([[b3-blob-upload]]).

Two details trip people up. A slice's type is the empty string unless you pass the third argument; it does not inherit the parent's type. And slicing works on **bytes**, not characters, so a slice can cut a multi-byte UTF-8 character in half:

```js title="slice.js"
const blob = new Blob(['éHi!42'], { type: 'text/plain' });

const part = blob.slice(0, 2);
console.log(part.size, JSON.stringify(part.type), await part.text());

const broken = blob.slice(0, 1);                    // first byte of 'é' only
console.log(JSON.stringify(await broken.text()));

console.log(await blob.slice(-3, undefined, 'text/plain').text());
```

```output
2 "" é
"�"
!42
```

`text()` decodes as UTF-8 and replaces the incomplete byte sequence with U+FFFD, the replacement character. When you process a large text file in byte chunks, you must decode with a streaming decoder that carries partial characters between chunks — covered in [[b3-blob-streaming]].

### Reading a Blob's contents

Blobs have promise-returning methods for reading:

- `blob.text()` resolves to a string, always decoded as UTF-8 (regardless of `type`).
- `blob.arrayBuffer()` resolves to an `ArrayBuffer` with a copy of the bytes.
- `blob.bytes()` resolves to a `Uint8Array` directly. It is newer (Firefox 125, Safari 18, Chrome 132, Node.js 22) — check support before relying on it, or use `new Uint8Array(await blob.arrayBuffer())`.
- `blob.stream()` returns a `ReadableStream` of `Uint8Array` chunks, for reading without loading everything into memory at once ([[b3-blob-streaming]]).

Before these methods existed (they arrived around 2019–2020), the only way to read a Blob was `FileReader`, covered below. In new code, prefer the promise methods.

### Where Blobs come from in practice

You rarely call the constructor for user files — the browser builds those for you. You call it when **your code generates** data: an exported CSV, a JSON backup, an SVG you assembled, or bytes you computed. Other APIs produce Blobs too: `await response.blob()` from `fetch`, `canvas.toBlob(callback, 'image/webp')`, `MediaRecorder`'s `dataavailable` events, and `navigator.clipboard.read()`.

## File Object {#b3-file-object}

A **File** is a Blob with two extra read-only properties: `name`, the file name without any directory path, and `lastModified`, a timestamp in milliseconds since the Unix epoch. `File` is a subclass of `Blob`, so every Blob method — `slice`, `text`, `arrayBuffer`, `stream` — works on a File, and every API that accepts a Blob accepts a File.

You usually receive File objects from the browser rather than create them. The three main sources are:

1. **`<input type="file">`** — its `files` property is a `FileList`, an array-like list of File objects. Add the `multiple` attribute to allow several, and `accept` (such as `accept="image/*,.pdf"`) to filter the picker. `accept` is only a hint to the picker: users can usually override it, so the server must still validate.
2. **Drag and drop** — in a `drop` event, `event.dataTransfer.files` holds the dropped files ([[b3-drag-drop]]).
3. **Paste** — `event.clipboardData.files` in a `paste` event contains pasted images and files.

```html title="picker.html"
<input type="file" id="picker" accept="image/*" multiple>
<ul id="list"></ul>
<script>
  const picker = document.getElementById('picker');
  picker.addEventListener('change', () => {
    const list = document.getElementById('list');
    list.textContent = '';
    for (const file of picker.files) {           // FileList is iterable
      const li = document.createElement('li');
      const kb = (file.size / 1024).toFixed(1);
      li.textContent = `${file.name} — ${file.type || 'unknown type'} — ${kb} KB`;
      list.append(li);
    }
  });
</script>
```

This is browser-only code and was not run here; choosing `beach.png` would list something like `beach.png — image/png — 812.4 KB`.

### What the metadata really means

`file.type` is **guessed by the browser from the file extension**, not from the contents. Rename `virus.exe` to `cat.png` and the browser will report `image/png`. If the extension is unknown, `type` is the empty string. So `type` is good for choosing a UI (show an image preview, or a generic icon), and never for security decisions. A server that accepts uploads must inspect the actual bytes (for example the "magic number" at the start of a PNG) and treat the name as untrusted text.

`file.name` contains only the final name, never the user's directory path — browsers hide paths deliberately, for privacy. (The old `input.value` shows `C:\fakepath\beach.png` for the same reason.) An exception exists for directory uploads with the non-standard but widely supported `webkitdirectory` attribute, where each File gets a `webkitRelativePath` relative to the chosen folder.

`file.lastModified` comes from the file system for user files. For a File you construct, it defaults to the current time.

### Constructing a File

`new File(fileBits, fileName, options)` takes the same parts as the Blob constructor, a name, and options with `type` and `lastModified`. You construct one when an API needs a name attached — for example, to give a generated image a file name in a `FormData` upload, or in tests.

```js title="file.js"
const file = new File(['{"ok":true}'], 'report.json', {
  type: 'application/json',
  lastModified: Date.UTC(2026, 0, 15),
});

console.log(file instanceof Blob, file.name, file.size, file.type);
console.log(new Date(file.lastModified).toISOString());
console.log(JSON.parse(await file.text()));

const head = file.slice(0, 5);
console.log(head instanceof File, head.constructor.name);
```

```output
true report.json 11 application/json
2026-01-15T00:00:00.000Z
{ ok: true }
false Blob
```

The last line is worth remembering: **slicing a File returns a plain Blob**, so the name is lost. If you need a named chunk, wrap it: `new File([file.slice(0, 5)], 'part-1.json')`.

### A File is a snapshot reference, not a copy

A File from an input is a lightweight handle to the file on disk. The browser does not read the file when the user picks it; it reads when you call `text()`, `arrayBuffer()`, `stream()`, or upload it. A consequence: if the user edits or deletes the file between choosing it and your read, the read fails (browsers reject with a `NotReadableError`). Keep this in mind for long-lived pages, and read early if you need a stable copy. For persistent, writable access to files there is a separate API, the File System Access API, which is supported in Chromium-based browsers only.

## FileReader {#b3-file-reader}

**FileReader** is the original, event-based API for reading the contents of a Blob or File. It predates promises: you create a reader, start one read, and wait for an event that tells you the result is ready in `reader.result`. Modern code usually uses `blob.text()` and `blob.arrayBuffer()` instead, but FileReader is still everywhere in existing code, tutorials and libraries, and it has one capability the promise methods lack: `readAsDataURL`.

A reader has four read methods. Each starts an asynchronous read and returns immediately:

| Method | `reader.result` when done | Modern equivalent |
|---|---|---|
| `readAsText(blob, encoding)` | String, decoded with `encoding` (default UTF-8) | `blob.text()` (UTF-8 only) |
| `readAsArrayBuffer(blob)` | `ArrayBuffer` | `blob.arrayBuffer()` |
| `readAsDataURL(blob)` | A `data:` URL string, base64-encoded | No direct equivalent |
| `readAsBinaryString(blob)` | One character per byte | Deprecated; use `arrayBuffer()` |

`readAsText` is the one way to decode a Blob with a non-UTF-8 encoding such as `windows-1252` from the reading API itself; the alternative is `new TextDecoder('windows-1252').decode(await blob.arrayBuffer())`, which is just as good.

### The event lifecycle

A read fires events in this order: `loadstart`, zero or more `progress` events (each with `loaded` and `total` byte counts), then exactly one of `load` (success), `error` (failure) or `abort` (you called `reader.abort()`), and finally `loadend` in every case. `reader.readyState` moves from `0` (EMPTY) to `1` (LOADING) to `2` (DONE).

Because the events are delivered as tasks on the event loop, the result is never available synchronously, even for a tiny in-memory Blob:

```js title="file-reader.js"
const reader = new FileReader();
reader.addEventListener('load', () => console.log('load:', reader.result));
reader.addEventListener('loadend', () => console.log('loadend, state', reader.readyState));

reader.readAsText(new Blob(['hello']));
console.log('after call, state', reader.readyState, 'result', reader.result);
```

```output
after call, state 1 result null
load: hello
loadend, state 2
```

This runs in a browser (Node.js has no `FileReader`), and the output follows from the spec's event order. Note that one reader can perform only one read at a time: calling another `readAs…` method while `readyState` is LOADING throws an `InvalidStateError`. Create a new reader per read.

### Wrapping FileReader in a promise

When you need FileReader (usually for a data URL), wrap it once so the rest of your code can `await` it:

```js title="read-as-data-url.js"
function readAsDataURL(blob) {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => resolve(reader.result);
    reader.onerror = () => reject(reader.error);   // a DOMException such as NotReadableError
    reader.readAsDataURL(blob);
  });
}

const url = await readAsDataURL(new Blob(['Hi'], { type: 'text/plain' }));
console.log(url);
```

```output
data:text/plain;base64,SGk=
```

### Data URL or object URL?

A **data URL** embeds the whole content, base64-encoded, inside the URL string. Base64 makes it about 33% larger than the bytes, the string lives in the JavaScript heap, and every place that uses it carries a full copy. Data URLs are the right tool when you need the data **as text** — to store it in `localStorage`, put it in JSON, or send it somewhere that only accepts strings. For displaying a picked image or offering a download, an object URL (next section) is cheaper: it is a short reference, and creating it does not read or copy the file.

> [!MISTAKE] Reading a large file as a data URL to preview it
> `readAsDataURL` on a 20 MB photo produces a roughly 27 MB string, then the `<img>` decodes it again. `img.src = URL.createObjectURL(file)` shows the same preview without reading the file into JavaScript at all.

FileReader also exists in a synchronous form, `FileReaderSync`, available only inside workers, where blocking does not freeze the page ([[b3-web-workers]]).

## URL.createObjectURL / revokeObjectURL {#b3-object-url}

An **object URL** (also called a blob URL) is a short URL string that points at a Blob held by the browser. `URL.createObjectURL(blob)` returns something like `blob:https://app.example.com/0b8f3c4e-0d2a-4c1e-9a77-5d1f6c2b9e10` — the `blob:` scheme, the page's origin, and a random UUID. Anything that loads a URL can then load the Blob: `<img src>`, `<video src>`, `<a href>`, `<iframe src>`, `new Worker(url)`, `fetch(url)`, CSS `background-image`.

The problem it solves: many browser features accept only a URL, but your data is a Blob. Converting the Blob to a data URL would copy and re-encode it. An object URL instead adds an entry to a per-document **blob URL store** that maps the URL to the Blob. Nothing is read or copied when the URL is created; the browser fetches from the Blob when something loads the URL.

```js title="preview.js"
const input = document.querySelector('input[type=file]');
const img = document.querySelector('img');

input.addEventListener('change', () => {
  const file = input.files[0];
  if (!file) return;

  const url = URL.createObjectURL(file);
  img.addEventListener('load', () => URL.revokeObjectURL(url), { once: true });
  img.src = url;
});
```

This is browser-only code and was not run here.

### Why revoking matters

The blob URL store holds a **strong reference** to the Blob. While the URL is registered, the Blob cannot be garbage collected, even if no JavaScript variable refers to it any more — the browser has no way to know whether some code will still load the URL later. The entry lives until you call `URL.revokeObjectURL(url)` or the document that created it unloads.

In a single-page application the document may live for hours. A gallery that creates an object URL for each thumbnail and never revokes them keeps every image's bytes alive: a slow, invisible memory leak ([[b1-memory-leaks]]). The rule is to **revoke as soon as the URL has been used**:

- For an `<img>` or `<video>`, revoke after the element has loaded it (the `load` event, or `loadeddata` for media). Once loaded, the element keeps its own copy of the decoded data; revoking does not blank the image.
- For a download link, revoke after the click has started the download (see [[b3-anchor-download]] for the timing).
- In a React component, revoke in the effect's cleanup, so the URL is released when the file changes or the component unmounts.

Revoking twice, or revoking a URL that was never created, is harmless; it does nothing. Loading a URL after it has been revoked fails, like loading a missing resource.

### Scope and lifetime rules

- An object URL is valid only in the **same origin**, and in the agent cluster that created it; a page on another site cannot load your blob URLs. A worker can create its own.
- It dies when the creating document (or worker) goes away. You cannot store a blob URL in `localStorage` and use it after a reload. Store the Blob itself in IndexedDB instead ([[b3-indexeddb]]).
- The URL has no meaningful path; you cannot append `?page=2` or `/other.css` to it to reach other resources. A blob URL HTML page whose CSS uses relative paths will not find them.
- Content Security Policy must allow the `blob:` scheme for the relevant directive (for example `img-src 'self' blob:`) or the load is blocked ([[b3-csp]]).

`URL.createObjectURL` also accepts a `MediaSource` (for media streaming players). Passing a camera `MediaStream` used to be allowed and has been removed; use `video.srcObject = stream` instead.

## How it works internally

Browsers store Blob bytes outside the JavaScript heap. In Chromium, Blob data is managed by a separate blob registry in the browser process, which can spill large Blobs to disk when memory is tight; your JavaScript `Blob` object is a small handle to that data. This is why a Blob's size does not show up in the JS heap the way a string's does, and why it can be passed to a worker with `postMessage` without copying the bytes: the receiving side gets another handle to the same immutable data. Immutability makes this sharing safe — no side can change bytes the other is reading.

A File from an `<input>` is a handle to a disk file plus the metadata captured when it was chosen. Slicing either kind produces a handle to a sub-range. Reading (`text()`, `arrayBuffer()`, `FileReader`, `stream()`) is the moment bytes are actually pulled into JavaScript memory, which is why it is asynchronous.

```mermaid title="Where Blob data lives and how it is used"
flowchart LR
  A["new Blob(parts)"] --> S[("Blob data store")]
  B["input.files[0]"] --> D[("File on disk")]
  S --> H["Blob handle in JS"]
  D --> H
  H -->|"text() / arrayBuffer() / stream()"| M["Bytes in JS memory"]
  H -->|"URL.createObjectURL"| U["blob: URL entry"]
  U --> E["img, a, video, Worker, fetch"]
  H -->|"fetch body / postMessage"| N["Network or another thread"]
```

## In real systems

- **Image upload with preview**: an avatar form shows the chosen file with an object URL, resizes it on a canvas, gets a new Blob from `canvas.toBlob`, and uploads that ([[b3-blob-upload]]).
- **Client-side exports**: dashboards build CSV or JSON with the Blob constructor and download it with an object URL and an anchor ([[b3-blob-download]]).
- **Offline apps** keep user files as Blobs in IndexedDB and create object URLs from them when displaying.
- **Inline workers**: a library ships its worker code as a string, wraps it in a Blob with type `text/javascript`, and starts `new Worker(URL.createObjectURL(blob))` so no separate file is needed. Strict CSP setups must allow `worker-src blob:` for this.
- **Media capture**: `MediaRecorder` emits Blob chunks; the app combines them with `new Blob(chunks, { type: recorder.mimeType })`.

## Trade-offs and alternatives

| Representation | Good for | Costs |
|---|---|---|
| Blob / File | Passing binary data between APIs, uploading, storing | Asynchronous to read; cannot be modified |
| `ArrayBuffer` / `Uint8Array` | Inspecting and changing individual bytes | Lives in the JS heap; whole thing in memory |
| String | Text processing | Only for text; binary data in a string gets corrupted |
| Data URL | Storing or sending data as text | ~33% larger; full copy in the heap |
| Object URL | Feeding a Blob to anything that takes a URL | Must be revoked; valid only in this document |

The usual flow is to keep data as a Blob for as long as possible, read it into an `ArrayBuffer` only when your code must look at bytes, and create a new Blob from the result if it must go back out.

## Common mistakes

**Passing an object to the constructor.** `new Blob([{ a: 1 }])` contains the 15 characters `[object Object]`. Use `new Blob([JSON.stringify(data)], { type: 'application/json' })`.

**Forgetting the array.** `new Blob('text')` throws a `TypeError` in browsers because the first argument must be a sequence; a string is not accepted as the parts list. Write `new Blob(['text'])`.

**Trusting `file.type` or `file.name`.** Both come from the user's file system. Validate content on the server, and never insert a file name into HTML without escaping it ([[b3-xss]]).

**Never revoking object URLs.** Each one pins its Blob in memory until the page unloads. Revoke after use.

**Expecting a slice to keep its type or name.** A slice is a plain Blob with an empty type unless you pass one.

**Reusing a busy FileReader.** Starting a second read while the first is in progress throws `InvalidStateError`. Use one reader per read, or the promise methods.

## Interview perspective

**"What is the difference between a Blob and an ArrayBuffer?"** A strong answer: an `ArrayBuffer` is a mutable block of memory in the JavaScript heap that you can read and write synchronously through typed arrays. A Blob is an immutable handle to bytes that the browser may keep outside the heap or on disk, which you read asynchronously; it carries a media type and is what file, network and media APIs exchange. You convert with `blob.arrayBuffer()` and `new Blob([buffer])`.

**"How would you show a preview of an image the user selected?"** `URL.createObjectURL(file)`, assign it to an `<img>`, revoke it on `load`. Mention why it beats `readAsDataURL` (no read, no base64 copy) and the leak if you never revoke.

**Follow-up: "Is `file.type` safe to use to restrict uploads?"** No — it is derived from the extension. Use it for UX, and validate the bytes on the server.

```quiz
Q: What does `new Blob(['é', new Uint8Array([1, 2])]).size` evaluate to?
- [ ] 3, because 'é' is one character
- [x] 4, because 'é' is encoded as two UTF-8 bytes
- [ ] 2, because only the typed array contributes bytes
- [ ] It throws, because parts must all be the same kind
> String parts are UTF-8 encoded, and 'é' (U+00E9) needs two bytes, so the total is 2 + 2. Counting
> characters gives 3, which is the tempting wrong answer; Blob sizes are always in bytes.
```

```quiz
Q: A gallery sets `img.src = URL.createObjectURL(blob)` for 500 thumbnails and never calls `revokeObjectURL`. What happens?
- [ ] Nothing; the Blobs are collected when the img elements are removed
- [ ] The images break after a few seconds
- [x] Every Blob stays in memory until the page unloads, because the blob URL store references it
- [ ] The browser throws after too many URLs are created
> The blob URL store holds a strong reference to each Blob so that the URL keeps working. The
> browser cannot know you will never load the URL again, so it cannot free the data. Revoking
> after the image has loaded fixes it, and does not blank the image.
```

```quiz
Q: Which statement about File objects from `<input type="file">` is correct?
- [ ] `file.type` is determined by inspecting the file's bytes
- [ ] `file.name` includes the full path on the user's disk
- [x] A File is a Blob, so `file.slice()` and `file.text()` work on it
- [ ] Choosing a file immediately reads it into memory
> File extends Blob, so all Blob methods apply. The type is guessed from the extension, the name
> excludes the directory path for privacy, and the bytes are read only when you ask for them.
```

## Practice

1. Write a function `toJSONFile(data, name)` that returns a `File` containing pretty-printed JSON with the right type. Check its `size` for a value that contains non-ASCII characters and explain the number.
2. Build a page with a file input that accepts images, shows a preview of each chosen file, and revokes every URL at the right time. Verify in DevTools' Memory panel that repeatedly choosing files does not grow memory without bound.
3. Read the first 8 bytes of a chosen file with `slice` and `arrayBuffer`, and report whether it starts with the PNG signature `137 80 78 71 13 10 26 10`, regardless of its name.
4. Rewrite a callback-based `FileReader.readAsText` snippet as an `async` function, including error handling.

## Quick revision {#quick-revision}

- **Blob**: immutable bytes plus a lowercase media `type`; `size` is in bytes. **File** extends Blob with `name` and `lastModified`.
- `new Blob(parts, { type, endings })`: strings become UTF-8, buffers and Blobs are copied as bytes, anything else is stringified. Source arrays can change afterwards without affecting the Blob.
- `slice(start, end, type)` returns a new Blob over a byte range, cheaply; type defaults to `''`; slicing a File gives a Blob.
- Read with `text()` (UTF-8), `arrayBuffer()`, `bytes()` (newer), `stream()`; all asynchronous.
- Files come from `input.files`, `dataTransfer.files`, `clipboardData.files`. `type` is guessed from the extension; `name` has no path.
- **FileReader**: one read per reader; events `loadstart → progress → load/error/abort → loadend`; results never synchronous; `readAsDataURL` is its unique feature.
- **Object URL**: `blob:<origin>/<uuid>`; no copy; must be revoked or the Blob leaks until unload; same-origin, document-lifetime only; CSP must allow `blob:`.

## Key takeaways {#key-takeaways}

- A Blob is the browser's common currency for binary data: immutable, typed, and read asynchronously.
- Blob sizes are bytes, and strings are UTF-8 encoded, so character counts and byte counts differ.
- File adds a name and timestamp, both from the user's machine and both untrusted.
- Prefer the promise methods for reading; use FileReader mainly for data URLs or legacy code.
- Use object URLs to hand Blobs to anything that takes a URL, and always revoke them once used.
