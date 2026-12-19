---
summary: Design an outbound email platform that sends about a billion transactional and marketing emails a day for many customers, gets password resets into inboxes within seconds while a ten-million-recipient campaign is going out, and keeps the sending domains and IP addresses trusted by Gmail, Outlook and Yahoo. The lesson covers requirements, estimates, API, data model and architecture, then goes deep on queues and provider routing, on rate limits, reputation and bounces, and on templates, tracking and idempotency, with runnable simulations.
difficulty: advanced
minutes: 115
objectives:
  - Gather requirements for an outbound email platform and estimate its message rate, bandwidth, storage and SMTP connection needs from stated assumptions
  - Design per-priority and per-destination queues and route mail across IP pools and providers without letting one slow receiver block the rest
  - Explain sender reputation, SPF, DKIM and DMARC, warm-up, and how bounces and complaints feed a suppression list
  - Build safe templates, signed click tracking and one-click unsubscribe, and explain why open tracking is unreliable
  - Apply idempotency at the API, the campaign fan-out and the SMTP hand-off, and present the whole design in a 45-minute interview
---

## Introduction

Almost every product sends email: a password-reset link, a receipt, a "your report is ready" message, a monthly newsletter. Sending one email is easy; any library can open a connection to a mail server and hand over a message. Sending a billion a day, for thousands of different customers, is a different problem. Mailbox providers such as Gmail and Outlook decide whether your mail lands in the inbox, the spam folder or nowhere, based on how your past mail behaved. They slow you down when you send too fast. Addresses stop existing. Recipients press "report spam". And a password reset that arrives ten minutes late is worthless, even if it was stuck behind a newsletter.

An **email service** in this lesson means an **outbound email platform**: the system that accepts "send this email" requests from applications (through an API or a mail relay), renders them, and delivers them over the Simple Mail Transfer Protocol (SMTP) to the recipients' mail servers, while tracking what happened. Commercial examples are Amazon SES, SendGrid, Mailgun and Postmark, and large companies run their own. This is different from a **mailbox service** like Gmail, which receives, stores, indexes and displays mail for people who read it. The two share protocols but have opposite bottlenecks: a mailbox service is dominated by storage and search, a sending platform by throughput, receiver throttling and reputation. A short section near the end sketches the mailbox side so you can tell an interviewer which one you are designing.

An everyday picture: a large mail-forwarding company that posts letters for many businesses. Each business hands over letters; the company checks a do-not-mail list, puts them in envelopes with the business's letterhead, and sorts them into bags per destination city, because each city's sorting office only accepts so many bags an hour from one sender. Urgent letters go by courier, ahead of catalogues. Returned letters ("addressee unknown") are logged so nobody posts to that address again. The analogy works for the sorting by destination and the do-not-mail list. It breaks on trust: no post office refuses letters because a sender's previous catalogues annoyed people, but mailbox providers do exactly that, and it is the single most important force shaping this design.

This lesson follows the fixed D10 structure. Its three deep dives are the three nested concepts: queues, priority and provider routing; rate limits, reputation and bounce handling; and templates, tracking and idempotency.

## Before you start

- [[d10-notification-system]] designs the multi-channel notification platform that sits in front of an email service; this lesson goes deeper into the email channel only.
- [[d5-queues]] and [[d5-ack-visibility-dlq]] explain message queues, acknowledgements and dead-letter queues, which carry every email here.
- [[d4-delivery-semantics]] and [[d4-idempotency]] explain at-least-once delivery and why duplicate suppression is needed.
- [[d7-retry-strategies]] covers exponential backoff; [[d7-circuit-breakers]] covers stopping calls to a failing dependency.
- [[d10-rate-limiter]] designs the token buckets reused here for per-tenant and per-destination limits.
- [[d7-priority-fairness]] and [[d7-bulkheads]] explain why priority needs separate capacity, not only a flag.

## The intuition: how one email travels

Before designing, follow one email through the internet with no platform at all. A program wants to send `reset@shop.example` to `ana@mail-a.example`.

1. It looks up the **MX records** (mail exchanger records) of `mail-a.example` in the Domain Name System (DNS). An MX record names a host that accepts mail for that domain, with a preference number; lower numbers are tried first.
2. It opens a TCP connection to that host, normally on port 25, and upgrades it to TLS with `STARTTLS` if the receiver offers it.
3. It runs an SMTP conversation: `EHLO` (introduce itself), `MAIL FROM:<bounces@shop.example>` (the **envelope sender**, where problems are reported), `RCPT TO:<ana@mail-a.example>` (the recipient), `DATA` and then the message itself: headers such as `From`, `Subject`, `Date` and the body.
4. The receiver answers each step with a three-digit **reply code**. A code starting with `2` means accepted; `4` means a temporary failure ("try again later"); `5` means a permanent failure ("do not try again"). Many receivers add an **enhanced status code** such as `5.1.1` (no such mailbox) or `4.2.2` (mailbox full), defined in RFC 3463.
5. A `250` after `DATA` means the receiver has taken responsibility for the message. It does not mean the message reached the inbox: the receiver may still file it as spam, and some receivers accept first and send a bounce message later.

```mermaid title="One email over SMTP: DNS lookup, then a conversation with reply codes"
sequenceDiagram
  participant S as Sending server
  participant D as DNS
  participant R as "Receiver MX host"
  S->>D: "MX records for mail-a.example?"
  D-->>S: "mx1.mail-a.example (pref 10)"
  S->>R: "EHLO, STARTTLS"
  S->>R: "MAIL FROM:<bounces@shop.example>"
  R-->>S: "250 OK"
  S->>R: "RCPT TO:<ana@mail-a.example>"
  R-->>S: "250 OK, or 550 5.1.1 no such user"
  S->>R: "DATA, headers and body"
  R-->>S: "250 2.0.0 queued, or 451 try later"
```

Notice that every decision our platform makes later is a reaction to something in this picture. The reply codes decide whether we retry, give up or blacklist an address. The receiver's freedom to answer `4xx` or to quietly spam-folder us is why reputation matters. And the receiver is a different company, with its own limits, which is why we queue per destination.

## Requirements

### Functional requirements

1. **Send transactional email** through an API (and an SMTP relay for legacy apps): one recipient, a template or raw content, variables, attachments up to a size limit, an idempotency key.
2. **Send campaigns**: one template to a list of up to tens of millions of recipients, immediately or at a scheduled time, paced over a window.
3. **Templates**: stored, versioned, rendered per recipient with variables, in HTML and plain text, optionally per language.
4. **Suppression**: never send to addresses that hard-bounced, complained or unsubscribed (per tenant, with some global suppressions).
5. **Tracking and events**: report accepted, delivered, deferred, bounced, complained, opened, clicked and unsubscribed, through a status API and webhooks to the customer.
6. **Sender setup**: customers verify their domains (SPF, DKIM and DMARC records) and the platform signs their mail.
7. **Multi-tenancy**: many customers share the platform, with quotas, dedicated or shared IP pools, and isolation from each other's mistakes.

Out of scope unless asked: receiving and storing mail for people (the mailbox side), spam filtering of inbound mail, and a visual email editor.

### Non-functional requirements

| Requirement | Target | Why |
|---|---|---|
| Transactional latency | Handed to the receiving server within about 5-10 s at p99 for healthy receivers, even during campaign peaks | Password resets and login links are waited for |
| Throughput | About 1 billion messages per day, with 5x peaks at the top of the hour | Campaigns are scheduled at round times |
| Durability | An accepted message is never silently lost; it is delivered, bounced or expired with a recorded reason | Receipts and invoices have legal and support value |
| Duplicates | Rare; never caused by a client retrying the API call | Duplicate receipts confuse users and duplicate campaigns cause complaints |
| Deliverability | Hard-bounce rate well under 2%, spam-complaint rate under 0.1% per sending domain | Above these levels mailbox providers start filtering or rejecting |
| Isolation | One tenant's bad list, or one slow receiver, does not hurt other tenants or other receivers | Shared infrastructure and shared IP reputation |
| Compliance | Unsubscribe honoured promptly; consent and opt-out laws respected | Legal requirements and mailbox-provider rules |

The unusual row is **deliverability**. Most systems are judged only by their own behaviour; an email platform is judged by third parties who watch it constantly and can effectively switch it off.

## Scale estimates

Assumptions, stated so an interviewer can change them:

- 1 billion messages per day: 20% transactional, 80% marketing.
- Peak is 5x the average, because campaigns cluster at round hours.
- An average message is 50 KB on the wire (HTML, text part and headers); attachments are rare and capped at 10 MB.
- Messages are stored as template id plus variables (about 2 KB) until sent, and rendered when sent.
- Each message produces about four events (accepted, delivered, then perhaps opened and clicked) of about 200 bytes each.
- An SMTP connection is reused for many messages; with network round trips, one connection completes about 5 messages per second.

**Message rate.** 1 × 10⁹ / 86,400 s ≈ **11,600 messages per second** on average, so **about 58,000 per second** at a 5x peak. Transactional alone is 2,300 per second on average.

**Outbound bandwidth.** 58,000 × 50 KB ≈ 2.9 GB/s, about **23 Gbit/s** at peak (and 4.6 Gbit/s on average). That is real but ordinary for a fleet of servers; network is not the main limit.

**Queue storage.** If messages wait up to 3 days for retries: 2 KB × 1 × 10⁹ × 3 ≈ **6 TB** of pending messages at worst, before replication. Storing rendered 50 KB bodies instead would be 150 TB, which is why we render late.

