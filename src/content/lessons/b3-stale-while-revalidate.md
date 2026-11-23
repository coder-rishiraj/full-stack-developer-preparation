---
summary: stale-while-revalidate lets a cache answer instantly with a slightly out-of-date response while it fetches a fresh one in the background. You will learn how the Cache-Control extension works in browsers and CDNs, how to choose its window, and how the same pattern appears in service workers and data-fetching libraries such as SWR and TanStack Query.
difficulty: intermediate
minutes: 30
objectives:
  - Explain the three states a cached response can be in under max-age plus stale-while-revalidate
  - Trace which requests block on the network and which are answered from cache during and after the window
  - Choose max-age and stale-while-revalidate values for a resource based on how stale it may safely be
  - Compare the HTTP directive with the same strategy in service workers and in libraries like SWR and TanStack Query
---

## Introduction

Consider a product-listing API that changes a few times an hour. With `Cache-Control: max-age=60`, the first minute after a response is cached is instant, and then the next request after it expires blocks: the user waits for a full round trip to the server, perhaps 300 ms, perhaps two seconds on a bad connection. Every minute, some unlucky user pays that price, even though a one-minute-old list would have been perfectly acceptable for another few minutes.

**`stale-while-revalidate`** removes that wait. It is a `Cache-Control` extension, defined in RFC 5861, that gives a cache a second window after the freshness lifetime ends:

```http
Cache-Control: max-age=60, stale-while-revalidate=300
```

For the first 60 seconds the response is fresh and served from cache as usual. For the next 300 seconds it is stale, but the cache may still serve it **immediately**, and at the same time it sends a request to the server in the background to refresh its copy. The user who triggered the refresh gets the old data with no delay; the next user gets the new data. Only once the response is older than 360 seconds does a request block on the network again.

The name has become a general term. The same strategy is a service-worker pattern ([[b3-service-worker-cache]]), and the React data library [[b4-swr]] is named after it. This lesson starts with the HTTP directive and then connects it to those layers.

## Before you start

- **HTTP caching** — freshness lifetime, age, validation, `ETag`. See [[b3-http-caching]], especially [[b3-cache-validation]].
- **Cache-Control directives** — `max-age`, `no-cache`, `s-maxage`. See [[b3-cache-control-directives]].

## The intuition

A café keeps a pot of filter coffee. For the first 20 minutes after brewing, it is fresh and served without a thought. After that, the rule is: if a customer asks, pour from the pot — it is still drinkable — and *also* start brewing a new pot, so the next customer gets fresh coffee. Only if the pot has been sitting for over an hour is it thrown away, and the customer waits for a fresh brew.

The customer who arrives at minute 25 drinks slightly older coffee but does not wait. That is the trade: a bounded amount of staleness in exchange for never blocking within the window. Where the analogy stops: a café brews pots on a timer, but an HTTP cache only refreshes **when someone asks**. If nobody requests the resource during the window, no background refresh happens, and the next request after the window blocks.

## How it works

Write the response's age as `a`, its `max-age` as `M` and its `stale-while-revalidate` value as `S`. A cache that receives a request for a stored response is in one of three states:

| Age | State | What the cache does | Does the request wait? |
|---|---|---|---|
| `a < M` | Fresh | Serve from cache | No |
| `M ≤ a < M + S` | Stale, within the window | Serve from cache **and** revalidate in the background | No |
| `a ≥ M + S` | Stale, beyond the window | Revalidate (or fetch) before responding | Yes |

The background revalidation is an ordinary conditional request. If the response has an `ETag`, the server can reply `304 Not Modified` and the cache resets the age of its stored copy; otherwise it replaces the copy with the new `200` response. Either way, the stored response becomes fresh again.

```mermaid title="Request timeline with max-age=60, stale-while-revalidate=300"
sequenceDiagram
  participant U as User request
  participant C as Cache
  participant S as Server
  Note over C: t=0 stored, fresh until 60s
  U->>C: t=30s
  C-->>U: cached copy, no request
  U->>C: t=90s, stale but within window
  C-->>U: cached copy immediately
  C->>S: background conditional request
  S-->>C: 200 or 304, copy fresh again
  U->>C: t=500s, older than 360s
  C->>S: blocking request
  S-->>C: response
  C-->>U: fresh copy after a round trip
```

### Simulating the timeline

