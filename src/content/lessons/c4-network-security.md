---
summary: Network security is the set of controls that decide who may talk to what, protect data while it moves, and keep services reachable under attack. You will learn identity versus permission, encryption in transit, firewalls, segmentation and zero trust, VPNs and IPsec, intrusion detection, DDoS defence and rate limiting, and why some popular controls such as MAC filtering protect far less than they appear to.
difficulty: intermediate
minutes: 80
objectives:
  - Distinguish authentication from authorization and place each check correctly in a request path
  - Explain what encryption in transit protects, what it leaves exposed, and where TLS terminates in a real system
  - Compare stateless and stateful firewalls and write a default-deny rule set for a small service
  - Design a segmented network with a DMZ and explain how zero trust changes the role of the perimeter
  - Explain how SYN floods and volumetric attacks work and implement a token-bucket rate limiter
  - Evaluate VPNs, IDS/IPS and MAC filtering by what they actually stop
---

## Introduction

A backend service connected to a network is reachable by anything that can route a packet to it. Most of those packets are legitimate: users, other services, health checks. Some are not: scanners probing every port on the internet within minutes of a new address appearing, credential-stuffing bots, an attacker who has compromised one laptop inside the office and now wants the database, or a botnet trying to knock the service offline.

**Network security** is the discipline of controlling that reachability and protecting what crosses it. It answers four questions, and the rest of this lesson is organised around them:

1. **Who is this, and what may they do?** Authentication and authorization.
2. **Can anyone on the path read or change the data?** Encryption in transit.
3. **Which machines may talk to which, on which ports?** Firewalls, segmentation, VPNs and zero trust.
4. **How do we notice attacks and stay available during them?** Intrusion detection and prevention, DDoS defence, rate limiting.

No single control answers all four. The working principle is **defence in depth**: layer independent controls so that the failure of one (a leaked password, a misconfigured firewall rule, an unpatched server) does not hand the attacker everything. A backend engineer meets these controls daily: writing security-group rules, choosing where TLS terminates, adding a rate limiter to a login endpoint, deciding whether an internal service still needs to check tokens. This lesson gives you the model behind those decisions.

## Before you start

- **IP addresses, ports and routing** — packets are addressed by IP and port, and routers forward them. See [[c4-ip-addressing]] and [[c4-routing-nat]].
- **TCP** — connections, the three-way handshake and connection state. See [[c4-tcp]].
- **TLS** — the handshake and certificates. This lesson builds on it rather than repeating it. See [[c4-tls]].
- **HTTP** — requests, headers and status codes. See [[c4-http]].
- **Data link layer** — what a MAC address is and that it is only meaningful on the local network segment. See [[c4-ethernet-data-link]].

## The intuition

Think of a secure office building. At the street door a guard checks your badge photo against your face: that is **authentication**, establishing who you are. Your badge opens some floors and not others: that is **authorization**. Documents sent between offices travel in sealed, tamper-evident envelopes: **encryption in transit**. The building has a lobby open to visitors, separated from the offices by locked doors: a **DMZ** and **segmentation**. Cameras record the corridors and a guard watches for odd behaviour: **intrusion detection**. A turnstile limits how fast people can enter so a crowd cannot crush the lobby: **rate limiting**.

The analogy carries one important lesson and breaks in one important way. The lesson: an old-fashioned building trusts anyone who is already inside, so a single tailgater at the front door can walk everywhere. Modern network design, called **zero trust**, checks the badge at every door instead. The break: in a building an intruder has to be physically present, while on a network an attacker can be anywhere, can try millions of times per second, and can forge return addresses. Controls that rely on "they would have to be here" or "they would not bother" fail on networks.

## Authentication vs Authorization {#c4-authentication-authorization}

**Authentication** (often shortened to *authn*) answers "who are you?" It is the process of verifying a claimed identity using evidence: a password, a one-time code, a private key, a signed token, a client certificate. **Authorization** (*authz*) answers "are you allowed to do this?" It takes an identity that has already been established and decides whether a specific action on a specific resource is permitted.

The order matters. Authorization without authentication is meaningless, because you are making a permission decision about an identity you have not verified. Authentication without authorization is a common and serious bug: the system checks that a request comes from *some* logged-in user and then lets that user do anything.

A concrete example shows the difference. Alice logs in to a banking API and receives a token. She then calls:

```http
GET /accounts/1042/statements HTTP/1.1
Authorization: Bearer eyJhbGciOi...
```

Authentication validates the token: the signature is correct, it has not expired, it was issued by our identity provider, and its subject is `alice`. That proves the request is from Alice. Authorization then asks a separate question: does Alice own account 1042, or hold a role that may read it? If the code skips that second check, Alice can change `1042` to `1043` and read Bob's statements. This bug class has a name, **Insecure Direct Object Reference (IDOR)**, and the OWASP API Security Top 10 lists its general form, *Broken Object Level Authorization*, first. The response codes reflect the distinction too: HTTP `401 Unauthorized` (badly named) means "not authenticated, send credentials", while `403 Forbidden` means "authenticated, but not allowed".

### Factors and credentials

Authentication evidence falls into three **factors**: something you know (a password), something you have (a phone, a hardware key, a private key file) and something you are (a fingerprint). **Multi-factor authentication (MFA)** requires two different factors, so a phished password alone is not enough. Two passwords are not MFA; they are the same factor twice.

Machines authenticate too. A service calling another service may present an API key (a shared secret, weak because it is long-lived and easily leaked), a signed token such as a JSON Web Token (JWT) obtained from an identity provider (see [[c9-jwt]] and [[c9-oauth2]]), or a client certificate in **mutual TLS (mTLS)**, where both sides of the TLS handshake prove possession of a private key ([[c4-tls]] covers the handshake).

### Authorization models

Once identity is known, the common ways to express permissions are:

