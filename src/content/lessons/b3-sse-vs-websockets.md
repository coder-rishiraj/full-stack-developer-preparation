---
summary: SSE and WebSockets both keep a connection open so the server can push data the moment it exists, but they make very different trade-offs. You will learn how each one works on the wire, what each costs in infrastructure and code, and how to choose between them for a given feature.
difficulty: intermediate
minutes: 30
objectives:
  - Compare SSE and WebSockets on direction, transport, data types, reconnection and authentication
  - Explain why SSE passes through HTTP infrastructure more easily than WebSockets
  - Choose the right transport for a feature from its traffic pattern
  - Design a hybrid of SSE for push and ordinary HTTP requests for client actions
---

## Introduction

When a page needs live data, two browser technologies keep a connection open so the server can
push without being asked: [[b3-sse|Server-Sent Events (SSE)]] and
[[b3-websockets|WebSockets]]. Both solve the latency and waste of repeatedly asking the server
"anything new?". They differ in almost everything else, and picking the wrong one either adds
months of infrastructure work or leaves you fighting a protocol that cannot do what you need.

The one-sentence difference: **SSE is a one-way stream of text from server to client, carried
inside a normal HTTP response; a WebSocket is a two-way channel of text or binary messages,
carried on a connection that has stopped being HTTP.** Every other difference follows from that.

## Before you start

- [[b3-sse]] — the event-stream format, EventSource and automatic reconnection.
- [[b3-websockets]] — the upgrade handshake, frames and the WebSocket API.
- [[b3-http2]] — multiplexing, which changes the connection cost of SSE.

## The intuition

SSE is a radio broadcast you tuned in to: the station talks, you listen, and if you want to say
something you phone the station on a separate line (an ordinary `fetch`). A WebSocket is a phone
call: once connected, both sides can talk at any moment on the same line. A phone call is more
capable, but you must manage it yourself, and some buildings (proxies, firewalls) do not let phone
calls through as easily as radio.

## How each one travels

An **SSE stream** is an HTTP `GET` whose response has `Content-Type: text/event-stream` and
never finishes. Every proxy, CDN, load balancer and HTTP library in between sees an ordinary
response; it is just a slow one. Over [[b3-http2|HTTP/2]] it is one stream among many inside a
shared connection.

A **WebSocket** starts as an HTTP/1.1 request with `Upgrade: websocket`. The server answers
`101 Switching Protocols`, and from then on the TCP connection carries WebSocket frames, not
HTTP. (WebSockets over HTTP/2, defined in RFC 8441, exist, but support in servers and
intermediaries is less universal than for the classic upgrade.) Every intermediary on the
path must understand and allow the upgrade, and must be happy to hold a connection that is no
longer HTTP.

```mermaid title="What crosses the wire"
sequenceDiagram
  participant C as Client
  participant S as Server
  Note over C,S: SSE
  C->>S: GET /events
  S-->>C: 200 text/event-stream (open)
  S-->>C: data: update 1
  C->>S: POST /actions (separate request)
  S-->>C: data: update 2
  Note over C,S: WebSocket
  C->>S: GET /ws, Upgrade: websocket
  S-->>C: 101 Switching Protocols
  C->>S: frame: action
  S-->>C: frame: update
```

## Side-by-side comparison

| Aspect | SSE | WebSocket |
|---|---|---|
| Direction | Server to client only | Both directions on one connection |
| Protocol | Plain HTTP response | HTTP upgrade, then WebSocket framing (RFC 6455) |
| Payload | UTF-8 text | Text or binary (`ArrayBuffer`, `Blob`) |
| Browser API | `EventSource` | `WebSocket` |
| Reconnection | Automatic, with `Last-Event-ID` | None built in; you write backoff and resume |
| Message types | Built in via `event:` field | Your own envelope, e.g. `{ type, payload }` |
| Auth from the browser | Cookies or URL token; no custom headers | Cookies or URL token (or first message); no custom headers |
| Cross-origin control | CORS, like any `fetch` | No CORS; server must check the `Origin` header |
| HTTP/1.1 connection cost | One of ~6 connections per origin per browser | Its own TCP connection, under separate browser limits |
| HTTP/2 | Multiplexed, cheap | Usually a separate TCP connection |
| Per-message overhead | A few bytes (`data: …\n\n`) | 2–14 bytes of frame header |
| Debugging | `curl -N` shows the stream; DevTools EventStream tab | DevTools Messages tab; needs a WS client |

