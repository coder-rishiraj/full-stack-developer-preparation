---
summary: The transport layer turns "deliver this packet to that machine" into "deliver these bytes to that program". You will learn how ports and sockets identify conversations, how TCP and UDP differ, how a server and client set up a connection, why TCP has no message boundaries, and where SCTP and QUIC fit.
difficulty: intermediate
minutes: 60
objectives:
  - Explain how ports and the five-tuple let one machine hold thousands of independent conversations
  - Compare TCP and UDP and choose between them for a given workload
  - Trace the bind, listen, accept and connect calls and map them to Java's socket classes
  - Design a framing scheme that recovers message boundaries from a TCP byte stream
  - Describe what SCTP and QUIC add over TCP and why QUIC is built on UDP
---

## Introduction

The Internet Protocol (IP) has one job: carry a packet from one machine's address to another's. It makes no promise that the packet arrives, that packets arrive in the order they were sent, or that they arrive only once. It also has no idea which *program* on the destination machine the packet is for. A laptop may be running a browser with forty tabs, a chat client, a database driver and a music stream at the same time, all sharing one IP address.

The **transport layer** sits directly above IP and solves both problems. First, it adds **ports**, small numbers that say which program on a machine a packet belongs to, so many conversations can share one address. Second, depending on the protocol you pick, it can add guarantees IP lacks: reliable delivery, ordering, flow control and congestion control.

Two transport protocols carry almost all traffic. The **Transmission Control Protocol (TCP)** gives an application a reliable, ordered stream of bytes between two programs. The **User Datagram Protocol (UDP)** gives it almost nothing beyond ports and a checksum: you send individual messages, and each one either arrives intact or not at all. Every HTTP/1.1 and HTTP/2 request, every database connection and every SSH session runs over TCP. DNS lookups, video calls, online games and HTTP/3 run over UDP.

As a backend engineer you meet this layer constantly, even if you never open a raw socket. A connection pool is a pool of TCP connections. A "connection refused" error is a TCP reset. A load balancer that works "at layer 4" routes by transport-layer fields. The rules in this lesson explain those behaviours. The next lesson, [[c4-tcp]], goes inside TCP itself: the handshake, retransmission, windows and congestion control.

## Before you start

- [[c4-tcpip-model]] — the layer stack (link, internet, transport, application); you need to know that transport sits on top of IP.
- [[c4-ip-addressing]] — what an IP address is; ports only make sense once addresses do.
- [[c4-encapsulation]] — how each layer wraps the one above in its own header.
- Basic Java I/O and threads — the examples use `InputStream`, `OutputStream` and one background thread. See [[c3-thread-lifecycle]] if threads are new.

## The intuition

Picture a large office building. The street address gets a letter to the building; that is IP. Inside, the letter needs an apartment or desk number; that is the port. The mailroom reads the desk number and delivers the letter to the right person; that is the operating system's transport layer handing data to the right program.

Now picture two delivery services. One is a **courier with a phone line**: before sending anything, it calls the recipient to confirm they are there, numbers every page, waits for a signature on each batch, resends anything unsigned, and hands the recipient the pages in order as one continuous document. That is TCP. The other is **postcards**: you write one, drop it in the box and walk away. Most arrive. Some arrive out of order. A few vanish. But each postcard arrives whole and separately, never glued to the next one. That is UDP.

The analogy stops working in one important place: the TCP "document" has no page breaks. If you send three short messages, the recipient sees one long run of bytes and may read it in one piece or in ten. That surprise is the subject of [[c4-stream-vs-message]].

## Ports, Sockets & the Five-Tuple {#c4-ports-sockets}

A **port** is a 16-bit number, so it ranges from 0 to 65535, carried in every TCP and UDP header. It identifies an endpoint *within* one machine. When a packet arrives, the operating system looks at its destination port to decide which program gets the data. Ports are a transport-layer idea: IP itself has no port field, which is why tools describe a service as "address plus port", such as `10.0.0.5:5432`.

Port numbers are divided by convention into three ranges, managed by the Internet Assigned Numbers Authority (IANA):

| Range | Name | Typical use |
|---|---|---|
| 0–1023 | Well-known (system) ports | Standard services: 22 SSH, 53 DNS, 80 HTTP, 443 HTTPS |
| 1024–49151 | Registered ports | Common server software: 3306 MySQL, 5432 PostgreSQL, 6379 Redis, 8080 alternate HTTP |
| 49152–65535 | Dynamic / ephemeral ports | Assigned automatically to the client side of connections |

The ranges are conventions, not enforcement, with one exception: on Linux and macOS, binding a port below 1024 normally requires elevated privilege. Linux also picks its **ephemeral** ports from its own configurable range, `net.ipv4.ip_local_port_range`, which defaults to 32768–60999 rather than IANA's range. TCP and UDP have separate port spaces: a DNS server can use UDP port 53 and TCP port 53 at the same time, and they are different endpoints.

A **socket** is the operating system object a program uses to send and receive through the transport layer. When a program asks for a socket, the kernel returns a handle (a file descriptor on Unix); the program then reads from and writes to it like a file. The word is also used for the address-plus-port pair itself, as in "the server's socket is `10.0.0.5:443`". In Java, `Socket`, `ServerSocket` and `DatagramSocket` wrap these kernel objects.