| Model | Decision is based on | Example |
|---|---|---|
| Access Control List (ACL) | A list attached to the resource | File readable by `alice`, `bob` |
| Role-Based Access Control (RBAC) | Roles granted to the identity | `support-agent` may read tickets |
| Attribute-Based Access Control (ABAC) | Attributes of user, resource, environment | Allowed if `user.dept == doc.dept` and during working hours |
| Relationship-based (ReBAC) | Graph of relationships | May edit if member of the folder's owning team |

RBAC is the usual starting point because roles are easy to audit. It struggles with per-object rules ("only the owner of this account"), which is exactly where IDOR bugs live, so real systems combine a role check with an ownership check in the data layer.

### Where the checks live on a network

In a typical deployment, authentication often happens at the edge: an API gateway or reverse proxy validates the token and forwards the request. It is tempting to let internal services trust anything that arrives from the gateway. That is the perimeter mindset, and it fails when anything inside is compromised. A safer design passes the verified identity along (the original token, or a short-lived internal token) and has each service make its own authorization decision, ideally also authenticating the *calling service* with mTLS. Authorization in particular cannot be centralised entirely at the gateway, because only the service that owns the data knows that account 1042 belongs to Bob.

> [!MISTAKE] "The user is logged in, so the request is allowed"
> Checking authentication and forgetting the per-object authorization check is the most common access-control bug in APIs. Every handler that takes a resource id from the request must verify the caller may act on *that* id, typically by including the owner in the query (`WHERE id = ? AND owner_id = ?`).

## Encryption in Transit {#c4-encryption-transit}

**Encryption in transit** means protecting data while it travels across a network so that anyone on the path, a Wi-Fi access point, an Internet Service Provider (ISP), a compromised router, a cloud provider's internal network, can neither read it nor change it undetected. It is distinct from **encryption at rest**, which protects data stored on disk; you normally need both, because they defend against different attackers.

Without encryption, every hop sees the bytes. On a shared Wi-Fi network a passive attacker can capture plaintext HTTP requests including cookies and passwords. An active attacker, a **man-in-the-middle (MITM)**, can go further: modify responses, inject scripts, or impersonate the server. Encryption in transit must therefore provide three things together: confidentiality (no reading), integrity (no undetected changes) and authentication of the endpoint (you are talking to the real server, not the attacker). Encryption without authentication is nearly worthless against an active attacker, because you would establish a perfectly private channel with the impostor.

### The standard tools

**TLS** is the default for application traffic: HTTPS, gRPC, database drivers, message brokers. TLS 1.3 (RFC 8446, 2018) removed the weak options of earlier versions, and TLS 1.0 and 1.1 were formally deprecated in RFC 8996 (2021). Configure servers for TLS 1.2 and 1.3 only. The full mechanism is in [[c4-tls]].

**IPsec** encrypts at the IP layer and is mostly used for site-to-site VPNs (see the VPN section below). **SSH** encrypts remote shells and file transfer. **WireGuard** is a modern VPN protocol. **QUIC**, the transport under HTTP/3, has TLS 1.3 built in, so it cannot run unencrypted at all ([[c4-http3]]).

### What encryption in transit does not hide

TLS protects the *contents* of the connection. Several things remain visible to an observer on the path:

- The source and destination **IP addresses** and ports, because routers need them.
- The **DNS lookup** that preceded the connection, unless the client uses DNS over HTTPS or DNS over TLS ([[c4-dns]]).
- The server name in the TLS **Server Name Indication (SNI)** field, sent in clear in the ClientHello in TLS 1.3 unless Encrypted Client Hello (ECH) is used, which is still being rolled out.
- **Timing and sizes** of messages, which can leak which page was loaded.

It also protects nothing once data arrives. A server that decrypts a request and then logs the full body, password included, has defeated encryption in transit by its own hand.

### Where TLS terminates

In production, the TLS connection from a browser rarely ends at your application process. It usually ends at a load balancer, CDN or reverse proxy (**TLS termination**), which then forwards the request to the backend ([[c4-reverse-proxies]], [[c4-load-balancers]]). The question is what happens on that second hop.

```mermaid title="Three ways to handle TLS behind a load balancer"
flowchart LR
  C[Client] -->|TLS| LB1["LB terminates"] -->|plain HTTP| A1[App]
  C2[Client] -->|TLS| LB2["LB terminates"] -->|"new TLS"| A2[App]
  C3[Client] -->|TLS| LB3["LB passes through"] -->|"same TLS"| A3[App]
```

Termination with plaintext behind it is simple and was once standard, on the theory that the internal network was trusted. The revelation in 2013 that intelligence agencies were tapping links between major providers' data centres changed that view; those providers then encrypted internal traffic. Today the recommended practice is **re-encryption** (a new TLS connection to the backend, often mTLS) so that traffic is encrypted on every hop. **Passthrough** keeps end-to-end encryption to the app, at the cost that the load balancer cannot read HTTP headers to route by path or add headers. A **service mesh** automates re-encryption by giving each service a sidecar proxy that does mTLS for it ([[c4-cloud-networking]] covers meshes).

> [!WARNING] Disabling certificate checks
> Code such as a trust-all `TrustManager` in Java, `verify=False` in Python `requests`, or `NODE_TLS_REJECT_UNAUTHORIZED=0` keeps the encryption and removes the authentication. The connection is now open to any man-in-the-middle. Fix the trust store instead of disabling verification.

## Firewalls & Stateful Filtering {#c4-firewalls}

A **firewall** is a device or piece of software that inspects network traffic and allows or blocks it according to a set of rules. Its job is to shrink the **attack surface**: the set of services an attacker can reach at all. A database that only the application servers can connect to is far harder to attack than one listening on the public internet, even if both use the same password.

Firewalls appear at many places: a hardware appliance at a network edge, the Linux kernel's netfilter (configured through `nftables` or the older `iptables`), Windows Defender Firewall on a laptop, and, in the cloud, security groups and network ACLs that you configure through an API ([[c4-cloud-networking]]).

### Rules and the default policy

