---
summary: Opening a TCP and TLS connection costs round trips, so HTTP clients keep connections open and reuse them. You will learn how HTTP/1.1 persistent connections work, how connection pools manage them, why pipelining failed, how message framing (Content-Length and chunked encoding) makes reuse possible, and how streaming and range requests deliver large bodies.
difficulty: intermediate
minutes: 55
objectives:
  - Explain why connection reuse lowers latency and server load, with the round-trip arithmetic
  - Configure a client connection pool and diagnose stale-connection and idle-timeout failures
  - Explain head-of-line blocking in HTTP/1.1 pipelining and how HTTP/2 and HTTP/3 address it
  - Trace how Content-Length and chunked transfer encoding mark the end of a message on a reused connection
  - Use Range requests and streaming responses for large or incremental bodies
---

## Introduction

Before an HTTPS request can be sent, a client must open a TCP connection (one round trip) and complete a TLS handshake (one more round trip with TLS 1.3, two with TLS 1.2). Between a user in Europe and a server in the US, a round trip can take 100 ms. A fresh connection therefore costs 200–300 ms *before the first byte of the request* is sent. If every request paid that price, a page with 60 resources, or a service making thousands of calls per second to another service, would spend most of its time shaking hands.

**Connection reuse** — also called **persistent connections** or **keep-alive** — removes that cost: after one request/response exchange finishes, the connection stays open and the next request goes over it immediately. HTTP/1.1 made this the default. It is one of the largest single performance factors in HTTP, and it is also behind a family of confusing production failures: connection-reset errors on idle connections, pools exhausted under load, and load balancers that silently close connections clients still think are open.

This lesson covers how reuse works and the machinery around it: **connection pools** that manage reusable connections, **pipelining** and why it failed, the **framing** rules (`Content-Length`, chunked encoding) without which reuse would be impossible, and **streaming and range requests** for large bodies.

## Before you start

- **HTTP messages** — start line, headers, empty line, body. See [[c4-http]] and [[c4-http-message]].
- **TCP** — the three-way handshake, and that TCP is a byte stream with no message boundaries. See [[c4-tcp]].
- **TLS** — that HTTPS adds a handshake on top of TCP. See [[c4-tls]].
- **Round-trip time (RTT)** — the time for a packet to reach the peer and a reply to return. See [[c4-latency-budget-rtt]].

## The intuition

Imagine phoning a shop to ask about ten products. You could dial, wait for the greeting, ask one question, hang up, and repeat ten times — or dial once and ask all ten questions in a row. The second is obviously faster, and that is keep-alive: the dialling and greeting (TCP and TLS handshakes) happen once.

Two refinements complete the picture. First, the shop will not hold the line forever: if you go silent for a while, it hangs up (an **idle timeout**), and if you start talking into a dead line you will not notice until no answer comes. Second, you still ask one question at a time on one line. To ask many at once you need several phone lines (a **pool** of connections) — or a smarter protocol that lets you interleave conversations on one line (HTTP/2 multiplexing). The phone analogy breaks down in one respect: on a real phone you hear the other side hang up, whereas a TCP peer that vanishes silently (a crashed host, or a firewall that drops idle state) gives no signal at all until you try to send.

## How persistent connections work

In **HTTP/1.0**, the server closed the connection after each response unless both sides opted in with the non-standard `Connection: keep-alive` header. **HTTP/1.1 reversed the default**: connections are persistent unless one side sends `Connection: close`. So in HTTP/1.1 you do not need a `Connection: keep-alive` header for reuse; it is redundant, though many clients still send it. An optional `Keep-Alive: timeout=5, max=100` response header can advertise the server's idle timeout and maximum requests per connection, but it is informational and HTTP/2 forbids it.

