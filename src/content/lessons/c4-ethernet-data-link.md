---
summary: The data link layer turns a raw stream of bits into frames that can be addressed, checked for damage and delivered across one network segment. You will learn the Ethernet frame and MTU, MAC addressing and broadcast domains, how switches learn, how VLANs split a network, and how framing, CRC and flow control keep a single link reliable.
difficulty: intermediate
minutes: 60
objectives:
  - Draw an Ethernet II frame field by field and explain where the 1500-byte MTU comes from
  - Trace how a learning switch builds its MAC table and decides to forward, flood or filter
  - Explain broadcast domains and how 802.1Q VLAN tags split one switch into several
  - Implement byte stuffing and explain how framing lets a receiver find frame boundaries
  - Explain what a CRC detects, what it does not, and why Ethernet drops bad frames instead of retransmitting
  - Compare stop-and-wait, Go-Back-N and Selective Repeat, and calculate link utilisation
---

## Introduction

The physical layer moves bits, but bits alone are useless to a computer. A receiver looking at a stream of ones and zeros needs answers to four questions: *where does a message start and end? who is it for? did it arrive undamaged? and is the sender going too fast for me?* The **data link layer** (Layer 2) answers them for a single link or a single local network. Its unit of data is the **frame**.

**Ethernet** (IEEE 802.3) is the data link technology of almost every wired network — offices, data centres and the virtual networks inside clouds. When a Java service on one server talks to a database on the next rack, each IP packet travels inside an Ethernet frame. When you tune the MTU of a Kubernetes overlay network, investigate a broadcast storm, or wonder why an AWS VPC has jumbo frames, you are working at this layer.

This lesson builds the layer from its parts: the frame format, addressing and broadcast domains, how switches forward frames, VLANs, the general problem of framing, error detection with CRC, and flow control with retransmission schemes (ARQ).

## Before you start

- **Network devices** — what a NIC, a MAC address, a switch and a router are. See [[c4-network-devices]], especially [[c4-nic]] and [[c4-hub-switch-router]].
- **Layered models** — the data link layer sits between physical (Layer 1) and network (Layer 3). See [[c4-osi-model]].
- **Encapsulation** — each layer wraps the one above in its own header. See [[c4-encapsulation]].
- **Binary and hexadecimal** — reading `0x0800` and bitwise XOR.

## The intuition

Think of shipping goods by rail. The goods (an IP packet) go into a **standard container** (the frame) with a destination label on the front (destination MAC), a sender label (source MAC), a note saying what is inside (EtherType), and a tamper seal at the back (CRC). Containers have a maximum size (the MTU) so that every crane and wagon can handle them. A yard worker (the switch) reads only the front label and sends the container down the right track. If the seal is broken on arrival, the container is discarded and the shipper higher up — TCP — notices something is missing and sends it again.

The analogy is good for one hop. A container is unpacked at each router and the goods repacked into a fresh container for the next network; Layer 2 never sees beyond its own link.

## Ethernet Frame & MTU {#c4-ethernet-frame}

An **Ethernet frame** is the unit Ethernet sends: a header with addresses and a type, a payload carrying the packet from the layer above, and a trailer with a checksum. Nearly all traffic today uses the **Ethernet II** format.

### Field by field

| Field | Size (bytes) | Purpose |
|---|---|---|
| Preamble | 7 | Alternating `10101010` bits so the receiver can lock on to the clock |
| Start Frame Delimiter (SFD) | 1 | `10101011`: "the frame starts after this byte" |
| Destination MAC | 6 | Who should receive it (unicast, multicast or broadcast) |
| Source MAC | 6 | Which interface sent it |
| 802.1Q tag (optional) | 4 | VLAN id and priority; see [[c4-vlan]] |
| EtherType | 2 | What protocol the payload carries |
| Payload | 46–1500 | The IP packet, ARP message, etc. |
| Frame Check Sequence (FCS) | 4 | CRC-32 over addresses, type and payload; see [[c4-error-detection]] |

After each frame, the sender must stay silent for an **interframe gap** of 12 byte-times. The preamble, SFD and gap are physical-layer details: capture tools such as Wireshark do not show them, and usually do not show the FCS either because the NIC checks and strips it.

The **EtherType** tells the receiver which software to hand the payload to. Common values are `0x0800` (IPv4), `0x86DD` (IPv6), `0x0806` (ARP) and `0x8100` (an 802.1Q VLAN tag follows). The older IEEE 802.3 format put a *length* in the same two bytes. The two are distinguished by value: anything 1536 (`0x0600`) or above is an EtherType, anything 1500 or below is a length.