**Event storage.** 4 × 200 B × 1 × 10⁹ = 800 GB per day. Kept 30 days in a queryable store: **24 TB** before replication; older data is rolled up into per-campaign counts.

**SMTP connections.** 58,000 messages per second / 5 per connection ≈ **11,600 concurrent outbound connections** at peak. If one sending server (a **mail transfer agent**, MTA) comfortably holds 2,000 connections, that is about 6 servers at full load; with failure headroom and per-IP limits, plan 15-20.

**IP addresses.** Receivers judge each sending IP. If, as a planning assumption, we keep a warmed IP under about 500,000 messages per day to large mailbox providers, 1 billion per day needs on the order of **2,000 IP addresses**, organised into pools. The real number depends on the receivers' feedback and is tuned over time, so treat this as an order of magnitude.

**Suppression list.** 500 million suppressed addresses × about 64 bytes (a hash of the address plus reason and time) ≈ 32 GB. It fits in a sharded key-value store with a cache in front, and it is read once per message: 58,000 lookups per second at peak.

These numbers say where the difficulty is. Storage and bandwidth are moderate. The hard parts are scheduling 58,000 messages per second fairly across thousands of receivers that each impose their own limits, and keeping 2,000 IPs and thousands of customer domains trusted.

## API

```http
POST /v1/messages
Authorization: Bearer <tenant API key>
Idempotency-Key: order-881:receipt
{
  "from": "Shop <receipts@shop.example>",
  "to": "ana@mail-a.example",
  "template": "order_receipt",
  "templateVersion": 12,
  "data": { "name": "Ana", "orderId": "881", "total": "42.00 EUR" },
  "category": "transactional",
  "tags": ["receipts"],
  "tracking": { "opens": false, "clicks": true }
}

202 Accepted
{ "messageId": "msg_01HZX3T9B2", "status": "queued" }
```

```http
POST /v1/campaigns                       → list id, template, schedule, send window, pool
GET  /v1/messages/{id}                   → status timeline: queued, sent, delivered, bounced...
GET  /v1/campaigns/{id}/stats            → counts by event type
PUT  /v1/suppressions/{address}          → add or remove a manual suppression
POST /v1/domains                         → start domain verification, returns DNS records
Webhooks to the tenant: delivered, deferred, bounced, complained, opened, clicked, unsubscribed
```

Three choices matter. The API returns **202 Accepted** because sending is asynchronous: the platform promises to try, and the outcome arrives later through status and webhooks ([[d6-sync-vs-async-api]]). The **idempotency key** names the business event (`order-881:receipt`), not the HTTP request, so a client that retries after a timeout gets the same `messageId` instead of a second receipt. And the caller declares a **category**, because priority, IP pool, tracking defaults and unsubscribe rules all depend on whether a message is transactional or marketing.

## Data model

| Table | Key | Main fields | Notes |
|---|---|---|---|
| `messages` | `message_id` (partitioned by tenant) | tenant, to, from domain, template id and version, variables, category, priority, campaign id, status, created_at | Variables stored, body rendered at send time |
| `idempotency_keys` | (tenant, key) | message id, hash of request body, expires_at | Kept 24 hours to 7 days |
| `suppressions` | (scope, address hash) | reason (hard bounce, complaint, unsubscribe, manual), source message, created_at | Scope is tenant or global |
| `delivery_attempts` | (message_id, attempt) | MTA, IP, MX host, reply code, enhanced code, text, time | Evidence for support and analytics |
| `events` | (tenant, day, message_id, event_id) | type, time, metadata (link id, user agent) | Append-only, time-partitioned |
| `templates` | (tenant, template_id, version) | subject, HTML, text, variable schema, locale | Immutable versions |
| `domains` | (tenant, domain) | verification state, DKIM selector, key reference, tracking domain | Private keys live in a key store, not here |
| `ip_pools` | pool_id | IPs, warm-up stage, daily caps, tenants | Drives routing |
| `campaigns` | campaign_id | list, template version, schedule, window, progress cursor | The cursor makes fan-out resumable |

The **pending queue** is not a table in this list on purpose: it lives in the queueing layer described below. The `messages` table is the system of record for status; the queue only holds work.

## High-level design

```mermaid title="Outbound email platform: accept, expand, render, route, send, learn"
flowchart LR
  C[Tenant apps] --> API[Send API and SMTP relay]
  API --> IK[("Idempotency keys")]
  API --> MS[("Message store")]
  API --> IQ[["Intake queue"]]
  CS[Campaign scheduler] --> IQ
  IQ --> PR[Prepare: suppress, render, sign]
  PR --> SUP[("Suppressions")]
  PR --> RT[Router]
  RT --> DQ[["Per pool and destination queues"]]
  DQ --> MTA[MTA fleet]
  MTA --> RX["Receiver MX hosts"]
  RX -.bounces and complaints.-> FB[Feedback processor]
  FB --> SUP
  TR[Tracking service] --> EV[("Events")]
  FB --> EV
  EV --> WH[Webhooks and stats]
```

What to notice: the left half (API, idempotency, intake queue) only accepts work and is fast and simple, so tenants never wait on a receiver. The middle (prepare and router) is where per-message decisions happen once: is this address suppressed, which template version, which domain signs it, which IP pool sends it. The right half is shaped by the outside world: per-destination queues and the MTA fleet exist because receivers throttle, and the feedback processor exists because receivers report problems later, by mail.

One transactional email, step by step:

1. The shop calls `POST /v1/messages` with key `order-881:receipt`. The API authenticates the tenant, checks quotas, and inserts the key into the idempotency store. New key: it writes the message row, puts a small job (`messageId`, priority) on the intake queue and returns `202`. Seen key: it returns the stored `messageId`.
2. A prepare worker takes the job, looks up the recipient in the suppression list (a cache hit almost always), loads template version 12, renders the subject, HTML and text parts, rewrites links for click tracking, adds `List-Unsubscribe` headers where needed, and signs the message with the tenant's DKIM key.
3. The router chooses an IP pool (transactional pool for this tenant), resolves the recipient domain's MX hosts (cached), and places the message in the queue for (transactional pool, that MX provider).
4. An MTA holding open connections to that provider takes the message within its rate limit and runs the SMTP conversation. On `250`, it records an attempt and a `delivered` event. On `4xx`, it schedules a retry with backoff. On `5xx`, it records a bounce.
5. The bounce or the `delivered` event flows to the event store and is pushed to the shop's webhook.
6. Hours later, if Ana clicks the receipt's link, the tracking service records a click and redirects her browser.

### Why each component exists

| Component | Why it exists |
|---|---|
| Idempotency store | Client retries after timeouts must not create duplicate emails |
| Intake queue | Absorbs bursts; the API stays fast when receivers or renderers are slow |
| Campaign scheduler | Expands a list into millions of messages gradually and resumably, paced over a send window |
| Prepare workers | One place for suppression, rendering, link rewriting and DKIM signing |
| Router | Picks IP pool and provider; groups mail by destination |
| Per-destination queues | A slow or throttling receiver only delays its own mail |
| MTA fleet | Holds SMTP connections, enforces per-IP and per-destination rates, interprets reply codes |
| Feedback processor | Parses asynchronous bounces and complaint reports, updates suppressions |
| Tracking service | Serves open pixels, click redirects and one-click unsubscribe |
| Event store and webhooks | Status for tenants, analytics, and the reputation signals the platform watches |

## Queues, Priority & Provider Routing {#d10-email-queue-priority}

This section is about how 58,000 messages per second get from "prepared" to "on the wire" in the right order. Three ideas carry it: priority needs separate lanes and capacity, mail must be queued by destination because receivers limit each sender, and the platform chooses *which IP pool or provider* sends each message based on its category, the tenant's reputation and the health of each route.

### Why one big queue fails

Imagine one first-in-first-out queue in front of the MTAs. A tenant starts a 10-million-message newsletter at 09:00. A password reset arrives at 09:00:05 and waits behind ten million messages. That is **head-of-line blocking** by volume. Now suppose Outlook starts answering `421` (try later) because we are sending too fast. Every message to Outlook at the head of the queue is deferred and re-queued, workers spend their time on Outlook, and Gmail mail behind it waits even though Gmail is happy. That is head-of-line blocking by destination. A single queue mixes two independent dimensions, urgency and destination, and either one can stall the other.

### Priority lanes

The first split is by **priority class**. A common set is:

| Lane | Examples | Target | Handling |
|---|---|---|---|
| Critical transactional | Login codes, password resets, security alerts | Seconds | Own workers and IP pool, short expiry (a reset link is useless after an hour) |
| Transactional | Receipts, shipping updates, report-ready | Under a minute | Own pool, retries for days if needed |
| Bulk | Newsletters, promotions, digests | Within the campaign window | Paced, may be paused, lowest share of capacity |

A priority field on messages in a shared queue is not enough: if the bulk lane has already filled every MTA connection, a critical message still waits for a connection to free up. Give each lane **reserved capacity**: separate queues, separate worker pools or a weighted scheduler that guarantees a share to higher lanes, and separate IP pools so that bulk mail's reputation cannot drag transactional mail into spam folders. [[d7-priority-fairness]] covers the general technique. Inside the bulk lane, fairness between tenants matters too: one tenant's 10-million campaign should not delay another tenant's 5,000-message campaign by hours, so the scheduler round-robins between tenants' campaigns rather than draining one first.

### Queues per destination

