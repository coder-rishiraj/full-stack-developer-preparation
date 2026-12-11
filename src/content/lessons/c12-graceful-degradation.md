---
summary: Graceful degradation means a service keeps its most important functions working, in a reduced form, when dependencies fail or load is too high — instead of failing completely. You will learn how to rank features, switch non-critical ones off, serve last-known-good data, choose safe defaults, protect critical traffic under stress, and tell users honestly what is limited.
difficulty: intermediate
minutes: 50
objectives:
  - Classify a product's features into criticality tiers and design a degradation matrix from them
  - Implement a fallback chain from a live call to stale cache to a safe default, and justify each step
  - Decide when stale data or a default response is safe and when it is dangerous
  - Design priority lanes that protect critical traffic during overload
  - Design user-facing messaging that is honest about degraded behaviour
---

## Introduction

A modern product page is assembled from many services: catalogue, pricing, inventory, reviews, recommendations, personalisation, search suggestions, analytics. Suppose the recommendations service goes down. A naive page handler calls it, gets an exception, and returns HTTP 500. The customer sees an error page and cannot buy anything — because a "you might also like" box failed.

**Graceful degradation** is the discipline of making sure that does not happen. When a part of the system fails or is overloaded, the service keeps delivering its **core function**, giving up less important features first. The product page loads without the recommendations box; checkout still works; perhaps search falls back to a simpler index. Users get a *reduced* experience rather than *no* experience.

The idea is old — buildings have emergency lighting, aircraft have backup instruments — but in distributed systems it needs deliberate design, because by default failures propagate: an exception bubbles up, a timeout holds a thread, an error becomes a 500. Degradation has to be decided **before** the outage, by people who know which features matter most, and built into code paths that are tested. Deciding during the incident is too late.

This lesson closes a sequence. Timeouts ([[c12-timeouts]]) and circuit breakers ([[c12-circuit-breakers]]) *detect* that a dependency is failing; bulkheads ([[c12-bulkheads]]) and backpressure ([[c12-backpressure]]) *contain* the damage. Graceful degradation decides **what to give the user instead**.

## Before you start

- **Circuit breakers and fallbacks** — what happens when a breaker is open. See [[c12-circuit-breakers]] and [[c12-fallback-on-open]].
- **Timeouts** — a fallback is useless if you wait 30 seconds before using it. See [[c12-timeouts]].
- **Caching basics** — cache-aside and time-to-live (TTL). See [[c10-cache-aside]].
- **Feature flags** — runtime switches for code paths. See [[c10-feature-flags]].

## The intuition

Think of an airline during a storm. Flights are delayed, but the airline does not shut down. It stops selling upgrades, suspends the lounge's hot food, prints paper boarding passes when the kiosks fail, and tells passengers clearly what is happening. What it never gives up is safety checks and getting people onto the planes that can fly. Some services were **switched off**, some were **replaced by simpler versions**, the most important flows were **protected**, and passengers were **told the truth**.

Those four moves are the whole lesson, and each maps to a section: disable non-critical features, fall back to stale or default data, prioritise critical traffic, and communicate. The analogy also shows the limit: the airline does not "degrade" safety checks. Some functions must either work correctly or stop — and knowing which ones is the first design step.

## Ranking features: the degradation matrix

Before writing any fallback, rank every feature by what the business loses when it is missing. A common scheme uses tiers:

| Tier | Meaning | E-commerce example | Degraded behaviour |
|---|---|---|---|
| 0 | Business stops without it | Checkout and payment | No fake fallback; queue the order or show a clear error, fix the dependency |
| 1 | Core experience | Product details, prices, cart | Serve cached data with care; reduce detail |
| 2 | Valuable but optional | Recommendations, reviews, search suggestions | Hide the section or show generic content |
| 3 | Invisible to users | Analytics beacons, A/B logging | Drop silently, count the drops |

From the tiers, write a **degradation matrix**: for every dependency, which features use it, what each feature does when it fails, and how that is triggered (timeout, breaker open, flag). The matrix exposes the most dangerous design flaw: a tier 0 path that **synchronously depends on a tier 2 service**. If checkout calls the recommendations service to render "complete your order" suggestions, and that call has no timeout or fallback, then recommendations is effectively tier 0. Find these dependencies in the matrix and remove or guard them.

