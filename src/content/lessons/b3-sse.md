---
summary: Server-Sent Events let a server push a stream of text messages to the browser over one ordinary, long-lived HTTP response. You will learn the wire format, the EventSource API that reads it, how automatic reconnection and resumption work, and what it takes to run SSE behind real proxies and load balancers.
difficulty: intermediate
minutes: 60
objectives:
  - Explain how SSE delivers server-to-client push over a single HTTP response
  - Write correctly formatted text/event-stream messages using the data, event, id and retry fields
  - Use the EventSource API, including named events, readyState, close() and withCredentials
  - Trace automatic reconnection and design a Last-Event-ID replay buffer on the server
  - Debug the production failures of SSE, such as proxy buffering, idle timeouts and connection limits
---

## Introduction

Many pages need to hear about changes the moment they happen on the server: a build log that
grows line by line, a notification badge, a price that ticks, a dashboard of live metrics.
Ordinary HTTP is request/response. The browser asks, the server answers, and the exchange is
over. If the page wants news, it has to keep asking.

**Server-Sent Events (SSE)** turn that around without inventing a new protocol. The browser
makes one normal `GET` request. The server answers with status `200` and the content type
`text/event-stream`, and then **does not finish the response**. Whenever it has something to
say, it writes a few lines of text to the still-open body. The browser parses each message as it
arrives and fires an event in the page. If the connection drops, the browser reconnects on its
own and tells the server the id of the last message it saw, so the server can fill the gap.

The browser side of this is the **EventSource** API, defined in the HTML Living Standard (the
"Server-sent events" section). Four lines of client code give you a push channel:

```js
const source = new EventSource('/events');
source.onmessage = (event) => {
  console.log('server says', event.data);
};
```

SSE is one-way: server to client. The client still talks to the server with ordinary `fetch`
requests. That restriction is the reason SSE is simple, and the reason it is the right tool for
a large class of "live feed" features where [[b3-websockets|WebSockets]] would be more machinery
than the problem needs.

## Before you start

- [[b3-browser-http]] — requests, responses, headers and status codes; SSE is plain HTTP.
- [[b3-http-versions]] — the difference between HTTP/1.1 and HTTP/2 explains SSE's connection limit.
- [[b3-fetch-streaming]] — reading a response body as it arrives; useful when EventSource is not enough.
- [[b1-event-loop]] — SSE messages are delivered to your code as tasks, like any other event.

## The intuition

Think of a radio station. You tune in once, and from then on the station broadcasts whenever it
has something to say; you do not phone the station every minute to ask whether there is news.
If your signal drops, the radio retunes by itself. SSE adds one thing the analogy lacks: every
broadcast can carry a serial number, and when you retune you tell the station the last number
you heard, so it can replay what you missed.

The analogy stops in two places. A radio cannot hear you at all, while an SSE client can send
data to the server through separate HTTP requests. And a radio station broadcasts to everyone,
while an SSE response is a private conversation with one client, so the server can tailor the
stream to the logged-in user.

```mermaid title="One SSE connection over time"
sequenceDiagram
  participant B as Browser (EventSource)
  participant S as Server
  B->>S: GET /events (Accept: text/event-stream)
  S-->>B: 200 OK, Content-Type: text/event-stream
  S-->>B: id: 1 / data: build started
  S-->>B: : heartbeat
  S-->>B: id: 2 / data: tests passed
  Note over B,S: network drops
  B->>S: GET /events (Last-Event-ID: 2)
  S-->>B: 200 OK, then id: 3 / data: deployed
```

## How SSE works

An SSE connection is an HTTP response whose body never ends on its own. Three things make it
work.

First, **the response headers**. The server must reply with status `200` and
`Content-Type: text/event-stream`. Any other status, or any other content type, makes the
browser give up on the connection permanently (more on that under reconnection). Servers also
send `Cache-Control: no-cache` so no cache tries to store a response that never ends.

Second, **incremental writes**. The server writes each message to the socket and flushes it
straight away, instead of collecting the whole body first. With HTTP/1.1 the body is sent with
chunked transfer encoding; with HTTP/2 and HTTP/3 it is a stream of DATA frames. In every case,
the browser sees bytes arriving over time and parses them as they come.

Third, **a tiny text format**. Each message is a few `field: value` lines followed by a blank
line. The browser's parser collects fields until it sees the blank line, then dispatches one
DOM event. The format is described in full below.

