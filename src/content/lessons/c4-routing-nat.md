---
summary: Routing is how each device decides where to send a packet next, and the boundary services around it — NAT, ARP/NDP, DHCP and ICMP — are what make a real network usable. You will learn how routing tables and longest-prefix match work, how routes are learned, how NAT shares one public address, and how hosts get addresses and report errors.
difficulty: intermediate
minutes: 70
objectives:
  - Trace a packet through a routing table using longest-prefix match and the default route
  - Compare static and dynamic routing, and distance-vector with link-state protocols
  - Explain what OSPF and BGP do and why a BGP mistake can take services offline
  - Explain how NAT and PAT rewrite connections and diagnose source-port exhaustion
  - Describe how ARP, NDP and DHCP let a host join a network, and how ICMP reports errors
---

## Introduction

[[c4-ip-addressing]] gave every interface an address and explained how prefixes group addresses into networks. Addresses alone do not move packets. When your service sends a request to `142.250.74.46`, your machine has to decide which interface and which neighbour to hand the packet to; that neighbour makes the same decision again, and so on, perhaps fifteen times, until the packet reaches the destination network. That per-hop decision is **routing**, and the device that makes it for traffic between networks is a **router**.

Routing on its own is still not enough to get a laptop online. The laptop needs an address in the first place (**DHCP**), it needs to translate the next hop's IP address into a MAC address before it can build a frame (**ARP** or IPv6 **NDP**), its private address must be swapped for a public one at the edge (**NAT**), and when something goes wrong somebody must say so (**ICMP**). This lesson covers routing and those boundary services together, because in practice they fail together: "the service cannot reach the database" is usually one of them.

For a backend engineer these are not abstract. Cloud route tables, NAT gateways that run out of ports, Kubernetes nodes that need ARP to reach pods, health checks that rely on ICMP, and outages caused by BGP misconfiguration all appear in production incidents.

## Before you start

- [[c4-ip-addressing]] — CIDR prefixes, masks and the AND operation. Routing tables are lists of prefixes.
- [[c4-ethernet-data-link]] — frames and MAC addresses. A packet crosses each link inside a frame addressed to the next hop's MAC.
- [[c4-ports-sockets]] — what a TCP or UDP port is. NAT rewrites ports.

## The intuition

Imagine driving across a country with no map, only road signs. At each junction a sign lists destinations: "Northern cities — left; this town's centre — straight; everywhere else — motorway". You do not need to know the whole route; you trust that each junction's signs move you closer. Routers work this way: each holds a **routing table** of signs and forwards each packet one hop. The most specific matching sign wins ("this town's centre" beats "northern cities"), and "everywhere else" is the **default route**.

Who puts the signs up? Either somebody installs them by hand (**static routing**) or the junctions talk to each other and update their own signs when roads close (**dynamic routing**). The analogy stops at one point: drivers can choose to ignore signs, whereas packets have no say, and each packet of the same connection may in principle take a different path.

## Default Gateway & Routing Table {#c4-default-gateway}

A **routing table** is the list of rules a host or router uses to choose where each outgoing IP packet goes. Every entry has a destination prefix, and either an outgoing interface (for directly connected networks) or a **next hop** — the IP address of a neighbouring router on a connected network. Your laptop has a routing table too, not just routers.

A typical laptop table on Linux, shown by `ip route`, looks like this:

```text
default via 192.168.1.1 dev wlan0 proto dhcp metric 600
10.8.0.0/16 via 10.8.0.1 dev tun0
192.168.1.0/24 dev wlan0 proto kernel scope link src 192.168.1.23
```

The third line is a **connected route**, created automatically when the interface got the address `192.168.1.23/24`: anything in that subnet is on the link and reached directly. The second line, added by a VPN client, sends the company's `10.8.0.0/16` through a tunnel. The first is the **default route** (`0.0.0.0/0`), and its next hop `192.168.1.1` is the **default gateway**: the router that receives every packet no more specific route claims. On macOS, `netstat -rn` shows the same information; on Windows, `route print`.

### Longest-prefix match

A destination can match several entries; `0.0.0.0/0` matches everything. The rule that picks one is **longest-prefix match**: among all matching routes, choose the one with the longest prefix, because it describes the destination most specifically. Only when two routes have the same prefix length do tie-breakers apply — administrative distance (which source of routes is more trusted) and then the metric.

The program below implements this rule with the same AND-and-compare test a host uses to classify addresses.