A rule matches packets on fields from their headers, the classic **5-tuple**: protocol, source IP, source port, destination IP, destination port. Each rule has an action: allow (accept), drop (discard silently) or reject (discard and tell the sender). Rules are evaluated in order, and the first match wins in most firewalls. If no rule matches, the **default policy** applies.

The single most important design choice is the default. **Default deny** blocks everything not explicitly allowed; **default allow** permits everything not explicitly blocked. Default deny is the correct choice for inbound traffic, because you can list the few services you intend to expose, but you cannot list every attack. With default allow, a developer who starts a debug server on port 8000 has exposed it to the world without knowing.

### Stateless filtering and its problem

A **stateless** (packet) filter judges each packet on its own, with no memory of earlier packets. That creates a problem with return traffic. Suppose a web server must be reachable on port 443 and must also call an external API. Its outbound request leaves from an **ephemeral port** chosen by the operating system (on Linux the default range is 32768 to 60999) and the reply comes back to that port. A stateless filter cannot tell that reply from an unsolicited packet sent to the same port, so you must add a broad rule like "allow inbound TCP to ports 32768–60999 from anywhere". That opens a large hole. Stateless filters used to approximate this with "allow if the TCP ACK flag is set", which attackers bypass by setting the flag.

### Stateful filtering

A **stateful** firewall keeps a **connection tracking table** of flows it has seen. When an allowed outbound connection starts, it records the 5-tuple. Packets that belong to a known flow are allowed back in automatically; packets that do not match any flow and do not match an allow rule are dropped. Linux exposes this through conntrack states such as `NEW`, `ESTABLISHED`, `RELATED` and `INVALID`.

```mermaid title="Stateful firewall decision for an inbound packet"
flowchart TD
  P[Packet arrives] --> T{"Matches a tracked flow?"}
  T -->|yes| A[Allow]
  T -->|no| R{"Matches an allow rule?"}
  R -->|yes| N["Allow and add flow to table"]
  R -->|no| D["Drop (default deny)"]
```

Here is a minimal stateful rule set for a host that serves HTTPS and allows SSH only from an office network, written for `nftables` (Linux). The address range `203.0.113.0/24` is reserved for documentation.

```bash title="/etc/nftables.conf (excerpt)"
table inet filter {
  chain input {
    type filter hook input priority 0; policy drop;

    ct state established,related accept   # replies to our own connections
    ct state invalid drop
    iif "lo" accept                       # local processes talking to each other
    tcp dport 443 accept                  # public HTTPS
    ip saddr 203.0.113.0/24 tcp dport 22 accept   # SSH from office only
    icmp type echo-request limit rate 5/second accept
  }
}
```

Reading it top to bottom: the chain's `policy drop` makes default deny. The first rule lets in anything that belongs to a connection the host already knows about, which is what removes the need for an ephemeral-port hole. Loopback is allowed so local services work. Only two services are exposed. Ping is allowed but rate-limited. This file was not loaded on a live host for this lesson; the syntax follows the nftables documentation.

### What firewalls do not see

A classic network firewall decides on addresses and ports. It cannot tell a legitimate HTTPS request on port 443 from an SQL-injection attempt on port 443, because both are allowed traffic to an allowed port, and the payload is encrypted anyway. Inspecting application content needs a **Web Application Firewall (WAF)**, which sits where TLS is terminated and examines HTTP requests, or a next-generation firewall that identifies applications. Firewalls also say nothing about *who* the user is; an allowed IP range can contain an attacker. That limit is what motivates the next two sections.

## Segmentation, DMZ & Zero Trust {#c4-network-segmentation}

**Network segmentation** is dividing a network into separate zones and controlling the traffic between them, so that compromising one machine does not give an attacker direct reach to every other machine. Its purpose is to limit **lateral movement**, the step where an attacker who got into something unimportant (a printer, a developer laptop, a public web server) pivots towards something valuable (a database, a payment system).

A **flat network**, where every host can reach every other host, makes lateral movement trivial. Many well-known breaches followed that pattern: the attacker entered through a low-value system, such as a supplier's access or a misconfigured server, and moved freely because nothing inside stopped them.

### Zones and the DMZ

The classic segmented design has three zones:

- The **internet**, untrusted.
- A **DMZ** (demilitarised zone, also called a perimeter network) holding the systems that must accept connections from the internet: load balancers, reverse proxies, mail relays, public web servers.
- The **internal network**, holding application servers, databases and staff machines, which accepts no connections from the internet at all.

```mermaid title="A three-tier segmented design"
flowchart LR
  I[Internet] -->|"443 only"| D["DMZ: load balancer / reverse proxy"]
  D -->|"8080 only"| A["App tier"]
  A -->|"5432 only"| DB[("Database tier")]
  I -.->|blocked| A
  I -.->|blocked| DB
  D -.->|blocked| DB
```

Each arrow is a firewall rule; everything not drawn is denied. If an attacker compromises the reverse proxy in the DMZ, they still cannot connect to the database, because the only allowed path to port 5432 is from the app tier. They would have to compromise the app tier as well. Each extra step is another chance to be stopped or detected. Segmentation is implemented with VLANs and firewalls in a data centre, and with subnets, security groups and network ACLs in the cloud ([[c4-vpc-subnets]] shows the cloud version with public and private subnets).

**Microsegmentation** takes the idea down to individual workloads: instead of "app tier may reach database tier", the rule is "the `orders` service may reach the `orders` database on 5432", and nothing else may. Kubernetes NetworkPolicies and cloud security groups that reference each other are common ways to express it.

### Why the perimeter is not enough

The DMZ design assumes that the inside is trustworthy once traffic has passed the perimeter. That assumption has weakened. Staff work from home and cafés. Services run across several clouds and SaaS products. A single phished laptop or a malicious dependency puts the attacker *inside*. A perimeter-only design is sometimes described as "hard shell, soft centre".

### Zero trust

