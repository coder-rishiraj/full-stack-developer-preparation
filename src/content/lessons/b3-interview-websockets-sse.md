---
summary: Real-time features such as chat, live dashboards and notifications need the server to send data without waiting for the user to ask. You will learn how short polling, long polling, Server-Sent Events and WebSockets work on the wire, what each costs, and how to choose and harden one for a production feature.
difficulty: intermediate
minutes: 40
objectives:
  - Explain how short polling, long polling, Server-Sent Events and WebSockets deliver server updates
  - Compare them on direction, latency, overhead, reconnection, browser limits and infrastructure needs
  - Read the text/event-stream format and explain how SSE resumes with Last-Event-ID
  - Design reconnection, heartbeats and authentication for a WebSocket client
  - Choose the right transport for scenarios such as notifications, chat, collaborative editing and AI token streaming
---

## Introduction

HTTP was designed as request and response: the client asks, the server answers, done. Many features break that shape. A chat app must show a new message the moment someone else sends it; a stock dashboard must update prices several times a second; a build page must show "deploy finished"; an AI assistant streams its answer token by token. In each case the **server** has new information and the client did not ask at that moment.

There are four standard ways to get server updates into a browser:

- **Short polling** — ask every few seconds: "anything new?"
- **Long polling** — ask, and the server holds the request open until it has something.
- **Server-Sent Events (SSE)** — one long HTTP response that the server keeps writing events into.
- **WebSockets** — upgrade a connection into a persistent, two-way message channel.

None is best in general. The interview question "WebSockets vs SSE vs polling" is really "can you match the transport to the data flow and the infrastructure, and do you know what breaks in production?"

## Before you start

- **HTTP basics** — requests, responses, headers, status codes. See [[b3-fetch]].
- **Promises and async code** — clients handle events asynchronously. See [[b1-async-await]].
- **The event loop** — messages arrive as tasks on the main thread. See [[b3-browser-event-loop]].
- Detailed lessons: [[b3-sse]], [[b3-websockets]], [[b3-sse-vs-polling]] and [[b3-sse-vs-websockets]].

## The intuition

Waiting for a parcel:

- **Short polling** is walking to the door every five minutes to check. Simple, but mostly wasted trips, and the parcel can sit outside for up to five minutes.
- **Long polling** is standing at the door until the courier arrives, taking the parcel, then going back to wait again.
- **SSE** is a subscription: the courier has a key to your mailbox and drops letters in whenever they arrive. You cannot reply through that mailbox; you send replies by normal post (a separate HTTP request).
- **WebSockets** is a phone line kept open: either side can talk at any time.

## Short polling

The client repeats a normal request on a timer:

```js title="short-polling.js"
async function poll() {
  const res = await fetch('/api/notifications?since=' + lastSeenId);
  render(await res.json());
  setTimeout(poll, 5000); // schedule the next request after this one finishes
}
poll();
```

This fragment needs a server, so it is not run here. Using `setTimeout` after each response (not `setInterval`) avoids piling up requests when the server is slow. Short polling works through every proxy, cache and load balancer, needs no special server support, and is easy to reason about. Its costs are **latency** (up to one interval) and **waste** (most responses are "nothing new", each with full HTTP headers and often a database query). It is a good choice for data that changes rarely and tolerates delay: a build status that updates every 30 seconds, or a dashboard that refreshes every minute.

## Long polling

The client sends a request, and the server does not answer until there is news or a timeout (commonly 20–30 seconds) passes. As soon as the client gets a response, it sends the next request. Updates arrive almost immediately, and "empty" responses happen only on timeouts.

The costs move to the server: each waiting client holds an open request, which is fine for event-driven servers (Node.js, Go, Netty) and painful for thread-per-request servers. There is also a gap between one response and the next request where a message must be buffered on the server, so the server needs a cursor (`since=lastId`) to avoid losing messages. Long polling was the backbone of real-time web apps before WebSockets and remains a fallback in libraries such as Socket.IO.

