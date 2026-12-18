---
summary: A chat system delivers messages between people in real time, keeps them in order, never loses one it has acknowledged, and catches up every device that was offline. This lesson designs a WhatsApp- or Messenger-style service end to end, then goes deep on WebSocket gateways and session routing, ordering and delivery guarantees with receipts, and presence, offline delivery and multi-device sync, ending with a 45-minute interview walkthrough.
difficulty: advanced
minutes: 120
objectives:
  - Turn chat requirements into message rate, delivery rate, storage, connection and heartbeat estimates with stated assumptions
  - Design the connection layer with WebSocket gateways, a session registry and a routing path from sender to every recipient device
  - Guarantee per-conversation ordering, no loss after acknowledgement and no visible duplicates, using sequence numbers, idempotent sends and gap repair
  - Design presence, read receipts, push notifications for offline users and multi-device sync with per-device cursors
  - Walk through gateway, storage and region failures and present the whole design in a 45-minute interview
---

## Introduction

A **chat system** lets people send short messages to one person or a group and see replies within a fraction of a second. Behind the familiar screen are promises that are hard to keep at scale: a message you saw marked as sent is never lost, messages in a conversation appear in the same order for everyone, a phone that was off for a day catches up on everything when it reconnects, and a contact's "online" dot is roughly right.

An analogy: a chat service is like a post office that also runs a switchboard. When both people are reachable, the switchboard connects them live, so a message arrives almost instantly. The post office keeps a copy of every letter in a numbered ledger for each conversation, so if the recipient is out, the letter waits, and when they return they collect everything after the last number they saw. The ledger is what makes the live switchboard safe: if a live call drops, nothing is lost, because the letter was written in the ledger before anyone was told it was sent. The analogy breaks at speed: a real post office does not deliver in 100 milliseconds, and a chat service must make the ledger write fast enough that it does not slow the live path.

The chat design problem tests building blocks that other interview problems skip: long-lived connections and the servers that hold them, routing a message to the server where a particular device is connected, ordering without a global clock, delivery guarantees across unreliable mobile networks, and keeping several devices of one user in sync. This lesson follows the fixed structure of this module: requirements, estimates, API, data model, high-level design, three deep dives, scaling, failures, trade-offs and an interview walkthrough.

## Before you start

- **WebSockets and their alternatives**: what a persistent two-way connection is. See [[d6-websockets]], [[d6-polling-long-polling]] and [[d6-sse]].
- **Scaling stateful connections**: sticky routing and draining. See [[d6-websocket-scaling]] and [[d4-stateless-vs-stateful]].
- **Delivery semantics**: at-most-once, at-least-once and effectively-once. See [[d4-delivery-semantics]] and [[d4-idempotency]].
- **Ordering**: total versus partial order, and why clocks cannot be trusted. See [[d4-total-partial-order]] and [[d4-distributed-time]].
- **Heartbeats and leases**: detecting dead connections. See [[d6-heartbeats-leases]] and [[d6-reconnect-resume]].
- **Wide-column storage** for append-heavy, partitioned message logs. See [[d5-wide-column]].
- **Estimation** with connections, not only requests. See [[d8-concurrent-connections]].

## Requirements

### Functional requirements

1. **One-to-one and group messages.** Text messages between two users, and in groups of up to a few hundred members (very large broadcast channels are discussed as an extension).
2. **Real-time delivery** to online recipients, and **offline delivery** when they come back.
3. **History.** Users scroll back through a conversation's past messages on any of their devices.
4. **Delivery and read receipts.** The sender sees "sent", "delivered" and "read".
5. **Presence.** Users see whether a contact is online, or when they were last seen, and typing indicators.
6. **Multiple devices.** A user's phone, laptop and tablet all show the same conversations, unread counts and read state.
7. **Media.** Images and files are sent as messages that reference uploaded objects.

Out of scope unless asked: voice and video calls, message search, end-to-end encryption details (discussed as a trade-off), spam detection, stories.

### Non-functional requirements

- **Low latency.** For online recipients in the same region, a message should arrive within about 200 ms at p99 (server-side work well under that; mobile networks add the rest).
- **No loss after acknowledgement.** Once the sender's app shows "sent", the message must survive any single server or disk failure. This sets the order of operations: persist, then acknowledge.
- **Per-conversation order.** Everyone in a conversation sees its messages in the same order. Order across different conversations does not matter.
- **No visible duplicates.** Mobile networks drop acknowledgements and clients retry; retries must not create two copies.
- **High availability.** Chat is a primary communication channel; a gateway or storage node failing should cause at most a brief reconnect.
- **Presence may be approximate.** An "online" dot a few seconds out of date is fine.

## Scale estimates

Assume a large messaging service: **500 million monthly users**, **50 million open connections at peak**, and **10 billion messages a day**. Peak traffic is about **three times** the average. Each message reaches about **three recipient devices** on average (most chats are one-to-one, groups add members, and many users have two devices).

```js title="chat-estimate.js"
// Back-of-the-envelope numbers for a chat system. Every assumption is a named constant.
const MESSAGES_PER_DAY = 10e9;     // messages sent per day across all chats
const PEAK_FACTOR = 3;             // busy hour versus daily average
const DEVICES_PER_MESSAGE = 3;     // recipient devices per message (groups + multi-device)
const BYTES_PER_MESSAGE = 300;     // ~200 B text + ids, timestamps, index overhead
const REPLICAS = 3;
const CONCURRENT = 50e6;           // open connections at peak
const CONNS_PER_GATEWAY = 200e3;   // conservative per-server target, leaves CPU headroom
const HEARTBEAT_SECONDS = 30;      // client ping interval
const REGISTRY_ENTRY_BYTES = 100;  // user/device -> gateway id, connection id, timestamp
const SECONDS = 86400;

const r = (n, unit) => (n >= 1e15 ? (n / 1e15).toFixed(1) + " P"
  : n >= 1e12 ? (n / 1e12).toFixed(1) + " T" : n >= 1e9
  ? (n / 1e9).toFixed(1) + " G" : n >= 1e6 ? (n / 1e6).toFixed(1) + " M"
  : n >= 1e3 ? (n / 1e3).toFixed(1) + " k" : n.toFixed(0) + " ") + unit;

const sends = MESSAGES_PER_DAY / SECONDS;
console.log("sends:        avg", r(sends, "/s"), "  peak", r(sends * PEAK_FACTOR, "/s"));
console.log("deliveries:   peak", r(sends * PEAK_FACTOR * DEVICES_PER_MESSAGE, "/s"));
const perDay = MESSAGES_PER_DAY * BYTES_PER_MESSAGE;
console.log("storage:      per day", r(perDay, "B"), "  per year x" + REPLICAS,
  r(perDay * 365 * REPLICAS, "B"));
console.log("gateways:     ", Math.ceil(CONCURRENT / CONNS_PER_GATEWAY), "servers at peak");
console.log("heartbeats:   ", r(CONCURRENT / HEARTBEAT_SECONDS, "/s"));
console.log("registry:     ", r(CONCURRENT * REGISTRY_ENTRY_BYTES, "B"));
```

