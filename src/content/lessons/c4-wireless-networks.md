---
summary: Wireless networks carry data over radio instead of cables, which brings mobility at the cost of a shared, noisy, half-duplex medium. You will learn how Wi-Fi (IEEE 802.11) works and how its generations differ, how Bluetooth serves short-range devices, and how channels, interference and roaming decide the performance users actually get.
difficulty: beginner
minutes: 40
objectives:
  - Explain how an 802.11 client discovers, authenticates to and associates with an access point
  - Compare Wi-Fi generations (Wi-Fi 4 to Wi-Fi 7) by band, channel width and key features
  - Explain why Wi-Fi uses CSMA/CA and link-layer acknowledgements instead of collision detection
  - Distinguish Bluetooth Classic from Bluetooth Low Energy and choose between Bluetooth and Wi-Fi
  - Choose non-overlapping channels and diagnose interference, and explain how clients roam between access points
---

## Introduction

Most users of the APIs you build reach them over radio: Wi-Fi at home and in offices, cellular networks outdoors, and Bluetooth for the watch or headphones paired to their phone. A **wireless network** replaces the cable between a device and the network with radio waves. Nothing has to be plugged in, and devices can move.

Radio is a very different medium from copper or fibre. Everyone within range shares the same frequencies, signals weaken quickly through walls, microwave ovens and neighbours' networks add noise, and a radio cannot normally listen on a channel while it is transmitting on it. Every design decision in Wi-Fi and Bluetooth is a response to those facts. For a backend engineer, they explain why a mobile client sees variable latency, why requests occasionally stall for a second when a user walks between rooms, and why "the Wi-Fi is slow" is so often a channel problem rather than a server problem.

This lesson covers Wi-Fi first (how it works and its generations), then Bluetooth, then the practical issues of channels, interference and roaming.

## Before you start