### The five-tuple

A server listening on port 443 can have ten thousand clients connected at once, all talking to the same address and port. How does the kernel know which connection an incoming TCP segment belongs to? It uses the **five-tuple**:

1. Protocol (TCP or UDP)
2. Source IP address
3. Source port
4. Destination IP address
5. Destination port

A TCP connection is identified by the whole tuple, not by the server's port alone. Two browser tabs on the same laptop connecting to the same web server differ in their source port:

| Connection | Protocol | Source | Destination |
|---|---|---|---|
| Tab 1 | TCP | `192.168.1.20:51514` | `93.184.216.34:443` |
| Tab 2 | TCP | `192.168.1.20:51515` | `93.184.216.34:443` |
| Other laptop | TCP | `192.168.1.31:51514` | `93.184.216.34:443` |

The third row reuses source port 51514, which is fine because the source address differs. Each row is a separate connection with its own state, buffers and sequence numbers. This is also why a server does not "run out of ports" by accepting many clients: every accepted connection shares the server's one listening port. The finite resource is on the *client* side. A single client address talking to a single server address and port has at most about 28,000 ephemeral ports on default Linux, which matters when a proxy opens many short-lived connections to one backend. [[c4-time-wait]] explains how that pool runs dry.

For UDP there is no connection, so the five-tuple simply describes each datagram. Load balancers and firewalls still track UDP "flows" by five-tuple with a timeout, which is how a NAT router knows where to send the reply to your DNS query.

### Seeing it in Java

This program starts a server on port `0`, which asks the operating system for any free port, then connects to it. It shows that the accepted socket keeps the server's port while the client receives a different, ephemeral one.

```java title="EchoDemo.java"
import java.io.*;
import java.net.*;

public class EchoDemo {
    public static void main(String[] args) throws Exception {
        // Port 0 asks the OS for any free port, so the demo never collides.
        try (ServerSocket server = new ServerSocket(0, 50, InetAddress.getLoopbackAddress())) {
            int port = server.getLocalPort();
            Thread t = Thread.ofPlatform().start(() -> {
                try (Socket conn = server.accept();
                     var in = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                     var out = new PrintWriter(conn.getOutputStream(), true)) {
                    // The accepted socket shares the listening port.
                    out.println("echo: " + in.readLine() + " (server port reused: "
                        + (conn.getLocalPort() == port) + ")");
                } catch (IOException e) { throw new UncheckedIOException(e); }
            });
            try (Socket client = new Socket(InetAddress.getLoopbackAddress(), port);
                 var out = new PrintWriter(client.getOutputStream(), true);
                 var in = new BufferedReader(new InputStreamReader(client.getInputStream()))) {
                System.out.println("client port differs from server port: "
                    + (client.getLocalPort() != port));
                out.println("hello");
                System.out.println("client got: " + in.readLine());
            }
            t.join();
        }
    }
}
```

```output
client port differs from server port: true
client got: echo: hello (server port reused: true)
```

The actual port numbers change on every run, which is why the program prints comparisons rather than numbers. Only the main thread prints, so the output order is fixed. If you run `ss -tn` (Linux) or `lsof -i` (macOS) while such a program is connected, you see two rows for one connection, one from each end, each with the four address fields reversed. See [[c4-ss-lsof]].

## TCP vs UDP {#c4-tcp-vs-udp}

TCP and UDP are the two general-purpose transport protocols. Both add ports and a checksum on top of IP. Everything else is where they differ, and the difference is a deliberate trade: TCP spends extra round trips, header bytes and kernel state to give the application strong guarantees; UDP spends nothing and promises nothing.

**TCP** is connection-oriented. Before any data flows, the two sides perform a three-way handshake that agrees on starting sequence numbers ([[c4-tcp-handshake]]). After that, TCP gives the application a **reliable, ordered byte stream**: every byte you write arrives exactly once, in order, or the connection reports an error. To deliver that promise, TCP numbers every byte, acknowledges what arrived, retransmits what did not, holds back out-of-order data until the gap is filled, slows the sender when the receiver's buffer fills (flow control) and when the network shows signs of overload (congestion control). Its header is at least 20 bytes.

**UDP** is connectionless. There is no handshake: the first packet can carry data. Each `send` produces one **datagram**, and the receiver gets either that whole datagram or nothing. UDP does not retransmit, does not reorder, does not slow down and does not tell you whether anything arrived. Its header is 8 bytes: source port, destination port, length and checksum.

| Property | TCP | UDP |
|---|---|---|
| Setup | Three-way handshake (1 round trip before data) | None |
| Unit of data | Byte stream | Individual datagrams |
| Reliability | Lost data retransmitted | Lost data stays lost |
| Ordering | Delivered in order | May arrive out of order |
| Duplicates | Removed | Possible |
| Flow / congestion control | Built in | None; application must behave |
| Header size | 20–60 bytes | 8 bytes |
| One-to-many | No (exactly two endpoints) | Yes (broadcast, multicast) |
| Typical uses | HTTP/1.1, HTTP/2, databases, SSH, SMTP | DNS, VoIP, video calls, games, QUIC/HTTP/3 |