```mermaid title="Three requests: new connection each time vs one persistent connection"
sequenceDiagram
    participant C as Client
    participant S as Server
    Note over C,S: Without reuse - every request pays the handshakes
    C->>S: TCP + TLS handshakes (2 RTT)
    C->>S: GET /a
    S-->>C: 200 then close
    C->>S: TCP + TLS handshakes (2 RTT)
    C->>S: GET /b
    S-->>C: 200 then close
    Note over C,S: With keep-alive - handshakes once
    C->>S: TCP + TLS handshakes (2 RTT)
    C->>S: GET /a
    S-->>C: 200
    C->>S: GET /b
    S-->>C: 200
```

With a 100 ms RTT and TLS 1.3, three sequential requests without reuse take about 3 × (2 + 1) = 9 RTT = 900 ms; with reuse, 2 + 3 = 5 RTT = 500 ms. The saving grows with the number of requests. There is also a CPU saving: a full TLS handshake involves public-key cryptography, which is far more expensive than encrypting a few kilobytes of data on an existing connection. TLS session resumption reduces but does not remove that cost. And TCP's congestion window grows as a connection carries data, so a warm connection sends a large response faster than a cold one ([[c4-tcp]]).

### Who closes the connection

A persistent connection ends when either side decides to close it:

- **Idle timeout.** Servers close connections that have been idle for a configured time — nginx's `keepalive_timeout` defaults to 75 seconds, Apache's `KeepAliveTimeout` to 5 seconds, and Tomcat's `keepAliveTimeout` defaults to its `connectionTimeout` (20 seconds in the shipped `server.xml`). AWS Application Load Balancers default to a 60-second idle timeout.
- **Request limit.** Servers may cap requests per connection (nginx `keepalive_requests`, default 1000 since 1.19.10) to spread memory release and rebalancing.
- **Explicit close.** Either side sends `Connection: close` and closes after the current response.
- **Errors.** A malformed message leaves the byte stream in an unknown state, so the connection must be closed.

Because `Connection` is a **hop-by-hop** header, keep-alive is negotiated separately on every hop. A browser's connection to a CDN and the CDN's connections to your origin are independent, with different timeouts and different pools.

> [!WARNING] The stale-connection race
> A server closes an idle connection at the same moment the client picks it from its pool and sends a request. The client sees a connection reset or an unexpected end of stream. Clients mitigate this by retrying idempotent requests on a fresh connection, and by setting their own idle timeout *shorter* than the server's or load balancer's, so the client always closes first.

## Connection Pooling {#c4-connection-pooling}

A **connection pool** is a client-side cache of open connections, keyed by destination (scheme, host and port, plus proxy and TLS settings), that hands an idle connection to the next request and takes it back when the response has been fully read. Pooling is what makes keep-alive useful in application code: without a pool, each request would have nowhere to find the connection the previous request left open.

### What a pool does

When code sends a request, the pool looks for an idle connection to that destination. If one exists, it is leased; if not, and the pool is below its limit, a new connection is opened; if the pool is full, the request **waits** for a connection to be returned, up to a configured timeout. When the response body has been completely consumed, the connection returns to the pool. If the body is not consumed or the stream is not closed, the connection is never returned — a **connection leak** that eventually leaves every request waiting.

The settings that matter in every pooling client:

| Setting | What it controls | Typical consequence when wrong |
|---|---|---|
| Max connections per route | Parallel connections to one host | Too low: requests queue; too high: overloads the server |
| Max connections total | Across all hosts | Hidden bottleneck in services calling many hosts |
| Connection acquire timeout | How long a request waits for a free connection | Missing: requests hang when the pool is exhausted |
| Idle timeout / eviction | How long an unused connection stays | Longer than the server's: stale-connection resets |
| Max lifetime / TTL | How long any connection may live | Without it: DNS changes and new load balancer nodes are ignored |

### In Java

