---
summary: HTTP/2 keeps HTTP's meaning (methods, headers, status codes) but changes how it travels, splitting every exchange into binary frames on numbered streams so that many requests share one TCP connection. You will learn the framing layer, multiplexing and its TCP limit, HPACK compression, flow control, and why priorities and server push were redesigned or abandoned.
difficulty: intermediate
minutes: 70
objectives:
  - Decode an HTTP/2 frame header and explain how streams, frames and stream IDs relate
  - Explain how multiplexing removes HTTP/1.1 head-of-line blocking and why TCP packet loss still stalls every stream
  - Trace how HPACK uses the static table, dynamic table and Huffman coding to shrink headers
  - Compare stream-level and connection-level flow control and diagnose a stalled transfer caused by a small window
  - Explain why the RFC 7540 priority tree was deprecated and why browsers removed server push
---

## Introduction

HTTP/1.1 sends a request as text, waits for the full response, then sends the next request. One connection can carry only one exchange at a time. Browsers worked around this by opening up to six TCP connections per origin, and site owners worked around *that* by sharding assets across several hostnames, concatenating scripts and inlining images. Every workaround cost something: extra TCP and TLS handshakes, extra congestion-control warm-up, and caches that had to throw away a whole bundle when one file changed.

**HTTP/2**, published as RFC 7540 in 2015 and revised as RFC 9113 in 2022, fixes the protocol rather than the workarounds. It keeps the **semantics** of HTTP exactly — a `GET` is still a `GET`, `404` still means not found, `Cache-Control` still works ([[c4-http-message]] and [[c4-http-methods]] are unchanged). What changes is the **wire format**. Messages are cut into small binary **frames**, each labelled with a **stream** number, and frames from many streams are interleaved on one TCP connection. Headers are compressed. Both ends get flow control per stream.

For a backend engineer, HTTP/2 matters in three places. Browsers use it for nearly every HTTPS site, so your load balancer or CDN speaks it whether you configured it or not. gRPC ([[c4-grpc]]) is built on it, so every gRPC call is an HTTP/2 stream. And the Java `HttpClient` ([[c4-java-httpclient]]) prefers it by default. When latency looks odd, a connection stalls, or a proxy drops requests, the explanation is usually in one of the mechanisms below.

## Before you start

- [[c4-http]] — requests, responses, methods and headers; HTTP/2 carries exactly these.
- [[c4-keep-alive]] and [[c4-http1-pipelining]] — the HTTP/1.1 connection model whose limits HTTP/2 removes.
- [[c4-tcp]] — sequence numbers, retransmission and [[c4-tcp-flow-control]]; you need them to see why TCP loss still blocks HTTP/2.
- [[c4-tls]] — browsers only speak HTTP/2 over TLS, negotiated during the TLS handshake.

## The intuition

Picture a single-lane road between two cities (one TCP connection). In HTTP/1.1 each truck carries one whole delivery, and the next delivery cannot leave until the previous truck's cargo is fully unloaded. A huge delivery blocks every small one behind it.

HTTP/2 repacks every delivery into small, labelled crates — "delivery 3, crate 1", "delivery 5, crate 1", "delivery 3, crate 2" — and loads crates from all deliveries onto the same stream of trucks. A small delivery no longer waits for a large one to finish; its crates slip in between. The receiver sorts crates by label and reassembles each delivery.

The analogy also shows the limit. The road itself still delivers trucks strictly in order. If one truck breaks down, every truck behind it waits, whatever crates they carry. That is TCP head-of-line blocking, and it is the reason [[c4-http3]] exists.

## Getting onto HTTP/2

Before frames flow, client and server must agree to use HTTP/2.

- **Over TLS (`h2`).** The client lists `h2` and `http/1.1` in the **Application-Layer Protocol Negotiation (ALPN)** extension of its TLS ClientHello; the server picks one in its reply. No extra round trip is spent. Browsers support HTTP/2 only this way, and RFC 9113 requires TLS 1.2 or later with a restricted set of cipher suites.
- **Cleartext (`h2c`).** Without TLS, a client that already knows the server speaks HTTP/2 can start sending HTTP/2 directly ("prior knowledge"). This is used inside data centres, for example gRPC between services behind a mesh. The old `Upgrade: h2c` mechanism from RFC 7540 was deprecated by RFC 9113 because almost nobody implemented it.

Once agreed, the client sends a fixed 24-byte **connection preface**, the string `PRI * HTTP/2.0\r\n\r\nSM\r\n\r\n`, followed by a `SETTINGS` frame. The odd-looking string is deliberate: an HTTP/1.1 server that receives it by mistake sees an unknown method and fails fast instead of misinterpreting binary frames. The server answers with its own `SETTINGS` frame, and each side acknowledges the other's settings.

## Binary Frames & Streams {#c4-http2-frames-streams}

HTTP/2's framing layer is the foundation every other feature sits on. A **frame** is the smallest unit sent on an HTTP/2 connection: a fixed 9-byte header followed by a payload. A **stream** is one logical request/response exchange, made of a sequence of frames that share a stream identifier. A **connection** carries many streams at once.

### The frame header

Every frame starts with the same nine bytes:

| Field | Size | Meaning |
|---|---|---|
| Length | 24 bits | Payload size in bytes (the 9-byte header is not counted) |
| Type | 8 bits | What kind of frame: `DATA`, `HEADERS`, `SETTINGS`, … |
| Flags | 8 bits | Type-specific booleans such as `END_STREAM` or `END_HEADERS` |
| Reserved | 1 bit | Must be ignored |
| Stream identifier | 31 bits | Which stream the frame belongs to; `0` means the connection itself |

Because the length comes first, a receiver always knows exactly where a frame ends without scanning for delimiters. That is the main reason for going binary: HTTP/1.1 parsers have to search for `\r\n`, handle folded headers and guess message length from `Content-Length` or chunked encoding, and disagreements between parsers in a proxy chain caused request-smuggling vulnerabilities. A length-prefixed binary format leaves far less room for two implementations to read the same bytes differently.

The payload may be at most 16,384 bytes (2^14) unless the receiver raises `SETTINGS_MAX_FRAME_SIZE`, which can go up to 2^24 − 1. Keeping frames small is what makes interleaving fine-grained: a 5 MB response is sent as hundreds of `DATA` frames, and frames of other streams can be slotted in between any two of them.

### Frame types

RFC 9113 defines ten frame types:

| Type | Code | Purpose |
|---|---|---|
| `DATA` | 0x0 | Request or response body bytes |
| `HEADERS` | 0x1 | Opens a stream and carries a compressed header block |
| `PRIORITY` | 0x2 | Old priority signal (deprecated, see below) |
| `RST_STREAM` | 0x3 | Abruptly cancels one stream with an error code |
| `SETTINGS` | 0x4 | Connection parameters; stream 0 only |
| `PUSH_PROMISE` | 0x5 | Server announces a pushed response |
| `PING` | 0x6 | Measures round-trip time and checks liveness |
| `GOAWAY` | 0x7 | Graceful shutdown: "I will process streams up to N, no more" |
| `WINDOW_UPDATE` | 0x8 | Grants more flow-control credit |
| `CONTINUATION` | 0x9 | Continues a header block too big for one frame |

A simple `GET` looks like this on the wire. The client sends one `HEADERS` frame on stream 1 with the flags `END_HEADERS` (the header block is complete) and `END_STREAM` (no body follows). The server replies on stream 1 with a `HEADERS` frame carrying `:status: 200`, then one or more `DATA` frames, the last of which has `END_STREAM` set.

HTTP/1.1's request line and status line become **pseudo-headers**, which start with a colon and must come before ordinary headers: `:method`, `:scheme`, `:authority` (replacing `Host`) and `:path` on requests, `:status` on responses. Header names must be lowercase. Connection-specific headers such as `Connection`, `Keep-Alive`, `Transfer-Encoding` and `Upgrade` are forbidden, because the connection is now managed by frames, not headers; a proxy translating HTTP/1.1 to HTTP/2 must strip them.

### Stream identifiers and lifecycle

Stream IDs say who opened the stream. Client-initiated streams use **odd** numbers (1, 3, 5, …) and server-initiated streams (only pushes) use **even** numbers. Stream 0 is reserved for frames about the whole connection, such as `SETTINGS`, `PING` and `GOAWAY`. A new stream must use a higher ID than any stream that endpoint opened before, and IDs are never reused. A client that exhausts the 31-bit space (about a billion requests on one connection) must open a new connection.

Each stream moves through a small state machine. It starts **idle**, becomes **open** when `HEADERS` is sent or received, becomes **half-closed** when one side sends `END_STREAM` (that side will send nothing more, but can still receive), and is **closed** when both sides have ended or either sends `RST_STREAM`. Half-closure is how a request and its response are separated: the client half-closes after the request, and the server keeps sending until it half-closes too.

```mermaid title="One GET on stream 1"
sequenceDiagram
    participant C as Client
    participant S as Server
    C->>S: HEADERS stream=1 END_HEADERS END_STREAM
    Note over C: half-closed (local)
    S-->>C: HEADERS stream=1 :status 200
    S-->>C: DATA stream=1
    S-->>C: DATA stream=1 END_STREAM
    Note over C,S: stream 1 closed
```

`RST_STREAM` lets a client cancel one request without killing the connection — something HTTP/1.1 could only do by closing the socket. When a user navigates away, the browser resets the streams for images it no longer needs, and the server stops sending them. `GOAWAY` is the connection-level counterpart: a server deploying a new version sends `GOAWAY` with the highest stream ID it will finish, completes those, and closes. Clients retry later streams on a new connection, knowing the server never touched them.

> [!WARNING] Rapid Reset
> Cancellation has a cost for the server: it may already have started work. In 2023 attackers abused this at scale (CVE-2023-44487, "HTTP/2 Rapid Reset") by opening streams and immediately resetting them, so the stream never counted against the concurrency limit while the server kept doing work. Servers such as Netty, Tomcat, Jetty, nginx and Envoy shipped patches that count resets and close abusive connections; keep HTTP/2 servers patched.

`SETTINGS_MAX_CONCURRENT_STREAMS` caps how many streams the peer may have open at once. RFC 9113 recommends at least 100; many servers default to 100–250. When a client hits the limit it queues new requests locally until a stream closes, which looks like latency in your application even though the network is idle.