### Why anyone chooses UDP

If TCP is reliable and UDP is not, why use UDP at all? Three reasons recur.

**Latency matters more than completeness.** In a voice call, a packet of audio that arrives 300 ms late is useless; the conversation has moved on. TCP would hold back every later packet until the lost one is retransmitted, freezing the audio. That stall is called **head-of-line blocking**: one missing piece blocks delivery of everything behind it. Real-time media prefers to skip the lost 20 ms and keep playing.

**The exchange is tiny.** A DNS query and its answer each usually fit in one packet. A TCP handshake would triple the round trips for a lookup that takes one. The client can simply resend the query after a timeout.

**You want to build your own transport.** Operating systems implement TCP in the kernel, and changing it means waiting years for every OS and middlebox to update. UDP is a thin, universally permitted shell, so new protocols such as QUIC implement reliability, ordering and congestion control in user space on top of it. See [[c4-quic-overview]].

### Choosing

Default to TCP (or a protocol over TCP, such as HTTP) for request-response business traffic: you want every byte, and the cost of a handshake is amortised over a long-lived, pooled connection. Choose UDP when stale data is worthless, when exchanges are a single small packet, when you need multicast, or when you are using a library that implements a transport on top of it. Choosing UDP does not remove the need for reliability logic; it moves that logic into your application, and any application sending large volumes over UDP must also implement its own congestion control or it will harm other traffic on the network.

> [!INTERVIEW] "Is UDP faster than TCP?"
> Not in raw bandwidth: both run over the same links. UDP avoids the handshake round trip and never stalls waiting for a retransmission, so it can have lower *latency* for small or time-sensitive messages. For bulk transfer, a well-tuned TCP connection is usually as fast, and a naive UDP sender that ignores congestion can be slower because it causes the losses it then suffers.

## UDP Datagrams, Loss & Ordering {#c4-udp}

UDP, the User Datagram Protocol, defined in RFC 768 (1980), is the simplest useful transport. It adds two things to IP: port numbers, so a datagram reaches the right program, and an optional-in-IPv4, mandatory-in-IPv6 checksum, so corrupted datagrams are dropped rather than delivered. Everything else is left to the application.

A **datagram** is one self-contained message. When a program calls `send` with 500 bytes, UDP builds one 8-byte header plus 500 bytes of payload, and IP carries it as one packet (or, if it is too big for the path, as IP fragments that are reassembled at the receiver). The receiver's `receive` call returns exactly that one datagram. Two sends never merge into one receive, and one send never splits across two receives. This is called **preserving message boundaries**, and it is the main thing UDP gives you that TCP does not.

### What can go wrong

Because UDP adds no recovery, every weakness of IP shows through directly:

- **Loss.** A router with a full queue drops packets. So does a receiving socket whose buffer is full because the program is reading too slowly. UDP tells neither side.
- **Reordering.** Two datagrams can take different paths or be queued differently and arrive in the opposite order.
- **Duplication.** Rarely, a network element delivers the same datagram twice.
- **Truncation by the receiver.** If the buffer passed to `receive` is smaller than the datagram, the excess is discarded. The data is gone; a later `receive` will not return the rest.

The last point surprises people coming from streams. This program sends three datagrams and receives them into a 2-byte buffer:

```java title="UdpDemo.java"
import java.net.*;
import java.nio.charset.StandardCharsets;

public class UdpDemo {
    public static void main(String[] args) throws Exception {
        InetAddress lo = InetAddress.getLoopbackAddress();
        try (DatagramSocket receiver = new DatagramSocket(0, lo);
             DatagramSocket sender = new DatagramSocket(0, lo)) {
            for (String msg : new String[] {"one", "two", "three"}) {
                byte[] data = msg.getBytes(StandardCharsets.UTF_8);
                sender.send(new DatagramPacket(data, data.length, lo, receiver.getLocalPort()));
            }
            byte[] buf = new byte[2];  // deliberately too small
            receiver.setSoTimeout(1000);
            for (int i = 0; i < 3; i++) {
                DatagramPacket p = new DatagramPacket(buf, buf.length);
                receiver.receive(p);
                System.out.println("got " + p.getLength() + " bytes: "
                    + new String(p.getData(), 0, p.getLength(), StandardCharsets.UTF_8));
            }
        }
    }
}
```

```output
got 2 bytes: on
got 2 bytes: tw
got 2 bytes: th
```

Each `receive` returned the start of a *different* datagram. The `e` of "one", the `o` of "two" and the `ree` of "three" were thrown away. A TCP stream would have returned `on`, `et`, `wo`, `th`, `re`, `e`: all bytes, but no boundaries. On loopback the three datagrams arrive in order and none are lost; across a real network that is not guaranteed, and the `setSoTimeout` call is what stops the loop from blocking forever if one goes missing. A safe receive buffer for UDP is 65,507 bytes for IPv4 (the largest possible payload), or at least the largest message your protocol ever sends.

