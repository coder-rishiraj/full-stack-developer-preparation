---
summary: A real-time UI keeps a screen in step with changes made elsewhere — new messages, prices, presence — without the user reloading. You will learn how to choose a transport, model the stream as an unreliable channel of deltas on top of a snapshot, keep events ordered and gap-free, show presence and typing honestly, and reconnect without stampeding the server.
difficulty: advanced
minutes: 60
objectives:
  - Compare polling, long polling, Server-Sent Events and WebSocket and choose one for a given product
  - Design a snapshot-plus-deltas client that deduplicates, orders and replays events using sequence numbers
  - Implement presence and typing indicators that expire safely when a client disappears
  - Design reconnection with exponential backoff, jitter and resynchronisation, and explain fan-out costs
  - Explain how connection health should be shown to the user
---

## Introduction

A chat app shows a new message the moment a colleague sends it. A trading watchlist ticks prices several times a second. A shared document shows a coloured cursor moving as someone else types. None of these screens is reloaded by the user; the data arrives on its own. That is a **real-time UI**: a screen that reflects changes made somewhere else, within a delay the user perceives as "now".

The hard part is not opening a connection. A demo that opens a WebSocket and appends every message it receives works on a developer's laptop. In production the same code shows duplicate messages after a retry, drops messages during a two-second network blip, applies an older price after a newer one, shows a user as "online" for an hour after their laptop lid was closed, and, when a server restarts, makes a hundred thousand browsers reconnect in the same second. Real-time frontend design is mostly about those failure cases.

This lesson takes the frontend system design view: what the client owns, what it must demand from the server, and how the UI behaves when the stream is late, broken or out of order. The browser APIs themselves are covered in [[b3-websockets]] and [[b3-sse-vs-websockets]]; here they are building blocks.

## Before you start

- [[b3-websockets]] — what a WebSocket connection is and how it is opened.
- [[b3-sse-vs-websockets]] — the browser-level differences between the two push APIs.
- [[b3-fetch]] — loading the initial snapshot over HTTP.
- [[b4-optimistic-ui]] — showing a user's own action before the server confirms it, which real-time events must not undo.
- [[b6-radio-framework]] — the interview structure these decisions fit into.

## The intuition

Think of a bank account. You can ask for a **statement** (the full balance and recent transactions at a point in time), and you can receive **notifications** ("£20 paid to Café, balance now £480"). Notifications are convenient, but if your phone is off for a day you miss some. You do not then guess the balance; you look at a new statement and carry on from there.

A real-time client works the same way. The **snapshot** — a normal HTTP response — is the statement: complete, authoritative, and tagged with a position ("as of event 1042"). The **stream** carries deltas: small changes that each say what they change and where they sit in order. The client applies deltas on top of the snapshot. When it detects it has missed something, it does not guess: it fetches a fresh snapshot, or asks the server to replay from the last position it knows.

The analogy stops at one point: bank notifications rarely arrive twice or out of order, and stream events often do. The client has to tolerate both. That is the mental model the rest of the lesson builds on: **the stream is an unreliable delta channel, and the snapshot is the recovery point.**

## The shape of a real-time client

Most real-time features share one architecture on the client. A single connection module owns the transport. It parses messages, attaches them to the right subscriptions, and hands them to a store that knows how to merge them. Components never talk to the socket directly; they read from the store and render a connection status that the connection module publishes.

```mermaid title="Client layers for a real-time feature"
flowchart LR
  S["HTTP snapshot (seq 1042)"] --> ST[Store]
  T["Transport (WebSocket / SSE / poll)"] --> CM[Connection manager]
  CM -->|"ordered, deduplicated events"| ST
  CM -->|"status: live / reconnecting / stale"| UI[Components]
  ST --> UI
  UI -->|"commands with client ids"| API["HTTP API or socket"]
```

There are good reasons for this separation. Keeping the transport in one place means swapping SSE for WebSocket, or adding a polling fallback, does not touch components. Merging in the store means a message that arrives on the socket and the same message returned by an HTTP request end up in one place and can be deduplicated. Publishing status separately means the UI can say "Reconnecting…" without each component inventing its own idea of health.

