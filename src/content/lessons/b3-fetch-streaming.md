---
summary: A fetch response body is a stream of bytes that you can process while it is still downloading. You will learn to read response.body chunk by chunk, decode text and line-based formats safely, show download progress, cancel early, and know when streaming is worth the extra code.
difficulty: advanced
minutes: 45
objectives:
  - Explain how response.body exposes a download as a ReadableStream of Uint8Array chunks
  - Read a stream with a reader loop, and with for await where supported
  - Decode text and newline-delimited JSON correctly when characters and records are split across chunks
  - Implement download progress and early cancellation, and explain their limits
  - Choose between streaming, the body methods, and Server-Sent Events for a given feature
---

## Introduction

`await response.json()` waits for the **whole** body before you see any of it. For a 2 KB API reply that is fine. It is not fine when the response is a 500 MB file and you want a progress bar, when it is a log that grows for minutes, when it is an AI model producing an answer token by token, or when the server sends thousands of records and the first ones could be on screen long before the last ones arrive.

All of those need **streaming**: handling the body piece by piece as it arrives. `fetch` supports this directly, because the body is not a finished value but a **`ReadableStream`** that the network fills while your code reads from it. The body methods you already know (`json()`, `text()`) are conveniences that read this stream to the end for you.

This lesson shows how to read the stream yourself, how to turn raw byte chunks into text and records without corrupting them, and how to build progress and cancellation on top. The core object, the [[b3-readablestream-body|ReadableStream response body]], gets its own section.

## Before you start

- **fetch and the Response object**, including why a body can be read once. See [[b3-fetch]].
- **Async iteration and `async`/`await` loops.** See [[b1-async-iterators]] and [[b1-async-await]].
- **Cancellation with `AbortController`.** See [[b3-abort-controller]].
- **Bytes versus text**: a `Uint8Array` holds raw bytes, and UTF-8 encodes some characters in several bytes. The lesson explains what you need.

## The intuition

Picture water arriving through a pipe into a bucket. `response.json()` waits until the bucket is full, then hands you the bucket. Streaming puts a cup under the tap: you take each cupful as it comes and do something with it immediately.

Two consequences follow. The cups are whatever size the pipe delivers; they do not line up with anything meaningful in your data. A cup may end halfway through a word, or even halfway through one character. And if you stop taking cups, the pipe backs up: the server slows down instead of flooding your memory. The first consequence is why streaming code needs buffering; the second, called **backpressure**, is why streaming can handle data bigger than memory.

## ReadableStream Response Body {#b3-readablestream-body}

`response.body` is a **`ReadableStream`** — a standard object (WHATWG Streams Standard) representing a source of data that arrives over time. For fetch responses its chunks are **`Uint8Array`** values: raw bytes, already decompressed if the server used gzip or Brotli. It is `null` for responses that have no body, such as `204 No Content` or a `HEAD` request.

To read it, you **lock** the stream to a **reader** with `getReader()` and call `reader.read()` repeatedly. Each call returns a promise of `{ value, done }`: `value` is the next chunk, and `done` becomes `true` once the stream has ended.

```js title="read-loop.js"
async function main() {
  // A Response built from a stream stands in for a slow network body.
  const bytes = new TextEncoder().encode('héllo');
  const stream = new ReadableStream({
    start(controller) {
      controller.enqueue(bytes.slice(0, 2));   // the pipe delivers two chunks
      controller.enqueue(bytes.slice(2));
      controller.close();
    },
  });
  const response = new Response(stream);

  const reader = response.body.getReader();
  let received = 0;
  while (true) {
    const { value, done } = await reader.read();
    if (done) break;
    received += value.length;
    console.log(value.constructor.name, value.length, 'bytes, total', received);
  }
  console.log('bodyUsed:', response.bodyUsed);
}
main();
```

```output
Uint8Array 2 bytes, total 2
Uint8Array 4 bytes, total 6
bodyUsed: true
```

`'héllo'` is 5 characters but 6 bytes, because `é` takes two bytes in UTF-8. The first chunk ends in the middle of `é`. Real network chunk boundaries are just as arbitrary: they depend on packet sizes and buffering, not on your data.

The **lock** is what enforces the one-reader rule. While a reader holds the stream, `response.body.locked` is `true`, and `response.text()` or a second `getReader()` throws a `TypeError`. `reader.releaseLock()` gives the stream back, so other code can continue from wherever you stopped. Once any data has been read, `bodyUsed` is `true` and the convenience methods are unavailable.

