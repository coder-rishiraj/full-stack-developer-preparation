---
summary: A computer network lets separate machines share data and services by agreeing on how to send bits to each other. You will learn why networks exist, how they are classified by reach, how client–server and peer-to-peer systems divide the work, and how bandwidth, throughput, latency and jitter decide how fast your application really feels.
difficulty: beginner
minutes: 45
objectives:
  - Explain what a network is and which problems sharing over a network solves
  - Classify a network as a PAN, LAN, MAN or WAN and explain what makes the Internet different
  - Compare client–server and peer-to-peer architectures and choose between them for a given system
  - Distinguish bandwidth, throughput, latency and jitter, and calculate how each affects a transfer
  - Diagnose whether a slow request is latency-bound or bandwidth-bound
---

## Introduction

Every backend you write is a program that waits for bytes to arrive from another machine and sends bytes back. A Spring Boot service receives an HTTP request from a browser, asks PostgreSQL for rows over another connection, perhaps calls a payment provider on a third, and writes a response. None of those machines share memory. The only thing connecting them is a **computer network**: a set of devices joined by links (cables, radio, fibre) that agree on rules for exchanging data.

This lesson builds the vocabulary the rest of Track C's networking module relies on. You will see why networks exist at all, how engineers name networks by their size and ownership, the two basic ways to divide work between machines, and the four measurements that describe how a network performs. The last part matters most in daily work: when an API call is slow, the first question is whether you are paying for *distance* (latency) or for *size* (bandwidth), because the fixes are completely different.

Later lessons go down into the layers that make delivery possible — [[c4-tcp-ip]] explains how data is packaged and routed, and [[c4-network-devices]] covers the hardware.

## Before you start

You need very little:

- **Bits and bytes** — a byte is 8 bits. Network speeds are quoted in **bits** per second, file sizes in **bytes**; mixing them up is the commonest arithmetic mistake in this topic.
- **Basic Java** — the one worked example is a small Java program. Any introductory Java is enough.

No prior networking knowledge is assumed.

## The intuition

Think of a postal system. Houses (computers) have addresses. Letters (data) are put in envelopes with the destination written on them. Local streets connect houses in a neighbourhood (a local network); motorways and sorting offices connect cities (wide-area networks and routers). Nobody owns the whole system, yet a letter from Lisbon reaches Tokyo because every post office follows the same rules for reading addresses.

The analogy captures three true things: data travels in addressed units, the path is made of many independently run pieces, and everything depends on shared rules — what networking calls **protocols**. It stops working on speed: a letter takes days, while a network message crosses an ocean in tens of milliseconds, and a network can send millions of "letters" per second down one link. Keep the picture for structure, not for timing.

## Why networks exist {#c4-network-purpose}

A network exists so that machines can **share** — data, devices, computation and communication — without being the same machine. Before networks, moving data between computers meant carrying tapes or disks. That worked for nightly batch jobs; it does not work for a bank where a withdrawal at one branch must instantly reduce the balance seen at every other branch.

Sharing takes four main forms, and each one shows up directly in backend work.

**Sharing data.** One authoritative copy of the data can serve many users. Your application servers do not each keep their own customer table; they all connect over the network to one database cluster. Because there is one source of truth, every server sees the same balance, the same order status, the same inventory count. Without a network every machine would hold a copy that drifts out of date.

**Sharing resources.** Expensive or specialised hardware can be used by many machines: a printer on an office network, a storage array holding petabytes, a GPU cluster that many teams submit jobs to. Cloud computing is this idea at planetary scale — you rent a slice of someone else's machines and reach them over the Internet.

**Sharing computation.** Work can be split across machines that cooperate. A search engine spreads its index across thousands of servers; a request fans out to many of them and the answers are merged. A microservice architecture splits one application into services that call each other over the network. This brings scale and fault isolation, at the cost of every call now being able to fail or be slow — a theme the whole module returns to.

**Communication.** People and programs exchange messages: email, chat, video calls, and, for programs, APIs, webhooks and message queues.

