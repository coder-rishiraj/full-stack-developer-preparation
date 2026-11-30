---
summary: A circuit breaker stops calling a dependency that is failing, fails fast instead, and periodically checks whether the dependency has recovered. You will learn its three states, how failure-rate and slow-call thresholds decide when it trips, what to return while it is open, how it interacts with retries, and how to configure it with Resilience4j in Spring Boot.
difficulty: intermediate
minutes: 55
objectives:
  - Trace a circuit breaker through the closed, open and half-open states and explain what each state protects
  - Choose failure-rate, slow-call, window and minimum-call settings and predict when a breaker will trip
  - Design fallbacks for an open breaker, and recognise when failing fast is the right fallback
  - Explain how retries and circuit breakers interact and order them correctly
  - Configure a Resilience4j circuit breaker in a Spring Boot 3 service and monitor its state
---

## Introduction

A product page calls six services: catalog, pricing, inventory, reviews, recommendations and shipping estimates. One afternoon the recommendations service starts hanging; each call waits until a 2-second timeout fires. The product page keeps calling it on every request. Each waiting call holds a thread, and within a minute all 200 Tomcat threads in the product service are stuck waiting on recommendations. Now the product page cannot serve anything — not even the parts that never needed recommendations. One unhealthy, optional dependency has taken down a healthy service, and the services that call *it* are next. This chain is called a **cascading failure**.

The problem is not that recommendations failed; dependencies fail. The problem is that the caller kept paying the full cost of failure — a thread for two seconds — on every request, long after it was obvious the dependency was down. A **circuit breaker** fixes this. It wraps calls to a dependency, watches their outcomes, and when failures cross a threshold it **opens**: further calls fail immediately, without touching the network, for a cool-down period. After the cool-down it lets a few trial calls through to test whether the dependency has recovered, and **closes** again if they succeed.

The name comes from the electrical circuit breaker that cuts power when current is dangerous, protecting the wiring. Michael Nygard popularised the software pattern in *Release It!* (2007), Netflix's Hystrix library made it standard in Java microservices, and today Resilience4j, service meshes like Istio (as "outlier detection") and most cloud SDKs provide one.

A circuit breaker does two jobs. It **protects the caller**, by turning slow failures into instant ones so threads and connections stay free for healthy work. And it **protects the dependency**, by removing traffic while it is struggling so it has a chance to recover instead of being buried under requests and retries.

## Before you start

- [[c12-timeouts]] — a breaker counts timeouts as failures, so every protected call needs one.
- [[c12-retries]] — retries and breakers are designed to work together.
- [[c12-rate-limiting]] — the other half of protecting capacity.
- Basic Java and Spring Boot (beans, annotations) for the configuration examples.

## The intuition

Imagine you phone a colleague's desk to ask a question, and nobody answers. You try again five minutes later; still nothing. A sensible person stops calling every five minutes and assumes the colleague is out — they answer questions themselves for the next hour (a **fallback**), then try calling once (a **probe**). If the colleague picks up, normal calling resumes. If not, they wait another hour.

A naive program has no such judgement: it calls, waits for the full ring time, gives up, and calls again on the next request, thousands of times per second. A circuit breaker gives the program that judgement in the form of a small state machine.

Where the analogy breaks down: an electrical breaker stays open until a human resets it. A software breaker resets itself by probing, and it decides from statistics over many calls rather than from one bad event.

## Closed, Open & Half-Open {#c12-breaker-states}

A circuit breaker is a **state machine** with three states. Each state answers one question: should this call go to the dependency?

```mermaid title="Circuit breaker states"
stateDiagram-v2
  [*] --> Closed
  Closed --> Open: failure rate over threshold
  Open --> HalfOpen: wait duration elapsed
  HalfOpen --> Closed: trial calls succeed
  HalfOpen --> Open: trial calls fail
```

**Closed** is the normal state, named after a closed electrical circuit through which current flows. Every call goes through to the dependency, and the breaker records whether it succeeded or failed in a **sliding window** of recent calls. After each call it checks the failure rate in that window; if it crosses the threshold, the breaker moves to Open.

**Open** means the circuit is broken. Calls are rejected immediately without contacting the dependency — in Resilience4j they throw `CallNotPermittedException` — and the caller runs its fallback. Rejection takes microseconds instead of a full timeout, which frees threads at once. The breaker stays Open for a configured **wait duration** (for example 30 seconds).