Here is a minimal Node.js server, using only the built-in `http` module, so you can see that
nothing special is involved on the server side:

```js title="server.js"
import http from 'node:http';

http.createServer((req, res) => {
  if (req.url !== '/events') {
    res.writeHead(404).end();
    return;
  }
  res.writeHead(200, {
    'Content-Type': 'text/event-stream',
    'Cache-Control': 'no-cache',
    Connection: 'keep-alive', // HTTP/1.1 only; must be omitted on HTTP/2
  });

  let n = 0;
  const timer = setInterval(() => {
    n += 1;
    res.write(`id: ${n}\ndata: tick ${n}\n\n`);
  }, 1000);

  // The client went away (tab closed, close() called, network lost): stop writing.
  req.on('close', () => clearInterval(timer));
}).listen(3000);
```

The handler never calls `res.end()`. It writes one event per second until the client
disconnects, and the `close` handler stops the timer so the server does not leak work for a
client that is gone. This server needs a real network, so it cannot run in the lesson runner;
run it with `node server.js` and open `http://localhost:3000/events` in a browser tab to watch
the raw text arrive.

> [!NOTE] Text only
> An event stream is always UTF-8 text. To send binary data (an image, a protobuf) you must
> encode it, for example as Base64, which costs about a third more bytes. If the payload is
> really binary, a WebSocket or a normal `fetch` of the resource is usually a better fit.

## SSE Event Format {#b3-sse-event-format}

The **SSE event format** (the `text/event-stream` format) is the text a server writes to
describe each message. It is line-based: every line is either a field, a comment, or blank, and
a blank line marks the end of one event. Because it is plain text, you can read a live stream in
a terminal with `curl -N` and understand it immediately.

### Fields

Each non-blank line has the shape `name: value`. Only four field names mean anything:

| Field | Meaning |
|---|---|
| `data` | A line of the message payload. Several `data` lines in one event are joined with `\n`. |
| `event` | The event type. Without it, the event type is `message`. |
| `id` | Sets the stream's **last event ID**, which the browser sends back when it reconnects. |
| `retry` | An integer number of milliseconds: the reconnection delay the browser should use. |

A few precise rules matter in practice:

- **One optional space after the colon is removed**, and only one. `data: hi` and `data:hi`
  both give `hi`; `data:  hi` (two spaces) gives ` hi`.
- **A line that starts with a colon is a comment** and is ignored. Servers use comments such as
  `: heartbeat` to keep idle connections alive.
- **A line without a colon** is a field name with an empty value: `data` alone adds an empty line
  to the payload.
- **Unknown field names are ignored**, so a stray `colour: blue` does nothing.
- **Lines may end in `\r\n`, `\n` or `\r`.**
- **An event with no `data` is not dispatched.** `event: ping` followed by a blank line produces
  nothing, which surprises people who try to send "signal-only" events.
- **An event that is not followed by a blank line is never dispatched.** If the stream ends
  halfway through an event, that partial event is thrown away.
- `retry` is only honoured if its value is made of ASCII digits only.
- An `id` value containing the NULL character is ignored. An `id` line with an empty value
  *resets* the last event ID to empty.

### A parser, so the rules become concrete

The best way to learn the format is to watch a parser apply it. This program follows the
standard's interpretation rules (simplified: it handles one complete string, not bytes arriving
in pieces):

