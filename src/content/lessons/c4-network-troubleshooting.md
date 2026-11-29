---
summary: When a service "can't connect", the cause sits at one specific layer — name resolution, routing, the TCP handshake, TLS or HTTP. You will learn what really happens when a URL is requested, which tool observes each step (ping, traceroute, dig, curl, openssl, ss, lsof, tcpdump, Wireshark), and a layered method that turns a vague outage into a precise diagnosis.
difficulty: intermediate
minutes: 60
objectives:
  - Trace every step between typing a URL and seeing a page, naming the protocol and the failure mode at each step
  - Choose the right tool for a symptom and read its output — ping, traceroute, dig, curl, openssl s_client, ss, lsof and tcpdump
  - Distinguish "connection refused", "connection timed out", DNS failure and TLS failure from their error messages alone
  - Capture and filter packets to prove where a conversation breaks
  - Apply a bottom-up, layer-by-layer method to diagnose an unreachable service
---

## Introduction

"The payment service can't reach the database." "The site is down for some users." "It works on my machine but not in the container." Every backend engineer hears sentences like these, and the instinct is to restart things until the problem goes away. That sometimes works, but it teaches you nothing, and the problem comes back.

Network problems feel mysterious because the network is invisible. A request leaves your program, something happens, and either a response or an error comes back. The way out is to remember that "something happens" is a fixed sequence of steps — resolve a name, route packets, open a TCP connection, negotiate TLS, exchange HTTP — and that **each step fails in its own recognisable way and can be tested on its own**. Troubleshooting is the skill of testing those steps one at a time until you find the first one that fails.

This lesson first walks through the full lifecycle of a request so you know what the steps are. Then it covers the standard tools, each of which observes one or two layers: `ping` and `traceroute` for reachability and routing, `dig` for DNS, `curl` and `openssl s_client` for HTTP and TLS, `ss` and `lsof` for the sockets on a machine, and `tcpdump` and Wireshark for the packets themselves. It ends with the method that ties them together.

The commands shown are standard on Linux and macOS. The sample outputs in this lesson are representative and abbreviated — addresses, timings and hostnames will differ on your machine, and none of these commands were run against live hosts while writing it.

## Before you start

- [[c4-tcp-ip]] and [[c4-osi-model]] — the layer model this lesson's method is built on.
- [[c4-ip-addressing]] and [[c4-ports-sockets]] — what an address, a port and a socket are.
- [[c4-tcp-handshake]] — the SYN, SYN-ACK, ACK exchange; several failures are explained in terms of it.
- [[c4-dns]] and [[c4-tls]] — how names are resolved and how TLS authenticates a server.
- [[c4-http]] — requests, responses and status codes.

You can follow along without knowing every detail of these; each section restates what it needs.

## The intuition

Think of posting a parcel to a company you have never written to. First you look up the address (DNS). Then the postal network has to have a route to that town (IP routing). Then someone at the building has to be there to sign for it (a process listening on the port, completing the TCP handshake). Then they check your ID and you check theirs (TLS). Only then does the actual business happen (HTTP).

If the parcel comes back, *how* it comes back tells you where it failed. "No such address" is a lookup problem. "Building exists but nobody accepts deliveries here" is different from "the van never came back at all". Network errors work the same way: **the shape of the failure points at the layer**. The analogy stops working in one respect — on a network, silence is common and ambiguous, because firewalls often drop packets without any reply. Much of troubleshooting is learning to interpret silence.

## What Happens When You Enter a URL? {#c4-url-request-lifecycle}

"What happens when you type a URL into a browser and press Enter?" is the classic question because the answer touches every layer of the stack. Knowing it well gives you the checklist you will use when something breaks. Here is the sequence for `https://shop.example.com/cart` on a first visit.

**1. Parse the URL.** The browser splits it into a **scheme** (`https`), a **host** (`shop.example.com`), an implicit **port** (443, the default for HTTPS) and a **path** (`/cart`). If you typed something without a scheme, the browser decides whether it is a search or a host name. If the host is on the browser's **HSTS** (HTTP Strict Transport Security) list — because the site sent a `Strict-Transport-Security` header before, or ships in the browser's preload list — any `http://` URL is upgraded to `https://` before a single packet is sent.

**2. Check caches.** If a fresh copy of the page is in the HTTP cache, the browser may not touch the network at all (see [[c4-http-caching]]). A service worker, if the site registered one, can also answer the request.

**3. Resolve the name (DNS).** The browser needs an IP address. It checks its own DNS cache, then asks the operating system, which consults `/etc/hosts` and its own cache, then sends a query to the configured **recursive resolver** (your ISP's, your company's, or a public one such as `1.1.1.1`). On a cache miss, the resolver walks the hierarchy — root servers, the `.com` servers, then `example.com`'s authoritative servers — and returns, say, `203.0.113.10` with a **TTL** (time to live) saying how long the answer may be cached. Details are in [[c4-dns]]. *Failure here* looks like "server not found" or, in Java, `UnknownHostException`.