The four nested concepts below each take one part of this picture: choosing the transport, presence and ephemeral signals, keeping events in order, and surviving disconnection at scale.

## Polling vs WebSocket vs SSE {#b6-polling-vs-push}

A real-time UI needs some way for new data to reach the browser. There are four common techniques, and choosing between them is usually the first real-time decision in a design interview. **Polling** means the client asks "anything new?" on a timer. **Long polling** means the client asks, and the server holds the request open until it has something to say. **Server-Sent Events (SSE)** keep one HTTP response open and let the server write events into it. **WebSocket** upgrades a connection into a two-way channel where either side can send messages at any time.

### Short polling

The client sends `GET /messages?after=1042` every few seconds. It is the simplest option: plain HTTP, works through every proxy, uses normal authentication and caching, and needs no special server. Its costs are latency and waste. With a 5-second interval, an update waits on average 2.5 seconds before the client sees it, and most requests return nothing. If 100,000 users poll every 5 seconds, that is 20,000 requests per second, largely empty. Polling is the right answer when updates are infrequent and a few seconds of delay is acceptable: a build status page, an order tracker, a dashboard refreshed every 30 seconds.

### Long polling

The client sends the same request, but the server does not answer until there is news or a timeout (often 20–30 seconds) passes. When a response arrives, the client immediately sends the next request. Latency drops close to the network round trip, and empty responses become rare. The costs are that each waiting request ties up a server connection, there is a short window between one response and the next request where an event must be buffered by the server, and every message still carries full HTTP headers. Long polling was the standard technique before WebSocket was widely supported, and it is still a useful fallback where a network blocks other options.

### Server-Sent Events

SSE uses an ordinary HTTP response with the content type `text/event-stream` that never ends. The server writes text events such as:

```text
id: 1043
event: message
data: {"id":"m9","text":"hello"}

```

In the browser the `EventSource` API reads this stream. SSE has three properties that matter for design. It is **one-way**: server to client only; the client sends its actions with normal `fetch` requests. It **reconnects automatically**: if the connection drops, the browser retries, and it sends the last `id` it received in a `Last-Event-ID` request header, so the server can resume from that point. The server can suggest a retry delay with a `retry:` line. And it is **plain HTTP**, so it passes through proxies and load balancers that understand streaming responses, and cookies are sent as usual.

The limits are real too. Events are UTF-8 text only. `EventSource` cannot set custom request headers, so token authentication usually uses cookies or a short-lived token in the URL (which may then appear in server logs). Under HTTP/1.1, browsers allow only about six connections per origin, and each open SSE stream holds one, so a user with many tabs open can run out; HTTP/2 multiplexes streams over one connection and removes most of this problem.

### WebSocket

A WebSocket starts as an HTTP request with an `Upgrade: websocket` header; once the server agrees, the connection becomes a framed, two-way channel (defined by RFC 6455). Either side can send text or binary messages at any time with only a few bytes of framing per message. That makes it the right choice when the client also sends frequently — collaborative editing, multiplayer games, chat where typing indicators flow both ways — or when binary data matters.

What WebSocket does not give you is just as important. There is no automatic reconnection, no resume position, no built-in request/response correlation, and no message acknowledgement. Your protocol has to add all of these. Stateful long-lived connections also complicate infrastructure: load balancers must support the upgrade and long idle times, deploys have to drain connections, and some corporate proxies interfere with the upgrade. Clients often send periodic heartbeat (ping) messages, because a connection can die silently — a laptop sleeps, a mobile network changes — and the browser may not notice for a long time.

### Choosing