Tiers are a **product decision**. Engineering implements the fallbacks, but whether a stale price is acceptable, or whether the page may hide reviews, is a question for the product owner, and sometimes for legal.

## Disable Non-Critical Features {#c12-feature-degradation}

**Feature degradation** means turning off lower-tier features — automatically or by an operator's switch — so that the critical features keep working and the failing or overloaded dependency gets relief. It is the most direct form of graceful degradation: instead of trying to produce the feature in a worse way, you skip it.

### Two reasons to switch something off

The first is **failure**: the recommendations service is down, so the page skips the recommendations call and renders without that box. The second is **load**: everything is up, but the database is near capacity during a sale, so expensive optional features — personalised sorting, real-time "12 people are viewing this", review aggregation — are switched off to free capacity for checkout. The second reason is easy to forget and often more valuable: optional features can consume a surprising share of resources, and turning them off is faster than adding capacity.

### Mechanisms

A **kill switch** is a feature flag whose purpose is to disable a feature in production quickly, without a deployment. Flags read from a flag service or configuration store can be changed in seconds; each flag check should be a cheap in-memory lookup, with a safe value if the flag service itself is unavailable — for kill switches, that usually means "feature stays on", unless the flag exists specifically for an ongoing incident.

```java title="ProductPageService.java"
public ProductPage render(String productId, User user) {
    Product product = catalog.get(productId);          // tier 1: must succeed
    ProductPage page = new ProductPage(product);

    if (flags.isEnabled("recommendations")) {          // tier 2: optional
        page.setRecommendations(
                recommendations.forProduct(productId)  // timeout + breaker inside
                        .orElse(List.of()));           // failure -> empty section
    }
    if (flags.isEnabled("live-viewer-count") && !loadMonitor.isHigh()) {
        page.setViewerCount(viewers.count(productId)); // dropped first under load
    }
    return page;
}
```

The structure matters more than the details. The tier 1 call is outside any `if`, and its failure is a real error. Each optional section is guarded twice: by a flag an operator can flip, and by a fallback (`orElse(List.of())`) that takes effect automatically when the client's timeout or circuit breaker fires. The live viewer count is also dropped by a load signal, an example of **automatic** degradation: the service watches its own pressure (CPU, queue depth, p99 latency, database pool usage) and sheds optional work before the critical path suffers.

### Making it real

- **Render around holes.** The UI must handle a missing section — no blank box, no layout jump, no spinner that never finishes. Front-end components should treat optional data as optional.
- **Fail independently.** Fetch optional sections in parallel with their own timeouts, so one slow optional service does not delay the page by its full timeout. A common approach is to give the whole page a deadline and render whatever has arrived.
- **Async instead of off.** Some features can be postponed instead of removed: write the review, enqueue the confirmation email, compute loyalty points later. The user's action succeeds; the side effect catches up.
- **Read-only mode.** During a database migration or a primary failover, a service can keep serving reads from replicas and reject writes with a clear message — a large, coarse degradation that keeps most of the product usable.
- **Drill it.** Flip each kill switch in staging and, ideally, during game days in production ([[c12-chaos-testing]]). A fallback that has never run is a fallback that does not work.

```quiz
Q: Checkout calls the recommendations service synchronously, without a timeout, to show "frequently bought together". Recommendations is a tier 2 feature. What is its effective tier?
- [ ] Tier 2, because that is how the product team ranked it
- [x] Tier 0, because its failure can block checkout
- [ ] Tier 3, because it is not visible on the checkout page
- [ ] It has no tier until it fails
> A feature's real criticality is the highest tier of any path that synchronously depends on it
> without protection. Guard the call with a timeout and fallback, or move it off the checkout path,
> to bring it back to tier 2.
```

## Stale Cache / Last-Known-Good {#c12-stale-cache-fallback}

A **stale cache fallback** serves the most recent successful response — the **last-known-good** value — when a fresh value cannot be obtained. The data may be minutes or hours old, but for many features slightly old data is far better than none: a product description from an hour ago, yesterday's exchange-rate table for display purposes, a user's recommendations from this morning.

### How it differs from ordinary caching

Normal caching serves cached data to save work and expires it after a TTL. A stale fallback keeps data **beyond its normal TTL**, specifically for use when the source fails. You end up with two ages: a **freshness** limit (serve from cache without asking the source) and a longer **maximum staleness** (acceptable only as a fallback). Past maximum staleness the data is considered wrong rather than old, and you fall through to the next option.

