---
summary: Some features cannot wait for the user to ask again. This lesson teaches the four ways a server gets fresh data to a client (polling, long polling, Server-Sent Events and WebSockets), how each works on the wire, and how to run millions of open connections in production with gateways, fan-out, presence, heartbeats and a reconnect protocol that does not lose messages.
difficulty: intermediate
minutes: 100
objectives:
  - Explain how a WebSocket connection is opened, framed, kept alive and closed, and how that differs from ordinary HTTP request and response
  - Compare short polling, long polling, Server-Sent Events and WebSockets on latency, cost, complexity and failure behaviour, and choose one for a given feature
  - Design a connection gateway tier with a connection registry and pub/sub fan-out, and estimate its memory, heartbeat and message load
  - Design a reconnect protocol with sequence numbers, resume tokens, a replay buffer and jittered backoff so that clients recover missed events without overloading the servers
  - Walk through what users see when a gateway, the pub/sub layer or a whole region fails
---

## Introduction

Ordinary web traffic follows one rule: the client asks, the server answers, and then the server is silent until the client asks again. That rule is a good fit for loading a page or submitting a form. It is a poor fit for a chat message from a friend, a price that changed, a driver who moved on the map, or a teammate typing in the same document. In all of those cases the *server* learns something first, and the user wants to know about it now, not the next time their browser happens to ask.

There are four standard ways to close that gap. The client can keep asking on a timer (**short polling**). It can ask and have the server hold the question open until there is an answer (**long polling**). It can open one long HTTP response that the server keeps writing into (**Server-Sent Events**, or SSE). Or it can upgrade the connection into a two-way channel where either side may send at any moment (**WebSockets**). Each is a different trade between freshness, server cost and complexity, and each fails in different ways.

The protocol is only half of the problem. The other half is what happens behind it. A normal HTTP server forgets a client the moment it has answered, so any server can handle any request. A server holding an open connection is **stateful**: user 42 is connected to gateway 7, and a message for user 42 must find its way to gateway 7. At scale you need a tier of gateways that hold connections, a registry that knows who is where, a pub/sub layer that fans messages out, a way to track who is online, and a reconnect protocol, because connections *will* drop and users must not lose messages when they do. This lesson covers all of it, from the bytes on the wire to the failure of a whole region.

## Before you start

- **HTTP request and response, and TCP connections** — what a request is, what a status code is, and that HTTP runs over a TCP connection that can stay open. See [[c4-http]] and [[c4-tcp]].
- **The browser side** — the `WebSocket` and `EventSource` APIs from a frontend developer's point of view are taught in [[b3-websockets]] and [[b3-sse]]. This lesson focuses on the server and system side.
- **Load balancers, L4 versus L7** — gateways sit behind them, and long-lived connections change how they behave. See [[d4-load-balancing]] and [[d4-l4-vs-l7]].
- **Stateless versus stateful services** — the core reason real-time systems are harder to scale. See [[d4-stateless-vs-stateful]].
- **Pub/sub** — the fan-out layer behind gateways. See [[d5-queue-vs-pubsub]] and [[c10-pubsub]].
- **API styles** — where push fits next to request-response and asynchronous APIs. See [[d6-sync-vs-async-api]].

## The intuition: four ways to wait for a parcel

You are expecting a parcel and want it the moment it arrives at the depot.

- **Short polling** is phoning the depot every ten minutes: "anything for me?" Almost every call is wasted, and the parcel can sit there for up to ten minutes before your next call. Phone more often and you waste more calls; phone less often and you wait longer.
- **Long polling** is phoning and asking the clerk to stay on the line until something arrives. When the parcel comes in, the clerk tells you at once and hangs up, and you immediately call again. Few wasted calls and little delay, but each "call" ties up a clerk, and there is a brief gap between hanging up and calling back.
- **Server-Sent Events** is subscribing to the depot's announcement line. You dial once and listen; the depot reads out every arrival as it happens. If the line drops, your phone redials automatically and says "the last announcement I heard was number 41". You cannot talk back on that line; to ask a question you phone the normal number.
- **A WebSocket** is an open two-way radio. Either side can speak whenever it wants, with almost no overhead per message, for as long as the channel stays open.

The analogy captures the cost side too: the depot needs one clerk per open line. A long-polling depot, an SSE depot and a WebSocket depot all have to hold one line open per waiting customer, so their cost is driven by **how many customers are connected**, not by how many questions they ask. The analogy stops working in one place: a real phone line tells you when it goes dead. A TCP connection often does not, which is why heartbeats appear later in this lesson.

## WebSockets: one connection, both directions

A **WebSocket** is a long-lived, full-duplex message channel between a client and a server, standardised as RFC 6455 (2011). **Full-duplex** means both sides can send at the same time without waiting for each other. Once open, the connection carries **messages** in both directions until either side closes it. There is no request and response pairing: the server can send ten messages in a row without the client saying anything.

It is worth being clear about what a WebSocket is *not*. It is not HTTP after the first exchange: there are no methods, no status codes, no headers per message and no caching. It is also not a messaging system. It gives you an ordered stream of messages over one connection, and nothing about delivery guarantees, acknowledgements, rooms, retries or reconnection. All of that you build on top, which is most of this lesson.

### Opening the connection: the upgrade handshake

A WebSocket starts life as an ordinary HTTP/1.1 `GET` request that asks to switch protocols. That design choice is deliberate: it lets WebSockets use the same ports (80 and 443) as the web, pass through the same load balancers and firewalls, and reuse cookies and the same origin rules.

```http title="Client request"
GET /chat HTTP/1.1
Host: app.example.com
Upgrade: websocket
Connection: Upgrade
Sec-WebSocket-Version: 13
Sec-WebSocket-Key: dGhlIHNhbXBsZSBub25jZQ==
Sec-WebSocket-Protocol: chat.v2, chat.v1
Origin: https://app.example.com
Cookie: session=...
```

```http title="Server response"
HTTP/1.1 101 Switching Protocols
Upgrade: websocket
Connection: Upgrade
Sec-WebSocket-Accept: s3pPLMBiTxaQ9kYGzzhZRbK+xOo=
Sec-WebSocket-Protocol: chat.v2
```

The headers each have a job:

- `Upgrade: websocket` and `Connection: Upgrade` ask the server to stop speaking HTTP on this TCP connection. A server that agrees answers **`101 Switching Protocols`**; any other status means no WebSocket.
- `Sec-WebSocket-Key` is a random 16-byte value, base64-encoded. The server proves it really understood the WebSocket request by computing `Sec-WebSocket-Accept` from it. This is not security against attackers; it stops a confused HTTP server or cache from accidentally "accepting" a WebSocket it does not understand.
- `Sec-WebSocket-Protocol` lets the client offer application **subprotocols** (here two versions of a chat protocol) and the server pick one. Naming your message format and version here is a cheap way to evolve it later.
- `Origin` is set by the browser and cannot be forged by page scripts. The server must check it, for a reason explained under security below.

The accept value is the base64 encoding of the SHA-1 hash of the key concatenated with a fixed string from the RFC. The Java program below computes it, and then encodes and decodes one message frame so you can see the bytes.

```java title="WebSocketBytes.java"
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.HexFormat;

public class WebSocketBytes {
    // Fixed string from RFC 6455; every server appends it to the client's key.
    static final String GUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11";

    static String acceptFor(String key) throws Exception {
        byte[] sha1 = MessageDigest.getInstance("SHA-1")
                .digest((key + GUID).getBytes(StandardCharsets.US_ASCII));
        return Base64.getEncoder().encodeToString(sha1);
    }

    // Encode one unfragmented text frame (payloads up to 125 bytes only, to keep it short).
    static byte[] textFrame(String text, byte[] maskKey) {
        byte[] payload = text.getBytes(StandardCharsets.UTF_8);
        boolean masked = maskKey != null;
        byte[] frame = new byte[2 + (masked ? 4 : 0) + payload.length];
        frame[0] = (byte) 0x81;                        // FIN = 1, opcode 0x1 = text
        frame[1] = (byte) ((masked ? 0x80 : 0) | payload.length);
        int pos = 2;
        if (masked) { System.arraycopy(maskKey, 0, frame, 2, 4); pos = 6; }
        for (int i = 0; i < payload.length; i++) {
            frame[pos + i] = masked ? (byte) (payload[i] ^ maskKey[i % 4]) : payload[i];
        }
        return frame;
    }

    static String decode(byte[] frame) {
        boolean fin = (frame[0] & 0x80) != 0;
        int opcode = frame[0] & 0x0F;
        boolean masked = (frame[1] & 0x80) != 0;
        int len = frame[1] & 0x7F;                     // 126 or 127 would mean "longer length follows"
        int pos = masked ? 6 : 2;
        byte[] out = new byte[len];
        for (int i = 0; i < len; i++) {
            out[i] = masked ? (byte) (frame[pos + i] ^ frame[2 + i % 4]) : frame[pos + i];
        }
        return "fin=" + fin + " opcode=" + opcode + " masked=" + masked + " len=" + len
                + " text=\"" + new String(out, StandardCharsets.UTF_8) + "\"";
    }

    public static void main(String[] args) throws Exception {
        HexFormat hex = HexFormat.ofDelimiter(" ");
        System.out.println("accept = " + acceptFor("dGhlIHNhbXBsZSBub25jZQ=="));

        byte[] mask = {0x37, (byte) 0xfa, 0x21, 0x3d};  // a real client picks 4 random bytes per frame
        byte[] fromClient = textFrame("Hello", mask);
        byte[] fromServer = textFrame("Hello", null);
        System.out.println("client frame: " + hex.formatHex(fromClient));
        System.out.println("server frame: " + hex.formatHex(fromServer));
        System.out.println("decoded: " + decode(fromClient));
        System.out.println("overhead: client " + (fromClient.length - 5)
                + " bytes, server " + (fromServer.length - 5) + " bytes for a 5-byte message");
    }
}
```