```java title="RouteLookup.java"
import java.util.List;

public class RouteLookup {
    record Route(String cidr, String nextHop, int network, int prefix) {
        static Route of(String cidr, String nextHop) {
            String[] s = cidr.split("/");
            int prefix = Integer.parseInt(s[1]);
            return new Route(cidr, nextHop, parse(s[0]) & mask(prefix), prefix);
        }
        boolean matches(int ip) {
            return (ip & mask(prefix)) == network;
        }
    }

    static int mask(int prefix) {
        return prefix == 0 ? 0 : -1 << (32 - prefix);
    }

    static int parse(String ip) {
        int value = 0;
        for (String p : ip.split("\\.")) {
            value = (value << 8) | Integer.parseInt(p);
        }
        return value;
    }

    // Longest-prefix match: among all matching routes, the most specific wins.
    static Route lookup(List<Route> table, int ip) {
        Route best = null;
        for (Route r : table) {
            if (r.matches(ip) && (best == null || r.prefix() > best.prefix())) {
                best = r;
            }
        }
        return best;
    }

    public static void main(String[] args) {
        List<Route> table = List.of(
                Route.of("0.0.0.0/0", "192.168.1.1 (default gateway)"),
                Route.of("192.168.1.0/24", "direct on eth0"),
                Route.of("10.0.0.0/8", "10.255.0.1 (VPN)"),
                Route.of("10.42.0.0/16", "192.168.1.50 (lab router)"));
        String[] targets = {"192.168.1.20", "10.42.7.9", "10.9.9.9", "142.250.74.46"};
        for (String t : targets) {
            Route r = lookup(table, parse(t));
            System.out.printf("%-15s -> %-15s via %s%n", t, r.cidr(), r.nextHop());
        }
    }
}
```

```output
192.168.1.20    -> 192.168.1.0/24  via direct on eth0
10.42.7.9       -> 10.42.0.0/16    via 192.168.1.50 (lab router)
10.9.9.9        -> 10.0.0.0/8      via 10.255.0.1 (VPN)
142.250.74.46   -> 0.0.0.0/0       via 192.168.1.1 (default gateway)
```

Look at `10.42.7.9`: it matches the default route, `10.0.0.0/8` and `10.42.0.0/16`, and the /16 wins. That is how a more specific route punches an exception into a broader one. The linear scan here is fine for four routes; real routers hold up to a million routes and use tries or special memory (TCAM) to find the longest match in one lookup per packet.

### What forwarding actually does

When a router forwards a packet it changes surprisingly little. The destination IP stays the final destination. The router decrements TTL, recomputes the header checksum, looks up the next hop, resolves the next hop's MAC address with ARP or NDP, and sends the packet inside a *new* frame addressed to that MAC. The next-hop address in the routing table is used only to find a MAC; it never appears in the packet. That is why a next hop must be on a directly connected network.

If no route matches — no default route and nothing specific — the packet is dropped and the sender gets an ICMP "Destination Unreachable". A host without a default gateway can talk to its own subnet but nothing else, which is the symptom of a DHCP lease missing its router option.

In the cloud, route tables are explicit objects. An AWS subnet is "public" only because its route table sends `0.0.0.0/0` to an internet gateway; a "private" subnet sends it to a NAT gateway or nowhere. See [[c4-vpc-subnets]].

## Static vs Dynamic Routing {#c4-static-dynamic-routing}

Routes enter a routing table in three ways. **Connected routes** appear when an interface is configured. **Static routes** are entered by an administrator or by configuration management. **Dynamic routes** are learned from other routers through a **routing protocol**, which exchanges reachability information and recomputes routes when the network changes.

A static route is one line, for example on Linux:

```bash
sudo ip route add 10.42.0.0/16 via 192.168.1.50
```

Static routing is predictable, needs no protocol traffic and cannot be fooled by a neighbour announcing something false. Its weakness is that it does not react. If the router at `192.168.1.50` fails, the static route still points at it, and traffic for `10.42.0.0/16` disappears until a human intervenes. Static routes also do not scale: a network of fifty routers would need someone to maintain thousands of entries consistently.

Dynamic routing protocols solve both problems. Routers announce the prefixes they can reach, learn their neighbours' announcements, and choose best paths. When a link fails, its routers notice — through missed keepalive messages or a link-down event — and tell their neighbours, and every router recomputes. The time from failure to every router agreeing on new paths is called **convergence**. During convergence, packets can be dropped or briefly loop until TTL kills them.

| | Static | Dynamic |
|---|---|---|
| Configuration | Manual per route | Configure the protocol; routes are learned |
| Reaction to failure | None, unless paired with tracking | Automatic, after convergence |
| Overhead | None | Protocol messages, CPU, memory |
| Security | Nothing to spoof | Needs authentication and filtering |
| Typical use | Small sites, default routes, stub networks, cloud route tables | Campus, data centre, ISP and internet routing |

Most real networks mix them. A branch office with one uplink uses a static default route — there is nothing to choose between. A data centre fabric runs a dynamic protocol internally. An administrator can also install a **floating static route**: a static backup with a deliberately worse administrative distance, which is ignored while the dynamic route exists and takes over if it disappears.

**Administrative distance** is how a router chooses between routes to the same prefix learned from different sources. On Cisco devices, for example, connected is 0, static 1, eBGP 20, OSPF 110 and iBGP 200; lower is preferred. Other vendors use different numbers for the same idea. Remember that longest prefix is checked *first*: administrative distance only decides between routes of identical length.

## Distance-Vector vs Link-State Routing {#c4-distance-link-state}

Dynamic routing protocols inside an organisation follow one of two designs. They differ in what routers tell each other and therefore in how each router computes its paths.