The second split is by **destination**. Receivers apply their own limits per sending IP: how many connections at once, how many messages per connection, how many messages per minute. When we exceed them, they answer `421` or `4.7.x` codes and, if we keep pushing, start treating us as suspicious. So each MTA keeps a queue per (IP pool, destination) with its own connection count and rate, and it slows that queue alone when the destination pushes back.

The useful unit of "destination" is usually the **MX provider**, not the domain. Millions of company domains host their mail on Google Workspace or Microsoft 365, so `bigcorp.example` and `startup.example` may both resolve to Google's MX hosts and share Google's view of our rate. Grouping queues by MX host set (after resolving and caching MX records with their DNS time-to-live) applies the right limit to all of them. A long tail of small domains each gets a small queue with conservative defaults.

**Adaptive rates.** Static limits are a starting point. A good MTA treats `421` and 4.7.x deferrals like congestion signals: it cuts the rate for that destination sharply (for example by half) and raises it slowly while replies stay healthy, the same additive-increase, multiplicative-decrease idea TCP uses for congestion. Pushing harder against a receiver that is deferring you only makes the deferrals last longer.

### Retries and expiry

A `4xx` reply means "try again later". The retry schedule should back off (seconds, then minutes, then hours) and add jitter so that thousands of deferred messages to one receiver do not retry in the same second. RFC 5321, the SMTP standard, recommends waiting at least 30 minutes between retries for ordinary mail and keeping trying for at least 4-5 days before giving up; Postfix's default queue lifetime is 5 days. A platform shortens both for time-sensitive mail: retry a login code after seconds, and expire it after its validity (for example 15 minutes), because delivering it later only confuses the user. When a message finally expires, it becomes a bounce with reason "expired", which is recorded and reported, never silently dropped.

**Greylisting** is a common reason for a first `4xx`: some receivers defer the first message from an unknown (sender IP, envelope sender, recipient) combination and accept a retry after a few minutes, because many spam tools never retry. A platform that retries properly passes greylisting automatically; one that treats every `4xx` as failure loses that mail.

### Routing across IP pools and providers

The **router** decides who sends each message. Inputs: the message category, the tenant's plan (shared or dedicated IPs), the tenant's recent bounce and complaint rates, the destination, and the health of each route. Typical rules:

- Transactional and bulk mail go out from different IP pools, and ideally from different subdomains (`mail.shop.example` for receipts, `news.shop.example` for marketing), so reputation is earned separately.
- New tenants and tenants with poor recent metrics are routed to a lower-trust shared pool, so they cannot damage the pools used by well-behaved tenants.
- Tenants with their own dedicated IPs use only those, and a dedicated IP that is still warming up only receives its daily quota; the overflow goes to a shared warm pool or waits.

Some platforms send through **several external providers** (for example their own MTAs plus a commercial service as a backup), or a company may use two commercial providers. The router then also does **provider failover**: a circuit breaker per provider opens when its API errors or latency cross a threshold, and new messages go to the other provider ([[d7-circuit-breakers]]). Failover for email has a catch that interviewers like: moving a large volume of mail suddenly to IPs that have never sent it looks like a spammer's behaviour to receivers. Keep the backup route warm by sending a steady small share of real traffic through it, make sure the tenant's DKIM keys and SPF records already authorise it, and fail over critical transactional mail first. A cold backup is not really a backup.

```mermaid title="Two levels of queues: lanes for urgency, then per-destination queues inside each MTA"
flowchart LR
  P[Prepared messages] --> R[Router]
  R --> L1[["Critical lane"]]
  R --> L2[["Transactional lane"]]
  R --> L3[["Bulk lane, fair across tenants"]]
  L1 --> M1[MTA pool A]
  L2 --> M1
  L3 --> M2[MTA pool B]
  M1 --> G1[["Queue to Google MX"]]
  M1 --> O1[["Queue to Microsoft MX"]]
  M2 --> G2[["Queue to Google MX"]]
  M2 --> T2[["Queue to small domains"]]
  G1 --> X["Receivers, each with own limits"]
  O1 --> X
  G2 --> X
  T2 --> X
```

The thing to notice is that urgency is decided before the MTA, by which lane and pool a message enters, and pacing is decided inside the MTA, per destination. A slow Microsoft queue in pool B delays neither Google mail nor anything in pool A.

### Comparing queue layouts

| Layout | Latency for critical mail | Isolation between receivers | Complexity | Failure behaviour | Choose this when... |
|---|---|---|---|---|---|
| One FIFO queue | Poor during campaigns | None | Lowest | One throttling receiver stalls all | Prototype, a few thousand emails a day |
| Priority lanes only | Good | None | Low | Lanes isolated, receivers not | Small volume to few receivers |
| Per-destination queues only | Poor during campaigns | Good | Medium | Receivers isolated, campaigns block resets | Single-category senders, such as a newsletter tool |
| Lanes, pools, then per-destination queues | Good | Good | Higher | Both dimensions isolated | Any multi-tenant platform at scale |

### Hands-on: priority lanes and per-destination queues

The program runs a small pipeline on a virtual clock where one tick is one second. Three receiving domains accept different rates; one greylists, one has a full mailbox, one address does not exist, and one address is already suppressed. A password reset is submitted twice (a client retry) while a marketing batch is being sent.

```js title="email-pipeline.js"
// An outbound email pipeline on a virtual clock (1 tick = 1 second): idempotency keys at
// the API, a suppression list, one queue per destination domain with a transactional lane
// ahead of a marketing lane, per-domain send rates, and SMTP replies that drive what
// happens next (2xx delivered, 4xx retry with backoff, 5xx bounce and suppress).
const log = [];
const say = (t, msg) => log.push(`t=${String(t).padStart(2)} ${msg}`);

// How each receiving domain behaves. A real receiver decides this; we script it.
const receivers = {
  'mail-a.example': { perTick: 2 },
  'mail-b.example': { perTick: 1 },
  'tiny.example': { perTick: 1, greylist: true },   // first try from us is deferred
};
const mailboxFullUntil = { 'kim@mail-b.example': 12 };  // full until t=12
const unknownUsers = new Set(['old.user@mail-a.example']);
const greylisted = new Set();

function smtpReply(t, to) {
  const domain = to.split('@')[1];
  if (receivers[domain].greylist && !greylisted.has(to)) {
    greylisted.add(to);
    return '451 4.7.1 greylisted, try again later';
  }
  if (unknownUsers.has(to)) return '550 5.1.1 no such user';
  if ((mailboxFullUntil[to] ?? -1) > t) return '452 4.2.2 mailbox full';
  return '250 2.0.0 queued as ' + to.split('@')[0];
}

const suppressed = new Set(['complained@mail-a.example']);
const seenKeys = new Map();               // idempotency key -> message id
const queues = {};                        // domain -> { tx: [], mkt: [] }
let nextId = 1;

function accept(t, req) {
  if (seenKeys.has(req.key)) {
    say(t, `API  key ${req.key} seen before -> same id ${seenKeys.get(req.key)}`);
    return;
  }
  const id = 'm' + nextId++;
  seenKeys.set(req.key, id);
  if (suppressed.has(req.to)) {
    say(t, `API  ${id} to ${req.to} dropped: on suppression list`);
    return;
  }
  const domain = req.to.split('@')[1];
  queues[domain] ??= { tx: [], mkt: [] };
  queues[domain][req.lane].push({ id, to: req.to, lane: req.lane, attempts: 0, due: t });
  say(t, `API  ${id} accepted (${req.lane}) -> queue ${domain}`);
}

const requests = [
  { t: 0, key: 'promo-7:ana', to: 'ana@mail-a.example', lane: 'mkt' },
  { t: 0, key: 'promo-7:bo', to: 'bo@mail-a.example', lane: 'mkt' },
  { t: 0, key: 'promo-7:cy', to: 'cy@mail-a.example', lane: 'mkt' },
  { t: 0, key: 'promo-7:old', to: 'old.user@mail-a.example', lane: 'mkt' },
  { t: 0, key: 'promo-7:cmp', to: 'complained@mail-a.example', lane: 'mkt' },
  { t: 1, key: 'reset-991', to: 'dee@mail-a.example', lane: 'tx' },
  { t: 1, key: 'reset-991', to: 'dee@mail-a.example', lane: 'tx' },   // client retry
  { t: 1, key: 'receipt-55', to: 'kim@mail-b.example', lane: 'tx' },
  { t: 2, key: 'welcome-3', to: 'lu@tiny.example', lane: 'tx' },
];

const MAX_ATTEMPTS = 5;
for (let t = 0; t <= 40; t++) {
  for (const r of requests.filter((r) => r.t === t)) accept(t, r);
  for (const [domain, q] of Object.entries(queues)) {
    let budget = receivers[domain].perTick;     // per-domain rate limit
    for (const lane of ['tx', 'mkt']) {          // transactional lane always first
      for (const job of [...q[lane]]) {
        if (budget === 0) break;
        if (job.due > t) continue;
        budget--;
        job.attempts++;
        const reply = smtpReply(t, job.to);
        const code = reply[0];
        q[lane].splice(q[lane].indexOf(job), 1);
        if (code === '2') {
          say(t, `SEND ${job.id} -> ${reply}`);
        } else if (code === '5') {
          suppressed.add(job.to);
          say(t, `SEND ${job.id} -> ${reply}: hard bounce, address suppressed`);
        } else if (job.attempts >= MAX_ATTEMPTS) {
          say(t, `SEND ${job.id} -> ${reply}: gave up after ${job.attempts} tries`);
        } else {
          job.due = t + 2 ** job.attempts;     // 2, 4, 8, 16 ticks
          q[lane].push(job);
          say(t, `SEND ${job.id} -> ${reply}: retry at t=${job.due}`);
        }
      }
    }
  }
}
console.log(log.join('\n'));
console.log('suppression list:', [...suppressed].join(', '));
```

