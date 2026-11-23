---
summary: WebSockets fit features where both sides send often and delay is visible to users. You will walk through chat, presence, collaborative editing, multiplayer games, live dashboards and trading, see what each needs from the connection, and learn the cases where WebSockets are the wrong tool.
difficulty: intermediate
minutes: 35
objectives:
  - Identify the traffic properties that make a feature a good fit for WebSockets
  - Design the message types and server fan-out for a chat or presence feature
  - Explain how collaborative editing and games use WebSockets differently
  - Recognise use cases better served by polling, SSE, fetch streaming or push notifications
---

## Introduction

"Use WebSockets for real-time" is a slogan, not a design. Some real-time features need a two-way channel; many only need the server to push now and then; a few need delivery even when the page is closed, which a WebSocket cannot do at all. This lesson goes through the features where WebSockets are the standard choice, explains *which property* of the protocol each one depends on, and finishes with the cases where something simpler is better. The protocol itself is in [[b3-websockets]], and the head-to-head comparison with polling in [[b3-ws-vs-http]].

## Before you start

- **WebSockets** — handshake, API, messages and reconnection. See [[b3-websockets]].
- **Alternatives** — polling and SSE. See [[b3-ws-vs-http]] and [[b3-sse]].

## The intuition: what makes a good fit

A WebSocket gives you three things HTTP does not: the server can speak first, the client can send cheaply and often, and each message costs only a few bytes of framing. A feature is a good fit when it needs **at least two** of these:

1. **Server-initiated updates** that users notice if delayed (someone else typed, a price moved).
2. **Frequent client-to-server messages** (keystrokes, cursor positions, game inputs).
3. **High message rate with small payloads**, where per-request HTTP overhead would dominate.

If a feature needs only the first, SSE or fetch streaming usually suffices. If it needs none, polling or refetching is fine.

## Chat and messaging

Chat is the canonical case: messages arrive from the server unpredictably, the client sends messages, "typing…" indicators and read receipts, and all of it should feel instant.

A typical message design uses a `type` envelope in JSON:

- client → server: `join` (room), `chat` (text, client-generated id), `typing`, `read` (up to message id)
- server → client: `chat` (with server-assigned sequence number), `typing`, `ack` (for the client id), `presence`

The client-generated id lets the UI show a message immediately as "sending" and mark it "sent" when the `ack` arrives; resending after a reconnect is safe because the server ignores duplicate ids. The server sequence number lets a reconnecting client ask for everything after the last message it saw.

On the server, the heart of chat is **fan-out**: keep a set of connections per room and send each new message to all of them.

```js title="rooms.mjs"
// The core of a chat or presence server: rooms of connections and fan-out.
// Each "connection" only needs a send method, so plain objects stand in for sockets.
const rooms = new Map();   // roomId -> Set of connections

function join(roomId, conn) {
  if (!rooms.has(roomId)) rooms.set(roomId, new Set());
  rooms.get(roomId).add(conn);
}

function leave(conn) {
  for (const [roomId, members] of rooms) {
    members.delete(conn);
    if (members.size === 0) rooms.delete(roomId);
  }
}

function broadcast(roomId, from, payload) {
  const text = JSON.stringify(payload);     // serialise once, not per member
  for (const conn of rooms.get(roomId) ?? []) {
    if (conn !== from) conn.send(text);
  }
}

const fakeConn = (name) => ({ name, send: (t) => console.log(`${name} <- ${t}`) });
const ana = fakeConn('ana'), ben = fakeConn('ben'), cy = fakeConn('cy');
join('room-1', ana); join('room-1', ben); join('room-2', cy);

broadcast('room-1', ana, { type: 'chat', from: 'ana', text: 'hi' });
leave(ben);
broadcast('room-1', ana, { type: 'chat', from: 'ana', text: 'anyone?' });
console.log([...rooms.keys()]);
```

```output
ben <- {"type":"chat","from":"ana","text":"hi"}
[ 'room-1', 'room-2' ]
```

