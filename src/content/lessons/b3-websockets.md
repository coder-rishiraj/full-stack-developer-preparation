---
summary: A WebSocket is one long-lived connection on which the browser and the server can each send messages whenever they like. You will learn how the connection is opened from an HTTP request, how the browser API works, how text and binary messages travel as frames, and how to keep a connection alive across real-world network failures.
difficulty: intermediate
minutes: 75
objectives:
  - Explain the problem WebSockets solve that ordinary HTTP request/response cannot
  - Trace the opening handshake, including how Sec-WebSocket-Accept is derived from Sec-WebSocket-Key
  - Use the browser WebSocket API correctly, including readyState, close codes and bufferedAmount
  - Choose between text and binary messages and decode binary data with ArrayBuffer and DataView
  - Design a reconnection strategy with exponential backoff, jitter, heartbeats and resumption
---

## Introduction

A chat app needs to show a new message the moment someone sends it. With plain HTTP the browser can only *ask*: it sends a request, the server answers, and the exchange is over. The server has no way to speak first. If the browser wants to know about new messages, it has to keep asking — and most of those questions get the answer "nothing new".

A **WebSocket** removes that limitation. The browser opens one connection, and from then on both sides can send **messages** at any moment, in either direction, without a new request for each one. That property is called **full duplex**: like a phone call, both parties can talk, rather than taking turns like letters. The protocol is defined in RFC 6455 (2011), and the browser side is the `WebSocket` interface in the WHATWG WebSockets Standard.

You find WebSockets behind chat, multiplayer games, collaborative editors, live dashboards, trading screens and notification feeds. As a frontend engineer you need to know how the connection is set up (so you can debug a failing handshake), how the API behaves (so messages are not silently lost), how data is shaped on the wire (text or binary), and — the part most tutorials skip — what to do when the connection drops, which on real networks it always eventually does.

This lesson covers the protocol and the API. The comparison with polling is in [[b3-ws-vs-http]], security in [[b3-ws-security]], and when to pick WebSockets at all in [[b3-ws-use-cases]].

## Before you start

- **HTTP requests and headers** — a WebSocket starts life as an HTTP/1.1 request. See [[b3-http-headers]] and [[b3-http-versions]].
- **TCP and TLS** — a WebSocket is a long-lived TCP connection, usually wrapped in TLS. See [[b3-tcp-tls-handshake]].
- **The event loop** — WebSocket events are queued as tasks like any other callback. See [[b3-browser-event-loop]].
- **ArrayBuffer and typed arrays** — needed for binary messages. See [[b1-arraybuffer]].
- **Origins** — the handshake carries an `Origin` header. See [[b3-same-origin]].

## The intuition

Think of HTTP as a shop counter. You walk up, ask a question, get an answer, walk away. If you want to know when your order is ready, you have to walk back and ask again — and the shopkeeper cannot call after you.

A WebSocket is that same shop handing you a walkie-talkie. You get it by asking at the counter once (the **handshake**, an ordinary HTTP request that asks to *upgrade* the connection). After that, either side presses the button and talks whenever there is something to say. The channel stays open until someone says "over and out" (a **close frame**) or the batteries die (the network drops).

The analogy breaks in one useful place: a walkie-talkie tells you immediately when the other side goes silent forever, and a TCP connection does not. A WebSocket can look open for minutes after the network under it has died. That is why heartbeats and reconnection are part of the design, not an afterthought.

## The connection lifecycle

Every WebSocket goes through the same four states, exposed as `ws.readyState`:

| Value | Constant | Meaning |
|---|---|---|
| `0` | `WebSocket.CONNECTING` | Handshake in progress; `send()` throws |
| `1` | `WebSocket.OPEN` | Messages can flow both ways |
| `2` | `WebSocket.CLOSING` | A close frame was sent or received; waiting for the other side |
| `3` | `WebSocket.CLOSED` | Done. A socket never reopens; you create a new one |

```mermaid title="One WebSocket from open to close"
sequenceDiagram
  participant B as Browser
  participant S as Server
  B->>S: "GET /chat (Upgrade: websocket)"
  S-->>B: "101 Switching Protocols"
  Note over B,S: "readyState OPEN: frames in both directions"
  B->>S: "text frame {type: join}"
  S-->>B: "text frame {type: message}"
  S-->>B: "ping"
  B->>S: "pong (sent automatically)"
  B->>S: "close frame 1000"
  S-->>B: "close frame 1000"
  Note over B,S: "TCP connection closed"
```

The rest of the lesson walks through each stage in order: the handshake, the API you use while the socket is open, the messages themselves, and what happens when the connection ends without your permission.

## WebSocket Handshake {#b3-ws-handshake}

The **WebSocket handshake** is the HTTP exchange that turns an ordinary HTTP connection into a WebSocket connection. The browser sends a normal-looking HTTP/1.1 `GET` request asking the server to switch protocols; if the server agrees, it answers with status `101 Switching Protocols`, and from the next byte onward the same TCP connection carries WebSocket frames instead of HTTP.