The JDK's `java.net.http.HttpClient` (Java 11+) keeps an internal pool, so the main rule is to **create one client and share it** rather than creating one per request — a new client means a new pool and fresh handshakes every time. Its HTTP/1.1 idle timeout is controlled by the system property `jdk.httpclient.keepalive.timeout` (in seconds; the default has changed between releases, so check the `java.net.http` module documentation for your JDK), and `jdk.httpclient.connectionPoolSize` caps idle connections kept (0, the default, means no limit). It does not expose a per-host maximum, so concurrency is limited by your own code or a semaphore. Apache HttpClient 5 (`PoolingHttpClientConnectionManager` with `setMaxTotal` and `setDefaultMaxPerRoute`) and OkHttp (`ConnectionPool`, default 5 idle connections for 5 minutes) give finer control. Configuration details are in [[c4-httpclient-pooling]] and [[c4-java-httpclient]].

### Sizing

A useful estimate comes from **Little's Law**: connections in use ≈ request rate × average request duration. A service sending 500 requests per second to a dependency that responds in 40 ms needs about 500 × 0.04 = 20 connections busy on average; a pool of 30–40 per route leaves headroom for bursts and latency spikes. Doubling latency doubles the connections needed, which is why a slow dependency exhausts pools. Set the acquire timeout so requests fail fast instead of piling up, and see [[c4-connection-budget]] for budgeting across many instances.

Browsers pool too. For HTTP/1.1 they open at most about six connections per host. Old sites used **domain sharding** (`img1.example.com`, `img2.example.com`) to get more parallelism; with HTTP/2, where one connection carries many requests at once, sharding is counterproductive.

> [!TIP] Pools in front of databases
> The same idea applies to database connections (HikariCP in Spring Boot) and Redis clients. Connection pooling is a general pattern for any resource that is expensive to open and cheap to reuse.

## HTTP/1.1 Pipelining & Head-of-Line Blocking {#c4-http1-pipelining}

With plain keep-alive, a client on one connection sends a request, waits for the complete response, and only then sends the next. Each request therefore costs at least one round trip even on a warm connection. **Pipelining**, defined in HTTP/1.1, lets a client send several requests back to back on one connection without waiting, so that the responses can flow back without a round trip between each.

The catch is that HTTP/1.1 responses carry no identifier saying which request they answer. The only way to match them up is **order**: the server must send responses in exactly the order the requests arrived. That rule creates **head-of-line (HOL) blocking**: if the first request is slow — a database query taking two seconds — the responses to the second and third requests must wait behind it, even if they were ready in a millisecond.

| Time | Client sends | Server state | Client receives |
|---|---|---|---|
| 0 ms | `GET /report` (slow), `GET /a.css`, `GET /b.js` | Starts all three | — |
| 5 ms | — | `/a.css` and `/b.js` ready, must wait | — |
| 2000 ms | — | `/report` finished | `/report`, then `/a.css`, then `/b.js` |

Pipelining also had practical problems. Only safe, idempotent requests could reasonably be pipelined, since a dropped connection made it unclear which non-idempotent requests had run. Many proxies and servers mishandled it, mixing up responses. As a result, browsers shipped it disabled or removed it entirely, and it was effectively unused on the open web. Its main legacy is the vocabulary it gave the industry.

Browsers worked around HOL blocking with multiple connections per host instead: six slow-first-request lines instead of one. That spends more handshakes and memory and still blocks within each connection.

### How later versions fix it

**HTTP/2** splits each message into frames tagged with a **stream id**, so responses can be interleaved and returned in any order on a single connection ([[c4-http2-multiplexing]]). That removes HOL blocking at the HTTP layer. It does not remove it at the **TCP** layer: TCP delivers bytes strictly in order, so a single lost packet holds up every stream on the connection until it is retransmitted. On lossy networks, HTTP/2 over one TCP connection can do worse than HTTP/1.1 over six.

**HTTP/3** runs over QUIC, which implements streams in the transport itself on top of UDP. A lost packet delays only the streams whose data it carried ([[c4-quic-streams]], [[c4-http3]]).

| Version | Concurrent requests per connection | HOL blocking |
|---|---|---|
| HTTP/1.1 (keep-alive) | One at a time | Within each connection (sequential by design) |
| HTTP/1.1 (pipelining) | Many sent, responses in order | Yes, at the HTTP layer |
| HTTP/2 | Many, interleaved | Not at HTTP layer; yes at TCP layer on packet loss |
| HTTP/3 | Many, independent streams | Largely removed (per-stream loss recovery) |

