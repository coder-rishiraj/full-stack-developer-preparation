---
summary: Long polling and SSE both let a server deliver news as soon as it happens, but long polling does it with a chain of separate requests while SSE keeps one response open. You will learn how each works, what each costs in requests, latency and server resources, and when long polling is still the right tool.
difficulty: intermediate
minutes: 30
objectives:
  - Explain how short polling, long polling and SSE each deliver server updates
  - Estimate the request cost of each approach for a given number of clients and update rate
  - Identify the latency and message-loss gaps in long polling and how cursors close them
  - Choose between long polling and SSE for a given environment and feature
---

## Introduction

Before browsers had a standard push API, the only way to hear from a server was to ask it. The
crude way is **short polling**: request `/updates` every few seconds and usually hear "nothing
new". The clever way is **long polling**: make the request, and have the server *hold it open*
until there is news (or a timeout passes), then answer; the client immediately sends the next
request. Long polling powered early web chat and is still used where streaming is not possible.

[[b3-sse|Server-Sent Events (SSE)]] keep the "server answers when there is news" idea but stop
ending the response. One request stays open, and the server writes many events into it. This
lesson compares the two so you can see what SSE improves, and where long polling still earns
its place.

## Before you start

- [[b3-sse]] — the event-stream format and EventSource reconnection.
- [[b3-fetch]] — making requests and handling responses in the browser.
- [[b3-abort-controller]] — cancelling a pending request, which long-polling clients need.

## Three ways to hear about updates

```mermaid title="Short polling, long polling and SSE"
sequenceDiagram
  participant C as Client
  participant S as Server
  Note over C,S: Short polling
  C->>S: GET /updates
  S-->>C: 200 [] (nothing yet)
  C->>S: GET /updates (5 s later)
  S-->>C: 200 [event]
  Note over C,S: Long polling
  C->>S: GET /updates?after=7
  Note right of S: holds request until news
  S-->>C: 200 [event 8]
  C->>S: GET /updates?after=8
  Note over C,S: SSE
  C->>S: GET /events
  S-->>C: id: 8 / data: ...
  S-->>C: id: 9 / data: ...
```

**Short polling** wastes requests when nothing changes and adds up to one full interval of
delay when something does. **Long polling** removes both problems in the common case: the
response goes out the moment news exists, and quiet periods cost one held request per timeout
instead of many. **SSE** goes further: the connection is opened once and every event is a few
bytes written to it.

## How long polling works

A long-polling client is a loop:

```js
// Long-polling loop. `after` is a cursor: the id of the last event we have seen.
async function longPoll(onEvents, signal) {
  let after = 0;
  while (!signal.aborted) {
    try {
      const res = await fetch(`/updates?after=${after}`, { signal });
      if (res.status === 204) continue;          // server timeout, nothing new: ask again
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      const events = await res.json();
      if (events.length) {
        after = events.at(-1).id;
        onEvents(events);
      }
    } catch (err) {
      if (signal.aborted) return;
      await new Promise((r) => setTimeout(r, 2000 + Math.random() * 3000)); // back off
    }
  }
}
```

This is a fragment: it needs a server that implements `/updates`. On the server, a handler
receives the request, checks whether events newer than `after` exist and returns them at once if
so; otherwise it parks the request until an event arrives or a timeout (commonly 20 to 30
seconds, below the idle limits of proxies and load balancers) passes, then returns `204` or an
empty list.

The `after` **cursor** is essential, and it is the part people forget. Between one response
and the next request there is a gap, maybe tens of milliseconds, maybe seconds on a mobile
network. Events created in that gap must not be lost. Because the next request says "everything
after 8", the server returns them on the next round. Without a cursor, long polling silently
drops events. A cursor also handles **batching**: if three events arrived during the gap, one
response delivers all three.

SSE has the same idea built in: event `id`s and the `Last-Event-ID` header are the cursor, sent
by the browser automatically on reconnect. The difference is that SSE needs it only after a
disconnect, while long polling relies on it on every single round trip.

## Comparing the costs

Count the HTTP requests per hour for 10,000 connected clients watching a feed:

```js title="request-cost.js"
// Requests per hour for 10,000 clients watching a feed that changes 12 times an hour.
const clients = 10_000;
const updatesPerHour = 12;
const shortPoll = clients * (3600 / 5);       // poll every 5 s
const longPoll = clients * updatesPerHour;     // one request per delivered update
const longPollIdle = clients * (3600 / 30);    // plus re-polls after 30 s server timeouts
const sse = clients;                           // one request each, held open
console.log('short polling (5 s):', shortPoll.toLocaleString('en-US'));
console.log('long polling, busy feed:', longPoll.toLocaleString('en-US'));
console.log('long polling, idle feed (30 s timeout):', longPollIdle.toLocaleString('en-US'));
console.log('SSE:', sse.toLocaleString('en-US'));
```

```output
short polling (5 s): 7,200,000
long polling, busy feed: 120,000
long polling, idle feed (30 s timeout): 1,200,000
SSE: 10,000
```

These are idealised numbers (SSE also reconnects now and then, and real feeds are bursty), but
the shape is right. Long polling is cheap when updates are rare *and* frequent compared with its
timeout, but every quiet 30 seconds costs a full request, and each request repeats the headers,
cookies, authentication check and routing work. With SSE, those costs are paid once per
connection.

