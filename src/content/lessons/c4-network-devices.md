---
summary: Every packet your Java service sends leaves through a network card, crosses copper, glass or radio, and is handed between hubs, switches, routers, modems and access points. You will learn what each device does, which layer it works at, and how bits physically become signals, so that network diagrams and outages stop being black boxes.
difficulty: beginner
minutes: 50
objectives:
  - Explain what a Network Interface Card does and decode the parts of a MAC address
  - Compare hubs, switches and routers by layer, forwarding decision, collision domain and broadcast domain
  - Identify the separate roles hidden inside a home "router" — modem, gateway, switch and access point
  - Explain how the physical layer turns bits into signals, and the difference between baud rate and bit rate
  - Choose between copper, fibre and radio media for a given distance, speed and environment
  - Classify a link as simplex, half-duplex or full-duplex and explain the consequences for throughput
---

## Introduction

When your Spring Boot service calls `HttpClient.send(...)`, the request becomes bytes in a socket buffer, then a TCP segment, then an IP packet. Up to that point everything is software. The packet still has to leave the machine and cross a building, a city and an ocean. That part is done by **hardware**: a network card puts the bits on a cable or into the air, a switch carries them across the office, a router passes them towards another network, and a modem translates them onto the line your Internet provider runs.

Backend engineers rarely configure these boxes by hand, but they meet their effects every week. A service that is fast in the data centre but slow from home is often crossing a congested Wi-Fi link. A "network partition" in a distributed system is frequently a failed switch. Cloud networking (VPCs, subnets, gateways) is a software imitation of exactly these devices, and its vocabulary — gateway, broadcast domain, MAC address, MTU — only makes sense once you know the physical originals.

This lesson walks from the edge of a single computer outwards: the network card, the devices that join cards together, the devices at the edge of a home or office, and finally the physical layer itself — signals, media and transmission modes.

## Before you start

- **Networking basics** — what a network, a host and a packet are. See [[c4-networking-basics]].
- **Layered models** — the idea that networking is split into layers (physical, data link, network, transport, application). See [[c4-osi-model]] and [[c4-tcpip-model]]. This lesson refers to them as Layer 1, Layer 2 and Layer 3.
- **IP addresses** at the level of "every host has an address like `192.168.1.20`". Details come in [[c4-ip-addressing]].

## The intuition

Think of a postal system inside a large company. Every desk has a **mail slot** with a fixed desk number; that is the network card and its MAC address. On each floor, a **mail clerk** looks at the desk number on every envelope and carries it straight to that desk; that is a switch. In the old days, before clerks, someone stood in the corridor and shouted every letter's contents to the whole floor; that is a hub. Letters for another building go to the **mailroom**, which reads the street address (not the desk number), decides which van to use, and puts the letter in a new outer envelope; that is a router. The van itself, which converts letters into something that travels on a public road, is the modem.

The analogy stops working in one important way: real devices handle millions of messages per second and make these decisions in hardware, and a single physical box often plays several of these roles at once. Keep the *roles* separate in your head even when the boxes are combined.

```mermaid title="Devices between a laptop and a server on the Internet"
flowchart LR
  L["Laptop NIC"] -- "radio (Wi-Fi)" --> AP["Access point"]
  PC["Desktop NIC"] -- "copper (Cat6)" --> SW["Switch"]
  AP --> SW
  SW --> R["Router / NAT gateway"]
  R --> M["Modem or ONT"]
  M -- "fibre / coax / DSL" --> ISP["ISP network"]
  ISP --> S["Server NIC"]
```

## Network Interface Card & MAC Address {#c4-nic}

A **Network Interface Card (NIC)** is the hardware that connects a computer to a network. It may be a plug-in card, a chip soldered onto the motherboard, a Wi-Fi module in a laptop, or a virtual device that a hypervisor presents to a virtual machine. Whatever its form, its job is the same: take frames that the operating system wants to send and turn them into signals on the medium, and do the reverse for incoming signals.

### What the NIC actually does