### Distance-vector

In a **distance-vector** protocol, each router periodically tells its direct neighbours its whole table as a list of "destination, distance" pairs. A router that hears "I can reach network N at cost 3" from a neighbour across a link of cost 1 knows it can reach N at cost 4 through that neighbour, and keeps whichever neighbour offers the lowest total. This is the distributed Bellman-Ford algorithm. No router sees the topology; each one only knows distances and which neighbour to use. **RIP** (Routing Information Protocol), which uses hop count with a maximum of 15, is the classic example.

The design is simple and cheap, but it learns bad news slowly. Consider three routers in a line, A–B–C, with network N behind C:

| Step | Event | B's cost to N | A's cost to N |
|---|---|---|---|
| 0 | Stable | 1 (via C) | 2 (via B) |
| 1 | Link B–C fails | unreachable | 2 |
| 2 | A advertises "N at 2" to B | 3 (via A) | 2 |
| 3 | B advertises "N at 3" to A | 3 | 4 (via B) |
| 4 | A advertises "N at 4" | 5 | 4 |
| … | Each round adds 2 | … | … |

Router B has forgotten that A's route went through B itself, so each believes the other has a path. They bounce the cost upward until it reaches RIP's infinity, 16 — the **count-to-infinity** problem, during which packets for N loop between A and B. Fixes include **split horizon** (never advertise a route back to the neighbour you learned it from), **poison reverse** (advertise it back with an infinite cost) and hold-down timers. They help in simple topologies but not every loop.

### Link-state

In a **link-state** protocol, every router describes only its *own* links — "I am router B, connected to A at cost 1 and C at cost 1" — and floods that description to every router in the area, not just neighbours. Each router collects all descriptions into an identical **link-state database**: a full map of the network. It then runs Dijkstra's shortest-path algorithm from itself to compute the best path to every destination ([[a8-dijkstra]]). **OSPF** and **IS-IS** are link-state protocols.

When a link fails, its two routers flood an update; everyone reruns Dijkstra on the same map and converges quickly, without counting to infinity, because no router is relying on second-hand distances. The cost is memory for the database, CPU for the shortest-path computation, and the flooding of updates. That is why large link-state networks are split into **areas**, so each router only holds a detailed map of its own area.

| | Distance-vector | Link-state |
|---|---|---|
| Shares | Its whole table, to neighbours | Its own links, flooded to all |
| Knowledge | Distances and next hops only | Full topology map |
| Algorithm | Bellman-Ford, distributed | Dijkstra, run locally |
| Convergence | Slow, risk of count-to-infinity | Fast |
| Resources | Low | Higher memory and CPU |
| Examples | RIP, (EIGRP is an advanced distance-vector) | OSPF, IS-IS |

BGP is a third design, **path-vector**: like distance-vector it advertises to neighbours, but each route carries the full list of networks it has passed through, so a router can reject any path that already contains itself. That prevents loops without a global map.

## OSPF & BGP Awareness {#c4-ospf-bgp}

Two protocols dominate real networks, and they solve different problems. **OSPF** (Open Shortest Path First) finds the fastest paths *inside* one organisation's network. **BGP** (Border Gateway Protocol) exchanges reachability *between* organisations and is the protocol that holds the internet together. As a backend engineer you rarely configure either, but you need to recognise them in incident reports and cloud networking.

### Autonomous systems

The internet is a network of roughly 75,000 **autonomous systems (ASes)**: networks under one administrative control, such as an ISP, a cloud provider or a large company. Each has an **AS number** (ASN) — Google is AS15169, for example. Protocols that run inside one AS are **interior gateway protocols** (IGPs: OSPF, IS-IS); the protocol between ASes is the **exterior gateway protocol**, BGP.

### OSPF

OSPF is a link-state protocol (previous section). Routers discover neighbours with Hello packets, exchange link-state advertisements, build the database and run Dijkstra. Each link has a **cost**, usually derived from bandwidth, so OSPF prefers fast paths rather than few hops. Large networks are divided into areas around a backbone area 0, and border routers summarise between them, which keeps databases small and contains the effect of a flapping link. OSPF converges within seconds, or faster with Bidirectional Forwarding Detection (BFD) for quick failure detection. OSPFv2 carries IPv4; OSPFv3 carries IPv6.

### BGP

BGP's job is not to find the fastest path but to apply **policy**. A company may prefer its cheaper ISP, refuse to carry traffic for competitors, or only accept customer routes it has been told about. BGP routers ("speakers") open TCP sessions on port 179 with configured peers and announce prefixes with attributes. The most visible attribute is the **AS path**, the list of ASes the route has crossed: `64500 15169` means "via AS 64500, then Google". Path selection compares many attributes in order — local preference (policy set by the operator), AS path length, origin, multi-exit discriminator and others — before falling back to tie-breakers. The shortest AS path is not necessarily the fastest network path.

BGP comes in two forms. **eBGP** runs between different ASes; **iBGP** distributes externally learned routes inside one AS. Data centres also use BGP internally as a simple, scalable fabric protocol, and Kubernetes network plugins such as Calico can announce pod routes with BGP.