### Size limits

A UDP datagram's length field is 16 bits, so the theoretical maximum payload over IPv4 is 65,535 − 8 (UDP header) − 20 (IP header) = 65,507 bytes. In practice, large datagrams are fragmented by IP, and losing any one fragment loses the whole datagram, so loss rates climb quickly with size. Protocols therefore keep datagrams under the path's Maximum Transmission Unit (MTU), typically about 1,200–1,472 bytes of payload. Classic DNS limited UDP responses to 512 bytes and fell back to TCP for bigger ones; EDNS(0) raised that limit, and today resolvers commonly advertise around 1,232 bytes to avoid fragmentation. QUIC requires paths to carry at least 1,200-byte datagrams. See [[c4-mtu-mss-pmtud]].

### Handling loss and ordering yourself

Applications that use UDP but need some reliability add just the pieces they need:

- **Request IDs and timeouts.** A DNS client puts a 16-bit ID in the query, waits a few seconds, and resends if no matching answer arrives. Duplicated answers are harmless because the ID has already been matched.
- **Sequence numbers.** Real-time Transport Protocol (RTP), used for voice and video, numbers every packet. The receiver puts packets back in order in a small **jitter buffer** and detects gaps, then conceals a missing audio frame instead of waiting for it.
- **Idempotent messages.** If processing a message twice is harmless, duplicates do not need detecting.
- **Rate limiting.** Since UDP has no congestion control, a sender must pace itself. Without it, a burst can overflow router queues and the receiver's socket buffer, and the losses are silent.

> [!WARNING] Silent drops at the receiver
> The kernel holds received datagrams in a socket buffer. If your program stops reading for a moment (a GC pause, a slow handler), new datagrams that do not fit are dropped and nobody is told. On Linux these show up as receive buffer errors in `netstat -su`. Read UDP sockets on a dedicated thread and hand work off, and size the buffer with `setReceiveBufferSize` if bursts are expected.

UDP also supports **broadcast** (one datagram to every host on a local network) and **multicast** (one datagram to every host that joined a group), which TCP cannot do because a TCP connection always has exactly two ends. DHCP uses broadcast; service discovery protocols such as mDNS use multicast. See [[c4-dhcp]].

## bind, listen, accept & connect {#c4-socket-lifecycle}

The **Berkeley sockets API**, from 4.2BSD Unix (1983), is the interface almost every operating system and language uses to create transport-layer connections. Java's socket classes are thin wrappers around it. Learning its five or six calls explains a great many errors: "address already in use" comes from `bind`, "connection refused" from `connect`, and a server that stops accepting under load is usually a `listen` backlog story.

### The server side

A TCP server goes through four steps.

1. **`socket()`** creates an unconnected socket and returns a handle. Nothing is on the network yet.
2. **`bind(address, port)`** attaches the socket to a local address and port. Binding to `0.0.0.0` (all IPv4 interfaces) accepts connections arriving on any network card; binding to `127.0.0.1` accepts only local connections. If another socket already owns that address and port, `bind` fails with `EADDRINUSE`, "address already in use". Binding to port 0 asks the kernel to choose a free port.
3. **`listen(backlog)`** marks the socket as passive: it will never send data itself, only accept incoming connections. From this moment the kernel completes TCP handshakes on the program's behalf and queues the finished connections. `backlog` caps that queue. See [[c4-syn-accept-backlog]].
4. **`accept()`** removes one completed connection from the queue and returns a **new** socket for it. The listening socket stays open, waiting for more clients. `accept` blocks if the queue is empty.

The fourth step is the one beginners get wrong in their mental model. The listening socket never carries application data. Every client gets its own connected socket, identified by its own five-tuple, while all of them share the listening port.

### The client side

A client needs only two steps.

1. **`socket()`** creates the socket.
2. **`connect(address, port)`** asks the kernel to open a connection. For TCP, the kernel picks an ephemeral source port (an implicit `bind`), sends a SYN, and `connect` returns once the handshake completes. If nothing is listening on that port, the remote machine answers with a reset (RST) and `connect` fails with "connection refused". If no answer comes at all, perhaps because a firewall silently drops the packets, `connect` waits and eventually fails with a timeout. A client may call `bind` before `connect` to choose its source address, but rarely needs to.

After that, both sides use `send`/`recv` (or `read`/`write`) and finally `close`, which for TCP starts the FIN exchange described in [[c4-tcp-termination]].

```mermaid title="Socket calls on each side of a TCP connection"
sequenceDiagram
    participant C as Client
    participant S as Server
    Note over S: socket, bind :8080, listen
    S->>S: accept() blocks
    Note over C: socket
    C->>S: connect() sends SYN
    S-->>C: SYN-ACK (kernel, not the app)
    C->>S: ACK, connect() returns
    Note over S: accept() returns a new socket
    C->>S: write("GET /")
    S-->>C: write("200 OK")
    C->>S: close() sends FIN
```

The diagram shows the key division of labour: the handshake is done by the kernel after `listen`, before the application calls `accept`. A connection can be fully established and even have received data before the server program ever sees it.

### The same calls in Java

