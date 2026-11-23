---
summary: The meaning of HTTP — methods, headers, status codes — has barely changed in thirty years, but the way messages travel over the network has been rebuilt twice. You will learn what problem HTTP/1.1, HTTP/2 and HTTP/3 each solved, how head-of-line blocking shaped all three, and which frontend optimisations each version made necessary or obsolete.
difficulty: intermediate
minutes: 50
objectives:
  - Explain how HTTP/1.1 uses persistent connections and why browsers open several connections per host
  - Describe HTTP/2 framing, streams, multiplexing and header compression, and the problem each solves
  - Explain head-of-line blocking at the HTTP layer and at the TCP layer, and how QUIC removes the latter
  - Compare connection setup costs of HTTP/1.1, HTTP/2 and HTTP/3 over TLS
  - Decide which classic performance techniques (bundling, sprites, domain sharding) still help on modern protocols
---

## Introduction

Open the Network panel in DevTools, right-click the column headers and enable **Protocol**. On a modern site you will see a mix: `h2` for most requests, `h3` for some, perhaps `http/1.1` for an old third-party script. These are three versions of HTTP, all in daily use, all carrying exactly the same kind of messages: a method, a URL, headers, a status code, a body.

That is the first thing to understand about **HTTP versions**: they change *how messages are carried*, not *what they mean*. RFC 9110 defines HTTP semantics once; separate documents define HTTP/1.1 (RFC 9112), HTTP/2 (RFC 9113) and HTTP/3 (RFC 9114) as different ways of putting those semantics on the wire. Your `fetch` code, your `Cache-Control` headers and your status codes work identically on all three. The browser and server agree on a version for each connection, and the choice is invisible to the page.

So why should a frontend engineer care? Because performance techniques are tied to the transport. Concatenating every script into one bundle, combining icons into sprite sheets and spreading assets across `static1.` and `static2.` subdomains were all workarounds for HTTP/1.1's limitations. Some of them actively hurt on HTTP/2. Understanding which limitation each version removed tells you which habits to keep.

The story of the three versions is a story about one problem, **head-of-line blocking**: a slow item at the front of a queue delaying everything behind it. Each version moves that problem one layer lower, until HTTP/3 removes it from the transport too.

## Before you start

- **HTTP message structure** — the parts every version carries. See [[b3-browser-http]].
- **TCP and TLS handshakes** — what it costs to open a secure connection. See [[b3-tcp-tls-handshake]].
- **The Network panel waterfall** helps for reading timings. See [[b3-network-waterfall]].

## The intuition

Imagine fetching thirty parcels from a warehouse along one road.

With **HTTP/1.1** each delivery van carries one parcel per trip, and the warehouse lets you send at most six vans at once. Thirty parcels take five rounds of trips.

With **HTTP/2** there is one large truck carrying all thirty parcels in interleaved boxes. One trip, but on a single lane: if the truck stops for a breakdown — a lost packet — every parcel waits, even those that were not damaged.

With **HTTP/3** the truck becomes a convoy of independent motorbikes sharing one permit. A breakdown stops only the motorbike carrying that parcel.

The model's numbers are idealised, but the shape is right, and this simple calculation makes the first jump concrete:

```js title="round-trips.mjs"
// Simplified model: 30 small files, 100 ms round trip, no bandwidth limit.
const files = 30;
const rtt = 100;

// HTTP/1.1: one request at a time per connection, up to 6 connections per host.
const http1 = Math.ceil(files / 6) * rtt;
// HTTP/1.1 with a single connection.
const http1Single = files * rtt;
// HTTP/2: all requests sent at once as streams on one connection.
const http2 = rtt;

console.log(`HTTP/1.1, 1 connection : ${http1Single} ms`);
console.log(`HTTP/1.1, 6 connections: ${http1} ms`);
console.log(`HTTP/2, 1 connection   : ${http2} ms`);
```

```output
HTTP/1.1, 1 connection : 3000 ms
HTTP/1.1, 6 connections: 500 ms
HTTP/2, 1 connection   : 100 ms
```

Real pages are limited by bandwidth, server time and discovery order too, so the gains are smaller than this — but latency, not bandwidth, is what dominates for many small files on mobile networks, and that is exactly what the later versions attack.

## A short history

| Version | Year | Wire format | Transport | Key idea |
|---|---|---|---|---|
| HTTP/0.9 | 1991 | Text, `GET` only | TCP | One line request, HTML response, connection closes |
| HTTP/1.0 | 1996 | Text | TCP | Headers, status codes, methods; still one request per connection by default |
| HTTP/1.1 | 1997 (RFC 9112 in 2022) | Text | TCP | Persistent connections, `Host`, chunked transfer, caching |
| HTTP/2 | 2015 (RFC 9113 in 2022) | Binary frames | TCP + TLS in browsers | Multiplexed streams, header compression |
| HTTP/3 | 2022 (RFC 9114) | Binary frames | QUIC over UDP | Independent streams in transport, faster setup |

