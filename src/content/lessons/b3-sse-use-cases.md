---
summary: SSE fits any feature where the server has news and the browser only needs to listen. You will walk through the classic use cases, from notifications and build logs to streamed AI responses, see the design each one needs, and learn to spot the features where SSE is the wrong tool.
difficulty: intermediate
minutes: 30
objectives:
  - Recognise features whose traffic pattern suits SSE
  - Design event types, ids and replay behaviour for a live feed
  - Implement a progress stream for a long-running job and a streamed AI response reader
  - Identify use cases where WebSockets, polling or plain requests fit better
---

## Introduction

[[b3-sse|Server-Sent Events (SSE)]] give the browser a one-way, auto-reconnecting stream of
text from the server. The question this lesson answers is practical: **which features should
use it?** The rule of thumb is short. If the server produces updates on its own schedule, the
client mostly listens, and the data is text (usually JSON), SSE is a strong default. If the
client also sends frequent messages, or the data is binary, look at
[[b3-websockets|WebSockets]] instead ([[b3-sse-vs-websockets]] compares them in detail).

Each use case below is described with the design decisions it forces: what the events look
like, whether missed events must be replayed, and what happens when the stream ends.

## Before you start

- [[b3-sse]] — the event format, EventSource and reconnection with `Last-Event-ID`.
- [[b3-fetch-streaming]] — reading a response body as a stream, needed for AI streaming.
- [[b3-sse-vs-polling]] — the cost argument for streaming instead of asking repeatedly.

## Three questions that decide the design

For any candidate feature, ask:

1. **Does it matter if the client misses an event?** A notification count does not (the next
   event carries the new total); a log line or chat message does. If it matters, give every
   event an `id` and keep a server-side replay buffer.
2. **Does the stream end?** A dashboard feed runs as long as the page is open. A job's progress
   stream finishes when the job does, and the server must tell the client so it can `close()`;
   otherwise EventSource will reconnect forever.
3. **Who may see what?** Streams live for hours. Authorise on connect and filter every event
   by the user's permissions.

## Notifications and activity feeds

A notification bell, "someone commented on your post", "your export is ready". Events are small
JSON objects; the stream is per user and runs as long as the app is open.

```text
event: notification
id: 1842
data: {"id":1842,"kind":"comment","text":"Ana replied to your post","unread":5}
```

Including the **current unread count** in every event makes missed events harmless for the
badge: the next event corrects it. The notification list itself should reload from a normal
API on page load and after a long disconnect, because a replay buffer only covers a short
window. One stream per app (not per component) keeps the connection count down; a
[[b3-shared-workers|SharedWorker]] can share it across tabs.

## Live dashboards, scores and tickers

Metrics, sports scores, stock or crypto prices, delivery tracking on a map. Updates are
frequent and only the **latest value** matters, so replay is usually unnecessary: on reconnect,
the server sends a snapshot of current state, then deltas.

```text
event: snapshot
data: {"cpu":41,"rps":1280,"errors":3}

event: delta
data: {"rps":1312}
```

The server should **coalesce** updates (send at most one per key every 250 ms, say), because
a browser cannot render faster than its frame rate and a slow client would otherwise fall
behind. If a client's socket buffer fills, drop intermediate values instead of queuing them.

## Progress of long-running jobs

Video transcoding, report generation, file imports, CI/CD builds and deployments. The stream
belongs to one job and **ends** when the job does. Build logs need every line, so each carries
an `id` and the server can replay from its log store.

```js
// Client for a job-progress stream (fragment: needs a server and a `ui` object).
const source = new EventSource(`/jobs/${jobId}/events`);

source.addEventListener('progress', (e) => {
  const { percent, stage } = JSON.parse(e.data);
  ui.setProgress(percent, stage);
});

source.addEventListener('log', (e) => ui.appendLog(e.data));

source.addEventListener('done', (e) => {
  ui.finish(JSON.parse(e.data));
  source.close(); // without this, EventSource reconnects after the server ends the stream
});
```

The `done` event is the important design choice. When the server ends the response, EventSource
treats it as a lost connection and reconnects. The client must close the stream itself, or the
server must answer later reconnects with `204 No Content`, which stops EventSource for good.
Doing both is the robust choice.

## Streamed AI responses

Chat interfaces for large language models show the answer word by word. The major LLM HTTP
APIs stream their output as SSE: each event carries a small chunk of text, and a final event
marks the end. Browsers do not use EventSource here, because the request is a `POST` with a
JSON body and often an auth header. Instead they read the response with `fetch` and parse the
event stream themselves, as shown in the EventSource section of [[b3-sse]]. Your own back end
typically calls the model provider and re-streams the chunks to the browser, which keeps the
API key on the server.

These streams are **finite and not resumable** by default: if the connection drops mid-answer,
the client usually shows what it has and offers a retry. Cancelling (the user clicks Stop) is
done with an [[b3-abort-controller|AbortController]], and the server should notice the closed
connection and stop generating to save cost.

## Collaborative and social features