| | Short polling | Long polling | SSE | WebSocket |
|---|---|---|---|---|
| Direction | Client pulls | Client pulls | Server → client | Both ways |
| Typical latency | Up to the interval | About one round trip | About one round trip | About one round trip |
| Reconnect and resume | Natural (each request is new) | Natural | Built in (`Last-Event-ID`) | You build it |
| Data | Any HTTP body | Any HTTP body | UTF-8 text | Text or binary |
| Infrastructure | Plain HTTP | Plain HTTP, held requests | Streaming HTTP | Upgrade, long-lived connections |
| Good fit | Status pages, slow dashboards | Fallback, simple notifications | Feeds, notifications, live scores, AI token streams | Chat, collaboration, games, trading |

A useful rule: start from the direction and frequency of traffic. If the server mostly talks and the client occasionally acts, SSE plus `fetch` is simpler and gets reconnection for free. If both sides talk often, WebSocket earns its extra machinery. If updates are rare and delay is acceptable, polling is cheapest to build and operate. Many products combine them: a WebSocket for an active chat room, and a slow poll for the unread-count badge on other pages.

> [!INTERVIEW] Say what the transport does not solve
> Whichever you pick, follow it with "and on top of that I need ordering, deduplication and resume". Choosing WebSocket is not a design; the protocol on top of it is.

## Presence, Typing & Read Receipts {#b6-presence-typing}

**Presence** is the "who is here" information in a real-time app: the green dot beside a name, the avatars at the top of a shared document, "last seen 5 minutes ago". **Typing indicators** ("Ana is typing…") and **read receipts** ("Seen") are close relatives. All three describe people rather than content, and they share a design problem: a client can vanish without saying goodbye, so the system must never rely on an explicit "I left" message.

### Presence is a lease, not a flag

The naive design sets `online = true` when a socket connects and `false` when it disconnects. It fails whenever the disconnect is never observed: the laptop lid closes, the train enters a tunnel, the browser process is killed. The server keeps a stale `true` forever.

The fix is to treat presence as a **lease** with an expiry. The client sends a heartbeat every N seconds (say 15). The server records "last heard at" and considers the user online only while that time is recent (say within 45 seconds — enough to tolerate a missed heartbeat or two). Nobody ever has to send "offline"; silence is enough. An explicit disconnect can still shorten the wait, but correctness does not depend on it.

On the client, two details matter. Browsers throttle timers in background tabs (Chrome, for example, can limit chained timers in a long-hidden tab to about once per minute), so heartbeats from a hidden tab may arrive late. A design should either give hidden tabs a longer lease or mark them as "away" using the Page Visibility API (`document.visibilityState` and the `visibilitychange` event). And a user with five open tabs is one person: presence should be aggregated per user on the server, not per connection, so closing one tab does not show them as offline.

### Typing indicators

Typing indicators are high-frequency and low-value: losing one does no harm, but sending one per keystroke wastes bandwidth and server fan-out. A good client sends a "typing" signal at most every few seconds while the user types, and the receiving client shows the indicator until it hears again or a timeout passes. A sent message ends typing immediately. Like presence, the indicator must expire on its own, because the "stopped typing" event is exactly the one that goes missing when a tab closes.

```js title="typing.js"
// Typing indicators expire unless refreshed. Time is passed in so the demo is repeatable.
const TYPING_TTL = 5000;

function createTypingTracker() {
  const lastSeen = new Map(); // userId -> timestamp of last "typing" event
  return {
    onTyping(userId, now) { lastSeen.set(userId, now); },
    onMessage(userId) { lastSeen.delete(userId); }, // a sent message ends typing at once
    whoIsTyping(now) {
      for (const [user, t] of lastSeen) if (now - t > TYPING_TTL) lastSeen.delete(user);
      return [...lastSeen.keys()];
    },
  };
}

const typing = createTypingTracker();
typing.onTyping('ana', 0);
typing.onTyping('ben', 1000);
console.log('t=2000', typing.whoIsTyping(2000));
typing.onMessage('ana');
console.log('t=3000', typing.whoIsTyping(3000));
console.log('t=6500', typing.whoIsTyping(6500)); // ben's tab closed: no stop event ever came
```

```output
t=2000 [ 'ana', 'ben' ]
t=3000 [ 'ben' ]
t=6500 []
```