```output
sends:        avg 115.7 k/s   peak 347.2 k/s
deliveries:   peak 1.0 M/s
storage:      per day 3.0 TB   per year x3 3.3 PB
gateways:      250 servers at peak
heartbeats:    1.7 M/s
registry:      5.0 GB
```

What each line tells you:

- **Sends.** About 116,000 messages per second on average and 350,000 at peak. Every send is a durable write, so the message store must absorb hundreds of thousands of appends per second, spread across many partitions.
- **Deliveries.** About a million pushes per second to devices at peak. Delivery fan-out, not sending, is the larger number, and it grows with group size and devices per user.
- **Storage.** About 3 TB of messages a day (300 bytes per message including IDs and index overhead), about 1 PB a year, 3.3 PB with three replicas. Media is stored separately in object storage and is far larger; messages only reference it.
- **Gateways.** At a conservative 200,000 open connections per server, 50 million connections need 250 gateway servers. Modern servers can hold more idle connections than this, but each connection also carries TLS state, buffers and heartbeat work, and keeping headroom means a crashed server's clients can reconnect elsewhere without overloading the rest.
- **Heartbeats.** One ping every 30 seconds per connection is 1.7 million small messages per second, more than the chat messages themselves. Heartbeats must be cheap and handled entirely inside the gateway, not forwarded to other services.
- **Registry.** Mapping each connected device to its gateway costs about 100 bytes per entry, about 5 GB in total, which fits comfortably in a replicated in-memory store.

> [!NOTE] Correcting a common estimate
> A figure sometimes quoted is "50 million connections × 4 KB ≈ 200 GB connection registry". Four kilobytes is a reasonable order of magnitude for the per-connection memory inside the gateways (socket buffers and TLS state), spread across hundreds of servers. The registry that maps a device to its gateway is a different thing and needs only about a hundred bytes per entry, about 5 GB.

## API

Chat uses two kinds of interface: a persistent WebSocket for real-time events in both directions, and ordinary HTTPS endpoints for history and uploads.

```http title="chat-api.http"
# Real-time channel, one per device. Auth token checked during the upgrade.
GET /v1/ws  (Upgrade: websocket, Authorization: Bearer ...)

# Client -> server frames
{ "type": "send", "conv_id": "c_42", "client_msg_id": "dev7-000183", "body": "lunch?" }
{ "type": "ack", "conv_id": "c_42", "seq": 1187 }            # device received up to 1187
{ "type": "read", "conv_id": "c_42", "seq": 1187 }           # user has read up to 1187
{ "type": "typing", "conv_id": "c_42" }
{ "type": "ping" }                                           # app-level heartbeat

# Server -> client frames
{ "type": "sent", "client_msg_id": "dev7-000183", "conv_id": "c_42", "seq": 1188 }
{ "type": "message", "conv_id": "c_42", "seq": 1188, "sender": "u_alice", "body": "lunch?" }
{ "type": "receipt", "conv_id": "c_42", "user": "u_bob", "read_seq": 1188 }
{ "type": "presence", "user": "u_bob", "status": "online" }

# HTTPS
GET  /v1/sync?cursor=8812                         -> changes for this user since cursor
GET  /v1/conversations/c_42/messages?before_seq=1100&limit=50   -> older history
POST /v1/media/uploads                            -> presigned URL for an image or file
```

Design notes: the **`client_msg_id`** is generated by the sending device and makes sends idempotent: if the `sent` acknowledgement is lost and the client resends, the server recognises the ID and returns the original sequence number instead of storing a second copy. **Sequence numbers** (`seq`) are per conversation and assigned by the server; they are what clients sort by. The **sync cursor** is per device and covers all of a user's conversations at once, so a device that was offline asks one question on reconnect. Media goes to object storage through a presigned URL ([[d5-presigned-upload]]); the message carries only the object's reference.

## Data model

```sql title="schema (wide-column style, shown as SQL)"
-- Messages: append-only log per conversation, read newest-first or after a seq.
CREATE TABLE messages (
  conv_id        TEXT,
  bucket         INT,        -- e.g. seq / 10000, so one huge conversation is not one partition
  seq            BIGINT,
  sender_id      TEXT,
  client_msg_id  TEXT,
  body           BLOB,       -- ciphertext if end-to-end encrypted
  media_ref      TEXT,
  created_at     TIMESTAMP,
  PRIMARY KEY ((conv_id, bucket), seq)
);

-- Conversation metadata and membership: small, relational, changed rarely.
CREATE TABLE conversations (conv_id TEXT PRIMARY KEY, kind TEXT, last_seq BIGINT, ...);
CREATE TABLE members (conv_id TEXT, user_id TEXT, joined_seq BIGINT,
                      PRIMARY KEY (conv_id, user_id));
CREATE TABLE user_conversations (user_id TEXT, conv_id TEXT, PRIMARY KEY (user_id, conv_id));

-- Read state: one high-water mark per user per conversation.
CREATE TABLE read_state (conv_id TEXT, user_id TEXT, read_seq BIGINT,
                         PRIMARY KEY (conv_id, user_id));

-- Per-user change log that drives multi-device sync.
CREATE TABLE user_changes (user_id TEXT, user_seq BIGINT, conv_id TEXT, kind TEXT, ref_seq BIGINT,
                           PRIMARY KEY (user_id, user_seq));
```

The **session registry** (`device_id -> gateway, connection id, last seen`) and **presence** live in a replicated in-memory store, not in the database: they change constantly and are rebuilt from live connections if lost.

Why this shape:

- **Partition messages by conversation.** Every read is "messages of one conversation in seq order", so a conversation's messages should sit together, sorted by seq. Adding a **bucket** keeps a years-long group chat from becoming one enormous partition.
- **Messages are written once per conversation, not once per recipient.** A 200-member group message is one row. Members read the conversation's log; delivery state is tracked per device by cursors, not by copying messages into per-user inboxes. (Some systems do keep per-user inboxes for one-to-one chats; that trades storage for simpler reads.)
- **Read state is a single number** per user per conversation, because seq numbers are dense and ordered: "read up to 1188" says everything about earlier messages too.
- **The per-user change log** records "something happened in conversation X" for each user, so a device can sync all conversations by reading one partition after its cursor.

## High-level design

```mermaid title="Chat: connection layer, message path and storage"
flowchart LR
  A[Sender device] --> GA[Gateway A]
  GA --> MS[Message service]
  MS --> SEQ[Conversation owner assigns seq]
  SEQ --> DB[("Message store")]
  MS --> RT[Router]
  RT --> REG[("Session registry")]
  RT --> GB[Gateway B]
  GB --> B[Recipient device]
  RT --> PN[Push notification service]
  PN --> APNS["APNs / FCM"]
  B --> GB
  GB --> PR[("Presence store")]
```

What to notice: the sender's gateway and the recipient's gateway are usually different servers, so the message passes through a stateless message service and a router that looks up where each recipient device is connected. The store write happens before the router runs, so every delivery path, live or offline, reads from the same durable log.