**4. Open a TCP connection.** The OS picks a free **ephemeral port** on your side and sends a SYN to `203.0.113.10:443`. Routers forward the packet hop by hop using their routing tables; a NAT device on your network rewrites your private source address to a public one. The server replies SYN-ACK, you reply ACK, and the connection is open. That costs **one round trip (RTT)** before any data can flow. *Failures here* are "connection refused" (something answered with a reset) and "connection timed out" (nothing answered at all).

**5. Negotiate TLS.** The browser sends a ClientHello including the host name in the **SNI** (Server Name Indication) extension so the server knows which certificate to present. With TLS 1.3, the server answers with its certificate and key share, and the handshake completes in **one more round trip**. The browser verifies that the certificate chains to a trusted root, has not expired, and lists `shop.example.com` in its Subject Alternative Names. *Failures here* are certificate errors and handshake failures. See [[c4-tls13-handshake]].

**6. Send the HTTP request.** Over the encrypted connection the browser sends `GET /cart` with headers such as `Host`, `Cookie` and `Accept`. Whether this is HTTP/1.1 or HTTP/2 was agreed during TLS through **ALPN** (Application-Layer Protocol Negotiation). If the server advertises HTTP/3, a later visit may use QUIC over UDP instead, which folds the transport and TLS handshakes into one round trip ([[c4-http3]]).

**7. The server side.** The request usually does not hit the application directly. It passes through a CDN or load balancer, often terminating TLS ([[c4-tls-termination]]), then a reverse proxy ([[c4-reverse-proxies]]), then the application — say a Spring Boot service — which may itself call databases and other services. Any hop can fail independently; a proxy that cannot reach the app returns **502 Bad Gateway**, and one that gives up waiting returns **504 Gateway Timeout**.

**8. Receive the response.** The status line, headers and body come back. The browser may store the response in its cache and keeps the connection open for reuse ([[c4-keep-alive]]).

**9. Render.** The browser parses HTML into the DOM, discovers CSS, JavaScript and images, and fetches them — reusing the connection or opening more — then builds the CSSOM, lays out the page and paints it. This part is client-side and is covered in Track B.

```mermaid title="The network part of loading a URL"
sequenceDiagram
    participant B as Browser
    participant R as DNS resolver
    participant S as Server :443
    B->>R: A? shop.example.com
    R-->>B: 203.0.113.10 (TTL 300)
    B->>S: SYN
    S-->>B: SYN-ACK
    B->>S: ACK + ClientHello (SNI)
    S-->>B: ServerHello, certificate, Finished
    B->>S: Finished + GET /cart
    S-->>B: 200 OK + HTML
```

The useful habit is to count round trips. On a fresh connection, DNS (if not cached), TCP and TLS 1.3 cost roughly three RTTs before the request even reaches the server. On a 100 ms path that is 300 ms of pure waiting, which is why connection reuse and [[c4-network-performance|latency budgets]] matter so much. For troubleshooting, the same list becomes a checklist: if you can say which of steps 3–8 completed, you have already narrowed the problem to one layer.

## ping, ICMP & traceroute {#c4-ping-traceroute}

`ping` and `traceroute` answer the most basic questions: *can packets get from here to there at all, and which way do they go?* Both rely on **ICMP** (Internet Control Message Protocol), a helper protocol that sits beside IP and carries control messages — "echo request", "destination unreachable", "time exceeded" — rather than application data. See [[c4-icmp]] for the protocol itself.

### ping

`ping` sends ICMP **Echo Request** messages (type 8) and waits for **Echo Reply** messages (type 0). Each reply tells you the host is reachable and how long the round trip took.

```bash
ping -c 4 db.internal.example.com
```

```text
PING db.internal.example.com (10.0.2.15): 56 data bytes
64 bytes from 10.0.2.15: icmp_seq=0 ttl=63 time=0.84 ms
64 bytes from 10.0.2.15: icmp_seq=1 ttl=63 time=0.71 ms
64 bytes from 10.0.2.15: icmp_seq=2 ttl=63 time=0.69 ms
64 bytes from 10.0.2.15: icmp_seq=3 ttl=63 time=0.75 ms

--- db.internal.example.com ping statistics ---
4 packets transmitted, 4 packets received, 0.0% packet loss
round-trip min/avg/max/stddev = 0.69/0.75/0.84/0.06 ms
```

Read it line by line. The first line shows the name already resolved to `10.0.2.15`, so DNS works. `time=` is the RTT. `ttl=63` is the remaining **Time To Live** of the reply: each router decrements it by one, so a reply that started at 64 has crossed one router. The summary gives loss and the spread of RTTs; a large `stddev` (jitter) or any loss on a local network is worth investigating.

Without `-c`, Linux and macOS `ping` run until you press Ctrl-C; Windows sends four by default.

The single most important fact about ping is what a failure does **not** mean. Many hosts and cloud security groups block ICMP. A server can refuse every ping and still serve HTTPS perfectly. So **a successful ping proves reachability; a failed ping proves almost nothing**. Use it as a quick first check, never as the verdict.

### traceroute

`traceroute` shows the path. It exploits the TTL field. It sends a probe with TTL 1; the first router decrements it to 0, discards it and sends back ICMP **Time Exceeded** (type 11), revealing its address. Then TTL 2 reveals the second router, and so on until the destination answers. By default, Linux and macOS `traceroute` send UDP probes to high, unlikely ports (starting at 33434), so the destination replies with ICMP **Port Unreachable**, which marks the end. Windows `tracert` uses ICMP Echo instead.