| | Long polling | SSE |
|---|---|---|
| Requests | One per delivery or timeout | One per connection (plus reconnects) |
| Latency after an event | Immediate if a request is parked; otherwise wait for the next request | Immediate |
| High-rate events | Each response ends, client must re-request; batching via cursor | Streamed continuously |
| Message loss between rounds | Prevented only by a cursor | Prevented by `id` + server replay after disconnects |
| Server state | A parked request per client | An open response per client |
| Client code | Loop, cursor, timeout, backoff, abort | `new EventSource(url)` |
| Custom headers, POST | Yes (ordinary `fetch`) | Not with EventSource; yes with `fetch` streaming |
| Works through buffering proxies | Yes: every response is complete | Needs buffering disabled |

**Latency under load** is where long polling hurts most. If events arrive faster than one round
trip, each event waits for the client to send the next request, and the server must buffer in
between. SSE writes each event as it happens.

**Server resources** are similar in kind: both hold one pending request per client, so both need
an event-driven server or cheap threads (virtual threads in Java 21) to scale. Long polling adds
the churn of tearing down and rebuilding request state every round.

## When long polling is still the right choice

- **The network path buffers or breaks streaming.** Some corporate proxies, antivirus products
  and older load balancers hold a response until it is complete. Every long-poll response *is*
  complete, so it gets through where SSE stalls.
- **The platform cannot hold streaming responses**, for example some serverless functions that
  must return a full response, or that bill per second of open connection.
- **Updates are rare and clients few**, and you already have a request/response API: adding
  `?after=` and a wait to an existing endpoint can be less work than a new streaming service.
- **As a fallback.** Libraries such as Socket.IO start with long polling and upgrade to a
  better transport when the path allows it.

Otherwise, for a server-to-client feed in a modern stack, SSE gives lower latency, fewer
requests and simpler client code. See [[b3-ws-vs-http]] for the same comparison against
WebSockets, and [[b6-polling-vs-push]] for how a product team makes the call.

## Common mistakes

> [!MISTAKE] Long polling without a cursor
> The client asks "anything new?" and the server answers with what happened since the request
> arrived. Events created between two requests are never delivered. Always send the id of the
> last event received.

- **Server timeout longer than the proxy's idle timeout.** The proxy kills the parked request
  with a `502`/`504` before your server answers. Keep the long-poll timeout comfortably below
  it.
- **Retrying immediately on error.** A failing server receives a tight loop of requests from
  every client. Back off with jitter, as the loop above does.
- **Confusing long polling with SSE.** Long polling ends each response after delivering data;
  SSE never ends the response.
- **Assuming SSE needs no cursor.** SSE also loses events across a disconnect unless the server
  replays from `Last-Event-ID`.

## Interview perspective

**"Explain long polling and how it differs from SSE."** Long polling: the server holds each
request until data or timeout, the client immediately re-requests, a cursor prevents gaps. SSE:
one request, a never-ending response, many events, automatic reconnection with
`Last-Event-ID`. Point out the per-delivery request overhead and the latency when events arrive
faster than a round trip.

**Follow-up: "Why would anyone still use long polling?"** Hostile proxies, platforms that cannot
stream, and as a universal fallback. Strong answers mention the cursor and the timeout-versus-
proxy rule.

## Practice

1. Redo the cost calculation for 50,000 clients, a feed with 600 updates an hour, and a 25 s
   long-poll timeout. At what update rate does long polling cost about the same as polling
   every 5 seconds?
2. Write the server side of `/updates?after=` in Node.js with an in-memory list of events and
   a set of parked responses that are released when a new event is pushed or after 25 s.
3. Explain, with a timeline, how an event can be lost by a long-polling client that does not
   send a cursor.

```quiz
Q: What does the `after` cursor in a long-polling request protect against?
- [ ] The server sending the same event twice in one response
- [x] Losing events created between one response and the next request
- [ ] The proxy timing out a held request
> Between rounds no request is parked, so the server has nowhere to send new events. With a
> cursor, the next request asks for everything newer than the last id, and the server includes
> the events from the gap. Duplicates and proxy timeouts are separate concerns.
```

```quiz
Q: Events arrive at 20 per second. Why does SSE handle this better than long polling?
- [ ] SSE compresses events and long polling cannot
- [ ] Long polling cannot carry JSON
- [x] Each long-poll response ends, so the client must make a new request before more events can be sent; SSE keeps writing to one open response
> At high rates long polling spends its time on request round trips, adding latency and
> repeated header and auth costs, and must batch events in between. SSE has no round trip per
> event. Both can carry JSON, and both can be compressed.
```

## Quick revision {#quick-revision}

- Short polling: fixed interval, wasted requests, up to one interval of delay.
- Long polling: server parks each request until data or timeout (20–30 s, below proxy idle limits); client re-requests at once; needs a cursor (`?after=id`) or events are lost; back off on errors.
- SSE: one `GET`, response kept open, many events; reconnect with `Last-Event-ID`.
- Cost: long polling pays headers, auth and routing per delivery and per timeout; SSE pays once per connection.
- Latency: long polling adds a round trip whenever events arrive faster than requests; SSE is immediate.
- Long polling still wins where proxies buffer, platforms cannot stream, or as a fallback.

## Key takeaways {#key-takeaways}

- Long polling and SSE both deliver updates as they happen; long polling uses a chain of complete responses, SSE one endless response.
- Long polling is correct only with a cursor, and robust only with timeouts below the proxy's and backoff on errors.
- SSE costs fewer requests, has lower latency under load, and needs almost no client code.
- Every long-poll response is complete, which is why long polling survives networks that break streaming.
