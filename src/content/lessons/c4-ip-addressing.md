---
summary: The Internet Protocol (IP) gives every interface an address and moves packets between networks one hop at a time. You will learn how IPv4 addresses and headers are built, how CIDR prefixes carve address space into subnets, which ranges are private or special, and how IPv6 changes addressing and neighbour discovery.
difficulty: intermediate
minutes: 70
objectives:
  - Explain how a 32-bit IPv4 address splits into a network prefix and a host part
  - Calculate the mask, network address, broadcast address and usable host range for any CIDR block
  - Design a VLSM addressing plan and summarise contiguous networks into a supernet
  - Classify an address as public, private, loopback, link-local or shared address space
  - Read the important fields of an IPv4 header and explain what TTL, fragmentation and checksum are for
  - Compare IPv4 with IPv6 and describe how IPv6 hosts find neighbours and configure addresses
---

## Introduction

When your Java service calls `https://api.example.com`, the bytes you write to a socket have to cross your laptop's Wi-Fi, a home router, an Internet Service Provider (ISP), several backbone networks and a data centre before they reach the server. None of those networks was designed together, they use different link technologies, and each one only knows about its immediate neighbours. Something has to give every machine a globally meaningful name and let each network forward a packet one step closer to it.

That something is the **Internet Protocol (IP)**. It sits at the network layer (layer 3) of the TCP/IP model and does two jobs. First, it defines **addresses**: numbers that identify a network interface and, crucially, say *which network* that interface lives on. Second, it defines the **datagram**: a packet with a header that carries the source and destination address plus the few control fields routers need. IP is deliberately simple. It does not promise delivery, ordering or freedom from duplicates; it promises only a *best effort* to forward each datagram independently. Reliability is added above it by TCP ([[c4-transport-layer]]).

A backend engineer meets IP addressing constantly: configuring a cloud Virtual Private Cloud (VPC) with CIDR blocks, writing firewall rules and security groups, reading `X-Forwarded-For` headers, debugging why a container cannot reach a database, or choosing whether a service should listen on `127.0.0.1` or `0.0.0.0`. This lesson builds the addressing model from the bits upward. The next module, [[c4-routing-nat]], uses it to explain how packets actually find their way.

## Before you start

- [[c4-tcpip-model]] — where the network layer sits and what encapsulation means: an IP datagram travels inside a link-layer frame and carries a TCP or UDP segment.
- [[c4-ethernet-data-link]] — MAC addresses and frames. IP addresses identify *where* a host is in the network; MAC addresses identify the next physical hop.
- Binary numbers — converting a number from 0 to 255 into eight bits. The lesson walks through it, but practise it if it is new.

## The intuition

A postal address works in layers: country, city, street, house number. A sorting office in another country does not need to know your house; it only needs to know "this goes to that country". The country's office only needs the city, and so on. Each step looks at the **most significant part** of the address that it has information about and ignores the rest.

An IP address works the same way, except the layers are bit positions instead of words. The leading bits name a network (the **prefix**), the trailing bits name a host within it. A router far away only stores "addresses starting with these bits go that way". Only the final router, attached to the destination network, cares about the host bits.

The analogy stops working in one place: postal addresses have fixed layers, while the boundary between network and host bits in IP is *movable*. The same 32-bit number can be read as a huge network with millions of hosts or a tiny one with two, depending on the prefix length that accompanies it. Most of this lesson is about that movable boundary.

## IPv4 Address Structure {#c4-ipv4-address}

An **IPv4 address** is a 32-bit unsigned number that identifies one network interface. A laptop with Wi-Fi and Ethernet has two interfaces and can have two addresses; a router has one per network it connects. Because 32 bits are hard to read, we write them in **dotted-decimal notation**: split into four 8-bit groups called **octets**, write each as a decimal number from 0 to 255, and join them with dots.

Take `192.168.10.77`. Each octet converts to eight bits:

| Octet | Decimal | Binary |
|---|---|---|
| 1 | 192 | `11000000` |
| 2 | 168 | `10101000` |
| 3 | 10 | `00001010` |
| 4 | 77 | `01001101` |

Read left to right, the address is the single number `11000000 10101000 00001010 01001101`, which is 3,232,238,157 in decimal. Software treats it as that number. The dots are only a human convenience, which is why `ping 3232238157` works on most systems and reaches the same host.

### Network part and host part

Every address is interpreted together with a **prefix length**: how many leading bits identify the network. With a prefix of 24, the first 24 bits (`192.168.10`) are the **network part** and the last 8 bits (`77`) are the **host part**. All interfaces on the same local network — the same Ethernet segment or Wi-Fi network — share the network part and differ only in the host part.

This split is what makes IP scale. A host deciding how to send a packet asks one question: does the destination share my network part? If yes, it is on the same link and can be reached directly, after looking up its MAC address. If no, the packet goes to a router. Routers in turn store routes for *prefixes*, not for individual addresses, so a single routing entry for `192.168.10.0/24` covers 256 addresses.

### The historical classes

Before 1993 the boundary was fixed by the first bits of the address, a scheme called **classful addressing**:

| Class | Leading bits | First octet | Default prefix | Hosts per network |
|---|---|---|---|---|
| A | `0` | 0–127 | /8 | about 16.7 million |
| B | `10` | 128–191 | /16 | 65,534 |
| C | `110` | 192–223 | /24 | 254 |
| D (multicast) | `1110` | 224–239 | none | — |
| E (reserved) | `1111` | 240–255 | none | — |

Classes wasted space badly. An organisation with 2,000 machines was too big for a class C and received a class B with 65,534 host addresses, wasting over 63,000 of them. Classful addressing has been replaced by CIDR (next section), and modern routers ignore classes entirely. You still need the table for two reasons: older documentation and some tools say "class C" when they mean "a /24", and the D range (`224.0.0.0/4`) is still multicast.

