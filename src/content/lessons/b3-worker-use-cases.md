---
summary: Knowing how to create a Web Worker is the easy part; knowing when one actually helps is the skill. You will learn to recognise work worth moving off the main thread, how to offload heavy computation and background parsing correctly, and when a worker costs more than it saves.
difficulty: intermediate
minutes: 45
objectives:
  - Decide whether a task is worth moving to a worker by measuring it against frame and long-task budgets
  - Offload CPU-heavy computation with a reusable worker and keep the UI responsive
  - Parse large files and payloads in the background and return only what the page needs
  - Compare a worker with chunking on the main thread and with WebAssembly
  - Avoid the overheads that make workers slower than doing nothing
---

## Introduction

A [[b3-web-workers|Web Worker]] gives you a second thread, but it also gives you startup time,
message copying and an interface with no DOM ([[b3-worker-limitations]]). Moving the wrong work
into a worker makes an app more complex and no faster. Moving the right work turns a page that
freezes for two seconds into one that keeps scrolling while a progress bar fills.

This lesson is about that judgement. It starts with the test for "should this be in a worker?",
then teaches the two use cases that cover most real workers: **offloading heavy computation** and
**background parsing and processing**.

## Before you start

- [[b3-web-workers]] — creating workers, `postMessage`, transferables, termination.
- [[b3-long-tasks-browser]] — the 50 ms long-task threshold and why it matters for input.
- [[b3-main-thread-analysis]] — reading a performance profile to find what blocks the main thread.

## The test: is this work worth a worker?

At 60 frames per second the browser has about 16.7 ms per frame for your JavaScript *and* style,
layout and paint. A task longer than **50 ms** is a **long task**: input that arrives during it
waits, and users notice delays above roughly 100 ms. So the first question is measurable: does a
single synchronous piece of work take more than about 50 ms on a realistic device (a mid-range
phone, not your laptop)? If not, a worker will not make a visible difference.

If it does, three more questions decide between a worker and the alternatives:

1. **Is the work mostly computation, not DOM?** Layout thrashing or rendering 10,000 rows is a DOM
   problem; a worker cannot help. Virtualise the list instead.
2. **Is the input and output small relative to the work?** A worker that receives 100 MB to do
   2 ms of arithmetic spends its time copying. Good candidates take a modest input (or a
   transferable buffer) and return a compact result.
3. **Can it be chunked easily?** If the work is a loop you can pause every few milliseconds,
   yielding on the main thread may be enough. If it is a single library call you cannot split
   (`JSON.parse`, a compression routine, a WebAssembly function), only a worker keeps the page
   responsive.

```mermaid title="Choosing where a slow task should run"
flowchart TD
  A["Task blocks main thread over 50 ms?"] -->|no| B["Keep it on the main thread"]
  A -->|yes| C{"Does it touch the DOM?"}
  C -->|yes| D["Reduce DOM work: virtualise, batch"]
  C -->|no| E{"Easy to split into small chunks?"}
  E -->|yes| F["Chunk and yield, or use a worker"]
  E -->|no| G["Move it to a worker"]
```

Typical good fits: image and video processing, compression and hashing, cryptography, search and
fuzzy matching over large lists, diffing documents, parsing big JSON/CSV/XML, syntax highlighting
and linting, spreadsheet recalculation, physics or path-finding in games, and running WebAssembly
ports of native libraries (SQLite, FFmpeg, image codecs). Poor fits: anything that is DOM-bound,
tiny tasks, and work that is waiting on the network rather than the CPU (`fetch` is already
asynchronous and does not block the main thread).

## Offloading Heavy Computation {#b3-worker-heavy-computation}

**Offloading heavy computation** means moving CPU-bound work — loops that run for hundreds of
milliseconds or seconds — from the main thread into a worker so the page keeps responding while
it runs. The work takes as long as before, or slightly longer, but the user can still scroll,
type and click.

### Seeing the problem