```js title="parse-event-stream.js"
// A minimal parser that follows the WHATWG "event stream interpretation" rules.
function parseEventStream(text, state = { lastEventId: '', retry: null }) {
  const events = [];
  let data = '';
  let type = '';
  // Lines may end in \r\n, \n or \r.
  for (const line of text.split(/\r\n|\n|\r/)) {
    if (line === '') {
      // Blank line: dispatch. No data means nothing is dispatched.
      if (data !== '') {
        events.push({
          type: type || 'message',
          data: data.endsWith('\n') ? data.slice(0, -1) : data,
          lastEventId: state.lastEventId,
        });
      }
      data = '';
      type = '';
      continue;
    }
    if (line.startsWith(':')) continue; // comment
    const colon = line.indexOf(':');
    const field = colon === -1 ? line : line.slice(0, colon);
    let value = colon === -1 ? '' : line.slice(colon + 1);
    if (value.startsWith(' ')) value = value.slice(1); // strip ONE space
    if (field === 'data') data += value + '\n';
    else if (field === 'event') type = value;
    else if (field === 'id') { if (!value.includes('\0')) state.lastEventId = value; }
    else if (field === 'retry') { if (/^\d+$/.test(value)) state.retry = Number(value); }
    // any other field name is ignored
  }
  return events; // an incomplete final event (no blank line) is dropped
}

const stream =
  ': connected\n\n' +
  'retry: 5000\n' +
  'data: hello\n\n' +
  'id: 41\n' +
  'event: price\n' +
  'data: {"sym":"ACME",\n' +
  'data:  "px":101.5}\n\n' +
  'data\n\n' +
  'event: ping\n\n' +
  'colour: blue\n' +
  'data: no blank line yet';

const state = { lastEventId: '', retry: null };
for (const e of parseEventStream(stream, state)) console.log(e);
console.log('retry =', state.retry, '| lastEventId =', JSON.stringify(state.lastEventId));
```

```output
{ type: 'message', data: 'hello', lastEventId: '' }
{
  type: 'price',
  data: '{"sym":"ACME",\n "px":101.5}',
  lastEventId: '41'
}
{ type: 'message', data: '', lastEventId: '41' }
retry = 5000 | lastEventId = "41"
```

Walk through the input block by block. The comment `: connected` is skipped, and the blank line
after it dispatches nothing because there was no data. The second block sets `retry` to 5000 and
dispatches `hello` as a `message` event. The third block sets the last event ID to `41`, names
the type `price`, and has two `data` lines; they are joined with a newline, and the second line
keeps one leading space because only one of its two spaces was stripped. (That is still valid
JSON, since JSON allows whitespace between tokens.) The bare `data` line produces an event whose
data is the empty string, and it still reports `lastEventId: '41'` because the last event ID
**persists** until another `id` field changes it. `event: ping` with no data dispatches nothing.
The `colour` line is ignored, and the final `data` line is dropped because no blank line follows
it.

### Writing events on the server

The server-side rule that follows from all this: **every line of your payload needs its own
`data:` prefix**, and every event ends with an extra `\n`. A payload containing a newline that
is written as a single `data:` line would be cut in two, with the second half read as a bogus
field. A small helper avoids the mistake:

```js title="format-event.js"
// Turn one message into SSE wire format. Multi-line data needs one data: line per line.
function formatEvent({ id, event, data, retry }) {
  let out = '';
  if (retry !== undefined) out += `retry: ${retry}\n`;
  if (id !== undefined) out += `id: ${id}\n`;
  if (event !== undefined) out += `event: ${event}\n`;
  const text = typeof data === 'string' ? data : JSON.stringify(data);
  for (const line of text.split(/\r\n|\n|\r/)) out += `data: ${line}\n`;
  return out + '\n'; // the blank line ends the event
}

process.stdout.write(formatEvent({ data: 'hello' }));
process.stdout.write(formatEvent({ id: 7, event: 'order', data: { total: 42 } }));
process.stdout.write(formatEvent({ data: 'line one\nline two' }));
console.log(JSON.stringify(formatEvent({ data: 'a\nb' })));
```

```output
data: hello

id: 7
event: order
data: {"total":42}

data: line one
data: line two

"data: a\ndata: b\n\n"
```

Sending JSON is the common convention: `JSON.stringify` never emits a raw newline (newlines
inside strings become the two characters `\n`), so a JSON payload always fits on one `data`
line. The client then calls `JSON.parse(event.data)`.

## EventSource API {#b3-event-source}

**EventSource** is the browser's built-in client for SSE. You give it a URL; it opens the
connection, parses the event stream, dispatches DOM events, and reconnects when the connection
is lost. It is available in all current browsers and in dedicated and shared workers.

### Creating a connection

```js
const source = new EventSource('/api/notifications');
// Cross-origin, sending cookies (the server must allow credentials via CORS):
const feed = new EventSource('https://feed.example.com/stream', { withCredentials: true });
```

The constructor starts the request immediately; there is no `open()` call. The request is
always a `GET` with the header `Accept: text/event-stream` and no body. Same-origin requests
carry the page's cookies as usual. A cross-origin URL is fetched in [[b3-cors|CORS]] mode: the
server must answer with `Access-Control-Allow-Origin`, and when you pass
`withCredentials: true` it must name your origin exactly and add
`Access-Control-Allow-Credentials: true` (see [[b3-cors-credentials]]).