**Half-Open** is the probing state. When the wait duration has elapsed, the breaker lets a small, fixed number of trial calls through while still rejecting the rest. If the trial calls succeed well enough, the dependency is presumed healthy and the breaker closes with a fresh window. If they fail, it reopens for another wait duration. Half-Open exists because jumping straight from Open to Closed would release the full flood of traffic onto a dependency that may only just be recovering — or not recovered at all.

### A breaker you can run

The program below implements those three states with a count-based window. The clock is passed in so the run is deterministic.

```java title="BreakerDemo.java"
import java.util.*;

public class BreakerDemo {
    enum State { CLOSED, OPEN, HALF_OPEN }

    static final class CircuitBreaker {
        private final int windowSize, minCalls, halfOpenCalls;
        private final double failureRateThreshold;
        private final long openMillis;
        private final Deque<Boolean> window = new ArrayDeque<>(); // true = failure
        private State state = State.CLOSED;
        private long openedAt;
        private int halfOpenTried, halfOpenFailed;

        CircuitBreaker(int windowSize, int minCalls, double threshold,
                       long openMillis, int halfOpenCalls) {
            this.windowSize = windowSize; this.minCalls = minCalls;
            this.failureRateThreshold = threshold; this.openMillis = openMillis;
            this.halfOpenCalls = halfOpenCalls;
        }

        boolean tryAcquire(long now) {
            if (state == State.OPEN && now - openedAt >= openMillis) {
                transition(State.HALF_OPEN, now);
            }
            if (state == State.OPEN) return false;
            if (state == State.HALF_OPEN) return halfOpenTried < halfOpenCalls;
            return true;
        }

        void record(boolean failed, long now) {
            if (state == State.HALF_OPEN) {
                halfOpenTried++;
                if (failed) halfOpenFailed++;
                if (halfOpenTried == halfOpenCalls) {
                    double rate = 100.0 * halfOpenFailed / halfOpenCalls;
                    transition(rate >= failureRateThreshold ? State.OPEN : State.CLOSED, now);
                }
                return;
            }
            window.addLast(failed);
            if (window.size() > windowSize) window.removeFirst();
            long failures = window.stream().filter(f -> f).count();
            double rate = 100.0 * failures / window.size();
            if (window.size() >= minCalls && rate >= failureRateThreshold) {
                transition(State.OPEN, now);
            }
        }

        private void transition(State to, long now) {
            System.out.printf("  [t=%4dms] %s -> %s%n", now, state, to);
            state = to;
            if (to == State.OPEN) openedAt = now;
            window.clear(); halfOpenTried = 0; halfOpenFailed = 0;
        }
    }

    static boolean downstreamHealthy;

    static String call(CircuitBreaker cb, long now) {
        if (!cb.tryAcquire(now)) return "rejected (fallback)";
        boolean failed = !downstreamHealthy;
        cb.record(failed, now);
        return failed ? "called, failed" : "called, ok";
    }

    public static void main(String[] args) {
        CircuitBreaker cb = new CircuitBreaker(10, 5, 50.0, 1000, 2);
        downstreamHealthy = false;                 // dependency goes down
        for (long t = 0; t < 700; t += 100) {
            System.out.printf("t=%4d %s%n", t, call(cb, t));
        }
        downstreamHealthy = true;                  // dependency recovers
        for (long t = 1400; t <= 1700; t += 100) {
            System.out.printf("t=%4d %s%n", t, call(cb, t));
        }
    }
}
```

```output
t=   0 called, failed
t= 100 called, failed
t= 200 called, failed
t= 300 called, failed
  [t= 400ms] CLOSED -> OPEN
t= 400 called, failed
t= 500 rejected (fallback)
t= 600 rejected (fallback)
  [t=1400ms] OPEN -> HALF_OPEN
t=1400 called, ok
  [t=1500ms] HALF_OPEN -> CLOSED
t=1500 called, ok
t=1600 called, ok
t=1700 called, ok
```