The program below implements a three-step fallback chain: live call, then last-known-good if it is fresh enough, then a safe default that never touches the failing service. Time is passed in explicitly so the output is deterministic.

```java title="FallbackDemo.java"
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.function.Supplier;

public class FallbackDemo {
    record Recs(List<String> items, String source) {}
    record Cached(List<String> items, Instant storedAt) {}

    static final Duration MAX_STALENESS = Duration.ofHours(6);
    static final Map<String, Cached> lastKnownGood = new HashMap<>();

    // Live call first; on failure use the cache if it is fresh enough;
    // otherwise a safe default that never touches the failing service.
    static Recs recommendations(String user, Supplier<List<String>> live, Instant now) {
        try {
            List<String> items = live.get();
            lastKnownGood.put(user, new Cached(items, now));
            return new Recs(items, "live");
        } catch (RuntimeException e) {
            Cached c = lastKnownGood.get(user);
            if (c != null && Duration.between(c.storedAt(), now)
                    .compareTo(MAX_STALENESS) <= 0) {
                long mins = Duration.between(c.storedAt(), now).toMinutes();
                return new Recs(c.items(), "stale (" + mins + " min old)");
            }
            return new Recs(List.of("Bestsellers"), "default");
        }
    }

    public static void main(String[] args) {
        Instant t0 = Instant.parse("2026-12-11T09:00:00Z");
        Supplier<List<String>> healthy = () -> List.of("Kettle", "Teapot");
        Supplier<List<String>> down = () -> { throw new IllegalStateException("503"); };

        System.out.println(recommendations("ana", healthy, t0));
        System.out.println(recommendations("ana", down, t0.plusSeconds(40 * 60)));
        System.out.println(recommendations("ana", down, t0.plus(Duration.ofHours(7))));
        System.out.println(recommendations("ben", down, t0));
    }
}
```

```output
Recs[items=[Kettle, Teapot], source=live]
Recs[items=[Kettle, Teapot], source=stale (40 min old)]
Recs[items=[Bestsellers], source=default]
Recs[items=[Bestsellers], source=default]
```

The first call succeeds and records the result with its timestamp. Forty minutes later the service is down, and the 40-minute-old value is within the six-hour limit, so it is served — and labelled with its age, which the page can use to decide how to present it. Seven hours later the cached value is past maximum staleness and the chain falls through to the default. Ben has never had a successful call, so there is nothing to fall back to. Note that the `source` travels with the data: callers, logs and metrics can all see that this response is degraded.

In production the in-memory `HashMap` would be a bounded cache (Caffeine) or a shared store (Redis), and the live call would have a timeout and circuit breaker so the fallback happens in milliseconds rather than after a long wait.

### Stale-while-revalidate and stale-if-error

HTTP has standard versions of both ideas in `Cache-Control` extensions defined in RFC 5861 ([[c4-cache-control]]). `stale-while-revalidate=60` lets a cache serve a stale response for up to 60 seconds after it expires *while it fetches a fresh one in the background* — users get fast responses, and the source sees one refresh instead of a stampede. `stale-if-error=86400` lets a cache serve a stale response for up to a day if the origin returns an error. CDNs and reverse proxies support these to varying degrees, so check your provider's documentation; inside a service, the same logic can be implemented with a cache that refreshes asynchronously (Caffeine's `refreshAfterWrite` keeps serving the old value while a refresh runs).

### When stale is dangerous

Stale data is a **correctness trade**, and some data cannot be traded. A stale product description is harmless. A stale **price** shown on a product page may be acceptable with a short limit and a notice, but the price used at **final checkout** must be fetched from the authoritative source — charging a stale price can breach consumer-protection rules and the merchant's own terms. Stale **inventory** risks selling items that are gone; stale **permissions** risk granting access that was revoked; stale **account balances** risk overdrafts. The rule: decide per field, set a maximum staleness for each, and re-validate authoritative values at the moment a decision with consequences is made.

Also watch for **cache gaps**. Stale fallbacks only help for keys that were cached before the outage; a new product or a new user has nothing. Plan the next step in the chain (a default, or an honest error) for those cases.