## HTTP/1.1 {#b3-http1-1}

**HTTP/1.1** is the text-based version of HTTP that the web ran on from 1997 until HTTP/2 spread in the late 2010s, and it is still universally supported as the fallback. Its messages are the readable form you see in tutorials: a request line, header lines, a blank line, a body.

### What HTTP/1.1 added over 1.0

**Persistent connections.** In HTTP/1.0, each request opened a new TCP connection and closed it after the response, paying a TCP handshake (and later a TLS handshake) every time. HTTP/1.1 made connections **persistent by default** — *keep-alive* — so several requests can be sent one after another on the same connection. A connection is closed only when either side sends `Connection: close` or an idle timeout expires.

**The `Host` header** became mandatory, which allowed one IP address to serve many websites (**virtual hosting**). This is what made cheap shared hosting possible.

**Chunked transfer encoding** (`Transfer-Encoding: chunked`) lets a server stream a response whose total length is not known in advance, sending it in size-prefixed pieces. Server-side rendering frameworks use it to flush the top of the HTML early.

Also: richer caching (`Cache-Control`, `ETag`, conditional requests), `Range` requests and content negotiation.

### The limitation: one response at a time

On an HTTP/1.1 connection, responses must come back **in the order the requests were sent**, and the protocol has no way to interleave two responses. If the client sends a request for a large image and then for a small script, the script waits until every byte of the image has arrived. That is **head-of-line blocking at the HTTP layer**.

HTTP/1.1 did define **pipelining** — sending several requests without waiting for responses — but responses still had to return in order, so one slow response blocked all others, and buggy proxies made it unreliable. Browsers shipped it disabled and later removed it. In practice, an HTTP/1.1 connection handles **one request at a time**.

### The workarounds

Browsers compensated by opening **multiple connections per host**, typically up to **six** in modern browsers. Six in-flight requests per host was still too few for pages with a hundred assets, so developers invented a set of techniques:

- **Bundling** — concatenating many scripts or stylesheets into one file, so one request replaced twenty.
- **Image sprites** — combining many small icons into one image and showing parts with `background-position`.
- **Inlining** — embedding small images as data URIs and small CSS in `<style>`.
- **Domain sharding** — serving assets from `static1.example.com`, `static2.example.com` and so on, multiplying the six-connection limit.

Each workaround has costs: a one-line change invalidates a whole bundle's cache entry; sprites are fiddly to maintain; extra domains each need DNS, TCP and TLS setup. They were worth paying under HTTP/1.1's constraints, but they are workarounds, not virtues.

Text headers are another cost. Every request repeats its full headers — cookies, `User-Agent`, `Accept` — uncompressed, often 500–800 bytes and sometimes several kilobytes with large cookies. Across a hundred requests that is a lot of upload on a slow mobile link.

> [!NOTE] Where you still meet HTTP/1.1
> Local development servers, many internal services, older proxies, WebSocket upgrade handshakes (which classically start as an HTTP/1.1 request) and the connection between a CDN and your origin often use HTTP/1.1. Browsers always fall back to it when a server does not offer anything newer.

## HTTP/2 {#b3-http2}

**HTTP/2** carries the same HTTP messages as HTTP/1.1, but encodes them as **binary frames** and **multiplexes** many requests and responses over a single TCP connection at the same time. It was standardised in 2015, based on Google's experimental SPDY protocol, and today the majority of browser requests use it.

### Frames and streams

In HTTP/2, everything sent on the connection is split into **frames**: small binary units with a fixed 9-byte header saying the frame's length, type (`HEADERS`, `DATA`, `SETTINGS`, `RST_STREAM`, …) and **stream identifier**. A **stream** is one request–response exchange; each gets its own id. Requests are sent as a `HEADERS` frame plus optional `DATA` frames, and responses come back the same way.

Because every frame names its stream, frames from different streams can be **interleaved** on the connection and reassembled at the other end:

```mermaid title="HTTP/2 multiplexing on one TCP connection"
sequenceDiagram
  participant B as Browser
  participant S as Server
  B->>S: HEADERS stream 1 (GET /app.js)
  B->>S: HEADERS stream 3 (GET /style.css)
  B->>S: HEADERS stream 5 (GET /hero.avif)
  S-->>B: HEADERS + DATA stream 3
  S-->>B: DATA stream 5 (part 1)
  S-->>B: HEADERS + DATA stream 1
  S-->>B: DATA stream 5 (part 2)
```