The configuration is a window of 10 calls, a minimum of 5 calls before the rate counts, a 50% threshold, a 1-second open period and 2 trial calls. The first four failures do not trip the breaker even though the failure rate is 100%, because the window has fewer than 5 calls — the **minimum number of calls** stops a breaker from opening on one or two unlucky requests at startup. The fifth failure brings the window to 5 calls at 100% and the breaker opens. Calls at 500 and 600 ms are rejected without reaching the dependency. At 1400 ms the 1-second wait has passed, so the next call moves the breaker to Half-Open and goes through as a trial; the second trial succeeds too, the trial failure rate is 0%, and the breaker closes. Transition logging, as here, is how you see a breaker's behaviour in production.

This sketch is single-threaded. A real implementation must be thread-safe, and in Half-Open must count permits *handed out*, not results recorded, or many concurrent requests could all pass as "trials" before the first result comes back. Resilience4j's ring-buffer windows and atomic state handle this.

### Extra states in practice

Resilience4j adds states for operators: `DISABLED` (always allow, no metrics), `METRICS_ONLY` (record and emit metrics but never open — useful for tuning thresholds on real traffic before enforcing them) and `FORCED_OPEN` (always reject — a manual kill switch for a dependency you know is broken). Moving in and out of these is done by calling methods such as `transitionToForcedOpenState()`, often from an admin endpoint.

One more practical point: in Resilience4j the move from Open to Half-Open happens lazily, on the first call after the wait duration, unless `automaticTransitionFromOpenToHalfOpenEnabled` is set, in which case a scheduler thread makes the transition on time. Lazy transition is cheaper; automatic transition makes metrics and dashboards reflect reality even when no traffic arrives.

## Error Rate & Slow-Call Thresholds {#c12-failure-thresholds}

The **thresholds** are the rules that decide when a closed breaker opens. Most modern breakers look at two rates over a sliding window: the **failure rate** (share of calls that failed) and the **slow-call rate** (share of calls that took longer than a duration threshold). Either one crossing its limit opens the breaker.

### The sliding window

The window defines which recent calls count. Resilience4j supports two kinds:

- **Count-based**: the last N calls, kept in a ring buffer. Simple and predictable; "50% of the last 100 calls failed".
- **Time-based**: calls in the last N seconds, aggregated into one bucket per second. Better when traffic varies a lot, because "the last 100 calls" might span two seconds at peak and an hour at night.

The window is combined with a **minimum number of calls**: the failure rate is not evaluated until at least that many calls are in the window. Without it, a breaker on a low-traffic endpoint would open on the first failed call (one failure out of one is 100%).

### Failure rate

The failure rate threshold is a percentage. With a 50% threshold over a 100-call window and a minimum of 20 calls, the breaker opens once at least 20 calls have been recorded and half of the recorded calls are failures.

The important design decision is **what counts as a failure**. A failure should mean "the dependency is unhealthy", not "the request was bad":

| Outcome | Count as failure? | Why |
|---|---|---|
| Timeout, connection refused, connection reset | Yes | Classic signs of an unhealthy dependency |
| `500`, `502`, `503`, `504` | Yes | Server-side failure |
| `429 Too Many Requests` | Usually yes | The dependency is telling you to back off |
| `400`, `404`, validation errors | No | The dependency is healthy; the request was wrong |
| Business rejection (card declined) | No | A correct answer you did not like |

Counting `404`s as failures means one client asking for non-existent ids can open the breaker for everyone. Resilience4j configures this with `recordExceptions` (count these), `ignoreExceptions` (neither success nor failure) and `recordFailurePredicate` for custom logic.

### Slow-call rate

A dependency can be "up" yet useless: every call succeeds after 4 seconds. Failure-rate-only breakers never trip on this, while callers burn threads exactly as they would on timeouts. The **slow-call threshold** handles it with two settings: `slowCallDurationThreshold` (for example 1 second — calls longer than this are slow) and `slowCallRateThreshold` (for example 60% — open when this share of calls is slow). Slow calls are counted even if they eventually succeed.

Set the duration threshold below the call's timeout. If the timeout is 2 seconds and the slow threshold is 3 seconds, a call can never be "slow"; it times out first and counts as a failure.

### Tuning by trade-off

