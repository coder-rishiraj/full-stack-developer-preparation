---
summary: blob.stream() turns any Blob or File into a ReadableStream of byte chunks, so you can process files far larger than memory a piece at a time. You will learn to read the stream, decode text and lines safely across chunk boundaries, pipe through compression, and decide when streaming is worth it.
difficulty: advanced
minutes: 35
objectives:
  - Read a Blob or File chunk by chunk with blob.stream() and a reader loop or for await
  - Decode text and split lines correctly when characters and lines cross chunk boundaries
  - Compose Blob streams with TransformStreams such as TextDecoderStream and CompressionStream
  - Compare stream(), slice() and the whole-file methods by memory use and choose between them
---

## Introduction

`blob.text()` and `blob.arrayBuffer()` from [[b3-blob-file]] load the entire content into JavaScript memory before you see any of it. For a 50 KB JSON file that is ideal. For a 3 GB server log the user dropped onto your log viewer, it means a 3 GB string — the tab will likely crash with an out-of-memory error long before the promise resolves.

**`blob.stream()`** solves this by exposing the Blob as a **ReadableStream**: a source that hands you the bytes in a sequence of smaller **chunks** (`Uint8Array`s) as you ask for them. You process each chunk — count it, search it, decode it, compress it — and let it go before asking for the next. Memory use stays roughly at one chunk plus whatever state you keep, however large the file is. You can also stop early: finding the first match in a huge file does not require reading the rest.

This is the same stream type that a fetch response body uses, so everything here connects to [[b3-fetch-streaming]] and [[b3-readablestream-body]].

## Before you start

- **Blob, File and slicing** — what a Blob is and how `slice` creates byte ranges. See [[b3-blob-file]].
- **Async iteration and promises** — `await` in loops and `for await…of`. See [[b1-async-await]].
- **Typed arrays** — chunks are `Uint8Array`s. See [[b2-typed-arrays]].

## The intuition

Reading a whole file with `text()` is like having a delivery truck tip an entire load of bricks into your living room before you can start building. Streaming is a conveyor belt: bricks arrive a few at a time, you place each one, and the belt only moves when you are ready for more. That last property is called **backpressure** — a slow consumer automatically slows the producer, so data does not pile up in memory.

The analogy has one gap: a conveyor belt delivers bricks whole, but a stream delivers bytes in arbitrary groups. A chunk boundary can fall in the middle of a line, a JSON object, or even a single multi-byte character. Much of the skill of streaming is handling those boundaries correctly.

## Reading a Blob stream

The lowest-level way to consume a stream is to get a **reader** and call `read()` in a loop. Each call resolves to `{ done, value }`: `value` is the next `Uint8Array` chunk, and `done` becomes `true` when the stream is finished.

```js title="read-loop.js"
const blob = new Blob(['a'.repeat(200_000)]);
const reader = blob.stream().getReader();

let bytes = 0;
while (true) {
  const { done, value } = await reader.read();
  if (done) break;
  bytes += value.byteLength;           // process the chunk, then let it go
}
console.log(`read ${bytes} of ${blob.size} bytes`);
```

```output
read 200000 of 200000 bytes
```

How large each chunk is depends on the implementation — browsers commonly use chunks of tens of kilobytes for files, while Node.js may deliver a small in-memory Blob in a single chunk — so never write code that assumes a particular chunk size or count.

ReadableStreams are also **async iterable** in modern runtimes (Node.js 18+, Firefox 110+, Chrome 124+; check Safari support for your target versions), so you can write `for await (const chunk of blob.stream())`. Where that is not supported, the reader loop above works everywhere streams do. Breaking out of a `for await` loop cancels the stream; with a reader, call `reader.cancel()` to stop early and release the underlying file.

## Decoding text across chunk boundaries

A UTF-8 character can be up to four bytes, and a chunk can end after any byte. If you decode each chunk independently with `new TextDecoder().decode(chunk)`, a character split between two chunks turns into replacement characters (`�`) on both sides. There are two correct options:

- Use one `TextDecoder` with `{ stream: true }`: `decoder.decode(chunk, { stream: true })` holds back an incomplete sequence and prepends it to the next call.
- Pipe the byte stream through a **`TextDecoderStream`**, a `TransformStream` that does exactly that and outputs strings.

Lines have the same problem one level up: a chunk can end in the middle of a line. The fix is a small buffer that keeps the unfinished tail of the previous chunk:

```js title="lines.js"
async function* lines(blob) {
  let buffer = '';
  for await (const text of blob.stream().pipeThrough(new TextDecoderStream())) {
    buffer += text;
    const parts = buffer.split('\n');
    buffer = parts.pop();             // last piece may be an incomplete line
    yield* parts;
  }
  if (buffer) yield buffer;           // file may not end with a newline
}

// A file whose bytes are split in the middle of the two-byte 'é'.
const bytes = new TextEncoder().encode('id,name\n1,Zoé\n2,Ada');
const file = new Blob([bytes.slice(0, 13), bytes.slice(13)]);
for await (const line of lines(file)) console.log(JSON.stringify(line));
```