Underneath all four is one requirement: the machines must agree on how to talk. That agreement is a **protocol** — a precise set of rules for message format, order and meaning. HTTP is a protocol that says a request starts with a method and a path; TCP is a protocol that says how to number bytes so lost ones can be resent. Networks are only useful because protocols are standardised: a Linux server written in Java and a phone running Swift can talk because both follow the same published rules (usually in documents called RFCs, Requests for Comments, from the IETF).

Networks also bring costs that a single machine never had. Messages can be **lost**, **delayed**, **duplicated** or **reordered**. The other machine may crash halfway through. Nobody can see the whole system at once. Much of networking — and of distributed-systems design — is about getting reliable behaviour on top of an unreliable medium. A well-known reminder is the list of "fallacies of distributed computing", which starts with "the network is reliable", "latency is zero" and "bandwidth is infinite". Each is false, and each causes real outages when code assumes it.

> [!NOTE] Where this goes next
> The classification of networks follows in [[c4-network-types]]; how machines divide work over a network is in [[c4-client-server-peer]]; how fast a network is lives in [[c4-bandwidth-throughput-latency]].

## LAN, WAN, PAN and the Internet {#c4-network-types}

Networks are usually classified by **geographic reach**, which in practice also tells you who owns them, what technology they use and how fast and reliable they tend to be. The classification is a vocabulary, not a set of strict technical boundaries, so treat the distances below as typical rather than defined.

### Personal Area Network (PAN)

A **PAN** connects devices around one person, within a few metres: your phone to wireless earbuds, a smartwatch, a laptop's keyboard. Bluetooth is the usual technology, with USB as the wired equivalent. PANs carry little data at low power, and you own every device in them. Bluetooth is covered in [[c4-bluetooth]].

### Local Area Network (LAN)

A **LAN** connects devices in one building or campus: a home, an office floor, a data-centre hall. It is owned and run by one organisation, which can therefore make it fast and predictable. Wired LANs use **Ethernet** over copper or fibre at 1, 10, 25 or 100 gigabits per second (Gbps) and more; wireless LANs use **Wi-Fi**. Inside a LAN, devices are connected by **switches**, which forward data between the machines on that network ([[c4-hub-switch-router]]).

Latency inside a LAN is tiny — a round trip between two servers in the same data-centre rack is commonly well under a millisecond. This is why application servers are placed in the same region, and often the same zone, as their database.

A **WLAN** is simply a wireless LAN. A **VLAN** (virtual LAN) is a LAN carved out logically on shared switches, so that, for example, guest Wi-Fi and payroll machines share cables but cannot see each other's traffic ([[c4-vlan]]).

### Metropolitan Area Network (MAN)

A **MAN** spans a city: a university with several campuses joined by fibre, or a city's municipal network. The term is less common today; many engineers just call these WAN links.

### Wide Area Network (WAN)

A **WAN** connects networks across large distances — cities, countries, continents. A company with offices in London and Singapore joins its two LANs with a WAN, typically using links leased from telecom carriers or tunnels over the public Internet (a VPN, [[c4-vpn-tunnels]]). WAN links are slower and more expensive per bit than LAN links, and latency is dominated by distance: light in fibre travels at roughly 200,000 km per second, about two thirds of its speed in vacuum, so a 10,000 km path costs about 50 ms one way before any equipment delay. No amount of money makes that faster. **Routers** join the LANs to the WAN and decide which way each piece of data should go.

### The Internet

The **Internet** is not one big WAN owned by anyone. It is a network *of networks*: tens of thousands of independently operated networks — Internet Service Providers (ISPs), cloud providers, universities, companies — that agree to exchange traffic with each other using the Internet Protocol (IP). Each independent network is called an **autonomous system**, and they announce to each other which addresses they can reach using a routing protocol called BGP ([[c4-ospf-bgp]]). Because every network speaks IP, a packet can cross a dozen networks run by different companies on its way to your server.