Ana's indicator disappears the moment her message arrives. Ben's disappears after five seconds of silence even though no "stopped typing" event was ever sent. Passing `now` in rather than calling `Date.now()` inside keeps the logic testable; in a component, a timer re-renders the list every second or so.

### Read receipts

Read receipts are different: they are durable, not ephemeral. "Seen" must survive a reload and be correct on every device. The usual model is a per-user, per-conversation **high-water mark**: "user B has read up to message 1042". Because messages are ordered, one number covers everything before it, which is far cheaper than storing a flag per message. The client advances the mark when a message is actually visible (an `IntersectionObserver` on the message list works well) and while the tab is visible, not merely when it arrives. Updates should be batched — send the highest visible id every second or two — and the server must only ever move the mark forward, so a slow, late request cannot move "read up to 1050" back to 1042.

### Privacy and scale

All three features reveal behaviour, so products often let users hide them, and the client must respect that setting before sending, not just when displaying. They also scale badly in large groups: a typing event in a 5,000-member channel fans out to everyone. Common limits are to show presence only for a visible subset (the people in your contact list or the current document), to drop typing indicators beyond a group size, and to summarise ("Several people are typing").

| Signal | Lifetime | Delivery need | Typical rule |
|---|---|---|---|
| Presence | Lease, seconds to minutes | Lossy is fine; must expire | Heartbeat plus TTL, aggregated per user |
| Typing | A few seconds | Lossy is fine; throttle | Send at most every ~3 s, expire after ~5 s |
| Read receipt | Permanent | Must not be lost or go backwards | Monotonic high-water mark, batched |

## Ordering, Gaps & Replay {#b6-event-ordering}

Events in a real-time stream can arrive **out of order**, arrive **twice**, or **not arrive at all**. Out of order happens when messages travel through different servers or when an HTTP response and a socket event race each other. Duplicates happen when anything retries — the server resending after a reconnect, the client receiving its own message both as an HTTP response and as a broadcast. Gaps happen during disconnections. Ordering, gap detection and replay are the techniques that let a client show the correct state anyway.

### Give every event an identity and a position

Two pieces of metadata make this possible. An **event id** (or entity id plus version) lets the client recognise a duplicate. A **sequence number** — increasing by one for each event within a stream, such as a chat room or a watchlist — gives the client an order and, crucially, lets it detect a gap: if the last applied event was 11 and the next to arrive is 13, event 12 is missing. Timestamps cannot do this job. Clocks on different machines disagree, two events can share a millisecond, and a timestamp never tells you that something is missing in between.

The snapshot carries the same position. `GET /rooms/7` returns the messages and `"seq": 1042`, meaning "this includes every event up to 1042". The client then applies only events with `seq > 1042`.

### The client algorithm

For each incoming event: if its sequence is at or below the current position, it is a duplicate and is ignored. If it is exactly the next one, it is applied, and any buffered events that now follow are applied too. If it is further ahead, there is a gap: buffer the event, mark the view as possibly stale, and wait briefly for the missing one. If the missing event does not arrive in time (a second or two), recover by asking the server to replay from the last applied sequence, or by fetching a fresh snapshot.

```js title="ordered-feed.js"
// Applies sequence-numbered events on top of a snapshot.
function createFeed(snapshot) {
  let state = { seq: snapshot.seq, items: new Map(snapshot.items) };
  const buffer = new Map(); // seq -> event, for events that arrived early
  let status = 'live';

  function apply(event) {
    if (event.type === 'upsert') state.items.set(event.id, event.value);
    if (event.type === 'delete') state.items.delete(event.id);
    state.seq = event.seq;
  }

  function receive(event) {
    if (event.seq <= state.seq) return 'duplicate';
    if (event.seq > state.seq + 1) {
      buffer.set(event.seq, event);
      status = 'gap';
      return `buffered (waiting for ${state.seq + 1})`;
    }
    apply(event);
    while (buffer.has(state.seq + 1)) {
      const next = buffer.get(state.seq + 1);
      buffer.delete(next.seq);
      apply(next);
    }
    if (buffer.size === 0) status = 'live';
    return 'applied';
  }

  return { receive, view: () => ({ seq: state.seq, status, items: [...state.items] }) };
}

const feed = createFeed({ seq: 10, items: [['a', 1]] });
console.log(feed.receive({ seq: 11, type: 'upsert', id: 'b', value: 2 }));
console.log(feed.receive({ seq: 11, type: 'upsert', id: 'b', value: 2 }));
console.log(feed.receive({ seq: 13, type: 'delete', id: 'a' }));
console.log(feed.view());
console.log(feed.receive({ seq: 12, type: 'upsert', id: 'b', value: 3 }));
console.log(feed.view());
```