### Why BGP matters to application engineers

BGP trusts its neighbours by default, so mistakes travel. In a **route leak**, a network re-advertises routes it should not, attracting traffic it cannot carry. In a **BGP hijack**, a network announces someone else's prefix — or a more specific one, which wins by longest-prefix match — and traffic goes to it instead. The October 2021 Facebook outage began with a maintenance command that withdrew the BGP routes for Facebook's DNS servers; with no route to them, the whole world's resolvers could not look up Facebook's domains. Defences include prefix filtering and **RPKI** (Resource Public Key Infrastructure), which lets networks reject announcements whose origin AS is not authorised for the prefix.

BGP also powers **anycast**: announcing the same prefix from many locations, so each user's traffic goes to the nearest one by BGP's view. Public DNS resolvers and CDNs rely on it ([[c4-anycast-geo-routing]]).

## NAT, PAT & Port Exhaustion {#c4-nat-pat}

**Network Address Translation (NAT)** is a router function that rewrites the IP addresses in packets as they cross a boundary. It exists mostly because of IPv4 scarcity: a home or a cloud subnet full of private addresses ([[c4-private-public-ip]]) needs to share one or a few public addresses to reach the internet.

There are several flavours:

- **Static NAT** maps one private address to one public address permanently, in both directions. It is used to expose an internal server.
- **Dynamic NAT** maps private addresses to a pool of public addresses on demand; when the pool is used up, new hosts cannot connect.
- **PAT** (Port Address Translation), also called NAT overload or masquerading, maps *many* private addresses to *one* public address by rewriting the source **port** as well. This is what home routers and cloud NAT gateways do, and what people usually mean by "NAT".
- **DNAT** (destination NAT), or port forwarding, rewrites the destination instead: traffic arriving at the public address on port 443 is sent to `10.0.1.20:8443`. Load balancers and Kubernetes services use the same idea.

### How PAT tracks connections

A PAT router keeps a **translation table** (often called the connection-tracking or conntrack table). Follow two laptops on a home network opening HTTPS connections to the same server:

| Inside (private) | Outside (public) | Destination |
|---|---|---|
| `192.168.1.23:51000` | `203.0.113.7:40001` | `198.51.100.10:443` |
| `192.168.1.42:51000` | `203.0.113.7:40002` | `198.51.100.10:443` |

Both laptops happened to choose source port 51000. The router rewrites each to the shared public address `203.0.113.7` with a distinct public port, so replies to port 40001 and 40002 can be told apart and sent back to the right laptop. On each reply, it reverses the rewrite. Because the TCP and UDP checksums cover the addresses through a pseudo-header, the router must also recompute them — NAT is not purely a layer-3 operation.

```mermaid title="PAT rewrites the source on the way out and reverses it on the way back"
sequenceDiagram
  participant L as Laptop 192.168.1.23:51000
  participant R as NAT router 203.0.113.7
  participant S as Server 198.51.100.10:443
  L->>R: SYN src 192.168.1.23:51000
  R->>S: SYN src 203.0.113.7:40001
  S->>R: SYN-ACK dst 203.0.113.7:40001
  R->>L: SYN-ACK dst 192.168.1.23:51000
```

Entries expire after an idle timeout. If a long-lived connection is silent for longer than that — a database connection in a pool, a WebSocket with no traffic — the mapping is deleted and the next packet is dropped or reset. TCP keepalives, or application heartbeats, shorter than the NAT timeout prevent this. AWS NAT Gateway, for example, drops idle TCP mappings after 350 seconds.

### Port exhaustion

A public address has about 64,000 usable ports per protocol. A NAT device identifies a mapping by the full combination of public address, public port and destination address and port, so in principle the same public port can be reused for different destinations. But when many clients behind one NAT address talk to the **same destination IP and port** — every pod in a cluster calling the same third-party API, say — each connection needs a distinct public port. Once the ports are used up, new connections fail. That is **source NAT port exhaustion**.

The symptoms are intermittent connection timeouts or errors under load, while the remote service is healthy. Short-lived connections make it worse, because a closed connection's port lingers in TIME_WAIT or a NAT cooldown before reuse ([[c4-time-wait]]). Fixes, from most to least effective:

1. **Reuse connections.** Connection pooling and HTTP keep-alive turn thousands of short connections into a handful of long ones ([[c4-connection-pooling]]).
2. **Add public addresses** to the NAT. Each extra address adds about 64,000 ports per destination; cloud NAT gateways let you attach several.
3. **Spread destinations.** Exhaustion is per destination address and port; a target behind many IPs is less affected.
4. **Bypass NAT** where possible: private endpoints to cloud services, or IPv6.

### The cost of NAT

NAT breaks the end-to-end model: a host behind NAT cannot accept incoming connections unless a mapping exists. Peer-to-peer applications and video calls work around it with techniques such as STUN and TURN. Carrier-grade NAT, where an ISP puts thousands of customers behind shared addresses from `100.64.0.0/10`, makes this worse and means one IP address no longer identifies one customer — relevant if you rate-limit or ban by IP. NAT is often described as a security feature, but its protection comes from the default "drop unsolicited inbound" behaviour, which a stateful firewall provides without translation.