An **intranet** is a private network that uses Internet technologies (IP, HTTP, DNS) inside one organisation — the company wiki and HR portal that only work from the office or VPN.

| Type | Typical reach | Owned by | Typical technology | Typical round-trip latency |
|---|---|---|---|---|
| PAN | a few metres | one person | Bluetooth, USB | milliseconds (low power, low priority) |
| LAN | a building or campus | one organisation | Ethernet, Wi-Fi | well under 1 ms wired, a few ms on Wi-Fi |
| MAN | a city | one organisation or a city | fibre | a few ms |
| WAN | countries, continents | carriers, leased by organisations | fibre, leased lines, VPNs | tens to hundreds of ms |
| Internet | worldwide | nobody; many operators | IP over everything | depends on distance and path |

For a backend engineer, the most useful takeaway from this table is the last column. A call inside a data centre costs fractions of a millisecond; a call across a continent costs tens of milliseconds; a call to another continent can cost 150 ms or more. Designing a service that makes ten sequential calls across a WAN is designing a service that takes over a second.

## Client–server vs peer-to-peer {#c4-client-server-peer}

Once machines can talk, you have to decide **who does what**. There are two basic architectures for dividing the work between machines on a network.

### Client–server

In the **client–server** model, some machines (**servers**) provide a service and wait for requests; other machines (**clients**) start conversations by sending requests and receive responses. The roles are asymmetric: the server is long-running, has a well-known address (such as `api.example.com` on port 443), and holds the authoritative data; clients come and go.

A browser loading a page is the standard example. The browser (client) opens a connection to the web server, sends `GET /orders/42`, and the server replies with the order. The browser never accepts connections from the server; the server never knows about a client until the client contacts it.

```mermaid title="Client–server: every client talks to the central server"
flowchart LR
  C1["Browser"] --> S["Server + database"]
  C2["Mobile app"] --> S
  C3["Another service"] --> S
```

Client–server dominates backend systems because it makes the hard parts simple:

- **One source of truth.** The data lives on the server side, so consistency, access control and backups happen in one place.
- **Security.** The server decides who may do what; clients are not trusted.
- **Easy updates.** Change the server and every client sees the new behaviour.

Its costs follow from the same centralisation. The server is a **single point of failure** unless you replicate it, and it is a **bottleneck**: every client's load lands on it, so capacity must grow with the number of users. Real systems answer this with many identical server instances behind a load balancer ([[c4-load-balancers]]) — still client–server from the client's point of view.

Note that "server" names a *role*, not a kind of hardware. The same process is often both: your order service is a server to the browser and a client of PostgreSQL and of the payment API.

### Peer-to-peer

In **peer-to-peer (P2P)**, every participant (a **peer**) can be both client and server. Peers connect directly to each other and share resources without a central machine holding the data.

```mermaid title="Peer-to-peer: peers exchange data directly"
flowchart LR
  P1["Peer A"] <--> P2["Peer B"]
  P2 <--> P3["Peer C"]
  P3 <--> P1
  P1 <--> P4["Peer D"]
```

BitTorrent is the classic example. A large file is split into pieces; each peer downloads pieces from many other peers and uploads the pieces it already has. The more people want the file, the more uploaders there are, so capacity **grows with demand** — the opposite of client–server, where more users means more load on the same servers. Blockchains, some video-call systems (WebRTC sends audio and video directly between browsers when it can) and local file sharing are other examples.

P2P buys scalability and resilience (no single machine to take down) at real costs:

- **Finding peers is hard.** A new peer needs to learn who else exists. Most P2P systems therefore keep some central help — BitTorrent trackers, or a distributed hash table; WebRTC uses a signalling server to introduce peers.
- **Connectivity is hard.** Most home devices sit behind NAT ([[c4-nat-pat]]) and firewalls that block incoming connections, so peers need techniques such as STUN and relays (TURN) to reach each other.
- **Trust is hard.** Any peer might be malicious or serve corrupted data, so content is usually verified with hashes, and there is no central place to enforce access control.
- **Consistency is hard.** With no authoritative copy, keeping shared state in agreement needs complex protocols.