**Zero trust** is a security model that removes implicit trust based on network location. Its core rule is that every request is authenticated and authorized on its own merits, whether it comes from the internet or from the next rack. NIST Special Publication 800-207 (2020) is the reference description. In practice it means:

- **Strong identity for every user and every workload.** Users sign in with MFA through a central identity provider; services carry cryptographic identities, typically certificates used for mTLS.
- **Per-request authorization**, considering identity, device health and context, not "is the source IP in 10.0.0.0/8?".
- **Least privilege**: each identity gets only the access it needs, for as short a time as practical.
- **Encrypt everything**, including internal traffic.
- **Assume breach** and log enough to investigate.

Google's BeyondCorp, described in papers from 2014 onwards, is the best-known large-scale example: employees reach internal applications through an access proxy that checks user and device, rather than through a VPN into a trusted network.

Zero trust does not mean "delete the firewalls". Segmentation still reduces what an attacker can even attempt, and it protects devices that cannot do strong authentication. The change is that network location becomes one signal among many instead of the deciding factor.

| | Perimeter model | Zero trust |
|---|---|---|
| Trust granted by | Being on the internal network | Verified identity, device and context |
| Internal traffic | Often plaintext, unrestricted | Encrypted, authenticated, authorized |
| Remote access | VPN into the network | Per-application access proxy |
| One compromised host | Can often reach everything | Reaches only what its identity allows |

## VPN, Tunnels & IPsec {#c4-vpn-tunnels}

A **Virtual Private Network (VPN)** connects machines or networks across an untrusted network as if they were on the same private network, by encrypting their traffic and wrapping it inside other packets. The underlying mechanism is a **tunnel**: a technique where a complete packet (the *inner* packet) is placed inside the payload of another packet (the *outer* packet), carried to the far end of the tunnel, and unwrapped there.

### Tunnelling in general

Encapsulation is not inherently secure. **GRE** (Generic Routing Encapsulation) and **VXLAN** (used for overlay networks in data centres and containers) wrap packets without encrypting them; they exist to carry traffic across networks that could not otherwise route it. A VPN is a tunnel *plus* encryption and authentication. The inner packet keeps its private addresses (for example `10.1.2.3` to `10.2.0.5`), while the outer packet carries the public addresses of the two tunnel endpoints.

```mermaid title="Site-to-site VPN: the inner packet travels encrypted inside an outer packet"
flowchart LR
  H1["Host 10.1.2.3"] --> G1["VPN gateway A (public IP)"]
  G1 -->|"outer: A to B, payload encrypted"| NET((Internet))
  NET --> G2["VPN gateway B (public IP)"]
  G2 --> H2["Host 10.2.0.5"]
```

Because the outer packet adds headers, the space left for the inner packet shrinks. If hosts keep sending full-size packets, they must be fragmented or dropped, which produces the classic VPN symptom: small requests work, large transfers hang. The fix is to lower the Maximum Transmission Unit (MTU) on the tunnel interface or clamp the TCP Maximum Segment Size (MSS).

### Kinds of VPN

**Site-to-site** VPNs join two networks permanently, such as an office to a cloud VPC, or two data centres. The gateways hold the tunnel; hosts behind them need no VPN software. Cloud providers sell managed versions of this, usually built on IPsec.

**Remote-access** VPNs connect an individual device to a network: the laptop runs a client that builds a tunnel to a VPN concentrator. A **full tunnel** sends all of the device's traffic through the VPN; a **split tunnel** sends only traffic for corporate address ranges, which saves bandwidth but means the rest of the device's traffic bypasses corporate controls.

Consumer "privacy VPNs" are remote-access VPNs to a provider's servers. They hide your traffic from the local network and your ISP, and shift that visibility to the VPN provider. They do not make you anonymous to the websites you visit when you are logged in.

### IPsec

**IPsec** is a suite of protocols, standardised by the IETF, that secures traffic at the IP layer. Because it works below TCP and UDP, it protects all traffic between two endpoints regardless of application. It has three parts:

- **IKE** (Internet Key Exchange, version 2 in RFC 7296) negotiates algorithms, authenticates the peers (with pre-shared keys or certificates) and derives keys. The resulting agreements are called **Security Associations (SAs)**.
- **ESP** (Encapsulating Security Payload) encrypts and integrity-protects the packet. This is what almost every deployment uses.
- **AH** (Authentication Header) provides integrity without encryption and covers some outer header fields; it does not work through NAT and is rarely used.

IPsec has two modes. **Transport mode** encrypts only the payload of the original packet and keeps its IP header; it is used host to host. **Tunnel mode** encrypts the entire original packet and wraps it in a new IP header between the gateways; site-to-site VPNs use tunnel mode. Because NAT devices rewrite headers, IPsec uses **NAT traversal**, wrapping ESP in UDP port 4500 so it survives NAT ([[c4-routing-nat]]).

### TLS-based VPNs and WireGuard

Some remote-access VPNs (OpenVPN and many commercial products) run over TLS, often on TCP or UDP 443, which passes through restrictive networks more easily. **WireGuard**, merged into the Linux kernel in version 5.6 (2020), takes a minimalist approach: a small codebase, a fixed modern set of cryptographic algorithms (no negotiation), and peers identified by public keys. Its simplicity makes it easier to audit and configure correctly than IPsec.

> [!NOTE] A VPN is an access method, not an authorization system
> A traditional VPN authenticates the user once and then places their device on the network, where it can reach whatever the network permits. That is why VPN credentials are a favourite target: one stolen password or one unpatched VPN appliance can open the whole internal network. Zero-trust access proxies narrow this by authorizing each application separately.

## IDS & IPS {#c4-ids-ips}

An **Intrusion Detection System (IDS)** monitors network traffic or host activity and raises alerts when it sees something that looks like an attack. An **Intrusion Prevention System (IPS)** does the same but sits in the traffic path and can block what it detects. The difference is placement: an IDS watches a copy of the traffic (from a mirror port or network tap) and can only report; an IPS is *inline*, so every packet passes through it and it can drop the malicious ones.