## Server-Sent Events

**Server-Sent Events** use a normal HTTP `GET` whose response has `Content-Type: text/event-stream` and never ends. The server writes events as text; the browser's **`EventSource`** API parses them and dispatches them as DOM events.

```js title="sse-client.js"
const source = new EventSource('/api/prices', { withCredentials: true });

source.onmessage = (e) => console.log('default event', e.data);
source.addEventListener('price', (e) => {
  const { sym, p } = JSON.parse(e.data);
  updateTicker(sym, p);
});
source.onerror = () => {
  // The browser reconnects by itself; readyState is CONNECTING while it retries
  console.log('state', source.readyState);
};
```

This needs a page and a streaming server, so it is not run here.

### The wire format

Each event is a block of `field: value` lines ended by a blank line. `data` lines carry the payload (several are joined with newlines), `event` names the type, `id` sets the last event ID, `retry` sets the reconnection delay in milliseconds, and lines starting with `:` are comments, often sent as keep-alives. A small parser shows the rules ([[b3-sse-event-format]]):

```js title="sse-parse.js"
// Minimal parser for the text/event-stream format used by Server-Sent Events
function parseSse(text) {
  const events = [];
  for (const block of text.split('\n\n')) {
    if (!block.trim()) continue;
    const ev = { event: 'message', data: [], id: undefined };
    for (const line of block.split('\n')) {
      if (line.startsWith(':')) continue; // comment, often a keep-alive
      const i = line.indexOf(':');
      const field = i === -1 ? line : line.slice(0, i);
      let value = i === -1 ? '' : line.slice(i + 1);
      if (value.startsWith(' ')) value = value.slice(1);
      if (field === 'data') ev.data.push(value);
      else if (field === 'event') ev.event = value;
      else if (field === 'id') ev.id = value;
      else if (field === 'retry') ev.retry = Number(value);
    }
    // Per the spec, a block with no data lines dispatches no event
    if (ev.data.length > 0) events.push({ ...ev, data: ev.data.join('\n') });
  }
  return events;
}

const stream =
  'retry: 5000\n\n' +
  ': keep-alive\n\n' +
  'id: 41\nevent: price\ndata: {"sym":"ACME","p":101.5}\n\n' +
  'id: 42\ndata: line one\ndata: line two\n\n';

for (const e of parseSse(stream)) console.log(JSON.stringify(e));
```

```output
{"event":"price","data":"{\"sym\":\"ACME\",\"p\":101.5}","id":"41"}
{"event":"message","data":"line one\nline two","id":"42"}
```

The `retry` block and the comment produce no events: `retry` only changes the reconnection delay, and the comment exists to keep idle proxies from closing the connection. The first real event has a custom type, `price`, so `EventSource` delivers it to `addEventListener('price', …)`, not `onmessage`. The second has two `data` lines joined by a newline. This parser is simplified — the real one also handles `\r\n` line endings and streams input incrementally — but the field rules are the ones browsers follow.

### Reconnection and resuming

If the connection drops, `EventSource` reconnects automatically after the `retry` delay and sends the last seen `id` in a **`Last-Event-ID`** request header. A server that keeps a short history can replay everything after that ID, so the client misses nothing. This built-in resume is SSE's biggest advantage over a hand-written WebSocket client. A server can stop reconnection by answering with a non-200 status or a different content type. See [[b3-sse-reconnection]].

### Limits

- **One direction.** The client sends data with ordinary `fetch` requests.
- **Text only** (UTF-8). Binary data must be encoded, for example as Base64.
- **No custom headers.** `EventSource` cannot set `Authorization`; it sends cookies (with `withCredentials` for cross-origin). Token-based APIs either use cookies, a short-lived token in the URL (which may appear in logs), or a `fetch`-based SSE reader instead of `EventSource`.
- **Connection limits on HTTP/1.1.** Browsers allow about six connections per host over HTTP/1.1, and each open `EventSource` holds one. Several tabs with SSE can exhaust them and stall other requests. HTTP/2 and HTTP/3 multiplex many streams over one connection, which removes this problem, so serve SSE over HTTP/2 or later.
- **Proxy buffering.** Some reverse proxies buffer responses; SSE endpoints must disable buffering (for example `X-Accel-Buffering: no` for nginx) and compression that waits for full chunks.