Why start with HTTP at all? Because it lets WebSockets reuse everything the web already has: ports 80 and 443 (which firewalls leave open), URLs, cookies, TLS certificates, load balancers and reverse proxies that understand HTTP. A brand-new protocol on its own port would be blocked by many corporate networks.

### The request

When page code runs `new WebSocket('wss://chat.example.com/rooms/42')`, the browser opens a TLS connection to `chat.example.com:443` and sends:

```http
GET /rooms/42 HTTP/1.1
Host: chat.example.com
Upgrade: websocket
Connection: Upgrade
Sec-WebSocket-Key: dGhlIHNhbXBsZSBub25jZQ==
Sec-WebSocket-Version: 13
Origin: https://app.example.com
Sec-WebSocket-Protocol: chat.v2, chat.v1
Sec-WebSocket-Extensions: permessage-deflate; client_max_window_bits
Cookie: session=abc123
```

Each header has a job:

- `Upgrade: websocket` and `Connection: Upgrade` ask to switch this connection to another protocol. `Connection: Upgrade` tells any intermediary that the `Upgrade` header applies to this hop only.
- `Sec-WebSocket-Key` is 16 random bytes, Base64-encoded, chosen fresh for each connection.
- `Sec-WebSocket-Version: 13` is the only version in use; it is the RFC 6455 version.
- `Origin` is set by the browser, and page scripts cannot change it. The server uses it to decide whether this page may connect at all — see [[b3-ws-security]].
- `Sec-WebSocket-Protocol` lists the **subprotocols** the page offered in the constructor's second argument, in preference order. A subprotocol is the application-level message format the two sides agree to speak, such as `graphql-transport-ws` or `mqtt`.
- `Sec-WebSocket-Extensions` offers protocol extensions. The common one is `permessage-deflate` (RFC 7692), which compresses each message.
- `Cookie` is attached exactly as for any request to that host, subject to the usual `SameSite` and partitioning rules ([[b3-cookie-samesite]]).

Headers starting with `Sec-` are **forbidden request headers**: page JavaScript cannot set them, so a server can trust that a browser, not a script with `fetch`, produced them. The same goes for the reverse — the browser `WebSocket` constructor gives you *no* way to add your own headers such as `Authorization`. Only the URL and the subprotocol list are under your control. This single limitation shapes how WebSocket authentication is done.

### The response

A server that accepts replies:

```http
HTTP/1.1 101 Switching Protocols
Upgrade: websocket
Connection: Upgrade
Sec-WebSocket-Accept: s3pPLMBiTxaQ9kYGzzhZRbK+xOo=
Sec-WebSocket-Protocol: chat.v2
Sec-WebSocket-Extensions: permessage-deflate
```

The server picks *one* subprotocol from the client's list (or none) and the extensions it supports. After the browser checks this response, `ws.protocol` reads `"chat.v2"` and `ws.extensions` reads `"permessage-deflate"`. If the server names a subprotocol the client never offered, the browser fails the connection.

Any status other than `101` — a `401`, `403`, `404` or `500` — means the handshake failed. The page does not see that status code: it gets an `error` event and then a `close` event with code `1006`. The real status is visible only in the DevTools Network panel (filter by "WS" or "Socket"). This is deliberate: exposing it would let pages probe servers they are not allowed to read.

### How Sec-WebSocket-Accept is computed

The server takes the client's key, appends a fixed GUID from the RFC, hashes the result with SHA-1 and Base64-encodes the hash:

```js title="accept.mjs"
import { createHash } from 'node:crypto';

// The fixed GUID from RFC 6455, section 1.3
const GUID = '258EAFA5-E914-47DA-95CA-C5AB0DC85B11';

function acceptFor(key) {
  return createHash('sha1').update(key + GUID).digest('base64');
}

// The sample key used in RFC 6455
console.log(acceptFor('dGhlIHNhbXBsZSBub25jZQ=='));
```

```output
s3pPLMBiTxaQ9kYGzzhZRbK+xOo=
```

This runs in Node 22 and prints the value the RFC gives for its sample key. The browser does the same calculation and rejects the connection if the answer does not match.

It is easy to mistake this for security. It is not: anyone can compute it, and SHA-1's weaknesses do not matter here. The key/accept pair proves only that the server *understood the WebSocket protocol* — that the `101` came from a WebSocket-aware server, not from an ordinary HTTP server or a caching proxy replaying an old response. Authentication and authorisation are separate jobs.

### Through proxies and over HTTP/2

The `Upgrade` mechanism belongs to HTTP/1.1. HTTP/2 and HTTP/3 have no `Upgrade` header, so RFC 8441 (HTTP/2) and RFC 9220 (HTTP/3) define an **extended CONNECT** request that opens a WebSocket as one stream of a multiplexed connection. Support depends on both browser and server; when it is missing, the browser opens a separate HTTP/1.1 connection for the WebSocket. From page code both look identical.