Firewalls decide by addresses and ports, whether this traffic is allowed at all. IDS and IPS look at allowed traffic and ask whether its content or behaviour is malicious: an exploit payload inside an allowed HTTP request, a host suddenly scanning hundreds of internal addresses, a server making DNS queries that look like data being smuggled out.

### Detection methods

**Signature-based** detection compares traffic against known patterns, much like antivirus. A rule might match a specific byte sequence used by a known exploit. Open-source engines such as Snort and Suricata use rule languages of this kind. Signatures are precise for known attacks and produce few false positives, but they miss anything new or slightly modified.

**Anomaly-based** detection learns a baseline of normal behaviour (typical traffic volumes, which hosts talk to which, usual login times) and flags deviations. It can catch new attacks, but "unusual" is not the same as "malicious", so it produces more false positives, and a slow attacker can shift the baseline.

Placement varies as well. A **network IDS (NIDS)** watches traffic on a network segment. A **host IDS (HIDS)** runs on a server and watches local events: file changes, process launches, log entries. Modern endpoint detection products are a descendant of host IDS.

### The trade-off: false positives versus false negatives

Every detection system balances two errors. A **false positive** is an alert or block on legitimate traffic; a **false negative** is a missed attack. Tuning one way floods analysts with alerts until they ignore them; tuning the other way misses intrusions. For an IPS the cost of a false positive is higher, because it blocks real users, which is why many organisations run new rules in detect-only mode before enabling blocking.

### The encryption problem

An IDS on the wire cannot read TLS-encrypted payloads. Organisations respond in three ways: inspect traffic where it is already decrypted (at the load balancer or WAF, or on the host); use **TLS interception**, where a middlebox decrypts and re-encrypts with a certificate that company devices are configured to trust, which weakens security if the middlebox is badly implemented and breaks certificate pinning; or rely on metadata such as flow records, connection timing and the unencrypted parts of the handshake. For backend teams, a WAF in front of public APIs and good host-level logging usually give more value than a network IDS that sees only ciphertext.

## DDoS, SYN Floods & Rate Limiting {#c4-ddos-syn-flood}

A **Denial-of-Service (DoS)** attack tries to make a service unavailable to legitimate users by exhausting some resource it depends on: network bandwidth, connection tables, CPU, memory, database connections. A **Distributed Denial-of-Service (DDoS)** attack sends that load from many machines at once, typically a **botnet** of compromised computers, routers and cameras. Distribution makes the attack both larger and harder to block, because there is no single source address to filter.

DDoS attacks are usually grouped by the resource they target:

| Type | Targets | Example | Measured in |
|---|---|---|---|
| Volumetric | Network bandwidth | UDP floods, DNS or NTP amplification | Bits per second |
| Protocol | State tables in servers and middleboxes | SYN flood | Packets per second |
| Application layer (Layer 7) | Application CPU, database | Floods of expensive HTTP requests | Requests per second |

### SYN floods

A TCP connection begins with a three-way handshake: the client sends SYN, the server replies SYN-ACK and stores a half-open connection, the client replies ACK ([[c4-tcp]]). The server must remember each half-open connection until the ACK arrives or a timeout expires. In a **SYN flood**, the attacker sends a huge number of SYNs, often with forged (spoofed) source addresses, and never completes the handshake. The server's queue of half-open connections (the SYN backlog) fills, and legitimate clients' SYNs are dropped.

```mermaid title="SYN flood: half-open entries fill the backlog"
sequenceDiagram
  participant Att as Attacker (spoofed IPs)
  participant S as Server
  participant U as Real user
  Att->>S: SYN from 198.51.100.7
  S-->>Att: SYN-ACK (stores half-open entry)
  Att->>S: SYN from 198.51.100.8
  S-->>Att: SYN-ACK (stores half-open entry)
  Note over S: backlog full, no ACKs ever arrive
  U->>S: SYN
  Note over S: dropped
```

The standard defence is **SYN cookies**. When the backlog is under pressure, the server stores nothing. Instead it encodes the connection's essential details (a hash of the addresses, ports, a timestamp and a secret, plus the MSS) into the initial sequence number of its SYN-ACK. A real client's ACK echoes that number plus one, so the server can verify it and rebuild the connection state at that moment. Spoofed SYNs cost the server a reply but no memory. Linux enables this with `net.ipv4.tcp_syncookies`, on by default in mainstream distributions; the cost is that some TCP options negotiated in the SYN are limited while cookies are in use. Load balancers and DDoS-protection services also absorb SYN floods before they reach your servers.

### Amplification

In a **reflection and amplification** attack, the attacker sends small UDP requests to public servers (open DNS resolvers, NTP servers, memcached instances) with the victim's address forged as the source. The servers send their much larger responses to the victim. Because UDP has no handshake, the server cannot tell the source was forged. The 2018 memcached attacks reached around 1.3 Tbps against GitHub using this method. Defences sit mostly outside your application: network operators filtering spoofed source addresses (BCP 38), not running open resolvers, and upstream scrubbing.

### Defending in layers

No single server can absorb a large volumetric attack; the bandwidth runs out before your firewall sees the packets. Defence therefore happens in layers. **Anycast** networks and CDNs ([[c4-cdn]]) spread the attack across many data centres. Cloud DDoS-protection services filter at the provider's edge. At the application, **rate limiting** caps how many requests each client may make, caching keeps expensive work away from the database, and autoscaling buys headroom (at a cost, which is why some attacks target your bill).

### Rate limiting with a token bucket

**Rate limiting** restricts how many requests a client (identified by API key, user id or IP address) can make in a period. It defends against application-layer floods, brute-force login attempts and runaway clients. Over-limit requests receive HTTP `429 Too Many Requests`, ideally with a `Retry-After` header.

