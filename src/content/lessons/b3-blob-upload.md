---
summary: fetch can send a Blob or File as a request body, either raw or inside a multipart FormData. You will learn what each form puts on the wire and which headers it sets, how to report upload progress, and how to upload large files in resumable chunks or directly to object storage.
difficulty: intermediate
minutes: 40
objectives:
  - Upload a Blob or File with fetch as a raw body and as multipart FormData, and explain the difference on the wire
  - Predict the Content-Type header fetch sets for each kind of body and avoid overriding the multipart boundary
  - Implement upload progress with XMLHttpRequest and explain why fetch cannot report it
  - Design a chunked, resumable upload using Blob.slice and choose between server and direct-to-storage uploads
---

## Introduction

Uploading is the reverse of [[b3-blob-download]]: the user has a file (a profile photo, a spreadsheet, a video), or your page has generated one (a resized image, a recording), and it needs to reach a server. Because `fetch` accepts a Blob as a request body, the basic upload is one line. The details — what the server actually receives, which headers are sent, how to show progress, what to do when a 2 GB upload fails at 95% — are where real implementations differ, and those details are what this lesson covers.

## Before you start

- **Blob and File** — what they are, how `slice` works, and where File objects come from. See [[b3-blob-file]], [[b3-blob-constructor]] and [[b3-file-object]].
- **fetch basics** — request options, checking `response.ok`. See [[b3-fetch]] and [[b3-fetch-error-handling]].
- **FormData** — the object that models an HTML form's fields. See [[b3-formdata-fetch]].

## Two ways to send a file

There are two common shapes for a file upload, and the server must be written for the one you choose.

A **raw body** sends the file's bytes as the entire request body. The request is just the file; any metadata (its name, which album it belongs to) has to travel elsewhere — in the URL, in query parameters, or in custom headers. This is what object stores such as Amazon S3 expect for a `PUT`, and it is the simplest thing for a server to read.

A **multipart body** (`multipart/form-data`) packs several named **parts** into one body, separated by a random **boundary** string. Each part has its own small headers, so one request can carry a text field `title`, the file `photo` with its file name and type, and more. This is what an HTML `<form enctype="multipart/form-data">` sends, and what most web frameworks' "file upload" helpers parse.

### Raw body

```js title="upload-raw.js"
async function uploadRaw(file) {
  const res = await fetch(`/api/files/${encodeURIComponent(file.name)}`, {
    method: 'PUT',
    body: file,                       // the File's bytes are the whole body
  });
  if (!res.ok) throw new Error(`Upload failed: ${res.status}`);
  return res.json();
}
```

When the body is a Blob, fetch sets `Content-Type` from the Blob's `type`, and `Content-Length` from its size. You can see the header logic without a network, because a `Request` object computes its headers the same way:

```js title="raw-headers.js"
const json = new Blob(['{"name":"Ada"}'], { type: 'application/json' });
const req = new Request('https://api.example.com/upload', { method: 'PUT', body: json });
console.log(req.headers.get('content-type'));

const untyped = new Request('https://api.example.com/upload', {
  method: 'PUT',
  body: new Blob(['raw bytes']),
});
console.log(untyped.headers.get('content-type'));

const explicit = new Request('https://api.example.com/upload', {
  method: 'PUT',
  body: json,
  headers: { 'Content-Type': 'application/octet-stream' },
});
console.log(explicit.headers.get('content-type'));
```

```output
application/json
null
application/octet-stream
```

A Blob with an empty type produces no `Content-Type` header at all, and an explicit header wins over the Blob's type. Remember that a user file's `type` is guessed from its extension and may be empty, so set the header yourself when the server depends on it.

### Multipart FormData

```js title="formdata-upload.js"
const form = new FormData();
form.append('title', 'Holiday');
form.append('photo', new Blob(['PNGDATA'], { type: 'image/png' }), 'beach.png');

const req = new Request('https://api.example.com/photos', { method: 'POST', body: form });
const type = req.headers.get('content-type');
console.log(type.split(';')[0], type.includes('boundary='));

const body = await req.text();
const partHeaders = body.split('\r\n').filter((l) => l.startsWith('Content-'));
console.log(partHeaders);
console.log(form.get('photo') instanceof File, form.get('photo').name);
```

```output
multipart/form-data true
[
  'Content-Disposition: form-data; name="title"',
  'Content-Disposition: form-data; name="photo"; filename="beach.png"',
  'Content-Type: image/png'
]
true beach.png
```

The third argument to `append` is the file name the server will see. When you append a plain Blob, `FormData` wraps it in a File with that name (or `"blob"` if you omit it), which is why `form.get('photo')` is a File. When you append a File from an input, its own name is used unless you pass another. Each part carries its own `Content-Type`, taken from the Blob's type.