Most current environments also let you iterate a stream with `for await`, which hides the reader and releases it automatically, including when you `break` out of the loop:

```js title="for-await.js"
async function main() {
  const response = new Response('streamed text');
  for await (const chunk of response.body) {
    console.log(chunk.length, new TextDecoder().decode(chunk));
  }
}
main();
```

```output
13 streamed text
```

Async iteration of `ReadableStream` is supported in Node, Firefox and Chromium-based browsers (Chrome 124 and later); check Safari support before relying on it, and fall back to the `getReader()` loop, which works everywhere.

Streams can also be **piped** through **transform streams**, objects that take chunks in and push different chunks out. `body.pipeThrough(new TextDecoderStream())` turns byte chunks into string chunks, handling split characters for you; `pipeThrough(new DecompressionStream('gzip'))` decompresses data that the server sent compressed without a `Content-Encoding` header. `body.tee()` splits one stream into two independent branches, which is what `response.clone()` does internally.

**Cancelling** a stream tells the source you want no more data. For a fetch body, `reader.cancel()` (or aborting the request's signal) stops the download and closes the connection's use for this response. The next example shows the source being told:

```js title="cancel.js"
async function main() {
  let pulls = 0;
  const source = new ReadableStream({
    pull(controller) {                     // called when the reader wants more
      pulls++;
      controller.enqueue(new TextEncoder().encode(`chunk${pulls};`));
      if (pulls === 100) controller.close();
    },
    cancel(reason) {
      console.log('source cancelled:', reason);
    },
  }, { highWaterMark: 1 });

  const reader = new Response(source).body.getReader();
  const first = await reader.read();
  console.log(new TextDecoder().decode(first.value));
  await reader.cancel('user closed the panel');
  const after = await reader.read();
  console.log(after.done, pulls < 100);
}
main();
```

```output
chunk1;
source cancelled: user closed the panel
true true
```

The source produced only a few of its 100 chunks. That is **backpressure** at work: `pull` runs only when the stream's small internal queue (its `highWaterMark`) has room, so a reader that stops reading stops production. For a network body the "source" is the socket: when your queue is full, the browser stops reading from the socket, TCP flow control tells the server to pause, and memory use stays bounded however large the download is.

## Decoding text across chunk boundaries

Because chunks split characters, decoding each chunk on its own corrupts any character that straddles a boundary. The euro sign is three bytes in UTF-8:

```js title="split-char.js"
const bytes = new TextEncoder().encode('€');
console.log(bytes.length);

const naive = new TextDecoder();
console.log(JSON.stringify(naive.decode(bytes.slice(0, 1)) + naive.decode(bytes.slice(1))));

const streaming = new TextDecoder();
const text = streaming.decode(bytes.slice(0, 1), { stream: true })
  + streaming.decode(bytes.slice(1), { stream: true })
  + streaming.decode();                    // flush anything still held back
console.log(JSON.stringify(text));
```

```output
3
"���"
"€"
```

With `{ stream: true }` the decoder keeps an incomplete byte sequence and waits for the rest instead of emitting replacement characters (`�`). The final `decode()` with no arguments flushes it. `TextDecoderStream` does the same inside a pipe.

## Parsing records as they arrive

Splitting characters is half the problem; records split too. A common streaming format is **NDJSON** (newline-delimited JSON): one JSON value per line. The reader must buffer text until it has a complete line:

```js title="ndjson.js"
async function* readLines(body) {
  const reader = body.pipeThrough(new TextDecoderStream()).getReader();
  let buffered = '';
  while (true) {
    const { value, done } = await reader.read();
    if (done) break;
    buffered += value;
    const lines = buffered.split('\n');
    buffered = lines.pop();            // last piece may be an incomplete line
    for (const line of lines) if (line.trim()) yield line;
  }
  if (buffered.trim()) yield buffered;  // final line without a trailing newline
}

async function main() {
  const encoder = new TextEncoder();
  const pieces = ['{"n":1}\n{"n":', '2}\n{"n":3}'];   // record 2 is split
  const body = new ReadableStream({
    start(c) {
      for (const p of pieces) c.enqueue(encoder.encode(p));
      c.close();
    },
  });
  for await (const line of readLines(new Response(body).body)) {
    console.log('record', JSON.parse(line));
  }
}
main();
```

```output
record { n: 1 }
record { n: 2 }
record { n: 3 }
```

`readLines` is an **async generator**: it yields each complete line as soon as it is available, so the caller can render record 1 before record 3 exists. The key line is `buffered = lines.pop()`: whatever follows the last newline is kept for the next chunk rather than parsed half-finished. The same structure parses Server-Sent Events (records separated by a blank line) when you need to send them with `POST` or custom headers, which the built-in `EventSource` cannot do. That is how most AI chat interfaces receive streamed tokens.

## Download progress

Progress needs two numbers: bytes received and bytes expected. The second comes from the `Content-Length` header, if the server sent one.

```js
async function downloadWithProgress(url, onProgress) {
  const response = await fetch(url);
  if (!response.ok) throw new Error(`HTTP ${response.status}`);
  const total = Number(response.headers.get('Content-Length')) || 0;

  const chunks = [];
  let received = 0;
  for await (const chunk of response.body) {
    chunks.push(chunk);
    received += chunk.length;
    onProgress(received, total);           // total is 0 when unknown
  }
  return new Blob(chunks, { type: response.headers.get('Content-Type') ?? '' });
}
```

This browser fragment needs a real URL, so it is not run here. Three limits apply. When the server streams without a length (chunked transfer encoding), `total` is unknown; show bytes received or an indeterminate spinner. When the response is compressed, `Content-Length` is the compressed size while the chunks are decompressed bytes, so `received` can exceed `total`; clamp the percentage or have the server send an uncompressed length in a custom header. And cross-origin, `Content-Length` is readable because it is a CORS-safelisted response header, but custom headers need `Access-Control-Expose-Headers`.

Collecting chunks into a `Blob` keeps them out of the JavaScript heap in most browsers. For files too large for memory, the File System Access API (Chromium only) lets you pipe the body straight to a file with `response.body.pipeTo(writable)`.

## Streaming request bodies

Streams can go the other way: `fetch(url, { method: 'POST', body: readableStream, duplex: 'half' })` uploads data as it is produced. The `duplex: 'half'` option is required and states that the response will not be read until the request has been sent. As of 2025 this works in Chromium-based browsers (since Chrome 105) and in Node, requires HTTP/2 or later in Chrome, and is not supported in Firefox or Safari, so it is not yet a general-purpose tool. Upload progress is better served by `XMLHttpRequest` (see [[b3-fetch-vs-xhr]]).

## How it works internally

```mermaid title="Bytes flowing from the server into your code"
flowchart LR
    S["Server"] -->|TCP or QUIC packets| N["Browser network service"]
    N -->|decompress| Q["Stream internal queue"]
    Q -->|"reader.read()"| R["Your loop"]
    R -.->|"slow reader: queue fills"| Q
    Q -.->|"stop reading socket"| N
    N -.->|"flow control: pause"| S
```

The network layer runs outside your page's main thread. It decodes `Content-Encoding`, then enqueues chunks into the stream's internal queue. Each `reader.read()` resolves with the next queued chunk as a microtask. When the queue reaches its high-water mark, the browser stops pulling from the socket, and the transport's flow control throttles the server. Cancelling, aborting or garbage-collecting an unread body releases the connection. Note that your loop runs on the main thread: per-chunk work that is slow (parsing huge records, rendering on every chunk) can still cause jank, so batch DOM updates, for example once per animation frame.

## In real systems

Streaming appears in chat interfaces for large language models (a `POST` whose response is SSE or NDJSON, rendered token by token), log and build-output viewers, exporting large datasets as NDJSON or CSV, file downloads with progress bars, and React Server Components, whose payloads stream so the browser can render parts of a page before the server has finished. Service Workers use streams to combine a cached page header with a network body into one response.

Libraries help. The Vercel AI SDK and the OpenAI and Anthropic JavaScript SDKs wrap exactly the reader-loop-and-buffer pattern shown above. Remember to abort the request when the user leaves the view; otherwise the download continues in the background.

## Trade-offs and alternatives

Streaming gives faster time to first content, bounded memory and early cancellation. It costs code complexity (buffering, decoding, partial-record handling), harder error handling (a stream can fail halfway, after you have already shown half the data; the `read()` call rejects with a `TypeError`), and the main thread still pays per chunk. For small responses use `json()`. For a server pushing events over a long-lived GET that needs automatic reconnection, `EventSource` ([[b3-sse]]) is simpler. For two-way, low-latency messaging use WebSockets ([[b3-websockets]]).

## Common mistakes

**Decoding each chunk separately.** `new TextDecoder().decode(chunk)` per chunk breaks multi-byte characters at boundaries. Use one decoder with `{ stream: true }`, or `TextDecoderStream`.

**Parsing each chunk as JSON.** Chunks are not records. Buffer until a delimiter, then parse.

**Forgetting the last record.** If the stream does not end with a newline, the final record is still in the buffer when `done` arrives. Flush it.

**Mixing a reader with body methods.** After `getReader()`, `response.json()` throws. Pick one way to read.

**Trusting `Content-Length` for progress.** It may be absent or be the compressed size.

**Not cancelling.** Leaving a component without aborting keeps the download running and the reader loop alive.

## Interview perspective

**"How would you show tokens from an LLM API as they arrive?"** POST with fetch, read `response.body` through `TextDecoderStream`, buffer by line or blank line, parse each SSE `data:` record, append to state in batches, abort on unmount. Explain why `EventSource` does not fit (GET only, no request body or custom headers).

**"What is backpressure?"** The consumer's slowness propagates to the producer: the queue fills, the browser stops reading the socket, TCP pauses the server. It keeps memory bounded.

**"Why might a progress bar exceed 100%?"** Compression: `Content-Length` counts compressed bytes, chunks are decompressed.

## Practice

1. Write `readSSE(body)` as an async generator that yields the `data` field of each Server-Sent Event, where events are separated by a blank line and may span chunks.
2. Add a `maxBytes` limit to `downloadWithProgress` that cancels the reader and throws once exceeded.
3. Build a `ReadableStream` that emits a random split of a long multilingual string, and prove that your decoder reproduces it exactly.
4. Change `readLines` to stop cleanly when an `AbortSignal` fires, and make sure the reader is released.

```quiz
Q: Why must a streaming text reader use `decode(chunk, { stream: true })` rather than decoding each chunk independently?
- [ ] Without it, the decoder ignores the charset
- [x] A multi-byte character can be split across two chunks, and independent decoding turns its parts into replacement characters
- [ ] Chunks arrive out of order
- [ ] It makes decoding faster
> Chunk boundaries depend on the network, not on characters. Stream mode keeps incomplete byte sequences until the rest arrives. Chunks always arrive in order, so ordering is not the issue.
```

```quiz
Q: A reader has called `response.body.getReader()`. What does `response.json()` do now?
- [ ] Returns the remaining body as JSON
- [ ] Waits until the reader releases the lock
- [x] Rejects with a TypeError because the body is locked
- [ ] Returns the whole body, including chunks already read
> A locked stream has exactly one consumer. The body methods need to lock it themselves, so they fail while a reader holds it.
```

```quiz
Q: What happens on the network when your code stops calling `reader.read()` on a large download?
- [ ] The browser keeps downloading into memory until the body completes
- [x] The internal queue fills, the browser stops reading the socket, and flow control pauses the server
- [ ] The request is aborted automatically
- [ ] The browser switches to the HTTP cache
> This is backpressure. It is why streams can process data larger than memory. Nothing aborts the request; it is paused until you read again or cancel.
```

## Quick revision {#quick-revision}

- `response.body` is a `ReadableStream` of decompressed `Uint8Array` chunks, or `null` when there is no body.
- Read with `getReader()` and a `read()` loop (`{ value, done }`), or `for await` where supported.
- A reader locks the stream; body methods then throw. `releaseLock()`, `cancel()`, `tee()`, `pipeThrough()`, `pipeTo()`.
- Chunk boundaries are arbitrary: use `TextDecoder` with `{ stream: true }` or `TextDecoderStream`, and buffer until record delimiters (newline for NDJSON, blank line for SSE). Flush at the end.
- Progress = bytes received / `Content-Length`; length may be missing or compressed.
- Backpressure: slow reader → full queue → socket not read → server paused.
- Cancel with `reader.cancel()` or the request's `AbortSignal`.
- Request streaming needs `duplex: 'half'`; Chromium and Node only, HTTP/2+ in Chrome.

## Key takeaways {#key-takeaways}

- Every fetch body is already a stream; `json()` and `text()` just read it to the end for you.
- Streaming lets you act on the first bytes early, keep memory bounded, and stop early.
- Bytes, characters and records are three different units; correct streaming code converts between them with buffering.
- Progress and cancellation fall out of the reader loop, with known limits around `Content-Length`.
- Reach for streaming when responses are large, long-lived or incremental; otherwise the body methods are simpler.