## Content-Length, Chunked Transfer & Trailers {#c4-content-length-chunked}

On a persistent connection, many messages travel over the same TCP byte stream one after another. The receiver needs to know exactly where one message's body ends, or it will treat the start of the next response as part of the current body, or wait forever for bytes that are not coming. Deciding the length of a message body is called **framing**, and HTTP/1.1 provides two mechanisms.

### Content-Length

When the sender knows the body size in advance, it sends `Content-Length: <bytes>`. The receiver reads the headers, then reads exactly that many bytes, and knows the next byte begins a new message. The count is in **bytes**, not characters: `"é"` is one character but two UTF-8 bytes. A wrong value is catastrophic for the connection: too small, and the leftover bytes are parsed as the start of the next response; too large, and the receiver blocks waiting.

### Chunked transfer encoding

Sometimes the length is unknown when sending begins: a response generated row by row from a database, a proxied stream, or compressed output. The sender then uses `Transfer-Encoding: chunked` and sends the body as a series of **chunks**, each prefixed by its size in **hexadecimal** followed by CRLF, then the data and another CRLF. A chunk of size `0` marks the end:

```http title="A chunked response on the wire"
HTTP/1.1 200 OK
Content-Type: text/plain
Transfer-Encoding: chunked

9
part one;
8
part two
0

```

The receiver reads a size line, reads that many bytes, skips the CRLF, and repeats until the zero-size chunk. The sender can flush each chunk as soon as it is produced, so the client starts receiving data before the server has finished.

### Trailers

After the zero-size chunk, the sender may include **trailer fields** — headers that come *after* the body, for metadata computed while sending, such as a checksum or a final status. A sender should list them in advance with a `Trailer` header. Browsers largely ignore HTTP/1.1 trailers; the most important real-world user is **gRPC**, which sends its `grpc-status` in HTTP/2 trailers after streaming the response ([[c4-grpc]]).

### The rules that keep framing safe

RFC 9112 sets a precedence order. `Transfer-Encoding` wins over `Content-Length`, and a message containing both is suspicious: a server may reject it, and a proxy must not forward both. If a response has neither and is not one of the bodyless kinds (`HEAD`, `204`, `304`), its body ends when the server **closes the connection** — which works, but kills reuse. Requests have no such fallback: a request body needs `Content-Length` or chunked encoding.

These rules exist because disagreement is dangerous. If a front-end proxy uses `Content-Length` and a back-end server uses `Transfer-Encoding` for the same message, an attacker can smuggle a second, hidden request inside the first's body — **HTTP request smuggling**. Modern servers reject ambiguous messages for this reason.

HTTP/2 and HTTP/3 do not use chunked encoding at all; it is forbidden there. Their frames already carry lengths and an end-of-stream flag, so a `Content-Length` header is optional and only a cross-check.

## Worked example: framing on a reused connection

The program below starts the JDK's built-in HTTP server with two handlers — one that knows its body length and one that streams — and then talks to it over a **single raw socket**, writing HTTP/1.1 by hand. To read two responses from one byte stream, the client must use the framing headers exactly as described above.