```quiz
Q: The pricing service is down. Which use of a 2-hour-old cached price is the most defensible?
- [ ] Charging the customer at final checkout, since the price rarely changes
- [x] Showing it on the product page with a notice, and re-fetching the authoritative price before payment
- [ ] Showing it everywhere without a notice to avoid confusing users
- [ ] Never using stale prices for anything
> Display is a low-stakes decision that stale data can support if labelled; payment is a
> consequential decision that must use the authoritative value. "Never" is safe but discards a
> useful fallback for the browsing experience.
```

## Safe Default Responses {#c12-default-responses}

A **safe default response** is a pre-decided answer a service returns when it cannot compute the real one and has no usable cached value: an empty list, a generic set of items, a conservative decision, a neutral configuration. "Safe" is the important word — the default must be a value whose consequences are acceptable whatever the true answer would have been.

### Choosing the default

The right default depends on what a wrong answer costs. For **display data**, an empty or generic result is usually safe: no reviews section, bestsellers instead of personalised picks, a default avatar. For **decisions**, you must choose between **fail-open** (allow the action) and **fail-closed** (deny it), and the choice is about which error is worse:

| Decision | Wrong "allow" costs | Wrong "deny" costs | Usual default |
|---|---|---|---|
| Authorisation check | Data breach | User can't act for a while | Fail-closed |
| Fraud score on a small order | A small fraudulent order | A lost legitimate sale | Often fail-open below a threshold, with later review |
| Fraud score on a large order | Large loss | One delayed order | Fail-closed or send to manual review |
| Rate limiter's store unavailable | Some excess traffic | Blocking all users | Often fail-open, with local per-instance limits as a backstop |
| Feature-flag service unavailable | — | — | Last known flag values, then coded defaults |

Note the fraud example: the default can be **graduated** by risk — allow small orders, hold large ones for review. A default is not one value for every request; it is a policy.

### Defaults that look like real data

The most damaging defaults are those that callers cannot tell apart from real answers. An inventory service that returns `0` when the database is down will cause the product page to show "Out of stock", the search service to hide the item, and the ads system to stop advertising it — every caller acts on a value that was never true. Returning `inStock: true` is worse. A safer response is **explicitly unknown**: an `Optional.empty()`, a field such as `"availability": "unknown"`, or a response flag `"degraded": true` that callers handle deliberately.

```java title="Making a default visible to callers (fragment)"
public record Availability(Status status, Integer quantity) {
    public enum Status { IN_STOCK, OUT_OF_STOCK, UNKNOWN }
    public static Availability unknown() { return new Availability(Status.UNKNOWN, null); }
}
```

A caller that receives `UNKNOWN` can show "Check availability at checkout" rather than a false "Out of stock". The type forces the question "what do I do when this is unknown?" to be answered in code review rather than in production.

### Rules for fallback code

- **A fallback must not call the failing dependency again** — not directly, not through a helper that happens to call it. A fallback that retries the broken service doubles its load at the worst moment.
- **A fallback should be cheaper and more reliable than the primary.** Static values, in-process data or local caches are ideal; a fallback that calls a *different* remote service needs its own timeout and its own fallback, and is a new dependency to monitor.
- **Time out before falling back.** If the primary call waits 30 seconds, a perfect default still arrives 30 seconds late.
- **Count every default served** with a metric per dependency and reason. A rising fallback rate is often the first sign of trouble — and a fallback that is used permanently has silently become the feature.

```quiz
Q: An authorisation service is unreachable. Which default is safest for a "can this user delete the project?" check?
- [ ] Allow, because blocking users is bad for experience
- [x] Deny, with an error saying permissions could not be verified
- [ ] Allow if the user was allowed yesterday
- [ ] Return a random answer to spread risk
> A wrongly granted deletion is irreversible and a security failure; a wrongly denied one costs a
> retry later. Authorisation defaults fail closed. Reusing yesterday's answer ignores revocations,
> which are exactly the changes that matter.
```

## Priority Lanes Under Stress {#c12-priority-lanes}

**Priority lanes** separate incoming work by importance so that, when the system is overloaded, high-priority work keeps being served and low-priority work is delayed or dropped first. Disabling features reduces the *work per request*; priority lanes decide *which requests* get the capacity that is left.

### Why plain FIFO fails under stress

