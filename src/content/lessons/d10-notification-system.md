---
summary: Design a notification platform that sends about a billion push, email, SMS and in-app notifications a day for many product teams, delivers one-time passcodes within seconds even during a marketing blast, never spams users who opted out, and survives provider outages without losing or duplicating messages more than it must. The lesson covers requirements, estimates, API, data model and architecture, then goes deep on channels, on priority, retries, dead-letter queues and deduplication, and on preferences, templates and rate limits, with runnable simulations.
difficulty: advanced
minutes: 110
objectives:
  - Gather requirements for a multi-channel notification platform and estimate its throughput, storage and provider cost from stated assumptions
  - Explain how push, email, SMS and in-app delivery work, including device tokens, sender authentication, carrier rules and provider feedback
  - Design priority queues, retries with backoff, dead-letter queues and idempotency so critical messages stay fast and duplicates stay rare
  - Apply user preferences, quiet hours, templates and per-user frequency caps before a notification is sent
  - Walk through provider outages and marketing spikes, and present the design in a 45-minute interview
---

## Introduction

A product sends many kinds of messages: a login code by SMS, a "your order shipped" push notification, a receipt by email, a weekly digest, a badge on the in-app bell. If every team that needs to notify users integrated directly with an SMS provider, an email service and Apple's and Google's push services, each team would rebuild the same retries, templates, opt-outs and delivery tracking, and none would agree on how many messages a user has had today. A **notification system** is the shared platform that takes "tell user 42 that order 9 shipped" from any service and turns it into the right messages, on the right channels, at the right time, respecting what the user asked for.

An everyday picture: a company's post room. Departments drop letters in; the post room checks the address book (is this person still at this address? did they ask not to receive catalogues?), uses the right letterhead, sends urgent letters by courier and catalogues by bulk mail, retries when the courier is closed, and keeps a log of what went out. The analogy holds for the main parts. It stops working on speed and scale: a one-time passcode has to arrive in seconds, and the post room handles tens of thousands of letters a second.

This lesson follows the fixed D10 structure. Its three deep dives are the three nested concepts: the delivery channels, priority and retries with dead-letter queues and deduplication, and preferences, templates and rate limits.

## Before you start

- [[d5-queues]] and [[d5-ack-visibility-dlq]] explain message queues, acknowledgements and dead-letter queues, which carry every notification here.
- [[d4-delivery-semantics]] and [[d4-idempotency]] explain at-least-once delivery and why deduplication is needed.
- [[d7-retry-strategies]] covers exponential backoff and jitter; [[d7-circuit-breakers]] covers stopping calls to a failing provider.
- [[d10-rate-limiter]] designs the per-user rate limits reused for frequency caps.
- [[d6-websockets]] and [[d6-sse]] explain the real-time connections used by in-app notifications.
- [[d10-email-service]] goes deeper into email sending, and [[d3-notification-service]] designs a notification service at class level.

## Requirements

### Functional requirements