```java title="KeepAliveDemo.java"
import com.sun.net.httpserver.HttpServer;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;

public class KeepAliveDemo {
    public static void main(String[] args) throws Exception {
        Set<String> clientSockets = new HashSet<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/fixed", ex -> {
            clientSockets.add(ex.getRemoteAddress().toString());
            byte[] body = "hello".getBytes(StandardCharsets.US_ASCII);
            ex.sendResponseHeaders(200, body.length);   // length known: Content-Length
            ex.getResponseBody().write(body);
            ex.close();
        });
        server.createContext("/stream", ex -> {
            clientSockets.add(ex.getRemoteAddress().toString());
            ex.sendResponseHeaders(200, 0);             // 0 = length unknown: chunked
            OutputStream out = ex.getResponseBody();
            out.write("part one;".getBytes(StandardCharsets.US_ASCII));
            out.flush();
            out.write("part two".getBytes(StandardCharsets.US_ASCII));
            ex.close();
        });
        server.start();
        int port = server.getAddress().getPort();

        try (Socket socket = new Socket("127.0.0.1", port)) {
            OutputStream out = socket.getOutputStream();
            BufferedReader in = new BufferedReader(
                    new InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII));
            for (String path : new String[] {"/fixed", "/stream"}) {
                String request = "GET " + path + " HTTP/1.1\r\nHost: localhost\r\n\r\n";
                out.write(request.getBytes(StandardCharsets.US_ASCII));
                out.flush();
                System.out.println("--- response to " + path);
                printResponse(in);
            }
        }
        System.out.println("distinct client connections seen by server: "
                + clientSockets.size());
        server.stop(0);
    }

    // Reads exactly one response, using the framing headers to find where it ends.
    static void printResponse(BufferedReader in) throws Exception {
        System.out.println(in.readLine());                       // status line
        int length = -1;
        boolean chunked = false;
        String line;
        while (!(line = in.readLine()).isEmpty()) {
            String lower = line.toLowerCase();
            if (lower.startsWith("content-length:")) {
                length = Integer.parseInt(line.substring(15).trim());
                System.out.println(line);
            } else if (lower.startsWith("transfer-encoding:")) {
                chunked = true;
                System.out.println(line);
            }
        }
        if (!chunked) {
            char[] body = new char[length];
            int read = 0;
            while (read < length) read += in.read(body, read, length - read);
            System.out.println("body: " + new String(body));
            return;
        }
        while (true) {
            int size = Integer.parseInt(in.readLine().trim(), 16);
            if (size == 0) { in.readLine(); break; }              // last chunk + final CRLF
            char[] chunk = new char[size];
            int read = 0;
            while (read < size) read += in.read(chunk, read, size - read);
            in.readLine();                                         // CRLF after the data
            System.out.println("chunk of " + size + " bytes: " + new String(chunk));
        }
    }
}
```

```output
--- response to /fixed
HTTP/1.1 200 OK
Content-length: 5
body: hello
--- response to /stream
HTTP/1.1 200 OK
Transfer-encoding: chunked
chunk of 9 bytes: part one;
chunk of 8 bytes: part two
distinct client connections seen by server: 1
```

Step by step: the client writes the first request with no `Connection` header, so HTTP/1.1's persistent default applies. The `/fixed` handler passes the body length to `sendResponseHeaders`, and the server emits `Content-length: 5` (the JDK writes header names in this capitalisation; names are case-insensitive). The client reads exactly five bytes and stops — it must not read further, because the next bytes on the socket belong to the next response. It then writes the second request *on the same socket*. The `/stream` handler passes `0`, which in this API means "length unknown", so the server switches to chunked encoding; the explicit `flush()` ends the first chunk. The client parses hexadecimal sizes until the zero chunk. Finally, the server recorded the client's address and port for each request; a single entry confirms both requests used one connection.

Two caveats. The chunk boundaries depend on when the server flushes its buffer, so another server could split the same body differently; the bytes delivered are the same. And this hand-written client handles only the cases it needs — it ignores trailers and would break on a response without either header. It was compiled with `--release 21` and run on a desktop JDK; it opens local sockets, which an in-browser Java runner may not allow.

## Streaming & Range Requests {#c4-streaming-range}

Not every body should be produced or consumed in one piece. A 4 GB video, a CSV export of ten million rows, or a live log tail would exhaust memory or keep the user waiting if handled as a single buffered response. HTTP supports two complementary techniques: **streaming**, where the body is produced and consumed incrementally, and **range requests**, where the client asks for only part of a resource.

### Streaming responses

**Streaming** means the server starts sending before the whole body exists, and the client processes data as it arrives. In HTTP/1.1 this uses chunked encoding when the length is unknown; in HTTP/2 and HTTP/3 it is native — DATA frames flow until the end-of-stream flag. The benefits are a much lower time to first byte and constant memory on both sides: a server can read database rows with a cursor and write each as a line of JSON without ever holding the full result.