```output
applied
duplicate
buffered (waiting for 12)
{ seq: 11, status: 'gap', items: [ [ 'a', 1 ], [ 'b', 2 ] ] }
applied
{ seq: 13, status: 'live', items: [ [ 'b', 3 ] ] }
```

Walk through it. The snapshot is at 10. Event 11 is next, so it is applied. The same event 11 arrives again (a retry) and is ignored rather than adding `b` twice. Event 13 arrives early; applying it now would delete `a` before event 12 has run, which could be wrong if 12 depended on `a`, so it is buffered and the status becomes `gap` — the UI can show a subtle "updating" hint. When 12 arrives, it is applied, the loop drains 13 from the buffer, and the view is live at 13 with the correct final state. The missing piece in this demo is the timeout that triggers replay if 12 never arrives; in production that is a timer started when the status changes to `gap`.

### Replay and resync

There are two ways to recover from a gap or a reconnect. **Replay** asks the server for events after a position: SSE does this automatically with `Last-Event-ID`; over WebSocket the client sends a message such as `{"type":"resume","after":1042}`. Replay needs the server to keep a recent event log (minutes or hours, often in a store like Redis Streams or Kafka). **Resync** fetches a new snapshot and discards local stream state. It always works but costs more and can cause a visible jump. A good design uses replay when the gap is small and falls back to resync when the server answers "too old, I no longer have those events".

```mermaid title="Recovering after a disconnect"
sequenceDiagram
  participant C as Client (at seq 1042)
  participant S as Server
  C->>S: reconnect, resume after 1042
  alt log still has 1043 onward
    S-->>C: events 1043..1050, then live
  else log trimmed
    S-->>C: "resync required"
    C->>S: GET snapshot
    S-->>C: state as of 1063
  end
```

### Your own actions

The trickiest duplicates involve the user's own writes. With [[b4-optimistic-ui]], a sent chat message appears immediately with a temporary id. Later the server's confirmation arrives over HTTP, and the same message is broadcast back over the socket. Without care, the user sees it twice. The standard fix is a **client-generated id** (a UUID created when the user presses Send) that the server stores and echoes in both the response and the broadcast. The store then recognises all three versions as one message and replaces the optimistic copy with the confirmed one. The same id makes retries safe on the server, which is the [[d4-idempotency]] idea applied to UI commands.

Ordering is also usually needed only per stream, not globally. Messages within one chat room must be ordered; messages in two different rooms need not be. Per-stream sequence numbers are cheap for a server to assign; a single global order for everything is expensive and rarely needed. Collaborative editors go further, merging concurrent edits with operational transformation or CRDTs ([[d10-docs-ot-crdt]]), which is beyond what a simple sequence number solves.

## Reconnect, Backoff & Fan-out {#b6-reconnect-backoff}

Every long-lived connection eventually breaks: Wi-Fi changes, a phone sleeps, a server is redeployed. **Reconnection** is the client's plan for getting back. **Backoff** is the rule for how long to wait between attempts. **Fan-out** is the server-side work of delivering one event to every interested connection, and it is the reason reconnection must be designed carefully: a careless client multiplied by a million users becomes an outage.

### Detecting a dead connection