### Properties

| Property | Value |
|---|---|
| `url` | The resolved absolute URL of the stream. |
| `withCredentials` | Whether the constructor was given `withCredentials: true`. |
| `readyState` | `0` = `CONNECTING`, `1` = `OPEN`, `2` = `CLOSED`. Also available as `EventSource.CONNECTING` and so on. |

`readyState` starts at `CONNECTING`, becomes `OPEN` when a valid `200 text/event-stream`
response arrives, goes back to `CONNECTING` while the browser is reconnecting, and becomes
`CLOSED` only when you call `close()` or the browser fails the connection for good.

### Events

EventSource fires three kinds of events:

- `open` — the connection was established (and again after every successful reconnect).
- `message` — an event arrived **without an `event:` field**. Its `data` is the payload string,
  `lastEventId` is the current last event ID, and `origin` is the origin of the stream.
- `error` — the connection failed or was lost. This event carries no detail at all, by design:
  a cross-origin page must not be able to learn why another server refused it.

**Named events** are the part that confuses newcomers. If the server writes `event: price`, the
browser dispatches an event whose type is `price`, and `onmessage` **does not see it**. You
must listen for that type explicitly:

```js
const source = new EventSource('/market');

source.onmessage = (e) => console.log('generic', e.data); // only events with no event: field

source.addEventListener('price', (e) => {
  const tick = JSON.parse(e.data);
  console.log(tick.sym, tick.px, 'id', e.lastEventId);
});

source.addEventListener('error', () => {
  if (source.readyState === EventSource.CONNECTING) {
    console.log('lost connection, browser is retrying');
  } else {
    console.log('connection closed for good');
  }
});
```

The `error` handler shows the one reliable way to learn what happened: check `readyState`
inside it. `CONNECTING` means the browser is already retrying, so you need not do anything.
`CLOSED` means it has given up, and if you want to keep going you must create a new
`EventSource` yourself.

Each event's listener runs as a separate task on the [[b3-browser-event-loop|event loop]], so a
slow handler delays the next message but never interleaves with it.

### Closing

`source.close()` sets `readyState` to `CLOSED`, aborts the request, and stops all reconnection.
Call it when the component or page that needed the stream goes away. In React that means
closing in the effect's cleanup function:

```jsx
function Notifications() {
  const [items, setItems] = useState([]);
  useEffect(() => {
    const source = new EventSource('/api/notifications');
    source.onmessage = (e) => setItems((prev) => [JSON.parse(e.data), ...prev]);
    return () => source.close(); // otherwise every remount leaves a connection open
  }, []);
  return <ul>{items.map((n) => <li key={n.id}>{n.text}</li>)}</ul>;
}
```

This component needs a real `/api/notifications` endpoint, so in the lesson runner it only
renders an empty list. The important line is the cleanup: without it, React's development-mode
double mount (and every remount after that) opens another connection, and those connections
count against the browser's per-origin limit.

### What EventSource cannot do

EventSource is intentionally small, and its limits drive many design decisions:

- **No custom headers.** You cannot set `Authorization: Bearer …`. Authenticate with cookies
  (same-origin, or `withCredentials` cross-origin), or with a short-lived token in the URL
  query string. A token in the URL can end up in server and proxy logs, so make it single-use
  or expire it within seconds.
- **GET only, no request body.** Parameters go in the query string.
- **Text only**, UTF-8 only.
- **Limited control over reconnection.** You can influence the delay only through the server's
  `retry` field; there is no built-in exponential backoff.

When those limits bite, read the stream with `fetch` instead, which allows any method, headers
and body. The [[b3-fetch-streaming|response body is a stream]], so you parse events yourself:

```js title="fetch-sse.js"
// Read an SSE body with fetch + streams. Here the "server" is a local Response
// whose body arrives in awkward chunks, the way a real network delivers it.
const chunks = ['data: hel', 'lo\n\nid: 2\nda', 'ta: wor', 'ld\n\n', 'data: partial'];
const body = new ReadableStream({
  start(controller) {
    const enc = new TextEncoder();
    for (const c of chunks) controller.enqueue(enc.encode(c));
    controller.close();
  },
});
const response = new Response(body, { headers: { 'Content-Type': 'text/event-stream' } });

async function* readEvents(res) {
  const reader = res.body.pipeThrough(new TextDecoderStream()).getReader();
  let buffer = '';
  while (true) {
    const { value, done } = await reader.read();
    if (done) return; // leftover text without a blank line is not an event
    buffer += value;
    let end;
    // An event ends at a blank line. (Simplified: assumes \n line endings.)
    while ((end = buffer.indexOf('\n\n')) !== -1) {
      const block = buffer.slice(0, end);
      buffer = buffer.slice(end + 2);
      const event = { id: undefined, data: [] };
      for (const line of block.split('\n')) {
        const [field, ...rest] = line.split(':');
        const value = rest.join(':').replace(/^ /, '');
        if (field === 'data') event.data.push(value);
        if (field === 'id') event.id = value;
      }
      yield { id: event.id, data: event.data.join('\n') };
    }
  }
}

for await (const e of readEvents(response)) console.log(e);
console.log('stream ended');
```

```output
{ id: undefined, data: 'hello' }
{ id: '2', data: 'world' }
stream ended
```

The chunks split fields and even words in the middle, exactly as TCP segments can. The reader
keeps a **buffer** and only cuts out an event once it has seen the blank line that ends it,
which is why `hello` and `world` come out whole. In a real app you would replace the local
`Response` with `await fetch(url, { method: 'POST', headers, body, signal })`. This is how
browser apps consume LLM chat APIs that stream tokens as SSE over a `POST`. The price is that
you now own reconnection, `Last-Event-ID` and cancellation (via an
[[b3-abort-controller|AbortController]]) yourself.

## Automatic Reconnection {#b3-sse-reconnection}

**Automatic reconnection** is EventSource's built-in behaviour of reopening the stream after
the connection is lost, and telling the server where it left off. It is the main reason to use
SSE instead of a hand-written streaming `fetch`: networks drop connections constantly (a laptop
lid closes, a phone switches from Wi-Fi to mobile data, a load balancer recycles a node), and
the browser handles all of that for you.

### When the browser reconnects, and when it gives up

The standard distinguishes two outcomes.

**Reestablish the connection.** If the connection is lost after it was open (the server ended
the response, or a network error happened), or the request fails at the network level, the
browser sets `readyState` to `CONNECTING`, fires `error`, waits the **reconnection time**, and
sends the request again. The default reconnection time is chosen by the browser and is a few
seconds; the standard suggests a value "in the region of a few seconds". The server can replace
it with a `retry:` field, and the browser may add more delay of its own, for example backing
off when the network is down.

**Fail the connection.** If the server answers with any status other than `200` (redirects
excepted, which are followed), or with a `Content-Type` other than `text/event-stream`, the
browser sets `readyState` to `CLOSED`, fires `error`, and **never retries**. This is the
server's off switch: answer `204 No Content` to tell a client "stop, there is nothing for you",
for instance after logout. It is also a common bug: an expired session that returns `401`, or an
error page served as `text/html`, silently stops the stream forever.

```mermaid title="EventSource readyState transitions"
stateDiagram-v2
  [*] --> CONNECTING: new EventSource(url)
  CONNECTING --> OPEN: 200 + text/event-stream
  CONNECTING --> CLOSED: other status or content type
  OPEN --> CONNECTING: connection lost, wait retry
  CONNECTING --> CONNECTING: network error, wait retry
  OPEN --> CLOSED: close()
  CONNECTING --> CLOSED: close()
```

### Resuming with Last-Event-ID

Reconnecting is only half the job; the client also needs the events it missed while
disconnected. Every time an event carries an `id:` field, the browser stores it as the **last
event ID**. When it reconnects, it sends it back in a request header:

```text
GET /events HTTP/1.1
Accept: text/event-stream
Last-Event-ID: 41
```

The browser does nothing else with it. **Replaying missed events is entirely the server's
job.** The usual design is a bounded **replay buffer**: keep the last N events (or the last few
minutes) with increasing ids, and when a request arrives with `Last-Event-ID`, send everything
newer before switching to live events. If the id is older than anything in the buffer, the
client has missed too much; tell it to reload its state from a normal API instead.