```output
accept = s3pPLMBiTxaQ9kYGzzhZRbK+xOo=
client frame: 81 85 37 fa 21 3d 7f 9f 4d 51 58
server frame: 81 05 48 65 6c 6c 6f
decoded: fin=true opcode=1 masked=true len=5 text="Hello"
overhead: client 6 bytes, server 2 bytes for a 5-byte message
```

Walk through the output. The accept value matches the server response shown above, so a client receiving it knows the server performed the handshake. The client's frame starts with `81` (final fragment, text), then `85` (mask bit set, length 5), then the 4-byte mask, then the masked payload: the letters of "Hello" are unreadable on the wire. The server's frame is only `81 05` and the plain bytes. Two facts follow that matter for system design:

- **Per-message overhead is tiny**: 2 bytes from server to client for short messages, 6 from client to server, compared with hundreds of bytes of headers on every HTTP request. That is the main reason high-frequency features (games, trading, collaborative editing) use WebSockets.
- **Client-to-server frames must be masked, server-to-client frames must not be.** The mask is not encryption; anyone can unmask it with the key that travels in the frame. It exists so that a malicious page cannot make a browser send bytes that look like an HTTP request to a badly written proxy in the middle, which could otherwise be tricked into poisoning its cache. Encryption comes from running WebSockets over TLS, the `wss://` scheme, which you should always use in production.

### Frames, messages and control frames

The 4-bit **opcode** in the first byte says what a frame is. Data frames are text (`0x1`, must be valid UTF-8) and binary (`0x2`). A large message can be split into several frames: the first carries the opcode, the rest are continuation frames (`0x0`), and the last has the FIN bit set. Payload lengths up to 125 fit in the second byte; the values 126 and 127 mean a 16-bit or 64-bit length follows, which is why the protocol can carry huge messages and why servers must enforce their own **maximum message size**: without one, a single client can announce a multi-gigabyte message and make the server buffer it.

Three **control frames** keep the connection healthy. They are at most 125 bytes and can be sent in the middle of a fragmented message:

| Opcode | Frame | Purpose |
|---|---|---|
| `0x8` | Close | Starts the closing handshake. Carries a 2-byte status code and an optional reason. The other side replies with its own Close and then the TCP connection is closed. |
| `0x9` | Ping | "Are you there?" The receiver must answer with a Pong carrying the same payload. |
| `0xA` | Pong | The answer to a Ping. May also be sent unsolicited as a one-way heartbeat. |

Close codes are worth knowing because they show up in dashboards and client logic:

| Code | Meaning | What a client usually does |
|---|---|---|
| 1000 | Normal closure | Do not reconnect unless the app wants a new session |
| 1001 | Going away (server shutting down, page navigating away) | Reconnect, preferably to another server |
| 1006 | Abnormal closure: the connection dropped without a Close frame | Reconnect with backoff; this code is never sent on the wire, the client library reports it |
| 1008 | Policy violation (for example authentication expired) | Refresh credentials, then reconnect |
| 1009 | Message too big | Fix the client; reconnecting will not help |
| 1011 | Server hit an unexpected error | Reconnect with backoff |
| 1012 / 1013 | Service restart / try again later (registered with IANA after the RFC) | Reconnect after a delay |

### Keeping the connection alive

A WebSocket is a TCP connection underneath, and TCP has an uncomfortable property: **if the other side vanishes without closing, you may not find out for a long time.** A phone that loses signal, a laptop that sleeps, or a home router that reboots does not send anything. The server keeps a socket, memory and a "user is online" record for a client that is gone. These are **zombie connections**, and on a busy gateway they quietly eat memory until the process falls over.