JavaScript runs to completion: while a function runs, nothing else on that thread can. A
zero-delay timer cannot fire until a long computation ends, and neither can a click handler or a
paint:

```js title="blocking.js"
function fib(n) { return n < 2 ? n : fib(n - 1) + fib(n - 2); }
setTimeout(() => console.log('timer fired'), 0);
console.log('fib(32) =', fib(32));
console.log('computation done');
```

```output
fib(32) = 2178309
computation done
timer fired
```

The timer was due immediately but fired only after the computation finished. On a page, that gap
is a frozen interface. Moving `fib` into a worker lets the main thread keep running its timers,
input handlers and frames while the worker grinds.

### A reusable compute worker

Real apps do not compute one thing once; they compute repeatedly as the user interacts. The worker
below keeps a long-lived thread, accepts jobs, reports progress, and supports cancelling by
replacing the worker.

```js title="stats.worker.js"
self.onmessage = ({ data }) => {
  const { id, values } = data;          // values: Float64Array, transferred in
  const sorted = values.slice().sort(); // typed-array sort is numeric
  let sum = 0;
  for (let i = 0; i < sorted.length; i++) {
    sum += sorted[i];
    if (i % 1_000_000 === 0) self.postMessage({ id, progress: i / sorted.length });
  }
  const median = sorted[Math.floor(sorted.length / 2)];
  self.postMessage({ id, done: true, mean: sum / sorted.length, median });
};
```

```js title="main.js"
const worker = new Worker(new URL('./stats.worker.js', import.meta.url), { type: 'module' });
const values = Float64Array.from({ length: 10_000_000 }, () => Math.random());

worker.onmessage = ({ data }) => {
  if (data.done) showStats(data.mean, data.median);
  else progressBar.value = data.progress;
};
worker.postMessage({ id: 1, values }, [values.buffer]); // move 80 MB, no copy
```

(Browser-only; not run here.) The important decisions:

- **Data is binary and transferred.** Ten million numbers in a `Float64Array` are 80 MB of
  contiguous memory; transferring the buffer costs nearly nothing, whereas cloning a plain array
  of ten million numbers would itself be a long task on the main thread.
- **`TypedArray.prototype.sort` sorts numerically** by default, unlike `Array.prototype.sort`,
  which compares as strings.
- **Progress messages are throttled** to one per million items. Posting on every iteration
  would flood the main thread with millions of tasks.
- **The result is small**: two numbers, not the sorted array.

### Using all the cores

One worker uses one core. If the job splits into independent parts, a **worker pool** can use
several: split the input into `navigator.hardwareConcurrency - 1` slices (leaving a core for the
main thread), send each slice to its own worker, and combine the partial results with
`Promise.all`. This only helps when the parts are truly independent and large; for small jobs the
coordination overhead wins.

### WebAssembly in a worker

WebAssembly can run numeric code faster than JavaScript, but a long WebAssembly call blocks
whichever thread it runs on just like JavaScript does. Running it in a worker gets both benefits:
faster code and a free main thread. Libraries such as `ffmpeg.wasm` and `sql.js` are designed to
be used this way.

> [!TIP] Profile first
> Record a Performance profile on a throttled CPU before moving anything. If the long task is
> "Recalculate Style" or "Layout", a worker cannot help; if it is your function, it probably can.

## Background Parsing / Processing {#b3-worker-parsing}

**Background parsing** means converting raw input — a large JSON response, a CSV upload, a log
file, Markdown, source code — into structured data on a worker thread, so the page does not
freeze while the text is processed. It is one of the most common worker jobs because parsing is
pure computation on data the page will receive anyway.

### Why parsing blocks

`JSON.parse` is fast per byte but it is a single synchronous call. On a mid-range phone, parsing
tens of megabytes of JSON can take hundreds of milliseconds, and you cannot pause it halfway. The
same goes for a hand-written CSV parser looping over a million lines. Moving the parse to a
worker removes that long task from the main thread entirely.