## ARP vs IPv6 NDP {#c4-arp-ndp}

Routing tells a host the next hop's *IP* address, but frames on an Ethernet or Wi-Fi link are delivered by *MAC* address. **ARP** (Address Resolution Protocol, RFC 826) finds the MAC address for an IPv4 address on the local link. IPv6 does the same job with **NDP** (Neighbor Discovery Protocol), introduced in [[c4-ipv6-addressing]].

### ARP

When `192.168.1.23` needs to send to its gateway `192.168.1.1` and does not know the gateway's MAC, it broadcasts an **ARP request** to `ff:ff:ff:ff:ff:ff`: "who has 192.168.1.1? Tell 192.168.1.23". Every host on the link receives it; only the owner replies, by unicast, with an **ARP reply** containing its MAC. The sender stores the answer in its **ARP cache** (view it with `ip neigh` on Linux or `arp -a`), so it does not ask for every packet. Entries age out after a period — on Linux, a reachable entry becomes stale after about 30 seconds and is reconfirmed when used.

A host only ever ARPs for addresses on its own subnet. For a remote destination it ARPs for the *gateway*, never for the remote host. If you see a host ARPing for internet addresses, its mask is wrong.

Two related behaviours matter in practice. A **gratuitous ARP** is an unsolicited announcement of one's own IP-to-MAC mapping; failover systems (keepalived, cloud floating IPs) send one when a virtual IP moves to a new machine so neighbours update their caches immediately. **Proxy ARP** is a router answering ARP on behalf of hosts behind it.

ARP has no authentication. Any host can reply "192.168.1.1 is at my MAC", redirecting traffic through itself — **ARP spoofing**, the basis of many local man-in-the-middle attacks. Switch features such as Dynamic ARP Inspection, and encryption above (TLS), are the defences.

### NDP compared

| | ARP (IPv4) | NDP (IPv6) |
|---|---|---|
| Carried in | Its own EtherType, beside IP | ICMPv6 messages inside IPv6 |
| Request sent to | Broadcast, all hosts | Solicited-node multicast, only matching hosts |
| Messages | Request, reply | Neighbor Solicitation and Advertisement (plus RS, RA, Redirect) |
| Extra jobs | None | Router discovery, prefix discovery, duplicate address detection, unreachability detection |
| Security | None | None by default; SEND exists but is rarely deployed; RA Guard on switches |

Because NDP runs over IPv6 and ICMPv6, firewalls that drop all ICMPv6 break IPv6 entirely — hosts cannot resolve neighbours or find routers. NDP also includes **Neighbor Unreachability Detection**, which actively checks whether a cached neighbour still responds, something ARP leaves to timers.

## DHCP Lease Lifecycle {#c4-dhcp}

The **Dynamic Host Configuration Protocol (DHCP)** hands out IPv4 addresses and network settings automatically. When a laptop joins Wi-Fi, DHCP gives it an address, subnet mask, default gateway and DNS servers in under a second. Without DHCP every device would need manual configuration, and two people would sooner or later pick the same address.

DHCP runs over UDP: clients use port 68, servers port 67. Its central idea is the **lease**: an address is not given permanently but lent for a fixed time, such as 24 hours, after which it returns to the pool unless renewed. Leases let a busy café network serve far more visitors than it has addresses.

### Acquiring a lease: DORA

A new client has no address and does not know where the server is, so the first exchange uses broadcast. The four messages are remembered as **DORA**:

```mermaid title="DHCP DORA exchange"
sequenceDiagram
  participant C as Client (no address yet)
  participant S as DHCP server
  C->>S: DISCOVER src 0.0.0.0 dst 255.255.255.255
  S->>C: OFFER 192.168.1.23, mask, router, DNS, lease 24h
  C->>S: REQUEST "I take 192.168.1.23 from this server" (broadcast)
  S->>C: ACK lease confirmed
```

1. **Discover** — the client broadcasts from `0.0.0.0` to `255.255.255.255`, identifying itself by its MAC address.
2. **Offer** — each server that hears it offers an address and options.
3. **Request** — the client accepts one offer. It broadcasts the request so that other servers that made offers know they were declined.
4. **Ack** — the chosen server confirms. The client may check that the address is unused (many clients send an ARP probe) before configuring it.

If the server declines with a **NAK** — for example, the client moved to a different network — the client starts again with Discover. If no server answers at all, many operating systems fall back to a link-local `169.254.x.x` address.

### Renewing and releasing

A lease has two timers. At **T1**, by default half the lease time, the client unicasts a Request directly to its server to renew; normally it gets an Ack and keeps the same address with a fresh lease. If the server does not answer, at **T2** (by default 87.5% of the lease) the client broadcasts the Request to any server. If the lease expires without renewal, the client must stop using the address and start DORA again. A client leaving gracefully sends **Release**; most just disappear, and the address returns to the pool when the lease runs out.