When a service is at capacity, first-in-first-out treats a customer's payment the same as a background crawler's request or a batch job's 10,000th API call. If low-value traffic makes up most of the load, it takes most of the capacity. The goal under stress is to protect the **requests that matter most to users and to the business**, which requires knowing a request's priority before spending resources on it.

### Classifying traffic

Priority is assigned as early as possible — at the API gateway or the first middleware — from facts available cheaply: the endpoint (`POST /checkout` versus `GET /recommendations`), the caller type (interactive user, internal batch, partner API, crawler), the customer's plan, or an explicit header set by an upstream service. A common set of classes is **critical** (checkout, login, payment callbacks), **default** (browsing), **sheddable** (prefetch, analytics, retries, batch). The priority then travels with the request across services — for example in a header — so downstream services can make the same decision.

### Implementing the lanes

| Mechanism | How it protects critical work |
|---|---|
| Separate pools or bulkheads per class ([[c12-bulkheads]]) | Critical traffic has reserved threads and connections |
| Separate queues per class ([[c12-queue-isolation]]) | Batch backlog cannot delay critical messages |
| Weighted fair scheduling | Each class gets a guaranteed share; spare capacity is shared |
| Priority-aware load shedding ([[c12-load-shedding]]) | As load rises, drop sheddable first, then default, never critical until last |
| Separate deployments | Critical paths run on their own instances, scaled separately |

A simple, robust policy is **shedding by threshold**: as a load signal (CPU, concurrency, queue wait time) crosses 70%, reject sheddable requests; at 85%, reject default; critical requests are rejected only when the service genuinely cannot serve them. Each rejected request gets a fast 503 or 429, so the client's retry logic can do its job.

### Pitfalls

**Starvation**: a strict priority queue serves low priority only when high priority is empty, which during a long incident means never. Use weighted sharing or reserve a minimum for each class. **Priority inflation**: if callers can set their own priority, every caller eventually sets "critical"; assign it server-side, or validate it against the caller's identity. **Retries as new traffic**: retries should usually be marked lower priority than first attempts, because during overload retries add load without adding demand ([[c12-retry-amplification]]). **Health checks**: liveness and readiness probes must not be starved, or the orchestrator will restart instances that are merely busy ([[c12-health-checks]]).

```quiz
Q: During overload, a strict priority queue always serves critical requests first. Batch jobs have not completed for 3 hours. What is the fix?
- [ ] Mark the batch jobs critical
- [x] Use weighted sharing or a reserved minimum so lower classes still make progress
- [ ] Remove prioritisation during incidents
- [ ] Increase the queue size for batch jobs
> Strict priority starves lower classes whenever higher ones are busy. Weighted fair scheduling or a
> reserved minimum guarantees progress while still favouring critical work. Promoting batch jobs
> defeats the lanes; a bigger queue only holds more starving work.
```

## Honest UX During Degradation {#c12-ux-degradation}

**Honest UX during degradation** means telling users, in plain language and at the right moment, which parts of the product are limited and what they can do about it — instead of hiding the failure, faking success, or showing a generic error. Degradation is only graceful if the person on the other side understands what is happening; a silent partial failure feels like a bug and erodes trust faster than a clear notice.

### What to tell users

Good degraded-mode messages are **specific, scoped and actionable**. "Search is limited right now — you can still browse categories" is better than "Something went wrong", because it says which part is affected and what still works. "Prices shown may be up to an hour old; you'll see the final price before you pay" explains a stale fallback and promises the safeguard. For actions, say whether the action happened: "Your order is received and will be confirmed by email within 30 minutes" is honest about an asynchronous fallback; "Order placed" followed by nothing is not.

Match the message to the scope. A small, missing recommendations box usually needs no message at all — the page simply does not show it. A feature the user explicitly tried to use (search, upload, payment) needs an inline message where they are looking. A service-wide degradation such as read-only mode deserves a banner, and often a status page link.

### Never fake success

The most harmful UX pattern is **pretending an action succeeded** when it did not: showing "Saved" when the write failed, or showing an empty cart because the cart service is down (the user concludes their items are gone). If the data could not be loaded, say so and offer a retry. If an action was queued instead of completed, say that it was queued. Users can work around a known limitation; they cannot work around a false belief.

### Designing it in