Thresholds trade two kinds of mistake. **Too sensitive** (low threshold, small window, small minimum) and the breaker opens on normal noise — a brief spike of errors during a deploy — causing **flapping** between states and rejecting traffic that would have succeeded. **Too lenient** (high threshold, huge window) and it never opens during real outages, or opens only after thousands of slow failures. Sensible starting points for a user-facing dependency are a 50% failure rate, a time-based window of 10–60 seconds or a count window of 50–100, a minimum of 10–20 calls, and a slow-call threshold just under the timeout. Run in `METRICS_ONLY` mode, or compare against recorded incident traffic, before enforcing.

The wait duration is the other half: long enough for a typical incident to make progress (tens of seconds), short enough that recovery is noticed quickly. Resilience4j can grow it on repeated opens using an interval function with exponential backoff.

Defaults matter if you configure nothing. In Resilience4j 2.x the defaults are a 50% failure threshold, a count-based window of 100, a minimum of 100 calls, 60 seconds open, 10 permitted calls in Half-Open and a slow-call threshold of 60 seconds at 100%. A minimum of 100 calls is far too high for a low-traffic dependency, and a 60-second slow-call threshold effectively disables slow-call detection, so most services override them.

## Fallbacks When Open {#c12-fallback-on-open}

A **fallback** is what the caller does instead of calling the dependency, when the breaker is open or the call fails. The breaker makes failure fast; the fallback decides what the user experiences. Designing it is a product decision as much as a technical one, and it starts with one question: **how critical is this dependency to this request?**

### Fallback strategies

**Default or empty response.** For optional features, return something harmless. Recommendations unavailable: show the product page without the recommendations carousel. Reviews unavailable: show "Reviews are temporarily unavailable". This is the most common fallback and the reason optional dependencies benefit so much from breakers.

**Cached or stale data.** Return the last good value. A pricing service that is down can be replaced by prices cached five minutes ago; exchange rates from an hour ago are usually fine for display, though not for settlement. Mark stale data so downstream code and users can tell. Cache it on every successful call so it exists when you need it.

**Alternative source.** Call a secondary provider: a backup payment processor, a read replica, a simpler ranking algorithm computed locally. Make sure the alternative does not share the failure — a "fallback" that calls a different endpoint on the same broken service, or the same overloaded database, fails too and adds load.

**Degraded functionality.** Accept the request in a reduced form. An order service whose fraud-check dependency is open might accept low-value orders and queue high-value ones for manual review, or record the request and process it asynchronously once the dependency recovers.

**Fail fast with a clear error.** For a critical dependency with no safe substitute — charging a card, checking authorisation — the right fallback is often an honest, immediate error: `503` with `Retry-After`, or "Payments are temporarily unavailable, your card has not been charged". This is still far better than a 30-second hang, because the user gets an answer and the caller's threads stay free.

| Dependency | Criticality | Reasonable fallback |
|---|---|---|
| Recommendations | Optional | Empty list, hide section |
| Product prices | Important | Cached price with short staleness limit |
| Inventory count | Important | "In stock" from cache, verify at checkout |
| Payment processor | Critical | Secondary processor, or fail fast with clear message |
| Authorisation | Critical | Fail closed: deny |

The last row is a deliberate choice. Security checks must **fail closed**: if the permission service is down, deny access. A fallback that allows everything when the authoriser is unavailable turns an outage into a breach.

### Fallback pitfalls

A fallback is code that runs only during incidents, which makes it the least-tested code in the system. Exercise it with tests that force the breaker open, and in game days or chaos experiments ([[c12-chaos-testing]]). Keep fallbacks cheap and local: a fallback that does heavy computation or makes its own remote calls can overload the service at exactly the moment it is most stressed. And distinguish *why* the fallback ran — breaker open, timeout, or a business exception — because a `CardDeclinedException` should not be answered with "service unavailable". Resilience4j fallback methods can be overloaded by exception type for exactly this reason. For broader patterns, see [[c12-graceful-degradation]] and [[c12-default-responses]].

## Breakers vs Retries Interaction {#c12-breaker-vs-retry}

Retries and circuit breakers both respond to failure, but in opposite directions. A **retry** says "that probably failed by chance; try again". A **breaker** says "this keeps failing; stop trying". Used together correctly they complement each other: retries absorb brief, isolated failures, and the breaker takes over when failure is sustained. Used incorrectly they fight.

### Ordering: which wraps which

When both wrap the same call, there are two possible orders.