### Minimum and maximum size

Without the preamble and SFD, a frame is at least **64 bytes** and, untagged, at most **1518 bytes** (1522 with a VLAN tag). The minimum comes from classic shared Ethernet: a sender had to still be transmitting when news of a collision at the far end of a 10 Mbit/s segment arrived back, which set a minimum transmission time of 512 bit-times. If the payload is shorter than 46 bytes, the sender pads it. A 28-byte ARP message therefore travels in a frame padded to the minimum.

The maximum payload of 1500 bytes is the **MTU** (Maximum Transmission Unit) of standard Ethernet. Note what is counted: the MTU is the size of the Layer 3 packet the frame can carry, *not* the frame size. An IPv4 packet of 1500 bytes holds a 20-byte IP header, a 20-byte TCP header (without options) and 1460 bytes of data, which is why TCP's **MSS** (Maximum Segment Size) on Ethernet is commonly 1460 bytes.

### Overhead and efficiency

Every frame costs 38 bytes on the wire beyond its payload: 8 (preamble + SFD) + 14 (header) + 4 (FCS) + 12 (gap). For a full-size frame the fraction carrying payload is 1500 / 1538 ≈ 97.5%. For a minimum frame carrying a 46-byte payload it is 46 / 84 ≈ 55%. This is why links full of tiny packets, such as many small RPC acknowledgements, deliver far fewer useful bytes per second than the link rate.

**Jumbo frames** raise the MTU, commonly to 9000 bytes, inside data centres. Fewer, larger frames mean fewer interrupts and headers per byte. They only work if *every* device on the path supports the same size; AWS, for example, supports a 9001-byte MTU within a VPC but 1500 bytes across an Internet gateway.

> [!WARNING] MTU mismatches break things silently
> Tunnels and overlays (VPNs, VXLAN in Kubernetes, IPsec) add their own headers inside the 1500-byte limit. If the inner MTU is not reduced to fit, large packets are dropped or fragmented while small ones work. The classic symptom: SSH logs in, but the first big file or HTTPS response hangs. Path MTU discovery and MSS clamping, which handle this, are covered in [[c4-mtu-mss-pmtud]].

## MAC Addressing & Broadcast Domains {#c4-mac-addressing}

**MAC addressing** is how frames on a local network say who they are for. Every interface has a 48-bit MAC address (structure decoded in [[c4-nic]]), and every frame carries a destination and a source MAC. There are three kinds of destination.

A **unicast** address names one interface. The NIC with that address accepts the frame; others ignore it. A **broadcast** address, `ff:ff:ff:ff:ff:ff`, means "every interface on this network". A **multicast** address — any address with the lowest bit of the first byte set — names a group; interfaces accept it only if their OS has joined the group. IPv4 multicast maps to MACs beginning `01:00:5e`, and IPv6 multicast to MACs beginning `33:33`.

### Why broadcasts exist

A host that knows only an IP address must still find the MAC address to put in the frame. IPv4 solves this with **ARP**: the host broadcasts "who has 192.168.1.1? tell 192.168.1.20", and the owner replies with a unicast frame containing its MAC ([[c4-arp-ndp]]). DHCP uses broadcast for a similar reason: a new host has no IP address yet and does not know where the server is ([[c4-dhcp]]). IPv6 replaces broadcast with targeted multicast, which reaches fewer hosts.

### Broadcast domains

A **broadcast domain** is the set of interfaces that receive a broadcast frame sent by any one of them. Switches and access points forward broadcasts to every port, so everything connected through them is in one domain. Routers do not forward broadcasts, so each router interface is the edge of one. In IP terms, one broadcast domain normally corresponds to one subnet ([[c4-subnetting]]).

Size matters. Every host in a domain must receive and process every broadcast, so a domain with thousands of hosts spends noticeable bandwidth and CPU on ARP and other chatter, and a single misbehaving host or loop affects all of them. That is why networks are split into smaller domains with routers or, more flexibly, with VLANs.

```mermaid title="Two broadcast domains joined by a router"
flowchart LR
  subgraph D1["Broadcast domain 1: 10.0.1.0/24"]
    A["Host A"] --- S1["Switch 1"]
    B["Host B"] --- S1
  end
  subgraph D2["Broadcast domain 2: 10.0.2.0/24"]
    C["Host C"] --- S2["Switch 2"]
  end
  S1 --- R["Router"]
  R --- S2
```

