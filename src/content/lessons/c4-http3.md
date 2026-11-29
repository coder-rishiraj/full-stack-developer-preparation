---
summary: HTTP/3 carries HTTP over QUIC, a transport built on UDP with TLS 1.3 inside it and streams that recover from loss independently. You will learn how QUIC streams remove TCP head-of-line blocking, how QPACK adapts header compression to out-of-order delivery, how connection IDs let a connection survive a network change, and how clients discover HTTP/3 and fall back when UDP is blocked.
difficulty: advanced
minutes: 65
objectives:
  - Explain how QUIC streams isolate packet loss and why that required moving off TCP
  - Compare the HTTP/2 and HTTP/3 connection setup cost in round trips and explain the replay risk of 0-RTT
  - Explain how QPACK's encoder and decoder streams avoid the head-of-line blocking HPACK would cause
  - Trace a connection migration using connection IDs and path validation
  - Design an HTTP/3 deployment with Alt-Svc or HTTPS records, ALPN and a TCP fallback
---

## Introduction

[[c4-http2]] put many HTTP exchanges on one TCP connection, which removed head-of-line blocking at the HTTP layer. It could not remove it at the transport layer: TCP delivers one ordered byte stream, so a single lost packet holds back every stream's data behind it until the retransmission arrives. On lossy mobile and Wi-Fi links this made HTTP/2 sometimes slower than HTTP/1.1.

Fixing that requires a transport that knows about streams. Changing TCP was not practical: TCP lives in operating-system kernels that update slowly, and countless middleboxes (firewalls, NATs, load balancers) inspect and rewrite TCP headers, breaking anything unfamiliar. Google's answer, first deployed around 2013, was **QUIC**: a new transport implemented in user space on top of **UDP**, which middleboxes pass through mostly untouched, and encrypted almost entirely so middleboxes cannot ossify it again. The IETF standardised QUIC in 2021 (RFC 9000 for the transport, RFC 9001 for its use of TLS, RFC 9002 for loss recovery and congestion control), and **HTTP/3** — HTTP mapped onto QUIC — in 2022 as RFC 9114, with **QPACK** header compression in RFC 9204.

HTTP/3 keeps HTTP semantics and most of HTTP/2's ideas: streams, compressed headers, a binary frame format. What changes is that streams, flow control and stream cancellation now belong to the transport. The result is faster connection setup, loss that affects only the stream it hit, and connections that survive a phone switching from Wi-Fi to cellular. All major browsers support HTTP/3, and large CDNs serve a substantial share of web traffic over it. For backend engineers it mostly appears at the edge: CDNs and load balancers terminate it, and you decide whether to enable it, how clients find it, and what happens when UDP is blocked.

## Before you start

- [[c4-http2]] — streams, frames, HPACK and the TCP head-of-line problem this lesson starts from.
- [[c4-udp]] — QUIC packets are UDP datagrams; you need to know UDP gives no reliability or ordering.
- [[c4-tcp]] — handshakes, retransmission and [[c4-tcp-congestion-control]]; QUIC reimplements these ideas.
- [[c4-tls13-handshake]] — QUIC embeds the TLS 1.3 handshake, including 0-RTT resumption ([[c4-tls-resumption]]).
- [[c4-dns-records]] — helpful for the HTTPS record section.

## The intuition

Go back to the road from the HTTP/2 lesson: one lane, trucks carrying labelled crates from many deliveries, and a breakdown that stops every truck behind it. QUIC replaces the single lane with a dispatcher who tracks each delivery separately. Trucks still share the same road, but when a crate for delivery 3 goes missing, the dispatcher lets crates for deliveries 1 and 5 continue to their warehouses and asks only for delivery 3's crate to be resent. Ordering is guaranteed *within* each delivery, not across all of them.

The second change is the address on the trucks. TCP identifies a connection by four numbers: source IP, source port, destination IP, destination port. Change any of them — your phone joins a new network — and the connection is gone. QUIC writes a **connection ID** on every packet instead, so the server recognises the connection even when it arrives from a new address.

## What HTTP/3 changes from HTTP/2

| Concern | HTTP/2 | HTTP/3 |
|---|---|---|
| Transport | TCP | QUIC over UDP (usually port 443) |
| Encryption | TLS on top of TCP, optional in principle | TLS 1.3 built into QUIC, always on |
| Streams and their IDs | HTTP/2 framing layer | QUIC transport |
| Flow control | HTTP/2 `WINDOW_UPDATE` | QUIC `MAX_DATA`, `MAX_STREAM_DATA` |
| Stream cancellation | `RST_STREAM` | QUIC `RESET_STREAM`, `STOP_SENDING` |
| Header compression | HPACK | QPACK |
| Connection identity | IP/port four-tuple | Connection IDs |
| New connection cost | TCP 1 RTT + TLS 1.3 1 RTT | 1 RTT (0-RTT on resumption) |