### Hybrids and how to choose

Many real systems are hybrids. A video call may use a server to sign users in and introduce them, then send media peer-to-peer. A content delivery network ([[c4-cdn]]) is client–server for each user but spreads the "server" across hundreds of locations.

| Question | Client–server | Peer-to-peer |
|---|---|---|
| Where is the data? | On servers you control | Spread across peers |
| How does capacity scale? | You add servers as users grow | Each new peer adds capacity |
| Failure | Server outage stops the service (unless replicated) | Survives losing individual peers |
| Security and control | Central, straightforward | Hard; peers are untrusted |
| Typical uses | Web apps, APIs, databases, email | File distribution, some real-time media, blockchains |

The rule of thumb: if your system needs **authoritative data, access control or transactions** — almost every business application — use client–server. Consider P2P when the main problem is **distributing large amounts of the same data** to many users, or when direct paths between users noticeably cut latency or server cost.

## Bandwidth, throughput, latency and jitter {#c4-bandwidth-throughput-latency}

"The network is slow" can mean four different things, and each has a different cause and fix. These four words are the vocabulary for measuring network performance.

### Bandwidth

**Bandwidth** is the maximum rate at which a link can carry data, measured in bits per second: a 1 Gbps Ethernet port can carry at most one billion bits each second. Think of it as the *width of the pipe*. It is a capacity limit, set by the technology and what you pay for.

Watch the units. Network rates use **bits** and decimal prefixes: 1 Mbps = 1,000,000 bits per second. File sizes use **bytes**. A "100 Mbps" connection therefore moves at most 12.5 megabytes per second — divide by 8.

### Throughput

**Throughput** is the rate at which useful data *actually* arrives, measured over some period. It is always at most the bandwidth and usually lower, because:

- the **slowest link on the path** limits everything — a 10 Gbps server behind a 50 Mbps home connection gets at most 50 Mbps;
- the link is **shared** with other traffic;
- **protocol overhead** — headers, acknowledgements, retransmissions — uses some of the capacity (see [[c4-encapsulation]]);
- **TCP's own control** limits how much it sends before hearing back, so on long paths a single connection may not fill the pipe ([[c4-bandwidth-delay-product]], [[c4-tcp-congestion-control]]).

Throughput is what users experience for large transfers: a download, a database backup, a video stream.

### Latency

**Latency** is the time it takes data to get from one point to another. Engineers usually quote the **round-trip time (RTT)**: the time for a message to go to the other side and a reply to come back, which is what tools like `ping` measure ([[c4-ping-traceroute]]). Latency is made of four delays added together:

- **Propagation delay** — time for the signal to travel the distance. Fibre carries light at about 200,000 km/s, so roughly 5 microseconds per kilometre. Physics sets this floor.
- **Transmission (serialisation) delay** — time to push all the bits of a message onto the wire: size ÷ bandwidth. A 1,500-byte packet on a 1 Gbps link takes 12 microseconds; on a 1 Mbps link, 12 milliseconds.
- **Processing delay** — time for each router or switch to read headers and decide where to forward.
- **Queuing delay** — time waiting in a buffer behind other packets when a link is busy. This is the part that varies most.

A pipe analogy helps here: bandwidth is the pipe's width, latency is its length. A wider pipe moves more water per second, but it does not make the first drop arrive sooner. That is where the analogy stops being complete: in real networks, queuing makes latency rise when the pipe is full, which water pipes do not model well.

### Jitter

**Jitter** is the *variation* in latency between packets. If packets arrive after 30 ms, 31 ms, 29 ms, jitter is low; if they arrive after 30 ms, 90 ms, 35 ms, jitter is high. Queuing delay is the usual cause: when a router's buffer fills and empties, some packets wait and others do not.