```output
"id,name"
"1,Zoé"
"2,Ada"
```

Trace it. `TextDecoderStream` turns bytes into text, keeping any half character until the rest arrives, so `Zoé` comes out whole. Each piece of text is appended to `buffer` and split on newlines. Every complete line is yielded; the final element of the split is whatever follows the last newline — possibly a partial line — so it stays in the buffer for the next round. When the stream ends, anything left is the last line. Because `lines` is an async generator, the caller can `break` after the line it needs, and the stream is cancelled without reading the rest of the file. Windows files use `\r\n`; strip a trailing `\r` from each line if that matters.

This generator is the core of a CSV importer or a log viewer that works on files of any size. (Real CSV also allows newlines inside quoted fields, which needs a proper parser; the buffering idea is the same.)

## Piping through transforms

Streams compose. `stream.pipeThrough(transform)` returns a new readable stream of the transformed output, so you can build a pipeline without holding the whole file at any stage. Besides `TextDecoderStream`, the browser provides **`CompressionStream`** and **`DecompressionStream`** for `gzip`, `deflate` and `deflate-raw` (supported in all major browsers since 2023). To turn a stream back into a Blob, wrap it in a `Response` and call `.blob()`.

```js title="gzip-blob.js"
const text = 'hello world '.repeat(10_000);
const original = new Blob([text], { type: 'text/plain' });

const gzStream = original.stream().pipeThrough(new CompressionStream('gzip'));
const gzipped = await new Response(gzStream).blob();
console.log(original.size, gzipped.size < 1_000);

const restored = await new Response(
  gzipped.stream().pipeThrough(new DecompressionStream('gzip')),
).text();
console.log(restored === text);
```

```output
120000 true
true
```

Highly repetitive text compresses to well under a kilobyte. The `new Response(stream).blob()` step collects the result, so the compressed output is held in memory — but only the compressed size, and the browser may keep it outside the JavaScript heap. A practical use is compressing a large log or JSON export in the browser before uploading it ([[b3-blob-upload]]), cutting upload time on slow connections.

The other end of a pipeline can be a **WritableStream** via `pipeTo`. In Chromium-based browsers, `showSaveFilePicker()` returns a file handle whose `createWritable()` is a WritableStream, so `file.stream().pipeThrough(transform).pipeTo(writable)` processes a huge file into a new one with constant memory. Firefox and Safari do not offer that picker, so portable code collects into a Blob and downloads it ([[b3-blob-download]]).

## stream() versus slice()

Before `stream()` existed, the way to process big files piecewise was to `slice` them and read each slice with `arrayBuffer()` or `FileReader`. That still works and remains the right tool when **you** need control over the boundaries:

| Approach | Chunk boundaries | Typical use |
|---|---|---|
| `text()` / `arrayBuffer()` | None — everything at once | Small and medium files |
| `stream()` | Chosen by the browser | Sequential processing: parse, search, transform |
| `slice()` then read | Chosen by you, exact byte ranges | Chunked uploads, random access (read the end of a file first), parallel work in workers |