The work splits into two halves. The **PHY** (physical layer chip) deals with signals: voltage levels on copper, light pulses on fibre or radio waves in the air. The **MAC** (Media Access Control) part deals with frames: it adds the destination and source addresses, computes the checksum at the end of each frame, checks the checksum of incoming frames and throws away damaged ones, and decides *when* it is allowed to transmit.

The NIC also filters. On a shared medium a card sees frames meant for other machines; it passes up to the operating system only frames addressed to itself, to the broadcast address, or to multicast groups the OS has joined. Putting a card into **promiscuous mode** disables that filter, which is how packet capture tools such as Wireshark see everything on a link (see [[c4-tcpdump-wireshark]]).

Modern server NICs do much more than move bits. They **offload** work from the CPU: computing TCP and IP checksums, splitting one large send buffer into many MTU-sized segments (TCP Segmentation Offload) and spreading incoming packets across CPU cores (Receive Side Scaling). The NIC writes received frames straight into memory through **Direct Memory Access (DMA)** and raises an interrupt, so the CPU does not copy every byte. When a Java service handles tens of thousands of requests per second, these features are part of why the kernel keeps up.

### The MAC address

Every Ethernet or Wi-Fi interface has a **MAC address**: a 48-bit identifier written as six bytes in hexadecimal, such as `3c:22:fb:12:ab:9e`. It identifies the interface on the *local* link only. Routers do not forward based on it, and it does not leave your network: when a packet crosses a router, the MAC addresses in the frame are replaced. Your public identity on the Internet is your IP address, not your MAC.

The six bytes have structure:

| Part | Bits | Meaning |
|---|---|---|
| **OUI** (Organisationally Unique Identifier) | first 24 | Assigned by the IEEE to a manufacturer |
| Device-specific part | last 24 | Chosen by that manufacturer, unique per interface |
| I/G bit | lowest bit of byte 0 | `0` = individual (unicast), `1` = group (multicast/broadcast) |
| U/L bit | second-lowest bit of byte 0 | `0` = universally administered (burned in), `1` = locally administered |

The program below decodes those bits. It is a direct translation of the table, which is how drivers and switches interpret an address.

```java title="MacInfo.java"
public class MacInfo {
    static void describe(String mac) {
        String[] parts = mac.split(":");
        int first = Integer.parseInt(parts[0], 16);
        boolean multicast = (first & 0b01) != 0;   // I/G bit
        boolean local = (first & 0b10) != 0;       // U/L bit
        boolean broadcast = mac.equalsIgnoreCase("ff:ff:ff:ff:ff:ff");
        String oui = parts[0] + ":" + parts[1] + ":" + parts[2];
        System.out.printf("%s  OUI=%s  %s  %s%n", mac, oui,
            broadcast ? "broadcast" : multicast ? "multicast" : "unicast",
            local ? "locally administered" : "globally unique");
    }
    public static void main(String[] args) {
        describe("3c:22:fb:12:ab:9e");
        describe("01:00:5e:00:00:fb");
        describe("ff:ff:ff:ff:ff:ff");
        describe("da:a1:19:5b:20:07");
    }
}
```

```output
3c:22:fb:12:ab:9e  OUI=3c:22:fb  unicast  globally unique
01:00:5e:00:00:fb  OUI=01:00:5e  multicast  globally unique
ff:ff:ff:ff:ff:ff  OUI=ff:ff:ff  broadcast  locally administered
da:a1:19:5b:20:07  OUI=da:a1:19  unicast  locally administered
```

The first address is an ordinary burned-in address. The second begins with `01:00:5e`, the prefix reserved for IPv4 multicast, so its I/G bit is set. The broadcast address has every bit set, so the U/L bit reads as "local" too — that bit is meaningless for broadcast, which is why the check for broadcast comes first. The last address has the U/L bit set: `da` is `1101 1010` in binary. This is what a **randomised MAC** looks like. Since iOS 14, Android 10 and Windows 10, phones and laptops by default present a random, locally administered MAC to each Wi-Fi network so that shops and airports cannot track a device across visits.

> [!MISTAKE] "The MAC address is permanent, so it is a good device identifier"
> The burned-in address can be overridden in software on every common OS, randomised addresses change per network, and virtual machines and containers get generated addresses. Never use a MAC address for authentication or licensing. MAC filtering on a Wi-Fi network stops casual users only; see [[c4-mac-filtering]].