Intermediaries make it worse from the other direction. Load balancers, proxies and NAT routers drop connections that have been idle for a while. Many load balancers default to an idle timeout around 60 seconds (AWS Application Load Balancer's default is 60 seconds and is configurable), and mobile carrier NATs can be shorter. A chat connection where nobody speaks for two minutes would be cut silently in the middle.

The fix for both is a **heartbeat**: a small message sent on a schedule, say every 20 to 30 seconds, that keeps intermediaries from seeing the connection as idle and lets each side detect a dead peer. The server sends a Ping; if no Pong (or any other traffic) arrives within, say, two intervals, it closes the connection and cleans up. Browsers answer protocol Pings automatically but give page scripts no way to send them, so clients that want to detect a dead server themselves send an application-level heartbeat message (for example `{"type":"ping"}`) and expect a reply. The interval is a trade: shorter detects death faster and survives aggressive NATs, but every connected client costs messages per second. We will put numbers on that in the scaling section.

### Security on a long-lived connection

WebSocket security has three parts that differ from ordinary APIs.

**Authentication happens at the handshake.** The browser `WebSocket` constructor cannot set custom headers such as `Authorization`. The common options are: a session cookie sent automatically with the upgrade request; a short-lived, single-use **ticket** obtained from a normal authenticated API call and passed in the URL (`wss://.../chat?ticket=...`), kept short-lived because URLs end up in logs; or an authentication message as the first frame, with the server closing the connection if it does not arrive within a few seconds. Non-browser clients (mobile apps, services) can send headers normally.

**Check the `Origin` header.** Cookies are attached to the upgrade request even when the page that opened the WebSocket belongs to another site, and WebSockets are not covered by the browser's Cross-Origin Resource Sharing (CORS) checks. Without an `Origin` check, a malicious site can open a WebSocket to your server with the victim's cookies and read their messages. This attack is called **Cross-Site WebSocket Hijacking**, and the fix is an allow-list of origins enforced during the handshake.

**Authorise every subscription and every message, and re-check over time.** A connection may live for hours. If the user's permissions change or their token expires, an open connection must not keep receiving data it is no longer entitled to. Gateways typically record the token's expiry, close with code 1008 when it passes, and check room or topic permissions on every subscribe request rather than once at connect. Rate-limit messages per connection too; one connection can otherwise send thousands of messages per second.

```quiz
Q: A team adds WebSockets to a chat product. Users on mobile networks report that the app shows them as "online" to friends for many minutes after they lose signal. What is the most likely cause and fix?
- [ ] The WebSocket handshake failed; retry the upgrade with a new `Sec-WebSocket-Key`
- [x] The server never learns the TCP connection died; add server-side heartbeats with a timeout and clear presence when they stop
- [ ] Mobile networks do not support WebSockets; switch to Server-Sent Events
- [ ] The client should send a Close frame when it loses signal
> When a phone loses signal it cannot send anything, including a Close frame, so the server's socket looks healthy until TCP eventually gives up, which can take many minutes. A heartbeat (Ping every 20–30 s, close after two missed replies) detects the dead peer within about a minute and lets presence expire. The handshake had already succeeded, and SSE has exactly the same problem because it also rides on a TCP connection.
```

### WebSockets over HTTP/2 and HTTP/3

The classic handshake is an HTTP/1.1 feature: it takes over a whole TCP connection. RFC 8441 (2018) defines how to carry a WebSocket inside one stream of an HTTP/2 connection, and RFC 9220 (2022) does the same for HTTP/3. Support varies by browser, server and proxy, so most production systems still see HTTP/1.1 upgrades at the edge. For design purposes the semantics are the same: one long-lived, two-way message channel per WebSocket.

## Polling vs long polling {#d6-polling-long-polling}

**Polling** means the client repeatedly asks the server whether anything has changed. It needs nothing special: any HTTP client, any server, any proxy. There are two variants, and the difference between them is where the waiting happens.

In **short polling** the client sends a request on a fixed timer, say every 5 seconds, and the server answers immediately with whatever it has, often nothing. In **long polling** the client sends a request and the server *holds it open* until either there is something to send or a timeout passes (typically 20–30 seconds, chosen to stay under the idle timeouts of proxies and load balancers). As soon as the client receives a response, it sends the next request. When updates are rare, a long-polling client is almost always "parked" at the server with a request waiting, so an update can be delivered the moment it happens.

```mermaid title="Short polling versus long polling for one update"
sequenceDiagram
  participant C as Client
  participant S as Server
  Note over C,S: Short polling, every 5 s
  C->>S: GET /updates?since=40
  S-->>C: 200, nothing new
  C->>S: GET /updates?since=40 (5 s later)
  S-->>C: 200, update 41
  Note over C,S: Long polling
  C->>S: GET /updates?since=41
  Note right of S: holds the request
  S-->>C: 200, update 42 (sent the moment it exists)
  C->>S: GET /updates?since=42 (sent at once)
```

Notice the `since` parameter in both styles. The client always says what it has already seen, so an update that happens *between* two requests is not lost: the next request asks for everything after that point. Without a cursor like this, polling silently drops updates, and the same idea returns later as resume tokens for push connections.

### Measuring the difference

The simulation below follows one user for ten minutes. Twenty updates arrive at random moments (from a seeded generator, so the output is reproducible). Each technique is measured by how many HTTP requests it costs and how long each update waits before it reaches the user.

```js title="polling-vs-push.js"
// One user, 10 minutes, 20 updates at random moments. How fast does each technique deliver
// them, and how many HTTP requests does it cost? Deterministic: seeded PRNG, simulated time.
function mulberry32(seed) {
  return () => {
    seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const rand = mulberry32(7);
const DURATION = 600;           // seconds
const LATENCY = 0.05;           // one-way network latency, seconds
const events = Array.from({ length: 20 }, () => +(rand() * DURATION).toFixed(2))
  .sort((a, b) => a - b);

function shortPolling(interval) {
  // A poll is answered at the server at times interval, 2*interval, ...
  let requests = 0, empty = 0, i = 0, delays = [];
  for (let t = interval; t <= DURATION + interval; t += interval) {
    requests++;
    let got = 0;
    while (i < events.length && events[i] <= t) { delays.push(t - events[i] + LATENCY); i++; got++; }
    if (got === 0) empty++;
  }
  return { requests, empty, delays };
}

function longPolling(timeout) {
  // A request waits at the server until an event or the timeout. After any response the
  // next request reaches the server 2 * LATENCY later (response travels, new request travels).
  let requests = 0, empty = 0, i = 0, delays = [], arrive = LATENCY;
  while (arrive < DURATION) {
    requests++;
    if (i < events.length && events[i] <= arrive) {
      // events that happened while no request was waiting: answered immediately, together
      while (i < events.length && events[i] <= arrive) { delays.push(arrive - events[i] + LATENCY); i++; }
      arrive += 2 * LATENCY;
    } else if (i < events.length && events[i] <= arrive + timeout) {
      const t = events[i];
      while (i < events.length && events[i] <= t) { delays.push(LATENCY); i++; }
      arrive = t + 2 * LATENCY;
    } else { empty++; arrive += timeout + 2 * LATENCY; }
  }
  return { requests, empty, delays };
}

function push() {
  return { requests: 1, empty: 0, delays: events.map(() => LATENCY) };
}

const fmt = (x) => x.toFixed(2).padStart(6);
function report(name, r) {
  const avg = r.delays.reduce((a, b) => a + b, 0) / r.delays.length;
  const max = Math.max(...r.delays);
  console.log(`${name.padEnd(22)} requests ${String(r.requests).padStart(4)}` +
    `  empty ${String(r.empty).padStart(4)}  avg delay ${fmt(avg)} s  max ${fmt(max)} s`);
}
console.log(`${events.length} updates in ${DURATION} s, one-way latency ${LATENCY * 1000} ms`);
report('short poll every 30 s', shortPolling(30));
report('short poll every 5 s', shortPolling(5));
report('short poll every 1 s', shortPolling(1));
report('long poll, 30 s hold', longPolling(30));
report('SSE / WebSocket push', push());
```

```output
20 updates in 600 s, one-way latency 50 ms
short poll every 30 s  requests   21  empty    7  avg delay  15.67 s  max  28.05 s
short poll every 5 s   requests  121  empty  104  avg delay   2.42 s  max   4.27 s
short poll every 1 s   requests  601  empty  582  avg delay   0.47 s  max   1.03 s
long poll, 30 s hold   requests   32  empty   12  avg delay   0.05 s  max   0.10 s
SSE / WebSocket push   requests    1  empty    0  avg delay   0.05 s  max   0.05 s
```

The output shows the whole trade-off in five lines.

- **Short polling trades freshness against wasted requests, and cannot win both.** Polling every 30 seconds costs few requests but delays updates by 15 seconds on average. Polling every second gets the delay under half a second, but 582 of 601 requests come back empty: 97% of the work is wasted.
- **Long polling gets push-like latency for few requests.** Average delay is one network trip. Its requests are one per update plus one per 30-second timeout. The maximum delay is slightly higher than the average because an update that arrives while the client is between requests waits for the next request to land.
- **Push (SSE or WebSocket) costs one connection and no further requests.** This is the floor that both polling styles approach.

### What each style costs at scale

Scale the measurement up to one million connected users, with the same update pattern (one update every 30 seconds per user on average).

| Technique | Requests per second, 1 M users | Typical delay | What the server holds open |
|---|---|---|---|
| Short polling every 5 s | 1,000,000 ÷ 5 = **200,000** | ~2.5 s | Nothing between requests |
| Short polling every 1 s | **1,000,000** | ~0.5 s | Nothing between requests |
| Long polling, 30 s hold | updates 1 M ÷ 30 ≈ 33,000 + timeouts at most 1 M ÷ 30 ≈ 33,000, so at most **~67,000** | ~1 round trip | **1 M parked requests** |
| SSE or WebSocket | ~0 (plus heartbeats) | ~one-way latency | **1 M open connections** |

Each polling request is a full HTTP request: headers (often 500 bytes to a few kilobytes with cookies), authentication, routing, a database or cache lookup to answer "anything new?", logging. At 200,000 requests per second, short polling is a serious fleet doing nothing useful most of the time. Long polling moves the cost: it makes few requests but holds a million connections, so its servers must be built for many idle connections (event-driven, non-blocking I/O) rather than one thread per request. A thread-per-request server holding a million parked requests would need a million threads.

### When polling is the right answer

Polling is unfashionable but often correct, and interviewers like candidates who know when.

- **The data changes slowly or the user does not need it instantly.** A dashboard refreshed every minute, an order status page, a "new version available" check. A short poll with a sensible interval and HTTP caching (an `ETag` so unchanged answers cost a `304 Not Modified`) is the simplest system that works.
- **The client is a background job or a server**, where there is no user waiting and simplicity and debuggability win.
- **Infrastructure cannot hold connections**, for example some serverless platforms that bill or limit by request duration, or corporate proxies that break long-lived connections. Long polling was the standard fallback for WebSockets for exactly this reason, and libraries such as Socket.IO and SockJS still use it when a WebSocket cannot be established.
- **The number of users is small**, so the wasted requests do not matter.

Two implementation details matter for long polling. First, when many updates arrive while the client is reconnecting, return them all in one response (batching), as the simulation does. Second, choose the hold timeout below every idle timeout on the path (load balancer, reverse proxy, mobile NAT), or the infrastructure will cut requests before the server answers and clients will see errors instead of empty responses.

```quiz
Q: An internal admin dashboard shows a job-queue length that 20 operators watch during working hours. It is fine if the number is up to 30 seconds old. Which delivery technique fits best?
- [x] Short polling every 15–30 seconds, with HTTP caching for unchanged answers
- [ ] WebSockets, because they have the lowest latency
- [ ] Long polling with a 30-second hold
- [ ] Server-Sent Events with a Redis pub/sub backplane
> Twenty users polling every 15 seconds is under two requests per second, and the requirement tolerates 30 seconds of staleness, so polling meets it with no long-lived connections, no gateway tier and nothing new to operate. WebSockets and SSE would work but add stateful infrastructure for no user-visible gain. Long polling adds complexity to deliver freshness nobody asked for. Choosing the simplest technique that meets the freshness requirement is the strong answer.
```

## Server-Sent Events {#d6-sse}

**Server-Sent Events (SSE)** is a standard way for a server to push a stream of text events to a client over one ordinary HTTP response that never ends. The client makes a normal `GET` request; the server answers with status 200, the content type `text/event-stream`, and then keeps the response open, writing an event whenever it has one. It is defined in the HTML Living Standard, and browsers expose it through the `EventSource` API.

SSE is one-way: server to client. The client sends data the normal way, with separate HTTP requests (a `POST` to send a chat message, for example). That sounds like a limitation, but for a very large class of features it is exactly the shape of the problem: notifications, live scores, order tracking, progress of a long job, log tailing, stock tickers and the token-by-token output of a large language model are all "the server has a stream of news for this client".

### The wire format

The stream is UTF-8 text made of lines. A blank line ends an event. Each line is a field name, a colon and a value:

```text title="An SSE response body"
retry: 5000

: keep-alive

id: 41
event: price
data: {"sym":"ACME","px":101.5}

id: 42
data: line one
data: line two

```

- `data:` is the payload. Several `data:` lines in one event are joined with newlines, so multi-line payloads need no escaping.
- `event:` names the event type. The client listens with `addEventListener('price', ...)`. Without it, the type is `message`.
- `id:` sets the **last event ID**. The browser remembers it, and when it reconnects it sends it back in a `Last-Event-ID` request header so the server can resume from there.
- `retry:` tells the browser how many milliseconds to wait before reconnecting.
- A line starting with `:` is a comment and is ignored. Servers send comment lines every 15–30 seconds as a heartbeat to stop proxies treating the stream as idle.

Networks deliver this text in arbitrary chunks, not in neat lines, so a client must buffer partial lines. The parser below follows the same rules browsers use and is fed chunks that break in the middle of words.

```js title="sse-parser.js"
// A small Server-Sent Events parser following the rules browsers use, fed with chunks that
// split lines in awkward places, as a real network does.
function createParser(onEvent) {
  let buffer = '', data = '', type = '', idBuffer = '', lastEventId = '', retry = null;
  function line(l) {
    if (l === '') {                                  // blank line: dispatch
      lastEventId = idBuffer;
      if (data === '') { type = ''; return; }        // nothing to deliver (e.g. only a comment)
      onEvent({ type: type || 'message', data: data.slice(0, -1), lastEventId });
      data = ''; type = '';
      return;
    }
    if (l.startsWith(':')) return;                   // comment, often used as a heartbeat
    const colon = l.indexOf(':');
    const field = colon === -1 ? l : l.slice(0, colon);
    let value = colon === -1 ? '' : l.slice(colon + 1);
    if (value.startsWith(' ')) value = value.slice(1);
    if (field === 'data') data += value + '\n';
    else if (field === 'event') type = value;
    else if (field === 'id' && !value.includes('\0')) idBuffer = value;
    else if (field === 'retry' && /^\d+$/.test(value)) retry = Number(value);
  }
  return {
    push(chunk) {
      buffer += chunk;
      let m;
      while ((m = buffer.match(/\r\n|\n|\r/)) && !(m[0] === '\r' && m.index === buffer.length - 1)) {
        line(buffer.slice(0, m.index));
        buffer = buffer.slice(m.index + m[0].length);
      }
    },
    state: () => ({ lastEventId, retry }),
  };
}

const parser = createParser((e) => console.log('dispatch', JSON.stringify(e)));
const chunks = [
  'retry: 5000\n\n: keep-alive\n\nid: 41\nevent: pri',
  'ce\ndata: {"sym":"ACME","px":101.5}\n\n',
  'id: 42\ndata: line one\ndata: line two\n\n',
  ': keep-alive\n\nid: 43\ndata:{"sym":"ACME","px":',
  '101.7}\n',
  '\n',
];
for (const c of chunks) parser.push(c);
console.log('after stream:', JSON.stringify(parser.state()));
console.log('a reconnect would send header  Last-Event-ID:', parser.state().lastEventId);
```

```output
dispatch {"type":"price","data":"{\"sym\":\"ACME\",\"px\":101.5}","lastEventId":"41"}
dispatch {"type":"message","data":"line one\nline two","lastEventId":"42"}
dispatch {"type":"message","data":"{\"sym\":\"ACME\",\"px\":101.7}","lastEventId":"43"}
after stream: {"lastEventId":"43","retry":5000}
a reconnect would send header  Last-Event-ID: 43
```

Three details from the output are worth noticing. The `event: price` field arrived split across two chunks (`pri` and `ce`) and was still parsed correctly because the parser keeps unfinished lines in a buffer. The comment heartbeats produced no events. And the parser tracked the last ID, `43`, which is exactly what the browser would send back in `Last-Event-ID` after a dropped connection, so the server can replay what was missed. That built-in resume hook is SSE's most underrated feature.

### What the browser does for you

`EventSource` handles reconnection automatically. If the connection drops, it waits (the `retry` value, or a browser default of a few seconds), reconnects to the same URL and sends `Last-Event-ID`. If the server answers with HTTP 204 No Content, the browser stops reconnecting, which is how a server tells a client "this stream is finished". Any other non-200 status, or the wrong content type, also makes it give up and fire an error.

```js title="Browser client (runs only in a browser; not run here)"
const source = new EventSource('/orders/123/events', { withCredentials: true });
source.addEventListener('status', (e) => render(JSON.parse(e.data)));
source.onerror = () => showBanner('Reconnecting...');  // fires on every drop, then it retries
```

The `EventSource` API has real limits. It can only make `GET` requests and **cannot set custom headers**, so authentication is by cookie (with `withCredentials` for cross-origin streams) or by a token in the URL, with the same logging caveats as WebSocket tickets. Applications that need an `Authorization` header or a `POST` body (common for AI chat endpoints) read the stream with `fetch()` and a streaming body instead, and then implement the parsing and reconnection themselves, much like the parser above.

### Connections per browser and proxy buffering

Two production problems catch almost every team that ships SSE.

**The per-host connection limit on HTTP/1.1.** Browsers allow about six concurrent HTTP/1.1 connections to one host, shared across all tabs. Each SSE stream holds one connection forever. A user with seven tabs open has a seventh tab that cannot load anything from that host. Over HTTP/2, many streams share one connection (servers commonly allow around 100 concurrent streams), so the problem largely disappears. Serving SSE over HTTP/2 is the practical fix; sharing one stream between tabs (for example through a `SharedWorker` or `BroadcastChannel`) is the other.

**Buffering intermediaries.** A reverse proxy that buffers responses (nginx does by default) or compresses them in large blocks will hold events back until its buffer fills, which can be minutes for a quiet stream. The stream works on a developer's laptop and appears frozen in production. The fix is to disable buffering for the event-stream route (in nginx, the response header `X-Accel-Buffering: no` or `proxy_buffering off` for that location), flush after every event on the server, and keep heartbeats flowing.

### SSE compared with WebSockets

| Question | SSE | WebSocket |
|---|---|---|
| Direction | Server to client; client uses normal requests | Both directions on one connection |
| Data | UTF-8 text (binary must be base64-encoded) | Text or binary frames |
| Protocol | Plain HTTP response; works with HTTP/2 and HTTP/3 multiplexing | Upgrade from HTTP/1.1; HTTP/2 and HTTP/3 support is newer and uneven |
| Reconnect and resume | Built into the browser (`retry`, `Last-Event-ID`) | You build it |
| Through proxies, CDNs, auth middleware | Usually works unchanged, once buffering is off | Needs upgrade support on every hop |
| Per-message overhead | A few bytes of field names | 2–14 bytes of framing |
| Best for | Feeds, notifications, progress, streaming AI output | Chat, games, collaborative editing, anything with frequent client-to-server messages |

A useful rule: **if the client sends a message less often than every few seconds, SSE plus ordinary requests is usually simpler**; if both sides send often, or binary data matters, use a WebSocket. Both hold one long-lived connection per client, so everything in the scaling section below applies to both.

```quiz
Q: An SSE endpoint streams order updates. It works locally, but in production behind nginx, users see no events for several minutes and then many at once. What is the most likely cause?
- [ ] The browser's six-connection limit is blocking the stream
- [ ] `EventSource` only reconnects every few minutes
- [x] The proxy is buffering the response body and releasing it only when the buffer fills
- [ ] SSE does not work over HTTP/1.1
> "Nothing, then a burst" is the signature of a buffering intermediary: the server writes each event, but nginx holds them until its buffer fills or the response ends. Disable buffering for that route (`X-Accel-Buffering: no` or `proxy_buffering off`) and flush after each event. The connection limit would stop the stream opening at all, and SSE works fine over HTTP/1.1; it only consumes one of the limited connections.
```

## Connection gateways, fan-out and presence {#d6-websocket-scaling}

Once every client holds an open connection, the server tier changes character. A **connection gateway** (also called an edge, socket or real-time gateway) is a server whose job is to hold long-lived client connections, authenticate them, and move messages between those connections and the rest of the system. Gateways should know as little about the product as possible: no business logic, no database writes. Keeping them thin is what lets you deploy, scale and restart them independently of the services that decide *what* to send.

The design problem gateways create is simple to state. A stateless HTTP service can send any request to any instance. A gateway cannot: user 42's socket lives in the memory of exactly one gateway process. When the chat service wants to deliver a message to user 42, something must know **which gateway holds user 42**, and the message must get there. Everything in this section is an answer to that one question at a larger and larger scale.

### The architecture

```mermaid title="Real-time delivery path behind a gateway tier"
flowchart LR
  C1["Clients"] --> LB["L4 load balancer"]
  LB --> G1["Gateway 1"]
  LB --> G2["Gateway 2"]
  LB --> G3["Gateway N"]
  G1 --> REG[("Connection registry: user -> gateway")]
  G1 --> PS["Pub/sub: topic per room or user"]
  G2 --> PS
  G3 --> PS
  SVC["Chat, notification, feed services"] --> PS
  G1 --> SVC
  SVC --> DB[("Message store")]
```

Read the diagram as two paths. **Inbound**: a client sends a message on its socket; the gateway validates and rate-limits it and forwards it to the owning service with an ordinary call. **Outbound**: a service decides that some users must hear about something, persists it, and publishes it; the gateways holding those users receive it and write it to the right sockets. The services never talk to sockets directly, and the gateways never decide what to send. The message store sits behind the services, so that a message exists durably before anyone is told about it, which is what makes the reconnect protocol later in this lesson possible.

### Routing a message to the right gateway

There are three common ways to answer "which gateway holds this user?".

1. **Broadcast to every gateway.** Publish each message on one shared channel; every gateway receives everything and drops what it does not need. Simple and correct, but every gateway does work proportional to *total* traffic, so adding gateways adds no capacity for fan-out. Fine for a handful of gateways; it collapses at hundreds.
2. **Topic subscriptions.** Each gateway subscribes to the pub/sub topics for the rooms, channels or users it currently has connected, and unsubscribes when they leave. Publishers send to the topic; only interested gateways receive it. Redis pub/sub, NATS and similar systems fit this pattern; a single Redis pub/sub instance handles large message rates but delivers at most once with no persistence, so it is a delivery path, not a source of truth.
3. **A connection registry with direct routing.** When a user connects, the gateway writes `user -> gateway, connection id` into a fast store (Redis with a time to live, refreshed by heartbeats). To deliver, a service (or a routing layer) looks up the user's gateway and sends the message straight to it, for example over gRPC. This is the most efficient for one-to-one delivery and is how large chat systems commonly route direct messages; group fan-out still uses topics or a fan-out service that does one lookup per member.

The simulation compares the first two on a realistic mix: mostly two-person chats, some groups, a few very large rooms.

```js title="gateway-fanout.js"
// 8 gateways hold 40,000 users. 2,000 chat rooms send 10,000 messages in total.
// Compare two ways of getting each message to the gateways that hold the room's members.
function mulberry32(seed) {
  return () => {
    seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const rand = mulberry32(42);
const GATEWAYS = 8, USERS = 40000, ROOMS = 2000, MESSAGES = 10000;
const gatewayOf = (user) => user % GATEWAYS;        // stand-in for "whoever accepted the socket"

// Most rooms are 2-person direct chats; a few are big groups.
const rooms = [];
for (let r = 0; r < ROOMS; r++) {
  const size = r < 1900 ? 2 : r < 1990 ? 20 + Math.floor(rand() * 80) : 2000;
  const members = new Set();
  while (members.size < size) members.add(Math.floor(rand() * USERS));
  rooms.push([...members]);
}

let broadcastIn = 0, topicIn = 0, deliveries = 0;
const perGatewayTopic = new Array(GATEWAYS).fill(0);
for (let m = 0; m < MESSAGES; m++) {
  const room = rooms[Math.floor(rand() * ROOMS)];
  const gws = new Set(room.map(gatewayOf));
  deliveries += room.length;                        // one frame per member's socket
  broadcastIn += GATEWAYS;                          // A: every gateway receives every message
  topicIn += gws.size;                              // B: only gateways subscribed to this room
  for (const g of gws) perGatewayTopic[g]++;
}
const pct = (x) => ((100 * x) / broadcastIn).toFixed(1) + '%';
console.log(`client deliveries (frames written to sockets): ${deliveries}`);
console.log(`A broadcast to all gateways : ${broadcastIn} gateway messages`);
console.log(`B per-room subscriptions    : ${topicIn} gateway messages (${pct(topicIn)} of A)`);
console.log(`B load per gateway          : ${perGatewayTopic.join(' ')}`);
console.log(`share of A that was wasted  : ${pct(broadcastIn - topicIn)}`);
```

```output
client deliveries (frames written to sockets): 137357
A broadcast to all gateways : 80000 gateway messages
B per-room subscriptions    : 21425 gateway messages (26.8% of A)
B load per gateway          : 2807 2658 2550 2656 2639 2576 2824 2715
share of A that was wasted  : 73.2%
```

With per-room subscriptions, gateways receive about a quarter of the messages that broadcasting sends them, and the remaining load is spread evenly. With only eight gateways, broadcasting wastes 73% of the gateway traffic; with 200 gateways, a two-person chat would reach 200 gateways to be useful on at most 2, so nearly all of it would be waste. Notice also the first line: **client deliveries are far larger than messages**. Ten thousand messages became 137,357 socket writes because of the few 2,000-member rooms. Fan-out to sockets, not message ingestion, is usually what limits a real-time system.

### Back-of-the-envelope: a gateway fleet for 10 million users

Assumptions, each stated so you can change it:

- 10 million users connected at peak.
- Memory per idle connection, including kernel socket buffers, TLS state and the gateway's own session object: about 30 KB. Real values range from under 10 KB in tuned event-loop servers to over 100 KB with generous buffers; measure yours.
- One gateway host holds at most 250,000 connections, leaving headroom so that one host failing can be absorbed by the others.
- Heartbeat every 30 seconds.
- Each user receives on average 2 messages per minute at peak, of 500 bytes each.

Working:

- **Hosts**: 10,000,000 ÷ 250,000 = **40 gateway hosts**, plus spare capacity for a zone failure. If hosts are spread over three zones and one zone can fail, the other two must hold everything: 40 × 3 ÷ 2 = **60 hosts**.
- **Memory**: 250,000 × 30 KB = 7.5 GB per host for connections alone. Comfortable on a 16–32 GB host, which is why connection gateways are usually memory- and file-descriptor-bound, not CPU-bound.
- **Heartbeats**: 10,000,000 ÷ 30 s ≈ **333,000 pings per second** across the fleet, about 5,600 per second per host at 60 hosts. Cheap per message, but heartbeats are often the largest message *count* in the whole system, which is why intervals are not set to one second.
- **Outbound messages**: 10,000,000 × 2 ÷ 60 ≈ **333,000 deliveries per second**, × 500 bytes ≈ 167 MB/s ≈ **1.3 Gbit/s** of egress across the fleet before TLS and framing overhead.
- **Registry**: one entry per connection, say 100 bytes, is 1 GB in total; writes are connects and disconnects. If the average connection lasts 10 minutes, that is 10,000,000 ÷ 600 ≈ 17,000 connects per second plus the same number of disconnects, plus TTL refreshes. A modest Redis cluster handles that.

Two operating-system limits come up in practice. Every connection is a file descriptor, so per-process limits must be raised far above typical defaults. And a proxy that opens its own connection to each backend uses one local port per connection to a given backend address, and there are only about 64,000 ports; a layer-7 proxy fronting 250,000 connections to one gateway needs several source IP addresses or backend ports. This is one reason gateways are often fronted by a **layer-4 load balancer** that passes TCP through, so that the TLS and WebSocket work happens on the gateway itself.

### Load balancers and long-lived connections

Load balancers were designed for short requests, and long connections break several of their assumptions.

- **Balancing happens only at connect time.** A load balancer picks a gateway when the connection opens and then the connection stays there for hours. Adding a new gateway does not move existing users onto it. Least-connections balancing for new connections helps; periodically asking a fraction of clients to reconnect (closing with 1001 or 1012) rebalances the rest.
- **Sticky sessions are not needed for WebSockets** themselves, because a WebSocket is one TCP connection and cannot move. They *are* needed for long-polling fallbacks, where each poll is a new request that must reach the server holding that client's session state, unless that state is shared.
- **Idle timeouts** must be longer than the heartbeat interval, on every hop.
- **Deploys must drain.** Restarting a gateway disconnects every client on it. A good deploy stops sending new connections to the host, asks existing clients to move (close code 1012 with a hint to reconnect), spreads those closes over several minutes, and only then stops the process. A bad deploy restarts all gateways at once and causes a reconnect storm, covered in the next section.

### Slow consumers

A client on a weak mobile connection reads slowly. If the gateway keeps writing to it, the bytes pile up in the gateway's memory. One slow client is harmless; ten thousand slow clients during a big event can exhaust a host. Every gateway therefore needs a **bounded send queue per connection** and a policy for when it fills: drop messages that are safe to drop (a stale cursor position, a superseded price), coalesce updates (send only the latest score), or disconnect the client and let it resume from its last sequence number. The browser's `WebSocket.bufferedAmount` is the client-side view of the same problem, and the browser API has no built-in backpressure, which is why newer streaming APIs are being designed with it.

### Presence: who is online

**Presence** is the feature that shows whether another user is online, idle or offline, and sometimes when they were last seen. It sounds trivial and is one of the most expensive features in a real-time system, because its cost multiplies along the social graph.

The usual mechanism builds directly on heartbeats. When a user connects, their gateway writes `presence:user42 = online` with a time to live of, say, 60 seconds, and refreshes it with each heartbeat. When the user disconnects cleanly the key is deleted; when the connection silently dies, the key expires on its own. "Last seen" is the time of the last refresh. The TTL is what makes presence honest: without it, a gateway that crashes leaves every one of its users "online" forever.

The expensive part is telling other people. Suppose 10 million users are online, each has 100 contacts who are also online, and each user's status changes (online, idle, offline, typing) on average once every 2 minutes. Pushing every change to every online contact is 10,000,000 × 100 ÷ 120 ≈ **8.3 million presence messages per second**, many times the actual chat traffic. Real systems cut this down:

- **Pull on view, push for the visible.** Fetch presence for the contacts on screen when the list opens, and subscribe only to those; nobody needs live presence for 2,000 contacts.
- **Coarsen and debounce.** Do not announce "offline" until a user has been gone for 30–60 seconds, so that a brief network blip or a page reload does not send two status changes to every contact.
- **Skip it for large groups.** A 10,000-member channel shows a member count, not live dots for everyone.
- **Separate typing indicators**, which are short-lived and best-effort, from presence, which should be eventually correct.

Presence is a good example of eventual consistency being the right choice: a dot that is 30 seconds wrong harms nobody. See [[d10-chat-presence-offline]] for how a full chat design uses it.

```quiz
Q: A chat system has 300 gateways. Engineers publish every outgoing message on one Redis channel that all gateways subscribe to, and each gateway drops messages for users it does not hold. Traffic grows 3× and the team triples the gateways to 900. What happens to the inbound message rate each gateway must process?
- [ ] It drops to a third, because the load is spread over three times as many gateways
- [ ] It stays the same, because each gateway still holds the same number of users
- [x] It triples, because every gateway receives every message and total messages tripled
- [ ] It drops to zero for idle gateways
> With broadcast routing, each gateway processes the *total* message rate, regardless of how many gateways there are. Tripling traffic triples the load on every gateway, and adding gateways only adds more copies of that load (and more work for Redis, which now sends each message 900 times). Per-room or per-user topics, or a registry with direct routing, make each gateway's load proportional to the users it actually holds.
```

## Reconnect, resume tokens and missed events {#d6-reconnect-resume}

Every long-lived connection eventually drops: the user walks into a lift, a laptop sleeps, a gateway is redeployed, a load balancer times out. **Reconnect and resume** is the protocol that makes those drops invisible to the user. It has two halves. The client must come back without hammering the servers, and once it is back, it must receive exactly the events it missed, no fewer and ideally no duplicates, or be told clearly that it has to reload.

The key realisation is that **a socket is a delivery pipe, not a storage system**. Anything written to a socket that was already dead is gone. So the durable record of "what this user should receive" must live somewhere other than the connection, and the connection is only one way of reading it.

### Sequence numbers and resume tokens

Give every event in a user's (or a room's) stream a **sequence number** that increases by one, assigned by the service that persists the event. The client keeps the sequence number of the last event it fully processed. When it reconnects, it sends that number, and the server sends everything after it. This is the same cursor idea as the `since` parameter in polling and the `Last-Event-ID` header in SSE.