Reverse proxies need to be told to pass the upgrade through. In nginx, for example, the proxied location must set `proxy_http_version 1.1` and forward the `Upgrade` and `Connection` headers; without that the upstream never sees the upgrade request and the browser sees a failed handshake. Proxies and load balancers also close connections that are idle for too long (nginx's `proxy_read_timeout` and AWS Application Load Balancer's idle timeout both default to 60 seconds), which is one reason applications send heartbeats.

> [!INTERVIEW] "What happens when you call new WebSocket(url)?"
> Walk the layers: DNS and TCP (and TLS for `wss://`), then an HTTP/1.1 `GET` with `Upgrade: websocket`, a random `Sec-WebSocket-Key` and the browser-set `Origin`; the server checks origin and authentication, answers `101` with `Sec-WebSocket-Accept` = Base64(SHA-1(key + GUID)); the browser verifies it, `readyState` becomes `OPEN`, `open` fires, and the connection now carries frames. Mention that the page cannot add headers and never sees a non-101 status.

## WebSocket API (send / close / events) {#b3-ws-api}

The **WebSocket API** is the browser interface for one connection: a constructor that starts the handshake, a `send()` method, a `close()` method, four events and a handful of read-only properties. It is small, but each part has rules that cause real bugs when ignored.

### Opening a connection

```js
const ws = new WebSocket('wss://chat.example.com/rooms/42', ['chat.v2', 'chat.v1']);
```

The first argument is the URL. Use `wss://` (WebSocket over TLS) everywhere except local development; an `https:` page is blocked from opening `ws://` as mixed content. Recent versions of the standard also accept `http:` and `https:` URLs and convert them to `ws:` and `wss:`, and relative URLs resolve against the page, but older browsers throw on those — writing `wss://` explicitly works everywhere. A URL with any other scheme, or with a fragment (`#...`), makes the constructor throw a `SyntaxError` synchronously.

The optional second argument is a string or array of subprotocols. The constructor returns immediately with `readyState === 0`; the handshake happens in the background.

### Events

A socket fires four events. You can use either `ws.onopen = ...` properties or `addEventListener`.

- **`open`** — the handshake succeeded. Now `send()` works.
- **`message`** — one complete message arrived. `event.data` is a string for text messages, and a `Blob` or `ArrayBuffer` for binary ones (see [[b3-ws-binary-messages]]).
- **`error`** — something went wrong. The event carries *no* detail: no status code, no reason. It is always followed by `close`, so put recovery logic in the `close` handler.
- **`close`** — the connection is finished. The `CloseEvent` has `code`, `reason` and `wasClean` (true if both sides exchanged close frames).

Events are tasks on the event loop ([[b3-browser-event-loop]]). A long-running synchronous handler delays every later message, and messages are delivered strictly in the order the server sent them.

```js title="chat-client.js"
const ws = new WebSocket('wss://chat.example.com/rooms/42');

ws.addEventListener('open', () => {
  ws.send(JSON.stringify({ type: 'join', name: 'ana' }));
});

ws.addEventListener('message', (event) => {
  const msg = JSON.parse(event.data);
  if (msg.type === 'chat') renderMessage(msg);
});

ws.addEventListener('close', (event) => {
  console.log(`closed: code=${event.code} clean=${event.wasClean} reason=${event.reason}`);
});
```

This is a browser fragment: it needs a real server and a `renderMessage` function from the surrounding app, so it was not run here. The pattern — send only after `open`, parse inside `message`, decide what to do in `close` — is the backbone of every client.

### send()

`ws.send(data)` accepts a string (sent as a text message, encoded as UTF-8) or binary data: an `ArrayBuffer`, a typed array or `DataView`, or a `Blob`. Its behaviour depends on the state:

| State | What `send()` does |
|---|---|
| `CONNECTING` | Throws `InvalidStateError`. The classic bug: calling `send()` right after the constructor |
| `OPEN` | Queues the data for transmission and returns at once |
| `CLOSING` / `CLOSED` | Silently discards the data (it still adds to `bufferedAmount`) |

The silent discard is the dangerous one: messages sent during a disconnect vanish without any error. A client that cares about delivery keeps its own outgoing queue and flushes it on `open`, as the reconnection example later does.

`send()` never blocks. The data goes into a buffer, and `ws.bufferedAmount` reports how many bytes are queued but not yet handed to the network. If you send faster than the connection can carry — uploading a file in chunks, streaming sensor data on a slow mobile link — that number grows without limit and memory with it. Checking it is the API's only form of **backpressure**:

```js
function sendWhenDrained(ws, chunk, highWater = 1_000_000) {
  if (ws.bufferedAmount > highWater) {
    // Too much queued: try again shortly instead of piling on more
    setTimeout(() => sendWhenDrained(ws, chunk, highWater), 50);
    return;
  }
  ws.send(chunk);
}
```

### close() and close codes

`ws.close(code, reason)` starts the **closing handshake**: the browser sends a close frame, the server replies with its own, and the TCP connection ends. Both arguments are optional. If given, `code` must be `1000` or between `3000` and `4999` (otherwise `InvalidAccessError`), and `reason` must be at most 123 bytes of UTF-8 (otherwise `SyntaxError`). The 3000–3999 range is for registered libraries and frameworks; 4000–4999 is free for your application, for example `4001` for "session expired".