The **token bucket** is the most common algorithm. Each client has a bucket holding up to `capacity` tokens. Tokens are added at a steady `refillPerSecond` rate, never beyond capacity. Each request removes one token; if the bucket is empty, the request is rejected. The capacity sets how large a burst is allowed, and the refill rate sets the long-run average.

```java title="TokenBucketDemo.java"
import java.util.HashMap;
import java.util.Map;

public class TokenBucketDemo {

    static class TokenBucket {
        private final double capacity;
        private final double refillPerSecond;
        private double tokens;
        private long lastRefillMillis;

        TokenBucket(double capacity, double refillPerSecond, long nowMillis) {
            this.capacity = capacity;
            this.refillPerSecond = refillPerSecond;
            this.tokens = capacity;          // start full so a new client can burst
            this.lastRefillMillis = nowMillis;
        }

        boolean tryAcquire(long nowMillis) {
            // Refill lazily from elapsed time instead of running a timer per client.
            double elapsedSeconds = (nowMillis - lastRefillMillis) / 1000.0;
            tokens = Math.min(capacity, tokens + elapsedSeconds * refillPerSecond);
            lastRefillMillis = nowMillis;
            if (tokens >= 1) {
                tokens -= 1;
                return true;
            }
            return false;
        }
    }

    private final Map<String, TokenBucket> buckets = new HashMap<>();

    boolean allow(String clientId, long nowMillis) {
        TokenBucket bucket = buckets.computeIfAbsent(
                clientId, id -> new TokenBucket(3, 1, nowMillis));
        return bucket.tryAcquire(nowMillis);
    }

    public static void main(String[] args) {
        TokenBucketDemo limiter = new TokenBucketDemo();
        // A simulated clock makes the output deterministic.
        long[] times = {0, 100, 200, 300, 400, 1400, 1500, 3500};
        for (long t : times) {
            boolean ok = limiter.allow("10.0.0.7", t);
            System.out.println("t=" + t + "ms -> " + (ok ? "200 OK" : "429 Too Many Requests"));
        }
        System.out.println("other client at t=400ms -> "
                + (limiter.allow("10.0.0.8", 400) ? "200 OK" : "429"));
    }
}
```

```output
t=0ms -> 200 OK
t=100ms -> 200 OK
t=200ms -> 200 OK
t=300ms -> 429 Too Many Requests
t=400ms -> 429 Too Many Requests
t=1400ms -> 200 OK
t=1500ms -> 429 Too Many Requests
t=3500ms -> 200 OK
other client at t=400ms -> 200 OK
```

Walk through the run. The bucket starts with 3 tokens. Each of the first three requests spends one, while the small refills between them (0.1 token per 100 ms) leave 0.2 tokens after the request at 200 ms: that was the permitted burst. At 300 ms the bucket holds 0.3 tokens, less than one, so the request is rejected; at 400 ms it holds 0.4, still rejected. Rejections spend nothing, so by 1400 ms the bucket has refilled to 1.4 tokens; one request passes and 0.4 remain. At 1500 ms there is 0.5 of a token: rejected. By 3500 ms it holds 2.5 tokens, so the request passes. A different client has its own bucket and is unaffected.

The demo passes the time in explicitly so the output is reproducible; a real limiter would use `System.nanoTime()`. It is also single-threaded. In a server you need thread safety (a `ConcurrentHashMap` and synchronised or atomic updates per bucket), eviction of idle buckets so memory does not grow without bound, and, when you run several instances, a shared store such as Redis so that a client cannot multiply its limit by hitting different instances. Libraries such as Bucket4j and gateway features in NGINX or cloud API gateways provide all of this ([[c10-rate-limiting]], [[d10-rate-limiter]]).

> [!IMPORTANT] Rate limiting by IP address is weak against DDoS
> A botnet spreads requests across thousands of addresses, each staying under a per-IP limit, while many legitimate users can share one address behind carrier-grade NAT. Per-IP limits are still useful against single misbehaving clients and brute force, but large attacks need upstream filtering, and authenticated APIs should limit by API key or user.

## MAC Filtering Limitations {#c4-mac-filtering}

**MAC filtering** is an access control, found mainly in Wi-Fi routers and some switches, that only lets devices with listed **Media Access Control (MAC) addresses** join the network. A MAC address is the 48-bit hardware address of a network interface, written like `3c:22:fb:9a:10:4e`, used to deliver frames within a single local network segment ([[c4-ethernet-data-link]]). The idea seems appealing: only "our" devices can connect. In practice it provides almost no security against anyone who is trying.

### Why it fails

The first problem is that **MAC addresses are visible**. Every frame on a network carries the sender's MAC address in its header, unencrypted, even on a WPA2- or WPA3-protected Wi-Fi network, where encryption covers the payload but not the frame addresses. An attacker within radio range can passively listen for a few seconds and collect the addresses of devices that are allowed.

The second problem is that **MAC addresses can be changed in software**. The address burned into the hardware is only a default; operating systems let you set any value. On Linux:

```bash
sudo ip link set dev wlan0 down
sudo ip link set dev wlan0 address 3c:22:fb:9a:10:4e
sudo ip link set dev wlan0 up
```

After that, the attacker's device presents an allowed address, and the filter lets it in. This was not run for this lesson; it is the standard `iproute2` syntax. Changing a MAC address is called **MAC spoofing**, and it requires no special hardware.

The third problem cuts the other way: legitimate devices change their addresses. Modern phones and laptops use **MAC address randomisation** to stop tracking across networks. iOS 14, Android 10 and Windows 10 and later use a randomised address per network by default or as an option, and some rotate it periodically. A MAC allow-list therefore creates friction for real users while barely slowing attackers.

Finally, MAC addresses only exist on the local segment. Routers replace the frame header at each hop, so a server on the internet never sees your laptop's MAC address. MAC filtering cannot be a control for anything beyond the local link.

### What to use instead

