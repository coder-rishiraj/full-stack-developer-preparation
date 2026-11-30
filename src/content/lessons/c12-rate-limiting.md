---
summary: Rate limiting caps how much work a caller may send so that one client, one bug or one traffic spike cannot take a service down for everyone. You will learn the token and leaky bucket algorithms, the difference between limiting rate and limiting concurrency, how servers shed load when they are already overloaded, and how to keep a multi-tenant service fair.
difficulty: intermediate
minutes: 55
objectives:
  - Explain what rate limiting protects against and where client-side and server-side limits belong
  - Implement a token bucket and trace how it allows bursts while enforcing an average rate
  - Compare token bucket, leaky bucket, fixed window and sliding window algorithms
  - Use Little's law to size a concurrency limit and explain why it reacts to slowness faster than a rate limit
  - Design load shedding and per-tenant fairness so that overload degrades the least important traffic first
---

## Introduction

Every service has a finite capacity. A database has a fixed connection pool, a server has a fixed number of CPU cores, and a downstream partner API allows only so many calls per second. When more work arrives than the service can do, requests queue, latency climbs, timeouts fire, clients [[c12-retries|retry]], and the extra retries make the queue longer still. A service that is 20% over capacity for a minute can end up serving almost nobody.

**Rate limiting** is the practice of capping how many requests a caller may make in a period of time, and rejecting or delaying the excess. It protects a service from four kinds of trouble: **abuse** (credential stuffing against `/login`, scraping), **accidents** (a client stuck in a retry loop, a batch job with no throttle), **flash crowds** (a sale, a viral post) and **noisy neighbours** (one tenant of a shared platform using everyone's capacity). It is also how commercial APIs enforce plan tiers: 100 requests per minute on the free plan, 10,000 on the paid one.

When a request is rejected for exceeding a limit, HTTP has a dedicated status code: `429 Too Many Requests` (RFC 6585), usually with a `Retry-After` header telling the client how many seconds to wait. A well-behaved client honours it.

This lesson goes beyond "count requests and say no". It covers *where* limits live, the algorithms that implement them, limits on concurrency instead of rate, what a server should do when it is overloaded anyway, and how to share capacity fairly between tenants.

## Before you start

- [[c12-retries]] — retries add load during failures; limits are how you contain them.
- [[c12-timeouts]] — overload shows up first as rising latency.
- [[c12-idempotency]] — a rejected request is often retried, which must be safe.
- Basic Java concurrency (`synchronized`, `Semaphore`) for the code examples.

## The intuition

Picture a nightclub. The fire code says at most 200 people inside. A bouncer at the door can enforce that in two ways. He can let in at most 10 people per minute, a **rate limit**, or he can let someone in only when someone else leaves, a **concurrency limit**. If people suddenly stay twice as long, the rate limit keeps admitting 10 a minute and the club overflows; the concurrency limit adapts automatically because nobody leaves. That difference matters a great deal for services, and we come back to it below.

The bouncer can also be fair or unfair. If one group of 500 arrives together, a first-come-first-served door lets them fill the club and everyone else waits outside. A fair door gives each group a share. And when the club is genuinely full and the queue is getting dangerous, the bouncer can turn people away at the door — **load shedding** — rather than let the corridor jam so nobody can move.

Where the analogy stops: a club's capacity is fixed by a fire code, while a service's real capacity changes minute by minute with deploys, cache hit rates and the health of its dependencies. Good limits account for that.

## Client-Side vs Server-Side Limits {#c12-client-vs-server-limits}

A rate limit can be enforced by the party **receiving** requests or by the party **sending** them, and production systems use both. **Server-side limits** protect a service from its callers: the server decides, counts and rejects. **Client-side limits** are self-restraint: the caller throttles itself so it stays under a limit it knows about, or so it does not overwhelm a dependency it cares about.

### Server-side limits

Server-side limiting is the only kind you can rely on, because you control it. Any client can be buggy, misconfigured or hostile. Server-side limits are usually layered from the edge inwards:

| Layer | Typical limit | Key |
|---|---|---|
| CDN / Web Application Firewall (WAF) | Coarse abuse and bot protection | IP address, fingerprint |
| API gateway | Plan quotas, per-route limits, `429` responses | API key, user id |
| Service middleware | Protect expensive endpoints and internal resources | User, tenant, route |
| Resource level | Connection pools, thread pools, queue sizes | Implicit: whoever holds the resource |

Each layer sees different information. The CDN sees IPs but not users; the gateway sees API keys; the service knows which endpoints are expensive. A login endpoint might allow 5 attempts per minute per account *and* per IP, regardless of plan, because the threat there is password guessing, not capacity.

The **key** a limit counts by matters as much as the number. Limiting only by IP blocks every user behind a corporate proxy or a mobile carrier's NAT, where thousands of people share one address, while an attacker with a botnet spreads across thousands of IPs. Prefer authenticated identities (API key, user, tenant) where you have them, and use IP limits as a coarse outer layer.

When several server instances share one limit, they need a shared counter, typically in Redis using an atomic Lua script or `INCR` with expiry ([[c10-rate-limiting]] covers the Redis implementations). An in-memory counter per pod limits each pod separately: with 10 pods, a "100 per minute" limit is really 1,000. Teams must also decide what happens when Redis is unreachable: **fail open** (allow everything, keeping the service available but unprotected) or **fail closed** (reject everything). Most public APIs fail open with a local per-pod fallback limit, because rejecting all traffic during a Redis blip is itself an outage. Login and other security-sensitive limits sometimes fail closed.

### Communicating limits to clients

A rejection should tell the client what to do next. Return `429` with `Retry-After`, and consider publishing the limit and remaining quota. Many APIs use `X-RateLimit-Limit`, `X-RateLimit-Remaining` and `X-RateLimit-Reset`; the IETF has a draft standard (`RateLimit` and `RateLimit-Policy` header fields, still a draft in 2026). Without `Retry-After`, clients guess, usually by retrying immediately, which makes things worse. Use `429` for "you, specifically, are over your limit" and `503 Service Unavailable` for "the service as a whole is overloaded" (see [[c12-load-shedding|load shedding]]); the distinction tells clients and dashboards whose problem it is.

### Client-side limits

Client-side limiting is cooperative. A well-written client:

- throttles itself below a dependency's published limit, for example with a token bucket set to 90% of a partner API's quota, so it rarely sees a `429` at all;
- honours `Retry-After` and backs off with [[c12-exponential-backoff|exponential backoff and jitter]];
- caps its own retries with a [[c12-retry-budgets|retry budget]];
- limits its own concurrency to a dependency, which is a [[c12-bulkheads|bulkhead]].

Client-side limits matter most inside your own system. Your services are each other's clients, and an internal batch job that hammers the orders service is just as damaging as an external abuser. Google's SRE book describes **client-side adaptive throttling**: each client tracks how many requests it sent and how many the backend accepted, and starts rejecting locally — without sending — once the ratio shows the backend is refusing work. Rejecting locally costs nothing, so the overloaded backend gets real relief.

The rule of thumb: server-side limits are for *protection* and must assume clients misbehave; client-side limits are for *good citizenship* and reduce wasted work, but never replace server-side protection.

## Token Bucket & Leaky Bucket {#c12-token-bucket-leaky}

The **token bucket** and the **leaky bucket** are the two classic algorithms for limiting a rate while tolerating some burstiness. Both picture a bucket with a fixed capacity, and both are cheap: a couple of numbers per key and constant-time work per request.

### Token bucket

A token bucket holds up to `capacity` tokens and is refilled at a steady `rate` tokens per second. Each request takes one token. If a token is available, the request is allowed; if the bucket is empty, it is rejected (or made to wait). Two parameters give it its character:

- `rate` is the **long-run average** the limiter allows;
- `capacity` is the **burst size** — how many requests can arrive at once after a quiet period.

Implementations do not run a timer to add tokens. They store the token count and the time of the last update, and on each request compute how many tokens have accumulated since then. This is called **lazy refill**.

```java title="TokenBucketDemo.java"
public class TokenBucketDemo {
    static final class TokenBucket {
        private final double capacity, refillPerSec;
        private double tokens;
        private long lastNanos;

        TokenBucket(double capacity, double refillPerSec, long nowNanos) {
            this.capacity = capacity;
            this.refillPerSec = refillPerSec;
            this.tokens = capacity;                 // start full: allows an initial burst
            this.lastNanos = nowNanos;
        }

        synchronized boolean tryAcquire(long nowNanos) {
            double elapsedSec = (nowNanos - lastNanos) / 1e9;
            tokens = Math.min(capacity, tokens + elapsedSec * refillPerSec);
            lastNanos = nowNanos;
            if (tokens >= 1) { tokens -= 1; return true; }
            return false;
        }
    }

    public static void main(String[] args) {
        long ms = 1_000_000L;
        TokenBucket b = new TokenBucket(5, 2, 0);   // burst 5, 2 requests/second
        StringBuilder burst = new StringBuilder();
        for (int i = 0; i < 7; i++) burst.append(b.tryAcquire(0) ? 'A' : 'R');
        System.out.println("t=0ms    7 requests: " + burst);
        System.out.println("t=400ms  1 request : " + (b.tryAcquire(400 * ms) ? 'A' : 'R'));
        System.out.println("t=500ms  1 request : " + (b.tryAcquire(500 * ms) ? 'A' : 'R'));
        System.out.println("t=1500ms 1 request : " + (b.tryAcquire(1500 * ms) ? 'A' : 'R'));
        StringBuilder later = new StringBuilder();
        for (int i = 0; i < 7; i++) later.append(b.tryAcquire(10_000 * ms) ? 'A' : 'R');
        System.out.println("t=10s    7 requests: " + later);
    }
}
```

```output
t=0ms    7 requests: AAAAARR
t=400ms  1 request : R
t=500ms  1 request : A
t=1500ms 1 request : A
t=10s    7 requests: AAAAARR
```

The clock is passed in as a parameter so the run is deterministic; production code would read `System.nanoTime()`. Trace the token count:

| Time | Tokens before | Refill | Decision | Tokens after |
|---|---|---|---|---|
| 0 ms (x7) | 5 | 0 | 5 allowed, 2 rejected | 0 |
| 400 ms | 0 | 0.4 s x 2 = 0.8 | 0.8 < 1, rejected | 0.8 |
| 500 ms | 0.8 | 0.1 s x 2 = 0.2 | 1.0, allowed | 0 |
| 1500 ms | 0 | 1.0 s x 2 = 2 | allowed | 1 |
| 10 s (x7) | 1 | 8.5 s x 2 = 17, capped at 5 | 5 allowed, 2 rejected | 0 |

Two behaviours stand out. The bucket allowed a burst of 5 immediately, then settled to one request every 500 ms. And after a long quiet period it did not "save up" more than 5: the `Math.min(capacity, ...)` cap is what stops a client that was idle for an hour from sending 7,200 requests at once.

In a distributed limiter the same two numbers (`tokens`, `last`) live in a Redis hash, and the read-refill-take-write sequence runs in a Lua script so it is atomic across instances. Spring Cloud Gateway's `RequestRateLimiter` filter does exactly this with `replenishRate` and `burstCapacity` settings. In-process libraries include Bucket4j, Resilience4j's `RateLimiter` and Guava's `RateLimiter` (which delays callers rather than rejecting them by default).

### Leaky bucket

The leaky bucket has two meanings in the literature, and it is worth knowing both.

As a **queue**, the leaky bucket is a bounded First-In-First-Out (FIFO) queue drained at a constant rate, like water leaking from a hole in the bottom. Requests that arrive when the queue is full overflow and are rejected. Its output is perfectly smooth: requests leave at exactly the drain rate no matter how bursty the input. That is ideal when the *downstream* needs a steady rate — a partner API that allows exactly 10 calls per second, or a network link. The cost is latency: requests wait in the queue, and a queue of 100 at 10 per second adds up to 10 seconds of delay.

As a **meter**, the leaky bucket tracks a "water level" that rises by one per request and drains at a constant rate; a request that would overflow is rejected immediately. This form is mathematically equivalent to a token bucket (the water level is just capacity minus tokens), and the names are often used interchangeably.

NGINX's `limit_req` module is a leaky bucket: with `burst=N` it queues up to N excess requests and releases them at the configured rate; adding `nodelay` forwards queued requests immediately while still counting them, which makes it behave like a token bucket.

### Window counters

Two simpler algorithms appear often, especially in Redis:

- **Fixed window**: count requests in each calendar minute (`INCR user:42:2026-01-01T09:05`) and reject above the limit. It is cheap but has a boundary problem: a client can send 100 requests at 09:05:59 and another 100 at 09:06:00, which is 200 in two seconds under a "100 per minute" limit.
- **Sliding window**: count requests in the last 60 seconds at every moment. The exact version (a **sliding log**) stores a timestamp per request, often in a Redis sorted set, which costs memory proportional to the limit. The **sliding window counter** approximates it by weighting the previous fixed window: at 15 seconds into the current minute, estimate `current + previous x 45/60`.

| Algorithm | Bursts | Memory per key | Typical use |
|---|---|---|---|
| Token bucket | Allows up to `capacity`, then average `rate` | Two numbers | API limits that tolerate bursts |
| Leaky bucket (queue) | Smooths bursts into constant output | Queue of requests | Shaping traffic to a strict downstream |
| Fixed window | Up to 2x at window boundaries | One counter | Simple quotas, daily limits |
| Sliding log | Exact | One entry per request | Low limits needing precision (login) |
| Sliding window counter | Approximately exact | Two counters | Large-scale API limits |

## Concurrency Limits {#c12-concurrency-limits}

A **concurrency limit** caps how many requests may be *in progress at the same time*, instead of how many may start per second. A request takes a permit when it starts and returns it when it finishes; when no permit is free, new requests are rejected or wait briefly.

### Why concurrency is the better signal

Concurrency, throughput and latency are linked by **Little's law**: in a stable system, the average number of requests in flight equals arrival rate multiplied by average time in the system.

`concurrency = throughput x latency`

A service handling 200 requests per second at 50 ms average latency has 200 x 0.05 = 10 requests in flight. Now its database slows down and latency rises to 500 ms. With a rate limit of 200 per second, the limiter keeps admitting 200 per second, and in-flight requests climb to 200 x 0.5 = 100. Each holds a thread and a connection; the pool runs out and the service collapses. With a concurrency limit of, say, 20, the service never has more than 20 requests in flight. Throughput falls to 20 / 0.5 = 40 per second, and the rest are rejected quickly — but the 40 succeed, threads are not exhausted, and the database is not buried under more queries while it is already slow.

That is the key property: **a concurrency limit reacts to slowness automatically**, because slow requests hold their permits longer. A rate limit only knows about arrival counts.

### A semaphore limit

```java title="ConcurrencyLimitDemo.java"
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

public class ConcurrencyLimitDemo {
    static final Semaphore permits = new Semaphore(3);   // at most 3 in flight
    static final AtomicInteger inFlight = new AtomicInteger();
    static final AtomicInteger maxSeen = new AtomicInteger();
    static final AtomicInteger rejected = new AtomicInteger();

    static void handle(CountDownLatch release) throws InterruptedException {
        if (!permits.tryAcquire()) {            // reject instead of queueing
            rejected.incrementAndGet();
            return;
        }
        try {
            maxSeen.accumulateAndGet(inFlight.incrementAndGet(), Math::max);
            release.await();                    // simulate a slow downstream call
        } finally {
            inFlight.decrementAndGet();
            permits.release();
        }
    }

    public static void main(String[] args) throws Exception {
        CountDownLatch release = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(10)) {
            for (int i = 0; i < 10; i++) {
                pool.submit(() -> { handle(release); return null; });
            }
            while (permits.availablePermits() > 0
                    || rejected.get() + inFlight.get() < 10) {
                Thread.sleep(5);                // wait until all 10 have arrived
            }
            release.countDown();
        }
        System.out.println("max in flight: " + maxSeen.get());
        System.out.println("rejected:      " + rejected.get());
    }
}
```

```output
max in flight: 3
rejected:      7
```

Ten requests arrive while the downstream is "stuck" (the latch is closed). Three take permits and block; the other seven find no permit and are rejected at once. The main thread waits until all ten have been decided, then opens the latch so the three finish and release their permits. The output is the same on every run because rejections happen while all three permits are held; which three threads win is up to the scheduler. Two details matter: `tryAcquire()` without a timeout rejects immediately instead of queueing, and `release()` sits in `finally` so an exception cannot leak a permit. A leaked permit is a permanent reduction in capacity.

### Choosing the limit

A fixed limit is sized from Little's law using healthy numbers plus headroom: if a dependency handles 500 requests per second at 20 ms, normal concurrency is 10, and a limit of 20–30 leaves room for spikes. Too low and you reject traffic you could have served; too high and the limit does nothing until you are already collapsing.

Because the right number changes with conditions, there are **adaptive concurrency limits** that adjust themselves using ideas from TCP congestion control. Netflix's open-source `concurrency-limits` library raises the limit while latency stays near its minimum and cuts it when latency rises (algorithms named Vegas and Gradient) or uses Additive Increase, Multiplicative Decrease (AIMD) on errors. Envoy proxy has an adaptive concurrency filter based on the same idea. These find the knee of the latency curve without anyone picking a number.

Thread pools and connection pools are concurrency limits too, just implicit ones. A Tomcat server with 200 worker threads cannot run more than 200 requests at once. The difference is that an explicit limit rejects fast, while an exhausted pool usually queues — and the queue is where latency hides.

## Load Shedding Under Overload {#c12-load-shedding}

**Load shedding** is deliberately rejecting some requests when a service is overloaded, so it can keep serving the rest well. Rate limits enforce agreements with callers; load shedding is a server protecting itself when, even with every caller inside their limits, total demand exceeds what it can do right now — because capacity dropped (a node died, a cache went cold) or demand spiked.

### Why rejecting work saves work

An overloaded server that tries to serve everything typically serves nobody. Requests queue; by the time a request reaches the front, its client has already timed out and gone away, so the server does the work for nobody. This is **goodput collapse**: throughput stays high, but useful throughput (responses delivered before the client gave up) falls toward zero. Rejecting a request early costs microseconds; serving a request whose client has left costs the full price and helps no one.

### How to shed

**Detect overload with a signal that reflects it.** Useful signals include in-flight request count (a concurrency limit), queue length or time spent waiting in the queue, CPU utilisation, and latency compared to normal. Queue *wait time* is especially good because it measures the very thing that makes requests useless.

**Reject early and cheaply.** Shed before parsing large bodies, opening database transactions or calling dependencies. Return `503 Service Unavailable` with `Retry-After`, and make the rejection path allocate as little as possible.

**Drop requests that cannot succeed.** If a request carries a deadline (gRPC propagates deadlines; HTTP services can pass a header — see [[c12-deadline-propagation]]) and has already waited past it, drop it instead of processing it. Some systems serve queues **Last-In-First-Out (LIFO)** under overload, because the newest request is the one whose client is most likely still waiting; Facebook has described using adaptive LIFO with Controlled Delay (CoDel) style queue timeouts for this.

**Shed by priority.** Not all requests are equal. A checkout request is worth more than a recommendations request; a user-facing request is worth more than a batch prefetch; a health check from the load balancer must not be shed at all, or the load balancer will remove a healthy instance and push its traffic onto the others. Google's SRE practice tags requests with a **criticality** (for example critical, sheddable) and sheds the lowest classes first. A simple implementation keeps separate concurrency limits per class, with sheddable traffic getting a smaller share that it loses first.

### Shedding and retries

Shedding only helps if the rejected requests do not come straight back. A `503` that triggers three immediate retries per client turns shedding into amplification. Clients must back off and respect `Retry-After`, and retry budgets cap the total. Shedding also pairs with [[c12-circuit-breakers|circuit breakers]] on the calling side: when a dependency sheds heavily, the caller's breaker opens and stops sending for a while. Related ideas are [[c12-backpressure]] (telling upstream to slow down rather than dropping) and [[c12-graceful-degradation]] (serving a cheaper response instead of none).

## Per-Tenant Fairness {#c12-fairness-tenancy}

**Per-tenant fairness** means sharing a service's capacity between tenants — customers, teams or API keys of a shared platform — so that one tenant's surge cannot starve the others. A single global limit protects the service but not the tenants: whoever sends the most traffic wins.

The program below compares a single shared limit with **max-min fair share**, where capacity is split equally, any tenant needing less than its share keeps only what it needs, and the leftover is split among the rest.

```java title="FairnessDemo.java"
import java.util.*;

public class FairnessDemo {
    public static void main(String[] args) {
        int capacity = 150;                         // requests per second we can serve
        Map<String, Integer> demand = new LinkedHashMap<>();
        demand.put("tenant-A", 900);                // noisy neighbour
        demand.put("tenant-B", 60);
        demand.put("tenant-C", 40);
        int total = demand.values().stream().mapToInt(Integer::intValue).sum();

        System.out.println("One shared limit (admitted in proportion to demand):");
        demand.forEach((t, d) -> System.out.printf("  %s gets %3d of %3d%n",
                t, d * capacity / total, d));

        System.out.println("Max-min fair share:");
        Map<String, Integer> granted = new LinkedHashMap<>();
        Map<String, Integer> left = new LinkedHashMap<>(demand);
        int remaining = capacity;
        while (!left.isEmpty() && remaining > 0) {
            int share = remaining / left.size();
            if (share == 0) break;
            Iterator<Map.Entry<String, Integer>> it = left.entrySet().iterator();
            while (it.hasNext()) {
                var e = it.next();
                int give = Math.min(share, e.getValue());
                granted.merge(e.getKey(), give, Integer::sum);
                remaining -= give;
                if (give == e.getValue()) it.remove(); else e.setValue(e.getValue() - give);
            }
        }
        demand.forEach((t, d) -> System.out.printf("  %s gets %3d of %3d%n",
                t, granted.getOrDefault(t, 0), d));
    }
}
```

```output
One shared limit (admitted in proportion to demand):
  tenant-A gets 135 of 900
  tenant-B gets   9 of  60
  tenant-C gets   6 of  40
Max-min fair share:
  tenant-A gets  55 of 900
  tenant-B gets  55 of  60
  tenant-C gets  40 of  40
```

With one shared limit, the service admits whatever arrives, so tenant A — sending 90% of the traffic — gets 90% of the capacity, and tenants B and C see 85% of their requests fail even though they are behaving normally. Max-min fairness first offers each tenant 50; C only needs 40, so the spare 10 is split between A and B, giving 55 each. B and C are almost fully served, and only A, the tenant causing the overload, absorbs the rejections. (The loop works in whole requests, so a share smaller than one is left unallocated.)

### Mechanisms

- **Per-tenant rate limits**: a token bucket per tenant, sized from their plan. This is the most common tool and stops any one tenant from exceeding its allowance, but on its own it does not use spare capacity when other tenants are quiet.
- **Per-tenant concurrency limits**: cap in-flight requests per tenant, so one tenant's slow, expensive queries cannot occupy every worker thread.
- **Fair queueing**: separate queues per tenant served in round-robin or **weighted** round-robin (a paying tenant gets weight 3, a free one weight 1). Work-conserving schedulers like this give a tenant more than its share when others are idle, and pull it back when they return.
- **Shuffle sharding**: assign each tenant to a small random subset of servers so that a tenant whose traffic poisons its servers affects few others; AWS uses this widely.
- **Quotas on expensive operations**: limit by cost rather than request count — rows scanned, CPU seconds, or GraphQL query complexity — because one report query can cost as much as 10,000 lookups.

### Practical concerns

Tenant identity must come from authentication, never from a header the client chooses freely. Limits per tenant multiply state: 100,000 tenants with per-route buckets is millions of keys, which is why distributed limiters use compact algorithms and expire idle keys. And fairness is a product decision as well as a technical one: equal shares, plan-weighted shares, or guaranteed minimums with burstable maximums all lead to different code. Write the policy down before implementing it. The distributed version of these limiters is designed in [[d10-rate-limiter]].

## In real systems

A typical public API stacks several of these mechanisms. The CDN blocks obvious abuse by IP. The gateway enforces a per-API-key token bucket from the customer's plan in Redis and returns `429` with `Retry-After`. Login, signup and password-reset routes have their own much stricter limits per account and IP. Inside the service, a concurrency limit protects each expensive dependency, and an adaptive load shedder returns `503` when queue wait time climbs, sparing health checks and checkout traffic. Clients — including the company's own mobile apps and internal services — use backoff with jitter and retry budgets.

Spring Boot services commonly use Bucket4j or Resilience4j's `RateLimiter` for in-process limits and Spring Cloud Gateway's Redis-backed `RequestRateLimiter` at the edge. Resilience4j's `Bulkhead` provides a semaphore-style concurrency limit. Kubernetes API servers use API Priority and Fairness, which combines priority levels with fair queueing among users — a production example of the last two sections together.

Dashboards for limits track `429` and `503` rates by route and by client, the top limited keys, and limiter-store latency. A sudden jump in `429`s for one client is usually a bug in that client; a jump across all clients usually means the limit is wrong or the service lost capacity.

## Trade-offs and alternatives

| Mechanism | Protects against | Weakness |
|---|---|---|
| Rate limit | Abuse, runaway clients, plan enforcement | Blind to slowness; a fixed number goes stale |
| Concurrency limit | Resource exhaustion when latency rises | Does not express commercial quotas |
| Load shedding | Overload from any cause | Needs priorities and good signals; rejected work must not retry at once |
| Per-tenant fairness | Noisy neighbours | State per tenant; policy complexity |
| Queueing instead of rejecting | Short bursts | Adds latency; long queues cause goodput collapse |
| Autoscaling | Sustained growth | Takes minutes; cannot react to second-scale spikes alone |

Limits always reject some legitimate traffic at the margin, so set them from measured capacity and review them. They are not a substitute for authentication or authorisation: a limit decides *how much*, never *whether* a caller is allowed at all.

## Common mistakes

- **Per-pod counters for a global limit.** Ten pods each allowing 100 per minute allow 1,000. Use a shared store, or divide the limit by the instance count and accept the imprecision.
- **Limiting after the expensive work.** Checking the limit after parsing, database calls or authentication of a costly kind wastes the capacity the limit was meant to protect. Check as early as possible.
- **No `Retry-After`.** Clients retry immediately and the limiter spends its time rejecting the same requests. Always tell clients when to come back.
- **IP-only limits.** They punish users behind shared NATs and barely slow down distributed attackers. Key on authenticated identity where possible.
- **Unbounded queues instead of rejection.** Queueing feels kinder than a `429`, but a long queue serves requests whose clients have already left.
- **Shedding health checks.** The load balancer marks a busy instance unhealthy, moves its traffic to the others and spreads the overload.
- **Fixed-window limits for security endpoints.** The boundary burst lets an attacker make twice the intended attempts; use a sliding log for small, sensitive limits.

## Interview perspective

**"Design a rate limiter for an API."** Clarify the key (API key, user, IP), the limit and whether bursts are acceptable, then pick token bucket for bursty APIs or sliding window for precise limits. Store state in Redis with an atomic Lua script, return `429` with `Retry-After`, place it at the gateway, and state the fail-open or fail-closed policy for when Redis is down. Strong candidates mention layered limits and the NAT problem with IP keys.

**"Token bucket versus leaky bucket?"** Token bucket allows bursts up to capacity and enforces an average rate; leaky bucket as a queue smooths output to a constant rate at the cost of latency. As meters they are equivalent.

**"Why would you use a concurrency limit instead of a rate limit?"** Little's law: when latency rises, a fixed rate admits more in-flight work and exhausts resources, while a concurrency limit admits less automatically.

**"The service is overloaded even though every client is within its limit. What do you do?"** Load shedding by priority, early cheap rejection with `503`, dropping requests past their deadline, and making sure clients back off.

## Practice

1. Change `TokenBucketDemo` to `capacity = 1`, `rate = 10`. Predict the output, run it, and explain which traffic pattern this configuration suits.
2. Implement a sliding window counter limiter (current and previous fixed windows) and show a timeline where a fixed window allows 2x the limit but your version does not.
3. A service handles 300 requests per second at 40 ms average latency. Compute the normal concurrency and propose a concurrency limit. What happens to throughput if latency becomes 400 ms?
4. Extend `FairnessDemo` with weights (A has weight 2, B and C weight 1) and compute weighted max-min shares.
5. Write the policy for what your gateway does when its Redis limiter store is unreachable, for (a) a public read API and (b) the login endpoint, with reasons.

```quiz
Q: A token bucket has capacity 10 and refills 1 token per second. It has been idle for an hour. How many requests can be accepted instantly?
- [ ] 3,600, one per idle second
- [x] 10, because tokens never exceed the capacity
- [ ] 1, because the rate is one per second
- [ ] 0, because idle buckets are reset
> Refill is capped at capacity, so an idle bucket holds at most 10 tokens. That cap is what limits burst size; without it a client could save up thousands of requests. The rate limits the long-run average, not the first burst.
```

```quiz
Q: A dependency's latency jumps from 50 ms to 1 s while traffic stays at 100 requests per second. What happens with a rate limit of 100/s compared with a concurrency limit of 20?
- [ ] Both keep in-flight work the same
- [ ] The rate limit rejects more requests than the concurrency limit
- [x] Under the rate limit in-flight requests grow from 5 to 100; the concurrency limit caps them at 20 and rejects the rest
- [ ] The concurrency limit lets in-flight requests grow but rejects new arrivals at 100/s
> By Little's law, in-flight = rate x latency: 100 x 0.05 = 5 before and 100 x 1 = 100 after. The rate limit is blind to latency and admits all 100 per second; the concurrency limit never exceeds 20 in flight, which protects threads and connections.
```

```quiz
Q: Which status code best signals that a server is shedding load because it is overloaded overall, not because this client exceeded its quota?
- [ ] 429 Too Many Requests
- [x] 503 Service Unavailable with Retry-After
- [ ] 400 Bad Request
- [ ] 408 Request Timeout
> 429 means this client is over its own limit. 503 says the service as a whole cannot handle the request right now, which tells clients and dashboards whose problem it is. Both should carry Retry-After so clients back off.
```

## Quick revision {#quick-revision}

- Rate limiting caps requests per period per key; reject with `429` + `Retry-After` (RFC 6585).
- Server-side limits protect you and must assume misbehaving clients; client-side limits (self-throttling, backoff, retry budgets, adaptive throttling) are good citizenship.
- Layer limits: CDN/WAF by IP, gateway by API key/plan, service by route/tenant, resource pools.
- Shared limits across pods need a shared store (Redis + Lua); decide fail-open vs fail-closed.
- Token bucket: `capacity` = burst, `rate` = average; lazy refill capped at capacity.
- Leaky bucket: as a queue, smooth constant output with added latency; as a meter, equivalent to token bucket.
- Fixed window: cheap, 2x boundary burst. Sliding log: exact, memory per request. Sliding counter: weighted approximation.
- Little's law: concurrency = throughput x latency; concurrency limits react to slowness, rate limits do not.
- Adaptive concurrency limits (Netflix concurrency-limits, Envoy) adjust using latency like TCP congestion control.
- Load shedding: reject early and cheaply with `503`, drop expired requests, shed lowest priority first, never shed health checks.
- Fairness: per-tenant limits, per-tenant concurrency, weighted fair queueing, shuffle sharding, cost-based quotas; max-min fair share.

## Key takeaways {#key-takeaways}

- Every service has finite capacity, and rate limits keep any one caller, bug or spike from consuming all of it.
- Enforce limits on the server, keyed by authenticated identity where possible, and tell clients when to retry.
- A token bucket gives you a burst size and an average rate with two numbers per key; a leaky-bucket queue smooths traffic for strict downstreams.
- Concurrency limits follow from Little's law and protect resources when latency rises, which rate limits cannot do.
- When overloaded anyway, shed low-priority work early so the work you do accept still succeeds.
- In multi-tenant systems a global limit protects the service but not the tenants; per-tenant limits and fair queueing make the noisy tenant absorb its own overload.