There is a subtlety, though. If the worker parses the JSON and posts the resulting object back,
the main thread must **deserialise a structured clone** of that object, and for a large nested
object that can cost about as much as parsing it would have. So the win comes from returning
*less*: filter, aggregate, index or paginate in the worker, and send back only what the page will
show.

### A complete example: CSV upload

The page hands the worker a `File` (cloning a `File` is cheap; it is a handle, not the bytes). The
worker reads, parses and aggregates it, and returns a summary.

```js title="csv.worker.js"
function parseCsv(text) {
  const [header, ...lines] = text.trim().split('\n');
  const cols = header.split(',');
  return lines.map((line) => {
    const cells = line.split(',');
    return Object.fromEntries(cols.map((c, i) => [c, cells[i]]));
  });
}

self.onmessage = async ({ data: file }) => {
  try {
    const rows = parseCsv(await file.text());
    const totals = {};
    for (const r of rows) totals[r.city] = (totals[r.city] ?? 0) + Number(r.amount);
    self.postMessage({ ok: true, rowCount: rows.length, totals });
  } catch (err) {
    self.postMessage({ ok: false, error: String(err) });
  }
};
```

```js title="main.js"
input.addEventListener('change', () => worker.postMessage(input.files[0]));
worker.onmessage = ({ data }) => {
  if (!data.ok) return showError(data.error);
  renderSummary(data.rowCount, data.totals);
};
```

The parsing logic itself can be checked anywhere. Given this small file, it produces:

```js title="csv-check.js"
function parseCsv(text) {
  const [header, ...lines] = text.trim().split('\n');
  const cols = header.split(',');
  return lines.map((line) => {
    const cells = line.split(',');
    return Object.fromEntries(cols.map((c, i) => [c, cells[i]]));
  });
}
const csv = 'id,city,amount\n1,Pune,250\n2,Delhi,90\n3,Pune,40\n';
const rows = parseCsv(csv);
const totals = {};
for (const r of rows) totals[r.city] = (totals[r.city] ?? 0) + Number(r.amount);
console.log(rows.length, totals);
```

```output
3 { Pune: 290, Delhi: 90 }
```

This simple splitter does not handle quoted fields containing commas or newlines; production code
uses a real CSV parser such as Papa Parse, which has a built-in worker mode. Notice also the
explicit `{ ok: false }` reply: an exception inside an `async` handler becomes a rejected promise
in the worker, not an `error` event on the page, so without it the page would wait forever.

### Streaming large inputs

For files of hundreds of megabytes, reading everything with `file.text()` doubles memory use.
Instead, read `file.stream()` (or a `fetch` response body, see [[b3-fetch-streaming]]) through a
`TextDecoderStream`, parse line by line, and post batches of results or progress as you go. The
page can start showing the first rows while the rest are still parsing.

### Other background-processing jobs

- **Search indexing**: build an inverted index or a fuzzy-search index once, keep it in the
  worker, and answer queries there; only results cross the boundary.
- **Syntax highlighting and Markdown**: tokenise in a worker and return token ranges or HTML that
  has been sanitised.
- **Compression and hashing** of uploads with `CompressionStream` or `crypto.subtle.digest`
  before sending them.
- **Data normalisation** of large API responses before they enter a client store, so React renders
  from already-shaped data.

> [!MISTAKE] Parsing in the worker, then sending everything back
> If the worker returns the full parsed 50 MB structure, the main thread pays to deserialise it.
> Measure the round trip, and keep the big data in the worker or in IndexedDB.

## Trade-offs and alternatives

| Approach | Keeps UI responsive | Uses another core | Complexity | Best for |
|---|---|---|---|---|
| Plain main-thread code | No, for long tasks | No | Lowest | Work under ~50 ms |
| Chunking with `scheduler.yield()` / `setTimeout` | Yes, between chunks | No | Low | Splittable loops tied to UI state |
| Dedicated worker | Yes | Yes | Medium | Long, unsplittable or CPU-heavy work |
| Worker pool | Yes | Several | Higher | Large, parallelisable jobs |
| WebAssembly in a worker | Yes | Yes | Highest | Numeric hot spots, native libraries |