A WebSocket reports `close` when the browser knows the connection ended, but some failures are silent: the network path disappears and no packet says so. A **heartbeat** solves this: the client (or server) sends a small ping every 20–30 seconds and expects a reply; if none comes within a timeout, it treats the connection as dead and reconnects. The browser's `online` and `offline` events and `navigator.onLine` help as hints — reconnect promptly when `online` fires — but `navigator.onLine === true` only means a network interface is up, not that your server is reachable.

### Exponential backoff with jitter

If every client retried immediately and repeatedly, a server that restarted would be hit by every client at once, fail again under the load, and stay down. This is the **thundering herd**. Two techniques prevent it. **Exponential backoff** doubles the wait after each failure up to a cap (500 ms, 1 s, 2 s, 4 s … 30 s), so a long outage produces few attempts per client. **Jitter** randomises each wait so clients that disconnected together do not retry together. "Full jitter" picks a uniformly random delay between zero and the current ceiling:

```js title="backoff.js"
// Full-jitter exponential backoff. A seeded generator keeps the output repeatable.
function mulberry32(seed) {
  return () => {
    seed |= 0; seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

function backoffDelay(attempt, { base = 500, cap = 30_000, random = Math.random } = {}) {
  const ceiling = Math.min(cap, base * 2 ** attempt);
  return Math.floor(random() * ceiling);
}

const random = mulberry32(42);
for (let attempt = 0; attempt < 8; attempt++) {
  const ceiling = Math.min(30_000, 500 * 2 ** attempt);
  console.log(`attempt ${attempt}: ceiling ${ceiling} ms, wait ${backoffDelay(attempt, { random })} ms`);
}
```

```output
attempt 0: ceiling 500 ms, wait 300 ms
attempt 1: ceiling 1000 ms, wait 448 ms
attempt 2: ceiling 2000 ms, wait 1704 ms
attempt 3: ceiling 4000 ms, wait 2678 ms
attempt 4: ceiling 8000 ms, wait 1398 ms
attempt 5: ceiling 16000 ms, wait 8425 ms
attempt 6: ceiling 30000 ms, wait 8196 ms
attempt 7: ceiling 30000 ms, wait 18742 ms
```

The ceiling grows until it hits the 30-second cap; the actual wait is spread across the whole range. A seeded random generator is used only so the printed output is repeatable; real code passes `Math.random`. Reset the attempt counter only after a connection has stayed healthy for a while (say 30 seconds), not the moment it opens — otherwise a server that accepts and immediately drops connections causes a tight loop. Server hints override the client's guess: honour a `Retry-After` header, an SSE `retry:` value, or a close message that says "try again in 60 s". And when a server rejects the connection for authentication, retrying with the same expired token is pointless; refresh the token first, or stop and ask the user to sign in.

### Resynchronise after reconnecting

Reconnecting the socket is only half of recovery. The client must re-send its subscriptions (the new server process knows nothing about the old ones), resume from its last sequence or resync a snapshot as described in [[b6-event-ordering]], and flush any user commands that were queued while offline — each carrying its client-generated id so the server can ignore ones it already processed.

### Fan-out and connection cost

On the server side, every connected client is a long-lived socket held by a gateway process. When an event happens — a message in a channel with 10,000 members — the system must look up who is subscribed and push to each connection, usually via a pub/sub layer between application servers and gateways ([[d6-websocket-scaling]], [[d5-queue-vs-pubsub]]). The frontend influences this cost more than it seems:

- **One connection per browser, not per tab or per component.** Ten components that each open a socket multiply server load by ten. A single connection manager multiplexes subscriptions. Across tabs, a `SharedWorker` or a leader tab coordinating over `BroadcastChannel` can share one connection.
- **Subscribe to what is on screen.** A chat app subscribes to the open room and a lightweight "unread counts" stream, not to every room's full message flow.
- **Disconnect or downgrade when hidden.** A background tab for a dashboard can close its socket and refetch on `visibilitychange`, which saves server connections at the cost of a refresh when the user returns.
- **Coalesce high-frequency updates.** A price that changes 50 times a second only needs to render about once per frame; the client can keep the latest value and render with `requestAnimationFrame`, and the server can conflate updates per symbol.