Jitter barely matters for a file download — you only care when the last byte arrives. It matters a great deal for **real-time traffic**: a voice call plays audio every 20 ms, so a packet that arrives late is useless. Calling apps keep a small **jitter buffer** that delays playback a little so late packets still arrive in time — trading a bit of latency for smoothness. In backend services jitter shows up as **tail latency**: the 99th-percentile response time (p99) being much higher than the median.

> [!IMPORTANT] Latency-bound or bandwidth-bound?
> Transfer time ≈ latency + size ÷ throughput. For small messages the first term dominates, so more bandwidth does almost nothing; for large transfers the second term dominates. Most API calls are small, which is why cutting round trips usually helps more than buying a faster link.

### Worked example: when does each one matter?

The program below estimates the time for one request — one round trip, plus the time to send the reply at full bandwidth — on two links: a fibre connection (1 Gbps, 20 ms RTT) and a satellite connection in geostationary orbit (100 Mbps, 600 ms RTT). It ignores TCP's slow start and handshakes, so real times are longer; the point is the shape.

```java title="TransferTime.java"
public class TransferTime {
    // Time for one request: one round trip to ask, plus serialisation of the reply.
    static double millis(long bytes, double rttMs, double megabitsPerSecond) {
        double bitsPerMs = megabitsPerSecond * 1_000_000 / 1000;
        return rttMs + (bytes * 8) / bitsPerMs;
    }

    public static void main(String[] args) {
        long[] sizes = {1_000, 1_000_000, 1_000_000_000};
        String[] names = {"1 KB", "1 MB", "1 GB"};
        for (int i = 0; i < sizes.length; i++) {
            double fibre = millis(sizes[i], 20, 1000);   // 1 Gbps, 20 ms RTT
            double sat = millis(sizes[i], 600, 100);     // 100 Mbps, 600 ms RTT
            System.out.printf("%-5s  fibre %10.1f ms   satellite %10.1f ms%n",
                    names[i], fibre, sat);
        }
    }
}
```

```output
1 KB   fibre       20.0 ms   satellite      600.1 ms
1 MB   fibre       28.0 ms   satellite      680.0 ms
1 GB   fibre     8020.0 ms   satellite    80600.0 ms
```

Read the rows from the top. For **1 KB** — a typical JSON API response — the time is essentially the RTT on both links. The transmission time is 0.008 ms on fibre; if the fibre were ten times faster, the request would still take 20 ms. This request is **latency-bound**. On the satellite link the same tiny request takes 600 ms, entirely because of the 36,000 km trip up to orbit and back, twice.

For **1 MB** the bandwidth starts to show: 8 ms of transmission on fibre, 80 ms on satellite. For **1 GB** the RTT is irrelevant — 8 seconds versus 80 seconds is purely the 10x bandwidth difference. That transfer is **bandwidth-bound**.

The practical lesson: if a page makes 30 small API calls one after another over a 100 ms RTT link, it takes at least 3 seconds no matter how fast the link is. The fixes are latency fixes: make fewer round trips (batch requests, reuse connections — [[c4-keep-alive]], [[c4-connection-pooling]]), run calls in parallel, or move the server closer to the user (a [[c4-cdn]]). For a slow nightly backup, the fixes are bandwidth fixes: compression ([[c4-compression]]), a bigger link, or several connections in parallel.

### Measuring them

| Measure | Unit | Tool or metric | Typical fix when bad |
|---|---|---|---|
| Bandwidth | bits/s | provider spec, link speed | pay for a bigger link |
| Throughput | bits/s | `iperf3`, download timing | remove bottleneck link, tune TCP, compress |
| Latency | ms (RTT) | `ping`, request timing | fewer round trips, move closer, cache |
| Jitter | ms of variation | `ping` statistics (mdev), p99 vs p50 | reduce congestion, QoS ([[c4-qos-traffic-shaping]]), jitter buffers |

## In real systems

