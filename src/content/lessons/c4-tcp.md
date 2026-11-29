---
summary: TCP turns an unreliable packet network into a reliable, ordered byte stream between two programs. You will learn how connections open and close, how sequence numbers and acknowledgements recover lost data, how flow and congestion control set the sending rate, and the operational details (TIME_WAIT, backlogs, Nagle, MSS) behind many production incidents.
difficulty: intermediate
minutes: 75
objectives:
  - Trace the three-way handshake and the FIN and RST exchanges, naming each connection state
  - Explain how sequence numbers, acknowledgements and retransmission timers deliver every byte exactly once and in order
  - Distinguish flow control from congestion control and explain how each limits the sending rate
  - Diagnose TIME_WAIT build-up, accept-queue overflow and Nagle/delayed-ACK latency from their symptoms
  - Calculate the MSS from an MTU and explain how Path MTU Discovery fails in practice
---

## Introduction

IP delivers packets on a best-effort basis. Routers drop packets when their queues fill, paths change mid-conversation so packets overtake each other, and occasionally a packet is duplicated. Yet when you load a web page or run a SQL query, every byte arrives, in order, exactly once. The **Transmission Control Protocol (TCP)**, first specified in RFC 793 (1981) and consolidated in RFC 9293 (2022), is what makes that true.

TCP gives an application a **connection**: a two-way, reliable, ordered byte stream between two sockets. To build it on top of IP, TCP solves five problems at once. It must agree with the peer on a starting point (the handshake). It must detect and recover lost data (sequence numbers, acknowledgements and retransmission). It must avoid overrunning a slow receiver (flow control). It must avoid overloading the network between them (congestion control). And it must shut down cleanly so that stray packets from an old connection cannot corrupt a new one (termination and TIME_WAIT).

Backend engineers meet TCP mostly through its failure modes: a service that runs out of ephemeral ports, a load spike that leaves clients hanging during connect, a request/response protocol stuck at exactly 40 ms latency, a connection that works for small requests and hangs for large ones. Each of those has a precise TCP explanation, covered in the sections below. The previous lesson, [[c4-transport-layer]], introduced ports, sockets and the difference between TCP and UDP; this one opens TCP up.

## Before you start

- [[c4-transport-layer]] — ports, the five-tuple, sockets, and why TCP is a byte stream without message boundaries.
- [[c4-socket-lifecycle]] — `bind`, `listen`, `accept` and `connect`; this lesson explains what the kernel does during each.
- [[c4-ipv4-header]] — helpful for the MTU section, which depends on IP header sizes and the Don't Fragment flag.
- [[c4-bandwidth-delay-product]] — optional, but it makes the window sections more intuitive.

## The intuition

Imagine sending a long book to a friend by mailing one page at a time through a postal system that sometimes loses or reorders letters. You would number every page. Your friend would reply now and then: "I have everything up to page 41." If you heard nothing about page 42 for a while, you would send it again. Your friend would hold page 43 until 42 turned up, so the book is always read in order. Your friend might also say, "My desk is full, send at most 10 pages until I reply again", and you would respect that. And if you noticed letters getting lost more often, you would assume the post office was overwhelmed and slow down.

That is TCP almost exactly, with one change: TCP numbers **bytes**, not pages, because it does not know where your messages begin and end.

## TCP Three-Way Handshake {#c4-tcp-handshake}

Before any data flows, the two ends of a TCP connection exchange three packets to agree that the connection exists and to choose their starting **sequence numbers**. That exchange is the **three-way handshake**.

TCP numbers every byte it sends. The numbering does not start at zero; each side picks a random 32-bit **Initial Sequence Number (ISN)**. Randomness makes it hard for an attacker to guess valid numbers and inject forged data, and it keeps segments from an old connection between the same two ports from being mistaken for part of a new one. Since each side picks its own ISN, each must tell the other and get confirmation. The handshake does exactly that:

1. **SYN.** The client sends a segment with the SYN (synchronise) flag set and its ISN, say `x`. It enters the `SYN_SENT` state.
2. **SYN-ACK.** The server, which is in `LISTEN`, replies with both SYN and ACK set. It carries the server's own ISN `y` and acknowledges the client's with `ack = x + 1`. The server enters `SYN_RECEIVED`.
3. **ACK.** The client acknowledges the server's ISN with `ack = y + 1`. Both sides are now `ESTABLISHED`.

The `+ 1` is because a SYN counts as consuming one sequence number even though it carries no data; that way, the SYN itself can be acknowledged and retransmitted like data. Three messages are the minimum: two would leave the server unsure whether the client received its ISN.

```mermaid title="Three-way handshake"
sequenceDiagram
    participant C as Client
    participant S as Server
    Note over S: LISTEN
    C->>S: SYN seq=x
    Note over C: SYN_SENT
    S-->>C: SYN-ACK seq=y ack=x+1
    Note over S: SYN_RECEIVED
    C->>S: ACK seq=x+1 ack=y+1
    Note over C,S: ESTABLISHED
```

### Options negotiated in the handshake

The SYN and SYN-ACK also carry **TCP options** that can only be agreed at this point:

- **Maximum Segment Size (MSS)**: the largest payload each side will accept in one segment, typically 1460 bytes on Ethernet. See [[c4-mtu-mss-pmtud]].
- **Window scale**: the header's window field is 16 bits, capping it at 65,535 bytes. The scale option multiplies it by up to 2^14, allowing windows of about 1 GiB, which fast long-distance links need.
- **Selective Acknowledgement (SACK) permitted**: lets the receiver report exactly which blocks arrived, so the sender retransmits only the gaps.
- **Timestamps**: used for round-trip time measurement and to protect against wrapped sequence numbers on fast links.