```text
traceroute to api.example.com (198.51.100.20), 30 hops max
 1  192.168.1.1     1.2 ms   1.0 ms   1.1 ms
 2  10.20.0.1       8.4 ms   8.1 ms   8.9 ms
 3  * * *
 4  72.14.215.85   14.7 ms  14.2 ms  15.0 ms
 5  198.51.100.20  21.3 ms  20.9 ms  21.6 ms
```

Each line is one hop, with three probes' RTTs. Hop 3 shows `* * *`: that router did not send Time Exceeded. Because hops 4 and 5 answer, packets clearly pass *through* hop 3 — it just does not reply, which is common. Routers handle ICMP generation on a slow control path and **rate-limit or deprioritise it**. The same is why a single hop showing high latency or loss while later hops look fine is usually not a real problem: only latency or loss that **persists to the final hop** affects your traffic.

When the destination is behind a firewall that drops UDP, the trace ends in a column of stars. Probing with the protocol the service really uses gives a truer picture: `traceroute -T -p 443 host` (Linux, TCP SYN probes, needs root) or `traceroute -I` for ICMP. `mtr` combines ping and traceroute, sending continuously and showing per-hop loss over time, which is far better than one snapshot for intermittent problems.

> [!WARNING] Reading loss in traceroute and mtr
> Loss at an intermediate hop that does not continue to later hops is the router ignoring probes aimed at itself, not loss of your traffic. Look at the last hop first.

## dig, nslookup & DNS Diagnosis {#c4-dig-nslookup}

A surprising share of outages are DNS problems: a record pointing at an old IP, a typo in a new record, a change that has not expired from caches, or a resolver that is down. `dig` is the tool for asking DNS servers questions directly and seeing their full answer.

```bash
dig api.example.com A
```

```text
;; ->>HEADER<<- opcode: QUERY, status: NOERROR, id: 4182
;; flags: qr rd ra; QUERY: 1, ANSWER: 2, AUTHORITY: 0, ADDITIONAL: 1

;; QUESTION SECTION:
;api.example.com.               IN      A

;; ANSWER SECTION:
api.example.com.        60      IN      CNAME   api-lb.example.net.
api-lb.example.net.     42      IN      A       198.51.100.20

;; Query time: 18 msec
;; SERVER: 192.168.1.1#53(192.168.1.1) (UDP)
```

The parts that matter:

- **status** — `NOERROR` means the query succeeded (it can still have an empty answer: the name exists but has no record of that type). `NXDOMAIN` means the name does not exist. `SERVFAIL` means the resolver could not get an answer — often broken delegation or DNSSEC validation failure ([[c4-dns-failure]]).
- **flags** — `qr` marks a response, `rd` "recursion desired", `ra` "recursion available". An `aa` flag means the answer came from an **authoritative** server rather than a cache.
- **ANSWER section** — here `api.example.com` is a CNAME (alias) to a load-balancer name, which has an A record. The number after the name is the **remaining TTL** in seconds. From a caching resolver it counts down between queries; from the authoritative server it is the full configured value.
- **SERVER** — which resolver answered. When two machines disagree, this is the first thing to compare.

Useful variations:

| Command | What it tells you |
|---|---|
| `dig +short api.example.com` | Just the answers, one per line — good in scripts |
| `dig @8.8.8.8 api.example.com` | What a specific resolver says (bypasses your configured one) |
| `dig @ns1.example.com api.example.com` | What the **authoritative** server says, with no caching in the way |
| `dig +trace api.example.com` | Walks root → TLD → authoritative yourself, showing each delegation |
| `dig api.example.com AAAA` / `MX` / `TXT` | Other record types ([[c4-dns-records]]) |
| `dig -x 198.51.100.20` | Reverse lookup (PTR record) |

The classic diagnosis after a DNS change is to ask the authoritative server and your resolver and compare. If the authoritative answer is new and the resolver's is old with a TTL still counting down, nothing is broken — the old answer is cached and will expire ([[c4-dns-cache-ttl]]). If the authoritative answer is old, the change was not made where you think.

**nslookup** is the older tool, present on Windows by default. `nslookup api.example.com 8.8.8.8` asks a specific server. Its output is less detailed (no TTLs or flags by default), so prefer `dig` when you have it.

There is one trap that catches experienced engineers. `dig` and `nslookup` talk DNS directly to a server. Your applications do not — they call the operating system's resolver library (`getaddrinfo`), which also reads `/etc/hosts`, follows the search domains in `/etc/resolv.conf`, and on macOS may route some domains to different resolvers (for example over a VPN). So **dig can succeed while your app fails, or the reverse**. To see what applications see, use `getent hosts api.example.com` on Linux or `dscacheutil -q host -a name api.example.com` on macOS. Inside Kubernetes, the `search` domains and `ndots:5` setting in the pod's `/etc/resolv.conf` mean a short name is tried with several suffixes first, which can add latency and surprising answers.