Good fits: notifications, live feeds and scores, progress of long jobs, log tailing, and streaming AI responses. Many large language model (LLM) APIs stream tokens with the `text/event-stream` format, read with `fetch` and a stream reader so the request can be a `POST` with headers. See [[b3-sse-use-cases]].

## WebSockets

A **WebSocket** starts as an HTTP/1.1 `GET` with `Upgrade: websocket`. If the server agrees, it replies `101 Switching Protocols`, and from then on the TCP connection carries WebSocket **frames** in both directions: text or binary messages, plus control frames (ping, pong, close). Each frame header is only 2–14 bytes, so small, frequent messages are cheap.

```js title="ws-client.js"
const ws = new WebSocket('wss://chat.example/socket');

ws.addEventListener('open', () => {
  ws.send(JSON.stringify({ type: 'join', room: 'general' }));
});
ws.addEventListener('message', (e) => {
  const msg = JSON.parse(e.data);
  if (msg.type === 'chat') addMessage(msg);
});
ws.addEventListener('close', (e) => {
  console.log('closed', e.code, e.reason, 'clean?', e.wasClean);
  scheduleReconnect();
});
```

This needs a WebSocket server, so it is not run here. Use `wss://` (TLS) in production: besides security, encrypted traffic passes through middleboxes that break unencrypted upgrades.

### What you must build yourself

The browser `WebSocket` API is deliberately small. Compared with SSE, you take on:

- **Reconnection.** Nothing reconnects automatically. Use exponential backoff with jitter so thousands of clients do not reconnect at the same instant after a server restart:

```js title="backoff.js"
// Reconnect delays for a WebSocket client: exponential backoff with full jitter
function backoff(attempt, baseMs = 500, capMs = 30000, random = Math.random) {
  const ceiling = Math.min(capMs, baseMs * 2 ** attempt);
  return Math.round(random() * ceiling);
}

for (let attempt = 0; attempt < 8; attempt++) {
  const max = backoff(attempt, 500, 30000, () => 1); // worst case
  console.log(`attempt ${attempt}: wait up to ${max} ms`);
}
```

```output
attempt 0: wait up to 500 ms
attempt 1: wait up to 1000 ms
attempt 2: wait up to 2000 ms
attempt 3: wait up to 4000 ms
attempt 4: wait up to 8000 ms
attempt 5: wait up to 16000 ms
attempt 6: wait up to 30000 ms
attempt 7: wait up to 30000 ms
```

The ceiling doubles until it hits the 30-second cap; the real delay is a random value below it, which spreads reconnections out. Reset `attempt` to 0 after a connection has stayed healthy for a while.

- **Resuming.** After reconnecting, the client must tell the server what it last saw (a message ID or sequence number) so missed messages can be replayed, or refetch state over HTTP.
- **Heartbeats.** Load balancers and proxies close idle connections, often after 60 seconds, and a dead network can leave a socket that looks open for minutes. Browsers answer protocol-level pings automatically but do not let JavaScript send them, so apps send small application-level ping messages and treat a missing reply as a dead connection.
- **Message protocol.** WebSockets carry raw messages; you define types, acknowledgements and request IDs (or use a library such as Socket.IO, which adds rooms, acknowledgements and fallbacks, but requires its own server and is not a plain WebSocket).
- **Backpressure.** `send()` never blocks; if you send faster than the network drains, `ws.bufferedAmount` grows without limit. Check it before sending large or frequent data.

### Security