Comments appearing under a live post, "3 people are viewing this document", new messages in a
support chat. These fit SSE for the incoming side, with ordinary `POST` requests for the
outgoing side. Messages need ids and replay; presence counts do not. If the feature grows into
typing indicators, live cursors or game-like interaction, the client starts sending many small
messages and a WebSocket becomes the better fit.

## Cache invalidation and "new version available"

A server can tell open tabs that data they cached is stale ("product 42 changed") so they
refetch, or that a new front-end release is deployed so the page can show a reload banner. The
events are tiny and rare, and losing one is usually acceptable because the page also revalidates
on focus or navigation. This pairs well with client data caches such as those described in
[[b4-data-caching]].

## When not to use SSE

| Situation | Better choice | Why |
|---|---|---|
| Frequent client-to-server messages (games, cursors, typing) | WebSocket | Two-way, no request per message |
| Binary payloads (audio, video, compact binary state) | WebSocket, WebRTC or plain `fetch` | SSE is UTF-8 text; Base64 adds about 33% |
| Data changes rarely and seconds of delay are fine | Polling or refetch on focus | No open connection to run |
| Proxies or platform cannot stream | Long polling | Every response is complete |
| One-off result of a request | Normal request/response | Nothing to push |
| Notifications while the site is closed | Web Push | SSE needs an open page |

## Common mistakes

> [!MISTAKE] Not ending finite streams
> The server finishes a job and ends the response. EventSource reconnects a few seconds later,
> the server starts the stream again, and the client sees the whole log twice. Send a `done`
> event and `close()`, and answer late reconnects with `204`.

- **One EventSource per component.** Ten widgets open ten streams; on HTTP/1.1 that exhausts the
  per-origin connection limit. Open one stream and route events by type.
- **Replaying when only the latest value matters.** Replaying 500 stale prices makes the UI
  flicker; send a snapshot instead.
- **No coalescing.** Sending every metric update to a slow phone makes it fall further behind.
- **Calling a model provider directly from the browser** to stream AI output, exposing the API
  key. Proxy the stream through your server.

## Interview perspective

A typical design question is "build a notification system" or "show build logs live". Strong
answers pick SSE and immediately cover the three questions: replay (ids plus a buffer, or a
snapshot), stream end (done event, `close()`, `204`), and authorisation. At scale, mention
fan-out through pub/sub (see [[d3-notification-service]]) and heartbeats. Good candidates also
say where SSE stops fitting, rather than using it everywhere.

## Practice

1. For a CI build page, design the event types, ids and end-of-stream behaviour. What does the
   server send when a client reconnects with `Last-Event-ID` after the build has finished?
2. Write a dashboard server that coalesces updates per metric to at most four per second.
3. Build a "Stop generating" button for a streamed AI answer using `fetch` and
   `AbortController`, and describe how the server should react.

```quiz
Q: A deployment-progress stream ends when the deployment finishes, and clients see the progress replay from the start a few seconds later. What is the cause?
- [ ] The server did not send a heartbeat
- [x] EventSource treats the ended response as a lost connection and reconnects; the client never closed it
- [ ] The `retry` field was too large
> When an open stream ends, EventSource waits the retry delay and reconnects. A finite stream
> needs a final event that makes the client call `close()`, and ideally a `204` response to any
> late reconnect so EventSource stops for good. Heartbeats and `retry` do not cause replays.
```

```quiz
Q: Why do browser chat UIs usually read streamed LLM output with `fetch` instead of `EventSource`?
- [ ] LLM APIs do not use the SSE format
- [x] The request is a `POST` with a body and headers, which EventSource cannot send
- [ ] EventSource cannot parse JSON
> The streams use the SSE format, but EventSource only issues `GET` requests without custom
> headers or a body. Reading the stream with `fetch` keeps the format and allows the request
> the API needs. EventSource never parses JSON itself; the application does.
```

## Quick revision {#quick-revision}

- SSE fits: server produces updates, client mostly listens, text data.
- Decide per feature: replay needed (ids + buffer) or latest value only (snapshot + deltas); finite or endless; per-user authorisation.
- Notifications: per-user stream, include current counts, reload the list via API after long gaps.
- Dashboards and tickers: snapshot on connect, coalesce updates, drop stale values for slow clients.
- Job progress and logs: ids for every line, `done` event, client `close()`, `204` for late reconnects.
- AI streaming: SSE format over `POST`, read with `fetch`, cancel with `AbortController`, proxy through your server.
- Not SSE: frequent client messages or binary (WebSocket), rare changes (polling), closed site (Web Push), non-streaming platforms (long polling).

## Key takeaways {#key-takeaways}

- Choose SSE by traffic pattern: server-driven, one-way, text.
- Every SSE feature needs explicit answers on missed events, stream end and authorisation.
- Finite streams must be closed deliberately, or EventSource will reconnect and restart them.
- Streamed AI output is the most visible modern SSE use, read with `fetch` because it needs a `POST`.
- Knowing when not to use SSE matters as much as knowing how to use it.