## Multiplexing & TCP Head-of-Line Blocking {#c4-http2-multiplexing}

**Multiplexing** means carrying many independent request/response exchanges on one connection at the same time, with their frames interleaved. It is the headline feature of HTTP/2 and the direct consequence of the framing layer: because every frame names its stream, the sender can alternate between streams freely and the receiver can reassemble each one.

### The problem it removes

**Head-of-line (HOL) blocking** is when the item at the front of a queue holds up everything behind it. HTTP/1.1 has it at the application layer. On a keep-alive connection, the second response cannot start until the first has been fully sent. Pipelining ([[c4-http1-pipelining]]) let clients send several requests without waiting, but responses still had to come back in request order, so a slow first response blocked fast later ones; browsers never enabled it by default because buggy proxies broke it.

With HTTP/2, suppose a page needs `app.js` (300 KB, slow to generate) and `logo.svg` (2 KB). Both requests go out at once on streams 1 and 3. The server sends the logo's frames as soon as they are ready, between frames of the script. The logo finishes in one round trip instead of waiting behind the script, and the browser needs one connection instead of six.

One connection also helps TCP itself. A single connection has one congestion window that grows to fit the path, instead of six connections each starting slowly and competing with each other ([[c4-tcp-congestion-control]]). One TLS handshake replaces six. Domain sharding and sprite sheets become counter-productive: sharding forces extra connections, and bundling defeats fine-grained caching.

### The problem it cannot remove

HTTP/2 multiplexes streams *above* TCP. TCP knows nothing about streams; it delivers one ordered byte stream. If one TCP segment is lost, the receiver's kernel holds every byte that arrived after it until the retransmission fills the gap. Those later bytes might belong to entirely different HTTP/2 streams, but the application cannot see them yet.

| Time | Segment on the wire | Contains | What the HTTP/2 layer sees |
|---|---|---|---|
| t1 | seg 1 | stream 1 DATA | delivered |
| t2 | seg 2 (lost) | stream 3 DATA | — |
| t3 | seg 3 | stream 5 DATA | held by kernel, waiting for seg 2 |
| t4 | seg 4 | stream 1 DATA | held by kernel |
| t5 (≈1 RTT later) | seg 2 retransmitted | stream 3 DATA | segs 2, 3, 4 delivered together |

Only stream 3 lost data, yet streams 1 and 5 also stalled for a round trip. This is **TCP head-of-line blocking**. HTTP/2 moved HOL blocking from the HTTP layer down to the transport layer; it did not abolish it.

On a clean wired network the effect is small. On a lossy mobile or Wi-Fi link it can make HTTP/2 slower than HTTP/1.1 with six connections, because with six connections a lost packet stalls only one-sixth of the traffic, and the loss also halves only one connection's congestion window instead of the single shared one. Measurements at Google and elsewhere showed this for loss rates of a few percent. The fix needs a transport that knows about streams, which is exactly what QUIC provides ([[c4-http3]]).

> [!NOTE] Two kinds of HOL blocking
> Keep them apart in your head. **Application-layer HOL** (one response blocks the next) is solved by HTTP/2. **Transport-layer HOL** (one lost packet blocks all bytes after it) is caused by TCP and is solved only by HTTP/3's QUIC streams.

### Multiplexing in backend systems

Between services, multiplexing changes how you size connection pools. An HTTP/1.1 client with 200 concurrent requests needs about 200 connections. An HTTP/2 client can carry them on one or two, limited by the server's `SETTINGS_MAX_CONCURRENT_STREAMS`. gRPC channels rely on this: a single channel to a backend may carry thousands of calls.

The catch is load balancing. A layer-4 (TCP) load balancer assigns *connections* to backends. If each client holds one long-lived HTTP/2 connection, all of that client's requests go to one backend, however many backends exist. This is the classic "gRPC traffic all lands on one pod" problem in Kubernetes. The fixes are a layer-7 proxy that balances individual streams (Envoy, Linkerd, an HTTP/2-aware ingress) or client-side load balancing across several connections ([[c4-httpclient-pooling]] discusses pool sizing for the Java client).

## HPACK Header Compression {#c4-hpack}

**HPACK**, defined in RFC 7541, is HTTP/2's header compression format. It shrinks request and response headers by replacing headers both sides have seen before with small index numbers and by Huffman-coding the rest.

### Why headers needed their own compressor

Headers repeat heavily. A browser loading 80 resources from one site sends nearly the same `user-agent`, `accept`, `accept-encoding`, `cookie` and `:authority` with every request. Cookies alone can be several kilobytes. Uncompressed, 80 requests with 1,500 bytes of headers each send 120 KB before a single body byte, and a typical initial TCP congestion window is only about 14 KB (10 segments). Header bytes directly cost round trips.

An earlier experimental protocol, SPDY, compressed headers with DEFLATE. In 2012 the **CRIME** attack showed why that is dangerous: if an attacker can inject chosen text into a request that also carries a secret cookie, and can observe the compressed size, they can guess the cookie one character at a time — a correct guess compresses better, so the request gets shorter. HPACK was designed to resist this. It never matches partial strings; a header either matches an entire table entry or it does not, so guessing a secret means guessing the whole value at once.