That is **multiplexing**: the small stylesheet no longer waits behind the large image. HTTP-layer head-of-line blocking is gone, and a browser needs only **one connection per origin**, which also means one TCP and TLS handshake instead of six.

The request line and status line become **pseudo-headers**: `:method`, `:scheme`, `:authority` (replacing `Host`), `:path`, and `:status` in responses. There is no reason phrase. Header names must be lower case. Connection-specific headers such as `Connection` and `Transfer-Encoding` are forbidden, because the framing layer handles those jobs.

### Header compression with HPACK

HTTP/2 compresses headers with **HPACK**. Both sides keep a table of previously sent header fields, so a repeated `cookie` or `user-agent` value can be sent as a small index instead of the full text. On the second and later requests on a connection, headers shrink to a few bytes each. HPACK was designed specifically to avoid the compression-based attacks (CRIME) that made using gzip on headers unsafe.

### Prioritisation and flow control

With many streams in flight, the browser needs to say which matter more — the render-blocking CSS before the below-the-fold images. HTTP/2 originally defined a dependency-tree priority scheme that proved complex and inconsistently implemented; it was deprecated in RFC 9113, and browsers and servers have moved to the simpler **Extensible Priorities** scheme (RFC 9218, the `priority` header with urgency 0–7 and an incremental flag), which HTTP/3 uses too. `fetchpriority="high"` on an `<img>` or `fetch` call feeds into these priorities.

**Flow control** works per stream and per connection, so a receiver can stop one fast stream from flooding its buffers while others continue.

### Server push: tried and abandoned

HTTP/2 allowed a server to **push** responses the browser had not asked for yet, such as sending `style.css` along with `index.html`. In practice pushed resources were often already cached, so push wasted bandwidth, and it rarely beat preloading. Chrome removed support in version 106 (2022), and Firefox removed it in 2024. Use `<link rel="preload">` and the **`103 Early Hints`** response, which tells the browser which resources to start fetching while the server is still generating the page ([[b3-resource-hints]]).

### TLS and negotiation

The HTTP/2 standard permits unencrypted use, but **browsers only speak HTTP/2 over TLS**. The version is agreed during the TLS handshake with **ALPN** (Application-Layer Protocol Negotiation): the browser offers `h2` and `http/1.1`, the server picks one, and no extra round trip is needed.

### The remaining problem: TCP head-of-line blocking

HTTP/2 removed blocking between responses, but all streams still share **one TCP connection**, and TCP guarantees that bytes are delivered to the application in order. If one packet is lost, TCP holds back every byte received after it until the retransmission arrives — even bytes belonging to completely unrelated streams. On a clean network this barely matters; on a lossy mobile network with 1–2% packet loss, one stalled TCP connection can perform worse than HTTP/1.1's six independent connections, where a loss stalls only one of them.

### What changes for the frontend

- **Domain sharding hurts**: extra domains defeat the single multiplexed connection and add handshakes. Consolidate onto one origin (browsers will also coalesce connections to hostnames covered by the same certificate and IP address).
- **Sprites and aggressive inlining** lose most of their benefit; individual files cache independently.
- **Bundling is still useful, but finer**: requests are cheap, but compression works better on larger files, and each module still costs a little. Modern bundlers aim for a moderate number of route-based chunks rather than one giant bundle or hundreds of tiny files.

## HTTP/3 & QUIC {#b3-http3-quic}

**HTTP/3** is the version of HTTP that runs over **QUIC**, a transport protocol built on UDP, instead of over TCP. It keeps HTTP/2's model — multiplexed streams, binary frames, compressed headers — but moves the streams *into the transport*, so a lost packet delays only the stream it belonged to. It was standardised in 2022 (RFC 9114, with QUIC in RFC 9000), and all major browsers support it.

### Why a new transport

TCP's in-order delivery is the root of HTTP/2's head-of-line blocking, and TCP is implemented in operating system kernels and in middleboxes (routers, firewalls, NATs) across the internet, which makes it nearly impossible to change. **UDP** is a minimal protocol that just delivers datagrams with no ordering or reliability. QUIC builds reliability, ordering, congestion control and encryption on top of UDP, in user space, where browsers and servers can update it like any other software.

### What QUIC provides

**Independent streams.** QUIC knows about streams. Lost data on stream 5 is retransmitted and delays stream 5, while streams 1 and 3 continue to be delivered. Transport-level head-of-line blocking between streams is gone.

