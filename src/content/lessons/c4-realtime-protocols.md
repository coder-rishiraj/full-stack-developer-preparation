---
summary: HTTP was built for the client to ask and the server to answer, but chat, live dashboards, notifications and integrations need the server to speak first. You will learn how WebSocket, Server-Sent Events, long polling, webhooks and WebTransport each solve that problem, what travels on the wire, and how to choose and operate them.
difficulty: intermediate
minutes: 75
objectives:
  - Explain why plain request/response HTTP cannot push data and compare the five main ways around it
  - Trace a WebSocket opening handshake and decode a frame, including masking, opcodes and close codes
  - Implement a Server-Sent Events stream and explain reconnection with Last-Event-ID
  - Design a webhook sender and receiver with signatures, timestamps, retries and deduplication
  - Choose between WebSocket, SSE, long polling, webhooks and WebTransport for a given product requirement
---

## Introduction

In plain HTTP the client always speaks first. A browser sends a request, the server answers, and the exchange is over. That model covers loading pages and calling APIs, but many products need the opposite direction: a chat message should appear the moment it is sent, a trading screen should update on every price tick, a build dashboard should show progress live, and a payment provider should tell your backend the instant a card payment succeeds. In each case the *server* has news and the client has not asked.

Engineers have built several answers to this, each a different trade between simplicity, efficiency and capability:

- **Long polling** keeps an ordinary HTTP request open until there is news.
- **Server-Sent Events (SSE)** keeps one HTTP response open and streams text events down it.
- **WebSocket** upgrades an HTTP connection into a two-way channel for messages in both directions.
- **Webhooks** reverse the roles between servers: the provider sends an HTTP request to *your* endpoint when something happens.
- **WebTransport** gives browsers multiple streams and unreliable datagrams over HTTP/3.

This lesson teaches each one from the wire up, then compares them. The protocol details matter in practice: most production incidents with realtime features come from proxies that buffer or time out connections, reconnection storms, missed events, and unsigned webhooks — all of which follow directly from how these protocols work. Browser behaviour described here comes from the HTML, WHATWG and IETF specifications; it was not run in a browser for this lesson.

## Before you start

- [[c4-http]] and [[c4-headers]] — requests, responses and headers; every technique here starts as HTTP.
- [[c4-keep-alive]] — persistent connections, which long-lived techniques rely on.
- [[c4-content-length-chunked]] — how a response body can be streamed without a known length.
- [[c4-http2]] and [[c4-http3]] — multiplexing and QUIC, which change the connection limits and enable WebTransport.
- [[c4-reverse-proxies]] — buffering and timeouts in proxies cause many realtime bugs.

## The intuition

Imagine waiting for a parcel.

**Polling** is phoning the depot every five minutes to ask "has it arrived?" — simple, but mostly wasted calls, and you learn about the parcel up to five minutes late. **Long polling** is phoning and saying "don't hang up until it arrives, or until thirty seconds pass" — you hear immediately, but you must call back after every answer. **SSE** is a radio station the depot broadcasts on: you tune in once and hear every announcement, but you cannot talk back on the same channel. **WebSocket** is an open phone line where both sides can speak whenever they like. A **webhook** is giving the depot your phone number so they call *you* — no open line at all, but you need a phone that can receive calls (a public HTTP endpoint) and a way to check the caller is really the depot.

The analogy hides one important thing: every open line costs the server memory and a socket, and every intermediary (proxies, load balancers, mobile networks) may silently hang up on a quiet line. Keeping lines alive and knowing when they died is most of the engineering.

## WebSocket Handshake, Frames & Heartbeats {#c4-websocket}