Common streamed formats are **newline-delimited JSON** (one JSON object per line, often `application/x-ndjson`) and **Server-Sent Events** (`text/event-stream`), a simple browser-supported format for a one-way stream of events over a long-lived response ([[c4-realtime-protocols]]). In Spring MVC, `StreamingResponseBody` writes directly to the output stream, and `SseEmitter` produces SSE.

Streaming has operational consequences. A proxy that **buffers** responses defeats it: nginx buffers proxied responses by default, so streams need `proxy_buffering off` or the response header `X-Accel-Buffering: no` ([[c4-proxy-buffering-timeouts]]). Long streams also collide with idle and read timeouts on load balancers, so SSE servers send periodic comment lines as heartbeats. And once the status line and headers are sent, the status cannot change: an error halfway through a `200` stream can only be signalled by closing the connection abruptly or by an error record in the format itself.

### Range requests

A **range request** asks for a byte range of a resource instead of the whole thing. The server advertises support with `Accept-Ranges: bytes`. The client sends a `Range` header, and the server answers **`206 Partial Content`** with a `Content-Range` header saying which bytes are included and the total size:

```http title="Request bytes 1000-1999 of a 50,000-byte file"
GET /videos/intro.mp4 HTTP/1.1
Host: media.example.com
Range: bytes=1000-1999

HTTP/1.1 206 Partial Content
Content-Type: video/mp4
Content-Range: bytes 1000-1999/50000
Content-Length: 1000
```

Ranges are inclusive at both ends, so `bytes=1000-1999` is 1,000 bytes. `bytes=1000-` means "from 1000 to the end", and `bytes=-500` means "the last 500 bytes". A range entirely beyond the end gets **`416 Range Not Satisfiable`** with `Content-Range: bytes */50000`. A server may also ignore `Range` and return a normal `200` with the full body — clients must handle that. Asking for several ranges at once produces a `multipart/byteranges` response, which is rarely used.

Range requests power three everyday features:

- **Resuming downloads.** After a dropped connection at byte 3,000,000, the client asks for `bytes=3000000-`. To avoid stitching together pieces of two different versions of a file, it adds `If-Range` with the ETag it saw earlier: if the file changed, the server sends the whole new file with `200` instead of a partial one ([[c4-etag-last-modified]]).
- **Media seeking.** Video players fetch the ranges they need when the user jumps ahead, rather than downloading from the start.
- **Parallel downloads.** Download managers and object-store clients (the AWS S3 SDK, for example) fetch several ranges concurrently on separate connections and assemble them.

Ranges work only on representations whose bytes are stable. They do not combine well with on-the-fly compression, because the byte offsets would refer to compressed output that may differ between responses.

## In real systems

**Service-to-service calls.** Most latency problems between microservices that "only happen sometimes" trace back to pool configuration: a client idle timeout longer than the load balancer's (connection resets), a missing acquire timeout (threads stuck waiting), or a single shared pool exhausted by a slow dependency. Spring's `RestClient` and `WebClient` sit on top of pooling clients (JDK `HttpClient`, Apache HttpClient, or Reactor Netty), so the settings live there ([[c6-restclient]]).

**Load balancers and proxies.** An Application Load Balancer keeps separate pools of connections to its targets. nginx needs `keepalive` in its `upstream` block plus `proxy_http_version 1.1` and an empty `Connection` header to reuse connections to the backend — without them it opens a new backend connection per request ([[c4-reverse-proxies]]).

**Graceful shutdown.** A server being deployed should stop accepting new requests and close idle keep-alive connections (HTTP/1.1 `Connection: close` on the next response, HTTP/2 `GOAWAY`) so clients move to other instances ([[c4-health-readiness-draining]]).

**Object storage and CDNs.** Range requests are how CDNs serve video and how S3 clients do multipart downloads; CDNs often cache large files in range-sized pieces.

## Trade-offs and alternatives