| Berkeley call | Java (blocking I/O) |
|---|---|
| `socket` + `bind` + `listen` | `new ServerSocket(port, backlog, bindAddr)` |
| `accept` | `serverSocket.accept()` returns a `Socket` |
| `socket` + `connect` | `new Socket(host, port)` or `new Socket()` then `connect(addr, timeoutMs)` |
| `send` / `recv` | `socket.getOutputStream().write(...)` / `getInputStream().read(...)` |
| `close` | `socket.close()` (or try-with-resources) |
| UDP `socket` + `bind` | `new DatagramSocket(port)` |

The two-step `new Socket()` then `connect(address, timeout)` form is the one to use in real code because the one-step constructor uses the operating system's default connect timeout, which can be more than a minute on Linux. Production servers rarely call `accept` in a loop with one platform thread per connection; they use non-blocking `ServerSocketChannel` with a selector, a framework such as Netty, or virtual threads. See [[c4-server-socket-nio]] and [[c3-virtual-threads]].

UDP skips most of this. A UDP server calls `socket` and `bind` and then receives datagrams from anyone. A UDP client may call `connect`, but that only records a default destination and filters incoming datagrams to that peer; no packet is sent.

> [!MISTAKE] Restarting a server gives "Address already in use"
> After a server with active connections stops, those connections may linger in TIME_WAIT for up to a minute or two, and some systems refuse a new `bind` to the same port meanwhile. Servers set the `SO_REUSEADDR` option before binding (`serverSocket.setReuseAddress(true)`) so a restart succeeds. It does not let two live servers share a port. See [[c4-time-wait]].

## Byte Streams vs Message Boundaries {#c4-stream-vs-message}

A **message boundary** is the edge between one application message and the next. UDP preserves it: one send, one receive. TCP does not. TCP is a **byte stream**: it guarantees the *bytes* arrive in order, but it has no idea where your messages start and end, and it does not record how many times you called `write`.

Concretely, if a client writes `"PING\n"` and then `"PING\n"`, the server's `read` calls might return any of these:

- `"PING\nPING\n"` in one read, because both writes went out in one segment, or because both segments were already in the receive buffer when `read` ran (often described as "sticky packets", a misleading name since nothing stuck).
- `"PI"`, then `"NG\nPING\n"`, because a read happened while only part of the data had arrived.
- `"PING\n"` and `"PING\n"`, which is what you expected, and which is what you will usually see on a quiet local machine. That is why the bug survives testing.

The reasons are all legitimate. The sender's TCP may combine small writes into one segment (Nagle's algorithm, [[c4-nagle-delayed-ack]]) or split a large write across many segments to fit the Maximum Segment Size. Segments are queued in the receiver's kernel buffer until the program reads, and `read` returns whatever is there, up to the size of your buffer. None of this is an error.

The rule that follows: **every protocol over TCP must define its own framing**. **Framing** is a rule that lets the receiver find message boundaries in the stream. There are three common designs.

| Framing | How it works | Examples | Watch out for |
|---|---|---|---|
| Delimiter | A special byte or sequence ends each message | Redis RESP lines, SMTP, HTTP/1.1 header lines (`\r\n`) | The delimiter must be escaped or forbidden inside messages |
| Length prefix | A fixed-size header gives the message length | HTTP/2 frames, Kafka, PostgreSQL wire protocol, gRPC | Validate the length before allocating, or a hostile peer sends `2^31` |
| Fixed size | Every message is exactly N bytes | Some binary market-data feeds | Wastes space for variable data |

HTTP/1.1 combines these: headers end at a blank line (delimiter), and the body length comes from `Content-Length` or chunked encoding (length prefix). See [[c4-content-length-chunked]] and [[c4-framing]].

### Length-prefixed framing in Java

This program sends three messages, each preceded by a 4-byte length, through a buffered stream so that all three almost certainly leave in one segment. The receiver still recovers them exactly.

```java title="Framing.java"
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;

public class Framing {
    static void writeFrame(DataOutputStream out, String msg) throws IOException {
        byte[] b = msg.getBytes(StandardCharsets.UTF_8);
        out.writeInt(b.length);   // 4-byte big-endian length prefix
        out.write(b);
    }

    static String readFrame(DataInputStream in) throws IOException {
        int len = in.readInt();
        byte[] b = in.readNBytes(len);  // loops until len bytes or end of stream
        if (b.length < len) throw new EOFException("truncated frame");
        return new String(b, StandardCharsets.UTF_8);
    }

    public static void main(String[] args) throws Exception {
        try (ServerSocket server = new ServerSocket(0, 50, InetAddress.getLoopbackAddress())) {
            Thread t = Thread.ofPlatform().start(() -> {
                try (Socket c = server.accept();
                     var in = new DataInputStream(new BufferedInputStream(c.getInputStream()))) {
                    for (int i = 0; i < 3; i++) System.out.println("frame: " + readFrame(in));
                } catch (IOException e) { throw new UncheckedIOException(e); }
            });
            try (Socket s = new Socket(InetAddress.getLoopbackAddress(), server.getLocalPort());
                 var out = new DataOutputStream(new BufferedOutputStream(s.getOutputStream()))) {
                writeFrame(out, "one");
                writeFrame(out, "two");
                writeFrame(out, "three");
                out.flush();  // all three frames go to the socket in one write
            }
            t.join();
        }
    }
}
```

