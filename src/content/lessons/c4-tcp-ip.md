---
summary: TCP/IP is the family of protocols the Internet runs on, organised in layers that each solve one part of getting data from a program on one machine to a program on another. You will learn the OSI and TCP/IP layer models, how they compare, how data is wrapped into segments, packets and frames on the way down, and what IP, TCP and UDP each contribute.
difficulty: beginner
minutes: 50
objectives:
  - Explain why network software is split into layers and what each layer of the OSI model is responsible for
  - Map real protocols (HTTP, TLS, TCP, UDP, IP, Ethernet) onto the TCP/IP model
  - Compare the OSI and TCP/IP models and explain why both are still used
  - Trace encapsulation of an HTTP request into a segment, packet and frame, and calculate header overhead
  - Distinguish what IP, TCP and UDP guarantee, including ports and the TCP handshake
---

## Introduction

When your Java service calls `httpClient.send(request, ...)`, a few hundred bytes of text leave your program and, tens of milliseconds later, arrive in a program on a machine you have never seen, across networks run by companies you have never heard of. Along the way they cross copper, fibre and perhaps radio; routers forward them without understanding HTTP; some may be lost and resent. Your code saw none of it.

That is possible because networking software is built in **layers**. Each layer solves one problem — "deliver this to the right program", "get this to the right machine", "get this across this one cable" — and relies on the layer below without knowing how it works. The set of protocols the Internet uses for this is called **TCP/IP**, after its two most important members: the **Internet Protocol (IP)**, which moves packets between machines, and the **Transmission Control Protocol (TCP)**, which turns those unreliable packets into a reliable stream of bytes between two programs.

This lesson teaches the two layer models engineers use to talk about networks — the seven-layer **OSI model** and the four-layer **TCP/IP model** — how they relate, and how data is wrapped (encapsulated) as it moves down the layers. These models are the map for the rest of the networking module: every later topic, from DNS to TLS to load balancers, is described by the layer it works at.

## Before you start

- **Networking fundamentals** — what a network, LAN, WAN, latency and bandwidth are. See [[c4-networking-basics]].
- **Bytes and hexadecimal** — headers are described in bytes; a little familiarity with binary sizes helps.
- **Basic Java** — for one small worked example.

## The intuition

