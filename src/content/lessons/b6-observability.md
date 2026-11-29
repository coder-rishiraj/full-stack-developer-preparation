---
summary: Frontend observability is how a team finds out what users actually experienced in their browsers, not what the servers think happened. You will learn how to collect real-user telemetry and errors that can be grouped and traced, how to alert on client failures without drowning in noise, and how to use session replay without recording what you must not.
difficulty: advanced
minutes: 60
objectives:
  - Explain why server-side monitoring cannot see most frontend failures, and what a browser must report instead
  - Design a telemetry pipeline with batching, sampling, release tagging, source maps and trace correlation
  - Design client-side alerts based on user-impact rates, minimum volume and release comparison
  - Group JavaScript errors into actionable issues with fingerprints
  - Choose session-replay settings that respect consent and mask personal data by default
---

## Introduction

A team releases a new checkout page on a Tuesday. Server dashboards stay green: the API answers in 120 ms, error rates are flat, CPU is normal. Meanwhile orders drop by 8 percent. The cause, found two days later through a support ticket, is a `TypeError` thrown in older Safari versions when the page formats a date. The button rendered, the click did nothing, and no request ever reached the server. From the server's point of view, nothing happened at all.

This is the core problem **frontend observability** solves. Modern web applications run a large part of their logic in the browser — routing, rendering, validation, state, retries — on devices, networks and browser versions you do not control. **Observability** means being able to answer new questions about what your system did from the data it emits, without shipping new code to find out. Frontend observability applies that to the browser: every important client transition (a route change, a render, a click, a failed request, an exception) emits data that lets you reconstruct what the user experienced, on which release, on which device, and which backend calls were involved.

This lesson treats observability as a system-design topic: what the browser should report, how to get that data out reliably and cheaply, how to turn it into alerts that wake the right person for the right reasons, and how to use the most powerful and most dangerous tool, session replay, responsibly. The three nested concepts can each be read on their own:

1. [Telemetry and Real User Monitoring](#b6-telemetry)
2. [Alerting on client failures](#b6-alerting-fe)
3. [Session replay and privacy](#b6-session-replay)

## Before you start

- **Core Web Vitals** — LCP, INP and CLS and what they measure. See [[b3-core-web-vitals]] and [[b6-core-web-vitals-sd]].
- **Performance APIs** — `PerformanceObserver` and performance entries. See [[b3-performance-observer]] and [[b3-performance-api]].
- **Error handling in the UI** — error boundaries and error reporting in React. See [[b4-error-boundaries]], [[b4-error-reporting]] and [[b6-error-handling]].
- **The API layer** — one client through which every request goes, which is where trace headers are added. See [[b6-api-layer]].
- **CORS** — needed to send custom headers to other origins. See [[b3-cors]].

## The intuition

Think of a flight data recorder. An aircraft does not stream every sensor reading to the ground; that would be impossible. It records a well-chosen set of signals continuously and sends short status reports, so that after an incident investigators can reconstruct what happened, and during the flight the ground knows the essentials. Frontend observability works the same way. Each browser records a chosen set of signals — timings, errors, key interactions, request outcomes — and sends compact batches home. Aggregated across thousands of sessions, those batches tell you how the product is behaving in the field; for one specific session, they let you reconstruct one user's story.

The analogy breaks down in two ways. First, you have millions of "aircraft", most of which you will never look at individually, so **sampling** and **aggregation** matter far more than for one plane. Second, your recorder runs on someone else's device, using their bandwidth and battery, and sees their personal data. That makes cost and privacy first-class design constraints rather than afterthoughts.

## What server monitoring cannot see

It helps to list concretely what is invisible from the backend, because each item turns into a signal the browser must emit:

| Failure | Why the server misses it | Browser signal |
|---|---|---|
| JavaScript exception before a request is sent | No request reaches the server | Error event with stack, release, route |
| Slow page on a slow phone | Server responded fast; the device rendered slowly | LCP, INP, long tasks by device class |
| Request blocked by an ad blocker, CORS or offline | Request never arrives | Failed `fetch` with error category |
| Hydration mismatch or blank screen | HTML was served correctly | Render error, missing "page ready" mark |
| Button that does nothing (disabled, covered, broken handler) | No request | Rage clicks, dead clicks, funnel step drop |
| Old cached bundle talking to new API | Server sees "valid" requests with odd shapes | Release tag on every event |
| Third-party script failure | Not your server | Resource errors, CSP reports |

Some of these failures reach the server indirectly — a funnel metric drops — but too late and without a cause. The design goal is that each of them produces a specific, attributable signal within minutes.

## Telemetry and Real User Monitoring {#b6-telemetry}

**Telemetry** is the data an application emits about its own behaviour. **Real User Monitoring (RUM)** is telemetry collected from real users' browsers during real sessions, as opposed to **synthetic monitoring**, where scripted browsers load your pages from known locations on a schedule. Synthetic tests are repeatable and catch outages even at 3 a.m. with no traffic; RUM shows what users actually experience across the long tail of devices, networks and extensions that no lab reproduces. A mature setup uses both. This section designs the RUM side: what to collect, how to send it, and how to make it useful.

### What to collect

Frontend telemetry falls into four families. A good design names them explicitly, so every team emits the same shapes:

1. **Performance.** Core Web Vitals per page view: **Largest Contentful Paint (LCP)**, the time until the main content renders; **Interaction to Next Paint (INP)**, the responsiveness of interactions, which replaced First Input Delay as a Core Web Vital in March 2024; and **Cumulative Layout Shift (CLS)**, how much content jumps around. Add navigation timing (time to first byte), long tasks and, for SPAs, your own **route-change timings**, because the browser's built-in metrics mostly describe the initial page load, not client-side navigations. Google's `web-vitals` library computes the three vitals the same way Chrome does and reports them via callbacks such as `onLCP`, `onINP` and `onCLS`.
2. **Errors.** Uncaught exceptions (`window` `error` event), unhandled promise rejections (`unhandledrejection`), errors caught by error boundaries, failed network requests with their category (timeout, offline, 4xx, 5xx, CORS or blocked), resource load failures and CSP violation reports.
3. **Product and interaction events.** Route views, key funnel steps (cart viewed, payment submitted, payment succeeded), and interaction signals such as **rage clicks** (several clicks on the same element in quick succession) and **dead clicks** (clicks that produce no DOM change or navigation).
4. **Context.** The attributes that make every other event explainable: release version, route template (`/orders/:id`, not `/orders/81723`, so data groups by page and does not contain ids), browser and OS, device class, effective connection type where available, feature-flag variants, an anonymous session id and, when policy allows, an internal user id.

The single most valuable context attribute is the **release**. Every event must carry the version of the code that produced it. Without it, you cannot tell whether an error is new, which deploy introduced a regression, or whether old tabs running last week's bundle are behind a spike.

### Getting data out of the browser

Sending one request per event would cost the user battery and bandwidth and compete with your own traffic. Telemetry is therefore **batched**: events go into a queue, which is flushed when it reaches a size limit, after a time interval, and when the page is being hidden or closed.

```js title="reporter.js"
function createReporter({ send, maxBatch = 3, release }) {
  let queue = [];
  function flush(reason) {
    if (queue.length === 0) return;
    const batch = queue;
    queue = [];
    send(JSON.stringify({ release, reason, events: batch }));
  }
  function track(name, attrs = {}) {
    queue.push({ name, ...attrs });
    if (queue.length >= maxBatch) flush('size');
  }
  return { track, flush };
}

const reporter = createReporter({
  release: 'web@2026.11.3',
  send: (body) => console.log('beacon', body.length, 'bytes:', body),
});
reporter.track('route_view', { route: '/checkout' });
reporter.track('lcp', { value: 2140 });
reporter.track('js_error', { fingerprint: 'TypeError@CartTotal' });
reporter.track('click', { target: 'pay-button' });
reporter.flush('pagehide');
```

```output
beacon 180 bytes: {"release":"web@2026.11.3","reason":"size","events":[{"name":"route_view","route":"/checkout"},{"name":"lcp","value":2140},{"name":"js_error","fingerprint":"TypeError@CartTotal"}]}
beacon 97 bytes: {"release":"web@2026.11.3","reason":"pagehide","events":[{"name":"click","target":"pay-button"}]}
```

The reporter takes `send` as a parameter so it runs in Node here; the batch size of 3 is tiny to make flushing visible, where a real one would use something like 20 events or 10 seconds. The release is attached once per batch rather than per event, which saves bytes. The last batch is the interesting one: the final events of a visit are often the most important (an error just before the user gave up), and they are only delivered if you flush when the page goes away.

In a browser, `send` is typically `navigator.sendBeacon(url, body)`, which queues a small `POST` that the browser delivers even if the page is unloading, or `fetch(url, { method: 'POST', body, keepalive: true })`, which has the same property. Flush on the `visibilitychange` event when `document.visibilityState` becomes `'hidden'`, not on `unload` or `beforeunload`: on mobile, users often leave by switching apps, and those pages may be discarded later without any unload event ever firing. (This is browser-only behaviour and was not run here.) Both `sendBeacon` and `keepalive` requests have a size limit of about 64 KB of in-flight body per page, so keep batches small.

Two more delivery concerns belong in the design. Ad blockers commonly block well-known telemetry domains, so many teams send telemetry to a **first-party endpoint** (`/rum` on their own domain) that forwards to the vendor; this also lets you strip data server-side before it leaves your infrastructure. And telemetry must never break the page: the reporter catches its own errors, gives up quietly when offline (or stores a small amount to retry), and loads after the main content.

### Sampling

At scale you cannot afford, or need, every event from every session. **Sampling** keeps a representative fraction. The key design rule is to sample **by session, deterministically**, not by event at random: if each event is kept with probability 10 percent independently, you end up with fragments of every session and no complete stories. Hashing a session id gives every event in a session the same decision:

```js title="sampling.js"
// FNV-1a: a tiny, stable string hash, so the same session always gets the same decision
function hash32(text) {
  let h = 0x811c9dc5;
  for (let i = 0; i < text.length; i++) {
    h ^= text.charCodeAt(i);
    h = Math.imul(h, 0x01000193) >>> 0;
  }
  return h;
}

function isSampled(sessionId, rate) {
  return hash32(sessionId) / 0x100000000 < rate;
}

let kept = 0;
for (let i = 0; i < 100000; i++) if (isSampled(`session-${i}`, 0.1)) kept++;
console.log('kept of 100000 at 10%:', kept);
console.log('stable:', isSampled('session-42', 0.1) === isSampled('session-42', 0.1));
```

```output
kept of 100000 at 10%: 10101
stable: true
```

The hash maps each id to a number in [0, 1); keeping those below 0.1 keeps about 10 percent of sessions (10,101 of 100,000 here) and always makes the same choice for the same session. The same idea lets the backend sample traces consistently with the frontend if both use the same id.

Different signals deserve different rates. Errors are rare and valuable, so keep all of them (or a high rate with rate limiting so one broken release cannot flood the pipeline). Performance metrics are plentiful and statistical, so 1–10 percent of sessions is usually enough to compute stable percentiles on busy pages, though low-traffic pages may need more. When you sample, record the rate on each event so dashboards can scale counts back up.

### Making errors actionable: source maps and grouping

A production stack trace points into minified code: `at e (main.3f9a.js:1:48213)`. **Source maps** translate those positions back to your original files and lines. The design decision is where they live: generate them in the build, **upload them privately** to your error-tracking service keyed by release, and do not serve them publicly unless you are comfortable publishing your source. Then every error event carries the release, and the service maps its stack to the source of exactly that release.

Errors from scripts on other origins (a CDN-hosted bundle, a vendor script) show up as the useless message `Script error.` with no stack, because browsers hide cross-origin error details. Loading the script with `crossorigin="anonymous"` and serving it with an `Access-Control-Allow-Origin` header makes full details available.

Thousands of error events are useless until they are grouped into **issues**. A **fingerprint** is a key computed from an error so that occurrences of the same bug share it:

```js title="fingerprint.js"
function fingerprint({ name, message, stack }) {
  // Top frame of the (source-mapped) stack, without line and column numbers
  const frame = stack.split('\n')[1].trim().replace(/:\d+:\d+\)$/, ')');
  // Replace numbers so "user 17" and "user 99" land in the same group
  const shape = message.replace(/\d+/g, '<n>');
  return `${name}: ${shape} ${frame}`;
}

const reports = [17, 99, 17, 3].map((id) => ({
  name: 'TypeError',
  message: `Cannot read properties of undefined (user ${id})`,
  stack: `TypeError: ...\n    at CartTotal (src/cart/CartTotal.tsx:${40 + id}:12)`,
}));
reports.push({
  name: 'RangeError',
  message: 'Invalid time value',
  stack: 'RangeError: ...\n    at formatDate (src/lib/date.ts:8:3)',
});

const groups = new Map();
for (const r of reports) {
  const key = fingerprint(r);
  groups.set(key, (groups.get(key) || 0) + 1);
}
for (const [key, count] of groups) console.log(count, key);
```

```output
4 TypeError: Cannot read properties of undefined (user <n>) at CartTotal (src/cart/CartTotal.tsx)
1 RangeError: Invalid time value at formatDate (src/lib/date.ts)
```

Five events become two issues. Two normalisations made that happen: numbers in the message were replaced, so different user ids do not split the group, and line and column numbers were dropped from the frame, so the group survives small edits to the file. Real error trackers use richer versions of the same idea (several frames, ignoring framework frames), and let you override fingerprints for known cases. The trade-off is in both directions: too specific and one bug becomes a thousand issues; too coarse and two different bugs hide in one.

Error data also needs **filtering** at the source. Browser extensions, old crawlers and injected scripts throw errors in your page that are not your bugs; drop errors whose top frames are not in your own code, and maintain an ignore list for known noise (`ResizeObserver loop` warnings are a classic). Unfiltered noise is the main reason teams stop looking at error dashboards.

### Correlating the browser with the backend

The last piece connects a browser event to the server work it caused. The **W3C Trace Context** standard defines a `traceparent` request header that carries a trace id and a parent span id. If your API layer adds `traceparent` to every request and the backend's tracing (for example OpenTelemetry) continues that trace, then a slow checkout click in RUM links directly to the backend spans for the same request. For calls to another origin, the server must list `traceparent` in `Access-Control-Allow-Headers`, or the browser's CORS preflight will fail; and you should never send trace headers to third-party origins. OpenTelemetry provides a browser SDK that instruments `fetch` and document load in this way.

```mermaid title="One user action, traced across the boundary"
sequenceDiagram
  participant U as User
  participant B as Browser app
  participant A as API
  participant T as Telemetry endpoint
  U->>B: Clicks Pay
  B->>B: Start span "checkout.submit"
  B->>A: POST /orders, traceparent header
  A-->>B: 201 Created
  B->>B: End span, record duration and outcome
  B-)T: Batched beacon on size, timer or page hidden
```

### In practice

A concrete design for a mid-sized product might be: the `web-vitals` library plus route-change timings sampled at 10 percent of sessions; all errors, rate-limited per session, with fingerprints and private source maps; funnel events for the three revenue-critical flows; context on every batch (release, route template, device class, flags); delivery by `sendBeacon` to a first-party `/rum` endpoint on size, every 10 seconds and on page hide; `traceparent` added by the API client for same-origin APIs. Dashboards then show p75 LCP and INP per route and release, error-session rate per release, and funnel conversion — the inputs to the alerts below. [[b4-react-observability]] covers the React-specific instrumentation.

## Alerting on client failures {#b6-alerting-fe}

**Alerting** is the part of observability that interrupts a human: a page, a chat message or a ticket created automatically when data shows that users are being hurt. Client-side alerting is harder than server alerting because browser data is noisy (extensions, flaky networks, old devices), arrives with delay, and varies enormously in volume between noon and 3 a.m. An alerting design for the frontend answers three questions: what to alert on, when the data is strong enough to trust, and who receives it.

### Alert on user impact, not on raw counts

The tempting first alert is "more than 100 JavaScript errors in 5 minutes". It fails in both directions. At peak traffic, 100 errors may be normal background noise; at night, a release that breaks checkout for everyone may produce only 30. Raw counts scale with traffic, so they page you for traffic, not for problems.

Good frontend alerts are **rates of user impact**:

- **Error-session rate**: the share of sessions that hit at least one unhandled error, per release or route. Counting sessions instead of events stops one user with a stuck retry loop from looking like an outage.
- **Funnel success rate**: of sessions that started a critical flow (payment submitted), the share that reached success. This catches failures that throw no error at all, such as the dead button.
- **Performance percentiles**: p75 LCP or INP per key route crossing a budget. The 75th percentile is what Google uses to assess Core Web Vitals, and it ignores the extreme tail that a few broken devices create.
- **Client-observed API failure rate**: the share of requests that failed from the browser's point of view, including timeouts and network errors the server never logged.

These connect naturally to **Service Level Objectives (SLOs)**: a target such as "99.5 percent of checkout sessions complete without a client error over 30 days". The SLO leaves an **error budget** (0.5 percent), and alerts fire on the **burn rate**, how fast the budget is being consumed. A fast burn (for example the whole month's budget at the current rate within a few hours) pages someone; a slow burn opens a ticket. This vocabulary is the same as for backend SLOs, which makes frontend reliability discussable in the same meetings.

### Do not trust small numbers

A rate is only meaningful over enough data. Three errors in 40 sessions is 7.5 percent, which looks alarming and probably means one person on a broken extension. Every rule needs a **minimum volume**:

```js title="alert-rule.js"
function evaluate({ sessions, errorSessions }, { threshold, minSessions }) {
  if (sessions < minSessions) return 'insufficient data';
  const rate = errorSessions / sessions;
  return rate > threshold
    ? `ALERT ${(rate * 100).toFixed(2)}% > ${(threshold * 100).toFixed(2)}%`
    : `ok ${(rate * 100).toFixed(2)}%`;
}

const rule = { threshold: 0.02, minSessions: 500 };
console.log('03:00', evaluate({ sessions: 40, errorSessions: 3 }, rule));
console.log('12:00', evaluate({ sessions: 18000, errorSessions: 210 }, rule));
console.log('12:05', evaluate({ sessions: 17500, errorSessions: 610 }, rule));
```

```output
03:00 insufficient data
12:00 ok 1.17%
12:05 ALERT 3.49% > 2.00%
```

At 3 a.m. the window has too few sessions to judge, so the rule stays silent instead of paging on noise; low-traffic periods need longer windows or a different signal. At noon the same rule distinguishes a normal 1.17 percent from a real jump to 3.49 percent. Real systems add two refinements: requiring the condition to hold across consecutive windows (or a short and a long window together, as in multi-window burn-rate alerts) so one spike does not page, and comparing against the same hour last week instead of a fixed threshold for metrics with daily rhythms.

### Tie alerts to releases

Most frontend incidents are caused by a deploy. The most effective frontend alert is therefore **release comparison**: after a release reaches some share of traffic, compare its error-session rate, funnel success and p75 vitals with the previous release over the same period. A new issue fingerprint that appears only in the new release, affecting more than a small share of its sessions, is an excellent page-worthy signal, and the alert can name the release and link the issue.

This works best with **progressive delivery**: ship to a small percentage of users (a canary) or behind a feature flag, let the comparison run, then widen. Because flag variants are part of the telemetry context, an alert can point to the flag, and the fastest mitigation becomes turning the flag off rather than rolling back a deployment. Remember that old tabs keep running old releases for hours or days; a fix is not fully deployed until those sessions age out, which is one reason to prompt long-lived tabs to reload after a release.

### Routing and runbooks

An alert is only useful if it reaches someone who can act. Frontend alerts should route to the team that owns the affected route or feature (ownership metadata on routes makes this automatic), include the evidence (release, route, top issue, affected browsers, sample session links), and link a **runbook**: the first steps to take, such as checking the latest deploy, disabling the flag or checking the third-party status page. Keep the number of paging alerts small. Every alert that fires without requiring action trains people to ignore the next one; move such alerts to tickets or dashboards.

> [!TIP] Watch for silence
> Some of the worst failures show up as the *absence* of data: a bundle that fails to load cannot send telemetry at all. Alert on drops too — page views or RUM beacons per minute falling far below the same time last week — and keep a synthetic check that loads key pages and completes the critical flow.

## Session replay and privacy {#b6-session-replay}

**Session replay** records what happened on the page during a user's visit and plays it back as a video-like reconstruction: what the user saw, where they clicked, what they typed (if allowed), and what errors and requests happened along the way. It is the most powerful debugging tool frontend teams have, because it shows the context no metric captures — the cookie banner covering the button, the confusing form, the sequence of clicks before the crash. It is also the most privacy-sensitive, because by default it records everything the user sees and types. This section explains how replay works and how to design it so it does not record what it must not.

### How replay works

Most replay tools do not record video. They record the **DOM**: a full snapshot of the page's structure when recording starts, then a stream of changes captured with a `MutationObserver` (see [[b3-mutation-observer]]), together with mouse movements, scrolls, clicks, input changes and viewport resizes, each with a timestamp. The player rebuilds the DOM from the snapshot and applies the changes in order. The open-source library `rrweb` works this way, and many commercial tools are built on similar ideas.

That design has consequences. Recordings are compact compared with video and can be searched (find sessions where this error occurred, or where the user clicked "Pay" three times). But replay shows whatever the DOM contained, including personal data rendered on screen, and it may load images and stylesheets from your servers when played back, so what the viewer sees can differ from what the user saw if those assets changed. Canvas, video and cross-origin iframe content are generally not captured or only partially.

### Privacy is a design requirement, not a setting

Recording a person's screen in your product raises legal and ethical questions. Under the EU's General Data Protection Regulation (GDPR) and similar laws, replay data about identifiable people is personal data: you need a lawful basis (often consent, depending on the jurisdiction and what is captured), you must minimise what you collect, limit who can see it and for how long, and honour deletion requests. In the United States, session-replay vendors and their customers have faced lawsuits under state wiretapping laws. The details are a matter for your legal team; the architectural point is that **replay must be designed so that sensitive data is never captured in the first place**, rather than captured and hidden later.

The practical design follows from that:

- **Mask by default, unmask by exception.** Configure the tool so all text inputs are masked and, ideally, all page text is masked too, then explicitly unmask the elements that carry no personal data (navigation labels, button text). The opposite approach — record everything and mask known-sensitive fields — fails the first time someone adds a new field and forgets the mask.
- **Never record certain inputs at all.** Passwords, payment card fields, government ids, health information. Payment fields in the provider's iframe are not captured anyway, which is another benefit of the iframe architecture.
- **Redact before data leaves the browser.** Masking on the server or in the player is too late; the data has already been transmitted and stored.
- **Consent and scope.** Start recording only after the user has agreed where consent is required, and only on the pages where replay helps. Exclude account settings, messages and anything with sensitive content.
- **Sample and retain briefly.** Record a small fraction of sessions, plus sessions with errors, and keep recordings for days or weeks, not years. Restrict access to people who need it, and log who viewed what.

Here is the kind of redaction a recorder applies to text and input values before they are stored:

```js title="redact.js"
const EMAIL = /[\w.+-]+@[\w-]+\.[\w.]+/g;
const CARD = /\b(?:\d[ -]?){12,18}\d\b/g;

function redactText(text) {
  return text.replace(EMAIL, '[email]').replace(CARD, '[card]');
}

function maskInput(el) {
  const sensitive = el.type === 'password' || el.autocomplete?.startsWith('cc-')
    || el.dataset?.private === 'true';
  return sensitive ? '*'.repeat(el.value.length) : redactText(el.value);
}

console.log(redactText('Contact ana.ruiz+test@example.com about order 4411'));
console.log(redactText('Card 4242 4242 4242 4242 declined'));
console.log(maskInput({ type: 'password', value: 'hunter22' }));
console.log(maskInput({ type: 'text', autocomplete: 'cc-number', value: '4242424242424242' }));
console.log(maskInput({ type: 'text', value: 'blue sofa', dataset: {} }));
```

```output
Contact [email] about order 4411
Card [card] declined
********
****************
blue sofa
```

The element objects are plain stand-ins for DOM inputs so the code runs in Node. Inputs are classified by type, `autocomplete` hints and an explicit `data-private` attribute that teams add to anything sensitive; others are passed through pattern-based redaction. Note what this example does *not* prove: pattern matching misses personal data that has no fixed shape (a name, an address, a free-text medical note), and the masked password still reveals its length. That is exactly why the default should be to mask all text and unmask known-safe elements, with patterns as a second layer rather than the main one. Some teams also hide lengths by masking with a fixed number of characters.

### Connecting replay to the rest of observability

Replay is most useful when it is linked rather than browsed. Error events carry the replay id, so an issue in the error tracker links to the moments before the crash. Alert notifications include a few sample session links. Funnel dashboards link to sessions that dropped off at a step. Many tools also support **buffered recording**: the recorder keeps the last minute or so in memory and uploads it only if an error occurs, so you get context for failures without storing ordinary sessions at all — a good balance of privacy, cost and value.

> [!WARNING] Replay is not analytics
> Watching individual sessions is anecdote. Use replay to understand *why* something that metrics flagged is happening, not to decide *whether* it is happening. Decisions about product changes should rest on aggregated telemetry.

## In real systems

Most teams buy rather than build the collection and storage parts: error trackers such as Sentry, RUM and replay products from observability vendors, or the OpenTelemetry browser SDK feeding their own backend. The design work stays in-house: deciding the event schema and context attributes, the sampling policy, the first-party endpoint, source-map handling in the build, trace propagation in the API layer, the alert rules and routing, and the privacy configuration for replay. Large companies typically wrap the vendor SDK in a small internal module (`telemetry.track`, `telemetry.captureError`) so that switching vendors, adding redaction or changing sampling happens in one place — the same boundary idea as the API layer.

## Trade-offs and alternatives

| Choice | Benefit | Cost |
|---|---|---|
| High sampling rate | Finer slices (per route, per device) | Data cost, user bandwidth |
| First-party telemetry endpoint | Not blocked by ad blockers; server-side redaction | An extra service to run |
| Vendor SDK directly | Fast to adopt | Bundle size, third-party script risk, vendor lock-in |
| RUM only | Real conditions | Silent when traffic is zero or the bundle fails |
| Synthetic only | Repeatable, works with no traffic | Misses real devices, networks and extensions |
| Full session replay | Rich context | Privacy risk, cost, legal review |
| Error-only buffered replay | Context where it matters | Misses non-error confusion |

Telemetry is also a third-party script problem: a vendor SDK runs in your origin with full access, so it is subject to the governance in [[b6-fe-security-architecture]]. And it is a performance problem: telemetry code counts against your bundle and main-thread budget, so load it after the main content and keep the core reporter small.

## Common mistakes

> [!MISTAKE] Flushing telemetry on `unload`
> Mobile browsers often never fire `unload` when users switch apps, so the final events of the visit — frequently the most important ones — are lost. Flush on `visibilitychange` to `hidden` with `sendBeacon` or `fetch` with `keepalive`.

- **Events without a release tag.** You cannot attribute regressions or recognise old tabs. Attach the release to every batch.
- **Raw URLs as route names.** `/orders/81723` fragments dashboards and leaks ids. Report the route template.
- **Random per-event sampling.** Produces partial sessions. Sample deterministically by session id.
- **Alerting on raw error counts.** Pages for traffic peaks, stays silent at night. Alert on rates with minimum volume.
- **Public source maps by accident.** Upload them privately to the error tracker and keep them off the CDN unless you choose otherwise.
- **Replay that masks only known fields.** New fields leak. Mask all inputs and text by default.
- **Ignoring noise.** Extension errors and `Script error.` without stacks bury real issues. Filter at the source and add `crossorigin` to your own cross-origin scripts.

## Interview perspective

In frontend system-design interviews, observability usually appears as the last part of a design ("how would you know it works in production?") and is an easy place to stand out. A strong answer covers four things in order: what you measure (vitals per route, errors, funnel success, with release and device context), how it gets out (batched beacons, page-hide flush, sampling, first-party endpoint), how you act on it (rate-based alerts with minimum volume, release comparison, flags for mitigation, owners and runbooks), and what you will not collect (privacy defaults for replay and telemetry).

- *"Users report checkout sometimes does nothing. How would you find out why?"* Funnel success rate by release and browser, error issues on the checkout route, dead-click and rage-click signals, replay of failing sessions, trace correlation to see whether requests left the browser.
- *"How do you know a deploy broke something before users complain?"* Canary or flag rollout, release comparison of error-session rate and p75 vitals, new-issue alerts, synthetic checks for zero-traffic periods.
- Follow-up: *"Product wants session replay on every page."* Masking by default, consent, excluded pages, sampling plus error-buffered capture, retention and access controls.

## Practice

1. Write the event schema (names and attributes) for a checkout flow: which events, which context on every batch, which fields are banned for privacy.
2. Extend the reporter with a 10-second timer and a per-session cap of 50 error events, and describe how you would test that page-hide flushing works in a real browser.
3. Define an SLO and two alerts (one fast-burn page, one slow-burn ticket) for "search results render without error", including minimum volumes for night-time traffic.
4. Write a replay configuration policy for a banking dashboard: what is recorded, what is masked, which pages are excluded, how long recordings are kept and who can view them.

```quiz
Q: Why should telemetry sampling be decided per session with a hash of the session id, rather than per event at random?
- [ ] Hashing is cheaper than calling `Math.random()`
- [x] It keeps or drops all events of a session together, so sampled sessions are complete stories
- [ ] Random sampling cannot produce a 10 percent rate accurately
- [ ] Hashing makes the data anonymous
> Independent random choices per event leave a fragment of every session, so you cannot follow one user's path from route view to error. A stable hash gives every event in a session the same decision. Both approaches hit the target rate on average, and hashing an id does not anonymise anything by itself.
```

```quiz
Q: A rule pages when more than 100 JavaScript errors occur in 5 minutes. What is the main flaw?
- [ ] Five minutes is too long a window
- [ ] JavaScript errors should never trigger alerts
- [x] Raw counts scale with traffic, so it fires at busy times without a real problem and misses severe failures at quiet times
- [ ] It should count warnings as well
> Error counts rise and fall with the number of sessions. A rate such as the share of sessions with an error, with a minimum volume and ideally compared per release, measures user impact independent of traffic.
```

```quiz
Q: When should a page flush its last telemetry batch?
- [ ] On the `unload` event, which always fires when a page closes
- [ ] On `beforeunload`, after showing a confirmation dialog
- [x] When `visibilitychange` reports the page as hidden, using `sendBeacon` or `fetch` with `keepalive`
- [ ] Only when the batch is full
> On mobile, users leave by switching apps, and the page can be discarded later with no unload event at all. The `hidden` visibility state is the last reliable moment, and beacon-style requests survive the page going away. `beforeunload` dialogs harm users and also do not fire reliably.
```

```quiz
Q: Which session-replay configuration best protects users' personal data?
- [ ] Record everything and restrict who can watch recordings
- [ ] Mask password fields and card fields, record the rest
- [x] Mask all text and inputs in the browser by default, unmask known-safe elements, exclude sensitive pages
- [ ] Record everything and blur sensitive areas in the player
> Data that is captured and transmitted is already collected, whatever the player shows later. Masking only known fields leaks every new field someone forgets to tag. Default masking in the browser means sensitive data never leaves the device.
```

## Quick revision {#quick-revision}

- Server dashboards miss client exceptions before requests, slow devices, blocked requests, dead buttons and old bundles. The browser must report them.
- RUM = real sessions; synthetic = scripted checks. Use both; synthetic covers zero traffic and failed bundles.
- Collect four families: performance (LCP, INP, CLS, route timings), errors (uncaught, rejections, boundaries, network categories, CSP), product events (funnels, rage and dead clicks), context (release, route template, device, flags).
- Batch events; flush on size, timer and `visibilitychange` → `hidden` with `sendBeacon` or `keepalive` (~64 KB limit). First-party endpoint avoids blockers.
- Sample per session with a stable hash; keep all errors (rate-limited); record the sample rate.
- Private source maps keyed by release; `crossorigin` + CORS to avoid `Script error.`; fingerprints normalise messages and drop line numbers; filter extension noise.
- `traceparent` (W3C Trace Context) from the API layer links RUM to backend traces; allow it in CORS; never send to third parties.
- Alert on rates of user impact (error-session rate, funnel success, p75 vitals, client-observed API failures) with minimum volume, consecutive windows and SLO burn rates.
- Release comparison and flag-based rollout are the strongest frontend alerts and mitigations. Alert on missing data too.
- Replay records DOM snapshots plus mutations. Mask everything by default in the browser, exclude sensitive pages, obtain consent where required, sample, keep briefly, restrict access, link from errors.

## Key takeaways {#key-takeaways}

- The browser is where users experience your product, and much of what goes wrong there is invisible to servers.
- Every event needs context — above all the release — or it cannot be attributed or acted on.
- Get data out cheaply and reliably: batching, page-hide flushing, session-level sampling and a first-party endpoint.
- Error data becomes useful only through source maps, fingerprint grouping and noise filtering.
- Alert on user-impact rates with enough volume, compare releases, and route alerts to owners with runbooks.
- Session replay is valuable context, but only when sensitive data is masked in the browser by default and consent, scope and retention are designed in.