The NIC uses the MAC address to decide which frames to accept; the operating system uses ARP (IPv4) or Neighbour Discovery (IPv6) to find out which MAC address belongs to a given IP on the same link ([[c4-arp-ndp]]). How MAC addresses interact with switching and broadcast domains is covered in [[c4-mac-addressing]].

In Java you can list interfaces and their hardware addresses with `java.net.NetworkInterface.getNetworkInterfaces()` and `getHardwareAddress()`. The result depends entirely on the machine (loopback returns `null`, virtual interfaces show generated addresses), so treat it as a diagnostic tool rather than a stable identifier.

## Hub vs Switch vs Router {#c4-hub-switch-router}

Hubs, switches and routers all have several ports and all move traffic between them. The difference is **how much they understand about the traffic**, and that is exactly the difference between Layer 1, Layer 2 and Layer 3.

### Hub: a Layer 1 repeater

A **hub** understands nothing. It is an electrical repeater with many ports: whatever signal arrives on one port is regenerated and sent out of every other port. It does not know what a frame or an address is.

Two consequences follow. First, every machine sees every other machine's traffic. Second, if two machines transmit at the same moment, their signals collide and both frames are destroyed. All ports of a hub therefore form one **collision domain** — a set of devices where only one can successfully transmit at a time. Classic Ethernet coped with this using **CSMA/CD** (Carrier Sense Multiple Access with Collision Detection): listen before sending, detect a collision while sending, stop, wait a random time and retry. With ten busy machines on a 100 Mbit/s hub, they share 100 Mbit/s between them, and collisions waste some of that.

Hubs are obsolete. You will meet them in exam questions and old diagrams, and their behaviour explains why switches were such an improvement.

### Switch: a Layer 2 forwarder

A **switch** reads the destination MAC address of each frame and sends the frame only out of the port where that address lives. It learns where addresses live by watching the *source* address of frames that arrive on each port and storing it in a **MAC address table**. If it has not yet learned the destination, it floods the frame to all other ports, exactly once, and learns from the reply. The full learning algorithm, aging and loop prevention are in [[c4-layer2-switching]].

Because each port is a separate link, two pairs of machines can talk at full speed simultaneously, and with full-duplex links (see [[c4-transmission-modes]]) there are no collisions at all. Each switch port is its own collision domain. However, a switch still floods **broadcast** frames (destination `ff:ff:ff:ff:ff:ff`) to every port, so all ports of a switch — and of switches connected to it — form one **broadcast domain**. VLANs ([[c4-vlan]]) split one physical switch into several broadcast domains.

### Router: a Layer 3 forwarder

A **router** connects *different networks*. It strips off the incoming Ethernet frame, reads the destination **IP address** in the packet inside, looks it up in its **routing table** to find the next hop, decrements the packet's Time To Live (TTL), and puts the packet into a brand-new frame with new source and destination MAC addresses for the next link. That rewrite is why MAC addresses are local: they last for one hop.

Routers do not forward broadcasts, so each router interface ends a broadcast domain. That is the key property that lets the Internet scale: a broadcast ARP request in your office never reaches anyone else's office. Routing tables, static routes and protocols such as OSPF and BGP are covered in [[c4-routing-nat]].

### Side by side

| | Hub | Switch | Router |
|---|---|---|---|
| Layer | 1 (physical) | 2 (data link) | 3 (network) |
| Looks at | Nothing (signals) | Destination MAC | Destination IP |
| Table | None | MAC table (learned) | Routing table (configured or learned by protocols) |
| Collision domains | One for all ports | One per port | One per port |
| Broadcast domains | One | One (per VLAN) | One per interface |
| Changes the frame? | No | No | Yes: new MACs, TTL decremented |