1. Product services send a notification request: recipient, template, data, and optionally preferred channels, priority and an idempotency key.
2. Deliver on **push** (iOS, Android, web), **email**, **SMS** and an **in-app inbox**.
3. Respect **user preferences**: per-channel and per-category opt-outs, quiet hours, and legal unsubscribe requirements.
4. Render messages from **templates**, localised to the user's language.
5. **Prioritise**: security codes and alerts ahead of transactional messages ahead of marketing.
6. **Retry** temporary failures, fall back to another channel for critical messages, and record final status per message.
7. Support **scheduled** sends (send at 9:00 in the user's time zone) and **digests** (combine many events into one message).
8. Expose **delivery status** (queued, sent, delivered, opened, failed) to callers and dashboards.

### Non-functional requirements

| Requirement | Target | Why |
|---|---|---|
| Critical latency | One-time passcodes handed to the provider within 1-2 s at p99, even during a marketing blast | A user waiting at a login screen gives up after seconds |
| Throughput | About 1 billion notifications per day; 10× bursts for campaigns and incidents | Campaigns are sent to millions of users at once |
| Reliability | No accepted notification silently lost | Missing a fraud alert or receipt is a real harm |
| Duplicates | Rare, and never for OTPs or payment messages within a retry window | Duplicates annoy users and some cost money |
| Compliance | Opt-outs honoured; marketing consent rules followed per country | Legal requirements and provider rules |
| Isolation | One failing channel or provider does not slow the others | Push outages should not delay email |

## Scale estimates

Assumptions (state them, then let the interviewer adjust):

- 1 billion notifications per day.
- Channel mix: 70% push, 20% in-app only, 9% email, 1% SMS. SMS is kept for codes and critical alerts because of its cost.
- Peak is 10× the average during campaigns.
- Each notification produces about 1 KB of queue message and a 500-byte status record; we keep status for 90 days.

**Throughput.** 1 × 10⁹ / 86,400 ≈ **11,600 per second** on average; **about 116,000 per second** at peak.

**Per channel at peak.** Push 81,000 per second, in-app 23,000, email 10,400, SMS 1,160.

**Queue bandwidth.** 116,000 × 1 KB ≈ 116 MB/s into the queue at peak. With 7 days of retention for replay at the average rate: 11,600 × 1 KB × 86,400 × 7 ≈ 7 TB, or 21 TB with three replicas.

**Status storage.** 1 × 10⁹ × 500 B = 500 GB per day; 90 days ≈ **45 TB**, before replication. This is append-heavy, time-ordered data, which suggests a store partitioned by time (or a wide-column store keyed by user and time) with old partitions dropped whole.

**Workers.** If a push worker makes about 500 provider calls per second (HTTP/2 connections allow many concurrent requests), 81,000 per second needs about 160 push workers at peak. Email and SMS workers are fewer, limited mostly by provider rate limits rather than CPU.

**Cost.** Push and in-app are nearly free per message. Email costs fractions of a cent per thousand at volume. SMS costs on the order of a cent per message in many countries (much more in some), so 10 million SMS per day is roughly $50,000-$100,000 per day. Prices vary by country, provider and contract, so treat this as an order of magnitude; it is why SMS is kept for codes and alerts, and why SMS limits also defend against fraud.

## API

```http
POST /v1/notifications
Idempotency-Key: order-9:shipped
{
  "recipient": { "userId": "u42" },
  "template": "order_shipped",
  "category": "transactional",
  "priority": "normal",
  "channels": ["push", "email"],
  "data": { "orderId": "o9", "carrier": "DHL", "eta": "2024-12-20" },
  "sendAt": null
}

202 Accepted
{ "notificationId": "n_7281044729471631360", "status": "queued" }
```

```http
GET  /v1/notifications/{id}                 → status per channel and attempt
PUT  /v1/users/{id}/preferences              → channel and category opt-ins, quiet hours
GET  /v1/users/{id}/inbox?cursor=...         → in-app notifications, newest first
POST /v1/users/{id}/inbox/read               → mark read, returns new unread count
POST /v1/providers/{provider}/webhooks       → delivery receipts, bounces, complaints
```

Three choices in this API matter. It returns **202 Accepted**, not 200: the platform promises to try, and the work happens asynchronously ([[d6-sync-vs-async-api]]). The **idempotency key** belongs to the business event ("order 9 shipped"), so a caller that retries after a timeout does not create a second notification. And the caller names a **category** (security, transactional, marketing), not only a channel, because preferences and legal rules are defined by category.

## Data model

| Entity | Key fields | Store | Notes |
|---|---|---|---|
| Notification request | id, idempotency key, user, template, category, priority, data, send-at, created-at | Append-only log or wide-column store | Immutable record of what was asked |
| Delivery attempt | notification id, channel, provider, attempt number, status, provider message id, error, timestamp | Time-partitioned store | One row per try; drives status and analytics |
| User preferences | user, per-channel enabled, per-category opt-in, quiet hours, time zone, locale | Relational database, cached | Read on every notification; changed rarely |
| Device / contact | user, channel, address (device token, email, phone), verified, last seen, invalid flag | Relational database, cached | Push tokens churn constantly |
| Template | id, version, channel, locale, subject, body, required variables | Relational database, cached in workers | Versioned so old sends can be explained |
| In-app inbox item | user, notification id, title, body, link, created-at, read-at | Wide-column or relational, partitioned by user | Paginated newest first |
| Idempotency key | key → notification id | In-memory store with TTL (for example 48 hours) | Fast duplicate check at the API |

## High-level design

```mermaid title="Notification platform: accept, decide, queue per channel, send, track"
flowchart LR
  P[Product services] --> API[Notification API]
  API --> IK[("Idempotency keys")]
  API --> RQ[["Request queue"]]
  RQ --> D[Decision service]
  D --> PR[("Preferences, contacts, templates")]
  D --> SCH[Scheduler and digests]
  D --> QH[["High-priority queues"]]
  D --> QL[["Normal and bulk queues"]]
  QH --> W[Channel workers]
  QL --> W
  W --> EXT["Push, email and SMS providers"]
  W --> INB[("In-app inbox")]
  EXT -.webhooks.-> ST[Status service]
  W --> ST
  W --> DLQ[["Dead-letter queues"]]
```

Notice the separation of concerns. The **API** only validates, deduplicates and enqueues, so it stays fast and available even if providers are down. The **decision service** applies everything about the user (preferences, quiet hours, caps, channel choice, template rendering) once, centrally. **Channel workers** only talk to providers, each pool scaled and isolated per channel. **Status** flows back both from workers (sent, failed) and from provider webhooks (delivered, bounced, opened).

One notification, step by step:

1. The order service calls `POST /v1/notifications` with key `order-9:shipped`.
2. The API checks the key in the idempotency store. New: it stores the key with a new notification id, writes the request to the request queue, and returns `202`. Seen: it returns the existing id.
3. The decision service consumes the request, loads the user's preferences, contacts and locale (from cache), drops disabled channels, checks quiet hours and frequency caps, renders the template per channel, and publishes one job per channel to the queue for that channel and priority. If the send is scheduled or quiet hours apply, it hands the job to the scheduler instead.
4. A push worker takes the job, sends it to the push provider over a pooled HTTP/2 connection, and records the attempt.
5. On a temporary error, the worker schedules a retry with backoff; on a permanent error (an invalid device token), it marks the token invalid and stops; after the maximum attempts, it moves the job to the dead-letter queue.
6. Hours later, the email provider's webhook reports "delivered" or "bounced", and the status service updates the attempt record.

### Why each component exists

| Component | Why it exists |
|---|---|
| Request queue between API and decision | Absorbs bursts; the API stays fast; decision logic can be redeployed without losing requests |
| Decision service | One place for preferences, legal rules and caps, so no team bypasses them |
| Separate queues per channel and priority | A slow channel or a campaign backlog cannot delay OTPs or other channels |
| Channel workers | Provider-specific code, connection pools, rate limits and error handling |
| Scheduler | Time-zone-aware sends, quiet-hour deferrals, retries far in the future, digest windows |
| Status service and webhooks | Delivery is confirmed asynchronously by providers, sometimes hours later |
| Dead-letter queues | Failed jobs are kept for inspection and replay instead of being lost or retried forever |

## Email, SMS, push and in-app channels {#d10-notification-channels}

A **channel** is a route a message takes to reach a person: a push notification to a phone or browser, an email, a text message (SMS), or an entry in the product's own in-app inbox. Each channel has its own provider, address format, size limits, cost, speed, failure modes and rules. A notification platform hides those differences behind one API, but its design is shaped by them, so this section explains how each channel actually works.

### Push notifications

A push notification is delivered by the **operating system vendor's push service**, not by your servers directly: Apple Push Notification service (APNs) for iOS and macOS, Firebase Cloud Messaging (FCM) for Android (and optionally iOS), and the browser vendors' push services for web push.

How it works:

1. When the app starts, it asks the operating system for a **device token** (a registration token in FCM terms) and sends it to your backend, which stores it against the user. One user can have many tokens (phone, tablet, laptop browser).
2. To notify, your worker sends an authenticated request to the push service with the token and a small payload (title, body, data). APNs uses an HTTP/2 API authenticated with a signed token (from a `.p8` key) or a certificate; FCM's current HTTP v1 API uses OAuth 2.0 access tokens from a service account (Google retired the older FCM APIs in 2024). Payloads are limited to about 4 KB on both.
3. The push service delivers when the device is online, possibly much later, and may collapse or drop messages for devices offline a long time.

What the design must handle:

- **Token churn.** Tokens change on reinstall, restore or expiry. The push service tells you when a token is no longer valid (APNs responds with HTTP status 410; FCM reports `UNREGISTERED`). That is a **permanent** error: delete or disable the token, do not retry. A platform with hundreds of millions of devices invalidates millions of tokens per day, so this cleanup is continuous.
- **"Sent" is not "seen".** The push service accepting a message does not mean the user saw it. The app can report "displayed" or "opened" events back to measure that.
- **Web push** follows open standards (RFC 8030 for the protocol, RFC 8291 for payload encryption, RFC 8292 for VAPID server identification), with a subscription endpoint per browser instead of a token.

### Email

Email goes from your provider (or your own mail servers) to the recipient's mailbox provider over SMTP. Whether it lands in the inbox depends on **sender reputation** and **authentication**:

- **SPF** lists which servers may send for your domain, **DKIM** signs each message so the receiver can verify it was not altered, and **DMARC** tells receivers what to do when those checks fail and where to send reports.
- Since February 2024, Gmail and Yahoo require bulk senders (thousands of messages a day to their users) to have SPF, DKIM and DMARC, offer **one-click unsubscribe** (RFC 8058) in marketing mail, and keep spam-complaint rates low (Google's published threshold is 0.3%). Requirements like these evolve; check the current rules.
- **Bounces**: a hard bounce (the address does not exist) is permanent, so stop sending to it; a soft bounce (mailbox full, temporary failure) can be retried. **Complaints** (the user clicked "report spam") arrive through feedback loops and must turn off marketing to that address.
- Separate **transactional** and **marketing** mail onto different sending domains or IP pools, so a marketing campaign's complaints cannot hurt the delivery of password resets.

Email is slow (seconds to minutes) and cheap, carries rich content, and is the right channel for receipts, statements and digests. [[d10-email-service]] designs an email service in depth.

### SMS

SMS reaches almost every phone without an app, which makes it the default for one-time passcodes and critical alerts. It is also the most constrained channel:

- **Cost per message**, varying widely by country, which makes SMS a target for **SMS pumping fraud**: attackers trigger codes to premium numbers they profit from. Per-number, per-IP and per-country limits on SMS sends are a fraud control, not only a courtesy.
- **Length**: one segment holds 160 characters in the basic GSM-7 alphabet, or 70 if any character needs Unicode (an emoji or many non-Latin scripts). Longer messages are split into segments of 153 or 67 characters and billed per segment.
- **Registration and consent rules** depend on the country. In the United States, application-to-person messaging over ordinary long numbers requires brand and campaign registration (10DLC), toll-free numbers require verification, and short codes have their own approval process. Users must be able to reply STOP to opt out, which the provider reports to you.
- **Delivery receipts** from carriers are often delayed or missing, so status can stay "sent" without becoming "delivered".

### In-app notifications

The in-app channel is fully under your control: you store the notification in the user's **inbox** and show it in the product. If the user is online, a real-time connection (WebSocket or Server-Sent Events, through a gateway that knows which server holds each user's connection, see [[d6-websocket-scaling]]) pushes it immediately and updates the unread badge. If not, it is there next time they open the app.

Design points: store inbox items partitioned by user, sorted newest first, paginated with a cursor ([[d6-offset-vs-cursor]]); keep the unread count as a counter updated with the inbox rather than counting rows on every page load; sync read state across devices; expire old items. In-app is free and reliable but only reaches active users, so it is often paired with push ("you have a new message" on push, the full content in the inbox).

### Comparing channels

| Channel | Latency | Cost per message | Reach | Content | Main failure modes | Best for |
|---|---|---|---|---|---|---|
| Push | Seconds when online | Near zero | Users with the app and permission | Short (about 4 KB payload) | Invalid tokens, disabled permission, offline device | Timely alerts, re-engagement |
| Email | Seconds to minutes | Very low | Almost everyone with an address | Rich HTML | Spam filtering, bounces, reputation damage | Receipts, statements, digests, marketing |
| SMS | Seconds | High | Nearly every phone | 160 characters per segment | Carrier filtering, missing receipts, fraud, regulation | OTPs, critical alerts |
| In-app | Instant when online | Near zero | Active users only | Rich, interactive | User not active | Activity feeds, non-urgent updates |

### Provider abstraction and failover

Each channel worker talks to providers through an adapter with a common interface (`send(message) → accepted / temporary error / permanent error`). With two providers per channel (two SMS gateways, two email services), the worker can **fail over** when one is degraded, which a circuit breaker per provider detects. Failover is valuable for SMS and email, where third-party providers do have outages; for push, there is only one path to Apple devices (APNs) and one to Google-certified Android devices (FCM), so an outage there can only be waited out, with critical messages falling back to another channel.

```quiz
Q: A push worker receives HTTP 410 from APNs for a device token while sending a shipping notification. What should it do?
- [ ] Retry with exponential backoff, because 410 may be temporary
- [ ] Move the job to the dead-letter queue for an engineer to inspect
- [x] Mark the device token invalid so it is not used again, and do not retry this send to that token
- [ ] Fall back to SMS for this shipping notification
> A 410 from APNs means the token is no longer valid for the app (the app was removed, or the token changed). It is a permanent error, so retrying wastes capacity and never succeeds, and putting it in the DLQ only creates noise: millions of tokens become invalid every day at scale. The right response is cleanup: disable the token. Falling back to SMS for a routine shipping update would be expensive and possibly unwanted; fallback is for critical categories.
```

## Priority, retry, DLQ and deduplication {#d10-notification-priority-retry}

A notification platform carries messages of very different urgency through shared infrastructure, over providers that fail regularly, using queues that deliver each message **at least once**. Four mechanisms make that work: **priority** keeps urgent messages fast when the system is busy, **retries** with backoff turn temporary failures into eventual success, a **dead-letter queue (DLQ)** catches what cannot succeed, and **deduplication** stops retries and redeliveries from reaching the user twice. This section explains each, then shows them together in a simulation.

### Priority: separate lanes, not a field

Putting a `priority` field on messages in one queue does not help much: a worker reading a queue in order still reaches the OTP only after the 5 million campaign messages ahead of it. Real priority needs **separate queues** (or topics) per priority class, and workers that always drain the higher class first, ideally with **dedicated workers** for the critical class so its capacity can never be consumed by bulk work.

A typical set of classes:

| Class | Examples | Latency goal | Treatment |
|---|---|---|---|
| Critical | OTP, security alert, fraud warning | Seconds | Dedicated queue and workers; bypass digests and marketing caps; fallback channel |
| Transactional | Order updates, receipts, mentions | Under a minute | Own queue; normal retries |
| Bulk / marketing | Campaigns, newsletters, recommendations | Minutes to hours | Low-priority queue; throttled to provider limits and reputation; shed first under load |

Bulk sends also need **pacing**: a campaign to 20 million users should be released into the queue at a controlled rate (by the scheduler) rather than all at once, both to stay under provider rate limits and to avoid hitting your own servers with the traffic of 20 million people opening the app at the same minute.

### Retries with backoff

Provider errors fall into two groups, and the worker must classify them:

- **Temporary**: timeouts, connection errors, HTTP 5xx, HTTP 429 (provider rate limit). Retry later.
- **Permanent**: invalid token, hard bounce, invalid phone number, HTTP 400 for a malformed request. Do not retry; record the failure and fix the data.

Retries use **exponential backoff** (1 s, 2 s, 4 s, 8 s...) with **jitter** (a random spread) so thousands of failed messages do not retry in lockstep, and with a cap on attempts and on total age: an OTP that could not be delivered in 2 minutes is useless, while a receipt can be retried for hours. When the provider returns `Retry-After` (with a 429), honour it. A **circuit breaker** per provider stops sending entirely when its error rate spikes, so workers do not waste their capacity on calls that will fail, and lets traffic fail over to a secondary provider.

### Dead-letter queue

After the last attempt, the job moves to a **dead-letter queue** instead of being dropped or retried forever. The DLQ is where engineers look when a template is broken (every send fails to render), a provider rejects a whole category, or a bug produces malformed messages. It needs an owner, an alert on its depth, and a tool to **replay** jobs after the cause is fixed, with care: replaying a day-old OTP or "your table is ready" message helps nobody, so replay should respect each category's expiry.

### Deduplication and idempotency

Duplicates come from three places, and each needs its own defence:

1. **Producer retries.** The order service's call times out after the platform accepted it, and the service sends it again. Defence: the API's **idempotency key**, stored for a window (for example 48 hours); a repeat returns the original notification id.
2. **Queue redelivery.** Queues deliver at least once: a worker that crashes after sending but before acknowledging will see the job again. Defence: record the attempt (keyed by notification id and channel) before acknowledging, check it before sending, and pass an idempotency key to providers that support one.
3. **Event duplication upstream.** The same business event published twice by different code paths with different keys. Defence: derive keys from the business event (`order-9:shipped`), not from a random request id.

No combination of these gives true **exactly-once** delivery to a person. If a worker crashes after the provider accepted a message but before the worker recorded it, and the provider has no idempotency support, a redelivered job sends it again. The mechanisms narrow that window to rare crashes; they do not close it ([[d4-exactly-once-scope]]). For most messages a rare duplicate is acceptable; for a few (a second OTP that invalidates the first), design the message so duplicates are harmless, for example by sending the same code again rather than a new one.

### Hands-on: the crash window

The program delivers one SMS through a queue, with the worker crashing once after the provider accepted the message but before acknowledging the queue. It runs twice: without and with an idempotency key the provider can check.

```js title="crash-window.js"
// At-least-once delivery: a worker crashes after the provider accepted a message but
// before the queue saw the acknowledgement. The message is redelivered. What happens next
// depends on whether the send carries an idempotency key the provider (or we) can check.
function run(useKey) {
  const delivered = [];                       // what reached the user's phone
  const providerSeen = new Set();
  const provider = (msg, key) => {
    if (useKey && providerSeen.has(key)) return 'duplicate-ignored';
    providerSeen.add(key);
    delivered.push(msg);
    return 'accepted';
  };
  const queue = [{ id: 'n42', text: 'Your code is 381920', attempts: 0 }];
  let crashOnce = true;
  while (queue.length) {
    const job = queue[0];                     // read without removing (visibility timeout)
    job.attempts++;
    const r = provider(job.text, `n42:sms`);
    if (crashOnce) {                          // worker dies before acknowledging
      crashOnce = false;
      console.log(`  attempt ${job.attempts}: provider ${r}, worker crashed before ack`);
      continue;                               // the queue redelivers after the timeout
    }
    queue.shift();                            // acknowledge: remove from the queue
    console.log(`  attempt ${job.attempts}: provider ${r}, acked`);
  }
  console.log(`  user received ${delivered.length} SMS`);
}
console.log('without an idempotency key:'); run(false);
console.log('with an idempotency key:'); run(true);
```

```output
without an idempotency key:
  attempt 1: provider accepted, worker crashed before ack
  attempt 2: provider accepted, acked
  user received 2 SMS
with an idempotency key:
  attempt 1: provider accepted, worker crashed before ack
  attempt 2: provider duplicate-ignored, acked
  user received 1 SMS
```

Without a key, the redelivered job is a new send as far as the provider knows, and the user gets the code twice. With a key the provider checks (or a check against our own attempt log, if it was written before the crash), the second attempt is recognised. Where neither exists, the duplicate is the price of not losing messages, which is the right default: a missing fraud alert is worse than a repeated one.

### Hands-on: the whole pipeline

The next simulation runs the platform on a virtual clock (one tick is one second) with a worker pool that sends 2 notifications per second. It includes a producer retry, an opted-out user, a marketing cap of 2 per day, quiet hours, an OTP whose SMS provider times out twice, a push to an invalid token, and an email that keeps failing. Preferences and caps belong to the next section; they appear here so the whole flow is visible in one run.

```js title="notification-pipeline.js"
// A notification pipeline on a virtual clock: dedupe, preferences, priority queues,
// retries with exponential backoff, a dead-letter queue, and per-user frequency caps.
const log = [];
const say = (t, msg) => log.push(`t=${String(t).padStart(2)}s ${msg}`);

const prefs = {
  ana: { email: true, sms: true, push: true, marketing: true, quietHours: [22, 7], tzOffset: 0 },
  ben: { email: true, sms: true, push: true, marketing: false, quietHours: null, tzOffset: 0 },
};
const MARKETING_PER_DAY = 2;

// Provider behaviour: scripted so the run is repeatable.
const providerScript = {
  'sms:n2': ['timeout', 'timeout', 'ok'],      // transient failures, then success
  'push:n4': ['invalid_token'],                 // permanent failure: do not retry
  'email:n5': ['5xx', '5xx', '5xx', '5xx'],     // keeps failing: ends in the DLQ
};
const attemptsSeen = {};
function provider(channel, id) {
  const key = `${channel}:${id}`;
  const n = attemptsSeen[key] = (attemptsSeen[key] ?? 0) + 1;
  return providerScript[key]?.[n - 1] ?? 'ok';
}

const seenKeys = new Set();            // idempotency keys already accepted
const sentMarketing = {};              // user -> count today
const queues = { high: [], low: [] };  // items: { n, readyAt }
const dlq = [];
const MAX_ATTEMPTS = 4;

function accept(t, n) {
  if (seenKeys.has(n.key)) return say(t, `${n.id} duplicate of ${n.key}, dropped`);
  seenKeys.add(n.key);
  const p = prefs[n.user];
  if (!p[n.channel]) return say(t, `${n.id} ${n.user} disabled ${n.channel}, skipped`);
  if (n.kind === 'marketing' && !p.marketing) return say(t, `${n.id} ${n.user} opted out of marketing, skipped`);
  if (n.kind === 'marketing') {
    if ((sentMarketing[n.user] ?? 0) >= MARKETING_PER_DAY) return say(t, `${n.id} over ${n.user}'s marketing cap, skipped`);
    sentMarketing[n.user] = (sentMarketing[n.user] ?? 0) + 1;
  }
  let readyAt = t;
  const hour = Math.floor(n.localHour);
  if (n.kind === 'marketing' && p.quietHours && (hour >= p.quietHours[0] || hour < p.quietHours[1])) {
    readyAt = t + 8;                                 // stand-in for "deliver at 07:00 local"
    say(t, `${n.id} in ${n.user}'s quiet hours, deferred to t=${readyAt}s`);
  }
  const q = n.kind === 'otp' ? 'high' : 'low';
  queues[q].push({ n, readyAt, attempt: 0 });
  say(t, `${n.id} accepted (${n.kind}, ${n.channel}) -> ${q} queue`);
}