`scheduler.yield()` shipped in Chromium 129; where it is missing, use `setTimeout(0)`
or a `MessageChannel` trick to yield. The costs of a worker, again: startup per worker, clone cost
per message, memory per thread, and code that is harder to debug. They pay off when the work is
long enough that those costs are small next to it.

## Common mistakes

- **Offloading without measuring.** A 5 ms task gets slower in a worker. Profile on a slow device
  first.
- **Moving DOM-bound work.** Rendering costs stay on the main thread whatever you do in the worker.
- **Cloning big arrays of objects.** Use typed arrays and transfer them.
- **Flooding the main thread with progress messages.** Throttle.
- **Returning the whole parsed data set.** Return the view the page needs.
- **Using a worker to "speed up" `fetch`.** Network waits never blocked the main thread.

## Interview perspective

"When would you use a Web Worker?" Strong answers give the measurable trigger (long tasks over
50 ms, Interaction to Next Paint suffering), concrete examples (CSV import, image filter,
client-side search), and the counter-cases (DOM work, tiny tasks). A good follow-up to expect is
"Why might moving `JSON.parse` to a worker not help?" — because the parsed object must be cloned
back; the fix is to reduce the data in the worker.

```quiz
Q: A page freezes for 300 ms while it renders 10,000 table rows. Will a worker fix it?
- [ ] Yes, render the rows in the worker
- [x] No, the cost is DOM and layout work, which must happen on the main thread; virtualise the list
- [ ] Yes, but only with a SharedWorker
> Workers have no DOM, and style and layout run on the main thread whatever the worker does. The
> fix is to create fewer DOM nodes, for example by rendering only the visible rows.
```

```quiz
Q: Why can parsing a 50 MB JSON string in a worker and posting the result back still block the main thread?
- [ ] Workers parse JSON more slowly
- [x] The main thread must deserialise a structured clone of the large resulting object
- [ ] `JSON.parse` always runs on the main thread
> Posting an object copies it; the receiving thread rebuilds it, and for a large nested object that
> is comparable to parsing it. The worker helps when it returns a smaller, filtered result.
```

```quiz
Q: Why should progress updates from a worker loop be throttled?
- [ ] Workers can send only one message per second
- [ ] Each message pauses the worker until the page acknowledges it
- [x] Every message becomes a task on the main thread, so millions of them would block it
> `postMessage` does not wait for the receiver, but each delivered message is handled as a task on
> the page's event loop. Sending one per iteration recreates the blocking you were avoiding.
```

## Quick revision {#quick-revision}

- Worth a worker: synchronous work over ~50 ms on a realistic device, CPU-bound, not DOM-bound,
  modest input/output.
- Good fits: image/video, crypto, hashing, compression, search indexes, diffing, parsing, WASM.
- Bad fits: DOM rendering, tiny tasks, network waits.
- Heavy computation: typed arrays + transfer, throttled progress, small results, pool by
  `hardwareConcurrency`.
- Parsing: pass `File` handles; parse, filter and aggregate in the worker; return summaries; stream
  huge files with `file.stream()` + `TextDecoderStream`.
- Catch errors in async handlers and reply with an error message.
- Alternatives: chunk and yield, `requestIdleCallback`, WebAssembly.

## Key takeaways {#key-takeaways}

- A worker does not make work faster; it moves the waiting off the thread users interact with.
- Measure first: long, CPU-bound, unsplittable work is the sweet spot.
- Cost of a message grows with its size, so design workers to receive buffers and return summaries.
- Background parsing only pays when the worker returns less than it parsed.
- DOM-bound slowness needs DOM fixes, not workers.