**WebSocket** (RFC 6455, 2011) is a protocol that turns one HTTP connection into a persistent, full-duplex channel: after a short HTTP handshake, either side can send **messages** at any time, with only a few bytes of framing overhead each. Browsers expose it as the `WebSocket` API; servers implement it in every major stack (in Java, Jakarta WebSocket, Spring's WebSocket support and Netty). It is the standard choice when both directions are frequent and latency matters: chat, multiplayer games, collaborative editors, live trading.

### The opening handshake

A WebSocket connection starts as an HTTP/1.1 `GET` asking to **upgrade** the protocol:

```http title="Opening handshake"
GET /chat HTTP/1.1
Host: server.example.com
Upgrade: websocket
Connection: Upgrade
Sec-WebSocket-Key: dGhlIHNhbXBsZSBub25jZQ==
Sec-WebSocket-Version: 13
Origin: https://app.example.com
Sec-WebSocket-Protocol: chat.v2

HTTP/1.1 101 Switching Protocols
Upgrade: websocket
Connection: Upgrade
Sec-WebSocket-Accept: s3pPLMBiTxaQ9kYGzzhZRbK+xOo=
Sec-WebSocket-Protocol: chat.v2
```

After the `101 Switching Protocols` response, the same TCP connection stops carrying HTTP and carries WebSocket frames. The URL scheme is `ws://` for plain TCP and `wss://` for TLS; use `wss://` in production, because besides confidentiality, many proxies interfere with unencrypted upgrade requests.

`Sec-WebSocket-Key` is a random 16-byte value, Base64-encoded. The server proves it understood the WebSocket request by appending a fixed GUID from the RFC, hashing with SHA-1 and Base64-encoding the result:

```java title="WsAccept.java"
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;

public class WsAccept {
    // Fixed GUID from RFC 6455; every WebSocket server uses the same one.
    static final String GUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11";

    static String accept(String clientKey) throws Exception {
        MessageDigest sha1 = MessageDigest.getInstance("SHA-1");
        byte[] hash = sha1.digest((clientKey + GUID).getBytes(StandardCharsets.US_ASCII));
        return Base64.getEncoder().encodeToString(hash);
    }

    public static void main(String[] args) throws Exception {
        String key = "dGhlIHNhbXBsZSBub25jZQ==";
        System.out.println("Sec-WebSocket-Key:    " + key);
        System.out.println("Sec-WebSocket-Accept: " + accept(key));
    }
}
```

```output
Sec-WebSocket-Key:    dGhlIHNhbXBsZSBub25jZQ==
Sec-WebSocket-Accept: s3pPLMBiTxaQ9kYGzzhZRbK+xOo=
```

The output matches the example in RFC 6455. This is **not** security: SHA-1 here is not protecting anything, and anyone can compute the value. Its only job is to stop a non-WebSocket server (or a cache replaying an old response) from accidentally appearing to accept the upgrade.

Two other headers matter. `Sec-WebSocket-Protocol` lets the client offer application subprotocols (here a versioned chat protocol) and the server pick one. `Origin` is sent by browsers and is the server's main defence against **Cross-Site WebSocket Hijacking**: WebSocket is not subject to CORS ([[c4-cors]]), and browsers attach cookies to the handshake, so a malicious page could open a socket to your server using the victim's session. The server must check `Origin` against an allowlist, or authenticate with something a foreign page cannot send.

Authentication itself is awkward because the browser `WebSocket` constructor cannot set custom headers such as `Authorization`. Common patterns are a session cookie (with an `Origin` check), a short-lived single-use ticket obtained from a normal authenticated API call and passed in the URL query, or an authentication message sent as the first frame before the server accepts anything else. Tokens in URLs can end up in logs, which is why the ticket should expire within seconds.

### Frames

After the handshake, data travels in **frames**. A message may be one frame or split across several (fragmentation). The header is compact — two bytes for small frames:

| Field | Bits | Meaning |
|---|---|---|
| FIN | 1 | This is the last frame of the message |
| RSV1–3 | 3 | Reserved for extensions (RSV1 marks a compressed message with `permessage-deflate`) |
| Opcode | 4 | `0x0` continuation, `0x1` text (UTF-8), `0x2` binary, `0x8` close, `0x9` ping, `0xA` pong |
| MASK | 1 | Payload is masked; must be 1 for client-to-server frames |
| Payload length | 7 | 0–125 is the length; 126 means a 16-bit length follows; 127 means a 64-bit length follows |
| Masking key | 32 | Present only when MASK is 1 |

Every frame a **client** sends must be **masked**: XORed with a fresh random 4-byte key. The reason is not privacy (the key is in the frame) but protecting badly written intermediaries. Researchers showed that attacker-controlled bytes sent through a socket could look like an HTTP request to a transparent proxy and poison its cache; unpredictable masking makes it impossible for a script to choose the bytes on the wire. Server-to-client frames are not masked.

This program builds the masked text frame for "Hello", using the masking key from the RFC's example, and decodes it again:

```java title="WsFrame.java"
import java.nio.charset.StandardCharsets;

public class WsFrame {
    // Builds a single unfragmented, masked text frame as a browser client would send it.
    static byte[] clientTextFrame(String text, byte[] mask) {
        byte[] payload = text.getBytes(StandardCharsets.UTF_8);
        if (payload.length > 125) throw new IllegalArgumentException("demo handles short frames");
        byte[] frame = new byte[2 + 4 + payload.length];
        frame[0] = (byte) 0x81;                    // FIN=1, opcode=0x1 (text)
        frame[1] = (byte) (0x80 | payload.length); // MASK=1, 7-bit length
        System.arraycopy(mask, 0, frame, 2, 4);
        for (int i = 0; i < payload.length; i++) {
            frame[6 + i] = (byte) (payload[i] ^ mask[i % 4]);
        }
        return frame;
    }

    static String unmask(byte[] frame) {
        int len = frame[1] & 0x7F;
        byte[] out = new byte[len];
        for (int i = 0; i < len; i++) {
            out[i] = (byte) (frame[6 + i] ^ frame[2 + (i % 4)]);
        }
        return new String(out, StandardCharsets.UTF_8);
    }

    public static void main(String[] args) {
        byte[] mask = {0x37, (byte) 0xfa, 0x21, 0x3d};
        byte[] frame = clientTextFrame("Hello", mask);
        StringBuilder hex = new StringBuilder();
        for (byte b : frame) hex.append(String.format("%02x ", b));
        System.out.println("frame:    " + hex.toString().trim());
        System.out.println("FIN:      " + ((frame[0] & 0x80) != 0));
        System.out.println("opcode:   " + (frame[0] & 0x0F));
        System.out.println("masked:   " + ((frame[1] & 0x80) != 0));
        System.out.println("length:   " + (frame[1] & 0x7F));
        System.out.println("payload:  " + unmask(frame));
    }
}
```

```output
frame:    81 85 37 fa 21 3d 7f 9f 4d 51 58
FIN:      true
opcode:   1
masked:   true
length:   5
payload:  Hello
```

`81` is FIN plus opcode 1 (text). `85` is the MASK bit (`0x80`) plus length 5. The next four bytes are the key, and the last five are "Hello" XORed with the key byte by byte (`'H'` is `0x48`, and `0x48 ^ 0x37 = 0x7f`). The whole message costs six bytes of overhead; the same update sent as a new HTTP request would carry hundreds of bytes of headers.

Text frames must contain valid UTF-8, and a receiver must close the connection if they do not. Binary frames carry anything, often protobuf or MessagePack. The **permessage-deflate** extension (RFC 7692) compresses messages and is negotiated in the handshake with `Sec-WebSocket-Extensions`; it saves bandwidth at the cost of per-connection compression memory, which adds up across a hundred thousand sockets.

### Control frames, heartbeats and closing

**Control frames** — close, ping and pong — have payloads of at most 125 bytes, cannot be fragmented, and may be interleaved between fragments of a data message. A **ping** asks the peer to answer with a **pong** carrying the same payload. Servers use them as **heartbeats**, for two reasons. First, intermediaries such as load balancers and NAT devices drop connections that have been idle for a while — often 60 seconds or a few minutes — and a regular ping keeps traffic flowing. Second, TCP can take a very long time to notice that a peer vanished (a phone lost signal, a laptop lid closed), so the server sends a ping every 20–30 seconds and closes the socket if no pong arrives within a timeout, freeing its memory. Browsers answer pings automatically, but the JavaScript API cannot send pings, so client-side liveness checks are done with application-level messages such as `{"type":"ping"}`.

Closing is a handshake too. One side sends a **close frame** with a two-byte status code and optional reason; the other replies with a close frame; then the TCP connection is closed (by the server, normally). Common codes:

| Code | Meaning |
|---|---|
| 1000 | Normal closure |
| 1001 | Going away (server shutting down, page navigating away) |
| 1002 | Protocol error |
| 1003 | Unsupported data type |
| 1006 | Abnormal closure — reported locally when the connection dropped with no close frame; never sent on the wire |
| 1008 | Policy violation (for example, failed authentication) |
| 1009 | Message too big |
| 1011 | Server hit an unexpected error |

A client that sees 1006 knows the network failed rather than the server deciding to close, and should reconnect with **exponential backoff and jitter** ([[c12-jitter]]). Without jitter, a server restart that drops 100,000 sockets brings 100,000 reconnects in the same second.

### Things WebSocket does not give you

WebSocket delivers messages in order on one TCP connection, but it has no built-in message acknowledgement, no replay after a reconnect, no request/response correlation and no topics. Applications add these themselves: each message gets a sequence number, the client acknowledges or reports the last number it saw when reconnecting, and the server replays what was missed from a buffer or log ([[d6-reconnect-resume]]). Higher-level protocols such as STOMP (which Spring's messaging support uses over WebSocket) add destinations and subscriptions.

Backpressure is also manual. The browser `WebSocket.send()` never blocks; data queues in memory and `bufferedAmount` reports how much is waiting. A server writing faster than a slow client reads must bound per-connection queues and drop or disconnect slow consumers. A newer `WebSocketStream` API with built-in backpressure exists in some browsers but is not universally available.

Finally, RFC 8441 defines how to run WebSocket over an HTTP/2 stream (using the extended `CONNECT` method) and RFC 9220 does the same for HTTP/3, so a WebSocket need not occupy its own TCP connection. Support in browsers, proxies and servers varies, and most deployments still use the HTTP/1.1 upgrade.

## Server-Sent Events {#c4-sse}

**Server-Sent Events (SSE)** is a standard, defined in the HTML Living Standard, for a server to push a stream of text events to a client over one long-lived HTTP response. The browser API is `EventSource`. Unlike WebSocket, SSE is one-way (server to client) and is plain HTTP from start to finish, which makes it simpler to deploy through existing proxies, load balancers and authentication. It suits notifications, live feeds, progress updates, dashboards and streaming the tokens of an LLM response.

### The format

The client sends an ordinary `GET` with `Accept: text/event-stream`. The server answers `200` with `Content-Type: text/event-stream` and never finishes the body; instead it writes events as they occur:

```http title="An SSE response stream"
HTTP/1.1 200 OK
Content-Type: text/event-stream
Cache-Control: no-store

retry: 5000

: heartbeat

id: 41
event: price
data: {"sym":"ACME","px":101.5}

data: line one
data: line two

```

The format is UTF-8 text, line by line. An event is a group of `field: value` lines ended by a **blank line**. `data` holds the payload; several `data` lines in one event are joined with newlines. `event` names the event type (default `message`), which the client listens for with `addEventListener('price', ...)`. `id` sets the **last event id**. `retry` tells the client how many milliseconds to wait before reconnecting. A line starting with `:` is a comment, ignored by clients, and is commonly sent every 15–30 seconds as a heartbeat so idle proxies do not close the connection.

This parser handles the core rules, including an event split across two network chunks:

```js title="sse-parser.js"
// A minimal parser for the text/event-stream format, fed one chunk at a time.
function createSseParser(onEvent) {
  let buffer = '';
  let data = [];
  let event = 'message';
  let id = null;
  return function feed(chunk) {
    buffer += chunk;
    let newline;
    while ((newline = buffer.indexOf('\n')) >= 0) {
      const line = buffer.slice(0, newline).replace(/\r$/, '');
      buffer = buffer.slice(newline + 1);
      if (line === '') {
        // A blank line ends the event; an event with no data lines is not dispatched.
        if (data.length > 0) onEvent({ event, data: data.join('\n'), id });
        data = [];
        event = 'message';
        continue;
      }
      if (line.startsWith(':')) continue; // comment, often used as a heartbeat
      const colon = line.indexOf(':');
      const field = colon === -1 ? line : line.slice(0, colon);
      let value = colon === -1 ? '' : line.slice(colon + 1);
      if (value.startsWith(' ')) value = value.slice(1);
      if (field === 'data') data.push(value);
      else if (field === 'event') event = value;
      else if (field === 'id') id = value;
    }
  };
}

const feed = createSseParser((e) => console.log(e));
feed(': heartbeat\n\n');
feed('id: 41\nevent: price\ndata: {"sym":"ACME",');
feed('"px":101.5}\n\n');
feed('data: line one\ndata: line two\n\n');
```

```output
{ event: 'price', data: '{"sym":"ACME","px":101.5}', id: '41' }
{ event: 'message', data: 'line one\nline two', id: '41' }
```

The heartbeat produces nothing. The price event arrives in two chunks — TCP and proxies split data arbitrarily — and the parser waits for the blank line before dispatching. The second event has no `id` line, yet still reports `41`: the last event id persists until a new `id` replaces it, exactly as the specification says, because it represents the client's position in the stream. The `event` field, by contrast, resets after each event. (The real algorithm has a few more rules, such as ignoring `id` values containing a null character and validating `retry`; this parser omits them for brevity.)

### Reconnection and resuming

SSE's best feature is built-in recovery. If the connection drops, `EventSource` reconnects automatically after the `retry` delay and sends a `Last-Event-ID` header with the last id it received. A server that keeps recent events in a buffer (or reads them from a log such as Kafka or a Redis stream) can replay everything after that id, so the client misses nothing. Making the `id` a monotonic sequence number or a log offset turns this into a reliable resume protocol with almost no client code.

The rules for stopping are specific. If the server responds with `204 No Content`, or with any status other than `200`, or with a different `Content-Type`, the browser fails the connection and does **not** reconnect. A server that wants a client to stop permanently should therefore answer the reconnect with `204`.

### Limits and operational traps

SSE carries only UTF-8 text, so binary data must be Base64-encoded. The `EventSource` API cannot set request headers (it can only choose whether to send cookies with `withCredentials`), so token-based authentication needs a cookie, a query-string ticket, or a `fetch()`-based SSE client that reads the stream manually. Over HTTP/1.1, each open SSE stream occupies one of the browser's roughly six connections per origin, shared across all tabs — open the app in seven tabs and the seventh hangs. Over HTTP/2 and HTTP/3 the streams are multiplexed on one connection and the limit effectively disappears, which is a strong reason to serve SSE over HTTP/2.

The most common production bug is **buffering**. A reverse proxy or compression middleware that collects the response before forwarding it holds events back for seconds or until the buffer fills. With nginx, disable proxy buffering for the route or send the `X-Accel-Buffering: no` response header; avoid compressing event streams or flush the compressor after every event ([[c4-proxy-buffering-timeouts]]). Proxy read timeouts must be longer than the heartbeat interval.

In Spring MVC, a controller returns an `SseEmitter` and calls `emitter.send(...)` from another thread; in WebFlux it returns `Flux<ServerSentEvent<T>>` ([[c6-mvc-async]]). Either way, each open stream is a held-open request, so size thread pools or use virtual threads or a reactive server accordingly.

## Long Polling {#c4-long-polling}

**Long polling** is a technique for near-realtime updates using nothing but ordinary HTTP requests. The client sends a request; instead of answering immediately with "nothing new", the server **holds the request open** until there is news or a timeout passes, then responds. The client immediately sends the next request. It predates WebSocket and SSE (it was the core of the "Comet" techniques of the late 2000s) and still matters because it works through every proxy, firewall and HTTP library.

### Compared with short polling

**Short polling** asks on a fixed interval — `GET /messages?after=17` every five seconds. Most responses are empty, each costs a full request, and a message waits on average half the interval. Long polling replaces the interval with a held request, so news is delivered as soon as it exists and empty responses happen only at the timeout.

The following simulation shows a server that parks requests and a client that always re-polls with the last id it saw:

```js title="long-polling.js"
// Server side: a long-poll request waits until a message arrives or 30 s pass.
const waiting = [];
const log = [];
function poll(afterId) {
  const ready = log.filter((m) => m.id > afterId);
  if (ready.length > 0) return Promise.resolve(ready);
  return new Promise((resolve) => {
    const entry = { afterId, resolve };
    entry.timer = setTimeout(() => {
      waiting.splice(waiting.indexOf(entry), 1);
      resolve([]); // timed out: empty response, client re-polls
    }, 30_000);
    waiting.push(entry);
  });
}
function publish(text) {
  const msg = { id: log.length + 1, text };
  log.push(msg);
  for (const w of waiting.splice(0)) {
    clearTimeout(w.timer);
    w.resolve(log.filter((m) => m.id > w.afterId));
  }
}

// Client side: always re-poll, passing the last id it has seen.
const start = Date.now();
async function client() {
  let lastId = 0;
  for (let round = 1; round <= 4; round++) {
    const msgs = await poll(lastId);
    const t = ((Date.now() - start) / 1000).toFixed(0);
    console.log(`t=${t}s round ${round}:`, msgs.map((m) => m.text));
    if (msgs.length) lastId = msgs[msgs.length - 1].id;
  }
}
client();
setTimeout(() => publish('hello'), 5_000);
setTimeout(() => { publish('a'); publish('b'); }, 50_000);
```

```output
t=5s round 1: [ 'hello' ]
t=35s round 2: []
t=50s round 3: [ 'a' ]
t=50s round 4: [ 'b' ]
```

Here the network is replaced by function calls so the timing is visible (in Node this takes 50 real seconds; the lesson runner uses a virtual clock). Round 1 waits five seconds and returns `hello` the moment it is published. Round 2 has nothing to receive and times out after 30 seconds with an empty response — the client re-polls at once. Round 3 shows a subtle point: `a` resolved the waiting request, so `b`, published a moment later, arrived while no request was parked. It was not lost, because the client polls with `after=1` and the server keeps a log; round 4 picks it up immediately. **The cursor is what makes long polling reliable**. A design that only delivers to requests that happen to be waiting loses every message published between a response and the next request.

### Costs and pitfalls

Each delivered batch costs a full HTTP request and response, with headers, plus a gap between response and re-poll. Under high message rates, long polling degenerates into rapid polling, and SSE or WebSocket become much cheaper. Every waiting client holds a server connection and, in a thread-per-request server, a thread; use asynchronous request handling (Servlet async, Spring `DeferredResult`, WebFlux) or virtual threads so ten thousand idle waiters do not need ten thousand platform threads. Choose the hold timeout below every proxy and load balancer's idle timeout (commonly 20–30 seconds) so intermediaries never cut the request first. And on HTTP/1.1, a held request occupies one of the browser's per-origin connections, like SSE. RFC 6202 documents these issues.

Long polling remains a sensible fallback when WebSocket is blocked by a corporate proxy, and libraries such as Socket.IO start with it or fall back to it. Some server-to-server APIs, such as change feeds and configuration watches, also use it because it needs nothing beyond HTTP.

## Webhooks, Signatures & Retries {#c4-webhooks}

A **webhook** is an HTTP callback: when an event happens in one system, it sends an HTTP request — usually a `POST` with a JSON body — to a URL that another system registered in advance. Payment providers notify merchants that a payment succeeded, source-hosting platforms notify CI servers that code was pushed, and SaaS tools notify each other about new tickets or signed documents. Webhooks are the server-to-server answer to "tell me when something happens": nobody holds a connection open, the receiver just needs a public HTTPS endpoint.

### What a delivery looks like

```http title="A webhook delivery"
POST /webhooks/payments HTTP/1.1
Host: shop.example.com
Content-Type: application/json
Webhook-Id: evt_1
Webhook-Timestamp: 1700000000
Webhook-Signature: v1,<base64 HMAC-SHA256>

{"id":"evt_1","type":"payment.succeeded","created":1700000000,"data":{"paymentId":"pay_9","amount":4200}}
```

The body carries a unique **event id**, an event **type**, a timestamp and the event data (sometimes only an id, so the receiver fetches the current state through the provider's API). The headers carry the signature. The header names above follow the community **Standard Webhooks** specification; large providers use their own names with the same ideas — for example, a single `Stripe-Signature` header with `t=` timestamp and `v1=` signature, or GitHub's `X-Hub-Signature-256: sha256=<hex>`.

### Verifying the sender

A webhook endpoint is a public URL. Anyone who discovers it can send a fake `payment.succeeded` and ship goods for free. Senders therefore sign each delivery with **HMAC** (hash-based message authentication code): the provider and the receiver share a secret, and the provider sends `HMAC-SHA256(secret, signed_content)`. Only someone with the secret can produce a matching value. Including a timestamp in the signed content and rejecting old timestamps stops **replay attacks**, where an attacker re-sends a genuine captured delivery.

```java title="WebhookVerify.java"
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

public class WebhookVerify {
    static final long TOLERANCE_SECONDS = 300;

    static String sign(byte[] secret, long timestamp, String body) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret, "HmacSHA256"));
        // Signing timestamp + body binds the signature to this moment and this exact payload.
        byte[] tag = mac.doFinal((timestamp + "." + body).getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(tag);
    }

    static String verify(byte[] secret, long timestamp, String body, String signature,
                         long now) throws Exception {
        if (Math.abs(now - timestamp) > TOLERANCE_SECONDS) return "rejected: stale timestamp";
        byte[] expected = sign(secret, timestamp, body).getBytes(StandardCharsets.US_ASCII);
        byte[] received = signature.getBytes(StandardCharsets.US_ASCII);
        // isEqual compares in time independent of where the first difference is.
        return MessageDigest.isEqual(expected, received) ? "accepted" : "rejected: bad signature";
    }

    public static void main(String[] args) throws Exception {
        byte[] secret = "whsec_demo_secret".getBytes(StandardCharsets.UTF_8);
        long ts = 1_700_000_000L;
        String body = "{\"id\":\"evt_1\",\"type\":\"payment.succeeded\",\"amount\":4200}";
        String sig = sign(secret, ts, body);
        System.out.println("signature: " + sig);
        System.out.println("genuine:   " + verify(secret, ts, body, sig, ts + 10));
        String tampered = body.replace("4200", "1");
        System.out.println("tampered:  " + verify(secret, ts, tampered, sig, ts + 10));
        System.out.println("replayed:  " + verify(secret, ts, body, sig, ts + 3600));
    }
}
```

```output
signature: c4d456b18061d8fe1c726c92dbe8e0da750ddec5927e2f690bc4a2ab9ed4db6f
genuine:   accepted
tampered:  rejected: bad signature
replayed:  rejected: stale timestamp
```

This follows the common "timestamp, dot, body" scheme with a hex signature; check your provider's documentation for its exact signed string and encoding. Three details are easy to get wrong. First, the signature covers the **raw request bytes**. If a framework parses the JSON and you re-serialise it, whitespace or key order may change and a genuine signature will fail; read the raw body (in Spring, take a `@RequestBody byte[]` or `String` on the webhook route) and verify before parsing. Second, compare with a **constant-time** function such as `MessageDigest.isEqual`, not `String.equals`, which returns as soon as a character differs and can leak through timing how much of a forged signature was right. Third, check the timestamp tolerance (five minutes is typical) and keep server clocks synchronised. Providers usually let you hold two secrets during rotation, so verify against each active secret.

### Retries, duplicates and ordering

Delivery is unreliable — the receiver may be deploying, slow or down — so senders retry. A typical policy treats any `2xx` as success and anything else (including a timeout of around 10–30 seconds) as failure, retrying with exponential backoff for hours or days, then marking the endpoint failed and alerting its owner. Some providers disable endpoints that keep failing.

Retries mean **at-least-once delivery**: the same event can arrive twice, for example when your handler succeeded but the `200` response was lost. The receiver must be **idempotent**: record each processed event id (with a unique constraint, [[c12-db-unique-guards]]) and skip ids already seen. Deliveries can also arrive **out of order** — a `payment.refunded` before the retry of `payment.succeeded`. Do not assume order; compare timestamps or versions, or fetch the object's current state from the provider's API when an event arrives.

The receiving endpoint should do as little as possible synchronously: verify the signature, store the event durably (a table or queue), return `200` quickly, and process asynchronously ([[c11-transactional-outbox]] covers durable hand-off). Slow inline processing causes sender timeouts, which cause retries, which cause duplicate load at the worst possible moment.

### Sending webhooks

If you build the sending side, the same ideas apply in reverse. Write events to a durable outbox in the same transaction as the business change, so an event is never lost or sent for a change that rolled back. Deliver from workers with per-endpoint queues, so one slow customer endpoint cannot delay everyone. Sign every delivery, include an event id and timestamp, retry with backoff and jitter, and expose delivery logs and manual redelivery to customers. Because customers choose the URL, protect against **Server-Side Request Forgery (SSRF)**: resolve the host and refuse private, loopback and cloud-metadata addresses, otherwise a customer can make your servers call your own internal network.

## WebTransport {#c4-webtransport}

**WebTransport** is a newer browser API and protocol for low-latency, two-way communication between a browser and a server over **HTTP/3** (and so over QUIC). Where WebSocket gives one ordered stream of messages on a TCP connection, WebTransport gives a session that can open many independent streams in both directions and also send **unreliable datagrams** — packets that may be lost or arrive out of order but are never delayed by retransmission. It targets cases where WebSocket's single ordered stream hurts: games, live media, remote desktop and other interactive applications that prefer fresh data over complete data.

### Why it exists

WebSocket runs over TCP, which delivers bytes strictly in order. If one packet is lost, every message behind it waits for the retransmission — **head-of-line blocking** ([[c4-http2-multiplexing]] explains the same problem for HTTP/2). For a game sending player positions sixty times a second, a position from 100 ms ago is useless once a newer one exists; waiting for it only adds lag. Before WebTransport, the only browser way to send unreliable data was WebRTC data channels, which bring a complex peer-to-peer stack (ICE, DTLS, SCTP) that is awkward for client–server use. QUIC ([[c4-quic-streams]]) already provides independent streams and datagrams (RFC 9221); WebTransport exposes them to web pages.

### How it works

A session starts with an HTTP/3 extended `CONNECT` request with `:protocol` set to `webtransport`, to a URL on the server. Once accepted, the session can:

- open **bidirectional streams** and **unidirectional streams**, each reliable and ordered *within itself*, but independent of each other, so loss on one stream does not stall the others;
- send and receive **datagrams**, unreliable and unordered, limited to what fits in one QUIC packet (roughly 1,200 bytes is a safe size).

```js title="WebTransport in a browser (not run here)"
const transport = new WebTransport('https://game.example.com:4433/session');
await transport.ready;

// Unreliable, unordered: fine for frequent position updates.
const writer = transport.datagrams.writable.getWriter();
await writer.write(new Uint8Array([1, 0, 42, 17]));

// Reliable, ordered stream: for chat messages or game events that must arrive.
const stream = await transport.createBidirectionalStream();
const w = stream.writable.getWriter();
await w.write(new TextEncoder().encode('join room 7'));
```

The API is built on WHATWG Streams, so backpressure comes built in: `write()` returns a promise that waits when the transport cannot accept more. This block needs a browser with WebTransport and a server that speaks it, so it was not run for this lesson.

### Status and trade-offs

The protocol is still being finalised: the IETF WebTransport over HTTP/3 document and the W3C API were drafts at the time of writing, alongside a draft for running WebTransport over HTTP/2 when UDP is blocked. Chromium-based browsers have shipped it since Chrome 97 and Firefox since version 114; Safari support arrived later than the others, so check current compatibility data before relying on it. Server support is thinner than for WebSocket — it requires an HTTP/3 server with WebTransport support, and many load balancers and proxies do not yet forward it. UDP is blocked on some corporate networks, so production applications keep a WebSocket fallback.

Choose WebTransport when unreliable or independently ordered delivery measurably improves the product — real-time games, live video contribution, cloud gaming input — and you control the server stack. For chat, notifications and dashboards, where every message must arrive in order, WebSocket or SSE remain simpler and universally supported.

## Choosing between them

| | Short / long polling | SSE | WebSocket | Webhooks | WebTransport |
|---|---|---|---|---|---|
| Direction | Client pulls | Server → client | Both | Server → server | Both |
| Transport | Plain HTTP requests | One long HTTP response | Upgraded TCP connection (or HTTP/2, HTTP/3 stream) | One HTTP request per event | HTTP/3 over QUIC |
| Data | Anything | UTF-8 text | Text or binary | Anything (usually JSON) | Binary streams and datagrams |
| Built-in reconnect / resume | Client loop with cursor | Yes (`Last-Event-ID`) | No | Sender retries | No |
| Works through any proxy | Yes | Mostly (watch buffering) | Usually (needs upgrade support, idle timeouts) | Yes | Needs HTTP/3 and UDP |
| Browser support | Universal | Universal | Universal | Not a browser feature | Partial |
| Typical use | Fallback, simple feeds | Notifications, feeds, LLM token streams | Chat, collaboration, games | Integrations between companies | Games, live media |

A useful order of questions: Is the receiver a server rather than a browser? Use a webhook. Does the client only need to receive? Start with SSE. Do both sides send frequently with low latency? Use WebSocket. Does stale data hurt more than lost data? Consider WebTransport with a fallback. Are WebSocket and SSE blocked or unavailable? Fall back to long polling.

## How it works internally: scaling persistent connections

Persistent connections change the shape of a backend. A stateless REST server holds a connection for milliseconds; a WebSocket or SSE server holds one per online user for hours. A few consequences follow.

```mermaid title="Fan-out across connection servers"
flowchart LR
  U1["User A"] --> G1["Gateway node 1"]
  U2["User B"] --> G2["Gateway node 2"]
  U3["User C"] --> G2
  S["Chat service"] --> P["Pub/sub bus"]
  P --> G1
  P --> G2
```

Each connection lives on one node, but the event that must reach a user can be produced anywhere. So connection servers subscribe to a **pub/sub bus** (Redis pub/sub, Kafka, NATS) and forward messages to the sockets they hold; a registry of which user is connected to which node enables targeted delivery and presence ([[d6-websocket-scaling]]). Load balancers must support upgrades and long idle timeouts, and because connections are long-lived, adding a node does not rebalance existing users — deploys must drain connections gradually, sending close code 1001 and letting clients reconnect with jitter ([[c4-health-readiness-draining]]). Memory per connection (buffers, TLS state, compression contexts) becomes the main capacity limit, which is why connection servers are often written on event-driven runtimes such as Netty ([[c4-netty]]) or with virtual threads.

## In real systems

Chat and collaboration products use WebSocket gateways with a pub/sub backbone, sequence numbers and resume tokens, as in the [[d10-chat]] case study. Many web apps use SSE for notifications and, increasingly, to stream generated text from LLM APIs, which commonly return `text/event-stream`. Payment, source-hosting and SaaS platforms all deliver webhooks with HMAC signatures, retries spanning days and delivery dashboards; their receivers store events first and process them asynchronously. Socket.IO and similar libraries layer rooms, acknowledgements and automatic fallback to long polling on top of WebSocket. Realtime games and cloud-gaming services are the early adopters of WebTransport.

## Trade-offs and alternatives

The persistent-connection techniques buy latency at the cost of server state: every connected user costs memory and a socket, connections must be kept alive through intermediaries, and failures arrive as mass reconnections. Polling is wasteful but stateless and trivially scalable. Webhooks avoid open connections entirely but need a public endpoint, signatures and idempotent processing. For mobile apps that are not in the foreground, none of these work reliably, because the operating system suspends background connections; platform push services (APNs, FCM) are the alternative ([[d10-notification-channels]]). For server-to-server streaming inside a company, gRPC streaming ([[c4-grpc-streaming]]) or a message broker is often a better fit than WebSocket.

## Common mistakes

- **Not checking `Origin` on WebSocket handshakes.** Browsers send cookies with the upgrade and CORS does not apply, so any site can open an authenticated socket. Validate `Origin` or use single-use tickets.
- **No heartbeats.** Idle connections are silently dropped by load balancers and NATs, and dead peers stay in server memory. Ping every 20–30 seconds and close on missing pongs.
- **Reconnecting immediately and in sync.** A restart triggers a thundering herd. Use exponential backoff with jitter.
- **Assuming no messages are missed.** WebSocket has no replay; long polling loses messages without a cursor. Number events and resume from the last one seen.
- **SSE behind a buffering proxy or compressor.** Events arrive in bursts or not at all. Disable buffering for event streams and send heartbeats.
- **Many SSE streams over HTTP/1.1.** The browser's per-origin connection limit blocks other requests and other tabs. Serve over HTTP/2.
- **Verifying webhook signatures on re-serialised JSON or with `equals`.** Genuine requests fail, or timing leaks the signature. Verify the raw bytes with a constant-time comparison.
- **Processing webhooks synchronously and non-idempotently.** Slow handlers cause retries, and retries cause duplicate side effects. Store, acknowledge, process later, and deduplicate by event id.
- **Letting customers register any webhook URL.** The sender becomes an SSRF tool against internal services. Block private and metadata addresses.

## Interview perspective

**"WebSocket versus SSE versus long polling?"** Compare direction, transport, data types, reconnection, proxy behaviour and cost per message. A strong answer picks SSE for one-way feeds because of built-in resume and plain-HTTP deployment, WebSocket for frequent two-way traffic, and long polling as a fallback.

**"Walk me through the WebSocket handshake."** `GET` with `Upgrade: websocket`, `Sec-WebSocket-Key` and version 13; `101` with `Sec-WebSocket-Accept` = Base64(SHA-1(key + GUID)); then frames. Follow-ups: why clients mask frames (cache-poisoning of intermediaries), why the accept hash is not security, and how to authenticate given that browsers cannot set headers.

**"How would you scale WebSockets to a million users?"** Connection gateways, pub/sub fan-out, a user-to-node registry, heartbeats, graceful draining, jittered reconnects, sequence numbers for resume, and memory per connection as the capacity metric.

**"How do you receive webhooks safely?"** HMAC over raw body plus timestamp, constant-time comparison, tolerance window, quick `2xx` after durable storage, idempotency by event id, no ordering assumptions. For the sending side, add outbox, retries with backoff and SSRF protection.

**"What is WebTransport for?"** Multiple independent streams and unreliable datagrams over HTTP/3, avoiding TCP head-of-line blocking; used where fresh data beats complete data; still maturing, so keep a fallback.

## Practice

1. Compute the `Sec-WebSocket-Accept` value for the key `x3JJHMbDL1EzLkh9GBhXDw==` with `WsAccept.java`.
2. Change `WsFrame.java` to build an unmasked server frame for a 300-byte message. Which length encoding must it use, and how many header bytes result?
3. Add `retry` handling to the SSE parser, ignoring values that are not all digits, as the specification requires.
4. Remove the cursor from `long-polling.js` so that `poll` only returns messages published while a request is waiting. Show which message is lost.
5. Design the database table and the request handler for an idempotent webhook receiver that must survive duplicate and out-of-order deliveries.
6. A product needs live sports scores on web and mobile, a staff chat tool and a nightly CRM sync with a partner. Choose a technique for each and justify it.

## Quick revision {#quick-revision}

- HTTP is client-initiated; push needs polling, long polling, SSE, WebSocket, webhooks or WebTransport.
- WebSocket (RFC 6455): `GET` + `Upgrade: websocket`, `Connection: Upgrade`, `Sec-WebSocket-Key`, version 13 → `101`, `Sec-WebSocket-Accept` = Base64(SHA-1(key + GUID)). `ws://` / `wss://`.
- Check `Origin` (no CORS for WebSocket; cookies sent); browsers cannot set headers → cookie, short-lived ticket or first-message auth.
- Frame: FIN, RSV, opcode (0 cont, 1 text, 2 binary, 8 close, 9 ping, A pong), MASK, length 7 / 16 / 64 bits, masking key. Client frames masked (anti cache-poisoning); server frames not.
- Control frames ≤125 bytes, unfragmented. Heartbeats with ping/pong every 20–30 s. Close codes 1000, 1001, 1006 (local only), 1008, 1009, 1011. Reconnect with backoff + jitter.
- WebSocket lacks acks, replay and backpressure (`bufferedAmount`); add sequence numbers and resume. RFC 8441 / 9220 run it over HTTP/2 / HTTP/3.
- SSE: `text/event-stream`, fields `data`, `event`, `id`, `retry`, `:` comments; blank line ends an event; last event id persists; auto-reconnect with `Last-Event-ID`; `204` stops reconnects.
- SSE limits: text only, no custom headers in `EventSource`, ~6 connections per origin on HTTP/1.1 (use HTTP/2), disable proxy buffering.
- Long polling: server holds request until data or timeout (below proxy idle timeouts); client re-polls with a cursor; async handling or virtual threads for waiters; RFC 6202.
- Webhooks: HMAC-SHA256 over timestamp + raw body; constant-time compare; ~5 min tolerance; at-least-once → dedupe by event id; no ordering; store, `2xx` fast, process async; sender: outbox, backoff, per-endpoint queues, SSRF protection.
- WebTransport: HTTP/3 extended `CONNECT`, many independent streams plus unreliable datagrams, Streams API backpressure; drafts; Chrome 97+, Firefox 114+; keep a WebSocket fallback.

## Key takeaways {#key-takeaways}

- Each realtime technique is a different way around HTTP's client-speaks-first model, trading simplicity against latency and capability.
- WebSocket gives a cheap full-duplex message channel after an HTTP upgrade, but applications must add authentication, heartbeats, resume and backpressure themselves.
- SSE is the simplest choice for one-way server push, with automatic reconnection and resume built into the browser.
- Long polling works everywhere and is reliable only when the client re-polls with a cursor.
- Webhooks push events between servers and are safe only with signatures, timestamp checks, idempotent processing and retries.
- WebTransport brings QUIC's independent streams and datagrams to the browser for latency-critical applications, but is still maturing.

```quiz
Q: Why must browser clients mask every WebSocket frame they send?
- [ ] To encrypt messages when TLS is not used
- [ ] To compress the payload
- [x] So scripts cannot choose the exact bytes on the wire, which could otherwise trick transparent proxies into treating them as HTTP and poisoning caches
- [ ] So the server can detect corrupted frames
> The masking key travels in the frame, so masking provides no confidentiality. It exists because attacker-controlled bytes could look like HTTP requests to broken intermediaries. Encryption comes from `wss://`, compression from permessage-deflate, and integrity from TCP and TLS.
```

```quiz
Q: An SSE connection drops after the client received the event with `id: 41`. What does `EventSource` do?
- [ ] Gives up and fires an error, leaving reconnection to application code
- [x] Reconnects after the retry delay and sends `Last-Event-ID: 41` so the server can replay later events
- [ ] Reconnects and asks the server to resend every event from the beginning
- [ ] Switches to long polling automatically
> Automatic reconnection with the last event id is built into SSE. The server uses the header to resume from the right position. It does not replay from the start, and there is no automatic fallback to another technique.
```

```quiz
Q: A long-polling server returns a message to the request that is waiting, but a second message published 5 ms later never reaches the client. What is the most likely design flaw?
- [ ] The hold timeout is too long
- [ ] Long polling cannot deliver more than one message per minute
- [x] The server only delivers to parked requests instead of letting clients poll with a cursor against a stored log
- [ ] The client should open two long-poll requests at once
> Between one response and the next request, no request is waiting. If messages are only pushed to waiting requests, anything published in that gap is lost. Keeping a log and polling with "after id" makes delivery reliable regardless of timing.
```

```quiz
Q: Your webhook receiver parses the JSON body with Jackson, re-serialises it, and computes the HMAC over that string. Genuine deliveries sometimes fail verification. Why?
- [ ] HMAC-SHA256 is not deterministic
- [x] Re-serialising can change whitespace, key order or number formatting, so the bytes differ from the ones the sender signed
- [ ] The timestamp tolerance is too short
- [ ] Jackson strips the signature header
> The signature covers the exact bytes sent. Any change, even reordering keys, produces a different HMAC. Verify the raw request body first, then parse it. HMAC is deterministic, and timestamp failures would show as stale rather than intermittent mismatches on fresh requests.
```

```quiz
Q: A multiplayer game sends player positions 60 times a second over WebSocket and sees stutter on lossy networks. Why might WebTransport datagrams help?
- [ ] Datagrams are encrypted while WebSocket messages are not
- [x] Lost datagrams are not retransmitted, so newer positions are never held back waiting for old ones, unlike TCP's in-order delivery
- [ ] Datagrams can carry larger messages than WebSocket frames
- [ ] WebTransport needs no server
> Over TCP, one lost packet delays every later message until it is retransmitted (head-of-line blocking). Unreliable datagrams let fresh positions arrive immediately; an occasional lost one does not matter because a newer one follows. Both are encrypted, and datagrams are size-limited to about one packet.
```