function workerTick(t, capacity) {
  for (let used = 0; used < capacity; used++) {
    // High-priority work first; only items whose retry time has come are eligible.
    const q = ['high', 'low'].find((name) => queues[name].some((j) => j.readyAt <= t));
    if (!q) return;
    const idx = queues[q].findIndex((j) => j.readyAt <= t);
    const job = queues[q].splice(idx, 1)[0];
    job.attempt++;
    const result = provider(job.n.channel, job.n.id);
    if (result === 'ok') { say(t, `${job.n.id} sent via ${job.n.channel} on attempt ${job.attempt}`); continue; }
    if (result === 'invalid_token') { say(t, `${job.n.id} ${result}: token removed, no retry`); continue; }
    if (job.attempt >= MAX_ATTEMPTS) { dlq.push(job); say(t, `${job.n.id} ${result} on attempt ${job.attempt}: moved to DLQ`); continue; }
    const backoff = 2 ** (job.attempt - 1);              // 1, 2, 4 seconds
    job.readyAt = t + backoff;
    queues[q].push(job);
    say(t, `${job.n.id} ${result} on attempt ${job.attempt}: retry at t=${job.readyAt}s`);
  }
}

const arrivals = {
  0: [
    { id: 'n1', user: 'ana', kind: 'marketing', channel: 'email', key: 'promo-dec:ana', localHour: 12 },
    { id: 'n2', user: 'ben', kind: 'otp', channel: 'sms', key: 'otp:ben:771', localHour: 12 },
    { id: 'n3', user: 'ben', kind: 'marketing', channel: 'email', key: 'promo-dec:ben', localHour: 12 },
  ],
  1: [
    { id: 'n2b', user: 'ben', kind: 'otp', channel: 'sms', key: 'otp:ben:771', localHour: 12 },  // producer retry
    { id: 'n4', user: 'ana', kind: 'transactional', channel: 'push', key: 'order-9:shipped', localHour: 12 },
    { id: 'n5', user: 'ana', kind: 'transactional', channel: 'email', key: 'order-9:receipt', localHour: 12 },
  ],
  2: [
    { id: 'n6', user: 'ana', kind: 'marketing', channel: 'push', key: 'promo-jan:ana', localHour: 23 },
    { id: 'n7', user: 'ana', kind: 'marketing', channel: 'push', key: 'flash-sale:ana', localHour: 23 },
  ],
};