```js title="replay-buffer.js"
// Server-side replay buffer: what a resuming client should receive.
class ReplayBuffer {
  constructor(limit) { this.limit = limit; this.items = []; this.nextId = 1; }
  push(data) {
    const item = { id: this.nextId++, data };
    this.items.push(item);
    if (this.items.length > this.limit) this.items.shift();
    return item;
  }
  since(lastEventId) {
    const last = Number(lastEventId);
    if (!Number.isInteger(last)) return { items: [], gap: false };
    const oldest = this.items.length ? this.items[0].id : this.nextId;
    // If the client's id has already been evicted, it missed events: tell it to resync.
    return { items: this.items.filter((i) => i.id > last), gap: last < oldest - 1 };
  }
}

const buf = new ReplayBuffer(3);
for (const d of ['a', 'b', 'c', 'd', 'e']) buf.push(d);
console.log(buf.since('3'));
console.log(buf.since('1'));
console.log(buf.since('5'));
```

```output
{ items: [ { id: 4, data: 'd' }, { id: 5, data: 'e' } ], gap: false }
{
  items: [ { id: 3, data: 'c' }, { id: 4, data: 'd' }, { id: 5, data: 'e' } ],
  gap: true
}
{ items: [], gap: false }
```

The buffer holds ids 3 to 5 after five pushes. A client that saw id 3 gets 4 and 5, and nothing
was lost. A client that saw only id 1 gets 3 to 5, but id 2 was evicted, so `gap` is `true` and
the server should send a "resync" event telling it to refetch full state. A client that is up to
date gets nothing to replay. With several server instances, the buffer must live somewhere they
all share (Redis Streams, a database table, Kafka) because the reconnect can land on a different
instance.

Two details make ids work well. Ids should be **monotonic within the stream** (a sequence number
or a timestamp-plus-counter), so "newer than" is a cheap comparison. And the server should
send `id` with every event that matters for resumption: since the last event ID persists, an
event without an `id` is not separately resumable.

### Tuning the delay

The server can send `retry: 10000` at any time to change the delay, for example when it is
overloaded and wants clients to back off. EventSource has no backoff with jitter of its own,
so when thousands of clients lose a server at the same moment, they all reconnect after the
same delay, a **thundering herd**. Mitigations are to send a randomised `retry` per client
(say 3 to 8 seconds), to shed load with `503` plus a client that recreates the EventSource
after its own backoff (remember `503` closes it for good), or to use a fetch-based client with
exponential backoff and jitter like the one in the [[b3-websockets]] lesson.

## How it works internally

When you call `new EventSource(url)`, the browser builds a request with `Accept:
text/event-stream`, caching disabled, mode `cors`, and the credentials mode from
`withCredentials`. The network stack opens (or reuses) a connection. When headers arrive, the
browser checks the status and content type; if they pass, it sets `readyState` to `OPEN` and
queues an `open` event.