### Show connection health

Users need to know when what they see may be out of date. A small, calm indicator works better than a modal: nothing while live, "Reconnecting…" after a second or two of disconnection (not instantly, to avoid flicker on brief blips), and "Offline — changes will be sent when you reconnect" when the outage is long. Data that may be stale can be dimmed or labelled with "Updated 2 minutes ago". Messages the user sent while offline should show a pending state, and a failed one should offer a retry. For assistive technology, announce status changes through a polite live region rather than a focus change.

```mermaid title="Connection states the UI can render"
stateDiagram-v2
  [*] --> Connecting
  Connecting --> Live: open + resumed
  Live --> Reconnecting: close / heartbeat timeout
  Reconnecting --> Live: open + resumed
  Reconnecting --> Offline: several failures or offline event
  Offline --> Reconnecting: online event / user retry
  Reconnecting --> SignedOut: auth rejected
```

## In real systems

A chat product typically loads a room over HTTP with a sequence position, opens one WebSocket per browser, subscribes to the open room, applies deltas with deduplication by message id, and sends messages over HTTP or the socket with a client-generated id. Presence and typing ride on the same socket but are treated as lossy. Notification feeds and live sports scores often use SSE, because traffic is one-way and `Last-Event-ID` gives resume almost free. Streaming responses from AI chat APIs commonly use the `text/event-stream` format for the same reason, though clients often read them with `fetch` streaming rather than `EventSource` so they can send a POST body and headers. Financial UIs coalesce ticks per frame and mark the whole view as stale on a gap. Very large broadcast audiences (a live event with millions of viewers) frequently fall back to short polling against a CDN-cached endpoint, because a cached response served to everyone is cheaper than millions of sockets.

## Trade-offs and alternatives

Push transports reduce latency and wasted requests but add stateful infrastructure, reconnection logic and harder deploys. Polling is stateless and cache-friendly but slow and wasteful at high frequency. Replay from an event log gives smooth recovery but requires the server to retain history; snapshot resync needs no log but costs a full reload and a visible jump. Strict per-stream ordering is cheap; global ordering is expensive and rarely needed. Presence gives social value but costs fan-out and reveals behaviour. The right design often mixes approaches by feature rather than choosing one transport for the whole product.

## Common mistakes

- **Appending every message blindly.** Duplicates after retries and reconnects appear immediately. Deduplicate by id and order by sequence.
- **Assuming the stream is complete.** After a disconnect, events are missing. Resume from a position or resync a snapshot.
- **Opening a connection per component.** Load on the server multiplies and ordering across connections becomes undefined. Use one connection manager.
- **Retrying immediately in a loop, or without jitter.** This creates a thundering herd after every server restart. Use capped exponential backoff with jitter.
- **Relying on "disconnect" or "stopped typing" events.** They are exactly what gets lost. Use leases and timeouts.
- **Letting a broadcast overwrite an optimistic edit.** Match the broadcast to the pending change by client id instead of blindly replacing state.
- **Hiding connection problems.** A frozen screen that looks live destroys trust. Show reconnecting and stale states.

## Interview perspective

A typical prompt is "design the frontend for a chat app" or "a live sports score page". Strong answers make the transport choice quickly and with a reason, then spend time on the protocol: snapshot with a sequence, events with ids and sequences, deduplication, gap detection, replay or resync, client-generated ids for sends, and a connection state the UI renders. Expect follow-ups such as "what happens when the user's laptop sleeps for an hour?" (heartbeat detects death, backoff reconnects, resume fails because the log is trimmed, resync a snapshot, flush queued sends), "how would you scale to a channel with 100,000 members?" (subscribe narrowly, drop or summarise typing, coalesce updates, server-side pub/sub), and "why not just use timestamps for ordering?" (clock skew, ties, and no way to detect gaps).