The path of one message:

1. The sender's app sends a `send` frame over its WebSocket to gateway A, which authenticated the connection when it opened.
2. Gateway A forwards it to the message service. The service checks membership, then routes it to the **owner** of the conversation (the one process allowed to assign seq numbers for that conversation; see the ordering deep dive), which checks `client_msg_id` for a duplicate, assigns the next seq, and appends the message to the store with replication.
3. Only after the write succeeds does the service send `sent` with the seq back to the sender through gateway A. The sender's app shows one tick.
4. The router lists the conversation's members and their devices, looks each device up in the session registry, and forwards the message to each online device's gateway (here gateway B), which pushes it down the socket.
5. For devices with no live connection, the router asks the push notification service to wake them through Apple Push Notification service (APNs) or Firebase Cloud Messaging (FCM). The message itself stays in the store until the device syncs.
6. Recipient devices acknowledge receipt; the sender is told "delivered". When the user opens the chat, a `read` frame updates read state and the sender sees "read".

## WebSocket gateways and session routing {#d10-chat-websocket-gateway}

A **WebSocket gateway** is a server whose job is to hold many long-lived client connections, authenticate them, keep them alive, and move frames between them and the rest of the system. **Session routing** is how the system finds, for a given user's device, which gateway currently holds its connection, so a message can be pushed to it. Together they are the part of chat that is genuinely different from ordinary request-response web services, because they are **stateful**: a particular device can be reached only through the one server that holds its socket.

### Why a persistent connection

The server needs to send messages to clients without being asked. The options:

| Technique | How it works | Latency | Cost at 50M users | Notes |
|---|---|---|---|---|
| Short polling | Client asks "anything new?" every few seconds | Up to the polling interval | Enormous: most requests return nothing | Simple; acceptable only for tiny scale |
| Long polling | Request stays open until there is news or a timeout, then the client re-asks | Low | A request per message and per timeout | Works through any proxy; reconnect overhead |
| Server-Sent Events | One long HTTP response streaming events server to client | Low | One connection per client | One direction only; client sends over separate requests |
| WebSocket | HTTP request upgraded to a two-way framed connection | Low | One connection per client | Both directions on one connection; the usual choice |

**WebSocket** (RFC 6455) starts as an HTTP/1.1 request with an `Upgrade: websocket` header; after the server agrees, the same TCP connection carries small framed messages in both directions with a few bytes of overhead each. Mobile apps that are not browsers sometimes use their own protocols over TCP or MQTT, but the architecture is the same: one long-lived connection per device ([[d6-websockets]]).

### What a gateway does, and what it must not do

A gateway:

- **Terminates TLS and authenticates the upgrade.** The token is checked once, when the connection opens, and the device's identity is attached to the connection.
- **Keeps connections alive.** It answers heartbeats, closes connections that stop responding, and tells the registry when devices connect and disconnect.
- **Moves frames.** Inbound frames (`send`, `ack`, `read`) go to the right backend service; outbound frames from the router are written to the right socket.
- **Is otherwise stateless.** It stores no messages and makes no decisions about them. If it crashes, the only loss is the connections, which clients re-establish, and anything in flight is recovered from the store.

Keeping business logic out of gateways is what makes them easy to scale and safe to restart. A gateway that also stored messages would turn each crash into data loss.

Heartbeats exist because a dead connection is often silent: a phone that walks into a lift or loses power never sends a TCP close, and the server's socket looks open for a long time. WebSocket has ping and pong control frames, but the browser JavaScript API does not let page code send pings, so apps usually also send a small application-level `ping` every 20-60 seconds. Mobile carriers' network address translators also drop idle connections after a few minutes, which the heartbeat prevents.

### The session registry and routing

When a device connects, its gateway writes `device_id -> (gateway_id, connection_id, connected_at)` into the **session registry**, a replicated in-memory key-value store sharded by device or user. To deliver a message to Bob, the router reads the entries for Bob's devices and sends the message to each gateway listed. Two common ways to do that last hop:

- **Direct call.** The router calls an internal endpoint on the target gateway (`gw-17: deliver(conn 9, frame)`). Simple and fast; the router needs a connection pool to every gateway.
- **Per-gateway channel.** Each gateway subscribes to its own channel in a pub/sub system, and the router publishes to `gateway:gw-17`. This decouples routers from gateways but adds a hop.

Routing can go wrong in one specific way: **stale entries**. A gateway crashes; its registry entries still point at it until something removes them. The simulation shows the registry at work, including a stale entry:

```js title="gateway-routing.js"
// Session routing: a registry maps each device to the gateway holding its socket.
const registry = new Map();          // deviceId -> { gateway, connId }
const gateways = new Map();          // gateway -> Map(connId -> deviceId)
let nextConn = 1;

function connect(device, gateway) {
  if (!gateways.has(gateway)) gateways.set(gateway, new Map());
  const connId = nextConn++;
  gateways.get(gateway).set(connId, device);
  registry.set(device, { gateway, connId }); // last writer wins: newest connection owns it
  console.log(`connect ${device} -> ${gateway} (conn ${connId})`);
}
function crash(gateway) {
  gateways.delete(gateway);          // sockets die; registry entries become stale
  console.log(`crash   ${gateway}`);
}
function deliver(device, msg) {
  const route = registry.get(device);
  const conns = route && gateways.get(route.gateway);
  if (!conns || conns.get(route.connId) !== device) {
    // Stale or missing route: drop the entry; the device catches up from storage later.
    registry.delete(device);
    console.log(`deliver ${msg} to ${device}: no live socket, left in storage`);
    return;
  }
  console.log(`deliver ${msg} to ${device} via ${route.gateway}`);
}

connect("alice-phone", "gw-1");
connect("bob-phone", "gw-2");
connect("bob-laptop", "gw-1");
deliver("bob-phone", "m1");
deliver("bob-laptop", "m1");
crash("gw-1");
deliver("bob-laptop", "m2");          // registry still points at the dead gateway
connect("bob-laptop", "gw-3");        // client reconnects with backoff, lands elsewhere
deliver("bob-laptop", "m3");
console.log("registry:", [...registry].map(([d, r]) => `${d}@${r.gateway}`).join(" "));
```

```output
connect alice-phone -> gw-1 (conn 1)
connect bob-phone -> gw-2 (conn 2)
connect bob-laptop -> gw-1 (conn 3)
deliver m1 to bob-phone via gw-2
deliver m1 to bob-laptop via gw-1
crash   gw-1
deliver m2 to bob-laptop: no live socket, left in storage
connect bob-laptop -> gw-3 (conn 4)
deliver m3 to bob-laptop via gw-3
registry: alice-phone@gw-1 bob-phone@gw-2 bob-laptop@gw-3
```

What happened:

1. Three devices connect; Bob has two (phone on `gw-2`, laptop on `gw-1`), and message `m1` reaches both through their own gateways.
2. `gw-1` crashes. The registry still says Bob's laptop is on `gw-1`. Delivering `m2` finds no live socket there, so the router drops the stale entry and leaves `m2` in storage, which is always the fallback, since it was written before routing started.
3. The laptop reconnects with backoff and lands on `gw-3`, which overwrites its registry entry. `m3` goes there directly; `m2` arrives when the laptop syncs after its last seq (the ordering deep dive shows that step).
4. The final line shows `alice-phone@gw-1`: a stale entry nobody has tried to use yet. Real registries give entries a time-to-live refreshed by heartbeats, so entries of dead gateways expire on their own within a minute or two.

The **newest connection wins**: if the registry already has an entry for a device and a new connection arrives, the new one replaces it, and the old gateway closes its socket when told. Including the connection ID in the entry lets a gateway ignore a delivery meant for a connection it has already closed.

### Load balancing, deploys and reconnect storms

Connections are long-lived, so load balancing happens once per connection: a layer-4 or layer-7 load balancer picks a gateway when the connection opens ([[d4-l4-vs-l7]]). Because nothing pins a user to a particular gateway, any gateway will do; the registry, not the load balancer, remembers where each device is. This is better than **sticky sessions** keyed by user, which break when a gateway is removed.

Two operational problems are special to connection servers:

- **Deploys.** Restarting a gateway disconnects 200,000 clients. Drain instead: stop accepting new connections, then close existing ones gradually over several minutes with a "reconnect" frame, so clients move to other gateways in a trickle.
- **Reconnect storms.** If a gateway crashes, all its clients reconnect at once; if a whole region's network blips, millions do. Clients must reconnect with **exponential backoff and random jitter** (for example a random delay between 0 and 2^attempt seconds, capped), and gateways must shed connection attempts beyond what they can authenticate per second ([[d7-retry-strategies]], [[d7-load-shedding]]). Without jitter, every client retries at the same moments and the storm repeats.

> [!TIP] Size for a failure, not for the average
> If 250 gateways each hold 200,000 connections and one crashes, its clients spread over the remaining 249, adding about 800 connections each, which is easy. If gateways ran at 95% of their connection limit, the same crash could push neighbours over the limit and cascade. Keep headroom for at least one zone's worth of gateways failing.

```quiz
Q: A team puts message storage inside the gateways: each gateway keeps recent messages for its connected users in memory and writes them to the database every few seconds, to save a network hop. What is the main problem?
- [ ] WebSocket frames are too small to carry messages
- [x] A gateway crash loses messages that were acknowledged but not yet written, and every deploy becomes risky, because gateways now hold state that cannot be rebuilt from clients
- [ ] It forces sticky sessions at the load balancer
- [ ] The session registry can no longer find users
> Gateways should hold only connections, which clients can always re-establish. Buffering acknowledged messages in a gateway's memory breaks the "persist before acknowledge" rule: any crash or restart between the acknowledgement and the flush loses messages users saw as sent. The registry and load balancer are unaffected; the problem is durability.
```

## Message ordering, delivery and read receipts {#d10-chat-ordering-delivery}

**Ordering** means everyone in a conversation sees its messages in the same sequence. **Delivery guarantees** say what happens when networks and servers fail: whether a message can be lost, or shown twice. **Read receipts** tell the sender how far each recipient has got. All three are built on one idea: each conversation has a single, durable, numbered log, and every device keeps track of how far through that log it has got.

### Why timestamps are not enough

The obvious approach is to sort by the time each message was sent. Device clocks are wrong: a phone whose clock is two minutes fast makes its replies appear above the messages they answer. Server timestamps are better but still unsafe: two messages arriving at different servers in the same millisecond have no defined order, and server clocks also drift by milliseconds ([[d4-distributed-time]]). What chat needs is not "real time" but one agreed order per conversation, which a counter provides.

### A sequencer per conversation

Give each conversation a **sequence number** that increases by one with each message. The rule that makes this work: **only one process assigns seq numbers for a given conversation at any moment**. Ways to get that:

- **Partition ownership.** Conversations are hashed to partitions; each partition has one leader (elected via a coordination service or a consensus protocol, see [[d4-leader-election]]), and all sends for those conversations are routed to it. The leader keeps the latest seq in memory and appends to the store. On failover, the new leader reads `last_seq` from the store before accepting writes, and **fencing tokens** stop a deposed leader from writing ([[d4-split-brain-fencing]]).
- **Conditional writes in the database.** Insert seq `n+1` only if it does not already exist (a compare-and-set or lightweight transaction); on conflict, re-read and retry. Simple, but each send pays for a consensus round in the database, and busy groups see retries.

Either way, the store's primary key `(conv_id, bucket, seq)` makes a duplicate seq impossible.

Ordering is **per conversation only**. Two messages in different chats have no relationship, which is what lets the system scale: different conversations go to different owners on different machines. A global order across all chats would need a single global sequencer, which would cap the whole system's throughput.

### Delivery guarantees, step by step

Mobile networks lose packets, connections break mid-frame, and servers crash. The protocol has to make the outcome predictable.

**Sender to server: at-least-once with idempotency.** The client keeps a message in a local outbox until it receives `sent` with a seq. If no acknowledgement arrives within a few seconds, it resends with the same `client_msg_id`. The server keeps a recent map of `client_msg_id -> seq` per conversation; a resend finds the entry and returns the original seq without writing again. So the client may send many times, but the log contains the message once: **effectively-once** from the user's point of view ([[d4-exactly-once-scope]]).

**Persist before acknowledging.** The `sent` acknowledgement goes out only after the message is durably written (replicated to a quorum of replicas). Acknowledging first and writing later is the classic way chat systems lose messages.

**Server to recipient: at-least-once with dedupe and gap repair.** Live pushes can be lost (the socket died a moment before) or duplicated (the server retried). Each device remembers the highest seq it has applied per conversation:

- A message with seq at or below that number is a duplicate and is dropped.
- A message with seq more than one above it reveals a **gap**: the device asks the server for everything after its last seq and applies those in order.
- On reconnect, the device always syncs from its last seq, so anything sent while it was away is fetched from the store.

The simulation shows all of these in one conversation:

```js title="chat-delivery.js"
// Per-conversation ordering, idempotent sends, gap repair and read receipts.
class Conversation {
  constructor() { this.log = []; this.byClientId = new Map(); this.read = new Map(); }
  // The single owner of this conversation assigns sequence numbers.
  send(sender, clientMsgId, text) {
    if (this.byClientId.has(clientMsgId)) return this.byClientId.get(clientMsgId); // retry
    const msg = { seq: this.log.length + 1, sender, clientMsgId, text };
    this.log.push(msg);              // durable append happens before the ack
    this.byClientId.set(clientMsgId, msg);
    return msg;
  }
  after(seq) { return this.log.filter((m) => m.seq > seq); }
  markRead(user, seq) {              // receipts only move forward
    this.read.set(user, Math.max(this.read.get(user) ?? 0, seq));
  }
}

class Device {
  constructor(name) { this.name = name; this.lastSeq = 0; this.shown = []; }
  receive(conv, msg) {
    if (msg.seq <= this.lastSeq) {
      console.log(`${this.name}: drop duplicate seq ${msg.seq}`);
      return;
    }
    if (msg.seq > this.lastSeq + 1) {  // gap: fetch what was missed, in order
      console.log(`${this.name}: gap before seq ${msg.seq}, syncing after ${this.lastSeq}`);
      for (const m of conv.after(this.lastSeq)) this.apply(m);
      return;
    }
    this.apply(msg);
  }
  apply(m) {
    if (m.seq <= this.lastSeq) return;
    this.shown.push(`${m.seq}:${m.text}`);
    this.lastSeq = m.seq;
  }
}

const conv = new Conversation();
const bob = new Device("bob-phone");
const a1 = conv.send("alice", "a-001", "lunch?");
bob.receive(conv, a1);
const a2 = conv.send("alice", "a-002", "12:30 ok?");
const retry = conv.send("alice", "a-002", "12:30 ok?");   // ack was lost; client resends
console.log("retry got seq", retry.seq, "- same message, log length", conv.log.length);
// a2's push to Bob's phone is lost. Bob replies from his laptop; the phone gets a copy.
const b1 = conv.send("bob", "b-001", "yes");
bob.receive(conv, b1);                                     // phone sees seq 3, missed 2
bob.receive(conv, a2);                                     // late duplicate of seq 2
console.log("bob shows:", bob.shown.join(" | "));
conv.markRead("bob", 3);
conv.markRead("bob", 2);                                   // out-of-order receipt ignored
console.log("alice sees bob read up to seq", conv.read.get("bob"));
```

```output
retry got seq 2 - same message, log length 2
bob-phone: gap before seq 3, syncing after 1
bob-phone: drop duplicate seq 2
bob shows: 1:lunch? | 2:12:30 ok? | 3:yes
alice sees bob read up to seq 3
```

Step by step:

1. Alice sends "lunch?" with client ID `a-001`; it gets seq 1 and reaches Bob's phone.
2. Alice sends "12:30 ok?" (`a-002`), which gets seq 2. Her acknowledgement is lost, so her app resends the same client ID. The server returns seq 2 again, and the log still has two messages: no duplicate.
3. The push of seq 2 to Bob's phone is lost. Bob replies from his laptop ("yes", seq 3), and the phone receives seq 3.
4. The phone sees seq 3 while its last seq is 1: a gap. It fetches everything after 1 and applies seq 2 and 3 in order.
5. The delayed original push of seq 2 finally arrives; the phone recognises it as a duplicate and drops it.
6. The phone shows the three messages in order. Bob's read receipts arrive out of order (3, then 2), but read state only moves forward, so Alice sees "read up to 3".

### Receipts: sent, delivered, read

Receipts are high-water marks, not per-message flags:

- **Sent** (one tick): the server acknowledged and stored the message.
- **Delivered** (two ticks): the recipient's device acknowledged receiving up to seq n. The device sends cumulative `ack` frames, so one frame covers many messages.
- **Read**: the user opened the conversation; the device sends `read` with the highest seq displayed. The server stores `read_seq = max(old, new)` and forwards a receipt to the sender's devices.

Because each is one number per user per conversation, storing and forwarding them is cheap. In groups, receipts multiply: a 200-member group generates up to 200 read receipts per message. Systems handle this by sending each member's read position only when it changes, batching receipt frames, and showing group senders an aggregate ("read by 34") computed on demand, rather than pushing every receipt to every member.

### Groups and large channels

For groups up to a few hundred members, **fan-out on write** is right: the message is stored once, and the router pushes it to every online member device. A 500-member group with two devices each is about 1,000 pushes per message, which the router and gateways handle easily.

Broadcast channels with hundreds of thousands of subscribers resemble the celebrity problem in [[d10-news-feed]]: pushing every message to every device is a burst of hundreds of thousands of writes. Such channels switch to **pull on open**: members are told only "channel X has new messages" (or nothing, until they open the app), and fetch the log when they view it. Receipts and typing indicators are usually disabled in them.

```quiz
Q: Two members of a group send messages at the same instant, through gateways in different data centres. What guarantees that all members see the two messages in the same order?
- [ ] Each gateway stamps the message with its own clock, and clients sort by timestamp
- [x] Both sends are routed to the conversation's single owner, which assigns consecutive seq numbers, and every client sorts by seq
- [ ] The message store sorts them by arrival time at each replica
- [ ] Clients agree on the order with each other after receiving both
> Only a single assigner per conversation produces one agreed order. Gateway clocks differ, so timestamps from two gateways can disagree with each other and with arrival order; replicas could also receive writes in different orders. Clients cannot negotiate order among themselves reliably. Seq numbers from one owner give every member the same total order for that conversation.
```

## Presence, offline delivery and multi-device sync {#d10-chat-presence-offline}

**Presence** is the "online" or "last seen" status of a user. **Offline delivery** is how messages reach someone whose app is closed or whose phone was off. **Multi-device sync** keeps a user's phone, laptop and tablet showing the same messages, unread counts and read state. They belong together because all three answer the same question from different angles: what does the system do about a device that is not connected right now?

### Presence from heartbeats

A user is **online** if at least one of their devices has a live connection. The gateway knows when connections open and close, and heartbeats tell it when a silent connection has died. The presence service combines these into a status per user:

- On connect, mark the device present.
- On each heartbeat, refresh its timestamp. If no heartbeat arrives for about three intervals, presume the connection dead.
- On a clean disconnect, wait a short **grace period** before announcing "offline", because mobile connections drop and reconnect constantly (tunnels, lifts, switching from Wi-Fi to mobile data). Without it, a contact's status flickers.

```js title="presence.js"
// Presence from heartbeats, with a grace period so brief drops do not flap.
const HEARTBEAT = 30;       // seconds between client pings on an open connection
const TIMEOUT = 90;         // no ping for 3 intervals: the connection is presumed dead
const GRACE = 20;           // wait this long after a clean disconnect before "offline"

const lastPing = new Map(); // device -> time of last heartbeat or connect
const closedAt = new Map(); // device -> time of a clean disconnect
const shown = new Map();    // user -> status friends currently see
const devicesOf = { bob: ["bob-phone", "bob-laptop"] };

function status(user, now) {
  const online = devicesOf[user].some((d) => {
    if (closedAt.has(d)) return now - closedAt.get(d) < GRACE;   // still in grace period
    return lastPing.has(d) && now - lastPing.get(d) < TIMEOUT;
  });
  return online ? "online" : "offline";
}
function tick(now, note) {
  const s = status("bob", now);
  const changed = shown.get("bob") !== s;
  if (changed) shown.set("bob", s);   // only changes are fanned out to subscribed friends
  console.log(`t=${String(now).padStart(3)}  ${note.padEnd(36)} bob ${s}${changed ? "  <- push" : ""}`);
}

lastPing.set("bob-phone", 0);                     tick(0, "phone connects");
lastPing.set("bob-phone", 30);                    tick(30, "phone heartbeat");
closedAt.set("bob-phone", 40);                    tick(40, "tunnel: socket closes");
closedAt.delete("bob-phone"); lastPing.set("bob-phone", 50);
                                                  tick(50, "reconnects within grace");
lastPing.set("bob-phone", 80);                    tick(80, "phone heartbeat");
                                                  tick(150, "phone silent (battery died)");
                                                  tick(170, "90 s without a ping");
lastPing.set("bob-laptop", 200);                  tick(200, "laptop connects");
```