### Interfaces, not machines

An address belongs to an *interface*, and one interface can hold several addresses. A server might have `10.0.1.15` as its primary address and `10.0.1.16` as a secondary one for a second service. A container usually gets its own address on a virtual interface. When a Java server binds a socket, the address it binds to selects which interfaces it accepts connections on:

```java title="BindExample.java"
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;

public class BindExample {
    public static void main(String[] args) throws Exception {
        // 127.0.0.1: reachable only from this machine.
        try (ServerSocket local = new ServerSocket()) {
            local.bind(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0));
            System.out.println("loopback bound: " + local.getInetAddress().getHostAddress());
        }
        // 0.0.0.0 (the wildcard): accepts connections on every IPv4 interface.
        try (ServerSocket all = new ServerSocket()) {
            all.bind(new InetSocketAddress("0.0.0.0", 0));
            System.out.println("wildcard bound: " + all.getInetAddress().getHostAddress());
        }
    }
}
```

```output
loopback bound: 127.0.0.1
wildcard bound: 0.0.0.0
```

Port `0` asks the operating system for any free port, so the program runs anywhere. The difference between the two binds is a classic production bug: a service in a container that binds to `127.0.0.1` cannot be reached from outside the container, because outside traffic arrives on a different interface.

## IPv4 Datagram Header {#c4-ipv4-header}

An **IPv4 datagram** is the unit IP moves: a header followed by a payload (usually a TCP or UDP segment). The header is what every router reads on every hop, so its fields reveal exactly what IP does and does not do. Its fixed part is 20 bytes; options can extend it to 60 bytes, but options are rare on the public internet because many routers handle them slowly or drop them.

```mermaid title="IPv4 header fields (20 bytes without options)"
flowchart LR
  A["Version 4 bits | IHL 4 | DSCP+ECN 8 | Total Length 16"] --> B["Identification 16 | Flags 3 | Fragment Offset 13"]
  B --> C["TTL 8 | Protocol 8 | Header Checksum 16"]
  C --> D["Source Address 32"]
  D --> E["Destination Address 32"]
  E --> F["Options 0-40 bytes, then payload"]
```

Each row is 32 bits. Here is what each field is for, grouped by the job it does.

**Identifying the packet format.** *Version* is `4`. *IHL* (Internet Header Length) gives the header length in 32-bit words, so the minimum value 5 means 20 bytes. A receiver needs IHL to find where the payload starts.

**Quality of service.** The second byte is split into the 6-bit *DSCP* (Differentiated Services Code Point), which marks traffic classes such as voice so networks that honour it can prioritise them, and the 2-bit *ECN* (Explicit Congestion Notification), which lets a congested router mark a packet instead of dropping it.

**Size.** *Total Length* is the size of the whole datagram, header plus payload, in bytes. Sixteen bits cap a datagram at 65,535 bytes, though in practice the link's Maximum Transmission Unit (MTU), typically 1,500 bytes on Ethernet, limits it far more.