**Retry outside the breaker** — `Retry(CircuitBreaker(call))`. Each attempt passes through the breaker and is recorded as its own outcome. When failures accumulate, the breaker opens and the remaining attempts are rejected instantly with `CallNotPermittedException`. If the retry is configured not to retry that exception, the whole operation stops immediately. This is the usual recommendation, and it is Resilience4j's default aspect order in Spring Boot: Retry is the outermost decorator, then CircuitBreaker, RateLimiter, TimeLimiter and Bulkhead.

**Breaker outside the retry** — `CircuitBreaker(Retry(call))`. The breaker sees only the final outcome of the whole retry sequence. Three attempts that all failed count as one failure, so the breaker learns slowly, and the dependency absorbs every retry until the breaker eventually opens. This order is occasionally chosen on purpose, when you want the breaker to count logical operations rather than attempts, but it hides the true failure rate.

```mermaid title="Retry outside the breaker"
sequenceDiagram
  participant C as Caller
  participant R as Retry
  participant B as Breaker
  participant D as Dependency
  C->>R: call
  R->>B: attempt 1
  B->>D: request
  D-->>B: timeout, recorded as failure
  B-->>R: failure
  R->>B: attempt 2 after backoff
  Note over B: failure rate crossed, breaker opens
  B-->>R: CallNotPermittedException
  R-->>C: give up, run fallback
```

### Rules that make them cooperate

**Do not retry `CallNotPermittedException`.** It means "the breaker decided this dependency is down". Retrying it just spins until the retry limit and adds latency. Configure the retry's `ignoreExceptions` to include it.

**Count each attempt.** With retry outside the breaker, the breaker sees real attempt counts and opens sooner, protecting the dependency from the retry traffic. That matters because of retry amplification: three attempts per request triples the load on a failing dependency ([[c12-retry-amplification]]).

**Keep timeouts inside both.** Each attempt needs its own timeout, and the breaker should count timeouts as failures. A total deadline across all attempts stops a retry sequence from outliving the user's patience.

**Retry less when you have a breaker.** One or two retries with backoff and jitter cover isolated blips; sustained failure is the breaker's job. Long retry sequences delay the moment when the caller gives up and runs the fallback.

**Mind the half-open probe.** If many instances share a dependency, each has its own breaker, and they all reach Half-Open at about the same time after an outage. Each instance's trial calls plus any retries arrive together as a **probe storm** that can knock a recovering dependency over again. Keep `permittedNumberOfCallsInHalfOpenState` small, do not retry trial calls aggressively, and add randomness to the wait duration if your library supports it.

### Where breakers sit in a call chain

Every instance keeps its own breaker state, which is fine: each instance independently sees the dependency failing and opens on its own evidence. Shared, distributed breaker state is rarely worth the coordination cost. What you do need is aggregated monitoring across instances, so an alert fires when breakers for a dependency are open across the fleet. In a deep call chain, put breakers at each hop that calls a remote dependency, and let the outermost layer handle retries ([[c12-retries]] explains why retrying at every layer multiplies load).

## Resilience4j / Spring Patterns {#c12-resilience4j}

**Resilience4j** is the standard fault-tolerance library for modern Java. It replaced Netflix Hystrix, which has been in maintenance mode since 2018. Resilience4j is a set of small modules — `CircuitBreaker`, `Retry`, `RateLimiter`, `Bulkhead`, `TimeLimiter` and `Cache` — each a decorator around a functional interface (`Supplier`, `Function`, `CompletionStage`). In Spring Boot 3 applications it is used through the `resilience4j-spring-boot3` starter, configured in `application.yml` and applied with annotations. Spring Cloud CircuitBreaker offers a vendor-neutral abstraction over it, but most teams use Resilience4j directly.

The snippets below need the Resilience4j dependency and a Spring Boot application around them; they are not runnable on their own and were not run for this lesson.

### Programmatic use