An ARP broadcast from A reaches B and the router's left interface, but never C. To reach C, A sends its frame to the router's MAC, and the router builds a new frame on the right-hand network.

> [!MISTAKE] "Broadcast" at Layer 2 versus Layer 3
> A frame to `ff:ff:ff:ff:ff:ff` is a Layer 2 broadcast. An IP packet to a subnet's broadcast address (for example `10.0.1.255`) is a Layer 3 broadcast, which travels inside a Layer 2 broadcast frame. Neither crosses a router by default.

## Layer-2 Switching & MAC Tables {#c4-layer2-switching}

**Layer-2 switching** is how an Ethernet switch decides where each frame goes. The switch keeps a **MAC address table** (often called the CAM table, after the content-addressable memory that stores it) mapping MAC addresses to ports. Nobody configures it; the switch learns it from traffic.

### The algorithm

For every incoming frame, a switch does two things:

1. **Learn.** Record "the source MAC lives behind the port this frame came in on", or refresh the existing entry's timer.
2. **Forward.** Look up the destination MAC:
   - Broadcast, or a destination not yet in the table: **flood** the frame out of every port except the incoming one.
   - Destination is on a different port: **forward** out of that one port only.
   - Destination is on the same port it came from: **filter** (drop), because the frame has already reached that segment.

Entries age out after a period of silence (300 seconds by default on many switches), so a machine moved to another port is relearned. The simulation below implements exactly these rules.

```java title="LearningSwitch.java"
import java.util.*;

public class LearningSwitch {
    private final Map<String, Integer> macTable = new HashMap<>();
    private final int ports;

    LearningSwitch(int ports) { this.ports = ports; }

    void receive(int inPort, String src, String dst) {
        macTable.put(src, inPort);                       // learn: src lives behind inPort
        Integer out = macTable.get(dst);
        String action;
        if (dst.equals("FF")) {
            action = "broadcast -> flood to " + others(inPort);
        } else if (out == null) {
            action = "unknown dst -> flood to " + others(inPort);
        } else if (out == inPort) {
            action = "dst on same port -> filter (drop)";
        } else {
            action = "forward to port " + out;
        }
        System.out.printf("port %d  %s->%s  %-36s table=%s%n",
            inPort, src, dst, action, new TreeMap<>(macTable));
    }

    private List<Integer> others(int inPort) {
        List<Integer> list = new ArrayList<>();
        for (int p = 1; p <= ports; p++) if (p != inPort) list.add(p);
        return list;
    }

    public static void main(String[] args) {
        LearningSwitch sw = new LearningSwitch(4);
        sw.receive(1, "A", "C");
        sw.receive(3, "C", "A");
        sw.receive(1, "A", "C");
        sw.receive(2, "B", "FF");
        sw.receive(4, "D", "B");
    }
}
```

```output
port 1  A->C  unknown dst -> flood to [2, 3, 4]    table={A=1}
port 3  C->A  forward to port 1                    table={A=1, C=3}
port 1  A->C  forward to port 3                    table={A=1, C=3}
port 2  B->FF  broadcast -> flood to [1, 3, 4]      table={A=1, B=2, C=3}
port 4  D->B  forward to port 2                    table={A=1, B=2, C=3, D=4}
```

Single letters stand in for MAC addresses and `FF` for the broadcast address. The first frame floods because the switch knows nothing about C, but it learns A. C's reply is forwarded only to port 1, and the switch learns C. From the third frame on, A and C talk privately. B's broadcast floods but teaches the switch where B is, so D's frame to B is forwarded directly. Learning always happens *before* the lookup, which is why a reply never floods.

### Store-and-forward and cut-through

A **store-and-forward** switch receives the whole frame, checks its CRC, and only then forwards it, so damaged frames are dropped at the first switch. A **cut-through** switch starts sending as soon as it has read the destination address, cutting latency to well under a microsecond, which matters in trading systems and some HPC clusters. The cost is that a corrupted frame is passed along and only dropped at the receiver.

### Loops and the Spanning Tree Protocol

Engineers connect switches redundantly so one failed cable does not cut a network in two. But Ethernet frames have no TTL, so a loop of switches floods a broadcast round and round forever, multiplying at each switch: a **broadcast storm** that saturates every link within seconds. MAC tables also thrash as the same source appears on different ports.

The **Spanning Tree Protocol (STP, IEEE 802.1D)** prevents this. Switches elect a root switch, compute a loop-free tree to it, and put redundant ports into a *blocking* state. If a link fails, a blocked port takes over. Classic STP took 30–50 seconds to reconverge; **Rapid STP (802.1w)** usually does it within a few seconds. Modern data centres avoid large spanning trees altogether by routing between racks.