### The three tools

**The static table** is a fixed list of 61 common header fields that every implementation knows. Index 2 is `:method: GET`, index 4 is `:path: /`, index 7 is `:scheme: https`, index 8 is `:status: 200`. Some entries have only a name, such as index 1 `:authority` and index 58 `user-agent`, so the encoder can reference the name and send just the value.

**The dynamic table** is a per-connection, first-in-first-out list that both encoder and decoder maintain in lockstep. When the encoder sends a header as "literal with incremental indexing", both sides append it to the dynamic table, and later requests on the same connection can refer to it by index. Dynamic entries are numbered from 62 upwards, newest first. The table has a size limit, 4,096 bytes by default (set by the decoder with `SETTINGS_HEADER_TABLE_SIZE`). Each entry costs its name length plus value length plus 32 bytes of overhead, and when a new entry would exceed the limit, the oldest entries are evicted.

**Huffman coding** compresses literal strings using a fixed code table, optimised for the characters common in headers, defined in the RFC. Frequent characters such as lowercase letters and digits get 5–6 bit codes instead of 8 bits. A literal is flagged as Huffman-encoded or raw, whichever is shorter.

### What the encoder can emit

Every header in a header block is one of these representations:

| Representation | First bits | Effect on dynamic table |
|---|---|---|
| Indexed | `1xxxxxxx` | None; the entire field comes from a table |
| Literal with incremental indexing | `01xxxxxx` | Added to the table |
| Literal without indexing | `0000xxxx` | Not added (this hop only) |
| Literal never indexed | `0001xxxx` | Not added, and intermediaries must not add it either |

The **never-indexed** form exists for secrets. An `authorization` header or a short, guessable cookie should not be stored in a table an attacker might probe, and the flag tells any proxy re-encoding the request to keep it out of its own tables too.

### Integer encoding, by hand

HPACK packs numbers into whatever bits of a byte are left over after the type flags, called an **N-bit prefix**. If the value fits in the prefix, it is stored directly. If not, the prefix is filled with ones and the remainder follows in 7-bit groups, least significant first, with the top bit of each byte meaning "more follows". The program below implements that rule and reproduces the examples from RFC 7541.

```java title="HpackInt.java"
import java.util.ArrayList;
import java.util.List;

public class HpackInt {
    // RFC 7541 section 5.1: an integer fills an N-bit prefix, then continues in 7-bit groups.
    static List<Integer> encode(int value, int prefixBits) {
        List<Integer> out = new ArrayList<>();
        int max = (1 << prefixBits) - 1;
        if (value < max) {
            out.add(value);
            return out;
        }
        out.add(max);
        value -= max;
        while (value >= 128) {
            out.add((value % 128) + 128); // high bit set: more bytes follow
            value /= 128;
        }
        out.add(value);
        return out;
    }

    static String hex(List<Integer> bytes) {
        StringBuilder sb = new StringBuilder();
        for (int b : bytes) sb.append(String.format("%02x ", b));
        return sb.toString().trim();
    }

    public static void main(String[] args) {
        System.out.println("10 in 5-bit prefix   -> " + hex(encode(10, 5)));
        System.out.println("1337 in 5-bit prefix -> " + hex(encode(1337, 5)));
        System.out.println("42 in 8-bit prefix   -> " + hex(encode(42, 8)));
        // Indexed header field: top bit 1, index in a 7-bit prefix.
        int b = 0x80 | encode(2, 7).get(0);
        System.out.println(":method: GET (static index 2) -> " + String.format("%02x", b));
    }
}
```

```output
10 in 5-bit prefix   -> 0a
1337 in 5-bit prefix -> 1f 9a 0a
42 in 8-bit prefix   -> 2a
:method: GET (static index 2) -> 82
```

Ten fits in five bits (maximum 31), so it is one byte. 1337 does not: the prefix is filled with `31` (`0x1f`), leaving 1306, which is `0x9a` (26 with the continuation bit set) followed by `0x0a` (10, since 26 + 10 × 128 = 1306). The last line is the payoff: the entire header `:method: GET` costs **one byte**, `0x82`, because it is static-table entry 2 in the indexed form.

### A worked compression trace

Consider two requests on one connection to `api.example.com`. On the first request the encoder sends `:method: GET` as `0x82`, `:scheme: https` as `0x87`, `:path: /orders` as a literal using static name index 4, and `:authority: api.example.com` as a literal with incremental indexing using static name index 1, which inserts it into the dynamic table at index 62. On the second request, `:authority` is now the single byte `0xbe` (indexed, 62). After a few requests a typical header block is a dozen bytes instead of several hundred. Measured savings of 85–90% are common for browser traffic.

The price is **state**. The dynamic table belongs to the connection, and the decoder must process header blocks in exactly the order the encoder produced them. TCP guarantees that order, which is why HPACK works for HTTP/2 and why HTTP/3 needed a different design ([[c4-http3]] covers QPACK). It also means header blocks cannot be interleaved: once a `HEADERS` frame without `END_HEADERS` is sent, only `CONTINUATION` frames for that same stream may follow until the block ends.