| Time | State | Action |
|---|---|---|
| 0 h | Bound | Lease of 24 h granted |
| 12 h (T1) | Renewing | Unicast Request to the same server |
| 21 h (T2) | Rebinding | Broadcast Request to any server |
| 24 h | Expired | Stop using address; Discover again |

### Relays and reservations

DHCP's broadcasts do not cross routers, so a network with many subnets either needs a server on each or a **DHCP relay** on each router, which forwards client broadcasts to a central server by unicast and adds the subnet the request came from (the `giaddr` field) so the server picks the right pool. A **reservation** ties a specific MAC address to a fixed address, giving servers and printers predictable addresses while keeping central management.

DHCP has no authentication, so a **rogue DHCP server** — a misconfigured home router plugged into an office network, or an attacker — can hand out a malicious gateway or DNS server. Switches defend with DHCP snooping, which allows offers only from trusted ports. In IPv6, the equivalent jobs are split between SLAAC and DHCPv6.

## ICMP, Errors & Reachability {#c4-icmp}

**ICMP** (Internet Control Message Protocol, RFC 792; ICMPv6 for IPv6) is how IP devices report errors and answer diagnostic queries. IP itself silently drops packets it cannot deliver; ICMP is the side channel that tells the sender why. It travels inside IP (protocol number 1) but is considered part of the network layer. Each message has a **type** and a **code**, and error messages carry the start of the packet that caused the error, so the sender's operating system can match it to the right socket.

| Type | Name | Typical cause |
|---|---|---|
| 0 / 8 | Echo Reply / Echo Request | `ping` |
| 3 | Destination Unreachable | Code 0 network, 1 host, 3 port unreachable (no UDP listener), 4 fragmentation needed and DF set, 13 administratively prohibited |
| 11 | Time Exceeded | TTL reached zero (code 0) or reassembly timed out (code 1) |
| 5 | Redirect | A router tells a host a better first hop |

ICMPv6 uses different numbers (Echo is 128/129, Packet Too Big is 2) and also carries NDP.

### Tools built on ICMP

**`ping`** sends Echo Requests and times the replies. It tells you that the target's IP stack is reachable and the round-trip time, but not that a service is running. **`traceroute`** sends probes with TTL 1, 2, 3 and so on; each router where the TTL expires replies with Time Exceeded, revealing its address, until the destination answers. On Linux and macOS the probes are UDP packets to high ports, so the destination answers with Port Unreachable; Windows `tracert` uses ICMP Echo. A line of `* * *` means a hop did not reply, which often only means that router rate-limits or filters ICMP while forwarding traffic normally. See [[c4-ping-traceroute]].

### Errors your Java code sees

ICMP errors surface as exceptions. A TCP connection attempt to a host whose router replies "host unreachable" fails fast with `NoRouteToHostException`. A connection refused is different: it comes from a TCP RST, not ICMP. A connection that times out with no reply at all usually means a firewall silently dropped the packets.

```java title="Reachability.java"
import java.net.ConnectException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;

public class Reachability {
    public static void main(String[] args) {
        // Port 1 on loopback has no listener: the kernel answers with a TCP RST.
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress("127.0.0.1", 1), 2000);
        } catch (ConnectException e) {
            System.out.println("refused: " + e.getMessage());
        } catch (SocketTimeoutException e) {
            System.out.println("timed out");
        } catch (Exception e) {
            System.out.println(e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }
}
```

```output
refused: Connection refused
```

The program is deterministic on a normal machine because loopback has no firewall in the way. Pointed at a filtered address across the internet it would print `timed out` after two seconds instead, and at an address a router reports unreachable it would print a `NoRouteToHostException` line. Distinguishing these three outcomes — refused, unreachable, timeout — is one of the fastest ways to locate a network fault. `InetAddress.isReachable` exists, but it uses ICMP Echo only when the process has the needed privileges and otherwise tries a TCP connection to port 7, so its result is unreliable for health checks; check the actual service port instead.

### Do not block all ICMP

Firewalls that drop every ICMP message cause subtle failures. The most important casualty is **Path MTU Discovery**: TCP sends packets with Don't Fragment set, a router on a smaller-MTU link replies "fragmentation needed" (IPv4) or "Packet Too Big" (IPv6), and the sender lowers its packet size. If that ICMP message is dropped, small requests work but large responses hang forever — a **PMTUD black hole** ([[c4-mtu-mss-pmtud]]). Allow at least Destination Unreachable, Time Exceeded and, for IPv6, Packet Too Big and NDP; rate-limiting Echo is a reasonable compromise.

## Worked example: a laptop opens a web page

Putting the whole lesson together, here is what happens when a laptop joins Wi-Fi and fetches a page from `198.51.100.10`:

1. **DHCP** — DORA gives the laptop `192.168.1.23/24`, gateway `192.168.1.1` and a DNS server. A connected route and a default route appear in its table.
2. **Routing decision** — the destination is not in `192.168.1.0/24`, so longest-prefix match selects the default route via `192.168.1.1`.
3. **ARP** — the laptop broadcasts "who has 192.168.1.1?" and caches the router's MAC.
4. **Frame** — the TCP SYN leaves in a frame to the router's MAC, with IP destination `198.51.100.10`.
5. **NAT** — the home router rewrites the source to its public address and a new port, and records the mapping.
6. **ISP and BGP** — ISP routers forward hop by hop, using OSPF or IS-IS inside each network and BGP-learned routes between networks, decrementing TTL at each hop.
7. **Reply** — the server's SYN-ACK returns to the public address and port; the router reverses the translation and delivers it to the laptop.
8. **If something fails** — a router with no route sends ICMP Destination Unreachable; a routing loop ends with ICMP Time Exceeded.

## In real systems

**Cloud networking.** VPC route tables are static routing with a few targets: local, internet gateway, NAT gateway, peering, transit gateway. Hybrid connections to on-premise networks (Direct Connect, VPN) usually exchange routes with BGP. NAT gateways are billed per gigabyte and limited per destination, so heavy traffic to cloud services is often moved to private endpoints. See [[c4-internet-nat-gateway]] and [[c4-cloud-networking]].

**Kubernetes.** Each node routes pod CIDRs, either through overlay tunnels or by announcing routes with BGP. Service IPs are implemented with DNAT rules in iptables or IPVS, and the conntrack table that tracks them can fill up under heavy connection churn. See [[c4-kubernetes-networking]].

**Failover.** High-availability pairs move a virtual IP between machines and send gratuitous ARP; misbehaving caches cause the "failover worked but traffic still goes to the old node" incident.

**Diagnosis.** `ip route get 10.42.7.9` shows which route the kernel would actually use; `ip neigh` shows the ARP cache; `conntrack -S` shows NAT table pressure; `traceroute` shows where packets stop. See [[c4-network-troubleshooting]].

## Trade-offs and alternatives

Static routing is simple and safe but brittle; dynamic routing heals itself but adds protocol state that can misbehave and must be secured. Distance-vector protocols are cheap but converge slowly; link-state protocols converge fast at the cost of memory, CPU and careful area design. BGP gives operators policy control at internet scale, but its trust model means one operator's mistake can affect others.

NAT conserves IPv4 addresses and hides internal numbering, but costs connection state, port limits, broken inbound connectivity and harder logging. IPv6 removes the need for it, replacing translation with plain routing and a stateful firewall.

DHCP centralises addressing at the price of a dependency: when the DHCP server is down, new devices cannot join. Static addresses avoid the dependency but invite conflicts; reservations combine the two.

## Common mistakes

**Thinking the next hop appears in the packet.** The packet's destination IP never changes along the path; the next hop only determines the frame's MAC address.

**Ignoring longest-prefix match.** Adding `0.0.0.0/1` and `128.0.0.0/1` overrides a default route without deleting it — which is exactly how VPN clients capture all traffic, and why a "more specific" route from a VPN or container network can unexpectedly hijack a company subnet.

**Blaming the remote service for NAT exhaustion.** Intermittent timeouts to one external API from many pods often mean the NAT is out of ports. Check NAT metrics and reuse connections before opening a ticket with the provider.

**Letting idle connections die at the NAT.** Pooled database connections that fail after a quiet night are typically NAT or load-balancer idle timeouts. Configure keepalives and pool validation shorter than the timeout.

**Concluding a host is down because `ping` fails.** ICMP Echo is often filtered. Test the actual TCP port.

**Blocking all ICMP for "security".** It creates PMTUD black holes and breaks IPv6 neighbour discovery.

## Interview perspective

**"Walk me through what happens when a host sends a packet to a different subnet."** Cover the mask comparison, the default gateway, ARP for the gateway's MAC, TTL decrement and checksum update at the router, and that the IP destination stays fixed while MACs change per hop.

**"How does a router choose between 10.0.0.0/8 and 10.1.0.0/16 for 10.1.2.3?"** Longest-prefix match: the /16. Then mention administrative distance and metric as tie-breakers for equal prefixes only.

**"Compare OSPF and BGP."** OSPF: link-state, inside one AS, optimises cost, fast convergence. BGP: path-vector, between ASes, optimises policy, carries the internet table. A strong answer mentions the Facebook 2021 outage or route hijacks to show why BGP matters operationally.

**"Our service gets intermittent connection timeouts to a partner API at peak traffic."** Strong candidates suspect source NAT port exhaustion or conntrack limits, explain the per-destination port limit, and propose connection pooling, more NAT addresses and metrics to confirm.

**Follow-up: "Why does DHCP use broadcast and what does a relay do?"** The client has no address and does not know the server; broadcasts do not cross routers, so a relay forwards them as unicast to a central server with the originating subnet.

## Practice