The codes you meet most often in `CloseEvent.code`:

| Code | Meaning | Typical reaction |
|---|---|---|
| `1000` | Normal closure | Do not reconnect |
| `1001` | Going away (server shutting down, or the page navigating) | Reconnect |
| `1006` | Abnormal: connection lost without a close frame. Never sent on the wire; the browser reports it locally | Reconnect with backoff |
| `1008` | Policy violation (for example, failed authorisation) | Do not blindly retry; re-authenticate |
| `1009` | Message too big | Fix the sender |
| `1011` | Server hit an unexpected error | Reconnect with backoff |
| `1012` / `1013` | Service restart / try again later | Reconnect, preferably after a delay |
| `1015` | TLS handshake failed (local only, like 1006) | Usually a certificate problem |

### Properties worth knowing

`url`, `protocol` (the agreed subprotocol, empty if none), `extensions`, `readyState`, `bufferedAmount` and `binaryType`. There is no `ping()` method: browsers answer protocol-level pings from the server automatically, but a page cannot send one, which is why applications define their own heartbeat message.

> [!NOTE] Pages with open sockets and the back/forward cache
> Browsers keep recently left pages frozen in the back/forward cache so the Back button is instant. An open WebSocket has historically made a page ineligible for that cache in Chromium. Closing the socket in a `pagehide` handler and reopening it on `pageshow` keeps the page eligible.

A newer, promise-and-stream based interface, `WebSocketStream`, adds real backpressure through the Streams API. At the time of writing it is available only in Chromium-based browsers, so production code still uses `WebSocket`.

## Messages and frames

Before looking at text versus binary, it helps to see what actually crosses the wire after the handshake. The protocol sends **frames**, and one or more frames form a **message**. Your code only ever sees whole messages; the browser assembles frames for you.

A frame starts with a small header:

| Field | Size | Purpose |
|---|---|---|
| `FIN` | 1 bit | 1 if this is the last frame of the message |
| `RSV1–3` | 3 bits | Reserved for extensions (`permessage-deflate` uses RSV1) |
| opcode | 4 bits | `0x0` continuation, `0x1` text, `0x2` binary, `0x8` close, `0x9` ping, `0xA` pong |
| `MASK` | 1 bit | 1 if the payload is masked; required for client-to-server frames |
| payload length | 7 bits, or 7+16, or 7+64 | Values up to 125 fit in 7 bits; 126 and 127 mean "read a 16- or 64-bit length next" |
| masking key | 0 or 4 bytes | Present only when `MASK` is 1 |

So a frame header is 2 to 14 bytes — compare that with the hundreds of bytes of headers on every HTTP request. Ping, pong and close are **control frames**: they carry at most 125 bytes and are never split.