From then on, bytes are decoded as UTF-8 and fed line by line into the parser you saw above.
The parser keeps a data buffer, an event-type buffer and the last event ID. On each blank line,
it creates a `MessageEvent` and **queues a task** to dispatch it, so your listener runs on the
main thread (or the worker's thread) between other tasks, never in the middle of one.

**Connection limits** are the internal detail most likely to hurt you. Over HTTP/1.1, each SSE
stream occupies a whole TCP connection, and browsers allow about **six connections per origin**,
shared by all tabs of the same browser profile. Seven tabs each holding an SSE stream to the
same HTTP/1.1 origin leave the seventh tab, and every other request to that origin, waiting.
Over [[b3-http2|HTTP/2]], each SSE stream is one stream multiplexed inside a single connection,
and the limit becomes the server's `SETTINGS_MAX_CONCURRENT_STREAMS`, commonly around 100. So
**serve SSE over HTTP/2 or HTTP/3**, and still keep to one stream per tab, ideally one shared
stream per app. A [[b3-shared-workers|SharedWorker]] can own one EventSource and fan its
messages out to every tab.

## In real systems

**Proxy buffering.** Reverse proxies often buffer responses to send them efficiently. For SSE
that means events sit in the proxy until a buffer fills, which looks like "nothing arrives for
a minute, then everything at once". In nginx, disable it for the route with
`proxy_buffering off;` or by sending the response header `X-Accel-Buffering: no`. Response
compression middleware can do the same thing, holding bytes until it has a full block; exclude
`text/event-stream` or flush after every event.

**Idle timeouts and heartbeats.** Load balancers, proxies and corporate firewalls close
connections that have been silent for some time (60 seconds is a common load-balancer default).
A quiet stream should therefore send a **heartbeat** comment such as `: ping` every 15 to 30
seconds. Comments are ignored by the client, so they keep the connection alive at no cost to
your code. Heartbeats also let the server notice dead clients sooner, because a write to a
broken connection eventually fails.

**Fan-out across servers.** Each SSE client is attached to one server process. When an event
happens (a new order, a comment), every process that holds an interested client must hear about
it. The usual design is a [[d5-queue-vs-pubsub|publish/subscribe]] bus such as Redis pub/sub or
Kafka: the code that creates the event publishes it once, and every SSE process subscribes and
writes it to its local clients. Sticky sessions are not required if the replay buffer is shared.

**Authorisation and lifetime.** Authorise the stream when it opens, and filter each event by
what that user may see. Because a stream can live for hours, decide what happens when the
session expires: the server can end the response (the client reconnects and is re-checked), or
send `204`/`401` to stop it.

**Server resources.** A thread-per-request server holds a thread per open stream, which does not
scale to tens of thousands of clients. Event-driven servers (Node.js, Go, Netty, Spring WebFlux,
or virtual threads in Java 21) hold idle connections cheaply.

## Trade-offs and alternatives

| | SSE | WebSocket | Long polling |
|---|---|---|---|
| Direction | Server to client | Both ways | Server to client (per request) |
| Transport | Ordinary HTTP response | Upgraded connection, own framing | Repeated HTTP requests |
| Reconnect and resume | Built in (`Last-Event-ID`) | Write it yourself | Implicit, each request carries a cursor |
| Data | UTF-8 text | Text or binary | Anything HTTP can carry |
| Custom headers from browser | No (EventSource) | No | Yes |

Choose SSE when the server talks and the client listens: notifications, feeds, progress, logs,
live dashboards, streamed AI output. Choose a WebSocket when the client also sends frequent
low-latency messages (chat typing indicators, multiplayer games, collaborative editing) or the
data is binary. Long polling remains a fallback for environments that break streaming. The
detailed comparisons are in [[b3-sse-vs-websockets]] and [[b3-sse-vs-polling]], and typical
applications in [[b3-sse-use-cases]].

## Common mistakes

> [!MISTAKE] Listening only with onmessage
> The server sends `event: update`, and the `onmessage` handler never fires. Named events are
> dispatched under their own type. Use `addEventListener('update', …)`, or drop the `event:`
> field.

- **Forgetting the blank line.** An event ends only at an empty line, so `res.write('data:
  hi\n')` delivers nothing until the next event's blank line, or never. Always end with `\n\n`.
- **Writing a multi-line payload on one `data:` line.** The text after the first newline is
  parsed as a new field and usually ignored. Prefix every line, or send JSON.
- **Assuming EventSource replays missed events.** It only sends `Last-Event-ID`; without a
  server-side replay buffer, events during a disconnect are lost.
- **Returning errors as non-200 responses and expecting retries.** Any non-200 status stops
  reconnection permanently. Use `200` with an error event if the client should keep listening.
- **No heartbeat.** The stream works in development and dies after a minute in production
  behind a load balancer.
- **Not closing.** Opening an EventSource in a component without closing it on unmount leaks
  connections and, on HTTP/1.1, exhausts the per-origin limit.
- **Putting long-lived secrets in the URL.** Query strings are logged; use cookies or a
  short-lived one-time token.

## Interview perspective

**"How does SSE work?"** A strong answer names all of it in a few sentences: a normal `GET`, a
`200` response with `text/event-stream` that stays open, line-based events ending in a blank
line, the `EventSource` client, and automatic reconnection with `Last-Event-ID`.

**"How do you make sure clients do not miss events?"** Give events monotonic ids, keep a shared
replay buffer, replay from `Last-Event-ID` on reconnect, and detect gaps older than the buffer
so the client can resync. Mention that the browser does none of the replay.

**"Why did our SSE updates arrive in bursts in production?"** Proxy buffering or compression.
Show you know `X-Accel-Buffering: no` / `proxy_buffering off`, and flushing.

**"How would you scale SSE to 100,000 clients?"** Event-driven servers, HTTP/2, heartbeats,
pub/sub fan-out across instances, a shared replay store, and randomised `retry` to avoid a
reconnect stampede. Follow-up traps: claiming SSE is bidirectional, or that it supports binary.

## Practice

1. Write the exact bytes a server must send to dispatch one `message` event with the two-line
   payload `first` / `second` and id `9`.
2. Extend the parser above to accept input in arbitrary chunks (keep the incomplete last line in
   a buffer between calls). Test it with a line split across two chunks.
3. Build a Node.js SSE endpoint that keeps a 100-event replay buffer, honours `Last-Event-ID`,
   sends a heartbeat comment every 20 seconds, and sends `event: resync` when the client's id is
   too old.
4. In DevTools, open the Network panel and click an EventSource request. Find the
   EventStream tab, and watch what happens to it when you stop and restart your server.

```quiz
Q: The server sends `event: alert` followed by `data: disk full` and a blank line. The page has only `source.onmessage = …`. What happens?
- [ ] The handler runs with `e.data === 'disk full'`
- [x] Nothing: the event is dispatched with type `alert`, which `onmessage` does not receive
- [ ] The browser fires `error` because the type is unknown
> `onmessage` only receives events of type `message`, which is the type used when no `event:`
> field is present. A named event needs `addEventListener('alert', …)`. Unknown types are not
> errors; they are dispatched and simply have no listener.
```

```quiz
Q: An EventSource receives a `401 Unauthorized` response. What does the browser do?
- [ ] Waits the retry delay and tries again, with `Last-Event-ID`
- [ ] Retries with exponential backoff until a `200` arrives
- [x] Sets `readyState` to `CLOSED`, fires `error`, and never reconnects
> Any status other than `200` (after redirects) fails the connection permanently. Only network
> errors and a response that ends after being open trigger automatic reconnection. To keep
> trying after a `401`, your code must create a new EventSource itself.
```

```quiz
Q: After a reconnect, the browser sends `Last-Event-ID: 41`. Who sends the events with ids 42 to 45 that were published during the outage?
- [ ] The browser, from its local cache of the stream
- [x] The server, if it kept them in a replay buffer
- [ ] Nobody; SSE guarantees they were queued in the TCP connection
> The browser only remembers the id string. The old TCP connection, and anything queued on it,
> is gone. Resumption works only if the server stored recent events and replays the ones newer
> than the given id.
```

## Quick revision {#quick-revision}

- SSE: one `GET`, response `200` + `Content-Type: text/event-stream`, body kept open; server to client only; UTF-8 text.
- Event = lines of `field: value`, ended by a blank line. Fields: `data` (joined with `\n`), `event` (type, default `message`), `id` (last event ID, persists), `retry` (ms).
- `:` starts a comment (heartbeats). One space after the colon is stripped. Unknown fields ignored. No data means no event. Unfinished final event is dropped.
- `new EventSource(url, { withCredentials })`; `readyState` 0/1/2; `open`, `message`, `error`; named events need `addEventListener(type)`; `close()` stops for good.
- No custom headers, no POST, no body: use cookies or short-lived URL tokens, or a `fetch` stream parser.
- Lost connection or network error: reconnect after the retry delay and send `Last-Event-ID`. Non-200 or wrong content type: `CLOSED`, no retry (`204` is the clean off switch).
- Replay of missed events is the server's job: monotonic ids, shared bounded buffer, resync on gaps.
- Production: disable proxy buffering (`X-Accel-Buffering: no`), heartbeat every 15–30 s, HTTP/2 to avoid the 6-connections-per-origin limit, pub/sub fan-out, randomised `retry`.

## Key takeaways {#key-takeaways}

- SSE is server push built from an ordinary HTTP response that never ends, which is why it works with existing HTTP infrastructure, cookies and CORS.
- The format is tiny but strict: every event needs a blank line after it, every payload line needs `data:`, and named events need their own listeners.
- EventSource gives you reconnection and `Last-Event-ID` for free, but replaying missed events must be built on the server.
- A non-200 response stops an EventSource permanently; network loss does not.
- In production, the failures come from the path between client and server: buffering proxies, idle timeouts and HTTP/1.1 connection limits.
- When you need headers, POST or custom backoff, read the stream with `fetch` and parse it yourself.