A combined pattern is common: slice for random access (for example, read the last 64 KB to find a ZIP file's central directory), and stream the slice if it is large.

## How it works internally

```mermaid title="A Blob streaming pipeline with backpressure"
flowchart LR
  F[("File on disk")] --> R["blob.stream() ReadableStream"]
  R -->|"Uint8Array chunks"| T["TextDecoderStream"]
  T -->|"strings"| C["Your code: split lines"]
  C -.->|"pulls next chunk only when ready"| R
```

A Blob stream is a **pull-based** source: the browser reads the next region of the file only when the stream's internal queue has room, which happens when the consumer reads. `pipeThrough` connects queues, so if your code awaits something slow (writing to IndexedDB, posting to a worker) between reads, the whole chain pauses and file reading stops. That is backpressure, and it is why streaming keeps memory flat. Reading also happens off the main thread in the browser's I/O machinery; your JavaScript runs only to handle each chunk, so between chunks the page stays responsive.

CPU-heavy work on each chunk still runs on the thread that consumes the stream. For heavy parsing, transfer the File to a Web Worker (Blobs are cheap to post) and stream it there ([[b3-web-workers]]).

## In real systems

- **CSV and log importers** stream a dropped file, parse line by line, and insert rows in batches, showing progress as `bytesRead / file.size`.
- **Client-side hashing**: tools that compute a checksum before upload must read in chunks. Note that `crypto.subtle.digest` accepts only a complete buffer, with no incremental API, so streaming hashes use a JavaScript or WebAssembly hashing library fed chunk by chunk.
- **Compression before upload** with `CompressionStream`, when the server accepts gzipped bodies.
- **Media and archive tools** (ZIP readers, video demuxers) mix `slice` for random access with streaming for long sequential regions.

## Trade-offs and alternatives

Streaming costs code: boundary handling, buffering, cancellation, error handling mid-stream. For files that comfortably fit in memory (a few megabytes), `text()` is simpler, and often faster because it avoids per-chunk overhead. Stream when the file size is unbounded or user-controlled, when you want to stop early, or when you want progress feedback while processing. A partial failure (for example, a `NotReadableError` because the user deleted the file mid-read) rejects the pending `read()`, so wrap pipelines in `try`/`catch` and decide what to do with the work already done.

## Common mistakes

**Decoding each chunk separately.** Creates `�` where a character straddles a boundary. Use `TextDecoderStream` or one decoder with `{ stream: true }`.

**Splitting chunks on newlines without a carry-over buffer.** Lines at chunk edges get cut in two. Keep the last partial line.

**Collecting every chunk into an array.** `chunks.push(value)` for the whole file recreates the memory problem streaming was meant to avoid. Process and discard.

**Assuming a chunk size.** Chunk sizes vary by browser and source. If you need fixed-size pieces, use `slice`.

**Forgetting to cancel.** Stopping a reader loop with `return` without `reader.cancel()` keeps the stream locked; prefer `for await` with `break`, which cancels automatically.

## Interview perspective

**"How would you let users search a 2 GB log file in the browser?"** Stream it with `file.stream().pipeThrough(new TextDecoderStream())`, split lines with a carry-over buffer, test each line, and stop early if only the first match is needed. Run it in a worker so the UI stays responsive, and report progress from bytes consumed. Mention why `text()` fails (memory) and why per-chunk decoding is wrong (split characters).

**Follow-up: "What is backpressure?"** The consumer's pace controls the producer: the stream reads more from the file only when its queue has room, so memory stays bounded even when processing is slower than reading.

```quiz
Q: A log viewer decodes each chunk of `file.stream()` with `new TextDecoder().decode(chunk)` and occasionally shows `�` in names like `Zoé`. What is the cause?
- [ ] The file is not UTF-8
- [x] A multi-byte character was split across two chunks and each half was decoded separately
- [ ] TextDecoder does not support accented characters
- [ ] blob.stream() corrupts data in large files
> Chunk boundaries fall on arbitrary bytes. Decoding each chunk on its own turns the incomplete
> halves into replacement characters. A TextDecoderStream, or one decoder with `{ stream: true }`,
> holds the partial bytes until the rest arrives.
```

```quiz
Q: Why does streaming a 3 GB file with `blob.stream()` use far less memory than `blob.text()`?
- [ ] stream() compresses the data
- [ ] text() makes three copies of the file
- [x] The stream delivers chunks on demand, and each can be discarded after processing
- [ ] stream() only reads the first chunk
> text() must build the whole string before resolving. A pull-based stream reads the next chunk
> only when the consumer asks for it, so at any time memory holds about one chunk plus your state.
```

## Practice

1. Write `countLines(file)` that streams a file and returns its line count, without building any string larger than one chunk plus one line.
2. Extend the `lines` generator to strip `\r` and to report progress as a percentage of bytes read (hint: count bytes before decoding with a pass-through `TransformStream`).
3. Compress a chosen file with `CompressionStream('gzip')` and download the result as `name.gz`; check that your operating system can decompress it.
4. Move the line search into a Web Worker: post the File, stream it there, and post matches back.

## Quick revision {#quick-revision}

- `blob.stream()` returns a `ReadableStream` of `Uint8Array` chunks; constant memory, early exit possible.
- Read with `getReader()` + `read()` loop, or `for await` where supported; `break` / `reader.cancel()` stops it.
- Chunk sizes are implementation-defined; do not rely on them.
- Decode with `TextDecoderStream` or `TextDecoder` `{ stream: true }`; split lines with a carry-over buffer.
- `pipeThrough(CompressionStream('gzip'))`, then `new Response(stream).blob()` to collect.
- `pipeTo(writable)` for constant-memory output (File System Access API, Chromium only).
- `slice()` for exact ranges and random access; `stream()` for sequential processing; `text()` for small files.
- Backpressure: the file is read only as fast as you consume it.

## Key takeaways {#key-takeaways}

- Streaming lets the browser handle files larger than memory, by processing one chunk at a time.
- Chunk boundaries are arbitrary, so decode text and split records with state that carries across chunks.
- Streams compose with transforms like TextDecoderStream and CompressionStream into pipelines with built-in backpressure.
- Use stream() for sequential work, slice() when you need control over ranges, and the whole-file methods when files are small.