> [!MISTAKE] Assuming a large header limit is harmless
> A decoder must hold the dynamic table and the decompressed headers in memory. Servers cap decompressed header size (for example Tomcat's `maxHttpHeaderSize`, Netty's `maxHeaderListSize`, advertised as `SETTINGS_MAX_HEADER_LIST_SIZE`). Raising these to "fix" a `431 Request Header Fields Too Large` hides a client sending runaway cookies and opens the door to memory exhaustion. The 2024 "CONTINUATION flood" vulnerabilities came from servers that buffered endless `CONTINUATION` frames without a limit.

## Stream & Connection Flow Control {#c4-http2-flow-control}

**Flow control** in HTTP/2 lets a receiver limit how much body data a sender may transmit before the receiver grants more. It works at two levels at once: per stream and for the whole connection.

### Why TCP flow control is not enough

TCP already has flow control ([[c4-tcp-flow-control]]): the receiver advertises a window, and the sender never has more unacknowledged bytes in flight than that. But TCP's window covers the whole connection. Imagine a proxy forwarding two streams from one client connection to two backends. One backend reads slowly. If the proxy keeps accepting that stream's bytes, its buffer grows without bound. If it stops reading the TCP socket, it stops *all* streams, including the one whose backend is fast. The proxy needs a way to say "slow down on stream 3 only". That is what HTTP/2 flow control provides.

### How the windows work

Each side keeps a **send window** for every stream and one for the connection, measured in bytes. Sending a `DATA` frame consumes its payload size from both the stream's window and the connection window. A sender may not send `DATA` that would take either window below zero. The receiver returns credit with `WINDOW_UPDATE` frames: on a stream ID to grow that stream's window, or on stream 0 to grow the connection window.

The rules, which trip up even experienced engineers:

- Both windows start at **65,535 bytes**.
- `SETTINGS_INITIAL_WINDOW_SIZE` changes the initial window of **streams only**. The connection window can only be enlarged by a `WINDOW_UPDATE` on stream 0.
- Only `DATA` frames are flow-controlled. `HEADERS`, `SETTINGS`, `PING` and the rest are always allowed, so control traffic is never starved.
- Windows may not exceed 2^31 − 1 bytes; overflowing is a protocol error.
- Flow control is **hop-by-hop**. A proxy has its own windows on each side.
- It cannot be disabled, but a receiver can grant a window so large that it never binds.

### A stall, step by step

Suppose a client downloads a 1 MB file and never raises the defaults. The server sends 65,535 bytes and must stop. The client's HTTP/2 library hands the bytes to the application and sends `WINDOW_UPDATE` for, say, 32 KB on both the stream and the connection. The server sends 32 KB more and waits again. Throughput is capped at roughly one window per round trip: with a 64 KB window and a 100 ms round-trip time, that is about 640 KB/s, regardless of link speed. This is the same arithmetic as TCP's [[c4-bandwidth-delay-product]]: to fill a 100 Mbit/s path with 100 ms RTT you need about 1.25 MB in flight.

This is why clients raise the windows at startup. Browsers advertise stream windows of several megabytes and send an early `WINDOW_UPDATE` on stream 0 to enlarge the connection window. gRPC Java uses a 1 MB default and can tune windows dynamically from measured bandwidth-delay product. If you see an HTTP/2 transfer that is mysteriously slow over a long-distance link while HTTP/1.1 is fast, a small HTTP/2 window is the first thing to check.

### What the two levels buy you

The per-stream window lets a receiver apply backpressure to one stream: a gRPC server streaming to a slow consumer stops when that consumer's stream window hits zero, while other calls on the connection continue. The connection window bounds total buffered memory for the whole connection. A receiver typically keeps the connection window larger than any single stream's, so one stalled stream cannot consume all the credit and starve the others.

```mermaid title="Two windows gate every DATA frame"
flowchart LR
    A["DATA frame, 16 KB"] --> B{"stream window >= 16 KB?"}
    B -- no --> W["wait for WINDOW_UPDATE on stream"]
    B -- yes --> C{"connection window >= 16 KB?"}
    C -- no --> X["wait for WINDOW_UPDATE on stream 0"]
    C -- yes --> D["send; subtract 16 KB from both"]
```

> [!INTERVIEW] Flow control versus congestion control
> If asked, separate the two clearly. Flow control protects the **receiver's** buffers and is set by the receiver. Congestion control protects the **network** and is inferred by TCP from loss and delay. HTTP/2 adds a second layer of flow control on top of TCP's; it adds no congestion control, because the TCP connection already has it.

## Priorities & Why Server Push Declined {#c4-http2-priorities-push}

HTTP/2 shipped with two features meant to make pages load faster beyond plain multiplexing: **stream priorities**, which tell the server which responses matter most, and **server push**, which lets the server send responses before they are requested. Both looked promising in 2015. By 2022 the priority scheme had been deprecated and push had been removed from browsers. The reasons teach a lot about protocol design.

### The original priority tree