### Cost and consequences

The handshake costs one **round-trip time (RTT)** before the client can send its request. Between New York and London that is roughly 70 ms; add a TLS 1.3 handshake and it is two round trips before the first byte of HTTP. This is the main reason clients reuse connections through keep-alive and pooling ([[c4-keep-alive]], [[c4-connection-pooling]]). **TCP Fast Open** (RFC 7413) lets a returning client put data in the SYN using a cookie from an earlier connection, but middlebox problems have kept its deployment limited; QUIC's 0-RTT is the more common route today.

In Java, `socket.connect(address, timeoutMs)` returns when step 3 has been sent. If the server's machine has no socket listening on that port, it answers the SYN with RST and Java throws `ConnectException: Connection refused`. If nothing answers at all, the client retransmits the SYN with growing gaps (on Linux, by default 6 retries over roughly two minutes) until the timeout you set expires first.

> [!NOTE] The kernel does the handshake
> A server application never sees the SYN. After `listen`, the kernel completes handshakes on its own and queues the established connections; `accept` merely picks one up. That queue is the subject of [[c4-syn-accept-backlog]].

## FIN, RST & Connection Termination {#c4-tcp-termination}

A TCP connection carries data in two directions, and each direction is closed separately. Closing is how each side says "I have nothing more to send". There are two ways to end a connection: the orderly **FIN** exchange, and the abrupt **RST**.

### Orderly close with FIN

When an application calls `close()` (or `shutdownOutput()`), its TCP sends a segment with the FIN (finish) flag after any data still in the send buffer. FIN means "no more data from me". Like SYN, it consumes one sequence number so it can be acknowledged. The other side's `read` returns end-of-stream (`-1` in Java) once it has read everything before the FIN.

A full close takes four segments, because each direction needs its own FIN and ACK:

1. The side closing first, the **active closer**, sends FIN and enters `FIN_WAIT_1`.
2. The peer ACKs it and enters `CLOSE_WAIT`. The active closer moves to `FIN_WAIT_2`.
3. When the peer's application also closes, the peer sends its own FIN and enters `LAST_ACK`.
4. The active closer ACKs that FIN and enters `TIME_WAIT`. The peer, on receiving the ACK, is `CLOSED`.

Steps 2 and 3 are often combined into one segment when the peer closes immediately. Between them, the connection is **half-closed**: one direction is finished while the other can still carry data. HTTP/1.0 clients and tools such as `nc` use this to say "my request is complete" while still reading the response.

```mermaid title="Connection states during an orderly close"
stateDiagram-v2
    ESTABLISHED --> FIN_WAIT_1: app closes, send FIN
    FIN_WAIT_1 --> FIN_WAIT_2: receive ACK
    FIN_WAIT_2 --> TIME_WAIT: receive FIN, send ACK
    TIME_WAIT --> CLOSED: wait 2 x MSL
    ESTABLISHED --> CLOSE_WAIT: receive FIN, send ACK
    CLOSE_WAIT --> LAST_ACK: app closes, send FIN
    LAST_ACK --> CLOSED: receive ACK
```

The left branch is the active closer's path; the right branch is the passive closer's.

### Abortive close with RST

A **reset (RST)** segment ends a connection immediately. No acknowledgement, no waiting, and any data still unsent or unread is thrown away. The receiving application sees an error: in Java, `SocketException: Connection reset` on read or write. RST is sent when:

- A SYN arrives for a port with no listener ("connection refused").
- A segment arrives for a connection the host does not know about, for example after the server rebooted.
- An application closes a socket while unread data is still in its receive buffer. Linux sends RST instead of FIN to signal that data was lost.
- An application deliberately aborts, by setting `SO_LINGER` with a zero timeout before `close`.
- A firewall, load balancer or NAT device kills an idle connection it has forgotten about. This is the classic cause of "connection reset" on the first query after a long idle period in a database pool.

### What the states tell you in production

Running `ss -tan` (Linux) and counting states diagnoses many problems:

- **Many `CLOSE_WAIT`** means the peer has closed but *your* application never called `close`. This is almost always a resource leak in your code, such as a response stream not closed in a `finally` block. The kernel will wait forever.
- **Many `TIME_WAIT`** is normal on the side that closes first, but can exhaust ports. See [[c4-time-wait]].
- **Many `FIN_WAIT_2`** means the peer acknowledged your FIN but never closed its side. Linux times orphaned ones out after `tcp_fin_timeout` (60 s default).

This program shows the two ends of a connection. A connect to a closed port is refused with RST; a FIN from the peer arrives as end-of-stream.