> [!MISTAKE] Setting Content-Type for FormData by hand
> `headers: { 'Content-Type': 'multipart/form-data' }` removes the `boundary=` parameter that fetch would have generated, and the server can no longer find where parts begin. Leave the header out when the body is a FormData; fetch writes the correct one.

### Which to choose

| | Raw Blob body | Multipart FormData |
|---|---|---|
| Extra fields in the same request | No (use URL or headers) | Yes |
| File name sent | Only if you send it yourself | Yes, in the part header |
| Server parsing | Read the body stream | Needs a multipart parser |
| Typical receiver | Object storage, binary APIs | Web framework form handlers |
| Overhead | None | Small (part headers and boundaries) |

## Progress: why fetch cannot tell you

Users expect a progress bar for anything larger than a few megabytes. `fetch` has no upload progress events: its promise resolves when the response headers arrive, which is after the whole body has been sent, and there is no standard hook for "bytes sent so far". (Download progress is possible by reading `response.body` as a stream; see [[b3-fetch-streaming]].)

The established solution is the older **XMLHttpRequest**, whose `upload` object fires `progress` events while the body is sent ([[b3-fetch-vs-xhr]]):

```js title="xhr-progress.js"
function uploadWithProgress(url, file, onProgress) {
  return new Promise((resolve, reject) => {
    const xhr = new XMLHttpRequest();
    xhr.open('PUT', url);
    xhr.upload.addEventListener('progress', (e) => {
      if (e.lengthComputable) onProgress(e.loaded / e.total);
    });
    xhr.addEventListener('load', () =>
      xhr.status >= 200 && xhr.status < 300
        ? resolve(xhr.response)
        : reject(new Error(`Upload failed: ${xhr.status}`)));
    xhr.addEventListener('error', () => reject(new Error('Network error')));
    xhr.addEventListener('abort', () => reject(new DOMException('Aborted', 'AbortError')));
    xhr.send(file);
  });
}
```

This is browser-only code and was not run here. `e.loaded` counts bytes handed to the network stack, so the bar can reach 100% slightly before the server has finished processing; show a "processing" state between the last progress event and `load`. Registering an `upload` listener also makes a cross-origin request non-simple, which triggers a CORS preflight ([[b3-cors]]).

Chromium-based browsers (since version 105) can also send a `ReadableStream` as a fetch body with the option `duplex: 'half'`, and you could count bytes as you feed the stream. This requires HTTP/2 or later to the server and is not supported in Firefox or Safari at the time of writing, so it is not yet a portable progress solution.

## Large files: chunked and resumable uploads

A single request for a multi-gigabyte file has two problems. If the connection drops at 95%, the whole upload starts again. And many servers, proxies and load balancers cap request size (often at 1–100 MB) or time.

The fix is to **split the file into chunks** with `Blob.slice` and upload each in its own request. Slicing is cheap — it creates a reference to a byte range without reading anything — so even a huge file can be chunked instantly:

```js title="chunks.js"
function* chunks(file, size) {
  for (let start = 0, index = 0; start < file.size; start += size, index++) {
    yield { index, start, blob: file.slice(start, start + size) };
  }
}

const file = new File(['x'.repeat(12_500_000)], 'video.mp4', { type: 'video/mp4' });
const CHUNK = 5 * 1024 * 1024;                       // 5 MiB
for (const { index, start, blob } of chunks(file, CHUNK)) {
  const end = start + blob.size - 1;
  console.log(index, `bytes ${start}-${end}/${file.size}`);
}
```

```output
0 bytes 0-5242879/12500000
1 bytes 5242880-10485759/12500000
2 bytes 10485760-12499999/12500000
```

The last chunk is smaller because `slice` clamps the end to the file size. A **resumable** protocol adds a little state on top:

1. The client asks the server to start an upload session and gets an id back.
2. It sends each chunk with its index or byte range (for example in a `Content-Range` header like the strings above).
3. The server records which chunks have arrived.
4. After a failure or a page reload, the client asks which chunks the server has and sends only the missing ones.
5. A final request tells the server to assemble the file.

You do not usually invent this protocol. Amazon S3's multipart upload (parts of at least 5 MiB except the last), Google Cloud Storage resumable uploads, and the open **tus** protocol all follow this shape, and client libraries exist for each. Chunking also lets you upload a few chunks in parallel and retry individual chunks, and per-chunk completion gives you coarse progress even with plain `fetch`.

## Direct-to-storage uploads

Sending large files through your application server costs bandwidth and ties up a worker for the whole upload. A common architecture lets the browser upload **directly to object storage**:

```mermaid title="Direct upload with a presigned URL"
sequenceDiagram
  participant B as Browser
  participant API as App server
  participant S as Object storage
  B->>API: POST /uploads (name, size, type)
  API->>API: check user, quota, type
  API-->>B: presigned PUT URL (expires in minutes)
  B->>S: PUT file bytes to presigned URL
  S-->>B: 200 OK
  B->>API: POST /uploads/:id/complete
```