Multiplexing creates a scheduling problem. If the server has data ready for twenty streams, which should it send first? The render-blocking CSS matters more than an image below the fold. RFC 7540 let the client express this as a **dependency tree**: each stream could depend on a parent stream and carry a weight from 1 to 256. Children received bandwidth only after their parent finished, and siblings shared bandwidth in proportion to weight. Clients sent this in `HEADERS` frames or separate `PRIORITY` frames, and could reshape the tree at any time.

In practice it failed for several reasons. It was complex: each browser built a very different tree (Chrome a single chain, Firefox a set of placeholder groups), so servers could not tune for one shape. Many servers, CDNs and proxies ignored priorities entirely or implemented them incorrectly, and a proxy that reorders by its own logic destroys the client's intent. The tree also required tracking state for closed streams to keep the structure intact, which interacted badly with stream limits. Studies of real servers found most did not prioritise usefully at all.

RFC 9113 (2022) deprecated the tree. Implementations may still parse `PRIORITY` frames but are encouraged to ignore them, and a peer can send `SETTINGS_NO_RFC7540_PRIORITIES` to declare it does not use them.

### Extensible priorities

The replacement is RFC 9218, **Extensible Prioritization Scheme for HTTP** (2022), and it works for both HTTP/2 and HTTP/3. Instead of a tree, each response has two parameters:

- **urgency** `u`, an integer from 0 (most urgent) to 7, default 3;
- **incremental** `i`, a boolean saying whether the response is useful as it arrives in pieces (a progressive image) or only when complete (a script).

The client sends them in an ordinary request header, `Priority: u=1, i`, or in a `PRIORITY_UPDATE` frame to change them later. The server sends all urgency-0 responses before urgency-1, and so on; within a level, incremental responses share bandwidth while non-incremental ones go one at a time. Because it is a header, a proxy can read it, and a server can override it (for example, to boost a hero image the server knows matters). Major browsers and CDNs such as Cloudflare use this scheme.

### Server push

**Server push** let a server send a response the client had not asked for yet. When the server saw a request for `index.html`, it could send a `PUSH_PROMISE` frame announcing "I am about to send you `/style.css` on stream 2" and then send it, saving the round trip the browser would otherwise spend parsing the HTML and requesting the stylesheet.

It rarely helped, for reasons that are easy to underestimate:

- **The server cannot see the browser cache.** If the client already has `style.css`, the push wastes bandwidth at exactly the moment the page is competing for it. The client can cancel with `RST_STREAM`, but by then the bytes are often in flight. Proposals such as cache digests to fix this were never standardised.
- **Push competes with the response it accompanies.** Pushed bytes delay the HTML itself unless prioritisation is perfect, which, as above, it usually was not.
- **Push semantics were awkward.** Pushed responses lived in a per-connection "push cache" separate from the HTTP cache, with browser-specific rules for how long they stayed and whether they could be used.
- **Little adoption, mixed results.** Chrome measured that only a tiny fraction of HTTP/2 connections used push, and that it did not improve performance on average.

Chrome disabled push by default in Chrome 106 (2022). Firefox removed it in version 132 (2024). Clients turn it off by sending `SETTINGS_ENABLE_PUSH = 0`, and many servers never implemented it. HTTP/3 defines push too, but browsers do not use it there either.

The ideas behind push survive in better forms. `<link rel="preload">` lets the *page* say what it needs, and the browser fetches it with full knowledge of its own cache. **103 Early Hints** (RFC 8297) lets the server send an interim response with `Link: </style.css>; rel=preload` while it is still generating the main response, for example during a slow database query; the browser decides whether to fetch. Chrome supports Early Hints since version 103, and several CDNs can send them.

> [!TIP] When you meet push in code
> Servlet 4's `PushBuilder` and old Spring examples that use it still compile, but against modern browsers the push is either refused or ignored. Replace them with preload links or Early Hints.

## How it works internally: one connection, end to end

Putting the pieces together, here is what happens when a browser opens `https://shop.example/` over HTTP/2:

1. TCP handshake, then TLS handshake with ALPN offering `h2`; the server selects `h2`.
2. The client sends the preface and `SETTINGS` (for example a large initial window, `ENABLE_PUSH = 0`, header table size) plus a `WINDOW_UPDATE` on stream 0. The server sends its `SETTINGS`, including `MAX_CONCURRENT_STREAMS = 100`. Each side acknowledges.
3. The client sends `HEADERS` on stream 1 for `/`, HPACK-encoded, with `Priority: u=0`.
4. The server returns `HEADERS` and `DATA` frames for stream 1. As HTML arrives, the browser discovers CSS, scripts and images and opens streams 3, 5, 7, …, each costing only a few bytes of headers thanks to the dynamic table.
5. The server interleaves `DATA` frames of all open streams, ordered by urgency, each frame allowed only while its stream and the connection have window left. The client keeps topping up windows with `WINDOW_UPDATE`.
6. If the user navigates away, the browser sends `RST_STREAM` for unfinished streams. Eventually the idle connection is closed, ideally with `GOAWAY`.

On the Java side, `java.net.http.HttpClient` uses HTTP/2 by default (`HttpClient.Version.HTTP_2`): over `https` it negotiates via ALPN and falls back to HTTP/1.1 if the server declines, and it multiplexes concurrent requests to the same origin on one connection. Spring Boot 3 enables HTTP/2 in its embedded Tomcat, Jetty or Undertow server with `server.http2.enabled=true` (TLS needed for browsers).