The program below implements the three-state rule and walks through a sequence of requests. A "virtual clock" in seconds stands in for real time, so the output is deterministic.

```js title="swr-timeline.js"
const MAX_AGE = 60;
const SWR = 300;
let version = 1;      // what the server currently holds
let stored = null;    // { body, storedAt }

function request(now) {
  const age = stored ? now - stored.storedAt : Infinity;
  if (age < MAX_AGE) return `t=${now}s age=${age}s fresh -> ${stored.body}`;
  if (age < MAX_AGE + SWR) {
    const served = stored.body; // answer with the stale copy first
    stored = { body: `v${version}`, storedAt: now }; // background refresh completes
    return `t=${now}s age=${age}s stale, in window -> ${served} (refreshed to v${version})`;
  }
  stored = { body: `v${version}`, storedAt: now };
  return `t=${now}s ${age === Infinity ? 'miss' : `age=${age}s too stale`} -> waited for v${version}`;
}

console.log(request(0));
console.log(request(30));
version = 2; // deploy
console.log(request(90));
console.log(request(100));
version = 3;
console.log(request(600));
```

```output
t=0s miss -> waited for v1
t=30s age=30s fresh -> v1
t=90s age=90s stale, in window -> v1 (refreshed to v2)
t=100s age=10s fresh -> v2
t=600s age=510s too stale -> waited for v3
```

Follow it through. At `t=90` the server already has `v2`, but the request that arrives gets `v1` without waiting, and the background refresh stores `v2`. Ten seconds later the next request gets `v2`, fresh. At `t=600` nobody has asked for 500 seconds, so the copy refreshed at `t=90` is 510 seconds old, past the 360-second limit and the request blocks. The simulation completes the background refresh instantly; in a real cache it takes a round trip, so a request arriving during that round trip still gets the old copy.

### Choosing the values

Two questions set the two numbers. **How stale may a user see the data without being told?** That is `max-age + stale-while-revalidate`, the worst case. **How often is the resource requested?** If the window is shorter than the typical gap between requests, background refreshes rarely happen and the directive does little. For a busy public API, `max-age=60, stale-while-revalidate=600` serves almost every request instantly with data at most 11 minutes old. For a price that must be exact, do not use it at all.

## Where it is supported

**Browsers.** Chromium-based browsers (since Chrome 75) and Firefox (since 68) honour `stale-while-revalidate` in their HTTP cache. Safari's support has lagged; check current compatibility data before depending on it. Browsers apply it to subresources — scripts, styles, images, `fetch` calls — and the background revalidation appears as its own request in DevTools. In a browser the benefit is mostly for *repeat use within a session*; a response that is days old is usually beyond the window.

**CDNs.** Most major CDNs (Cloudflare, Fastly, Akamai, Amazon CloudFront among them) support it, and this is where it matters most: one user's request triggers a background refresh at the edge, and thousands of other users never see a slow origin request. It also protects the origin from a **cache stampede**, where many requests for an expired item hit the server at once ([[d5-cache-stampede]]). Combine it with `s-maxage` to give the CDN a different policy from browsers:

```http
Cache-Control: public, max-age=0, s-maxage=60, stale-while-revalidate=600
```

Browsers revalidate every time; the CDN serves from the edge and refreshes in the background.

**Companion directive.** `stale-if-error=N`, from the same RFC, lets a cache serve a stale response for N seconds when revalidation fails with a `5xx` error or the origin is unreachable. CDN support is common; browser support is not.

## The same idea in other layers

### Service workers

A service worker can implement stale-while-revalidate for any request, regardless of headers and in every browser that supports service workers: answer from the Cache API, and in parallel fetch and update the cache. The [[b3-service-worker-cache]] lesson shows the code and simulation. Unlike the HTTP directive, there is no window: the cached copy is served however old it is, unless you add your own age check.

### Data-fetching libraries

[[b4-swr]] and [[b4-tanstack-query]] apply the pattern to application data in JavaScript memory. A component asking for `/api/user` immediately renders the cached value if there is one, while the library refetches in the background and re-renders with fresh data when it arrives. TanStack Query's `staleTime` plays the role of `max-age` (how long data counts as fresh and is not refetched), and `gcTime` controls how long unused data is kept. These libraries do not read `Cache-Control`; their refetch still goes through `fetch` and therefore through the HTTP cache, so a long `max-age` on the API can make the "fresh" refetch return the same old data.