| Goal | Weak control | Strong control |
|---|---|---|
| Only authorised people on home or small-office Wi-Fi | MAC filtering, hidden SSID | WPA3-Personal (or WPA2 with AES) with a long passphrase |
| Only authorised devices on a corporate network | MAC allow-list | IEEE 802.1X with per-user or per-device certificates (WPA3-Enterprise) |
| Only authorised clients reach a service | Source IP or MAC check | Authentication (mTLS, tokens) plus authorization |

**IEEE 802.1X** is the real version of what MAC filtering tries to be: a device must authenticate with credentials, typically a certificate, before the switch port or access point lets its traffic through. Some enterprises still use MAC addresses as an *inventory* signal, for example **MAC Authentication Bypass** for printers that cannot do 802.1X, but they treat it as identification, not proof, and place such devices in restricted segments.

The general lesson is worth carrying beyond MAC addresses: **an identifier is not an authenticator**. A value that is broadcast in the clear and can be set by the sender, such as a MAC address, a source IP on a local network, a `User-Agent` header or a hidden Wi-Fi network name, tells you what a device claims, not what it is.

## How it works internally: following one request

Putting the pieces together, here is what protects a single API call from a phone to a service in a well-run cloud deployment.

```mermaid title="Controls along one request path"
sequenceDiagram
  participant P as Phone
  participant E as CDN / DDoS edge
  participant G as Load balancer + WAF (DMZ)
  participant S as Orders service (private subnet)
  participant D as Database (private subnet)
  P->>E: HTTPS request
  Note over E: absorbs floods, per-client rate limit
  E->>G: re-encrypted TLS
  Note over G: TLS terminate, WAF rules, token validated (authn)
  G->>S: mTLS, verified identity forwarded
  Note over S: firewall allows only LB, checks order belongs to user (authz)
  S->>D: TLS, port 5432
  Note over D: accepts only from orders service
  D-->>S: rows
  S-->>G: response
  G-->>P: response
```

Each control covers a gap in the others. The edge absorbs volume the servers could never handle. TLS on every hop defeats eavesdropping, including inside the provider. The WAF filters known attack payloads that a port-based firewall would allow. Segmentation means a compromised load balancer cannot reach the database. Authorization in the service catches the IDOR attempt that the gateway's authentication check would miss. Logs from every layer feed detection.

## In real systems

**Cloud security groups as firewalls.** In AWS, Azure or GCP, most firewalling is done with stateful security groups attached to instances or network interfaces, plus stateless network ACLs at subnet level. A database security group that allows port 5432 only *from the application's security group* (rather than from an IP range) is microsegmentation by identity of the workload ([[c4-security-groups-nacl]]).

**Spring Security in Java services.** Authentication (validating a JWT from an OAuth 2.0 provider) and authorization (`@PreAuthorize("hasRole('ADMIN')")` or ownership checks in queries) are configured in the application ([[c9-spring-security]]). The network controls narrow who can reach the service; the application still decides what each caller may do.

**Service meshes for zero trust between services.** Istio and Linkerd give each workload a certificate and enforce mTLS and service-to-service authorization policies without code changes ([[c4-service-mesh]]).

**Managed DDoS protection.** Public services commonly sit behind a CDN or provider service (Cloudflare, AWS Shield, Google Cloud Armor) that filters volumetric attacks and offers WAF and rate-limiting rules.

**Remote access.** Many companies are replacing or supplementing VPNs with identity-aware proxies that grant access per application after checking the user and device.

## Trade-offs and alternatives

**Security versus operability.** Default-deny firewalls and tight segmentation break things when a new dependency is added and nobody updates the rules. Teams that keep rules as code (Terraform, Kubernetes manifests) with review make this manageable; teams that edit rules by hand drift towards "allow all" to stop the pages.

**Encryption everywhere versus visibility and cost.** mTLS on every hop costs CPU and certificate management, and hides payloads from network monitoring. Modern hardware makes the CPU cost small; certificate automation (a mesh or an internal certificate authority with short-lived certificates) addresses the management cost.

**IDS/IPS sensitivity.** Aggressive blocking stops more attacks and more customers. Detect first, block once a rule has proved itself.

**Rate limits.** Too tight and real users hit `429`; too loose and they protect nothing. Set limits from observed traffic, separately for expensive endpoints such as login and search, and tell clients their limits through headers.

**VPN versus zero-trust access.** A VPN is simpler to deploy for "reach the internal network", but grants broad access. Per-application access needs a mature identity system and every application behind the proxy.

## Common mistakes

- **Exposing management ports to the internet.** SSH, RDP, database and admin dashboards open to `0.0.0.0/0` are scanned within minutes. Restrict them to a bastion host, VPN or identity-aware proxy.
- **Trusting the internal network.** Plaintext internal HTTP and services that accept any request from inside make a single compromise total. Encrypt and authenticate internal traffic.
- **Authentication without object-level authorization.** Covered above; it is the most common API vulnerability.
- **Disabling TLS verification to make an error go away.** It silently removes the protection against man-in-the-middle attacks.
- **Default-allow egress.** Servers that can connect anywhere make data exfiltration and malware callbacks easy. Restrict outbound traffic to what the service needs.
- **Relying on obscurity.** MAC filtering, hidden SSIDs and non-standard ports deter nobody who scans.
- **Rate limiting in memory on each instance.** With ten instances behind a load balancer, the effective limit is roughly ten times what you configured. Use a shared store for limits that matter.

## Interview perspective

**"What is the difference between authentication and authorization?"** Give the definitions, then an example of the bug (IDOR) and the status codes `401` and `403`. Strong answers mention that authorization must be checked per object, in the service that owns the data.

**"How does a stateful firewall differ from a stateless one?"** Explain the connection-tracking table and why it removes the need to open ephemeral ports for return traffic. Mention that cloud security groups are stateful and network ACLs stateless.

**"What is zero trust?"** No implicit trust from network location; every request authenticated and authorized; strong workload identity, usually mTLS; least privilege. Follow-up: "So do we remove firewalls?" No, segmentation still limits blast radius.