Ana's first message reaches Ben (not Ana herself, and not Cy in another room). After Ben leaves, the second message has no one to go to, yet `room-1` survives because Ana is still in it. This in-memory map only works on a single server. With several servers, the members of one room are spread across machines, so each server publishes room messages to a shared **pub/sub** channel (Redis, NATS, Kafka) and delivers them to its own local members — see [[d6-websocket-scaling]]. Messages are also written to a database, because the socket is a delivery channel, not storage.

## Presence and live indicators

**Presence** — "online", "Ana is viewing this document", avatars at the top of a page — is a natural extension. The server already knows who is connected; it publishes `presence` events when users join or leave. The subtle part is departures: a user whose laptop sleeps never sends a goodbye, so the server relies on heartbeats or connection timeouts and marks them offline after a grace period. Debounce rapid flaps (a reconnect within a few seconds should not show "left" then "joined").

## Collaborative editing

In tools like Google Docs, Figma or a shared whiteboard, every user's edits must reach everyone else within a fraction of a second, and edits flow in both directions constantly — keystrokes, cursor and selection positions. That combination makes WebSockets the default transport.

The hard part is not the transport but merging concurrent edits so all copies converge. Two families of algorithms do this: **Operational Transformation (OT)**, where a server transforms concurrent operations against each other, and **Conflict-free Replicated Data Types (CRDTs)** such as those in Yjs and Automerge, where any order of applying operations gives the same result. CRDT updates are usually binary, which is one place [[b3-ws-binary-messages]] matters. Cursor positions are a different class of data: high-frequency and disposable, so they are throttled (say 20 per second) and never replayed after reconnecting. [[d9-drive-collaboration]] covers the system design.

## Multiplayer games

Games send small inputs from the client many times a second and receive world state from the server just as often. WebSockets work well for turn-based and casual real-time games, and binary encoding keeps each update to a few bytes.

For fast-action games there is a limit: a WebSocket runs over TCP, which delivers every byte in order. If one packet is lost, all later updates wait for its retransmission (**head-of-line blocking**), even though an old position is worthless once a newer one exists. Native games use UDP for that reason; in browsers, WebRTC data channels and WebTransport datagrams offer unreliable, unordered delivery. A WebSocket is the simpler, widely supported starting point.

## Live dashboards, feeds and trading

Monitoring dashboards, sports scores, auction bids and trading screens receive a stream of server updates. If the client only listens, SSE is often enough. WebSockets win when the client also sends often — changing subscriptions as the user scrolls through instruments, placing orders, acknowledging alerts — or when the volume is high enough that binary messages pay off. Financial market-data feeds commonly use WebSockets for exactly these reasons.

Two design habits apply to all high-rate feeds. **Coalesce on the server**: if a price changes 200 times a second, send the latest value at most every 100 ms; the screen cannot show more. **Throttle on the client**: batch updates into one render per animation frame with `requestAnimationFrame` instead of re-rendering on every message.

## Other good fits

- **Notifications inside an open app**, when the app already holds a socket for other features. (With no other need, SSE is lighter.)
- **Live location tracking** — delivery drivers, ride-hailing maps.
- **Interactive tooling** — browser IDEs, remote terminals, debuggers (Chrome DevTools Protocol runs over WebSockets), and development servers' hot-module reload channels in tools like Vite.
- **IoT dashboards** — MQTT, a publish/subscribe protocol for devices, has a WebSocket transport so browsers can join the same broker.

## When not to use WebSockets

| Need | Better choice | Why |
|---|---|---|
| Data that changes every few minutes | Polling or refetch on focus | Simple, cacheable, stateless |
| One-way server updates (notifications, progress, logs) | SSE | Plain HTTP with automatic reconnection |
| Streaming a single response (AI tokens, large export) | `fetch` streaming | One request, one stream, normal headers |
| Alerts when the page is closed | Web Push via a service worker ([[b3-sw-push-notifications]]) | A WebSocket only exists while the page is open |
| Large file uploads and downloads | HTTP with range requests | Resumable, cacheable, CDN-friendly |
| Ordinary CRUD and queries | REST or GraphQL over HTTP | Status codes, caching and tooling come free |
| Lossy, very low-latency game state | WebRTC data channels or WebTransport | Avoids TCP head-of-line blocking |