> [!NOTE] MAC table capacity
> A switch's table holds a fixed number of entries. A **MAC flooding** attack sends frames from thousands of fake source addresses; once the table is full, the switch floods unknown destinations, and the attacker can capture other hosts' traffic. Port security (limiting MACs per port) defends against it; see [[c4-network-security]].

## VLANs & 802.1Q Tags {#c4-vlan}

A **VLAN** (Virtual LAN) splits one physical switched network into several separate broadcast domains. Hosts in VLAN 10 and VLAN 20 may plug into the same switch, but they cannot exchange frames directly; to talk, their traffic must pass through a router, where firewall rules can apply. VLANs let an office separate staff, guests, phones and servers without buying separate switches, and they are the physical ancestor of cloud subnets and network segmentation ([[c4-network-segmentation]]).

### Access and trunk ports

On a switch, each port is configured as one of two kinds. An **access port** belongs to one VLAN. The host attached to it sends ordinary untagged frames and does not know VLANs exist; the switch internally associates every frame with that port's VLAN. A **trunk port** carries many VLANs over one link, typically between switches or to a router or hypervisor. To keep VLANs apart on a trunk, each frame is **tagged** with its VLAN id.

### The 802.1Q tag

**IEEE 802.1Q** defines a 4-byte tag inserted between the source MAC and the EtherType:

| Field | Bits | Meaning |
|---|---|---|
| TPID | 16 | `0x8100`, in the position where an EtherType would be, marking "tag follows" |
| PCP | 3 | Priority Code Point, 0–7, used for Quality of Service ([[c4-qos-traffic-shaping]]) |
| DEI | 1 | Drop Eligible Indicator: may be dropped first under congestion |
| VID | 12 | VLAN id, 0–4095; 0 and 4095 are reserved, leaving 4094 usable VLANs |

The real EtherType follows the tag. Because the tag adds four bytes, the maximum tagged frame is 1522 bytes, and the switch recomputes the FCS when adding or removing a tag.

```mermaid title="A frame crossing a trunk"
sequenceDiagram
  participant A as Host A (VLAN 10)
  participant S1 as Switch 1
  participant S2 as Switch 2
  participant B as Host B (VLAN 10)
  A->>S1: untagged frame (access port)
  S1->>S2: frame with tag VID=10 (trunk)
  S2->>B: tag removed (access port)
```

Host B receives exactly what A sent; neither host ever saw the tag. A frame from a VLAN 20 host would cross the same trunk tagged `VID=20` and could only be delivered to VLAN 20 ports.

### Routing between VLANs

Since each VLAN is its own broadcast domain and normally its own IP subnet, traffic between VLANs must be routed. A **router-on-a-stick** has one trunk link and a sub-interface per VLAN; a **Layer 3 switch** routes between VLANs internally at line rate. Either way, the router is the place to enforce "guests may reach the Internet but not the servers".

A trunk's **native VLAN** carries untagged frames (VLAN 1 by default on many switches). Leaving it at the default allows a **VLAN hopping** attack using double-tagged frames, so the usual practice is to assign the native VLAN to an unused id and tag everything. The 12-bit VID limit of 4094 VLANs is one reason large cloud and multi-tenant networks use overlays such as VXLAN, which carry a 24-bit segment id.

## Framing {#c4-framing}

**Framing** is the problem of marking where each frame begins and ends in a continuous stream of bits or bytes. Without it, the receiver could not tell where the header of the next frame starts, and a single lost bit would desynchronise everything after it. Every data link protocol needs a framing method, and the difficulty is always the same: *what if the data itself contains the marker?*

### Four approaches

**Character count**: put the frame length in the header. It is simple, but if the count is corrupted the receiver loses track of every following frame, so it is not used on its own.

**Byte stuffing** (character stuffing): start and end every frame with a special **flag byte**, and if that byte appears in the data, precede it with an **escape byte**. PPP, the protocol used on serial and some DSL links, uses flag `0x7E` and escape `0x7D`; an escaped byte is sent XORed with `0x20`. The receiver reverses the process.

**Bit stuffing**: HDLC uses the flag pattern `01111110`. Whenever the sender has sent five `1` bits in a row inside the data, it inserts a `0`, so six ones in a row can only be a flag. The receiver removes any `0` that follows five ones.