```output
t= 0 API  m1 accepted (mkt) -> queue mail-a.example
t= 0 API  m2 accepted (mkt) -> queue mail-a.example
t= 0 API  m3 accepted (mkt) -> queue mail-a.example
t= 0 API  m4 accepted (mkt) -> queue mail-a.example
t= 0 API  m5 to complained@mail-a.example dropped: on suppression list
t= 0 SEND m1 -> 250 2.0.0 queued as ana
t= 0 SEND m2 -> 250 2.0.0 queued as bo
t= 1 API  m6 accepted (tx) -> queue mail-a.example
t= 1 API  key reset-991 seen before -> same id m6
t= 1 API  m7 accepted (tx) -> queue mail-b.example
t= 1 SEND m6 -> 250 2.0.0 queued as dee
t= 1 SEND m3 -> 250 2.0.0 queued as cy
t= 1 SEND m7 -> 452 4.2.2 mailbox full: retry at t=3
t= 2 API  m8 accepted (tx) -> queue tiny.example
t= 2 SEND m4 -> 550 5.1.1 no such user: hard bounce, address suppressed
t= 2 SEND m8 -> 451 4.7.1 greylisted, try again later: retry at t=4
t= 3 SEND m7 -> 452 4.2.2 mailbox full: retry at t=7
t= 4 SEND m8 -> 250 2.0.0 queued as lu
t= 7 SEND m7 -> 452 4.2.2 mailbox full: retry at t=15
t=15 SEND m7 -> 250 2.0.0 queued as kim
```

Read the log with the design in mind. At `t=1` the password reset `m6` arrives after three marketing messages but is sent first, because the transactional lane is served before the marketing lane in the same destination queue; marketing message `m3` takes the remaining slot. The client's retry of `reset-991` returns the same id instead of creating a second email. `m4` gets a `5xx` and its address goes onto the suppression list, so a later campaign will not try it again. The greylisted welcome email `m8` succeeds on its first retry, and the receipt to a full mailbox backs off 2, 4 and 8 seconds before succeeding. Meanwhile `mail-a.example` traffic was never slowed by the problems at `mail-b.example`. Change `receivers['mail-a.example'].perTick` to 1 and the reset still goes first, but `m3` moves to `t=2`.

## Rate Limits, Reputation & Bounce Handling {#d10-email-reputation}

Nothing in the previous section guarantees that mail reaches an inbox. Receivers decide that, based on **sender reputation**: a running score each mailbox provider keeps about a sending IP address and, increasingly, about the sending domain. This section explains how receivers authenticate and judge senders, how a platform builds and protects reputation with rate limits and warm-up, and how bounces and complaints are turned into a **suppression list** so the platform stops sending where it should not.

### Authentication: SPF, DKIM and DMARC

Anyone can write `From: billing@bank.example` in a message. Three DNS-based standards let a receiver check whether a message really comes from the domain it claims.

- **SPF** (Sender Policy Framework, RFC 7208): the domain publishes a TXT record listing which IP addresses may send mail using that domain in the **envelope sender** (`MAIL FROM`). The receiver checks the connecting IP against the list. SPF says nothing about the visible `From` header, and it breaks when mail is forwarded, because the forwarder's IP is not on the list.
- **DKIM** (DomainKeys Identified Mail, RFC 6376): the sender signs selected headers and the body with a private key and adds a `DKIM-Signature` header naming a domain (`d=`) and a selector (`s=`). The receiver fetches the public key from `selector._domainkey.domain` in DNS and verifies the signature. DKIM survives forwarding as long as the signed parts are not modified.
- **DMARC** (Domain-based Message Authentication, Reporting and Conformance, RFC 7489): the domain in the visible `From` header publishes a policy at `_dmarc.domain`. A message passes DMARC if SPF or DKIM passes **and** the domain that passed is **aligned** with the `From` domain (the same domain or, in relaxed mode, the same organisational domain). The policy tells receivers what to do with failures (`p=none`, `quarantine` or `reject`) and where to send aggregate reports.

For a platform, this means onboarding a tenant's domain is a real workflow: the platform generates a DKIM key pair per tenant domain (rotating it periodically), shows the tenant the DNS records to publish, verifies them, and signs every message with the right key. The envelope sender is usually a subdomain of the tenant's domain that points at the platform (for example `bounces.shop.example`), so that SPF aligns and bounces come back to the platform.

Since February 2024, Gmail and Yahoo require senders of more than about 5,000 messages a day to their users to have SPF and DKIM, a DMARC record (at least `p=none`) with an aligned `From` domain, one-click unsubscribe for marketing mail, and a spam-complaint rate kept below 0.3% (Google recommends staying under 0.1%). Microsoft announced similar requirements for Outlook.com high-volume senders in 2025. These rules change over time, so check the providers' sender guidelines for current details; the direction is steadily stricter.

### What reputation is made of

Receivers do not publish their formulas, but the main signals are well known:

| Signal | What it measures | How a platform controls it |
|---|---|---|
| Hard-bounce rate | Sending to addresses that do not exist, a sign of bought or old lists | Suppress after the first hard bounce, verify lists at import |
| Spam complaints | Recipients pressing "report spam" | Send only to opted-in recipients, easy unsubscribe, honour complaints at once |
| Spam traps | Addresses that never signed up (pristine traps) or were abandoned and recycled | List hygiene, removing long-inactive recipients |
| Engagement | Opens, replies, moving mail out of spam, deleting unread | Relevant, expected mail; sunset policies for inactive users |
| Volume pattern | Sudden spikes from an IP or domain | Warm-up and steady pacing |
| Authentication | SPF, DKIM, DMARC alignment, valid reverse DNS on the sending IP, TLS | Correct setup per tenant domain and IP |

Reputation is earned slowly and lost quickly. A single campaign to an old list can push a domain's bounce and complaint rates over thresholds in an hour, and recovery takes weeks of clean sending.

### Rate limits: three different purposes

A platform applies several limits, each for a different reason; mixing them up is a common design mistake.

1. **Per-tenant limits** protect the platform from its customers: a daily quota and a per-second rate per tenant, raised as the tenant builds a clean history. A brand-new account that suddenly sends 2 million messages is either a mistake or a compromised account sending phishing, and either way the platform's shared IPs would pay for it. Use token buckets as in [[d10-rate-limiter]].
2. **Per-destination limits** respect each receiver's throttling, as described in the previous section, and adapt to `421` and 4.7.x deferrals.
3. **Warm-up limits** protect new IPs and new domains. A receiver has no history for a fresh IP and treats a high volume from it with suspicion. Warm-up means starting with a small daily volume (hundreds or a few thousand messages, preferably to the most engaged recipients) and roughly doubling it every few days while bounce, complaint and deferral rates stay low, over two to six weeks. A platform automates this: each IP or domain has a warm-up stage with a daily cap per destination, and the router sends overflow elsewhere.

### Bounces: synchronous, asynchronous and what they mean

A **bounce** is a failed delivery. Two timings exist:

- **Synchronous bounces**: the receiver rejects during the SMTP conversation with a `5xx` (or a `4xx` that we eventually give up on). The MTA knows immediately.
- **Asynchronous bounces**: the receiver accepts with `250` and later discovers it cannot deliver (for example, a gateway accepts for a whole company and the internal server rejects). It sends a **Delivery Status Notification** (DSN, RFC 3464), an email, to the envelope sender address.

To match an asynchronous bounce to the message and recipient, platforms use **VERP** (variable envelope return path): each message's envelope sender encodes its id, for example `b-msg_01HZX3T9B2@bounces.shop.example`. Whatever comes back to that address is about that message, even if the bounce text is unparseable. The feedback processor is therefore an inbound mail server plus a parser.

Then classify. **Hard bounces** are permanent: `5.1.1` (no such user), `5.1.2` (bad domain), `5.1.10` (null MX, the domain accepts no mail). Suppress the address immediately. **Soft bounces** are temporary: mailbox full, server unavailable, message too large for today. Retry, and suppress only after repeated soft bounces over several days. A third class needs care: **block bounces**, such as `5.7.1` "message refused for policy reasons" or text mentioning blocklists or spam. These say nothing about the address; they say the receiver distrusts the sender. Suppressing the recipient would be wrong (it would slowly delete good customers from the list), and retrying blindly makes it worse. The right response is to alert, slow or pause the affected IP or domain, and investigate. Receivers' bounce texts are inconsistent, so production systems combine the enhanced code, the basic code and pattern matching on known messages, and keep the raw text for debugging.

### Complaints and feedback loops

When a recipient presses "report spam", some mailbox providers tell the sender through a **feedback loop** (FBL): a report in the Abuse Reporting Format (ARF, RFC 5965) sent to a registered address, containing the original message headers so the platform can identify message, tenant and recipient. Yahoo and Microsoft run per-message programs. Gmail does not send per-message complaints to senders; it offers aggregate complaint rates through Postmaster Tools, which a sender can split by campaign using a `Feedback-ID` header. Either way: suppress complainers for that tenant's marketing mail at once, and watch complaint rates per tenant, per campaign and per IP.

### The suppression list

The suppression list is checked before every send. Entries have a reason and a scope:

| Reason | Scope | Expires? |
|---|---|---|
| Hard bounce | Global or per tenant (platform choice) | Rarely; maybe after months, with a re-verification send |
| Repeated soft bounces | Per tenant | Yes, after a cooling-off period |
| Spam complaint | Per tenant, marketing mail | No |
| Unsubscribe | Per tenant, per list or category | No, unless the user re-subscribes |
| Manual or legal request | Per tenant or global | No |

Transactional mail is usually still allowed to an address that unsubscribed from marketing (a receipt is not marketing), but not to a hard-bounced one. Store a hash of the normalised address rather than the address itself where the lookup allows it, and keep the list in a sharded key-value store with a cache: at 58,000 lookups per second with mostly negative answers, a Bloom filter in front ([[d5-bloom-filter]]) avoids most store reads, because "definitely not in the set" is all most lookups need.

### Hands-on: a campaign guard

Bounces and complaints come back while a campaign is still sending. A guard that watches recent outcomes can stop a bad list before it hurts the domain. The program sends 4,000 recipients in batches of 250: the first half are fresh opt-ins, the second half an old imported list.

```js title="campaign-guard.js"
// A campaign guard: send a marketing list in batches, watch the hard-bounce and complaint
// rates over a sliding window of recent sends, and pause the campaign before mailbox
// providers lose trust in the sending domain. Randomness comes from a seeded generator,
// so every run prints the same thing.
let seed = 42;
const rand = () => ((seed = (seed * 1103515245 + 12345) % 2147483648) / 2147483648);

// 2,000 fresh opt-ins, then 2,000 addresses imported from an old list.
const list = [];
for (let i = 0; i < 4000; i++) {
  const stale = i >= 2000;
  list.push({
    invalid: rand() < (stale ? 0.09 : 0.004),      // mailbox no longer exists
    complains: rand() < (stale ? 0.006 : 0.0005),  // marks the mail as spam
  });
}

const WINDOW = 1000, BATCH = 250;
const MAX_BOUNCE = 0.02, MAX_COMPLAINT = 0.003;
const recent = [];                                  // outcomes of the last WINDOW sends
let sent = 0;

for (let start = 0; start < list.length; start += BATCH) {
  for (const r of list.slice(start, start + BATCH)) {
    recent.push(r);
    if (recent.length > WINDOW) recent.shift();
    sent++;
  }
  const bounces = recent.filter((r) => r.invalid).length;
  const complaints = recent.filter((r) => r.complains).length;
  const bRate = bounces / recent.length, cRate = complaints / recent.length;
  const line = `sent ${String(sent).padStart(4)}  window bounce ${(bRate * 100).toFixed(2)}%` +
    `  complaint ${(cRate * 100).toFixed(2)}%`;
  if (bRate > MAX_BOUNCE || cRate > MAX_COMPLAINT) {
    console.log(line + '  -> PAUSE campaign, alert the sender');
    break;
  }
  console.log(line + '  ok');
}
console.log(`stopped after ${sent} of ${list.length}; ` +
  `${list.length - sent} addresses never received a message`);
```

```output
sent  250  window bounce 0.80%  complaint 0.00%  ok
sent  500  window bounce 0.60%  complaint 0.00%  ok
sent  750  window bounce 0.53%  complaint 0.00%  ok
sent 1000  window bounce 0.40%  complaint 0.00%  ok
sent 1250  window bounce 0.30%  complaint 0.10%  ok
sent 1500  window bounce 0.30%  complaint 0.10%  ok
sent 1750  window bounce 0.30%  complaint 0.10%  ok
sent 2000  window bounce 0.30%  complaint 0.10%  ok
sent 2250  window bounce 2.40%  complaint 0.00%  -> PAUSE campaign, alert the sender
stopped after 2250 of 4000; 1750 addresses never received a message
```

The fresh list stays well under the thresholds. Within one batch of the old list, the window's bounce rate jumps to 2.4% and the guard pauses the campaign, so 1,750 doubtful addresses are never mailed. The simulation is simplified in one important way: it sees every outcome instantly. In reality synchronous bounces arrive within seconds, asynchronous bounces within minutes to hours, and complaints over days, so real guards also pace large campaigns more slowly at first (a "seed" phase to a few thousand recipients) and judge partly on deferral rates, which appear first. Try `MAX_BOUNCE = 0.05` to see how a loose threshold lets the whole bad list through.

### Comparing reputation strategies

| Choice | Latency | Deliverability | Cost | Complexity | Failure behaviour | Choose this when... |
|---|---|---|---|---|---|---|
| Shared IP pool | None extra | Depends on neighbours | Low | Low | One bad tenant hurts many | Small senders without steady volume |
| Dedicated IPs per tenant | None extra | Tenant controls its fate | Higher | Medium (warm-up) | Damage limited to that tenant | Steady volume above roughly 100k a month (rule of thumb) |
| Separate subdomains for transactional and marketing | None | Protects transactional mail | Low | Low | Marketing problems stay in marketing | Almost always |
| Automatic campaign pausing | Can delay campaigns | Strong protection | Low | Medium | False positives pause good campaigns | Any platform with untrusted list sources |

## Templates, Tracking & Idempotency {#d10-email-template-tracking}

The last deep dive covers what goes into each message and how the platform knows what happened to it, without creating security holes or duplicate emails. **Templates** turn a stored design plus per-recipient data into a valid message. **Tracking** records opens, clicks and unsubscribes through pixels and redirect links. **Idempotency** keeps retries, at three different layers, from producing duplicate emails or duplicate events.

### Templates

A template is a subject, an HTML body and a plain-text body with placeholders, for example `Hi {{name}}, your order {{orderId}} shipped`. The platform stores templates as **immutable versions**: editing creates version 13 and leaves version 12 untouched. A message records the version it was accepted with, so a campaign that takes three hours to send does not change halfway through when someone fixes a typo, and support can later see exactly what a customer received.

Rendering rules that prevent real incidents:

- **Escape by default.** Variables come from tenants' databases and sometimes from end users (a display name). Inserting `<script>` or a fake link into HTML is an injection. Escape HTML special characters in HTML context, and only allow raw HTML through an explicit, audited option.
- **Validate before sending.** Each template version declares its variables. A missing variable should fail that message (or block the campaign before it starts), not send "Hi , your order shipped" to two million people. A campaign does a test render against a sample of recipients first.
- **Build a proper MIME message.** Send a `multipart/alternative` message with a text part and an HTML part: some clients and filters prefer text, and an HTML-only message is a mild spam signal. Encode non-ASCII subjects correctly, and keep HTML reasonably small: Gmail clips messages whose HTML exceeds about 102 KB, hiding the rest (including, unhelpfully, the unsubscribe link at the bottom).
- **Localise** by choosing a template variant from the recipient's locale, with a fallback language.

**When to render** is a design choice. Rendering at accept time freezes content and makes retries trivial, but multiplies storage (the earlier estimate: 150 TB versus 6 TB) and slows the API. Rendering at send time keeps the queue small and lets suppression checks happen at the last moment, but the template version and variables must be stored exactly. Most platforms store variables and render late, and keep the rendered message only while an MTA holds it for retries.

### Open tracking and why it is weak

An **open pixel** is a tiny image with a unique URL per message. When the recipient's mail client loads images, it requests the URL and the tracking service records an open. This was never fully reliable (many clients block images), and it is less reliable now. Apple Mail Privacy Protection (introduced with iOS 15 and macOS Monterey in 2021) loads remote content in the background through proxies for users who enable it, so the pixel fires whether or not the person read the message. Gmail serves images through its own proxy, which hides the reader's IP and device. Open counts are therefore inflated for some recipients and missing for others. Treat opens as a rough trend, not as proof of reading, and never use "did not open" alone to decide something important about a person. Clicks are a stronger signal.

### Click tracking

To count clicks, the platform rewrites every link to point at its tracking domain: `https://shop.example/orders/881` becomes `https://t.mail.example/c/<link id>/<signature>?u=<original URL>`. The tracking service records the click and answers with a redirect to the original URL. Three details separate a safe design from a dangerous one:

1. **Sign the link.** If the tracking endpoint redirects to any URL it is given, it is an **open redirect**: attackers can craft `t.mail.example/...?u=https://phish.example` links that look like they come from a trusted domain. A signature computed with a secret key (an HMAC) over the link id and target URL lets the service reject any URL it did not create.
2. **Use the tenant's own tracking domain**, such as `click.shop.example` pointed at the platform with TLS. Links to a shared tracking domain that appears in other senders' spam hurt deliverability, and a mismatch between the visible sender and the link domain looks like phishing.
3. **Filter machine clicks.** Corporate security gateways open and follow links in incoming mail to scan them, often within seconds of delivery. Those clicks are real HTTP requests but not people. Heuristics include clicks within a few seconds of delivery, known scanner user agents and IP ranges, and every link in a message clicked at once. Keep them as a separate count rather than deleting them.

Tracking is personal data. Platforms let tenants disable it per message or category (it is often disabled for security mail), and tenants must meet the privacy and consent laws where their recipients live.

### One-click unsubscribe

Marketing mail needs an easy way out. Two mechanisms work together: a visible unsubscribe link in the body, and the `List-Unsubscribe` header, which mail clients show as an "Unsubscribe" button. RFC 8058 defines **one-click unsubscribe**: the sender adds `List-Unsubscribe-Post: List-Unsubscribe=One-Click` alongside an HTTPS `List-Unsubscribe` URL, and the mail client unsubscribes by sending a POST request to that URL, with no page to load or confirm. The URL must carry a signed token identifying the recipient and list, the POST must work without cookies or login, and the endpoint must be idempotent. It must not unsubscribe on a GET request, because link scanners fetch URLs with GET, and that would unsubscribe people who never asked. Gmail and Yahoo require one-click unsubscribe for bulk senders and expect it honoured within two days.

