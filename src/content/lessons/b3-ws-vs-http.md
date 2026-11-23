---
summary: Before WebSockets, browsers got live updates by asking the server again and again. You will compare short polling, long polling, Server-Sent Events and WebSockets on latency, cost and complexity, and learn to pick the simplest one that meets a feature's needs.
difficulty: intermediate
minutes: 40
objectives:
  - Explain how short polling, long polling, SSE and WebSockets each deliver server updates
  - Estimate the request load of a polling design with simple arithmetic
  - Compare the approaches on latency, overhead, direction of data flow and infrastructure fit
  - Choose an approach for a given feature and justify why the alternatives are worse
---

## Introduction

HTTP is a request/response protocol: the client asks, the server answers, and the server cannot start a conversation. That is fine for loading a page, and awkward for anything "live" — a new chat message, a price change, a build finishing. The server knows something happened, but it has to wait to be asked.

Engineers have built four main answers to this, in roughly historical order: **short polling**, **long polling**, **Server-Sent Events (SSE)** and **WebSockets**. None of them is always best. This lesson compares them so you can choose the simplest one that a feature actually needs, and explain the choice in a design review or interview. The protocol details of WebSockets are in [[b3-websockets]]; SSE has its own lesson in [[b3-sse]].

## Before you start

- **HTTP basics and versions** — requests, headers, and how HTTP/1.1 and HTTP/2 use connections. See [[b3-http-versions]].
- **The Fetch API** — the polling examples use `fetch`. See [[b3-fetch]].
- **WebSockets** — what the handshake and frames are. See [[b3-websockets]].

## The intuition

Imagine waiting for a parcel.

- **Short polling**: you walk to the door every two minutes to check. Usually there is nothing, and you still lose the walk.
- **Long polling**: you stand at the door until the parcel arrives or an hour passes, then go back to the door again. Fewer wasted trips, but you are always standing there.
- **SSE**: the courier has your number and texts you each time something arrives. Messages come one way only.
- **WebSocket**: you and the courier have an open phone line, and either of you can speak at any time.

Each step trades simplicity for responsiveness and efficiency. The art is not to buy more than you need.

## Short polling

The client asks on a fixed timer:

```js
async function poll() {
  const res = await fetch('/api/notifications?since=' + lastId);
  const items = await res.json();
  if (items.length) { lastId = items.at(-1).id; render(items); }
}
setInterval(poll, 5_000);
```

This is a browser fragment (it relies on `lastId` and `render` from the page). Every request is a complete HTTP exchange: headers both ways, often cookies, authentication checks and a database query — and most return an empty list.

The **latency** — the time between an event and the user seeing it — is up to one full interval, and on average about half of it. To make updates feel faster you shorten the interval, which multiplies the load. Here is the arithmetic for 10,000 open tabs:

```js title="polling-load.mjs"
// Requests per hour for 10,000 open tabs under each strategy
const tabs = 10_000;
const perHour = (intervalSec) => tabs * (3600 / intervalSec);
console.log('short poll every 2 s :', perHour(2).toLocaleString('en-US'));
console.log('short poll every 30 s:', perHour(30).toLocaleString('en-US'));
// Long polling: one request per event or per 30 s timeout, whichever is first
const eventsPerTabPerHour = 20;
console.log('long poll            :', (tabs * (eventsPerTabPerHour + 3600 / 30)).toLocaleString('en-US'));
console.log('WebSocket handshakes :', tabs.toLocaleString('en-US'));
```

```output
short poll every 2 s : 18,000,000
short poll every 30 s: 1,200,000
long poll            : 1,400,000
WebSocket handshakes : 10,000
```

Eighteen million requests an hour (5,000 a second) to deliver what may be a few thousand real events. The long-polling line is an upper bound: it assumes each event ends a poll and each idle poll times out at 30 seconds. With WebSockets the cost moves from requests to **open connections** — 10,000 handshakes, then only real messages.

Short polling still has a place. It is trivial to build, works through every proxy, is stateless on the server, and caches well. For data that changes every few minutes, or a dashboard that refreshes every 30 seconds, it is often the right answer.

## Long polling