**Fragmentation.** If a datagram is larger than the next link's MTU, an IPv4 router can split it into **fragments**. *Identification* is a number shared by all fragments of one original datagram; *Fragment Offset* says where each fragment's data belongs, in 8-byte units; and the *Flags* field holds *MF* (More Fragments, set on all but the last) and *DF* (Don't Fragment). Only the destination reassembles. Fragmentation is costly and fragile — lose one fragment and the whole datagram is lost — so modern TCP stacks set DF and use Path MTU Discovery instead, covered in [[c4-mtu-mss-pmtud]].

**Loop protection.** *TTL* (Time To Live) starts at a value chosen by the sender (64 on Linux and macOS, 128 on Windows) and every router decrements it by one. A router that decrements it to zero drops the packet and sends an ICMP "Time Exceeded" message back. Without TTL, a routing loop would circulate packets forever. `traceroute` exploits this by sending packets with TTL 1, 2, 3 and so on and listening for the errors ([[c4-icmp]]).

**Demultiplexing.** *Protocol* tells the receiver which handler gets the payload: 6 is TCP, 17 is UDP, 1 is ICMP.

**Integrity.** *Header Checksum* covers the header only, not the payload. Because TTL changes on every hop, every router must recompute it. The payload is protected by TCP's or UDP's own checksum and by the link layer's frame check.

**Addressing.** *Source* and *Destination Address* are the two 32-bit addresses. Routers make their forwarding decision from the destination alone. Note what is *not* here: ports. Ports belong to TCP and UDP, which is why a pure layer-3 device cannot tell two connections between the same hosts apart — and why NAT, which rewrites ports, has to reach into the transport header ([[c4-nat-pat]]).

> [!NOTE] Best effort, visible in the header
> There is no sequence number, acknowledgment or retransmission field. IP has no way to notice loss. That gap is exactly what TCP fills.

## CIDR & Subnet Masks {#c4-cidr}

**Classless Inter-Domain Routing (CIDR)**, introduced in 1993 (RFC 1519, updated by RFC 4632), replaced the fixed class boundaries with a prefix length that can be any value from 0 to 32. A network is written in **CIDR notation**: the first address of the block, a slash, and the prefix length, as in `10.20.16.0/20`. That says "every address whose first 20 bits equal the first 20 bits of `10.20.16.0`".

A **subnet mask** expresses the same prefix as a 32-bit number: ones in the network positions, zeros in the host positions. A /20 mask is twenty ones followed by twelve zeros:

```text
11111111 11111111 11110000 00000000  =  255.255.240.0
```

Masks are always a run of ones followed by a run of zeros, so each octet of a mask can only be one of nine values: 0, 128, 192, 224, 240, 248, 252, 254, 255. Memorising that sequence makes mental subnetting much faster.

### Why the mask is a bitwise AND

To find which network an address belongs to, a host ANDs the address with the mask. AND keeps a bit only where the mask has a one, so the network bits survive and the host bits become zero.

| | Binary (third and fourth octets) | Dotted |
|---|---|---|
| Address `10.20.30.40` | `00011110 00101000` | `10.20.30.40` |
| Mask /20 | `11110000 00000000` | `255.255.240.0` |
| AND result | `00010000 00000000` | `10.20.16.0` |

The first two octets are unchanged because the mask is all ones there. In the third octet, `30` is `00011110`; keeping only its top four bits leaves `00010000`, which is 16. So `10.20.30.40/20` lives in network `10.20.16.0/20`.

This single operation is how a host decides "same subnet or via the router", and how a router checks whether a route matches a destination. It is cheap enough to run in hardware for every packet.

### Block sizes

A prefix of length *p* leaves 32 − *p* host bits, so the block contains 2^(32−p) addresses. Every step of one in the prefix halves the block:

| Prefix | Mask | Addresses | Usable hosts |
|---|---|---|---|
| /8 | 255.0.0.0 | 16,777,216 | 16,777,214 |
| /16 | 255.255.0.0 | 65,536 | 65,534 |
| /20 | 255.255.240.0 | 4,096 | 4,094 |
| /24 | 255.255.255.0 | 256 | 254 |
| /26 | 255.255.255.192 | 64 | 62 |
| /28 | 255.255.255.240 | 16 | 14 |
| /30 | 255.255.255.252 | 4 | 2 |
| /31 | 255.255.255.254 | 2 | 2 (point-to-point, RFC 3021) |
| /32 | 255.255.255.255 | 1 | a single host route |

"Usable" subtracts two addresses reserved in each subnet, explained in the next section. A `/0` (`0.0.0.0/0`) matches every address; it is the **default route**.

Blocks are always **aligned**: a /26 starts at a multiple of 64 in its last octet (0, 64, 128 or 192), a /20 at a multiple of 16 in its third octet. `10.20.20.0/20` is therefore not a valid network address — its host bits are not zero — and most tools will either reject it or silently normalise it to `10.20.16.0/20`. Cloud providers reject misaligned VPC blocks.

> [!TIP] Wildcard masks
> Some router access lists (Cisco IOS, OSPF configuration) use a **wildcard mask**, the bitwise inverse of the subnet mask: /20 becomes `0.0.15.255`. Same information, opposite polarity.

## Network, Broadcast & Host Ranges {#c4-subnetting}

**Subnetting** means taking a block of addresses and working out — or deciding — how it divides into networks. For any subnet, four values matter: the **network address**, the **broadcast address**, the **usable host range** and the number of hosts.

The **network address** is the address with all host bits zero. It names the subnet itself, appears in routing tables, and is not assigned to a host. The **broadcast address** has all host bits set to one; a packet sent to it is delivered to every host on that subnet (a *directed broadcast*). It is not assigned either. Every address strictly between them is a **usable host address**. That is why a subnet with 2^h addresses has 2^h − 2 usable hosts. Separately, `255.255.255.255` is the *limited broadcast* address, meaning "everyone on this link", which DHCP clients use before they have an address ([[c4-dhcp]]).

By convention the first usable address (`.1` in a /24) is often the router's, but nothing in IP requires that; AWS, for example, reserves the first four and the last address of each VPC subnet for its own services.

### The fast method

You can subnet in your head without converting every octet to binary:

1. Find the **interesting octet**: the octet where the mask is neither 255 nor 0.
2. Compute the **block size**: 256 minus the mask value in that octet.
3. The network address in that octet is the largest multiple of the block size that is not greater than the address's value there. Octets before it copy the address; octets after it become 0.
4. The broadcast is the next network address minus one: network value + block size − 1 in the interesting octet, 255 in every later octet.

Apply it to `192.168.10.77/26`. The mask is `255.255.255.192`, so the interesting octet is the fourth and the block size is 256 − 192 = 64. Multiples of 64 are 0, 64, 128, 192; the largest not above 77 is 64. So the network is `192.168.10.64`, the broadcast is 64 + 64 − 1 = `192.168.10.127`, and hosts run from `.65` to `.126`: 62 usable addresses.

Now `10.20.30.40/20`. The mask is `255.255.240.0`, the interesting octet is the third, block size 256 − 240 = 16. Multiples of 16 around 30 are 16 and 32, so the network is `10.20.16.0`. The broadcast is third octet 16 + 16 − 1 = 31, fourth octet 255: `10.20.31.255`. Hosts are `10.20.16.1` to `10.20.31.254`, 4,094 of them. Notice the host range crosses an octet boundary — `10.20.17.0` and `10.20.20.255` are perfectly normal host addresses in this subnet, a fact that surprises people who think in /24s.

### Worked example: a subnet calculator

The program below does exactly what a host's network stack does: parse the address into a 32-bit `int`, build the mask by shifting, AND to get the network, OR with the inverted mask to get the broadcast.

```java title="SubnetCalc.java"
public class SubnetCalc {
    // Parse dotted-quad text into the 32-bit number the network really uses.
    static int parse(String ip) {
        String[] parts = ip.split("\\.");
        int value = 0;
        for (String p : parts) {
            value = (value << 8) | Integer.parseInt(p);
        }
        return value;
    }

    static String format(int ip) {
        return ((ip >>> 24) & 0xFF) + "." + ((ip >>> 16) & 0xFF) + "."
                + ((ip >>> 8) & 0xFF) + "." + (ip & 0xFF);
    }

    public static void main(String[] args) {
        String[] inputs = {"192.168.10.77/26", "10.20.30.40/20", "172.16.5.9/31"};
        for (String cidr : inputs) {
            String[] split = cidr.split("/");
            int ip = parse(split[0]);
            int prefix = Integer.parseInt(split[1]);
            // prefix 0 would shift by 32, which Java treats as a shift by 0.
            int mask = prefix == 0 ? 0 : -1 << (32 - prefix);
            int network = ip & mask;
            int broadcast = network | ~mask;
            long total = 1L << (32 - prefix);
            System.out.println(cidr);
            System.out.println("  mask      " + format(mask));
            System.out.println("  network   " + format(network));
            if (prefix <= 30) {
                System.out.println("  broadcast " + format(broadcast));
                System.out.println("  hosts     " + format(network + 1) + " - "
                        + format(broadcast - 1) + " (" + (total - 2) + " usable)");
            } else {
                System.out.println("  hosts     " + total + " addresses, no broadcast (RFC 3021)");
            }
        }
    }
}
```

```output
192.168.10.77/26
  mask      255.255.255.192
  network   192.168.10.64
  broadcast 192.168.10.127
  hosts     192.168.10.65 - 192.168.10.126 (62 usable)
10.20.30.40/20
  mask      255.255.240.0
  network   10.20.16.0
  broadcast 10.20.31.255
  hosts     10.20.16.1 - 10.20.31.254 (4094 usable)
172.16.5.9/31
  mask      255.255.255.254
  network   172.16.5.8
  hosts     2 addresses, no broadcast (RFC 3021)
```

A few details carry the reasoning. Java's `int` is signed, but bit operations do not care: `-1` is thirty-two ones, so `-1 << (32 - prefix)` leaves exactly `prefix` ones at the top. The special case for prefix 0 exists because Java masks shift distances to five bits, so `-1 << 32` equals `-1`, not `0` — a real bug in naive implementations. `format` uses `>>>` (unsigned shift) so the top octet does not come out negative. The total uses `long` because a /0 has 2^32 addresses, which does not fit in an `int`. Finally, /31 is special: RFC 3021 allows both addresses of a /31 to be hosts on a point-to-point link between two routers, where a broadcast address is pointless; /32 is a single host.

## VLSM & Supernetting {#c4-vlsm-supernetting}

**Variable Length Subnet Masking (VLSM)** means dividing one address block into subnets of *different* sizes, each sized to its need. **Supernetting** (also called route summarisation or aggregation) is the reverse: combining several contiguous networks into one shorter prefix. Both are only possible because CIDR made the prefix length flexible.

### VLSM: an addressing plan

Suppose you own `10.1.0.0/24` (256 addresses) and need four networks: an application tier of 100 hosts, a database tier of 50, a management network of 20 and a point-to-point link of 2. With fixed-size subnets you would need four equal pieces, /26 each (62 hosts) — too small for the application tier. VLSM sizes each one separately:

1. For each need, pick the smallest block whose usable count fits: 100 → /25 (126), 50 → /26 (62), 20 → /27 (30), 2 → /30 (2).
2. Allocate **largest first**. Large blocks have strict alignment, so placing them first guarantees they fit on their boundaries and the small blocks fill the gaps.

| Network | Need | Block | Range | Usable |
|---|---|---|---|---|
| App tier | 100 | `10.1.0.0/25` | .0 – .127 | 126 |
| DB tier | 50 | `10.1.0.128/26` | .128 – .191 | 62 |
| Management | 20 | `10.1.0.192/27` | .192 – .223 | 30 |
| Link | 2 | `10.1.0.224/30` | .224 – .227 | 2 |
| Free | — | `10.1.0.228` – `.255` | | room to grow |

Each block starts on a multiple of its own size, and none overlap. If you had allocated the /30 first at `.0`, the /25 could no longer start at `.0` and would have to move to `.128`, pushing the /26 and /27 into awkward positions or off the end. That is why "largest first" is the rule.

In real cloud work, leave headroom. Subnets are hard to resize after resources are placed in them, and Kubernetes clusters in particular consume one address per pod in many network plugins, so a /24 that looks generous can run out.

### Supernetting: summarising routes

Now the reverse. A router knows about four networks behind the same next hop: `192.168.4.0/24`, `192.168.5.0/24`, `192.168.6.0/24` and `192.168.7.0/24`. Write the third octets in binary:

```text
4 = 000001 00
5 = 000001 01
6 = 000001 10
7 = 000001 11
```

The first six bits of the third octet are common; only the last two vary, and they cover all four combinations. So the common prefix is 16 + 6 = 22 bits, and the four routes collapse into one: `192.168.4.0/22`. Advertising one route instead of four is what keeps the global internet routing table at about a million IPv4 entries rather than many millions.

Summarisation has two conditions. The networks must be **contiguous and complete** for the summary — if `192.168.6.0/24` actually lived elsewhere, the /22 would attract traffic for it to the wrong place. And the first network must be **aligned** to the summary size: `192.168.5.0` through `192.168.8.0` is four contiguous /24s but cannot be one /22, because a /22 must start at a multiple of 4 in the third octet. That range needs `192.168.5.0/24`, `192.168.6.0/23` and `192.168.8.0/24`.

When a summary does include a gap, longest-prefix matching (explained in [[c4-default-gateway]]) lets a more specific route override it, which is how networks punch exceptions into aggregates.

## Private, Public, Loopback & Link-Local IPs {#c4-private-public-ip}

Not every IPv4 address is meant to be reachable from the internet. The Internet Assigned Numbers Authority (IANA) and the regional registries reserve several ranges for special purposes, and recognising them on sight is a basic debugging skill.

A **public address** is globally unique and routed on the internet. Regional Internet Registries (ARIN, RIPE NCC, APNIC, LACNIC, AFRINIC) allocate them to ISPs and organisations. The free pool of IPv4 addresses ran out in all regions between 2011 and 2019, so public addresses are now scarce and traded.

A **private address** comes from the ranges in RFC 1918. Anyone may use them inside their own network without asking, and they are not routed on the public internet — ISPs drop them at their borders.

| Range | CIDR | Size | Typical use |
|---|---|---|---|
| `10.0.0.0` – `10.255.255.255` | `10.0.0.0/8` | 16.7 million | Cloud VPCs, large enterprises |
| `172.16.0.0` – `172.31.255.255` | `172.16.0.0/12` | 1 million | Docker's default bridge networks |
| `192.168.0.0` – `192.168.255.255` | `192.168.0.0/16` | 65,536 | Home and small-office routers |

Because many networks reuse the same private ranges, a device with a private address reaches the internet through **NAT**, which swaps its private source address for a public one ([[c4-nat-pat]]). The reuse also causes the classic problem of overlap: two companies that both use `10.0.0.0/16` cannot connect their networks by a VPN or VPC peering without renumbering or translating one side. Pick unusual private ranges for new cloud networks to avoid it.

The `172.16.0.0/12` range is often misremembered as `172.16.0.0/16`. It runs to `172.31.255.255`; `172.32.0.1` is a *public* address.

The other special ranges:

| Range | Name | Meaning |
|---|---|---|
| `127.0.0.0/8` | **Loopback** | Never leaves the host. `127.0.0.1` (`localhost`) is the usual one, but the whole /8 loops back on Linux. |
| `169.254.0.0/16` | **Link-local** | Self-assigned when no DHCP server answers (RFC 3927). Valid only on one link; never routed. |
| `100.64.0.0/10` | **Shared address space** | For carrier-grade NAT between an ISP and its customers (RFC 6598). |
| `0.0.0.0/8` | "This network" | `0.0.0.0` means "unspecified": as a bind address, all interfaces; as a source, "I have no address yet". |
| `224.0.0.0/4` | Multicast | One-to-many groups. |
| `192.0.2.0/24`, `198.51.100.0/24`, `203.0.113.0/24` | Documentation | Reserved for examples (RFC 5737), so docs never point at real hosts. |
| `240.0.0.0/4` | Reserved | Former class E; not usable on most systems. |

Two of these show up in real debugging. An address in `169.254.x.x` on a laptop means DHCP failed — the machine gave up and picked a link-local address, so it can talk to neighbours but not the internet. And `169.254.169.254` is the **instance metadata service** on AWS, Azure and Google Cloud: a link-local address that every virtual machine can reach to fetch credentials and configuration. That makes it a high-value target in Server-Side Request Forgery (SSRF) attacks, where an attacker tricks a server into fetching a URL; services that fetch user-supplied URLs must block it.

Java can classify addresses directly:

```java title="Classify.java"
import java.net.InetAddress;

public class Classify {
    public static void main(String[] args) throws Exception {
        String[] samples = {"10.4.2.1", "172.31.0.9", "172.32.0.9", "127.0.0.1",
                "169.254.169.254", "8.8.8.8"};
        for (String s : samples) {
            // Literal addresses are parsed locally; no DNS lookup happens.
            InetAddress a = InetAddress.getByName(s);
            System.out.printf("%-16s private=%-5b loopback=%-5b linkLocal=%b%n", s,
                    a.isSiteLocalAddress(), a.isLoopbackAddress(), a.isLinkLocalAddress());
        }
    }
}
```

```output
10.4.2.1         private=true  loopback=false linkLocal=false
172.31.0.9       private=true  loopback=false linkLocal=false
172.32.0.9       private=false loopback=false linkLocal=false
127.0.0.1        private=false loopback=true  linkLocal=false
169.254.169.254  private=false loopback=false linkLocal=true
8.8.8.8          private=false loopback=false linkLocal=false
```

`isSiteLocalAddress` is Java's name for the RFC 1918 check. It does not know about `100.64.0.0/10`, so an SSRF filter must not rely on it alone.

## IPv4 vs IPv6 {#c4-ipv4-vs-ipv6}

**IPv6** is the successor to IPv4, specified in RFC 8200. It exists mainly because 32 bits give about 4.3 billion addresses, far fewer than the number of devices now online. NAT stretched IPv4 for two decades, at the cost of breaking end-to-end reachability. IPv6 uses 128-bit addresses — about 3.4 × 10^38 — so every device can have globally unique addresses again.

The bigger address is the headline, but the designers also cleaned up the header and moved several jobs elsewhere:

| Aspect | IPv4 | IPv6 |
|---|---|---|
| Address size | 32 bits, dotted decimal | 128 bits, hexadecimal groups |
| Header | 20–60 bytes, variable | 40 bytes fixed, plus optional extension headers |
| Header checksum | Yes, recomputed every hop | None; relies on link and transport checksums |
| Fragmentation | Routers or sender | Sender only; routers send ICMPv6 "Packet Too Big" |
| Minimum MTU | 68 bytes (576 for reassembly) | 1,280 bytes |
| Hop limit field | TTL | Hop Limit (same behaviour, honest name) |
| Address resolution | ARP (broadcast) | Neighbor Discovery over ICMPv6 (multicast) |
| Broadcast | Yes | No; multicast replaces it |
| Auto-configuration | DHCP | SLAAC and/or DHCPv6 |
| NAT | Ubiquitous | Not needed for address shortage |

Each change has a reason. Removing the checksum and router fragmentation means routers do less work per packet. A fixed header makes hardware parsing simpler; anything optional goes into a chain of **extension headers** linked by the *Next Header* field, which replaces IPv4's Protocol field. Dropping broadcast removes a source of noise: in IPv4, every ARP request interrupts every host on the link, whereas IPv6 multicast reaches only hosts that listen to a specific group.

### Living with both

IPv4 and IPv6 are not compatible on the wire: an IPv6-only host cannot talk to an IPv4-only host without a translator. The transition therefore relies on three approaches. **Dual stack** — every host and router runs both protocols — is the most common; your laptop probably has both kinds of address right now. **Tunnelling** carries one protocol inside the other across networks that lack it. **Translation**, such as NAT64 with DNS64, lets IPv6-only clients reach IPv4 servers; many mobile networks run IPv6-only internally this way.

For a client, dual stack raises a question: if DNS returns both an `A` (IPv4) and an `AAAA` (IPv6) record, which to try? Most clients use **Happy Eyeballs** (RFC 8305): try IPv6 first, and if it has not connected within a short delay (around 250 ms is recommended), start IPv4 in parallel and use whichever connects first. This prevents a broken IPv6 path from making a site seem slow. Java's `HttpClient` does not implement Happy Eyeballs; by default the JVM prefers IPv4 addresses unless the system property `java.net.preferIPv6Addresses` is set.

Adoption is uneven. Google's public statistics show close to half of its users reaching it over IPv6 by 2025, with large differences between countries and networks. Backend engineers should assume both protocols exist: log and parse addresses with a type that handles both (`InetAddress`), size database columns for 45-character IPv6 text, and test that services listen on IPv6 as well.

## IPv6 Addressing & Neighbor Discovery {#c4-ipv6-addressing}

An **IPv6 address** is 128 bits written as eight groups of four hexadecimal digits separated by colons, such as `2001:0db8:0000:0000:0000:ff00:0042:8329`. Two rules shorten it (RFC 5952 defines the canonical form):

1. Drop leading zeros in each group: `2001:db8:0:0:0:ff00:42:8329`.
2. Replace the single longest run of all-zero groups with `::`, once only: `2001:db8::ff00:42:8329`.

`::` may appear only once because otherwise the reader could not tell how many zero groups each one stands for. The loopback address `0:0:0:0:0:0:0:1` becomes `::1`, and the unspecified address is `::`. In URLs, an IPv6 literal goes in square brackets so its colons are not confused with the port: `http://[2001:db8::1]:8080/`.

### Structure

IPv6 uses CIDR exactly as IPv4 does, but the conventions are different. A typical global address splits into three parts:

| Bits | Part | Who chooses it |
|---|---|---|
| 48 (often) | Global routing prefix | Registry and ISP |
| 16 | Subnet ID | The organisation |
| 64 | **Interface identifier** | The host |

A standard LAN subnet is always a **/64**. That is not a waste: it is what makes stateless auto-configuration work, because the host can choose its own 64-bit identifier without collisions. A site commonly receives a /48 or /56, which gives it 65,536 or 256 /64 subnets. Subnetting in IPv6 is therefore about choosing subnet IDs, not squeezing host counts.

The main address types:

| Prefix | Type | Notes |
|---|---|---|
| `2000::/3` | Global unicast | Public, routed. `2001:db8::/32` is reserved for documentation. |
| `fe80::/10` | Link-local | Every IPv6 interface always has one; never routed. |
| `fc00::/7` (in practice `fd00::/8`) | Unique local (ULA) | The IPv6 counterpart to RFC 1918 private space. |
| `ff00::/8` | Multicast | Replaces broadcast. `ff02::1` is all nodes on the link. |
| `::1/128` | Loopback | |
| `::ffff:0:0/96` | IPv4-mapped | `::ffff:192.0.2.1` represents an IPv4 address inside IPv6 sockets. |

Link-local addresses are always present, even when nothing else is configured, and the routing and neighbour protocols use them. Because the same `fe80::` prefix exists on every interface, a link-local address is ambiguous without the interface name, so it is written with a **zone index**: `fe80::1%eth0`.

### Neighbor Discovery

IPv4 needs ARP to map an IP address to a MAC address and DHCP to obtain an address. IPv6 folds both jobs, and more, into the **Neighbor Discovery Protocol (NDP)** (RFC 4861), which runs as five ICMPv6 message types:

| Message | Purpose |
|---|---|
| Router Solicitation (RS) | A host asks "are there routers here?" |
| Router Advertisement (RA) | A router announces itself, the on-link prefixes and configuration flags |
| Neighbor Solicitation (NS) | "Who has this IPv6 address? Tell me your MAC" — also used to detect duplicates |
| Neighbor Advertisement (NA) | The reply carrying the link-layer address |
| Redirect | A router tells a host a better first hop for a destination |

Address resolution with NS/NA replaces ARP, but instead of broadcasting to everyone it sends to a **solicited-node multicast address** derived from the last 24 bits of the target address (`ff02::1:ffXX:XXXX`). Only hosts whose address ends in those bits listen to that group, so almost nobody else is disturbed. [[c4-arp-ndp]] compares the two in detail.

### SLAAC: how a host gets an address without a server

**Stateless Address Autoconfiguration (SLAAC)** (RFC 4862) lets a host build its own global address:

1. The host forms a link-local address: `fe80::` plus an interface identifier.
2. It runs **Duplicate Address Detection (DAD)**: it sends a Neighbor Solicitation for its tentative address. If nobody answers, the address is unique.
3. It sends a Router Solicitation; a router replies with a Router Advertisement containing a prefix such as `2001:db8:1:2::/64`.
4. The host combines that prefix with an interface identifier to form a global address, runs DAD again, and installs the router as its default gateway.

Early implementations derived the interface identifier from the MAC address (the EUI-64 method), which embedded a hardware identifier in every packet and let websites track a device across networks. Modern operating systems instead use **stable privacy identifiers** (RFC 7217) that differ per network and, for outgoing connections, short-lived **temporary addresses** (RFC 8981) that rotate regularly. As a result, a laptop commonly shows several global IPv6 addresses at once — normal, not a misconfiguration.

The RA's flags tell hosts whether to also use **DHCPv6**, either for addresses (*managed*) or only for extra settings such as DNS servers (*other config*). Networks that need central address records, such as enterprises, use DHCPv6; home networks typically use SLAAC alone.

> [!WARNING] Rogue router advertisements
> Any host on a link can send an RA and become everyone's default gateway, just as ARP can be spoofed in IPv4. Managed switches offer **RA Guard** to drop RAs from ports that should not have routers.

## Visual walkthrough: one packet's addresses

```mermaid title="A host decides how to send a packet"
flowchart TD
  A["Packet for 10.20.30.40"] --> B{"(dest AND mask) == my network?"}
  B -- yes --> C["Resolve dest MAC with ARP or NDP"]
  B -- no --> D["Resolve gateway MAC"]
  C --> E["Frame to dest MAC, IP header to dest IP"]
  D --> F["Frame to gateway MAC, IP header still to dest IP"]
```

The key detail is in the last box: when a packet goes via a router, the **IP destination stays the final host** while the **frame destination is the router's MAC**. IP addresses are end to end; MAC addresses change at every hop.

## In real systems

**Cloud VPCs.** Creating a VPC starts with choosing a CIDR block, such as `10.0.0.0/16`, and then carving subnets per availability zone and tier — VLSM in practice. AWS allows VPC blocks between /16 and /28, reserves five addresses per subnet, and can attach an IPv6 /56 with /64 subnets. See [[c4-vpc-subnets]].

**Firewalls and security groups.** Rules are written as CIDRs: allow `10.0.0.0/16` to port 5432, allow `0.0.0.0/0` (and `::/0`) to port 443. A rule that says `0.0.0.0/0` but omits `::/0` silently leaves IPv6 clients blocked; one that opens port 22 to `0.0.0.0/0` exposes SSH to the internet. See [[c4-security-groups-nacl]].

**Containers and Kubernetes.** Docker creates bridge networks from `172.17.0.0/16` upwards; Kubernetes uses a pod CIDR and a service CIDR. If either overlaps a corporate or VPN range, traffic to those destinations goes into the cluster instead. See [[c4-container-networking]].

**Application code.** Rate limiters and audit logs record client IPs. Behind a load balancer, the TCP peer is the balancer, and the client address arrives in `X-Forwarded-For`, which must only be trusted from known proxies ([[c4-proxy-forwarded-headers]]). Rate limiting per IPv6 address is ineffective because one user controls a whole /64; limit per /64 instead.

## Trade-offs and alternatives

Smaller subnets waste fewer addresses but leave little room to grow, and resizing later means moving workloads. Larger subnets are easy to operate but make broadcast domains bigger in IPv4 and use up private space that might later be needed for peering. Most teams err towards larger blocks with deliberately unused space between them.

Summarisation shrinks routing tables and hides internal churn from neighbours, at the cost of precision: a summary keeps attracting traffic for a subnet that has failed, which is then dropped at the summarising router instead of being rerouted early.

IPv6 removes address scarcity and NAT, but running dual stack doubles the surface to configure, monitor and secure. IPv6-only with NAT64 reduces that, at the cost of translation for IPv4-only destinations.

## Common mistakes

**Treating every network as a /24.** Engineers assume `10.20.17.0` must be a network address. In a /20 it is an ordinary host. Always compute with the actual prefix.

**Misaligned CIDR blocks.** Writing `192.168.1.100/26` as a network. The host bits are not zero; the network is `192.168.1.64/26`. Tools may silently normalise it and create a rule that covers different addresses than you intended.

**Forgetting `172.16.0.0/12` spans sixteen /16s.** `172.20.x.x` is private; `172.32.x.x` is public. The same error appears in hand-written SSRF filters.

**Binding to loopback inside containers.** A service listening on `127.0.0.1` is unreachable through the container's published port. Bind to `0.0.0.0` (and `::`) and restrict access with the network or firewall instead.

**Shift-by-32 in mask code.** In Java and C-family languages, shifting a 32-bit value by 32 does not produce zero. Special-case prefix 0.

**Writing IPv6 without brackets in URLs, or compressing `::` twice.** `http://2001:db8::1:8080` is ambiguous; use `[2001:db8::1]:8080`. And `2001::1::2` is invalid.

**Opening a firewall for IPv4 only.** Dual-stack clients may prefer IPv6 and fail. Write rules for both families.

## Interview perspective

**"Given 172.16.45.200/21, what are the network and broadcast addresses?"** Show the method: the interesting octet is the third (mask 248), block size 8, the largest multiple of 8 not above 45 is 40. Network `172.16.40.0`, broadcast `172.16.47.255`, 2,046 usable hosts. Interviewers want to see the method, not a memorised answer.

**"Why does a subnet lose two addresses?"** The all-zeros host part names the network; the all-ones host part is the broadcast. Mention the /31 exception for point-to-point links to show depth.

**"How does a host know whether to send a packet to the router?"** It ANDs the destination with its own mask and compares with its own network. Different means off-link, so it sends the frame to the default gateway's MAC while keeping the final destination IP.

**"Why did IPv6 remove the header checksum?"** Links (Ethernet's CRC) and transports (TCP/UDP checksums, mandatory for UDP over IPv6) already protect the data, and removing it saves every router a recomputation per hop.

**Follow-up: "How would you plan the CIDR for a new multi-region cloud deployment?"** Choose non-overlapping private ranges per region and per environment, avoid ranges already used by offices and VPNs, size subnets for growth (especially Kubernetes pod addressing), and keep blocks summarisable so each region can be advertised as one route.

## Practice

1. Convert `10.255.128.3` to binary and state its network address with prefixes /9, /17 and /25.
2. For `192.168.50.130/27`, find the mask, network, broadcast and usable range by hand, then check with `SubnetCalc`.
3. You own `172.20.0.0/22`. Create a VLSM plan for subnets of 400, 200, 100 and 10 hosts, largest first. How much space remains?
4. Can `10.8.0.0/16`, `10.9.0.0/16`, `10.10.0.0/16` and `10.11.0.0/16` be summarised as one prefix? What about `10.9.0.0/16` to `10.12.0.0/16`?
5. Shorten `2001:0db8:0000:0042:0000:0000:0000:0001` to canonical form.
6. Extend `Classify` with a method that also flags `100.64.0.0/10` and `0.0.0.0/8`, using the AND-and-compare technique from `SubnetCalc`.

```quiz
Q: What is the network address of 10.20.30.40/20?
- [ ] 10.20.30.0
- [x] 10.20.16.0
- [ ] 10.20.0.0
- [ ] 10.20.32.0
> The /20 mask is 255.255.240.0, so the third octet keeps only its top four bits: 30 (00011110) becomes 16 (00010000). 10.20.30.0 is the /24 answer, a common mistake when people assume every network ends at an octet boundary.
```

```quiz
Q: Why are routes 192.168.5.0/24 through 192.168.8.0/24 not summarisable as a single /22?
- [ ] They are private addresses
- [ ] A /22 only covers two /24 networks
- [x] A /22 must start on a multiple of 4 in the third octet, and 5 is not one
- [ ] Summaries must be shorter than /16
> A /22 covers four /24s, but CIDR blocks are aligned: valid /22s start at 192.168.4.0 or 192.168.8.0. The four networks are contiguous but straddle two /22 boundaries, so they need 192.168.5.0/24, 192.168.6.0/23 and 192.168.8.0/24.
```

```quiz
Q: A laptop shows the address 169.254.17.9 on its Wi-Fi interface. What is the most likely explanation?
- [ ] It is behind carrier-grade NAT
- [x] It did not get an answer from a DHCP server and self-assigned a link-local address
- [ ] It is connected to a corporate VPN
- [ ] It is talking to the cloud metadata service
> 169.254.0.0/16 is IPv4 link-local, chosen automatically when DHCP fails. Carrier-grade NAT uses 100.64.0.0/10. The metadata service lives at 169.254.169.254, but a host does not take that as its own address.
```

```quiz
Q: How does an IPv6 host find the MAC address of a neighbour?
- [ ] It broadcasts an ARP request to ff:ff:ff:ff:ff:ff
- [ ] It asks the DHCPv6 server
- [x] It sends an ICMPv6 Neighbor Solicitation to the neighbour's solicited-node multicast address
- [ ] It derives it from the neighbour's interface identifier
> NDP replaces ARP. IPv6 has no broadcast, so the solicitation goes to a multicast group that only hosts with matching low-order address bits join. Interface identifiers are no longer MAC-derived on modern systems, so the MAC cannot be computed from the address.
```

## Quick revision {#quick-revision}

- IPv4 address: 32 bits, four octets in dotted decimal; it identifies an interface. Prefix length splits it into network and host parts.
- Classes A/B/C are historical; CIDR (1993) allows any prefix /0–/32. Class D (`224.0.0.0/4`) is still multicast.
- Mask = prefix ones then zeros. Octet values: 0, 128, 192, 224, 240, 248, 252, 254, 255. Network = address AND mask.
- Block size = 256 − mask octet; addresses = 2^(32−p); usable = 2^(32−p) − 2 (except /31 point-to-point and /32 host).
- Network address: host bits all 0. Broadcast: host bits all 1. `255.255.255.255` is limited broadcast.
- VLSM: size each subnet to its need, allocate largest first on aligned boundaries. Supernetting: combine contiguous, aligned networks into a shorter prefix.
- IPv4 header: 20 bytes minimum; TTL decremented per hop (loop protection); Protocol 6/17/1; checksum covers header only; DF/MF and offset for fragmentation; no ports.
- Private: `10/8`, `172.16/12`, `192.168/16`. Loopback `127/8`. Link-local `169.254/16` (DHCP failed; metadata at `.169.254`). CGNAT `100.64/10`.
- IPv6: 128 bits, hex groups, `::` once. 40-byte fixed header, no checksum, no router fragmentation, no broadcast, Hop Limit.
- IPv6 LANs are /64. Link-local `fe80::/10` (with zone `%eth0`), ULA `fd00::/8`, global `2000::/3`, loopback `::1`.
- NDP (ICMPv6 RS/RA/NS/NA/Redirect) replaces ARP and router discovery. SLAAC: link-local, DAD, RA prefix, global address; privacy addresses rotate.
- Dual stack + Happy Eyeballs is the common transition path; NAT64/DNS64 for IPv6-only networks.

## Key takeaways {#key-takeaways}

- An IP address is a number whose leading bits name a network; the prefix length decides where that boundary falls, and everything in subnetting follows from one AND operation.
- Each subnet reserves its first (network) and last (broadcast) address; block sizes are powers of two and always aligned.
- VLSM sizes subnets to need, and supernetting aggregates them; both keep address use and routing tables efficient.
- Private, loopback, link-local and shared ranges are not internet-routable; recognising them quickly speeds up debugging and is essential for SSRF defences.
- The IPv4 header exposes IP's contract: best-effort forwarding with loop protection (TTL), but no reliability and no ports.
- IPv6 fixes address scarcity and simplifies router work; hosts configure themselves with SLAAC and find neighbours with NDP multicast instead of ARP broadcast.