Because QUIC does so much, HTTP/3 itself is thin. Its frames ride inside QUIC streams: `HEADERS` and `DATA` on request streams, and `SETTINGS`, `GOAWAY` and a few others on a control stream. There is no HTTP/3 `WINDOW_UPDATE`, `PING` or `RST_STREAM` frame, because QUIC provides those functions for every stream. The HTTP/3 frame header is also different: type and length are each a QUIC variable-length integer, and there is no stream ID or flags field, because the QUIC stream already identifies the request and the stream's end replaces `END_STREAM`.

### The handshake

On TCP, a new HTTPS connection with TLS 1.3 costs two round trips before the request can be sent: one for TCP's SYN/SYN-ACK, one for TLS's ClientHello/ServerHello. QUIC merges them. Its first packet from the client, an **Initial** packet, carries the TLS ClientHello; the server's reply carries the ServerHello and certificate; the client can send its HTTP request with its next flight. That is **one round trip** to the first request byte. On a 100 ms mobile path that saves 100 ms on every new connection.

With **0-RTT**, a client that has connected before can resume with a pre-shared key and send its request in the very first flight, alongside the ClientHello. The cost is **replay**: an attacker who captures that first flight can resend it, and the server may process the request twice, because 0-RTT data is not protected by a fresh handshake. RFC 9114 and RFC 8470 therefore say 0-RTT should be used only for requests that are safe to repeat, typically idempotent `GET`s. A server that receives an unsafe request in early data can answer **`425 Too Early`**, and the client retries after the handshake completes. In practice CDNs accept 0-RTT only for safe methods, and many origins disable it entirely. Never let a payment `POST` be processed from early data.

The QUIC handshake also defends against abuse that UDP otherwise invites. Because UDP source addresses are easy to forge, an attacker could send a small Initial packet with a victim's address and make the server blast its large certificate at the victim. QUIC limits a server to sending at most **three times** the bytes it has received from an unvalidated address, and clients must pad their Initial packets to at least **1,200 bytes**, which raises that budget and also checks that the path can carry reasonably large datagrams. A server under load can also demand a **Retry** round trip with a token to prove the client owns its address, much like TCP SYN cookies.

## QUIC Streams & Loss Isolation {#c4-quic-streams}

A **QUIC stream** is an ordered, reliable byte stream inside a QUIC connection, and a connection can carry many of them at once. The key property is that each stream is delivered in order *independently*: a lost packet delays only the streams whose data it carried. This is what HTTP/2 wanted from its streams but could not get while running on TCP.

### How QUIC numbers things

TCP gives every byte a sequence number in one shared space, so a gap anywhere blocks everything after it. QUIC separates two numbering schemes.