```java title="TcpOptions.java"
import java.net.*;

public class TcpOptions {
    public static void main(String[] args) throws Exception {
        InetAddress lo = InetAddress.getLoopbackAddress();
        int closedPort;
        try (ServerSocket tmp = new ServerSocket(0, 50, lo)) { closedPort = tmp.getLocalPort(); }
        // Nothing listens there now: the kernel answers the SYN with RST.
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress(lo, closedPort), 2000);
        } catch (ConnectException e) {
            System.out.println("connect failed: " + e.getMessage());
        }
        try (ServerSocket server = new ServerSocket(0, 50, lo);
             Socket s = new Socket(lo, server.getLocalPort());
             Socket peer = server.accept()) {
            System.out.println("TCP_NODELAY default: " + s.getTcpNoDelay());
            s.setTcpNoDelay(true);
            System.out.println("TCP_NODELAY now:     " + s.getTcpNoDelay());
            System.out.println("SO_KEEPALIVE default: " + s.getKeepAlive());
            peer.close();                       // peer sends FIN
            int r = s.getInputStream().read();  // FIN reads as end-of-stream
            System.out.println("read after peer close: " + r);
        }
    }
}
```

```output
connect failed: Connection refused
TCP_NODELAY default: false
TCP_NODELAY now:     true
SO_KEEPALIVE default: false
read after peer close: -1
```

The first connect fails because the temporary server was closed before it, leaving the port without a listener. (In a busy system another program could grab the port in between; on a test machine that is unlikely.) The last line shows that end-of-stream is TCP's FIN made visible. The `TCP_NODELAY` lines are explained in [[c4-nagle-delayed-ack]]. Also note `SO_KEEPALIVE` is off by default; when enabled, Linux sends its first probe only after two hours idle by default, far too late to beat most firewall idle timeouts, so pools rely on their own validation instead.

## Sequence Numbers, ACKs & Retransmission {#c4-sequence-ack}

TCP's reliability rests on one idea: number every byte, have the receiver say which bytes it has, and resend anything that is not confirmed in time.

Every segment carries a **sequence number**: the number of its first data byte. A segment with `seq = 1001` and 500 bytes of payload carries bytes 1001 to 1500. Every segment also carries an **acknowledgement number** (when the ACK flag is set, which is nearly always after the handshake): the next byte the sender of the ACK expects to receive. `ack = 1501` means "I have every byte up to 1500; send 1501 next". This is a **cumulative acknowledgement**: it confirms everything before it, so one lost ACK does no harm if a later one arrives.

### A worked trace

Suppose the client's ISN gave it a first data byte of 1001, it sends four 500-byte segments, and the second one is lost:

| Step | Client sends | Server receives | Server's ACK | Meaning |
|---|---|---|---|---|
| 1 | seq 1001, 500 B | yes | ack 1501 | Bytes up to 1500 received |
| 2 | seq 1501, 500 B | **lost** | — | — |
| 3 | seq 2001, 500 B | yes, out of order | ack 1501 (duplicate) | "Still waiting for 1501" |
| 4 | seq 2501, 500 B | yes, out of order | ack 1501 (duplicate) | Same again |
| 5 | (more data) | yes | ack 1501 (third duplicate) | Sender now retransmits |
| 6 | seq 1501, 500 B (resend) | yes, fills gap | ack 3001 (or beyond) | Everything through 3000 received |

The server keeps segments 3 and 4 in its buffer but does not hand them to the application; `read` must deliver bytes in order. When the missing segment arrives at step 6, the server can acknowledge all of them in one cumulative ACK, and the application's `read` suddenly receives 1,500 bytes at once. That pause is the head-of-line blocking discussed in [[c4-transport-layer]].

### Two ways to detect loss

**Retransmission timeout (RTO).** For every unacknowledged segment, the sender runs a timer. If it expires, the segment is resent. Setting the timer is subtle: too short and you resend data that was only delayed, wasting bandwidth; too long and recovery is slow. TCP continuously measures the RTT and computes the RTO from a smoothed average plus four times its variation (RFC 6298), with a minimum of 1 second in the standard (Linux uses 200 ms). After each timeout the RTO doubles (**exponential backoff**), so a dead path is probed less and less often. A timeout is also treated as a strong congestion signal, so the sending rate collapses afterwards.

**Fast retransmit.** Waiting for a timer is slow, so TCP also uses duplicate ACKs. When the receiver gets out-of-order data it immediately repeats its last ACK. Three duplicate ACKs for the same number strongly suggest that one segment was lost while later ones got through, so the sender resends it at once without waiting for the timer. That is step 5 in the table.

**SACK** improves on both. With selective acknowledgement, the receiver's ACK also lists the blocks it holds beyond the gap ("I have 2001–3000"), so after several losses in one window the sender knows exactly which segments to resend instead of guessing.

### Why duplicates and reordering are harmless

Since every byte has a number, the receiver can tell when a retransmitted segment duplicates data it already has, and discards it. Out-of-order segments are slotted into place by number. This is why TCP's guarantee is "exactly once, in order" from the application's point of view, even though the network delivered some bytes twice and some out of order. See also [[c4-packet-loss-retransmission]].

> [!IMPORTANT] An ACK is not an application receipt
> An ACK means the peer's *kernel* has the bytes in its buffer. The application may crash before reading them. If you need to know a request was processed, you need an application-level response, and then you must think about retries and idempotency ([[c4-http-retries]]).

## Receive Window & Flow Control {#c4-tcp-flow-control}

**Flow control** stops a fast sender from overwhelming a slow receiver. The receiver's kernel holds incoming data in a receive buffer until the application calls `read`. If the application reads slowly, the buffer fills, and any further data would have to be dropped, then retransmitted, which wastes the network. TCP prevents this by having the receiver advertise how much room it has.

Every segment carries a **receive window** (`rwnd`): the number of bytes beyond the acknowledged point that the receiver is willing to accept. The sender may have at most that many unacknowledged bytes in flight. If a receiver ACKs byte 10,000 with a window of 64 KiB, the sender may send up to byte 10,000 + 65,535 and must then wait.