```java title="InventoryClient.java"
CircuitBreakerConfig config = CircuitBreakerConfig.custom()
    .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.TIME_BASED)
    .slidingWindowSize(30)                         // seconds, for TIME_BASED
    .minimumNumberOfCalls(20)
    .failureRateThreshold(50)
    .slowCallDurationThreshold(Duration.ofMillis(800))
    .slowCallRateThreshold(60)
    .waitDurationInOpenState(Duration.ofSeconds(20))
    .permittedNumberOfCallsInHalfOpenState(5)
    .ignoreExceptions(ProductNotFoundException.class)
    .build();

CircuitBreaker breaker = CircuitBreaker.of("inventory", config);

Supplier<Stock> guarded =
    CircuitBreaker.decorateSupplier(breaker, () -> inventoryApi.getStock(sku));

Stock stock;
try {
    stock = guarded.get();
} catch (CallNotPermittedException open) {
    stock = Stock.unknown(sku);                    // fallback while the breaker is open
}
```

`decorateSupplier` returns a new `Supplier` that asks the breaker for permission, runs the call, measures its duration and records the outcome. `ProductNotFoundException` is ignored so that missing products do not count against the dependency's health.

### Spring Boot annotations and configuration

```yaml title="application.yml"
resilience4j:
  circuitbreaker:
    instances:
      inventory:
        sliding-window-type: TIME_BASED
        sliding-window-size: 30
        minimum-number-of-calls: 20
        failure-rate-threshold: 50
        slow-call-duration-threshold: 800ms
        slow-call-rate-threshold: 60
        wait-duration-in-open-state: 20s
        permitted-number-of-calls-in-half-open-state: 5
        automatic-transition-from-open-to-half-open-enabled: true
        register-health-indicator: true
        ignore-exceptions:
          - com.example.inventory.ProductNotFoundException
  retry:
    instances:
      inventory:
        max-attempts: 2
        wait-duration: 200ms
        ignore-exceptions:
          - io.github.resilience4j.circuitbreaker.CallNotPermittedException
```

```java title="InventoryService.java"
@Service
public class InventoryService {
    private final InventoryApi api;
    private final StockCache cache;

    public InventoryService(InventoryApi api, StockCache cache) {
        this.api = api;
        this.cache = cache;
    }

    @Retry(name = "inventory")
    @CircuitBreaker(name = "inventory", fallbackMethod = "cachedStock")
    public Stock stockFor(String sku) {
        Stock stock = api.getStock(sku);          // remote call with its own timeout
        cache.put(sku, stock);
        return stock;
    }

    // Same parameters plus the exception; runs when the call fails or is not permitted.
    private Stock cachedStock(String sku, Throwable cause) {
        return cache.get(sku).map(Stock::markStale).orElse(Stock.unknown(sku));
    }
}
```

The annotations are applied by Spring AOP proxies, which has two consequences beginners trip over. First, a call from another method *in the same class* (`this.stockFor(...)`) bypasses the proxy, so no breaker runs; call through the injected bean instead. Second, the order of decoration is fixed by aspect order, not by the order you write the annotations — by default Retry wraps CircuitBreaker, which is the arrangement recommended in the previous section. The fallback method must be in the same class, with the same parameters plus a final exception parameter; you can write several fallbacks for different exception types, and the most specific match is chosen.

The `@CircuitBreaker` annotation here is `io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker`. The starter also needs `spring-boot-starter-aop` on the classpath. Timeouts are not part of the circuit breaker: set them on the HTTP client (`RestClient` or `WebClient` connect and read timeouts), or use `@TimeLimiter` for methods returning `CompletableFuture`.

### Observability

With `spring-boot-starter-actuator` and Micrometer, Resilience4j publishes metrics such as `resilience4j.circuitbreaker.state`, `resilience4j.circuitbreaker.calls` (tagged by outcome: successful, failed, ignored, not_permitted) and `resilience4j.circuitbreaker.failure.rate`. With `register-health-indicator: true`, breaker states appear in `/actuator/health`. Do not let breaker health feed the Kubernetes liveness probe: an open breaker means a *dependency* is unhealthy, and restarting your pod will not fix it ([[c12-liveness-vs-readiness]]). Each breaker also exposes an event publisher; logging `onStateTransition` events gives the same kind of trail the demo printed. Alert on breakers that stay open for minutes and on frequent flapping, both of which call for human attention.

## How it works internally