```quiz
Q: A client applied events up to seq 41 and then receives seq 43. What should it do first?
- [ ] Apply 43 immediately, since newer data is always better
- [x] Buffer 43, mark the view as possibly stale, and wait briefly for 42 before replaying or resyncing
- [ ] Discard 43 and reload the page
> A jump from 41 to 43 means event 42 is missing. Applying 43 first could produce a wrong state if 42 changes something 43 depends on. Buffering keeps 43, a short wait covers simple reordering, and replay or snapshot resync recovers if 42 never arrives. Reloading the page is far more disruptive than needed.
```

```quiz
Q: Why add random jitter to exponential reconnection backoff?
- [ ] It makes each individual client reconnect faster
- [ ] Browsers require it for WebSocket connections
- [x] Clients disconnected by the same event would otherwise retry at the same moments and overload the server together
> Backoff alone spaces one client's attempts, but every client that dropped at the same time follows the same schedule, so attempts arrive in synchronized waves. Jitter spreads them over the interval. It does not speed up any single client, and no browser requires it.
```

```quiz
Q: A notification feed only receives events from the server; users act by clicking buttons that call REST endpoints. Which transport is usually the simplest good fit?
- [ ] WebSocket, because it is the only real-time option
- [x] Server-Sent Events, with actions sent by `fetch`
- [ ] Short polling every 200 ms
> Traffic is one-way, so SSE fits: it is plain HTTP, reconnects automatically and resumes with `Last-Event-ID`. WebSocket also works but adds reconnection and resume logic you must build yourself. Polling every 200 ms would send a huge number of mostly empty requests.
```

## Practice

1. Extend `createFeed` with a gap timer: if the status stays `gap` for 2 seconds, call a `requestReplay(afterSeq)` function you pass in.
2. Design the message shapes (snapshot, event, resume, resync-required) for a live comment thread. Include ids, sequences and client-generated ids.
3. A user has three tabs of your dashboard open. Describe how you would keep one connection and still update all three.
4. Write the copy and timing rules for the connection indicator of a trading app, including what is dimmed when stale.

## Quick revision {#quick-revision}

- Model: HTTP snapshot with a position + stream of deltas; the stream is unreliable, the snapshot is the recovery point.
- Polling: simple, cacheable, slow and wasteful. Long polling: lower latency, held connections. SSE: server → client, text, auto-reconnect with `Last-Event-ID`. WebSocket: two-way, text or binary, you build reconnect, resume and acks.
- HTTP/1.1 allows ~6 connections per origin; many SSE tabs can exhaust it; HTTP/2 multiplexes.
- Every event: id (dedupe) + per-stream sequence (order and gap detection). Timestamps cannot detect gaps.
- Gap: buffer, mark stale, wait briefly, then replay from last seq or resync snapshot.
- Own writes: client-generated id echoed in response and broadcast; replaces the optimistic copy.
- Presence = lease with heartbeat and TTL, aggregated per user. Typing = throttled, expiring, lossy. Read receipts = durable monotonic high-water mark.
- Reconnect: heartbeat to detect death, capped exponential backoff with full jitter, honour server hints, refresh auth, resubscribe, resume, flush queued commands.
- Fan-out: one connection per browser, subscribe to what is visible, coalesce per frame, downgrade hidden tabs.
- UI: live / reconnecting / offline / stale states, delayed to avoid flicker, announced politely.

## Key takeaways {#key-takeaways}

- A real-time UI is a snapshot plus a stream of deltas; correctness comes from ids and sequence numbers, not from the transport.
- Choose the transport by traffic direction and frequency: polling for rare updates, SSE for one-way pushes, WebSocket for frequent two-way traffic.
- Design for duplicates, reordering and gaps from the start, with replay when possible and snapshot resync as the fallback.
- Ephemeral signals such as presence and typing must expire by themselves; durable ones such as read receipts must only move forward.
- Reconnect with capped, jittered exponential backoff and resynchronise afterwards, or one server restart becomes a stampede.
- Always show the user when data might be stale.