The app server keeps control — it decides who may upload what and signs a URL valid for one object and a short time — but never handles the bytes. The storage bucket must have a CORS rule allowing your origin to `PUT`. The final "complete" call lets the server verify the object (size, real content type) before using it.

## In real systems

- **Avatar uploads** resize the image in a canvas first, then upload the smaller Blob from `canvas.toBlob`, cutting upload time on mobile networks.
- **Document and video platforms** use resumable chunked uploads so that a dropped connection costs one chunk, not the whole file.
- **Servers re-validate everything**: the declared type and file name are client claims, so the server checks the content, enforces size limits, and generates its own storage key instead of trusting the name.
- **Cancellation**: pass an `AbortController` signal to each chunk's fetch so a "Cancel" button stops the upload ([[b3-abort-controller]]).

## Common mistakes

**Hand-written multipart Content-Type.** Drops the boundary; the server cannot parse the body. Omit the header for FormData.

**Sending `JSON.stringify(file)`.** A File serialises to `{}`. Send the File itself, or FormData.

**Relying on `file.type` for the header.** It may be empty or wrong. Set `Content-Type` explicitly for raw uploads when the server cares, and validate on the server either way.

**Reading the file before uploading.** `await file.arrayBuffer()` then sending the buffer loads the whole file into memory for nothing. Pass the File or a slice directly; the browser reads it as it sends.

**Expecting fetch to report upload progress.** It cannot, portably. Use XMLHttpRequest, or per-chunk progress.

## Interview perspective

**"How would you upload a 5 GB video from the browser?"** Do not send it in one request. Slice it into chunks, upload them (some in parallel) to a resumable endpoint or straight to object storage via presigned URLs, retry failed chunks, track completed chunks so a reload can resume, and show progress per chunk or with XHR. The server validates the result and enforces limits.

**"What is the difference between sending a File as the body and sending FormData?"** Raw body: the request body is exactly the file, Content-Type from the Blob, no name unless you add it. FormData: a multipart body with a boundary, each part with its own name, file name and type; fetch generates the header.

```quiz
Q: You upload FormData with `headers: { 'Content-Type': 'multipart/form-data' }` and the server reports it cannot parse the body. Why?
- [ ] FormData must be sent with PUT, not POST
- [x] The manual header has no boundary parameter, so the server cannot find the parts
- [ ] Files inside FormData must be base64 encoded
- [ ] fetch does not support FormData bodies
> When you leave the header out, fetch generates `multipart/form-data; boundary=…` matching the
> boundary it used in the body. A hand-written header replaces it without the boundary, so the
> parser has no delimiter to split on.
```

```quiz
Q: Why is `file.slice(start, end)` suitable for chunking a multi-gigabyte file?
- [ ] It compresses each chunk before upload
- [ ] It reads the chunk into memory immediately so uploads are faster
- [x] It returns a Blob referring to a byte range without reading or copying the data
- [ ] It automatically sends the chunk to the server
> Slicing creates a new Blob that points at part of the original data. Bytes are read only when
> the chunk is actually sent, so creating all the chunks up front costs almost nothing.
```

## Practice

1. Write `uploadAvatar(file)` that rejects files over 5 MB in the browser (for UX), sends FormData with the file and a `userId` field, and handles non-OK responses.
2. Add a progress bar to it using XMLHttpRequest, including a "processing" state after the bytes are sent.
3. Implement a chunked uploader that sends 5 MiB slices sequentially with a `Content-Range` header, retries a failed chunk up to three times, and can be cancelled with an AbortController.
4. Sketch the server-side checks for a presigned-URL upload flow: what must be verified before signing, and what after completion.

## Quick revision {#quick-revision}

- `fetch(url, { method, body: blobOrFile })` sends raw bytes; `Content-Type` comes from `blob.type` (absent if empty); explicit header wins.
- `FormData` body is `multipart/form-data` with a generated boundary; never set that header yourself.
- `form.append(name, blob, filename)`: Blobs become Files named `filename` (default `"blob"`).
- fetch has no portable upload progress; use `xhr.upload.onprogress` or per-chunk progress. Streaming request bodies need `duplex: 'half'`, Chromium-only, HTTP/2+.
- Large files: `slice` into chunks, upload with ranges, retry and resume missing chunks (S3 multipart, GCS resumable, tus).
- Direct-to-storage: server authorises and signs a short-lived URL; browser PUTs bytes; storage needs CORS; server verifies on completion.
- Never trust client file name, type or size; validate on the server.

## Key takeaways {#key-takeaways}

- A Blob or File can be a fetch body directly; the browser reads it while sending, so do not read it first.
- Choose raw bodies for storage-style APIs and FormData when the file travels with other fields.
- Let fetch set the multipart Content-Type, because it alone knows the boundary.
- Progress needs XMLHttpRequest or chunking; reliability for large files needs resumable chunked uploads.
- Uploading straight to object storage keeps big transfers off your application servers.