**"How would you protect an API from abuse?"** Layer it: CDN or DDoS protection at the edge, WAF, authentication, per-key rate limits with a token bucket in a shared store, caching, and monitoring. Explain why per-IP limits alone fail against botnets.

**"Explain a SYN flood and how SYN cookies help."** Half-open state exhausts the backlog; SYN cookies encode state in the sequence number so no memory is used until the client proves it can receive packets at its claimed address.

**"Is MAC filtering secure?"** No: addresses are sent in clear and can be spoofed; use WPA3 or 802.1X.

## Practice

1. A three-tier app has a load balancer, app servers and PostgreSQL. Write the inbound allow rules for each tier as `source → destination:port` lines, assuming default deny.
2. Modify the token-bucket demo to allow 10 requests per minute with bursts of 5. Predict the output for requests at 0, 1, 2, 3, 4, 5, 6 seconds and at 13 seconds, then run it.
3. Make the limiter thread-safe and run 8 threads each making 1,000 attempts for the same client at the same simulated time. Check that exactly `capacity` succeed.
4. A colleague proposes moving all authorization checks to the API gateway. Write a short reply explaining what can and cannot move.
5. Explain to a non-technical manager why the office's MAC-filtered Wi-Fi is not secure, and what to do instead.

```quiz
Q: A user is logged in and calls `GET /invoices/77`, which belongs to a different customer. The API returns the invoice. Which control failed?
- [ ] Authentication, because the token should have been rejected
- [x] Authorization, because nobody checked the user may access invoice 77
- [ ] Encryption in transit, because the invoice id was visible
- [ ] The firewall, because it allowed port 443
> The token was valid, so authentication worked: the system correctly knew who was calling. The missing step is the per-object permission check. Encryption and firewalls operate on the connection, not on whether this user owns this record.
```

```quiz
Q: Why does a stateful firewall not need a rule allowing inbound traffic to the ephemeral port range?
- [ ] Because ephemeral ports are never used for TCP
- [ ] Because it allows all inbound traffic by default
- [x] Because it recognises replies as belonging to connections it already tracked
- [ ] Because the operating system encrypts ephemeral ports
> The firewall recorded the outbound connection's 5-tuple, so the reply matches an existing flow and is allowed. A stateless filter has no such memory and needs a broad port-range rule, which also admits unsolicited packets.
```

```quiz
Q: What does a SYN cookie save the server from doing?
- [x] Storing state for half-open connections before the client completes the handshake
- [ ] Sending a SYN-ACK in reply to each SYN
- [ ] Performing the TLS handshake
- [ ] Checking the client's IP address against a blocklist
> With SYN cookies the server still replies with a SYN-ACK but encodes the connection details in the sequence number instead of storing them. Spoofed SYNs therefore cost no memory, and the backlog cannot be exhausted.
```

```quiz
Q: Why is MAC filtering ineffective against a nearby attacker on Wi-Fi?
- [ ] MAC addresses are encrypted, so the router cannot read them reliably
- [x] Allowed MAC addresses are visible in frame headers and the attacker can set their own interface to one
- [ ] MAC addresses change every time a packet is routed
- [ ] WPA3 disables MAC filtering
> Frame headers are not encrypted even under WPA2/WPA3, so allowed addresses can be sniffed, and every common operating system lets you change your MAC address. The fact that routers rewrite MAC headers per hop is true but explains why MAC filtering cannot work across the internet, not why it fails on the local Wi-Fi.
```

## Quick revision {#quick-revision}

- **Authentication** = who you are (passwords, MFA, tokens, mTLS). **Authorization** = what you may do (ACL, RBAC, ABAC). `401` vs `403`. IDOR = authorization missing per object.
- **Encryption in transit** needs confidentiality, integrity and endpoint authentication. TLS 1.2/1.3 only. Metadata (IPs, SNI, DNS, sizes) still leaks. Re-encrypt behind load balancers; never disable certificate verification.
- **Firewalls**: 5-tuple rules, first match, **default deny** inbound. Stateless needs ephemeral-port holes; **stateful** tracks connections (`ESTABLISHED`). Firewalls do not inspect payloads; a WAF does.
- **Segmentation**: zones limit lateral movement. **DMZ** holds internet-facing systems; internal tier unreachable from the internet. Microsegmentation = per workload.
- **Zero trust** (NIST SP 800-207): no trust from location, every request authenticated and authorized, mTLS, least privilege, assume breach.
- **VPN** = tunnel + encryption + authentication. Site-to-site vs remote access; full vs split tunnel. **IPsec**: IKEv2 + ESP, transport vs tunnel mode, NAT-T on UDP 4500. WireGuard: minimal, public-key peers. Watch MTU.
- **IDS** observes and alerts (out of band); **IPS** is inline and blocks. Signature vs anomaly; false positives vs negatives; encrypted traffic is opaque.
- **DDoS**: volumetric (bps), protocol (pps, SYN flood), application (rps). **SYN cookies** remove half-open state. Amplification uses spoofed UDP. Defend at the edge, then rate limit.
- **Token bucket**: capacity = burst, refill rate = average; `429` + `Retry-After`; share state across instances.
- **MAC filtering**: addresses sniffable and spoofable, randomised on modern devices, local-segment only. Use WPA3 or 802.1X.

## Key takeaways {#key-takeaways}

- Network security is defence in depth: identity, encryption, reachability control and detection each cover gaps in the others.
- Authentication proves who is calling; authorization must still be checked for every object, in the service that owns it.
- Encrypt every hop and verify certificates; encryption without authentication does not stop an active attacker.
- Default-deny, stateful firewalls and segmented networks shrink the attack surface and limit lateral movement after a breach.
- Zero trust replaces "inside the network" with verified identity per request, without discarding segmentation.
- Availability is a security property: absorb floods upstream, use SYN cookies, and rate limit by a meaningful client identity.
- An identifier such as a MAC address or source IP is a claim, not proof.