- **The API must carry degradation.** If a backend returns stale or default data, it should say so — a `degraded` flag, a `stale-as-of` timestamp, an `UNKNOWN` status — so the UI can render an honest message. Without this, the front end cannot tell a real empty list from a fallback.
- **Use the right status codes.** A 503 with `Retry-After` tells clients and SDKs to retry later; a 200 with partial data and a `degraded` field tells them to render what they have.
- **Preserve user input.** If a form submission fails during degradation, keep what the user typed so they can resubmit.
- **Avoid endless spinners.** Give each optional section a deadline and render its fallback state when the deadline passes.
- **Accessibility.** Announce dynamic status messages to screen readers (for example an ARIA live region) so the notice is not visual-only.
- **Coordinate with support and status pages.** When a banner appears, support staff should see the same information.

### Measuring it

Track a `degraded_mode_active` signal per feature, the fallback rate per dependency, and the user-facing outcomes during degradation (conversion, error clicks, retries). Synthetic monitoring should probe critical (tier 0) and optional (tier 2) paths separately, so you know that checkout works even while recommendations are failing. Load-test the degraded mode too: if every page falls back to a cache, can the cache handle full traffic?

```quiz
Q: The cart service is down. Which response best follows honest-UX principles?
- [ ] Show an empty cart, since no items could be loaded
- [ ] Show a generic "Something went wrong" page
- [x] Say the cart cannot be loaded right now, that items are safe, and offer a retry
- [ ] Redirect the user to the home page
> An empty cart is a false statement that makes users think their items are gone. A generic error
> hides which part failed and what still works. A specific, reassuring message with a retry
> preserves trust and gives the user a next step.
```

## How it works internally

A degradation-ready request handler is a small state machine per dependency: **try the primary within a deadline → on timeout, error or open breaker, run the next fallback → mark the response as degraded → record a metric**. The fallback order is designed so that each step is cheaper and more reliable than the one before.

```mermaid title="A fallback chain for one optional dependency"
flowchart TD
  A["Flag enabled?"] -->|"no"| X["Skip feature"]
  A -->|"yes"| B["Breaker closed?"]
  B -->|"no"| D["Last-known-good within max staleness?"]
  B -->|"yes"| C["Call with timeout"]
  C -->|"ok"| OK["Return live data, refresh cache"]
  C -->|"error or timeout"| D
  D -->|"yes"| S["Return stale data, degraded=true"]
  D -->|"no"| E["Return safe default, degraded=true"]
```

Three mechanisms trigger degradation. **Reactive** triggers are per call: timeouts, exceptions, an open circuit breaker. **Load-based** triggers come from the service's own pressure signals and drop optional work before resources run out. **Manual** triggers are kill switches an operator flips during an incident. A mature service has all three, because each catches failures the others miss: a breaker cannot see that the database is at 95% CPU, and an operator cannot react in milliseconds.

## In real systems

- **Streaming and media services** fall back to non-personalised rows when personalisation fails, and reduce video quality rather than stop playback.
- **E-commerce** sites hide reviews and recommendations, serve cached catalogue data, and switch to read-only mode during database maintenance, while protecting checkout with reserved capacity and priority.
- **Search** falls back from a rich index to a simpler one, or to cached results for popular queries.
- **Social feeds** serve a cached or less-ranked feed when the ranking service is slow.
- **Payment systems** take the opposite stance for the core action: they fail closed, or accept the payment request into a durable queue and confirm asynchronously — never invent success.
- **Operations**: degradation matrices per service, kill switches documented in runbooks, game days that flip them, and dashboards that show which features are degraded right now.

## Trade-offs and alternatives

Graceful degradation keeps revenue-critical paths working during partial outages, improves user experience, and takes pressure off a recovering dependency. Its costs are product effort (someone must define tiers and acceptable fallbacks), more code paths to write and test, and the **risk of hidden staleness**: fallbacks can quietly become permanent and mask a broken dependency for weeks unless fallback rates are monitored.

The alternatives are hard failure — simpler code, much worse experience — and a site-wide maintenance page, which is honest but gives up every feature to protect one. For **safety-critical** systems (medical devices, financial ledgers, industrial control), correctness may require stopping rather than degrading; there, the "degraded mode" is a safe stop, and that is itself a design choice to make deliberately.

## Common mistakes