Resilience4j's circuit breaker stores its state in an `AtomicReference` to an immutable state object, so transitions are lock-free compare-and-set operations. Count-based windows are ring buffers of outcomes with running totals, so computing the failure rate is constant time rather than a scan. Time-based windows keep one partial aggregate per second, also with running totals, and evict the oldest bucket as time moves on. Half-Open hands out a fixed number of permits through an atomic counter, which is what prevents the concurrent-probe problem the demo glossed over.

Per call, the decorator does: acquire permission (cheap atomic reads in Closed; immediate rejection in Open), record a start time, invoke the call, then classify the outcome (success, failure, ignored, slow) and update the window, possibly triggering a transition. The overhead is microseconds — negligible next to a network call.

## In real systems

Breakers are standard on every remote dependency of a user-facing service, configured per dependency because each has different latency and criticality. Optional dependencies get aggressive breakers with empty fallbacks; critical ones get breakers that fail fast with clear errors. Teams pair breakers with [[c12-bulkheads]] (a bounded concurrency limit per dependency) so that even before a breaker opens, one slow dependency can only occupy its own share of threads.

Service meshes provide similar protection at the network layer. Envoy's "outlier detection" ejects individual unhealthy upstream hosts from the load-balancing pool after consecutive errors — a per-host breaker — while its "circuit breakers" setting is actually a set of concurrency and pending-request limits. Library breakers and mesh protections overlap; library breakers have the advantage of knowing which errors are business errors and of running application fallbacks.

## Trade-offs and alternatives

A breaker turns a dependency outage into fast, predictable failure, preserves threads, gives dependencies room to recover and recovers automatically. The costs are false opens during short error spikes, extra configuration for every dependency, fallback logic that needs testing, and per-instance state that makes fleet-wide behaviour less obvious.

Alternatives cover parts of the problem. **Timeouts alone** bound how long each call waits but still pay that cost on every call. **Bulkheads alone** keep one dependency from consuming all threads but keep sending traffic to a dead service. **Feature flags or manual kill switches** let humans turn a dependency off, which is slower but can be more deliberate. **Rate limiting and load shedding** on the dependency's side protect it from overload but do nothing for the caller's threads. Mature services use timeouts, bulkheads, retries with budgets and breakers together, each covering a different failure shape.

Do not use a breaker where there is nothing to gain: purely local, in-memory operations, or batch jobs where waiting and retrying later is acceptable and a queue already provides isolation.

## Common mistakes

- **No timeout on the protected call.** A call that hangs for minutes is not recorded until it returns, so the breaker learns nothing while threads pile up. Give every protected call a timeout, set a little above the slow-call duration threshold.
- **Counting client errors as failures.** `404`s and validation errors open the breaker on a healthy dependency. Ignore or exclude them.
- **Retrying `CallNotPermittedException`.** The retry loop spins against an open breaker, adding latency for nothing.
- **A fallback that calls the broken dependency.** "Try the v2 endpoint" on the same failing service doubles the load and fails anyway.
- **No fallback for a critical path.** The user sees a raw stack trace or generic `500`. Even failing fast deserves a clear message and status code.
- **Library defaults left in place.** A minimum of 100 calls never trips on a low-traffic dependency; a 60-second slow-call threshold never detects slowness.
- **Self-invocation in Spring.** Calling an annotated method from the same class skips the proxy, so no breaker runs.
- **Thinking the breaker fixes the dependency.** It only stops making things worse; someone still has to fix the root cause, so alert on long-open breakers.

## Interview perspective

**"Explain the circuit breaker pattern."** Describe the three states and transitions, then the *why*: fail fast to save the caller's threads and give the dependency room to recover. Mention the sliding window, minimum calls and Half-Open trial calls.

**"How is it different from a retry?"** A retry assumes failures are brief and isolated; a breaker assumes they are sustained and stops calling. Use both, with retry outside the breaker, a small retry count, and no retries of breaker rejections.

**"What does the user see when the breaker is open?"** A fallback chosen by criticality: empty section, stale cache, alternative provider, or a fast clear error. Security checks fail closed.

**Follow-ups:** "Should breaker state be shared across instances?" (usually no; each instance opens on its own evidence, monitoring is aggregated). "How do you avoid flapping?" (minimum calls, sensible window, `METRICS_ONLY` tuning, backoff on wait duration). "How does it relate to bulkheads?" (bulkheads cap concurrent use of a dependency before failures are detected; breakers stop calls once they are).

## Practice