1. Add `10.42.7.0/24 via 192.168.1.60` to `RouteLookup` and predict the output for `10.42.7.9` and `10.42.8.1` before running it.
2. Run `ip route get 8.8.8.8` (Linux) or `route -n get 8.8.8.8` (macOS) and identify the gateway and interface.
3. Extend the count-to-infinity table until RIP declares the network unreachable. How many rounds does it take, and how would split horizon change step 2?
4. A NAT gateway has two public addresses. Roughly how many simultaneous connections can it hold to one destination `IP:443`? What changes if the destination has four IPs?
5. Draw the DHCP timeline for an 8-hour lease where the server is down from hour 3 to hour 7.
6. Modify `Reachability` to connect to a port on a host in a documentation range, such as `192.0.2.1:80`, and explain the outcome you see.

```quiz
Q: A routing table has 0.0.0.0/0, 10.0.0.0/8 and 10.42.0.0/16. Which route is used for 10.42.7.9?
- [ ] 0.0.0.0/0, because the default route is always checked first
- [ ] 10.0.0.0/8, because it was added first
- [x] 10.42.0.0/16, because it is the longest matching prefix
- [ ] The one with the lowest metric
> All three match, and the router chooses the most specific. Metrics and administrative distance only decide between routes with the same prefix length. The default route is the last resort, not the first choice.
```

```quiz
Q: What causes the count-to-infinity problem?
- [ ] Link-state databases growing too large
- [x] Distance-vector routers trusting neighbours' distances that were derived from their own route
- [ ] TTL values that start too high
- [ ] BGP AS paths containing loops
> After a failure, each router believes the other still has a path, because neither knows the path went through itself. Link-state routers have a full map and avoid this; BGP avoids loops by rejecting AS paths that contain its own AS.
```

```quiz
Q: Many pods behind one NAT address get intermittent timeouts calling the same external API. What is the most likely cause?
- [ ] The API's DNS TTL is too short
- [ ] ARP cache entries are expiring
- [x] The NAT has run out of source ports for that destination address and port
- [ ] The pods' default gateway is wrong
> Each connection to the same destination IP and port needs a distinct public source port, and one address has about 64,000. A wrong gateway would fail every request, not intermittently. Connection pooling or more NAT addresses fix it.
```

```quiz
Q: Why can blocking all ICMP make large HTTPS responses hang while small ones work?
- [ ] TLS requires ICMP for its handshake
- [x] Path MTU Discovery relies on ICMP "fragmentation needed" or "Packet Too Big" messages
- [ ] ICMP carries TCP acknowledgments
- [ ] Routers stop forwarding packets with TTL above 64
> TCP sets Don't Fragment; when a large packet meets a smaller-MTU link, the router reports it with ICMP. If the report is dropped, the sender keeps resending packets too big to pass. Small exchanges fit and are unaffected.
```

## Quick revision {#quick-revision}

- Routing table: prefix → interface or next hop. Connected, static and dynamic routes. `ip route`, `netstat -rn`, `route print`.
- Default route `0.0.0.0/0` (`::/0`); its next hop is the default gateway.
- Longest-prefix match first; administrative distance, then metric, only for equal prefixes.
- Forwarding: dest IP unchanged; TTL−1, checksum recomputed, new frame to next hop's MAC. No route → ICMP Destination Unreachable.
- Static: predictable, no failover. Dynamic: learns routes, converges after failures. Floating static route = backup with worse distance.
- Distance-vector (RIP): share tables with neighbours, Bellman-Ford, count-to-infinity, split horizon/poison reverse. Link-state (OSPF, IS-IS): flood own links, full map, Dijkstra, areas. Path-vector (BGP): AS path prevents loops.
- OSPF: IGP, cost-based, areas around area 0. BGP: between ASes, TCP 179, policy-driven, eBGP/iBGP; leaks and hijacks; RPKI; anycast.
- NAT: static, dynamic, PAT (many-to-one via ports), DNAT/port forwarding. Translation table with idle timeouts. Port exhaustion per destination IP:port; fix with pooling, more IPs, private endpoints.
- ARP: broadcast request, unicast reply, cache; ARP only for on-link addresses; gratuitous ARP for failover; spoofable. NDP: ICMPv6 multicast NS/NA plus RS/RA, DAD, NUD.
- DHCP: UDP 67/68; DORA; lease with T1 50% renew (unicast), T2 87.5% rebind (broadcast), expiry; relay with giaddr; reservations; snooping vs rogue servers.
- ICMP: type/code; Echo 8/0, Unreachable 3 (code 4 = frag needed), Time Exceeded 11. ping, traceroute. Refused (RST) vs unreachable (ICMP) vs timeout (dropped). Never block PMTUD messages.

## Key takeaways {#key-takeaways}

- Every device forwards one hop at a time using its routing table; the longest matching prefix wins and the default gateway catches everything else.
- Static routes are simple but never react; dynamic protocols learn and heal, with link-state protocols converging faster than distance-vector ones.
- OSPF finds efficient paths inside a network; BGP applies policy between networks, and its trust-based design makes misconfigurations internet-visible.
- PAT lets many private hosts share one public address by rewriting ports, which creates state, idle timeouts and per-destination port limits that show up as production incidents.
- ARP and NDP map next-hop IPs to MACs, DHCP gives IPv4 hosts their addresses through leases, and ICMP reports what went wrong — so filtering it carelessly breaks the network.