**Physical-layer coding**: use signal patterns that cannot occur in data. 100BASE-TX marks frame start with special 4B/5B code groups that never encode data bytes, and faster Ethernet uses control codes in its 64b/66b blocks. Ethernet also relies on the preamble, SFD and interframe gap to find frames.

### Byte stuffing in Java

```java title="ByteStuffing.java"
import java.io.ByteArrayOutputStream;
import java.util.HexFormat;

public class ByteStuffing {
    static final int FLAG = 0x7E, ESC = 0x7D;

    static byte[] stuff(byte[] payload) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(FLAG);
        for (byte b : payload) {
            int v = b & 0xFF;
            if (v == FLAG || v == ESC) {
                out.write(ESC);
                out.write(v ^ 0x20);      // 0x7E -> 7D 5E, 0x7D -> 7D 5D
            } else {
                out.write(v);
            }
        }
        out.write(FLAG);
        return out.toByteArray();
    }

    static byte[] unstuff(byte[] frame) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (int i = 1; i < frame.length - 1; i++) {   // skip the two flags
            int v = frame[i] & 0xFF;
            out.write(v == ESC ? (frame[++i] & 0xFF) ^ 0x20 : v);
        }
        return out.toByteArray();
    }

    public static void main(String[] args) {
        HexFormat hex = HexFormat.ofDelimiter(" ");
        byte[] payload = {0x41, 0x7E, 0x42, 0x7D, 0x43};
        byte[] frame = stuff(payload);
        System.out.println("payload: " + hex.formatHex(payload));
        System.out.println("on wire: " + hex.formatHex(frame));
        System.out.println("decoded: " + hex.formatHex(unstuff(frame)));
    }
}
```

```output
payload: 41 7e 42 7d 43
on wire: 7e 41 7d 5e 42 7d 5d 43 7e
decoded: 41 7e 42 7d 43
```

The payload contains both special bytes. On the wire, the only `7e` bytes are the two flags; the data `7e` became `7d 5e` and the data `7d` became `7d 5d`. The escape byte itself must be escaped, otherwise the receiver could not tell a real `7d` in the data from the start of an escape sequence. The `& 0xFF` converts Java's signed `byte` to an unsigned value so that the comparisons with `0x7E` work. The cost of stuffing is variable frame length: in the worst case, data made entirely of special bytes doubles in size.

The same idea appears far above Layer 2. Application protocols that stream messages over TCP need framing too, because TCP delivers a byte stream without boundaries; they use length prefixes (HTTP/2, gRPC) or delimiters (newline-delimited JSON, SSE). See [[c4-stream-vs-message]].

## CRC & Error Detection {#c4-error-detection}

**Error detection** lets a receiver notice that bits were changed in transit by noise, interference or a faulty cable. The sender computes a short value from the frame's contents and appends it; the receiver recomputes it and compares. Ethernet uses a 32-bit **Cyclic Redundancy Check (CRC-32)** in the FCS field.

### From parity to CRC

The simplest check is a **parity bit**: one extra bit making the number of ones even. It catches any single flipped bit but misses any even number of flips. A **checksum** adds up the data's words; the Internet checksum used in IPv4, TCP and UDP headers is a 16-bit ones'-complement sum. It is cheap in software but misses errors such as two words swapped.

A **CRC** treats the frame's bits as the coefficients of a large polynomial and divides it by a fixed **generator polynomial** using arithmetic without carries (XOR instead of subtraction). The remainder is the CRC. Ethernet's generator is the standard CRC-32 polynomial `0x04C11DB7`. Division is done in hardware with a shift register and a few XOR gates, so the NIC computes it at line rate.

What makes CRC better than a checksum is its guaranteed detection properties. CRC-32 detects:

- every single-bit error;
- every burst error — a run of corrupted bits — of length 32 or less;
- every error pattern with two flipped bits, for frames up to Ethernet's maximum size;
- all but about one in 2^32 of other random error patterns.

Burst errors matter because noise usually corrupts a run of neighbouring bits, not isolated ones.

### Seeing it in Java

Java's `java.util.zip.CRC32` implements the same CRC-32 algorithm Ethernet uses (also used by ZIP, PNG and gzip). The program simulates a sender attaching an FCS and a receiver checking it after corruption.