### Idempotency at three layers

Duplicates enter an email system in three places, and each needs its own defence.

**Layer 1: the API.** A client's request times out after the platform accepted it, and the client retries. The `Idempotency-Key` header (scoped per tenant) catches this. The store keeps key → `messageId` plus a hash of the request body. Same key and same body: return the original response. Same key and a different body: return an error (HTTP 422 or 409), because the client has a bug. The insert must be atomic (a conditional write or unique constraint), so two concurrent retries cannot both pass the check ([[d6-idempotency]]). Keys expire after a window such as 24 hours.

**Layer 2: the fan-out.** A campaign scheduler expanding a 10-million list crashes after 4 million. On restart it must not resend those 4 million. Give every expanded message a **natural key**, (`campaign_id`, `recipient`), with a unique constraint, and keep a progress cursor in the campaign row so the restart resumes near where it stopped; the unique key catches the overlap between the last cursor save and the crash.

**Layer 3: the SMTP hand-off.** SMTP has no idempotency key. If the connection drops after the MTA sent the final `.` of `DATA` but before it read the `250`, the MTA cannot know whether the receiver accepted the message. Retrying risks a duplicate; not retrying risks a loss. This window was described as long ago as RFC 1047 (1988). Standard practice is to retry, accepting a rare duplicate, because losing a receipt is worse. The window is small, so duplicates from it are rare. What the platform must avoid is creating the window itself: record the `250` in the attempts table before acknowledging the job in the queue, so a worker crash between the two causes, at worst, a re-check of the attempts table rather than a resend.

The same thinking applies to **events going out**. Webhooks to tenants are delivered at least once, with retries, so each event carries a unique `event_id` that tenants use to deduplicate. Tracking events coming in (a person clicking twice) are deduplicated by (`message_id`, `link_id`) when computing unique clicks.

### Hands-on: safe rendering and signed tracking

The program renders a template with escaping, rewrites the link for click tracking with a signature, adds an open pixel and one-click unsubscribe headers, then processes four tracking events: a security scanner, a real click, a repeat click and a forged redirect.

```js title="template-tracking.js"
// Render a template safely, rewrite links for click tracking with a signature, add an
// open pixel and unsubscribe headers, then process tracking events: drop forged links,
// count unique clicks, and set aside clicks that arrive too fast to be human.

// FNV-1a: a stand-in for HMAC-SHA256 so the program has no imports. Production code
// must use a real keyed MAC; FNV is not secure.
function sign(secret, text) {
  let h = 0x811c9dc5;
  for (const ch of secret + '|' + text) {
    h ^= ch.charCodeAt(0);
    h = Math.imul(h, 0x01000193) >>> 0;
  }
  return h.toString(16).padStart(8, '0');
}
const SECRET = 'k1-demo-secret';
const escapeHtml = (s) => String(s).replace(/[&<>"']/g, (c) =>
  ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c]);

function render(template, data) {
  return template.replace(/{{(\w+)}}/g, (_, k) => {
    if (!(k in data)) throw new Error(`missing variable ${k}`);
    return escapeHtml(data[k]);
  });
}

function addTracking(html, msgId) {
  let n = 0;
  const out = html.replace(/href="([^"]+)"/g, (_, url) => {
    const link = `${msgId}.${n++}`;
    const sig = sign(SECRET, link + url);
    return `href="https://t.mail.example/c/${link}/${sig}?u=${encodeURIComponent(url)}"`;
  });
  const px = `${msgId}.open`;
  return out + `<img src="https://t.mail.example/o/${px}/${sign(SECRET, px)}" width="1">`;
}

const template = '<p>Hi {{name}}, your order {{order}} shipped.</p>' +
  '<a href="https://shop.example/orders/{{order}}">Track it</a>';
const html = addTracking(render(template, { name: 'Ana <script>', order: 'A-17' }), 'm81');
console.log(html.replace(/></g, '>\n<'));
const unsub = `https://t.mail.example/u/m81/${sign(SECRET, 'm81.unsub')}`;
console.log('List-Unsubscribe: <' + unsub + '>');
console.log('List-Unsubscribe-Post: List-Unsubscribe=One-Click');

try { render(template, { name: 'Bo' }); } catch (e) { console.log('render error:', e.message); }