**Built-in TLS 1.3.** Encryption is not a separate layer; the QUIC handshake *is* a TLS 1.3 handshake. HTTP/3 is therefore always encrypted, and even most of the transport's own metadata is encrypted, which also stops middleboxes from depending on (and ossifying) its details.

**Faster connection setup.** Over TCP, a new HTTPS connection costs a TCP handshake (one round trip) and then a TLS 1.3 handshake (one more). QUIC combines them into **one round trip**. For a server the client has visited before, **0-RTT resumption** lets the browser send its first request in the very first packet. 0-RTT data can be replayed by an attacker, so it is only used for safe requests such as `GET`.

| Setup to first request byte | Round trips (new connection) |
|---|---|
| HTTP/1.1 or HTTP/2 over TCP + TLS 1.2 | 3 |
| HTTP/1.1 or HTTP/2 over TCP + TLS 1.3 | 2 |
| HTTP/3 over QUIC | 1 (0 when resuming) |

**Connection migration.** A TCP connection is identified by the IP addresses and ports of both ends; when your phone moves from Wi-Fi to mobile data, its IP changes and every connection breaks. QUIC identifies connections by a **connection ID**, so a connection can survive a network change.

HTTP/3 also replaces HPACK with **QPACK**, a variant designed for streams that may arrive out of order.

### How the browser finds out

A browser cannot know in advance that a server speaks HTTP/3, because it is a different transport on a different protocol (UDP). Typically the first connection uses HTTP/2 over TCP, and the server advertises HTTP/3 with a response header:

```http
alt-svc: h3=":443"; ma=86400
```

The browser then tries QUIC for later connections to that origin, remembering the advertisement for `ma` seconds. Browsers can also learn it from a DNS **HTTPS record** before the first connection. If UDP is blocked — common on corporate networks — the browser silently falls back to HTTP/2. That fallback is why HTTP/3 is purely an optimisation: a site must keep working over HTTP/2 and HTTP/1.1.

### Where it helps most

The gains are largest on high-latency, lossy networks — mobile users, distant users, congested Wi-Fi — and for the first visit, thanks to faster setup. On a fast wired connection with no loss, HTTP/2 and HTTP/3 perform similarly. CDNs such as Cloudflare, Fastly and Akamai enable HTTP/3 with a setting, which is how most sites adopt it.

## Checking the protocol from a page

DevTools' Protocol column is the quickest check. From script, the Resource Timing API exposes it per request. This must run in a browser on a page that has loaded resources (it was not run here):

```js title="protocols.js"
for (const entry of performance.getEntriesByType('resource')) {
  console.log(entry.nextHopProtocol, entry.name);
}
```

Values are `http/1.1`, `h2` or `h3`. Cross-origin entries may report an empty string unless the server sends `Timing-Allow-Origin`.

## Trade-offs and alternatives

HTTP/2 is the safe default and requires only TLS and server support. HTTP/3 adds resilience on bad networks, but needs UDP to be reachable, costs more CPU per byte on servers (because QUIC runs in user space and encrypts more), and is harder to debug with traditional packet tools. Most teams get it via their CDN rather than running it on origin servers. HTTP/1.1 remains the universal fallback and is perfectly adequate for server-to-server calls with few, large requests.

## Common mistakes

**Keeping domain sharding after moving to HTTP/2.** It splits one multiplexed connection into several and adds DNS and TLS costs.

**Assuming HTTP/2 makes bundling pointless.** Hundreds of tiny modules still cost per-request overhead and compress worse. Aim for sensible chunking.

**Relying on server push.** It is gone from Chrome and Firefox. Use preload and `103 Early Hints`.

**Saying HTTP/3 "uses UDP so it is unreliable".** QUIC implements reliability, ordering per stream and congestion control on top of UDP.

**Expecting `statusText` on HTTP/2 or HTTP/3.** There is no reason phrase; use `status`.

## Interview perspective

"What is the difference between HTTP/1.1, HTTP/2 and HTTP/3?" Answer as a progression around head-of-line blocking: HTTP/1.1 is one in-order response at a time per connection, worked around with six connections and bundling; HTTP/2 multiplexes streams over one TCP connection with HPACK, removing HTTP-level blocking but leaving TCP-level blocking on packet loss; HTTP/3 runs streams over QUIC on UDP, removing transport blocking and cutting handshake round trips, with connection migration as a bonus. Mention that semantics are unchanged.

Common follow-ups: "Is domain sharding still a good idea?" (no, on HTTP/2+), "Why did server push fail?" (wasted bandwidth on cached resources; replaced by Early Hints), "Why build QUIC on UDP instead of fixing TCP?" (TCP lives in kernels and middleboxes and cannot be changed quickly).