A **resume token** is the same thing made opaque. Instead of a bare number, the server gives the client a token that encodes the stream identity and position, and perhaps the gateway session, an expiry and a signature so the client cannot tamper with it. Opaque tokens let the server change what a position means later (for example from a per-user counter to an offset in a partitioned log) without changing clients.

Three rules make this work:

1. **Assign the sequence number where the event is persisted**, not in the gateway. If gateways numbered events, a user moving to another gateway would see a different numbering.
2. **The client advances its position only after processing an event**, not when it arrives, so a crash in the middle of handling an event causes a replay rather than a loss.
3. **The client ignores events at or below its position.** Replays overlap with frames that were still in flight when the connection broke, so duplicates are normal, and **at-least-once delivery plus deduplication** is the realistic guarantee ([[d4-delivery-semantics]]).

### The replay buffer, and when to give up

The server needs to keep recent events somewhere it can read by position: a per-user list in Redis, a Redis stream, a partition of a log such as Kafka, or the message store itself queried by sequence number. It cannot keep everything in a fast buffer forever, so it keeps a **bounded window**: the last N events, or the last T minutes. A client that comes back within the window gets a **replay**. A client whose position is older than the window gets a **resync**: "your position is too old; reload the current state (the latest 50 messages, the current document, the current scores) and continue live from there". Resync is not a failure; it is the designed path for a phone that was in a drawer all weekend.