```output
t=  0  phone connects                       bob online  <- push
t= 30  phone heartbeat                      bob online
t= 40  tunnel: socket closes                bob online
t= 50  reconnects within grace              bob online
t= 80  phone heartbeat                      bob online
t=150  phone silent (battery died)          bob online
t=170  90 s without a ping                  bob offline  <- push
t=200  laptop connects                      bob online  <- push
```

Read the timeline: the socket closes at t=40 in a tunnel but reconnects at t=50 within the 20-second grace period, so Bob's friends never see him go offline. At t=150 the phone has gone silent (no clean close), but only 70 seconds have passed since the last ping, so Bob is still shown online; at t=170 the 90-second timeout expires and the status changes. When the laptop connects at t=200, Bob is online again. Only the three changes (marked `push`) are sent to friends; the other ticks cause no traffic.

The timeout is a trade-off: shorter means faster detection but more false "offline" during brief network trouble and more heartbeat traffic; longer means a user can appear online for a minute or two after their phone dies. Presence is explicitly approximate, so a minute of staleness is acceptable.

**Presence fan-out is the expensive part.** If every status change is pushed to all of a user's contacts, a user with 500 contacts going online causes 500 pushes, and 50 million users toggling a few times an hour adds up to millions of pushes a second. Practical limits:

- Push presence only to contacts who are **currently looking** at something that shows it (the chat list or that conversation). Clients subscribe when a screen opens and unsubscribe when it closes; everyone else asks on demand.
- Batch and rate-limit updates per user, and do not send presence in large groups at all.
- Store **last seen** as a timestamp updated on disconnect, coarsened if privacy settings require ("last seen recently"), and only shown to contacts allowed to see it.

**Typing indicators** are the most ephemeral data in the system: sent only to the other participants' live connections, never stored, and dropped freely under load.

### Offline delivery and push notifications

When a recipient device has no live connection, the message is already safe in the store; what remains is to tell the user. The router hands the push notification service a small notification for each offline device, which sends it through the platform's service: **APNs** for Apple devices and **FCM** for Android. These services have important limits:

- **They are best-effort.** Notifications can be delayed, collapsed (several replaced by the latest), or dropped if the device is off for long. They must never be the only copy of a message.
- **Payloads are small** (about 4 KB on both platforms), so a notification carries a preview or just "new message from Alice", and the app fetches the real content when opened.
- **They need per-device tokens**, which the app registers at login and which expire or change; the service must remove tokens the platform reports as invalid.

So the real offline delivery mechanism is **sync on reconnect**: when the app opens, it asks for everything since its cursor and draws the conversations from that. The notification is only a wake-up call. Notifications are also suppressed for muted conversations, and collapsed per conversation so a busy group produces one notification rather than fifty.

### Multi-device sync

Each device of a user must reach the same state: the same messages, unread counts and read positions. Two approaches:

- **Per-conversation cursors only.** Each device stores its last seq for every conversation and, on reconnect, asks each conversation for newer messages. Simple, but a user in 300 conversations has to ask 300 questions, most answered "nothing new".
- **A per-user change log.** Every event that affects a user (a new message in one of their conversations, a read on another of their devices, joining a group) appends an entry to that user's own log with an increasing **user seq**. Each device keeps one cursor into this log. On reconnect it reads the entries after its cursor, which tell it exactly which conversations changed, and fetches only those.

The simulation shows the change-log approach with two devices:

```js title="device-sync.js"
// Multi-device sync: a per-user change log, and one cursor per device.
const userLog = [];                       // Bob's changes, in order; index + 1 = user seq
function record(change) { userLog.push(change); return userLog.length; }

const devices = { phone: { cursor: 0, unread: {} }, laptop: { cursor: 0, unread: {} } };
function apply(dev, change) {
  const u = dev.unread;
  if (change.type === "msg") u[change.conv] = (u[change.conv] ?? 0) + 1;
  if (change.type === "read") u[change.conv] = 0;   // read on another device clears it here
}
function sync(name) {
  const dev = devices[name];
  const missed = userLog.slice(dev.cursor);         // everything after this device's cursor
  missed.forEach((c) => apply(dev, c));
  dev.cursor = userLog.length;
  console.log(`${name.padEnd(6)} synced ${missed.length} change(s), cursor ${dev.cursor},`,
    "unread", JSON.stringify(dev.unread));
}

record({ type: "msg", conv: "alice" });
record({ type: "msg", conv: "team" });
sync("phone");                                    // phone online
record({ type: "msg", conv: "team" });
record({ type: "msg", conv: "alice" });
record({ type: "read", conv: "alice" });          // Bob reads Alice's chat on the phone
sync("phone");
sync("laptop");                                   // laptop was off all along
record({ type: "msg", conv: "team" });
sync("laptop");
```

```output
phone  synced 2 change(s), cursor 2, unread {"alice":1,"team":1}
phone  synced 3 change(s), cursor 5, unread {"alice":0,"team":2}
laptop synced 5 change(s), cursor 5, unread {"alice":0,"team":2}
laptop synced 1 change(s), cursor 6, unread {"alice":0,"team":3}
```

The phone syncs twice while the laptop is off. The laptop then catches up with a single request (five changes) and arrives at exactly the phone's state, including the fact that Alice's conversation was read on the phone: the `read` event in the log clears the unread count on every device, which is how reading a chat on your phone removes the badge on your laptop. A later message changes only the team count. Every device converges because each applies the same log in the same order, from wherever its cursor was.

Further details:

- **A new device** has cursor 0, but replaying years of change log is wasteful. It instead downloads the recent window of each active conversation (or none, in end-to-end encrypted systems where the server cannot decrypt history), then starts its cursor at the current user seq.
- **The change log is trimmed** after some weeks; a device whose cursor is older than the trimmed point does a full resync of recent conversations instead.
- **Sends from one device** appear on the user's other devices because the sender's own devices are recipients of the message too, through the same router.
- **End-to-end encryption** changes delivery: messages are encrypted separately for every recipient device's key, so a message to a group of 100 users with two devices each is 200 ciphertexts. The server stores and routes opaque blobs and cannot build history for new devices, search messages or moderate content.

> [!WARNING] Do not mark "delivered" from the push notification
> A push notification accepted by APNs or FCM says nothing about the device: it may be off for a week. "Delivered" must come only from the device's own acknowledgement after it has the message.

```quiz
Q: A user reads a conversation on their laptop, but their phone still shows 12 unread messages in it until the user opens that conversation on the phone. Which design change fixes this most directly?
- [ ] Send a push notification to the phone when the laptop reads
- [x] Record the read as an event in the user's change log so every device applies it when it syncs, and push it to the user's online devices
- [ ] Make the phone poll every conversation's read state every minute
- [ ] Store unread counts only on the server and never on devices
> Read position is per user, not per device, so a read on one device is a change every other device must apply. Putting it in the per-user change log means devices pick it up in order, whether online (pushed) or after reconnect (synced). A push notification is best-effort and only wakes the device. Polling every conversation is the cost the change log avoids, and server-only counts would still need to reach the phone's badge.
```