**Region and zone placement.** Cloud providers group data centres into regions; teams keep an application and its database in one region because each query then costs under a millisecond or two instead of tens of milliseconds. A service that makes 20 queries per request feels the difference directly.

**Latency budgets.** Teams set a target such as "p99 under 200 ms" and divide it among the calls a request makes ([[c4-latency-budget-rtt]]). Each network hop spends some of the budget.

**Client–server everywhere, P2P at the edges.** Almost every business system is client–server, scaled out behind load balancers. P2P appears where it pays: software update distribution in some games and operating systems, and browser-to-browser media in WebRTC.

**Monitoring.** Production dashboards track request latency as percentiles (p50, p95, p99), network throughput per host, and error rates. A rising p99 with a flat p50 usually points to queuing — jitter — rather than a slow code path.

## Trade-offs and alternatives

Networking itself is the trade-off: sharing across machines buys scale, fault isolation and central data, and costs latency, partial failures and complexity. A function call takes nanoseconds; a call to a service in the same data centre takes hundreds of microseconds; across a continent, tens of milliseconds. Splitting a monolith into services is therefore never free — each new network hop is slower and can fail in ways a method call cannot.

Within the network, more bandwidth is cheap and easy to buy; lower latency often cannot be bought at all once you reach the speed of light in fibre. That asymmetry is why caching, CDNs, batching and data locality are so central to backend performance work.

## Common mistakes

**Confusing bits and bytes.** "Our 1 Gbps link should copy a 10 GB file in 10 seconds" is wrong by a factor of 8: 10 GB is 80 gigabits, so at least 80 seconds. Always convert sizes to bits before dividing by bandwidth.

**Treating bandwidth as speed.** A faster plan does not make a small API request faster. If a request is latency-bound, upgrading bandwidth changes nothing; reduce round trips instead.

**Assuming the network is reliable.** Code that calls another service without a timeout will eventually hang a thread forever when a packet is lost or a server stalls. Every network call needs a timeout and a plan for failure ([[c4-timeouts-retries-jitter]]).

**Calling the Internet "a big WAN".** It is a federation of independent networks joined by IP and BGP; nobody controls the whole path, which is why routes and latency change without warning.

**Thinking "server" means hardware.** It is a role. A process can be a server to its callers and a client of its dependencies at the same time.

**Looking only at average latency.** An average of 50 ms can hide 1% of requests taking 2 seconds. Look at percentiles.

## Interview perspective

**"What is the difference between bandwidth and latency?"** A strong answer separates capacity from delay: bandwidth is how many bits per second a link can carry; latency is how long one bit takes to arrive. Give the formula transfer time ≈ latency + size ÷ throughput, then the consequence: small requests are latency-bound, large transfers bandwidth-bound.

**"Why is throughput lower than bandwidth?"** Bottleneck links, sharing, protocol overhead, retransmissions, and TCP's window limiting how much is in flight on long paths.

**"Client–server or P2P for a file-sharing app with millions of users?"** Discuss distribution cost: P2P makes popular files cheaper to serve as demand grows; client–server with a CDN is simpler, controllable and usually what businesses choose. Mention discovery, NAT traversal and trust as P2P's hard parts. A hybrid — central sign-in and metadata, P2P or CDN for content — is a good answer.

**Follow-up: "A user in Australia says your US-hosted API is slow. What do you check?"** RTT first (around 150–200 ms across the Pacific), then how many sequential round trips a page makes (connection setup, TLS, each API call). Fixes: fewer calls, connection reuse, caching at the edge, or a regional deployment.

## Practice

1. A 50 Mbps home connection downloads a 2 GB game patch. What is the minimum download time? Why will the real time be longer?
2. A mobile page makes 12 API calls one after another; RTT is 80 ms and each response is 2 KB on a 20 Mbps link. Estimate the total network time, then estimate it if the calls run in parallel over existing connections.
3. Classify each: a smart home with sensors on Wi-Fi; a company joining offices in three countries; a phone paired with a fitness band.
4. For a multiplayer chess app, a ride-sharing app, and an app that distributes 50 GB game updates to millions of users, choose client–server, P2P or a hybrid, and justify each.
5. Modify `TransferTime` to add a third link — 5G with 50 Mbps and 30 ms RTT — and find the size at which its transfer time crosses the fibre link's.