A useful hybrid: send writes with ordinary HTTP requests (which get status codes, retries and middleware) and use the socket only to *push* updates. Many production apps do exactly this, because it keeps business logic in HTTP handlers.

## Common mistakes

- **Using a WebSocket for everything.** Request/response operations re-implemented over a socket lose status codes, caching and tooling.
- **Treating the socket as storage.** Messages must be persisted; the socket only delivers them.
- **Expecting delivery to closed pages.** That needs Web Push.
- **Rendering every message.** High-rate feeds need server coalescing and client batching.
- **Single-server room maps in a multi-server deployment.** Users on different servers never see each other's messages without pub/sub.

## Interview perspective

"Design a chat system" and "design a collaborative editor" are common prompts. Good answers explain *why* a WebSocket fits (server push plus frequent client sends), define message types including acknowledgements and sequence numbers, show fan-out through pub/sub across servers, persist messages separately, and handle reconnection and presence. Equally valued is saying when you would *not* use one — notifications for closed tabs, simple dashboards, one-way streams. See [[b3-interview-websockets-sse]].

## Practice

1. Design the message types for a live auction: bidding, outbid alerts, auction end, reconnect recovery.
2. Extend `rooms.mjs` with presence: broadcast `join` and `leave` events, and delay `leave` by 5 seconds so a quick reconnect cancels it.
3. For a stock ticker updating 500 times per second per symbol, decide what the server sends, how often, and how the client renders it.

```quiz
Q: A news site wants to show a "new articles available" banner to readers with the page open. Readers never send anything back. What fits best?
- [ ] A WebSocket per reader
- [x] SSE, or polling every minute or so
- [ ] Web Push notifications
- [ ] WebRTC data channels
> The data is one-way, infrequent and tolerant of some delay, so SSE or modest polling does the job with plain HTTP. A WebSocket adds two-way stateful connections nobody uses; Web Push is for when the page is closed.
```

```quiz
Q: Why do fast-action browser games sometimes avoid WebSockets for position updates?
- [ ] WebSockets cannot send binary data
- [ ] WebSockets cannot be used over TLS
- [x] TCP's in-order delivery makes later updates wait for a lost packet, though only the newest position matters
- [ ] Browsers limit WebSockets to one message per second
> WebSockets carry binary and run over TLS fine. The issue is head-of-line blocking: TCP retransmits and holds back everything after a lost packet. WebRTC data channels or WebTransport datagrams can drop stale updates instead.
```

## Quick revision {#quick-revision}

- Good fit = at least two of: server-initiated updates, frequent client sends, high rate of small messages.
- Chat: `type` envelope; client ids for acks and dedupe; server sequence numbers for resume; room fan-out; pub/sub across servers; persist separately.
- Presence: join/leave events, heartbeat timeouts, debounce flaps.
- Collaboration: OT or CRDTs over the socket; throttle cursors; often binary.
- Games: fine for casual/turn-based; TCP head-of-line blocking hurts fast action → WebRTC/WebTransport.
- Feeds: coalesce on server, batch renders with `requestAnimationFrame` on the client.
- Not for: slow-changing data, one-way streams (SSE/fetch streaming), closed pages (Web Push), files, plain CRUD.

## Key takeaways {#key-takeaways}

- Choose WebSockets for the properties they give — two-way, low-latency, low-overhead messaging — not for the word "real-time".
- Chat, presence, collaborative editing, games and interactive feeds are the classic fits.
- The socket delivers; databases store, and pub/sub connects servers.
- Many features are better served by SSE, fetch streaming, Web Push or plain HTTP.
- A hybrid of HTTP writes and WebSocket pushes is common and easy to operate.