## Scaling and bottlenecks

| Stage | Design | What breaks next |
|---|---|---|
| 1. Start | One server holding WebSockets and writing to one relational database | Connection limit of one server; database write rate |
| 2. Split | Gateways separate from a stateless message service; registry in an in-memory store | Single database cannot take hundreds of thousands of appends per second |
| 3. Partition | Message store partitioned by conversation; owners per partition assign seq; router fans out | Large groups and channels create bursts; presence fan-out traffic |
| 4. Hybrid delivery | Pull for very large channels; presence only to subscribers; batched receipts | Users far from the region see high latency |
| 5. Multi-region | Gateways in every region; each conversation homed in one region | Cross-region conversations add a round trip to the home region |

Specific scaling points:

- **Gateways** scale horizontally; the registry knows where each device is. Size for a zone failure, not the average.
- **Message store** scales by conversation partition. Very busy conversations are still one partition; bucketing by seq range bounds partition size, and the owner's in-memory seq keeps write latency low.
- **Router** is stateless; it caches group membership (invalidated on join or leave) and reads the registry in batches.
- **Multi-region.** Users connect to the nearest region's gateways. Each conversation has a **home region** that owns its seq; a message sent from another region crosses once to the home region and is fanned out from there to recipients' regions. Moving a conversation's home when its members move is a background operation. The alternative, multi-leader writes with merge rules, gives up the single total order ([[d7-multi-region]]).

## Failure handling

**A gateway crashes.** Its clients' sockets die. They reconnect with jittered backoff through the load balancer to other gateways, which update the registry. Messages sent during the gap are already in the store; each device syncs from its cursor on reconnect. Registry entries for the dead gateway expire by TTL, and deliveries that hit them fall back to storage and push notifications.

**The sequencer (conversation owner) fails.** Sends for its conversations fail or wait for a few seconds until a new owner is elected. The new owner reads `last_seq` from the store and continues; fencing prevents the old owner from writing if it was only partitioned, not dead. Clients' outboxes resend with the same client IDs, so nothing is duplicated.

**A message store replica fails.** Writes continue as long as a quorum of replicas acknowledges; reads go to the other replicas. If writes cannot reach a quorum, sends fail visibly (the client keeps the message in its outbox and shows "sending"), which is correct: no acknowledgement without durability.

**The session registry is lost.** Routing cannot find devices, so live pushes stop and messages wait in the store. Gateways re-register all their connections (they know which devices they hold), rebuilding the registry within seconds. During the gap, devices still receive messages through gap detection or periodic sync.

**Push notification provider outage.** Offline users are not woken, but their messages are safe; they arrive when the app opens. Queue notifications with a short expiry rather than retrying forever.

**A huge group becomes very active** (a live event). Fan-out backs up; protect the shared router with per-conversation rate limits on fan-out, drop typing indicators and presence first, and switch the conversation to pull delivery if needed ([[d7-priority-fairness]]).

**A region fails.** Users reconnect to another region. Conversations homed in the failed region cannot accept sends until their ownership moves, which depends on replicated data: with asynchronous cross-region replication, the last few messages may be missing in the new home, so systems either replicate synchronously for the seq log (slower sends) or accept a small loss window and document it ([[d7-rto-rpo]]).

## Trade-offs

| Decision | Option A | Option B | Choose A when | Choose B when |
|---|---|---|---|---|
| Transport | WebSocket | Long polling | Default for apps and modern browsers | Restrictive proxies; very low scale |
| Last hop to gateway | Direct call from router | Per-gateway pub/sub channel | Lowest latency, fewer moving parts | Many router types; want decoupling |
| Seq assignment | Partition owner in memory | Conditional write in database | High send rates, busy groups | Simpler operations, moderate rates |
| Message storage | One log per conversation | Copy into each recipient's inbox | Groups; storage efficiency | Mostly one-to-one; simplest reads |
| Group delivery | Push to all member devices | Pull on open | Groups up to a few hundred | Broadcast channels with huge audiences |
| Presence | Push to subscribed viewers | Push to all contacts | Large contact lists | Small networks |
| Encryption | End-to-end | Server-side encryption at rest | Privacy is a product requirement | Need server search, moderation, history for new devices |

On the module's five axes: WebSockets and in-memory routing give the lowest latency at the cost of stateful operations; a single sequencer per conversation gives strong per-conversation consistency but makes each conversation's throughput depend on one owner; pushing to everyone is fastest but costly for big groups; and the failure behaviour of the whole design rests on one rule, persist before acknowledging, so every failure leaves a recoverable state in the store.

## A 45-minute interview walkthrough

**Minutes 0-5: requirements.** Ask: one-to-one and groups (how large)? Multiple devices per user? Receipts and presence? Media? End-to-end encryption? Scale (users, concurrent connections, messages a day)? State the non-functional requirements: low latency, no loss after acknowledgement, per-conversation order, no duplicates, approximate presence.

**Minutes 5-10: estimates.** "10 billion messages a day is about 120,000 sends a second, 350,000 at peak, and about a million deliveries a second with three devices per message. 50 million concurrent connections at 200,000 per gateway is 250 gateways. Heartbeats every 30 seconds are 1.7 million a second, so they stay inside the gateways. Storage is about 3 TB a day."

**Minutes 10-15: API and data model.** WebSocket frames for send, ack, read and the server's sent and message frames; HTTPS for history, sync and uploads. Messages partitioned by conversation with a seq; read state as a high-water mark; a per-user change log.

**Minutes 15-22: high-level design.** Draw gateways, message service, sequencer, store, router, registry, push service. Walk one message from send to delivered to read, stressing persist-then-acknowledge.

**Minutes 22-40: deep dives.** Gateways and routing (registry, stale entries, reconnect storms, deploys); ordering and delivery (why not timestamps, the sequencer, client message IDs, dedupe and gap repair, receipts); presence and offline (heartbeats, grace periods, subscription-based presence, push notifications as wake-ups, sync cursors). Pick two in depth if time is short, guided by the interviewer.

**Minutes 40-45: failures and wrap-up.** Gateway crash, sequencer failover, registry loss, region failure. Mention large channels and end-to-end encryption as extensions.

At mid-level, a correct message path with persist-before-ack and seq-based ordering is a good result. At senior level, interviewers expect idempotent sends, gap repair, multi-device sync, presence cost control and a clear failure story, raised without prompting.

## Common mistakes