```mermaid title="Reconnect and resume"
sequenceDiagram
  participant C as Client
  participant G as Gateway
  participant S as Event store
  Note over C,G: connection drops at seq 11
  C->>G: reconnect with token for seq 11 (after a jittered delay)
  G->>S: events after 11?
  alt position is inside the replay window
    S-->>G: events 12 to 17
    G-->>C: replay 12 to 17, then live events
  else position is older than the window
    S-->>G: too old
    G-->>C: RESYNC, load snapshot, then live events
  end
```

The simulation below runs both branches. One frame that was in flight before the drop arrives late, so you can see duplicate filtering at work.

```js title="resume-and-replay.js"
// Resuming a stream after a disconnect: per-user sequence numbers, a bounded replay buffer,
// duplicate filtering on the client, and a full resync when the gap is too old.
class UserStream {
  constructor(bufferSize) { this.seq = 0; this.buffer = []; this.size = bufferSize; }
  publish(payload) {
    const event = { seq: ++this.seq, payload };
    this.buffer.push(event);
    if (this.buffer.length > this.size) this.buffer.shift();   // oldest events fall out
    return event;
  }
  // The client says "the last event I processed was lastSeq".
  resume(lastSeq) {
    const oldest = this.buffer.length ? this.buffer[0].seq : this.seq + 1;
    if (lastSeq + 1 < oldest) return { kind: 'RESYNC', snapshotUpTo: this.seq };
    return { kind: 'REPLAY', events: this.buffer.filter((e) => e.seq > lastSeq) };
  }
}

class Client {
  constructor(name) { this.name = name; this.lastSeq = 0; this.seen = []; this.dupes = 0; }
  receive(e) {
    if (e.seq <= this.lastSeq) { this.dupes++; return; }        // already processed: ignore
    if (e.seq !== this.lastSeq + 1) throw new Error(`${this.name}: gap before ${e.seq}`);
    this.lastSeq = e.seq; this.seen.push(e.seq);
  }
}

function scenario(title, missed) {
  const stream = new UserStream(100);
  const client = new Client('phone');
  for (let i = 0; i < 10; i++) client.receive(stream.publish(`msg ${i}`));
  // connection drops; the last two frames were still in flight and will arrive late
  const late = [stream.publish('late a'), stream.publish('late b')];
  for (let i = 0; i < missed; i++) stream.publish(`while away ${i}`);
  client.receive(late[0]);                                       // one late frame trickles in
  const answer = stream.resume(client.lastSeq);
  console.log(`${title}: client last saw ${client.lastSeq}, server is at ${stream.seq}`);
  if (answer.kind === 'REPLAY') {
    for (const e of [...answer.events, late[1]]) client.receive(e);
    console.log(`  REPLAY ${answer.events.length} events -> client at ${client.lastSeq},` +
      ` duplicates ignored ${client.dupes}`);
  } else {
    client.lastSeq = answer.snapshotUpTo;                      // reload state, then stream on
    console.log(`  RESYNC: gap is older than the buffer; load a snapshot up to` +
      ` ${answer.snapshotUpTo} and continue from there`);
  }
  client.receive(stream.publish('next live event'));
  console.log(`  next live event accepted, client at ${client.lastSeq}`);
}
scenario('Short outage', 5);
scenario('Long outage ', 300);
```