A few rows deserve explanation.

**Reconnection.** This is SSE's biggest practical advantage. EventSource reconnects by itself
and sends the id of the last event it saw, so a server with a replay buffer gives you resumable
streams with almost no client code. With WebSockets, when `close` fires you must decide when to
reconnect (exponential backoff with jitter), how to detect a silently dead connection (heartbeat
pings), and how to tell the server where you were (your own resume message). None of it is
hard, but all of it is your code and your bugs.

**Security model.** An EventSource request is a normal fetch, so cross-origin streams are
governed by [[b3-cors|CORS]]. A WebSocket handshake is not subject to CORS: any page can try to
open a WebSocket to any server, with that server's cookies attached. The server must check the
`Origin` header itself, or it is open to cross-site WebSocket hijacking (see [[b3-ws-security]]).

**Data and direction.** If the client must send many small messages quickly (keystrokes in a
collaborative editor, player positions in a game), WebSocket's two-way channel avoids a full
HTTP request per message. If the data is binary (audio, game state in a compact encoding),
WebSocket carries it natively; SSE would need Base64, about 33% larger.

**Infrastructure.** SSE needs proxies that do not buffer responses (`X-Accel-Buffering: no` in
nginx) and heartbeats against idle timeouts. WebSockets need proxies and load balancers
configured to pass upgrades and allow long-lived connections, plus heartbeats. Corporate proxies
that inspect traffic are more likely to break WebSockets than a streaming HTTP response.

## The client code, compared

The same feature, "show live notifications", looks like this with each technology:

```js
// SSE: reconnection and resume are built in.
const source = new EventSource('/notifications');
source.addEventListener('notification', (e) => show(JSON.parse(e.data)));
```

```js
// WebSocket: you own reconnection, resume and message typing.
let lastId = null;
let attempt = 0;
function connect() {
  const ws = new WebSocket('wss://example.com/notifications');
  ws.onopen = () => {
    attempt = 0;
    ws.send(JSON.stringify({ type: 'resume', lastId }));
  };
  ws.onmessage = (e) => {
    const msg = JSON.parse(e.data);
    if (msg.type === 'notification') { lastId = msg.id; show(msg.payload); }
  };
  ws.onclose = () => {
    const delay = Math.min(30_000, 1000 * 2 ** attempt++) * (0.5 + Math.random() / 2);
    setTimeout(connect, delay);
  };
}
connect();
```

Both are fragments: `show` is your UI function and they need a real server. The point is the
size difference. Everything after `onopen` in the WebSocket version is behaviour SSE gives you
by default, and the WebSocket version still lacks a heartbeat to detect a half-open connection.

## The hybrid pattern: SSE plus fetch

A common misunderstanding is "the client needs to send data, so I need a WebSocket". Most apps
send data *occasionally* (post a comment, mark as read, place an order) and receive updates
*often*. For those, the best design is usually **SSE for the downstream, ordinary HTTP requests
for the upstream**:

- Client actions are `POST`/`PATCH` requests with normal authentication headers, status codes,
  retries, validation errors and logging, all of which your API already has.
- The server publishes the resulting changes to every interested client through SSE.

This is how many notification systems, live dashboards and AI chat interfaces are built. Chat
itself often works this way too: the message is sent with a `POST`, and new messages arrive on
the stream. Move to WebSockets when the upstream becomes high-frequency, latency-sensitive, or
binary.

## In real systems

- **Streaming AI responses** (token-by-token chat output) are commonly delivered as SSE over a
  `POST`, read with `fetch`, because each response is one-way and finite.
- **CI/CD build logs, deployment progress, order status, live sports scores and stock tickers**
  are one-way feeds and fit SSE.
- **Multiplayer games, collaborative editors with cursors, trading terminals that send orders
  at high rate, and voice/video signalling** use WebSockets.
- At scale, both need the same back end: a [[d5-queue-vs-pubsub|pub/sub]] bus to fan events out
  to whichever server holds each client's connection, and the same capacity planning for open
  connections. Neither is free at 100,000 concurrent users.

## Common mistakes

> [!MISTAKE] "SSE is outdated; WebSockets replaced it"
> They solve different problems. SSE is actively used and supported in every current browser,
> and for server-to-client feeds it is the simpler and more robust choice.