## Quick revision {#quick-revision}

- A **network** is devices joined by links that follow shared **protocols**; it exists to share data, resources, computation and communication.
- Networks lose, delay, duplicate and reorder messages; reliable systems are built on top of that.
- **PAN** (metres, Bluetooth) < **LAN** (building, Ethernet/Wi-Fi, owned by one organisation) < **MAN** (city) < **WAN** (countries, carrier links).
- The **Internet** is a network of independent networks (autonomous systems) joined by IP and BGP.
- **Client–server**: servers hold data and answer; clients start requests; simple, secure, central bottleneck. **P2P**: peers both serve and consume; scales with demand; hard discovery, NAT traversal, trust.
- **Bandwidth** = link capacity (bits/s); **throughput** = what you actually get; **latency** = delay (usually RTT); **jitter** = variation in latency.
- Latency = propagation + transmission + processing + queuing. Fibre ≈ 5 µs per km one way.
- Transfer time ≈ RTT + size ÷ throughput. Small requests are latency-bound; large transfers bandwidth-bound.
- Multiply bytes by 8 to get bits before dividing by a rate in bits per second.

## Key takeaways {#key-takeaways}

- Networks let machines share one source of truth and split work, at the price of messages that can be slow, lost or reordered.
- Network types describe reach and ownership; the most useful thing they tell you is how much latency a call costs.
- Client–server is the default for business systems because it centralises data and control; P2P shines when distributing the same data to many users.
- Bandwidth is how wide the pipe is, latency is how long it is; buying bandwidth does not shorten latency.
- When a request is slow, first decide whether it is latency-bound or bandwidth-bound, because the fixes differ.

```quiz
Q: A JSON API response is 3 KB. The client upgrades from a 100 Mbps to a 1 Gbps connection, with RTT unchanged at 80 ms. What happens to the response time?
- [ ] It becomes about ten times faster
- [x] It barely changes, because the request is dominated by latency
- [ ] It becomes slower because of more overhead
- [ ] It halves, because throughput and latency are linked
> Sending 3 KB (24,000 bits) takes 0.24 ms at 100 Mbps and 0.024 ms at 1 Gbps — both tiny next to the 80 ms round trip. More bandwidth widens the pipe but does not shorten it, so a small request stays latency-bound.
```

```quiz
Q: Which statement about the Internet is correct?
- [ ] It is a single WAN owned and operated by a consortium of ISPs
- [ ] It is a very large LAN connected by switches
- [x] It is many independently run networks that exchange traffic using IP
- [ ] It requires every packet to pass through a central routing authority
> The Internet is a network of networks: autonomous systems run by different organisations, which announce reachable addresses to each other with BGP and forward IP packets. Nobody owns or centrally routes the whole thing.
```

```quiz
Q: Why does BitTorrent cope with a sudden surge of people downloading the same file better than a single file server?
- [ ] Peers use a faster transport protocol than HTTP
- [x] Each downloading peer also uploads pieces it has, so capacity grows with demand
- [ ] A tracker stores the whole file and serves it to everyone
- [ ] Peer-to-peer networks have no latency
> In P2P each new peer adds upload capacity. A single server's capacity is fixed, so more users means less for each. The tracker only introduces peers; it does not serve the file.
```

```quiz
Q: A voice call sounds choppy although average latency is a steady 40 ms. Which measurement is the most likely problem?
- [ ] Bandwidth
- [ ] Propagation delay
- [x] Jitter
- [ ] Throughput
> Real-time audio needs packets at regular intervals. If latency varies a lot between packets (high jitter), some arrive too late to play, even when the average looks fine. Voice uses very little bandwidth, so bandwidth is rarely the cause.
```