```output
frame: one
frame: two
frame: three
```

The important lines are in `readFrame`. `readInt` reads exactly four bytes, blocking if fewer are available, and `readNBytes(len)` keeps calling `read` until it has `len` bytes. A naive receiver that calls `in.read(buffer)` once and treats the result as "one message" would print `one`, `two` and `three` glued together, or a fragment, depending on timing. The `EOFException` check handles a peer that closes mid-message: TCP reports the end of the stream as `read` returning `-1`, which is the only "boundary" TCP itself provides. A production version would also reject a `len` larger than some sane maximum before allocating the array.

> [!NOTE] Message-oriented alternatives
> If you want boundaries without writing a framer, use a protocol that has them: UDP datagrams, SCTP messages ([[c4-sctp-awareness]]), WebSocket messages ([[c4-websocket]]) or HTTP/2 and gRPC messages. All of them except UDP and SCTP are themselves framing layers on top of a TCP or QUIC stream.

## SCTP Awareness {#c4-sctp-awareness}

The **Stream Control Transmission Protocol (SCTP)**, standardised in RFC 2960 (2000) and revised as RFC 9260 (2022), is a third transport protocol, alongside TCP and UDP, that combines features of both. It was designed for telephone signalling, where carriers needed reliable delivery like TCP but without TCP's head-of-line blocking and with failover between network links. Most backend engineers never use it directly, but you should recognise it and know what ideas it contributed, because QUIC reinvented several of them.

SCTP adds four things:

- **Messages, not a byte stream.** Like UDP, it preserves boundaries: one send is one receive. Like TCP, delivery is reliable.
- **Multiple streams per association.** An SCTP connection, called an **association**, carries several independent ordered streams. A lost packet on stream 1 delays only stream 1; stream 2 keeps delivering. This removes the transport-level head-of-line blocking that TCP suffers when several logical channels share one connection.
- **Multi-homing.** Each endpoint can have several IP addresses. If the primary path fails, the association switches to another address without breaking. Telephone switches with two network cards rely on this.
- **A four-way handshake with a cookie.** The server keeps no state until the client returns a signed cookie, which resists the SYN-flood attack that TCP handles with SYN cookies as an add-on ([[c4-ddos-syn-flood]]).

So why does nobody run their web API over SCTP? Because of **ossification**: the Internet's middleboxes (NAT routers, firewalls, load balancers) were built to understand TCP and UDP and often drop anything else. Windows and macOS do not ship SCTP in their standard networking stacks. An application that depended on SCTP would fail for a large share of users. Linux does support it, and the JDK has `com.sun.nio.sctp` channels, but on Linux only, and they require the kernel's SCTP module.

Where SCTP does live today:

- **Telecom signalling.** SIGTRAN carries SS7 signalling over SCTP, and 4G/5G core networks use it between base stations and the core.
- **WebRTC data channels.** Browsers run SCTP *on top of* Datagram TLS (DTLS) over UDP, which sidesteps the middlebox problem: the network sees only UDP.

That second case is the lesson. If you want new transport behaviour on today's Internet, you tunnel it inside UDP. QUIC took exactly that route.

## QUIC Transport Overview {#c4-quic-overview}

**QUIC** (originally an acronym, now just a name) is a transport protocol standardised by the IETF in RFC 9000 (2021). It runs over UDP and provides what applications usually want from TCP plus TLS together: reliable, ordered, congestion-controlled, encrypted streams. HTTP/3 (RFC 9114, 2022) is HTTP running over QUIC, and a large share of traffic to major sites such as Google, YouTube and Facebook now uses it. See [[c4-http3]].

QUIC exists because TCP has three problems that could not be fixed in place.

**Head-of-line blocking across streams.** HTTP/2 multiplexes many requests over one TCP connection. TCP sees only one byte stream, so a single lost packet holding part of an image blocks delivery of every other response behind it until it is retransmitted. QUIC knows about streams itself. Each stream is ordered independently, and loss on one stream delays only that stream. See [[c4-quic-streams]].

**Slow connection setup.** A new HTTPS connection over TCP needs a TCP handshake (one round trip) and then a TLS 1.3 handshake (another round trip) before the first request. QUIC merges transport and TLS 1.3 handshakes into one round trip, and on resumption to a server it has talked to before it can send request data in the very first flight, called **0-RTT**. 0-RTT data can be replayed by an attacker, so it is safe only for idempotent requests.

**Ossification.** TCP lives in operating-system kernels and its headers are visible to every middlebox, which have come to depend on their exact layout. Changing TCP takes years of OS releases and still breaks on networks that "helpfully" rewrite headers. QUIC is implemented in user-space libraries (Chrome, curl, Cloudflare's quiche, Netty's QUIC codec) and encrypts almost all of its header, including packet numbers and acknowledgements. Middleboxes see UDP packets they cannot inspect or tamper with, so the protocol can evolve with application updates.