```output
Short outage: client last saw 11, server is at 17
  REPLAY 6 events -> client at 17, duplicates ignored 1
  next live event accepted, client at 18
Long outage : client last saw 11, server is at 312
  RESYNC: gap is older than the buffer; load a snapshot up to 312 and continue from there
  next live event accepted, client at 313
```

In the short outage the client had processed events 1 to 10 before the drop, and one frame that was still in flight (11) arrived late, so it resumed from 11. The server replayed 12 to 17, and then the other in-flight frame (12) finally arrived: a duplicate, which the client recognised by its sequence number and ignored ("duplicates ignored 1"). No gap check fired, so no event was lost. In the long outage, 300 events had passed and the buffer held only the last 100, so the server answered with a resync instead of a partial replay that would have silently skipped 200 events. That is the most important property: **a client may be told to reload, but it is never handed a stream with a hole in it.**

Sizing the window is an estimate like any other. If a busy user receives 2 events per minute and you want to cover outages of up to 30 minutes, keep the last 60 events per user, with some margin. For 10 million active users × 100 events × 300 bytes, that is 300 GB, so per-user buffers in memory are expensive at that scale; teams often keep a small in-memory window for fast resumes and fall back to the durable message store (queried by sequence number) for longer gaps.

### Coming back gently: backoff and jitter

When one gateway crashes, all of its clients reconnect at once. If they all retry on the same schedule, they hit the surviving gateways in synchronised waves, many are refused, and they come back together again. This is a **reconnect storm** (a form of thundering herd), and it can take down the gateways that survived the first failure. The standard defence is **exponential backoff with jitter**: after each failed attempt, wait a random time between zero and a cap that doubles each time, up to a maximum. **Jitter** (the randomness) is what breaks the synchronisation; backoff alone only stretches the waves apart. The full treatment of retry policies is in [[d7-retry-strategies]] and [[c12-exponential-backoff]].

The simulation drops 20,000 clients at once onto servers that can accept 2,000 new connections per second.

```js title="reconnect-storm.js"
// A gateway holding 20,000 connections crashes at t = 0 and every client reconnects.
// The surviving gateways can accept 2,000 new connections per second (TLS + auth work);
// attempts beyond that are refused and the client retries according to its policy.
function mulberry32(seed) {
  return () => {
    seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const CLIENTS = 20000, CAPACITY_PER_TICK = 200, TICK = 0.1;   // 2,000 per second
const BASE = 1, CAP = 30;                                    // seconds

// [name, first-attempt window in seconds, delay after the n-th refusal]
const policies = [
  ['fixed 1 s, no jitter', 0, (n, r) => 1],
  ['exponential, no jitter', 0, (n, r) => Math.min(CAP, BASE * 2 ** n)],
  ['exponential + full jitter', 1, (n, r) => r() * Math.min(CAP, BASE * 2 ** n)],
  ['jitter + 10 s spread', 10, (n, r) => r() * Math.min(CAP, BASE * 2 ** n)],
];

for (const [name, spread, delay] of policies) {
  const r = mulberry32(1);
  // first attempt: all at once, or spread at random over a window
  let pending = Array.from({ length: CLIENTS }, () => ({ at: r() * spread, n: 0 }));
  let attempts = 0, peak = 0, done = 0, t = 0;
  const perSecond = new Map();
  while (pending.length && t < 3600) {
    const due = pending.filter((c) => c.at < t + TICK).sort((a, b) => a.at - b.at);
    pending = pending.filter((c) => c.at >= t + TICK);
    attempts += due.length;
    const sec = Math.floor(t + 1e-9);
    perSecond.set(sec, (perSecond.get(sec) || 0) + due.length);
    due.forEach((c, i) => {
      if (i < CAPACITY_PER_TICK) { done++; return; }        // accepted
      c.n++; c.at = t + TICK + delay(c.n - 1, r); pending.push(c);   // refused: back off
    });
    t = +(t + TICK).toFixed(1);
  }
  peak = Math.max(...perSecond.values());
  const refused = attempts - done;
  console.log(`${name.padEnd(26)} peak ${String(peak).padStart(5)}/s` +
    `  refused ${String(refused).padStart(7)}  all back after ${t.toFixed(1).padStart(6)} s`);
}
```

```output
fixed 1 s, no jitter       peak 20000/s  refused  990000  all back after  109.0 s
exponential, no jitter     peak 20000/s  refused  990000  all back after 2860.8 s
exponential + full jitter  peak 29444/s  refused   59233  all back after   34.9 s
jitter + 10 s spread       peak  2227/s  refused    1720  all back after   12.6 s
```

Read the four lines from top to bottom.

- **Fixed retries** keep all 20,000 clients in one wave. Every second, 2,000 get in and 18,000 are refused and retry together. Almost a million refused attempts, each costing the servers a TCP and often a TLS handshake.
- **Exponential backoff without jitter** keeps the single wave and makes it slower: the same refusals, now spread over 47 minutes because the shrinking wave waits up to 30 seconds between tries.
- **Backoff with full jitter** breaks the wave apart. Refused attempts drop from 990,000 to about 59,000 and everyone is back in 35 seconds. Its peak second is actually higher, because many clients retry within the first second after a short random wait; jitter fixes the *synchronisation*, not the initial spike.
- **Spreading the first attempt over 10 seconds** fixes the spike too: the peak falls to about the servers' capacity, almost nothing is refused, and everyone is back in under 13 seconds, faster than any other policy. This is why well-behaved systems also randomise the *first* reconnect, and why a draining gateway should tell clients to reconnect "within the next N seconds" rather than all at once.