## In real systems

**At the edge.** CDNs and load balancers terminate HTTP/2 from browsers and often speak HTTP/1.1 to origins ([[c4-tls-termination]]). That is fine for most sites; the expensive part, many requests over a high-latency client link, is where HTTP/2 helps most.

**Between services.** gRPC requires HTTP/2 end to end, including trailers for status codes, so every proxy on the path must support HTTP/2 to the backend. A common outage pattern is an intermediary that downgrades to HTTP/1.1 and breaks gRPC.

**Debugging.** `curl --http2 -v https://example.com` shows ALPN negotiation; Wireshark ([[c4-tcpdump-wireshark]]) decodes HTTP/2 frames when given TLS session keys via `SSLKEYLOGFILE`. Look for `RST_STREAM` error codes (`REFUSED_STREAM`, `CANCEL`, `ENHANCE_YOUR_CALM`) and `GOAWAY` frames when requests fail without an HTTP status.

**Connection lifetime.** Because one connection carries everything, losing it hurts more. Servers send `GOAWAY` before restarting; clients must retry the streams above the last-processed ID. Idle connections are often closed by NAT gateways or load balancers silently; HTTP/2 `PING` frames act as keep-alives where configured (gRPC keepalive).

## Trade-offs and alternatives

| | HTTP/1.1 | HTTP/2 | HTTP/3 |
|---|---|---|---|
| Concurrency per connection | One exchange at a time | Many streams | Many streams |
| Application HOL blocking | Yes | No | No |
| Transport HOL blocking | Per connection | Across all streams | Per stream only |
| Header compression | None | HPACK | QPACK |
| Typical connections per origin | Up to 6 | 1 | 1 |
| Debuggable with telnet | Yes | No (binary, TLS) | No |

HTTP/2 wins clearly for many small requests over moderate-latency links: web pages, APIs called in bursts, RPC. It gains little for a single large download, which is already one stream. It can lose to HTTP/1.1 on lossy networks because of transport HOL blocking and the single shared congestion window. It adds operational complexity: binary framing, stateful compression and a large attack surface (Rapid Reset, CONTINUATION floods, HPACK bombs) that HTTP/1.1 servers did not have. Where the network is lossy or clients are mobile, [[c4-http3]] removes the transport-layer limitation while keeping the same model.

## Common mistakes

- **Keeping HTTP/1.1 workarounds.** Domain sharding forces extra connections and defeats multiplexing; giant bundles defeat caching. Serve assets from one origin and split bundles sensibly.
- **Thinking HTTP/2 removed all head-of-line blocking.** It removed the HTTP-level kind. A lost TCP segment still stalls every stream.
- **Balancing HTTP/2 at layer 4.** Long-lived multiplexed connections pin all of a client's requests to one backend. Balance per request at layer 7 or spread across several connections.
- **Leaving default flow-control windows on high-latency links.** A 64 KB window caps throughput at window ÷ RTT. Raise the stream and connection windows.
- **Expecting `SETTINGS_INITIAL_WINDOW_SIZE` to change the connection window.** It affects streams only; the connection window grows only through `WINDOW_UPDATE` on stream 0.
- **Building on server push.** Browsers no longer accept it. Use preload links or 103 Early Hints.
- **Forwarding hop-by-hop headers.** A proxy translating HTTP/1.1 to HTTP/2 must strip `Connection`, `Keep-Alive` and `Transfer-Encoding`, or the peer will reject the stream as malformed.

## Interview perspective

**"What problem does HTTP/2 solve and how?"** Start from HTTP/1.1's one-exchange-at-a-time connections and the six-connection workaround. Then explain binary frames tagged with stream IDs, interleaving on one connection, HPACK for repeated headers. A strong answer adds that semantics are unchanged, so applications need no rewrite.

**"Is HTTP/2 always faster?"** No. Explain transport HOL blocking with a concrete lost-packet example and note that on lossy links HTTP/1.1 with several connections can win. This leads naturally into HTTP/3.

**"Why can't HTTP/2 use gzip for headers?"** Because of CRIME: compressing secrets together with attacker-controlled text leaks the secret through size. HPACK only matches whole fields and offers never-indexed literals.

**Follow-ups to expect:** how flow control differs from TCP's (per stream, hop-by-hop, only `DATA`); why gRPC load balancing needs layer 7; what `GOAWAY` guarantees during deploys (streams above the last ID were not processed and are safe to retry); and why server push failed (no cache knowledge, competition with the main response, low use).

## Practice

1. A frame header reads `00 00 08 06 00 00 00 00 00` in hex. Decode the length, type, flags and stream ID. What frame is this and what does it do?
2. A client sends six requests on one connection. Which stream IDs will they use? The server pushes one response. What ID can it use?
3. A service downloads 50 MB files from a peer 150 ms away over HTTP/2 and gets about 400 KB/s, while HTTP/1.1 gets 40 MB/s. Explain the likely cause and the two settings or frames you would change.
4. Using the static table entries in this lesson, write the HPACK bytes for a header block containing `:method: GET`, `:scheme: https`, `:path: /`.
5. Your team's gRPC service runs eight pods behind a TCP load balancer, and one pod is at 90% CPU while the others idle. Explain why and propose two fixes.