Two more features follow from this design. **Connection migration**: QUIC identifies a connection by a **connection ID** rather than by the five-tuple, so when a phone moves from Wi-Fi to cellular and its IP address changes, the connection survives. A TCP connection, defined by its five-tuple, would break. See [[c4-quic-connection-migration]]. And because the encryption is mandatory, there is no unencrypted QUIC.

| | TCP + TLS 1.3 | QUIC |
|---|---|---|
| Runs on | IP (kernel) | UDP (usually user space) |
| New connection to first request | 2 round trips | 1 round trip (0 on resumption) |
| Streams | One byte stream; HTTP/2 multiplexes above it | Many independent streams |
| Loss on one stream blocks others | Yes | No |
| Survives client IP change | No | Yes, via connection IDs |
| Headers visible to network | TCP header in clear | Mostly encrypted |

QUIC is not free. Running in user space costs more CPU per byte than the kernel's optimised TCP. Some corporate networks block UDP port 443 outright, so browsers always keep a TCP fallback and discover HTTP/3 support through the `Alt-Svc` header or DNS HTTPS records ([[c4-h3-discovery-fallback]]). And because the headers are encrypted, operators lose the passive visibility (seeing retransmissions in a packet capture) they had with TCP. As of Java 21, the JDK's `HttpClient` speaks HTTP/1.1 and HTTP/2 only; HTTP/3 support is being developed in OpenJDK but is not in any release this lesson targets.

## How it works internally

When a segment or datagram arrives, the network card hands it to the kernel, which strips the link and IP headers and looks at the protocol field to choose TCP or UDP. It then **demultiplexes**: finds the socket that should receive it.

For TCP, the kernel first looks up the full five-tuple in a hash table of established connections. If it finds one, the payload goes into that connection's receive buffer and wakes any thread blocked in `read`. If not, and the segment is a SYN, it looks for a listening socket on the destination port (and address, or the wildcard `0.0.0.0`) and starts a handshake. If neither matches, it replies with RST, which the client reports as "connection refused".

For UDP, the kernel looks for a socket bound to the destination port (and address). If found, the whole datagram is appended to that socket's queue, or dropped if the queue is full. If no socket is bound, the kernel usually replies with an Internet Control Message Protocol (ICMP) "port unreachable" message ([[c4-icmp]]), which a connected UDP socket may surface as a `PortUnreachableException` in Java.

Sending goes the other way. `write` on a TCP socket copies your bytes into the kernel's send buffer and returns, usually long before the data is on the wire, let alone acknowledged. TCP later cuts the buffer into segments, adds headers and hands them to IP. That is why a successful `write` does not mean the peer received anything; only an application-level reply proves that.

## In real systems

- **Connection pools.** Database drivers and HTTP clients keep TCP connections open and reuse them, paying the handshake (and TLS) cost once. Pool sizing is a transport-layer budget: each connection holds a five-tuple, kernel buffers, and a slot in the server's connection limit. See [[c4-connection-pooling]].
- **Layer 4 load balancers** route on the five-tuple without reading the payload, which is fast but means they cannot route by URL. Layer 7 balancers terminate TCP and parse HTTP. See [[c4-l4-vs-l7-lb]].
- **Health checks.** A "TCP check" only proves that `connect` succeeds, meaning something is listening. It does not prove the application is healthy, which is why HTTP readiness checks exist.
- **Protocol choice in practice.** Internal service calls use HTTP/2 or gRPC over TCP; DNS uses UDP with TCP fallback; metrics agents such as StatsD use UDP because losing a sample is acceptable and the app must never block on telemetry; browsers use QUIC to major sites when the network allows.

## Trade-offs and alternatives

The transport choice is a choice of which problems you solve and which you hand to someone else. TCP solves reliability, ordering and congestion for you and is understood by every network device, at the cost of a setup round trip, head-of-line blocking and no message boundaries. UDP solves nothing but costs nothing, and is the only practical base for new transports. SCTP solves boundaries, multi-streaming and multi-homing elegantly but does not cross the public Internet reliably. QUIC solves head-of-line blocking, setup latency and migration, at the cost of CPU, complexity and occasional UDP blocking.

In application code you rarely make this choice directly. You choose HTTP/1.1, HTTP/2, HTTP/3, gRPC or a database protocol, and the transport comes with it. Knowing what lies beneath tells you which failures to expect.

## Common mistakes

- **Treating one `read` as one message on TCP.** Works locally, fails under load or across a WAN. Always frame messages and loop until a full frame is read.
- **Using a small UDP receive buffer.** The excess bytes of a datagram are discarded, not saved for the next read. Size the buffer for the largest datagram.
- **Assuming UDP is reliable on a LAN.** It usually is, until a burst overflows a socket buffer. Design for loss if you choose UDP.
- **Thinking a server needs one port per client.** Every accepted connection shares the listening port; connections differ by the client's address and port.
- **Treating a successful `write` as delivery.** It only means the kernel accepted the bytes. Confirm with an application-level response.
- **Calling `new Socket(host, port)` in production.** It has no connect timeout of your choosing. Use `connect(address, timeoutMs)` and set `setSoTimeout` for reads.