Two further protections are worth naming. The server should be able to tell clients to back off (a close code such as 1013 "try again later" with a delay hint, or `retry:` in SSE). And gateways should protect themselves with **admission control**: refuse new connections cheaply, before doing TLS and authentication work, once they are at their connection-rate limit, as covered in [[d7-load-shedding]].

```quiz
Q: A client reconnects after 10 minutes offline and sends its last sequence number, 5,000. The server's replay buffer for that user holds events 5,400 to 5,900. What should the server do?
- [ ] Replay events 5,400 to 5,900; the client will catch up from there
- [ ] Reject the connection with close code 1008
- [x] Tell the client to resync: load a current snapshot, then continue with live events from 5,900
- [ ] Replay nothing and start sending live events from 5,901
> Events 5,001 to 5,399 are no longer in the buffer, so replaying from 5,400 would leave a silent gap: the client would believe it is up to date while missing 399 events. Starting live without a snapshot is the same bug, worse. The correct answer is an explicit resync, where the client reloads current state from the source of truth (or fetches the gap from the durable message store, if the design keeps one) and then streams live events. Code 1008 is for policy violations such as expired authentication, not for old positions.
```

## Failure walkthrough: a gateway host dies during a live event

A sports app pushes live scores and in-match chat over WebSockets to 3 million users through 30 gateways, about 100,000 connections each. Scores are published per match on pub/sub topics; chat is stored in a message store with per-room sequence numbers. At 20:15:00, during a final with 1.2 million viewers, gateway 17 is killed by the kernel for running out of memory.

1. **20:15:00** — Gateway 17's process dies. Its 100,000 TCP connections are reset by the operating system, so clients usually see an immediate close with code 1006 (abnormal). Clients whose phones were mid-handover may not notice for up to a heartbeat interval.
2. **20:15:00 to 20:15:02** — The load balancer's health check fails for gateway 17 and it is removed from rotation. Until then, a few reconnects are routed to it and fail; clients treat those as ordinary failed attempts and back off.
3. **20:15:00 to 20:15:12** — Clients reconnect with jittered delays spread over about ten seconds. The other 29 gateways each absorb about 3,400 new connections, roughly 3.4% above their previous load, within the headroom the fleet was sized with. If the fleet had been running at 99% of its memory limit, this step would cascade: the next gateway would run out of memory too. Headroom is the real defence against cascading gateway failure.
4. **Registry and presence** — Gateway 17's entries in the connection registry and its users' presence keys were not deleted, because it died without cleaning up. They expire within their 60-second TTL. For up to a minute some friends see these users as online, which is harmless. Direct messages routed to gateway 17 in that minute fail and are retried by the chat service after the next registry lookup, which now finds the new gateway.
5. **Missed events** — Each reconnecting client sends its resume tokens: the last score update for the match and the last chat sequence number for its room. Scores are a "latest value wins" stream, so the gateway sends the current score; no replay is needed. Chat replays the few messages each client missed from the room's buffer. Users see the chat catch up in a burst and no messages are lost.
6. **Root cause** — The gateway ran out of memory because a few thousand slow clients on congested mobile networks had unbounded send queues during the match's busiest minute. The fix is the bounded per-connection queue from the scaling section: coalesce score updates and disconnect clients whose chat backlog exceeds a limit, letting them resume.

**What if the pub/sub layer fails instead?** Gateways stay up and connections stay open, but no new events reach them. Users see a frozen score with no error, the worst kind of failure. Two defences help: gateways monitor their pub/sub subscription and, when it breaks, send clients a "degraded" status so the app can show a banner and fall back to polling the score API; and because chat messages are persisted before they are published, nothing is lost, and clients catch up through resume once pub/sub recovers.

**What if a whole region fails?** Clients reconnect to another region through global traffic management ([[d7-global-traffic]]). The surviving region must absorb a large reconnect wave, which is exactly when spreading reconnects over a longer window (tens of seconds) and admission control matter most. Resume tokens work across regions only if the event store is replicated there; otherwise clients resync.

## In real systems

**Chat and messaging apps** use WebSockets (or a custom protocol over TCP on mobile, such as MQTT or a proprietary binary protocol) with a gateway tier, a session registry and a durable message store. Messages are written to storage first and pushed second; when the recipient is offline, the system sends a mobile push notification through Apple's or Google's push services instead, and the app syncs on next open. See [[d10-chat-websocket-gateway]] for a full design.

**Notification feeds and AI chat interfaces** commonly use SSE or a streaming `fetch()` response, because the traffic is server-to-client and the client's own messages are ordinary `POST` requests. Streaming model output token by token is a large modern use of the SSE format.

**Collaborative editors** use WebSockets because edits flow constantly in both directions, combined with operational transformation or CRDTs for merging and with document snapshots for resync ([[d10-collaborative-docs]]).