Java adds one more cache: the JVM caches successful lookups itself (`networkaddress.cache.ttl`, 30 seconds by default when no security manager is installed). A JVM can keep using an old IP briefly after the DNS answer changes.

## curl & openssl s_client {#c4-curl-openssl}

Once a name resolves and the host is reachable, the questions move up the stack: does TCP connect, does TLS succeed, and what does HTTP say? `curl` answers all three for HTTP services; `openssl s_client` digs into TLS alone.

### curl -v

`curl -v` prints each step of the conversation. Lines starting `*` are curl's notes, `>` is what was sent, `<` is what came back.

```bash
curl -v https://api.example.com/health
```

```text
* Host api.example.com:443 was resolved.
* IPv4: 198.51.100.20
*   Trying 198.51.100.20:443...
* Connected to api.example.com (198.51.100.20) port 443
* ALPN: curl offers h2,http/1.1
* TLSv1.3 (OUT), TLS handshake, Client hello (1):
* TLSv1.3 (IN), TLS handshake, Server hello (2):
* SSL connection using TLSv1.3 / TLS_AES_128_GCM_SHA256
* Server certificate:
*  subject: CN=api.example.com
*  expire date: Mar  2 23:59:59 2027 GMT
*  SSL certificate verify ok.
* ALPN: server accepted h2
> GET /health HTTP/2
> Host: api.example.com
> User-Agent: curl/8.7.1
>
< HTTP/2 200
< content-type: application/json
<
{"status":"UP"}
```

This one output walks through the lifecycle: resolution, TCP connect, TLS version and cipher, certificate subject and expiry, the negotiated HTTP version, the request and the response. The exact wording varies between curl versions, but the order does not. When a request fails, the **last successful line** tells you which layer broke.

curl's exit code also names the failure, which is handy in scripts and health checks:

| Exit code | Meaning | Layer |
|---|---|---|
| 6 | Could not resolve host | DNS |
| 7 | Failed to connect (refused or unreachable) | TCP |
| 28 | Operation timed out | Usually TCP connect, or a slow server |
| 35 | TLS/SSL handshake failed | TLS |
| 60 | Peer certificate cannot be authenticated | TLS (trust) |

Flags you will use constantly:

- `-I` sends a HEAD request and shows only headers; `-i` includes headers with a normal response.
- `-H 'Host: shop.example.com'` overrides the header, and `--resolve shop.example.com:443:10.0.3.7` makes curl use a chosen IP for that name **while keeping SNI and certificate checks correct**. That is how you test one specific backend behind a load balancer, or a new server before changing DNS.
- `--connect-timeout 3 --max-time 10` bound the connect phase and the whole request, so a hung check does not hang your script.
- `-k` skips certificate verification. Use it to confirm "everything works except trust", never as a fix.
- `-w` prints timing variables; that is covered in [[c4-connection-budget]].

### openssl s_client

When the problem is TLS — "handshake failure", "certificate unknown", "PKIX path building failed" in Java — `openssl s_client` shows the server's side of the handshake in full.

```bash
openssl s_client -connect api.example.com:443 -servername api.example.com -showcerts </dev/null
```

`-servername` sets SNI. OpenSSL 1.1.1 and later send it automatically when `-connect` uses a host name, but stating it makes the intent clear and matters when you connect by IP. Without the right SNI, a server hosting many sites may present its default certificate, which is a frequent cause of "wrong certificate" reports. `</dev/null` closes standard input so the command exits after the handshake instead of waiting for you to type.