for (let t = 0; t <= 12; t++) {
  for (const n of arrivals[t] ?? []) accept(t, n);
  workerTick(t, 2);                      // the worker pool sends 2 notifications per second
}
console.log(log.join('\n'));
console.log(`DLQ: ${dlq.map((j) => j.n.id).join(', ')}; still queued: ${queues.high.length + queues.low.length}`);
```

```output
t= 0s n1 accepted (marketing, email) -> low queue
t= 0s n2 accepted (otp, sms) -> high queue
t= 0s n3 ben opted out of marketing, skipped
t= 0s n2 timeout on attempt 1: retry at t=1s
t= 0s n1 sent via email on attempt 1
t= 1s n2b duplicate of otp:ben:771, dropped
t= 1s n4 accepted (transactional, push) -> low queue
t= 1s n5 accepted (transactional, email) -> low queue
t= 1s n2 timeout on attempt 2: retry at t=3s
t= 1s n4 invalid_token: token removed, no retry
t= 2s n6 in ana's quiet hours, deferred to t=10s
t= 2s n6 accepted (marketing, push) -> low queue
t= 2s n7 over ana's marketing cap, skipped
t= 2s n5 5xx on attempt 1: retry at t=3s
t= 3s n2 sent via sms on attempt 3
t= 3s n5 5xx on attempt 2: retry at t=5s
t= 5s n5 5xx on attempt 3: retry at t=9s
t= 9s n5 5xx on attempt 4: moved to DLQ
t=10s n6 sent via push on attempt 1
DLQ: n5; still queued: 0
```

Follow the messages:

- **Priority.** At t = 0 both the marketing email n1 and the OTP n2 are ready; the worker takes the OTP first, from the high queue.
- **Retries.** The OTP's SMS times out twice and is retried at t = 1 and t = 3 (backoff of 1 s, then 2 s), succeeding on the third attempt, 3 seconds after it was requested. In production, the OTP's retries would be shorter and capped by its expiry, and a second SMS provider would take over after the first failure.
- **Deduplication.** At t = 1 the order service's retry of the OTP request (n2b) carries the same key and is dropped.
- **Preferences.** Ben opted out of marketing, so n3 never enters a queue.
- **Permanent error.** The push for n4 hits an invalid token: the token is removed and nothing is retried.
- **Quiet hours and caps.** It is 23:00 for Ana when n6 arrives, inside her quiet hours, so it is deferred until morning (t = 10 in the model) and sent then. n7 is her third marketing message of the day and exceeds the cap of 2.
- **Dead-letter queue.** The receipt email n5 fails four times (at t = 2, 3, 5 and 9, with backoff 1, 2, 4 s) and ends in the DLQ. A real platform would have failed over to a second email provider after the circuit breaker opened, and an engineer would replay the DLQ once the cause was fixed.

### Ordering

Notifications for one user are usually independent, but some sequences must not arrive reversed ("order shipped" before "order confirmed"). Partitioning the queues by user id keeps one user's messages in order within a partition ([[d5-ordering-partitions]]); retries break that order, so ordering-sensitive flows should check state at send time ("is this still the latest status?") rather than rely on the queue.

```quiz
Q: During a campaign, 30 million marketing pushes are queued, and users report that login codes by SMS take 4 minutes to arrive. The OTPs and marketing messages share one queue with a priority field. What is the most effective fix?
- [ ] Add more workers to the shared queue
- [x] Move OTPs to their own queue with dedicated workers that are never used for bulk sends, and pace campaign releases
- [ ] Sort the shared queue by priority before each worker reads it
- [ ] Shorten the OTP retry backoff
> A priority field in a FIFO queue does nothing while 30 million messages sit ahead of the OTP. A separate queue with dedicated capacity makes OTP latency independent of campaign volume, and pacing campaigns keeps the bulk backlog bounded. More workers help a little but are shared with the backlog, so OTPs still wait behind it. Sorting a large distributed queue is impractical. Backoff only affects retries, not the wait before the first attempt.
```

## Preferences, templates and rate limits {#d10-notification-preferences}

Before a notification is sent, the platform has to decide whether it should be sent at all, on which channels, when, and with what words. **Preferences** record what each user agreed to receive and how; **templates** turn a request's data into channel-specific, localised content; **rate limits** (frequency caps) stop the combined output of many teams from overwhelming a user. All three are applied in the decision service, once, so no product team can bypass them.

### Preferences

A user's preferences have three layers, evaluated in order:

1. **Legal and account rules**, which no preference can override: a hard-bounced email address or an SMS number that replied STOP gets no further marketing on that channel; marketing in many jurisdictions needs opt-in consent; security messages may be sent even to users who disabled other categories.
2. **Category and channel choices** the user made: "order updates by push and email", "no marketing email", "mentions in-app only".
3. **Delivery timing**: quiet hours in the user's time zone, digest preferences ("send a daily summary instead of each comment").

Store preferences in a relational table keyed by user, cache them in the decision service (with a short time-to-live, or invalidated on change), and give the user one settings page backed by the same data. Unsubscribe links in emails update the same record; under the United States CAN-SPAM Act, opt-outs from commercial email must be honoured within 10 business days, and many other laws and provider rules expect faster. In practice, process them immediately.

**Quiet hours** need the user's time zone, which should be stored rather than guessed from the server's. A notification arriving in quiet hours is deferred to the scheduler with a send time at the end of the window, unless its category is exempt (security alerts, two-factor codes the user has requested).

### Templates

A **template** separates content from code. A product service sends `template: order_shipped` with data `{orderId, carrier, eta}`; the template service holds the text per channel and locale:

```text
order_shipped / push / en:   "Your order {{orderId}} is on its way with {{carrier}}"
order_shipped / email / en:  subject "Order {{orderId}} has shipped", HTML body with tracking link
order_shipped / sms / de:    "Ihre Bestellung {{orderId}} wurde versandt."
```

Design points:

- **Version templates**, and record the template version on each attempt, so support can see exactly what a user received.
- **Validate data at the API** against the template's required variables, so a missing field fails the request immediately instead of failing every send later.
- **Escape variables** for the target format (HTML for email), so user-provided data cannot inject markup or links.
- **Fit the channel**: the SMS version must fit a segment (and use GSM-7 characters when possible, to keep 160 characters instead of 70); the push version must fit the payload limit.
- **Localise** by the user's locale, with a fallback language when a translation is missing.
- **Render once** in the decision service, or in workers with templates cached in memory; both work, but rendering must not need a database call per message.

### Rate limits and frequency caps

Two kinds of limits apply, protecting different things:

- **Per-user frequency caps** protect the user's attention: at most N marketing pushes per day, at most one "people you may know" email per week, no more than 3 notifications per thread per hour. When many teams send independently, only the platform sees the total. Implement them with the same counters as [[d10-rate-limiter]] (a fixed window per day is fine here), keyed by user, category and channel. When a cap is hit, drop the low-value message or fold it into the next digest.
- **Provider and channel limits** protect your sending reputation and contracts: email providers and mailbox providers throttle senders that ramp up too fast, SMS routes have per-second throughput limits, push services rate-limit per app. These are enforced in the channel workers with token buckets per provider and route.

**Digests** are a frequency cap's friendly form: instead of 30 "someone liked your photo" pushes, collect events for a window (an hour, a day) and send one summary. Implement them in the scheduler: events are appended to a per-user digest bucket, and a timer at the end of the window renders one notification from the bucket.

**Fraud limits** on SMS are separate and stricter: per phone number, per IP address, per country prefix, and a global budget, failing closed when the counter store is unavailable (see [[d10-rate-limit-fail-open]]), because SMS pumping costs money directly.

### Order of decisions

The decision service applies these steps in a fixed order, cheapest and most absolute first:

1. Is the recipient valid and active? (deleted accounts, blocked users)
2. Legal suppressions (hard bounces, STOP replies, missing consent for marketing)
3. User preferences per category and channel
4. Frequency caps and digest routing
5. Quiet hours (defer to the scheduler)
6. Channel selection and fallback order (for example, push first, SMS if no valid push token for critical messages)
7. Template rendering per channel and locale
8. Publish to the channel queue with priority

Recording **why** a notification was not sent ("suppressed: marketing opt-out") is as important as recording sends, because "why didn't I get the code?" is the most common support question.

```quiz
Q: A user opted out of all push notifications, and at 02:00 in their time zone requests a two-factor login code. Their account has a verified phone number. What should the platform do?
- [ ] Nothing, because the user opted out of push and it is within quiet hours
- [ ] Defer the code until quiet hours end at 07:00
- [x] Send the code by SMS immediately: security codes the user just requested are exempt from quiet hours and go on an allowed channel
- [ ] Send the code by push anyway, because security messages override all preferences
> The user is actively waiting for the code, so quiet hours, which exist to avoid unsolicited interruptions, do not apply, and deferring it would block their login. The push opt-out is a real preference and SMS is available, so use SMS. Overriding an explicit channel opt-out is unnecessary when an allowed channel exists. Sending nothing locks the user out.
```

## Scaling and bottlenecks

| Bottleneck | Symptom | Mitigation |
|---|---|---|
| Campaign bursts | Queue depth in the millions | Pace releases from the scheduler; separate bulk queues; autoscale bulk workers on lag |
| Preference and contact lookups | Decision service latency, database load | Cache per user; batch lookups for campaigns; precompute audience lists |
| Provider rate limits | 429s from providers, retries piling up | Token buckets per provider in workers; multiple accounts or providers; honour `Retry-After` |
| Hot users | One user receiving thousands of events (a celebrity's likes) | Aggregate into digests; per-user caps; never fan out one push per event |
| Status writes | 1 billion attempt records per day | Time-partitioned store; batch writes; drop old partitions whole |
| In-app inbox reads | Large inboxes, frequent unread-count polling | Cursor pagination; maintained unread counters; push count updates over the real-time connection |
| Webhook storms | Providers post millions of delivery receipts | Webhook endpoint only verifies the signature and enqueues; a consumer applies updates in batches |

A useful evolution narrative for interviews:

1. **Synchronous send in the request thread.** The order service calls the email provider directly; a slow provider makes checkout slow, and failures are lost.
2. **A queue and workers.** Asynchronous, retried, but one queue: campaigns delay codes, and retries create duplicates.
3. **Priority queues, idempotency keys, preferences and templates in a central decision service, provider webhooks for status.** The main design of this lesson.
4. **Multiple providers with failover, digests, multi-region queues, send-time optimisation.** What very large platforms add.

## Failure walkthroughs

### The SMS provider goes down during peak login traffic

1. SMS workers see timeouts and 5xx errors; retries start with short backoff (OTPs have a short expiry).
2. Within seconds, the circuit breaker for the provider opens; new OTP jobs go to the secondary SMS provider.
3. If there is no secondary, the platform falls back by policy: an OTP can go by email or to an authenticator-app prompt if the user has one, and the login page tells the user where the code was sent.
4. Bulk SMS (rare) waits in its queue; it is not worth failing over.
5. When the provider recovers, the breaker half-opens, probes, and traffic returns gradually. Expired OTP jobs in the DLQ are discarded, not replayed.

### APNs is unreachable for 20 minutes

There is no alternative path to iOS devices. Push jobs accumulate with retries; the queue grows by about 81,000 × 60% (an assumed iOS share) per second at peak. Workers must not retry in a tight loop: the circuit breaker opens and jobs wait. Critical iOS notifications fall back to SMS or email by policy. When APNs returns, workers drain the backlog at their maximum rate, and messages whose time-to-live has passed (a "your driver is arriving" push from 20 minutes ago) are dropped rather than sent late.

### The decision service has a bug and renders every email with an empty body

1. Email workers send broken emails. Some providers reject them (permanent errors), and the error rate alert fires.
2. Operators pause the affected template (a template kill switch) and roll back the decision service.
3. Jobs that failed are in the DLQ; jobs that were sent broken cannot be recalled. Replaying from the request log, filtered by the affected time range and template, re-renders and resends where it is still useful, with idempotency keys including the template version so the corrected sends are not treated as duplicates of the broken ones.

### A product team accidentally sends a campaign twice

If the second send uses new idempotency keys (generated per request), deduplication cannot help. Defences: the campaign tool generates keys from the campaign id and user id, so a repeated campaign run produces the same keys; and per-user marketing caps bound the damage even when keys differ.

## Trade-offs and alternatives

| Decision | Option A | Option B | Latency | Consistency / correctness | Cost and complexity | Failure behaviour | Choose A when... |
|---|---|---|---|---|---|---|---|
| Delivery guarantee | At-least-once with dedup | At-most-once (no retries) | A: retries add delay for failures | A: rare duplicates; B: losses | A: dedup store and keys | A survives provider failures; B drops on them | Losing a message is worse than repeating it, which is most of the time |
| Queue technology | Log-based stream (Kafka-like), partitioned by user | Traditional queue with per-message ack and DLQ (SQS/RabbitMQ-like) | Similar | A: ordering per partition, replay; B: easier per-message retry and DLQ | A: retries need extra topics; B: simpler semantics | Both durable | You need replay and very high throughput; otherwise B is simpler for retries |
| Priority | Separate queues and workers per class | One queue with priority field | A protects critical latency | Same | A: more queues to run | A isolates; B lets bulk starve critical | Any critical class exists |
| Rendering | Central decision service | Each producing team renders | Same | A: consistent templates and rules | A: one more service | A is a shared dependency | Many teams send notifications |
| Build or buy | Own platform over providers | A customer-engagement SaaS | Similar | A: full control | A: engineering cost; B: per-message fees and lock-in | B depends on the vendor | Volume is high or requirements are unusual |

## In real systems

- **Large consumer apps** run internal notification platforms that every team uses, with central preference management, per-category settings pages and digest systems; several have written about notification volume and ranking ("which notification is worth sending at all").
- **Cloud providers** offer building blocks: managed queues with DLQs, managed email sending, SMS sending, and push fan-out services, which many teams compose instead of building every piece.
- **Mailbox providers' sender rules** (authentication, one-click unsubscribe, complaint thresholds) and **carrier registration** for SMS have become stricter over time; a platform needs owners for deliverability and compliance, not only for code.

Provider APIs, limits and rules change; verify current documentation for each provider rather than relying on numbers in this lesson.

## Common mistakes

1. **Sending synchronously from the request path.** Provider latency and outages become your outage. Accept with `202` and queue.
2. **One queue for everything.** Campaigns delay codes. Separate queues and capacity by priority.
3. **Retrying permanent errors.** Invalid tokens and hard bounces never succeed; retrying wastes capacity and, for email, hurts reputation.
4. **Random idempotency keys.** A key generated per HTTP request does not catch a retried business event. Derive keys from the event.
5. **Claiming exactly-once delivery.** It does not exist end to end; say at-least-once with deduplication, and design duplicates to be harmless where it matters.
6. **Ignoring preferences and law.** Missing opt-outs, unsubscribe links or consent records cause legal risk and provider bans.
7. **Server time for quiet hours.** Use the user's time zone.
8. **Unbounded SMS.** No per-number limits invites SMS pumping fraud.
9. **Replaying a DLQ blindly.** Old OTPs and time-sensitive messages should expire, not be delivered hours late.

## Interview perspective

### A 45-minute walkthrough

| Time | Phase | What to say and draw |
|---|---|---|
| 0-5 min | Clarify | Channels, volume, which messages are critical, preference and compliance needs, scheduling and digests, status tracking, single or multi-region |
| 5-10 min | Requirements and estimates | 1 billion per day: 11.6k/s average, about 116k/s peak; channel mix; SMS cost; status storage 45 TB for 90 days |
| 10-15 min | API and data model | `POST /notifications` returning 202 with an idempotency key and category; preferences, contacts, templates, attempts, inbox |
| 15-22 min | High-level design | API → request queue → decision service → per-channel priority queues → workers → providers; webhooks → status. Walk one notification |
| 22-35 min | Deep dives | Priority lanes and pacing; retry classification, backoff, circuit breakers, DLQ; dedup at three layers and why exactly-once is impossible; preferences, quiet hours, caps and digests |
| 35-42 min | Failures and scale | Provider outage with failover and fallback; APNs outage; campaign burst; hot users; webhook storms |
| 42-45 min | Wrap up | Trade-offs, metrics (end-to-end latency by class, delivery rate by channel, DLQ depth, suppression reasons), evolution |

### Questions and follow-ups

- **"Why not call the provider directly?"** Latency, failures, retries, rate limits, and the need for central preferences and caps.
- **"How do you ensure an OTP arrives fast during a campaign?"** Separate queue and workers, pacing, fallback provider, short retry budget.
- **"How do you avoid duplicates?"** Idempotency keys from business events at the API, attempt records before acknowledging, provider idempotency where offered; at-least-once is the guarantee.
- **"How would you build the in-app inbox?"** Per-user partitioned storage, cursor pagination, unread counters, real-time updates over WebSockets, read-state sync.
- **"How do you build digests?"** Per-user buckets in the scheduler, window timers, rendering one summary, and caps that route overflow into digests.
- **"How do you track delivery?"** Attempt records from workers, provider webhooks verified by signature, an append-only status store, and funnel metrics.

**Strong signals:** treating priority as separate capacity, classifying errors as temporary or permanent, precise language about at-least-once delivery, and including compliance (unsubscribe, consent, STOP). **Mistakes that cost candidates:** a single queue for all messages, no preference checks, no failure plan for providers, and promising exactly-once delivery.

```quiz
Q: Estimate the SMS volume and cost. A platform sends 400 million notifications per day; 2% are SMS, and the average SMS is 1.3 segments. If one segment costs $0.008 on average, what is the approximate daily SMS cost?
- [ ] About $64,000
- [x] About $83,000
- [ ] About $3,200
- [ ] About $830,000
> 400 million × 2% = 8 million SMS. 8 million × 1.3 = 10.4 million segments. 10.4 million × $0.008 = $83,200 per day. $64,000 forgets that long or Unicode messages are billed per segment. The other options are off by a factor of about 25 or 10. Numbers like this are why platforms keep SMS for codes and alerts and add per-number fraud limits.
```

## Practice

### Easy: classify and route

For each request, give the category, priority class, channels and any special handling: (a) a password-reset link requested by the user; (b) "Ana commented on your photo" at 01:00 local time; (c) a monthly newsletter to 12 million users; (d) "Your card was charged $1,250 in another country", flagged as possible fraud.

> [!HINT] Hint
> Ask who asked for the message, how quickly it loses value, and what happens if it is missed or arrives twice.

**Solution.** (a) Security/transactional, critical priority, email (where the link must go), exempt from quiet hours and marketing caps, short expiry, idempotency key per reset request. (b) Social activity, normal priority, in-app always; push deferred until quiet hours end, or folded into a digest if more comments arrive; respects per-user caps. (c) Marketing, bulk priority, email only to opted-in users with one-click unsubscribe, paced over hours at the provider's and reputation's safe rate, sent from the marketing domain or IP pool. (d) Security alert, critical, push and SMS (and email), exempt from quiet hours, with fallback if push fails; duplicates are acceptable, loss is not.

### Medium: size the push workers and queue

Peak push traffic is 90,000 per second. Each worker holds 20 HTTP/2 connections to the push service, each connection supports up to 50 concurrent requests, and a request takes 40 ms on average. (1) How many requests per second can one worker send at most? (2) How many workers are needed with 40% headroom? (3) If the push service is unavailable for 15 minutes at peak, how large does the backlog grow, and how long does it take to drain if workers can run at their maximum rate and new traffic continues at peak?

> [!HINT] Hint
> Use Little's law: throughput = concurrency / latency. For the drain, compare the fleet's maximum rate with the incoming rate.

**Solution.**

1. Concurrency per worker = 20 × 50 = 1,000 requests in flight; throughput = 1,000 / 0.040 s = 25,000 per second, if CPU and the push service allow it. In practice, the push service's per-connection limits and CPU often cap this lower; assume 10,000 per second for planning.
2. With 10,000 per worker: 90,000 / 10,000 = 9 workers at full load; with 40% headroom, 90,000 × 1.4 / 10,000 ≈ 13 workers.
3. Backlog: 90,000 × 900 s = 81 million jobs. Draining: 13 workers × 10,000 = 130,000 per second capacity against 90,000 per second incoming, a surplus of 40,000 per second. 81 million / 40,000 ≈ 2,025 s, about 34 minutes. Most of that backlog is time-sensitive; dropping messages past their time-to-live shortens the drain considerably, and autoscaling workers during the drain shortens it further.

### Hard: design the in-app inbox and unread counts

The in-app inbox serves 50 million daily active users. Each receives on average 20 inbox items per day; heavy users receive 5,000. The app shows an unread badge on every screen and the newest 30 items when opened. Items older than 90 days are deleted. Read state must sync across a user's devices within seconds. Design storage, the unread count, real-time updates and retention.

> [!HINT] Hint
> Compute the write rate and storage first. Then avoid counting unread rows on every screen view, and think about how a mark-as-read on one device reaches the others.

**Solution.**

1. **Volume.** 50 million × 20 = 1 billion items per day ≈ 11,600 writes per second on average, perhaps 50,000 at peak. At about 300 bytes per item, 300 GB per day; 90 days ≈ 27 TB before replication.
2. **Storage.** A wide-column store (or sharded relational tables) keyed by `user_id` as partition key and a time-ordered item id (for example a Snowflake-style id, see [[d10-unique-id]]) as clustering key, descending. The newest 30 items are a single partition read. Heavy users' partitions grow large; bucket the partition by month (`user_id, month`) so no partition grows without bound.
3. **Retention.** With time-bucketed partitions, deleting a 90-day-old month is one partition drop rather than millions of row deletes (and tombstones); alternatively use a TTL with time-window compaction.
4. **Unread count.** Keep a per-user counter in an in-memory store: increment when an item is added, decrement on mark-read, set to zero on "mark all read". Persist a "last read" marker (the newest item id the user has seen) in the database as the source of truth, so the counter can be rebuilt by counting items newer than the marker if the cache is lost. Many products cap the displayed number ("99+"), which also bounds the rebuild work.
5. **Real-time.** Users online hold a WebSocket or SSE connection to a gateway; a presence registry maps users to gateway servers. When an item is added or read state changes, publish an event to the gateways holding that user's connections, which push the new item or new count to every device.
6. **Read sync.** Mark-as-read on one device writes the marker and decrements the counter, then publishes "read up to X" to the user's other connections; offline devices fetch the marker on reconnect.
7. **Push pairing.** For users not online, the decision service may also send a push ("3 new comments") subject to caps; tapping it opens the inbox, which is the source of truth.

## Quick revision {#quick-revision}

- A notification platform accepts requests from all services (202 Accepted, idempotency key, category), decides once (preferences, caps, quiet hours, channel, template), queues per channel and priority, and sends through provider adapters, with status from workers and webhooks.
- Estimates: 1 billion per day ≈ 11.6k/s average, about 116k/s at 10× peak; status storage about 500 GB per day; SMS cost dominates, so SMS is for codes and alerts.
- Push: device tokens via APNs or FCM; token churn; HTTP 410 / `UNREGISTERED` mean delete the token; about 4 KB payloads; "sent" is not "seen".
- Email: SPF, DKIM, DMARC; bulk-sender rules (one-click unsubscribe, low complaint rate); hard versus soft bounces; separate transactional and marketing reputation.
- SMS: costly, segments of 160 GSM-7 or 70 Unicode characters, carrier registration, STOP handling, fraud limits.
- In-app: per-user inbox, cursor pagination, maintained unread counters, real-time over WebSockets or SSE.
- Priority needs separate queues and capacity, plus pacing of campaigns.
- Retries: classify temporary versus permanent errors; exponential backoff with jitter; caps on attempts and age; circuit breakers and provider failover; DLQ with an owner and expiry-aware replay.
- Dedup at three layers: event-derived idempotency keys at the API, attempt records before acknowledging, provider idempotency where available. Delivery is at-least-once; exactly-once to a person is not achievable.
- Preferences: legal suppressions, then category and channel choices, then timing (quiet hours in the user's time zone, digests). Record why messages were suppressed.
- Templates: versioned, validated, escaped, localised, sized per channel.
- Frequency caps per user and category protect attention; provider limits protect reputation; SMS fraud limits fail closed.

## Key takeaways {#key-takeaways}

- Centralise notifications so preferences, legal rules, caps and provider handling are applied once, and keep the accepting API asynchronous so provider problems never reach product services.
- Design around the channels' real behaviour: push depends on device tokens and vendor services, email on reputation and authentication, SMS on cost, carriers and regulation, and in-app on your own storage and real-time connections.
- Priority is capacity, not a field: critical messages need their own queues and workers, and bulk sends need pacing.
- Treat failures by type: retry temporary errors with backoff, stop on permanent ones, fail over between providers, and keep a dead-letter queue with an owner.
- Delivery is at-least-once; idempotency keys from business events and attempt records make duplicates rare, and message design makes the remaining ones harmless.
- Respecting the user (opt-outs, quiet hours, caps, digests) is part of the system's correctness, not an add-on.