## Quick revision {#quick-revision}

- HTTP/2 (RFC 9113, originally RFC 7540) changes HTTP's wire format, not its semantics.
- Negotiated with ALPN `h2` over TLS; `h2c` is cleartext with prior knowledge. Connection starts with the 24-byte preface plus `SETTINGS`.
- Frame = 9-byte header (24-bit length, type, flags, 31-bit stream ID) + payload; default max payload 16,384 bytes.
- Ten frame types: `DATA`, `HEADERS`, `PRIORITY`, `RST_STREAM`, `SETTINGS`, `PUSH_PROMISE`, `PING`, `GOAWAY`, `WINDOW_UPDATE`, `CONTINUATION`.
- Client streams odd, server streams even, stream 0 = connection; IDs only increase and are never reused.
- Pseudo-headers `:method :scheme :authority :path :status`; lowercase names; no connection-specific headers.
- Multiplexing removes application-layer HOL blocking; TCP loss still stalls all streams (transport HOL).
- HPACK: 61-entry static table, per-connection dynamic table (default 4,096 bytes, entry = name + value + 32), Huffman literals, never-indexed literals for secrets; designed against CRIME.
- Flow control: per-stream and connection windows, both start at 65,535; `SETTINGS_INITIAL_WINDOW_SIZE` affects streams only; only `DATA` counts; throughput ≤ window ÷ RTT.
- RFC 7540 priority tree deprecated; RFC 9218 `Priority: u=0..7, i` replaces it.
- Server push removed from Chrome (106) and Firefox (132); use preload or 103 Early Hints.
- Rapid Reset (CVE-2023-44487) abused `RST_STREAM`; keep servers patched.

## Key takeaways {#key-takeaways}

- HTTP/2 multiplexes many streams over one TCP connection by splitting messages into length-prefixed binary frames tagged with stream IDs.
- It solves head-of-line blocking at the HTTP layer but not at the TCP layer, which is why lossy networks can make it slower and why HTTP/3 exists.
- HPACK compresses headers with static and dynamic tables plus Huffman coding, trading memory and ordering dependence for large byte savings while resisting CRIME.
- Flow control works per stream and per connection; default 64 KB windows throttle high-latency transfers unless raised.
- Priorities were simplified to urgency plus incremental in RFC 9218, and server push gave way to preload and Early Hints.
- Long-lived multiplexed connections change load balancing and connection pooling; balance requests at layer 7.

```quiz
Q: An HTTP/2 connection carries streams 1, 3 and 5. A TCP segment containing only stream 3 data is lost. What happens to streams 1 and 5?
- [ ] Nothing; HTTP/2 multiplexing keeps them flowing
- [x] They stall until the lost segment is retransmitted, because TCP delivers bytes strictly in order
- [ ] They are reset with RST_STREAM and must be retried
- [ ] Only stream 5 stalls, because its ID is higher than 3
> TCP has no idea where HTTP/2 streams begin and end. Bytes after the gap are held in the kernel until the retransmission arrives, whichever stream they belong to. Multiplexing removed HTTP-level HOL blocking, not TCP's; nothing is reset.
```

```quiz
Q: A client sends SETTINGS_INITIAL_WINDOW_SIZE = 4 MB and nothing else. How much DATA can the server send before any WINDOW_UPDATE?
- [ ] 4 MB on every stream, with no overall limit
- [x] Up to 4 MB per stream, but no more than 65,535 bytes in total across the connection
- [ ] 65,535 bytes per stream, because settings only apply to new connections
- [ ] 4 MB in total across the connection
> The setting changes only the initial stream windows. The connection window starts at 65,535 bytes and can grow only through a WINDOW_UPDATE on stream 0, so it becomes the binding limit. This is a frequent cause of slow HTTP/2 transfers.
```

```quiz
Q: Why does HPACK use table indexes and Huffman coding instead of compressing headers with DEFLATE?
- [ ] DEFLATE is too slow for modern servers
- [ ] DEFLATE cannot compress binary frames
- [x] DEFLATE's substring matching lets an attacker who controls part of a request learn secret headers from the compressed size (CRIME)
- [ ] Huffman coding produces smaller output than DEFLATE in every case
> With DEFLATE, a guessed cookie prefix that matches the real one compresses better, so request size leaks the secret byte by byte. HPACK matches only whole header fields, so partial guesses reveal nothing. Speed and ratio were not the reasons.
```

```quiz
Q: Why did browsers remove HTTP/2 server push?
- [ ] HTTP/3 does not define push, so it had to go for consistency
- [x] Servers cannot see the client's cache, so pushes often wasted bandwidth, and measured benefits were rare
- [ ] PUSH_PROMISE frames were a security vulnerability
- [ ] Push only worked over cleartext h2c
> The server pushes blind; if the browser already has the resource, the push competes with useful bytes. Chrome found it was rarely used and rarely helped. HTTP/3 does define push, and the replacement is preload links and 103 Early Hints.
```