## Interview perspective

**"How does a server handle many clients on one port?"** Explain the five-tuple: the kernel identifies each connection by protocol, source address and port, and destination address and port. `accept` returns a new socket per connection, all sharing the listening port. A strong answer adds that the real limits are file descriptors, memory and, on the client side, ephemeral ports.

**"When would you choose UDP?"** Name the concrete conditions: stale data is worthless (voice, games), single-packet exchanges (DNS), multicast, or building a transport like QUIC. Then mention the responsibilities that move to the application: timeouts, sequence numbers, and pacing.

**"Why does my TCP client sometimes receive two messages at once?"** TCP is a byte stream with no boundaries. Writes can be coalesced and reads return whatever is buffered. The fix is framing: delimiters or length prefixes, and reading in a loop.

**"Why is HTTP/3 built on UDP rather than a new protocol over IP?"** Middleboxes and operating systems block or mishandle unknown IP protocols, as SCTP's history shows. UDP passes almost everywhere, and building in user space lets QUIC evolve without kernel updates.

```quiz
Q: A web server on port 443 has 5,000 clients connected. How many distinct local ports is the server using for those connections?
- [ ] 5,000, one per client
- [x] One: every accepted connection shares port 443 and is told apart by the client's address and port
- [ ] 5,001: the listening port plus one per client
> The kernel identifies a TCP connection by the full five-tuple. All 5,000 connections have destination port 443; their source address and port differ. The tempting "one per client" answer confuses the server side with the client side, where each connection does get its own ephemeral port.
```

```quiz
Q: A UDP receiver passes a 512-byte buffer to `receive`, and a 1,000-byte datagram arrives. What happens to the last 488 bytes?
- [ ] They are returned by the next `receive` call
- [ ] The `receive` call fails with an exception
- [x] They are discarded
> UDP preserves message boundaries: each `receive` returns one datagram, truncated to fit the buffer. The excess is not kept for later, unlike a TCP stream, where unread bytes wait in the buffer for the next read.
```

```quiz
Q: Which QUIC feature directly removes the head-of-line blocking that HTTP/2 suffers over TCP?
- [ ] Encrypted packet headers
- [ ] 0-RTT resumption
- [x] Independent streams whose loss recovery does not block one another
> Over TCP, one lost segment stalls the whole byte stream, so every HTTP/2 response waits. QUIC orders each stream separately, so a loss delays only the stream it belongs to. Encryption and 0-RTT are real QUIC features but address ossification and setup latency, not blocking.
```

## Practice

1. Modify `EchoDemo` so the server handles three clients in a loop and prints each client's port. Run `ss -tn` or `lsof -iTCP` while it runs and identify the five-tuples.
2. Write a UDP "ping" client that sends ten numbered datagrams to an echo server, with a 500 ms timeout per reply, and reports which numbers were lost or came back out of order.
3. Replace the length prefix in `Framing` with newline-delimited messages using `BufferedReader.readLine`. What breaks if a message contains `\n`, and how would you escape it?
4. Explain, in three sentences, why a phone switching from Wi-Fi to cellular breaks an HTTP/2 download but not an HTTP/3 one.

## Quick revision {#quick-revision}

- Transport layer: adds ports (which program) and optionally reliability on top of IP (which machine).
- Port: 16-bit, 0–65535. Well-known 0–1023, registered 1024–49151, ephemeral 49152–65535 (Linux default 32768–60999). TCP and UDP ports are separate spaces.
- Five-tuple: protocol, source IP, source port, destination IP, destination port. Identifies a connection; all accepted sockets share the listening port.
- TCP: connection, handshake, reliable ordered byte stream, flow and congestion control, 20+ byte header.
- UDP: no connection, datagrams with boundaries, no retransmission or ordering, 8-byte header; truncates if receive buffer too small; max payload 65,507 bytes over IPv4, keep under ~1,200–1,472 in practice.
- Server: socket, bind, listen (kernel now does handshakes), accept (returns a new socket). Client: socket, connect (implicit bind to ephemeral port). Refused = RST; timeout = no reply.
- TCP has no message boundaries: frame with delimiters, length prefixes or fixed sizes, and loop reads.
- SCTP: reliable messages, multiple streams, multi-homing; blocked by middleboxes, used in telecom and inside WebRTC.
- QUIC: over UDP, TLS 1.3 built in, 1-RTT (0-RTT resume), per-stream ordering, connection IDs allow migration; HTTP/3 runs on it.

## Key takeaways {#key-takeaways}

- IP delivers to a machine; the transport layer delivers to a program, using ports and the five-tuple.
- TCP trades latency and complexity for a reliable, ordered byte stream; UDP gives you boundaries and speed and leaves reliability to you.
- A listening socket only accepts; each client gets its own connected socket, and the kernel completes handshakes before your code calls `accept`.
- TCP never preserves message boundaries, so every protocol over it needs framing and looped reads.
- New transport ideas reach the Internet by running over UDP, which is why SCTP stayed niche and QUIC succeeded.