```java title="CrcDemo.java"
import java.nio.charset.StandardCharsets;
import java.util.zip.CRC32;

public class CrcDemo {
    static long crc(byte[] data) {
        CRC32 c = new CRC32();
        c.update(data);
        return c.getValue();
    }
    public static void main(String[] args) {
        byte[] frame = "123456789".getBytes(StandardCharsets.US_ASCII);
        long sent = crc(frame);
        System.out.printf("sender FCS:   %08x%n", sent);

        frame[4] ^= 0x01;                      // one bit flipped on the wire
        long received = crc(frame);
        System.out.printf("receiver FCS: %08x%n", received);
        System.out.println(sent == received ? "accept frame" : "drop frame");

        byte[] burst = "123456789".getBytes(StandardCharsets.US_ASCII);
        burst[2] ^= (byte) 0xFF;               // 8-bit burst
        burst[3] ^= (byte) 0xFF;               // 16 consecutive bits flipped
        System.out.println(crc(burst) == sent ? "burst missed" : "burst detected");
    }
}
```

```output
sender FCS:   cbf43926
receiver FCS: f6941096
drop frame
burst detected
```

`cbf43926` is the published check value of CRC-32 for the string `"123456789"`, which confirms that this is the standard algorithm. Flipping one bit changes the CRC completely. The 16-bit burst is shorter than 32 bits, so detection is guaranteed, not lucky.

### Detection is not correction

When an Ethernet NIC or switch finds a bad FCS, it **drops the frame silently** and increments an error counter. It does not ask for retransmission. Recovery is left to higher layers — TCP notices the missing segment and retransmits it ([[c4-packet-loss-retransmission]]). Correcting errors needs **Forward Error Correction (FEC)**, which adds much more redundancy; high-speed Ethernet (for example 25G and 100G with Reed–Solomon FEC), Wi-Fi and cellular links use FEC at the physical layer, and the CRC still catches whatever FEC could not fix.

> [!WARNING] A CRC is not a security check
> CRC is linear and has no key: anyone who changes a frame can recompute a matching CRC in microseconds. It protects against accidental noise, not attackers. Integrity against tampering needs a cryptographic MAC, as provided by TLS ([[c4-tls]]).

## Link-Layer Flow Control & ARQ {#c4-link-flow-control}

**Flow control** stops a fast sender from overwhelming a slow receiver. **ARQ** (Automatic Repeat reQuest) is the family of techniques that uses acknowledgements and timeouts to retransmit lost or damaged frames, turning an unreliable link into a reliable one. Some data link protocols provide both; Ethernet deliberately provides almost neither. Understanding the classic schemes matters anyway, because TCP's reliability is built from exactly the same ideas ([[c4-sequence-ack]], [[c4-tcp-flow-control]]).

### Stop-and-wait

The sender transmits one frame and waits for an **ACK**. If no ACK arrives before a timeout, it resends. Frames carry a 1-bit sequence number (0, 1, 0, 1…) so that the receiver can recognise a duplicate when an ACK, rather than the frame, was lost.

Stop-and-wait is simple but wastes the link when the round trip is long compared with the time to transmit a frame. Let the transmission time be T and the one-way propagation delay P, and define a = P / T. The sender is busy for T out of every T + 2P, so utilisation is

U = 1 / (1 + 2a)

Example: a 1 Gbit/s link, 1500-byte frames, 1 ms one-way delay. T = 12,000 bits / 10^9 bit/s = 12 µs, so a = 1000 / 12 ≈ 83 and U ≈ 1 / 167 ≈ 0.6%. The link is idle 99.4% of the time.

### Sliding windows

The fix is to allow several unacknowledged frames in flight — a **window** of size W. If W ≥ 1 + 2a, the sender never has to stop and utilisation reaches 100%; in the example, about 168 frames. The window doubles as flow control: a receiver that cannot keep up stops acknowledging and the sender stalls once its window is full.

Two strategies differ in what happens after a loss:

| | Go-Back-N | Selective Repeat |
|---|---|---|
| Receiver buffers out-of-order frames? | No, discards them | Yes |
| ACKs | Cumulative ("all up to n received") | Individual per frame |
| On loss of frame n | Resend n and everything after it | Resend only n |
| Max window with k-bit sequence numbers | 2^k − 1 | 2^(k−1) |
| Cost | Wastes bandwidth on resends | More receiver memory and bookkeeping |

The window limits prevent ambiguity. With 3-bit sequence numbers (0–7) and Go-Back-N, a window of 8 would let the receiver mistake a full window of retransmitted old frames for new ones when all ACKs are lost; 7 avoids it. Selective Repeat needs the stricter half-space limit because the receiver's own window could overlap old and new numbers.

### What real links do