1. Change `BreakerDemo` so the dependency is still down when the breaker goes Half-Open. Predict and then verify the transitions printed.
2. Add slow-call detection to `BreakerDemo`: pass a duration to `record`, treat calls over 800 ms as slow, and open on a 60% slow-call rate.
3. For a checkout service that calls pricing, inventory, fraud scoring, payments and email, choose a fallback for each and justify it.
4. With 50 instances, a 10-second wait duration and 5 Half-Open trial calls each, how many trial calls hit a recovering dependency at once? How would you reduce that?
5. Write the Resilience4j YAML for a dependency with p99 latency 300 ms, a 1-second timeout, about 5 calls per second per instance, and no tolerance for being open longer than 15 seconds at a time.

```quiz
Q: A breaker has a count-based window of 100, a minimum of 20 calls and a 50% failure threshold. Right after startup, the first 10 calls all fail. What state is it in?
- [ ] Open, because the failure rate is 100%
- [x] Closed, because fewer than the minimum number of calls have been recorded
- [ ] Half-Open, because it is still learning
- [ ] Open, because 10 failures exceed 50% of 20
> The failure rate is only evaluated once 20 calls are in the window. This deliberately prevents a breaker from opening on a handful of unlucky calls, at the cost of reacting a little later.
```

```quiz
Q: Why does a circuit breaker go to Half-Open instead of straight from Open to Closed?
- [ ] To reset the failure counters
- [ ] Because Open can only last one wait period
- [x] To test recovery with a few trial calls before releasing full traffic onto a dependency that may still be failing
- [ ] To let the fallback method run once
> Jumping straight to Closed would send the full load, including retries, to a dependency that may only just have recovered. Half-Open limits the risk to a few trial calls; failure reopens the breaker.
```

```quiz
Q: In Resilience4j with Spring Boot, Retry wraps CircuitBreaker by default. What should the retry do with CallNotPermittedException?
- [ ] Retry it with exponential backoff, since the breaker may close soon
- [x] Not retry it, because it means the breaker has decided the dependency is down
- [ ] Record it as a failure in the breaker
- [ ] Convert it into a timeout
> The exception is the breaker's decision, not a transient network failure. Retrying it only spins and adds latency before the fallback runs. Listing it in the retry's ignore-exceptions makes the operation stop at once.
```

## Quick revision {#quick-revision}

- Circuit breaker: wraps remote calls; fails fast when a dependency keeps failing; probes for recovery. Prevents cascading failures and thread exhaustion.
- Closed: calls pass, outcomes recorded in a sliding window. Open: calls rejected instantly (`CallNotPermittedException`) for the wait duration. Half-Open: limited trial calls decide Closed or Open.
- Windows: count-based (last N calls) or time-based (last N seconds); minimum number of calls before evaluating.
- Thresholds: failure rate and slow-call rate (duration threshold below the timeout); count only dependency-health failures, ignore `4xx` and business errors.
- Too sensitive → flapping; too lenient → never opens. Override library defaults; tune in `METRICS_ONLY`.
- Fallbacks by criticality: empty/default, stale cache, alternative source, degraded mode, fail fast with clear error; security fails closed.
- Retry outside breaker (Resilience4j default order: Retry, CircuitBreaker, RateLimiter, TimeLimiter, Bulkhead); never retry breaker rejections; few retries; per-attempt timeouts; small Half-Open probes.
- Resilience4j: `resilience4j-spring-boot3`, YAML instances, `@CircuitBreaker(name, fallbackMethod)`, AOP proxy (no self-invocation), Micrometer metrics, health indicator not for liveness.

## Key takeaways {#key-takeaways}

- A circuit breaker turns slow, repeated failures into fast ones, protecting the caller's resources and giving the dependency room to recover.
- The three states form a feedback loop: observe in Closed, stop in Open, test carefully in Half-Open.
- What counts as a failure, how big the window is and the minimum call count decide whether the breaker helps or flaps.
- An open breaker is only as good as its fallback, so choose fallbacks by how critical the dependency is and test them.
- Retries handle brief blips and breakers handle sustained failure; put the retry outside, keep it short, and never retry a breaker rejection.
- In Spring Boot, Resilience4j provides breakers through configuration and annotations, with metrics that should drive alerts on long-open breakers.