### Next.js and static regeneration

Next.js's Incremental Static Regeneration (ISR) uses the same pattern for whole pages: a page regenerated at most every N seconds is served from cache, and a request after N seconds triggers regeneration in the background while still receiving the old page. When deployed behind a CDN, it is expressed with `s-maxage` and `stale-while-revalidate` headers.

## Common mistakes

**Using it for data that must be correct.** Account balances, stock levels at checkout and permissions should not be served stale. Fix: `no-cache` with an ETag, or `no-store`.

**Expecting it to refresh on a schedule.** Refreshes happen only when a request arrives inside the window. Fix: choose a window longer than the typical gap between requests, or warm the cache from a scheduled job at the CDN.

**Forgetting the worst case is `max-age + stale-while-revalidate`.** A team sets `max-age=3600, stale-while-revalidate=86400` and is surprised that users see day-old data. Fix: size the sum, not just `max-age`.

**Applying it to personalised responses without `private`.** The directive does not change who may store a response. Fix: keep `private` on user-specific data.

## Interview perspective

"What does `stale-while-revalidate` do?" — serve a stale cached response immediately for up to N seconds after expiry while revalidating in the background, so no user waits within the window. Strong answers add: it is triggered by requests, not timers; the worst-case staleness is `max-age + swr`; it shines at CDNs, preventing origin load spikes; and the same strategy exists in service workers and in SWR/TanStack Query. A follow-up may compare it with `stale-if-error` (only used when the origin fails) and with `no-cache` (always correct, always a round trip).

## Practice

1. With `max-age=30, stale-while-revalidate=90`, list the outcome of requests at 0, 20, 50, 60, 200 and 205 seconds, assuming each background refresh completes instantly. Check your answer by editing `swr-timeline.js`.
2. Add a `refreshing` flag to the simulation so that two requests arriving during a slow background refresh trigger only one request to the server.
3. Write `Cache-Control` for a public "trending articles" endpoint that may be up to 5 minutes old, where browsers should revalidate on every use but the CDN should answer from the edge.

```quiz
Q: With `Cache-Control: max-age=60, stale-while-revalidate=120`, a request arrives when the stored response is 100 seconds old. What happens?
- [ ] The request waits while the cache revalidates
- [x] The stale copy is returned immediately and the cache revalidates in the background
- [ ] The cache returns an error because the response expired
- [ ] The copy is returned and no revalidation happens until it is 180 seconds old
> 100 seconds is past the 60-second freshness lifetime but within the 120-second window after it, so the cache may serve the stale copy without waiting, provided it starts a background revalidation. A request after 180 seconds would wait.
```

```quiz
Q: A resource with `max-age=60, stale-while-revalidate=300` is requested once, then not again for 20 minutes. What does the next request experience?
- [ ] An instant response with a background refresh
- [x] A blocking request to the server, because the copy is older than 360 seconds
- [ ] An instant response with no refresh
- [ ] A 504 error
> Background refreshes are triggered by requests. With no requests during the window, the copy aged past `max-age + stale-while-revalidate` and can no longer be served without contacting the server.
```

## Quick revision {#quick-revision}

- `Cache-Control: max-age=M, stale-while-revalidate=S` (RFC 5861).
- Age < M: fresh, serve. M ≤ age < M+S: serve stale immediately and revalidate in background. Age ≥ M+S: block on the server.
- Worst-case staleness is M+S; refresh happens only when a request arrives.
- Background refresh is a normal conditional request (`304` resets age, `200` replaces).
- Support: Chrome 75+, Firefox 68+, most CDNs; check Safari. Pair with `s-maxage` for CDN-only policies.
- `stale-if-error`: serve stale when the origin fails; mainly CDNs.
- Same pattern: service-worker strategy, SWR / TanStack Query (`staleTime`), Next.js ISR.

## Key takeaways {#key-takeaways}

- stale-while-revalidate trades a bounded amount of staleness for never making users wait inside the window.
- It is driven by requests, so it helps busy resources most and does nothing for a resource nobody requests during the window.
- Choose the two numbers from the maximum acceptable staleness and the typical request rate.
- At a CDN it hides origin latency and prevents stampedes; in the browser it helps repeat requests within a session.
- The same idea appears in service workers and client data libraries, which operate on top of — not instead of — the HTTP cache.