Keep-alive is nearly always right for HTTP/1.1 and later. Its cost is server resources: every open connection holds a socket, a file descriptor, some memory, and in thread-per-connection servers possibly a thread. Thousands of idle connections from clients that rarely send anything can exhaust file descriptors, which is why servers use idle timeouts and event-driven designs (nginx, Netty) that hold idle connections cheaply.

| Situation | Approach |
|---|---|
| Frequent calls to the same host | Shared client with a pooled, persistent connection |
| Many parallel requests to one host | HTTP/2 multiplexing instead of a large HTTP/1.1 pool |
| Lossy mobile networks | HTTP/3 to avoid TCP head-of-line blocking |
| Server must push events continuously | SSE or WebSockets rather than repeated polling ([[c4-long-polling]]) |
| One-off large transfer | Streaming body; ranges if it may need resuming |

## Common mistakes

- **Creating a new HTTP client per request.** Each client has its own pool, so every request pays TCP and TLS handshakes. Create one client per application (or per configuration) and reuse it.
- **Not consuming or closing response bodies.** The connection never returns to the pool. With Apache HttpClient or OkHttp, always close the response (try-with-resources); with the JDK client, use a body handler that reads or discards the body.
- **Client idle timeout longer than the server's.** The client reuses connections the server or load balancer already closed and gets intermittent resets. Keep the client's idle timeout shorter, and retry idempotent requests once on a fresh connection.
- **No max connection lifetime.** Long-lived connections keep talking to old IP addresses after a DNS change or to a drained instance. Set a TTL so connections rotate.
- **Wrong `Content-Length`.** Counting characters instead of bytes, or setting the length before compression, corrupts the stream. Let the framework compute it.
- **Load-testing without keep-alive.** A test tool opening a new connection per request measures handshakes, not your application; production clients reuse connections.
- **Buffering a stream.** A proxy or a framework setting that buffers turns a streaming response into one large delayed response.

## Interview perspective

**"Why does keep-alive improve performance?"** It avoids repeating the TCP and TLS handshakes (one to three round trips each time), saves TLS CPU, and keeps a warm congestion window. Strong answers quantify with RTT arithmetic.

**"What is head-of-line blocking?"** A slow item at the front holds up those behind it. In HTTP/1.1 pipelining, responses must be in request order; HTTP/2 removes it at the HTTP layer with stream ids but not at the TCP layer; HTTP/3 over QUIC removes it per stream.

**"How does the client know where a response ends?"** `Content-Length`, or chunked encoding with a zero-size final chunk, or (responses only) connection close. Follow-up: what if both headers are present? `Transfer-Encoding` takes precedence and the message is suspect because of request smuggling.

**"We see occasional 'connection reset' errors calling another service. Why?"** Most likely stale pooled connections closed by the server or a load balancer during idle; compare idle timeouts, shorten the client's, enable stale-connection checks or retries for idempotent calls.

**"How would you size a connection pool?"** Little's Law — throughput × latency — plus headroom, an acquire timeout, and attention to the server-side limit multiplied by the number of client instances.

## Practice

1. With a 120 ms RTT and TLS 1.2 (two round trips), compute the time for five sequential `GET` requests with and without connection reuse, ignoring server time.
2. A service makes 800 requests per second to a dependency with 25 ms median and 200 ms p99 latency. Estimate the pool size, and explain what happens when the dependency's latency rises to 500 ms.
3. Write out, byte by byte, a chunked encoding of the body `Hello, HTTP world` split into chunks of 5 bytes. What is the hexadecimal size of each chunk?
4. A client requests `Range: bytes=-100` of a 1,000-byte file. Write the status line and `Content-Range` of the response.
5. Modify `KeepAliveDemo` so the first request includes `Connection: close`. What happens when the client sends the second request on the same socket?

```quiz
Q: In HTTP/1.1, what must a client send to get a persistent connection?
- [ ] `Connection: keep-alive`
- [ ] `Keep-Alive: timeout=60`
- [x] Nothing; connections are persistent by default unless either side sends `Connection: close`
- [ ] `Upgrade: keep-alive`
> HTTP/1.0 needed an explicit `Connection: keep-alive`. HTTP/1.1 made persistence the default, so the header is redundant. `Keep-Alive` only advertises parameters, and `Upgrade` switches protocols.
```