```quiz
Q: On a lossy mobile network, one packet carrying data for stream 3 is lost. What happens to streams 1 and 5 under HTTP/2 and under HTTP/3?
- [ ] Both versions keep delivering streams 1 and 5
- [x] HTTP/2 stalls them until the retransmission arrives; HTTP/3 keeps delivering them
- [ ] HTTP/2 keeps delivering them; HTTP/3 stalls them
- [ ] Both versions stall all streams
> HTTP/2 multiplexes streams over one TCP connection, and TCP delivers bytes strictly in order, so everything after the lost packet waits. QUIC tracks streams in the transport itself, so only stream 3 waits for its retransmission.
```

```quiz
Q: A site moved from HTTP/1.1 to HTTP/2 and still serves images from `img1.example.com` to `img4.example.com`. What is the effect?
- [ ] It doubles throughput because HTTP/2 allows more connections per host
- [x] It mostly hurts: four extra DNS lookups and handshakes, and requests split across connections instead of one multiplexed one
- [ ] No effect, because HTTP/2 ignores host names
- [ ] It breaks HTTP/2, forcing a fallback to HTTP/1.1
> Domain sharding existed to work around HTTP/1.1's six-connections-per-host limit. HTTP/2 multiplexes any number of requests on one connection, so extra hosts only add setup cost and divide prioritisation. It does not break anything, which is why it lingers unnoticed.
```

```quiz
Q: How does a browser usually learn that a server supports HTTP/3?
- [ ] It always tries UDP first and falls back to TCP
- [ ] Through the TLS handshake on the first QUIC connection
- [x] From an `alt-svc: h3=":443"` response header (or a DNS HTTPS record), then it tries QUIC on later connections
- [ ] From the `Upgrade: h3` header in the request
> HTTP/3 runs on a different transport, so the browser needs an advertisement before trying it. `alt-svc` on an HTTP/2 response is the classic route; DNS HTTPS records let it skip the first TCP connection. ALPN chooses between `h2` and `http/1.1` inside a TCP+TLS connection, and `Upgrade` is an HTTP/1.1 mechanism not used for HTTP/3.
```

## Practice

1. Enable the Protocol column in the Network panel on three large sites. Count `h2`, `h3` and `http/1.1` requests and find which origins use each.
2. Look for an `alt-svc` response header on one of those sites and explain what each part of its value means.
3. Extend the round-trip model to include connection setup: three handshake round trips per connection for HTTP/1.1 with TLS 1.2 and six connections, two for HTTP/2 with TLS 1.3, one for HTTP/3. Recompute the totals.
4. List the performance techniques in a project you know and mark each as still useful, harmless or harmful on HTTP/2.

## Quick revision {#quick-revision}

- Versions change the wire format and transport, not the semantics: methods, headers, status codes are identical.
- HTTP/1.1: text, persistent (keep-alive) connections, mandatory `Host`, chunked encoding. One response at a time per connection; pipelining unused. Browsers open ~6 connections per host.
- HTTP/1.1 workarounds: bundling, sprites, inlining, domain sharding.
- HTTP/2: binary frames, streams with ids, multiplexing on one TCP connection, HPACK header compression, pseudo-headers (`:method`, `:path`, `:authority`, `:status`), no reason phrase, lower-case names. Browsers require TLS; ALPN negotiates `h2`.
- HTTP/2 priorities: original tree deprecated; Extensible Priorities (RFC 9218). Server push removed from Chrome (106) and Firefox; use preload and `103 Early Hints`.
- HTTP/2 remaining issue: TCP head-of-line blocking on packet loss.
- HTTP/3: over QUIC (UDP), streams in the transport, built-in TLS 1.3, 1-RTT setup (0-RTT on resumption, safe requests only), connection migration via connection IDs, QPACK.
- Discovery via `alt-svc: h3=":443"` or DNS HTTPS records; falls back to HTTP/2 if UDP is blocked.
- On HTTP/2+, drop domain sharding and sprites; keep moderate chunking.

## Key takeaways {#key-takeaways}

- Each HTTP version attacks head-of-line blocking at a lower layer: HTTP/2 between responses, HTTP/3 in the transport.
- HTTP/2's single multiplexed connection made many HTTP/1.1-era tricks unnecessary and domain sharding harmful.
- QUIC moves reliability and encryption into user space on top of UDP, which gives faster setup, per-stream loss recovery and connections that survive network changes.
- The protocol is negotiated per connection and invisible to page code, so sites must keep working on every version while benefiting from the newest one available.