CORS does not apply to WebSockets. A page on any site can open a WebSocket to your server, and cookies for your server are sent with the handshake, subject to their `SameSite` setting. The server **must check the `Origin` header** during the handshake and authenticate the connection, or it is open to cross-site WebSocket hijacking — the WebSocket version of CSRF ([[b3-interview-xss-csrf]]). Common patterns: a cookie session plus an `Origin` allow-list, or a short-lived token sent in the first message.

### Infrastructure

Every client holds a persistent connection to one specific server process, so scaling needs: load balancers configured for long-lived connections and upgrades, a way to fan messages out across servers (Redis pub/sub, NATS, Kafka), connection draining during deploys, and capacity planning for open connections (memory per connection), not just requests per second. This is often the deciding cost, which is why many teams use a managed service (Ably, Pusher, AWS API Gateway WebSockets) or choose SSE when two-way messaging is not needed.

## Comparing the options

| | Short polling | Long polling | SSE | WebSocket |
|---|---|---|---|---|
| Direction | Client pulls | Client pulls, server delays | Server → client | Both ways |
| Latency | Up to one interval | Near real time | Near real time | Near real time |
| Overhead per update | Full HTTP request | Full HTTP request | Small text event | 2–14 byte frame |
| Data | Any | Any | UTF-8 text | Text or binary |
| Auto reconnect / resume | N/A | Manual | Built in (`Last-Event-ID`) | Manual |
| Custom auth headers | Yes | Yes | No (`EventSource`) | No (handshake); use cookies or first message |
| Works through HTTP caches, proxies, CDNs | Easily | Mostly | Mostly, with buffering off | Needs upgrade support |
| Server model | Stateless | Held requests | Held responses | Stateful connections |

```mermaid title="Choosing a transport"
flowchart TD
  A["Do updates need to arrive within a second or two?"] -->|no| P["Short polling"]
  A -->|yes| B{"Does the client send frequent messages on the same channel?"}
  B -->|yes| W["WebSocket"]
  B -->|no| C{"Text events, HTTP/2 available?"}
  C -->|yes| S["SSE"]
  C -->|no| L["Long polling or WebSocket"]
```

Typical choices: notifications and feeds → SSE; AI token streaming → SSE format over `fetch`; chat, multiplayer games, collaborative editing, cursors → WebSocket; rarely changing status → short polling; environments where proxies block streaming → long polling as a fallback. **WebTransport**, built on HTTP/3, offers both reliable streams and unreliable datagrams for latency-critical apps such as games; support is growing but not yet universal, so treat it as an option to mention, not a default.

## In real systems

Slack and Discord clients use WebSockets for their real-time event streams, combined with HTTP APIs for history and actions. GitHub and many dashboards use SSE or WebSockets for live updates and fall back to polling. Chat apps commonly send messages over a normal `POST` (easy to retry, authenticate and log) and receive them over SSE or a WebSocket, which keeps the real-time channel simple. Whatever the transport, production clients pause or close connections in background tabs (the `visibilitychange` event), refetch state when the connection returns, and show a "reconnecting" indicator.

## Common mistakes

- **Choosing WebSockets for one-way data.** You take on reconnection, heartbeats and stateful scaling for no gain. Consider SSE.
- **SSE over HTTP/1.1 with many tabs.** Each tab uses one of about six connections per host, and the app stalls. Use HTTP/2 or share one connection across tabs (for example via a `SharedWorker` or `BroadcastChannel` leader).
- **No reconnection or backoff** in WebSocket clients, or reconnecting instantly in a tight loop.
- **Not resuming after reconnect.** Messages sent during the gap are lost unless the client sends its last-seen ID.
- **No `Origin` check on the WebSocket server.** Any website can connect with the user's cookies.
- **`setInterval` polling.** Requests overlap when the server is slow; schedule the next poll after each response.
- **Forgetting proxy buffering** for SSE, so events arrive in bursts.

## Interview perspective

**"Design live notifications."** SSE from a notifications endpoint over HTTP/2, events with IDs, `Last-Event-ID` replay from a short server-side history, cookie authentication, keep-alive comments every 15–30 seconds, actions such as "mark read" via `POST`. Mention fallbacks and pausing in hidden tabs.