Imagine sending a contract from your office in Berlin to a client in Toronto. You write the letter (the application's message). Your assistant puts it in an envelope addressed to the client's company and department (the transport layer: which *program* should get it). The mailroom puts that envelope in a courier pouch addressed to the Toronto building (the network layer: which *machine*). The courier puts the pouch on a van, then a plane, then another van; each vehicle only needs to know the next stop (the link layer: one hop at a time).

At each step a wrapper is added with just the information that step needs, and at the other end each wrapper is removed by its counterpart: the Toronto mailroom opens the pouch, the department receives the envelope, the client reads the letter. The van driver never reads the contract. That is **layering** and **encapsulation**.

The analogy stops working in one place: a real network message is not wrapped once for the whole journey at the bottom layer. The link-layer wrapper (the van) is replaced at every router, while the network and transport wrappers stay intact end to end. Hold on to that; it is the most important detail in [[c4-encapsulation]].

## Why layers?

Without layers, every application would need to know about every kind of cable, radio and router. A browser would need code for Ethernet, Wi-Fi, 5G and fibre. Layering gives three benefits:

- **Separation of concerns.** Each layer has one job and a clear interface to the layers next to it.
- **Interchangeability.** You can replace one layer without touching the others. HTTP runs unchanged over Wi-Fi or Ethernet; the same Ethernet carries HTTP, SSH and database traffic.
- **Peer communication.** Each layer on one machine effectively "talks" to the same layer on the other machine using that layer's protocol, by adding a header the peer will read. TCP on your laptop talks to TCP on the server; neither cares how IP got the data there.

The cost is some overhead — every layer adds a header — and occasional leaks, where a lower layer's behaviour (packet loss, a small Maximum Transmission Unit) shows through to higher layers as latency or failures.

## OSI seven-layer model {#c4-osi-model}

The **Open Systems Interconnection (OSI) model** is a reference model published by the International Organization for Standardization (ISO) in 1984. It divides network communication into **seven layers**, numbered from the physical wire (1) up to the application (7). OSI was designed alongside a family of protocols meant to replace TCP/IP; those protocols lost, but the model survived as the standard *vocabulary* — which is why engineers say "a layer 7 load balancer" or "that's a layer 2 problem".

A common mnemonic from layer 1 up is "**P**lease **D**o **N**ot **T**hrow **S**ausage **P**izza **A**way": Physical, Data link, Network, Transport, Session, Presentation, Application.

### Layer 1 — Physical

The **physical layer** moves raw **bits** over a medium: voltages on copper, pulses of light in fibre, radio waves for Wi-Fi. It defines connectors, cable types, signal encoding and bit rates. It knows nothing about addresses or messages. Cables, connectors, repeaters and hubs live here. Topics: [[c4-physical-layer]], [[c4-transmission-media]].

### Layer 2 — Data link

The **data link layer** delivers **frames** between devices on the *same* local network — one hop. It adds hardware addresses (**MAC addresses**, 48-bit identifiers burned into each network interface, such as `3c:22:fb:12:9a:01`) and an error check so a corrupted frame can be detected and dropped. Ethernet and Wi-Fi (IEEE 802.11) are layer 2 protocols, and **switches** are layer 2 devices: they read MAC addresses to forward frames within a LAN. Topics: [[c4-ethernet-data-link]], [[c4-mac-addressing]].

### Layer 3 — Network

The **network layer** delivers **packets** from the source machine to the destination machine across *many* networks. It provides logical addresses (**IP addresses**, such as `203.0.113.10` or `2001:db8::1`) and **routing**: each router looks at the destination IP address and picks the next hop. IP is the layer 3 protocol of the Internet; ICMP (used by `ping`) also lives here. IP is **best effort**: packets can be lost, duplicated or arrive out of order, and IP does not fix that. Topics: [[c4-ip-addressing]], [[c4-routing-nat]].

### Layer 4 — Transport

The **transport layer** delivers data between *programs* (processes), not just machines. It adds **port numbers** so the operating system knows which socket — and so which program — should get the data: port 443 for an HTTPS server, 5432 for PostgreSQL. The two main protocols differ sharply:

- **TCP** provides a reliable, ordered **byte stream**: it numbers bytes, acknowledges them, resends lost ones, reorders them, and controls how fast it sends (flow and congestion control). Its unit is the **segment**.
- **UDP** provides just ports and a checksum on top of IP: no connection, no retransmission, no ordering. Its unit is the **datagram**. DNS queries, video calls and QUIC (the base of HTTP/3) use UDP.

Topics: [[c4-transport-layer]], [[c4-tcp]], [[c4-udp]], [[c4-tcp-vs-udp]], [[c4-ports-sockets]].

### Layer 5 — Session

The **session layer**, in OSI's design, manages long-lived dialogues between applications: opening, closing, checkpointing and resuming them. In TCP/IP there is no separate session protocol; these jobs are done by the application or by TLS (for example, TLS session resumption, [[c4-tls-resumption]]). You will rarely hear "layer 5" in practice.

### Layer 6 — Presentation

The **presentation layer** handles how data is represented: character encodings, serialisation formats and, in OSI's design, encryption and compression. In real stacks these are again done inside the application — JSON or Protocol Buffers encoding, gzip compression — or by TLS. TLS is often loosely placed at layer 6, or "between 4 and 7", because it does not fit OSI neatly.

### Layer 7 — Application

The **application layer** is where protocols that applications use directly live: HTTP, DNS, SMTP for email, SSH, and database wire protocols. It defines the meaning of messages — "`GET /orders/42` means fetch order 42". It is not the application itself; your Spring controller *uses* HTTP, which is the layer 7 protocol.

| # | Layer | Unit of data | Addresses | Examples | Devices |
|---|---|---|---|---|---|
| 7 | Application | message / data | URLs, hostnames | HTTP, DNS, SMTP, SSH | L7 load balancer, API gateway |
| 6 | Presentation | data | — | encodings, (TLS, loosely) | — |
| 5 | Session | data | — | (session handling) | — |
| 4 | Transport | segment (TCP) / datagram (UDP) | ports | TCP, UDP | L4 load balancer, firewalls |
| 3 | Network | packet | IP addresses | IPv4, IPv6, ICMP | router |
| 2 | Data link | frame | MAC addresses | Ethernet, Wi-Fi | switch, access point |
| 1 | Physical | bits | — | cables, radio, fibre | hub, repeater, cable |

> [!TIP] Why the layer numbers matter at work
> "Layer 4" and "layer 7" come up constantly with load balancers. A layer 4 balancer sees only IP addresses and ports and forwards connections; a layer 7 balancer understands HTTP and can route by path or header. See [[c4-l4-vs-l7-lb]].

## TCP/IP model {#c4-tcpip-model}

The **TCP/IP model** (also called the Internet model or the Internet protocol suite) describes how the Internet's protocols are actually organised. It came from the protocols themselves — developed in the 1970s for ARPANET and standardised in RFC 1122 (1989) — rather than from a committee designing a model first. It has **four layers**.

### Link layer

The **link layer** covers everything needed to move data across one local link: framing, MAC addresses, and the physical medium. It combines OSI layers 1 and 2. Ethernet and Wi-Fi live here. RFC 1122 deliberately says little about it, because IP is designed to run over any link technology.

### Internet layer

The **internet layer** is IP: addressing and routing packets from source host to destination host, possibly across many networks. It matches OSI layer 3. IPv4 (32-bit addresses) and IPv6 (128-bit addresses) are here, along with ICMP. The design idea that made the Internet work is that **IP is the only thing every network must agree on** — sometimes drawn as an hourglass with IP at the narrow waist: many applications above, many link technologies below, one protocol in the middle.

### Transport layer

The **transport layer** is TCP and UDP (and the less common SCTP), matching OSI layer 4. It turns host-to-host delivery into process-to-process delivery using ports. A connection is identified by a **4-tuple**: source IP, source port, destination IP, destination port — which is how one server on port 443 can hold thousands of client connections at once.

### Application layer

The **application layer** covers OSI layers 5, 6 and 7. HTTP, DNS, TLS, SMTP, SSH, gRPC and database protocols all live here. Encoding, compression, encryption and session handling happen inside these protocols or the application.

Some textbooks draw a five-layer "hybrid" model — physical, data link, network, transport, application — splitting the link layer into two, because hardware engineers care about the difference. Both are common; the four-layer version follows RFC 1122.

### What each layer guarantees

The most useful thing to know about the TCP/IP model is what each layer does and *does not* promise:

| Layer | Delivers to | Guarantees | Does not guarantee |
|---|---|---|---|
| Application (HTTP) | the application | message meaning | — (relies on transport) |
| Transport — TCP | a process (port) | ordered, reliable byte stream; flow and congestion control | message boundaries, timing |
| Transport — UDP | a process (port) | checksum on each datagram | delivery, order, no duplicates |
| Internet (IP) | a host (IP address) | best-effort forwarding | delivery, order, no duplicates |
| Link (Ethernet) | next device on the link | error detection per frame | anything beyond one hop |

Two points here cause real bugs. First, **TCP is a byte stream, not a message stream**: if the sender writes 100 bytes then 200 bytes, the receiver may read 300 bytes at once, or 50 and then 250. Protocols on top of TCP must mark where messages end — HTTP uses headers like `Content-Length` ([[c4-stream-vs-message]], [[c4-framing]]). Second, TCP's "reliable" means it keeps retrying *while the connection is alive*; if the connection breaks, data you wrote may never have arrived, and only an application-level acknowledgement tells you.

### TCP connections in brief

Before TCP sends data, it opens a connection with the **three-way handshake**: the client sends a **SYN** with its initial sequence number, the server replies **SYN-ACK** with its own number and an acknowledgement of the client's, and the client sends **ACK**. Both sides now know the other is reachable and which byte numbers to expect. That costs one round trip before the first byte of the request, and TLS adds at least one more — a reason connections are reused ([[c4-keep-alive]], [[c4-connection-pooling]]).

```mermaid title="TCP three-way handshake, then data"
sequenceDiagram
  participant C as Client
  participant S as Server
  C->>S: SYN (seq=x)
  S->>C: SYN-ACK (seq=y, ack=x+1)
  C->>S: ACK (ack=y+1)
  Note over C,S: Connection established
  C->>S: Data, e.g. HTTP request
```

Closing uses FIN and ACK from each side, and the side that closes first waits in **TIME_WAIT** for twice the Maximum Segment Lifetime (on Linux, a fixed 60 seconds) so that stray old segments cannot confuse a new connection with the same 4-tuple. A client that opens and closes many short connections can pile up TIME_WAIT sockets and run out of ephemeral ports — another reason to reuse connections. The full details are in [[c4-tcp-handshake]], [[c4-tcp-termination]] and [[c4-time-wait]].

## OSI vs TCP/IP {#c4-osi-vs-tcpip}

The OSI and TCP/IP models describe the same thing — how network communication is divided into layers — but they come from different places and are used for different purposes. OSI is a seven-layer **reference model** designed before its protocols; TCP/IP is a four-layer description of the **protocols the Internet actually uses**, written after they worked.

```mermaid title="How the layers line up"
flowchart LR
  subgraph OSI
    A7["7 Application"]
    A6["6 Presentation"]
    A5["5 Session"]
    A4["4 Transport"]
    A3["3 Network"]
    A2["2 Data link"]
    A1["1 Physical"]
  end
  subgraph TCPIP["TCP/IP"]
    T4["Application"]
    T3["Transport"]
    T2["Internet"]
    T1["Link"]
  end
  A7 --- T4
  A6 --- T4
  A5 --- T4
  A4 --- T3
  A3 --- T2
  A2 --- T1
  A1 --- T1
```

| Aspect | OSI | TCP/IP |
|---|---|---|
| Layers | 7 | 4 (5 in some textbooks) |
| Origin | ISO standard, 1984, designed top-down | ARPANET protocols, 1970s; RFC 1122, 1989 |
| Model or protocols first | model first, protocols later (mostly unused) | protocols first, model describes them |
| Session and presentation | separate layers | folded into application |
| Physical and data link | separate layers | combined into link layer |
| Used today for | vocabulary ("L2", "L4", "L7"), teaching, troubleshooting | describing and implementing real Internet software |

### Why both survive

**TCP/IP won as implementation.** Every operating system ships a TCP/IP stack; when you open a `Socket` in Java you are using the transport layer of that stack. OSI's own protocols are almost gone.

**OSI won as vocabulary.** Its finer split is useful for talking about problems and devices. "Layer 1" (a bad cable), "layer 2" (switching, VLANs), "layer 3" (routing, IP), "layer 4" (ports, TCP), and "layer 7" (HTTP) are standard terms. Note the trap: these numbers are *OSI* numbers. In TCP/IP's four layers, transport is the third layer from the bottom, yet nobody calls TCP "layer 3". When someone says "layer 3", they mean IP.

### Where the models do not fit reality

Neither model is a perfect description, and it is fine to say so in an interview:

- **TLS** encrypts application data and runs over TCP. It has features of OSI layers 5 and 6, but in TCP/IP it is part of the application layer.
- **QUIC** runs over UDP but provides reliable streams, congestion control and built-in TLS 1.3 — transport-layer jobs, implemented in user space above another transport protocol ([[c4-quic-overview]]).
- **ARP**, which finds the MAC address for an IP address on a LAN, sits between layers 2 and 3 ([[c4-arp-ndp]]).
- **Tunnels and VPNs** put whole IP packets inside other packets, so the same layer appears twice.

The models are maps. They are good for locating a problem, not laws the protocols must obey.

### Using the layers to debug

A practical use of the layer vocabulary is **bottom-up troubleshooting** ([[c4-layered-debugging]]). When "the API is down", work up the stack: is the link up (layer 1–2)? Can you reach the IP — does `ping` or `traceroute` work (layer 3)? Can you open a TCP connection to the port — `nc -vz host 443` (layer 4)? Does the TLS handshake succeed? Does HTTP return the expected status (layer 7)? The first layer that fails tells you which team or tool to look at.

## Encapsulation: data, segment, packet and frame {#c4-encapsulation}

**Encapsulation** is how data travels through the layers: on the way down the sending machine's stack, each layer takes the data from the layer above, treats it as an opaque **payload**, and adds its own **header** (and sometimes a trailer) carrying the information its peer layer needs. On the receiving side, **decapsulation** reverses it: each layer reads and removes its header and hands the payload up. The unit of data at each layer has its own name — together they are called **Protocol Data Units (PDUs)**.

| Layer (TCP/IP) | PDU name | What is added | Key fields |
|---|---|---|---|
| Application | data / message | HTTP headers and body (inside the data) | method, path, `Host`, `Content-Length` |
| Transport | **segment** (TCP) or **datagram** (UDP) | TCP header, 20–60 bytes (UDP: 8 bytes) | source and destination ports, sequence and acknowledgement numbers, flags, window, checksum |
| Internet | **packet** | IPv4 header, 20–60 bytes (IPv6: 40 bytes fixed) | source and destination IP, TTL, protocol number (6 = TCP, 17 = UDP) |
| Link | **frame** | Ethernet header 14 bytes + 4-byte trailer | destination and source MAC, EtherType, Frame Check Sequence |
| Physical | bits | preamble and line encoding | — |

### Following one request down the stack

Suppose your service sends this HTTP request to `example.com`:

```text
GET / HTTP/1.1
Host: example.com

```

1. **Application.** The HTTP library produces the bytes of the request — 37 bytes, counting the `\r\n` line endings. If HTTPS is used, TLS first encrypts them into TLS records, adding its own overhead.
2. **Transport.** TCP takes those bytes as part of its stream. It adds a header with the source port (an ephemeral port such as `52814`, chosen by the OS), destination port `80`, the sequence number of the first byte, an acknowledgement number and flags. The result is a **segment**.
3. **Internet.** IP wraps the segment in a header with the source IP, the destination IP (from DNS), a Time To Live (TTL) that each router decrements so looping packets eventually die, and protocol number `6` to say "the payload is TCP". The result is a **packet**.
4. **Link.** The network card wraps the packet in an Ethernet frame. The destination MAC is *not* the server's — it is the MAC of the **next hop**, usually your default gateway router ([[c4-default-gateway]]), found with ARP. A trailer called the Frame Check Sequence (FCS), a CRC, lets the receiver detect corruption ([[c4-error-detection]]).
5. **Physical.** The frame is sent as electrical, optical or radio signals.

```mermaid title="Encapsulation on the way down"
flowchart TB
  D["HTTP data (37 bytes)"] --> S["TCP header + data = segment"]
  S --> P["IP header + segment = packet"]
  P --> F["Ethernet header + packet + FCS = frame"]
  F --> B["bits on the wire"]
```

### What happens at each hop

This is where the envelope analogy needs care. At each **router** on the path, the frame is decapsulated up to layer 3 only: the router checks the frame's FCS, strips the Ethernet header, reads the destination IP, decrements the TTL (and so updates the IP checksum), chooses the next hop, and wraps the packet in a **new frame** with new source and destination MACs for the next link — which may not even be Ethernet. The IP addresses and the TCP segment travel unchanged end to end (except where NAT rewrites addresses and ports, [[c4-nat-pat]]). A **switch** only works at layer 2: it forwards the frame by MAC address without changing it.

So: **MAC addresses change every hop; IP addresses stay the same from source to destination; ports identify the programs at each end.**

At the destination, the stack decapsulates in reverse: the network card checks the FCS and that the destination MAC is its own; IP checks the destination address and sees protocol 6; TCP uses the 4-tuple to find the right socket, puts bytes in order, acknowledges them, and makes them readable; the HTTP server parses the request.

### Worked example: measuring the overhead

Headers are not free. The program below adds the minimum header sizes — TCP and IPv4 without options, plus Ethernet's header and trailer — to the 37-byte request above.

```java title="Encapsulate.java"
import java.nio.charset.StandardCharsets;

public class Encapsulate {
    public static void main(String[] args) {
        String request = "GET / HTTP/1.1\r\nHost: example.com\r\n\r\n";
        int data = request.getBytes(StandardCharsets.US_ASCII).length;
        int segment = data + 20;     // TCP header without options
        int packet = segment + 20;   // IPv4 header without options
        int frame = packet + 14 + 4; // Ethernet header + frame check sequence

        System.out.println("Application data : " + data + " bytes");
        System.out.println("TCP segment      : " + segment + " bytes (+20 TCP header)");
        System.out.println("IPv4 packet      : " + packet + " bytes (+20 IP header)");
        System.out.println("Ethernet frame   : " + frame + " bytes (+14 header, +4 FCS)");
        System.out.printf("Overhead         : %.1f%%%n", 100.0 * (frame - data) / frame);
    }
}
```

```output
Application data : 37 bytes
TCP segment      : 57 bytes (+20 TCP header)
IPv4 packet      : 77 bytes (+20 IP header)
Ethernet frame   : 95 bytes (+14 header, +4 FCS)
Overhead         : 61.1%
```

For a tiny request, **more than half the frame is headers**. Real numbers are a little higher: modern TCP usually adds 12 bytes of options (timestamps) to every segment, and on the wire Ethernet also sends an 8-byte preamble and leaves a 12-byte gap between frames. For a large transfer the picture flips. Ethernet's usual **Maximum Transmission Unit (MTU)** is 1,500 bytes for the IP packet, so a full packet carries 1,460 bytes of TCP payload (1,448 with timestamps) and overhead falls to a few percent. TCP picks its **Maximum Segment Size (MSS)** during the handshake so that segments fit the MTU, avoiding IP fragmentation ([[c4-mtu-mss-pmtud]]).

The practical consequences: many tiny messages waste bandwidth and CPU on headers (one reason TCP's Nagle algorithm batches small writes, [[c4-nagle-delayed-ack]]), and a large application write is split by TCP into many segments, each with its own headers, which the receiver reassembles into the stream.

### Seeing it for real

Packet-capture tools such as `tcpdump` and Wireshark show exactly these layers: a captured frame expands into Ethernet, IPv4, TCP and HTTP sections, each with the fields in the table above ([[c4-tcpdump-wireshark]]). Capturing a single `curl http://example.com` and reading the layers is the best way to make this lesson concrete; it was not run here, since it needs a live network and capture permissions.

## In real systems

**Sockets are the transport layer's API.** In Java, `new Socket(host, port)` asks the operating system's TCP/IP stack to perform DNS resolution (in Java's resolver), the TCP handshake and everything below. Your code reads and writes a byte stream; the kernel does segmentation, retransmission and IP routing ([[c4-java-networking-apis]], [[c4-socket-lifecycle]]).

**Load balancers and proxies are described by layer.** An AWS Network Load Balancer works at layer 4 (TCP/UDP); an Application Load Balancer or Nginx proxying HTTP works at layer 7. A layer 7 proxy terminates the TCP connection and opens a new one to the backend, so the backend sees the proxy's IP, which is why `X-Forwarded-For` headers exist ([[c4-proxy-forwarded-headers]]).

**Firewalls and security groups** usually filter on layer 3 and 4 fields — IP addresses, protocol and ports ([[c4-firewalls]], [[c4-security-groups-nacl]]).

**Production issues map to layers.** SYN floods and full accept queues are layer 4 ([[c4-syn-accept-backlog]], [[c4-ddos-syn-flood]]); MTU "black holes" where large packets vanish are layer 3; TIME_WAIT port exhaustion is layer 4; a wrong `Host` header is layer 7.

## Trade-offs and alternatives

Layering makes the Internet evolvable — HTTP/1.1, HTTP/2 and HTTP/3 all ran over the same IP networks — but it costs header overhead and hides information between layers. TCP's reliability is a good default, but its in-order delivery means one lost segment stalls every byte behind it (**head-of-line blocking**), and its handshake plus TLS's adds round trips. That is why HTTP/3 moved to QUIC over UDP: independent streams, so loss on one does not stall the others, and a combined transport and TLS handshake ([[c4-http3]]). UDP alone suits traffic where late data is useless — voice, games, live video — or where requests are tiny and retried by the application, like DNS.

## Common mistakes

**Mixing up OSI and TCP/IP numbering.** "Layer 3" always means OSI's network layer (IP), even though in the four-layer model IP is the second layer. Use OSI numbers when speaking about layers.

**Thinking TCP preserves message boundaries.** Two `write` calls do not produce two `read` results. Always frame messages — with a length prefix or delimiter — on top of TCP.

**Thinking IP addresses change at each hop and MAC addresses stay the same.** It is the reverse. Frames are rebuilt at every router; packets keep their IP addresses end to end (NAT excepted).

**Treating IP and TCP as the same thing.** IP moves packets between hosts with no guarantees; TCP adds ports, ordering and reliability between processes. UDP uses IP too.

**Assuming one HTTP request means one new TCP connection.** HTTP/1.1 reuses connections with keep-alive by default, HTTP/2 multiplexes many requests on one connection, and HTTP/3 does not use TCP at all.

**Believing "reliable" means "delivered".** TCP acknowledges bytes to the sending kernel, not to the receiving application. If a server crashes after the ACK but before processing, the data is lost. End-to-end confirmation must come from the application protocol.

## Interview perspective

**"Explain the OSI model."** List the seven layers with one job and one example each, then add judgement: in practice the Internet uses the TCP/IP model, OSI layers 5 and 6 are handled by applications and TLS, and the OSI numbers survive as vocabulary (L4 vs L7 load balancers).

**"What happens when you type a URL into the browser?"** Use the layers as a skeleton: DNS lookup (application, over UDP), TCP handshake (transport), TLS handshake, HTTP request; each segment wrapped in an IP packet routed hop by hop, each hop in a new frame. See [[c4-url-request-lifecycle]].

**"TCP vs UDP?"** TCP: connection, reliable, ordered byte stream, flow and congestion control, handshake latency, head-of-line blocking. UDP: connectionless datagrams, no guarantees, minimal overhead; used for DNS, real-time media, and QUIC. Strong answers mention that TCP has no message boundaries.

**Follow-ups:** "Which addresses change when a packet crosses a router?" (MAC, not IP.) "Why does TIME_WAIT exist?" (Late segments from an old connection must not be accepted by a new one with the same 4-tuple; the closer waits 2×MSL.) "Where does TLS sit?" (Above TCP, below HTTP; part of the application layer in TCP/IP; does not fit OSI cleanly.)

## Practice

1. Place each in its OSI layer: a Wi-Fi access point's radio; a MAC address; `traceroute`; port 5432; a JSON body; an IPv6 address; a TLS certificate.
2. A client sends a 4,000-byte HTTP response body over Ethernet with a 1,500-byte MTU and no TCP options. How many TCP segments are needed, and what is the total number of header bytes across TCP, IP and Ethernet?
3. Modify `Encapsulate` for IPv6 (40-byte header) and for UDP (8-byte header) instead of TCP. Which change matters more for a 37-byte payload?
4. A request crosses your laptop, a home router, two ISP routers and the server. List which fields in the Ethernet, IP and TCP headers change at each hop.
5. Explain to a colleague why a Java program that calls `out.write(msg1); out.write(msg2);` on a socket cannot assume the server will call `read` twice and get `msg1` then `msg2`.

## Quick revision {#quick-revision}

- **Layers** split networking into independent jobs; each layer talks to its peer by adding a header.
- **OSI (7):** Physical (bits), Data link (frames, MAC, switches), Network (packets, IP, routers), Transport (segments/datagrams, ports, TCP/UDP), Session, Presentation, Application (HTTP, DNS).
- **TCP/IP (4):** Link (OSI 1–2), Internet (IP), Transport (TCP/UDP), Application (OSI 5–7). Based on RFC 1122.
- OSI = reference vocabulary ("L2", "L4", "L7"); TCP/IP = what is implemented. "Layer 3" always means IP.
- **IP:** best-effort host-to-host delivery. **TCP:** reliable ordered byte stream, no message boundaries, handshake SYN → SYN-ACK → ACK. **UDP:** datagrams, ports and checksum only.
- A connection is identified by the 4-tuple (src IP, src port, dst IP, dst port). TIME_WAIT lasts 2×MSL (60 s on Linux).
- **Encapsulation:** data → TCP segment (+20 B) → IP packet (+20 B IPv4, 40 B IPv6) → Ethernet frame (+14 B header, +4 B FCS) → bits.
- MAC addresses change every hop; IP addresses stay end to end (except NAT); ports identify processes.
- Ethernet MTU 1,500 B → TCP MSS 1,460 B without options. Small messages have large relative overhead.

## Key takeaways {#key-takeaways}

- Networking works because each layer solves one problem and trusts the layer below; that is why HTTP runs unchanged over any network.
- Learn OSI's numbers for vocabulary and TCP/IP's four layers for how real software is built.
- IP gets packets to a machine with no promises; TCP turns that into a reliable byte stream to a program; UDP adds only ports.
- Encapsulation wraps data in a segment, a packet and a frame; routers rebuild the frame at every hop but leave the packet's addresses alone.
- Headers, handshakes and in-order delivery are the real costs of layering, and they explain connection reuse, MSS, Nagle and the move to QUIC.

```quiz
Q: A packet travels from your laptop through three routers to a server. Which header fields are rewritten at every router?
- [ ] Source and destination IP addresses
- [ ] Source and destination TCP ports
- [x] Source and destination MAC addresses, plus the IP TTL and checksum
- [ ] Nothing; packets are forwarded unchanged
> Each router strips the incoming frame and builds a new one addressed to the next hop, so MAC addresses change every hop. It also decrements TTL, which changes the IPv4 checksum. IP addresses and ports stay the same end to end unless a NAT device rewrites them.
```

```quiz
Q: An engineer says "we need a layer 7 load balancer". What does that mean?
- [ ] It works at TCP/IP's seventh layer
- [x] It understands the application protocol (such as HTTP) and can route on paths or headers
- [ ] It forwards packets by MAC address
- [ ] It is seven times faster than a layer 1 device
> Layer numbers in everyday speech are OSI numbers; layer 7 is the application layer. TCP/IP has only four layers. A layer 4 balancer sees just IPs and ports; a layer 7 one parses HTTP.
```

```quiz
Q: A client writes two 100-byte messages to a TCP socket in quick succession. What can the server's first read return?
- [ ] Exactly the first 100-byte message, always
- [x] Any number of bytes from 1 to 200, depending on timing and buffering
- [ ] The two messages as separate datagrams
- [ ] An error, because TCP needs one read per write
> TCP is a byte stream: it keeps bytes in order but does not preserve write boundaries. Segments can merge or split, so the application must frame its messages, for example with a length prefix.
```

```quiz
Q: Which pair of layers does the TCP/IP model combine into its single link layer?
- [ ] OSI network and transport
- [ ] OSI session, presentation and application
- [x] OSI physical and data link
- [ ] OSI data link and network
> The link layer covers everything to move a frame across one local link: the physical medium and the framing and MAC addressing above it. The session, presentation and application layers are combined into TCP/IP's application layer instead.
```