```quiz
Q: Why did HTTP/1.1 pipelining suffer from head-of-line blocking?
- [ ] TCP can only carry one request at a time
- [x] Responses carry no request identifier, so they must be returned in request order and a slow first response delays the rest
- [ ] Pipelining required a new TLS handshake per request
- [ ] Servers must process pipelined requests one at a time
> Servers may process pipelined requests in parallel, but they must send responses in order because HTTP/1.1 has no way to label which response answers which request. HTTP/2 adds stream ids for that purpose.
```

```quiz
Q: A response contains both `Content-Length: 10` and `Transfer-Encoding: chunked`. What do the HTTP/1.1 rules say?
- [ ] `Content-Length` wins because it is more precise
- [x] `Transfer-Encoding` takes precedence, and the message is suspicious enough that a recipient may reject it
- [ ] The receiver should read 10 bytes and then parse chunks
- [ ] Both are ignored and the body ends when the connection closes
> RFC 9112 gives `Transfer-Encoding` precedence and warns that the combination may indicate request smuggling, so servers may reject it and proxies must not forward both.
```

```quiz
Q: A download resumes with `Range: bytes=5000-` and `If-Range: "v7"`, but the file has changed and its ETag is now `"v8"`. What should the server send?
- [ ] `206 Partial Content` from byte 5000 of the new file
- [ ] `416 Range Not Satisfiable`
- [x] `200 OK` with the complete new file
- [ ] `304 Not Modified`
> `If-Range` says "send the range only if the representation is still this version; otherwise send all of it". This prevents stitching the start of the old file to the end of the new one.
```

## Quick revision {#quick-revision}

- Fresh HTTPS connection = TCP (1 RTT) + TLS (1 RTT in 1.3, 2 in 1.2) before the request; reuse skips this.
- HTTP/1.1 connections persist by default; `Connection: close` ends them; `Connection` is hop-by-hop.
- Connections end on idle timeout, request limit, explicit close or error. Client idle timeout should be shorter than server/LB timeout.
- Pool: per-destination cache of connections; key settings are max per route, max total, acquire timeout, idle eviction, max lifetime.
- Little's Law: busy connections ≈ request rate × latency. Share one client; always consume or close bodies.
- Browsers: about 6 HTTP/1.1 connections per host; domain sharding is obsolete with HTTP/2.
- Pipelining: requests sent back to back, responses must be in order, so HOL blocking; effectively unused.
- HTTP/2: stream multiplexing removes HTTP-layer HOL, TCP-layer HOL remains; HTTP/3 (QUIC) fixes per stream.
- Framing: `Content-Length` in bytes, or `Transfer-Encoding: chunked` (hex size, data, `0` terminator, optional trailers); both present is suspicious (smuggling).
- No chunked encoding in HTTP/2 or HTTP/3; frames carry length and end-of-stream.
- Streaming: chunked or HTTP/2 DATA frames, NDJSON, SSE; watch proxy buffering and timeouts.
- Ranges: `Accept-Ranges: bytes`, `Range: bytes=a-b` (inclusive), `206` + `Content-Range`, `416` if unsatisfiable, `If-Range` for safe resume.

## Key takeaways {#key-takeaways}

- Reusing connections removes handshake round trips and TLS CPU, which is why HTTP/1.1 made it the default.
- Connection pools make reuse practical; most production pool bugs are timeouts that disagree between client and server or bodies that are never released.
- Reuse is only possible because every message is framed, by `Content-Length` or chunked encoding, and a framing error corrupts the whole connection.
- Head-of-line blocking killed pipelining; HTTP/2 fixes it at the HTTP layer and HTTP/3 at the transport layer.
- Streaming lowers time to first byte and memory use, and range requests let clients resume, seek and parallelise large downloads.