As the application reads, the buffer drains and later ACKs advertise a larger window; the window "slides" forward, which is why this is called a **sliding window**. If the application stops reading entirely, the window shrinks to zero. The sender then stops and periodically sends a tiny **window probe** to find out when space opens up. This is how backpressure propagates across a network: a slow consumer, through a full buffer, eventually blocks the producer's `write` call, because the producer's send buffer also fills.

### Window size and throughput

The window caps throughput at one window per round trip:

`max throughput = window / RTT`

With the original 16-bit window of 65,535 bytes and a 100 ms RTT, that is about 655 KB/s, roughly 5 Mbit/s, no matter how fast the link is. To fill a 1 Gbit/s link at 100 ms RTT the window must be at least the **bandwidth-delay product**: 125,000,000 bytes/s × 0.1 s = 12.5 MB. That is why the window scale option exists. Modern operating systems auto-tune receive buffers up to several megabytes (Linux's `tcp_rmem` maximum is 6 MiB by default on many distributions). See [[c4-bandwidth-delay-product]].

In Java, `setReceiveBufferSize` sets the socket's receive buffer (a hint to the kernel). Setting it explicitly can disable Linux's auto-tuning for that socket, so leave it alone unless you have measured a reason. To influence the window scale it must be set *before* `connect` or, for servers, on the `ServerSocket` before `bind`, because scaling is negotiated in the handshake.

> [!MISTAKE] Confusing flow control with congestion control
> Flow control protects the *receiver*: its window is advertised in every ACK. Congestion control protects the *network*: its window is the sender's private estimate. The sender obeys whichever is smaller. A transfer limited by a small receive window will not speed up however idle the network is.

## Slow Start & Congestion Control {#c4-tcp-congestion-control}

**Congestion control** stops TCP senders from overloading the network between them. A router whose outgoing link is busy queues packets; when the queue is full, it drops them. If every sender responded to loss by resending as fast as it could, the network would fill with retransmissions and useful throughput would fall towards zero. This actually happened on the early Internet in 1986, a **congestion collapse**, and Van Jacobson's fix in 1988 is the basis of what TCP does today.

The sender keeps a **congestion window** (`cwnd`): its own estimate of how many bytes it can have in flight without causing congestion. It is never transmitted. The amount actually in flight is limited by `min(cwnd, rwnd)`. The sender cannot see the routers, so it learns by probing: increase the rate until loss (or growing delay) signals that it has gone too far, then back off.

### The phases

**Slow start.** A new connection does not know the path's capacity. It begins with a small `cwnd`, 10 segments (about 14 KB) on modern systems per RFC 6928, and increases `cwnd` by one segment for every segment acknowledged. Since a full window of ACKs comes back each round trip, `cwnd` **doubles every RTT**: 10, 20, 40, 80 segments. "Slow" refers to the small starting point; the growth is exponential.

**Congestion avoidance.** When `cwnd` reaches the **slow-start threshold** (`ssthresh`), growth becomes linear: about one segment per RTT. This is the "additive increase" half of **Additive Increase, Multiplicative Decrease (AIMD)**.

**Reacting to loss.** On a fast retransmit (three duplicate ACKs), the network is still delivering most packets, so the classic Reno algorithm halves `cwnd`, sets `ssthresh` to the new value, and continues in congestion avoidance (**fast recovery**). On a retransmission timeout, which suggests severe congestion, it sets `ssthresh` to half the window and restarts slow start from a small window.

| RTT | Phase | cwnd at start of RTT (segments) | Event |
|---|---|---|---|
| 1 | Slow start | 10 | — |
| 2 | Slow start | 20 | — |
| 3 | Slow start | 40 | — |
| 4 | Slow start | 80 | Triple duplicate ACK |
| 5 | Congestion avoidance | 40 | Window halved, ssthresh = 40 |
| 6 | Congestion avoidance | 41 | +1 per RTT |
| 7 | Congestion avoidance | 42 | — |

The resulting "sawtooth" of slow climbs and sudden halvings is the signature of loss-based congestion control.

### Modern algorithms

- **CUBIC** is the default on Linux, Windows and macOS. It grows `cwnd` as a cubic function of time since the last loss, recovering quickly to the previous peak and probing carefully around it. It performs better than Reno on high-bandwidth, long-distance paths.
- **BBR** (Bottleneck Bandwidth and RTT), from Google, does not treat loss as the main signal. It estimates the path's bottleneck bandwidth and minimum RTT and paces packets to match. It keeps queues short and performs well on lossy links such as mobile networks. Linux has shipped it since 4.9 (2016), selectable with `net.ipv4.tcp_congestion_control=bbr`.

### Why this matters to backend engineers

Slow start means **a new connection is slow for its first few round trips**. A 100 KB response on a fresh connection with a 10-segment initial window needs about four RTTs to deliver, while the same response on a warm, pooled connection may need one. This is another reason connection reuse matters, and why HTTP/2's single long-lived connection helps. Linux also resets `cwnd` after a connection sits idle (`tcp_slow_start_after_idle`, on by default), so long-lived but bursty connections pay slow start repeatedly; some high-throughput services disable it. See [[c4-network-performance]].

## TIME_WAIT & Ephemeral-Port Exhaustion {#c4-time-wait}

**TIME_WAIT** is the state the active closer of a TCP connection stays in after the final ACK, before the connection is fully forgotten. It lasts for twice the **Maximum Segment Lifetime (MSL)**, the longest a segment is assumed to survive in the network. RFC 793 suggested an MSL of 2 minutes (so 4 minutes of TIME_WAIT); Linux hard-codes TIME_WAIT at 60 seconds, and Windows defaults to 120 seconds.

### Why it exists

It has two jobs.

**Resend the final ACK if it is lost.** If the last ACK of the close does not arrive, the peer in `LAST_ACK` retransmits its FIN. The active closer must still remember the connection to answer it; otherwise it would reply with RST and the peer would report an error on an otherwise clean close.

**Keep old segments out of new connections.** A delayed segment from a closed connection could arrive just after a new connection with the *same five-tuple* opens, and if its sequence number happened to fall in the new window it would be accepted as data. Holding the five-tuple for two segment lifetimes lets any stragglers die first.

### When it becomes a problem

TIME_WAIT costs very little memory: Linux keeps a small structure, not the full socket. The real cost is that the **five-tuple cannot be reused** while it lasts. On the server side this rarely matters, because every client has a different address or port. It matters on a client that opens many short connections to **one** destination, such as an application server calling a single database or backend through a proxy.

The arithmetic: the destination address and port are fixed, and the client's address is fixed, so only the source port varies. Linux's default ephemeral range of 32768–60999 gives 28,232 ports. With a 60-second TIME_WAIT, the client can open at most about 28,232 / 60 ≈ **470 new connections per second** to that destination sustainably. Exceed it and `connect` fails with `EADDRNOTAVAIL` ("Cannot assign requested address"), which in Java surfaces as `BindException` or `NoRouteToHostException` depending on the platform.

### Fixes, from best to worst

1. **Reuse connections.** Keep-alive and connection pools mean you open dozens of connections, not thousands per second. This solves the problem at its root. See [[c4-connection-pooling]] and [[c4-httpclient-pooling]].
2. **Let the server close first**, where the protocol allows, so the TIME_WAIT lands on the side with many distinct peers. HTTP/1.1 servers often close idle keep-alive connections, which does this naturally.
3. **Widen the ephemeral port range** or add more source addresses or destination ports, which raises the ceiling linearly.
4. **`net.ipv4.tcp_tw_reuse`** on Linux lets a new *outgoing* connection reuse a TIME_WAIT five-tuple when TCP timestamps prove the old segments are older. It is reasonably safe for clients.

Avoid the old advice to enable `tcp_tw_recycle`: it broke clients behind NAT and was removed in Linux 4.12. Also avoid shrinking TIME_WAIT by aborting with RST (`SO_LINGER` zero), which discards unsent data and hides real errors. `SO_REUSEADDR` on a *server* socket is a different matter: it only lets a restarted server bind its port while old connections sit in TIME_WAIT, and every server should set it.

> [!INTERVIEW] "We see 30,000 sockets in TIME_WAIT. Is that a problem?"
> Not by itself: it is the normal result of being the active closer, and each entry is cheap. It becomes a problem only if connects start failing because one destination's five-tuples are used up. The right first fix is connection reuse, not kernel tuning.

## SYN Queue, Accept Queue & Backlog {#c4-syn-accept-backlog}

When a server calls `listen`, the kernel starts completing handshakes for it. Connections pass through two queues on the way to the application:

- The **SYN queue** (incomplete connection queue) holds connections that received a SYN and were sent a SYN-ACK, but whose final ACK has not arrived. They are in `SYN_RECEIVED`.
- The **accept queue** (complete connection queue) holds connections whose handshake has finished. They are `ESTABLISHED` and waiting for the application to call `accept`.

The **backlog** argument to `listen` sets the accept queue's maximum length. Java's `new ServerSocket(port)` uses 50 unless you pass another value; Spring Boot's embedded Tomcat uses its `accept-count` setting (100 by default). On Linux, the kernel silently caps the backlog at `net.core.somaxconn`, which defaulted to 128 until Linux 5.4 and is 4096 since. So a backlog of 1000 on an older kernel is really 128.

### What happens when the accept queue is full

If the application is slow to call `accept`, for example because all its worker threads are busy and the acceptor is blocked, the accept queue fills. On Linux, when the client's final ACK arrives and there is no room, the server **ignores the ACK** (by default, `tcp_abort_on_overflow = 0`). The connection stays half-open; the server retransmits its SYN-ACK, hoping room appears. Meanwhile the client believes the connection is established, sends its request, and waits. Users see requests that hang for a second or more and then either succeed or time out, rather than a clean error.

You can see this on Linux. For a listening socket, `ss -ltn` shows the current accept-queue length in `Recv-Q` and the backlog limit in `Send-Q`. The counters `ListenOverflows` and `ListenDrops` in `nstat` or `netstat -s` ("times the listen queue of a socket overflowed") count overflow events. A `Recv-Q` sitting at its limit is a clear diagnosis: the application is not accepting fast enough.

### The SYN queue and SYN floods

The SYN queue is the target of a **SYN flood** attack: an attacker sends many SYNs from forged addresses and never completes the handshake, filling the queue so that real clients are turned away. Linux defends with **SYN cookies** (`net.ipv4.tcp_syncookies = 1`, the default): when the queue is full, the server encodes the connection's details into the ISN of its SYN-ACK and stores nothing. A genuine client's ACK returns that number, from which the server reconstructs the connection. The cost is that some TCP options, such as window scaling, may be lost for those connections on older kernels. See [[c4-ddos-syn-flood]].

### What to do about overflow

Raising the backlog only buys a buffer for short bursts. If the application is permanently slower than the arrival rate, a longer queue just means longer waits. The real fixes are accepting faster (a dedicated acceptor thread, non-blocking I/O, or virtual threads, [[c3-virtual-threads]]), adding capacity, or shedding load deliberately at a load balancer with a clear error.

## Nagle, Delayed ACK & TCP_NODELAY {#c4-nagle-delayed-ack}

Two old optimisations, each sensible alone, can together add a fixed delay of tens of milliseconds to request/response traffic. Recognising that delay is a classic debugging skill.

### Nagle's algorithm

Sending a 1-byte payload costs 40 bytes of TCP and IP headers. In 1984, terminals sent one keystroke per packet, and networks filled with these "tinygrams". **Nagle's algorithm** (RFC 896) fixed this with a simple rule: **while any sent data is still unacknowledged, hold back new small segments** and combine them; send them once the outstanding ACK arrives or once a full-size segment's worth has accumulated. Large writes go out immediately; it is only small writes behind unacknowledged data that wait.

### Delayed ACK

Receivers also save packets. Rather than ACK every segment at once, a receiver using **delayed ACK** (RFC 1122) waits briefly, hoping to piggyback the ACK on a response it is about to send, or to ACK two segments with one. It must ACK at least every second full-size segment, and within 500 ms. Linux's delay is dynamic, typically up to about 40 ms; Windows uses 200 ms.

### The interaction

Consider a client that sends a request as two writes: a small header, then a small body. Then it waits for the response.

1. The header goes out immediately: nothing is unacknowledged yet.
2. The body is small and the header is unacknowledged, so **Nagle holds it**.
3. The server receives the header but cannot respond until it has the body. It has nothing to piggyback on, so **delayed ACK waits** for its timer.
4. After the delayed-ACK timer (around 40 ms on Linux, 200 ms on Windows) the server sends a bare ACK.
5. Only now does Nagle release the body. The server responds.

Each side is waiting for the other, and the stall ends only when a timer fires. The symptom is unmistakable: latency of a request that should take 1 ms sits at almost exactly 40 ms (or 200 ms), regardless of load.

### The fix

Write each message in a single call. Buffering the header and body together, for example with a `BufferedOutputStream` and one `flush()`, avoids the problem without changing TCP. Where a protocol must send small messages and latency matters, disable Nagle with the **`TCP_NODELAY`** option: `socket.setTcpNoDelay(true)`, as shown in `TcpOptions.java` above. In Java it is off (Nagle on) by default, but most latency-sensitive libraries turn it on: Netty, gRPC, Redis and PostgreSQL drivers, and Tomcat's connectors all set `TCP_NODELAY`. With it on, every write becomes a segment immediately, so many tiny writes do become many tiny packets; batching your own writes then becomes your job.

Linux also offers `TCP_CORK` and `TCP_QUICKACK`, which give finer control, but they are not exposed through standard Java socket options.

## MTU, MSS & Path MTU Discovery {#c4-mtu-mss-pmtud}

Every network link has a **Maximum Transmission Unit (MTU)**: the largest IP packet, headers included, that it can carry in one frame. Standard Ethernet's MTU is 1500 bytes. Tunnels and VPNs that wrap packets in extra headers have smaller MTUs; data-centre networks often use **jumbo frames** with an MTU of 9000.

TCP's **Maximum Segment Size (MSS)** is the largest *payload* a TCP segment may carry. It is derived from the MTU by subtracting the headers:

- IPv4: 1500 − 20 (IP header) − 20 (TCP header) = **1460 bytes**
- IPv6: 1500 − 40 − 20 = **1440 bytes**

Each side announces its MSS in its SYN, based on its own interface MTU, and each sender uses the smaller of the two. TCP options such as timestamps take 12 more bytes from each segment, which is why packet captures often show 1448-byte payloads.

### The path problem

The MSS only reflects the two endpoints' local links. Somewhere in the middle, the path may cross a link with a smaller MTU: a VPN, a PPPoE DSL line (MTU 1492), or a cloud overlay network. The smallest MTU along the path is the **path MTU**. A packet larger than a link's MTU must either be split into **fragments** or dropped.

TCP avoids fragmentation, which is inefficient and fragile, using **Path MTU Discovery (PMTUD)** (RFC 1191 for IPv4, RFC 8201 for IPv6). The sender sets the **Don't Fragment (DF)** bit on every packet. A router that cannot forward a packet without fragmenting it drops the packet and sends back an ICMP "Fragmentation Needed" message (ICMPv6 "Packet Too Big") containing the smaller MTU. The sender lowers its segment size and retransmits. IPv6 routers never fragment, so PMTUD is mandatory there.

### The black hole

PMTUD depends on those ICMP messages getting back. Many firewalls block all ICMP in the name of security. Then the big packets are dropped silently and the sender never learns why. This is a **PMTU black hole**, and its symptom is distinctive:

- The TCP handshake succeeds (SYNs are tiny).
- Small requests and responses work.
- Any transfer that needs a full-size segment hangs, then times out. A web page's HTML may load but a large image never does; `ssh` connects but `scp` of a big file stalls; small API responses work and large ones fail, often only over the VPN.

Fixes, in order of preference: allow ICMP type 3 code 4 (and ICMPv6 Packet Too Big) through firewalls; have the tunnel or router rewrite the MSS in passing SYNs to fit the tunnel (**MSS clamping**, common on VPN gateways and cloud network appliances); or enable **Packetization Layer PMTUD** (RFC 4821), which probes with increasing segment sizes and does not depend on ICMP. Linux enables it automatically after detecting a black hole when `net.ipv4.tcp_mtu_probing` is set to 1. See [[c4-icmp]] and [[c4-vpn-tunnels]].

> [!TIP] A quick test for MTU problems
> `ping -M do -s 1472 host` on Linux (`ping -D -s 1472 host` on macOS) sends a 1500-byte packet with DF set. If it fails but `-s 1400` works, something on the path has a smaller MTU, and if you get no error message at all, ICMP is being filtered.

## How it works internally

For each connection, the kernel keeps a **Transmission Control Block**: the five-tuple, the current state, the next sequence numbers to send and expect, `cwnd`, `ssthresh`, `rwnd`, RTT estimates and timers, and pointers into a send buffer and a receive buffer.

A Java `write` copies bytes into the send buffer and returns. The kernel sends from that buffer as fast as `min(cwnd, rwnd)` allows, cutting it into MSS-sized segments and keeping each byte until it is acknowledged. If the send buffer is full, because the peer is slow or the network is congested, `write` blocks. That is backpressure reaching your thread.

On receive, segments are placed in the receive buffer by sequence number. Only the contiguous prefix is readable. Each ACK reports the next expected byte and the remaining buffer space as the window. A Java `read` copies from the contiguous prefix; if it is empty, `read` blocks until data or FIN arrives, or until `setSoTimeout` expires with `SocketTimeoutException`.

Timers run underneath: retransmission, delayed ACK, keepalive (if enabled), zero-window probe, FIN_WAIT_2 and TIME_WAIT. Nearly every behaviour in this lesson is one of these timers or one of these windows.

## In real systems

- **Timeouts at every layer.** A connect timeout covers the handshake; a read timeout (`SO_TIMEOUT`) covers waiting for bytes; neither covers a total request deadline. Set all three in HTTP clients and drivers. See [[c4-httpclient-timeouts]] and [[c4-timeouts-retries-jitter]].
- **Idle connection death.** NAT gateways and load balancers drop idle flows, typically after 350 seconds on AWS NAT gateways. Pools should validate or expire connections more often than that.
- **Graceful shutdown.** A server that is draining should stop accepting, finish in-flight requests, then close, so clients see FINs rather than RSTs. See [[c4-health-readiness-draining]].
- **Packet captures.** `tcpdump` and Wireshark show every flag, sequence number and window; retransmissions, zero windows and RSTs are visible directly. See [[c4-tcpdump-wireshark]].

## Trade-offs and alternatives

TCP's guarantees cost a handshake round trip, slow start on every new connection, head-of-line blocking when one segment is lost, and per-connection kernel state. Those costs are why connection reuse is the single most effective TCP optimisation, why HTTP/2 multiplexes over one connection, and why HTTP/3 moved to QUIC, which keeps reliability and congestion control but removes cross-stream blocking and merges the TLS handshake ([[c4-quic-overview]]). For workloads where stale data is worthless, UDP with application-level logic remains the alternative.

## Common mistakes

- **Leaking sockets, leaving them in CLOSE_WAIT.** Always close responses and streams in try-with-resources; a growing CLOSE_WAIT count is your application's bug.
- **Opening a new connection per request.** Pays the handshake and slow start every time and burns ephemeral ports. Use a pool.
- **Tuning TIME_WAIT instead of fixing connection churn.** Kernel tweaks raise a ceiling; reuse removes the problem.
- **Writing a message in several small calls without `TCP_NODELAY`.** Produces the 40 ms Nagle/delayed-ACK stall. Buffer and flush once.
- **Setting a backlog of 10,000 and expecting it to help.** It is capped by `somaxconn` and only absorbs bursts. Accept faster.
- **Blocking all ICMP.** Breaks Path MTU Discovery and causes large transfers to hang.
- **Treating "connection reset" as random.** It has a cause: an idle-timeout middlebox, a peer that closed with unread data, or a restarted server.

## Interview perspective

**"Walk me through the TCP handshake and why it has three steps."** Describe SYN, SYN-ACK, ACK with sequence numbers, and say that each side must announce its ISN and see it acknowledged; two messages would leave the server unsure the client received its ISN. Mention options negotiated (MSS, window scale, SACK) and the one-RTT cost.

**"How does TCP guarantee delivery?"** Sequence numbers per byte, cumulative ACKs, retransmission on timeout or three duplicate ACKs, receiver reordering and duplicate discarding. A strong answer adds SACK and that an ACK confirms kernel receipt, not application processing.

**"Difference between flow control and congestion control?"** Flow control: receiver-advertised window protecting the receiver's buffer. Congestion control: sender's estimated window protecting the network, grown by slow start and AIMD or CUBIC, cut on loss. The sender uses the minimum.

**"Our service gets 'Cannot assign requested address' under load."** Ephemeral-port exhaustion from TIME_WAIT on outgoing connections to one destination. Do the arithmetic (about 28,000 ports / 60 s), then propose connection pooling first.

**"Requests take exactly 40 ms on Linux."** Nagle plus delayed ACK. Combine writes or set `TCP_NODELAY`.

```quiz
Q: A client sends segments with sequence numbers 1001, 1501, 2001 and 2501, each 500 bytes. The segment starting at 1501 is lost. What acknowledgement number does the receiver send after receiving the segment starting at 2501?
- [ ] 3001
- [ ] 2001
- [x] 1501
> TCP acknowledgements are cumulative: they name the next byte the receiver needs in order. Byte 1501 is still missing, so every ACK says 1501 until it arrives, however much later data is buffered. These duplicate ACKs are what trigger fast retransmit. 3001 is only correct after the gap is filled.
```

```quiz
Q: A service shows thousands of sockets in CLOSE_WAIT that never go away. What is the most likely cause?
- [ ] The network is dropping FIN segments
- [x] The application received the peer's FIN but never closed its own socket
- [ ] TIME_WAIT is set too long in the kernel
> CLOSE_WAIT means the peer has closed and the local TCP has acknowledged it; the state ends only when the local application calls close. A permanent build-up is a socket leak in application code. TIME_WAIT is a different state on the active closer and does expire on its own.
```

```quiz
Q: Over a VPN, SSH logins work but copying a large file hangs. Small API calls succeed but large responses never arrive. What is the most likely cause?
- [ ] The receive window is too small
- [ ] Nagle's algorithm is delaying the data
- [x] A Path MTU black hole: full-size packets are dropped and the ICMP error is filtered
> Small packets fit through the tunnel's smaller MTU; full-size ones do not. Path MTU Discovery relies on an ICMP "Fragmentation Needed" message, and if a firewall blocks it the sender never shrinks its segments. A small window would slow transfers, not hang them, and Nagle adds tens of milliseconds, not indefinite stalls.
```

## Practice

1. Run `ss -tan state time-wait | wc -l` (Linux) while a script opens and closes 1,000 connections to a local server. Then repeat with one reused connection and compare.
2. Write a Java client that sends a 5-byte header and a 5-byte body as two `write` calls to a server that replies only after reading 10 bytes. Measure the round-trip time with `TCP_NODELAY` off and on, on Linux, and explain the difference.
3. Start a `ServerSocket` with a backlog of 5 that never calls `accept`. Open 20 client connections with a 3-second connect timeout and record which succeed, which hang and why. Inspect `ss -ltn` meanwhile.
4. Calculate the minimum receive window needed to sustain 500 Mbit/s across an 80 ms path, and whether TCP without window scaling could do it.

## Quick revision {#quick-revision}

- Handshake: SYN (seq x) → SYN-ACK (seq y, ack x+1) → ACK (ack y+1). Random ISNs. Negotiates MSS, window scale, SACK, timestamps. Costs 1 RTT. Kernel completes it after `listen`.
- Close: FIN per direction, four segments; active closer goes FIN_WAIT_1 → FIN_WAIT_2 → TIME_WAIT; passive closer CLOSE_WAIT → LAST_ACK. FIN reads as `-1`. RST aborts: refused port, unknown connection, unread data on close, middlebox timeout. Stuck CLOSE_WAIT = your leak.
- Reliability: per-byte sequence numbers, cumulative ACK = next byte expected, retransmit on RTO (doubling backoff) or 3 duplicate ACKs; SACK reports blocks; receiver reorders and drops duplicates. ACK ≠ application processed.
- Flow control: receiver's `rwnd` in every ACK; zero window stops sender; throughput ≤ window / RTT; window scale for BDP > 64 KiB.
- Congestion control: sender's `cwnd`; slow start doubles per RTT from 10 segments to `ssthresh`; then +1 per RTT; halve on triple dup ACK; restart on timeout. CUBIC default; BBR model-based. In flight ≤ min(cwnd, rwnd).
- TIME_WAIT: active closer, 2 × MSL (Linux 60 s). Protects final ACK and new connections. Port exhaustion ≈ 28,232 / 60 ≈ 470 conn/s to one destination. Fix with pooling; `tcp_tw_reuse` for clients; never `tcp_tw_recycle`.
- Backlog: SYN queue (half-open) and accept queue (complete). Backlog capped by `somaxconn` (128 before Linux 5.4, 4096 after). Full accept queue → ACK ignored, clients hang. SYN cookies defend floods.
- Nagle holds small writes while data unacked; delayed ACK waits ~40 ms (Linux) / 200 ms (Windows). Together: fixed stalls. Fix: single write per message or `TCP_NODELAY`.
- MSS = MTU − IP − TCP headers (1460 IPv4, 1440 IPv6 on 1500 MTU). PMTUD uses DF + ICMP; blocked ICMP = black hole (handshake works, big transfers hang). Fix: allow ICMP, MSS clamping, PLPMTUD.

## Key takeaways {#key-takeaways}

- TCP builds a reliable, ordered byte stream from unreliable packets by numbering bytes, acknowledging them cumulatively and retransmitting what is not confirmed.
- Two windows limit the sender: the receiver's advertised window (flow control) and the sender's congestion window (congestion control).
- New connections are expensive: a handshake round trip plus slow start. Reusing connections is the most effective TCP optimisation.
- Connection states diagnose real problems: CLOSE_WAIT build-up is an application leak, TIME_WAIT build-up on clients means connection churn, a full accept queue means the server cannot accept fast enough.
- Fixed 40 ms latencies point to Nagle and delayed ACK; transfers that hang only when large point to an MTU black hole.