**Ethernet has no ARQ.** On a full-duplex wired link errors are rare (bit error rates around 10^-12 or better), so retransmitting at Layer 2 would add complexity for little gain; TCP and QUIC handle recovery end to end. Ethernet does have optional flow control: an overloaded receiver sends an **IEEE 802.3x PAUSE frame** (EtherType `0x8808`, to the reserved multicast address `01:80:c2:00:00:01`) asking the sender to stop for a given number of quanta (each 512 bit-times). Because PAUSE stops *all* traffic on the link, data centres that need lossless Ethernet (for RDMA storage traffic, for example) use **Priority Flow Control (802.1Qbb)**, which pauses one priority class at a time.

**Wi-Fi does use ARQ.** Radio loses far more frames, and waiting for TCP to notice would take a full round trip and shrink TCP's congestion window. So every 802.11 unicast data frame is acknowledged by the receiver within microseconds and retried a limited number of times; modern Wi-Fi uses **block acknowledgements** to ACK a window of frames at once, which is selective repeat in practice. Links where errors are common recover locally; links where they are rare leave recovery to the ends.

> [!INTERVIEW] "Why does TCP need retransmission if the link layer has a CRC?"
> The CRC only detects damage on one hop, and Ethernet then drops the frame without retrying. Packets are also lost for reasons a link cannot see: router queues overflowing, routes changing, or a middlebox failing. Only the endpoints can know a byte never arrived, so reliability belongs end to end, with link-layer retries used only as an optimisation on lossy links such as Wi-Fi.

## In real systems

In data centres, Ethernet runs at 25, 100 or 400 Gbit/s, switches use store-and-forward or cut-through depending on the latency budget, and Layer 2 domains are kept small, often one rack, with routing (and ECMP) between racks. Cloud VPCs present an Ethernet-like interface to each VM — a MAC address, ARP, an MTU — while the provider's software forwards frames by its own rules and blocks broadcast spoofing. Kubernetes CNI plugins create virtual Ethernet pairs and bridges on every node and often wrap pod traffic in VXLAN, which is exactly where MTU mistakes appear ([[c4-kubernetes-networking]]). When diagnosing a slow service, interface CRC error counters and drops are worth a look before you blame the code.

## Trade-offs and alternatives

Large flat Layer 2 networks are easy to set up — everything just learns — but broadcasts, loops and table sizes limit how large they can grow. VLANs scale the idea to a few thousand segments; overlays like VXLAN scale it further at the cost of encapsulation overhead and MTU care. Jumbo frames improve efficiency inside a controlled network and cause problems at the edges. Link-layer reliability is worth having only where the link is lossy.

## Common mistakes

- **Counting the MTU as the frame size.** 1500 bytes is the payload; the untagged frame is 1518 bytes, 1538 on the wire.
- **Forgetting the tunnel overhead.** Overlays and VPNs need a smaller inner MTU or MSS clamping.
- **Expecting VLANs to communicate without a router.** Different VLANs are different broadcast domains and need Layer 3 between them.
- **Treating CRC as integrity protection.** It detects noise, not tampering.
- **Assuming Ethernet retransmits.** It drops bad frames; TCP or the application recovers.
- **Connecting switches in a loop with STP disabled.** The result is a broadcast storm that takes the whole segment down.

## Interview perspective

Expect questions such as: *Walk me through an Ethernet frame* (fields and sizes, EtherType, FCS). *Why is the MTU 1500 and the MSS 1460?* (IP and TCP headers.) *How does a switch learn?* (Source MAC on ingress, flood unknown, aging.) *What problem do VLANs solve and how are they carried between switches?* (Broadcast domain separation; 802.1Q tags on trunks.) *What does a CRC detect?* (All single-bit and short burst errors; not malicious changes.) *Compare Go-Back-N and Selective Repeat.* A good answer gives the mechanism and then the reason for the design choice.

## Practice

1. Compute the on-wire efficiency for a 9000-byte jumbo payload and compare with 1500.
2. Extend `LearningSwitch` with aging: store a timestamp per entry and expire entries not refreshed within a configurable time.
3. Implement HDLC bit stuffing on a `String` of `0`/`1` characters and test it on `0111111011111`.
4. A satellite link runs at 10 Mbit/s with a 270 ms one-way delay and 1250-byte frames. What window size does Go-Back-N need for full utilisation, and how many sequence-number bits?
5. A packet goes from a host in VLAN 10 to a host in VLAN 20 on the same switch. List each device that handles it and what it changes.