In the output, look for the certificate chain (`Certificate chain`, each certificate's subject `s:` and issuer `i:`), the negotiated protocol and cipher, and the final `Verify return code: 0 (ok)`. A non-zero code names the problem: `10 (certificate has expired)`, `20 (unable to get local issuer certificate)` — usually the server forgot to send its intermediate certificate — or `62 (hostname mismatch)` when verification of the name was requested with `-verify_hostname`.

To read a certificate's key fields directly:

```bash
openssl s_client -connect api.example.com:443 -servername api.example.com </dev/null 2>/dev/null \
  | openssl x509 -noout -subject -issuer -dates -ext subjectAltName
```

`-dates` prints `notBefore` and `notAfter`; `-ext subjectAltName` (OpenSSL 1.1.1+) lists every name the certificate is valid for. Adding `-tls1_2` or `-tls1_3` to `s_client` forces a protocol version, which tells you whether an old client and a modern server have any version in common.

A missing intermediate certificate deserves special mention because it is confusing: browsers often still work (they cache intermediates or fetch them), while `curl`, Java and other servers fail with "unable to get local issuer certificate". `-showcerts` reveals it — the server sends only one certificate.

## ss, netstat & lsof {#c4-ss-lsof}

The previous tools look at the network from the outside. `ss`, `netstat` and `lsof` look at one machine's sockets from the inside: what is listening, on which address, owned by which process, and in what state each connection is. They answer questions like "is my service actually listening?", "who is already using port 8080?" and "why do we have 20,000 connections in TIME_WAIT?"

### ss (Linux)

`ss` (socket statistics) is the modern Linux tool, part of `iproute2`. It replaced `netstat`, which comes from the older `net-tools` package and is no longer installed by default on many distributions.

```bash
sudo ss -tlnp
```

```text
State   Recv-Q  Send-Q  Local Address:Port  Peer Address:Port  Process
LISTEN  0       4096        127.0.0.1:5432       0.0.0.0:*      users:(("postgres",pid=812,fd=6))
LISTEN  0       100           0.0.0.0:22         0.0.0.0:*      users:(("sshd",pid=640,fd=3))
LISTEN  0       100                 *:8080             *:*      users:(("java",pid=2231,fd=41))
```

The flags read as: `-t` TCP, `-l` listening sockets only, `-n` numeric (do not resolve names — faster and unambiguous), `-p` show the process (needs root to see other users' processes). Use `-u` for UDP, and `-a` for all states.

The **Local Address** column answers the most common container and VM question. PostgreSQL here listens on `127.0.0.1`, the loopback address, so it accepts connections **only from the same machine**. A client on another host, or in another container, gets "connection refused" even though the database is running. `0.0.0.0` (or `*`) means all IPv4 interfaces. Binding a service to loopback by accident — the default for many databases and dev servers — is one of the top causes of "works locally, fails from outside".

For listening sockets, **Recv-Q** is the number of completed connections waiting for the application to `accept()` them, and **Send-Q** is the maximum backlog. A Recv-Q near Send-Q means the application is not accepting fast enough, and new connections will start to fail or stall.

Other useful forms:

- `ss -tan state established '( dport = :5432 )'` — established connections to PostgreSQL; count them to check pool sizes.
- `ss -tan state time-wait | wc -l` — sockets in TIME_WAIT. Large numbers are normal on a busy client that opens many short connections; they point at missing connection reuse more than at a fault ([[c4-time-wait]]).
- `ss -ti dst 10.0.2.15` — internal TCP details per connection: `rtt`, congestion window `cwnd`, and `retrans` counts. Rising retransmissions are direct evidence of packet loss ([[c4-packet-loss-retransmission]]).

### netstat and lsof (and macOS)

macOS has no `ss`. There, `netstat -an -p tcp` lists TCP sockets and their states, and `lsof` is usually the better tool. `lsof` ("list open files") works because a socket is a file descriptor:

```bash
lsof -nP -iTCP:8080 -sTCP:LISTEN
```

```text
COMMAND  PID  USER   FD   TYPE  DEVICE  SIZE/OFF NODE NAME
java    2231  app    41u  IPv6  0x9f3e       0t0  TCP *:8080 (LISTEN)
```

`-n` and `-P` disable host-name and port-name lookup; `-iTCP:8080` selects TCP sockets on port 8080; `-sTCP:LISTEN` keeps only listening ones. This is the answer to "Address already in use" when starting a server: it tells you exactly which process holds the port. `lsof -p 2231 -a -i` lists every network socket of one process, and `lsof -p 2231 | wc -l` counts all its file descriptors — useful when a Java service fails with "Too many open files" because it leaks connections.

On Linux, `ss` is faster than `lsof` on machines with many sockets, because it reads kernel socket tables directly rather than scanning every process's descriptors.

## tcpdump & Wireshark {#c4-tcpdump-wireshark}

Every other tool reports what a program *thinks* happened. A packet capture shows what actually crossed the wire. When two teams argue — "our service sends the request", "we never receive it" — a capture on each side settles it.

### tcpdump

`tcpdump` captures packets on an interface and prints a line per packet. It needs root (or the right capabilities) because it puts the interface into capture mode.

```bash
sudo tcpdump -i any -nn -c 6 'host 10.0.2.15 and tcp port 5432'
```

`-i any` captures on all interfaces (Linux; on macOS name an interface such as `en0`). `-nn` disables name and port resolution. `-c 6` stops after six packets. The quoted expression is a **BPF** (Berkeley Packet Filter) filter, applied in the kernel so you only pay for the packets you want. Filters combine `host`, `net`, `port`, `src`, `dst`, `tcp`, `udp` and `icmp` with `and`, `or` and `not`.

```text
10:41:02.113 IP 10.0.1.4.51544 > 10.0.2.15.5432: Flags [S], seq 3021, win 64240, length 0
10:41:02.114 IP 10.0.2.15.5432 > 10.0.1.4.51544: Flags [S.], seq 7781, ack 3022, win 65160, length 0
10:41:02.114 IP 10.0.1.4.51544 > 10.0.2.15.5432: Flags [.], ack 7782, win 502, length 0
10:41:02.115 IP 10.0.1.4.51544 > 10.0.2.15.5432: Flags [P.], seq 3022:3063, ack 7782, length 41
10:41:02.117 IP 10.0.2.15.5432 > 10.0.1.4.51544: Flags [P.], seq 7782:7806, ack 3063, length 24
10:41:07.402 IP 10.0.1.4.51544 > 10.0.2.15.5432: Flags [F.], seq 3063, ack 7806, length 0
```

The **Flags** field is the key. `[S]` is SYN, `[S.]` is SYN-ACK (the dot means ACK), `[.]` a bare ACK, `[P.]` data pushed with an ACK, `[F.]` FIN (orderly close) and `[R]` or `[R.]` a reset. The first three lines are the handshake ([[c4-tcp-handshake]]), then a request and response, then a close. Sequence numbers are shown relative to the start for readability.

The patterns that diagnose problems:

- **SYN, then nothing, then the same SYN again after about 1 s, 2 s, 4 s** — the SYN or its reply is being dropped, typically by a firewall or security group. The client will report a connect timeout.
- **SYN answered by `[R.]`** — the host is up but nothing listens on that port (or a firewall rejects actively). The client reports "connection refused".
- **Data segments repeated with the same sequence numbers** — retransmissions, evidence of loss.
- **Handshake completes, then a reset right after the ClientHello** — often a TLS or protocol mismatch, or a proxy that dislikes the SNI.

Printing to the screen is fine for a quick look. For anything longer, write to a file and analyse it elsewhere: `sudo tcpdump -i eth0 -nn -w /tmp/capture.pcap 'port 443'`, then copy the file off the server. Bound the capture with `-c` or `-G`/`-W` rotation so you do not fill the disk on a busy host.

### Wireshark

Wireshark reads the same `.pcap` files with a graphical interface and decodes hundreds of protocols, so you see DNS questions, TLS handshake messages and HTTP requests as structured fields. Its **display filters** (a different syntax from BPF capture filters) are how you find the interesting packets in a large capture:

| Display filter | Shows |
|---|---|
| `tcp.flags.reset == 1` | Resets |
| `tcp.analysis.retransmission` | Retransmitted segments, as Wireshark's analysis detected them |
| `tls.handshake.type == 1` | TLS ClientHellos (inspect SNI and offered versions) |
| `dns.flags.rcode != 0` | DNS errors such as NXDOMAIN |
| `http.response.code >= 500` | HTTP server errors (plain HTTP or decrypted HTTPS) |

"Follow TCP Stream" reassembles one connection into a readable conversation. Statistics → Conversations ranks connections by bytes, which finds the noisy one quickly.

Encrypted traffic shows only TLS records, not HTTP. For your own clients, curl, Firefox and Chrome can write session keys to the file named by the `SSLKEYLOGFILE` environment variable; pointing Wireshark at that file decrypts the capture. Captures can contain passwords, tokens and personal data, so treat `.pcap` files as sensitive and get permission before capturing on shared or production systems.

## Layered Connectivity Diagnosis {#c4-layered-debugging}

The tools above are only useful with a method. The method is: **test one layer at a time, starting from the bottom, and stop at the first layer that fails**. Everything above a failing layer will also fail, so its errors are noise.

The error message usually tells you where to start. These are the signatures to recognise; the Java exceptions are what a `HttpClient` or JDBC driver throws:

| Symptom | What it means | Layer | Typical causes |
|---|---|---|---|
| `UnknownHostException`, "Name or service not known", curl exit 6 | Name did not resolve | DNS | Typo, missing record, wrong resolver, search-domain issue |
| "Connection refused", `ConnectException`, curl exit 7 | Host replied with a TCP reset | TCP / process | Nothing listening, bound to `127.0.0.1`, wrong port, service crashed |
| "Connect timed out", curl exit 28 during connect | No reply to SYN at all | Network / firewall | Security group or firewall dropping, wrong IP, no route |
| "No route to host" | A router or the host's stack reported it unreachable | IP | Host down on local subnet, firewall sending ICMP unreachable |
| `SSLHandshakeException`, "PKIX path building failed", curl 35/60 | TLS could not complete or trust failed | TLS | Expired cert, missing intermediate, unknown CA, version mismatch, wrong SNI |
| "Read timed out" after connecting | Connected, but the server did not answer in time | Application | Slow query, deadlock, overloaded server |
| HTTP 502 / 504 | A proxy could not reach, or gave up on, its upstream | Behind the proxy | Upstream down, wrong upstream port, upstream slower than proxy timeout |

The refused-versus-timed-out distinction is worth committing to memory. **Refused is fast and means a host answered**: the network path works, so look at the process and port. **Timed out is slow and means silence**: look at firewalls, security groups, routes and whether the IP is right.

When the message does not settle it, work up the layers explicitly:

```mermaid title="Bottom-up diagnosis of an unreachable service"
flowchart TD
    A["Does the name resolve? dig / getent"] -->|no| A1["Fix DNS: record, resolver, search domain"]
    A -->|yes| B["Is the right IP reachable? ping / traceroute / mtr"]
    B -->|"no reply (ICMP may be blocked)"| C
    B -->|yes| C["Does TCP connect? nc -vz host port / curl -v"]
    C -->|refused| C1["On the server: ss -tlnp / lsof. Listening? Bound to which address?"]
    C -->|timeout| C2["Firewall, security group, route, NAT"]
    C -->|connects| D["Does TLS succeed? openssl s_client"]
    D -->|fails| D1["Cert chain, expiry, SNI, TLS version, trust store"]
    D -->|ok| E["Does HTTP succeed? curl -v, logs"]
    E -->|"4xx / 5xx / slow"| E1["Application, proxy config, upstream timeouts"]
```

`nc -vz host port` (netcat) is the quickest pure TCP test: it attempts a connection and reports success, refusal or timeout with nothing else in the way.

### A worked diagnosis

A Spring Boot service in a container logs `java.net.ConnectException: Connection refused` when calling `http://inventory:8080`. Work through it:

1. **DNS.** The error is "refused", not `UnknownHostException`, so the name resolved. Confirm from inside the container: `getent hosts inventory` returns `172.18.0.5`.
2. **TCP.** "Refused" means `172.18.0.5` answered with a reset. The network path is fine; the question is the process. From the calling container, `nc -vz inventory 8080` also reports refused.
3. **The server's sockets.** Inside the inventory container, `ss -tlnp` shows `LISTEN 127.0.0.1:8080 ... java`. The service is listening on loopback only, so connections arriving on `172.18.0.5` are refused.
4. **Fix and confirm.** Set the bind address to all interfaces (`server.address=0.0.0.0`, or remove a setting that pinned it to `localhost`), restart, and `curl -v http://inventory:8080/actuator/health` returns 200.

Notice what was *not* done: nobody pinged anything, restarted the database or edited firewall rules. Each step used the previous answer to choose the next test.

Two habits make this method reliable. First, **test from where the failing client runs** — the same container, host, subnet and VPN state — because DNS, routes and firewall rules all depend on location. Second, **change one thing at a time and re-test**, so you know which change fixed it.

## In real systems

Production troubleshooting uses these tools inside a larger system. Health checks in load balancers and Kubernetes probes are automated versions of `curl` against an endpoint. Synthetic monitoring runs scripted requests from many regions so you learn about a DNS or TLS failure before users do. Certificate-expiry alerts are an automated `openssl x509 -dates`. Service meshes and cloud flow logs record connection attempts and rejections, which is how you see that a security group dropped SYNs without capturing packets ([[c4-cloud-networking]]).

Minimal container images often lack all of these tools. Teams handle that with debug sidecars or ephemeral containers (`kubectl debug`) carrying `curl`, `dig`, `ss` and `tcpdump`, which share the target pod's network namespace and therefore see exactly what the application sees.

## Trade-offs and alternatives

Each tool trades detail against effort. `curl -v` and the error message solve most problems in a minute. Packet captures solve almost anything but take time to read, need privileges and can expose sensitive data. ICMP-based tools are fast but can be misleading where ICMP is filtered; TCP-based checks (`nc`, `traceroute -T`, `curl`) test what the application really uses. Prefer the least invasive tool that can answer the question, and escalate only when it cannot.

## Common mistakes

- **Concluding a host is down because ping fails.** ICMP is often blocked. Test the real port with `nc` or `curl` before deciding.
- **Trusting `dig` to show what the application sees.** It skips `/etc/hosts`, search domains and OS-level resolver rules. Use `getent hosts` or the macOS equivalent, and remember the JVM's own DNS cache.
- **Reading an intermediate `* * *` or lossy hop in traceroute as the fault.** Only loss and latency that persist to the final hop matter.
- **Using `curl -k` and calling it fixed.** It hides a real certificate problem that every other client will hit.
- **Treating "refused" and "timed out" as the same failure.** They point at different layers — process versus firewall or routing.
- **Binding a service to `localhost` inside a container.** Other containers cannot reach it. Check the Local Address column of `ss -tlnp`.
- **Testing from your laptop instead of from the failing client's environment.** Different DNS, routes and firewall rules give different answers.

## Interview perspective

**"What happens when you type a URL and press Enter?"** Give the ordered steps — URL parsing and HSTS, cache, DNS resolution through the resolver hierarchy, TCP handshake, TLS handshake with SNI and certificate verification, the HTTP request with ALPN-negotiated version, load balancers and proxies on the server side, the response, then rendering. Strong answers count round trips and mention connection reuse and HTTP/3.

**"A service can't reach the database. How do you debug it?"** Describe the layered method and the error signatures. Mention checking from the client's environment, and the refused-versus-timeout distinction. A good follow-up is "and if it only fails sometimes?" — then talk about multiple DNS answers with one bad backend, connection pool exhaustion, retransmissions seen in `ss -ti`, and capturing with tcpdump while it happens.

**"How does traceroute work?"** Increasing TTL, ICMP Time Exceeded from each router, Port Unreachable or Echo Reply from the destination, and why stars appear.

## Practice

1. Run `dig +trace` on a domain you use. Identify the root, TLD and authoritative servers in the output, and the TTL of the final answer.
2. Start a small server bound to `127.0.0.1:9000` (for example `python3 -m http.server 9000 --bind 127.0.0.1`). Use `ss -tlnp` or `lsof` to see its address, connect with `curl` via `127.0.0.1` and via your machine's LAN IP, and explain the difference.
3. Run `curl -v` against a site and label each line with the lifecycle step it belongs to.
4. Capture your own request with `sudo tcpdump -nn -c 10 port 80` while running `curl http://example.com`, and identify the handshake, request, response and close.
5. Write down, from memory, the layer and two likely causes for each of: `UnknownHostException`, "connection refused", "connect timed out", "PKIX path building failed", HTTP 504.

```quiz
Q: A client gets "connection refused" immediately when connecting to 10.0.2.15:5432. What does this most directly tell you?
- [ ] A firewall between client and server is silently dropping packets
- [x] The host answered with a TCP reset, so the path works but nothing accepted the connection on that address and port
- [ ] DNS resolution failed
- [ ] The TLS certificate is invalid
> A refusal is an active reply (RST), so packets reach the host and come back. The usual cause is no process listening, or a process bound only to `127.0.0.1`. Silent dropping produces a timeout instead, and DNS and TLS failures have their own distinct errors.
```

```quiz
Q: `dig api.example.com` returns the new IP, but your Java application keeps connecting to the old one. Which explanation is NOT a plausible cause?
- [ ] An entry for the name in `/etc/hosts` on the application host
- [ ] The JVM's own DNS cache still holding the old address
- [ ] The application's resolver uses a different server or search domain than the one dig queried
- [x] dig always reads `/etc/hosts`, so the two must agree
> dig sends DNS queries straight to a server and ignores `/etc/hosts` and OS resolver rules, which is exactly why it can disagree with an application. The other three are real causes; `getent hosts` shows what the OS resolver returns.
```

```quiz
Q: In a traceroute, hop 4 shows `* * *` but hops 5 to 9 reply normally and the destination is reached. What is the best conclusion?
- [ ] Packets are being lost at hop 4
- [x] Hop 4 forwards traffic but does not send ICMP Time Exceeded replies, which is common and harmless
- [ ] The destination is blocking ICMP
- [ ] Hop 4 is the cause of the latency
> Later hops answering proves packets pass through hop 4. Routers often rate-limit or ignore ICMP generation. Only loss or latency that persists to the final hop affects your traffic.
```

```quiz
Q: In a tcpdump capture you see a client send `Flags [S]` to port 443 three times at roughly 1 s, 2 s and 4 s intervals, with no reply. What will the client report?
- [ ] Connection refused
- [x] A connect timeout
- [ ] A TLS handshake failure
- [ ] HTTP 502
> Repeated SYNs with no SYN-ACK and no RST mean the packets or replies are being dropped, typically by a firewall or security group, so the client eventually times out. A reset would produce "refused", and TLS never starts because TCP never connected.
```

## Quick revision {#quick-revision}

- **URL lifecycle:** parse URL (HSTS upgrade) → cache → DNS → TCP handshake (1 RTT) → TLS 1.3 with SNI, cert check, ALPN (1 RTT) → HTTP request → LB / proxy / app → response → render. HTTP/3 merges transport and TLS over QUIC.
- **ping:** ICMP Echo Request/Reply; gives RTT, loss, jitter. Success proves reachability; failure proves little because ICMP is often blocked.
- **traceroute:** increasing TTL; routers return ICMP Time Exceeded; Linux/macOS default UDP probes, Windows ICMP. `* * *` at a middle hop is usually harmless; judge by the final hop. `mtr` for continuous per-hop stats; `traceroute -T` for TCP.
- **dig:** status (NOERROR, NXDOMAIN, SERVFAIL), flags (`aa` authoritative), ANSWER with remaining TTL, SERVER. `@server`, `+short`, `+trace`, `-x`. It bypasses `/etc/hosts` — use `getent hosts` to see what apps see. JVM caches lookups too.
- **curl:** `-v` shows each layer; last good line locates the failure. Exit 6 DNS, 7 connect, 28 timeout, 35 TLS, 60 trust. `--resolve` to target one IP with correct SNI; `--connect-timeout`, `--max-time`; `-k` diagnoses, never fixes.
- **openssl s_client:** `-connect host:443 -servername host -showcerts`; check chain and `Verify return code`. Missing intermediate breaks curl/Java while browsers may work. `openssl x509 -noout -dates -ext subjectAltName`.
- **ss / lsof:** `ss -tlnp` for listeners and processes; `127.0.0.1` binding refuses outside clients; LISTEN Recv-Q near Send-Q means accept backlog full; `ss -ti` shows rtt, cwnd, retrans. macOS: `lsof -nP -iTCP:port -sTCP:LISTEN`, `netstat -an`.
- **tcpdump:** `-i any -nn`, BPF filters, `-w file.pcap`. Flags `[S]`, `[S.]`, `[.]`, `[P.]`, `[F.]`, `[R]`. Repeated SYNs = dropped; SYN→RST = refused. Wireshark display filters; `SSLKEYLOGFILE` to decrypt your own TLS.
- **Method:** bottom-up, stop at first failing layer, test from the client's environment, change one thing at a time. Refused = host answered (check process/bind); timeout = silence (check firewall/route).

## Key takeaways {#key-takeaways}

- A network request is a fixed sequence of steps, and each step fails with a recognisable error; locating the first failing step is the whole job.
- The error message is your first clue: DNS errors, "refused", "timed out", TLS errors and 502/504 each point to a different layer.
- Every tool observes particular layers — dig for DNS, ping and traceroute for IP reachability, nc and curl for TCP and HTTP, openssl for TLS, ss and lsof for local sockets, tcpdump for the wire.
- Silence is ambiguous: ICMP filtering makes ping and traceroute misleading, so confirm with tests that use the real protocol and port.
- Tools that query DNS directly do not see what applications see; check the OS resolver and the JVM cache.
- Test from where the failing client runs, and change one thing at a time.