- **Network devices** — especially the wireless access point and transmission modes. See [[c4-modem-access-point]] and [[c4-transmission-modes]].
- **Radio as a medium** and the link between channel bandwidth, noise and data rate (Shannon's theorem). See [[c4-transmission-media]] and [[c4-physical-layer]].
- **Ethernet frames and MAC addresses**, since Wi-Fi frames are bridged to Ethernet. See [[c4-ethernet-data-link]].

## The intuition

Picture a room full of people who all want to talk, with one rule: only one person can speak at a time, and nobody can hear while speaking. If two people start together, both are garbled — and the speakers cannot tell, because they cannot hear each other while talking. So everyone listens first, waits a random short pause if the room has just gone quiet, and after speaking waits for the listener to say "got it". If no "got it" comes, they assume they were garbled and try again after a longer random pause. That is Wi-Fi's medium access in one paragraph.

Now put several such rooms side by side with thin walls. People in the next room talking on the same "frequency" interrupt you; people on a different frequency do not. Choosing frequencies so neighbouring rooms differ is channel planning. Walking from one room to another and deciding when to start listening to a different leader is roaming.

## Wi-Fi & IEEE 802.11 {#c4-wifi-standards}

**Wi-Fi** is the trade name for wireless LANs built on the **IEEE 802.11** family of standards. 802.11 defines the physical layer (how bits are modulated onto radio) and the MAC layer (how devices share the air and frame their data). Above that, Wi-Fi carries ordinary IP packets: to your operating system, a Wi-Fi interface looks much like an Ethernet one, with a MAC address and an MTU of 1500 bytes.

### Basic building blocks

An **access point (AP)** and the clients associated with it form a **Basic Service Set (BSS)**. The BSS is identified by the AP radio's MAC address, the **BSSID**. The human-readable network name is the **SSID**. Several APs advertising the same SSID on the same wired network form an **Extended Service Set (ESS)**, which is what lets you move around an office without changing networks. 802.11 also allows ad-hoc networks without an AP and, through Wi-Fi Direct, device-to-device links, but infrastructure mode with APs is the common case.

### Joining a network

```mermaid title="A client joining a WPA2/WPA3-Personal network"
sequenceDiagram
  participant C as Client
  participant AP as Access point
  AP-->>C: Beacon (SSID, capabilities), about 10 per second
  C->>AP: Probe request (optional active scan)
  AP->>C: Probe response
  C->>AP: Authentication (open, or SAE in WPA3)
  AP->>C: Authentication response
  C->>AP: Association request
  AP->>C: Association response
  AP->>C: 4-way handshake: derive per-session keys
  C->>AP: DHCP over the now-encrypted link
```

The client first **scans**: passively by listening for **beacons**, which APs broadcast roughly ten times a second, or actively by sending probe requests. It then **authenticates** and **associates**, after which the AP knows the client and will bridge its frames. Finally the **4-way handshake** derives fresh encryption keys for this session from a shared secret, and only then does the client run DHCP and get an IP address.

Security has gone through several generations. **WEP** is broken and must not be used. **WPA2** (2004) encrypts with AES in CCMP mode; with a shared password ("WPA2-Personal" or PSK), anyone who captures a handshake can try to guess the password offline. **WPA3** (2018) replaces the PSK exchange with **SAE** (Simultaneous Authentication of Equals), which resists offline guessing. Enterprise networks use **802.1X** with a RADIUS server so each user has their own credentials.

### Sharing the air: CSMA/CA

Wired Ethernet with hubs used collision *detection*. A radio cannot do that: its own transmission drowns out anything it might hear, and two clients at opposite sides of an AP may not hear each other at all while both reach the AP — the **hidden node problem**. Wi-Fi therefore uses **CSMA/CA** (Carrier Sense Multiple Access with Collision *Avoidance*):

1. Listen. If the channel is busy, wait until it is idle.
2. Wait a fixed short gap plus a **random backoff** counted in time slots, so that devices that were all waiting do not start together.
3. Transmit the frame.
4. The receiver checks the frame's CRC and replies with an **ACK** after a very short gap. No ACK means the frame is assumed lost; the sender doubles its backoff range and retries.

Optionally, a sender reserves the channel first with a short **RTS** (Request To Send) frame; the AP's **CTS** (Clear To Send) reply is heard by every client in range of the AP, including hidden ones, which then stay quiet. Because Wi-Fi recovers losses with these link-layer ACKs and retries, it uses the ARQ ideas described in [[c4-link-flow-control]].

All of this makes Wi-Fi **half-duplex and shared**: an AP and all its clients on one channel take turns. Add backoff gaps, ACKs, headers and retries, and real TCP throughput is commonly about half the advertised link rate or less.

> [!NOTE] Why Wi-Fi frames have up to four addresses
> An 802.11 data frame can carry the receiver, transmitter, final destination and original source MACs. The AP is the radio receiver but usually not the final destination: a frame from your laptop to the router passes through the AP. When the AP bridges the frame to Ethernet, it rewrites it into a normal two-address Ethernet frame.

### The generations

The IEEE names amendments with letters; in 2018 the Wi-Fi Alliance added generation numbers. Rates below are the maximum PHY rates in the standard with every feature at its maximum — no real client achieves them, but they show the direction of travel.

| Generation | IEEE | Year | Bands | Max channel width | Highlights |
|---|---|---|---|---|---|
| — | 802.11b | 1999 | 2.4 GHz | 22 MHz | 11 Mbit/s |
| — | 802.11a | 1999 | 5 GHz | 20 MHz | OFDM, 54 Mbit/s |
| — | 802.11g | 2003 | 2.4 GHz | 20 MHz | OFDM on 2.4 GHz, 54 Mbit/s |
| Wi-Fi 4 | 802.11n | 2009 | 2.4 / 5 GHz | 40 MHz | MIMO (up to 4 streams), up to 600 Mbit/s |
| Wi-Fi 5 | 802.11ac | 2013 | 5 GHz | 160 MHz | 256-QAM, downlink MU-MIMO, multi-gigabit |
| Wi-Fi 6 / 6E | 802.11ax | 2019–2021 | 2.4 / 5 (+ 6 GHz for 6E) | 160 MHz | OFDMA, 1024-QAM, uplink MU-MIMO, Target Wake Time |
| Wi-Fi 7 | 802.11be | 2024 | 2.4 / 5 / 6 GHz | 320 MHz | 4096-QAM, Multi-Link Operation |

Three ideas explain most of the progress. **Wider channels** carry more data, as Shannon's theorem predicts, but leave fewer separate channels to share out. **MIMO** (Multiple Input, Multiple Output) uses several antennas to send independent spatial streams at once; **MU-MIMO** sends different streams to different clients simultaneously. **OFDMA** in Wi-Fi 6 splits one channel into small resource units so the AP can serve several clients in a single transmission, which matters more in a busy office of phones sending small packets than raw peak speed does. Wi-Fi 7's **Multi-Link Operation** lets a device use two bands at once for higher throughput or lower latency.

Denser modulation (higher QAM) carries more bits per symbol but needs a strong, clean signal, so devices fall back to slower modulation as they move away from the AP. That rate adaptation is why speed drops gradually with distance rather than all at once.

## Bluetooth & Short-Range Networking {#c4-bluetooth}

**Bluetooth** is a short-range wireless technology for connecting personal devices — headphones, keyboards, watches, fitness sensors, car systems — directly to a phone or computer, usually within about 10 metres. It shares the unlicensed 2.4 GHz band with Wi-Fi but is designed for low power and simple pairing rather than high throughput. Its standards are maintained by the Bluetooth Special Interest Group, not the IEEE.

### Two radios under one name

Modern Bluetooth is really two different systems:

| | Bluetooth Classic (BR/EDR) | Bluetooth Low Energy (BLE) |
|---|---|---|
| Introduced | 1999 (EDR in 2.0, 2004) | Bluetooth 4.0, 2010 |
| Channels | 79 channels, 1 MHz wide | 40 channels, 2 MHz wide (3 for advertising) |
| Typical data rate | Up to 3 Mbit/s (raw) | 1 or 2 Mbit/s PHY; low real throughput |
| Power | Tens of milliwatts while connected | Coin-cell devices can last months or years |
| Typical use | Audio streaming, older keyboards and car kits | Wearables, sensors, beacons, most new accessories |

**Bluetooth Classic** keeps a continuous connection. It fights interference by **frequency hopping**: a connection hops between its 79 channels 1,600 times a second in a pseudo-random pattern both ends know, so interference on one frequency costs only a few slots. **Adaptive frequency hopping** later let devices skip channels found to be busy, such as those occupied by a nearby Wi-Fi network.

**Bluetooth Low Energy** is designed for devices that sleep almost all the time. A peripheral **advertises** on three channels chosen to avoid the most common Wi-Fi channels. A central (a phone) scans, connects, and then both wake only at agreed connection intervals to exchange a few bytes. Data is organised by **GATT** (Generic Attribute Profile) into services and characteristics — for example a heart-rate service with a heart-rate measurement characteristic that the phone reads or subscribes to. Since Bluetooth 5 (2016), BLE also offers a 2 Mbit/s mode and a long-range coded mode, and LE Audio (Bluetooth 5.2 onwards) moves audio onto BLE too.

### Topologies and security

A Classic **piconet** has one central device and up to seven active peripherals. BLE allows more flexible arrangements, including **Bluetooth Mesh** for building automation where messages are relayed from device to device.

**Pairing** creates shared keys so that later connections are encrypted. Modern devices use **Secure Connections** (Bluetooth 4.2 onwards), which relies on elliptic-curve Diffie–Hellman. How resistant pairing is to an eavesdropper or impostor depends on the method: "Just Works" pairing, used by devices with no screen or keypad, gives no protection against an active man-in-the-middle during pairing, while numeric comparison or passkey entry does.

### Choosing among short-range technologies

Bluetooth is not the only option. **Wi-Fi** offers far more throughput and direct IP connectivity, at much higher power, which is why cameras and smart speakers use it. **Zigbee** and **Thread** (both based on IEEE 802.15.4) build low-power mesh networks for home automation; Thread carries IPv6 and underpins the Matter smart-home standard. **NFC** (Near-Field Communication) works over a few centimetres and is used for contactless payment and tap-to-pair.

From a backend perspective, Bluetooth devices usually reach your servers *through* a phone app or a gateway: a fitness band syncs to the phone over BLE, and the app uploads to your API over Wi-Fi or cellular. Expect such data to arrive late and in batches, and design APIs to accept out-of-order, timestamped uploads.

## Channels, Interference & Roaming {#c4-wireless-interference}

Wi-Fi performance depends less on the advertised standard than on three practical issues: which **channel** each AP uses, how much **interference** shares it, and how well clients **roam** between APs. This section explains each and what engineers do about it.

### Channels and bands

A **channel** is a slice of a frequency band identified by its centre frequency. In the **2.4 GHz** band, channel centres are 5 MHz apart, but each Wi-Fi transmission is about 20–22 MHz wide, so neighbouring channels overlap. The arithmetic below shows why channels 1, 6 and 11 are the standard choice.

```java title="Channels.java"
public class Channels {
    static int centreMHz(int ch) { return ch == 14 ? 2484 : 2407 + 5 * ch; }

    static boolean overlap(int a, int b) {
        // classic 802.11b/g signals are about 22 MHz wide (20 MHz for OFDM)
        return Math.abs(centreMHz(a) - centreMHz(b)) < 22;
    }

    public static void main(String[] args) {
        for (int ch : new int[] {1, 6, 11}) {
            System.out.println("channel " + ch + " centre " + centreMHz(ch) + " MHz");
        }
        System.out.println("1 vs 3 overlap? " + overlap(1, 3));
        System.out.println("1 vs 6 overlap? " + overlap(1, 6));
        System.out.println("6 vs 11 overlap? " + overlap(6, 11));
    }
}
```

```output
channel 1 centre 2412 MHz
channel 6 centre 2437 MHz
channel 11 centre 2462 MHz
1 vs 3 overlap? true
1 vs 6 overlap? false
6 vs 11 overlap? false
```

Channels 1, 6 and 11 are 25 MHz apart, more than a signal's width, so they do not overlap. Channel 3 is only 10 MHz from channel 1, so the two interfere. That leaves only **three non-overlapping 20 MHz channels** in 2.4 GHz in most of the world (channels 12–13 are allowed in some regions, and 14 only in Japan for 802.11b). A 40 MHz channel at 2.4 GHz consumes most of the band and is usually a bad idea.

The **5 GHz** band has many more channels — around two dozen non-overlapping 20 MHz channels in many regions — so APs can use 40, 80 or even 160 MHz widths. Some 5 GHz channels are **DFS** (Dynamic Frequency Selection) channels shared with weather and military radar; an AP must listen before using them and leave immediately if it detects radar, which can cause brief outages. The **6 GHz** band (Wi-Fi 6E and 7) adds up to 1,200 MHz of spectrum in countries that have opened all of it, with no legacy devices slowing things down. Higher frequencies travel less far and penetrate walls worse, so 2.4 GHz still offers the best range and 6 GHz the most capacity.

### Interference

**Co-channel interference** happens when nearby APs use the same channel. They do not corrupt each other's frames so much as share airtime: CSMA/CA makes them take turns, so two busy APs on channel 6 each get roughly half the time. **Adjacent-channel interference** is worse: overlapping but different channels (say 1 and 3) do not defer to each other properly and corrupt each other's frames, causing retries. That is why "use 1, 6 or 11, never in between" is the first rule of 2.4 GHz.

**Non-Wi-Fi interference** comes from anything else in the band: microwave ovens (which leak around 2.45 GHz), Bluetooth, baby monitors, wireless cameras. Physical obstacles — concrete, metal, water (including people) — weaken signals.

Engineers measure signal strength as **RSSI** in dBm, a logarithmic scale where every 3 dB is a factor of two in power: −50 dBm is excellent, around −67 dBm is a common design target for voice and video, and below about −80 dBm connections become unreliable. What really decides the achievable rate is the **Signal-to-Noise Ratio (SNR)**, the gap between signal and noise floor. A strong signal in a noisy band can perform worse than a weaker one in a quiet band.

> [!TIP] More APs at lower power beats one powerful AP
> A single high-power AP reaches far, but distant clients connect at slow rates and use a large share of airtime per byte, slowing everyone. Several APs on different channels, each at moderate power, give every client a strong signal and a fast rate. Enterprise controllers plan channels and power automatically.

### Roaming

In an ESS, **roaming** is moving from one AP to another without losing the network. In Wi-Fi the **client decides** when to roam, not the network. A client typically stays with its current AP until the signal drops below its own threshold, then scans and re-associates elsewhere. A client that clings to a distant AP while a closer one is available is called a **sticky client**, and it hurts both itself and everyone else on the old AP.

A full re-association with WPA2-Enterprise authentication can take hundreds of milliseconds, enough to break a voice call or stall a request. Three amendments help:

- **802.11k** lets the AP give clients a list of neighbouring APs, so they scan fewer channels.
- **802.11v** lets the network suggest that a client move to a better AP (BSS transition management).
- **802.11r** (Fast BSS Transition) lets the client set up keys with the new AP before or during the move, cutting the handover to tens of milliseconds.

Roaming keeps the same IP address only if all APs bridge to the same subnet (broadcast domain). Moving between networks with different subnets, or from Wi-Fi to cellular, changes the client's IP address, and every TCP connection breaks. QUIC's **connection migration** addresses exactly that case by identifying connections with connection IDs instead of IP and port pairs ([[c4-quic-connection-migration]]).

## In real systems

Offices deploy dozens of ceiling-mounted APs cabled to PoE switches and managed by a controller that assigns channels and power, steers dual-band clients to 5 or 6 GHz, and enables 802.11k/v/r. Guest Wi-Fi is put on its own VLAN and SSID, separated from staff networks ([[c4-vlan]]). For backend services, wireless clients mean higher and more variable latency, occasional packet loss during roaming, and IP addresses that change; robust clients use timeouts, retries with backoff and idempotent requests ([[c4-timeouts-retries-jitter]]), and mobile apps queue work while offline.

## Trade-offs and alternatives

Wireless gives mobility and avoids cabling, but it is shared, half-duplex, more variable and easier to eavesdrop on. Wired Ethernet remains the right choice for servers, desktops that never move, and anything latency-sensitive. Within wireless, 2.4 GHz trades capacity for range, 5 and 6 GHz the reverse; wide channels trade the number of separate channels for peak speed. Bluetooth trades throughput for battery life; Wi-Fi the opposite. Cellular (4G/5G) covers wide areas through licensed spectrum the operator controls, which gives more predictable quality than unlicensed Wi-Fi bands, at a cost per byte.

## Common mistakes

- **Expecting the box's headline speed.** It is a peak PHY rate summed over bands and streams; one client gets a fraction of it.
- **Using overlapping 2.4 GHz channels** such as 3 or 9. Stick to 1, 6 and 11.
- **Turning AP power to maximum.** It increases co-channel interference and encourages sticky clients.
- **Using 40 MHz channels on 2.4 GHz.** There is not enough spectrum for neighbours.
- **Relying on WPA2-Personal with a weak password.** Captured handshakes can be cracked offline; use a long passphrase or WPA3.
- **Assuming roaming keeps connections alive.** It does only within one subnet; designs must tolerate reconnects.

## Interview perspective

Wireless questions in backend interviews are usually conceptual: *Why does Wi-Fi use CSMA/CA rather than CSMA/CD?* (A radio cannot hear collisions while transmitting, and of hidden nodes.) *Why is Wi-Fi slower than its rated speed?* (Shared half-duplex airtime, overhead, retries, rate adaptation.) *What changed in Wi-Fi 6?* (OFDMA and efficiency in dense environments, not only peak speed.) *How would you design an API for devices that connect intermittently over Bluetooth through a phone?* (Batching, client timestamps, idempotent uploads.) Explaining the *physical cause* behind an observed behaviour is what distinguishes a strong answer.

## Practice

1. Use your OS's Wi-Fi diagnostics (on macOS, hold Option and click the Wi-Fi icon) to read your RSSI, noise, channel and channel width. Calculate the SNR.
2. Plan channels for four APs in a row along a corridor at 2.4 GHz so that no two adjacent APs share a channel.
3. A phone app uploads step counts collected from a BLE band. List the failure cases (offline, duplicated uploads, clock skew) and design the request format to handle them.
4. Extend `Channels.java` to print, for every pair of channels 1–13, whether they overlap, and confirm which sets of three are mutually non-overlapping.

```quiz
Q: Why does Wi-Fi use collision avoidance (CSMA/CA) instead of collision detection?
- [ ] Radio signals cannot collide
- [x] A transmitting radio cannot reliably hear other transmissions, and hidden nodes may not hear each other at all
- [ ] Collision detection was patented
- [ ] Wi-Fi is full-duplex, so collisions are impossible
> Radio transmissions certainly collide. The problem is detecting it: a radio's own signal drowns out others, and two clients on opposite sides of an AP may each be inaudible to the other. So Wi-Fi tries to avoid collisions with random backoff and confirms delivery with ACKs. Wi-Fi is half-duplex, not full-duplex.
```

```quiz
Q: Which set of 2.4 GHz channels can three neighbouring APs use without overlapping?
- [ ] 1, 2, 3
- [ ] 1, 4, 7
- [x] 1, 6, 11
- [ ] 2, 4, 6
> Channel centres are 5 MHz apart but signals are about 20–22 MHz wide, so channels must be about five numbers apart. 1, 6 and 11 are 25 MHz apart. Channels 1 and 4 are only 15 MHz apart and overlap, causing adjacent-channel interference, which is worse than sharing one channel.
```

```quiz
Q: A user walks from one floor to another and their laptop switches access points but keeps its IP address. What must be true?
- [ ] Both APs use the same channel
- [x] Both APs bridge to the same subnet (broadcast domain)
- [ ] The laptop uses Bluetooth for the handover
- [ ] The APs use WEP encryption
> APs are Layer 2 bridges, so a client keeps its IP address only if the new AP connects it to the same subnet. Neighbouring APs should use different channels, not the same one, and WEP is insecure and irrelevant to roaming.
```

## Quick revision {#quick-revision}

- **802.11 terms**: SSID = network name; BSSID = AP radio MAC; BSS = AP + clients; ESS = many APs, one SSID, one wired network.
- **Joining**: beacons/probes → authentication → association → 4-way handshake (keys) → DHCP.
- **Security**: WEP broken; WPA2 = AES-CCMP, PSK vulnerable to offline guessing; WPA3 = SAE; Enterprise = 802.1X + RADIUS.
- **CSMA/CA**: listen, random backoff, send, wait for ACK, retry with larger backoff; RTS/CTS for hidden nodes. Wi-Fi is shared and half-duplex; real throughput ≈ half the link rate or less.
- **Generations**: Wi-Fi 4 (n, MIMO, 40 MHz), Wi-Fi 5 (ac, 5 GHz, 160 MHz, DL MU-MIMO), Wi-Fi 6/6E (ax, OFDMA, 1024-QAM, 6 GHz for 6E), Wi-Fi 7 (be, 320 MHz, 4096-QAM, MLO).
- **Bluetooth Classic**: 79 × 1 MHz channels, 1,600 hops/s, audio; piconet of 1 central + 7 active peripherals.
- **BLE**: 40 × 2 MHz channels (3 advertising), sleeps between connection events, GATT services/characteristics; long-range and 2M modes since Bluetooth 5.
- **2.4 GHz**: 3 non-overlapping channels (1, 6, 11), best range. **5 GHz**: many channels, DFS radar rules. **6 GHz**: most capacity, shortest range.
- **Interference**: co-channel = shared airtime; adjacent-channel = corruption (worse); microwaves, Bluetooth, walls. RSSI ≈ −67 dBm target; SNR decides rate.
- **Roaming**: client decides; sticky clients; 802.11k (neighbour lists), v (transition suggestions), r (fast key setup). Same subnet keeps IP; otherwise connections break (QUIC migration helps).

## Key takeaways {#key-takeaways}

- Wireless is a shared, half-duplex, noisy medium; Wi-Fi's CSMA/CA, ACKs and retries exist because radios cannot detect collisions.
- Wi-Fi generations improve through wider channels, more spatial streams, denser modulation and, since Wi-Fi 6, better sharing among many clients.
- Bluetooth Classic and BLE are different radios: Classic for continuous streams such as audio, BLE for low-power devices that sleep.
- Channel choice matters more than the standard: use non-overlapping channels and moderate power.
- Roaming is client-driven and preserves the IP address only within one subnet, so applications on mobile clients must tolerate stalls and reconnects.