```quiz
Q: An IPv4 packet with a 20-byte IP header and 20-byte TCP header fills a standard Ethernet MTU. How many bytes of application data does it carry?
- [ ] 1500
- [ ] 1518
- [x] 1460
- [ ] 1482
> The MTU of 1500 bytes is the size of the IP packet, so the headers come out of it: 1500 − 20 − 20 = 1460, the usual TCP MSS. 1518 is the untagged frame size including the Ethernet header and FCS, which are outside the MTU.
```

```quiz
Q: Why does a learning switch record the source MAC of a frame rather than the destination?
- [x] The source address tells it with certainty which port that address is reachable through
- [ ] The destination address is encrypted
- [ ] Recording destinations would require ARP
- [ ] The source address is the only one checked by the CRC
> A frame from MAC X arrived on port 3, so X is reachable through port 3. The destination tells the switch nothing about location; that is what it is trying to find out. CRC covers both addresses, and switches do not use ARP.
```

```quiz
Q: How many usable VLAN ids does an 802.1Q tag provide?
- [ ] 4096
- [x] 4094
- [ ] 1024
- [ ] 65,536
> The VID field has 12 bits, giving 4096 values, but 0 (priority-tagged frame) and 4095 are reserved. That ceiling is why large multi-tenant networks use VXLAN's 24-bit identifiers.
```

```quiz
Q: A 1 Gbit/s Ethernet NIC receives a frame whose FCS does not match. What happens?
- [ ] The NIC sends a NACK and the sender retransmits the frame
- [ ] The NIC corrects the error using the CRC and delivers the frame
- [x] The frame is dropped and an error counter is incremented; higher layers recover if needed
- [ ] The switch sends a PAUSE frame
> Ethernet has no link-layer retransmission, and a CRC can only detect errors, not correct them. The frame is silently discarded; TCP will retransmit the missing data. PAUSE frames are for flow control under congestion, unrelated to errors.
```

## Quick revision {#quick-revision}

- **Ethernet II frame**: preamble 7 + SFD 1 | dst MAC 6 | src MAC 6 | [802.1Q 4] | EtherType 2 | payload 46–1500 | FCS 4; then 12-byte gap.
- Frame size 64–1518 bytes (1522 tagged). **MTU 1500** = payload; TCP MSS 1460. Jumbo ≈ 9000. Overhead 38 bytes per frame on the wire.
- EtherType: `0x0800` IPv4, `0x86DD` IPv6, `0x0806` ARP, `0x8100` VLAN tag. ≥ `0x0600` = type, ≤ 1500 = length.
- **MAC destinations**: unicast, multicast (low bit of byte 0 set; `01:00:5e`, `33:33`), broadcast `ff:ff:ff:ff:ff:ff`.
- **Broadcast domain**: hosts reached by a broadcast; bounded by routers and VLANs; ≈ one IP subnet.
- **Switch**: learn source → port; flood unknown/broadcast; forward known; filter same-port; age entries (≈ 300 s). Store-and-forward checks CRC; cut-through is faster. Loops → broadcast storms → STP/RSTP.
- **VLAN**: separate broadcast domains on shared switches; access ports untagged, trunk ports tagged; tag = TPID 0x8100, PCP 3, DEI 1, VID 12 (4094 usable). Inter-VLAN traffic needs routing.
- **Framing**: character count, byte stuffing (PPP: 7E flag, 7D escape, XOR 0x20), bit stuffing (HDLC: 0 after five 1s), coding violations.
- **CRC-32**: polynomial division; detects all single-bit errors, all bursts ≤ 32 bits; detection only; not secure. Ethernet drops bad frames.
- **ARQ**: stop-and-wait U = 1/(1+2a), a = propagation / transmission time; sliding window W ≥ 1+2a for full use; Go-Back-N W ≤ 2^k−1; Selective Repeat W ≤ 2^(k−1).
- Ethernet: no ARQ; optional 802.3x PAUSE, PFC per priority. Wi-Fi: per-frame ACKs and block ACK.

## Key takeaways {#key-takeaways}

- The data link layer answers four questions for one link: where frames start and end, who they are for, whether they are intact, and whether the receiver can keep up.
- The Ethernet MTU of 1500 bytes is the payload limit; every tunnel or tag must fit inside it or the MTU must be adjusted.
- Switches learn locations from source addresses and flood when unsure; routers and VLANs keep broadcasts contained.
- VLANs reuse one physical network as many logical ones, and 802.1Q tags keep them apart on trunks.
- CRC-32 is excellent at catching accidental damage and useless against deliberate tampering.
- Reliability is placed where losses are common: Wi-Fi retries locally, wired Ethernet leaves recovery to TCP.