**Managed services** exist for every layer: cloud API gateways that terminate WebSockets and call your backend per message, hosted pub/sub-to-WebSocket services, and libraries (Socket.IO, SockJS, SignalR, Spring's STOMP support) that add rooms, acknowledgements and fallback transports on top of the raw protocol. They save effort but not thinking: you still choose delivery guarantees, resume behaviour and what happens under overload.

## Trade-offs and alternatives

| Choice | Latency | Consistency of delivery | Cost | Complexity | Failure behaviour | Choose this when... |
|---|---|---|---|---|---|---|
| Short polling | Half the interval on average | Easy to make gap-free with a `since` cursor | Requests grow with users ÷ interval; mostly wasted | Lowest | Each poll independent; a failed poll is retried next tick | Freshness of tens of seconds is fine, or users are few |
| Long polling | About one round trip; small gap between polls | Gap-free with a cursor | One parked request per user; requests per update | Moderate; event-driven servers needed | Proxies may cut held requests; fall back to retry | A fallback when long-lived connections are blocked |
| SSE | One-way network latency | Built-in `Last-Event-ID` resume; you supply the replay | One connection per user (shared over HTTP/2) | Low; plain HTTP | Browser reconnects automatically | Server-to-client feeds, notifications, progress, streamed AI output |
| WebSocket | One-way latency, both directions; tiny framing | Whatever you build: sequence numbers, acks, resume | One connection per user; gateway tier | Highest: heartbeats, resume, routing all yours | Silent drops unless heartbeats; storms on mass disconnect | Frequent two-way messages: chat, games, collaboration, trading |
| Broadcast routing to gateways | Low | Same | Every gateway handles all traffic | Lowest | Simple | Few gateways, low traffic |
| Topic or registry routing | Low; registry adds a lookup | Same | Gateway load proportional to its own users | Moderate: subscriptions or registry to maintain | Stale registry entries until TTL | More than a handful of gateways |

## Common mistakes

**No heartbeats.** Without them, dead connections are discovered after many minutes, presence lies, and zombie sockets eat memory. Send pings every 20–30 seconds and close after about two missed replies.

**Treating the socket as the source of truth.** Pushing a message without persisting it first means a dropped connection loses it. Persist, then publish, then push; on reconnect, read from the store.

**No resume protocol.** "Reconnect and carry on" silently drops everything sent while the client was away. Use sequence numbers, a replay window and an explicit resync path.

**Reconnecting in lock-step.** Fixed retry intervals turn one gateway failure into a storm. Use exponential backoff with full jitter and randomise the first attempt.

**Broadcasting every message to every gateway.** It works in testing and fails at scale because per-gateway load stops depending on per-gateway users. Use topics or a registry.

**Unbounded per-connection buffers.** Slow clients turn into out-of-memory crashes during the busiest minute. Bound the queue, coalesce or drop safe-to-drop updates, and disconnect laggards so they resume.

**Authenticating only at connect time and skipping the `Origin` check.** Long-lived connections outlive tokens and permissions, and cookie-authenticated WebSockets are open to cross-site hijacking without an origin allow-list.

**Choosing WebSockets by default.** For one-way feeds, SSE is simpler; for slow-changing data, polling is simpler still. Pick the least powerful tool that meets the freshness requirement.

## Interview perspective

Real-time delivery appears inside many design problems: chat, notifications, live comments, ride tracking, collaborative editing, live dashboards. Interviewers rarely want a lecture on RFC 6455; they want to see that you pick a transport for a reason and then handle the stateful tier behind it.

> [!INTERVIEW] What a strong answer sounds like
> "Users only send messages a few times a minute but receive many, and they need them within a second, so I'll push. I'll use WebSockets because typing indicators and read receipts go both ways. Clients connect through an L4 load balancer to a gateway tier that only holds sockets. On connect, the gateway writes user-to-gateway into Redis with a 60-second TTL refreshed by heartbeats. The chat service persists each message with a per-conversation sequence number, then looks up the recipient's gateway and sends it there; group chats go through per-room topics. Clients reconnect with exponential backoff and jitter and send their last sequence number; the server replays from the store or tells them to resync. At 10 million concurrent users and about 30 KB per connection, that's roughly 40 gateway hosts at 250,000 connections each, plus headroom for a zone failure."

Questions to be ready for, and what a strong answer covers:

- **"WebSockets, SSE or polling for this feature?"** Direction of traffic, required freshness, client message frequency, infrastructure constraints. Say why the others are worse here, and mention that polling is right for slow-changing data.
- **"How do you scale WebSocket servers?"** Thin gateways, connection registry or topic subscriptions, pub/sub between services and gateways, L4 load balancing, memory per connection, draining on deploy.
- **"How does a message reach a user connected to a different server?"** Registry lookup and direct routing, or topic fan-out; explain why broadcasting does not scale.
- **"What happens when a gateway dies?"** Clients see an abnormal close, reconnect with jitter to other gateways, registry entries expire by TTL, events are replayed by sequence number. Mention headroom so the failure does not cascade.
- **"How do you implement presence?"** Heartbeat-refreshed TTL keys, debounce offline, pull-on-view for large contact lists, and an estimate of the fan-out cost.
- **"How do you guarantee no message is lost?"** Persist before push, per-stream sequence numbers, client acknowledgements or positions, replay window plus resync, idempotent client handling of duplicates.

Follow-ups interviewers push on: "What's the memory per connection and how many per box?", "How do you deploy without disconnecting everyone?", "What if the user is offline for a day?" (mobile push notification plus sync on open), "How do you keep message order in a group chat?" (sequence numbers assigned at one place per conversation, see [[d10-chat-ordering-delivery]]).

Mistakes that cost candidates: drawing a single WebSocket server with no plan for cross-server routing, saying "WebSockets guarantee delivery", forgetting heartbeats and dead-connection detection, and ignoring the reconnect storm when a server fails.

## Practice

### Easy: pick the transport

Choose short polling, long polling, SSE or WebSockets for each, and give one reason: (a) a build-log viewer that streams lines while a CI job runs; (b) a multiplayer drawing game where every player's strokes appear for everyone in real time; (c) a "your report is ready" indicator for a report that takes 2–10 minutes; (d) a stock ticker on a public web page; (e) a mobile app's unread-message badge that must work behind strict corporate proxies that kill long-lived connections.

> [!HINT] Hint
> Ask two questions for each: does the client need to send frequently on the same channel, and how fresh does the data need to be?

> [!HINT] Solution
> (a) SSE: one-way text stream, resumable with `Last-Event-ID` so a reconnect continues from the last line. (b) WebSockets: high-frequency messages in both directions, where the tiny framing matters. (c) Short polling every 10–15 seconds (or SSE if already available): the result is minutes away, so a few seconds of delay is invisible and polling needs no new infrastructure. (d) SSE: server-to-client updates to many anonymous viewers; works over HTTP/2 and through CDNs that support streaming. (e) Long polling, or short polling if freshness of 30 seconds is fine: long-lived connections are killed, so hold requests for less than the proxy's timeout or poll.

### Medium: size a notification gateway

A social app wants in-app notifications pushed over SSE. Peak concurrent users: 4 million. Each connection costs about 40 KB. Each host should run at most 70% of its 32 GB memory for connections. Heartbeat comments every 25 seconds. Users receive on average one notification every 3 minutes at peak, average 800 bytes. Hosts are in three zones and the fleet must survive the loss of one zone. Estimate: connections per host, number of hosts, heartbeat rate, notification rate and egress bandwidth.

> [!HINT] Hint
> Work out connections per host from memory first, then hosts needed for the load, then scale up so that two zones can carry everything.

> [!HINT] Solution
> **Per host**: 0.7 × 32 GB = 22.4 GB; 22.4 GB ÷ 40 KB ≈ 560,000 connections. In practice you would cap well below that (file descriptors, CPU for TLS, blast radius), say 200,000.
>
> **Hosts**: 4,000,000 ÷ 200,000 = 20 hosts for the load. To survive losing one of three zones, the remaining two zones must hold all 4 million: 20 × 3 ÷ 2 = **30 hosts**, 10 per zone.
>
> **Heartbeats**: 4,000,000 ÷ 25 = **160,000 comment lines per second** fleet-wide, about 5,300 per host at 30 hosts.
>
> **Notifications**: 4,000,000 ÷ 180 s ≈ **22,000 per second**. Egress: 22,000 × 800 bytes ≈ 17.8 MB/s ≈ **142 Mbit/s** plus overhead. Heartbeats add 160,000 × ~15 bytes ≈ 2.4 MB/s. The fleet is limited by connection count, not by bandwidth or message rate, which is typical.

### Hard: design live comments for a streaming event

A video platform shows live comments under a stream with up to 2 million concurrent viewers. Viewers post about 3,000 comments per second at peak. Every viewer should see comments within 2 seconds; it is acceptable to show a sample when the rate is too high to read. Viewers reconnect often on mobile. Design the transport, the fan-out path, how you cap the per-viewer message rate, and what a reconnecting viewer receives. Estimate the raw fan-out if every comment went to every viewer.

> [!HINT] Hint
> Compute the naive fan-out first. Then ask what a human can actually read, and where in the path you should reduce the stream.

> [!HINT] Solution
> **Naive fan-out**: 3,000 comments per second × 2,000,000 viewers = **6 billion deliveries per second**. Impossible, and pointless: nobody can read 3,000 comments per second.
>
> **Transport**: viewers mostly read, and posting a comment is an infrequent `POST`, so SSE (or WebSockets if the app already uses them for reactions) to a gateway tier. 2 million connections at 200,000 per host is 10 hosts, about 15 with zone headroom.
>
> **Reduce before fan-out**: a comment service persists each comment, then a **sampler** per stream produces a display feed of at most, say, 10 comments per second, chosen by rules (recent, from followed accounts, not flagged by moderation, a fair mix). It publishes this feed in **batches every 500 ms** on the stream's topic. Each gateway subscribes once per stream it has viewers for and writes the same batch to all its local viewers. Fan-out becomes 10 comments per second × 2,000,000 = 20 million comment deliveries per second, sent as 2 batches per second per viewer, so 4 million socket writes per second across 15 hosts, about 270,000 per host. Heavy but feasible; reduce to 5 per second or 1 batch per second if needed. A viewer's own comment is echoed to them directly so they always see it.
>
> **Personal items** (replies to the viewer) are routed through the registry to the viewer's gateway.
>
> **Reconnect**: live comments are ephemeral, so no full replay: the reconnecting viewer gets the last 20 sampled comments as a snapshot and then the live feed. Personal replies use sequence numbers and a replay window. Reconnects use jittered backoff; on gateway deploys, clients are told to reconnect within 30 seconds.
>
> **Failure**: if the sampler for a stream fails, a standby takes over by lease; viewers see a short pause, not an error. If the pub/sub layer lags, gateways drop stale batches rather than queueing them, because a comment from 30 seconds ago is no longer "live".

## Quick revision {#quick-revision}

- Four ways to get fresh data to a client: short polling (ask on a timer), long polling (server holds the request), SSE (one long HTTP response, server to client), WebSocket (upgraded two-way channel).
- Short polling: requests = users ÷ interval, mostly empty; average delay = half the interval. Fine for slow data and few users. Always poll with a `since` cursor.
- Long polling: about one round trip of delay, one parked request per user, hold time below every idle timeout; the classic fallback.
- WebSocket handshake: `GET` with `Upgrade: websocket`, `Sec-WebSocket-Key`; server answers `101` with `Sec-WebSocket-Accept` = base64(SHA-1(key + fixed GUID)). Then frames: text, binary, close, ping, pong. 2–14 bytes of framing. Client frames masked; use `wss://`.
- Close codes: 1000 normal, 1001 going away, 1006 abnormal (never sent), 1008 policy, 1009 too big, 1011 server error, 1012/1013 restart or try later.
- WebSocket security: auth at handshake (cookie, short-lived ticket, or first message), check `Origin` (cross-site WebSocket hijacking), re-check expiry and per-topic permissions, limit message size and rate.
- SSE: `text/event-stream`, fields `data`, `event`, `id`, `retry`, comment lines as heartbeats; `EventSource` reconnects automatically with `Last-Event-ID`; 204 stops it. No custom headers. Six-connection limit on HTTP/1.1, use HTTP/2; disable proxy buffering.
- Heartbeats every 20–30 s detect dead peers and keep NATs and load balancers from cutting idle connections.
- Gateways: thin, stateful, hold sockets. Route with a registry (user → gateway, TTL) or topic subscriptions; broadcasting to all gateways does not scale. L4 load balancing; balance only at connect; drain on deploy; bound per-connection send queues.
- Sizing: hosts = peak connections ÷ connections per host, × zones ÷ (zones − 1) for zone loss; memory = connections × KB per connection; heartbeats per second = connections ÷ interval.
- Presence: heartbeat-refreshed TTL keys; debounce offline; pull-on-view; cost = online users × online contacts ÷ seconds between changes.
- Resume: per-stream sequence numbers assigned where events are persisted; client sends last processed position (resume token); server replays from a bounded window or orders a resync; client drops duplicates. Persist before push.
- Reconnect storms: exponential backoff with full jitter, randomised first attempt, server back-off hints, admission control.

## Key takeaways {#key-takeaways}

- Pick the least powerful transport that meets the freshness requirement: polling for slow data, SSE for one-way streams, WebSockets for frequent two-way messages.
- Every push technique holds one connection per client, so cost is driven by concurrent users, and the server tier becomes stateful.
- A thin gateway tier plus a connection registry or topic subscriptions answers "which server holds this user?" without broadcasting everything everywhere.
- Connections fail silently, so heartbeats, TTL-based presence and bounded buffers are not optional.
- A socket is a pipe, not storage: persist first, number events per stream, and resume by sequence number with an explicit resync path.
- Mass reconnects are a predictable failure; jittered backoff and spread-out first attempts keep one dead server from taking down the rest.