A frame from host A to host B on the same switch never touches a router. A packet from A to a server on the Internet goes to the switch, then to the router (A's **default gateway**, see [[c4-default-gateway]]), and onwards. A host decides which case applies by comparing the destination IP with its own subnet mask ([[c4-subnetting]]).

> [!NOTE] Layer 3 switches
> Data-centre and campus "Layer 3 switches" route between VLANs in hardware at switch speed. They blur the boundary between the two device types, but the roles are still separate: switching uses MAC addresses within a broadcast domain, routing uses IP addresses between them.

> [!INTERVIEW] "What happens at each device when I ping a server in another subnet?"
> The host sees the destination is off-subnet, ARPs for its gateway's MAC, and sends a frame addressed to the gateway's MAC but containing the server's IP. The switch forwards it by MAC. The router removes the frame, decrements TTL, looks up the route, and re-frames the packet for the next link. The IP addresses stay the same end to end (ignoring NAT); the MAC addresses change on every hop.

## Modem, Gateway & Wireless Access Point {#c4-modem-access-point}

The box your Internet provider gives you is usually called a "router", but it combines up to five separate devices. Knowing which one is misbehaving is the first step in fixing a home or small-office network.

### Modem

A **modem** (modulator–demodulator) converts digital data into a signal suited to the provider's line and back. The name comes from dial-up modems that turned bits into audible tones on a telephone line. Today's equivalents are:

- **DSL modems**, which use high-frequency signals on telephone copper.
- **Cable modems**, which use the DOCSIS standard over the coaxial cable used for television.
- **ONTs** (Optical Network Terminals), which terminate a fibre-to-the-home line. Strictly an ONT converts light to Ethernet rather than modulating a carrier in the classic sense, but it fills the same role.
- **Cellular modems** (4G/5G), which use radio.

A modem bridges the provider's medium to Ethernet. It does not route between your devices, and on its own it gives you one connection to the provider.

### Gateway

A **gateway** is the device a host sends traffic to when the destination is outside its own network. In TCP/IP terms the "default gateway" is simply the router address configured on each host (`192.168.1.1` on many home networks). The home box acts as that router and adds services around it:

- **NAT** (Network Address Translation), so that many private addresses share one public IP ([[c4-nat-pat]]).
- **DHCP** server, which hands out IP addresses, the subnet mask, the gateway address and DNS servers to devices as they join ([[c4-dhcp]]).
- A **DNS forwarder**, which relays name lookups to the provider's resolvers.
- A basic **firewall**, which by default drops unsolicited inbound connections ([[c4-firewalls]]).

The word "gateway" is also used more loosely for any device that joins two different kinds of network, such as an API gateway ([[c4-api-gateway]]) or a cloud Internet gateway ([[c4-internet-nat-gateway]]). The idea is the same: it is the exit point from one network into another.

### Wireless access point

A **wireless access point (AP)** connects Wi-Fi devices to a wired network. It is a Layer 2 bridge: it receives 802.11 frames over radio, converts them to Ethernet frames, and forwards them to the wired side, and the reverse. Wireless clients therefore end up in the same subnet and broadcast domain as wired ones, and get their addresses from the same DHCP server. An AP does not route and does not do NAT. Offices deploy many APs, all cabled to switches and often managed by a central **wireless controller**; Wi-Fi itself is covered in [[c4-wireless-networks]].

### The all-in-one box

```mermaid title="Roles inside a typical home router"
flowchart LR
  subgraph Box["One plastic box"]
    MOD["Modem / ONT"] --- RT["Router + NAT + DHCP + firewall"]
    RT --- SW["4-port switch"]
    RT --- AP["Wi-Fi access point"]
  end
  ISP["Provider line"] --- MOD
  SW --- PC["Wired PC"]
  AP -. radio .- PH["Phone"]
```

When the Internet "is down", you can test each role: if your laptop has no IP address, DHCP (router role) or Wi-Fi association (AP role) failed; if you have an address and can ping `192.168.1.1` but nothing beyond it, the problem is upstream of the router — the modem or the provider. [[c4-network-troubleshooting]] builds this into a method.

> [!MISTAKE] Running two routers in a row by accident
> Plugging a second consumer router behind the provider's box gives you two layers of NAT and two DHCP servers. Devices on the inner network cannot easily be reached from the outer one, and port forwarding must be configured twice. If you only want more Wi-Fi coverage, put the second box in **access point (bridge) mode**, which disables its routing, NAT and DHCP.

## Physical Layer & Signaling {#c4-physical-layer}

The **physical layer** (Layer 1) is responsible for moving raw bits across a medium. It does not know about frames or addresses; it decides what a `1` and a `0` look like as voltage, light or radio waves, how fast they are sent, and which connector and cable carry them.

### From bits to signals

A sender must represent bits with some physical change that the receiver can measure. The simplest scheme, **NRZ** (Non-Return-to-Zero), uses one voltage for `1` and another for `0`. Its weakness is that a long run of identical bits produces a flat signal, and the receiver's clock can drift until it miscounts how many bits went by. Real line codes therefore guarantee enough transitions for the receiver to recover the sender's clock:

| Line code | Used by | Idea |
|---|---|---|
| Manchester | 10BASE-T (10 Mbit/s Ethernet) | Every bit has a transition in its middle; self-clocking but uses twice the signal rate |
| 4B/5B + MLT-3 | 100BASE-TX (Fast Ethernet) | Each 4 data bits sent as a 5-bit code with enough transitions |
| 8b/10b | Gigabit Ethernet over fibre (1000BASE-X), older PCIe | 8 data bits as 10 code bits; 20% overhead |
| 64b/66b | 10 Gbit/s and faster Ethernet | 64 data bits plus a 2-bit header; about 3% overhead |
| PAM4 | 50/100/400G links | Four voltage levels, so each symbol carries 2 bits |

Radio and DSL links use **modulation** instead: they vary a carrier wave's amplitude, frequency or phase. **QAM** (Quadrature Amplitude Modulation) combines amplitude and phase so that each symbol carries many bits — 1024-QAM in Wi-Fi 6 carries 10 bits per symbol — at the cost of needing a very clean signal.

### Baud rate, bit rate and bandwidth

The **baud rate** (symbol rate) is how many signal changes per second the line makes. The **bit rate** is how many bits per second are delivered. They are equal only if each symbol carries one bit. With PAM4, 2 bits per symbol, 26.5625 gigabaud carries 53.125 Gbit/s of raw bits. Line-code overhead then reduces the useful rate further.

In physical-layer language, **bandwidth** means the range of frequencies a channel can carry, measured in hertz. Two classic results relate it to data rate. The **Nyquist** limit says a noiseless channel of bandwidth B hertz can carry at most 2B symbols per second. **Shannon's theorem** gives the maximum error-free bit rate of a noisy channel:

C = B × log2(1 + S/N)

where S/N is the signal-to-noise power ratio. A 20 MHz Wi-Fi channel with an S/N of 1000 (30 dB) has C = 20,000,000 × log2(1001) ≈ 20,000,000 × 9.97 ≈ 199 Mbit/s. No modulation scheme can beat that, which is why wider channels and better signal quality are the two levers wireless standards keep pulling. In everyday backend speech, "bandwidth" means data rate instead; [[c4-bandwidth-throughput-latency]] untangles the two uses.

### Impairments

Every medium degrades signals. **Attenuation** is loss of strength with distance, which is why Ethernet over twisted pair is limited to 100 metres per segment. **Noise** comes from other electrical equipment, other radios and heat. **Crosstalk** is a signal leaking between adjacent wire pairs. **Dispersion** smears pulses in fibre over long distances. When impairments win, bits flip; the physical layer does not fix that. The data link layer detects damaged frames with a CRC ([[c4-error-detection]]), and faster Ethernet standards add forward error correction at the physical layer to repair some errors before the CRC is checked.

## Copper, Fiber & Radio Media {#c4-transmission-media}

**Transmission media** are the physical paths signals travel on. They are either **guided** — the signal follows a cable — or **unguided**, travelling through the air. The choice decides how fast and how far you can send, and what it costs.

### Twisted-pair copper

The familiar Ethernet cable contains four pairs of copper wires, each pair twisted together. Twisting makes interference affect both wires of a pair equally, and the receiver measures the *difference* between them, so the interference cancels out. Cable **categories** specify how high a frequency the cable supports:

| Category | Typical use | Distance |
|---|---|---|
| Cat5e | 1 Gbit/s (1000BASE-T) | 100 m |
| Cat6 | 1 Gbit/s; 10 Gbit/s | 100 m; about 55 m at 10G |
| Cat6a | 10 Gbit/s (10GBASE-T) | 100 m |
| Cat8 | 25/40 Gbit/s inside data-centre racks | 30 m |

Copper is cheap, easy to terminate with RJ45 plugs, and can carry power to phones, cameras and access points (Power over Ethernet). Its limits are distance and susceptibility to electrical noise. **Coaxial cable** — a central conductor inside a shield — carries cable TV and cable Internet and is still used over the "last mile" by cable providers.

### Optical fibre

**Fibre** carries pulses of light through a glass core. Light stays in the core because of total internal reflection at the boundary with the surrounding cladding. Fibre is immune to electrical interference, does not leak signals (hard to tap without detection), and carries far higher rates over far longer distances than copper.

There are two main kinds. **Multimode fibre** has a wider core (50 or 62.5 micrometres); light takes many paths, which spreads pulses out, so it is used for short runs — typically up to a few hundred metres inside a building or data centre — with cheaper 850 nm transmitters. **Single-mode fibre** has a core of about 9 micrometres, so light travels essentially one path; with lasers at 1310 or 1550 nm it reaches tens of kilometres per span and, with amplifiers, crosses oceans. Undersea cables carrying most intercontinental Internet traffic are single-mode fibre.

The costs are more expensive optics, careful handling (fibre breaks if bent too tightly) and the fact that it cannot deliver power.

### Radio

**Radio** sends signals through the air: Wi-Fi, Bluetooth, cellular networks, microwave links between towers and satellite links. Its advantage is mobility and no cabling. Its costs are a shared medium (everyone nearby competes for the same frequencies), interference, signal loss through walls, and weaker security by default since anyone in range can receive. Higher frequencies carry more data but travel less far and penetrate walls worse, which is why 5 GHz and 6 GHz Wi-Fi have shorter range than 2.4 GHz. These trade-offs are developed in [[c4-wireless-networks]].

### Choosing a medium

| Need | Usual choice | Why |
|---|---|---|
| Desk to wall socket, office floor | Cat6/Cat6a copper | Cheap, PoE, 100 m is enough |
| Server to top-of-rack switch | Copper DAC cable or short multimode fibre | Very short; DAC is cheapest |
| Between buildings on a campus | Single-mode fibre | Distance, immunity to lightning-induced currents |
| Between cities, continents | Single-mode fibre | Only practical option at that capacity |
| Phones, laptops, sensors | Radio | Mobility |

For backend engineers the practical point is **latency**: light in fibre travels at about two thirds of its speed in vacuum, roughly 200 km per millisecond, so a round trip between London and New York (about 5,600 km each way in a straight line, more along real cables) cannot be faster than about 56 ms. No amount of optimisation in your code changes that; [[c4-latency-budget-rtt]] uses this to reason about multi-region designs.

## Simplex, Half-Duplex & Full-Duplex {#c4-transmission-modes}

A **transmission mode** describes which directions data can flow on a link and whether both directions can be used at the same time.

**Simplex** links carry data in one direction only. A broadcast TV transmitter sends to receivers that never reply; a sensor that only reports readings over a one-way link is simplex. Simplex is rare in data networks because almost every protocol needs acknowledgements.

**Half-duplex** links carry data in both directions, but only one direction at a time. A walkie-talkie is the standard example: you press to talk, and while you talk you cannot hear. Network examples are Ethernet through a hub (one collision domain, governed by CSMA/CD) and **Wi-Fi**: a radio cannot normally receive on a channel while transmitting on it, and all devices on a channel take turns. That is one reason Wi-Fi throughput is well below the advertised link rate.

**Full-duplex** links carry data in both directions simultaneously. A telephone call is full-duplex. Switched Ethernet is full-duplex: on 100BASE-TX one wire pair carries each direction, while 1000BASE-T uses all four pairs in both directions at once and uses echo cancellation to separate its own transmission from the incoming signal. Fibre links use one fibre per direction (or two wavelengths on one fibre). A 1 Gbit/s full-duplex link can carry 1 Gbit/s each way at the same time, and there are no collisions, so CSMA/CD is switched off.

| Mode | Directions | At the same time? | Example |
|---|---|---|---|
| Simplex | One | — | Broadcast radio, one-way telemetry |
| Half-duplex | Both | No | Hub-based Ethernet, Wi-Fi, walkie-talkie |
| Full-duplex | Both | Yes | Switched Ethernet, fibre, phone call |

> [!WARNING] Duplex mismatch
> If one end of an Ethernet link is set to full-duplex manually and the other auto-negotiates and falls back to half-duplex, the link still comes up. The half-duplex end sees the full-duplex end's transmissions as collisions and keeps backing off, giving very slow transfers, late collisions and CRC errors that get worse under load. Leave auto-negotiation on at both ends, or fix both ends to the same setting.

Do not confuse the link's duplex mode with a protocol's. TCP is a full-duplex *protocol* — each side can send at any time — even when it runs over a half-duplex Wi-Fi link; the radio interleaves the two directions underneath.

## In real systems

In a data centre, each rack usually has a **top-of-rack switch** connected to servers by copper or short fibre, and to **spine** switches by fibre; routing between racks happens in Layer 3 switches. Cloud providers hide this behind virtual NICs (an AWS ENI, for instance, has its own MAC and IP addresses), virtual switches inside the hypervisor, and virtual routers that implement your VPC route tables ([[c4-cloud-networking]]). Kubernetes adds another layer of virtual interfaces and bridges on each node ([[c4-container-networking]]). The physical concepts still apply: a virtual NIC has a MAC address, a VPC subnet is a broadcast domain the provider emulates, and the "Internet gateway" is a router.

Operationally, interface counters are where physical problems show up first. `ip -s link` on Linux and switch port statistics report CRC errors, drops and duplex settings. A link with rising CRC errors usually has a damaged cable or a dirty fibre connector, and the symptom higher up is TCP retransmissions and latency spikes ([[c4-packet-loss-retransmission]]).

## Trade-offs and alternatives

Switches beat hubs in every respect and have replaced them. Routers are slower per packet than switches historically because they do more work per packet, which is why networks are built as large switched Layer 2 segments joined by routers, not as many tiny routed segments. Yet large Layer 2 domains have costs of their own — broadcast traffic grows with the number of hosts and loops can take the whole segment down — so modern data centres keep Layer 2 domains small and route everywhere else.

Copper versus fibre is a distance, cost and power trade-off; radio versus cable is mobility versus reliability. All-in-one home routers are convenient but make fault-finding harder and offer limited coverage; separating the modem, router and access points gives control at the price of more boxes.

## Common mistakes

- **Treating "router" as one thing.** The home box is modem, router, switch and AP. Diagnose by role.
- **Thinking MAC addresses travel end to end.** They are rewritten at every router hop; only IP addresses (before NAT) survive the journey.
- **Expecting Wi-Fi to deliver its headline rate.** Half-duplex sharing, protocol overhead and signal quality usually cut real throughput to less than half.
- **Confusing bandwidth meanings.** Physical-layer bandwidth is in hertz; data rate is in bits per second. Shannon's theorem links them.
- **Ignoring physics in latency budgets.** Light in fibre needs about 1 ms per 200 km each way.

## Interview perspective

Interviewers use these topics as warm-ups or as part of "what happens when you type a URL" ([[c4-url-request-lifecycle]]). Common questions: *What is the difference between a hub, a switch and a router?* (Answer by layer, address used, and collision/broadcast domains.) *Why do MAC addresses change hop by hop but IP addresses do not?* (Each link is a separate Layer 2 network; the router re-frames.) *What is a default gateway?* (The router a host uses for off-subnet destinations.) *Why is Wi-Fi slower than its rated speed?* (Shared half-duplex medium, overhead, interference.) A strong answer always says *which layer* a device works at and *what information it uses* to decide.

## Practice

1. Draw your home network and label each role (modem, router/NAT, DHCP, switch, AP) even if one box performs several.
2. Run `ip link` (Linux) or `ifconfig` (macOS) and find each interface's MAC address. Decide for each whether it is globally unique or locally administered by checking the second-lowest bit of the first byte.
3. Ten hosts connect to a hub, which connects to one port of a switch, alongside five hosts on other switch ports. How many collision domains and broadcast domains are there?
4. Estimate the minimum round-trip time over fibre between two data centres 1,500 km apart.

```quiz
Q: A switch receives a frame whose destination MAC it has never seen. What does it do?
- [ ] Drops the frame, because it cannot know where to send it
- [x] Floods the frame out of every port except the one it arrived on
- [ ] Sends it to the default gateway
- [ ] Sends an ARP request to find the destination
> A switch floods unknown unicast frames and learns the destination's port from the reply. It never drops a frame just because the address is unknown. The default gateway is an IP concept used by hosts, not by switches, and ARP is performed by hosts to map IP addresses to MACs.
```

```quiz
Q: Why does a router end a broadcast domain while a switch does not?
- [ ] Routers are faster, so they can afford to drop broadcasts
- [ ] Switches cannot read MAC addresses
- [x] A router forwards by IP route and does not forward Layer 2 broadcast frames between interfaces
- [ ] Broadcasts are encrypted and only switches have the key
> A switch's job is to deliver frames within one Layer 2 network, so it floods broadcasts to every port. A router connects separate networks and only forwards packets that match a route, so a frame addressed to `ff:ff:ff:ff:ff:ff` stops at its interface. Speed has nothing to do with it, and switches certainly read MAC addresses.
```

```quiz
Q: A link sends 25 million symbols per second using PAM4 (four levels). What is its raw bit rate?
- [ ] 25 Mbit/s
- [x] 50 Mbit/s
- [ ] 100 Mbit/s
- [ ] 12.5 Mbit/s
> Four levels encode log2(4) = 2 bits per symbol, so the bit rate is twice the baud rate. Equating baud and bit rate (25 Mbit/s) is only correct for two-level signalling; 100 Mbit/s would need 16 levels.
```

## Quick revision {#quick-revision}

- **NIC**: hardware (or virtual device) that turns frames into signals; has a PHY (signals) and a MAC part (frames, CRC, filtering); offloads checksums and segmentation.
- **MAC address**: 48 bits; first 24 bits = OUI; lowest bit of byte 0 = multicast; second-lowest = locally administered (randomised MACs set it). Local to one link; rewritten at each router.
- **Hub** (L1): repeats signals to all ports; one collision domain; half-duplex; obsolete.
- **Switch** (L2): forwards by destination MAC using a learned MAC table; floods unknown and broadcast; one collision domain per port; one broadcast domain per VLAN.
- **Router** (L3): forwards by destination IP using a routing table; decrements TTL; re-frames with new MACs; ends broadcast domains.
- **Home router** = modem/ONT + router/NAT + DHCP + DNS forwarder + firewall + switch + AP.
- **AP**: Layer 2 bridge between Wi-Fi and Ethernet; no routing or NAT.
- **Physical layer**: line codes (Manchester, 4B/5B, 8b/10b, 64b/66b, PAM4) and modulation (QAM); baud × bits per symbol = bit rate; Shannon C = B log2(1 + S/N).
- **Media**: Cat5e 1G/100 m, Cat6a 10G/100 m; multimode fibre short, single-mode long; radio = mobile but shared and noisy. Fibre ≈ 200 km/ms.
- **Modes**: simplex (one way), half-duplex (both ways, taking turns — hubs, Wi-Fi), full-duplex (both at once — switched Ethernet). Duplex mismatch causes slow links and CRC errors.

## Key takeaways {#key-takeaways}

- Each device is defined by the layer it understands: hubs see signals, switches see MAC addresses, routers see IP addresses.
- MAC addresses identify an interface on one link; IP addresses identify a destination across networks. Routers swap the first and keep the second.
- Switches split collision domains; routers (and VLANs) split broadcast domains.
- A home "router" is several devices in one case; troubleshoot each role separately.
- The physical layer is bounded by physics: Shannon limits data rate for a given bandwidth and noise, and the speed of light limits latency.
- Wi-Fi and hubs are half-duplex shared media; switched Ethernet and fibre are full-duplex, which is why wired links deliver close to their rated speed.