- **Acknowledging before the message is durable.** A crash between the two loses a message the sender saw as sent.
- **Ordering by client timestamps.** Device clocks are wrong; use server-assigned per-conversation seq numbers.
- **Ignoring retries.** Without a client message ID, every lost acknowledgement creates a duplicate.
- **Treating push notifications as delivery.** They are best-effort wake-ups; the store and sync are the delivery mechanism.
- **Putting state in gateways.** Gateways should hold only connections; everything else must survive their restart.
- **Global ordering.** It is not needed and would cap throughput; order per conversation is enough.
- **Pushing presence to every contact on every change.** It dwarfs message traffic; push to subscribed viewers, with grace periods.
- **Forgetting multi-device.** Reads and sends on one device must reach the others; a per-user change log solves it.
- **Reconnecting without jitter.** Synchronised retries turn one gateway failure into repeated storms.

## Interview perspective

**"How do you know which server to send a message to?"** A strong answer describes the session registry, how entries are created and expire, what happens with stale entries, and that the store is the fallback when routing fails.

**"How do you guarantee ordering?"** Per-conversation seq numbers from a single owner, why clocks fail, and how failover keeps the owner unique (leader election and fencing).

**"What if the acknowledgement is lost?"** Client outbox, resend with the same client message ID, server-side dedupe, and why the result is effectively-once.

**"How does a phone that was off for a day catch up?"** Sync from its cursor (per-user change log), then fetch changed conversations; push notifications only to wake it.

**"How would you support a channel with a million members?"** Pull on open, no per-member receipts or presence, rate-limited fan-out of "new activity" hints.

**Follow-ups interviewers push on:** editing and deleting messages (append an edit or delete event with its own seq so all devices apply it in order); end-to-end encryption and what it removes (server search, moderation, history for new devices); message retention and storage tiering for old conversations ([[d5-retention]]); spam and abuse limits on sends ([[d10-rate-limiter]]); typing indicators at scale; cross-region conversations.

> [!INTERVIEW] What a strong answer sounds like
> "The rule I'll design around is persist, then acknowledge. The sender's app keeps the message in an outbox with a client ID until it gets back a seq number; resends with the same ID are deduplicated. Recipients track the highest seq they've applied per conversation, drop anything at or below it, and fetch the gap if they see a jump. So the live push can be lossy and the system is still exactly-once as far as users can see."

## Practice

### Easy: size the connection tier

A workplace chat product expects 8 million concurrent connections at peak. Each gateway server is limited to 150,000 connections, and you want to survive losing one of three availability zones. Heartbeats are every 25 seconds. (1) How many gateways do you need? (2) What heartbeat rate does the fleet handle?

> [!HINT] Approach and solution
> (1) 8,000,000 ÷ 150,000 ≈ 54 gateways to hold the load. To survive a zone loss, the remaining two zones must hold everything: 54 gateways across two zones means 27 per zone, so deploy 27 in each of three zones, 81 in total (each then runs at about two-thirds of its limit normally). (2) 8,000,000 ÷ 25 = 320,000 heartbeats per second, handled inside the gateways.

### Medium: the duplicate and missing messages bug

Users report two problems: sometimes a message appears twice for the recipient, and occasionally a message that the sender saw as sent never arrives. The current design: gateway receives a send, writes it to a queue, acknowledges the sender immediately, and a worker later writes it to the database and pushes it to recipients; clients resend if no acknowledgement arrives in 5 seconds. Diagnose both bugs and fix the design.

> [!HINT] Approach and solution
> Missing messages: the acknowledgement is sent before the database write, and if the queue write is not durable or the worker fails permanently on that message (poison message, dropped by a bug), the message is lost after the sender saw "sent". Fix: acknowledge only after the durable write with seq assignment, or make the durable queue the source of truth and acknowledge after it is replicated. Duplicates: resends after a slow acknowledgement create a second message, since there is no client message ID. Fix: generate a client message ID on the device; the sequencer stores `client_msg_id -> seq` per conversation and returns the original seq for repeats. Also make recipient devices drop seq numbers they have already applied, which covers duplicate pushes from worker retries.

### Hard: design cross-region chat

Users are spread across North America, Europe and Asia. A conversation's members can be anywhere. Requirements: per-conversation order, under 300 ms delivery for members in the same region, no loss of acknowledged messages even if a whole region fails. Design where seq numbers are assigned, how messages travel, and what happens during a region failure.

> [!HINT] Approach and solution
> Give each conversation a home region (for example the creator's, moved later if most members are elsewhere). The home region's owner assigns seq. A sender in another region connects to a local gateway; the message crosses to the home region once (100-200 ms between continents), is sequenced and stored, then fanned out to recipients' regions. Members in the home region get it fast; others pay one more cross-region hop, so place the home region near most members. For "no loss if a region fails", the seq log must be replicated synchronously to at least one other region before acknowledging, which adds a cross-region round trip to each send; alternatively, accept a small loss window with asynchronous replication and state it. On region failure, ownership of its conversations moves to the region holding the synchronous replica; the new owner continues from the replicated last seq, with fencing. Clients reconnect to surviving regions and sync from their cursors.

## Quick revision {#quick-revision}

- Requirements: one-to-one and groups, real-time and offline delivery, history, sent/delivered/read receipts, presence, multi-device, media. Non-functional: low latency, no loss after ack, per-conversation order, no duplicates, approximate presence.
- Estimates (10B messages/day, 50M concurrent, 3 devices/message): ~116k sends/s avg, ~350k peak; ~1M deliveries/s; ~3 TB/day; 250 gateways at 200k connections; 1.7M heartbeats/s; registry ~5 GB.
- Gateways: hold sockets, TLS, auth on upgrade, heartbeats; no business state. Registry: device → gateway + connection ID, TTL refreshed by heartbeats; newest connection wins; stale routes fall back to storage.
- Operations: drain on deploy; jittered exponential backoff on reconnect; headroom for a zone failure.
- Ordering: per-conversation seq from a single owner (partition leader with fencing, or conditional writes); never device clocks; no global order.
- Delivery: client outbox + client message ID (idempotent send); persist before ack; at-least-once push; device drops seq ≤ last, fetches gaps, syncs on reconnect.
- Receipts: high-water marks per user per conversation, monotonic; batched and aggregated in groups.
- Groups: write once, push to members; large channels pull on open.
- Presence: heartbeats, timeout ~3 intervals, grace period on disconnect, push only to subscribed viewers; typing indicators ephemeral.
- Offline: APNs/FCM notifications are best-effort wake-ups (~4 KB payload); sync on open is the delivery.
- Multi-device: per-user change log with one cursor per device; reads propagate as events; new devices get recent windows; E2E encrypts per device.

## Key takeaways {#key-takeaways}

- Chat is built on one rule: write the message durably, with a per-conversation seq, before telling anyone it was sent; every recovery path reads from that log.
- Gateways are stateful only in their connections; a registry routes messages to them, and the store is the fallback whenever routing fails.
- Ordering needs a single assigner per conversation, not clocks, and only per conversation, which is what lets the system scale out.
- Lossy networks are handled by idempotent sends with client message IDs and by devices that deduplicate and repair gaps by seq.
- Presence, receipts and typing indicators are cheap per event but expensive in aggregate; send them only to people who are looking, and let them be approximate.
- Offline and multi-device delivery are the same mechanism: each device syncs from its cursor; push notifications only wake it up.