**Packet numbers** identify packets for acknowledgement and loss detection. They only ever increase; a retransmission goes in a *new* packet with a new number. That removes an ambiguity TCP has always had: when TCP receives an ACK for a retransmitted segment, it cannot tell whether the ACK was for the original or the copy, which skews round-trip measurements. QUIC acknowledgements also report many received ranges at once (TCP's selective-acknowledgement option allows only a few), so the sender knows precisely what is missing.

**Stream offsets** say where data belongs. Application data travels in `STREAM` frames, each carrying a stream ID, a byte offset within that stream, and the bytes. The receiver reassembles each stream separately from its offsets. When a packet is lost, the sender re-sends the *frames* it carried — possibly in a different packet, possibly combined with newer data. Other streams' frames in later packets are delivered to the application immediately.

Replay the HTTP/2 example from [[c4-http2]] on QUIC:

| Time | Packet | Contains | What the HTTP/3 layer sees |
|---|---|---|---|
| t1 | pn 1 | stream 0 bytes 0–1199 | delivered |
| t2 | pn 2 (lost) | stream 4 bytes 0–1199 | — |
| t3 | pn 3 | stream 8 bytes 0–1199 | delivered |
| t4 | pn 4 | stream 0 bytes 1200–2399 | delivered |
| t5 | pn 5 | stream 4 bytes 0–1199 (resent) | stream 4 delivered |

Only stream 4 waited. Streams 0 and 8 never noticed the loss. The connection still has one congestion controller, so the sender slows down after a loss for the whole connection — loss isolation is about *delivery order*, not about bandwidth. QUIC's congestion control in RFC 9002 resembles TCP NewReno, and real implementations commonly use CUBIC or BBR.

### Stream IDs

QUIC stream IDs are 62-bit numbers, and their two lowest bits encode who opened the stream and whether data flows both ways:

| Low bits | Stream type |
|---|---|
| `0x0` | Client-initiated, bidirectional |
| `0x1` | Server-initiated, bidirectional |
| `0x2` | Client-initiated, unidirectional |
| `0x3` | Server-initiated, unidirectional |

So client request streams are 0, 4, 8, 12, …. QUIC encodes these IDs, lengths and offsets as **variable-length integers**: the top two bits of the first byte say whether the number takes 1, 2, 4 or 8 bytes, which keeps small numbers small. The program below encodes and decodes them and classifies stream IDs; the values are the examples in RFC 9000.

```java title="QuicVarint.java"
public class QuicVarint {
    // RFC 9000 section 16: the top two bits of the first byte give the length (1, 2, 4 or 8).
    static byte[] encode(long v) {
        int len;
        long prefix;
        if (v < (1L << 6)) { len = 1; prefix = 0b00; }
        else if (v < (1L << 14)) { len = 2; prefix = 0b01; }
        else if (v < (1L << 30)) { len = 4; prefix = 0b10; }
        else if (v < (1L << 62)) { len = 8; prefix = 0b11; }
        else throw new IllegalArgumentException("over 2^62 - 1");
        byte[] out = new byte[len];
        for (int i = len - 1; i >= 0; i--) {
            out[i] = (byte) v;
            v >>>= 8;
        }
        out[0] |= (byte) (prefix << 6);
        return out;
    }

    static long decode(byte[] in) {
        long v = in[0] & 0x3f;
        for (int i = 1; i < in.length; i++) v = (v << 8) | (in[i] & 0xff);
        return v;
    }

    static String streamKind(long id) {
        String who = (id & 1) == 0 ? "client" : "server";
        String dir = (id & 2) == 0 ? "bidirectional" : "unidirectional";
        return who + "-initiated " + dir;
    }

    public static void main(String[] args) {
        long[] values = {37, 15293, 494878333, 151288809941952652L};
        for (long v : values) {
            StringBuilder sb = new StringBuilder();
            byte[] enc = encode(v);
            for (byte b : enc) sb.append(String.format("%02x", b));
            System.out.printf("%d -> %s (%d bytes, decodes to %d)%n",
                    v, sb, enc.length, decode(enc));
        }
        for (long id : new long[] {0, 1, 2, 3, 4}) {
            System.out.println("stream " + id + ": " + streamKind(id));
        }
    }
}
```

```output
37 -> 25 (1 bytes, decodes to 37)
15293 -> 7bbd (2 bytes, decodes to 15293)
494878333 -> 9d7f3e7d (4 bytes, decodes to 494878333)
151288809941952652 -> c2197c5eff14e88c (8 bytes, decodes to 151288809941952652)
stream 0: client-initiated bidirectional
stream 1: server-initiated bidirectional
stream 2: client-initiated unidirectional
stream 3: server-initiated unidirectional
stream 4: client-initiated bidirectional
```

`encode` picks the smallest length that fits, writes the value big-endian, then ORs the length code into the top two bits. 37 fits in six bits and costs one byte; 15293 needs fourteen bits, so its first byte starts with `01` (`0x7b`). `decode` masks those two bits off with `0x3f` before reading the rest. `streamKind` reads bit 0 for the initiator and bit 1 for direction.

### How HTTP/3 uses streams

Each HTTP request and response uses one client-initiated bidirectional stream: the client sends a `HEADERS` frame and optional `DATA` frames, then ends its side; the server answers on the same stream. Unidirectional streams carry connection-level traffic, each beginning with a stream-type byte: a **control stream** (type `0x00`) carrying `SETTINGS` and `GOAWAY`, the QPACK **encoder** and **decoder** streams (`0x02`, `0x03`), and push streams (`0x01`), which browsers do not use.

Flow control moves into QUIC with the same two levels as HTTP/2: `MAX_STREAM_DATA` per stream and `MAX_DATA` for the connection. QUIC also limits how many streams the peer may open with `MAX_STREAMS`, which replaces HTTP/2's `SETTINGS_MAX_CONCURRENT_STREAMS`. Cancellation is per direction: `RESET_STREAM` abandons sending on a stream, and `STOP_SENDING` asks the peer to stop sending to you — a browser uses it when the user navigates away from a download.

> [!NOTE] Where the work happens
> TCP lives in the kernel; QUIC usually lives in a user-space library (quiche, msquic, ngtcp2, Netty's QUIC codec, Google's QUICHE in Chrome). That made fast iteration possible, but it costs CPU: each UDP datagram crosses the kernel boundary separately and encryption covers every packet. Implementations recover much of this with UDP segmentation offload (GSO/GRO) and batched system calls, yet QUIC servers typically still use more CPU per byte than TCP+TLS.

## QPACK Header Compression {#c4-qpack}

**QPACK** (RFC 9204) is the header compression format for HTTP/3. It keeps HPACK's ideas — a static table, a dynamic table both sides share, Huffman-coded literals — but changes how the dynamic table is updated so that compression does not reintroduce the head-of-line blocking QUIC just removed.

### Why HPACK cannot be reused

HPACK ([[c4-hpack]]) updates its dynamic table *inside* header blocks. Request 1's headers might say "insert `:authority: api.example.com` at index 62", and request 2's headers then say "index 62". That works in HTTP/2 because TCP delivers request 1's bytes before request 2's. In HTTP/3, requests travel on separate QUIC streams that are delivered independently. If the packet carrying request 1 is lost, request 2 might arrive first and refer to an entry the decoder does not have. Either the decoder misreads it — corrupting headers — or it must wait for request 1, which is head-of-line blocking again, now caused by compression.

### The QPACK design

QPACK takes table updates out of the request streams. Each side opens two unidirectional streams:

- On the **encoder stream**, the encoder sends instructions that modify the dynamic table: insert this name and value, insert this value with a name from a table, duplicate an existing entry, change capacity.
- On the **decoder stream**, the decoder sends acknowledgements back: "I have processed the header block on stream N", "insert count increment", "stream N was cancelled".

Header blocks on request streams only *reference* entries. Each header block begins with a **Required Insert Count**: the number of table insertions the decoder must have processed before it can decode this block. If the decoder's table is behind, the stream is **blocked** until the encoder-stream instructions arrive — but only that stream, and only if the encoder chose to risk it.

That choice is the heart of QPACK. The decoder advertises `SETTINGS_QPACK_BLOCKED_STREAMS`, the maximum number of streams that may be blocked waiting on table updates, and `SETTINGS_QPACK_MAX_TABLE_CAPACITY`. Both default to **0**, which means no dynamic table at all until the decoder opts in. An encoder that wants zero blocking risk references only entries the decoder has already acknowledged; a newly inserted entry is sent as a literal for that request and referenced by index only in later requests, after the acknowledgement. An encoder that accepts some risk references fresh entries immediately and gets better compression, up to the blocked-streams limit.

Eviction gets similar care. HPACK evicts the oldest entry whenever space runs out. In QPACK the encoder may not evict an entry that an unacknowledged header block might still reference, so it tracks which entries are in use and sometimes sends a literal instead of inserting.

### Static table and indexing differences

QPACK's static table has **99 entries**, indexed from 0, compared with HPACK's 61 from 1. It was built from measured traffic, so it includes complete pairs such as `content-type: application/json`, `accept-encoding: gzip, deflate, br` and several common `cache-control` values that HPACK had only as names. QPACK also indexes dynamic entries relative to a base set per header block, rather than by a single moving index, so references stay valid as new entries are inserted. The "never indexed" flag for sensitive values survives, for the same CRIME-resistance reasons as in HPACK.

| | HPACK | QPACK |
|---|---|---|
| Used by | HTTP/2 | HTTP/3 |
| Static table | 61 entries, 1-indexed | 99 entries, 0-indexed |
| Dynamic table updates | Inside header blocks | On a separate encoder stream |
| Relies on in-order delivery | Yes | No; blocking is bounded and opt-in |
| Default dynamic table size | 4,096 bytes | 0 until the decoder advertises capacity |
| Acknowledgements | Not needed | Decoder stream |

The cost is complexity. QPACK has more state to track and more ways to deadlock if implemented carelessly. In exchange, compression ratios close to HPACK's are possible without letting one lost packet stall unrelated requests.

## Connection IDs & Migration {#c4-quic-connection-migration}

**Connection migration** is QUIC's ability to keep a connection alive when the client's IP address or port changes. It works because QUIC identifies connections by **connection IDs** carried in packet headers, not by the IP/port **four-tuple** that defines a TCP connection.

### The problem with four-tuples

A TCP connection is the tuple (source IP, source port, destination IP, destination port). When a phone walks out of Wi-Fi range and switches to cellular, its IP changes and every TCP connection dies; the app sees errors, reconnects, repeats the TCP and TLS handshakes, and resends whatever was in flight. Less visibly, a home router's **NAT** ([[c4-nat-pat]]) may forget an idle mapping and assign a new external port when traffic resumes — called **NAT rebinding** — and the server sees packets from an unknown four-tuple.

### How connection IDs work

Every QUIC endpoint chooses the connection IDs that its *peer* will put on packets sent to it. During the handshake each side announces an initial ID, and later issues more with `NEW_CONNECTION_ID` frames (and retires old ones with `RETIRE_CONNECTION_ID`). A server's load balancer and QUIC stack route an incoming packet by its destination connection ID, so a packet arriving from a new address still reaches the right connection state.

Migration then works like this:

1. The client's address changes, deliberately (it switched interface) or not (NAT rebinding). It sends packets from the new address. For deliberate migration it switches to a fresh connection ID the server issued earlier.
2. The server recognises the connection by ID. Before sending much data to the new address, it **validates the path**: it sends a `PATH_CHALLENGE` frame with 8 random bytes, and the client must echo them in `PATH_RESPONSE`. Until then the server is held to the three-times anti-amplification limit for that address, so a forged source address cannot turn the server into a traffic cannon.
3. Once validated, both sides use the new path. Congestion control and round-trip estimates are reset for it, because the new network may be entirely different.

```mermaid title="Client migrates from Wi-Fi to cellular"
sequenceDiagram
    participant C as Client
    participant S as Server
    C->>S: STREAM data, from Wi-Fi IP, DCID=A
    Note over C: switches to cellular
    C->>S: STREAM data, from cellular IP, DCID=B
    S-->>C: PATH_CHALLENGE 8 random bytes
    C->>S: PATH_RESPONSE same bytes
    Note over C,S: path validated, transfer continues
```

Why switch to a *new* connection ID instead of keeping the old one? **Privacy.** If the same ID appeared on both networks, an observer watching both could link the user's Wi-Fi and cellular activity. Using a fresh ID that only the server can associate with the connection makes the two paths unlinkable to onlookers. For the same reason QUIC encrypts almost all of its header, including packet numbers.

### Limits and operational consequences

Only the **client** may migrate on its own initiative; a server cannot move to a new address mid-connection, though it can offer a `preferred_address` during the handshake that the client may switch to. Either side can disable active migration with a transport parameter, and some servers do so behind load balancers that cannot follow.

Migration only helps if the server-side infrastructure routes by connection ID. A classic layer-4 load balancer hashes the four-tuple; after migration, the hash changes and packets land on a backend that has never heard of the connection. Production QUIC deployments solve this by encoding routing information into the server-chosen connection ID (the IETF QUIC-LB work describes such schemes) so that any load balancer node can map an ID to the right backend. If you put a generic UDP load balancer in front of a QUIC server, migration and even NAT rebinding will break connections.

The practical benefit is largest for mobile clients: a video stream or large download keeps going through a network handover, and an API client avoids a reconnect storm when many devices change networks at once. Browsers and mobile HTTP libraries use NAT rebinding tolerance routinely; full handover support varies by client.

## Alt-Svc, HTTPS Records, ALPN & Fallback {#c4-h3-discovery-fallback}

HTTP/3 has a bootstrap problem: an `https://` URL says nothing about whether the server speaks QUIC, and QUIC runs on UDP, so the client cannot discover it during a TCP connection. Clients learn about HTTP/3 through **Alt-Svc** headers or **HTTPS DNS records**, confirm it with **ALPN** in the QUIC handshake, and must **fall back** to HTTP/2 or HTTP/1.1 over TCP whenever UDP does not get through.

### Alt-Svc

The original mechanism is the **Alternative Services** header (RFC 7838). A server reachable over TCP adds it to responses:

```http title="Response header"
Alt-Svc: h3=":443"; ma=86400
```

This says: the same origin is also available via the protocol `h3` on UDP port 443 of the same host, and you may remember this for `ma` (max-age) seconds — here a day; the default is 24 hours. The browser caches the advertisement and uses HTTP/3 for later connections to that origin. Alt-Svc can also name a different host or port, and `Alt-Svc: clear` withdraws earlier advertisements.

Its weakness is the first visit. The browser must first connect over TCP to see the header, so the first page load always uses HTTP/2 or HTTP/1.1. A stale cached advertisement — a server that stopped listening on UDP, or moved to another port — makes clients try a QUIC endpoint that no longer answers, which is why they must fall back quickly.

### HTTPS DNS records

**HTTPS records** (the SVCB/HTTPS resource record types, RFC 9460, 2023) move the advertisement into DNS ([[c4-svcb-https-records]] covers the record format). A zone can publish:

```text title="DNS zone entry"
shop.example.  300  IN  HTTPS  1  .  alpn="h3,h2"  ipv4hint=192.0.2.10
```

Before connecting at all, the client asks DNS for the HTTPS record alongside the A/AAAA records, learns that `h3` and `h2` are supported, and can attempt QUIC on the very first connection. The record can also carry address hints and keys for Encrypted Client Hello. Chrome, Firefox and Safari query HTTPS records, and major CDNs publish them automatically. Because DNS answers can be stale or spoofed, an HTTPS record is still only a *hint*; the TLS handshake authenticates the server.

### ALPN

Whatever the discovery mechanism, the protocol is confirmed in the handshake by **Application-Layer Protocol Negotiation**. In a QUIC connection the TLS ClientHello carries ALPN, and the token for HTTP/3 is `h3`. (Before RFC 9114, implementations used draft tokens such as `h3-29`; those are obsolete.) ALPN is mandatory in QUIC: if client and server share no application protocol, the handshake fails, so a QUIC endpoint never guesses what is being spoken.

### Fallback and racing

UDP on port 443 is blocked or rate-limited on a meaningful share of networks: corporate firewalls that allow only TCP 80/443, some public Wi-Fi, and middleboxes that treat high-volume UDP as an attack. Clients therefore never rely on HTTP/3 alone:

- Browsers **race** connections, in the spirit of Happy Eyeballs: they start the QUIC attempt and, if it has not succeeded within a short delay, start TCP in parallel and use whichever completes first.
- When QUIC fails on a network, browsers mark HTTP/3 as broken for that origin for a while and use TCP directly, so users do not pay the timeout repeatedly.
- Mid-connection, if QUIC stops working, the client retries requests over TCP.

For operators this means **HTTP/3 must be an addition, never a replacement**. Keep HTTP/2 and HTTP/1.1 on TCP 443, open UDP 443 in firewalls and security groups, set a modest `ma` while rolling out, and make sure the TCP and UDP endpoints serve the same certificate and content. Monitor the share of requests served over `h3` to spot networks or regions where UDP is filtered.

> [!WARNING] UDP blocked equals silent downgrade, not an error
> If your firewall drops UDP 443, browsers fall back to TCP and the site still works; you simply never get HTTP/3. The failure mode to fear is the opposite: a client library configured to use only HTTP/3 with no fallback, which fails outright on those networks.

```mermaid title="How a browser reaches HTTP/3"
flowchart TD
    A["Resolve shop.example"] --> B{"HTTPS record with alpn h3?"}
    B -- yes --> Q["Race QUIC to UDP 443 and TCP 443"]
    B -- no --> C{"Cached Alt-Svc h3?"}
    C -- yes --> Q
    C -- no --> T["TCP + TLS, ALPN h2 or http/1.1"]
    T --> D["Response may carry Alt-Svc: h3"]
    Q --> E{"QUIC handshake, ALPN h3 OK?"}
    E -- yes --> H["HTTP/3"]
    E -- no --> T
```

## How it works internally: a first visit, end to end

A user opens `https://shop.example/` for the first time on a phone:

1. DNS returns A/AAAA records and an HTTPS record listing `alpn="h3,h2"`.
2. The browser sends a 1,200-byte QUIC Initial packet to UDP 443 carrying a TLS ClientHello with ALPN `h3`, and starts a TCP connection shortly after as a fallback.
3. The server replies with its Initial and Handshake packets (ServerHello, certificate, Finished), within its three-times budget. The client completes the handshake; the TCP attempt is abandoned.
4. The client opens its control stream and QPACK streams, sends `SETTINGS` (including QPACK table capacity), and sends the page request on stream 0 — one round trip after starting.
5. Responses for CSS, scripts and images arrive on streams 4, 8, 12, …. A lost packet delays only the streams in it.
6. The phone switches from Wi-Fi to cellular. The client sends from the new address with a fresh connection ID, the server validates the path, and the downloads continue without a new handshake.
7. The next day, the browser resumes with 0-RTT, sending its `GET` in the first flight.

## In real systems

**Edge termination.** Most organisations get HTTP/3 by enabling it on a CDN or edge load balancer (Cloudflare, Fastly, Akamai, Google Cloud, AWS CloudFront), which then talks HTTP/1.1 or HTTP/2 to origins over the data-centre network, where loss is low and TCP's limits rarely matter. nginx (1.25 and later), Caddy, HAProxy and Envoy can terminate it directly.

**Java.** For years `java.net.http.HttpClient` supported only HTTP/1.1 and HTTP/2. JDK 26 added HTTP/3 support to it (JEP 517), opt-in through `HttpClient.Version.HTTP_3`; check the JDK's documentation for the discovery and fallback options it offers, which differ from browsers'. Netty has a separate QUIC/HTTP/3 codec, and Jetty 12 includes HTTP/3 support. Inside data centres, most Java services still use HTTP/2 or HTTP/1.1.

**Debugging.** `curl --http3 -v` (when built with HTTP/3 support) shows the QUIC handshake. Because QUIC encrypts its headers, packet captures are opaque without TLS keys; Wireshark can decrypt with an `SSLKEYLOGFILE`, and the **qlog** format lets QUIC libraries emit structured event logs viewable in tools such as qvis. Browser developer tools show the protocol per request (`h3`).

**Operations.** Check that firewalls, security groups and DDoS protection allow UDP 443; that the load balancer routes by connection ID or at least does not break NAT rebinding; that 0-RTT is limited to safe requests; and that CPU budgets account for QUIC's higher per-byte cost.

## Trade-offs and alternatives

HTTP/3's gains are largest on high-latency, lossy, or changing networks: mobile clients, users far from servers, video and large downloads. On a fast, clean desktop connection the difference from HTTP/2 is often small, and claims that HTTP/3 is "always faster" are not supported by measurements. Its costs are real: higher server CPU usage, UDP filtering on some networks, more complex load balancing, opaque traffic for network teams used to inspecting TCP, and a young ecosystem with fewer mature server implementations. The 0-RTT feature saves a round trip at the price of replay risk.

The alternatives are HTTP/2 over TCP with TLS 1.3 (a two-round-trip handshake, one with TLS session resumption plus TCP Fast Open where available, but TCP head-of-line blocking), and for long-lived bidirectional channels, WebSocket ([[c4-websocket]]) or WebTransport ([[c4-webtransport]]), the latter itself built on HTTP/3.

## Common mistakes

- **Shipping HTTP/3 without TCP fallback.** UDP is blocked on many networks. Always keep HTTP/2 and HTTP/1.1 on TCP 443.
- **Forgetting UDP in the firewall.** Opening only TCP 443 means clients silently never use HTTP/3, and the rollout looks like it "did nothing".
- **Allowing 0-RTT for unsafe requests.** Early data can be replayed. Accept it only for idempotent requests, and use `425 Too Early` for the rest.
- **Putting a four-tuple-hashing load balancer in front of QUIC.** NAT rebinding or migration sends packets to a backend without the connection. Route by connection ID.
- **Assuming QPACK is HPACK with a new name.** Separate encoder and decoder streams and the default table capacity of 0 mean poorly configured stacks get almost no dynamic compression.
- **Saying HTTP/3 has no head-of-line blocking at all.** Data *within* one stream is still delivered in order, and all streams share one congestion controller.
- **Long Alt-Svc lifetimes during rollout.** A week-long `ma` keeps clients trying a removed UDP endpoint; start short.

## Interview perspective

**"How does HTTP/3 differ from HTTP/2?"** Lead with the transport: QUIC over UDP instead of TCP, with TLS 1.3 integrated. Then the consequences: streams are a transport concept so loss affects one stream, setup is one round trip (0-RTT on resumption), connections survive address changes, and HPACK became QPACK.

**"Why build on UDP instead of fixing TCP?"** TCP is implemented in kernels and inspected by middleboxes; new TCP features take years to deploy and are often broken by devices that rewrite headers. UDP passes through, QUIC lives in user space, and encryption prevents middleboxes from depending on its internals.

**"When is 0-RTT safe?"** Only for requests that are harmless if repeated, because early data can be replayed. Mention `425 Too Early` and server-side policy.

**Follow-ups:** why QPACK needs separate streams (HPACK assumes in-order delivery); how migration is validated (`PATH_CHALLENGE`/`PATH_RESPONSE` plus the three-times amplification limit); how browsers discover h3 (Alt-Svc, HTTPS records) and what happens if UDP is blocked (racing and fallback).

## Practice

1. Count round trips before the first request byte for: HTTP/2 over TCP + TLS 1.3; HTTP/3 new connection; HTTP/3 with 0-RTT. Explain what each round trip is spent on.
2. Classify QUIC stream IDs 7, 10 and 16 using their low two bits. Which would carry an HTTP request?
3. Explain what happens to a QPACK-encoded request that references a dynamic entry whose insert instruction was lost, when `SETTINGS_QPACK_BLOCKED_STREAMS` is 0 and when it is 10.
4. A team enables HTTP/3 on their CDN, but analytics show 0% of requests use `h3` from their office network and 60% from mobile. Give two likely explanations.
5. Design the rollout plan for HTTP/3 on a service behind your own load balancers: discovery, ports, 0-RTT policy, load-balancer routing and monitoring.

## Quick revision {#quick-revision}

- HTTP/3 (RFC 9114) = HTTP over QUIC (RFC 9000/9001/9002) over UDP, usually port 443; QPACK in RFC 9204.
- QUIC integrates TLS 1.3: 1-RTT setup versus 2 RTTs for TCP + TLS 1.3; 0-RTT resumption is replayable, so allow only safe requests (`425 Too Early`).
- Anti-amplification: server sends ≤ 3× bytes received before address validation; client Initial packets padded to ≥ 1,200 bytes; Retry tokens under load.
- Packet numbers never reused (no retransmission ambiguity); `STREAM` frames carry stream ID + offset, so loss delays only affected streams. One congestion controller per connection.
- Stream ID low bits: 0x0 client bidi, 0x1 server bidi, 0x2 client uni, 0x3 server uni; requests use client bidi streams 0, 4, 8, ….
- Variable-length integers: top two bits give 1, 2, 4 or 8 bytes; max 2^62 − 1.
- HTTP/3 drops HTTP/2's `WINDOW_UPDATE`, `RST_STREAM`, `PING`; QUIC provides `MAX_DATA`, `MAX_STREAM_DATA`, `MAX_STREAMS`, `RESET_STREAM`, `STOP_SENDING`.
- QPACK: table updates on encoder stream, acks on decoder stream, Required Insert Count per header block; blocked streams and table capacity default to 0; 99-entry static table.
- Connection IDs replace the four-tuple; migration validated with `PATH_CHALLENGE`/`PATH_RESPONSE`; fresh IDs per path for privacy; only clients migrate; load balancers must route by connection ID.
- Discovery: `Alt-Svc: h3=":443"; ma=86400` (needs a TCP visit first) or HTTPS DNS record `alpn="h3,h2"` (RFC 9460); ALPN token `h3` confirms.
- Browsers race QUIC with TCP and remember failures; always keep a TCP fallback and open UDP 443.

## Key takeaways {#key-takeaways}

- HTTP/3 keeps HTTP semantics but runs on QUIC, which moves streams, flow control and cancellation into an encrypted, user-space transport over UDP.
- QUIC streams are delivered independently, so a lost packet delays only the streams it carried — the TCP head-of-line problem HTTP/2 could not fix.
- QPACK replaces HPACK because HPACK's in-band table updates assume in-order delivery; QPACK moves updates to dedicated streams and bounds blocking.
- Connection IDs let a connection survive IP and port changes, with path validation preventing abuse and fresh IDs protecting privacy.
- Clients find HTTP/3 through Alt-Svc or HTTPS records and confirm it with ALPN `h3`; because UDP is often blocked, HTTP/3 must always sit alongside a TCP fallback.
- The gains are biggest on lossy, high-latency or mobile networks, at the cost of CPU, operational complexity and 0-RTT replay risk.

```quiz
Q: Why does HTTP/3 avoid the head-of-line blocking that affects HTTP/2 under packet loss?
- [ ] UDP retransmits lost packets faster than TCP
- [x] QUIC tracks each stream's bytes by offset and delivers streams independently, so a loss delays only the streams in the lost packet
- [ ] HTTP/3 sends each request on a separate UDP connection
- [ ] QUIC uses forward error correction so packets are never lost
> UDP itself has no retransmission at all; QUIC adds reliability per stream. All streams share one connection and one congestion controller, but delivery order is enforced only within a stream, so other streams continue while the missing frame is resent.
```

```quiz
Q: Why can't HTTP/3 simply reuse HPACK?
- [ ] HPACK's static table lacks HTTP/3 pseudo-headers
- [ ] HPACK is incompatible with TLS 1.3
- [x] HPACK updates its dynamic table inside header blocks and assumes they arrive in order, which QUIC streams do not guarantee
- [ ] HPACK compression is too slow for UDP
> With independent streams, a later request could reference a table entry inserted by an earlier request that has not arrived. QPACK moves insertions to a dedicated encoder stream and lets the decoder bound how many streams may wait for them.
```

```quiz
Q: A phone switches from Wi-Fi to cellular mid-download over HTTP/3. What lets the connection continue?
- [ ] QUIC re-runs a 0-RTT handshake on the new network
- [ ] The server tracks the client by its TLS session ticket
- [x] Packets carry connection IDs, so the server recognises the connection from the new address and validates the path with PATH_CHALLENGE
- [ ] The cellular carrier's NAT preserves the old IP address
> QUIC routes by connection ID rather than the IP/port four-tuple. The server validates the new path before sending much data to it, and the client uses a fresh connection ID so observers cannot link the two networks. No new handshake is needed.
```

```quiz
Q: A company's firewall blocks UDP 443. What do users of a site with correctly configured HTTP/3 experience?
- [ ] The site fails to load until the firewall is changed
- [x] Browsers fall back to HTTP/2 or HTTP/1.1 over TCP and the site works normally, without HTTP/3
- [ ] Browsers tunnel QUIC packets inside TCP
- [ ] Only the first visit fails; Alt-Svc fixes later ones
> Browsers race QUIC against TCP and remember when QUIC fails, so blocked UDP causes a silent downgrade. That is why servers must keep TCP endpoints; a client configured for HTTP/3 only would fail outright.
```