Every frame from client to server is **masked**: each payload byte is XORed with one of four random key bytes. Masking is not encryption — the key travels in the frame. It exists to stop a malicious page from crafting bytes that a confused intermediary proxy would mistake for an HTTP request and cache (a "cache poisoning" attack found during the protocol's design). Because the page cannot predict the key, it cannot control the bytes on the wire.

```js title="frame.mjs"
// Build a single, final, unmasked text frame (server -> client) for short payloads
function textFrame(text) {
  const payload = new TextEncoder().encode(text);
  if (payload.length > 125) throw new Error('this sketch handles only short payloads');
  const frame = new Uint8Array(2 + payload.length);
  frame[0] = 0b1000_0000 | 0x1; // FIN = 1, opcode 0x1 (text)
  frame[1] = payload.length;     // MASK = 0, 7-bit length
  frame.set(payload, 2);
  return frame;
}

// Mask a client payload: byte i is XORed with mask key byte i % 4
function mask(payload, key) {
  return payload.map((b, i) => b ^ key[i % 4]);
}

const hex = (bytes) => [...bytes].map((b) => b.toString(16).padStart(2, '0')).join(' ');

console.log(hex(textFrame('Hi')));
const key = Uint8Array.of(0x37, 0xfa, 0x21, 0x3d);
const masked = mask(new TextEncoder().encode('Hello'), key);
console.log(hex(masked));
console.log(new TextDecoder().decode(mask(masked, key))); // masking twice restores it
```

```output
81 02 48 69
7f 9f 4d 51 58
Hello
```

The first line is a whole WebSocket message in four bytes: `0x81` (FIN set, text opcode), `0x02` (length 2), then `H` and `i`. The masked bytes `7f 9f 4d 51 58` match the example in RFC 6455 section 5.7, and XORing with the same key again restores the text. You never write this code in a browser — it is what the browser and server libraries do for you — but it explains why WebSocket messages are so cheap.

## Binary & Text Messages {#b3-ws-binary-messages}

A WebSocket message is either **text** or **binary**, decided by the opcode of its first frame. A text message must be valid UTF-8 and arrives in JavaScript as a string. A binary message is raw bytes and arrives as a `Blob` or an `ArrayBuffer`. Choosing the right kind, and decoding binary data correctly, is what this section covers.

### Text messages and JSON

Most applications send JSON in text messages. It is readable in DevTools, easy to debug, and every language parses it:

```js
ws.send(JSON.stringify({ type: 'chat', roomId: '42', text: 'hello' }));

ws.onmessage = (event) => {
  const msg = JSON.parse(event.data); // throws on malformed input — guard it in real code
  handlers[msg.type]?.(msg);
};
```

Two habits keep this manageable. First, give every message a **`type` field** (an envelope) so one `message` handler can route to the right code. Second, validate incoming data before trusting it, as [[b3-ws-security]] shows — a `JSON.parse` that throws inside an event handler is an uncaught error, and a field with the wrong type can crash rendering.

Text is UTF-8 on the wire, so the size in bytes is not the string's `length`. `'héllo'.length` is 5, but its UTF-8 encoding is 6 bytes, because `é` takes two. Size limits on servers (and the 123-byte close reason limit) count bytes.

### Binary messages

Pass an `ArrayBuffer`, a typed array, a `DataView` or a `Blob` to `send()` and the browser sends a binary message. For a typed array, only the bytes the view covers are sent, not the whole underlying buffer.

On receipt, the `binaryType` property decides what `event.data` is:

- `'blob'` (the default) — a `Blob`: an immutable chunk of bytes that may be kept off the JavaScript heap. Reading it is asynchronous (`await event.data.arrayBuffer()`), which can reorder processing if you are careless. Good for large payloads you will save or display, such as images.
- `'arraybuffer'` — an `ArrayBuffer` you can read synchronously with a `DataView` or typed array. The usual choice for protocols you parse yourself.

Set it before messages arrive, usually right after constructing: `ws.binaryType = 'arraybuffer'`. Text messages are always strings regardless of this setting, so a handler that receives both checks `typeof event.data === 'string'`.

### Encoding a binary protocol

Binary pays off when messages are small, frequent and structured — game positions, sensor readings, audio. Here a player-position update is packed into 11 bytes with a `DataView` ([[b1-arraybuffer]], [[b2-typed-arrays]]):

```js title="binary.mjs"
// An 11-byte position update: [type u8][playerId u16][x f32][y f32]
function encodePosition(playerId, x, y) {
  const buf = new ArrayBuffer(11);
  const view = new DataView(buf);
  view.setUint8(0, 1);               // message type 1 = position
  view.setUint16(1, playerId);       // big-endian by default
  view.setFloat32(3, x);
  view.setFloat32(7, y);
  return buf;
}

function decode(buf) {
  const view = new DataView(buf);
  const type = view.getUint8(0);
  if (type !== 1) throw new Error(`unknown type ${type}`);
  return { playerId: view.getUint16(1), x: view.getFloat32(3), y: view.getFloat32(7) };
}

const bytes = encodePosition(42, 10.5, -3.25);
console.log(bytes.byteLength);
console.log(decode(bytes));

const json = JSON.stringify({ type: 'position', playerId: 42, x: 10.5, y: -3.25 });
console.log(new TextEncoder().encode(json).length);
console.log(new TextEncoder().encode('héllo').length, 'héllo'.length);
```

```output
11
{ playerId: 42, x: 10.5, y: -3.25 }
52
6 5
```

The same update as JSON is 52 bytes, nearly five times larger, and must be parsed character by character. At 20 updates a second for 100 players, that difference is real bandwidth. The costs are just as real: both sides must agree exactly on the layout and byte order (`DataView` defaults to big-endian; pass `true` as the last argument for little-endian), `float32` loses precision compared with JavaScript's 64-bit numbers (10.5 and -3.25 happen to be exact), and nothing is readable in DevTools. Changing the format means versioning it.

Between hand-packed bytes and JSON sit schema formats such as Protocol Buffers, MessagePack and CBOR, which give compact binary with generated encoders. They are the usual production choice when JSON becomes too large.

### Compression and fragmentation

With `permessage-deflate` negotiated, each message is compressed, which shrinks repetitive JSON a great deal. Compression costs CPU and memory per connection on the server, and mixing compression with secrets an attacker can influence can leak data through compressed sizes, so some servers disable it.

Large messages may be **fragmented** into several frames (the first with the real opcode, the rest with opcode `0x0`, the last with `FIN` set). The browser reassembles them before firing `message`, so you cannot stream a single huge message with the classic API; split big uploads into many application-level messages instead.

## Reconnection Strategies {#b3-ws-reconnection}

A **reconnection strategy** is the logic a client uses to restore a WebSocket after it closes unexpectedly — when to try again, how long to wait, how to tell a dead connection from a quiet one, and how to recover what was missed. The browser does none of this: once `readyState` is `CLOSED`, that object is finished, and you must create a new `WebSocket`.

Connections drop all the time: phones switch from Wi-Fi to cellular, laptops sleep, servers are deployed, load balancers recycle, proxies cut idle connections. A real-time feature without reconnection works in the demo and fails for users.

### Decide whether to reconnect

The `close` event's code tells you why the socket closed. A `1000` that *your* code initiated means "stop". A `1001`, `1006`, `1011`, `1012` or `1013` means "something went wrong; try again". An application code such as `4001 session expired`, or a `1008` policy violation, means "retrying with the same credentials will fail again"; fetch a new token first or show the user a message. Treating every close the same way is how clients end up hammering a server that keeps rejecting them.

### Exponential backoff with jitter

Retrying immediately in a tight loop is the worst option: if the server is down, every client hammers it, and when it comes back all of them reconnect in the same instant — a **thundering herd** that can knock it over again. The standard answer combines two ideas:

1. **Exponential backoff** — double the maximum wait after each failed attempt (0.5 s, 1 s, 2 s, 4 s …), up to a ceiling such as 30 s.
2. **Jitter** — wait a *random* time up to that maximum, so clients that disconnected together spread out instead of retrying in lockstep. Picking uniformly from zero to the cap is called "full jitter".

```js title="backoff.mjs"
// Exponential backoff with "full jitter": wait a random time in [0, cap]
function backoffDelay(attempt, { base = 500, max = 30_000, random = Math.random } = {}) {
  const cap = Math.min(max, base * 2 ** attempt);
  return Math.round(random() * cap);
}

// A fixed "random" so the output is repeatable; real code uses Math.random
const fixed = () => 0.6;
for (let attempt = 0; attempt < 8; attempt++) {
  const cap = Math.min(30_000, 500 * 2 ** attempt);
  console.log(`attempt ${attempt}: cap ${cap} ms, wait ${backoffDelay(attempt, { random: fixed })} ms`);
}
```

```output
attempt 0: cap 500 ms, wait 300 ms
attempt 1: cap 1000 ms, wait 600 ms
attempt 2: cap 2000 ms, wait 1200 ms
attempt 3: cap 4000 ms, wait 2400 ms
attempt 4: cap 8000 ms, wait 4800 ms
attempt 5: cap 16000 ms, wait 9600 ms
attempt 6: cap 30000 ms, wait 18000 ms
attempt 7: cap 30000 ms, wait 18000 ms
```

Reset the attempt counter only after a connection has *opened* (some teams wait until it has stayed open for a few seconds, so a server that accepts and immediately drops does not reset the backoff).

### A reconnecting client

The class below wraps the browser API with backoff, a "deliberate close" flag, and an outgoing queue so messages sent while disconnected are not silently discarded. The socket constructor is passed in, so the same code runs in Node with a fake socket that fails twice and then connects:

```js title="reconnect.mjs"
// A reconnecting client. The socket constructor is injected so this file runs
// anywhere; in a browser you pass the real WebSocket.
class ReconnectingSocket {
  constructor(url, { Socket, onMessage, log = console.log }) {
    Object.assign(this, { url, Socket, onMessage, log });
    this.attempt = 0;
    this.queue = [];        // messages sent while disconnected
    this.stopped = false;
    this.connect();
  }

  connect() {
    const ws = new this.Socket(this.url);
    this.ws = ws;
    ws.onopen = () => {
      this.log(`open after ${this.attempt} retries`);
      this.attempt = 0;     // reset only once a connection really succeeded
      while (this.queue.length) ws.send(this.queue.shift());
    };
    ws.onmessage = (e) => this.onMessage(e.data);
    ws.onclose = (e) => {
      if (this.stopped || e.code === 1000) return;   // a deliberate close
      const cap = Math.min(30_000, 500 * 2 ** this.attempt);
      const delay = Math.round(Math.random() * cap);
      this.attempt++;
      this.log(`closed (${e.code}), retry #${this.attempt} within ${cap} ms`);
      setTimeout(() => this.connect(), delay);
    };
  }

  send(data) {
    if (this.ws.readyState === 1) this.ws.send(data);
    else this.queue.push(data);
  }

  close() {
    this.stopped = true;
    this.ws.close(1000, 'client done');
  }
}