**"Design chat."** WebSocket per client, message types with client-generated IDs for acknowledgements and deduplication, backoff with jitter, resume by sequence number, application heartbeats, `Origin` check, pub/sub between server instances, and sticky or connection-aware load balancing.

**"Why not just poll?"** Polling is valid when latency of seconds to minutes is acceptable; it is the simplest and most cache-friendly. State the cost: wasted requests and delay.

> [!INTERVIEW] Decide by direction, then by infrastructure
> One-way server pushes: SSE. Frequent two-way messages: WebSocket. Infrequent changes: polling. Then talk about reconnection, resume, authentication and scaling, which is where real systems fail.

## Practice

1. Extend `sse-parse.js` to accept a stream delivered in arbitrary chunks (an event may be split across two chunks).
2. Write a WebSocket client wrapper with `send`, `onMessage`, backoff with jitter, a heartbeat that closes the socket if no pong arrives within 10 seconds, and resume by last sequence number.
3. A live dashboard works locally but in production updates arrive in large bursts every few seconds. List the likely causes and how to verify each in the Network panel.

```quiz
Q: A news site needs to push breaking headlines to readers. Readers never send data on that channel. Which transport fits best?
- [ ] WebSocket, because it is the fastest
- [x] Server-Sent Events, because updates are one-way text and EventSource reconnects and resumes automatically
- [ ] Short polling every 100 ms
- [ ] Long polling, because SSE cannot cross proxies
> One-way server pushes are exactly what SSE was designed for. A WebSocket would work but adds manual reconnection, heartbeats and stateful scaling with no benefit; 100 ms polling is wasteful.
```

```quiz
Q: After a network drop, how does an EventSource client avoid missing events?
- [ ] It buffers events on the client while offline
- [x] It reconnects and sends the last received event ID in the `Last-Event-ID` header, so the server can replay later events
- [ ] The browser stores events in the HTTP cache
- [ ] It cannot; SSE always loses events during a drop
> Reconnection with `Last-Event-ID` is built into EventSource. The server still has to keep a short history and replay from that ID.
```

```quiz
Q: Why must a WebSocket server check the `Origin` header during the handshake?
- [ ] CORS blocks WebSocket connections without it
- [x] CORS does not apply to WebSockets, so any site can open a connection that carries the user's cookies
- [ ] Browsers omit cookies on WebSocket handshakes
- [ ] The `Origin` header contains the user's session token
> The handshake is not protected by CORS. Without an origin allow-list (or token-based auth), a malicious page can open an authenticated socket and read the messages: cross-site WebSocket hijacking.
```

## Quick revision {#quick-revision}

- **Short polling**: timer requests; simple, cacheable; latency = interval; wasteful. Schedule next poll after response.
- **Long polling**: server holds request until data or timeout; near real time; needs cursor; holds server resources.
- **SSE**: `EventSource`, `text/event-stream`; server → client text; `data`, `event`, `id`, `retry`, `:` comments; auto reconnect with `Last-Event-ID`; no custom headers; ~6 connections per host on HTTP/1.1 → use HTTP/2; disable proxy buffering.
- **WebSocket**: `Upgrade` → `101`; full-duplex text/binary frames; build reconnection (backoff + jitter), resume, app heartbeats, protocol, backpressure (`bufferedAmount`); check `Origin`; stateful scaling with pub/sub.
- Choose by direction and frequency, then by infrastructure.

## Key takeaways {#key-takeaways}

- All four transports deliver server updates; they differ in direction, latency, overhead and operational cost.
- SSE is the simplest real-time option for one-way updates and comes with reconnection and resume built in.
- WebSockets are for frequent two-way messaging and require you to build reconnection, heartbeats, resume and origin checks.
- Polling is still the right answer when updates are infrequent and a delay is acceptable.
- Production reliability comes from reconnect-and-resume logic, not from the transport alone.