In **long polling**, the client sends a request and the server *does not answer* until it has something to say or a timeout passes (say 30 seconds). As soon as a response arrives, the client sends the next request.

```mermaid title="Long polling: the server holds each request open"
sequenceDiagram
  participant B as Browser
  participant S as Server
  B->>S: "GET /events?after=10"
  Note over S: "waits... event 11 happens"
  S-->>B: "200 [event 11]"
  B->>S: "GET /events?after=11"
  Note over S: "waits 30 s, nothing"
  S-->>B: "204 No Content"
  B->>S: "GET /events?after=11"
```

Latency drops to roughly one network round trip, because the server answers the moment an event happens. Empty responses become rare. It works anywhere plain HTTP works, which is why it was the standard technique (sometimes called Comet) before WebSockets, and why libraries such as Socket.IO still use it as a fallback.

The costs: the server holds a waiting request for every client, which needs an asynchronous server (a thread per waiting request does not scale). Each delivered event still pays a full HTTP request and response. Events that happen between one response and the next request must be buffered server-side, so the client sends `after=<last id>`. And client-to-server messages are separate requests.

## Server-Sent Events

**Server-Sent Events** keep one HTTP response open and stream events down it in a simple text format (`data: ...` lines). The browser's `EventSource` API parses them and — unlike WebSocket — **reconnects automatically**, sending a `Last-Event-ID` header so the server can resume. SSE is server-to-client only; the client sends data with ordinary `fetch` requests.

Because SSE is plain HTTP, it works with existing authentication, compression, HTTP/2 multiplexing and most proxies. Its limits: text only, one direction, `EventSource` cannot set custom request headers, and on HTTP/1.1 each open stream uses one of the browser's six connections per host. The full comparison is in [[b3-sse-vs-websockets]] and [[b3-sse-vs-polling]].

## WebSockets

A **WebSocket** upgrades one connection into a two-way channel. After the handshake, a message costs a frame header of 2 to 14 bytes instead of hundreds of bytes of HTTP headers, and either side can send at any moment. That makes it the only option here with low latency in *both* directions and support for binary data.

What you pay for that is everything HTTP gave you for free:

- **Stateful connections.** Each client holds an open socket on a particular server. Deploys and scaling must drain connections, and fan-out across servers needs a pub/sub layer ([[d6-websocket-scaling]]).
- **Your own protocol.** No status codes, no caching, no request/response pairing. You define message types, acknowledgements and errors.
- **Your own reliability.** No automatic reconnection; you write backoff, heartbeats and resumption ([[b3-websockets]]).
- **Infrastructure friction.** Proxies, load balancers and firewalls must allow the upgrade and long-lived connections, and their idle timeouts must be covered by heartbeats.

## Side by side

| | Short polling | Long polling | SSE | WebSocket |
|---|---|---|---|---|
| Direction | Client pulls | Client pulls, server answers when ready | Server to client | Both ways |
| Typical latency | Up to one interval | About one round trip | About one round trip | About one network trip |
| Per-message overhead | Full HTTP exchange | Full HTTP exchange | A few bytes of text framing | 2–14 byte frame header |
| Binary data | Yes (separate requests) | Yes | No (text only) | Yes |
| Automatic reconnect | Not needed | Your loop | Built into `EventSource` | You build it |
| Server state per client | None | Held request | Open response | Open connection |
| Works through any HTTP proxy | Yes | Mostly | Mostly (buffering proxies can delay it) | Needs upgrade support |
| Caching / CDN friendly | Yes | No | No | No |

Two further options exist. **HTTP streaming with `fetch`** — reading `response.body` as a stream — gives one-way streaming much like SSE, with full control over headers ([[b3-fetch-streaming]]); it is how many AI chat interfaces stream tokens. **WebTransport**, built on HTTP/3, offers multiple streams and unreliable datagrams; it is newer and its browser support is not yet universal, so check current support before relying on it.

## Choosing

A practical decision order:

1. **Is "a few seconds to a minute old" acceptable?** Use short polling, or just refetch when the user focuses the tab. Simplest to build and operate.
2. **Does only the server need to push, as text?** Notifications, live scores, progress bars, log tails, streamed AI output: use SSE or fetch streaming. You keep HTTP semantics and get reconnection for free with `EventSource`.
3. **Do both sides send frequently, need low latency, or need binary?** Chat with typing indicators, multiplayer games, collaborative editing, live cursors: use WebSockets.
4. **Must it work on networks that break upgrades?** Keep long polling as a fallback, or use a library that provides one.

> [!TIP] Count both directions
> "Real-time" is not enough to justify a WebSocket. Ask how often the *client* sends. If the answer is "rarely, and an ordinary POST would do", SSE plus `fetch` is usually simpler to run.

## Common mistakes

- **Polling fast to look real-time.** A 1-second poll interval multiplies load by 30 compared with 30 seconds and still adds up to a second of delay.
- **Long polling without a cursor.** Events between one response and the next request are lost unless the client sends the last id it saw.
- **Choosing WebSockets for one-way updates.** You take on stateful connections and hand-written reconnection for no benefit over SSE.
- **Forgetting the infrastructure.** A WebSocket that works locally can fail behind a proxy that strips `Upgrade` or a load balancer with a 60-second idle timeout.

## Interview perspective

Interviewers ask "how would you build live notifications" or "polling vs WebSockets" to see whether you reason from requirements. Lead with the questions: who sends, how often, how fresh must data be, how many clients, what infrastructure exists. Then walk the ladder from polling to WebSockets, quantify polling load with arithmetic like the example above, and name WebSocket costs (stateful servers, sticky routing or pub/sub, reconnection) instead of presenting it as free. Mentioning SSE as the middle ground is often what separates a strong answer.

## Practice

1. For 50,000 users polling every 10 seconds, compute requests per second. Then estimate the same for long polling with 5 events per user per hour and a 30-second timeout.
2. Write a long-polling loop with `fetch` that sends `after=<lastId>`, handles `204`, and backs off after network errors.
3. For each feature, pick an approach and give one reason: order status page, stock ticker, shared whiteboard, CI build log, admin dashboard refreshed every minute.

```quiz
Q: A page shows a CI build log that streams new lines from the server; the user never sends anything while watching. Which is the best default?
- [ ] Short polling every second
- [x] Server-Sent Events or a streamed fetch response
- [ ] A WebSocket, because the log is real-time
- [ ] Long polling with a 30-second timeout
> Data flows one way, as text, and needs low latency. SSE gives that over ordinary HTTP with automatic reconnection. A WebSocket would work but adds stateful two-way infrastructure that nothing here uses; polling adds delay and wasted requests.
```

```quiz
Q: What is the main reason long polling has lower latency than short polling?
- [ ] It uses smaller HTTP headers
- [ ] It keeps a WebSocket open in the background
- [x] The server answers the waiting request as soon as an event happens instead of on the client's timer
- [ ] It sends requests more often
> In short polling an event waits until the next scheduled request. In long polling a request is already waiting at the server, so the response goes out immediately. Each message still costs a full HTTP exchange, so the overhead is not smaller.
```

## Quick revision {#quick-revision}

- Short polling: request on a timer; latency up to one interval; load = clients × (3600 / interval) per hour; simple, stateless, cacheable.
- Long polling: server holds the request until an event or timeout; ~1 round trip latency; needs async server and a `since`/`after` cursor.
- SSE: one streaming HTTP response, server to client only, text, auto-reconnect with `Last-Event-ID`.
- WebSocket: two-way, binary-capable, 2–14 byte frames; costs stateful servers, own protocol, own reconnection, upgrade-aware infrastructure.
- Other options: fetch streaming (one way), WebTransport over HTTP/3 (newer).
- Choose the simplest approach that meets direction, latency and frequency needs.

## Key takeaways {#key-takeaways}

- HTTP cannot push, so every live-update technique is a workaround with a different cost.
- Polling is wasteful at short intervals but simple and often good enough for slow-changing data.
- SSE covers most one-way server push with far less work than WebSockets.
- WebSockets are worth their operational cost when both sides talk often, latency matters, or data is binary.
- In a design discussion, justify the choice with direction, frequency, freshness and scale — and do the arithmetic.