- **Choosing WebSockets for a one-way feed**, then writing reconnection, heartbeats, resume and
  message typing that SSE provides.
- **Choosing SSE for high-frequency client input**, sending a `POST` per keystroke or mouse
  move, which adds request overhead and loses ordering between requests.
- **Forgetting the HTTP/1.1 limit.** Several tabs each holding an SSE stream to the same
  HTTP/1.1 origin can exhaust its roughly six connections. Serve SSE over HTTP/2.
- **Skipping the `Origin` check on WebSockets** because "CORS will protect us". CORS does not
  apply to the WebSocket handshake.
- **Assuming either one guarantees delivery.** Both lose messages when a connection drops unless
  you add ids and server-side replay.

## Interview perspective

**"When would you choose SSE over WebSockets?"** When data flows mainly from server to client:
notifications, feeds, progress, dashboards, streamed AI output. Justify it with built-in
reconnection and `Last-Event-ID`, HTTP compatibility (CORS, cookies, proxies, HTTP/2
multiplexing) and simpler debugging. Name the cases that need WebSockets: frequent client
messages, low-latency two-way interaction, binary data.

**"Our chat app uses SSE. Is that wrong?"** Not necessarily: SSE for incoming messages plus
`POST` for sending is a valid design. It becomes a poor fit when you add typing indicators,
presence and read receipts at high rate.

Strong signals: mentioning the hybrid pattern, the CORS versus `Origin` difference, the
HTTP/1.1 connection limit, and that delivery guarantees need ids and replay either way.

## Practice

1. For each feature, choose SSE, WebSocket or neither, and justify it in one sentence: a
   progress bar for a video upload being processed; a shared whiteboard; a "new version
   available" banner; a live auction where users bid every few seconds.
2. Take the WebSocket client above and add a heartbeat that closes the socket if no message
   arrives for 40 seconds. Count how many lines the SSE version needs for the same robustness.
3. Sketch the back end for 50,000 users receiving notifications over SSE across five server
   instances. Where do events get published, and where does the replay buffer live?

```quiz
Q: A team needs to push order-status updates to customers; customers never send anything over the channel. Which choice is best, and why?
- [ ] WebSocket, because it has lower per-message overhead
- [x] SSE, because the flow is one-way and EventSource reconnects and resumes on its own
- [ ] Neither; short polling every second is simpler
> The traffic is server-to-client only, so WebSocket's two-way channel buys nothing while
> costing you reconnection and resume code. The overhead difference is a few bytes per message
> and does not matter here. Polling every second wastes requests when nothing changes.
```

```quiz
Q: Why must a WebSocket server check the `Origin` header, while an SSE endpoint can rely on CORS?
- [ ] WebSockets do not send cookies, so `Origin` is the only identity
- [x] The WebSocket handshake is not subject to CORS, so the browser lets any page open it
- [ ] `Origin` is required by HTTP/2, which SSE does not use
> EventSource requests go through the fetch machinery, so cross-origin reads are blocked unless
> the server sends CORS headers. The WebSocket handshake is not covered by CORS; the browser
> sends it, with cookies, from any page, and only the server's own `Origin` check stops a
> malicious site from using the victim's session.
```

## Quick revision {#quick-revision}

- SSE: one-way server-to-client UTF-8 text in a never-ending HTTP response; EventSource; automatic reconnect with `Last-Event-ID`.
- WebSocket: two-way text or binary after an HTTP `101` upgrade; no built-in reconnect, resume or message types.
- SSE wins on simplicity, HTTP compatibility, CORS, HTTP/2 multiplexing and debugging (`curl -N`).
- WebSocket wins on frequent client-to-server messages, low-latency interaction and binary data.
- Hybrid: SSE down + `fetch` up covers most "live" apps.
- Gotchas: HTTP/1.1 ~6 connections per origin hurts SSE; CORS does not protect WebSockets (check `Origin`); both need heartbeats, pub/sub fan-out and ids for replay.

## Key takeaways {#key-takeaways}

- Decide from the traffic pattern: who sends, how often, and in what format.
- SSE is the default for server-to-client feeds because reconnection and resumption come free and it is ordinary HTTP.
- WebSockets earn their extra code when the client talks often, latency matters both ways, or data is binary.
- "The client sends data sometimes" is not a reason for WebSockets; pair SSE with normal requests.
- Neither protocol guarantees delivery across disconnects; ids and a server-side replay buffer do.