// Fake server behaviour: the first two connection attempts fail, the third works.
let attempts = 0;
class FakeSocket {
  constructor() {
    this.readyState = 0;
    const ok = ++attempts >= 3;
    setTimeout(() => {
      if (ok) {
        this.readyState = 1;
        this.onopen();
      } else {
        this.readyState = 3;
        this.onclose({ code: 1006 });   // abnormal closure: no close frame
      }
    }, 10);
  }
  send(data) { console.log('sent', data); }
  close(code) { this.readyState = 3; console.log('closed by client with', code); }
}

const client = new ReconnectingSocket('wss://chat.example/ws', {
  Socket: FakeSocket,
  onMessage: (m) => console.log('got', m),
});
client.send('{"type":"hello"}');        // queued: not connected yet
setTimeout(() => client.close(), 5_000);
```

```output
closed (1006), retry #1 within 500 ms
closed (1006), retry #2 within 1000 ms
open after 2 retries
sent {"type":"hello"}
closed by client with 1000
```

Step by step: the constructor connects at once; the first two fake sockets report `1006`, so the client waits a random time under 500 ms, then under 1000 ms; the third opens, the counter resets, and the `hello` that was queued before any connection existed is finally sent. The delays are random, but the printed order is fixed because each retry starts only after the previous close. In production, keep the queue bounded, and only queue messages that still make sense later — a "typing…" indicator from a minute ago should be dropped, not replayed.

### Detecting dead connections: heartbeats

When a network dies silently — a laptop lid closes, a NAT router forgets the mapping — no close frame arrives, and TCP may not notice for many minutes. The socket stays `OPEN` while every `send()` goes nowhere. The fix is a **heartbeat**: the application sends a small message (for example `{"type":"ping"}`) every 20–30 seconds and expects a reply. If none arrives within a timeout, the client calls `close()` and starts reconnecting itself. Heartbeats also keep proxies and load balancers from cutting the connection for idleness. Servers commonly use protocol-level ping frames for their side; the browser answers those automatically, but because a page cannot send them, client-side detection needs an application message.

### Using browser signals

The browser knows things your timer does not. The `online` event is a good moment to retry at once instead of waiting out a long backoff. `offline` means retrying is pointless until it changes (but `navigator.onLine === true` only means "some network interface is up", not "the server is reachable"). When a hidden tab becomes visible again (`visibilitychange`), timers that were throttled while it was in the background may have stalled, so check the socket's health then.

### Resuming without losing data

Reconnecting restores the *pipe*, not the messages that flowed while it was down. Two techniques close the gap:

- **Resume from a position.** The server gives every event a sequence number or id. The client remembers the last one it processed and, after reconnecting, sends `{"type":"resume","after":1841}`; the server replays what was missed from a buffer or database. If the gap is too old, the server says so and the client reloads full state over HTTP.
- **Idempotent sends.** The client gives each outgoing message a unique id. If it resends after a reconnect because it never saw an acknowledgement, the server recognises the duplicate and ignores it.

Also re-authenticate (tokens may have expired during the outage) and re-subscribe: a new connection on the server knows nothing about the rooms or channels the old one had joined.

> [!MISTAKE] Reconnecting from inside onerror and onclose
> `error` is always followed by `close`. Scheduling a reconnect in both handlers starts two connections for every drop, and with backoff they multiply. Reconnect from `close` only.

## How it works internally

On the browser side, the network stack (in Chromium, the network service process) owns the TCP/TLS connection, performs the handshake, unmasks nothing (server frames are not masked), reassembles fragmented frames, decompresses `permessage-deflate`, validates UTF-8 for text messages and answers pings. Only complete, validated messages are posted to the page's event loop as `message` tasks. If the server sends invalid UTF-8 in a text frame, the browser fails the connection with code `1007`.

On the server side, every open socket is a live TCP connection with memory for buffers, possibly a compression context, and application state such as the user's subscriptions. That is the central operational cost: a stateless HTTP server forgets a client after each response, whereas a WebSocket server holds tens or hundreds of thousands of connections at once. It also means that with several servers, a message for "room 42" may originate on a different machine from the one holding the recipients' sockets, so servers share events through a publish/subscribe system such as Redis or a message broker. [[d6-websocket-scaling]] covers that architecture, and [[c4-sticky-sessions]] covers routing a client back to the same server.

## In real systems

Libraries wrap the raw API because the same features are needed everywhere. Socket.IO adds reconnection, rooms, acknowledgements and a fallback to long polling, but it speaks its own protocol, so a Socket.IO client cannot talk to a plain WebSocket server. GraphQL subscriptions run over WebSockets using the `graphql-transport-ws` subprotocol. Managed services (Pusher, Ably, AWS API Gateway WebSocket APIs) hold the connections for you and let your backend publish over HTTP.

In React applications, keep one connection per app (in a context or a module-level singleton), not one per component; open it in an effect and close it in that effect's cleanup, or React 19's Strict Mode double-invocation in development will show you a second connection.

## Common mistakes

- **Calling `send()` before `open`.** It throws `InvalidStateError`. Send from the `open` handler or through a queue.
- **Assuming the socket reconnects itself.** It never does. A `CLOSED` socket is finished.
- **Looking for error details in `onerror`.** There are none by design; use DevTools to see the handshake status, and the `close` event's code in code.
- **Ignoring `bufferedAmount`.** Sending large or rapid data without checking it can grow memory without bound.
- **Treating a quiet socket as healthy.** Without a heartbeat, a dead connection can look open for minutes.
- **Forgetting to re-subscribe after reconnecting.** The new server-side connection has no memory of the old one.

## Interview perspective

Common questions are "what happens during the handshake", "how is a WebSocket different from HTTP", "how would you reconnect" and "how do you scale WebSocket servers". Strong answers are layered: the HTTP `Upgrade` and `101`, the key/accept check and what it does *not* prove, frames with 2–14 byte headers and client masking, the four `readyState` values, and the gap that reconnection must fill (backoff with jitter, heartbeats, resume ids, re-auth). A good follow-up to anticipate: "why can't I send an Authorization header?" — the browser API does not allow custom headers, so authentication uses cookies plus an origin check, a short-lived ticket in the URL, or a token in the first message ([[b3-ws-security]]). See also [[b3-interview-websockets-sse]].

## Practice

1. Open any site that uses WebSockets (many chat and trading sites do), open DevTools → Network → filter "Socket", select the connection and find the `101` response, `Sec-WebSocket-Accept` and the Messages tab.
2. Extend `ReconnectingSocket` with a heartbeat: send `{"type":"ping"}` every 25 s and force-close if no `pong` arrives within 10 s. Make sure the timers are cleared on close.
3. Add a resume protocol: store the last received `seq` and send it after reconnecting.
4. Write a decoder for a binary message `[type u8][count u16][count × float32]` and decide what it should do with a truncated buffer.

```quiz
Q: What does a correct Sec-WebSocket-Accept header prove to the browser?
- [ ] That the server is who it claims to be
- [x] That the server understood the WebSocket handshake rather than replaying a generic HTTP response
- [ ] That the client is authenticated
- [ ] That the connection is encrypted
> The accept value is Base64(SHA-1(key + fixed GUID)), which anyone can compute, so it proves nothing about identity or authentication. It only shows that whoever answered processed this particular WebSocket request. Server identity and encryption come from TLS in `wss://`.
```

```quiz
Q: A page calls `ws.send('hi')` on the line right after `new WebSocket(url)`. What happens?
- [ ] The message is queued and sent once the connection opens
- [x] `send()` throws an InvalidStateError because readyState is still CONNECTING
- [ ] The message is silently discarded
- [ ] The constructor waits for the handshake, so the send succeeds
> The constructor returns immediately with `readyState === 0`. Sending in `CONNECTING` throws. Silent discarding is what happens in `CLOSING` and `CLOSED`, which is a different, quieter bug.
```

```quiz
Q: Why add random jitter to exponential backoff?
- [ ] To make each individual retry faster
- [ ] Because browsers throttle timers with exact delays
- [x] So clients disconnected at the same moment do not all retry at the same moment and overload the server
- [ ] To hide the reconnect from the user
> Backoff alone keeps clients synchronised: everyone who dropped at time T retries at T+0.5 s, T+1.5 s, and so on, together. Randomising each wait spreads the load. It does not make a single retry faster; on average it waits half the cap.
```

```quiz
Q: A `close` event arrives with code 1006. What does it tell you?
- [ ] The server sent a close frame with code 1006
- [ ] The client closed the socket normally
- [x] The connection ended without a close frame, for example because the network dropped or the handshake failed
- [ ] The message was too big
> 1006 is reserved and never appears on the wire; the browser reports it when no close frame was received. That covers lost networks, crashed servers and failed handshakes alike, which is why it is the usual trigger for a backoff reconnect.
```

## Quick revision {#quick-revision}

- WebSocket = one long-lived, full-duplex connection; both sides send messages any time. RFC 6455 + WHATWG WebSockets Standard.
- Handshake: HTTP/1.1 `GET` with `Upgrade: websocket`, `Connection: Upgrade`, `Sec-WebSocket-Key`, `Sec-WebSocket-Version: 13`, browser-set `Origin`; server answers `101` with `Sec-WebSocket-Accept` = Base64(SHA-1(key + GUID)). Not a security check.
- The browser API cannot set custom headers; only URL and subprotocols. Non-101 status is hidden from the page (error + close 1006).
- HTTP/2 and HTTP/3 use extended CONNECT (RFC 8441 / 9220). Proxies must forward `Upgrade`; idle timeouts often 60 s.
- `readyState` 0–3. `send()` throws in CONNECTING, silently drops in CLOSING/CLOSED. `bufferedAmount` is the only backpressure signal.
- `close(code, reason)`: code 1000 or 3000–4999, reason ≤ 123 bytes. 1006 and 1015 are local-only.
- Frames: FIN, opcode (text 1, binary 2, close 8, ping 9, pong A), 2–14 byte header, client frames masked against proxy cache poisoning.
- Text = UTF-8 string, usually JSON with a `type` envelope. Binary = `Blob` (default) or `ArrayBuffer` via `binaryType`; decode with `DataView`.
- Reconnection: decide by close code, exponential backoff + full jitter, reset after success, app-level heartbeat, `online`/`visibilitychange`, resume by sequence id, idempotent ids, re-auth and re-subscribe.

## Key takeaways {#key-takeaways}

- A WebSocket starts as an HTTP request and becomes a framed, two-way channel on the same connection.
- The handshake proves protocol understanding, not identity; authentication and origin checks are your job.
- The API is small but sharp: wait for `open`, watch `bufferedAmount`, and never rely on `onerror` for detail.
- Use JSON text until size or rate makes binary worthwhile, and version any binary format.
- Every production client needs reconnection with backoff and jitter, heartbeats, and a way to recover missed messages.