- **The fallback calls the failing service** again, directly or indirectly, adding load at the worst moment.
- **Falling back after the full timeout.** Without a short timeout or an open breaker, the fallback is correct but 30 seconds late.
- **Stale data where correctness matters** — final prices, permissions, balances, inventory decisions.
- **Defaults indistinguishable from real data**, such as stock `0` for "unknown".
- **Silent degradation** with no user notice and no metric, so nobody notices that a feature has been on fallback for a month.
- **Tier 0 paths that depend on tier 2 services** synchronously.
- **Untested fallbacks** that throw `NullPointerException` the first time they run during a real incident.
- **Strict priority** that starves lower classes completely.

## Interview perspective

**"What is graceful degradation?"** Keep core functionality working in reduced form when dependencies fail or load is too high, rather than failing entirely. Then make it concrete with tiers: what stays, what is hidden, what is served stale.

**"The recommendations service is down — what happens on the product page?"** The call has a timeout and breaker; on failure, use last-known-good or generic bestsellers, or hide the section; the page and checkout are unaffected; a metric records the fallback; a kill switch can disable the call entirely to relieve the service while it recovers.

**"Is a stale price acceptable?"** Only with a business decision, a maximum staleness, and a visible notice on display surfaces — and never for the final charge, which must re-fetch the authoritative price.

**"Graceful degradation versus circuit breaker?"** The breaker is a *trigger* that detects failure and stops calls; degradation is the *behaviour* you choose when it triggers. Strong answers also mention priority lanes, load-based degradation, and honest UX, and name fail-open versus fail-closed with a reason.

> [!INTERVIEW] Show the matrix
> Sketching a small table — dependency, features affected, fallback, trigger, user message — answers most follow-up questions before they are asked, and shows that degradation is designed before the outage.

## Practice

1. Write a degradation matrix for a food-delivery app with these dependencies: restaurant catalogue, menu prices, courier-location tracking, payment, promotions, reviews and ETA prediction. Assign tiers and fallbacks, and mark one fallback that needs a product decision.
2. Extend `FallbackDemo` with a circuit breaker flag: when the breaker is open, skip the live call entirely. Add a counter per `source` and print it at the end.
3. An inventory service may time out. Design the response type and the product-page and checkout behaviour for `IN_STOCK`, `OUT_OF_STOCK` and `UNKNOWN`.
4. Design priority lanes for an API used by a mobile app, partner integrations and an internal nightly export. How is priority assigned, and what is rejected first when CPU passes 80%?
5. Write the user-facing message for each of: search degraded to cached results, read-only mode during a database failover, and an order accepted into a queue because the payment provider is slow.

## Quick revision {#quick-revision}

- Graceful degradation: keep the core working in reduced form; decide fallbacks before the outage, with product.
- Tiers: 0 = business stops (no fake fallback), 1 = core (careful stale), 2 = optional (hide/generic), 3 = invisible (drop).
- A feature's real tier = highest tier of any unprotected synchronous caller; remove tier 0 → tier 2 dependencies.
- Disable non-critical features via kill switches (flags), automatic fallbacks, and load-based shedding of optional work; render around holes.
- Last-known-good: keep data past TTL with a maximum staleness; label its age; HTTP `stale-while-revalidate` / `stale-if-error` (RFC 5861).
- Never use stale data for consequential decisions: final price, permissions, balances; re-validate at decision time.
- Safe defaults: generic/empty for display; fail-open vs fail-closed by which error costs more; make "unknown" explicit.
- Fallbacks: never call the failing dependency, cheaper than primary, short timeout first, metric for every use.
- Priority lanes: classify early, propagate priority, reserve capacity, shed sheddable → default → critical; avoid starvation and self-assigned priority.
- Honest UX: specific, scoped, actionable messages; never fake success; API carries `degraded` / staleness; preserve input.

## Key takeaways {#key-takeaways}

- Degradation is designed in advance: rank features, then decide for every dependency what users get instead.
- The best fallback is cheaper and more reliable than the primary and never touches the failing dependency.
- Stale and default data are correctness trade-offs; make them explicit, bounded and visible to callers.
- Under overload, protect critical work by priority and capacity reservation, without starving everything else.
- Tell users the truth about what is limited; silent or faked success costs more trust than a clear notice.
- Monitor fallback rates, or a temporary degradation quietly becomes the permanent behaviour.