// Tracking events: [seconds after delivery, link id, signature, url, user agent]
const url = 'https://shop.example/orders/A-17';
const good = sign(SECRET, 'm81.0' + url);
const events = [
  [1, 'm81.0', good, url, 'LinkScanner/2.1'],     // security scanner, 1 s after delivery
  [340, 'm81.0', good, url, 'Mozilla/5.0'],
  [355, 'm81.0', good, url, 'Mozilla/5.0'],        // same person clicks again
  [400, 'm81.0', 'deadbeef', 'https://evil.example', 'Mozilla/5.0'],
];
const unique = new Set();
for (const [t, link, sig, target, ua] of events) {
  if (sign(SECRET, link + target) !== sig) {
    console.log(`t=${t}s ${link}: bad signature -> 400, no redirect`);
    continue;
  }
  const bot = t < 5 || /scanner|bot/i.test(ua);
  if (bot) { console.log(`t=${t}s ${link}: redirect, counted as machine click`); continue; }
  const first = !unique.has(link);
  unique.add(link);
  console.log(`t=${t}s ${link}: redirect to ${target} (${first ? 'unique' : 'repeat'} click)`);
}
console.log('unique human clicks:', unique.size);
```

```output
<p>Hi Ana &lt;script&gt;, your order A-17 shipped.</p>
<a href="https://t.mail.example/c/m81.0/6e591074?u=https%3A%2F%2Fshop.example%2Forders%2FA-17">Track it</a>
<img src="https://t.mail.example/o/m81.open/b8dc3da4" width="1">
List-Unsubscribe: <https://t.mail.example/u/m81/95008cfb>
List-Unsubscribe-Post: List-Unsubscribe=One-Click
render error: missing variable order
t=1s m81.0: redirect, counted as machine click
t=340s m81.0: redirect to https://shop.example/orders/A-17 (unique click)
t=355s m81.0: redirect to https://shop.example/orders/A-17 (repeat click)
t=400s m81.0: bad signature -> 400, no redirect
unique human clicks: 1
```

The name `Ana <script>` comes out as harmless text. The rendered link is replaced by a tracking URL whose signature covers both the link id and the destination. Rendering for `Bo` fails loudly because `order` is missing, instead of sending a broken email. The scanner's click one second after delivery still gets its redirect (a scanner that receives an error may flag the message) but is counted separately; the person's two clicks count as one unique click; and the forged URL pointing at `evil.example` is refused, which is exactly what keeps the tracking domain from becoming a phishing tool. In production the signature is an HMAC-SHA256 with keys that can be rotated (the key id goes in the URL), because FNV-1a is not a secure MAC.

## Scaling and bottlenecks

- **API and idempotency store.** Stateless API servers scale horizontally. The idempotency store takes one conditional write per request (about 2,300 per second on average for transactional mail, more with bulk API sends); a sharded key-value store with TTLs handles it.
- **Campaign fan-out.** Expanding a 20-million-recipient campaign is a batch job: read the list in pages, filter suppressions in bulk, and write jobs at the campaign's paced rate. Shard expansion by recipient range so several workers share a large campaign, each with its own cursor.
- **Rendering and signing.** CPU-bound and stateless. DKIM signing uses RSA (2048-bit keys are typical) or Ed25519; at 58,000 per second, RSA signing is a measurable but manageable cost spread across prepare workers. Cache compiled templates per version.
- **Suppression lookups.** Bloom filter plus cache plus sharded store; updates (new bounces) must reach the filter quickly, so the processor writes the store and publishes an invalidation.
- **MTA fleet.** Bounded by connections and per-IP limits, not CPU. Scale by adding MTAs and IPs; partition destinations across MTAs so each destination's rate state lives in one place, or coordinate rates through a shared store.
- **Hot receivers.** Gmail, Outlook and Yahoo receive a large share of consumer mail. Their queues are the deepest and the most sensitive to rate changes; they deserve dedicated dashboards and tuned limits.
- **Events.** 800 GB per day of append-only events go into a log ([[d5-event-streaming]]) and then a time-partitioned store; dashboards read pre-aggregated counts per campaign and hour, not raw events.
- **Multi-region.** Run the platform in more than one region for availability. Mail itself is not latency-sensitive between regions, but IP reputation is per IP, so each region needs its own warmed pools, and failing over mail to another region's cold IPs has the warm-up problem described earlier.

## Failure handling

### Gmail starts deferring mail from one IP pool

1. Gmail's MX hosts begin answering `421 4.7.x` for a fraction of messages from pool B (bulk).
2. The MTAs' adaptive limiter halves pool B's rate to Google and keeps the deferred messages queued with backoff; pool A (transactional) is unaffected because it uses other IPs.
3. Monitoring alerts on the deferral rate per pool and destination. The team checks Postmaster Tools for the domain and IP reputation and the complaint rate, and looks at which tenants' campaigns were sending.
4. If one tenant caused it (a bad list), its campaigns are paused and the tenant moved to a lower-trust pool. If deferrals persist, bulk mail to Google stays slowed; queued messages that pass their expiry become "expired" bounces reported to tenants.
5. Do not reroute the deferred volume to other pools: that spreads the problem to clean IPs.

### An MTA server crashes with messages in flight

1. Messages an MTA had taken from the queue were not yet acknowledged, so after the visibility timeout they return to the queue ([[d5-ack-visibility-dlq]]).
2. Another MTA picks them up. For any message whose `250` was recorded in the attempts table, the worker sees it and acknowledges without resending.
3. Messages that were mid-`DATA` at the crash may be duplicated, the RFC 1047 window; this is rare and accepted.
4. Connection counts to each receiver drop briefly and the remaining MTAs ramp up within their per-destination limits.

### The bounce processor is down for six hours

1. Asynchronous bounces and complaint reports arrive by mail. The inbound mail servers still accept them and store them durably (or the sending receivers retry, since they get `4xx`), so nothing is lost.
2. During the outage, new hard bounces are not added to suppressions, so a campaign may send to a few addresses that bounced earlier the same day, slightly raising its bounce rate.
3. When the processor returns, it works through the backlog in order and updates suppressions and events; tenants receive delayed bounce webhooks.
4. Lesson: synchronous bounces (most of them) are recorded by the MTAs directly and do not depend on the processor.

### A tenant's account is compromised and starts sending phishing

1. Per-tenant anomaly detection notices a sudden change: volume far above normal, new templates, links to unfamiliar domains, complaint reports.
2. The platform throttles the tenant to near zero and pauses its pending mail; security reviews it.
3. Because the tenant's mail went through its own domain and (ideally) its own or a lower-trust pool, shared pools used by other tenants keep their reputation.
4. Tracking links that point to known phishing domains can be disabled at the tracking service, which is another reason the platform controls the redirect.

### DNS resolution fails for many domains

1. MX lookups fail or time out. MTAs use cached MX records until they expire, and treat lookup failures as temporary: the messages are deferred, not bounced.
2. A real "domain does not exist" answer (NXDOMAIN) is permanent and bounces; a SERVFAIL or timeout is temporary. Confusing the two would bounce millions of valid addresses and wrongly suppress them, so this classification deserves its own tests.

## Trade-offs and alternatives

| Decision | Option A | Option B | Guidance |
|---|---|---|---|
| Build MTAs or buy | Own MTAs (Postfix, or commercial MTAs) | Commercial sending APIs | Buy until volume, cost or control justifies a deliverability team; many companies never build |
| Render time | At accept | At send | Render at send with pinned template versions, unless content must be frozen for legal reasons |
| IP pools | Shared | Dedicated | Shared for small or irregular senders, dedicated for steady high volume |
| Suppression scope | Global | Per tenant | Hard bounces often global; complaints and unsubscribes per tenant |
| Tracking | On by default | Off by default | On for marketing with tenant control; off for security mail |
| Retry window | RFC-style days | Short per category | Days for receipts and newsletters, minutes for codes |
| Failover | Second provider, warm | Single provider | A second route only helps if it carries real traffic all the time |

### The other email system: a mailbox service

If the interviewer meant "design Gmail", the design changes shape. Inbound: MX servers accept mail over SMTP, run spam and malware filtering, and write messages to per-user mailboxes. Storage: bodies and attachments go to object storage, deduplicated by content hash for mass mailings; metadata (folders, labels, read state, thread ids) goes to a store partitioned by user. Search: a per-user inverted index ([[d5-inverted-index]]), updated as mail arrives. Access: IMAP and a web or mobile API, with push notifications and sync tokens for clients. The bottlenecks are storage growth (users keep mail for years), search, and spam filtering at ingest. Saying in the first minutes which of the two systems you are designing is part of a strong answer.

## In real systems

Commercial sending platforms share the shape of this design: an HTTP API and SMTP relay in front, per-tenant domain verification with DKIM, shared and dedicated IP pools, suppression lists, event webhooks and per-message status. Their documentation describes sandbox modes and sending quotas that grow with a clean history, which is the per-tenant rate limit and warm-up idea from this lesson. Open-source and commercial MTAs (Postfix, and high-volume MTAs built for senders) expose exactly the knobs discussed here: per-destination concurrency, rate limits, backoff schedules and queue lifetimes. Mailbox providers publish sender guidelines and dashboards (Google Postmaster Tools, Microsoft's Smart Network Data Services) that a deliverability team watches daily.

## Common mistakes

1. **One queue for everything.** Password resets wait behind newsletters, and one throttling receiver slows all mail. Split by lane, then by destination.
2. **Treating every `4xx` as a failure.** Greylisting and temporary throttling are normal; retry with backoff.
3. **Suppressing on block bounces.** A `5.7.1` policy rejection is about the sender, not the address. Suppressing deletes good recipients; fix the reputation problem instead.
4. **Ignoring asynchronous bounces.** Without VERP or equivalent, late bounces cannot be matched and bad addresses keep being mailed.
5. **Unsigned click redirects.** An open redirect on a trusted domain becomes a phishing tool and gets the domain blocklisted.
6. **Unsubscribe on GET.** Link scanners unsubscribe people who never clicked.
7. **Believing open rates.** Privacy features and image proxies make opens unreliable; do not make important decisions from them alone.
8. **Cold failover.** Moving all traffic to an unwarmed provider or IP pool during an incident causes a second incident.
9. **Random idempotency keys.** A key generated per HTTP attempt does not catch a client retry; derive it from the business event.
10. **Storing rendered bodies for every queued message.** It multiplies storage by about 25 in our estimate with little benefit.

## Interview perspective

### A 45-minute walkthrough

| Time | Phase | What to say and draw |
|---|---|---|
| 0-5 min | Clarify | Sending platform or mailbox service; transactional and marketing; volume; multi-tenant; tracking; latency for critical mail |
| 5-10 min | Requirements and estimates | 1 billion per day = 11.6k/s, 58k/s at 5x; 23 Gbit/s peak; render late (6 TB vs 150 TB); about 12k SMTP connections; IPs as a reputation budget |
| 10-15 min | API and data model | `POST /messages` → 202 with idempotency key and category; messages, attempts, events, suppressions, templates, domains, IP pools |
| 15-22 min | High-level design | API → intake queue → prepare (suppress, render, sign) → router → per-destination queues → MTAs → receivers; feedback processor; tracking. Walk one email |
| 22-35 min | Deep dives | Lanes and per-destination queues, adaptive rates, retries and expiry; SPF, DKIM, DMARC, reputation, warm-up, bounce classes, suppressions; templates, tracking, one-click unsubscribe, idempotency at three layers |
| 35-42 min | Failures and scale | Receiver deferrals, MTA crash, bounce processor outage, compromised tenant, DNS failures, multi-region and cold IPs |
| 42-45 min | Wrap up | Metrics: time to first attempt by lane, deferral rate per destination, bounce and complaint rates per tenant and pool, queue age; next steps |

### Questions and follow-ups

- **"How do you make sure password resets are fast during a big campaign?"** Separate lane, reserved workers and IP pool, short expiry, and per-destination queues so a slow receiver only delays itself.
- **"What happens when Gmail starts throttling you?"** Adaptive per-destination rate, backoff with jitter, alerting on deferral rate, finding the tenant or campaign responsible, not rerouting to clean IPs.
- **"How do you handle bounces?"** Synchronous via reply codes, asynchronous via DSNs and VERP; classify hard, soft and block; hard to suppression at once, soft after repetition, block to an alert.
- **"What is SPF/DKIM/DMARC and why do you care?"** Authentication and alignment; required by the largest mailbox providers for bulk senders; without them mail is filtered or rejected.
- **"How do you avoid sending a campaign twice?"** Idempotency key on the campaign start, natural key (`campaign`, `recipient`) on fan-out, resumable cursor.
- **"Can you guarantee exactly-once delivery?"** No; the SMTP hand-off has an unavoidable window. At-least-once with deduplication at every layer we control.
- **"How would you measure success?"** Inbox placement (via seed accounts and provider dashboards), not only "accepted" rate.

**Strong signals:** knowing that receivers, not the sender, control the outcome; separating urgency and destination in the queue design; classifying SMTP replies; and treating reputation as a resource the architecture protects. **Mistakes that cost candidates:** designing a mailbox system when a sender was asked for (or the reverse) without clarifying, one global queue, no bounce handling, and promising exactly-once delivery.

## Tests

```quiz
Q: A platform has one FIFO queue in front of its sending servers. During a 10-million-message campaign, password resets take 20 minutes. Which change fixes the problem most directly?
- [ ] Add more sending servers so the queue drains faster
- [x] Put critical transactional mail in its own lane with reserved workers and IP pool
- [ ] Lower the campaign's priority field inside the same queue
- [ ] Retry password resets more aggressively
> The reset waits because it is behind ten million messages; urgency needs its own capacity. More servers help a little but receivers' per-IP limits cap throughput, so the backlog remains. A priority field inside a shared queue does not reserve connections already busy with bulk mail. Retrying does nothing for a message that has not been attempted yet.
```

```quiz
Q: A receiver answers `550 5.7.1 Message rejected due to policy` for many recipients at once. What should the platform do?
- [ ] Add all those recipients to the suppression list as hard bounces
- [ ] Retry each message every minute until it is accepted
- [x] Treat it as a reputation block: alert, slow or pause the affected IP or domain, and leave the recipients unsuppressed
- [ ] Switch all mail to a new, unused IP pool immediately
> 5.7.x policy rejections are about the sender, not the addresses, so suppressing would remove good recipients. Fast retries push harder against a receiver that already distrusts you. Moving all volume to cold IPs looks like a spammer rotating addresses and usually makes things worse. The right move is to slow down and fix the cause.
```

```quiz
Q: Estimate the sending rate. A tenant wants to send 18 million newsletter emails within a 3-hour window, and 40% of recipients are on one large mailbox provider. What average rate must the platform sustain to that provider?
- [ ] About 1,667 per second to the provider
- [x] About 667 per second to the provider, out of about 1,667 per second in total
- [ ] About 6,000 per second to the provider
- [ ] About 100 per second to the provider
> 18,000,000 / (3 × 3,600 s) = 1,667 messages per second in total. 40% of that is 667 per second to the large provider. 1,667 is the total, not the provider's share; 6,000 forgets to divide by the window properly; 100 is off by a factor of about 7. If the provider's accepted rate for the tenant's IPs is lower than 667 per second, the window must grow or more warmed IPs are needed.
```

```quiz
Q: Why must a one-click unsubscribe endpoint act only on POST requests?
- [ ] POST requests are faster than GET requests
- [ ] RFC 8058 requires the request body to be encrypted
- [x] Security scanners and prefetchers issue GET requests to links, which would unsubscribe people who never asked
- [ ] Mail clients cannot send GET requests
> Scanners fetch URLs they find in mail, using GET. If GET unsubscribed, every scanned message would unsubscribe its recipient. RFC 8058 has the mail client POST the body `List-Unsubscribe=One-Click` to the URL. Speed and encryption are irrelevant, and mail clients can send GET requests perfectly well.
```

```quiz
Q: A campaign worker crashes after sending to 4 of 10 million recipients and is restarted. What prevents those 4 million from receiving the email twice?
- [ ] The API idempotency key on the campaign request
- [x] A unique natural key of (campaign, recipient) on expanded messages, plus a resumable progress cursor
- [ ] DKIM signatures, which receivers use to drop duplicates
- [ ] The suppression list
> The API key stops a second campaign from being created, but the duplicate risk here is inside the fan-out of one campaign. A unique (campaign, recipient) key rejects re-expanded messages, and the cursor avoids redoing most of the work. Receivers do not deduplicate by DKIM signature, and suppressions are about consent and bounces, not duplicates.
```

## Practice

### Easy: classify the replies

For each SMTP result, say what the platform does: (a) `250 2.0.0 OK`; (b) `451 4.7.1 Try again later` on the first attempt to a small domain; (c) `550 5.1.1 User unknown`; (d) `421 4.7.0 Rate limited` from a large provider; (e) `552 5.2.2 Mailbox full`; (f) a DSN arriving two hours after a `250`, reporting `5.1.1`.

> [!HINT] Hint
> First split by the first digit, then look at the enhanced code's middle digit: `1` is about addresses, `2` about mailboxes, `7` about security and policy.

**Solution.** (a) Record delivered (handed over), not "inboxed". (b) Probably greylisting; retry after a few minutes with backoff. (c) Hard bounce: record, suppress the address, notify the tenant. (d) Throttling: cut the rate for that destination and pool, keep the message queued with backoff, alert if it persists. (e) Mailbox full is reported with a `5xx` basic code but behaves like a temporary condition: many platforms treat it as a soft bounce, counting repeats and suppressing only after several over days. (f) An asynchronous hard bounce: match it to the message through the VERP envelope address, record a bounce event that overrides "delivered", and suppress the address.

### Medium: plan an IP warm-up

A tenant buys 4 dedicated IPs and wants to send 2 million marketing emails per day from them. Starting volume per IP is 2,000 per day, and volume can double every 2 days while metrics stay healthy. (1) How many days until the 4 IPs together reach 2 million per day? (2) What happens to the tenant's mail during warm-up? (3) Which signals should stop the doubling?

> [!HINT] Hint
> Find the per-IP daily target first, then count doublings from 2,000.

**Solution.** (1) Target per IP: 2,000,000 / 4 = 500,000 per day. From 2,000: 4,000, 8,000, 16,000, 32,000, 64,000, 128,000, 256,000, 512,000, which is 8 doublings. At one doubling every 2 days, about 16 days after the first day, so roughly two and a half weeks if nothing goes wrong. (2) The router sends each IP only its daily cap, choosing the most engaged recipients first; overflow goes through a warm shared pool or waits. (3) Rising deferrals (`421`, 4.7.x) from any major provider, a hard-bounce rate approaching 2%, complaint rates above about 0.1%, spam-folder placement seen with seed accounts, or a drop in the provider's reputation dashboard. Hold the volume flat (or reduce it) until the signals recover.

### Hard: design bounce and complaint processing

Design the component that receives asynchronous bounces and complaint reports for 1 billion messages per day, assuming 2% of messages produce an asynchronous bounce or complaint report. It must update suppressions within a minute, emit tenant webhooks, never lose a report, and cope with unparseable bounce formats.

> [!HINT] Hint
> Start with the volume. Then separate receiving durably from parsing, and think about how a message is identified when the body is garbage.

**Solution.**

1. **Volume.** 2% of 1 billion is 20 million reports per day ≈ 230 per second on average, perhaps 1,000-2,000 per second in bursts after campaigns. Reports are a few KB each, so about 100 GB per day.
2. **Receiving.** Inbound MX hosts for `bounces.<tenant domain>` and the feedback-loop addresses accept mail and write the raw message to durable storage (object storage plus a log entry) before answering `250`. If storage is unavailable they answer `4xx`, so the sender retries and nothing is lost.
3. **Identification.** The recipient address of the bounce is the VERP envelope sender, which encodes the message id (and is signed, so attackers cannot forge suppressions for arbitrary addresses). For ARF complaints, the original headers inside the report carry the message id header and the `Feedback-ID`.
4. **Parsing.** A parser reads DSN fields (`Status`, `Action`, `Diagnostic-Code`) when present, falls back to a library of known provider bounce texts, and classifies hard, soft, block or unknown. Unknown goes to a review queue with the raw text; the classifier is updated over time. Block classifications go to the deliverability alerting, not to suppressions.
5. **Effects.** For each classified report: append an event (idempotent on report id, since the same report can arrive twice), update the suppression store and publish an invalidation for the Bloom filter and caches, and enqueue the tenant webhook. Ordering per message matters (a late bounce overrides "delivered"), so events carry timestamps and the status view takes the latest relevant event.
6. **Latency.** With a log between receiving and parsing and an autoscaled parser pool, suppressions update within seconds; the one-minute goal leaves room for bursts.
7. **Reputation signals.** Aggregate bounces and complaints per tenant, campaign, IP and destination over sliding windows, feeding the campaign guard and the router's tenant-trust decisions.

## Quick revision {#quick-revision}

- An email sending platform accepts messages (202 plus idempotency key and category), prepares them (suppression, render, link rewriting, DKIM), routes them (lane, IP pool, provider), queues them per destination, and sends them over SMTP; feedback and tracking flow back as events.
- It is not a mailbox service; clarify which one the interviewer means.
- Estimates: 1 billion per day ≈ 11.6k/s, 58k/s at 5x; about 23 Gbit/s peak; render late (6 TB queued vs 150 TB rendered); about 12k SMTP connections; IPs are a reputation budget.
- SMTP replies: 2xx accepted (not inboxed), 4xx retry with backoff and jitter, 5xx permanent; enhanced codes (5.1.1 no user, 4.2.2 mailbox full, 4.7.x and 5.7.x policy and throttling).
- Two-level queueing: priority lanes with reserved capacity and IP pools, then per-destination (per MX provider) queues with adaptive rates.
- Retry for days for ordinary mail, minutes for codes; expire, never drop silently. Greylisting is passed by retrying.
- Provider failover needs a warm second route that already carries real traffic.
- SPF authorises sending IPs for the envelope domain, DKIM signs with a key published in DNS, DMARC requires an aligned pass and sets policy. Gmail and Yahoo require them for bulk senders, plus one-click unsubscribe and low complaint rates.
- Reputation signals: bounces, complaints, spam traps, engagement, volume patterns, authentication. Warm up new IPs and domains gradually.
- Bounces: synchronous or asynchronous (DSN, matched via VERP). Hard → suppress; soft → retry, suppress after repeats; block → alert and slow down, do not suppress recipients.
- Complaints arrive via feedback loops (ARF) or aggregate dashboards; suppress complainers.
- Templates: immutable versions, escaping, variable validation, multipart text and HTML, about 102 KB HTML before Gmail clips.
- Opens are unreliable (Apple Mail Privacy Protection, image proxies); clicks via signed redirects on the tenant's tracking domain; filter scanner clicks.
- One-click unsubscribe (RFC 8058): POST only, signed token, idempotent.
- Idempotency at three layers: API key, (campaign, recipient) natural key, record `250` before acking; the SMTP hand-off window means at-least-once.

## Key takeaways {#key-takeaways}

- The outcome of every email is decided by receivers you do not control; the architecture exists largely to earn and protect their trust.
- Separate urgency from destination: lanes with reserved capacity keep critical mail fast, and per-destination queues keep one slow receiver from blocking the rest.
- SMTP reply codes drive behaviour: retry temporary failures with backoff, stop on permanent ones, and treat policy blocks as a sender problem rather than an address problem.
- A suppression list fed by bounces, complaints and unsubscribes is checked before every send, and campaign guards stop bad lists before reputation is damaged.
- Templates must be versioned, escaped and validated; tracking links must be signed; unsubscribes must be one-click, POST-only and honoured promptly.
- Delivery is at-least-once: idempotency keys, natural keys in fan-out and careful ordering of "record, then acknowledge" make duplicates rare but cannot remove the SMTP hand-off window.
